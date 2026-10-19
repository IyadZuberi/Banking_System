package bank.ui;

import bank.model.Address;
import bank.model.Branch;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Function;

/** Branches, identified by sort code. Managing them needs a manager or administrator. */
final class BranchesPanel extends JPanel {

    private final BankContext context;
    private final RowTableModel<Branch> model;
    private final JTable table;

    BranchesPanel(BankContext context) {
        super(new BorderLayout(8, 8));
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        model = new RowTableModel<>(
                new String[] {"Sort code", "Name", "Manager", "Opening hours", "Address"},
                List.<Function<Branch, Object>>of(
                        Branch::getSortCode,
                        Branch::getName,
                        Branch::getManager,
                        Branch::getOpeningHours,
                        b -> b.getAddress().oneLine()));
        table = Ui.table(model);
        table.getColumnModel().getColumn(4).setPreferredWidth(300);

        JButton add = new JButton("Add branch");
        JButton edit = new JButton("Edit");
        JButton remove = new JButton("Remove");
        add.addActionListener(e -> edit(null));
        edit.addActionListener(e -> {
            Branch branch = selected();
            if (branch != null) {
                edit(branch);
            }
        });
        remove.addActionListener(e -> {
            Branch branch = selected();
            if (branch != null && BankContext.confirm(this, "Remove the " + branch.getName() + " branch?")) {
                context.attempt(this, "Removed branch " + branch.getName(), () -> context.bank().removeBranch(branch.getSortCode()));
            }
        });
        boolean allowed = context.role().canManageBranches();
        for (JButton button : new JButton[] {add, edit, remove}) {
            button.setEnabled(allowed);
            button.setToolTipText(allowed ? null : "Managers and administrators only");
        }

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(add);
        buttons.add(edit);
        buttons.add(remove);
        add(Ui.scroll(table, 900, 360), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);

        context.onChange(this::reload);
        reload();
    }

    private void reload() {
        model.setRows(context.bank().branches());
    }

    private Branch selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "Select a branch first.");
            return null;
        }
        return model.rowAt(table.convertRowIndexToModel(row));
    }

    private void edit(Branch existing) {
        JTextField sortCode = new JTextField(existing == null ? "" : existing.getSortCode(), 16);
        JTextField name = new JTextField(existing == null ? "" : existing.getName(), 16);
        JTextField manager = new JTextField(existing == null ? "" : existing.getManager(), 16);
        JTextField hours = new JTextField(existing == null ? "Mon-Fri 9:00-17:00" : existing.getOpeningHours(), 16);
        Address a = existing == null ? Address.empty() : existing.getAddress();
        JTextField line1 = new JTextField(a.line1(), 16);
        JTextField town = new JTextField(a.town(), 16);
        JTextField postCode = new JTextField(a.postCode(), 16);
        sortCode.setEnabled(existing == null);
        JPanel form = Ui.form(
                new String[] {"Sort code (12-34-56)", "Name", "Manager", "Opening hours", "Address line", "Town",
                    "Post code"},
                new javax.swing.JComponent[] {sortCode, name, manager, hours, line1, town, postCode});
        int choice = JOptionPane.showConfirmDialog(this, form, existing == null ? "Add branch" : "Edit branch",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        Address address = new Address(line1.getText().trim(), "", town.getText().trim(),
                postCode.getText().trim(), a.country().isEmpty() ? "UK" : a.country());
        context.attempt(this, (existing == null ? "Added branch " : "Updated branch ") + name.getText().trim(), () -> {
            if (existing == null) {
                context.bank().addBranch(sortCode.getText(), name.getText(), manager.getText(), hours.getText(),
                        address);
            } else {
                existing.update(name.getText(), manager.getText(), hours.getText(), address);
            }
        });
    }
}
