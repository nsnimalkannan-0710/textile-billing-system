package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.PaymentMethod;
import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.TaxPricingMode;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.BillingService.BillRequest;
import com.textilebilling.service.ReportService.SalesSummaryRow;
import com.textilebilling.storage.AppPaths;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GstSlabAndIgstTest {

    @TempDir
    Path tempDir;

    private ProductVariant createItem(AppContext ctx, String name, String category,
                                      String hsn, String barcode, String price,
                                      String savedGst, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setHsnCode(hsn);
        p.setDefaultGstRate(new BigDecimal(savedGst));
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setSize("L");
        v.setColour("Blue");
        v.setBarcode(barcode);
        v.setSellingPrice(new BigDecimal(price));
        v.setQuantityOnHand(stock);
        return ctx.getProductService().addVariant(v);
    }

    private BillItem toBillItem(AppContext ctx, ProductVariant v, int qty, String discPct) {
        var cat = ctx.getProductService().getCatalogItemByVariantId(v.getVariantId()).orElseThrow();
        BillItem item = new BillItem();
        item.setVariantId(v.getVariantId());
        item.setProductId(cat.getProduct().getProductId());
        item.setBarcode(v.getBarcode());
        item.setProductName(cat.getProduct().getName());
        item.setHsnCode(cat.getProduct().getHsnCode());
        item.setSize(v.getSize());
        item.setColour(v.getColour());
        item.setUnitPrice(v.getSellingPrice());
        item.setQuantity(qty);
        item.setDiscountPercent(new BigDecimal(discPct));
        item.setGstRate(cat.getEffectiveGstRate());
        return item;
    }

    @Test
    void exclusiveGarmentThresholdBoundaryAt2500ForChapters61And62() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.EXCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        // Exact Rs. 2,500.00 -> 5% (even when qty = 3, line total = 7,500.00)
        ProductVariant shirt62Exact = createItem(ctx, "Formal Shirt", "Shirt", "6205", "8906205000011", "2500.00", "12.00", 10);
        BillRequest req1 = new BillRequest();
        req1.items.add(toBillItem(ctx, shirt62Exact, 3, "0"));
        Bill b1 = ctx.getBillingService().calculatePreview(req1);
        assertEquals(new BigDecimal("5.00"), b1.getItems().get(0).getGstRate());
        assertEquals(new BigDecimal("375.00"), b1.getTaxTotal());
        assertEquals(new BigDecimal("7875.00"), b1.getGrandTotal());

        // Rs. 2,500.01 -> 18% (both chapter 62 and chapter 61)
        ProductVariant shirt62Over = createItem(ctx, "Premium Shirt", "Shirt", "620510", "8906205000028", "2500.01", "5.00", 10);
        ProductVariant knit61Over = createItem(ctx, "Knitted Polo", "T-Shirt", "6109", "8906109000011", "2500.01", "5.00", 10);
        BillRequest req2 = new BillRequest();
        req2.items.add(toBillItem(ctx, shirt62Over, 2, "0"));
        req2.items.add(toBillItem(ctx, knit61Over, 1, "0"));
        Bill b2 = ctx.getBillingService().calculatePreview(req2);
        assertEquals(new BigDecimal("18.00"), b2.getItems().get(0).getGstRate());
        assertEquals(new BigDecimal("18.00"), b2.getItems().get(1).getGstRate());

        // Unstitched saree (HSN 5007) priced above Rs. 2,500 MUST keep saved 5% rate
        ProductVariant saree5007 = createItem(ctx, "Silk Saree", "Saree", "5007", "8905007000011", "5000.00", "5.00", 5);
        BillRequest req3 = new BillRequest();
        req3.items.add(toBillItem(ctx, saree5007, 1, "0"));
        Bill b3 = ctx.getBillingService().calculatePreview(req3);
        assertEquals(new BigDecimal("5.00"), b3.getItems().get(0).getGstRate());
        assertEquals(new BigDecimal("250.00"), b3.getTaxTotal());
    }

    @Test
    void discountsDropGarmentTaxRateFrom18To5AfterLineAndBillDiscounts() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.EXCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        ProductVariant shirt = createItem(ctx, "Linen Shirt", "Shirt", "6205", "8906205000101", "2800.00", "18.00", 10);

        // No discount -> 18%
        BillRequest noDisc = new BillRequest();
        noDisc.items.add(toBillItem(ctx, shirt, 1, "0"));
        assertEquals(new BigDecimal("18.00"), ctx.getBillingService().calculatePreview(noDisc).getItems().get(0).getGstRate());

        // 10% line discount -> 2520.00 -> still 18%
        BillRequest line10 = new BillRequest();
        line10.items.add(toBillItem(ctx, shirt, 1, "10.00"));
        assertEquals(new BigDecimal("18.00"), ctx.getBillingService().calculatePreview(line10).getItems().get(0).getGstRate());

        // 10% line discount (2520.00) + Rs. 20 flat bill discount = 2500.00 exact -> 5%!
        BillRequest combined = new BillRequest();
        combined.items.add(toBillItem(ctx, shirt, 1, "10.00"));
        combined.billDiscountFlat = new BigDecimal("20.00");
        Bill bCombined = ctx.getBillingService().calculatePreview(combined);
        assertEquals(new BigDecimal("2500.00"), bCombined.getTaxableTotal());
        assertEquals(new BigDecimal("5.00"), bCombined.getItems().get(0).getGstRate());
        assertEquals(new BigDecimal("125.00"), bCombined.getTaxTotal());
        assertEquals(new BigDecimal("2625.00"), bCombined.getGrandTotal());

        // Bill discount percent applied across a Rs. 2,600 item (10% -> 2,340 -> 5%)
        ProductVariant trouser = createItem(ctx, "Trouser", "Trouser", "6203", "8906203000101", "2600.00", "18.00", 10);
        BillRequest billPct = new BillRequest();
        billPct.items.add(toBillItem(ctx, trouser, 1, "0"));
        billPct.billDiscountPercent = new BigDecimal("10.00");
        Bill bPct = ctx.getBillingService().calculatePreview(billPct);
        assertEquals(new BigDecimal("2340.00"), bPct.getTaxableTotal());
        assertEquals(new BigDecimal("5.00"), bPct.getItems().get(0).getGstRate());
    }

    @Test
    void inclusiveGarmentPricingHandlesLowHighAndAmbiguousBandWithoutGuessing() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.INCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        // <= 2625 -> automatic 5%
        ProductVariant lowExact = createItem(ctx, "Shirt 2625", "Shirt", "6205", "8906205000201", "2625.00", "18.00", 5);
        BillRequest rLow = new BillRequest();
        rLow.items.add(toBillItem(ctx, lowExact, 1, "0"));
        Bill bLow = ctx.getBillingService().calculatePreview(rLow);
        assertFalse(bLow.getItems().get(0).isGstChoiceRequired());
        assertEquals(new BigDecimal("5.00"), bLow.getItems().get(0).getGstRate());
        assertEquals(new BigDecimal("2500.00"), bLow.getTaxableTotal());
        assertEquals(new BigDecimal("125.00"), bLow.getTaxTotal());

        // > 2950 -> automatic 18%
        ProductVariant highOver = createItem(ctx, "Jacket 2950.01", "Jacket", "6101", "8906101000202", "2950.01", "5.00", 5);
        BillRequest rHigh = new BillRequest();
        rHigh.items.add(toBillItem(ctx, highOver, 1, "0"));
        Bill bHigh = ctx.getBillingService().calculatePreview(rHigh);
        assertFalse(bHigh.getItems().get(0).isGstChoiceRequired());
        assertEquals(new BigDecimal("18.00"), bHigh.getItems().get(0).getGstRate());

        // In between (2625.01 and 2950.00) -> MUST require cashier choice (5% or 18%)
        ProductVariant ambLow = createItem(ctx, "Kurta 2625.01", "Kurta", "6204", "8906204000203", "2625.01", "5.00", 5);
        ProductVariant ambHigh = createItem(ctx, "Kurta 2950.00", "Kurta", "6204", "8906204000204", "2950.00", "18.00", 5);

        BillRequest rAmb1 = new BillRequest();
        rAmb1.items.add(toBillItem(ctx, ambLow, 2, "0"));
        assertTrue(ctx.getBillingService().calculatePreview(rAmb1).getItems().get(0).isGstChoiceRequired());
        assertThrows(IllegalStateException.class, () -> ctx.getBillingService().completeBill(rAmb1, "Admin"));

        BillRequest rAmb2 = new BillRequest();
        rAmb2.items.add(toBillItem(ctx, ambHigh, 1, "0"));
        assertTrue(ctx.getBillingService().calculatePreview(rAmb2).getItems().get(0).isGstChoiceRequired());
        assertThrows(IllegalStateException.class, () -> ctx.getBillingService().completeBill(rAmb2, "Admin"));

        // Invalid choice (12%) is rejected
        BillRequest rInvalidChoice = new BillRequest();
        BillItem invalidItem = toBillItem(ctx, ambHigh, 1, "0");
        invalidItem.setChosenGstRate(new BigDecimal("12.00"));
        rInvalidChoice.items.add(invalidItem);
        assertTrue(ctx.getBillingService().calculatePreview(rInvalidChoice).getItems().get(0).isGstChoiceRequired());
        assertThrows(IllegalStateException.class, () -> ctx.getBillingService().completeBill(rInvalidChoice, "Admin"));

        // Valid explicit choice (5% or 18%) succeeds
        BillRequest rChoose5 = new BillRequest();
        BillItem chosen5 = toBillItem(ctx, ambLow, 1, "0");
        chosen5.setChosenGstRate(new BigDecimal("5.00"));
        rChoose5.items.add(chosen5);
        Bill bChosen5 = ctx.getBillingService().completeBill(rChoose5, "Admin");
        assertEquals(new BigDecimal("5.00"), bChosen5.getItems().get(0).getGstRate());
        assertFalse(bChosen5.getItems().get(0).isGstChoiceRequired());

        BillRequest rChoose18 = new BillRequest();
        BillItem chosen18 = toBillItem(ctx, ambHigh, 1, "0");
        chosen18.setChosenGstRate(new BigDecimal("18.00"));
        rChoose18.items.add(chosen18);
        Bill bChosen18 = ctx.getBillingService().completeBill(rChoose18, "Admin");
        assertEquals(new BigDecimal("18.00"), bChosen18.getItems().get(0).getGstRate());
        assertEquals(new BigDecimal("2500.00"), bChosen18.getTaxableTotal());
        assertEquals(new BigDecimal("450.00"), bChosen18.getTaxTotal());

        // Discount pushing inclusive 2950.00 down to 2625.00 resolves automatically to 5%
        BillRequest rDiscResolved = new BillRequest();
        rDiscResolved.items.add(toBillItem(ctx, ambHigh, 1, "0"));
        rDiscResolved.billDiscountFlat = new BigDecimal("325.00");
        Bill bDiscResolved = ctx.getBillingService().calculatePreview(rDiscResolved);
        assertFalse(bDiscResolved.getItems().get(0).isGstChoiceRequired());
        assertEquals(new BigDecimal("5.00"), bDiscResolved.getItems().get(0).getGstRate());
    }

    @Test
    void interStateUsesIgstAndIntraStateUsesCgstSgstAcrossPdfReceiptAndReports() throws Exception {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        ShopSettings s = ctx.getSettingsService().getSettings();
        s.setShopState("Tamil Nadu");
        s.setGstEnabled(true);
        s.setTaxPricingMode(TaxPricingMode.EXCLUSIVE);
        s.setRoundGrandTotal(false);
        ctx.getSettingsService().save(s);

        ProductVariant shirt = createItem(ctx, "Cotton Shirt", "Shirt", "6205", "8906205000301", "1000.00", "5.00", 20);

        // Intra-state (default placeOfSupply -> shopState)
        BillRequest intraReq = new BillRequest();
        intraReq.items.add(toBillItem(ctx, shirt, 1, "0"));
        intraReq.paymentMethod = PaymentMethod.UPI;
        Bill intra = ctx.getBillingService().completeBill(intraReq, "Admin");
        assertFalse(intra.isInterState());
        assertEquals("Tamil Nadu", intra.getPlaceOfSupply());
        assertEquals(new BigDecimal("25.00"), intra.getCgstTotal());
        assertEquals(new BigDecimal("25.00"), intra.getSgstTotal());
        assertEquals(new BigDecimal("0.00"), intra.getIgstTotal());

        // Intra-state case/whitespace insensitive
        BillRequest intraCase = new BillRequest();
        intraCase.placeOfSupply = "  tamil nadu ";
        intraCase.items.add(toBillItem(ctx, shirt, 1, "0"));
        assertFalse(ctx.getBillingService().calculatePreview(intraCase).isInterState());

        // Inter-state (Karnataka != Tamil Nadu -> IGST only)
        BillRequest interReq = new BillRequest();
        interReq.placeOfSupply = "Karnataka";
        interReq.items.add(toBillItem(ctx, shirt, 1, "0"));
        interReq.paymentMethod = PaymentMethod.CARD;
        Bill inter = ctx.getBillingService().completeBill(interReq, "Admin");
        assertTrue(inter.isInterState());
        assertEquals("Karnataka", inter.getPlaceOfSupply());
        assertEquals(new BigDecimal("0.00"), inter.getCgstTotal());
        assertEquals(new BigDecimal("0.00"), inter.getSgstTotal());
        assertEquals(new BigDecimal("50.00"), inter.getIgstTotal());
        assertEquals(new BigDecimal("50.00"), inter.getItems().get(0).getIgstAmount());
        assertEquals(new BigDecimal("0.00"), inter.getItems().get(0).getCgstAmount());
        assertEquals(new BigDecimal("0.00"), inter.getItems().get(0).getSgstAmount());

        // Thermal receipt text shows date & time, POS, and IGST (not CGST/SGST)
        String interReceipt = ctx.getInvoiceGenerator().buildThermalReceiptText(inter, s, 48);
        assertTrue(interReceipt.contains(com.textilebilling.util.ValidationUtils.DATE_TIME_FMT.format(inter.getTimestamp())));
        assertTrue(interReceipt.contains("POS: Karnataka"));
        assertTrue(interReceipt.contains("IGST:"));
        assertFalse(interReceipt.contains("CGST:"));
        assertFalse(interReceipt.contains("SGST:"));

        // A4 PDF contains Place of Supply and IGST for inter-state invoice
        try (PDDocument pdf = Loader.loadPDF(Path.of(inter.getInvoicePdfPath()).toFile())) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("Karnataka"));
            assertTrue(text.contains("IGST"));
        }

        // Reports daily summary aggregates CGST, SGST, and IGST separately
        List<SalesSummaryRow> summary = ctx.getReportService().getDailySummary(null, null);
        assertEquals(1, summary.size());
        assertEquals(new BigDecimal("25.00"), summary.get(0).cgstTotal);
        assertEquals(new BigDecimal("25.00"), summary.get(0).sgstTotal);
        assertEquals(new BigDecimal("50.00"), summary.get(0).igstTotal);
        assertEquals(new BigDecimal("100.00"), summary.get(0).taxTotal);
    }

    @Test
    void oldSavedBillsWithoutNewIgstOrGstChoiceFieldsStillLoadAndReportCorrectly() throws Exception {
        AppContext ctx = new AppContext(new AppPaths(tempDir));
        String legacySalesJson = """
                {
                  "bills": [
                    {
                      "billId": "SAL-LEGACY01",
                      "invoiceNumber": "BILL-000099",
                      "timestamp": "2026-01-15T11:30:00",
                      "cashierName": "Admin",
                      "customerName": "Old Customer",
                      "paymentMethod": "CASH",
                      "items": [
                        {
                          "variantId": "VAR-OLD1",
                          "productId": "PRD-OLD1",
                          "barcode": "8900000000001",
                          "productName": "Legacy Saree",
                          "unitPrice": 1000.00,
                          "quantity": 1,
                          "discountPercent": 0.00,
                          "discountAmount": 0.00,
                          "gstRate": 5.00,
                          "taxableAmount": 1000.00,
                          "taxAmount": 50.00,
                          "cgstAmount": 25.00,
                          "sgstAmount": 25.00,
                          "lineTotal": 1050.00
                        }
                      ],
                      "subtotal": 1000.00,
                      "lineDiscountTotal": 0.00,
                      "billDiscountPercent": 0.00,
                      "billDiscountAmount": 0.00,
                      "taxableTotal": 1000.00,
                      "taxTotal": 50.00,
                      "cgstTotal": 25.00,
                      "sgstTotal": 25.00,
                      "roundOff": 0.00,
                      "grandTotal": 1050.00,
                      "amountPaid": 1050.00,
                      "changeDue": 0.00,
                      "gstEnabled": true,
                      "taxPricingMode": "EXCLUSIVE"
                    }
                  ]
                }
                """;
        Files.writeString(ctx.getPaths().getSalesFile(), legacySalesJson, StandardCharsets.UTF_8);

        ctx.reloadAll();
        Bill loaded = ctx.getBillingService().getBillByInvoiceNumber("BILL-000099").orElseThrow();
        assertFalse(loaded.isInterState());
        assertEquals(0, BigDecimal.ZERO.compareTo(loaded.getIgstTotal()));
        assertEquals(new BigDecimal("25.00"), loaded.getCgstTotal());
        assertEquals(new BigDecimal("25.00"), loaded.getSgstTotal());
        assertEquals(0, BigDecimal.ZERO.compareTo(loaded.getItems().get(0).getIgstAmount()));
        assertFalse(loaded.getItems().get(0).isGstChoiceRequired());

        // Renders PDF and thermal receipt cleanly without crashing
        Path pdfOut = ctx.getBillingService().regenerateInvoicePdf(loaded, com.textilebilling.model.InvoiceFormat.A4_PDF);
        assertTrue(Files.exists(pdfOut));
        String receipt = ctx.getInvoiceGenerator().buildThermalReceiptText(
                loaded, ctx.getSettingsService().getSettings(), 48);
        assertTrue(receipt.contains("CGST:"));
        assertTrue(receipt.contains("SGST:"));

        // Reports work cleanly
        List<SalesSummaryRow> summary = ctx.getReportService().getDailySummary(null, null);
        assertEquals(1, summary.size());
        assertEquals(new BigDecimal("25.00"), summary.get(0).cgstTotal);
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.get(0).igstTotal));
    }
}
