package ledger;

/** Stops the run. The output files must not be used. */
final class BatchAbort extends RuntimeException {
    BatchAbort(String message) {
        super(message);
    }
}
