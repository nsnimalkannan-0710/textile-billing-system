package com.textilebilling.storage;

import com.textilebilling.model.Bill;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrapper serialized into data/sales.json.
 */
public class SalesData {
    private List<Bill> bills = new ArrayList<>();

    public SalesData() {
    }

    public List<Bill> getBills() {
        if (bills == null) {
            bills = new ArrayList<>();
        }
        return bills;
    }

    public void setBills(List<Bill> bills) {
        this.bills = bills != null ? bills : new ArrayList<>();
    }
}
