package bank.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A bank account. Deposits, withdrawals and period processing follow the template-method pattern:
 * this class does the bookkeeping and each account type supplies its own rules through the
 * {@code check...}, {@code after...} and period hooks.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
@JsonSubTypes({
    @JsonSubTypes.Type(value = CurrentAccount.class, name = "CURRENT"),
    @JsonSubTypes.Type(value = IsaAccount.class, name = "ISA"),
    @JsonSubTypes.Type(value = SavingsAccount.class, name = "SAVINGS")
})
public abstract class Account {

    private String accountNumber;
    private String sortCode;
    private LocalDate openedOn;
    private boolean joint;
    private BigDecimal balance = Money.ZERO;
    private AccountStatus status = AccountStatus.ACTIVE;
    private final List<Transaction> transactions = new ArrayList<>();
    private LocalDate nextPeriodEnd;

    protected Account() {
        // for JSON
    }

    protected Account(String accountNumber, String sortCode, LocalDate openedOn, boolean joint) {
        this.accountNumber = accountNumber;
        this.sortCode = sortCode;
        this.openedOn = openedOn;
        this.joint = joint;
    }

    // ---------- Identity and state ----------

    public abstract AccountType type();

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getSortCode() {
        return sortCode;
    }

    public LocalDate getOpenedOn() {
        return openedOn;
    }

    public boolean isJoint() {
        return joint;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public AccountStatus getStatus() {
        return status;
    }

    /** Stops all deposits and withdrawals until the account is unfrozen. */
    public void freeze() {
        if (status == AccountStatus.CLOSED) {
            throw new ValidationException("Account " + accountNumber + " is closed.");
        }
        status = AccountStatus.FROZEN;
    }

    public void unfreeze() {
        if (status == AccountStatus.CLOSED) {
            throw new ValidationException("Account " + accountNumber + " is closed.");
        }
        status = AccountStatus.ACTIVE;
    }

    /** Closes the account for good. It must be empty. */
    public void close() {
        if (balance.signum() != 0) {
            throw new ValidationException("Account " + accountNumber + " still has a balance of "
                    + Money.format(balance) + ". Empty it before closing.");
        }
        status = AccountStatus.CLOSED;
    }

    public List<Transaction> transactions() {
        return Collections.unmodifiableList(transactions);
    }

    /** Money the holder can take out right now. Accounts with an overdraft override this. */
    public BigDecimal availableFunds() {
        return balance;
    }

    // ---------- Operations ----------

    public final void deposit(BigDecimal amount, LocalDate on) {
        deposit(amount, on, "Deposit");
    }

    public final void deposit(BigDecimal amount, LocalDate on, String description) {
        validateDeposit(amount, on);
        post(TransactionType.DEPOSIT, amount, on, description);
        afterDeposit(amount, on);
    }

    public final void withdraw(BigDecimal amount, LocalDate on) {
        withdraw(amount, on, "Withdrawal");
    }

    public final void withdraw(BigDecimal amount, LocalDate on, String description) {
        validateWithdraw(amount, on);
        checkCashWithdrawal(amount, on);
        post(TransactionType.WITHDRAWAL, amount, on, description);
        afterWithdraw(amount, on);
    }

    /** Takes money out as one half of a transfer. */
    public final void transferOut(BigDecimal amount, LocalDate on, String toAccountNumber) {
        transferOut(amount, on, toAccountNumber, null);
    }

    public final void transferOut(BigDecimal amount, LocalDate on, String toAccountNumber, String reference) {
        validateWithdraw(amount, on);
        post(TransactionType.TRANSFER_OUT, amount, on, describe("Transfer to " + toAccountNumber, reference));
        afterWithdraw(amount, on);
    }

    /** Receives money as the other half of a transfer. */
    public final void transferIn(BigDecimal amount, LocalDate on, String fromAccountNumber) {
        transferIn(amount, on, fromAccountNumber, null);
    }

    public final void transferIn(BigDecimal amount, LocalDate on, String fromAccountNumber, String reference) {
        validateDeposit(amount, on);
        post(TransactionType.TRANSFER_IN, amount, on, describe("Transfer from " + fromAccountNumber, reference));
        afterDeposit(amount, on);
    }

    private static String describe(String base, String reference) {
        return reference == null || reference.isBlank() ? base : base + " (" + reference + ")";
    }

    /** Throws if the deposit would be refused. Changes nothing. */
    public final void validateDeposit(BigDecimal amount, LocalDate on) {
        requireUsable();
        requirePositive(amount);
        checkDeposit(amount, on);
    }

    /** Throws if the withdrawal would be refused. Changes nothing. */
    public final void validateWithdraw(BigDecimal amount, LocalDate on) {
        requireUsable();
        requirePositive(amount);
        checkWithdraw(amount, on);
    }

    /** Posts any interest and fees that fall due up to and including {@code today}. */
    public final void processPeriods(LocalDate today) {
        if (status == AccountStatus.CLOSED) {
            return;
        }
        if (nextPeriodEnd == null) {
            nextPeriodEnd = firstPeriodEnd(openedOn);
        }
        while (!nextPeriodEnd.isAfter(today)) {
            closePeriod(nextPeriodEnd);
            nextPeriodEnd = followingPeriodEnd(nextPeriodEnd);
        }
    }

    // ---------- Rules supplied by each account type ----------

    protected abstract void checkDeposit(BigDecimal amount, LocalDate on);

    protected abstract void checkWithdraw(BigDecimal amount, LocalDate on);

    /** Extra limit for cash withdrawals only (not transfers). Accounts override it. */
    protected void checkCashWithdrawal(BigDecimal amount, LocalDate on) {
    }

    protected void afterDeposit(BigDecimal amount, LocalDate on) {
    }

    protected void afterWithdraw(BigDecimal amount, LocalDate on) {
    }

    protected abstract LocalDate firstPeriodEnd(LocalDate openedOn);

    protected abstract LocalDate followingPeriodEnd(LocalDate periodEnd);

    protected abstract void closePeriod(LocalDate periodEnd);

    // ---------- Helpers for subclasses ----------

    protected final void charge(TransactionType type, BigDecimal amount, LocalDate on, String description) {
        post(type, amount, on, description);
    }

    private void post(TransactionType type, BigDecimal amount, LocalDate on, String description) {
        BigDecimal rounded = Money.round(amount);
        balance = type.isCredit() ? balance.add(rounded) : balance.subtract(rounded);
        transactions.add(new Transaction(on, type, rounded, balance, description));
    }

    private void requireUsable() {
        if (status != AccountStatus.ACTIVE) {
            throw new ValidationException("Account " + accountNumber + " is " + status.toString().toLowerCase(
                    java.util.Locale.ROOT) + " and cannot be used.");
        }
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new ValidationException("The amount must be greater than zero.");
        }
        if (amount.scale() > 2 && amount.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("The amount cannot have more than two decimal places.");
        }
    }

    @Override
    public String toString() {
        return type().label() + " " + accountNumber;
    }
}
