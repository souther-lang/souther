package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Primary;
import souther.compiler.diag.Severity;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * An invariant written as a call of the library says of the value what the law of the call says
 * where it holds, so whoever is handed a value of the type holds that of it.
 *
 * <p>Read the way a guard is read: a string a pattern accepts has as many code points as the
 * strings of the pattern do, and a string that starts with another is no shorter than it. Each row
 * is a body over such values, and says whether the discharge owes it anything. The row beside each
 * moves the number by one, so that neither a type that says nothing nor one that says too much
 * passes by it.
 */
class WhatAnInvariantSaysOfItsValueIsHeldOfEveryValueOfItsTypeTest {

    /** What a body is owed, and the errors it is refused with when what it is owed is an error. */
    private record Row(String body, boolean owed, List<String> refused) {
        Row(String body, boolean owed) {
            this(body, owed, List.of());
        }
    }

    private static final List<Row> ROWS = List.of(
            // A pattern of one length is that length, and of several is between the least and
            // the most of them.
            new Row("Digit(String.length(three.value) - 3)", false),
            new Row("Digit(3 - String.length(three.value))", false),
            new Row("Digit(String.length(three.value) - 4)", true, List.of("E2010")),
            new Row("Digit(4 - String.length(three.value))", false),
            new Row("Digit(2 - String.length(three.value))", true, List.of("E2010")),
            new Row("Digit(String.length(letters.value) - 2)", false),
            new Row("Digit(String.length(letters.value) - 3)", true),
            new Row("Digit(4 - String.length(letters.value))", false),
            new Row("Digit(3 - String.length(letters.value))", true),
            // What starts with something is no shorter than it.
            new Row("Digit(String.length(prefixed.value) - 2)", false),
            new Row("Digit(String.length(prefixed.value) - 3)", true),
            // A type with no rule of this kind says nothing of its length.
            new Row("Digit(String.length(plain.value) - 1)", true),
            // Not accepting is a side of its own: what a pattern that accepts the empty string
            // does not accept is not empty.
            new Row("Digit(String.length(notDigits.value) - 1)", false),
            new Row("Digit(String.length(notDigits.value) - 2)", true),
            // Either of two patterns is held to the lengths either of them has, which is no more
            // than the least of the two and no less than the most.
            new Row("Digit(String.length(either.value) - 3)", false),
            new Row("Digit(String.length(either.value) - 4)", true),
            new Row("Digit(5 - String.length(either.value))", false),
            new Row("Digit(4 - String.length(either.value))", true),
            // A way of the choice stated through a helper says what it says written out.
            new Row("Digit(String.length(viaHelper.value) - 3)", false),
            new Row("Digit(String.length(viaHelper.value) - 4)", true),
            new Row("Digit(5 - String.length(viaHelper.value))", false),
            new Row("Digit(4 - String.length(viaHelper.value))", true),
            // And the whole clause stated through one.
            new Row("Digit(String.length(wrapped.value) - 3)", false),
            new Row("Digit(String.length(wrapped.value) - 4)", true),
            new Row("Digit(5 - String.length(wrapped.value))", false),
            new Row("Digit(4 - String.length(wrapped.value))", true),
            // A pattern written as a constant that is worked out is the pattern it comes to.
            new Row("Digit(String.length(computed.value) - 3)", false),
            new Row("Digit(String.length(computed.value) - 4)", true, List.of("E2010")),
            // What one of them says of itself is not said of the other.
            new Row("Digit(String.length(three.value) + 1 - String.length(letters.value))", false),
            new Row("Digit(String.length(three.value) - String.length(letters.value))", true));

    private static final String MODEL = """
            module demo

            data Digit = Int
                invariant atLeastNought = value >= 0

            data Three = String
                invariant digits = String.matches("[0-9]{3}", value)

            data Letters = String
                invariant capitals = String.matches("[A-Z]{2,4}", value)

            data Prefixed = String
                invariant japanese = String.startsWith("JP", value)

            data Plain = String

            data NotDigits = String
                invariant notDigits = Bool.not(String.matches("[0-9]*", value))

            data Either = String
                invariant either = String.matches("A{3}", value) || String.matches("B{5}", value)

            data Computed = String
                invariant computed = String.matches("[0-9]" ++ "{3}", value)

            let five (x: String): Bool = String.matches("B{5}", x)

            data ViaHelper = String
                invariant either = String.matches("A{3}", value) || five(value)

            let threeOrFive (x: String): Bool =
                String.matches("A{3}", x) || String.matches("B{5}", x)

            data Wrapped = String
                invariant either = threeOrFive(value)

            """;

    /** A behavior with the body of one row, which stands on a line of its own. */
    private static final String BEHAVIOR = """

            behavior f%1$d : (three: Three, letters: Letters, prefixed: Prefixed, plain: Plain,
                          notDigits: NotDigits, either: Either, computed: Computed,
                          viaHelper: ViaHelper, wrapped: Wrapped)
                -> Digit
                constructs Digit
            let f%1$d (three, letters, prefixed, plain, notDigits, either, computed, viaHelper,
                   wrapped) =
                %2$s
            """;

    /** The rows are one module, a behavior each, and what one is owed is said at the line of its
     *  body. */
    @Test
    void eachRowIsOwedWhatTheInvariantsLeaveOpen() {
        StringBuilder model = new StringBuilder(MODEL);
        for (int at = 0; at < ROWS.size(); at++) {
            model.append(BEHAVIOR.formatted(at, ROWS.get(at).body()));
        }
        String source = model.toString();
        Compilation compilation = ACompiledModel.refusedWith(
                ROWS.stream().flatMap(row -> row.refused().stream()).toList(),
                Compilation.ofSource(source, "Main"));
        Map<String, List<String>> owed = new LinkedHashMap<>();
        Stream.concat(compilation.errors().stream(), compilation.warnings().stream()
                        .filter(each -> each.diagnostic().severity() == Severity.WARNING
                                && "E2011".equals(each.diagnostic().code())))
                .forEach(each -> owed.computeIfAbsent(lineOf(source, each.diagnostic()),
                        _ -> new ArrayList<>()).add(each.diagnostic().code()));
        Map<String, List<String>> expected = new LinkedHashMap<>();
        for (Row row : ROWS) {
            if (row.owed()) {
                expected.put(row.body(),
                        row.refused().isEmpty() ? List.of("E2011") : row.refused());
            }
        }
        assertEquals(expected, owed, "each row is owed exactly what the invariants leave open");
    }

    /** The line of {@code source} that {@code said} points at, as it is written. */
    private static String lineOf(String source, Diagnostic said) {
        Primary.InSource at = assertInstanceOf(Primary.InSource.class, said.primary());
        int line = WhereItSits.in(source, at.place().region()).start().line();
        return source.lines().toList().get(line - 1).strip();
    }
}
