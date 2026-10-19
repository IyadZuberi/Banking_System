package bank.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyTest {

    @Test
    void parsesCommonInputFormats() {
        assertEquals(new BigDecimal("12.00"), Money.parse("12"));
        assertEquals(new BigDecimal("12.50"), Money.parse(" 12.5 "));
        assertEquals(new BigDecimal("1234.50"), Money.parse("£1,234.50"));
    }

    @Test
    void rejectsEmptyAndNonNumericInput() {
        assertThrows(NumberFormatException.class, () -> Money.parse(""));
        assertThrows(NumberFormatException.class, () -> Money.parse(null));
        assertThrows(NumberFormatException.class, () -> Money.parse("twelve"));
    }

    @Test
    void roundsToPenceWithBankersRounding() {
        assertEquals(new BigDecimal("0.12"), Money.round(new BigDecimal("0.125")));
        assertEquals(new BigDecimal("0.14"), Money.round(new BigDecimal("0.135")));
    }

    @Test
    void formatsAsPounds() {
        assertEquals("£1,234.50", Money.format(new BigDecimal("1234.5")));
        assertEquals("-£5.00", Money.format(new BigDecimal("-5")));
    }

    @Test
    void decimalAdditionIsExact() {
        BigDecimal sum = Money.of("0.10").add(Money.of("0.20"));
        assertEquals(Money.of("0.30"), sum);
    }
}
