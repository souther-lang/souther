package souther.compiler.query;

import souther.compiler.ast.Hir;
import souther.compiler.check.CheckSurface;
import souther.compiler.check.PathReachability;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Sig;
import souther.compiler.coverage.ArmReplacements;
import souther.compiler.coverage.ControlPlace;
import souther.compiler.coverage.WalkRewrites;
import souther.compiler.generated.EvaluationArtifact;
import souther.compiler.generated.ProbeImage;
import souther.compiler.observe.ArmObservation;
import souther.compiler.coverage.SiteNumbering;
import souther.compiler.observe.Comparisons;
import souther.compiler.observe.Expectation;
import souther.compiler.observe.Figure;
import souther.compiler.observe.Incompleteness;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.RowRef;
import souther.compiler.observe.Target;
import souther.compiler.observe.Position;
import souther.compiler.observe.RowOutcome;
import souther.compiler.observe.ValueTypes;
import souther.compiler.observe.Verdict;
import souther.compiler.partition.BodyReading;
import souther.compiler.partition.FillResult;
import souther.compiler.partition.GenerationPlan;
import souther.compiler.partition.InputsRowsRanWith;
import souther.compiler.partition.Replacement;
import souther.compiler.partition.ReplacementDisposition;
import souther.compiler.partition.ReplacementOwed;
import souther.compiler.partition.FixtureTemplate;
import souther.compiler.partition.RewriteSearch;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The rewrites of each behavior's body and whether its rows tell them from the body: what the
 * written rows came to, what a search for a row the rewrite answers differently on came to where the
 * written rows said nothing, and the measure the two make.
 *
 * <p>Three questions and not one, because they are asked of different things. What the written rows
 * came to is read off their runs and needs nothing composed. A search composes rows and runs them,
 * which is the generation's work and is asked only where the written rows leave a rewrite open. The
 * measure reads both, and reads neither the account nor what a generation offers — so a finding of
 * this measure is never what decided which rows a search was asked for.
 */
public final class Replacements {

