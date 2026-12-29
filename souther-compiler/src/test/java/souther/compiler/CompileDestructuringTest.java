package souther.compiler;

import souther.compiler.diag.Primary;

import souther.compiler.diag.msg.TypeMessage;
import souther.compiler.diag.msg.BehaviorMessage;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An irrefutable pattern — a tuple, a newtype constructor, a record's fields — may be written
 * wherever a name is bound, not only in a {@code match} arm: a {@code let} statement, a helper's
 * parameter, a lambda's parameter. A refutable one (a sum's case, {@code Some x}) stays in
 * {@code match}, which is where a value can fail to have the shape.
 */
class CompileDestructuringTest {

    private BytesClassLoader load(String src) {
        return new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
    }

    private Object apply(BytesClassLoader loader, String cls, Object in) throws Exception {
        Object b = Emitted.behavior(loader, "demo", cls).getConstructor().newInstance();
        return Codecs.apply(b, in);
    }

    @Test
    void aLetOpensNestedNewtypes() throws Exception {
        BytesClassLoader loader = load("""
                module demo
                data Email = String
                data Activated = Email
                data Out = { v: String }

                behavior addr : (a: Activated) -> Out constructs Out
                let addr (a) = {
                    let Activated(Email(s)) = a
                    Out { v = s }
                }
                """);

        assertEquals(java.util.Map.of("v", "a@example.com"), Codecs.encode(loader, "demo.Out",
                apply(loader, "Addr", Codecs.decoded(loader, "demo.Activated", "a@example.com"))));
    }

    @Test
    void aLetRenamesADestructuredField() throws Exception {
        BytesClassLoader loader = load("""
                module demo
                data Line = { sku: String, qty: Int }
                data Out = { v: Int }

                behavior twice : (l: Line) -> Out constructs Out
                let twice (l) = {
                    let { qty = n } = l
                    Out { v = n * 2 }
                }
                """);

        assertEquals(java.util.Map.of("v", 6L), Codecs.encode(loader, "demo.Out",
                apply(loader, "Twice", Codecs.decoded(loader, "demo.Line",
                        java.util.Map.of("sku", "s-1", "qty", 3L)))));
    }

    @Test
    void aLambdaParameterOpensANewtype() throws Exception {
        BytesClassLoader loader = load("""
                module demo
                import List ( length, map )
                data Tags = List<String>
                data In = { groups: List<Tags> }
                data Out = { counts: List<Int> }

                behavior countAll : (i: In) -> Out constructs Out
                let countAll (i) = Out { counts = map((Tags(xs)) -> length(xs), i.groups) }
                """);

        Object in = Codecs.decoded(loader, "demo.In",
                java.util.Map.of("groups", List.of(List.of("a", "b"), List.of("c"))));
        assertEquals(java.util.Map.of("counts", List.of(2L, 1L)),
                Codecs.encode(loader, "demo.Out", apply(loader, "CountAll", in)));
    }

    @Test
    void aBehaviorImplementationsParameterOpensARecordsFields() throws Exception {
        BytesClassLoader loader = load("""
                module demo
                data Line = { sku: String, qty: Int }
                data Out = { v: Int }

                behavior twice : (l: Line) -> Out constructs Out
                let twice ({ qty }) = Out { v = qty * 2 }
                """);

        assertEquals(java.util.Map.of("v", 6L), Codecs.encode(loader, "demo.Out",
                apply(loader, "Twice", Codecs.decoded(loader, "demo.Line",
                        java.util.Map.of("sku", "s-1", "qty", 3L)))));
    }

    @Test
    void aBehaviorImplementationsPatternLeavesTheRequiresParametersAlone() {
        // the pattern takes a fresh name for itself; the `depends on` still arrive as the trailing
        // parameters, under the names the behavior declared
        Compiler.compile("""
                module demo
                import List ( length )
                data Tags = List<String>

                behavior size : (t: Tags) -> Int

                behavior countTags : (t: Tags) -> Int depends on size
                let countTags (Tags(xs), size) = size(Tags(xs)) + length(xs)
                """);
    }

