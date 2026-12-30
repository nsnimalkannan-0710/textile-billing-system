package com.textilebilling.service;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.PaymentMethod;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Computes dashboard KPIs, daily/weekly/monthly sales summaries, and sold-item totals.
 */
public class ReportService {
    private final BillingService billingService;
    private final ProductService productService;
    private final InventoryService inventoryService;

    public ReportService(BillingService billingService,
                         ProductService productService,
                         InventoryService inventoryService) {
        this.billingService = billingService;
        this.productService = productService;
        this.inventoryService = inventoryService;
    }

    public static class DashboardStats {
        public BigDecimal todaySales = BigDecimal.ZERO;
        public int todayBills;
        public int activeProducts;
        public int activeVariants;
        public int lowStockCount;
    }

    public static class SalesSummaryRow {
        public String periodLabel;
        public int billCount;
        public int itemsSold;
        public BigDecimal discountTotal = BigDecimal.ZERO;
        public BigDecimal taxableSales = BigDecimal.ZERO;
        public BigDecimal totalCost = BigDecimal.ZERO;
        public BigDecimal profit = BigDecimal.ZERO;
        public BigDecimal marginPercent = BigDecimal.ZERO;
        public BigDecimal cgstTotal = BigDecimal.ZERO;
        public BigDecimal sgstTotal = BigDecimal.ZERO;
        public BigDecimal igstTotal = BigDecimal.ZERO;
        public BigDecimal taxTotal = BigDecimal.ZERO;
        public BigDecimal netSales = BigDecimal.ZERO;
    }

    public static class ProfitLineRow {
        public String dateTimeLabel;
        public String invoiceNumber;
        public String productName;
        public String variantDesc;
        public String barcode;
        public int quantity;
        public BigDecimal unitCost = BigDecimal.ZERO;
        public BigDecimal totalCost = BigDecimal.ZERO;
        public BigDecimal unitPrice = BigDecimal.ZERO;
        public BigDecimal discountAmount = BigDecimal.ZERO;
        public BigDecimal taxableAmount = BigDecimal.ZERO;
        public BigDecimal taxAmount = BigDecimal.ZERO;
        public BigDecimal lineTotal = BigDecimal.ZERO;
        public BigDecimal profit = BigDecimal.ZERO;
        public BigDecimal marginPercent = BigDecimal.ZERO;
        public boolean estimatedCost;
    }

    public static class ProfitDetailReport {
        public LocalDate fromDate;
        public LocalDate toDate;
        public int billCount;
        public int itemsSold;
        public BigDecimal grossSubtotal = BigDecimal.ZERO;
        public BigDecimal discountTotal = BigDecimal.ZERO;
        public BigDecimal taxableSales = BigDecimal.ZERO;
        public BigDecimal cgstTotal = BigDecimal.ZERO;
        public BigDecimal sgstTotal = BigDecimal.ZERO;
        public BigDecimal igstTotal = BigDecimal.ZERO;
        public BigDecimal taxTotal = BigDecimal.ZERO;
        public BigDecimal totalSales = BigDecimal.ZERO;
        public BigDecimal totalCost = BigDecimal.ZERO;
        public BigDecimal totalProfit = BigDecimal.ZERO;
        public BigDecimal marginPercent = BigDecimal.ZERO;
        public boolean hasEstimatedCostItems;
        public List<SalesSummaryRow> dailyBreakdown = new ArrayList<>();
        public List<ProfitLineRow> lines = new ArrayList<>();
    }

    public static class SoldItemRow {
        public String productName;
        public String variantDesc;
        public String barcode;
        public int quantitySold;
        public BigDecimal totalAmount = BigDecimal.ZERO;
    }

    public DashboardStats getDashboardStats() {
        DashboardStats stats = new DashboardStats();
        LocalDate today = LocalDate.now();
        for (Bill bill : billingService.getAllBills()) {
            if (bill.getTimestamp() != null && bill.getTimestamp().toLocalDate().equals(today)) {
                stats.todaySales = stats.todaySales.add(bill.getGrandTotal());
                stats.todayBills++;
            }
        }
        stats.activeProducts = (int) productService.getAllProducts().stream().filter(p -> p.isActive()).count();
        stats.activeVariants = productService.getAllCatalogItems(false).size();
        stats.lowStockCount = inventoryService.getLowStockItems().size();
        return stats;
    }

    public List<SalesSummaryRow> getDailySummary(LocalDate from, LocalDate to) {
        return aggregate(from, to, d -> d.toString());
    }

