package com.textilebilling;

import com.formdev.flatlaf.FlatLightLaf;
import com.textilebilling.service.AppContext;
import com.textilebilling.storage.AppPaths;
import com.textilebilling.ui.DashboardFrame;
import com.textilebilling.ui.LoginDialog;
import com.textilebilling.ui.Theme;
import java.awt.Font;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Application entry point for the offline Textile Shop Billing System.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        setupLookAndFeel();
        Theme.applyTaskbarIcon();

        SwingUtilities.invokeLater(() -> {
            AppContext context;
            try {
                AppPaths paths = AppPaths.resolveDefault();
                context = new AppContext(paths);
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(
                        null,
                        "Unable to initialize application data:\n\n" + ex.getMessage()
                                + "\n\nExisting data files were NOT overwritten. "
                                + "Check the data/ and backups/ folders before restarting.",
                        "Startup Data Error",
                        JOptionPane.ERROR_MESSAGE
                );
                System.exit(1);
                return;
            }

            if (context.getSettingsService().getSettings().isLoginRequired()) {
                LoginDialog login = new LoginDialog(null, context);
                login.setVisible(true);
                if (!login.isAuthenticated()) {
                    context.shutdown();
                    System.exit(0);
                    return;
                }
            }

            context.startOrRestartAutoBackup();
            DashboardFrame frame = new DashboardFrame(context);
            frame.setVisible(true);
        });
    }

    private static void setupLookAndFeel() {
        try {
            FlatLightLaf.setup();
            UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 13));
            UIManager.put("Button.arc", 8);
            UIManager.put("Component.arc", 6);
            UIManager.put("TextComponent.arc", 6);
            UIManager.put("TabbedPane.selectedBackground", java.awt.Color.WHITE);
        } catch (Exception ignored) {
            // Fall back to default Swing L&F if FlatLaf cannot initialize
        }
    }
}
