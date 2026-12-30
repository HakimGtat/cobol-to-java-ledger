# Ledger migration: COBOL to Java

A nightly COBOL batch program, rewritten in Java and tested to produce the same files, byte for byte.

[![Tests](https://github.com/HakimGtat/cobol-to-java-ledger/actions/workflows/tests.yml/badge.svg)](https://github.com/HakimGtat/cobol-to-java-ledger/actions/workflows/tests.yml)

![One interest amount cut in half. The top half, from COBOL, reads 0.46. The bottom half, from a Java version with a rounding mistake, reads 0.45](docs/showcase.png)

The picture is from the page in `showcase/`. Download the repository and open `showcase/index.html` to
switch between ways of rounding and see which cents go wrong.

| | |
| --- | --- |
| **Built with** | COBOL (GnuCOBOL), Java 21, Maven, JUnit |
| **Does** | Posts charges, payments and adjustments to customer accounts, adds interest and prints a report |
| **Tested** | Java output matches recorded COBOL output in 7 scenarios, including half-cent rounding and bad input. Both programs also run on 1,000 random nights after every change |

The COBOL program is in `cobol/LEDGER.cbl` and the Java version is in `java/`. This is a personal learning
project. All customers, rates and amounts are made up.

## Files

| Name | Direction | Contents |
| --- | --- | --- |
| `PARMFILE` | in | Run date and number of interest days |
| `OLDMAST` | in | Accounts, sorted by number |
| `TRANFILE` | in | Charges (C), payments (P) and adjustments (A), sorted by account |
| `NEWMAST` | out | Updated accounts |
| `REJFILE` | out | Transactions that could not be posted, with the reason |
| `RPTFILE` | out | Printed report with control totals |

Return code 0 is a clean run, 4 means rejected transactions or skipped interest need a look, and 16
means the run stopped and its output must not be used.

![The report written by the Java version, and a run of 200 random inputs where COBOL and Java output is identical](docs/report.png)

## Run the Java version

Needs JDK 21 and Maven. Works on Windows, macOS and Linux.

    cd java
    mvn package
    java -jar target/ledger.jar ../scenarios/01-normal-night/input ../build/out

`mvn package` also runs the tests. They compare Java with output recorded from COBOL, so no COBOL
compiler is needed.

## Run the COBOL version

Needs Linux, or Ubuntu under WSL on Windows, with GnuCOBOL 3: `sudo apt install gnucobol`

    scripts/record.sh           # run COBOL on every scenario and save its output as expected results
    scripts/compare.sh 200      # run both programs on 200 random inputs, stop at the first difference

`compare.sh` also needs the JDK and Maven.

## Record layouts

Positions count from 1. Amounts have two decimals that are not stored as a point. The last character
of an amount also holds its sign: `{` and `A`-`I` are +0 to +9, `}` and `J`-`R` are -0 to -9.

| File | Positions |
| --- | --- |
| `PARMFILE` | 1-8 run date, 9-11 interest days |
| `OLDMAST`, `NEWMAST` | 1-6 account, 7-26 name, 27-35 balance, 36-40 yearly rate (`00850` is 0.0850), 41-48 last activity |
| `TRANFILE` | 1-6 account, 7 type, 8-16 amount, 17-24 date, 25-34 reference |

## Known limits

- The files are plain text lines. A real mainframe extract would usually also need EBCDIC and packed
  decimal (`COMP-3`) handling.
- Compared using GnuCOBOL 3.1.2, not IBM Enterprise COBOL.
- Lines longer than the record layout are not covered by the comparison.
- Dates are checked for digits only, so 20269999 is accepted by both versions.
