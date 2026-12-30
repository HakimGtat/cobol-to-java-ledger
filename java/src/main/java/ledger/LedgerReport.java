package ledger;

import java.io.IOException;
import java.math.BigDecimal;

/** The printed report: one line per account in pages, then the control totals. */
final class LedgerReport {
    private static final int LINES_PER_PAGE = 20;
    private static final String COLUMNS = FixedWidth.pad("ACCT   NAME", 28)
            + "        OPENING         CHARGES        PAYMENTS"
            + "     ADJUSTMENTS        INTEREST         CLOSING";

    private final LineWriter out;
    private final RunParameters parameters;
    private int page;
    private int linesOnPage;

    LedgerReport(LineWriter out, RunParameters parameters) {
        this.out = out;
        this.parameters = parameters;
    }

    void printAccount(AccountPosting posting) throws IOException {
        if (page == 0 || linesOnPage >= LINES_PER_PAGE) {
            printHeadings();
        }
        out.writeLine(String.join(
                " ",
                posting.account().number(),
                posting.account().name(),
                column(posting.account().balance()),
                column(posting.charges()),
                column(posting.payments()),
                column(posting.adjustments()),
                column(posting.interest()),
                column(posting.balance()),
                posting.overLimit() ? "*" : ""));
        linesOnPage++;
    }

    void printTotals(ControlTotals totals) throws IOException {
        if (page == 0) {
            printHeadings();
        }
        out.writeLine("");
        printMoney("OPENING BALANCE", totals.opening);
        printMoney("+ CHARGES", totals.charges);
        printMoney("- PAYMENTS", totals.payments);
        printMoney("+ ADJUSTMENTS", totals.adjustments);
        printMoney("+ INTEREST", totals.interest);
        printMoney("= CLOSING BALANCE", totals.closing);
        out.writeLine("");
        printCount("ACCOUNTS", totals.accounts);
        printCount("TRANSACTIONS READ", totals.transactionsRead);
        printCount("TRANSACTIONS POSTED", totals.posted);
        printCount("TRANSACTIONS REJECTED", totals.rejected);
        printCount("OVER LIMIT, NO INTEREST", totals.overLimit);
    }

    private void printHeadings() throws IOException {
        if (page > 0) {
            out.writeLine("");
        }
        page++;
        out.writeLine(String.format(
                "NIGHTLY LEDGER UPDATE  RUN DATE %s-%s-%s  INTEREST DAYS %3d  PAGE %4d",
                parameters.year(), parameters.month(), parameters.day(), parameters.interestDays(), page));
        out.writeLine(COLUMNS);
        linesOnPage = 0;
    }

    private void printMoney(String label, BigDecimal amount) throws IOException {
        out.writeLine(FixedWidth.pad(label, 28) + FixedWidth.money(amount, 11));
    }

    private void printCount(String label, int count) throws IOException {
        out.writeLine(FixedWidth.pad(label, 28) + String.format("%,9d", count));
    }

    private static String column(BigDecimal amount) {
        return FixedWidth.money(amount, 9);
    }
}
