package com.textilebilling.storage;

import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrapper serialized into data/products.json.
 */
public class ProductsData {
    private List<Product> products = new ArrayList<>();
    private List<ProductVariant> variants = new ArrayList<>();

    public ProductsData() {
    }

    public List<Product> getProducts() {
        if (products == null) {
            products = new ArrayList<>();
        }
        return products;
    }

    public void setProducts(List<Product> products) {
        this.products = products != null ? products : new ArrayList<>();
    }

    public List<ProductVariant> getVariants() {
        if (variants == null) {
            variants = new ArrayList<>();
        }
        return variants;
    }

    public void setVariants(List<ProductVariant> variants) {
        this.variants = variants != null ? variants : new ArrayList<>();
    }
}
