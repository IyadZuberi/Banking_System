package bank.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Everyday account with an overdraft. A withdrawal that leaves the balance beyond the arranged
 * overdraft limit is paid but costs a fixed fee. Interest is charged monthly on any overdrawn balance.
 */
public class CurrentAccount extends Account {

    public static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = Money.of("100.00");
    public static final BigDecimal OVERDRAFT_FEE = Money.of("25.00");
    public static final BigDecimal DEFAULT_OVERDRAFT_RATE = new BigDecimal("0.2000");
    public static final BigDecimal DEFAULT_DAILY_LIMIT = Money.of("500.00");

    private BigDecimal overdraftLimit = DEFAULT_OVERDRAFT_LIMIT;
    private BigDecimal overdraftRate = DEFAULT_OVERDRAFT_RATE;
    private BigDecimal dailyWithdrawalLimit = DEFAULT_DAILY_LIMIT;

    protected CurrentAccount() {
        // for JSON
    }

    public CurrentAccount(String accountNumber, String sortCode, LocalDate openedOn, boolean joint) {
        super(accountNumber, sortCode, openedOn, joint);
    }

    @Override
    public AccountType type() {
        return AccountType.CURRENT;
    }

    public BigDecimal getOverdraftLimit() {
        return overdraftLimit;
    }

    public void setOverdraftLimit(BigDecimal overdraftLimit) {
        if (overdraftLimit == null || overdraftLimit.signum() < 0) {
            throw new ValidationException("The overdraft limit cannot be negative.");
        }
        this.overdraftLimit = Money.round(overdraftLimit);
    }

    public BigDecimal getDailyWithdrawalLimit() {
        return dailyWithdrawalLimit;
    }

    public void setDailyWithdrawalLimit(BigDecimal limit) {
        if (limit == null || limit.signum() <= 0) {
            throw new ValidationException("The daily withdrawal limit must be greater than zero.");
        }
        this.dailyWithdrawalLimit = Money.round(limit);
    }

    /** Cash already taken out on the given day (transfers do not count). */
    public BigDecimal withdrawnOn(LocalDate day) {
        BigDecimal total = Money.ZERO;
        for (Transaction t : transactions()) {
            if (t.type() == TransactionType.WITHDRAWAL && t.date().equals(day)) {
                total = total.add(t.amount());
            }
        }
        return total;
    }

    @Override
    protected void checkCashWithdrawal(BigDecimal amount, LocalDate on) {
        BigDecimal after = withdrawnOn(on).add(amount);
        if (after.compareTo(dailyWithdrawalLimit) > 0) {
            throw new LimitExceededException("The daily cash withdrawal limit of " + Money.format(dailyWithdrawalLimit)
                    + " would be exceeded (" + Money.format(withdrawnOn(on)) + " already taken today).");
        }
    }

    @Override
    public BigDecimal availableFunds() {
        return getBalance().add(overdraftLimit);
    }

    @Override
    protected void checkDeposit(BigDecimal amount, LocalDate on) {
        // no limits on paying in
    }

    @Override
    protected void checkWithdraw(BigDecimal amount, LocalDate on) {
        // the overdraft is allowed to be exceeded, at a cost (see afterWithdraw)
    }

    @Override
    protected void afterWithdraw(BigDecimal amount, LocalDate on) {
        if (getBalance().compareTo(overdraftLimit.negate()) < 0) {
            charge(TransactionType.FEE, OVERDRAFT_FEE, on, "Fee: overdraft limit exceeded");
        }
    }

    @Override
    protected LocalDate firstPeriodEnd(LocalDate openedOn) {
        return YearMonth.from(openedOn).atEndOfMonth();
    }

    @Override
    protected LocalDate followingPeriodEnd(LocalDate periodEnd) {
        return YearMonth.from(periodEnd).plusMonths(1).atEndOfMonth();
    }

    @Override
    protected void closePeriod(LocalDate periodEnd) {
        if (getBalance().signum() < 0) {
            BigDecimal interest = getBalance().negate().multiply(overdraftRate)
                    .divide(BigDecimal.valueOf(12), 2, java.math.RoundingMode.HALF_EVEN);
            if (interest.signum() > 0) {
                charge(TransactionType.INTEREST_CHARGED, interest, periodEnd, "Monthly overdraft interest");
            }
        }
    }
}
