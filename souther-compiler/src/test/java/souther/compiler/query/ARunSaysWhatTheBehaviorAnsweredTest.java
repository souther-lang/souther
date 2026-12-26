package souther.compiler.query;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.ast.Hir;
import souther.compiler.check.Prepared;
import souther.compiler.check.Sig;
import souther.compiler.coverage.ArmReplacements;
import souther.compiler.coverage.Rewriting;
import souther.compiler.execute.RowTrials;
import souther.compiler.meta.ModulePath;
import souther.compiler.observe.AnswerChange;
import souther.compiler.observe.AnswerObservation;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.RowOutcome;
import souther.compiler.observe.Stage;
import souther.compiler.partition.FixtureTemplate;
import souther.compiler.partition.Generator;
import souther.compiler.partition.RowToRun;
import souther.compiler.source.SourceId;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A run says what the behavior answered, beside where it went.
 *
 * <p>What is kept is what came back and not what the row states: a row that wrote one answer and got
 * another carries the one it got, and a row whose answer is owed carries it as well. A run that got
 * no answer back — it aborted, or nothing applied it — says it got none, which is a different thing
 * from an answer this compiler could not read.
 *
 * <p>A row somebody wrote and a row the generator composed are run by different callers, and the
 * answer is read the same way for both: the same inputs come back as the same value whichever of them
 * ran it.
 */
class ARunSaysWhatTheBehaviorAnsweredTest {

    private static final String MODEL = """
            module example.trip

            data Amount = Int
                invariant value >= 0

            data Draft = { cost: Amount }
            data Submitted = { cost: Amount }
            data Rejected = { reason: String }

            behavior submit : (request: Draft) -> Submitted | Rejected
                constructs Submitted, Rejected

            let submit (request) = {
                guard request.cost.value <= 100 else Rejected { reason = "over" }
                Submitted { cost = request.cost }
            }

            behavior discount : (request: Draft) -> Submitted
                constructs Submitted

            let discount (request) =
                if request.cost.value > 100
                    then Submitted { cost = request.cost }
                    else unreachable "a request this small never arrives"

            // Nothing runs this one, so its rows are recorded and not applied.
            behavior settle : (request: Draft) -> Submitted
                constructs Submitted

            example submit
                | "the answer disagrees" : (Draft { cost = Amount(50) }) -> Rejected
                | "over it" : (Draft { cost = Amount(200) }) -> <?>

            example discount
                | "below nothing" : (Draft { cost = Amount(50) }) -> Submitted

            example settle
                | "waiting for a body" : (Draft { cost = Amount(50) }) -> Submitted
            """;

    @Test
    void aRowThatAnsweredCarriesWhatCameBackAndNotWhatItStates() {
        RowOutcome row = rowNamed(compiled(), "the answer disagrees");

        ObservedValue.Constructed answer = assertInstanceOf(ObservedValue.Constructed.class,
                assertInstanceOf(AnswerObservation.Answered.class, row.answer()).value(),
                "the row wrote Rejected and the behavior answered a value");
        assertEquals(row.resultArm(), answer.declaredAs(),
                "the answer is of the case the run answered with, not the one the row named");
        assertEquals(new ObservedValue.Integer(50),
                assertInstanceOf(ObservedValue.Constructed.class, answer.field("cost"))
                        .field("value"),
                "and it is the whole value, down to what it holds");
    }

    @Test
    void aRowWhoseAnswerIsOwedCarriesTheAnswerAllTheSame() {
        RowOutcome row = rowNamed(compiled(), "over it");

        assertEquals(Stage.ANSWERED, row.stage());
        assertInstanceOf(AnswerObservation.Answered.class, row.answer(),
                "nothing is held to it, and it came back: " + row.answer());
    }

    @Test
    void aRowThatAbortedGotNoAnswer() {
        RowOutcome row = rowNamed(compiled(), "below nothing");

        assertEquals(Stage.INVOKED, row.stage(),
                "the invariant stopped the body it was applied to: " + row);
        assertEquals(new AnswerObservation.NotAnswered(), row.answer());
    }

    @Test
    void aRowNothingAppliedGotNoAnswer() {
        RowOutcome row = rowNamed(compiled(), "waiting for a body");

        assertEquals(new AnswerObservation.NotAnswered(), row.answer());
    }

