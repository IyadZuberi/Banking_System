package bank.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One immutable line on an account statement. */
public record Transaction(LocalDate date, TransactionType type, BigDecimal amount,
                          BigDecimal balanceAfter, String description) {

    /** The effect on the balance: positive for credits, negative for debits. */
    public BigDecimal signedAmount() {
        return type.isCredit() ? amount : amount.negate();
    }
}
