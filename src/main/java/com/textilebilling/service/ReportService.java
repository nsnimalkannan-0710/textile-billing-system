package com.textilebilling.service;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.PaymentMethod;
import java.math.BigDecimal;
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
        public BigDecimal cgstTotal = BigDecimal.ZERO;
        public BigDecimal sgstTotal = BigDecimal.ZERO;
        public BigDecimal igstTotal = BigDecimal.ZERO;
        public BigDecimal taxTotal = BigDecimal.ZERO;
        public BigDecimal netSales = BigDecimal.ZERO;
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
            row.cgstTotal = row.cgstTotal.add(bill.getCgstTotal());
            row.sgstTotal = row.sgstTotal.add(bill.getSgstTotal());
            row.igstTotal = row.igstTotal.add(bill.getIgstTotal());
            row.taxTotal = row.taxTotal.add(bill.getTaxTotal());
            row.netSales = row.netSales.add(bill.getGrandTotal());
        }
        List<SalesSummaryRow> rows = new ArrayList<>(map.values());
        rows.sort(Comparator.comparing((SalesSummaryRow r) -> r.periodLabel).reversed());
        return rows;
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
