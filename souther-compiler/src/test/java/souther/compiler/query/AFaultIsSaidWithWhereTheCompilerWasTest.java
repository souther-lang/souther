package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.RuleReadings;
import souther.compiler.command.Why;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Placement;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.ModuleMessage;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.inputs.AnInputRead;
import souther.compiler.meta.ModulePath;
import souther.compiler.reading.WhatABodyStates;
import souther.compiler.revision.RevisionKnowledge;
import souther.compiler.revision.RevisionWork;
import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A fault thrown while the compiler works out a question is thrown on as itself, said with the
 * innermost place that knows where it was: the body a piece of work was reading, or the source or
 * module a question was about. A compile error is left as it is.
 */
class AFaultIsSaidWithWhereTheCompilerWasTest {

    private static final String SOURCE = """
            module demo exposing ( f )

            behavior f : (x: Int) -> Int
            let f (x) = if x > 1 then 2 else 1
            """;

    private static final Compilation COMPILED = ACompiledModel.compiles(
            Compilation.ofDocuments(Map.of("demo.sou", SOURCE), Set.of(), ModulePath.EMPTY)
                    .writtenOn(TestDay.DATE));

    /** A question about {@code module} or {@code source}, answered by {@code work}. */
    private record Asking(String module, SourceId source, String tag,
                          Function<Db, String> work) implements Key<String> {

        @Override
        public SourceId sourceId() {
            return source;
        }

        @Override
        public Answer<String> compute(Db db) {
            return Answer.of(work.apply(db));
        }
    }

    /** Work reading the body at {@code body}, which does {@code then}. */
    private record Reading(SourcePos body, String tag, Function<RevisionKnowledge, String> then)
            implements RevisionWork<String> {

        @Override
        public String workedOut(RevisionKnowledge revision) {
            return then.apply(revision);
        }

        @Override
        public SourcePos bodyRead() {
            return body;
        }
    }

    private static AnalysisBody analysis() {
        return COMPILED.db().ask(new Bodies.Checked("demo")).value().analysisBodies().get("f");
    }

    private static String said(RuntimeException fault, Key<?> asked) {
        return Why.whole(thrown(fault, asked));
    }

