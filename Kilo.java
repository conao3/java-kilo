import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class Kilo {
    static final String KILO_VERSION = "0.0.1";
    static final int ESCAPE = 0x1b;
    static final int HOME = 256;
    static final int END = 257;
    private static final String SHOW_CURSOR = "\u001b[?25h";

    static byte ctrlKey(char key) {
        return (byte) (key & 0x1f);
    }

    private static String stty(String... args) throws IOException, InterruptedException {
        var command = new String[args.length + 1];
        command[0] = "stty";
        System.arraycopy(args, 0, command, 1, args.length);
        var process = new ProcessBuilder(command)
                .redirectInput(ProcessBuilder.Redirect.INHERIT)
                .redirectErrorStream(true)
                .start();
        try (var output = process.getInputStream()) {
            var result = new String(output.readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.waitFor() != 0) {
                throw new IOException("stty " + args[0] + " failed"
                        + (result.isEmpty() ? "" : ": " + result));
            }
            return result;
        } finally {
            process.destroy();
        }
    }

    static int[] parseWindowSize(String output) throws IOException {
        var fields = output.trim().split("\\s+");
        if (fields.length == 2) {
            for (var field : fields) {
                if (!field.matches("[0-9]+")) {
                    throw new IOException("Invalid terminal size: " + output);
                }
            }
            try {
                int rows = Integer.parseInt(fields[0]);
                int columns = Integer.parseInt(fields[1]);
                // Some pseudoterminals report 0 until their size is first set.
                return new int[]{rows == 0 ? 24 : rows, columns == 0 ? 80 : columns};
            } catch (NumberFormatException e) {
                throw new IOException("Invalid terminal size: " + output, e);
            }
        }
        throw new IOException("Invalid terminal size: " + output);
    }

    static final class KeyReader {
        private static final long ESCAPE_TIMEOUT = TimeUnit.MILLISECONDS.toNanos(60);
        private final InputStream input;
        private int pending = -1;

        KeyReader(InputStream input) {
            this.input = input;
        }

        int readKey() throws IOException, InterruptedException {
            int first = pending == -1 ? input.read() : pending;
            pending = -1;
            if (first != ESCAPE) {
                return first;
            }

            // Block for the first key; only the rest of an escape sequence needs a deadline.
            long deadline = System.nanoTime() + ESCAPE_TIMEOUT;
            int prefix = escapeByte(deadline);
            if (prefix != '[' && prefix != 'O') {
                pending = prefix;
                return ESCAPE;
            }

            var parameters = new StringBuilder();
            for (int i = 0; i < 32; i++) {
                int next = escapeByte(deadline);
                if (next >= 0x40 && next <= 0x7e) {
                    if (parameters.length() == 0) {
                        return cursorKey(next);
                    }
                    if (prefix == '[' && next == '~') {
                        switch (parameters.toString()) {
                            case "1":
                            case "7":
                                return HOME;
                            case "4":
                            case "8":
                                return END;
                            default:
                                break;
                        }
                    }
                    return ESCAPE;
                }
                if (next < 0x20 || next > 0x3f || prefix == 'O') {
                    // Preserve the next ordinary/control key after an incomplete sequence.
                    pending = next;
                    return ESCAPE;
                }
                parameters.append((char) next);
            }
            return ESCAPE;
        }

        private int escapeByte(long deadline) throws IOException, InterruptedException {
            while (input.available() == 0) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    return -1;
                }
                TimeUnit.NANOSECONDS.sleep(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(1)));
            }
            return input.read();
        }

        private static int cursorKey(int key) {
            switch (key) {
                case 'A': return 'w';
                case 'B': return 's';
                case 'C': return 'd';
                case 'D': return 'a';
                case 'H': return HOME;
                case 'F': return END;
                default: return ESCAPE;
            }
        }
    }

    static final class Cursor {
        final int rows;
        final int columns;
        int row;
        int column;

        Cursor(int rows, int columns) {
            this.rows = rows;
            this.columns = columns;
        }

        boolean move(int key) {
            int previousRow = row;
            int previousColumn = column;
            switch (key) {
                case 'w': row = Math.max(0, row - 1); break;
                case 's': row = Math.min(rows - 1, row + 1); break;
                case 'a': column = Math.max(0, column - 1); break;
                case 'd': column = Math.min(columns - 1, column + 1); break;
                case HOME: column = 0; break;
                case END: column = columns - 1; break;
                default: break;
            }
            return row != previousRow || column != previousColumn;
        }
    }

    static String render(Cursor cursor) {
        var screen = new StringBuilder("\u001b[?25l\u001b[H");
        var welcome = "Kilo editor -- version " + KILO_VERSION;
        for (int row = 0; row < cursor.rows; row++) {
            screen.append("\u001b[K");
            if (row == cursor.rows / 3) {
                int padding = (cursor.columns - welcome.length()) / 2;
                if (padding > 0) {
                    screen.append('~').append(" ".repeat(padding - 1));
                }
                screen.append(welcome, 0, Math.min(cursor.columns, welcome.length()));
            } else {
                screen.append('~');
            }
            if (row < cursor.rows - 1) {
                screen.append("\r\n");
            }
        }
        return screen.append("\u001b[").append(cursor.row + 1).append(';')
                .append(cursor.column + 1).append('H').append(SHOW_CURSOR).toString();
    }

    private static void draw(String screen) {
        System.out.print(screen);
        System.out.flush();
    }

    private static void edit() throws IOException, InterruptedException {
        var settings = stty("-g");
        if (settings.isEmpty()) {
            throw new IOException("stty did not return terminal settings");
        }
        try {
            stty("-brkint", "-icrnl", "-inpck", "-istrip", "-ixon", "-opost", "cs8",
                    "-echo", "-icanon", "-iexten", "-isig", "min", "1", "time", "0");
            var size = parseWindowSize(stty("size"));
            var cursor = new Cursor(size[0], size[1]);
            var keys = new KeyReader(System.in);
            try {
                draw(render(cursor));
                int key;
                while ((key = keys.readKey()) != -1 && key != ctrlKey('q')) {
                    if (cursor.move(key)) {
                        draw(render(cursor));
                    }
                }
            } finally {
                draw(SHOW_CURSOR + "\u001b[2J\u001b[H");
            }
        } finally {
            stty(settings);
        }
    }

    private static void usage(PrintStream output) {
        output.println("Usage: java Kilo [--help | --version]");
    }

    static int run(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            usage(System.out);
            System.out.println("Move with arrows or WASD; Home/End jump across a row; Ctrl+Q quits.");
            return 0;
        }
        if (args.length == 1 && args[0].equals("--version")) {
            System.out.println("Kilo " + KILO_VERSION);
            return 0;
        }
        if (args.length != 0) {
            usage(System.err);
            return 2;
        }
        try {
            edit();
            return 0;
        } catch (IOException e) {
            System.err.println("Kilo: " + e.getMessage());
            return 1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Kilo: interrupted");
            return 1;
        }
    }

    public static void main(String[] args) {
        int status = run(args);
        if (status != 0) {
            System.exit(status);
        }
    }
}
