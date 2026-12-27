package com.textilebilling.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents a textile product family (e.g., "Cotton Formal Shirt").
 * Individual sellable size/colour/barcode combinations are stored as {@link ProductVariant}.
 */
public class Product {
    private String productId;
    private String name;
    private String category;
    private String brand;
    private String hsnCode;
    private String description;
    private BigDecimal defaultGstRate = BigDecimal.ZERO;
    private boolean active = true;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Product() {
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getHsnCode() {
        return hsnCode;
    }

    public void setHsnCode(String hsnCode) {
        this.hsnCode = hsnCode;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getDefaultGstRate() {
        return defaultGstRate != null ? defaultGstRate : BigDecimal.ZERO;
    }

    public void setDefaultGstRate(BigDecimal defaultGstRate) {
        this.defaultGstRate = defaultGstRate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
