package com.textilebilling.ui;

import com.textilebilling.model.Bill;
import com.textilebilling.model.InvoiceFormat;
import com.textilebilling.model.PaymentMethod;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.ReportService.SalesSummaryRow;
import com.textilebilling.service.ReportService.SoldItemRow;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Sales history, invoice search/reprinting, daily/weekly/monthly summaries, and sold-item reports.
 */
public class ReportsPanel extends JPanel {
    private final AppContext context;

    private final JTextField searchField = new JTextField(16);
    private final JTextField fromDateField = new JTextField(10);
    private final JTextField toDateField = new JTextField(10);
    private final JComboBox<String> periodBox = new JComboBox<>(new String[]{"Daily", "Weekly", "Monthly"});

    private final DefaultTableModel billsModel;
    private final JTable billsTable;
    private List<Bill> currentBills = new ArrayList<>();

    private final DefaultTableModel summaryModel;
    private final JLabel paymentBreakdownLabel = new JLabel(" ");
    private final DefaultTableModel soldItemsModel;

    public ReportsPanel(AppContext context) {
        this.context = context;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.APP_BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        add(Theme.pageHeader("Sales History & Reports",
                "Search past invoices, reprint bills, and analyze daily, weekly, and monthly sales", null),
                BorderLayout.NORTH);

        // Shared filter bar
        JPanel filterBar = Theme.card();
        filterBar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        fromDateField.setText(LocalDate.now().minusDays(30).toString());
        toDateField.setText(LocalDate.now().toString());
        JButton applyBtn = Theme.primaryButton("Apply Filter");
        JButton todayBtn = Theme.secondaryButton("Today");
        JButton monthBtn = Theme.secondaryButton("Last 30 Days");
        JButton allBtn = Theme.secondaryButton("All Time");

        applyBtn.addActionListener(e -> refreshData());
        todayBtn.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            fromDateField.setText(today.toString());
            toDateField.setText(today.toString());
            refreshData();
        });
        monthBtn.addActionListener(e -> {
            fromDateField.setText(LocalDate.now().minusDays(30).toString());
            toDateField.setText(LocalDate.now().toString());
            refreshData();
        });
        allBtn.addActionListener(e -> {
            fromDateField.setText("");
            toDateField.setText("");
            searchField.setText("");
            refreshData();
        });

        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("From (YYYY-MM-DD):"));
        filterBar.add(fromDateField);
        filterBar.add(new JLabel("To:"));
        filterBar.add(toDateField);
        filterBar.add(applyBtn);
        filterBar.add(todayBtn);
        filterBar.add(monthBtn);
        filterBar.add(allBtn);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BOLD);

        // Tab 1: Sales History
        JPanel historyCard = Theme.card();
        historyCard.setLayout(new BorderLayout(0, 10));
        billsModel = new DefaultTableModel(
                new String[]{"Invoice #", "Date / Time", "Customer", "Place of Supply", "Items", "Payment", "Discount", "CGST+SGST", "IGST", "Grand Total"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        billsTable = new JTable(billsModel);
        Theme.styleTable(billsTable);
        billsTable.getColumnModel().getColumn(4).setCellRenderer(Theme.centerAlignedRenderer());
        billsTable.getColumnModel().getColumn(6).setCellRenderer(Theme.rightAlignedRenderer());
        billsTable.getColumnModel().getColumn(7).setCellRenderer(Theme.rightAlignedRenderer());
        billsTable.getColumnModel().getColumn(8).setCellRenderer(Theme.rightAlignedRenderer());
        billsTable.getColumnModel().getColumn(9).setCellRenderer(Theme.rightAlignedRenderer());
        billsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    viewSelectedBill();
                }
            }
        });

        JPanel billActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        billActions.setOpaque(false);
        JButton previewBtn = Theme.primaryButton("View / Reprint");
        JButton openPdfBtn = Theme.secondaryButton("Open A4 PDF");
        JButton thermalBtn = Theme.secondaryButton("Thermal Reprint");
        previewBtn.addActionListener(e -> viewSelectedBill());
        openPdfBtn.addActionListener(e -> openSelectedPdf());
        thermalBtn.addActionListener(e -> printSelectedThermal());
        billActions.add(previewBtn);
        billActions.add(openPdfBtn);
        billActions.add(thermalBtn);

        historyCard.add(new JScrollPane(billsTable), BorderLayout.CENTER);
        historyCard.add(billActions, BorderLayout.SOUTH);

        // Tab 2: Period Summaries
        JPanel summaryCard = Theme.card();
        summaryCard.setLayout(new BorderLayout(0, 10));
        JPanel sumTop = new JPanel(new BorderLayout());
        sumTop.setOpaque(false);
        JPanel pSel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pSel.setOpaque(false);
        pSel.add(new JLabel("Group by:"));
        pSel.add(periodBox);
        periodBox.addActionListener(e -> refreshData());
        sumTop.add(pSel, BorderLayout.WEST);
        paymentBreakdownLabel.setFont(Theme.FONT_BOLD);
        paymentBreakdownLabel.setForeground(Theme.PRIMARY);
        sumTop.add(paymentBreakdownLabel, BorderLayout.EAST);

        summaryModel = new DefaultTableModel(
                new String[]{"Period", "Bills", "Items Sold", "Discounts", "CGST", "SGST", "IGST", "Total Tax", "Net Sales"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable summaryTable = new JTable(summaryModel);
        Theme.styleTable(summaryTable);
        summaryTable.getColumnModel().getColumn(1).setCellRenderer(Theme.centerAlignedRenderer());
        summaryTable.getColumnModel().getColumn(2).setCellRenderer(Theme.centerAlignedRenderer());
        summaryTable.getColumnModel().getColumn(3).setCellRenderer(Theme.rightAlignedRenderer());
        summaryTable.getColumnModel().getColumn(4).setCellRenderer(Theme.rightAlignedRenderer());
        summaryTable.getColumnModel().getColumn(5).setCellRenderer(Theme.rightAlignedRenderer());
        summaryTable.getColumnModel().getColumn(6).setCellRenderer(Theme.rightAlignedRenderer());
        summaryTable.getColumnModel().getColumn(7).setCellRenderer(Theme.rightAlignedRenderer());
        summaryTable.getColumnModel().getColumn(8).setCellRenderer(Theme.rightAlignedRenderer());

        summaryCard.add(sumTop, BorderLayout.NORTH);
        summaryCard.add(new JScrollPane(summaryTable), BorderLayout.CENTER);

        // Tab 3: Sold Items
        JPanel soldCard = Theme.card();
        soldCard.setLayout(new BorderLayout(0, 10));
        soldItemsModel = new DefaultTableModel(
                new String[]{"Product", "Size / Colour", "Barcode", "Qty Sold", "Sales Value"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable soldTable = new JTable(soldItemsModel);
        Theme.styleTable(soldTable);
        soldTable.getColumnModel().getColumn(3).setCellRenderer(Theme.centerAlignedRenderer());
        soldTable.getColumnModel().getColumn(4).setCellRenderer(Theme.rightAlignedRenderer());
        soldCard.add(new JScrollPane(soldTable), BorderLayout.CENTER);

        tabs.addTab("Sales History", historyCard);
        tabs.addTab("Sales Summaries", summaryCard);
        tabs.addTab("Sold Items", soldCard);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(filterBar, BorderLayout.NORTH);
        center.add(tabs, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        refreshData();
    }

    public void refreshData() {
        try {
            LocalDate from = parseOptionalDate(fromDateField.getText(), "From Date");
            LocalDate to = parseOptionalDate(toDateField.getText(), "To Date");
            String cur = context.getSettingsService().getSettings().getCurrencySymbol();

            currentBills = context.getBillingService().searchBills(searchField.getText(), from, to);
            billsModel.setRowCount(0);
            for (Bill b : currentBills) {
                BigDecimal disc = b.getLineDiscountTotal().add(b.getBillDiscountAmount());
                BigDecimal cgstSgst = b.getCgstTotal().add(b.getSgstTotal());
                billsModel.addRow(new Object[]{
                        b.getInvoiceNumber(),
                        b.getTimestamp() != null ? ValidationUtils.DATE_TIME_FMT.format(b.getTimestamp()) : "-",
                        ValidationUtils.isBlank(b.getCustomerName()) ? "Walk-in" : b.getCustomerName(),
                        ValidationUtils.isBlank(b.getPlaceOfSupply()) ? "-" : b.getPlaceOfSupply(),
                        b.getTotalQuantity(),
                        b.getPaymentMethod().getDisplayName(),
                        ValidationUtils.formatPlainMoney(disc),
                        ValidationUtils.formatPlainMoney(cgstSgst),
                        ValidationUtils.formatPlainMoney(b.getIgstTotal()),
                        ValidationUtils.formatMoney(b.getGrandTotal(), cur)
                });
            }

            List<SalesSummaryRow> rows = switch (periodBox.getSelectedIndex()) {
                case 1 -> context.getReportService().getWeeklySummary(from, to);
                case 2 -> context.getReportService().getMonthlySummary(from, to);
                default -> context.getReportService().getDailySummary(from, to);
            };
            summaryModel.setRowCount(0);
            for (SalesSummaryRow r : rows) {
                summaryModel.addRow(new Object[]{
                        r.periodLabel,
                        r.billCount,
                        r.itemsSold,
                        ValidationUtils.formatPlainMoney(r.discountTotal),
                        ValidationUtils.formatPlainMoney(r.cgstTotal),
                        ValidationUtils.formatPlainMoney(r.sgstTotal),
                        ValidationUtils.formatPlainMoney(r.igstTotal),
                        ValidationUtils.formatPlainMoney(r.taxTotal),
                        ValidationUtils.formatMoney(r.netSales, cur)
                });
            }

            Map<PaymentMethod, BigDecimal> breakdown = context.getReportService().getPaymentBreakdown(from, to);
            StringBuilder sb = new StringBuilder("Payments: ");
            if (breakdown.isEmpty()) {
                sb.append("None");
            } else {
                boolean first = true;
                for (Map.Entry<PaymentMethod, BigDecimal> entry : breakdown.entrySet()) {
                    if (!first) {
                        sb.append("  |  ");
                    }
                    sb.append(entry.getKey().getDisplayName()).append(": ")
                            .append(ValidationUtils.formatMoney(entry.getValue(), cur));
                    first = false;
                }
            }
            paymentBreakdownLabel.setText(sb.toString());

            soldItemsModel.setRowCount(0);
            for (SoldItemRow sr : context.getReportService().getSoldItemsSummary(from, to)) {
                soldItemsModel.addRow(new Object[]{
                        sr.productName,
                        sr.variantDesc,
                        sr.barcode,
                        sr.quantitySold,
                        ValidationUtils.formatMoney(sr.totalAmount, cur)
                });
            }
        } catch (IllegalArgumentException ex) {
            Theme.showError(this, "Invalid Date Filter", ex.getMessage());
        }
    }

    private Bill getSelectedBill() {
        int row = billsTable.getSelectedRow();
        if (row < 0 || row >= currentBills.size()) {
            Theme.showInfo(this, "Select Bill", "Select a bill row first.");
            return null;
        }
        return currentBills.get(row);
    }

    private void viewSelectedBill() {
        Bill bill = getSelectedBill();
        if (bill != null) {
            new InvoicePreviewDialog(SwingUtilities.getWindowAncestor(this), context, bill,
                    "Invoice " + bill.getInvoiceNumber()).setVisible(true);
        }
    }

    private void openSelectedPdf() {
        Bill bill = getSelectedBill();
        if (bill == null) {
            return;
        }
        try {
            var pdf = context.getBillingService().regenerateInvoicePdf(bill, InvoiceFormat.A4_PDF);
            context.getReceiptPrinter().openFile(pdf);
        } catch (RuntimeException ex) {
            Theme.showError(this, "Open PDF Failed", ex.getMessage());
        }
    }

    private void printSelectedThermal() {
        Bill bill = getSelectedBill();
        if (bill == null) {
            return;
        }
        try {
            var settings = context.getSettingsService().getSettings();
            InvoiceFormat fmt = settings.getDefaultInvoiceFormat() == InvoiceFormat.THERMAL_58MM
                    ? InvoiceFormat.THERMAL_58MM : InvoiceFormat.THERMAL_80MM;
            context.getReceiptPrinter().printThermalText(bill, settings, fmt);
        } catch (RuntimeException ex) {
            Theme.showError(this, "Thermal Print Failed", ex.getMessage());
        }
    }

    private static LocalDate parseOptionalDate(String raw, String label) {
        String t = ValidationUtils.safeTrim(raw);
        if (t.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(t);
        } catch (Exception ex) {
            throw new IllegalArgumentException(label + " must be in YYYY-MM-DD format.");
        }
    }
}
