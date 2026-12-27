package com.textilebilling.ui;

import com.textilebilling.model.CatalogItem;
import com.textilebilling.service.AppContext;
import com.textilebilling.util.ValidationUtils;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Fallback search modal allowing cashiers to locate products by name, category, size, colour, or barcode.
 */
public class BarcodeSearchDialog extends JDialog {
    private final AppContext context;
    private final JTextField searchField = new JTextField(28);
    private final DefaultTableModel model;
    private final JTable table;
    private List<CatalogItem> currentResults = new ArrayList<>();
    private CatalogItem selectedItem;

    public BarcodeSearchDialog(Window owner, AppContext context) {
        super(owner, "Find Product by Name / Barcode", ModalityType.APPLICATION_MODAL);
        this.context = context;
        setSize(760, 440);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Theme.CARD_BG);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        top.add(new JLabel("Search:"), BorderLayout.WEST);
        top.add(searchField, BorderLayout.CENTER);
        JLabel hint = new JLabel("Enter / Double-click to add");
        hint.setForeground(Theme.TEXT_SECONDARY);
        top.add(hint, BorderLayout.EAST);

        String[] cols = {"Barcode", "Product", "Category", "Size / Colour", "Price", "Stock"};
        model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(4).setCellRenderer(Theme.rightAlignedRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(Theme.centerAlignedRenderer());

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refresh();
            }
        });

        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DOWN && model.getRowCount() > 0) {
                    table.requestFocusInWindow();
                    table.setRowSelectionInterval(0, 0);
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER && model.getRowCount() > 0) {
                    table.setRowSelectionInterval(0, 0);
                    chooseSelected();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    dispose();
                }
            }
        });

        table.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    chooseSelected();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    dispose();
                }
            }
        });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    chooseSelected();
                }
            }
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = Theme.secondaryButton("Cancel");
        JButton addBtn = Theme.primaryButton("Add to Bill");
        cancelBtn.addActionListener(e -> dispose());
        addBtn.addActionListener(e -> chooseSelected());
        actions.add(cancelBtn);
        actions.add(addBtn);

        root.add(top, BorderLayout.NORTH);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        refresh();
        searchField.requestFocusInWindow();
    }

    private void refresh() {
        String cur = context.getSettingsService().getSettings().getCurrencySymbol();
        currentResults = context.getBarcodeService().searchFallback(searchField.getText());
        model.setRowCount(0);
        for (CatalogItem item : currentResults) {
            model.addRow(new Object[]{
                    item.getVariant().getBarcode(),
                    item.getProduct().getName(),
                    item.getProduct().getCategory(),
                    item.getVariantDescription(),
                    ValidationUtils.formatMoney(item.getVariant().getSellingPrice(), cur),
                    item.getVariant().getQuantityOnHand()
            });
        }
    }

    private void chooseSelected() {
        int row = table.getSelectedRow();
        if (row >= 0 && row < currentResults.size()) {
            selectedItem = currentResults.get(row);
            dispose();
        }
    }

    public CatalogItem getSelectedItem() {
        return selectedItem;
    }
}
