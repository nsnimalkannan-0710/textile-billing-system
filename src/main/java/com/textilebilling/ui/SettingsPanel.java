package com.textilebilling.ui;

import com.textilebilling.model.InvoiceFormat;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.model.TaxPricingMode;
import com.textilebilling.service.AppContext;
import com.textilebilling.storage.BackupService.BackupInfo;
import com.textilebilling.util.SampleDataSeeder;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/**
 * Configuration for shop details, invoice formatting, GST rules, login security,
 * backup/recovery, and optional sample catalog loading.
 */
public class SettingsPanel extends JPanel {
    private final AppContext context;
    private final Runnable onSettingsSaved;

    private final JTextField shopNameField = new JTextField(26);
    private final JTextField addr1Field = new JTextField(26);
    private final JTextField addr2Field = new JTextField(26);
    private final JComboBox<String> shopStateBox = new JComboBox<>(INDIAN_STATES);
    private final JTextField phoneField = new JTextField(20);

    public static final String[] INDIAN_STATES = {
            "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chhattisgarh",
            "Delhi", "Goa", "Gujarat", "Haryana", "Himachal Pradesh", "Jammu and Kashmir",
            "Jharkhand", "Karnataka", "Kerala", "Ladakh", "Madhya Pradesh", "Maharashtra",
            "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Puducherry",
            "Punjab", "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura",
            "Uttar Pradesh", "Uttarakhand", "West Bengal", "Chandigarh",
            "Andaman and Nicobar Islands", "Dadra and Nagar Haveli and Daman and Diu", "Lakshadweep"
    };
    private final JTextField emailField = new JTextField(22);
    private final JTextField gstinField = new JTextField(20);
    private final JTextField currencyField = new JTextField(8);
    private final JTextField prefixField = new JTextField(12);
    private final JTextField nextInvField = new JTextField(10);
    private final JComboBox<InvoiceFormat> formatBox = new JComboBox<>(InvoiceFormat.values());
    private final JCheckBox repeatIncrementCheck = new JCheckBox("Repeated barcode scan increments line quantity (instead of adding a separate line)");
    private final JTextArea footerArea = new JTextArea(3, 26);

    private final JCheckBox gstEnabledCheck = new JCheckBox("Enable GST tax calculations on invoices");
    private final JComboBox<TaxPricingMode> taxModeBox = new JComboBox<>(TaxPricingMode.values());
    private final JCheckBox roundTotalCheck = new JCheckBox("Round grand total to nearest whole unit");
    private final JTextField lowStockField = new JTextField(8);
    private final JCheckBox loginRequiredCheck = new JCheckBox("Require login when application launches");
    private final JCheckBox cashierLockCheck = new JCheckBox("Restrict workers to Billing POS only (ask Admin password for other sections)");
    private final JTextField autoLockField = new JTextField(6);

    private final JPasswordField currentPassField = new JPasswordField(16);
    private final JPasswordField newPassField = new JPasswordField(16);

    private final JCheckBox autoBackupCheck = new JCheckBox("Enable automatic periodic backups");
    private final JTextField backupIntervalField = new JTextField(6);
    private final JCheckBox preOpBackupCheck = new JCheckBox("Create safety backup before risky updates");
    private final DefaultTableModel backupsModel;
    private final JTable backupsTable;
    private List<BackupInfo> currentBackups = new ArrayList<>();