    /** The stage and the answer are one evaluation read apart, and cannot be recorded disagreeing. */
    @Test
    void aRowCannotSayItAnsweredWithNothingToShowForIt() {
        RowOutcome row = rowNamed(compiled(), "the answer disagrees");

        assertThrows(IllegalArgumentException.class, () -> new RowOutcome(row.at(), row.target(),
                row.identity(), row.expectation(), row.stage(), row.disposition(),
                row.failurePhase(), row.expectedArm(), row.resultArm(),
                new AnswerObservation.NotAnswered(), row.inputCases(), row.inputs(),
                row.statement(), row.run(), List.of()));
        RowOutcome aborted = rowNamed(compiled(), "below nothing");
        assertThrows(IllegalArgumentException.class, () -> new RowOutcome(aborted.at(),
                aborted.target(), aborted.identity(), aborted.expectation(), aborted.stage(),
                aborted.disposition(), aborted.failurePhase(), aborted.expectedArm(),
                aborted.resultArm(), row.answer(), aborted.inputCases(), aborted.inputs(),
                aborted.statement(), aborted.run(), List.of()));
    }

    @Test
    void aComposedRowAnswersWhatTheWrittenRowDid() {
        Compilation compilation = compiled();
        RowOutcome written = rowNamed(compilation, "the answer disagrees");

        Generator.ObservedRun composed = run(compilation, "submit", "the answer disagrees");

        assertEquals(written.answer(), composed.answer(),
                "the same inputs, run by the generator's caller, come back as the same value");
        assertInstanceOf(Generator.Watched.Ran.class, composed.watched(),
                "and where it went is still recorded beside it");
    }

    @Test
    void aComposedRowThatAbortedWentWhereItWentAndGotNoAnswer() {
        Generator.ObservedRun composed = run(compiled(), "discount", "below nothing");

        assertEquals(new AnswerObservation.NotAnswered(), composed.answer());
        assertInstanceOf(Generator.Watched.Ran.class, composed.watched(),
                "the run was recorded up to where it stopped");
    }

    @Test
    void aRowIsBuiltOnceHoweverManyRewritesOfItAreRun() {
        Compilation compilation = compiled();
        Db db = compilation.db();
        String module = compilation.modules().get(0);
        Sig sig = db.ask(new Bodies.Signatures(module)).value().get("discount");
        int[] built = {0};
        RowTrials running = Adequacy.trialling(db, module);
        RowTrials counting = new RowTrials() {
            @Override
            public ArmReplacements carried() {
                return running.carried();
            }

            @Override
            public RowTrials.OfBehavior forBehavior(String behavior, Sig of) {
                RowTrials.OfBehavior inner = running.forBehavior(behavior, of);
                return new RowTrials.OfBehavior() {
                    @Override
                    public RowTrials.Preparing prepare(
                            List<Hir.Expr> inputs, List<RowTrials.AnsweredWith> answers) {
                        built[0]++;
                        return inner.prepare(inputs, answers);
                    }

                    @Override
                    public AnswerChange change(AnswerObservation was, AnswerObservation now) {
                        return inner.change(was, now);
                    }
                };
            }
        };
        RequiredDependencies requires = RequiredDependencies.of(db, module, "discount");
        Generator.Trial trial = Adequacy.runningRowsOf(db, module, counting, "discount", sig,
                requires);
        Generator.Trial fresh = Adequacy.runningRowsOf(db, module, running, "discount", sig,
                requires);

        // Each ask is of a RowToRun made for it, as a generated row makes one every time it is
        // asked to run, so that the row is the same by what it is written as and not by instance.
        Generator.ObservedRun ran = trial.run(rowOf(compilation, "discount", "below nothing"));
        for (Rewriting replacing : List.of(Rewriting.ofArms(new TreeMap<>(Map.of(0, 0))),
                Rewriting.ofArms(new TreeMap<>(Map.of(0, 1))))) {
            Optional<AnswerObservation> shared = trial.runReplacing(
                    rowOf(compilation, "discount", "below nothing"), replacing);
            assertTrue(shared.isPresent(), "the rewrite ran");
            assertEquals(
                    fresh.runReplacing(rowOf(compilation, "discount", "below nothing"), replacing),
                    shared, "a rewrite answers what it does on a row built for it alone");
        }

        assertEquals(fresh.run(rowOf(compilation, "discount", "below nothing")).answer(),
                ran.answer(), "and the run answers the same");
        assertEquals(1, built[0], "the run and each rewrite of it are of the values built once");

        RowToRun written = rowOf(compilation, "discount", "below nothing");
        trial.runReplacing(RowToRun.of(written.inputs().stream()
                .map(each -> new FixtureTemplate("written otherwise", each.value())).toList()),
                Rewriting.ofArms(new TreeMap<>(Map.of(0, 99))));

        assertEquals(2, built[0], "and a row written otherwise is built for itself");
    }

