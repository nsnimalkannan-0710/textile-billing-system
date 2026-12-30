package com.textilebilling.ui;

import com.textilebilling.service.AppContext;
import com.textilebilling.util.ValidationUtils;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Main application window with sidebar navigation, status top bar, keyboard shortcuts, and CardLayout views.
 */
public class DashboardFrame extends JFrame {
    private static final String CARD_DASHBOARD = "dashboard";
    private static final String CARD_BILLING = "billing";
    private static final String CARD_PRODUCTS = "products";
    private static final String CARD_INVENTORY = "inventory";
    private static final String CARD_REPORTS = "reports";
    private static final String CARD_SETTINGS = "settings";

    private final AppContext context;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentArea = new JPanel(cardLayout);
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    private final JLabel shopTitleLabel = new JLabel();
    private final JLabel headerShopLabel = new JLabel();
    private final JLabel modeBadgeLabel = new JLabel();
    private final JButton lockToggleBtn = Theme.secondaryButton("Admin Unlock");
    private final JLabel clockLabel = new JLabel();
    private long lastActivityMillis = System.currentTimeMillis();
    private final AWTEventListener activityListener;

    private final DashboardPanel dashboardPanel;
    private final BillingPanel billingPanel;
    private final ProductPanel productPanel;
    private final InventoryPanel inventoryPanel;
    private final ReportsPanel reportsPanel;
    private final SettingsPanel settingsPanel;

    private final Timer clockTimer;

