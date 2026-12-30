package ledger;

import java.math.BigDecimal;

/** One valid line of the transaction file, plus the text it came from in case it is rejected. */
record Transaction(String account, Type type, BigDecimal amount, String date, String asRead) {
    static final int RECORD_LENGTH = 34;

    enum Type {
        CHARGE,
        PAYMENT,
        ADJUSTMENT;

        static Type fromCode(char code) {
            return switch (code) {
                case 'C' -> CHARGE;
                case 'P' -> PAYMENT;
                case 'A' -> ADJUSTMENT;
                default -> null;
            };
        }
    }

    /** Thrown for a line that cannot be a transaction. The message is the reject reason. */
    static final class BadTransaction extends Exception {
        BadTransaction(String reason) {
            super(reason);
        }
    }

    static Transaction parse(String line) throws BadTransaction {
        String record = FixedWidth.pad(line, RECORD_LENGTH);
        String account = record.substring(0, 6);
        Type type = Type.fromCode(record.charAt(6));
        String amountField = record.substring(7, 16);
        String date = record.substring(16, 24);

        if (!FixedWidth.isDigits(account)) {
            throw new BadTransaction("BAD ACCOUNT NUMBER");
        }
        if (type == null) {
            throw new BadTransaction("BAD TYPE");
        }
        if (!ZonedDecimal.isValid(amountField)) {
            throw new BadTransaction("BAD AMOUNT");
        }
        BigDecimal amount = ZonedDecimal.decode(amountField);
        if (amount.signum() < 0 && type != Type.ADJUSTMENT) {
            throw new BadTransaction("NEGATIVE AMOUNT");
        }
        if (!FixedWidth.isDigits(date)) {
            throw new BadTransaction("BAD DATE");
        }
        return new Transaction(account, type, amount, date, record);
    }
}