    /**
     * A row whose building ran out was applied to nothing yet, so it says it ran out and is built
     * again where it is asked about again, for the row and for a rewrite of it.
     */
    @Test
    void aRowWhoseBuildingRanOutIsBuiltAgainTheNextTimeItIsAskedAbout() {
        Compilation compilation = compiled();
        Db db = compilation.db();
        String module = compilation.modules().get(0);
        Sig sig = db.ask(new Bodies.Signatures(module)).value().get("submit");
        RowTrials running = Adequacy.trialling(db, module);
        Rewriting replacing = Rewriting.ofArms(new TreeMap<>(Map.of(0, 1)));
        RowTrials.OfBehavior inner = running.forBehavior("submit", sig);
        for (boolean rewritten : List.of(false, true)) {
            boolean[] built = {false};
            Generator.Trial trial = Adequacy.runningRowsOf(db, module, (_, _) ->
                    new RowTrials.OfBehavior() {
                        @Override
                        public RowTrials.Preparing prepare(List<Hir.Expr> inputs,
                                                           List<RowTrials.AnsweredWith> answers) {
                            boolean first = !built[0];
                            built[0] = true;
                            return first ? new RowTrials.Preparing.RanOut(Optional.empty())
                                    : inner.prepare(inputs, answers);
                        }

                        @Override
                        public AnswerChange change(AnswerObservation was, AnswerObservation now) {
                            return inner.change(was, now);
                        }
                    }, "submit", sig, RequiredDependencies.of(db, module, "submit"));
            Supplier<AnswerObservation> asking = () -> {
                RowToRun row = rowOf(compilation, "submit", "the answer disagrees");
                return rewritten ? trial.runReplacing(row, replacing).orElseThrow()
                        : trial.run(row).answer();
            };

            assertEquals(new AnswerObservation.RanOut(Optional.empty()), asking.get());
            assertInstanceOf(AnswerObservation.Answered.class, asking.get());
        }
    }

    private static Compilation compiled() {
        Compilation compilation = Compilation.ofSources(List.of(MODEL), ModulePath.EMPTY);
        compilation.measure(Adequacy.Asked.fullReport());
        // The row stating another answer is refused, and so is the one reaching an unreachable.
        return ACompiledModel.refusedWith(List.of("E1905", "E1911"), compilation);
    }

    private static RowOutcome rowNamed(Compilation compilation, String name) {
        List<RowOutcome> rows = new ArrayList<>();
        for (String module : compilation.modules()) {
            for (SourceId id : compilation.exampleSourcesOf(module)) {
                Output.Examples.Of ran = compilation.db()
                        .ask(new Output.Examples(module, id)).value();
                if (ran != null) {
                    rows.addAll(ran.rows());
                }
            }
        }
        return rows.stream().filter(row -> row.identity().shown().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("no row `" + name + "` in " + rows));
    }

    /** The written row {@code name} of {@code behavior}, run the way a composed row is. */
    private static Generator.ObservedRun run(Compilation compilation, String behavior,
                                             String name) {
        Db db = compilation.db();
        String module = compilation.modules().get(0);
        Sig sig = db.ask(new Bodies.Signatures(module)).value().get(behavior);
        assertNotNull(sig, "the behavior has a signature");
        Generator.Trial trial = Adequacy.runningRowsOf(db, module, Adequacy.trialling(db, module),
                behavior, sig, RequiredDependencies.of(db, module, behavior));
        return trial.run(rowOf(compilation, behavior, name));
    }

    /** The written row {@code name} of {@code behavior}, as a composed row is handed to a run. */
    private static RowToRun rowOf(Compilation compilation, String behavior, String name) {
        String module = compilation.modules().get(0);
        Prepared prepared = compilation.db().ask(new Shapes.Prepared(module)).value();
        ValueName.Behavior target = new ValueName.Behavior(module, behavior);
        Hir.ExampleRow row = prepared.examples().stream()
                .filter(block -> target.equals(block.exampled()))
                .map(Prepared.Example::read)
                .flatMap(block -> block.rows().stream())
                .filter(each -> each.identity().shown().equals(name))
                .findFirst().orElseThrow();
        return RowToRun.of(row.inputs().stream()
                .map(input -> new FixtureTemplate(name, input)).toList());
    }
}
