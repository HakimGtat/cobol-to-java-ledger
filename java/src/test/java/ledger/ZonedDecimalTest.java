package ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ZonedDecimalTest {

    @ParameterizedTest
    @CsvSource({"00001250{, 125.00", "00001250}, -125.00", "00000001A, 0.11", "00000001J, -0.11",
        "99999999I, 9999999.99", "99999999R, -9999999.99"})
    void convertsBothWays(String field, BigDecimal amount) {
        assertEquals(amount, ZonedDecimal.decode(field));
        assertEquals(field, ZonedDecimal.encode(amount));
    }

    @Test
    void readsPlainDigitsAsPositive() {
        assertEquals(new BigDecimal("125.05"), ZonedDecimal.decode("000012505"));
    }

    @Test
    void negativeZeroBecomesPositiveZero() {
        assertEquals("00000000{", ZonedDecimal.encode(ZonedDecimal.decode("00000000}")));
    }

    @Test
    void refusesAnythingElse() {
        assertFalse(ZonedDecimal.isValid("00001250S"));
        assertFalse(ZonedDecimal.isValid("0000 250{"));
        assertFalse(ZonedDecimal.isValid("0001250{"));
        assertFalse(ZonedDecimal.isValid("         "));
    }

    @Test
    void knowsTheLargestAmountThatFits() {
        assertTrue(ZonedDecimal.fits(new BigDecimal("-9999999.99")));
        assertFalse(ZonedDecimal.fits(new BigDecimal("10000000.00")));
    }
}
