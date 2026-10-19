package bank;

import bank.security.AppUser;
import bank.security.UserDirectory;
import bank.service.Bank;
import bank.store.JsonStore;
import bank.ui.AuthDialogs;
import bank.ui.BankContext;
import bank.ui.MainFrame;
import bank.ui.Theme;

import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Starts the Banking System.
 *
 * <p>Usage: {@code java -jar banking-system.jar [--data FOLDER]}. Data is kept in
 * {@code ~/.banking-system} unless a folder is given.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Path dataDir = Path.of(System.getProperty("user.home"), ".banking-system");
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--data")) {
                dataDir = Path.of(args[i + 1]);
            }
        }
        final Path folder = dataDir;
        SwingUtilities.invokeLater(() -> start(folder));
    }

    private static void start(Path folder) {
        Theme.install();

        JsonStore<Bank> bankStore = new JsonStore<>(folder.resolve("bank.json"), Bank.class);
        JsonStore<UserDirectory> userStore = new JsonStore<>(folder.resolve("users.json"), UserDirectory.class);
        Bank bank = bankStore.load().orElseGet(() -> new Bank("Demo Bank"));
        UserDirectory users = userStore.load().orElseGet(UserDirectory::new);

        if (users.isEmpty()) {
            if (!AuthDialogs.createFirstAdministrator(null, users)) {
                return;
            }
            userStore.save(users);
        }
        Optional<AppUser> user = AuthDialogs.signIn(null, users);
        if (user.isEmpty()) {
            return;
        }

        BankContext context = new BankContext(bank, user.get().getUsername(), user.get().getRole(),
                () -> bankStore.save(bank));
        new MainFrame(context, folder.toString()).setVisible(true);
    }
}
