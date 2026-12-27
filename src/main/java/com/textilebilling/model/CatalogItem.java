package com.textilebilling.model;

import java.math.BigDecimal;

/**
 * Joined view of a {@link Product} and one sellable {@link ProductVariant}.
 */
public class CatalogItem {
    private final Product product;
    private final ProductVariant variant;

    public CatalogItem(Product product, ProductVariant variant) {
        this.product = product;
        this.variant = variant;
    }

    public Product getProduct() {
        return product;
    }

    public ProductVariant getVariant() {
        return variant;
    }

    public BigDecimal getEffectiveGstRate() {
        if (variant.getGstRateOverride() != null) {
            return variant.getGstRateOverride();
        }
        return product.getDefaultGstRate();
    }

    public boolean isEffectivelyActive() {
        return product.isActive() && variant.isActive();
    }

    public String getVariantDescription() {
        String s = variant.getSize() != null ? variant.getSize().trim() : "";
        String c = variant.getColour() != null ? variant.getColour().trim() : "";
        if (!s.isEmpty() && !c.isEmpty()) {
            return s + " / " + c;
        }
        return !s.isEmpty() ? s : c;
    }
}
