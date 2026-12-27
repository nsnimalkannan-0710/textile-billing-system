package com.textilebilling.ui;

import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.StockEntry;
import com.textilebilling.model.StockMovementType;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.InventoryService.BatchStockItem;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Stock management panel with:
 * - Current Stock (low-stock highlighting & quick adjustments)
 * - Scan Stock-In (Bulk +100 mode & Rapid +1-per-scan mode, plus unknown-barcode auto-register)
 * - Stock Movement History
 */
public class InventoryPanel extends JPanel {
    private final AppContext context;
    private final Runnable onDataChanged;
    private final JTabbedPane tabs = new JTabbedPane();

    // Current stock tab
    private final JTextField stockSearchField = new JTextField(20);
    private final JCheckBox lowOnlyCheck = new JCheckBox("Low stock only");
    private final DefaultTableModel stockModel;
    private final JTable stockTable;
    private List<CatalogItem> currentStockItems = new ArrayList<>();

    // Scan Stock-In tab
    private final JRadioButton bulkModeRadio = new JRadioButton("Bulk Mode (scan once, enter qty e.g. 100)", true);
    private final JRadioButton rapidModeRadio = new JRadioButton("Rapid Scan Mode (+1 per beep, commit batch)");
    private final JTextField scanBarcodeField = new JTextField();
    private final JTextField scanRefField = new JTextField(16);
    private final JTextField scanNoteField = new JTextField(16);
    private final JLabel scanFeedbackBanner = new JLabel("  Scan a barcode or type it manually and press Enter.");

    // Bulk mode detail labels & quantity input
    private final JPanel bulkDetailCard = Theme.card();
    private final JLabel detNameLbl = new JLabel("-");
    private final JLabel detMetaLbl = new JLabel("-");
    private final JLabel detBarcodeLbl = new JLabel("-");
    private final JLabel detPriceLbl = new JLabel("-");
    private final JLabel detGstLbl = new JLabel("-");
    private final JLabel detStockLbl = new JLabel("-");
    private final JTextField bulkQtyField = new JTextField("1", 10);
    private CatalogItem activeBulkItem;

    // Rapid scan staging table
    private final Map<String, Integer> stagedQtyByVariant = new LinkedHashMap<>();
    private final DefaultTableModel stagedModel;
    private final JTable stagedTable;
    private final JLabel stagedTotalsLbl = new JLabel("Staged: 0 item(s) | 0 unit(s)");

    // History tab
    private final JTextField historySearchField = new JTextField(22);
    private final DefaultTableModel historyModel;
    private final JTable historyTable;

    public InventoryPanel(AppContext context, Runnable onDataChanged) {
        this.context = context;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.APP_BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel topBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topBtns.setOpaque(false);
        JButton scanInShortcutBtn = Theme.primaryButton("Scan Stock-In");
        JButton addStockBtn = Theme.secondaryButton("+ Receive Stock");
        JButton adjustBtn = Theme.secondaryButton("Adjust / Correct");
        scanInShortcutBtn.addActionListener(e -> {
            tabs.setSelectedIndex(1);
            focusScanField();
        });
        addStockBtn.addActionListener(e -> openAdjustment(StockMovementType.PURCHASE));
        adjustBtn.addActionListener(e -> openAdjustment(StockMovementType.CORRECTION));
        topBtns.add(adjustBtn);
        topBtns.add(addStockBtn);
        topBtns.add(scanInShortcutBtn);

        add(Theme.pageHeader("Inventory & Stock",
                "Track stock quantities, scan incoming shipments in bulk or one-by-one, and review history", topBtns),
                BorderLayout.NORTH);

        tabs.setFont(Theme.FONT_BOLD);

        // Tab 1: Current Stock
        JPanel stockTab = Theme.card();
        stockTab.setLayout(new BorderLayout(0, 10));

        JPanel stockFilters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        stockFilters.setOpaque(false);
        stockFilters.add(new JLabel("Search:"));
        stockFilters.add(stockSearchField);
        stockFilters.add(lowOnlyCheck);

        stockSearchField.getDocument().addDocumentListener(docListener(this::refreshStockTable));
        lowOnlyCheck.addActionListener(e -> refreshStockTable());

        stockModel = new DefaultTableModel(
                new String[]{"Product", "Category", "Size / Colour", "Barcode", "In Stock", "Alert Threshold", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        stockTable = new JTable(stockModel);
        Theme.styleTable(stockTable);
        stockTable.getColumnModel().getColumn(4).setCellRenderer(Theme.centerAlignedRenderer());
        stockTable.getColumnModel().getColumn(5).setCellRenderer(Theme.centerAlignedRenderer());
        stockTable.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                setHorizontalAlignment(JLabel.CENTER);
                if (!isSelected) {
                    String s = String.valueOf(value);
                    if ("OUT OF STOCK".equals(s)) {
                        c.setBackground(Theme.DANGER_BG);
                        c.setForeground(Theme.DANGER_FG);
                    } else if ("LOW STOCK".equals(s)) {
                        c.setBackground(Theme.WARNING_BG);
                        c.setForeground(Theme.WARNING_FG);
                    } else {
                        c.setBackground(Theme.SUCCESS_BG);
                        c.setForeground(Theme.SUCCESS_FG);
                    }
                }
                return c;
            }
        });

