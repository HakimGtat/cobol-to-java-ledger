package ledger;

import java.math.BigDecimal;
import java.math.BigInteger;

/** One line of the account master file. */
record Account(String number, String name, BigDecimal balance, BigDecimal annualRate, String lastActivity) {
    private static final int RECORD_LENGTH = 48;

    /** Returns null when the number, balance or rate is not numeric. */
    static Account parse(String line) {
        String record = FixedWidth.pad(line, RECORD_LENGTH);
        String number = record.substring(0, 6);
        String balance = record.substring(26, 35);
        String rate = record.substring(35, 40);
        if (!FixedWidth.isDigits(number) || !ZonedDecimal.isValid(balance) || !FixedWidth.isDigits(rate)) {
            return null;
        }
        return new Account(
                number,
                record.substring(6, 26),
                ZonedDecimal.decode(balance),
                new BigDecimal(new BigInteger(rate), 4), // PIC 9V9(4): 08500 is 0.8500
                record.substring(40, 48));
    }

    String toRecord() {
        return number
                + name
                + ZonedDecimal.encode(balance)
                + String.format("%05d", annualRate.unscaledValue())
                + lastActivity;
    }

    Account with(BigDecimal newBalance, String newLastActivity) {
        return new Account(number, name, newBalance, annualRate, newLastActivity);
    }
}
