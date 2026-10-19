package bank.ui;

import bank.model.BankException;
import bank.security.AppUser;
import bank.security.Role;
import bank.security.UserDirectory;

import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Component;
import java.util.Arrays;
import java.util.Optional;

/** Sign-in and first-run account creation. */
public final class AuthDialogs {

    private AuthDialogs() {
    }

    /** Asks for a username and password until they are right, or the user cancels. */
    public static Optional<AppUser> signIn(Component parent, UserDirectory users) {
        JTextField username = new JTextField(16);
        JPasswordField password = new JPasswordField(16);
        while (true) {
            var form = Ui.form(new String[] {"Username", "Password"}, new javax.swing.JComponent[] {username, password});
            int choice = JOptionPane.showConfirmDialog(parent, form, "Sign in", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return Optional.empty();
            }
            char[] typed = password.getPassword();
            Optional<AppUser> user = users.authenticate(username.getText(), typed);
            Arrays.fill(typed, '\0');
            password.setText("");
            if (user.isPresent()) {
                return user;
            }
            Ui.error(parent, "The username or password is wrong.");
        }
    }

    /** First run: there are no staff logins yet, so create the administrator. Returns true when done. */
    public static boolean createFirstAdministrator(Component parent, UserDirectory users) {
        JTextField username = new JTextField("admin", 16);
        JPasswordField password = new JPasswordField(16);
        JPasswordField confirm = new JPasswordField(16);
        while (true) {
            var form = Ui.form(new String[] {"Administrator username", "Password (8+ characters)", "Repeat password"},
                    new javax.swing.JComponent[] {username, password, confirm});
            int choice = JOptionPane.showConfirmDialog(parent, form, "Create the administrator account",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return false;
            }
            char[] first = password.getPassword();
            char[] second = confirm.getPassword();
            try {
                if (!Arrays.equals(first, second)) {
                    Ui.error(parent, "The two passwords do not match.");
                    continue;
                }
                users.create(username.getText(), first, Role.ADMIN);
                return true;
            } catch (BankException e) {
                Ui.error(parent, e.getMessage());
            } finally {
                Arrays.fill(first, '\0');
                Arrays.fill(second, '\0');
            }
        }
    }
}
