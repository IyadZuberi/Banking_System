package bank.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * A regular payment from one account to another. It is paid on its due date each week or month. If a
 * payment fails (for example, not enough money) it is recorded as missed and the next one is still scheduled.
 */
public class StandingOrder {

    private int id;
    private String fromAccount;
    private String toAccount;
    private BigDecimal amount;
    private String reference;
    private Frequency frequency;
    private int anchorDay;
    private LocalDate nextDue;
    private boolean active = true;
    private int paidCount;
    private int missedCount;
    private String lastFailure;

    protected StandingOrder() {
        // for JSON
    }

    public StandingOrder(int id, String fromAccount, String toAccount, BigDecimal amount, String reference,
                         Frequency frequency, LocalDate firstDue) {
        this.id = id;
        this.fromAccount = fromAccount;
        this.toAccount = toAccount;
        this.amount = Money.round(amount);
        this.reference = reference == null ? "" : reference.trim();
        this.frequency = frequency;
        this.anchorDay = firstDue.getDayOfMonth();
        this.nextDue = firstDue;
    }

    public int getId() {
        return id;
    }

    public String getFromAccount() {
        return fromAccount;
    }

    public String getToAccount() {
        return toAccount;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getReference() {
        return reference;
    }

    public Frequency getFrequency() {
        return frequency;
    }

    public LocalDate getNextDue() {
        return nextDue;
    }

    public boolean isActive() {
        return active;
    }

    public int getPaidCount() {
        return paidCount;
    }

    public int getMissedCount() {
        return missedCount;
    }

    public String getLastFailure() {
        return lastFailure;
    }

    public void cancel() {
        active = false;
    }

    public boolean isDueOn(LocalDate day) {
        return active && !nextDue.isAfter(day);
    }

    public void recordPaid() {
        paidCount++;
        lastFailure = null;
        advance();
    }

    public void recordMissed(String reason) {
        missedCount++;
        lastFailure = reason;
        advance();
    }

    /** Moves to the next due date, keeping the original day of the month where the month is long enough. */
    private void advance() {
        if (frequency == Frequency.WEEKLY) {
            nextDue = nextDue.plusWeeks(1);
        } else {
            YearMonth next = YearMonth.from(nextDue).plusMonths(1);
            nextDue = next.atDay(Math.min(anchorDay, next.lengthOfMonth()));
        }
    }
}
