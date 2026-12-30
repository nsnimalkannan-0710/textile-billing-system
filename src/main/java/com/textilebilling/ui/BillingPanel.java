package com.textilebilling.ui;

import com.textilebilling.model.Bill;
import com.textilebilling.model.BillItem;
import com.textilebilling.model.CatalogItem;
import com.textilebilling.model.InvoiceFormat;
import com.textilebilling.model.PaymentMethod;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.BarcodeService.LookupResult;
import com.textilebilling.service.BillingService;
import com.textilebilling.service.BillingService.BillRequest;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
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
 * Keyboard-first POS billing screen.
 * Provides a single barcode input field used identically by USB HID scanners (Enter)
 * and manual typing (Enter or Search button), with automatic refocus after every action.
 */
public class BillingPanel extends JPanel {
    private final AppContext context;
    private final Runnable onSaleCompleted;

    private final List<BillItem> cartItems = new ArrayList<>();
    private final JTextField barcodeField = new JTextField();
    private final JLabel feedbackBanner = new JLabel("  Ready — Scan a barcode or type it manually and press Enter.");

    private final DefaultTableModel cartModel;
    private final JTable cartTable;

    // Checkout sidebar fields
    private final JTextField customerNameField = new JTextField();
    private final JTextField customerPhoneField = new JTextField();
    private final JComboBox<String> placeOfSupplyBox = new JComboBox<>(SettingsPanel.INDIAN_STATES);
    private final JComboBox<PaymentMethod> paymentBox = new JComboBox<>(PaymentMethod.values());
    private final JTextField paymentRefField = new JTextField();
    private final JComboBox<String> billDiscTypeBox = new JComboBox<>(new String[]{"Percent (%)", "Flat Amount"});
    private final JTextField billDiscField = new JTextField("0");
    private final JTextField amountPaidField = new JTextField("");

    private final JLabel subtotalVal = new JLabel("0.00");
    private final JLabel lineDiscVal = new JLabel("0.00");
    private final JLabel billDiscVal = new JLabel("0.00");
    private final JLabel taxableVal = new JLabel("0.00");
    private final JLabel cgstVal = new JLabel("0.00");
    private final JLabel sgstVal = new JLabel("0.00");
    private final JLabel igstVal = new JLabel("0.00");
    private final JLabel roundOffVal = new JLabel("0.00");
    private final JLabel grandTotalVal = new JLabel("Rs. 0.00");
    private final JLabel changeDueVal = new JLabel("Rs. 0.00");
    private final JLabel gstModeBadge = new JLabel();

