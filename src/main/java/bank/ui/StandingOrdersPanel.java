package bank.ui;

import bank.model.Account;
import bank.model.AccountStatus;
import bank.model.Customer;
import bank.model.Frequency;
import bank.model.Money;
import bank.model.StandingOrder;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Regular payments between accounts. */
final class StandingOrdersPanel extends JPanel {

    private final BankContext context;
    private final RowTableModel<StandingOrder> model;
    private final JTable table;

    StandingOrdersPanel(BankContext context) {
        super(new BorderLayout(10, 10));
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        model = new RowTableModel<>(
                new String[] {"No.", "From", "To", "Amount", "Frequency", "Next due", "Paid", "Missed", "Status",
                    "Reference"},
                List.<Function<StandingOrder, Object>>of(
                        StandingOrder::getId,
                        StandingOrder::getFromAccount,
                        StandingOrder::getToAccount,
                        StandingOrder::getAmount,
                        StandingOrder::getFrequency,
                        StandingOrder::getNextDue,
                        StandingOrder::getPaidCount,
                        StandingOrder::getMissedCount,
                        o -> !o.isActive() ? "Cancelled" : o.getLastFailure() == null ? "Active" : "Last payment missed",
                        StandingOrder::getReference));
        table = Ui.table(model, 0, 6, 7);
        Ui.money(table, 3);
        table.getColumnModel().getColumn(9).setPreferredWidth(180);

        JButton add = new JButton("New standing order");
        JButton cancel = new JButton("Cancel selected");
        add.addActionListener(e -> create());
        cancel.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                Ui.info(this, "Select a standing order first.");
                return;
            }
            StandingOrder order = model.rowAt(table.convertRowIndexToModel(row));
            context.attempt(this, "Cancelled standing order " + order.getId(),
                    () -> context.bank().cancelStandingOrder(order.getId()));
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(add);
        buttons.add(cancel);

        add(Ui.scroll(table, 900, 360), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        context.onChange(this::reload);
        reload();
    }

    private void reload() {
        model.setRows(context.bank().standingOrders());
    }

    private void create() {
        List<String> accounts = new ArrayList<>();
        for (Customer customer : context.bank().customers()) {
            for (Account account : customer.accounts()) {
                if (account.getStatus() == AccountStatus.ACTIVE) {
                    accounts.add(account.getAccountNumber() + "  " + account.type().label() + "  ("
                            + customer.fullName() + ")");
                }
            }
        }
        if (accounts.size() < 2) {
            Ui.info(this, "You need at least two active accounts to set up a standing order.");
            return;
        }
        JComboBox<String> from = new JComboBox<>(accounts.toArray(new String[0]));
        JComboBox<String> to = new JComboBox<>(accounts.toArray(new String[0]));
        to.setSelectedIndex(1);
        JTextField amount = new JTextField(10);
        JTextField reference = new JTextField(16);
        JComboBox<Frequency> frequency = new JComboBox<>(Frequency.values());
        JTextField firstDue = new JTextField(context.bank().today().plusDays(1).toString(), 10);
        JPanel form = Ui.form(new String[] {"Pay from", "Pay to", "Amount (£)", "Reference", "How often",
                "First payment (YYYY-MM-DD)"}, new JComponent[] {from, to, amount, reference, frequency, firstDue});
        int choice = JOptionPane.showConfirmDialog(this, form, "New standing order", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        String fromNumber = ((String) from.getSelectedItem()).substring(0, 8);
        String toNumber = ((String) to.getSelectedItem()).substring(0, 8);
        context.attempt(this, "Created a standing order from " + fromNumber + " to " + toNumber, () ->
                context.bank().addStandingOrder(fromNumber, toNumber, Money.parse(amount.getText()),
                        reference.getText(), (Frequency) frequency.getSelectedItem(),
                        LocalDate.parse(firstDue.getText().trim())));
    }
}
