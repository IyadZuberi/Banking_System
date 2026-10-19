package bank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Tax-free savings account. Only a fixed amount may be paid in each calendar year, and it can never be
 * overdrawn. Interest is paid once a year, at the end of the year.
 */
public class IsaAccount extends Account {

    public static final BigDecimal ANNUAL_LIMIT = Money.of("3250.00");
    public static final BigDecimal DEFAULT_RATE = new BigDecimal("0.0450");

    private BigDecimal annualRate = DEFAULT_RATE;
    private int allowanceYear;
    private BigDecimal depositedInAllowanceYear = Money.ZERO;
    private LocalDate lastInterestDate;

    protected IsaAccount() {
        // for JSON
    }

    public IsaAccount(String accountNumber, String sortCode, LocalDate openedOn, boolean joint) {
        super(accountNumber, sortCode, openedOn, joint);
        this.lastInterestDate = openedOn;
    }

    @Override
    public AccountType type() {
        return AccountType.ISA;
    }

    public BigDecimal getAnnualRate() {
        return annualRate;
    }

    /** How much has been paid in during the given calendar year. */
    public BigDecimal depositedIn(int year) {
        return year == allowanceYear ? depositedInAllowanceYear : Money.ZERO;
    }

    /** How much more may be paid in during the given calendar year. */
    public BigDecimal allowanceRemaining(int year) {
        return ANNUAL_LIMIT.subtract(depositedIn(year));
    }

    @Override
    protected void checkDeposit(BigDecimal amount, LocalDate on) {
        if (depositedIn(on.getYear()).add(amount).compareTo(ANNUAL_LIMIT) > 0) {
            throw new LimitExceededException("The ISA allowance of " + Money.format(ANNUAL_LIMIT)
                    + " a year would be exceeded. You can still pay in "
                    + Money.format(allowanceRemaining(on.getYear())) + " this year.");
        }
    }

    @Override
    protected void afterDeposit(BigDecimal amount, LocalDate on) {
        if (allowanceYear != on.getYear()) {
            allowanceYear = on.getYear();
            depositedInAllowanceYear = Money.ZERO;
        }
        depositedInAllowanceYear = depositedInAllowanceYear.add(Money.round(amount));
    }

    @Override
    protected void checkWithdraw(BigDecimal amount, LocalDate on) {
        if (amount.compareTo(getBalance()) > 0) {
            throw new InsufficientFundsException("An ISA cannot be overdrawn. Available: "
                    + Money.format(getBalance()) + ".");
        }
    }

    @Override
    protected LocalDate firstPeriodEnd(LocalDate openedOn) {
        return LocalDate.of(openedOn.getYear(), 12, 31);
    }

    @Override
    protected LocalDate followingPeriodEnd(LocalDate periodEnd) {
        return periodEnd.plusYears(1);
    }

    @Override
    protected void closePeriod(LocalDate periodEnd) {
        long days = ChronoUnit.DAYS.between(lastInterestDate, periodEnd);
        if (days > 0 && getBalance().signum() > 0) {
            BigDecimal interest = getBalance().multiply(annualRate)
                    .multiply(BigDecimal.valueOf(days))
                    .divide(BigDecimal.valueOf(365), 2, RoundingMode.HALF_EVEN);
            if (interest.signum() > 0) {
                charge(TransactionType.INTEREST_PAID, interest, periodEnd, "Annual interest");
            }
        }
        lastInterestDate = periodEnd;
    }
}