    public List<SalesSummaryRow> getWeeklySummary(LocalDate from, LocalDate to) {
        WeekFields wf = WeekFields.of(Locale.getDefault());
        return aggregate(from, to, d -> d.get(wf.weekBasedYear()) + "-W" + String.format("%02d", d.get(wf.weekOfWeekBasedYear())));
    }

    public List<SalesSummaryRow> getMonthlySummary(LocalDate from, LocalDate to) {
        return aggregate(from, to, d -> YearMonth.from(d).toString());
    }

    private List<SalesSummaryRow> aggregate(LocalDate from,
                                            LocalDate to,
                                            java.util.function.Function<LocalDate, String> keyFn) {
        Map<String, SalesSummaryRow> map = new LinkedHashMap<>();
        for (Bill bill : billingService.searchBills("", from, to)) {
            if (bill.getTimestamp() == null) {
                continue;
            }
            String key = keyFn.apply(bill.getTimestamp().toLocalDate());
            SalesSummaryRow row = map.computeIfAbsent(key, k -> {
                SalesSummaryRow r = new SalesSummaryRow();
                r.periodLabel = k;
                return r;
            });
            row.billCount++;
            row.itemsSold += bill.getTotalQuantity();
            row.discountTotal = row.discountTotal.add(bill.getLineDiscountTotal()).add(bill.getBillDiscountAmount());
            row.taxableSales = row.taxableSales.add(bill.getTaxableTotal());
            BigDecimal billCost = BigDecimal.ZERO;
            for (BillItem item : bill.getItems()) {
                BigDecimal unitCost = resolveUnitCost(item).cost;
                billCost = billCost.add(unitCost.multiply(BigDecimal.valueOf(item.getQuantity())));
            }
            billCost = billCost.setScale(2, RoundingMode.HALF_UP);
            row.totalCost = row.totalCost.add(billCost);
            row.cgstTotal = row.cgstTotal.add(bill.getCgstTotal());
            row.sgstTotal = row.sgstTotal.add(bill.getSgstTotal());
            row.igstTotal = row.igstTotal.add(bill.getIgstTotal());
            row.taxTotal = row.taxTotal.add(bill.getTaxTotal());
            row.netSales = row.netSales.add(bill.getGrandTotal());
        }
        List<SalesSummaryRow> rows = new ArrayList<>(map.values());
        for (SalesSummaryRow row : rows) {
            row.profit = row.taxableSales.subtract(row.totalCost).setScale(2, RoundingMode.HALF_UP);
            row.marginPercent = computeMarginPercent(row.profit, row.taxableSales);
        }
        rows.sort(Comparator.comparing((SalesSummaryRow r) -> r.periodLabel).reversed());
        return rows;
    }

