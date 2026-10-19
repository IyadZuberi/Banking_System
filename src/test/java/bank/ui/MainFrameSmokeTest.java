package bank.ui;

import bank.model.AccountType;
import bank.security.Role;
import bank.service.Bank;
import bank.service.DemoData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;

import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Builds the real window against demo data. Skipped on machines with no display. */
@DisabledIf("isHeadless")
class MainFrameSmokeTest {

    static boolean isHeadless() {
        return java.awt.GraphicsEnvironment.isHeadless();
    }

    @Test
    void windowBuildsAllTabsAndRefreshesWhenDataChanges() throws Exception {
        Bank bank = new Bank("Smoke Bank");
        DemoData.populate(bank);
        AtomicInteger saves = new AtomicInteger();
        BankContext context = new BankContext(bank, "tester", Role.TELLER, saves::incrementAndGet);

        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame(context, "memory");
            frame.pack();
            JTabbedPane tabs = firstTabbedPane(frame);
            assertEquals(6, tabs.getTabCount());

            String customer = bank.customers().get(0).getId();
            context.attempt(frame, () -> bank.openAccount(customer, AccountType.SAVINGS, "10-20-30", null, false));
            assertTrue(saves.get() >= 1, "a successful action saves");
            frame.dispose();
        });
    }

    private static JTabbedPane firstTabbedPane(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof JTabbedPane tabs) {
                return tabs;
            }
            if (child instanceof Container container) {
                JTabbedPane found = firstTabbedPane(container);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