        stockTab.add(stockFilters, BorderLayout.NORTH);
        stockTab.add(new JScrollPane(stockTable), BorderLayout.CENTER);

        // Tab 2: Scan Stock-In
        stagedModel = new DefaultTableModel(
                new String[]{"Product", "Size / Colour", "Barcode", "Current Stock", "Adding Qty", "New Stock"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        stagedTable = new JTable(stagedModel);
        Theme.styleTable(stagedTable);
        stagedTable.getColumnModel().getColumn(3).setCellRenderer(Theme.centerAlignedRenderer());
        stagedTable.getColumnModel().getColumn(4).setCellRenderer(Theme.centerAlignedRenderer());
        stagedTable.getColumnModel().getColumn(5).setCellRenderer(Theme.centerAlignedRenderer());
        JPanel scanStockInTab = buildScanStockInTab();

        // Tab 3: Movement History
        JPanel historyTab = Theme.card();
        historyTab.setLayout(new BorderLayout(0, 10));

        JPanel histFilters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        histFilters.setOpaque(false);
        histFilters.add(new JLabel("Filter history:"));
        histFilters.add(historySearchField);
        historySearchField.getDocument().addDocumentListener(docListener(this::refreshHistoryTable));

        historyModel = new DefaultTableModel(
                new String[]{"Date / Time", "Product", "Size/Colour", "Barcode", "Type", "Change", "After", "Reference", "User", "Note"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        historyTable = new JTable(historyModel);
        Theme.styleTable(historyTable);
        historyTable.getColumnModel().getColumn(5).setCellRenderer(Theme.centerAlignedRenderer());
        historyTable.getColumnModel().getColumn(6).setCellRenderer(Theme.centerAlignedRenderer());

        historyTab.add(histFilters, BorderLayout.NORTH);
        historyTab.add(new JScrollPane(historyTable), BorderLayout.CENTER);

        tabs.addTab("Current Stock", stockTab);
        tabs.addTab("Scan Stock-In", scanStockInTab);
        tabs.addTab("Stock Movement History", historyTab);
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == 1) {
                focusScanField();
            }
        });

        add(tabs, BorderLayout.CENTER);
        refreshData();
    }

