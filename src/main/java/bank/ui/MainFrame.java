package bank.ui;

import bank.service.DemoData;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** The main window: a header, then one tab per area of the bank. */
public final class MainFrame extends JFrame {

    public MainFrame(BankContext context, String dataLocation) {
        super(context.bank().getName());
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                context.changed();      // save on the way out
                dispose();
                System.exit(0);
            }
        });

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Dashboard", new DashboardPanel(context));
        tabs.addTab("Customers", new CustomersPanel(context));
        tabs.addTab("Accounts", new AccountsPanel(context));
        tabs.addTab("Standing orders", new StandingOrdersPanel(context));
        tabs.addTab("Branches", new BranchesPanel(context));
        tabs.addTab("Audit trail", new AuditPanel(context));

        JLabel status = new JLabel("Data: " + dataLocation);
        status.setForeground(Theme.MUTED);
        status.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));

        setJMenuBar(menu(context));
        add(header(context), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        setSize(1120, 700);
        setLocationRelativeTo(null);
    }

    private JPanel header(BankContext context) {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.ACCENT_DARK);
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel title = new JLabel(context.bank().getName());
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        JLabel user = new JLabel(context.username() + "  |  " + context.role());
        user.setForeground(new Color(0xD6DFFF));
        bar.add(title, BorderLayout.WEST);
        bar.add(user, BorderLayout.EAST);
        return bar;
    }

    private JMenuBar menu(BankContext context) {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem demo = new JMenuItem("Load demo data");
        demo.addActionListener(e -> {
            if (!context.bank().customers().isEmpty() || !context.bank().branches().isEmpty()) {
                Ui.info(this, "Demo data can only be loaded into an empty bank.");
                return;
            }
            context.attempt(this, "Loaded demo data", () -> DemoData.populate(context.bank()));
        });
        JMenuItem exit = new JMenuItem("Save and exit");
        exit.addActionListener(e -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING)));
        file.add(demo);
        file.addSeparator();
        file.add(exit);
        bar.add(file);

        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> Ui.info(this, "Banking System 1.0\nCurrent, ISA and savings accounts, "
                + "standing orders, statements and an audit trail."));
        help.add(about);
        bar.add(help);
        return bar;
    }
}
