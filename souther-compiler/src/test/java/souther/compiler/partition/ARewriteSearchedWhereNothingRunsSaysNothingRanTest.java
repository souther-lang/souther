package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.ast.Hir;
import souther.compiler.check.CheckSurface;
import souther.compiler.check.Prepared;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.coverage.Rewriting;
import souther.compiler.inputs.InputDomain;
import souther.compiler.observe.AnswerChange;
import souther.compiler.observe.AnswerObservation;
import souther.compiler.observe.Figure;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.RowIdentity;
import souther.compiler.observe.RowRef;
import souther.compiler.observe.WorkFigure;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.ModuleReading;
import souther.compiler.query.ReadAs;
import souther.compiler.query.Shapes;
import souther.compiler.reading.CoverageRead;
import souther.compiler.source.SourceId;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.Type;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A rewrite looked for where nothing can run a row is said to be one nothing ran, however the way
 * of running rows it was handed is wrapped.
 *
 * <p>Nothing running a row is a fact about where the search is, and not a search that came to
 * nothing: a reader of an undecided rewrite told that no row answered differently would go looking
 * for a row that nothing here could have run.
 *
 * <p>Nor is one whose rows ran out, as they were built or as they were run, said to be anything
 * else: the model refused none of them, and rows there were.
 */
class ARewriteSearchedWhereNothingRunsSaysNothingRanTest {

    private static final String DOUBLED = """
            module example.doubled

            data Points = Int

            behavior doubled : (earned: Int) -> Points

            let doubled (earned) = Points(earned * 2)
            """;

    private static final String ARMED = """
            module example.armed

            data Side = Left | Right

            behavior doubled : (side: Side) -> Int

            let doubled (side) =
                match side with
                    | Left -> 2
                    | Right -> 0
            """;

    private static final String FORKED = """
            module example.forked

            behavior doubled : (at: Int) -> Int

            let doubled (at) = if at > 0 then 2 else 0
            """;

    @Test
    void aWayToRunRowsThatRunsNothingSaysNothingRan() {
        assertEquals(new ReplacementDisposition.NoneFound(
                        ReplacementDisposition.Ended.NOTHING_RAN),
                searchedWith(Generator.Trial.NOTHING_RUNS));
    }

    @Test
    void andSoDoesOneThatRunsEachRowOnceOverNothing() {
        assertEquals(new ReplacementDisposition.NoneFound(
                        ReplacementDisposition.Ended.NOTHING_RAN),
                searchedWith(Generator.once(Generator.Trial.NOTHING_RUNS)));
    }

    /**
     * Where building every value ran out, the model refused none of them, so what is said is that
     * the search did not get to know and not that a rule turned the values away.
     */
    @Test
    void valuesWhoseBuildingRanOutAreNotSaidToBeRefused() {
        Generator.Trial running = _ -> new Generator.ObservedRun(new Generator.Watched.NoAccount(),
                new AnswerObservation.NotAnswered(), Optional.empty());

        assertEquals(new ReplacementDisposition.NoneFound(
                        ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK),
                searchedWith(running,
                        (_, _) -> new Generator.CandidateCheck.Built.RanOut()));
    }

    /**
     * The values the model states are read before any arm or answer is searched for, and every such
     * search starts from them, so one whose building ran out then is missing from all of them,
     * whatever building it again would come to.
     */
    @Test
    void aStatedValueWhoseBuildingRanOutIsMissingFromEverySearch() {
        AtomicBoolean ranOut = new AtomicBoolean();
        Generator.Trial running = new Generator.Trial() {
            @Override
            public Generator.ObservedRun run(RowToRun row) {
                return new Generator.ObservedRun(new Generator.Watched.NoAccount(),
                        new AnswerObservation.Answered(new ObservedValue.Integer(0)),
                        Optional.empty());
            }

            @Override
            public AnswerChange change(AnswerObservation was, AnswerObservation now) {
                return AnswerChange.SAME;
            }
        };

        ReplacementDisposition.NoneFound found = assertInstanceOf(
                ReplacementDisposition.NoneFound.class,
                searchedWith(DOUBLED + "\nlet usual = 3\n", running,
                        (_, candidate) -> candidate.text().equals("usual")
                                && ranOut.compareAndSet(false, true)
                                ? new Generator.CandidateCheck.Built.RanOut()
                                : new Generator.CandidateCheck.Built.NothingBuiltIt()));

        assertTrue(found.ended().containsKey(ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK),
                found::toString);
    }

