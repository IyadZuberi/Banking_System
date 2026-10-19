package bank.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Color;
import java.math.BigDecimal;
import bank.model.Money;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Small shared helpers for building the screens. */
public final class Ui {

    private Ui() {
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Cannot do that", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Banking System", JOptionPane.INFORMATION_MESSAGE);
    }

    /** A single-selection table with right-aligned columns where requested. */
    public static JTable table(RowTableModel<?> model, int... rightAlignedColumns) {
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(24);
        table.setFillsViewportHeight(true);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int column : rightAlignedColumns) {
            table.getColumnModel().getColumn(column).setCellRenderer(right);
        }
        return table;
    }

    /** Shows the given columns as pounds, right-aligned, with overdrawn amounts in red. Sorting stays numeric. */
    public static void money(JTable table, int... columns) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int column) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(t, value, selected, focus, row, column);
                label.setHorizontalAlignment(SwingConstants.RIGHT);
                if (value instanceof BigDecimal amount) {
                    label.setText(Money.format(amount));
                    label.setForeground(selected ? t.getSelectionForeground()
                            : amount.signum() < 0 ? new Color(0xB00020) : t.getForeground());
                }
                return label;
            }
        };
        for (int column : columns) {
            table.getColumnModel().getColumn(column).setCellRenderer(renderer);
        }
    }

    public static JScrollPane scroll(JTable table, int width, int height) {
        JScrollPane pane = new JScrollPane(table);
        pane.setPreferredSize(new Dimension(width, height));
        return pane;
    }

    /** Lays out label and field pairs in two columns. */
    public static JPanel form(String[] labels, JComponent[] fields) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < labels.length; i++) {
            c.gridx = 0;
            c.gridy = i;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            panel.add(new JLabel(labels[i]), c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            panel.add(fields[i], c);
        }
        return panel;
    }
}
