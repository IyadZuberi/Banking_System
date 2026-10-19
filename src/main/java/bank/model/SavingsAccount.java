package bank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Notice-style savings account. A withdrawal during the first 90 days after opening is allowed but
 * earns a fee and permanently lowers the interest rate. Fees and interest are settled at the end of
 * each 90-day saving period. It can never be overdrawn.
 */
public class SavingsAccount extends Account {

    public static final int NOTICE_DAYS = 90;
    public static final BigDecimal EARLY_WITHDRAWAL_FEE = Money.of("10.00");
    public static final BigDecimal RATE_REDUCTION = new BigDecimal("0.0049");
    public static final BigDecimal DEFAULT_RATE = new BigDecimal("0.0350");

    private BigDecimal baseRate = DEFAULT_RATE;
    private boolean penalised;
    private BigDecimal pendingFees = Money.ZERO;

    protected SavingsAccount() {
        // for JSON
    }

    public SavingsAccount(String accountNumber, String sortCode, LocalDate openedOn, boolean joint) {
        super(accountNumber, sortCode, openedOn, joint);
    }

    @Override
    public AccountType type() {
        return AccountType.SAVINGS;
    }

    /** True once a withdrawal has been made inside the first 90 days. */
    public boolean isPenalised() {
        return penalised;
    }

    public BigDecimal getPendingFees() {
        return pendingFees;
    }

    /** Annual interest rate currently earned, after any penalty. */
    public BigDecimal effectiveRate() {
        BigDecimal rate = penalised ? baseRate.subtract(RATE_REDUCTION) : baseRate;
        return rate.signum() < 0 ? BigDecimal.ZERO : rate;
    }

    @Override
    protected void checkDeposit(BigDecimal amount, LocalDate on) {
        // no limit on paying in
    }

    @Override
    protected void checkWithdraw(BigDecimal amount, LocalDate on) {
        if (amount.compareTo(getBalance()) > 0) {
            throw new InsufficientFundsException("A savings account cannot be overdrawn. Available: "
                    + Money.format(getBalance()) + ".");
        }
    }

    @Override
    protected void afterWithdraw(BigDecimal amount, LocalDate on) {
        if (on.isBefore(getOpenedOn().plusDays(NOTICE_DAYS))) {
            pendingFees = pendingFees.add(EARLY_WITHDRAWAL_FEE);
            penalised = true;
        }
    }

    @Override
    protected LocalDate firstPeriodEnd(LocalDate openedOn) {
        return openedOn.plusDays(NOTICE_DAYS);
    }

    @Override
    protected LocalDate followingPeriodEnd(LocalDate periodEnd) {
        return periodEnd.plusDays(NOTICE_DAYS);
    }

    @Override
    protected void closePeriod(LocalDate periodEnd) {
        if (pendingFees.signum() > 0) {
            BigDecimal fee = pendingFees.min(getBalance().max(BigDecimal.ZERO));
            if (fee.signum() > 0) {
                charge(TransactionType.FEE, fee, periodEnd, "Fee: early withdrawal");
            }
            pendingFees = Money.ZERO;
        }
        if (getBalance().signum() > 0) {
            BigDecimal interest = getBalance().multiply(effectiveRate())
                    .multiply(BigDecimal.valueOf(NOTICE_DAYS))
                    .divide(BigDecimal.valueOf(365), 2, RoundingMode.HALF_EVEN);
            if (interest.signum() > 0) {
                charge(TransactionType.INTEREST_PAID, interest, periodEnd, "Interest for the saving period");
            }
        }
    }
}
