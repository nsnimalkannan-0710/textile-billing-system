package com.textilebilling.service;

import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.JsonStorage;
import com.textilebilling.storage.ProductsData;
import com.textilebilling.util.ValidationUtils;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Manages products, textile size/colour variants, uniqueness constraints, and fast barcode indexing.
 */
public class ProductService {
    private final AppPaths paths;
    private final JsonStorage storage;

    private ProductsData data;
    private final Map<String, Product> productById = new HashMap<>();
    private final Map<String, ProductVariant> variantById = new HashMap<>();
    private final Map<String, ProductVariant> variantByBarcodeKey = new HashMap<>();
    private Predicate<String> variantHasSalesHistory = id -> false;

    public ProductService(AppPaths paths, JsonStorage storage) {
        this.paths = paths;
        this.storage = storage;
        reload();
    }

    public synchronized void setVariantSalesHistoryChecker(Predicate<String> checker) {
        this.variantHasSalesHistory = checker != null ? checker : id -> false;
    }

    public synchronized void reload() {
        this.data = storage.readOrCreate(paths.getProductsFile(), ProductsData.class, ProductsData::new);
        rebuildIndexes();
    }

    private void rebuildIndexes() {
        productById.clear();
        variantById.clear();
        variantByBarcodeKey.clear();
        for (Product p : data.getProducts()) {
            if (p.getProductId() != null) {
                productById.put(p.getProductId(), p);
            }
        }
        for (ProductVariant v : data.getVariants()) {
            if (v.getVariantId() != null) {
                variantById.put(v.getVariantId(), v);
            }
            String key = ValidationUtils.barcodeKey(v.getBarcode());
            if (!key.isEmpty()) {
                variantByBarcodeKey.put(key, v);
            }
        }
    }

    private void persist() {
        storage.writeAtomic(paths.getProductsFile(), data);
        rebuildIndexes();
    }

    public synchronized List<Product> getAllProducts() {
        List<Product> list = new ArrayList<>(data.getProducts());
        list.sort(Comparator.comparing(p -> ValidationUtils.safeTrim(p.getName()).toLowerCase(Locale.ROOT)));
        return list;
    }

    public synchronized List<ProductVariant> getAllVariants() {
        return new ArrayList<>(data.getVariants());
    }

    public synchronized List<ProductVariant> getVariantsForProduct(String productId) {
        List<ProductVariant> list = new ArrayList<>();
        for (ProductVariant v : data.getVariants()) {
            if (productId.equals(v.getProductId())) {
                list.add(v);
            }
        }
        list.sort(Comparator.comparing((ProductVariant v) -> ValidationUtils.safeTrim(v.getSize()))
                .thenComparing(v -> ValidationUtils.safeTrim(v.getColour())));
        return list;
    }

    public synchronized List<CatalogItem> getAllCatalogItems(boolean includeInactive) {
        List<CatalogItem> items = new ArrayList<>();
        for (ProductVariant v : data.getVariants()) {
            Product p = productById.get(v.getProductId());
            if (p == null) {
                continue;
            }
            if (!includeInactive && (!p.isActive() || !v.isActive())) {
                continue;
            }
            items.add(new CatalogItem(p, v));
        }
        items.sort(Comparator.comparing((CatalogItem c) -> ValidationUtils.safeTrim(c.getProduct().getName()).toLowerCase(Locale.ROOT))
                .thenComparing(c -> ValidationUtils.safeTrim(c.getVariant().getSize()).toLowerCase(Locale.ROOT))
                .thenComparing(c -> ValidationUtils.safeTrim(c.getVariant().getColour()).toLowerCase(Locale.ROOT)));
        return items;
    }

    public synchronized List<String> getCategories() {
        Set<String> categories = new LinkedHashSet<>();
        for (Product p : data.getProducts()) {
            if (!ValidationUtils.isBlank(p.getCategory())) {
                categories.add(p.getCategory().trim());
            }
        }
        List<String> sorted = new ArrayList<>(categories);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return sorted;
    }

    public synchronized Optional<Product> getProductById(String productId) {
        return Optional.ofNullable(productById.get(productId));
    }

    public synchronized Optional<ProductVariant> getVariantById(String variantId) {
        return Optional.ofNullable(variantById.get(variantId));
    }

    public synchronized Optional<CatalogItem> getCatalogItemByVariantId(String variantId) {
        ProductVariant v = variantById.get(variantId);
        if (v == null) {
            return Optional.empty();
        }
        Product p = productById.get(v.getProductId());
        return p != null ? Optional.of(new CatalogItem(p, v)) : Optional.empty();
    }

    public synchronized Optional<CatalogItem> findByBarcode(String rawBarcode) {
        String key = ValidationUtils.barcodeKey(rawBarcode);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        ProductVariant v = variantByBarcodeKey.get(key);
        if (v == null) {
            return Optional.empty();
        }
        Product p = productById.get(v.getProductId());
        return p != null ? Optional.of(new CatalogItem(p, v)) : Optional.empty();
    }

