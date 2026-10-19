package bank.store;

import bank.model.Account;
import bank.model.AccountType;
import bank.model.Customer;
import bank.model.IsaAccount;
import bank.model.SavingsAccount;
import bank.service.Bank;
import bank.service.DemoData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class JsonStoreTest {

    @TempDir
    Path folder;

    @Test
    void missingFileLoadsAsEmpty() {
        JsonStore<Bank> store = new JsonStore<>(folder.resolve("bank.json"), Bank.class);
        assertFalse(store.exists());
        assertTrue(store.load().isEmpty());
    }

    @Test
    void bankSurvivesASaveAndLoadWithEverythingIntact() {
        Bank original = new Bank("Round Trip Bank");
        DemoData.populate(original);
        JsonStore<Bank> store = new JsonStore<>(folder.resolve("data").resolve("bank.json"), Bank.class);
        store.save(original);

        Bank loaded = store.load().orElseThrow();
        assertEquals(original.getName(), loaded.getName());
        assertEquals(original.branches().size(), loaded.branches().size());
        assertEquals(original.customers().size(), loaded.customers().size());
        assertEquals(original.totalHoldings(), loaded.totalHoldings());
        assertEquals(original.accountCount(), loaded.accountCount());

        for (Customer customer : original.customers()) {
            Customer copy = loaded.customer(customer.getId());
            assertEquals(customer.fullName(), copy.fullName());
            assertEquals(customer.getDateOfBirth(), copy.getDateOfBirth());
            assertEquals(customer.getAddress(), copy.getAddress());
            for (Account account : customer.accounts()) {
                Account other = copy.findAccount(account.getAccountNumber()).orElseThrow();
                assertEquals(account.getClass(), other.getClass());
                assertEquals(account.getBalance(), other.getBalance());
                assertEquals(account.transactions(), other.transactions());
            }
        }
    }

    @Test
    void accountSpecificStateIsPreserved() {
        Bank original = new Bank("State Bank");
        DemoData.populate(original);
        JsonStore<Bank> store = new JsonStore<>(folder.resolve("bank.json"), Bank.class);
        store.save(original);
        Bank loaded = store.load().orElseThrow();

        Customer priya = loaded.searchCustomers("Nair").get(0);
        SavingsAccount savings = (SavingsAccount) priya.accounts().stream()
                .filter(a -> a.type() == AccountType.SAVINGS).findFirst().orElseThrow();
        assertTrue(savings.isPenalised());

        Customer amelia = loaded.searchCustomers("Hart").get(0);
        IsaAccount isa = assertInstanceOf(IsaAccount.class, amelia.accounts().stream()
                .filter(a -> a.type() == AccountType.ISA).findFirst().orElseThrow());
        assertEquals(isa.depositedIn(2025), original.customers().get(0).accounts().stream()
                .filter(a -> a.type() == AccountType.ISA).map(a -> ((IsaAccount) a).depositedIn(2025))
                .findFirst().orElseThrow());
    }

    @Test
    void periodProcessingContinuesCorrectlyAfterReload() {
        Bank original = new Bank("Continue Bank");
        DemoData.populate(original);
        int entriesBefore = original.customers().stream().flatMap(c -> c.accounts().stream())
                .mapToInt(a -> a.transactions().size()).sum();
        JsonStore<Bank> store = new JsonStore<>(folder.resolve("bank.json"), Bank.class);
        store.save(original);
        Bank loaded = store.load().orElseThrow();
        assertEquals(0, loaded.processPeriodEnd());       // nothing is due twice
        int entriesAfter = loaded.customers().stream().flatMap(c -> c.accounts().stream())
                .mapToInt(a -> a.transactions().size()).sum();
        assertEquals(entriesBefore, entriesAfter);
    }

    @Test
    void savingLeavesNoTemporaryFileBehind() throws Exception {
        JsonStore<Bank> store = new JsonStore<>(folder.resolve("bank.json"), Bank.class);
        store.save(new Bank("Tidy Bank"));
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void savedFilesAreReadableByTheOwnerOnly() throws Exception {
        assumeTrue(folder.getFileSystem().supportedFileAttributeViews().contains("posix"));
        Path file = folder.resolve("private").resolve("bank.json");
        new JsonStore<>(file, Bank.class).save(new Bank("Private Bank"));
        assertEquals("rw-------", java.nio.file.attribute.PosixFilePermissions.toString(
                Files.getPosixFilePermissions(file)));
        assertEquals("rwx------", java.nio.file.attribute.PosixFilePermissions.toString(
                Files.getPosixFilePermissions(file.getParent())));
    }
}