    /**
     * Where the body ran out on every row composed for an arm, rows were composed and run, and the
     * figure they went past is one a wider run may get past.
     */
    @Test
    void rowsTheBodyRanOutOnAreSaidToHaveRunWithTheFigureTheyWentPast() {
        Figure steps = WorkFigure.EVALUATION_STEPS.at(1);
        Generator.Trial running = _ -> new Generator.ObservedRun(new Generator.Watched.NoAccount(),
                new AnswerObservation.RanOut(Optional.of(steps)), Optional.empty());

        ReplacementDisposition.NoneFound found = assertInstanceOf(
                ReplacementDisposition.NoneFound.class,
                searchedWith(ARMED, running, Generator.CandidateCheck.ANY, 1,
                        ARewriteSearchedWhereNothingRunsSaysNothingRanTest::theFirstArmReplaced));

        assertEquals(ReplacementDisposition.Met.at(List.of(steps)),
                found.ended().get(ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK),
                found::toString);
    }

    /**
     * No answer is told from that of a body that gave none, so no run is spent on the rewrite, and
     * the figure the body went past is said whether or not there was a run left to spend.
     */
    @Test
    void noRewriteIsRunBesideABodyThatDidNotAnswer() {
        Figure steps = WorkFigure.EVALUATION_STEPS.at(1);
        for (int runs : List.of(1, 4)) {
            AtomicBoolean rewritten = new AtomicBoolean();
            Generator.Trial running = new Generator.Trial() {
                @Override
                public Generator.ObservedRun run(RowToRun row) {
                    return new Generator.ObservedRun(new Generator.Watched.NoAccount(),
                            new AnswerObservation.RanOut(Optional.of(steps)), Optional.empty());
                }

                @Override
                public Optional<AnswerObservation> runReplacing(RowToRun row, Rewriting asked) {
                    rewritten.set(true);
                    return Optional.of(new AnswerObservation.RanOut(Optional.of(steps)));
                }
            };

            ReplacementDisposition.NoneFound found = assertInstanceOf(
                    ReplacementDisposition.NoneFound.class,
                    searchedWith(FORKED, running, Generator.CandidateCheck.ANY, runs,
                            ARewriteSearchedWhereNothingRunsSaysNothingRanTest::theFirstArmReplaced));

            assertFalse(rewritten.get(), "a run of the rewrite, with " + runs + " to spend");
            assertEquals(ReplacementDisposition.Met.at(List.of(steps)),
                    found.ended().get(ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK),
                    found::toString);
        }
    }

    /**
     * Where building ran out for every value a dependency could answer with, no row was composed
     * for want of room and not for want of a value.
     */
    @Test
    void anAnswerNeverBuiltForWantOfRoomIsNotSaidToLeaveNothingToCompose() {
        assertEquals(new ReplacementDisposition.NoneFound(
                        ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK),
                standingInWithNothing(Generator.UnresolvedCombination.Reason
                        .THE_SEARCH_LEFT_SOMETHING_UNTRIED));
        assertEquals(new ReplacementDisposition.NoneFound(
                        ReplacementDisposition.Ended.NOTHING_WAS_COMPOSED),
                standingInWithNothing(Generator.UnresolvedCombination.Reason
                        .NOTHING_STANDS_IN_FOR_A_DEPENDENCY));
    }

    private static ReplacementDisposition standingInWithNothing(
            Generator.UnresolvedCombination.Reason why) {
        return searchedWith(DOUBLED, Generator.Trial.NOTHING_RUNS, Generator.CandidateCheck.ANY,
                1, _ -> alwaysZero(), new AnswersStoodIn.NothingComposed(why));
    }

