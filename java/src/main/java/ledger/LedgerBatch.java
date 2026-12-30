package ledger;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The nightly run. Both input files are sorted by account number, so one pass through them side by
 * side is enough, and only one account and one transaction are in memory at a time.
 */
final class LedgerBatch implements AutoCloseable {
    private final List<Closeable> openFiles = new ArrayList<>();
    private final RunParameters parameters;
    private final BufferedReader masterFile;
    private final BufferedReader transactionFile;
    private final LineWriter newMaster;
    private final LineWriter rejects;
    private final LedgerReport report;
    private final ControlTotals totals = new ControlTotals();

    private Transaction nextTransaction; // read one ahead; null at end of file
    private String previousAccount = "";
    private String previousTransaction = "";

    LedgerBatch(Path input, Path output) throws IOException {
        try {
            String line = open(input, "PARMFILE").readLine();
            if (line == null) {
                throw new BatchAbort("PARMFILE IS EMPTY");
            }
            parameters = RunParameters.parse(line);
            masterFile = open(input, "OLDMAST");
            transactionFile = open(input, "TRANFILE");
            newMaster = create(output, "NEWMAST");
            rejects = create(output, "REJFILE");
            report = new LedgerReport(create(output, "RPTFILE"), parameters);
        } catch (BatchAbort abort) {
            close(); // the files opened before the one that failed
            throw abort;
        }
    }

    ControlTotals run() throws IOException {
        Account account = readAccount();
        nextTransaction = readTransaction();

        while (account != null) {
            process(account);
            account = readAccount();
        }
        while (nextTransaction != null) {
            rejectUnmatched();
        }

        report.printTotals(totals);
        if (!totals.balance()) {
            throw new BatchAbort("CONTROL TOTALS DO NOT BALANCE");
        }
        return totals;
    }

    private void process(Account account) throws IOException {
        while (nextTransaction != null && nextTransaction.account().compareTo(account.number()) < 0) {
            rejectUnmatched();
        }

        AccountPosting posting = new AccountPosting(account);
        while (nextTransaction != null && nextTransaction.account().equals(account.number())) {
            if (posting.post(nextTransaction)) {
                totals.posted++;
            } else {
                reject(nextTransaction.asRead(), "BALANCE OVERFLOW");
            }
            nextTransaction = readTransaction();
        }
        posting.addInterest(parameters.interestDays());

        totals.add(posting);
        newMaster.writeLine(posting.updatedAccount().toRecord());
        report.printAccount(posting);
    }

    private void rejectUnmatched() throws IOException {
        reject(nextTransaction.asRead(), "NO SUCH ACCOUNT");
        nextTransaction = readTransaction();
    }

    private void reject(String record, String reason) throws IOException {
        rejects.writeLine(record + " " + reason);
        totals.rejected++;
    }

    /** Returns the next account, or null at end of file. A bad master file stops the run. */
    private Account readAccount() throws IOException {
        String line = masterFile.readLine();
        if (line == null) {
            return null;
        }
        totals.accounts++;
        Account account = Account.parse(line);
        if (account == null) {
            throw new BatchAbort(String.format("BAD MASTER RECORD %07d", totals.accounts));
        }
        if (account.number().compareTo(previousAccount) <= 0) {
            throw new BatchAbort("MASTER OUT OF SEQUENCE AT " + account.number());
        }
        previousAccount = account.number();
        return account;
    }

    /** Returns the next well-formed transaction, rejecting any bad ones on the way. */
    private Transaction readTransaction() throws IOException {
        String line;
        while ((line = transactionFile.readLine()) != null) {
            totals.transactionsRead++;
            Transaction transaction;
            try {
                transaction = Transaction.parse(line);
            } catch (Transaction.BadTransaction bad) {
                reject(FixedWidth.pad(line, Transaction.RECORD_LENGTH), bad.getMessage());
                continue;
            }
            if (transaction.account().compareTo(previousTransaction) < 0) {
                throw new BatchAbort("TRANSACTIONS OUT OF SEQUENCE AT " + transaction.account());
            }
            previousTransaction = transaction.account();
            return transaction;
        }
        return null;
    }

    // ISO-8859-1 maps every byte to one character, so column positions always line up.
    private BufferedReader open(Path directory, String name) {
        try {
            BufferedReader file = Files.newBufferedReader(directory.resolve(name), StandardCharsets.ISO_8859_1);
            openFiles.add(file);
            return file;
        } catch (IOException e) {
            throw new BatchAbort("CANNOT OPEN " + name);
        }
    }

    private LineWriter create(Path directory, String name) {
        try {
            LineWriter file = new LineWriter(directory.resolve(name));
            openFiles.add(file);
            return file;
        } catch (IOException e) {
            throw new BatchAbort("CANNOT OPEN " + name);
        }
    }

    @Override
    public void close() throws IOException {
        for (Closeable file : openFiles) {
            file.close();
        }
    }
}
