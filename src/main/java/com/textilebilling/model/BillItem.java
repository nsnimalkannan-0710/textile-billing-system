package com.textilebilling.model;

import java.math.BigDecimal;

/**
 * Represents one line item on a bill/invoice.
 * Computed tax and total fields are stored at sale time so historical invoices never drift.
 */
public class BillItem {
    private String variantId;
    private String productId;
    private String barcode;
    private String productName;
    private String category;
    private String hsnCode;
    private String size;
    private String colour;
    /** Unit cost/purchase price captured at sale time so historical profit never drifts. */
    private BigDecimal costPrice;
    private BigDecimal unitPrice = BigDecimal.ZERO;
    private int quantity;
    private BigDecimal discountPercent = BigDecimal.ZERO;
    private BigDecimal discountAmount = BigDecimal.ZERO;
    private BigDecimal gstRate = BigDecimal.ZERO;
    private BigDecimal taxableAmount = BigDecimal.ZERO;
    private BigDecimal taxAmount = BigDecimal.ZERO;
    private BigDecimal cgstAmount = BigDecimal.ZERO;
    private BigDecimal sgstAmount = BigDecimal.ZERO;
    private BigDecimal igstAmount = BigDecimal.ZERO;
    /** Explicit 5% or 18% choice made by cashier for ambiguous inclusive HSN 61/62 items. */
    private BigDecimal chosenGstRate;
    /** Set during calculation when an inclusive HSN 61/62 item falls in (2625, 2950] with no valid choice. */
    private boolean gstChoiceRequired;
    private BigDecimal lineTotal = BigDecimal.ZERO;

    public BillItem() {
    }

    public BillItem copy() {
        BillItem c = new BillItem();
        c.variantId = this.variantId;
        c.productId = this.productId;
        c.barcode = this.barcode;
        c.productName = this.productName;
        c.category = this.category;
        c.hsnCode = this.hsnCode;
        c.size = this.size;
        c.colour = this.colour;
        c.costPrice = this.costPrice;
        c.unitPrice = this.unitPrice;
        c.quantity = this.quantity;
        c.discountPercent = this.discountPercent;
        c.discountAmount = this.discountAmount;
        c.gstRate = this.gstRate;
        c.taxableAmount = this.taxableAmount;
        c.taxAmount = this.taxAmount;
        c.cgstAmount = this.cgstAmount;
        c.sgstAmount = this.sgstAmount;
        c.igstAmount = this.igstAmount;
        c.chosenGstRate = this.chosenGstRate;
        c.gstChoiceRequired = this.gstChoiceRequired;
        c.lineTotal = this.lineTotal;
        return c;
    }

    public String getVariantId() {
        return variantId;
    }

    public void setVariantId(String variantId) {
        this.variantId = variantId;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getHsnCode() {
        return hsnCode;
    }

    public void setHsnCode(String hsnCode) {
        this.hsnCode = hsnCode;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public String getColour() {
        return colour;
    }

    public void setColour(String colour) {
        this.colour = colour;
    }

    public BigDecimal getCostPrice() {
        return costPrice;
    }

    public void setCostPrice(BigDecimal costPrice) {
        this.costPrice = costPrice;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice != null ? unitPrice : BigDecimal.ZERO;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent != null ? discountPercent : BigDecimal.ZERO;
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountPercent = discountPercent;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount != null ? discountAmount : BigDecimal.ZERO;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public BigDecimal getGstRate() {
        return gstRate != null ? gstRate : BigDecimal.ZERO;
    }

    public void setGstRate(BigDecimal gstRate) {
        this.gstRate = gstRate;
    }

    public BigDecimal getTaxableAmount() {
        return taxableAmount != null ? taxableAmount : BigDecimal.ZERO;
    }

    public void setTaxableAmount(BigDecimal taxableAmount) {
        this.taxableAmount = taxableAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount != null ? taxAmount : BigDecimal.ZERO;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public BigDecimal getCgstAmount() {
        return cgstAmount != null ? cgstAmount : BigDecimal.ZERO;
    }

    public void setCgstAmount(BigDecimal cgstAmount) {
        this.cgstAmount = cgstAmount;
    }

    public BigDecimal getSgstAmount() {
        return sgstAmount != null ? sgstAmount : BigDecimal.ZERO;
    }

    public void setSgstAmount(BigDecimal sgstAmount) {
        this.sgstAmount = sgstAmount;
    }

    public BigDecimal getIgstAmount() {
        return igstAmount != null ? igstAmount : BigDecimal.ZERO;
    }

    public void setIgstAmount(BigDecimal igstAmount) {
        this.igstAmount = igstAmount;
    }

    public BigDecimal getChosenGstRate() {
        return chosenGstRate;
    }

    public void setChosenGstRate(BigDecimal chosenGstRate) {
        this.chosenGstRate = chosenGstRate;
    }

    public boolean isGstChoiceRequired() {
        return gstChoiceRequired;
    }

    public void setGstChoiceRequired(boolean gstChoiceRequired) {
        this.gstChoiceRequired = gstChoiceRequired;
    }

    public BigDecimal getLineTotal() {
        return lineTotal != null ? lineTotal : BigDecimal.ZERO;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
}
