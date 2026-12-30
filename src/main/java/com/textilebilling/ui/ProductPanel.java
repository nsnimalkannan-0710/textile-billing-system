package com.textilebilling.ui;

import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.Product;
import com.textilebilling.service.AppContext;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Product and textile variant management screen.
 * Supports add/edit/search/deactivate/delete (with sales-history safeguard) and ZXing barcode labels.
 */
public class ProductPanel extends JPanel {
    private final AppContext context;
    private final Runnable onDataChanged;

    private final JTextField searchField = new JTextField(22);
    private final JComboBox<String> categoryBox = new JComboBox<>(new String[]{"All Categories"});
    private final JCheckBox showInactiveCheck = new JCheckBox("Show inactive");

    private final DefaultTableModel model;
    private final JTable table;
    private List<CatalogItem> currentItems = new ArrayList<>();

    public ProductPanel(AppContext context, Runnable onDataChanged) {
        this.context = context;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.APP_BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel headerBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerBtns.setOpaque(false);
        JButton addProductBtn = Theme.primaryButton("+ Add Product");
        JButton addVariantBtn = Theme.secondaryButton("+ Add Variant");
        addProductBtn.addActionListener(e -> addProduct());
        addVariantBtn.addActionListener(e -> addVariantForSelected());
        headerBtns.add(addVariantBtn);
        headerBtns.add(addProductBtn);

        add(Theme.pageHeader("Products & Variants",
                "Manage textile items, size/colour SKUs, pricing, GST rates, and barcodes", headerBtns),
                BorderLayout.NORTH);

        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 10));

        // Filter bar
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filters.setOpaque(false);
        filters.add(new JLabel("Search:"));
        filters.add(searchField);
        filters.add(new JLabel("Category:"));
        filters.add(categoryBox);
        filters.add(showInactiveCheck);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refreshTable();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refreshTable();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refreshTable();
            }
        });
        categoryBox.addActionListener(e -> refreshTable());
        showInactiveCheck.addActionListener(e -> refreshTable());

        String[] cols = {"Product", "Category", "Brand", "Size / Colour", "Barcode",
                "Cost Price", "Selling Price", "Disc %", "After Disc", "GST %", "Stock", "Status"};
        model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(5).setCellRenderer(Theme.rightAlignedRenderer());
        table.getColumnModel().getColumn(6).setCellRenderer(Theme.rightAlignedRenderer());
        table.getColumnModel().getColumn(7).setCellRenderer(Theme.rightAlignedRenderer());
        table.getColumnModel().getColumn(8).setCellRenderer(Theme.rightAlignedRenderer());
        table.getColumnModel().getColumn(9).setCellRenderer(Theme.rightAlignedRenderer());
        table.getColumnModel().getColumn(10).setCellRenderer(Theme.centerAlignedRenderer());
        table.getColumnModel().getColumn(11).setCellRenderer(Theme.centerAlignedRenderer());

        // Bottom actions
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton editProductBtn = Theme.secondaryButton("Edit Product");
        JButton editVariantBtn = Theme.secondaryButton("Edit Variant");
        JButton barcodeLabelBtn = Theme.secondaryButton("Print Barcode Labels");
        JButton toggleActiveBtn = Theme.secondaryButton("Activate / Deactivate");
        JButton deleteBtn = Theme.dangerButton("Delete Variant");

        editProductBtn.addActionListener(e -> editSelectedProduct());
        editVariantBtn.addActionListener(e -> editSelectedVariant());
        barcodeLabelBtn.addActionListener(e -> generateBarcodeLabelSheet());
        toggleActiveBtn.addActionListener(e -> toggleActive());
        deleteBtn.addActionListener(e -> deleteSelectedVariant());

        actions.add(editProductBtn);
        actions.add(editVariantBtn);
        actions.add(barcodeLabelBtn);
        actions.add(toggleActiveBtn);
        actions.add(deleteBtn);

        card.add(filters, BorderLayout.NORTH);
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);

        add(card, BorderLayout.CENTER);
        refreshData();
    }

    public void refreshData() {
        String selectedCat = categoryBox.getSelectedItem() != null
                ? categoryBox.getSelectedItem().toString() : "All Categories";
        categoryBox.removeAllItems();
        categoryBox.addItem("All Categories");
        for (String cat : context.getProductService().getCategories()) {
            categoryBox.addItem(cat);
        }
        categoryBox.setSelectedItem(selectedCat);
        refreshTable();
    }

    private void refreshTable() {
        String cur = context.getSettingsService().getSettings().getCurrencySymbol();
        String cat = categoryBox.getSelectedItem() != null ? categoryBox.getSelectedItem().toString() : "All Categories";
        currentItems = context.getProductService().searchCatalog(searchField.getText(), cat, showInactiveCheck.isSelected());

        model.setRowCount(0);
        for (CatalogItem item : currentItems) {
            model.addRow(new Object[]{
                    item.getProduct().getName(),
                    item.getProduct().getCategory(),
                    item.getProduct().getBrand(),
                    item.getVariantDescription(),
                    item.getVariant().getBarcode(),
                    ValidationUtils.formatMoney(item.getVariant().getPurchasePrice(), cur),
                    ValidationUtils.formatMoney(item.getVariant().getSellingPrice(), cur),
                    ValidationUtils.formatPlainMoney(item.getVariant().getDiscountPercent()) + "%",
                    ValidationUtils.formatMoney(item.getVariant().getPriceAfterDiscount(), cur),
                    ValidationUtils.formatPlainMoney(item.getEffectiveGstRate()) + "%",
                    item.getVariant().getQuantityOnHand(),
                    item.isEffectivelyActive() ? "Active" : "Inactive"
            });
        }
    }

    private CatalogItem getSelectedItem() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= currentItems.size()) {
            Theme.showInfo(this, "Select Item", "Please select a product variant row first.");
            return null;
        }
        return currentItems.get(row);
    }

    private void addProduct() {
        ProductDialog dlg = new ProductDialog(SwingUtilities.getWindowAncestor(this), context, null);
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            refreshData();
            notifyChanged();
        }
    }

    private void addVariantForSelected() {
        CatalogItem selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        VariantDialog dlg = new VariantDialog(SwingUtilities.getWindowAncestor(this), context,
                selected.getProduct(), null);
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            refreshData();
            notifyChanged();
        }
    }

    private void editSelectedProduct() {
        CatalogItem selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        Product product = selected.getProduct();
        ProductDialog dlg = new ProductDialog(SwingUtilities.getWindowAncestor(this), context, product);
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            refreshData();
            notifyChanged();
        }
    }

    private void editSelectedVariant() {
        CatalogItem selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        VariantDialog dlg = new VariantDialog(SwingUtilities.getWindowAncestor(this), context,
                selected.getProduct(), selected.getVariant());
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            refreshData();
            notifyChanged();
        }
    }

    private void toggleActive() {
        CatalogItem selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        boolean next = !selected.getVariant().isActive();
        context.getProductService().setVariantActive(selected.getVariant().getVariantId(), next);
        refreshData();
        notifyChanged();
    }

    private void deleteSelectedVariant() {
        CatalogItem selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!Theme.confirm(this, "Confirm Delete",
                "Delete variant '" + selected.getProduct().getName() + " (" + selected.getVariantDescription()
                        + ")' with barcode " + selected.getVariant().getBarcode() + "?")) {
            return;
        }
        try {
            context.getProductService().deleteVariant(selected.getVariant().getVariantId());
            refreshData();
            notifyChanged();
        } catch (RuntimeException ex) {
            Theme.showError(this, "Cannot Delete Variant", ex.getMessage());
        }
    }

    private void generateBarcodeLabelSheet() {
        CatalogItem selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        String input = JOptionPane.showInputDialog(this,
                "How many sticker copies for barcode " + selected.getVariant().getBarcode() + "?", "6");
        if (input == null) {
            return;
        }
        try {
            int copies = ValidationUtils.parsePositiveInt(input, "Copies");
            Path out = context.getPaths().getBarcodesDir().resolve(
                    "labels_" + selected.getVariant().getBarcode() + ".pdf");
            context.getInvoiceGenerator().generateBarcodeLabelSheet(
                    Collections.singletonList(selected),
                    copies,
                    context.getSettingsService().getSettings(),
                    context.getBarcodeService(),
                    out
            );
            context.getReceiptPrinter().openFile(out);
        } catch (RuntimeException ex) {
            Theme.showError(this, "Barcode Label Error", ex.getMessage());
        }
    }

    private void notifyChanged() {
        if (onDataChanged != null) {
            onDataChanged.run();
        }
    }
}