    @Test
    void aBehaviorImplementationStillMayNotWriteAParameterType() {
        // a pattern is not an annotation: what the behavior already says stays unwritten
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                import List ( length )
                data Tags = List<String>

                behavior countTags : (t: Tags) -> Int
                let countTags (t: Tags) = length(t.value)
                """));
        assertInstanceOf(BehaviorMessage.AnImplementationsParametersTakeTheirTypesFromIt.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void aHelperParameterOpensANewtype() throws Exception {
        // the pattern names the type, so the parameter needs no annotation beside it
        BytesClassLoader loader = load("""
                module demo
                import List ( length )
                data Tags = List<String>

                let count (Tags(xs)) = length(xs)

                behavior countTags : (t: Tags) -> Int
                let countTags (t) = count(t)
                """);

        assertEquals(2L, apply(loader, "CountTags",
                Codecs.decoded(loader, "demo.Tags", List.of("a", "b"))));
    }

    @Test
    void aHelperParameterOpensARecordItAnnotates() throws Exception {
        BytesClassLoader loader = load("""
                module demo
                data Line = { sku: String, qty: Int }
                data Out = { v: Int }

                let twice ({ qty }: Line) = qty * 2

                behavior run : (l: Line) -> Out constructs Out
                let run (l) = Out { v = twice(l) }
                """);

        assertEquals(java.util.Map.of("v", 6L), Codecs.encode(loader, "demo.Out",
                apply(loader, "Run", Codecs.decoded(loader, "demo.Line",
                        java.util.Map.of("sku", "s-1", "qty", 3L)))));
    }

    /**
     * A pattern naming nothing is the naming error, once, and the compile ends saying it.
     *
     * <p>A rule about what a pattern opens holds a name against what it names; this one has nothing
     * to hold it against, so the reading stops where the name is and what is left of the definition
     * is not asked about. Read as a rule, a name that names nothing would be answered "it is not a
     * newtype", which is a second sentence about the one mistake — and asked of the declaration it
     * does not have, an internal error.
     */
    @Test
    void openingSomethingNothingDeclaresIsTheNamingErrorOnce() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                import List ( length )
                data Tags = List<String>

                behavior countTags : (t: Tags) -> Int
                let countTags (t) = {
                    let Tgas(xs) = t
                    length(xs)
                }
                """));
        assertEquals(List.of("E1023"), e.diagnostics().stream().map(Diagnostic::code).toList(),
                e.getMessage());
    }

    @Test
    void openingASumsCaseIsRejectedAndPointsAtMatch() {
        // a case is refutable: the value may be the other one, and a binding has no second arm
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data Paid
                data Unpaid
                data Status = Paid | Unpaid
                data Out = { v: Int }

                behavior read : (s: Status) -> Out constructs Out
                let read (s) = {
                    let Paid(x) = s
                    Out { v = 1 }
                }
                """));
        assertInstanceOf(TypeMessage.NotANewtypeToOpenInABinding.class, e.diagnostic().said(), e.getMessage());
        assertTrue(e.getMessage().contains("match") || e.diagnostic().notes().toString().contains("match"),
                "the report points at `match`: " + e.getMessage());
    }

    @Test
    void aPatternMayNameItsNewtypeThroughItsModule() {
        // a type is reachable through the module that declares it, in a pattern as anywhere else;
        // the name written and the type resolved are compared as types, not as the text of a name
        Compiler.compileModules(java.util.List.of("""
                module probe.a exposing ( Tags )
                data Tags = List<String>
                """, """
                module probe.c
                import List ( length )
                import probe.a ( Tags )

                behavior f : (t: Tags) -> Int
                let f (t) = {
                    let probe.a.Tags(xs) = t
                    length(xs)
                }
                """));
    }

    @Test
    void aPatternNamingAnotherModulesNewtypeTheValueIsNotIsStillRejected() {
        CompileException e = assertThrows(CompileException.class,
                () -> Compiler.compileModules(java.util.List.of("""
                        module probe.a exposing ( Tags, Labels )
                        data Tags = List<String>
                        data Labels = List<String>
                        """, """
                        module probe.c
                        import probe.a ( Tags )

                        behavior f : (t: Tags) -> Int
                        let f (t) = {
                            let probe.a.Labels(xs) = t
                            1
                        }
                        """)));
        assertInstanceOf(TypeMessage.ThePatternOpensAnotherType.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void aPatternsComplaintPointsAtThePatternNotAtWhatEnclosesIt() {
        // the pattern is what has to change, so the caret lands on it rather than on the `let` that
        // defines the helper or the lambda that takes the parameter
        String src = """
                module demo
                data Line = { sku: String, qty: Int }
                data Out = { v: String }

                let read (Line(x)) = Out { v = x }

                behavior run : (l: Line) -> Out constructs Out
                let run (l) = read(l)
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));

        String line = src.lines().toList().get(4);
        assertEquals(5, WhereItSits.in(src, ((Primary.InSource) e.diagnostic().primary()).place().region()).start().line(), e.getMessage());
        assertEquals(line.indexOf("Line(") + 1, WhereItSits.in(src, ((Primary.InSource) e.diagnostic().primary()).place().region()).start().column(),
                "the caret is on the pattern: " + line);
    }

    @Test
    void openingSomeIsRejected() {
        // Option's cases are refutable too — `Some` is exactly the value that may be absent
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data Line = { note: String? }
                data Out = { v: String }

                behavior read : (l: Line) -> Out constructs Out
                let read (l) = {
                    let Some(s) = l.note
                    Out { v = s }
                }
                """));
        assertInstanceOf(TypeMessage.NotANewtypeToOpenInABinding.class, e.diagnostic().said(), e.getMessage());
    }
}
