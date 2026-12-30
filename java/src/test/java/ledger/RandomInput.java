package ledger;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * Makes numbered folders of random input, damaged on purpose in places, for scripts/compare.sh.
 * The same first seed always gives the same files.
 */
public final class RandomInput {
    private final Random random;

    private RandomInput(long seed) {
        random = new Random(seed);
    }

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args[0]);
        int count = Integer.parseInt(args[1]);
        long firstSeed = Long.parseLong(args[2]);
        for (int i = 0; i < count; i++) {
            Path folder = Files.createDirectories(root.resolve(String.valueOf(firstSeed + i)));
            new RandomInput(firstSeed + i).write(folder);
        }
    }

    private void write(Path folder) throws IOException {
        StringBuilder master = new StringBuilder();
        StringBuilder transactions = new StringBuilder();
        int account = 0;
        int accounts = random.nextInt(60);
        for (int i = 0; i < accounts; i++) {
            account += 1 + random.nextInt(5);
            // Now and then break the sort order, which must stop both programs.
            int number = oneIn(2000) ? account - 5 : account;
            String name = FixedWidth.pad("CUSTOMER " + random.nextInt(1000), 20);
            String rate = String.format("%05d", oneIn(20) ? random.nextInt(100000) : 500 * random.nextInt(4));
            master.append(damage(String.format("%06d", Math.max(number, 0)) + name + money(true) + rate + "20261130", 3000))
                    .append('\n');
            for (int t = random.nextInt(5); t > 0; t--) {
                int target = oneIn(12) ? account + 1 : account;
                transactions.append(transaction(target)).append('\n');
                if (target > account) {
                    break;
                }
            }
        }
        String days = String.format("%03d", random.nextBoolean() ? 73 : random.nextInt(oneIn(10) ? 1000 : 100));
        save(folder, "PARMFILE", damage("20261229" + days, 100) + "\n");
        save(folder, "OLDMAST", master.toString());
        save(folder, "TRANFILE", transactions.toString());
    }

    private String transaction(int account) {
        char type = "CCPPA".charAt(random.nextInt(5));
        String line = String.format("%06d", account) + type + money(type == 'A') + "20261229"
                + String.format("REF%07d", random.nextInt(10_000_000));
        return damage(line, 15);
    }

    private String money(boolean maySign) {
        long cents = switch (random.nextInt(10)) {
            case 0 -> 999_999_999L - random.nextInt(1000);
            case 1 -> 0;
            case 2, 3, 4 -> 50L * random.nextInt(40_000); // often lands on exactly half a cent
            default -> random.nextInt(2_000_000);
        };
        boolean negative = maySign && random.nextInt(3) == 0;
        String field = ZonedDecimal.encode(BigDecimal.valueOf(negative ? -cents : cents, 2));
        if (cents == 0 && negative) {
            return "00000000}";
        }
        // Some systems leave a plain digit where the sign character should be.
        return oneIn(10) ? String.format("%09d", cents) : field;
    }

    /** One time in n, changes a character or cuts the line short. */
    private String damage(String line, int n) {
        if (!oneIn(n)) {
            return line;
        }
        int at = random.nextInt(line.length());
        if (random.nextInt(4) == 0) {
            return line.substring(0, at);
        }
        char wrong = " -.X{}J0\u00c9".charAt(random.nextInt(9));
        return line.substring(0, at) + wrong + line.substring(at + 1);
    }

    private boolean oneIn(int n) {
        return random.nextInt(n) == 0;
    }

    private static void save(Path folder, String name, String text) throws IOException {
        Files.writeString(folder.resolve(name), text, StandardCharsets.ISO_8859_1);
    }
}
