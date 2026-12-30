package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.TaxPricingMode;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.BillingService.BillRequest;
import com.textilebilling.service.ReportService.ProfitDetailReport;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.SalesData;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProfitReportTest {

    @TempDir
    Path tempDir;

    private ProductVariant addVariant(AppContext ctx, String name, String barcode,
                                      String cost, String selling, String gst, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setCategory("Shirt");
        p.setHsnCode("6205");
        p.setDefaultGstRate(new BigDecimal(gst));
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setSize("M");
        v.setColour("White");
        v.setBarcode(barcode);
        v.setPurchasePrice(new BigDecimal(cost));
        v.setSellingPrice(new BigDecimal(selling));
        v.setQuantityOnHand(stock);
        return ctx.getProductService().addVariant(v);
    }

    private BillItem toItem(AppContext ctx, ProductVariant v, int qty, String discPct, boolean includeCost) {
        var cat = ctx.getProductService().getCatalogItemByVariantId(v.getVariantId()).orElseThrow();
        BillItem item = new BillItem();
        item.setVariantId(v.getVariantId());
        item.setProductId(cat.getProduct().getProductId());
        item.setBarcode(v.getBarcode());
        item.setProductName(cat.getProduct().getName());
        item.setHsnCode(cat.getProduct().getHsnCode());
        item.setSize(v.getSize());
        item.setColour(v.getColour());
        if (includeCost) {
            item.setCostPrice(v.getPurchasePrice());
        }
        item.setUnitPrice(v.getSellingPrice());
        item.setQuantity(qty);
        item.setDiscountPercent(new BigDecimal(discPct));
        item.setGstRate(cat.getEffectiveGstRate());
        return item;
    }

    @Test
    void singleDayAndTwoDayProfitReportsCalculateExactProfitAndPreserveSaleTimeCost() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.EXCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        ProductVariant shirt = addVariant(ctx, "Cotton Shirt", "8901110000011", "600.00", "1000.00", "5.00", 10);

        // Day 1 sale: 2 pcs @ 1000, 10% disc => taxable 1800, GST 90, grand total 1890, cost 1200, profit 600
        BillRequest req1 = new BillRequest();
        req1.items.add(toItem(ctx, shirt, 2, "10.00", true));
        Bill b1 = ctx.getBillingService().completeBill(req1, "Admin");

        // Day 2 sale: 1 pc @ 1000, no disc => taxable 1000, GST 50, grand total 1050, cost 600, profit 400
        BillRequest req2 = new BillRequest();
        req2.items.add(toItem(ctx, shirt, 1, "0.00", true));
        Bill b2 = ctx.getBillingService().completeBill(req2, "Admin");

        // Move b1 back 1 day so we have two distinct dates
        LocalDate day2 = LocalDate.now();
        LocalDate day1 = day2.minusDays(1);
        SalesData sales = ctx.getStorage().readStrict(ctx.getPaths().getSalesFile(), SalesData.class);
        for (Bill b : sales.getBills()) {
            if (b.getInvoiceNumber().equals(b1.getInvoiceNumber())) {
                b.setTimestamp(LocalDateTime.of(day1, b.getTimestamp().toLocalTime()));
            } else if (b.getInvoiceNumber().equals(b2.getInvoiceNumber())) {
                b.setTimestamp(LocalDateTime.of(day2, b.getTimestamp().toLocalTime()));
            }
        }
        ctx.getStorage().writeAtomic(ctx.getPaths().getSalesFile(), sales);
        ctx.reloadAll();

        // Change product cost price AFTER sales — historical profit MUST NOT drift!
        shirt.setPurchasePrice(new BigDecimal("900.00"));
        ctx.getProductService().updateVariant(shirt);

        // Single day report (day 1)
        ProfitDetailReport day1Report = ctx.getReportService().getProfitReport(day1, day1);
        assertEquals(1, day1Report.billCount);
        assertEquals(2, day1Report.itemsSold);
        assertEquals(new BigDecimal("1890.00"), day1Report.totalSales);
        assertEquals(new BigDecimal("1800.00"), day1Report.taxableSales);
        assertEquals(new BigDecimal("1200.00"), day1Report.totalCost);
        assertEquals(new BigDecimal("600.00"), day1Report.totalProfit);
        assertEquals(new BigDecimal("33.33"), day1Report.marginPercent);
        assertFalse(day1Report.hasEstimatedCostItems);
        assertEquals(1, day1Report.lines.size());

        // Two-day combined report (day 1 to day 2)
        ProfitDetailReport twoDay = ctx.getReportService().getProfitReport(day1, day2);
        assertEquals(2, twoDay.billCount);
        assertEquals(3, twoDay.itemsSold);
        assertEquals(new BigDecimal("2940.00"), twoDay.totalSales);
        assertEquals(new BigDecimal("2800.00"), twoDay.taxableSales);
        assertEquals(new BigDecimal("1800.00"), twoDay.totalCost);
        assertEquals(new BigDecimal("1000.00"), twoDay.totalProfit);
        assertEquals(new BigDecimal("35.71"), twoDay.marginPercent);
        assertEquals(2, twoDay.dailyBreakdown.size());
        assertEquals(2, twoDay.lines.size());
    }

    @Test
    void legacyBillWithoutSavedCostPriceFallsBackToCurrentCatalogCost() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ProductVariant saree = addVariant(ctx, "Silk Saree", "8901110000028", "700.00", "1000.00", "5.00", 5);

        BillRequest req = new BillRequest();
        req.items.add(toItem(ctx, saree, 1, "0.00", false)); // no costPrice saved
        ctx.getBillingService().completeBill(req, "Admin");

        LocalDate today = LocalDate.now();
        ProfitDetailReport report = ctx.getReportService().getProfitReport(today, today);
        assertTrue(report.hasEstimatedCostItems);
        assertEquals(new BigDecimal("700.00"), report.totalCost);
        assertEquals(new BigDecimal("300.00"), report.totalProfit);
        assertEquals(new BigDecimal("30.00"), report.marginPercent);
    }
}
