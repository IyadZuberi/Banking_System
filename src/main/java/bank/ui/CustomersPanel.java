package bank.ui;

import bank.model.Customer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Function;

/** Search, add, edit and remove customers, and open accounts for them. */
final class CustomersPanel extends JPanel {

    private final BankContext context;
    private final JTextField search = new JTextField(24);
    private final RowTableModel<Customer> model;
    private final JTable table;

    CustomersPanel(BankContext context) {
        super(new BorderLayout(8, 8));
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        model = new RowTableModel<>(
                new String[] {"ID", "Name", "Date of birth", "Town", "Accounts", "Total balance"},
                List.<Function<Customer, Object>>of(
                        Customer::getId,
                        Customer::fullName,
                        Customer::getDateOfBirth,
                        c -> c.getAddress().town(),
                        c -> c.accounts().size(),
                        Customer::totalBalance));
        table = Ui.table(model, 4);
        Ui.money(table, 5);
        table.getColumnModel().getColumn(1).setPreferredWidth(200);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search customers:"));
        top.add(search);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                reload();
            }
        });

        JButton add = new JButton("Add customer");
        JButton edit = new JButton("Edit");
        JButton remove = new JButton("Remove");
        JButton openAccount = new JButton("Open account");
        add.addActionListener(e -> new CustomerDialog(this, context, null).setVisible(true));
        edit.addActionListener(e -> selected(c -> new CustomerDialog(this, context, c).setVisible(true)));
        openAccount.addActionListener(e -> selected(c -> new OpenAccountDialog(this, context, c).setVisible(true)));
        remove.addActionListener(e -> selected(this::remove));
        remove.setEnabled(context.role().canRemoveCustomers());
        remove.setToolTipText(context.role().canRemoveCustomers() ? null : "Managers and administrators only");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(add);
        buttons.add(edit);
        buttons.add(openAccount);
        buttons.add(remove);

        add(top, BorderLayout.NORTH);
        add(Ui.scroll(table, 900, 360), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);

        context.onChange(this::reload);
        reload();
    }

    private void reload() {
        model.setRows(context.bank().searchCustomers(search.getText()));
    }

    private void selected(java.util.function.Consumer<Customer> action) {
        int row = table.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "Select a customer first.");
            return;
        }
        action.accept(model.rowAt(table.convertRowIndexToModel(row)));
    }

    private void remove(Customer customer) {
        if (BankContext.confirm(this, "Remove " + customer.fullName() + " and all their (empty) accounts?")) {
            context.attempt(this, "Removed customer " + customer.fullName(), () -> context.bank().removeCustomer(customer.getId()));
        }
    }
}
