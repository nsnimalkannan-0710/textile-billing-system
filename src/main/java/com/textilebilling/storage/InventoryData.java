package com.textilebilling.storage;

import com.textilebilling.model.StockEntry;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrapper serialized into data/inventory.json.
 */
public class InventoryData {
    private List<StockEntry> entries = new ArrayList<>();

    public InventoryData() {
    }

    public List<StockEntry> getEntries() {
        if (entries == null) {
            entries = new ArrayList<>();
        }
        return entries;
    }

    public void setEntries(List<StockEntry> entries) {
        this.entries = entries != null ? entries : new ArrayList<>();
    }
}
