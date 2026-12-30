package ledger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Runs every folder in scenarios/ and compares the Java output, byte for byte, with the output
 * recorded from the COBOL program. No COBOL compiler is needed to run this.
 */
class GoldenMasterTest {
    private static final Path SCENARIOS = Path.of("..", "scenarios");

    static List<Path> scenarios() throws IOException {
        try (Stream<Path> folders = Files.list(SCENARIOS)) {
            return folders.filter(Files::isDirectory).sorted().toList();
        }
    }

    @ParameterizedTest
    @MethodSource("scenarios")
    void matchesCobol(Path scenario, @TempDir Path output) throws IOException {
        Path expected = scenario.resolve("expected");
        ByteArrayOutputStream console = new ByteArrayOutputStream();

        int returnCode = Main.run(scenario.resolve("input"), output, new PrintStream(console));

        assertEquals(Files.readString(expected.resolve("RETURNCODE")).trim(), String.valueOf(returnCode));
        assertEquals(Files.readString(expected.resolve("CONSOLE")).trim(), console.toString().trim());
        for (String name : List.of("NEWMAST", "REJFILE", "RPTFILE")) {
            boolean written = Files.exists(expected.resolve(name));
            assertEquals(written, Files.exists(output.resolve(name)), name + " exists");
            if (written) {
                byte[] cobol = Files.readAllBytes(expected.resolve(name));
                byte[] java = Files.readAllBytes(output.resolve(name));
                assertArrayEquals(cobol, java, name);
            }
        }
    }
}
