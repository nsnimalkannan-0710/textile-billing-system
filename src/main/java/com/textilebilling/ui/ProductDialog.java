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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Modal form for creating or editing a textile product.
 * When creating a new product, optionally captures its first sellable variant right away.
 */
public class ProductDialog extends JDialog {
    private final AppContext context;
    private final Product existing;
    private final String prefilledBarcode;
    private boolean saved;
    private ProductVariant createdVariant;

    private final JTextField nameField = new JTextField(22);
    private final JTextField categoryField = new JTextField(22);
    private final JTextField brandField = new JTextField(22);
    private final JTextField hsnField = new JTextField(12);
    private final JTextField gstField = new JTextField("5.00", 10);
    private final JTextArea descArea = new JTextArea(2, 22);
    private final JCheckBox activeCheck = new JCheckBox("Active (can be sold)", true);

    // Optional initial variant fields when adding a new product
    private final JTextField sizeField = new JTextField("M", 10);
    private final JTextField colourField = new JTextField("", 14);
    private final JTextField barcodeField = new JTextField(18);
    private final JTextField purchaseField = new JTextField("0.00", 10);
    private final JTextField sellingField = new JTextField("0.00", 10);
    private final JTextField discountField = new JTextField("0.00", 10);
    private final JLabel afterDiscountLabel = new JLabel("0.00");
    private final JTextField stockField = new JTextField("0", 8);
    private final JTextField lowStockField = new JTextField("5", 8);

    public ProductDialog(Window owner, AppContext context, Product existing) {
        this(owner, context, existing, null);
    }

