package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.PaymentMethod;
import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.StockMovementType;
import com.textilebilling.model.TaxPricingMode;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.BillingService.BillRequest;
import com.textilebilling.storage.AppPaths;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BillingServiceTest {

    @TempDir
    Path tempDir;

    private ProductVariant createShirt(AppContext ctx, String barcode, String price, String gstRate, int stock) {
        Product p = new Product();
        p.setName("Cotton Formal Shirt");
        p.setCategory("Shirt");
        p.setBrand("Raymond");
        p.setDefaultGstRate(new BigDecimal(gstRate));
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setSize("L");
        v.setColour("White");
        v.setBarcode(barcode);
        v.setPurchasePrice(new BigDecimal("600.00"));
        v.setSellingPrice(new BigDecimal(price));
        v.setQuantityOnHand(stock);
        v.setLowStockThreshold(3);
        v = ctx.getProductService().addVariant(v);
        if (stock > 0) {
            ctx.getInventoryService().recordOpeningStock(v.getVariantId(), stock, "tester");
        }
        return v;
    }

    private BillItem toItem(AppContext ctx, ProductVariant v, int qty, String discPct) {
        var cat = ctx.getProductService().getCatalogItemByVariantId(v.getVariantId()).orElseThrow();
        BillItem item = new BillItem();
        item.setVariantId(v.getVariantId());
        item.setProductId(cat.getProduct().getProductId());
        item.setBarcode(v.getBarcode());
        item.setProductName(cat.getProduct().getName());
        item.setSize(v.getSize());
        item.setColour(v.getColour());
        item.setUnitPrice(v.getSellingPrice());
        item.setQuantity(qty);
        item.setDiscountPercent(new BigDecimal(discPct));
        item.setGstRate(cat.getEffectiveGstRate());
        return item;
    }

    @Test
    void taxExclusiveCalculationAndCompletionDeductsStockAndSavesSeparateFiles() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.EXCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        ProductVariant v = createShirt(ctx, "8901111111111", "1000.00", "5.00", 10);

        BillRequest req = new BillRequest();
        req.items.add(toItem(ctx, v, 2, "10.00")); // Gross 2000, Disc 200, Taxable 1800, GST 90, Total 1890
        req.paymentMethod = PaymentMethod.CASH;
        req.amountPaid = new BigDecimal("2000.00");

        // Preview MUST NOT reduce stock
        Bill preview = ctx.getBillingService().calculatePreview(req);
        assertEquals(new BigDecimal("2000.00"), preview.getSubtotal());
        assertEquals(new BigDecimal("200.00"), preview.getLineDiscountTotal());
        assertEquals(new BigDecimal("1800.00"), preview.getTaxableTotal());
        assertEquals(new BigDecimal("90.00"), preview.getTaxTotal());
        assertEquals(new BigDecimal("45.00"), preview.getCgstTotal());
        assertEquals(new BigDecimal("45.00"), preview.getSgstTotal());
        assertEquals(new BigDecimal("1890.00"), preview.getGrandTotal());
        assertEquals(new BigDecimal("110.00"), preview.getChangeDue());
        assertEquals(10, ctx.getProductService().getVariantById(v.getVariantId()).orElseThrow().getQuantityOnHand());

        // Complete bill MUST reduce stock and create individual PDF + JSON files
        Bill completed = ctx.getBillingService().completeBill(req, "Admin");
        assertEquals("BILL-000001", completed.getInvoiceNumber());
        assertEquals(8, ctx.getProductService().getVariantById(v.getVariantId()).orElseThrow().getQuantityOnHand());
        assertTrue(Files.exists(ctx.getPaths().getBillJsonFile("BILL-000001")));
        assertTrue(Files.exists(ctx.getPaths().getBillPdfFile("BILL-000001")));
        assertEquals(1, ctx.getBillingService().getAllBills().size());
        assertEquals(1, ctx.getInventoryService().getStockHistory("BILL-000001").size());
        assertEquals(StockMovementType.SALE,
                ctx.getInventoryService().getStockHistory("BILL-000001").get(0).getType());

        // Verify persistence across simulated app restart
        AppContext reloaded = new AppContext(new AppPaths(tempDir));
        assertEquals(8, reloaded.getProductService().getVariantById(v.getVariantId()).orElseThrow().getQuantityOnHand());
        assertTrue(reloaded.getBillingService().getBillByInvoiceNumber("BILL-000001").isPresent());
    }

    @Test
    void taxInclusiveCalculationWorksCorrectly() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.INCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        ProductVariant v = createShirt(ctx, "8902222222222", "1050.00", "5.00", 5);
        BillRequest req = new BillRequest();
        req.items.add(toItem(ctx, v, 1, "0"));

        Bill preview = ctx.getBillingService().calculatePreview(req);
        assertEquals(new BigDecimal("1000.00"), preview.getTaxableTotal());
        assertEquals(new BigDecimal("50.00"), preview.getTaxTotal());
        assertEquals(new BigDecimal("1050.00"), preview.getGrandTotal());
    }

    @Test
    void cannotCompleteBillWhenStockInsufficientAcrossDuplicateLines() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ProductVariant v = createShirt(ctx, "8903333333333", "500.00", "5.00", 3);

        BillRequest req = new BillRequest();
        req.items.add(toItem(ctx, v, 2, "0"));
        req.items.add(toItem(ctx, v, 2, "0")); // Total 4 > stock 3

        assertThrows(IllegalStateException.class, () -> ctx.getBillingService().completeBill(req, "Admin"));
        assertEquals(3, ctx.getProductService().getVariantById(v.getVariantId()).orElseThrow().getQuantityOnHand());
        assertTrue(ctx.getBillingService().getAllBills().isEmpty());
    }
}