    private JPanel buildScanStockInTab() {
        JPanel container = new JPanel(new BorderLayout(0, 12));
        container.setOpaque(false);
        container.setBorder(new EmptyBorder(10, 4, 4, 4));

        // Top scanner bar & mode toggle
        JPanel topCard = Theme.card();
        topCard.setLayout(new BorderLayout(0, 10));

        JPanel modeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        modeRow.setOpaque(false);
        ButtonGroup bg = new ButtonGroup();
        bg.add(bulkModeRadio);
        bg.add(rapidModeRadio);
        bulkModeRadio.setFont(Theme.FONT_BOLD);
        rapidModeRadio.setFont(Theme.FONT_BOLD);
        bulkModeRadio.setOpaque(false);
        rapidModeRadio.setOpaque(false);
        modeRow.add(new JLabel("Mode:"));
        modeRow.add(bulkModeRadio);
        modeRow.add(rapidModeRadio);

        JPanel refRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        refRow.setOpaque(false);
        refRow.add(new JLabel("Supplier / Invoice Ref:"));
        refRow.add(scanRefField);
        refRow.add(new JLabel("Note:"));
        refRow.add(scanNoteField);

        JPanel inputRow = new JPanel(new BorderLayout(10, 0));
        inputRow.setOpaque(false);
        JLabel scanLbl = new JLabel("SCAN BARCODE:");
        scanLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        scanBarcodeField.setFont(new Font("Consolas", Font.BOLD, 18));
        scanBarcodeField.setPreferredSize(new Dimension(280, 42));
        scanBarcodeField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.PRIMARY, 2, true),
                new EmptyBorder(4, 10, 4, 10)
        ));
        scanBarcodeField.addActionListener(e -> handleStockScan());

        JButton lookupBtn = Theme.primaryButton("Scan / Lookup");
        lookupBtn.setPreferredSize(new Dimension(135, 42));
        lookupBtn.addActionListener(e -> handleStockScan());
        inputRow.add(scanLbl, BorderLayout.WEST);
        inputRow.add(scanBarcodeField, BorderLayout.CENTER);
        inputRow.add(lookupBtn, BorderLayout.EAST);

        scanFeedbackBanner.setOpaque(true);
        scanFeedbackBanner.setBackground(new Color(241, 245, 249));
        scanFeedbackBanner.setForeground(Theme.TEXT_SECONDARY);
        scanFeedbackBanner.setFont(Theme.FONT_BOLD);
        scanFeedbackBanner.setBorder(new EmptyBorder(6, 10, 6, 10));

        JPanel upperControls = new JPanel(new BorderLayout(0, 6));
        upperControls.setOpaque(false);
        upperControls.add(modeRow, BorderLayout.NORTH);
        upperControls.add(refRow, BorderLayout.CENTER);

        topCard.add(upperControls, BorderLayout.NORTH);
        topCard.add(inputRow, BorderLayout.CENTER);
        topCard.add(scanFeedbackBanner, BorderLayout.SOUTH);

        // Center area swaps cleanly between Bulk Details & Rapid Scan Staging
        JPanel modeContent = new JPanel(new BorderLayout(0, 12));
        modeContent.setOpaque(false);

        // Bulk Mode Card
        bulkDetailCard.setLayout(new BorderLayout(0, 12));
        JLabel bulkTitle = new JLabel("Scanned Product Details (Auto-Filled)");
        bulkTitle.setFont(Theme.FONT_SECTION);

        JPanel infoGrid = new JPanel(new GridLayout(3, 4, 10, 8));
        infoGrid.setOpaque(false);
        infoGrid.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));
        addInfoPair(infoGrid, "Product Name:", detNameLbl);
        addInfoPair(infoGrid, "Category / Brand:", detMetaLbl);
        addInfoPair(infoGrid, "Barcode:", detBarcodeLbl);
        addInfoPair(infoGrid, "Purchase / Selling:", detPriceLbl);
        addInfoPair(infoGrid, "GST Rate:", detGstLbl);
        addInfoPair(infoGrid, "Current Stock:", detStockLbl);

        JPanel qtyRow = new JPanel(new GridBagLayout());
        qtyRow.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 6, 4, 6);
        gc.anchor = GridBagConstraints.WEST;
        JLabel qLbl = new JLabel("Quantity to Add:");
        qLbl.setFont(new Font("Segoe UI", Font.BOLD, 14));
        bulkQtyField.setFont(new Font("Consolas", Font.BOLD, 18));
        bulkQtyField.setPreferredSize(new Dimension(130, 40));
        bulkQtyField.addActionListener(e -> commitBulkStock());

        JButton addBulkBtn = Theme.primaryButton("Add Stock Now (Enter)");
        addBulkBtn.setPreferredSize(new Dimension(190, 40));
        addBulkBtn.addActionListener(e -> commitBulkStock());

        JButton quick10 = Theme.secondaryButton("+10");
        JButton quick50 = Theme.secondaryButton("+50");
        JButton quick100 = Theme.secondaryButton("+100");
        quick10.addActionListener(e -> { bulkQtyField.setText("10"); bulkQtyField.requestFocusInWindow(); bulkQtyField.selectAll(); });
        quick50.addActionListener(e -> { bulkQtyField.setText("50"); bulkQtyField.requestFocusInWindow(); bulkQtyField.selectAll(); });
        quick100.addActionListener(e -> { bulkQtyField.setText("100"); bulkQtyField.requestFocusInWindow(); bulkQtyField.selectAll(); });

        gc.gridx = 0; qtyRow.add(qLbl, gc);
        gc.gridx = 1; qtyRow.add(bulkQtyField, gc);
        gc.gridx = 2; qtyRow.add(quick10, gc);
        gc.gridx = 3; qtyRow.add(quick50, gc);
        gc.gridx = 4; qtyRow.add(quick100, gc);
        gc.gridx = 5; qtyRow.add(addBulkBtn, gc);

        bulkDetailCard.add(bulkTitle, BorderLayout.NORTH);
        bulkDetailCard.add(infoGrid, BorderLayout.CENTER);
        bulkDetailCard.add(qtyRow, BorderLayout.SOUTH);

        // Rapid Scan Mode Card
        JPanel rapidCard = Theme.card();
        rapidCard.setLayout(new BorderLayout(0, 10));
        JPanel rapidHead = new JPanel(new BorderLayout());
        rapidHead.setOpaque(false);
        JLabel rTitle = new JLabel("Rapid Scan Staging List (Each scan adds +1 unit)");
        rTitle.setFont(Theme.FONT_SECTION);
        stagedTotalsLbl.setFont(Theme.FONT_BOLD);
        stagedTotalsLbl.setForeground(Theme.PRIMARY);
        rapidHead.add(rTitle, BorderLayout.WEST);
        rapidHead.add(stagedTotalsLbl, BorderLayout.EAST);

        JPanel rapidBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rapidBtns.setOpaque(false);
        JButton setQtyBtn = Theme.secondaryButton("Set Qty");
        JButton removeLineBtn = Theme.secondaryButton("Remove Line");
        JButton clearStagedBtn = Theme.secondaryButton("Clear List");
        JButton commitBatchBtn = Theme.primaryButton("Commit All Received Stock");

        setQtyBtn.addActionListener(e -> editStagedQty());
        removeLineBtn.addActionListener(e -> removeStagedLine());
        clearStagedBtn.addActionListener(e -> {
            stagedQtyByVariant.clear();
            refreshStagedTable();
            setScanFeedback("Staging list cleared.", false, false);
            focusScanField();
        });
        commitBatchBtn.addActionListener(e -> commitRapidBatch());

        rapidBtns.add(setQtyBtn);
        rapidBtns.add(removeLineBtn);
        rapidBtns.add(clearStagedBtn);
        rapidBtns.add(commitBatchBtn);

        rapidCard.add(rapidHead, BorderLayout.NORTH);
        rapidCard.add(new JScrollPane(stagedTable), BorderLayout.CENTER);
        rapidCard.add(rapidBtns, BorderLayout.SOUTH);

        Runnable updateModeView = () -> {
            modeContent.removeAll();
            if (bulkModeRadio.isSelected()) {
                modeContent.add(bulkDetailCard, BorderLayout.NORTH);
            } else {
                modeContent.add(rapidCard, BorderLayout.CENTER);
            }
            modeContent.revalidate();
            modeContent.repaint();
            focusScanField();
        };
        bulkModeRadio.addActionListener(e -> updateModeView.run());
        rapidModeRadio.addActionListener(e -> updateModeView.run());
        modeContent.add(bulkDetailCard, BorderLayout.NORTH);

        container.add(topCard, BorderLayout.NORTH);
        container.add(modeContent, BorderLayout.CENTER);
        return container;
    }

    private void handleStockScan() {
        String normalized = ValidationUtils.normalizeBarcode(scanBarcodeField.getText());
        scanBarcodeField.setText("");
        if (normalized.isEmpty()) {
            setScanFeedback("Please scan or enter a barcode.", true, false);
            focusScanField();
            return;
        }

        Optional<CatalogItem> match = context.getProductService().findByBarcode(normalized);
        if (match.isEmpty()) {
            setScanFeedback("New barcode detected: " + normalized + " (not in catalog yet).", true, false);
            boolean addNow = Theme.confirm(this, "New Barcode Detected",
                    "Barcode '" + normalized + "' is not in your catalog yet.\n\n"
                            + "Would you like to add this product now with this barcode pre-filled?");
            if (addNow) {
                ProductDialog dlg = new ProductDialog(SwingUtilities.getWindowAncestor(this), context, null, normalized);
                dlg.setVisible(true);
                if (dlg.isSaved() && dlg.getCreatedVariant() != null) {
                    refreshData();
                    if (onDataChanged != null) {
                        onDataChanged.run();
                    }
                    CatalogItem created = context.getProductService()
                            .getCatalogItemByVariantId(dlg.getCreatedVariant().getVariantId()).orElse(null);
                    if (created != null) {
                        showBulkItem(created);
                        setScanFeedback("Registered new product '" + created.getProduct().getName()
                                + "' with opening stock " + created.getVariant().getQuantityOnHand()
                                + ". Ready to add more or scan next item!", false, true);
                    }
                }
            }
            focusScanField();
            return;
        }

        CatalogItem item = match.get();
        if (bulkModeRadio.isSelected()) {
            showBulkItem(item);
            setScanFeedback("Loaded: " + item.getProduct().getName()
                    + (item.getVariantDescription().isEmpty() ? "" : " (" + item.getVariantDescription() + ")")
                    + " — enter received qty and press Enter.", false, true);
            SwingUtilities.invokeLater(() -> {
                bulkQtyField.requestFocusInWindow();
                bulkQtyField.selectAll();
            });
        } else {
            String vid = item.getVariant().getVariantId();
            int nextCount = stagedQtyByVariant.getOrDefault(vid, 0) + 1;
            stagedQtyByVariant.put(vid, nextCount);
            refreshStagedTable();
            setScanFeedback("+1 scanned: " + item.getProduct().getName()
                    + " (" + item.getVariantDescription() + ") — staged qty: " + nextCount, false, true);
            focusScanField();
        }
    }

    private void showBulkItem(CatalogItem item) {
        this.activeBulkItem = item;
        String cur = context.getSettingsService().getSettings().getCurrencySymbol();
        detNameLbl.setText(item.getProduct().getName());
        String brand = ValidationUtils.safeTrim(item.getProduct().getBrand());
        detMetaLbl.setText(item.getProduct().getCategory() + (brand.isEmpty() ? "" : " / " + brand)
                + (item.getVariantDescription().isEmpty() ? "" : " (" + item.getVariantDescription() + ")"));
        detBarcodeLbl.setText(item.getVariant().getBarcode());
        detPriceLbl.setText(ValidationUtils.formatPlainMoney(item.getVariant().getPurchasePrice())
                + " / " + ValidationUtils.formatMoney(item.getVariant().getSellingPrice(), cur));
        detGstLbl.setText(ValidationUtils.formatPlainMoney(item.getEffectiveGstRate()) + "%");
        detStockLbl.setText(String.valueOf(item.getVariant().getQuantityOnHand()));
    }

    private void clearBulkItem() {
        this.activeBulkItem = null;
        detNameLbl.setText("-");
        detMetaLbl.setText("-");
        detBarcodeLbl.setText("-");
        detPriceLbl.setText("-");
        detGstLbl.setText("-");
        detStockLbl.setText("-");
        bulkQtyField.setText("1");
    }

    private void commitBulkStock() {
        if (activeBulkItem == null) {
            setScanFeedback("Scan a barcode first before adding stock.", true, false);
            focusScanField();
            return;
        }
        try {
            int qty = ValidationUtils.parsePositiveInt(bulkQtyField.getText(), "Quantity to add");
            StockEntry entry = context.getInventoryService().adjustStock(
                    activeBulkItem.getVariant().getVariantId(),
                    StockMovementType.PURCHASE,
                    qty,
                    scanRefField.getText(),
                    ValidationUtils.isBlank(scanNoteField.getText()) ? "Barcode bulk stock-in" : scanNoteField.getText(),
                    context.getAuthService().getCurrentDisplayName()
            );
            setScanFeedback("Updated! Added +" + qty + " to " + entry.getProductName()
                    + ". New stock: " + entry.getResultingQuantity(), false, true);
            clearBulkItem();
            refreshData();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
            focusScanField();
        } catch (RuntimeException ex) {
            setScanFeedback(ex.getMessage(), true, false);
            Theme.showError(this, "Stock Update Error", ex.getMessage());
        }
    }

    private void refreshStagedTable() {
        stagedModel.setRowCount(0);
        int totalUnits = 0;
        for (Map.Entry<String, Integer> entry : stagedQtyByVariant.entrySet()) {
            CatalogItem item = context.getProductService().getCatalogItemByVariantId(entry.getKey()).orElse(null);
            if (item == null) {
                continue;
            }
            int current = item.getVariant().getQuantityOnHand();
            int add = entry.getValue();
            totalUnits += add;
            stagedModel.addRow(new Object[]{
                    item.getProduct().getName(),
                    item.getVariantDescription(),
                    item.getVariant().getBarcode(),
                    current,
                    "+" + add,
                    current + add
            });
        }
        stagedTotalsLbl.setText("Staged: " + stagedQtyByVariant.size() + " item(s) | " + totalUnits + " unit(s)");
    }

    private String getSelectedStagedVariantId() {
        int row = stagedTable.getSelectedRow();
        if (row < 0) {
            Theme.showInfo(this, "Select Line", "Select a staged item row first.");
            return null;
        }
        int i = 0;
        for (String key : stagedQtyByVariant.keySet()) {
            if (i == row) {
                return key;
            }
            i++;
        }
        return null;
    }

    private void editStagedQty() {
        String vid = getSelectedStagedVariantId();
        if (vid == null) {
            focusScanField();
            return;
        }
        int current = stagedQtyByVariant.getOrDefault(vid, 1);
        String input = JOptionPane.showInputDialog(this, "Enter received quantity:", current);
        if (input != null) {
            try {
                int qty = ValidationUtils.parsePositiveInt(input, "Received quantity");
                stagedQtyByVariant.put(vid, qty);
                refreshStagedTable();
            } catch (IllegalArgumentException ex) {
                setScanFeedback(ex.getMessage(), true, false);
            }
        }
        focusScanField();
    }

    private void removeStagedLine() {
        String vid = getSelectedStagedVariantId();
        if (vid != null) {
            stagedQtyByVariant.remove(vid);
            refreshStagedTable();
        }
        focusScanField();
    }

    private void commitRapidBatch() {
        if (stagedQtyByVariant.isEmpty()) {
            setScanFeedback("Scan at least one product before committing.", true, false);
            focusScanField();
            return;
        }
        try {
            List<BatchStockItem> batch = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : stagedQtyByVariant.entrySet()) {
                batch.add(new BatchStockItem(entry.getKey(), entry.getValue()));
            }
            int totalUnits = context.getInventoryService().receiveStockBatch(
                    batch,
                    scanRefField.getText(),
                    ValidationUtils.isBlank(scanNoteField.getText()) ? "Rapid barcode stock-in" : scanNoteField.getText(),
                    context.getAuthService().getCurrentDisplayName()
            );
            int skuCount = stagedQtyByVariant.size();
            stagedQtyByVariant.clear();
            refreshStagedTable();
            refreshData();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
            setScanFeedback("Committed! Added " + totalUnits + " unit(s) across " + skuCount + " product variant(s).",
                    false, true);
            Theme.showInfo(this, "Stock Updated",
                    "Successfully added " + totalUnits + " unit(s) across " + skuCount + " variant(s).");
            focusScanField();
        } catch (RuntimeException ex) {
            setScanFeedback(ex.getMessage(), true, false);
            Theme.showError(this, "Batch Stock-In Failed", ex.getMessage());
        }
    }

    private void focusScanField() {
        SwingUtilities.invokeLater(() -> {
            scanBarcodeField.requestFocusInWindow();
            scanBarcodeField.selectAll();
        });
    }

    private void setScanFeedback(String message, boolean error, boolean success) {
        scanFeedbackBanner.setText("  " + message);
        if (error) {
            scanFeedbackBanner.setBackground(Theme.WARNING_BG);
            scanFeedbackBanner.setForeground(Theme.WARNING_FG);
        } else if (success) {
            scanFeedbackBanner.setBackground(Theme.SUCCESS_BG);
            scanFeedbackBanner.setForeground(Theme.SUCCESS_FG);
        } else {
            scanFeedbackBanner.setBackground(new Color(241, 245, 249));
            scanFeedbackBanner.setForeground(Theme.TEXT_SECONDARY);
        }
    }

    private static void addInfoPair(JPanel panel, String label, JLabel value) {
        JLabel l = new JLabel(label);
        l.setForeground(Theme.TEXT_SECONDARY);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        value.setFont(Theme.FONT_BOLD);
        value.setForeground(Theme.TEXT_PRIMARY);
        panel.add(l);
        panel.add(value);
    }

    public void refreshData() {
        refreshStockTable();
        refreshHistoryTable();
        refreshStagedTable();
    }

    private void refreshStockTable() {
        List<CatalogItem> all = context.getProductService().searchCatalog(
                stockSearchField.getText(), "All Categories", false);
        currentStockItems = new ArrayList<>();
        stockModel.setRowCount(0);
        for (CatalogItem item : all) {
            if (lowOnlyCheck.isSelected() && !item.getVariant().isLowStock()) {
                continue;
            }
            currentStockItems.add(item);
            int qty = item.getVariant().getQuantityOnHand();
            String status = qty <= 0 ? "OUT OF STOCK" : (item.getVariant().isLowStock() ? "LOW STOCK" : "OK");
            stockModel.addRow(new Object[]{
                    item.getProduct().getName(),
                    item.getProduct().getCategory(),
                    item.getVariantDescription(),
                    item.getVariant().getBarcode(),
                    qty,
                    item.getVariant().getLowStockThreshold(),
                    status
            });
        }
    }

    private void refreshHistoryTable() {
        List<StockEntry> entries = context.getInventoryService().getStockHistory(historySearchField.getText());
        historyModel.setRowCount(0);
        for (StockEntry e : entries) {
            String variant = (ValidationUtils.safeTrim(e.getSize()) + " / "
                    + ValidationUtils.safeTrim(e.getColour())).replaceAll("^\\s*/\\s*|\\s*/\\s*$", "");
            String delta = (e.getQuantityChange() > 0 ? "+" : "") + e.getQuantityChange();
            historyModel.addRow(new Object[]{
                    e.getTimestamp() != null ? ValidationUtils.DATE_TIME_FMT.format(e.getTimestamp()) : "-",
                    e.getProductName(),
                    variant,
                    e.getBarcode(),
                    e.getType() != null ? e.getType().getDisplayName() : "-",
                    delta,
                    e.getResultingQuantity(),
                    e.getReference(),
                    e.getPerformedBy(),
                    e.getNote()
            });
        }
    }

    private void openAdjustment(StockMovementType type) {
        int row = stockTable.getSelectedRow();
        if (row < 0 || row >= currentStockItems.size()) {
            Theme.showInfo(this, "Select Item", "Please select a product row on the Current Stock tab first.");
            return;
        }
        StockAdjustmentDialog dlg = new StockAdjustmentDialog(
                SwingUtilities.getWindowAncestor(this), context, currentStockItems.get(row), type);
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            refreshData();
            if (onDataChanged != null) {
                onDataChanged.run();
            }
        }
    }

    private static DocumentListener docListener(Runnable onChange) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                onChange.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                onChange.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                onChange.run();
            }
        };
    }
}
