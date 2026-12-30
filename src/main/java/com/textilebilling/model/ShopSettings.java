package com.textilebilling.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent application configuration stored in data/settings.json.
 */
public class ShopSettings {
    private String shopName = "Sri Lakshmi Textiles";
    private String addressLine1 = "123 Main Market Road";
    private String addressLine2 = "Chennai, Tamil Nadu - 600001";
    private String shopState = "Tamil Nadu";
    private String phone = "+91 98765 43210";
    private String email = "";
    private String gstin = "";
    private String currencySymbol = "Rs.";
    private String invoicePrefix = "BILL-";
    private int nextInvoiceNumber = 1;
    private boolean gstEnabled = true;
    private TaxPricingMode taxPricingMode = TaxPricingMode.EXCLUSIVE;
    private boolean roundGrandTotal = true;
    private InvoiceFormat defaultInvoiceFormat = InvoiceFormat.A4_PDF;
    private int defaultLowStockThreshold = 5;
    private boolean repeatedScanIncrementsQty = true;
    private boolean autoBackupEnabled = true;
    private int autoBackupIntervalMinutes = 60;
    private boolean autoBackupBeforeRiskyOps = true;
    private int maxAutoBackupsToKeep = 20;
    private boolean loginRequired = false;
    private boolean cashierLockEnabled = true;
    private int autoLockMinutes = 5;
    private String receiptFooter = "Thank you for shopping with us! Goods once sold will be exchanged within 7 days with original bill & tag.";
    private List<UserAccount> users = new ArrayList<>();

    public ShopSettings() {
    }

    public String getShopName() {
        return shopName;
    }

    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
    }

    public void setAddressLine2(String addressLine2) {
        this.addressLine2 = addressLine2;
    }

    public String getShopState() {
        return shopState != null ? shopState : "";
    }

    public void setShopState(String shopState) {
        this.shopState = shopState != null ? shopState.trim() : "";
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getGstin() {
        return gstin;
    }

    public void setGstin(String gstin) {
        this.gstin = gstin;
    }

    public String getCurrencySymbol() {
        return currencySymbol != null && !currencySymbol.isBlank() ? currencySymbol : "Rs.";
    }

    public void setCurrencySymbol(String currencySymbol) {
        this.currencySymbol = currencySymbol;
    }

    public String getInvoicePrefix() {
        return invoicePrefix != null ? invoicePrefix : "BILL-";
    }

    public void setInvoicePrefix(String invoicePrefix) {
        this.invoicePrefix = invoicePrefix;
    }

    public int getNextInvoiceNumber() {
        return Math.max(1, nextInvoiceNumber);
    }

    public void setNextInvoiceNumber(int nextInvoiceNumber) {
        this.nextInvoiceNumber = Math.max(1, nextInvoiceNumber);
    }

    public boolean isGstEnabled() {
        return gstEnabled;
    }

    public void setGstEnabled(boolean gstEnabled) {
        this.gstEnabled = gstEnabled;
    }

    public TaxPricingMode getTaxPricingMode() {
        return taxPricingMode != null ? taxPricingMode : TaxPricingMode.EXCLUSIVE;
    }

    public void setTaxPricingMode(TaxPricingMode taxPricingMode) {
        this.taxPricingMode = taxPricingMode;
    }

    public boolean isRoundGrandTotal() {
        return roundGrandTotal;
    }

    public void setRoundGrandTotal(boolean roundGrandTotal) {
        this.roundGrandTotal = roundGrandTotal;
    }

    public InvoiceFormat getDefaultInvoiceFormat() {
        return defaultInvoiceFormat != null ? defaultInvoiceFormat : InvoiceFormat.A4_PDF;
    }

    public void setDefaultInvoiceFormat(InvoiceFormat defaultInvoiceFormat) {
        this.defaultInvoiceFormat = defaultInvoiceFormat;
    }

    public int getDefaultLowStockThreshold() {
        return Math.max(0, defaultLowStockThreshold);
    }

    public void setDefaultLowStockThreshold(int defaultLowStockThreshold) {
        this.defaultLowStockThreshold = Math.max(0, defaultLowStockThreshold);
    }

    public boolean isRepeatedScanIncrementsQty() {
        return repeatedScanIncrementsQty;
    }

    public void setRepeatedScanIncrementsQty(boolean repeatedScanIncrementsQty) {
        this.repeatedScanIncrementsQty = repeatedScanIncrementsQty;
    }

    public boolean isAutoBackupEnabled() {
        return autoBackupEnabled;
    }

    public void setAutoBackupEnabled(boolean autoBackupEnabled) {
        this.autoBackupEnabled = autoBackupEnabled;
    }

    public int getAutoBackupIntervalMinutes() {
        return Math.max(5, autoBackupIntervalMinutes);
    }

    public void setAutoBackupIntervalMinutes(int autoBackupIntervalMinutes) {
        this.autoBackupIntervalMinutes = Math.max(5, autoBackupIntervalMinutes);
    }

    public boolean isAutoBackupBeforeRiskyOps() {
        return autoBackupBeforeRiskyOps;
    }

    public void setAutoBackupBeforeRiskyOps(boolean autoBackupBeforeRiskyOps) {
        this.autoBackupBeforeRiskyOps = autoBackupBeforeRiskyOps;
    }

    public int getMaxAutoBackupsToKeep() {
        return Math.max(3, maxAutoBackupsToKeep);
    }

    public void setMaxAutoBackupsToKeep(int maxAutoBackupsToKeep) {
        this.maxAutoBackupsToKeep = Math.max(3, maxAutoBackupsToKeep);
    }

    public boolean isLoginRequired() {
        return loginRequired;
    }

    public void setLoginRequired(boolean loginRequired) {
        this.loginRequired = loginRequired;
    }

    public boolean isCashierLockEnabled() {
        return cashierLockEnabled;
    }

    public void setCashierLockEnabled(boolean cashierLockEnabled) {
        this.cashierLockEnabled = cashierLockEnabled;
    }

    public int getAutoLockMinutes() {
        return Math.max(0, autoLockMinutes);
    }

    public void setAutoLockMinutes(int autoLockMinutes) {
        this.autoLockMinutes = Math.max(0, autoLockMinutes);
    }

    public String getReceiptFooter() {
        return receiptFooter != null ? receiptFooter : "";
    }

    public void setReceiptFooter(String receiptFooter) {
        this.receiptFooter = receiptFooter;
    }

    public List<UserAccount> getUsers() {
        if (users == null) {
            users = new ArrayList<>();
        }
        return users;
    }

    public void setUsers(List<UserAccount> users) {
        this.users = users != null ? users : new ArrayList<>();
    }
}
