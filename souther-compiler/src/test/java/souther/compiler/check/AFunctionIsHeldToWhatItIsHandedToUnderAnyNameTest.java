package souther.compiler.check;

import souther.compiler.ACompiledModel;
import souther.compiler.WhereItSits;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Primary;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A name of a function handed to a function parameter is the block that applies it (spec §blocks),
 * whatever holds the function: a value nobody wrote the type of, a value naming another, a library
 * operation, a choice, a local name, what a {@code depends on} brought. So it is taken where the
 * types agree and refused where they do not, whether or not the callee applies what it is given.
 *
 * <p>One model holds every row, a behavior to each, and a refusal is told by the line it is at.
 */
class AFunctionIsHeldToWhatItIsHandedToUnderAnyNameTest {

    private static final String MODEL = """
            module m exposing ( Out )
            data Out = Int
            behavior inj : (n: Int) -> Int
            behavior clock : () -> Int
            behavior fixed : () -> Int
            let fixed = 7
            let inc (x: Int) = x + 1
            let adder (n: Int) = (x) -> x + n
            let ofHelper = inc
            let ofCall = adder(1)
            let ofLibrary = Int.abs
            let ofChoice = if 1 > 0 then inc else adder(2)
            let ofValue = ofCall
            let seven = 7
            let applies (f: (Int) -> Int, n: Int): Int = f(n)
            let ignores (f: (Int) -> Int, n: Int): Int = n
            let appliesText (f: (Int) -> String, n: Int): String = f(n)
            let ignoresText (f: (Int) -> String, n: Int): Int = n
            let ignoresTwo (f: (Int, Int) -> Int, n: Int): Int = n
            let run (f: () -> Int, n: Int): Int = f() + n
            let handsOn (f: (Int) -> String, n: Int): Int = ignoresText(f, n)
            let runs (f: () -> Int, n: Int): Int = run(f, n)
            partial let again (f: (Int) -> Int, n: Int): Int =
                if n <= 0 then 0 else f(n) + again(f, n - 1)
            """;

    private static final List<String> VALUES =
            List.of("ofHelper", "ofCall", "ofLibrary", "ofChoice", "ofValue");

    @Test
    void whatAgreesIsTakenAndWhatDoesNotIsRefusedWhereItIsHandedOver() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : VALUES) {
            rows.put("applies(" + f + ", n)", List.of());
            rows.put("ignores(" + f + ", n)", List.of());
            rows.put("List.length(List.map(" + f + ", [ n ]))", List.of());
            rows.put("{ let g = " + f + "; let h = g; ignores(h, n) }", List.of());
            rows.put("String.length(appliesText(" + f + ", n))", List.of("E1805"));
            rows.put("ignoresText(" + f + ", n)", List.of("E1317"));
            rows.put("handsOn(" + f + ", n)", List.of("E1317"));
            rows.put("{ let g = " + f + "; List.length([ appliesText(g, n) ]) }",
                    List.of("E1805"));
            rows.put("ignoresTwo(" + f + ", n)", List.of("E1802"));
            rows.put("{ let g = " + f + "; let h = g; ignoresText(h, n) }", List.of("E1317"));
        }
        rows.put("(if n > 0 then ofCall else ofCall)(n)", List.of());
        rows.put("{ let g = (x) -> x + 1; again(g, n) }", List.of());
        rows.put("ignores(seven, n)", List.of("E1803"));
        rows.put("{ let g = seven; let h = g; ignores(h, n) }", List.of("E1803"));

        assertEquals(rows, said(rows, "", ""));
    }

    @Test
    void whatADependencyBroughtIsHeldUnderANameOfItsOwn() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("applies(inj, n)", List.of());
        rows.put("{ let g = inj; g(n) }", List.of());
        rows.put("{ let g = inj; applies(g, n) }", List.of());

        assertEquals(rows, said(rows, " depends on inj", ", inj"));
    }

    /** A definition with no parameters is what stands where a function of nothing is taken. */
    @Test
    void aFunctionOfNothingIsHandedOverToo() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("run(clock, n)", List.of());
        rows.put("runs(clock, n)", List.of());
        rows.put("run(fixed, clock())", List.of());
        rows.put("run(seven, clock())", List.of());
        rows.put("{ let g = seven; let h = g; run(h, clock()) }", List.of());
        rows.put("{ let g = seven; g() + clock() }", List.of());
        rows.put("{ let g = clock; run(g, g()) }", List.of());

        assertEquals(rows, said(rows, " depends on clock", ", clock"));
    }

    /** A row's position takes a value, so a function named there is refused as what it is. */
    @Test
    void aFunctionNamedByARowIsRefused() {
        Map<String, String> said = Map.of("(ofBehavior) -> 1", "E1024", "(1) -> ofBehavior", "E1024",
                "(inc) -> 1", "E1812", "(1) -> inc", "E1905");
        said.forEach((row, code) -> ACompiledModel.refusedWith(List.of(code), Compilation.ofSource("""
                module m exposing ( ofBehavior )
                let inc (x: Int) = x + 1
                behavior ofBehavior : (n: Int) -> Int
                let ofBehavior (n) = n
                example ofBehavior
                    | "row" : %s
                """.formatted(row), "m")));
    }

    /** Asked what the value holds, the recursion answers as the call it stays. */
    @Test
    void aValueOfARecursionNobodyTypedIsRefusedForTheRecursion() {
        Compilation c = Compilation.ofSource("""
                module m
                let down (x: Int) = if x > 0 then down(x - 1) else 0
                let v = down(3)
                """, "m");

        ACompiledModel.refusedWith(List.of("E1813"), c);
    }

    /** What the compiler says of each row, each the body of a behavior of its own. */
    private static Map<String, List<String>> said(Map<String, List<String>> rows, String clause,
                                                  String parameter) {
        StringBuilder source = new StringBuilder(MODEL);
        Map<String, List<String>> out = new LinkedHashMap<>();
        TreeMap<Integer, String> rowFrom = new TreeMap<>();
        for (String row : rows.keySet()) {
            int at = rowFrom.size();
            rowFrom.put((int) source.toString().lines().count() + 1, row);
            out.put(row, new ArrayList<>());
            source.append("behavior t").append(at).append(" : (n: Int) -> Int").append(clause)
                    .append("\nlet t").append(at).append(" (n").append(parameter).append(") = ")
                    .append(row.replace("{ ", "{\n    ").replace("; ", "\n    ")
                            .replace(" }", "\n}")).append('\n');
        }
        String model = source.toString();
        Compilation c = Compilation.ofSources(List.of(model), ModulePath.EMPTY);
        for (Diagnostic each : ACompiledModel.diagnosticsOf(c)) {
            int line = WhereItSits.in(model,
                    ((Primary.InSource) each.primary()).place().region()).start().line();
            out.get(rowFrom.floorEntry(line).getValue()).add(each.code());
        }
        return out;
    }
}
