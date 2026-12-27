package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.model.StockMovementType;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.InventoryService.BatchStockItem;
import com.textilebilling.storage.AppPaths;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryBatchTest {

    @TempDir
    Path tempDir;

    @Test
    void receiveStockBatchAggregatesDuplicatesAndLogsPurchaseEntries() {
        AppContext ctx = new AppContext(new AppPaths(tempDir));

        Product p = new Product();
        p.setName("Cotton Shirt");
        p.setCategory("Shirt");
        p = ctx.getProductService().addProduct(p);

        ProductVariant v1 = new ProductVariant();
        v1.setProductId(p.getProductId());
        v1.setSize("M");
        v1.setColour("White");
        v1.setBarcode("8901234000011");
        v1.setSellingPrice(new BigDecimal("999.00"));
        v1.setQuantityOnHand(5);
        v1 = ctx.getProductService().addVariant(v1);

        ProductVariant v2 = new ProductVariant();
        v2.setProductId(p.getProductId());
        v2.setSize("L");
        v2.setColour("Blue");
        v2.setBarcode("8901234000028");
        v2.setSellingPrice(new BigDecimal("999.00"));
        v2.setQuantityOnHand(2);
        v2 = ctx.getProductService().addVariant(v2);

        int totalAdded = ctx.getInventoryService().receiveStockBatch(
                List.of(
                        new BatchStockItem(v1.getVariantId(), 40),
                        new BatchStockItem(v1.getVariantId(), 60),
                        new BatchStockItem(v2.getVariantId(), 25)
                ),
                "SUP-INV-101",
                "Morning shipment",
                "Admin"
        );

        assertEquals(125, totalAdded);
        assertEquals(105, ctx.getProductService().getVariantById(v1.getVariantId()).orElseThrow().getQuantityOnHand());
        assertEquals(27, ctx.getProductService().getVariantById(v2.getVariantId()).orElseThrow().getQuantityOnHand());
        assertEquals(2, ctx.getInventoryService().getStockHistory("SUP-INV-101").size());
        assertEquals(StockMovementType.PURCHASE,
                ctx.getInventoryService().getStockHistory("SUP-INV-101").get(0).getType());

        // Invalid entry rejects whole batch without mutating stock
        String validId = v1.getVariantId();
        assertThrows(IllegalArgumentException.class, () -> ctx.getInventoryService().receiveStockBatch(
                List.of(
                        new BatchStockItem(validId, 10),
                        new BatchStockItem("MISSING-ID", 5)
                ),
                "SUP-INV-BAD",
                "",
                "Admin"
        ));
        assertEquals(105, ctx.getProductService().getVariantById(validId).orElseThrow().getQuantityOnHand());
    }
}