    /** What each behavior's written rows came to about each rewrite of its body. */
    public record Readings(String name)
            implements Key<Map<String, List<ReplacementReading.Account>>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, List<ReplacementReading.Account>>> compute(Db db) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, ModuleReading.WITH_ITS_ROWS));
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            Map<String, Adequacy.RowReading> byTarget =
                    db.ask(new Adequacy.RowReadings(name)).value();
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, ModuleReading.WITH_ITS_ROWS)).value();
            if (!prepared.present() || !sigs.present() || byTarget == null || checked == null) {
                return Answer.absent();
            }
            // What being the same value is, read with every declaration a row's answer can be of —
            // the same reading a comparison with a row makes.
            ValueTypes types = ValueTypes.over(ExampleExecutions.checkedFieldTypes(db));
            Optional<SiteNumbering> numbering =
                    Optional.of(SiteNumbering.of(checked.numberingIdentity()));
            Map<String, PathReachability.Answers.AsRun> arrived =
                    db.ask(new Adequacy.Arrived(name)).value();
            // Which siblings the classes the rows ran in carry, asked only of a run that recorded
            // where the rows went: those are the classes that carry any, and asking where none
            // were run would build them for nothing.
            ArmReplacements carried = ArmReplacements.NONE;
            WalkRewrites walksCarried = WalkRewrites.NONE;
            if (byTarget.values().stream().anyMatch(Adequacy.RowReading::recordedArms)) {
                EvaluationArtifact image = db.ask(
                        new Output.EvaluationLinked(name, ArmObservation.RECORD)).value();
                if (image != null && image.probes()
                        instanceof ProbeImage.Instrumented(var _, var held, var walks)) {
                    carried = held;
                    walksCarried = walks;
                }
            }
            ArmReplacements inTheClasses = carried;
            WalkRewrites walksInTheClasses = walksCarried;
            // Read off the rows only when a body answering one value is asked about, which most
            // modules never are.
            Map<String, List<List<InputsRowsRanWith.Taken>>> ofTheModule = new HashMap<>();
            return Adequacy.answerEveryBehavior(prepared.value(), behavior -> {
                Supplier<InputsRowsRanWith> ranWith = new Supplier<>() {

                    private InputsRowsRanWith read;

                    @Override
                    public InputsRowsRanWith get() {
                        if (read == null) {
                            read = inputsRowsRanWith(db, prepared.value(), behavior.name(),
                                    ofTheModule);
                        }
                        return read;
                    }
                };
                Sig sig = sigs.value().get(behavior.name());
                Adequacy.RowReading reading =
                        Adequacy.RowReadings.readingFor(byTarget, behavior.name());
                List<RowOutcome> rows = reading.rowsSeen();
                if (sig == null) {
                    return List.of();
                }
                Map<RowRef, ReplacementDisposition.Met> stoppedAt = howEachRowWasStopped(reading);
                Position at = Position.at(sig.outputType());
                Predicate<ControlPlace.Arm> unreached =
                        Adequacy.unreachedIn(arrived, behavior.name(), checked);
                return ReplacementReading.of(behavior.name(), checked.plan(),
                        Adequacy.armsOwedIn(inTheClasses, behavior.name(), checked),
                        Adequacy.walksOwedIn(walksInTheClasses, arrived, behavior.name(),
                                checked),
                        row -> Adequacy.armsSeenIn(row, numbering),
                        row -> Adequacy.walksSeenIn(row, numbering), unreached,
                        Adequacy.walkedNoFurtherIn(rows, numbering), rows,
                        row -> stoppedAt.getOrDefault(RowRef.of(row),
                                ReplacementDisposition.Met.AT_NO_FIGURE),
                        new ReplacementReading.Comparing() {

                            @Override
                            public boolean same(ObservedValue left, ObservedValue right) {
                                return Comparisons.same(left, right, types, at);
                            }

                            @Override
                            public boolean holds(Expectation.Asserts stated,
                                                 ObservedValue answered) {
                                return Comparisons.verdict(stated, answered, types, at)
                                        instanceof Verdict.Held;
                            }
                        }, ranWith);
            });
        }

        /**
         * What the rows ran with that a search for a row of {@code subject} can grow a list from:
         * the rows of the behaviors it calls, wherever they are declared, and then the rows of
         * the module.
         *
         * @param ofTheModule the rows of each behavior of this module, read once for all the
         *                    subjects of the module
         */
        static InputsRowsRanWith inputsRowsRanWith(Db db, CheckSurface prepared,
                String subject, Map<String, List<List<InputsRowsRanWith.Taken>>> ofTheModule) {
            List<List<List<InputsRowsRanWith.Taken>>> called = new ArrayList<>();
            for (ValueName.Behavior each : CalledBehaviors.of(db, prepared.name(), subject)) {
                called.add(rowsOf(db, each.module(), each.name()));
            }
            List<List<List<InputsRowsRanWith.Taken>>> module = new ArrayList<>();
            for (Hir.BehaviorDef each : prepared.behaviors()) {
                module.add(ofTheModule.computeIfAbsent(each.name(),
                        name -> rowsOf(db, prepared.name(), name)));
            }
            return InputsRowsRanWith.of(called, module);
        }

        /**
         * The inputs the rows of one behavior were run with, a row at a time. A row whose inputs do
         * not line up with the behavior's parameters holds nothing to take from, and a behavior no
         * model of this compilation declares has no rows.
         */
        private static List<List<InputsRowsRanWith.Taken>> rowsOf(Db db, String module,
                                                                  String behavior) {
            Map<String, Adequacy.RowReading> byTarget =
                    db.ask(new Adequacy.RowReadings(module)).value();
            Map<String, Sig> sigs = db.ask(new Bodies.Signatures(module)).value();
            Sig sig = sigs == null ? null : sigs.get(behavior);
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, module);
            if (byTarget == null || sig == null || !reading.present()) {
                return List.of();
            }
            List<List<InputsRowsRanWith.Taken>> rows = new ArrayList<>();
            for (RowOutcome row : Adequacy.RowReadings.readingFor(byTarget, behavior).rowsSeen()) {
                if (row.inputs().size() != sig.inputTypes().size()) {
                    continue;
                }
                List<InputsRowsRanWith.Taken> inputs = new ArrayList<>();
                for (int p = 0; p < row.inputs().size(); p++) {
                    InputsRowsRanWith.takenAt(sig.inputTypes().get(p), row.inputs().get(p),
                            reading.value(), inputs);
                }
                rows.add(inputs);
            }
            return Collections.unmodifiableList(rows);
        }

        /**
         * How each row the reading went without was stopped: the figures the runs that stopped it
         * said they stopped it at, and whether anything no figure decides stopped it as well. Read
         * off what the reading already went without, keyed by the row, so a rewrite such a row
         * leaves open names what the measure names.
         *
         * <p>Every gap of a row, and not the last one met: a row cut short at one figure and
         * unreadable for another reason is both, and the second is what a wider run meets again.
         * A row the reading went without for nothing it recorded stopped of its own accord, which
         * is no figure ({@link ReplacementDisposition.Met#AT_NO_FIGURE}, asked where the row is).
         */
        private static Map<RowRef, ReplacementDisposition.Met> howEachRowWasStopped(
                Adequacy.RowReading reading) {
            // One row is one meeting, however many gaps it holds: a wider run gets past it only
            // where every one of them was a figure.
            Map<RowRef, List<Figure>> figures = new HashMap<>();
            Set<RowRef> atNoFigure = new HashSet<>();
            for (Incompleteness.Met gap : reading.gaps()) {
                if (gap.fact().target() instanceof Target.OfRow(RowRef row)) {
                    figures.computeIfAbsent(row, _ -> new ArrayList<>()).addAll(gap.figures());
                    if (gap.figures().isEmpty()) {
                        atNoFigure.add(row);
                    }
                }
            }
            Map<RowRef, ReplacementDisposition.Met> out = new HashMap<>();
            figures.forEach((row, at) -> out.put(row,
                    ReplacementDisposition.Met.once(at, atNoFigure.contains(row))));
            return out;
        }
    }

    /**
     * What a search for a row the rewrite answers differently on came to, for one rewrite.
     *
     * @param disposition what the search came to
     * @param inputs      the row it found, as it would be written, or empty where it found none
     */
    public record Searched(ReplacementDisposition disposition, List<String> inputs) {

        public Searched {
            Objects.requireNonNull(disposition, "a search came to something");
            inputs = List.copyOf(inputs);
        }
    }

    /**
     * The rewrites of one behavior's body the written rows left open, each looked for as a row the
     * rewrite answers differently on.
     *
     * <p>Asked only of what the written rows left open: a rewrite a row already tells apart, or one
     * a row already shows answering differently, has its answer, and a search for it would be work
     * whose result nothing reads.
     */
    public record Witnesses(String name, String behavior)
            implements Key<Map<Replacement, Searched>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<Replacement, Searched>> compute(Db db) {
            Map<String, List<ReplacementReading.Account>> read =
                    db.ask(new Readings(name)).value();
            if (read == null || !read.containsKey(behavior)) {
                return Answer.absent();
            }
            List<ReplacementOwed> open = new ArrayList<>();
            for (ReplacementReading.Account each : read.get(behavior)) {
                if (each.standing() instanceof ReplacementReading.Standing.Open(var lookFor)) {
                    open.add(lookFor);
                }
            }
            if (open.isEmpty()) {
                return Answer.of(Map.of());
            }
            Adequacy.Generated.Environment here =
                    Adequacy.Generated.Environment.of(db, name, behavior);
            if (here == null) {
                return Answer.absent();
            }
            // On the measure's behalf and under its figure: what is found here decides whether a
            // rewrite is a gap, so nothing the generation may spend stops it.
            int runs = db.ask(new Front.Adequacy()).value().measures().rewriteRuns();
            FillResult composed = here.searchedFor(GenerationPlan.of(here.subject(), List.of(),
                    List.of(), List.of(), List.of(), open,
                    new RewriteSearch(RewriteSearch.For.THE_MEASURE, runs)));
            Map<Replacement, Searched> out = new LinkedHashMap<>();
            for (ReplacementOwed each : open) {
                ReplacementDisposition came = composed.discharge().at(each);
                List<String> inputs = came instanceof ReplacementDisposition.Witnessed(var row)
                        ? composed.rowFor(row).inputs().stream().map(FixtureTemplate::text).toList()
                        : List.of();
                out.put(each.replacement(), new Searched(came, inputs));
            }
            return Answer.of(out);
        }
    }

    /**
     * Every rewrite of one behavior's body and what the rows came to about it, or nothing where the
     * measure has no value for it.
     */
    public static Optional<ReplacementEvidence.Summary> summaryOf(Db db, String module,
                                                                   String behavior) {
        Map<String, ReplacementEvidence> all = db.ask(new Measured(module)).value();
        ReplacementEvidence its = all == null ? null : all.get(behavior);
        return its == null ? Optional.empty() : its.measured().made();
    }

    /**
     * What tells a rewrite from the others of its body whose words read the same: the measure's
     * own answer, which every surface that words a rewrite asks, so that a rewrite is told apart
     * the same way on each.
     */
    public static Optional<ReplacementEvidence.ToldApartBy> toldApartBy(
            Db db, String module, String behavior, ReplacementAsWritten rewrite) {
        return summaryOf(db, module, behavior)
                .flatMap(summary -> summary.toldApartBy(rewrite.replacement()));
    }

    /** The replacement measure of every behavior of one module. */
    public record Measured(String name) implements Key<Map<String, ReplacementEvidence>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, ReplacementEvidence>> compute(Db db) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, ModuleReading.WITH_ITS_ROWS));
            Map<String, Adequacy.RowReading> byTarget =
                    db.ask(new Adequacy.RowReadings(name)).value();
            if (!prepared.present() || byTarget == null) {
                return Answer.absent();
            }
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, ModuleReading.WITH_ITS_ROWS)).value();
            Map<String, List<ReplacementReading.Account>> read =
                    db.ask(new Readings(name)).value();
            return Adequacy.answerEveryBehavior(prepared.value(), behavior -> {
                String named = behavior.name();
                if (prepared.value().isComposition(behavior)) {
                    return ReplacementEvidence.noBody();
                }
                switch (Adequacy.bodyReading(db, name, checked, named)) {
                    case BodyReading.NoBody _ -> {
                        return ReplacementEvidence.noBody();
                    }
                    case BodyReading.Unread why -> {
                        return ReplacementEvidence.bodyNotRead(named, why);
                    }
                    case BodyReading.Read _ -> { }
                }
                Adequacy.RowReading observed =
                        Adequacy.RowReadings.readingFor(byTarget, named);
                // The rows are run again under a rewrite only where the classes that carry the
                // rewrites ran them, which is the build that asked where the rows went.
                if (!observed.recordedArms()) {
                    return ReplacementEvidence.notAsked(ReplacementEvidence.NotAsked.NOT_ASKED);
                }
                if (observed.armsUnseen()) {
                    return ReplacementEvidence.unreadable(
                            Adequacy.BranchCoverage.rowsBehind(observed));
                }
                if (observed.rowsSeen().isEmpty() && !observed.someRowsUnseen()) {
                    return ReplacementEvidence.notAsked(ReplacementEvidence.NotAsked.NO_ROWS);
                }
                List<ReplacementReading.Account> accounts =
                        read == null ? null : read.get(named);
                if (accounts == null) {
                    return ReplacementEvidence.bodyNotRead(named,
                            new BodyReading.NotInElaboration());
                }
                Map<Replacement, Searched> searched = accounts.stream().anyMatch(each ->
                        each.standing() instanceof ReplacementReading.Standing.Open)
                        ? db.ask(new Witnesses(name, named)).value() : Map.of();
                List<ReplacementEvidence.Rewrite> rewrites = new ArrayList<>();
                for (ReplacementReading.Account each : accounts) {
                    rewrites.add(new ReplacementEvidence.Rewrite(each.written(),
                            each.reportAt(), outcomeOf(each.standing(),
                                    searched == null ? null : searched.get(each.replacement()))));
                }
                return ReplacementEvidence.measured(name, named, rewrites,
                        Adequacy.BranchCoverage.rowsBehind(observed));
            });
        }

        /**
         * What one rewrite came to: what the written rows came to, and where they left it open,
         * what the search for a row came to.
         */
        private static ReplacementEvidence.Outcome outcomeOf(ReplacementReading.Standing standing,
                                                             Searched searched) {
            return switch (standing) {
                case ReplacementReading.Standing.Noticed(var by) ->
                        new ReplacementEvidence.Noticed(by);
                case ReplacementReading.Standing.Unnoticed(var shownBy, var lookFor) ->
                        new ReplacementEvidence.Unnoticed(
                                new ReplacementEvidence.ShownBy.AWrittenRow(shownBy), lookFor);
                case ReplacementReading.Standing.CannotBeAsked(
                        ReplacementEvidence.Undecided.LeftOpen why) ->
                        new ReplacementEvidence.Undecided(why);
                case ReplacementReading.Standing.Open(var lookFor) -> searched == null
                        ? new ReplacementEvidence.Undecided(
                                ReplacementEvidence.Undecided.Way.atNoAllowance(
                                        ReplacementEvidence.Undecided.Why.NOTHING_RAN))
                        : switch (searched.disposition()) {
                            case ReplacementDisposition.Witnessed _ ->
                                    new ReplacementEvidence.Unnoticed(
                                            new ReplacementEvidence.ShownBy.AComposedRow(
                                                    searched.inputs()), lookFor);
                            case ReplacementDisposition.NoneFound(var ended) ->
                                    new ReplacementEvidence.Undecided(whyNoneFound(ended));
                        };
            };
        }

        /**
         * Every way a search that found nothing ended, each said as itself and as it was met
         * there: which figure a wider run would have to raise is what a reader of an undecided
         * rewrite acts on, and ranking one way over another would hand them one of two.
         *
         * <p>None of how a way was met is dropped. One met at a figure by one run and at something
         * no run allows by another is said as both: the figure is one a wider run gets past, and
         * the rest is what it meets again.
         */
        static List<ReplacementEvidence.Undecided.Way> whyNoneFound(
                Map<ReplacementDisposition.Ended, ReplacementDisposition.Met> ended) {
            List<ReplacementEvidence.Undecided.Way> out = new ArrayList<>();
            ended.forEach((each, met) -> out.add(new ReplacementEvidence.Undecided.Way(
                    switch (each) {
                        case EVERY_ROW_ANSWERED_ALIKE ->
                                ReplacementEvidence.Undecided.Why.NO_ROW_ANSWERED_DIFFERENTLY;
                        case NOTHING_WAS_COMPOSED ->
                                ReplacementEvidence.Undecided.Why.NOTHING_WAS_COMPOSED;
                        case RUNS_A_REWRITE_MAY_TAKE ->
                                ReplacementEvidence.Undecided.Why.RUNS_SPENT;
                        case A_FIGURE_OF_THE_COMPOSING ->
                                ReplacementEvidence.Undecided.Why.A_COMPOSING_FIGURE_REACHED;
                        // A figure where one of the runs went past one, and something no run
                        // allows where one stopped at that: one it could not be applied in, one
                        // that answered nothing, the host's stack.
                        case A_RUN_DID_NOT_COME_BACK ->
                                ReplacementEvidence.Undecided.Why.A_RUN_DID_NOT_COME_BACK;
                        case A_RULE_REFUSED_A_CANDIDATE ->
                                ReplacementEvidence.Undecided.Why.A_RULE_REFUSED_A_CANDIDATE;
                        case NOTHING_RAN -> ReplacementEvidence.Undecided.Why.NOTHING_RAN;
                        // The measure's search is asked for on the measure's behalf, which no
                        // block's row limit stops ({@link RewriteSearch.For#THE_MEASURE}).
                        case ROWS_A_BLOCK_MAY_HOLD -> throw new IllegalStateException(
                                "a search for the measure stopped at the rows a block may hold");
                    }, met)));
            return out;
        }
    }

    private Replacements() {}
}
