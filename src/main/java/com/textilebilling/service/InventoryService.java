package com.textilebilling.service;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.model.StockEntry;
import com.textilebilling.model.StockMovementType;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.InventoryData;
import com.textilebilling.storage.JsonStorage;
import com.textilebilling.util.ValidationUtils;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Manages stock entries, manual corrections, low-stock warnings, and sale-time stock deductions.
 */
public class InventoryService {
    private final AppPaths paths;
    private final JsonStorage storage;
    private final ProductService productService;
    private InventoryData data;

    public InventoryService(AppPaths paths, JsonStorage storage, ProductService productService) {
        this.paths = paths;
        this.storage = storage;
        this.productService = productService;
        reload();
    }

    public synchronized void reload() {
        this.data = storage.readOrCreate(paths.getInventoryFile(), InventoryData.class, InventoryData::new);
    }

    private void persistHistory() {
        storage.writeAtomic(paths.getInventoryFile(), data);
    }

    public synchronized List<StockEntry> getStockHistory(String searchQuery) {
        String q = ValidationUtils.safeTrim(searchQuery).toLowerCase(Locale.ROOT);
        List<StockEntry> list = new ArrayList<>();
        for (StockEntry e : data.getEntries()) {
            if (q.isEmpty()
                    || contains(e.getProductName(), q)
                    || contains(e.getBarcode(), q)
                    || contains(e.getReference(), q)
                    || contains(e.getNote(), q)
                    || contains(e.getPerformedBy(), q)
                    || (e.getType() != null && contains(e.getType().getDisplayName(), q))) {
                list.add(e);
            }
        }
        list.sort(Comparator.comparing(StockEntry::getTimestamp,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return list;
    }

    public synchronized List<CatalogItem> getLowStockItems() {
        List<CatalogItem> low = new ArrayList<>();
        for (CatalogItem item : productService.getAllCatalogItems(false)) {
            if (item.getVariant().isLowStock()) {
                low.add(item);
            }
        }
        low.sort(Comparator.comparingInt(c -> c.getVariant().getQuantityOnHand()));
        return low;
    }

    public synchronized StockEntry adjustStock(String variantId,
                                             StockMovementType type,
                                             int quantity,
                                             String reference,
                                             String note,
                                             String performedBy) {
        CatalogItem item = productService.getCatalogItemByVariantId(variantId)
                .orElseThrow(() -> new IllegalArgumentException("Product variant not found."));
        ProductVariant variant = item.getVariant();
        int current = variant.getQuantityOnHand();
        int delta;
        int resulting;

        if (type == StockMovementType.CORRECTION) {
            if (quantity < 0) {
                throw new IllegalArgumentException("Corrected stock quantity cannot be negative.");
            }
            resulting = quantity;
            delta = resulting - current;
        } else if (type == StockMovementType.OPENING
                || type == StockMovementType.PURCHASE
                || type == StockMovementType.ADJUSTMENT_ADD
                || type == StockMovementType.RETURN) {
            if (quantity <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero.");
            }
            delta = quantity;
            resulting = current + delta;
        } else if (type == StockMovementType.ADJUSTMENT_REMOVE) {
            if (quantity <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero.");
            }
            if (quantity > current) {
                throw new IllegalArgumentException("Cannot remove " + quantity + " unit(s). Only " + current + " in stock.");
            }
            delta = -quantity;
            resulting = current + delta;
        } else {
            throw new IllegalArgumentException("Unsupported manual stock movement type: " + type);
        }

        Map<String, Integer> updates = new HashMap<>();
        updates.put(variantId, resulting);
        productService.saveStockChanges(updates);

        StockEntry entry = buildEntry(item, type, delta, resulting, reference, note, performedBy);
        data.getEntries().add(entry);
        persistHistory();
        return entry;
    }

    /**
     * Line item for receiving multiple scanned products in a single batch commit.
     */
    public static class BatchStockItem {
        private final String variantId;
        private final int quantity;

        public BatchStockItem(String variantId, int quantity) {
            this.variantId = variantId;
            this.quantity = quantity;
        }

        public String getVariantId() {
            return variantId;
        }

        public int getQuantity() {
            return quantity;
        }
    }

    /**
     * Atomically receives a batch of scanned items (Rapid Scan Stock-In).
     * Aggregates duplicate variant IDs, updates products.json once, and logs PURCHASE entries.
     */
    public synchronized int receiveStockBatch(List<BatchStockItem> items,
                                              String reference,
                                              String note,
                                              String performedBy) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("No scanned items to receive.");
        }

        Map<String, Integer> aggregated = new java.util.LinkedHashMap<>();
        for (BatchStockItem bi : items) {
            if (bi == null || ValidationUtils.isBlank(bi.getVariantId())) {
                throw new IllegalArgumentException("Invalid product variant in stock-in batch.");
            }
            if (bi.getQuantity() <= 0) {
                throw new IllegalArgumentException("Received quantity must be greater than zero.");
            }
            productService.getCatalogItemByVariantId(bi.getVariantId())
                    .orElseThrow(() -> new IllegalArgumentException("Product variant not found: " + bi.getVariantId()));
            aggregated.merge(bi.getVariantId(), bi.getQuantity(), Integer::sum);
        }

        Map<String, Integer> previousQty = new HashMap<>();
        Map<String, Integer> finalQty = new HashMap<>();
        List<StockEntry> newEntries = new ArrayList<>();
        int totalUnits = 0;

        for (Map.Entry<String, Integer> req : aggregated.entrySet()) {
            CatalogItem cat = productService.getCatalogItemByVariantId(req.getKey()).orElseThrow();
            int current = cat.getVariant().getQuantityOnHand();
            int addQty = req.getValue();
            int after = current + addQty;
            previousQty.put(req.getKey(), current);
            finalQty.put(req.getKey(), after);
            totalUnits += addQty;
            newEntries.add(buildEntry(cat, StockMovementType.PURCHASE, addQty, after,
                    reference, ValidationUtils.isBlank(note) ? "Barcode stock-in" : note, performedBy));
        }

        productService.saveStockChanges(finalQty);
        try {
            data.getEntries().addAll(newEntries);
            persistHistory();
        } catch (RuntimeException ex) {
            productService.saveStockChanges(previousQty);
            throw ex;
        }
        return totalUnits;
    }

