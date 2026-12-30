package ledger;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes text lines the way COBOL does: no trailing spaces, and the same line ending everywhere. */
final class LineWriter implements Closeable {
    private final BufferedWriter out;

    LineWriter(Path file) throws IOException {
        out = Files.newBufferedWriter(file, StandardCharsets.ISO_8859_1);
    }

    void writeLine(String line) throws IOException {
        int end = line.length();
        while (end > 0 && line.charAt(end - 1) == ' ') {
            end--;
        }
        out.write(line, 0, end);
        out.write('\n');
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
