package com.textilebilling.ui;

import com.textilebilling.service.AppContext;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.border.EmptyBorder;

/**
 * Modal password prompt shown when a worker tries to open a protected admin section.
 */
public class AdminPasswordDialog extends JDialog {
    private boolean unlocked;
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JLabel statusLabel = new JLabel(" ");

    public AdminPasswordDialog(Frame owner, AppContext context, String sectionLabel) {
        super(owner, "Admin Password Required", true);
        Theme.applyAppIcon(this);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JPanel header = new JPanel(new BorderLayout(0, 3));
        header.setOpaque(false);
        JLabel title = new JLabel("Protected Section: " + sectionLabel);
        title.setFont(Theme.FONT_SECTION);
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Enter the Administrator password to unlock.");
        sub.setFont(Theme.FONT_SUBTITLE);
        sub.setForeground(Theme.TEXT_SECONDARY);
        header.add(title, BorderLayout.NORTH);
        header.add(sub, BorderLayout.SOUTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 2, 4, 6);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        gc.gridx = 0;
        gc.gridy = 0;
        form.add(new JLabel("Password"), gc);
        gc.gridx = 1;
        form.add(passwordField, gc);

        statusLabel.setForeground(Theme.DANGER);
        statusLabel.setFont(Theme.FONT_BODY);
        gc.gridx = 0;
        gc.gridy = 1;
        gc.gridwidth = 2;
        form.add(statusLabel, gc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton forgotBtn = Theme.secondaryButton("Forgot Password?");
        JButton cancelBtn = Theme.secondaryButton("Cancel");
        JButton unlockBtn = Theme.primaryButton("Unlock");
        forgotBtn.addActionListener(e -> {
            ForgotPasswordDialog fp = new ForgotPasswordDialog(this, context);
            fp.setVisible(true);
            if (fp.isPasswordReset()) {
                unlocked = true;
                dispose();
            }
        });
        cancelBtn.addActionListener(e -> {
            unlocked = false;
            dispose();
        });
        unlockBtn.addActionListener(e -> attemptUnlock(context));
        getRootPane().setDefaultButton(unlockBtn);
        actions.add(forgotBtn);
        actions.add(cancelBtn);
        actions.add(unlockBtn);

        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(owner);
        passwordField.requestFocusInWindow();
    }

    private void attemptUnlock(AppContext context) {
        String raw = new String(passwordField.getPassword());
        if (context.getAuthService().verifyAdminPassword(raw)) {
            unlocked = true;
            dispose();
        } else {
            statusLabel.setText("Incorrect admin password.");
            passwordField.setText("");
            passwordField.requestFocusInWindow();
        }
    }

    public boolean isUnlocked() {
        return unlocked;
    }
}
