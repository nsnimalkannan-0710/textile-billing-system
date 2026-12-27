package com.textilebilling.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.textilebilling.model.CatalogItem;
import com.textilebilling.util.ValidationUtils;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Single unified lookup service used by both USB HID barcode scanners and manual barcode entry.
 * Also provides ZXing Code-128 barcode rendering for in-house label printing.
 */
public class BarcodeService {
    private final ProductService productService;

    public BarcodeService(ProductService productService) {
        this.productService = productService;
    }

    public enum Status {
        FOUND,
        EMPTY,
        NOT_FOUND,
        INACTIVE,
        OUT_OF_STOCK
    }

    public static class LookupResult {
        private final Status status;
        private final String normalizedBarcode;
        private final CatalogItem item;
        private final String message;

        public LookupResult(Status status, String normalizedBarcode, CatalogItem item, String message) {
            this.status = status;
            this.normalizedBarcode = normalizedBarcode;
            this.item = item;
            this.message = message;
        }

        public Status getStatus() {
            return status;
        }

        public String getNormalizedBarcode() {
            return normalizedBarcode;
        }

        public CatalogItem getItem() {
            return item;
        }

        public String getMessage() {
            return message;
        }

        public boolean isSellable() {
            return status == Status.FOUND && item != null;
        }
    }

    /**
     * Unified barcode lookup for both scanner input and manual entry.
     *
     * @param rawInput barcode text entered by HID scanner or keyboard
     * @param currentCartQtyForVariant quantity of this variant already in the current draft bill
     */
    public LookupResult lookupForBilling(String rawInput, int currentCartQtyForVariant) {
        String normalized = ValidationUtils.normalizeBarcode(rawInput);
        if (normalized.isEmpty()) {
            return new LookupResult(Status.EMPTY, "", null, "Please scan or enter a barcode.");
        }

        Optional<CatalogItem> match = productService.findByBarcode(normalized);
        if (match.isEmpty()) {
            return new LookupResult(Status.NOT_FOUND, normalized, null,
                    "Product not found for barcode: " + normalized);
        }

        CatalogItem item = match.get();
        if (!item.isEffectivelyActive()) {
            return new LookupResult(Status.INACTIVE, normalized, item,
                    "Product is inactive and cannot be sold: " + item.getProduct().getName());
        }

        int stock = item.getVariant().getQuantityOnHand();
        if (stock <= 0) {
            return new LookupResult(Status.OUT_OF_STOCK, normalized, item,
                    "Out of stock: " + item.getProduct().getName() + " (" + item.getVariantDescription() + ")");
        }
        if (currentCartQtyForVariant >= stock) {
            return new LookupResult(Status.OUT_OF_STOCK, normalized, item,
                    "Insufficient stock for " + item.getProduct().getName()
                            + ". Only " + stock + " unit(s) available.");
        }

        return new LookupResult(Status.FOUND, normalized, item,
                "Added: " + item.getProduct().getName()
                        + (item.getVariantDescription().isEmpty() ? "" : " (" + item.getVariantDescription() + ")"));
    }

    /**
     * Fallback product search by name, category, brand, size, colour, or partial barcode.
     */
    public List<CatalogItem> searchFallback(String query) {
        return productService.searchCatalog(query, "All Categories", false);
    }

    /**
     * Generates a crisp Code-128 barcode image via ZXing.
     */
    public BufferedImage generateBarcodeImage(String barcodeText, int width, int height) {
        String normalized = ValidationUtils.normalizeBarcode(barcodeText);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Barcode value cannot be empty.");
        }
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.MARGIN, 2);
            BitMatrix matrix = new MultiFormatWriter()
                    .encode(normalized, BarcodeFormat.CODE_128, Math.max(120, width), Math.max(40, height), hints);
            return MatrixToImageWriter.toBufferedImage(matrix);
        } catch (WriterException ex) {
            throw new IllegalStateException("Failed to generate barcode image: " + ex.getMessage(), ex);
        }
    }

    public Path saveBarcodePng(String barcodeText, Path outputFile, int width, int height) {
        try {
            if (outputFile.getParent() != null) {
                Files.createDirectories(outputFile.getParent());
            }
            BufferedImage image = generateBarcodeImage(barcodeText, width, height);
            javax.imageio.ImageIO.write(image, "PNG", outputFile.toFile());
            return outputFile;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to save barcode image: " + ex.getMessage(), ex);
        }
    }
}