    private static ReplacementOwed theFirstArmReplaced(CoverageRead.Read read) {
        return new ReplacementOwed.OfAnArm(SourceConstructOrigin.unwritten(), 0, 1,
                List.of(read.arms().keySet().iterator().next()), new TreeMap<>(Map.of(0, 1)),
                List.of(List.of(new ObservedValue.Integer(0))), InputsRowsRanWith.NONE);
    }

    private static ReplacementOwed alwaysZero() {
        return new ReplacementOwed.ByOneAnswer(new Replacement.ByOneAnswer(
                new ObservedValue.Integer(0),
                new RowRef("doubled", new SourceId("m.sou"), new RowIdentity.Unnamed(1))),
                List.of(List.of(new ObservedValue.Integer(0))));
    }

    /** What looking for a row the body answering zero always is told apart on came to. */
    private static ReplacementDisposition searchedWith(Generator.Trial trial) {
        return searchedWith(trial, Generator.CandidateCheck.ANY);
    }

    private static ReplacementDisposition searchedWith(Generator.Trial trial,
                                                       Generator.CandidateCheck check) {
        return searchedWith(DOUBLED, trial, check);
    }

    private static ReplacementDisposition searchedWith(String source, Generator.Trial trial,
                                                       Generator.CandidateCheck check) {
        return searchedWith(source, trial, check, 8, _ -> alwaysZero());
    }

    private static ReplacementDisposition searchedWith(String source, Generator.Trial trial,
                                                       Generator.CandidateCheck check, int runs,
                                                       Function<CoverageRead.Read,
                                                               ReplacementOwed> asking) {
        return searchedWith(source, trial, check, runs, asking, AnswersStoodIn.REQUIRING_NOTHING);
    }

    private static ReplacementDisposition searchedWith(String source, Generator.Trial trial,
                                                       Generator.CandidateCheck check, int runs,
                                                       Function<CoverageRead.Read,
                                                               ReplacementOwed> asking,
                                                       AnswersStoodIn stood) {
        Compilation compilation = ACompiledModel.answered(source);
        String module = compilation.modules().getFirst();
        Prepared prepared = compilation.module(module);
        Bodies.Elaborated checked = compilation.db()
                .ask(new Bodies.Checked(module, ModuleReading.WITH_ITS_ROWS)).value();
        assertNotNull(prepared);
        assertNotNull(checked);
        Hir.SpecBehavior spec = (Hir.SpecBehavior) prepared.behaviors().stream()
                .filter(b -> b.name().equals("doubled")).findFirst().orElseThrow();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs(module)).value()
                .get("doubled");
        assertNotNull(inputs, "the behavior's inputs were read");
        Core body = checked.behaviorBodies().get("doubled");
        assertNotNull(body, "the behavior under test has a body");
        MeasuredInput subject = MeasuredInput.of(spec.name(), inputs.reading(rules),
                Partitions.of(spec.name(), inputs.reading(rules), ReadAs.THE_COMPILATION_DOES));
        CoverageRead.Read read = CoverageRead.of(spec.name(), checked.run(spec.name()),
                inputs.reading(rules));
        ReplacementOwed owed = asking.apply(read);
        CheckSurface surface = compilation.db()
                .ask(new Shapes.CheckSurface(module, ModuleReading.WITH_ITS_ROWS)).value();
        assertNotNull(surface);
        List<Generator.Baseline> stated = surface.typedFixtureValues()
                .getOrDefault(Type.INT, List.of()).stream()
                .map(each -> Generator.Baseline.stating(subject.parameters().getFirst(),
                        new Generator.Baseline.Named(each))).toList();
        FillResult filled = Generator.fill(GenerationPlan.of(subject, List.of(), List.of(),
                        List.of(), List.of(), List.of(owed),
                        new RewriteSearch(RewriteSearch.For.THE_MEASURE, runs)),
                List.of(), check, read, trial, stated,
                stood, HeldOutcome.Of.NOTHING,
                WhereNothingIsAnswered.of(subject.behavior(), read, subject.axes()),
                Budgets.generation());
        return filled.discharge().at(owed);
    }
}
