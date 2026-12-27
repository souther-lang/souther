package souther.compiler;

import souther.compiler.observe.ArmObservation;
import souther.compiler.source.SourceId;

import souther.compiler.execute.EvaluationPolicy;
import souther.compiler.meta.ModulePath;
import souther.compiler.observe.Disposition;
import souther.compiler.observe.FailurePhase;
import souther.compiler.observe.RowOutcome;
import souther.compiler.query.Compilation;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.query.Output;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A dependency's code is counted, whether it travelled as source or stayed in its jar.
 *
 * <p>A published module carries what an importer needs to read its declarations — its types, its
 * invariants, the {@code let}s it exposes — and a behavior's body stays in the jar it was built into.
 * Regenerating what travels and taking the rest from the jar is the one thing that cannot be done: a
 * class defined by the evaluation's loader and one defined by the parent are different types under
 * one binary name, so a module split between them hands its own types to its own implementation and
 * the cast fails, reported as an example that does not hold about a model that is fine.
 *
 * <p>So a module from the path is not regenerated at all. Its classes are taken whole and given a
 * counted point on every backward branch as the evaluation loads them, which is one loader, one
 * version of every type, and a budget that does not stop at the import.
 *
 * <p>What rewriting cannot add is the recursion-depth count, which the emitter puts in by moving a
 * helper's body aside and wrapping it. A recursion inside a jar is bounded by the stack the
 * evaluation runs on and reported as having exhausted it.
 */
class ADependencyOnThePathIsCountedLikeAnyOtherTest {

    /** Published by another project. */
    private static final String PUBLISHED = """
            module lib.spin exposing ( Amount )
            data Amount = Int
            """;

    private static RowOutcome onlyRowOf(String source) {
        Compilation compilation = ACompiledModel.compiles(Compilation.ofSources(List.of(source),
                ModulePath.of(Compiler.compile(PUBLISHED))));
        SourceId sourceId = compilation.exampleSourcesOf("app.uses").getFirst();
        List<RowOutcome> rows = compilation.db()
                .ask(new Output.Examples("app.uses", sourceId))
                .value().rows();
        assertEquals(1, rows.size(), rows.toString());
        return rows.get(0);
    }

    /** A row that only reaches the dependency's types runs, and holds. */
    @Test
    void aRowThatImportsFromThePathIsEvaluated() {
        RowOutcome row = onlyRowOf("""
                module app.uses
                import lib.spin ( Amount )

                data Receipt = { total: Amount }

                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt

                let bill (a) = Receipt { total = a }

                example bill
                  | "passes it through": (Amount(5)) -> Receipt { total = Amount(5) }
                """);

        assertEquals(Disposition.HELD, row.disposition());
    }

    /**
     * And a row that steps into a dependency that loops is stopped by the budget there, in a
     * behavior's body as anywhere else in the jar.
     *
     * <p>This is what says the counting did not end at the import. Were the dependency's classes
     * loaded as they were built, the loop inside them would have no counted point in it and the row
     * would run until the wait ran out instead — reported as the compiler failing to answer, on a
     * model whose fault is plain.
     */
    @Test
    void aBehaviorBodyThatStaysInTheJarIsCountedToo() {
        Map<String, ClassFileImage> jar = Compiler.compile("""
                module lib.svc exposing ( Amount, spin )

                data Amount = Int

                behavior spin : (a: Amount) -> Amount
                    constructs Amount

                partial let forever (n: Int): Int = forever(n)

                let spin (a) = Amount(forever(a.value))
                """);
        Compilation compilation = Compilation.ofSources(List.of("""
                module app.calls
                import lib.svc ( Amount, spin )

                data Receipt = { total: Amount }

                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt

                let bill (a) = Receipt { total = spin(a) }

                example bill
                  | "reaches the dependency body": (Amount(1)) -> Receipt { total = Amount(0) }
                """), ModulePath.of(jar));
        compilation.withEvaluationPolicy(EvaluationPolicy.of(50_000L));
        ACompiledModel.refusedWith(List.of("E1910"), compilation);

        assertFalse(compilation.db()
                        .ask(new Output.EvaluationLinked("app.calls", ArmObservation.OMIT))
                        .value().classes().containsKey(Emitted.impl("lib.svc", "spin")),
                "the body is not regenerated here — it is taken from the jar and counted there");

        SourceId sourceId = compilation.exampleSourcesOf("app.calls").getFirst();
        List<RowOutcome> rows = compilation.db()
                .ask(new Output.Examples("app.calls", sourceId))
                .value().rows();

        assertEquals(FailurePhase.STEP_LIMIT, rows.get(0).failurePhase(),
                "the row spent its budget inside the jar's body: " + rows);
    }

}
