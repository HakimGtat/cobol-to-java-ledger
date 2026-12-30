package ledger;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Reads and writes COBOL signed money fields: PIC S9(7)V99.
 *
 * <p>The field is nine characters. The decimal point is not stored, and the sign is hidden in the
 * last character: { and A to I mean +0 to +9, } and J to R mean -0 to -9. So 00001250{ is 125.00
 * and 00001250} is -125.00.
 */
final class ZonedDecimal {
    static final int LENGTH = 9;
    static final BigDecimal MAX = new BigDecimal("9999999.99");

    private static final String POSITIVE = "{ABCDEFGHI";
    private static final String NEGATIVE = "}JKLMNOPQR";

    private ZonedDecimal() {}

    static boolean isValid(String field) {
        if (field.length() != LENGTH || !FixedWidth.isDigits(field.substring(0, LENGTH - 1))) {
            return false;
        }
        char last = field.charAt(LENGTH - 1);
        return isDigit(last) || POSITIVE.indexOf(last) >= 0 || NEGATIVE.indexOf(last) >= 0;
    }

    static BigDecimal decode(String field) {
        if (!isValid(field)) {
            throw new IllegalArgumentException("Not a signed number: '" + field + "'");
        }
        char last = field.charAt(LENGTH - 1);
        boolean negative = NEGATIVE.indexOf(last) >= 0;
        // A plain digit in the last position is an unsigned, so positive, number.
        int lastDigit = isDigit(last) ? last - '0' : (negative ? NEGATIVE : POSITIVE).indexOf(last);
        BigDecimal amount =
                new BigDecimal(new BigInteger(field.substring(0, LENGTH - 1) + lastDigit), 2);
        return negative ? amount.negate() : amount;
    }

    static String encode(BigDecimal amount) {
        if (!fits(amount)) {
            throw new IllegalArgumentException("Does not fit S9(7)V99: " + amount);
        }
        String digits = String.format("%09d", amount.abs().setScale(2).unscaledValue());
        int lastDigit = digits.charAt(LENGTH - 1) - '0';
        String signs = amount.signum() < 0 ? NEGATIVE : POSITIVE;
        return digits.substring(0, LENGTH - 1) + signs.charAt(lastDigit);
    }

    /** The Java version of ON SIZE ERROR: would this amount overflow the field? */
    static boolean fits(BigDecimal amount) {
        return amount.abs().compareTo(MAX) <= 0;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
