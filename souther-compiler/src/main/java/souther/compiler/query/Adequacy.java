package souther.compiler.query;

import static souther.compiler.query.ModuleReading.WITH_ITS_ROWS;

import souther.compiler.carrier.Lookup;
import souther.compiler.carrier.Membership;
import souther.compiler.execute.BoundaryValues;
import souther.compiler.execute.ExampleExecution;
import souther.compiler.execute.RowTrials;
import souther.compiler.execute.RunStop;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.observe.AnswerChange;
import souther.compiler.observe.AnswerObservation;
import souther.compiler.observe.ObservedValue;
import souther.compiler.check.Prepared;
import souther.compiler.check.Clause;
import souther.compiler.check.ClauseName;
import souther.compiler.diag.PhysicalPos;
import souther.compiler.partition.AComparisonRead;
import souther.compiler.partition.ClauseOfAConstruction;
import souther.compiler.partition.ClosureGap;
import souther.compiler.partition.GuardThresholds;
import souther.compiler.partition.PassedConstruction;
import souther.compiler.partition.StopPastTheRepresentation;
import souther.compiler.meaning.Quantity;
import souther.compiler.partition.CountWitnesses;
import souther.compiler.partition.ReachWitnesses;
import souther.compiler.partition.RowSearch;
import souther.compiler.observe.ArmObservation;
import souther.compiler.observe.Classification;
import souther.compiler.meaning.MeaningsOfABody;
import souther.compiler.partition.BehaviorInputs;
import souther.compiler.partition.ComposedRow;
import souther.compiler.partition.ConditionOccurrence;
import souther.compiler.partition.LineOrigin;
import souther.compiler.partition.ReadingSeat;
import souther.compiler.partition.ReplacementOwed;
import souther.compiler.partition.RowToRun;
import souther.compiler.partition.RowWriting;
import souther.compiler.partition.RulesTaken;
import souther.compiler.partition.CaseCandidates;
import souther.compiler.partition.CaseOfAStatement;
import souther.compiler.partition.CaseWay;
import souther.compiler.partition.CasesTheRowsTook;
import souther.compiler.partition.NumbersAskedFor;
import souther.compiler.partition.RunPlacement;
import souther.compiler.partition.RuleStep;
import souther.compiler.partition.ShownBy;
import souther.compiler.partition.WhereNothingIsAnswered;
import souther.compiler.inputs.StepWhereARunMayStop;
import souther.compiler.inputs.StepWhereAStopIsNotShown;
import souther.compiler.inputs.TermPath;
import souther.compiler.inputs.WhatIsShownOfAStop;


import souther.compiler.coverage.AlignedObservation;
import souther.compiler.coverage.ReachEvidence;
import souther.compiler.coverage.ConditionOutcomeSite;
import souther.compiler.coverage.ArmProbe;
import souther.compiler.coverage.ArmReplacements;
import souther.compiler.coverage.ComparisonEmissionIndex;
import souther.compiler.coverage.ControlPlace;
import souther.compiler.coverage.CoverageSites;
import souther.compiler.coverage.OutcomeName;
import souther.compiler.coverage.RunBodies;
import souther.compiler.coverage.Rewriting;
import souther.compiler.coverage.RunRecord;
import souther.compiler.coverage.RunRewrite;
import souther.compiler.coverage.WalkProbe;
import souther.compiler.coverage.WalkRewrites;
import souther.compiler.coverage.WalkedNoFurther;
import souther.compiler.coverage.SiteNumbering;
import souther.compiler.coverage.SourceOutcome;
import souther.compiler.reach.PathDecision;
import souther.compiler.reach.Reachability;
import souther.compiler.reach.ValuesNamed;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.DiagnosticCode;
import souther.compiler.diag.Region;
import souther.compiler.diag.msg.DeadBranchMessage;
import souther.compiler.diag.msg.ExampleMessage;
import souther.compiler.diag.msg.Message;
import souther.compiler.diag.msg.ReportMessage;
import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.diag.msg.Supporting;
import souther.compiler.check.RuleCitation;
import souther.compiler.diag.Citation;
import souther.compiler.diag.Localizable;
import souther.compiler.diag.SourcePos;
import souther.compiler.coverage.CoverageSites;
import souther.compiler.examples.FixtureReader;
import souther.compiler.ast.Hir;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.BehaviorAnswers;
import souther.compiler.check.CallPassage;
import souther.compiler.check.StopOrigin;
import souther.compiler.check.CalledBody;
import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.check.BehaviorBodies;
import souther.compiler.check.FakeTables;
import souther.compiler.check.AtomSpace;
import souther.compiler.check.BoundaryOutput;
import souther.compiler.check.DeparturesNoRunTakes;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.PathReachability;
import souther.compiler.inputs.ValueDefinitions;
import souther.compiler.check.DeclarationCitations;
import souther.compiler.check.DeclaredSig;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.PublishedDeclarations;
import souther.compiler.check.RuleRef;
import souther.compiler.publish.CanonicalSelection;
import souther.compiler.publish.PublicationOrders;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.TypeCardinality;
import souther.compiler.check.CheckSurface;
import souther.compiler.check.FixtureValueEntries;
import souther.compiler.check.Sig;
import souther.compiler.check.StatedContract;
import souther.compiler.check.SpecImplementation;
import souther.compiler.check.SumCases;
import souther.compiler.check.DerivedSymbols;
import souther.compiler.check.TypeOps;
import souther.compiler.types.OccurrenceLineage;
import souther.compiler.types.StepOfACopy;
import souther.compiler.types.ReachName;
import souther.compiler.types.ValueName;
import souther.compiler.observe.Disposition;
import souther.compiler.observe.ExpectationState;
import souther.compiler.observe.Figure;
import souther.compiler.observe.Incompleteness;
import souther.compiler.observe.MeasureReason;
import souther.compiler.observe.RowIdentity;
import souther.compiler.observe.RowOutcome;
import souther.compiler.observe.RowRef;
import souther.compiler.observe.Stage;
import souther.compiler.observe.Target;
import souther.compiler.partition.AnswersStoodIn;
import souther.compiler.partition.Axis;
import souther.compiler.partition.AxisId;
import souther.compiler.partition.CameToNothing;
import souther.compiler.partition.AnswersDemanded;
import souther.compiler.partition.BorderQuantity;
import souther.compiler.partition.ClassOfAPosition;
import souther.compiler.partition.Border;
import souther.compiler.partition.BorderObligationId;
import souther.compiler.partition.HeldOutcome;
import souther.compiler.partition.DerivedValues;
import souther.compiler.partition.DomainPoint;
import souther.compiler.partition.FarEnd;
import souther.compiler.partition.LeftOutPoint;
import souther.compiler.partition.NotOwedPoint;
import souther.compiler.partition.RoleAnswer;
import souther.compiler.partition.LevelRealizer;
import souther.compiler.partition.MeasuredInput;
import souther.compiler.partition.ReachingCuts;
import souther.compiler.partition.PointSearchGoal;
import souther.compiler.partition.Realization;
import souther.compiler.partition.Standing;
import souther.compiler.partition.RowDemand;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.ExpansionLineage;
import souther.compiler.types.ExpansionSite;
import souther.compiler.partition.ObligationIdentity;
import souther.compiler.partition.WhereACaseOfAnInputIsOwed;
import souther.compiler.partition.PointRole;
import souther.compiler.inputs.AnInputRead;
import souther.compiler.inputs.DeclaredInput;
import souther.compiler.inputs.InputDemand;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.InputUses;
import souther.compiler.core.Contract;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.types.BindingId;
import souther.compiler.partition.DecidedCondition;
import souther.compiler.partition.DecisionCondition;
import souther.compiler.partition.DecisionReading;
import souther.compiler.partition.DecisionRule;
import souther.compiler.partition.GenerationOutcome;
import souther.compiler.partition.KeyOrderCandidates;
import souther.compiler.partition.FixtureReferences;
import souther.compiler.partition.FixtureTemplate;
import souther.compiler.partition.CompositionAccount;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.partition.CompositionShortfall;
import souther.compiler.partition.Generator;
import souther.compiler.partition.InputNumbersAnAnswerTurnsOn;
import souther.compiler.partition.WhatARowAsks;
import souther.compiler.partition.ObservedInputs;
import souther.compiler.partition.BodyInputReading;
import souther.compiler.partition.BodyReading;
import souther.compiler.partition.ClassDisposition;
import souther.compiler.partition.FillResult;
import souther.compiler.partition.GenerationPlan;
import souther.compiler.partition.GenerationReason;
import souther.compiler.partition.Partitions;
import souther.compiler.partition.ReplacementDisposition;
import souther.compiler.partition.RewriteSearch;
import souther.compiler.partition.InteractionCells;
import souther.compiler.partition.RowRegion;
import souther.compiler.partition.StatementsOfAnInput;
import souther.compiler.partition.TakenConstraint;
import souther.compiler.partition.WhereARunStopped;
import souther.compiler.partition.WayToTheBorder;
import souther.compiler.partition.LeftUndone;
import souther.compiler.partition.LookingForARow;
import souther.compiler.partition.WhatStopsMeasuring;
import souther.compiler.reading.CoverageRead;
import souther.compiler.reading.PathAccess;
import souther.compiler.reading.WayIn;
import souther.compiler.reading.WhatABodyStates;
import souther.compiler.types.Type;
import souther.compiler.types.SourceConstruct;
import souther.compiler.types.TypeSymbol;
import souther.compiler.values.Value;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SequencedSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** How well a module's {@code example} rows cover what it declares. */
public final class Adequacy {

    /**
     * How much of this a build asked to be told.
     *
     * <p>Off by default, and one dial rather than several. What separates the levels is what a
     * report at each of them needs of the rows, which is what it costs: reading what the rows
     * already established is free, and finding out which arms they went through means generating a
     * second set of classes and running every row again. A build that did not ask for the second
     * should not pay for it, and a report that quietly measured anyway would make every keystroke
     * in an editor generate bytecode nobody reads.
     *
     * <p><b>What a report needs, and not what the compilation does.</b> A report is one consumer
     * among several, and what the rows are actually observed with is the compilation's own
     * ({@link RowObservation}, said through {@link Compilation#observe}) — so a build reporting
     * nothing about the arms sits perfectly well on a compilation that records them, because
     * somebody else asked. Each predicate below says what a report at this level requires; nothing
     * reads them to find out what a run did.
     *
     * <p>Which measures a level leaves out is not read off this either. Every measure says for
     * itself how much of it was made, so a caller deciding from here what a measure's silence means
     * is a second answer to a question the measure already answered.
     */
    public enum Level {
        /** No measurement is made of the rows. What the model itself says is derived as ever — the
         *  cases a signature has, the classes a position divides into, the lines its rules draw —
         *  and every measure that would have read the rows against them says nobody asked, which is
         *  not the same as saying nothing. */
        OFF,
        /** What the rows already ran established, and what the rules say without running anything.
         *  A report here asks for nothing beyond the rows being read. */
        WITNESS,
        /** That, and what the arms took: a report here asks for the classes to record where each
         *  row went, which costs a second set of them and every row run again. */
        ALL;

        /**
         * Whether a report at this level needs the rows to record where each of them went.
         *
         * <p>Named for the work and not for what a measure comes to. It was {@code measuresArms},
         * which reads as "nothing about the arms is available" — and the arms a body has are read
         * off the checked bodies whatever this says, so that reading is exactly what a caller
         * gating on the name went without (issue #955).
         *
         * <p>What the rows were actually recorded with is not this. That is the compilation's
         * ({@link RowObservation#arms}), and a measure holding a reading of them asks the reading
         * ({@link RowReading#recordedArms}).
         */
        public boolean runsInstrumentedRows() {
            return this == ALL;
        }

        /**
         * Whether a build at this level asks for values to be composed at the lines it measures.
         *
         * <p>Its own question and not the one above it, though today they answer alike. What a
         * candidate settles is whether a row can be written at a point the rows missed, and finding
         * out costs a decoder run per point — 380 of them and sixteen seconds on the corpus this
         * was measured on, against a second of everything else a build at {@code witness} does. That
         * is not reading what the rows already established, so it is not what this level promises
         * (issue #955).
         *
         * <p><b>Read where a query is chosen, and nowhere inside one.</b> This says which question a
         * build puts, not what the answer to a question does — {@link BoundarySearch} composes
         * because it was asked, and it never reads a level to find out how much. A search that
         * decided its own work from a dial is the shape this issue is about: a caller who wanted
         * the values had nowhere to say so, and one who did not still paid for the decision to be
         * made inside. Where a caller says which reading it wants is {@link HowALineIsRead}, and
         * this becomes one of those at {@link #linesAskedOf} and nowhere else.
         *
         * <p>About measuring, and not about a person asking for rows. What {@code souther examples
         * --generate} composes is asked for by the request rather than by the level, and it builds
         * whatever answering that request takes.
         *
         * <p>What a level that does not compose gets is the rules' own answer: a point inside what
         * every rule reaching it leaves is writable because the rules say so, and a point only a
         * value could settle stays unknown — reported, and counted against nobody, which is the
         * account the specification already gives an edge nothing has settled.
         */
        public boolean composesValues() {
            return this == ALL;
        }

        /**
         * Whether a report at this level needs the rows read, and what the rules say derived from
         * them.
         *
         * <p>Named for the work, as the one above it is. It was {@code reports}, which invited the
         * reading this issue is about: a caller that took "this level does not report" for "this
         * evidence is not wanted" was deciding what a measure's answer meant from the level again,
         * one dial down (issue #955).
         *
         * <p>Whether they are read is not this. Somebody asking for rows needs them read without
         * wanting a report at all, and what the compilation does about it is
         * {@link RowObservation#readsRows}.
         */
        public boolean readsRows() {
            return this != OFF;
        }

        /**
         * The word a caller writes for this level: {@code souther --adequacy}, and the language
         * server's {@code initializationOptions.souther.adequacy}.
         *
         * <p>A switch with no default, so a level added here is a level without a word until it is
         * given one, and both callers read it from the same place rather than each keeping a table.
         */
        public String spelling() {
            return switch (this) {
                case OFF -> "off";
                case WITNESS -> "witness";
                case ALL -> "all";
            };
        }

        /** The level {@code word} is the {@link #spelling} of, or empty where it names none. */
        public static Optional<Level> spelled(String word) {
            for (Level level : values()) {
                if (level.spelling().equals(word)) {
                    return Optional.of(level);
                }
            }
            return Optional.empty();
        }
    }

    /**
     * What a build asked for: how much to measure, and whether to be told it as warnings.
     *
     * <p>Two things rather than one, because a caller can want either without the other.
     * {@code souther examples} wants the measurement without the warnings — its whole output is the
     * report, which says everything these warnings would say and says it in one place, so printing
     * both would be the same news twice.
     *
     * <p>What a build is held to is not here, because it is not asked for: every obligation the
     * account derives is a row the model asks for ({@link About.OfAnObligation}). A measure a build
     * did not ask for is one that was not made rather than one that is outside the question, so a
     * level that measures less leaves a verdict of {@code undetermined} rather than a shorter list
     * of what is owed.
     */
    public record Asked(Level level, boolean warn) {

        /**
         * Nothing measured is nothing to be warned about.
         *
         * <p>Held here rather than defended against wherever the warnings are made. `--adequacy
         * off` asks to be warned — the word names a level and the flag beside it is a build's
         * default — and that request contradicts itself: what a warning says is what a measure
         * found, and at this level no measure was made. Read as written, whoever emits them had to
         * ask the level whether to believe the request, which is this issue's shape arriving in the
         * one place it had not been taken out of (issue #955).
         */
        public Asked {
            warn = warn && level.readsRows();
        }

        public static final Asked NOTHING = new Asked(Level.OFF, false);

        /** Measured and said. */
        public static Asked warningsAt(Level level) {
            return new Asked(level, true);
        }

        /**
         * Everything measured, for a report that is the whole of what a command answers with.
         *
         * <p>{@code souther examples} asks for this. That command chooses no measurement — its
         * output is the report, so everything is measured — and what the report marks as a gap is
         * the account's ({@link About.OfAnObligation}) rather than a word the caller wrote: a
         * report answering a narrower question than the build beside it is how {@code souther
         * examples --strict} came to exit 0 on a model a compile refused, with the gaps printed in
         * the report that had just called it satisfied.
         */
        public static Asked fullReport() {
            return new Asked(Level.ALL, false);
        }

        /**
         * As much as {@code level} measures, for a report to read. An editor asks for this: what it
         * draws beside a declaration is a report, and a warning saying the same thing again would be
         * the same news twice on the same line.
         */
        public static Asked reportOnly(Level level) {
            return new Asked(level, false);
        }

    }

    /** What the build asked for. Absent is {@link Asked#NOTHING}. */
    public record Requested() implements Input<Asked> {}

    /**
     * The behaviors a run measures, where it asks about some and not all: a null part chooses
     * every one there is.
     *
     * <p>What a measure of a module reads off a behavior it was not asked about is work no one
     * reads. So a measure leaves such a behavior out of its answer, the way it leaves out one it
     * cannot read, and every reader of a module's behaviors under this choice asks {@link #chosen}
     * first.
     */
    public record Choice(String module, String behavior) {

        /** Every behavior of every module. */
        public static final Choice EVERYTHING = new Choice(null, null);

        /** Whether this leaves some behavior out. */
        public boolean narrows() {
            return module != null || behavior != null;
        }

        boolean includes(String inModule, String named) {
            return (module == null || module.equals(inModule))
                    && (behavior == null || behavior.equals(named));
        }
    }

    /** Which behaviors the run measures. Absent is {@link Choice#EVERYTHING}. */
    public record Chosen() implements Input<Choice> {}

    /** The behaviors this build measures. */
    static Choice choiceOf(Db db) {
        Choice choice = db.ask(new Chosen()).value();
        return choice == null ? Choice.EVERYTHING : choice;
    }

    /** Whether {@code behavior} of {@code module} is one this build measures. */
    public static boolean chosen(Db db, String module, String behavior) {
        return choiceOf(db).includes(module, behavior);
    }

    /**
     * Whether the run leaves a behavior unmeasured where its author is told what to change and
     * measuring it as written stops at a figure ({@link ToBeChangedFirst}). Absent is that it
     * measures every behavior it chooses.
     */
    public record LeavingWhatIsToBeChanged() implements Input<Boolean> {}

    /** Whether this build leaves what is to be changed ({@link LeavingWhatIsToBeChanged}). */
    static boolean leavesWhatIsToBeChanged(Db db) {
        return Boolean.TRUE.equals(db.ask(new LeavingWhatIsToBeChanged()).value());
    }

    /** What of {@code behavior} of {@code module} is left for its author to change. */
    public static ToBeChangedFirst.Left leftToBeChanged(Db db, String module, String behavior) {
        ToBeChangedFirst.Left left = db.ask(new ToBeChangedFirst(module, behavior)).value();
        return left == null ? ToBeChangedFirst.Left.NOTHING : left;
    }

    /** Whether the body of {@code behavior} of {@code module} is one this build reads to measure
     *  it: one it chooses, and does not leave for its author to change. */
    private static boolean readsTheBodyOf(Db db, String module, String behavior) {
        return chosen(db, module, behavior)
                && leftToBeChanged(db, module, behavior).figure().isEmpty();
    }

    /**
     * Everything measured about one module, for a caller that wants it in one piece. A map is null
     * where the question could not be answered at all, which is not the same as an empty one.
     *
     * <p>The lines each behavior's positions met are not here. A reader that measures a behavior
     * reads its account, and a reader that shows a border whole asks {@link BoundaryReadings} by
     * name — put here beside the accounts made from it, it would be a surface nobody asked for and
     * a second way to reach the same answer.
     *
     * @param signatures what the rows establish about each behavior's inputs and output
     * @param partitions what they establish about its classes
     * @param accounts   what each behavior is owed a row for at the lines its own rules draw
     *                   ({@link BodyBorders})
     * @param branches   what they establish about the arms of each body
     */
    public record Of(Map<String, SignatureEvidence> signatures,
                     Map<String, PartitionEvidence> partitions,
                     Map<String, Measure<List<BorderObligationPointAssessment>>> accounts,
                     Map<String, BranchEvidence> branches) {}

    /** Nothing read, so nothing proven and nothing shown wrong. What a measure gets where the
     *  reading is not available, which leaves every arm owed whatever it was owed. */
    public static final PathReachability.Answers.AsRun NOTHING_PROVEN =
            new PathReachability.Answers.AsRun(PathReachability.Answers.NONE,
                    PathReachability.Answers.Contradictions.NONE);

    static Asked askedOf(Db db) {
        Asked asked = db.ask(new Requested()).value();
        return asked == null ? Asked.NOTHING : asked;
    }

    static Level levelOf(Db db) {
        return askedOf(db).level();
    }

    /**
     * What this compilation was asked to observe of its rows. Absent is {@link RowObservation#NONE}.
     *
     * <p>Its own input and not a reading of {@link Requested}. What a build asked to be told about
     * is one question and what its rows are observed with is another, and the second is settled
     * before a row runs: a caller that needs the rows read and their arms recorded for something
     * other than the report — somebody asking for rows — has to be able to say so without asking
     * for a measurement it did not want.
     *
     * <p>Every consumer of one compilation gets one answer, because the rows run once. So what is
     * held here is what they need between them, and a caller says what it needs rather than what
     * the compilation should do ({@link Compilation#observe}).
     */
    public record Observing() implements Input<RowObservation> {}

    /**
     * What this compilation observes of its rows.
     *
     * <p>Read where a question about the run is put, and nowhere a reading of one is held. What the
     * rows were observed with is the compilation's own arrangement; what a reading of them may say
     * is the reading's ({@link RowReading#recordedArms}).
     */
    static RowObservation observationAsked(Db db) {
        RowObservation asked = db.ask(new Observing()).value();
        return asked == null ? RowObservation.NONE : asked;
    }

    /** What this compilation's rows have to record as they run. */
    static ArmObservation armsAsked(Db db) {
        return observationAsked(db).arms();
    }

    /**
     * How a measurement of this compilation reads the lines.
     *
     * <p>The one place a level becomes a reading, as {@link Compilation#measure} is the one place it
     * becomes a requirement of the run. Below this nothing asks the level: what a query is answering
     * is which reading it was put, and a query that read the level to find out would answer one
     * caller's question with another caller's budget.
     *
     * <p>About a measurement and about nothing else. What a caller asking for rows reads the lines
     * as is {@link #OFFERED_ROWS_READ_AS}, which follows from what an offering is.
     */
    public static HowALineIsRead linesAskedOf(Db db) {
        return levelOf(db).composesValues()
                ? HowALineIsRead.VALUES_COMPOSED : HowALineIsRead.THE_RULES_ALONE;
    }

    /**
     * How the lines are read where a row is offered at them.
     *
     * <p>Composing, whatever the build asked to be told. A request for rows is answered with the
     * rows, and a reading that composed none has none to hand over.
     *
     * <p>One constant and not two callers agreeing. The account of what is owed and the settling of
     * what the offered rows answer read the same lines, and read apart they hold one point as a row
     * this model is owed and as one nothing showed anything about — which is two answers about one
     * row.
     */
    static final HowALineIsRead OFFERED_ROWS_READ_AS = HowALineIsRead.VALUES_COMPOSED;

    /**
     * One answer for every behavior a module declares, which is what a measure of a module answers.
     *
     * <p><b>The key set is the producer's and there is nowhere to drop one.</b> A measure whose
     * question a behavior cannot be asked answers that it could not be asked, and a measure that
     * skipped the behavior instead published a map with a hole in it — one its own readers then
     * read three ways: as a composition with nothing to measure, as the whole query not having
     * answered, and as this compiler disagreeing with itself. Two of those are wrong about a
     * behavior whose declaration rests on a name nothing resolved, and the third stops the report.
     *
     * <p>So the loop is here and the caller writes what one behavior comes to. It is handed a
     * declaration and owes a value: a mapper that answered {@code null} would be the skip again,
     * written as a return.
     *
     * <p>Two behaviors of one name would be one entry, which is why what went in is counted against
     * what came out. The surface holds each name once ({@link CheckSurface#behaviors}), and a key
     * set alone cannot tell one it held twice from an answer that was overwritten.
     */
    static <T> Answer<Map<String, T>> answerEveryBehavior(
            CheckSurface prepared,
            java.util.function.Function<Hir.BehaviorDef, T> answer) {
        Map<String, T> out = new LinkedHashMap<>();
        for (Hir.BehaviorDef behavior : prepared.behaviors()) {
            out.put(behavior.name(), java.util.Objects.requireNonNull(answer.apply(behavior),
                    () -> "no answer for `" + behavior.name() + "` of `" + prepared.name() + "`"));
        }
        if (out.size() != prepared.behaviors().size()) {
            throw new IllegalStateException("`" + prepared.name() + "` declares "
                    + prepared.behaviors().size() + " behaviors and answered for " + out.size());
        }
        return Answer.of(Ordered.map(out));
    }

    /**
     * What the rows say about one behavior's signature.
     *
     * <p>An aggregate and not a number of its own: the numbers are the output's and the inputs'.
     * What its own measurement carries is that there was something to count and it was counted, and
     * what it went without is the union of what its parts went without and what the signature
     * measure itself could not see.
     */
    public record SignatureEvidence(OutputCaseEvidence output,
                                    Measure<List<InputCaseEvidence>> inputs,
                                    InputPositions layout,
                                    Measure<Counted> counted) {

        /**
         * What the account keys a case of one of these inputs on.
         *
         * <p>The one place the rule is written. A case of a sum an input ranges over and the class
         * that sum makes of the position are one thing a row is owed for where the behavior has
         * that position; where its input is read at its stages, nothing divides a position of its
         * own and the case is what it is owed at. Both the finding about such a case and the entry
         * the account publishes for it are made here, so a consumer joining one to the other is
         * joining two readings of one value rather than two values that have to agree.
         *
         * @throws IllegalStateException where the layout was not read, which is a signature
         *         nothing could be measured of and so a case nothing found missing
         */
        public souther.compiler.partition.WhereACaseOfAnInputIsOwed owedAt(
                String behavior, int at, TypeSymbol missing) {
            return switch (layout) {
                case InputPositions.Declared(List<String> names) -> {
                    if (at < 0 || at >= names.size()) {
                        throw new IllegalStateException("the cases of input " + at + " of `"
                                + behavior + "` were measured at a position its declaration does"
                                + " not have");
                    }
                    yield new ObligationIdentity.OfAClass(new ClassOfAPosition(
                            new souther.compiler.partition.AxisId(behavior, names.get(at)),
                            missing.name()));
                }
                case InputPositions.AtStages _ ->
                        new ObligationIdentity.OfAnInputCase(behavior, at, missing);
                case InputPositions.NotRead _ -> throw new IllegalStateException(
                        "the cases of input " + at + " of `" + behavior + "` are owed somewhere"
                                + " and this compilation did not read what it takes");
            };
        }

        /**
         * The obligations this measure's own account holds, for the input at {@code at}.
         *
         * <p>What a row is owed at, published where nothing else publishes it: the cases of an
         * input of a behavior with no position of its own. Where it has one, the axes carry that
         * entry and this is empty — one obligation is one entry, and a second array listing it
         * would be the same thing published twice for a consumer to reconcile.
         *
         * <p>Every case a row is owed at and not the ones no row wrote. An account is what there is
         * to cover; which of them a finding is about is the finding's.
         */
        public List<ObligationIdentity> owned(String behavior, InputCaseEvidence input) {
            if (!(layout instanceof InputPositions.AtStages)) {
                return List.of();
            }
            List<ObligationIdentity> out = new ArrayList<>();
            for (TypeSymbol each : input.coverable()) {
                out.add(owedAt(behavior, input.at(), each));
            }
            return List.copyOf(out);
        }

        /**
         * That the signature's cases were counted.
         *
         * <p><b>Whether the positions are known is not whether the boundary was worked out.</b> They
         * are two questions and this measure exists because they are: a declared behavior writes its
         * parameters, so its layout is known off the declaration whatever the boundary did, and only
         * the cases at each position go unread. A {@code >->} writes none — it takes what its first
         * stage takes — so a composition is the one shape whose layout has nowhere else to come
         * from, and the one whose positions can be unknown.
         *
         * <p><b>Which is why they are inside a measure and not a bare list.</b> Held as a list, an
         * unknown layout is an empty one — the same bytes as a behavior that takes nothing — and a
         * reader counting the entries would answer "no positions" to a question nobody could
         * answer. The same reason the positions of the partition measure are inside one
         * ({@code PartitionEvidence.partitioned}), which answers a different question about a
         * different set: what the model divides, which no declaration gives.
         */
        public record Counted() {}

        /** Why the signature has no numbers. */
        public enum NotASum implements NotApplicableReason {
            /** Neither the output nor any input is a sum, so there is no case anywhere for a row to
             *  cover and no row could make one. Held rather than read back from the two empty case
             *  sets below it: a reader that counted them would be answering a different question —
             *  how many cases there are — and getting this one right by coincidence. */
            NOT_A_SUM;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_BEHAVIOR;
            }
        }

        /** The same, for a measurement nobody asked for. */
        public enum NoRows implements NotMeasuredReason {
            /** No row names this behavior, so nothing was established about it either way. */
            NO_ROWS;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_BEHAVIOR;
            }
        }

        public static SignatureEvidence notASum(OutputCaseEvidence output,
                                                List<InputCaseEvidence> inputs,
                                                InputPositions layout) {
            return new SignatureEvidence(output, at(inputs), layout,
                    new Measure.NotApplicable<>(NotASum.NOT_A_SUM));
        }

        public static SignatureEvidence noRows(OutputCaseEvidence output,
                                               List<InputCaseEvidence> inputs,
                                               InputPositions layout) {
            return new SignatureEvidence(output, at(inputs), layout,
                    new Measurement.NotMeasured<>(NoRows.NO_ROWS));
        }

        /**
         * Something the boundary this measures is made of was missing, so no case of it was read.
         *
         * <p><b>The positions are answered for where the declaration says how many there are, and
         * not otherwise.</b> A declared behavior writes its parameters, so they are known and each
         * of them says its own cases were not read. A {@code >->} composition writes none: it takes
         * what its first stage takes, and that is what could not be worked out — so how many
         * positions it has is unknown, and the measure says so rather than answering nought.
         *
         * <p>Which is the whole of why this measure holds a measurement and not a list. The two
         * states are a behavior that takes nothing and a behavior nobody could count the positions
         * of, and as a list they are the same empty one.
         */
        public static SignatureEvidence notMeasurable(Hir.BehaviorDef behavior,
                                                      BoundaryForMeasurement.NotDerived why) {
            String name = behavior.name();
            // The positions themselves, where the declaration writes them. They are read off the
            // declaration and nothing about them went short — what could not be read is the cases
            // at each of them, which is each position's own answer. A measurement of the list that
            // said it was weakened would be a shortfall in a thing that has none, and the same two
            // states this measure exists to tell apart would be three.
            Measure<List<InputCaseEvidence>> positions =
                    behavior instanceof Hir.SpecBehavior spec
                            ? at(declaredPositions(name, spec, why))
                            : why.failed(name);
            // And where the cases of those positions are owed is not known either: what a behavior
            // takes is what could not be worked out, and a layout read off the kind of the
            // declaration here would be this measure answering from the one place that says it
            // could not.
            return new SignatureEvidence(OutputCaseEvidence.notMeasurable(why, name), positions,
                    new InputPositions.NotRead(), why.failed(name));
        }

        /** One entry per parameter the declaration writes, each saying its cases were not read. */
        private static List<InputCaseEvidence> declaredPositions(String behavior,
                                                                 Hir.SpecBehavior spec,
                                                                 BoundaryForMeasurement.NotDerived
                                                                         why) {
            List<InputCaseEvidence> out = new ArrayList<>(spec.params().size());
            for (int at = 0; at < spec.params().size(); at++) {
                out.add(InputCaseEvidence.notMeasurable(at, why, behavior));
            }
            return out;
        }

        /** The positions, where something wrote them down — the boundary, or the declaration the
         *  boundary was to have been built from. Every one of them, whatever was read at each. */
        static Measure<List<InputCaseEvidence>> at(List<InputCaseEvidence> inputs) {
            return new Measurement.Complete<>(List.copyOf(inputs));
        }

        /** Nobody asked for a measurement, so neither this nor anything under it was made. Its
         *  parts are built the same way rather than being emptied here: {@link #of} is the union of
         *  what they went without, and a measure nobody made went without nothing — so a signature
         *  assembled that way over unmeasured parts would come out complete. */
        public static SignatureEvidence notAsked(OutputCaseEvidence output,
                                                 List<InputCaseEvidence> inputs,
                                                 InputPositions layout) {
            return new SignatureEvidence(output, at(inputs), layout,
                    new Measurement.NotMeasured<>(NothingWasAsked.NOT_ASKED));
        }

        /** What the rows came to: the union of what its parts went without, and nothing else. An
         *  aggregate with a fact of its own would be a fact its parts do not have, and a reader of
         *  one of them would be right about a measure the whole contradicts. */
        // (the union is below; `weakening()` hands it on so nothing above lists the parts again)
        public static SignatureEvidence of(OutputCaseEvidence output,
                                           List<InputCaseEvidence> inputs,
                                           InputPositions layout) {
            WeakeningSet by = output.cases().weakening();
            for (InputCaseEvidence each : inputs) {
                by = by.union(each.cases().weakening());
            }
            return new SignatureEvidence(output, at(inputs), layout, by.isEmpty()
                    ? new Measurement.Complete<>(new Counted())
                    : new Measurement.Partial<>(new Counted(), by));
        }

        /** What every measure of this signature went without. The one place its parts are listed. */
        public WeakeningSet weakening() {
            return counted.weakening();
        }

        /** Whether this is what a behavior missing something its boundary is made of comes to. */
        public boolean notMeasurable() {
            return BoundaryForMeasurement.wasNotDerived(counted);
        }

        /**
         * The positions, where anything said how many there are.
         *
         * <p>Which is not the same as the boundary having been worked out: a declared behavior's
         * are its parameters, and they are here whatever became of the boundary — each of them
         * saying for itself what was read of its cases. What has none is a composition whose first
         * stage's boundary did not work out, which is the one shape with nowhere else to take a
         * layout from.
         *
         * <p>Throws there, the way {@link OutputCaseEvidence#seen()} and {@code PairSpace.counts()}
         * do. An accessor that answered an empty list instead would be the thing the measure around
         * it was introduced to remove: a reader would get an answer and no sign that nobody counted.
         */
        public List<InputCaseEvidence> positions() {
            return inputs.made().orElseThrow(() -> new IllegalStateException(
                    "a signature whose boundary was not read was asked for its positions"));
        }

        public SignatureEvidence {
            // And each of them where it says it is. Two things say which input a piece of evidence
            // is about — where it sits in this list, which is what the document publishes as the
            // order of `signature.inputs`, and what the evidence answers, which is what a finding
            // names a position by. They are read by different surfaces, so a list assembled out of
            // step would publish an array whose first entry called itself the second, and each
            // surface would go on being right about the one it reads.
            //
            // Asked of the positions where there are any. A measure that could not count them has
            // none to be out of step with, which is not the same as having none.
            List<InputCaseEvidence> at = inputs.made().orElse(null);
            if (at != null) {
                for (int i = 0; i < at.size(); i++) {
                    if (at.get(i).at() != i) {
                        throw new IllegalArgumentException("the evidence at input " + i
                                + " says it is input " + at.get(i).at());
                    }
                }
            }
        }
    }

    /**
     * What can arrive at each position of each behavior's input, in this module.
     *
     * <p>One reading per behavior, and every measure that needs a denominator reads it. What a
     * signature's cases are, what a position divides into, what arms a row is owed and what a
     * body's {@code unreachable} claims are held against are projections of that one reading, and
     * deriving it per measure is what let a case the rules refuse stay in one denominator while
     * another had already taken it out.
     *
     * <p>This answer is which behaviors the module has, and nothing about any of them: each
     * reading is {@link InputsOf} and is handed out as that behavior settled it. Walked here
     * instead, one was walked for every behavior of the module whenever anything about any of them
     * was edited — and the walk is what a reading costs, the declarations it opens being lent to it
     * by whoever read them first.
     */
    public record Inputs(String name) implements Key<Map<String, InputDomain>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, InputDomain>> compute(Db db) {
            // What a module has to be readable for before this says anything about it, asked for
            // whether they answer and not for what they answer. A module none of them holds for is
            // one this has no reading of, which is not the same thing as a module with no behaviors
            // — and a reader told the second when the first is true takes every measure of it as
            // covering nothing.
            //
            // The module and not its rows, which state nothing about what may arrive.
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, name);
            Answer<Map<String, DeclaredSig>> sigs = db.ask(new Bodies.DeclaredSignatures(name));
            Answer<Hir.Module> settled = db.ask(new Bodies.Settled(name));
            if (!prepared.present() || !scope.present() || !sigs.present() || !settled.present()
                    || !reading.present()) {
                return Answer.absent();
            }
            // A module a declaration of which has no boundary representation is one this says
            // nothing about. Why it has none was reported where the declaration is — a name that
            // denotes nothing, a field carrying a shape that cannot cross — and what a case can
            // arrive at cannot be read through such a declaration: asked anyway, the reading meets
            // a shape no position can have and says so about this compiler, which is true and is
            // not what the author of a mistyped model needs.
            if (!db.ask(new Shapes.Derived(name)).present()) {
                return Answer.absent();
            }
            Map<String, InputDomain> out = new LinkedHashMap<>();
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                if (!(behavior instanceof Hir.SpecBehavior spec)) {
                    continue;   // a composition's inputs are its first stage's, read there
                }
                Answer<InputDomain> one = db.ask(new InputsOf(name, spec.name()));
                if (one.present()) {
                    out.put(spec.name(), one.value());
                }
            }
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * What can arrive at each position of one behavior's input.
     *
     * <p>Rooted in what the behavior declares and in the declarations its inputs reach, which is
     * what the answer is about. A body beside it is neither: it names no position of this input and
     * states no rule about one, so an edit to it leaves this reading where it was rather than
     * walking it again.
     *
     * <p>A behavior nothing implements has one all the same — its clauses draw lines on positions
     * whether or not a body ever writes there — and a composition has none, its inputs being its
     * first stage's and read at that stage.
     */
    public record InputsOf(String module, String behavior) implements Key<InputDomain> {

        @Override
        public Answer<InputDomain> compute(Db db) {
            return readingWith(db, module, behavior, List.of());
        }

        /**
         * The reading the measurement is made against, closed over {@code also} as well as over
         * what the body and clauses name.
         *
         * <p>For a caller that builds a value and measures nothing: the paths a candidate has to
         * write at, which the enumeration stopped short of. A measurement reads {@link InputsOf}
         * itself, with no extra path, so the positions it counts do not depend on what anyone
         * built a value for.
         */
        static Answer<InputDomain> readingWith(Db db, String module, String behavior,
                                               List<TermPath> also) {
            Answer<Hir.SpecBehavior> spec = db.ask(new Bodies.Spec(module, behavior));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, module);
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, module);
            // This behavior's own signature and its own clauses, each asked for rather than taken
            // out of the module's index of them. Read whole, either index hands this reading the
            // module's identity: a behavior declared beside this one, or a clause stated on one,
            // moves the index and says nothing about what arrives here.
            Answer<DeclaredSig> declared = db.ask(new Bodies.DeclaredSignature(module, behavior));
            if (!spec.present() || !scope.present() || !declared.present() || !reading.present()) {
                return Answer.absent();
            }
            // The implementation the body was checked against, which is where a read of a parameter
            // gets the binding it carries: the check binds `fn`'s own binders and the lowering
            // leaves them alone. A behavior nothing implements has positions all the same.
            Answer<Hir.FnDef> fn = db.ask(new Bodies.SettledFn(module, behavior));
            SpecImplementation.Implemented implemented = fn.present()
                    ? SpecImplementation.align(spec.value(), fn.value()) : null;
            // What this behavior's body and clauses name, so the reading is closed over the paths
            // its measurement names as well as the ones the enumeration finds. Asked as the reading
            // is made and never after it: one that grew a position when somebody looked one up
            // would answer a question differently depending on what had been asked before it.
            Answer<InputUses.Walked> named = db.ask(new ReadsOf(module, behavior));
            if (!named.present()) {
                return Answer.absent();
            }
            return Answer.of(InputDomain.of(declared.value(),
                    implemented == null ? List.of() : implemented.declaredInputs(),
                    RuleReadingContext.of(reading.value(), db.ask(new Front.Reading()).value(),
                            db.readings(), Front.dayOf(db)),
                    new Shapes.CountedElsewhere(db),
                    named.value().demand().and(also),
                    dependenciesOf(spec.value())));
        }
    }

    /**
     * The finite input paths one behavior's measurement is going to name, and which positions of
     * its input what it states reads ({@link InputUses}).
     *
     * <p>Read off the body with a path environment and nothing else — no reading of the input, which
     * is what the paths are for. Which location a name stands for is settled by the parameters, the
     * bindings on the way and the case an arm selects; whether a row is ever written there is the
     * reading's answer, asked of the reading afterwards about the path this produced.
     *
     * <p>Both producers, because either alone leaves the other's rules about a position this had
     * not been told about. A body is where most of them are written and an injected behavior has
     * none at all, and a clause of the behavior draws its lines whether or not anything implements
     * it.
     *
     * <p>Spelled the way the reading spells the same locations, which is what the declarations put
     * under the parameters says ({@link DeclaredInput}). A path the reading would not spell is one it
     * holds no position under, whatever position it means.
     *
     * <p>One walk of each tree for both answers, so every node is placed once. What is read is not
     * known where a tree is missing: a behavior nothing implements reads what its implementation
     * will, and a clause not made into an expression may read anything. The paths are named all the
     * same, off the trees there are.
     */
    public record ReadsOf(String module, String behavior) implements Key<InputUses.Walked> {

        @Override
        public Answer<InputUses.Walked> compute(Db db) {
            Answer<Hir.SpecBehavior> spec = db.ask(new Bodies.Spec(module, behavior));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, module);
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, module);
            Answer<DeclaredSig> declared = db.ask(new Bodies.DeclaredSignature(module, behavior));
            if (!spec.present() || !scope.present() || !declared.present() || !reading.present()) {
                return Answer.absent();
            }
            Answer<Hir.FnDef> fn = db.ask(new Bodies.SettledFn(module, behavior));
            SpecImplementation.Implemented implemented = fn.present()
                    ? SpecImplementation.align(spec.value(), fn.value()) : null;
            // What this behavior states about its own answer, which names locations of an input as
            // readily as a body does and reaches them by the same paths.
            StatedTrees trees = treesOf(db, module, spec.value(), implemented,
                    db.ask(new Bodies.Stated(module, behavior)).value(),
                    DeclaredInput.of(declared.value(), reading.value()));
            DeclarationNewtypes newtypes = Shapes.declarationNewtypes(db);
            InputDemand demand = InputDemand.NONE;
            InputUses uses = InputUses.NOTHING;
            for (StatedTree each : trees.trees()) {
                InputUses.Walked walked = InputUses.of(each.expression(), each.names(),
                        each.parameters(), scope.value(), newtypes);
                demand = demand.and(walked.demand().paths());
                uses = uses.and(walked.uses());
            }
            return Answer.of(new InputUses.Walked(demand,
                    trees.all() ? uses : InputUses.NOT_KNOWN));
        }
    }

    /**
     * One tree a behavior states, with the names it is read under and the bindings a value of the
     * input enters it by.
     */
    private record StatedTree(Core expression, InputReads names, Set<BindingId> parameters) {}

    /**
     * The trees a behavior states: its body first, then each clause.
     *
     * @param all whether every tree there is to state was made: false where nothing implements the
     *            behavior or a clause was not made into an expression
     */
    private record StatedTrees(List<StatedTree> trees, boolean all) {}

    /** {@link StatedTrees} of one behavior. */
    private static StatedTrees treesOf(
            Db db, String module, Hir.SpecBehavior spec,
            SpecImplementation.Implemented implemented,
            StatedContract stated, DeclaredInput declared) {
        List<StatedTree> trees = new ArrayList<>();
        StatedTree body = bodyIn(db, module, spec, implemented, declared);
        if (body != null) {
            trees.add(body);
        }
        // No contract is a behavior that states no clause, or one whose clauses could not be read,
        // and only the first has every tree it states in hand.
        boolean every = stated == null ? spec.ensures().isEmpty()
                : statedIn(stated, declared, trees);
        return new StatedTrees(List.copyOf(trees), body != null && every);
    }

    /** The implementation's tree, or null where nothing implements the behavior. */
    private static StatedTree bodyIn(
            Db db, String module, Hir.SpecBehavior spec,
            SpecImplementation.Implemented implemented, DeclaredInput declared) {
        Bodies.CheckedBody checked = implemented == null ? null
                : db.ask(new Bodies.CheckedBehavior(module, spec.name())).value();
        if (checked == null) {
            return null;
        }
        // Which declared input each binder stands for, asked of the reading that divides an
        // implementation's parameters rather than measured off the front of its list.
        Map<BindingId, String> parameters = new LinkedHashMap<>();
        for (SpecImplementation.ParameterBinding.AnInput input : implemented.declaredInputs()) {
            BindingId binding = input.written().binder().binding();
            if (binding != null) {
                parameters.put(binding, input.declared().name());
            }
        }
        return new StatedTree(checked.body(),
                InputReads.ofParameters(parameters, declared, checked.elements(),
                        ValueDefinitions.of(checked.analysis(), Shapes.declarationNewtypes(db)),
                        dependenciesOf(spec)),
                parameters.keySet());
    }

    /** The behaviors a row of {@code spec} stands in for, which are the ones it declares it
     *  depends on. */
    private static Membership<ValueName.Behavior> dependenciesOf(Hir.SpecBehavior spec) {
        return Membership.built(add -> spec.dependsOnBehaviors().forEach(add::add));
    }

    /**
     * And the locations the behavior's own clauses name, added to them.
     *
     * <p>A second source and not a second reading. What draws a line on an input is written in a
     * body or in an {@code ensures}, and a reading built over one of them answers about the rules of
     * the other by not having the position they are about — which is the same silence a depth used
     * to produce, arriving from the other producer. An injected behavior has no body at all and
     * still states rules.
     *
     * <p>The parameters under the bindings the declaration gave them, which is not what a body binds:
     * a clause names them where it was written.
     *
     * @return whether every clause was made into an expression
     */
    private static boolean statedIn(StatedContract stated, DeclaredInput declared,
                                    List<StatedTree> out) {
        if (stated.isEmpty()) {
            return true;
        }
        Map<BindingId, String> parameters = new LinkedHashMap<>();
        for (Contract.Param param : stated.params()) {
            parameters.putIfAbsent(param.binding(), param.name());
        }
        InputReads names = InputReads.ofWhatIsDeclared(parameters, declared);
        boolean every = true;
        for (StatedContract.StatedRule rule : stated.rules()) {
            for (StatedContract.Conjunct conjunct : rule.conjuncts()) {
                Core said = conjunct.stated().orNull();
                if (said == null) {
                    every = false;
                } else {
                    out.add(new StatedTree(said, names, parameters.keySet()));
                }
            }
        }
        return every;
    }

    /**
     * One behavior's reading, or an empty one where the module's could not be made.
     *
     * <p>An absent reading is not a reading that found nothing: the difference is what the caller
     * goes on to say, and what it may say about a behavior whose signature is not in hand is
     * nothing. Written once so that each reader does not decide again what to do without one.
     *
     * <p>As the rows corrected it ({@link Arrived}), which is what a line is dropped by: a proof
     * that nothing arrives at a construct a row came to is a proof shown wrong, and a line
     * dropped by it would be dropped by a reading the run has already taken back.
     */
    private static PathReachability.Answers arrivalsOf(
            Map<String, PathReachability.Answers.AsRun> read, Hir.SpecBehavior spec) {
        PathReachability.Answers.AsRun asRun = read == null ? null : read.get(spec.name());
        return asRun == null ? PathReachability.Answers.NONE : asRun.answers();
    }

    /** The same, of what arrives at the constructs lines are drawn at ({@link ArrivedAtLines}). */
    private static PathReachability.Arrivals atTheLinesOf(
            Map<String, PathReachability.Arrivals> read, Hir.SpecBehavior spec) {
        return read == null ? PathReachability.Arrivals.NONE
                : read.getOrDefault(spec.name(), PathReachability.Arrivals.NONE);
    }

    /**
     * What a row would be written for: the input as it was read, and where the model divides it.
     *
     * <p><b>The one place a subject is made.</b> Which classes a position has and what a number
     * there is measured on are two answers about one behavior, and a caller that chose them
     * separately could pair a reading of one input with classes measured at another — two behaviors
     * taking a parameter spelled the same way is all it takes, and then a row is composed on one
     * reading's orders and read back through the other's walk. Here both come from the same
     * {@code (module, behavior)}, so there is nothing to pair.
     *
     * <p><b>Made where it is used and never kept in an answer.</b> The reading is a way of asking
     * the declarations further questions, and an answer holding one is an answer whose comparison
     * walks a capability rather than a value — which is what decides whether a compile changed
     * anything. So what the questions answer stays what it was, and whoever needs a subject asks
     * for the parts here: a caller that depends on this depends on the geometry, on the input's
     * reading and on the names it was read against, and is recomputed when any of them moves.
     *
     * <p>Null where the behavior has no such reading, which is a behavior nothing measured.
     */
    private static souther.compiler.partition.MeasuredInput subjectOf(
            Db db, String module, Hir.SpecBehavior spec) {
        InputReading read = inputReadingOf(db, module, spec);
        return read == null ? null : subjectOf(db, module, spec, read);
    }

    /**
     * The same, of {@code read}, which is {@code spec}'s input as {@link #inputReadingOf} reads it:
     * for a caller that hands the reading on beside the subject, and asks for it once.
     */
    static MeasuredInput subjectOf(Db db, String module, Hir.SpecBehavior spec,
                                   InputReading read) {
        souther.compiler.partition.Partitions.Partitioning divided =
                db.ask(new Divided(module, spec.name())).value();
        Answer<DerivedSymbols> scope = Names.derivedSymbols(db, module);
        if (divided == null || !scope.present()) {
            return null;
        }
        // The reading is the one the classification holds, not one looked up beside it. Both this
        // and what divides it are about the same behavior of the same module, so there is no pair
        // to get wrong.
        return MeasuredInput.of(spec.name(), read, divided);
    }

    /** The reading of {@code spec}'s input every measure of it reads, or null where there is
     *  none. */
    static InputReading inputReadingOf(Db db, String module, Hir.SpecBehavior spec) {
        Answer<RuleReadingSource> reading = Shapes.ruleReading(db, module);
        Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(module));
        if (!sigs.present() || !reading.present()) {
            return null;
        }
        if (!(BoundaryForMeasurement.of(sigs.value(), db.ask(new Inputs(module)).value(), spec)
                instanceof BoundaryForMeasurement.Derived(
                        Sig _, InputForMeasurement.Local(Hir.SpecBehavior _, InputDomain domain)))) {
            return null;
        }
        return readingOf(db, domain, reading.value());
    }

    /**
     * A row at which a statement {@code count} counts holds of one element and fails of another,
     * beside one value of everything else, and at which {@code behavior} answers, a run of it
     * going through one of {@code reaching} ({@link CountWitnesses}) — or nothing where none was
     * found, which is no finding that none exists.
     *
     * <p>Asked below any division of the behavior: of what it takes, the values the model names,
     * the classes the compile produced and a run on them, and of nothing a division reads. A
     * behavior that depends on another is run only with the dependency stood in for, which this
     * has no answer for, so nothing is found for one.
     *
     * @param reaching the places a run going through the comparison the witness is of is recorded
     *                 at: one of them a run of the witness has to be recorded at
     */
    public record WitnessOfACount(String name, String behavior,
                                  Quantity.HowMany count,
                                  Set<ConditionOutcomeSite> reaching)
            implements Key<CountWitnesses.Sought> {

        public WitnessOfACount {
            reaching = Set.copyOf(reaching);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<CountWitnesses.Sought> compute(Db db) {
            ASearchForARow search = ASearchForARow.of(db, name, behavior, reaching);
            return Answer.of(search == null ? CountWitnesses.Sought.NOTHING
                    : CountWitnesses.of(count, behavior, search.read(), search.named(),
                            search.taken(), search.building(), search.running()));
        }
    }

    /**
     * A row {@code behavior} answers on, a run of it going through one of {@code reaching}
     * ({@link ReachWitnesses}) — or nothing where none was found, which is no finding that none
     * exists. Asked as a count's witness is ({@link WitnessOfACount}), of a comparison a reading
     * did not show every value of what it relates to get to.
     *
     * @param reaching   the places a run going through the comparison is recorded at
     * @param conditions what a run to the comparison gets past: the rows are looked for among
     *                   those that meet them as well ({@link ReachWitnesses#of})
     */
    public record WitnessOfAReach(String name, String behavior,
                                  Set<ConditionOutcomeSite> reaching,
                                  List<TakenConstraint> conditions)
            implements Key<ReachWitnesses.Sought> {

        public WitnessOfAReach {
            reaching = Set.copyOf(reaching);
            conditions = List.copyOf(conditions);
        }

        /** A search that is told of no condition. */
        public WitnessOfAReach(String name, String behavior, Set<ConditionOutcomeSite> reaching) {
            this(name, behavior, reaching, List.of());
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<ReachWitnesses.Sought> compute(Db db) {
            ASearchForARow search = ASearchForARow.of(db, name, behavior, reaching);
            return Answer.of(search == null ? ReachWitnesses.Sought.NOTHING
                    : ReachWitnesses.of(search.read(), search.named(), search.taken(),
                            search.building(), search.running(), search.unread(), conditions));
        }
    }

    /**
     * What a search for a row of {@code behavior}'s inputs is made of ({@link RowSearch}): the
     * reading of the inputs, the values the model names at each parameter's type, what each row
     * written for the behavior took, the boundary that builds a value, and a run of a row that
     * says whether it went through one of the places a comparison is recorded at, and where it
     * stopped where it answered nothing.
     *
     * <p>Asked below any division of the behavior: of what it takes, the values the model names,
     * the classes the compile produced and a run on them, and of nothing a division reads. A
     * behavior that depends on another is run only with the dependency stood in for, which this
     * has no answer for, so there is no search for one.
     */
    private record ASearchForARow(InputReading read, List<List<FixtureTemplate>> named,
                                  List<List<ObservedValue>> taken, RowSearch.Building building,
                                  RowSearch.Running running, Set<String> unread) {

        /** The search for a row of {@code behavior} going through one of {@code reaching}, or
         *  null where the module did not build far enough to run one. */
        static ASearchForARow of(Db db, String name, String behavior,
                                 Set<ConditionOutcomeSite> reaching) {
            Prepared prepared = db.ask(new Shapes.Prepared(name, WITH_ITS_ROWS)).value();
            CheckSurface surface = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS)).value();
            Sig sig = db.ask(new Bodies.Signatures(name)).value() instanceof Map<String, Sig> all
                    ? all.get(behavior) : null;
            Hir.SpecBehavior spec = prepared == null ? null : prepared.behaviors().stream()
                    .filter(each -> each.name().equals(behavior))
                    .filter(Hir.SpecBehavior.class::isInstance).map(Hir.SpecBehavior.class::cast)
                    .findFirst().orElse(null);
            InputReading read = spec == null ? null : inputReadingOf(db, name, spec);
            FixturesAtTheBoundary building = constructing(db, name);
            RowTrials trials = trialling(db, name);
            // The places a run is recorded at, under the numbering the check issued.
            SiteNumbering numbering = numberingOf(db, name).orElse(null);
            // What the behavior requires: nothing where the module did not build far enough to
            // say, and a dependency stood in for is nothing this search has an answer for.
            RequiredDependencies requires = RequiredDependencies.of(db, name, behavior);
            if (surface == null || sig == null || read == null || building == null
                    || trials == null || numbering == null || requires == null
                    || !requires.none()) {
                return null;
            }
            // What the model names at each parameter's type. The search is one run of rows
            // composed, so the references it names are numbered within it.
            FixtureReferences references = new FixtureReferences(name, behavior);
            List<List<FixtureTemplate>> named = new ArrayList<>();
            for (int at = 0; at < sig.ins().size(); at++) {
                List<FixtureTemplate> here = new ArrayList<>();
                surface.typedFixtureValues().getOrDefault(sig.ins().get(at).type(), List.of())
                        .forEach(one -> here.add(FixtureTemplate.named(one, references.next())));
                named.add(here);
            }
            // And what each row written for the behavior took, as its run held it: a value is
            // written back from what was built, so what a row prints and what it builds are one.
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            RowReading rows = byTarget == null ? null : byTarget.get(behavior);
            List<List<ObservedValue>> taken = rows == null ? List.of()
                    : rows.rowsSeen().stream().map(RowOutcome::inputs)
                            .filter(inputs -> inputs.size() == sig.ins().size()).toList();
            RowTrials.OfBehavior applying = trials.forBehavior(behavior, sig);
            return new ASearchForARow(read, named, taken,
                    (at, fixture) -> building.build(sig.ins().get(at), fixture)
                            instanceof BoundaryValues.Built.Value(ObservedValue value)
                            ? Optional.of(value) : Optional.<ObservedValue>empty(),
                    inputs -> switch (applying.prepare(inputs.stream().map(FixtureTemplate::value)
                            .toList(), List.of())) {
                        case RowTrials.Preparing.Ready(var built) -> {
                            RowTrials.Ran ran = built.run();
                            yield switch (ran.answer()) {
                                case AnswerObservation.Answered _ -> new RowSearch.Run.Answered(
                                        ran.recorded() instanceof RunRecord.Recorded(var seen)
                                                && wentThrough(numbering.align(seen), reaching));
                                // A run that answered nothing is no witness, and where it
                                // stopped is said beside what it was tried for.
                                case AnswerObservation.NotAnswered _ -> new RowSearch.Run.Stopped(
                                        ran.stopped().map(stop -> whereItStopped(db, stop)));
                                case AnswerObservation.RanOut(var limit) ->
                                        new RowSearch.Run.RanOut(limit);
                            };
                        }
                        case RowTrials.Preparing.NothingApplies _ ->
                                new RowSearch.Run.Stopped(Optional.empty());
                        case RowTrials.Preparing.RanOut(var limit) ->
                                new RowSearch.Run.RanOut(limit);
                    },
                    unreadParametersOf(db, new ValueName.Behavior(name, behavior)));
        }

        /** Whether the run {@code seen} is had some place of {@code reaching} come out either
         *  way. */
        private static boolean wentThrough(AlignedObservation seen,
                                           Set<ConditionOutcomeSite> reaching) {
            return reaching.stream().anyMatch(at -> seen.saw(at, true) || seen.saw(at, false));
        }
    }

    /**
     * {@code input} read from {@code source}, as every measure of the behavior it is the input of
     * reads it.
     *
     * <p>Once for the revision ({@link AnInputRead}). The division of a behavior, its subject, the
     * meetings its body holds and the decisions it makes are questions apart, and each of them
     * reading the input for itself is every rule of every parameter read again to the same answers.
     */
    static InputReading readingOf(Db db, InputDomain input, RuleReadingSource source) {
        return db.readings().revision().settled(new AnInputRead(input, source));
    }

    /**
     * What {@code behavior} takes, as the rows written for it are walked, or null where its input
     * was not read.
     *
     * <p>Asked where a run is placed and never kept in an answer: what it is made of compares by
     * identity, so an answer holding it would be an answer no two computations agree about.
     */
    static BehaviorInputs inputsOf(Db db, String module, String behavior) {
        return inputsOf(db, db.ask(new Inputs(module)).value(),
                Shapes.ruleReading(db, module).value(), behavior);
    }

    /**
     * The same, for a caller placing the runs of every behavior of a module, which asks for the
     * module's inputs and reading source once rather than once per behavior.
     */
    static BehaviorInputs inputsOf(Db db, Map<String, InputDomain> read, RuleReadingSource source,
                                   String behavior) {
        InputDomain domain = read == null ? null : read.get(behavior);
        return domain == null || source == null ? null
                : BehaviorInputs.of(readingOf(db, domain, source));
    }

    /**
     * The rules {@code behavior}'s body states and the inputs its rows are walked by, or null where
     * either is missing.
     */
    static RunPlacement placementOf(Db db, Map<String, InputDomain> read,
                                    RuleReadingSource source, Map<String, RulesTaken> placed,
                                    String behavior) {
        RulesTaken rules = placed == null ? null : placed.get(behavior);
        BehaviorInputs inputs = rules == null ? null : inputsOf(db, read, source, behavior);
        return inputs == null ? null : new RunPlacement(rules, inputs);
    }

    /**
     * What each condition of {@code analysis} states, for a reader of the tree that runs to take in
     * where it passes one ({@link MeaningsOfABody}). Nothing where there is no analysis to read it
     * off, which is a body whose conditions a path takes in as it reads them.
     */
    static MeaningsOfABody meaningsOf(AnalysisBody analysis, InputDomain read,
                                      RuleReadingSource source, RuleReadingContext ruleReading) {
        if (analysis == null) {
            return MeaningsOfABody.NONE;
        }
        return WhatABodyStates.of(analysis, read, source, ruleReading.revision());
    }

    /**
     * The body of one behavior beside the bindings of its parameters ({@link CalledBody}): the tree
     * its analysis reads, the bindings its parameters arrive on in the order a call hands them, and
     * what it binds to the elements of what — each read in its own module, where the declarations it
     * names were written. For a reader of which parameters the body reads
     * ({@link #unreadParametersOf}); no reading of a call enters it.
     *
     * <p>Asked of the body as one behavior was checked and not as its module was: a module's check
     * judges what its bodies claim, which reads the conditions of a body calling this one, so an
     * answer asked of the module's would be asked while that module is being answered. Absent where
     * there is no body to read, no input it was read at, or a parameter its body does not bind.
     */
    public record BodyAtACall(ValueName.Behavior behavior) implements Key<CalledBody> {

        @Override
        public String module() {
            return behavior.module();
        }

        @Override
        public Answer<CalledBody> compute(Db db) {
            String module = behavior.module();
            Bodies.CheckedBody checked =
                    db.ask(new Bodies.CheckedBehavior(module, behavior.name())).value();
            Map<String, InputDomain> inputs = db.ask(new Inputs(module)).value();
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, module);
            InputDomain input = inputs == null ? null : inputs.get(behavior.name());
            if (checked == null || checked.analysis() == null || input == null
                    || !reading.present()) {
                return Answer.absent();
            }
            List<Core.Binder> parameters = new ArrayList<>();
            for (InputDomain.Parameter parameter : input.parameters()) {
                if (parameter.binding() == null) {
                    return Answer.absent();
                }
                parameters.add(new Core.Binder(parameter.name(), parameter.binding()));
            }
            AnalysisBody analysis = checked.analysis();
            return Answer.of(new CalledBody(analysis.core(), parameters,
                    ElementBindings.of(analysis, reading.value().newtypes())));
        }
    }

    /** What one behavior states about its answer, or nothing where it states none. A behavior
     *  declaring nothing is not in the map at all, which is what says it states nothing. */
    private static souther.compiler.check.StatedContract statedOf(
            Map<String, souther.compiler.check.StatedContract> declared, Hir.SpecBehavior spec) {
        return declared == null ? null : declared.get(spec.name());
    }


    /**
     * What the model's own rules say arrives at each place of each behavior of one module.
     *
     * <p>Asked once and here, for the reason every other reading of this is: what a position is
     * divided into, which lines are owed a row, which arms are owed one and what a body declares
     * about a case are projections of one universe of possible executions, and a derivation per
     * measure is a chance per measure to disagree.
     *
     * <p>What this adds to {@link Reachable} is the conditions on the way. That one holds a
     * comparison against what the declarations leave a position, which is the same answer wherever
     * in a body the comparison stands — so a guard whose departure the guards above it have already
     * ruled out came back as an arm still owed a row.
     *
     * <p>As the model has it, before any row ran. Every measure reads it as the rows corrected it
     * ({@link Arrived}): a proof a row went against is taken back there, and a measure reading this
     * directly would leave out what a run has already shown is there.
     */
    public record PathReached(String name)
            implements Key<Map<String, souther.compiler.check.PathReachability.Answers>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.check.PathReachability.Answers>> compute(Db db) {
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, name);
            if (!prepared.present() || !scope.present() || !reading.present()) {
                return Answer.absent();
            }
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!checked.present()) {
                // The bodies this would be about were not elaborated, so there is nothing here to
                // read them off. Answered rather than absent, the places nobody could look for read
                // as places the model does not have — a fact about this compile having stopped,
                // said in the words of a fact about the model.
                return Answer.absent();
            }
            // Which bodies this elaboration holds is not which bodies the model has. An image
            // holds the implementations that may be run, so a module of them all left out holds
            // none — and reading that as the model having no body is the same sentence the arm
            // above refuses to say. Asked per behavior below, where the declarations answer for it.
            Bodies.Implementations owns =
                    db.ask(new Bodies.RunnableImplementations(name)).value();
            if (owns == null || owns.owned().isEmpty()) {
                // The model gives no behavior here a body: there are no places to be about, and
                // that is what the model says. Which is why this stays a present answer and the one
                // above does not.
                return Answer.of(Ordered.map(Map.of()));
            }
            souther.compiler.coverage.CoverageSites.Plan plan = checked.value().plan();
            // Asked here and not above, because this is where one is needed: what a behavior's
            // boundary came to is asked of the signatures and the readings together, and the
            // answer above is about there being no places to ask it of. Asked at the way in, a
            // module whose signatures could not be worked out would stop saying the one thing this
            // already knows about it.
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            if (!sigs.present()) {
                return Answer.absent();
            }
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            Map<String, souther.compiler.check.PathReachability.Answers> out = new LinkedHashMap<>();
            // One world for every behavior of the module, since every walk below reads in it.
            RuleReadingContext ruleReading = RuleReadingContext.of(reading.value(),
                    db.ask(new Front.Reading()).value(), db.readings(), Front.dayOf(db));
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                // Left out of the answer where this build reads none of its body, as one it cannot
                // read is: nothing reads what is answered of it. One left for its author to change
                // on where its lines decide is not left out: that is asked of what arrives.
                if (!chosen(db, name, behavior.name())
                        || conditionsReadToAStop(db, name, behavior.name()).isPresent()) {
                    continue;
                }
                // A composition has no body of its own and so no places of its own, and a behavior
                // whose input this compilation could not read is one nothing here is measured
                // against. Both are read off the one classification rather than worked out again:
                // the other reader of this same walk skipped what it could not read while this one
                // measured it against an input with no positions, which is the two answering one
                // question in two places.
                if (!(BoundaryForMeasurement.of(sigs.value(), readInputs, behavior)
                        instanceof BoundaryForMeasurement.Derived(
                                Sig _, InputForMeasurement.Local(Hir.SpecBehavior spec,
                                        InputDomain read)))) {
                    continue;
                }
                // Read per behavior, and the two absences told apart where they are classified.
                // A body this image has none of is not a behavior the model gives none.
                BodyReading.Read both = bodyHeld(db, name, checked.value(), spec.name())
                        instanceof BodyReading.Read it ? it : null;
                Hir.FnDef fn = db.ask(new Bodies.SettledFn(name, spec.name())).value();
                if (both == null || fn == null) {
                    continue;
                }
                out.put(spec.name(), db.onOneBehavior(name, spec.name(),
                        () -> souther.compiler.check.PathReachability.of(
                        both.emitted(), SpecImplementation.align(spec, fn), plan,
                        readingOf(db, read, reading.value()),
                        ruleReading, meaningsOf(both.analysis(), read, reading.value(),
                                ruleReading),
                        checked.value().elementBindings()
                                .getOrDefault(spec.name(), ElementBindings.NONE),
                        ValueDefinitions.of(both.analysis(), Shapes.declarationNewtypes(db)),
                        both.analysis() == null ? DeparturesNoRunTakes.NONE
                                : both.analysis().departures())));
            }
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * The rules each of one module's bodies states, read off the body alone.
     *
     * <p>The half of {@link Decides} that no run is involved in. Its own key because two other
     * questions are asked of it — how a run is placed among the rules ({@link Placements}), and
     * what a search can stand in one ({@link DecisionSearch}) — and a reading made again at each
     * of them would be free to hold one body's rules beside another's answer about them.
     */
    public record DecisionReadings(String name)
            implements Key<Map<String, souther.compiler.partition.DecisionReading>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.partition.DecisionReading>> compute(Db db) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, name);
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!prepared.present() || !reading.present() || !sigs.present()
                    || !checked.present()) {
                return Answer.absent();
            }
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            Map<String, souther.compiler.partition.DecisionReading> out = new LinkedHashMap<>();
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                if (!readsTheBodyOf(db, name, behavior.name())) {
                    continue;
                }
                // A composition has no body of its own, and a behavior whose input this compilation
                // could not read is one whose conditions name no position. Both are read off the one
                // classification the other readers of this walk read.
                if (!(BoundaryForMeasurement.of(sigs.value(), readInputs, behavior)
                        instanceof BoundaryForMeasurement.Derived(
                                Sig _, InputForMeasurement.Local(Hir.SpecBehavior spec,
                                        InputDomain read)))) {
                    continue;
                }
                AnalysisBody analysis = checked.value().analysisBodies().get(spec.name());
                if (analysis == null) {
                    continue;
                }
                out.put(spec.name(), db.onOneBehavior(name, spec.name(),
                        () -> over(db, spec.name(), analysis, read, reading.value(),
                                souther.compiler.partition.CaseCandidates.NEARBY)));
            }
            return Answer.of(Ordered.map(out));
        }

        /**
         * The decision {@code analysis} states, read under {@code read}, with the ways to the
         * cases made for {@code candidates}.
         *
         * <p>The reading of the input is a parameter so that a search can read the same decision
         * under a reading closed over more places than the measurement's. What a measure counts
         * is read under {@link Inputs}, and nothing a search reads is kept in an answer. The rules
         * come out the same under either: what a reading of more places adds is ways to cases, and
         * {@code AWiderReadingOfADecisionKeepsItsRulesTest} holds the two to it.
         */
        static souther.compiler.partition.DecisionReading over(
                Db db, String behavior, AnalysisBody analysis, InputDomain read,
                RuleReadingSource source,
                souther.compiler.partition.CaseCandidates candidates) {
            return souther.compiler.partition.DecisionReading.of(behavior, analysis,
                    readingOf(db, read, source),
                    InputReads.ofParametersWhereCallsStand(read.parameterReads(),
                            read.declared(source),
                            ElementBindings.of(analysis, source.newtypes()),
                            read.dependencies()),
                    candidates);
        }
    }

    /**
     * The meetings each of one module's bodies holds, and how each of its arms is reached.
     *
     * <p>What has to be varied together, read off the body. A group is where two values each
     * settled by a decision are consumed into one, so what it asks for is a row that takes the way
     * to the meeting and settles each factor there; the product of every two positions, which is
     * what a measure with the body out of view has to assume, is neither of those.
     *
     * <p>Its own key because two questions are put to it. What the rows cover of the groups is one
     * ({@link Coverage}), and where a row for an arm is looked for is the other ({@link Filling}) —
     * and a walk made again at each of them would hold one body's meetings beside another's answer
     * about them, which is the parallel bookkeeping the rest of this account is written to have
     * none of.
     *
     * <p>A behavior whose body was not lowered, and one whose input this compilation could not
     * read, have no entry. There is no body to meet in, which is not a walk that found no meeting.
     */
    public record Meets(String name) implements Key<Map<String, CoverageRead.Read>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, CoverageRead.Read>> compute(Db db) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<RuleReadingSource> reading = Shapes.ruleReading(db, name);
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!prepared.present() || !reading.present() || !sigs.present()) {
                return Answer.absent();
            }
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            Map<String, CoverageRead.Read> out = new LinkedHashMap<>();
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                if (!readsTheBodyOf(db, name, behavior.name())) {
                    continue;
                }
                // Read off the one classification every other reader of this walk reads. A
                // composition has no body to meet in, and a behavior whose input could not be read
                // has no positions for a factor to be about.
                if (!(BoundaryForMeasurement.of(sigs.value(), readInputs, behavior)
                        instanceof BoundaryForMeasurement.Derived(
                                Sig _, InputForMeasurement.Local(Hir.SpecBehavior spec,
                                        InputDomain read)))) {
                    continue;
                }
                // The lowered bodies, which are the trees the plan numbers its arms in. The
                // analysis tree beside each holds the operations the language's own combinators
                // stand for, and a walk of that one would find meetings at nodes no arm of the plan
                // is in.
                out.put(spec.name(), db.onOneBehavior(name, spec.name(),
                        () -> CoverageRead.of(spec.name(),
                                checked.present() ? checked.value().run(spec.name())
                                        : RunBodies.NONE,
                                readingOf(db, read, reading.value()))));
            }
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * What one elaboration holds of one behavior's body, classified before anything reads it.
     *
     * <p>The one place the two absences are told apart. A tree and a {@code null} are two facts
     * under one shape, and a reader handed the second decides again — or stops deciding, and says
     * what the body states on the strength of not having looked. Answered here, what interprets a
     * body is handed which of the three it has.
     *
     * <p>The model's answer comes from the declarations and this elaboration's from what it holds,
     * and neither is a question about what a body says.
     */
    static BodyReading bodyReading(
            Db db, String module, Bodies.Elaborated checked, String behavior) {
        ToBeChangedFirst.Left left = leftToBeChanged(db, module, behavior);
        return left.figure().<BodyReading>map(BodyReading.ToBeChangedFirst::new)
                .orElseGet(() -> bodyHeld(db, module, checked, behavior));
    }

    /**
     * The same, of a body whether or not it is left for its author to change: what is told of a
     * body before it is measured, which is what it is left on, is read of this.
     */
    private static BodyReading bodyHeld(
            Db db, String module, Bodies.Elaborated checked, String behavior) {
        // A behavior this build measures none of has its body here and unread. The lines its
        // declarations and its clauses draw are still read, which is what a behavior that is
        // measured shares with it; what its own rules add is the measurement nobody asked for.
        if (!chosen(db, module, behavior) && givenABody(
                db.ask(new Bodies.Implementation(module)).value(), behavior)) {
            return new souther.compiler.partition.BodyReading.NotInElaboration();
        }
        if (checked != null && checked.behaviorBodies().containsKey(behavior)) {
            return new souther.compiler.partition.BodyReading.Read(
                    checked.behaviorBodies().get(behavior),
                    checked.analysisBodies().get(behavior));
        }
        return givenABody(db.ask(new Bodies.Implementation(module)).value(), behavior)
                ? new souther.compiler.partition.BodyReading.NotInElaboration()
                : new souther.compiler.partition.BodyReading.NoBody();
    }

    /** Whether the model gives this behavior a body of its own, read off the declarations. */
    private static boolean givenABody(BehaviorBodies implementations, String behavior) {
        return implementations != null && implementations.of(
                new ValueName.Behavior(implementations.module(), behavior)).hasBody();
    }

    /**
     * The combinations each of one module's bodies states, and which of them the rows made.
     *
     * <p>Beside {@link Decides} and not part of it. A rule is one way through the body and is about
     * every decision on that way; a combination is one meeting and is about the decisions that
     * settle a value there — so a body states as many rules as it has ways and as many combinations
     * as its meetings have choices, and neither count is a projection of the other.
     *
     * <p>Absent where the bodies were not read, for the reason the readings beside it are.
     */
    public record Interacts(String name) implements Key<Map<String, InteractionEvidence>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, InteractionEvidence>> compute(Db db) {
            Answer<Map<String, CoverageRead.Read>> met = db.ask(new Meets(name));
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!met.present()) {
                return Answer.absent();
            }
            // A module whose bodies were not elaborated is answered all the same, with nothing to
            // number. The reading above already says what such a module's behaviors meet — nothing,
            // there being no body to read — and that is an answer rather than an absence. Left
            // absent, it would say the meetings could not be read, and what reads this to choose a
            // criterion cannot tell a behavior whose decisions meet nowhere from one this compiler
            // never got far enough to ask about.
            Optional<SiteNumbering> numbering = checked.present()
                    ? Optional.of(SiteNumbering.of(checked.value().numberingIdentity()))
                    : Optional.empty();
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            int cells = db.ask(new Front.Adequacy()).value().measures().cellsPerGroup();
            // Where each behavior gets its body, which is the model's answer and the one reader of
            // the declarations. Whether this elaboration holds that body is the other question,
            // asked of the elaboration below.
            BehaviorBodies implementations = db.ask(new Bodies.Implementation(name)).value();
            Map<String, InteractionEvidence> out = new LinkedHashMap<>();
            met.value().forEach((behavior, read) -> {
                souther.compiler.partition.MeasuredInput subject = subjectOf(db, name, behavior);
                if (subject == null) {
                    return;
                }
                // A body the model gives this behavior and this elaboration has not got is a
                // reading nobody made, and no entry is what that is: what chooses a criterion reads
                // an absence here as one ({@code CombinationCriterion.of}). An entry made from it
                // says the decisions were read and meet nowhere, which is a statement about the
                // model — and the one a behavior held to the neighbouring technique is held to.
                //
                // Here and not where the meetings are read. That answer is what several readers ask
                // what a body's meetings are, and a behavior missing from it goes missing from all
                // of them; what has to be absent is the evidence a criterion is chosen from.
                if (givenABody(implementations, behavior)
                        && (!checked.present()
                                || !checked.value().behaviorBodies().containsKey(behavior))) {
                    return;
                }
                souther.compiler.partition.InteractionRequirements asked =
                        souther.compiler.partition.InteractionRequirements.of(behavior,
                                read.interactions(), read.unjoined(), subject.axes(), cells);
                out.put(behavior, whatTheRowsMade(behavior, asked,
                        RowReadings.readingFor(byTarget, behavior), numbering,
                        db.ask(new Unanswered(name, behavior)).value()));
            });
            return Answer.of(Ordered.map(out));
        }

        /**
         * What the rows of one behavior made of its combinations.
         *
         * <p>The same four states every measure of a run has, settled in the same order they are
         * for the rules of a decision: a build that does not instrument asks nothing, rows that ran
         * without an account answer nothing, and a behavior whose rows could not be read at all
         * leaves what they meet unknown — because the rows meeting them may be sitting in the
         * source nothing could evaluate.
         */
        private static InteractionEvidence whatTheRowsMade(String behavior,
                souther.compiler.partition.InteractionRequirements asked,
                RowReading observed, Optional<SiteNumbering> numbering,
                WhereNothingIsAnswered unanswered) {
            if (!observed.recordedArms()) {
                return new InteractionEvidence(asked,
                        new Measurement.NotMeasured<>(InteractionEvidence.NotAsked.NOT_ASKED),
                        unanswered);
            }
            if (observed.armsUnseen()) {
                return new InteractionEvidence(asked, new Measurement.FailedToMeasure<>(
                        InteractionEvidence.Unreadable.THE_ROWS_CARRY_NO_ACCOUNT,
                        observed.measured().weakening()), unanswered);
            }
            List<RowOutcome> rows = observed.rowsSeen();
            if (rows.isEmpty() && observed.someRowsUnseen()) {
                return new InteractionEvidence(asked, new Measurement.FailedToMeasure<>(
                        InteractionEvidence.Unreadable.NO_ROW_CAME_BACK,
                        observed.measured().weakening()), unanswered);
            }
            List<WitnessedRow> watched = new ArrayList<>();
            for (RowOutcome row : rows) {
                watched.add(WitnessedRow.of(row, numbering));
            }
            return InteractionEvidence.of(behavior, asked, watched, observed.measured().weakening(),
                    unanswered);
        }
    }

    /**
     * How a run of each body is placed among the rules its decision states.
     *
     * <p>One answer for the three readers of it: the coverage the account keeps, the search that
     * settles whether anything can stand in a rule, and the settlement table a proposal is weighed
     * in. Built from the rules and the emitted body, which is work proportional to both — asked
     * where each of them stood, one module paid for it three times over and the three were free to
     * place one run in three different rules.
     *
     * <p>A behavior whose body was not lowered has no entry. There is nothing to place a run
     * against, which is not a placement that found nothing.
     */
    public record Placements(String name)
            implements Key<Map<String, souther.compiler.partition.RulesTaken>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.partition.RulesTaken>> compute(Db db) {
            Answer<Map<String, souther.compiler.partition.DecisionReading>> read =
                    db.ask(new DecisionReadings(name));
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!read.present() || !checked.present()) {
                return Answer.absent();
            }
            CoverageSites.Plan plan = checked.value().plan();
            Map<String, souther.compiler.partition.RulesTaken> out = new LinkedHashMap<>();
            read.value().forEach((behavior, rules) -> {
                souther.compiler.core.Core emitted =
                        checked.value().behaviorBodies().get(behavior);
                if (emitted != null) {
                    out.put(behavior,
                            souther.compiler.partition.RulesTaken.of(rules, emitted, plan));
                }
            });
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * The decision each of one module's bodies states, as the rules of it.
     *
     * <p>Its own key beside {@link PathReached}. That one asks where a run can get to and answers
     * per place; this one asks what the body decides and answers per path, which is a different
     * grain — several paths lead to one place, and what tells them apart is the conditions they
     * consulted.
     *
     * <p>Of the body the analysis reads, which is the tree the language's own operations stand in.
     * A rule an author wrote through one of them is a rule of the model, and the emitted tree has
     * it expanded into what it does.
     *
     * <p><b>And which of the rules the rows took.</b> The account is a function of the body and the
     * rows together — what rules there are is read off the body alone, and what stands in one is a
     * row that took it — so the two are answered here rather than left to be put together by
     * whoever holds both.
     *
     * <p>Absent where the bodies were not elaborated, for the reason {@link PathReached} is: a
     * module the compile stopped in has no rules to be read, and an empty answer would say the
     * bodies state no decision.
     */
    public record Decides(String name) implements Key<Map<String, DecisionEvidence>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, DecisionEvidence>> compute(Db db) {
            Answer<Map<String, souther.compiler.partition.DecisionReading>> read =
                    db.ask(new DecisionReadings(name));
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!read.present() || !checked.present()) {
                return Answer.absent();
            }
            Optional<SiteNumbering> numbering =
                    Optional.of(SiteNumbering.of(checked.value().numberingIdentity()));
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            Map<String, souther.compiler.partition.RulesTaken> placed =
                    db.ask(new Placements(name)).value();
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            RuleReadingSource source = Shapes.ruleReading(db, name).value();
            Map<String, DecisionEvidence> out = new LinkedHashMap<>();
            read.value().forEach((behavior, rules) -> {
                // The positions the rules' ways are placed on, asked only where some part of the
                // body answers nothing: anywhere else there is nothing to place them against.
                WhereNothingIsAnswered unanswered = db.ask(new Unanswered(name, behavior)).value();
                souther.compiler.partition.MeasuredInput subject =
                        unanswered.regions().isEmpty() ? null : subjectOf(db, name, behavior);
                RunPlacement against = placementOf(db, readInputs, source, placed, behavior);
                RowReading observed = RowReadings.readingFor(byTarget, behavior);
                InputDomain domain = readInputs.get(behavior);
                CasesTheRowsTook cases = against == null || domain == null
                        ? CasesTheRowsTook.none()
                        : CasesTheRowsTook.of(rules, against.inputs(),
                                readingOf(db, domain, source).quantities());
                out.put(behavior, new DecisionEvidence(rules,
                        whatTheRowsTook(behavior, rules, against, observed, numbering, cases),
                        subject == null ? Map.of()
                                : DecisionEvidence.unansweredIn(rules, unanswered, subject.axes())));
            });
            return Answer.of(Ordered.map(out));
        }

        /**
         * Which rules the rows of one behavior took, or why none of them could be placed.
         *
         * <p>The gates in the order the work happens in, so what comes back is what stopped it
         * rather than whichever condition an expression happened to test first: a build that does
         * not instrument its rows records no place, and rows nobody wrote run nowhere.
         *
         * <p><b>Two nothings and they are not one.</b> A behavior nobody wrote a row for has its
         * rules uncovered and a build may be held to that; a behavior whose rows nothing came back
         * from has rules nothing was read about, and what they are owed is unknown. Asked of the
         * reading's own answer rather than of how many rows it happened to hand over, because that
         * hands back the same empty list for both — which is what let a rule a row may already take
         * be reported as one no row takes (issue #996).
         */
        private static Measure<DecisionEvidence.RowsPlaced> whatTheRowsTook(String behavior,
                souther.compiler.partition.DecisionReading rules,
                RunPlacement against,
                RowReading observed, Optional<SiteNumbering> numbering,
                CasesTheRowsTook cases) {
            if (!observed.recordedArms()) {
                return new Measurement.NotMeasured<>(DecisionEvidence.NotAsked.NOT_ASKED);
            }
            if (against == null) {
                // The rules of this behavior's body were read and the image the run was measured in
                // carries no body to put the rows against. What they take is unknown rather than
                // none, and reads identically without this.
                //
                // Said of the behavior, because that is what is missing: the reading beside this
                // one is of one behavior's body, and the module it is in may have every other body
                // it owns.
                return new Measurement.FailedToMeasure<>(
                        DecisionEvidence.Unreadable.THE_BODY_WAS_NOT_READ,
                        WeakeningSet.of(new Weakening.BodyNotInEvaluation(behavior)));
            }
            if (observed.armsUnseen()) {
                // The rows ran and carry no account of where they went, so nothing can be put
                // against a rule. Started and not finished, which says what it went without.
                return new Measurement.FailedToMeasure<>(
                        DecisionEvidence.Unreadable.THE_ROWS_CARRY_NO_ACCOUNT,
                        observed.measured().weakening());
            }
            List<RowOutcome> rows = observed.rowsSeen();
            // Nothing read is not the same as nothing written. Where a source could not be
            // evaluated at all, the rows taking these rules may be sitting in it, and calling the
            // rules uncovered would tell an author to write what is already there.
            if (rows.isEmpty() && observed.someRowsUnseen()) {
                return new Measurement.FailedToMeasure<>(
                        DecisionEvidence.Unreadable.NO_ROW_CAME_BACK,
                        observed.measured().weakening());
            }
            // One entry per row, whether or not anything watched it. Taking only the accounts would
            // leave a row nothing watched out of every number the reading answers with, which is a
            // reading that went without something and does not say so.
            List<WitnessedRow> watched = new ArrayList<>();
            for (RowOutcome row : rows) {
                watched.add(WitnessedRow.of(row, numbering));
            }
            return DecisionEvidence.of(rules.behavior(), against, rules.rules(), watched,
                    observed.measured().weakening(), cases);
        }
    }

    /**
     * The branches of one module that the model's own rules make dead.
     *
     * <p>The other half of the proof {@link PathReached} makes. One reading, two readers, and they
     * are not the same reader: taking an obligation away leaves an author with less to do, and
     * saying a branch is dead tells them something is wrong. What keeps them apart is that both act
     * on {@link Reachability.Unreachable} and neither acts on anything else — an unsettled place
     * keeps its rows and is said nothing about.
     *
     * <p>Not gated on what the build asked to measure. A dead branch is a defect in the model and
     * not a gap in its rows, so it is said whether or not anybody asked for a coverage report.
     */
    public record DeadBranches(String name) implements Key<Boolean> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Boolean> compute(Db db) {
            // What arrives once the rows have run, which is what every other consumer reads. A row
            // that went through an arm this reading had proven nothing reaches settles it: what
            // happened happened, the proof was wrong rather than the row, and warning about it
            // would be a false report about a model the rows have already shown is fine.
            // A proof is all a run can take back, so where none is made the rows are not read, nor
            // the places below gone through: nothing proven unreachable anywhere is nothing to
            // say, which is most modules.
            Answer<Map<String, PathReachability.Answers>> proven = db.ask(new PathReached(name));
            if (!proven.present()) {
                return Answer.absent();
            }
            if (proven.value().values().stream()
                    .allMatch(PathReachability.Answers::provesNothingUnreached)) {
                return Answer.of(true, List.of());
            }
            Answer<Map<String, souther.compiler.check.PathReachability.Answers.AsRun>> arrives =
                    db.ask(new Arrived(name));
            if (!arrives.present()) {
                return Answer.absent();
            }
            // By the arm the source wrote, and dead only where every place it stands is. A helper
            // is spliced in once per call, and what a call hands it can leave one of its arms
            // unreachable there while another call takes that arm: the arm is the author's, and
            // telling them to take it out because one call never goes there is telling them to
            // take out what another call needs. Said once however many calls left it dead.
            // Every place each arm stands is the plan's, in every behavior the module declares:
            // what the reading found about some of them is not a list of all of them, and a place
            // it said nothing about is not dead. A behavior the reading holds no answer for — one
            // this build does not measure, one whose input it could not read — proves nothing of
            // the arms it stands them in.
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            CheckSurface declared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS)).value();
            if (!checked.present() || declared == null) {
                return Answer.absent();
            }
            CoverageSites.Plan plan = checked.value().plan();
            Map<CoverageSites.AsWritten, Dead> dead = new LinkedHashMap<>();
            Set<CoverageSites.AsWritten> taken = new HashSet<>();
            Map<CoverageSites.AsWritten, SourceOutcome.Arm> outcomes = new LinkedHashMap<>();
            for (Hir.BehaviorDef behavior : declared.behaviors()) {
                PathReachability.Answers.AsRun asRun =
                        arrives.value().getOrDefault(behavior.name(), NOTHING_PROVEN);
                for (CoverageSites.ArmSite site : plan.arms(behavior.name())) {
                    ControlPlace.Arm arm = site.place();
                    // Only the forks this module's own source wrote. A call into another module
                    // splices that module's forks in here, and an argument this call site hands
                    // them can leave one of their arms unreachable — which is true, and is a fact
                    // about the call rather than a defect in either module. The author cannot take
                    // that branch out; it is not theirs.
                    // An arm a run could have been recorded in. An arm that answers nothing — the
                    // `unreachable` an author writes at a case the rules refuse — is not one: it
                    // is the author saying what this reading proves, and telling them to take it
                    // out is telling them off for being right. The denominator counts the probed
                    // arms, and this reports the probed arms.
                    if (!arm.isMeasured() || !arm.writtenBy(name)) {
                        continue;
                    }
                    CoverageSites.AsWritten written =
                            new CoverageSites.AsWritten(arm.origin(), arm.part());
                    outcomes.put(written, site.outcome());
                    if (asRun.answers().found().get(arm)
                            instanceof Reachability.Unreachable unreachable) {
                        dead.merge(written, new Dead(arm, site.outcome(),
                                Optional.of(unreachable.proof()),
                                unreachable.saidAbove()), Dead::alongside);
                    } else {
                        taken.add(written);
                    }
                }
            }
            taken.forEach(dead::remove);
            // An arm inside one nothing enters at every place it stands is said with that arm,
            // which is the one an author takes out.
            List<Dead> found = new ArrayList<>(dead.values().stream()
                    .filter(each -> !each.saidAbove()).toList());
            // In the order an author reads them. The walk numbers an inner fork while it is inside
            // the arm that holds it, so what order it finds them in is a fact about the traversal;
            // where a warning sits in the output should be a fact about the source.
            found.sort(java.util.Comparator.comparing((Dead each) -> at(db, each.arm()),
                    SourcePos.IN_WRITTEN_ORDER));
            List<Report> reports = new ArrayList<>();
            for (Dead each : found) {
                reports.add(warning(db, name, each.arm(),
                        whatToDo(each, dead.keySet(), outcomes), each.proof()));
            }
            return Answer.of(true, reports);
        }

        /** What is done about a dead branch, which turns on what else of its fork is dead. */
        private enum WhatToDo {
            /** Take the branch out, or let something reach it. */
            TAKE_IT_OUT,
            /** No departure of the attempt is taken: build the value outright. */
            BUILD_THE_VALUE,
            /** Another departure is taken, and this one stays for its clause. */
            ANSWER_WITH_UNREACHABLE,
            /** The attempt never builds the value: answer what it departs with. */
            ANSWER_THE_DEPARTURE
        }

        /**
         * What to do about {@code each}, by which arms of its fork are dead: {@code dead}, by the
         * arm the source wrote, among the arms written {@code outcomes} holds.
         *
         * <p>An attempt's departures are answered together. Each answers its clause, and a named
         * clause has to have one, so a departure nothing takes is taken out by building the value
         * outright only where no departure is taken; where another is, it stays and says it is
         * reached by nothing. And where every arm of the attempt is dead, nothing reaches the
         * attempt, which is taken out as any other branch is.
         */
        private static WhatToDo whatToDo(Dead each, Set<CoverageSites.AsWritten> dead,
                                         Map<CoverageSites.AsWritten, SourceOutcome.Arm> outcomes) {
            boolean departure = each.outcome() instanceof SourceOutcome.Failed(
                    SourceOutcome.FailedBy.Construction _);
            boolean built = each.outcome() instanceof SourceOutcome.Held(
                    SourceOutcome.HeldBy.Construction _);
            if (!departure && !built) {
                return WhatToDo.TAKE_IT_OUT;
            }
            boolean buildingDead = false;
            boolean everyDepartureDead = true;
            for (Map.Entry<CoverageSites.AsWritten, SourceOutcome.Arm> arm : outcomes.entrySet()) {
                if (!arm.getKey().origin().equals(each.arm().origin())) {
                    continue;
                }
                boolean isDead = dead.contains(arm.getKey());
                if (arm.getValue() instanceof SourceOutcome.Held _) {
                    buildingDead = isDead;
                } else {
                    everyDepartureDead &= isDead;
                }
            }
            if (buildingDead && everyDepartureDead) {
                return WhatToDo.TAKE_IT_OUT;
            }
            if (built) {
                return WhatToDo.ANSWER_THE_DEPARTURE;
            }
            return everyDepartureDead ? WhatToDo.BUILD_THE_VALUE : WhatToDo.ANSWER_WITH_UNREACHABLE;
        }

        /**
         * One dead branch as the warning a build reads.
         *
         * <p><b>The one place a proof is taken apart.</b> The switch is exhaustive with no default,
         * so a proof added to the reading stops here and is given words, rather than falling into a
         * sentence written for something else. Everything that decides anything reads the three
         * answers and never this.
         */
        private static Report warning(
                Db db, String module, ControlPlace.Arm arm, WhatToDo whatToDo,
                Optional<souther.compiler.reach.Proof> proof) {
            souther.compiler.diag.Diagnostic.Builder said =
                    Warnings.pointedAt(Sites.placeOf(db, arm.anchor()))
                            .say(new DeadBranchMessage.NothingReachesThisBranch());
            souther.compiler.diag.Diagnostic.Builder told =
                    proof.map(new DeadBranchProofWords(db, module, said)::of).orElse(said);
            return Report.of((switch (whatToDo) {
                case TAKE_IT_OUT -> told.hint(new DeadBranchMessage.TakeItOutOrLetSomethingReachIt());
                case BUILD_THE_VALUE ->
                        told.hint(new DeadBranchMessage.BuildTheValueRatherThanAttemptIt());
                case ANSWER_WITH_UNREACHABLE ->
                        told.hint(new DeadBranchMessage.AnswerTheDepartureWithUnreachable());
                case ANSWER_THE_DEPARTURE ->
                        told.hint(new DeadBranchMessage.AnswerTheDepartureRatherThanAttemptIt());
            }).build());
        }

        /**
         * The one place a proof is turned into words.
         *
         * <p>Named rather than written where it is used, so that what may ask a proof what it says
         * is one class and can be held to being one: the check that fixes this reads the compiled
         * calls, and a class with a name is what it can name.
         *
         * <p>It says a word for every arm or does not compile. A proof's arms are not types this
         * package can name, so there is no switch to fall through and no default to write.
         */
        private record DeadBranchProofWords(Db db, String module,
                                           souther.compiler.diag.Diagnostic.Builder said)
                implements souther.compiler.reach.Proof.Words<
                        souther.compiler.diag.Diagnostic.Builder> {

            /** What {@code proof} says, in these words. */
            souther.compiler.diag.Diagnostic.Builder of(souther.compiler.reach.Proof proof) {
                return proof.said(this);
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder conditionsThatCannotAllHold(
                    List<souther.compiler.reach.PathDecision> decisions) {
                return marked(said.hint(
                        new DeadBranchMessage.TheConditionsOnTheWayHereCannotAllHold()), decisions);
            }

            /**
             * {@code out} with each of {@code decisions} marked where it is written, saying which
             * way the way here needs it to go, and then each call that made the copy it was
             * decided in.
             *
             * <p>A place inside a helper is one place for every call of the helper, and what tells
             * the decisions made there apart is the call each copy was made at. A call nothing
             * places is not marked: it was not written where this compilation can show it, and the
             * decision's own mark still is.
             */
            private Diagnostic.Builder marked(Diagnostic.Builder out,
                                              List<PathDecision> decisions) {
                for (PathDecision each : decisions) {
                    out = markedInItsCopy(out, each.at(), each.lineage(), each.said(
                            new DeadBranchMessage.ThisOneHoldsOnTheWayHere(),
                            new DeadBranchMessage.ThisOneFailsOnTheWayHere(),
                            new DeadBranchMessage.ThisArmIsTakenOnTheWayHere(),
                            new DeadBranchMessage.ThisHasToAnswerOnTheWayHere()));
                }
                return out;
            }

            /**
             * {@code out} with {@code at} marked as {@code said}, and then each call that made the
             * copy {@code lineage} names.
             *
             * <p>The one way a place of a proof is marked: a proof names evaluations, and a place
             * alone is not one that stands in a helper.
             */
            private <M extends DeadBranchMessage & Supporting> Diagnostic.Builder markedInItsCopy(
                    Diagnostic.Builder out, SourcePos at, OccurrenceLineage lineage, M said) {
                out = out.secondary(Region.point(at), said);
                for (StepOfACopy step : StepOfACopy.of(lineage)) {
                    out = calledAt(out, step);
                }
                return out;
            }

            /** {@code out} with the call that made {@code step} marked, where there is one to mark. */
            private Diagnostic.Builder calledAt(Diagnostic.Builder out, StepOfACopy step) {
                DeadBranchMessage.ThisCallMadeTheCopyTheProofIsAbout said =
                        new DeadBranchMessage.ThisCallMadeTheCopyTheProofIsAbout(
                                Sites.calledIn(step, module));
                Answer<Citation> call = Sites.whereMade(db, step);
                if (!call.present()) {
                    return out;
                }
                return switch (call.value()) {
                    case Citation.Written w -> out.secondary(Region.point(w.at()), said);
                    case Citation.Reached r -> out.secondary(Region.point(r.at()), said);
                    case Citation.OutOfSight gone -> out.secondaryOutOfSight(gone.provenance(), said);
                    case Citation.Unplaced _, Citation.UnplacedElsewhere _ -> out;
                };
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder outsideInputDomain(
                    TermPath position,
                    souther.compiler.numeric.NumericDomain.Bounds admits, ValuesNamed named,
                    souther.compiler.reach.PathDecision departure) {
                return said.hint(new DeadBranchMessage.ThePositionStopsShortOfIt(
                        position.toString(), named != null ? shown(named) : shown(admits)));
            }

            /**
             * The values the rules name or refuse, which say more than the range they run between:
             * a branch written between two values named is inside the range, and one written at a
             * value refused is inside a range with no end.
             */
            private static Localizable shown(ValuesNamed named) {
                return switch (named) {
                    case ValuesNamed.Held held ->
                            Localizable.of("values.one.of", listed(held.values()));
                    case ValuesNamed.Refused refused ->
                            Localizable.of("values.any.but", listed(refused.values()));
                };
            }

            private static String listed(Set<Value> values) {
                return values.stream().map(Value::spelled)
                        .collect(java.util.stream.Collectors.joining(", "));
            }

            /**
             * What a position's values come to, as an author reads them.
             *
             * <p>In the shape a generated row's name is written in, so that the sentence about a
             * branch and the row a report offers beside it say a range the same way. An end nothing
             * bounds is left out rather than written as an infinity nobody typed.
             */
            private static Localizable shown(souther.compiler.numeric.NumericDomain.Bounds admits) {
                String low = admits.min() == null ? null
                        : admits.min().at() + (admits.min().inclusive() ? " <= " : " < ");
                String high = admits.max() == null ? null
                        : (admits.max().inclusive() ? " <= " : " < ") + admits.max().at();
                return low == null && high == null ? Localizable.of("values.any.number")
                        : Localizable.of("values.range",
                                (low == null ? "x" : low + "x") + (high == null ? "" : high));
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder everyCaseRefused(
                    String position, List<souther.compiler.types.TypeSymbol> cases) {
                return said.hint(new DeadBranchMessage.EveryCaseItIsWrittenForIsRefused(
                        position,
                        cases.stream().map(souther.compiler.types.TypeSymbol::name)
                                .collect(java.util.stream.Collectors.joining(", "))));
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder noCaseTheValueCanBeIsTaken(
                    List<souther.compiler.types.TypeSymbol> canBe,
                    List<souther.compiler.types.TypeSymbol> cases) {
                return said.hint(new DeadBranchMessage.TheValueMatchedOnIsNeverItsCase(
                        canBe.stream().map(souther.compiler.types.TypeSymbol::name)
                                .collect(java.util.stream.Collectors.joining(", ")),
                        cases.stream().map(souther.compiler.types.TypeSymbol::name)
                                .collect(java.util.stream.Collectors.joining(", "))));
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder theDeclarationHoldsNoneOf(
                    String position, List<TypeSymbol> declared, List<TypeSymbol> cases) {
                return said.hint(new DeadBranchMessage.ItsDeclarationHoldsNoneOfTheCases(
                        position, named(declared), named(cases)));
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder theDeclarationHoldsNothingElse(
                    String position, List<TypeSymbol> declared, List<TypeSymbol> cases) {
                return said.hint(new DeadBranchMessage.ItsDeclarationHoldsNothingTheArmsBeforeLeave(
                        position, named(declared), named(cases)));
            }

            @Override
            public Diagnostic.Builder itsClosureIsAppliedToNothing(List<String> containers,
                                                                   List<PathDecision> decisions) {
                return marked(said.hint(new DeadBranchMessage.ItsClosureIsAppliedToNothing(
                        containers.stream().map(each -> "`" + each + "`")
                                .collect(Collectors.joining(", ")))), decisions);
            }

            @Override
            public Diagnostic.Builder noRunGetsPastOneOfItsApplications(SourcePos call,
                                                                        OccurrenceLineage lineage,
                                                                        int element,
                    souther.compiler.reach.Proof inner) {
                return new DeadBranchProofWords(db, module, markedInItsCopy(
                        said.hint(new DeadBranchMessage.NoRunGetsPastOneOfItsApplications(element)),
                        call, lineage, new DeadBranchMessage.ThisAppliesAFunctionToEveryElement()))
                        .of(inner);
            }

            @Override
            public souther.compiler.diag.Diagnostic.Builder everyWayInIsRuledOut(
                    List<souther.compiler.reach.Proof> each) {
                souther.compiler.diag.Diagnostic.Builder out =
                        said.hint(new DeadBranchMessage.EveryWayInIsRuledOut());
                for (souther.compiler.reach.Proof way : each) {
                    out = new DeadBranchProofWords(db, module, out).of(way);
                }
                return out;
            }

            /** {@code cases} as an author reads them, in the order given. */
            private static String named(List<TypeSymbol> cases) {
                return String.join(", ", cases.stream().map(TypeSymbol::name).toList());
            }
        }

        /**
         * One dead branch and how it was shown, before either is turned into words.
         *
         * <p>The branch is the arm the source wrote, and it stands at every place a helper holding
         * it was spliced in. What is said about it has to hold at all of them, so the proof is the
         * one every place was shown dead by, and empty where two places were shown dead for
         * different reasons: each of those is true where it was found and false of the arm.
         */
        private record Dead(ControlPlace.Arm arm, SourceOutcome.Arm outcome,
                            Optional<souther.compiler.reach.Proof> proof, boolean saidAbove) {

            /** The same arm, also dead at another place: said above only where it is at both. */
            Dead alongside(Dead other) {
                boolean above = saidAbove && other.saidAbove;
                return proof.equals(other.proof) ? new Dead(arm, outcome, proof, above)
                        : new Dead(arm, outcome, Optional.empty(), above);
            }
        }

        /** Where a report about an arm points, read the way {@link Warnings#pointedAt} reads it. */
        private static souther.compiler.diag.SourcePos at(
                Db db, ControlPlace.Arm arm) {
            return switch (Sites.placeOf(db, arm.anchor())) {
                case Citation.Written written -> written.at();
                case Citation.Unplaced unplaced -> unplaced.at();
                case Citation.Reached reached -> reached.at();
                case Citation.UnplacedElsewhere out -> out.at();
                // Nowhere to point, so nothing to order it by. First, and the same first every run.
                case Citation.OutOfSight _ -> new souther.compiler.diag.SourcePos(0, 0);
            };
        }

    }


    /**
     * What arrives at each construct a line is drawn at, of every behavior of one module, once the
     * rows have run ({@link PathReachability.Arrivals}).
     *
     * <p>Its own answer because the division of a body reads this and nothing else of the reading,
     * and {@link Arrived} changes whenever the rows go somewhere new: a place a row went through is
     * answered with the run that went there. Read off that, every division of the module was made
     * again for a row that lit another arm, over arrivals that had not moved. This changes only
     * where a row came to a construct proven to be arrived at by nothing.
     */
    public record ArrivedAtLines(String name)
            implements Key<Map<String, PathReachability.Arrivals>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, PathReachability.Arrivals>> compute(Db db) {
            Answer<Map<String, PathReachability.Answers.AsRun>> arrived = db.ask(new Arrived(name));
            if (!arrived.present()) {
                return Answer.absent();
            }
            Map<String, PathReachability.Arrivals> out = new LinkedHashMap<>();
            arrived.value().forEach((behavior, run) -> out.put(behavior, run.answers().arrivals()));
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * The effective reachability of every behavior of one module.
     *
     * <p>Derived once and read by both of the measures that exclude by it. Asked separately they
     * would disagree exactly where it matters most: an arm put back into the branch measure by a row
     * that reached it would still be taken out of the signature's, and the case behind it would stay
     * unowed over a proof already known to be wrong.
     */
    public record Arrived(String name)
            implements Key<Map<String, souther.compiler.check.PathReachability.Answers.AsRun>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.check.PathReachability.Answers.AsRun>>
                compute(Db db) {
            Answer<Map<String, souther.compiler.check.PathReachability.Answers>> proven =
                    db.ask(new PathReached(name));
            if (!proven.present()) {
                return Answer.absent();
            }
            // The numbering the recordings below are read under, which is this module's own — and
            // none where its bodies were not read, in which case there is nothing to read them as.
            Optional<SiteNumbering> numbering = numberingOf(db, name);
            return Answer.of(Ordered.map(readAsRun(proven.value(),
                    db.ask(new RowReadings(name)).value().values(), numbering)));
        }

        /**
         * Every behavior's proofs, taken back where a row of {@code readings} went against them.
         *
         * <p>Every row that went there, whether or not it states what the behavior answers. What a
         * proof about reach is disproved by is a run arriving, and a row whose answer is owed
         * arrives the same way any other does — so the two are one set here, where the arm account
         * keeps them apart. The questions are different: whether anything can get here is about
         * the machine, and whether anything says what it answers is about the rows.
         *
         * <p>Handed the readings and not what the rows did, so that everything from a row to the
         * proof it takes back is this method's: the run is read off the row here, and what it did
         * is gathered once from the runs ({@link ReachEvidence#ofRuns}).
         */
        static Map<String, souther.compiler.check.PathReachability.Answers.AsRun> readAsRun(
                Map<String, souther.compiler.check.PathReachability.Answers> proven,
                Collection<RowReading> readings, Optional<SiteNumbering> numbering) {
            Stream<AlignedObservation> runs = readings.stream()
                    .flatMap(each -> each.rowsSeen().stream())
                    .map(row -> ObservedInputs.of(row, numbering).watched())
                    .flatMap(watched -> watched instanceof Generator.Watched.Ran(var account)
                            ? Stream.of(account) : Stream.empty());
            ReachEvidence evidence = ReachEvidence.ofRuns(runs);
            Map<String, souther.compiler.check.PathReachability.Answers.AsRun> out =
                    new LinkedHashMap<>();
            proven.forEach((behavior, answers) -> out.put(behavior, answers.asRunWith(evidence)));
            return out;
        }
    }

    /**
     * How far the reading of each behavior's rows got, and what it read.
     *
     * <p>An answer of its own because it is one, and because more than one thing reads it. Every
     * measure counted over the rows reads it; so does the document, which prints how many rows a
     * behavior has and how many of them are waiting. The document used to walk the sources itself
     * and build the same thing a second time — the same loop over {@code Output.Examples}, the same
     * gathering of what stopped each one — so which rows a behavior had and what its measures were
     * counted over were two readings that happened to agree (issue #996).
     *
     * <p>Total over the module's behaviors, and answers for every one of them whether or not
     * anything was seen: a behavior with no row at all is the case a reading nobody could finish
     * matters most for. What the level asked for is answered here as well — a build that does not
     * read rows gets a reading that says so, rather than every caller writing that gate again.
     */
    public record RowReadings(String name) implements Key<Map<String, RowReading>> {

        /**
         * The reading for one behavior of a module this answered for.
         *
         * <p>Total over the behaviors it is asked about, so a key that is not there is this map's
         * contract broken rather than a state a caller reads something into. Both readings a caller
         * could invent are answers this already gives — {@code NOT_ASKED} is the level saying it
         * reads no rows and {@code NONE} is a reading that finished and found none — so a caller
         * choosing between them from a missing key is deciding what the producer answered by
         * looking at what it did not say (issue #996).
         *
         * @throws IllegalStateException where {@code answered} omits {@code behavior}
         */
        public static RowReading readingFor(Map<String, RowReading> answered, String behavior) {
            RowReading there = answered.get(behavior);
            if (there == null) {
                throw new IllegalStateException("the rows of `" + behavior
                        + "` were not answered for; the reading answers for " + answered.keySet());
            }
            return there;
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, RowReading>> compute(Db db) {
            // Whether anything is asked of the rows at all, which is what this compilation observes
            // of them and not what its report says. A caller that needs to know which rows are
            // already written asks for them to be read, and a build writing no report about them
            // still answers it.
            if (!observationAsked(db).readsRows()) {
                Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
                if (!prepared.present()) {
                    return Answer.absent();
                }
                Map<String, RowReading> none = new LinkedHashMap<>();
                for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                    none.put(behavior.name(), RowReading.NOT_ASKED);
                }
                return Answer.of(Ordered.map(none));
            }
            // Not copied into an ordered map. What `rowsOf` answers with reads a behavior nothing
            // named as whatever stopped every source, and a copy taken of its entries would answer
            // for the names it holds and drop that.
            return Answer.of(rowsOf(db, name));
        }
    }

    /**
     * The signature evidence for every behavior of one module.
     *
     * <p>A module's question, not a source's, although the rows are evaluated per source. A behavior's
     * rows are written across the module's own file and any number of attached {@code examples for}
     * files, so asking this of one source at a time would report the cases the other files cover as
     * uncovered. The per-source answers are read for their values and united here; no row is run twice.
     */
    public record Witnesses(String name) implements Key<Map<String, SignatureEvidence>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, SignatureEvidence>> compute(Db db) {
            // The assembly. A measure says what it could and could not establish, so a module one
            // of whose declarations did not come out is one it has something to say about — while
            // the readings it reads are derived only where the module did come out, and say so.
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            if (!prepared.present() || !scope.present() || !sigs.present()) {
                return Answer.absent();
            }
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            // What each body can answer with, so that a case only an unreachable arm produces is not
            // counted. Read from the same reachability the arms are counted by.
            souther.compiler.query.Bodies.Elaborated checkedBodies =
                    db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
            Map<String, souther.compiler.core.Core> producing =
                    checkedBodies == null ? Map.of() : checkedBodies.behaviorBodies();
            souther.compiler.coverage.CoverageSites.Plan producingPlan =
                    checkedBodies == null
                            ? souther.compiler.coverage.CoverageSites.Plan.NONE
                            : checkedBodies.plan();
            Map<String, souther.compiler.check.PathReachability.Answers.AsRun> reachableArms = db.ask(new Arrived(name)).value();
            return answerEveryBehavior(prepared.value(), behavior ->
                    // What this measure works from, or the fact that it has none. A behavior left
                    // out of this map reads as a measure nobody asked for, and a measure nobody
                    // asked for goes without nothing — so a behavior nothing could be established
                    // about would be held to nothing at all, and say nothing about it.
                    switch (BoundaryForMeasurement.of(sigs.value(), readInputs, behavior)) {
                        case BoundaryForMeasurement.NotDerived why ->
                                SignatureEvidence.notMeasurable(behavior, why);
                        case BoundaryForMeasurement.Derived(Sig sig, InputForMeasurement input) ->
                                evidenceOf(behavior.name(), sig,
                                        Shapes.sumCases(db),
                                        Shapes.declarationKinds(db), Shapes.newtypeInners(db),
                                        RowReadings.readingFor(byTarget, behavior.name()),
                                        InputPositions.of(input),
                                        InputCaseExclusions.of(input),
                                        producing.get(behavior.name()), producingPlan,
                                        reachableArms == null ? NOTHING_PROVEN
                                                : reachableArms.getOrDefault(behavior.name(),
                                                        NOTHING_PROVEN));
                    });
        }

    }

    /**
     * What every behavior of one module reaches of the distinctions its model draws.
     *
     * <p>A module's question for the same reason the witnesses are: a behavior's rows are written
     * across its own source and any attached files, and a class covered in one of them is covered.
     */
    public record Coverage(String name) implements Key<Map<String, PartitionEvidence>> {

        @Override
        public String module() {
            return name;
        }

        /**
         * The measures of every behavior this module divides.
         *
         * <p>Some of what it asks for is asked and not read. {@code Db.ask} records the read, so a
         * query whose answer nobody looks at is still an edge: this measure is recomputed when
         * that query's answer moves. Dropping the call would drop the edge, which is a change to
         * when this is recomputed and not a tidy-up, so the asks stay until somebody says which of
         * the two each edge is — a dependency this measure has, or one a rewrite left behind.
         * Written as a call and not a binding, so that what is wanted is on the page.
         */
        @Override
        public Answer<Map<String, PartitionEvidence>> compute(Db db) {
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            if (!prepared.present() || !scope.present() || !sigs.present()) {
                return Answer.absent();
            }
            db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            // What the guards above each place leave, asked once for the module and read by
            // every measure below — the same reason the reading of the input is.
            db.ask(new Arrived(name));
            // What every line this module's rules drew came to, asked once and read here. Measuring a
            // line takes building values, which is not this measure's work and not work to do twice.
            // What each behavior states about its answer, read into the representation the analysis
            // holds it in. A comparison written there draws a line as a `guard`'s does.
            db.ask(new Bodies.StatedContracts(name));

            Map<String, Measure<List<BorderAssessment>>> lines =
                    db.ask(new BoundaryReadings(name, linesAskedOf(db))).value();
            if (lines == null) {
                return Answer.absent();
            }
            // Whether there is a subject first, and what could be read of it second. The two
            // questions are asked in that order because a measure that does not apply is owed no
            // input: a composition is measured at its stages whether or not its own signature
            // worked out, and answering "the boundary was not derived" for one would be this
            // measure reporting a prerequisite it never had. Which is a question about the model —
            // the declaration says what it is — and not about what this compilation produced,
            // which is the only thing asked below.
            return answerEveryBehavior(prepared.value(), behavior -> {
                if (!(behavior instanceof Hir.SpecBehavior spec)) {
                    return PartitionEvidence.NONE;   // measured at its stages, not here
                }
                return switch (BoundaryForMeasurement.of(sigs.value(), readInputs, spec)) {
                    case BoundaryForMeasurement.NotDerived why ->
                            PartitionEvidence.notMeasurable(why, spec.name());
                    case BoundaryForMeasurement.Derived(Sig _, InputForMeasurement _) ->
                            measured(db, name, spec, byTarget, lines.get(spec.name()));
                };
            });
        }

        /** What one behavior whose boundary was worked out reaches of what its model divides it
         *  into. */
        private PartitionEvidence measured(Db db, String name, Hir.SpecBehavior spec,
                                           Map<String, RowReading> byTarget,
                                           Measure<List<BorderAssessment>> lines) {
            // A behavior whose signature and input were both read is one the model divides
            // somewhere or nowhere, and either is an answer. A declaration that did not come out
            // leaves the input unread, which is said above rather than here.
            souther.compiler.partition.Partitions.Partitioning divided =
                    db.ask(new Divided(name, spec.name())).value();
            if (divided == null) {
                throw new IllegalStateException("`" + spec.name() + "` has a signature and a"
                        + " reading of its input, and no reading of what the model divides it"
                        + " into");
            }
            // The measurement itself, which is the partitioning above beside the reading it was
            // made against. What a row is placed by comes off it, so nothing here pairs a walk
            // with classes.
            souther.compiler.partition.MeasuredInput subject = subjectOf(db, name, spec);
            if (subject == null) {
                throw new IllegalStateException("`" + spec.name() + "` has a reading of what the"
                        + " model divides it into, and no measurement of the input it divides");
            }
            RowReading seen = RowReadings.readingFor(byTarget, spec.name());
            if (lines == null) {
                // Nothing came back about this behavior's lines, from a question that has
                // everything it needs to answer. Read as no lines, a behavior whose measure
                // stopped would be counted as one the model draws nothing about.
                throw new IllegalStateException("`" + spec.name() + "` has a signature and a"
                        + " reading of what the model divides it into, and no answer about the"
                        + " lines that reading drew");
            }
            // Counted with nothing a body claims in scope. What was claimed travels beside the
            // numbers rather than into them ({@link Claimed}), and the two meet where a report
            // is written.
            // And how far the body tells each position's classes apart, where there is a body. A
            // pair of classes is a thing to ask a row for because the behavior tells the two
            // apart, and a position wider than the body tells apart is what a reader is left to
            // weigh — both are read off this one answer. A behavior with no body has no such
            // reading, which is what is known about it and not a rule for one kind of behavior.
            Map<String, CoverageRead.Read> met = db.ask(new Meets(name)).value();
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
            boolean withABody = checked != null && checked.behaviorBodies().containsKey(spec.name())
                    && met != null && met.get(spec.name()) != null;
            BodyInputReading body;
            if (withABody) {
                // What the model's rules prove arrives at each place, which the ways read are
                // places of: one plan's places, held to being so.
                PathReachability.Answers arrives =
                        arrivalsOf(db.ask(new Arrived(name)).value(), spec);
                arrives.requireNumbering(checked.plan().identity());
                body = BodyInputReading.of(met.get(spec.name()), subject, arrives);
            } else {
                body = BodyInputReading.withoutABody(subject.axes().axes());
            }
            // And whether anything the behavior states reads each position, which is what says
            // whether a row at each of its classes checks anything. Not known where it was not
            // read, and owed then as a read position is.
            InputUses.Walked read = db.ask(new ReadsOf(name, spec.name())).value();
            // And where a run of the body stops only past what the representation holds, which the
            // classes are drawn without and which is said once, of the operation.
            AnalysisBody analysis = checked == null ? null
                    : checked.analysisBodies().get(spec.name());
            return Coverages.of(subject, seen,
                    db.ask(new Front.Adequacy()).value().measures(), body,
                    read == null ? InputUses.NOT_KNOWN : read.uses(),
                    analysis == null ? List.of() : StopPastTheRepresentation.in(analysis));
        }
    }

    /**
     * What the model divides one behavior into: every position, every class, every line.
     *
     * <p><b>The one derivation.</b> What a report says is not covered, what a build is refused over
     * and what a generator writes a row for have to be the same positions and the same classes, and
     * this was worked out separately by each of the three — one meaning derived in three places,
     * which is three chances to disagree about a model nobody edited in between.
     *
     * <p>Keyed by the behavior and not by the module, because that is the unit the work is in. A
     * caller wanting one behavior's positions had to have every behavior's derived to get them.
     *
     * <p>What is not here is the reading of the declarations this was worked out from. That holds a
     * way of asking them a further question and belongs to whoever is asking; kept in the answer, it
     * would make the answer compare by which compute had built it.
     */
    public record Divided(String name, String behavior)
            implements Key<souther.compiler.partition.Partitions.Partitioning> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<souther.compiler.partition.Partitions.Partitioning> compute(Db db) {
            Answer<BodyDivided> read = db.ask(new Dividing(name, behavior));
            return read.present() ? Answer.of(read.value().geometry()) : Answer.absent();
        }
    }

    /**
     * Where one behavior's body answers nothing, placed on the positions it is measured at.
     *
     * <p>A fact about the body and the positions, and not about any one obligation. A class, a
     * combination of classes, an arm, a rule, a meeting and a point of a line are each asked whether
     * every row of theirs is in here, and the reading is made once for all of them: read by each
     * account for itself, two of them could place one part of the body two ways.
     *
     * <p>{@link WhereNothingIsAnswered#NONE} for a behavior with no body to read, which answers
     * nowhere and so leaves nothing open on a premise.
     */
    public record Unanswered(String name, String behavior) implements Key<WhereNothingIsAnswered> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<WhereNothingIsAnswered> compute(Db db) {
            Map<String, CoverageRead.Read> met = db.ask(new Meets(name)).value();
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
            if (met == null || met.get(behavior) == null
                    || met.get(behavior).answersNothing().isEmpty() || checked == null
                    || !checked.behaviorBodies().containsKey(behavior)) {
                return Answer.of(WhereNothingIsAnswered.NONE);
            }
            souther.compiler.partition.MeasuredInput subject = subjectOf(db, name, behavior);
            if (subject == null) {
                return Answer.of(WhereNothingIsAnswered.NONE);
            }
            return Answer.of(
                    WhereNothingIsAnswered.of(behavior, met.get(behavior), subject.axes()));
        }
    }

    /**
     * What one reading of a body leaves, of the parts an answer may hold.
     *
     * <p>The reading of the input itself is not here. It holds a way of asking the declarations a
     * further question, so it compares by which of them built it — held in an answer, it would make
     * the answer a thing two compilations of one source could not find equal.
     *
     * <p>{@code leftAt} is the figure the body was left for its author to change at, where it was
     * ({@link ToBeChangedFirst}): what is divided is then a body nothing read.
     */
    record BodyDivided(souther.compiler.partition.Partitions.Partitioning geometry,
                       java.util.Map<souther.compiler.partition.ConditionOccurrence,
                               souther.compiler.diag.Citation> conditionsMet,
                       Map<Integer, Citation> rulesReachedAt, Optional<Figure> leftAt) {}

    /**
     * Where the reading that divided one behavior met each condition it places itself.
     *
     * <p>Beside {@link Divided} and read off the same reading. Told apart by what a reader holds:
     * one holds a row to compose and asks what the model divides, and this is asked by a reader
     * writing a sentence about a condition and holding no place at all.
     *
     * <p>Its own question so that what each of the two says stops where its own meaning stops. Both
     * are worked out again whenever the reading comes out different; what a report is told about a
     * place then comes back the same where nothing about the places moved, and goes no further.
     *
     * <p>Of the reading that met the conditions and not of the module that wrote them. A condition
     * a reader can go and open is placed by whoever wrote it
     * ({@link Sites.WhereAConditionIsWritten}); what is here is the rest — a construct this
     * compiler composed, a condition of a shape the reading has no words for, code in a file this
     * compilation does not hold.
     */
    public record ConditionsMet(String name, String behavior)
            implements Key<java.util.Map<souther.compiler.partition.ConditionOccurrence,
                    souther.compiler.diag.Citation>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<java.util.Map<souther.compiler.partition.ConditionOccurrence,
                souther.compiler.diag.Citation>> compute(Db db) {
            Answer<BodyDivided> read = db.ask(new Dividing(name, behavior));
            return read.present() ? Answer.of(read.value().conditionsMet()) : Answer.absent();
        }
    }

    /**
     * Where the reading of one behavior's decision met each condition it places itself.
     *
     * <p>The same question as {@link ConditionsMet}, of the other reading that names conditions. The
     * two count what they meet each in its own order, so a condition of this reading is placed by
     * this reading or by nothing — asked of the other, its number would name some other condition.
     */
    public record ConditionsDecidedMet(String name, String behavior)
            implements Key<Map<ConditionOccurrence, Citation>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<ConditionOccurrence, Citation>> compute(Db db) {
            Map<String, DecisionEvidence> decisions = db.ask(new Decides(name)).value();
            DecisionEvidence read = decisions == null ? null : decisions.get(behavior);
            return read == null ? Answer.absent() : Answer.of(read.read().metAt());
        }
    }

    /**
     * Where the reading that divided one behavior met each rule it places itself.
     *
     * <p>Beside {@link ConditionsMet} and read off the same reading, and the same question one
     * level up: a rule a reader can go and open is placed by whoever wrote it
     * ({@link Sites.WhereARuleIsWritten}), and what is here is the rest — a rule of a body written
     * in a file this compilation holds none of, which a report shows at the call it came in
     * through.
     *
     * <p>Under the address the reading handed out, which is a number counted within this
     * behavior's reading. Which behavior that is is what the rule says, so a reader holding a
     * handle asks for the module and the behavior it already has.
     */
    public record RulesReached(String name, String behavior)
            implements Key<Map<Integer, Citation>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<Integer, Citation>> compute(Db db) {
            Answer<BodyDivided> read = db.ask(new Dividing(name, behavior));
            return read.present() ? Answer.of(read.value().rulesReachedAt()) : Answer.absent();
        }
    }

    /**
     * One reading of one behavior's body, which both questions about it are projections of.
     *
     * <p>Here rather than at each of them, because a body is read once: answered apart, the two
     * would be two readings of one body, agreeing until the day one of them was taught something
     * the other was not.
     */
    record Dividing(String name, String behavior) implements Key<BodyDivided> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<BodyDivided> compute(Db db) {
            ToDivide held = toDivideAsHeld(db, name, behavior);
            if (held == null) {
                return Answer.absent();
            }
            // Where its conditions are read no further it is not divided, and where a line of it
            // is not worked out in a construct some change is told of it is divided no further:
            // either way it is the body left for the change that is divided, which is unread.
            Optional<Figure> figure = conditionsReadToAStop(db, name, behavior);
            if (figure.isEmpty()) {
                WhatStopsMeasuring stops = WhatStopsMeasuring.atTheFirstOf(
                        ToBeChangedFirst.told(db, name, behavior));
                Optional<BodyDivided> toItsEnd = divided(db, name, held, stops);
                if (toItsEnd.isPresent()) {
                    return Answer.of(toItsEnd.get());
                }
                figure = stops.figure();
            }
            return Answer.of(divided(db, name, held.left(figure.orElseThrow()),
                    WhatStopsMeasuring.nowhere()).orElseThrow());
        }

        /**
         * A body divided over {@code builtAgainst} where there is one: the reading a value is
         * built against, closed over more paths than the measurement's is ({@link InputsOf}).
         */
        static Answer<BodyDivided> over(Db db, String name, String behavior,
                                        InputDomain builtAgainst) {
            ToDivide divided = toDivide(db, name, behavior, builtAgainst);
            return divided == null ? Answer.absent()
                    : Answer.of(divided(db, name, divided, WhatStopsMeasuring.nowhere())
                            .orElseThrow());
        }

        /** {@code divided}, divided, or empty where {@code stops} says the measuring of its body
         *  ended. */
        static Optional<BodyDivided> divided(Db db, String name, ToDivide divided,
                                             WhatStopsMeasuring stops) {
            return Coverages.partitioningOf(divided.spec(), divided.read(),
                    divided.body(), divided.plan(),
                    atTheLinesOf(db.ask(new ArrivedAtLines(name)).value(), divided.spec()),
                    statedOf(db.ask(new Bodies.StatedContracts(name)).value(), divided.spec()),
                    // One allowance for this measure, made here and handed on. Asked for again
                    // further in, a position would be allowed its machines once per caller and what
                    // the two came to would be bought by nobody.
                    db.ask(new Front.Adequacy()).value().measures()
                            .allowanceForBehaviorDistinctions(),
                    divided.witnesses(), stops).map(read -> new BodyDivided(read.geometry(),
                            read.conditionsMet(), read.rulesReachedAt(),
                            divided.body() instanceof BodyReading.ToBeChangedFirst(var figure)
                                    ? Optional.of(figure) : Optional.empty()));
        }
    }

    /**
     * The figure the first of one behavior's conditions told to be read through too many choices
     * was read no further at, where one was ({@link WhatStopsMeasuring}).
     *
     * <p>Asked of the conditions and of nothing on the way to them, so before a division asks what
     * arrives where ({@link PathReached}): a body whose conditions are read no further is one whose
     * ways are not read either.
     */
    public record ConditionsReadToAStop(String name, String behavior)
            implements Key<Optional<Figure>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Optional<Figure>> compute(Db db) {
            Set<ModelOccurrence> told =
                    ToBeChangedFirst.throughTooManyChoices(db, name, behavior);
            ToDivide divided = told.isEmpty() ? null : toDivideAsHeld(db, name, behavior);
            if (divided == null || !(divided.body() instanceof BodyReading.Read it)
                    || it.analysis() == null) {
                return Answer.of(Optional.empty());
            }
            WhatStopsMeasuring stops = WhatStopsMeasuring.atTheFirstOf(told);
            GuardThresholds.conditionsRead(behavior, it.analysis(), divided.read(),
                    ElementBindings.of(it.analysis(), divided.read().rules().newtypes()), stops);
            return Answer.of(stops.figure());
        }
    }

    /** What {@link ConditionsReadToAStop} answers, none where it does not. */
    static Optional<Figure> conditionsReadToAStop(Db db, String module, String behavior) {
        Optional<Figure> figure = db.ask(new ConditionsReadToAStop(module, behavior)).value();
        return figure == null ? Optional.empty() : figure;
    }

    /**
     * What one behavior's body is divided over: the behavior, the reading of its input, the body,
     * the plan its comparisons are numbered by, and where a reading asks for a row showing it gets
     * somewhere.
     *
     * <p>One assembly for every reader of the body, so that what is divided and what is walked
     * before it is divided are of one input and one body.
     */
    record ToDivide(Hir.SpecBehavior spec, souther.compiler.inputs.InputReading read,
                    souther.compiler.partition.BodyReading body,
                    souther.compiler.coverage.CoverageSites.Plan plan,
                    Coverages.WitnessesAtSites witnesses) {

        /** The same, the body left for its author to change at {@code figure}. */
        ToDivide left(Figure figure) {
            return new ToDivide(spec, read, new BodyReading.ToBeChangedFirst(figure), plan,
                    witnesses);
        }
    }

    /**
     * What {@code behavior}'s body is divided over, read against {@code builtAgainst} where there
     * is one; null where there is nothing to divide.
     */
    static ToDivide toDivide(Db db, String name, String behavior, InputDomain builtAgainst) {
        return toDivide(db, name, behavior, builtAgainst, Adequacy::bodyReading);
    }

    /** The same, of the body whether or not it is left for its author to change
     *  ({@link #bodyHeld}). */
    private static ToDivide toDivideAsHeld(Db db, String name, String behavior) {
        return toDivide(db, name, behavior, null, Adequacy::bodyHeld);
    }

    /** Which body is read of a behavior of a module, of those an elaboration holds. */
    @FunctionalInterface
    private interface BodyOf {

        BodyReading of(Db db, String module, Bodies.Elaborated checked, String behavior);
    }

    private static ToDivide toDivide(Db db, String name, String behavior, InputDomain builtAgainst,
                                     BodyOf bodyOf) {
        // The assembly. What says whether there is anything to divide is the behavior's own
        // signature: a module one of whose declarations did not come out still has behaviors
        // whose boundary was built, and those are divided like any other.
        Answer<CheckSurface> prepared =
                db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
        Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
        Answer<RuleReadingSource> reading = Shapes.ruleReading(db, name);
        Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
        if (!prepared.present() || !scope.present() || !sigs.present()
                || !reading.present()) {
            return null;
        }
        Hir.SpecBehavior spec = specOf(prepared.value(), behavior);
        if (spec == null) {
            return null;   // no such behavior here, or one measured at its stages
        }
        // The reading the measurement is made against, which is what makes it a measurement of
        // this behavior's input rather than of nothing. A module holding a type nobody could
        // name has none, and a measurement made without one divides an input with no positions:
        // what comes back is a partitioning that divides nothing, which is what a behavior
        // whose rules part nothing comes back with. Absent here, so the two are not one answer.
        //
        // Read off the one classification, so that what a missing signature and a missing
        // reading come to is not worked out again here. Both come back absent, which is this
        // query's answer surface and not one reason: what has no partitioning has none however
        // it came to have none, and which prerequisite went missing is said by the measures
        // that report it.
        if (!(BoundaryForMeasurement.of(sigs.value(), db.ask(new Inputs(name)).value(), spec)
                instanceof BoundaryForMeasurement.Derived(
                        Sig _, InputForMeasurement.Local(Hir.SpecBehavior _,
                                InputDomain measured)))) {
            return null;
        }
        InputDomain domain = builtAgainst == null ? measured : builtAgainst;
        souther.compiler.query.Bodies.Elaborated checked =
                db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
        souther.compiler.coverage.CoverageSites.Plan plan =
                checked == null
                        ? souther.compiler.coverage.CoverageSites.Plan.NONE : checked.plan();
        return new ToDivide(spec, readingOf(db, domain, reading.value()),
                // Which of the three this elaboration holds, settled before anything reads a
                // body. The other reading of the same body travels with it, which is where a
                // rule about the strings at a position still stands as the author wrote it.
                bodyOf.of(db, name, checked, behavior),
                plan,
                new Coverages.WitnessesAtSites() {
                    @Override
                    public CountWitnesses.Sought ofACount(
                            Quantity.HowMany count,
                            Set<ConditionOutcomeSite> reaching) {
                        return db.ask(new WitnessOfACount(name, behavior, count, reaching))
                                .value();
                    }

                    @Override
                    public ReachWitnesses.Sought reaching(
                            Set<ConditionOutcomeSite> reaching,
                            List<TakenConstraint> conditions) {
                        return db.ask(new WitnessOfAReach(name, behavior, reaching,
                                conditions)).value();
                    }

                    @Override
                    public BehaviorInputs.SameValue sameValue() {
                        return ExampleExecutions.sameValue(db);
                    }
                });
    }

    /**
     * What a search finds standing in each rule of one behavior's decision that no row took.
     *
     * <p><b>Work somebody asked for, and its own key for that reason</b>, exactly as the search of a
     * border's points is. It composes a value for every position of the behavior and runs it, once
     * per rule, which is work a measurement everybody pays for may not carry.
     *
     * <p>Over the rules no row took, because a rule a row took already has something standing in it
     * and the row is the proof. What comes back about the rest is what ADR-0091 calls the evidence:
     * a composed row seen taking the rule shows something can stand there, and every other answer is
     * this compiler having looked without finding.
     *
     * <p>Nothing here says a rule is unreachable. A search that composed nothing tried the values it
     * chose, and how many of them it tried was its own; a row that went elsewhere was steered by a
     * reading that may be wrong anywhere along it. Both leave the rule where it was.
     */
    public record DecisionSearch(String name, String behavior)
            implements Key<Map<DecisionRule, SettledAcross>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<DecisionRule, SettledAcross>> compute(Db db) {
            Map<String, DecisionEvidence> decisions = db.ask(new Decides(name)).value();
            DecisionEvidence evidence = decisions == null ? null : decisions.get(behavior);
            SearchSetting setting = evidence == null ? null : settingOf(db, name, behavior);
            if (setting == null) {
                return Answer.absent();
            }
            Coverages.Probe probe = setting.probe();
            RunPlacement taken = setting.taken();
            souther.compiler.inputs.SearchRegion declared = setting.declared();
            NothingReaches unreached = setting.unreached();
            // Asked once, because what it answers is one list and asking it per rule would walk the
            // rules once for every rule.
            Set<DecisionRule> toSettle = new LinkedHashSet<>(evidence.notTakenByRows());
            Map<DecisionRule, SettledAcross> out = new LinkedHashMap<>();
            for (souther.compiler.partition.DecisionReading.Stated stated
                    : evidence.read().stated()) {
                if (!toSettle.contains(stated.rule())) {
                    continue;
                }
                boolean everyRowAborts = evidence.unanswered().containsKey(stated.rule());
                List<SettledAt> atEach = new ArrayList<>();
                for (souther.compiler.partition.DecisionReading.Ruled each
                        : stated.occurrences()) {
                    RuleSettlement here = whatSettles(each, probe, taken, declared, unreached,
                            everyRowAborts);
                    atEach.add(here == null ? null : settledAt(each, here, unreached));
                }
                SettledAcross settled = acrossThePlaces(atEach);
                if (settled != null) {
                    out.put(stated.rule(), settled);
                }
            }
            return Answer.of(Ordered.map(out));
        }

        /**
         * What a search for a row standing somewhere in one behavior's decision is made with: the
         * probe a candidate is built and run by, the placement of the module's rows, and what the
         * model leaves out.
         *
         * @param declared  what the declarations leave each position
         * @param unreached what the reading of reach proved nothing arrives at
         */
        record SearchSetting(Coverages.Probe probe, RunPlacement taken,
                             souther.compiler.inputs.SearchRegion declared,
                             NothingReaches unreached) {}

        /** The setting a search of {@code behavior} is made in, or null where nothing builds its
         *  values or nothing places its rows. */
        static SearchSetting settingOf(Db db, String name, String behavior) {
            return settingOf(db, name, behavior, null);
        }

        /**
         * The same, with candidates built against {@code wider}, a reading of the input closed
         * over more places than the measurement's, where there is one.
         *
         * <p>Only what builds a candidate reads the wider input: the probe and the region the
         * values are chosen from. The placement of a run and everything that judges one stay the
         * measurement's, so a row built at a path the enumeration stopped short of is judged by
         * the account that measured the rows already written.
         */
        static SearchSetting settingOf(Db db, String name, String behavior, InputDomain wider) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS));
            if (!prepared.present() || !sigs.present() || !checked.present()) {
                return null;
            }
            Hir.SpecBehavior spec = specOf(prepared.value(), behavior);
            Sig sig = sigs.value().get(behavior);
            souther.compiler.core.Core emitted =
                    checked.value().behaviorBodies().get(behavior);
            if (spec == null || sig == null || emitted == null) {
                return null;
            }
            InputReading read;
            MeasuredInput subject;
            if (wider == null) {
                read = inputReadingOf(db, name, spec);
                subject = read == null ? null : subjectOf(db, name, spec, read);
            } else {
                Answer<RuleReadingSource> source = Shapes.ruleReading(db, name);
                read = source.present() ? readingOf(db, wider, source.value()) : null;
                Answer<BodyDivided> divided = read == null ? null
                        : Dividing.over(db, name, behavior, wider);
                subject = divided != null && divided.present()
                        ? MeasuredInput.of(behavior, read, divided.value().geometry()) : null;
            }
            FixturesAtTheBoundary building = subject == null ? null : constructing(db, name);
            Coverages.Probe probe = subject == null ? null
                    : probing(sig, subject, StatementsOfAnInput.of(read), building,
                            runningRowsOf(db, name, trialling(db, name), behavior, sig,
                                    RequiredDependencies.of(db, name, behavior)),
                            answering(db, name, behavior, subject, building),
                            rowsRanWith(db, name, behavior));
            if (probe == null) {
                // Nothing builds the values, or nothing says what the behavior has to be stood in
                // for, so no candidate goes through anything. Absent rather than an answer saying
                // nothing stands anywhere, which is what a search that ran and found nothing says
                // and is not this.
                return null;
            }
            // The one placement of this module, which the account's coverage was read with. Built
            // again here, a candidate this search ran would be put in a rule the account has no
            // entry for.
            Map<String, souther.compiler.partition.RulesTaken> placed =
                    db.ask(new Placements(name)).value();
            souther.compiler.partition.RulesTaken rulesTaken =
                    placed == null ? null : placed.get(behavior);
            BehaviorInputs inputs = inputsOf(db, name, behavior);
            if (rulesTaken == null || inputs == null) {
                return null;
            }
            // The arms the branch count leaves out, which is what says a way is one the model
            // refuses rather than one a search came up short on. Asked of the same subtraction the
            // count is made by, so the two cannot disagree about an arm.
            Map<String, souther.compiler.check.PathReachability.Answers.AsRun> arrivals =
                    db.ask(new Arrived(name)).value();
            souther.compiler.check.PathReachability.Answers.AsRun arrived = arrivals == null
                    ? null : arrivals.getOrDefault(behavior, NOTHING_PROVEN);
            // Where the reading proved nothing unreached, and no row took a proof back, there is no
            // arm or outcome to look up, and the copies of the comparisons are not walked for.
            NothingReaches unreached = arrived == null
                    || (arrived.answers().provesNothingUnreached()
                            && arrived.contradicted().places().isEmpty())
                    ? NothingReaches.NOTHING
                    : NothingReaches.of(checked.value().plan().arms(behavior),
                            ComparisonEmissionIndex.ofBody(emitted, checked.value().plan()),
                            checked.value().plan(), arrived);
            return new SearchSetting(probe, new RunPlacement(rulesTaken, inputs),
                    subject.quantities().region(), unreached);
        }

        /**
         * What one place of a rule came to, with the proofs a row took back that would have left
         * it no row before the run and no longer do.
         *
         * <p>None for a place still excluded: it is excluded by something that stands, whatever
         * else was taken back on its way.
         */
        static SettledAt settledAt(DecisionReading.Ruled at, RuleSettlement here,
                                   NothingReaches unreached) {
            return new SettledAt(at, here, here.requirement() instanceof RuleRequirement.Excluded
                    ? Set.of() : unreached.shownWrongOnTheWay(at));
        }

        /**
         * What one rule came to over every place it is stated, out of what each place came to.
         *
         * <p>Excluded only where every place is. A row taking the rule at any place takes the rule,
         * so a place the model leaves no row says nothing about the others; this is the
         * subtraction an arm is left out of the count by, and for the same reason. A place
         * something stood in is the rule's answer on its own. Otherwise every place the model
         * leaves open, the one that established the most first and the rest in the order they are
         * stated; and nothing where a place was not searched for because every row of the rule
         * aborts and no place was left open.
         *
         * <p>Every open place and not the one that answered best. Each was searched along its own
         * way, and what one met — a figure, a population written in part, a condition gone
         * without — is not what another met; kept as the best of them, the rest reached nobody.
         *
         * @param atEach what each place came to, null for a place not searched for
         */
        static SettledAcross acrossThePlaces(List<SettledAt> atEach) {
            List<SettledAt> excluded = new ArrayList<>();
            List<SettledAt> open = new ArrayList<>();
            boolean unsearched = false;
            for (SettledAt here : atEach) {
                if (here == null) {
                    unsearched = true;
                } else if (here.settlement().requirement() instanceof RuleRequirement.Required) {
                    return new SettledAcross(List.of(here));
                } else if (here.settlement().requirement() instanceof RuleRequirement.Excluded) {
                    excluded.add(here);
                } else {
                    open.add(here);
                }
            }
            if (!open.isEmpty()) {
                // Stable, so places that established as much keep the order they are stated in.
                open.sort(Comparator.comparingInt(
                        (SettledAt each) -> establishes(each.settlement())).reversed());
                return new SettledAcross(open);
            }
            return unsearched || excluded.isEmpty() ? null : new SettledAcross(excluded);
        }

        /**
         * What settles one rule's requirement.
         *
         * <p>The model is asked first, and its answer is not a search's. What the way states may
         * ask one position to be two things at once, which the readings that already exist show no
         * row takes — a fact about the model, carried out as itself. Nothing is composed against
         * such a way, and saying so as a search that came to nothing would leave a reader opening a
         * search's reason to find out whether the model said anything.
         *
         * <p>Where the model leaves it open, a row is composed and run. Nothing is fixed at a
         * place: a border's search is handed the positions its point names and fills the rest under
         * what stands on the way, and a rule names no point, so the way is the whole of what the
         * row has to be.
         *
         * <p>Except where every row of the rule reaches an {@code unreachable}: the row a search
         * would compose is one the compiler refuses, and what it came to would be said of the rule
         * in place of the premise it is open on. Null there, once the model has left it open — a
         * proof outranks a premise, so the model is still asked.
         */
        private static RuleSettlement whatSettles(
                souther.compiler.partition.DecisionReading.Ruled ruled, Coverages.Probe probe,
                RunPlacement taken,
                souther.compiler.inputs.SearchRegion declared,
                NothingReaches unreached, boolean everyRowAborts) {
            // What the way states read against the declarations comes first, and the reading of
            // reach after it: both are the model's, and the way's own reading names what it asks of
            // a position, where reach says only that nothing arrives — at an arm or at a comparison
            // coming out a way, which are one reading and are asked together.
            return switch (souther.compiler.partition.Reachability.of(ruled.states(), declared)) {
                case souther.compiler.partition.Reachability.NothingReaches nothing ->
                        RuleSettlement.read(new RuleRequirement.Excluded.OnePositionCannotBeBoth(
                                nothing.why()));
                case souther.compiler.partition.Reachability.NothingComesOutThatWay never ->
                        RuleSettlement.read(
                                new RuleRequirement.Excluded.AConditionNeverComesOutThatWay(
                                        never.condition()));
                case souther.compiler.partition.Reachability.NumbersLeaveNone numbers ->
                        RuleSettlement.read(
                                new RuleRequirement.Excluded.TheNumbersOfTheWayLeaveNone(
                                        numbers));
                case souther.compiler.partition.Reachability.Reaching reaching -> {
                    RuleRequirement.Excluded out = unreached.onTheWay(ruled);
                    yield out != null ? RuleSettlement.read(out)
                            : everyRowAborts ? null
                            : whatASearchFinds(ruled, probe, taken, reaching,
                                    new LookingForARow());
                }
            };
        }

        /**
         * What the reading of one body's reach proved nothing arrives at, asked of the places a
         * rule's way is seen at.
         *
         * <p>The answers the branch count is made by, corrected by what the rows did, and nothing
         * worked out again. An arm is out where the count left it out. A comparison coming out one
         * way is out where every copy of it the tree that runs holds was proven to come out that
         * way nowhere — a helper's comparison is one construct and one copy per call, and a copy
         * one call cannot reach coming out so is one another may.
         *
         * <p>And what the same reading said before the rows ran, which excludes nothing and is
         * asked for one thing: which proofs a row took back would have put a way out, so a rule
         * that is owed a row because of it can say so ({@link #shownWrongOnTheWay}).
         *
         * @param arms             the arms the branch count leaves out, as the author wrote them
         * @param armsBeforeTheRun the arms it would have left out with no proof taken back
         * @param sites            every arm of the behavior, which is what says which places an
         *                         arm as the author wrote it stands at
         * @param comparisons      every copy of each comparison of the model in the tree that runs
         * @param plan             the plan that numbered the places those copies come out at
         * @param run              what the reading proved of each place, as the rows corrected it,
         *                         and the proofs they took back
         */
        record NothingReaches(Set<CoverageSites.AsWritten> arms,
                              Set<CoverageSites.AsWritten> armsBeforeTheRun,
                              List<CoverageSites.ArmSite> sites,
                              ComparisonEmissionIndex comparisons,
                              CoverageSites.Plan plan,
                              PathReachability.Answers.AsRun run) {

            /** Held to the plan where it is made, before any place is looked up: an answer of
             *  another plan's reading says nothing arrives at a place its walk never came to. */
            NothingReaches {
                if (run != null) {
                    run.answers().requireNumbering(plan.identity());
                }
            }

            /** Nothing proven, for a behavior whose reach was not read. */
            static final NothingReaches NOTHING =
                    new NothingReaches(Set.of(), Set.of(), List.of(), null, null, null);

            /**
             * What {@code run} proved of {@code sites} and of the copies of the comparisons.
             *
             * <p>What the count would have left out before the run is worked out once, and only
             * where a row took a proof back: otherwise it is what the count leaves out now.
             */
            static NothingReaches of(List<CoverageSites.ArmSite> sites,
                                     ComparisonEmissionIndex comparisons,
                                     CoverageSites.Plan plan,
                                     PathReachability.Answers.AsRun run) {
                Set<CoverageSites.AsWritten> now = BranchEvidence.unreached(sites, run);
                Set<CoverageSites.AsWritten> before = run.contradicted().places().isEmpty() ? now
                        : BranchEvidence.unreached(sites, where -> provedBeforeTheRun(run, where));
                return new NothingReaches(now, before, sites, comparisons, plan, run);
            }

            /** Whether {@code run}'s reading, as the rows corrected it, proved nothing arrives at
             *  {@code where}. */
            private static boolean unreachableIn(PathReachability.Answers.AsRun run,
                                                 ControlPlace where) {
                return run.answers().at(where) instanceof Reachability.Unreachable;
            }

            /**
             * Whether the reading proved nothing arrives at {@code where} as it stood before any
             * row ran — the answer corrected, with the proofs the rows took back put back.
             *
             * <p>Asked for what would have been left out, so a rule can say what no longer is and
             * why. Nothing is left out by this.
             */
            private static boolean provedBeforeTheRun(PathReachability.Answers.AsRun run,
                                                      ControlPlace where) {
                return unreachableIn(run, where) || run.contradicted().places().contains(where);
            }

            /**
             * The proofs a row took back that would have put {@code ruled}'s way out, as the
             * places they were about — empty where none would have.
             *
             * <p>Every one of them and not the first. A way is out by any place on it, so each of
             * these would have been a reason on its own, and a reader asking why the rule is owed
             * a row is owed all of them. Asked only of a way nothing still puts out: one that is
             * still out is out by a proof that stands.
             */
            Set<ControlPlace> shownWrongOnTheWay(DecisionReading.Ruled ruled) {
                if (run == null || run.contradicted().places().isEmpty()) {
                    return Set.of();
                }
                Set<ControlPlace> taken = run.contradicted().places();
                Set<ControlPlace> out = new LinkedHashSet<>();
                for (RuleStep step : ruled.steps()) {
                    for (ShownBy each : step.seen()) {
                        switch (each) {
                            case ShownBy.AtAnArm(var fork, var part) ->
                                    armShownWrong(new CoverageSites.AsWritten(fork.origin(), part),
                                            taken, out);
                            case ShownBy.AtAnArmShortOf(var fork, var part, var _) ->
                                    armShownWrong(new CoverageSites.AsWritten(fork.origin(), part),
                                            taken, out);
                            case ShownBy.AtAnOutcome(var construct, var held) -> {
                                if (comesOutSoNowhere(construct, held,
                                        where -> provedBeforeTheRun(run, where))) {
                                    copiesOf(construct, held).stream().filter(taken::contains)
                                            .forEach(out::add);
                                }
                            }
                            case ShownBy.ShortOf _, ShownBy.NothingIsRecorded _ -> { }
                        }
                    }
                }
                return Collections.unmodifiableSet(out);
            }

            /** The places of {@code arm} a row took a proof back at, where without that the arm
             *  would have been out and is not now. */
            private void armShownWrong(CoverageSites.AsWritten arm, Set<ControlPlace> taken,
                                       Set<ControlPlace> into) {
                if (!armsBeforeTheRun.contains(arm) || arms.contains(arm)) {
                    return;
                }
                for (CoverageSites.ArmSite site : sites) {
                    if (site.obligation().asWritten().equals(arm) && taken.contains(site.place())) {
                        into.add(site.place());
                    }
                }
            }

            /**
             * The place on {@code ruled}'s way nothing arrives at, said as the reason the way is
             * out — an arm, or a comparison coming out the way the rule needs — or null where none
             * of them is one.
             *
             * <p>Every place each step was seen at and not the first of them: a step met at
             * several places is passed at each by a run taking the way, so any of them out of
             * reach is the way out of reach. In the order the way meets them, arms and comparisons
             * alike, since both are one reading of reach.
             *
             * <p>Matched on what the author wrote, which is all a rule of the decision has. An arm
             * names the construct and which of its arms the way went down, and what that names may
             * be more than one obligation — which is why the arms it is looked up in are the ones
             * every obligation of which is out.
             */
            RuleRequirement.Excluded onTheWay(
                    souther.compiler.partition.DecisionReading.Ruled ruled) {
                for (RuleStep step : ruled.steps()) {
                    for (ShownBy each : step.seen()) {
                        RuleRequirement.Excluded out = switch (each) {
                            case ShownBy.AtAnArm(var fork, var part) ->
                                    armOutOfReach(new CoverageSites.AsWritten(fork.origin(), part));
                            case ShownBy.AtAnArmShortOf(var fork, var part, var _) ->
                                    armOutOfReach(new CoverageSites.AsWritten(fork.origin(), part));
                            case ShownBy.AtAnOutcome(var construct, var held) ->
                                    comesOutSoNowhere(construct, held,
                                            where -> unreachableIn(run, where))
                                            ? new RuleRequirement.Excluded
                                                    .AComparisonOutcomeNothingReaches(construct, held)
                                            : null;
                            case ShownBy.ShortOf _, ShownBy.NothingIsRecorded _ -> null;
                        };
                        if (out != null) {
                            return out;
                        }
                    }
                }
                return null;
            }

            /** {@code arm} as the reason a way is out, where every obligation it names is. */
            private RuleRequirement.Excluded armOutOfReach(CoverageSites.AsWritten arm) {
                return arms.contains(arm) ? new RuleRequirement.Excluded.AnArmNothingReaches(arm)
                        : null;
            }

            /**
             * Whether every copy of {@code construct} was proven to come out {@code held} nowhere,
             * by {@code proven}'s account of each place.
             *
             * <p>False where there is no copy, or a copy with no place it comes out at: a place
             * nothing numbered is one nothing was proven about, and no copy at all is an
             * application or a construct the tree that runs does not hold — neither of them a
             * proof.
             */
            private boolean comesOutSoNowhere(ModelOccurrence construct, boolean held,
                                              Predicate<ControlPlace> proven) {
                if (run == null) {
                    return false;
                }
                List<ComparisonEmissionIndex.EmittedComparison> made =
                        comparisons.madeFor(construct);
                if (made.isEmpty()) {
                    return false;
                }
                for (ComparisonEmissionIndex.EmittedComparison each : made) {
                    Optional<ControlPlace.Outcome> where = plan.outcomeOf(each.occurrence(), held);
                    if (where.isEmpty() || !proven.test(where.get())) {
                        return false;
                    }
                }
                return true;
            }

            /** The places every copy of {@code construct} comes out {@code held} at. */
            private List<ControlPlace.Outcome> copiesOf(ModelOccurrence construct, boolean held) {
                List<ControlPlace.Outcome> out = new ArrayList<>();
                for (ComparisonEmissionIndex.EmittedComparison each
                        : comparisons.madeFor(construct)) {
                    plan.outcomeOf(each.occurrence(), held).ifPresent(out::add);
                }
                return out;
            }
        }

        /**
         * What a search for a row standing in one rule found, where the model leaves it open.
         *
         * <p>Every answer here is this compiler having looked. None of them says the rule is out of
         * reach: which values were tried is this search's choice, and a reading anywhere in the
         * chain from a condition to a class may have steered them wrong.
         *
         * <p>What the way asks of the answers goes in with the request, so the row is composed in
         * the environment it is about. Composed against whatever the behavior answers generally and
         * corrected after, a way whose own answer composes was refused for a generic one that did
         * not — an answer of a union is chosen case by case, and the case a way names need not be
         * the case chosen for a way that names none.
         *
         * <p>And in the words the search came back with, whichever of them it is: nothing stood in
         * for a dependency, a way that wants a table, a budget that stopped the composing. Folded
         * to one word, an author reading the rule was told a search came to nothing and not what it
         * came to nothing on.
         *
         * <p><b>One word a search comes back with is the model's, and it is the one exception.</b>
         * A composing that proves the rules leave no value for the rule has settled the rule, and
         * it takes every way of standing the dependencies in to say so — a proof is about the
         * region the search that made it was composed in, and a way that stood a row in the rule
         * says more about the rule than a proof about another region does.
         */
        private static RuleSettlement whatASearchFinds(
                souther.compiler.partition.DecisionReading.Ruled ruled, Coverages.Probe probe,
                RunPlacement taken,
                souther.compiler.partition.Reachability.Reaching reaching,
                LookingForARow looking) {
            // Where a condition on the way came out one of several ways, a row is composed along
            // each of them first. A row of one that the run places at the rule is a witness of it;
            // anything else one of them comes to says nothing of the others, so the rule is then
            // answered as the way whole answers it. Each is the one row for the rule looked for.
            for (souther.compiler.partition.Reachability.Reaching along : reaching.along()) {
                RuleSettlement one = whatASearchFinds(ruled, probe, taken, along, looking);
                if (one.requirement() instanceof RuleRequirement.Required) {
                    return one;
                }
            }
            // Every way of standing the dependencies in, and what each of them established. Which
            // case a row carries where the way names none decides where the row goes, so a row
            // that went elsewhere says that of the case it carried and not of the rule.
            // Nothing of the item is fixed here, so there is no number of one this is a candidate
            // out of: what the row has to be is the way's, and the way is asked below.
            //
            // The walk is held to the run: a row the run places at another rule is passed over for
            // the next assignment of the values below, and where no row it reaches is placed at the
            // rule, the first row whose run answered is what comes back and says where it went.
            Generator.RowJudge atTheRule = Generator.RowJudge.preferring(row -> {
                RowAsRead read = probe.read(row);
                return read.watched() instanceof Generator.Watched.Ran
                        && taken.takenBy(read.asRun())
                                instanceof RulesTaken.WhichRule.TookThis took
                        && took.rule().equals(ruled.rule());
            });
            List<Generator.BoundaryAttempt> ways = probe.attempt("a rule of the decision", Map.of(),
                    souther.compiler.partition.NumbersAskedFor.ANYTHING,
                    reaching, ruled.demands(), Optional.of(atTheRule), looking);
            // The proof, where every way of standing the dependencies in came back with one. Asked
            // of the ways together and before the fold below: what that fold joins on is how much
            // one way established about the rule, and a proof is not more of that — it is the one
            // answer that is the rule's only where no way found anything else.
            RuleSearch.CameToNothing proved = provedByEveryWay(ways);
            if (proved != null) {
                return RuleSettlement.provedNothingTakesIt(proved);
            }
            return whatTheWaysCameTo(ways, built -> whatItsRunSettles(built, probe, taken, ruled),
                    ruled.states(), ruled.demands());
        }

        /**
         * What the ways of standing the dependencies in came to together, where they did not
         * together prove the rule.
         *
         * <p>A way that had a row to try is the answer over every way that had none, and among
         * those the one that established the most, the first of them where two established as much.
         *
         * <p><b>Where no way had a row to try, every way is the answer.</b> They are alike as an
         * account of the rule — the rule is left where it was — and they are not alike in what they
         * met: one stopped at a figure and another walked some of a population leave an author two
         * things to raise. A choice between them would be the order the ways were enumerated in,
         * so what they came to is joined by the law every search that came to nothing is joined
         * by.
         *
         * <p>And what they were arrived at without is what any of them went without
         * ({@link CompositionAccount#alongside}). Each way's account says what that composing could
         * not compose against, and the answer is all of them together; one way's account in place
         * of the rest would leave out what the others went without, and which one would follow the
         * order the ways were enumerated in. In an order of the rule's reading, for the same reason
         * ({@link CompositionAccount#inTheOrderOf}).
         *
         * @param run     what the run of a row that was composed settles about the rule
         * @param way     the rule's way, whose conditions what the ways went without is ordered by
         * @param demands what the rule's way asks of the answers, the same for them
         */
        static RuleSettlement whatTheWaysCameTo(
                List<Generator.BoundaryAttempt> ways,
                Function<Generator.BoundaryAttempt.Built, RuleSettlement> run,
                WayToTheBorder way, AnswersDemanded demands) {
            RuleSettlement established = null;
            RuleSettlement refusedSettlement = null;
            boolean someLeftUnlookedAt = false;
            List<CameToNothing> cameToNothing = new ArrayList<>();
            CompositionAccount without = null;
            for (Generator.BoundaryAttempt made : ways) {
                someLeftUnlookedAt |= made.stoppedShort();
                switch (made) {
                    // What the composing came to, said on the axis it is about. The rule is left
                    // where it was and nothing here is a word about the model: the way may be the
                    // easiest row in the file to write by hand, and a requirement carrying this
                    // reason would say otherwise.
                    case Generator.BoundaryAttempt.NoRow none -> {
                        cameToNothing.add(none.came());
                        without = without == null ? none.unrepresented()
                                : without.alongside(none.unrepresented());
                    }
                    case Generator.BoundaryAttempt.Built built -> {
                        RuleSettlement here = run.apply(built);
                        if (built.refused()) {
                            // What it was composed without is what the rule is arrived at without
                            // if what the ways left unlooked at is the answer in its place.
                            without = without == null ? built.unrepresented()
                                    : without.alongside(built.unrepresented());
                            refusedSettlement = refusedSettlement == null
                                    || establishes(here) > establishes(refusedSettlement)
                                    ? here : refusedSettlement;
                        } else {
                            established = established == null
                                    || establishes(here) > establishes(established)
                                    ? here : established;
                        }
                    }
                }
            }
            if (established != null) {
                return established;
            }
            // A row the judge refused says where its run went and is no row the search was for:
            // it is the answer only where no way beside it left something unlooked at, and
            // otherwise what those ways came to is.
            if (refusedSettlement != null && !someLeftUnlookedAt) {
                return refusedSettlement;
            }
            if (!cameToNothing.isEmpty()) {
                return RuleSettlement.nothingToTryWith(RuleSearch.CameToNothing.of(cameToNothing),
                        without.inTheOrderOf(way, demands));
            }
            // Nothing was tried at all, which is the classes not linking rather than a search that
            // came to nothing.
            return RuleSettlement.nothingToTryWith(RuleSearch.CameToNothing.of(List.of(
                            CameToNothing.metNothing(new Generator.UnresolvedCombination(
                                    List.of("a rule of the decision"),
                                    Generator.UnresolvedCombination.Reason.LINKAGE_FAILED)))),
                    CompositionAccount.NOTHING);
        }

        /**
         * What the run of a composed row settles about the rule it was composed for.
         *
         * <p>Which is what the run did, wherever the row was composed against the whole of what the
         * way asks. Where it was not, the run is an attempt and not an answer: a row meeting less
         * than the way asks reaches whatever it reaches, and reading that as the rule having been
         * gone past would report this compiler's shortfall as something the model does.
         *
         * <p><b>The one answer it replaces is the negative one.</b> A row that took the rule took it
         * however it was composed — the run is what says so, and a witness is a witness. A run
         * nothing watched and a run this reading could not place say that nothing was learned,
         * which is as true of an incomplete row as of any other and is the more useful of the two
         * things to be told. What only a whole row may say is that the rule was gone past, so that
         * is the answer this replaces and the only one.
         *
         * <p><b>Asked of the way and not of the account alone.</b> What a composing wrote down is
         * what its two composers could not act on; a condition the walk had no words for is in
         * neither list and is still something the row was composed without. The two are one answer
         * only once the way is in hand, which is what the reconciliation takes.
         */
        private static RuleSettlement whatItsRunSettles(
                Generator.BoundaryAttempt.Built built, Coverages.Probe probe,
                RunPlacement taken,
                souther.compiler.partition.DecisionReading.Ruled ruled) {
            RuleRequirement went = whereItWent(built.row().toRun(), probe, taken, ruled);
            if (went instanceof RuleRequirement.Unsettled.AComposedRowWentElsewhere
                    && !built.unrepresented().reconciledWith(ruled.states()).isEmpty()) {
                return RuleSettlement.of(
                        new RuleRequirement.Unsettled.AComposedRowWasShortOfTheWay(),
                        built.unrepresented());
            }
            return RuleSettlement.of(went, built.unrepresented());
        }

        /**
         * The rule's own answer where every way of standing the dependencies in proved it, and
         * null where any of them did not.
         *
         * <p>Universal, because a search is composed in the region one standing leaves and a proof
         * is about that region. A rule with a proof under one standing and a row under another is
         * a rule something stands in, and reading the proof as the rule's would report a way this
         * compiler did reach as one the model refuses.
         *
         * <p>Null for no ways at all, which is the classes not linking: a universal over nothing is
         * true, and true here would be a rule nobody searched coming back as one the model refuses.
         *
         * <p>Asked of the attempts and not of what they were folded to, so that the question can be
         * put to a pair of ways directly. Which words prove it is the search's own answer
         * ({@link Generator.UnresolvedCombination.Reason#provesInfeasible}).
         *
         * <p>What comes back is every word, and not the one that proved first. More than one word
         * proves, so the ways of one rule may be proved by two of them — and a reader shown
         * whichever came first is shown what the walk did. The order is the selection's
         * ({@link RuleSearch.CameToNothing#of}) and not this walk's.
         *
         * <p><b>Only a search that came to its word over the whole of what it was asked proves
         * anything.</b> A search a figure cut what it was handed may come back with a word that
         * proves, and what it proves is about the part it was handed; one a figure stopped or left
         * unplanned did not get to the end at all. Those are asked by their shape and not by their
         * word, the way the points of a border are ({@link SearchOutcomes#provesInfeasible()}).
         */
        static RuleSearch.CameToNothing provedByEveryWay(List<Generator.BoundaryAttempt> ways) {
            List<CameToNothing> proofs = new ArrayList<>();
            for (Generator.BoundaryAttempt way : ways) {
                if (!(way instanceof Generator.BoundaryAttempt.Unresolved whole)
                        || !whole.why().reason().provesInfeasible()) {
                    return null;
                }
                proofs.add(whole.came());
            }
            return proofs.isEmpty() ? null : RuleSearch.CameToNothing.of(proofs);
        }

        /**
         * How much one way of standing the dependencies in established about the rule.
         *
         * <p>What the ways came to is joined on this and not on which of them was tried first. A
         * way that had a row to try refutes, as an account of the rule, a way that had nothing to
         * compose: what the second says is that this compiler reached no value under the stand-ins
         * it was given, and the first is this compiler having reached one.
         *
         * <p>Whether the rule is taken or cannot be taken settles it, and the two cannot both turn
         * up: a rule excluded by its own conditions is excluded whatever a row stands a dependency
         * in with.
         *
         * <p><b>Ways that establish as much as each other are one answer here, and are not one
         * sentence.</b> A row that went elsewhere, a row nothing watched and a row this reading
         * could not place each leave the rule where it was, and which of their words a reader is
         * shown follows the order the ways were enumerated in. That is the same residue the reason
         * of an unresolved class carries, and it is a question about what a report says rather than
         * about what was found.
         */
        private static int establishes(RuleSettlement settlement) {
            return switch (settlement.requirement()) {
                case RuleRequirement.Required _, RuleRequirement.Excluded _ -> 2;
                case RuleRequirement.Unsettled.AComposedRowWentElsewhere _,
                     RuleRequirement.Unsettled.AComposedRowWasShortOfTheWay _,
                     RuleRequirement.Unsettled.CouldNotTellWhereTheRowWent _,
                     RuleRequirement.Unsettled.NothingWatchedTheRow _ -> 1;
                case RuleRequirement.Unsettled.NothingWasComposedToTry _ -> 0;
            };
        }

        /**
         * Where the composed row turned out to go.
         *
         * <p>The row as it was composed, run as it is. Rebuilt here from its values and an
         * environment worked out beside it, the row that ran would be a row the search never
         * composed — and what it did would be recorded against the one that is offered.
         */
        private static RuleRequirement whereItWent(
                souther.compiler.partition.RowToRun composed, Coverages.Probe probe,
                RunPlacement taken,
                souther.compiler.partition.DecisionReading.Ruled ruled) {
            RowAsRead read = probe.read(composed);
            if (!(read.watched() instanceof Generator.Watched.Ran)) {
                return new RuleRequirement.Unsettled.NothingWatchedTheRow();
            }
            // What the row did, and not what it was composed against. A row steered here by a
            // reading that is wrong anywhere along the way arrives somewhere else, and it looks
            // like a witness until something asks the run.
            //
            // Asked as the three answers there are rather than as whether it is this rule. A run
            // this reading could not place is this compiler falling short and says nothing about
            // where the row went, so a reason added to that reading is a case to decide about here
            // rather than a run quietly reported as having gone elsewhere.
            return switch (taken.takenBy(read.asRun())) {
                case RulesTaken.WhichRule.TookThis took when took.rule().equals(ruled.rule()) ->
                        new RuleRequirement.Required(composed);
                case RulesTaken.WhichRule.TookThis _ ->
                        new RuleRequirement.Unsettled.AComposedRowWentElsewhere();
                case RulesTaken.WhichRule.CouldNotTell couldNot ->
                        new RuleRequirement.Unsettled.CouldNotTellWhereTheRowWent(couldNot.why());
            };
        }
    }

    /**
     * What a search finds that is evidence of each case a statement of one behavior's decision
     * draws inside itself that no row was seen in.
     *
     * <p>Work somebody asked for, as {@link DecisionSearch} is: it composes a value for the case
     * and runs it. The rules are all taken here, so this is not a search for a rule; the way to a
     * rule is composed with what the case asks of the node a search starts at, and the row that
     * comes back is one whose run was placed at the rule and read as evidence of the case
     * ({@link CasesTheRowsTook#casesSeenBy}).
     *
     * <p>A case missing from the answer was not found, which says what this compiler composed and
     * nothing about whether a row can stand there: a case the reading has no words for, a way the
     * composing came short of, and a candidate whose run went elsewhere all leave it out alike.
     */
    public record CaseSearch(String name, String behavior)
            implements Key<Map<CaseOfAStatement, RowToRun>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<CaseOfAStatement, RowToRun>> compute(Db db) {
            Map<String, DecisionEvidence> decisions = db.ask(new Decides(name)).value();
            DecisionEvidence evidence = decisions == null ? null : decisions.get(behavior);
            RowWork work = db.ask(new RowsOwed(name, behavior)).value();
            if (evidence == null || work == null) {
                return Answer.absent();
            }
            List<CaseOfAStatement> unseen = work.cases();
            if (unseen.isEmpty()) {
                return Answer.of(Map.of());
            }
            DecisionSearch.SearchSetting setting = DecisionSearch.settingOf(db, name, behavior);
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            InputDomain domain = readInputs == null ? null : readInputs.get(behavior);
            RuleReadingSource source = Shapes.ruleReading(db, name).value();
            if (setting == null || domain == null || source == null) {
                return Answer.absent();
            }
            CasesTheRowsTook cases = CasesTheRowsTook.of(evidence.read(), setting.taken().inputs(),
                    readingOf(db, domain, source).quantities());
            // The places the cases looked for ask a row to write at, which the enumeration of the
            // input stops short of where the type recurses. Candidates are built against a reading
            // closed over them; what judges a candidate is the measurement's own.
            Set<TermPath> below = new LinkedHashSet<>();
            for (CaseOfAStatement each : unseen) {
                if (each instanceof CaseOfAStatement.Search search) {
                    // Only a place the measurement's reading has no position at needs a reading of
                    // its own; where every one is read already, the second reading would be the
                    // first divided again.
                    CaseCandidates.OF_THE_SEARCH.placesToBuildFor(search, domain).stream()
                            .filter(place -> !CaseCandidates.reads(domain, place))
                            .forEach(below::add);
                }
            }
            InputDomain wider = below.isEmpty() ? null
                    : InputsOf.readingWith(db, name, behavior, List.copyOf(below)).value();
            DecisionSearch.SearchSetting widerSetting = wider == null ? null
                    : DecisionSearch.settingOf(db, name, behavior, wider);
            AnalysisBody analysis = widerSetting == null ? null
                    : db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value().analysisBodies().get(behavior);
            boolean widened = analysis != null;
            DecisionSearch.SearchSetting building = widened ? widerSetting : setting;
            // The ways to the cases are read off the decision under the reading they are built
            // against: a reading that stops where the type returns to itself holds no place below
            // the first level, and cannot say what a row has to be there. Where the wider reading
            // could not be made the cases that ask for it find nothing, as a case the reading has
            // no words for does, and the rest are searched as before.
            DecisionReading ways = widened
                    ? DecisionReadings.over(db, behavior, analysis, wider, source,
                            CaseCandidates.OF_THE_SEARCH)
                    : evidence.read();
            // A row is judged against the rules the measurement placed the rows in, so a way is
            // taken only to a rule the measured reading has too. The two readings state the same
            // rules ({@code AWiderReadingOfADecisionKeepsItsRulesTest}); where one did not, the
            // way to it is not offered rather than judged against a rule that is none of those
            // the rows were placed at.
            Set<DecisionRule> measuredRules = new HashSet<>(evidence.read().rules());
            Map<CaseOfAStatement, RowToRun> out = new LinkedHashMap<>();
            for (DecisionReading.Stated stated : ways.stated()) {
                if (!measuredRules.contains(stated.rule())) {
                    continue;
                }
                for (DecisionReading.Ruled each : stated.occurrences()) {
                    for (CaseWay way : each.caseWays()) {
                        if (!unseen.contains(way.which()) || out.containsKey(way.which())) {
                            continue;
                        }
                        // The way to the rule and what the case asks of the row on top of it: for
                        // a step of a search the row is composed to the node, and for an order
                        // the row is composed with the entry looked up there and then written
                        // again with its key held twice.
                        RowToRun row = way.which() instanceof CaseOfAStatement.KeyOrder order
                                ? whatAKeyOrderFinds(each, each.statesToACase(way), order, setting,
                                        building, cases)
                                : whatACaseFinds(each, way, setting, building, cases);
                        if (row != null) {
                            out.put(way.which(), row);
                        }
                    }
                    // An order the reading could not say an entry of is looked for on the way to
                    // the rule alone.
                    for (CaseOfAStatement owed : unseen) {
                        if (owed instanceof CaseOfAStatement.KeyOrder order
                                && !out.containsKey(order) && consultsAsTheCaseHas(each, order)) {
                            RowToRun row = whatAKeyOrderFinds(each, each.states(), order, setting,
                                    building, cases);
                            if (row != null) {
                                out.put(order, row);
                            }
                        }
                    }
                }
            }
            return Answer.of(Ordered.map(out));
        }

        /** Whether the run read ran and was placed at {@code ruled}'s rule: the part of being
         *  evidence of a case that is the same for every kind of case. */
        private static boolean ranAtTheRule(DecisionSearch.SearchSetting setting, RowAsRead read,
                                            DecisionReading.Ruled ruled) {
            return read.watched() instanceof Generator.Watched.Ran
                    && setting.taken().takenBy(read.asRun())
                            instanceof RulesTaken.WhichRule.TookThis took
                    && took.rule().equals(ruled.rule());
        }

        /**
         * Whether the rule consults the statement of {@code order} and has it come out the way the
         * case has it: holding where the last element decides it to, failing where it does.
         */
        private static boolean consultsAsTheCaseHas(DecisionReading.Ruled ruled,
                                                    CaseOfAStatement.KeyOrder order) {
            boolean holds = order.way() == CaseOfAStatement.Way.HOLDS_BY_THE_LAST;
            return ruled.rule().consulted().entrySet().stream().anyMatch(each ->
                    each.getKey() instanceof DecisionCondition.AStatement(var stated)
                            && stated.equals(order.statement())
                            && each.getValue() instanceof DecidedCondition.Held(var _, boolean held)
                            && held == holds);
        }

        /**
         * A row for the order of a repeated key: composed to stand at {@code ruled}, then written
         * again with the key held twice ({@link KeyOrderCandidates}), whose run was placed at the
         * rule and was evidence of the case; null where none was.
         *
         * <p>The rewrite is asked inside the walk that composes the rows, as the case of a search
         * is: a row that stands at the rule but has nothing to hold a key twice in, or is no row
         * whose rewrite decides the statement, is passed over for the next the walk composes.
         */
        private static RowToRun whatAKeyOrderFinds(DecisionReading.Ruled ruled,
                                                   WayToTheBorder states,
                                                   CaseOfAStatement.KeyOrder order,
                                                   DecisionSearch.SearchSetting setting,
                                                   DecisionSearch.SearchSetting building,
                                                   CasesTheRowsTook cases) {
            if (!(souther.compiler.partition.Reachability.of(states, building.declared())
                    instanceof souther.compiler.partition.Reachability.Reaching reaching)) {
                return null;
            }
            RowWriting writing = building.probe().rowWriting();
            Optional<KeyOrderCandidates> rewriting =
                    KeyOrderCandidates.of(order, writing.subject().inputs());
            if (rewriting.isEmpty()) {
                return null;
            }
            RowToRun[] found = new RowToRun[1];
            Generator.RowJudge rewrittenIntoTheCase = row -> {
                RowAsRead read = setting.probe().read(row);
                if (!ranAtTheRule(setting, read, ruled)) {
                    return false;
                }
                Iterator<RowToRun> candidates = rewriting.get()
                        .refining(row, read.asRun().inputs(), writing).iterator();
                while (candidates.hasNext()) {
                    RowToRun candidate = candidates.next();
                    RowAsRead ran = setting.probe().read(candidate);
                    if (ranAtTheRule(setting, ran, ruled)
                            && cases.casesSeenBy(ran.asRun(), ruled.rule()).contains(order)) {
                        found[0] = candidate;
                        return true;
                    }
                }
                return false;
            };
            LookingForARow looking = new LookingForARow();
            for (souther.compiler.partition.Reachability.Reaching along
                    : reaching.waysToTryForARow()) {
                building.probe().attempt("a case of a statement of the decision", Map.of(),
                        NumbersAskedFor.ANYTHING, along, ruled.demands(),
                        Optional.of(rewrittenIntoTheCase), looking);
                if (found[0] != null) {
                    return found[0];
                }
            }
            return null;
        }

        /**
         * A row composed for the way to {@code ruled} and what {@code way} asks of the node, whose
         * run was placed at the rule and was evidence of the case; null where none was.
         *
         * @param setting  what judges a row: the measurement's own
         * @param building what builds one, which reads the places the cases ask a row to write at
         */
        private static RowToRun whatACaseFinds(DecisionReading.Ruled ruled, CaseWay way,
                                               DecisionSearch.SearchSetting setting,
                                               DecisionSearch.SearchSetting building,
                                               CasesTheRowsTook cases) {
            if (!(souther.compiler.partition.Reachability.of(ruled.statesToACase(way),
                    building.declared())
                    instanceof souther.compiler.partition.Reachability.Reaching reaching)) {
                return null;
            }
            // Held to the run inside the walk that composes the rows. The way says what the row is
            // at the start node; whether every node below comes out as the case needs is for the
            // run, and a row it refuses is passed over so that the walk goes on to the next
            // assignment of the values below.
            Generator.RowJudge inTheCase = row -> {
                RowAsRead read = setting.probe().read(row);
                return ranAtTheRule(setting, read, ruled)
                        && cases.casesSeenBy(read.asRun(), ruled.rule()).contains(way.which());
            };
            LookingForARow looking = new LookingForARow();
            for (souther.compiler.partition.Reachability.Reaching along
                    : reaching.waysToTryForARow()) {
                for (Generator.BoundaryAttempt made : building.probe().attempt(
                        "a case of a statement of the decision", Map.of(),
                        NumbersAskedFor.ANYTHING, along, ruled.demands(),
                        Optional.of(inTheCase), looking)) {
                    // Every row built was accepted by the judge, which is the only way the walk
                    // takes one.
                    if (made instanceof Generator.BoundaryAttempt.Built built) {
                        return built.row().toRun();
                    }
                }
            }
            return null;
        }
    }

    /**
     * The same lines, with a value composed at each point that is worth one.
     *
     * <p><b>Work somebody asked for, and its own key for that reason.</b> Composing a value puts it
     * through this module's own decoders and costs a decoder run for each point it settles — 380 of
     * them and sixteen seconds on the corpus this was measured on, against a second for everything
     * else a build at {@code witness} does. A measurement everybody pays for may not carry that, and
     * an editor that wants the rows at one behavior's edges may not have to wait for every
     * behavior's.
     *
     * <p><b>Not a second assessment.</b> Every border, every demand, every coverage and every
     * projection is carried through untouched, and the only thing put in is the attempt at the
     * points the measurement itself says are worth one. So the two answers are ordered rather than
     * rival — this one holds strictly more evidence about the same lines, and a verdict read off
     * evidence can gain a witness and never lose one.
     *
     * <p><b>Asked of the readings, and folded after.</b> {@link Boundaries} is the same readings
     * folded, and a row is composed against the conditions the reading it is for is reached under —
     * so this takes {@link Readings} and folds what came back, which is the same fold and not a
     * second one. Taken from {@code Boundaries} instead, the conditions would be those of whichever
     * reading that fold kept. What keeps the two in this order is {@link LineReadings}: what a fold
     * gives back is not what a search takes.
     *
     * <p>Which is what lets it be asked later than the measurement, or not at all. Nobody having
     * asked is said by this key not having been asked, and not by an answer inside the measurement
     * reporting that nobody did.
     */
    public record BoundarySearch(String name, String behavior)
            implements Key<List<BorderAssessment>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<BorderAssessment>> compute(Db db) {
            LineReadings measured = db.ask(new Readings(name, behavior)).value();
            if (measured == null) {
                return Answer.absent();
            }
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            souther.compiler.partition.Partitions.Partitioning divided =
                    db.ask(new Divided(name, behavior)).value();
            if (!prepared.present() || !scope.present() || !sigs.present() || divided == null) {
                return Answer.absent();
            }
            Hir.SpecBehavior spec = specOf(prepared.value(), behavior);
            Sig sig = sigs.value().get(behavior);
            if (spec == null || sig == null) {
                return Answer.absent();
            }
            InputReading read = inputReadingOf(db, name, spec);
            MeasuredInput subject = read == null ? null : subjectOf(db, name, spec, read);
            if (subject == null) {
                return Answer.absent();
            }
            // The points an account of this module keeps that no row meets, from every behavior's
            // lines as the rules alone read them: the obligations a search's answers are folded
            // into, asked before anything is built, so a search is made only where what it finds
            // is read. Kept as every reader of a point's searches keeps it — the accounts, the
            // offering and the report all ask `keptBy` — so a line another module's declaration
            // owns is searched where it is that module's.
            List<BorderObligationPointAssessment> owed = db.ask(new Obligations(name,
                    new GenerationScope.Module(), HowALineIsRead.THE_RULES_ALONE)).value();
            if (owed == null) {
                return Answer.absent();
            }
            Set<souther.compiler.partition.BorderObligationPoint> unmet = new LinkedHashSet<>();
            for (BorderObligationPointAssessment each : owed) {
                if (each.keptBy(name) && !each.owed().hasRowWitness()) {
                    unmet.add(each.point());
                }
            }
            FixturesAtTheBoundary building = constructing(db, name);
            return Answer.of(Coverages.merged(Coverages.searched(measured, subject,
                    probing(sig, subject, StatementsOfAnInput.of(read), building,
                            runningRowsOf(db, name, trialling(db, name), behavior, sig,
                                    RequiredDependencies.of(db, name, behavior)),
                            answering(db, name, behavior, subject, building),
                            rowsRanWith(db, name, behavior)),
                    divided.reaching(), Set.copyOf(unmet))));
        }

    }

    /**
     * A way to try to build a row of one behavior and see what it did, or nothing where there is
     * nothing to try against.
     *
     * <p>Nothing rather than a check that refuses nothing. A row built without the decoder is a row
     * nobody has put through anything, and counting one as a witness would turn "the classes are
     * missing" into "the edge can be written".
     *
     * <p>Beside the searches rather than inside one of them. What it takes to build a row of a
     * behavior and run it is the same whatever the row is being looked for — a point of a line, a
     * rule of the decision — and a second maker of one would be a second answer to which decoder a
     * candidate goes through.
     */
    static Coverages.Probe probing(Sig sig, souther.compiler.partition.MeasuredInput subject,
                                   StatementsOfAnInput ofTheRow,
                                   FixturesAtTheBoundary building, Generator.Trial trial,
                                   AnswersForARule answers,
                                   Supplier<souther.compiler.partition.InputsRowsRanWith> ranWith) {
        return building == null || answers == null ? null
                : new ARowBuiltAndRun(sig, subject, ofTheRow, building, trial, answers, ranWith);
    }

    /**
     * What the rows of the module ran with, read once and only if a search asks: the values a row
     * beside a run is made of ({@link Generator#rowsBeside}).
     */
    private static Supplier<souther.compiler.partition.InputsRowsRanWith> rowsRanWith(
            Db db, String name, String behavior) {
        return new Supplier<>() {

            private souther.compiler.partition.InputsRowsRanWith read;

            @Override
            public souther.compiler.partition.InputsRowsRanWith get() {
                if (read == null) {
                    Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
                    read = prepared.present()
                            ? Replacements.Readings.inputsRowsRanWith(db, prepared.value(),
                                    behavior, new HashMap<>())
                            : souther.compiler.partition.InputsRowsRanWith.NONE;
                }
                return read;
            }
        };
    }

    /**
     * Building a row of one behavior through this module's own decoders, and running it.
     *
     * <p>Named rather than written where it is made. Every place a broad failure is caught is
     * licensed one at a time and by name, and a class named by where it stands among the file's
     * anonymous ones moves when anything above it does — so what the licence is about would go on
     * reading as a licence for something else.
     */
    private static final class ARowBuiltAndRun implements Coverages.Probe {

        private final Sig sig;

        private final souther.compiler.partition.MeasuredInput subject;

        private final FixturesAtTheBoundary building;

        private final Generator.Trial trial;

        /**
         * What composes the stand-ins a row built here goes out with.
         *
         * <p>The composer and not one composition of it. What a row stands the dependencies in
         * with differs between the things this behavior is searched for — a point asks nothing of
         * them, a rule asks what the body read — and only the request knows which it is. Held as
         * one answer, every search of this behavior composed its row under the answers of a way
         * that asks nothing, and a caller wanting others put them on afterwards: the row that was
         * run and the row that was built were two rows, and a way whose own answer composes was
         * refused for the generic one that did not.
         */
        private final AnswersForARule answers;
        /**
         * What a statement about the behavior's own input asks of the row, which is how a row is
         * held to the values a statement about an answer was composed for.
         */
        private final StatementsOfAnInput ofTheRow;

        private final Supplier<souther.compiler.partition.InputsRowsRanWith> ranWith;

        private ARowBuiltAndRun(Sig sig, souther.compiler.partition.MeasuredInput subject,
                                StatementsOfAnInput ofTheRow,
                                FixturesAtTheBoundary building, Generator.Trial trial,
                                AnswersForARule answers,
                                Supplier<souther.compiler.partition.InputsRowsRanWith> ranWith) {
            this.ranWith = ranWith;
            this.sig = sig;
            this.subject = subject;
            this.ofTheRow = ofTheRow;
            this.building = building;
            this.trial = trial;
            this.answers = answers;
        }

        @Override
        public List<Generator.BoundaryAttempt> attempt(String label,
                java.util.Map<souther.compiler.partition.RealizationTarget,
                        souther.compiler.numeric.Place> fixing,
                souther.compiler.partition.NumbersAskedFor asking,
                souther.compiler.partition.Reachability.Reaching reaching,
                souther.compiler.partition.AnswersDemanded demands,
                Optional<Generator.RowJudge> judge, LookingForARow looking) {
            Generator.CandidateCheck check =
                    checkAgainst(building, sig).noting(looking::aBuildRanOut);
            try {
                // One per way of standing the dependencies in. Which of them answers what was asked
                // is not something this can tell — where a row goes is read by whoever asked — so
                // all of them go back and none is chosen here.
                // A statement about an answer that also names a number of the input is met by the
                // pair: the number is put at a value, the answer is composed for that, and the row
                // is held to the same value. Which value suits is not known until the answer is
                // composed for it, so each is tried in turn, and the first pair that a row was
                // composed for in every demand is the one taken, with every way of standing the
                // dependencies in that came with it: a row built whole is a row, and another way
                // of standing in that came to nothing beside it takes nothing from it.
                // What the looking for the row leaves undone from here on is said beside what is
                // chosen below, as an attempt of its own ({@link #besideWhatTheLookingLeft}).
                LookingForARow.Mark from = looking.from();
                List<Generator.BoundaryAttempt> nearest = null;
                Nearness nearestNearness = null;
                InputNumbersAnAnswerTurnsOn.Pairs pairs =
                        InputNumbersAnAnswerTurnsOn.of(demands, reaching, answers::subjectOf,
                                ofTheRow);
                for (InputNumbersAnAnswerTurnsOn pinned : pairs.tried()) {
                    List<Generator.BoundaryAttempt> out = new ArrayList<>();
                    // Asked before a way is made, so no way is made that nothing could be spent
                    // on, and none after the first it could not.
                    Iterator<souther.compiler.partition.StandInAttempt> ways =
                            answers.of(demands, pinned.values(),
                                    WhatARowAsks.along(pinned.reaching()), looking).iterator();
                    while (ways.hasNext() && looking.left()) {
                        out.add(Generator.probeFixing(subject, label, fixing, asking,
                                pinned.reaching(), check, ways.next(), trial, judge, looking));
                    }
                    // A row built whole is what this was for, and whether it stands where it was
                    // asked to is the caller's to find by running it: the ways left beside it may
                    // be what it turns out to need.
                    if (out.stream().anyMatch(Adequacy::composedAgainstEverythingAsked)) {
                        return besideWhatTheLookingLeft(out, label, from);
                    }
                    // The pair that came nearest is the one with the most rows built that no judge
                    // refused, and then the most rows built: a refused row says where its run went
                    // and is no row the search was for.
                    if (!out.isEmpty()) {
                        Nearness nearness = Nearness.of(out);
                        if (nearest == null || nearness.compareTo(nearestNearness) > 0) {
                            nearest = out;
                            nearestNearness = nearness;
                        }
                    }
                    // Only the looking having no search for a way in front of it ends the walk over
                    // the pairs: a figure some search ran out of inside is that search's, and the
                    // next pair may need none of what it ran out of. What either left is said
                    // below, apart from whether to go on.
                    if (ways.hasNext()) {
                        break;
                    }
                }
                // No pair composed a row whole. What the pair that came nearest built stays, since
                // the run of a row built short may still say something, and where a figure ended
                // the walk over the pairs with some left unlooked at that is said of the demands
                // that were not composed against, in the account that goes with each attempt: what
                // was built is not replaced by the stop, and the stop is not hidden by what was
                // built.
                List<Generator.BoundaryAttempt> chosen = new ArrayList<>();
                if (nearest != null) {
                    for (Generator.BoundaryAttempt each : nearest) {
                        chosen.add(pairs.someLeftUntried()
                                ? endedBy(each, label, pairs.stoppedBy()) : each);
                    }
                }
                return besideWhatTheLookingLeft(chosen, label, from);
            } catch (LinkageError e) {
                // There is no runtime to link the generated classes against, so nothing can be built
                // to find out what a model admits. Nothing was tried, which is not the same as
                // everything tried being refused, and neither of them says the row cannot be
                // written. Classes that were generated wrongly are not this, and end the run, and
                // nor is a class that failed to initialize.
                EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(e);
                return List.of();
            }
        }

        @Override
        public Iterator<Generator.GeneratedRow> rowsBeside(Generator.GeneratedRow base,
                List<ObservedValue> seen, Generator.RowsBesideBudget spent) {
            return Generator.rowsBeside(base, seen, rowWriting(), ranWith.get(), spent);
        }

        @Override
        public souther.compiler.partition.RowWriting rowWriting() {
            return new souther.compiler.partition.RowWriting(subject, checkAgainst(building, sig));
        }

        @Override
        public RowAsRead read(souther.compiler.partition.RowToRun row) {
            try {
                return RowAsRead.of(sig, building, trial, row);
            } catch (LinkageError e) {
                // The same, asked by reading a row through them — answered as a row nothing built,
                // which is not a row seen to stand somewhere else.
                EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(e);
                return RowAsRead.nothingRead();
            }
        }
    }


    /**
     * {@code chosen}, and beside it one attempt that stopped at what the looking for the row left
     * undone since {@code from}, where it left anything.
     *
     * <p>Beside them and not written onto them. What was chosen is one of several attempts, and a
     * figure written onto it would be lost with every attempt a choosing above passes over; a
     * proof among them is a proof over the ways looked at, and the stop beside it is what keeps it
     * from being taken for one over the ways that were not. One, for the whole of what was left:
     * the ways left are not each an attempt.
     */
    static List<Generator.BoundaryAttempt> besideWhatTheLookingLeft(
            List<Generator.BoundaryAttempt> chosen, String label, LookingForARow.Mark from) {
        // A figure an attempt chosen already says it stopped at is not said a second time.
        LeftUndone all = from.leftAt();
        Set<CompositionBudget> left = new HashSet<>(all.figures());
        for (Generator.BoundaryAttempt each : chosen) {
            if (each instanceof Generator.BoundaryAttempt.Stopped stopped) {
                left.removeAll(stopped.met().figures());
            }
        }
        List<Generator.BoundaryAttempt> out = new ArrayList<>(chosen);
        if (!left.isEmpty()) {
            out.add(new Generator.BoundaryAttempt.Stopped(
                    new Generator.UnresolvedCombination(List.of(label),
                            Generator.UnresolvedCombination.Reason.wordFor(left)),
                    CompositionShortfall.of(left), CompositionAccount.NOTHING));
        }
        // And neither is a build that ran out, where an attempt says something was left untried.
        Generator.UnresolvedCombination.Reason untried =
                Generator.UnresolvedCombination.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED;
        if (all.aBuildRanOut() && out.stream().noneMatch(each ->
                each instanceof Generator.BoundaryAttempt.NoRow none
                        && none.why().reason() == untried)) {
            out.add(new Generator.BoundaryAttempt.Unresolved(
                    new Generator.UnresolvedCombination(List.of(label), untried),
                    CompositionAccount.NOTHING));
        }
        return List.copyOf(out);
    }

    /**
     * {@code attempt} with a figure said to be why the statements that name a number of the input
     * were not composed against.
     *
     * <p>A row it built stays as it is, with the account saying so. What came to no row is a
     * search a figure ended, and is said in the word such a search has always come back with.
     */
    private static Generator.BoundaryAttempt endedBy(Generator.BoundaryAttempt attempt,
                                                     String label,
                                                     Set<CompositionBudget> figures) {
        CompositionAccount said =
                attempt.unrepresented().sayingAFigureEndedTheLookingOverNumbers(figures);
        return attempt instanceof Generator.BoundaryAttempt.Unresolved
                ? new Generator.BoundaryAttempt.Stopped(
                        new Generator.UnresolvedCombination(List.of(label),
                                Generator.UnresolvedCombination.Reason.wordFor(figures)),
                        CompositionShortfall.of(figures), said)
                : attempt.withAccount(said);
    }

    /**
     * How near the attempts of one pair of numbers came: first by the rows built that no judge
     * refused, then by whether some search a figure stopped is among them, then by the rows built.
     * Compared in turn, since the number of attempts differs from pair to pair and no weight of
     * one count makes the next a tie-break for every pair. A search a figure stopped is what a
     * pair of rows all refused must not hide.
     */
    record Nearness(long reached, boolean stoppedShort, long built)
            implements Comparable<Nearness> {

        static Nearness of(List<Generator.BoundaryAttempt> attempts) {
            return new Nearness(
                    attempts.stream().filter(Adequacy::builtAndNotRefused).count(),
                    attempts.stream().anyMatch(Generator.BoundaryAttempt::stoppedShort),
                    attempts.stream().filter(Generator.BoundaryAttempt.Built.class::isInstance)
                            .count());
        }

        @Override
        public int compareTo(Nearness other) {
            int byReached = Long.compare(reached, other.reached);
            if (byReached != 0) {
                return byReached;
            }
            int byStopped = Boolean.compare(stoppedShort, other.stoppedShort);
            return byStopped != 0 ? byStopped : Long.compare(built, other.built);
        }
    }

    /**
     * Whether a row was built that no judge refused and nothing asked of an answer was left
     * uncomposed. A row refused is a row built and is no reason to stop: the next pair of numbers
     * may reach a row the judge accepts.
     */
    static boolean composedAgainstEverythingAsked(Generator.BoundaryAttempt attempt) {
        return builtAndNotRefused(attempt)
                && attempt.unrepresented().onAnAnswer().isEmpty();
    }

    private static boolean builtAndNotRefused(Generator.BoundaryAttempt attempt) {
        return attempt instanceof Generator.BoundaryAttempt.Built built && !built.refused();
    }

    /**
     * A subject of one position for what one dependency answers.
     *
     * <p>Made here because this is where a behavior's input is read and paired with what is
     * measured at it, and a second maker of a reading would be free to read the same declarations
     * another way. What it stands for is not an input — it is what a row pins a dependency to — and
     * it is read by the composer of one value and by nothing else.
     *
     * <p>Named by what no source can write, because nothing outside the composer reads the name: a
     * spelling an author could also write would turn up in a message about their model as a
     * position they never declared.
     *
     * <p>What the declarations it opens have already been read as is borrowed from the reading of
     * the behavior's own input, which is the reading this is being composed beside. Started afresh,
     * every declaration the answer's type reaches would be read again once per rule of the body.
     *
     * <p>Null where the module did not build far enough to say how a declaration is read, which is
     * a value nothing composes rather than a value composed out of less.
     */
    private static AnswerSubjects.Standing standingFor(
            Db db, String module, souther.compiler.partition.MeasuredInput beside,
            souther.compiler.types.Type answers) {
        RuleReadingSource reading = Shapes.ruleReading(db, module).value();
        souther.compiler.check.ReadingPolicy policy = db.ask(new Front.Reading()).value();
        if (reading == null || policy == null) {
            return null;
        }
        souther.compiler.inputs.InputReading read = souther.compiler.inputs.InputDomain.of(
                List.of(new souther.compiler.inputs.InputDomain.Parameter(ANSWER, null, answers)),
                RuleReadingContext.of(reading, policy, beside.machines(), Front.dayOf(db)),
                new Shapes.CountedElsewhere(db), InputDemand.NONE,
                // An answer, which no row stands anything in for.
                Membership.none()).reading(reading);
        return new AnswerSubjects.Standing(souther.compiler.partition.MeasuredInput.of(ANSWER,
                read, souther.compiler.partition.Partitions.of(ANSWER, read, policy)),
                StatementsOfAnInput.of(read));
    }

    /**
     * One subject per dependency, made once for the behavior.
     *
     * <p>Once and not once per way through the body. What a dependency answers does not depend on
     * which rule a row is being composed for, and a subject made per rule reads every declaration
     * that answer reaches once for every rule — which is the reading of one type done as many times
     * as the body has ways.
     *
     * <p>Without an entry for a dependency whose answer no position stands at, which is what a
     * composer reads as a value it cannot make.
     */
    private static Map<ValueName.Behavior, AnswerSubjects> standingForEach(
            Db db, String module, souther.compiler.partition.MeasuredInput beside,
            RequiredDependencies requires) {
        Map<ValueName.Behavior, AnswerSubjects> out = new LinkedHashMap<>();
        for (RequiredDependencies.Required each : requires.inOrder()) {
            // A union of cases is no position's shape, so what a value of it is, is a value of one
            // of its cases — and each of those is a type a position stands at. Read as one subject
            // apiece rather than refused, since a row standing nothing in for such a dependency is
            // a row nothing applies.
            if (each.signature().out() instanceof BoundaryOutput.Cases cases) {
                Map<souther.compiler.types.TypeSymbol, AnswerSubjects.Standing> byCase =
                        new LinkedHashMap<>();
                List<souther.compiler.types.TypeSymbol> ordered =
                        cases.members().stream().sorted().toList();
                // In the order the cases themselves come in, which is the one a case carries and
                // not the one a set happened to hold them in. A way that says nothing about which
                // case an answer is takes the first, so where that order is a set's, one run
                // composes one case and the next composes another — and a block that offers
                // different rows for one model twice is one nobody can read against the last.
                for (souther.compiler.types.TypeSymbol member : ordered) {
                    AnswerSubjects.Standing standing = standingFor(db, module, beside,
                            new souther.compiler.types.Type.Ref(member));
                    if (standing != null) {
                        byCase.put(member, standing);
                    }
                }
                if (!byCase.isEmpty()) {
                    out.put(each.dependency(), new AnswerSubjects(null, ordered, byCase));
                }
                continue;
            }
            AnswerSubjects.Standing standing =
                    standingFor(db, module, beside, each.signature().out().type());
            if (standing != null) {
                out.put(each.dependency(), new AnswerSubjects(standing, List.of(), Map.of()));
            }
        }
        return java.util.Collections.unmodifiableMap(out);
    }

    /** What the reading of a dependency's answer calls the whole of it. */
    private static final String ANSWER = "$answer";

    /**
     * Every behavior's lines, for a caller whose question is about the module.
     *
     * <p>Aggregation and nothing else: it asks the behavior's own question once per behavior and
     * puts the answers in a map. Nothing is worked out here that is not worked out there, which is
     * what keeps a caller that wants the module from being a second reading of it.
     */
    public static Map<String, List<BorderAssessment>> boundariesOf(Db db, String module) {
        return byBehavior(db, module, name -> new Boundaries(module, name));
    }

    /** What the rows fix of the weights of each computation, for every behavior of the module. */
    public static Map<String, List<TiltOfADerivedValue>> weightsOf(Db db, String module) {
        return byBehavior(db, module, name -> new Weights(module, name));
    }

    /**
     * The lines each behavior was measured at, as the measurement read them.
     *
     * <p>{@link BoundaryReadings} without the measure beside each answer, for a caller asking what
     * the lines are rather than how far the reading that found them got. The measurement's reading
     * of them, which is what the name says: the level becomes a reading here, where the question is
     * put, and what a caller wanting the other one asks for is {@link #searchedBoundariesOf}.
     */
    public static Map<String, List<BorderAssessment>> readingsOf(Db db, String module) {
        Map<String, Measure<List<BorderAssessment>>> lines =
                db.ask(new BoundaryReadings(module, linesAskedOf(db))).value();
        if (lines == null) {
            return null;
        }
        Map<String, List<BorderAssessment>> out = new LinkedHashMap<>();
        lines.forEach((behavior, read) -> out.put(behavior, read.made().orElseGet(List::of)));
        return java.util.Collections.unmodifiableMap(out);
    }

    /**
     * What a generation comes to where writing a row could not answer a finding, or null where one
     * could.
     *
     * <p>The one place that says which findings a row is an answer to. Two readers ask it and they
     * ask at different times: a generation asks by producing an outcome for every finding, and
     * somebody deciding whether to offer an author the work asks before anything is composed,
     * because composing is what costs. Written twice, the two would come apart the day a strategy
     * was written for a subject that had none — the offer staying quiet about work that was waiting,
     * or made for work nothing can do.
     *
     * <p>Null and not an arm of the outcome. "A row could answer this" is not something a generation
     * comes to; it is the absence of a reason it could not, and the answer itself takes the
     * generation.
     *
     * <p>Exhaustive with no {@code default}, so a subject added to a finding is decided here rather
     * than inheriting whichever answer sat under a catch-all.
     */
    public static GenerationOutcome whereNoRowCouldAnswer(About about) {
        return switch (about) {
            // A row stands at a line whoever the line is owed to, so a line a declaration is owed
            // is answered here the way a line a body drew is. Whether anything composes that row is
            // the other question and is the generation's ({@link #accountFor});
            // answered here, the two would be one and a reader asking whether a row could settle
            // this would be told what the search happens to be arranged to do.
            // A combination of the body's decisions is answered here too: the search looks for one
            // at a cell of the group that states it, and what it came to is the generation's.
            case About.APointOfABorder _, About.APointOfADeclaredBorder _,
                 About.ACaseNoRowAppliesItTo _, About.AClassNoRowIsIn _,
                 About.AnArmNoRowGoesThrough _, About.ACombinationOfTwoClassesNoRowIsIn _,
                 About.ACombinationNoRowMakes _ -> null;
            // A combination of two classes: a row that sits in both is a row, and what composes one
            // is the search a class goes through with both positions held instead of one. What
            // became of it is that search's answer and is read where the rows are.
            // A row is written and is waiting for its answer, at an arm or on its own. What is left
            // is the answer, which is the author's to write and nothing a search can compose; a row
            // offered for either would be a second row for a question already written down.
            case About.ARowAtAnArmAwaitsItsAnswer _, About.AnUnansweredRow _ ->
                    new GenerationOutcome.NotApplicable(GenerationOutcome.NotApplicable.Reason
                            .A_ROW_HERE_IS_WAITING_FOR_ITS_ANSWER);
            case About.ACaseNoRowExpects _ -> new GenerationOutcome.NotSupported(
                    GenerationOutcome.NotSupported.Reason.NO_STRATEGY_FOR_AN_OUTPUT_CASE);
            case About.ATiltOfADerivedValueNoRowShows _ -> new GenerationOutcome.NotSupported(
                    GenerationOutcome.NotSupported.Reason.NO_STRATEGY_FOR_A_WEIGHT);
            // A row does answer this: one the model refuses within reach of the rows it keeps, or
            // one it keeps at or past the rows it refuses. What became of the search for one is the
            // reading's to say and is read where the lines are ({@link ARowTellingTheLinesApart}).
            case About.ALineTheRowsDoNotTellFromAnother _ -> null;
            // A row stands here and the search that settled the rule composed it, so what became
            // of it is that search's answer and is read where the rows are ({@link #atRule}).
            case About.ARuleNoRowTakes _ -> null;
            // A row the rewrite answers differently on is what tells it apart, and what composes
            // one is the search the measure ran; what became of it is read where the rows are.
            case About.ARewriteNoRowTellsApart _ -> null;
            // What the rows were seen doing rather than what they owe.
            case About.ACaseNothingWasSeenToProduce _ ->
                    new GenerationOutcome.NotApplicable(GenerationOutcome.NotApplicable
                            .Reason.AN_ACCOUNT_OF_WHAT_THE_ROWS_DID);
            // What the model says, read to the end. A row does not change it.
            case About.APositionNoLineDivides _, About.AStepThatMayStopARun _,
                 About.AStepWhoseStopIsNotShown _ ->
                    new GenerationOutcome.NotApplicable(GenerationOutcome.NotApplicable
                            .Reason.A_FACT_ABOUT_THE_MODEL);
            // <b>Asked of the finding and not read off which kind it is.</b> The two reasons here
            // are the same distinction this compiler makes everywhere else — a shortfall of ours
            // against something the model states — and a finding about something with no line
            // carries both halves. Listed by kind, every rule with no line was a measure we could
            // not make, including the ones we read from end to end and understood, and a build was
            // told its own model's silence was our failure to read it.
            case About.OfSomethingNotRead notRead -> new GenerationOutcome.NotApplicable(
                    notRead.finding().readingStopped()
                            // A row would answer a question nothing asked, and offering one would
                            // be reporting our own shortfall as the author's work.
                            ? GenerationOutcome.NotApplicable.Reason.NOTHING_WAS_MEASURED
                            // The rule was read to the end and draws no line. Nothing is missing
                            // and no row anybody writes changes what it states.
                            : GenerationOutcome.NotApplicable.Reason.A_FACT_ABOUT_THE_MODEL);
            case About.APositionWhoseRulesWereNotReached _,
                 About.APositionReadWiderThanItsRules _, About.AQuestionNothingAnswered _ ->
                    new GenerationOutcome.NotApplicable(GenerationOutcome.NotApplicable
                            .Reason.NOTHING_WAS_MEASURED);
        };
    }

    /**
     * Every behavior's rows, for a caller printing a block for the module.
     *
     * <p>Aggregation, as {@link #boundariesOf} is. What a generation costs is paid per behavior it
     * is asked about, so a caller wanting one behavior's rows does not have every behavior's
     * searched to get them — which is what an editor offering to write the rows one behavior does
     * not cover was paying.
     *
     * <p>In the order the module declares them, because the block printed from this is read against
     * the one before it.
     */
    public static Map<String, Filling> generatedOf(Db db, String module) {
        CheckSurface prepared =
                db.ask(new Shapes.CheckSurface(module, WITH_ITS_ROWS)).value();
        if (prepared == null) {
            return null;
        }
        Map<String, Filling> out = new LinkedHashMap<>();
        for (Hir.BehaviorDef behavior : prepared.behaviors()) {
            if (!(behavior instanceof Hir.SpecBehavior spec)) {
                continue;
            }
            Filling filled = db.ask(new Generated(module, spec.name())).value();
            if (filled != null) {
                out.put(spec.name(), filled);
            }
        }
        return Ordered.map(out);
    }

    /**
     * The rows the module's declarations are owed, one answer per point of each authored line.
     *
     * <p>Beside {@link #generatedOf}, which answers per behavior. A line an {@code invariant} drew is
     * not any behavior's, so a walk over the behaviors answers for every finding but those — and a
     * block that printed only what it managed would read as though it had filled everything, which
     * is the whole reason a disposition is kept beside each finding rather than dropped.
     *
     * <p><b>A search over the readings and not a fold of them.</b> A row is composed by walking one
     * behavior's inputs and the line is owed once over every behavior carrying the type, so the
     * readings are walked in the order the module declares them and the walk stops at the first that
     * composed a row (issue #1076). A reading that composes nothing is not the line composing
     * nothing: a record narrowing the position may refuse the value the line names where a plain
     * field takes it.
     *
     * <p>Which readings are walked is {@code scope}'s to say, and it settles the lines this is about
     * as well: a line no reading the request admits carries is not a question this was put. The
     * work is done here rather than in a key of its own, because what it costs is
     * {@link BoundarySearch} — which is keyed, so a reading is searched once however many lines are
     * resolved from it, and a request about one behavior spends nothing on the rest.
     */
    public static BorderAccount accountFor(Db db, String module, GenerationScope scope) {
        List<BorderObligationPointAssessment> points =
                db.ask(new Obligations(module, scope, OFFERED_ROWS_READ_AS)).value();
        java.util.SequencedMap<souther.compiler.partition.BorderObligationPoint,
                BorderAccount.Answer> resolved = new LinkedHashMap<>();
        RuleReadingSource ruleReading = Shapes.ruleReading(db, module).value();
        souther.compiler.check.ReadingPolicy policy = db.ask(new Front.Reading()).value();
        if (points == null || ruleReading == null || policy == null) {
            return new BorderAccount(module, scope, resolved);
        }
        // One world for every point below, since every declaration a point is owed to is read in
        // it.
        RuleReadingContext declaring =
                RuleReadingContext.of(ruleReading, policy, db.readings(), Front.dayOf(db));
        // What the declarations wrote their lines on, for the points that have a declaration.
        // Reading a declaration costs no search, so an account of one behavior pays nothing here
        // for the rest of the module; what it would pay for is asking the declarations' own
        // account, which is built from every reading there is.
        Map<TypeSymbol, souther.compiler.check.DeclaredBorders> declarations = new LinkedHashMap<>();
        for (BorderObligationPointAssessment debt : points) {
            // A point this module answers for nothing at: a line owed to declarations elsewhere,
            // whose values this module's are held to and whose row is somebody else's to write.
            // Which is the attribution's answer and no second reading of it.
            if (!debt.keptBy(module)) {
                continue;
            }
            // Which lines this request is about, settled once and here. A line no reading the
            // request asked about carries is not a question this was put — read further down, a
            // renderer would be deciding a second time what the request had already decided.
            if (debt.carriedBy().stream().noneMatch(scope::admits)) {
                continue;
            }
            resolved.put(debt.point(), new BorderAccount.Answer(debt,
                    debt.id().owedToTheDeclaration().isPresent()
                            ? axisOf(debt.id(), declarations, Shapes.publishedDeclarations(db),
                                    Shapes.declarationCitations(db), declaring)
                            : null,
                    PointResolver.resolveAt(debt.owed(), List.copyOf(debt.met().keySet()),
                            reading -> readingOf(db, module, scope, debt, reading))));
        }
        return new BorderAccount(module, scope, resolved);
    }

    /**
     * The rows one request is offered, from the two searches that compose them.
     *
     * <p>Both halves and one answer. A behavior's own rows and the rows a declaration's line is owed
     * are asked for in two ways and are work for one person, so which rows go out is settled here
     * rather than wherever they are printed — and the joining of them is a question about the work
     * rather than a step of the layout.
     *
     * <p>Here rather than in a key of its own, for the reason the two aggregations above are: what a
     * generation costs is paid by {@link Generated} and {@link BoundarySearch}, which are keyed, so
     * nothing is searched twice however many times this is asked. What identifies the question is
     * the request, and it is a value the caller states.
     */
    public static Offering offeredFor(Db db, OfferingRequest request) {
        Map<String, Filling> generated;
        if (request.scope() instanceof GenerationScope.Behavior one) {
            // One behavior, asked about on its own. Generating rows searches the pair space and
            // composes values at the edges, and a caller that named a behavior would otherwise pay
            // for every other behavior of the module to find out about the one it asked for.
            Filling only = db.ask(new Generated(request.module(), one.name())).value();
            generated = only == null ? Map.of() : Map.of(one.name(), only);
        } else {
            generated = generatedOf(db, request.module());
        }
        if (generated == null) {
            return null;
        }
        // And what the module's own declarations are owed, which is no behavior's and so is in none
        // of the fillings above. Asked whenever rows are, because what a declaration's line is owed
        // is an obligation of the same account as the rest.
        BorderAccount account = accountFor(db, request.module(), request.scope());
        Composition composed = Composition.composed(request,
                Composition.within(generated, account,
                        db.ask(new Front.Adequacy()).value().generation().rowLimit()),
                account);
        // And then only the rows whose going would cost the offering something. A candidate is
        // composed for one thing and the positions that thing does not name hold whatever the row
        // has to hold, so a row composed for one item can stand where another item asks — and the
        // two went out as two pieces of work because nothing asked what an offered row settles.
        Settlements table = Settlements.of(db, composed);
        Set<RowKey> covering = new LinkedHashSet<>(table.keeping());
        Set<RowKey> kept = new LinkedHashSet<>(covering);
        // And the rows that try a behavior with what the rows of its callees are given. They are
        // composed for no item, so what the reduction keeps is what an item needs and these stay
        // beside it: the offering is the work the model is owed and the inputs its author has
        // already reached for. A seed the reduction kept anyway is owed, so only the ones it
        // would have dropped are suggestions.
        Set<RowKey> seeded = composed.seeded();
        composed.rowsByBehavior().values().forEach(rows -> rows.stream()
                .map(OfferedRow::key).filter(seeded::contains).forEach(kept::add));
        Set<RowKey> suggestions = new LinkedHashSet<>(kept);
        suggestions.removeAll(covering);
        // And what the rows that are left answer, which is what the block may not say nothing
        // offers. A row composed for one thing standing where another asks is the whole of this,
        // and a note printed over it would send a person after work that is already in front of
        // them.
        Set<ObligationIdentity> answered = new LinkedHashSet<>();
        for (ObligationIdentity item : table.requested()) {
            if (covering.stream().anyMatch(row -> table.at(row, item).settles())) {
                answered.add(item);
            }
        }
        // And where the row a person is handed stands on each line it answers. Asked of the table
        // after the reduction, because that is when it is settled: a row that tells two lines apart
        // answers the line whoever it was composed for, so the row composed for it is not always
        // the one that goes out. And of the rows that cover and not of all that go out: a
        // suggestion owes nothing, so no line is shown at one, and the answer above is the same
        // either way because the reduction keeps whatever settles.
        return composed.keeping(kept, suggestions, answered, table.shownFor(covering));
    }

    /**
     * What composes the stand-ins for one behavior's rows, or nothing where the module did not
     * build far enough to say what it requires.
     *
     * <p>The composer and not a composition. What a row stands the dependencies in with depends on
     * what the thing it is composed for asks of them, and that is the request's — so this is asked
     * once for the behavior and each search hands it its own demand. Made per demand instead, every
     * asker would read the declarations again for the part of the answer that does not vary: which
     * dependencies there are, and where a value for each is read.
     *
     * @param building what each value composed is built against, or null where nothing is
     */
    private static AnswersForARule answering(Db db, String module, String behavior,
                                             souther.compiler.partition.MeasuredInput subject,
                                             FixturesAtTheBoundary building) {
        return answering(db, module, behavior, subject,
                answered -> checkOfAnAnswer(building, answered));
    }

    /** The same, every value composed being put through what {@code checking} says of its type. */
    static AnswersForARule answering(Db db, String module, String behavior, MeasuredInput subject,
                                     Function<BoundaryOutput, Generator.CandidateCheck> checking) {
        RequiredDependencies requires = RequiredDependencies.of(db, module, behavior);
        // What the module states for its dependencies, which is the environment a row is composed
        // inside. Absent where resolution did not reach the blocks, and a row composed as though
        // the module stated none would write over a table it was about to be pasted beside.
        FakeTables blocks = db.ask(new Names.FakeTables(module, WITH_ITS_ROWS)).value();
        return requires == null || blocks == null ? null
                : new AnswersForARule(requires, standingForEach(db, module, subject, requires),
                        blocks, mostValuesOfParameters(db, module, requires), checking);
    }

    /**
     * How many values each parameter of each required dependency takes at most, -1 where nothing
     * bounds them or the module's reading of types was not reached.
     */
    private static Map<ValueName.Behavior, List<Long>> mostValuesOfParameters(
            Db db, String module, RequiredDependencies requires) {
        Answer<RuleReadingSource> reading = Shapes.ruleReading(db, module);
        TypeCardinality.Counts counted = new Shapes.CountedElsewhere(db);
        Map<ValueName.Behavior, List<Long>> most = new LinkedHashMap<>();
        for (RequiredDependencies.Required each : requires.inOrder()) {
            List<Long> ofEach = new ArrayList<>();
            for (Type parameter : each.signature().inputTypes()) {
                ofEach.add(reading.present()
                        ? TypeCardinality.mostValues(parameter, reading.value(), counted) : -1L);
            }
            most.put(each.dependency(), ofEach);
        }
        return most;
    }

    /**
     * What one behavior's reading of one line holds at one of its points.
     *
     * <p>Asked of {@link BoundarySearch} and never of the measurement. The two are both called an
     * attempt and they answer different questions: a measurement builds a value where the level asks
     * it to, and says whether the point exists; a generation is asked afterwards and composes the
     * row an author is offered. Read from the measurement, a build at {@code witness} composes
     * nothing, and a block that had just printed a row would say nothing offers one.
     *
     * <p>Asked only where the scope admits the behavior, so a request about one behavior spends
     * nothing on the rest — which is what a search per reading was costing an editor.
     *
     * <p>One reading and never a behavior's. A behavior carrying the type at two positions meets
     * the line twice, and what a search of one of them came to is a fact about that position — the
     * rules reaching it, the values its decoder took. Folded to one answer per behavior, the second
     * position's was dropped and which one survived was whichever the search walked first.
     */
    static PointResolver.ReadingEvidence readingOf(
            Db db, String module, GenerationScope scope, BorderObligationPointAssessment debt,
            BorderObligationPointAssessment.Reading reading) {
        if (!scope.admits(reading.behavior())) {
            return new PointResolver.ReadingEvidence.OutOfScope();
        }
        // A reading not tied to the point has nothing to say about a row there: a row its own
        // search found stands where a caller's choice turns, which is not shown to be the point.
        // Each other reading is searched at its own place, which is the point as that reading has
        // it.
        if (!(debt.seatOf(reading) instanceof ReadingSeat.At(DomainPoint role))) {
            return new PointResolver.ReadingEvidence.NoAnswer();
        }
        List<BorderAssessment> searched =
                db.ask(new BoundarySearch(module, reading.behavior())).value();
        if (searched == null) {
            return new PointResolver.ReadingEvidence.NoAnswer();
        }
        // The same line, found in the search's own reading of this behavior by the line itself. A
        // border is a value, so this is the reading the debt was made from and not one that happens
        // to look like it — and where a behavior holds the line twice `owedAt` refuses rather than
        // choosing, which is the same refusal the debt's own readings are built under.
        souther.compiler.partition.Border line = debt.met().get(reading).border();
        if (!(BorderAssessment.owedAt(searched, line, role) instanceof ItemAssessment.Owed here)) {
            throw new IllegalStateException("a reading owing nothing at a point its line owes one"
                    + " at: " + debt.point() + " at " + reading);
        }
        if (!here.searches().ran()) {
            // The search answered about this behavior and looked for nothing here, at a point the
            // line says is worth searching. That is the search and the debt disagreeing about one
            // point rather than evidence of anything, and a state read as either would report our
            // own bookkeeping as an answer about the line.
            throw new IllegalStateException("nothing was searched for at " + debt.point()
                    + ", which the line says is worth searching, at " + reading);
        }
        return new PointResolver.ReadingEvidence.Searched(here.searches());
    }

    /** The same, with a value composed at every point worth one — which is a request, and costs what
     *  {@link BoundarySearch} costs. */
    public static Map<String, List<BorderAssessment>> searchedBoundariesOf(Db db, String module) {
        return byBehavior(db, module, name -> new BoundarySearch(module, name));
    }

    private static <T> Map<String, List<T>> byBehavior(
            Db db, String module, java.util.function.Function<String, Key<List<T>>> asked) {
        CheckSurface prepared =
                db.ask(new Shapes.CheckSurface(module, WITH_ITS_ROWS)).value();
        if (prepared == null) {
            return null;
        }
        Map<String, List<T>> out = new LinkedHashMap<>();
        for (Hir.BehaviorDef behavior : prepared.behaviors()) {
            if (!(behavior instanceof Hir.SpecBehavior spec)) {
                continue;   // a composition's inputs are its first stage's, measured there
            }
            List<T> lines = db.ask(asked.apply(spec.name())).value();
            if (lines != null) {
                out.put(spec.name(), lines);
            }
        }
        return Ordered.map(out);
    }

    /**
     * The measurement a row of one behavior is read against, asked of the store by name.
     *
     * <p>For a reader that holds a row and not a search. A row a declaration's line is owed is
     * composed by whichever reading could compose it, and that behavior need not be one anything
     * else was asked about — so what it takes to read the row is asked for here rather than taken
     * off an answer about generating rows, which such a behavior has none of.
     *
     * <p>Null where the behavior is not one this module declares with an input of its own, or
     * where its input has no reading — which is a behavior nothing measured rather than one
     * measured into nothing.
     */
    static souther.compiler.partition.MeasuredInput subjectOf(Db db, String module,
                                                              String behavior) {
        CheckSurface prepared =
                db.ask(new Shapes.CheckSurface(module, WITH_ITS_ROWS)).value();
        if (prepared == null) {
            return null;
        }
        Hir.SpecBehavior spec = specOf(prepared, behavior);
        return spec == null ? null : subjectOf(db, module, spec);
    }

    /**
     * The numbering a run of {@code module}'s classes is read under.
     *
     * <p>Asked of the check that holds the bodies, which is where a module's numbering is derived.
     * A module whose bodies were not read has none, and none is what comes back — not a numbering
     * of nowhere standing in for it. Such a stand-in is a numbering some other module's places
     * would be read under, and every reader that aligned against it would be told its recordings
     * were of somewhere else; what a reader without a numbering has is no account of any run, which
     * is what each of them says.
     *
     * <p><b>For a caller that wants the numbering and nothing else.</b> Several of the keys here
     * read the checked bodies for other things beside it — what a behavior's body is, what its
     * elements bind, whether the bodies came back at all — and those take the numbering off the
     * value they are already holding. This is the same route rather than a second one, and calling
     * it from there would be asking the store for something in hand.
     *
     * <p>The check owns the numbering, so this reads the numbering it issued. What a plan adds is
     * where each place is in the bodies, which a caller reading a recorded number back as a place
     * does not use — and deriving one for it walks every body of the module to say nothing more.
     */
    static Optional<SiteNumbering> numberingOf(Db db, String module) {
        Bodies.Elaborated checked = db.ask(new Bodies.Observable(module, WITH_ITS_ROWS)).value();
        return checked == null ? Optional.empty()
                : Optional.of(SiteNumbering.of(checked.numberingIdentity()));
    }

    /** The behavior of that name that has inputs of its own, or null. A composition's inputs are its
     *  first stage's and are divided there. */
    static Hir.SpecBehavior specOf(CheckSurface prepared,
                                   String name) {
        for (Hir.BehaviorDef each : prepared.behaviors()) {
            if (each instanceof Hir.SpecBehavior spec && spec.name().equals(name)) {
                return spec;
            }
        }
        return null;
    }

    /**
     * Every line each of a module's behaviors met, and how far the reading that found them got.
     *
     * <p>Where the lines a behavior was read at are kept. Two accounts are made from these — what a
     * behavior is owed a row for ({@link PartitionEvidence}) and what a module's declarations
     * are ({@link DeclaredBorders}) — and what a report shows of a border whole is this: a block
     * accounts for a border's four points whosever they are, which is a different question from
     * whose debt each of them is.
     *
     * <p>Which reading of the lines this is is the caller's to state and is part of what identifies
     * the question ({@code reading}). The two answer differently about the same point — one holds it
     * as something nothing has shown anything about, the other as a row this model is owed — so a
     * key that left it out would be one question with two answers, settled by whatever the build
     * happened to be measuring at.
     */
    public record BoundaryReadings(String name, HowALineIsRead reading)
            implements Key<Map<String, Measure<List<BorderAssessment>>>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, Measure<List<BorderAssessment>>>> compute(Db db) {
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            if (!prepared.present() || !sigs.present()) {
                return Answer.absent();
            }
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            return answerEveryBehavior(prepared.value(),
                    behavior -> chosen(db, name, behavior.name())
                            ? linesReadIn(db, name, behavior, sigs.value(), readInputs, reading)
                            : BoundaryDerivation.notAsked());
        }
    }

    /**
     * The lines one behavior was read at, and how far that reading got.
     *
     * <p>What a reading is, asked of one behavior rather than of a map over the module, so that a
     * caller may ask about the behaviors its question is about.
     *
     * <p>{@code reading} says which of the two answers about the lines is wanted, and composing one
     * is a decoder run at every point and the whole cost of a search. Which lines there are does not
     * turn on it: a point is read wherever the model carries the rule whether or not anybody composed
     * a value there. That is what lets a caller learn that a point has a reading in a behavior it is
     * not going to search — and a caller that skipped the behavior instead would be told the point
     * has one reading and that its walk of it saw everything.
     */
    static Measure<List<BorderAssessment>> linesReadIn(Db db, String name, Hir.BehaviorDef behavior,
            Map<String, Sig> sigs, Map<String, InputDomain> readInputs, HowALineIsRead reading) {
        if (!(behavior instanceof Hir.SpecBehavior spec)) {
            return BoundaryDerivation.noSubject();   // measured at its stages, not here
        }
        if (BoundaryForMeasurement.of(sigs, readInputs, spec)
                instanceof BoundaryForMeasurement.NotDerived why) {
            // No boundary to read the rules at, so the lines are a measure that was asked for and
            // could not be finished rather than a model that draws none.
            return why.failed(spec.name());
        }
        souther.compiler.partition.Partitions.Partitioning divided =
                db.ask(new Divided(name, spec.name())).value();
        if (divided == null) {
            throw new IllegalStateException("`" + spec.name() + "` has a signature and a reading"
                    + " of its input, and no reading of what the model divides it into");
        }
        List<BorderAssessment> read = switch (reading) {
            case VALUES_COMPOSED -> db.ask(new BoundarySearch(name, spec.name())).value();
            case THE_RULES_ALONE -> db.ask(new Boundaries(name, spec.name())).value();
        };
        if (read == null) {
            throw new IllegalStateException("`" + spec.name() + "` has a reading of what"
                    + " the model divides it into, and no answer about the lines that"
                    + " reading drew");
        }
        WeakeningSet weightsNotDecided = WeakeningSet.none();
        List<TiltOfADerivedValue> weights = db.ask(new Weights(name, spec.name())).value();
        if (weights != null) {
            for (TiltOfADerivedValue each : weights) {
                weightsNotDecided = weightsNotDecided.union(each.notDecided(spec.name()));
            }
        }
        return BoundaryDerivation.of(read, weightsNotDecided, divided.borderClosure(),
                divided.inputIsEmpty());
    }

    /**
     * What the rows established about every line one behavior's rules drew.
     *
     * <p>The one authority on a boundary. Whether a row sits at it and whether a row could sit at it
     * were established in two places under two sets of rules — the report read one, the generator read
     * the other — and the two disagreed about the same line: a boundary the report declined to name
     * because a row had gone unread was one the generator handed to an author anyway, and a boundary
     * the projection could not promise was one the generator had already built a value for and thrown
     * the answer away.
     *
     * <p>Nothing is composed here. What a value put through this module's decoders settles is
     * {@link BoundarySearch}'s, which reads this and adds to it — so what everybody pays for is the
     * reading, and what costs a decoder run for each point it settles is paid by whoever asked for it.
     *
     * <p>The lines alone, without how far the reading that found them got. What holds the two
     * together is {@link BoundaryReadings}, and everything that accounts for rows reads that.
     */
    public record Boundaries(String name, String behavior)
            implements Key<List<BorderAssessment>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<BorderAssessment>> compute(Db db) {
            LineReadings readings = db.ask(new Readings(name, behavior)).value();
            return readings == null ? Answer.absent() : Answer.of(Coverages.merged(readings));
        }
    }

    /**
     * What the rows fix of the weights of each computation of a value derived from several
     * positions that this behavior's rules cut at several places.
     *
     * <p>Beside {@link Boundaries} and read off the same readings, and not off the lines they
     * folded into: a computation is owed its weights whether or not a border of it was drawn, and
     * which computations those are was decided by the partition, once.
     */
    public record Weights(String name, String behavior)
            implements Key<List<TiltOfADerivedValue>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<TiltOfADerivedValue>> compute(Db db) {
            LineReadings readings = db.ask(new Readings(name, behavior)).value();
            return readings == null ? Answer.absent() : Answer.of(readings.tilts());
        }
    }

    /**
     * Whether the runs of rows get past the body of a behavior, whatever its inputs hold: what its
     * callers are told of it ({@link souther.compiler.check.BehaviorAnswers#rowsRunsGetPast}).
     *
     * <p>Asked of the body over the behavior's own inputs, once, and of nothing a caller hands it,
     * so it is the behavior's and not the call's. Asked whether or not the build measures the
     * behavior, since a caller that is measured reads it: no line of the body is drawn for it. No
     * where there is no body here to ask.
     *
     * <p>Never on a cycle. A behavior that reaches itself through calls is refused (E1608), and a
     * refused module has no observable body, so this is answered before anything it calls is
     * asked. What is asked while it is worked out is the called behaviors and the stages after the
     * check, and never the check of a body: a cycle through here is this compiler asking a check
     * for the analysis that reads it, and it fails as one.
     *
     * <p>Where the runs are not shown to get past, what that rests on is said with it: the
     * expression in the body where the proof gave out ({@link GuardThresholds#whereARowsRunMayEnd}),
     * and of a call there, the called behavior's own answer, asked here as this is, so a reader
     * is told every behavior on the way down to the expression that leaves them open.
     */
    public record RowsRunsGetPast(String name, String behavior) implements Key<CallPassage> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<CallPassage> compute(Db db) {
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
            Map<String, InputDomain> inputs = db.ask(new Inputs(name)).value();
            RuleReadingSource reading = Shapes.ruleReading(db, name).value();
            AnalysisBody body = checked == null ? null : checked.analysisBodies().get(behavior);
            InputDomain input = inputs == null ? null : inputs.get(behavior);
            if (body == null) {
                return Answer.of(new CallPassage.Open(new CallPassage.WhyOpen.NoBody()));
            }
            if (input == null || reading == null) {
                return Answer.of(new CallPassage.Open(new CallPassage.WhyOpen.NotRead()));
            }
            Optional<Core> stop = GuardThresholds.whereARowsRunMayEnd(body,
                    readingOf(db, input, reading), ElementBindings.of(body, reading.newtypes()));
            BehaviorAnswers answers = Shapes.behaviorAnswers(db);
            return Answer.of(stop.<CallPassage>map(at -> new CallPassage.Open(
                    new CallPassage.WhyOpen.MayStopAt(StopOrigin.of(at, answers))))
                    .orElse(CallPassage.PAST));
        }
    }

    /**
     * Every comparison of one behavior's body as the walk that draws its lines meets it, each with
     * the applications of closures its lines were read on, before any line is asked where it
     * decides ({@link GuardThresholds#comparisonsRead}).
     *
     * <p>Its own key because it is the cheap half of {@link Dividing}: what a body's comparisons
     * are read on is known by the walk alone, and the asking that follows is most of what dividing
     * a body costs. Read against the same input, body and plan as that one ({@link ToDivide}), so
     * the comparisons met here are the ones the lines are drawn from.
     */
    public record ComparisonsRead(String name, String behavior)
            implements Key<List<AComparisonRead>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<AComparisonRead>> compute(Db db) {
            ToDivide divided = toDivideAsHeld(db, name, behavior);
            return divided == null ? Answer.absent()
                    : Answer.of(Coverages.comparisonsRead(divided.spec(), divided.read(),
                            divided.body(), divided.plan(), divided.witnesses()));
        }
    }

    /**
     * The same lines, one entry per reading of one.
     *
     * <p>Below {@link Boundaries} and asked by whatever has something to do while the readings are
     * still apart. A guard inside a non-recursive helper is read once per call of that helper, and
     * each of those is reached under its caller's own conditions — so what a row for it may be
     * composed out of is a reading's own answer, and a search made after the readings are one has
     * to pick one of them to compose against.
     *
     * <p>Answered as {@link LineReadings} rather than as the same list a line comes back in, so that
     * which of the two a caller is holding is a thing the compiler knows.
     */
    public record Readings(String name, String behavior)
            implements Key<LineReadings> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<LineReadings> compute(Db db) {
            // What the lines are read against, which is the whole of what this needs: a behavior
            // this module declares with an input of its own, read, and measured. Every question
            // that has to have been answered for one to exist is asked where it is made.
            souther.compiler.partition.MeasuredInput subject = subjectOf(db, name, behavior);
            if (subject == null) {
                return Answer.absent();
            }
            // Whether a guard's boundary can be decided at all: meeting it takes the comparison having
            // been evaluated, which only the instrumented classes say. And whether anything was
            // measured against the rows at all. Both are answered by the reading below, which came
            // out of the run it is a reading of.
            return Answer.of(assess(subject,
                    RowReadings.readingFor(db.ask(new RowReadings(name)).value(), behavior),
                    // The numbering the rows' recordings are read under, which is this module's own.
                    numberingOf(db, name)));
        }

        /** Every line of one behavior, with what the rows and the decoder say about each. */
        private static LineReadings assess(souther.compiler.partition.MeasuredInput subject,
                                           RowReading observed,
                                           Optional<SiteNumbering> numbering) {
            souther.compiler.partition.Partitions.Partitioning partitioning = subject.partitioning();
            // Two sources and not one. A line drawn at a count of a position comes off that position's
            // axis; a line drawn between two positions comes off the comparison and has no axis to come
            // off — the body of a behavior whose inputs are plain numbers nothing bounds draws lines
            // while having no axis at all. Which lines there are of either kind is the reading of the
            // model's, and this is handed both rather than assembling one of them.
            List<Coverages.ReadingOfALine> out = new ArrayList<>();
            // The rows read once for every line, and not once per line.
            Coverages.RowsPutToTheLines put = Coverages.RowsPutToTheLines.of(observed, numbering);
            // Once for the behavior: the readings of one comparison are sought among every line,
            // whichever axis or the lines between positions a measure is over.
            List<Border> everyLine = Coverages.everyLineOf(partitioning);
            for (Axis axis : partitioning.axes()) {
                // A reading that ran, so its answer is one of the two a reading comes to. The third
                // state belongs to the lines between two positions, where the question is not put at
                // all, and is spelled there rather than here — a boolean lifted at the boundary it
                // is answered at cannot arrive somewhere as the wrong one of the three.
                out.addAll(Coverages.assess(partitioning.along(axis), everyLine, subject, observed,
                        point -> ItemAssessment.WritabilityProjection.ofReading(
                                partitioning.pointIsKnownWritable(axis.term(), point,
                                        subject.quantities())), put,
                        partitioning.reaching()));
            }
            out.addAll(Coverages.assessBetween(everyLine, subject, observed, put,
                    partitioning.reaching()));
            return Coverages.besideEachLine(out, partitioning.replaced(), partitioning.readOn());
        }

    }


    /**
     * Which arms of each behavior's body the rows go through.
     *
     * <p>Branch-<em>arm</em> coverage, and nothing larger. Going through both arms of two nested
     * conditions is four arms and says nothing about whether their combinations were tried, so nothing
     * here calls this covering the paths a body has.
     *
     * <p>What the measure has where it has anything is {@link ArmSummary}: every arm the behavior
     * is owed a row for, where each of them stands, and whether the set of them is the set it owes.
     * An arm the model's own rules prove nothing reaches is not one of them — it is instrumented,
     * because a probe is what would show the proof wrong, and it is not owed, because no row can
     * light it. Which arms those are is {@link ArmReachability}'s answer, asked once for the module
     * and read by every measure.
     */
    public record BranchEvidence(Measure<ArmSummary> measured) {

        /**
         * Why a behavior's arms have no number, where nobody asked for one.
         *
         * <p>The first gate that did not open is the answer. They are asked in that order because
         * that is the order the work happens in: a body has to exist before anything can be asked
         * about it, the build has to ask before the classes are generated, and a row has to name the
         * behavior before any of it is about this one.
         */
        public enum NotAsked implements NotMeasuredReason {
            /** The build did not ask for the arms, which cost a second run of every row. */
            NOT_ASKED,
            /** No row names this behavior. The measurement is opted into by writing one, and
             *  reaching the behavior through somebody else's row is not opting in. */
            NO_ROWS;

            /** What the build asked for is one value for the run; which behaviors a row names is
             *  not. */
            @Override
            public MeasureReason.About about() {
                return switch (this) {
                    case NOT_ASKED -> MeasureReason.About.THE_RUN;
                    case NO_ROWS -> MeasureReason.About.THE_BEHAVIOR;
                };
            }
        }

        /**
         * Why there is nothing here for the arm measure to be about, and no row would give it
         * something.
         *
         * <p>Two answers over three ways to owe no arm: a behavior this module does not implement,
         * one implemented without a fork, and one whose every fork the rules already prove nothing
         * reaches. The last two are one answer, for the reason {@link #NO_ARM_OBLIGATIONS} gives.
         * All of them are the model's answer rather than a run's, so none waits on the
         * instrumentation — which is what lets this be asked before the level is (issue #955).
         */
        public enum NoArms implements NotApplicableReason {
            /** A {@code >->} composition or a behavior with no {@code let}. Its arms, where it has
             *  any, are its stages' and are measured there. */
            NO_BODY,
            /**
             * The body is here and owes no arm.
             *
             * <p>Named for the obligations and not for the forks. {@link
             * souther.compiler.coverage.CoverageSites} numbers the arms a row can be in or out of,
             * and a fork under something that aborts is registered with no site at all — so an
             * empty list says this behavior owes no arm, and saying it has no fork would be this
             * measure claiming something it did not read.
             *
             * <p>One answer and not two. A fork whose ways the rules settle was going to be the
             * second — "every arm proven unreachable" — and no model reaches it: a fork a row gets
             * to has a way the row takes, so something stays owed, and a fork nothing gets to has
             * no site to be owed at. A state nothing produces is a word in a document no compiler
             * writes and a branch no test can reach, so the two are the one answer the obligations
             * give.
             */
            NO_ARM_OBLIGATIONS;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_BEHAVIOR;
            }
        }

        /** The rows ran without instrumentation, so what they went through went with it. The one
         *  reason here that is a measurement started and not finished. */
        public enum Unreadable implements FailureReason {
            UNREADABLE;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_BEHAVIOR;
            }
        }

        /**
         * The body this measure counts arms in is not in the image the run was measured in.
         *
         * <p>Named for the absence and not for any of the things that cause it: a body its own
         * rules refused, one an image left out because what it reaches could not be made, and a
         * module nothing elaborated at all are one fact to a measure of arms, and which of them it
         * was is the elaboration's answer rather than this measure's.
         *
         * <p>About this behavior and not about its module. A module the whole check of which was
         * made still has bodies an evaluation image does not carry, so the arms of one behavior can
         * be unreadable beside another's that were counted — and a word quantified over the module
         * says something false of the modules where that happens.
         *
         * <p>Its own reason rather than {@link NoArms#NO_BODY}, which is the claim it used to be
         * answered with. That claim is about the model and this is about the image, and the two
         * were one answer while the measure read the elaborated bodies for both (issue #996). The
         * same word the partition and the border beside it give, in a type of its own for the
         * reason each of theirs is.
         */
        public enum BodyWasNotRead implements FailureReason {
            BODY_WAS_NOT_READ;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_BEHAVIOR;
            }
        }

        public static BranchEvidence noArms(NoArms reason) {
            return new BranchEvidence(new Measure.NotApplicable<>(reason));
        }

        /** The model says this behavior writes a body and nothing read it, for {@code why}, so what
         *  it owes was not read. */
        public static BranchEvidence bodyNotRead(String behavior, BodyReading.Unread why) {
            return new BranchEvidence(new Measurement.FailedToMeasure<>(
                    BodyWasNotRead.BODY_WAS_NOT_READ,
                    WeakeningSet.of(Weakening.ofABodyNotRead(behavior, why))));
        }

        public static BranchEvidence notAsked(BranchEvidence.NotAsked reason) {
            return new BranchEvidence(new Measurement.NotMeasured<>(reason));
        }

        public static BranchEvidence unreadable(WeakeningSet by) {
            return new BranchEvidence(
                    new Measurement.FailedToMeasure<>(Unreadable.UNREADABLE, by));
        }

        /**
         * The arms of {@code all} a row can still be asked for.
         *
         * <p>Which arms a behavior owes, said once. It is asked before the level is — an empty
         * answer is a behavior with nothing here to measure, whatever any build asked for — and
         * again where the numbers are made, and a second derivation beside this one would be two
         * denominators free to disagree about one body.
         */
        public static List<CoverageSites.ArmSite> owed(
                List<CoverageSites.ArmSite> all, PathReachability.Answers.AsRun reachable) {
            return owed(all, place -> reachable.answers().at(place)
                    instanceof Reachability.Unreachable);
        }

        /** The same, by {@code proven}'s account of which places nothing arrives at. */
        private static List<CoverageSites.ArmSite> owed(List<CoverageSites.ArmSite> all,
                                                        Predicate<ControlPlace> proven) {
            return all.stream().filter(site -> !proven.test(site.place())).toList();
        }

        /**
         * The arms of the source nothing arrives at, named the way a reader of the model names one.
         *
         * <p>The arm and not the place. An arm is one obligation however often a helper carrying it
         * is called, and the copies stand at places of their own — a value refused at one call site
         * is nothing about the arm while another call site reaches it. So an obligation is one
         * nothing arrives at exactly where no copy of it survives {@link #owed}, which is the same
         * subtraction the count is made by rather than a second reading of the same places.
         *
         * <p><b>And named by what the author wrote, which is less than an obligation.</b> A fork the
         * caller decides is one obligation per rule handed in, and a reader that has the source's
         * own arm has no rule to tell them apart by — so one of these is here only where every
         * obligation it names is out. Answered per obligation and looked up by the arm, an arm
         * reachable under one supplied rule would come back unreachable because a sibling under
         * another is, which takes an obligation away on the strength of a different one.
         *
         * <p>Read as the difference and not by asking each arm for all of its copies: what the
         * count leaves out is what is out, and a second walk deciding it again is free to leave out
         * something the count kept.
         */
        public static Set<CoverageSites.AsWritten> unreached(
                List<CoverageSites.ArmSite> all, PathReachability.Answers.AsRun reachable) {
            return leftOutOf(all, owed(all, reachable));
        }

        /**
         * The same, by {@code proven}'s account of which places nothing arrives at — which is how
         * the reading as it stood before the rows ran is asked what it would have left out.
         */
        static Set<CoverageSites.AsWritten> unreached(List<CoverageSites.ArmSite> all,
                                                      Predicate<ControlPlace> proven) {
            return leftOutOf(all, owed(all, proven));
        }

        /** The arms of {@code all} as the author wrote them that no site of {@code owed} is. */
        private static Set<CoverageSites.AsWritten> leftOutOf(List<CoverageSites.ArmSite> all,
                                                              List<CoverageSites.ArmSite> owed) {
            Set<CoverageSites.Obligation> stands = new LinkedHashSet<>();
            owed.forEach(site -> stands.add(site.obligation()));
            Set<CoverageSites.AsWritten> written = new java.util.LinkedHashSet<>();
            Set<CoverageSites.AsWritten> kept = new java.util.LinkedHashSet<>();
            for (CoverageSites.ArmSite site : all) {
                written.add(site.obligation().asWritten());
                if (stands.contains(site.obligation())) {
                    kept.add(site.obligation().asWritten());
                }
            }
            written.removeAll(kept);
            return java.util.Collections.unmodifiableSet(written);
        }

        /**
         * The arms among the places a run showed a proof wrong at, as the obligations they are of.
         *
         * <p>Arms only, because what the count doubts is the set of arms it is made over: a proof
         * that a comparison never comes out one way left no arm out of it. Which obligation an arm
         * is of is what the sites hold, and nothing further along has them.
         *
         * <p>Refused where no site of this behavior is the arm. A proof contradicted at an arm is a
         * proof about one of these arms, and an arm none of them is means the two lists are of
         * different behaviors.
         */
        private static Set<CoverageSites.Obligation> armsBehind(List<CoverageSites.ArmSite> all,
                                                                Set<ControlPlace> places) {
            Set<CoverageSites.Obligation> out = new LinkedHashSet<>();
            for (ControlPlace place : places) {
                if (!(place instanceof ControlPlace.Arm arm)) {
                    continue;
                }
                CoverageSites.ArmSite site = all.stream()
                        .filter(each -> each.place().equals(arm))
                        .findFirst().orElseThrow(() -> new IllegalArgumentException(
                                "a run went through " + arm + ", which is no arm of these"));
                out.add(site.obligation());
            }
            return out;
        }

        /**
         * The arms of one behavior, with the ones nothing reaches taken out of what it is owed.
         *
         * <p>Taken out here and not where the probes are numbered. The plan says where
         * instrumentation is; this says which of it is owed a row, and the two are different
         * questions — a site with no probe could never disprove the reachability it was excluded by.
         *
         * <p>Three things can leave this weaker than complete, and each of them is written onto what
         * it is about rather than onto the measurement over all of them. A reading that did not run
         * out leaves the arms it may have lit and did not undecided, and leaves the arms it lit
         * alight. A fork whose occurrences nothing tells apart takes its own arms out of the count.
         * A proof a row has already disproved is not about any one arm at all — the arms stand where
         * they stand and what is in doubt is whether the set of them is the set this behavior owes.
         * The measurement's own weakening is assembled from those, and never read back to work out
         * what an arm came to: folded into one word, the second took the first's meaning — an arm no
         * row goes through, and nothing uncertain about it, stopped being reported because a helper
         * elsewhere in the body could not be told apart.
         */
        public static BranchEvidence measured(String behavior,
                                              List<CoverageSites.ArmSite> all,
                                              Map<ArmProbe, RowWitnesses> covered,
                                              Set<ArmProbe> awaiting,
                                              souther.compiler.check.PathReachability.Answers.AsRun reachable,
                                              WeakeningSet weakenings,
                                              Function<List<CoverageSites.ArmSite>,
                                                      List<WhereNothingIsAnswered.Premise>>
                                                      premisesOf) {
            // Over every arm the plan numbered, since a proof a run contradicted may be at an arm of
            // the language's own operation; what is owed and what is doubted is the part that owes
            // a row.
            List<CoverageSites.ArmSite> stated =
                    all.stream().filter(CoverageSites.ArmSite::owesARow).toList();
            Set<CoverageSites.Obligation> doubted = armsBehind(all, reachable.contradicted().places());
            Set<CoverageSites.Obligation> owing = new HashSet<>();
            stated.forEach(site -> owing.add(site.obligation()));
            doubted.retainAll(owing);
            ArmAccount account = ArmAccount.of(owed(stated, reachable), covered, awaiting,
                    weakenings, ArmCensus.of(doubted), premisesOf);
            WeakeningSet by = account.weakening();
            return new BranchEvidence(by.isEmpty()
                    ? new Measurement.Complete<>(account.summary())
                    : new Measurement.Partial<>(account.summary(), by));
        }

        /**
         * The parts of a body every row through an arm would reach, asked of the occurrences of
         * one arm.
         *
         * <p>Every row through any occurrence, so the rows are the union over them: a helper spliced
         * into two calls is one arm, and a row that answers through one of the two is a row that
         * goes through it. An occurrence the reading has no ways in for is read as every row, which
         * can only keep an arm outside.
         *
         * @param read where the body was read, or null where it was not
         * @param axes the positions the body is measured at, or null where there are none
         */
        static Function<List<CoverageSites.ArmSite>, List<WhereNothingIsAnswered.Premise>>
                premisesOfArms(WhereNothingIsAnswered unanswered, CoverageRead.Read read,
                               souther.compiler.partition.MeasuredInput.MeasuredAxes axes) {
            if (unanswered.regions().isEmpty() || read == null || axes == null) {
                return _ -> List.of();
            }
            return occurrences -> {
                RowRegion rows = RowRegion.NONE;
                for (CoverageSites.ArmSite site : occurrences) {
                    rows = rows.or(read.arms().get(site.index()) instanceof PathAccess.Ways(
                            var ways, var _)
                            ? InteractionCells.holdingEvery(
                                    ways.stream().map(WayIn::conditions).toList(), axes)
                            : RowRegion.ALL);
                }
                return unanswered.everyRowIn(rows);
            };
        }

        /**
         * The account, for a caller that has established there is one.
         *
         * <p>Throws where there is none, and that is what it is for. The accessors this replaces
         * answered a measurement with no value with an empty list and a zero, so a caller that
         * forgot to ask got a number that looked like a measurement and was not. Here the same
         * forgetting stops the caller rather than reaching a document. A caller writing a document
         * asks {@link #measured()} and is handed the value only where there is one; this is for the
         * ones that have already settled that there is.
         *
         * <p>And what it hands over is the whole of what a consumer may read. Every question a
         * surface has about the arms — how many, which ones, what is open about them and whether the
         * count is over the set the behavior owes — is {@link ArmSummary}'s. There is nothing else
         * here to ask, which is the point: the accessors beside this one answered from what weakened
         * the measurement, and every reader of them was working an arm's state out of a set of
         * reasons that were never about one arm.
         */
        public ArmSummary arms() {
            return measured.made().orElseThrow(() -> new IllegalStateException(
                    "a branch measurement with no arms was read for them: " + measured.why()));
        }

        /** Whether this behavior has arms for the measure to be about. */
        public boolean applicable() {
            return !(measured instanceof Measure.NotApplicable<ArmSummary>);
        }
    }

    /**
     * The arms every behavior of one module has, and which of them the rows reach.
     *
     * <p>A hit belongs to the behavior whose arm it is, whichever behavior's row lit it: a row about
     * {@code A} that calls {@code B} did go through {@code B}'s arm, and pretending otherwise would
     * report an arm as unreached that runs on every build. What is <em>not</em> inherited is the
     * question: a behavior nobody wrote a row for is not asked about its unreached arms at all. The
     * measurement is opted into by writing a row, and reaching a behavior sideways is not opting in.
     */
    public record BranchCoverage(String name) implements Key<Map<String, BranchEvidence>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, BranchEvidence>> compute(Db db) {
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            if (!prepared.present()) {
                return Answer.absent();
            }
            // Asked whatever the level is. The plan is read off the checked bodies and nothing in it
            // waits on a run, so taking `Plan.NONE` where the build did not ask for the instrumented
            // classes bought nothing and left a body that owes no arm looking like a body nobody
            // measured (issue #955).
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
            CoverageSites.Plan plan =
                    checked == null ? CoverageSites.Plan.NONE : checked.plan();
            // Whether what a body holds could be read is asked per behavior, below. Which
            // behaviors have one at all is the model's answer and is asked of the declarations;
            // answering both from one map is what made a module the compile stopped in report
            // every behavior as one with no body.
            //
            // Per behavior because an elaboration holds some of a module's bodies and not others:
            // what may be run of a module is a closure over its implementations, so a module-wide
            // answer here would say the body of a behavior this image has none of was read, and
            // the measure would go on to report it as owing no arm.
            // Off the value already in hand, which is the same answer numberingOf asks the store
            // for: a module whose bodies were not read has no numbering, and its rows have no
            // account of a run to be read under one.
            Optional<SiteNumbering> numbering =
                    checked == null ? Optional.empty()
                            : Optional.of(SiteNumbering.of(checked.numberingIdentity()));
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            // Sorted as they are gathered, by what the row that lit them states. A row that states
            // what it expects covers the arms it went through; a row whose answer is owed went
            // through them and asserts nothing about them, and the two arrive here as one set only
            // if this is the place that forgets which was which. Read off what each row states,
            // which is where a row's own text was read, rather than by going back to the source.
            // A lit arm keeps which rows lit it, as far as whether they are all rows that do not
            // hold, whichever behavior those rows are written for.
            Map<ArmProbe, RowWitnesses.Gathering> lighting = new LinkedHashMap<>();
            Set<ArmProbe> awaiting = new LinkedHashSet<>();
            for (RowReading observed : byTarget.values()) {
                for (RowOutcome row : observed.rowsSeen()) {
                    if (awaitsItsAnswer(row)) {
                        awaiting.addAll(armsSeenIn(row, numbering));
                        continue;
                    }
                    RowWitnesses by = RowWitnesses.of(row);
                    for (ArmProbe arm : armsSeenIn(row, numbering)) {
                        lighting.computeIfAbsent(arm, _ -> new RowWitnesses.Gathering()).add(by);
                    }
                }
            }
            Map<ArmProbe, RowWitnesses> lit = RowWitnesses.Gathering.done(lighting);

            Map<String, souther.compiler.check.PathReachability.Answers.AsRun> reachable = db.ask(new Arrived(name)).value();
            Map<String, CoverageRead.Read> met = db.ask(new Meets(name)).value();

            return answerEveryBehavior(prepared.value(), behavior -> {
                // The arms, and not every site of the behavior. A comparison of a guard's condition
                // has a site of its own and is not a fork a row is in or out of, so counting it here
                // would report an arm the body does not have.
                List<CoverageSites.ArmSite> everyArm = plan.arms(behavior.name());
                // And of those, the ones the model states: a fork inside a copy of the language's
                // own operation is recorded and read, and owes no row.
                List<CoverageSites.ArmSite> arms =
                        everyArm.stream().filter(CoverageSites.ArmSite::owesARow).toList();
                RowReading observed = RowReadings.readingFor(byTarget, behavior.name());
                souther.compiler.check.PathReachability.Answers.AsRun arrives =
                        reachable == null ? NOTHING_PROVEN
                                : reachable.getOrDefault(behavior.name(), NOTHING_PROVEN);
                BranchEvidence absent = whyNoArms(behavior.name(),
                        prepared.value().isComposition(behavior),
                        bodyReading(db, name, checked, behavior.name()),
                        arms, arrives, observed);
                if (absent != null) {
                    return absent;
                }
                List<ArmProbe> here = arms.stream().map(CoverageSites.ArmSite::index).toList();
                Map<ArmProbe, RowWitnesses> covered = new LinkedHashMap<>();
                for (ArmProbe arm : here) {
                    RowWitnesses by = lit.get(arm);
                    if (by != null) {
                        covered.put(arm, by);
                    }
                }
                Set<ArmProbe> awaited = new LinkedHashSet<>(awaiting);
                awaited.retainAll(here);
                // The positions the arms' ways are placed on, asked only where some part of the
                // body answers nothing: anywhere else there is nothing to place them against.
                WhereNothingIsAnswered unanswered =
                        db.ask(new Unanswered(name, behavior.name())).value();
                souther.compiler.partition.MeasuredInput subject =
                        unanswered.regions().isEmpty() ? null
                                : subjectOf(db, name, behavior.name());
                return BranchEvidence.measured(behavior.name(), everyArm, covered, awaited,
                        arrives, rowsBehind(observed), BranchEvidence.premisesOfArms(
                                unanswered, met == null ? null : met.get(behavior.name()),
                                subject == null ? null : subject.axes()));
            });
        }

        /**
         * The first gate the arm measurement did not get through, or null where it got through them
         * all.
         *
         * <p>One gate per condition, in the order the work happens in, so that what a caller reads back
         * is the thing that stopped it rather than whichever condition an expression happened to test
         * first.
         *
         * <p>Whether anything is owed here comes before what the build asked for, and it is read off
         * the model. A behavior that owes no arm owes none at every level, and answering
         * {@code NOT_ASKED} for it would hold a verdict open for a measurement that would find
         * nothing however it was made — which is the defect the applicability answer exists to
         * prevent, one size down from the {@code >->} composition it was written for (issue #955).
         *
         * <p><b>And a proof of absence in the model comes before either.</b> The two inapplicable
         * answers below are claims about what is written — this behavior has no body of its own,
         * this body owes no arm — so both are gated on the compile having got far enough to say so.
         * Both used to be read off what came back: the first from the elaborated bodies and the
         * second from the plan, which is itself read off them. A module the compile stopped in has
         * neither, so it answered {@code NO_BODY} for every behavior in it — beside a report line
         * saying {@code implemented} (issue #996).
         *
         * <p><b>And what the image holds of the body is asked of the one classifier.</b> Whether a
         * behavior has a body, and whether this image carries it, are the two questions
         * {@link BodyReading} answers, and this measure reads its answer rather than asking the
         * bodies again. Asked here as a {@code containsKey}, the arms of a behavior an image left
         * out were reported as the bodies of its module not having been made — a sentence about a
         * module whose check was made in full.
         *
         * @param isComposition whether this is a {@code >->}, whose arms are its stages' and which
         *                      is the one thing about a behavior this may answer from the
         *                      declarations alone
         * @param reading       what the image the run was measured in holds of this behavior's
         *                      body, which is what the arms and the plan below are read from
         */
        private static BranchEvidence whyNoArms(String behavior, boolean isComposition,
                souther.compiler.partition.BodyReading reading,
                List<CoverageSites.ArmSite> arms,
                souther.compiler.check.PathReachability.Answers.AsRun arrives,
                RowReading observed) {
            if (isComposition) {
                return BranchEvidence.noArms(BranchEvidence.NoArms.NO_BODY);
            }
            // A switch over the three, so that a fourth thing an image can hold of a body is a
            // compile error here rather than whichever of these it happens to resemble.
            BranchEvidence absent = switch (reading) {
                // Nothing supplies a body here: no `let` of this name, and nothing to look inside.
                // A claim about the model, which is why it is the same answer a composition gets.
                case souther.compiler.partition.BodyReading.NoBody _ ->
                        BranchEvidence.noArms(BranchEvidence.NoArms.NO_BODY);
                // The model says there is a body and nothing read it, so what it owes is unknown —
                // which is not the same as owing nothing, and reads identically without this.
                case BodyReading.Unread why -> BranchEvidence.bodyNotRead(behavior, why);
                case souther.compiler.partition.BodyReading.Read _ -> null;
            };
            if (absent != null) {
                return absent;
            }
            // What is owed, and not what was numbered. An arm the rules prove nothing arrives at is
            // instrumented and is not owed, so a behavior whose every numbered arm is one of those
            // owes as little as a behavior that forks nowhere.
            if (BranchEvidence.owed(arms, arrives).isEmpty()) {
                return BranchEvidence.noArms(BranchEvidence.NoArms.NO_ARM_OBLIGATIONS);
            }
            if (!observed.recordedArms()) {
                return BranchEvidence.notAsked(BranchEvidence.NotAsked.NOT_ASKED);
            }
            if (observed.armsUnseen()) {
                // Started and not finished, so it says what it went without. The entries that say
                // the instrumentation was not there are exactly what a reader needs to know why
                // there is no number, and they used to be somewhere else on the page.
                return BranchEvidence.unreadable(rowsBehind(observed));
            }
            // Nothing read is not the same as nothing written. Where a source could not be evaluated
            // at all, the rows this behavior is waiting on may be sitting in it, and answering
            // `NO_ROWS` would tell an author to write what is already there. The measure goes ahead
            // on what was seen and comes back undecided, which is what it is.
            if (observed.rowsSeen().isEmpty() && !observed.someRowsUnseen()) {
                return BranchEvidence.notAsked(BranchEvidence.NotAsked.NO_ROWS);
            }
            return null;
        }

        /**
         * What the rows behind an arm measurement leave it weaker by.
         *
         * <p>A row that did not finish went somewhere before it stopped, and what it went through
         * was dropped with it — so the arms it did not light are undecided rather than unreached,
         * and the arms that were lit are still lit. A source nothing evaluated leaves no row to
         * find at all. Both arrive here as the fact they are rather than as a word for how far the
         * measurement got.
         */
        static WeakeningSet rowsBehind(RowReading observed) {
            Set<Weakening> out = new LinkedHashSet<>();
            // Both kinds are already here. A row that stopped is a reason of its own, written where
            // it stopped; this used to walk the dispositions beside them and say it a second time,
            // in a vocabulary that named the row without saying which source it is in (issue #996).
            for (Incompleteness.Met gap : observed.gaps()) {
                out.add(new Weakening.ObservationIncomplete(gap));
            }
            return WeakeningSet.ofAll(out);
        }
    }

    /**
     * What a module's sources saw of one behavior.
     *
     * <p>The rows alone, and what stopped them being seen is beside this rather than in it: a
     * {@link RowReading} holds one of these under a {@link Measurement}, and what that reading went
     * without is the measurement's. The two have to reach a reader together, because a measure with
     * only the rows cannot tell a case no row covers from a case a row it never saw covers — which
     * is why {@link RowReading} is what a measure is handed and this is not.
     *
     * @param rows what was observed
     */
    public record Observed(List<RowOutcome> rows) {

        public static final Observed NONE = new Observed(List.of());

        public Observed {
            rows = List.copyOf(rows);
        }
    }

    /**
     * How far the reading of one behavior's rows got, and what it read.
     *
     * <p><b>The one measure that can never be inapplicable.</b> A behavior has rows to read, even
     * where there are none of them, so there is nothing here for {@code NotApplicable} to be about
     * and this is a {@link Measurement} rather than a {@link Measure}. Which is what #996 was: the
     * measures counted <em>over</em> the rows may every one of them have nothing to be about — a
     * behavior with no body, an output that is not a sum, rules that divide no position — and then
     * a run that went without something had nobody left to carry it. The reading always can.
     *
     * <p>{@code Complete} where every source was observed and every row came to a decision;
     * {@code Partial} where rows were read and something was gone without; {@code FailedToMeasure}
     * where nothing was read at all; {@code NotMeasured} where the level does not read rows. So
     * zero rows read in full and no rows read are two states rather than one empty list, which is
     * a question three readers used to answer by hand.
     *
     * <p>What the reading went without lives in the weakening and nowhere else. It used to sit
     * beside the rows as a list, and every reader took what it wanted from that list by its own
     * rule — five of them, disagreeing about which reasons bear on what. Which of them bear on a
     * given measure is still that measure's own answer; what has changed is that they all read one
     * thing, and that whatever none of them takes is still carried here.
     */
    public record RowReading(Measurement<Observed> measured, ArmObservation arms) {

        /**
         * A reading that read no rows and went without nothing: this behavior has none written.
         *
         * <p>Not the same as {@link #NOT_ASKED}, and not the same as rows nothing came back from.
         *
         * <p><b>An answer and not a default.</b> Both of these are things {@link RowReadings}
         * says, and which of them a behavior gets is its answer to give — so a caller reaching for
         * one where the map did not answer is deciding what the producer said from what it did not
         * say. {@link RowReadings#readingFor} is how a caller gets one. What is left here is
         * building a fixture, which has no producer to ask.
         *
         * <p>Written as a reading of instrumented classes, which is what a fixture standing in for
         * one wants: a fixture that said the arms were not recorded would be measuring what this
         * build went without rather than what the model holds.
         */
        public static final RowReading NONE =
                new RowReading(new Measurement.Complete<>(Observed.NONE), ArmObservation.RECORD);

        /** Nothing was asked of a behavior's rows, which is not a reading that found none. An
         *  answer, for the reason {@link #NONE} is. Nothing ran, so nothing recorded an arm. */
        public static final RowReading NOT_ASKED =
                new RowReading(new Measurement.NotMeasured<>(RowReading.NotAsked.ROWS_NOT_ASKED),
                        ArmObservation.OMIT);

        /**
         * Whether the classes these rows ran against recorded where each row went.
         *
         * <p>The reading's own answer and never the build's. What a measure may say about the arms
         * turns on the run the rows came from, and a measure that asked the build instead said the
         * arms were not recorded of rows that had recorded them — wherever somebody asks for the
         * instrumented classes without the build having been measuring.
         */
        public boolean recordedArms() {
            return arms == ArmObservation.RECORD;
        }

        /**
         * Whether anything was asked of these rows at all.
         *
         * <p>Read off the reading rather than off the level, for the reason above. A reading nobody
         * made is a state this already holds, so a caller deciding it from the build is a second
         * answer to a question the reading gives.
         */
        public boolean rowsWereRead() {
            return !(measured instanceof Measurement.NotMeasured<Observed>);
        }

        /** Why a reading was not made. Its own enum: what the level did not ask for is not one of
         *  the ways a reading that was made came out. */
        public enum NotAsked implements NotMeasuredReason {
            /** This build does not read rows, so nothing was seen and nothing is owed about it. */
            ROWS_NOT_ASKED;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_RUN;
            }
        }

        /** Nothing came back at all, so a measure over what remains is over none of them. */
        public enum Unavailable implements FailureReason {
            ROWS_UNAVAILABLE;

            @Override
            public MeasureReason.About about() {
                return MeasureReason.About.THE_BEHAVIOR;
            }
        }

        /**
         * The reading of {@code rows}, given what its sources went without.
         *
         * <p>The one place the states are chosen between, so that no caller pairs rows with an
         * account of them they do not go with.
         */
        public static RowReading of(List<RowOutcome> rows, List<Incompleteness> gaps,
                                    ArmObservation arms) {
            if (gaps.isEmpty()) {
                return new RowReading(new Measurement.Complete<>(new Observed(rows)), arms);
            }
            Set<Weakening> by = new LinkedHashSet<>();
            for (Incompleteness gap : gaps) {
                by.add(Weakening.ObservationIncomplete.of(gap));
            }
            WeakeningSet went = WeakeningSet.ofAll(by);
            return new RowReading(rows.isEmpty()
                    ? new Measurement.FailedToMeasure<>(Unavailable.ROWS_UNAVAILABLE, went)
                    : new Measurement.Partial<>(new Observed(rows), went), arms);
        }

        /**
         * The rows this reading saw, which is none where it saw none and none where it read
         * nothing at all.
         *
         * <p>Named for what it is. It is a projection and not the measurement's value: those two
         * nothings are different states and this hands back the same empty list for both, so a
         * caller asking whether it is empty has asked a question this cannot answer. What the
         * reading came to is {@link #measured}, and a caller that needs the value asks it for one.
         *
         * <p>Here because every measure counted over the rows walks them and does not care which
         * nothing it got — it counts what it was given and says what it went without separately.
         * A caller that reads a meaning off the emptiness is the defect this issue is about
         * (issue #996).
         */
        public List<RowOutcome> rowsSeen() {
            return measured.made().map(Observed::rows).orElseGet(List::of);
        }

        /**
         * The rows that handed their values over, which are the only ones whose inputs are a tuple
         * of the behavior's parameters. A row measured by its values is taken from here, so that
         * what a row got through before it stopped is not read as what it wrote.
         */
        public List<RowOutcome> rowsWithValues() {
            return rowsSeen().stream().filter(RowOutcome::valuesHandedOver).toList();
        }

        /**
         * The rows that stopped before they handed their values over, which are the rows with no
         * values and a reason on record. A row without values and without a reason was refused:
         * it is evidence of nothing and leaves nothing undecided.
         */
        public Set<RowRef> rowsStoppedBeforeTheirValues() {
            Map<RowRef, List<Incompleteness.Met>> stops = stopsByRow();
            Set<RowRef> stopped = new HashSet<>();
            for (RowOutcome row : rowsSeen()) {
                RowRef ref = RowRef.of(row);
                if (!row.valuesHandedOver() && stops.containsKey(ref)) {
                    stopped.add(ref);
                }
            }
            return Set.copyOf(stopped);
        }

        /**
         * The rows the generator places: the ones that handed their values over, and the ones that
         * stopped with some of them built. A row refused before its values is not among them, since
         * it is evidence of nothing and a generator that placed what it wrote would count it as a
         * witness. The classes read every row seen instead, because they count a refused row as one
         * that was not read and hold a class open by it only where no other row is in the class.
         */
        public List<RowOutcome> rowsToPlace() {
            Set<RowRef> stopped = rowsStoppedBeforeTheirValues();
            return rowsSeen().stream()
                    .filter(row -> row.valuesHandedOver() || stopped.contains(RowRef.of(row)))
                    .toList();
        }

        /**
         * What stopped each row the reading went without, as it was written where the row stopped.
         * The one place a row's stop is read off the reasons, so that a row stopped and a row
         * refused are told apart the same way by every reader.
         */
        public Map<RowRef, List<Incompleteness.Met>> stopsByRow() {
            Map<RowRef, List<Incompleteness.Met>> stops = new HashMap<>();
            for (Incompleteness.Met gap : gaps()) {
                if (gap.fact().target() instanceof Target.OfRow(RowRef stopped)) {
                    stops.computeIfAbsent(stopped, _ -> new ArrayList<>()).add(gap);
                }
            }
            return stops;
        }

        /** What this reading went without, as the reasons themselves, each once and with everywhere
         *  it was met. One projection, shared with the document that prints them
         *  ({@link WeakeningSet#observationCauses}). */
        public Set<Incompleteness.Met> gaps() {
            return measured.weakening().observationCauses();
        }

        /** Whether everything there was to see was seen. Only then does an unreached thing mean
         * nothing reaches it, rather than nothing was watching. */
        public boolean complete() {
            return measured instanceof Measurement.Complete<Observed>;
        }

        /**
         * Whether the arms were asked for and not produced.
         *
         * <p>The rows then ran without instrumentation and carry no arms at all, which reads
         * exactly like a body no row goes through. Not the same as arms nobody asked for.
         */
        public boolean armsUnseen() {
            return gaps().stream()
                    .anyMatch(gap -> gap.fact().code()
                            == Incompleteness.Code.INSTRUMENTATION_ABSENT);
        }

        /**
         * Whether some rows were never seen at all, as against seen and not finished.
         *
         * <p>The difference decides who has to notice. A row that ran out of time is here, and says
         * so: its state is dropped rather than read, so it arrives with no inputs and no expected arm
         * and every measure that reads a row finds one it cannot place. A source that could not be
         * evaluated leaves no row to find — the rows it holds may cover anything, and a measure over
         * the rows that remain is a measure over some of them with nothing in it to say so.
         *
         * <p>Which codes say it is each code's own answer ({@link Incompleteness.Code#leftNoRowRead}).
         */
        public boolean someRowsUnseen() {
            return gaps().stream().anyMatch(gap -> gap.fact().code().leftNoRowRead());
        }
    }

    /**
     * Every behavior of one module, with what its sources saw and what stopped them.
     *
     * <p>A reason with no behavior to attach it to — a source nothing could read the contents of —
     * belongs to all of them: which rows it holds is what could not be read, so nothing about any
     * behavior it may write rows for is settled.
     */
    static Map<String, RowReading> rowsOf(Db db, String module) {
        Output.RowsRead.Of read = db.ask(new Output.RowsRead(module)).value();
        if (read == null) {
            return Map.of();
        }
        Map<String, RowReading> out = new LinkedHashMap<>();
        // What ran, which is what a measure is counted over. A row nothing came back for is not a
        // row a measure reads and is not one it may pass over either: what it would have covered is
        // unknown, which is what the gaps beside it say.
        read.byBehavior().forEach((behavior, its) ->
                out.put(behavior, RowReading.of(its.ran(), read.gapsFor(behavior), read.arms())));
        return new WithFallback(out, read.everywhere(), read.arms());
    }

    /** The map above, answering for a behavior nothing named with whatever stopped every source. A
     * behavior with no rows of its own is still not measurable where a source went unread. */
    private static final class WithFallback extends java.util.AbstractMap<String, RowReading> {

        private final Map<String, RowReading> known;
        private final RowReading fallback;
        private final boolean nothingEverywhere;

        WithFallback(Map<String, RowReading> known, List<Incompleteness> everywhere,
                     ArmObservation arms) {
            this.known = known;
            this.nothingEverywhere = everywhere.isEmpty();
            this.fallback = RowReading.of(List.of(), everywhere, arms);
        }

        @Override
        public RowReading get(Object key) {
            RowReading there = known.get(key);
            return there != null ? there : fallback;
        }

        @Override
        public RowReading getOrDefault(Object key, RowReading absent) {
            RowReading there = known.get(key);
            return there != null ? there : (nothingEverywhere ? absent : fallback);
        }

        @Override
        public Set<Entry<String, RowReading>> entrySet() {
            return known.entrySet();
        }

        /**
         * Two of these are one where they answer alike, which is over what is written down here and
         * not over the entries alone.
         *
         * <p>What this says is what it holds and what it answers for a name it has no entry for.
         * Compared as a map — which is what comparing the entries is — two of these would be one
         * wherever the rows agreed, and a compile that could read every source would be
         * indistinguishable from one that could not read any of them.
         */
        @Override
        public boolean equals(Object other) {
            return other instanceof WithFallback that && known.equals(that.known)
                    && fallback.equals(that.fallback)
                    && nothingEverywhere == that.nothingEverywhere;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(known, fallback, nothingEverywhere);
        }
    }

    /**
     * Rows that would fill what every behavior of one module has not covered.
     *
     * <p>Its own key rather than part of the coverage, because filling the combinations searches the
     * pair space, which nobody who only wanted a report should pay for. The rows at the edges are not
     * that: {@link Boundaries} builds one value per line to find out whether a line can be written at,
     * and the row that comes of it is read from there rather than searched for again.
     *
     * <p>The two kinds of row stay apart in the answer. Filling a combination and writing a row at an
     * edge are different requests, asked with different flags, and a caller that merged them could not
     * take one without the other.
     *
     * <p>What a row of this behavior stands its dependencies in with is not here. A row of a
     * behavior with nothing to fill can still be owed for a declaration's line, and such a row
     * needs one too — so it is asked of every behavior that contributes a row rather than of the
     * fillings, which are only some of them.
     */
    public record Filling(souther.compiler.partition.FillResult composed,
                          Generator.GenerationResult boundaries,
                          Generated.RowsForRules rules,
                          Generated.RowsForCases cases,
                          List<GenerationDisposition> generation,
                          List<Generator.GeneratedRow> callSeeds) {

        public Filling {
            generation = List.copyOf(generation);
            callSeeds = List.copyOf(callSeeds);
        }

        /**
         * This filling holding {@code cases} for the cases a statement draws inside itself, and
         * {@code seeds} for the rows the callees' inputs seed.
         */
        Filling holding(Generated.RowsForCases cases, List<Generator.GeneratedRow> seeds) {
            return new Filling(composed, boundaries, rules, cases, generation, seeds);
        }

        /**
         * The rows composed for lines the rows do not tell from the lines beside them.
         *
         * <p>Read off the dispositions rather than kept beside them. A row here is what the search
         * at such a line came to, and the disposition is where that answer already is — held twice,
         * a block could offer a row the account beside it says was never composed.
         *
         * <p>Its own list because no other holds it. A row at a point of a line is offered from the
         * module's account of the points, and this row is not at a point: what it answers is the
         * line as a whole, and it is composed under a condition no point states.
         */
        public List<Generator.GeneratedRow> tellingLinesApart() {
            return tellingLinesApart(generation);
        }

        /** The same, of dispositions not yet held by a filling. */
        static List<Generator.GeneratedRow> tellingLinesApart(
                List<GenerationDisposition> generation) {
            List<Generator.GeneratedRow> out = new ArrayList<>();
            for (GenerationDisposition each : generation) {
                if (each.finding().about() instanceof About.ALineTheRowsDoNotTellFromAnother
                        && each.outcome() instanceof GenerationOutcome.Generated made) {
                    out.addAll(made.candidates());
                }
            }
            return List.copyOf(out);
        }
    }

    /**
     * One finding, and what the generator can do about it.
     *
     * <p>Held as a pair rather than as rows with the finding forgotten, because what an author needs
     * to read is which part of the shortfall was answered and which was not. A block that printed
     * only what it managed reads as though it filled everything.
     *
     * <p>Named for generation and not for gaps, which is what it used to be called. A gap is what a
     * build refuses over, and that is not what decides whether a row can be composed for a
     * finding: the two are separate readings of one set of findings, and a name that said gap kept
     * the older arrangement alive in every reader that met it.
     */
    public record GenerationDisposition(Finding finding, Optional<ObligationIdentity> item,
                                        GenerationOutcome outcome) {

        public GenerationDisposition {
            item = item == null ? Optional.empty() : item;
        }
    }

    /**
     * What a generation of one behavior would look for rows for.
     *
     * <p>Asked ahead of composing anything, because two surfaces put it and only one of them is
     * about to compose. An offer standing beside a declaration is asked on every cursor move and
     * has to answer without a decoder run; the block behind it is composed once, by somebody who
     * took the offer. Held as two questions, the offer read the findings and the lines while the
     * plan took its classes off the partition measure and its rules off the half of the account the
     * offer never asked for — and a behavior whose only work was the classes was offered nothing
     * and had a block written for it.
     *
     * <p>So the criterion is one criterion. The plan a search walks and the rules it settles are
     * built from this, the points say a boundary search is worth making and leave what it finds to
     * it, and what an offer is made on is whether any of them holds something.
     */
    public record RowsOwed(String name, String behavior) implements Key<RowWork> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<RowWork> compute(Db db) {
            // The whole account, which is where the arms, the pairs, the meetings and the rules
            // were established. The classes are the partition measure's and the points are the
            // obligations', both below. Read through the one way in, so that the half a surface
            // forgets to ask for is not a half this one can forget either.
            List<Finding> account = accountOf(db, name);
            Map<String, PartitionEvidence> coverage = db.ask(new Coverage(name)).value();
            if (account == null || coverage == null) {
                return Answer.absent();
            }
            // Only the findings the account can say are missing. A measurement that went without
            // something leaves the thing it names as one a row may already take, and work offered
            // against an obligation that is not established hands a person a row that may be in
            // the file in front of them. And an obligation no row can be shown writable at is not
            // missing either: a row offered there is one the compiler refuses.
            //
            // Here and not at each gathering below. The rule is one rule: a kind added to this
            // inherits it now rather than being the next place it is forgotten.
            List<Finding> owed = account.stream()
                    .filter(each -> each.subject().isBehavior(behavior))
                    .filter(Finding::established)
                    .toList();
            // The measure of this behavior's positions. Absent where the coverage holds none,
            // which is a name this module declares no behavior of: the coverage answers for every
            // behavior it prepared, so there is no such thing as a behavior it measured nothing
            // about. Read as owing no class, a question about nothing would reach the generation
            // as a behavior with nothing to write.
            PartitionEvidence measured = coverage.get(behavior);
            if (measured == null) {
                return Answer.absent();
            }
            Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
            CoverageSites.Plan sites = checked == null ? CoverageSites.Plan.NONE : checked.plan();

            // Every place a run through an owed arm is recorded at, and not the one the finding
            // named. A helper carrying a fork is spliced into each call site, so what steers a row
            // into one splice is not what steers it into another — and asked at a single
            // occurrence the answer was whichever the walk wrote first.
            //
            // In the order the findings were established, which is the order this build raised
            // them in. Handed over as a list rather than as the set that kept them once apiece:
            // what a plan is asking for is the order, and this is where what the order means is
            // known.
            LinkedHashMap<CoverageSites.Obligation, List<ArmProbe>> arms = new LinkedHashMap<>();
            List<ObligationIdentity.OfAFallbackPairCell> pairs = new ArrayList<>();
            List<ObligationIdentity.OfACombinationOfDecisions> meetings = new ArrayList<>();
            Set<DecisionRule> rules = new LinkedHashSet<>();
            Set<ReplacementOwed> replacements = new LinkedHashSet<>();
            for (Finding finding : owed) {
                switch (finding.about()) {
                    // A combination the body settles together is where an arm is looked for and is
                    // not itself owed a row — nothing reports one — so what is searched follows
                    // from the findings rather than from the shape of the search space.
                    case About.AnArmNoRowGoesThrough(CoverageSites.ArmSite arm) ->
                            arms.computeIfAbsent(arm.obligation(), of -> everyPlaceOf(sites, of));
                    case About.ACombinationOfTwoClassesNoRowIsIn(var combination) ->
                            pairs.add(combination);
                    // A meeting is not an arm — rows through every arm of a body can leave one
                    // unmade — so it is asked for in its own right and not reached through the
                    // arms it claims.
                    case About.ACombinationNoRowMakes(var combination) -> meetings.add(combination);
                    case About.ARuleNoRowTakes(var _, var ruled) -> rules.add(ruled.rule());
                    // A rewrite no row tells apart is owed the row it answers differently on,
                    // looked for the way the measure looked for it.
                    case About.ARewriteNoRowTellsApart(var _, var _, var _, var _, var lookFor) ->
                            replacements.add(lookFor);
                    // A class is read off the measure below and not off its finding. A finding is
                    // a gap something established, and a behavior no row names has none — which is
                    // not the same as having nothing to write, and is the case this walk would
                    // leave out.
                    case About.AClassNoRowIsIn _ -> { }
                    // A line is owed one row however many positions read it, so a coordinate of
                    // one is a finding standing over nothing to write. What is owed is asked of
                    // the points below.
                    case About.APointOfABorder _, About.APointOfADeclaredBorder _ -> { }
                    // And an input two lines part company at, which nothing composes a row for:
                    // rows here are composed at the points of one line, and the input this names
                    // is not one of those. It is named beside the finding, and a row there is the
                    // row this cannot write.
                    case About.ALineTheRowsDoNotTellFromAnother _ -> { }
                    // And a position of a total, whose weight nothing composes a row to show.
                    case About.ATiltOfADerivedValueNoRowShows _ -> { }
                    // A row is written here and what is left is its answer, which is the author's
                    // to write and nothing a search composes.
                    case About.AnUnansweredRow _, About.ARowAtAnArmAwaitsItsAnswer _ -> { }
                    // What the rows were seen doing, and the cases of an answer. A row composed
                    // for a class may apply an input case and the account says so where the rows
                    // are read; nothing is composed for one.
                    case About.ACaseNoRowExpects _, About.ACaseNothingWasSeenToProduce _,
                         About.ACaseNoRowAppliesItTo _ -> { }
                    // What this compiler could not read, and what it read to the end and found the
                    // model says nothing at. Neither is work a row does anything about.
                    case About.APositionNoLineDivides _, About.ARuleWithoutALine _,
                         About.AStepThatMayStopARun _, About.AStepWhoseStopIsNotShown _,
                         About.ARuleNothingClassified _, About.APositionThisCouldNotRead _,
                         About.APositionReadWiderThanItsRules _,
                         About.APositionWhoseRulesWereNotReached _,
                         About.AQuestionNothingAnswered _ -> { }
                }
            }
            // Once apiece and in the order the findings were read, which is what the set above
            // keeps and the list is what says. The same arrangement the classes are gathered in,
            // and for the reason the four beside them are lists: what is owed is handed on in the
            // order it is handed on in, and a set would leave that to whoever copied it.
            //
            // Bound here and nowhere else: this is the one place a fork's occurrences and the
            // account identity a row is offered under are both already in hand, and both are kept
            // rather than one of them being dropped for a reader downstream to work out again from
            // a different derivation.
            List<RowWork.Arm> armsOwed = arms.entrySet().stream()
                    .map(each -> new RowWork.Arm(new ObligationIdentity.OfAnArm(each.getKey()),
                            new Generator.ArmOwed(each.getValue())))
                    .toList();
            return Answer.of(new RowWork(
                    classesOwed(measured, db.ask(new Unanswered(name, behavior)).value()), armsOwed,
                    pairs, meetings, List.copyOf(rules), pointsOwed(db, name, behavior),
                    List.copyOf(replacements), unseenCasesOf(db, name, behavior)));
        }

        /**
         * The cases a statement of this behavior's decision draws inside itself that no row was
         * seen in.
         *
         * <p>The one derivation, asked of the measure of the decision and not of a finding: the
         * offer in front of a behavior and the search that composes the rows are handed this list
         * and read nothing of the decision again. Nothing where the rows were not all read — a
         * case unseen may be one a row sitting in a source that could not be evaluated is in, and
         * offering a row for it is telling a person to write what is there. And only the cases a
         * row can be looked for: the measure still reports the rest, and an offer for work nothing
         * can compose is a lightbulb that writes nothing.
         */
        private static List<CaseOfAStatement> unseenCasesOf(Db db, String name, String behavior) {
            Map<String, DecisionEvidence> decisions = db.ask(new Decides(name)).value();
            DecisionEvidence evidence = decisions == null ? null : decisions.get(behavior);
            Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
            if (evidence == null || byTarget == null || evidence.took().made().isEmpty()
                    || RowReadings.readingFor(byTarget, behavior).someRowsUnseen()) {
                return List.of();
            }
            BehaviorInputs inputs = inputsOf(db, name, behavior);
            return evidence.took().made().orElseThrow().unseenCases().stream()
                    .filter(each -> switch (each) {
                        case CaseOfAStatement.Search search -> search.canBeLookedFor();
                        // Asked of the plan the rewrite is made by, so that a case offered is a
                        // case the rewrite can write a row for.
                        case CaseOfAStatement.KeyOrder order -> inputs != null
                                && KeyOrderCandidates.canRewrite(order, inputs);
                    }).toList();
        }

        /**
         * The classes this behavior is owed a row at, in the words a plan is asked in.
         *
         * <p>The measure's own answer ({@link PartitionEvidence#classesOwed()}) and no reading of
         * it here. Reading the written rows a second time would be a list derived from something
         * other than the evidence, which is the arrangement this replaces.
         */
        private static List<ClassOfAPosition> classesOwed(PartitionEvidence evidence,
                                                          WhereNothingIsAnswered unanswered) {
            // Gathered once apiece and handed over in the order the measure holds the positions
            // and their classes in. The set keeps the once-apiece; the list is what says what the
            // order is.
            Set<ClassOfAPosition> out = new LinkedHashSet<>();
            for (PartitionEvidence.AxisClass owed : evidence.classesOwed()) {
                ClassOfAPosition at = new ClassOfAPosition(owed.axis().at(), owed.name());
                // Owed, and not one a row can be composed for: every row there reaches an
                // `unreachable` and is refused. What its finding says is undecided, not missing.
                if (unanswered.everyRowAt(Set.of(at)).isEmpty()) {
                    out.add(at);
                }
            }
            return List.copyOf(out);
        }

        /**
         * The points of {@code behavior}'s lines every row at which reaches an {@code unreachable},
         * as the account folded over every reading of each says.
         */
        static Set<souther.compiler.partition.BorderObligationPoint> restingOnAPremise(
                Db db, String module, String behavior) {
            List<BorderObligationPointAssessment> owed = db.ask(new Obligations(module,
                    new GenerationScope.Behavior(behavior),
                    HowALineIsRead.THE_RULES_ALONE)).value();
            Set<souther.compiler.partition.BorderObligationPoint> out = new HashSet<>();
            for (BorderObligationPointAssessment point : owed == null
                    ? List.<BorderObligationPointAssessment>of() : owed) {
                if (point.carriedBy(behavior)
                        && !ObligationDisposition.premisesIn(point.owed().open()).isEmpty()) {
                    out.add(point.point());
                }
            }
            return out;
        }

        /**
         * The points of the lines a row written for this behavior would settle.
         *
         * <p>Asked of what is owed rather than of the findings that stand at it. A report counts a
         * line once per coordinate it was read at and a row is owed once for the line, so the two
         * answer different questions.
         *
         * <p>This behavior's lines and its declarations' alike. A line an {@code invariant} drew is
         * not this behavior's finding — what a carried type says is the same wherever it is carried
         * — and a row written for a behavior carrying the type is what discharges it.
         *
         * <p>And only the lines this module answers for
         * ({@link BorderObligationPointAssessment#keptBy}). A module that carries an imported type
         * reads its lines and owes rows at none of them: the row belongs where the declaration is.
         */
        private static List<BorderObligationPointAssessment> pointsOwed(Db db, String module,
                                                                       String behavior) {
            List<BorderObligationPointAssessment> owed = db.ask(new Obligations(module,
                    new GenerationScope.Behavior(behavior),
                    HowALineIsRead.THE_RULES_ALONE)).value();
            return owed == null ? List.of()
                    : owed.stream().filter(point -> point.carriedBy(behavior)
                            && point.keptBy(module)
                            && point.owed().worthSearching()).toList();
        }

        /**
         * Every place a run through one arm of the model is recorded at.
         *
         * <p>Asked of the plan that numbered them, which is where a construct of the model and the
         * places it stands in the running tree are already related. The arm the finding named is
         * one of these, so the list is never empty for an arm anything was measured about.
         */
        private static List<ArmProbe> everyPlaceOf(CoverageSites.Plan plan,
                                                   CoverageSites.Obligation arm) {
            List<ArmProbe> out = new ArrayList<>();
            for (CoverageSites.ArmSite site : plan.arms(arm.behavior())) {
                if (site.obligation().equals(arm)) {
                    out.add(site.index());
                }
            }
            return out;
        }
    }

    public record Generated(String name, String behavior) implements Key<Filling> {

        @Override
        public String module() {
            return name;
        }

        /**
         * What a search of this module's behaviors filled.
         *
         * <p>Two of the queries it asks are asked and not read, for the reason written on
         * {@link Coverage#compute}: the ask is what records the edge, and taking it out changes
         * when this is recomputed.
         */
        @Override
        public Answer<Filling> compute(Db db) {
            // The whole account. A generation is a surface with a reader: what it offers rows for
            // is everything the model is owed, and a rule of a decision is one of those.
            List<Finding> findings = accountOf(db, name);
            Environment here = Environment.of(db, name, behavior);
            if (here == null) {
                return Answer.absent();
            }
            // This behavior's own, grouped here because that is what a generation is asked for.
            // What each finding is about is the finding's; a walk that read them out of a map keyed
            // by behavior would be reading the grouping as the answer.
            List<Finding> owed = findings == null ? List.of()
                    : findings.stream().filter(each -> each.subject().isBehavior(behavior)).toList();
            // What this run is asked for, settled before the search and before anything that can
            // stop it. Every way out of the generation below holds this same list, and the offer an
            // editor makes in front of it is made on the same criterion: what a row would be
            // written for is settled by RowsOwed and read here rather than gathered again.
            RowWork work = db.ask(new RowsOwed(name, behavior)).value();
            if (work == null) {
                return Answer.absent();
            }
            GenerationPlan asked =
                    GenerationPlan.of(here.subject(), work.classes(),
                            work.arms().stream().map(RowWork.Arm::target).toList(),
                            work.pairs(), work.meetings(), work.replacements(),
                            // A row for a rewrite here is one more row of the block, looked for
                            // under the figure the measure found it under.
                            new RewriteSearch(
                                    RewriteSearch.For.THE_BLOCK,
                                    db.ask(new Front.Adequacy()).value().measures()
                                            .rewriteRuns()));
            FillResult composed = here.searchedFor(asked);
            // The rows the requirement search already stood in each rule, which is where a row for
            // a rule comes from. Not a second search: settling whether a rule is owed a row is
            // composing a value, running it and asking what rule the run took, and a value that
            // came back certified is a row an author can be handed.
            // This behavior's readings and no others. What a finding of this behavior is about is
            // a line its own rules drew, and such a line is read only in the body that wrote it —
            // so a wider account walks readings this has no finding at, and a request about one
            // behavior pays for the searches of the rest.
            BorderAccount account =
                    accountFor(db, name, new GenerationScope.Behavior(behavior));
            // What the block holds already when the searches that follow the fill are asked for
            // rows: counted once for each row the block will hold, by the function that joins them.
            List<Generator.GeneratedRow> lines = Composition.atTheLines(
                    account == null ? null : account.rowsByCarrier().get(behavior));
            // The rows that tell a line from the line beside it are in the block before the rules'
            // are, and they depend on nothing a rule is: asked of those findings alone, so the room
            // the rules are told they have is the block's.
            List<Generator.GeneratedRow> apart = Filling.tellingLinesApart(dispositions(
                    owed.stream().filter(each ->
                            each.about() instanceof About.ALineTheRowsDoNotTellFromAnother).toList(),
                    RowsForRules.NOTHING, here.edges(), account, composed));
            RowsForRules rules = rowsForRules(db, name, behavior, work.rules(), here.observed(),
                    db.ask(new Front.Adequacy()).value().generation(),
                    Composition.stimuliBetween(behavior, composed.offers(), List.of(lines, apart)));
            List<GenerationDisposition> generation =
                    dispositions(owed, rules, here.edges(), account, composed);
            // And the rows for the cases a statement of the decision draws inside itself that the
            // rows leave unseen. Beside the rules and not among them: every rule may be taken and
            // a case inside one still be short.
            RowsForCases cases = rowsForCases(db, name, behavior, work.cases());
            return Answer.of(new Filling(composed,
                    offeredHere(behavior, here.edges(),
                            RowsOwed.restingOnAPremise(db, name, behavior)),
                    rules, cases, generation,
                    here.callSeeds(Stream.of(
                                    composed.offers().stream().map(FillResult.Offer::row),
                                    apart.stream(), rules.byRule().values().stream(),
                                    cases.byCase().values().stream())
                            .flatMap(rows -> rows).toList())));
        }

        /**
         * What a search of one behavior composes against, read once and handed to every search of
         * it: what it takes, where its rows are read at, which lines its rules draw, how its body
         * meets, and what its rows came to.
         *
         * <p>Apart from what a search is asked for. A generation offering rows for what the account
         * owes and a search for a row a rewrite of the body is told by are put to the same behavior
         * in the same environment, and an environment built by each would be two answers to what a
         * candidate of it is.
         */
        record Environment(Db db, String name, String behavior, CheckSurface prepared,
                           Hir.SpecBehavior spec, Sig sig,
                           MeasuredInput subject,
                           Partitions.Partitioning divided,
                           List<BorderAssessment> edges, CoverageRead.Read meetings,
                           Optional<SiteNumbering> numbering, RowReading observed) {

            /** The environment of {@code behavior}, or null where the module did not get far
             *  enough to have one. */
            static Environment of(Db db, String name, String behavior) {
                Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
                Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
                Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
                // What a row is offered for is what the coverage found, so a coverage that did not
                // answer leaves this nothing to offer from. Absence and not
                // `PartitionEvidence.NONE`: that answer says the model holds nothing to cover, and
                // read for this one it would turn a compile that stopped into a module with no
                // work in it.
                Answer<Map<String, PartitionEvidence>> coverage = db.ask(new Coverage(name));
                if (!prepared.present() || !scope.present() || !sigs.present()
                        || !coverage.present()) {
                    return null;
                }
                Bodies.Elaborated checked =
                        db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
                // What the plan's numbers mean, which a module whose bodies were not read has none
                // of. Taken off the value in hand rather than stood in for, so that such a module
                // says it has none.
                Optional<SiteNumbering> numbering =
                        checked == null ? Optional.empty()
                                : Optional.of(SiteNumbering.of(checked.numberingIdentity()));
                Map<String, RowReading> byTarget = db.ask(new RowReadings(name)).value();
                Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
                // What the guards above each place leave, asked once for the module and read by
                // every measure below — the same reason the reading of the input is.
                db.ask(new Arrived(name));
                // And what each behavior states about its answer, which draws lines of its own.
                db.ask(new Bodies.StatedContracts(name));
                Hir.SpecBehavior spec = specOf(prepared.value(), behavior);
                Partitions.Partitioning divided =
                        db.ask(new Divided(name, behavior)).value();
                if (spec == null || divided == null) {
                    return null;
                }
                // What this generation composes against, taken from the one classification of
                // what a measure of this behavior works from rather than looked up here. A
                // generation that read the signatures and the readings itself would be deciding a
                // second time what a missing entry means.
                if (!(BoundaryForMeasurement.of(sigs.value(), readInputs, spec)
                        instanceof BoundaryForMeasurement.Derived(
                                Sig sig, InputForMeasurement.Local(Hir.SpecBehavior _,
                                        InputDomain _)))) {
                    return null;
                }
                // Asked whatever the level is. Somebody asking for the rows is what a generation
                // is, and the rows at an edge are what a composed value settles — so this pays for
                // the composing because it is what was asked for, not because a dial was turned
                // up.
                List<BorderAssessment> edges = db.ask(new BoundarySearch(name, behavior)).value();
                if (edges == null) {
                    // A search that did not answer leaves this nothing to offer from, which is the
                    // reading the coverage above already gets. Read as no lines, the findings would
                    // be walked against a behavior said to have none — and the first one about a
                    // line would come back as the search and the finding being about different
                    // lines, which is a sentence about neither.
                    return null;
                }
                MeasuredInput subject = subjectOf(db, name, spec);
                if (subject == null) {
                    return null;
                }
                // The meetings of this body, read once for the module. A behavior with no entry is
                // one whose body was not lowered, which is nothing to search in rather than a
                // search that found nothing — and is the same condition the guards above answer
                // for.
                Map<String, CoverageRead.Read> met = db.ask(new Meets(name)).value();
                CoverageRead.Read meetings = met == null ? null : met.get(behavior);
                if (meetings == null) {
                    return null;
                }
                // What this behavior's rows came to, and what the classes they ran against
                // recorded. Read once and handed on: what a generation may make of the arms is a
                // fact about the run it is working from, which the reading carries.
                return new Environment(db, name, behavior, prepared.value(), spec, sig, subject,
                        divided, edges, meetings, numbering,
                        RowReadings.readingFor(byTarget, behavior));
            }

            /**
             * The rows that try this behavior with the inputs the rows of the behaviors it calls
             * give ({@link CallExampleSeeds}), beside {@code bases} the fill composed.
             *
             * <p>Nothing where the module did not get far enough to read the body or build a
             * value, which says nothing about what the callees' rows are worth.
             */
            List<Generator.GeneratedRow> callSeeds(List<Generator.GeneratedRow> bases) {
                InputReading input = inputReadingOf(db, name, spec);
                Bodies.Elaborated checked = db.ask(new Bodies.Observable(name, WITH_ITS_ROWS)).value();
                AnalysisBody analysis =
                        checked == null ? null : checked.analysisBodies().get(behavior);
                FixturesAtTheBoundary building = constructing(db, name);
                if (input == null || analysis == null || building == null) {
                    return List.of();
                }
                return CallExampleSeeds.rowsFor(db, name, subject, input, analysis,
                        checkAgainst(building, sig), bases,
                        RequiredDependencies.of(db, name, behavior).none(),
                        db.ask(new Front.Adequacy()).value().generation().rowLimit());
            }

            /** What a search of this behavior for {@code asked} composed. */
            FillResult searchedFor(
                    GenerationPlan asked) {
                try {
                    FixturesAtTheBoundary building = constructing(db, name);
                    return rowsFor(spec, sig, meetings, asked,
                            baselines(spec, sig, prepared),
                            numbering,
                            observed,
                            building,
                            runningRowsOf(db, name, trialling(db, name), behavior, sig,
                                    RequiredDependencies.of(db, name, behavior)),
                            // What every row this composes stands the dependencies in with, settled
                            // before the search so that a candidate is run in the environment the
                            // row it becomes goes out with.
                            looking -> supplying(db, name, behavior, subject, building, looking),
                            // And what gets a row past each comparison of the body, read off the
                            // borders the search above already walked.
                            heldBy(subject, edges, divided.reaching()),
                            db.ask(new Unanswered(name, behavior)).value(),
                            db.ask(new Front.Adequacy()).value().generation());
                } catch (LinkageError e) {
                    // There is no runtime to link the generated classes against, so nothing can be
                    // built to find out what a model admits. Saying so is not the same as saying
                    // the combinations are impossible, so none of them is reported as one.
                    // Classes that were generated wrongly are not this, and end the run, and nor is
                    // a class that failed to initialize.
                    EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(e);
                    //
                    // Caught around the search and not around the answer. A finding's answer is
                    // owed whatever the search did, and a failure that skipped the walk over the
                    // findings would take them out of a list that is meant to hold every one —
                    // which is the same defect the list was written against, arriving as control
                    // flow rather than as a value.
                    return FillResult.nothingWasLookedFor(asked,
                            Generator.UnresolvedCombination.Reason.LINKAGE_FAILED,
                            List.of(new GenerationReason
                                    .LinkageFailed(behavior)));
                }
            }
        }

        /**
         * What the generator can do about each finding, and about every one of them.
         *
         * <p>Every finding, and not the ones a build refuses over. Those are two questions asked of
         * one set of findings, and the first used to be the doorway of the second — so a finding
         * nobody had asked to be held to went unanswered, and no strategy could be written for one
         * until something gated on it first. What a build refuses over does not reach this.
         *
         * <p>Walked over the findings rather than over the strategies, which is the other half. A
         * walk over the strategies answers for the findings somebody wrote a strategy for and
         * leaves the rest unmentioned, and a block that says nothing about a finding it printed two
         * lines above reads as though it had filled everything.
         *
         * <p>Which answer a finding gets is decided by whether a strategy takes findings of that
         * kind, and never by what a search came back with. A finding row synthesis is not about at
         * all is {@link GenerationOutcome.NotApplicable}, which is not a strategy waiting to be
         * written: nothing anyone writes turns a measure this compiler could not make into a row
         * somebody can write. The shapes are listed one at a time so that one added later does not
         * compile until somebody has said which of the four it is.
         */
        private static List<GenerationDisposition> dispositions(List<Finding> findings,
                                                      RowsForRules rules,
                                                      List<BorderAssessment> edges,
                                                      BorderAccount account,
                                                      souther.compiler.partition.FillResult
                                                              composed) {
            List<GenerationDisposition> out = new ArrayList<>();
            for (Finding finding : findings) {
                GenerationOutcome none = whereNoRowCouldAnswer(finding.about());
                // Before everything else that is asked of the finding, the class among them: what
                // a row here comes to is settled by the body whatever measure named the place, and
                // it is a row the compiler refuses.
                if (!finding.premises().isEmpty()) {
                    none = new GenerationOutcome.NotApplicable(GenerationOutcome.NotApplicable
                            .Reason.EVERY_ROW_HERE_REACHES_AN_UNREACHABLE);
                }
                // A finding the account cannot call missing was not asked for, and this is where
                // that is said. The reading of the runs is what is in the way rather than anything
                // about the thing itself, and a row is not offered against an obligation nothing
                // has established — so the search was never handed it and has no answer to read.
                // One place, for every kind that is gathered from the findings: written at each
                // reader, it was written at one of them.
                //
                // The two that are not. A row at a line is owed by the account and what became of
                // it is the account's to say; a class is gathered from what the partition measure
                // established rather than from a finding, so it was searched for and the search's
                // own word for what stopped it is the better answer.
                //
                // A combination the classes do not say exist is the same: it is searched for before
                // the findings are made, and where that came to no row it is not owed one.
                if (none == null && finding.about() instanceof About.OfAnObligation
                        && !(finding.about() instanceof About.APointOfABorder)
                        && !(finding.about() instanceof About.AClassNoRowIsIn)
                        && (!finding.weakenedBy().isEmpty()
                                || (finding.about() instanceof About.ACombinationNoRowMakes
                                        && !finding.established()))) {
                    none = new GenerationOutcome.NotApplicable(
                            GenerationOutcome.NotApplicable.Reason.THE_MEASURE_DOES_NOT_ESTABLISH_THIS);
                }
                out.add(new GenerationDisposition(finding, itemOf(finding),
                        none != null ? none
                        : switch (finding.about()) {
                            // Asked of the module's account, which is where a row for a point is
                            // searched for, and asked of the line: the finding is about the point
                            // however many readings there are, and a row composed at any of them
                            // answers it.
                            case About.APointOfABorder(var point) ->
                                    account.outcomeForTheLine(point.point());
                            case About.ACaseNoRowAppliesItTo(var _, var _, var owed) ->
                                    atCase(owed, composed);
                            case About.AClassNoRowIsIn(var missing) -> atClass(missing, composed);
                            case About.ACombinationOfTwoClassesNoRowIsIn(var combination) ->
                                    atPair(combination, composed);
                            case About.ACombinationNoRowMakes(var meeting) ->
                                    atMeeting(meeting, composed);
                            case About.AnArmNoRowGoesThrough(var arm) -> atArm(arm, composed);
                            case About.ARuleNoRowTakes(var _, var ruled) ->
                                    atRule(ruled.rule(), rules);
                            case About.ARewriteNoRowTellsApart(var _, var _, var _, var _,
                                    var lookFor) -> atRewrite(lookFor, composed);
                            // Asked of the search that was made at the line rather than of the
                            // finding's own reading of it. A finding is made wherever the lines
                            // were read, and a reading made without composing has no search to
                            // report — so what a row here came to is looked up in the reading this
                            // generation searched.
                            case About.ALineTheRowsDoNotTellFromAnother untold ->
                                    tellingApart(untold, edges);
                            case About.ATiltOfADerivedValueNoRowShows _ ->
                                    throw new IllegalStateException(finding.about().toString());
                            // The ones above, which is what `none` was not null for.
                            // A line a declaration is owed is not one of this behavior's findings,
                            // so nothing reaches here with one.
                            case About.APointOfADeclaredBorder _,
                                    About.ACaseNoRowExpects _, About.ACaseNothingWasSeenToProduce _,
                                    About.ARowAtAnArmAwaitsItsAnswer _, About.AnUnansweredRow _,
                                    About.APositionNoLineDivides _,
                                    About.APositionThisCouldNotRead _,
                                    About.ARuleWithoutALine _, About.ARuleNothingClassified _,
                                    About.AStepThatMayStopARun _,
                                    About.AStepWhoseStopIsNotShown _,
                                    About.APositionWhoseRulesWereNotReached _,
                                    About.APositionReadWiderThanItsRules _,
                                    About.AQuestionNothingAnswered _ ->
                                    throw new IllegalStateException(finding.about().toString());
                        }));
            }
            return out;
        }

        /**
         * What the search for a row telling {@code untold}'s line from the one beside it came to.
         *
         * <p>Found by the obligation the finding is about, in every line that reads it
         * ({@link ARowTellingTheLinesApart#ofObligation}). A finding is made wherever the lines
         * were read, and a line that composed nothing carries no search, so the answer is the
         * searched line's — asked of the finding's own, or of whichever line came first, a run
         * that composed a row would report that nothing was offered.
         *
         * <p>Refused rather than answered where this generation searched no such obligation. The
         * finding and the search would then be about different lines, which is two of this
         * compiler's answers disagreeing rather than a line nothing offers a row for.
         */
        private static GenerationOutcome tellingApart(About.ALineTheRowsDoNotTellFromAnother untold,
                                                      List<BorderAssessment> edges) {
            BorderObligationId obligation = untold.line().border().obligation();
            return ARowTellingTheLinesApart.ofObligation(edges, obligation)
                    .orElseThrow(() -> new IllegalStateException("a finding about a line this"
                            + " generation searched no reading of: " + obligation))
                    .outcome(untold.direction());
        }

        /**
         * What a row would be offered for, which the finding says of itself.
         *
         * <p>Asked of the finding and worked out nowhere. Whether a finding is about something a
         * row is owed for is the shape's own answer ({@link About.OfAnObligation}) and so is which
         * thing it is, so there is nothing here to decide: a walk that named the obligation again
         * would be a second identity for one thing, free to say something the account never said —
         * which is what the case of an input had, and why a case and the class of its position
         * could be two entries of one account.
         *
         * <p>Empty for the rest, which are findings no row answers: a measure this compiler could
         * not make, a position the model draws no line through, a row waiting for its answer.
         */
        private static Optional<ObligationIdentity> itemOf(Finding finding) {
            return finding.about() instanceof About.OfAnObligation it
                    ? Optional.of(it.obligationIdentity()) : Optional.empty();
        }

        /**
         * What a row composed for something that asks nothing of the dependencies stands them in
         * with.
         *
         * <p>Every dependency the behavior requires, answered out of what its own answer type
         * leaves. A row for a class or an arm is composed from what the positions divide into and
         * says nothing about what a dependency answers; a row of a behavior that requires one is
         * still a row nothing applies, so what it takes to be run goes out with it.
         *
         * <p>Composed once for the behavior rather than once per row. What the way asks is what
         * differs between rows, and these are the answers of a way that asks nothing — so a value
         * per row would be the same value composed as many times as the block is long.
         *
         * <p>What could not be composed comes back as that and not as nothing to compose. A row
         * offered without a stand-in it needs is a row a person completes and cannot run, so the
         * rows of such a behavior are held back where they are read — which takes telling the two
         * apart, and an empty list tells nobody anything.
         *
         * <p><b>One per way of answering them, which a way asking nothing may leave several of.</b>
         * A union answer nothing narrows is answered by a value of any of its cases, and which case
         * a row carries decides which of the body's ways it goes down. Each is searched with, and
         * what the search comes to is what all of them came to together.
         */
        private static Iterable<souther.compiler.partition.StandInAttempt> supplying(
                Db db, String module, String behavior,
                souther.compiler.partition.MeasuredInput subject,
                FixturesAtTheBoundary building, LookingForARow looking) {
            AnswersForARule answers = answering(db, module, behavior, subject, building);
            return answers == null
                    ? List.of(new souther.compiler.partition.StandInAttempt(
                            new AnswersStoodIn.NothingComposed(Generator
                                    .UnresolvedCombination.Reason
                                    .NOTHING_STANDS_IN_FOR_A_DEPENDENCY),
                            souther.compiler.partition.CompositionAccount.NOTHING))
                    : answers.of(souther.compiler.partition.AnswersDemanded.NOTHING, looking);
        }

        /**
         * A row for each rule of this behavior something was seen standing in.
         *
         * <p>Read off the search that settled which rules are owed a row rather than searched for
         * again. That search composes a value, runs it and asks the reading which rule the run
         * took, and keeps it only where the answer is this rule — so what it holds is a stimulus
         * certified to take the way, which is the whole of what a row for one is. Composed a second
         * time here, the two searches would be free to come to different values for one rule, and
         * the block would offer a row the account had settled nothing with.
         *
         * <p>Which rules those are is handed in ({@link RowsOwed}) rather than read off the
         * findings here. It is the same list the offer in front of the block is made on, and read
         * a second time here the two would be free to disagree about what this behavior owes.
         */
        private static RowsForRules rowsForRules(
                Db db, String module, String behavior, List<DecisionRule> asked,
                RowReading observed,
                souther.compiler.partition.AdequacyPolicy.OfTheGeneration budget,
                Set<RowKey> alreadyInTheBlock) {
            if (asked.isEmpty()) {
                return new RowsForRules(asked, Map.of(), null);
            }
            Set<RowKey> holds = new HashSet<>(alreadyInTheBlock);
            // Rows exist that nothing read, so what is left uncovered is unknown and a row handed
            // to a person may already be sitting in the file that could not be evaluated. The same
            // answer the fill gives, for the same reason: a row for a rule is a row.
            if (observed.someRowsUnseen()) {
                return new RowsForRules(asked, Map.of(),
                        Generator.UnresolvedCombination.Reason.THE_ROWS_WERE_NOT_READ);
            }
            Map<DecisionRule, SettledAcross> settled =
                    db.ask(new DecisionSearch(module, behavior)).value();
            if (settled == null) {
                return new RowsForRules(asked, Map.of(), null);
            }
            // Whether a rule was asked about, asked of what was asked rather than of where it comes
            // in it: the list says the order the rules are handed on in and this is a membership
            // question, which is the one thing that order has nothing to do with.
            Set<DecisionRule> wasAsked = new HashSet<>(asked);
            Map<DecisionRule, Generator.GeneratedRow> out = new LinkedHashMap<>();
            boolean stopped = false;
            for (Map.Entry<DecisionRule, SettledAcross> each : settled.entrySet()) {
                if (!wasAsked.contains(each.getKey())
                        || !(each.getValue().requirement()
                                instanceof RuleRequirement.Required(var stoodBy))) {
                    continue;
                }
                // What one block may hand a person, counted over every row in it. A body of five
                // independent decisions states as many rules as their ways multiply to, and a
                // block with a row apiece is the list nobody reads that the limit stands between
                // an author and. Where it stops, the rules left over say so rather than going
                // quiet. A row the block holds already takes no room: it is one row for both.
                Generator.GeneratedRow row = new Generator.GeneratedRow(
                        List.of(new Generator.Purpose.ForADecisionRule(each.getKey())),
                        stoodBy.inputs(), stoodBy.answers());
                RowKey key = RowKey.of(behavior, row);
                if (!holds.contains(key) && holds.size() >= budget.rowLimit()) {
                    stopped = true;
                    break;
                }
                holds.add(key);
                out.put(each.getKey(), row);
            }
            return new RowsForRules(asked, out, stopped
                    ? Generator.UnresolvedCombination.Reason.THE_BLOCK_IS_AS_LONG_AS_IT_MAY_BE
                    : null);
        }

        /**
         * The rules a run was asked to offer a row for, the rows it offers, and why the rest have
         * none.
         *
         * <p>The three together because a rule with no row here is not a rule nothing stood in: the
         * requirement search stood something in every one of these, and what is missing is a row in
         * this block. Held apart, whoever answered for such a rule would have an absence to make a
         * sentence out of.
         *
         * <p><b>Asked for and composed are two sets.</b> What this run was set is every rule the
         * account reports missing; what it composed is as many of those as the block has room for.
         * Read off the second, a rule the limit stopped at would be a rule nobody weighs a row
         * against — and a row composed for a class that happens to take that rule as well would
         * discharge it with nothing in a position to notice, which is the whole of what one
         * identity for the two was introduced to make possible.
         *
         * <p><b>Asked for, in the order it was asked.</b> What a run is set is handed to it in the
         * order the measurement's findings name the rules ({@link RowWork}), and that order goes on
         * to be part of the order a person is shown the items of a block in
         * ({@code Settlements#requested}). So it is held as the sequence it is: a set says two runs
         * asked the same thing whichever order they were asked it in, which is not what the reader
         * downstream is reading.
         *
         * @param asked         every rule this behavior is owed a row for, in the order it was
         *                      asked for them
         * @param byRule        the row a person is handed for each rule that has one
         * @param whyNotTheRest null where every rule asked for has one
         */
        public record RowsForRules(List<DecisionRule> asked,
                                   Map<DecisionRule, Generator.GeneratedRow> byRule,
                                   Generator.UnresolvedCombination.Reason whyNotTheRest) {

            /** A run that was asked for no rule's row, which is what a behavior nothing searched
             *  has. An answer and not an empty map standing in for one. */
            public static final RowsForRules NOTHING =
                    new RowsForRules(List.of(), Map.of(), null);

            public RowsForRules {
                asked = List.copyOf(asked);
                byRule = Ordered.map(byRule);
                if (!asked.containsAll(byRule.keySet())) {
                    throw new IllegalArgumentException(
                            "a row was composed for a rule this run was not asked about");
                }
            }
        }

        /**
         * A row for each case a statement of the decision draws inside itself that no row was seen
         * in, where the search for one composed a row that was seen in it.
         *
         * <p>Asked for and composed are two sets, as a rule's are: what this run was set is every
         * case the rows leave unseen, and what it composed is as many of those as the block has
         * room for and a search found. A case with no row here was not found, which is not the
         * case being out of reach.
         *
         * @param asked  every case the rows leave unseen, in the order the reading met them
         * @param byCase the row a person is handed for each case that has one
         */
        public record RowsForCases(List<CaseOfAStatement> asked,
                                   Map<CaseOfAStatement, Generator.GeneratedRow> byCase) {

            /** A run that was asked for no case's row. */
            public static final RowsForCases NOTHING = new RowsForCases(List.of(), Map.of());

            public RowsForCases {
                asked = List.copyOf(asked);
                byCase = Ordered.map(byCase);
                if (!asked.containsAll(byCase.keySet())) {
                    throw new IllegalArgumentException(
                            "a row was composed for a case this run was not asked about");
                }
            }
        }

        /**
         * The rows the case search composed, one for each unseen case it found a row for. How many
         * of them the block has room for is the block's to say ({@link Composition#within}), where
         * every row that goes into it is known.
         *
         * <p>Left to the rows already read: where some row of the module was not read, a case
         * unseen may be one a row already sitting in that source is in, and handing a person a row
         * for it is telling them to write what is there.
         */
        private static RowsForCases rowsForCases(Db db, String name, String behavior,
                                                 List<CaseOfAStatement> unseen) {
            if (unseen.isEmpty()) {
                return RowsForCases.NOTHING;
            }
            Map<CaseOfAStatement, RowToRun> found = db.ask(new CaseSearch(name, behavior)).value();
            if (found == null) {
                return RowsForCases.NOTHING;
            }
            Map<CaseOfAStatement, Generator.GeneratedRow> out = new LinkedHashMap<>();
            for (CaseOfAStatement each : unseen) {
                RowToRun row = found.get(each);
                if (row == null) {
                    continue;
                }
                out.put(each, new Generator.GeneratedRow(
                        List.of(new Generator.Purpose.ForACaseOfAStatement(each)), row.inputs(),
                        row.answers()));
            }
            return new RowsForCases(unseen, out);
        }

        /**
         * The row the requirement search stood in one rule.
         *
         * <p>There is always one. A rule is a finding only where that search came back with a value
         * it had run and seen take the way, so a finding here with no row is the two readings of
         * one search's answer disagreeing rather than a search that came to nothing.
         */
        private static GenerationOutcome atRule(DecisionRule rule, RowsForRules rules) {
            Generator.GeneratedRow row = rules.byRule().get(rule);
            if (row != null) {
                return new GenerationOutcome.Generated(List.of(row));
            }
            if (rules.whyNotTheRest() == null) {
                throw new IllegalStateException(
                        "a rule is owed a row, nothing stood in it and nothing says why: " + rule);
            }
            // The word this search came back with, and nothing of this compiler's beside it: what
            // a rule was owed a row for is answered by the rows already composed, so no search of
            // this one's ran into a figure.
            return new GenerationOutcome.CannotGenerate(
                    CameToNothing.metNothing(new Generator.UnresolvedCombination(
                            List.of(), rules.whyNotTheRest())));
        }

        /**
         * The arm's own attempt, read off what the search for the combinations made.
         *
         * <p>A combination of the body's own decisions is a way through each of the forks it reads,
         * so a row composed for one takes an arm of each — and the row that answers a finding about
         * one of them is found by that arm's own number. The two searches used to be two worlds:
         * the combinations composed rows before any finding was consulted, while the finding about
         * an arm was told nothing composes an input for one. Both were true and they were about the
         * same rows.
         *
         * <p>And where nothing was tried, what the reading of the body says about arriving at the
         * arm — which is an answer about the arm and never an absence. An arm no combination
         * claimed used to have no entry at all, and the sentence read off that absence said rows
         * are composed for classes and combinations and nothing takes this arm, of a body two of
         * whose own classes walk straight into it.
         *
         * <p>There is no absence to read now. A fill is total over the plan it was asked with, and
         * this finding is one of the arms that plan names — so the entry is there whatever the run
         * did, including the runs that never looked at anything.
         */
        private static GenerationOutcome atArm(
                CoverageSites.ArmSite arm,
                souther.compiler.partition.FillResult composed) {
            // Asked at the place this finding names, of the arm the run was asked about. A finding
            // names one site of the arm it is about and the plan is asked for every splice of it,
            // so a key built from the one site alone found nothing wherever the arm stood in the
            // body more than once.
            souther.compiler.partition.ArmDisposition answer =
                    composed.discharge().at(arm.index());
            if (answer == null) {
                throw new IllegalStateException(
                        "a finding names an arm this run was not asked about: " + arm.index());
            }
            return switch (answer) {
                case souther.compiler.partition.ArmDisposition.Built built ->
                        new GenerationOutcome.Generated(List.of(composed.rowFor(built.rowId())));
                // What every place a row was looked for came to, all of it. They are not one fact
                // and they do not order against each other: one the model refuses says the arm may
                // be unreachable, one the search stopped at says nothing at all, and a reader
                // handed whichever came first was handed the order the search happened to walk.
                case souther.compiler.partition.ArmDisposition.Unresolved none ->
                        new GenerationOutcome.CannotGenerate(none.why());
                case souther.compiler.partition.ArmDisposition.NoWayIn none ->
                        nothingReaches(none);
            };
        }

        /**
         * What the search for a row the rewrite answers differently on came to, in the words every
         * other search's answer is written in: the row, or how the search ended. Rows composed and
         * answered alike are candidates that were not witnesses, and never that the rewrite answers
         * alike everywhere.
         */
        private static GenerationOutcome atRewrite(ReplacementOwed lookFor,
                                                   FillResult composed) {
            ReplacementDisposition answer =
                    composed.discharge().at(lookFor);
            if (answer == null) {
                throw new IllegalStateException(
                        "a finding names a rewrite this run was not asked about: " + lookFor);
            }
            return switch (answer) {
                case ReplacementDisposition.Witnessed(var row) ->
                        new GenerationOutcome.Generated(List.of(composed.rowFor(row)));
                case ReplacementDisposition.NoneFound none -> {
                    List<CameToNothing> why = new ArrayList<>();
                    none.ended().forEach((each, met) -> why.add(cameToNothing(each, met)));
                    yield new GenerationOutcome.CannotGenerate(why);
                }
            };
        }

        /**
         * One way a search for a rewrite ended, with what was met there, in the words every other
         * search's answer is written in: the figures of this compiler's it met are what an author
         * raises, and are held as met beside the word ({@link CameToNothing#alsoMet}). A figure that
         * is no budget of the composing — how far a run went — is no number of this compiler's to
         * raise, and is the word's alone.
         */
        static CameToNothing cameToNothing(ReplacementDisposition.Ended each,
                                           ReplacementDisposition.Met met) {
            Set<CompositionBudget> budgets = EnumSet.noneOf(CompositionBudget.class);
            for (Figure figure : met.figures()) {
                if (figure instanceof Figure.Budget(var budget, var _)) {
                    budgets.add(budget);
                }
            }
            return CameToNothing.metNothing(new Generator.UnresolvedCombination(List.of(),
                    switch (each) {
                        case EVERY_ROW_ANSWERED_ALIKE ->
                                Generator.UnresolvedCombination.Reason.NO_CERTIFIED_WITNESS;
                        case RUNS_A_REWRITE_MAY_TAKE, A_FIGURE_OF_THE_COMPOSING,
                             A_RUN_DID_NOT_COME_BACK, A_RULE_REFUSED_A_CANDIDATE ->
                                Generator.UnresolvedCombination.Reason
                                        .THE_SEARCH_LEFT_SOMETHING_UNTRIED;
                        case ROWS_A_BLOCK_MAY_HOLD ->
                                Generator.UnresolvedCombination.Reason
                                        .THE_BLOCK_IS_AS_LONG_AS_IT_MAY_BE;
                        case NOTHING_WAS_COMPOSED, NOTHING_RAN ->
                                Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE;
                    })).alsoMet(budgets.isEmpty() ? CompositionShortfall.NONE
                    : CompositionShortfall.of(budgets));
        }


        /**
         * What a reader is told about an arm nothing was composed for, from what the reading of the
         * body says about arriving there.
         *
         * <p>Two kinds of news and the reading is what tells them apart. A run reaching the arm is
         * something the model settles — no row changes it, and asking an author to write one sends
         * them after a row that cannot exist. Everything else is this compiler falling short of
         * saying what steers a row there, and a row for such an arm may be the easiest one in the
         * file to write by hand.
         *
         * <p>Over every place the arm stands in, and the model has to settle all of them. One place
         * this compiler could not read the way to leaves a row for the arm writable, so the arm is
         * our shortfall however many of its other places the model refuses — and what is missing at
         * each of those places is carried whole, since they are not one fact and do not order
         * against each other.
         */
        private static GenerationOutcome nothingReaches(
                souther.compiler.partition.ArmDisposition.NoWayIn none) {
            if (none.theModelSettlesIt()) {
                return new GenerationOutcome.NotApplicable(
                        GenerationOutcome.NotApplicable.Reason.A_FACT_ABOUT_THE_MODEL);
            }
            SequencedSet<GenerationOutcome.NotSupported.Reason> missing = new LinkedHashSet<>();
            for (souther.compiler.reading.PathAccess access : none.access()) {
                if (access instanceof souther.compiler.reading.PathAccess.Unsupported(var why)) {
                    missing.add(switch (why) {
                        case NO_WAY_IN_CAN_BE_NAMED -> GenerationOutcome.NotSupported.Reason
                                .NO_WAY_INTO_THIS_ARM_CAN_BE_NAMED;
                        case WAYS_NOT_ENUMERABLE -> GenerationOutcome.NotSupported.Reason
                                .THE_WAYS_INTO_THIS_ARM_ARE_NOT_ENUMERABLE;
                        case WAYS_NOT_TOLD_APART -> GenerationOutcome.NotSupported.Reason
                                .THE_WAYS_INTO_THIS_ARM_ARE_NOT_TOLD_APART;
                        case MORE_WAYS_IN_THAN_ARE_READ -> GenerationOutcome.NotSupported.Reason
                                .MORE_WAYS_IN_THAN_THE_READING_HOLDS;
                        case RUNS_WHERE_SOMETHING_CALLS_IT -> GenerationOutcome.NotSupported.Reason
                                .THE_ARM_RUNS_WHERE_SOMETHING_CALLS_IT;
                        case THE_CONSTRUCTION_DECIDES_IT -> GenerationOutcome.NotSupported.Reason
                                .A_CONSTRUCTION_DECIDES_THIS_ARM;
                    });
                }
            }
            return new GenerationOutcome.NotSupported(missing);
        }

        /**
         * The class's own attempt, read off what the search for it made.
         *
         * <p>Found by identity — the position's own name and the class's own id — which is the same
         * pair the search was asked for. The rows it offers used to be matched back by the words in
         * their names, which is a spelling two positions of one type share, and it was the search
         * that decided what to compose while the finding went looking for something to claim.
         *
         * <p>Nothing is built here. The search is made once, where the rows are, and this reads
         * what it came to: a second attempt would be a second answer about one class, and the two
         * would differ the first time either side of the search moved.
         */
        private static GenerationOutcome atClass(PartitionEvidence.AxisClass missing,
                                                 souther.compiler.partition.FillResult composed) {
            // The spelling the search labels this class with, which is what the block prints beside
            // the rows. Written another way here, one class came out under two names — the
            // search's `c.f=C` and this one's `C at c.f` — and the block, which drops a line it has
            // already said, said the same fact twice because the two lines were not the same line.
            return atClass(missing.axis().at(), missing.name(), composed);
        }

        /**
         * The same, for a finding that names its class some other way.
         *
         * <p>One reader of what a search made, whatever the finding was about. A case of an input
         * and a class of a position are two findings about one class, and answering them from two
         * readings of one search is two answers that agree until either moves.
         *
         * <p>Total over the plan, so there is no absence here to interpret. A class this run was
         * not asked about is a finding and a plan disagreeing about what is owed, which is a defect
         * in this compiler rather than something to write a sentence about — the two are made from
         * one reading of the rows and cannot honestly differ.
         */
        private static GenerationOutcome atClass(souther.compiler.partition.AxisId at,
                                                 String classId,
                                                 souther.compiler.partition.FillResult composed) {
            souther.compiler.partition.ClassDisposition answer =
                    composed.discharge().at(new ClassOfAPosition(at, classId));
            if (answer == null) {
                throw new IllegalStateException(
                        "a finding names a class this run was not asked about: " + at + "=" + classId);
            }
            return switch (answer) {
                case souther.compiler.partition.ClassDisposition.Built built ->
                        new GenerationOutcome.Generated(List.of(composed.rowFor(built.rowId())));
                case souther.compiler.partition.ClassDisposition.Unresolved none ->
                        new GenerationOutcome.CannotGenerate(none.came());
            };
        }

        /**
         * What the search made of one combination of the body's decisions.
         *
         * <p>Read off the discharge, like the two beside it. What answers a meeting is a row a run
         * was watched settling the value by those decisions, and which row that was is the search's
         * to say.
         */
        private static GenerationOutcome atMeeting(
                ObligationIdentity.OfACombinationOfDecisions meeting,
                souther.compiler.partition.FillResult composed) {
            souther.compiler.partition.ClassDisposition answer =
                    composed.discharge().at(meeting);
            if (answer == null) {
                throw new IllegalStateException(
                        "a finding names a meeting this run was not asked about: " + meeting);
            }
            return switch (answer) {
                case souther.compiler.partition.ClassDisposition.Built built ->
                        new GenerationOutcome.Generated(List.of(composed.rowFor(built.rowId())));
                case souther.compiler.partition.ClassDisposition.Unresolved none ->
                        new GenerationOutcome.CannotGenerate(none.came());
            };
        }

        /**
         * What the search made of one combination of two classes.
         *
         * <p>Read off the discharge the way a class's answer is, and total over the plan for the
         * same reason: a finding and a plan disagreeing about what is owed is this compiler
         * answering two ways about one reading of the rows.
         */
        private static GenerationOutcome atPair(
                ObligationIdentity.OfAFallbackPairCell combination,
                souther.compiler.partition.FillResult composed) {
            souther.compiler.partition.ClassDisposition answer =
                    composed.discharge().at(combination);
            if (answer == null) {
                throw new IllegalStateException(
                        "a finding names a combination this run was not asked about: "
                                + combination);
            }
            return switch (answer) {
                case souther.compiler.partition.ClassDisposition.Built built ->
                        new GenerationOutcome.Generated(List.of(composed.rowFor(built.rowId())));
                case souther.compiler.partition.ClassDisposition.Unresolved none ->
                        new GenerationOutcome.CannotGenerate(none.came());
            };
        }

        /**
         * What the axes can do about a case of an input no row applies the behavior to.
         *
         * <p>A case of a position is one of the classes that position divides into, so the row that
         * answers this finding is the row composed for that class — asked for by the position's own
         * name and the class's own id, exactly as {@link #atClass} asks. The rows the search
         * produced used to be matched back by the words in their names, which is a spelling two
         * parameters of one type share.
         *
         * <p>Where the position has no axis, nothing takes the finding. Read off the axes rather
         * than off an empty row list, which would be the same as calling a search that found
         * nothing a fact about the model.
         */
        private static GenerationOutcome atCase(ObligationIdentity owed,
                                                souther.compiler.partition.FillResult composed) {
            // A case of an input nothing divides into classes. What this run composes rows from is
            // the classes of a position, so there is no position here for it to have looked at —
            // the same answer it gives for a class at a position this subject has no axis for.
            if (owed instanceof ObligationIdentity.OfAnInputCase) {
                return new GenerationOutcome.NotSupported(
                        GenerationOutcome.NotSupported.Reason.NO_AXIS_AT_THIS_POSITION);
            }
            return atCase(((ObligationIdentity.OfAClass) owed).classOfAPosition(), composed);
        }

        private static GenerationOutcome atCase(ClassOfAPosition owed,
                                                souther.compiler.partition.FillResult composed) {
            // Asked of the subject the search was made over, which is what says what this run had
            // classes for. Which class of which position the case is, is the finding's own answer
            // and is not worked out here: a second reading of it could name a class the account
            // does not keep, and then a row would be offered for one thing and weighed against
            // another.
            if (!composed.plan().subject().divides(owed)) {
                return new GenerationOutcome.NotSupported(
                        GenerationOutcome.NotSupported.Reason.NO_AXIS_AT_THIS_POSITION);
            }
            return atClass(owed.at(), owed.classId(), composed);
        }

        /**
         * What the edge strategy composed, read off what the boundary assessment already tried.
         *
         * <p>Its own answer and not the dispositions': a line is measured against the rows, and a
         * behavior no row names has no gap at any of its lines while every one of them is still a
         * row worth offering. Keying what is offered on what a build refuses would leave a model
         * with no rows at all — the one an author most wants rows for — with nothing.
         *
         * <p><b>The points this behavior is owed a row at, and no others.</b> The two points against
         * a line an {@code invariant} drew are the declaration's — one row settles the line however
         * many positions carry the type — and they are offered once, where the line is resolved
         * ({@link BorderAccount}). Offered from here as well, one authored line comes out as a row
         * per position of every behavior that carries it. The regions either side stay, because
         * where a region stops is settled by every other rule reaching this position.
         */
        private static Generator.GenerationResult offeredHere(
                String behavior, List<BorderAssessment> boundaries,
                Set<souther.compiler.partition.BorderObligationPoint> restingOnAPremise) {
            List<Generator.GeneratedRow> rows = new ArrayList<>();
            List<Generator.UnresolvedCombination> unresolved = new ArrayList<>();
            List<souther.compiler.partition.GenerationReason> stopped = new ArrayList<>();
            // What this behavior is owed a row for, as the values a row is composed at: one per
            // point, since a row at a point answers everything a row there is owed for.
            for (OwedBoundaryPoint point
                    : OwedBoundaryPoint.oneForEachPoint(OwedBoundaryPoint.across(boundaries)).at()) {
                // Not a point every row at which reaches an `unreachable`: a row there is one the
                // compiler refuses, and what a search of one reading came to is no account of a
                // row this block is short of.
                if (restingOnAPremise.contains(point.owed())) {
                    continue;
                }
                ItemAssessment.Owed each = point.item();
                // Every search of the point, because a block short of rows is short of what each of
                // them did not offer. One of them stands for none of the others: a reading searched
                // twice can have composed a row under one caller's conditions and been stopped
                // under the other's, and both are things this run has to account for.
                for (ItemAssessment.Attempt made : each.searches().each()) {
                switch (made) {
                    case ItemAssessment.Attempt.Built built -> rows.add(built.row());
                    // A search a budget of this compiler's ended came to nothing like any other,
                    // and what a block short of rows records is that nothing came of it. Which
                    // figure ended it is the point's own to say and is said where a reader asks
                    // about the point, not in a list of what this run did not offer.
                    case ItemAssessment.Attempt.Stopped why -> unresolved.add(why.why());
                    // And a search that ran to the end of what this compiler writes. It came to
                    // nothing the way the one above did, and what it writes some of is the point's
                    // own to say, in the same place — a list of what this run did not offer is no
                    // more the place for that than it is for a figure.
                    case ItemAssessment.Attempt.Unexhausted why -> unresolved.add(why.why());
                    // And a search whose answer was about less than the point had. It came to
                    // nothing in the same sense the two above did, and which figure made its answer
                    // short is the point's own to say, in the same place.
                    case ItemAssessment.Attempt.Limited why -> unresolved.add(why.why());
                    // And a point no search was made for, which the block is short of a row for
                    // like any other. Its word says that rather than saying what a search found.
                    case ItemAssessment.Attempt.Unplanned why -> unresolved.add(why.why());
                    case ItemAssessment.Attempt.Unresolved why -> {
                        unresolved.add(why.why());
                        // And where the decoders were out of reach, the block is short of rows it
                        // would otherwise have offered, which is a thing about this run rather than
                        // about the point. Read off the reason because that is where the search
                        // records it: a boundary search keeps no reasons list of its own, which is
                        // what the pairs half above takes its copy of this from.
                        if (why.why().reason()
                                == Generator.UnresolvedCombination.Reason.LINKAGE_FAILED) {
                            stopped.add(new souther.compiler.partition.GenerationReason
                                    .LinkageFailed(behavior));
                        }
                    }
                    // Nothing to build against. Does not arrive: the evaluation is asked only of a
                    // module that checked, so a module with no classes has no rows either, and a
                    // boundary with no rows behind it is undecided rather than missed. Reaching it
                    // takes the backend failing on a module that checked, which is a defect in the
                    // backend rather than a state of the source.
                    case ItemAssessment.Attempt.Unavailable _ ->
                            stopped.add(new souther.compiler.partition.GenerationReason
                                    .NothingToBuildAgainst(behavior));
                    // Nothing was searched for here, which is what the measurement says of a point a
                    // row already sits at and of one nothing measured. Neither is news: saying so
                    // per point would put the compiler's own bookkeeping in a list of an author's
                    // work.
                    //
                }
                }
                // A point the measurement does say is worth searching is a different thing, and it
                // is the same thing `atEdge` refuses: this walks what a search answered, so a hole
                // in it is the search having skipped a point it was asked about. A point left
                // unneeded is not one: everything a row there would be about is met by a row the
                // module has, and offering another would put a second row in front of an author
                // for a point they already wrote one for.
                if (!each.searches().ran() && !each.unneeded() && each.worthSearching()) {
                    throw new IllegalStateException("nothing was searched for at "
                            + point + ", which is worth searching");
                }
            }
            return new Generator.GenerationResult(rows, unresolved,
                    stopped.stream().distinct().toList());
        }

        /**
         * The values a row's positions can be composed against, in the order the search should try
         * them.
         *
         * <p>Two kinds, and the difference between them is what the model says. A row the author
         * wrote naming a value at each position is a set of values they reached for together, and
         * is an origin whole. A {@code let} of a parameter's own type is a value of that position
         * and says nothing about any other, so it is an origin for that position alone — every one
         * of them, since a second value is another value a reader recognises rather than a reason
         * to fall back on the classes, and never two of them put together here.
         *
         * <p>The names and nothing else. What each value is, is read where the row is read, by the
         * same reading a written row naming it goes through — so nothing here holds a copy of it to
         * disagree with.
         */
        private static List<Generator.Baseline> baselines(Hir.SpecBehavior spec, Sig sig,
                CheckSurface prepared) {
            List<Generator.Baseline> out = new ArrayList<>();
            // What the author has already written, first and whole. A row of theirs names a set of
            // values that go together, which is more than this can say of one value chosen per
            // position on its own — and it is the set they reached for, which is what makes a row
            // written against it read as one column moved.
            ValueName.Behavior behavior =
                    new ValueName.Behavior(prepared.module().name(), spec.name());
            for (Hir.Example block : prepared.examples()) {
                if (!block.isOf(behavior)) {
                    continue;
                }
                for (Hir.ExampleRow row : block.rows()) {
                    // A row handing over another number of inputs puts no value at any parameter,
                    // and no entry was minted for a name it writes.
                    if (!row.handsOver(spec.params().size())) {
                        continue;
                    }
                    Optional<Generator.Baseline> named = namesIn(spec, row.inputs());
                    if (named.isPresent() && !out.contains(named.get())) {
                        out.add(named.get());
                    }
                }
            }
            // Then every value the module states of a parameter's own type, in the order
            // TypedFixtureValues reached them, one origin per turn. Narrowed to the only value of a
            // type, a module that states a second one lost the spread from every row of every
            // behavior taking it.
            out.addAll(named(spec, sig, prepared.typedFixtureValues()));
            return List.copyOf(out);
        }

        /** The parameters a row names a module-level value at, which is the only thing a spread can
         *  be written over: a row writing the value out has no name for this to reach it by.
         *  Nothing where the row names none, which is a row and not an origin. Asked of a row
         *  handing over as many inputs as {@code spec} takes. */
        private static Optional<Generator.Baseline> namesIn(Hir.SpecBehavior spec,
                                                            List<Hir.Expr> inputs) {
            Map<String, Generator.Baseline.Named> at = new LinkedHashMap<>();
            for (int p = 0; p < inputs.size(); p++) {
                // The same question FixtureValueEntries asks of a row's own operand, so a name this
                // reads as a baseline is a name that also has a fixture entry to be composed against
                // — never one buried in an argument or a field, which is read as generated code
                // already and names no value by this reading.
                Hir.Var.Denoting denoting = FixtureValueEntries.bareValueReference(inputs.get(p));
                // The reference itself, whole — never denoting().name() beside module(), which for
                // an imported value are two different strings (the declaration's own bare name and
                // this module's qualified spelling of it) and answered a name FixtureTemplate went
                // on to build the wrong ValueName.Helper from.
                if (denoting != null) {
                    at.put(spec.params().get(p).name(),
                            new Generator.Baseline.Named(denoting.reachesADeclaration()));
                }
            }
            return at.isEmpty() ? Optional.empty()
                    : Optional.of(new Generator.Baseline(
                            Lookup.built(put -> at.forEach(put::put))));
        }

        /**
         * The values the module states of each parameter's type, one origin apiece.
         *
         * <p><b>One parameter each, and never a tuple made here.</b> An origin says what a row is
         * written against, and a row written against a value the model states reads as that value
         * with one class moved. What the module states is a value of a type; that two of them go
         * together is a further thing, and nothing states it.
         *
         * <p>So each origin names the one parameter it has a stated value for and says nothing
         * about the rest, which the composition fills from their classes. That is what the partial
         * map on {@link Generator.Baseline} is: a position it does not name is one it makes no
         * claim about. A tuple assembled here would be a claim — {@code (a1, b1)} written as though
         * the author had put those two values together — and the only thing available to assemble
         * it by is the order the file happens to declare them in. Taken as the n-th of each list,
         * swapping two unrelated declarations moved the origin every generated row of the behavior
         * was written against, and two parameters of one type got {@code (x, x)} and {@code (y, y)}
         * and never {@code (x, y)}, off a diagonal nothing in the model draws.
         *
         * <p>A whole tuple is still an origin where the author wrote one: a row of theirs naming a
         * value at each position is a set of values they reached for together, and that is read
         * from the rows rather than assembled ({@link #namesIn}).
         *
         * <p>What a value is declared to be is not read here: {@code typedFixtureValues} is {@link
         * souther.compiler.check.TypedFixtureValues#of}'s own answer, read once when {@link
         * CheckSurface} was assembled and carried on it — a second reading of a definition's type
         * here would be a second answer about what a row may name, differing from the reading that
         * built the fixture entry a search's own name reads through at whatever either forgot.
         */
        static List<Generator.Baseline> named(Hir.SpecBehavior spec, Sig sig,
                Map<Type, List<ReachName.Declaration>> typedFixtureValues) {
            List<Hir.Param> takes = spec.params();
            List<Generator.Baseline> out = new ArrayList<>();
            for (int p = 0; p < takes.size() && p < sig.inputTypes().size(); p++) {
                for (ReachName.Declaration value : typedFixtureValues.getOrDefault(
                        sig.inputTypes().get(p), List.of())) {
                    Generator.Baseline origin = Generator.Baseline.stating(takes.get(p).name(),
                            new Generator.Baseline.Named(value));
                    if (!out.contains(origin)) {
                        out.add(origin);
                    }
                }
            }
            return out;
        }

        /**
         * What brings each comparison of this behavior's body out each way, worked out for a
         * comparison and a way when a generation asks about them and kept for the next asking.
         *
         * <p>The place a point of the comparison's border is composed at, on the side the
         * comparison comes out on and against the line where there is a point there: what a row
         * needs to get the comparison to come out that way is to be on that side, and the point
         * against the line is the one the border's own search composes first. Found the way that
         * search finds it — the point's standing, under what the way to the comparison leaves, put
         * to the realizer — so a row held to this is held to the same demand a row at the point is.
         *
         * <p>Nothing found where the border offers no such point or nothing was found there. Which
         * is that this compiler has no demand to hand over, and never that the comparison does not
         * come out that way — that is said only where no value stands on the side it comes out
         * on ({@link Border#noValueStandsWhereItComesOut}).
         */
        private static HeldOutcome.Of heldBy(MeasuredInput subject,
                                             List<BorderAssessment> edges,
                                             ReachingCuts reaching) {
            MeasuredInput.Lines drawn = subject.lines();
            Map<ControlPlace, HeldOutcome.Bringing> atAPoint = new LinkedHashMap<>();
            Map<ControlPlace, HeldOutcome.Bringing> onTheSide = new LinkedHashMap<>();
            return new HeldOutcome.Of(
                    place -> atAPoint.computeIfAbsent(place, asked ->
                            held(subject, drawn, edges, reaching, asked, true)),
                    place -> onTheSide.computeIfAbsent(place, asked ->
                            held(subject, drawn, edges, reaching, asked, false)));
        }

        /** What holds a run at {@code place}, at a point of a border or on the side it is on. */
        private static HeldOutcome.Bringing held(MeasuredInput subject, MeasuredInput.Lines drawn,
                                                 List<BorderAssessment> edges,
                                                 ReachingCuts reaching, ControlPlace place,
                                                 boolean atAPoint) {
            return switch (place) {
                case ControlPlace.Outcome outcome ->
                        holding(subject, drawn, edges, reaching, outcome, atAPoint);
                // An arm a run is seen taking where its fork's condition is a truth nothing else
                // records: what that truth coming out the way the arm is taken on asks of a row.
                case ControlPlace.Arm arm -> ModelOccurrence.statedAt(arm.arm().fork())
                        .map(fork -> reaching.heldAtTheArm(fork, arm.arm().part(),
                                subject.quantities().region()))
                        .orElseGet(HeldOutcome.Bringing.NothingFound::new);
            };
        }

        /**
         * What brings the comparison or the truth out the way {@code outcome} says, worked out once.
         *
         * <p>For a comparison, the side is which of the border's roles stand inside it: a point in
         * {@link PointRole#ON} or {@link PointRole#IN} is one the comparison holds at, and one in
         * {@link PointRole#OFF} or {@link PointRole#OUT} one it fails at. For a truth, and for a
         * comparison no border offers such a point for, what it coming out that way asks of a row
         * ({@link ReachingCuts#heldAt}), which is also what a comparison is held to where
         * {@code atAPoint} is not asked: the side it comes out on and no point of it.
         */
        private static HeldOutcome.Bringing holding(MeasuredInput subject,
                                                    MeasuredInput.Lines drawn,
                                                    List<BorderAssessment> edges,
                                                    ReachingCuts reaching,
                                                    ControlPlace.Outcome outcome,
                                                    boolean atAPoint) {
            for (BorderAssessment edge : edges) {
                // Only a line whose sides are which way the comparison comes out. A line of a
                // statement of several is not: the other relations may settle the statement on
                // either side of it.
                if (!(edge.border().origin() instanceof LineOrigin.ComparisonOrigin comparison)
                        || !comparison.comesOutBySides()
                        || !comparison.recordedAt().contains(outcome.at())) {
                    continue;
                }
                // Asked before the way to it, since it holds wherever the comparison is reached:
                // its values are the same range on every way.
                if (edge.border().noValueStandsWhereItComesOut(outcome.held())) {
                    return new HeldOutcome.Bringing.NoValueCanStandThere();
                }
                // No row takes the way to it, which is the model's as much as no value standing on
                // the side is: a proof, and not something this compiler fell short on.
                WayToTheBorder way = reaching.wayTo(comparison);
                if (!(souther.compiler.partition.Reachability.of(way,
                        subject.quantities().region())
                        instanceof souther.compiler.partition.Reachability.Reaching able)) {
                    return new HeldOutcome.Bringing.NoValueCanStandThere();
                }
                List<PointRole> onThatSide = !atAPoint ? List.of()
                        : outcome.held()
                        ? List.of(PointRole.ON, PointRole.IN)
                        : List.of(PointRole.OFF, PointRole.OUT);
                for (PointRole wanted : onThatSide) {
                    for (Map.Entry<DomainPoint, ItemAssessment> point : edge.items().entrySet()) {
                        if (edge.border().roleOf(point.getKey()) != wanted
                                || !(point.getValue() instanceof ItemAssessment.Owed owed)) {
                            continue;
                        }
                        BorderQuantity quantity = drawn.at(edge.border()).quantity();
                        // Only where the point says what the input has to be. One a run alone
                        // works out names no values to bring the outcome out with.
                        if (quantity.searchGoalAt(owed.criterion())
                                instanceof PointSearchGoal.ByConstraints(Standing constraint)
                                && new LevelRealizer().realize(constraint.alongTheWay(able),
                                        able.region(), subject.witnessSearch())
                                        instanceof Realization.Found at) {
                            return new HeldOutcome.Bringing.Found(List.of(new HeldOutcome(
                                    List.of(new RowDemand.AtAPoint(at.fixing(),
                                            quantity.asksOfEachTerm(owed.criterion()))),
                                    List.of(), way, Map.of(), able)), Set.of());
                        }
                    }
                }
            }
            // No point of a border brings it out that way: an operation's truth a fork's condition
            // asks, or a comparison with no border of its own — one carried past to the lines of
            // its closures. What that coming out the way asked states of a row, composed past the
            // way to it.
            return ModelOccurrence.statedAt(outcome.occurrence())
                    .map(answers -> reaching.heldAt(answers, outcome.held(),
                            subject.quantities().region()))
                    .orElseGet(HeldOutcome.Bringing.NothingFound::new);
        }

        private static souther.compiler.partition.FillResult rowsFor(
                Hir.SpecBehavior spec, Sig sig, CoverageRead.Read met,
                souther.compiler.partition.GenerationPlan asked,
                List<Generator.Baseline> baselines,
                Optional<SiteNumbering> numbering, RowReading observed,
                FixturesAtTheBoundary building,
                Generator.Trial trial,
                Function<LookingForARow,
                        Iterable<souther.compiler.partition.StandInAttempt>> stood,
                HeldOutcome.Of holding, WhereNothingIsAnswered unanswered,
                souther.compiler.partition.AdequacyPolicy.OfTheGeneration budget) {
            if (observed.someRowsUnseen()) {
                // Rows exist that nothing read. What they cover is unknown, so what is left uncovered
                // is unknown too — and a generated row is a specific piece of work handed to a person,
                // which may already be sitting in the file that could not be evaluated.
                return souther.compiler.partition.FillResult.nothingWasLookedFor(asked,
                        Generator.UnresolvedCombination.Reason.THE_ROWS_WERE_NOT_READ,
                        List.of(new souther.compiler.partition.GenerationReason.RowsNotRead(
                                spec.name(), observed.gaps())));
            }
            // A row refused before its values were handed over is evidence of nothing and leaves
            // nothing undecided, so the generator does not see it. One that stopped is seen, and
            // placed as the classes place it: the inputs it built stand where they were written and
            // the ones it never built are unknown.
            List<RowOutcome> rows = observed.rowsToPlace();
            Map<RowRef, List<Incompleteness.Met>> stops = observed.stopsByRow();
            // The measurement's own axes, so that a row is placed by the walk it was measured at.
            souther.compiler.partition.MeasuredInput.MeasuredAxes axes = asked.subject().axes();
            Generator.CandidateCheck check = building == null ? Generator.CandidateCheck.ANY
                    : checkAgainst(building, sig);

            // Where each row's values sit, and what its run did. Both come off the one outcome:
            // the first is what a pair count is taken over, the second is what says which of the
            // body's combinations the row was seen filling.
            List<Generator.ObservedRow> existing = rows.stream()
                    .map(row -> {
                        List<Classification> where = Coverages.Readings.placedAt(
                                row, stops.get(RowRef.of(row)), axes);
                        Map<AxisId, Classification> placed = new LinkedHashMap<>();
                        for (int at = 0; at < axes.size(); at++) {
                            if (where.get(at) != null) {
                                placed.put(axes.get(at).id(), where.get(at));
                            }
                        }
                        return new Generator.ObservedRow(
                                Lookup.built(put -> placed.forEach(put::put)),
                                // What the row's run recorded, which is the row's own answer. A
                                // build that records nothing leaves every row with no account of
                                // where it went, so asking the build again would be the same
                                // answer from somewhere it is easier to get wrong.
                                ObservedInputs.of(row, numbering).watched());
                    })
                    .toList();
            // One search per way of standing the dependencies in, and their union. What a way
            // leaves open about a union answer is part of what is searched: a case decides which of
            // the body's ways a candidate goes down, so a search of one case answers about the model
            // only where the model has one case to answer about.
            //
            // The ways are as many as the dependencies' cases multiply, and each is a whole search:
            // one looking for the plan's rows spends a search on each, and asks for the next way
            // only where it has one to spend. What it left undone is what the answer joined over
            // the ways searched also met ({@link FillResult#alsoMet}), so that answer is not read
            // as one over every way there is.
            LookingForARow looking = new LookingForARow();
            LookingForARow.Mark from = looking.from();
            List<souther.compiler.partition.FillResult> searched = new ArrayList<>();
            Iterator<souther.compiler.partition.StandInAttempt> ways =
                    stood.apply(looking).iterator();
            while (ways.hasNext() && looking.attempt()) {
                // The outcome alone, because these are the answers of a way that asks nothing of
                // them: there is no demand here for anything to have fallen short of.
                searched.add(Generator.fill(asked, existing, check, met,
                        trial, baselines, ways.next().outcome(), holding, unanswered, budget));
            }
            return souther.compiler.partition.FillResult.acrossRuns(searched)
                    .alsoMet(from.leftAt());
        }

    }

    /**
     * What a construction came to, in the generator's own words.
     *
     * <p>Two vocabularies for one answer, which is what a boundary between two packages costs. The
     * mapping is here and nowhere else, so a shape added on either side has one place to be
     * answered rather than as many as there are callers.
     */
    private static Generator.CandidateCheck.Built built(BoundaryValues.Built what) {
        return switch (what) {
            case BoundaryValues.Built.Value(var observed) ->
                    new Generator.CandidateCheck.Built.Value(observed);
            case BoundaryValues.Built.Refused(var why) ->
                    Generator.CandidateCheck.Built.Refused.inItsOwnWords(why);
            case BoundaryValues.Built.RanOut _ -> new Generator.CandidateCheck.Built.RanOut();
        };
    }

    /**
     * A search's check, asked of this module's own classes: each candidate at the parameter it is
     * built for, and each value at the type it is offered as.
     */
    private static Generator.CandidateCheck checkAgainst(FixturesAtTheBoundary building, Sig sig) {
        return checkAgainst(building,
                (at, candidate) -> building.build(sig.ins().get(at), candidate));
    }

    /**
     * The check of a search for a value of what a dependency answers: the one value it composes is
     * built as {@code answered}, which is what a run builds a stand-in as.
     *
     * <p>Nothing is refused where there is nothing to build against, as in the search for the row
     * the value would stand in: no row is run there either.
     */
    private static Generator.CandidateCheck checkOfAnAnswer(FixturesAtTheBoundary building,
                                                            BoundaryOutput answered) {
        return building == null ? Generator.CandidateCheck.ANY
                : checkAgainst(building, (_, candidate) -> building.buildAnswer(answered, candidate));
    }

    /** What {@code whole} says of a candidate, and what {@code building} says of each value at the
     *  type it is offered as. */
    private static Generator.CandidateCheck checkAgainst(FixturesAtTheBoundary building,
            BiFunction<Integer, FixtureTemplate, BoundaryValues.Built> whole) {
        return new Generator.CandidateCheck() {

            @Override
            public Generator.CandidateCheck.Built build(int at, FixtureTemplate candidate) {
                return built(whole.apply(at, candidate));
            }

            @Override
            public Generator.CandidateCheck.Built buildAlone(Type type,
                                                             FixtureTemplate candidate) {
                return building.buildAlone(type, candidate).map(Adequacy::built)
                        .orElseGet(Generator.CandidateCheck.Built.NothingBuiltIt::new);
            }
        };
    }

    /**
     * A way to build values against this module's own classes, or nothing where there are none to
     * build against.
     *
     * <p>The classes an evaluation runs against, not a second generation of them. Whether a value
     * builds is the decoder's answer and the counting an evaluation carries does not change it —
     * nothing here runs a row, so no budget is installed and the counted entry points count against
     * nothing. Asking for the uncounted classes instead would generate every one of them again to get
     * the same answers.
     *
     * <p>Each answer kept, for as long as the classes it was built against are held.
     */
    static FixturesAtTheBoundary constructing(Db db, String module) {
        ExampleExecution asked = ExampleExecutions.of(db, module);
        BoundaryValues building = asked == null ? null : db.execution().values(asked);
        return building == null ? null : FixturesAtTheBoundary.remembering(building);
    }

    /**
     * A way to run rows against this module's own classes, or nothing where none can be run.
     *
     * <p>Nothing where this compilation's rows record nothing, which is the one condition worth
     * stating outright. Classes emitted without the calls that record where a run went give a run
     * nothing was recorded of, and that reads exactly like a run that went nowhere — so a search
     * told to confirm its candidates against them would find every one of them missing and offer
     * nothing at all. Where they are absent the search says its rows went unconfirmed, which is
     * what happened.
     *
     * <p>Asked of the arrangement and not of the report. Which classes there are to try against is
     * what the compilation was built to record, and a build that reports nothing about the arms
     * still has them wherever something asked for them.
     *
     * <p>A budget is installed here, unlike where values are only built. A row this composed is a
     * row nobody wrote, so a model that does not finish on one is this search's to stop.
     */
    static RowTrials trialling(Db db, String module) {
        if (armsAsked(db) != ArmObservation.RECORD) {
            return null;
        }
        ExampleExecution asked = ExampleExecutions.of(db, module);
        return asked == null ? null : db.execution().trials(asked);
    }

    /**
     * The arms of {@code behavior} the model's own rules prove no run arrives at, with what the
     * rows did taken in: a row through an arm shows the proof of it wrong, and a proof shown wrong
     * closes no way. None where nothing was proven.
     *
     * <p>Held to the plan the arms are places of before any of them is looked up: a reading of
     * another plan answers that nothing arrives at a place it never walked, which would prove a
     * rewrite the same.
     */
    static Predicate<ControlPlace.Arm> unreachedIn(
            Map<String, PathReachability.Answers.AsRun> arrived, String behavior,
            Bodies.Elaborated checked) {
        PathReachability.Answers.AsRun arrives = arrived == null ? null : arrived.get(behavior);
        if (arrives == null) {
            return _ -> false;
        }
        arrives.answers().requireNumbering(checked.numberingIdentity());
        return arm -> arrives.answers().at(arm) instanceof Reachability.Unreachable;
    }

    /**
     * The rewrites of the walks of {@code behavior} that the classes carry, with the walks the
     * model's own rules show to go over one element at most taken as the walk under either
     * spelling.
     *
     * <p>The one place that proof is put with the walks, so that the measure of the rows written
     * and the choosing of a row to offer ask the same question of the same walks. Held to the plan
     * the walks are places of, as {@link #unreachedIn} is.
     */
    static WalkRewrites walksOwedIn(WalkRewrites carried,
                                    Map<String, PathReachability.Answers.AsRun> arrived,
                                    String behavior, Bodies.Elaborated checked) {
        WalkRewrites here = carried.within(checked.plan().walks(behavior));
        PathReachability.Answers.AsRun arrives = arrived == null ? null : arrived.get(behavior);
        if (arrives == null) {
            return here;
        }
        arrives.answers().requireNumbering(checked.numberingIdentity());
        return here.provingTheSameAt(
                arrives.answers().arrivals().walksHeldToOneAtMost().keySet());
    }

    /**
     * The sibling rewrites of the arms of {@code behavior} that the classes carry, at the arms the
     * behavior has and at no other.
     *
     * <p>The arms' counterpart of {@link #walksOwedIn}: what is shown of a sibling, the ways
     * nothing arrives at, is shown of the places of one behavior.
     */
    static ArmReplacements armsOwedIn(ArmReplacements carried, String behavior,
                                      Bodies.Elaborated checked) {
        return checked.plan().keepingTheArmsOf(behavior, carried);
    }

    /**
     * Where a run of a row stopped, with the source of this compilation the module it names is
     * written in: the one way every reader of a run builds it, so a stop a witness search met and
     * one a row search met name one place alike.
     */
    static WhereARunStopped whereItStopped(Db db, RunStop stop) {
        return new WhereARunStopped(stop,
                stop.writtenIn().map(module -> Compilation.sourceIdOf(db, module)));
    }

    /**
     * Where every run along a way stops at one of {@code stoppedAt}, said as a run that stopped
     * there says it: one place for each clause the proof keeps, the construction by the module
     * whose text it is written in and its line and column there where this compilation holds that
     * text laid out, and by no place where it does not; the clause by the declaration that wrote
     * it.
     *
     * <p>The clauses the proof needs, and none of the others the construction is held to: each
     * clause is gone through by the way on its own, and the least proof keeps only the ones the
     * inputs of the way break. An invariant that was not reached names no clause and no place a
     * run stops at: it states nothing of the input, so no proof needs it, and a proof cut short at
     * a figure that keeps it says no clause it was held to.
     */
    public static List<WhereARunStopped> whereRunsStopAt(Db db,
                                                         List<PassedConstruction> stoppedAt) {
        TheTextsThisCompileHolds texts = new TheTextsThisCompileHolds(db);
        List<WhereARunStopped> out = new ArrayList<>();
        for (PassedConstruction each : stoppedAt) {
            switch (each.clause()) {
                case ClauseOfAConstruction.NotReached _ -> { }
                case ClauseOfAConstruction.Held(Clause.Ref clause) -> {
                    TypeSymbol.AtModule declared = clause.id().declaredOn();
                    RunStop stop = new RunStop.AtAConstruction(declared.module(), declared.name(),
                            clause.name().map(ClauseName::value), clause.id().ordinal(),
                            siteOf(texts, each.at()));
                    out.add(whereItStopped(db, stop));
                }
            }
        }
        return List.copyOf(out);
    }

    /** Where {@code place} is written, where this compilation holds its text laid out and knows
     *  the module it is: none otherwise, and never another module in its stead. */
    private static Optional<RunStop.Site> siteOf(TheTextsThisCompileHolds texts, SourcePos place) {
        if (place == null) {
            return Optional.empty();
        }
        Optional<String> module = texts.moduleOf(place.quotedFrom());
        PhysicalPos sits = module.isEmpty() ? null : texts.resolve(place);
        return sits == null ? Optional.empty()
                : Optional.of(new RunStop.Site(module.get(), sits.line(), sits.column()));
    }

    /**
     * A way to run one behavior's composed rows, said in the generator's words.
     *
     * <p>Two seams and one adaptation, the way the check that a value can be built already is. What
     * runs a row is the evaluation's business and speaks in what a fixture states; what a generator
     * has is a template it composed. Neither has to know the other's word for a row.
     *
     * <p>Beside {@link #trialling} rather than inside the search, because running a composed row is
     * what anybody asking after one does — the search that composes them, and whoever asks what one
     * of them would settle.
     *
     * <p>Which rewrites of the arms a run went through it can be asked for is the question the
     * measure of the rows written asks ({@link ArmReplacements#askedOf}), under the same proof of
     * which ways nothing arrives at, so a row chosen for them is chosen for what that measure reads.
     *
     * @param trials the classes rows are run in, or null where none are
     */
    static Generator.Trial runningRowsOf(Db db, String module, RowTrials trials, String behavior,
                                         Sig sig, RequiredDependencies requires) {
        Bodies.Elaborated checked = db.ask(new Bodies.Observable(module, WITH_ITS_ROWS)).value();
        if (trials == null || checked == null || requires == null) {
            // Nothing runs where nothing applies the behavior, nothing is read where the module has
            // no numbering to read it under, and nothing is applied where what the behavior
            // requires could not be worked out — the three are the same module, so the rest follow
            // the first and are said rather than assumed.
            return Generator.Trial.NOTHING_RUNS;
        }
        SiteNumbering numbering = SiteNumbering.of(checked.numberingIdentity());
        List<CoverageSites.ArmSite> arms = checked.plan().arms(behavior);
        List<CoverageSites.WalkSite> walks = checked.plan().walks(behavior);
        Map<String, PathReachability.Answers.AsRun> arrived = db.ask(new Arrived(module)).value();
        Predicate<ControlPlace.Arm> unreached = unreachedIn(arrived, behavior, checked);
        ArmReplacements carried = armsOwedIn(trials.carried(), behavior, checked);
        WalkRewrites walksCarried =
                walksOwedIn(trials.walksCarried(), arrived, behavior, checked);
        RowTrials.OfBehavior application = trials.forBehavior(behavior, sig);
        // Each row once, for every search that holds this: a search runs a row to choose it, its
        // reader runs the row it was handed to see where it stands, and the searches of one
        // behavior's points compose many of the same rows.
        return Generator.once(new Generator.Trial() {

            /**
             * The row last asked about, built. A search runs a row and then each rewrite of it, one
             * after the other, and every one of them is of the same values.
             */
            private volatile BuiltRow last;

            @Override
            public Generator.ObservedRun run(RowToRun row) {
                // A row short of a stand-in the behavior requires is a row nothing applies, which is
                // said as a row nothing was seen doing rather than by a construction failing.
                return switch (builtFor(row)) {
                    case RowTrials.Preparing.Ready(var built) -> {
                        RowTrials.Ran ran = built.run();
                        yield new Generator.ObservedRun(switch (ran.recorded()) {
                            // Read under the numbering the caller is asking about. What a run left
                            // behind says which numbering it was made under, so a recording of
                            // classes numbered otherwise is refused here rather than answered about
                            // places it was never near.
                            case RunRecord.Recorded(var seen) ->
                                    new Generator.Watched.Ran(numbering.align(seen));
                            case RunRecord.NoAccount _ -> new Generator.Watched.NoAccount();
                        }, ran.answer(), ran.stopped().map(stop -> whereItStopped(db, stop)));
                    }
                    case RowTrials.Preparing.NothingApplies _ -> Generator.ObservedRun.nothingRan();
                    case RowTrials.Preparing.RanOut(var limit) -> new Generator.ObservedRun(
                            new Generator.Watched.NoAccount(), new AnswerObservation.RanOut(limit),
                            Optional.empty());
                };
            }

            @Override
            public Optional<AnswerObservation> runReplacing(RowToRun row, Rewriting asked) {
                return switch (builtFor(row)) {
                    case RowTrials.Preparing.Ready(var built) ->
                            Optional.of(built.runReplacing(asked));
                    case RowTrials.Preparing.NothingApplies _ -> Optional.empty();
                    case RowTrials.Preparing.RanOut(var limit) ->
                            Optional.of(new AnswerObservation.RanOut(limit));
                };
            }

            private RowTrials.Preparing builtFor(RowToRun row) {
                // Kept by what the row puts in, which is how Generator.once tells one row from
                // another, and not by the RowToRun a caller happened to make: a row asked about
                // again is handed a value made again.
                List<String> written = new ComposedRow(row.inputs(), row.answers()).identity();
                BuiltRow held = last;
                if (held != null && held.written().equals(written)) {
                    return held.built();
                }
                List<RowTrials.AnsweredWith> standing = requires.standingIn(row.answers());
                RowTrials.Preparing built = standing == null
                        ? new RowTrials.Preparing.NothingApplies()
                        : application.prepare(valuesOf(row), standing);
                if (!(built instanceof RowTrials.Preparing.RanOut)) {
                    last = new BuiltRow(written, built);
                }
                return built;
            }

            @Override
            public AnswerChange change(AnswerObservation was, AnswerObservation now) {
                return application.change(was, now);
            }

            /** The parameters the body never reads, worked out once a search asks. */
            private volatile Set<String> notRead;

            @Override
            public Set<String> parametersTheBodyDoesNotRead() {
                Set<String> found = notRead;
                if (found == null) {
                    found = unreadParametersOf(db, new ValueName.Behavior(module, behavior));
                    notRead = found;
                }
                return found;
            }

            /** What the rows written say of the walks they entered, read once a row asks. */
            private volatile WalkedNoFurther walkedNoFurther;

            @Override
            public List<RunRewrite> rewritesThrough(AlignedObservation ran) {
                List<RunRewrite> out = new ArrayList<>(carried.askedOfARun(arms, ran, unreached));
                if (!walks.isEmpty()) {
                    out.addAll(walksCarried.askedOfARun(walks, ran, walkedNoFurther()));
                }
                return out;
            }

            private WalkedNoFurther walkedNoFurther() {
                WalkedNoFurther read = walkedNoFurther;
                if (read == null) {
                    Map<String, RowReading> byTarget = db.ask(new RowReadings(module)).value();
                    read = byTarget == null ? WalkedNoFurther.NOTHING : walkedNoFurtherIn(
                            RowReadings.readingFor(byTarget, behavior).rowsSeen(),
                            Optional.of(numbering));
                    walkedNoFurther = read;
                }
                return read;
            }

            private static List<Hir.Expr> valuesOf(RowToRun row) {
                return row.inputs().stream()
                        .map(FixtureTemplate::value).toList();
            }
        });
    }

    /**
     * The parameters of {@code behavior} its body never reads. None where the body or its
     * parameters cannot be read, which is every parameter being read.
     */
    static Set<String> unreadParametersOf(Db db, ValueName.Behavior behavior) {
        CalledBody called = db.ask(new BodyAtACall(behavior)).value();
        if (called == null) {
            return Set.of();
        }
        Set<String> unread = new LinkedHashSet<>();
        for (Core.Binder parameter : called.parameters()) {
            if (!WhatABodyReads.binding(called.body(), parameter.binding())) {
                unread.add(parameter.name());
            }
        }
        return Collections.unmodifiableSet(unread);
    }

    /** A row, and what building it came to, which is never that it ran out. */
    private record BuiltRow(List<String> written, RowTrials.Preparing built) {}

    /**
     * What one measure found and nothing filled.
     *
     * <p>What a kind is, is what a measure found. Whether the model owes a row at it is not asked
     * here and cannot be: a kind is a coarsening of what the finding is about, and two subjects
     * this puts under one word need not both be obligations — so the answer lives with the subject
     * ({@link About.OfAnObligation}) and every surface reads it there. Which subjects fall under
     * which word is not held to keeping that answer askable here, either: a word that covers a
     * subject a row is owed at and one it is not is a word that says less, and nothing above it
     * turns on the difference.
     *
     * <p>What a build is told, where it is told anything, is the code beside the constant. Which
     * findings a build acts on is the subject's, so that a finding it acts on carries a code is a
     * fact about the pair and is held of the document rather than by reading either off the other.
     */
    public enum Kind {
        /** A case of the output no row expects. */
        OUTPUT_CASE_UNSPECIFIED(DiagnosticCode.E1913),
        /** A case of an input no row applies the behavior to. */
        INPUT_CASE_UNSPECIFIED(DiagnosticCode.E1915),
        /** A line some rule draws that no row sits on. */
        BOUNDARY_UNMET(DiagnosticCode.E1916),
        /** An arm of the body no row goes through. */
        ARM_UNREACHED(DiagnosticCode.E1918),
        /**
         * A row whose answer is owed, and an arm whose only rows are those.
         *
         * <p>One kind for the row and for the arm, because it is one thing to do about them: write
         * down what the system answers. Apart from {@link #ARM_UNREACHED} because that is what an
         * arm no row reaches is, and an arm a row goes through is not one — published under it,
         * a consumer reading the document would be told nothing reached an arm a row did reach.
         */
        UNANSWERED_ROW(DiagnosticCode.E1934),
        /** A case some row expects and nothing was seen to produce. Said only of a behavior some row
         *  saw answer with a case: where nothing was observed at all, this is true of every case and
         *  is what the rows say of themselves. */
        OUTPUT_CASE_UNVERIFIED(null),
        /** A class of an axis no row is in. */
        AXIS_CLASS_UNCOVERED(DiagnosticCode.E1931),
        /**
         * A rule of the decision the body states that no row takes.
         *
         * <p>Said of the rules something was seen standing in. A rule the model's own rules leave
         * no value for is not owed one, and a rule this compiler looked for and did not find is
         * neither covered nor a gap — which is {@link RuleRequirement}'s three answers, and none of
         * them is a finding except the first. What the rows did is the other question and is
         * answered by the coverage this is counted against.
         *
         * <p>Beside {@link #ARM_UNREACHED} and not among it. An arm is what the author wrote and is
         * owed a row once however often a helper carrying it is called; a rule is a way through the
         * body, and two rules can go through one arm. A body whose arms answer alike states two
         * rules and one row through each arm covers them, so neither measure is the other read
         * another way.
         */
        DECISION_RULE_UNCOVERED(DiagnosticCode.E1935),
        /**
         * A combination of the decisions a body settles one value by that no row was seen making.
         *
         * <p>Beside {@link #DECISION_RULE_UNCOVERED} and not among it. A rule is one way through
         * the body and is about every decision on that way; a combination is one meeting and is
         * about the decisions that settle a value there — so a body whose two decisions are summed
         * into one answer states as many rules as it has ways and, at that meeting, the product of
         * what each decision comes to. A row through each way covers the rules and leaves the
         * combination where both decisions are live unwritten.
         *
         * <p>Said of a combination the body has a path to. A choice whose decisions leave a
         * position no class is not a combination the body has, and a row is owed at none of those.
         */
        INTERACTION_UNCOVERED(DiagnosticCode.E1936),
        /**
         * A combination of two classes no row is in, where the pair space is the criterion.
         *
         * <p>Beside {@link #INTERACTION_UNCOVERED} and not among it. That one is a meeting of a
         * body's own decisions and is settled by a run; this is two positions of a behavior whose
         * decisions meet nowhere, and where a row's values fall is the whole of the evidence there
         * is. A behavior is held to one of the two and never to both.
         */
        PAIR_UNCOVERED(DiagnosticCode.E1937),
        /**
         * A rewrite of a body no row tells from the body, where some row shows it answering
         * differently.
         *
         * <p>Beside {@link #ARM_UNREACHED} and not among it. A row goes through an arm whatever the
         * arm answers, so every arm can be reached by rows none of which would fail with the arm
         * written as its sibling — and a body with no fork can be answered by rows that would not
         * fail with the body written as one value. One code for both rewrites: what an author is
         * told is the same, a row whose answer tells the rewrite apart.
         */
        REWRITE_UNNOTICED(DiagnosticCode.E1939),
        /**
         * A point away from a border that no row is at — the {@code IN} or the {@code OUT} point.
         *
         * <p>Beside {@link #BOUNDARY_UNMET} rather than among its findings, and the difference is
         * what a row there shows. A row on the line and a row one step over fix where the border
         * falls; a row well inside and a row well outside say the regions either side hold what the
         * rules leave them. Both are obligations and a build is told about both under codes of
         * their own — which of the syllabus's two criteria that adds up to is a reader's to decide,
         * and the report names neither as satisfied.
         *
         * <p>Not a measure of its own. It comes off the same assessment of the same border as the
         * points against the line, so what a build refuses over is a reading of one measurement and
         * never a second one made to different rules.
         */
        DOMAIN_POINT_UNCOVERED(DiagnosticCode.E1917),
        /**
         * A line of a body the rows do not tell from another the model's own weights put beside it.
         *
         * <p>Beside {@link #BOUNDARY_UNMET} and {@link #DOMAIN_POINT_UNCOVERED} rather than among
         * them, and the difference is which fault a row shows. A row at a border's points shows the
         * line has not moved; a line that has turned answers alike at every one of them, and what
         * shows one of them turned is a row that line answers differently at. A model can have
         * every point of every border met and still admit a coefficient nobody wrote.
         *
         * <p>Of the lines one step away, which is a fault domain stated rather than the geometry of
         * the line pinned down ({@link FaultFamily}). A border nothing here is said about has no
         * one-step fault left in it, and that is the whole of the claim.
         *
         * <p>Not a measure of its own. It comes off the same reading of the same rows as the points
         * against the line, so what a build refuses over is one measurement read three ways.
         */
        BOUNDARY_NOT_TOLD_FROM_ANOTHER(DiagnosticCode.E1938),
        /**
         * A position of a value a computation derives from several positions and cuts at several
         * places, whose weight no row fixes.
         *
         * <p>Owed once for the computation and once for each position, and never once for each
         * threshold: a weight is a fault of the computation, which every threshold of its table
         * reads. It stands where the position's classes would have, and only where the computation
         * is cut at more than one place ({@link DerivedValues}).
         *
         * <p>Not a measure of its own, for the reason the finding above is not: it comes off the
         * same rows as the points of the borders that cut the computation.
         */
        TILT_OF_A_DERIVED_VALUE_NOT_SHOWN(DiagnosticCode.E1940),
        /**
         * A position the model draws no line through.
         *
         * <p>A fact about the model, and only said where the derivation ran to the end and found
         * nothing. A position this could not read is {@link #PARTITION_NOT_READ}: the two were one
         * finding, and the sentence this one prints was told to authors whose own body compared the
         * position two lines above.
         */
        PARTITION_NOT_DERIVABLE(null),
        /** A position something is written about that this did not read, with what stopped it. */
        PARTITION_NOT_READ(null),
        /**
         * A rule written about a position that nothing took in, and which of its questions stands.
         *
         * <p>One kind and not one per measure. What happened is that a rule raised a question and
         * nothing answered it; which section of a document a reader meets it in follows from the
         * question, and is decided where the document is written. Named for the partition, this said
         * that the fact belonged to that measure — and a rule about where the values stop would have
         * been printed under the classes, two headings away from the border it is about, which is
         * the shape of issue #842.
         *
         * <p>Not read off the borders either. A line this could not fold has no border to iterate,
         * and that is exactly when its question stands.
         *
         * <p>Told apart from {@link #PARTITION_NOT_READ} because they are different things to act
         * on. Nothing was established about a position this could not read; here the model said
         * something and no reading of it answered.
         *
         * <p>Named by the rule. A position was all a reader used to be given, which sent them
         * looking for a rule the sentence never named — and the sentence was written off one
         * reading's account of itself, so it was said of models every rule of which had been read
         * (issue #842).
         */
        RULE_UNACCOUNTED(null),
        /**
         * A position the axes measure whose rules the walk never reached.
         *
         * <p>Its own finding beside {@link #RULE_UNACCOUNTED}. There is no rule to name,
         * and a reader told that every rule was accounted for is told the opposite of the one thing
         * worth knowing about the position.
         */
        PARTITION_RULES_NOT_REACHED(null),
        /**
         * A position whose values are read from a product this reading cannot show the rules admit.
         *
         * <p>Its own finding beside the two above, and the one of the three that is not a limit an
         * author can go looking for a clause behind: every rule arrived and every rule was read.
         * What it qualifies is the classes rather than their absence, so it is said at positions the
         * axes measured as readily as at positions they did not.
         */
        PARTITION_VALUES_NOT_SEPARATED(null),
        /**
         * A step of a behavior some run is shown to stop at, such as a number worked out past its
         * type, a quotient by nought, or a construction refusing what it is handed.
         *
         * <p>Said where the step is written, whether or not a rule comes after it. Nothing is
         * missing from the measure; what a reader is told is that a run ends there, which no line
         * says. A run shown to exist, not a possibility. A rule every run getting to it stops
         * before is told as a rule that draws no line, with its own reason.
         */
        STEP_MAY_STOP_A_RUN(null),
        /**
         * A step of a behavior where whether a run stops is not resolved: neither that one does
         * nor that none does is shown, of an operation it works out or of what it asks, where it
         * is a construction.
         *
         * <p>Its own finding beside {@link #STEP_MAY_STOP_A_RUN}, and said of the same step where
         * one operation of it is shown to stop a run and another is not resolved. Not a stop, and
         * no part of what holds a place's border open, which is said of the place.
         */
        STEP_STOP_NOT_SHOWN(null);

        private final DiagnosticCode code;

        Kind(DiagnosticCode code) {
            this.code = code;
        }

        /** The code a build is told this under, where it is told at all. */
        public Optional<DiagnosticCode> code() {
            return Optional.ofNullable(code);
        }
    }

    /**
     * Where a report about {@code finding} belongs.
     *
     * <p>The one place this is decided. Two surfaces write sentences about a finding — the warnings
     * a build reads and the document a person reads — and a rule kept in both would let the same
     * finding be shown in two places, which is what a reader has no way to tell from two findings.
     *
     * <p>Asked and not carried. What a finding says is settled by the reading that made it; where it
     * is shown is settled by where the code it is about is now, which is somebody else's answer. A
     * finding that carried it would be a new finding every time a helper it names slid down a file.
     *
     * <p>Which somebody differs by kind, and the switch is where that is said. A fork written in a
     * source this compilation holds is placed by the module that wrote it; one the language writes
     * is placed by the plan that reached it; a line the declarations owe is placed by the
     * declaration it is shown at, which is not always in the module keeping the account; and a
     * finding about a behavior as a whole is placed by that behavior. A row is the one shown where
     * the reading already had it, for the reason
     * {@code WhatStillHoldsAPlaceUnderAFindingIsReadOnTwoAxesTest} records.
     *
     * <p>A switch with nothing to fall through to. Which place a kind of finding is shown at is a
     * decision about that kind, so a kind added to {@link About} arrives here as a compile error
     * rather than being shown wherever the last {@code default} happened to point.
     *
     * @param module whose reading made it, which is what says where a behavior of it is declared
     * @throws souther.compiler.query.Sites.NothingPlacesIt where nothing this compilation holds
     *         places it
     */
    public static Citation placeOf(Db db, String module, Finding finding) {
        return switch (finding.about()) {
            // An arm is shown where the fork it is one of is, which the fork's own module answers —
            // or, for a fork nobody here wrote, where this compilation came in through.
            case About.AnArmNoRowGoesThrough(CoverageSites.ArmSite arm) ->
                    Sites.placeOf(db, arm.anchor());
            case About.ARowAtAnArmAwaitsItsAnswer(CoverageSites.ArmSite arm) ->
                    Sites.placeOf(db, arm.anchor());
            // A line the declarations owe is shown at one of them, and which one the debt says.
            // Where that one is written is the module that wrote it answering, which is not always
            // the module keeping the account.
            case About.APointOfADeclaredBorder(DeclaredDebt owed) ->
                    whereItIsWritten(db, owed.pointAt());
            // A row is shown where it is written, which is in this module's own source.
            case About.AnUnansweredRow(RowRef _, SourcePos at) -> Citation.of(at);
            // A step a run may stop at is shown where it is written, which is what tells two steps
            // of one body apart.
            case About.AStepThatMayStopARun(var it) -> Citation.of(it.at());
            case About.AStepWhoseStopIsNotShown(var it) -> Citation.of(it.at());
            // A rewrite is shown where the reading that made it said, which is the fork for an arm
            // and the fold for a walk written in a source this compilation holds, and the behavior
            // otherwise.
            case About.ARewriteNoRowTellsApart(var behavior, var _, var reportAt, var _, var _) ->
                    placeOfRewrite(db, module, behavior, reportAt);
            // Everything else is about the behavior as a whole — what its rows do not reach, what
            // its rules do not divide, what nothing here could read of them. Shown at the behavior.
            case About.ACaseNoRowExpects _, About.ACaseNothingWasSeenToProduce _,
                    About.ACaseNoRowAppliesItTo _, About.AClassNoRowIsIn _,
                    About.ARuleNoRowTakes _, About.ACombinationNoRowMakes _,
                    About.ACombinationOfTwoClassesNoRowIsIn _,
                    About.APointOfABorder _, About.ALineTheRowsDoNotTellFromAnother _,
                    About.ATiltOfADerivedValueNoRowShows _, About.APositionNoLineDivides _,
                    About.ARuleWithoutALine _, About.ARuleNothingClassified _,
                    About.APositionThisCouldNotRead _, About.APositionReadWiderThanItsRules _,
                    About.APositionWhoseRulesWereNotReached _, About.AQuestionNothingAnswered _ ->
                    whereItIsDeclared(db, module, finding.subject());
        };
    }

    /** Where the declaration a finding is shown at is written. */
    private static Citation whereItIsWritten(Db db, TypeSymbol.AtModule declared) {
        return somewhere(db.ask(new Sites.WhereADeclarationIsWritten(declared)),
                "the declaration " + declared.name());
    }

    /**
     * Where a rewrite of a behavior's body is shown: the fork for an arm and the fold for a walk
     * written in a source this compilation holds, and the behavior otherwise.
     *
     * <p>Asked by the finding that no row tells the rewrite apart and by the line that says a
     * rewrite was left open, which are two reports of one rewrite and so show it at one place.
     */
    public static Citation placeOfRewrite(Db db, String module, String behavior,
                                          ReplacementReportAnchor reportAt) {
        return switch (reportAt) {
            case ReplacementReportAnchor.AtTheFork(var fork) -> Sites.placeOf(db, fork);
            case ReplacementReportAnchor.AtTheWalk(var walk) -> Sites.placeOf(db, walk);
            case ReplacementReportAnchor.AtTheBehavior _ ->
                    whereItIsDeclared(db, module, new FindingSubject.OfABehavior(behavior));
        };
    }

    /** Where the behavior a finding is about is declared. */
    private static Citation whereItIsDeclared(Db db, String module, FindingSubject subject) {
        if (!(subject instanceof FindingSubject.OfABehavior behavior)) {
            throw new IllegalStateException(
                    "a finding shown at a behavior is a finding about one: " + subject);
        }
        return somewhere(db.ask(new Sites.WhereABehaviorIsDeclared(module, behavior.name())),
                "the behavior `" + behavior.name() + "` of " + module);
    }

    /** {@code asked}'s answer, where a report is about to be written at it. */
    private static Citation somewhere(Answer<Citation> asked, String subject) {
        if (!asked.present()) {
            throw new Sites.NothingPlacesIt(subject);
        }
        return asked.value();
    }

    /**
     * One thing a measure established, on the behavior it is about.
     *
     * <p>{@code about} is what the measure established, as itself. Every reader projects it into its
     * own words; nothing here does that for them. It used to be the arguments of a message in the
     * order its key took them, which made the shape of every kind's payload follow from what four
     * of them needed for one of three readers, and left the rest carrying whatever a report happened
     * to print.
     *
     * <p>{@code kind} is derived from {@code about} rather than held beside it, so a kind and what
     * it is about cannot come apart. It is not a second thing to get right when a kind is added.
     *
     * <p>{@code status} is the measurement this came out of. A finding from a measurement that could
     * not be completed is worth printing — it says a row may be missing — and is not worth failing a
     * build over, because telling an author to write a row they may already have written is worse than
     * saying nothing.
     *
     * <p><b>The caret a report puts under one of these is not here.</b> Where a report about it
     * belongs is {@link Adequacy#placeOf}'s answer, asked by whoever is about to write a sentence.
     * Held here, an edit that moved a helper and changed nothing it does would be an edit to every
     * finding of every module that calls it, and no test of what this compiler answers could see
     * the difference — the findings would all be new and all say what they said.
     *
     * <p>Which is not the same as holding no place at all. Values reached through {@link About}
     * still carry places of their own, and what those are for is being read one family at a time;
     * {@code WhatStillHoldsAPlaceUnderAFindingIsReadOnTwoAxesTest} is where they are counted,
     * and the module-boundary cut of issue #1472 waits on that count.
     *
     * <p>{@code open} is what is open about the obligation itself where the measurement went without
     * nothing: whether a row can be written at it. Apart from {@code weakenedBy} because the two are
     * different questions — a count made in full can be over an obligation no row can meet — and
     * one set for both would make a fact about the obligation a fact about the measure.
     */
    public record Finding(FindingSubject subject, WeakeningSet weakenedBy, About about,
                          CanonicalSelection<ObligationDisposition.Uncertainty> open) {

        /**
         * Nothing is open about the obligation itself: whatever is undecided about this finding is
         * what the measurement went without.
         */
        private static final CanonicalSelection<ObligationDisposition.Uncertainty> NOTHING_OPEN =
                PublicationOrders.OPEN_QUESTIONS.keep(List.of());

        /**
         * What a report calls what this is about.
         *
         * <p>Here rather than at each reader, so that a message wanting a word for the subject does
         * not reach past it for the one kind of subject it happens to know about.
         */
        public String named() {
            return subject.named();
        }

        /**
         * A finding one measurement established, carrying what <em>that</em> measurement went
         * without.
         *
         * <p>The measurement rather than the set, because the set is what a caller gets wrong. Every
         * finding used to be handed a {@code WeakeningSet} worked out somewhere above it, and the
         * one place that produced several from one method handed them all the same one — the
         * signature's, which is the union of its output's and every input's. A case the output was
         * counted for in full then read as undecided because an input had a row nobody could
         * classify, and a build stopped refusing a gap it had established (spec §e1913).
         *
         * <p>Asked for the measurement, a caller hands over the one it is looking at rather than a
         * set worked out somewhere above. That is not a type saying which measurement goes with
         * which subject — the two are still separate arguments and a caller can still pair them
         * wrongly. What it removes is the argument that invited a set from anywhere at all, and what
         * holds the rest is a regression run through this producer with two leaves that went without
         * different things.
         */
        public static Finding by(String behavior, Measure<?> found, About about) {
            return by(new FindingSubject.OfABehavior(behavior), found, about);
        }

        /** The same, about whatever the measure was of. */
        public static Finding by(FindingSubject subject, Measure<?> found, About about) {
            return new Finding(subject, found.weakening(), about, NOTHING_OPEN);
        }

        /**
         * The same, where what found it is an obligation rather than a measure.
         *
         * <p>An obligation's coverage is a fold of the readings and not a measurement of anything
         * ({@link ObligationCoverage}), so it has what it went without and no status. It is taken
         * whole for the reason the measure above is: what a caller hands over is the thing it is
         * looking at, and there is no argument here to pass a set worked out somewhere else.
         */
        public static Finding by(FindingSubject subject, ObligationCoverage found, About about) {
            return new Finding(subject, found.weakening(), about, NOTHING_OPEN);
        }

        /**
         * The same, where what found it is the reading of one rule of a body's decision.
         *
         * <p>A fourth and not one of the three, because what a decision reading went without is
         * neither a measure's status nor a fold of the readings of a line: a row it could not place
         * among the rules and a row nothing watched each leave a rule nothing was seen taking as
         * one a row may already take. Of one rule and not of the reading, because a rule read short
         * bears on that rule and on no other ({@link DecisionEvidence#at}). Taken whole for the
         * reason the others are — a caller handing over a set assembled beside it could give one
         * rule's finding what another rule's reading went without.
         */
        public static Finding by(FindingSubject subject, DecisionEvidence.OfOneRule found,
                                 About about) {
            return new Finding(subject, found.weakening(), about, found.open());
        }

        /**
         * The same, where what found it is the reading of one of a body's meetings.
         *
         * <p>A fifth, because what a meeting's reading went without is not what the measure of
         * every meeting went without: a group too wide to walk bears on the meetings it could have
         * stated and on no others. Which those are is the reading's own to work out
         * ({@link InteractionEvidence#at}), and this takes the answer whole for the reason the four
         * above do — what is open about the meeting itself with it.
         */
        public static Finding by(FindingSubject subject, InteractionEvidence.OfOneMeeting found,
                                 About about) {
            return new Finding(subject, found.weakening(), about, found.open());
        }

        /**
         * The same, where what found it is the reading of one rewrite of a body.
         *
         * <p>A sixth, for the reason the two above are: another rewrite left open bears on that
         * rewrite and not on this one, so what this went without is the reading's own to say
         * ({@link ReplacementEvidence#each}).
         */
        public static Finding by(FindingSubject subject, ReplacementEvidence.OfOneRewrite found,
                                 About about) {
            return new Finding(subject, found.weakening(), about, NOTHING_OPEN);
        }

        /** The same, about a behavior. */
        public static Finding by(String behavior, ObligationCoverage found, About about) {
            return by(new FindingSubject.OfABehavior(behavior), found, about);
        }

        /**
         * Something the report says that no measurement established.
         *
         * <p>A rule this compiler could not read, a position nothing divides, a question nobody
         * answered, a row whose answer is owed: each is worth telling an author and none of them is
         * a measure coming to an answer. Nothing weakened them because nothing measured them, and a
         * build's answer to one is the account's alone.
         *
         * <p>What that does not say is whether a build refuses. Being read rather than measured and
         * being refused over are different questions, and folding them left a finding read straight
         * off the source with no way to be a gap: a row written {@code <?>} is as certain as a fact
         * gets and is exactly the work a build should stop for. What a build refuses over is a
         * finding whose subject is an {@link About.OfAnObligation} and is asked of the subject.
         */
        public static Finding noticed(String behavior, About about) {
            return noticed(new FindingSubject.OfABehavior(behavior), about);
        }

        /**
         * The same, where what found it is a walk over the rows at one line.
         *
         * <p>A fifth beside the four above, for the reason there are four: what such a walk went
         * without is neither a measure's status nor a fold of the readings of a point. It is
         * asymmetric — reading more rows leaves fewer lines standing, never more — so it carries
         * the condition rather than the consequence and names a line only where it read every row.
         * Taken whole for the reason the rest are: a caller handing over a measure beside it would
         * give this finding whatever another line of the same behavior went without.
         */
        public static Finding by(FindingSubject subject, AnotherLineTheRowsAllow.Stands found,
                                 About about) {
            return new Finding(subject, found.weakening(), about, NOTHING_OPEN);
        }

        /** The same, about whatever it was noticed of. */
        public static Finding noticed(FindingSubject subject, About about) {
            return new Finding(subject, WeakeningSet.none(), about, NOTHING_OPEN);
        }

        /**
         * The same, where what is owed is a class or a combination of classes, and what is open
         * about it is what was worked out beside the measurement.
         *
         * <p>Two things found it, each taken whole: the measurement, which says what it went
         * without, and what is open about the obligation itself ({@link
         * ObligationDisposition#openOn}). The second is not added to the first: the count was made
         * in full, and what is open is whether a row there can be written.
         */
        public static Finding by(String behavior, Measure<?> found, About about,
                                 CanonicalSelection<ObligationDisposition.Uncertainty> open) {
            return new Finding(new FindingSubject.OfABehavior(behavior), found.weakening(), about,
                    open);
        }

        /**
         * The parts of the body every row meeting this would reach, where that is what keeps it
         * open; empty otherwise.
         */
        public List<WhereNothingIsAnswered.Premise> premises() {
            return ObligationDisposition.premisesIn(open);
        }

        /**
         * What a build does about a finding, which is what neither surface used to say.
         *
         * <p>Three answers and not two, because the question is decided by two facts. Collapsing the
         * middle one into {@link #REPORTED} would say a measure decided something it did not: a kind
         * a build refuses over, from a measurement that came to no answer, is not a gap and is not a
         * kind nobody gates on either. A report already tells that one apart in words — "undecided
         * whether a row" against "no row" — and a document that had only two words would have put
         * them under one.
         */
        public enum Disposition {
            /** A gap a build refuses over. */
            REFUSED,
            /** A kind a build refuses over, from a measurement that came to no answer, or about an
             *  obligation no row can be shown writable at. */
            UNDECIDED,
            /** Not a kind a build refuses over, whatever its measurement managed. */
            REPORTED
        }

        public Finding {
            java.util.Objects.requireNonNull(about, "a finding is about something");
            open = open == null ? NOTHING_OPEN : open;
        }

        /**
         * Which kind of thing this is, read off what it is about.
         *
         * <p>The one place the two are related. A kind handed in beside the subject was a pair that
         * could disagree, and nothing checked it; here there is no pair. The two border kinds come
         * off one assessment of one point, and which of them a point is, is the role's answer —
         * written here rather than at the measure that found it and at every reader that sorts
         * findings, which is where the closed-border rule would otherwise be spelled three times.
         */
        public Kind kind() {
            return switch (about) {
                case About.ACaseNoRowExpects _ -> Kind.OUTPUT_CASE_UNSPECIFIED;
                case About.ACaseNothingWasSeenToProduce _ -> Kind.OUTPUT_CASE_UNVERIFIED;
                case About.ACaseNoRowAppliesItTo _ -> Kind.INPUT_CASE_UNSPECIFIED;
                case About.AClassNoRowIsIn _ -> Kind.AXIS_CLASS_UNCOVERED;
                // Asked of the role, whosever the line is: a body's line and a declaration's are the
                // same technique's item and are told apart under the same two codes.
                case About.ABorderObligation owed -> owed.role().againstTheLine()
                        ? Kind.BOUNDARY_UNMET : Kind.DOMAIN_POINT_UNCOVERED;
                case About.ALineTheRowsDoNotTellFromAnother _ ->
                        Kind.BOUNDARY_NOT_TOLD_FROM_ANOTHER;
                case About.ATiltOfADerivedValueNoRowShows _ ->
                        Kind.TILT_OF_A_DERIVED_VALUE_NOT_SHOWN;
                case About.APositionNoLineDivides _ -> Kind.PARTITION_NOT_DERIVABLE;
                case About.ARuleWithoutALine _, About.ARuleNothingClassified _ ->
                        Kind.PARTITION_NOT_READ;
                case About.AStepThatMayStopARun _ -> Kind.STEP_MAY_STOP_A_RUN;
                case About.AStepWhoseStopIsNotShown _ -> Kind.STEP_STOP_NOT_SHOWN;
                // One word, whatever stopped the reading, and the reason beside it says which.
                // PARTITION_RULES_NOT_REACHED belongs to the finding above — a position the axes
                // did measure — and the two write nothing but the position, so sharing the word
                // would put two findings a reader can tell apart in the report under one a
                // consumer cannot.
                case About.APositionThisCouldNotRead _ -> Kind.PARTITION_NOT_READ;
                case About.APositionWhoseRulesWereNotReached _ ->
                        Kind.PARTITION_RULES_NOT_REACHED;
                case About.APositionReadWiderThanItsRules _ ->
                        Kind.PARTITION_VALUES_NOT_SEPARATED;
                case About.AQuestionNothingAnswered _ -> Kind.RULE_UNACCOUNTED;
                case About.AnArmNoRowGoesThrough _ -> Kind.ARM_UNREACHED;
                case About.ARuleNoRowTakes _ -> Kind.DECISION_RULE_UNCOVERED;
                case About.ACombinationNoRowMakes _ -> Kind.INTERACTION_UNCOVERED;
                case About.ACombinationOfTwoClassesNoRowIsIn _ -> Kind.PAIR_UNCOVERED;
                case About.ARewriteNoRowTellsApart _ -> Kind.REWRITE_UNNOTICED;
                // The row and the arm whose rows are all owed answers are one thing to do, and it
                // is not the thing an unreached arm is. A row goes through this arm, so publishing
                // it as an arm nothing reaches would tell a consumer the opposite of what happened.
                case About.AnUnansweredRow _, About.ARowAtAnArmAwaitsItsAnswer _ ->
                        Kind.UNANSWERED_ROW;
            };
        }

        /**
         * What a build does about this one: the kind and the measurement behind it, together.
         *
         * <p>The one statement of it. Both surfaces of a report write this word rather than reading
         * the kinds a second time, so what a report marks and what a build refuses over cannot come
         * apart.
         */
        public Finding.Disposition disposition() {
            if (!(about instanceof About.OfAnObligation)) {
                return Finding.Disposition.REPORTED;
            }
            // What the measurement that found this went without, and not a word for how far it
            // got. A build refuses over a gap a measure established; where something the measure
            // reads could not be read, what it did not find is undecided rather than absent. And
            // where the measure went without nothing and the obligation itself is open — no row can
            // be shown writable there — it is undecided for that reason instead.
            return established() ? Finding.Disposition.REFUSED : Finding.Disposition.UNDECIDED;
        }

        /**
         * Whether what this says is so: the measurement behind it went without nothing, and nothing
         * is open about what it is about.
         *
         * <p>The one place the two are put together. A report choosing between "no row" and
         * "undecided whether a row", a build deciding whether to refuse and a generation deciding
         * whether to offer a row all ask this; each putting the two together for itself is how one
         * of them comes to leave the second out.
         */
        public boolean established() {
            return weakenedBy.isEmpty() && open.isEmpty();
        }

        /** Whether a build is entitled to refuse over this. */
        public boolean isAdequacyGap() {
            return disposition() == Finding.Disposition.REFUSED;
        }

        public Optional<DiagnosticCode> code() {
            return kind().code();
        }
    }

    /**
     * One line a declaration is owed, with what became of it and where the declaration is.
     *
     * <p>Held together because they are asked together and by more than one reader: a verdict rests
     * on what became of the line, a document publishes which declaration owes it, a report prints it
     * under that declaration, and a generation answers what it can do about it. Each of those
     * working it out from the readings is what the debt was introduced to stop.
     *
     * <p>One of these per line the module owes, and never one per owner of it. A line two of the
     * module's declarations took an end in together is one row to write, so it is one debt, one
     * finding, one item of the verdict and one thing to generate; who owes it is a list and that is
     * all the list is.
     *
     * @param debt   what the readings of the line came to
     * @param axis   what the line is on, in the words the declaration wrote it in. Here rather than
     *               on the debt because only a declaration has such a word: a reading names the
     *               position it met the line at and there are as many of those as there are
     *               positions, and a line no declaration drew is on nothing anybody named
     * @param owners the module's own declarations that owe it. Where each of them is written is
     *               asked of the module that wrote it, and is no part of this. Never
     *               empty: a line no declaration here owes is not this module's debt and is not one
     *               of these
     */
    public record DeclaredDebt(BorderObligationPointAssessment debt, String axis,
                               List<Owner> owners) {

        /**
         * One declaration that owes the line.
         *
         * <p>Which declaration, and not where it is written. A reader is sent to it by asking the
         * module that wrote it where it is, which is a question of its own and one whose answer
         * moves when the file does — while what the line is owed by does not.
         */
        public record Owner(TypeSymbol.AtModule declaration) {

            public Owner {
                if (declaration == null) {
                    throw new IllegalArgumentException("an owner is some declaration");
                }
            }
        }

        public DeclaredDebt {
            owners = List.copyOf(owners);
            if (debt == null || owners.isEmpty()) {
                throw new IllegalArgumentException("a debt is some declaration's, somewhere");
            }
            if (axis == null) {
                throw new IllegalArgumentException(
                        "a declaration's line is a line on something it wrote: " + debt.point());
            }
        }

        /** What this point asks of a row, as a report writes it. */
        public String said() {
            return debt.said(axis);
        }

        /** What a row here would have to do, as a report writes it. */
        public String against() {
            return debt.against(axis);
        }

        /**
         * Whether the declaration has a quantity to say the point on.
         *
         * <p>Asked rather than read back off {@link #said()}. A line between two positions writes
         * its level as a distance from the other one, which is a reading's name for it and not the
         * declaration's, so there is no quantity here and the point is the rule's line and the role
         * on it. A report comparing the sentence with the rule's name to work that out would be
         * deciding from the words what the account already answers.
         */
        public boolean namesItsQuantity() {
            return against() != null;
        }

        /** What a finding about it is about, which is every declaration that owes it. */
        public FindingSubject.OfADeclaration subject() {
            return new FindingSubject.OfADeclaration(
                    owners.stream().map(Owner::declaration).toList());
        }

        /**
         * One declaration to point at, for a reader that has room for one.
         *
         * <p>The first in the order the line names its owners, which is the declarations' own order
         * and not the order a walk found them in. A choice about where to put a mark and not about
         * whose the line is: what a finding is about is every one of {@link #owners}, and a reader
         * wanting the rest asks for them.
         *
         * <p>Which declaration and not where it is. Where a declaration is written is the module
         * that wrote it answering, asked when a sentence is about to be written; carried here, an
         * edit that moved the declaration and changed nothing it says would be an edit to this
         * debt and to every finding made of it.
         */
        public TypeSymbol.AtModule pointAt() {
            return owners.getFirst().declaration();
        }
    }

    /**
     * A line one of this module's declarations drew, once however many positions read it.
     *
     * <p>What the declaration wrote, counted for the declaration. A line a clause of a {@code data}
     * drew is the same line wherever the type is carried, so it is counted once, among the
     * declarations' borders. Counted under each behavior, one line would be a border of every
     * behavior carrying the type, a body that compares nothing among them.
     *
     * <p>Not a debt, and not what the line leaves out. What a row is owed at on the line is
     * {@link DeclaredDebt}'s and what no row is owed at is {@link DeclaredExclusion}'s, each filed by
     * whose the point is. This is the line, and what its own rule says of it: the roles it has no
     * point in, which the rule settles alone ({@link souther.compiler.partition.Border#inEachRole}).
     *
     * @param read      one reading of the line, which is what the rule and the quantity are asked
     *                  of; those are the line's and every reading says the same of them
     * @param axis      what the line is on, in the words the declaration wrote it in
     *                  ({@link DeclaredDebt#axis})
     * @param owners    the module's own declarations that wrote the line, never empty
     * @param carriedBy the behaviors whose positions read the line, each once, in the order the
     *                  module's readings are in. What a view of some of the behaviors is selected
     *                  by, and nothing else
     */
    public record DeclaredLine(BorderAssessment read, String axis,
                               List<DeclaredDebt.Owner> owners, List<String> carriedBy) {

        public DeclaredLine {
            owners = List.copyOf(owners);
            carriedBy = List.copyOf(carriedBy);
            if (read == null || axis == null || owners.isEmpty() || carriedBy.isEmpty()) {
                throw new IllegalArgumentException("a declaration's line is read somewhere, is on"
                        + " something it wrote, and is some declaration's: " + read);
            }
            if (read.border().obligation().at().isEmpty()) {
                throw new IllegalArgumentException("a declaration's line is at a value of its own: "
                        + read.border().obligation());
            }
        }

        /** The line, which is what tells one of these from another. */
        public BorderObligationId line() {
            return read.border().obligation();
        }

        /** The value of its own the line is at, which every declaration's line has. */
        public souther.compiler.partition.Level level() {
            return line().at().orElseThrow();
        }

        /** The roles the line has no point in, with why, in the order the roles are in. */
        public Map<PointRole, RoleAnswer.NoPoint> noPoint() {
            Map<PointRole, RoleAnswer.NoPoint> out = new LinkedHashMap<>();
            read.border().inEachRole().forEach((role, answer) -> {
                if (answer instanceof RoleAnswer.NoPoint none) {
                    out.put(role, none);
                }
            });
            return Collections.unmodifiableMap(out);
        }

        /** Where on what the declaration wrote the line is, as a report writes it
         *  ({@link #saidOn}). */
        public String said() {
            return saidOn(read, axis, level());
        }

        /** Whether the declaration has a quantity to say where the line is on
         *  ({@link #namesALevel}). */
        public boolean namesItsLevel() {
            return namesALevel(read);
        }

        /** Whether one of {@code behaviors} reads the line. */
        public boolean carriedByAny(Set<String> behaviors) {
            return carriedBy.stream().anyMatch(behaviors::contains);
        }
    }

    /**
     * A point of a line no row is owed at, said for the declarations whose fact it is.
     *
     * <p>Filed the way a debt is, by whose the point is ({@link LeftOutPoint#ownersIn}), and told
     * apart the way the model tells it apart ({@link NotOwedPoint}): the line, where on it, why, and
     * where else it was settled. A point beside a type's bound is left out by the bound alone, once
     * for the type. The point in the region beside it, where a record's clause on the field empties
     * that region, is another point, told apart by where the region stops; read at a bare value of
     * the type the same role is owed a row, and is a debt and not one of these. Whose each is, is
     * the attribution's answer and is not worked out here: it names a declaration that took in the
     * end the region stops at, and the declarations whose line it is.
     *
     * <p>Not a debt: nothing here is a row anybody is short of, so it is counted in neither number.
     *
     * @param point     which point, and what settled it
     * @param read      one reading of the line, which is what the rule and the quantity are asked of
     * @param axis      what the line is on, in the words its declaration wrote it in
     * @param role      which of the four the point is
     * @param owners    the module's own declarations whose fact it is, never empty
     * @param carriedBy the behaviors whose positions read it, each once
     */
    public record DeclaredExclusion(NotOwedPoint point, BorderAssessment read, String axis,
                                    PointRole role,
                                    List<DeclaredDebt.Owner> owners, List<String> carriedBy) {

        public DeclaredExclusion {
            owners = List.copyOf(owners);
            carriedBy = List.copyOf(carriedBy);
            if (point == null || read == null || axis == null || role == null
                    || owners.isEmpty() || carriedBy.isEmpty()) {
                throw new IllegalArgumentException("a point no row is owed at is some line's, read"
                        + " somewhere, and some declaration's: " + point);
            }
            if (point.line().at().isEmpty()) {
                throw new IllegalArgumentException("a declaration's line is at a value of its own: "
                        + point.line());
            }
        }

        /** The value of its own the line is at, which every declaration's line has. */
        public souther.compiler.partition.Level level() {
            return point.line().at().orElseThrow();
        }

        /** Where on what the declaration wrote the line is, as a report writes it
         *  ({@link #saidOn}). */
        public String said() {
            return saidOn(read, axis, level());
        }

        /** Which side of the line the point is on, where the line has two points in the role. */
        public SearchMessage whichSide() {
            return read.border().sideOf(point.point());
        }

        /** Whether the declaration has a quantity to say where the line is on
         *  ({@link #namesALevel}). */
        public boolean namesItsLevel() {
            return namesALevel(read);
        }

        /** Whether one of {@code behaviors} reads it. */
        public boolean carriedByAny(Set<String> behaviors) {
            return carriedBy.stream().anyMatch(behaviors::contains);
        }

        /**
         * Where else it was settled, as words to put after the line, or nothing where the line
         * alone settled it.
         *
         * <p>What tells the point from the same point of the same line settled elsewhere, so it is
         * said: a place the values stop at on the declaration's own quantity, and a line by its
         * rule.
         */
        public Message stoppedAt() {
            List<Message> said = new ArrayList<>();
            for (FarEnd each : point.stops()) {
                switch (each) {
                    case FarEnd.AtTheDomain(var reaches) ->
                            said.add(new ReportMessage.WhereTheValuesStopAt(
                                    reaches.at().spelled()));
                    case FarEnd.AtALine(var line, var _) ->
                            said.add(new ReportMessage.UpToTheLine(line.toldWithoutAPlace()));
                    case FarEnd.AtTheOrderEnd _ -> {
                    }
                }
            }
            if (said.isEmpty()) {
                return new ReportMessage.Nothing();
            }
            Message where = said.getLast();
            for (int i = said.size() - 2; i >= 0; i--) {
                where = new ReportMessage.SettledAtBoth(said.get(i), where);
            }
            return new ReportMessage.SettledElsewhere(where);
        }
    }

    /**
     * Where on what a declaration wrote a line is, as a report writes it.
     *
     * <p>The level where the line states one on the declaration's own quantity, written from the
     * line's own level and not from a reading's spelling of it: one line can arrive as 0 at one
     * position and as 0.00 at another. A line between two positions writes the other position there,
     * which is a reading's name and not the declaration's, so what is left is the quantity alone — as
     * {@link DeclaredDebt#said()} leaves it.
     */
    private static String saidOn(BorderAssessment read, String axis,
                                 souther.compiler.partition.Level at) {
        return namesALevel(read) ? axis + " = " + read.border().cut().of().writtenAt(at) : axis;
    }

    /**
     * Whether the declaration has a quantity to say where a line is on.
     *
     * <p>The question {@link DeclaredDebt#namesItsQuantity()} answers for a point, asked of the line:
     * a line between two positions has a level only in a reading's words, so a report names it by
     * its rule and the role on it.
     */
    private static boolean namesALevel(BorderAssessment read) {
        return read.border().cut().of().statesADeclarationRelativeLevel();
    }

    /**
     * What a module's declarations are owed, and how far the reading it was made from got.
     *
     * <p>Every debt and not only the ones something is short of. A line a row already stands at is
     * what a verdict rests on as much as one nothing stands at: read off the findings, the debts
     * that are covered are not there at all, and a verdict would be settled by a denominator made
     * of the gaps.
     *
     * <p><b>The module's own, which takes two things and not one.</b> A line is here when one of
     * this module's declarations owes it and some behavior of this module reads it. Owing it is the
     * line's answer ({@link souther.compiler.partition.AuthoredLine#ownersIn}): a clause of an
     * imported type says what it says wherever the type is carried, and a row written for it settles
     * the question for everybody, so a module carrying the type is asked for work it cannot do and
     * cannot check. Reading it is what there is to measure with — what a point asks of a row is read
     * off the readings — so a module that owes a line no behavior of it carries holds no debt for it
     * here, and nothing is said about the line at all.
     *
     * <p>An account and not a list, for the reason a behavior's is a {@link Measure}: what is owed
     * is read off the lines this module's behaviors met, so a reading that did not run out may have
     * left this short of debts it never saw. Handed the debts alone, a reader has a list that is
     * empty for two reasons — a module whose declarations owe nothing, and one whose lines nobody
     * could read — and the second reads as the first.
     *
     * <p>Two halves, because they are short of different things. {@code reading} is what finding
     * the debts went without; what became of each debt is the debt's own measurement, and
     * {@link #weakening()} is both.
     *
     * @param owed    every debt this module's declarations hold, covered or not
     * @param owed     every debt this module's declarations hold, covered or not
     * @param lines    every line this module's declarations drew that some behavior of it reads,
     *                 once per line however many positions read it
     * @param excluded every point no row is owed at that is this module's declarations' fact, once
     *                 per point however many positions read it. Filed by whose the point is, as the
     *                 debts are, and counted in neither number
     * @param reading  what finding them went without, under the behavior whose reading went
     *                 without it. By behavior and not as one set, because a reader shown some of a
     *                 module's behaviors is owed what those behaviors' readings went without and
     *                 not what the rest did — folded into one set here, a view filtered to one
     *                 behavior would carry a reason about a position its reader cannot see
     */
    public record DeclaredBoundaries(List<DeclaredDebt> owed, List<DeclaredLine> lines,
                                     List<DeclaredExclusion> excluded,
                                     Map<String, WeakeningSet> reading) {

        public DeclaredBoundaries {
            owed = List.copyOf(owed);
            lines = List.copyOf(lines);
            excluded = List.copyOf(excluded);
            // In the order the readings were made, which is what everything downstream of a
            // weakening is written in: a set of reasons keeps the order they were discovered in so
            // that two runs of one compile write one document, and a copy that did not would hand
            // that set its causes in whatever order a hash gave.
            reading = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(reading));
        }

        /**
         * The same account as a reader shown only {@code behaviors} is owed.
         *
         * <p><b>A selection of the debts and never a second answer about one of them.</b> A debt is
         * this module's, and so is the reading that settled it: a line an {@code invariant} drew is
         * owed once and a row written for any behavior carrying the type meets it, whichever
         * behavior that was. So which debts a reader is shown narrows with the behaviors shown —
         * one none of them carries is work nobody reading this can do — and what became of the ones
         * kept does not. Re-folded from the readings left, the same debt is answered a second time
         * from strictly less than it was answered from and comes back undecided, which is an
         * account of the selection and not of the module.
         *
         * <p>The two halves narrow differently because they answer different questions. {@code
         * reading} is what finding the debts went without, which a reader shown some of the
         * behaviors is owed for those and not for the rest; {@link DeclaredDebt} is what one found
         * debt came to, which nothing about the selection bears on.
         *
         * <p>What is not sliced either is who owes the line: a declaration owes it wherever the type
         * is carried, and which behaviors a reader is shown is no part of that.
         *
         * <p>The lines and the points no row is owed at narrow the way the debts do, by which
         * behaviors read them: one none of the behaviors shown reads is one this view says nothing
         * else about either.
         */
        public DeclaredBoundaries keptFor(Set<String> behaviors) {
            Map<String, WeakeningSet> kept = new LinkedHashMap<>(reading);
            kept.keySet().retainAll(behaviors);
            List<DeclaredDebt> owedHere = new ArrayList<>();
            for (DeclaredDebt each : owed) {
                if (each.debt().carriedByAny(behaviors)) {
                    owedHere.add(each);
                }
            }
            List<DeclaredLine> linesHere = lines.stream()
                    .filter(each -> each.carriedByAny(behaviors)).toList();
            List<DeclaredExclusion> excludedHere = excluded.stream()
                    .filter(each -> each.carriedByAny(behaviors)).toList();
            return new DeclaredBoundaries(owedHere, linesHere, excludedHere, kept);
        }

        /**
         * What this account went without, all of it.
         *
         * <p>The reading that found the debts and the measurement of each of them. A verdict and a
         * report read this rather than adding the two up themselves, which is what left the reading
         * out of the module's status while every debt said it had been measured in full.
         */
        public WeakeningSet weakening() {
            List<WeakeningSet> each = new ArrayList<>(reading.values());
            for (DeclaredDebt debt : owed) {
                each.add(debt.debt().item().weakening());
            }
            return WeakeningSet.unionOf(each);
        }
    }

    /**
     * That account, made once.
     *
     * <p>The one place the readings of a line are folded into what is owed. A report, a build's
     * refusal, a document and a generation all ask what became of a line an {@code invariant} drew,
     * and four foldings of one set of readings are four answers about it.
     */
    public record DeclaredBorders(String name) implements Key<DeclaredBoundaries> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<DeclaredBoundaries> compute(Db db) {
            HowALineIsRead reading = linesAskedOf(db);
            Map<String, Measure<List<BorderAssessment>>> lines =
                    db.ask(new BoundaryReadings(name, reading)).value();
            List<BorderObligationPointAssessment> points =
                    db.ask(new Obligations(name, new GenerationScope.Module(), reading)).value();
            if (lines == null || points == null) {
                // Nobody read this module's lines, so what its declarations are owed was not
                // measured either. Answered as an account with no debts, that would be this module
                // owing nothing — which is what a module whose every line is covered also answers.
                return Answer.absent();
            }
            // What finding the debts went without, which is what the readings they are found from
            // went without. Carried rather than dropped: a reading that did not run out may have
            // left a line this module's declarations owe unread, and an account that said nothing
            // about it would report the debts it happened to see as all there are.
            Map<String, WeakeningSet> went = new LinkedHashMap<>();
            lines.forEach((behavior, read) -> {
                if (!read.weakening().isEmpty()) {
                    went.put(behavior, read.weakening());
                }
            });
            Map<BorderObligationId, List<Read>> declared = declaredLines(name, lines);
            Map<NotOwedPoint, List<LeftOutAt>> leftOut = leftOutBy(name, lines);
            if (points.isEmpty() && declared.isEmpty() && leftOut.isEmpty()) {
                return Answer.of(new DeclaredBoundaries(List.of(), List.of(), List.of(), went));
            }
            // Where a declaration is, which is what an owner is named by and is no part of what the
            // points are. Asked here, once, and its absence is this measure having no answer rather
            // than a debt built without it.
            RuleReadingSource ruleReading = Shapes.ruleReading(db, name).value();
            souther.compiler.check.ReadingPolicy policy = db.ask(new Front.Reading()).value();
            if (ruleReading == null || policy == null) {
                return Answer.absent();
            }
            Map<TypeSymbol, souther.compiler.check.DeclaredBorders> declarations =
                    new LinkedHashMap<>();
            PublishedDeclarations published = Shapes.publishedDeclarations(db);
            DeclarationCitations citations = Shapes.declarationCitations(db);
            RuleReadingContext context = RuleReadingContext.of(ruleReading, policy, db.readings(), Front.dayOf(db));
            // What a line is on is the line's, so every debt on it and the line itself are named
            // by one answer, worked out once.
            Map<BorderObligationId, String> axes = new HashMap<>();
            Function<BorderObligationId, String> axisOfLine = id -> axes.computeIfAbsent(id,
                    each -> axisOf(each, declarations, published, citations, context));
            List<DeclaredDebt> out = new ArrayList<>();
            // A run that stops at a body's own rule exists in that body and nowhere else, so no
            // declaration is owed a row inside it however the line beside it was written; and this
            // module keeps an account only where its own declarations are among what owes the
            // point. Which points those are is the reading's own answer, carried through the
            // gathering: a module reading a line another module wrote and narrowing nothing about
            // it owes nothing here, which is the dependency it carries rather than a debt.
            for (BorderObligationPointAssessment debt : points) {
                List<DeclaredDebt.Owner> owners = new ArrayList<>();
                for (TypeSymbol.AtModule owner : debt.ownersIn(name)) {
                    owners.add(new DeclaredDebt.Owner(owner));
                }
                // A point this module keeps no account of: a row its own reading settled, which
                // is that body's to write, or a line owed to declarations elsewhere. Left out here
                // and gathered all the same, so that whoever does keep the account has every
                // reading of it.
                if (owners.isEmpty()) {
                    continue;
                }
                out.add(new DeclaredDebt(debt, axisOfLine.apply(debt.id()), owners));
            }
            List<DeclaredLine> drawn = new ArrayList<>();
            declared.forEach((line, readings) -> {
                // In the declarations' own order, which is the order a debt names its owners in, so
                // that a line and the debts on it are filed under one set of owners.
                List<DeclaredDebt.Owner> owners = line.line().ownersIn(name).stream()
                        .sorted().distinct().map(DeclaredDebt.Owner::new).toList();
                drawn.add(new DeclaredLine(readings.getFirst().line(), axisOfLine.apply(line), owners,
                        readings.stream().map(Read::behavior).distinct().toList()));
            });
            // What no row is owed at, filed the way the debts are: by whose the point is, which the
            // model concluded from what settled it ({@link LeftOutPoint#ownersIn}), and once per
            // point however many positions read it. Every reading of one point was settled by the
            // same things, so they agree about whose it is; owners are gathered over them all the
            // way a debt's are.
            List<DeclaredExclusion> excluded = new ArrayList<>();
            leftOut.forEach((point, readings) -> {
                List<DeclaredDebt.Owner> owners = readings.stream()
                        .flatMap(each -> each.owners().stream())
                        .sorted().distinct().map(DeclaredDebt.Owner::new).toList();
                BorderAssessment read = readings.getFirst().read().line();
                excluded.add(new DeclaredExclusion(point, read, axisOfLine.apply(point.line()),
                        read.border().roleOf(point.point()), owners,
                        readings.stream().map(each -> each.read().behavior()).distinct().toList()));
            });
            return Answer.of(new DeclaredBoundaries(out, drawn, excluded, went));
        }

        /** One reading of a line, and the behavior whose position it was read at. */
        private record Read(String behavior, BorderAssessment line) {}

        /** One reading of a point no row is owed at, and which of this module's declarations it
         *  names as whose the point is. */
        private record LeftOutAt(Read read, List<TypeSymbol.AtModule> owners) {}

        /**
         * Every reading of each point no row is owed at that this module's declarations are among
         * the owners of, by point, in the order the readings were made.
         *
         * <p>Whose a point is, is the model's answer and is read, not worked out: a point a body's
         * rule settled is that body's, and a point settled by declarations only this module keeps
         * no account of is somebody else's.
         */
        private static Map<NotOwedPoint, List<LeftOutAt>> leftOutBy(
                String module, Map<String, Measure<List<BorderAssessment>>> lines) {
            Map<NotOwedPoint, List<LeftOutAt>> byPoint = new LinkedHashMap<>();
            lines.forEach((behavior, read) -> {
                for (BorderAssessment line : read.made().orElseGet(List::of)) {
                    for (LeftOutPoint left : line.border().leavesOut()) {
                        List<TypeSymbol.AtModule> owners = left.ownersIn(module);
                        if (!owners.isEmpty()) {
                            byPoint.computeIfAbsent(left.point(), _ -> new ArrayList<>())
                                    .add(new LeftOutAt(new Read(behavior, line), owners));
                        }
                    }
                }
            });
            return byPoint;
        }

        /**
         * Every reading of each line this module's declarations drew, by line, in the order the
         * readings were made.
         */
        private static Map<BorderObligationId, List<Read>> declaredLines(
                String module, Map<String, Measure<List<BorderAssessment>>> lines) {
            Map<BorderObligationId, List<Read>> byLine = new LinkedHashMap<>();
            lines.forEach((behavior, read) -> {
                for (BorderAssessment line : read.made().orElseGet(List::of)) {
                    if (!line.origin().authoredLine().ownersIn(module).isEmpty()) {
                        byLine.computeIfAbsent(line.border().obligation(), _ -> new ArrayList<>())
                                .add(new Read(behavior, line));
                    }
                }
            });
            return byLine;
        }
    }

    /**
     * What a line is on, as the declaration wrote it.
     *
     * <p>The value a newtype wraps is written {@code value}, which is what the author writes in the
     * clause. A coordinate spells an empty path as "the value", which is what it is called where a
     * sentence says it rather than where a line is named.
     *
     * <p>Asked only of a line some declaration drew, and refused of the rest. A line a body's own
     * rule drew is on no quantity anybody wrote: where it is is the reading's answer and there are
     * as many of those as there are positions carrying the rule, so a point named after one of them
     * would be named after a place it is not owed at. Answered with the rule's own name instead,
     * a report said a comparison was the thing being compared.
     */
    private static String axisOf(souther.compiler.partition.BorderObligationId id,
                                 Map<TypeSymbol, souther.compiler.check.DeclaredBorders> read,
                                 PublishedDeclarations published, DeclarationCitations citations,
                                 RuleReadingContext reading) {
        TypeSymbol declaredOn = id.owedToTheDeclaration().orElseThrow(
                () -> new IllegalStateException("what a line with no declaration is on is not"
                        + " something anybody wrote: " + id));
        String named = declarationRead(read, declaredOn, published, citations, reading)
                // Which line of the declaration this is, asked of the rule. Taken apart
                // here, a reader would be deciding which rules have a clause and a
                // conjunct, which is the rule's own answer.
                .nameOf(id.declaredLine().orElseThrow());
        // A clause whose end this could not read from the declaration has no form to print, and
        // the rule's own name is the whole of what there is to call the line.
        return named == null ? id.saidWithoutAPlace() : named;
    }

    /** The declaration's own reading of its own rules, kept: it draws as many lines as its
     *  clauses have ends, and each of them would otherwise read the declaration again. */
    private static souther.compiler.check.DeclaredBorders declarationRead(
            Map<TypeSymbol, souther.compiler.check.DeclaredBorders> kept, TypeSymbol declaredOn,
            PublishedDeclarations published, DeclarationCitations citations,
            RuleReadingContext reading) {
        return kept.computeIfAbsent(declaredOn, each -> souther.compiler.check.DeclaredBorders
                .of(each, published, citations, reading));
    }


    /**
     * Every point this module's lines are owed a row at, with all the readings of each.
     *
     * <p>The one gathering of the readings, which every account of what is owed is a projection of.
     * A line is read wherever the model carries the rule, and a row for it is owed once — so the
     * readings of one point are what a search of it walks and a report's occurrences are, and two
     * gatherings of them are two answers to how much work there is.
     *
     * <p>The scope says which behaviors this is about, and the reading says how far each of their
     * points is settled. The two are asked separately because they are separate questions: every
     * reading of a point is gathered whatever the scope, because how many there are is what says
     * whether a walk of them saw everything, and what a narrower scope buys is not paying for a
     * behavior it was not asked about.
     *
     * <p>Whose each point is is carried through rather than asked here
     * ({@link souther.compiler.partition.PointAttribution}), which is what makes this one gathering
     * and not the declarations' one: {@link DeclaredBorders} keeps the account of the points this
     * module's declarations own, and a behavior keeps the account of the points its own rules
     * settled.
     *
     * <p>Nothing is composed. What building a row at a point came to is asked of
     * {@link BoundarySearch}, one reading at a time and by whoever is offering a row — so what
     * everybody pays for is the reading, and a request about one behavior spends nothing on the
     * rest.
     */
    public record Obligations(String name, GenerationScope scope, HowALineIsRead reading)
            implements Key<List<BorderObligationPointAssessment>> {

        /**
         * Read by the rules alone, every behavior's lines are read the one way whatever the scope
         * admits, so the scope decides nothing and is not part of the question. Kept as asked, each
         * behavior asking about its own points would fold every reading of the module again under a
         * key of its own, for the answer the module's key already holds.
         */
        public Obligations {
            if (reading == HowALineIsRead.THE_RULES_ALONE) {
                scope = new GenerationScope.Module();
            }
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<BorderObligationPointAssessment>> compute(Db db) {
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            Answer<Map<String, Sig>> sigs = db.ask(new Bodies.Signatures(name));
            if (!prepared.present() || !sigs.present()) {
                return Answer.absent();
            }
            List<BorderAssessment> readings = new ArrayList<>();
            // Every behavior's lines, read as asked at the ones the scope admits. How many
            // readings a point has is a fact about the model, so a scope that left the other
            // behaviors' lines unread would hand back a point that has one reading — and a walk of
            // that one would be a walk of everything there is, which is the reading that says a row
            // cannot be written at the line.
            //
            // The reading asked for is spent where the scope admits the behavior, and the rest are
            // read by the rules alone — which costs nothing and still says how many readings the
            // point has. What the scope decides is whose points this is about; how far a point it
            // is about is settled is the reading's, and a caller asking either of them got both
            // while the two were one condition.
            //
            // Every reading, also because which account a point falls in is a question about the
            // point and not about the lines it was found on. A line another module wrote can be
            // stopped where this module's declaration takes the position in, and the run beside it
            // is then this module's to answer for — dropped here, that point would be gathered
            // nowhere.
            //
            // How far finding them got is carried by whoever keeps an account, not here: what is
            // gathered is the points, and being short of some of them is a fact about the reading.
            Map<String, InputDomain> readInputs = db.ask(new Inputs(name)).value();
            //
            // Where this build measures some behaviors only, theirs are read first. A point exists
            // where one of them reads a line, and what the others read adds to how many readings it
            // has and makes no point of its own — so where they read none there is nothing for the
            // others to be counted at, and reading them is a cost for no answer.
            Adequacy.Choice choice = choiceOf(db);
            List<Hir.BehaviorDef> behaviors = prepared.value().behaviors();
            for (int pass = 0; pass < 2; pass++) {
                boolean theChosen = pass == 0 && choice.narrows();
                for (Hir.BehaviorDef behavior : behaviors) {
                    if (choice.narrows() && theChosen != chosen(db, name, behavior.name())) {
                        continue;
                    }
                    readings.addAll(linesReadIn(db, name, behavior, sigs.value(), readInputs,
                            scope.admits(behavior.name())
                                    ? reading : HowALineIsRead.THE_RULES_ALONE)
                            .made().orElseGet(List::of));
                }
                if (!choice.narrows() || readings.isEmpty()) {
                    break;
                }
            }
            if (readings.isEmpty()) {
                return Answer.of(List.of());
            }
            return Answer.of(BorderObligationPointAssessment.across(readings,
                    reading -> premisesAtTheLine(db, name, reading)));
        }

        /**
         * The parts of the body every row reaching {@code reading}'s line would reach, or nothing
         * where some such row answers.
         *
         * <p>The rows the way to the comparison leaves, drawn wide ({@link
         * InteractionCells#holdingEveryRowOf}), and not narrowed to the point: which class the value
         * at a point of the line is in is not read here, so the rows at the point are taken to be any
         * row on the way. A line no comparison of the body drew is on no way, and every row of the
         * behavior reaches it.
         */
        private static List<WhereNothingIsAnswered.Premise> premisesAtTheLine(
                Db db, String name, BorderAssessment reading) {
            String behavior = reading.border().cut().behavior();
            WhereNothingIsAnswered unanswered = db.ask(new Unanswered(name, behavior)).value();
            if (unanswered.regions().isEmpty()) {
                return List.of();
            }
            souther.compiler.partition.MeasuredInput subject = subjectOf(db, name, behavior);
            Partitions.Partitioning divided = db.ask(new Divided(name, behavior)).value();
            if (subject == null || divided == null) {
                return List.of();
            }
            WayToTheBorder way = divided.reaching().wayTo(reading.border().origin());
            return unanswered.everyRowIn(InteractionCells.holdingEveryRowOf(way, subject.axes()));
        }
    }

    /**
     * Which lines of a comparison the points of {@code name} would be said in the same words for,
     * and the number each is given ({@link WhereTheReadingsDiffer}).
     *
     * <p>A fact about a report and not about a point: two points are equal by what they are owed,
     * and what a reader is shown to tell them apart is worked out from every point of the module,
     * so it is asked here once and handed to whoever says a point. The scope is the module's
     * whatever the question, since the lines that share words are lines of other behaviors, and the
     * reading is the one the points were asked at.
     */
    public record ToldApart(String name, HowALineIsRead reading)
            implements Key<WhereTheReadingsDiffer> {

        /**
         * What a surface saying the points of {@code module} is handed, at the reading the build
         * asks lines at. A module whose points could not be gathered has none to say, so nothing
         * is consulted of the value it gets then.
         */
        public static WhereTheReadingsDiffer of(Db db, String module) {
            Answer<WhereTheReadingsDiffer> apart =
                    db.ask(new ToldApart(module, linesAskedOf(db)));
            return apart.present() ? apart.value() : WhereTheReadingsDiffer.NONE;
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<WhereTheReadingsDiffer> compute(Db db) {
            Answer<List<BorderObligationPointAssessment>> points =
                    db.ask(new Obligations(name, new GenerationScope.Module(), reading));
            if (!points.present()) {
                return Answer.absent();
            }
            return Answer.of(WhereTheReadingsDiffer.of(points.value()));
        }
    }

    /**
     * What each behavior of {@code name} is owed a row for at the lines its own rules drew, and how
     * far the reading that found those lines got.
     *
     * <p>The behaviors' side of the one relation {@link Obligations} gathers, the way
     * {@link DeclaredBorders} is the declarations' side: every point is in one of the two accounts
     * or in neither, and which is the point's own answer
     * ({@link BorderObligationPointAssessment#belongsToBehaviorAccount}). Nothing here reads the
     * lines and works the account out again — a count, a finding, a verdict and an offering that
     * each did so were four answers to how much work there is, and two of them disagreed.
     *
     * <p>A measure per behavior and not a list, for the reason the declarations' account is one:
     * what a behavior is owed is read off the lines its positions met, so a reading that did not run
     * out may have left the account short, and a verdict handed the entries alone would take a
     * behavior whose lines nobody could derive for one with nothing to answer for. The measure is
     * the lines' own ({@link BoundaryReadings}), read as the account.
     */
    public record BodyBorders(String name)
            implements Key<Map<String, Measure<List<BorderObligationPointAssessment>>>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, Measure<List<BorderObligationPointAssessment>>>> compute(Db db) {
            HowALineIsRead reading = linesAskedOf(db);
            Map<String, Measure<List<BorderAssessment>>> lines =
                    db.ask(new BoundaryReadings(name, reading)).value();
            List<BorderObligationPointAssessment> points =
                    db.ask(new Obligations(name, new GenerationScope.Module(), reading)).value();
            if (lines == null || points == null) {
                return Answer.absent();
            }
            Map<String, Measure<List<BorderObligationPointAssessment>>> out = new LinkedHashMap<>();
            lines.forEach((behavior, read) -> out.put(behavior, read.readAs(_ ->
                    points.stream().filter(point -> point.belongsToBehaviorAccount(behavior))
                            .toList())));
            return Answer.of(java.util.Collections.unmodifiableMap(out));
        }
    }

    /**
     * What each behavior's rows owe by way of answers.
     *
     * <p>The one reading of the text that asks it. A row written {@code <?>} is a finding a build
     * refuses over and an entry the document publishes, and both come from here — asked a second
     * time where the findings are assembled, the two would be one judgement written twice, and the
     * distinction the source makes between a row an author left open and a row a parse could not
     * read would have to be kept true at each of them.
     *
     * <p>Answered from the shapes and from nothing a run produced. Every behavior a module declares
     * has one of these, including a behavior nobody wrote a row for, whose account is empty.
     */
    public record RowObligations(String name) implements Key<Map<String, RowSummary>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, RowSummary>> compute(Db db) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            if (!prepared.present()) {
                return Answer.absent();
            }
            Map<String, List<RowObligation>> owed = new LinkedHashMap<>();
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                owed.put(behavior.name(), new ArrayList<>());
            }
            for (Hir.Example example : prepared.value().module().examples()) {
                // The account is of the behaviors there are, by what each block's target resolved
                // to. A helper's rows are owed by no behavior, and a block nothing can run is
                // reported where the rows are run.
                if (!(example.subject()
                        instanceof Hir.ExampleSubject.OfABehavior(ValueName.Behavior exampled))) {
                    continue;
                }
                List<RowObligation> of = owed.get(exampled.name());
                if (of == null) {
                    continue;
                }
                for (Hir.ExampleRow row : example.rows()) {
                    RowDisposition stands = standingOf(row.expected());
                    // A row whose answer no parse could read is not an answer that is owed. It is
                    // malformed, a diagnostic says how, and counting it here would put a module
                    // full of syntax errors in front of a reader as work an author had left.
                    if (stands == null) {
                        continue;
                    }
                    of.add(new RowObligation(
                            RowRef.of(exampled.name(), row.pos(), row.identity()),
                            row.pos(), stands));
                }
            }
            Map<String, RowSummary> out = new LinkedHashMap<>();
            owed.forEach((behavior, rows) -> out.put(behavior, new RowSummary(rows)));
            return Answer.of(Collections.unmodifiableMap(out));
        }

        /** Where the source puts a row, or null where it is a row this account is not of. */
        private static RowDisposition standingOf(Hir.Expected expected) {
            return switch (expected) {
                case Hir.Expected.Asserted _ -> RowDisposition.MET;
                case Hir.Expected.Unanswered _ -> RowDisposition.UNMET;
                case Hir.Expected.Unwritten _ -> null;
            };
        }
    }

    /**
     * What a search for a row made of the combinations no row made and the classes of the input do
     * not say exist: which a run was seen making on a row the search composed, and which have no
     * row because the rules of their decisions leave no value.
     *
     * <p>Asked on the measure's behalf, as a rewrite no row tells apart is ({@link Replacements}):
     * what is found here decides whether a combination is owed a row at all, so nothing the
     * generation may spend stops it. A combination in neither was not shown to exist, which says
     * what this compiler composed and nothing about whether an input is there.
     */
    public record MeetingsSearchedFor(String name, String behavior)
            implements Key<MeetingsSearchedFor.WhatTheSearchSaid> {

        /**
         * What the search said of the combinations it was asked about.
         *
         * @param exist a row the search composed was seen making each of these
         * @param none  the rules of the decisions leave no value for each of these, which is
         *              the model's answer and holds of every row
         */
        public record WhatTheSearchSaid(Set<ObligationIdentity.OfACombinationOfDecisions> exist,
                                        Set<ObligationIdentity.OfACombinationOfDecisions> none) {

            private static final WhatTheSearchSaid NOTHING =
                    new WhatTheSearchSaid(Set.of(), Set.of());

            public WhatTheSearchSaid {
                exist = Collections.unmodifiableSet(new LinkedHashSet<>(exist));
                none = Collections.unmodifiableSet(new LinkedHashSet<>(none));
            }

            /** What the search said of one behavior's combinations, or nothing where it was not
             *  asked. */
            public static WhatTheSearchSaid of(Db db, String name, String behavior) {
                WhatTheSearchSaid said = db.ask(new MeetingsSearchedFor(name, behavior)).value();
                return said == null ? NOTHING : said;
            }

            /**
             * Whether a row is owed for {@code meeting}: it is, unless the rules of its decisions
             * leave no value. The one place that is asked, so that what a finding is raised for
             * and what a page says are not two readings of it.
             */
            public boolean owesARow(ObligationIdentity.OfACombinationOfDecisions meeting) {
                return !none.contains(meeting);
            }
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<WhatTheSearchSaid> compute(Db db) {
            Map<String, InteractionEvidence> all = db.ask(new Interacts(name)).value();
            InteractionEvidence evidence = all == null ? null : all.get(behavior);
            if (evidence == null) {
                return Answer.absent();
            }
            List<ObligationIdentity.OfACombinationOfDecisions> unshown =
                    evidence.notStatedToExist();
            if (unshown.isEmpty()) {
                return Answer.of(WhatTheSearchSaid.NOTHING);
            }
            Generated.Environment here = Generated.Environment.of(db, name, behavior);
            if (here == null) {
                return Answer.absent();
            }
            FillResult composed = here.searchedFor(GenerationPlan.of(here.subject(), List.of(),
                    List.of(), List.of(), unshown));
            Set<ObligationIdentity.OfACombinationOfDecisions> exist = new LinkedHashSet<>();
            Set<ObligationIdentity.OfACombinationOfDecisions> none = new LinkedHashSet<>();
            for (ObligationIdentity.OfACombinationOfDecisions each : unshown) {
                switch (composed.discharge().at(each)) {
                    case ClassDisposition.Built _ -> exist.add(each);
                    case ClassDisposition.Unresolved unresolved -> {
                        if (unresolved.came().proves()) {
                            none.add(each);
                        }
                    }
                }
            }
            return Answer.of(new WhatTheSearchSaid(exist, none));
        }
    }

    /**
     * Everything the measures found, whatever each of them is about.
     *
     * <p>The one statement of what counts as a finding. A report prints these, a build is warned about
     * the ones that are gaps, and {@code souther examples --strict} refuses on the same ones — three
     * projections of this and no second reading of the evidence. Computed whether or not the build
     * asked to be warned, because a report wants them either way; what the level decides is which
     * measures were made at all.
     */
    public record Findings(String name) implements Key<List<Finding>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<Finding>> compute(Db db) {
            Answer<CheckSurface> prepared =
                    db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            if (!prepared.present()) {
                return Answer.absent();
            }
            Map<String, SignatureEvidence> signatures = db.ask(new Witnesses(name)).value();
            // Asked whatever the level is. Each of these says for itself how much of it was made —
            // a line a fork drew comes back `ARMS_NOT_ASKED` where the rows were not instrumented,
            // and a line an invariant drew is measured either way — so dropping them here was this
            // deciding a second time what a measure had already answered, and dropping with them
            // every gap the measures did establish (issue #955).
            Map<String, PartitionEvidence> partitions = db.ask(new Coverage(name)).value();
            Map<String, Measure<List<BorderObligationPointAssessment>>> accounts =
                    db.ask(new BodyBorders(name)).value();
            Map<String, List<TiltOfADerivedValue>> weights = weightsOf(db, name);
            // The lines as the measurement read them, which is where what the rows leave standing
            // beside each of them is. Asked beside the account rather than worked out from it: the
            // account is what is owed at the points of a line, and this is the other thing one
            // reading of one line establishes about the rows.
            Map<String, List<BorderAssessment>> readings = readingsOf(db, name);
            Map<String, BranchEvidence> branches = db.ask(new BranchCoverage(name)).value();
            Map<String, InteractionEvidence> meetings = db.ask(new Interacts(name)).value();
            Map<String, ReplacementEvidence> replacements =
                    db.ask(new Replacements.Measured(name)).value();
            // The account of what the rows owe, which this does not read the text a second time
            // for: a row an author left open is one entry there and one finding here, and the two
            // cannot come apart.
            //
            // Held to answering, unlike the measures above. It is answered from the shapes this
            // one has already asked for, so an absence is not a measure that did not run.
            Map<String, RowSummary> rows = Objects.requireNonNull(
                    db.ask(new RowObligations(name)).value(),
                    () -> "what the rows of `" + name + "` owe was not read");

            // One list and not a block per behavior. What each finding is about is its own
            // ({@link FindingSubject}), and a map keyed by behavior has no key for a finding about
            // a declaration — so one had to be filed under whichever behavior carrying the type a
            // walk reached first, which is a choice nothing made and a reader cannot check
            // (issue #1062). Whoever prints a block per behavior groups these; the model says what
            // each is about.
            //
            // In the order the module declares its behaviors, because a build reads the warnings
            // these become and a set of warnings whose order moves between runs is a diff nobody
            // wrote.
            List<Finding> out = new ArrayList<>();
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                unansweredRows(rows.get(behavior.name()), out);
                PartitionEvidence divided =
                        partitions == null ? null : partitions.get(behavior.name());
                // Where the body answers nothing, the one reading every obligation of it is asked
                // against: a case of an input, a class of a position and a combination of two are
                // one question there, and three readings of it could come to three answers.
                WhereNothingIsAnswered answersNothing =
                        db.ask(new Unanswered(name, behavior.name())).value();
                signatureFindings(behavior.name(),
                        signatures == null ? null : signatures.get(behavior.name()),
                        divided, answersNothing, out);
                partitionFindings(behavior, divided,
                        accounts == null ? null : accounts.get(behavior.name()),
                        readings == null ? List.of()
                                : readings.getOrDefault(behavior.name(), List.of()),
                        weights == null ? List.of()
                                : weights.getOrDefault(behavior.name(), List.of()),
                        answersNothing, out);
                BranchEvidence branch = branches == null ? null : branches.get(behavior.name());
                if (branch != null && branch.measured().made().isPresent()) {
                    out.addAll(armFindings(behavior.name(), branch.arms()));
                }
                combinationFindings(behavior.name(), CombinationCriterion.of(
                        meetings == null ? null : meetings.get(behavior.name()), divided),
                        MeetingsSearchedFor.WhatTheSearchSaid.of(db, name, behavior.name()),
                        answersNothing, out);
                ReplacementEvidence rewrites =
                        replacements == null ? null : replacements.get(behavior.name());
                if (rewrites != null) {
                    rewriteFindings(behavior.name(), rewrites, out);
                }
            }
            declaredFindings(db, name, out);
            return Answer.of(List.copyOf(out));
        }

        /**
         * The rewrites of one body no row tells apart, where some row shows each answering
         * differently.
         *
         * <p>Weakened by what the rows behind them went without and by nothing else. A rewrite left
         * open beside one of these says nothing about whether a row tells this one apart, and
         * carried onto it would take a gap two rows have settled and leave it undecided.
         */
        private static void rewriteFindings(String behavior, ReplacementEvidence rewrites,
                                            List<Finding> out) {
            for (ReplacementEvidence.OfOneRewrite each : rewrites.each()) {
                if (each.rewrite().outcome() instanceof ReplacementEvidence.Unnoticed(var shownBy,
                        var lookFor)) {
                    out.add(Finding.by(new FindingSubject.OfABehavior(behavior), each,
                            new About.ARewriteNoRowTellsApart(behavior,
                                    each.rewrite().written(), each.rewrite().reportAt(),
                                    shownBy, lookFor)));
                }
            }
        }


        /**
         * The combinations of one behavior no row covers, under the criterion it is held to.
         *
         * <p>Only where a reading of the runs was made, which is what every measure over a run is
         * asked first: a measure with no value has not found a combination nothing meets, it has
         * found nothing — and a list of all of them would be read as a list of gaps.
         *
         * <p>A search is beside it only for a combination the classes of the input do not say
         * exist. What a combination asks for is that the decisions were made together, and the
         * measure that counts them is the whole of what says one is uncovered; whether anything
         * could compose a row for it is a further question, and the answer to it is not part of
         * whether the requirement stands. Where the classes do not say a combination exists the
         * two are one question, and a row a run was seen making it with is what answers it.
         */
        private static void combinationFindings(String behavior,
                                                CombinationCriterion criterion,
                                                MeetingsSearchedFor.WhatTheSearchSaid searched,
                                                WhereNothingIsAnswered answersNothing,
                                                List<Finding> out) {
            // Under the criterion the behavior is held to, which the one choice says for every
            // surface. Asking the measures directly would be this reader deciding it a second
            // time, and the two would part on the first behavior where one of them is short.
            switch (criterion) {
                case null -> { }
                case CombinationCriterion.Interactions(var meetings) -> {
                    if (meetings.made().made().isEmpty()) {
                        return;
                    }
                    for (ObligationIdentity.OfACombinationOfDecisions each
                            : meetings.notMadeByRows()) {
                        // The model leaves nothing to write a row for: counted, and nobody's work.
                        if (!searched.owesARow(each)) {
                            continue;
                        }
                        // What this meeting's own reading went without, and not what the measure
                        // did. A group the walk would not take leaves the meetings it could have
                        // stated undecided and says nothing about the rest — held to the measure,
                        // a gap the rows established would be undecided because something else
                        // went unwalked.
                        out.add(Finding.by(new FindingSubject.OfABehavior(each.behavior()),
                                meetings.at(each, searched.exist()),
                                new About.ACombinationNoRowMakes(each)));
                    }
                }
                // The combinations of two classes nothing is in. Made where the count was made and
                // nowhere else: a space nobody walked is not a space every combination of which is
                // missing, which is what a list of the whole of it would say.
                case CombinationCriterion.PairFallback(var space) -> {
                    for (ObligationIdentity.OfAFallbackPairCell each : space.left(behavior)) {
                        out.add(Finding.by(behavior, space.counted(),
                                new About.ACombinationOfTwoClassesNoRowIsIn(each),
                                ObligationDisposition.openOn(
                                        answersNothing.everyRowAt(each.classes()))));
                    }
                }
            }
        }

        /**
         * The rules of one behavior's decision that no row takes and something can stand in.
         *
         * <p>Three answers upstream and one of them is a finding. A rule the model's own rules
         * leave no value for is owed nothing; a rule the search looked for and did not find is
         * neither covered nor a gap, and reporting it would be a shortfall of this compiler told to
         * an author as work of theirs. Only a rule something was seen standing in is a row somebody
         * can write. None of the three is about what the rows do, which is what the coverage these
         * are asked over already answered.
         *
         * <p>The search is asked only where a rule is left. A behavior whose rows take every rule
         * settles the question without composing anything, which is what keeps this off the builds
         * that have nothing to find.
         */
        private static void decisionFindings(Db db, String module, String behavior,
                                             DecisionEvidence decision, List<Finding> out) {
            // Only where a reading of the runs was made. A measure with no value has not found a
            // rule nothing takes — it has found nothing — and the arms measure answers the same way
            // for the same reason: what is missing where nothing was read is not a set of gaps, and
            // what the build is told instead is the measure's own word for why there is no number.
            if (decision == null || decision.took().made().isEmpty()
                    || decision.notTakenByRows().isEmpty()) {
                return;
            }
            Map<DecisionRule, SettledAcross> settled =
                    db.ask(new DecisionSearch(module, behavior)).value();
            if (settled == null) {
                return;
            }
            Set<DecisionRule> notTaken = new HashSet<>(decision.notTakenByRows());
            // Made from the reading that found it, which is what says whether a build may refuse
            // over one: a rule nothing was seen taking, where a row could not be placed, is one a
            // row may already take.
            //
            // And a rule every row of which reaches an `unreachable` is one too, with no search
            // behind it: it is owed a row the way any rule is, and what is open about it is the
            // premise the body states. Unless the model settled it, which outranks the premise.
            //
            // One finding per rule, whatever number of places state it: the places are where it
            // stands, and a row taking it at any of them takes it. A reader is shown the first.
            for (souther.compiler.partition.DecisionReading.Stated stated
                    : decision.read().stated()) {
                SettledAcross came = settled.get(stated.rule());
                boolean owed = came == null
                        ? notTaken.contains(stated.rule())
                                && decision.unanswered().containsKey(stated.rule())
                        : came.requirement() instanceof RuleRequirement.Required;
                if (owed) {
                    out.add(Finding.by(new FindingSubject.OfABehavior(behavior),
                            decision.at(stated),
                            new About.ARuleNoRowTakes(behavior, stated.display())));
                }
            }
        }

        /**
         * What the module's own declarations are short of, from the debts the module holds.
         *
         * <p>One finding per authored line and not per reading of it. A clause of a {@code data}
         * says something about the type wherever the type is carried, so a row standing at the line
         * is evidence about the type and the behaviors carrying it have nothing to add: over
         * {@code crm} one clause of {@code UserId} is read at 126 positions of 74 behaviors, and
         * discharging what that asked for meant writing 126 rows that each stand at the same point
         * (issue #1062).
         *
         * <p>Read off {@link DeclaredBorders} rather than folded here. The debts are what a verdict
         * rests on, what a document publishes and what a generation answers about, and a finding is
         * one more reading of them — worked out again here, each of those consumers would be
         * answering from the readings and the aggregation would hold in none of them.
         */
        private static void declaredFindings(Db db, String module, List<Finding> out) {
            DeclaredBoundaries account = db.ask(new DeclaredBorders(module)).value();
            if (account == null) {
                return;
            }
            for (DeclaredDebt owed : account.owed()) {
                ObligationAssessment item = owed.debt().item();
                if (!(item.disposition() instanceof ObligationDisposition.Unmet)) {
                    continue;
                }
                out.add(Finding.by(owed.subject(), item.coverage(),
                        new About.APointOfADeclaredBorder(owed)));
            }
        }

        /**
         * What the rows left undone about the cases of one signature.
         *
         * <p>Each finding is carried at its own measure's account: a case nothing claims is, where
         * that measure could not read every row, a case nothing <em>seen</em> claims — which is why
         * it is said as undecided rather than withheld. Which of them are said at all is each
         * measure's own question below.
         *
         * <p>Takes the name rather than the whole declaration, because that is what it uses — and
         * because a producer that needs a compiled behavior to run can only be held to
         * what some source happens to produce. What decides a build's answer here is which
         * measurement each finding is given, and the states that tell a right answer from a wrong
         * one are states a fixture may or may not reach; handed the evidence, this can be shown the
         * state itself.
         *
         * <p>Where a case of an input is owed is the evidence's own answer and is asked of it. The
         * measure knows both halves — which input it is of, and whether the behavior has a position
         * of its own — so a finding worked out here would be the second reading of one rule.
         *
         * <p>And where it has one, whether that position is owed a row per class is the classes
         * measure's ({@code divided}), which is null where there is none to ask.
         */
        static void signatureFindings(String behavior,
                                      SignatureEvidence signature, PartitionEvidence divided,
                                      WhereNothingIsAnswered answersNothing, List<Finding> out) {
            if (signature == null || signature.counted().made().isEmpty()) {
                return;
            }
            OutputCaseEvidence output = signature.output();
            for (TypeSymbol missing : output.unspecified()) {
                out.add(Finding.by(behavior, output.cases(),
                        new About.ACaseNoRowExpects(behavior, missing)));
            }
            // Where the behavior answered for no row, every case is unverified and naming each of
            // them adds nothing to that. Asked of the rows rather than of the declaration: the two
            // agree only while the one thing that applies a behavior is the compile that generated
            // it, and a run that did apply an injected behavior would go on saying nothing about the
            // cases it was never seen to produce.
            //
            // How many rows were answered for, rather than whether any case was observed. A run whose
            // answers are of a type nothing here names observed no case and produced answers all the
            // same, and the cases it did not confirm are worth naming exactly as anywhere else.
            //
            // Left out here rather than at the printing, so that what a report shows and what a build
            // is told come from one list.
            if (output.cases().made().map(OutputCaseEvidence.Cases::answeredRows).orElse(0) > 0) {
                for (TypeSymbol missing : output.unverified()) {
                    if (!output.unspecified().contains(missing)) {
                        out.add(Finding.by(behavior, output.cases(),
                                new About.ACaseNothingWasSeenToProduce(missing)));
                    }
                }
            }
            // Walked as the evidence rather than by index: which input this is, is the evidence's
            // own answer now, so a finding is not handed a number worked out beside the list.
            //
            // Over the positions there are, and asked rather than defaulted. A measure that did not
            // reach the boundary has no position for a gap to be at; standing in an empty list for
            // one would walk it and find nothing, which reads the same as a behavior every position
            // of which is covered.
            if (signature.inputs().made().isEmpty()) {
                return;
            }
            for (InputCaseEvidence input : signature.positions()) {
                for (TypeSymbol missing : input.unspecified()) {
                    // This input's own measurement. One position whose rows could not be classified
                    // says nothing about the position beside it, and a finding handed the signature's
                    // union would report both as undecided over one of them.
                    //
                    // And the class of that position the case is, which is the account's key for
                    // the one thing this and the domain measure are both about. Named here, where
                    // the position is in hand, so that the two halves of one obligation are two
                    // readings of one entry rather than two entries that happen to coincide.
                    //
                    // That class is also what says whether a row can be written for the case: one
                    // the body answers nothing at is one every row of which is refused.
                    WhereACaseOfAnInputIsOwed owed =
                            signature.owedAt(behavior, input.at(), missing);
                    if (divided != null && owed instanceof ObligationIdentity.OfAClass(var at)
                            && !divided.owesARowPerClassAt(at.at())) {
                        continue;
                    }
                    About about = new About.ACaseNoRowAppliesItTo(input, missing, owed);
                    out.add(owed instanceof ObligationIdentity.OfAClass(var at)
                            ? Finding.by(behavior, input.cases(), about, ObligationDisposition
                                    .openOn(answersNothing.everyRowAt(Set.of(at))))
                            : Finding.by(behavior, input.cases(), about));
                }
            }
        }

        /**
         * The entries of {@code owed} that are waiting for an answer, one finding each.
         *
         * <p>The account's unmet group and nothing worked out here. Whether a row's answer is owed
         * is settled where the row was read, and every other way of reaching it goes through
         * something that answers a different question and drops this one when its own answer is no:
         * an arm carries it only while no other row covers the arm, only while the behavior has
         * arms at all, and only while nothing weakened the measurement over the rows; a statement
         * carries it only while the row's values are small enough to hand on. None of those is what
         * makes a row's answer owed.
         *
         * <p>{@link Finding#noticed} because nothing measured it. There is no run behind this and
         * nothing about it could have come out otherwise — the row is written and its answer is
         * not — so it carries no weakening and a build's answer to it is the account's alone.
         */
        private static void unansweredRows(RowSummary owed, List<Finding> out) {
            for (RowObligation each : owed.unmet()) {
                out.add(Finding.noticed(each.rowRef().behavior(),
                        new About.AnUnansweredRow(each.rowRef(), each.at())));
            }
        }

        /** What the rows reach of what the model distinguishes. A boundary is named only where the
         *  position was read on every row: a row writing the very number the rule names, whose
         *  observation was cut short elsewhere in the same input, is not a row that missed. */
        private static void partitionFindings(Hir.BehaviorDef behavior, PartitionEvidence partition,
                                              Measure<List<BorderObligationPointAssessment>> account,
                                              List<BorderAssessment> lines,
                                              List<TiltOfADerivedValue> weights,
                                              WhereNothingIsAnswered answersNothing,
                                              List<Finding> out) {
            if (partition == null) {
                return;
            }
            for (PartitionEvidence.AxisCoverage axis : partition.axes()) {
                // A class nothing sits in, where nothing was measured, is not a class no row is in.
                // Stopped here rather than where the line is printed: a finding is something a measure
                // established, and one from a measure that was never made is not established at all.
                if (axis.reached().made().isEmpty()) {
                    continue;
                }
                // What is owed and not only what no row is in: a class at a position nothing
                // reads is owed no row, and the report says beside the count why it is not asked
                // for. Over a measurement that was made these are the classes no row is in.
                for (PartitionEvidence.AxisClass missing : axis.owed()) {
                    out.add(Finding.by(behavior.name(), axis.reached(),
                            new About.AClassNoRowIsIn(missing),
                            ObligationDisposition.openOn(answersNothing.everyRowAt(
                                    Set.of(new ClassOfAPosition(axis.at(), missing.name()))))));
                }
            }
            // This behavior's account, walked as the things it is owed. One finding per thing and
            // not one per reading: a guard on a name every case of a sum spreads is read once
            // under each case and is one row to write, and a place two of this body's rules drew
            // a line at leaves a run owed to each of them, which are two. A line the declarations
            // are owed is answered once for the module and is no part of this account.
            for (BorderObligationPointAssessment owed
                    : account == null ? List.<BorderObligationPointAssessment>of()
                            : account.made().orElseGet(List::of)) {
                // The one state a finding is made of, and the account is what says which that is.
                // A point no row was measured against is not a gap, neither is one nothing has
                // shown a row can be written at, and neither is one the readings left undecided.
                if (!(owed.item().disposition() instanceof ObligationDisposition.Unmet)) {
                    continue;
                }
                out.add(Finding.by(behavior.name(), owed.item().coverage(),
                        new About.APointOfABorder(owed)));
            }
            linesNotToldApart(behavior.name(), lines, account, out);
            weightsNotShown(behavior.name(), weights, out);
            // What the model divides this position no way at all, which is the classes question and
            // is answered only for a position that has none.
            //
            // Over the verdict and not over a boolean read off it. The three answers are three
            // different things to say — the model divides nothing here, this could not read what is
            // written here, and a rule divides it in a way no line of this measure holds — and a
            // reader that asked only "is it the first" filed the other two under the first's
            // sentence (issue #1249). A fourth answer arrives here as a compile error.
            for (souther.compiler.partition.UndividedPosition position : partition.notDerivable()) {
                switch (position.why()) {
                    case souther.compiler.partition.UndividedPosition.Why.Absent _ ->
                            out.add(Finding.noticed(behavior.name(),
                                    new About.APositionNoLineDivides(position)));
                    // Both are said by the rule that stopped it, in a finding of its own with the
                    // rule named. Said here as well, they would be one situation under two
                    // sentences, and the one here has no rule to name.
                    case souther.compiler.partition.UndividedPosition.Why.CannotDerive _,
                         souther.compiler.partition.UndividedPosition.Why.StatedWithoutALine _,
                    // And a position of a behavior whose body this image has none of has no
                    // finding of its own either: what was short is the reading of the body, said
                    // once of the measure rather than once at each position it would have reached.
                         souther.compiler.partition.UndividedPosition.Why.BodyNotInEvaluation _
                            -> { }
                }
            }
            // And what this could not read, asked of the one reading that answers it. A position
            // with classes can still carry a statement nothing read, so this is not filtered by the
            // list above.
            for (PartitionEvidence.NotRead each : partition.notRead()) {
                // Not measured, because nothing here established anything either way about it.
                out.add(Finding.noticed(behavior.name(),
                        switch (each) {
                            case PartitionEvidence.NotRead.ARule rule ->
                                    new About.ARuleWithoutALine(rule);
                            case PartitionEvidence.NotRead.AnUnclassifiedRule rule ->
                                    new About.ARuleNothingClassified(rule);
                            case PartitionEvidence.NotRead.APosition position ->
                                    new About.APositionThisCouldNotRead(position);
                        }));
            }
            // And the steps some run is shown to stop at, and those where whether one does is not
            // resolved: nothing is missing from the measure, and a reader is told where a run
            // ends short of an answer.
            for (WhatIsShownOfAStop each : partition.stopsShown()) {
                out.add(Finding.noticed(behavior.name(), switch (each) {
                    case StepWhereARunMayStop stops -> new About.AStepThatMayStopARun(stops);
                    case StepWhereAStopIsNotShown open -> new About.AStepWhoseStopIsNotShown(open);
                }));
            }
            // And what the reading could not hold together, which is neither of the two above: no
            // rule is answerable for it and nothing went unreached. Said whatever the axes made of
            // the position, since what it qualifies is the classes and not their absence.
            for (souther.compiler.inputs.PositionValuesNotSeparated each : partition.notSeparated()) {
                out.add(Finding.noticed(behavior.name(),
                        new About.APositionReadWiderThanItsRules(each)));
            }
            // A position the axes did measure, whose rules this reading is short of. A different
            // thing to act on from one nothing divided: the classes beside it are what the model
            // was read to say, and what was left unread may yet refuse one of them.
            //
            // Read off what the reading of the model recorded, and not off the measures it
            // weakened. A location is measured at as many numbers as the rules name of it and one
            // stop under the location weakens every one of them, so a finding per measure is one
            // thing that went wrong said as many times as the location has numbers. Which measures
            // it weakened is each measure's own to carry beside its classes.
            //
            // Those are a set, and the findings are read in order: by where each position is.
            List<ClosureGap.RulesNotReached> notReached = new ArrayList<>();
            for (Weakening each : partition.partitioned().weakening().causes()) {
                if (each instanceof Weakening.ModelReadingIncomplete(
                        ClosureGap.RulesNotReached gap)) {
                    notReached.add(gap);
                }
            }
            notReached.sort(Comparator.comparing(gap -> gap.at().at(), TermPath.structuralOrder()));
            notReached.forEach(gap -> out.add(Finding.noticed(behavior.name(),
                    new About.APositionWhoseRulesWereNotReached(gap))));
            // One per question a rule raised and nothing answered, whether or not the position it
            // is at came back with an axis. A rule that arrived and went unaccounted for is a fact
            // about the rule; that no axis could be derived is a fact about a measure, and the
            // second used to decide whether the first was said at all.
            for (PartitionEvidence.Unanswered each : partition.unanswered()) {
                // The question as the accounting holds it, whose own contract is that it is handed
                // on whole. Which of the names it carries a reader is shown, and what words the
                // question is put in, are the reader's — and both used to be settled here, one of
                // them only to be overruled by every surface that printed it.
                out.add(Finding.noticed(behavior.name(),
                        new About.AQuestionNothingAnswered(each)));
            }
        }

        /**
         * Each line of this behavior the rows do not tell from another beside it.
         *
         * <p><b>Asked of a line every point of which is met, and of no other.</b> A border with a
         * point no row is at is already short of the rows that show where it falls, and naming a
         * line beside it would put two sentences in front of an author about one border — the
         * second of which the first one's row may well answer. So this is the question after that
         * one: every point stood at, and the line still not shown to be where the model says.
         *
         * <p>One finding per line, which is what the reading holds one of. A line read at several
         * positions is folded into one before this, and the rows a line is held against are the
         * behavior's, so there is one answer to have.
         */
        private static void linesNotToldApart(String behavior, List<BorderAssessment> lines,
                                              Measure<List<BorderObligationPointAssessment>> account,
                                              List<Finding> out) {
            // Of the lines this behavior's account owes, and of no others. A line a declaration
            // drew is owed once for the module and is answered under that declaration, the way its
            // points are — reported here, one line would be shown under every behavior that reads
            // it, and each of them would be asking for a row somebody else owes.
            //
            // Whether the rows have met its points is not asked here. That is a condition of the
            // question rather than of the finding, and the answer carries it
            // ({@link AnotherLineTheRowsAllow.NotDueYet}) — asked in both places, one of them would
            // be the rule and the other would be a copy of it going out of step.
            java.util.Set<souther.compiler.partition.BorderObligationId> owes =
                    new LinkedHashSet<>();
            for (BorderObligationPointAssessment owed
                    : account == null ? List.<BorderObligationPointAssessment>of()
                            : account.made().orElseGet(List::of)) {
                owes.add(owed.point().line());
            }
            // One finding per line of the family the rows leave standing: each is owed a row of its
            // own, and one said for the border would be answered by a row ruling out any of them.
            for (BorderAssessment line : lines) {
                if (line.beside() instanceof AnotherLineTheRowsAllow.ByDirection named
                        && owes.contains(line.border().obligation())) {
                    for (AnotherLineTheRowsAllow.Stands standing : named.standing()) {
                        out.add(Finding.by(new FindingSubject.OfABehavior(behavior), standing,
                                new About.ALineTheRowsDoNotTellFromAnother(line,
                                        standing.direction())));
                    }
                }
            }
        }

        /**
         * Each position of each computation this behavior's rules cut at several places whose
         * weight no row fixes.
         *
         * <p>One finding per computation and position, and never one per border: the value is
         * computed once and every threshold of its table reads it, so a row on any border fixes
         * the weight for all of them. A position the rows leave undecided is no finding: nothing
         * was read, or the arithmetic gave out, and neither is a claim about the rows.
         */
        private static void weightsNotShown(String behavior, List<TiltOfADerivedValue> weights,
                                            List<Finding> out) {
            for (TiltOfADerivedValue each : weights) {
                each.positions().forEach((position, standing) -> {
                    if (standing instanceof TiltOfADerivedValue.Standing.NotShown) {
                        out.add(Finding.noticed(behavior, new About.ATiltOfADerivedValueNoRowShows(
                                each.value(), position, each.widestWith(position),
                                each.cited())));
                    }
                });
            }
        }

        /**
         * An arm no row goes through, at the arm and not at the declaration: what to do about it is
         * written there.
         *
         * <p>One per arm the account has settled that way. An arm a row that never finished might
         * have gone through is undecided and is named as that, and calling it unreached sends the
         * author after a row that exists.
         *
         * <p>Written off the account and nothing else, which is what lets it be held to that on its
         * own. What a build does about a finding turns on what the measurement behind it went
         * without, and the measurement behind this one is the arm's own reading — handed the branch
         * measure instead, an arm the rows certainly do not reach was reported as one nobody could
         * decide, because a fork somewhere else in the body stood for a number of rules nothing
         * established.
         */
        static List<Finding> armFindings(String behavior, ArmSummary arms) {
            List<Finding> out = new ArrayList<>();
            for (ArmObligation.Counted arm : arms.unmet()) {
                // The arm itself and not words about it. What to call one differs between a report,
                // which is written in one language, and a diagnostic, which is written in the
                // reader's — and the two readings ask the same arm rather than one of them being
                // handed the other's answer.
                //
                // Which of the two sentences the arm gets is the account's answer. An arm a row
                // already stands at, waiting for what the system answers, is work of a different
                // kind from an arm nobody has written a row for, and a reader that asked only
                // whether the arm was covered would send an author to write a second row beside the
                // one they have.
                out.add(Finding.by(behavior, arm.coverage(),
                        switch (arm.awaited()) {
                            case ArmObligation.Awaited.A_ROW_IS ->
                                    new About.ARowAtAnArmAwaitsItsAnswer(arm.display());
                            case ArmObligation.Awaited.NOTHING_IS ->
                                    new About.AnArmNoRowGoesThrough(arm.display());
                        }));
            }
            return List.copyOf(out);
        }
    }

    /**
     * What the rules of each body's decision are owed, for the surfaces that read the account.
     *
     * <p><b>Its own query, and not part of {@link Findings}.</b> Settling whether a rule is owed a
     * row composes a value and runs it, once per rule a row was not seen taking — and the rules of
     * a body are its ways, which multiply. Asked where every other measure's findings are, a
     * compile that wants none of this paid for all of it: one class of typing tests went from
     * under a second to nearly three minutes, and a body written to be too wide to walk from one
     * second to over half an hour.
     *
     * <p><b>Canonical is not eager.</b> There is one account and every surface is a reading of it;
     * what that says is that the surfaces read one answer rather than each making their own, and
     * not that a build which asks no surface a question computes it. This is that one answer, and
     * a surface demands it when it has a reader.
     *
     * <p>Read together with {@link Findings} by {@link #accountOf}, which is the only way in: a
     * surface joining the two lists itself would be a second statement of what the account holds,
     * free to leave one of them out.
     */
    public record DecisionFindings(String name) implements Key<List<Finding>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<Finding>> compute(Db db) {
            Answer<CheckSurface> prepared = db.ask(new Shapes.CheckSurface(name, WITH_ITS_ROWS));
            if (!prepared.present()) {
                return Answer.absent();
            }
            Map<String, DecisionEvidence> decisions = db.ask(new Decides(name)).value();
            List<Finding> out = new ArrayList<>();
            for (Hir.BehaviorDef behavior : prepared.value().behaviors()) {
                Findings.decisionFindings(db, name, behavior.name(),
                        decisions == null ? null : decisions.get(behavior.name()), out);
            }
            return Answer.of(List.copyOf(out));
        }
    }

    /**
     * Everything one module is owed a row for, which is what a surface acts on.
     *
     * <p>The account, and it means one thing. Every question it is answered by is asked here, so
     * that what this module is owed is the same list whoever asked — a value that came out
     * differently for two callers is not an account of anything, and a consumer comparing two
     * surfaces of one run would be comparing two definitions.
     *
     * <p>A question this compile could not answer leaves the account unanswered rather than short
     * by one part of it. Read as an empty list, a surface would gate on the rest and say nothing
     * about the half nobody could read.
     */
    public static List<Finding> accountOf(Db db, String module) {
        List<Finding> measures = db.ask(new Findings(module)).value();
        if (measures == null) {
            return null;
        }
        List<Finding> decision = db.ask(new DecisionFindings(module)).value();
        if (decision == null) {
            return null;
        }
        List<Finding> out = new ArrayList<>(measures.size() + decision.size());
        out.addAll(measures);
        out.addAll(decision);
        return List.copyOf(out);
    }

    /**
     * The findings a build could be warned about, which is the whole account.
     *
     * <p>Every finding in the account is about an obligation — the decision's rules and everything
     * the measures count — so every one of them is something a build may be warned about.
     *
     * <p>Beside {@link #accountOf} and not instead of it. The two are the same list today and say
     * different things: this is what a build may be warned about, and that is the account a report
     * writes. A finding the account comes to hold that is about nothing a row is owed for is left
     * out here, and what the account means does not change for it.
     */
    public static List<Finding> whatAWarningCouldBeAbout(Db db, String module) {
        return accountOf(db, module);
    }

    /**
     * What a build asked to be told, as warnings on the declarations they are about.
     *
     * <p>Only what a person can act on. A position the model draws no line through is named in the
     * report and is not a warning: 398 of them across the corpus this was measured on, and every one
     * of them says "no rule was written here", which is a fact about the model and not a mistake in
     * it. A row waiting for a {@code let} is not one either — waiting is the normal state of a model
     * being written.
     *
     * <p>A gap is reported only where the measurement was complete. An undecided one — a row whose
     * value could not be read — is a fact about the reading, and telling an author to write a row
     * they may already have written is worse than saying nothing.
     */
    public record Warnings(String name) implements Key<Boolean> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Boolean> compute(Db db) {
            Asked asked = askedOf(db);
            // What the build asked to be told, and nothing about how much was measured. A finding
            // is what a measure found, so a level that made none produces none and there is
            // nothing here to hold back (issue #955).
            if (!asked.warn()) {
                return Answer.of(true);
            }
            // What a warning here could be about, which is a projection of the account and not the
            // account. Asked for the whole of it, this build would settle what it is held to say
            // nothing about; read off part of it and called the account, the word would mean two
            // things in one compiler.
            List<Finding> found = whatAWarningCouldBeAbout(db, name);
            if (found == null) {
                return Answer.absent();
            }
            List<Report> reports = new ArrayList<>();
            // The sites a rule's conditions are resolved against, filed once per behavior: a
            // behavior's rules are as many warnings, and each is read against the same sites.
            Map<String, DecisionRuleReading.Places> places = new HashMap<>();
            for (Finding finding : found) {
                if (finding.isAdequacyGap()) {
                    reports.add(warning(db, name, finding, places));
                }
            }
            return Answer.of(true, reports);
        }

        /**
         * What a row at one point of a border shows, as a hint.
         *
         * <p>Asked of the role, and in the role's own vocabulary. A hint saying which side of the
         * line the value falls on would be keyed on the border being closed or open rather than on
         * the role — {@code n <= 100} is at its ON point on the line and {@code n < 100} is at its
         * OFF point there — so it would be a second reading of one finding, sitting under a sentence
         * that just named the role.
         *
         * <p>One place, because two questions raise these. A line owed at one reading of it and a
         * line owed once over all of them are the same technique's item, and what a row at the point
         * shows is the same thing to say about either.
         */
        private static void hintFor(PointRole role,
                                    souther.compiler.diag.Diagnostic.Builder built) {
            switch (role) {
                case ON -> built.hint(
                        new ExampleMessage.ARowJustInsideShowsTheBorderIsNotFurtherIn());
                case OFF -> built.hint(
                        new ExampleMessage.ARowJustOutsideShowsTheBorderIsNotFurtherOut());
                // Said only to a build held to reliable domain coverage, which is where the two
                // kinds part. In its own words: what a row well inside shows is not what a row a
                // step over shows, and the neighbour's hint would send an author to the wrong value.
                case IN -> built.hint(
                        new ExampleMessage.ARowWellInsideShowsTheBorderIsWhatDivides());
                case OUT -> built.hint(
                        new ExampleMessage.ARowWellOutsideShowsTheBorderIsWhatDivides());
            }
        }

        /**
         * One finding as the warning a build reads.
         *
         * <p>The message keys are written out per kind rather than derived from the code's name, so
         * that a scan for the keys this names finds them — a key built by concatenation is one nothing
         * can see is used. Which findings get here is {@link Finding#isAdequacyGap}'s answer and not
         * this method's.
         *
         * @param places the sites each behavior's rules are read against, filled as they are first
         *               asked for and shared by every warning this build makes
         */
        private static Report warning(Db db, String module, Finding finding,
                                      Map<String, DecisionRuleReading.Places> places) {
            About said = finding.about();
            souther.compiler.diag.Diagnostic.Builder built = pointedAt(placeOf(db, module, finding))
                    .say(switch (said) {
                        case About.ACaseNoRowExpects(var _, var missing) ->
                                new ExampleMessage.NoRowExpectsThatCase(
                                        missing.name(), finding.named());
                        case About.ACaseNoRowAppliesItTo(var input, var missing, var _) ->
                                new ExampleMessage.NoRowAppliesItToThatCase(missing.name(),
                                        // How a person is told which input, which is one-based and
                                        // is this sentence's to spell.
                                        String.valueOf(input.at() + 1), finding.named());
                        // The rule named without a place. Nothing here knows what to call a
                        // source, so a line and a column written into the sentence would be read
                        // against whichever file the reader has in mind. Where a fork of a body
                        // drew the line, the place is pointed at rather than said, and which
                        // construct it was is a phrase the catalog holds in every language.
                        //
                        // Which point of the border this is crosses that and does not replace it.
                        // How the rule is named follows from whether it has a place; which of the
                        // border's points went unmet is the measurement's own answer, and a
                        // sentence deciding one of them from the other would be reading a rule off
                        // a role.
                        // Which of the two rules this is, is the role's answer, exactly as the kind
                        // is: a point against the line and a point away from it are owed by
                        // different criteria and are told under different codes.
                        // A line owed once over every reading of it. The rule has a name — a
                        // declaration's clause always does — so there is one sentence and not two,
                        // and what the line is on is what the declaration wrote rather than the
                        // position some behavior met it at.
                        case About.APointOfADeclaredBorder(var owed) ->
                                owed.debt().role().againstTheLine()
                                        ? new ExampleMessage.NoRowIsAtThePointOfTheBorderARuleDrew(
                                                owed.debt().role().name(), owed.axis(),
                                                owed.against(), owed.debt().id().saidWithoutAPlace())
                                        : new ExampleMessage
                                                .NoRowIsAtThePointAwayFromTheBorderARuleDrew(
                                                owed.debt().role().name(), owed.axis(),
                                                owed.against(), owed.debt().id().saidWithoutAPlace());
                        // A body's line, owed once wherever it is read, so the sentence names no
                        // quantity: which of the four points, and which rule — by name where the
                        // author gave it one, and as what the rule is where they gave none and it
                        // is found by where it is written. Writing where the point is takes a
                        // quantity and a quantity is a reading's, so that is said under this, by
                        // the reading whose word it is.
                        // Asked of the rule the point is filed under and not of a handle for it.
                        // What the sentence says is what the author called the rule, or what the
                        // rule is where they called it nothing; how a reader is sent to it is the
                        // other question, and a rule reached at two calls has an answer per call.
                        // Both lines, and the behavior whose rows fail to tell them apart. Which
                        // rule drew the one that was written is where the sentence is pointed, and
                        // the line the rows leave standing beside it is no rule of anybody's — it
                        // is the form a report spells, and there is nothing else to call it.
                        case About.ALineTheRowsDoNotTellFromAnother untold ->
                                new ExampleMessage.NoRowTellsThatLineFromAnother(
                                        untold.line().border().label(),
                                        untold.allowed().label(), finding.named());
                        case About.ATiltOfADerivedValueNoRowShows tilt ->
                                new ExampleMessage.NoRowFixesTheWeightOfThatPosition(
                                        tilt.position().toString(), tilt.into().left(),
                                        finding.named());
                        case About.APointOfABorder(var point) ->
                                switch (point.point().line().provenance()) {
                            case RuleRef.Named named ->
                                    point.role().againstTheLine()
                                            ? new ExampleMessage.NoRowIsAtThePointOfTheLineARuleDrew(
                                                    point.role().name(), named.citedName())
                                            : new ExampleMessage
                                                    .NoRowIsAtThePointAwayFromTheLineARuleDrew(
                                                    point.role().name(), named.citedName());
                            case RuleRef.Written written ->
                                    point.role().againstTheLine()
                                            ? new ExampleMessage
                                                    .NoRowIsAtThePointOfTheLineAConstructDrew(
                                                    point.role().name(), whatItIs(written))
                                            : new ExampleMessage
                                                    .NoRowIsAtThePointAwayFromTheLineAConstructDrew(
                                                    point.role().name(), whatItIs(written));
                        };
                        case About.AnArmNoRowGoesThrough(var arm) ->
                                new ExampleMessage.NoRowGoesThroughThatArm(
                                        phraseFor(arm), arm.obligation().behavior());
                        case About.ARowAtAnArmAwaitsItsAnswer(var arm) ->
                                new ExampleMessage.ARowAtThatArmAwaitsItsAnswer(
                                        phraseFor(arm), arm.obligation().behavior());
                        // The row's own name where it wrote one, which is what says which row is
                        // meant from outside the file. An unnamed row is pointed at instead: the
                        // report is anchored where the row is written, and an ordinal is not words
                        // about a row.
                        case About.AnUnansweredRow(var rowRef, var _) ->
                                rowRef.identity() instanceof RowIdentity.Named named
                                        ? new ExampleMessage.TheNamedRowsAnswerIsOwed(
                                                named.name(), rowRef.behavior())
                                        : new ExampleMessage.TheRowsAnswerIsOwed(rowRef.behavior());
                        // The class and the position it is a class of, in the partition's own
                        // words — which are the words the report writes for the same finding.
                        case About.AClassNoRowIsIn(var missing) ->
                                new ExampleMessage.NoRowIsInThatClass(missing.name(),
                                        missing.axis().name(), finding.named());
                        // The behavior and nothing else. What tells one rule from another is the
                        // proposition an account keys on, written the one way round that makes a
                        // comparison and its denial one column — so a sentence spelling it would
                        // show an author a comparison they did not write. Which rule it is, is
                        // said underneath, one note per condition.
                        case About.ARuleNoRowTakes(var behavior, var _) ->
                                new ExampleMessage.NoRowTakesADecisionRule(behavior);
                        // The behavior, for the reason above: what the combination is of is held
                        // in the account's own terms, and an author reading a sentence spelling
                        // them would be shown decisions they did not write.
                        case About.ACombinationNoRowMakes(var combination) ->
                                new ExampleMessage.NoRowMakesACombinationOfDecisions(
                                        combination.behavior());
                        // The two classes, which is the whole of what one of these is. Said in the
                        // sentence rather than marked underneath: a class of a position is where a
                        // value falls and is not a construct a reader can be sent to.
                        case About.ACombinationOfTwoClassesNoRowIsIn(var combination) ->
                                new ExampleMessage.NoRowIsInThatCombinationOfClasses(
                                        twoClasses(combination), combination.behavior());
                        // The behavior, and the rewrite by what ReplacementAsWritten says tells it
                        // from the others: an arm's is pointed at the fork where there is one here
                        // to point at, and says the arm and the sibling it answered as in the
                        // phrases an arm is said in — and the definition that wrote the fork where
                        // there is not. One of the body answering one value says the row that came
                        // to that value, and is marked there below.
                        case About.ARewriteNoRowTellsApart(var behavior, var written,
                                var reportAt, var _, var _) -> switch (written) {
                            case ReplacementAsWritten.OfAnArm rewrite -> {
                                SourceConstruct construct = rewrite.replacement().fork().kind();
                                yield switch (reportAt) {
                                    case ReplacementReportAnchor.AtTheFork _ ->
                                            new ExampleMessage.NoRowTellsTheArmFromItsSibling(
                                                    phraseFor(construct, rewrite.arm()),
                                                    phraseFor(construct, rewrite.sibling()),
                                                    behavior);
                                    case ReplacementReportAnchor.AtTheBehavior _ ->
                                            new ExampleMessage
                                                    .NoRowTellsAnArmOutOfSightFromItsSibling(
                                                    phraseFor(construct, rewrite.arm()),
                                                    phraseFor(construct, rewrite.sibling()),
                                                    rewrite.writtenBy().saidIn(module),
                                                    toldApart(Replacements.toldApartBy(db, module,
                                                            behavior, rewrite)),
                                                    behavior);
                                    case ReplacementReportAnchor.AtTheWalk _ ->
                                            throw new IllegalStateException(
                                                    "a rewrite of an arm shown at a walk: "
                                                            + rewrite);
                                };
                            }
                            // The fold pointed at where it is written here, and the definition
                            // that wrote it where it is not; which of the two rewrites it is, is
                            // the sentence.
                            case ReplacementAsWritten.OfAWalk rewrite -> switch (reportAt) {
                                case ReplacementReportAnchor.AtTheWalk _ ->
                                        switch (rewrite.replacement().how()) {
                                            case STOPS_AFTER_ONE_STEP -> new ExampleMessage
                                                    .NoRowTellsTheFoldFromItsFirstStep(behavior);
                                            case STEPS_FROM_THE_SEED -> new ExampleMessage
                                                    .NoRowTellsTheFoldFromStepsOnTheSeed(behavior);
                                        };
                                case ReplacementReportAnchor.AtTheBehavior _ -> {
                                    String definition = rewrite.writtenBy().saidIn(module);
                                    Localizable construct = toldApart(Replacements.toldApartBy(db,
                                            module, behavior, rewrite));
                                    yield switch (rewrite.replacement().how()) {
                                        case STOPS_AFTER_ONE_STEP -> new ExampleMessage
                                                .NoRowTellsAFoldOutOfSightFromItsFirstStep(
                                                definition, construct, behavior);
                                        case STEPS_FROM_THE_SEED -> new ExampleMessage
                                                .NoRowTellsAFoldOutOfSightFromStepsOnTheSeed(
                                                definition, construct, behavior);
                                    };
                                }
                                case ReplacementReportAnchor.AtTheFork _ ->
                                        throw new IllegalStateException(
                                                "a rewrite of a walk shown at a fork: " + rewrite);
                            };
                            case ReplacementAsWritten.ByOneAnswer(var rewrite) ->
                                    new ExampleMessage.NoRowTellsTheBodyFromOneAnswer(
                                            rewrite.answeredBy().identity().shown(), behavior);
                        };
                        // Kinds no build is told about under any code. Listed rather than
                        // defaulted, so that one added later has to be answered here rather than
                        // arriving as a warning with no sentence.
                        case About.ACaseNothingWasSeenToProduce _,
                                About.APositionNoLineDivides _, About.APositionThisCouldNotRead _, About.ARuleWithoutALine _,
                                About.ARuleNothingClassified _, About.AStepThatMayStopARun _,
                                About.AStepWhoseStopIsNotShown _,
                                About.APositionWhoseRulesWereNotReached _,
                                About.APositionReadWiderThanItsRules _,
                                About.AQuestionNothingAnswered _ ->
                                throw new IllegalArgumentException(
                                        "no message for " + finding.kind());
                    });
            switch (said) {
                case About.ACaseNoRowExpects(var _, var missing) ->
                        built.hint(new ExampleMessage.WriteARowExpectingThatCase(missing.name()));
                // The row the two answer differently on: one composed, written as it would be
                // offered, or one the module writes, whose answer is what is left to write down —
                // marked where it is written, since a row written without a name is numbered
                // within its source and the number alone can be another source's row. And the
                // body answering one value marks the row that came to that value, for the same
                // reason.
                case About.ARewriteNoRowTellsApart(var _, var written, var _, var shownBy,
                        var _) -> {
                    if (written instanceof ReplacementAsWritten.ByOneAnswer(var rewrite)) {
                        label(built, whereItIsWritten(db, module, rewrite.answeredBy()),
                                new ExampleMessage.TheValueIsTheOneThisRowCameTo());
                    }
                    switch (shownBy) {
                        case ReplacementEvidence.ShownBy.AComposedRow(var inputs) ->
                                built.hint(new ExampleMessage.WriteARowAtThatInput(
                                        "(" + String.join(", ", inputs) + ")"));
                        case ReplacementEvidence.ShownBy.AWrittenRow(var row) ->
                                label(built, whereItIsWritten(db, module, row),
                                        new ExampleMessage.WriteDownTheAnswerOfThatRow(
                                                row.identity().shown()));
                    }
                }
                // The input the two lines part company at, where one was worked out. Said as a hint
                // rather than in the sentence: the sentence is about the two lines, and this is the
                // one row that settles which of them the model draws.
                // What the measurement saw, because a warning is written where nothing was offered:
                // a build is told what its rows do not show, and the rows a run would offer are
                // asked for separately and are not in hand here.
                case About.ALineTheRowsDoNotTellFromAnother untold -> {
                    String saw = untold.sawThemPartSaid();
                    if (saw != null) {
                        built.hint(new ExampleMessage.WriteARowAtThatInput(saw));
                    }
                }
                // The weight is fixed by the rows on the borders of the computation taken together,
                // so there is no one input to write: the sentence names the position and the value.
                case About.ATiltOfADerivedValueNoRowShows _ -> { }
                // The same hints, asked of the role. What a row at each point shows is a fact
                // about the point and not about which of the two questions raised it.
                case About.APointOfADeclaredBorder(var owed) ->
                        hintFor(owed.debt().role(), built);
                case About.APointOfABorder(var point) -> {
                    // Asked of the point, and in the point's own vocabulary. A hint saying which
                    // side of the line the value falls on would be keyed on the border being closed
                    // or open rather than on the role — `n <= 100` is at its ON point on the line
                    // and `n < 100` is at its OFF point there — so it would be a second reading of
                    // one finding, sitting under a sentence that just named the role.
                    hintFor(point.role(), built);
                    // Each reading of the line, in its own words. The sentence names no quantity
                    // — the line is owed once wherever it is read — so where a row can be written
                    // and what it has to do there is said here, one note per reading, in the
                    // order the sentences sort and never the order the walk took.
                    List<BorderObligationPointAssessment.ReadingSaid> readings =
                            point.readingsSaid(ToldApart.of(db, module));
                    for (BorderObligationPointAssessment.ReadingSaid read : readings.subList(0,
                            Math.min(readings.size(),
                                    BorderObligationPointAssessment.READINGS_SAID))) {
                        built.hint(new ExampleMessage.TheLineAsReadAt(read.at(), read.asked()));
                        // And the call of the helper each copy it was read at was made at, marked
                        // there: the line is one place for every call, and the call is what tells
                        // its readings apart.
                        for (ModelOccurrence copy : read.readAt()) {
                            if (copy.lineage() instanceof ExpansionLineage.Expansion made
                                    && made.at() instanceof ExpansionSite.Written(var wrote)) {
                                Citation call = Sites.placeIfKnown(db, wrote);
                                if (call != null) {
                                    label(built, call, new ExampleMessage.TheLineIsReadInThisCall(
                                            read.at(), made.expanded().saidIn(module)));
                                }
                            }
                        }
                    }
                    if (readings.size() > BorderObligationPointAssessment.READINGS_SAID) {
                        built.hint(new ExampleMessage.MoreReadingsOfTheLine(
                                readings.size() - BorderObligationPointAssessment.READINGS_SAID));
                    }
                    // Where the rule has a place rather than a name, the place is a second region
                    // and not words in the sentence: a renderer resolves what to call its file,
                    // and a body written out of sight says so off its own coordinate.
                    //
                    // Where the guard is in a file this compile has none of, there is nothing to
                    // point at and the label says where the code came from instead. It used to be
                    // dropped, on the grounds that a label naming no source would be read against
                    // the file the diagnostic is in; a label no longer takes its file from where it
                    // is shown, so what was left unsaid can be said.
                    // One marker, from the one handle a document would write of the several a rule
                    // reached at several calls offers — chosen where that choice is made rather
                    // than by whichever reading this happened to walk first.
                    if (PublicationOrders.handleFor(point.ruleCitations(),
                                    cited -> Sites.placeOf(db, cited)).orElse(null)
                            instanceof RuleCitation.Written written) {
                        switch (Sites.placeOf(db, written)) {
                            case souther.compiler.diag.Citation.Written w ->
                                    built.secondary(souther.compiler.diag.Region.point(w.at()),
                                            new ExampleMessage.TheConstructThatDrawsTheLine(
                                                    whatItIs(written.rule())));
                            case souther.compiler.diag.Citation.Reached r ->
                                    built.secondary(souther.compiler.diag.Region.point(r.at()),
                                            new ExampleMessage.TheConstructThatDrawsTheLine(
                                                    whatItIs(written.rule())));
                            // Nowhere this compilation can put a marker. Where the guard is written
                            // out of sight the label says so instead; where it is in a text the
                            // caller handed over there is no declaration to name and nothing to say,
                            // so there is no label. A marker over such a region is not an option:
                            // a place a reader is sent to names its source, and this one cannot.
                            case souther.compiler.diag.Citation.Elsewhere e ->
                                    built.secondaryOutOfSight(e.provenance(),
                                            new ExampleMessage.TheConstructThatDrawsTheLine(
                                                    whatItIs(written.rule())));
                            case souther.compiler.diag.Citation.Unplaced _ -> { }
                        }
                    }
                }
                case About.AnArmNoRowGoesThrough _ ->
                        built.hint(new ExampleMessage.EitherARowIsMissingOrNothingReachesIt());
                // One note per condition, which is what tells this rule from the rules beside it.
                // The sentence above says only which behavior, so a rule whose conditions were
                // dropped here would be a finding two of which a reader cannot act on.
                case About.ARuleNoRowTakes(var behavior, var ruled) -> {
                    DecisionRuleReading.Places sites = places.computeIfAbsent(behavior, _ -> {
                        Bodies.Elaborated checked = db.ask(new Bodies.Observable(module, WITH_ITS_ROWS)).value();
                        return DecisionRuleReading.Places.of(
                                checked == null ? CoverageSites.Plan.NONE : checked.plan(),
                                behavior);
                    });
                    // And the calls of the helpers the conditions are in, one mark per call. A
                    // helper called three times is one place in the source, and three conditions
                    // marked there alike are three a reader cannot tell apart; what tells them
                    // apart is the call, and a call is one place whatever number of the rule's
                    // conditions its copy holds.
                    //
                    // The copy a condition is seen at says which way the rule takes it there. Every
                    // other copy what the condition states was read off — the call whose fork
                    // worked out a value it compares, the calls the halves of a joined condition
                    // stand in — the rule goes through, and nothing more is said of it there.
                    Map<Citation, CallMarks> calls = new LinkedHashMap<>();
                    for (RuleStep each : ruled.steps()) {
                        // The condition's own marker once, where it is written, and the way the
                        // rule takes it at every call the way consulted it at.
                        said(db, built, DecisionRuleReading.of(each.shown(), sites));
                        Set<ModelOccurrence> seen = new HashSet<>();
                        for (ShownBy place : each.seen()) {
                            DecisionRuleReading read = DecisionRuleReading.of(place, sites);
                            place.copy().ifPresent(copy -> {
                                seen.add(copy);
                                calledAt(db, module, called -> takenAt(read, called),
                                        copy.lineage(), calls);
                            });
                        }
                        for (ModelOccurrence copy : each.said().copies()) {
                            if (!seen.contains(copy)) {
                                calledAt(db, module, ExampleMessage.TheRuleGoesThroughThisCall::new,
                                        copy.lineage(), calls);
                            }
                        }
                    }
                    // And, once, where a call's mark said less than its conditions do, that the
                    // report says the rest: which way each condition went in it, and every call it
                    // was reached through. Not where every mark said what its call was told — a
                    // reader told everything a mark can say is sent nowhere.
                    boolean saidLess = false;
                    for (Map.Entry<Citation, CallMarks> each : calls.entrySet()) {
                        saidLess |= each.getValue().markedAt(built, each.getKey());
                    }
                    if (saidLess) {
                        built.hint(new ExampleMessage.TheReportSaysWhatTheRuleTakesInEachCall());
                    }
                }
                // Which of the two this arm is, is already settled: a row is there. What is left is
                // the answer, so the hint says how it is written rather than what might be wrong.
                case About.ARowAtAnArmAwaitsItsAnswer _, About.AnUnansweredRow _ ->
                        built.hint(new ExampleMessage.ReplaceTheMarkWithWhatTheSystemAnswers());
                // Said as the row to write and not as the class to cover. A class is met by a
                // value falling in it, and what an author writes is the value — a hint naming the
                // class alone leaves them to work out which of the position's values is one.
                case About.AClassNoRowIsIn(var missing) ->
                        built.hint(new ExampleMessage.WriteARowWhoseValueThereIsInThatClass(
                                missing.axis().path(), missing.name()));
                // The message says all there is to say. Written out rather than defaulted, for the
                // reason the switch above gives.
                //
                // A combination is here and is owed more than it gets. What tells one from the
                // others of its behavior is the decisions it is of, and the sentence above names
                // only the behavior — so two of them read alike in a warning, the way a rule
                // without its conditions would. What the report prints beside each is the whole of
                // it for now; sending a reader to the construct each decision is written at wants
                // the reading that {@link DecisionRuleReading} makes from a rule, asked of a
                // condition instead.
                case About.ACombinationNoRowMakes _, About.ACombinationOfTwoClassesNoRowIsIn _,
                        About.ACaseNoRowAppliesItTo _, About.ACaseNothingWasSeenToProduce _,
                        About.APositionNoLineDivides _,
                        About.APositionThisCouldNotRead _, About.ARuleWithoutALine _,
                        About.ARuleNothingClassified _, About.AStepThatMayStopARun _,
                        About.AStepWhoseStopIsNotShown _,
                        About.APositionWhoseRulesWereNotReached _,
                        About.APositionReadWiderThanItsRules _,
                        About.AQuestionNothingAnswered _ -> { }
            }
            return Report.of(built.build());
        }

        /**
         * The two classes of a combination, in the words a report writes for a class of a position.
         *
         * <p>Both positions and both classes. A class id is unique within its axis and not across
         * two, and two positions of one behavior divide into classes that read alike — so a
         * sentence naming the classes alone is one two combinations answer to.
         *
         * <p>In a steady order, which is the order the positions are named in. What a combination
         * is of is a pair and not an order of them, so the words have to come from something other
         * than the set they are read out of.
         */
        private static String twoClasses(ObligationIdentity.OfAFallbackPairCell combination) {
            return combination.inOrder().stream()
                    .map(each -> "`" + each.classId() + "` at " + each.at())
                    .collect(java.util.stream.Collectors.joining(" with "));
        }

        /**
         * Where a reader is sent for a finding: the place, or where the code was reached from when
         * it is written out of sight.
         *
         * <p>Only where to put the caret. What the warning says about that place is the body's, said
         * off the coordinate it is built at — which carries the same provenance this reads, so the
         * two cannot come apart.
         */
        static souther.compiler.diag.Diagnostic.Builder pointedAt(Citation cited) {
            return switch (cited) {
                case Citation.Written written -> souther.compiler.diag.Diagnostic.at(written.at());
                case Citation.Unplaced unplaced ->
                        souther.compiler.diag.Diagnostic.at(unplaced.at());
                case Citation.Reached reached -> souther.compiler.diag.Diagnostic.at(reached.at());
                case Citation.UnplacedElsewhere out -> souther.compiler.diag.Diagnostic.at(out.at());
                // Nowhere to point, and which module wrote the code is known. Said as that rather
                // than as no place at all: the reading that moves a report to where a reader can be
                // sent needs the answer this finding already has, and would otherwise work it out
                // again from whichever module the report was filed under.
                case Citation.OutOfSight out ->
                        souther.compiler.diag.Diagnostic.atCodeWrittenOutOfSight(out.provenance());
            };
        }

        /**
         * What a sentence calls a rule that has no name, as a phrase the reader's language supplies.
         *
         * <p>One phrase per kind of such rule and not one over them, because a reader acts on the
         * kind: sent to a comparison they are sent to a line and owed a row either side of it, and
         * sent to a predicate they are sent to a set of values told from the rest. Which construct
         * stands around either is a fact about the body and not about the rule, so no phrase here is
         * a keyword.
         *
         * <p>Written out rather than built from the rule's own word, because these are catalog keys
         * and the catalog holds them in every language. No {@code default}, so a kind of written
         * rule added to the seal arrives here as a case with no phrase rather than as one quietly
         * answered with its neighbour's.
         *
         * <p>What reaches this is a rule that drew a line, which today is a comparison: the sentence
         * is about a line and a predicate draws none, so a border's rule is a comparison's
         * ({@link souther.compiler.partition.LineOrigin}). The predicate phrase is here because the
         * seal is total and not because a document writes one, and what holds the two words together
         * for a document that does is asked where such a document is written.
         */
        private static Localizable whatItIs(
                RuleRef.Written rule) {
            return switch (rule) {
                case RuleRef.Comparison _ ->
                        Localizable.of("construct.comparison");
                case RuleRef.Fork _ ->
                        Localizable.of("construct.fork");
                case RuleRef.Predicate _ ->
                        Localizable.of("construct.predicate");
            };
        }

        /**
         * What a sentence calls one arm, as a phrase the catalog holds in every language.
         *
         * <p>Chosen here and not where the arm was found. The measurement answers what the arm is —
         * a construct and a way through it — and what to call one is a question only a sentence with
         * a reader has; the report writes a short word for the same arm and this writes a phrase, and
         * neither is the other's to decide. Written off the name the pair already settles, so a
         * construct added to the language arrives here as a case with no phrase rather than as one
         * quietly answered with a neighbour's.
         */
        private static Localizable phraseFor(CoverageSites.Site arm) {
            return phraseFor(arm.construct(), arm.outcome());
        }

        /**
         * The same phrase for an outcome of a construct, where no site of it is in hand — the
         * sibling a rewrite names is often an arm nothing records a run through.
         */
        private static Localizable phraseFor(SourceConstruct construct, SourceOutcome outcome) {
            return switch (OutcomeName.of(construct, outcome)) {
                case THEN -> Localizable.of("arm.then");
                case ELSE -> Localizable.of("arm.else");
                case CONTINUED -> Localizable.of("arm.continued");
                case KEPT -> Localizable.of("arm.kept");
                case DROPPED -> Localizable.of("arm.dropped");
                case CONSTRUCTED -> Localizable.of("arm.constructed");
                case CASE -> Localizable.of("arm.case", casesOf(outcome));
                case DEPARTURE -> clauseOf(outcome)
                        .map(c -> Localizable.of("arm.departure.clause", c))
                        .orElseGet(() -> Localizable.of("arm.departure"));
                // Not an arm, so no warning is about one. Reaching this is the branch measure and
                // this sentence disagreeing about what it counts.
                case COMPARISON -> throw new IllegalStateException(
                        "no arm was unreached here: " + outcome + " of " + construct);
            };
        }

        /**
         * What tells a rewrite from one whose words read the same, as a phrase in the reader's
         * language; an empty one where its words already differ. The numbers are the measure's
         * ({@link ReplacementEvidence.ToldApartBy}) and the words for them are the message
         * file's, so the two languages say the same numbers in their own.
         */
        private static Localizable toldApart(Optional<ReplacementEvidence.ToldApartBy> by) {
            if (by.isEmpty()) {
                return Localizable.of("rewrite.apart.none");
            }
            ReplacementEvidence.ToldApartBy it = by.get();
            boolean lowered = it.lowered() != 0;
            String construct = String.valueOf(it.construct());
            String loweredNumber = String.valueOf(it.lowered());
            if (it.arms().isPresent()) {
                String part = String.valueOf(it.arms().get().part());
                String with = String.valueOf(it.arms().get().with());
                return lowered
                        ? Localizable.of("rewrite.apart.lowered.arms", construct, loweredNumber,
                                part, with)
                        : Localizable.of("rewrite.apart.arms", construct, part, with);
            }
            return lowered
                    ? Localizable.of("rewrite.apart.lowered", construct, loweredNumber)
                    : Localizable.of("rewrite.apart.construct", construct);
        }

        /**
         * One condition of a decision rule, said under the sentence about the rule.
         *
         * <p>Exhaustive with no {@code default}, so a shape added to the reading is one somebody
         * words rather than one that goes quiet — and a rule described by fewer conditions than it
         * turns on is a rule a reader cannot tell from the one beside it.
         *
         * <p>What each of them says is which construct and which way, and never the proposition an
         * account keys on: the author reads their own comparison at the place this points to.
         */
        private static void said(Db db, souther.compiler.diag.Diagnostic.Builder built,
                                 DecisionRuleReading read) {
            switch (read) {
                case DecisionRuleReading.AComparisonCameOut(var comparison, var _, var held) ->
                        label(built, comparison.at(), held
                                ? new ExampleMessage.TheRuleTakesThisConditionHolding()
                                : new ExampleMessage.TheRuleTakesThisConditionFailing());
                case DecisionRuleReading.AnApplicationAnswered(var application, var held) ->
                        label(built, application.writtenAt(), held
                                ? new ExampleMessage.TheRuleTakesThisConditionHolding()
                                : new ExampleMessage.TheRuleTakesThisConditionFailing());
                case DecisionRuleReading.AForkTookAnArm(var arm, var shownAt) ->
                        label(built, Sites.placeOf(db, shownAt),
                                new ExampleMessage.TheRuleGoesThroughThisArm(phraseFor(arm)));
                // Every shape with nothing to send a reader to, said as one note. What differs
                // between them is which part of this compiler fell short, which is not something
                // an author acts on — and a note is written for each so that the rule is never
                // described by fewer conditions than it turns on.
                case DecisionRuleReading.AConditionIsNotShown _,
                        DecisionRuleReading.AnOutcomeIsNotPlaced _,
                        DecisionRuleReading.AForkIsNotPlaced _ ->
                        built.hint(new ExampleMessage.OneConditionOfTheRuleIsNotShown());
            }
        }

        /**
         * What the calls {@code copy} was made through say of the rule, each filed under the call.
         *
         * <p>The call that made the copy says {@code innermost} of what was called, and every call
         * further out says the rule goes through it. Marked at the calls, because a condition's own
         * marker is at the helper — one place for every call of it — and what tells the copies
         * apart is the call each was made at.
         *
         * <p>A call nothing places is not marked: it was not written where this compilation can
         * show it, and the condition's own marker still is. Where each step was made is the one
         * answer a page sends a reader to as well ({@link Sites#whereMade}).
         *
         * @param calls what each call has been told so far, which every condition of the rule adds
         *              to and which is marked once all of them have
         */
        private static void calledAt(Db db, String module, Function<String, Supporting> innermost,
                                     ExpansionLineage copy, Map<Citation, CallMarks> calls) {
            boolean first = true;
            for (StepOfACopy step : StepOfACopy.of(copy).reversed()) {
                String called = Sites.calledIn(step, module);
                Answer<Citation> call = Sites.whereMade(db, step);
                if (call.present()) {
                    calls.computeIfAbsent(call.value(),
                                    _ -> new CallMarks(called, new ArrayList<>()))
                            .said().add(first ? innermost.apply(called)
                                    : new ExampleMessage.TheRuleGoesThroughThisCall(called));
                }
                first = false;
            }
        }

        /** Which way the rule takes {@code read} in a call of {@code called}, in the words a mark
         *  at that call says it in. */
        private static Supporting takenAt(DecisionRuleReading read, String called) {
            return switch (read) {
                case DecisionRuleReading.AComparisonCameOut(var _, var _, var held) -> held
                        ? new ExampleMessage.TheRuleTakesItHoldingInThisCall(called)
                        : new ExampleMessage.TheRuleTakesItFailingInThisCall(called);
                case DecisionRuleReading.AnApplicationAnswered(var _, var held) -> held
                        ? new ExampleMessage.TheRuleTakesItHoldingInThisCall(called)
                        : new ExampleMessage.TheRuleTakesItFailingInThisCall(called);
                case DecisionRuleReading.AForkTookAnArm(var arm, var _) ->
                        new ExampleMessage.TheRuleGoesThroughItsArmInThisCall(phraseFor(arm),
                                called);
                case DecisionRuleReading.AConditionIsNotShown _,
                        DecisionRuleReading.AnOutcomeIsNotPlaced _,
                        DecisionRuleReading.AForkIsNotPlaced _ ->
                        new ExampleMessage.TheRuleGoesThroughThisCall(called);
            };
        }

        /**
         * What one call is told by the conditions of a rule, and the one mark it is given.
         *
         * <p>One mark per call, because a call is one place. Where what it is told of the way the
         * rule takes its conditions says one thing, that is the mark — that the rule goes through
         * the call says less, and is true of every call it takes a condition in. Where the
         * conditions of its copy go different ways, a mark at the call cannot say which condition
         * went which way — the conditions are marked at the helper, alike for every call — so it
         * says only that the rule goes through the call, and that is what it says where nothing
         * more was told.
         *
         * @param called what was called
         * @param said   what each condition of the rule read off a copy made at it says
         */
        private record CallMarks(String called, List<Supporting> said) {

            /**
             * Marks the call, and answers whether the mark said less than the call was told: true
             * where its conditions went different ways and the mark says only that the rule goes
             * through it. Nothing was told is nothing left unsaid.
             */
            boolean markedAt(Diagnostic.Builder built, Citation call) {
                List<Supporting> taken = said.stream()
                        .filter(each -> !(each instanceof ExampleMessage.TheRuleGoesThroughThisCall))
                        .distinct().toList();
                label(built, call, (ExampleMessage & Supporting) (taken.size() == 1
                        ? taken.getFirst()
                        : new ExampleMessage.TheRuleGoesThroughThisCall(called)));
                return taken.size() > 1;
            }
        }

        /**
         * One condition of the rule, marked where the author wrote it.
         *
         * <p>A marker and not a sentence naming a place. Nothing here knows what to call a source,
         * so a line and a column written into the words would be read against whichever file the
         * reader has in mind — which is the same reason the construct that draws a line is marked
         * rather than said.
         *
         * <p>Where there is nowhere to put one, the note says the condition cannot be shown. A
         * marker over a region whose source this compilation does not hold is not an option: a
         * place a reader is sent to names its source, and that one cannot.
         */
        private static <M extends ExampleMessage & souther.compiler.diag.msg.Supporting> void label(
                souther.compiler.diag.Diagnostic.Builder built, Citation at, M said) {
            switch (at) {
                case Citation.Written w ->
                        built.secondary(souther.compiler.diag.Region.point(w.at()), said);
                case Citation.Reached r ->
                        built.secondary(souther.compiler.diag.Region.point(r.at()), said);
                case Citation.OutOfSight out ->
                        built.secondaryOutOfSight(out.provenance(), said);
                // Nowhere this compilation can put a marker and no source to name instead. Said as
                // a condition that cannot be shown, which is what it is: a place a reader is sent
                // to names its source, and neither of these has one.
                case Citation.Unplaced _, Citation.UnplacedElsewhere _ ->
                        built.hint(new ExampleMessage.OneConditionOfTheRuleIsNotShown());
            }
        }

        /**
         * Where {@code row} is written, asked of the rows {@code module}'s reading saw — which is
         * every row a finding about a rewrite can name, since each was read and ran.
         *
         * <p>Asked here, where a reader is about to be sent there, and not carried in the finding:
         * a finding holds what it is about, and where a row stands is the source's to say.
         *
         * @throws Sites.NothingPlacesIt where no row of the reading is {@code row}
         */
        private static Citation whereItIsWritten(Db db, String module, RowRef row) {
            Map<String, RowReading> readings = db.ask(new RowReadings(module)).value();
            RowReading reading = readings == null ? null : readings.get(row.behavior());
            if (reading != null) {
                for (RowOutcome each : reading.rowsSeen()) {
                    if (RowRef.of(each).equals(row)) {
                        return Citation.of(each.at());
                    }
                }
            }
            throw new Sites.NothingPlacesIt(row);
        }

        private static String casesOf(SourceOutcome outcome) {
            return outcome instanceof SourceOutcome.Matched matched ? matched.named() : "";
        }

        private static Optional<String> clauseOf(SourceOutcome outcome) {
            return outcome instanceof SourceOutcome.Failed(
                    SourceOutcome.FailedBy.Construction(var clause))
                    ? clause : Optional.empty();
        }

    }

    /**
     * The cases an input position has to be covered at: what it divides into, read through the names
     * it writes its values under.
     *
     * <p>A position typed as one data has one case, and covering it is not a question: any row at all
     * covers it, so reporting {@code 1/1} everywhere adds a number that is never anything else. What
     * is worth counting is a position that can be more than one thing — which a
     * {@code data DecisionN = Decision} is, since its values are the cases of {@code Decision} under a
     * name. Asked of the written type, that name is where the reading stops, and a position the
     * declaration divides two ways comes back as one the model divides no way.
     *
     * <p>The names come off by {@link TypeOps#base}, and what a row wrote at the position has the same
     * ones taken off it ({@link FixtureReader#caseUnder}) — the terminal and the layers of the one walk
     * that says how far a newtype reaches, so neither end decides for itself how far that is.
     *
     * <p>Both ends or neither. A denominator read through the names has no member in common with a
     * numerator answering with the outermost of them, so every row would land outside the set it is
     * counted in: {@code 1} of {@code 2} covered, and both of the two still owed a row.
     */
    private static Set<TypeSymbol> inputCoverableCases(Type t,
                                                       souther.compiler.check.NewtypeInners inners,
                                                       DeclarationKinds kinds,
                                                       SumCases sums) {
        return casesOfSum(TypeOps.base(t, inners), kinds, sums);
    }

    /**
     * The cases the output has to be covered at, which is not quite what a row's expected arm is held
     * against ({@link TypeOps#outputCases}).
     *
     * <p>Not {@link #inputCoverableCases}. The two were one function on the strength of running the
     * same way, and they are not the same question: an output written under a name is answered with
     * that name — the arm a row states, the arm a result is read as, and the set the two are held
     * against all say {@code DecisionN} — so counting its cases here would name arms no row may write.
     * What a name over a sum means at an output is a question of its own and is not answered here.
     *
     * <p>The arm check is wider than this on purpose: it uses the single name of a position that is
     * not a sum at all to catch a row that wrote the wrong one.
     */
    private static Set<TypeSymbol> outputCoverableCases(Type t, DeclarationKinds kinds,
                                                        SumCases sums) {
        return casesOfSum(t, kinds, sums);
    }

    /** What a sum divides into, and nothing for a type that is not one. The one thing the two
     *  measures above share; what tells them apart is which type each hands it. */
    private static Set<TypeSymbol> casesOfSum(Type t, DeclarationKinds kinds,
                                              SumCases sums) {
        return TypeOps.isSumType(t, kinds)
                ? new LinkedHashSet<>(AtomSpace.subjectAtoms(t, kinds, sums))
                : Set.of();
    }

    /**
     * @param excluded which of the cases declared at each position the rules refuse, which is what
     *                 decides the denominator here. Not the type's cases alone: a case the rules
     *                 refuse is one no row can be built at, and counting it holds the model short
     *                 for ever. Handed the answer and not the reading it was read off, so that a
     *                 behavior with no reading of its own has nothing to be handed in its place
     */
    static SignatureEvidence evidenceOf(String name, Sig sig,
                                        SumCases sums, DeclarationKinds kinds,
                                        souther.compiler.check.NewtypeInners inners,
                                        RowReading seen,
                                        InputPositions layout,
                                        InputCaseExclusions excluded,
                                        souther.compiler.core.Core body,
                                        souther.compiler.coverage.CoverageSites.Plan plan,
                                        souther.compiler.check.PathReachability.Answers.AsRun reachable) {
        List<RowOutcome> rows = seen.rowsSeen();
        // The cases the output type has, less the ones only an arm nothing reaches produces. A case
        // no reachable producer answers with is not a gap in the rows.
        Set<TypeSymbol> outputCases = outputCoverableCases(sig.outputType(), kinds, sums);
        Set<TypeSymbol> declaredOut = souther.compiler.partition.ProducedCases.of(
                body, plan, reachable.answers(), outputCases);
        Set<TypeSymbol> specified = new LinkedHashSet<>();
        Set<TypeSymbol> observed = new LinkedHashSet<>();
        Set<TypeSymbol> verified = new LinkedHashSet<>();
        List<UnreadCase> unreadableOut = new ArrayList<>();
        int answered = 0;

        List<Type> ins = sig.inputTypes();
        List<Set<TypeSymbol>> declaredIn = new ArrayList<>(ins.size());
        List<Set<TypeSymbol>> inSpecified = new ArrayList<>(ins.size());
        List<Set<TypeSymbol>> inExecuted = new ArrayList<>(ins.size());
        List<Set<TypeSymbol>> inVerified = new ArrayList<>(ins.size());
        List<Set<TypeSymbol>> inExcluded = new ArrayList<>(ins.size());
        List<List<InputCaseEvidence.Unread>> unreadableIn = new ArrayList<>(ins.size());
        for (int i = 0; i < ins.size(); i++) {
            Set<TypeSymbol> declared = inputCoverableCases(ins.get(i), inners, kinds, sums);
            declaredIn.add(declared);
            unreadableIn.add(new ArrayList<>());
            inSpecified.add(new LinkedHashSet<>());
            inExecuted.add(new LinkedHashSet<>());
            inVerified.add(new LinkedHashSet<>());
            inExcluded.add(excluded.at(i, declared));
        }

        // What the model declares is settled above and holds whether or not anybody measured; what
        // the rows made of it is below. A reading nobody made gets the first and says so about the
        // second, in each measure and not in the one above them.
        if (!seen.rowsWereRead()) {
            List<InputCaseEvidence> none = new ArrayList<>(ins.size());
            for (int i = 0; i < ins.size(); i++) {
                none.add(InputCaseEvidence.notAsked(i, declaredIn.get(i), inExcluded.get(i)));
            }
            OutputCaseEvidence out = OutputCaseEvidence.notAsked(declaredOut);
            return out.cases() instanceof Measure.NotApplicable<OutputCaseEvidence.Cases>
                    && none.stream().allMatch(in ->
                            in.cases() instanceof Measure.NotApplicable<InputCaseEvidence.Cases>)
                    ? SignatureEvidence.notASum(out, none, layout)
                    : SignatureEvidence.notAsked(out, none, layout);
        }

        // What stopped each row the reading went without, as it was written where the row stopped.
        // A case not read of such a row is not read because of that, and says so by carrying it.
        Map<RowRef, List<Incompleteness.Met>> stoppedBy = seen.stopsByRow();
        for (RowOutcome row : rows) {
            boolean held = row.disposition() == Disposition.HELD;
            RowRef rowRef = RowRef.of(row);
            switch (row.expectedCase()) {
                // Only a case of the output. A row naming a type the output does not have expects
                // none of its cases. A case of it nothing reachable produces is kept: the row does
                // expect it, and what the count is out of is the evidence's to apply.
                case RowOutcome.ExpectedCase.Names(TypeSymbol arm) -> {
                    if (outputCases.contains(arm)) {
                        specified.add(arm);
                    }
                }
                // Its answer is owed: it expects nothing, so no case waits on it.
                case RowOutcome.ExpectedCase.NoneAsserted _ -> { }
                // An expectation neither the text nor its value says a case of.
                case RowOutcome.ExpectedCase.Unread _ -> {
                    if (!declaredOut.isEmpty()) {
                        unreadableOut.addAll(whyNotRead(row, rowRef, stoppedBy.get(rowRef), false));
                    }
                }
            }
            if (row.answered()) {
                answered++;
            }
            if (row.observed()) {
                observed.add(row.resultArm());
                if (held) {
                    verified.add(row.resultArm());
                }
            }
            // How far the row's case got, decided once for the cases that were read and the ones
            // that were not: reading a case is what tells the two apart, and a second account of
            // how far a row got would be a second answer to where it counts.
            InputCaseEvidence.Reached reached = held ? InputCaseEvidence.Reached.VERIFIED
                    : row.stage().reached(Stage.INVOKED) ? InputCaseEvidence.Reached.EXECUTED
                    : row.valuesHandedOver()
                            ? InputCaseEvidence.Reached.SPECIFIED
                            : InputCaseEvidence.Reached.NOWHERE;
            for (int i = 0; i < ins.size(); i++) {
                if (declaredIn.get(i).isEmpty()) {
                    continue;   // not a sum: nothing to cover at this position
                }
                TypeSymbol written = i < row.inputCases().size() ? row.inputCases().get(i) : null;
                if (written == null) {
                    for (UnreadCase why : whyNotRead(row, rowRef, stoppedBy.get(rowRef), true)) {
                        unreadableIn.get(i).add(new InputCaseEvidence.Unread(why, reached));
                    }
                    continue;
                }
                if (reached.isIn(InputCaseEvidence.Reached.SPECIFIED)) {
                    inSpecified.get(i).add(written);
                }
                if (reached.isIn(InputCaseEvidence.Reached.EXECUTED)) {
                    inExecuted.get(i).add(written);
                }
                if (reached.isIn(InputCaseEvidence.Reached.VERIFIED)) {
                    inVerified.get(i).add(written);
                }
            }
        }

        // What the rows this was counted over went without. A source none of whose rows were seen
        // may hold the row that covers a case, so a count over what remains is a count over some of
        // them — and that is these measures' own business, not something the signature above them
        // holds on their behalf. A row that was seen and did not finish is not here: it arrives
        // through the case it could not be read, carrying what stopped it.
        Set<Weakening> unseen = new LinkedHashSet<>();
        for (Incompleteness.Met gap : seen.gaps()) {
            if (gap.fact().code().leftNoRowRead()) {
                unseen.add(new Weakening.ObservationIncomplete(gap));
            }
        }
        WeakeningSet observedWentWithout = WeakeningSet.ofAll(unseen);
        boolean anyRowWasSeen = !rows.isEmpty();
        OutputCaseEvidence output = OutputCaseEvidence.of(name, declaredOut,
                new OutputCaseEvidence.Cases(specified, observed, verified, unreadableOut,
                        answered), anyRowWasSeen, observedWentWithout);
        List<InputCaseEvidence> inputs = new ArrayList<>(ins.size());
        for (int i = 0; i < ins.size(); i++) {
            inputs.add(InputCaseEvidence.of(name, i, declaredIn.get(i), inExcluded.get(i),
                    new InputCaseEvidence.Cases(inSpecified.get(i), inExecuted.get(i),
                            inVerified.get(i), unreadableIn.get(i)), anyRowWasSeen,
                    observedWentWithout));
        }
        // Asked before the rows are, because it is not about them. A signature with no sum anywhere
        // in it has nothing for this measure to be about, and writing every row anybody could write
        // would not give it one — so it is inapplicable rather than unmeasured, and a build is not
        // told to go and do something about it.
        if (output.declared().isEmpty()
                && inputs.stream().allMatch(in -> in.declared().isEmpty())) {
            return SignatureEvidence.notASum(output, inputs, layout);
        }
        if (rows.isEmpty() && seen.complete()) {
            return SignatureEvidence.noRows(output, inputs, layout);
        }
        // And the signature is the union of its parts, with nothing of its own. What the rows went
        // without reaches it through every case measure that was counted over them, so holding it
        // here as well would be the one fact arriving twice.
        return SignatureEvidence.of(output, inputs, layout);
    }

    private Adequacy() {}

    /**
     * Why a case of this row was not read, from how far the row got and what is on record about it
     * ({@link UnreadCase} has the table).
     *
     * <p>Total over what a row can be. A row that never had its values handed over was stopped, with
     * the stop written where it stopped, or refused; one whose values were handed over wrote a case
     * nothing here reads. A row both of those can be at once — its text names no case and a stop
     * came after — is both, where the stop can still change which sets the case is in.
     *
     * @param stops             what stopped the row, null where nothing did
     * @param runDecidesMore    whether the sets the case would be in are settled by how the run went
     *                          after the fixtures, as an input's are (applied, held). The
     *                          expectation of the output is settled by the fixtures alone, so a
     *                          stop after them changes nothing about it
     */
    private static List<UnreadCase> whyNotRead(RowOutcome row, RowRef ref,
                                               List<Incompleteness.Met> stops,
                                               boolean runDecidesMore) {
        boolean stopped = stops != null;
        if (!row.valuesHandedOver()) {
            return List.of(stopped ? new UnreadCase.Stopped(ref, stops)
                    : new UnreadCase.Refused(ref));
        }
        return stopped && runDecidesMore
                ? List.of(new UnreadCase.NoCaseRead(ref), new UnreadCase.Stopped(ref, stops))
                : List.of(new UnreadCase.NoCaseRead(ref));
    }

    /**
     * Whether the row is waiting for its answer, so that what it went through is not evidence that
     * anything about the model was asserted there.
     *
     * <p>Asked of what the row was read as, which the outcome carries whatever became of it. Asked
     * of what the row states instead, a row whose values were too large to hand on would sort with
     * the rows that assert something: a statement carries an expectation only while it carries the
     * values, and dropping the values dropped the answer being owed with them.
     *
     * <p>Not asked of {@link RowOutcome#expectedArm()} being absent either. A row that names no
     * case has none of those, and it states an answer all the same.
     */
    static boolean awaitsItsAnswer(RowOutcome row) {
        return row.expectation() == ExpectationState.OWED;
    }

    /**
     * The arms {@code row} was seen at, which is none where nothing watched it.
     *
     * <p>What the two readers here are gathering is the arms some row of the module reached, so a
     * row with no account of its run adds nothing to it. Said by adding nothing rather than by
     * standing an empty run in for the missing one: a run that reached nowhere is a fact about a
     * row, and one nobody watched is the absence of any — and a value made to carry the second
     * would answer the first about every place it was asked.
     *
     * <p>That a row was left undecided is not lost by this: it is said where the row is reported,
     * of the row rather than of the arms.
     */
    static Set<ArmProbe> armsSeenIn(RowOutcome row, Optional<SiteNumbering> numbering) {
        return armsSeenIn(ObservedInputs.of(row, numbering).watched());
    }

    /** The same, of a run already read under the numbering — for a caller that reads more of
     *  the run than its arms, so that the run is put on the numbering's places once. */
    static Set<ArmProbe> armsSeenIn(Generator.Watched watched) {
        return switch (watched) {
            case Generator.Watched.Ran(var account) -> account.arms();
            case Generator.Watched.NoAccount _, Generator.Watched.NotRun _ -> Set.of();
        };
    }

    /** The walks a row's run entered, read the way its arms are — and none where the run's account
     *  was not read. */
    static Set<WalkProbe> walksSeenIn(RowOutcome row, Optional<SiteNumbering> numbering) {
        return switch (ObservedInputs.of(row, numbering).watched()) {
            case Generator.Watched.Ran(var account) -> account.walks();
            case Generator.Watched.NoAccount _, Generator.Watched.NotRun _ -> Set.of();
        };
    }

    /**
     * The walks some row's run entered and no row's run took a second element of, among the runs
     * that answered.
     *
     * <p>Only those: a run that answered went through every walk it entered to the end, and one
     * that stopped may have stopped inside one before its second element ({@link
     * WalkedNoFurther}). What this says of a walk over a list that is one list on every run is
     * that the list holds one element at most ({@link WalkRewrites.AtWalk#overAFixedList}); of any
     * other walk, nothing.
     */
    static WalkedNoFurther walkedNoFurtherIn(List<RowOutcome> rows,
                                             Optional<SiteNumbering> numbering) {
        List<AlignedObservation> answered = new ArrayList<>();
        for (RowOutcome row : rows) {
            if (row.answer() instanceof AnswerObservation.Answered
                    && ObservedInputs.of(row, numbering).watched()
                    instanceof Generator.Watched.Ran(var account)) {
                answered.add(account);
            }
        }
        return WalkedNoFurther.ofRunsThatAnswered(answered);
    }

    /**
     * What came of running {@code row}, as something that says which of the two nothings it is.
     *
     * <p>A row whose counting was never read, and a compile that records nothing of any row, both
     * leave an empty account — and neither of them is a row that went nowhere. Handed over as an
     * account, the difference is gone by the time anything acts on it, and a combination the row
     * may well fill reads as one it was shown not to.
     */
}
