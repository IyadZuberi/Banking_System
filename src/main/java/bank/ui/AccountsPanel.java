package bank.ui;

import bank.model.Account;
import bank.model.AccountStatus;
import bank.model.CurrentAccount;
import bank.model.Customer;
import bank.model.Money;
import bank.model.Transaction;
import bank.model.TransactionType;
import bank.service.StatementExporter;
import bank.service.StatementFormatter;
import bank.ui.chart.LineChart;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Every account with its transactions and balance history, plus the actions a banker needs. */
final class AccountsPanel extends JPanel {

    /** One row in the account list: the account and who owns it. */
    private record Row(Customer owner, Account account) {
        @Override
        public String toString() {
            return account.getAccountNumber() + "  " + account.type().label() + "  (" + owner.fullName() + ")";
        }
    }

    private static final String ALL_TYPES = "All transactions";

    private final BankContext context;
    private final JTextField search = new JTextField(18);
    private final RowTableModel<Row> accountModel;
    private final JTable accountTable;
    private final RowTableModel<Transaction> transactionModel;
    private final JLabel heading = new JLabel("Select an account to see its transactions.");
    private final JComboBox<Object> typeFilter = new JComboBox<>();
    private final LineChart history = new LineChart(Theme.ACCENT);
    private final List<JButton> needsSelection = new ArrayList<>();