    public BillingPanel(AppContext context, Runnable onSaleCompleted) {
        this.context = context;
        this.onSaleCompleted = onSaleCompleted;

        setLayout(new BorderLayout(12, 12));
        setBackground(Theme.APP_BG);
        setBorder(new EmptyBorder(16, 20, 16, 20));

        // Top barcode bar
        JPanel topCard = Theme.card();
        topCard.setLayout(new BorderLayout(10, 8));

        JPanel inputRow = new JPanel(new BorderLayout(10, 0));
        inputRow.setOpaque(false);

        JLabel scanLbl = new JLabel("BARCODE / SCANNER:");
        scanLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        scanLbl.setForeground(Theme.TEXT_PRIMARY);

        barcodeField.setFont(new Font("Consolas", Font.BOLD, 18));
        barcodeField.setPreferredSize(new Dimension(280, 42));
        barcodeField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.PRIMARY, 2, true),
                new EmptyBorder(4, 10, 4, 10)
        ));
        barcodeField.addActionListener(e -> handleBarcodeSubmit());

        JPanel scanBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        scanBtns.setOpaque(false);
        JButton searchAddBtn = Theme.primaryButton("Search / Add");
        JButton findByNameBtn = Theme.secondaryButton("Find by Name (F7)");
        searchAddBtn.setPreferredSize(new Dimension(130, 42));
        findByNameBtn.setPreferredSize(new Dimension(145, 42));

        searchAddBtn.addActionListener(e -> handleBarcodeSubmit());
        findByNameBtn.addActionListener(e -> openNameSearchDialog());
        scanBtns.add(searchAddBtn);
        scanBtns.add(findByNameBtn);

        inputRow.add(scanLbl, BorderLayout.WEST);
        inputRow.add(barcodeField, BorderLayout.CENTER);
        inputRow.add(scanBtns, BorderLayout.EAST);

        feedbackBanner.setOpaque(true);
        feedbackBanner.setBackground(new Color(241, 245, 249));
        feedbackBanner.setForeground(Theme.TEXT_SECONDARY);
        feedbackBanner.setFont(Theme.FONT_BOLD);
        feedbackBanner.setBorder(new EmptyBorder(6, 10, 6, 10));

        topCard.add(inputRow, BorderLayout.NORTH);
        topCard.add(feedbackBanner, BorderLayout.SOUTH);

        add(topCard, BorderLayout.NORTH);

        // Center: Cart Table + item controls
        String[] cols = {"#", "Product", "Size / Colour", "Barcode", "Price", "Qty", "Disc %", "GST %", "Line Total"};
        cartModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        cartTable = new JTable(cartModel);
        Theme.styleTable(cartTable);
        cartTable.setRowHeight(34);
        cartTable.getColumnModel().getColumn(0).setPreferredWidth(32);
        cartTable.getColumnModel().getColumn(1).setPreferredWidth(185);
        cartTable.getColumnModel().getColumn(2).setPreferredWidth(95);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(115);
        cartTable.getColumnModel().getColumn(4).setCellRenderer(Theme.rightAlignedRenderer());
        cartTable.getColumnModel().getColumn(5).setCellRenderer(Theme.centerAlignedRenderer());
        cartTable.getColumnModel().getColumn(6).setCellRenderer(Theme.rightAlignedRenderer());
        cartTable.getColumnModel().getColumn(7).setCellRenderer(Theme.rightAlignedRenderer());
        cartTable.getColumnModel().getColumn(8).setCellRenderer(Theme.rightAlignedRenderer());

        cartTable.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DELETE) {
                    removeSelectedLine();
                } else if (e.getKeyCode() == KeyEvent.VK_PLUS || e.getKeyCode() == KeyEvent.VK_EQUALS || e.getKeyCode() == KeyEvent.VK_ADD) {
                    changeSelectedQty(1);
                } else if (e.getKeyCode() == KeyEvent.VK_MINUS || e.getKeyCode() == KeyEvent.VK_SUBTRACT) {
                    changeSelectedQty(-1);
                }
            }
        });

        JPanel cartCard = Theme.card();
        cartCard.setLayout(new BorderLayout(0, 10));

        JPanel cartToolbar = new JPanel(new BorderLayout());
        cartToolbar.setOpaque(false);
        JLabel cartTitle = new JLabel("Current Bill");
        cartTitle.setFont(Theme.FONT_SECTION);
        cartToolbar.add(cartTitle, BorderLayout.WEST);

        JPanel lineBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        lineBtns.setOpaque(false);
        JButton minusBtn = Theme.secondaryButton("- Qty");
        JButton plusBtn = Theme.secondaryButton("+ Qty");
        JButton setQtyBtn = Theme.secondaryButton("Set Qty");
        JButton discBtn = Theme.secondaryButton("Line Disc %");
        JButton gstChoiceBtn = Theme.secondaryButton("GST 5/18%");
        JButton removeBtn = Theme.secondaryButton("Remove Item");

        minusBtn.addActionListener(e -> changeSelectedQty(-1));
        plusBtn.addActionListener(e -> changeSelectedQty(1));
        setQtyBtn.addActionListener(e -> promptSetQty());
        discBtn.addActionListener(e -> promptLineDiscount());
        gstChoiceBtn.addActionListener(e -> promptGarmentGstChoiceForSelected());
        removeBtn.addActionListener(e -> removeSelectedLine());

        lineBtns.add(minusBtn);
        lineBtns.add(plusBtn);
        lineBtns.add(setQtyBtn);
        lineBtns.add(discBtn);
        lineBtns.add(gstChoiceBtn);
        lineBtns.add(removeBtn);
        cartToolbar.add(lineBtns, BorderLayout.EAST);

        cartCard.add(cartToolbar, BorderLayout.NORTH);
        cartCard.add(new JScrollPane(cartTable), BorderLayout.CENTER);

        // Right: Checkout summary panel
        JPanel rightCard = buildCheckoutPanel();
        rightCard.setPreferredSize(new Dimension(356, 0));

        add(cartCard, BorderLayout.CENTER);
        add(rightCard, BorderLayout.EAST);

        registerShortcuts();
        refreshSettingsIndicators();
        recalculateAndRender();
    }

    private JPanel buildCheckoutPanel() {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 8));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel("Checkout & Summary");
        title.setFont(Theme.FONT_SECTION);
        gstModeBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        gstModeBadge.setForeground(Theme.INFO);
        top.add(title, BorderLayout.WEST);
        top.add(gstModeBadge, BorderLayout.EAST);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 2, 2, 2);
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        placeOfSupplyBox.setEditable(true);
        placeOfSupplyBox.setPrototypeDisplayValue("Tamil Nadu — State");
        addFormRow(fields, gc, 0, "Customer Name", customerNameField);
        addFormRow(fields, gc, 1, "Phone", customerPhoneField);
        addFormRow(fields, gc, 2, "Place of Supply", placeOfSupplyBox);
        addFormRow(fields, gc, 3, "Payment Method", paymentBox);
        addFormRow(fields, gc, 4, "Payment Ref", paymentRefField);

        JPanel discRow = new JPanel(new BorderLayout(4, 0));
        discRow.setOpaque(false);
        discRow.add(billDiscTypeBox, BorderLayout.WEST);
        discRow.add(billDiscField, BorderLayout.CENTER);
        addFormRow(fields, gc, 5, "Bill Discount", discRow);
        addFormRow(fields, gc, 6, "Amount Paid", amountPaidField);

        DocumentListener recalcListener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                recalculateAndRender();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                recalculateAndRender();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                recalculateAndRender();
            }
        };
        billDiscField.getDocument().addDocumentListener(recalcListener);
        amountPaidField.getDocument().addDocumentListener(recalcListener);
        billDiscTypeBox.addActionListener(e -> recalculateAndRender());
        placeOfSupplyBox.addActionListener(e -> recalculateAndRender());
        java.awt.Component posEditor = placeOfSupplyBox.getEditor().getEditorComponent();
        if (posEditor instanceof JTextField posTf) {
            posTf.getDocument().addDocumentListener(recalcListener);
        }

        // Summary rows (GridBagLayout preserves full natural row height on all screen sizes)
        JPanel totals = new JPanel(new GridBagLayout());
        totals.setOpaque(false);
        totals.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 1, 0, Theme.BORDER),
                new EmptyBorder(6, 2, 6, 2)
        ));
        addTotalRow(totals, 0, "Subtotal", subtotalVal);
        addTotalRow(totals, 1, "Line Discounts", lineDiscVal);
        addTotalRow(totals, 2, "Bill Discount", billDiscVal);
        addTotalRow(totals, 3, "Taxable Amount", taxableVal);
        addTotalRow(totals, 4, "CGST", cgstVal);
        addTotalRow(totals, 5, "SGST", sgstVal);
        addTotalRow(totals, 6, "IGST", igstVal);
        addTotalRow(totals, 7, "Round Off", roundOffVal);

        JPanel grandBox = new JPanel(new BorderLayout());
        grandBox.setBackground(Theme.SIDEBAR_BG);
        grandBox.setBorder(new EmptyBorder(8, 12, 8, 12));
        JLabel gLbl = new JLabel("GRAND TOTAL");
        gLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        gLbl.setForeground(Theme.SIDEBAR_TEXT);
        grandTotalVal.setFont(new Font("Segoe UI", Font.BOLD, 20));
        grandTotalVal.setForeground(Color.WHITE);
        grandBox.add(gLbl, BorderLayout.WEST);
        grandBox.add(grandTotalVal, BorderLayout.EAST);

        JPanel changeRow = new JPanel(new BorderLayout());
        changeRow.setOpaque(false);
        changeRow.add(new JLabel("Change Due:"), BorderLayout.WEST);
        changeDueVal.setFont(Theme.FONT_BOLD);
        changeDueVal.setForeground(Theme.PRIMARY);
        changeRow.add(changeDueVal, BorderLayout.EAST);

        JPanel scrollableContent = new JPanel(new BorderLayout(0, 8));
        scrollableContent.setBackground(Theme.CARD_BG);
        scrollableContent.setBorder(new EmptyBorder(0, 0, 0, 8));
        scrollableContent.add(fields, BorderLayout.NORTH);
        scrollableContent.add(totals, BorderLayout.CENTER);

        ScrollWidthPanel scrollWrap = new ScrollWidthPanel();
        scrollWrap.setLayout(new BorderLayout());
        scrollWrap.setBackground(Theme.CARD_BG);
        scrollWrap.add(scrollableContent, BorderLayout.NORTH);

        JScrollPane centerScroll = new JScrollPane(scrollWrap,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        centerScroll.setBorder(BorderFactory.createEmptyBorder());
        centerScroll.getVerticalScrollBar().setUnitIncrement(16);
        centerScroll.getViewport().setBackground(Theme.CARD_BG);

        JPanel bottomSummary = new JPanel(new BorderLayout(0, 6));
        bottomSummary.setOpaque(false);
        bottomSummary.add(grandBox, BorderLayout.NORTH);
        bottomSummary.add(changeRow, BorderLayout.CENTER);

        JPanel btnGrid = new JPanel(new GridLayout(3, 1, 0, 5));
        btnGrid.setOpaque(false);
        JButton completePrintBtn = Theme.primaryButton("Complete & Preview/Print (F9)");
        JButton completeOnlyBtn = Theme.secondaryButton("Complete & Save Bill (F10)");
        JButton cancelBtn = Theme.dangerButton("Clear / Cancel Bill");
        completePrintBtn.setBorder(new EmptyBorder(6, 12, 6, 12));
        completeOnlyBtn.setBorder(new EmptyBorder(6, 12, 6, 12));
        cancelBtn.setBorder(new EmptyBorder(6, 12, 6, 12));

        completePrintBtn.addActionListener(e -> completeSale(true));
        completeOnlyBtn.addActionListener(e -> completeSale(false));
        cancelBtn.addActionListener(e -> clearCart(true));

        btnGrid.add(completePrintBtn);
        btnGrid.add(completeOnlyBtn);
        btnGrid.add(cancelBtn);
        bottomSummary.add(btnGrid, BorderLayout.SOUTH);

        card.add(top, BorderLayout.NORTH);
        card.add(centerScroll, BorderLayout.CENTER);
        card.add(bottomSummary, BorderLayout.SOUTH);
        return card;
    }

    private void registerShortcuts() {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke("F7"), "findName");
        getActionMap().put("findName", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                openNameSearchDialog();
            }
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke("F9"), "completePrint");
        getActionMap().put("completePrint", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                completeSale(true);
            }
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke("F10"), "completeSave");
        getActionMap().put("completeSave", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                completeSale(false);
            }
        });
    }

    public void focusBarcodeField() {
        SwingUtilities.invokeLater(() -> {
            barcodeField.requestFocusInWindow();
            barcodeField.selectAll();
        });
    }

    public void refreshSettingsIndicators() {
        ShopSettings s = context.getSettingsService().getSettings();
        if (cartItems.isEmpty()) {
            placeOfSupplyBox.setSelectedItem(s.getShopState());
        }
        if (s.isGstEnabled()) {
            gstModeBadge.setText("GST: " + s.getTaxPricingMode().name());
            gstModeBadge.setForeground(Theme.PRIMARY);
        } else {
            gstModeBadge.setText("GST: OFF");
            gstModeBadge.setForeground(Theme.SIDEBAR_MUTED);
        }
        recalculateAndRender();
    }

    /**
     * Unified handler called identically by USB HID scanner (Enter) and manual entry (Enter / Search button).
     */
    private void handleBarcodeSubmit() {
        String raw = barcodeField.getText();
        processBarcodeInput(raw);
        barcodeField.setText("");
        focusBarcodeField();
    }

    private void processBarcodeInput(String rawBarcode) {
        String normalized = ValidationUtils.normalizeBarcode(rawBarcode);
        int inCart = getCartQuantityForBarcode(normalized);

        LookupResult result = context.getBarcodeService().lookupForBilling(normalized, inCart);
        switch (result.getStatus()) {
            case EMPTY -> setFeedback(result.getMessage(), FeedbackType.WARNING);
            case NOT_FOUND -> setFeedback(result.getMessage(), FeedbackType.ERROR);
            case INACTIVE -> setFeedback(result.getMessage(), FeedbackType.ERROR);
            case OUT_OF_STOCK -> setFeedback(result.getMessage(), FeedbackType.WARNING);
            case FOUND -> {
                addCatalogItemToCart(result.getItem());
                setFeedback(result.getMessage(), FeedbackType.SUCCESS);
            }
        }
    }

    private void openNameSearchDialog() {
        BarcodeSearchDialog dlg = new BarcodeSearchDialog(SwingUtilities.getWindowAncestor(this), context);
        dlg.setVisible(true);
        CatalogItem picked = dlg.getSelectedItem();
        if (picked != null) {
            processBarcodeInput(picked.getVariant().getBarcode());
        }
        focusBarcodeField();
    }

    private void addCatalogItemToCart(CatalogItem item) {
        boolean incrementExisting = context.getSettingsService().getSettings().isRepeatedScanIncrementsQty();
        String variantId = item.getVariant().getVariantId();
        int stock = item.getVariant().getQuantityOnHand();

        if (incrementExisting) {
            for (int i = 0; i < cartItems.size(); i++) {
                BillItem line = cartItems.get(i);
                if (variantId.equals(line.getVariantId())) {
                    if (getCartQuantityForVariant(variantId) >= stock) {
                        setFeedback("Insufficient stock for " + line.getProductName()
                                + ". Max available: " + stock, FeedbackType.WARNING);
                        return;
                    }
                    line.setQuantity(line.getQuantity() + 1);
                    recalculateAndRender();
                    cartTable.setRowSelectionInterval(i, i);
                    return;
                }
            }
        }

        BillItem line = new BillItem();
        line.setVariantId(variantId);
        line.setProductId(item.getProduct().getProductId());
        line.setBarcode(item.getVariant().getBarcode());
        line.setProductName(item.getProduct().getName());
        line.setCategory(item.getProduct().getCategory());
        line.setHsnCode(item.getProduct().getHsnCode());
        line.setSize(item.getVariant().getSize());
        line.setColour(item.getVariant().getColour());
        line.setCostPrice(item.getVariant().getPurchasePrice());
        line.setUnitPrice(item.getVariant().getSellingPrice());
        line.setQuantity(1);
        line.setDiscountPercent(item.getVariant().getDiscountPercent());
        line.setGstRate(item.getEffectiveGstRate());
        cartItems.add(line);
        recalculateAndRender();
        int last = cartItems.size() - 1;
        cartTable.setRowSelectionInterval(last, last);
    }

    private int getCartQuantityForBarcode(String normalizedBarcode) {
        String key = ValidationUtils.barcodeKey(normalizedBarcode);
        int sum = 0;
        for (BillItem item : cartItems) {
            if (key.equals(ValidationUtils.barcodeKey(item.getBarcode()))) {
                sum += item.getQuantity();
            }
        }
        return sum;
    }

    private int getCartQuantityForVariant(String variantId) {
        int sum = 0;
        for (BillItem item : cartItems) {
            if (variantId.equals(item.getVariantId())) {
                sum += item.getQuantity();
            }
        }
        return sum;
    }

    private void changeSelectedQty(int delta) {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= cartItems.size()) {
            focusBarcodeField();
            return;
        }
        BillItem line = cartItems.get(row);
        int newQty = line.getQuantity() + delta;
        if (newQty <= 0) {
            cartItems.remove(row);
            setFeedback("Removed item: " + line.getProductName(), FeedbackType.INFO);
            recalculateAndRender();
            focusBarcodeField();
            return;
        }
        int stock = context.getProductService().getVariantById(line.getVariantId())
                .map(v -> v.getQuantityOnHand()).orElse(0);
        int otherLinesQty = getCartQuantityForVariant(line.getVariantId()) - line.getQuantity();
        if (otherLinesQty + newQty > stock) {
            setFeedback("Cannot exceed available stock (" + stock + ") for " + line.getProductName(),
                    FeedbackType.WARNING);
            focusBarcodeField();
            return;
        }
        line.setQuantity(newQty);
        recalculateAndRender();
        cartTable.setRowSelectionInterval(row, row);
        focusBarcodeField();
    }

    private void promptSetQty() {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= cartItems.size()) {
            Theme.showInfo(this, "Select Item", "Select a bill row first.");
            focusBarcodeField();
            return;
        }
        BillItem line = cartItems.get(row);
        String input = JOptionPane.showInputDialog(this,
                "Enter quantity for " + line.getProductName() + ":", line.getQuantity());
        if (input != null) {
            try {
                int target = ValidationUtils.parsePositiveInt(input, "Quantity");
                changeSelectedQty(target - line.getQuantity());
            } catch (IllegalArgumentException ex) {
                setFeedback(ex.getMessage(), FeedbackType.ERROR);
            }
        }
        focusBarcodeField();
    }

    private void promptLineDiscount() {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= cartItems.size()) {
            Theme.showInfo(this, "Select Item", "Select a bill row first.");
            focusBarcodeField();
            return;
        }
        BillItem line = cartItems.get(row);
        String input = JOptionPane.showInputDialog(this,
                "Enter line discount % for " + line.getProductName() + ":",
                ValidationUtils.formatPlainMoney(line.getDiscountPercent()));
        if (input != null) {
            try {
                BigDecimal pct = ValidationUtils.parsePercentage(input, "Line discount %");
                line.setDiscountPercent(pct);
                recalculateAndRender();
                cartTable.setRowSelectionInterval(row, row);
            } catch (IllegalArgumentException ex) {
                setFeedback(ex.getMessage(), FeedbackType.ERROR);
            }
        }
        focusBarcodeField();
    }

    private void removeSelectedLine() {
        int row = cartTable.getSelectedRow();
        if (row >= 0 && row < cartItems.size()) {
            BillItem removed = cartItems.remove(row);
            setFeedback("Removed: " + removed.getProductName(), FeedbackType.INFO);
            recalculateAndRender();
            if (!cartItems.isEmpty()) {
                int sel = Math.min(row, cartItems.size() - 1);
                cartTable.setRowSelectionInterval(sel, sel);
            }
        }
        focusBarcodeField();
    }

    private void clearCart(boolean askConfirm) {
        if (cartItems.isEmpty()) {
            focusBarcodeField();
            return;
        }
        if (askConfirm && !Theme.confirm(this, "Cancel Current Bill",
                "Clear all items from the current bill? Stock will NOT be modified.")) {
            focusBarcodeField();
            return;
        }
        cartItems.clear();
        customerNameField.setText("");
        customerPhoneField.setText("");
        placeOfSupplyBox.setSelectedItem(context.getSettingsService().getSettings().getShopState());
        paymentRefField.setText("");
        billDiscField.setText("0");
        amountPaidField.setText("");
        paymentBox.setSelectedItem(PaymentMethod.CASH);
        recalculateAndRender();
        setFeedback("Bill cleared. Stock unchanged. Ready for next customer.", FeedbackType.INFO);
        focusBarcodeField();
    }

    private BillRequest buildRequest() {
        BillRequest req = new BillRequest();
        req.items = new ArrayList<>(cartItems);
        req.customerName = customerNameField.getText();
        req.customerPhone = customerPhoneField.getText();
        Object posObj = placeOfSupplyBox.getEditor().getItem();
        req.placeOfSupply = posObj != null ? posObj.toString().trim() : "";
        req.paymentMethod = (PaymentMethod) paymentBox.getSelectedItem();
        req.paymentReference = paymentRefField.getText();

        try {
            String discText = billDiscField.getText().trim();
            if (!discText.isEmpty()) {
                if (billDiscTypeBox.getSelectedIndex() == 0) {
                    req.billDiscountPercent = ValidationUtils.parsePercentage(discText, "Bill discount %");
                } else {
                    req.billDiscountFlat = ValidationUtils.parseNonNegativeDecimal(discText, "Bill discount");
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Keep preview clean while user types
        }

        try {
            String paidText = amountPaidField.getText().trim();
            if (!paidText.isEmpty()) {
                req.amountPaid = ValidationUtils.parseNonNegativeDecimal(paidText, "Amount paid");
            }
        } catch (IllegalArgumentException ignored) {
            req.amountPaid = null;
        }
        return req;
    }

    private void recalculateAndRender() {
        String cur = context.getSettingsService().getSettings().getCurrencySymbol();
        Bill preview = context.getBillingService().calculatePreview(buildRequest());

        int selectedRow = cartTable.getSelectedRow();
        cartModel.setRowCount(0);
        List<BillItem> computed = preview.getItems();
        for (int i = 0; i < computed.size(); i++) {
            BillItem item = computed.get(i);
            String variant = (ValidationUtils.safeTrim(item.getSize()) + " / "
                    + ValidationUtils.safeTrim(item.getColour())).replaceAll("^\\s*/\\s*|\\s*/\\s*$", "");
            cartModel.addRow(new Object[]{
                    i + 1,
                    item.getProductName(),
                    variant,
                    item.getBarcode(),
                    ValidationUtils.formatPlainMoney(item.getUnitPrice()),
                    item.getQuantity(),
                    ValidationUtils.formatPlainMoney(item.getDiscountPercent()),
                    !preview.isGstEnabled() ? "-" : (item.isGstChoiceRequired() ? "CHOOSE 5/18" : ValidationUtils.formatPlainMoney(item.getGstRate())),
                    ValidationUtils.formatPlainMoney(item.getLineTotal())
            });
        }
        if (selectedRow >= 0 && selectedRow < cartModel.getRowCount()) {
            cartTable.setRowSelectionInterval(selectedRow, selectedRow);
        }

        subtotalVal.setText(ValidationUtils.formatPlainMoney(preview.getSubtotal()));
        lineDiscVal.setText("- " + ValidationUtils.formatPlainMoney(preview.getLineDiscountTotal()));
        billDiscVal.setText("- " + ValidationUtils.formatPlainMoney(preview.getBillDiscountAmount()));
        taxableVal.setText(ValidationUtils.formatPlainMoney(preview.getTaxableTotal()));
        cgstVal.setText(ValidationUtils.formatPlainMoney(preview.getCgstTotal()));
        sgstVal.setText(ValidationUtils.formatPlainMoney(preview.getSgstTotal()));
        igstVal.setText(ValidationUtils.formatPlainMoney(preview.getIgstTotal()));
        roundOffVal.setText(ValidationUtils.formatPlainMoney(preview.getRoundOff()));
        grandTotalVal.setText(ValidationUtils.formatMoney(preview.getGrandTotal(), cur));
        changeDueVal.setText(ValidationUtils.formatMoney(preview.getChangeDue(), cur));
    }

    private void promptGarmentGstChoiceForSelected() {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= cartItems.size()) {
            Theme.showInfo(this, "Select Item", "Select a bill row first.");
            focusBarcodeField();
            return;
        }
        Bill preview = context.getBillingService().calculatePreview(buildRequest());
        BillItem computed = preview.getItems().get(row);
        if (!computed.isGstChoiceRequired()) {
            Theme.showInfo(this, "Automatic GST",
                    "GST for '" + computed.getProductName() + "' is determined automatically ("
                            + ValidationUtils.formatPlainMoney(computed.getGstRate()) + "%). "
                            + "Manual 5%/18% selection only applies when a GST-inclusive garment (HSN 61/62) is between Rs. 2,625 and Rs. 2,950 per piece.");
            focusBarcodeField();
            return;
        }
        if (chooseGstRateForIndex(row, computed.getProductName())) {
            recalculateAndRender();
            cartTable.setRowSelectionInterval(row, row);
        }
        focusBarcodeField();
    }

    private boolean chooseGstRateForIndex(int index, String productName) {
        String[] options = {"5% GST", "18% GST"};
        int choice = JOptionPane.showOptionDialog(
                this,
                "GST-inclusive garment '" + productName + "' is priced between Rs. 2,625 and Rs. 2,950 per piece.\n"
                        + "Please choose the applicable GST rate:",
                "Choose GST Rate (5% or 18%)",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                null
        );
        if (choice == 0) {
            cartItems.get(index).setChosenGstRate(BillingService.GARMENT_GST_LOW);
            return true;
        } else if (choice == 1) {
            cartItems.get(index).setChosenGstRate(BillingService.GARMENT_GST_HIGH);
            return true;
        }
        return false;
    }

    private void completeSale(boolean openPreview) {
        if (cartItems.isEmpty()) {
            setFeedback("Add at least one item before completing the bill.", FeedbackType.WARNING);
            focusBarcodeField();
            return;
        }
        try {
            // Require cashier choice for any ambiguous GST-inclusive HSN 61/62 items before saving
            Bill preview = context.getBillingService().calculatePreview(buildRequest());
            List<BillItem> computed = preview.getItems();
            for (int i = 0; i < computed.size(); i++) {
                if (computed.get(i).isGstChoiceRequired()) {
                    boolean picked = chooseGstRateForIndex(i, computed.get(i).getProductName());
                    if (!picked) {
                        setFeedback("GST rate selection (5% or 18%) is required for '"
                                + computed.get(i).getProductName() + "'.", FeedbackType.WARNING);
                        focusBarcodeField();
                        return;
                    }
                }
            }
            recalculateAndRender();

            BillRequest req = buildRequest();
            // Validate discount and amount paid strictly on submit
            String discText = billDiscField.getText().trim();
            if (!discText.isEmpty()) {
                if (billDiscTypeBox.getSelectedIndex() == 0) {
                    req.billDiscountPercent = ValidationUtils.parsePercentage(discText, "Bill discount %");
                } else {
                    req.billDiscountFlat = ValidationUtils.parseNonNegativeDecimal(discText, "Bill discount");
                }
            }
            String paidText = amountPaidField.getText().trim();
            if (!paidText.isEmpty()) {
                req.amountPaid = ValidationUtils.parseNonNegativeDecimal(paidText, "Amount paid");
            }

            Bill completed = context.getBillingService().completeBill(req,
                    context.getAuthService().getCurrentDisplayName());
            String cur = context.getSettingsService().getSettings().getCurrencySymbol();
            setFeedback("Saved " + completed.getInvoiceNumber() + " — Total: "
                    + ValidationUtils.formatMoney(completed.getGrandTotal(), cur), FeedbackType.SUCCESS);

            clearCart(false);
            if (onSaleCompleted != null) {
                onSaleCompleted.run();
            }

            if (openPreview) {
                new InvoicePreviewDialog(SwingUtilities.getWindowAncestor(this), context, completed,
                        "Bill Completed! Saved as " + completed.getInvoiceNumber()
                                + " (PDF & JSON saved in bills/)").setVisible(true);
            } else {
                String pathNote = completed.getInvoicePdfPath() != null
                        ? "\nInvoice PDF: " + Path.of(completed.getInvoicePdfPath()).getFileName() : "";
                Theme.showInfo(this, "Bill Completed",
                        "Invoice " + completed.getInvoiceNumber() + " saved successfully."
                                + "\nGrand Total: " + ValidationUtils.formatMoney(completed.getGrandTotal(), cur)
                                + pathNote);
            }
        } catch (RuntimeException ex) {
            setFeedback(ex.getMessage(), FeedbackType.ERROR);
            Theme.showError(this, "Cannot Complete Bill", ex.getMessage());
        } finally {
            focusBarcodeField();
        }
    }

    private enum FeedbackType { SUCCESS, WARNING, ERROR, INFO }

    private void setFeedback(String message, FeedbackType type) {
        feedbackBanner.setText("  " + message);
        switch (type) {
            case SUCCESS -> {
                feedbackBanner.setBackground(Theme.SUCCESS_BG);
                feedbackBanner.setForeground(Theme.SUCCESS_FG);
            }
            case WARNING -> {
                feedbackBanner.setBackground(Theme.WARNING_BG);
                feedbackBanner.setForeground(Theme.WARNING_FG);
            }
            case ERROR -> {
                feedbackBanner.setBackground(Theme.DANGER_BG);
                feedbackBanner.setForeground(Theme.DANGER_FG);
            }
            default -> {
                feedbackBanner.setBackground(new Color(241, 245, 249));
                feedbackBanner.setForeground(Theme.TEXT_SECONDARY);
            }
        }
    }

    private static void addFormRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component comp) {
        gc.gridx = 0;
        gc.gridy = row;
        gc.weightx = 0.35;
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        panel.add(lbl, gc);
        gc.gridx = 1;
        gc.weightx = 0.65;
        panel.add(comp, gc);
    }

    private static void addTotalRow(JPanel panel, int row, String label, JLabel value) {
        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = 0;
        lc.gridy = row;
        lc.weightx = 1.0;
        lc.fill = GridBagConstraints.HORIZONTAL;
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(2, 0, 2, 6);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        l.setForeground(Theme.TEXT_SECONDARY);
        panel.add(l, lc);

        GridBagConstraints vc = new GridBagConstraints();
        vc.gridx = 1;
        vc.gridy = row;
        vc.weightx = 0.0;
        vc.anchor = GridBagConstraints.EAST;
        vc.insets = new Insets(2, 6, 2, 0);
        value.setHorizontalAlignment(JLabel.RIGHT);
        value.setFont(Theme.FONT_BOLD);
        value.setForeground(Theme.TEXT_PRIMARY);
        panel.add(value, vc);
    }

    /** Tracks scroll viewport width so right-aligned totals never overflow horizontally. */
    private static class ScrollWidthPanel extends JPanel implements javax.swing.Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visibleRect, int orientation, int direction) {
            return Math.max(32, visibleRect.height - 16);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
