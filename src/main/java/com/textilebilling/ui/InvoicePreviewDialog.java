package com.textilebilling.ui;

import com.textilebilling.model.Bill;
import com.textilebilling.model.InvoiceFormat;
import com.textilebilling.model.ShopSettings;
import com.textilebilling.service.AppContext;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

/**
 * Displays a completed invoice summary with one-click Open PDF, Print A4, and Thermal Reprint options.
 */
public class InvoicePreviewDialog extends JDialog {
    public InvoicePreviewDialog(Window owner, AppContext context, Bill bill, String bannerMessage) {
        super(owner, "Invoice " + bill.getInvoiceNumber(), ModalityType.APPLICATION_MODAL);
        setSize(520, 620);
        setLocationRelativeTo(owner);

        ShopSettings settings = context.getSettingsService().getSettings();
        String receiptText = context.getInvoiceGenerator().buildThermalReceiptText(bill, settings, 48);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));

        JLabel banner = new JLabel(bannerMessage != null ? bannerMessage : "Invoice: " + bill.getInvoiceNumber());
        banner.setOpaque(true);
        banner.setBackground(Theme.SUCCESS_BG);
        banner.setForeground(Theme.SUCCESS_FG);
        banner.setFont(Theme.FONT_BOLD);
        banner.setBorder(new EmptyBorder(8, 12, 8, 12));

        JTextArea area = new JTextArea(receiptText);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setBorder(new EmptyBorder(10, 12, 10, 12));
        area.setCaretPosition(0);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);

        JButton openPdfBtn = Theme.secondaryButton("Open PDF");
        JButton printA4Btn = Theme.secondaryButton("Print A4");
        JButton printThermalBtn = Theme.secondaryButton("Print Thermal");
        JButton closeBtn = Theme.primaryButton("Done");

        openPdfBtn.addActionListener(e -> {
            try {
                Path pdf = ensurePdf(context, bill, settings.getDefaultInvoiceFormat());
                context.getReceiptPrinter().openFile(pdf);
            } catch (RuntimeException ex) {
                Theme.showError(this, "Open PDF Failed", ex.getMessage());
            }
        });

        printA4Btn.addActionListener(e -> {
            try {
                Path pdf = context.getBillingService().regenerateInvoicePdf(bill, InvoiceFormat.A4_PDF);
                context.getReceiptPrinter().printPdf(pdf, bill.getInvoiceNumber());
            } catch (RuntimeException ex) {
                Theme.showError(this, "Print Failed", ex.getMessage());
            }
        });

        printThermalBtn.addActionListener(e -> {
            try {
                InvoiceFormat fmt = settings.getDefaultInvoiceFormat() == InvoiceFormat.THERMAL_58MM
                        ? InvoiceFormat.THERMAL_58MM : InvoiceFormat.THERMAL_80MM;
                context.getReceiptPrinter().printThermalText(bill, settings, fmt);
            } catch (RuntimeException ex) {
                Theme.showError(this, "Thermal Print Failed", ex.getMessage());
            }
        });

        closeBtn.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(closeBtn);

        buttons.add(openPdfBtn);
        buttons.add(printA4Btn);
        buttons.add(printThermalBtn);
        buttons.add(closeBtn);

        root.add(banner, BorderLayout.NORTH);
        root.add(new JScrollPane(area), BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private static Path ensurePdf(AppContext context, Bill bill, InvoiceFormat fallbackFormat) {
        if (bill.getInvoicePdfPath() != null) {
            Path existing = Path.of(bill.getInvoicePdfPath());
            if (Files.exists(existing)) {
                return existing;
            }
        }
        return context.getBillingService().regenerateInvoicePdf(bill, fallbackFormat);
    }
}
