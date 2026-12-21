package souther.compiler.io;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which names a file or a directory is given, held to what Windows and Go answer of them. */
class ANameEveryDiskKeepsAFileOfIsTheOneTakenTest {

    private static final Pattern ESCAPED = Pattern.compile("\\\\u([0-9a-f]{4})");

    /** Names CPython takes, as they are no device's: they are a path's, and refused for that. */
    private static final Set<String> IN_A_PATH = Set.of(".", "..");

    /**
     * {@code windows-reserved-names.txt} is what CPython's {@code ntpath} answers from Microsoft's
     * page ({@code bin/windows-reserved-names.py} writes it again): each device in three cases and
     * every ending the rule reads, the names beside them that are no device, and every ASCII
     * character between two letters. A name is refused where Windows keeps no file of it, and
     * only there, but for {@code .} and {@code ..}.
     */
    @Test
    void aNameIsRefusedWhereWindowsKeepsNoFileOfItAndOnlyThere() throws IOException {
        List<String> lines;
        try (InputStream in = Objects.requireNonNull(
                getClass().getResourceAsStream("windows-reserved-names.txt"))) {
            lines = new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().toList();
        }
        assertTrue(lines.getFirst().startsWith("# CPython "), "which CPython wrote the table");
        assertTrue(lines.size() > 2000, "the table holds every name it asks");
        List<String> missed = new ArrayList<>();
        List<String> needless = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            boolean reserved = line.charAt(0) == '1';
            String name = unescaped(line.substring(2));
            boolean refused = !NameOnEveryDisk.takes(name);
            if (reserved && !refused) {
                missed.add(name);
            } else if (!reserved && refused && !IN_A_PATH.contains(name)) {
                needless.add(name);
            }
        }
        assertEquals(List.of(), missed, "names Windows keeps no file of, taken");
        assertEquals(List.of(), needless, "names Windows keeps a file of, refused");
    }

    /**
     * A name that is no entry of its own is refused: the empty name, {@code .} and {@code ..}, and
     * one Windows may have given another file as its short name, which Go's {@code module} package
     * refuses in a path in the same words. The rest are taken, and a path is taken where each of
     * its parts is.
     */
    @Test
    void aNameThatIsNoEntryOfItsOwnIsNotTaken() {
        for (String refused : List.of("", ".", "..", "ORDERS~1.CLASS", "orders~12", "a~0.tar.gz",
                "~1", "x~1")) {
            assertFalse(NameOnEveryDisk.takes(refused), refused);
        }
        for (String taken : List.of("...x", ".a", "a.b", "a~", "a~1b", "a~b1", "a.b~1",
                "Order.class", "Order$Case.class")) {
            assertTrue(NameOnEveryDisk.takes(taken), taken);
        }
        assertTrue(NameOnEveryDisk.takesEachPartOf("shop/order/Order.class"));
        assertFalse(NameOnEveryDisk.takesEachPartOf("shop/aux/Order.class"));
        assertFalse(NameOnEveryDisk.takesEachPartOf("shop/Con.class"));
        assertFalse(NameOnEveryDisk.takesEachPartOf("shop//Order.class"));
    }

    private static String unescaped(String written) {
        Matcher escape = ESCAPED.matcher(written);
        StringBuilder name = new StringBuilder();
        while (escape.find()) {
            escape.appendReplacement(name, Matcher.quoteReplacement(
                    String.valueOf((char) Integer.parseInt(escape.group(1), 16))));
        }
        return escape.appendTail(name).toString();
    }
}
