package com.textilebilling.ui;

import com.textilebilling.model.Product;
import com.textilebilling.model.ProductVariant;
import com.textilebilling.service.AppContext;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Modal form for adding or editing a size/colour/barcode variant of an existing product.
 */
public class VariantDialog extends JDialog {
    private final AppContext context;
    private final Product product;
    private final ProductVariant existing;
    private boolean saved;

    private final JTextField sizeField = new JTextField(16);
    private final JTextField colourField = new JTextField(16);
    private final JTextField barcodeField = new JTextField(18);
    private final JTextField purchaseField = new JTextField("0.00", 10);
    private final JTextField sellingField = new JTextField("0.00", 10);
    private final JTextField discountField = new JTextField("0.00", 10);
    private final JLabel afterDiscountLabel = new JLabel("0.00");
    private final JTextField gstOverrideField = new JTextField("", 10);
    private final JTextField stockField = new JTextField("0", 10);
    private final JTextField thresholdField = new JTextField("5", 10);
    private final JCheckBox activeCheck = new JCheckBox("Active (can be sold)", true);

    public VariantDialog(Window owner, AppContext context, Product product, ProductVariant existing) {
        super(owner, (existing == null ? "Add Variant — " : "Edit Variant — ") + product.getName(),
                ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.product = product;
        this.existing = existing;
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(16, 20, 16, 20));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 6, 5, 6);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gc, 0, "Product", new JLabel("<html><b>" + product.getName() + "</b></html>"));
        addRow(form, gc, 1, "Size", sizeField);
        addRow(form, gc, 2, "Colour", colourField);

        JPanel bcRow = new JPanel(new BorderLayout(6, 0));
        bcRow.setOpaque(false);
        JButton genBtn = Theme.secondaryButton("Generate");
        genBtn.addActionListener(e -> barcodeField.setText(context.getProductService().generateUniqueBarcode()));
        bcRow.add(barcodeField, BorderLayout.CENTER);
        bcRow.add(genBtn, BorderLayout.EAST);
        addRow(form, gc, 3, "Barcode *", bcRow);

        addRow(form, gc, 4, "Cost Price", purchaseField);
        addRow(form, gc, 5, "Selling Price *", sellingField);
        addRow(form, gc, 6, "Discount (%)", discountField);
        afterDiscountLabel.setFont(Theme.FONT_BOLD);
        afterDiscountLabel.setForeground(Theme.PRIMARY);
        addRow(form, gc, 7, "Price After Discount", afterDiscountLabel);
        addRow(form, gc, 8, "GST Override % (blank = product)", gstOverrideField);

        if (existing == null) {
            barcodeField.setText(context.getProductService().generateUniqueBarcode());
            thresholdField.setText(String.valueOf(context.getSettingsService().getSettings().getDefaultLowStockThreshold()));
            addRow(form, gc, 9, "Opening Stock", stockField);
        } else {
            sizeField.setText(existing.getSize());
            colourField.setText(existing.getColour());
            barcodeField.setText(existing.getBarcode());
            purchaseField.setText(ValidationUtils.formatPlainMoney(existing.getPurchasePrice()));
            sellingField.setText(ValidationUtils.formatPlainMoney(existing.getSellingPrice()));
            discountField.setText(ValidationUtils.formatPlainMoney(existing.getDiscountPercent()));
            if (existing.getGstRateOverride() != null) {
                gstOverrideField.setText(ValidationUtils.formatPlainMoney(existing.getGstRateOverride()));
            }
            thresholdField.setText(String.valueOf(existing.getLowStockThreshold()));
            activeCheck.setSelected(existing.isActive());
            addRow(form, gc, 9, "Current Stock", new JLabel(existing.getQuantityOnHand() + " (use Inventory to adjust)"));
        }
        addRow(form, gc, 10, "Low Stock Alert At", thresholdField);
        gc.gridx = 1;
        gc.gridy = 11;
        form.add(activeCheck, gc);

        DocumentListener priceListener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateAfterDiscountPreview();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateAfterDiscountPreview();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateAfterDiscountPreview();
            }
        };
        sellingField.getDocument().addDocumentListener(priceListener);
        discountField.getDocument().addDocumentListener(priceListener);
        updateAfterDiscountPreview();

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = Theme.secondaryButton("Cancel");
        JButton saveBtn = Theme.primaryButton(existing == null ? "Add Variant" : "Update Variant");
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
    }

    private void save() {
        try {
            BigDecimal purchase = ValidationUtils.parseNonNegativeDecimal(purchaseField.getText(), "Cost price");
            BigDecimal selling = ValidationUtils.parseNonNegativeDecimal(sellingField.getText(), "Selling price");
            BigDecimal discountPct = ValidationUtils.parsePercentage(discountField.getText(), "Discount %");
            BigDecimal gstOverride = ValidationUtils.isBlank(gstOverrideField.getText())
                    ? null : ValidationUtils.parsePercentage(gstOverrideField.getText(), "GST override");
            int threshold = ValidationUtils.parseNonNegativeInt(thresholdField.getText(), "Low stock threshold");

            if (existing == null) {
                int opening = ValidationUtils.parseNonNegativeInt(stockField.getText(), "Opening stock");
                ProductVariant v = new ProductVariant();
                v.setProductId(product.getProductId());
                v.setSize(sizeField.getText());
                v.setColour(colourField.getText());
                v.setBarcode(barcodeField.getText());
                v.setPurchasePrice(purchase);
                v.setSellingPrice(selling);
                v.setDiscountPercent(discountPct);
                v.setGstRateOverride(gstOverride);
                v.setQuantityOnHand(opening);
                v.setLowStockThreshold(threshold);
                v.setActive(activeCheck.isSelected());
                ProductVariant created = context.getProductService().addVariant(v);
                if (opening > 0) {
                    context.getInventoryService().recordOpeningStock(
                            created.getVariantId(), opening, context.getAuthService().getCurrentDisplayName());
                }
            } else {
                existing.setSize(sizeField.getText());
                existing.setColour(colourField.getText());
                existing.setBarcode(barcodeField.getText());
                existing.setPurchasePrice(purchase);
                existing.setSellingPrice(selling);
                existing.setDiscountPercent(discountPct);
                existing.setGstRateOverride(gstOverride);
                existing.setLowStockThreshold(threshold);
                existing.setActive(activeCheck.isSelected());
                context.getProductService().updateVariant(existing);
            }
            saved = true;
            dispose();
        } catch (RuntimeException ex) {
            Theme.showError(this, "Validation Error", ex.getMessage());
        }
    }

    private void updateAfterDiscountPreview() {
        String cur = context.getSettingsService().getSettings().getCurrencySymbol();
        try {
            BigDecimal selling = ValidationUtils.parseNonNegativeDecimal(sellingField.getText(), "Selling price");
            BigDecimal disc = ValidationUtils.parsePercentage(discountField.getText(), "Discount %");
            ProductVariant temp = new ProductVariant();
            temp.setSellingPrice(selling);
            temp.setDiscountPercent(disc);
            afterDiscountLabel.setText(ValidationUtils.formatMoney(temp.getPriceAfterDiscount(), cur));
        } catch (IllegalArgumentException ex) {
            afterDiscountLabel.setText("-");
        }
    }

    public boolean isSaved() {
        return saved;
    }

    private static void addRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component comp) {
        gc.gridx = 0;
        gc.gridy = row;
        gc.weightx = 0;
        panel.add(new JLabel(label), gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(comp, gc);
    }
}