    /**
     * Records opening stock for a newly created variant when its initial quantity is > 0.
     */
    public synchronized void recordOpeningStock(String variantId, int quantity, String performedBy) {
        if (quantity <= 0) {
            return;
        }
        CatalogItem item = productService.getCatalogItemByVariantId(variantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found."));
        StockEntry entry = buildEntry(item, StockMovementType.OPENING, quantity, quantity,
                "INITIAL", "Opening stock on creation", performedBy);
        data.getEntries().add(entry);
        persistHistory();
    }

    /**
     * Validates that enough stock exists for all items in a bill (aggregating duplicate lines).
     */
    public synchronized void validateStockForBill(List<BillItem> items) {
        Map<String, Integer> requiredByVariant = new HashMap<>();
        for (BillItem item : items) {
            requiredByVariant.merge(item.getVariantId(), item.getQuantity(), Integer::sum);
        }
        for (Map.Entry<String, Integer> req : requiredByVariant.entrySet()) {
            CatalogItem cat = productService.getCatalogItemByVariantId(req.getKey())
                    .orElseThrow(() -> new IllegalStateException("One of the items in the bill no longer exists."));
            if (!cat.isEffectivelyActive()) {
                throw new IllegalStateException("Product is inactive and cannot be sold: " + cat.getProduct().getName());
            }
            int available = cat.getVariant().getQuantityOnHand();
            if (req.getValue() > available) {
                throw new IllegalStateException("Insufficient stock for '" + cat.getProduct().getName()
                        + "' (" + cat.getVariantDescription() + "). Requested: " + req.getValue()
                        + ", Available: " + available);
            }
        }
    }

    /**
     * Atomically deducts stock for a completed bill and appends SALE entries to inventory.json.
     */
    synchronized void deductForCompletedSale(Bill bill, String performedBy) {
        validateStockForBill(bill.getItems());

        Map<String, Integer> runningQty = new HashMap<>();
        Map<String, Integer> finalQty = new HashMap<>();
        List<StockEntry> newEntries = new ArrayList<>();

        for (BillItem billItem : bill.getItems()) {
            CatalogItem cat = productService.getCatalogItemByVariantId(billItem.getVariantId())
                    .orElseThrow(() -> new IllegalStateException("Variant missing: " + billItem.getVariantId()));
            int current = runningQty.getOrDefault(billItem.getVariantId(), cat.getVariant().getQuantityOnHand());
            int after = current - billItem.getQuantity();
            if (after < 0) {
                throw new IllegalStateException("Insufficient stock for " + billItem.getProductName());
            }
            runningQty.put(billItem.getVariantId(), after);
            finalQty.put(billItem.getVariantId(), after);
            newEntries.add(buildEntry(cat, StockMovementType.SALE, -billItem.getQuantity(), after,
                    bill.getInvoiceNumber(), "Sold on invoice " + bill.getInvoiceNumber(), performedBy));
        }

        // Save stock quantities first; if history write fails, revert quantities to keep consistency
        Map<String, Integer> previousQty = new HashMap<>();
        for (String vid : finalQty.keySet()) {
            productService.getVariantById(vid).ifPresent(v -> previousQty.put(vid, v.getQuantityOnHand()));
        }

        productService.saveStockChanges(finalQty);
        try {
            data.getEntries().addAll(newEntries);
            persistHistory();
        } catch (RuntimeException ex) {
            productService.saveStockChanges(previousQty);
            throw ex;
        }
    }

    private StockEntry buildEntry(CatalogItem item,
                                  StockMovementType type,
                                  int delta,
                                  int resulting,
                                  String reference,
                                  String note,
                                  String performedBy) {
        StockEntry entry = new StockEntry();
        entry.setEntryId(ValidationUtils.newId("STK"));
        entry.setVariantId(item.getVariant().getVariantId());
        entry.setProductId(item.getProduct().getProductId());
        entry.setBarcode(item.getVariant().getBarcode());
        entry.setProductName(item.getProduct().getName());
        entry.setSize(item.getVariant().getSize());
        entry.setColour(item.getVariant().getColour());
        entry.setType(type);
        entry.setQuantityChange(delta);
        entry.setResultingQuantity(resulting);
        entry.setReference(ValidationUtils.safeTrim(reference));
        entry.setNote(ValidationUtils.safeTrim(note));
        entry.setPerformedBy(ValidationUtils.isBlank(performedBy) ? "System" : performedBy.trim());
        entry.setTimestamp(LocalDateTime.now());
        return entry;
    }

    private static boolean contains(String haystack, String needleLower) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needleLower);
    }
}
