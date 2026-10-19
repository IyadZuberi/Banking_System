package bank.ui;

import bank.model.Account;
import bank.model.AccountType;
import bank.model.AuditEntry;
import bank.model.Customer;
import bank.model.Money;
import bank.service.Bank;
import bank.ui.chart.BarChart;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** The home screen: key figures, holdings by account type, recent activity, and the end-of-day run. */
final class DashboardPanel extends JPanel {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd MMM HH:mm");

    private final BankContext context;
    private final JPanel cards = new JPanel(new java.awt.GridLayout(1, 4, 12, 0));
    private final BarChart chart = new BarChart();
    private final JPanel activity = new JPanel();

    DashboardPanel(BankContext context) {
        super(new BorderLayout(0, 12));
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        setBackground(Theme.BACKGROUND);
        cards.setOpaque(false);

        activity.setLayout(new BoxLayout(activity, BoxLayout.Y_AXIS));
        activity.setOpaque(false);

        JPanel middle = new JPanel(new GridBagLayout());
        middle.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.insets = new Insets(0, 0, 0, 12);
        c.gridx = 0;
        c.weightx = 0.55;
        middle.add(new Card("Holdings by account type", chart), c);
        c.gridx = 1;
        c.weightx = 0.45;
        c.insets = new Insets(0, 0, 0, 0);
        middle.add(new Card("Recent activity", activity), c);

        JButton endOfDay = new JButton("Run end-of-day processing");
        endOfDay.setToolTipText("Pays due standing orders, then posts interest and fees");
        endOfDay.setEnabled(context.role().canRunPeriodEnd());
        if (!context.role().canRunPeriodEnd()) {
            endOfDay.setToolTipText("Managers and administrators only");
        }
        endOfDay.addActionListener(e -> runEndOfDay());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.setOpaque(false);
        bottom.add(endOfDay);

        add(cards, BorderLayout.NORTH);
        add(middle, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        context.onChange(this::reload);
        reload();
    }

    private void runEndOfDay() {
        if (!BankContext.confirm(this, "Pay every standing order that is due, then post interest and fees?")) {
            return;
        }
        Bank.EndOfDay[] result = new Bank.EndOfDay[1];
        if (context.attempt(this, "Ran end-of-day processing", () -> result[0] = context.bank().endOfDay())) {
            Bank.EndOfDay r = result[0];
            Ui.info(this, "Standing orders paid: " + r.standingOrdersPaid() + "\nStanding orders missed: "
                    + r.standingOrdersMissed() + "\nInterest and fee entries posted: " + r.entriesPosted());
        }
    }

    private void reload() {
        Bank bank = context.bank();
        long activeOrders = bank.standingOrders().stream().filter(o -> o.isActive()).count();
        cards.removeAll();
        cards.add(Card.figure("Customers", String.valueOf(bank.customers().size()), Theme.ACCENT_DARK));
        cards.add(Card.figure("Accounts", String.valueOf(bank.accountCount()), Theme.ACCENT_DARK));
        cards.add(Card.figure("Total holdings", Money.format(bank.totalHoldings()), Theme.POSITIVE));
        cards.add(Card.figure("Standing orders", String.valueOf(activeOrders), Theme.ACCENT_DARK));
        cards.revalidate();
        cards.repaint();

        List<BarChart.Bar> bars = new ArrayList<>();
        Color[] colours = {Theme.ACCENT, new Color(0x16A085), new Color(0xE67E22)};
        for (AccountType type : AccountType.values()) {
            BigDecimal sum = Money.ZERO;
            for (Customer customer : bank.customers()) {
                for (Account account : customer.accounts()) {
                    if (account.type() == type) {
                        sum = sum.add(account.getBalance());
                    }
                }
            }
            bars.add(new BarChart.Bar(type.label(), sum, colours[type.ordinal()]));
        }
        chart.setBars(bars);

        activity.removeAll();
        List<AuditEntry> log = bank.auditLog();
        if (log.isEmpty()) {
            activity.add(muted("Nothing has happened yet."));
        }
        for (int i = log.size() - 1; i >= Math.max(0, log.size() - 8); i--) {
            AuditEntry entry = log.get(i);
            JLabel line = new JLabel("<html><b>" + entry.time().format(TIME) + "</b>  " + entry.user() + ": "
                    + escape(entry.action()) + "</html>");
            line.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
            activity.add(line);
        }
        activity.add(Box.createVerticalGlue());
        activity.revalidate();
        activity.repaint();
    }

    private static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Theme.MUTED);
        return label;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
