package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.BillItem;
import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.BarcodeService.LookupResult;
import com.textilebilling.service.BarcodeService.Status;
import com.textilebilling.service.BillingService.BillRequest;
import com.textilebilling.storage.AppPaths;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProductAndBarcodeServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void preventsDuplicateBarcodesAndNormalizesScannerWhitespace() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        Product p = new Product();
        p.setName("Silk Saree");
        p.setCategory("Saree");
        p.setDefaultGstRate(new BigDecimal("5.00"));
        p = ctx.getProductService().addProduct(p);

        ProductVariant v1 = new ProductVariant();
        v1.setProductId(p.getProductId());
        v1.setSize("Free");
        v1.setColour("Red");
        v1.setBarcode("8909999000011");
        v1.setSellingPrice(new BigDecimal("2500.00"));
        v1.setQuantityOnHand(2);
        v1 = ctx.getProductService().addVariant(v1);

        ProductVariant dup = new ProductVariant();
        dup.setProductId(p.getProductId());
        dup.setSize("Free");
        dup.setColour("Blue");
        dup.setBarcode("  8909999000011\r\n");
        dup.setSellingPrice(new BigDecimal("2500.00"));
        dup.setQuantityOnHand(1);
        assertThrows(IllegalArgumentException.class, () -> ctx.getProductService().addVariant(dup));

        // Scanner input with trailing CR/LF and manual input use the exact same lookup
        LookupResult scanRes = ctx.getBarcodeService().lookupForBilling("8909999000011\r\n", 0);
        LookupResult manualRes = ctx.getBarcodeService().lookupForBilling("8909999000011", 0);
        assertEquals(Status.FOUND, scanRes.getStatus());
        assertEquals(Status.FOUND, manualRes.getStatus());
        assertEquals(v1.getVariantId(), scanRes.getItem().getVariant().getVariantId());
        assertEquals(scanRes.getItem().getVariant().getVariantId(),
                manualRes.getItem().getVariant().getVariantId());

        // Unknown barcode returns NOT_FOUND without throwing
        assertEquals(Status.NOT_FOUND, ctx.getBarcodeService().lookupForBilling("0000000000000", 0).getStatus());

        // Cart qty >= stock returns OUT_OF_STOCK
        assertEquals(Status.OUT_OF_STOCK, ctx.getBarcodeService().lookupForBilling("8909999000011", 2).getStatus());

        // Fallback search by name finds the saree
        assertEquals(1, ctx.getBarcodeService().searchFallback("silk").size());

        // ZXing barcode image generation
        BufferedImage img = ctx.getBarcodeService().generateBarcodeImage("8909999000011", 240, 60);
        assertNotNull(img);
        assertTrue(img.getWidth() >= 120);
    }

    @Test
    void soldVariantCannotBeDeletedButCanBeDeactivated() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        Product p = new Product();
        p.setName("Linen Shirt");
        p.setCategory("Shirt");
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setBarcode("8905555000012");
        v.setSellingPrice(new BigDecimal("1200.00"));
        v.setQuantityOnHand(5);
        v = ctx.getProductService().addVariant(v);

        BillRequest req = new BillRequest();
        BillItem item = new BillItem();
        item.setVariantId(v.getVariantId());
        item.setProductId(p.getProductId());
        item.setBarcode(v.getBarcode());
        item.setProductName(p.getName());
        item.setUnitPrice(v.getSellingPrice());
        item.setQuantity(1);
        req.items.add(item);
        ctx.getBillingService().completeBill(req, "Admin");

        String vid = v.getVariantId();
        assertThrows(IllegalStateException.class, () -> ctx.getProductService().deleteVariant(vid));

        ctx.getProductService().setVariantActive(vid, false);
        assertEquals(Status.INACTIVE, ctx.getBarcodeService().lookupForBilling("8905555000012", 0).getStatus());
    }

    @Test
    void variantDiscountPercentCalculatesAfterDiscountPriceAndValidatesRange() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        Product p = new Product();
        p.setName("Cotton Kurti");
        p.setCategory("Kurti");
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setBarcode("8904444000013");
        v.setPurchasePrice(new BigDecimal("500.00"));
        v.setSellingPrice(new BigDecimal("1000.00"));
        v.setDiscountPercent(new BigDecimal("15.00"));
        v.setQuantityOnHand(4);
        v = ctx.getProductService().addVariant(v);

        assertEquals(new BigDecimal("850.00"), v.getPriceAfterDiscount());

        // Persists across reload
        AppContext reloaded = new AppContext(new AppPaths(tempDir));
        ProductVariant loaded = reloaded.getProductService().getVariantById(v.getVariantId()).orElseThrow();
        assertEquals(0, new BigDecimal("15.00").compareTo(loaded.getDiscountPercent()));
        assertEquals(new BigDecimal("850.00"), loaded.getPriceAfterDiscount());

        // Updates discount cleanly
        loaded.setDiscountPercent(new BigDecimal("25.50"));
        ProductVariant updated = reloaded.getProductService().updateVariant(loaded);
        assertEquals(new BigDecimal("745.00"), updated.getPriceAfterDiscount());

        // Rejects discount > 100% or < 0%
        ProductVariant tooHigh = new ProductVariant();
        tooHigh.setProductId(p.getProductId());
        tooHigh.setBarcode("8904444000020");
        tooHigh.setSellingPrice(new BigDecimal("1000.00"));
        tooHigh.setDiscountPercent(new BigDecimal("101.00"));
        assertThrows(IllegalArgumentException.class, () -> reloaded.getProductService().addVariant(tooHigh));

        ProductVariant negative = new ProductVariant();
        negative.setProductId(p.getProductId());
        negative.setBarcode("8904444000037");
        negative.setSellingPrice(new BigDecimal("1000.00"));
        negative.setDiscountPercent(new BigDecimal("-5.00"));
        assertThrows(IllegalArgumentException.class, () -> reloaded.getProductService().addVariant(negative));
    }

    @Test
    void barcodeLabelUsesTwoLinesAboveBarcodeAndCodeBelow() throws Exception {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        var settings = ctx.getSettingsService().getSettings();
        settings.setShopName("Sri");
        ctx.getSettingsService().save(settings);

        Product p = new Product();
        p.setName("shirt");
        p.setCategory("Shirt");
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setSize("M");
        v.setColour("White");
        v.setBarcode("10001");
        v.setSellingPrice(new BigDecimal("500.00"));
        v.setQuantityOnHand(5);
        v = ctx.getProductService().addVariant(v);

        var cat = ctx.getProductService().getCatalogItemByVariantId(v.getVariantId()).orElseThrow();
        Path pdfOut = tempDir.resolve("barcodes").resolve("label_10001.pdf");
        ctx.getInvoiceGenerator().generateBarcodeLabelSheet(
                java.util.Collections.singletonList(cat), 1, settings, ctx.getBarcodeService(), pdfOut);

        try (org.apache.pdfbox.pdmodel.PDDocument doc = org.apache.pdfbox.Loader.loadPDF(pdfOut.toFile())) {
            String text = new org.apache.pdfbox.text.PDFTextStripper().getText(doc);
            String[] lines = text.trim().split("\\R");
            assertEquals(3, lines.length, "Expected shop name, product+size+price, and barcode text lines: " + text);
            assertEquals("Sri", lines[0].trim());
            assertEquals("shirt | M | Rs. 500.00", lines[1].trim());
            assertEquals("10001", lines[2].trim());
        }
    }
}
