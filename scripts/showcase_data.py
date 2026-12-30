#!/usr/bin/env python3
"""Writes showcase/data.js from real program output. Nothing on the page is typed by hand.

Needs JDK 21, and the result of `scripts/compare.sh 1000 1` for the thousand random nights.

The COBOL printouts are the recorded files in scenarios/. The Java printouts come from running the
Java program now, once as it is and once for each mistake below, made in a temporary copy.
"""
import json
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NIGHTS = {"normal": "01-normal-night", "half": "02-half-cents"}

EXACT = """balance.multiply(account.annualRate())
                .multiply(BigDecimal.valueOf(days))
                .divide(DAYS_IN_YEAR, 2, RoundingMode.HALF_UP);"""
MISTAKES = {
    "shipped": EXACT,
    "double": """BigDecimal.valueOf(Math.round(balance.doubleValue()
                * account.annualRate().doubleValue() * days / 365 * 100), 2);""",
    "bankers": EXACT.replace("HALF_UP", "HALF_EVEN"),
    "cut": EXACT.replace("HALF_UP", "DOWN"),
}


def run_java(interest_rule):
    with tempfile.TemporaryDirectory() as folder:
        work = Path(folder)
        shutil.copytree(ROOT / "java/src/main/java", work / "src")
        source = work / "src/ledger/AccountPosting.java"
        text = source.read_text()
        assert text.count(EXACT) == 1, "AccountPosting.java changed, so update EXACT"
        source.write_text(text.replace(EXACT, interest_rule))
        subprocess.run(["javac", "-d", work / "classes", *(work / "src/ledger").glob("*.java")], check=True)
        reports = {}
        for key, scenario in NIGHTS.items():
            out = work / key
            subprocess.run(["java", "-cp", work / "classes", "ledger.Main",
                            ROOT / "scenarios" / scenario / "input", out], stdout=subprocess.DEVNULL)
            reports[key] = (out / "RPTFILE").read_text("latin-1").splitlines()
        return reports


def random_nights():
    """One character per random night: 0 clean, 4 needs a look, 6 stopped (return code 16)."""
    folders = sorted((ROOT / "build/random/cobol").iterdir(), key=lambda f: int(f.name))
    codes = [(f / "RETURNCODE").read_text().strip() for f in folders]
    java = [(ROOT / "build/random/java" / f.name / "RETURNCODE").read_text().strip() for f in folders]
    assert len(codes) == 1000 and codes == java
    return "".join(code[-1] for code in codes)


data = {
    "cobol": {key: (ROOT / "scenarios" / scenario / "expected/RPTFILE").read_text("latin-1").splitlines()
              for key, scenario in NIGHTS.items()},
    "java": {name: run_java(rule) for name, rule in MISTAKES.items()},
    "record": (ROOT / "scenarios/01-normal-night/expected/NEWMAST").read_text("latin-1").splitlines()[0],
    "nights": random_nights(),
}
(ROOT / "showcase/data.js").write_text(
    "// Made by scripts/showcase_data.py. Do not edit.\nconst LEDGER = " + json.dumps(data, indent=1) + ";\n")
