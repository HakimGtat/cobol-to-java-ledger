package ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AccountPostingTest {

    private static AccountPosting posting(String balance, String rate) {
        return new AccountPosting(
                new Account("000001", "TEST", new BigDecimal(balance), new BigDecimal(rate), "20260101"));
    }

    private static Transaction transaction(Transaction.Type type, String amount) {
        return new Transaction("000001", type, new BigDecimal(amount), "20261229", "");
    }

    @Test
    void paymentsLowerTheBalanceAndChargesRaiseIt() {
        AccountPosting posting = posting("100.00", "0.0000");
        posting.post(transaction(Transaction.Type.CHARGE, "50.00"));
        posting.post(transaction(Transaction.Type.PAYMENT, "30.00"));
        posting.post(transaction(Transaction.Type.ADJUSTMENT, "-5.00"));
        assertEquals(new BigDecimal("115.00"), posting.balance());
        assertEquals("20261229", posting.updatedAccount().lastActivity());
    }

    @Test
    void overflowChangesNothing() {
        AccountPosting posting = posting("9999999.00", "0.0000");
        assertFalse(posting.post(transaction(Transaction.Type.CHARGE, "1.00")));
        assertEquals(new BigDecimal("9999999.00"), posting.balance());
        assertEquals("20260101", posting.updatedAccount().lastActivity());
    }

    @Test
    void creditBalanceEarnsNoInterest() {
        AccountPosting posting = posting("-500.00", "0.1000");
        posting.addInterest(30);
        assertEquals(new BigDecimal("-500.00"), posting.balance());
    }

    @Test
    void interestThatWouldOverflowIsSkippedAndFlagged() {
        AccountPosting posting = posting("9999999.00", "0.1000");
        posting.addInterest(30);
        assertTrue(posting.overLimit());
        assertEquals(new BigDecimal("9999999.00"), posting.balance());
    }

    /** 45.50 x 0.05 x 73 / 365 is exactly 0.455, so the cent must go up. */
    @Test
    void halfACentRoundsUp() {
        AccountPosting posting = posting("45.50", "0.0500");
        posting.addInterest(73);
        assertEquals(new BigDecimal("0.46"), posting.interest());
    }

    /** Why the program uses BigDecimal: the same sum in double comes out a cent short. */
    @Test
    void doubleWouldLoseACent() {
        double withDouble = Math.round(45.50 * 0.05 * 73 / 365 * 100) / 100.0;
        assertEquals(0.45, withDouble);
    }
}
