package com.textilebilling.service;

import com.textilebilling.invoice.InvoiceGenerator;
import com.textilebilling.invoice.ReceiptPrinter;
import com.textilebilling.storage.AppLogger;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.storage.BackupService;
import com.textilebilling.storage.JsonStorage;
import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Dependency wiring container holding all services for the desktop application lifecycle.
 */
public class AppContext {
    private final AppPaths paths;
    private final AppLogger logger;
    private final JsonStorage storage;
    private final BackupService backupService;
    private final SettingsService settingsService;
    private final AuthService authService;
    private final ProductService productService;
    private final BarcodeService barcodeService;
    private final InventoryService inventoryService;
    private final InvoiceGenerator invoiceGenerator;
    private final ReceiptPrinter receiptPrinter;
    private final BillingService billingService;
    private final ReportService reportService;

    private ScheduledExecutorService backupScheduler;
    private ScheduledFuture<?> backupTask;

    public AppContext(AppPaths paths) {
        this.paths = paths;
        try {
            this.paths.ensureDirectories();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to create application folders at "
                    + paths.getBaseDir() + ": " + ex.getMessage(), ex);
        }
        this.logger = new AppLogger(paths.getLogFile());
        this.storage = new JsonStorage(logger);
        this.backupService = new BackupService(paths, storage, logger);
        this.settingsService = new SettingsService(paths, storage);
        this.authService = new AuthService(settingsService);
        this.productService = new ProductService(paths, storage);
        this.barcodeService = new BarcodeService(productService);
        this.inventoryService = new InventoryService(paths, storage, productService);
        this.invoiceGenerator = new InvoiceGenerator();
        this.receiptPrinter = new ReceiptPrinter(invoiceGenerator);
        this.billingService = new BillingService(paths, storage, settingsService,
                inventoryService, backupService, invoiceGenerator, logger);
        this.productService.setVariantSalesHistoryChecker(billingService::hasSalesHistoryForVariant);
        this.reportService = new ReportService(billingService, productService, inventoryService);
        logger.info("Initialized TextileBilling at " + paths.getBaseDir());
    }

    public synchronized void reloadAll() {
        settingsService.reload();
        productService.reload();
        inventoryService.reload();
        billingService.reload();
    }

    public synchronized void startOrRestartAutoBackup() {
        if (backupTask != null) {
            backupTask.cancel(false);
            backupTask = null;
        }
        var settings = settingsService.getSettings();
        if (!settings.isAutoBackupEnabled()) {
            return;
        }
        if (backupScheduler == null) {
            backupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "auto-backup-thread");
                t.setDaemon(true);
                return t;
            });
        }
        long minutes = Math.max(5, settings.getAutoBackupIntervalMinutes());
        backupTask = backupScheduler.scheduleAtFixedRate(() -> {
            try {
                backupService.createBackup("auto", settingsService.getSettings().getMaxAutoBackupsToKeep());
            } catch (RuntimeException ex) {
                logger.error("Automatic backup failed", ex);
            }
        }, minutes, minutes, TimeUnit.MINUTES);
    }

    public synchronized void shutdown() {
        if (backupScheduler != null) {
            backupScheduler.shutdownNow();
            backupScheduler = null;
        }
        logger.info("Application shut down cleanly.");
    }

    public AppPaths getPaths() {
        return paths;
    }

    public AppLogger getLogger() {
        return logger;
    }

    public JsonStorage getStorage() {
        return storage;
    }

    public BackupService getBackupService() {
        return backupService;
    }

    public SettingsService getSettingsService() {
        return settingsService;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public ProductService getProductService() {
        return productService;
    }

    public BarcodeService getBarcodeService() {
        return barcodeService;
    }

    public InventoryService getInventoryService() {
        return inventoryService;
    }

    public InvoiceGenerator getInvoiceGenerator() {
        return invoiceGenerator;
    }

    public ReceiptPrinter getReceiptPrinter() {
        return receiptPrinter;
    }

    public BillingService getBillingService() {
        return billingService;
    }

    public ReportService getReportService() {
        return reportService;
    }
}