    AccountsPanel(BankContext context) {
        super(new BorderLayout(10, 10));
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        accountModel = new RowTableModel<>(
                new String[] {"Account no.", "Sort code", "Type", "Holder", "Status", "Opened", "Balance"},
                List.<Function<Row, Object>>of(
                        r -> r.account().getAccountNumber(),
                        r -> r.account().getSortCode(),
                        r -> r.account().type().label() + (r.account().isJoint() ? " (joint)" : ""),
                        r -> r.owner().fullName(),
                        r -> r.account().getStatus(),
                        r -> r.account().getOpenedOn(),
                        r -> r.account().getBalance()));
        accountTable = Ui.table(accountModel);
        Ui.money(accountTable, 6);
        accountTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showTransactions();
            }
        });

        transactionModel = new RowTableModel<>(
                new String[] {"Date", "Type", "Amount", "Balance", "Details"},
                List.<Function<Transaction, Object>>of(
                        Transaction::date,
                        t -> t.type().label(),
                        Transaction::signedAmount,
                        Transaction::balanceAfter,
                        Transaction::description));
        JTable transactionTable = Ui.table(transactionModel);
        Ui.money(transactionTable, 2, 3);
        transactionTable.setAutoCreateRowSorter(false);
        transactionTable.getColumnModel().getColumn(4).setPreferredWidth(220);

        typeFilter.addItem(ALL_TYPES);
        for (TransactionType type : TransactionType.values()) {
            typeFilter.addItem(type);
        }
        typeFilter.addActionListener(e -> showTransactions());

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search accounts:"));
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

        JPanel upper = new JPanel(new BorderLayout(4, 4));
        upper.add(top, BorderLayout.NORTH);
        upper.add(new JScrollPane(accountTable), BorderLayout.CENTER);

        JPanel filterRow = new JPanel(new BorderLayout(8, 0));
        filterRow.add(heading, BorderLayout.CENTER);
        filterRow.add(typeFilter, BorderLayout.EAST);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 13f));

        Card historyCard = new Card("Balance history", history);
        historyCard.setPreferredSize(new Dimension(340, 200));
        JPanel lower = new JPanel(new BorderLayout(8, 6));
        lower.add(filterRow, BorderLayout.NORTH);
        lower.add(new JScrollPane(transactionTable), BorderLayout.CENTER);
        lower.add(historyCard, BorderLayout.EAST);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, upper, lower);
        split.setResizeWeight(0.45);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(button("Deposit", this::deposit));
        buttons.add(button("Withdraw", this::withdraw));
        buttons.add(button("Transfer", this::transfer));
        buttons.add(button("Statement", this::showStatement));
        buttons.add(button("Export CSV", this::exportCsv));
        buttons.add(button("Freeze / unfreeze", this::toggleFreeze));
        buttons.add(button("Close account", this::closeAccount));
        buttons.add(button("Limits", this::limits));

        add(split, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);

        context.onChange(this::reload);
        reload();
    }

    private JButton button(String text, java.util.function.Consumer<Row> action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> {
            Row row = currentRow();
            if (row == null) {
                Ui.info(this, "Select an account first.");
            } else {
                action.accept(row);
            }
        });
        needsSelection.add(button);
        return button;
    }

    // ---------- Loading ----------

    private List<Row> allRows() {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        List<Row> rows = new ArrayList<>();
        for (Customer customer : context.bank().customers()) {
            for (Account account : customer.accounts()) {
                if (q.isEmpty() || account.getAccountNumber().contains(q)
                        || customer.fullName().toLowerCase(Locale.ROOT).contains(q)) {
                    rows.add(new Row(customer, account));
                }
            }
        }
        return rows;
    }

    private void reload() {
        Row before = currentRow();
        accountModel.setRows(allRows());
        if (before != null) {
            for (int i = 0; i < accountModel.getRowCount(); i++) {
                if (accountModel.rowAt(i).account().getAccountNumber().equals(before.account().getAccountNumber())) {
                    int view = accountTable.convertRowIndexToView(i);
                    accountTable.getSelectionModel().setSelectionInterval(view, view);
                    break;
                }
            }
        }
        showTransactions();
    }

    private Row currentRow() {
        int row = accountTable.getSelectedRow();
        return row < 0 ? null : accountModel.rowAt(accountTable.convertRowIndexToModel(row));
    }

    private void showTransactions() {
        Row row = currentRow();
        if (row == null) {
            heading.setText("Select an account to see its transactions.");
            transactionModel.setRows(List.of());
            history.setPoints(List.of(), List.of());
            return;
        }
        Account account = row.account();
        heading.setText(account.type().label() + " " + account.getAccountNumber() + " - " + row.owner().fullName()
                + "   Balance " + Money.format(account.getBalance())
                + (account.getStatus() == AccountStatus.ACTIVE ? "" : "   [" + account.getStatus() + "]"));

        List<LocalDate> dates = new ArrayList<>();
        List<BigDecimal> balances = new ArrayList<>();
        for (Transaction t : account.transactions()) {
            dates.add(t.date());
            balances.add(t.balanceAfter());
        }
        history.setPoints(dates, balances);

        Object filter = typeFilter.getSelectedItem();
        List<Transaction> shown = new ArrayList<>();
        for (Transaction t : account.transactions()) {
            if (!(filter instanceof TransactionType type) || t.type() == type) {
                shown.add(t);
            }
        }
        Collections.reverse(shown);
        transactionModel.setRows(shown);
    }

    // ---------- Actions ----------

    /** Asks for an amount, then calls the action. Bad input is reported, not thrown. */
    private void askAmount(String title, java.util.function.Consumer<BigDecimal> action) {
        String text = JOptionPane.showInputDialog(this, "Amount in pounds:", title, JOptionPane.PLAIN_MESSAGE);
        if (text == null) {
            return;
        }
        try {
            action.accept(Money.parse(text));
        } catch (NumberFormatException e) {
            Ui.error(this, "Please enter a valid amount, for example 25.50.");
        }
    }

    private void deposit(Row row) {
        askAmount("Deposit into " + row, amount -> context.attempt(this,
                "Deposited " + Money.format(amount) + " into " + row.account().getAccountNumber(),
                () -> context.bank().deposit(row.account().getAccountNumber(), amount)));
    }

    private void withdraw(Row row) {
        askAmount("Withdraw from " + row, amount -> context.attempt(this,
                "Withdrew " + Money.format(amount) + " from " + row.account().getAccountNumber(),
                () -> context.bank().withdraw(row.account().getAccountNumber(), amount)));
    }

    private void transfer(Row from) {
        List<Row> targets = new ArrayList<>();
        for (Customer customer : context.bank().customers()) {
            for (Account account : customer.accounts()) {
                if (!account.getAccountNumber().equals(from.account().getAccountNumber())
                        && account.getStatus() == AccountStatus.ACTIVE) {
                    targets.add(new Row(customer, account));
                }
            }
        }
        if (targets.isEmpty()) {
            Ui.info(this, "There is no other active account to transfer to.");
            return;
        }
        JComboBox<Row> to = new JComboBox<>(targets.toArray(new Row[0]));
        JTextField amount = new JTextField(10);
        JPanel form = Ui.form(new String[] {"From", "To", "Amount (£)"},
                new JComponent[] {new JLabel(from.toString()), to, amount});
        int choice = JOptionPane.showConfirmDialog(this, form, "Transfer", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        Row target = (Row) to.getSelectedItem();
        context.attempt(this, "Transferred " + amount.getText().trim() + " from "
                        + from.account().getAccountNumber() + " to " + target.account().getAccountNumber(),
                () -> context.bank().transfer(from.account().getAccountNumber(),
                        target.account().getAccountNumber(), Money.parse(amount.getText())));
    }

    private void toggleFreeze(Row row) {
        boolean freeze = row.account().getStatus() == AccountStatus.ACTIVE;
        String number = row.account().getAccountNumber();
        context.attempt(this, (freeze ? "Froze account " : "Unfroze account ") + number, () -> {
            if (freeze) {
                context.bank().freezeAccount(number);
            } else {
                context.bank().unfreezeAccount(number);
            }
        });
    }

    private void closeAccount(Row row) {
        if (BankContext.confirm(this, "Close account " + row.account().getAccountNumber()
                + "? This cannot be undone. The balance must be zero.")) {
            String number = row.account().getAccountNumber();
            context.attempt(this, "Closed account " + number, () -> context.bank().closeAccount(number));
        }
    }

    private void limits(Row row) {
        if (!(row.account() instanceof CurrentAccount current)) {
            Ui.info(this, "Limits can only be set on current accounts.");
            return;
        }
        if (!context.role().canManageBranches()) {
            Ui.info(this, "Only managers and administrators can change account limits.");
            return;
        }
        JTextField overdraft = new JTextField(current.getOverdraftLimit().toPlainString(), 10);
        JTextField daily = new JTextField(current.getDailyWithdrawalLimit().toPlainString(), 10);
        JPanel form = Ui.form(new String[] {"Overdraft limit (£)", "Daily cash limit (£)"},
                new JComponent[] {overdraft, daily});
        int choice = JOptionPane.showConfirmDialog(this, form, "Limits for " + current.getAccountNumber(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice == JOptionPane.OK_OPTION) {
            context.attempt(this, "Changed limits on account " + current.getAccountNumber(), () -> {
                context.bank().setOverdraftLimit(current.getAccountNumber(), Money.parse(overdraft.getText()));
                context.bank().setDailyWithdrawalLimit(current.getAccountNumber(), Money.parse(daily.getText()));
            });
        }
    }

    private void exportCsv(Row row) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("statement-" + row.account().getAccountNumber() + ".csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            Files.writeString(chooser.getSelectedFile().toPath(),
                    StatementExporter.toCsv(row.account(), row.account().transactions()), StandardCharsets.UTF_8);
            Ui.info(this, "Saved " + chooser.getSelectedFile().getName());
        } catch (IOException e) {
            Ui.error(this, "Could not save the file: " + e.getMessage());
        }
    }

    private void showStatement(Row row) {
        JTextArea text = new JTextArea(StatementFormatter.format(row.owner(), row.account()), 22, 80);
        text.setEditable(false);
        text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        text.setCaretPosition(0);
        JDialog dialog = new JDialog(javax.swing.SwingUtilities.getWindowAncestor(this),
                "Statement " + row.account().getAccountNumber(), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.add(new JScrollPane(text));
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }
}
