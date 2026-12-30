      *****************************************************************
      * LEDGER   - NIGHTLY ACCOUNT LEDGER UPDATE
      *
      * READS   PARMFILE  RUN DATE AND NUMBER OF INTEREST DAYS
      *         OLDMAST   ACCOUNT MASTER,  ASCENDING ACCOUNT NUMBER
      *         TRANFILE  TRANSACTIONS,    ASCENDING ACCOUNT NUMBER
      * WRITES  NEWMAST   UPDATED ACCOUNT MASTER
      *         REJFILE   TRANSACTIONS THAT COULD NOT BE POSTED
      *         RPTFILE   PRINTED LEDGER REPORT WITH CONTROL TOTALS
      *
      * RETURN CODE   0 = CLEAN RUN
      *               4 = FINISHED, BUT SOMETHING NEEDS A HUMAN LOOK
      *              16 = STOPPED, OUTPUT FILES MUST NOT BE USED
      *****************************************************************
       IDENTIFICATION DIVISION.
       PROGRAM-ID. LEDGER.

       ENVIRONMENT DIVISION.
       INPUT-OUTPUT SECTION.
       FILE-CONTROL.
           SELECT PARM-FILE   ASSIGN TO "PARMFILE"
               ORGANIZATION LINE SEQUENTIAL FILE STATUS WS-STATUS.
           SELECT OLD-MASTER  ASSIGN TO "OLDMAST"
               ORGANIZATION LINE SEQUENTIAL FILE STATUS WS-STATUS.
           SELECT TRAN-FILE   ASSIGN TO "TRANFILE"
               ORGANIZATION LINE SEQUENTIAL FILE STATUS WS-STATUS.
           SELECT NEW-MASTER  ASSIGN TO "NEWMAST"
               ORGANIZATION LINE SEQUENTIAL FILE STATUS WS-STATUS.
           SELECT REJECT-FILE ASSIGN TO "REJFILE"
               ORGANIZATION LINE SEQUENTIAL FILE STATUS WS-STATUS.
           SELECT REPORT-FILE ASSIGN TO "RPTFILE"
               ORGANIZATION LINE SEQUENTIAL FILE STATUS WS-STATUS.

       DATA DIVISION.
       FILE SECTION.
       FD  PARM-FILE.
       01  PARM-RECORD.
           05  PM-RUN-DATE.
               10  PM-YEAR             PIC 9(4).
               10  PM-MONTH            PIC 9(2).
               10  PM-DAY              PIC 9(2).
           05  PM-INTEREST-DAYS        PIC 9(3).

       FD  OLD-MASTER.
       01  OLD-MASTER-RECORD.
           05  OM-ACCOUNT              PIC X(6).
           05  OM-NAME                 PIC X(20).
           05  OM-BALANCE              PIC S9(7)V99.
           05  OM-RATE                 PIC 9V9(4).
           05  OM-LAST-ACTIVITY        PIC X(8).

       FD  TRAN-FILE.
       01  TRAN-RECORD.
           05  TR-ACCOUNT              PIC X(6).
           05  TR-TYPE                 PIC X.
               88  TR-CHARGE               VALUE "C".
               88  TR-PAYMENT              VALUE "P".
               88  TR-ADJUSTMENT           VALUE "A".
               88  TR-TYPE-VALID           VALUE "C" "P" "A".
           05  TR-AMOUNT               PIC S9(7)V99.
           05  TR-DATE                 PIC X(8).
           05  TR-REFERENCE            PIC X(10).

       FD  NEW-MASTER.
       01  NEW-MASTER-RECORD.
           05  NM-ACCOUNT              PIC X(6).
           05  NM-NAME                 PIC X(20).
           05  NM-BALANCE              PIC S9(7)V99.
           05  NM-RATE                 PIC 9V9(4).
           05  NM-LAST-ACTIVITY        PIC X(8).

       FD  REJECT-FILE.
       01  REJECT-RECORD               PIC X(55).

       FD  REPORT-FILE.
       01  REPORT-RECORD               PIC X(132).

       WORKING-STORAGE SECTION.
       01  WS-STATUS                   PIC XX.
       01  WS-ABORT-MESSAGE            PIC X(60).

      *    THE TRANSACTION EXACTLY AS IT ARRIVED. THE NUMERIC TEST CAN
      *    REWRITE A SIGN CHARACTER IN TRAN-RECORD, SO REJECTS ARE
      *    PRINTED FROM THIS COPY.
       01  WS-TRAN-AS-READ             PIC X(34).

       01  RJ-LINE.
           05  RJ-TRANSACTION          PIC X(34).
           05  FILLER                  PIC X VALUE SPACE.
           05  RJ-REASON               PIC X(20).

       01  WS-KEYS.
           05  WS-MASTER-KEY           PIC X(6) VALUE LOW-VALUES.
           05  WS-TRAN-KEY             PIC X(6) VALUE LOW-VALUES.
           05  WS-PREV-MASTER-KEY      PIC X(6) VALUE LOW-VALUES.
           05  WS-PREV-TRAN-KEY        PIC X(6) VALUE LOW-VALUES.

       01  WS-SWITCHES.
           05  WS-TRAN-SWITCH          PIC X.
               88  TRAN-READY              VALUE "Y".
               88  TRAN-NOT-READY          VALUE "N".

       01  WS-ACCOUNT-WORK.
           05  WS-BALANCE              PIC S9(7)V99.
           05  WS-CHARGES              PIC S9(11)V99.
           05  WS-PAYMENTS             PIC S9(11)V99.
           05  WS-ADJUSTMENTS          PIC S9(11)V99.
           05  WS-INTEREST             PIC S9(9)V99.
           05  WS-OVER-LIMIT           PIC X.

       01  WS-TOTALS.
           05  WT-OPENING              PIC S9(11)V99 VALUE ZERO.
           05  WT-CHARGES              PIC S9(11)V99 VALUE ZERO.
           05  WT-PAYMENTS             PIC S9(11)V99 VALUE ZERO.
           05  WT-ADJUSTMENTS          PIC S9(11)V99 VALUE ZERO.
           05  WT-INTEREST             PIC S9(11)V99 VALUE ZERO.
           05  WT-CLOSING              PIC S9(11)V99 VALUE ZERO.
           05  WT-PROOF                PIC S9(11)V99 VALUE ZERO.

       01  WS-COUNTERS.
           05  WC-MASTERS              PIC 9(7) VALUE ZERO.
           05  WC-TRANS                PIC 9(7) VALUE ZERO.
           05  WC-POSTED               PIC 9(7) VALUE ZERO.
           05  WC-REJECTED             PIC 9(7) VALUE ZERO.
           05  WC-OVER-LIMIT           PIC 9(7) VALUE ZERO.
           05  WC-PAGE                 PIC 9(4) VALUE ZERO.
           05  WC-LINES                PIC 9(3) VALUE ZERO.
       78  LINES-PER-PAGE              VALUE 20.

       01  HD-TITLE.
           05  FILLER                  PIC X(31)
               VALUE "NIGHTLY LEDGER UPDATE  RUN DATE".
           05  FILLER                  PIC X VALUE SPACE.
           05  HD-YEAR                 PIC 9(4).
           05  FILLER                  PIC X VALUE "-".
           05  HD-MONTH                PIC 9(2).
           05  FILLER                  PIC X VALUE "-".
           05  HD-DAY                  PIC 9(2).
           05  FILLER                  PIC X(16)
               VALUE "  INTEREST DAYS ".
           05  HD-DAYS                 PIC ZZ9.
           05  FILLER                  PIC X(7) VALUE "  PAGE ".
           05  HD-PAGE                 PIC ZZZ9.

       01  HD-COLUMNS.
           05  FILLER PIC X(28) VALUE "ACCT   NAME".
           05  FILLER PIC X(16) VALUE "        OPENING".
           05  FILLER PIC X(16) VALUE "        CHARGES".
           05  FILLER PIC X(16) VALUE "       PAYMENTS".
           05  FILLER PIC X(16) VALUE "    ADJUSTMENTS".
           05  FILLER PIC X(16) VALUE "       INTEREST".
           05  FILLER PIC X(16) VALUE "        CLOSING".

       01  DL-DETAIL.
           05  DL-ACCOUNT              PIC X(6).
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-NAME                 PIC X(20).
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-OPENING              PIC ZZZ,ZZZ,ZZ9.99-.
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-CHARGES              PIC ZZZ,ZZZ,ZZ9.99-.
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-PAYMENTS             PIC ZZZ,ZZZ,ZZ9.99-.
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-ADJUSTMENTS          PIC ZZZ,ZZZ,ZZ9.99-.
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-INTEREST             PIC ZZZ,ZZZ,ZZ9.99-.
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-CLOSING              PIC ZZZ,ZZZ,ZZ9.99-.
           05  FILLER                  PIC X VALUE SPACE.
           05  DL-FLAG                 PIC X.

       01  TL-MONEY.
           05  TL-LABEL                PIC X(28).
           05  TL-AMOUNT               PIC ZZ,ZZZ,ZZZ,ZZ9.99-.

       01  TL-COUNT.
           05  TC-LABEL                PIC X(28).
           05  TC-NUMBER               PIC Z,ZZZ,ZZ9.

       PROCEDURE DIVISION.
       0000-MAIN.
           PERFORM 1000-INITIALIZE
           PERFORM 2000-PROCESS-MASTER
               UNTIL WS-MASTER-KEY = HIGH-VALUES
           PERFORM 2100-REJECT-UNMATCHED
               UNTIL WS-TRAN-KEY = HIGH-VALUES
           PERFORM 8000-FINISH
           STOP RUN.

      *----------------------------------------------------------------
      * OPEN EVERYTHING, CHECK THE PARAMETERS, READ ONE RECORD AHEAD
      *----------------------------------------------------------------
       1000-INITIALIZE.
           OPEN INPUT PARM-FILE
           MOVE "CANNOT OPEN PARMFILE" TO WS-ABORT-MESSAGE
           PERFORM 9000-CHECK-OPEN
           READ PARM-FILE
               AT END
                   MOVE "PARMFILE IS EMPTY" TO WS-ABORT-MESSAGE
                   PERFORM 9900-ABORT
           END-READ
           IF PM-RUN-DATE IS NOT NUMERIC
              OR PM-INTEREST-DAYS IS NOT NUMERIC
              OR PM-MONTH < 1 OR PM-MONTH > 12
              OR PM-DAY < 1 OR PM-DAY > 31
               MOVE "PARMFILE IS NOT VALID" TO WS-ABORT-MESSAGE
               PERFORM 9900-ABORT
           END-IF
           MOVE PM-YEAR          TO HD-YEAR
           MOVE PM-MONTH         TO HD-MONTH
           MOVE PM-DAY           TO HD-DAY
           MOVE PM-INTEREST-DAYS TO HD-DAYS

           OPEN INPUT OLD-MASTER
           MOVE "CANNOT OPEN OLDMAST" TO WS-ABORT-MESSAGE
           PERFORM 9000-CHECK-OPEN
           OPEN INPUT TRAN-FILE
           MOVE "CANNOT OPEN TRANFILE" TO WS-ABORT-MESSAGE
           PERFORM 9000-CHECK-OPEN
           OPEN OUTPUT NEW-MASTER
           MOVE "CANNOT OPEN NEWMAST" TO WS-ABORT-MESSAGE
           PERFORM 9000-CHECK-OPEN
           OPEN OUTPUT REJECT-FILE
           MOVE "CANNOT OPEN REJFILE" TO WS-ABORT-MESSAGE
           PERFORM 9000-CHECK-OPEN
           OPEN OUTPUT REPORT-FILE
           MOVE "CANNOT OPEN RPTFILE" TO WS-ABORT-MESSAGE
           PERFORM 9000-CHECK-OPEN

           PERFORM 3000-READ-MASTER
           PERFORM 3100-READ-TRANSACTION.

      *----------------------------------------------------------------
      * ONE ACCOUNT: POST ITS TRANSACTIONS, ADD INTEREST, WRITE IT OUT
      *----------------------------------------------------------------
       2000-PROCESS-MASTER.
           PERFORM 2100-REJECT-UNMATCHED
               UNTIL WS-TRAN-KEY >= WS-MASTER-KEY

           MOVE OLD-MASTER-RECORD TO NEW-MASTER-RECORD
           MOVE OM-BALANCE TO WS-BALANCE
           MOVE ZERO TO WS-CHARGES WS-PAYMENTS WS-ADJUSTMENTS
                        WS-INTEREST
           MOVE SPACE TO WS-OVER-LIMIT

           PERFORM 2200-POST-TRANSACTION
               UNTIL WS-TRAN-KEY NOT = WS-MASTER-KEY

           PERFORM 2300-ADD-INTEREST

           ADD OM-BALANCE     TO WT-OPENING
           ADD WS-CHARGES     TO WT-CHARGES
           ADD WS-PAYMENTS    TO WT-PAYMENTS
           ADD WS-ADJUSTMENTS TO WT-ADJUSTMENTS
           ADD WS-INTEREST    TO WT-INTEREST
           ADD WS-BALANCE     TO WT-CLOSING

           COMPUTE NM-BALANCE = WS-BALANCE
           WRITE NEW-MASTER-RECORD
           PERFORM 4000-PRINT-DETAIL
           PERFORM 3000-READ-MASTER.

       2100-REJECT-UNMATCHED.
           MOVE "NO SUCH ACCOUNT" TO RJ-REASON
           PERFORM 3200-WRITE-REJECT
           PERFORM 3100-READ-TRANSACTION.

      *    ON SIZE ERROR LEAVES THE BALANCE AS IT WAS, SO A REJECTED
      *    TRANSACTION HAS NO EFFECT ON THE ACCOUNT.
       2200-POST-TRANSACTION.
           EVALUATE TRUE
               WHEN TR-CHARGE
                   ADD TR-AMOUNT TO WS-BALANCE
                       ON SIZE ERROR
                           PERFORM 2210-REJECT-OVERFLOW
                       NOT ON SIZE ERROR
                           ADD TR-AMOUNT TO WS-CHARGES
                           PERFORM 2220-COUNT-POSTED
                   END-ADD
               WHEN TR-PAYMENT
                   SUBTRACT TR-AMOUNT FROM WS-BALANCE
                       ON SIZE ERROR
                           PERFORM 2210-REJECT-OVERFLOW
                       NOT ON SIZE ERROR
                           ADD TR-AMOUNT TO WS-PAYMENTS
                           PERFORM 2220-COUNT-POSTED
                   END-SUBTRACT
               WHEN TR-ADJUSTMENT
                   ADD TR-AMOUNT TO WS-BALANCE
                       ON SIZE ERROR
                           PERFORM 2210-REJECT-OVERFLOW
                       NOT ON SIZE ERROR
                           ADD TR-AMOUNT TO WS-ADJUSTMENTS
                           PERFORM 2220-COUNT-POSTED
                   END-ADD
           END-EVALUATE
           PERFORM 3100-READ-TRANSACTION.

       2210-REJECT-OVERFLOW.
           MOVE "BALANCE OVERFLOW" TO RJ-REASON
           PERFORM 3200-WRITE-REJECT.

       2220-COUNT-POSTED.
           ADD 1 TO WC-POSTED
           MOVE TR-DATE TO NM-LAST-ACTIVITY.

      *    SIMPLE INTEREST ON MONEY OWED. CREDIT BALANCES EARN NOTHING.
      *    ROUNDED MEANS HALF A CENT GOES UP, AWAY FROM ZERO.
       2300-ADD-INTEREST.
           IF WS-BALANCE > ZERO
               COMPUTE WS-INTEREST ROUNDED =
                   WS-BALANCE * OM-RATE * PM-INTEREST-DAYS / 365
               ADD WS-INTEREST TO WS-BALANCE
                   ON SIZE ERROR
                       MOVE ZERO TO WS-INTEREST
                       MOVE "*" TO WS-OVER-LIMIT
                       ADD 1 TO WC-OVER-LIMIT
               END-ADD
           END-IF.

      *----------------------------------------------------------------
      * INPUT, WITH THE CHECKS THAT KEEP BAD DATA OUT OF THE LEDGER
      *----------------------------------------------------------------
       3000-READ-MASTER.
           READ OLD-MASTER
               AT END
                   MOVE HIGH-VALUES TO WS-MASTER-KEY
               NOT AT END
                   ADD 1 TO WC-MASTERS
                   IF OM-ACCOUNT IS NOT NUMERIC
                      OR OM-BALANCE IS NOT NUMERIC
                      OR OM-RATE IS NOT NUMERIC
                       MOVE SPACES TO WS-ABORT-MESSAGE
                       STRING "BAD MASTER RECORD " WC-MASTERS
                           DELIMITED BY SIZE INTO WS-ABORT-MESSAGE
                       PERFORM 9900-ABORT
                   END-IF
                   MOVE OM-ACCOUNT TO WS-MASTER-KEY
                   IF WS-MASTER-KEY <= WS-PREV-MASTER-KEY
                       MOVE SPACES TO WS-ABORT-MESSAGE
                       STRING "MASTER OUT OF SEQUENCE AT " OM-ACCOUNT
                           DELIMITED BY SIZE INTO WS-ABORT-MESSAGE
                       PERFORM 9900-ABORT
                   END-IF
                   MOVE WS-MASTER-KEY TO WS-PREV-MASTER-KEY
           END-READ.

      *    SKIPS PAST BADLY FORMED TRANSACTIONS, REJECTING EACH ONE.
       3100-READ-TRANSACTION.
           SET TRAN-NOT-READY TO TRUE
           PERFORM 3110-READ-ONE-TRANSACTION UNTIL TRAN-READY.

       3110-READ-ONE-TRANSACTION.
           READ TRAN-FILE INTO WS-TRAN-AS-READ
               AT END
                   MOVE HIGH-VALUES TO WS-TRAN-KEY
                   SET TRAN-READY TO TRUE
               NOT AT END
                   ADD 1 TO WC-TRANS
                   PERFORM 3120-CHECK-TRANSACTION
           END-READ.

       3120-CHECK-TRANSACTION.
           MOVE SPACES TO RJ-REASON
           EVALUATE TRUE
               WHEN TR-ACCOUNT IS NOT NUMERIC
                   MOVE "BAD ACCOUNT NUMBER" TO RJ-REASON
               WHEN NOT TR-TYPE-VALID
                   MOVE "BAD TYPE" TO RJ-REASON
               WHEN TR-AMOUNT IS NOT NUMERIC
                   MOVE "BAD AMOUNT" TO RJ-REASON
               WHEN TR-AMOUNT < ZERO AND NOT TR-ADJUSTMENT
                   MOVE "NEGATIVE AMOUNT" TO RJ-REASON
               WHEN TR-DATE IS NOT NUMERIC
                   MOVE "BAD DATE" TO RJ-REASON
           END-EVALUATE
           IF RJ-REASON NOT = SPACES
               PERFORM 3200-WRITE-REJECT
           ELSE
               MOVE TR-ACCOUNT TO WS-TRAN-KEY
               IF WS-TRAN-KEY < WS-PREV-TRAN-KEY
                   MOVE SPACES TO WS-ABORT-MESSAGE
                   STRING "TRANSACTIONS OUT OF SEQUENCE AT " TR-ACCOUNT
                       DELIMITED BY SIZE INTO WS-ABORT-MESSAGE
                   PERFORM 9900-ABORT
               END-IF
               MOVE WS-TRAN-KEY TO WS-PREV-TRAN-KEY
               SET TRAN-READY TO TRUE
           END-IF.

       3200-WRITE-REJECT.
           MOVE WS-TRAN-AS-READ TO RJ-TRANSACTION
           WRITE REJECT-RECORD FROM RJ-LINE
           ADD 1 TO WC-REJECTED.

      *----------------------------------------------------------------
      * REPORT
      *----------------------------------------------------------------
       4000-PRINT-DETAIL.
           IF WC-PAGE = ZERO OR WC-LINES >= LINES-PER-PAGE
               PERFORM 4100-PRINT-HEADINGS
           END-IF
           MOVE OM-ACCOUNT     TO DL-ACCOUNT
           MOVE OM-NAME        TO DL-NAME
           MOVE OM-BALANCE     TO DL-OPENING
           MOVE WS-CHARGES     TO DL-CHARGES
           MOVE WS-PAYMENTS    TO DL-PAYMENTS
           MOVE WS-ADJUSTMENTS TO DL-ADJUSTMENTS
           MOVE WS-INTEREST    TO DL-INTEREST
           MOVE WS-BALANCE     TO DL-CLOSING
           MOVE WS-OVER-LIMIT  TO DL-FLAG
           WRITE REPORT-RECORD FROM DL-DETAIL
           ADD 1 TO WC-LINES.

       4100-PRINT-HEADINGS.
           IF WC-PAGE > ZERO
               MOVE SPACES TO REPORT-RECORD
               WRITE REPORT-RECORD
           END-IF
           ADD 1 TO WC-PAGE
           MOVE WC-PAGE TO HD-PAGE
           WRITE REPORT-RECORD FROM HD-TITLE
           WRITE REPORT-RECORD FROM HD-COLUMNS
           MOVE ZERO TO WC-LINES.

      *----------------------------------------------------------------
      * CONTROL TOTALS: OPENING PLUS EVERYTHING POSTED MUST EQUAL
      * CLOSING. IF NOT, THE RUN CANNOT BE TRUSTED.
      *----------------------------------------------------------------
       8000-FINISH.
           IF WC-PAGE = ZERO
               PERFORM 4100-PRINT-HEADINGS
           END-IF
           MOVE SPACES TO REPORT-RECORD
           WRITE REPORT-RECORD
           MOVE "OPENING BALANCE"  TO TL-LABEL
           MOVE WT-OPENING         TO TL-AMOUNT
           WRITE REPORT-RECORD FROM TL-MONEY
           MOVE "+ CHARGES"        TO TL-LABEL
           MOVE WT-CHARGES         TO TL-AMOUNT
           WRITE REPORT-RECORD FROM TL-MONEY
           MOVE "- PAYMENTS"       TO TL-LABEL
           MOVE WT-PAYMENTS        TO TL-AMOUNT
           WRITE REPORT-RECORD FROM TL-MONEY
           MOVE "+ ADJUSTMENTS"    TO TL-LABEL
           MOVE WT-ADJUSTMENTS     TO TL-AMOUNT
           WRITE REPORT-RECORD FROM TL-MONEY
           MOVE "+ INTEREST"       TO TL-LABEL
           MOVE WT-INTEREST        TO TL-AMOUNT
           WRITE REPORT-RECORD FROM TL-MONEY
           MOVE "= CLOSING BALANCE" TO TL-LABEL
           MOVE WT-CLOSING         TO TL-AMOUNT
           WRITE REPORT-RECORD FROM TL-MONEY

           MOVE SPACES TO REPORT-RECORD
           WRITE REPORT-RECORD
           MOVE "ACCOUNTS"               TO TC-LABEL
           MOVE WC-MASTERS               TO TC-NUMBER
           WRITE REPORT-RECORD FROM TL-COUNT
           MOVE "TRANSACTIONS READ"      TO TC-LABEL
           MOVE WC-TRANS                 TO TC-NUMBER
           WRITE REPORT-RECORD FROM TL-COUNT
           MOVE "TRANSACTIONS POSTED"    TO TC-LABEL
           MOVE WC-POSTED                TO TC-NUMBER
           WRITE REPORT-RECORD FROM TL-COUNT
           MOVE "TRANSACTIONS REJECTED"  TO TC-LABEL
           MOVE WC-REJECTED              TO TC-NUMBER
           WRITE REPORT-RECORD FROM TL-COUNT
           MOVE "OVER LIMIT, NO INTEREST" TO TC-LABEL
           MOVE WC-OVER-LIMIT            TO TC-NUMBER
           WRITE REPORT-RECORD FROM TL-COUNT

           COMPUTE WT-PROOF = WT-OPENING + WT-CHARGES - WT-PAYMENTS
                            + WT-ADJUSTMENTS + WT-INTEREST
           IF WT-PROOF NOT = WT-CLOSING
              OR WC-POSTED + WC-REJECTED NOT = WC-TRANS
               MOVE "CONTROL TOTALS DO NOT BALANCE"
                   TO WS-ABORT-MESSAGE
               PERFORM 9900-ABORT
           END-IF

           DISPLAY "LEDGER FINISHED: " WC-MASTERS " ACCOUNTS, "
               WC-POSTED " POSTED, " WC-REJECTED " REJECTED"
           IF WC-REJECTED > ZERO OR WC-OVER-LIMIT > ZERO
               MOVE 4 TO RETURN-CODE
           END-IF
           PERFORM 9100-CLOSE-FILES.

       9000-CHECK-OPEN.
           IF WS-STATUS NOT = "00"
               PERFORM 9900-ABORT
           END-IF.

       9100-CLOSE-FILES.
           CLOSE PARM-FILE OLD-MASTER TRAN-FILE
                 NEW-MASTER REJECT-FILE REPORT-FILE.

       9900-ABORT.
           DISPLAY "LEDGER ABORTED: "
               FUNCTION TRIM(WS-ABORT-MESSAGE TRAILING)
           PERFORM 9100-CLOSE-FILES
           MOVE 16 TO RETURN-CODE
           STOP RUN.
