package ledger;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Tonight's activity on one account. All the money rules are in this class. */
final class AccountPosting {
    private static final BigDecimal DAYS_IN_YEAR = BigDecimal.valueOf(365);

    private final Account account;
    private BigDecimal balance;
    private BigDecimal charges = BigDecimal.ZERO;
    private BigDecimal payments = BigDecimal.ZERO;
    private BigDecimal adjustments = BigDecimal.ZERO;
    private BigDecimal interest = BigDecimal.ZERO;
    private String lastActivity;
    private boolean overLimit;

    AccountPosting(Account account) {
        this.account = account;
        this.balance = account.balance();
        this.lastActivity = account.lastActivity();
    }

    /** Returns false, and changes nothing, when the new balance would not fit the master file. */
    boolean post(Transaction transaction) {
        BigDecimal amount = transaction.amount();
        BigDecimal newBalance =
                transaction.type() == Transaction.Type.PAYMENT ? balance.subtract(amount) : balance.add(amount);
        if (!ZonedDecimal.fits(newBalance)) {
            return false;
        }
        balance = newBalance;
        lastActivity = transaction.date();
        switch (transaction.type()) {
            case CHARGE -> charges = charges.add(amount);
            case PAYMENT -> payments = payments.add(amount);
            case ADJUSTMENT -> adjustments = adjustments.add(amount);
        }
        return true;
    }

    /** Simple interest on money owed. Credit balances earn nothing. */
    void addInterest(int days) {
        if (balance.signum() <= 0) {
            return;
        }
        // Multiply first and divide last, so the only rounding is the final one to the cent.
        BigDecimal amount = balance.multiply(account.annualRate())
                .multiply(BigDecimal.valueOf(days))
                .divide(DAYS_IN_YEAR, 2, RoundingMode.HALF_UP);
        if (ZonedDecimal.fits(balance.add(amount))) {
            interest = amount;
            balance = balance.add(amount);
        } else {
            overLimit = true;
        }
    }

    Account updatedAccount() {
        return account.with(balance, lastActivity);
    }

    Account account() {
        return account;
    }

    BigDecimal balance() {
        return balance;
    }

    BigDecimal charges() {
        return charges;
    }

    BigDecimal payments() {
        return payments;
    }

    BigDecimal adjustments() {
        return adjustments;
    }

    BigDecimal interest() {
        return interest;
    }

    boolean overLimit() {
        return overLimit;
    }
}
