package bank.ui;

import bank.model.AccountType;
import bank.model.Branch;
import bank.model.Customer;
import bank.model.Money;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;

/** Open a new account for a customer. */
final class OpenAccountDialog extends JDialog {

    private final JComboBox<AccountType> type = new JComboBox<>(AccountType.values());
    private final JComboBox<Branch> branch = new JComboBox<>();
    private final JTextField deposit = new JTextField("0.00", 12);
    private final JCheckBox joint = new JCheckBox("Joint account");

    private final BankContext context;
    private final Customer customer;

    OpenAccountDialog(Component parent, BankContext context, Customer customer) {
        super(javax.swing.SwingUtilities.getWindowAncestor(parent), "Open account for " + customer.fullName(),
                ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.customer = customer;
        context.bank().branches().forEach(branch::addItem);
        add(Ui.form(new String[] {"Account type", "Branch", "Opening deposit", ""},
                new javax.swing.JComponent[] {type, branch, deposit, joint}), BorderLayout.CENTER);

        JButton open = new JButton("Open account");
        JButton cancel = new JButton("Cancel");
        open.addActionListener(e -> open());
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancel);
        buttons.add(open);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(open);
        pack();
        setLocationRelativeTo(parent);
    }

    private void open() {
        Branch selected = (Branch) branch.getSelectedItem();
        if (selected == null) {
            Ui.error(this, "Add a branch first.");
            return;
        }
        boolean ok = context.attempt(this, "Opened a " + type.getSelectedItem().toString().toLowerCase() + " for "
                + customer.fullName(), () -> context.bank().openAccount(customer.getId(),
                (AccountType) type.getSelectedItem(), selected.getSortCode(),
                Money.parse(deposit.getText()), joint.isSelected()));
        if (ok) {
            dispose();
        }
    }
}
