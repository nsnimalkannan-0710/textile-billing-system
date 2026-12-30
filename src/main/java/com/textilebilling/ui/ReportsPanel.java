package com.textilebilling.ui;

import com.textilebilling.model.Bill;
import com.textilebilling.model.InvoiceFormat;
import com.textilebilling.model.PaymentMethod;
import com.textilebilling.service.AppContext;
import com.textilebilling.service.ReportService.ProfitDetailReport;
import com.textilebilling.service.ReportService.ProfitLineRow;
import com.textilebilling.service.ReportService.SalesSummaryRow;
import com.textilebilling.service.ReportService.SoldItemRow;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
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
import javax.swing.JSplitPane;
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

    // Daily Sales & Profit tab
    private final JLabel profitRangeLabel = new JLabel(" ");
    private final JLabel profitTotalSalesVal = new JLabel("Rs. 0.00");
    private final JLabel profitTaxableSalesVal = new JLabel("Rs. 0.00");
    private final JLabel profitCostVal = new JLabel("Rs. 0.00");
    private final JLabel profitAmountVal = new JLabel("Rs. 0.00");
    private final JLabel profitMarginVal = new JLabel("0.00%");
    private final JLabel profitBillsItemsVal = new JLabel("0 / 0");
    private final JLabel profitTaxDiscNote = new JLabel(" ");
    private final DefaultTableModel profitDailyModel;
    private final DefaultTableModel profitItemsModel;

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
        JButton yesterdayBtn = Theme.secondaryButton("Yesterday");
        JButton monthBtn = Theme.secondaryButton("Last 30 Days");
        JButton allBtn = Theme.secondaryButton("All Time");

        applyBtn.addActionListener(e -> refreshData());
        todayBtn.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            fromDateField.setText(today.toString());
            toDateField.setText(today.toString());
            refreshData();
        });
        yesterdayBtn.addActionListener(e -> {
            LocalDate y = LocalDate.now().minusDays(1);
            fromDateField.setText(y.toString());
            toDateField.setText(y.toString());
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
        filterBar.add(yesterdayBtn);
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
                new String[]{"Period", "Bills", "Items", "Discounts", "Sales (Excl. GST)", "Cost", "Profit", "Margin %", "CGST", "SGST", "IGST", "Total Tax", "Total Sales"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable summaryTable = new JTable(summaryModel);
        Theme.styleTable(summaryTable);
        summaryTable.getColumnModel().getColumn(1).setCellRenderer(Theme.centerAlignedRenderer());
        summaryTable.getColumnModel().getColumn(2).setCellRenderer(Theme.centerAlignedRenderer());
        for (int col = 3; col <= 12; col++) {
            summaryTable.getColumnModel().getColumn(col).setCellRenderer(Theme.rightAlignedRenderer());
        }

        summaryCard.add(sumTop, BorderLayout.NORTH);
        summaryCard.add(new JScrollPane(summaryTable), BorderLayout.CENTER);

        // Tab 3: Daily Sales & Profit (single day or multi-day range)
        JPanel profitCard = new JPanel(new BorderLayout(0, 10));
        profitCard.setOpaque(false);
        profitCard.setBorder(new EmptyBorder(8, 0, 0, 0));

        JPanel profitTop = new JPanel(new BorderLayout(0, 8));
        profitTop.setOpaque(false);
        profitRangeLabel.setFont(Theme.FONT_SECTION);
        profitRangeLabel.setForeground(Theme.TEXT_PRIMARY);
        profitTaxDiscNote.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12));
        profitTaxDiscNote.setForeground(Theme.TEXT_SECONDARY);

        JPanel profitHead = new JPanel(new BorderLayout());
        profitHead.setOpaque(false);
        profitHead.add(profitRangeLabel, BorderLayout.WEST);
        profitHead.add(profitTaxDiscNote, BorderLayout.EAST);

        JPanel profitKpis = new JPanel(new GridLayout(2, 3, 10, 8));
        profitKpis.setOpaque(false);
        profitKpis.add(Theme.kpiCard("TOTAL SALES", profitTotalSalesVal, "Incl. GST", Theme.INFO));
        profitKpis.add(Theme.kpiCard("TAXABLE SALES", profitTaxableSalesVal, "Excl. GST", Theme.PRIMARY));
        profitKpis.add(Theme.kpiCard("TOTAL COST", profitCostVal, "Cost price x qty", new java.awt.Color(100, 116, 139)));
        profitKpis.add(Theme.kpiCard("TOTAL PROFIT", profitAmountVal, "Taxable - Cost", new java.awt.Color(22, 163, 74)));
        profitKpis.add(Theme.kpiCard("MARGIN %", profitMarginVal, "Profit / Taxable", new java.awt.Color(79, 70, 229)));
        profitKpis.add(Theme.kpiCard("BILLS / ITEMS", profitBillsItemsVal, "Completed count", new java.awt.Color(217, 119, 6)));
        java.awt.Font kpiFont = new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 18);
        for (JLabel lbl : new JLabel[]{profitTotalSalesVal, profitTaxableSalesVal, profitCostVal,
                profitAmountVal, profitMarginVal, profitBillsItemsVal}) {
            lbl.setFont(kpiFont);
        }

        profitTop.add(profitHead, BorderLayout.NORTH);
        profitTop.add(profitKpis, BorderLayout.CENTER);

        profitDailyModel = new DefaultTableModel(
                new String[]{"Date", "Bills", "Items", "Discounts", "Sales (Excl. GST)", "Cost", "Profit", "Margin %", "Tax", "Total Sales"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable profitDailyTable = new JTable(profitDailyModel);
        Theme.styleTable(profitDailyTable);
        profitDailyTable.getColumnModel().getColumn(1).setCellRenderer(Theme.centerAlignedRenderer());
        profitDailyTable.getColumnModel().getColumn(2).setCellRenderer(Theme.centerAlignedRenderer());
        for (int col = 3; col <= 9; col++) {
            profitDailyTable.getColumnModel().getColumn(col).setCellRenderer(Theme.rightAlignedRenderer());
        }
        profitDailyTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = profitDailyTable.getSelectedRow();
                    if (row >= 0) {
                        String dateStr = String.valueOf(profitDailyModel.getValueAt(row, 0));
                        fromDateField.setText(dateStr);
                        toDateField.setText(dateStr);
                        refreshData();
                    }
                }
            }
        });

        JPanel dailyBreakCard = Theme.card();
        dailyBreakCard.setLayout(new BorderLayout(0, 6));
        JLabel dailyTitle = new JLabel("Day-by-Day Sales & Profit (double-click any date to drill into that day)");
        dailyTitle.setFont(Theme.FONT_SECTION);
        dailyBreakCard.add(dailyTitle, BorderLayout.NORTH);
        dailyBreakCard.add(new JScrollPane(profitDailyTable), BorderLayout.CENTER);

        profitItemsModel = new DefaultTableModel(
                new String[]{"Date / Time", "Invoice #", "Product", "Size / Colour", "Qty", "Cost / Unit", "Total Cost", "Price", "Disc", "Taxable", "GST", "Profit", "Margin %"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable profitItemsTable = new JTable(profitItemsModel);
        Theme.styleTable(profitItemsTable);
        profitItemsTable.getColumnModel().getColumn(4).setCellRenderer(Theme.centerAlignedRenderer());
        for (int col = 5; col <= 12; col++) {
            profitItemsTable.getColumnModel().getColumn(col).setCellRenderer(Theme.rightAlignedRenderer());
        }

        JPanel itemsBreakCard = Theme.card();
        itemsBreakCard.setLayout(new BorderLayout(0, 6));
        JLabel itemsTitle = new JLabel("Item-by-Item Profit Breakdown");
        itemsTitle.setFont(Theme.FONT_SECTION);
        itemsBreakCard.add(itemsTitle, BorderLayout.NORTH);
        itemsBreakCard.add(new JScrollPane(profitItemsTable), BorderLayout.CENTER);

        JSplitPane profitSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, dailyBreakCard, itemsBreakCard);
        profitSplit.setResizeWeight(0.36);
        profitSplit.setBorder(null);

        profitCard.add(profitTop, BorderLayout.NORTH);
        profitCard.add(profitSplit, BorderLayout.CENTER);

        // Tab 4: Sold Items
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

        tabs.addTab("Daily Sales & Profit", profitCard);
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
                        ValidationUtils.formatPlainMoney(r.taxableSales),
                        ValidationUtils.formatPlainMoney(r.totalCost),
                        ValidationUtils.formatPlainMoney(r.profit),
                        ValidationUtils.formatPlainMoney(r.marginPercent) + "%",
                        ValidationUtils.formatPlainMoney(r.cgstTotal),
                        ValidationUtils.formatPlainMoney(r.sgstTotal),
                        ValidationUtils.formatPlainMoney(r.igstTotal),
                        ValidationUtils.formatPlainMoney(r.taxTotal),
                        ValidationUtils.formatMoney(r.netSales, cur)
                });
            }

            // Daily Sales & Profit tab refresh
            ProfitDetailReport profit = context.getReportService().getProfitReport(from, to);
            String rangeDesc;
            if (from != null && to != null && from.equals(to)) {
                rangeDesc = "Sales & Profit for " + from;
            } else if (from != null && to != null) {
                rangeDesc = "Combined Sales & Profit: " + from + " to " + to
                        + " (" + profit.dailyBreakdown.size() + " active day(s))";
            } else if (from != null) {
                rangeDesc = "Sales & Profit from " + from;
            } else if (to != null) {
                rangeDesc = "Sales & Profit up to " + to;
            } else {
                rangeDesc = "Sales & Profit — All Time (" + profit.dailyBreakdown.size() + " active day(s))";
            }
            profitRangeLabel.setText(rangeDesc);
            profitTotalSalesVal.setText(ValidationUtils.formatMoney(profit.totalSales, cur));
            profitTaxableSalesVal.setText(ValidationUtils.formatMoney(profit.taxableSales, cur));
            profitCostVal.setText(ValidationUtils.formatMoney(profit.totalCost, cur));
            profitAmountVal.setText(ValidationUtils.formatMoney(profit.totalProfit, cur));
            profitAmountVal.setForeground(profit.totalProfit.compareTo(BigDecimal.ZERO) < 0
                    ? Theme.DANGER : new java.awt.Color(22, 101, 52));
            profitMarginVal.setText(ValidationUtils.formatPlainMoney(profit.marginPercent) + "%");
            profitBillsItemsVal.setText(profit.billCount + " / " + profit.itemsSold);

            String note = "Discounts: " + ValidationUtils.formatMoney(profit.discountTotal, cur)
                    + "  |  GST Tax: " + ValidationUtils.formatMoney(profit.taxTotal, cur)
                    + " (CGST " + ValidationUtils.formatPlainMoney(profit.cgstTotal)
                    + ", SGST " + ValidationUtils.formatPlainMoney(profit.sgstTotal)
                    + ", IGST " + ValidationUtils.formatPlainMoney(profit.igstTotal) + ")";
            if (profit.hasEstimatedCostItems) {
                note += "  |  * Some older bills used current cost price";
            }
            profitTaxDiscNote.setText(note);

            profitDailyModel.setRowCount(0);
            for (SalesSummaryRow r : profit.dailyBreakdown) {
                profitDailyModel.addRow(new Object[]{
                        r.periodLabel,
                        r.billCount,
                        r.itemsSold,
                        ValidationUtils.formatPlainMoney(r.discountTotal),
                        ValidationUtils.formatPlainMoney(r.taxableSales),
                        ValidationUtils.formatPlainMoney(r.totalCost),
                        ValidationUtils.formatPlainMoney(r.profit),
                        ValidationUtils.formatPlainMoney(r.marginPercent) + "%",
                        ValidationUtils.formatPlainMoney(r.taxTotal),
                        ValidationUtils.formatMoney(r.netSales, cur)
                });
            }

            profitItemsModel.setRowCount(0);
            for (ProfitLineRow pl : profit.lines) {
                String costStr = ValidationUtils.formatPlainMoney(pl.unitCost) + (pl.estimatedCost ? "*" : "");
                profitItemsModel.addRow(new Object[]{
                        pl.dateTimeLabel,
                        pl.invoiceNumber,
                        pl.productName,
                        pl.variantDesc,
                        pl.quantity,
                        costStr,
                        ValidationUtils.formatPlainMoney(pl.totalCost),
                        ValidationUtils.formatPlainMoney(pl.unitPrice),
                        ValidationUtils.formatPlainMoney(pl.discountAmount),
                        ValidationUtils.formatPlainMoney(pl.taxableAmount),
                        ValidationUtils.formatPlainMoney(pl.taxAmount),
                        ValidationUtils.formatPlainMoney(pl.profit),
                        ValidationUtils.formatPlainMoney(pl.marginPercent) + "%"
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
