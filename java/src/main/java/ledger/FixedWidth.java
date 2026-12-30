package ledger;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/** Text helpers for records whose fields are found by column position. */
final class FixedWidth {
    private FixedWidth() {}

    /** Pads with spaces, or cuts, to exactly the given width. COBOL does this on every MOVE. */
    static String pad(String text, int width) {
        return text.length() >= width ? text.substring(0, width) : text + " ".repeat(width - text.length());
    }

    static boolean isDigits(String text) {
        return !text.isEmpty() && text.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    /** Same result as the COBOL picture ZZZ,ZZZ,ZZ9.99- with the given number of whole digits. */
    static String money(BigDecimal amount, int wholeDigits) {
        BigInteger cents = amount.abs().setScale(2, RoundingMode.UNNECESSARY).unscaledValue();
        // A COBOL MOVE drops high-order digits that do not fit, without any warning.
        cents = cents.mod(BigInteger.TEN.pow(wholeDigits + 2));
        BigInteger[] parts = cents.divideAndRemainder(BigInteger.valueOf(100));
        int width = wholeDigits + (wholeDigits - 1) / 3;
        return String.format("%," + width + "d.%02d%s", parts[0], parts[1], amount.signum() < 0 ? "-" : " ");
    }
}
