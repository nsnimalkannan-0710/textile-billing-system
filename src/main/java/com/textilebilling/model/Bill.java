package com.textilebilling.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Completed sales invoice/bill persisted both in sales.json and as an individual file in bills/.
 */
public class Bill {
    private String billId;
    private String invoiceNumber;
    private LocalDateTime timestamp;
    private String cashierName;
    private String customerName;
    private String customerPhone;
    private PaymentMethod paymentMethod = PaymentMethod.CASH;
    private String paymentReference;
    private List<BillItem> items = new ArrayList<>();
    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal lineDiscountTotal = BigDecimal.ZERO;
    private BigDecimal billDiscountPercent = BigDecimal.ZERO;
    private BigDecimal billDiscountAmount = BigDecimal.ZERO;
    private BigDecimal taxableTotal = BigDecimal.ZERO;
    private BigDecimal taxTotal = BigDecimal.ZERO;
    private BigDecimal cgstTotal = BigDecimal.ZERO;
    private BigDecimal sgstTotal = BigDecimal.ZERO;
    private BigDecimal igstTotal = BigDecimal.ZERO;
    private BigDecimal roundOff = BigDecimal.ZERO;
    private BigDecimal grandTotal = BigDecimal.ZERO;
    private BigDecimal amountPaid = BigDecimal.ZERO;
    private BigDecimal changeDue = BigDecimal.ZERO;
    private boolean gstEnabled;
    private TaxPricingMode taxPricingMode = TaxPricingMode.EXCLUSIVE;
    private String shopState;
    private String placeOfSupply;
    private boolean interState;
    private String invoicePdfPath;
    private String notes;

    public Bill() {
    }

    public String getBillId() {
        return billId;
    }

    public void setBillId(String billId) {
        this.billId = billId;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getCashierName() {
        return cashierName;
    }

    public void setCashierName(String cashierName) {
        this.cashierName = cashierName;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod != null ? paymentMethod : PaymentMethod.CASH;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }

    public List<BillItem> getItems() {
        return items != null ? items : new ArrayList<>();
    }

    public void setItems(List<BillItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public BigDecimal getSubtotal() {
        return subtotal != null ? subtotal : BigDecimal.ZERO;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }

    public BigDecimal getLineDiscountTotal() {
        return lineDiscountTotal != null ? lineDiscountTotal : BigDecimal.ZERO;
    }

    public void setLineDiscountTotal(BigDecimal lineDiscountTotal) {
        this.lineDiscountTotal = lineDiscountTotal;
    }

    public BigDecimal getBillDiscountPercent() {
        return billDiscountPercent != null ? billDiscountPercent : BigDecimal.ZERO;
    }

    public void setBillDiscountPercent(BigDecimal billDiscountPercent) {
        this.billDiscountPercent = billDiscountPercent;
    }

    public BigDecimal getBillDiscountAmount() {
        return billDiscountAmount != null ? billDiscountAmount : BigDecimal.ZERO;
    }

    public void setBillDiscountAmount(BigDecimal billDiscountAmount) {
        this.billDiscountAmount = billDiscountAmount;
    }

    public BigDecimal getTaxableTotal() {
        return taxableTotal != null ? taxableTotal : BigDecimal.ZERO;
    }

    public void setTaxableTotal(BigDecimal taxableTotal) {
        this.taxableTotal = taxableTotal;
    }

    public BigDecimal getTaxTotal() {
        return taxTotal != null ? taxTotal : BigDecimal.ZERO;
    }

    public void setTaxTotal(BigDecimal taxTotal) {
        this.taxTotal = taxTotal;
    }

    public BigDecimal getCgstTotal() {
        return cgstTotal != null ? cgstTotal : BigDecimal.ZERO;
    }

    public void setCgstTotal(BigDecimal cgstTotal) {
        this.cgstTotal = cgstTotal;
    }

    public BigDecimal getSgstTotal() {
        return sgstTotal != null ? sgstTotal : BigDecimal.ZERO;
    }

    public void setSgstTotal(BigDecimal sgstTotal) {
        this.sgstTotal = sgstTotal;
    }

    public BigDecimal getIgstTotal() {
        return igstTotal != null ? igstTotal : BigDecimal.ZERO;
    }

    public void setIgstTotal(BigDecimal igstTotal) {
        this.igstTotal = igstTotal;
    }

    public BigDecimal getRoundOff() {
        return roundOff != null ? roundOff : BigDecimal.ZERO;
    }

    public void setRoundOff(BigDecimal roundOff) {
        this.roundOff = roundOff;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal != null ? grandTotal : BigDecimal.ZERO;
    }

    public void setGrandTotal(BigDecimal grandTotal) {
        this.grandTotal = grandTotal;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid != null ? amountPaid : BigDecimal.ZERO;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
    }

    public BigDecimal getChangeDue() {
        return changeDue != null ? changeDue : BigDecimal.ZERO;
    }

    public void setChangeDue(BigDecimal changeDue) {
        this.changeDue = changeDue;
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

    public String getShopState() {
        return shopState != null ? shopState : "";
    }

    public void setShopState(String shopState) {
        this.shopState = shopState != null ? shopState.trim() : "";
    }

    public String getPlaceOfSupply() {
        return placeOfSupply != null ? placeOfSupply : "";
    }

    public void setPlaceOfSupply(String placeOfSupply) {
        this.placeOfSupply = placeOfSupply != null ? placeOfSupply.trim() : "";
    }

    public boolean isInterState() {
        return interState;
    }

    public void setInterState(boolean interState) {
        this.interState = interState;
    }

    public String getInvoicePdfPath() {
        return invoicePdfPath;
    }

    public void setInvoicePdfPath(String invoicePdfPath) {
        this.invoicePdfPath = invoicePdfPath;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public int getTotalQuantity() {
        int total = 0;
        for (BillItem item : getItems()) {
            total += item.getQuantity();
        }
        return total;
    }
}
