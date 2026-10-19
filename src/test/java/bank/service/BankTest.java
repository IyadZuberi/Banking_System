package bank.service;

import bank.model.Account;
import bank.model.AccountType;
import bank.model.Address;
import bank.model.Customer;
import bank.model.InsufficientFundsException;
import bank.model.LimitExceededException;
import bank.model.NotFoundException;
import bank.model.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static bank.model.Money.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BankTest {

    private static final LocalDate TODAY = LocalDate.of(2025, 6, 15);

    private Bank bank;
    private Customer adult;

    @BeforeEach
    void setUp() {
        bank = new Bank("Test Bank");
        bank.useClock(Clock.fixed(TODAY.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
        bank.addBranch("11-22-33", "Main", "Manager", "9-5", Address.empty());
        adult = bank.addCustomer("Alex", "Morgan", LocalDate.of(1990, 4, 1), Address.empty());
    }

    // ---------- Customers ----------

    @Test
    void customersGetSequentialIds() {
        Customer second = bank.addCustomer("Sam", "Lee", LocalDate.of(1985, 1, 1), null);
        assertEquals("C00001", adult.getId());
        assertEquals("C00002", second.getId());
    }

    @Test
    void customerDetailsAreValidated() {
        assertThrows(ValidationException.class, () -> bank.addCustomer(" ", "Lee", LocalDate.of(1985, 1, 1), null));
        assertThrows(ValidationException.class, () -> bank.addCustomer("Sam", "", LocalDate.of(1985, 1, 1), null));
        assertThrows(ValidationException.class, () -> bank.addCustomer("Sam", "Lee", null, null));
        assertThrows(ValidationException.class, () -> bank.addCustomer("Sam", "Lee", TODAY, null));
        assertThrows(ValidationException.class, () -> bank.addCustomer("Sam", "Lee", TODAY.minusYears(130), null));
    }

    @Test
    void searchMatchesNameIdAndAccountNumber() {
        Account account = bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", of("10"), false);
        bank.addCustomer("Sam", "Lee", LocalDate.of(1985, 1, 1), null);
        assertEquals(1, bank.searchCustomers("morgan").size());
        assertEquals(1, bank.searchCustomers("C00001").size());
        assertEquals(1, bank.searchCustomers(account.getAccountNumber()).size());
        assertEquals(2, bank.searchCustomers("").size());
        assertEquals(0, bank.searchCustomers("nobody").size());
    }

    @Test
    void customerWithMoneyCannotBeRemoved() {
        Account account = bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", of("10"), false);
        assertThrows(ValidationException.class, () -> bank.removeCustomer(adult.getId()));
        bank.withdraw(account.getAccountNumber(), of("10"));
        bank.removeCustomer(adult.getId());
        assertEquals(0, bank.customers().size());
        assertThrows(NotFoundException.class, () -> bank.customer(adult.getId()));
    }

    // ---------- Accounts ----------

    @Test
    void accountNumbersAreUniqueAndSequential() {
        Account a = bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", null, false);
        Account b = bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", null, false);
        assertEquals("10000001", a.getAccountNumber());
        assertEquals("10000002", b.getAccountNumber());
        assertEquals(adult, bank.ownerOf(b.getAccountNumber()));
    }

    @Test
    void perTypeAccountLimitsAreEnforced() {
        bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", null, false);
        assertThrows(ValidationException.class,
                () -> bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", null, false));
        bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", null, false);
        bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", null, false);
        assertThrows(ValidationException.class,
                () -> bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", null, false));
    }

    @Test
    void isaRequiresAnAdultAndAKnownBranch() {
        Customer minor = bank.addCustomer("Kit", "Young", TODAY.minusYears(17), null);
        assertThrows(ValidationException.class,
                () -> bank.openAccount(minor.getId(), AccountType.ISA, "11-22-33", null, false));
        assertThrows(NotFoundException.class,
                () -> bank.openAccount(adult.getId(), AccountType.ISA, "99-99-99", null, false));
        assertEquals(0, minor.accounts().size());
    }

    @Test
    void openingDepositOverTheIsaAllowanceLeavesNoAccountBehind() {
        assertThrows(LimitExceededException.class,
                () -> bank.openAccount(adult.getId(), AccountType.ISA, "11-22-33", of("4000"), false));
        assertEquals(0, adult.accounts().size());
    }

    // ---------- Money movement ----------

    @Test
    void transferMovesMoneyAndRecordsBothSides() {
        Account from = bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", of("500"), false);
        Account to = bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", of("100"), false);
        bank.transfer(from.getAccountNumber(), to.getAccountNumber(), of("200"));
        assertEquals(of("300"), from.getBalance());
        assertEquals(of("300"), to.getBalance());
        assertTrue(from.transactions().get(1).description().contains(to.getAccountNumber()));
        assertTrue(to.transactions().get(1).description().contains(from.getAccountNumber()));
    }

    @Test
    void refusedTransferLeavesBothAccountsUntouched() {
        Account current = bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", of("5000"), false);
        Account isa = bank.openAccount(adult.getId(), AccountType.ISA, "11-22-33", of("3000"), false);
        assertThrows(LimitExceededException.class,
                () -> bank.transfer(current.getAccountNumber(), isa.getAccountNumber(), of("500")));
        assertEquals(of("5000"), current.getBalance());
        assertEquals(of("3000"), isa.getBalance());
        assertEquals(1, current.transactions().size());

        assertThrows(InsufficientFundsException.class,
                () -> bank.transfer(isa.getAccountNumber(), current.getAccountNumber(), of("3000.01")));
        assertEquals(of("3000"), isa.getBalance());
    }

    @Test
    void transferValidatesItsArguments() {
        Account a = bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", of("50"), false);
        assertThrows(ValidationException.class,
                () -> bank.transfer(a.getAccountNumber(), a.getAccountNumber(), of("1")));
        assertThrows(NotFoundException.class, () -> bank.transfer(a.getAccountNumber(), "00000000", of("1")));
        assertThrows(NotFoundException.class, () -> bank.deposit("00000000", of("1")));
    }

    // ---------- Period end, branches and totals ----------

    @Test
    void periodEndPostsInterestOnceAndReportsHowManyEntries() {
        Account savings = bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", of("1000"), false);
        bank.useClock(Clock.fixed(TODAY.plusDays(100).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault()));
        assertEquals(1, bank.processPeriodEnd());
        assertEquals(0, bank.processPeriodEnd());
        assertEquals(2, savings.transactions().size());
    }

    @Test
    void branchesAreValidatedAndProtectedWhileInUse() {
        assertThrows(ValidationException.class, () -> bank.addBranch("bad", "X", "m", "h", null));
        assertThrows(ValidationException.class, () -> bank.addBranch("11-22-33", "Dup", "m", "h", null));
        bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", null, false);
        assertThrows(ValidationException.class, () -> bank.removeBranch("11-22-33"));
        bank.addBranch("44-55-66", "Spare", "m", "h", null);
        bank.removeBranch("44-55-66");
        assertEquals(1, bank.branches().size());
    }

    @Test
    void totalsCoverEveryAccount() {
        bank.openAccount(adult.getId(), AccountType.CURRENT, "11-22-33", of("100"), false);
        bank.openAccount(adult.getId(), AccountType.SAVINGS, "11-22-33", of("250.50"), false);
        assertEquals(of("350.50"), bank.totalHoldings());
        assertEquals(2, bank.accountCount());
    }
}
