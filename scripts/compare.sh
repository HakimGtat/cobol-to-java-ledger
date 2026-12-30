#!/usr/bin/env bash
# Runs both programs on random input and stops at the first difference.
# Usage: scripts/compare.sh [number of runs] [first seed]
set -euo pipefail
source "$(dirname "$0")/common.sh"
RUNS="${1:-200}"
SEED="${2:-1}"
build_cobol
mvn -q -f "$ROOT/java/pom.xml" package -DskipTests

WORK="$BUILD/random"
rm -rf "$WORK"
java -cp "$ROOT/java/target/classes:$ROOT/java/target/test-classes" ledger.RandomInput "$WORK/input" "$RUNS" "$SEED"
compare_one() {
    local name
    name="$(basename "$1")"
    run_cobol "${1%/}" "$WORK/cobol/$name"
    run_java "${1%/}" "$WORK/java/$name"
    if ! diff -a -r "$WORK/cobol/$name" "$WORK/java/$name"; then
        echo "DIFFERENT for seed $name. Input is in $1"
        return 255 # tells xargs to stop
    fi
}
export -f compare_one run_cobol run_java
export ROOT BUILD WORK
printf '%s\0' "$WORK"/input/*/ | xargs -0 -n 1 -P "$(nproc)" bash -c 'compare_one "$1"' _
echo "$RUNS random runs: COBOL and Java output identical."
cat "$WORK"/cobol/*/RETURNCODE | sort -n | uniq -c | sed 's/$/  (runs, return code)/'
