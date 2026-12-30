package com.textilebilling.ui;

import com.textilebilling.model.UserAccount;
import com.textilebilling.service.AppContext;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Optional;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * Modal login screen shown at startup when authentication is enabled in settings.
 */
public class LoginDialog extends JDialog {
    private boolean authenticated;
    private final JTextField usernameField = new JTextField("admin", 18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JLabel statusLabel = new JLabel(" ");

    public LoginDialog(Frame owner, AppContext context) {
        super(owner, "Sign In — " + context.getSettingsService().getSettings().getShopName(), true);
        com.textilebilling.ui.Theme.applyAppIcon(this);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(20, 24, 18, 24));

        JPanel header = new JPanel(new BorderLayout(0, 2));
        header.setOpaque(false);
        JLabel title = new JLabel(context.getSettingsService().getSettings().getShopName());
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Textile Shop Billing System — Offline Mode");
        sub.setFont(Theme.FONT_SUBTITLE);
        sub.setForeground(Theme.TEXT_SECONDARY);
        header.add(title, BorderLayout.NORTH);
        header.add(sub, BorderLayout.SOUTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 4, 6, 4);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        gc.gridx = 0;
        gc.gridy = 0;
        form.add(new JLabel("Username"), gc);
        gc.gridx = 1;
        form.add(usernameField, gc);

        gc.gridx = 0;
        gc.gridy = 1;
        form.add(new JLabel("Password"), gc);
        gc.gridx = 1;
        form.add(passwordField, gc);

        statusLabel.setForeground(Theme.DANGER);
        statusLabel.setFont(Theme.FONT_BODY);
        gc.gridx = 0;
        gc.gridy = 2;
        gc.gridwidth = 2;
        form.add(statusLabel, gc);

        JLabel hint = new JLabel("Default first-time login: admin / admin123");
        hint.setForeground(Theme.SIDEBAR_MUTED);
        hint.setFont(new java.awt.Font("Segoe UI", java.awt.Font.ITALIC, 11));
        gc.gridy = 3;
        form.add(hint, gc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton forgotBtn = Theme.secondaryButton("Forgot Password?");
        JButton exitBtn = Theme.secondaryButton("Exit");
        JButton loginBtn = Theme.primaryButton("Sign In");
        forgotBtn.addActionListener(e -> {
            ForgotPasswordDialog fp = new ForgotPasswordDialog(this, context);
            fp.setVisible(true);
            if (fp.isPasswordReset()) {
                authenticated = true;
                dispose();
            }
        });
        exitBtn.addActionListener(e -> {
            authenticated = false;
            dispose();
        });
        loginBtn.addActionListener(e -> doLogin(context));
        getRootPane().setDefaultButton(loginBtn);
        actions.add(forgotBtn);
        actions.add(exitBtn);
        actions.add(loginBtn);

        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(owner);
        passwordField.requestFocusInWindow();
    }

    private void doLogin(AppContext context) {
        String user = usernameField.getText();
        String pass = new String(passwordField.getPassword());
        Optional<UserAccount> acc = context.getAuthService().authenticate(user, pass);
        if (acc.isPresent()) {
            authenticated = true;
            dispose();
        } else {
            statusLabel.setText("Invalid username or password.");
            passwordField.setText("");
            passwordField.requestFocusInWindow();
        }
    }

    public boolean isAuthenticated() {
        return authenticated;
    }
}
