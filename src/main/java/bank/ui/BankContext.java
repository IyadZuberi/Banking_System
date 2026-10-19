package bank.ui;

import bank.model.BankException;
import bank.security.Role;
import bank.service.Bank;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * What every screen needs: the bank, who is signed in, and a way to save and refresh after a change.
 */
public final class BankContext {

    private final Bank bank;
    private final Role role;
    private final String username;
    private final Runnable saver;
    private final List<Runnable> listeners = new ArrayList<>();

    public BankContext(Bank bank, String username, Role role, Runnable saver) {
        this.bank = bank;
        this.username = username;
        this.role = role;
        this.saver = saver;
    }

    public Bank bank() {
        return bank;
    }

    public Role role() {
        return role;
    }

    public String username() {
        return username;
    }

    /** Registers a screen to be refreshed whenever data changes. */
    public void onChange(Runnable listener) {
        listeners.add(listener);
    }

    /** Saves to disk and refreshes every screen. */
    public void changed() {
        saver.run();
        refresh();
    }

    public void refresh() {
        for (Runnable listener : listeners) {
            listener.run();
        }
    }

    /**
     * Runs a user action, turning business-rule and input errors into a friendly message instead of a crash.
     * Returns true if the action completed.
     */
    public boolean attempt(Component parent, Runnable action) {
        return attempt(parent, null, action);
    }

    /** As above, and on success records the given text in the audit trail under the signed-in user. */
    public boolean attempt(Component parent, String auditText, Runnable action) {
        try {
            action.run();
            if (auditText != null) {
                bank.audit(username, auditText);
            }
            changed();
            return true;
        } catch (BankException e) {
            Ui.error(parent, e.getMessage());
        } catch (NumberFormatException e) {
            Ui.error(parent, "Please enter a valid amount, for example 25.50.");
        } catch (DateTimeParseException e) {
            Ui.error(parent, "Please enter the date as YYYY-MM-DD, for example 1990-04-25.");
        } catch (RuntimeException e) {
            Ui.error(parent, "Something went wrong: " + e.getMessage());
        }
        return false;
    }

    /** Asks the user to confirm a risky action. */
    public static boolean confirm(Component parent, String question) {
        return JOptionPane.showConfirmDialog(parent, question, "Please confirm",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }
}
