package bank.service;

import bank.model.Account;
import bank.model.AccountStatus;
import bank.model.AccountType;
import bank.model.AuditEntry;
import bank.model.Customer;
import bank.model.Frequency;
import bank.model.InsufficientFundsException;
import bank.model.LimitExceededException;
import bank.model.StandingOrder;
import bank.model.TransactionType;
import bank.model.ValidationException;
import bank.store.JsonStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static bank.model.Money.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BankFeaturesTest {

    private static Clock on(String date) {
        return Clock.fixed(LocalDate.parse(date).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());
    }

    private Bank bank;
    private Customer customer;
    private Account current;
    private Account savings;

    @BeforeEach
    void setUp() {
        bank = new Bank("Feature Bank");
        bank.useClock(on("2025-01-10"));
        bank.addBranch("11-22-33", "Main", "Manager", "9-5", null);
        customer = bank.addCustomer("Alex", "Morgan", LocalDate.of(1990, 4, 1), null);
        current = bank.openAccount(customer.getId(), AccountType.CURRENT, "11-22-33", of("1000"), false);
        savings = bank.openAccount(customer.getId(), AccountType.SAVINGS, "11-22-33", of("200"), false);
    }

    // ---------- Freeze and close ----------

    @Test
    void aFrozenAccountRefusesEverythingUntilUnfrozen() {
        bank.freezeAccount(current.getAccountNumber());
        assertEquals(AccountStatus.FROZEN, current.getStatus());
        assertThrows(ValidationException.class, () -> bank.deposit(current.getAccountNumber(), of("10")));
        assertThrows(ValidationException.class, () -> bank.withdraw(current.getAccountNumber(), of("10")));
        assertThrows(ValidationException.class,
                () -> bank.transfer(current.getAccountNumber(), savings.getAccountNumber(), of("10")));
        assertThrows(ValidationException.class,
                () -> bank.transfer(savings.getAccountNumber(), current.getAccountNumber(), of("10")));
        assertEquals(of("200.00"), savings.getBalance());          // the refused transfer moved nothing
        bank.unfreezeAccount(current.getAccountNumber());
        bank.deposit(current.getAccountNumber(), of("10"));
        assertEquals(of("1010.00"), current.getBalance());
    }

    @Test
    void anAccountCanOnlyBeClosedWhenEmptyAndThenStaysClosed() {
        assertThrows(ValidationException.class, () -> bank.closeAccount(savings.getAccountNumber()));
        bank.withdraw(savings.getAccountNumber(), of("200"));
        bank.closeAccount(savings.getAccountNumber());
        assertEquals(AccountStatus.CLOSED, savings.getStatus());
        assertThrows(ValidationException.class, () -> bank.deposit(savings.getAccountNumber(), of("5")));
        assertThrows(ValidationException.class, () -> bank.unfreezeAccount(savings.getAccountNumber()));
        assertThrows(ValidationException.class, () -> bank.freezeAccount(savings.getAccountNumber()));
    }

    @Test
    void closingAnAccountFreesUpTheTypeLimitAndStopsInterest() {
        bank.withdraw(savings.getAccountNumber(), of("200"));
        bank.closeAccount(savings.getAccountNumber());
        Account second = bank.openAccount(customer.getId(), AccountType.SAVINGS, "11-22-33", null, false);
        Account third = bank.openAccount(customer.getId(), AccountType.SAVINGS, "11-22-33", null, false);
        assertNotNull(second);
        assertNotNull(third);
        assertThrows(ValidationException.class,
                () -> bank.openAccount(customer.getId(), AccountType.SAVINGS, "11-22-33", null, false));

        int entries = savings.transactions().size();
        bank.useClock(on("2026-06-01"));
        bank.processPeriodEnd();
        assertEquals(entries, savings.transactions().size());
    }

    // ---------- Daily cash limit and overdraft settings ----------

    @Test
    void cashWithdrawalsAreCappedPerDayButTransfersAreNot() {
        bank.deposit(current.getAccountNumber(), of("2000"));
        bank.withdraw(current.getAccountNumber(), of("300"));
        LimitExceededException error = assertThrows(LimitExceededException.class,
                () -> bank.withdraw(current.getAccountNumber(), of("200.01")));
        assertTrue(error.getMessage().contains("£500.00"));
        bank.withdraw(current.getAccountNumber(), of("200"));       // exactly the limit
        bank.transfer(current.getAccountNumber(), savings.getAccountNumber(), of("1000"));   // transfers are fine
        bank.useClock(on("2025-01-11"));                              // a new day resets the allowance
        bank.withdraw(current.getAccountNumber(), of("500"));
    }

    @Test
    void limitsCanBeChangedForCurrentAccountsOnly() {
        bank.setDailyWithdrawalLimit(current.getAccountNumber(), of("100"));
        assertThrows(LimitExceededException.class, () -> bank.withdraw(current.getAccountNumber(), of("100.01")));
        bank.setOverdraftLimit(current.getAccountNumber(), of("1000"));
        assertEquals(of("2000.00"), current.availableFunds());
        assertThrows(ValidationException.class, () -> bank.setOverdraftLimit(current.getAccountNumber(), of("-1")));
        assertThrows(ValidationException.class,
                () -> bank.setDailyWithdrawalLimit(current.getAccountNumber(), of("0")));
        assertThrows(ValidationException.class, () -> bank.setOverdraftLimit(savings.getAccountNumber(), of("50")));
    }

    // ---------- Standing orders ----------

    @Test
    void aMonthlyStandingOrderPaysOnItsDueDateAndKeepsTheDayOfMonth() {
        StandingOrder order = bank.addStandingOrder(current.getAccountNumber(), savings.getAccountNumber(),
                of("50"), "Rainy day", Frequency.MONTHLY, LocalDate.of(2025, 1, 31));
        bank.useClock(on("2025-01-30"));
        assertEquals(0, bank.runStandingOrders().paid());

        bank.useClock(on("2025-01-31"));
        assertEquals(1, bank.runStandingOrders().paid());
        assertEquals(of("950.00"), current.getBalance());
        assertEquals(of("250.00"), savings.getBalance());
        assertEquals(LocalDate.of(2025, 2, 28), order.getNextDue());     // February is short
        assertTrue(current.transactions().get(current.transactions().size() - 1).description()
                .contains("Standing order 1: Rainy day"));

        bank.useClock(on("2025-03-31"));                                   // two payments are now due
        assertEquals(2, bank.runStandingOrders().paid());
        assertEquals(LocalDate.of(2025, 4, 30), order.getNextDue());
        assertEquals(3, order.getPaidCount());
        // each payment is posted on its own due date, not on the day the run happened
        var dates = current.transactions().stream().filter(t -> t.type() == TransactionType.TRANSFER_OUT)
                .map(t -> t.date()).toList();
        assertEquals(List.of(LocalDate.of(2025, 1, 31), LocalDate.of(2025, 2, 28), LocalDate.of(2025, 3, 31)), dates);
    }

    @Test
    void aWeeklyStandingOrderAdvancesBySevenDays() {
        StandingOrder order = bank.addStandingOrder(current.getAccountNumber(), savings.getAccountNumber(),
                of("10"), "", Frequency.WEEKLY, LocalDate.of(2025, 1, 10));
        assertEquals(1, bank.runStandingOrders().paid());
        assertEquals(LocalDate.of(2025, 1, 17), order.getNextDue());
    }

    @Test
    void aFailedPaymentIsRecordedAsMissedAndTheNextOneStillRuns() {
        bank.withdraw(savings.getAccountNumber(), of("200"));
        // an ISA cannot be overdrawn, so paying out of the (empty) savings account fails
        StandingOrder order = bank.addStandingOrder(savings.getAccountNumber(), current.getAccountNumber(),
                of("30"), "", Frequency.MONTHLY, LocalDate.of(2025, 1, 10));
        Bank.StandingOrderRun run = bank.runStandingOrders();
        assertEquals(0, run.paid());
        assertEquals(1, run.missed());
        assertEquals(1, order.getMissedCount());
        assertTrue(order.getLastFailure().contains("overdrawn"));
        assertEquals(LocalDate.of(2025, 2, 10), order.getNextDue());
        assertEquals(of("1000.00"), current.getBalance());
    }

    @Test
    void standingOrdersAreValidatedAndCanBeCancelled() {
        String from = current.getAccountNumber();
        String to = savings.getAccountNumber();
        LocalDate soon = LocalDate.of(2025, 2, 1);
        assertThrows(ValidationException.class,
                () -> bank.addStandingOrder(from, from, of("5"), "", Frequency.WEEKLY, soon));
        assertThrows(ValidationException.class,
                () -> bank.addStandingOrder(from, to, of("0"), "", Frequency.WEEKLY, soon));
        assertThrows(ValidationException.class,
                () -> bank.addStandingOrder(from, to, of("5"), "", Frequency.WEEKLY, LocalDate.of(2025, 1, 9)));
        bank.freezeAccount(to);
        assertThrows(ValidationException.class,
                () -> bank.addStandingOrder(from, to, of("5"), "", Frequency.WEEKLY, soon));
        bank.unfreezeAccount(to);

        StandingOrder order = bank.addStandingOrder(from, to, of("5"), "", Frequency.WEEKLY, soon);
        bank.cancelStandingOrder(order.getId());
        bank.useClock(on("2025-03-01"));
        assertEquals(0, bank.runStandingOrders().paid());
    }

    @Test
    void closingAnAccountCancelsItsStandingOrders() {
        StandingOrder order = bank.addStandingOrder(current.getAccountNumber(), savings.getAccountNumber(),
                of("5"), "", Frequency.WEEKLY, LocalDate.of(2025, 2, 1));
        bank.withdraw(savings.getAccountNumber(), of("200"));
        bank.closeAccount(savings.getAccountNumber());
        assertFalse(order.isActive());
    }

    @Test
    void endOfDayRunsStandingOrdersAndThenInterest() {
        bank.addStandingOrder(current.getAccountNumber(), savings.getAccountNumber(), of("100"), "",
                Frequency.MONTHLY, LocalDate.of(2025, 1, 15));
        bank.useClock(on("2025-04-20"));          // three payments (15 Jan, 15 Feb, 15 Mar) plus 15 Apr
        Bank.EndOfDay report = bank.endOfDay();
        assertEquals(4, report.standingOrdersPaid());
        assertEquals(0, report.standingOrdersMissed());
        assertTrue(report.entriesPosted() >= 1);                  // the first savings period closed
        assertEquals(of("600.00"), current.getBalance());
    }

    // ---------- Audit trail ----------

    @Test
    void theAuditTrailRecordsWhoDidWhatAndWhen() {
        bank.audit("teller1", "Deposited £50.00 into 10000001");
        bank.useClock(on("2025-01-11"));
        bank.audit("manager1", "Froze account 10000002");
        assertEquals(2, bank.auditLog().size());
        AuditEntry second = bank.auditLog().get(1);
        assertEquals("manager1", second.user());
        assertEquals(LocalDate.of(2025, 1, 11), second.time().toLocalDate());
    }

    // ---------- Export ----------

    @Test
    void statementsExportAsCsvWithQuoting() {
        bank.deposit(current.getAccountNumber(), of("12.50"));
        String csv = StatementExporter.toCsv(current, current.transactions());
        String[] lines = csv.split("\r\n");
        assertEquals("Account,Date,Type,Amount,Balance,Details", lines[0]);
        assertEquals(3, lines.length);                            // header, opening deposit, deposit
        assertEquals("10000001,2025-01-10,Deposit,12.50,1012.50,Deposit", lines[2]);
        assertEquals("\"a,b\"", StatementExporter.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", StatementExporter.escape("say \"hi\""));
        assertEquals("plain", StatementExporter.escape("plain"));
    }

    // ---------- Persistence of the new state ----------

    @Test
    void newStateSurvivesASaveAndLoad(@TempDir Path folder) {
        bank.addStandingOrder(current.getAccountNumber(), savings.getAccountNumber(), of("25"), "Save",
                Frequency.MONTHLY, LocalDate.of(2025, 2, 10));
        bank.freezeAccount(savings.getAccountNumber());
        bank.setDailyWithdrawalLimit(current.getAccountNumber(), of("250"));
        bank.audit("admin", "Test entry");

        JsonStore<Bank> store = new JsonStore<>(folder.resolve("bank.json"), Bank.class);
        store.save(bank);
        Bank loaded = store.load().orElseThrow();

        assertEquals(1, loaded.standingOrders().size());
        assertEquals(of("25.00"), loaded.standingOrders().get(0).getAmount());
        assertEquals(LocalDate.of(2025, 2, 10), loaded.standingOrders().get(0).getNextDue());
        assertEquals(AccountStatus.FROZEN, loaded.account(savings.getAccountNumber()).getStatus());
        assertEquals(1, loaded.auditLog().size());
        assertThrows(LimitExceededException.class, () -> {
            loaded.useClock(on("2025-01-10"));
            loaded.withdraw(current.getAccountNumber(), of("250.01"));
        });
        assertThrows(InsufficientFundsException.class, () -> {
            loaded.unfreezeAccount(savings.getAccountNumber());
            loaded.withdraw(savings.getAccountNumber(), of("999"));
        });
        assertTrue(loaded.account(current.getAccountNumber()).transactions().stream()
                .anyMatch(t -> t.type() == TransactionType.DEPOSIT));
    }
}
