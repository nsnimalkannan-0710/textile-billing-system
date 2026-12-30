package com.textilebilling.invoice;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.service.BarcodeService;
import com.textilebilling.util.ValidationUtils;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/**
 * Generates print-ready A4 PDF invoices, 80mm/58mm thermal receipt PDFs,
 * plain-text thermal receipts, and printable barcode label sheets using Apache PDFBox 3.x.
 */
public class InvoiceGenerator {
    private static final PDType1Font FONT_REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font FONT_BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final PDType1Font FONT_MONO = new PDType1Font(Standard14Fonts.FontName.COURIER);
    private static final PDType1Font FONT_MONO_BOLD = new PDType1Font(Standard14Fonts.FontName.COURIER_BOLD);

    public Path generateA4Invoice(Bill bill, ShopSettings settings, Path outputFile) {
        try {
            if (outputFile.getParent() != null) {
                Files.createDirectories(outputFile.getParent());
            }
            try (PDDocument doc = new PDDocument()) {
                final float margin = 40f;
                final float pageWidth = PDRectangle.A4.getWidth();
                final float pageHeight = PDRectangle.A4.getHeight();
                final float contentWidth = pageWidth - (2 * margin);
                final String cur = pdfSafeCurrency(settings.getCurrencySymbol());

                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                PDPageContentStream cs = new PDPageContentStream(doc, page);
                float y = pageHeight - margin;

                // Header band
                cs.setNonStrokingColor(30f / 255f, 41f / 255f, 59f / 255f);
                cs.addRect(margin, y - 58f, contentWidth, 58f);
                cs.fill();

                cs.setNonStrokingColor(1f, 1f, 1f);
                drawText(cs, FONT_BOLD, 16, margin + 14, y - 24, safe(settings.getShopName()));
                drawText(cs, FONT_REGULAR, 9, margin + 14, y - 39, safe(settings.getAddressLine1()));
                drawText(cs, FONT_REGULAR, 9, margin + 14, y - 50,
                        joinNonBlank(" | ", safe(settings.getAddressLine2()),
                                isBlank(settings.getPhone()) ? "" : "Ph: " + safe(settings.getPhone())));

                String title = bill.isGstEnabled() ? "TAX INVOICE" : "RETAIL INVOICE";
                drawRightText(cs, FONT_BOLD, 14, margin + contentWidth - 14, y - 24, title);
                drawRightText(cs, FONT_REGULAR, 9, margin + contentWidth - 14, y - 40,
                        isBlank(settings.getGstin()) ? "" : "GSTIN: " + safe(settings.getGstin()));
                if (!isBlank(settings.getEmail())) {
                    drawRightText(cs, FONT_REGULAR, 8, margin + contentWidth - 14, y - 51, safe(settings.getEmail()));
                }

                y -= 72f;
                cs.setNonStrokingColor(0.1f, 0.1f, 0.1f);

                // Metadata box
                cs.setStrokingColor(0.82f, 0.85f, 0.88f);
                cs.addRect(margin, y - 58f, contentWidth, 58f);
                cs.stroke();

                drawText(cs, FONT_BOLD, 9.5f, margin + 10, y - 16, "Invoice No: ");
                drawText(cs, FONT_REGULAR, 9.5f, margin + 72, y - 16, safe(bill.getInvoiceNumber()));
                drawText(cs, FONT_BOLD, 9.5f, margin + 10, y - 30, "Date/Time: ");
                drawText(cs, FONT_REGULAR, 9.5f, margin + 72, y - 30,
                        bill.getTimestamp() != null ? ValidationUtils.DATE_TIME_FMT.format(bill.getTimestamp()) : "-");
                drawText(cs, FONT_BOLD, 9.5f, margin + 10, y - 43, "Cashier: ");
                drawText(cs, FONT_REGULAR, 9.5f, margin + 72, y - 43, safe(bill.getCashierName()));
                drawText(cs, FONT_BOLD, 9.5f, margin + 10, y - 55, "Shop State: ");
                drawText(cs, FONT_REGULAR, 9.5f, margin + 72, y - 55,
                        isBlank(bill.getShopState()) ? (isBlank(settings.getShopState()) ? "-" : safe(settings.getShopState())) : safe(bill.getShopState()));

                float rightCol = margin + contentWidth / 2f + 10;
                drawText(cs, FONT_BOLD, 9.5f, rightCol, y - 16, "Customer: ");
                drawText(cs, FONT_REGULAR, 9.5f, rightCol + 78, y - 16,
                        isBlank(bill.getCustomerName()) ? "Walk-in Customer" : safe(bill.getCustomerName()));
                drawText(cs, FONT_BOLD, 9.5f, rightCol, y - 30, "Phone: ");
                drawText(cs, FONT_REGULAR, 9.5f, rightCol + 78, y - 30,
                        isBlank(bill.getCustomerPhone()) ? "-" : safe(bill.getCustomerPhone()));
                drawText(cs, FONT_BOLD, 9.5f, rightCol, y - 43, "Payment: ");
                String payLabel = bill.getPaymentMethod().getDisplayName()
                        + (isBlank(bill.getPaymentReference()) ? "" : " (" + safe(bill.getPaymentReference()) + ")");
                drawText(cs, FONT_REGULAR, 9.5f, rightCol + 78, y - 43, payLabel);
                drawText(cs, FONT_BOLD, 9.5f, rightCol, y - 55, "Place of Supply: ");
                String posLabel = isBlank(bill.getPlaceOfSupply())
                        ? (isBlank(settings.getShopState()) ? "-" : safe(settings.getShopState()))
                        : safe(bill.getPlaceOfSupply());
                drawText(cs, FONT_REGULAR, 9.5f, rightCol + 88, y - 55,
                        posLabel + (bill.isGstEnabled() && bill.isInterState() ? " (IGST)" : ""));

                y -= 72f;

                // Item table columns (sum = contentWidth = 515.27)
                float[] colWidths = {26f, 165f, 70f, 32f, 52f, 44f, 36f, 42f, 48.27f};
                String[] headers = {"#", "Item Description", "Size/Colour", "Qty", "Rate", "Disc", "GST%", "Tax", "Total"};

                y = drawA4TableHeader(cs, margin, y, contentWidth, colWidths, headers);

                int idx = 1;
                for (BillItem item : bill.getItems()) {
                    if (y < 140f) {
                        cs.close();
                        page = new PDPage(PDRectangle.A4);
                        doc.addPage(page);
                        cs = new PDPageContentStream(doc, page);
                        y = pageHeight - margin;
                        y = drawA4TableHeader(cs, margin, y, contentWidth, colWidths, headers);
                    }

                    float rowH = 19f;
                    if (idx % 2 == 0) {
                        cs.setNonStrokingColor(0.97f, 0.98f, 0.99f);
                        cs.addRect(margin, y - rowH, contentWidth, rowH);
                        cs.fill();
                    }
                    cs.setNonStrokingColor(0.12f, 0.14f, 0.18f);

                    String variant = joinNonBlank(" / ", safe(item.getSize()), safe(item.getColour()));
                    String nameText = truncate(safe(item.getProductName()), 32);
                    float x = margin;
                    drawText(cs, FONT_REGULAR, 8.5f, x + 5, y - 13, String.valueOf(idx));
                    x += colWidths[0];
                    drawText(cs, FONT_REGULAR, 8.5f, x + 4, y - 13, nameText);
                    x += colWidths[1];
                    drawText(cs, FONT_REGULAR, 8f, x + 4, y - 13, truncate(variant, 14));
                    x += colWidths[2];
                    drawRightText(cs, FONT_REGULAR, 8.5f, x + colWidths[3] - 4, y - 13, String.valueOf(item.getQuantity()));
                    x += colWidths[3];
                    drawRightText(cs, FONT_REGULAR, 8.5f, x + colWidths[4] - 4, y - 13, ValidationUtils.formatPlainMoney(item.getUnitPrice()));
                    x += colWidths[4];
                    drawRightText(cs, FONT_REGULAR, 8.5f, x + colWidths[5] - 4, y - 13, ValidationUtils.formatPlainMoney(item.getDiscountAmount()));
                    x += colWidths[5];
                    drawRightText(cs, FONT_REGULAR, 8.5f, x + colWidths[6] - 4, y - 13,
                            bill.isGstEnabled() ? stripTrailingZero(item.getGstRate()) + "%" : "-");
                    x += colWidths[6];
                    drawRightText(cs, FONT_REGULAR, 8.5f, x + colWidths[7] - 4, y - 13,
                            bill.isGstEnabled() ? ValidationUtils.formatPlainMoney(item.getTaxAmount()) : "-");
                    x += colWidths[7];
                    drawRightText(cs, FONT_BOLD, 8.5f, x + colWidths[8] - 4, y - 13, ValidationUtils.formatPlainMoney(item.getLineTotal()));

                    cs.setStrokingColor(0.90f, 0.92f, 0.94f);
                    cs.moveTo(margin, y - rowH);
                    cs.lineTo(margin + contentWidth, y - rowH);
                    cs.stroke();

                    y -= rowH;
                    idx++;
                }

                y -= 14f;
                if (y < 150f) {
                    cs.close();
                    page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = pageHeight - margin;
                }

                // Bottom section: GST summary (left) & totals box (right)
                float leftW = 285f;
                float totalsX = margin + leftW + 18f;
                float totalsW = contentWidth - leftW - 18f;

                float bottomStartY = y;
                if (bill.isGstEnabled() && bill.getTaxTotal().compareTo(BigDecimal.ZERO) > 0) {
                    String supplyType = bill.isInterState() ? "Inter-State / IGST" : "Intra-State / CGST+SGST";
                    drawText(cs, FONT_BOLD, 9, margin, y - 10,
                            "GST Tax Breakdown (" + bill.getTaxPricingMode().name() + " - " + supplyType + ")");
                    y -= 16f;
                    Map<BigDecimal, BigDecimal[]> slabs = buildGstSlabSummary(bill);
                    if (bill.isInterState()) {
                        float[] gCols = {58f, 80f, 72f, 75f};
                        String[] gHeaders = {"Rate", "Taxable", "IGST", "Total Tax"};
                        cs.setNonStrokingColor(0.93f, 0.95f, 0.97f);
                        cs.addRect(margin, y - 16f, leftW, 16f);
                        cs.fill();
                        cs.setNonStrokingColor(0.1f, 0.1f, 0.1f);
                        float gx = margin;
                        for (int i = 0; i < gHeaders.length; i++) {
                            if (i == 0) {
                                drawText(cs, FONT_BOLD, 7.8f, gx + 4, y - 11, gHeaders[i]);
                            } else {
                                drawRightText(cs, FONT_BOLD, 7.8f, gx + gCols[i] - 4, y - 11, gHeaders[i]);
                            }
                            gx += gCols[i];
                        }
                        y -= 16f;

                        for (Map.Entry<BigDecimal, BigDecimal[]> entry : slabs.entrySet()) {
                            gx = margin;
                            BigDecimal[] vals = entry.getValue();
                            drawText(cs, FONT_REGULAR, 8f, gx + 4, y - 11, stripTrailingZero(entry.getKey()) + "%");
                            gx += gCols[0];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[1] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[0]));
                            gx += gCols[1];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[2] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[3]));
                            gx += gCols[2];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[3] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[4]));
                            y -= 15f;
                        }
                    } else {
                        float[] gCols = {48f, 65f, 56f, 56f, 60f};
                        String[] gHeaders = {"Rate", "Taxable", "CGST", "SGST", "Total Tax"};
                        cs.setNonStrokingColor(0.93f, 0.95f, 0.97f);
                        cs.addRect(margin, y - 16f, leftW, 16f);
                        cs.fill();
                        cs.setNonStrokingColor(0.1f, 0.1f, 0.1f);
                        float gx = margin;
                        for (int i = 0; i < gHeaders.length; i++) {
                            if (i == 0) {
                                drawText(cs, FONT_BOLD, 7.8f, gx + 4, y - 11, gHeaders[i]);
                            } else {
                                drawRightText(cs, FONT_BOLD, 7.8f, gx + gCols[i] - 4, y - 11, gHeaders[i]);
                            }
                            gx += gCols[i];
                        }
                        y -= 16f;

                        for (Map.Entry<BigDecimal, BigDecimal[]> entry : slabs.entrySet()) {
                            gx = margin;
                            BigDecimal[] vals = entry.getValue();
                            drawText(cs, FONT_REGULAR, 8f, gx + 4, y - 11, stripTrailingZero(entry.getKey()) + "%");
                            gx += gCols[0];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[1] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[0]));
                            gx += gCols[1];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[2] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[1]));
                            gx += gCols[2];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[3] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[2]));
                            gx += gCols[3];
                            drawRightText(cs, FONT_REGULAR, 8f, gx + gCols[4] - 4, y - 11, ValidationUtils.formatPlainMoney(vals[4]));
                            y -= 15f;
                        }
                    }
                }

                // Totals box on right
                float ty = bottomStartY;
                ty = drawTotalRow(cs, totalsX, totalsW, ty, "Subtotal", formatPdfMoney(bill.getSubtotal(), cur), false);
                if (bill.getLineDiscountTotal().compareTo(BigDecimal.ZERO) > 0) {
                    ty = drawTotalRow(cs, totalsX, totalsW, ty, "Line Discounts", "- " + formatPdfMoney(bill.getLineDiscountTotal(), cur), false);
                }
                if (bill.getBillDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                    ty = drawTotalRow(cs, totalsX, totalsW, ty, "Bill Discount", "- " + formatPdfMoney(bill.getBillDiscountAmount(), cur), false);
                }
                if (bill.isGstEnabled()) {
                    ty = drawTotalRow(cs, totalsX, totalsW, ty, "Taxable Value", formatPdfMoney(bill.getTaxableTotal(), cur), false);
                    if (bill.isInterState()) {
                        ty = drawTotalRow(cs, totalsX, totalsW, ty, "IGST", formatPdfMoney(bill.getIgstTotal(), cur), false);
                    } else {
                        ty = drawTotalRow(cs, totalsX, totalsW, ty, "CGST", formatPdfMoney(bill.getCgstTotal(), cur), false);
                        ty = drawTotalRow(cs, totalsX, totalsW, ty, "SGST", formatPdfMoney(bill.getSgstTotal(), cur), false);
                    }
                }
                if (bill.getRoundOff().compareTo(BigDecimal.ZERO) != 0) {
                    ty = drawTotalRow(cs, totalsX, totalsW, ty, "Round Off", formatPdfMoney(bill.getRoundOff(), cur), false);
                }

                ty -= 4f;
                cs.setNonStrokingColor(15f / 255f, 118f / 255f, 110f / 255f);
                cs.addRect(totalsX, ty - 24f, totalsW, 24f);
                cs.fill();
                cs.setNonStrokingColor(1f, 1f, 1f);
                drawText(cs, FONT_BOLD, 10.5f, totalsX + 8, ty - 16, "GRAND TOTAL");
                drawRightText(cs, FONT_BOLD, 11f, totalsX + totalsW - 8, ty - 16, formatPdfMoney(bill.getGrandTotal(), cur));
                ty -= 28f;

                cs.setNonStrokingColor(0.15f, 0.15f, 0.15f);
                ty = drawTotalRow(cs, totalsX, totalsW, ty, "Paid (" + bill.getPaymentMethod().getDisplayName() + ")",
                        formatPdfMoney(bill.getAmountPaid(), cur), false);
                if (bill.getChangeDue().compareTo(BigDecimal.ZERO) > 0) {
                    ty = drawTotalRow(cs, totalsX, totalsW, ty, "Change Returned",
                            formatPdfMoney(bill.getChangeDue(), cur), true);
                }

                // Footer
                float footerY = Math.min(y, ty) - 24f;
                if (footerY < 60f) {
                    footerY = 60f;
                }
                cs.setStrokingColor(0.82f, 0.85f, 0.88f);
                cs.moveTo(margin, footerY + 12f);
                cs.lineTo(margin + contentWidth, footerY + 12f);
                cs.stroke();

                String footer = safe(settings.getReceiptFooter());
                for (String line : wrapText(footer, 95)) {
                    drawCenteredText(cs, FONT_REGULAR, 8.5f, pageWidth / 2f, footerY, line);
                    footerY -= 12f;
                }
                drawCenteredText(cs, FONT_REGULAR, 7.5f, pageWidth / 2f, 28f,
                        "This is a computer-generated invoice. Thank you for your business!");

                cs.close();
                doc.save(outputFile.toFile());
            }
            return outputFile;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate A4 PDF invoice: " + ex.getMessage(), ex);
        }
    }

    public Path generateThermalPdf(Bill bill, ShopSettings settings, Path outputFile, int widthMm) {
        try {
            if (outputFile.getParent() != null) {
                Files.createDirectories(outputFile.getParent());
            }
            int charsPerLine = widthMm <= 58 ? 32 : 44;
            List<String> lines = buildThermalReceiptLines(bill, settings, charsPerLine);

            float pageWidth = widthMm * 2.83465f;
            float lineHeight = 10.5f;
            float marginY = 16f;
            float pageHeight = Math.max(220f, (lines.size() * lineHeight) + (marginY * 2) + 20f);
            float fontSize = widthMm <= 58 ? 6.8f : 7.8f;

            try (PDDocument doc = new PDDocument()) {
                PDPage page = new PDPage(new PDRectangle(pageWidth, pageHeight));
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    float y = pageHeight - marginY;
                    cs.setNonStrokingColor(0f, 0f, 0f);
                    for (String line : lines) {
                        boolean bold = line.startsWith("TOTAL:") || line.contains("GRAND TOTAL")
                                || line.equals(safe(settings.getShopName()).toUpperCase());
                        drawText(cs, bold ? FONT_MONO_BOLD : FONT_MONO, fontSize, 8f, y, pdfSafeText(line));
                        y -= lineHeight;
                    }
                }
                doc.save(outputFile.toFile());
            }
            return outputFile;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate thermal receipt PDF: " + ex.getMessage(), ex);
        }
    }

    public String buildThermalReceiptText(Bill bill, ShopSettings settings, int charsPerLine) {
        return String.join(System.lineSeparator(), buildThermalReceiptLines(bill, settings, charsPerLine));
    }

    public List<String> buildThermalReceiptLines(Bill bill, ShopSettings settings, int width) {
        List<String> lines = new ArrayList<>();
        String rule = "-".repeat(width);
        String dRule = "=".repeat(width);
        String cur = pdfSafeCurrency(settings.getCurrencySymbol());

        lines.add(center(safe(settings.getShopName()).toUpperCase(), width));
        if (!isBlank(settings.getAddressLine1())) {
            lines.add(center(safe(settings.getAddressLine1()), width));
        }
        if (!isBlank(settings.getAddressLine2())) {
            lines.add(center(safe(settings.getAddressLine2()), width));
        }
        if (!isBlank(settings.getPhone())) {
            lines.add(center("Ph: " + safe(settings.getPhone()), width));
        }
        if (!isBlank(settings.getGstin())) {
            lines.add(center("GSTIN: " + safe(settings.getGstin()), width));
        }
        lines.add(dRule);
        String billLine = "Bill: " + safe(bill.getInvoiceNumber());
        String dateTime = bill.getTimestamp() != null
                ? ValidationUtils.DATE_TIME_FMT.format(bill.getTimestamp()) : "";
        if (!dateTime.isEmpty() && billLine.length() + dateTime.length() + 1 <= width) {
            lines.add(leftRight(billLine, dateTime, width));
        } else {
            lines.add(billLine);
            if (!dateTime.isEmpty()) {
                lines.add("Date: " + dateTime);
            }
        }
        if (!isBlank(bill.getCustomerName())) {
            lines.add("Cust: " + truncate(safe(bill.getCustomerName()), width - 6));
        }
        if (!isBlank(bill.getPlaceOfSupply())) {
            lines.add("POS: " + truncate(safe(bill.getPlaceOfSupply()), width - 5));
        }
        lines.add(rule);
        lines.add(leftRight("Item / Qty x Rate", "Total", width));
        lines.add(rule);

        for (BillItem item : bill.getItems()) {
            String title = safe(item.getProductName());
            String variant = joinNonBlank("/", safe(item.getSize()), safe(item.getColour()));
            if (!variant.isEmpty()) {
                title += " (" + variant + ")";
            }
            lines.add(truncate(title, width));
            String left = String.format("  %d x %s", item.getQuantity(),
                    ValidationUtils.formatPlainMoney(item.getUnitPrice()));
            if (item.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                left += " (-" + ValidationUtils.formatPlainMoney(item.getDiscountAmount()) + ")";
            }
            lines.add(leftRight(left, ValidationUtils.formatPlainMoney(item.getLineTotal()), width));
        }

        lines.add(rule);
        lines.add(leftRight("Subtotal:", ValidationUtils.formatPlainMoney(bill.getSubtotal()), width));
        if (bill.getLineDiscountTotal().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(leftRight("Line Disc:", "-" + ValidationUtils.formatPlainMoney(bill.getLineDiscountTotal()), width));
        }
        if (bill.getBillDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(leftRight("Bill Disc:", "-" + ValidationUtils.formatPlainMoney(bill.getBillDiscountAmount()), width));
        }
        if (bill.isGstEnabled()) {
            lines.add(leftRight("Taxable:", ValidationUtils.formatPlainMoney(bill.getTaxableTotal()), width));
            if (bill.isInterState()) {
                lines.add(leftRight("IGST:", ValidationUtils.formatPlainMoney(bill.getIgstTotal()), width));
            } else {
                lines.add(leftRight("CGST:", ValidationUtils.formatPlainMoney(bill.getCgstTotal()), width));
                lines.add(leftRight("SGST:", ValidationUtils.formatPlainMoney(bill.getSgstTotal()), width));
            }
        }
        if (bill.getRoundOff().compareTo(BigDecimal.ZERO) != 0) {
            lines.add(leftRight("Round Off:", ValidationUtils.formatPlainMoney(bill.getRoundOff()), width));
        }
        lines.add(dRule);
        lines.add(leftRight("GRAND TOTAL:", cur + " " + ValidationUtils.formatPlainMoney(bill.getGrandTotal()), width));
        lines.add(dRule);
        lines.add(leftRight("Paid (" + bill.getPaymentMethod().getDisplayName() + "):",
                ValidationUtils.formatPlainMoney(bill.getAmountPaid()), width));
        if (bill.getChangeDue().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(leftRight("Change:", ValidationUtils.formatPlainMoney(bill.getChangeDue()), width));
        }
        lines.add(rule);
        for (String line : wrapText(safe(settings.getReceiptFooter()), width)) {
            lines.add(center(line, width));
        }
        lines.add(center("Thank you! Visit again.", width));
        return lines;
    }

    /**
     * Generates a printable A4 sheet of Code-128 barcode sticker labels using ZXing + PDFBox.
     */
    public Path generateBarcodeLabelSheet(List<CatalogItem> items,
                                          int copiesPerItem,
                                          ShopSettings settings,
                                          BarcodeService barcodeService,
                                          Path outputFile) {
        try {
            if (outputFile.getParent() != null) {
                Files.createDirectories(outputFile.getParent());
            }
            List<CatalogItem> expanded = new ArrayList<>();
            int copies = Math.max(1, copiesPerItem);
            for (CatalogItem item : items) {
                for (int i = 0; i < copies; i++) {
                    expanded.add(item);
                }
            }

            try (PDDocument doc = new PDDocument()) {
                int cols = 3;
                int rows = 8;
                float marginX = 28f;
                float marginY = 30f;
                float gapX = 12f;
                float gapY = 10f;
                float cellW = (PDRectangle.A4.getWidth() - (2 * marginX) - ((cols - 1) * gapX)) / cols;
                float cellH = (PDRectangle.A4.getHeight() - (2 * marginY) - ((rows - 1) * gapY)) / rows;
                String cur = pdfSafeCurrency(settings.getCurrencySymbol());

                int index = 0;
                while (index < expanded.size()) {
                    PDPage page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                        for (int r = 0; r < rows && index < expanded.size(); r++) {
                            for (int c = 0; c < cols && index < expanded.size(); c++) {
                                CatalogItem item = expanded.get(index++);
                                float x = marginX + c * (cellW + gapX);
                                float y = PDRectangle.A4.getHeight() - marginY - ((r + 1) * cellH) - (r * gapY);

                                cs.setStrokingColor(0.75f, 0.78f, 0.82f);
                                cs.addRect(x, y, cellW, cellH);
                                cs.stroke();

                                cs.setNonStrokingColor(0.1f, 0.1f, 0.1f);
                                drawCenteredText(cs, FONT_BOLD, 7.5f, x + cellW / 2f, y + cellH - 13f,
                                        truncate(safe(settings.getShopName()), 28));

                                String sizeText = safe(item.getVariant().getSize());
                                String priceText = cur + " " + ValidationUtils.formatPlainMoney(item.getVariant().getSellingPrice());
                                String suffix = joinNonBlank(" | ", sizeText, priceText);
                                int maxTotalChars = 36;
                                int maxNameChars = Math.max(8, maxTotalChars - suffix.length() - 3);
                                String detailsLine = joinNonBlank(" | ",
                                        truncate(safe(item.getProduct().getName()), maxNameChars),
                                        suffix);
                                float detailsFontSize = 6.8f;
                                float detailsWidth = FONT_REGULAR.getStringWidth(pdfSafeText(detailsLine)) / 1000f * detailsFontSize;
                                if (detailsWidth > cellW - 10f && detailsWidth > 0) {
                                    detailsFontSize = Math.max(5.2f, detailsFontSize * (cellW - 10f) / detailsWidth);
                                }
                                drawCenteredText(cs, FONT_REGULAR, detailsFontSize, x + cellW / 2f, y + cellH - 24f, detailsLine);

                                BufferedImage img = barcodeService.generateBarcodeImage(
                                        item.getVariant().getBarcode(), 280, 64);
                                PDImageXObject pdImage = LosslessFactory.createFromImage(doc, img);
                                cs.drawImage(pdImage, x + 12f, y + 15f, cellW - 24f, 38f);

                                drawCenteredText(cs, FONT_MONO, 7f, x + cellW / 2f, y + 5f,
                                        safe(item.getVariant().getBarcode()));
                            }
                        }
                    }
                }
                doc.save(outputFile.toFile());
            }
            return outputFile;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate barcode label sheet: " + ex.getMessage(), ex);
        }
    }

    private float drawA4TableHeader(PDPageContentStream cs, float margin, float y,
                                    float contentWidth, float[] colWidths, String[] headers) throws IOException {
        float headerH = 20f;
        cs.setNonStrokingColor(241f / 255f, 245f / 255f, 249f / 255f);
        cs.addRect(margin, y - headerH, contentWidth, headerH);
        cs.fill();
        cs.setStrokingColor(0.75f, 0.78f, 0.82f);
        cs.addRect(margin, y - headerH, contentWidth, headerH);
        cs.stroke();

        cs.setNonStrokingColor(0.12f, 0.16f, 0.22f);
        float x = margin;
        for (int i = 0; i < headers.length; i++) {
            if (i <= 2) {
                drawText(cs, FONT_BOLD, 8.5f, x + 4, y - 13, headers[i]);
            } else {
                drawRightText(cs, FONT_BOLD, 8.5f, x + colWidths[i] - 4, y - 13, headers[i]);
            }
            x += colWidths[i];
        }
        return y - headerH;
    }

    private float drawTotalRow(PDPageContentStream cs, float x, float w, float y,
                               String label, String value, boolean bold) throws IOException {
        PDType1Font f = bold ? FONT_BOLD : FONT_REGULAR;
        drawText(cs, f, 9f, x + 4, y - 11, label);
        drawRightText(cs, f, 9f, x + w - 4, y - 11, value);
        return y - 15f;
    }

    private Map<BigDecimal, BigDecimal[]> buildGstSlabSummary(Bill bill) {
        Map<BigDecimal, BigDecimal[]> map = new TreeMap<>();
        for (BillItem item : bill.getItems()) {
            BigDecimal rate = item.getGstRate().setScale(2, RoundingMode.HALF_UP);
            BigDecimal[] totals = map.computeIfAbsent(rate, k -> new BigDecimal[]{
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
            });
            totals[0] = totals[0].add(item.getTaxableAmount());
            totals[1] = totals[1].add(item.getCgstAmount());
            totals[2] = totals[2].add(item.getSgstAmount());
            totals[3] = totals[3].add(item.getIgstAmount());
            totals[4] = totals[4].add(item.getTaxAmount());
        }
        return new LinkedHashMap<>(map);
    }

    private static void drawText(PDPageContentStream cs, PDType1Font font, float size,
                                 float x, float y, String text) throws IOException {
        String clean = pdfSafeText(text);
        if (clean.isEmpty()) {
            return;
        }
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(clean);
        cs.endText();
    }

    private static void drawRightText(PDPageContentStream cs, PDType1Font font, float size,
                                      float rightX, float y, String text) throws IOException {
        String clean = pdfSafeText(text);
        if (clean.isEmpty()) {
            return;
        }
        float w = font.getStringWidth(clean) / 1000f * size;
        drawText(cs, font, size, rightX - w, y, clean);
    }

    private static void drawCenteredText(PDPageContentStream cs, PDType1Font font, float size,
                                         float centerX, float y, String text) throws IOException {
        String clean = pdfSafeText(text);
        if (clean.isEmpty()) {
            return;
        }
        float w = font.getStringWidth(clean) / 1000f * size;
        drawText(cs, font, size, centerX - (w / 2f), y, clean);
    }

    private static String pdfSafeCurrency(String symbol) {
        String s = safe(symbol);
        if (s.contains("\u20B9")) {
            return "Rs.";
        }
        return s.isEmpty() ? "Rs." : pdfSafeText(s);
    }

    private static String formatPdfMoney(BigDecimal val, String cur) {
        return cur + " " + ValidationUtils.formatPlainMoney(val);
    }

    private static String pdfSafeText(String s) {
        if (s == null) {
            return "";
        }
        String replaced = s.replace("\u20B9", "Rs.").replace('\u2013', '-').replace('\u2014', '-')
                .replace('\u2018', '\'').replace('\u2019', '\'').replace('\u201C', '"').replace('\u201D', '"');
        StringBuilder out = new StringBuilder(replaced.length());
        for (int i = 0; i < replaced.length(); i++) {
            char ch = replaced.charAt(i);
            if (ch >= 32 && ch <= 126) {
                out.append(ch);
            } else if (ch >= 160 && ch <= 255) {
                out.append(ch);
            } else {
                out.append(' ');
            }
        }
        return out.toString();
    }

    private static String stripTrailingZero(BigDecimal val) {
        return val.stripTrailingZeros().toPlainString();
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String joinNonBlank(String sep, String a, String b) {
        if (!isBlank(a) && !isBlank(b)) {
            return a.trim() + sep + b.trim();
        }
        return !isBlank(a) ? a.trim() : (!isBlank(b) ? b.trim() : "");
    }

    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s == null ? "" : s;
        }
        return s.substring(0, Math.max(0, max - 2)) + "..";
    }

    private static String center(String text, int width) {
        String t = truncate(text, width);
        int pad = Math.max(0, (width - t.length()) / 2);
        return " ".repeat(pad) + t;
    }

    private static String leftRight(String left, String right, int width) {
        String l = left == null ? "" : left;
        String r = right == null ? "" : right;
        int space = width - l.length() - r.length();
        if (space < 1) {
            l = truncate(l, Math.max(1, width - r.length() - 1));
            space = Math.max(1, width - l.length() - r.length());
        }
        return l + " ".repeat(space) + r;
    }

    private static List<String> wrapText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (isBlank(text)) {
            return lines;
        }
        String[] words = text.trim().split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            if (current.length() == 0) {
                current.append(w);
            } else if (current.length() + 1 + w.length() <= maxWidth) {
                current.append(' ').append(w);
            } else {
                lines.add(current.toString());
                current = new StringBuilder(w);
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }
}
