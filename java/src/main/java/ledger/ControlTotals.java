package ledger;

import java.math.BigDecimal;

/** Running totals that prove no money and no transaction was lost during the run. */
final class ControlTotals {
    BigDecimal opening = BigDecimal.ZERO;
    BigDecimal charges = BigDecimal.ZERO;
    BigDecimal payments = BigDecimal.ZERO;
    BigDecimal adjustments = BigDecimal.ZERO;
    BigDecimal interest = BigDecimal.ZERO;
    BigDecimal closing = BigDecimal.ZERO;

    int accounts;
    int transactionsRead;
    int posted;
    int rejected;
    int overLimit;

    void add(AccountPosting posting) {
        opening = opening.add(posting.account().balance());
        charges = charges.add(posting.charges());
        payments = payments.add(posting.payments());
        adjustments = adjustments.add(posting.adjustments());
        interest = interest.add(posting.interest());
        closing = closing.add(posting.balance());
        if (posting.overLimit()) {
            overLimit++;
        }
    }

    boolean balance() {
        BigDecimal proof = opening.add(charges).subtract(payments).add(adjustments).add(interest);
        // compareTo, not equals: equals would say 0 and 0.00 are different.
        return proof.compareTo(closing) == 0 && posted + rejected == transactionsRead;
    }
}