    public DashboardFrame(AppContext context) {
        this.context = context;
        setTitle(context.getSettingsService().getSettings().getShopName() + " — Textile Billing System");
        Theme.applyAppIcon(this);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 700));
        setSize(1280, 800);
        setLocationRelativeTo(null);

        // Build panels
        dashboardPanel = new DashboardPanel(context, () -> showView(CARD_BILLING), () -> showView(CARD_PRODUCTS));
        billingPanel = new BillingPanel(context, this::refreshAllViews);
        productPanel = new ProductPanel(context, this::refreshAllViews);
        inventoryPanel = new InventoryPanel(context, this::refreshAllViews);
        reportsPanel = new ReportsPanel(context);
        settingsPanel = new SettingsPanel(context, () -> {
            updateShopLabels();
            refreshAllViews();
        });

        contentArea.add(dashboardPanel, CARD_DASHBOARD);
        contentArea.add(billingPanel, CARD_BILLING);
        contentArea.add(productPanel, CARD_PRODUCTS);
        contentArea.add(inventoryPanel, CARD_INVENTORY);
        contentArea.add(reportsPanel, CARD_REPORTS);
        contentArea.add(settingsPanel, CARD_SETTINGS);

        setLayout(new BorderLayout());
        add(buildSidebar(), BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout());
        right.add(buildTopBar(), BorderLayout.NORTH);
        right.add(contentArea, BorderLayout.CENTER);
        add(right, BorderLayout.CENTER);

        updateShopLabels();
        registerGlobalShortcuts();

        clockTimer = new Timer(1000, e -> {
            clockLabel.setText(ValidationUtils.DATE_TIME_FMT.format(LocalDateTime.now()));
            checkAutoLock();
        });
        clockTimer.start();

        activityListener = event -> lastActivityMillis = System.currentTimeMillis();
        Toolkit.getDefaultToolkit().addAWTEventListener(
                activityListener,
                AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK
        );

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                clockTimer.stop();
                Toolkit.getDefaultToolkit().removeAWTEventListener(activityListener);
                context.shutdown();
                dispose();
                System.exit(0);
            }
        });

        // When worker billing-only lock is active, open straight to Billing POS
        if (isCashierLocked()) {
            showView(CARD_BILLING);
        } else {
            showView(CARD_DASHBOARD);
        }
        updateSecurityUi();
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(228, 0));

        JPanel brand = new JPanel();
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setOpaque(false);
        brand.setBorder(new EmptyBorder(20, 18, 18, 18));

        shopTitleLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        shopTitleLabel.setForeground(Color.WHITE);
        JLabel appTag = new JLabel("Textile POS & Inventory");
        appTag.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        appTag.setForeground(Theme.SIDEBAR_MUTED);
        brand.add(shopTitleLabel);
        brand.add(Box.createVerticalStrut(3));
        brand.add(appTag);

        JPanel nav = new JPanel(new GridLayout(0, 1, 0, 4));
        nav.setOpaque(false);
        nav.setBorder(new EmptyBorder(8, 10, 8, 10));

        addNavButton(nav, CARD_DASHBOARD, "Dashboard  (F1)");
        addNavButton(nav, CARD_BILLING, "Billing POS  (F2)");
        addNavButton(nav, CARD_PRODUCTS, "Products  (F3)");
        addNavButton(nav, CARD_INVENTORY, "Inventory  (F4)");
        addNavButton(nav, CARD_REPORTS, "Sales & Reports  (F5)");
        addNavButton(nav, CARD_SETTINGS, "Settings & Backup  (F6)");

        JPanel navWrap = new JPanel(new BorderLayout());
        navWrap.setOpaque(false);
        navWrap.add(nav, BorderLayout.NORTH);

        JPanel foot = new JPanel();
        foot.setLayout(new BoxLayout(foot, BoxLayout.Y_AXIS));
        foot.setOpaque(false);
        foot.setBorder(new EmptyBorder(12, 18, 18, 18));
        JLabel offlineBadge = new JLabel("\u25CF  OFFLINE READY");
        offlineBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        offlineBadge.setForeground(new Color(74, 222, 128));
        JLabel storageNote = new JLabel("Local JSON storage");
        storageNote.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        storageNote.setForeground(Theme.SIDEBAR_MUTED);
        foot.add(offlineBadge);
        foot.add(Box.createVerticalStrut(2));
        foot.add(storageNote);

        sidebar.add(brand, BorderLayout.NORTH);
        sidebar.add(navWrap, BorderLayout.CENTER);
        sidebar.add(foot, BorderLayout.SOUTH);
        return sidebar;
    }

    private void addNavButton(JPanel container, String key, String label) {
        JButton btn = new JButton(label);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setForeground(Theme.SIDEBAR_TEXT);
        btn.setBackground(Theme.SIDEBAR_BG);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(11, 14, 11, 14));
        btn.addActionListener(e -> showView(key));
        navButtons.put(key, btn);
        container.add(btn);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Color.WHITE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                new EmptyBorder(10, 22, 10, 22)
        ));

        headerShopLabel.setFont(Theme.FONT_BOLD);
        headerShopLabel.setForeground(Theme.TEXT_SECONDARY);

        JPanel right = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);
        modeBadgeLabel.setFont(new Font("Segoe UI", Font.BOLD, 11));
        modeBadgeLabel.setOpaque(true);
        modeBadgeLabel.setBorder(new EmptyBorder(4, 8, 4, 8));
        lockToggleBtn.setBorder(new EmptyBorder(5, 10, 5, 10));
        lockToggleBtn.addActionListener(e -> handleLockToggle());
        clockLabel.setFont(Theme.FONT_BOLD);
        clockLabel.setForeground(Theme.TEXT_PRIMARY);
        clockLabel.setText(ValidationUtils.DATE_TIME_FMT.format(LocalDateTime.now()));
        right.add(modeBadgeLabel);
        right.add(lockToggleBtn);
        right.add(clockLabel);

        bar.add(headerShopLabel, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void registerGlobalShortcuts() {
        bindKey("F1", () -> showView(CARD_DASHBOARD));
        bindKey("F2", () -> showView(CARD_BILLING));
        bindKey("F3", () -> showView(CARD_PRODUCTS));
        bindKey("F4", () -> showView(CARD_INVENTORY));
        bindKey("F5", () -> showView(CARD_REPORTS));
        bindKey("F6", () -> showView(CARD_SETTINGS));
    }

    private void bindKey(String keyStroke, Runnable action) {
        JComponent root = getRootPane();
        String name = "nav_" + keyStroke;
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyStroke), name);
        root.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private boolean isCashierLocked() {
        return context.getSettingsService().getSettings().isCashierLockEnabled()
                && !context.getAuthService().isAdminUnlocked();
    }

    private void handleLockToggle() {
        if (!context.getSettingsService().getSettings().isCashierLockEnabled()) {
            return;
        }
        if (context.getAuthService().isAdminUnlocked()) {
            context.getAuthService().lockAdmin();
            showView(CARD_BILLING);
            updateSecurityUi();
        } else {
            if (promptAdminUnlock("Admin Mode")) {
                lastActivityMillis = System.currentTimeMillis();
                updateSecurityUi();
            }
        }
    }

    private boolean promptAdminUnlock(String sectionName) {
        AdminPasswordDialog dlg = new AdminPasswordDialog(this, context, sectionName);
        dlg.setVisible(true);
        if (dlg.isUnlocked()) {
            lastActivityMillis = System.currentTimeMillis();
            updateSecurityUi();
            return true;
        }
        return false;
    }

    private void checkAutoLock() {
        var settings = context.getSettingsService().getSettings();
        if (!settings.isCashierLockEnabled() || !context.getAuthService().isAdminUnlocked()) {
            return;
        }
        int minutes = settings.getAutoLockMinutes();
        if (minutes <= 0) {
            return;
        }
        long elapsed = System.currentTimeMillis() - lastActivityMillis;
        if (elapsed >= minutes * 60_000L) {
            context.getAuthService().lockAdmin();
            showView(CARD_BILLING);
            updateSecurityUi();
        }
    }

    private void updateSecurityUi() {
        boolean lockEnabled = context.getSettingsService().getSettings().isCashierLockEnabled();
        boolean locked = isCashierLocked();
        if (!lockEnabled) {
            modeBadgeLabel.setText("ADMIN: " + context.getAuthService().getCurrentDisplayName());
            modeBadgeLabel.setBackground(new Color(241, 245, 249));
            modeBadgeLabel.setForeground(Theme.TEXT_SECONDARY);
            lockToggleBtn.setVisible(false);
        } else if (locked) {
            modeBadgeLabel.setText("BILLING ONLY (LOCKED)");
            modeBadgeLabel.setBackground(Theme.WARNING_BG);
            modeBadgeLabel.setForeground(Theme.WARNING_FG);
            lockToggleBtn.setText("Unlock Admin");
            lockToggleBtn.setVisible(true);
        } else {
            modeBadgeLabel.setText("ADMIN UNLOCKED");
            modeBadgeLabel.setBackground(Theme.SUCCESS_BG);
            modeBadgeLabel.setForeground(Theme.SUCCESS_FG);
            lockToggleBtn.setText("Lock Admin");
            lockToggleBtn.setVisible(true);
        }
        refreshNavStyles();
    }

    private String currentCardKey = CARD_BILLING;

    private void refreshNavStyles() {
        boolean locked = isCashierLocked();
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            String key = entry.getKey();
            boolean active = key.equals(currentCardKey);
            boolean protectedView = !CARD_BILLING.equals(key);
            JButton btn = entry.getValue();
            btn.setBackground(active ? Theme.SIDEBAR_ACTIVE : Theme.SIDEBAR_BG);
            if (active) {
                btn.setForeground(Color.WHITE);
            } else if (locked && protectedView) {
                btn.setForeground(Theme.SIDEBAR_MUTED);
            } else {
                btn.setForeground(Theme.SIDEBAR_TEXT);
            }
        }
    }

    private static String viewTitle(String cardKey) {
        return switch (cardKey) {
            case CARD_DASHBOARD -> "Dashboard";
            case CARD_PRODUCTS -> "Products & Variants";
            case CARD_INVENTORY -> "Inventory & Stock";
            case CARD_REPORTS -> "Sales & Reports";
            case CARD_SETTINGS -> "Settings & Backup";
            default -> "Billing POS";
        };
    }

    public void showView(String cardKey) {
        if (!CARD_BILLING.equals(cardKey) && isCashierLocked()) {
            if (!promptAdminUnlock(viewTitle(cardKey))) {
                return;
            }
        }
        this.currentCardKey = cardKey;
        cardLayout.show(contentArea, cardKey);
        refreshNavStyles();
        switch (cardKey) {
            case CARD_DASHBOARD -> dashboardPanel.refreshData();
            case CARD_BILLING -> {
                billingPanel.refreshSettingsIndicators();
                billingPanel.focusBarcodeField();
            }
            case CARD_PRODUCTS -> productPanel.refreshData();
            case CARD_INVENTORY -> inventoryPanel.refreshData();
            case CARD_REPORTS -> reportsPanel.refreshData();
            case CARD_SETTINGS -> settingsPanel.refreshData();
            default -> {
            }
        }
    }

    private void refreshAllViews() {
        dashboardPanel.refreshData();
        productPanel.refreshData();
        inventoryPanel.refreshData();
        reportsPanel.refreshData();
        billingPanel.refreshSettingsIndicators();
        updateSecurityUi();
    }

    private void updateShopLabels() {
        String name = context.getSettingsService().getSettings().getShopName();
        setTitle(name + " — Textile Billing System");
        shopTitleLabel.setText(name.length() > 18 ? name.substring(0, 18) + "..." : name);
        headerShopLabel.setText(name + "  |  Local Offline Workspace");
    }
}
