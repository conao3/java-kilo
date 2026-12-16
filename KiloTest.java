import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

public class KiloTest {
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private static void dimensions(String input, int rows, int columns) throws IOException {
        equal(Arrays.toString(new int[]{rows, columns}),
                Arrays.toString(Kilo.parseWindowSize(input)));
    }

    private static void invalidSize(String input) {
        try {
            Kilo.parseWindowSize(input);
            throw new AssertionError("Accepted invalid size: " + input);
        } catch (IOException expected) {
            equal("Invalid terminal size: " + input, expected.getMessage());
        }
    }

    private static void keys(String input, int... expected) throws Exception {
        var reader = new Kilo.KeyReader(new ByteArrayInputStream(
                input.getBytes(StandardCharsets.ISO_8859_1)));
        for (int key : expected) {
            equal(key, reader.readKey());
        }
        equal(-1, reader.readKey());
    }

    private static void testKeyReader() throws Exception {
        keys("wasd\u0000\u00ff\u0011", 'w', 'a', 's', 'd', 0, 255, Kilo.ctrlKey('q'));
        keys("\u001b[A\u001b[B\u001b[C\u001b[D", 'w', 's', 'd', 'a');
        keys("\u001bOA\u001bOB\u001bOC\u001bOD", 'w', 's', 'd', 'a');

        keys("\u001b[H\u001b[F\u001bOH\u001bOF", Kilo.HOME, Kilo.END, Kilo.HOME, Kilo.END);
        keys("\u001b[1~\u001b[4~\u001b[7~\u001b[8~", Kilo.HOME, Kilo.END, Kilo.HOME, Kilo.END);

        keys("\u001b", Kilo.ESCAPE);
        keys("\u001b[", Kilo.ESCAPE);
        keys("\u001ba", Kilo.ESCAPE, 'a');
        keys("\u001b[15~d", Kilo.ESCAPE, 'd');
        keys("\u001b[\u0011", Kilo.ESCAPE, Kilo.ctrlKey('q'));
        keys("\u001b[\u001b[A", Kilo.ESCAPE, 'w');
    }

    private static void testCursor() {
        var cursor = new Kilo.Cursor(2, 3);
        equal(false, cursor.move('a'));
        equal(false, cursor.move('w'));
        equal(true, cursor.move('s'));
        equal(false, cursor.move('s'));
        equal(true, cursor.move('d'));
        equal(true, cursor.move('d'));
        equal(false, cursor.move('d'));
        equal(false, cursor.move(Kilo.END));
        equal(1, cursor.row);
        equal(2, cursor.column);
        equal(true, cursor.move(Kilo.HOME));
        equal(1, cursor.row);
        equal(0, cursor.column);
        equal(true, cursor.move(Kilo.END));
        equal(2, cursor.column);
        equal(false, cursor.move('x'));

        var tiny = new Kilo.Cursor(1, 1);
        for (int key : new int[]{'w', 'a', 's', 'd', Kilo.HOME, Kilo.END}) {
            equal(false, tiny.move(key));
        }
    }

    private static void testRender() {
        var cursor = new Kilo.Cursor(3, 4);
        cursor.move('s');
        cursor.move(Kilo.END);
        equal("\u001b[?25l\u001b[H\u001b[K~\r\n\u001b[KKilo\r\n\u001b[K~\u001b[2;4H\u001b[?25h",
                Kilo.render(cursor));
        equal("\u001b[?25l\u001b[H\u001b[KK\u001b[1;1H\u001b[?25h",
                Kilo.render(new Kilo.Cursor(1, 1)));
        equal(true, Kilo.render(new Kilo.Cursor(3, 40)).contains(
                "~" + " ".repeat(5) + "Kilo editor -- version " + Kilo.KILO_VERSION));
    }

    public static void main(String[] args) throws Exception {
        dimensions(" 24\t80\n", 24, 80);
        dimensions("0 0", 24, 80);
        dimensions("1 0", 1, 80);
        dimensions("0 1", 24, 1);
        invalidSize("");
        invalidSize("24 -1");
        invalidSize("rows cols");
        invalidSize("24 80 12");
        invalidSize("9999999999 80");
        testKeyReader();
        testCursor();
        testRender();
        System.out.println("Kilo unit tests passed.");
    }
}
