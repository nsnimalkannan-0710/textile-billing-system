package com.textilebilling.ui;

import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.StockMovementType;
import com.textilebilling.service.AppContext;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * Modal dialog for receiving incoming stock or making audited stock adjustments/corrections.
 */
public class StockAdjustmentDialog extends JDialog {
    private final AppContext context;
    private final CatalogItem item;
    private boolean saved;

    private final JComboBox<StockMovementType> typeBox = new JComboBox<>(new StockMovementType[]{
            StockMovementType.PURCHASE,
            StockMovementType.ADJUSTMENT_ADD,
            StockMovementType.ADJUSTMENT_REMOVE,
            StockMovementType.RETURN,
            StockMovementType.CORRECTION
    });
    private final JLabel qtyLabel = new JLabel("Quantity");
    private final JTextField qtyField = new JTextField("10", 12);
    private final JTextField refField = new JTextField(18);
    private final JTextField noteField = new JTextField(18);

    public StockAdjustmentDialog(Window owner, AppContext context, CatalogItem item, StockMovementType initialType) {
        super(owner, "Adjust Stock — " + item.getProduct().getName(), ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.item = item;
        setResizable(false);

        if (initialType != null) {
            typeBox.setSelectedItem(initialType);
        }

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(16, 20, 16, 20));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 6, 5, 6);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gc, 0, "Product", new JLabel("<html><b>" + item.getProduct().getName()
                + "</b> (" + item.getVariantDescription() + ")</html>"));
        addRow(form, gc, 1, "Barcode", new JLabel(item.getVariant().getBarcode()));
        addRow(form, gc, 2, "Current Stock", new JLabel(String.valueOf(item.getVariant().getQuantityOnHand())));
        addRow(form, gc, 3, "Movement Type", typeBox);
        addRow(form, gc, 4, qtyLabel, qtyField);
        addRow(form, gc, 5, "Reference (PO/Inv)", refField);
        addRow(form, gc, 6, "Note", noteField);

        typeBox.addActionListener(e -> updateQtyLabel());
        updateQtyLabel();

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = Theme.secondaryButton("Cancel");
        JButton saveBtn = Theme.primaryButton("Save Stock Update");
        cancelBtn.addActionListener(e -> dispose());
        saveBtn.addActionListener(e -> save());
        getRootPane().setDefaultButton(saveBtn);
        actions.add(cancelBtn);
        actions.add(saveBtn);

        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(owner);
        qtyField.requestFocusInWindow();
        qtyField.selectAll();
    }

    private void updateQtyLabel() {
        StockMovementType type = (StockMovementType) typeBox.getSelectedItem();
        if (type == StockMovementType.CORRECTION) {
            qtyLabel.setText("New Actual Stock");
            qtyField.setText(String.valueOf(item.getVariant().getQuantityOnHand()));
        } else {
            qtyLabel.setText("Quantity");
        }
    }

    private void save() {
        try {
            StockMovementType type = (StockMovementType) typeBox.getSelectedItem();
            int qty = type == StockMovementType.CORRECTION
                    ? ValidationUtils.parseNonNegativeInt(qtyField.getText(), "New actual stock")
                    : ValidationUtils.parsePositiveInt(qtyField.getText(), "Quantity");
            context.getInventoryService().adjustStock(
                    item.getVariant().getVariantId(),
                    type,
                    qty,
                    refField.getText(),
                    noteField.getText(),
                    context.getAuthService().getCurrentDisplayName()
            );
            saved = true;
            dispose();
        } catch (RuntimeException ex) {
            Theme.showError(this, "Stock Update Error", ex.getMessage());
        }
    }

    public boolean isSaved() {
        return saved;
    }

    private static void addRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component comp) {
        addRow(panel, gc, row, new JLabel(label), comp);
    }

    private static void addRow(JPanel panel, GridBagConstraints gc, int row, JLabel label, java.awt.Component comp) {
        gc.gridx = 0;
        gc.gridy = row;
        gc.weightx = 0;
        panel.add(label, gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(comp, gc);
    }
}
