# Shared by the other scripts.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BUILD="$ROOT/build"
mkdir -p "$BUILD"

build_cobol() {
    # -fsign=EBCDIC stores signs the way an IBM mainframe file shows them: { A-I and } J-R.
    cobc -x -std=default -fsign=EBCDIC -o "$BUILD/ledger" "$ROOT/cobol/LEDGER.cbl"
}

# run_cobol <input folder> <output folder>
# The program only knows names such as OLDMAST. These settings connect each name to a real file,
# which is the job JCL does on a mainframe.
run_cobol() {
    mkdir -p "$2"
    local code=0
    DD_PARMFILE="$1/PARMFILE" DD_OLDMAST="$1/OLDMAST" DD_TRANFILE="$1/TRANFILE" \
    DD_NEWMAST="$2/NEWMAST" DD_REJFILE="$2/REJFILE" DD_RPTFILE="$2/RPTFILE" \
        "$BUILD/ledger" > "$2/CONSOLE" || code=$?
    echo "$code" > "$2/RETURNCODE"
}

# run_java <input folder> <output folder>
run_java() {
    mkdir -p "$2"
    local code=0
    java -jar "$ROOT/java/target/ledger.jar" "$1" "$2" > "$2/CONSOLE" || code=$?
    echo "$code" > "$2/RETURNCODE"
}
