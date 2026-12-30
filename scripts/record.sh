#!/usr/bin/env bash
# Runs the COBOL program on every scenario and saves its output as the expected result.
set -euo pipefail
source "$(dirname "$0")/common.sh"
build_cobol
for scenario in "$ROOT"/scenarios/*/; do
    rm -rf "${scenario}expected"
    run_cobol "${scenario}input" "${scenario}expected"
    echo "$(basename "$scenario"): $(cat "${scenario}expected/CONSOLE")"
done