    /**
     * Computes complete sales and profit details for a single day or any date range.
     * Revenue used for profit excludes GST (uses taxable value after line & bill discounts).
     */
    public ProfitDetailReport getProfitReport(LocalDate from, LocalDate to) {
        ProfitDetailReport report = new ProfitDetailReport();
        report.fromDate = from;
        report.toDate = to;

        List<Bill> bills = billingService.searchBills("", from, to);
        for (Bill bill : bills) {
            report.billCount++;
            report.itemsSold += bill.getTotalQuantity();
            report.grossSubtotal = report.grossSubtotal.add(bill.getSubtotal());
            report.discountTotal = report.discountTotal.add(bill.getLineDiscountTotal()).add(bill.getBillDiscountAmount());
            report.taxableSales = report.taxableSales.add(bill.getTaxableTotal());
            report.cgstTotal = report.cgstTotal.add(bill.getCgstTotal());
            report.sgstTotal = report.sgstTotal.add(bill.getSgstTotal());
            report.igstTotal = report.igstTotal.add(bill.getIgstTotal());
            report.taxTotal = report.taxTotal.add(bill.getTaxTotal());
            report.totalSales = report.totalSales.add(bill.getGrandTotal());

            String ts = bill.getTimestamp() != null
                    ? com.textilebilling.util.ValidationUtils.DATE_TIME_FMT.format(bill.getTimestamp())
                    : "-";
            for (BillItem item : bill.getItems()) {
                ResolvedCost rc = resolveUnitCost(item);
                if (rc.estimated) {
                    report.hasEstimatedCostItems = true;
                }
                BigDecimal lineCost = rc.cost.multiply(BigDecimal.valueOf(item.getQuantity()))
                        .setScale(2, RoundingMode.HALF_UP);
                BigDecimal lineRevenue = item.getTaxableAmount().setScale(2, RoundingMode.HALF_UP);
                BigDecimal lineProfit = lineRevenue.subtract(lineCost).setScale(2, RoundingMode.HALF_UP);

                ProfitLineRow line = new ProfitLineRow();
                line.dateTimeLabel = ts;
                line.invoiceNumber = bill.getInvoiceNumber();
                line.productName = item.getProductName();
                String s = item.getSize() != null ? item.getSize() : "";
                String c = item.getColour() != null ? item.getColour() : "";
                line.variantDesc = (!s.isEmpty() && !c.isEmpty()) ? s + " / " + c : (s + c);
                line.barcode = item.getBarcode();
                line.quantity = item.getQuantity();
                line.unitCost = rc.cost;
                line.totalCost = lineCost;
                line.unitPrice = item.getUnitPrice();
                line.discountAmount = item.getDiscountAmount();
                line.taxableAmount = lineRevenue;
                line.taxAmount = item.getTaxAmount();
                line.lineTotal = item.getLineTotal();
                line.profit = lineProfit;
                line.marginPercent = computeMarginPercent(lineProfit, lineRevenue);
                line.estimatedCost = rc.estimated;
                report.lines.add(line);

                report.totalCost = report.totalCost.add(lineCost);
            }
        }

        report.totalCost = report.totalCost.setScale(2, RoundingMode.HALF_UP);
        report.totalProfit = report.taxableSales.subtract(report.totalCost).setScale(2, RoundingMode.HALF_UP);
        report.marginPercent = computeMarginPercent(report.totalProfit, report.taxableSales);
        report.dailyBreakdown = getDailySummary(from, to);
        return report;
    }

    private static class ResolvedCost {
        final BigDecimal cost;
        final boolean estimated;

        ResolvedCost(BigDecimal cost, boolean estimated) {
            this.cost = cost;
            this.estimated = estimated;
        }
    }

    private ResolvedCost resolveUnitCost(BillItem item) {
        if (item.getCostPrice() != null) {
            return new ResolvedCost(item.getCostPrice().setScale(2, RoundingMode.HALF_UP), false);
        }
        if (item.getVariantId() != null) {
            var variant = productService.getVariantById(item.getVariantId());
            if (variant.isPresent()) {
                return new ResolvedCost(
                        variant.get().getPurchasePrice().setScale(2, RoundingMode.HALF_UP),
                        true);
            }
        }
        return new ResolvedCost(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), true);
    }

    private static BigDecimal computeMarginPercent(BigDecimal profit, BigDecimal taxableSales) {
        if (taxableSales == null || taxableSales.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return profit.multiply(new BigDecimal("100"))
                .divide(taxableSales, 2, RoundingMode.HALF_UP);
    }

    public Map<PaymentMethod, BigDecimal> getPaymentBreakdown(LocalDate from, LocalDate to) {
        Map<PaymentMethod, BigDecimal> breakdown = new EnumMap<>(PaymentMethod.class);
        for (Bill bill : billingService.searchBills("", from, to)) {
            breakdown.merge(bill.getPaymentMethod(), bill.getGrandTotal(), BigDecimal::add);
        }
        return breakdown;
    }

    public List<SoldItemRow> getSoldItemsSummary(LocalDate from, LocalDate to) {
        Map<String, SoldItemRow> map = new LinkedHashMap<>();
        for (Bill bill : billingService.searchBills("", from, to)) {
            for (BillItem item : bill.getItems()) {
                String key = item.getVariantId() != null ? item.getVariantId() : item.getBarcode();
                SoldItemRow row = map.computeIfAbsent(key, k -> {
                    SoldItemRow r = new SoldItemRow();
                    r.productName = item.getProductName();
                    String s = item.getSize() != null ? item.getSize() : "";
                    String c = item.getColour() != null ? item.getColour() : "";
                    r.variantDesc = (!s.isEmpty() && !c.isEmpty()) ? s + " / " + c : (s + c);
                    r.barcode = item.getBarcode();
                    return r;
                });
                row.quantitySold += item.getQuantity();
                row.totalAmount = row.totalAmount.add(item.getLineTotal());
            }
        }
        List<SoldItemRow> rows = new ArrayList<>(map.values());
        rows.sort(Comparator.comparingInt((SoldItemRow r) -> r.quantitySold).reversed());
        return rows;
    }
}