    private static RuntimeException thrown(RuntimeException fault, Key<?> asked) {
        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> COMPILED.db().ask(asked));
        assertSame(fault, thrown, "the fault is thrown on as itself");
        return thrown;
    }

    /**
     * The body place comes from the analysis that read it: a fault in borrowing what the input
     * reads, inside the reading of the body's conditions, is said at that body.
     */
    @Test
    void aFaultReadingABodyIsSaidAtTheBodyItsAnalysisRead() {
        IllegalStateException fault = new IllegalStateException("a fault");
        AnalysisBody analysis = analysis();
        RevisionKnowledge failingOnTheInput = new RevisionKnowledge() {
            @Override
            public <A> A settled(RevisionWork<A> work) {
                if (work instanceof AnInputRead) {
                    throw fault;
                }
                return RevisionKnowledge.done(work, this);
            }
        };
        String said = said(fault, new Asking("demo", null, "body", db -> {
            WhatABodyStates.of(analysis, db.ask(new Adequacy.Inputs("demo")).value().get("f"),
                    RuleReadings.of(COMPILED, "demo"), failingOnTheInput);
            return "";
        }));
        assertTrue(said.contains("a fault; in the body written at demo.sou:4:"), said);
    }

    /** What this compile generated being wrong is a fault of the compiler as any other is, for all
     *  that it is no {@link RuntimeException}: both the work and the question say where it was. */
    @Test
    void generatedCodeBeingWrongIsSaidWhereItWasToo() {
        GeneratedClassDefect fault = new GeneratedClassDefect("a class", null);
        Reading reading = new Reading(analysis().writtenAt(), "defect", _ -> {
            throw fault;
        });
        assertSame(fault, assertThrows(GeneratedClassDefect.class, () -> COMPILED.db().ask(
                new Asking("demo", null, "defect",
                        db -> db.readings().revision().settled(reading)))));
        String said = Why.whole(fault);
        assertTrue(said.contains("; in the body written at demo.sou:4:"), said);
    }

    /** The innermost place is kept, whichever kind each place is. */
    @Test
    void theInnermostPlaceIsTheOneSaid() {
        IllegalStateException fault = new IllegalStateException("a fault");
        SourcePos module = COMPILED.db().ask(new Front.Exposed("demo")).value().pos();
        Key<String> aSource = new Asking(null, new SourceId("demo.sou"), "inner", db -> {
            throw fault;
        });
        assertTrue(said(fault, new Asking("demo", null, "outer", db -> db.ask(aSource).value()))
                .endsWith("; in source demo.sou"), "a source inside a module");

        IllegalStateException another = new IllegalStateException("a fault");
        Reading inner = new Reading(analysis().writtenAt(), "inner", revision -> {
            throw another;
        });
        Reading outer = new Reading(module, "outer", revision -> revision.settled(inner));
        String said = said(another, new Asking("demo", null, "works",
                db -> db.readings().revision().settled(outer)));
        assertTrue(said.contains("in the body written at demo.sou:4:"), "a body inside a body: "
                + said);
    }

    /**
     * A fault in the body at {@code body}, asked of the store with {@code before} done first: what
     * is said of it, and the kinds of what it carries beside it.
     */
    private static Map.Entry<String, List<String>> saidAt(Compilation model, SourcePos body,
                                                          Runnable before) {
        IllegalStateException fault = new IllegalStateException("a fault");
        Reading reading = new Reading(body, body.toString(), revision -> {
            before.run();
            throw fault;
        });
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> model.db().ask(
                new Asking("demo", null, body.toString(),
                        db -> db.readings().revision().settled(reading))));
        assertSame(fault, thrown, "the fault is thrown on as itself");
        return Map.entry(Why.whole(thrown), Arrays.stream(thrown.getSuppressed())
                .map(each -> each.getClass().getSimpleName()).toList());
    }

    /**
     * A body whose place cannot be put in lines is said by its file, and the fault is the one
     * thrown: where the text is not held, where the place is not in the text, and where the walk is
     * told to stop while the text is read. What failed in the reading goes beside the fault.
     */
    @Test
    void aPlaceNotPutInLinesIsSaidByItsFileAndTheFaultIsKept() {
        Map.Entry<String, List<String>> unheld = saidAt(COMPILED,
                Placement.aFileOfThisCompile(new SourceId("unheld.sou")).at(0, 0), () -> { });
        assertTrue(unheld.getKey().endsWith("a fault; in a body written in unheld.sou"),
                unheld.getKey());
        assertEquals(List.of("WhereItFailed"), unheld.getValue(), "a text not held");

        Map.Entry<String, List<String>> past = saidAt(COMPILED,
                Placement.aFileOfThisCompile(new SourceId("demo.sou")).at(9999, 0), () -> { });
        assertTrue(past.getKey().contains("a fault; in a body written in demo.sou"), past.getKey());
        assertEquals(List.of("WhereItFailed", "NoSuchPlace"), past.getValue(),
                "a place the text does not have");

        // A store of its own, since it is told to stop, and told only once the work is failing:
        // the text is one nobody asked for yet, so reading it is where the stop is met.
        AtomicBoolean told = new AtomicBoolean();
        Compilation unchecked = Compilation.ofDocuments(
                Map.of("stop.sou", "module stop\n"), Set.of(), ModulePath.EMPTY);
        unchecked.abandonWhen(new Abandonment(told::get));
        Compilation stopping = ACompiledModel.compiles(unchecked);
        Map.Entry<String, List<String>> stopped = saidAt(stopping,
                Placement.aFileOfThisCompile(new SourceId("unasked.sou")).at(0, 0),
                () -> told.set(true));
        assertTrue(stopped.getKey().contains("a fault; in a body written in unasked.sou"),
                stopped.getKey());
        assertEquals(List.of("WhereItFailed", "Abandoned"), stopped.getValue(),
                "a walk told to stop");
    }

    @Test
    void aCompileErrorIsLeftAsItIs() {
        CompileException refused = CompileException.of(
                Diagnostic.say(new ModuleMessage.DuplicateModule("demo")).nowhere().build());
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> COMPILED.db().ask(
                new Asking("demo", null, "refused", db -> {
                    throw refused;
                })));
        assertSame(refused, thrown);
        assertArrayEquals(new Throwable[0], thrown.getSuppressed(), "nothing beside it");
    }
}
