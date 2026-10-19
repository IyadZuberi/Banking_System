package bank.ui;

import bank.model.Account;
import bank.model.AccountType;
import bank.model.Customer;
import bank.security.Role;
import bank.service.Bank;
import bank.service.DemoData;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders the real screens to PNG files for the documentation.
 *
 * <p>Run after {@code mvn test-compile}: {@code java -cp target/classes:target/test-classes:<dependencies>
 * bank.ui.Screenshots docs/images}.
 */
public final class Screenshots {

    private Screenshots() {
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "docs/images");
        out.mkdirs();
        Theme.install();
        SwingUtilities.invokeAndWait(() -> {
            try {
                render(out);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        System.exit(0);
    }

    private static void render(File out) throws Exception {
        Bank bank = new Bank("Demo Bank");
        DemoData.populate(bank);
        BankContext context = new BankContext(bank, "admin", Role.ADMIN, () -> { });
        MainFrame frame = new MainFrame(context, "~/.banking-system");
        frame.setSize(1040, 640);
        frame.pack();
        frame.setSize(1040, 640);

        JTabbedPane tabs = find(frame, JTabbedPane.class).get(0);
        String[] names = {"dashboard", "customers", "accounts", "standing-orders", "branches", "audit"};
        for (int i = 0; i < names.length; i++) {
            tabs.setSelectedIndex(i);
            if (names[i].equals("accounts")) {
                JTable table = find((Container) tabs.getSelectedComponent(), JTable.class).get(0);
                table.setRowSelectionInterval(0, 0);
            }
            frame.validate();
            save(frame.getRootPane(), new File(out, names[i] + ".png"));
        }

        Customer amelia = bank.searchCustomers("Hart").get(0);
        JDialog open = new OpenAccountDialog(frame, context, amelia);
        open.pack();
        save(open.getRootPane(), new File(out, "open-account.png"));

        JDialog edit = new CustomerDialog(frame, context, amelia);
        edit.pack();
        save(edit.getRootPane(), new File(out, "edit-customer.png"));

        Account current = amelia.accounts().stream().filter(a -> a.type() == AccountType.CURRENT).findFirst()
                .orElseThrow();
        System.out.println("Rendered screens for " + current);
    }

    private static void save(JComponent component, File file) throws Exception {
        component.setSize(component.getPreferredSize().width > 0 && component.getWidth() == 0
                ? component.getPreferredSize() : component.getSize());
        component.doLayout();
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        component.paint(g);
        g.dispose();
        ImageIO.write(image, "png", file);
    }

    private static <T extends Component> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            }
            if (child instanceof Container container) {
                found.addAll(find(container, type));
            }
        }
        return found;
    }
}
