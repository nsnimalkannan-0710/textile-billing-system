package com.textilebilling.ui;

import com.textilebilling.service.AppContext;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * Offline password reset dialog using either the configured Security Question or Recovery Code.
 */
public class ForgotPasswordDialog extends JDialog {
    private boolean passwordReset;
    private final AppContext context;

    private final JTextField answerField = new JTextField(20);
    private final JTextField codeField = new JTextField(20);
    private final JPasswordField newPassField = new JPasswordField(18);
    private final JPasswordField confirmPassField = new JPasswordField(18);
    private final JLabel statusLabel = new JLabel(" ");
    private final JTabbedPane tabs = new JTabbedPane();

    public ForgotPasswordDialog(Window owner, AppContext context) {
        super(owner, "Forgot Password — Offline Recovery", ModalityType.APPLICATION_MODAL);
        this.context = context;
        Theme.applyAppIcon(this);
        setResizable(false);

        boolean hasQuestion = context.getAuthService().hasSecurityQuestionConfigured();
        boolean hasCode = context.getAuthService().hasRecoveryCodeConfigured();

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel title = new JLabel("Reset Administrator Password");
        title.setFont(Theme.FONT_SECTION);
        title.setForeground(Theme.TEXT_PRIMARY);
        root.add(title, BorderLayout.NORTH);

        if (!hasQuestion && !hasCode) {
            JPanel empty = new JPanel(new BorderLayout(0, 10));
            empty.setOpaque(false);
            JLabel msg = new JLabel("<html>No security question or recovery code has been set up yet.<br><br>"
                    + "Please unlock Settings &rarr; <b>GST &amp; Security</b> to configure a Security Question "
                    + "and/or generate a Recovery Code for offline resets.<br>"
                    + "<br><i>(First-time default password is <b>admin123</b> if never changed.)</i></html>");
            msg.setForeground(Theme.TEXT_SECONDARY);
            empty.add(msg, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            actions.setOpaque(false);
            JButton okBtn = Theme.primaryButton("Close");
            okBtn.addActionListener(e -> dispose());
            actions.add(okBtn);
            root.add(empty, BorderLayout.CENTER);
            root.add(actions, BorderLayout.SOUTH);

            setContentPane(root);
            pack();
            setLocationRelativeTo(owner);
            return;
        }

        // Tab 1: Security Question
        JPanel qPanel = new JPanel(new GridBagLayout());
        qPanel.setOpaque(false);
        qPanel.setBorder(new EmptyBorder(10, 6, 8, 6));
        GridBagConstraints qc = new GridBagConstraints();
        qc.insets = new Insets(5, 4, 5, 4);
        qc.anchor = GridBagConstraints.WEST;
        qc.fill = GridBagConstraints.HORIZONTAL;
        if (hasQuestion) {
            qc.gridx = 0; qc.gridy = 0;
            qPanel.add(new JLabel("Question:"), qc);
            qc.gridx = 1;
            JLabel qLbl = new JLabel("<html><b>" + context.getAuthService().getAdminSecurityQuestion() + "</b></html>");
            qPanel.add(qLbl, qc);
            qc.gridx = 0; qc.gridy = 1;
            qPanel.add(new JLabel("Your Answer:"), qc);
            qc.gridx = 1;
            qPanel.add(answerField, qc);
        } else {
            qc.gridx = 0; qc.gridy = 0; qc.gridwidth = 2;
            qPanel.add(new JLabel("Security question is not configured."), qc);
        }

        // Tab 2: Recovery Code
        JPanel cPanel = new JPanel(new GridBagLayout());
        cPanel.setOpaque(false);
        cPanel.setBorder(new EmptyBorder(10, 6, 8, 6));
        GridBagConstraints cc = new GridBagConstraints();
        cc.insets = new Insets(5, 4, 5, 4);
        cc.anchor = GridBagConstraints.WEST;
        cc.fill = GridBagConstraints.HORIZONTAL;
        if (hasCode) {
            cc.gridx = 0; cc.gridy = 0;
            cPanel.add(new JLabel("Recovery Code:"), cc);
            cc.gridx = 1;
            cPanel.add(codeField, cc);
            cc.gridx = 0; cc.gridy = 1; cc.gridwidth = 2;
            JLabel hint = new JLabel("Format: TB-XXXX-XXXX-XXXX (case-insensitive)");
            hint.setForeground(Theme.TEXT_SECONDARY);
            cPanel.add(hint, cc);
        } else {
            cc.gridx = 0; cc.gridy = 0; cc.gridwidth = 2;
            cPanel.add(new JLabel("No recovery code has been generated yet."), cc);
        }

        if (hasQuestion) {
            tabs.addTab("Security Question", qPanel);
        }
        if (hasCode) {
            tabs.addTab("Recovery Code", cPanel);
        }

        // New password fields shared below tabs
        JPanel passForm = new JPanel(new GridBagLayout());
        passForm.setOpaque(false);
        GridBagConstraints pc = new GridBagConstraints();
        pc.insets = new Insets(4, 4, 4, 4);
        pc.anchor = GridBagConstraints.WEST;
        pc.fill = GridBagConstraints.HORIZONTAL;

        pc.gridx = 0; pc.gridy = 0;
        passForm.add(new JLabel("New Password:"), pc);
        pc.gridx = 1;
        passForm.add(newPassField, pc);
        pc.gridx = 0; pc.gridy = 1;
        passForm.add(new JLabel("Confirm Password:"), pc);
        pc.gridx = 1;
        passForm.add(confirmPassField, pc);

        statusLabel.setForeground(Theme.DANGER);
        pc.gridx = 0; pc.gridy = 2; pc.gridwidth = 2;
        passForm.add(statusLabel, pc);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(tabs, BorderLayout.NORTH);
        center.add(passForm, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = Theme.secondaryButton("Cancel");
        JButton resetBtn = Theme.primaryButton("Reset Password");
        cancelBtn.addActionListener(e -> dispose());
        resetBtn.addActionListener(e -> handleReset());
        getRootPane().setDefaultButton(resetBtn);
        actions.add(cancelBtn);
        actions.add(resetBtn);

        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(owner);
    }

    private void handleReset() {
        String newPass = new String(newPassField.getPassword());
        String confirm = new String(confirmPassField.getPassword());
        if (newPass.length() < 4) {
            statusLabel.setText("New password must be at least 4 characters.");
            return;
        }
        if (!newPass.equals(confirm)) {
            statusLabel.setText("Passwords do not match.");
            confirmPassField.setText("");
            confirmPassField.requestFocusInWindow();
            return;
        }

        try {
            String tabTitle = tabs.getTitleAt(tabs.getSelectedIndex());
            if ("Security Question".equals(tabTitle)) {
                context.getAuthService().resetAdminPasswordWithAnswer(answerField.getText(), newPass);
            } else {
                context.getAuthService().resetAdminPasswordWithRecoveryCode(codeField.getText(), newPass);
            }
            passwordReset = true;
            Theme.showInfo(this, "Password Reset", "Administrator password has been reset successfully.");
            dispose();
        } catch (RuntimeException ex) {
            statusLabel.setText(ex.getMessage());
        }
    }

    public boolean isPasswordReset() {
        return passwordReset;
    }
}