    public SettingsPanel(AppContext context, Runnable onSettingsSaved) {
        this.context = context;
        this.onSettingsSaved = onSettingsSaved;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.APP_BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JButton saveBtn = Theme.primaryButton("Save All Settings");
        saveBtn.addActionListener(e -> saveSettings());
        add(Theme.pageHeader("Settings & Backup",
                "Configure shop details, GST behavior, security, and local data backup/restore", saveBtn),
                BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BOLD);

        // Tab 1: Shop & Invoice
        JPanel shopTab = Theme.card();
        shopTab.setLayout(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 8, 6, 8);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        shopStateBox.setEditable(true);
        addRow(shopTab, gc, 0, "Shop Name *", shopNameField);
        addRow(shopTab, gc, 1, "Address Line 1", addr1Field);
        addRow(shopTab, gc, 2, "Address Line 2", addr2Field);
        addRow(shopTab, gc, 3, "Shop State (for GST/IGST)", shopStateBox);
        addRow(shopTab, gc, 4, "Phone", phoneField);
        addRow(shopTab, gc, 5, "Email", emailField);
        addRow(shopTab, gc, 6, "GSTIN", gstinField);
        addRow(shopTab, gc, 7, "Currency Symbol", currencyField);
        addRow(shopTab, gc, 8, "Invoice Prefix", prefixField);
        addRow(shopTab, gc, 9, "Next Invoice Number", nextInvField);
        addRow(shopTab, gc, 10, "Default Invoice Format", formatBox);
        footerArea.setLineWrap(true);
        addRow(shopTab, gc, 11, "Receipt Footer Message", new JScrollPane(footerArea));
        gc.gridx = 1;
        gc.gridy = 12;
        shopTab.add(repeatIncrementCheck, gc);

        // Tab 2: Tax & Security
        JPanel taxTab = Theme.card();
        taxTab.setLayout(new BorderLayout(0, 16));

        JPanel taxForm = new JPanel(new GridBagLayout());
        taxForm.setOpaque(false);
        GridBagConstraints tc = new GridBagConstraints();
        tc.insets = new Insets(6, 8, 6, 8);
        tc.anchor = GridBagConstraints.WEST;
        tc.fill = GridBagConstraints.HORIZONTAL;

        tc.gridx = 0;
        tc.gridy = 0;
        tc.gridwidth = 2;
        taxForm.add(gstEnabledCheck, tc);
        tc.gridwidth = 1;
        addRow(taxForm, tc, 1, "Tax Pricing Mode", taxModeBox);
        tc.gridx = 0;
        tc.gridy = 2;
        tc.gridwidth = 2;
        taxForm.add(roundTotalCheck, tc);
        tc.gridwidth = 1;
        addRow(taxForm, tc, 3, "Default Low-Stock Alert Threshold", lowStockField);
        tc.gridx = 0;
        tc.gridy = 4;
        tc.gridwidth = 2;
        taxForm.add(loginRequiredCheck, tc);
        tc.gridy = 5;
        taxForm.add(cashierLockCheck, tc);
        tc.gridwidth = 1;
        addRow(taxForm, tc, 6, "Auto-lock Admin after inactivity (mins, 0 = off)", autoLockField);

        JLabel gstNote = new JLabel("<html><i>Note: Always confirm applicable textile GST rates with your accountant/tax adviser before production use.</i></html>");
        gstNote.setForeground(Theme.TEXT_SECONDARY);
        tc.gridx = 0;
        tc.gridy = 7;
        tc.gridwidth = 2;
        taxForm.add(gstNote, tc);

        JPanel passPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        passPanel.setOpaque(false);
        passPanel.setBorder(javax.swing.BorderFactory.createTitledBorder("Change Password (admin)"));
        passPanel.add(new JLabel("Current:"));
        passPanel.add(currentPassField);
        passPanel.add(new JLabel("New:"));
        passPanel.add(newPassField);
        JButton chPassBtn = Theme.secondaryButton("Update Password");
        chPassBtn.addActionListener(e -> changePassword());
        passPanel.add(chPassBtn);

        taxTab.add(taxForm, BorderLayout.NORTH);
        taxTab.add(passPanel, BorderLayout.CENTER);

        // Tab 3: Backup & Data Tools
        JPanel backupTab = Theme.card();
        backupTab.setLayout(new BorderLayout(0, 12));

        JPanel bTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        bTop.setOpaque(false);
        bTop.add(autoBackupCheck);
        bTop.add(new JLabel("Interval (mins):"));
        bTop.add(backupIntervalField);
        bTop.add(preOpBackupCheck);

        backupsModel = new DefaultTableModel(new String[]{"Backup File", "Type", "Created At", "Size (KB)"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        backupsTable = new JTable(backupsModel);
        Theme.styleTable(backupsTable);
        backupsTable.getColumnModel().getColumn(3).setCellRenderer(Theme.rightAlignedRenderer());

        JPanel bActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bActions.setOpaque(false);
        JButton backupNowBtn = Theme.primaryButton("Backup Now");
        JButton restoreSelBtn = Theme.secondaryButton("Restore Selected Backup");
        JButton restoreFileBtn = Theme.secondaryButton("Restore From File...");
        JButton openDataBtn = Theme.secondaryButton("Open Data Folder");
        JButton loadSampleBtn = Theme.secondaryButton("Load Sample Textile Catalog");

        backupNowBtn.addActionListener(e -> createManualBackup());
        restoreSelBtn.addActionListener(e -> restoreSelectedBackup());
        restoreFileBtn.addActionListener(e -> restoreFromChooser());
        openDataBtn.addActionListener(e -> openFolder(context.getPaths().getBaseDir()));
        loadSampleBtn.addActionListener(e -> loadSampleCatalog());

        bActions.add(backupNowBtn);
        bActions.add(restoreSelBtn);
        bActions.add(restoreFileBtn);
        bActions.add(openDataBtn);
        bActions.add(loadSampleBtn);

        JLabel pathLbl = new JLabel("Data Directory: " + context.getPaths().getBaseDir().toAbsolutePath());
        pathLbl.setFont(Theme.FONT_MONO);
        pathLbl.setForeground(Theme.TEXT_SECONDARY);

        JPanel bBottom = new JPanel(new BorderLayout(0, 4));
        bBottom.setOpaque(false);
        bBottom.add(bActions, BorderLayout.NORTH);
        bBottom.add(pathLbl, BorderLayout.SOUTH);

        backupTab.add(bTop, BorderLayout.NORTH);
        backupTab.add(new JScrollPane(backupsTable), BorderLayout.CENTER);
        backupTab.add(bBottom, BorderLayout.SOUTH);

        tabs.addTab("Shop & Invoices", shopTab);
        tabs.addTab("GST & Security", taxTab);
        tabs.addTab("Backup & Recovery", backupTab);

        add(tabs, BorderLayout.CENTER);
        refreshData();
    }

    public void refreshData() {
        ShopSettings s = context.getSettingsService().getSettings();
        shopNameField.setText(s.getShopName());
        addr1Field.setText(s.getAddressLine1());
        addr2Field.setText(s.getAddressLine2());
        shopStateBox.setSelectedItem(s.getShopState());
        phoneField.setText(s.getPhone());
        emailField.setText(s.getEmail());
        gstinField.setText(s.getGstin());
        currencyField.setText(s.getCurrencySymbol());
        prefixField.setText(s.getInvoicePrefix());
        nextInvField.setText(String.valueOf(s.getNextInvoiceNumber()));
        formatBox.setSelectedItem(s.getDefaultInvoiceFormat());
        footerArea.setText(s.getReceiptFooter());
        repeatIncrementCheck.setSelected(s.isRepeatedScanIncrementsQty());

        gstEnabledCheck.setSelected(s.isGstEnabled());
        taxModeBox.setSelectedItem(s.getTaxPricingMode());
        roundTotalCheck.setSelected(s.isRoundGrandTotal());
        lowStockField.setText(String.valueOf(s.getDefaultLowStockThreshold()));
        loginRequiredCheck.setSelected(s.isLoginRequired());
        cashierLockCheck.setSelected(s.isCashierLockEnabled());
        autoLockField.setText(String.valueOf(s.getAutoLockMinutes()));

        autoBackupCheck.setSelected(s.isAutoBackupEnabled());
        backupIntervalField.setText(String.valueOf(s.getAutoBackupIntervalMinutes()));
        preOpBackupCheck.setSelected(s.isAutoBackupBeforeRiskyOps());

        refreshBackupsTable();
    }

    private void refreshBackupsTable() {
        currentBackups = context.getBackupService().listBackups();
        backupsModel.setRowCount(0);
        for (BackupInfo b : currentBackups) {
            backupsModel.addRow(new Object[]{
                    b.getFileName(),
                    b.getType(),
                    ValidationUtils.DATE_TIME_FMT.format(b.getCreatedAt()),
                    String.format("%.1f", b.getSizeBytes() / 1024.0)
            });
        }
    }

    private void saveSettings() {
        try {
            ShopSettings s = context.getSettingsService().getSettings();
            s.setShopName(shopNameField.getText().trim());
            s.setAddressLine1(addr1Field.getText().trim());
            s.setAddressLine2(addr2Field.getText().trim());
            Object stateObj = shopStateBox.getEditor().getItem();
            s.setShopState(stateObj != null ? stateObj.toString().trim() : "");
            s.setPhone(phoneField.getText().trim());
            s.setEmail(emailField.getText().trim());
            s.setGstin(gstinField.getText().trim());
            s.setCurrencySymbol(currencyField.getText().trim());
            s.setInvoicePrefix(prefixField.getText().trim());
            s.setNextInvoiceNumber(ValidationUtils.parsePositiveInt(nextInvField.getText(), "Next invoice number"));
            s.setDefaultInvoiceFormat((InvoiceFormat) formatBox.getSelectedItem());
            s.setReceiptFooter(footerArea.getText().trim());
            s.setRepeatedScanIncrementsQty(repeatIncrementCheck.isSelected());

            s.setGstEnabled(gstEnabledCheck.isSelected());
            s.setTaxPricingMode((TaxPricingMode) taxModeBox.getSelectedItem());
            s.setRoundGrandTotal(roundTotalCheck.isSelected());
            s.setDefaultLowStockThreshold(ValidationUtils.parseNonNegativeInt(lowStockField.getText(), "Low-stock threshold"));
            s.setLoginRequired(loginRequiredCheck.isSelected());
            s.setCashierLockEnabled(cashierLockCheck.isSelected());
            s.setAutoLockMinutes(ValidationUtils.parseNonNegativeInt(autoLockField.getText(), "Auto-lock minutes"));

            s.setAutoBackupEnabled(autoBackupCheck.isSelected());
            s.setAutoBackupIntervalMinutes(Math.max(5,
                    ValidationUtils.parsePositiveInt(backupIntervalField.getText(), "Backup interval (minutes)")));
            s.setAutoBackupBeforeRiskyOps(preOpBackupCheck.isSelected());

            context.getSettingsService().save(s);
            context.startOrRestartAutoBackup();
            if (onSettingsSaved != null) {
                onSettingsSaved.run();
            }
            Theme.showInfo(this, "Settings Saved", "Your settings have been saved successfully.");
        } catch (RuntimeException ex) {
            Theme.showError(this, "Invalid Settings", ex.getMessage());
        }
    }

    private void changePassword() {
        try {
            String cur = new String(currentPassField.getPassword());
            String next = new String(newPassField.getPassword());
            String username = context.getAuthService().getCurrentUser() != null
                    ? context.getAuthService().getCurrentUser().getUsername() : "admin";
            context.getAuthService().changePassword(username, cur, next);
            currentPassField.setText("");
            newPassField.setText("");
            Theme.showInfo(this, "Password Updated", "Password changed successfully for user '" + username + "'.");
        } catch (RuntimeException ex) {
            Theme.showError(this, "Password Change Failed", ex.getMessage());
        }
    }

    private void createManualBackup() {
        try {
            Path file = context.getBackupService().createBackup("manual",
                    context.getSettingsService().getSettings().getMaxAutoBackupsToKeep());
            refreshBackupsTable();
            Theme.showInfo(this, "Backup Created", "Backup saved to:\n" + file.toAbsolutePath());
        } catch (RuntimeException ex) {
            Theme.showError(this, "Backup Error", ex.getMessage());
        }
    }

    private void restoreSelectedBackup() {
        int row = backupsTable.getSelectedRow();
        if (row < 0 || row >= currentBackups.size()) {
            Theme.showInfo(this, "Select Backup", "Select a backup archive from the list first.");
            return;
        }
        performRestore(currentBackups.get(row).getFile());
    }

    private void restoreFromChooser() {
        JFileChooser fc = new JFileChooser(context.getPaths().getBackupsDir().toFile());
        fc.setFileFilter(new FileNameExtensionFilter("Backup ZIP archives", "zip"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            performRestore(fc.getSelectedFile().toPath());
        }
    }

    private void performRestore(Path zipFile) {
        if (!Theme.confirm(this, "Confirm Restore",
                "Restore data from:\n" + zipFile.getFileName()
                        + "\n\nA safety backup of your current data will be created automatically before restoring.")) {
            return;
        }
        try {
            context.getBackupService().restoreBackup(zipFile);
            context.reloadAll();
            refreshData();
            if (onSettingsSaved != null) {
                onSettingsSaved.run();
            }
            Theme.showInfo(this, "Restore Complete", "Data restored successfully from " + zipFile.getFileName());
        } catch (RuntimeException ex) {
            Theme.showError(this, "Restore Failed", ex.getMessage());
        }
    }

    private void loadSampleCatalog() {
        try {
            int added = SampleDataSeeder.loadSampleCatalog(
                    context.getProductService(),
                    context.getInventoryService(),
                    context.getAuthService().getCurrentDisplayName()
            );
            if (onSettingsSaved != null) {
                onSettingsSaved.run();
            }
            Theme.showInfo(this, "Sample Catalog Loaded",
                    added > 0
                            ? "Added " + added + " sample textile variant(s) with barcodes (e.g., 8901001000011)."
                            : "Sample products already exist in your catalog.");
        } catch (RuntimeException ex) {
            Theme.showError(this, "Error", ex.getMessage());
        }
    }

    private void openFolder(Path dir) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(dir.toFile());
            }
        } catch (IOException ex) {
            Theme.showError(this, "Open Folder Failed", ex.getMessage());
        }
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
