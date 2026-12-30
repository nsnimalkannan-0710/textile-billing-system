package com.textilebilling.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Represents a sellable SKU/variant of a textile product (unique size, colour, barcode, stock).
 */
public class ProductVariant {
    private String variantId;
    private String productId;
    private String size;
    private String colour;
    private String barcode;
    private BigDecimal purchasePrice = BigDecimal.ZERO;
    private BigDecimal sellingPrice = BigDecimal.ZERO;
    private BigDecimal discountPercent = BigDecimal.ZERO;
    /** Optional GST override; when null the parent product's defaultGstRate applies. */
    private BigDecimal gstRateOverride;
    private int quantityOnHand;
    private int lowStockThreshold = 5;
    private boolean active = true;
    private LocalDateTime updatedAt;

    public ProductVariant() {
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

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public BigDecimal getPurchasePrice() {
        return purchasePrice != null ? purchasePrice : BigDecimal.ZERO;
    }

    public void setPurchasePrice(BigDecimal purchasePrice) {
        this.purchasePrice = purchasePrice;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice != null ? sellingPrice : BigDecimal.ZERO;
    }

    public void setSellingPrice(BigDecimal sellingPrice) {
        this.sellingPrice = sellingPrice;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent != null ? discountPercent : BigDecimal.ZERO;
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountPercent = discountPercent != null ? discountPercent : BigDecimal.ZERO;
    }

    @JsonIgnore
    public BigDecimal getPriceAfterDiscount() {
        BigDecimal price = getSellingPrice();
        BigDecimal pct = getDiscountPercent();
        if (pct.compareTo(BigDecimal.ZERO) <= 0) {
            return price.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal discount = price.multiply(pct)
                .divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP);
        BigDecimal net = price.subtract(discount);
        if (net.compareTo(BigDecimal.ZERO) < 0) {
            net = BigDecimal.ZERO;
        }
        return net.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getGstRateOverride() {
        return gstRateOverride;
    }

    public void setGstRateOverride(BigDecimal gstRateOverride) {
        this.gstRateOverride = gstRateOverride;
    }

    public int getQuantityOnHand() {
        return quantityOnHand;
    }

    public void setQuantityOnHand(int quantityOnHand) {
        this.quantityOnHand = quantityOnHand;
    }

    public int getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(int lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isLowStock() {
        return active && quantityOnHand <= lowStockThreshold;
    }
}
