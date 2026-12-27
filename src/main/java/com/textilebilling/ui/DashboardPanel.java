package com.textilebilling.ui;

import com.textilebilling.model.Bill;
import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.StockMovementType;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.ReportService.DashboardStats;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Home dashboard showing today's sales, bills generated, product/variant counts,
 * low-stock warnings, and recent bills.
 */
public class DashboardPanel extends JPanel {
    private final AppContext context;
    private final Runnable openBillingAction;
    private final Runnable openProductsAction;

    private final JLabel todaySalesLabel = new JLabel("Rs. 0.00");
    private final JLabel todayBillsLabel = new JLabel("0");
    private final JLabel catalogCountLabel = new JLabel("0 / 0");
    private final JLabel lowStockCountLabel = new JLabel("0");

    private final DefaultTableModel lowStockModel;
    private final JTable lowStockTable;
    private final DefaultTableModel recentBillsModel;
    private final JTable recentBillsTable;

    private List<CatalogItem> currentLowStock = new ArrayList<>();
    private List<Bill> currentRecentBills = new ArrayList<>();

    public DashboardPanel(AppContext context, Runnable openBillingAction, Runnable openProductsAction) {
        this.context = context;
        this.openBillingAction = openBillingAction;
        this.openProductsAction = openProductsAction;

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.APP_BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel quickBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        quickBtns.setOpaque(false);
        JButton newBillBtn = Theme.primaryButton("+ New Bill (F2)");
        JButton addProdBtn = Theme.secondaryButton("+ Add Product");
        JButton backupBtn = Theme.secondaryButton("Backup Now");

        newBillBtn.addActionListener(e -> openBillingAction.run());
        addProdBtn.addActionListener(e -> {
            ProductDialog dlg = new ProductDialog(SwingUtilities.getWindowAncestor(this), context, null);
            dlg.setVisible(true);
            if (dlg.isSaved()) {
                refreshData();
            }
        });
        backupBtn.addActionListener(e -> {
            try {
                var file = context.getBackupService().createBackup("manual",
                        context.getSettingsService().getSettings().getMaxAutoBackupsToKeep());
                Theme.showInfo(this, "Backup Created", "Saved backup:\n" + file.getFileName());
            } catch (RuntimeException ex) {
                Theme.showError(this, "Backup Failed", ex.getMessage());
            }
        });

        quickBtns.add(backupBtn);
        quickBtns.add(addProdBtn);
        quickBtns.add(newBillBtn);

        add(Theme.pageHeader("Dashboard", "Overview of today's shop sales and stock alerts", quickBtns),
                BorderLayout.NORTH);

        // KPI Row
        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 14, 0));
        kpiRow.setOpaque(false);
        kpiRow.add(Theme.kpiCard("TODAY'S SALES", todaySalesLabel, "Completed bills today", Theme.PRIMARY));
        kpiRow.add(Theme.kpiCard("BILLS TODAY", todayBillsLabel, "Invoices generated", Theme.INFO));
        kpiRow.add(Theme.kpiCard("PRODUCTS / VARIANTS", catalogCountLabel, "Active sellable items", new java.awt.Color(79, 70, 229)));
        kpiRow.add(Theme.kpiCard("LOW-STOCK ALERTS", lowStockCountLabel, "Items at or below threshold", Theme.DANGER));

        // Tables Row
        lowStockModel = new DefaultTableModel(new String[]{"Product", "Size/Colour", "Barcode", "Stock", "Alert At"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        lowStockTable = new JTable(lowStockModel);
        Theme.styleTable(lowStockTable);
        lowStockTable.getColumnModel().getColumn(3).setCellRenderer(Theme.centerAlignedRenderer());
        lowStockTable.getColumnModel().getColumn(4).setCellRenderer(Theme.centerAlignedRenderer());
        lowStockTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    restockSelected();
                }
            }
        });

        JPanel lowCard = Theme.card();
        lowCard.setLayout(new BorderLayout(0, 10));
        JPanel lowHead = new JPanel(new BorderLayout());
        lowHead.setOpaque(false);
        JLabel lowTitle = new JLabel("Low-Stock Warnings");
        lowTitle.setFont(Theme.FONT_SECTION);
        JButton restockBtn = Theme.secondaryButton("Receive Stock");
        restockBtn.addActionListener(e -> restockSelected());
        lowHead.add(lowTitle, BorderLayout.WEST);
        lowHead.add(restockBtn, BorderLayout.EAST);
        lowCard.add(lowHead, BorderLayout.NORTH);
        lowCard.add(new JScrollPane(lowStockTable), BorderLayout.CENTER);

        recentBillsModel = new DefaultTableModel(new String[]{"Invoice #", "Date / Time", "Customer", "Payment", "Total"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        recentBillsTable = new JTable(recentBillsModel);
        Theme.styleTable(recentBillsTable);
        recentBillsTable.getColumnModel().getColumn(4).setCellRenderer(Theme.rightAlignedRenderer());
        recentBillsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    viewSelectedBill();
                }
            }
        });

        JPanel recentCard = Theme.card();
        recentCard.setLayout(new BorderLayout(0, 10));
        JPanel recHead = new JPanel(new BorderLayout());
        recHead.setOpaque(false);
        JLabel recTitle = new JLabel("Recent Bills");
        recTitle.setFont(Theme.FONT_SECTION);
        JButton viewBillBtn = Theme.secondaryButton("View / Reprint");
        viewBillBtn.addActionListener(e -> viewSelectedBill());
        recHead.add(recTitle, BorderLayout.WEST);
        recHead.add(viewBillBtn, BorderLayout.EAST);
        recentCard.add(recHead, BorderLayout.NORTH);
        recentCard.add(new JScrollPane(recentBillsTable), BorderLayout.CENTER);

        JPanel tablesRow = new JPanel(new GridLayout(1, 2, 14, 0));
        tablesRow.setOpaque(false);
        tablesRow.add(lowCard);
        tablesRow.add(recentCard);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(kpiRow, BorderLayout.NORTH);
        body.add(tablesRow, BorderLayout.CENTER);

        // Helpful onboarding strip when catalog is empty
        JPanel welcomeStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        welcomeStrip.setBackground(Theme.WARNING_BG);
        welcomeStrip.setBorder(new EmptyBorder(4, 10, 4, 10));
        JLabel wLbl = new JLabel("Tip: Your product catalog is empty. Add products manually or go to Settings to load a sample textile catalog.");
        wLbl.setForeground(Theme.WARNING_FG);
        JButton goProdBtn = Theme.secondaryButton("Open Products");
        goProdBtn.addActionListener(e -> openProductsAction.run());
        welcomeStrip.add(wLbl);
        welcomeStrip.add(goProdBtn);
        welcomeStrip.setVisible(false);
        body.add(welcomeStrip, BorderLayout.SOUTH);

        add(body, BorderLayout.CENTER);
        putClientProperty("welcomeStrip", welcomeStrip);
        refreshData();
    }

    public void refreshData() {
        String cur = context.getSettingsService().getSettings().getCurrencySymbol();
        DashboardStats stats = context.getReportService().getDashboardStats();

        todaySalesLabel.setText(ValidationUtils.formatMoney(stats.todaySales, cur));
        todayBillsLabel.setText(String.valueOf(stats.todayBills));
        catalogCountLabel.setText(stats.activeProducts + " / " + stats.activeVariants);
        lowStockCountLabel.setText(String.valueOf(stats.lowStockCount));

        currentLowStock = context.getInventoryService().getLowStockItems();
        lowStockModel.setRowCount(0);
        for (CatalogItem item : currentLowStock) {
            lowStockModel.addRow(new Object[]{
                    item.getProduct().getName(),
                    item.getVariantDescription(),
                    item.getVariant().getBarcode(),
                    item.getVariant().getQuantityOnHand(),
                    item.getVariant().getLowStockThreshold()
            });
        }

        currentRecentBills = context.getBillingService().getRecentBills(15);
        recentBillsModel.setRowCount(0);
        for (Bill bill : currentRecentBills) {
            recentBillsModel.addRow(new Object[]{
                    bill.getInvoiceNumber(),
                    bill.getTimestamp() != null ? ValidationUtils.DATE_TIME_FMT.format(bill.getTimestamp()) : "-",
                    ValidationUtils.isBlank(bill.getCustomerName()) ? "Walk-in" : bill.getCustomerName(),
                    bill.getPaymentMethod().getDisplayName(),
                    ValidationUtils.formatMoney(bill.getGrandTotal(), cur)
            });
        }

        JPanel welcomeStrip = (JPanel) getClientProperty("welcomeStrip");
        if (welcomeStrip != null) {
            welcomeStrip.setVisible(stats.activeVariants == 0);
        }
    }

    private void restockSelected() {
        int row = lowStockTable.getSelectedRow();
        if (row < 0 || row >= currentLowStock.size()) {
            Theme.showInfo(this, "Select Item", "Select a low-stock item first.");
            return;
        }
        StockAdjustmentDialog dlg = new StockAdjustmentDialog(
                SwingUtilities.getWindowAncestor(this), context, currentLowStock.get(row), StockMovementType.PURCHASE);
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            refreshData();
        }
    }

    private void viewSelectedBill() {
        int row = recentBillsTable.getSelectedRow();
        if (row < 0 || row >= currentRecentBills.size()) {
            Theme.showInfo(this, "Select Bill", "Select a bill to view or reprint.");
            return;
        }
        Bill bill = currentRecentBills.get(row);
        new InvoicePreviewDialog(SwingUtilities.getWindowAncestor(this), context, bill,
                "Invoice " + bill.getInvoiceNumber() + " — Reprint / Export").setVisible(true);
    }
}
