package com.textilebilling.service;

import com.textilebilling.invoice.InvoiceGenerator;
import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.PaymentMethod;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.TaxPricingMode;
import com.textilebilling.storage.AppLogger;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.BackupService;
import com.textilebilling.storage.JsonStorage;
import com.textilebilling.storage.SalesData;
import com.textilebilling.util.ValidationUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Handles draft bill calculation (GST inclusive/exclusive, discounts, CGST/SGST),
 * atomic completion, separate bill persistence, PDF generation, and sales history queries.
 */
public class BillingService {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWO = new BigDecimal("2");
    public static final BigDecimal GARMENT_GST_LOW = new BigDecimal("5.00");
    public static final BigDecimal GARMENT_GST_HIGH = new BigDecimal("18.00");
    public static final BigDecimal GARMENT_EXCLUSIVE_THRESHOLD = new BigDecimal("2500.00");
    public static final BigDecimal GARMENT_INCLUSIVE_LOW_THRESHOLD = new BigDecimal("2625.00");
    public static final BigDecimal GARMENT_INCLUSIVE_HIGH_THRESHOLD = new BigDecimal("2950.00");

    private final AppPaths paths;
    private final JsonStorage storage;
    private final SettingsService settingsService;
    private final InventoryService inventoryService;
    private final BackupService backupService;
    private final InvoiceGenerator invoiceGenerator;
    private final AppLogger logger;

    private SalesData data;
    private final Set<String> soldVariantIds = new HashSet<>();

    public BillingService(AppPaths paths,
                          JsonStorage storage,
                          SettingsService settingsService,
                          InventoryService inventoryService,
                          BackupService backupService,
                          InvoiceGenerator invoiceGenerator,
                          AppLogger logger) {
        this.paths = paths;
        this.storage = storage;
        this.settingsService = settingsService;
        this.inventoryService = inventoryService;
        this.backupService = backupService;
        this.invoiceGenerator = invoiceGenerator;
        this.logger = logger;
        reload();
    }

    public static class BillRequest {
        public List<BillItem> items = new ArrayList<>();
        public String customerName = "";
        public String customerPhone = "";
        public String placeOfSupply = "";
        public PaymentMethod paymentMethod = PaymentMethod.CASH;
        public String paymentReference = "";
        public BigDecimal billDiscountPercent = BigDecimal.ZERO;
        public BigDecimal billDiscountFlat = BigDecimal.ZERO;
        public BigDecimal amountPaid;
        public String notes = "";
    }

    public static boolean isGarmentHsn(String hsnCode) {
        if (hsnCode == null) {
            return false;
        }
        String trimmed = hsnCode.trim();
        return trimmed.startsWith("61") || trimmed.startsWith("62");
    }

    public static boolean isValidGarmentGstChoice(BigDecimal rate) {
        if (rate == null) {
            return false;
        }
        return rate.compareTo(GARMENT_GST_LOW) == 0 || rate.compareTo(GARMENT_GST_HIGH) == 0;
    }

    public static boolean isInterStateSupply(String shopState, String placeOfSupply) {
        String s = ValidationUtils.safeTrim(shopState);
        String p = ValidationUtils.safeTrim(placeOfSupply);
        return !s.isEmpty() && !p.isEmpty() && !s.equalsIgnoreCase(p);
    }

    public synchronized void reload() {
        this.data = storage.readOrCreate(paths.getSalesFile(), SalesData.class, SalesData::new);
        rebuildSoldIndex();
    }

    private void rebuildSoldIndex() {
        soldVariantIds.clear();
        for (Bill bill : data.getBills()) {
            for (BillItem item : bill.getItems()) {
                if (item.getVariantId() != null) {
                    soldVariantIds.add(item.getVariantId());
                }
            }
        }
    }

    public synchronized boolean hasSalesHistoryForVariant(String variantId) {
        return variantId != null && soldVariantIds.contains(variantId);
    }

    /**
     * Pure calculation method (does not modify stock or save files).
     * Used live during billing so the cashier always sees accurate totals.
     */
    public Bill calculatePreview(BillRequest request) {
        ShopSettings settings = settingsService.getSettings();
        return calculateTotals(request, settings);
    }