    public synchronized boolean isBarcodeInUse(String rawBarcode, String excludeVariantId) {
        String key = ValidationUtils.barcodeKey(rawBarcode);
        if (key.isEmpty()) {
            return false;
        }
        ProductVariant existing = variantByBarcodeKey.get(key);
        if (existing == null) {
            return false;
        }
        return excludeVariantId == null || !excludeVariantId.equals(existing.getVariantId());
    }

    public synchronized String generateUniqueBarcode() {
        for (int attempt = 0; attempt < 50; attempt++) {
            String candidate = ValidationUtils.generateEan13Barcode("890");
            if (!isBarcodeInUse(candidate, null)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique barcode.");
    }

    public synchronized List<CatalogItem> searchCatalog(String query, String categoryFilter, boolean includeInactive) {
        String q = ValidationUtils.safeTrim(query).toLowerCase(Locale.ROOT);
        String cat = ValidationUtils.safeTrim(categoryFilter);
        boolean filterCat = !cat.isEmpty() && !"All Categories".equalsIgnoreCase(cat);

        List<CatalogItem> results = new ArrayList<>();
        for (CatalogItem item : getAllCatalogItems(includeInactive)) {
            Product p = item.getProduct();
            ProductVariant v = item.getVariant();
            if (filterCat && !cat.equalsIgnoreCase(ValidationUtils.safeTrim(p.getCategory()))) {
                continue;
            }
            if (q.isEmpty()) {
                results.add(item);
                continue;
            }
            boolean match = contains(p.getName(), q)
                    || contains(p.getCategory(), q)
                    || contains(p.getBrand(), q)
                    || contains(p.getHsnCode(), q)
                    || contains(v.getBarcode(), q)
                    || contains(v.getSize(), q)
                    || contains(v.getColour(), q)
                    || contains(p.getProductId(), q);
            if (match) {
                results.add(item);
            }
        }
        return results;
    }

    public synchronized Product addProduct(Product product) {
        validateProduct(product);
        LocalDateTime now = LocalDateTime.now();
        product.setProductId(ValidationUtils.newId("PRD"));
        product.setName(product.getName().trim());
        product.setCategory(ValidationUtils.safeTrim(product.getCategory()));
        product.setBrand(ValidationUtils.safeTrim(product.getBrand()));
        product.setHsnCode(ValidationUtils.safeTrim(product.getHsnCode()));
        product.setDescription(ValidationUtils.safeTrim(product.getDescription()));
        product.setCreatedAt(now);
        product.setUpdatedAt(now);
        data.getProducts().add(product);
        persist();
        return product;
    }

    public synchronized Product updateProduct(Product updated) {
        validateProduct(updated);
        Product existing = productById.get(updated.getProductId());
        if (existing == null) {
            throw new IllegalArgumentException("Product not found.");
        }
        existing.setName(updated.getName().trim());
        existing.setCategory(ValidationUtils.safeTrim(updated.getCategory()));
        existing.setBrand(ValidationUtils.safeTrim(updated.getBrand()));
        existing.setHsnCode(ValidationUtils.safeTrim(updated.getHsnCode()));
        existing.setDescription(ValidationUtils.safeTrim(updated.getDescription()));
        existing.setDefaultGstRate(updated.getDefaultGstRate());
        existing.setActive(updated.isActive());
        existing.setUpdatedAt(LocalDateTime.now());
        persist();
        return existing;
    }

    public synchronized ProductVariant addVariant(ProductVariant variant) {
        validateVariant(variant, null);
        variant.setVariantId(ValidationUtils.newId("VAR"));
        variant.setBarcode(ValidationUtils.normalizeBarcode(variant.getBarcode()));
        variant.setSize(ValidationUtils.safeTrim(variant.getSize()));
        variant.setColour(ValidationUtils.safeTrim(variant.getColour()));
        variant.setUpdatedAt(LocalDateTime.now());
        data.getVariants().add(variant);
        persist();
        return variant;
    }

    public synchronized ProductVariant updateVariant(ProductVariant updated) {
        ProductVariant existing = variantById.get(updated.getVariantId());
        if (existing == null) {
            throw new IllegalArgumentException("Product variant not found.");
        }
        validateVariant(updated, existing.getVariantId());
        existing.setSize(ValidationUtils.safeTrim(updated.getSize()));
        existing.setColour(ValidationUtils.safeTrim(updated.getColour()));
        existing.setBarcode(ValidationUtils.normalizeBarcode(updated.getBarcode()));
        existing.setPurchasePrice(updated.getPurchasePrice());
        existing.setSellingPrice(updated.getSellingPrice());
        existing.setDiscountPercent(updated.getDiscountPercent());
        existing.setGstRateOverride(updated.getGstRateOverride());
        existing.setLowStockThreshold(Math.max(0, updated.getLowStockThreshold()));
        existing.setActive(updated.isActive());
        existing.setUpdatedAt(LocalDateTime.now());
        persist();
        return existing;
    }

    public synchronized void setVariantActive(String variantId, boolean active) {
        ProductVariant v = variantById.get(variantId);
        if (v == null) {
            throw new IllegalArgumentException("Product variant not found.");
        }
        v.setActive(active);
        v.setUpdatedAt(LocalDateTime.now());
        persist();
    }

    public synchronized void setProductActive(String productId, boolean active) {
        Product p = productById.get(productId);
        if (p == null) {
            throw new IllegalArgumentException("Product not found.");
        }
        p.setActive(active);
        p.setUpdatedAt(LocalDateTime.now());
        if (!active) {
            for (ProductVariant v : data.getVariants()) {
                if (productId.equals(v.getProductId())) {
                    v.setActive(false);
                    v.setUpdatedAt(LocalDateTime.now());
                }
            }
        }
        persist();
    }

    /**
     * Deletes a variant only if it has never appeared in any completed sale.
     */
    public synchronized void deleteVariant(String variantId) {
        ProductVariant v = variantById.get(variantId);
        if (v == null) {
            throw new IllegalArgumentException("Product variant not found.");
        }
        if (variantHasSalesHistory.test(variantId)) {
            throw new IllegalStateException("Cannot delete this variant because it appears in sales history. Deactivate it instead.");
        }
        data.getVariants().removeIf(item -> variantId.equals(item.getVariantId()));
        persist();
    }

    /**
     * Deletes a product and all its variants only if none appear in completed sales.
     */
    public synchronized void deleteProduct(String productId) {
        Product p = productById.get(productId);
        if (p == null) {
            throw new IllegalArgumentException("Product not found.");
        }
        List<ProductVariant> variants = getVariantsForProduct(productId);
        for (ProductVariant v : variants) {
            if (variantHasSalesHistory.test(v.getVariantId())) {
                throw new IllegalStateException("Cannot delete '" + p.getName()
                        + "' because one or more variants appear in sales history. Deactivate it instead.");
            }
        }
        data.getVariants().removeIf(v -> productId.equals(v.getProductId()));
        data.getProducts().removeIf(item -> productId.equals(item.getProductId()));
        persist();
    }

    /**
     * Updates stock quantities atomically in products.json.
     * Should be called exclusively by {@link InventoryService}.
     */
    synchronized void saveStockChanges(Map<String, Integer> newQuantities) {
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, Integer> entry : newQuantities.entrySet()) {
            ProductVariant v = variantById.get(entry.getKey());
            if (v == null) {
                throw new IllegalArgumentException("Variant not found for stock update: " + entry.getKey());
            }
            if (entry.getValue() < 0) {
                throw new IllegalStateException("Insufficient stock for barcode " + v.getBarcode() + ".");
            }
            v.setQuantityOnHand(entry.getValue());
            v.setUpdatedAt(now);
        }
        persist();
    }

    public synchronized void validateProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product details are required.");
        }
        if (ValidationUtils.isBlank(product.getName())) {
            throw new IllegalArgumentException("Product name is required.");
        }
        if (ValidationUtils.isBlank(product.getCategory())) {
            throw new IllegalArgumentException("Category is required (e.g., Shirt, Saree, Trouser).");
        }
        validateRate(product.getDefaultGstRate(), "Default GST rate");
    }

    public synchronized void validateVariant(ProductVariant variant, String excludeVariantId) {
        if (variant == null) {
            throw new IllegalArgumentException("Variant details are required.");
        }
        if (ValidationUtils.isBlank(variant.getProductId()) || !productById.containsKey(variant.getProductId())) {
            throw new IllegalArgumentException("Valid parent product is required.");
        }
        String barcode = ValidationUtils.normalizeBarcode(variant.getBarcode());
        if (barcode.isEmpty()) {
            throw new IllegalArgumentException("Barcode is required.");
        }
        if (isBarcodeInUse(barcode, excludeVariantId)) {
            throw new IllegalArgumentException("Duplicate barcode '" + barcode + "'. Each sellable variant must have a unique barcode.");
        }
        if (variant.getSellingPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Selling price must be greater than zero.");
        }
        if (variant.getPurchasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Cost price cannot be negative.");
        }
        validateRate(variant.getDiscountPercent(), "Discount %");
        if (variant.getGstRateOverride() != null) {
            validateRate(variant.getGstRateOverride(), "Variant GST rate");
        }
        if (variant.getQuantityOnHand() < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative.");
        }
    }

    private static void validateRate(BigDecimal rate, String label) {
        if (rate == null) {
            return;
        }
        if (rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(label + " must be between 0% and 100%.");
        }
    }

    private static boolean contains(String haystack, String lowerNeedle) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(lowerNeedle);
    }
}
