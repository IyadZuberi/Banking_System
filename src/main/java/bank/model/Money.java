package bank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Helpers for working with money as {@link BigDecimal} rounded to pence. */
public final class Money {

    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private Money() {
    }

    /** Rounds to two decimal places using banker's rounding. */
    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_EVEN);
    }

    /** Parses text such as "12", "12.5" or "1,234.50" (a leading pound sign is allowed). */
    public static BigDecimal parse(String text) {
        if (text == null) {
            throw new NumberFormatException("amount is empty");
        }
        String cleaned = text.trim().replace("£", "").replace(",", "");
        if (cleaned.isEmpty()) {
            throw new NumberFormatException("amount is empty");
        }
        return round(new BigDecimal(cleaned));
    }

    public static BigDecimal of(String text) {
        return parse(text);
    }

    public static BigDecimal of(double value) {
        return round(BigDecimal.valueOf(value));
    }

    /** Formats as pounds, for example "£1,234.50". */
    public static String format(BigDecimal value) {
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.UK);
        return format.format(round(value));
    }
}
