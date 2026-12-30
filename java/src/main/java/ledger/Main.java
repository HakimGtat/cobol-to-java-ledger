package ledger;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Main {
    static final int CLEAN = 0;
    static final int NEEDS_REVIEW = 4;
    static final int ABORTED = 16;

    private Main() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: java -jar ledger.jar <input folder> <output folder>");
            System.exit(2);
        }
        System.exit(run(Path.of(args[0]), Path.of(args[1]), System.out));
    }

    /** Runs the batch and returns the same return code as the COBOL program. */
    static int run(Path input, Path output, PrintStream console) throws IOException {
        Files.createDirectories(output);
        try (LedgerBatch batch = new LedgerBatch(input, output)) {
            ControlTotals totals = batch.run();
            console.printf(
                    "LEDGER FINISHED: %07d ACCOUNTS, %07d POSTED, %07d REJECTED%n",
                    totals.accounts, totals.posted, totals.rejected);
            return totals.rejected > 0 || totals.overLimit > 0 ? NEEDS_REVIEW : CLEAN;
        } catch (BatchAbort abort) {
            console.printf("LEDGER ABORTED: %s%n", abort.getMessage());
            return ABORTED;
        }
    }
}