    public Bill calculateTotals(BillRequest request, ShopSettings settings) {
        Bill bill = new Bill();
        boolean gstEnabled = settings.isGstEnabled();
        TaxPricingMode mode = settings.getTaxPricingMode();

        bill.setGstEnabled(gstEnabled);
        bill.setTaxPricingMode(mode);
        String shopState = ValidationUtils.safeTrim(settings.getShopState());
        String placeOfSupply = ValidationUtils.safeTrim(request.placeOfSupply);
        if (placeOfSupply.isEmpty()) {
            placeOfSupply = shopState;
        }
        boolean interState = gstEnabled && isInterStateSupply(shopState, placeOfSupply);
        bill.setShopState(shopState);
        bill.setPlaceOfSupply(placeOfSupply);
        bill.setInterState(interState);
        bill.setCustomerName(ValidationUtils.safeTrim(request.customerName));
        bill.setCustomerPhone(ValidationUtils.safeTrim(request.customerPhone));
        bill.setPaymentMethod(request.paymentMethod != null ? request.paymentMethod : PaymentMethod.CASH);
        bill.setPaymentReference(ValidationUtils.safeTrim(request.paymentReference));
        bill.setNotes(ValidationUtils.safeTrim(request.notes));

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal lineDiscTotal = BigDecimal.ZERO;
        BigDecimal afterLineDiscTotal = BigDecimal.ZERO;

        List<BillItem> computedItems = new ArrayList<>();
        List<BigDecimal> netAfterLineDiscList = new ArrayList<>();

        for (BillItem src : request.items) {
            BillItem item = src.copy();
            BigDecimal qty = BigDecimal.valueOf(Math.max(0, item.getQuantity()));
            BigDecimal unitPrice = scale(item.getUnitPrice());
            BigDecimal gross = scale(unitPrice.multiply(qty));
            BigDecimal discPct = clampPercent(item.getDiscountPercent());
            BigDecimal discAmt = scale(gross.multiply(discPct).divide(HUNDRED, 6, RoundingMode.HALF_UP));
            if (discAmt.compareTo(gross) > 0) {
                discAmt = gross;
            }
            BigDecimal netAfterLineDisc = scale(gross.subtract(discAmt));

            item.setUnitPrice(unitPrice);
            item.setDiscountPercent(discPct);
            item.setDiscountAmount(discAmt);

            computedItems.add(item);
            netAfterLineDiscList.add(netAfterLineDisc);

            subtotal = subtotal.add(gross);
            lineDiscTotal = lineDiscTotal.add(discAmt);
            afterLineDiscTotal = afterLineDiscTotal.add(netAfterLineDisc);
        }

        // Bill-level discount (supports either percent or flat amount)
        BigDecimal billDiscPct = clampPercent(request.billDiscountPercent);
        BigDecimal billDiscAmt;
        if (billDiscPct.compareTo(BigDecimal.ZERO) > 0) {
            billDiscAmt = scale(afterLineDiscTotal.multiply(billDiscPct).divide(HUNDRED, 6, RoundingMode.HALF_UP));
        } else {
            BigDecimal flat = scale(request.billDiscountFlat);
            billDiscAmt = flat.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : flat;
        }
        if (billDiscAmt.compareTo(afterLineDiscTotal) > 0) {
            billDiscAmt = afterLineDiscTotal;
        }

        // Allocate bill discount proportionally across lines so per-slab GST remains accurate
        BigDecimal remainingBillDisc = billDiscAmt;
        BigDecimal taxableTotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        BigDecimal cgstTotal = BigDecimal.ZERO;
        BigDecimal sgstTotal = BigDecimal.ZERO;
        BigDecimal igstTotal = BigDecimal.ZERO;
        BigDecimal netTotalBeforeRounding = BigDecimal.ZERO;

        for (int i = 0; i < computedItems.size(); i++) {
            BillItem item = computedItems.get(i);
            BigDecimal lineNet = netAfterLineDiscList.get(i);

            BigDecimal allocatedBillDisc = BigDecimal.ZERO;
            if (billDiscAmt.compareTo(BigDecimal.ZERO) > 0 && afterLineDiscTotal.compareTo(BigDecimal.ZERO) > 0) {
                if (i == computedItems.size() - 1) {
                    allocatedBillDisc = remainingBillDisc;
                } else {
                    allocatedBillDisc = scale(billDiscAmt.multiply(lineNet)
                            .divide(afterLineDiscTotal, 6, RoundingMode.HALF_UP));
                    if (allocatedBillDisc.compareTo(remainingBillDisc) > 0) {
                        allocatedBillDisc = remainingBillDisc;
                    }
                    remainingBillDisc = remainingBillDisc.subtract(allocatedBillDisc);
                }
            }
            BigDecimal effectiveLineNet = scale(lineNet.subtract(allocatedBillDisc));
            if (effectiveLineNet.compareTo(BigDecimal.ZERO) < 0) {
                effectiveLineNet = BigDecimal.ZERO;
            }

            BigDecimal gstRate;
            boolean gstChoiceRequired = false;
            if (!gstEnabled) {
                gstRate = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            } else if (isGarmentHsn(item.getHsnCode()) && item.getQuantity() > 0) {
                BigDecimal qty = BigDecimal.valueOf(item.getQuantity());
                if (mode == TaxPricingMode.INCLUSIVE) {
                    BigDecimal lowMax = GARMENT_INCLUSIVE_LOW_THRESHOLD.multiply(qty);
                    BigDecimal highMin = GARMENT_INCLUSIVE_HIGH_THRESHOLD.multiply(qty);
                    if (effectiveLineNet.compareTo(lowMax) <= 0) {
                        gstRate = GARMENT_GST_LOW;
                    } else if (effectiveLineNet.compareTo(highMin) > 0) {
                        gstRate = GARMENT_GST_HIGH;
                    } else if (isValidGarmentGstChoice(item.getChosenGstRate())) {
                        gstRate = scale(item.getChosenGstRate());
                    } else {
                        gstRate = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                        gstChoiceRequired = true;
                    }
                } else {
                    // EXCLUSIVE: taxable value of one piece <= Rs. 2,500 -> 5%, else 18%
                    BigDecimal maxLow = GARMENT_EXCLUSIVE_THRESHOLD.multiply(qty);
                    gstRate = effectiveLineNet.compareTo(maxLow) <= 0 ? GARMENT_GST_LOW : GARMENT_GST_HIGH;
                }
            } else {
                gstRate = scale(item.getGstRate());
            }

            BigDecimal taxable;
            BigDecimal tax;
            BigDecimal lineTotal;

            if (!gstEnabled || gstChoiceRequired || gstRate.compareTo(BigDecimal.ZERO) <= 0) {
                taxable = effectiveLineNet;
                tax = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                lineTotal = effectiveLineNet;
            } else if (mode == TaxPricingMode.INCLUSIVE) {
                BigDecimal divisor = BigDecimal.ONE.add(gstRate.divide(HUNDRED, 6, RoundingMode.HALF_UP));
                taxable = scale(effectiveLineNet.divide(divisor, 6, RoundingMode.HALF_UP));
                tax = scale(effectiveLineNet.subtract(taxable));
                lineTotal = effectiveLineNet;
            } else {
                // EXCLUSIVE
                taxable = effectiveLineNet;
                tax = scale(taxable.multiply(gstRate).divide(HUNDRED, 6, RoundingMode.HALF_UP));
                lineTotal = scale(taxable.add(tax));
            }

            BigDecimal cgst;
            BigDecimal sgst;
            BigDecimal igst;
            if (interState) {
                cgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                sgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                igst = tax;
            } else {
                cgst = scale(tax.divide(TWO, 6, RoundingMode.HALF_UP));
                sgst = scale(tax.subtract(cgst));
                igst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }

            item.setGstRate(gstRate);
            item.setGstChoiceRequired(gstChoiceRequired);
            item.setTaxableAmount(taxable);
            item.setTaxAmount(tax);
            item.setCgstAmount(cgst);
            item.setSgstAmount(sgst);
            item.setIgstAmount(igst);
            item.setLineTotal(lineTotal);

            taxableTotal = taxableTotal.add(taxable);
            taxTotal = taxTotal.add(tax);
            cgstTotal = cgstTotal.add(cgst);
            sgstTotal = sgstTotal.add(sgst);
            igstTotal = igstTotal.add(igst);
            netTotalBeforeRounding = netTotalBeforeRounding.add(lineTotal);
        }

        BigDecimal grandTotal;
        BigDecimal roundOff;
        if (settings.isRoundGrandTotal()) {
            grandTotal = netTotalBeforeRounding.setScale(0, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP);
            roundOff = scale(grandTotal.subtract(netTotalBeforeRounding));
        } else {
            grandTotal = scale(netTotalBeforeRounding);
            roundOff = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal amountPaid = request.amountPaid != null
                ? scale(request.amountPaid)
                : grandTotal;
        BigDecimal changeDue = scale(amountPaid.subtract(grandTotal));
        if (changeDue.compareTo(BigDecimal.ZERO) < 0) {
            changeDue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        bill.setItems(computedItems);
        bill.setSubtotal(scale(subtotal));
        bill.setLineDiscountTotal(scale(lineDiscTotal));
        bill.setBillDiscountPercent(billDiscPct);
        bill.setBillDiscountAmount(scale(billDiscAmt));
        bill.setTaxableTotal(scale(taxableTotal));
        bill.setTaxTotal(scale(taxTotal));
        bill.setCgstTotal(scale(cgstTotal));
        bill.setSgstTotal(scale(sgstTotal));
        bill.setIgstTotal(scale(igstTotal));
        bill.setRoundOff(roundOff);
        bill.setGrandTotal(grandTotal);
        bill.setAmountPaid(amountPaid);
        bill.setChangeDue(changeDue);
        return bill;
    }

    /**
     * Completes a sale: validates stock, allocates invoice number, deducts inventory,
     * saves the individual bill JSON + PDF, and records the sale in sales.json.
     */
    public synchronized Bill completeBill(BillRequest request, String cashierName) {
        if (request == null || request.items == null || request.items.isEmpty()) {
            throw new IllegalArgumentException("Cannot complete an empty bill. Add at least one product.");
        }
        for (BillItem item : request.items) {
            if (item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero for " + item.getProductName());
            }
        }

        // Validate stock BEFORE allocating invoice number or modifying any files
        inventoryService.validateStockForBill(request.items);

        ShopSettings settings = settingsService.getSettings();
        Bill bill = calculateTotals(request, settings);

        for (BillItem item : bill.getItems()) {
            if (item.isGstChoiceRequired()) {
                throw new IllegalStateException("Please choose 5% or 18% GST for '"
                        + item.getProductName()
                        + "' (GST-inclusive garment price per piece is between Rs. 2,625 and Rs. 2,950).");
            }
        }

        if (request.amountPaid != null && request.amountPaid.compareTo(BigDecimal.ZERO) > 0
                && request.amountPaid.compareTo(bill.getGrandTotal()) < 0
                && bill.getPaymentMethod() == PaymentMethod.CASH) {
            throw new IllegalArgumentException("Amount paid ("
                    + ValidationUtils.formatMoney(request.amountPaid, settings.getCurrencySymbol())
                    + ") is less than grand total ("
                    + ValidationUtils.formatMoney(bill.getGrandTotal(), settings.getCurrencySymbol()) + ").");
        }

        if (settings.isAutoBackupBeforeRiskyOps() && data.getBills().size() > 0 && data.getBills().size() % 25 == 0) {
            backupService.createBackup("pre_sale", settings.getMaxAutoBackupsToKeep());
        }

        String invoiceNumber = settingsService.allocateNextInvoiceNumber(this::invoiceExists);
        bill.setBillId(ValidationUtils.newId("SAL"));
        bill.setInvoiceNumber(invoiceNumber);
        bill.setTimestamp(LocalDateTime.now());
        bill.setCashierName(ValidationUtils.isBlank(cashierName) ? "Admin" : cashierName.trim());

        Path pdfPath = paths.getBillPdfFile(invoiceNumber);
        Path jsonPath = paths.getBillJsonFile(invoiceNumber);
        bill.setInvoicePdfPath(pdfPath.toString());

        // 1. Deduct stock & record inventory movements first (reverts internally on history failure)
        inventoryService.deductForCompletedSale(bill, bill.getCashierName());

        // 2. Persist separate bill JSON file & append to sales.json
        storage.writeAtomic(jsonPath, bill);
        data.getBills().add(bill);
        storage.writeAtomic(paths.getSalesFile(), data);
        for (BillItem item : bill.getItems()) {
            soldVariantIds.add(item.getVariantId());
        }

        // 3. Generate PDF invoice (non-fatal if PDF generation ever fails; bill is safely persisted)
        try {
            switch (settings.getDefaultInvoiceFormat()) {
                case THERMAL_80MM -> invoiceGenerator.generateThermalPdf(bill, settings, pdfPath, 80);
                case THERMAL_58MM -> invoiceGenerator.generateThermalPdf(bill, settings, pdfPath, 58);
                default -> invoiceGenerator.generateA4Invoice(bill, settings, pdfPath);
            }
        } catch (RuntimeException ex) {
            logger.error("PDF generation failed for " + invoiceNumber, ex);
        }

        logger.info("Completed bill " + invoiceNumber + " total=" + bill.getGrandTotal()
                + " items=" + bill.getItems().size() + " payment=" + bill.getPaymentMethod());
        return bill;
    }

    public synchronized Path regenerateInvoicePdf(Bill bill, com.textilebilling.model.InvoiceFormat format) {
        ShopSettings settings = settingsService.getSettings();
        Path output = paths.getBillPdfFile(bill.getInvoiceNumber());
        switch (format) {
            case THERMAL_80MM -> invoiceGenerator.generateThermalPdf(bill, settings, output, 80);
            case THERMAL_58MM -> invoiceGenerator.generateThermalPdf(bill, settings, output, 58);
            default -> invoiceGenerator.generateA4Invoice(bill, settings, output);
        }
        return output;
    }

    public synchronized List<Bill> getAllBills() {
        List<Bill> list = new ArrayList<>(data.getBills());
        list.sort(Comparator.comparing(Bill::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        return list;
    }

    public synchronized List<Bill> getRecentBills(int limit) {
        List<Bill> all = getAllBills();
        return all.size() <= limit ? all : new ArrayList<>(all.subList(0, limit));
    }

    public synchronized Optional<Bill> getBillByInvoiceNumber(String invoiceNumber) {
        if (ValidationUtils.isBlank(invoiceNumber)) {
            return Optional.empty();
        }
        String key = invoiceNumber.trim();
        for (Bill bill : data.getBills()) {
            if (key.equalsIgnoreCase(bill.getInvoiceNumber())) {
                return Optional.of(bill);
            }
        }
        return Optional.empty();
    }

    public synchronized List<Bill> searchBills(String query, LocalDate fromDate, LocalDate toDate) {
        String q = ValidationUtils.safeTrim(query).toLowerCase(Locale.ROOT);
        List<Bill> result = new ArrayList<>();
        for (Bill b : getAllBills()) {
            LocalDate billDate = b.getTimestamp() != null ? b.getTimestamp().toLocalDate() : null;
            if (fromDate != null && (billDate == null || billDate.isBefore(fromDate))) {
                continue;
            }
            if (toDate != null && (billDate == null || billDate.isAfter(toDate))) {
                continue;
            }
            if (!q.isEmpty()) {
                boolean match = contains(b.getInvoiceNumber(), q)
                        || contains(b.getCustomerName(), q)
                        || contains(b.getCustomerPhone(), q)
                        || contains(b.getCashierName(), q)
                        || (b.getPaymentMethod() != null && contains(b.getPaymentMethod().getDisplayName(), q));
                if (!match) {
                    continue;
                }
            }
            result.add(b);
        }
        return result;
    }

    private boolean invoiceExists(String invoiceNumber) {
        for (Bill b : data.getBills()) {
            if (invoiceNumber.equalsIgnoreCase(b.getInvoiceNumber())) {
                return true;
            }
        }
        return false;
    }

    private static BigDecimal scale(BigDecimal v) {
        if (v == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal clampPercent(BigDecimal pct) {
        if (pct == null || pct.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (pct.compareTo(HUNDRED) > 0) {
            return HUNDRED.setScale(2, RoundingMode.HALF_UP);
        }
        return pct.setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean contains(String haystack, String needleLower) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needleLower);
    }
}
