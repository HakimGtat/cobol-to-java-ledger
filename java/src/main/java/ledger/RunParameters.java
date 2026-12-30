package ledger;

/** The one-line parameter file: run date (YYYYMMDD) and number of interest days. */
record RunParameters(String year, String month, String day, int interestDays) {

    static RunParameters parse(String line) {
        String record = FixedWidth.pad(line, 11);
        if (!FixedWidth.isDigits(record)) {
            throw new BatchAbort("PARMFILE IS NOT VALID");
        }
        int month = Integer.parseInt(record.substring(4, 6));
        int day = Integer.parseInt(record.substring(6, 8));
        if (month < 1 || month > 12 || day < 1 || day > 31) {
            throw new BatchAbort("PARMFILE IS NOT VALID");
        }
        return new RunParameters(
                record.substring(0, 4),
                record.substring(4, 6),
                record.substring(6, 8),
                Integer.parseInt(record.substring(8, 11)));
    }
}
