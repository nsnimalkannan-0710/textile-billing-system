package com.textilebilling.util;

import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.service.InventoryService;
import com.textilebilling.service.ProductService;
import java.math.BigDecimal;

/**
 * Optional one-click sample textile catalog loader for testing and demonstrations.
 * Not executed automatically on startup so real shop deployments begin clean.
 */
public final class SampleDataSeeder {
    private SampleDataSeeder() {
    }

    public static int loadSampleCatalog(ProductService productService,
                                        InventoryService inventoryService,
                                        String performedBy) {
        int addedVariants = 0;

        Product shirt = addOrSkipProduct(productService, "Cotton Formal Shirt", "Shirt", "Raymond", "6205", "5.00");
        addedVariants += addVariantIfMissing(productService, inventoryService, shirt.getProductId(),
                "M", "White", "8901001000011", "650.00", "1199.00", 15, 4, performedBy);
        addedVariants += addVariantIfMissing(productService, inventoryService, shirt.getProductId(),
                "L", "Sky Blue", "8901001000028", "650.00", "1199.00", 12, 4, performedBy);
        addedVariants += addVariantIfMissing(productService, inventoryService, shirt.getProductId(),
                "XL", "Navy", "8901001000035", "670.00", "1249.00", 3, 5, performedBy);

        Product trouser = addOrSkipProduct(productService, "Slim Fit Chinos", "Trouser", "Louis Philippe", "6203", "12.00");
        addedVariants += addVariantIfMissing(productService, inventoryService, trouser.getProductId(),
                "32", "Khaki", "8901001000042", "900.00", "1699.00", 10, 3, performedBy);
        addedVariants += addVariantIfMissing(productService, inventoryService, trouser.getProductId(),
                "34", "Charcoal", "8901001000059", "900.00", "1699.00", 8, 3, performedBy);

        Product saree = addOrSkipProduct(productService, "Kanchipuram Silk Saree", "Saree", "Pothys Classic", "5007", "5.00");
        addedVariants += addVariantIfMissing(productService, inventoryService, saree.getProductId(),
                "Free Size", "Maroon Gold", "8901001000066", "3200.00", "5499.00", 6, 2, performedBy);
        addedVariants += addVariantIfMissing(productService, inventoryService, saree.getProductId(),
                "Free Size", "Peacock Green", "8901001000073", "3500.00", "5999.00", 2, 3, performedBy);

        Product kurti = addOrSkipProduct(productService, "Printed Cotton Kurti", "Kurti", "Aurelia", "6204", "5.00");
        addedVariants += addVariantIfMissing(productService, inventoryService, kurti.getProductId(),
                "M", "Mustard", "8901001000080", "420.00", "899.00", 18, 5, performedBy);
        addedVariants += addVariantIfMissing(productService, inventoryService, kurti.getProductId(),
                "L", "Coral Pink", "8901001000097", "420.00", "899.00", 0, 5, performedBy);

        Product denim = addOrSkipProduct(productService, "Stretch Denim Jeans", "Jeans", "Levis", "6203", "12.00");
        addedVariants += addVariantIfMissing(productService, inventoryService, denim.getProductId(),
                "32", "Indigo", "8901001000103", "1100.00", "2199.00", 9, 4, performedBy);

        return addedVariants;
    }

    private static Product addOrSkipProduct(ProductService productService,
                                            String name, String category, String brand,
                                            String hsn, String gstRate) {
        for (Product existing : productService.getAllProducts()) {
            if (name.equalsIgnoreCase(existing.getName())) {
                return existing;
            }
        }
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setBrand(brand);
        p.setHsnCode(hsn);
        p.setDefaultGstRate(new BigDecimal(gstRate));
        p.setActive(true);
        return productService.addProduct(p);
    }

    private static int addVariantIfMissing(ProductService productService,
                                           InventoryService inventoryService,
                                           String productId,
                                           String size, String colour, String barcode,
                                           String purchase, String selling,
                                           int stock, int lowThreshold, String performedBy) {
        if (productService.isBarcodeInUse(barcode, null)) {
            return 0;
        }
        ProductVariant v = new ProductVariant();
        v.setProductId(productId);
        v.setSize(size);
        v.setColour(colour);
        v.setBarcode(barcode);
        v.setPurchasePrice(new BigDecimal(purchase));
        v.setSellingPrice(new BigDecimal(selling));
        v.setQuantityOnHand(stock);
        v.setLowStockThreshold(lowThreshold);
        v.setActive(true);
        ProductVariant created = productService.addVariant(v);
        inventoryService.recordOpeningStock(created.getVariantId(), stock, performedBy);
        return 1;
    }
}
