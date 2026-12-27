package com.textilebilling;

import static org.junit.jupiter.api.Assertions.*;

import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.service.AppContext;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.StorageException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StorageAndBackupTest {

    @TempDir
    Path tempDir;

    @Test
    void backupAndRestoreRecoversPreviousStateAndRejectsCorruptBackup() throws Exception {
        AppContext ctx = new AppContext(new AppPaths(tempDir));

        Product p = new Product();
        p.setName("Cotton Kurti");
        p.setCategory("Kurti");
        p = ctx.getProductService().addProduct(p);

        ProductVariant v = new ProductVariant();
        v.setProductId(p.getProductId());
        v.setBarcode("8907777000014");
        v.setSellingPrice(new BigDecimal("850.00"));
        v.setQuantityOnHand(12);
        ctx.getProductService().addVariant(v);

        Path backupZip = ctx.getBackupService().createBackup("manual", 10);
        assertTrue(Files.exists(backupZip));

        // Corrupt the backup test
        Path badZip = tempDir.resolve("backups").resolve("bad.zip");
        Files.writeString(badZip, "not a zip file", StandardCharsets.UTF_8);
        assertThrows(StorageException.class, () -> ctx.getBackupService().restoreBackup(badZip));

        // Modify live data by adding another product
        Product extra = new Product();
        extra.setName("Temporary Scarf");
        extra.setCategory("Accessory");
        ctx.getProductService().addProduct(extra);
        assertEquals(2, ctx.getProductService().getAllProducts().size());

        // Restore valid backup and verify state reverted cleanly
        ctx.getBackupService().restoreBackup(backupZip);
        ctx.reloadAll();
        assertEquals(1, ctx.getProductService().getAllProducts().size());
        assertEquals("Cotton Kurti", ctx.getProductService().getAllProducts().get(0).getName());

        // Ensure corrupted data file throws a clear error instead of silently overwriting
        Files.writeString(ctx.getPaths().getProductsFile(), "{ invalid json", StandardCharsets.UTF_8);
        assertThrows(StorageException.class, () -> new AppContext(new AppPaths(tempDir)));
        assertEquals("{ invalid json", Files.readString(ctx.getPaths().getProductsFile(), StandardCharsets.UTF_8));
    }
}
