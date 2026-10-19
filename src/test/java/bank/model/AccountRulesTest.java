package bank.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountRulesTest {

    private static final LocalDate OPENED = LocalDate.of(2025, 1, 6);

    private static BigDecimal m(String value) {
        return Money.of(value);
    }

    private static CurrentAccount current() {
        return new CurrentAccount("10000001", "10-20-30", OPENED, false);
    }

    private static IsaAccount isa() {
        return new IsaAccount("10000002", "10-20-30", OPENED, false);
    }

    private static SavingsAccount savings() {
        return new SavingsAccount("10000003", "10-20-30", OPENED, false);
    }

    // ---------- Shared behaviour ----------

    @Test
    void amountsMustBePositiveWithAtMostTwoDecimals() {
        CurrentAccount account = current();
        assertThrows(ValidationException.class, () -> account.deposit(m("0"), OPENED));
        assertThrows(ValidationException.class, () -> account.deposit(m("-5"), OPENED));
        assertThrows(ValidationException.class, () -> account.deposit(new BigDecimal("1.234"), OPENED));
        assertEquals(m("0"), account.getBalance());
    }

    @Test
    void statementRecordsEveryMovementWithRunningBalance() {
        CurrentAccount account = current();
        account.deposit(m("100"), OPENED);
        account.withdraw(m("30.50"), OPENED);
        assertEquals(2, account.transactions().size());
        Transaction last = account.transactions().get(1);
        assertEquals(TransactionType.WITHDRAWAL, last.type());
        assertEquals(m("69.50"), last.balanceAfter());
        assertEquals(m("-30.50"), last.signedAmount());
    }

    // ---------- Current account ----------

    @Test
    void currentAccountAllowsOverdraftWithoutFee() {
        CurrentAccount account = current();
        account.deposit(m("50"), OPENED);
        account.withdraw(m("150"), OPENED);          // balance -100, exactly the limit
        assertEquals(m("-100.00"), account.getBalance());
        assertEquals(2, account.transactions().size());
        assertEquals(m("0.00"), account.availableFunds());
    }

    @Test
    void currentAccountChargesFeeWhenOverdraftLimitIsExceeded() {
        CurrentAccount account = current();
        account.withdraw(m("100.01"), OPENED);
        assertEquals(m("-125.01"), account.getBalance());
        Transaction fee = account.transactions().get(1);
        assertEquals(TransactionType.FEE, fee.type());
        assertEquals(m("25.00"), fee.amount());
    }

    @Test
    void currentAccountChargesMonthlyInterestOnOverdraftOnly() {
        CurrentAccount account = current();
        account.withdraw(m("60"), OPENED);           // -60 overdrawn
        account.processPeriods(LocalDate.of(2025, 1, 31));
        // 60 * 20% / 12 = 1.00
        assertEquals(m("-61.00"), account.getBalance());
        assertEquals(TransactionType.INTEREST_CHARGED, account.transactions().get(1).type());

        CurrentAccount inCredit = current();
        inCredit.deposit(m("500"), OPENED);
        inCredit.processPeriods(LocalDate.of(2025, 3, 31));
        assertEquals(m("500.00"), inCredit.getBalance());
        assertEquals(1, inCredit.transactions().size());
    }

    @Test
    void periodProcessingDoesNotRunTwiceForTheSameMonth() {
        CurrentAccount account = current();
        account.withdraw(m("60"), OPENED);
        account.processPeriods(LocalDate.of(2025, 1, 31));
        BigDecimal after = account.getBalance();
        account.processPeriods(LocalDate.of(2025, 1, 31));
        account.processPeriods(LocalDate.of(2025, 2, 10));
        assertEquals(after, account.getBalance());
    }

    // ---------- ISA ----------

    @Test
    void isaAcceptsDepositsUpToTheYearlyAllowance() {
        IsaAccount account = isa();
        account.deposit(m("3000"), OPENED);
        account.deposit(m("250"), OPENED);
        assertEquals(m("3250.00"), account.getBalance());
        assertEquals(m("0.00"), account.allowanceRemaining(2025));
    }

    @Test
    void isaRejectsDepositsOverTheAllowanceAndChangesNothing() {
        IsaAccount account = isa();
        account.deposit(m("3000"), OPENED);
        LimitExceededException error =
                assertThrows(LimitExceededException.class, () -> account.deposit(m("250.01"), OPENED));
        assertTrue(error.getMessage().contains("£250.00"));
        assertEquals(m("3000.00"), account.getBalance());
        assertEquals(1, account.transactions().size());
    }

    @Test
    void isaAllowanceResetsInANewYearAndWithdrawalsDoNotRestoreIt() {
        IsaAccount account = isa();
        account.deposit(m("3250"), OPENED);
        account.withdraw(m("1000"), OPENED);
        assertThrows(LimitExceededException.class, () -> account.deposit(m("1"), OPENED));
        account.deposit(m("3250"), LocalDate.of(2026, 1, 2));
        assertEquals(m("5500.00"), account.getBalance());
    }

    @Test
    void isaCannotBeOverdrawn() {
        IsaAccount account = isa();
        account.deposit(m("100"), OPENED);
        assertThrows(InsufficientFundsException.class, () -> account.withdraw(m("100.01"), OPENED));
        assertEquals(m("100.00"), account.getBalance());
    }

    @Test
    void isaPaysInterestAtTheEndOfTheYear() {
        IsaAccount account = isa();
        account.deposit(m("1000"), OPENED);
        account.processPeriods(LocalDate.of(2025, 12, 30));
        assertEquals(1, account.transactions().size());
        account.processPeriods(LocalDate.of(2025, 12, 31));
        // 1000 * 4.5% * 359 days / 365 = 44.26
        Transaction interest = account.transactions().get(1);
        assertEquals(TransactionType.INTEREST_PAID, interest.type());
        assertEquals(m("44.26"), interest.amount());
        assertEquals(m("1044.26"), account.getBalance());
    }

    // ---------- Savings ----------

    @Test
    void savingsWithdrawalInsideNoticePeriodIsPenalised() {
        SavingsAccount account = savings();
        account.deposit(m("1000"), OPENED);
        assertFalse(account.isPenalised());
        account.withdraw(m("100"), OPENED.plusDays(10));
        assertTrue(account.isPenalised());
        assertEquals(m("10.00"), account.getPendingFees());
        assertEquals(new BigDecimal("0.0301"), account.effectiveRate());
    }

    @Test
    void savingsWithdrawalAfterNoticePeriodIsFree() {
        SavingsAccount account = savings();
        account.deposit(m("1000"), OPENED);
        account.withdraw(m("100"), OPENED.plusDays(90));
        assertFalse(account.isPenalised());
        assertEquals(m("0.00"), account.getPendingFees());
        assertEquals(new BigDecimal("0.0350"), account.effectiveRate());
    }

    @Test
    void savingsPeriodEndChargesFeesThenPaysInterestAtTheReducedRate() {
        SavingsAccount account = savings();
        account.deposit(m("1000"), OPENED);
        account.withdraw(m("100"), OPENED.plusDays(10));      // balance 900, fee pending
        account.processPeriods(OPENED.plusDays(90));
        // fee: 10.00 -> 890; interest 890 * 3.01% * 90/365 = 6.61
        assertEquals(m("896.61"), account.getBalance());
        assertEquals(TransactionType.FEE, account.transactions().get(2).type());
        assertEquals(TransactionType.INTEREST_PAID, account.transactions().get(3).type());
        assertEquals(m("0.00"), account.getPendingFees());
        assertTrue(account.isPenalised());                    // the lower rate is permanent
    }

    @Test
    void savingsCannotBeOverdrawn() {
        SavingsAccount account = savings();
        account.deposit(m("50"), OPENED);
        assertThrows(InsufficientFundsException.class, () -> account.withdraw(m("50.01"), OPENED.plusDays(100)));
    }

    @Test
    void savingsPeriodsRepeatEveryNinetyDays() {
        SavingsAccount account = savings();
        account.deposit(m("1000"), OPENED);
        account.processPeriods(OPENED.plusDays(270));
        long interestEntries = account.transactions().stream()
                .filter(t -> t.type() == TransactionType.INTEREST_PAID).count();
        assertEquals(3, interestEntries);
    }
}