    public ProductDialog(Window owner, AppContext context, Product existing, String prefilledBarcode) {
        super(owner, existing == null ? "Add Product" : "Edit Product", ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.existing = existing;
        this.prefilledBarcode = ValidationUtils.normalizeBarcode(prefilledBarcode);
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

        addRow(form, gc, 0, "Product Name *", nameField);
        addRow(form, gc, 1, "Category *", categoryField);
        addRow(form, gc, 2, "Brand", brandField);
        addRow(form, gc, 3, "HSN Code", hsnField);
        addRow(form, gc, 4, "Default GST Rate (%)", gstField);
        gc.gridx = 0;
        gc.gridy = 5;
        form.add(new JLabel("Description"), gc);
        gc.gridx = 1;
        descArea.setLineWrap(true);
        form.add(new JScrollPane(descArea), gc);
        gc.gridx = 1;
        gc.gridy = 6;
        form.add(activeCheck, gc);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(form, BorderLayout.NORTH);

        if (existing == null) {
            lowStockField.setText(String.valueOf(context.getSettingsService().getSettings().getDefaultLowStockThreshold()));
            barcodeField.setText(!this.prefilledBarcode.isEmpty()
                    ? this.prefilledBarcode
                    : context.getProductService().generateUniqueBarcode());

            JPanel variantBox = new JPanel(new GridBagLayout());
            variantBox.setOpaque(false);
            variantBox.setBorder(BorderFactory.createTitledBorder("First Variant (Size / Colour / Barcode)"));
            GridBagConstraints vc = new GridBagConstraints();
            vc.insets = new Insets(4, 6, 4, 6);
            vc.anchor = GridBagConstraints.WEST;
            vc.fill = GridBagConstraints.HORIZONTAL;

            addRow(variantBox, vc, 0, "Size", sizeField);
            addRow(variantBox, vc, 1, "Colour", colourField);

            JPanel bcRow = new JPanel(new BorderLayout(6, 0));
            bcRow.setOpaque(false);
            JButton genBtn = Theme.secondaryButton("Generate");
            genBtn.addActionListener(e -> barcodeField.setText(context.getProductService().generateUniqueBarcode()));
            bcRow.add(barcodeField, BorderLayout.CENTER);
            bcRow.add(genBtn, BorderLayout.EAST);
            addRow(variantBox, vc, 2, "Barcode *", bcRow);

            addRow(variantBox, vc, 3, "Cost Price", purchaseField);
            addRow(variantBox, vc, 4, "Selling Price *", sellingField);
            addRow(variantBox, vc, 5, "Discount (%)", discountField);
            afterDiscountLabel.setFont(Theme.FONT_BOLD);
            afterDiscountLabel.setForeground(Theme.PRIMARY);
            addRow(variantBox, vc, 6, "Price After Discount", afterDiscountLabel);
            addRow(variantBox, vc, 7, "Opening Stock", stockField);
            addRow(variantBox, vc, 8, "Low Stock Alert At", lowStockField);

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

            center.add(variantBox, BorderLayout.CENTER);
        } else {
            nameField.setText(existing.getName());
            categoryField.setText(existing.getCategory());
            brandField.setText(existing.getBrand());
            hsnField.setText(existing.getHsnCode());
            gstField.setText(ValidationUtils.formatPlainMoney(existing.getDefaultGstRate()));
            descArea.setText(existing.getDescription());
            activeCheck.setSelected(existing.isActive());
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = Theme.secondaryButton("Cancel");
        JButton saveBtn = Theme.primaryButton(existing == null ? "Save Product" : "Update Product");
        cancelBtn.addActionListener(e -> dispose());
        saveBtn.addActionListener(e -> save());
        getRootPane().setDefaultButton(saveBtn);
        actions.add(cancelBtn);
        actions.add(saveBtn);

        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(owner);
    }

    private void save() {
        try {
            BigDecimal gstRate = ValidationUtils.parsePercentage(gstField.getText(), "Default GST rate");
            if (existing == null) {
                BigDecimal purchase = ValidationUtils.parseNonNegativeDecimal(purchaseField.getText(), "Cost price");
                BigDecimal selling = ValidationUtils.parseNonNegativeDecimal(sellingField.getText(), "Selling price");
                BigDecimal discountPct = ValidationUtils.parsePercentage(discountField.getText(), "Discount %");
                int openingStock = ValidationUtils.parseNonNegativeInt(stockField.getText(), "Opening stock");
                int threshold = ValidationUtils.parseNonNegativeInt(lowStockField.getText(), "Low stock threshold");

                Product p = new Product();
                p.setName(nameField.getText());
                p.setCategory(categoryField.getText());
                p.setBrand(brandField.getText());
                p.setHsnCode(hsnField.getText());
                p.setDescription(descArea.getText());
                p.setDefaultGstRate(gstRate);
                p.setActive(activeCheck.isSelected());

                context.getProductService().validateProduct(p);

                // Validate barcode & price before creating the product
                String barcode = ValidationUtils.normalizeBarcode(barcodeField.getText());
                if (barcode.isEmpty()) {
                    throw new IllegalArgumentException("Barcode is required.");
                }
                if (context.getProductService().isBarcodeInUse(barcode, null)) {
                    throw new IllegalArgumentException("Duplicate barcode '" + barcode + "'.");
                }
                if (selling.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new IllegalArgumentException("Selling price must be greater than zero.");
                }

                Product created = context.getProductService().addProduct(p);

                ProductVariant v = new ProductVariant();
                v.setProductId(created.getProductId());
                v.setSize(sizeField.getText());
                v.setColour(colourField.getText());
                v.setBarcode(barcode);
                v.setPurchasePrice(purchase);
                v.setSellingPrice(selling);
                v.setDiscountPercent(discountPct);
                v.setQuantityOnHand(openingStock);
                v.setLowStockThreshold(threshold);
                v.setActive(activeCheck.isSelected());
                ProductVariant createdVar = context.getProductService().addVariant(v);
                this.createdVariant = createdVar;
                if (openingStock > 0) {
                    context.getInventoryService().recordOpeningStock(
                            createdVar.getVariantId(), openingStock, context.getAuthService().getCurrentDisplayName());
                }
            } else {
                existing.setName(nameField.getText());
                existing.setCategory(categoryField.getText());
                existing.setBrand(brandField.getText());
                existing.setHsnCode(hsnField.getText());
                existing.setDescription(descArea.getText());
                existing.setDefaultGstRate(gstRate);
                existing.setActive(activeCheck.isSelected());
                context.getProductService().updateProduct(existing);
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

    public ProductVariant getCreatedVariant() {
        return createdVariant;
    }

    private static void addRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component comp) {
        gc.gridx = 0;
        gc.gridy = row;
        gc.weightx = 0;
        JLabel lbl = new JLabel(label);
        lbl.setFont(Theme.FONT_BODY);
        panel.add(lbl, gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(comp, gc);
    }
}
