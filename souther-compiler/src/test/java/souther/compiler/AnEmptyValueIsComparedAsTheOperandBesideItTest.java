package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.msg.TypeMessage;
import souther.compiler.query.Compilation;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code None} and {@code []} say nothing of what they hold, and are compared as what the operand
 * beside them says it is (spec §equality). What both operands state still has to be one type, and a
 * function is still nothing to compare.
 */
class AnEmptyValueIsComparedAsTheOperandBesideItTest {

    @Test
    void anEmptyValueEqualsAnotherAndNoValueThatHoldsSomething() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data In = { o: Int?, xs: List<Int> }
                data Out = {
                    absent: Bool, absentTurned: Bool, present: Bool,
                    empty: Bool, emptyTurned: Bool, filled: Bool,
                    nested: Bool, both: Bool
                }

                behavior run : (i: In) -> Out constructs Out

                let run (i) = Out {
                    absent = i.o == None,
                    absentTurned = None == i.o,
                    present = i.o /= None,
                    empty = i.xs == [],
                    emptyTurned = [] == i.xs,
                    filled = i.xs /= [],
                    nested = [Some(i.xs)] == [Some([])],
                    both = (None, i.xs) == (i.o, [])
                }
                """), getClass().getClassLoader());

        assertEquals(Map.of("absent", true, "absentTurned", true, "present", false,
                "empty", true, "emptyTurned", true, "filled", false,
                "nested", true, "both", true), run(loader, Map.of("xs", List.of())));
        assertEquals(Map.of("absent", false, "absentTurned", false, "present", true,
                "empty", false, "emptyTurned", false, "filled", true,
                "nested", false, "both", false),
                run(loader, Map.of("o", 1L, "xs", List.of(1L))));
    }

    @Test
    void whatBothOperandsStateIsStillOneType() {
        List<String> unrelated = List.of("r.o == []", "r.xs == None", "[ \"a\" ] == r.xs",
                "(None, 1) == (r.o, \"a\")", "[ (None, Junior) ] == [ (r.o, r.role) ]");
        ACompiledModel.refusedWith(Collections.nCopies(unrelated.size(), "E1319"),
                comparing(unrelated));
    }

    @Test
    void aFunctionIsNotComparedForStandingBesideAnEmptyValue() {
        List<String> functions = List.of("Some(f) == None", "[] /= [ f ]");
        assertEquals(Collections.nCopies(functions.size(),
                        TypeMessage.AFunctionHasNoValueToCompare.class),
                ACompiledModel.diagnosticsOf(comparing(functions)).stream()
                        .map(each -> each.said().getClass()).toList());
    }

    private static Compilation comparing(List<String> comparisons) {
        StringBuilder source = new StringBuilder("""
                module demo

                data Junior
                data Manager
                data Role = Junior | Manager
                data R = { o: Int?, xs: List<Int>, role: Role }

                """);
        for (int i = 0; i < comparisons.size(); i++) {
            source.append("let c%d (r: R, f: (Int) -> Int): Bool = %s\n"
                    .formatted(i, comparisons.get(i)));
        }
        return Compilation.ofSource(source.toString(), "Main");
    }

    private static Map<?, ?> run(BytesClassLoader loader, Map<String, Object> in)
            throws Exception {
        Object behavior = Emitted.behavior(loader, "demo", "run").getDeclaredConstructor()
                .newInstance();
        return (Map<?, ?>) Codecs.encode(loader, "demo.Out",
                Codecs.apply(behavior, Codecs.decoded(loader, "demo.In", in)));
    }
}
