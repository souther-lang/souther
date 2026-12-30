package souther.compiler.report;

import souther.compiler.check.PathReachability;
import souther.compiler.observe.ObservedValue;
import souther.compiler.coverage.ControlClaim;
import souther.compiler.coverage.ControlPlace;
import souther.compiler.publish.ReachProofWord;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.query.Answer;
import souther.compiler.query.ClaimAnnotations;
import souther.compiler.diag.QuotedFrom;
import souther.compiler.source.SourceId;

import souther.compiler.ast.Hir;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.check.CallPassage;
import souther.compiler.check.StopOrigin;
import souther.compiler.check.Carrier;
import souther.compiler.check.WholeRounding;
import souther.compiler.check.ComparisonClaim;
import souther.compiler.check.Extreme;
import souther.compiler.check.CoverageObligation;
import souther.compiler.check.PartId;
import souther.compiler.publish.InputUseWord;
import souther.compiler.types.ACallOfAnOperation;
import souther.compiler.types.AnApplicationOfAClosure;
import souther.compiler.types.ApplicationsReadOn;
import souther.compiler.types.CanonicalNameOrder;
import souther.compiler.types.ExpansionLineage;
import souther.compiler.types.ExpansionSite;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.ModelOccurrences;
import souther.compiler.types.StepOfACopy;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;
import souther.compiler.check.RuleCitation;
import souther.compiler.check.RuleKey;
import souther.compiler.check.RuleCitations;
import souther.compiler.check.RuleRef;
import souther.compiler.numeric.Towards;
import souther.compiler.partition.AuthoredLine;
import souther.compiler.partition.BorderObligationPoint;
import souther.compiler.partition.StopPastTheRepresentation;
import souther.compiler.partition.BorderQuantity;
import souther.compiler.meaning.Proposition;
import souther.compiler.partition.CaseOfAStatement;
import souther.compiler.partition.CasesTheRowsTook;
import souther.compiler.partition.LinearQuantity;
import souther.compiler.partition.AuthoredPlacement;
import souther.compiler.partition.BoundHeldIn;
import souther.compiler.partition.BoundaryLine;
import souther.compiler.partition.ChoicePattern;
import souther.compiler.partition.InteractionRequirements;
import souther.compiler.partition.ObligationIdentity;
import souther.compiler.partition.OrderedAffineBoundary;
import souther.compiler.partition.ThresholdOfADerivedValue;
import souther.compiler.partition.QuantityKey;
import souther.compiler.partition.Replacement;
import souther.compiler.partition.StandingAtAPoint;
import souther.compiler.partition.ClassOfAPosition;
import souther.compiler.partition.ClosureGap;
import souther.compiler.partition.ConditionReportAnchor;
import souther.compiler.reading.Condition;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.partition.CompositionCapacity;
import souther.compiler.partition.CompositionRepertoire;
import souther.compiler.partition.DecidedCondition;
import souther.compiler.partition.DecisionCondition;
import souther.compiler.meaning.CaseCount;
import souther.compiler.meaning.CaseExpansion;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.NumericallyConsistentWays;
import souther.compiler.meaning.WhyNotTaken;
import souther.compiler.meaning.WhyUnread;
import souther.compiler.meaning.WrittenLine;
import souther.compiler.partition.DecisionReading;
import souther.compiler.partition.NoInputTakesIt;
import souther.compiler.partition.DecisionRule;
import souther.compiler.partition.DomainPoint;
import souther.compiler.partition.LeftOutPoint;
import souther.compiler.partition.FarEnd;
import souther.compiler.partition.Generator;
import souther.compiler.partition.WhereARunStopped;
import souther.compiler.execute.RunStop;
import souther.compiler.partition.InputUse;
import souther.compiler.partition.Level;
import souther.compiler.partition.NotOwedReason;
import souther.compiler.partition.ConditionGap;
import souther.compiler.partition.RuleStep;
import souther.compiler.partition.SaidOnTheWay;
import souther.compiler.partition.DemandGap;
import souther.compiler.partition.ReachabilityGap;
import souther.compiler.partition.ShownBy;
import souther.compiler.partition.ReportedReason;
import souther.compiler.partition.ReportedShortfall;
import souther.compiler.partition.StringOfferShortfall;
import souther.compiler.partition.RoleAnswer;
import souther.compiler.partition.RuleEvidenceOrigin;
import souther.compiler.partition.UndividedPosition;
import souther.compiler.diag.Citation;
import souther.compiler.diag.Localizable;
import souther.compiler.diag.Messages;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.SourceRendering;
import souther.compiler.diag.msg.Message;
import souther.compiler.diag.msg.MessageOrder;
import souther.compiler.diag.msg.ReportMessage;

import java.math.BigInteger;
import souther.compiler.inputs.ABoundThatKeepsEveryRunGoing;
import souther.compiler.inputs.AConstructionStopNotShown;
import souther.compiler.inputs.AConstructionStopShown;
import souther.compiler.inputs.AStopNotShown;
import souther.compiler.inputs.AStopShown;
import souther.compiler.inputs.AuthoredOrder;
import souther.compiler.inputs.BlockReason;
import souther.compiler.inputs.ElementKey;
import souther.compiler.inputs.EveryRunStops;
import souther.compiler.inputs.WhatAConstructionAsks;
import souther.compiler.inputs.WhatIsShownOfAStop;
import souther.compiler.inputs.WhatKeepsEveryRunGoing;
import souther.compiler.inputs.CasesAtARule;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.ElementProjection;
import souther.compiler.inputs.ElementValue;
import souther.compiler.inputs.InputQuestion;
import souther.compiler.inputs.StandingQuestion;
import souther.compiler.inputs.RuleSite;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.NumericTerms;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.inputs.InputFact;
import souther.compiler.inputs.TraversalDirection;
import souther.compiler.meta.ModuleMetadata;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumberRegion;
import souther.compiler.check.CheckSurface;
import souther.compiler.observe.Disposition;
import souther.compiler.observe.Figure;
import souther.compiler.observe.Incompleteness;
import souther.compiler.observe.MeasureReason;
import souther.compiler.query.Bodies;
import souther.compiler.query.ConditionsStoppedAtAFigure;
import souther.compiler.query.FindingSubject;
import souther.compiler.query.HelperRows;
import souther.compiler.query.HelpersReadOnApplicationsAroundThem;
import souther.compiler.meaning.AHelperReadOnApplicationsAroundIt;
import souther.compiler.query.InputCaseEvidence;
import souther.compiler.query.TiltOfADerivedValue;
import souther.compiler.query.ToBeChangedFirst;
import souther.compiler.query.Measure;
import souther.compiler.query.Offering;
import souther.compiler.query.InputOfARowForALine;
import souther.compiler.query.Sites;
import souther.compiler.query.Measurement;
import souther.compiler.query.ModuleReading;
import souther.compiler.query.RuleRequirement;
import souther.compiler.query.RuleSearch;
import souther.compiler.query.RuleSettlement;
import souther.compiler.query.SearchOutcomes;
import souther.compiler.query.SettledAcross;
import souther.compiler.query.SettledAt;
import souther.compiler.query.WhatToDeclare;
import souther.compiler.query.WhereTheReadingsDiffer;
import souther.compiler.query.Weakening;
import souther.compiler.query.WeakeningSet;
import souther.compiler.observe.MeasurementStatus;
import souther.compiler.query.OutputCaseEvidence;
import souther.compiler.coverage.ArmReportAnchor;
import souther.compiler.coverage.CoverageSites;
import souther.compiler.coverage.DecidedBy;
import souther.compiler.coverage.SuppliedRules;
import souther.compiler.query.About;
import souther.compiler.query.CombinationCriterion;
import souther.compiler.query.DecisionEvidence;
import souther.compiler.query.Db;
import souther.compiler.query.InteractionEvidence;
import souther.compiler.query.ReplacementEvidence;
import souther.compiler.query.ReplacementAsWritten;
import souther.compiler.query.ReplacementReportAnchor;
import souther.compiler.query.Replacements;
import souther.compiler.query.DecisionRuleReading;
import souther.compiler.query.Adequacy;
import souther.compiler.query.AnotherLineTheRowsAllow;
import souther.compiler.query.ArmDisposition;
import souther.compiler.query.ArmExclusion;
import souther.compiler.partition.WhereNothingIsAnswered;
import souther.compiler.partition.WhichLine;
import souther.compiler.partition.WhyKept;
import souther.compiler.reading.PathAccess;
import souther.compiler.reading.UnjoinedMeeting;
import souther.compiler.query.ArmCoverage;
import souther.compiler.query.ArmObligation;
import souther.compiler.query.ArmSummary;
import souther.compiler.query.BorderAssessment;
import souther.compiler.query.BorderObligationPointAssessment;
import souther.compiler.query.ItemAssessment;
import souther.compiler.query.ObligationAssessment;
import souther.compiler.query.ObligationCoverage;
import souther.compiler.query.ObligationDisposition;
import souther.compiler.query.ObligationSummary;
import souther.compiler.query.ReadingReasons;
import souther.compiler.query.UnaskedReasons;
import souther.compiler.query.EstablishmentGap;
import souther.compiler.query.WritabilityKnowledge;
import souther.compiler.publish.CanonicalSelection;
import souther.compiler.publish.AdequacyOpeningWord;
import souther.compiler.publish.CanonicalArrangement;
import souther.compiler.publish.NoPlaceToWrite;
import souther.compiler.publish.NotMeasuredWord;
import souther.compiler.publish.PublicationOrders;
import souther.compiler.publish.PublicationOrders;
import souther.compiler.publish.PlaceProse;
import souther.compiler.publish.PublishedAt;
import souther.compiler.publish.PublishedIncompleteness;
import souther.compiler.observe.HelperRowOutcome;
import souther.compiler.observe.RowIdentity;
import souther.compiler.observe.RowOutcome;
import souther.compiler.observe.RowRef;
import souther.compiler.query.RowWitnesses;
import souther.compiler.publish.MeasureWord;
import souther.compiler.publish.PublishedSubject;
import souther.compiler.publish.PublishedOpening;
import souther.compiler.publish.DocumentArray;
import souther.compiler.publish.DocumentItem;
import souther.compiler.publish.DocumentPart;
import souther.compiler.publish.PublishedRuleHandle;
import souther.compiler.publish.PublishedSentence;
import souther.compiler.publish.RuleHandleProse;
import souther.compiler.publish.RuleHandleSurface;
import souther.compiler.publish.WeakeningVocabulary;
import souther.compiler.publish.WeakeningWord;
import souther.compiler.partition.ReadingGap;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.partition.UndividedPosition;
import souther.compiler.query.Compilation;
import souther.compiler.query.BehaviorEvidence;
import souther.compiler.query.PartitionEvidence;
import souther.compiler.query.RowDisposition;
import souther.compiler.query.RowObligation;
import souther.compiler.query.RowSummary;
import souther.compiler.semantics.CodePointClass;
import souther.compiler.text.DisplayColumns;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.WrittenOwner;

import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * How well a model's {@code example}s cover it, as something a person reads and a build reads.
 *
 * <p>This is the first version, and it answers only what needs no analysis: which behaviors there are,
 * which of them still have no {@code let}, how many rows each carries, and how many of those rows are
 * waiting rather than judging. The measures that need the model taken apart — which output cases the
 * rows witness, which equivalence classes and boundaries they reach, which branches they run — arrive
 * on top of these same observations.
 *
 * <p>{@code schemaVersion} is here from the first version because a build that reads this is written
 * against a shape, and a shape that changes without saying so breaks it silently. So is
 * {@code status}: an evaluation that could not read everything must not be read as one that found
 * nothing, and the difference is not visible in the numbers.
 *
 * <p>Nothing the request decides is carried. What a report marks as a gap is every obligation the
 * account derives ({@link souther.compiler.query.About.OfAnObligation}), and how much was measured
 * is not held either: what a measure came to is the measure's own answer, and a report that kept
 * the level beside the evidence could read a measure's silence as something other than what the
 * measure said (issue #955).
 */
public record AdequacyReport(int schemaVersion, String compilerVersion,
                             WeakeningSet weakenedBy, List<ModuleReport> modules) {

    /**
     * How far the whole measurement got, in the report's own word.
     *
     * <p>Derived and not held. A level with no measure of its own is complete exactly when nothing
     * beneath it went without anything, so a word kept beside the union would be a second thing to
     * keep true — which is what this report used to have at all three levels.
     */
    public MeasurementStatus status() {
        return ReportMeasurement.statusOf(weakenedBy);
    }

    /**
     * Where this report shows each rule any of it may send a reader to.
     *
     * <p>Read off what this report holds rather than kept beside it, so that a report narrowed to
     * one behavior shows the rules of that behavior and knows about no others. Kept at the top, a
     * narrowed report would go on holding places for pages it no longer has.
     *
     * <p>For the lines a reader is shown that belong to no one behavior — what keeps the whole
     * verdict open, which is folded over every module. What each of those names is a rule some
     * behavior of this report was measured on, so the union of what the pages hold is where it is.
     */
    private PublishedRuleHandle.WhereARuleIs rulePlaces() {
        Map<RuleCitation.Written, Citation> places = new LinkedHashMap<>();
        for (ModuleReport module : modules) {
            places.putAll(module.owedByDeclarations().rulePlaces());
            for (BehaviorReport behavior : module.behaviors()) {
                places.putAll(behavior.rulePlaces());
            }
        }
        return cited -> {
            Citation at = places.get(cited);
            if (at == null) {
                throw new IllegalStateException(
                        "this report was not assembled with the rule " + cited);
            }
            return at;
        };
    }

    public static final int SCHEMA_VERSION = 28;

    /**
     * Where the schema this writes documents ships.
     *
     * <p>Derived from the version rather than written beside it. Which schema describes what this
     * writer emits is the writer's own answer and there is one of it; spelled again wherever
     * something opens the file, raising the version is a hunt through however many spellings there
     * are, and the ones nothing checks go on opening the schema of the version before.
     *
     * <p>What is not derived is the schema's own account of which version it is — the number a
     * document must carry and the identifier a resolver keys on are the contract, and generating
     * them from this constant would leave the contract and the writer agreeing by construction and
     * checkable nowhere ({@code EverySchemaWordIsAccountedFor}).
     */
    public static final String SCHEMA_RESOURCE =
            "/souther/adequacy-schema-" + SCHEMA_VERSION + ".json";

    /**
     * Whether the rows meet what the account asks of them.
     *
     * <p>Apart from {@code status}, which says whether the measurement could be made at all. A
     * measurement that came back complete over a model with an arm nothing reaches is a measurement
     * that worked and a model that does not satisfy it, and one word cannot say both.
     */
    public enum AdequacyStatus {
        /** Every measure the verdict rests on came to an answer, and none of them found a gap. A
         *  model the account asks nothing of is here too: it was asked and had nothing to answer
         *  for. */
        SATISFIED,
        /** A measure found a gap a build refuses over. One is enough, whatever else could not be
         *  measured. */
        NOT_SATISFIED,
        /** A measure that could have found such a gap was not made, or could not be. */
        UNDETERMINED
    }

    /**
     * What a module's declarations are owed, with where this report shows the conditions on the way
     * to their lines.
     *
     * <p>The places are here, beside the account they are about, and not on the module. A module
     * says which of this compilation's sources it is written in, and these say where each condition
     * a sentence names is — including the ones another module wrote. Held side by side, the two
     * would be a value that answers "which file" twice, and the second answer would be about
     * whichever condition a reader happened to be looking at.
     *
     * @param owed what the declarations are owed, or null where the compile did not get far enough
     *             to be asked
     */
    public record DeclarationsShown(Adequacy.DeclaredBoundaries owed,
                                    ConditionsShown conditionPlaces,
                                    Map<RuleCitation.Written, Citation> rulePlaces,
                                    Map<RowRef, WhereARowIs.Shown> rowPlaces) {

        public DeclarationsShown {
            Objects.requireNonNull(conditionPlaces, "where the conditions are shown, or nowhere");
            rulePlaces = Map.copyOf(rulePlaces);
            rowPlaces = Map.copyOf(rowPlaces);
        }

        /** Where this report shows a row of the module that does not hold — see
         *  {@link WhereARowIs}. */
        public WhereARowIs rowPlace() {
            return WhereARowIs.in(rowPlaces);
        }

        /** Where this report shows the rules the declarations' own block names, raised where it
         *  was assembled with none, for the reason {@code BehaviorReport.rulePlace} gives. */
        public PublishedRuleHandle.WhereARuleIs rulePlace() {
            return cited -> {
                Citation at = rulePlaces.get(cited);
                if (at == null) {
                    throw new IllegalStateException("this report was not assembled with the rule "
                            + cited + " of the declarations");
                }
                return at;
            };
        }

        /** Nothing owed and nothing to point at, for a module nobody could ask. */
        public static final DeclarationsShown NONE =
                new DeclarationsShown(null, ConditionsShown.NONE, Map.of(), Map.of());
    }

    /**
     * Where this report shows a row that does not hold, worked out when it was assembled.
     *
     * <p>A measure names such a row by its identity and holds no place, for the reason any answer
     * of a measure holds none. So the place is looked up here, once per row the module has, and
     * from the whole compile rather than the part a narrowed report shows: the row covering an arm
     * of one behavior may be written for another. A row this report was not assembled with is two
     * of this compiler's answers disagreeing, and is raised rather than shown pointing nowhere.
     *
     * <p>Where it stopped comes with where it is written, for the same reason: the row's outcome is
     * not in reach of a report narrowed to another behavior, and a row named without it reads as a
     * wrong answer whatever stopped it.
     */
    @FunctionalInterface
    public interface WhereARowIs {

        /**
         * A row that does not hold, as a report shows it.
         *
         * @param at     where it is written
         * @param failed where it stopped
         */
        record Shown(Citation at, RowFailure failed) {

            public Shown {
                Objects.requireNonNull(at, "a row is shown somewhere");
                Objects.requireNonNull(failed, "a row that does not hold stopped somewhere");
            }

            /** {@code row}, which does not hold. */
            static Shown of(RowOutcome row) {
                return new Shown(Citation.of(row.at()), RowFailure.of(row.failurePhase()));
            }
        }

        /** How {@code row} is shown. */
        Shown of(RowRef row);

        /** Each row {@code shown} holds, and a refusal for any other. */
        static WhereARowIs in(Map<RowRef, Shown> shown) {
            return row -> {
                Shown it = shown.get(row);
                if (it == null) {
                    throw new IllegalStateException(
                            "this report was not assembled with the row " + row);
                }
                return it;
            };
        }
    }

    /** How each row of a module that does not hold is shown, read off the rows that came back. */
    private static Map<RowRef, WhereARowIs.Shown> rowPlaces(
            Map<String, Adequacy.RowReading> readings) {
        Map<RowRef, WhereARowIs.Shown> places = new LinkedHashMap<>();
        for (Adequacy.RowReading reading : readings.values()) {
            for (RowOutcome row : reading.rowsSeen()) {
                if (row.disposition() == Disposition.FAILED) {
                    places.put(RowRef.of(row), WhereARowIs.Shown.of(row));
                }
            }
        }
        return places;
    }

    /**
     * What one module's compile came to, as this report says it.
     *
     * @param apart              which lines of a comparison the points of the whole module say in
     *                           the same words. The module's and not a view's: a report narrowed
     *                           to some behaviors numbers the lines it shows as the whole does
     * @param owedByDeclarations what this module's declarations are owed and how far the reading it
     *                           was made from got. An account and not a list of debts: a module
     *                           whose lines nobody could read holds no debts anybody found, and read
     *                           as a list that is the same answer as a module whose declarations owe
     *                           nothing
     * @param helpers            the helpers rows are written about and how those rows ended. No
     *                           part of what the module is measured by: a helper is owed nothing
     */
    public record ModuleReport(String module, SourceId declaredIn,
                               List<BehaviorReport> behaviors,
                               List<ReportedFinding> declarations,
                               DeclarationsShown owedByDeclarations,
                               WhereTheReadingsDiffer apart,
                               List<HelperRows> helpers) {

        /**
         * What the module is short of that is not any behavior's.
         *
         * <p>A line an {@code invariant} drew is a fact about the type — whether a row standing at
         * the boundary of {@code UserId} is believed is a question about {@code UserId}, and the
         * behaviors carrying it say nothing about the length of a user id (issue #1062). Held in a
         * behavior's list, it had to be filed under whichever of them a walk reached first.
         *
         * <p>Here rather than left out of the report, so that a finding whose subject is not a
         * behavior cannot go missing between the measure and the page.
         */
        public ModuleReport {
            behaviors = List.copyOf(behaviors);
            declarations = List.copyOf(declarations);
            helpers = List.copyOf(helpers);
        }

        /** The debts themselves, for a reader walking them. Empty where nobody could be asked,
         *  which {@link #declarationsWeakenedBy()} is what says. */
        public List<Adequacy.DeclaredDebt> debts() {
            return owedByDeclarations.owed() == null
                    ? List.of() : owedByDeclarations.owed().owed();
        }

        /** The lines the declarations drew, each once, for a reader walking them. Empty where
         *  nobody could be asked, for the reason {@link #debts()} is. */
        public List<Adequacy.DeclaredLine> declaredLines() {
            return owedByDeclarations.owed() == null
                    ? List.of() : owedByDeclarations.owed().lines();
        }

        /** The points no row is owed at that are the declarations' fact, each once. Empty where
         *  nobody could be asked, for the reason {@link #debts()} is. */
        public List<Adequacy.DeclaredExclusion> declaredExclusions() {
            return owedByDeclarations.owed() == null
                    ? List.of() : owedByDeclarations.owed().excluded();
        }

        /**
         * Why the measures of this module could not read everything, as the reasons themselves.
         *
         * <p>Derived from what its behaviors went without, and not gathered beside it. These are the
         * lines a document prints under a behavior and the entries a build counts; the status above
         * them is the same union read another way, and the two were assembled separately — one from
         * the measures, one by walking the sources again. A list built the second way can hold a
         * reason no measure carried, which is a report saying something the measures beside it do
         * not (issue #996).
         *
         * <p>One entry per reason, which is what the account itself holds. A reason that counts
         * against every behavior is carried by every one of them and is one thing to tell an
         * author, and a module-wide failure found from each of three attached files is one failure
         * citing three places.
         *
         * <p><b>In order, and there is no way to have them out of it.</b> The account holds these
         * as facts and says nothing about which comes first, so a caller handed that set would be
         * publishing whatever it iterated in — and three surfaces publish these: this document,
         * the page a person reads, and the block a generator writes. Handing over the sequence
         * rather than the set is what makes the order one thing rather than three.
         *
         * <p>As the arrangement and not as the list inside it, so that a surface asks for the
         * order where it writes. What that costs is one call; what it buys is that the check over
         * a writer of a canonically ordered field asks of that writer, and can be held to a
         * control that asks the same thing of an array whose order is somebody else's.
         */
        public CanonicalArrangement<PublishedIncompleteness> incompleteness() {
            return PublishedIncompleteness.everyOne(weakenedBy().observationCauses());
        }

        /**
         * What this module went without: the union of its parts, and nothing of its own.
         *
         * <p>Its parts are its behaviors and what its declarations are owed. The second is a part
         * because a row owed to a declaration is answered once for the module and is short there: no
         * behavior carrying the type is short by it, so a module that read only its behaviors would
         * call itself measured in full over a debt nobody could measure.
         *
         * <p>Derived and not held. What a module could not read reaches it through the measures that
         * lost by it — a source none of whose rows were seen counts against each behavior whose
         * rows those were, and the reading of each of them says so. Read a second time from a list
         * of the module's own, this report was giving a raw fact its meaning as a weakening, which
         * is a measure's answer and not a renderer's (issue #953).
         */
        public WeakeningSet weakenedBy() {
            List<WeakeningSet> each = new ArrayList<>();
            for (BehaviorReport behavior : behaviors) {
                each.add(behavior.weakenedBy());
            }
            each.add(declarationsWeakenedBy());
            return WeakeningSet.unionOf(each);
        }

        /**
         * What the measurement of what this module's declarations are owed went without.
         *
         * <p>The other account of the same lines, and the module's own. A row owed to the
         * declaration that drew a line is answered once here, from every reading of it — so a
         * search that could not read a value at such a point leaves this short, and no behavior
         * carrying the type is short of anything by it. Counted under a behavior instead, an author
         * would be told their body was measured in part for a row nothing written for it is owed.
         *
         * <p>What found the lines is the behaviors' and is counted there: the two accounts rest on
         * one reading, and a reading that did not run out may have left either of them short of
         * entries.
         */
        public WeakeningSet declarationsWeakenedBy() {
            return owedByDeclarations.owed() == null
                    ? WeakeningSet.none() : owedByDeclarations.owed().weakening();
        }

        /** How far this module's measurement got. Derived, for the reason
         *  {@link AdequacyReport#status()} gives. */
        public MeasurementStatus status() {
            return ReportMeasurement.statusOf(weakenedBy());
        }
    }

    /**
     * One finding as this report shows it: what was found, and where it is shown.
     *
     * <p>The two are one thing here and two things upstream. A finding does not carry the caret a
     * report puts under it; where that belongs is worked out once, when this report is assembled,
     * by the rule {@link Adequacy#placeOf} owns and the warnings a build reads use as well.
     *
     * <p>Recombined here and not carried down as a second list beside the findings. Two collections
     * whose entries answer for each other is a correspondence somebody has to keep true, and a
     * report holding one finding and another's place would show a reader the wrong line with no
     * way to tell.
     */
    public record ReportedFinding(Adequacy.Finding finding, Citation at,
                                  InputOfARowForALine offered) {

        public ReportedFinding {
            java.util.Objects.requireNonNull(finding, "a reported finding is some finding");
            java.util.Objects.requireNonNull(at, "a reported finding is shown somewhere");
        }

        /** What it is about, for a reader that wants the fact and not the page. */
        public About about() {
            return finding.about();
        }
    }

    /**
     * What one behavior's compile came to, as this report says it.
     *
     * @param rowsOwed  every row written for this behavior and whether its answer is written.
     *                  Beside {@code evidence} and not in it: this is read off the text rather than
     *                  measured over a run, so it stands for a behavior whose rows nobody ran and
     *                  there is nothing it can have gone without
     * @param claimed   what the body declared cannot arrive, beside the measures rather than in
     *                  them. The two are joined where this report is written and nowhere else,
     *                  which is what keeps a claim from reaching a denominator
     * @param reported  what the measures found and nothing filled, each with where this report
     *                  shows it — which is what the lines under this behavior print and what a
     *                  build is warned about
     * @param armPlaces where each arm of this behavior is shown, for the lines that name one no
     *                  finding is about
     * @param conditionPlaces where each condition on the way to one of this behavior's lines is
     *                  shown. Beside the searches rather than in them: what a search holds is which
     *                  condition it could not compose against, and where a reader is sent for one
     *                  is asked here, once per condition the page may name
     * @param rulePlaces where each rule this behavior's page may send a reader to is shown. Keyed
     *                  by the handle and not by the question it asks: a rule written where a reader
     *                  can open it says only that its writing module places it, so every one of
     *                  them would be one key — what makes the question whole is the rule it is
     *                  about, which is what a handle is
     * @param ruleSettlements what the search came to about each rule no row took, with the places
     *                  that answer it, or empty where nothing asked it. Beside the findings rather
     *                  than among them: a finding is an obligation and a rule nothing could show a
     *                  row for is owed none, while a page or a document that showed only the
     *                  findings would say a rule count and put fewer lines under it than the count
     * @param reachShownWrong the proofs of this body's reading of reach a row went against. Of the
     *                  reading and of no measure: what each measure rested on it says itself, and
     *                  a proof a row took back that no measure rested on is still this compiler
     *                  having been wrong about the body
     * @param combinationReadings how a page tells a reader which combination of the body's
     *                  decisions a line is about, one list of conditions per way a run can make
     *                  it. For the combinations a line names and no others, for the reason a rule's
     *                  are
     * @param rowPlaces where each row of the module that does not hold is shown, for the lines that
     *                  name what only such rows cover. The module's and not this behavior's: a row
     *                  of another behavior can be what covers an arm of this one, and a report
     *                  narrowed to this one still names it
     * @param helpersCalledOnEachElement the helpers this behavior's comparisons are written in
     *                  that a function applied outside them calls on more than one element, each
     *                  with the calls and the helpers calling it
     *                  ({@link HelpersReadOnApplicationsAroundThem}): what a reading of a line
     *                  written in one of them names, beside what the other rules suggest there.
     *                  Asked of where the body's comparisons stand, and not of the cases of a
     *                  line, since a case of one candidate is made of nothing the function did
     * @param stoppedAtAFigure the conditions of the body read no further at a figure, and what to
     *                  declare as a behavior so that they are read
     * @param leftToBeChanged what the body was left unread for its author to change first; nothing
     *                  where it was measured
     */
    public record BehaviorReport(String name, BehaviorImplementation implementation,
                                 BehaviorEvidence evidence,
                                 RowSummary rowsOwed,
                                 ClaimAnnotations claimed,
                                 List<ReportedFinding> reported,
                                 Map<ArmReportAnchor, Citation> armPlaces,
                                 ConditionsShown conditionPlaces,
                                 Map<RuleCitation.Written, Citation> rulePlaces,
                                 Map<RuleSite, Citation> partPlaces,
                                 Map<DecisionReading.Ruled, List<ShownCondition>> ruleReadings,
                                 Map<DecisionRule, SettledAcross> ruleSettlements,
                                 PathReachability.Answers.Contradictions reachShownWrong,
                                 Map<ObligationIdentity.OfACombinationOfDecisions,
                                         List<List<ShownCondition>>> combinationReadings,
                                 List<UnobservedGroup> unobserved,
                                 Map<RowRef, WhereARowIs.Shown> rowPlaces,
                                 List<TiltOfADerivedValue> weights,
                                 Map<Replacement, Citation> rewritePlaces,
                                 Map<DecisionReading.Ruled, List<WhereARunStopped>> wayStops,
                                 Map<ValueName.Helper, HelpersReadOnApplicationsAroundThem.Told>
                                         helpersCalledOnEachElement,
                                 ConditionsStoppedAtAFigure.Stopped stoppedAtAFigure,
                                 ToBeChangedFirst.Left leftToBeChanged) {
        public BehaviorReport {
            Objects.requireNonNull(stoppedAtAFigure, "what stopped at a figure, if nothing");
            Objects.requireNonNull(leftToBeChanged, "what is left to be changed, if nothing");
            helpersCalledOnEachElement = Map.copyOf(helpersCalledOnEachElement);
            weights = List.copyOf(weights);
            wayStops = Map.copyOf(wayStops);
            rewritePlaces = Map.copyOf(rewritePlaces);
            Objects.requireNonNull(reachShownWrong,
                    "what the rows showed of the reading of reach, or that they showed nothing");
            reported = List.copyOf(reported);
            armPlaces = Map.copyOf(armPlaces);
            Objects.requireNonNull(conditionPlaces, "where the conditions are shown, or nowhere");
            rulePlaces = Map.copyOf(rulePlaces);
            partPlaces = Map.copyOf(partPlaces);
            ruleReadings = Map.copyOf(ruleReadings);
            ruleSettlements = Map.copyOf(ruleSettlements);
            combinationReadings = Map.copyOf(combinationReadings);
            unobserved = List.copyOf(unobserved);
            rowPlaces = Map.copyOf(rowPlaces);
        }

        /**
         * Each rewrite of this body that no row was shown to tell apart or that was left open, in
         * the words a page says it in.
         *
         * <p>One saying for both, so that a rewrite is said the same whichever of the two lines
         * it is on. Which rewrites read alike is the measure's own answer
         * ({@link ReplacementEvidence.Summary#toldApartBy}), the one a warning and a
         * generated row ask as well. Never left alike: two lines a reader cannot tell apart are
         * the defect that answer is here to stop, so a pair it did not part is raised.
         *
         * <p>The place of each is worked out when the report was assembled, by the question that
         * places a finding about one, so that a reader is sent to one place for a rewrite.
         *
         * <p>Held apart by what each line says, which is what the measure's answer was worked out
         * to part. A language that words two of them alike says two rewrites in the same words; it
         * does not make them one.
         */
        Map<Replacement, String> rewritesSaid(String module, SourceId declaredIn, Page page) {
            Map<Replacement, Message> said = new LinkedHashMap<>();
            for (ReplacementEvidence.Rewrite each : unsettledRewrites(evidence.replacement())) {
                Citation at = rewritePlaces.get(each.replacement());
                if (at == null) {
                    throw new IllegalStateException("this report was not assembled with the"
                            + " rewrite " + each.replacement() + " of `" + name + "`");
                }
                said.put(each.replacement(), new ReportMessage.Then(
                        rewriteSaid(each.written(), each.reportAt(),
                                at.said(page.rendering(), declaredIn), module, page),
                        RewriteVocabulary.apart(evidence.replacement().measured().made()
                                .orElseThrow().toldApartBy(each.replacement()))));
            }
            Set<Message> apart = new HashSet<>(said.values());
            if (apart.size() != said.size()) {
                throw new IllegalStateException("two rewrites of `" + name + "` are said alike: "
                        + apart);
            }
            Map<Replacement, String> out = new LinkedHashMap<>();
            said.forEach((rewrite, words) -> out.put(rewrite, page.say(words)));
            return out;
        }

        /** Where this report shows a row of the module that does not hold — see
         *  {@link WhereARowIs}. */
        public WhereARowIs rowPlace() {
            return WhereARowIs.in(rowPlaces);
        }

        /**
         * How this report tells a reader which rule a line is about, one note per condition.
         *
         * <p>Worked out when the report was assembled, for the reason {@link #placeOf} gives about
         * an arm: naming the arm a condition goes through takes the plan that numbered the places,
         * and a page is not where that is asked. A rule this report was not assembled with is one
         * nothing here can say anything about — which is two of this compiler's answers
         * disagreeing rather than a rule to describe by fewer conditions than it turns on.
         *
         * <p>Keyed by the rule and not by what is said about it. A rule owed a row and a rule
         * nothing could show one for are described the same way, and two keys would be one
         * description worked out twice.
         */
        public List<ShownCondition> readingsOf(DecisionReading.Ruled rule) {
            List<ShownCondition> read = ruleReadings.get(rule);
            if (read == null) {
                throw new IllegalStateException("this report was not assembled with a rule of `"
                        + name + "` that one of its lines is about");
            }
            return read;
        }

        /**
         * How this report tells a reader which combination of the body's decisions a line is
         * about: the conditions of each way a run can make it, the ways that read alike said once.
         *
         * <p>Worked out when the report was assembled, for the reason {@link #readingsOf} gives. A
         * combination this report was not assembled with is two of this compiler's answers
         * disagreeing, and a line with nothing under it is the line a reader could not tell from
         * the one beside it.
         */
        public List<List<ShownCondition>> waysOf(
                ObligationIdentity.OfACombinationOfDecisions combination) {
            List<List<ShownCondition>> read = combinationReadings.get(combination);
            if (read == null) {
                throw new IllegalStateException("this report was not assembled with a combination"
                        + " of `" + name + "`'s decisions that one of its lines is about");
            }
            return read;
        }

        /**
         * Where this report shows {@code arm}.
         *
         * <p>Worked out when the report was assembled, from the same question the warnings a build
         * reads ask. An arm carries which of the two places names it and not the place itself, so
         * an arm the report was not assembled with is one nothing here can show — which is two of
         * this compiler's answers disagreeing rather than a caret to leave empty.
         */
        public Citation placeOf(CoverageSites.ArmSite arm) {
            Citation at = armPlaces.get(arm.anchor());
            if (at == null) {
                throw new IllegalStateException("this report was not assembled with the arm "
                        + arm.anchor() + " of `" + name + "`");
            }
            return at;
        }

        /**
         * Where this report shows the rule {@code cited} sends a reader to.
         *
         * <p>Worked out when the report was assembled, for the reason {@link #placeOf} gives about
         * an arm. A handle this report was not assembled with is one nothing here can show — which
         * is two of this compiler's answers about what the page names disagreeing, and is raised
         * rather than left as a sentence pointing nowhere.
         */
        public PublishedRuleHandle.WhereARuleIs rulePlace() {
            return cited -> {
                Citation at = rulePlaces.get(cited);
                if (at == null) {
                    throw new IllegalStateException("this report was not assembled with the rule "
                            + cited + " of `" + name + "`");
                }
                return at;
            };
        }

        /** Where this report shows each part of a rule any of it points inside — see
         *  {@link WhereAPartIs}. */
        public WhereAPartIs partPlace() {
            return new WhereAPartIs() {
                @Override
                public Citation of(PartId<RuleRef.Invariant> part) {
                    return shown(RuleSite.at(part));
                }

                @Override
                public Citation of(SourceConstructOrigin origin) {
                    return shown(new RuleSite.AConstructTheAuthorWrote(origin));
                }

                private Citation shown(RuleSite site) {
                    Citation at = partPlaces.get(site);
                    if (at == null) {
                        throw new IllegalStateException("this report was not assembled with "
                                + site + " of `" + name + "`");
                    }
                    return at;
                }
            };
        }

        /** What was found about this behavior, without where any of it is shown. */
        public List<Adequacy.Finding> findings() {
            return reported.stream().map(ReportedFinding::finding).toList();
        }

        /** How far the reading of this behavior's rows got, and what it read. The counts a document
         *  prints are this measurement's value and are absent where it has none: a source nobody
         *  evaluated leaves no row to count, and printing {@code rows 0} for it says the author
         *  wrote none. */
        public Adequacy.RowReading reading() {
            return evidence.reading();
        }

        /** What the rows establish about the cases of its inputs and its output. */
        public Adequacy.SignatureEvidence signature() {
            return evidence.signature();
        }

        /** What they establish about the classes, and what this behavior is owed a row for at the
         *  lines its rules draw. */
        public PartitionEvidence partition() {
            return evidence.partition();
        }

        /** Every line its positions met, in every role — what a block that shows a border whole is
         *  written from. */
        public Measure<List<BorderAssessment>> boundaryReadings() {
            return evidence.boundaryReadings();
        }

        /**
         * What this behavior is owed a row for at the lines its own rules drew, each once however
         * many of its positions read it. Empty where the reading has none to show, for the reason
         * {@link #lines} is.
         */
        public List<BorderObligationPointAssessment> account() {
            return evidence.account() == null ? List.of()
                    : evidence.account().made().orElseGet(List::of);
        }

        /**
         * The same as the lines alone, empty where the reading has none to show.
         *
         * <p>The one place the absence of the measure itself is read, which is the compile not
         * having got far enough to be asked — the same absence the partition beside it answers with,
         * since the two arrive together ({@link BehaviorEvidence}).
         */
        public List<BorderAssessment> lines() {
            return boundaryReadings() == null ? List.of()
                    : boundaryReadings().made().orElseGet(List::of);
        }

        /**
         * The lines this behavior's own rules drew, which are the borders a report says it has.
         *
         * <p>A line a declaration drew is read at this behavior's positions and is still the
         * declaration's, and is counted under the declarations ({@link Adequacy.DeclaredLine}).
         * Counted here, a behavior that compares nothing has borders. Whose a line is is the line's
         * own answer ({@link AuthoredLine#obligationOwners}); whose a point of it is, owed or not, is
         * the point's ({@code LeftOutPoint}, {@code BorderObligationPointAssessment}).
         */
        public List<BorderAssessment> ownLines() {
            return lines().stream()
                    .filter(line -> line.origin().authoredLine().obligationOwners().isEmpty())
                    .toList();
        }


        /** What they establish about the arms of its body. */
        public Adequacy.BranchEvidence branch() {
            return evidence.branch();
        }

        /** What its measures count as met that only rows that do not hold cover. Derived, for the
         *  reason {@link #weakenedBy()} is. */
        public CoveredOnlyByRowsThatDoNotHold coveredOnlyByRowsThatDoNotHold() {
            return CoveredOnlyByRowsThatDoNotHold.of(this);
        }

        /**
         * The rows written for it that do not hold, in the order they were read.
         *
         * <p>Its own rows and no others. A row of another behavior can cover an arm of this one, and
         * that row is named where the arm is; what is listed here is what a reader of this
         * behavior's examples has failing.
         */
        public List<RowOutcome> rowsThatDoNotHold() {
            return reading().rowsSeen().stream()
                    .filter(row -> row.disposition() == Disposition.FAILED).toList();
        }

        /**
         * What this behavior's measures went without.
         *
         * <p>Derived and not held. It is the union of what its parts went without, which the
         * evidence answers; kept here as well it would be a second thing to keep true, and the
         * report is what used to work it out — over a list of parts written where the document is
         * assembled, which the reading was missing from (issue #996).
         */
        public WeakeningSet weakenedBy() {
            return evidence.weakening();
        }

        /** How far this behavior's measurement got. Derived, for the reason
         *  {@link AdequacyReport#status()} gives. */
        public MeasurementStatus status() {
            return ReportMeasurement.statusOf(weakenedBy());
        }

        /**
         * How many {@code example} rows name this behavior, where its rows were read.
         *
         * <p>Absent where they were not. A count of what came back is not a count of what was
         * written, and a reader shown {@code 0} beside a source nobody evaluated is told the author
         * wrote no row — which sends them to write one that may already be there.
         */
        public OptionalInt rowCount() {
            return reading().measured().made()
                    .map(seen -> OptionalInt.of(seen.rows().size()))
                    .orElseGet(OptionalInt::empty);
        }

        /** How many of those are recorded rather than evaluated. Absent for the reason
         *  {@link #rowCount()} is. */
        public OptionalInt pending() {
            return reading().measured().made()
                    .map(seen -> OptionalInt.of((int) seen.rows().stream()
                            .filter(r -> r.disposition()
                                    == Disposition.PENDING)
                            .count()))
                    .orElseGet(OptionalInt::empty);
        }

        /** The findings of one kind, in the order the measure produced them. */
        public List<Adequacy.Finding> of(Adequacy.Kind kind) {
            return findings().stream().filter(f -> f.kind() == kind).toList();
        }
    }

    /** Reads a finished compile. {@link Compilation#answerEverything()} must have been asked first;
     * otherwise there is nothing to read and every behavior looks unexampled. */
    public static AdequacyReport of(Compilation compilation) {
        return of(compilation, Map.of());
    }

    /**
     * The same, beside the rows a run is handing the same person.
     *
     * <p><b>Handed in rather than asked for.</b> What a run offers is settled by composing values,
     * running them and reducing what they answer between them, and a report that asked for it would
     * make every reader of a report pay for a generation nobody requested. So a caller that has
     * both gives this the one it made, and a report written on its own has none — which is not the
     * same as a run that offered nothing, and reads as the measurement's own answer either way.
     *
     * <p>What it changes is where a reader is sent. A line the rows do not tell from another is
     * answered by whichever offered row tells the two apart, and that need not be the row composed
     * for it — so the input this names is the offering's answer wherever there is one.
     *
     * @param offered what this run offers, one entry per module it was asked about
     */
    public static AdequacyReport of(Compilation compilation, Map<String, Offering> offered) {
        List<ModuleReport> modules = new ArrayList<>();
        WeakeningSet overall = WeakeningSet.none();
        for (String name : compilation.modules()) {
            // The assembly and not the state built on it. A report says what could and could not be
            // measured, so a module one of whose declarations did not come out is one it has
            // something to say about — left out, every measure of it would read as a measure nobody
            // asked for.
            CheckSurface module = compilation.db()
                    .ask(new souther.compiler.query.Shapes.CheckSurface(name)).value();
            if (module == null) {
                continue;   // a module that did not get far enough to have behaviors
            }
            ModuleReport report = moduleReport(compilation, name, module, offered.get(name));
            modules.add(report);
            overall = overall.union(report.weakenedBy());
        }
        return new AdequacyReport(SCHEMA_VERSION, ModuleMetadata.compilerVersion(),
                overall, List.copyOf(modules));
    }

    /**
     * The helpers {@code behavior}'s lines are written in that a function applied outside them
     * calls on more than one element, by helper; nothing where its lines were not read.
     */
    private static Map<ValueName.Helper, HelpersReadOnApplicationsAroundThem.Told>
            helpersCalledOnEachElement(Compilation compilation, String name, String behavior) {
        List<HelpersReadOnApplicationsAroundThem.Told> told = compilation.db()
                .ask(new HelpersReadOnApplicationsAroundThem(name, behavior)).value();
        Map<ValueName.Helper, HelpersReadOnApplicationsAroundThem.Told> out =
                new LinkedHashMap<>();
        if (told != null) {
            told.forEach(each -> out.put(each.named().helper(), each));
        }
        return out;
    }

    /** What of {@code behavior} stopped at a figure; nothing where its body was not read. */
    private static ConditionsStoppedAtAFigure.Stopped stoppedAtAFigure(Compilation compilation,
                                                                       String name,
                                                                       String behavior) {
        ConditionsStoppedAtAFigure.Stopped stopped = compilation.db()
                .ask(new ConditionsStoppedAtAFigure(name, behavior)).value();
        return stopped == null ? ConditionsStoppedAtAFigure.Stopped.NOTHING : stopped;
    }

    /** What to declare, one sentence after another. */
    private static String suggestedSaid(WhatToDeclare declare, Page page) {
        StringBuilder out = new StringBuilder();
        for (WhatToDeclare.HelperToDeclare each : declare.helpers()) {
            out.append(page.say(new ReportMessage.DeclaredAsABehaviorItIsOneAnswer(
                    each.helper().name(), each.conditions(), each.calls(),
                    each.calledInside().isEmpty() ? new ReportMessage.Nothing()
                            : new ReportMessage.TheCallIsWrittenInsideHelpers(listed(page,
                                    each.calledInside().stream()
                                            .map(helper -> "`" + helper.name() + "`")
                                            .toList())))));
        }
        if (declare.inABehavior() > 0) {
            out.append(page.say(new ReportMessage.WrittenInABehaviorItIsReadOnce(
                    declare.inABehavior())));
        }
        return out.toString();
    }

    /** What of a behavior stopped at a figure, as the document writes it; absent where nothing
     *  did. */
    private static void stoppedAtAFigure(ObjectNode behavior,
                                         ConditionsStoppedAtAFigure.Stopped stopped) {
        if (stopped.conditions() == 0) {
            return;
        }
        ObjectNode out = behavior.putObject("conditionsStoppedAtAFigure");
        out.put("conditions", stopped.conditions());
        figuresMet(out, stopped.figures());
        whatToDeclare(out, stopped.declare());
    }

    /** What is left for the author to change before the behavior is measured, as the document
     *  writes it; absent where the behavior is measured. */
    private static void leftToBeChanged(ObjectNode behavior, ToBeChangedFirst.Left left) {
        if (left.figure().isEmpty()) {
            return;
        }
        ObjectNode out = behavior.putObject("toBeChangedFirst");
        figuresMet(out, List.of(left.figure().get()));
        out.put("conditions", left.choices().conditions());
        whatToDeclare(out, left.choices());
        ArrayNode applied = out.putArray("helpersAppliedToEachElement");
        for (HelpersReadOnApplicationsAroundThem.Told each : left.helpers()) {
            ObjectNode one = applied.addObject();
            one.put("helper", each.named().helper().toString());
            one.put("applicationsAtMost", each.applicationsAtMost());
            ArrayNode inside = one.putArray("calledInside");
            each.calledInside().forEach(caller -> inside.add(caller.toString()));
        }
    }

    /** What is left for the author to change before the behavior is measured, one sentence after
     *  another. */
    private static String leftSaid(ToBeChangedFirst.Left left, Page page) {
        StringBuilder out = new StringBuilder(suggestedSaid(left.choices(), page));
        for (HelpersReadOnApplicationsAroundThem.Told each : left.helpers()) {
            out.append(page.say(new ReportMessage.DeclaredAsABehaviorItReadsItsComparisonsOnce(
                    each.named().helper().name(), each.applicationsAtMost(),
                    each.calledInside().isEmpty() ? new ReportMessage.Nothing()
                            : new ReportMessage.TheCallIsWrittenInsideHelpers(listed(page,
                                    each.calledInside().stream()
                                            .map(helper -> "`" + helper.name() + "`")
                                            .toList())))));
        }
        return out.toString();
    }

    /** The helpers to declare and the conditions to write in a behavior. */
    private static void whatToDeclare(ObjectNode out, WhatToDeclare declare) {
        ArrayNode helpers = out.putArray("helpersToDeclare");
        for (WhatToDeclare.HelperToDeclare each : declare.helpers()) {
            ObjectNode one = helpers.addObject();
            one.put("helper", each.helper().toString());
            one.put("conditions", each.conditions());
            one.put("calls", each.calls());
            ArrayNode inside = one.putArray("calledInside");
            each.calledInside().forEach(caller -> inside.add(caller.toString()));
        }
        out.put("conditionsToWriteInABehavior", declare.inABehavior());
    }

    /**
     * The helper a comparison is written in that a function applied outside it calls on each
     * element, as a reading of the comparison tells of it beside what the other rules suggest at
     * that reading.
     *
     * @param named           the helper, with each copy the reading was read at and the call around
     *                        it
     * @param calledInside    the helpers that call the helper, out to a behavior, which a call of
     *                        it moves out of
     * @param leftReadAgainBy the helpers the other rules suggest at the reading that, declared as
     *                        a behavior, leave the comparison read again on each of those
     *                        applications ({@link AHelperReadOnApplicationsAroundIt#leftReadAgainBy})
     */
    private record OnEachElement(AHelperReadOnApplicationsAroundIt named,
                                 List<ValueName.Helper> calledInside,
                                 List<ValueName.Helper> leftReadAgainBy) {

        OnEachElement {
            Objects.requireNonNull(named, "some helper");
            calledInside = List.copyOf(calledInside);
            leftReadAgainBy = List.copyOf(leftReadAgainBy);
        }
    }

    /**
     * What a reading of the comparison read at {@code readAt} tells of the helper it is written in
     * that a function applied outside it calls on each element, beside {@code suggested}, the
     * helpers the other rules suggest at the same reading; empty where {@code helpers} says
     * nothing of the helper, or where it is among {@code suggested}, which says it already.
     *
     * <p>The one place a reading's suggestions are put beside each other, so that every place a
     * reading is told of says the same of them.
     */
    private static Optional<OnEachElement> calledOnEachElement(
            Map<ValueName.Helper, HelpersReadOnApplicationsAroundThem.Told> helpers,
            List<ModelOccurrence> readAt, List<ValueName.Helper> suggested) {
        Set<Optional<ValueName.Helper>> writers = new LinkedHashSet<>();
        readAt.forEach(copy -> writers.add(AHelperReadOnApplicationsAroundIt.writtenIn(copy)));
        if (writers.size() != 1) {
            return Optional.empty();
        }
        Optional<HelpersReadOnApplicationsAroundThem.Told> told = writers.iterator().next()
                .filter(helper -> !suggested.contains(helper))
                .map(helpers::get);
        // Of the copies this reading was read at alone: a call around another copy of the helper
        // is nothing this reading was read on.
        return told.flatMap(each -> each.named().restrictedTo(readAt)
                .map(here -> new OnEachElement(here, each.calledInside(),
                        here.leftReadAgainBy(suggested))));
    }

    /** The helpers the rules of a case not worked out suggest at one reading of it: those its
     *  choices multiply the readings of, and the one holding every choice. */
    private static List<ValueName.Helper> suggestedAt(CaseExpansion.CameTo answer,
                                                      List<ModelOccurrence> readAt) {
        List<ValueName.Helper> out = new ArrayList<>();
        if (answer.attributed() instanceof CaseExpansion.Attributed made) {
            made.multiplied().forEach(each -> out.add(each.helper()));
        }
        answer.helperHoldingEveryChoice(readAt).ifPresent(declared -> out.add(declared.helper()));
        return out;
    }

    private static ModuleReport moduleReport(Compilation compilation, String name,
                                             CheckSurface module, Offering offered) {
        // The same reading every measure beside them reads, asked for rather than made again. Two
        // evaluations of one model can disagree — a row that ran out of time under the instrumented
        // one and held under the other — and a report whose counts came from one while its coverage
        // came from the other would say a case is verified and its arm unreached in the same breath.
        // The findings `--strict` exits on come from these same rows, so the exit code and what is
        // printed agree. This walked the sources itself and built the second of those two readings
        // (issue #996).
        //
        // Held to answering, unlike the measures below. A module got this far because its shapes
        // are prepared, which is the one thing the reading needs to answer for every behavior of
        // it — so an absence here is this report and that query disagreeing about what a module is,
        // and there is no reading of it that is not a guess.
        Map<String, Adequacy.RowReading> readings = Objects.requireNonNull(
                compilation.db().ask(new Adequacy.RowReadings(name)).value(),
                () -> "the rows of `" + name + "` were not read for or against");
        // Where the rows that do not hold are written, which every behavior's page and the
        // declarations' block may name, whichever behavior a row is written for.
        Map<RowRef, WhereARowIs.Shown> rowPlaces = rowPlaces(readings);
        // What the rows themselves owe, which is the same account the findings are the unmet group
        // of. Held to answering for the reason the reading above is: it is read off the shapes,
        // which a module got this far by having, so an absence is this report and that query
        // disagreeing about what a module is.
        Map<String, RowSummary> rowsOwed = Objects.requireNonNull(
                compilation.db().ask(new Adequacy.RowObligations(name)).value(),
                () -> "what the rows of `" + name + "` owe was not read");
        Map<String, Adequacy.SignatureEvidence> signatures =
                compilation.db().ask(new Adequacy.Witnesses(name)).value();
        Map<String, PartitionEvidence> partitions =
                compilation.db().ask(new Adequacy.Coverage(name)).value();
        Map<String, Measure<List<BorderAssessment>>> lines =
                compilation.db().ask(new Adequacy.BoundaryReadings(name,
                        Adequacy.linesAskedOf(compilation.db()))).value();
        // What each behavior is owed at those lines, once per point: the behaviors' projection of
        // the module's one relation, which the findings and the verdict read as well.
        Map<String, Measure<List<BorderObligationPointAssessment>>> accounts =
                compilation.db().ask(new Adequacy.BodyBorders(name)).value();
        Map<String, Adequacy.BranchEvidence> branches =
                compilation.db().ask(new Adequacy.BranchCoverage(name)).value();
        // What each body's reading of reach came to once the rows ran, which every measure above
        // read; here for the proofs the rows took back, which belong to none of them.
        Map<String, PathReachability.Answers.AsRun> arrived =
                compilation.db().ask(new Adequacy.Arrived(name)).value();
        // The rules of each body's decision and which of them the rows took, beside the arms and
        // never among them. Asked once for the module, the way the arms are: read per behavior,
        // what a page costs would grow with its behaviors reading one another's bodies.
        Map<String, DecisionEvidence> decisions =
                compilation.db().ask(new Adequacy.Decides(name)).value();
        // And the combinations of those decisions, asked the same way and for the same reason.
        Map<String, InteractionEvidence> meetings =
                compilation.db().ask(new Adequacy.Interacts(name)).value();
        // And whether the rows tell the rewrites of each body apart, asked the same way.
        Map<String, ReplacementEvidence> rewrites =
                compilation.db().ask(new Replacements.Measured(name)).value();
        // What each body declared, read where it was judged. Beside the measures and never inside
        // one: this report is where the two are put together.
        Map<String, ClaimAnnotations> claims =
                compilation.db().ask(new Bodies.Claimed(name)).value();
        // The lines this report prints and the warnings a build is given are the same list, asked for
        // once here. A second reading of the evidence would be a second statement of what a gap is.
        List<Adequacy.Finding> findings =
                Adequacy.accountOf(compilation.db(), name);
        List<BehaviorReport> behaviors = new ArrayList<>();
        for (Hir.BehaviorDef behavior : module.behaviors()) {
            // Asked of the answer, and not chosen between its states from what the answer did not
            // say. `NOT_ASKED` and `NONE` are both things the reading says — a build that reads no
            // rows, and a reading that finished and found none — so picking one from an absent key
            // is a reader deciding what the producer answered (issue #996).
            Adequacy.RowReading reading =
                    Adequacy.RowReadings.readingFor(readings, behavior.name());
            Adequacy.SignatureEvidence signature =
                    signatures == null ? null : signatures.get(behavior.name());
            // Null where the coverage did not answer at all, which is the compile not having got
            // that far and is not this behavior having nothing to cover. Read and never worked out:
            // a coverage that answered answers for every behavior of the module, so what a key is
            // for is what the measure said about it — this used to reach `NONE` for a composition
            // by asking the declarations again, which is a reader settling what a measure means.
            PartitionEvidence partition = partitions == null ? null
                    : partitions.get(behavior.name());
            // Null where the compile did not get far enough to be asked, which is not a measure that
            // came back with nothing. Every measure that did run says why it has no number.
            Adequacy.BranchEvidence branch =
                    branches == null ? null : branches.get(behavior.name());
            // The lines this behavior's positions met, held beside the account made from them: what
            // a block shows of a border is its four points, and whose debt each of them is is a
            // different question.
            Measure<List<BorderAssessment>> read =
                    lines == null ? null : lines.get(behavior.name());
            // Read once and used twice: what this page shows, and the rules it may send a reader
            // to. Asked of the module's whole list a second time, what it costs to assemble a
            // module would grow with its behaviors times its findings, and every one of them is
            // about some other behavior.
            List<ReportedFinding> reported = ofBehavior(compilation, name, findings,
                    behavior.name(), offered);
            // What the search of the rules no row took came to. Asked where the account asks it
            // and under the same guard, so a page costs a module nothing the findings did not
            // already pay for.
            Map<DecisionRule, SettledAcross> requirements = ruleSettlements(compilation, name,
                    behavior.name(),
                    decisions == null ? null : decisions.get(behavior.name()));
            // The measures this behavior was made of, held as one value before the page is: what
            // the page may send a reader to is asked of it, and a whole that answers for its parts
            // is the one thing that has to be in reach for that question to be asked at all.
            BehaviorEvidence evidence = new BehaviorEvidence(reading, signature, partition, read,
                    accounts == null ? null : accounts.get(behavior.name()), branch,
                    decisions == null ? null : decisions.get(behavior.name()),
                    meetings == null ? null : meetings.get(behavior.name()),
                    rewrites == null ? null : rewrites.get(behavior.name()));
            List<UnobservedGroup> unobserved = unobserved(compilation, name, behavior.name(),
                    evidence.combinations(), reported);
            behaviors.add(new BehaviorReport(behavior.name(),
                    module.implementationOf(new ValueName.Behavior(module.name(), behavior.name())),
                    evidence,
                    // Asked of the answer. The account answers for every behavior the module
                    // declares, so a missing key is that query and this walking different lists
                    // rather than a behavior nobody wrote a row for.
                    Objects.requireNonNull(rowsOwed.get(behavior.name()),
                            () -> "what the rows of `" + behavior.name() + "` owe was not read"),
                    claims == null ? ClaimAnnotations.NONE
                            : claims.getOrDefault(behavior.name(), ClaimAnnotations.NONE),
                    reported,
                    armPlaces(compilation, branch),
                    conditionPlaces(compilation, name, linesOf(read), requirements, reported,
                            partition == null ? List.of() : partition.caseExpansions(),
                            decisions == null ? null : decisions.get(behavior.name())),
                    rulePlaces(compilation, citedBy(evidence, reported)),
                    partPlaces(compilation, partition, reported,
                            evidence.account() == null ? List.of()
                                    : evidence.account().made().orElseGet(List::of)),
                    ruleReadings(compilation, name, behavior.name(),
                            decisions == null ? null : decisions.get(behavior.name()),
                            reported, requirements),
                    requirements,
                    reachShownWrong(arrived, behavior.name()),
                    combinationReadings(compilation, name, behavior.name(),
                            evidence.combinations(), unobserved),
                    unobserved,
                    rowPlaces,
                    // What the rows fix of the weights of each computation the partition left
                    // owing them, asked of the one answer the findings read.
                    Optional.ofNullable(compilation.db()
                            .ask(new Adequacy.Weights(name, behavior.name())).value())
                            .orElse(List.of()),
                    rewritePlaces(compilation, name, behavior.name(), evidence.replacement()),
                    // Where every run along each way of the decision that stops stops, as the
                    // places a run is said to stop at: resolved here, where the texts are held.
                    wayStops(compilation, decisions == null ? null
                            : decisions.get(behavior.name())),
                    helpersCalledOnEachElement(compilation, name, behavior.name()),
                    stoppedAtAFigure(compilation, name, behavior.name()),
                    Adequacy.leftToBeChanged(compilation.db(), name, behavior.name())));
        }
        Adequacy.DeclaredBoundaries declared =
                compilation.db().ask(new Adequacy.DeclaredBorders(name)).value();
        // What this module's own block shows, read once for the same reason a behavior's is.
        List<ReportedFinding> owed = findings == null ? List.of()
                : findings.stream()
                        .filter(each -> !(each.subject() instanceof FindingSubject.OfABehavior))
                        .map(each -> reported(compilation, name, each, offered))
                        .toList();
        return new ModuleReport(name, compilation.sourceIdOf(name), behaviors, owed,
                // The declarations' own block names conditions too, and the lines it names them
                // under are the debts' rather than any behavior's.
                new DeclarationsShown(declared,
                        conditionPlaces(compilation, name, declaredLines(declared), Map.of(),
                                List.of(), List.of(), null),
                        rulePlaces(compilation, citedByDeclarations(declared, owed)),
                        rowPlaces),
                Adequacy.ToldApart.of(compilation.db(), name),
                HelperRows.of(compilation.db(), name));
    }

    /** The lines a module's declarations were read at, which is where the block about them looks
     *  for what a search came to. */
    private static List<BorderAssessment> declaredLines(Adequacy.DeclaredBoundaries owed) {
        if (owed == null) {
            return List.of();
        }
        List<BorderAssessment> lines = new ArrayList<>();
        owed.owed().forEach(each -> lines.addAll(each.debt().met().values()));
        owed.lines().forEach(each -> lines.add(each.read()));
        owed.excluded().forEach(each -> lines.add(each.read()));
        return Collections.unmodifiableList(lines);
    }

    /**
     * The declarations' findings that one of {@code shown} carries.
     *
     * <p>Asked of the debt, which knows which behaviors read the line. A line no behavior in this
     * report carries is work nobody reading it can do, and one that some behavior here carries is
     * work a row written in front of the reader settles.
     */
    private static List<ReportedFinding> carriedBy(List<ReportedFinding> declarations,
                                                   List<BehaviorReport> shown) {
        Set<String> names = shown.stream().map(BehaviorReport::name)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return declarations.stream()
                .filter(each -> !(each.about()
                        instanceof About.APointOfADeclaredBorder(var owed))
                        || names.stream().anyMatch(owed.debt()::carriedBy))
                .toList();
    }

    /**
     * The findings about one behavior, each with where this report shows it.
     *
     * <p>Grouped here, where a block per behavior is printed, and not by the measure: what each
     * finding is about is its own answer. Placed here too, and this is the only moment it happens —
     * the rule is {@link Adequacy#placeOf}'s, which is also what the warnings a build reads use, so
     * a finding cannot be shown in one place on the page and another on the command line.
     */
    private static List<ReportedFinding> ofBehavior(Compilation compilation, String module,
                                                    List<Adequacy.Finding> findings, String name,
                                                    Offering offered) {
        return findings == null ? List.of()
                : findings.stream().filter(each -> each.subject().isBehavior(name))
                        .map(each -> reported(compilation, module, each, offered)).toList();
    }

    /** Where every run along each way of {@code decision} through a construction no input gets
     *  past stops, or would stop were some input to take it ({@link Adequacy#whereRunsStopAt}). */
    private static Map<DecisionReading.Ruled, List<WhereARunStopped>> wayStops(
            Compilation compilation, DecisionEvidence decision) {
        if (decision == null) {
            return Map.of();
        }
        Map<DecisionReading.Ruled, List<WhereARunStopped>> out = new LinkedHashMap<>();
        for (DecisionReading.Excluded each : decision.read().excluded()) {
            switch (each) {
                case DecisionReading.EveryRunStops it -> out.put(it.way(),
                        Adequacy.whereRunsStopAt(compilation.db(), it.stoppedAt()));
                case DecisionReading.UndecidedAtAFigure it -> out.put(it.way(),
                        Adequacy.whereRunsStopAt(compilation.db(), it.stoppedAt()));
                // No run goes down it, so none stops anywhere along it.
                case DecisionReading.ImpossiblePath _ -> { }
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * How each rule a line of this behavior's page is about is told to a reader.
     *
     * <p>Resolved here because naming the arm a condition goes through takes the plan that
     * numbered the places, and a page is not where that is asked — the same reason the arm places
     * beside this are worked out at assembly.
     *
     * <p>One entry per rule a line of the page is about — a finding about a rule, a rule nothing
     * settled, and a rule only rows that do not hold take — and nothing else, so a page describes a
     * rule by every condition it turns on: read off whichever conditions a walk happened to have
     * words for, two rules of one behavior would be shown the same sentence with nothing under it.
     *
     * <p>Which rules those are is two answers, read off each. The findings say which rules are owed
     * a row, and a rule is raised for more than what its search came to — every row of it reaching
     * an {@code unreachable} is raised with no search behind it — so a page deciding again from the
     * search would have a line about the rule and no description of it. The search says which rules
     * nothing settled, and at which place each was searched; that place is the one described,
     * because it is the one whose conditions the search went without.
     */
    private static Map<DecisionReading.Ruled, List<ShownCondition>> ruleReadings(
            Compilation compilation, String module, String behavior, DecisionEvidence decision,
            List<ReportedFinding> reported, Map<DecisionRule, SettledAcross> settled) {
        if (decision == null) {
            return Map.of();
        }
        Set<DecisionReading.Ruled> about = new HashSet<>();
        for (ReportedFinding each : reported) {
            if (each.about() instanceof About.ARuleNoRowTakes(var _, var ruled)) {
                about.add(ruled);
            }
        }
        // And the rules nothing settled. What is owed no row is counted under its reason rather
        // than written out, so describing one would be work for a line nobody reads.
        // Every place that answers it, since the page says each of them.
        for (SettledAcross each : settled.values()) {
            if (each.requirement() instanceof RuleRequirement.Unsettled) {
                each.places().forEach(place -> about.add(place.at()));
            }
        }
        // And the rules only rows that do not hold take, which a page names the same way.
        for (CoveredOnlyByRowsThatDoNotHold.Covered<DecisionReading.Stated> taken
                : CoveredOnlyByRowsThatDoNotHold.rulesOf(decision)) {
            about.add(taken.obligation().display());
        }
        // And every way no rule past which is owed a row — no input takes it, or every run of it
        // stops — each of which the page writes out as a rule's conditions.
        List<DecisionReading.Ruled> ways = decision.read().excluded().stream()
                .map(DecisionReading.Excluded::way).toList();
        if (about.isEmpty() && ways.isEmpty()) {
            return Map.of();
        }
        DecisionRuleReading.Places places = placesFor(compilation.db(), module, behavior);
        Map<DecisionReading.Ruled, List<ShownCondition>> out = new LinkedHashMap<>();
        for (DecisionReading.Ruled rule : decision.read().found()) {
            if (about.contains(rule)) {
                out.put(rule, conditionsOf(compilation.db(), module, places, rule));
            }
        }
        for (DecisionReading.Ruled way : ways) {
            out.put(way, conditionsOf(compilation.db(), module, places, way));
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * Where the places of {@code behavior}'s plan are, which naming the arm a condition goes
     * through takes.
     */
    static DecisionRuleReading.Places placesFor(Db db, String module, String behavior) {
        return DecisionRuleReading.Places.of(placesOf(db, module), behavior);
    }

    /**
     * Every condition {@code rule} turns on, as a reader is told it: one per place the way
     * consulted a condition at, naming every call it was consulted at there. One condition written
     * twice is consulted at two places, and a helper's condition met at two calls is one place met
     * twice.
     *
     * <p>The one reading of a rule for every reader that says one — a page under its count, and a
     * row composed for it — so that the two say a rule by the same conditions.
     */
    static List<ShownCondition> conditionsOf(Db db, String module,
                                             DecisionRuleReading.Places places,
                                             DecisionReading.Ruled rule) {
        List<ShownCondition> shown = new ArrayList<>();
        for (RuleStep step : rule.steps()) {
            Map<Optional<Citation>, DecisionRuleReading> readAt = new LinkedHashMap<>();
            Map<Optional<Citation>, List<List<CallSite>>> callsAt = new LinkedHashMap<>();
            for (ShownBy each : step.seen()) {
                DecisionRuleReading read = DecisionRuleReading.of(each, places);
                Optional<Citation> at = Optional.ofNullable(whereItIsWritten(db, read));
                readAt.putIfAbsent(at, read);
                List<List<CallSite>> calls = callsAt.computeIfAbsent(at,
                        _ -> new ArrayList<>());
                each.copy().ifPresent(copy ->
                        calls.add(callsOf(db, module, StepOfACopy.of(copy.lineage()))));
            }
            readAt.forEach((at, read) ->
                    shown.add(new ShownCondition(read, at.orElse(null), callsAt.get(at))));
        }
        return List.copyOf(shown);
    }

    /**
     * How a page says each combination of {@code behavior}'s decisions one of its lines is about:
     * the ones no row makes that are alone in their pattern, and the ones only rows that do not
     * hold make.
     *
     * <p>Which those are is the patterns' answer and the witnesses', as it is for a rule, and what
     * each is said by is the ways the measure holds it under. The requirement and not the
     * conditions it is told apart by: those are in the terms the account keys on, and the ways are
     * the places a run is seen at, which are what the author wrote.
     *
     * <p>A way that reads like one before it is said once, whatever order its conditions came in.
     * Two ways are two places a body records the same decisions, and where those places are one
     * construct of the model a reader would be shown one list twice.
     */
    private static Map<ObligationIdentity.OfACombinationOfDecisions, List<List<ShownCondition>>>
            combinationReadings(Compilation compilation, String module, String behavior,
                                CombinationCriterion criterion,
                                List<UnobservedGroup> unobserved) {
        if (!(criterion instanceof CombinationCriterion.Interactions(var meetings))) {
            return Map.of();
        }
        Set<ObligationIdentity.OfACombinationOfDecisions> about = new LinkedHashSet<>();
        for (UnobservedGroup group : unobserved) {
            for (UnobservedChoices each : group.choices()) {
                if (each.combination() != null) {
                    about.add(each.combination());
                }
            }
        }
        for (CoveredOnlyByRowsThatDoNotHold.Covered<ObligationIdentity.OfACombinationOfDecisions>
                made : CoveredOnlyByRowsThatDoNotHold.combinationsOf(criterion)) {
            about.add(made.obligation());
        }
        if (about.isEmpty()) {
            return Map.of();
        }
        DecisionRuleReading.Places places = placesFor(compilation.db(), module, behavior);
        Map<ObligationIdentity.OfACombinationOfDecisions, List<List<ShownCondition>>> out =
                new LinkedHashMap<>();
        for (ObligationIdentity.OfACombinationOfDecisions combination : about) {
            out.put(combination, waysOf(compilation.db(), module, places, meetings, combination));
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * What a group of the body's decisions has no row making, as sets of its choices.
     *
     * <p>The group is the unit and the pattern is how it is said ({@link ChoicePattern}): the
     * choices the rows were not seen making, in one standing, are each stated by the outcomes some
     * factors take, and a set that no outcome of a factor tells apart is not told one choice at a
     * time. A set that is one choice names every factor, so a group with a few choices missing is
     * said choice by choice and a group with most of them missing is said by what they have in
     * common — by one rule, and the same for both.
     *
     * <p>The standing is what a finding of the choice says besides that no row makes it: what its
     * reading went without and what is open about whether a row making it can be written. Two
     * choices in different standing are two patterns, so that a gap the rows established and one
     * nobody could decide are never counted as one.
     *
     * <p>Read off the findings the measure raised, one to a combination, which are not changed:
     * what a build refuses over and what a row is generated for are those, and this is how they
     * are said.
     */
    private static List<UnobservedGroup> unobserved(Compilation compilation, String module,
                                                   String behavior,
                                                   CombinationCriterion criterion,
                                                   List<ReportedFinding> reported) {
        if (!(criterion instanceof CombinationCriterion.Interactions(var meetings))
                || meetings.made().made().isEmpty()) {
            return List.of();
        }
        Map<ObligationIdentity.OfACombinationOfDecisions, ReportedFinding> findingOf =
                new LinkedHashMap<>();
        for (ReportedFinding each : reported) {
            if (each.about() instanceof About.ACombinationNoRowMakes(var combination)) {
                findingOf.putIfAbsent(combination, each);
            }
        }
        Set<ObligationIdentity.OfACombinationOfDecisions> made =
                meetings.made().made().orElseThrow().met();
        Adequacy.MeetingsSearchedFor.WhatTheSearchSaid searched =
                Adequacy.MeetingsSearchedFor.WhatTheSearchSaid.of(compilation.db(), module,
                        behavior);
        DecisionRuleReading.Places places = placesFor(compilation.db(), module, behavior);
        Object madeState = new Object();
        List<UnobservedGroup> out = new ArrayList<>();
        List<InteractionRequirements.OfferedGroup> offeredGroups = meetings.asked().groups();
        for (int ordinal = 0; ordinal < offeredGroups.size(); ordinal++) {
            InteractionRequirements.OfferedGroup offered = offeredGroups.get(ordinal);
            Map<Standing, ReportedFinding> standingOf = new LinkedHashMap<>();
            List<Object> states = new ArrayList<>();
            for (ObligationIdentity.OfACombinationOfDecisions each : offered.at()) {
                if (each == null) {
                    // A choice whose factors leave a position nothing: no combination of the
                    // body, and nothing to say of it.
                    states.add(null);
                } else if (made.contains(each)) {
                    states.add(madeState);
                } else if (!searched.owesARow(each)) {
                    // The rules of its decisions leave no value: no combination, and the measure
                    // raises no finding of it ({@link Adequacy.MeetingsSearchedFor}).
                    states.add(null);
                } else {
                    // A combination of the body no row made has the finding that says so: the
                    // measure raises one for every combination it states that the rows did not
                    // make. One without is this report and the measure disagreeing, and left out
                    // it would be a combination the build refuses over and no page names.
                    ReportedFinding finding = findingOf.get(each);
                    if (finding == null) {
                        throw new IllegalStateException("`" + behavior + "` states a combination"
                                + " no row made and raised no finding about it: " + each);
                    }
                    Standing standing = new Standing(finding.finding().weakenedBy(),
                            finding.finding().open());
                    standingOf.putIfAbsent(standing, finding);
                    states.add(standing);
                }
            }
            List<UnobservedChoices> choices = new ArrayList<>();
            for (ChoicePattern.Found<Object> found
                    : ChoicePattern.of(offered.widths(), states, each -> each != madeState)) {
                choices.add(new UnobservedChoices(standingOf.get(found.state()),
                        found.pattern().fixed(), found.pattern().count(),
                        found.pattern().count() == 1 ? offered.at().get(indexOf(found.pattern(),
                                offered.widths())) : null));
            }
            if (!choices.isEmpty()) {
                List<List<FactorOutcome>> factors = new ArrayList<>();
                for (List<InteractionRequirements.Outcome> factor : offered.byFactor()) {
                    factors.add(factor.stream().map(outcome -> new FactorOutcome(
                            shownWay(compilation.db(), module, places, outcome.claims()),
                            outcome.settles())).toList());
                }
                out.add(new UnobservedGroup(ordinal,
                        shownWay(compilation.db(), module, places, offered.reach().claims()),
                        offered.reach().settles(), factors, choices));
            }
        }
        return List.copyOf(out);
    }

    /** Which choice of its group a pattern of one choice is, the first factor varying fastest. */
    private static int indexOf(ChoicePattern pattern, List<Integer> widths) {
        int index = 0;
        int stride = 1;
        for (int factor = 0; factor < widths.size(); factor++) {
            index += pattern.fixed().get(factor) * stride;
            stride *= widths.get(factor);
        }
        return index;
    }

    /** What two findings of a choice share when they are said as one: what the reading went
     *  without and what is open about the choice. */
    private record Standing(WeakeningSet weakening,
                            CanonicalSelection<ObligationDisposition.Uncertainty> open) {
    }

    /**
     * One outcome of one factor of a group, as a reader is told it and as the document names it.
     *
     * @param shown   the conditions a run that took it is seen at
     * @param settles the decisions it settles
     */
    public record FactorOutcome(List<ShownCondition> shown, List<Condition> settles) {

        public FactorOutcome {
            shown = List.copyOf(shown);
            settles = List.copyOf(settles);
        }
    }

    /**
     * The choices of one group that no row makes, in one standing.
     *
     * <p>Told apart by the group it belongs to and the outcome it takes at each factor, and by
     * nothing else: the decisions two patterns share say nothing of whether they are one set, since
     * two groups can share a decision and differ in every other.
     *
     * @param finding     the first finding of a choice in it, which says what its standing is
     * @param fixed       the outcome taken at each factor of the group, in the group's order, or
     *                    null where the pattern holds the factor either way
     * @param count       how many choices of the group are in it
     * @param combination the combination it is, where it holds exactly one choice; null otherwise.
     *                    Only a pattern of one choice is an obligation of the body, and the
     *                    obligation is where the ways to it are
     */
    public record UnobservedChoices(ReportedFinding finding, List<Integer> fixed, int count,
                                    ObligationIdentity.OfACombinationOfDecisions combination) {

        public UnobservedChoices {
            Objects.requireNonNull(finding, "a pattern of missing choices has a finding");
            fixed = Collections.unmodifiableList(new ArrayList<>(fixed));
            if (count < 1 || (count == 1) != (combination != null)) {
                throw new IllegalArgumentException("a pattern holds " + count + " choices and is "
                        + (combination == null ? "no" : "a") + " combination");
            }
        }
    }

    /**
     * One group of the body's decisions and what no row makes of it.
     *
     * @param ordinal      which of the body's groups it is, in the order the measure met them
     * @param wayIn        the conditions every choice of the group is under, said once
     * @param wayInSettles the decisions of the way in
     * @param factors      the outcomes of each factor of the group, which are what a pattern's
     *                     {@code fixed} indexes
     * @param choices      the patterns, the choices in different standing apart
     */
    public record UnobservedGroup(int ordinal, List<ShownCondition> wayIn,
                                  List<Condition> wayInSettles, List<List<FactorOutcome>> factors,
                                  List<UnobservedChoices> choices) {

        public UnobservedGroup {
            wayIn = List.copyOf(wayIn);
            wayInSettles = List.copyOf(wayInSettles);
            factors = factors.stream().map(List::copyOf).toList();
            choices = List.copyOf(choices);
        }

        /** The conditions the outcomes a pattern names are seen at, which is what sets it apart
         *  from the rest of the group. */
        public List<ShownCondition> fixedConditionsOf(UnobservedChoices pattern) {
            List<ShownCondition> out = new ArrayList<>();
            for (int factor = 0; factor < pattern.fixed().size(); factor++) {
                Integer outcome = pattern.fixed().get(factor);
                if (outcome != null) {
                    factors.get(factor).get(outcome).shown().stream()
                            .filter(each -> !out.contains(each)).forEach(out::add);
                }
            }
            return out;
        }
    }

    /** The conditions a run along {@code claims} is seen at, as a reader is told them. */
    private static List<ShownCondition> shownWay(Db db, String module,
                                                 DecisionRuleReading.Places places,
                                                 List<ControlClaim> claims) {
        List<ShownCondition> shown = new ArrayList<>();
        for (DecisionRuleReading.Seen each : DecisionRuleReading.ofAWay(claims, places)) {
            shown.add(new ShownCondition(each.read(), whereItIsWritten(db, each.read()),
                    each.through().isEmpty() ? List.of()
                            : List.of(callsOf(db, module, each.through()))));
        }
        return shown;
    }

    /**
     * Every way to {@code combination} the measure holds it under, each as the conditions a run
     * along it is seen at, as a reader is told them — and a way that reads like one before it said
     * once.
     *
     * <p>The one reading of a combination for every reader that says one, as
     * {@link #conditionsOf} is for a rule.
     */
    static List<List<ShownCondition>> waysOf(Db db, String module,
                                             DecisionRuleReading.Places places,
                                             InteractionEvidence meetings,
                                             ObligationIdentity.OfACombinationOfDecisions combination) {
        List<InteractionRequirements.Way> ways = meetings.asked().ways().get(combination);
        if (ways == null) {
            throw new IllegalStateException("a line of `" + combination.behavior() + "` is about"
                    + " a combination its measure states no way to: " + combination);
        }
        List<List<ShownCondition>> read = new ArrayList<>();
        for (InteractionRequirements.Way way : ways) {
            read.add(shownWay(db, module, places, way.claims()));
        }
        return distinctWays(read);
    }

    /**
     * Where each construct this behavior's page names was written and the calls the copy of it
     * was made at.
     *
     * <p>Every copy anything the page may name was read off or seen at: what each way a rule was
     * searched along and each way to a line was read off ({@link SaidOnTheWay#copies}), every
     * place a rule's way consulted a condition, and the copies each line and each finding was read
     * at. Asked here because where a construct and a call are written is a question of the
     * compilation, and a page has none. A copy standing where it was written was made at no call,
     * and its entry says so.
     *
     * <p>Gathered off each holder through the one account it gives of its copies, and held to it
     * where it is read ({@link #callsAt}): a copy something here holds and this does not is this
     * missing a holder, and is raised rather than shown naming no call.
     */
    private static Map<ModelOccurrence, CopyShown> copiesShown(
            Compilation compilation, String module, Map<DecisionRule, SettledAcross> settled,
            List<BorderAssessment> lines, List<ReportedFinding> reported,
            List<CasesAtARule<CaseExpansion.CameTo>> expanded) {
        ModelOccurrences.Gathering copies = new ModelOccurrences.Gathering();
        for (SettledAcross rule : settled.values()) {
            for (SettledAt each : rule.places()) {
                copies.add(each.at().saidOnTheWay().copies());
                for (RuleStep step : each.at().steps()) {
                    step.seen().forEach(seen -> seen.copy().ifPresent(copies::add));
                }
            }
        }
        for (BorderAssessment line : lines) {
            copies.add(line.readAt());
            copies.add(line.saidOnTheWay().copies());
        }
        // And the copies each rule this page says nothing worked out about was read at.
        for (ReportedFinding each : reported) {
            copies.add(switch (each.about()) {
                case About.ARuleWithoutALine(var it) -> it.finding().readAt();
                case About.ARuleNothingClassified(var it) -> it.finding().readAt();
                case About.AQuestionNothingAnswered(var asked) -> asked.asked().readAt();
                default -> ModelOccurrences.NONE;
            });
        }
        // And the copies each case of a line not worked out was read at, and those of the helpers
        // its choices multiply.
        expanded.forEach(each -> each.readings().forEach(reading -> {
            copies.add(reading.readAt());
            if (reading.answer().attributed() instanceof CaseExpansion.Attributed attributed) {
                attributed.multiplied().forEach(helper -> helper.madeAt().forEach(copies::add));
            }
        }));
        Map<ModelOccurrence, CopyShown> out = new LinkedHashMap<>();
        for (ModelOccurrence copy : copies.gathered()) {
            out.computeIfAbsent(copy, _ -> new CopyShown(
                    Sites.placeIfKnown(compilation.db(), copy.origin()),
                    callsOf(compilation.db(), module, StepOfACopy.of(copy.lineage()))));
        }
        return out;
    }

    /**
     * The ways of {@code ways} a reader is told of as alternatives: each once, and none that has
     * another inside it. Kept in the order they came in, each in its own.
     *
     * <p>Like as sets. A combination is the decisions it settles and not the order a way met them
     * in, so two ways naming the same conditions in two orders are one thing to tell a reader.
     *
     * <p>And a way holding every condition of another is no alternative to it. A run makes the
     * combination by doing all of some one way ({@link InteractionRequirements#met}), so a run that
     * did the larger did the smaller, and the larger adds a choice nobody can take without having
     * taken the smaller. A body that meets the same decisions at a value of a helper and again
     * where two calls of that helper meet states both.
     */
    static List<List<ShownCondition>> distinctWays(List<List<ShownCondition>> ways) {
        Map<Set<ShownCondition>, List<ShownCondition>> distinct = new LinkedHashMap<>();
        for (List<ShownCondition> way : ways) {
            distinct.putIfAbsent(Set.copyOf(way), List.copyOf(way));
        }
        List<List<ShownCondition>> out = new ArrayList<>();
        for (Map.Entry<Set<ShownCondition>, List<ShownCondition>> way : distinct.entrySet()) {
            boolean holdsAnother = false;
            for (Set<ShownCondition> other : distinct.keySet()) {
                holdsAnother |= other != way.getKey() && way.getKey().containsAll(other);
            }
            if (!holdsAnother) {
                out.add(way.getValue());
            }
        }
        return List.copyOf(out);
    }

    /**
     * One copy of a construct of the model, as a page sends a reader to it.
     *
     * @param written where the construct is written, or null where nothing places it
     * @param calls   the calls the copy was made at, innermost first; none for a construct standing
     *                where it was written
     */
    public record CopyShown(Citation written, List<CallSite> calls) {

        public CopyShown {
            calls = List.copyOf(calls);
        }
    }

    /**
     * The calls a copy was made through, the one that made it first and the ones around it after.
     *
     * <p>Innermost first because that is the call a reader looks for: the call of the helper the
     * condition is written in. The calls further out say which call of that call it was, and a
     * reader who needs them reads on.
     *
     * <p>Each placed where the one answer to where a copy was made says ({@link Sites#whereMade}):
     * a call where it is written, a name written where a value goes where the name is, a block
     * handed to a parameter where it was applied.
     *
     * @param steps the steps of the copy, outermost first, as a lineage holds them
     */
    private static List<CallSite> callsOf(Db db, String module, List<StepOfACopy> steps) {
        List<CallSite> out = new ArrayList<>();
        for (StepOfACopy step : steps.reversed()) {
            Answer<Citation> made = Sites.whereMade(db, step);
            out.add(new CallSite(step, Sites.calledIn(step, module),
                    made.present() ? made.value() : null));
        }
        return List.copyOf(out);
    }

    /**
     * A call a copy of a helper's code was made at, as a reader is sent to it.
     *
     * @param step what tells this step from every other, which is what a page says of one it has
     *             nowhere to send a reader for
     * @param name what was called
     * @param at   where the call is written, or null where there is nowhere to send anyone to
     */
    public record CallSite(StepOfACopy step, String name, Citation at) {

        public CallSite {
            Objects.requireNonNull(step, "a call is one step of a copy");
            Objects.requireNonNull(name, "a call is a call of something");
        }

        /**
         * The call as a page writes it: what was called, at where it was called.
         *
         * <p>Where there is nowhere to send a reader, every field the document identifies the step
         * by ({@link StepIdentity}), and that there is no place. Said by the name alone, two copies
         * made at two names this compiler could not place would read alike and a reader would be
         * shown one where there are two.
         */
        String said(Page page, SourceId declaredIn) {
            return at == null
                    ? page.say(new ReportMessage.CallWithNoPlace(name, StepIdentity.inWords(step)))
                    : name + "@" + at.said(page.rendering(), declaredIn);
        }
    }

    /**
     * The calls of a helper {@code readAt} were copies made at, as a page writes them after what
     * they are about, or nothing where none of them stands in a copy.
     *
     * <p>Every copy, in the order they were read: one rule of a helper read the same way at two
     * calls is one finding, and a reader sent to it is sent to both.
     */
    private static String inCopies(ModelOccurrences readAt,
                                   Map<ModelOccurrence, CopyShown> copies,
                                   Page page, SourceId declaredIn) {
        List<String> calls = new ArrayList<>();
        for (ModelOccurrence copy : readAt) {
            List<CallSite> through = callsAt(copies, copy).calls();
            if (!through.isEmpty()) {
                calls.add(chain(through, page, declaredIn));
            }
        }
        return calls.isEmpty() ? ""
                : page.say(new ReportMessage.InCopies(listed(page, calls)));
    }

    /** One copy's calls, innermost first, each in the one after it. */
    private static String chain(List<CallSite> calls, Page page, SourceId declaredIn) {
        return page.say(chained(calls, page, declaredIn));
    }

    /** The calls a copy was made at, or nothing where it stands in none. */
    private static Message calledAt(List<CallSite> calls, Page page, SourceId declaredIn) {
        return calls.isEmpty() ? new ReportMessage.Nothing() : chained(calls, page, declaredIn);
    }

    /** The same as a message, for a line that is told apart by what it says. */
    private static Message chained(List<CallSite> calls, Page page, SourceId declaredIn) {
        Message said = new ReportMessage.Verbatim(calls.getLast().said(page, declaredIn));
        for (int i = calls.size() - 2; i >= 0; i--) {
            said = new ReportMessage.CallInside(calls.get(i).said(page, declaredIn), said);
        }
        return said;
    }

    /**
     * What the search settled about each rule of {@code behavior} no row took.
     *
     * <p>Under the guard the account's own findings are under, and the same query answers both. A
     * search of the rules is what a decision account costs, so a page asking for one where the
     * findings did not would make reading a module dearer than deciding what it owes.
     *
     * <p>Empty where no reading of the runs was made. What is missing where nothing was read is
     * not a set of anything, and a rule this compiler never looked for a row at is not one it
     * looked for and did not find.
     */
    private static Map<DecisionRule, SettledAcross> ruleSettlements(Compilation compilation,
                                                                 String module,
                                                                 String behavior,
                                                                 DecisionEvidence decision) {
        if (decision == null || decision.took().made().isEmpty()
                || decision.notTakenByRows().isEmpty()) {
            return Map.of();
        }
        Map<DecisionRule, SettledAcross> settled = compilation.db()
                .ask(new Adequacy.DecisionSearch(module, behavior)).value();
        return settled == null ? Map.of() : settled;
    }

    /**
     * Where the construct one condition of a rule was drawn by is written, or null where there is
     * none to send a reader to.
     *
     * <p>Asked here and not off the arm places beside it. Those are the arms the branch measure
     * holds, and a rule turns on the arms of whatever its way went through — a body whose branch
     * measure came to no answer states rules all the same, and asking that table for one of their
     * arms is a page failing on an arm it was never assembled with.
     */
    private static Citation whereItIsWritten(Db db, DecisionRuleReading read) {
        return switch (read) {
            case DecisionRuleReading.AComparisonCameOut(var comparison, var _, var _) ->
                    comparison.at();
            case DecisionRuleReading.AnApplicationAnswered(var application, var _) ->
                    application.writtenAt();
            case DecisionRuleReading.AForkTookAnArm(var _, var shownAt) ->
                    Sites.placeOf(db, shownAt);
            case DecisionRuleReading.AConditionIsNotShown _,
                    DecisionRuleReading.AnOutcomeIsNotPlaced _,
                    DecisionRuleReading.AForkIsNotPlaced _ -> null;
        };
    }

    /**
     * One condition of a rule or of a combination, with where a reader is sent for it.
     *
     * <p>The place beside the reading and not inside it. What each condition of a rule is is the
     * same for a page and for a warning; where a page can send a reader is a question only a page
     * asks, and it is answered where the plan that numbered the places is in reach.
     *
     * @param at      where the construct that drew it is written, or null where there is none
     * @param through for each place the way consulted it, the calls the copy of that construct
     *                stands in were made at, innermost first — none where it stands where it was
     *                written. What tells apart two conditions of a helper called twice, which
     *                {@code at} sends to one place, and what names both calls of a rule that
     *                consults one condition at two of them. A combination's condition is one
     *                place a run is recorded at, and has one copy
     */
    public record ShownCondition(DecisionRuleReading read, Citation at,
                                 List<List<CallSite>> through) {

        public ShownCondition {
            Objects.requireNonNull(read, "a condition shown is some condition");
            through = through.stream().map(List::copyOf).toList();
        }
    }


    /** Where this compilation numbered the places a run through each construct is recorded. */
    private static CoverageSites.Plan placesOf(Db db, String module) {
        Bodies.Elaborated checked =
                db.ask(new Bodies.Observable(module, ModuleReading.WITH_ITS_ROWS)).value();
        return checked == null ? CoverageSites.Plan.NONE : checked.plan();
    }

    /**
     * Where this report shows each arm of one behavior.
     *
     * <p>Built from the branch evidence itself, so that every arm the page may name has an entry
     * and nothing else does — a lookup gathered from anywhere else would be a second collection
     * whose agreement with the arms is somebody's to keep true.
     *
     * <p>Asked once per arm and not once per mention: an arm is named on the summary line, under
     * the findings and again in the document, and the place is the same answer each time.
     */
    private static Map<ArmReportAnchor, Citation> armPlaces(Compilation compilation,
                                                            Adequacy.BranchEvidence branch) {
        ArmSummary counted = branch == null ? null : branch.measured().made().orElse(null);
        if (counted == null) {
            return Map.of();
        }
        Map<ArmReportAnchor, Citation> places = new LinkedHashMap<>();
        for (ArmObligation arm : counted.all()) {
            for (CoverageSites.ArmSite each : arm.occurrences()) {
                places.computeIfAbsent(each.anchor(),
                        anchor -> Sites.placeOf(compilation.db(), anchor));
            }
        }
        return Collections.unmodifiableMap(places);
    }

    /**
     * Where this report shows each rewrite of a body that no row was shown to tell apart or that
     * was left open.
     *
     * <p>Built from the rewrites themselves, so that every one the page may name has an entry and
     * nothing else does. The place is the one a finding that no row tells the rewrite apart is
     * shown at, asked of the same question.
     */
    private static Map<Replacement, Citation> rewritePlaces(Compilation compilation,
                                                            String module, String behavior,
                                                            ReplacementEvidence evidence) {
        Map<Replacement, Citation> places = new LinkedHashMap<>();
        for (ReplacementEvidence.Rewrite each : unsettledRewrites(evidence)) {
            places.put(each.replacement(),
                    Adequacy.placeOfRewrite(compilation.db(), module, behavior, each.reportAt()));
        }
        return places;
    }

    /**
     * The rewrites of a body that no row was shown to tell apart or that were left open, in the
     * order the measure read them. The ones a row tells apart are not said.
     */
    private static List<ReplacementEvidence.Rewrite> unsettledRewrites(
            ReplacementEvidence evidence) {
        if (evidence == null) {
            return List.of();
        }
        return evidence.measured().made()
                .map(summary -> summary.rewrites().stream()
                        .filter(each -> !(each.outcome() instanceof ReplacementEvidence.Noticed))
                        .toList())
                .orElse(List.of());
    }

    /** The rewrites of a body the rows left open. */
    private static List<ReplacementEvidence.Rewrite> undecidedRewrites(
            ReplacementEvidence evidence) {
        return unsettledRewrites(evidence).stream()
                .filter(each -> each.outcome() instanceof ReplacementEvidence.Undecided)
                .toList();
    }

    /**
     * Where this report shows each condition on the way to one of these lines.
     *
     * <p>Built from the searches themselves, so that every condition the page may name has an entry
     * and nothing else does. Asked once per condition and not once per mention: a condition is
     * named under whichever searches met it, and the place is the same answer each time.
     *
     * <p>Every attempt of every point, and not the ones a page happens to print. Which searches are
     * worth a sentence is the outcomes' answer and is asked where the sentence is written; a
     * gathering that asked it here would be that decision made twice, and the day the two disagreed
     * a sentence would be written about a condition with nowhere to point.
     */
    private static ConditionsShown conditionPlaces(
            Compilation compilation, String module, List<BorderAssessment> lines,
            Map<DecisionRule, SettledAcross> settled, List<ReportedFinding> reported,
            List<CasesAtARule<CaseExpansion.CameTo>> expanded, DecisionEvidence decision) {
        Map<ConditionReportAnchor, Citation> places = new LinkedHashMap<>();
        // And where the conditions are written that a statement of the decision lacks cases of,
        // which the decision's line says by where, since the statement itself is spelled by the
        // compiler and not by the author.
        if (decision != null) {
            decision.took().made().ifPresent(rows -> {
                for (CasesTheRowsTook.StatementShort lacking : rows.lacking()) {
                    lacking.at().ifPresent(anchor -> {
                        Citation at = Sites.placeIfKnown(compilation.db(), anchor);
                        if (at != null) {
                            places.putIfAbsent(anchor, at);
                        }
                    });
                }
            });
        }
        // What a search for a rule of the decision was arrived at without, which is named on the
        // decision's own line and is about the same conditions the points below name. Every
        // search's, and not the ones a page prints: which of them is worth a sentence is decided
        // where the sentence is written, for the reason above. Of the place each search was made
        // at, which is the only place whose conditions it went without.
        for (SettledAcross rule : settled.values()) {
            for (SettledAt came : rule.places()) {
                for (ConditionGap gap : came.leftOut()) {
                    // Asked as an answer that may be missing. What a way met is not always
                    // something the readings hold a place for — a shape this compiler had no words
                    // for is one — and a reader is owed the word for such a condition whether or
                    // not there is somewhere to send them.
                    Citation at = Sites.placeIfKnown(compilation.db(), gap.anchor());
                    if (at != null) {
                        places.putIfAbsent(gap.anchor(), at);
                    }
                }
            }
        }
        for (BorderAssessment line : lines) {
            for (BorderAssessment.Point point : line.points()) {
                // A point nobody is owed a row at ran no search, so there is nothing under it to
                // point at. Asked all the same, this would be reading an absence as an empty list.
                if (point.owed() == null) {
                    continue;
                }
                for (ItemAssessment.Attempt attempt : point.owed().searches().each()) {
                    for (ConditionGap gap : attempt.unaccountedFor()) {
                        places.computeIfAbsent(gap.anchor(),
                                anchor -> Sites.placeOf(compilation.db(), anchor));
                    }
                }
            }
        }
        return new ConditionsShown(places,
                copiesShown(compilation, module, settled, lines, reported, expanded));
    }

    /**
     * Where this report shows each condition a sentence names, and each copy of a construct of the
     * model it names.
     *
     * <p>Both asked where the compilation is in reach, for a page that has none. Which copies a
     * sentence names is not here: that is the way's ({@link SaidOnTheWay}), carried with the way
     * the sentence is about, and this says only where each of them is written and was called.
     *
     * @param places where each condition is shown, by the question that places it
     * @param copies where each copy's construct is written and the calls it was made at
     * @param way    who put what on the one way a sentence is about, where it is about one
     */
    public record ConditionsShown(Map<ConditionReportAnchor, Citation> places,
                                  Map<ModelOccurrence, CopyShown> copies,
                                  SaidOnTheWay way) {

        /** No condition to point at, for a block nothing was asked about. */
        public static final ConditionsShown NONE =
                new ConditionsShown(Map.of(), Map.of(), SaidOnTheWay.NONE);

        public ConditionsShown {
            places = Map.copyOf(places);
            copies = Map.copyOf(copies);
            Objects.requireNonNull(way, "who put what on the way, or nobody");
        }

        ConditionsShown(Map<ConditionReportAnchor, Citation> places,
                        Map<ModelOccurrence, CopyShown> copies) {
            this(places, copies, SaidOnTheWay.NONE);
        }

        /** The same, for sentences about {@code way}. */
        ConditionsShown along(SaidOnTheWay way) {
            return new ConditionsShown(places, copies, way);
        }

        /** Each copy that put on this way what {@code gap} is about, as a reader is sent to it:
         *  every place it was asked at, and the calls of each. */
        List<CopyShown> copiesOf(ConditionGap gap) {
            return way.of(gap).stream().map(copy -> callsAt(copies, copy)).toList();
        }
    }

    /**
     * Where {@code copy}'s construct is written and the calls it was made at, out of what this
     * report was assembled with.
     *
     * <p>Raised for a copy it was not assembled with, rather than answered with nothing: a copy the
     * page names and the assembly did not gather is a holder of copies the gathering missed
     * ({@link #copiesShown}), and answered with nothing, the page would name no place or call
     * where there is one.
     */
    private static CopyShown callsAt(Map<ModelOccurrence, CopyShown> copies,
                                     ModelOccurrence copy) {
        CopyShown shown = copies.get(copy);
        if (shown == null) {
            throw new IllegalStateException("this report was not assembled with the copy "
                    + copy + " it names");
        }
        return shown;
    }

    /**
     * Where this report shows each rule its page may send a reader to.
     *
     * <p>Built from the evidence itself, so that every rule the page may name has an entry and
     * nothing else does, for the reason {@link #conditionPlaces} gives. Which of them is worth a
     * sentence is decided where the sentence is written; a gathering that asked it here would be
     * that decision made twice.
     *
     * <p><b>Asked of what read the rules, and never gathered from where their outcomes were
     * filed.</b> Every value holding a handle answers one question ({@link RuleCitations}), and a
     * whole answers by asking its parts — so what this takes in is already the closure, and there
     * is no list here to keep in step. Listed instead, a reading filed somewhere new is a reading
     * nothing points at, nothing fails, and the page names a class with no handle for the rule that
     * made it.
     *
     * <p>Only the rules with somewhere to be asked about get an entry: a rule the author named is
     * found by that name from anywhere. A rule two readers hold a handle for is one entry — what is
     * asked about is the handle, and two readers offering one handle offer one value.
     */
    private static Map<RuleCitation.Written, Citation> rulePlaces(
            Compilation compilation, Set<RuleCitation> cited) {
        Map<RuleCitation.Written, Citation> places = new LinkedHashMap<>();
        for (RuleCitation each : cited) {
            if (each instanceof RuleCitation.Written written) {
                places.computeIfAbsent(written, it -> Sites.placeOf(compilation.db(), it));
            }
        }
        return places;
    }

    /**
     * Every handle the page about one behavior may send a reader to.
     *
     * <p>Two, because a page shows two things: the measures this behavior was made of, which
     * answer for the rules they read, and the findings written under it, which answer for the rules
     * they are about. A finding is not a measure — it is what a measure came to, kept beside it —
     * so neither is recovered from the other.
     */
    private static Set<RuleCitation> citedBy(BehaviorEvidence evidence,
                                             List<ReportedFinding> found) {
        Set<RuleCitation> cited = new LinkedHashSet<>(evidence.ruleCitations());
        cited.addAll(citedBy(found));
        return cited;
    }

    /**
     * Every handle the block about a module's declarations may send a reader to.
     *
     * <p>The lines the declarations drew, which are read at no behavior's page, and the findings
     * about them. There is no behavior here and so no measures to ask: what a module's declarations
     * are owed is read off the lines themselves.
     */
    private static Set<RuleCitation> citedByDeclarations(Adequacy.DeclaredBoundaries declared,
                                                         List<ReportedFinding> found) {
        Set<RuleCitation> cited = new LinkedHashSet<>();
        declaredLines(declared).forEach(line -> cited.addAll(line.ruleCitations()));
        cited.addAll(citedBy(found));
        return cited;
    }

    /**
     * Every handle the findings hold.
     *
     * <p>Asked of what a finding is about, by the same question every value holding a handle
     * answers ({@link RuleCitations}). Matched against the kinds that happen to be about a rule
     * instead, a kind added later is a kind whose rules a page names with nowhere to point — which
     * is the fault this gathering was rewritten to keep out, one seal over.
     */
    private static Set<RuleCitation> citedBy(List<ReportedFinding> found) {
        Set<RuleCitation> cited = new LinkedHashSet<>();
        if (found != null) {
            found.stream().map(ReportedFinding::about)
                    .filter(RuleCitations.class::isInstance)
                    .map(RuleCitations.class::cast)
                    .forEach(each -> cited.addAll(each.ruleCitations()));
        }
        return cited;
    }

    /**
     * Where each part of a rule this report points inside is written.
     *
     * <p>Asked once, here, and by the same rule the rules' own places are: what a reading decided
     * says which part it was about and never where that part is, so the places are looked up where
     * the compilation is still in reach and travel with the report instead of with the judgment.
     *
     * <p>Every way a finding names a part is read, and each of them through the one thing that
     * says so ({@link RuleSite}). A part named by two of them is one entry — what is asked about is
     * the part, and two readers naming one part name one place.
     */
    private static Map<RuleSite, Citation> partPlaces(
            Compilation compilation, PartitionEvidence partition, List<ReportedFinding> found,
            List<BorderObligationPointAssessment> account) {
        Map<RuleSite, Citation> places = new LinkedHashMap<>();
        Consumer<RuleSite> take = sentTo -> {
            switch (sentTo) {
                case RuleSite.TheRuleItself _ -> { }
                case RuleSite.APartOfIt it -> places.computeIfAbsent(it,
                        _ -> Sites.placeOf(compilation.db(), it.part()));
                case RuleSite.AConstructTheAuthorWrote it -> places.computeIfAbsent(it,
                        _ -> Sites.placeOf(compilation.db(), it.origin()));
            }
        };
        if (partition != null) {
            partition.unanswered().forEach(each ->
                    whyStanding(each).forEach(stop -> {
                        take.accept(stop.about());
                        take.accept(stop.sentTo());
                    }));
            partition.notRead().forEach(each -> {
                if (each instanceof PartitionEvidence.NotRead.ARule rule) {
                    take.accept(rule.finding().sentTo());
                }
                if (each instanceof PartitionEvidence.NotRead.AnUnclassifiedRule rule) {
                    take.accept(rule.sentTo());
                }
            });
            // And each construct a line read at a cost names a helper's readings at.
            partition.costlyReadings().forEach(each -> each.readings().forEach(reading ->
                    reading.answer().forEach(helper -> helper.madeAt().forEach(
                            construct -> whereItIsWritten(construct).ifPresent(take)))));
            // And each construct a count of a line's cases says made its parts.
            partition.caseExpansions().forEach(each -> each.readings().forEach(reading -> {
                if (reading.answer().attributed()
                        instanceof CaseExpansion.Attributed attributed) {
                    attributed.constructsNamed().forEach(
                            construct -> whereItIsWritten(construct).ifPresent(take));
                }
            }));
        }
        // And each call whose applications an obligation's readings were read on.
        for (BorderObligationPointAssessment point : account) {
            for (BorderAssessment reading : point.met().values()) {
                for (AnApplicationOfAClosure application : reading.readOn().each()) {
                    for (AnApplicationOfAClosure.Made made : application.by()) {
                        whereItIsWritten(made.construct()).ifPresent(take);
                    }
                }
            }
        }
        if (found != null) {
            found.stream().map(ReportedFinding::finding).map(Adequacy.Finding::about)
                    .filter(About.ARuleWithoutALine.class::isInstance)
                    .map(About.ARuleWithoutALine.class::cast)
                    .forEach(each -> take.accept(each.finding().finding().sentTo()));
        }
        return places;
    }

    /**
     * The line for a position that is read and holds more classes than this behavior's body tells
     * apart, where its classes take part in a relation no row reaches.
     *
     * <p>Asked of the one thing that answers it, which is what the decision this leaves a reader is
     * read from: worked out again here, the line and the decision would be two answers to one
     * question. Said in groups, because a body that asks whether a value is one of two cases out of
     * four tells the four apart as two groups.
     *
     * @param untouched what is said where the body sends every class one way
     */
    private static void widerThanToldApart(StringBuilder out, PartitionEvidence.AxisCoverage axis,
                                           List<ReaderDisposition.Wider> wider, Page page,
                                           Message untouched) {
        for (ReaderDisposition.Wider each : wider) {
            if (!each.axis().at().equals(axis.at())) {
                continue;
            }
            noted(out, page, each.groups() <= 1 ? untouched
                    : new ReportMessage.ToldApartInGroups(axis.name(), axis.classes().size(),
                            each.groups()));
        }
    }

    /**
     * The handles each rule that composed a position's classes offers, one entry per rule.
     *
     * <p>Grouped by the rule and not by the reading. What tells two readings apart is which of them
     * divided what, and that is a fact about the readings; what a reader is sent to is the rule the
     * author wrote, and a sentence per reading of it is the same rule said as many times as this
     * compiler happened to meet it.
     *
     * <p>In the order the rules were read, which is the order the axis holds them in. An order of
     * this method's own would be a second answer to a question the reading already settled.
     */
    private static List<Set<RuleCitation>> dividedBy(PartitionEvidence.AxisCoverage axis) {
        Map<RuleRef, Set<RuleCitation>> byRule = new LinkedHashMap<>();
        for (RuleEvidenceOrigin origin : axis.divides()) {
            byRule.computeIfAbsent(origin.rule(), _ -> new LinkedHashSet<>()).add(origin.cited());
        }
        return List.copyOf(byRule.values());
    }

    /** The lines one behavior met, or none where the measure could not be made. */
    private static List<BorderAssessment> linesOf(Measure<List<BorderAssessment>> read) {
        return read == null ? List.of() : read.made().orElse(List.of());
    }

    /** One finding with where this report shows it, and the input of a row offered for it. */
    private static ReportedFinding reported(Compilation compilation, String module,
                                            Adequacy.Finding finding, Offering offered) {
        return new ReportedFinding(finding,
                Adequacy.placeOf(compilation.db(), module, finding), inputOffered(offered, finding));
    }

    /**
     * The input of the row this run offers for what {@code finding} is about, or null where nothing
     * is offered for it.
     *
     * <p>Asked of the offering and of nothing else. What is composed for a thing and what goes out
     * for it are two answers — the reduction drops a row another one already answers for — so the
     * one a reader may be sent to is the offering's.
     *
     * <p>Asked of every finding about an obligation rather than of the one kind that has an input
     * to name. Which obligations a row has a nameable input for is the offering's answer, and a
     * reader picking the kinds here would be deciding it a second time.
     */
    private static InputOfARowForALine inputOffered(Offering offered, Adequacy.Finding finding) {
        return offered == null || !(finding.about() instanceof About.OfAnObligation owed) ? null
                : offered.shownAt(owed.obligationIdentity());
    }

    /**
     * What the module's declarations are short of, under the declaration that wrote the rule.
     *
     * <p>Under the declaration and not under a behavior, because that is where an author fixes it. A
     * line an {@code invariant} drew is a fact about the type — whether a row standing at the
     * boundary of {@code UserId} is believed is a question about {@code UserId} — and it is met by a
     * row written anywhere the type is carried. Printed under a behavior, it would have to be
     * printed under whichever one a walk reached first, and an author sent there would be sent to a
     * body that says nothing about the length of a user id (issue #1062).
     *
     * <p>The two points against the line and no others. What a row well inside the border shows is
     * about the region of one position, so it stays with that position's behavior — which is why
     * this block holds one kind of line and the block above still holds both.
     *
     * <p>After the behaviors, so that a reader who has just read what each body is short of reads
     * what the model itself is short of once.
     */
    private void declared(StringBuilder out, ModuleReport module, Page page,
                          PublishedRuleHandle.WhereARuleIs places, MarksWritten marks) {
        // What the declarations are owed, folded the way a behavior's own account is and by the same
        // fold. Here rather than in the blocks above, because that is where the work is: a line a
        // `data` clause drew is owed once for the module, and a behavior carrying the type is short
        // of nothing on its account. And the lines themselves counted here, each once, for the same
        // reason: a behavior's `borders` are the lines its own rules drew.
        List<Adequacy.DeclaredDebt> debts = module.debts();
        List<Adequacy.DeclaredLine> lines = module.declaredLines();
        ObligationSummary<Adequacy.DeclaredDebt> account =
                ObligationSummary.of(debts, each -> each.debt().owed());
        boolean counted = !debts.isEmpty() || !lines.isEmpty()
                || !module.declaredExclusions().isEmpty();
        WeakeningSet went = module.declarationsWeakenedBy();
        // A heading wherever something is said under it. A reading that went without and found
        // nothing owes no count, since nothing was found is not nothing is owed: the heading then
        // says only whose account the lines under it are of, and not how many it holds.
        if (counted || !went.isEmpty()) {
            out.append("  ").append(counted
                    ? DisplayColumns.padRight(page.say(new ReportMessage.Declarations()), 15)
                    + page.say(new ReportMessage.BorderCounts(lines.size(),
                            account.met().size() + "/" + account.counted()))
                    + refuted(account, page)
                    : page.say(new ReportMessage.Declarations())).append(NEW_LINE);
            wentWithout(out, "      ", went, page);
        }
        // Every obligation the count holds and no row is at, so that the difference between the two
        // numbers is a difference a reader can walk. A point nobody can say is missed is not a gap
        // and is under no finding, and this is the only place it can be said at all.
        //
        // Every one of them and not the ones whose question this block finds interesting. What a
        // reader does is walk from a number to the work it names, so an obligation inside the
        // denominator with no line under it is a difference nothing can be done about — which holds
        // of a point nobody read as much as of one nothing could show writable.
        // And the declarations' own points the rules leave no value at, said the same way as a
        // behavior's: counted, answered, and nothing for anybody to write.
        for (Adequacy.DeclaredDebt each : account.refuted()) {
            noted(out, page, cannotBeWritten(pointOf(each,
                    RuleHandleProse.said(each.debt().describe(places), page.rendering(),
                            page.language(), null))));
            readings(out, module.apart(), each.debt(),_ -> true, at -> whatWasTried(
                    each.debt().owedAt(at).searches(),
                    module.owedByDeclarations().conditionPlaces().along(at.saidOnTheWay()),
                    page, null, places),
                    Map.of(), page, null);
        }
        for (Adequacy.DeclaredDebt each : account.undecided()) {
            for (Message said : undecidedBecause(each.debt().owed().disposition(),
                    pointOf(each, RuleHandleProse.said(each.debt().describe(places), page.rendering(),
                            page.language(), null)), page)) {
                out.append("      ? ").append(page.say(said)).append(NEW_LINE);
            }
            readings(out, module.apart(), each.debt(),_ -> true, at -> whatWasTried(
                    each.debt().owedAt(at).searches(),
                    module.owedByDeclarations().conditionPlaces().along(at.saidOnTheWay()),
                    page, null, places),
                    Map.of(), page, null);
        }
        for (CoveredOnlyByRowsThatDoNotHold.Covered<Adequacy.DeclaredDebt> covered
                : CoveredOnlyByRowsThatDoNotHold.debtsOf(debts)) {
            Message point = pointOf(covered.obligation(),
                    RuleHandleProse.said(
                            covered.obligation().debt().describe(places), page.rendering(),
                            page.language(), null));
            String rows = rowsThatDoNotHold(covered.by(), module.owedByDeclarations().rowPlace(),
                    page, null);
            onlyRowsThatDoNotHold(out, marks, covered.by(), page,
                    new ReportMessage.OnlyARowThatDoesNotHoldIsAtThe(point, rows),
                    new ReportMessage.OnlyRowsThatDoNotHoldAreAtThe(point, rows));
        }
        // And the points no row is owed at that are the declarations' fact, once each, in the words a
        // behavior's own are said in. They are not obligations and are in neither number above.
        // A line with no level in the declaration's words is named by its rule, as a debt on it is;
        // and what settled the point besides the line is named after the rule, since a point the
        // bound leaves out on its own and the same point a record's clause empties as well are two
        // facts.
        for (Adequacy.DeclaredExclusion each : module.declaredExclusions()) {
            String rule = RuleHandleProse.said(each.read().describe(places), page.rendering(),
                    page.language(), null) + page.say(each.stoppedAt());
            String role = each.role().name();
            Message why = whyNotOwed(each.point().reason());
            noted(out, page, each.namesItsLevel()
                    ? new ReportMessage.NoPointIsOwed(role, each.whichSide(), each.said(), rule,
                            why)
                    : new ReportMessage.NoPointOfTheRuleIsOwed(role, each.whichSide(), rule, why));
        }
        // The roles a line has no point in, which its own rule settles alone.
        for (Adequacy.DeclaredLine each : lines) {
            String rule = RuleHandleProse.said(each.read().describe(places), page.rendering(),
                    page.language(), null);
            each.noPoint().forEach((role, none) -> noted(out, page, each.namesItsLevel()
                    ? new ReportMessage.NoPointExists(role.name(), each.said(), rule,
                            whyNoPoint(none.why()))
                    : new ReportMessage.NoPointOfTheRuleExists(role.name(), rule,
                            whyNoPoint(none.why()))));
        }
        Map<String, List<Adequacy.Finding>> byDeclaration = new LinkedHashMap<>();
        for (ReportedFinding each : module.declarations()) {
            byDeclaration.computeIfAbsent(each.finding().named(), _ -> new ArrayList<>())
                    .add(each.finding());
        }
        byDeclaration.forEach((_, findings) -> {
            out.append("  ").append(page.say(findings.getFirst().subject().told()))
                    .append(NEW_LINE);
            for (Adequacy.Finding f : findings) {
                if (f.about() instanceof About.APointOfADeclaredBorder(var owed)) {
                    // What the point asks, in its own words. A point against the line names a value
                    // and a point beside it names a run, and a sentence that wrote `=` for both said
                    // a run was one value.
                    marked(out, f, page, new ReportMessage.NoRowIsAtThe(
                            pointOf(owed, page.say(owed.debt().id().toldWithoutAPlace()))));
                }
            }
        });
    }

    /**
     * One point of a declaration's line, as a sentence names it.
     *
     * <p>Two shapes, and which it is is the debt's answer rather than a reading of the words. A
     * point on a quantity the declaration has a name for says what a row there has to do and then
     * which rule drew the line; a point on a line between two positions has no such quantity — the
     * level is a distance from the other position, which is a reading's name for it — so the line
     * and the role on it is the whole of what there is to say (issue #1251).
     */
    private static Message pointOf(Adequacy.DeclaredDebt owed, String rule) {
        return owed.namesItsQuantity()
                ? new ReportMessage.DeclaredPointAt(owed.debt().role().name(),
                        owed.debt().whichSide(), owed.said(), rule)
                : new ReportMessage.DeclaredPointOf(owed.debt().role().name(), rule);
    }

    /** This report with only the modules and behaviors the caller asked about. A name that matches
     * nothing leaves an empty report rather than the whole one. */
    public AdequacyReport only(String module, String behavior) {
        List<ModuleReport> kept = new ArrayList<>();
        WeakeningSet overall = WeakeningSet.none();
        for (ModuleReport m : modules) {
            if (module != null && !module.equals(m.module())) {
                continue;
            }
            List<BehaviorReport> behaviors = behavior == null ? m.behaviors()
                    : m.behaviors().stream().filter(b -> behavior.equals(b.name())).toList();
            // What a filtered report says is about what it shows, and nothing here arranges that.
            // The reasons are what the behaviors shown went without, so dropping a behavior drops
            // what only it carried and keeps what a whole source cost every one of them. That was a
            // filter over a list of the module's own, which is a second statement of who a reason
            // counts against — asked of the reason where it belongs (issue #996).
            // What the module's declarations are short of, kept where a behavior that is shown
            // carries the line. A line an `invariant` drew is not any behavior's, and it is
            // discharged by a row written for any behavior carrying the type — so it is work the
            // reader of this report can do, and a verdict that kept a line none of the behaviors
            // shown carries would be a verdict about what the reader cannot see.
            // And the debts those behaviors carry, for the same reason and by the same question:
            // a verdict about a line none of them carries is a verdict about what the reader
            // cannot see.
            Set<String> names = behaviors.stream().map(BehaviorReport::name)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            // And the account of what its declarations are owed, as a reader shown these behaviors
            // is owed it. Which parts of it that is is the account's own answer: a debt none of them
            // carries and a reading none of them made are both about what this reader cannot see,
            // and deciding that here would be this view working out what an account means.
            ModuleReport one = new ModuleReport(m.module(), m.declaredIn(), behaviors,
                    carriedBy(m.declarations(), behaviors),
                    // The debts narrow with the behaviors shown; the places do not. A filtered view
                    // shows fewer debts and the conditions under the ones it does show are the same
                    // conditions, so narrowing the places would be one going missing from a
                    // sentence the view still writes.
                    new DeclarationsShown(m.owedByDeclarations().owed() == null ? null
                            : m.owedByDeclarations().owed().keptFor(names),
                            m.owedByDeclarations().conditionPlaces(),
                            m.owedByDeclarations().rulePlaces(),
                            m.owedByDeclarations().rowPlaces()),
                    m.apart(),
                    // A row about a helper is a row of no behavior, so a reader who named one is
                    // shown none of them.
                    behavior == null ? m.helpers() : List.of());
            kept.add(one);
            overall = overall.union(one.weakenedBy());
        }
        return new AdequacyReport(schemaVersion, compilerVersion, overall, List.copyOf(kept));
    }

    /** How many rows are recorded and waiting for a {@code let}, across everything reported.
     *
     * <p>Reported and never gated on. Waiting is the normal state of a model being written, and a
     * build that refused one would refuse the practice of recording what an injected behavior owes. */
    public int pendingRows() {
        return modules.stream().flatMap(m -> m.behaviors().stream())
                .map(BehaviorReport::pending)
                .filter(OptionalInt::isPresent)
                .mapToInt(OptionalInt::getAsInt).sum();
    }

    /**
     * Everything the measures found, across everything reported.
     *
     * <p>What the declarations are short of as well as what the bodies are. A line an
     * {@code invariant} drew is not any behavior's, and a walk over the behaviors alone left it out
     * of the verdict — so a report printed a gap and said the rows covered the model under it
     * (issue #1062).
     */
    public List<Adequacy.Finding> findings() {
        return Stream.concat(
                        modules.stream().flatMap(m -> m.behaviors().stream())
                                .flatMap(b -> b.findings().stream()),
                        modules.stream().flatMap(m -> m.declarations().stream())
                                .map(ReportedFinding::finding))
                .toList();
    }

    /**
     * The rows that do not hold, across every behavior reported.
     *
     * <p>Not part of {@link #adequacy()}. Whether the rows cover what the model owes and whether
     * they hold are two questions, and a row that does not hold is evidence of what it went
     * through all the same; the verdict answers the first and this answers the second, and a
     * report says both.
     */
    public List<RowOutcome> rowsThatDoNotHold() {
        return modules.stream().flatMap(m -> m.behaviors().stream())
                .flatMap(b -> b.rowsThatDoNotHold().stream()).toList();
    }

    /** The rows about helpers that do not hold, across everything reported. Beside {@link
     *  #rowsThatDoNotHold}, which is of the rows a behavior's measures read. */
    public List<HelperRowOutcome> helperRowsThatDoNotHold() {
        return modules.stream().flatMap(m -> m.helpers().stream())
                .flatMap(helper -> helper.ended(HelperRowOutcome.Ended.FAILED).stream()).toList();
    }

    /** The findings a build is entitled to refuse: a measure came to an answer and the answer was
     *  that something the rows are asked for is not there. */
    public List<Adequacy.Finding> adequacyGaps() {
        return findings().stream().filter(Adequacy.Finding::isAdequacyGap).toList();
    }

    /**
     * The behaviors whose body was left unread for their author to change ({@link
     * ToBeChangedFirst}), in the order they are reported.
     *
     * <p>No gap of the model and no part of what {@link #adequacy()} is decided by beyond what the
     * measures of the body went without: nothing was shown of them either way. Held apart so that
     * a run refusing what is not covered can refuse what nobody looked at for this.
     */
    public List<String> leftToBeChanged() {
        return modules.stream().flatMap(module -> module.behaviors().stream()
                        .filter(behavior -> behavior.leftToBeChanged().figure().isPresent())
                        .map(behavior -> module.module() + "." + behavior.name()))
                .toList();
    }

    /**
     * Whether the rows meet what the account asks of them.
     *
     * <p>Derived on every call rather than held, because {@link #only(String, String)} makes a report
     * of part of this one and a verdict about the whole would be a verdict about behaviors that report
     * does not show.
     *
     * <p>A gap is answered before anything about how much was measured: one is enough, whatever else
     * could not be measured, which is what {@link AdequacyStatus#NOT_SATISFIED} says it means. That
     * order is the whole of what a gap and a doubt are: {@code NOT_SATISFIED} is something shown and
     * {@code UNDETERMINED} is the absence of a showing, so a point nobody could decide does not
     * weaken a gap somebody found.
     *
     * <p><b>And an obligation nobody could decide is read from the obligation.</b> What the readings
     * came to is one of the two answers a point stands on; whether anything showed a row could be
     * written there is the other, and a verdict resting on the first alone called a model satisfied
     * over a point where every row was read, none was at it, and nothing could say whether one could
     * be (issue #1249). Which obligations the verdict is about is {@link #requiredObligations()},
     * and this reads the standing of each of them.
     *
     * <p>No measure to be short of is not a doubt. A model nothing can be refused about — every
     * measure it reads inapplicable — has been asked and has nothing to answer
     * for, so it is satisfied rather than undetermined; {@code undetermined} is for a measure that
     * could have found a gap and was not made. Answered the other way, this reported a doubt nobody
     * could act on and no row could settle, and it was doing it on the strength of a list that had
     * dropped exactly the measures nobody was going to make (issue #955).
     */
    public AdequacyStatus adequacy() {
        if (!adequacyGaps().isEmpty()) {
            return AdequacyStatus.NOT_SATISFIED;
        }
        // Asked of the uncertainties themselves rather than of the measures a second time. A
        // measure short of anything leaves an entry there and a measure complete in every part
        // leaves none, so the two questions have one answer — worked out twice, they are two that
        // can differ, and a report saying it is undetermined while naming nothing that holds it
        // open is what that difference looks like.
        return unresolved().isEmpty() ? AdequacyStatus.SATISFIED : AdequacyStatus.UNDETERMINED;
    }

    /**
     * What this scope found and what it has not answered, as one value and before either is
     * ranked.
     *
     * <p>Where a question about the entries themselves is asked. The verdict outranks: a scope with
     * a gap is refused and {@link #whatKeepsTheVerdictOpen()} is then empty, which is right for a
     * reader of that verdict and wrong for anyone asking what the analysis came to
     * ({@link AdequacyAssessment}).
     */
    public AdequacyAssessment assessment() {
        return new AdequacyAssessment(adequacyGaps(), unresolved());
    }

    /**
     * What the verdict is open on: what the things it rests on went without, and the ones nobody
     * made.
     *
     * <p>Read from the same three lists {@link #adequacy()} is decided by, and never from
     * {@code weakenedBy}. What left this whole report weaker than it looks and what holds this
     * verdict open are not one set: a measure no answer here rests on may be as partial as it
     * likes without the verdict being any less settled, and the report says so of itself either
     * way. Taken from the wider list, a reader would be shown causes that no answer here rests on.
     *
     * <p>A set and so counted once per fact, however many measures went without it. One rule this
     * compiler could not read is one thing to tell a person whichever measure noticed, and counting
     * the measures would be counting the paths a fact arrived by ({@link WeakeningSet}).
     *
     * <p><b>Empty where the verdict is settled, and that is what the name says.</b> A gap outranks
     * everything about how much was measured, so a refused build has an answer and is open on
     * nothing — whatever else about it went unmeasured, which the measures themselves say. Answered
     * the other way, this said a settled verdict was held open by something; asked only where a
     * reader was rendering, the same report came to one answer on the page and another in the
     * document.
     */
    public List<AdequacyUncertainty> whatKeepsTheVerdictOpen() {
        // The verdict written out rather than asked for, which is the same answer and one walk
        // instead of two: with no gap a scope is undetermined exactly when this is not empty, so
        // the empty list is what both of the other two verdicts come to anyway. Asked as
        // `adequacy() == UNDETERMINED`, the entries are built once to answer that and again to
        // return them.
        return adequacyGaps().isEmpty() ? unresolved() : List.of();
    }

    /**
     * Everything this scope has not answered, whatever its verdict makes of them.
     *
     * <p>Beneath the ranking and read by both sides of it. A scope with a gap is refused and shows
     * none of these to a reader of its verdict, and the entries are there either way — a module
     * whose bodies were never made is short of them beside a sibling the rows refuse, and the two
     * facts are about different things.
     */
    private List<AdequacyUncertainty> unresolved() {
        // The facts first, folded once. Two measures that went without the same thing went without
        // one thing, and putting them together is what says so.
        WeakeningSet facts = WeakeningSet.none();
        List<AdequacyUncertainty> rest = new ArrayList<>();
        for (Owned<Measurement<?>> each : requiredSupport()) {
            facts = facts.union(each.value().weakening());
            unresolvedBy(rest, each.subject(), each.value());
        }
        for (Owned<Measure<?>> each : requiredEvidence()) {
            facts = facts.union(each.value().weakening());
            if (each.value() instanceof Measurement<?> measured) {
                unresolvedBy(rest, each.subject(), measured);
            }
        }
        for (Owned<ObligationAssessment> each : requiredObligations()) {
            facts = facts.union(each.value().weakening());
            unresolvedBy(rest, each.subject(), each.value().disposition());
        }
        // And what is open about an obligation a measure counted in full: a class, a case or a
        // combination of classes no row can be shown writable at. Those obligations are findings
        // and nothing else holds them, so what is open about one is read off it — not off the
        // measures, which went without nothing — and said once per premise, however many
        // obligations rest on it.
        //
        // Once per premise by what it is, and not by everything it holds: two findings of one
        // behavior a showing stopped alike at two figures, or at two calls, are one thing open,
        // said once with both.
        Map<Object, AdequacyUncertainty> premised = new LinkedHashMap<>();
        for (Adequacy.Finding finding : findings()) {
            if (!finding.open().isEmpty()) {
                List<AdequacyUncertainty> open = new ArrayList<>();
                unresolvedBy(open, new Subject.OfABehavior(finding.named()),
                        new ObligationDisposition.Undecided(finding.open()));
                open.forEach(each -> premise(premised, each));
            }
        }
        // And of an arm, which is not a finding: an arm nobody can decide is named under its
        // count and is never refused over, so what holds it open is read off the arm's account.
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                if (behavior.branch() == null) {
                    continue;
                }
                for (ArmSummary arms : behavior.branch().measured().made().stream().toList()) {
                    for (ArmObligation.Counted arm : arms.undecided()) {
                        if (!arm.open().isEmpty()) {
                            List<AdequacyUncertainty> open = new ArrayList<>();
                            unresolvedBy(open, new Subject.OfABehavior(behavior.name()),
                                    new ObligationDisposition.Undecided(arm.open()));
                            open.forEach(each -> premise(premised, each));
                        }
                    }
                }
            }
        }
        rest.addAll(premised.values());
        List<AdequacyUncertainty> out = new ArrayList<>();
        facts.causes().forEach(each -> out.add(new AdequacyUncertainty.ByWeakening(each)));
        out.addAll(rest);
        return out;
    }

    /**
     * One more premise, kept once by what it is: a showing that stopped is put together with one
     * that stopped alike, at every figure and call either was stopped at, and the rest hold nothing
     * beside what they are.
     */
    private static void premise(Map<Object, AdequacyUncertainty> premised,
                                AdequacyUncertainty one) {
        if (one instanceof AdequacyUncertainty.ShowingStopped stopped) {
            premised.merge(stopped.fact(), stopped, (had, more) ->
                    ((AdequacyUncertainty.ShowingStopped) had)
                            .together((AdequacyUncertainty.ShowingStopped) more));
        } else {
            premised.putIfAbsent(one, one);
        }
    }

    /**
     * What one measurement leaves unanswered beside the facts it went without.
     *
     * <p>A {@code switch} over the states with no {@code default}, because this is the same question
     * {@link #adequacy()} asks of the same value and the two must not be able to answer differently.
     * Asked as "what did it go without", a measurement nobody made answered nothing while the
     * verdict over it stayed open — and the arm that says so is the one a fold would never reach.
     *
     * <p>The other three states need nothing here. A complete measurement opens nothing, and the
     * two that are short of something refuse an empty {@code WeakeningSet} at construction, so the
     * union above already holds at least one fact for each of them.
     */
    static void unresolvedBy(List<AdequacyUncertainty> out, Subject subject, Measurement<?> measured) {
        switch (measured) {
            case Measurement.NotMeasured<?> never ->
                    out.add(new AdequacyUncertainty.NotMeasured(subject, never.why()));
            case Measurement.Complete<?> _, Measurement.Partial<?> _,
                 Measurement.FailedToMeasure<?> _ -> { }
        }
    }

    /**
     * And what one obligation leaves unanswered, which is what it is undecided about.
     *
     * <p>Read from the disposition and never from the coverage beneath it. Those are two questions
     * and {@link #adequacy()} asks the first: whether a row can be written at a point is settled
     * from the coverage <em>and</em> what showed a row is writable, so three of the four ways an
     * obligation is undecided leave the coverage with nothing to have gone without. Asked of the
     * coverage, a point nothing could show a row for went unanswered and named nothing.
     *
     * <p>A reading that stopped adds nothing here, and that is not an omission: what it met is the
     * coverage's own {@code WeakeningSet}, which the union above already holds. Counted again it
     * would be one fact said twice, which is what a set is for.
     *
     * <p>{@code Undecided} refuses an empty list at construction and every arm below yields an
     * entry, so an obligation that is undecided cannot come back with nothing.
     */
    static void unresolvedBy(List<AdequacyUncertainty> out, Subject subject,
                         ObligationDisposition disposition) {
        if (!(disposition instanceof ObligationDisposition.Undecided undecided)) {
            return;
        }
        for (ObligationDisposition.Uncertainty each : undecided.because().written()) {
            switch (each) {
                case ObligationDisposition.Uncertainty.WhetherARowIsThere.ReadingsStopped _ -> { }
                // One opening, which says one reason. What the readings gave is a set, and asking
                // for it as one is where an opening with no room for the second says so.
                case ObligationDisposition.Uncertainty.WhetherARowIsThere.NothingWasRead it ->
                        out.add(new AdequacyUncertainty.NotMeasured(subject, it.why().asOne()));
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten.Stopped it ->
                        it.by().by().written().forEach(gap ->
                                out.add(new AdequacyUncertainty.ShowingStopped(subject, gap,
                                        it.by().readAt(gap))));
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten.NothingShowedIt _ ->
                        out.add(new AdequacyUncertainty.NothingShowedARowCanBeWritten(subject));
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten.TheWayThereMayStop
                        it -> out.add(new AdequacyUncertainty.TheWayThereMayStop(subject, it.at()));
                // One opening per premise, which is what a reader has to prove or answer; the
                // point is one of the obligations resting on it.
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten
                        .EveryRowReachesAnUnreachable it -> it.premises().forEach(premise ->
                        out.add(new AdequacyUncertainty.EveryRowReachesAnUnreachable(
                                subject, premise)));
            }
        }
    }

    /**
     * How much of that a figure of this compiler's stopped, and how much nothing was compared
     * against one for.
     *
     * <p>The question a reader of {@code undetermined} has. The word means a measure that could
     * have found a gap and was not made, which is as true of a space too large to walk as of a rule
     * this compiler has no reading for — and the first is a figure while nothing anybody writes
     * reaches the second. Told apart nowhere, a person reading a model that forks on a list it
     * computed was left to work out for themselves that measuring again would find exactly the same
     * thing.
     *
     * <p>Split on the figures each fact carries and not on how a wider run would meet it. The line
     * under each one names the figures, and a count of figures a line then names none of would
     * send a reader looking for them; and no option of this compiler sets a figure, so the split
     * offers no run to ask for.
     *
     * <p>Counted over the facts and not over the words a document writes for them. Two facts a
     * document calls the same thing can differ here — a pattern too large to build and a rule about
     * a value made from this one are both {@code rule_unread} — so a count taken off the printed
     * words would be a count of something else.
     *
     * @param atAFigure  how many of them a figure of this compiler's stopped, each named under it
     * @param atNoFigure how many nothing was compared against a figure for. Not "how many it had
     *                   no reading for": a measure nobody made and a point nothing showed a row
     *                   writable at are both here and neither is a reading. Which kind of thing
     *                   each was, is what the kind beside it says
     */
    public record HeldOpen(int atAFigure, int atNoFigure) {

        /** Whether there is anything to say, which is whether anything is open at all. */
        public boolean isEmpty() {
            return atAFigure == 0 && atNoFigure == 0;
        }
    }

    /** {@link #whatKeepsTheVerdictOpen()}, split by whether a figure of this compiler's stopped
     *  it. */
    public HeldOpen heldOpen() {
        int atAFigure = 0;
        int atNoFigure = 0;
        for (AdequacyUncertainty each : whatKeepsTheVerdictOpen()) {
            if (each.figures().isEmpty()) {
                atNoFigure++;
            } else {
                atAFigure++;
            }
        }
        return new HeldOpen(atAFigure, atNoFigure);
    }

    /**
     * {@link #whatKeepsTheVerdictOpen()} in the order the document writes them in, which is the
     * order the page says them in, one line each.
     *
     * <p>The facts are a set, so the order they come in is no order at all; this is the one the
     * document's openings sort in, so the page and the document list them alike.
     *
     * <p>Two that the document writes alike are one rule of a helper read at two calls, which the
     * page tells apart by those. They stand by which copies they were read in.
     */
    List<AdequacyUncertainty> whatKeepsTheVerdictOpenInOrder(
            SourceRendering rendering, PublishedRuleHandle.WhereARuleIs places) {
        DocumentSources sources = new DocumentSources(rendering);
        // Without where a fact was met: the order reads the kind, the reason, the sensitivity and
        // what it is about, so walking every behavior for the rest would be work nobody reads.
        Map<ModelOccurrence, CopyShown> copies = everyCopyShown();
        return PublicationOrders.WHAT_HOLDS_A_VERDICT_OPEN.arrangeBy(
                whatKeepsTheVerdictOpen().stream()
                        .sorted(Comparator.comparing(it -> whichCopies(it, copies))).toList(),
                it -> openingOf(it, sources, places, Map.of()));
    }

    /** Which copies {@code each} was read in and the figures it stopped at there, as what tells it
     *  from another at the same place. */
    private static String whichCopies(AdequacyUncertainty each,
                                      Map<ModelOccurrence, CopyShown> copies) {
        StringBuilder which = new StringBuilder();
        for (ModelOccurrence copy : readAt(each, Map.of())) {
            for (CallSite call : callsAt(copies, copy).calls()) {
                which.append(StepIdentity.inWords(call.step())).append(" / ");
            }
            which.append("; ");
        }
        return which.append(each.figures()).toString();
    }

    /** The same, for a reader holding no places of its own. */
    List<AdequacyUncertainty> whatKeepsTheVerdictOpenInOrder(SourceRendering rendering) {
        return whatKeepsTheVerdictOpenInOrder(rendering, rulePlaces());
    }

    /**
     * Every rewrite this report holds that was left open, in the words a page says it in.
     *
     * <p>Gathered from every page rather than the one an entry is about: an entry that holds a
     * verdict open names the rewrite and not the page it was found on. Keyed by the subject the
     * entry carries, module and all, and said by the page's own saying of it, so the two lines of
     * one rewrite cannot differ.
     */
    private Map<Subject.OfAReplacement, String> everyUndecidedRewriteSaid(Page page) {
        Map<Subject.OfAReplacement, String> out = new LinkedHashMap<>();
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                Map<Replacement, String> said = behavior.rewritesSaid(module.module(),
                        module.declaredIn(), page);
                for (ReplacementEvidence.Rewrite each
                        : undecidedRewrites(behavior.evidence().replacement())) {
                    out.put(new Subject.OfAReplacement(module.module(),
                                    new ObligationIdentity.OfAReplacement(behavior.name(),
                                            each.replacement())),
                            said.get(each.replacement()));
                }
            }
        }
        return out;
    }

    /**
     * Every copy of a helper this report's pages name, with the calls it was made at.
     *
     * <p>Gathered from every page rather than the one an entry is about: an entry that holds a
     * verdict open names a rule or a point and not the page it was found on, and a copy one page
     * names is the same copy on any other.
     */
    private Map<ModelOccurrence, CopyShown> everyCopyShown() {
        Map<ModelOccurrence, CopyShown> out = new LinkedHashMap<>();
        for (ModuleReport module : modules) {
            out.putAll(module.owedByDeclarations().conditionPlaces().copies());
            for (BehaviorReport behavior : module.behaviors()) {
                out.putAll(behavior.conditionPlaces().copies());
            }
        }
        return out;
    }

    /**
     * How a reader is sent to each point whose rule the author wrote and did not name: the handle
     * the border section of the behavior writes for it, chosen the one way
     * {@link BorderObligationPointAssessment#handle} chooses it.
     *
     * <p>A point of a comparison in a body is told apart from the others by the behavior and the
     * place of its comparison, and the line the point is on says neither.
     *
     * <p>Only for the points asked for: choosing a handle weighs every reading's citation of the
     * point, and a model has far more points than the few that hold a verdict open.
     */
    private Map<BorderObligationPoint, PublishedRuleHandle> handlesOfWrittenPoints(
            PublishedRuleHandle.WhereARuleIs places, Set<BorderObligationPoint> wanted) {
        Map<BorderObligationPoint, List<BorderObligationPointAssessment>> assessed =
                new LinkedHashMap<>();
        for (BorderObligationPointAssessment point : everyAssessedPoint()) {
            if (wanted.contains(point.point())
                    && point.point().line().provenance() instanceof RuleRef.Written) {
                assessed.computeIfAbsent(point.point(), _ -> new ArrayList<>()).add(point);
            }
        }
        Map<BorderObligationPoint, PublishedRuleHandle> out = new LinkedHashMap<>();
        assessed.forEach((point, each) ->
                out.put(point, BorderObligationPointAssessment.handleOf(each, places)));
        return out;
    }

    /**
     * Where each point a behavior is owed was read: every copy any reading of its line was made in.
     *
     * <p>Every reading, which is what an entry open on all of them is about. A showing that
     * stopped says which of them stopped ({@link AdequacyUncertainty.ShowingStopped#readAt}).
     */
    private Map<BorderObligationPoint, ModelOccurrences> whereEachPointIsRead() {
        Map<BorderObligationPoint, ModelOccurrences.Gathering> gathering = new LinkedHashMap<>();
        for (BorderObligationPointAssessment point : everyAssessedPoint()) {
            ModelOccurrences.Gathering readAt = gathering.computeIfAbsent(point.point(),
                    each -> new ModelOccurrences.Gathering());
            point.readingsInSteadyOrder().forEach(
                    where -> readAt.add(point.met().get(where).readAt()));
        }
        Map<BorderObligationPoint, ModelOccurrences> out = new LinkedHashMap<>();
        gathering.forEach((point, readAt) -> out.put(point, readAt.gathered()));
        return out;
    }

    /**
     * Every point any behavior of this report is owed, in the order the behaviors are written.
     *
     * <p>A point of a module's declaration is owed to the declaration and not to a behavior, so it
     * is not here ({@link Adequacy.DeclaredDebt}).
     */
    private List<BorderObligationPointAssessment> everyAssessedPoint() {
        List<BorderObligationPointAssessment> out = new ArrayList<>();
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                if (behavior.partition() != null) {
                    out.addAll(behavior.account());
                }
            }
        }
        return out;
    }

    /**
     * The copies what {@code unanswered} is about was read in, where it is a rule or a point.
     *
     * <p>A showing that stopped carries the readings whose searches stopped, and those are the
     * copies: a point read at three calls and stopped at one was not stopped at the other two.
     * Anything else open at a point is open on every reading of it — nothing showed a row at any
     * of them — so those are every copy the point was read in.
     */
    private static ModelOccurrences readAt(
            AdequacyUncertainty unanswered,
            Map<BorderObligationPoint, ModelOccurrences> pointsReadAt) {
        if (unanswered instanceof AdequacyUncertainty.ShowingStopped stopped) {
            return stopped.readAt();
        }
        return switch (unanswered.subject()) {
            case Subject.AtARule it -> it.question().readAt();
            case Subject.AtAPoint it ->
                    pointsReadAt.getOrDefault(it.point(), ModelOccurrences.NONE);
            case Subject.OfAModule _, Subject.OfABehavior _, Subject.OfASource _,
                 Subject.OfARow _, Subject.AtASpelledPosition _, Subject.AtAPosition _,
                 Subject.AtAnInput _, Subject.AtABorder _, Subject.OfAMeasure _,
                 Subject.OfAnAxisMeasure _, Subject.AtAFork _, Subject.AtAnArm _,
                 Subject.OfAReplacement _ -> ModelOccurrences.NONE;
        };
    }

    /**
     * What the verdict rests on that is not a measure of the model: the reading of the rows.
     *
     * <p>Every domain measure below is counted over the rows, so how far they were read is what
     * each of those answers is worth. A measure of the model that found no gap over rows that did
     * not all come back has found that no gap is <em>visible</em>, which is not the same answer and
     * is the one a verdict cannot be settled by.
     *
     * <p>Required whether or not any domain measure applies, which is where the two differ. "No
     * measure to be short of is not a doubt" is about the model: a behavior nothing can be refused
     * about has been asked and has nothing to answer for (issue #955). Its rows were still
     * read or not read, and that is a separate fact — a module every measure of which is
     * inapplicable and whose one row did not come back is undetermined, and every one of those
     * measures is entitled to say it went without nothing (issue #996).
     *
     * <p><b>Except where the build does not read rows at all.</b> That is not a reading that fell
     * short; it is this build saying it makes no measurement over rows, and every measure over them
     * says so too — so what holds such a verdict open is those measures, each on its own account.
     * Held open here as well, a build that measures nothing would be undetermined about a model
     * nothing can be refused about, which is the answer #955 took out.
     */
    private List<Owned<Measurement<?>>> requiredSupport() {
        List<Owned<Measurement<?>>> support = new ArrayList<>();
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                Measurement<?> reading = behavior.reading().measured();
                if (!(reading instanceof Measurement.NotMeasured<?>)) {
                    support.add(new Owned<>(new Subject.OfAMeasure(module.module(),
                            behavior.name(), MeasureWord.READING), reading));
                }
            }
        }
        return support;
    }

    /**
     * The measures of the model this verdict rests on: the ones that could find a gap a build
     * refuses over.
     *
     * <p>Whether a measure was made, and how much of it, is the measurement's own answer and is
     * read from it. Which measures are here is this list: every one of them finds something a row
     * is owed at, so a verdict rests on all of them.
     *
     * <p>Each entry used to be guarded by asking a kind whether it was about an obligation, which
     * answered yes for every kind anybody asked — the guard was the list said twice, and the second
     * saying was a classification kept beside the subjects that own it. Read as "everything that
     * was measured" instead, a verdict was undetermined for a position nobody had classified where
     * no row was owed at one, and settled while a position it did owe rows at went unread; what
     * keeps that from coming back is that a measure finding nothing anybody is held to has no entry
     * written here.
     *
     * <p>Whether a measure applies at all is the measure's own answer, and never the shape of what
     * came back. A behavior with no body has no arms, and a position whose rules the walk never
     * reached leaves no boundary behind — in both cases the numbers look exactly like a measure
     * that was made and found nothing, so a report reading them back would call the first adequate
     * and the second covered.
     */
    private List<Owned<Measure<?>>> requiredEvidence() {
        List<Owned<Measure<?>>> measures = new ArrayList<>();
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                // The cases of the signature.
                if (behavior.signature() != null) {
                    add(measures, new Subject.OfAMeasure(module.module(), behavior.name(),
                            MeasureWord.SIGNATURE), behavior.signature().counted());
                }
                if (behavior.branch() != null) {
                    add(measures, new Subject.OfAMeasure(module.module(), behavior.name(),
                            MeasureWord.BRANCH), behavior.branch().measured());
                }
                // Which rules of the decision the rows took. A reading that could place none of
                // the rows has every rule of the
                // body left as one a row may already take, and a verdict resting on the findings
                // alone would call the model satisfied over exactly the rules nothing read.
                if (behavior.evidence().decision() != null) {
                    add(measures, new Subject.OfAMeasure(module.module(), behavior.name(),
                            MeasureWord.DECISION), behavior.evidence().decision().took());
                }
                // Whether the rows tell the rewrites of the body apart. A rewrite left open is one
                // a row may already tell apart, and a verdict resting on the findings alone would
                // call the model satisfied over a rewrite nothing could decide about.
                if (behavior.evidence().replacement() != null) {
                    add(measures, new Subject.OfAMeasure(module.module(), behavior.name(),
                            MeasureWord.REPLACEMENT), behavior.evidence().replacement().measured());
                }
                if (behavior.partition() == null) {
                    continue;
                }
                // The measure answers for itself, and its entries answer for themselves. Read off
                // the entries alone, a measure that derived nothing contributed nothing and a
                // behavior whose every bound sits one type away from the position it takes came out
                // adequate on the strength of a measurement nobody made.
                //
                // The derivation of the lines, and not the derivation of the positions. A position
                // with a bound and no division — an `Int` a rule floors and nothing cuts — is an
                // ordinary shape whose boundary measure is made in full, and holding the verdict
                // open for it would say a model was unmeasured on the strength of the one measure
                // that was.
                // The lines, and what holding each of them against the lines beside it came to: two
                // questions over one reading, so one measure that is short where either of them is
                // ({@link BoundaryDerivation#of}).
                add(measures, new Subject.OfAMeasure(module.module(), behavior.name(),
                        MeasureWord.BOUNDARY), behavior.boundaryReadings());
                // What the rows reach of each position, which finds a class no row is in.
                //
                // The derivation as well as the positions it produced, the way the lines are asked
                // for above. Which positions there are to cover is the first half of the answer: a
                // reading that did not run out produced the axes it reached and no others, so
                // walking those alone leaves a position nobody could derive looking exactly like a
                // position with nothing to cover — and a verdict was satisfied by the classes
                // nobody had found yet. A behavior the reading proved
                // divides nothing answers {@code NotApplicable} and is dropped below, so this holds
                // nothing open that was never going to be measured.
                add(measures, new Subject.OfAMeasure(module.module(), behavior.name(),
                        MeasureWord.PARTITION), behavior.partition().partitioned());
                behavior.partition().axes().forEach(axis -> add(measures,
                        new Subject.OfAnAxisMeasure(module.module(), behavior.name(),
                                axis.at()), axis.reached()));
                // And of what this behavior is owed a row for, which is every point of it. A line
                // the declarations are owed is answered once for the module below, from every
                // reading of it, and is no part of this account: weighed here as well, a row
                // standing at it in one behavior would be weighed against another behavior having
                // no rows, and the verdict would hold open what the aggregation had settled.
                // One measurement per thing the behavior is owed a row for, since each of them is
                // an obligation: a place two of this body's rules drew a line at leaves a run owed
                // to each, and a verdict counting the role once would be short by the rest. How
                // many rows answer them is a different count and is the generator's.
                // All four of them, because all four are obligations: a build refusing over a
                // missing IN row and calling a model satisfied while the IN point could not be
                // measured would be answering two questions in one report.
                // A dropped axis is not asked after here. What it was carrying went with it and no
                // question stands for it, which is a fact about the measure's reading — so it
                // leaves the measure's own answer short of complete, and reading it back off the
                // list of what was dropped would be this report deciding a measure's status again.
            }
        }
        return measures;
    }

    /**
     * What the verdict rests on that is owed rather than measured: every obligation a row is owed
     * at.
     *
     * <p>Beside {@link #requiredEvidence()} and not among it, because an obligation's standing is a
     * fold of the readings and not a measurement ({@link ObligationCoverage}) — it has what it went
     * without and no status, so what "made in full" means of it is its own answer.
     *
     * <p>All four roles of a border, because all four are obligations. Which of them a verdict is
     * about used to be a bar's to select, and a verdict about part of the account is a verdict
     * about a question the account does not ask. What the model owes is settled where a border
     * decides whether to owe a point at all, which is where it stays.
     *
     * <p>One entry per thing a row is owed for, since each of them is an obligation: a place two of
     * a body's rules drew a line at leaves a run owed to each, and a verdict counting the role once
     * would be short by the rest. A behavior's own and its module's declarations' alike — the debts
     * and not their findings, since a line a row already stands at has no finding and a denominator
     * made of the findings is a denominator made of the gaps.
     */
    private List<Owned<ObligationAssessment>> requiredObligations() {
        List<Owned<ObligationAssessment>> owed = new ArrayList<>();
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                if (behavior.partition() == null) {
                    continue;
                }
                behavior.account().forEach(point -> owed.add(new Owned<>(
                        new Subject.AtAPoint(point.point()), point.owed())));
            }
            for (Adequacy.DeclaredDebt debt : module.debts()) {
                owed.add(new Owned<>(new Subject.AtAPoint(debt.debt().point()),
                        debt.debt().owed()));
            }
        }
        return owed;
    }

    /**
     * One measure's answer, where it is one the verdict is about.
     *
     * <p>{@link MeasurementStatus#NOT_APPLICABLE} is not. Nothing here was ever going to be measured
     * and no row anybody writes would change it, so counting it would leave every model undetermined
     * for having a behavior that answers a plain number. {@link MeasurementStatus#NOT_MEASURED} is
     * counted and is exactly what stops a verdict of satisfied: it is the case where a gap could have
     * been found and nobody looked.
     */
    private void add(List<Owned<Measure<?>>> measures, Subject subject, Measure<?> measure) {
        if (measure != null && !(measure instanceof Measure.NotApplicable<?>)) {
            measures.add(new Owned<>(subject, measure));
        }
    }

    /**
     * One thing the verdict rests on, together with what it is a thing about.
     *
     * <p>Handed over as a pair because the walk is where the second half is. A measurement carries
     * what it was waiting for and an obligation's disposition what is undecided about it; which
     * measure and which point they are of is known here, at the loop that reached them, and
     * nowhere afterwards. Passed on alone, they arrive at the reader as many facts a document
     * calls one thing and spells the same way (issue #1437).
     */
    private record Owned<T>(Subject subject, T value) {

        private Owned {
            if (subject == null || value == null) {
                throw new IllegalArgumentException("a thing the verdict rests on is about something");
            }
        }
    }

    // --- rendering --------------------------------------------------------------------------------

    /** The report a person reads, in the catalog's base language ({@link #human}). */
    public String humanInEnglish(SourceRendering rendering) {
        return human(rendering, Messages.BASE_LANGUAGE);
    }

    /**
     * The report as a person reads it, with the sources under the names {@code rendering} gives them.
     *
     * <p>The names are asked for rather than held. What a report is about is identified by whatever
     * the caller handed its sources over as — an index under a build, a document URI under an editor
     * — and what to call one of them is neither of those: it is the shortest thing that tells this
     * reader's files apart, so it is a fact about the set in front of them. A caller with no names to
     * give says so with {@link SourceNameResolver#identity}, and the ids stand for themselves.
     *
     * <p>And in the language {@code language} names, which the caller resolved for this reader. The
     * words are the catalog's; which lines are said, and in which order, is not a question of the
     * language ({@link Page}).
     */
    public String human(SourceRendering rendering, Locale language) {
        Page page = new Page(rendering, language);
        StringBuilder out = new StringBuilder();
        Map<BehaviorImplementation, Integer> counted = new EnumMap<>(BehaviorImplementation.class);
        for (BehaviorImplementation each : BehaviorImplementation.values()) {
            counted.put(each, 0);
        }
        MarksWritten marks = new MarksWritten();
        for (ModuleReport module : modules) {
            out.append(DisplayColumns.padRight(module.module(), 56)).append(' ')
                    .append(page.say(new ReportMessage.ModuleMeasurement(
                            measured(ReportMeasurement.statusOf(module.weakenedBy())))))
                    .append(NEW_LINE);
            for (BehaviorReport behavior : module.behaviors()) {
                counted.merge(behavior.implementation(), 1, Integer::sum);
                // A number where the rows were read, and what stopped them being read where they
                // were not. Written as `0` for both, this line said an author had written no row
                // for a behavior whose rows nobody had looked at.
                out.append("  ").append(DisplayColumns.padRight(behavior.name(), 24)).append(' ')
                        .append(DisplayColumns.padRight(
                                page.say(implemented(behavior.implementation())), 13))
                        .append(' ')
                        .append(page.say(behavior.rowCount().isPresent()
                                ? new ReportMessage.RowsAndPending(
                                        String.format(Locale.ROOT, "%-4d",
                                                behavior.rowCount().getAsInt()),
                                        Integer.toString(behavior.pending().getAsInt()))
                                : new ReportMessage.RowsNotRead()))
                        .append(NEW_LINE);
                signature(out, behavior, page);
                // Read once for every section that marks what rests on rows that do not hold.
                CoveredOnlyByRowsThatDoNotHold onlyBy = behavior.coveredOnlyByRowsThatDoNotHold();
                partition(out, behavior, module.apart(), module.declaredIn(), page,
                        behavior.rulePlace(),
                        onlyBy, marks);
                stops(out, behavior, module.declaredIn(), page);
                branch(out, module.module(), behavior, module.declaredIn(), page, onlyBy,
                        marks);
                decision(out, behavior, module.declaredIn(), page, onlyBy, marks);
                replacement(out, behavior, module.module(), module.declaredIn(), page);
                wentWithout(out, "    ", behavior.weakenedBy(), page);
                // Under the behavior it names, because a reason printed at the module's foot is
                // read as belonging to whichever behavior came last. That was survivable while the
                // only reasons naming one were rare; a position that could not be read is not.
                said(out, module.incompleteness().written().stream()
                        .filter(gap -> gap.fact().behavior()
                                .map(behavior.name()::equals).orElse(false))
                        .toList(), page);
            }
            for (HelperRows helper : module.helpers()) {
                helper(out, helper, page);
            }
            declared(out, module, page, module.owedByDeclarations().rulePlace(), marks);
            said(out, module.incompleteness().written().stream()
                    .filter(gap -> gap.fact().behavior().isEmpty()).toList(), page);
        }
        int total = counted.values().stream().mapToInt(Integer::intValue).sum();
        int implemented = counted.get(BehaviorImplementation.IMPLEMENTED);
        int unimplemented = counted.get(BehaviorImplementation.UNIMPLEMENTED);
        int injected = counted.get(BehaviorImplementation.INJECTION_TARGET);
        out.append(NEW_LINE).append(page.say(new ReportMessage.Tally(
                total == 1
                        ? new ReportMessage.OneBehaviorTallied(implemented, unimplemented, injected)
                        : new ReportMessage.BehaviorsTallied(total, implemented, unimplemented,
                                injected),
                pendingRows() == 1 ? new ReportMessage.OneRowWaitingForALet()
                        : new ReportMessage.RowsWaitingForALet(pendingRows()))))
                .append(NEW_LINE);
        // Last, and its own line. What the measurement managed is said above, per module; this is the
        // other question, and the two were one word until they disagreed in front of a reader.
        out.append(page.say(new ReportMessage.AdequacyVerdict(switch (adequacy()) {
            case SATISFIED -> new ReportMessage.Satisfied();
            case NOT_SATISFIED -> new ReportMessage.NotSatisfied();
            case UNDETERMINED -> new ReportMessage.Undetermined();
        }))).append(NEW_LINE);
        // And what it is open on, split by the one thing a reader of `undetermined` wants to know:
        // whether a figure of this compiler's is what stopped it. The word covers a space too large
        // to walk and a rule this compiler has no reading for alike, and the first is a figure the
        // line below names while nothing anybody writes reaches the second. No option sets those
        // figures, so the split is not offered as a run to ask for.
        //
        // Under the verdict and not under the measurement line above, because it is read from what
        // that verdict rests on. What left the whole report weaker than it looks is the other
        // question and is said per module, where the measures are.
        HeldOpen open = heldOpen();
        if (!open.isEmpty()) {
            // Read once for the lines below rather than per line: the places are a fold over every
            // page this report holds, and folding it again per opening is that walk once per thing
            // said about it. So are the calls each copy was made at, and the copies each point was
            // read in.
            PublishedRuleHandle.WhereARuleIs places = rulePlaces();
            Map<ModelOccurrence, CopyShown> copies = everyCopyShown();
            Map<BorderObligationPoint, ModelOccurrences> pointsReadAt = whereEachPointIsRead();
            Map<Subject.OfAReplacement, String> rewrites = everyUndecidedRewriteSaid(page);
            List<AdequacyUncertainty> opened = whatKeepsTheVerdictOpenInOrder(rendering, places);
            Set<BorderObligationPoint> openedPoints = new HashSet<>();
            for (AdequacyUncertainty each : opened) {
                if (each.subject() instanceof Subject.AtAPoint it) {
                    openedPoints.add(it.point());
                }
            }
            Map<BorderObligationPoint, PublishedRuleHandle> writtenPoints =
                    handlesOfWrittenPoints(places, openedPoints);
            out.append("  ").append(page.say(new ReportMessage.WhatKeepsItOpen())).append('\n');
            out.append("    ").append(DisplayColumns.padRight(
                            page.say(new ReportMessage.StoppedAtAFigureOfThisCompiler()), 36))
                    .append(String.format(Locale.ROOT, "   %3d", open.atAFigure())).append(NEW_LINE);
            out.append("    ").append(DisplayColumns.padRight(
                            page.say(new ReportMessage.StoppedAtNoFigure()), 36))
                    .append(String.format(Locale.ROOT, "   %3d", open.atNoFigure())).append(NEW_LINE);
            // And which they are. The counts alone told a reader how many things held the verdict
            // open and nothing about what they were, with no mark in the body to find them by; the
            // lines below name each one and say where it leaves them, both read from what the
            // measurement established rather than worked out again here.
            //
            // In the order the document writes them in. The facts are a set, so the order they
            // come in is no order at all, and the page and the document list them alike.
            for (AdequacyUncertainty each : opened) {
                // What it is about and what to do with it, and not the word the document writes
                // for the kind: those are for a consumer keyed on this report, and a person reading
                // a line is owed a sentence. What kind of thing it is comes out in what is said to
                // do about it, which is read from the same fact the word is.
                //
                // And the calls of a helper it was read at, after what it is about. One rule of a
                // helper read alike at two calls is one fact, and two facts at one rule and one
                // position read alike but for the calls.
                out.append("      ")
                        .append(said(each.subject(), page, places, rewrites, writtenPoints))
                        .append(inCopies(readAt(each, pointsReadAt), copies, page, null))
                        .append(" — ").append(next(each, page)).append(NEW_LINE);
            }
        }
        // What the mark above means, said by the report that wrote it. The count was said only by
        // `--strict`, on standard error, in a run a reader had to ask for — so a reader of the report
        // alone had a mark with nothing to read it by, and one who did ask got a number pointing at a
        // list with more entries in it than the number.
        //
        // What the mark means and not what a refusal decided. The two are printed one under the other
        // where a build asked to be strict and got a human report, and a legend repeating the verdict
        // would be the same sentence twice with nothing to tell a reader which surface said it.
        List<Adequacy.Finding> refused = adequacyGaps();
        if (!refused.isEmpty()) {
            out.append(page.say(refused.size() == 1 ? new ReportMessage.OneGapMarked()
                    : new ReportMessage.GapsMarked(refused.size()))).append(NEW_LINE);
        }
        // And whether the rows hold, which the verdict above does not answer. Last, because the
        // last lines are what a terminal or a build log leaves in front of a reader, and a report
        // ending on `satisfied` over a row that does not hold reads as examples that pass.
        List<RowOutcome> notHolding = rowsThatDoNotHold();
        List<HelperRowOutcome> ofHelpers = helperRowsThatDoNotHold();
        int notHoldingAtAll = notHolding.size() + ofHelpers.size();
        if (notHoldingAtAll > 0) {
            out.append(page.say(notHoldingAtAll == 1 ? new ReportMessage.OneRowDoesNotHold()
                    : new ReportMessage.RowsDoNotHold(notHoldingAtAll))).append(NEW_LINE);
            // With where each stopped. Not every one of them is a wrong answer: a row whose input
            // could not be built never applied the behavior, and is fixed somewhere else.
            for (RowOutcome row : notHolding) {
                WhereARowIs.Shown shown = WhereARowIs.Shown.of(row);
                out.append("  ").append(aRowSaid(RowRef.of(row), shown.at(), page, null))
                        .append(": ").append(page.say(shown.failed().said())).append(NEW_LINE);
            }
            for (HelperRowOutcome row : ofHelpers) {
                Citation at = Citation.of(row.at());
                out.append("  ").append(aRowSaid(
                        RowRef.of(row.helper(), row.at(), row.identity()), at, page, null))
                        .append(NEW_LINE);
            }
        }
        // Counted here as well as marked where each is, for a report narrowed to a behavior whose
        // own rows all hold: a row of another behavior can be all that covers one of its arms, and
        // then nothing above this line would say a row does not hold. The marks written, which is
        // what the sentence is about.
        int resting = marks.restingOnRowsThatDoNotHoldWritten();
        if (resting > 0) {
            out.append(page.say(resting == 1
                    ? new ReportMessage.OneObligationRestsOnRowsThatDoNotHold()
                    : new ReportMessage.ObligationsRestOnRowsThatDoNotHold(resting)))
                    .append(NEW_LINE);
        }
        return out.toString();
    }

    /** One helper rows are written about: how many there are and how they ended. Nothing of what
     *  they cover, a helper being owed no row. */
    private static void helper(StringBuilder out, HelperRows helper, Page page) {
        List<String> ended = new ArrayList<>();
        ended.add(page.say(new ReportMessage.HelperRowsHolding(
                helper.ended(HelperRowOutcome.Ended.HELD).size(), helper.rows().size())));
        int undecided = helper.ended(HelperRowOutcome.Ended.NOT_DECIDED).size();
        if (undecided > 0) {
            ended.add(page.say(new ReportMessage.HelperRowsNotDecided(undecided)));
        }
        int owing = helper.ended(HelperRowOutcome.Ended.STATES_NO_ANSWER).size();
        if (owing > 0) {
            ended.add(page.say(new ReportMessage.HelperRowsOwingAnAnswer(owing)));
        }
        out.append("  ").append(DisplayColumns.padRight(helper.helper(), 24)).append(' ')
                .append(DisplayColumns.padRight(page.say(new ReportMessage.AHelper()), 13))
                .append(' ').append(listed(page, ended)).append(NEW_LINE);
    }

    /** The end of a line of the page, as the page has always ended one. */
    private static final String NEW_LINE = System.lineSeparator();

    /** What a page calls how far a module was measured. */
    private static Message measured(MeasurementStatus status) {
        return switch (status) {
            case COMPLETE -> new ReportMessage.MeasurementComplete();
            case PARTIAL -> new ReportMessage.MeasurementPartial();
            case NOT_APPLICABLE, NOT_MEASURED -> new ReportMessage.MeasurementUnavailable();
        };
    }

    /** What a page calls whether a behavior's body is written, and by whom. */
    private static Message implemented(BehaviorImplementation implementation) {
        return switch (implementation) {
            case IMPLEMENTED -> new ReportMessage.Implemented();
            case UNIMPLEMENTED -> new ReportMessage.Unimplemented();
            case INJECTION_TARGET -> new ReportMessage.Injected();
        };
    }

    /** The reasons, in the one shape a reason is printed in wherever it sits. */
    private void said(StringBuilder out, List<PublishedIncompleteness> gaps, Page page) {
        for (PublishedIncompleteness gap : gaps) {
            out.append("    · ").append(Reasons.said(gap.fact(), page)).append(NEW_LINE);
        }
    }

    /**
     * What the rows established about one behavior's signature, and what they left.
     *
     * <p>An unspecified case and an unverified one are printed apart because they ask different things
     * of the author. The first says nobody has written down that the model owes this answer; the
     * second says somebody has, and nothing has confirmed the model gives it. For a behavior with no
     * body only the first can be answered at all, so the second is not printed against one.
     */
    private void signature(StringBuilder out, BehaviorReport behavior, Page page) {
        Adequacy.SignatureEvidence signature = behavior.signature();
        if (signature == null) {
            return;
        }
        ReportMeasurement<Adequacy.SignatureEvidence.Counted> counted =
                ReportMeasurement.of(signature.counted());
        if (!counted.counted()) {
            // A measure with no number says why, the way the arms do. Leaving the line out instead
            // put two behaviors side by side in one report, one measured on four lines and one on
            // three, with nothing saying the fourth did not apply — and hid the fact worth reading,
            // which is that a behavior answering a bare primitive gets less scrutiny than one
            // answering a sum.
            sayWhy(out, new ReportMessage.Signature(), counted.reason(), page);
            return;
        }
        boolean decided = counted.inFull();
        OutputCaseEvidence output = signature.output();
        if (!output.declared().isEmpty() && output.cases().made().isPresent()) {
            // Each numerator is the evidence's count out of the same cases as the denominator, and
            // never the size of what the rows reached, which can hold a case this is not out of.
            int of = output.declared().size();
            measureLine(out, new ReportMessage.Signature(), page,
                    page.say(new ReportMessage.OutputCases(
                            output.specifiedCount() + "/" + of, output.observedCount() + "/" + of,
                            output.verifiedCount() + "/" + of))
                            + (decided ? "" : "   " + page.say(new ReportMessage.Partial())));
            for (Adequacy.Finding f : behavior.findings()) {
                if (f.about() instanceof About.ACaseNoRowExpects(var _, var missing)) {
                    marked(out, f, page, f.established()
                            ? new ReportMessage.NoRowExpects(missing.name())
                            : new ReportMessage.UndecidedWhetherARowExpects(missing.name()));
                }
            }
            for (Adequacy.Finding f : behavior.findings()) {
                if (f.about() instanceof About.ACaseNothingWasSeenToProduce(var missing)) {
                    marked(out, f, page, f.established()
                            ? new ReportMessage.NoRowConfirms(missing.name())
                            : new ReportMessage.UndecidedWhetherARowConfirms(missing.name()));
                }
            }
        }
        // The positions where the measure counted them. This section is reached only where the
        // signature measure has a number, and a measure with one has read the boundary its
        // positions come off — so there is nothing here that a measure short of one would print,
        // and nothing to stand in for it either.
        for (InputCaseEvidence input : signature.positions()) {
            // Under the same condition as the output line above it, which is the whole of why it is
            // spelled here. It asked its measurement for a number and took a nought where there was
            // none, so an input nobody measured printed `specified 0/3` — a measurement, made by
            // this line rather than by anything that read a row (issue #997). Nothing in this suite
            // reaches it: a behavior no row names and a level that asks for nothing leave the whole
            // signature measure without a number, and this section returns above. Which is a reason
            // to write the condition and not a reason to leave it out — the one thing the two lines
            // must not do is differ.
            if (input.declared().isEmpty() || input.cases().made().isEmpty()) {
                continue;
            }
            // Counted against the cases a row can be written at. A case the body answers `unreachable`
            // for is one the compiler refuses a row for, so leaving it in the denominator would ask
            // for work that cannot be done and hold the model one case short for ever.
            out.append("                ").append(page.say(new ReportMessage.InputCases(
                            inputSaid(input.at()),
                            input.specifiedCount() + "/" + input.coverable().size())))
                    .append(input.excluded().isEmpty() ? ""
                            : "   " + page.say(new ReportMessage.Excluded(input.excluded().size())))
                    .append(NEW_LINE);
            for (Adequacy.Finding f : behavior.findings()) {
                // Told apart by the input the finding is about rather than by a number written
                // beside it: which one it is, is the evidence's own answer on both sides.
                if (f.about() instanceof About.ACaseNoRowAppliesItTo(var at, var missing, var _)
                        && at.at() == input.at()) {
                    marked(out, f, page, f.established()
                            ? new ReportMessage.NoRowUses(missing.name(), onAPremise(f))
                            : new ReportMessage.UndecidedWhetherARowUses(missing.name(),
                                    onAPremise(f)));
                }
            }
            for (TypeSymbol ruled : input.excluded()) {
                noted(out, page, new ReportMessage.DeclaredUnreachable(ruled.name(),
                        new ReportMessage.Nothing()));
            }
        }
    }

    /** A line under a measure that a finding is marked on, in the mark that says what a build does
     *  about it. */
    private void marked(StringBuilder out, Adequacy.Finding finding, Page page, Message said) {
        out.append("      ").append(mark(finding)).append(' ').append(page.say(said))
                .append(NEW_LINE);
    }

    /** A line under a measure that is no finding, which is marked `·`. */
    private static void noted(StringBuilder out, Page page, Message said) {
        out.append("      · ").append(page.say(said)).append(NEW_LINE);
    }

    /** A measure's own line: its name, and what it counted. */
    private static void measureLine(StringBuilder out, Message measure, Page page,
                                    String counted) {
        out.append("    ").append(DisplayColumns.padRight(page.say(measure), 12)).append(counted)
                .append(NEW_LINE);
    }

    /**
     * The mark a finding is printed under, which says what a build does about it.
     *
     * <p>The one thing separating the two kinds of bullet a report prints. Without it four findings
     * of one shape were printed and three of them failed a build, and a reader deciding what to write
     * next either wrote rows for all four — more than the build asks, on a measure the language
     * deliberately chose not to gate — or wrote one and ran again to find out which.
     *
     * <p>Read off the finding's own answer. Reading the kinds again here would be a second
     * classification to keep in step with the one a build refuses on, and the two would agree until
     * a kind changed sides.
     */
    private String mark(Adequacy.Finding finding) {
        return finding.isAdequacyGap() ? "!" : "·";
    }

    /**
     * What a finding held open on a premise of the body says about the premise, or nothing where it
     * rests on none.
     *
     * <p>The body's own words, each once. What a reader is told beside "undecided" is why no row can
     * be asked for — a row there reaches the {@code unreachable} — and that nothing has proved the
     * inputs there do not arise, which is the work left.
     */
    private static Message onAPremise(Adequacy.Finding finding) {
        return onAPremise(finding.premises());
    }

    /** The same, of whatever obligation every row of which rests on {@code premises}. */
    private static Message onAPremise(List<WhereNothingIsAnswered.Premise> premises) {
        List<String> said = premises.stream()
                .flatMap(premise -> premise.reasons().stream()).distinct().toList();
        return said.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.OnAPremise(String.join("; ", said));
    }

    /**
     * How many of the obligations a block counts no row can be written at, where any are, and
     * nothing where none are.
     *
     * <p>Beside the fraction and never inside it. What the numerator says is how many of the
     * obligations a row is at, and there is no row at a point the rules leave no value at — added
     * to it, the number would go on reading as rows and stand for something else. So the difference
     * between the two numbers is walkable in three pieces, and this is the one nobody has work to
     * do about.
     *
     * <p>Empty where there are none, because a number that is nearly always zero printed on every
     * block is a word a reader learns to skip.
     */
    private static String refuted(ObligationSummary<?> owed, Page page) {
        return owed.refuted().isEmpty() ? ""
                : "   " + page.say(new ReportMessage.Refuted(owed.refuted().size()));
    }

    /**
     * What a reader is told about a point no row can be written at.
     *
     * <p>Said as what the model settles, which is what it is. No figure of this compiler's is named
     * and no work is handed to anybody: no value can stand at the point, and what was read on the
     * way to it is under the point, one line per reading. Which part of the model leaves it
     * nothing is not said — a rule, or a type with too few values and no rule written.
     */
    private static Message cannotBeWritten(Message point) {
        return new ReportMessage.NoRowCanStandAt(point, NoValue.standsThere());
    }

    /**
     * The marks one page has written, counted as they are written.
     *
     * <p>What the page's closing line counts is what it marked, and the two are one fact only where
     * the count is taken from the writing. Counted over the measures instead, a section with a
     * reason of its own not to be printed — a partition with nothing measurable, a decision whose
     * ways were not all read — leaves its marks out of the page and in the number, and the number
     * then names lines nobody can find.
     */
    static final class MarksWritten {

        private int resting;

        void restingOnRowsThatDoNotHold() {
            resting++;
        }

        /** How many lines were marked `~`. */
        int restingOnRowsThatDoNotHoldWritten() {
            return resting;
        }
    }

    /**
     * How a line says an obligation counted as met is covered by rows that do not hold and no
     * others, as the sentence for one such row or the one for several, and the line counted.
     *
     * <p>Marked `~` and never `!`. Nothing here is a gap: the obligation is met, the count says so,
     * and a strict build refuses nothing over it. What the line tells a reader is what the count has
     * only through those rows — taken away, the obligation is not covered. Correcting a row's stated
     * answer alone leaves where it goes as it was, so that is not always what correcting it does.
     */
    private static void onlyRowsThatDoNotHold(StringBuilder out, MarksWritten marks,
                                              RowWitnesses.OnlyRowsThatDoNotHold by, Page page,
                                              Message one, Message many) {
        marks.restingOnRowsThatDoNotHold();
        out.append("      ~ ").append(page.say(by.witnesses().size() == 1 ? one : many))
                .append(NEW_LINE);
    }

    /** Which rows, each sent to where it is written. A row of another behavior says whose it is
     *  like any other, so it reads the same wherever the obligation it covers is. */
    private static String rowsThatDoNotHold(RowWitnesses.OnlyRowsThatDoNotHold by,
                                            WhereARowIs places, Page page,
                                            SourceId declaredIn) {
        return listed(page, by.witnesses().stream()
                .map(row -> aRowSaid(row, places.of(row).at(), page, declaredIn)).toList());
    }

    /** One row as a line of this report names it — in the parts {@link RowRef#shown} keeps, so two
     *  rows never read as one — and where it is written. */
    private static String aRowSaid(RowRef row, Citation at, Page page, SourceId declaredIn) {
        return rowShown(row, page) + " (" + at.said(page.rendering(), declaredIn) + ")";
    }

    /**
     * One row as a person is shown it: the parts {@link RowRef#shown} takes, in the words of the
     * page's language. A named row is its behavior and its name; a row written without one is
     * numbered within its source, so the source is said with it.
     */
    static String rowShown(RowRef row, Page page) {
        return page.say(rowNamed(row, page));
    }

    /** The same as a message, for a line that is told apart by what it says. */
    static Message rowNamed(RowRef row, Page page) {
        return row.identity() instanceof RowIdentity.Named
                ? new ReportMessage.Verbatim(row.behavior() + " " + row.identity().shown())
                : new ReportMessage.RowInSource(row.behavior(), row.identity().shown(),
                        page.rendering().names().nameOf(row.source()));
    }

    /**
     * Things said one after the other, in the page's language: {@code a, b, c} where a list is
     * written so.
     */
    static String listed(Page page, List<String> each) {
        return page.say(Joined.listed(Joined.asWritten(each)));
    }

    /** The same, of things said together: {@code a and b and c}. */
    static String both(Page page, List<String> each) {
        return page.say(Joined.both(Joined.asWritten(each)));
    }

    /** The same, of things one of which holds: {@code a or b or c}. */
    static String either(Page page, List<String> each) {
        return page.say(Joined.either(Joined.asWritten(each)));
    }

    /** The same, of reasons said one after another: {@code a; b; c}. */
    static String reasons(Page page, List<String> each) {
        return page.say(Joined.reasons(Joined.asWritten(each)));
    }

    /** The positions this report has an axis for, which is what tells a claim it can print beside
     *  one from a claim it has to name a position for. */
    private List<String> measuredPaths(PartitionEvidence partition) {
        return partition.axes().stream().map(PartitionEvidence.AxisCoverage::path).toList();
    }

    /** The model's own words for a claim, where there is one to print. */
    private static Message because(List<String> reasons) {
        return reasons.size() == 1 ? new ReportMessage.BecauseOfOne(reasons.get(0))
                : reasons.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.OnEveryPath();
    }

    /** What a reader is told about a claim nothing settled, in this report's own words. */
    static Message unproven(ClaimAnnotations.Why why) {
        return switch (why) {
            case A_RULE_WENT_UNREAD -> new ReportMessage.ARuleAboutThePositionWentUnread();
            case THE_RULES_LEAVE_THE_POSITION_NOTHING ->
                    new ReportMessage.TheRulesLeaveThePositionNoValue();
            case NOTHING_WAS_READ_ABOUT_THE_CASE -> new ReportMessage.NothingWasReadAboutTheCase();
            case THE_FORK_IS_NOT_KNOWN_TO_BE_REACHED -> new ReportMessage.TheArmIsInsideAnother();
            case THE_ALTERNATIVES_WERE_NOT_KEPT_APART ->
                    new ReportMessage.WhatTheRulesLeaveIsNotWhatIsHeld();
        };
    }

    /** What a page says of a claim of the model that a case is never reached. */
    private static Message declaredUnreachable(ClaimAnnotations.Said said, String at) {
        Message because = because(said.reasons());
        if (at == null) {
            return said.settled()
                    ? new ReportMessage.DeclaredUnreachable(said.classId(), because)
                    : new ReportMessage.DeclaredUnreachableUnproven(said.classId(), because,
                            unproven(said.why()));
        }
        return said.settled()
                ? new ReportMessage.DeclaredUnreachableAt(said.classId(), at, because)
                : new ReportMessage.DeclaredUnreachableAtUnproven(said.classId(), at, because,
                        unproven(said.why()));
    }

    /**
     * How much of what the model distinguishes the rows reach.
     *
     * <p>A boundary a guard drew is printed as not measured rather than as missed. Meeting it takes
     * more than writing the value — the comparison has to have run — and nothing counts that yet.
     */
    private void partition(StringBuilder out, BehaviorReport behavior, WhereTheReadingsDiffer apart,
                                  SourceId declaredIn, Page page,
                                  PublishedRuleHandle.WhereARuleIs places,
                                  CoveredOnlyByRowsThatDoNotHold onlyByRowsThatDoNotHold,
                                  MarksWritten marks) {
        // Whether there is a section at all is settled once, for every surface, and asked of the
        // measurement rather than of the entries beside it. Asked of the entries, a behavior whose
        // measures both had something to say and whose lists happened to be empty was left out of
        // the page while the document wrote what they said (issue #1079).
        if (!(PartitionSection.of(behavior.partition())
                instanceof PartitionSection.Present(PartitionEvidence partition))) {
            return;
        }
        ReportMeasurement<List<PartitionEvidence.AxisCoverage>> partitioned =
                ReportMeasurement.of(partition.partitioned());
        if (!partitioned.counted()) {
            // A measure with no number says why, rather than showing a nought that reads as a
            // measurement. `axes 0   single-axis 0/0` was the same three characters a behavior gets
            // when every position it has was measured and every class covered.
            sayWhy(out, new ReportMessage.Partition(), partitioned.reason(), page);
        } else {
            // Counted over the positions that were measured. A position nothing was measured at
            // contributes no classes to the denominator: nought out of two reads as two gaps, and a
            // measure that was never made found none.
            List<PartitionEvidence.AxisCoverage> measuredAxes = partition.axes().stream()
                    .filter(a -> a.reached().made().isPresent()).toList();
            int classes = measuredAxes.stream().mapToInt(a -> a.classes().size()).sum();
            int covered = measuredAxes.stream()
                    .mapToInt(a -> a.reached().made().orElseThrow().covered().size()).sum();
            // Over the positions this line counts and no others. A claim about a position no axis
            // was derived at is said further down, under its own name — counted here it would be a
            // number taken out of a denominator that never held it.
            int excluded = (int) measuredAxes.stream()
                    .flatMap(each -> behavior.claimed().at(each.path()).stream())
                    .filter(ClaimAnnotations.Said::settled).count();
            measureLine(out, new ReportMessage.Partition(), page,
                    page.say(new ReportMessage.PartitionCounts(partition.axes().size(),
                            covered + "/" + classes))
                            + (excluded == 0 ? ""
                                    : "   " + page.say(new ReportMessage.Excluded(excluded)))
                            + notes(partition.axes().stream()
                                            .filter(a -> a.reached().made().isEmpty()).toList(),
                                    a -> ReasonProse.of(
                                            ReportMeasurement.of(a.reached()).reason()).clause(),
                                    page)
                            + inFull(partitioned.status(), page));
            // The position as well as the class. A class name alone is the same words about two
            // positions of one behavior whose types divide into classes named after the same cases,
            // and a reader told one of them cannot say which position to write the row at. Which
            // name a position goes by is settled here and not by the class: the two the axis holds
            // are for different readers, and this one writes the term a row is written against.
            for (Adequacy.Finding f : behavior.findings()) {
                if (f.about() instanceof About.AClassNoRowIsIn(var missing)) {
                    marked(out, f, page, f.established()
                            ? new ReportMessage.NoRowIsInPartition(missing.name(),
                                    missing.axis().name(), onAPremise(f))
                            : new ReportMessage.UndecidedWhetherARowIsInPartition(missing.name(),
                                    missing.axis().name(), onAPremise(f)));
                }
            }
            for (CoveredOnlyByRowsThatDoNotHold.Covered<PartitionEvidence.AxisClass> onlyBy
                    : onlyByRowsThatDoNotHold.classes()) {
                String name = onlyBy.obligation().name();
                String at = onlyBy.obligation().axis().name();
                String rows = rowsThatDoNotHold(onlyBy.by(), behavior.rowPlace(), page,
                        declaredIn);
                onlyRowsThatDoNotHold(out, marks, onlyBy.by(), page,
                        new ReportMessage.OnlyARowThatDoesNotHoldIsInPartition(name, at, rows),
                        new ReportMessage.OnlyRowsThatDoNotHoldAreInPartition(name, at, rows));
            }
            // Not a finding: nothing is owed here, and what the line says is what the model already
            // decided rather than something the rows left undone.
            List<ReaderDisposition.Wider> wider =
                    ReaderDisposition.widerThanTheyAreSeparated(partition.pairs(), partition.axes());
            for (PartitionEvidence.AxisCoverage axis : partition.axes()) {
                // What is said of how the behavior reads the position, one sentence for each of the
                // three answers. A position nothing reads is owed no row at any of its classes, and
                // that is said whether or not the rows reach them: the count above still has them,
                // and a reader is told why none of them is asked for — which says more than that
                // the body tells them apart nowhere. Where every class of a position that is read
                // goes one way, it is said as read without being told apart: a value carried into
                // the answer is told apart by nothing and owed a row at every class, and a line
                // saying only the first would read as the second's contradiction.
                switch (axis.use()) {
                    case InputUse.NotRead _ -> noted(out, page,
                            new ReportMessage.NothingReadsThePosition(axis.name(),
                                    axis.classes().size()));
                    case InputUse.Read _ -> widerThanToldApart(out, axis, wider, page,
                            new ReportMessage.ReadWithoutTellingApart(axis.name(),
                                    axis.classes().size()));
                    case InputUse.NotKnown _ -> widerThanToldApart(out, axis, wider, page,
                            new ReportMessage.NotToldApart(axis.name(), axis.classes().size()));
                }
                // Which rule composed the classes, for a reader told that no row is in one of them.
                // The lines above name the class; this names what made it, so that a reader sent
                // after a row has somewhere to open rather than a name of the model's.
                //
                // One line per rule and not per reading. A helper is expanded at each call, so one
                // rule the author wrote is read at several places; what those offer is several
                // handles onto one rule, and which of them a document writes is settled where that
                // choice is made.
                for (Set<RuleCitation> rule : dividedBy(axis)) {
                    noted(out, page, new ReportMessage.DividedBy(axis.name(),
                            cited(rule, page, declaredIn, places)));
                }
                for (ClaimAnnotations.Said said : behavior.claimed().at(axis.path())) {
                    // A case out of the denominator says what the author wrote about it; one still
                    // counted says that too, and that nothing settled it — a reader is told both
                    // rather than left to find out by writing the row.
                    noted(out, page, declaredUnreachable(said, null));
                }
            }
        }
        // And the claims about positions this report has no axis for, named by their position since
        // there is no axis above them to have said which one it is. Outside the arm above, because
        // a claim is not a number: a behavior whose positions were all dropped or never read has
        // nothing to count and the same claims to answer for, and printing them only beside a count
        // is how a verdict came to be reached and then not said.
        for (ClaimAnnotations.Said said : behavior.claimed().notAt(measuredPaths(partition))) {
            noted(out, page, declaredUnreachable(said, said.at()));
        }
        undivided(out, behavior, page, declaredIn, places, behavior.partPlace());
        // On a line of its own, and this is the whole of why it has one. Counting combinations
        // across two positions is the neighbouring technique rather than this one, and printed at
        // the end of the partition line it sat beside the border counts where a reader could add
        // them up into a total neither of them is part of.
        //
        // Under the same condition as before and not a new one: these counts used to be the tail of
        // the partition line, which is written in the arm this tests for. Moving them out of that
        // arm is what makes the condition something to spell rather than something to inherit.
        // Under the criterion this behavior is held to, which is the model's answer and not this
        // page's: a behavior whose body brings decisions together is measured against those, and
        // the pair space is a neighbouring technique it is not held to. Asked of the
        // evidence rather than worked out here, so that what is printed and what a build refuses
        // over are the same choice.
        //
        // A switch over the three the criterion has, so a behavior nothing read a body of is not
        // the same as one whose body was read and brings no decisions together. Written as a test
        // for the first and an else for the rest, a reading nobody made printed the space of the
        // positions — telling a reader that this behavior is held to the neighbouring technique,
        // which is a statement about the model that nothing measured.
        switch (behavior.evidence().combinations()) {
        case CombinationCriterion.Interactions(var meetings) ->
                interaction(out, behavior, meetings,
                        onlyByRowsThatDoNotHold.combinationsOfDecisions(), declaredIn, page,
                        marks);
        case null -> { }
        case CombinationCriterion.PairFallback _ -> {
            if (partitioned.counted()) {
                Optional<Message> combinations = combinations(partition.pairs());
                if (combinations.isPresent()) {
                    measureLine(out, new ReportMessage.Combination(), page,
                            page.say(combinations.get()));
                    // And which of them no row is in, one to a line, as every gap is named.
                    // Summed, the count says how much of the space the rows cover and nothing
                    // about where the rest of it is — and where it is is what a reader acts on.
                    //
                    // Under each, what kept it where no way read whole brings its two classes
                    // together: a reader sent after a row is told whether the body reads the two
                    // together or the reading did not get far enough to rule it out.
                    Map<ObligationIdentity.OfAFallbackPairCell, List<WhyKept>> kept =
                            partition.pairs().kept(behavior.name());
                    for (ReportedFinding f : behavior.reported()) {
                        if (f.finding().about() instanceof
                                About.ACombinationOfTwoClassesNoRowIsIn(var combination)) {
                            String classes = twoClasses(combination, page);
                            marked(out, f.finding(), page, f.finding().established()
                                    ? new ReportMessage.NoRowIsInCombination(classes,
                                            onAPremise(f.finding()))
                                    : new ReportMessage.UndecidedWhetherARowIsInCombination(
                                            classes, onAPremise(f.finding())));
                            for (WhyKept why : kept.getOrDefault(combination, List.of())) {
                                out.append("          · ").append(page.say(new ReportMessage.Kept(
                                        whyKept(why, page, declaredIn)))).append(NEW_LINE);
                            }
                        }
                    }
                    for (CoveredOnlyByRowsThatDoNotHold.Covered<PartitionEvidence.PairSpace.Cell>
                            onlyBy : onlyByRowsThatDoNotHold.combinationsOfClasses()) {
                        String classes = twoClasses(onlyBy.obligation().owedBy(behavior.name()),
                                page);
                        String rows = rowsThatDoNotHold(onlyBy.by(), behavior.rowPlace(), page,
                                declaredIn);
                        onlyRowsThatDoNotHold(out, marks, onlyBy.by(), page,
                                new ReportMessage.OnlyARowThatDoesNotHoldIsInCombination(classes,
                                        rows),
                                new ReportMessage.OnlyRowsThatDoNotHoldAreInCombination(classes,
                                        rows));
                    }
                }
            }
        }
        }
        // Counted over the obligations and named as such. A border owes a row at up to four points,
        // so a count of borders would say a border with one point met and three missed was as
        // covered as one with nothing to owe but that point; and a line is owed once however many
        // positions read it, so a count of readings would say a guard on a name every case of a sum
        // spreads was as many rows as the sum has cases. `borders` stays the lines at coordinates
        // this behavior's own rules drew, which is what the block under it shows, and the two
        // numbers are not one multiplied. A line a declaration drew is the declarations' to count
        // and to say, in the block about them.
        //
        // What this behavior is owed is its account, which is a projection of the module's one
        // relation, and where each obligation of it stands is one fold shared with the block that
        // says what the declarations owe.
        ReportMeasurement<List<BorderAssessment>> bounded =
                ReportMeasurement.of(behavior.boundaryReadings());
        List<BorderAssessment> lines = behavior.ownLines();
        ObligationSummary<BorderObligationPointAssessment> owed = ObligationSummary.of(
                behavior.account(), BorderObligationPointAssessment::owed);
        if (!bounded.counted()) {
            // `0/0` said the rows were at every line there was. What it meant was that nobody found
            // a line to be at, which a model whose bounds sit one type away from the position the
            // behavior takes has, and which is the shape of every behavior that validates raw input.
            sayWhy(out, new ReportMessage.Border(), bounded.reason(), page);
        } else {
            // The points the model's own rules discharged are not on this line. They are not
            // obligations, so a count of them beside the obligations would be two units in one
            // sentence; each is said under the block, by the reading it is a point of.
            measureLine(out, new ReportMessage.Border(), page,
                    page.say(new ReportMessage.BorderCounts(lines.size(),
                            owed.met().size() + "/" + owed.counted()))
                            + refuted(owed, page) + inFull(bounded.status(), page));
        }
        // And the lines the rows stand at every point of and still do not pin down. Beside the
        // count rather than in it: what the count measures is rows at the points of a line, and a
        // line a row is at every point of is fully counted there — which is the whole of why this
        // has a sentence of its own. A number that folded the two together would say a border was
        // partly covered where every row it asks for is written.
        for (ReportedFinding f : behavior.reported()) {
            if (f.finding().about()
                    instanceof About.ALineTheRowsDoNotTellFromAnother untold) {
                // The input of the row this run offers for the line, and what the measurement saw
                // where nothing is offered. One input and never two: a reader shown one and handed
                // a row at another has been shown two answers about one line.
                String shown = f.offered() != null ? f.offered().said() : untold.sawThemPartSaid();
                marked(out, f.finding(), page, new ReportMessage.NoRowTellsApart(
                        untold.line().border().label(), untold.allowed().label(),
                        shown == null ? new ReportMessage.Nothing()
                                : new ReportMessage.ARowAtWould(shown)));
            }
            // And the weights of a value derived from several positions and cut at several places,
            // beside the count for the same reason: every point of every border can be stood at
            // and a position's weight in the value still be fixed by no rows.
            if (f.finding().about() instanceof About.ATiltOfADerivedValueNoRowShows tilt) {
                marked(out, f.finding(), page, new ReportMessage.NoRowFixesTheWeight(
                        String.valueOf(tilt.position()), String.valueOf(tilt.into().left())));
            }
        }
        weightsNotDecided(out, behavior.weights(), page);
        // Every obligation the count holds and no row is at, said here or under the findings below:
        // a point nobody can say is missed is not a gap and is no finding, and left to the number
        // alone a reader is told a difference with nothing under it to act on.
        // And the ones the rules leave no value at, which are counted and are nobody's work. Under
        // the same block and beside the questions, because both are the difference between the two
        // numbers — what differs is that this one is answered.
        for (BorderObligationPointAssessment point : owed.refuted()) {
            noted(out, page, cannotBeWritten(new ReportMessage.PointOfALine(point.role().name(),
                    new ReportMessage.Nothing(),
                    RuleHandleProse.said(point.describe(places), page.rendering(),
                            page.language(), declaredIn))));
            readings(out, apart, point,_ -> true, at -> whatWasTried(
                    point.owedAt(at).searches(),
                    behavior.conditionPlaces().along(at.saidOnTheWay()), page, declaredIn,
                    places),
                    behavior.conditionPlaces().copies(), page, declaredIn);
        }
        for (BorderObligationPointAssessment point : owed.undecided()) {
            for (Message said : undecidedBecause(point.owed().disposition(),
                    new ReportMessage.PointOfALine(point.role().name(), new ReportMessage.Nothing(),
                            RuleHandleProse.said(point.describe(places), page.rendering(),
                            page.language(), declaredIn)),
                    page)) {
                out.append("      ? ").append(page.say(said)).append(NEW_LINE);
            }
            readings(out, apart, point,_ -> true, at -> whatWasTried(
                    point.owedAt(at).searches(),
                    behavior.conditionPlaces().along(at.saidOnTheWay()), page, declaredIn,
                    places),
                    behavior.conditionPlaces().copies(), page, declaredIn);
        }
        // A border the model drew that nothing here answered for, said whether or not one came of
        // it. It is exactly where none did that the question stands, so this cannot be written by
        // walking the borders.
        unaccounted(out, behavior, page, declaredIn,
                asked -> asked.holdsOpen(CoverageObligation.Measure.BOUNDARY), places,
                behavior.partPlace());
        // The rule as this report writes it. The finding carries the rule and not words about it,
        // because what to say differs between here — where a file has a name — and the warning built
        // from the same finding, where nothing knows what to call one.
        //
        // The two kinds are printed alike and refuse under different criteria. A gap against the
        // line is refused by a build held to either of them and a gap away from it only by one held
        // to reliable domain coverage, which is a decision about what a build is held to and not
        // about what a reader is shown — printed apart, the second would read as a lesser finding
        // rather than as the second half of one technique.
        // The points against the line first and the ones away from it after, which is why this is
        // two passes over one list rather than one: the measure finds a border's four items
        // together, and printed in that order the two halves would be interleaved.
        for (boolean againstTheLine : List.of(true, false)) {
            for (Adequacy.Finding f : behavior.findings()) {
                if (f.about() instanceof About.APointOfABorder(var point)
                        && point.role().againstTheLine() == againstTheLine) {
                    // The point and the rule, and no word with a quantity in it. Writing where the
                    // point is takes a quantity, and a quantity is a reading's — so the mark says
                    // which of the four and which rule drew the line, and every word an author
                    // acts on is said under it by the reading whose word it is.
                    //
                    // `the` for a point and `an` for a run. Two of the four are one value and the
                    // other two are met anywhere in a run of them, so a reader told there is no row
                    // at `the IN point` is being sent after a value that does not exist.
                    //
                    // And which side of the line, where this line has two points in that role: a
                    // rule that names a value is owed a row outside it on each side, and the two
                    // are different work. Said with the role alone, the same sentence printed twice
                    // and neither of them said which value was being asked for.
                    Message said = new ReportMessage.PointOfALine(point.role().name(),
                            point.whichSide(), RuleHandleProse.said(point.describe(places), page.rendering(),
                            page.language(), declaredIn));
                    marked(out, f, page, againstTheLine ? new ReportMessage.NoRowIsAtThe(said)
                            : new ReportMessage.NoRowIsAtAn(said));
                    readings(out, apart, point,_ -> true, _ -> "",
                            behavior.conditionPlaces().copies(), page, declaredIn);
                }
            }
        }
        // A point counted as met that only rows that do not hold stand at, in the words a point no
        // row is at is written in.
        for (CoveredOnlyByRowsThatDoNotHold.Covered<BorderObligationPointAssessment> covered
                : onlyByRowsThatDoNotHold.points()) {
            BorderObligationPointAssessment point = covered.obligation();
            Message said = new ReportMessage.PointOfALine(point.role().name(), point.whichSide(),
                    RuleHandleProse.said(point.describe(places), page.rendering(),
                            page.language(), declaredIn));
            String rows = rowsThatDoNotHold(covered.by(), behavior.rowPlace(), page, declaredIn);
            if (point.role().againstTheLine()) {
                onlyRowsThatDoNotHold(out, marks, covered.by(), page,
                        new ReportMessage.OnlyARowThatDoesNotHoldIsAtThe(said, rows),
                        new ReportMessage.OnlyRowsThatDoNotHoldAreAtThe(said, rows));
            } else {
                onlyRowsThatDoNotHold(out, marks, covered.by(), page,
                        new ReportMessage.OnlyARowThatDoesNotHoldIsAtAn(said, rows),
                        new ReportMessage.OnlyRowsThatDoNotHoldAreAtAn(said, rows));
            }
        }
        // A point some row answers, at a reading nothing stands at. Not a gap — the line is owed
        // once and a row stands at it — and still a fact about that position: a reader who wants
        // every case of the sum exercised is told which are not, and told it as diagnosis rather
        // than as work a strict build refuses over.
        for (BorderObligationPointAssessment point : owed.met()) {
            if (point.readings().stream().anyMatch(
                    at -> !point.owedAt(at).hasRowWitness())) {
                noted(out, page, new ReportMessage.ThePointIsAnsweredNotAtEveryReading(
                        point.role().name(),
                        RuleHandleProse.said(point.describe(places), page.rendering(),
                            page.language(), declaredIn)));
                readings(out, apart, point,at -> !point.owedAt(at).hasRowWitness(), _ -> "",
                        behavior.conditionPlaces().copies(), page, declaredIn);
            }
        }
        // What the model itself answered, which is not a row anybody is behind on. Named by the
        // reason rather than left blank: a point the rules refuse and a point this language cannot
        // write down are counted out for opposite reasons, and a reader acts on them differently.
        // The points the model says are this body's, by the rule its account is read by: a point
        // only declarations settled is theirs, and is said once where the declarations are.
        for (BorderAssessment line : behavior.lines()) {
            for (LeftOutPoint left : line.border().leavesOut()) {
                if (left.owedToTheReading()) {
                    DomainPoint at = left.point().point();
                    noted(out, page, new ReportMessage.NoPointIsOwed(
                            line.border().roleOf(at).name(), line.border().sideOf(at),
                            line.label(),
                            RuleHandleProse.said(line.describe(places), page.rendering(),
                                    page.language(), declaredIn),
                            whyNotOwed(left.point().reason())));
                }
            }
        }
        // And a word of the technique this line has no point in at all, which is not the same news.
        // A point the rules refuse is an item the model settled; a role with no point is a word for
        // something this line does not have, and a reader told nothing about it cannot tell the two
        // apart from the four words being four.
        for (BorderAssessment line : lines) {
            line.border().inEachRole().forEach((role, answer) -> {
                if (answer instanceof RoleAnswer.NoPoint none) {
                    noted(out, page, new ReportMessage.NoPointExists(role.name(), line.label(),
                            RuleHandleProse.said(line.describe(places), page.rendering(),
                                    page.language(), declaredIn),
                            whyNoPoint(none.why())));
                }
            });
        }
    }

    /** Why a line has no point in one of the four roles, in the report's own words. */
    private static Message whyNoPoint(RoleAnswer.Reason why) {
        return switch (why) {
            case THE_CLASS_AT_THE_LINE_HOLDS_ONE_VALUE ->
                    new ReportMessage.TheClassAtTheLineHoldsOneValue();
        };
    }

    /**
     * The weights the rows leave neither fixed nor shown unfixed, with what each went without.
     *
     * <p>One entry for the positions of a computation that went without the same things, and the
     * positions under it: a comparison weighing many positions in several places has the same
     * reason at every one, and one entry per position would write it as many times. The reasons are
     * the weight's own and what the borders of the computation went without, which the weight
     * carries as the borders said it.
     *
     * <p>The form a position is said to weigh into is the widest of the forms it is in, which is
     * the one {@link ReportMessage.NoRowFixesTheWeight} names for a weight no row shows, so the
     * two lines about one position name one form. A position in two forms is one entry under that
     * form and not one under each.
     */
    static void weightsNotDecided(StringBuilder out, List<TiltOfADerivedValue> weights,
                                  Page page) {
        for (TiltOfADerivedValue each : weights) {
            Map<UndecidedWeighing, List<NumericTerm>> together = new LinkedHashMap<>();
            each.positions().forEach((position, standing) -> {
                if (standing instanceof TiltOfADerivedValue.Standing.Undecided it) {
                    together.computeIfAbsent(
                            new UndecidedWeighing(each.widestWith(position), it),
                            _ -> new ArrayList<>()).add(position);
                }
            });
            together.forEach((weighing, positions) -> {
                out.append("      ? ").append(page.say(new ReportMessage.TheWeightsAreNotDecided(
                        String.valueOf(weighing.into().left())))).append(NEW_LINE);
                for (NumericTerm position : positions) {
                    out.append("          · ").append(position).append(NEW_LINE);
                }
                for (Weakening.AWeightNotDecided.Why why : weighing.standing().own().written()) {
                    out.append("          ").append(page.say(new ReportMessage.TheyAreNotDecidedBecause(
                            switch (why) {
                                case NO_BORDER_OF_IT_WAS_READ ->
                                        new ReportMessage.NoBorderOfTheComputationWasRead();
                                case A_BORDER_WAS_NOT_READ_IN_FULL ->
                                        new ReportMessage.ABorderOfTheComputationWasNotReadInFull();
                                case A_RUN_WAS_NOT_WATCHED ->
                                        new ReportMessage.ARowOfTheComputationWasNotWatched();
                                case THE_ARITHMETIC_GAVE_OUT ->
                                        new ReportMessage.TheArithmeticGaveOutOnAChangedWeight();
                            }))).append(NEW_LINE);
                }
                // What the borders went without, in the words the document publishes for it. The
                // borders say it themselves under the line they are at, so what is said here is
                // that the weight waits on them.
                if (!weighing.standing().carried().isEmpty()) {
                    out.append("          ").append(page.say(new ReportMessage.TheyAreNotDecidedBecause(
                            new ReportMessage.TheBordersOfTheComputationWentWithout(String.join(", ",
                                    weakeningWords(weighing.standing().carried())))))).append(NEW_LINE);
                }
            });
        }
    }

    /**
     * Positions that are weighed into one value and are undecided for the same things.
     *
     * <p>Keyed by the weighing and by the standing itself, which is what the reasons are asked of.
     * A computation holds several weighings, and a position is weighed into one of them: positions
     * of different weighings are not one group however alike their reasons read, and neither are
     * two whose borders went without different things.
     */
    private record UndecidedWeighing(LinearQuantity into,
                                     TiltOfADerivedValue.Standing.Undecided standing) {
    }

    /**
     * The readings of one point, one line each, under the line that names the point.
     *
     * <p>Where the quantity's name lives. The point's own line names none — a body's line is owed
     * once wherever it is read — so what a row has to be at each position that read it is said
     * here, in that position's terms. In the order the sentences sort and never the order the walk
     * took, and at most {@link BorderObligationPointAssessment#READINGS_SAID} of them: over
     * {@code crm} one clause is read at 133 positions, and what is left out is said as a count so
     * the readings shown do not read as all there are.
     *
     * @param shown  which readings to say — every one under a gap, and only the unwitnessed ones
     *               under a point some row answers
     * @param beside what to say after each, which is what that reading's search came to where one
     *               was made
     */
    private static void readings(StringBuilder out, WhereTheReadingsDiffer apart,
                                 BorderObligationPointAssessment point,
                                 Predicate<BorderAssessment> shown,
                                 Function<BorderAssessment, String> beside,
                                 Map<ModelOccurrence, CopyShown> copies,
                                 Page page, SourceId declaredIn) {
        List<BorderObligationPointAssessment.ReadingSaid> said = point.readingsSaid(apart).stream()
                .filter(each -> shown.test(point.met().get(each.where()))).toList();
        int say = Math.min(said.size(), BorderObligationPointAssessment.READINGS_SAID);
        for (BorderObligationPointAssessment.ReadingSaid each : said.subList(0, say)) {
            // And which calls of a helper the line was read at, after what it asks. The comparison
            // that drew it is one place for every call, so two readings of a helper's line read
            // alike but for the calls.
            BorderAssessment reading = point.met().get(each.where());
            out.append("          · ").append(page.say(new ReportMessage.ReadAs(each.at(),
                            each.asked() == null ? each.asks()
                                    : Messages.text(each.asked(), page.language()),
                            inCopies(each.readAt(), copies, page, declaredIn),
                            beside.apply(reading), boundWritten(reading))))
                    .append(NEW_LINE);
        }
        if (said.size() > say) {
            out.append("          · ").append(page.say(new ReportMessage.MoreReadings(
                    said.size() - say))).append(NEW_LINE);
        }
    }

    /**
     * The bound a table holds, where the reading is a threshold of one: the number the reading is
     * cut at is the bound weighed by the positions it was made of, and it is the bound a reader
     * changes in the table. And where the bound is read out of data, which data, since that is what
     * tells the bound of one table from the alike bound of another.
     */
    private static Message boundWritten(BorderAssessment reading) {
        return reading.border().threshold().<Message>map(each -> switch (each) {
            case ThresholdOfADerivedValue.WrittenAt written ->
                    new ReportMessage.TheBoundWrittenIs(written.level().spelled(),
                            written.heldIn().map(AdequacyReport::boundHeldIn)
                                    .orElse(new ReportMessage.Nothing()));
            case ThresholdOfADerivedValue.CutAt _ -> new ReportMessage.Nothing();
            case ThresholdOfADerivedValue.HeldIn held -> boundHeldIn(held.data());
        }).orElse(new ReportMessage.Nothing());
    }

    private static Message boundHeldIn(BoundHeldIn data) {
        return new ReportMessage.TheBoundIsReadOutOf(String.join(", ", data.said()));
    }

    /** What settled a point nobody is owed a row at, in the words the report promises its reader. */
    static Message whyNotOwed(NotOwedReason reason) {
        return switch (reason) {
            // Not what proved it: a reader told a rule refuses the point goes looking for one, and
            // a Set<Bool> asked for three elements has none to find.
            case NO_VALUE_CAN_STAND_THERE -> new ReportMessage.ExcludedBecause(NoValue.standsThere());
            case THE_CARRIER_NAMES_NO_NEIGHBOUR -> new ReportMessage.TheOrderNamesNoValueThere();
        };
    }

    /**
     * What the classes measure could not say, said under the classes measure.
     *
     * <p>Under the line these are about, which is the partition and not the boundary. A comparison
     * between two positions divides neither of them and draws a line all the same, so the note saying
     * the position went undivided sat two rows under a boundary count that was counting the line that
     * very comparison drew — one measure's silence printed as though it were the other's.
     */
    private void undivided(StringBuilder out, BehaviorReport behavior,
                                  Page page, SourceId declaredIn,
                                  PublishedRuleHandle.WhereARuleIs places, WhereAPartIs parts) {
        SourceRendering rendering = page.rendering();
        WentWithout wentWithout = new WentWithout(behavior);
        for (Adequacy.Finding f : behavior.findings()) {
            if (f.about() instanceof About.APositionNoLineDivides(var position)) {
                // What was found and not what was missed. This line is written from
                // {@code Why.Absent}, which is every reading having run to the end and none of them
                // dividing the position — a conclusion about the model. It said `not derivable`,
                // which is the word for a derivation this compiler could not make, so the sentence
                // said the opposite of the value it was written from (issue #1249).
                marked(out, f, page, new ReportMessage.DividedNoWay(String.valueOf(position.at())));
            }
        }
        // Said apart from the line above it, which is the whole of what this pair is for: one names
        // a position the model divides no way, and this one a rule nobody could turn into a line.
        //
        // Named by the rule, as the accounting's line is. A position was all a reader used to be
        // given, which sent them looking for a rule the sentence never named — and two rules
        // stopped by one limit at one position came out as one line.
        for (Adequacy.Finding f : behavior.findings()) {
            // Two sentences, because two opposite things are being said. A form no reader takes
            // apart is a limit of this compiler; a rule whose quantity is empty was read from end
            // to end and says what it says. Written under one word, a line read "not read: it was
            // read to the end and cuts nothing" — which is what the reader is left to make sense
            // of.
            if (f.about() instanceof About.ARuleWithoutALine(var it)) {
                // And where in the rule, for a reason about a part of it. Two choices of one
                // clause leave one rule, one position and one reason between them, so a line
                // without this is the same sentence twice and a reader lifting one of them cannot
                // tell which.
                //
                // And which calls of a helper the rule was read at, after the position: a rule a
                // helper writes is one place for every call, and the readings of it at different
                // calls are told apart by the call and by nothing else on the line.
                String rule = cited(it.cited(), page, declaredIn, places);
                Message why = whyUnread(it.reason());
                Message stopped = stoppedAt(it.figures());
                Message runs = runsStoppedSaid(it.runsStopped(), page);
                Message shown = shownReached(it.shownReachedAt());
                String copies = inCopies(it.finding().readAt(),
                        behavior.conditionPlaces().copies(), page, declaredIn);
                Message sentTo = sentTo(it.finding().sentTo(), parts, rendering, declaredIn);
                marked(out, f, page, it.readingStopped()
                        ? new ReportMessage.RuleNotRead(rule, why, stopped, runs, shown, it.at(),
                                copies, sentTo)
                        : new ReportMessage.RuleDrawsNoLine(rule, why, stopped, runs, shown,
                                it.at(), copies, sentTo));
                decisionWentWithout(out, it.finding().readAt(), wentWithout, behavior, page,
                        declaredIn);
            }
            if (f.about() instanceof About.ARuleNothingClassified(var it)) {
                marked(out, f, page, new ReportMessage.RuleNotRead(
                        cited(it.cited(), page, declaredIn, places), whyUnread(it.reason()),
                        stoppedAt(it.figures()), runsStoppedSaid(it.runsStopped(), page),
                        shownReached(it.shownReachedAt()), it.at(),
                        inCopies(it.finding().readAt(), behavior.conditionPlaces().copies(),
                                page, declaredIn),
                        sentTo(it.sentTo(), parts, rendering, declaredIn)));
                decisionWentWithout(out, it.finding().readAt(), wentWithout, behavior, page,
                        declaredIn);
            }
        }
        // And, for a rule a line of which was not worked out because its cases were too many, what
        // those cases were: a line of its own under the rule's, since the count is about the cases
        // and not about why the line was not worked out.
        PartitionEvidence partition = behavior.partition();
        if (partition != null) {
            List<CasesAtARule<CaseExpansion.CameTo>> expanded = partition.caseExpansions();
            List<CaseOfALine> numbered = casesNumbered(expanded);
            for (int at = 0; at < expanded.size(); at++) {
                CasesAtARule<CaseExpansion.CameTo> each = expanded.get(at);
                // A line for each reading of the case, each with the calls it was read in: one
                // case, which the number says, and what it came to at each copy of the rule.
                for (CasesAtARule.Reading<CaseExpansion.CameTo> reading : each.readings()) {
                    out.append("      ").append(page.say(new ReportMessage.CaseExpansion(
                            cited(each.cited(), page, declaredIn, places), each.line(),
                            each.cutAt(), armsSaid(each.which().line().written(), page),
                            numbered.get(at).ordinal(), numbered.get(at).of(),
                            inCopies(reading.readAt(), behavior.conditionPlaces().copies(),
                                    page, declaredIn),
                            caseExpansionSaid(reading.answer(), construct -> writtenInSaid(
                                    construct, parts, page, declaredIn),
                                    copy -> calledAt(callsAt(behavior.conditionPlaces().copies(),
                                            copy).calls(), page, declaredIn), page)
                                    + reading.answer()
                                            .helperHoldingEveryChoice(reading.readAt().inOrder())
                                            .map(declared -> helperToDeclareSaid(declared, page))
                                            .orElse("")
                                    + calledOnEachElement(behavior.helpersCalledOnEachElement(),
                                            reading.readAt().inOrder(),
                                            suggestedAt(reading.answer(),
                                                    reading.readAt().inOrder()))
                                            .map(told -> helperOnEachElementSaid(told,
                                                    construct -> writtenInSaid(construct, parts,
                                                            page, declaredIn), page))
                                            .orElse(""))))
                            .append(NEW_LINE);
                }
            }
            // And, for a rule a line of which was read all the same at a cost, the helper its
            // cases choose among: a line of its own, since it is no reason the line was not read.
            for (CasesAtARule<List<CaseExpansion.MultipliedHelper>> each
                    : partition.costlyReadings()) {
                for (CasesAtARule.Reading<List<CaseExpansion.MultipliedHelper>> reading
                        : each.readings()) {
                    String helpers = String.join("", reading.answer().stream()
                            .map(helper -> multipliedHelperSaid(helper, construct ->
                                    writtenInSaid(construct, parts, page, declaredIn),
                                    copy -> calledAt(callsAt(behavior.conditionPlaces().copies(),
                                            copy).calls(), page, declaredIn), page))
                            .toList())
                            + calledOnEachElement(behavior.helpersCalledOnEachElement(),
                                    reading.readAt().inOrder(), reading.answer().stream()
                                            .map(CaseExpansion.MultipliedHelper::helper).toList())
                                    .map(told -> helperOnEachElementSaid(told,
                                            construct -> writtenInSaid(construct, parts, page,
                                                    declaredIn), page))
                                    .orElse("");
                    out.append("      ").append(page.say(new ReportMessage.CostlyReading(
                            cited(each.cited(), page, declaredIn, places), each.line(),
                            each.cutAt(), armsSaid(each.which().line().written(), page),
                            inCopies(reading.readAt(), behavior.conditionPlaces().copies(),
                                    page, declaredIn),
                            helpers))).append(NEW_LINE);
                }
            }
            // And where a run stops only past what the representation holds: said once, of each
            // operation, and of no relation it comes before.
            if (!partition.stopsPastTheRepresentation().isEmpty()) {
                noted(out, page, new ReportMessage.StopsOnlyPastWhatARepresentationHolds(
                        String.join(", ", partition.stopsPastTheRepresentation().stream()
                                .map(each -> each.operation() + "@"
                                        + writtenAtSaid(each.at(), rendering, declaredIn))
                                .toList())));
            }
        }
        // And the conditions a figure stopped, with what to do about them: once for the body,
        // whichever measures met them.
        ConditionsStoppedAtAFigure.Stopped stopped = behavior.stoppedAtAFigure();
        if (stopped.conditions() > 0) {
            noted(out, page, new ReportMessage.ConditionsStoppedAtAFigure(stopped.conditions(),
                    figuresSaid(stopped.figures(), page),
                    suggestedSaid(stopped.declare(), page)));
        }
        // And a body left unread for its author to change, with the change: what every measure of
        // the body below went without, said once.
        behavior.leftToBeChanged().figure().ifPresent(figure ->
                noted(out, page, new ReportMessage.LeftToBeChanged(
                        figuresSaid(List.of(figure), page),
                        leftSaid(behavior.leftToBeChanged(), page))));
        // And a position whose rules this reading never arrived at, which names no rule because
        // nothing observed one. Its own line, so that a reader is not left reading an absent rule
        // to work out which of the two they are being told.
        for (Adequacy.Finding f : behavior.findings()) {
            if (f.about() instanceof About.APositionThisCouldNotRead(var it)) {
                marked(out, f, page, new ReportMessage.PositionNotRead(it.at(),
                        whyUnread(it.reason()), stoppedAt(it.figures())));
            }
        }
        // And a third thing, said apart from both: a rule written about a position the axes did
        // measure that nothing took in. The classes beside it are what the model was read to say,
        // and this rule may yet refuse one of them — which is a different thing to act on from a
        // position nothing established anything about. Named by the rule, since a position is not
        // what an author edits.
        for (Adequacy.Finding f : behavior.findings()) {
            if (f.about() instanceof About.APositionWhoseRulesWereNotReached(var gap)) {
                marked(out, f, page, new ReportMessage.RulesNotReached(String.valueOf(gap.at())));
            }
        }
        // The questions this measure answers: which values may stand where, which classes hold
        // them, and which value a rule tells from every other. A border is the section below's.
        unaccounted(out, behavior, page, declaredIn,
                asked -> asked.holdsOpen(CoverageObligation.Measure.PARTITION), places,
                behavior.partPlace());
    }

    /**
     * The searches the decision section tells a reader about, in the order it tells them: the
     * places of the rules nothing settled, each as the decision's own reading ordered them.
     *
     * <p>The one place that says which searches a page shows. What the decision section prints and
     * what a line of the partition points at are both read off this, so a page cannot point at a
     * search it does not show, nor show one in an order the pointer does not follow. Empty where
     * the section says nothing of the rules: a reading that stopped, or a body with none.
     */
    private static List<SettledAt> unsettledShown(BehaviorReport behavior) {
        DecisionEvidence decision = behavior.evidence().decision();
        if (!rulesAreTold(decision)) {
            return List.of();
        }
        List<SettledAt> shown = new ArrayList<>();
        for (DecisionReading.Stated stated : decision.read().stated()) {
            SettledAcross rule = behavior.ruleSettlements().get(stated.rule());
            if (rule != null && rule.requirement() instanceof RuleRequirement.Unsettled) {
                shown.addAll(rule.places());
            }
        }
        return Collections.unmodifiableList(shown);
    }

    /**
     * Whether the decision section says anything of the rules: a reading that stopped comes back
     * with none of them, and a body that decides nothing has none to say.
     *
     * <p>The one definition, which the section's own ending and every pointer to it ask, so that
     * a pointer is made exactly where the section it points to is written.
     */
    private static boolean rulesAreTold(DecisionEvidence decision) {
        return decision != null && decision.derivation().isEmpty() && !decision.rules().isEmpty();
    }

    /**
     * What the decision's searches went without at the comparison a line of the partition is
     * about, said under that line and naming the rule each search was of.
     *
     * <p>The partition says why the rule is no line over the position and the decision says which
     * reading stopped. Neither is the other's cause, so the line keeps its classification and this
     * adds the second fact where the first is read. Asked of what was read at and not of the
     * reason the line gives: the word a document promises is coarser than what produced it, and
     * which analysis has something to say of a comparison is not a question it answers.
     *
     * <p>Said in the words of the decision section's own entry, so the sentence a reader is sent
     * to is the one they find there.
     */
    private static void decisionWentWithout(StringBuilder out, ModelOccurrences readAt,
                                            WentWithout wentWithout, BehaviorReport behavior,
                                            Page page, SourceId declaredIn) {
        for (WentWithout.Told told : wentWithout.at(readAt)) {
            String rule = both(page, behavior.readingsOf(told.search().at()).stream()
                    .map(read -> said(read, declaredIn, page)).toList());
            // The entry the decision section writes for each gap, which says it of every gap that
            // reads alike and with every call: what a reader is sent to is that line, not a
            // narrower sentence of this one's.
            Map<SaidAlike, String> entries = leftOutBy(told.search(), behavior, page, declaredIn);
            entriesOf(told.gaps(), entries).forEach(entry -> out.append("          · ")
                    .append(page.say(new ReportMessage.TheDecisionWentWithout(rule, entry)))
                    .append(NEW_LINE));
        }
    }

    /**
     * The entries of {@code entries} that {@code gaps} are told in, one for each entry and in the
     * order of the first gap told in it.
     *
     * <p>Kept apart by the key the decision section keeps its entries apart by and not by what
     * they say: two gaps keyed differently are two entries there even when the words come out
     * alike, because the sentence leaves out part of what they differ in. Counted by their words,
     * a pointer would tell a reader of one entry where the section writes two.
     *
     * <p>Open to this package so that the identity can be asked of keys that read alike.
     */
    static List<String> entriesOf(List<ConditionGap> gaps, Map<SaidAlike, String> entries) {
        Set<SaidAlike> keys = new LinkedHashSet<>();
        gaps.forEach(gap -> keys.add(SaidAlike.of(gap)));
        return entriesOf(keys, entries);
    }

    /** The same, of keys already taken. */
    static List<String> entriesOf(Set<SaidAlike> keys, Map<SaidAlike, String> entries) {
        List<String> told = new ArrayList<>();
        for (SaidAlike key : keys) {
            told.add(Objects.requireNonNull(entries.get(key),
                    "an entry is written for every gap a search went without"));
        }
        return told;
    }

    /**
     * What each search the decision section shows went without, by the copies of the model's code
     * it is about.
     *
     * <p>Joined on the copies and not on a condition's number: the two readings number their
     * conditions apart, and the copies are what both of them name. A gap is told of a comparison
     * only when every copy it is about is one the comparison was read at, so a condition that
     * several comparisons put on the way does not carry the reason of one of them to another.
     * Kept with the search it came from, which is what tells the rules apart.
     */
    private static final class WentWithout {

        /** What one search went without at the comparison asked about. */
        record Told(SettledAt search, List<ConditionGap> gaps) { }

        /** Compared by identity: one is made per gap met, and a gap is a deep value to hash. */
        private record Detail(int met, SettledAt search, ConditionGap gap,
                              ModelOccurrences copies) { }

        private final BehaviorReport behavior;
        private Map<ModelOccurrence, List<Detail>> byCopy;

        /** Built on the first ask, which a page with no line to point from never makes. */
        WentWithout(BehaviorReport behavior) {
            this.behavior = behavior;
        }

        private Map<ModelOccurrence, List<Detail>> byCopy() {
            if (byCopy == null) {
                byCopy = new HashMap<>();
                int met = 0;
                for (SettledAt came : unsettledShown(behavior)) {
                    for (ConditionGap gap : came.leftOut()) {
                        ModelOccurrences copies = came.at().saidOnTheWay().of(gap);
                        Detail detail = new Detail(met++, came, gap, copies);
                        for (ModelOccurrence copy : copies) {
                            byCopy.computeIfAbsent(copy, _ -> new ArrayList<>()).add(detail);
                        }
                    }
                }
            }
            return byCopy;
        }

        /**
         * What each search went without that is about nothing but copies of {@code readAt}, in the
         * order the decision section shows the searches and, within one, the order of its gaps.
         */
        List<Told> at(ModelOccurrences readAt) {
            Set<ModelOccurrence> read = new HashSet<>(readAt.inOrder());
            Set<Detail> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            List<Detail> about = new ArrayList<>();
            for (ModelOccurrence copy : readAt) {
                for (Detail each : byCopy().getOrDefault(copy, List.of())) {
                    if (read.containsAll(each.copies().inOrder()) && seen.add(each)) {
                        about.add(each);
                    }
                }
            }
            about.sort(Comparator.comparingInt(Detail::met));
            List<Told> told = new ArrayList<>();
            List<ConditionGap> gaps = null;
            SettledAt of = null;
            for (Detail each : about) {
                if (each.search() != of) {
                    of = each.search();
                    gaps = new ArrayList<>();
                    told.add(new Told(of, gaps));
                }
                gaps.add(each.gap());
            }
            return told;
        }
    }

    /**
     * What stopped a derivation, in the words this document promises its reader.
     *
     * <p>Here and not where the position was found. The measure carries which kind of thing stopped
     * it, and the sentence for one is a report's — written where the finding was made, an English
     * phrase travelled inside the finding, which is how a value that was never words came to be
     * printed by whoever called {@code String.valueOf} on it.
     */
    static Message whyUnread(UndividedPosition.Reason reason) {
        return switch (reason) {
            // The three a rule reaches, written about the rule: the line these appear on names it,
            // so a sentence saying "a rule about it" would name the rule and then not say so.
            case UNSUPPORTED_SYNTAX -> new ReportMessage.WrittenInAFormNotRead();
            // Written about the choice and not about the rule at this position: that one was read,
            // and an author sent after its form would rewrite what is not the difficulty.
            case UNREAD_ALTERNATIVE_OF_A_CHOICE -> new ReportMessage.LeftOpenByAnUnreadAlternative();
            // Written about the rules together and not about this one. What ran out is the
            // allowance for the values they leave between them, and two rules cheap on their own
            // can have an answer that is not — so a sentence naming this rule would be telling a
            // reader to change something that may not be why.
            case EXACT_VALUES_TOO_COSTLY -> new ReportMessage.TheValuesLeftAreMoreThanWorkedOut();
            case BEHAVIOR_DISTINCTIONS_TOO_COSTLY ->
                    new ReportMessage.WhatTheRulesTellApartIsMoreThanWorkedOut();
            case UNSUPPORTED_DOMAIN -> new ReportMessage.ComparedAgainstValuesNoLineIsDrawnOn();
            case LINE_AT_A_NUMBER_NO_RATIO_HOLDS -> new ReportMessage.TheLineFallsAtAnInexactNumber();
            case LINE_SIDE_NOT_WORKED_OUT -> new ReportMessage.AValueBesideTheLineIsNotWritten();
            case UNRESOLVED_CASE_PAIRING -> new ReportMessage.HowTheCasePositionsPairIsUnknown();
            case SEVERAL_LINES_IN_ONE_RULE -> new ReportMessage.SeveralLinesHeldTogether();
            case RELATION_NOT_SHOWN_TO_REACH_EVERY_VALUE ->
                    new ReportMessage.ARelationNotShownToReachEveryValue();
            case RELATION_NOT_SHOWN_REACHED_AT_EVERY_VALUE ->
                    new ReportMessage.ARelationNotShownReachedFromEveryValue();
            case RELATION_SHOWN_OVER_A_REGION -> new ReportMessage.ARelationShownOverARegion();
            case RULE_RELATING_TWO_VALUES -> new ReportMessage.ItRelatesTwoValues();
            case RULE_RELATING_ELEMENTS -> new ReportMessage.ItRelatesTheElements();
            case RULE_RELATING_TWO_ELEMENTS_OF_ONE_CONTAINER ->
                    new ReportMessage.ItRelatesTwoElementsOfOneContainer();
            case RULE_ABOUT_A_REMAINDER_NO_POSITION_HOLDS ->
                    new ReportMessage.ItIsAboutARemainderNoPositionHolds();
            case EVALUATION_STOPS_NOT_FULLY_READ ->
                    new ReportMessage.WhatARunWorksOutToEvaluateItIsNotReadToTheEnd();
            case RULE_ABOUT_A_RUN -> new ReportMessage.ItIsAboutWhatTheValuesComeTo();
            case RULE_ABOUT_A_REMAINDER -> new ReportMessage.ItIsAboutARemainder();
            case RULE_MEASURED_ON_ITS_RUNS -> new ReportMessage.ItComparesWhatARunWorksOut();
            // What the rule does to the position, and not what this measure could not hold. An
            // author reading "this compiler does not read it" would go and rewrite a rule that was
            // read from end to end, and one told the position is divided would go looking for the
            // class on the other side of a rule that refuses everything there.
            case POSITION_RESTRICTED_TO_WHAT_A_RULE_ADMITS ->
                    new ReportMessage.ItRestrictsThePosition();
            case RULE_ABOUT_A_DERIVED_VALUE -> new ReportMessage.ItIsAboutADerivedValue();
            case RULE_ABOUT_AN_ELEMENT_OF_SEVERAL_CONTAINERS ->
                    new ReportMessage.ItIsAboutAnElementOfOneOfSeveral();
            case RULE_CUTS_NOTHING -> new ReportMessage.ItCutsNothing();
            case RULE_ANSWERS_NOWHERE -> new ReportMessage.EveryRunReachingItStops();
            case RULE_TELLS_NOTHING_APART -> new ReportMessage.EveryValueComesOutOneSide();
            case CLASSES_NOT_COMPOSED -> new ReportMessage.TheClassesAreNotOneList();
            case RULE_CUTS_OUTSIDE_WHAT_THE_QUANTITY_HOLDS ->
                    new ReportMessage.ItCutsOutsideWhatTheQuantityHolds();
            case NOTHING_ARRIVES_AT_THE_RULES_LINE -> new ReportMessage.NoRowArrivesAtItsLine();
            case NOTHING_ARRIVES_AT_THE_RELATION -> new ReportMessage.NoRowArrivesAtTheRelation();
            case RULE_NEVER_TURNS_ON_THIS_LINE -> new ReportMessage.ItNeverTurnsOnThisLine();
            case RULE_MEANING_NOT_READ -> new ReportMessage.APartOfItWasNotRead();
            case NON_AFFINE_PRODUCT -> new ReportMessage.ItComparesAProductOfTwoValues();
            case NON_CONSTANT_DIVISOR -> new ReportMessage.ItComparesAQuotientByAValue();
            case NON_CONSTANT_REMAINDER_DIVISOR -> new ReportMessage.ItComparesARemainderByAValue();
            // And the four a position reaches, written about the position, because that is all
            // there is: nothing observed a rule to name. Which reasons reach which of the two is
            // settled by the authority a reason belongs to, so no reason is written both ways.
            case RULES_NOT_READ_AT_ALL -> new ReportMessage.TheRulesWereNotReached();
            case TYPE_UNRESOLVED -> new ReportMessage.ItsTypeWasNotWorkedOut();
        };
    }

    /** What a rule left open about {@code subject}, in the words this document promises its
     *  reader. Here for the reason {@link #whyUnread} gives. */
    private static Message asked(StandingQuestion question, String subject) {
        return switch (question) {
            case StandingQuestion.Exact it -> switch (it.obligation()) {
                case ADMITTED_VALUES -> new ReportMessage.WhichValuesMayStandAt(subject);
                case BOUNDARY -> new ReportMessage.WhereTheValuesStopOn(subject);
            };
            // Neither phrase names the place, which is why they do not read like the two above:
            // what such a rule asks is what nothing worked out, and the place beside this is where
            // a reader is sent to look at the rule.
            //
            // Two phrases, because two different things are undecided and a reader acts on them
            // differently. One says the rule restricts the values there and nothing worked out
            // whether it also puts an end; the other says nothing worked out what the rule does at
            // all.
            case StandingQuestion.BoundaryUndetermined _ ->
                    new ReportMessage.WhetherTheValuesStopOn(subject);
            case StandingQuestion.NothingClassifiesIt _ ->
                    new ReportMessage.WhatThisRuleStatesAbout(subject);
            // A third: the rule's classes stand, and what nothing worked out is which of them some
            // values are in.
            case StandingQuestion.RegionUndetermined _ ->
                    new ReportMessage.WhichClassSomeValuesAreIn(subject);
        };
    }

    /**
     * Which of the names a question carries a reader is shown.
     *
     * <p>The reader's choice and not the measure's. What a line falls on is shown where there is
     * one, since that is what tells two questions at one position apart; the position is what is
     * left.
     */
    private static String subjectOf(PartitionEvidence.Unanswered asked) {
        return asked.measure() != null ? asked.measure() : asked.at();
    }

    /** Where the step a stop finding is said of is written. */
    private static SourcePos whereTheStepIs(Adequacy.Finding finding) {
        return switch (finding.about()) {
            case About.AStepThatMayStopARun(var it) -> it.at();
            case About.AStepWhoseStopIsNotShown(var it) -> it.at();
            default -> throw new IllegalArgumentException("no step: " + finding.about());
        };
    }

    /**
     * Where a run of the behavior stops short of an answer: how many steps some run is shown to
     * stop at, and at how many whether one does is not resolved, and under that each of them, in
     * the order they are written. Nothing where neither is said of any step.
     *
     * <p>Each step is named where it is written, and said whatever comes after it: a run stopped
     * there gets to no rule after it. The region that keeps the step's runs going is the step's,
     * said once: under the stop shown where there is one.
     */
    void stops(StringBuilder out, BehaviorReport behavior, SourceId declaredIn, Page page) {
        SourceRendering rendering = page.rendering();
        // In the order the steps are written. The walk meets a closure's body where the closure
        // is written and a run gets to it where the closure is applied, so the order the walk met
        // them in is no order of the run's, and two ways of writing one call would list the same
        // steps apart.
        List<Adequacy.Finding> said = behavior.findings().stream()
                .filter(f -> f.about() instanceof About.AStepThatMayStopARun
                        || f.about() instanceof About.AStepWhoseStopIsNotShown)
                .sorted(Comparator.comparing(AdequacyReport::whereTheStepIs,
                        SourcePos.IN_A_STEADY_ORDER))
                .toList();
        if (said.isEmpty()) {
            return;
        }
        Set<SourcePos> aStopShown = new HashSet<>();
        for (Adequacy.Finding f : said) {
            if (f.about() instanceof About.AStepThatMayStopARun(var it)) {
                aStopShown.add(it.at());
            }
        }
        measureLine(out, new ReportMessage.Stops(), page,
                page.say(new ReportMessage.StopCounts(aStopShown.size(),
                        said.size() - aStopShown.size())));
        for (Adequacy.Finding f : said) {
            if (f.about() instanceof About.AStepThatMayStopARun(var it)) {
                String step = writtenAtSaid(it.at(), rendering, declaredIn);
                Message how = it.shown().isEmpty()
                        ? new ReportMessage.StopsAtThisConstruction(constructionsAsk(
                                constructionsAsked(it.constructions()), page, rendering,
                                declaredIn))
                        : it.shown().getFirst().at().isEmpty()
                                && it.shown().getFirst().structure().isEmpty()
                                ? new ReportMessage.AnyRunStopsInAnOperation(
                                        it.shown().getFirst().operation())
                                : new ReportMessage.StopsInAnOperationAt(
                                        it.shown().getFirst().operation(),
                                        valuesSaid(it.shown().getFirst(), page));
                marked(out, f, page, new ReportMessage.StepMayStopARun(step, how,
                        everyRunStopsAt(it.everyRunStops(), page)));
                keepingSaid(it, page, out);
            }
            if (f.about() instanceof About.AStepWhoseStopIsNotShown(var it)) {
                marked(out, f, page, new ReportMessage.StepStopNotShown(
                        writtenAtSaid(it.at(), rendering, declaredIn),
                        stopsNotShownSaid(it.notShown(), page, rendering, declaredIn),
                        aRunGettingThereStopsAt(it.everyRunStops(), page),
                        constructionsNotShownSaid(it.asks(), page, rendering, declaredIn)));
                if (!aStopShown.contains(it.at())) {
                    keepingSaid(it, page, out);
                }
            }
        }
    }

    /** The value of the input {@code shown} rests on, as a reader would write it: the number at
     *  each place it is asked of, in the order the input declares its places. */
    private static String valuesSaid(AStopShown shown, Page page) {
        List<String> each = new ArrayList<>();
        for (AStopShown.NumberAt at : shown.at()) {
            each.add(at.place() + " = " + at.number());
        }
        each.addAll(listsSaid(shown.structure()));
        return listed(page, each);
    }

    /**
     * The lists a value of the input holds, as {@code structure} says them: a list whose length is
     * said written out whole, an element nothing fixes written {@code …}; and an element of a list
     * whose length is not said, by its index.
     */
    private static List<String> listsSaid(List<InputFact> structure) {
        Map<TermPath, Integer> lengths = new LinkedHashMap<>();
        Map<TermPath, Map<Integer, BigInteger>> elements = new LinkedHashMap<>();
        for (InputFact fact : structure) {
            switch (fact) {
                case InputFact.ListLength(var list, int length) -> lengths.put(list, length);
                case InputFact.ListElement(var list, int index, var number) ->
                        elements.computeIfAbsent(list, _ -> new TreeMap<>()).put(index, number);
            }
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<TermPath, Integer> length : lengths.entrySet()) {
            Map<Integer, BigInteger> held = elements.getOrDefault(length.getKey(), Map.of());
            List<String> written = new ArrayList<>();
            for (int index = 0; index < length.getValue(); index++) {
                BigInteger number = held.get(index);
                written.add(number == null ? "…" : number.toString());
            }
            out.add(length.getKey() + " = [" + String.join(", ", written) + "]");
        }
        elements.forEach((list, held) -> {
            if (!lengths.containsKey(list)) {
                held.forEach((index, number) -> out.add(list + "[" + index + "] = " + number));
            }
        });
        return out;
    }

    /**
     * Which arms of the body the rows go through.
     *
     * <p>Called the arms, and never the paths. Going through both arms of two nested conditions is four
     * arms and says nothing about their combinations, and a report that said "paths covered" would
     * invite an author to stop looking exactly where there is more to find.
     */
    void branch(StringBuilder out, String module, BehaviorReport behavior,
                               SourceId declaredIn, Page page,
                               CoveredOnlyByRowsThatDoNotHold onlyByRowsThatDoNotHold,
                               MarksWritten marks) {
        SourceRendering rendering = page.rendering();
        Adequacy.BranchEvidence branch = behavior.branch();
        if (branch == null) {
            return;
        }
        ReportMeasurement<ArmSummary> measured = ReportMeasurement.of(branch.measured());
        if (!measured.counted()) {
            // The measure's own answer, translated. Nothing here works out why from the row count or
            // the kind of behavior: those correlate with the reason and are not it, and the line an
            // author reads is the one place that difference shows.
            sayWhy(out, new ReportMessage.Branch(), measured.reason(), page);
            return;
        }
        // The two numbers, and nothing beside them qualifying every arm at once. What is uncertain
        // about the arms is uncertain of particular ones, and each of those is said under this line
        // by the arm it is about: the difference between the numbers is walked here rather than
        // summarised. A word for the whole measure said "a row was not read" over a behavior whose
        // rows all ran and a fork nobody could tell apart, and the arms it certainly does not reach
        // went unnamed under it.
        ArmSummary arms = measured.get();
        measureLine(out, new ReportMessage.Branch(), page,
                arms.covered() + "/" + arms.counted());
        // What the numbers are counted out of, where something has shown that set to be short of an
        // arm. Said before the arms themselves, since it qualifies the denominator rather than
        // adding to what is missing from it, and it says what it is: the model is not wrong here,
        // an analysis this compiler made is.
        if (!arms.census().settled()) {
            out.append("      · ")
                    .append(page.say(new ReportMessage.ARowWentThroughAnArmProvenUnreached()))
                    .append('\n');
        }
        // Arms this counts as one that it cannot show are one, said once per fork rather than once
        // per arm of it: a count holding two predicates where it says one is what would otherwise
        // report a behavior complete over something nothing ran.
        for (ArmExclusion left : arms.exclusions()) {
            noted(out, page, new ReportMessage.WhichRuleDecidesTheForkIsUnknown(
                    left.fork().module(), module + "." + behavior.name()));
        }
        // Every arm the count holds and no row goes through, said here or under the findings below.
        // An arm a row that never finished might have gone through is a question and not a gap, so
        // it is named as one: told to write a row for it, an author may be told to write one they
        // have written, and left to the number alone a reader is shown a difference with nothing
        // under it to act on.
        for (ArmObligation.Counted open : arms.undecided()) {
            out.append("      ? ").append(page.say(new ReportMessage.UndecidedWhetherARowGoesThrough(
                            ArmVocabulary.label(open.display()),
                            behavior.placeOf(open.display()).said(rendering, declaredIn),
                            onAPremise(open.premises()))))
                    .append(NEW_LINE);
        }
        // Whatever findings there are, and no second opinion about whether there may be any. Which
        // arms may be named is settled where they are collected, so a condition repeated here would
        // be the same rule kept in two places, which is how the reading and the numbers came to
        // disagree before.
        //
        // The position alone where the arm is in the module's own source, which the section this is
        // under already names. It is not always: a body is spliced into whatever calls it, so an arm
        // written in a helper another module declares is in that module's file, and there the file
        // is named with it.
        for (ReportedFinding f : behavior.reported()) {
            if (f.about() instanceof About.AnArmNoRowGoesThrough(var arm)) {
                marked(out, f.finding(), page, new ReportMessage.NoRowGoesThrough(
                        ArmVocabulary.label(arm), f.at().said(rendering, declaredIn)));
            }
        }
        for (CoveredOnlyByRowsThatDoNotHold.Covered<ArmObligation.Counted> covered
                : onlyByRowsThatDoNotHold.arms()) {
            String arm = ArmVocabulary.label(covered.obligation().display());
            String at = behavior.placeOf(covered.obligation().display()).said(rendering,
                    declaredIn);
            String rows = rowsThatDoNotHold(covered.by(), behavior.rowPlace(), page, declaredIn);
            onlyRowsThatDoNotHold(out, marks, covered.by(), page,
                    new ReportMessage.OnlyARowThatDoesNotHoldGoesThrough(arm, at, rows),
                    new ReportMessage.OnlyRowsThatDoNotHoldGoThrough(arm, at, rows));
        }
    }

    /**
     * The two classes of a combination, in the words a report writes for a class of a position.
     *
     * <p>Both positions and both classes, and in a steady order: a class id is unique within its
     * axis and not across two, and what a combination is of is a pair rather than an order of them.
     */
    private static String twoClasses(ObligationIdentity.OfAFallbackPairCell combination,
                                     Page page) {
        List<String> each = combination.inOrder().stream()
                .map(one -> page.say(new ReportMessage.ClassAt(one.classId(),
                        String.valueOf(one.at())))).toList();
        String said = each.getLast();
        for (int i = each.size() - 2; i >= 0; i--) {
            said = page.say(new ReportMessage.With(each.get(i), said));
        }
        return said;
    }

    /**
     * What kept a combination owed that no way of the body read whole reads, as the line under it
     * says it.
     *
     * <p>What the body holds that the reading stopped at, and where it can be said where: a
     * function is written somewhere a reader can open, and the other reasons are about a way, which
     * has no one place.
     */
    private static String whyKept(WhyKept why, Page page, SourceId declaredIn) {
        return page.say(switch (why) {
            case WhyKept.AFunctionReadAsAWhole function ->
                    new ReportMessage.TheFunctionWasReadAsAWhole(
                            function.at().said(page.rendering(), declaredIn),
                            reasons(page, function.shortfalls().stream()
                                    .map(each -> page.say(shortfall(each))).toList()));
            case WhyKept.AWayReadInPart(var cause) ->
                    new ReportMessage.WhatTheWayReadsTogetherWasNotRead(wayReadInPart(cause));
            case WhyKept.ADecisionNothingNames() -> new ReportMessage.ADecisionNothingNames();
            case WhyKept.ARuleNoDecisionReads(var at) ->
                    new ReportMessage.ARuleNoDecisionReads(String.valueOf(at));
        });
    }

    /** One use of a function that is not an operation applying it once to each element of a
     *  position, as the line under a combination says it. */
    private static Message shortfall(WhyKept.Shortfall shortfall) {
        return switch (shortfall) {
            case WhyKept.Shortfall.NotOnlyByOperations() ->
                    new ReportMessage.SomethingElseAppliesIt();
            case WhyKept.Shortfall.ToSomeOfTheElements(var operation, var applied) ->
                    switch (applied) {
                        case TO_EVERY_ELEMENT -> new ReportMessage.ItAppliesToEveryElement(operation);
                        case UNTIL_ONE_HOLDS -> new ReportMessage.ItAppliesUntilOneHolds(operation);
                        case UNTIL_ONE_FAILS -> new ReportMessage.ItAppliesUntilOneFails(operation);
                        case AT_MOST_ONE -> new ReportMessage.ItAppliesToOneAtMost(operation);
                        case TO_SOME -> new ReportMessage.ItAppliesToSome(operation);
                    };
            case WhyKept.Shortfall.OverNoPosition(var operation) ->
                    new ReportMessage.ItAppliesOverNoPosition(operation);
        };
    }

    /** What a way of the body holds that the reading has no words for, by what it is short of. */
    private static Message wayReadInPart(PathAccess.Unsupported.Why cause) {
        return switch (cause) {
            case NO_WAY_IN_CAN_BE_NAMED -> new ReportMessage.AWayGoesToAForkNoPositionNames();
            case WAYS_NOT_ENUMERABLE -> new ReportMessage.TheWaysCouldNotAllBeWrittenDown();
            case WAYS_NOT_TOLD_APART -> new ReportMessage.AWayGoesToAnArmWhoseWaysAreNotToldApart();
            case MORE_WAYS_IN_THAN_ARE_READ -> new ReportMessage.AForkHasMoreWaysInThanAreRead();
            case RUNS_WHERE_SOMETHING_CALLS_IT -> new ReportMessage.AWayRunsInsideAFunctionValue();
            case THE_CONSTRUCTION_DECIDES_IT -> new ReportMessage.AWayIsTakenByAnAttempt();
        };
    }

    /**
     * How many rewrites of the body some row tells apart, out of the rewrites put to the rows.
     *
     * <p>Beside the arms and never among them: a row goes through an arm whatever the arm answers,
     * so the arms can be counted in full over rows none of which would notice one answering as its
     * sibling. A rewrite left open is counted out of the number and said beside it, since nothing
     * showed it to be a gap; one shown to be is said under the line, one to a line.
     */
    private void replacement(StringBuilder out, BehaviorReport behavior, String module,
                             SourceId declaredIn, Page page) {
        ReplacementEvidence replacement = behavior.evidence().replacement();
        if (replacement == null) {
            return;
        }
        ReportMeasurement<ReplacementEvidence.Summary> measured =
                ReportMeasurement.of(replacement.measured());
        if (!measured.counted()) {
            sayWhy(out, new ReportMessage.Replacement(), measured.reason(), page);
            return;
        }
        ReplacementEvidence.Summary rewrites = measured.get();
        String open = rewrites.undecided() == 0 ? ""
                : "   " + page.say(new ReportMessage.LeftOpen(rewrites.undecided()));
        measureLine(out, new ReportMessage.Replacement(), page, rewrites.noticed() + "/"
                + (rewrites.noticed() + rewrites.unnoticed()) + open);
        // Each said by what tells it from the others of the body, in RewriteVocabulary's words. An
        // arm's by the arm and the arm it answered as, with the fork's place once: both arms are of
        // the one fork. A fork in code this build holds no source of has no place here to give, and
        // the place the finding is shown at is the behavior's, which is not where the fork is. The
        // body answering one value is told from another by the value, and said by the row that
        // came to it.
        Map<Replacement, String> said = behavior.rewritesSaid(module, declaredIn, page);
        for (ReportedFinding f : behavior.reported()) {
            if (f.finding().about() instanceof About.ARewriteNoRowTellsApart(
                    var _, var written, var _, var _, var _)) {
                marked(out, f.finding(), page, new ReportMessage.NoRowWouldComeOutDifferently(
                        said.get(written.replacement())));
            }
        }
        // A rewrite left open is said the same way, by what it is and where, and not marked as a
        // gap: nothing showed that no row tells it apart, only that nothing here could decide.
        for (ReplacementEvidence.Rewrite each : undecidedRewrites(replacement)) {
            out.append("      ? ").append(page.say(
                            new ReportMessage.NotDecidedWhetherARowWouldComeOutDifferently(
                                    said.get(each.replacement()))))
                    .append(NEW_LINE);
        }
    }

    /**
     * One rewrite of a body in the words a report uses for it, wherever it is said.
     *
     * <p>{@code at} is where the rewrite is shown, already said, and is used by the rewrites that
     * have a place in a source this compilation holds. An arm by the arm and the arm it answered
     * as, with the fork's place once: both arms are of the one fork. A fold by its place where it
     * has one here, and by the definition that wrote it where it has not. The body answering one
     * value is told from another by the value, and said by the row that came to it.
     */
    private static Message rewriteSaid(ReplacementAsWritten written,
                                       ReplacementReportAnchor reportAt, String at, String module,
                                       Page page) {
        return switch (written) {
            case ReplacementAsWritten.OfAnArm rewrite -> switch (reportAt) {
                case ReplacementReportAnchor.AtTheFork _ -> new ReportMessage.AnArmAnsweredAs(
                        RewriteVocabulary.rewritten(rewrite), at,
                        RewriteVocabulary.answeredAs(rewrite));
                case ReplacementReportAnchor.AtTheBehavior _ ->
                        new ReportMessage.AnArmOutOfSightAnsweredAs(
                                RewriteVocabulary.rewritten(rewrite),
                                RewriteVocabulary.answeredAs(rewrite),
                                RewriteVocabulary.outOfSight(rewrite, module));
                case ReplacementReportAnchor.AtTheWalk _ -> throw new IllegalStateException(
                        "a rewrite of an arm shown at a walk: " + rewrite);
            };
            case ReplacementAsWritten.ByOneAnswer one -> new ReportMessage.TheBodyAlwaysAnswered(
                    RewriteVocabulary.answeredBy(one, page));
            case ReplacementAsWritten.OfAWalk walk -> switch (reportAt) {
                case ReplacementReportAnchor.AtTheWalk _ ->
                        new ReportMessage.TheFoldAt(at, RewriteVocabulary.walked(walk));
                case ReplacementReportAnchor.AtTheBehavior _ -> new ReportMessage.TheFoldOutOfSight(
                        RewriteVocabulary.outOfSight(walk, module),
                        RewriteVocabulary.walked(walk));
                case ReplacementReportAnchor.AtTheFork _ -> throw new IllegalStateException(
                        "a rewrite of a walk shown at a fork: " + walk);
            };
        };
    }

    /**
     * How many of the combinations the body settles a value by the rows were seen making.
     *
     * <p>The count and the gaps beside it.
     *
     * <p>The meetings the measure would not walk, and the ones it could not join to what a run
     * records, are said beside the count rather than folded into it. Each of the second is then
     * said under it by where it is written and why. What they hold is combinations nobody
     * counted, and a reader told only the ratio would take a behavior measured in part for one
     * measured in full.
     *
     * <p>Every group that has combinations no row makes is said once, as what it is made of, and
     * under it the sets of its choices that no row makes, one to a line the way an arm or a
     * decision rule is. A set of one choice is a combination of the body and is said by the ways a
     * run can make it; a set of more is said by the outcomes it takes. Then every combination only
     * rows that do not hold make, one to a line and under it which combination it is, so that two
     * of them are two things to act on. Said by the places a run making it is seen at and never by
     * the decisions the account keys it on, which are in terms that would show an author
     * comparisons they did not write ({@link BehaviorReport#waysOf}).
     */
    private void interaction(StringBuilder out, BehaviorReport behavior,
                             InteractionEvidence meetings,
                             List<CoveredOnlyByRowsThatDoNotHold.Covered<
                                     ObligationIdentity.OfACombinationOfDecisions>> onlyBy,
                             SourceId declaredIn, Page page,
                             MarksWritten marks) {
        Optional<InteractionEvidence.RowsMeeting> made = meetings.made().made();
        // What the count leaves out, by both ways a meeting is left out of it.
        StringBuilder held = new StringBuilder();
        if (!meetings.asked().notMeasured().isEmpty()) {
            held.append("   ").append(page.say(new ReportMessage.MeetingsNotWalked(
                    meetings.asked().notMeasured().size())));
        }
        if (!meetings.asked().notJoined().isEmpty()) {
            held.append("   ").append(page.say(new ReportMessage.MeetingsNotJoined(
                    meetings.asked().notJoined().size())));
        }
        measureLine(out, new ReportMessage.Interaction(), page, page.say(made
                .<Message>map(rows -> new ReportMessage.InteractionCombinations(
                        rows.met().size() + "/" + meetings.counted()))
                .orElseGet(() -> new ReportMessage.InteractionCombinationsUncounted(
                        meetings.counted(), ReasonProse.of(meetings.made().why()).sentence())))
                + held.toString());
        // The meetings no combination is asked of, each by where it is written and why, since the
        // count beside them says nothing of what is left unmeasured.
        int number = 0;
        for (UnjoinedMeeting each : meetings.asked().notJoined()) {
            number++;
            out.append("      ? ").append(page.say(new ReportMessage.TheMeetingIsNotJoined(number,
                    whereWritten(each.at(), page, declaredIn),
                    phrase("not-joined", each.why())))).append(NEW_LINE);
        }
        for (UnobservedGroup group : behavior.unobserved()) {
            decidedTogether(out, group, declaredIn, page);
            for (UnobservedChoices missing : group.choices()) {
                Adequacy.Finding finding = missing.finding().finding();
                Message premise = onAPremise(finding);
                marked(out, finding, page, missing.count() == 1
                        ? finding.established()
                                ? new ReportMessage.NoRowMakesThisCombination(premise)
                                : new ReportMessage.UndecidedWhetherARowMakesThisCombination(
                                        premise)
                        : finding.established()
                                ? new ReportMessage.NoRowMakesAnyOfTheseCombinations(
                                        missing.count(), premise)
                                : new ReportMessage.UndecidedWhetherARowMakesAnyOfThese(
                                        missing.count(), premise));
                // One combination is a requirement of the body, with the ways a run can make it;
                // more are a set of them, which has what its outcomes share and nothing a single
                // run is held to.
                ways(out, missing.combination() != null ? behavior.waysOf(missing.combination())
                        : List.of(group.fixedConditionsOf(missing)), declaredIn, page);
            }
        }
        for (CoveredOnlyByRowsThatDoNotHold.Covered<ObligationIdentity.OfACombinationOfDecisions>
                covered : onlyBy) {
            String rows = rowsThatDoNotHold(covered.by(), behavior.rowPlace(), page, declaredIn);
            onlyRowsThatDoNotHold(out, marks, covered.by(), page,
                    new ReportMessage.OnlyARowThatDoesNotHoldMakesThisCombination(rows),
                    new ReportMessage.OnlyRowsThatDoNotHoldMakeThisCombination(rows));
            ways(out, behavior.waysOf(covered.obligation()), declaredIn, page);
        }
    }

    /**
     * What a group of the body's decisions is made of, said once above the patterns of it.
     *
     * <p>The way in that every choice of the group is under, and for each factor the outcomes it
     * can come out as. A pattern says which outcome it takes at the factors it names and leaves the
     * others unsaid, so where it names none — every choice of the group is missing — this is all a
     * reader is told of what the group is.
     */
    private static void decidedTogether(StringBuilder out, UnobservedGroup group,
                                        SourceId declaredIn, Page page) {
        out.append("      ").append(page.say(new ReportMessage.DecidedTogether()))
                .append(NEW_LINE);
        for (ShownCondition each : group.wayIn()) {
            out.append("          · ").append(page.say(new ReportMessage.Under(
                    said(each, declaredIn, page)))).append(NEW_LINE);
        }
        for (List<FactorOutcome> factor : group.factors()) {
            out.append("          · ").append(factor.stream()
                    .map(outcome -> listed(page, outcome.shown().stream()
                            .map(each -> said(each, declaredIn, page)).toList()))
                    .collect(Collectors.joining(" / "))).append(NEW_LINE);
        }
    }

    /**
     * Which combination a line is about, one condition to a line.
     *
     * <p>Where a run can make it more than one way, each way under a word that says it is one of
     * them. The combination is one requirement however many places record it, and a run makes it by
     * doing all of some one way — so the ways are alternatives, and a list run together would read
     * as one way a run has to do all of.
     */
    private static void ways(StringBuilder out, List<List<ShownCondition>> ways,
                             SourceId declaredIn, Page page) {
        for (int i = 0; i < ways.size(); i++) {
            if (ways.size() > 1) {
                out.append("          ").append(page.say(i == 0 ? new ReportMessage.WaysEither()
                        : new ReportMessage.WaysOr())).append(NEW_LINE);
            }
            for (ShownCondition read : ways.get(i)) {
                condition(out, read, declaredIn, page);
            }
        }
    }

    /** One condition of a rule or a combination, on a line of its own under it. */
    private static void condition(StringBuilder out, ShownCondition read, SourceId declaredIn,
                                  Page page) {
        out.append("          · ").append(said(read, declaredIn, page)).append(NEW_LINE);
    }

    /**
     * Which rules of the decision the body states the rows take.
     *
     * <p>Beside the arms and never among them. An arm is one branch the author wrote and a rule is
     * one way through the body: two rules can go through one arm, and a body whose arms answer
     * alike states two rules that one row through each arm covers. Folded into the branch line,
     * the second of those would have been reported as covered by the first.
     *
     * <p>The rules the body states and the ones some row was seen taking, and no ratio between
     * them and what is owed. A rule no row takes may be one nothing can stand in, which is settled
     * against the model and is settled for some of them and not others — so a denominator here
     * would be counting rules as gaps that nothing has shown to be gaps. What is owed a row is
     * said under this, one entry apiece, by the findings that established it, and what nothing
     * settled either way is said after them in the words its own search came back with.
     */
    void decision(StringBuilder out, BehaviorReport behavior,
                  SourceId declaredIn, Page page,
                  CoveredOnlyByRowsThatDoNotHold onlyByRowsThatDoNotHold, MarksWritten marks) {
        DecisionEvidence decision = behavior.evidence().decision();
        if (decision == null) {
            return;
        }
        // A reading that stopped comes back with none of the body's rules rather than some of
        // them, so an empty list is two facts — a body that decides nothing, and a body whose ways
        // this compiler would not hold apart. Said before the count, because a reader shown
        // `rules 0` under a body of many ways has been told the opposite of what happened.
        if (!decision.derivation().isEmpty()) {
            measureLine(out, new ReportMessage.Decision(), page,
                    page.say(new ReportMessage.DecisionNotFullyRead()));
            return;
        }
        // And a body every way of which stops states no rule and is told all the same: where its
        // runs stop is what this section says of each such way. So is a way nothing decided about,
        // which may be one.
        if (!rulesAreTold(decision) && decision.read().everyRunStops().isEmpty()
                && decision.read().undecided().isEmpty()) {
            return;
        }
        // Absent where nothing was read, which is not a count of none: a build that ran no row did
        // not see the rows take none of the rules, it saw nothing. Said the way every other
        // measure here says it, in the words the reason itself carries.
        Measure<DecisionEvidence.RowsPlaced> took = decision.took();
        measureLine(out, new ReportMessage.Decision(), page, page.say(took.made()
                .<Message>map(placed -> new ReportMessage.DecisionCounts(decision.rules().size(),
                        placed.rules().size()))
                .orElseGet(() -> new ReportMessage.DecisionCountsUntaken(decision.rules().size(),
                        ReasonProse.of(took.why()).sentence()))));
        for (ReportedFinding f : behavior.reported()) {
            if (!(f.finding().about() instanceof About.ARuleNoRowTakes rule)) {
                continue;
            }
            marked(out, f.finding(), page, f.finding().established()
                    ? new ReportMessage.NoRowTakesADecisionRule(onAPremise(f.finding()))
                    : new ReportMessage.UndecidedWhetherARowTakesADecisionRule(
                            onAPremise(f.finding())));
            // Every condition of it, so that two rules of one behavior are told apart by what a
            // reader is shown. The sentence above says only which behavior, because what tells the
            // rules apart is the proposition each condition is keyed on and that is written the
            // one way round an account needs rather than the way the author wrote it.
            for (ShownCondition read : behavior.readingsOf(rule.ruled())) {
                condition(out, read, declaredIn, page);
            }
        }
        for (CoveredOnlyByRowsThatDoNotHold.Covered<DecisionReading.Stated> covered
                : onlyByRowsThatDoNotHold.rules()) {
            String rows = rowsThatDoNotHold(covered.by(), behavior.rowPlace(), page, declaredIn);
            onlyRowsThatDoNotHold(out, marks, covered.by(), page,
                    new ReportMessage.OnlyARowThatDoesNotHoldTakesADecisionRule(rows),
                    new ReportMessage.OnlyRowsThatDoNotHoldTakeADecisionRule(rows));
            for (ShownCondition read : behavior.readingsOf(covered.obligation().display())) {
                condition(out, read, declaredIn, page);
            }
        }
        // And the rules nothing settled, one entry apiece and described the way a finding's rule
        // is. This compiler could not tell whether a row is owed at any of them, so what is left to
        // decide it is the reader — a row written by hand, a reason the way cannot be taken, a
        // model written differently — and every one of those starts from which way it is and what
        // the search went without on it.
        //
        // One entry per place the rule is stated at that the model leaves open. Each was searched
        // along its own way — a helper's rule stands once per call of it — and what one search
        // came to and went without is not what another did, nor where an author would write the
        // row for it.
        for (SettledAt came : unsettledShown(behavior)) {
            out.append("      ? ").append(page.say(
                    new ReportMessage.NothingCouldShowARowAtADecisionRule(whatItCameTo(
                            came.settlement(), page, behavior.rulePlace()).said())))
                    .append(NEW_LINE);
            // The place the search was made at, which is the one whose conditions it went
            // without.
            for (ShownCondition read : behavior.readingsOf(came.at())) {
                condition(out, read, declaredIn, page);
            }
            for (String left : leftOut(came, behavior, page, declaredIn)) {
                out.append("          · ").append(page.say(new ReportMessage.NotComposedAgainst(
                        left))).append(NEW_LINE);
            }
        }
        // And the rules the model owes no row, counted rather than listed. There is nothing for a
        // reader to do at one of these — the model's own rules are what says no row stands there —
        // and a body whose model rules out a hundred of its ways would put a hundred entries in
        // front of somebody who can act on none of them, which is the account being shown as a
        // backlog. The numbers close over the count all the same, so nothing is lost and the rules
        // themselves are in the document.
        excluded(out, behavior, decision, page, behavior.rulePlace(), declaredIn);
        noInputTakes(out, behavior, decision, page, declaredIn);
        everyRunStops(out, behavior, decision, page, declaredIn);
        undecided(out, behavior, decision, page, declaredIn);
        casesNoRowWasIn(out, behavior.conditionPlaces(), took, declaredIn, page);
    }

    /**
     * What each statement of the decision lacks: the cases of a thing no row was seen in, and the
     * statements no row can be asked about, each under a numbered line.
     *
     * <p>Every rule can be taken and the decision still be partial: the weakening says a case of a
     * statement inside a rule has no row, and a reader told only that the rules are all taken has
     * nothing to go on. The two are said apart because they are acted on apart — a row answers the
     * first, and the second waits for this compiler to read further. The number is the entry's
     * place in the document's {@code statementsNoRowIsIn}.
     */
    private static void casesNoRowWasIn(StringBuilder out, ConditionsShown places,
                                        Measure<DecisionEvidence.RowsPlaced> took,
                                        SourceId declaredIn, Page page) {
        Optional<DecisionEvidence.RowsPlaced> made = took.made();
        if (made.isEmpty()) {
            return;
        }
        // Said by where the condition is written, which is what an author can open. Numbered as
        // well, in the order the reading met them and the document's array holds them, for the
        // statements there is no such place for.
        int number = 0;
        for (CasesTheRowsTook.StatementShort each : made.get().lacking()) {
            number++;
            Citation written = each.at().map(places.places()::get).orElse(null);
            Message at = written == null ? new ReportMessage.Nothing()
                    : whereWritten(written, page, declaredIn);
            Message of = ofWhat(each, at);
            out.append("      ? ").append(page.say(each.unseen().isEmpty()
                    ? new ReportMessage.NoRowCanBeAskedAbout(number, of)
                    : new ReportMessage.NoRowIsInTheseCases(number, of))).append(NEW_LINE);
            for (CaseOfAStatement unseen : each.unseen()) {
                out.append("          · ").append(page.say(switch (unseen) {
                    case CaseOfAStatement.Search search -> switch (search.step()) {
                        case AT_THE_NODE -> new ReportMessage.TheSearchFindsItAtTheNode();
                        case BELOW_IT -> new ReportMessage.TheSearchFindsItBelowTheNode();
                        case NOWHERE_AT_A_LEAF ->
                                new ReportMessage.TheSearchComesBackEmptyAtANodeWithNothingBelow();
                        case NOWHERE_BELOW ->
                                new ReportMessage.TheSearchComesBackEmptyFromEveryNodeBelow();
                    };
                    case CaseOfAStatement.KeyOrder order -> switch (order.way()) {
                        case HOLDS_BY_THE_LAST ->
                                new ReportMessage.TheStatementHoldsByTheLastElementOfAKey();
                        case FAILS_BY_THE_LAST ->
                                new ReportMessage.TheStatementFailsByTheLastElementOfAKey();
                    };
                })).append(NEW_LINE);
            }
            // The statement's other cases, which no row can be asked for: said under the cases
            // that can, since it is one statement with both to act on.
            if (each.notAskable() && !each.unseen().isEmpty()) {
                out.append("          · ").append(page.say(
                        new ReportMessage.NoRowCanBeAskedForTheOthers())).append(NEW_LINE);
            }
        }
    }

    /**
     * Where code is written, as a clause of a line about it.
     *
     * <p>Chosen by what the citation says. A place the code is written at is "written at"; code
     * that is written elsewhere than where this compile met it has a citation that names where it
     * is and the call it was reached at, and "written at" before that reads the call as the place
     * the code is.
     */
    static Message whereWritten(Citation at, Page page, SourceId declaredIn) {
        String place = at.said(page.rendering(), declaredIn);
        return at instanceof Citation.Elsewhere
                ? new ReportMessage.InAPlace(place) : new ReportMessage.AtAPlace(place);
    }

    /**
     * The catalog's phrase for one value of an enum, found under {@code kind.<family>.} by the
     * value's name.
     *
     * <p>A phrase is one entry per value and no code, so a value that is added is a phrase to
     * write and nothing else to touch; {@code EveryWordOfThePageHasAPhraseInEveryCatalogTest} holds
     * each family to having one for every value.
     */
    static Localizable phrase(String family, Enum<?> value) {
        return Localizable.of("kind." + family + "." + word(value).replace('_', '-'));
    }

    /**
     * One line for each thing a partial measure went without, said in a sentence.
     *
     * <p>The words are the ones the document's {@code weakening} array carries, from the same
     * derivation, so a behavior's page and its document name the same things. A weakening that is
     * an observation gone missing is not said here: the page says it under the behavior it names,
     * as the reason it carries ({@link PublishedIncompleteness}).
     *
     * <p>Said under whatever the weakening is of, which is what {@code indent} places it under: a
     * line that is not under the heading of its own account reads as the last behavior's.
     */
    private static void wentWithout(StringBuilder out, String indent, WeakeningSet weakenedBy,
                                    Page page) {
        for (WeakeningVocabulary each : weakeningsSaid(weakenedBy).written()) {
            if (each instanceof WeakeningVocabulary.AWordOfThisDocuments said) {
                Message line = new ReportMessage.ThePartialMeasureWentWithout(
                        phrase("weakening", said.word()));
                out.append(indent).append("? ").append(page.say(line)).append(NEW_LINE);
            }
        }
    }

    /** What a statement that lacks cases is, in the places an author wrote and nothing else. */
    private static Message ofWhat(CasesTheRowsTook.StatementShort lacking, Message at) {
        if (!lacking.unseen().isEmpty()) {
            return switch (lacking.unseen().getFirst()) {
                case CaseOfAStatement.Search search -> ofASearch(search.statement(), at);
                case CaseOfAStatement.KeyOrder order -> new ReportMessage.OfAnOrder(
                        order.container().toString(), order.position().toString(), at);
            };
        }
        return switch (lacking.kind()) {
            case A_NODE_A_SEARCH_REACHES -> lacking.statement()
                    instanceof Proposition.SomeReachable search
                    ? ofASearch(search, at) : new ReportMessage.OfASearchNoPlaceIsSaidOf();
            case THE_ORDER_OF_A_REPEATED_KEY -> new ReportMessage.OfAnOrderNoPlaceIsSaidOf();
        };
    }

    private static Message ofASearch(Proposition.SomeReachable search, Message at) {
        return new ReportMessage.OfASearch(search.writtenAt().toString(),
                String.join(".", search.through()), at);
    }

    /**
     * The ways through the body no input gets past where whether any input takes them was not
     * decided, each with the figure the proof stopped at, where the runs along it would stop and
     * the conditions the way came to.
     *
     * <p>A {@code ?} and not a {@code ·}: the way may be one every run of which stops or one no
     * input takes, and the two are said apart, and nothing here says which. What left it open is
     * the figure, said as every figure stop is said ({@link #next}). It holds no verdict open:
     * the proof that no input both takes the conditions and gets past the constructions was had,
     * so no rule past the way is owed a row whichever of the two it is.
     */
    private static void undecided(StringBuilder out, BehaviorReport behavior,
                                  DecisionEvidence decision, Page page, SourceId declaredIn) {
        for (DecisionReading.UndecidedAtAFigure each : decision.read().undecided()) {
            List<WhereARunStopped> stops = behavior.wayStops().getOrDefault(each.way(), List.of());
            Message why = new ReportMessage.StoppedAtWhichNoOptionSets(
                    figuresSaid(List.of(each.figure()), page));
            out.append("      ? ").append(page.say(
                    new ReportMessage.WhetherAnyInputTakesAWayWasNotDecided(stops.isEmpty() ? why
                            : new ReportMessage.Reasons(why,
                                    new ReportMessage.EveryRunAlongItWouldStopAt(
                                            GeneratedRows.placesStoppedAt(stops, page))))))
                    .append(NEW_LINE);
            for (ShownCondition read : behavior.readingsOf(each.way())) {
                out.append("          · ").append(said(read, declaredIn, page)).append(NEW_LINE);
            }
        }
    }

    /**
     * The ways through the body every run of which stops at a construction, each with the
     * construction, the clause the way's inputs break there and the conditions the way came to.
     *
     * <p>Apart from the ways no input takes, which they are not: inputs bring the conditions out as
     * the way does, and every run with one of them is refused where it builds a value. A {@code ·}
     * and not a {@code !}, for the reason a comparison every run reaching which stops in an
     * operation is one ({@link BlockReason.ComparisonAnswersNowhere}): no run gets past, so the
     * rules past the way state nothing on either side and nothing is owed at them, and no row could
     * answer the way, since every row down it stops too. What is wrong is the body. This is a fact
     * about the model that stands by itself: the check of the model's invariants may or may not
     * report the same construction as well. The verdict here is not changed.
     * Each construction and clause said as a run stopped there says it
     * ({@link GeneratedRows#stoppedAt}).
     */
    private static void everyRunStops(StringBuilder out, BehaviorReport behavior,
                                      DecisionEvidence decision, Page page, SourceId declaredIn) {
        for (DecisionReading.EveryRunStops each : decision.read().everyRunStops()) {
            out.append("      · ").append(page.say(new ReportMessage.EveryRunAlongAWayStops(
                    GeneratedRows.stoppedAt(behavior.wayStops().getOrDefault(each.way(),
                            List.of()), page)))).append(NEW_LINE);
            for (ShownCondition read : behavior.readingsOf(each.way())) {
                out.append("          · ").append(said(read, declaredIn, page)).append(NEW_LINE);
            }
        }
    }

    /**
     * The ways through the body no input takes, each with the conditions it came to and why.
     *
     * <p>Ways and not rules, and counted apart from them. A way no input takes stands for every
     * rule that goes on from it, which is no rule the reading holds: the count above is of the rules
     * left, and a way here is not one more of them however many rules it stands for. Each is written
     * as a rule is, so that what a reader is shown is which conditions came out which way.
     */
    private static void noInputTakes(StringBuilder out, BehaviorReport behavior,
                                     DecisionEvidence decision, Page page,
                                     SourceId declaredIn) {
        List<DecisionReading.ImpossiblePath> impossible = decision.read().impossible();
        if (impossible.isEmpty()) {
            return;
        }
        noted(out, page, impossible.size() == 1 ? new ReportMessage.NoInputTakesOneWay()
                : new ReportMessage.NoInputTakesTheseWays(impossible.size()));
        for (DecisionReading.ImpossiblePath each : impossible) {
            out.append("          · ").append(page.say(whyNoInputTakes(each.why()))).append(':')
                    .append(NEW_LINE);
            for (ShownCondition read : behavior.readingsOf(each.way())) {
                out.append("              · ").append(said(read, declaredIn, page))
                        .append(NEW_LINE);
            }
        }
    }

    /** Why no input takes a way, in the words the page says it in. */
    private static Message whyNoInputTakes(NoInputTakesIt why) {
        return switch (why) {
            case NoInputTakesIt.TheConditionsClash _ -> new ReportMessage.TheConditionsClash();
            case NoInputTakesIt.TheNumbersLeaveNone _ -> new ReportMessage.TheNumbersLeaveNone();
        };
    }

    /**
     * What the search of one rule went without, one entry per thing a reader is told
     * ({@link #saidOnce}), with the calls of the conditions of the way that said each of them.
     */
    private static List<String> leftOut(SettledAt came, BehaviorReport behavior,
                                        Page page, SourceId declaredIn) {
        return List.copyOf(leftOutBy(came, behavior, page, declaredIn).values());
    }

    /** The same, each entry under the key that made it one. */
    private static Map<SaidAlike, String> leftOutBy(SettledAt came, BehaviorReport behavior,
                                                    Page page, SourceId declaredIn) {
        ConditionsShown shown = behavior.conditionPlaces().along(came.at().saidOnTheWay());
        Map<SaidAlike, String> out = new LinkedHashMap<>();
        saidOnceBy(came.leftOut(), shown::copiesOf, shown.places(), page, declaredIn)
                .forEach((key, said) -> out.put(key, page.say(said)));
        return out;
    }

    /**
     * Which entries of what a search went without a reader is told as one.
     *
     * <p>Where the condition is written and what its sentence is made from — the reason with its
     * figure, and nothing that says which condition or which copy of it. What tells the copies
     * apart is the calls written beside the entry, so two gaps keyed alike are one sentence about
     * one place, said once with every call it was met at. Exhaustive with no {@code default}, so a
     * shape added to what a search goes without is one somebody keys rather than one that is
     * grouped by whatever the arm beside it was.
     *
     * @param anchor   where the condition is written, which is the place a reader is sent
     * @param madeFrom what the sentence about it is made from
     */
    record SaidAlike(ConditionReportAnchor anchor, Object madeFrom) {

        static SaidAlike of(ConditionGap gap) {
            return new SaidAlike(gap.anchor(), switch (gap) {
                case ConditionGap.OfTheInput(ReachabilityGap.Unstated(var declined)) ->
                        declined.whys();
                case ConditionGap.OfTheInput(ReachabilityGap.Uncomposed(var _, var why)) -> why;
                case ConditionGap.OfTheInput(ReachabilityGap.LookedAlongWhole(var _,
                        var figure)) -> figure;
                case ConditionGap.OfTheInput(ReachabilityGap.ProvedImpossible _) ->
                        ReachabilityGap.ProvedImpossible.class;
                case ConditionGap.OfADemand(DemandGap.Unstated(var _, var why)) -> why;
                case ConditionGap.OfADemand(DemandGap.Uncomposed(var _, var why)) -> why;
            });
        }
    }

    /**
     * How many of a body's ways the model owes no row, and how many for each reason.
     *
     * <p>One opening line and a line per distinct reason under it, which is what the report does
     * wherever a plurality of reasons arrives with no order of its own. The reasons are said in the
     * order written down for them rather than in the order the rules were walked or in order of how
     * many there are of each: a page that differs between runs of one unchanged model is wrong
     * however the numbers add up.
     *
     * <p>Nothing where the model leaves a row owed at every rule no row took. A line saying none is a
     * line a reader is asked to read for nothing, and the count above already says how many there
     * are.
     */
    private static void excluded(StringBuilder out, BehaviorReport behavior,
                                 DecisionEvidence decision, Page page,
                                 PublishedRuleHandle.WhereARuleIs places, SourceId declaredIn) {
        Set<Said> order = new java.util.TreeSet<>(Said.IN_ORDER);
        Map<Message, Integer> counted = new LinkedHashMap<>();
        int all = 0;
        // Each rule once, however many places state it: what is counted is the rules. And said with
        // what left each of its places no row, each once — the model may leave two calls of a
        // helper no row for two different reasons, and the first place's alone would be one of
        // them.
        for (DecisionReading.Stated stated : decision.read().stated()) {
            SettledAcross rule = behavior.ruleSettlements().get(stated.rule());
            if (rule == null || !(rule.requirement() instanceof RuleRequirement.Excluded)) {
                continue;
            }
            Said said = everyReason(rule.places().stream().map(came -> said(came, page,
                    places, behavior.conditionPlaces(), declaredIn)).toList());
            order.add(said);
            counted.merge(said.said(), 1, Integer::sum);
            all++;
        }
        if (all == 0) {
            return;
        }
        String line = "      · " + page.say(all == 1 ? new ReportMessage.NoRowIsOwedAtOneRule()
                : new ReportMessage.NoRowIsOwedAtTheseRules(all));
        // One reason on the line it is about. Written under it, the count would be said twice for
        // the same ways — which is what a body with one answer for all of them has, and that is
        // most of them.
        if (counted.size() == 1) {
            out.append(line).append(" — ")
                    .append(page.say(order.iterator().next().said())).append('\n');
            return;
        }
        out.append(line).append(NEW_LINE);
        order.forEach(said -> out.append(String.format(Locale.ROOT, "          · %d — %s%n",
                counted.get(said.said()), page.say(said.said()))));
    }

    /**
     * What every place of one rule says, each once, said where the first of them is said.
     *
     * <p>The first is the place the rule's answer was read off, so the rule is counted where that
     * answer is; the rest are what left its other places no row, which a reader is owed as much.
     */
    static Said everyReason(List<Said> atEach) {
        Set<Message> told = new LinkedHashSet<>();
        atEach.forEach(each -> told.add(each.said()));
        return new Said(atEach.getFirst().family(), atEach.getFirst().within(),
                Joined.reasons(List.copyOf(told)));
    }

    /**
     * What one answer of the search says, and where it is said among the others.
     *
     * <p>The order travels with the sentence because the two are one decision. Kept beside it, a
     * shape added to what a search comes back with would get a sentence and take whatever place an
     * enumeration happened to give it.
     *
     * <p>Two numbers rather than one, so that neither order is arithmetic over the other. Which
     * kind of answer it is, is said here, and where a word stands among the words of its own kind
     * is that kind's own order to give — asked of {@link PublicationOrders} the way every other
     * plurality this report says together is.
     *
     * <p>What tells two answers apart is what the sentence says, and never how a language words
     * it: the message, which a page renders when it writes the line.
     *
     * @param said what the sentence says
     */
    record Said(int family, int within, Message said) {

        /**
         * The order these are said in: by what kind of answer, then within it.
         *
         * <p>And by what each says last ({@link MessageOrder}), which is what keeps two answers
         * two. A comparator that called them one where their places agree would drop a sentence
         * the count beside it still holds, and the numbers under a block would stop adding up to
         * the block.
         */
        static final Comparator<Said> IN_ORDER = Comparator.comparingInt(Said::family)
                .thenComparingInt(Said::within)
                .thenComparing(Said::said, MessageOrder.OF_WHAT_IS_SAID);
    }

    /**
     * What a search's answer about one rule says, and where among the answers it is said.
     *
     * <p>Both axes, because what a reader is owed is one sentence. Where the composing came to
     * nothing, what the sentence says is the shortfall — which is this compiler's and is what
     * could be done about it — and the requirement's own word for it says only that there was
     * nothing to try the rule with, which no reader acts on.
     *
     * <p>And what the offer was short of, where anything was, in the words the block says it in.
     * The category is what the search came to and the attribution is why the values it had to try
     * were not everything the rules leave, and a line carrying the first alone sends a reader after
     * a rule that refuses nothing. Said here and not left to the questions under the position: a
     * rule this compiler could not read is named there, an allowance spent on composing a value is
     * named nowhere, and a sentence that relied on the neighbour would be complete for one of them.
     */
    private static Said said(SettledAt came, Page page,
                             PublishedRuleHandle.WhereARuleIs places,
                             ConditionsShown shown, SourceId declaredIn) {
        Said said = whatItCameTo(came.settlement(), page, places);
        // And what it was arrived at without, after what it came to. The word says what happened
        // and the clause says what the row it happened to was composed short of, which is the pair
        // a point line is written as for the same reason: opened on the word alone, a reader is
        // told a search had everything and reached nothing.
        if (came.leftOut().isEmpty()) {
            return said;
        }
        return new Said(said.family(), said.within(), Joined.reasons(List.of(said.said(),
                whatWasLeftOut(WhatWasLeftOut.OF_A_RULE, came.leftOut(),
                        shown.along(came.at().saidOnTheWay()), page, declaredIn))));
    }

    private static Said whatItCameTo(RuleSettlement came, Page page,
                                     PublishedRuleHandle.WhereARuleIs places) {
        return switch (came.requirement()) {
            // Composed and run first, because they are what a reader can tell this compiler about:
            // a row that went elsewhere is a way this steered wrong and the model may be fine.
            case RuleRequirement.Unsettled.AComposedRowWentElsewhere _ ->
                    new Said(0, 0, new ReportMessage.AComposedRowWentElsewhere());
            // Beside it and after it, because the difference is what a reader may conclude: this
            // row met less than the way asks, so where it went is what such a row does and not
            // something about the rule. What it was short of follows this sentence.
            case RuleRequirement.Unsettled.AComposedRowWasShortOfTheWay _ ->
                    new Said(0, 1, new ReportMessage.AComposedRowWasShortOfTheWay());
            case RuleRequirement.Unsettled.NothingWasComposedToTry _ ->
                    nothingToTry(came.synthesisShortfalls(), page, places);
            case RuleRequirement.Unsettled.CouldNotTellWhereTheRowWent(var reading) ->
                    new Said(2, PublicationOrders.positionOf(reading), switch (reading) {
                        case NO_RULE_IS_RECOGNISABLE ->
                                new ReportMessage.EveryRuleTurnsOnSomethingUnrecorded();
                        case NO_RECOGNISABLE_RULE_MATCHES ->
                                new ReportMessage.NoRuleTheRunDidAllOf();
                        case A_CONDITION_CAME_OUT_BOTH_WAYS ->
                                new ReportMessage.AConditionCameOutBothWays();
                        case MORE_THAN_ONE_RULE_MATCHES ->
                                new ReportMessage.ItWasPlacedAtMoreThanOneRule();
                        case ITS_WAY_IS_PROVED_TO_BE_TAKEN_BY_NO_INPUT ->
                                new ReportMessage.ItWentDownAWayNoInputTakes();
                    });
            case RuleRequirement.Unsettled.NothingWatchedTheRow _ ->
                    new Said(3, 0, new ReportMessage.NothingWatchedTheRow());
            // The model's own answers, after the ones that are about what this compiler managed.
            case RuleRequirement.Excluded.OnePositionCannotBeBoth one ->
                    new Said(4, 0, readOff(one));
            case RuleRequirement.Excluded.AnArmNothingReaches arm ->
                    new Said(5, 0, readOff(arm));
            // The same reading as the arm's, asked where a comparison comes out one way.
            case RuleRequirement.Excluded.AComparisonOutcomeNothingReaches outcome ->
                    new Said(5, 0, readOff(outcome));
            case RuleRequirement.Excluded.AConditionNeverComesOutThatWay never ->
                    new Said(6, 0, readOff(never));
            case RuleRequirement.Excluded.TheNumbersOfTheWayLeaveNone numbers ->
                    new Said(6, 0, readOff(numbers));
            // In the words the composings were said in, which are the model's. The other two here
            // are read off the rules before anything is composed and have nothing of a search to
            // say; this one is what the composings themselves proved, so what they came back with
            // is what a reader is shown.
            //
            // Every word of them and not one, in the order the search holds them in. Two ways of
            // standing the dependencies in may prove it with different words, and a sentence that
            // said one of them would be saying whichever the walk met first.
            case RuleRequirement.Excluded.NoValueCanTakeIt _ ->
                    proved(((RuleSearch.CameToNothing) came.search()), page, places);
            case RuleRequirement.Required _ ->
                    throw new IllegalArgumentException(
                            "a rule owed a row is said as the finding it is");
        };
    }

    /**
     * What a rule the readings settled before anything was composed is said as.
     *
     * <p>That no value takes its way, and not what showed it. An arm nothing reaches may be one no
     * case the source wrote takes, one a condition on entering it leaves empty, or one whose cases a
     * rule refuses, and a reader does the same about the rule whichever it was.
     */
    static Message readOff(RuleRequirement.Excluded excluded) {
        return switch (excluded) {
            case RuleRequirement.Excluded.OnePositionCannotBeBoth _ ->
                    new ReportMessage.ItsWayNeedsOnePositionToBeTwoThings(NoValue.goesThatWay());
            case RuleRequirement.Excluded.AnArmNothingReaches _ ->
                    new ReportMessage.ItsWayGoesThroughAnArmNothingReaches(
                            NoValue.reachesThatArm());
            case RuleRequirement.Excluded.AComparisonOutcomeNothingReaches _ ->
                    new ReportMessage.ItsWayNeedsAComparisonToComeOutOneWay(
                            NoValue.reachesItComingOutSo());
            case RuleRequirement.Excluded.AConditionNeverComesOutThatWay _ ->
                    new ReportMessage.ItsWayGoesPastAConditionThatNeverComesOutSo(
                            NoValue.goesThatWay());
            case RuleRequirement.Excluded.TheNumbersOfTheWayLeaveNone _ ->
                    new ReportMessage.TheNumbersOnItsWayLeaveNoValue(NoValue.goesThatWay());
            case RuleRequirement.Excluded.NoValueCanTakeIt _ ->
                    throw new IllegalArgumentException(
                            "what the composings proved is said in the words they came back with");
        };
    }

    /**
     * What a rule nothing was composed to try is said as.
     *
     * <p>A clause per word, each opening on what its searches met of this compiler's, the way a
     * point this compiler stopped at opens. Told the word first, a reader has already read a search
     * that had everything and reached nothing; told the figure first, they read the word as the
     * answer of a search that did not finish, and know what to raise.
     *
     * <p>One clause for each thing the page shows, holding what every word shown alike met
     * ({@link #shownOnThePage}). Two words that differ in what the page leaves out would otherwise
     * be one clause twice, each with half of the figures.
     *
     * <p>Where the sentence sits among the others is the first word's place, as for a proof.
     */
    static Said nothingToTry(List<RuleSearch.Came> came, Page page,
                             PublishedRuleHandle.WhereARuleIs places) {
        List<Message> clauses = new ArrayList<>();
        for (RuleSearch.Came each
                : RuleSearch.Came.joinedAsShown(came, AdequacyReport::shownOnThePage)) {
            clauses.add(Reasons.opening(Reasons.met(each.figures(), each.populations(),
                    each.unheld(), each.planCut()),
                    GeneratedRows.beside(saidOrWhy(each.why()), each.why(), page, places)));
        }
        return new Said(1, PublicationOrders.positionOf(came.get(0).why().reason()),
                Joined.reasons(clauses));
    }

    /**
     * What the page's sentence for a word is made from: its own sentence where it said one, the
     * word and what it is about where it did not ({@link #saidOrWhy}), and what else the offer was
     * short of ({@link GeneratedRows#beside}). Changed with those two and never apart from them.
     */
    static List<Object> shownOnThePage(Generator.UnresolvedCombination why) {
        return why.told().isPresent() ? List.of(why.told().get(), why.beside())
                : List.of(why.reason(), why.subject(), why.beside());
    }

    /**
     * What the document's entry for a word is made from: the word and the causes of its offer
     * ({@link #synthesisShortfalls}). Not the sentence beside the word, and not what it is about.
     */
    static List<Object> shownInTheDocument(Generator.UnresolvedCombination why) {
        return List.of(why.reason(), why.beside());
    }

    /**
     * What a rule the composings proved no value takes is said as.
     *
     * <p>A clause per word and never one per way. How many ways came back with a word is how many
     * ways of standing the dependencies in there were, which is no part of what the rule says; what
     * differs between two words is what a reader is told, so each of them is said once.
     *
     * <p>Where the sentence sits among the others is the first word's place, which is the same
     * place whichever order the ways were walked in.
     */
    private static Said proved(RuleSearch.CameToNothing proofs, Page page,
                               PublishedRuleHandle.WhereARuleIs places) {
        List<Message> clauses = new ArrayList<>();
        for (RuleSearch.Came proof
                : RuleSearch.Came.joinedAsShown(proofs.ways(), AdequacyReport::shownOnThePage)) {
            Generator.UnresolvedCombination why = proof.why();
            clauses.add(GeneratedRows.beside(saidOrWhy(why), why, page, places));
        }
        return new Said(7, PublicationOrders.positionOf(proofs.ways().get(0).why().reason()),
                Joined.reasons(clauses));
    }

    /**
     * One condition of a rule or of a combination, as a page writes it.
     *
     * <p>Which construct and which way, and never the proposition the account keys the condition
     * on: a rule holding {@code n <= 100} denied is a body whose author wrote {@code n > 100}, and
     * a page spelling the first would be showing them a comparison they did not write.
     *
     * <p>Exhaustive with no {@code default}, so a shape added to the reading is one somebody words
     * rather than one that goes quiet.
     */
    static String said(ShownCondition shown, SourceId declaredIn, Page page) {
        // And which call of the helper it is in, after what it is. A helper called three times is
        // one place in the source, and three conditions of a rule sent there alike are three a
        // reader cannot tell apart.
        List<Message> calls = shown.through().stream().filter(each -> !each.isEmpty())
                .map(each -> chained(each, page, declaredIn)).distinct().toList();
        Message what = what(shown, declaredIn, page.rendering());
        return page.say(calls.isEmpty() ? what
                : new ReportMessage.WhatInCalls(what, Joined.listed(calls)));
    }

    /** {@code n} counted as a person counts evaluations: the 1st, the 2nd, the 3rd, the 4th. */
    private static Message ordinal(int n) {
        int lastTwo = n % 100;
        return lastTwo >= 11 && lastTwo <= 13 ? new ReportMessage.NthOrdinal(n) : switch (n % 10) {
            case 1 -> new ReportMessage.FirstOrdinal(n);
            case 2 -> new ReportMessage.SecondOrdinal(n);
            case 3 -> new ReportMessage.ThirdOrdinal(n);
            default -> new ReportMessage.NthOrdinal(n);
        };
    }

    private static Message what(ShownCondition shown, SourceId declaredIn,
                                SourceRendering rendering) {
        return switch (shown.read()) {
            case DecisionRuleReading.AComparisonCameOut(var _, var evaluation, var held) -> {
                String at = shown.at().said(rendering, declaredIn);
                if (evaluation.isPresent()) {
                    Message nth = ordinal(evaluation.getAsInt() + 1);
                    yield held ? new ReportMessage.TheComparisonHoldsOnItsEvaluation(at, nth)
                            : new ReportMessage.TheComparisonDoesNotHoldOnItsEvaluation(at, nth);
                }
                yield held ? new ReportMessage.TheComparisonHolds(at)
                        : new ReportMessage.TheComparisonDoesNotHold(at);
            }
            case DecisionRuleReading.AnApplicationAnswered(var _, var held) -> held
                    ? new ReportMessage.TheOperationAnswersTrue(shown.at().said(rendering,
                            declaredIn))
                    : new ReportMessage.TheOperationAnswersFalse(shown.at().said(rendering,
                            declaredIn));
            case DecisionRuleReading.AForkTookAnArm(var arm, var _) ->
                    new ReportMessage.ItGoesThrough(ArmVocabulary.label(arm),
                            shown.at().said(rendering, declaredIn));
            // Every shape with nothing to send a reader to. What differs between them is which
            // part of this compiler fell short, which is not something an author acts on — and a
            // line is written for each so that the rule is never described by fewer conditions
            // than it turns on.
            case DecisionRuleReading.AConditionIsNotShown _,
                    DecisionRuleReading.AnOutcomeIsNotPlaced _,
                    DecisionRuleReading.AForkIsNotPlaced _ ->
                    new ReportMessage.AConditionWithNowhereToSendYou();
        };
    }

    /**
     * The pair numbers as counts, never as one ratio.
     *
     * <p>A ratio needs a denominator that is known, and this one is not: a combination no row sits in
     * has not been shown unreachable, only untried. Printing 3/8 would read as five gaps when it may
     * be five impossibilities.
     */
    private static Optional<Message> combinations(PartitionEvidence.PairSpace pairs) {
        if (pairs == null || pairs.total() == 0) {
            return Optional.empty();
        }
        // A space too large to walk says so, and says it from the reason the measure has no number
        // rather than from what weakened it. The two used to be one thing here because the measure
        // carried an account of the rows either way, and a reader had to know to ask the weakening
        // before believing it.
        if (pairs.counted() instanceof Measurement.FailedToMeasure<?>(
                PartitionEvidence.PairSpace.TooLarge _, WeakeningSet _)) {
            return Optional.of(new ReportMessage.PairsTooManyToEnumerate(pairs.total()));
        }
        if (pairs.counted().made().isEmpty()) {
            return Optional.empty();
        }
        if (pairs.decided()) {
            return Optional.of(new ReportMessage.PairsCounted(
                    pairs.counts().covered() + "/" + pairs.total()));
        }
        // Two numbers, because there are two facts: what the rows reach, and what is left. The
        // second is what this behavior is behind on — where the pair space is the criterion, a
        // combination of it is a thing a row is owed at — and each of them is named one to a line
        // under this.
        //
        // And whose rows, where not all of them were read. A combination none of the rows seen
        // reaches is not one none of the rows reaches, and the same number means the smaller thing.
        boolean whole = pairs.counted() instanceof Measurement.Complete<?>;
        return Optional.of(whole
                ? new ReportMessage.PairsCoveredAndUncovered(pairs.counts().covered(),
                        pairs.unknown())
                : new ReportMessage.PairsCoveredAndUncoveredOfTheRowsRead(
                        pairs.counts().covered(), pairs.unknown()));
    }

    /**
     * How many of a measure's parts have no number, and why, one note per distinct reason.
     *
     * <p>Grouped rather than summed. Two lines left unmeasured for two different reasons are two
     * facts, and one count over both would be a number whose sentence is true of only some of what it
     * counts — which is the shape of the thing this report stopped doing. Grouped by the reason's
     * message, which is one entry per thing a reason says.
     */
    private static <T> String notes(List<T> unmeasured, Function<T, Message> why, Page page) {
        Map<Message, Long> counted = new LinkedHashMap<>();
        for (T each : unmeasured) {
            counted.merge(why.apply(each), 1L, Long::sum);
        }
        StringBuilder out = new StringBuilder();
        counted.forEach((said, count) -> out.append("   ")
                .append(page.say(new ReportMessage.NotMeasuredHowMany(count, said))));
        return out.toString();
    }

    /**
     * What is undecided about one obligation, a sentence per open question.
     *
     * <p>Two questions wear one verdict, and an author acts on them differently. Whether a row that
     * is written stands at the point is answered by reading more of what the rows hold; whether a
     * row can be written there at all is answered by this compiler keeping more of what it builds,
     * and the second is not work an author can do. Said in one sentence, the second reads as the
     * first and sends a reader to look through their own rows for something that is not there.
     *
     * <p>Read off the disposition and off nothing beside it. What each question is open on is what
     * the disposition carries, and a second reading of the evidence here would be a second answer
     * about one point, free to differ from the one the disposition holds. So this is handed the
     * disposition and not the assessment it came from: the evidence is not in reach of the sentence
     * at all, rather than in reach and left alone.
     */
    private static List<Message> undecidedBecause(ObligationDisposition disposition,
                                                  Message point, Page page) {
        if (!(disposition instanceof ObligationDisposition.Undecided it)) {
            return List.of();
        }
        List<Message> said = new ArrayList<>();
        for (ObligationDisposition.Uncertainty each : it.because().written()) {
            said.add(switch (each) {
                // And what the readings met, which is what makes it undecided rather than missed.
                // The reading carried whether a value was stopped or never arrived all the way
                // here, and a sentence that stopped at "undecided" would be the last step of the
                // carrying dropping it.
                case ObligationDisposition.Uncertainty.WhetherARowIsThere.ReadingsStopped(
                        ReadingReasons met) -> new ReportMessage.UndecidedWhetherARowIsAt(point,
                        whyTheReadingsDidNotSettle(met, page));
                // And why nobody read, where nobody did. Off the question and not off the coverage
                // beside it: what a question is open on travels with the question, so a sentence
                // that reached past it for the evidence would be one more reader working the
                // answer out on its own terms.
                case ObligationDisposition.Uncertainty.WhetherARowIsThere.NothingWasRead(
                        UnaskedReasons why) -> new ReportMessage.UndecidedBecauseNothingWasRead(
                        point, ReasonProse.of(why.asOne()).clause());
                // Named for what happened, which is not one thing. A reading that did not come
                // back is of a row this compiler composed; a composing that stopped never had one
                // — and an opening written for the first says a row was built at a point where
                // none was. So the sentence is the gap's, and the gaps say which they are.
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten.Stopped(
                        WritabilityKnowledge.Prevented stopped) ->
                        new ReportMessage.NothingCouldShowARowCanBeWrittenAt(point,
                                why(stopped, page));
                // And where nothing was stopped there is no budget to name. What the searches came
                // to is said under the point, a line per reading, so a summary here would be that
                // sentence written twice with less in it.
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten.NothingShowedIt _ ->
                        new ReportMessage.NoSearchEstablishedARowAt(point);
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten.TheWayThereMayStop
                        stops -> new ReportMessage.ARunMayStopOnTheWayTo(point,
                        eitherOf(page, stops.at().written().stream()
                                .map(stop -> page.say(stop.said())).toList()));
                case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten
                        .EveryRowReachesAnUnreachable resting ->
                        new ReportMessage.EveryRowThereReachesAnUnreachable(point,
                                String.join("; ", resting.premises().stream()
                                        .flatMap(premise -> premise.reasons().stream())
                                        .distinct().toList()));
            });
        }
        return Collections.unmodifiableList(said);
    }

    /**
     * What the readings of a point met instead of a number, said after the verdict.
     *
     * <p>One clause per reason and never one per reading. How many readings met a reason is how
     * many places the line was read at, which is said under the point one reading to a line.
     *
     * <p>Empty where they met nothing of their own — a point left undecided by a row that never ran
     * has its reason said where the row stopped, and repeating it here would be one gap wearing two
     * sentences.
     */
    private static Message whyTheReadingsDidNotSettle(ReadingReasons met, Page page) {
        List<String> said = new ArrayList<>();
        for (ReadingGap each : met.eachKindOnce().written()) {
            said.add(page.say(atTheBorder(each)));
        }
        // And the readings nobody made, said after what the ones that were made came to and never
        // instead of them. A row can stop a reading and hold more readings than a point is tried
        // against, and a sentence choosing between the two would tell an author to raise a figure
        // where nothing they raise reaches the value, or to look at a value nobody was stopped
        // from reading.
        if (met.tried() instanceof StandingAtAPoint.ReadingsTried.StoppedAtTheLimit _) {
            said.add(page.say(new ReportMessage.TheReadingsRanPastTheLimit()));
        }
        return said.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.AndThen(also(page, said));
    }

    /** Things that each hold, said one after another: {@code a, and b, and c}. */
    static String also(Page page, List<String> each) {
        return page.say(Joined.also(Joined.asWritten(each)));
    }

    /**
     * What one reading met at a border instead of a number, in the reading's own words.
     *
     * <p>Where the reasons stay apart. Several of them weaken a document the same way and are one
     * word to the vocabulary that sorts on that; a reader is still owed which of them happened, and
     * this is what says it. So it is open to the census that holds every reason to a sentence
     * nothing else writes.
     */
    static Message atTheBorder(ReadingGap why) {
        return switch (why) {
            case ReadingGap.Observation(Incompleteness.Code code, List<Figure> _) ->
                    whatStopped(code);
            // Nothing was observed here, so nothing about an observation is said. What a reader is
            // owed is that no value arrived at all, which no budget would have changed.
            case ReadingGap.NoValue _ -> new ReportMessage.TheWalkReachedNoValue();
            // And where nothing was looked at, what a reader is owed is that the position was never
            // read -- said the way it happened, since "no value there" is a claim about the row and
            // nothing here found anything out about one.
            case ReadingGap.CouldNotWalk _ -> new ReportMessage.TheWalkCouldNotBeTaken();
            case ReadingGap.CouldNotReadRow _ -> new ReportMessage.NoRowCameBackToReadThere();
            // The values were there and are numbers; which keys the maps hold in common is what
            // the observation of a key does not say.
            case ReadingGap.KeysNotTold _ -> new ReportMessage.TheKeysCouldNotBeToldApart();
            // Both values were read in full; whether they are the same value is what the
            // declaration of their type says and a row does not carry.
            case ReadingGap.SamenessNotTold _ ->
                    new ReportMessage.WhetherTheTwoValuesAreTheSameIsNotToldByARow();
            // The value was read; what is not known is whether the run compared anything through
            // the element it stands in, and what that turned on is what is said.
            case ReadingGap.ReachNotRead(ReadingGap.ReachNotRead.Why unread, var _) ->
                    new ReportMessage.WhetherTheRunGotToTheRuleTurnsOn(switch (unread) {
                        case A_PART_NOT_READ -> new ReportMessage.APartOfTheWayNotRead();
                        case MORE_READINGS_THAN_ARE_MADE ->
                                new ReportMessage.APartTakingMoreReadingsThanAreMade();
                        case MORE_TOTAL_READINGS_THAN_ARE_MADE ->
                                new ReportMessage.APartTakingMoreReadingsInAllThanAreMade();
                        case MORE_PARTS_THAN_ARE_CONCLUDED ->
                                new ReportMessage.APartComingToMorePartsThanAreConcluded();
                        case MORE_WAYS_THAN_ARE_WRITTEN_OUT ->
                                new ReportMessage.APartOverMoreWaysThanAreWrittenOut();
                        case MORE_ELEMENTS_THAN_ARE_WRITTEN_OUT ->
                                new ReportMessage.APartAboutALargerContainer();
                        case NO_VALUE_OF_THE_ROW -> new ReportMessage.SomethingTheRowDoesNotWrite();
                        case APPLICATIONS_NOT_TOLD_APART ->
                                new ReportMessage.WhichApplicationBelongsToTheElement();
                    });
            // The values were there, so nothing is said about the row: what stopped is the number
            // they come to, and whether a host with more room would hold it is said with it.
            case ReadingGap.CouldNotWorkOut(UnheldNumber unheld) -> switch (unheld) {
                case MORE_ROOM_COULD_ANSWER -> new ReportMessage.ANumberThisHostHadNoRoomFor();
                case NO_REPRESENTATION_EXISTS -> new ReportMessage.ANumberThisCompilerCannotHold();
            };
            // The row is at the point where cases nobody worked out are; which of them the line
            // turns the statement in is what was not worked out, so a row in one it turns nothing
            // in would stand there as well.
            case ReadingGap.CasesNotWorkedOut _ -> new ReportMessage.WhichCaseIsNotWorkedOut();
        };
    }

    /**
     * Why nothing could show a row can be written at a point, in the words of what was stopped.
     *
     * <p>Every one of them and not the first. A point may have been stopped in more than one way —
     * a reading of one value that did not come back, a composing for another that never started —
     * and what a reader wants is everything that would have to give for the point to be settled.
     */
    private static String why(WritabilityKnowledge.Prevented stopped, Page page) {
        List<String> out = new ArrayList<>();
        for (EstablishmentGap each : stopped.by().written()) {
            out.add(switch (each) {
                case EstablishmentGap.Observation(CanonicalSelection<Incompleteness.Code> causes,
                                                  List<Figure> _) ->
                        page.say(new ReportMessage.ARowWasBuiltForIt(also(page,
                                causes.written().stream()
                                        .map(code -> page.say(whatStopped(code))).toList())));
                // What this compiler declined to build, and which figure decided it. An author does
                // nothing about this; what it says is that the point is open because of a policy
                // here, which is what keeps it out of the work they are told they owe.
                //
                // Said without claiming a search stopped, because one of the ways to get here is a
                // search that ran to the end of what it was handed while the thing it was handed
                // was short of the point. Nor that nothing was built: a point may have been tried
                // with value after value, each of them built into a row that turned back, until
                // the figure for how many ended the asking. The gap holds figures and not which of
                // those it was, so what is written is the one thing they all establish — nothing
                // here settled the point, and a figure of this compiler's is why. Which way it
                // happened is said per search, where the outcome that knows is still in hand.
                // Two sentences and not one list, because what a reader does about them differs. A
                // figure is a number to raise and reaching it is why the search went no further; a
                // population this writes some of is work nobody has done, and no number anybody
                // raises reaches the rest of it. Run together, an author reads the second as
                // something to raise and finds that raising it changes nothing.
                case EstablishmentGap.Composition(var budgets, var repertoires, var capacities) ->
                        page.say(new ReportMessage.NothingHereSettledIt(
                                budgets.isEmpty() ? new ReportMessage.Nothing()
                                        : new ReportMessage.AFigureIsWhy(
                                                Reasons.said(budgets, page)),
                                repertoires.isEmpty() ? new ReportMessage.Nothing()
                                        : new ReportMessage.ThisCompilerWritesSomeOf(
                                                Reasons.writes(repertoires, page)),
                                capacities.isEmpty() ? new ReportMessage.Nothing()
                                        : new ReportMessage.ThisCompilerCouldNotHold(
                                                Reasons.unheld(capacities, page))));
            });
        }
        return also(page, out);
    }

    /** What one observation gap cost, said as what it stopped rather than as its code. */
    private static Message whatStopped(Incompleteness.Code code) {
        return switch (code) {
            case VALUE_TRUNCATED -> new ReportMessage.TheObservationWasStoppedByALimit();
            case VALUE_UNREADABLE -> new ReportMessage.NothingCouldReadItBack();
            // Nothing else stops a value being read back at a point: the rest are about a row that
            // did not run or a module nothing observed, and neither reaches a value just composed.
            default -> throw new IllegalStateException(
                    "an observation of a composed value stopped for a reason it cannot have: "
                            + code);
        };
    }

    /**
     * The line a measure with no number gets, under the behavior it is of.
     *
     * <p>Whether there is a line at all is settled here, because one rule settles it: a line whose
     * whole subject is one measure of one behavior says what that behavior is short of, and a
     * reason that is a fact about the run said under each behavior says one fact as many times as
     * the module has behaviors. Asked at each of the lines instead, the rule holds where whoever
     * wrote that line remembered it, which is not the same rule.
     *
     * <p>A clause written into a line that is there for another reason is not one of these. An
     * obligation and an axis are printed because they are owed, and the reason is what that line is
     * short of whatever the reason is about.
     */
    private static void sayWhy(StringBuilder out, Message measure, MeasureReason reason,
                               Page page) {
        if (reason.about() == MeasureReason.About.THE_BEHAVIOR) {
            measureLine(out, measure, page, page.say(ReasonProse.of(reason).sentence()));
        }
    }

    /**
     * That a measure with numbers was not made in full, where it was not.
     *
     * <p>The numbers alone read the same either way, which is the thing this whole measure-level
     * answer is against: a behavior one of whose rules this compiler could not read showed the line
     * it did draw and the same {@code borders 1   coverage items 4/4} a model read to the end gets.
     * Why it was not is beside it already — the rules nothing took in, the positions the walk
     * could not reach into — so this says which measure they cost rather than saying them again.
     */
    private static String inFull(MeasurementStatus status, Page page) {
        return status == MeasurementStatus.PARTIAL
                ? "   " + page.say(new ReportMessage.NotAllOfItWasMeasured()) : "";
    }

    /** What the search for a value at an edge came to, where it ran and found none. */
    private static String whatWasTried(SearchOutcomes outcomes,
                                       ConditionsShown shown,
                                       Page page, SourceId declaredIn,
                                       PublishedRuleHandle.WhereARuleIs places) {
        // Which searches are worth a sentence is the outcomes' answer, not this one's. Told apart
        // here, two of them would be one piece of news whenever the words for them happened to
        // match — a report deciding what happened from what it was about to write.
        List<String> said = new ArrayList<>();
        for (ItemAssessment.Attempt each : outcomes.worthSaying()) {
            said.add(whatWasTried(each, shown, page, declaredIn, places));
        }
        // One sentence per search, with the readings' own separator between them. Run together,
        // two searches of one reading read as one clause that says two things.
        return String.join(";", said);
    }

    /** The same, of one search of the point. */
    private static String whatWasTried(ItemAssessment.Attempt attempt,
                                       ConditionsShown shown,
                                       Page page, SourceId declaredIn,
                                       PublishedRuleHandle.WhereARuleIs places) {
        // One opening per outcome, and not one for everything that came back without a row. A
        // search this compiler stopped and a search that had everything and reached nothing are
        // different news, and a proof is not a failure at all — read under one opening, an author
        // is sent looking for a row nothing can write, or told nothing was composed for a point
        // where the composing never started.
        if (attempt == null) {
            return "";   // nothing ran, and what a run would have said is not this line's to guess
        }
        return switch (attempt) {
            case ItemAssessment.Attempt.Certified _, ItemAssessment.Attempt.Unverified _,
                 ItemAssessment.Attempt.Unavailable _ -> "";
            // And what it separately writes some of, where it does. Both are things the offer is
            // short of and only one is a number, so the second is said in its own clause rather
            // than folded into the figures or left out because a figure was there to name.
            case ItemAssessment.Attempt.Stopped it -> page.say(new ReportMessage.ThisCompilerStoppedAt(
                    Reasons.said(it.stoppedBy(), page), andWritesSomeOf(it.notAllOf(), page),
                    andCouldNotHold(it.unheld(), page),
                    page.say(GeneratedRows.beside(saidOrWhy(it.why()), it.why(), page, places)),
                    alsoLeftOut(it.unaccountedFor(), shown, page, declaredIn)));
            // Said as what this compiler writes rather than as a number it stopped at, because
            // there is no number: an author told to raise one would raise it and get the same
            // offer. What would change this is somebody writing the rest of what it walks, and the
            // sentence says so. And a number it could not hold is said in its own clause, since
            // what reaches it is a wider run or nothing.
            case ItemAssessment.Attempt.Unexhausted it -> page.say(
                    new ReportMessage.ThisCompilerLeftUntried(
                            leftUntried(it.notAllOf(), it.unheld(), page),
                            page.say(GeneratedRows.beside(saidOrWhy(it.why()), it.why(), page,
                                    places)),
                            alsoLeftOut(it.unaccountedFor(), shown, page, declaredIn)));
            // Both halves, because neither says what the other does. The word is what the search
            // itself came to; the figure is why that word is not about the whole of the point. Said
            // as the word alone, an author reads a proof about a value this compiler never planned
            // for; said as the figure alone, they go looking for a search that stopped.
            case ItemAssessment.Attempt.Limited it -> page.say(
                    new ReportMessage.OverLessThanThePointHad(Reasons.said(it.limitedBy(), page),
                            andWritesSomeOf(it.notAllOf(), page),
                            andCouldNotHold(it.unheld(), page),
                            page.say(GeneratedRows.beside(saidOrWhy(it.why()), it.why(), page,
                                    places)),
                            alsoLeftOut(it.unaccountedFor(), shown, page, declaredIn)));
            // No search to report on, which is what this says instead of saying what one found. The
            // figure is what an author would raise to get one made at all.
            case ItemAssessment.Attempt.Unplanned it -> page.say(
                    new ReportMessage.NothingWasPlannedForIt(Reasons.said(it.limitedBy(), page),
                            alsoLeftOut(it.unaccountedFor(), shown, page, declaredIn)));
            // What the search was over comes first here, and only here. Every outcome above opens
            // on something of this compiler's — a figure it stopped at, a population it writes
            // some of, a plan it never made — so a reader of one of those already knows the word
            // beside it is not about the whole of the point, and what the way left out is read
            // after it. This one opens on the search's own word, which on its own reads as a
            // search that had everything and reached nothing; an author met it and went looking
            // for a row nothing can write.
            //
            // Which conditions those are is not asked again: it is the same clause, in the place
            // that says what the word after it is worth. Said as a second sentence of its own,
            // there would be two wordings for one fact and a day when they part.
            //
            // The coverage and not the cause. Nothing here composed against those conditions, so
            // what a search with them in would have found is not something to say — and the word
            // that follows keeps saying an empty search does not make the point unreachable.
            case ItemAssessment.Attempt.Unresolved it -> {
                String said = page.say(GeneratedRows.beside(saidOrWhy(it.why()), it.why(), page,
                        places));
                String word = it.proves() ? said
                        : page.say(new ReportMessage.NothingComposedOne(said));
                String leftOut =
                        whatTheRegionLeftOut(it.unaccountedFor(), shown, page, declaredIn);
                yield " — " + (leftOut.isEmpty() ? word : reasons(page, List.of(leftOut, word)));
            }
        };
    }

    /**
     * The same, after an opening that has already said what of this compiler's the point is open
     * on.
     *
     * <p>Beside the clause rather than inside it, because where it stands is the caller's. An
     * outcome that opens on a figure, a population or a plan has already told a reader that the
     * word beside it is not the whole of the point, so what the way left out reads after it; an
     * outcome that opens on what the search came to has not, and puts the same clause first.
     */
    private static Message alsoLeftOut(
            List<ConditionGap> left, ConditionsShown shown,
            Page page, SourceId declaredIn) {
        String said = whatTheRegionLeftOut(left, shown, page, declaredIn);
        return said.isEmpty() ? new ReportMessage.Nothing() : new ReportMessage.AlsoLeftOut(said);
    }

    /**
     * What the search ran over that the way to the border does not account for, where anything did.
     *
     * <p>Which conditions those are, and whether this outcome is one they bear on, is
     * {@link ItemAssessment.Attempt#unaccountedFor()}'s — so what is left here is the wording. A
     * report deciding it would be a second reader of the same two facts, and the only way to ask
     * what it decided would be to compile a model that produces this sentence.
     *
     * <p>What is said is what is known: these conditions are not represented in the region. Not
     * that the region is wider than the rows that reach the line — a condition nothing could take
     * in may be implied by the ones that were, or may hold of every row — and a sentence claiming
     * the wider box would be this report deciding something it has not been shown.
     */
    private static String whatTheRegionLeftOut(
            List<ConditionGap> left, ConditionsShown shown,
            Page page, SourceId declaredIn) {
        return page.say(whatWasLeftOut(WhatWasLeftOut.OF_A_LINE, left, shown, page,
                declaredIn));
    }

    /** What a way led to that the conditions on it were left out of the composing for. */
    private enum WhatWasLeftOut { OF_A_LINE, OF_A_RULE }

    /**
     * The same, of a way to whatever a caller was searching for.
     *
     * <p>What the way led to is the caller's word because the conditions are the same conditions: a
     * line and a rule of a decision are both places a row has to arrive at, and a reader standing
     * at one of them is not told about the other.
     *
     * <p>Each thing to say once, with the calls of a helper it was met at ({@link #saidOnce}).
     */
    private static Message whatWasLeftOut(
            WhatWasLeftOut toWhat, List<ConditionGap> gaps, ConditionsShown shown,
            Page page, SourceId declaredIn) {
        if (gaps.isEmpty()) {
            return new ReportMessage.Nothing();
        }
        Message said = Joined.listed(saidOnce(gaps, shown::copiesOf, shown.places(), page,
                declaredIn));
        return switch (toWhat) {
            case OF_A_LINE -> new ReportMessage.NotEveryConditionOnTheWayToTheLine(said);
            case OF_A_RULE -> new ReportMessage.NotEveryConditionOnTheWayToTheRule(said);
        };
    }

    /**
     * What a search went without, one sentence per thing a reader is told.
     *
     * <p>A gap is a fact about one condition, and one condition may come back more than once — a
     * condition whose value is one of several things is put on the way once for each thing asked of
     * it. Two facts that are one value are one sentence.
     *
     * <p>And the conditions of one helper's comparison, met once per call of the helper, are one
     * sentence where they went unrepresented for the same reason: what tells them apart is the call
     * each was copied at, and those are written beside the place rather than as sentences a reader
     * finds no difference between. Grouped by what each sentence is made from and never by the
     * sentence, which would join two reasons that happen to be worded alike.
     *
     * <p>The place last and in brackets, as every other line of this report writes one, and looked
     * up rather than held: what the condition carries is which question places it, and this is
     * where that question was put. Said without one where nothing places it, which is a reader told
     * what was left out and not where — the alternative is a reader told neither. The calls after
     * it, in the order they were met, and every other place the same was asked at after that, each
     * with its calls.
     *
     * @param copiesOf each copy what a gap is about was read off, with where its construct is
     *                 written and the calls it was made at
     */
    private static List<Message> saidOnce(List<ConditionGap> gaps,
                                          Function<ConditionGap, List<CopyShown>> copiesOf,
                                          Map<ConditionReportAnchor, Citation> places,
                                          Page page, SourceId declaredIn) {
        return List.copyOf(saidOnceBy(gaps, copiesOf, places, page, declaredIn).values());
    }

    /** The same, each under the key that made it one: what finds the entry a gap is told in. */
    private static Map<SaidAlike, Message> saidOnceBy(
            List<ConditionGap> gaps, Function<ConditionGap, List<CopyShown>> copiesOf,
            Map<ConditionReportAnchor, Citation> places,
            Page page, SourceId declaredIn) {
        SourceRendering rendering = page.rendering();
        // For each sentence, every place it was asked at, the gap's own first, with the calls of
        // each: one condition consulted at two places is one sentence that sends a reader to both.
        Map<SaidAlike, Map<String, Set<Message>>> where = new LinkedHashMap<>();
        Map<SaidAlike, ConditionGap> first = new LinkedHashMap<>();
        for (ConditionGap gap : gaps) {
            SaidAlike key = SaidAlike.of(gap);
            first.putIfAbsent(key, gap);
            Map<String, Set<Message>> at =
                    where.computeIfAbsent(key, _ -> new LinkedHashMap<>());
            Citation written = places.get(gap.anchor());
            String own = written == null ? "" : written.said(rendering, declaredIn);
            at.computeIfAbsent(own, _ -> new LinkedHashSet<>());
            for (CopyShown copy : copiesOf.apply(gap)) {
                String place = copy.written() == null ? own
                        : copy.written().said(rendering, declaredIn);
                Set<Message> calls = at.computeIfAbsent(place, _ -> new LinkedHashSet<>());
                if (!copy.calls().isEmpty()) {
                    calls.add(chained(copy.calls(), page, declaredIn));
                }
            }
        }
        Map<SaidAlike, Message> out = new LinkedHashMap<>();
        first.forEach((key, gap) -> {
            List<Message> said = new ArrayList<>();
            where.get(key).forEach((place, calls) -> {
                if (calls.isEmpty()) {
                    if (!place.isEmpty()) {
                        said.add(new ReportMessage.Verbatim(place));
                    }
                } else {
                    Message in = Joined.listed(List.copyOf(calls));
                    said.add(place.isEmpty() ? new ReportMessage.InCalls(in)
                            : new ReportMessage.PlaceInCalls(new ReportMessage.Verbatim(place),
                                    in));
                }
            });
            Message why = whyLeftOut(gap);
            out.put(key, said.isEmpty() ? why
                    : new ReportMessage.WhyLeftOutAt(why, Joined.listed(said)));
        });
        return out;
    }

    /**
     * What became of one condition, in the words a reader acts on.
     *
     * <p>The stage first, because it is what an author would do something about: a condition this
     * reading has no words for is one to write differently, and one it read and could not compose a
     * value under is one this compiler is short of a way to build.
     *
     * <p>Open to this package so that every way a condition goes unrepresented can be asked for its
     * sentence directly. Which ways there are is a seal, and what a reader is told of each of them
     * is what these sentences are — a way added with nothing to say would be one an author meets as
     * whichever sentence the arm beside it had.
     */
    static Message whyLeftOut(ConditionGap gap) {
        return switch (gap) {
            case ConditionGap.OfTheInput(var of) -> whatTheInputSideLeftOut(of);
            case ConditionGap.OfADemand(var of) -> whatTheAnswerSideLeftOut(of);
        };
    }

    /**
     * The same for a condition about a value a row stands a dependency in with.
     *
     * <p>Its own sentences and not the input side's. What went unrepresented there is about
     * positions of the row, and an author told that a condition is over positions nothing composed
     * a value at would go looking for positions the condition is not over.
     */
    private static Message whatTheAnswerSideLeftOut(DemandGap gap) {
        return switch (gap) {
            case DemandGap.Unstated(var _, var why) -> switch (why) {
                case DemandGap.WhyNotStated.AFormOverMoreThanOneAnswer _ ->
                        new ReportMessage.AComparisonOverMoreThanOneAnswer();
                case DemandGap.WhyNotStated.APlaceOnTheAnswersOwnOrder _ ->
                        new ReportMessage.APlaceOnTheAnswersOwnOrder();
                case DemandGap.WhyNotStated.AStatementOfSeveralParts _ ->
                        new ReportMessage.AStatementAboutSeveralAnswers();
            };
            case DemandGap.Uncomposed(var _, var why) -> switch (why) {
                // The term the region named is not said. What it is spelled in is the subject the
                // answer was composed over, whose head is a name of this reading's own — put in
                // front of an author, it would name a position nothing in the model is called.
                case DemandGap.WhyNotComposed.NoOrderUnderATermOfTheAnswer _ ->
                        new ReportMessage.AComparisonInsideAnAnswerOnNoOrder();
                case DemandGap.WhyNotComposed.NoValueComposedAtItsPositions _ ->
                        new ReportMessage.AConditionInsideAnAnswerWithNoValue();
                case DemandGap.WhyNotComposed.NothingComposedAValueOfTheAnswer _ ->
                        new ReportMessage.AConditionOnADependencyWithNoValue();
                case DemandGap.WhyNotComposed.NoPairComposedBeforeAFigureEnded(var figures) ->
                        new ReportMessage.AConditionOnADependencyAndANumber(
                                Reasons.budgets(figures));
                case DemandGap.WhyNotComposed.NoWayComposedBeforeAFigureEnded(var figures) ->
                        new ReportMessage.AConditionInsideAnAnswerOverMoreWays(
                                Reasons.budgets(figures));
                case DemandGap.WhyNotComposed.OneValueAnswersEveryCall _ ->
                        new ReportMessage.AConditionOnOneCall();
            };
        };
    }

    private static Message whatTheInputSideLeftOut(ReachabilityGap gap) {
        return switch (gap) {
            case ReachabilityGap.Unstated(var condition) -> Joined.reasons(
                    condition.whys().stream().map(AdequacyReport::whyDeclined).toList());
            // The model's word and not this compiler's. Every other sentence here says what was not
            // managed and leaves the condition owed; this one says the rules leave nothing, which is
            // what an author can act on.
            //
            // Said of the way and not of the condition the place names. What was proved empty is
            // the conditions on the way taken together, and which of them a reader is standing at
            // when they are told is where the proof was met rather than what it is about — so a
            // sentence naming this one as the impossible condition would say more than was shown.
            case ReachabilityGap.ProvedImpossible _ ->
                    new ReportMessage.AConditionOnAWayThatLeavesNothing();
            // What stopped the looking, as a figure is said: raising it looks along each way.
            case ReachabilityGap.LookedAlongWhole(var _, var figure) ->
                    new ReportMessage.LookedForAlongTheWholeWay(Reasons.budgets(
                            PublicationOrders.COMPOSITION_BUDGETS.keep(List.of(figure))));
            case ReachabilityGap.Uncomposed(var _, var why) ->
                    switch (why) {
                        case ReachabilityGap.Why
                                .NoValueComposedForItsPositions _ ->
                                new ReportMessage.AConditionOnPositionsWithNoValue();
                        case ReachabilityGap.Why
                                .TwoNumbersAtOneLocation _ ->
                                new ReportMessage.AnotherNumberWhereTheRowIsWritten();
                        // Not that the rules leave nothing: rows whose elements differ were not
                        // looked through, and an author may well write one.
                        case ReachabilityGap.Why.ElementsWrittenAlike _ ->
                                new ReportMessage.ElementsWrittenAlike();
                        // Asked of the run and of nothing composed: the condition was read to the
                        // end, and what is missing is a composer for its kind — with where the
                        // reading of what its values were made from stopped, which is what a row
                        // would have to be composed past.
                        case ReachabilityGap.Why.NoComposerWritesIt(var what, var past) ->
                                new ReportMessage.AConditionTheRunDecides(switch (what) {
                                    case A_VALUE_THE_BODY_WORKS_OUT ->
                                            new ReportMessage.AValueTheBodyWorksOut();
                                    case A_VALUE_AN_OPERATION_ANSWERS ->
                                            new ReportMessage.WhatAnOperationAnswers();
                                    case A_COUNT_OF_ELEMENTS ->
                                            new ReportMessage.ACountOfElements();
                                    case A_COUNT_AGAINST_A_NUMBER_NOT_HELD ->
                                            new ReportMessage.ACountAgainstANumberNotHeld();
                                    case A_COUNT_WITHIN_AN_ELEMENT ->
                                            new ReportMessage.ACountWithinAnElement();
                                    case A_NUMBER_OVER_ELEMENTS ->
                                            new ReportMessage.ANumberOverElements();
                                    case A_REMAINDER_OF_A_FORM ->
                                            new ReportMessage.ARemainderOfAForm();
                                    case A_REMAINDER_BY_AN_INPUT ->
                                            new ReportMessage.ARemainderByAnInput();
                                    case A_PRODUCT_OF_TWO_NUMBERS ->
                                            new ReportMessage.AProductOfTwoNumbers();
                                    case TWO_SUBJECTS_ONE_VALUE ->
                                            new ReportMessage.TwoValuesBeingOne();
                                    case A_STRING_IN_A_LANGUAGE ->
                                            new ReportMessage.AStringInALanguage();
                                    case A_STRING_INSIDE_ANOTHER ->
                                            new ReportMessage.AStringInsideAnother();
                                    case AN_ORDER_OF_NO_ONE_POSITION ->
                                            new ReportMessage.AnOrderOfNoOnePosition();
                                }, past.isEmpty() ? new ReportMessage.Nothing()
                                        : new ReportMessage.MadeFromWhatTheReadingStoppedAt(
                                                Joined.reasons(past.stream()
                                                        .map(AdequacyReport::whyNotRead)
                                                        .toList())));
                        // What stopped the looking, and not that nothing was found. An author does
                        // nothing about the first and may do something about the second.
                        // A value it could not hold is said after the figures and apart from them,
                        // since raising a figure does not reach it.
                        case ReachabilityGap.Why
                                .TheWalkForItsPositionsWasStopped(var by, var writes, var unheld) ->
                                new ReportMessage.PositionsThisCompilerStoppedLookingAt(
                                        stoppedAt(by, writes, unheld));
                    };
        };
    }


    /** The figures a walk met, the populations it wrote some of, and the values it could not
     *  hold, each in its own words, figures first. */
    private static Message stoppedAt(CanonicalSelection<CompositionBudget> by,
                                     CanonicalSelection<CompositionRepertoire> writes,
                                     CanonicalSelection<CompositionCapacity> unheld) {
        List<Message> out = new ArrayList<>();
        if (!by.isEmpty()) {
            out.add(Reasons.budgets(by));
        }
        if (!writes.isEmpty()) {
            out.add(new ReportMessage.WritesSomeOf(Reasons.populations(writes)));
        }
        if (!unheld.isEmpty()) {
            out.add(new ReportMessage.CouldNotHold(Reasons.capacities(unheld)));
        }
        Message said = out.getLast();
        for (int i = out.size() - 2; i >= 0; i--) {
            said = new ReportMessage.AndAlso(out.get(i), said);
        }
        return said;
    }

    /**
     * What a search that met a figure also walked in part, said after the figure, or nothing.
     *
     * <p>Beside the figure and never among them. What a reader does about the two differs, and a
     * stop that also wrote some of a population is a point where raising the figure is worth doing
     * and is not the whole of what is missing.
     */
    private static Message andWritesSomeOf(
            CanonicalSelection<CompositionRepertoire> repertoires, Page page) {
        return repertoires.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.AndWritesSomeOf(Reasons.writes(repertoires, page));
    }

    /** What a search with no figure to name left untried: what it writes some of and what it
     *  could not hold, each in its own clause. */
    private static String leftUntried(CanonicalSelection<CompositionRepertoire> repertoires,
                                      CanonicalSelection<CompositionCapacity> capacities,
                                      Page page) {
        List<String> out = new ArrayList<>();
        if (!repertoires.isEmpty()) {
            out.add(page.say(new ReportMessage.WritesSomeOf(Reasons.populations(repertoires))));
        }
        if (!capacities.isEmpty()) {
            out.add(page.say(new ReportMessage.CouldNotHold(Reasons.capacities(capacities))));
        }
        return also(page, out);
    }

    /** What a search also could not hold, said after whatever came before it, or nothing. Its own
     *  clause for the reason the one above has one: no figure reaches it. */
    private static Message andCouldNotHold(CanonicalSelection<CompositionCapacity> capacities,
                                           Page page) {
        return capacities.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.AndCouldNotHold(Reasons.unheld(capacities, page));
    }

    /**
     * What stopped one condition on the way from narrowing the search, in the words a reader acts
     * on.
     *
     * <p>One phrase per shape rather than one for all of them. What an author does about a condition
     * this reading has no words for is not what they do about a comparison it could not turn into a
     * cut, and neither is what they do about an arm that states one of two things — a single "was
     * not read" for all of them is the vocabulary being kept apart in the compiler and put back
     * together on the way out.
     */
    private static Message whyDeclined(WhyNotTaken why) {
        // Noun phrases, because what the line above them says is "not every condition ... is
        // represented", and each of these names one of those conditions. Written as sentences, the
        // place in brackets after them lands after a verb and reads as part of what is being said
        // rather than as where to look.
        return switch (why) {
            case WhyNotTaken.MeaningUnread(WhyUnread unread) -> whyNotRead(unread);
            // Not a shortfall in how it was written: the rule was read in full, and what is
            // missing is in the domain. An author acts on the types here rather than on how the
            // condition was written.
            case WhyNotTaken.OutsideDomain(WhyNotTaken.DomainLimit limit) -> switch (limit) {
                case A_QUANTITY_ON_NO_ORDER -> new ReportMessage.AQuantityOnNoOrder();
                case A_PATH_KNOWS_NO_ALTERNATIVES -> new ReportMessage.APathKnowsNoAlternatives();
                case AN_ANSWER_A_ROW_STANDS_IN -> new ReportMessage.AnAnswerARowStandsIn();
                case A_NODE_BELOW_WHAT_A_ROW_WRITES ->
                        new ReportMessage.ANodeBelowWhatARowWrites();
                case ANOTHER_ELEMENT_THAN_THE_WAY_HOLDS ->
                        new ReportMessage.AnotherElementThanTheWayHolds();
                case A_PLACE_THE_PATH_DOES_NOT_READ ->
                        new ReportMessage.APlaceThePathDoesNotRead();
                case A_PATH_KNOWS_NO_CASE_A_VALUE_IS_NOT ->
                        new ReportMessage.APathKnowsNoCaseAValueIsNot();
                case A_PATH_KNOWS_NO_SAMENESS_OF_VALUES ->
                        new ReportMessage.APathKnowsNoSamenessOfValues();
                case A_PATH_KNOWS_NO_STRING_INSIDE_ANOTHER ->
                        new ReportMessage.APathKnowsNoStringInsideAnother();
                case A_PATH_KNOWS_NO_PLACE_ON_AN_ORDER ->
                        new ReportMessage.APathKnowsNoPlaceOnAnOrder();
                case A_PATH_KNOWS_NO_COUNT_OF_ELEMENTS ->
                        new ReportMessage.APathKnowsNoCountOfElements();
                case A_PATH_KNOWS_NO_NUMBER_OVER_ELEMENTS ->
                        new ReportMessage.APathKnowsNoNumberOverElements();
                case A_PATH_HOLDS_ELEMENT_FACTS_AS_WRITTEN ->
                        new ReportMessage.APathHoldsElementFactsAsWritten();
                case A_NUMBER_THE_PATH_CANNOT_HOLD -> new ReportMessage.ANumberThePathCannotHold();
            };
            // Its own words: the rule was read and a row has words for it, and raising a figure
            // lifts it.
            case WhyNotTaken.MoreWaysThanAreRead _ -> new ReportMessage.MoreWaysThanAreTaken();
            // The same kind: read, in a path's words, and stopped at a figure.
            case WhyNotTaken.MoreAlternativesThanAreTried(Figure stoppedAt) ->
                    new ReportMessage.MoreAlternativesThanAreTried(stoppedAt.countsSaid());
            // The same kind: read, and taken apart into choices past a figure.
            case WhyNotTaken.MoreChoicesThanAreWrittenOut(Figure.Budget stoppedAt) ->
                    new ReportMessage.MoreChoicesThanAreWrittenOut(stoppedAt.countsSaid());
        };
    }

    /**
     * What stopped the reading of what a condition means, as a noun phrase beside the ones above.
     *
     * <p>Said by the shape of the condition the reading stopped at, which is what an author can
     * find in what they wrote. Which law or which step of composing it was missing is the
     * compiler's own account and is not said here.
     */
    private static Message whyNotRead(WhyUnread why) {
        return switch (why) {
            case WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place what) -> switch (what) {
                case CONTAINER -> new ReportMessage.AContainerAtNoPosition();
                case VALUE -> new ReportMessage.AValueAtNoPosition();
                case STRING -> new ReportMessage.AStringOfNoInput();
                case SCRUTINEE -> new ReportMessage.AnArmNotReadAsANarrowing();
                case SUBJECT -> new ReportMessage.NeitherAComparisonNorACombination();
            };
            case WhyUnread.NoMeasureOfItsSize _ -> new ReportMessage.HowManyAContainerHolds();
            case WhyUnread.OutsideTheLinearFragment(var operation) -> switch (operation) {
                case PRODUCT_OF_NON_CONSTANT_VALUES -> new ReportMessage.AProductOfNonConstants();
                case DIVISION_BY_NON_CONSTANT_VALUE -> new ReportMessage.AQuotientByANonConstant();
                case REMAINDER_BY_NON_CONSTANT_VALUE ->
                        new ReportMessage.ARemainderByANonConstant();
            };
            case WhyUnread.NotArithmetic _ -> new ReportMessage.SomethingThatIsNoArithmetic();
            case WhyUnread.ANumberNotHeld _ -> new ReportMessage.ANumberTooLargeToHold();
            case WhyUnread.NoNumberOnARun _ -> new ReportMessage.AQuotientByNought();
            case WhyUnread.NoFormOfWhatItAnswers(var operation) ->
                    new ReportMessage.WhatItAnswersHasNoForm(operation.qualified());
            case WhyUnread.ANumberOfWhatAnOperationAnswers(var measure, var madeBy) ->
                    new ReportMessage.ANumberOfWhatItAnswersHasNoLaw(measure.qualified(),
                            madeBy.qualified());
            case WhyUnread.ADateMovedByMonths(var operation) ->
                    new ReportMessage.ADateMovedByMonths(operation.qualified());
            case WhyUnread.APartOfADateMovedByMonths(var measure, var madeBy) ->
                    new ReportMessage.APartOfADateMovedByMonths(measure.qualified(),
                            madeBy.qualified());
            case WhyUnread.CodePointsOfWhatAnOperationAnswers(var madeBy) ->
                    new ReportMessage.CodePointsOfWhatItAnswers(madeBy.qualified());
            case WhyUnread.TwoElementsOfOneContainer _ ->
                    new ReportMessage.TwoElementsOfOneContainer();
            case WhyUnread.NoLawFor(var operation, var _) ->
                    new ReportMessage.ItsDeclarationGivesItNoSuchSide(operation.qualified());
            case WhyUnread.NotProvedOfItsBody(var operation, var _) ->
                    new ReportMessage.ItsLawIsNotProvedOfItsBody(operation.qualified());
            case WhyUnread.WhatARecursiveHelperAnswers _ ->
                    new ReportMessage.WhatARecursiveHelperAnswers();
            case WhyUnread.AClauseOfAnInvariant(var clause, var how) -> {
                Message which = clause.name().<Message>map(name ->
                                new ReportMessage.AClauseNamed(clause.id().declaredOn().name(),
                                        name.value()))
                        .orElse(new ReportMessage.AClauseOf(clause.id().declaredOn().name()));
                yield switch (how) {
                    case NO_FORM -> new ReportMessage.AnArmDecidedByAClauseWithNoForm(which);
                    case A_FIELD_LEFT_OUT ->
                            new ReportMessage.AnArmDecidedByAClauseReadingAFieldLeftOut(which);
                };
            }
            case WhyUnread.AnInvariantNotReached _ -> new ReportMessage.AnInvariantNotReached();
            case WhyUnread.WhatACalledBehaviorAnswers _ ->
                    new ReportMessage.WhatACalledBehaviorAnswers();
            // Its own words: what the condition comes to is known, and it is the domain that has
            // no words for it.
            case WhyUnread.NoWordsFor(var operation, var _, var proposition) ->
                    new ReportMessage.NoConditionHereSaysThat(operation.qualified(),
                            proposition.proposition());
            // Its own words: nothing the author wrote is wanting, and raising a figure lifts it.
            case WhyUnread.MoreReadingsThanAreMade _ ->
                    new ReportMessage.MoreValuesThanAreReadOneByOne();
            case WhyUnread.MoreTotalReadingsThanAreMade _ ->
                    new ReportMessage.MoreReadingsInAllThanAreMade();
            case WhyUnread.MorePartsThanAreConcluded _ ->
                    new ReportMessage.MorePartsThanAStepConcludes();
            case WhyUnread.MoreWaysThanAreWrittenOut _ ->
                    new ReportMessage.MoreWaysOfKeepingElements();
            case WhyUnread.MoreElementsThanAreWrittenOut _ ->
                    new ReportMessage.MoreElementsThanAreWrittenOut();
            // Not a figure: nothing was counted, and the reading did not go in.
            case WhyUnread.SeveralValuesNotGoneInto _ ->
                    new ReportMessage.AValueThatIsOneOfSeveral();
            case WhyUnread.CopiesStateDifferentThings _ ->
                    new ReportMessage.AHelperThatStatesDifferentThings();
            case WhyUnread.NotMetByTheReading _ -> new ReportMessage.AConditionTheReadingDidNotMeet();
            case WhyUnread.WhichElementARunStopsAt _ ->
                    new ReportMessage.WhichElementARunReachesFirst();
        };
    }

    /**
     * What a search that came to nothing said of itself, and the category it came back with where
     * it said nothing.
     *
     * <p>The one reading for every sentence about such a search. A reader that wrote the category
     * alone would drop the one part an author can act on.
     */
    private static Message saidOrWhy(Generator.UnresolvedCombination why) {
        return why.told().<Message>map(told -> told).orElseGet(() -> whyUnresolved(why));
    }

    /** The category a search came back with, where the class it was about said nothing itself. */
    static Message whyUnresolved(Generator.UnresolvedCombination why) {
        String at = why.subject();
        return switch (why.reason()) {
            case NOTHING_COMPOSES_ONE -> new ReportMessage.NothingCouldBuildARepresentative(at);
            case ALL_CANDIDATES_REJECTED -> new ReportMessage.EveryValueTriedWasRefused(at);
            // The same refusals and one claim fewer. A rule about the position composed nothing, so
            // what was tried came from the rules beside it — and an author told the line above
            // would go looking for the rule that refuses those values, which is not what happened.
            case NOT_ALL_CANDIDATES_COULD_BE_OFFERED ->
                    new ReportMessage.EveryValueTriedWasRefusedOfSome(at);
            // What the row is short of, and not what the model is short of. A row that stands
            // nothing in for a dependency its target requires is one nothing applies, so it is
            // held back rather than handed over to be pasted and refused.
            case NOTHING_STANDS_IN_FOR_A_DEPENDENCY ->
                    new ReportMessage.NothingCouldAnswerForADependency(at);
            // What this compiler does not write, and not what the model cannot have. An author
            // writes such an environment by hand, so the sentence says what it would be.
            case A_TABLE_IS_WHAT_THIS_NEEDS -> new ReportMessage.ATableIsWhatThisNeeds(at);
            // Not "stopped", which is one of the two ways a search leaves something untried and is
            // the only one with a number in it. Said as a stop, a walk that went to the end of what
            // this compiler writes is reported as one that halted, and an author looks for the
            // figure that halted it.
            case THE_SEARCH_LEFT_SOMETHING_UNTRIED ->
                    new ReportMessage.TheSearchLeftSomethingUntried(at);
            // What is missing here, and not what cannot exist. The combinations are there and this
            // declined to walk them, so a reader is told the offer was not made rather than that
            // nothing reaches the arm — and told that raising the row budget is not what lifts it.
            case THE_GROUP_WAS_NOT_OFFERED -> new ReportMessage.TheGroupWasNotOffered(at);
            // What the partition divides this body's positions into, and not whether a run gets
            // there. Some decision on the way places at no class, so there is nothing to put a
            // value at that steers a row along it — a row put at what the rest of the way leaves
            // may go the other way round that fork.
            case THE_WAY_IN_PLACES_AT_NO_CLASS -> new ReportMessage.TheWayInPlacesAtNoClass(at);
            // The value is in hand and the list is as long as one block gets. Not said as a search
            // that stopped: nothing about this one was left untried, and an author who raised what
            // the search may walk would see the same line again.
            case THE_BLOCK_IS_AS_LONG_AS_IT_MAY_BE ->
                    new ReportMessage.TheBlockIsAsLongAsItMayBe(at);
            case NO_VALUE_CAN_STAND_THERE -> NoValue.standsAt(at);
            // What the model settles, said as that. A class under one case of a sum and a class
            // under another are classes of positions that are not in one value, so there is no row
            // to go looking for.
            case ONE_POSITION_CANNOT_BE_BOTH ->
                    new ReportMessage.ItWouldNeedOnePositionToBeTwoThings(at,
                            NoValue.standsThere());
            case A_CONDITION_NEVER_COMES_OUT_THAT_WAY ->
                    new ReportMessage.ItIsPastAConditionThatNeverComesOutSo(at,
                            NoValue.goesThatWay());
            // What the body states, said as the body's and not as the model's. Nothing proves the
            // inputs there do not arise; what is known is that a row there is refused.
            case EVERY_ROW_THERE_REACHES_AN_UNREACHABLE ->
                    new ReportMessage.EveryRowComposedReachesAnUnreachable(at);
            case NOTHING_TO_BUILD_AGAINST -> new ReportMessage.NothingToBuildACandidateAgainst();
            case NO_VALUES_WERE_ASKED_FOR -> new ReportMessage.ThisBuildComposedNoValues(at);
            case LINKAGE_FAILED -> new ReportMessage.TheGeneratedClassesWouldNotLink();
            // "it" and not "the combination": a point of a line gets this word too, and a row
            // composed for one is not composed for a combination of classes.
            case NO_CERTIFIED_WITNESS -> new ReportMessage.NoRowComposedWasSeenReachingIt(at);
            case THE_POSITION_WAS_WITHHELD -> new ReportMessage.ThePositionWasWithheld();
            case THE_ROWS_WERE_NOT_READ -> new ReportMessage.TheRowsWereNotRead();
            case NO_CANDIDATE_WAS_OFFERED -> new ReportMessage.NoCandidateWasOffered();
            // What this run could look at, and not what the line admits. A line is owed once over
            // every behavior carrying the type, and the search of every one this asked about had
            // no answer — so nothing was looked for at the point.
            case NO_READING_OF_THE_LINE_COULD_BE_SEARCHED ->
                    new ReportMessage.NoReadingOfTheLineCouldBeSearched(at);
        };
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * One measurement in the word a document uses.
     *
     * <p>Public because it is the projection, and the projection is the only thing that turns the
     * states into words. A caller outside this package that wants the word asks here; one that
     * wants the state asks the measure, which is what the arms are for.
     */
    public static MeasurementStatus statusOf(Measure<?> measure) {
        return ReportMeasurement.of(measure).status();
    }

    /**
     * How this report spells an enumerated value on the wire.
     *
     * <p>Here rather than at each field, so that the words a consumer reads have one origin. The
     * shipped schema names the same words in its own file and is held against this — against what is
     * written, not against a second reading of the enum, because those are different things and only
     * one of them is what a consumer sees. A spelling rule applied at ten call sites is ten places for
     * the schema to stop describing the output while every one of them still agrees with the enum.
     */
    public static String word(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** The same of a word held as a constant, which is what a reason that costs a proof to say has
     *  instead of an enum name. */
    public static String word(String constant) {
        return constant.toLowerCase(Locale.ROOT);
    }

    /** The same of a reason, which is not always an enum: one that costs a proof to say carries it,
     *  and a record is what holds a proof. The word is the reason's own either way. */
    public static String word(MeasureReason reason) {
        return reason.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The questions a section is the reader of, each named by the rule that raised it.
     *
     * <p>One finding kind, filed by what it asks. Which measure answers a question is settled where
     * the question is raised; a report chooses where to print it, and nothing here decides what the
     * model asked.
     */
    private void unaccounted(StringBuilder out, BehaviorReport behavior,
                                    Page page,
                                    SourceId declaredIn,
                                    Predicate<PartitionEvidence.Unanswered> mine,
                                    PublishedRuleHandle.WhereARuleIs places, WhereAPartIs parts) {
        SourceRendering rendering = page.rendering();
        for (Adequacy.Finding f : behavior.findings()) {
            if (f.about() instanceof About.AQuestionNothingAnswered(var asked)
                    && mine.test(asked)) {
                // The two said as two. What the parts of the rule left is a list and reads as one;
                // what the position's answer was short of is a clause of its own, because a
                // reader running their eye down a list takes the entries in order and there is no
                // order between the two. Written into the same list, the limit the rules ran into
                // together would be the last thing the author wrote, and it is nothing they wrote.
                marked(out, f, page, new ReportMessage.NotAccountedFor(
                        cited(asked.cited(), page, declaredIn, places),
                        asked(asked.asked(), subjectOf(asked)),
                        inCopies(asked.asked().readAt(), behavior.conditionPlaces().copies(),
                                page, declaredIn),
                        reasons(page, publishedStops(asked, parts).stream()
                                .map(stop -> page.say(whyUnread(stop.reason()))
                                        + page.say(stoppedAt(stop.figures()))
                                        + imagesNotShownSaid(stop.leftOpen(), page)
                                        + numbersNotShownComputedSaid(stop.notShownComputed(),
                                                page)
                                        + page.say(runsStoppedSaid(stop.runsStopped(), page))
                                        + page.say(sentTo(stop.sentTo(), rendering, declaredIn)))
                                .toList()),
                        whatItsPositionWasShortOf(asked).<Message>map(each ->
                                        new ReportMessage.AndTheAnswerAtItsPosition(
                                                whyUnread(each)))
                                .orElse(new ReportMessage.Nothing())));
            }
        }
    }

    /** What a page calls a side of a line. */
    private static Message sideNamed(Towards side) {
        return switch (side) {
            case ABOVE -> new ReportMessage.SideAbove();
            case BELOW -> new ReportMessage.SideBelow();
        };
    }

    /** What a page calls a measure, where a line names one. */
    private static Message measureNamed(MeasureWord measure) {
        return switch (measure) {
            case READING -> new ReportMessage.MeasureReading();
            case SIGNATURE -> new ReportMessage.Signature();
            case BRANCH -> new ReportMessage.Branch();
            case BOUNDARY -> new ReportMessage.MeasureBoundary();
            case PARTITION -> new ReportMessage.Partition();
            case DECISION -> new ReportMessage.Decision();
            case REPLACEMENT -> new ReportMessage.Replacement();
        };
    }

    /**
     * Why a question stands, in the words this document promises its reader.
     *
     * <p>Every reason and not one of them, because a question stands until every part that asked it
     * has been read: a part standing behind another is a second thing to lift, and naming one would
     * send an author to lift it and find the question still there. Which is also why nothing here
     * chooses between them — the only thing there is to choose by is which the reading met first.
     *
     * <p><b>What the parts of its rule left, and nothing else.</b> A limit its position's answer ran
     * into belongs to what the rules of that position come to between them and to no part of any of
     * them, so it has no place in an order taken from the source and is written on its own
     * ({@link #whatItsPositionWasShortOf}). Held here as well, the sequence would say that a form
     * nothing reads comes before an allowance that ran out, or after it, and the model says
     * neither — what it would be saying is which of this compiler's stores a reason came out of.
     *
     * <p>So what comes back says which of the two orders it is in. Parts an author wrote in one
     * text are in the order they wrote them; parts written across texts are in no order of
     * anybody's, because nothing an author did says which file comes first. A writer that wants to
     * tell a reader the order is the model's has to look at which of the two it is holding.
     *
     * <p>Carried and not claimed here. What the order is is known where the reasons still are what
     * a reading recorded, beside the places they stand on; by the time they are words a document
     * writes, nothing left can tell the author's order from a walk's, and a claim made here would
     * be a claim about something this cannot see.
     */
    private static List<ReportedReason.Stop> whyStanding(PartitionEvidence.Unanswered asked) {
        return ReportedReason.wordsFor(asked.stopped().itsRuleLeft());
    }

    /**
     * The same, in the order their author wrote them where that is an order.
     *
     * <p><b>The one place the claim is made, and the only one that can make it.</b> Which of two
     * reasons an author wrote first is a fact about where they wrote them; what a reading publishes
     * holds no place, so the claim is made here, out of the places this report has just resolved
     * them to. Made upstream, it was read off positions carried inside every answer — which is what
     * made an edit that moved a declaration an edit that changed what the model says.
     *
     * <p><b>One text is asked before anything is compared.</b> A line and a column are a place
     * inside one text and two numbers outside it, so a walk that sorted first and asked afterwards
     * would have ordered the ones it had no order for and then said so. A reason this report cannot
     * place is one nothing can be ordered against either, and it takes the whole list with it:
     * ordering the rest around it would put it wherever the walk left it and call that an author's
     * doing.
     *
     * <p>One reason is in an order by there being nothing to order it against, which is why the
     * list is asked its size before it is asked anything else.
     */
    private static ReportedReason.Published whyStanding(PartitionEvidence.Unanswered asked,
                                                        WhereAPartIs parts) {
        List<ReportedReason.Stop> these = whyStanding(asked);
        if (these.size() <= 1) {
            return ReportedReason.asTheAuthorWroteThem(AuthoredOrder.asWritten(these));
        }
        Map<ReportedReason.Stop, SourcePos> at = new LinkedHashMap<>();
        Set<SourceId> texts = new LinkedHashSet<>();
        for (ReportedReason.Stop each : these) {
            PublishedAt where = placeInTheRule(each.about(), parts).orElse(null);
            if (where == null || !(where.at().quotedFrom()
                    instanceof QuotedFrom.ASourceThisCompileHolds(SourceId in))) {
                return ReportedReason.inNoAuthoredOrder(steady(these));
            }
            at.put(each, where.at());
            texts.add(in);
        }
        if (texts.size() != 1) {
            return ReportedReason.inNoAuthoredOrder(steady(these));
        }
        List<ReportedReason.Stop> sorted = steady(these);
        sorted.sort(Comparator.comparing(at::get, SourcePos.IN_WRITTEN_ORDER));
        return ReportedReason.asTheAuthorWroteThem(AuthoredOrder.asWritten(sorted));
    }

    /**
     * One entry of a question's {@code stopped} array, as a document writes it: the word, where a
     * reader goes about it and the figures it stopped at, and nothing a reader is not told.
     *
     * <p>What two entries are told apart by is what the schema says tells them apart — the word and
     * where a reader goes — so that pair is what is compared for a repeat
     * ({@link #publishedStops}). {@link ReportedReason.Stop} holds what an entry is made from and
     * where its author put it; two of those that differ only in what the document does not write,
     * or only in the figures they stopped at, are one entry here.
     *
     * @param sentTo  empty for the rule itself and for a part this compilation cannot point at
     * @param figures every figure the stops of this entry were met at, each once and in
     *                {@link Figure#inOrder}: what is said beside the entry and not what tells it
     *                from another
     * @param leftOpen which values a relation shown over some of them was not shown over, which
     *                 tells two entries apart: two of them leave two sets of values open
     * @param notShownComputed which numbers a relation settles by the terms' ends with no row
     *                 shown computed in them, which tells two entries apart likewise
     * @param runsStopped where the runs of the rows tried for the stops of this entry stopped,
     *                 each once and in {@link WhereARunStopped#IN_A_STEADY_ORDER}: said beside the
     *                 entry as the figures are, and for their reason — they are what lifting it
     *                 takes, and not what tells it from another
     */
    private record PublishedStop(UndividedPosition.Reason reason, Optional<PublishedAt> sentTo,
                                 List<Figure> figures,
                                 Optional<BlockReason.RelationShownOverARegion> leftOpen,
                                 Optional<NumberRegion> notShownComputed,
                                 List<WhereARunStopped> runsStopped) {
    }

    /** Where {@code at} is written, as a page says a place: the source and line and column a
     *  reader is sent to, or where the layouts put it where it is out of sight. */
    private static String writtenAtSaid(SourcePos at, SourceRendering rendering,
                                        SourceId declaredIn) {
        return PublishedAt.of(Citation.of(at))
                .map(place -> PlaceProse.said(place, rendering, declaredIn))
                .orElseGet(() -> String.valueOf(rendering.layouts().resolve(at)));
    }

    /**
     * What each construction on the way to a rule asks of a run, as the human report says it after
     * the rule: where the construction is written and what the numbers it is made of have to be.
     * Told from the condition the finding holds and nothing else, so the words and the document
     * say one thing.
     */
    private static Message constructionsAsk(List<WhatAConstructionAsks> asks, Page page,
                                            SourceRendering rendering, SourceId declaredIn) {
        if (asks.isEmpty()) {
            return new ReportMessage.Nothing();
        }
        List<String> each = new ArrayList<>();
        for (WhatAConstructionAsks one : asks) {
            String at = writtenAtSaid(one.at(), rendering, declaredIn);
            String made = one.construction().name();
            each.add(page.say(one.asks() instanceof WhatAConstructionAsks.Never
                    ? new ReportMessage.ConstructionNeverPassed(made, at)
                    : new ReportMessage.ConstructionAsks(made, at, askedSaid(one.asks(), page))));
        }
        return new ReportMessage.Verbatim(String.join("", each));
    }

    /**
     * Each construction on the way to a rule of which neither that a run stops there nor that none
     * does is shown, as the human report says it after the rule: where it is written, what the
     * numbers it is made of have to be where that is read, and why neither is shown. Told from the
     * finding and nothing else, so the words and the document say one thing.
     */
    private static Message constructionsNotShownSaid(List<AConstructionStopNotShown> notShown,
                                                     Page page, SourceRendering rendering,
                                                     SourceId declaredIn) {
        StringBuilder out = new StringBuilder();
        for (AConstructionStopNotShown one : notShown) {
            String at = writtenAtSaid(one.at(), rendering, declaredIn);
            Message why = switch (one.why()) {
                case REACH_NOT_SHOWN -> new ReportMessage.NoRunIsShownToGetToIt();
                case ASKS_NOT_READ -> new ReportMessage.WhatItsTypeAsksIsNotRead();
                case SOMETHING_BEFORE_IT_MAY_STOP ->
                        new ReportMessage.SomethingBeforeTheConstructionMayStopARun();
                case A_CONDITION_NOT_READ -> new ReportMessage.AConditionOnTheWayIsNotRead();
                case NOT_OVER_THE_INPUT -> new ReportMessage.ItIsOverAValueTheBodyWorksOut();
                case NO_VALUE_SHOWN -> new ReportMessage.NoInputMeetingTheTypesIsBuilt();
                case NO_VALUE_FOUND -> new ReportMessage.NoInputTriedIsRefusedByIt();
                case NO_VALUE_FOUND_WITHIN_WHAT_IS_TRIED ->
                        new ReportMessage.TheInputsTriedRanOutBeforeOneWasRefused();
            };
            String made = one.construction().name();
            out.append(page.say(one.asked()
                    .<Message>map(asked -> asked instanceof WhatAConstructionAsks.Never
                            ? new ReportMessage.ConstructionNeverPassedAndNotShown(made, at, why)
                            : new ReportMessage.ConstructionAsksAndNotShown(made, at,
                                    askedSaid(asked, page), why))
                    .orElseGet(() -> new ReportMessage.ConstructionNotShown(made, at, why))));
        }
        return new ReportMessage.Verbatim(out.toString());
    }

    /** What each construction a run on the way is shown to stop at asks, as a finding that it is
     *  not resolved would say it. */
    private static List<WhatAConstructionAsks> constructionsAsked(
            List<AConstructionStopShown> shown) {
        return shown.stream().map(AConstructionStopShown::asks).toList();
    }

    /** What is asked, in the page's words: the parts of a conjunction said together and of a
     *  disjunction one or the other, a part of one kind set off inside the other. */
    private static String askedSaid(WhatAConstructionAsks.Asked asked, Page page) {
        return switch (asked) {
            case WhatAConstructionAsks.Is(var form, var rel, var against) -> page.say(
                    switch (rel) {
                        case GE -> new ReportMessage.ItIsAtLeast(form, against);
                        case GT -> new ReportMessage.ItIsAbove(form, against);
                        case LE -> new ReportMessage.ItIsAtMost(form, against);
                        case LT -> new ReportMessage.ItIsBelow(form, against);
                        case EQ -> new ReportMessage.ItIs(form, against);
                        case NE -> new ReportMessage.ItIsNot(form, against);
                    });
            case WhatAConstructionAsks.AllOf(var each) -> both(page, each.stream()
                    .map(one -> askedSaidInside(one, page)).toList());
            case WhatAConstructionAsks.OneOf(var each) -> either(page, each.stream()
                    .map(one -> askedSaidInside(one, page)).toList());
            case WhatAConstructionAsks.Never _ -> throw new IllegalStateException(
                    "that no run gets past is said of a construction whole and is no part of what"
                            + " one asks");
        };
    }

    /** One part of a conjunction or of a disjunction, set off where it is itself one: what is asked
     *  never nests one kind in the same kind, so a part that is more than one form is the other. */
    private static String askedSaidInside(WhatAConstructionAsks.Asked part, Page page) {
        String said = askedSaid(part, page);
        return part instanceof WhatAConstructionAsks.Is ? said
                : page.say(new ReportMessage.Grouped(said));
    }

    /**
     * The clause {@code bound} is, as an author writes it in the data's invariant: the place, the
     * side, and the value as a literal of its type — a whole number, or a date as it is written.
     */
    static String invariantWritten(ABoundThatKeepsEveryRunGoing bound) {
        String value = switch (bound.bound()) {
            case ObservedValue.Integer whole -> String.valueOf(whole.value());
            case ObservedValue.Temporal temporal -> temporal.written();
            default -> throw new IllegalStateException("a bound kept on an input is a whole number"
                    + " or a date: " + bound.bound());
        };
        RuleKey named = bound.holder().named();
        return "invariant " + (named.isTheValueItself() ? "value" : named.toString())
                + (bound.atMost() ? " <= " : " >= ")
                + value;
    }

    /** Where the stops of {@code it} are where the representation of a number stops, the
     *  invariants that keep every run from them, under the line that says the rule. */
    private static void keepingSaid(WhatIsShownOfAStop it, Page page, StringBuilder out) {
        Optional<WhatKeepsEveryRunGoing> said = it.keeping().flatMap(WhatKeepsEveryRunGoing::said);
        if (said.isEmpty()) {
            return;
        }
        WhatKeepsEveryRunGoing region = said.get();
        for (ABoundThatKeepsEveryRunGoing bound : region.bounds()) {
            out.append("          · ").append(page.say(keepingSaid(bound,
                    region.asFarOutAsCanBe(bound)))).append(NEW_LINE);
        }
    }

    /** The line that says {@code bound}: on the data that holds the place, or on a data the
     *  author introduces for a parameter no data holds; as far out as one can be where
     *  {@code furthestOut}. */
    private static ReportMessage keepingSaid(ABoundThatKeepsEveryRunGoing bound,
                                             boolean furthestOut) {
        Message furthest = furthestOut ? new ReportMessage.AFurtherBoundLetsInAStop()
                : new ReportMessage.Nothing();
        return switch (bound.holder()) {
            case ABoundThatKeepsEveryRunGoing.Holder.AData data ->
                    new ReportMessage.ABoundOnTheInputKeepsEveryRunGoing(data.data().key().qualified(),
                            invariantWritten(bound), furthest);
            case ABoundThatKeepsEveryRunGoing.Holder.AParameter parameter ->
                    new ReportMessage.ABoundOnAParameterKeepsEveryRunGoing(parameter.parameter(),
                            parameter.type(), invariantWritten(bound), furthest);
        };
    }

    /** Each operation of a rule whether a run stops in is not resolved, and why, as the human
     *  report says it after the rule: of the operation, and never of the rule as a whole. */
    private static Message stopsNotShownSaid(List<AStopNotShown> notShown, Page page,
                                             SourceRendering rendering, SourceId declaredIn) {
        StringBuilder out = new StringBuilder();
        for (AStopNotShown each : notShown) {
            Message place = each.restsOn()
                    .map(origin -> placeSaid(origin, page, rendering, declaredIn)).orElse(null);
            Message why = switch (each.why()) {
                case NO_OPERATION_TOLD -> place == null ? new ReportMessage.NoOperationIsReadThere()
                        : new ReportMessage.NoOperationIsReadAt(place);
                case SOMETHING_BEFORE_IT_MAY_STOP -> new ReportMessage.SomethingBeforeItMayStopARun();
                case REACH_NOT_SHOWN -> new ReportMessage.NoRunIsShownToGetToIt();
                case A_CONDITION_NOT_READ -> new ReportMessage.AConditionOnTheWayIsNotRead();
                case NOT_OVER_THE_INPUT -> new ReportMessage.ItIsOverAValueTheBodyWorksOut();
                case NO_VALUE_SHOWN -> new ReportMessage.NoInputMeetingTheTypesIsBuilt();
                case NO_VALUE_FOUND -> new ReportMessage.NoInputTriedStopsARunThere();
                case NO_VALUE_FOUND_WITHIN_WHAT_IS_TRIED -> new ReportMessage.TheInputsTriedRanOut();
            };
            out.append(page.say(each.operation()
                    .<Message>map(operation -> new ReportMessage.StopNotShownIn(operation, why))
                    .orElseGet(() -> new ReportMessage.StopNotShownInWhatItWorksOut(why))));
        }
        return new ReportMessage.Verbatim(out.toString());
    }

    /**
     * A place a run may stop at, as the words after a stop not resolved say it, and, where it is a
     * call, what each behavior on the way is told
     * of, one after another and not one inside another: the words of a language that puts the verb
     * last do not hold a call inside what is said of the call before it.
     */
    private static Message placeSaid(StopOrigin place, Page page, SourceRendering rendering,
                                     SourceId declaredIn) {
        StringBuilder out = new StringBuilder(page.say(placeNamed(place, rendering, declaredIn)));
        StopOrigin at = place;
        while (at instanceof StopOrigin.ACall(var _, var behavior, var passage)) {
            String called = behavior.name();
            at = passage instanceof CallPassage.Open(CallPassage.WhyOpen.MayStopAt(var next))
                    ? next : null;
            out.append(page.say(switch (passage) {
                case CallPassage.Past _ -> new ReportMessage.TheCalledBehaviorIsGottenPast(called);
                case CallPassage.Open(var why) -> switch (why) {
                    case CallPassage.WhyOpen.NoBody _ ->
                            new ReportMessage.TheCalledBehaviorHasNoBody(called);
                    case CallPassage.WhyOpen.NotRead _ ->
                            new ReportMessage.TheCalledBehaviorIsNotRead(called);
                    case CallPassage.WhyOpen.MayStopAt(var next) ->
                            new ReportMessage.TheCalledBehaviorMayStopAt(called,
                                    placeNamed(next, rendering, declaredIn));
                };
            }));
        }
        return new ReportMessage.Verbatim(out.toString());
    }

    /** A place a run may stop at, by what it is and where it is written. */
    private static Message placeNamed(StopOrigin place, SourceRendering rendering,
                                      SourceId declaredIn) {
        String at = writtenAtSaid(place.at(), rendering, declaredIn);
        return switch (place) {
            case StopOrigin.AConstruction(var _, var type) ->
                    new ReportMessage.TheConstructionOf(type.name(), at);
            case StopOrigin.ACall(var _, var behavior, var _) ->
                    new ReportMessage.TheCallOf(behavior.name(), at);
            case StopOrigin.SomethingWorkedOut _ -> new ReportMessage.WhatIsWorkedOutAt(at);
        };
    }

    /** Where every run getting to a rule stops, as the human report says it after the rule. */
    private static Message everyRunStopsAt(List<EveryRunStops> stops, Page page) {
        return stops.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.EveryRunStops(stopsSaid(stops, page));
    }

    /** The same, of a rule where no run is shown to get there: a run that does stops there, and
     *  that one does is not said. */
    private static Message aRunGettingThereStopsAt(List<EveryRunStops> stops, Page page) {
        return stops.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.ARunGettingThereStops(stopsSaid(stops, page));
    }

    /** Each of {@code stops}, its operation and the values it stops every run at, listed. */
    private static String stopsSaid(List<EveryRunStops> stops, Page page) {
        List<String> each = new ArrayList<>();
        for (EveryRunStops stop : stops) {
            List<String> where = new ArrayList<>();
            for (EveryRunStops.Within within : stop.where()) {
                String form = within.written();
                where.add(page.say(
                        within.least() != null && within.least().equals(within.greatest())
                                ? new ReportMessage.ItIs(form, String.valueOf(within.least()))
                                : within.least() != null && within.greatest() != null
                                ? new ReportMessage.ItIsFromTo(form,
                                        String.valueOf(within.least()),
                                        String.valueOf(within.greatest()))
                                : within.least() != null
                                ? new ReportMessage.ItIsAtLeast(form,
                                        String.valueOf(within.least()))
                                : new ReportMessage.ItIsAtMost(form,
                                        String.valueOf(within.greatest()))));
            }
            each.add(page.say(new ReportMessage.StopsIn(stop.operation(), both(page, where))));
        }
        return listed(page, each);
    }

    /**
     * Where the values a relation shown over some of them was not shown over lie, as an entry of a
     * question's {@code stopped} writes it: past which length some are, short of which some are,
     * and whether some are open whatever their length. A bound on them, as
     * {@link BlockReason.RelationShownOverARegion} says, and not which they are.
     */
    private static void leftOpen(ObjectNode into, BlockReason.RelationShownOverARegion open) {
        ObjectNode left = into.putObject("leftOpen");
        if (open.longerThan() != null) {
            left.put("longerThan", open.longerThan());
        }
        if (open.shorterThan() != null) {
            left.put("shorterThan", open.shorterThan());
        }
        left.put("atAnyLength", open.atAnyLength());
        if (!open.imagesNotShown().isEmpty()) {
            ArrayNode names = left.putArray("imagesNotShown");
            open.imagesNotShown().forEach(names::add);
        }
    }

    /**
     * What a question stands on as the document lists it: in the order {@link #whyStanding} settles,
     * each entry once, the first of them keeping its place.
     *
     * <p>Told apart after the places are resolved and not before. Two stops about different parts
     * of a rule can send a reader to the same place, or to none, and the order is asked of the
     * parts before that difference is thrown away.
     *
     * <p>Two stops one entry writes are met at every figure either was. An entry is one thing to
     * lift, and the figures are what lifting it would take, so two stops under one word at one
     * place stopped at two figures are one entry naming both. So are the places their runs
     * stopped at, for the same reason: what lifting the entry takes, and not what it is.
     */
    private static List<PublishedStop> publishedStops(PartitionEvidence.Unanswered asked,
                                                      WhereAPartIs parts) {
        record WordAtAPlace(UndividedPosition.Reason reason, Optional<PublishedAt> sentTo,
                            Optional<BlockReason.RelationShownOverARegion> leftOpen,
                            Optional<NumberRegion> notShownComputed) {}
        Map<WordAtAPlace, List<Figure>> out = new LinkedHashMap<>();
        Map<WordAtAPlace, Set<WhereARunStopped>> runs = new LinkedHashMap<>();
        for (ReportedReason.Stop each : whyStanding(asked, parts).written()) {
            WordAtAPlace entry = new WordAtAPlace(each.reason(),
                    placeInTheRule(each.sentTo(), parts), each.leftOpen(),
                    each.notShownComputed());
            out.computeIfAbsent(entry, _ -> new ArrayList<>()).addAll(each.figures());
            runs.computeIfAbsent(entry, _ -> new LinkedHashSet<>()).addAll(each.runsStopped());
        }
        List<PublishedStop> written = new ArrayList<>();
        out.forEach((entry, figures) -> written.add(new PublishedStop(entry.reason(),
                entry.sentTo(), Figure.inOrder(figures), entry.leftOpen(),
                entry.notShownComputed(), runs.get(entry).stream()
                        .sorted(WhereARunStopped.IN_A_STEADY_ORDER).toList())));
        return List.copyOf(written);
    }

    /**
     * These in a steady order that is nobody's, which is what both arms above are built on.
     *
     * <p>Read twice for two reasons. Where nothing an author wrote puts these in an order, this is
     * the whole of what a document may say: a sequence left to the walk would have one compiler
     * over one source write two documents, and which one a reader saw would be the run they
     * happened to make. Where an author did put them in an order, two of them at one place are told
     * apart by nothing they wrote — so the sort by place is stable over this and the tie falls back
     * to it rather than to the walk.
     */
    private static List<ReportedReason.Stop> steady(List<ReportedReason.Stop> these) {
        List<ReportedReason.Stop> out = new ArrayList<>(these);
        out.sort(ReportedReason.Stop.IN_A_STEADY_ORDER);
        return out;
    }

    /**
     * The word for what the position a question stands at was short of, where it was short of
     * anything.
     *
     * <p>Its own line and its own field, because what a reader does about it is its own: there is
     * no rule to go and look at, and what would lift it is an allowance.
     *
     * <p>One word and not a list holding one. There is one such limit, and a list would ask what
     * order its members are in before there are two to put in one — which is the question a
     * question's account answered by claiming an order it did not have. A second is a decision to
     * take when there is something to decide about.
     */
    private static Optional<UndividedPosition.Reason> whatItsPositionWasShortOf(
            PartitionEvidence.Unanswered asked) {
        return asked.stopped().itsPositionWasShortOf().map(ReportedReason::of);
    }

    /**
     * How a report writes the rule a question is about.
     *
     * <p>A name where the author gave one and a place where they did not, which is the same handle
     * a border prints for the line a comparison drew — the two share the formatter and the words,
     * and nothing else. What they must not share is an identity: where a rule was read is the
     * partition's and one rule has as many of those as it has readings.
     */
    private static String cited(Set<RuleCitation> offered,
                                Page page,
                                SourceId declaredIn,
                                PublishedRuleHandle.WhereARuleIs places) {
        return RuleHandleProse.said(PublishedRuleHandle.of(handle(offered, places), places),
                page.rendering(), page.language(), declaredIn);
    }

    /**
     * The obligations a line is owed as a line, one per line of its fault family, and where each
     * stands.
     *
     * <p>The family whole, and never only the lines a finding names. Which lines the family holds is
     * the model's own answer and no row moves it, so a consumer counting what a border is owed reads
     * the same entries before its rows rule a line out as after — what changes is the word beside
     * each. Empty where the border has no family ({@link AnotherLineTheRowsAllow.NoSuchQuestion}) or
     * the question could not be put of it at all ({@link AnotherLineTheRowsAllow.CouldNotTell}),
     * which the measure's weakening says.
     */
    private static void linesBeside(ArrayNode into, BorderAssessment boundary,
                                    DocumentSources sources) {
        Map<QuantityKey, String> standing = new LinkedHashMap<>();
        switch (boundary.beside()) {
            case AnotherLineTheRowsAllow.ByDirection lines -> {
                for (AnotherLineTheRowsAllow.Direction each : lines.each()) {
                    standing.put(each.direction(), switch (each) {
                        case AnotherLineTheRowsAllow.RuledOut _ -> "ruled_out";
                        case AnotherLineTheRowsAllow.Stands _ -> "stands";
                        case AnotherLineTheRowsAllow.Undecided _ -> "undecided";
                    });
                }
            }
            case AnotherLineTheRowsAllow.NotDueYet(var family) ->
                    family.forEach(each -> standing.put(each, "not_due"));
            case AnotherLineTheRowsAllow.NotApplicable(var family, var _) ->
                    family.forEach(each -> standing.put(each, "not_applicable"));
            case AnotherLineTheRowsAllow.NoSuchQuestion _, AnotherLineTheRowsAllow.CouldNotTell _,
                 AnotherLineTheRowsAllow.OwedByTheComputation _ -> {
            }
        }
        standing.forEach((direction, word) -> {
            ObjectNode one = into.addObject();
            obligationId(one.putObject("obligationId"),
                    new ObligationIdentity.OfABorder(boundary.border().obligation(), direction),
                    sources);
            one.put("standing", word);
        });
    }

    /**
     * The obligations each computation is owed, one per position, and where each stands.
     *
     * <p>Every position of the computation, and never only the ones a finding names: which
     * positions it weighs is the model's own answer and no row moves it, so what changes with the
     * rows is the word beside each. Not written where the rules cut no computation at several
     * places.
     */
    private static void weightsOfTheComputations(ObjectNode into, List<TiltOfADerivedValue> weights,
                                                 DocumentSources sources) {
        if (weights.isEmpty()) {
            return;
        }
        ArrayNode written = into.putArray("weights");
        for (TiltOfADerivedValue each : weights) {
            each.positions().forEach((position, standing) -> {
                ObjectNode one = written.addObject();
                obligationId(one.putObject("obligationId"),
                        new ObligationIdentity.OfATiltAtAPosition(each.value(), position),
                        sources);
                one.put("standing", switch (standing) {
                    case TiltOfADerivedValue.Standing.Shown _ -> "shown";
                    case TiltOfADerivedValue.Standing.NotShown _ -> "not_shown";
                    case TiltOfADerivedValue.Standing.Undecided _ -> "undecided";
                });
                // Why, beside the word: the weight's own reasons, and what the borders of the
                // computation went without as they said it. Either may be absent, never both.
                if (standing instanceof TiltOfADerivedValue.Standing.Undecided undecided) {
                    if (!undecided.own().isEmpty()) {
                        ArrayNode own = one.putArray("undecidedBecause");
                        undecided.own().written().forEach(why -> own.add(word(why)));
                    }
                    weakening(one, undecided.carried());
                }
            });
        }
    }

    /**
     * What tells one thing a row is owed for from every other, written the way {@code ruleId} is:
     * every part of the identity and nothing that merely reads well.
     *
     * <p>A key within this document, and the one a boundary finding joins to its obligation by.
     * Written out rather than left to the words beside it, because those do not tell them apart: a
     * guard on a name two cases spread whose cases stop the run in different places owes two
     * {@code IN} points, and both are the same role of the same rule at the same level — what
     * differs is where the run stops, which is {@code region} here and is in no sentence.
     *
     * <p>Every part, for the reason a rule's identity is written whole. Which line of the rule is
     * {@code which}, which carries the rule and whatever names a line of that kind of rule: one
     * clause places as many lines as it has ends. What the line says about its own value is
     * {@code facts}: {@code value >= 5 && value <= 5} puts a minimum and a maximum at one place and
     * they are two lines. Which declarations took an end in is {@code narrowedWithin}: a bound
     * another type narrowed is not the bound it narrows.
     */
    private static void obligationId(ObjectNode into, ObligationIdentity identity,
                                     DocumentSources sources) {
        switch (identity) {
            case ObligationIdentity.OfALine(var point) -> obligationId(into, point);
            // The line and where it is cut, which is what a border of the document is keyed by —
            // and no point, because what this is owed at is the line itself. Written the same way
            // a point writes the two of them it shares, so a consumer holding either reads one
            // vocabulary. And which line of the family it is held against, spelled the way a form
            // is spelled and with no threshold: the threshold moves with the rows and the
            // obligation does not.
            case ObligationIdentity.OfABorder(var line, var direction) -> {
                authoredLineId(into.putObject("line"), line.line());
                line.at().ifPresent(at -> level(into.putObject("level"), at));
                into.put("direction", OrderedAffineBoundary.spelled(direction.direction()));
            }
            // The computation — the comparison and every copy of it a call made that is cut at the
            // same places — and the position whose weight is owed: no threshold, which moves with
            // the rows, and no level, which a body's comparison has none of.
            case ObligationIdentity.OfATiltAtAPosition(var value, var position) -> {
                authoredLineId(into.putObject("line"), value.line());
                ArrayNode copies = into.putArray("copies");
                value.copies().forEach(copy -> copyId(copies.addObject(), copy));
                into.put("position", position.toString());
            }
            case ObligationIdentity.OfAnArm(var arm) -> armId(into, arm, sources);
            // The axis and which class of it, which is what an axis of the document is keyed by.
            // The words a report writes for a class are not it: two positions of one behavior can
            // divide into classes that read alike, and a consumer joining on the words would join
            // one behavior's finding to the other position's entry.
            case ObligationIdentity.OfAClass(var owed) -> {
                into.put("axis", owed.at().toString());
                into.put("class", owed.classId());
            }
            // The behavior, which of its inputs and which case — what a case of an input is owed at
            // where nothing divides that input into classes. The input by its number, because a
            // behavior that declares no parameters has no name to call it by.
            case ObligationIdentity.OfAnInputCase(var behavior, var at, var missing) -> {
                into.put("behavior", behavior);
                into.put("input", at);
                into.put("case", missing.name());
            }
            // The behavior, the source and what the row calls itself — the same three parts a row
            // is named by where it is a finding's subject, and spelled the same way. A row written
            // with no name is numbered within its source, so a key without the source would hold
            // one entry for the first row of the module and the first row of the file beside it.
            case ObligationIdentity.OfARow(var rowRef) -> {
                into.put("behavior", rowRef.behavior());
                into.put("source", sources.written(rowRef.source()));
                switch (rowRef.identity()) {
                    case RowIdentity.Named named -> into.put("name", named.name());
                    case RowIdentity.Unnamed unnamed -> into.put("ordinal", unnamed.ordinal());
                }
            }
            // The behavior and which case of its output. No `input` beside them: an output has no
            // position, which is the whole of why the array under `signature.output` is the one
            // place this is kept.
            case ObligationIdentity.OfAnOutputCase(var behavior, var missing) -> {
                into.put("behavior", behavior);
                into.put("case", missing.name());
            }
            case ObligationIdentity.OfADecisionRule(var behavior, var rule) ->
                    ruleId(into, behavior, rule);
            // The behavior and the case, spelled whole: no finding of a document is about one, and
            // a key written here is what tells two cases of one statement apart if one ever is.
            case ObligationIdentity.OfACaseOfAStatement(var behavior, var which) -> {
                into.put("behavior", behavior);
                into.put("case", which.spelled());
            }
            case ObligationIdentity.OfACombinationOfDecisions(var behavior, var settled) ->
                    combinationId(into, behavior, settled);
            // The behavior and the two classes, which is what a combination of two positions is
            // told apart by where the body's decisions meet nowhere. Each written the way a class
            // of a position is above, since that is the same thing being named.
            case ObligationIdentity.OfAFallbackPairCell cell -> {
                into.put("behavior", cell.behavior());
                ArrayNode of = into.putArray("classes");
                for (ClassOfAPosition each : cell.inOrder()) {
                    ObjectNode one = of.addObject();
                    one.put("axis", each.at().toString());
                    one.put("class", each.classId());
                }
            }
            // The behavior and which rewrite: an arm answering as one of its siblings, written
            // with the fork the way an arm is and the sibling by its part, a fold run another way,
            // written with the fold's coordinates the same way and the way it is run by the word,
            // or the body answering one value, written as the first row that answered it — a
            // rewrite per value, named by the row that sends a reader to the value, in the words a
            // row is named by.
            case ObligationIdentity.OfAReplacement(var behavior, var replacement) -> {
                into.put("behavior", behavior);
                switch (replacement) {
                    case Replacement.OfAWalk(var walk, var how) -> {
                        WrittenOwner.Body body = WrittenOwner.theBodyThatWrote(walk.owner());
                        into.put("rewrite", switch (how) {
                            case STOPS_AFTER_ONE_STEP -> "fold_after_one_step";
                            case STEPS_FROM_THE_SEED -> "fold_from_the_seed";
                        });
                        into.put("module", body.module());
                        into.put("definition", body.definition());
                        into.put("construct", walk.ordinal());
                        into.put("lowered", walk.lowered());
                    }
                    case Replacement.OfAnArm(var fork, var part, var with) -> {
                        WrittenOwner.Body body = WrittenOwner.theBodyThatWrote(fork.owner());
                        into.put("rewrite", "arm_as_sibling");
                        into.put("module", body.module());
                        into.put("definition", body.definition());
                        into.put("construct", fork.ordinal());
                        into.put("lowered", fork.lowered());
                        into.put("part", part);
                        into.put("with", with);
                    }
                    case Replacement.ByOneAnswer(var _, var answeredBy) -> {
                        into.put("rewrite", "one_answer");
                        ObjectNode row = into.putObject("answeredBy");
                        row.put("source", sources.written(answeredBy.source()));
                        switch (answeredBy.identity()) {
                            case RowIdentity.Named named -> row.put("name", named.name());
                            case RowIdentity.Unnamed unnamed ->
                                    row.put("ordinal", unnamed.ordinal());
                        }
                    }
                }
            }
        }
    }

    /**
     * What tells one combination of a body's decisions from every other: the behavior, and each
     * decision a run has to have made.
     *
     * <p>The decisions and not the places they are recorded at. Which probe a run lights is how
     * this compilation instruments the body, and a consumer joining on it would be joining on
     * something that moves when nothing about the model has.
     *
     * <p>Sorted by what each decision is written as, for the reason a rule's conditions are: what a
     * run has to have done is a set, and a walk that met the way in before the outcomes is one
     * order of writing it down.
     */
    private static void combinationId(ObjectNode into, String behavior,
                                      Set<Condition> settled) {
        into.put("behavior", behavior);
        decisions(into.putArray("decisions"), settled);
    }

    /**
     * Some decisions, each written as a combination writes them and in the one order.
     *
     * <p>Sorted by what each is written as here, which is every field of it. What a run has to have
     * done is a set, so the order a walk met them is no part of what is written — and two documents
     * of one model have to write it the same way round for a consumer to join on it.
     */
    private static void decisions(ArrayNode into, Collection<Condition> decisions) {
        PublicationOrders.DECISIONS_OF_A_COMBINATION
                .arrange(decisions.stream().map(AdequacyReport::decisionId).toList())
                .written().forEach(into::add);
    }

    /**
     * The groups of the body's decisions, and where a reading was made the combinations of each
     * that no row makes, as the sets of choices they come to.
     *
     * <p>A group is its way in and its factors, each factor the outcomes it can come out as, and it
     * is written whether or not anything was read of the rows: the combinations the body has are
     * the choices of its groups, and written one by one they would be as many as the choices
     * multiplied out. A pattern is the outcome it takes at each factor, by the position of the
     * outcome among the factor's, and null where it holds the factor either way. So a pattern is
     * told apart from every other by its group and what it takes, and which choices it holds can be
     * worked out from the document alone. Only a pattern of one choice is a combination of the
     * body, and then it names that combination as the combinations of the account are named.
     */
    private static void groups(ObjectNode into, BehaviorReport behavior,
                               InteractionEvidence meetings) {
        List<InteractionRequirements.OfferedGroup> offered = meetings.asked().groups();
        if (offered.isEmpty()) {
            return;
        }
        Map<Integer, UnobservedGroup> missingOf = new HashMap<>();
        behavior.unobserved().forEach(group -> missingOf.put(group.ordinal(), group));
        boolean read = meetings.made().made().isPresent();
        ArrayNode groups = into.putArray("groups");
        for (int ordinal = 0; ordinal < offered.size(); ordinal++) {
            InteractionRequirements.OfferedGroup group = offered.get(ordinal);
            ObjectNode one = groups.addObject();
            one.put("group", ordinal);
            decisions(one.putArray("wayIn"), group.reach().settles());
            ArrayNode factors = one.putArray("factors");
            for (List<InteractionRequirements.Outcome> factor : group.byFactor()) {
                ArrayNode outcomes = factors.addObject().putArray("outcomes");
                for (InteractionRequirements.Outcome outcome : factor) {
                    decisions(outcomes.addArray(), outcome.settles());
                }
            }
            one.put("choices", group.at().stream().filter(Objects::nonNull).count());
            if (!read) {
                continue;
            }
            ArrayNode missing = one.putArray("unobserved");
            UnobservedGroup unobserved = missingOf.get(ordinal);
            for (UnobservedChoices pattern
                    : unobserved == null ? List.<UnobservedChoices>of() : unobserved.choices()) {
                ObjectNode each = missing.addObject();
                ArrayNode fixed = each.putArray("fixed");
                pattern.fixed().forEach(outcome -> {
                    if (outcome == null) {
                        fixed.addNull();
                    } else {
                        fixed.add(outcome);
                    }
                });
                each.put("combinations", pattern.count());
                if (pattern.combination() != null) {
                    combinationId(each.putObject("obligationId"), pattern.combination().behavior(),
                            pattern.combination().settled());
                }
            }
        }
    }

    /**
     * What tells one rule of a decision from every other, which is not what a reader is shown.
     *
     * <p>The behavior and what the path consulted. The propositions are the canonical ones — a
     * comparison and its denial are one column — which is what makes the table exclusive and is the
     * reason nothing here goes into a sentence.
     *
     * <p>Sorted by what each condition is written as, and not in the order a walk met them. Two
     * runs that read one body's ways in two orders state one rule.
     */
    private static void ruleId(ObjectNode into, String behavior, DecisionRule rule) {
        into.put("behavior", behavior);
        ArrayNode conditions = into.putArray("conditions");
        rule.consulted().values().stream()
                .map(AdequacyReport::conditionId)
                .sorted(java.util.Comparator.comparing(each -> each.get("condition").asString()
                        + "/" + each.get("outcome").asString()))
                .forEach(conditions::add);
    }

    /** One column of the rule and what the path came out as, as the identity keys it. */
    private static ObjectNode conditionId(DecidedCondition decided) {
        ObjectNode out = JsonNodeFactory.instance.objectNode();
        switch (decided) {
            case DecidedCondition.Compared(var condition, var held) -> {
                out.put("kind", "comparison");
                // The quantity as the vocabulary it was compared in spells it. A place is written
                // as what it is rather than as how the rule wrote it, for the reason a form's
                // threshold is moved into it: `0.00` and `0` are one column.
                out.put("condition", condition.proposition() + " " + switch (condition) {
                    case DecisionCondition.AComparison it -> it.form().toString();
                    case DecisionCondition.AnOrderedComparison it ->
                            it.term() + " " + it.at().spelled();
                });
                out.put("outcome", held ? "held" : "denied");
            }
            case DecidedCondition.Stood(var condition, var held) -> {
                out.put("kind", "truth");
                out.put("condition", subjectOf(condition.of()));
                out.put("outcome", held ? "held" : "denied");
            }
            case DecidedCondition.Narrowed(var condition, var to) -> {
                out.put("kind", "case");
                out.put("condition", subjectOf(condition.of()));
                out.put("outcome", to.spelled());
            }
            // A statement read to the end that no column above is, spelled as the reading spells
            // what it states — which is what makes it and its denial one column.
            case DecidedCondition.Held(var condition, var held) -> {
                out.put("kind", "statement");
                out.put("condition", condition.statement().spelledOut());
                out.put("outcome", held ? "held" : "denied");
            }
            // A condition this compiler had no words for, named by the reading that met it. Two
            // such conditions mean nothing to be told apart by, so the occurrence is the identity
            // — which is what the reading already decided and is not a second answer here.
            // And why, beside the identity and no part of it: the occurrence is what tells two of
            // them apart, and what stopped each is said of that occurrence.
            case DecidedCondition.Unread(var condition, var held) -> {
                out.put("kind", "not_read");
                out.put("condition", condition.met().toString());
                out.put("outcome", held ? "held" : "denied");
                ArrayNode whys = out.putArray("notRead");
                condition.whys().forEach(why -> whys.add(notReadWord(why)));
            }
        }
        return out;
    }

    /**
     * What stopped a condition, as the document writes it: which of the three kinds it is, and
     * the word for it within that kind.
     */
    private static ObjectNode notReadWord(WhyNotTaken why) {
        ObjectNode out = JsonNodeFactory.instance.objectNode();
        switch (why) {
            case WhyNotTaken.MeaningUnread(WhyUnread unread) -> {
                out.put("kind", "meaning_unread");
                out.put("reason", meaningUnreadWord(unread));
            }
            case WhyNotTaken.OutsideDomain(WhyNotTaken.DomainLimit limit) -> {
                out.put("kind", "outside_domain");
                out.put("reason", outsideDomainWord(limit));
            }
            case WhyNotTaken.MoreWaysThanAreRead _ -> {
                out.put("kind", "past_a_figure");
                out.put("reason", "more_ways_than_are_read");
            }
            case WhyNotTaken.MoreAlternativesThanAreTried _ -> {
                out.put("kind", "past_a_figure");
                out.put("reason", "more_alternatives_than_are_tried");
            }
            case WhyNotTaken.MoreChoicesThanAreWrittenOut _ -> {
                out.put("kind", "past_a_figure");
                out.put("reason", "more_choices_than_are_written_out");
            }
        }
        return out;
    }

    /** The word a document writes for a condition whose meaning was not read, for
     *  {@code unread}: what the schema's {@code meaning_unread} reasons are held to. */
    public static String meaningUnreadWord(WhyUnread unread) {
        return switch (unread) {
            case WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place place) -> switch (place) {
                case CONTAINER -> "container_at_no_position";
                case VALUE -> "value_at_no_position";
                case STRING -> "string_at_no_position";
                case SCRUTINEE -> "scrutinee_at_no_position";
                case SUBJECT -> "subject_at_no_position";
            };
            case WhyUnread.NoMeasureOfItsSize _ -> "no_measure_of_its_size";
            case WhyUnread.OutsideTheLinearFragment _ -> "outside_the_linear_fragment";
            case WhyUnread.NotArithmetic _ -> "not_arithmetic";
            case WhyUnread.ANumberNotHeld _ -> "number_not_held";
            case WhyUnread.NoNumberOnARun _ -> "no_number_on_a_run";
            case WhyUnread.TwoElementsOfOneContainer _ -> "two_elements_of_one_container";
            case WhyUnread.NoLawFor _ -> "no_law_for_the_operation";
            case WhyUnread.NoWordsFor _ -> "no_words_for_what_it_comes_to";
            case WhyUnread.NotProvedOfItsBody _ -> "not_proved_of_its_body";
            case WhyUnread.NoFormOfWhatItAnswers _ -> "no_form_of_what_it_answers";
            case WhyUnread.ADateMovedByMonths _ -> "date_moved_by_months";
            case WhyUnread.APartOfADateMovedByMonths _ -> "part_of_a_date_moved_by_months";
            // A count of code points is a number of what the operation answered, and the
            // document's word for it is that one.
            case WhyUnread.ANumberOfWhatAnOperationAnswers _,
                 WhyUnread.CodePointsOfWhatAnOperationAnswers _ ->
                    "number_of_what_an_operation_answers";
            case WhyUnread.WhatARecursiveHelperAnswers _ -> "what_a_recursive_helper_answers";
            case WhyUnread.AClauseOfAnInvariant(var _, var how) -> switch (how) {
                case NO_FORM -> "clause_with_no_form";
                case A_FIELD_LEFT_OUT -> "clause_over_a_field_left_out";
            };
            case WhyUnread.AnInvariantNotReached _ -> "invariant_not_reached";
            case WhyUnread.WhatACalledBehaviorAnswers _ -> "called_body_not_read";
            case WhyUnread.MoreReadingsThanAreMade _ -> "more_readings_than_are_made";
            case WhyUnread.MoreTotalReadingsThanAreMade _ -> "more_total_readings_than_are_made";
            case WhyUnread.MorePartsThanAreConcluded _ -> "more_parts_than_are_concluded";
            case WhyUnread.MoreWaysThanAreWrittenOut _ -> "more_ways_than_are_written_out";
            case WhyUnread.MoreElementsThanAreWrittenOut _ -> "more_elements_than_are_written_out";
            case WhyUnread.SeveralValuesNotGoneInto _ -> "several_values_not_gone_into";
            case WhyUnread.CopiesStateDifferentThings _ -> "copies_state_different_things";
            case WhyUnread.NotMetByTheReading _ -> "not_met_by_the_reading";
            case WhyUnread.WhichElementARunStopsAt _ -> "which_element_a_run_stops_at";
        };
    }

    /** The word a document writes for a condition the reader's domain has no words for, for
     *  {@code limit}: what the schema's {@code outside_domain} reasons are held to. */
    public static String outsideDomainWord(WhyNotTaken.DomainLimit limit) {
        return switch (limit) {
            case A_QUANTITY_ON_NO_ORDER -> "quantity_on_no_order";
            case A_PATH_KNOWS_NO_ALTERNATIVES -> "path_knows_no_alternatives";
            case AN_ANSWER_A_ROW_STANDS_IN -> "answer_a_row_stands_in";
            case A_NODE_BELOW_WHAT_A_ROW_WRITES -> "node_below_what_a_row_writes";
            case ANOTHER_ELEMENT_THAN_THE_WAY_HOLDS -> "another_element_than_the_way_holds";
            case A_PLACE_THE_PATH_DOES_NOT_READ -> "place_the_path_does_not_read";
            case A_PATH_KNOWS_NO_CASE_A_VALUE_IS_NOT -> "path_knows_no_case_a_value_is_not";
            case A_PATH_KNOWS_NO_SAMENESS_OF_VALUES -> "path_knows_no_sameness_of_values";
            case A_PATH_KNOWS_NO_STRING_INSIDE_ANOTHER -> "path_knows_no_string_inside_another";
            case A_PATH_KNOWS_NO_PLACE_ON_AN_ORDER -> "path_knows_no_place_on_an_order";
            case A_PATH_KNOWS_NO_COUNT_OF_ELEMENTS -> "path_knows_no_count_of_elements";
            case A_PATH_KNOWS_NO_NUMBER_OVER_ELEMENTS -> "path_knows_no_number_over_elements";
            case A_PATH_HOLDS_ELEMENT_FACTS_AS_WRITTEN -> "path_holds_element_facts_as_written";
            case A_NUMBER_THE_PATH_CANNOT_HOLD -> "number_the_path_cannot_hold";
        };
    }

    /**
     * One decision of a body, as the identity of a combination keys it.
     *
     * <p>Written in the coordinates this document already names constructs by — the owner, the
     * construct the source counted, and which copy of it — rather than in the words the reading
     * spells them for itself. What a reading calls a construct is a value of this compiler's whose
     * shape is nobody's contract, and a consumer handed it would be keyed on a rendering.
     *
     * <p>Which copy, because a helper spliced into two calls holds one construct twice under one
     * origin: the comparison inside a charge helper is one construct of the model and as many
     * decisions as there are calls to it.
     */
    private static ObjectNode decisionId(Condition condition) {
        ObjectNode out = JsonNodeFactory.instance.objectNode();
        switch (condition) {
            // The position and which case of it, which is the same pair an axis of this document
            // is named by. No construct: what the run matched is the case, wherever it is written.
            case Condition.Case one -> {
                out.put("kind", "case");
                out.put("at", one.at().toString());
                out.put("outcome", one.spelled());
            }
            // The visit where the comparison is evaluated more than once: it is one construct and
            // the decision of each application of a closure, so two combinations that differ in
            // which application came out which way are the same construct with the same outcomes.
            // Absent where it is evaluated once, which is every identity written before it.
            case Condition.Side(var _, var statedAt, var visit, var held, var _, var _) -> {
                out.put("kind", "comparison");
                constructId(out.putObject("construct"), statedAt);
                visit.ifPresent(index -> out.put("visit", index));
                out.put("outcome", held ? "held" : "denied");
            }
            // A fork the reading could not name a position for. There is nothing to name it by but
            // where it is, which is what the reading already decided rather than a second answer
            // here.
            case Condition.Arm(var arm, var _, var _) -> {
                out.put("kind", "arm");
                constructId(out.putObject("construct"), arm.fork());
                out.put("part", arm.part());
            }
        }
        return out;
    }

    /**
     * Which construct of which body, and which copy of it, in the words the document names
     * constructs by.
     *
     * <p>The same fields an arm is written under. A consumer joining a combination's decision to
     * the arm it goes through joins on these, and a second spelling here would join to nothing.
     */
    static void constructId(ObjectNode into,
                            souther.compiler.types.ConstructOccurrence occurrence) {
        constructId(into, occurrence.origin(), StepOfACopy.of(occurrence.lineage()));
    }

    /** The same of a copy of a construct of the model, which is the construct and the calls it was
     *  made through. */
    static void copyId(ObjectNode into, ModelOccurrence copy) {
        constructId(into, copy.origin(), StepOfACopy.of(copy.lineage()));
    }

    private static void constructId(ObjectNode into,
                                    souther.compiler.types.SourceConstructOrigin origin,
                                    List<StepOfACopy> steps) {
        into.put("module", origin.owner().module());
        // The definition whose body wrote it, asked of the owner the way an arm's identity asks:
        // two definitions' first constructs are one identity under the module alone.
        into.put("definition", souther.compiler.types.WrittenOwner
                .theBodyThatWrote(origin.owner()).definition());
        into.put("construct", origin.ordinal());
        into.put("lowered", origin.lowered());
        // Everything the copy was made through, calls and builds together, in the order they were
        // made, and absent where the construct is where it was written. An empty array and an absent one read
        // alike to a person and not to a consumer that asks whether the field is there.
        //
        // Both kinds of step, because this is a key to one instance of a construct in the tree that
        // runs, and two builds of one value hold the same construct under the same calls. It
        // identifies within one compilation and matches nothing across two: which builds there are
        // follows how the compiler shares them.
        //
        // The steps a page names a copy by, read off the same list.
        if (steps.isEmpty()) {
            return;
        }
        ArrayNode through = into.putArray("through");
        for (StepOfACopy step : steps) {
            StepIdentity.of(new StepIdentity.InTheDocument(through.addObject()), step);
        }
    }

    /** What a truth is the truth of, as the identity spells it. */
    private static String subjectOf(DecisionSubject subject) {
        return switch (subject) {
            case DecisionSubject.AnInput _, DecisionSubject.AnAnswer _ -> subject.toString();
        };
    }

    private static void obligationId(ObjectNode into,
                                     BorderObligationPoint point) {
        authoredLineId(into.putObject("line"), point.line().line());
        // Absent for a comparison a body wrote, which is at whatever value a call put it at.
        point.line().at().ifPresent(at -> level(into.putObject("level"), at));
        location(into.putObject("location"), point.point());
        // Absent for a point of a comparison cut at one place. A computation cut at several owes
        // these points once for each threshold, and the threshold is what tells two of them apart.
        if (point instanceof BorderObligationPoint.AtLine(var _, var _, var threshold)) {
            threshold.ifPresent(each -> thresholdId(into.putObject("threshold"), each));
        }
        // Absent for a point at a value of the quantity, which has no run to be stopped, and for a
        // comparison a body wrote, whose run stops wherever each call's values stop it.
        if (point instanceof BorderObligationPoint.InRegion(var _, var _, var region)) {
            region.ifPresent(stops -> farEnd(into.putObject("stops"), stops));
        }
    }

    /**
     * Which threshold of a computation cut at several places a point is owed at: the bound the
     * comparison was written against where there is one, and the computation with the place it is
     * cut at where there is not.
     */
    private static void thresholdId(ObjectNode into, ThresholdOfADerivedValue threshold) {
        switch (threshold) {
            case ThresholdOfADerivedValue.WrittenAt(var value, var level, var heldIn) -> {
                into.put("kind", "written_at");
                ArrayNode copies = into.putArray("copies");
                value.copies().forEach(copy -> copyId(copies.addObject(), copy));
                into.put("bound", level.spelled());
                heldIn.ifPresent(data -> heldIn(into, data));
            }
            case ThresholdOfADerivedValue.HeldIn(var data) -> {
                into.put("kind", "held_in");
                heldIn(into, data);
            }
            case ThresholdOfADerivedValue.CutAt(var value, var place) -> {
                into.put("kind", "cut_at");
                ArrayNode copies = into.putArray("copies");
                value.copies().forEach(copy -> copyId(copies.addObject(), copy));
                into.put("quantity", OrderedAffineBoundary.spelled(place.expression().direction()));
                level(into.putObject("level"), place.at().at());
            }
        }
    }

    /** The data the bound of a threshold is read out of, in one order whatever the walk was. */
    private static void heldIn(ObjectNode into, BoundHeldIn held) {
        ArrayNode data = into.putArray("heldIn");
        held.locations().forEach(data::add);
    }

    /**
     * Where on the quantity a point is, which is what identifies it within its line.
     *
     * <p>Which of the four it is is not written here. Two points of one line can be the same one of
     * the four — a rule that names a value owes a row outside it on each side — so an identity
     * carrying the role would have the two of them come out equal, and a consumer joining a finding
     * to its obligation would land on whichever the walk wrote first. The word is published beside
     * this, where a reader is being told what a point is rather than which one it is.
     */
    private static void location(ObjectNode into,
                                 DomainPoint at) {
        into.put("kind", switch (at) {
            case DomainPoint.AtTheLine _ -> "at_the_line";
            case DomainPoint.BesideTheLine _ -> "beside_the_line";
            case DomainPoint.InTheRegion _ -> "in_the_region";
        });
        if (at.side() != null) {
            into.put("side", word(at.side()));
        }
    }

    /**
     * One line a row can be written at, as {@link BoundaryLine} tells one from another: where it was
     * drawn, and which of the model's lines was drawn there.
     *
     * <p>The parts the line's own equality reads, and only those. A label or a path as an author
     * reads it is a word two lines can share, so neither is written here; which reading drew the
     * line is not part of which line it is, and writing it would make one line several. Each part is
     * written by whatever already writes one, so a level here is a level as an obligation writes it
     * and a line of the model is one as a point's id writes it.
     *
     * <p>One writer for every place the document names a line. An entry about a line and the entry
     * describing that line then carry one value, and a consumer joining them compares two copies of
     * it rather than two spellings.
     */
    static void boundaryLineId(ObjectNode into, BoundaryLine line) {
        ObjectNode target = into.putObject("target");
        target.put("behavior", line.target().behavior());
        quantityId(target.putObject("quantity"), line.target().of());
        level(target.putObject("level"), line.target().at());
        authoredLineId(into.putObject("line"), line.line());
        // A declaration's line is read in the type's own values, and its points are the line's.
        switch (line.placement()) {
            case AuthoredPlacement.ItsOwn _ -> { }
            case AuthoredPlacement.Placed placed -> {
                ObjectNode placement = into.putObject("placement");
                placement.put("kind", "placed");
                ArrayNode points = placement.putArray("points");
                for (DomainPoint each : EVERY_POINT) {
                    if (!placed.points().containsKey(each)) {
                        continue;
                    }
                    ObjectNode one = points.addObject();
                    location(one.putObject("point"), each);
                    placed.of(each).ifPresent(of -> location(one.putObject("authored"), of));
                }
            }
            case AuthoredPlacement.NoPlaceOfTheLine _ ->
                    into.putObject("placement").put("kind", "no_place_of_the_line");
            case AuthoredPlacement.NotShown _ ->
                    into.putObject("placement").put("kind", "not_shown");
        }
        line.threshold().ifPresent(each -> thresholdId(into.putObject("threshold"), each));
    }

    /** Every point a line can have, in the order the technique names them. */
    private static final List<DomainPoint> EVERY_POINT = List.of(new DomainPoint.AtTheLine(),
            new DomainPoint.BesideTheLine(Towards.BELOW), new DomainPoint.BesideTheLine(Towards.ABOVE),
            new DomainPoint.InTheRegion(Towards.BELOW), new DomainPoint.InTheRegion(Towards.ABOVE));

    /**
     * What a line was drawn on, by every part a quantity is equal by, out of what the quantity
     * answers rather than which kind of quantity it is.
     *
     * <p>Its shape and what it weighs each of its terms by. A form answers as a form over its terms
     * ({@link LinearQuantity#direction}), which way it runs included, so one position's own values
     * and a form weighing that position once are told apart only by the shape — and with the shape
     * beside it the two together are the quantity. The terms in the order a form's terms are walked
     * in, so one quantity is always written one way.
     *
     * <p>And the orders each term stands on. Which order a term's values are read on and which order
     * its number is measured on are part of which quantity it is, so two quantities over one path
     * that differ only there are two.
     */
    private static void quantityId(ObjectNode into, BorderQuantity quantity) {
        into.put("shape", word(quantity.shape()));
        // A quantity that is no form weighs no terms, and is the quantity it names itself as: how
        // many elements of which container meet what.
        if (!(quantity instanceof LinearQuantity form)) {
            into.put("counted", quantity.spelledWhole());
            return;
        }
        ArrayNode terms = into.putArray("terms");
        for (Map.Entry<NumericTerm, ExactRatio> each
                : NumericTerms.entriesInOrder(form.direction().coefs())) {
            ObjectNode weighed = terms.addObject();
            termOn(weighed, form.ordersOf(each.getKey()));
            weighed.put("coefficient", each.getValue().spelled());
        }
    }

    /**
     * A term and the two orders it stands on.
     *
     * <p>Either order is absent where the term has none: nothing orders a container, which is read
     * by what it holds, and a number nothing measures has no order it is measured on.
     */
    private static void termOn(ObjectNode into, TermOrders on) {
        termId(into.putObject("term"), on.term());
        ObjectNode orders = into.putObject("orders");
        if (on.observed() != null) {
            carrier(orders.putObject("observed"), on.observed());
        }
        if (on.answered() != null) {
            carrier(orders.putObject("answered"), on.answered());
        }
    }

    /** The code points counted, by the class and, where the class leaves one out, which. */
    private static void codePointClass(ObjectNode into, CodePointClass counted) {
        switch (counted) {
            case CodePointClass.NotWhitespace _ -> into.put("class", "not_whitespace");
            case CodePointClass.NotWhitespaceNorEqualTo apart -> {
                into.put("class", "not_whitespace_nor_equal_to");
                into.put("separator", apart.separator());
            }
            case CodePointClass.OneOf set -> {
                into.put("class", "one_of");
                ArrayNode ranges = into.putArray("ranges");
                set.held().ranges().forEach(range -> ranges.addArray()
                        .add(range.from()).add(range.to()));
            }
        }
    }

    /**
     * A number a line is drawn on, by what makes two of them one term.
     *
     * <p>Each place as {@link TermPath#discriminated} spells it. The path an author reads can spell
     * two places this compiler holds apart alike, and two terms at those places are two terms.
     */
    private static void termId(ObjectNode into, NumericTerm term) {
        switch (term) {
            case NumericTerm.ValueOf it -> {
                into.put("kind", "value");
                into.put("position", it.position().discriminated());
            }
            // Two forms multiplied: each as the numbers it is of at their weights, and its
            // constant.
            case NumericTerm.ProductOf it -> {
                into.put("kind", "product");
                ArrayNode factors = into.putArray("factors");
                for (LinearForm<NumericTerm> form : it.factors()) {
                    ObjectNode factor = factors.addObject();
                    factor.put("constant", form.constant().spelled());
                    ArrayNode weighed = factor.putArray("terms");
                    for (Map.Entry<NumericTerm, ExactRatio> each : form.coefs().entrySet()) {
                        ObjectNode one = weighed.addObject();
                        termId(one.putObject("term"), each.getKey());
                        one.put("coefficient", each.getValue().spelled());
                    }
                }
            }
            // And what the operation was given beside the value, by where each argument stands in
            // the call: a quotient by two and a quotient by three are two numbers of one place.
            case NumericTerm.TakenOf it -> {
                into.put("kind", "taken");
                operationId(into.putObject("operation"), it.operation());
                into.put("position", it.position().discriminated());
                ArrayNode arguments = into.putArray("arguments");
                it.arguments().byPosition().forEach((at, read) -> {
                    ObjectNode argument = arguments.addObject();
                    argument.put("at", at);
                    argument.put("value", ExactRatio.of(read).spelled());
                });
                // What the value was made from the one at the position, where it was made into
                // anything: the year of a date and the year of it a day on are two numbers.
                if (it.transformation() instanceof ValueTransformation.DateShift shifted) {
                    ObjectNode from = into.putObject("from");
                    from.put("kind", "date_shift");
                    from.put("days", shifted.translation().offsetDays());
                    from.put("defined_from", LocalDate.ofEpochDay(shifted.translation().first())
                            .toString());
                    from.put("defined_to", LocalDate.ofEpochDay(shifted.translation().last())
                            .toString());
                }
            }
            // The code points counted, by the class and, where the class leaves one out, which.
            case NumericTerm.CodePointClassCount it -> {
                into.put("kind", "code_points");
                into.put("position", it.position().discriminated());
                codePointClass(into, it.counted());
            }
            // What the code points of the string at the place come to.
            case NumericTerm.CodePointValueSum it -> {
                into.put("kind", "code_point_sum");
                into.put("position", it.position().discriminated());
            }
            // The code point the string at the place holds at an index of its code points.
            case NumericTerm.CodePointAt it -> {
                into.put("kind", "code_point_at");
                into.put("position", it.position().discriminated());
                into.put("index", it.index());
            }
            // The step of the coarser order the operation answers on that the value falls in.
            case NumericTerm.WholeUnitsOf it -> {
                into.put("kind", "whole_units");
                operationId(into.putObject("operation"), it.operation());
                into.put("position", it.position().discriminated());
            }
            // How often the value at the place occurs among the elements of its container.
            case NumericTerm.Multiplicity it -> {
                into.put("kind", "multiplicity");
                into.put("position", it.place().discriminated());
            }
            // How often the value at the place occurs among every occurrence of it, across the
            // containers it stands inside, and where only some occurrences are kept, by what: two
            // keepings of one place are two numbers.
            case NumericTerm.OccurrencesOfItsValue it -> {
                into.put("kind", "occurrences_in_every_container");
                into.put("position", it.subjectPath().discriminated());
                if (it.selection() != null) {
                    into.put("kept_by", it.selection().spelling().toString());
                }
            }
            // How often the value an input holds occurs among every occurrence of the place.
            case NumericTerm.OccurrencesOfAKey it -> {
                into.put("kind", "occurrences_of_a_key");
                into.put("position", it.subjectPath().discriminated());
                into.put("key", it.key().discriminated());
            }
            // The least or greatest of what the elements of a container hold at one place, among
            // those alike at another.
            case NumericTerm.ExtremeOfItsKey it -> {
                into.put("kind", "extreme_of_its_key");
                into.put("extreme", switch (it.extreme()) {
                    case Extreme.Least _ -> "least";
                    case Extreme.Greatest _ -> "greatest";
                });
                into.put("position", it.value().discriminated());
                into.put("key", it.key().discriminated());
                // The steps of the values the end is taken of, where it is not the values.
                if (it.through() != null) {
                    operationId(into.putObject("through"), it.through());
                }
            }
            // What the elements of a run come to among those alike at a place of each: their
            // total or an end, of what each element is made to contribute.
            case NumericTerm.GatheredUnderItsKey it -> {
                into.put("kind", "gathered_under_its_key");
                gathering(into, it.gathering(), it.elements());
                into.put("elements", it.elements().discriminated());
                into.put("key", it.key().spelledFrom(it.elements()));
                if (it.key() instanceof ElementKey.ByCase chosen) {
                    ObjectNode byCase = into.putObject("key_by_case");
                    byCase.put("subject", chosen.subject().from(it.elements()).discriminated());
                    ArrayNode arms = byCase.putArray("arms");
                    for (ElementKey.ByCase.Arm arm : chosen.arms()) {
                        ObjectNode each = arms.addObject();
                        each.put("taken", chosen.subject().narrowedTo(arm.cases())
                                .from(it.elements()).discriminated());
                        each.put("key", arm.path().from(it.elements()).discriminated());
                    }
                }
                elementComputation(into.putObject("computation"), it.value());
                if (it.selection() != null) {
                    into.put("kept_by", it.selection().spelling().toString());
                }
            }
            // The same number for the key an input holds, which is the number of the elements of
            // that key alone.
            case NumericTerm.GatheredUnderAKey it -> {
                NumericTerm.GatheredUnderItsKey gathered = it.gathered();
                into.put("kind", "gathered_under_a_key");
                gathering(into, gathered.gathering(), gathered.elements());
                into.put("elements", gathered.elements().discriminated());
                into.put("key", it.key().from(gathered.elements()).discriminated());
                into.put("asked", it.asked().discriminated());
                elementComputation(into.putObject("computation"), gathered.value());
            }
            case NumericTerm.TakenOver it -> {
                into.put("kind", "taken_over");
                operationId(into.putObject("operation"), it.operation());
                ObjectNode over = into.putObject("over");
                switch (it.source()) {
                    case RunSource.ProjectedOccurrences run -> {
                        over.put("kind", "occurrences");
                        over.put("position", run.subjectPath().discriminated());
                    }
                    case RunSource.FlattenedOccurrences run -> {
                        over.put("kind", "occurrences");
                        over.put("position", run.subjectPath().discriminated());
                    }
                    case RunSource.ComputedOccurrences run -> {
                        over.put("kind", "computed_occurrences");
                        over.put("elements", run.elements().discriminated());
                        elementComputation(over.putObject("computation"), run.computation());
                        if (run.order() != null) {
                            over.put("handed", wire(run.order().direction()));
                        }
                    }
                    case RunSource.JoinedOccurrences run -> {
                        over.put("kind", "joined_occurrences");
                        over.put("elements", run.elements().discriminated());
                        over.put("alongside", run.alongside().discriminated());
                    }
                    case RunSource.ReachableNodes run -> {
                        over.put("kind", "reachable_nodes");
                        over.put("root", run.root().discriminated());
                        ArrayNode through = over.putArray("through");
                        run.through().forEach(through::add);
                        ArrayNode container = over.putArray("container");
                        run.container().forEach(container::add);
                    }
                    case RunSource.SearchedLine run -> {
                        over.put("kind", "searched_line");
                        over.put("root", run.root().discriminated());
                        over.put("through", run.through());
                        ArrayNode matchAt = over.putArray("match_at");
                        run.matchAt().forEach(matchAt::add);
                        over.put("key", run.key().discriminated());
                    }
                }
            }
        }
    }

    /** How the numbers of a key are put together, written of the elements at {@code elements}:
     *  the word, and where some elements put theirs in place of the ones before, which. */
    private static void gathering(ObjectNode into,
                                  NumericTerm.GatheredUnderItsKey.Gathering gathering,
                                  TermPath elements) {
        into.put("gathering", switch (gathering) {
            case NumericTerm.GatheredUnderItsKey.Gathering.Total _ -> "total";
            case NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut _ ->
                    "total_from_the_last_put";
            case NumericTerm.GatheredUnderItsKey.Gathering.End(Extreme extreme) ->
                    switch (extreme) {
                        case Extreme.Least _ -> "least";
                        case Extreme.Greatest _ -> "greatest";
                    };
        });
        if (gathering instanceof NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut(
                ElementProjection subject, List<CasesLeft> puts, RunSource.TraversalOrder order)) {
            ObjectNode put = into.putObject("put_by");
            put.put("subject", subject.from(elements).discriminated());
            ArrayNode taken = put.putArray("taken");
            puts.forEach(cases -> taken.add(subject.narrowedTo(cases).from(elements)
                    .discriminated()));
            put.put("handed", wire(order.direction()));
        }
    }

    /** Which end of the elements a walk whose number turns on their order was handed first, in
     *  the one word every such number is written with. Written out for the reason the status's
     *  word is: what a document says is not what a constant inside the compiler is called. */
    public static String wire(TraversalDirection direction) {
        return switch (direction) {
            case FORWARD -> "as_written";
            case REVERSE -> "from_the_far_end";
        };
    }

    /** A way of rounding, in the one word this document names it by. Written out for the reason
     *  {@link #wire(TraversalDirection)} is, and in the document's own words: what the library
     *  calls its cases is the library's to say. */
    private static String wire(WholeRounding way) {
        return switch (way) {
            case HALF_UP -> "half_up";
            case HALF_EVEN -> "half_even";
            case HALF_DOWN -> "half_down";
            case UP -> "away_from_nought";
            case DOWN -> "toward_nought";
            case CEILING -> "toward_the_greater";
            case FLOOR -> "toward_the_lesser";
        };
    }

    /**
     * What is made of one element, by the fields it reads and what weighs each.
     *
     * <p>Terms in the order the fields' names sort, and the weights as an exact number is written.
     * A form's coefficients are held in a map, so the order they were met in is nothing a document
     * compared against the last one may carry.
     */
    private static void elementComputation(ObjectNode into, ElementValue computed) {
        switch (computed) {
            case ElementValue.Affine it -> {
                into.put("kind", "form");
                into.put("constant", it.form().constant().spelled());
                ArrayNode terms = into.putArray("terms");
                it.form().coefs().entrySet().stream()
                        .sorted(Map.Entry.comparingByKey(
                                Comparator.comparing(ElementProjection::toString)))
                        .forEach(each -> {
                            ObjectNode term = terms.addObject();
                            term.put("field", each.getKey().spelled());
                            term.put("weight", each.getValue().spelled());
                        });
            }
            case ElementValue.Multilinear it -> {
                into.put("kind", "products");
                into.put("constant", it.form().constant().spelled());
                ArrayNode terms = into.putArray("terms");
                it.form().coefs().entrySet().stream()
                        .sorted(Map.Entry.comparingByKey(
                                Comparator.comparing(ElementValue.Monomial::toString)))
                        .forEach(each -> {
                            ObjectNode term = terms.addObject();
                            ElementValue.Rounding rounding = each.getKey().rounding();
                            if (rounding == null) {
                                ArrayNode fields = term.putArray("fields");
                                each.getKey().fields().stream().map(ElementProjection::spelled)
                                        .sorted().forEach(fields::add);
                            } else {
                                ObjectNode rounds = term.putObject("rounding");
                                rounds.put("scale", rounding.scale().toString());
                                rounds.put("mode", wire(rounding.way()));
                                elementComputation(rounds.putObject("value"), rounding.inner());
                            }
                            term.put("weight", each.getValue().spelled());
                        });
            }
            case ElementValue.Choose it -> {
                switch (it.test()) {
                    case ElementValue.Test.Flag flag -> {
                        into.put("kind", "choose");
                        into.put("flag", flag.place().spelled());
                        elementComputation(into.putObject("whenSet"), it.whenHolds());
                    }
                    case ElementValue.Test.Compared compared -> {
                        into.put("kind", "compared");
                        elementComputation(into.putObject("form"),
                                new ElementValue.Affine(compared.form()));
                        into.put("relation", compared.relation().written());
                        elementComputation(into.putObject("whenHolds"), it.whenHolds());
                    }
                    case ElementValue.Test.Written written -> {
                        into.put("kind", "written");
                        into.put("place", written.place().spelled());
                        into.put("value", written.written());
                        into.put("equal", written.equal());
                        elementComputation(into.putObject("whenHolds"), it.whenHolds());
                    }
                    case ElementValue.PositionTest test -> {
                        into.put("kind", "position");
                        if (test.divisor() != ElementValue.PositionTest.THE_POSITION_ITSELF) {
                            into.put("divisor", test.divisor());
                        }
                        into.put("relation", test.relation().written());
                        into.put("against", test.against());
                        elementComputation(into.putObject("whenHolds"), it.whenHolds());
                    }
                }
                elementComputation(into.putObject("otherwise"), it.otherwise());
            }
            case ElementValue.Indexed it -> {
                into.put("kind", "indexed");
                elementComputation(into.putObject("perPosition"), it.perPosition());
                elementComputation(into.putObject("base"), it.base());
            }
            case ElementValue.OfItsCase it -> {
                into.put("kind", "case");
                into.put("subject", it.subject().spelled());
                ArrayNode arms = into.putArray("arms");
                for (ElementValue.OfItsCase.Arm arm : it.arms()) {
                    ObjectNode each = arms.addObject();
                    each.put("taken", it.taken(arm).spelled());
                    elementComputation(each.putObject("value"), arm.value());
                }
                if (it.rest() != null) {
                    elementComputation(into.putObject("otherwise"), it.rest());
                }
            }
            case ElementValue.SumOfChoices it -> {
                into.put("kind", "sum");
                elementComputation(into.putObject("besides"), it.besides());
                ArrayNode parts = into.putArray("choices");
                it.chosen().forEach((choice, weight) -> {
                    ObjectNode part = parts.addObject();
                    part.put("weight", weight.spelled());
                    elementComputation(part.putObject("value"), choice);
                });
            }
        }
    }

    /**
     * A library operation, by the alias it is published under and the operation under that alias.
     *
     * <p>Both parts and not the two joined, which is how the name holds them: a name written by
     * joining two values is one a consumer would have to split back apart. The namespace applied has
     * no operation under it and says so by having no {@code name}.
     */
    private static void operationId(ObjectNode into, ValueName.Stdlib operation) {
        switch (operation) {
            case ValueName.Stdlib.Operation it -> {
                into.put("alias", it.alias());
                into.put("name", it.name());
            }
            case ValueName.Stdlib.Namespace it -> into.put("alias", it.alias());
        }
    }

    /**
     * One line of the model, by the rule that drew it and which of that rule's lines it is.
     *
     * <p>Which of the rule's lines says what named it, because the three kinds of rule do not
     * decompose alike: a declaration's clause is written in the parts its author joined, a part of a
     * behavior's clause states as many things as a reading of it finds, and a comparison in a body
     * is a rule apiece with nothing under it unless it states several relations held together.
     * Written as one number, a reader was handed a count without being told which of the three made
     * it, and no two of them mean the same.
     *
     * <p>The rule stands inside the same object as the numbers that are counted within it, so what
     * a document allows is what this compiler can build: a statement number beside a body's
     * comparison is not a shape a reader has to decide what to do with, because the schema has no
     * such shape.
     */
    private static void authoredLineId(ObjectNode into,
                                       AuthoredLine line) {
        ObjectNode which = into.putObject("which");
        switch (line.which()) {
            case WhichLine.OfADeclarationsLine it -> {
                which.put("kind", "part");
                ruleId(which.putObject("rule"), it.rule());
                which.put("part", it.part().ordinal());
                // And which of that part's lines, which the part does not say. A conjunct states as
                // many comparisons as a reading arrives at inside it, so a document naming the
                // conjunct alone says the same of the two ends of
                // `Bool.not(String.length(name) < 1 || String.length(code) < 1)` — one line where
                // the author drew two. Written from what the line already is rather than counted
                // here: a number this assigned would be a second answer to which line a line is.
                declaredLine(which.putObject("line"), it.drawnBy());
            }
            case WhichLine.OfAComparisonOfAPart it -> {
                which.put("kind", "statement_of_part");
                ruleId(which.putObject("rule"), it.rule());
                which.put("part", it.statement().part().ordinal());
                // Which of the things the part states, and not which of the comparisons in it. A
                // choice states neither of its sides and holds its place, so the second statement of
                // a part is not its second comparison — and a reader told "comparison" would count
                // the ones it can see and land somewhere else.
                which.put("statement", it.statement().ordinal());
            }
            case WhichLine.OfAComparison it -> {
                which.put("kind", "comparison");
                ruleId(which.putObject("rule"), it.rule());
            }
            // Which of the lines the author drew, as the arms the comparison's definition takes on
            // the way to it — in the source's coordinates, which every call of a helper shares.
            case WhichLine.OfAPartOfAComparison it -> {
                which.put("kind", "part_of_comparison");
                ruleId(which.putObject("rule"), it.rule());
                ArrayNode arms = which.putArray("arms");
                it.part().line().arms().forEach(arm -> writtenArm(arms.addObject(), arm));
            }
        }
        ObjectNode facts = into.putObject("facts");
        // Which side of the line the value it wrote belongs to is an order's own answer. A rule
        // that names a value orders nothing either side of it, so a document writing a side there
        // would be publishing an answer to a question the rule was never put — and readers telling
        // two lines apart by these facts would be telling them apart by it.
        if (line.facts().claim()
                instanceof ComparisonClaim.Cut order) {
            facts.put("valueBelongsBelow", order.valueBelongs() == Towards.BELOW);
        }
        facts.put("holdsAtTheValue", line.facts().holdsAtTheValue());
        facts.put("singles", line.facts().singles());
        ArrayNode within = into.putArray("narrowedWithin");
        line.narrowedWithin().forEach(each -> typeId(within.addObject(), each));
    }

    /**
     * Which line of a declaration's conjunct this is, as the reading that drew it named it.
     *
     * <p>Two shapes because a conjunct draws lines two ways, and a document that had one word for
     * both would be saying which of them a reader is holding by leaving it out. A comparison inside
     * the conjunct places its own end and the statement that read it names that line; what taking
     * the conjunct away moves is the conjunct's line, paired with whichever of its statements are
     * about the number so that the lines it draws on two numbers are two.
     *
     * <p>Translated and not counted. The statements are numbered where a conjunct is read for what
     * it states, and a number assigned here would be a second answer to which line a line is —
     * which is the mistake the conjunct alone already was.
     */
    private static void declaredLine(ObjectNode into,
                                     souther.compiler.check.DeclaredLine line) {
        switch (line) {
            case souther.compiler.check.DeclaredLine.OfAStatement it -> {
                into.put("kind", "statement");
                into.put("statement", it.statement().ordinal());
                if (!it.statement().inside().isEmpty()) {
                    insideStatements(into.putArray("inside"), it.statement());
                }
            }
            case souther.compiler.check.DeclaredLine.OfAConjunct it -> {
                into.put("kind", "conjunct");
                ArrayNode paired = into.putArray("pairedWith");
                it.pairedWith().stream()
                        .sorted(Comparator
                                .comparingInt(souther.compiler.check.InvariantStatementId::ordinal)
                                .thenComparing(each -> each.inside().toString()))
                        .forEach(each -> {
                            if (each.inside().isEmpty()) {
                                paired.add(each.ordinal());
                            } else {
                                ObjectNode inner = paired.addObject();
                                inner.put("statement", each.ordinal());
                                insideStatements(inner.putArray("inside"), each);
                            }
                        });
            }
        }
    }

    /** The statements {@code statement} is within, the outermost first. */
    private static void insideStatements(ArrayNode into,
                                         souther.compiler.check.InvariantStatementId statement) {
        statement.inside().forEach(into::add);
    }

    /** A level, as the thing it is a level of writes it: a place on a carrier, or a number. */
    private static void level(ObjectNode into, Level at) {
        switch (at) {
            case Level.OnACarrier on -> {
                into.put("kind", "on_a_carrier");
                carrier(into.putObject("carrier"), on.of());
                into.put("at", on.written());
            }
            case Level.OfTheQuantity counted -> {
                into.put("kind", "a_count");
                into.put("at", counted.written());
            }
        }
    }

    /**
     * Which declaration a type is, as this document carries it.
     *
     * <p>The pair, because that is what a type's identity is: two modules may each declare a
     * {@code Status} and they are two types. Written as one word — the name alone, or the two
     * joined — the two project onto one identity, and a module name has dots in it so a joined
     * spelling cannot even be taken apart again. One writer, because every place a published
     * identity names a type wants the same answer.
     *
     * <p>A type the language declares has no module to name. It is one of a closed set the
     * language fixes, so its name is its identity and {@code kind} says which sort it is.
     */
    private static void typeId(ObjectNode into, TypeSymbol type) {
        switch (type) {
            case TypeSymbol.AtModule at -> {
                into.put("kind", "declared");
                into.put("module", at.module());
                into.put("name", at.name());
            }
            case TypeSymbol.Primitive it -> {
                into.put("kind", "primitive");
                into.put("name", it.name());
            }
            case TypeSymbol.LanguageCase it -> {
                into.put("kind", "language_case");
                into.put("name", it.name());
            }
        }
    }

    /**
     * Which order a level is counted on, in this document's own words.
     *
     * <p>Said by a switch over the orders there are rather than by what this compiler calls one to
     * itself. A record's {@code toString} is a rendering of a Java class — {@code Whole[]} — and
     * publishing it as part of an identity makes the class's shape a contract: a field added to a
     * carrier, or a rename, would silently be a new identity for the same order.
     */
    private static void carrier(ObjectNode into, Carrier of) {
        switch (of) {
            case Carrier.Whole _ -> into.put("kind", "whole");
            case Carrier.Dense _ -> into.put("kind", "dense");
            case Carrier.Days _ -> into.put("kind", "days");
            case Carrier.Seconds _ -> into.put("kind", "seconds");
            case Carrier.SecondsOfDay _ ->
                    into.put("kind", "seconds_of_day");
            case Carrier.Nanos _ -> into.put("kind", "nanos");
            case Carrier.Text _ -> into.put("kind", "text");
            // The enumeration itself, because two enumerations are two orders however alike their
            // cases count. Which cases it has is what the order is made of and is written with it.
            case Carrier.Ordinal it -> {
                into.put("kind", "ordinal");
                // The enumeration and the places it declares, because two enumerations are two
                // orders however alike their cases count, and where a case comes in the
                // declaration is what the order is.
                typeId(into.putObject("enumeration"), it.enumeration());
                ArrayNode cases = into.putArray("cases");
                it.cases().forEach(each -> typeId(cases.addObject(), each));
            }
        }
    }

    /** Where the run beside a line stops, which is one of the three things that can have stopped
     *  it. */
    private static void farEnd(ObjectNode into, FarEnd end) {
        switch (end) {
            case FarEnd.AtALine(var line, var where) -> {
                into.put("kind", "at_a_line");
                authoredLineId(into.putObject("line"), line);
                into.put("where", where.spelled());
            }
            case FarEnd.AtTheDomain(var reaches) -> {
                into.put("kind", "at_the_domain");
                level(into.putObject("at"), reaches.at().written());
                into.put("per", reaches.at().per().spelled());
                into.put("inclusive", reaches.inclusive());
            }
            case FarEnd.AtTheOrderEnd(var towards) -> {
                into.put("kind", "at_the_order_end");
                into.put("towards", word(towards));
            }
        }
    }

    /**
     * One arm the author of a comparison took on the way to one of its lines: the choice, by the
     * construct the source wrote and the calls the comparison's definition makes to get there, and
     * which of its arms.
     */
    private static void writtenArm(ObjectNode into, WrittenLine.Arm arm) {
        constructAt(into.putObject("construct"), arm.at().origin());
        ArrayNode through = into.putArray("through");
        for (ExpansionLineage.Step step : arm.at().within()) {
            ObjectNode call = through.addObject();
            switch (step.at()) {
                case ExpansionSite.Written(var origin) -> {
                    call.put("kind", "call");
                    constructAt(call.putObject("at"), origin);
                }
                case ExpansionSite.Named(var origin) -> {
                    call.put("kind", "reference");
                    ownerOf(call, origin.owner());
                    call.put("ordinal", origin.ordinal());
                }
                // A function a caller handed in is the caller's, and a choice reached through one
                // is no arm of the comparison's ({@link WrittenChoice}).
                case ExpansionSite.Supplied supplied -> throw new IllegalStateException(
                        "an arm of a comparison is reached through calls its definition writes: "
                                + supplied);
            }
        }
        into.put("arm", arm.arm());
        into.put("selects", arm.selects());
    }

    /** A construct, by what wrote it and where it was numbered there. */
    private static void constructAt(ObjectNode into, SourceConstructOrigin origin) {
        ownerOf(into, origin.owner());
        into.put("ordinal", origin.ordinal());
        into.put("lowered", origin.lowered());
    }

    /** What wrote a construct: the module, and the definition where a body is what wrote it. */
    private static void ownerOf(ObjectNode into, WrittenOwner owner) {
        into.put("declaredIn", owner.module());
        if (owner instanceof WrittenOwner.Body body) {
            into.put("definition", body.definition());
        }
    }

    /**
     * What tells one rule of the model from another, as this document carries it.
     *
     * <p>The parts that are the identity and no more. A rule is a clause of an invariant, a
     * comparison written in a body, or a rule of an {@code ensures} clause, and each is told from
     * its neighbours by different coordinates — so this is an object per kind rather than one
     * spelling every kind is squeezed into. Not the internal value's own words: what a compiler
     * calls a rule to itself is not a contract, and this is.
     *
     * <p>Not a name and never shown to a reader. `rule` beside it is what an author is given, and
     * the two are different questions: a handle finds a rule and an identity distinguishes one.
     */
    static void ruleId(ObjectNode into, RuleRef rule) {
        into.put("kind", schemaRuleKind(rule));
        // Every part of the identity and not the parts that read well. A declaration is its module
        // and its name — two modules may each declare an `Amount` and they are two types — and a
        // construct is numbered from zero in each source, so the module is what tells one behavior's
        // twelfth construct from another's. Written without them, two rules of two modules project
        // onto one identity, which is the one thing this field may not do.
        switch (rule) {
            // The clause, by the declaration it is written on and its place among that
            // declaration's clauses — which is how somebody reading the declaration counts them.
            case RuleRef.Invariant it -> {
                into.put("declaredIn", it.clause().id().declaredOn().module());
                into.put("declaredOn", it.clause().id().declaredOn().name());
                into.put("clause", it.clause().id().ordinal());
            }
            // The rule of the clause, by the behavior it is declared on and where it sits among the
            // clauses and their arms. Two arms naming one case are two rules and differ here.
            case RuleRef.Ensures it -> {
                into.put("declaredIn", it.rule().behavior().module());
                into.put("behavior", it.rule().behavior().name());
                into.put("clause", it.rule().clause());
                into.put("arm", it.rule().arm());
            }
            // The comparison, by the definition that wrote it and the construct it was numbered as
            // there, and by the behavior reading it. The two are not one: a helper's comparison is
            // read by every behavior that calls it, and the numbering starts at zero in each
            // definition, so without the definition two helpers' first comparisons are one rule.
            case RuleRef.Comparison it -> {
                into.put("declaredIn", it.writtenIn().module());
                into.put("definition", it.writtenIn().definition());
                into.put("behavior", it.behavior());
                into.put("ordinal", it.origin().ordinal());
                into.put("lowered", it.origin().lowered());
            }
            // The fork, by the same coordinates a comparison is told apart by: a fork is a construct
            // of a definition, numbered there, and read by every behavior that calls it. Which
            // construct it is is the ordinal's to say, as a comparison's is — a document that also
            // wrote the keyword would be publishing what the source spells rather than what tells
            // one rule from another.
            case RuleRef.Fork it -> {
                into.put("declaredIn", it.writtenIn().module());
                into.put("definition", it.writtenIn().definition());
                into.put("behavior", it.behavior());
                into.put("ordinal", it.origin().ordinal());
                into.put("lowered", it.origin().lowered());
            }
            // An application the author wrote, told from the others by which application it is —
            // which takes what it was counted within, the way a comparison's does. What differs
            // from a comparison is that a behavior writes one of these in two places: a definition
            // wrote it, or the behavior's own statement of itself did, and both count from zero. So
            // which of the two is written, and the definition with it where a definition wrote it.
            // Told apart by whether `definition` is there, the two would rest on an absence that
            // already says something else in this document.
            case RuleRef.Predicate it -> {
                into.put("declaredIn", it.writtenIn().module());
                switch (it.writtenIn()) {
                    case WrittenOwner.Body body -> {
                        into.put("writtenIn", "body");
                        into.put("definition", body.definition());
                    }
                    // The behavior's own clauses, whose name is `behavior` below — one name and not
                    // two that happen to agree, which is what the rule refuses to be built
                    // otherwise ({@link RuleRef.Predicate}). Written twice it would be one fact in
                    // two fields, and a reader would have to say which of them it grouped by.
                    default -> into.put("writtenIn", "stated");
                }
                into.put("behavior", it.behavior());
                into.put("ordinal", it.origin().ordinal());
                into.put("lowered", it.origin().lowered());
            }
        }
    }

    /**
     * How schema 3 spells which kind of rule an identity is of.
     *
     * <p>A wire value and not a word for the rule, which is what the name used to say. What a rule
     * with no name is called is {@link RuleRef.Written#whatItIs}'s answer, and what one with a name
     * is called is the author's; the two surfaces say one thing and are still separate values,
     * because what a document groups by is a contract a version pins and what a reader is shown is
     * not. That they agree today is held over every kind of rule the seal has rather than by their
     * being one string.
     *
     * <p>Here rather than at the one place it is written, for the reason the others are. No
     * {@code default}, so a rule shape added and not given a spelling stops the compile rather than
     * arriving in a document as one that already existed.
     */
    public static String schemaRuleKind(RuleRef rule) {
        return switch (rule) {
            case RuleRef.Invariant _ -> "invariant";
            case RuleRef.Ensures _ -> "ensures";
            // The rule and not the construct it is written in. A comparison may stand in the
            // condition of an `if` or a `guard`, be given a name above the fork that tests it, or be
            // what the behavior answers with, and it is one rule in all of those — so `guard` was a
            // word for where some of them happen to be written, and false of the rest. Documents of
            // version 3 carry `guard` here; the word moved with the version rather than under one,
            // because a document already written groups by what it was told.
            case RuleRef.Comparison _ -> "comparison";
            // A fork whose condition states none of the others. Its own word because what a reader
            // does about it differs from all of them: there is no line and no set of values here,
            // only that the model forks on something this compiler did not read.
            case RuleRef.Fork _ -> "fork";
            // Its own word beside that one, and not the same word. Both are rules a body writes,
            // and what a reader does about them differs: a comparison puts a line on the order the
            // values are counted on, and this tells a set of them from the rest.
            case RuleRef.Predicate _ -> "predicate";
        };
    }

    /**
     * The word a document writes for which kind of thing a question is about.
     *
     * <p>Here rather than at the one place it is written, for the reason the others are: a reader
     * holding the arms can be held to the words without reading the writer. No {@code default}, so
     * an arm added and not given a word stops the compile rather than arriving in a document as one
     * that already existed.
     */
    public static String subjectWord(StandingQuestion asked) {
        return switch (asked) {
            case StandingQuestion.Exact it -> switch (it.asks()) {
                case InputQuestion.AboutAPosition _,
                     InputQuestion.AboutANumber _ -> "position";
            };
            // Not a position, and not a number of one: what such a rule is about is what nothing
            // worked out — of the end in the one case and of the whole rule in the other, and
            // neither has a subject. What the `path` beside this names is where a reader is sent to
            // look, which is one word because it is one thing.
            case StandingQuestion.BoundaryUndetermined _,
                 StandingQuestion.NothingClassifiesIt _,
                 StandingQuestion.RegionUndetermined _ -> "filedAt";
        };
    }

    /**
     * The word a document writes for what a standing question asks.
     *
     * <p>Its own vocabulary and not the compiler's. A question asks one of the two coverage
     * obligations, or asks whether a rule places an end where nothing worked that out, or is a rule
     * nothing classified at all — and a document with a word only for the obligations would have to
     * leave the other two out or call them one of those.
     *
     * <p>Four words for four states, and the last two are not one. A rule whose end is undecided has
     * been classified far enough to say it restricts the values there, which is why the classes
     * close over it and only the border stays open; a rule nothing classified holds both open. Under
     * one word a reader of the document could not tell which of those a behavior is waiting on, and
     * the two are lifted by different work.
     */
    public static String questionWord(StandingQuestion asked) {
        return switch (asked) {
            case StandingQuestion.Exact it -> word(it.obligation());
            case StandingQuestion.BoundaryUndetermined _ -> "boundaryNotDetermined";
            case StandingQuestion.NothingClassifiesIt _ -> "notDetermined";
            case StandingQuestion.RegionUndetermined _ -> "regionNotDetermined";
        };
    }

    /**
     * The word a document writes for how far a position's rules were read.
     *
     * <p>Here rather than at the one place it is written, so a reader holding the arms can be held
     * to the words without reading the writer. No {@code default}: an arm added and not given a
     * word stops the compile rather than arriving in a document as one that already existed.
     */
    public static String readingWord(PartitionEvidence.AxisCoverage.Reading read) {
        // Partial covers both, and what is written beside it says which. A reader keying on the
        // word is told the numbers rest on something unfinished, which is what the word is for; the
        // two facts under it are not exclusive and each has a key of its own.
        return read.answered() ? "complete" : "partial";
    }

    /**
     * The report as a build reads it, explaining the source identities it carries.
     *
     * <p>The names are asked for here for the reason {@link #human} asks for them, and are put to a
     * different use. What this document says about a source is said with the identity the caller
     * handed the source over as, because that is what this compilation refers to the source by, and
     * so what makes two reasons about one file the same reason. A name is not that: it is chosen from
     * the files in front of a reader, so it says what to show and not which source.
     * That leaves the document unreadable on its own — a position in a list says nothing to anyone who
     * does not also hold the list — so the identities are written and the {@code sources} table says
     * what each of them was, and a consumer holding neither the argument list nor the editor's
     * documents can still say which file a reason is about.
     *
     * <p>Which identities get an entry is not decided here. Everything that writes one asks
     * {@link DocumentSources} for the string to write, so the table is what the document turned out to
     * carry rather than a second list of the places an identity can appear.
     */
    public String json(SourceRendering rendering) {
        DocumentSources sources = new DocumentSources(rendering);
        ObjectNode root = JSON.createObjectNode();
        root.put("schemaVersion", schemaVersion);
        root.put("compilerVersion", compilerVersion);
        root.put("status", wire(status()));
        weakening(root, weakenedBy);
        root.put("adequacy", word(adequacy()));
        // Beside the verdict rather than inside it. What `adequacy` is has not changed — a word
        // every document since the fifth version has carried — and what is new is the facts that
        // word is open on, which is a second thing to read and not a different spelling of the
        // first.
        keptOpenBy(root, sources);
        ArrayNode modulesOut = root.putArray("modules");
        for (ModuleReport module : modules) {
            ObjectNode m = modulesOut.addObject();
            m.put("module", module.module());
            m.put("status", wire(module.status()));
            weakening(m, module.weakenedBy());
            incompleteness(m, module, sources);
            // What the module's declarations are short of, beside what its bodies are. A line an
            // `invariant` drew is not any behavior's, so publishing it under one would publish it
            // under whichever a walk reached first — and left out, a consumer counting what a build
            // refuses over would come up short of what the page shows (issue #1062).
            //
            // Under the declaration that owes it, the way a behavior's findings are under the
            // behavior. What a finding says of itself is what the line asks of a row, and two
            // declarations bounding a string's length at one say it the same way — so published as
            // one flat list they are two identical objects, and which declaration a reader is being
            // sent to is exactly what {@link FindingSubject} was introduced
            // to keep.
            declarations(m.putArray("declarations"), module.declarations(), module.debts(),
                    module.declaredLines(), module.declaredExclusions(), sources,
                    module.owedByDeclarations().rulePlace(),
                    module.owedByDeclarations().rowPlace());
            // Left out where no row is written about a helper, so a document of a module with none
            // says nothing new.
            if (!module.helpers().isEmpty()) {
                helpers(m.putArray("helpers"), module.helpers(), sources);
            }
            ArrayNode behaviors = m.putArray("behaviors");
            for (BehaviorReport behavior : module.behaviors()) {
                ObjectNode b = behaviors.addObject();
                b.put("name", behavior.name());
                b.put("implementation", behavior.implementation().written());
                // Written where the rows were read, and left out where they were not. A zero here
                // is a behavior whose rows were read and numbered none of them, which a consumer
                // acts on differently from rows nobody read.
                behavior.rowCount().ifPresent(count -> b.put("rows", count));
                behavior.pending().ifPresent(count -> b.put("pending", count));
                // And what the rows themselves owe, which is a different question from either
                // count above and is answered whether or not anything ran. Outside `measured`,
                // where the arm account's entries are: an account read off the text has nothing to
                // have gone without, and put behind a measurement a row waiting for its answer
                // would be a finding with no entry to join to exactly when nobody ran the rows.
                rowObligations(b, behavior.rowsOwed(), sources);
                // And which of its rows do not hold, which the verdict is not about and a reader
                // of the document is owed all the same. Empty where none, and never absent: a
                // consumer asking whether the examples pass reads this array.
                ArrayNode notHolding = b.putArray("rowsThatDoNotHold");
                for (RowOutcome row : behavior.rowsThatDoNotHold()) {
                    aRowThatDoesNotHold(notHolding.addObject(), RowRef.of(row),
                            WhereARowIs.Shown.of(row), sources);
                }
                b.put("status", wire(behavior.status()));
                weakening(b, behavior.weakenedBy());
                signature(b, behavior.name(), behavior.signature(), sources);
                partition(b, behavior.partition(), behavior.boundaryReadings(),
                        behavior.weights(), behavior.account(), behavior.claimed(), sources,
                        behavior.rulePlace(), behavior.partPlace(),
                        behavior.evidence().combinations(), behavior.rowPlace(),
                        behavior.helpersCalledOnEachElement());
                branch(b, behavior, sources);
                decision(b, behavior, sources);
                interaction(b, behavior, sources);
                replacement(b, behavior, sources);
                stoppedAtAFigure(b, behavior.stoppedAtAFigure());
                leftToBeChanged(b, behavior.leftToBeChanged());
                reachProofsContradicted(b, behavior.name(), behavior.reachShownWrong(),
                        waysGoneDown(behavior));
                walkProofsContradicted(b, behavior.reachShownWrong());
                findings(b, behavior, sources);
            }
        }
        // Last, because what it explains is what was written above it. Where a field sits in an
        // object is nothing a reader of JSON reads, and collecting the identities first would mean
        // walking the report twice to learn what writing it says anyway.
        ObjectNode table = root.putObject("sources");
        sources.table().forEach(table::put);
        return root.toPrettyString();
    }

    /**
     * Where in which source, written once for everything that says it.
     *
     * <p>One writer for the shape, so that a source identity has one way into this document. It was
     * spelled out at each of the two places that point into a source, which is two places to write a
     * position and a line and two places to know that the id needs explaining — and a third would
     * have been written the way the first two were.
     *
     * <p>{@code writtenAt} says what the numbers beside it are. They are where this compile met the
     * code, which is where the code is written for everything read from a source this compile holds
     * and is a call in the caller's file for a body spliced in from one it does not. A consumer
     * handed the numbers alone was told an arm of {@code List.filter} is at {@code m.sou:15:23}. The
     * words come from the citation itself, so this document and the JSON a diagnostic is read from
     * say it the same way.
     */
    private static void at(ObjectNode into, Citation where, DocumentSources sources) {
        at(into, PublishedAt.of(where).orElseThrow(() -> new NoPlaceToWrite(where)), sources);
    }

    /**
     * What a module could not read, written under its own key.
     *
     * <p>Its own method, and it writes this array and no other. The order these come in is one this
     * compiler decides rather than one the model has, and what says so is that they are written
     * from a sequence somebody put in order — which is a property of the method that writes them
     * and is worth nothing if the same method writes an array that has an order already.
     *
     * <p>The places chosen and the entries put in order before any of it is written, because
     * writing is what records which sources this document owes an explanation of — so a comparison
     * made while writing would decide that table's order by how often it was asked a question.
     */
    private static void incompleteness(ObjectNode of, ModuleReport module,
                                       DocumentSources sources) {
        ArrayNode gaps = of.putArray("incompleteness");
        for (PublishedIncompleteness gap : module.incompleteness().written()) {
            ObjectNode g = gaps.addObject();
            g.put("code", word(gap.fact().code()));
            g.put("scope", word(gap.fact().scope()));
            // What the subject is, is the reason's answer; that this document has now written an
            // identity down and owes an account of it is this renderer's. The two are asked and
            // answered in that order, and neither side holds the other's half.
            g.put("subject", gap.fact().sourceIdentity()
                    .map(sources::written).orElseGet(gap.fact()::subject));
            // The one surface with a field a place is missing from, so the one that has anything to
            // refuse. A fact met nowhere a reader can be sent is written without a place, which the
            // schema allows; a fact met only where this document may not point is the other thing,
            // and the page and the generated block go on saying it because neither points anywhere.
            if (gap.metWhereNothingCanBeWritten()) {
                throw new NoPlaceToWrite(gap.fact());
            }
            gap.at().ifPresent(where -> at(g, where, sources));
        }
    }

    /**
     * The same, of a place already chosen out of the several a fact was met at.
     *
     * <p>The one writer of the field, so that a place a document points at is the same shape
     * wherever it is written. Which place it is has been settled by then: this records the source
     * as one the document owes an explanation of, and recording it is the last thing that happens
     * to a place.
     */
    private static void at(ObjectNode into, PublishedAt place, DocumentSources sources) {
        place(into.putObject("at"), place, sources);
    }

    /**
     * What kept a combination owed that no way of the body read whole reads, as one entry.
     *
     * <p>The function's place where there is one a document may write: a function written in a
     * text no reader holds is still named by what it is passed to.
     */
    private static void whyKept(ObjectNode into, WhyKept why, DocumentSources sources) {
        switch (why) {
            case WhyKept.AFunctionReadAsAWhole function -> {
                into.put("reason", "a_function_read_as_a_whole");
                PublishedAt.of(function.at()).ifPresent(place -> at(into, place, sources));
                ArrayNode shortfalls = into.putArray("shortfalls");
                for (WhyKept.Shortfall each : function.shortfalls()) {
                    ObjectNode one = shortfalls.addObject();
                    switch (each) {
                        case WhyKept.Shortfall.NotOnlyByOperations() ->
                                one.put("kind", "not_only_by_operations");
                        case WhyKept.Shortfall.ToSomeOfTheElements(var operation, var applied) -> {
                            one.put("kind", "to_some_of_the_elements");
                            one.put("operation", operation);
                            one.put("applied", word(applied));
                        }
                        case WhyKept.Shortfall.OverNoPosition(var operation) -> {
                            one.put("kind", "over_no_position");
                            one.put("operation", operation);
                        }
                    }
                }
            }
            case WhyKept.AWayReadInPart(var cause) -> {
                into.put("reason", "a_way_read_in_part");
                into.put("shortOf", word(cause));
            }
            case WhyKept.ADecisionNothingNames() -> into.put("reason", "a_decision_nothing_names");
            case WhyKept.ARuleNoDecisionReads(var at) -> {
                into.put("reason", "a_rule_no_decision_reads");
                into.put("position", at.toString());
            }
        }
    }

    /**
     * The same, into a node the caller has already put under whatever key it is writing.
     *
     * <p>The fields and not the key, because more than one key carries a place and the shape they
     * carry is one — a consumer reading a place under a second name should not have to learn a
     * second spelling of it.
     */
    private static void place(ObjectNode at, PublishedAt place, DocumentSources sources) {
        at.put("sourceId", sources.written(place.source()));
        souther.compiler.diag.PhysicalPos sits = sources.layouts().resolve(place.at());
        if (sits != null) {
            at.put("line", sits.line());
            at.put("column", sits.column());
        }
        ObjectNode writtenAt = at.putObject("writtenAt");
        place.writtenAt().fields().forEach(writtenAt::put);
    }

    /**
     * Where inside a rule a reader is sent, where that is not the whole of the rule.
     *
     * <p>Its own key and not {@code at}, which in this document is the position a rule is written
     * about. What this says is a place in a source; putting the two under one word would give a
     * consumer one name for a path through a value and a line in a file.
     *
     * <p>Written only for a reason about a part of the rule. A reader lifting the whole of a rule
     * is sent to it by the handle beside this, and a second place saying the same thing would be
     * two answers to one question — free, one day, to disagree.
     */
    private static void sentTo(ObjectNode into, RuleSite sentTo, WhereAPartIs parts,
                               DocumentSources sources) {
        placeInTheRule(sentTo, parts).ifPresent(at -> place(into.putObject("sentTo"), at, sources));
    }

    /**
     * The same for the report a person reads, as the words to put after the sentence.
     *
     * <p>Empty where the rule is the whole of what a reader lifts, and where the part is in a text
     * this compilation cannot point at — which is the state {@link PublishedAt} answers for and not
     * one decided again here.
     */
    private static Message sentTo(RuleSite sentTo, WhereAPartIs parts, SourceRendering rendering,
                                  SourceId declaredIn) {
        return sentTo(placeInTheRule(sentTo, parts), rendering, declaredIn);
    }

    /**
     * The words for a place that is laid out, and none for one the layouts hold no text of: a
     * rendering with nothing to count lines in cannot say where a place is, and "at null" is not a
     * place.
     */
    private static Message sentTo(Optional<PublishedAt> sentTo, SourceRendering rendering,
                                  SourceId declaredIn) {
        return sentTo.filter(at -> rendering.layouts().resolve(at.at()) != null)
                .<Message>map(at -> new ReportMessage.SentTo(
                        PlaceProse.said(at, rendering, declaredIn)))
                .orElse(new ReportMessage.Nothing());
    }

    /**
     * Where inside the rule a reader is sent, for the two surfaces that write it.
     *
     * <p>The one place the question is asked, so that the two readings short at one part answer it
     * alike. Asked twice, the day one of them treated a splice as a place inside the rule the other
     * would still be sending readers to the rule, and the addresses a consumer joins on would have
     * come apart for a reason nothing in the model says.
     *
     * <p>A place is one somebody can edit. A part whose code is written elsewhere — spliced in from
     * a module this compile holds no file for — points at the call rather than at what the author
     * wrote, and a reader sent there under a word meaning "inside the rule" would be looking for
     * something that is not in front of them and could not edit it if it were. There is nothing
     * inside such a rule to send them to, so what they get is the rule.
     */
    private static Optional<PublishedAt> placeInTheRule(RuleSite sentTo, WhereAPartIs parts) {
        Citation at = switch (sentTo) {
            case RuleSite.TheRuleItself _ -> null;
            case RuleSite.APartOfIt it -> parts.of(it.part());
            case RuleSite.AConstructTheAuthorWrote it -> parts.of(it.origin());
        };
        return at == null || at instanceof Citation.Elsewhere
                ? Optional.empty() : PublishedAt.of(at);
    }

    /**
     * Every row written for this behavior, with whether the answer it owes is written.
     *
     * <p>One entry per row and no number beside them. How many rows owe an answer is a fold of this
     * array, and written out as well it would be two answers about one text.
     *
     * <p>Not {@code rows} said again. That count is of the rows a reading handed back, and is
     * absent where nothing ran; this is of the rows an author wrote, and a behavior can have every
     * one of them here while no run reached any. The two are different questions about the same
     * text and neither is derived from the other.
     */
    private static void rowObligations(ObjectNode behavior, RowSummary owed,
                                       DocumentSources sources) {
        ArrayNode all = behavior.putArray("rowObligations");
        for (RowObligation each : owed.all()) {
            ObjectNode one = all.addObject();
            obligationId(one.putObject("obligationId"), each.obligationIdentity(), sources);
            // Where the row is written, which is where a reader is sent whichever way it stands:
            // an answer that is owed is written here, and one already written is read here.
            at(one, Citation.of(each.at()), sources);
            one.put("disposition", wire(each.disposition()));
        }
    }

    /** Each helper rows are written about, with how many there are and which of them say something
     *  other than that they hold. */
    private static void helpers(ArrayNode into, List<HelperRows> helpers,
                                DocumentSources sources) {
        for (HelperRows helper : helpers) {
            ObjectNode one = into.addObject();
            one.put("name", helper.helper());
            one.put("rows", helper.rows().size());
            one.put("rowsThatHold", helper.ended(HelperRowOutcome.Ended.HELD).size());
            helperRows(one.putArray("rowsThatDoNotHold"),
                    helper.ended(HelperRowOutcome.Ended.FAILED), sources);
            helperRows(one.putArray("rowsNotDecided"),
                    helper.ended(HelperRowOutcome.Ended.NOT_DECIDED), sources);
            helperRows(one.putArray("rowsOwingAnAnswer"),
                    helper.ended(HelperRowOutcome.Ended.STATES_NO_ANSWER), sources);
        }
    }

    private static void helperRows(ArrayNode into, List<HelperRowOutcome> rows,
                                   DocumentSources sources) {
        for (HelperRowOutcome row : rows) {
            ObjectNode one = into.addObject();
            switch (row.identity()) {
                case RowIdentity.Named named -> one.put("name", named.name());
                case RowIdentity.Unnamed(int ordinal) -> one.put("ordinal", ordinal);
            }
            at(one, Citation.of(row.at()), sources);
        }
    }

    /** What a document calls where a row stands. Written out rather than taken off the constant's
     *  name, for the reason every other word of this document is. */
    public static String wire(RowDisposition disposition) {
        return switch (disposition) {
            case MET -> "met";
            case UNMET -> "unmet";
        };
    }

    private static void signature(ObjectNode behavior, String named,
                                  Adequacy.SignatureEvidence signature, DocumentSources sources) {
        if (signature == null) {
            return;
        }
        // A behavior with no signature to read has no section, which is what this document has
        // always said the absence of one means. Written out instead, the section would owe an
        // `inputs` array of the positions — and how many there are is read off the very boundary
        // that was not worked out, so a `>->` composition would publish an empty one and say that
        // it takes nothing. Which behavior it happened to and what it cost is the behavior's
        // `weakening`, where it is one fact rather than one per measure that went without it.
        if (signature.notMeasurable()) {
            return;
        }
        ObjectNode out = behavior.putObject("signature");
        measured(out, signature.counted());
        ObjectNode output = out.putObject("output");
        // What the type declares is the model's and is written whether or not anybody wrote a row.
        // What the rows reached is the measurement's, and where there is none there is nothing to
        // write — four empty arrays and a zero used to say the same as a behavior every case of
        // which went uncovered.
        names(output.putArray("declared"), signature.output().declared());
        // What a row is owed at here. Every case the output can be answered with is one, and this
        // array is the only place any of them is: an axis is of an input, so no other account has
        // an entry a case of an output could coincide with. Beside `declared` and not instead of
        // it — those are the words the model writes, and these are what a finding joins on.
        ArrayNode owedOut = output.putArray("obligations");
        for (TypeSymbol each : signature.output().declared()) {
            obligationId(owedOut.addObject().putObject("obligationId"),
                    new ObligationIdentity.OfAnOutputCase(named, each), sources);
        }
        measured(output, signature.output().cases(), (node, cases) -> {
            names(node.putArray("specified"), cases.specified());
            names(node.putArray("observed"), cases.observed());
            names(node.putArray("verified"), cases.verified());
            node.put("unclassifiedRows", cases.unclassifiedRows());
        });
        ArrayNode inputs = out.putArray("inputs");
        // Every position, and this section is written only where they were counted. The one state
        // that has none to write is the one that returns above.
        for (InputCaseEvidence input : signature.positions()) {
            ObjectNode in = inputs.addObject();
            names(in.putArray("declared"), input.declared());
            names(in.putArray("excluded"), input.excluded());
            // What a row is owed at here, where this measure's account is the one that holds it: a
            // case of an input of a behavior with no position of its own. Where it has one, the
            // axes carry that entry and this array is empty — one obligation is one entry, and a
            // second array listing it would be the same thing for a consumer to reconcile.
            ArrayNode owed = in.putArray("obligations");
            for (ObligationIdentity each : signature.owned(named, input)) {
                obligationId(owed.addObject().putObject("obligationId"), each, sources);
            }
            measured(in, input.cases(), (node, cases) -> {
                names(node.putArray("specified"), cases.specified());
                names(node.putArray("executed"), cases.executed());
                names(node.putArray("verified"), cases.verified());
                node.put("unclassifiedRows", cases.unclassifiedRows());
            });
        }
    }

    private void partition(ObjectNode behavior, PartitionEvidence partition,
                                  Measure<List<BorderAssessment>> lines,
                                  List<TiltOfADerivedValue> weights,
                                  List<BorderObligationPointAssessment> account,
                                  ClaimAnnotations claimed, DocumentSources sources,
                                  PublishedRuleHandle.WhereARuleIs places, WhereAPartIs parts,
                                  CombinationCriterion criterion, WhereARowIs rowsAt,
                                  Map<ValueName.Helper, HelpersReadOnApplicationsAroundThem.Told>
                                          helpersCalledOnEachElement) {
        // The one decision, the same one the page reads. Written here as well, the two surfaces
        // answered a reader differently about which behaviors have a section at all.
        if (!(PartitionSection.of(partition) instanceof PartitionSection.Present)) {
            return;
        }
        ObjectNode out = behavior.putObject("partition");
        // Each measure's own answer, beside the entries it answered with. Read off the arrays alone,
        // a reader has the same two empties this report used to confuse: a behavior with no
        // positions to divide and one whose positions could not be read both write `[]`, and only
        // this says which. `branch` has carried its own status from the first version; these two are
        // the same measure-level fact in the one place that had nowhere to put it.
        measured(out.putObject("axesMeasure"),
                partition.partitioned());
        measured(out.putObject("boundariesMeasure"), lines);
        ArrayNode axes = out.putArray("axes");
        for (PartitionEvidence.AxisCoverage axis : partition.axes()) {
            ObjectNode a = axes.addObject();
            a.put("axis", axis.at().toString());
            a.put("path", axis.path());
            // How far the rules about this position were read, beside the classes it came to. A
            // class arrived at from part of the rules is a value the model singled out, and a rule
            // that went unread may yet refuse it — so a consumer holding these classes is told what
            // they rest on rather than left to take them for a set every member of which stands.
            // Its own words, not the ones a measure uses. `status` and `reason` say elsewhere in
            // this document whether a number was arrived at and why there is none; this says how
            // far a reading got, which is a different question about a position that has numbers.
            // Under one pair of keys a consumer would read one as the other.
            ObjectNode read = a.putObject("read");
            read.put("extent", readingWord(axis.read()));
            if (axis.read().reach() == PartitionEvidence.AxisCoverage.Reach.SOME_OUT_OF_SIGHT) {
                read.put("rulesNotReached", true);
            }
            axis.classes().forEach(a.putArray("classes")::add);
            // Whether anything the behavior states reads the position, which is what says whether
            // a row is owed at each of `classes`. Beside them and never taken out of them: the
            // classes are the model's, and `covered` is counted over them either way.
            a.put("use", word(InputUseWord.of(axis.use())));
            ArrayNode excluded = a.putArray("excluded");
            ArrayNode unproven = a.putArray("unprovenClaims");
            for (ClaimAnnotations.Said said : claimed.at(axis.path())) {
                ObjectNode e = (said.settled() ? excluded : unproven).addObject();
                e.put("class", said.classId());
                said.reasons().forEach(e.putArray("reasons")::add);
                if (!said.settled()) {
                    e.put("why", word(said.why()));
                }
            }
            // Only where there is a measurement. A position nothing was measured at used to write
            // an empty `covered` and a zero count, which reads exactly like one where every class
            // went unreached — the `status` beside them said which and nothing made a reader look.
            measured(a, axis.reached(), (node, reached) -> {
                reached.covered().stream().sorted().forEach(node.putArray("covered")::add);
                node.put("unclassifiedRows", reached.unclassifiedRows());
                // The classes of `covered` only rows that do not hold are in, where there are any.
                List<String> leaning = reached.witnessed().entrySet().stream()
                        .filter(e -> !e.getValue().anotherRow())
                        .map(Map.Entry::getKey).sorted().toList();
                if (!leaning.isEmpty()) {
                    ArrayNode only = node.putArray("coveredOnlyBy");
                    for (String id : leaning) {
                        ObjectNode one = only.addObject();
                        one.put("class", id);
                        onlyWitnessedBy(one, reached.witnessed().get(id), rowsAt, sources);
                    }
                }
            });
        }
        // The questions the model raised that nothing answered, beside the measures rather than
        // inside one. Every measure here is a reader of them, and a position no axis came back for
        // still has whatever was written about it.
        if (!partition.unanswered().isEmpty()) {
            DocumentArray standing = DocumentPart.UNANSWERED.putArray(out);
            for (PartitionEvidence.Unanswered each : partition.unanswered()) {
                DocumentItem said = standing.addObject();
                ObjectNode one = said.node();
                one.put("at", each.at());
                // The rendered label, which is what this key has always been. What it is rendered
                // from is beside it: a name is a name, and a place is a place, and a consumer that
                // needs to open a file wants the second rather than a string to take apart.
                // The same handle the border prints for a line the comparison drew, through the
                // table of sources this document carries.
                RuleHandleSurface.UNANSWERED_RULE.put(
                        said, PublishedRuleHandle.of(handle(each.cited(), places), places),
                        sources.rendering(), null);
                // What tells one rule from another, beside the words for finding it. A handle is a
                // projection of the rule and not the rule: two arms of one `ensures` clause may
                // name the same case, so the author's words for them are the same words, and two
                // questions came out as one object twice. Within this document and not a name to
                // show a reader — which is what `rule` beside it is.
                ruleId(one.putObject("ruleId"), each.rule());
                one.put("question", questionWord(each.asked()));
                // What the question is about, as the question names it. The number a line falls on
                // is beside the position rather than in place of it, because a rule about the
                // length of a string is a rule at that string: an author looking for where it is
                // written looks at the position, and what the line is on is the other half of the
                // answer.
                ObjectNode about = one.putObject("subject");
                about.put("kind", subjectWord(each.asked()));
                about.put("path", each.at());
                if (each.measure() != null) {
                    about.put("measure", each.measure());
                }
                // Why answering it stopped, in the words this document promises and through the
                // one projection the human line is written from. Written from the same value and
                // not gathered a second way: a document saying less about a question than the
                // report beside it is the two disagreeing about one question, and nothing would
                // have said which of them to believe.
                // Two fields, because the two are two facts and no order runs between them. What
                // the parts of the rule left keeps the order they were written in; what the
                // position's answer was short of names no part of the rule, so it is written on
                // its own rather than given a place among things it is not one of.
                // Each with where inside the rule to go about it, because the word is coarser than
                // what produced it and two things to lift can arrive under one of them: a clause
                // whose ends two choices left open leaves two, and a list of words says one.
                if (!whyStanding(each).isEmpty()) {
                    ArrayNode stopped = one.putArray("stopped");
                    publishedStops(each, parts).forEach(stop -> {
                        ObjectNode standsOn = stopped.addObject();
                        standsOn.put("reason", word(stop.reason()));
                        figuresMet(standsOn, stop.figures());
                        stop.leftOpen().ifPresent(open -> leftOpen(standsOn, open));
                        stop.notShownComputed().ifPresent(
                                numbers -> numbersNotShownComputed(standsOn, numbers));
                        runsStopped(standsOn, stop.runsStopped(), sources);
                        stop.sentTo().ifPresent(
                                at -> place(standsOn.putObject("sentTo"), at, sources));
                    });
                }
                whatItsPositionWasShortOf(each)
                        .ifPresent(reason -> one.put("answerStopped", word(reason)));
            }
        }
        ArrayNode offAxis = out.putArray("claimsOffAxis");
        for (ClaimAnnotations.Said said : claimed.notAt(measuredPaths(partition))) {
            ObjectNode c = offAxis.addObject();
            c.put("at", said.at());
            c.put("class", said.classId());
            said.reasons().forEach(c.putArray("reasons")::add);
            if (!said.settled()) {
                c.put("why", word(said.why()));
            }
        }
        DocumentArray boundaries = DocumentPart.BOUNDARIES.putArray(out);
        for (BorderAssessment boundary : lines.made().orElseGet(List::of)) {
            DocumentItem drawn = boundaries.addObject();
            ObjectNode b = drawn.node();
            // What this line is owed as a line: one obligation per line of its fault family, each
            // with where it stands. The four points under it are owed at places on it and carry
            // their own; these are the ids a finding about the line itself joins to.
            linesBeside(b.putArray("besides"), boundary, sources);
            // Which line this is, which the id above does not say. What a line is owed is the
            // same at every position it is read at, and this array has an entry per position, so
            // two entries can carry one obligation. This is what tells them apart, and it is what
            // an entry of `keptOpenBy` about a line names it by.
            boundaryLineId(b.putObject("lineId"), BoundaryLine.of(boundary.border()));
            b.put("axis", boundary.axis());
            // The identity, and never left out. This document says what it is about with the
            // ids the caller handed its sources over as, and `sources` explains each one; a
            // display name written here would be a file nothing in the document maps back.
            //
            // No section to leave it out against, either. A person reads a line under a heading
            // that names the module and takes the file from there; a document has no heading, so
            // a place written without its source is a line and a column belonging to nothing —
            // and where a boundary is the only place a report points at, the `sources` table has
            // no other entry to guess from.
            RuleHandleSurface.BOUNDARY_ORIGIN.put(
                    drawn, boundary.describe(places), sources.rendering(), null);
            // What the line is a line at, said rather than left to be inferred from the text beside
            // it. A line between two positions writes the other position where a line at a count
            // writes the count, and the two read alike.
            b.put("kind", word(boundary.shape()));
            b.put("value", boundary.value());
            // The four coverage items, under the border that owes them. Emitted flat, the two the
            // technique keys on the border and the two it keys on the same border were an entry each
            // and nothing said which border they belonged to — a consumer working to a coverage
            // criterion had to group them back by three fields and guess at the rest.
            ArrayNode items = b.putArray("items");
            for (BorderAssessment.Point point : boundary.points()) {
                ObjectNode i = items.addObject();
                i.put("point", word(point.role()));
                // And where the point is, which is what tells one item of this border from another:
                // a border can have two items in one role, and a document naming only the role
                // would carry the same entry twice.
                location(i.putObject("location"), point.at());
                switch (point.item()) {
                    // Why no row is owed, in the one word that says which of the two settled it.
                    // Absent, neither of them reads as anything but the report being short.
                    case ItemAssessment.NotOwed not -> {
                        i.put("notOwed", word(not.reason()));
                        // And where else it was settled, which with the line and the location is
                        // what tells this point from the same place left out elsewhere: written
                        // from the point the border issues, as `declarations[].excluded` is.
                        ArrayNode stops = i.putArray("stops");
                        boundary.border().leftOutAt(point.at()).ifPresent(left -> left.point()
                                .stops().forEach(end -> farEnd(stops.addObject(), end)));
                    }
                    // Neither owed nor refused: the exact arithmetic could not hold what settling
                    // this point needed, so nothing here says which of the two it would have been.
                    case ItemAssessment.NotWorkedOut not -> i.put("notWorkedOut", word(not.why()));
                    case ItemAssessment.Owed owed -> {
                        // What a row here has to do, whole. Two of the four ask for a place and two
                        // ask for a side, so a document carrying a value for all four would name a
                        // witness of a side as though it were the side.
                        i.put("relation", point.border().operator(point.at()));
                        i.put("against", point.border().against(point.at()));
                        // Outside the measurement's gate, because it is not this measurement's
                        // answer. What settles it is its own body of evidence, only one ground of
                        // which the coverage measure reads. So a point nobody measured can carry
                        // `knownWritable: true` beside a status saying so, and the two are
                        // consistent: one says whether a row can be written here and the other
                        // whether anybody looked for one (issue #997).
                        //
                        // The grounds beside the verdict, and the verdict kept. Two of the three are
                        // nowhere else in this document — the attempt is the human surface's and
                        // `--generate`'s — so a reader given only the boolean cannot tell a point
                        // the rules prove inhabited, which stands whatever any search afterwards
                        // makes of it, from one a search happened to reach. The two license
                        // different sentences (issue #1036).
                        ItemAssessment.WritabilityEvidence evidence = owed.writabilityEvidence();
                        i.put("knownWritable", evidence.known());
                        ArrayNode because = i.putArray("writableBecause");
                        for (ItemAssessment.WritabilityEvidence.Ground ground
                                : evidence.grounds().written()) {
                            because.add(wire(ground));
                        }
                        // Inside it, because it is. `false` here is `NoHit` — what the rows this
                        // measurement read came to — and never a measurement that was not made.
                        measured(i, owed.coverage(), (node, coverage) ->
                                node.put("hit", ItemAssessment.Coverage.hit(coverage)));
                    }
                }
            }
        }
        // What each computation of a value derived from several positions is owed, where the rule
        // cuts it at several places: a weight for each position, in place of the classes the
        // thresholds would have divided it into. Beside the borders and not under them, because a
        // computation is owed its weights whether or not a border of it was drawn.
        weightsOfTheComputations(out, weights, sources);
        // What this behavior is owed, once per point, with every reading of it. A second layer
        // and not a rewrite of `boundaries`: that array is the lines at coordinates, which is what
        // a border is, and this is the account — a guard on a name every case of a sum spreads is
        // two entries there and one here. A consumer joining a finding to what it is about joins
        // here, on the point, where on the line and the rule; and every reading is published, so
        // nothing a text report left out for room is missing from the document.
        obligations(DocumentPart.OBLIGATIONS.putArray(out), account, null, sources, places,
                rowsAt, Optional.of(parts));
        // Written where the pair space is what this behavior is held to, and left out where its
        // decisions meet: the criterion is one or the other, and a document carrying both would
        // hand a consumer a second universe of combinations nobody is owed a row in.
        if (criterion instanceof CombinationCriterion.PairFallback) {
            ObjectNode pairs = out.putObject("pairs");
            // The size of the space is the model's and is written whether or not anybody
            // counted. The counts are the measurement's and are written only where one was made;
            // `truncated` is gone from here entirely, since a space too large to walk says so
            // under `weakening`.
            pairs.put("total", partition.pairs().total());
            // Which two positions each of them is between, and how many of that relation the rows
            // reach. The sizes are the model's and are written whether or not anybody counted; the
            // counts are the measurement's and are written where one was made.
            ArrayNode between = pairs.putArray("between");
            for (PartitionEvidence.PairSpace.AxisPair pair : partition.pairs().space()) {
                ObjectNode said = between.addObject();
                said.put("one", pair.between().one().toString());
                said.put("other", pair.between().other().toString());
                said.put("total", pair.total());
                // What kept each of them that no way of the body read whole reads. A fact about
                // the body and not about the rows, so written whether or not anybody counted.
                // In the order the combinations are owed in, which is the relation's own.
                if (pair.owed() instanceof PartitionEvidence.PairSpace.Owed.Listed(var cells,
                        var kept) && !kept.isEmpty()) {
                    ArrayNode keptBy = said.putArray("kept");
                    for (PartitionEvidence.PairSpace.Cell cell : cells) {
                        List<WhyKept> why = kept.get(cell);
                        if (why == null) {
                            continue;
                        }
                        ObjectNode one = keptBy.addObject();
                        one.put("one", cell.one());
                        one.put("other", cell.other());
                        ArrayNode by = one.putArray("by");
                        for (WhyKept each : why) {
                            whyKept(by.addObject(), each, sources);
                        }
                    }
                }
                if (partition.pairs().counted().made().isPresent()) {
                    said.put("covered", partition.pairs().counts().covered(pair.between()));
                    said.put("unknown", partition.pairs().unknown(pair));
                    // The combinations among them only rows that do not hold are in.
                    ArrayNode only = null;
                    for (Map.Entry<PartitionEvidence.PairSpace.Cell, RowWitnesses> cell
                            : partition.pairs().counts().witnessed(pair.between()).entrySet()) {
                        if (cell.getValue().anotherRow()) {
                            continue;
                        }
                        if (only == null) {
                            only = said.putArray("coveredOnlyBy");
                        }
                        ObjectNode one = only.addObject();
                        one.put("one", cell.getKey().one());
                        one.put("other", cell.getKey().other());
                        onlyWitnessedBy(one, cell.getValue(), rowsAt, sources);
                    }
                }
            }
            // The two numbers over the whole space, and neither of them worked out here. What is
            // left needs the sizes and the counts together, and a writer that subtracted them
            // would be the second mechanism for one fact.
            measured(pairs, partition.pairs().counted(), (node, counts) -> {
                node.put("covered", counts.covered());
                node.put("unknown", partition.pairs().unknown());
            });
        }
        // Both arrays either way. An absent one and an empty one read the same to a person and not
        // to a reader that checks whether the field is there, and this document's shape is what the
        // schema is written against.
        ArrayNode undivided = out.putArray("notDerivable");
        DocumentArray unread = DocumentPart.NOT_READ.putArray(out);
        // Only the positions the model divides no way. The list is what a consumer reads for that
        // claim, and the other two answers are about a reading that stopped and about a rule this
        // measure has no line for — neither of which is the model saying nothing.
        partition.notDerivable().forEach(each -> {
            switch (each.why()) {
                case UndividedPosition.Why.Absent _ -> undivided.add(each.at().toString());
                case UndividedPosition.Why.CannotDerive _,
                     UndividedPosition.Why.StatedWithoutALine _,
                // Nor a position of a behavior whose body this image has none of. What is short
                // there is the reading of the body, which the measure beside this list says it
                // went without — written here as well, a consumer would be told it once per
                // position of a behavior nothing read anything of.
                     UndividedPosition.Why.BodyNotInEvaluation _ -> { }
            }
        });
        // The position and what stopped it, kept as the product they are. Which limit a position is
        // waiting on is the thing this list was added to say, and a document that named only the
        // position would leave a consumer to guess it back.
        //
        // Asked of the one reading both surfaces write from. Written from the undivided positions
        // alone, this list was short of every rule left unread at a position the axes went on to
        // measure — which a person reading the report was shown and a consumer keyed on this
        // document was not.
        partition.notRead().forEach(each -> {
            DocumentItem row = unread.addObject();
            ObjectNode said = row.node();
            said.put("position", each.at());
            said.put("reason", word(each.reason()));
            // And the figures it stopped at, which the word is coarser than: a consumer told a
            // part of a rule was not read is told which figure a wider run would have to allow.
            figuresMet(said, each.figures());
            // And where the runs of the rows tried for it stopped, which is no figure: each is an
            // input the model has not decided about, and the word does not say which.
            runsStopped(said, each.runsStopped(), sources);
            // And the values a row built and run got to the rule at, as the model writes them,
            // where what stopped it is that not every value is shown to: absent where none was,
            // and never a claim about any value it does not list.
            if (!each.shownReachedAt().isEmpty()) {
                ArrayNode shown = said.putArray("shownReachedAt");
                each.shownReachedAt().forEach(shown::add);
            }
            // And which rule, where one was read and could not be used. Absent where the reading
            // never arrived at the rules of the position: there is nothing to name, and a field
            // holding a placeholder would say this compiler had looked at a rule it never saw.
            // Present, the pair is this: `rule` is the handle an author acts on and `ruleId` is
            // what tells one rule from another, and the two are not in step wherever a rule has no
            // name of its own.
            if (each instanceof PartitionEvidence.NotRead.ARule rule) {
                RuleHandleSurface.NOT_READ_RULE.put(
                        row, PublishedRuleHandle.of(handle(rule.cited(), places), places), sources.rendering(), null);
                ruleId(said.putObject("ruleId"), rule.rule());
                // And where inside the rule, for a reason that is about a part of it. The handle
                // above sends a reader to the rule, which is the whole answer while what they lift
                // is the rule; an end a choice left open is lifted at the `||`, and the clause the
                // handle names reads perfectly well. Absent where the rule is the whole of it,
                // rather than repeating the rule's own place under a second key.
                sentTo(said, rule.finding().sentTo(), parts, sources);
            }
            if (each instanceof PartitionEvidence.NotRead.AnUnclassifiedRule rule) {
                RuleHandleSurface.NOT_READ_RULE.put(
                        row, PublishedRuleHandle.of(handle(rule.cited(), places), places), sources.rendering(), null);
                ruleId(said.putObject("ruleId"), rule.rule());
                sentTo(said, rule.sentTo(), parts, sources);
            }
        });
        // And what the cases of each line not worked out for their number were, an entry per line
        // and per case asked, beside the entries above and joined to them by the rule. Never put
        // into those: two of them about one rule are one finding, and two counts are two counts.
        DocumentArray expanded = DocumentPart.CASE_EXPANSIONS.putArray(out);
        List<CasesAtARule<CaseExpansion.CameTo>> told = partition.caseExpansions();
        List<CaseOfALine> numbered = casesNumbered(told);
        for (int at = 0; at < told.size(); at++) {
            caseExpansionRow(expanded.addObject(), told.get(at), numbered.get(at), places,
                    parts, sources, helpersCalledOnEachElement);
        }
        // And, where a line was read all the same at a cost, the helper its cases choose among:
        // beside the entries above, which say why a line was not read, and written only where
        // there is one.
        if (!partition.costlyReadings().isEmpty()) {
            DocumentArray costly = DocumentPart.COSTLY_READINGS.putArray(out);
            for (CasesAtARule<List<CaseExpansion.MultipliedHelper>> each
                    : partition.costlyReadings()) {
                costlyReadingRow(costly.addObject(), each, places, parts, sources,
                        helpersCalledOnEachElement);
            }
        }
        // And where a run stops only past what the representation holds, once each, where there
        // is any.
        if (!partition.stopsPastTheRepresentation().isEmpty()) {
            ArrayNode stops = out.putArray("stopsPastTheRepresentation");
            for (StopPastTheRepresentation each : partition.stopsPastTheRepresentation()) {
                ObjectNode one = stops.addObject();
                one.put("operation", each.operation());
                // Where a reader can be sent: a place the sources lay out at a line.
                PublishedAt.of(Citation.of(each.at()))
                        .filter(place -> sources.layouts().resolve(place.at()) != null)
                        .ifPresent(place -> at(one, place, sources));
            }
        }
    }

    /** One rule's line and what one of its cases was, as a row of {@code caseExpansions}. */
    private static void caseExpansionRow(DocumentItem row, CasesAtARule<CaseExpansion.CameTo> each,
                                         CaseOfALine which,
                                         PublishedRuleHandle.WhereARuleIs places,
                                         WhereAPartIs parts, DocumentSources sources,
                                         Map<ValueName.Helper,
                                                 HelpersReadOnApplicationsAroundThem.Told>
                                                 helpersCalledOnEachElement) {
        ObjectNode said = caseRowOf(row, RuleHandleSurface.CASE_EXPANSION_RULE, each, places,
                sources);
        said.put("case", which.ordinal());
        said.put("casesOfTheLine", which.of());
        // What the case came to, at each copy of the rule it was read at: one case, and an
        // answer for each copy that answered it differently.
        readingsOfACase(said, each, (one, reading) -> {
            caseExpansion(one.putObject("caseExpansion"), reading.answer(), parts, sources);
            reading.answer().helperHoldingEveryChoice(reading.readAt().inOrder())
                    .ifPresent(declared -> {
                        ObjectNode helper = one.putObject("helperToDeclare");
                        helper.put("helper", declared.helper().toString());
                        ArrayNode inside = helper.putArray("calledInside");
                        declared.calledInside().forEach(caller -> inside.add(caller.toString()));
                    });
            calledOnEachElement(helpersCalledOnEachElement, reading.readAt().inOrder(),
                    suggestedAt(reading.answer(), reading.readAt().inOrder()))
                    .ifPresent(onEach -> helperCalledOnEachElement(one, onEach, parts, sources));
        });
    }

    /** One rule's line read at a cost and the helpers its cases choose among, as a row of
     *  {@code costlyReadings}. */
    private static void costlyReadingRow(DocumentItem row,
                                         CasesAtARule<List<CaseExpansion.MultipliedHelper>> each,
                                         PublishedRuleHandle.WhereARuleIs places,
                                         WhereAPartIs parts, DocumentSources sources,
                                         Map<ValueName.Helper,
                                                 HelpersReadOnApplicationsAroundThem.Told>
                                                 helpersCalledOnEachElement) {
        ObjectNode said = caseRowOf(row, RuleHandleSurface.COSTLY_READING_RULE, each, places,
                sources);
        readingsOfACase(said, each, (one, reading) -> {
            ArrayNode out = one.putArray("helpers");
            reading.answer().forEach(helper ->
                    multipliedHelper(out.addObject(), helper, parts, sources));
            calledOnEachElement(helpersCalledOnEachElement, reading.readAt().inOrder(),
                    reading.answer().stream().map(CaseExpansion.MultipliedHelper::helper)
                            .toList())
                    .ifPresent(onEach -> helperCalledOnEachElement(one, onEach, parts, sources));
        });
    }

    /** The helper a comparison is written in that a function applied outside it calls on each
     *  element, as a reading of the comparison says it. */
    private static void helperCalledOnEachElement(ObjectNode one, OnEachElement said,
                                                  WhereAPartIs parts, DocumentSources sources) {
        ObjectNode helper = one.putObject("helperCalledOnEachElement");
        helper.put("helper", said.named().helper().toString());
        ArrayNode calls = helper.putArray("calls");
        for (ModelOccurrence call : said.named().calls()) {
            ObjectNode at = calls.addObject();
            copyId(at.putObject("construct"), call);
            writtenAt(at, call, parts, sources);
        }
        ArrayNode inside = helper.putArray("calledInside");
        said.calledInside().forEach(caller -> inside.add(caller.toString()));
        ArrayNode left = helper.putArray("leftReadAgainBy");
        said.leftReadAgainBy().forEach(other -> left.add(other.toString()));
    }

    /** What every row about a case of a line says first: the rule, the line, where on it, and
     *  which of the author's lines, as the arms on the way to it, since two lines written apart
     *  can come to one relation and these are told apart by it. */
    private static ObjectNode caseRowOf(DocumentItem row, RuleHandleSurface surface,
                                        CasesAtARule<?> each,
                                        PublishedRuleHandle.WhereARuleIs places,
                                        DocumentSources sources) {
        ObjectNode said = row.node();
        surface.put(row, PublishedRuleHandle.of(handle(each.cited(), places), places),
                sources.rendering(), null);
        ruleId(said.putObject("ruleId"), each.rule());
        said.put("line", each.line());
        said.put("cutAt", each.cutAt());
        ArrayNode arms = said.putArray("arms");
        each.which().line().written().arms().forEach(arm -> writtenArm(arms.addObject(), arm));
        return said;
    }

    /** The readings of a case, each with the copies of the rule it was read at and what it
     *  answered, which {@code answer} writes. */
    private static <A> void readingsOfACase(ObjectNode said, CasesAtARule<A> each,
                                            BiConsumer<ObjectNode, CasesAtARule.Reading<A>>
                                                    answer) {
        ArrayNode readings = said.putArray("readings");
        for (CasesAtARule.Reading<A> reading : each.readings()) {
            ObjectNode one = readings.addObject();
            ArrayNode copies = one.putArray("readAt");
            reading.readAt().forEach(copy -> copyId(copies.addObject(), copy));
            answer.accept(one, reading);
        }
    }

    /** Which of the cases a rule's line was told of an entry is, from one, and of how many. */
    private record CaseOfALine(int ordinal, int of) {}

    /**
     * Each entry numbered among those about the same line of the same rule, in the order they
     * stand. Two entries are two cases ({@link CasesAtARule#key}), which is all the number
     * says: the condition a case was said as is what tells it apart, and it is too long to be
     * read. The line is the entry's own ({@link CasesAtARule#lineOfTheRule}), the half of
     * its key a case is not, so what the number counts and what tells entries apart are one
     * identity.
     */
    private static List<CaseOfALine> casesNumbered(List<CasesAtARule<CaseExpansion.CameTo>> expanded) {
        Map<CasesAtARule.LineOfARule, Integer> of = new HashMap<>();
        for (CasesAtARule<CaseExpansion.CameTo> each : expanded) {
            of.merge(each.lineOfTheRule(), 1, Integer::sum);
        }
        Map<CasesAtARule.LineOfARule, Integer> sofar = new HashMap<>();
        List<CaseOfALine> out = new ArrayList<>();
        for (CasesAtARule<CaseExpansion.CameTo> each : expanded) {
            CasesAtARule.LineOfARule line = each.lineOfTheRule();
            out.add(new CaseOfALine(sofar.merge(line, 1, Integer::sum), of.get(line)));
        }
        return out;
    }

    /** Which of the author's lines, as the arms on the way to it, in a clause: nothing for the
     *  comparison itself. */
    private static String armsSaid(WrittenLine written, Page page) {
        if (written.arms().isEmpty()) {
            return "";
        }
        List<String> arms = written.arms().stream()
                .map(arm -> page.say(new ReportMessage.ArmOfTheConstructIn(arm.arm() + 1,
                        word(arm.at().origin().kind()),
                        WrittenOwner.theBodyThatWrote(arm.at().origin().owner()).definition())))
                .toList();
        String said = arms.getLast();
        for (int i = arms.size() - 2; i >= 0; i--) {
            said = page.say(new ReportMessage.ThenAfter(arms.get(i), said));
        }
        return page.say(new ReportMessage.DownTheArms(said));
    }

    /**
     * How many ways one case of a line was and what made the parts it is taken apart on. What made
     * them is not a factoring of the count, which is why it is a list beside it and not a product.
     */
    private static void caseExpansion(ObjectNode into, CaseExpansion.CameTo expansion,
                                      WhereAPartIs parts, DocumentSources sources) {
        ObjectNode structural = into.putObject("structuralWays");
        switch (expansion.counted().structuralWays()) {
            case CaseCount.Ways.Exactly(var ways) -> structural.put("exactly", ways.toString());
            case CaseCount.Ways.MoreThan(var ways) -> structural.put("moreThan", ways.toString());
        }
        ObjectNode consistent = into.putObject("numericallyConsistentWays");
        switch (expansion.counted().numericallyConsistentWays()) {
            case NumericallyConsistentWays.Counted.AtMost(var ways) ->
                    consistent.put("atMost", ways.toString());
            case NumericallyConsistentWays.Counted.NotCounted(var why) ->
                    consistent.put("notCounted", word(why));
        }
        expansion.counted().walkedWaysAtMost().ifPresent(ways ->
                into.put("walkedWaysAtMost", ways.toString()));
        switch (expansion.attributed()) {
            case CaseExpansion.NotAttributed(var why) -> into.put("notAttributed", word(why));
            case CaseExpansion.Attributed attributed -> {
                into.put("partsSplitOn", attributed.partsSplitOn());
                into.put("unattributed", attributed.unattributed());
                ArrayNode factors = into.putArray("factors");
                attributed.factors().forEach(each ->
                        factor(factors.addObject(), each, parts, sources));
                ArrayNode multiplied = into.putArray("multipliedHelpers");
                attributed.multiplied().forEach(each ->
                        multipliedHelper(multiplied.addObject(), each, parts, sources));
            }
        }
        ArrayNode diagnosed = into.putArray("diagnosed");
        expansion.diagnosed().forEach(each -> diagnosis(diagnosed.addObject(), each));
    }

    /** How many ways some parts of a case can come out together, where they compare one
     *  number. */
    private static void diagnosis(ObjectNode into, CaseExpansion.Diagnosis diagnosis) {
        switch (diagnosis) {
            case CaseExpansion.OrderedBoundaries ordered -> {
                into.put("kind", "orderedBoundaries");
                into.put("quantity", ordered.quantity());
                into.put("comparisons", ordered.comparisons());
                into.put("points", ordered.points());
                into.put("waysAtMost", ordered.waysAtMost());
            }
            case CaseExpansion.CorrelatedRemainders remainders -> {
                into.put("kind", "correlatedRemainders");
                into.put("dividend", remainders.dividend());
                into.put("divisor", remainders.divisor());
                into.put("comparisons", remainders.comparisons());
                into.put("ways", remainders.ways());
            }
        }
    }

    /** One thing in the model that made some of the parts a case is taken apart on. */
    private static void factor(ObjectNode into, CaseExpansion.Factor factor, WhereAPartIs parts,
                               DocumentSources sources) {
        switch (factor) {
            case CaseExpansion.Choice choice -> {
                into.put("kind", "choice");
                copyId(into.putObject("construct"), choice.construct());
                writtenAt(into, choice.construct(), parts, sources);
                into.put("choice", word(choice.kind()));
                into.put("alternatives", choice.alternatives());
                into.put("times", choice.times());
                choice.operation().ifPresent(operation ->
                        into.put("operation", operationNamed(operation)));
            }
            case CaseExpansion.Applications applications -> {
                into.put("kind", "applications");
                copyId(into.putObject("call"), applications.call());
                writtenAt(into, applications.call(), parts, sources);
                into.put("operation", operationNamed(applications.operation()));
                into.put("applications", applications.applications());
            }
            case CaseExpansion.KeptWays kept -> {
                into.put("kind", "keptWays");
                ArrayNode by = into.putArray("keptBy");
                for (ModelOccurrence each : kept.keptBy()) {
                    ObjectNode one = by.addObject();
                    copyId(one.putObject("construct"), each);
                    writtenAt(one, each, parts, sources);
                }
                into.put("ways", kept.ways());
                into.put("times", kept.times());
            }
        }
    }

    /** A helper whose readings the choices of a case multiply, with each comparison of it that
     *  made their parts and the helpers its call is written inside. */
    private static void multipliedHelper(ObjectNode into, CaseExpansion.MultipliedHelper helper,
                                         WhereAPartIs parts, DocumentSources sources) {
        into.put("helper", helper.helper().toString());
        ArrayNode madeAt = into.putArray("madeAt");
        for (ModelOccurrence each : helper.madeAt()) {
            ObjectNode one = madeAt.addObject();
            copyId(one.putObject("construct"), each);
            writtenAt(one, each, parts, sources);
            ArrayNode inside = one.putArray("calledInside");
            CaseExpansion.MultipliedHelper.calledInside(each).forEach(
                    caller -> inside.add(caller.toString()));
        }
    }

    /**
     * Where an author goes about a construct of the model a count names: the construct they wrote,
     * which every copy of it through a helper's calls is, and nothing where a pass composed it.
     *
     * <p>The one place the question is asked, for the places this report looks up
     * ({@link #partPlaces}) and for the two surfaces that write them, so that what is looked up is
     * what is written.
     */
    private static Optional<RuleSite> whereItIsWritten(ModelOccurrence construct) {
        return construct.origin().isWritten()
                ? Optional.of(new RuleSite.AConstructTheAuthorWrote(construct.origin()))
                : Optional.empty();
    }

    /** {@code construct}'s place, under {@code at}, where this document can point at it. */
    private static void writtenAt(ObjectNode into, ModelOccurrence construct, WhereAPartIs parts,
                                  DocumentSources sources) {
        whereItIsWritten(construct).flatMap(site -> placeInTheRule(site, parts))
                .ifPresent(at -> place(into.putObject("at"), at, sources));
    }

    /** An operation of the language as the library publishes it. */
    private static String operationNamed(ValueName.Stdlib operation) {
        return operation.qualified();
    }

    /**
     * One case in a sentence: the two counts, then what made its parts as a list. Never joined by
     * a sign of multiplication, which would say the count is their product.
     */
    private static String caseExpansionSaid(CaseExpansion.CameTo expansion,
                                            Function<ModelOccurrence, Message> writtenIn,
                                            Function<ModelOccurrence, Message> calledAt,
                                            Page page) {
        StringBuilder out = new StringBuilder(page.say(
                switch (expansion.counted().structuralWays()) {
                    case CaseCount.Ways.Exactly(var ways) ->
                            new ReportMessage.StructuralWays(grouped(ways));
                    case CaseCount.Ways.MoreThan _ ->
                            new ReportMessage.MoreStructuralWaysThanCounted();
                }));
        switch (expansion.counted().numericallyConsistentWays()) {
            case NumericallyConsistentWays.Counted.AtMost(var ways) -> out.append(page.say(
                    new ReportMessage.AtMostNumericallyConsistentWays(grouped(ways))));
            case NumericallyConsistentWays.Counted.NotCounted(var why) -> out.append(page.say(
                    new ReportMessage.NumericallyConsistentWaysNotCounted(switch (why) {
                        case STATES_A_COUNT_IS_TAKEN_IN ->
                                new ReportMessage.TheStatesACountIsTakenIn();
                        case WAYS_A_COUNT_IS_HELD_TO -> new ReportMessage.TheWaysACountIsHeldTo();
                    })));
        }
        expansion.counted().walkedWaysAtMost().ifPresent(ways -> out.append(page.say(
                new ReportMessage.AtMostWaysWalkedFromTheRemainders(grouped(ways)))));
        switch (expansion.attributed()) {
            case CaseExpansion.NotAttributed(var why) -> out.append(page.say(
                    new ReportMessage.WhatMadeItsPartsWasNotRead(switch (why) {
                        case NOTHING_DERIVED -> new ReportMessage.WhatWasHeldOfItsDerivation();
                        case STEPS_A_READING_TAKES -> new ReportMessage.TheStepsAReadingTakes();
                    })));
            case CaseExpansion.Attributed attributed -> {
                if (!attributed.factors().isEmpty()) {
                    out.append(page.say(new ReportMessage.ItsPartsWereMadeBy(reasons(page,
                            attributed.factors().stream()
                                    .map(factor -> factorSaid(factor,
                                            each -> page.say(writtenIn.apply(each)), page))
                                    .toList()))));
                }
                if (attributed.unattributed() > 0) {
                    out.append(page.say(new ReportMessage.PartsMadeByNothingNamed(
                            grouped(attributed.unattributed()),
                            grouped(attributed.partsSplitOn()))));
                }
                attributed.multiplied().forEach(helper -> out.append(
                        multipliedHelperSaid(helper, writtenIn, calledAt, page)));
            }
        }
        if (!expansion.diagnosed().isEmpty()) {
            out.append(page.say(new ReportMessage.WhatTheNumbersLeaveOfThem(reasons(page,
                    expansion.diagnosed().stream()
                            .map(each -> page.say(diagnosisSaid(each))).toList()))));
        }
        return out.toString();
    }

    /** A count as a page writes one: in groups of three. */
    private static String grouped(long count) {
        return String.format(Locale.ROOT, "%,d", count);
    }

    /** The same, of a count that may not fit in a long. */
    private static String grouped(BigInteger count) {
        return String.format(Locale.ROOT, "%,d", count);
    }

    /** How many ways some parts can come out together, in a clause. */
    private static Message diagnosisSaid(CaseExpansion.Diagnosis diagnosis) {
        return switch (diagnosis) {
            case CaseExpansion.OrderedBoundaries ordered -> ordered.points() == 1
                    ? new ReportMessage.ComparisonsTurnAtOnePoint(grouped(ordered.comparisons()),
                            ordered.quantity(), grouped(ordered.waysAtMost()))
                    : new ReportMessage.ComparisonsTurnAtPoints(grouped(ordered.comparisons()),
                            ordered.quantity(), grouped(ordered.points()),
                            grouped(ordered.waysAtMost()));
            case CaseExpansion.CorrelatedRemainders remainders -> remainders.ways() == 1
                    ? new ReportMessage.RemaindersComeOutOneWay(
                            grouped(remainders.comparisons()), remainders.dividend(),
                            Long.toString(remainders.divisor()))
                    : new ReportMessage.RemaindersComeOutWays(grouped(remainders.comparisons()),
                            remainders.dividend(), Long.toString(remainders.divisor()),
                            grouped(remainders.ways()));
        };
    }

    /**
     * A helper whose readings a case's choices multiply, as a suggestion an author can take: what
     * the helper is, where its comparisons were read, and the helpers its call has to move out of.
     * Nothing about what the case would come to, which is another compilation.
     */
    private static String multipliedHelperSaid(CaseExpansion.MultipliedHelper helper,
                                               Function<ModelOccurrence, Message> writtenIn,
                                               Function<ModelOccurrence, Message> calledAt,
                                               Page page) {
        // Each place once for what it says: two readings made at one place in one call are one
        // place to send a reader to.
        Set<Message> at = new LinkedHashSet<>();
        Set<ValueName.Helper> inside = new LinkedHashSet<>();
        for (ModelOccurrence each : helper.madeAt()) {
            Message calls = calledAt.apply(each);
            at.add(calls instanceof ReportMessage.Nothing ? writtenIn.apply(each)
                    : new ReportMessage.PlaceInCalls(writtenIn.apply(each), calls));
            inside.addAll(CaseExpansion.MultipliedHelper.calledInside(each));
        }
        return page.say(new ReportMessage.ChoicesMultiplyTheHelper(helper.helper().name(),
                Joined.reasons(List.copyOf(at)), inside.isEmpty() ? new ReportMessage.Nothing()
                        : new ReportMessage.TheCallIsWrittenInsideHelpers(
                                listed(page, inside.stream().map(each -> "`" + each.name() + "`")
                                        .toList()))));
    }

    /** A helper every choice of a case is written in, as a suggestion an author can take, with
     *  the helpers its call has to move out of. */
    private static String helperToDeclareSaid(CaseExpansion.HelperToDeclare declared, Page page) {
        return page.say(new ReportMessage.EveryChoiceIsWrittenInTheHelper(
                declared.helper().name(), declared.calledInside().isEmpty()
                        ? new ReportMessage.Nothing()
                        : new ReportMessage.TheCallIsWrittenInsideHelpers(listed(page,
                                declared.calledInside().stream()
                                        .map(each -> "`" + each.name() + "`").toList()))));
    }

    /**
     * A helper a comparison is written in that a call outside it applies to each element, as a
     * suggestion an author can take: where the calls are, the helpers that call it, which a call
     * of it has to move out of, and the helpers the other rules suggest at the same reading that
     * leave the comparison read again on each application.
     */
    private static String helperOnEachElementSaid(OnEachElement said,
                                                  Function<ModelOccurrence, Message> writtenIn,
                                                  Page page) {
        Set<Message> at = new LinkedHashSet<>();
        said.named().calls().forEach(call -> at.add(writtenIn.apply(call)));
        String out = page.say(new ReportMessage.TheHelperIsCalledOnEachElement(
                said.named().helper().name(), Joined.reasons(List.copyOf(at)),
                said.calledInside().isEmpty() ? new ReportMessage.Nothing()
                        : new ReportMessage.TheCallIsWrittenInsideHelpers(listed(page,
                                said.calledInside().stream()
                                        .map(each -> "`" + each.name() + "`").toList()))));
        return said.leftReadAgainBy().isEmpty() ? out
                : out + page.say(new ReportMessage.DeclaringThemLeavesItReadAgain(listed(page,
                        said.leftReadAgainBy().stream()
                                .map(each -> "`" + each.name() + "`").toList())));
    }

    /** One thing that made some of a case's parts, as an author would find it. */
    private static String factorSaid(CaseExpansion.Factor factor,
                                     Function<ModelOccurrence, String> writtenIn, Page page) {
        return page.say(switch (factor) {
            case CaseExpansion.Choice choice -> {
                Message what = switch (choice.kind()) {
                    case IF -> new ReportMessage.TheIf();
                    case MATCH -> new ReportMessage.TheMatch();
                    case CASES -> choice.operation().<Message>map(operation ->
                                    new ReportMessage.TheCasesOf(operationNamed(operation)))
                            .orElse(new ReportMessage.TheCasesOfAnOperation());
                };
                String in = writtenIn.apply(choice.construct());
                yield choice.times() == 1
                        ? new ReportMessage.ChosenOnce(what, in, grouped(choice.alternatives()))
                        : new ReportMessage.ChosenTimes(what, in, grouped(choice.alternatives()),
                                grouped(choice.times()));
            }
            case CaseExpansion.Applications applications -> applications.applications() == 1
                    ? new ReportMessage.TheCallOnOneApplication(
                            operationNamed(applications.operation()),
                            writtenIn.apply(applications.call()))
                    : new ReportMessage.TheCallOnApplications(
                            operationNamed(applications.operation()),
                            writtenIn.apply(applications.call()),
                            grouped(applications.applications()));
            case CaseExpansion.KeptWays kept -> {
                Message by = kept.keptBy().isEmpty() ? new ReportMessage.Nothing()
                        : new ReportMessage.KeptBy(both(page, kept.keptBy().stream()
                                .map(writtenIn).distinct().toList()));
                yield kept.times() == 1
                        ? new ReportMessage.TheWaysElementsAreKeptOnce(by, grouped(kept.ways()))
                        : new ReportMessage.TheWaysElementsAreKept(by, grouped(kept.ways()),
                                grouped(kept.times()));
            }
        });
    }

    /** The definition a construct of the model was written in, and where in it, where this
     *  rendering can say. */
    private static Message writtenInSaid(ModelOccurrence construct, WhereAPartIs parts,
                                         Page page, SourceId declaredIn) {
        return new ReportMessage.Then(new ReportMessage.Verbatim(
                WrittenOwner.theBodyThatWrote(construct.origin().owner()).definition()),
                whereItIsWritten(construct).<Message>map(site ->
                        sentTo(site, parts, page.rendering(), declaredIn))
                        .orElse(new ReportMessage.Nothing()));
    }

    static void branch(ObjectNode into, BehaviorReport behavior, DocumentSources sources) {
        Adequacy.BranchEvidence branch = behavior.branch();
        if (branch == null) {
            return;
        }
        ObjectNode out = into.putObject("branch");
        measured(out, branch.measured(), (node, arms) -> {
            // One entry per arm the author wrote, and the numbers are not written beside them. A
            // count of arms and a count of covered arms are both a fold of this array, and written
            // out as well they would be two answers about one body — which is what a consumer had
            // before: two numbers, a list of the ones nothing reached that was absent for either of
            // two reasons, and a list of forks, out of which the state of any one arm had to be
            // reassembled.
            ArrayNode all = node.putArray("obligations");
            for (ArmObligation arm : arms.all()) {
                ObjectNode a = all.addObject();
                armId(a.putObject("obligationId"), arm.id(), sources);
                a.put("label", ArmVocabulary.label(arm.display()));
                a.put("kind", word(arm.display().name()));
                // What the arm is an outcome of. Two fields because the meaning is the pair: an
                // `else` an author wrote under an `if` and one written under a `guard` are the
                // same outcome of two constructs, and a consumer told only the outcome cannot
                // tell them apart.
                a.put("construct", word(arm.display().construct()));
                at(a, behavior.placeOf(arm.display()), sources);
                // Where the arm stands, once. What the rows came to and how far the reading got are
                // what the account read to decide it, and an arm's reading is one reading — so a
                // status and a hit beside this would be the same answer in a second encoding, with
                // nothing holding the two in step. That is what a consumer would reimplement, and
                // what this measure stopped doing internally.
                a.put("disposition", wire(arm.disposition()));
                switch (arm) {
                    // And what left it open, where something did. Provenance and not a second
                    // answer: an arm a row that did not come back may have gone through is
                    // undecided, and which reading stopped is what a reader acts on.
                    case ArmObligation.Counted it -> {
                        weakening(a, it.coverage().weakening());
                        if (it.coverage().made().orElse(null)
                                instanceof ArmCoverage.Hit(RowWitnesses by)) {
                            onlyWitnessedBy(a, by, behavior.rowPlace(), sources);
                        }
                    }
                    case ArmObligation.NotCounted it ->
                            a.put("notCountedBecause", wire(it.because()));
                }
            }
            // What the arms above are counted out of, where something has shown that set to be
            // short of an arm. A row through an arm this compiler had proven nothing reaches
            // leaves every arm standing where it stands and the denominator in doubt, so it is
            // said of the account and never of an entry.
            node.put("denominatorSettled", arms.census().settled());
        });
    }

    /**
     * The rules of one body's decision, and which of them a row was seen taking.
     *
     * <p>The account itself and not the findings about it. A finding names the rule it is about by
     * an identity, and a consumer acting on one looks the rule up here — published only as
     * findings, there would be nothing to look up, and a rule some row takes would be absent from
     * this document exactly as a rule this compiler never read is.
     *
     * <p>One entry per rule the body states, whatever the rows did. Which of them a row took is the
     * entry's own answer and is absent where the coverage has no value: a rule nothing was read
     * about is not a rule no row takes, and a consumer handed {@code false} for both could not tell
     * them apart.
     *
     * <p>How far the rules themselves were read is beside them, because it is about the list rather
     * than about any entry. A reading that stopped comes back with some of the body's ways, so the
     * entries here are of those and the ones it did not reach are in no document. How far one rule
     * was read is that entry's, for the same reason turned round.
     */
    static void decision(ObjectNode into, BehaviorReport behavior, DocumentSources sources) {
        DecisionEvidence decision = behavior.evidence().decision();
        if (decision == null) {
            return;
        }
        ObjectNode out = into.putObject("decision");
        measured(out.putObject("coverage"), decision.took());
        weakening(out, decision.derivation());
        ArrayNode all = out.putArray("obligations");
        Optional<DecisionEvidence.RowsPlaced> placed = decision.took().made();
        // One entry per rule, however many places state it: an obligation is published once.
        for (DecisionReading.Stated stated : decision.read().stated()) {
            ObjectNode one = all.addObject();
            ruleId(one.putObject("obligationId"), behavior.name(), stated.rule());
            placed.ifPresent(rows -> {
                one.put("taken", rows.rules().contains(stated.rule()));
                RowWitnesses by = rows.taken().get(stated.rule());
                if (by != null) {
                    onlyWitnessedBy(one, by, behavior.rowPlace(), sources);
                }
            });
            // What this rule's own derivation went without, on the rule. The coverage above says
            // the measure is short of some rule; which one is this entry's to say, and a consumer
            // handed only the measure's word could not tell a rule read short from its neighbours.
            weakening(one, decision.readShortOf(stated));
            // Whether a row is owed here at all, where something asked. Beside `taken` and not
            // folded into it: a rule no row took and nothing could show a row for is not a gap,
            // and a consumer reading `taken` alone would count it as one.
            SettledAcross settled = behavior.ruleSettlements().get(stated.rule());
            if (settled != null) {
                one.put("requirement", wire(settled.requirement()));
                // And which answer it was, rule by rule. The page counts the rules the model owes
                // no row under their reason rather than writing one line apiece, so a consumer that
                // could not tell two of them apart could not arrive at the page from this document
                // — and a projection nobody can take is the two surfaces agreeing by coincidence.
                //
                // Of every place that answers it, each once. This document names a rule and not
                // the places it is stated at, so what the places came to is said of the rule —
                // and the first place's alone would leave out what the others came to.
                List<String> because = becauseOf(settled);
                List<RuleSearch.Came> shortfalls = shortfallsOf(settled);
                if (!because.isEmpty()) {
                    ArrayNode words = one.putArray("because");
                    because.forEach(words::add);
                }
                // And what the composing managed, which is a different axis and gets a field of
                // its own. A row this compiler could not compose is its shortfall and says nothing
                // about whether the model owes one there, so a consumer reading `requirement` is
                // never handed a generator's failure as the answer to that question.
                if (!shortfalls.isEmpty()) {
                    synthesisShortfalls(one, shortfalls, sources, behavior.rulePlace());
                }
                // And the proofs a row took back that would have left the rule no row, which is
                // why it was asked at all. Named as the behavior's `reachProofsContradicted` names
                // them, which is where the proofs are, so a consumer joins the two and counts one
                // proof once however many rules rested on it.
                if (!settled.shownWrong().isEmpty()) {
                    ArrayNode proofs = one.putArray("reachProofsContradicted");
                    settled.shownWrong().forEach(place -> reachProof(proofs.addObject(), place));
                }
            }
        }
        // And the ways no input takes, apart from the rules: each stands for every rule past it,
        // none of which is an obligation above, and written as a rule's conditions are so that a
        // consumer tells which rules those are by the conditions they consult.
        List<DecisionReading.ImpossiblePath> impossible = decision.read().impossible();
        if (!impossible.isEmpty()) {
            ArrayNode ways = out.putArray("waysNoInputTakes");
            for (DecisionReading.ImpossiblePath each : impossible) {
                ObjectNode one = ways.addObject();
                ruleId(one.putObject("way"), behavior.name(), each.way().rule());
                one.put("because", switch (each.why()) {
                    case NoInputTakesIt.TheConditionsClash _ -> "the_conditions_on_the_way_clash";
                    case NoInputTakesIt.TheNumbersLeaveNone _ -> "the_numbers_on_the_way_leave_none";
                });
            }
        }
        // And the ways every run of which stops at a construction, apart from the ways no input
        // takes: inputs take them, and every run is refused where it builds a value. Each with
        // where the runs stop, written as every entry saying where runs stopped writes it.
        List<DecisionReading.EveryRunStops> stopping = decision.read().everyRunStops();
        if (!stopping.isEmpty()) {
            ArrayNode ways = out.putArray("waysEveryRunStops");
            for (DecisionReading.EveryRunStops each : stopping) {
                ObjectNode one = ways.addObject();
                ruleId(one.putObject("way"), behavior.name(), each.way().rule());
                runsStopped(one, behavior.wayStops().get(each.way()).stream()
                        .sorted(WhereARunStopped.IN_A_STEADY_ORDER).toList(), sources);
            }
        }
        // And the ways no input gets past where the proof stopped at a figure before it could say
        // whether any input takes them: either of the two above, and neither is said. Each with
        // the figure, and where every run along it would stop were some input to take it.
        List<DecisionReading.UndecidedAtAFigure> undecided = decision.read().undecided();
        if (!undecided.isEmpty()) {
            ArrayNode ways = out.putArray("waysUndecided");
            for (DecisionReading.UndecidedAtAFigure each : undecided) {
                ObjectNode one = ways.addObject();
                ruleId(one.putObject("way"), behavior.name(), each.way().rule());
                figuresMet(one, List.of(each.figure()));
                runsStopped(one, behavior.wayStops().get(each.way()).stream()
                        .sorted(WhereARunStopped.IN_A_STEADY_ORDER).toList(), sources);
            }
        }
        placed.ifPresent(rows -> statementsNoRowIsIn(out, rows));
    }

    /**
     * The statements of the decision that lack cases, which are what
     * `reachable_node_cases_unmeasured` and `keyed_overwrite_cases_unmeasured` stand for, in the
     * order the page numbers them. Absent where there are none.
     */
    private static void statementsNoRowIsIn(ObjectNode into, DecisionEvidence.RowsPlaced rows) {
        if (rows.lacking().isEmpty()) {
            return;
        }
        ArrayNode all = into.putArray("statementsNoRowIsIn");
        for (CasesTheRowsTook.StatementShort each : rows.lacking()) {
            ObjectNode one = all.addObject();
            one.put("statement", each.what());
            one.put("kind", word(each.kind()));
            one.put("notAskable", each.notAskable());
            if (!each.unseen().isEmpty()) {
                ArrayNode cases = one.putArray("cases");
                each.unseen().forEach(unseen -> cases.add(word(unseen.side())));
            }
        }
    }

    /**
     * The proofs of one body's reading of reach a row went against, the places they were about
     * first and the constructs lines are drawn at said to be arrived at by nothing after.
     *
     * <p>Beside the measures and in none of them. Which measure rested on which proof is that
     * measure's to say — the arm count of its denominator, a rule of what would have left it no row
     * — and a proof nothing rested on is this compiler having been wrong about the body all the
     * same. Absent where no row went against any.
     *
     * <p>And last the ways through the body's decision a row went down that the reading of its
     * rules proved no input takes, each as the conditions the way consulted. No rule past such a
     * way was read, so none rested on it, and the rule count is short of whatever lies past it.
     */
    static void reachProofsContradicted(ObjectNode into, String behavior,
                                        PathReachability.Answers.Contradictions shownWrong,
                                        Set<DecisionRule> waysGoneDown) {
        if (shownWrong.reachIsEmpty() && waysGoneDown.isEmpty()) {
            return;
        }
        ArrayNode all = into.putArray("reachProofsContradicted");
        shownWrong.places().forEach(place -> reachProof(all.addObject(), place));
        for (ConstructOccurrence construct : shownWrong.emptyArrivals()) {
            ObjectNode one = all.addObject();
            one.put("kind", word(ReachProofWord.ARRIVAL));
            constructId(one.putObject("construct"), construct);
        }
        for (DecisionRule each : waysGoneDown) {
            ObjectNode one = all.addObject();
            one.put("kind", word(ReachProofWord.WAY_NO_INPUT_TAKES));
            ruleId(one.putObject("way"), behavior, each);
        }
    }

    /**
     * The walks this compiler proved go over one element at most that a row then took a second
     * element of, each as the fold the author wrote, named the way a rewrite of it is.
     *
     * <p>Beside {@code reachProofsContradicted} and not among its entries: that list is of proofs
     * that nothing arrives somewhere, and this is a proof about how long a list is. Nothing about
     * the model is wrong then and the proof is, and the rewrites of the walk are asked as if it had
     * not been made. Absent where no row went against any.
     */
    static void walkProofsContradicted(ObjectNode into,
                                       PathReachability.Answers.Contradictions shownWrong) {
        if (shownWrong.walks().isEmpty()) {
            return;
        }
        ArrayNode all = into.putArray("walkProofsContradicted");
        for (SourceConstructOrigin walk : shownWrong.walks()) {
            WrittenOwner.Body body = WrittenOwner.theBodyThatWrote(walk.owner());
            ObjectNode one = all.addObject();
            one.put("module", body.module());
            one.put("definition", body.definition());
            one.put("construct", walk.ordinal());
            one.put("lowered", walk.lowered());
        }
    }

    /** The ways a row of {@code behavior} went down that its decision's reading proved no input
     *  takes, in the order the rows met them, or none where the rows were not placed. */
    private static Set<DecisionRule> waysGoneDown(BehaviorReport behavior) {
        DecisionEvidence decision = behavior.evidence().decision();
        return decision == null ? Set.of()
                : decision.took().made()
                        .map(placed -> placed.wentAgainst().keySet())
                        .orElse(Set.of());
    }

    /**
     * One place a proof that nothing arrives was about: the copy of the construct in the tree that
     * runs, and which arm or which way out of it.
     *
     * <p>The copy and not the construct as written, because that is what was proven: a helper's
     * fork is one construct and one copy per call, and what one call cannot reach another may.
     */
    private static void reachProof(ObjectNode into, ControlPlace place) {
        switch (place) {
            case ControlPlace.Arm arm -> {
                into.put("kind", word(ReachProofWord.ARM));
                constructId(into.putObject("construct"), arm.arm().fork());
                into.put("part", arm.arm().part());
            }
            case ControlPlace.Outcome outcome -> {
                into.put("kind", word(ReachProofWord.COMPARISON_OUTCOME));
                constructId(into.putObject("construct"), outcome.occurrence());
                into.put("held", outcome.held());
            }
        }
    }

    /** What the rows showed of one behavior's reading of reach, which is nothing where the
     *  reading was not made. */
    private static PathReachability.Answers.Contradictions reachShownWrong(
            Map<String, PathReachability.Answers.AsRun> arrived, String behavior) {
        PathReachability.Answers.AsRun run = arrived == null ? null : arrived.get(behavior);
        return run == null ? PathReachability.Answers.Contradictions.NONE : run.contradicted();
    }

    /**
     * The combinations of one body's decisions, and which of them a row was seen making.
     *
     * <p>The account itself and not the findings about it, for the reason the rules above are
     * published: a finding names the combination it is about by an identity, and a consumer acting
     * on one looks it up here.
     *
     * <p>An entry for each combination a row was seen making, with the rows, and none where nothing
     * was read: a combination nothing was read about is not one no row makes, and listing the body's
     * combinations there would write one for each choice of each group, as many as the factors
     * multiplied out. What the body has is its groups, written below whatever was read, and the
     * combinations no row makes are the sets of choices of those groups that the reading left
     * missing.
     *
     * <p>The groups the measure would not walk are counted beside the entries rather than left out
     * of the number. What they hold is combinations nobody counted, and an account whose total said
     * only what it walked would call a behavior measured in full over the part of it that fitted.
     */
    static void interaction(ObjectNode into, BehaviorReport behavior, DocumentSources sources) {
        if (!(behavior.evidence().combinations()
                instanceof CombinationCriterion.Interactions(var meetings))) {
            return;
        }
        ObjectNode out = into.putObject("interaction");
        measured(out.putObject("coverage"), meetings.made());
        out.put("groupsNotMeasured", meetings.asked().notMeasured().size());
        if (!meetings.asked().notJoined().isEmpty()) {
            ArrayNode unjoined = out.putArray("meetingsNotJoined");
            for (UnjoinedMeeting each : meetings.asked().notJoined()) {
                ObjectNode one = unjoined.addObject();
                one.put("why", word(each.why()));
                PublishedAt.of(each.at()).ifPresent(place -> at(one, place, sources));
            }
        }
        ArrayNode all = out.putArray("obligations");
        Optional<InteractionEvidence.RowsMeeting> met = meetings.made().made();
        if (met.isPresent()) {
            for (ObligationIdentity.OfACombinationOfDecisions each
                    : meetings.asked().ways().keySet()) {
                if (!met.get().met().contains(each)) {
                    continue;
                }
                ObjectNode one = all.addObject();
                combinationId(one.putObject("obligationId"), each.behavior(), each.settled());
                one.put("made", true);
                RowWitnesses by = met.get().made().get(each);
                if (by != null) {
                    onlyWitnessedBy(one, by, behavior.rowPlace(), sources);
                }
            }
        }
        groups(out, behavior, meetings);
    }

    /**
     * The rewrites of this behavior's body, and whether a row tells each from the body as written.
     *
     * <p>One entry per rewrite, whatever the rows came to, so that a {@code rewrite_unnoticed}
     * finding has the entry it names to join to. What each came to is the entry's own word; a
     * rewrite left open says why beside it, since that is what a reader acts on and the measure's
     * weakening says only that one was.
     */
    static void replacement(ObjectNode into, BehaviorReport behavior, DocumentSources sources) {
        ReplacementEvidence replacement = behavior.evidence().replacement();
        if (replacement == null) {
            return;
        }
        ObjectNode out = into.putObject("replacement");
        measured(out, replacement.measured(), (node, summary) -> {
            ArrayNode all = node.putArray("obligations");
            for (ReplacementEvidence.Rewrite each : summary.rewrites()) {
                ObjectNode one = all.addObject();
                obligationId(one.putObject("obligationId"),
                        new ObligationIdentity.OfAReplacement(behavior.name(), each.replacement()),
                        sources);
                switch (each.outcome()) {
                    case ReplacementEvidence.Noticed _ -> one.put("disposition", "noticed");
                    case ReplacementEvidence.Unnoticed _ -> one.put("disposition", "unnoticed");
                    // Every way it was left open, in the order the vocabulary declares them.
                    case ReplacementEvidence.Undecided(var why) -> {
                        one.put("disposition", "undecided");
                        ArrayNode because = one.putArray("undecidedBecause");
                        why.reasons().written().forEach(way -> because.add(word(way.name())));
                    }
                }
            }
        });
    }

    /**
     * How every place that answers a rule came to its answer, each word once, in the order the
     * places answer it — the requirement's own first. Nothing for a rule something stood in, whose
     * answer is the row.
     */
    static List<String> becauseOf(SettledAcross rule) {
        List<String> out = new ArrayList<>();
        for (SettledAt place : rule.places()) {
            String word = because(place.settlement().requirement());
            if (word != null && !out.contains(word)) {
                out.add(word);
            }
        }
        return out;
    }

    /**
     * What the composings at every place of a rule came back with where they had nothing to try,
     * place after place. Joined as the document shows them where they are written
     * ({@link #synthesisShortfalls}), which tells no place from another.
     */
    static List<RuleSearch.Came> shortfallsOf(SettledAcross rule) {
        List<RuleSearch.Came> out = new ArrayList<>();
        rule.places().forEach(place -> out.addAll(place.settlement().synthesisShortfalls()));
        return out;
    }

    /**
     * What the composings for a rule came back with where none had a candidate to try, one entry
     * for each thing the document shows of a word ({@link #shownInTheDocument}).
     *
     * <p>Each word with what its searches met of this compiler's, in the document's own words: a
     * figure that stopped one, a figure that cut short the plan one ran over, a population one
     * writes some of, and a number one could not hold. A word alone sends a consumer to rewrite a
     * rule where a figure was the whole of it.
     *
     * <p>Two words the document shows alike are one entry holding what both met. The document
     * says neither the sentence beside a word nor what it is about, so written as two, a consumer
     * reads one entry twice and cannot say what makes them two.
     *
     * <p>And why the offer each was refusing was not everything the rules leave, where anything
     * made it short. Beside the word and not spelled into it: the word is what the search came to
     * and this is what it was given to try, and a consumer told the first alone counts a rule this
     * compiler never read as a rule the values were refused by. On the entry and not beside the
     * list, because it is that word's offer it is about.
     *
     * <p>Every array absent where it would be empty, so an entry with no {@code figures} is one
     * that met no figure rather than one nobody asked.
     */
    private static void synthesisShortfalls(ObjectNode into, List<RuleSearch.Came> came,
                                            DocumentSources sources,
                                            PublishedRuleHandle.WhereARuleIs places) {
        ArrayNode all = into.putArray("synthesisShortfalls");
        for (RuleSearch.Came each
                : RuleSearch.Came.joinedAsShown(came, AdequacyReport::shownInTheDocument)) {
            ObjectNode one = all.addObject();
            one.put("reason", word(each.why().reason()));
            if (!each.figures().isEmpty()) {
                ArrayNode figures = one.putArray("figures");
                each.figures().written().forEach(figure -> figures.add(word(figure)));
            }
            if (!each.planCut().isEmpty()) {
                ArrayNode planCut = one.putArray("planCut");
                each.planCut().written().forEach(figure -> planCut.add(word(figure)));
            }
            if (!each.populations().isEmpty()) {
                ArrayNode populations = one.putArray("populations");
                each.populations().written()
                        .forEach(population -> populations.add(word(population)));
            }
            if (!each.unheld().isEmpty()) {
                ArrayNode unheld = one.putArray("unheld");
                for (CompositionCapacity number : each.unheld().written()) {
                    ObjectNode said = unheld.addObject();
                    said.put("where", word(number.where()));
                    said.put("why", word(number.why()));
                }
            }
            causes(one, each.why(), sources, places);
            runsStopped(one, each.why().beside().stopped(), sources);
        }
    }

    /**
     * What gave the offer no value, one entry per thing that gave none.
     *
     * <p>The structure and not the sentence. What a reader of the page is shown is words, and a
     * document carrying those words would be a contract on how this compiler phrases them — so what
     * is written here is what the shortfall is attributed to, the rule where the attribution is one,
     * and what stopped it, each in a vocabulary of the document's own.
     *
     * <p>What stopped it under one of two keys, because the two are not one vocabulary. A reading
     * that stopped is said in the words this document already writes for a reading that stopped, so
     * a rule reported unread here and the same rule reported unread under the position are one
     * piece of news. A limit is no reading at all.
     *
     * <p>Nothing where the offer was everything the rules leave, which is most searches. An empty
     * array would be a consumer asked to tell "nothing was short" from "nobody looked", and the
     * absence says the first because the word beside it says a search ran.
     */
    private static void causes(ObjectNode into, Generator.UnresolvedCombination why,
                               DocumentSources sources,
                               PublishedRuleHandle.WhereARuleIs places) {
        if (why.beside().shortOf().isEmpty()) {
            return;
        }
        DocumentArray causes = DocumentPart.SYNTHESIS_SHORTFALL_CAUSES.putArray(into);
        for (Map.Entry<TermPath, StringOfferShortfall> at : why.beside().shortOf().entrySet()) {
            for (StringOfferShortfall.NotOffered each : at.getValue().these()) {
                DocumentItem row = causes.addObject();
                ObjectNode said = row.node();
                said.put("position", at.getKey().toString());
                said.put("attribution", word(ReportedShortfall.attribution(each.of())));
                // And which rule, where the attribution is one. The pair is the one the rest of
                // this document writes: `rule` is the handle an author acts on and `ruleId` is what
                // tells one rule from another, and the two are not in step wherever a rule has no
                // name of its own.
                if (each.of() instanceof StringOfferShortfall.Subject.ARule it) {
                    RuleHandleSurface.SYNTHESIS_SHORTFALL_RULE.put(row,
                            PublishedRuleHandle.of(new RuleCitation.Named(it.part().rule()),
                                    places),
                            sources.rendering(), null);
                    ruleId(said.putObject("ruleId"), it.part().rule());
                }
                switch (each.why()) {
                    case StringOfferShortfall.Why.NotRead it ->
                            said.put("unread", word(ReportedReason.of(it.why())));
                    case StringOfferShortfall.Why.TooCostly it ->
                            said.put("limit", word(ReportedShortfall.limit(it)));
                    case StringOfferShortfall.Why.PatternTooCostly it ->
                            said.put("limit", word(ReportedShortfall.limit(it)));
                }
            }
        }
    }

    /**
     * Where the runs of rows stopped, one entry per place, in the document's own words: which of
     * the language's ends it was, the rule that refused the run where one did, the place of the
     * construction where it was one, and what the runtime said where nothing names a rule.
     *
     * <p>One writer for every entry that says where runs stopped — the rows a search composed and
     * the rows a search for a witness tried — so a place reads alike wherever a consumer meets
     * it.
     * Nothing where no run stopped, so the absence says no run stopped at any of them.
     */
    private static void runsStopped(ObjectNode into, List<WhereARunStopped> stops,
                                    DocumentSources sources) {
        if (stops.isEmpty()) {
            return;
        }
        DocumentArray out = DocumentPart.RUNS_STOPPED.putArray(into);
        for (WhereARunStopped each : stops) {
            DocumentItem row = out.addObject();
            ObjectNode said = row.node();
            said.put("at", word(each.stop().kind()));
            Optional<PublishedRuleHandle> refusing = GeneratedRows.ruleRefusing(each.stop());
            if (refusing.isPresent()) {
                RuleHandleSurface.RUN_STOPPED_RULE.put(row, refusing.get(),
                        sources.rendering(), null);
            }
            // Where it stopped and where the rule that refused it is declared, as modules: a
            // handle names a type or a behavior and not the module declaring it, and a body run
            // in one module can stop at a construction written in another. A construction or an
            // unreachable the run said no place for is written with none.
            switch (each.stop()) {
                case RunStop.AtAConstruction it -> {
                    it.site().ifPresent(site -> said.put("module", site.module()));
                    said.put("declaredIn", it.clauseModule());
                    it.site().ifPresent(site -> sitsAt(said, each, site, sources));
                }
                case RunStop.AtAnEnsures it -> {
                    said.put("module", it.module());
                    said.put("declaredIn", it.module());
                }
                // An unreachable names no rule, so it has nothing declared.
                case RunStop.AtAnUnreachable it -> {
                    it.site().ifPresent(site -> said.put("module", site.module()));
                    said.put("said", it.said());
                    it.site().ifPresent(site -> sitsAt(said, each, site, sources));
                }
                case RunStop.AtAnEnd it -> said.put("said", it.said());
            }
        }
    }

    /** Where a place a run stopped at sits in the text of its module: the source declaring that
     *  module where this compilation holds one, and the line and column. */
    private static void sitsAt(ObjectNode said, WhereARunStopped where, RunStop.Site site,
                               DocumentSources sources) {
        if (where.source().isPresent()) {
            said.put("sourceId", sources.written(where.source().get()));
        }
        said.put("line", site.line());
        said.put("column", site.column());
    }

    /** How this document says what a search settled about one rule. */
    private static String wire(RuleRequirement settled) {
        return switch (settled) {
            case RuleRequirement.Excluded _ -> "excluded";
            case RuleRequirement.Required _ -> "required";
            case RuleRequirement.Unsettled _ -> "unsettled";
        };
    }

    /**
     * Which answer about the requirement this was, or null where the answer has no reason beside it.
     *
     * <p>One word per way a rule comes to be owed no row or left unsettled, and every one of them
     * about the inquiry or about the model. What the composing fell short on is not here: it is a
     * different question and has a field of its own, and a word from its vocabulary written into
     * this one would be the answer to "is a row owed" carrying the answer to "could one be built".
     *
     * <p>A rule owed a row has none. What settles it is the row that was seen standing in, and
     * there is nothing beside the word for that.
     */
    private static String because(RuleRequirement settled) {
        return switch (settled) {
            case RuleRequirement.Required _ -> null;
            case RuleRequirement.Excluded.OnePositionCannotBeBoth _ ->
                    "the_way_needs_one_position_to_be_two";
            case RuleRequirement.Excluded.AnArmNothingReaches _ -> "an_arm_nothing_reaches";
            case RuleRequirement.Excluded.AComparisonOutcomeNothingReaches _ ->
                    "a_comparison_outcome_nothing_reaches";
            case RuleRequirement.Excluded.AConditionNeverComesOutThatWay _ ->
                    "a_condition_never_comes_out_that_way";
            // The document's word is the model's: that no value takes the way, whichever reading
            // showed it. The two stay apart inside, where the one is a search's answer.
            case RuleRequirement.Excluded.NoValueCanTakeIt _,
                 RuleRequirement.Excluded.TheNumbersOfTheWayLeaveNone _ ->
                    "no_value_can_take_it";
            case RuleRequirement.Unsettled.AComposedRowWentElsewhere _ ->
                    "a_composed_row_went_elsewhere";
            case RuleRequirement.Unsettled.AComposedRowWasShortOfTheWay _ ->
                    "a_composed_row_was_short_of_the_way";
            case RuleRequirement.Unsettled.CouldNotTellWhereTheRowWent _ ->
                    "the_rule_the_row_took_could_not_be_told";
            case RuleRequirement.Unsettled.NothingWatchedTheRow _ -> "nothing_watched_the_row";
            case RuleRequirement.Unsettled.NothingWasComposedToTry _ ->
                    "nothing_was_composed_to_try";
        };
    }

    /**
     * Which of a module's writings wrote a block, said as this document says such things.
     *
     * <p>Beside the number, which is counted within it: two writings' first blocks are one rule
     * without this. The word differs with what wrote it, as it does wherever this document names a
     * rule — and the two a module may write more than one of for a behavior say which source as
     * well, an attached file's rows being counted apart from the model file's.
     */
    private static void writtenBy(ObjectNode into, WrittenOwner owner, DocumentSources sources) {
        switch (owner) {
            case WrittenOwner.Declaration it -> {
                into.put("kind", "declaration");
                into.put("declaredOn", it.declaration().name());
            }
            case WrittenOwner.Stated it -> {
                into.put("kind", "stated");
                into.put("behavior", it.behavior());
            }
            case WrittenOwner.Body it -> {
                into.put("kind", "body");
                into.put("definition", it.definition());
            }
            case WrittenOwner.Examples it -> {
                into.put("kind", "example_rows");
                into.put("behavior", it.behavior());
                into.put("sourceId", sourceOf(it.text(), sources));
            }
            case WrittenOwner.Fake it -> {
                into.put("kind", "stand_in");
                into.put("behavior", it.target());
                into.put("sourceId", sourceOf(it.text(), sources));
            }
        }
    }

    /**
     * The source a text is, as this document names one.
     *
     * <p>Raises for a text this compile has no source for. What is published here is a rule of a
     * module this compile read, and a document about this compile names the sources it read; a text
     * it cannot show is one a reader could not be sent to, and answering with nothing would put two
     * sources' rows for one behavior under one identity.
     */
    private static String sourceOf(QuotedFrom text, DocumentSources sources) {
        if (text instanceof QuotedFrom.ASourceThisCompileHolds(SourceId source)) {
            return sources.written(source);
        }
        throw new IllegalStateException("a rule written in rows this compile has no source for is"
                + " being published: " + text);
    }

    /**
     * What tells one arm of a behavior from every other, which is not what a reader is shown.
     *
     * <p>A key within this document: a consumer joins the entries of one behavior's {@code branch}
     * against another run of the same source on it. What a reader is shown is {@code label} and
     * {@code at}, and neither is an identity — a body spliced in from out of sight has its copies at
     * as many places as there are call sites, and two arms of two forks are both spelled
     * {@code else}.
     *
     * <p>Which rule a fork decides by is part of it. A fork whose declaration decides is one arm
     * however many bodies it was spliced into; one whose caller decides is one per rule a caller
     * handed in, and two of those are the same construct at the same place.
     */
    private static void armId(ObjectNode into, CoverageSites.Obligation arm,
                              DocumentSources sources) {
        into.put("module", arm.writtenIn().module());
        into.put("definition", arm.writtenIn().definition());
        into.put("construct", arm.origin().ordinal());
        into.put("lowered", arm.origin().lowered());
        into.put("part", arm.part());
        into.put("decidedBy", wire(arm.decided()));
        if (arm.decided() instanceof DecidedBy.BySupplied supplied) {
            ArrayNode rules = into.putArray("rules");
            for (SuppliedRules.RuleIdentity rule : supplied.rules()) {
                ObjectNode one = rules.addObject();
                switch (rule) {
                    case SuppliedRules.RuleIdentity.Named it ->
                            one.put("declaration", it.declaration().toString());
                    case SuppliedRules.RuleIdentity.Written it -> {
                        one.put("module", it.rule().module());
                        writtenBy(one.putObject("writtenBy"), it.writtenBy(), sources);
                        one.put("block", it.rule().ordinal());
                    }
                }
            }
        }
    }

    /**
     * Everything the measures found about one behavior, and what a build does about each of it.
     *
     * <p>One array and not a field on each measure. Of the kinds a build refuses over, one was
     * already written here under a name of its own and the other three were left to be worked out
     * from the arrays — a case out of {@code declared} and not out of {@code specified}, a boundary
     * whose {@code hit} is false — so a consumer wanting the ones a build refuses over had to
     * reimplement the classification the compiler had already made. Marking each of those in its own
     * place would be the same field written in five, and a sixth kind would have been written the way
     * the five were.
     *
     * <p>Nothing here is a second reading of what is above it. {@code branch.obligations} and
     * {@code boundaries} keep saying what they say, in their own words and about their own measure;
     * this says which findings there are and what a build does about each, which is neither
     * measure's question and was nobody's.
     *
     * <p>A place is written where the finding has one of its own, which is the arms and nothing else.
     * The rest are cited at the behavior's own declaration, so writing it would repeat one coordinate
     * under every finding of a behavior the entry already names — and where the finding is about a
     * line or a class, that coordinate is not where the reader would go.
     */
    private void findings(ObjectNode behavior, BehaviorReport of, DocumentSources sources) {
        findingsAndPatterns(DocumentPart.FINDINGS.putArray(behavior), of.reported(),
                of.unobserved(), sources, of.rulePlace());
    }

    /**
     * What a set of obligations comes to, written the one way wherever they are published.
     *
     * <p>One writer, because a behavior's account and the declarations' are two projections of one
     * relation and a consumer joins a finding to either by the same key. Written twice, the section
     * edited last would carry a field the other did not, and a reader would have to know which
     * account it was looking at to know what to expect.
     *
     * @param axes what each point's line is on in the words a declaration wrote, for the account
     *             that has such words. Null for a body's own lines, which have none: a reading
     *             names the position it met the line at and no reading can stand for the rest
     * @param parts where this document shows the calls whose applications a reading was read on,
     *             for the account that was assembled with them: a behavior's. Nothing for the
     *             declarations', whose calls are named without a place
     */
    private void obligations(DocumentArray out, List<BorderObligationPointAssessment> account,
                             Map<BorderObligationPoint, String> axes,
                             DocumentSources sources,
                             PublishedRuleHandle.WhereARuleIs places, WhereARowIs rowsAt,
                             Optional<WhereAPartIs> parts) {
        for (BorderObligationPointAssessment point : account) {
            DocumentItem owed = out.addObject();
            ObjectNode o = owed.node();
            // The identity first, because it is what a finding joins on. The words below are what
            // a person reads, and two obligations can share every one of them.
            obligationId(o.putObject("obligationId"), point.point());
            o.put("point", word(point.role()));
            RuleHandleSurface.OBLIGATION_RULE.put(
                    owed, point.handle(places), sources.rendering(), null);
            ruleId(o.putObject("ruleId"), point.id().provenance());
            o.put("relation", point.operator());
            // What the line is on, where the author wrote a word for it. A body's line has none,
            // and the readings below say what each position it was met at has to hold.
            String axis = axes == null ? null : axes.get(point.point());
            // Both or neither, which the schema holds them to. A line between two positions writes
            // its level as a distance from the other one — a reading's name for it and not the
            // declaration's — so there is nothing here in the author's words to put, and a document
            // carrying the rule's own name under `axis` would be answering with the wrong thing
            // (issue #1251).
            String against = axis == null ? null : point.against(axis);
            if (axis != null && against != null) {
                o.put("axis", axis);
                o.put("against", against);
            }
            owedIn(o, point.owed(), rowsAt, sources);
            // The readings, each as the position it met the line at and what a row there has to
            // do in that position's terms. In the order the sentences sort and never the walk's;
            // the order is not a contract, and a consumer reads these as a bag: two entries that
            // print alike are two readings, so they may be counted and may not be merged.
            ArrayNode readings = o.putArray("readings");
            List<ApplicationsReadOn> readOn = new ArrayList<>();
            for (BorderObligationPointAssessment.Reading read : point.readingsInSteadyOrder()) {
                BorderAssessment at = point.met().get(read);
                readOn.add(at.readOn());
                ObjectNode r = readings.addObject();
                r.put("behavior", read.behavior());
                r.put("axis", at.axis());
                r.put("relation", at.border().operator(point.askedAt(at)));
                r.put("against", at.border().against(point.askedAt(at)));
                // And the cases the line decides in, which the values alone do not say: two
                // readings of one comparison can be two lines, each in a case of its own.
                String where = at.decidesWhere();
                if (where != null) {
                    r.put("where", where);
                }
                measured(r, point.owedAt(at).coverage(), (node, coverage) ->
                        node.put("hit", ItemAssessment.Coverage.hit(coverage)));
                // And the applications of closures it was read on, where some call a source wrote
                // made them. Left out where none did: a reading read once was read on nothing an
                // author is named.
                if (!at.readOn().isEmpty()) {
                    ArrayNode applications = r.putArray("applications");
                    for (AnApplicationOfAClosure one : at.readOn().each()) {
                        ArrayNode by = applications.addObject().putArray("madeBy");
                        for (AnApplicationOfAClosure.Made made : one.by()) {
                            ObjectNode step = by.addObject();
                            calledAt(step, made.call(), made.construct(), parts, sources);
                            step.put("application", made.ordinal());
                        }
                    }
                }
            }
            // And, of each call whose applications made some of the readings, how many of its
            // applications did and how many readings they made: two counts, and neither a bound
            // on the other.
            List<ApplicationsReadOn.OfACall> byCall = ApplicationsReadOn.byCall(readOn);
            if (!byCall.isEmpty()) {
                ArrayNode calls = o.putArray("readingsByCall");
                for (ApplicationsReadOn.OfACall each : byCall) {
                    ObjectNode one = calls.addObject();
                    calledAt(one, each.call(), each.construct(), parts, sources);
                    one.put("applications", each.applications());
                    one.put("readings", each.readings());
                }
            }
        }
    }

    /**
     * A call of the model applying a closure, as the construct of the model it is
     * ({@code construct}, which was decided where the application was told) and where its author
     * wrote it, where this document can say: the operation by the name the library publishes it
     * under.
     */
    private static void calledAt(ObjectNode into, ACallOfAnOperation call,
                                 ModelOccurrence construct, Optional<WhereAPartIs> parts,
                                 DocumentSources sources) {
        into.put("operation", operationNamed(call.operation()));
        copyId(into.putObject("call"), construct);
        parts.ifPresent(where -> writtenAt(into, construct, where, sources));
    }

    /**
     * What each declaration of the module is owed and is short of, under the declaration.
     *
     * <p>The grouping a human report prints, published. A finding carries which declaration it is
     * about, so that half is a rendering of the finding and not a second answer: read off the
     * entries alone, the subject a finding writes is what the line asks of a row, and the
     * declaration it belongs to would be gone.
     */
    private void declarations(ArrayNode out, List<ReportedFinding> written,
                              List<Adequacy.DeclaredDebt> owed, List<Adequacy.DeclaredLine> lines,
                              List<Adequacy.DeclaredExclusion> excluded, DocumentSources sources,
                              PublishedRuleHandle.WhereARuleIs places, WhereARowIs rowsAt) {
        // What the declarations are owed, under the declaration each is owed to, and not only what
        // they are short of. A line a row already stands at has no finding, so a section written
        // from the findings alone publishes the gaps and nothing else — a reader could not tell a
        // module whose declarations owe nothing from one whose every line is answered, and a
        // finding's `obligationId` had nothing in the document to join to. The behavior blocks are
        // written from their account for the same reason; this is the declarations' side of it.
        // Keyed on who owes it, which is a list of declarations and not a word. A line two of the
        // module's declarations took an end in together is owed to both — `Cap or Held` is how a
        // report says that pair and not the name of a declaration — so a section keyed on the
        // words would put one entry under a name nothing declares, and two pairs a report happens
        // to write alike under one. The words are the last thing written and nothing is grouped by
        // them.
        Map<List<TypeSymbol.AtModule>, Entry> byOwners = new LinkedHashMap<>();
        for (Adequacy.DeclaredDebt each : owed) {
            byOwners.computeIfAbsent(each.subject().declarations(), _ -> new Entry())
                    .owed.add(each);
        }
        for (ReportedFinding each : written) {
            List<TypeSymbol.AtModule> owners =
                    each.finding().subject() instanceof FindingSubject.OfADeclaration it
                            ? it.declarations() : List.of();
            byOwners.computeIfAbsent(owners, _ -> new Entry()).found.add(each);
        }
        // Every line the declarations drew, under the declarations that wrote it: the catalogue the
        // human block's `borders` counts, whatever became of its points.
        for (Adequacy.DeclaredLine each : lines) {
            byOwners.computeIfAbsent(each.owners().stream()
                            .map(Adequacy.DeclaredDebt.Owner::declaration).toList(),
                    _ -> new Entry()).lines.add(each);
        }
        // And every point no row is owed at that is theirs, under whose fact it is — which, as for
        // a debt, can be a pair of declarations where a second one settled it as well.
        for (Adequacy.DeclaredExclusion each : excluded) {
            byOwners.computeIfAbsent(each.owners().stream()
                            .map(Adequacy.DeclaredDebt.Owner::declaration).toList(),
                    _ -> new Entry()).excluded.add(each);
        }
        byOwners.forEach((owners, entry) -> {
            ObjectNode one = out.addObject();
            ArrayNode declared = one.putArray("owners");
            owners.forEach(each -> typeId(declared.addObject(), each));
            one.put("name", entry.named(owners));
            obligations(DocumentPart.OBLIGATIONS.putArray(one),
                    entry.owed.stream().map(Adequacy.DeclaredDebt::debt).toList(),
                    entry.owed.stream().collect(Collectors.toMap(
                            each -> each.debt().point(), Adequacy.DeclaredDebt::axis, (a, _) -> a)),
                    sources, places, rowsAt, Optional.empty());
            findings(DocumentPart.FINDINGS.putArray(one), entry.found, sources, places);
            lines(one.putArray("lines"), entry.lines);
            excluded(one.putArray("excluded"), entry.excluded);
        });
    }

    /**
     * The lines the declarations drew, each once however many positions read it, and the roles each
     * has no point in.
     *
     * <p>Identified by the line and its level, which is what an obligation's id names a line by.
     * What a row is owed at on one is under {@code obligations}, and what no row is owed at is under
     * {@code excluded}, each filed by whose the point is; this is the line itself.
     */
    private static void lines(ArrayNode out, List<Adequacy.DeclaredLine> lines) {
        for (Adequacy.DeclaredLine line : lines) {
            ObjectNode one = out.addObject();
            ObjectNode id = one.putObject("lineId");
            authoredLineId(id.putObject("line"), line.line().line());
            level(id.putObject("level"), line.level());
            ruleId(one.putObject("ruleId"), line.line().provenance());
            one.put("label", line.said());
            ArrayNode none = one.putArray("noPoint");
            line.noPoint().forEach((role, answer) -> {
                ObjectNode each = none.addObject();
                each.put("point", word(role));
                each.put("why", word(answer.why()));
            });
        }
    }

    /**
     * The points no row is owed at that are these declarations' fact, each once however many
     * positions read it.
     *
     * <p>Identified the way the model tells them apart: the line, its level and where on the
     * quantity the point is, and where else it was settled ({@code stops}, written as an
     * obligation's {@code stops} is). The same point of the same line is two entries where it was
     * settled in two places, and filed under whose fact each is, which can be a pair of
     * declarations as a debt's can. Not among the obligations: none of these is a row anybody is
     * short of.
     */
    private static void excluded(ArrayNode out, List<Adequacy.DeclaredExclusion> excluded) {
        for (Adequacy.DeclaredExclusion each : excluded) {
            ObjectNode one = out.addObject();
            ObjectNode id = one.putObject("pointId");
            authoredLineId(id.putObject("line"), each.point().line().line());
            level(id.putObject("level"), each.level());
            location(id.putObject("location"), each.point().point());
            ArrayNode stops = id.putArray("stops");
            each.point().stops().forEach(end -> farEnd(stops.addObject(), end));
            one.put("point", word(each.role()));
            ruleId(one.putObject("ruleId"), each.point().line().provenance());
            one.put("label", each.said());
            one.put("notOwed", word(each.point().reason()));
        }
    }

    /** What one set of owners owes and is short of, gathered before anything is written. */
    private static final class Entry {
        private final List<Adequacy.DeclaredDebt> owed = new ArrayList<>();
        private final List<ReportedFinding> found = new ArrayList<>();
        private final List<Adequacy.DeclaredLine> lines = new ArrayList<>();
        private final List<Adequacy.DeclaredExclusion> excluded = new ArrayList<>();

        /**
         * What a report calls this set, taken from whoever already says it.
         *
         * <p>A presentation of the owners and never the key they were gathered by: two sets a
         * report writes alike are two sets, and the words are what a reader sees rather than what
         * tells them apart.
         */
        String named(List<TypeSymbol.AtModule> owners) {
            if (!owed.isEmpty()) {
                return owed.getFirst().subject().named();
            }
            return found.isEmpty()
                    ? Page.inTheDocument(AuthoredLine.named(owners))
                    : found.getFirst().finding().named();
        }
    }

    /**
     * The same entries, wherever they are published.
     *
     * <p>One writer, because a finding about a declaration is published in the same fields as one
     * about a behavior — what it is about is the subject's answer and not a second shape of entry.
     * Written twice, a consumer joining on the fields would find them agreeing until one of the two
     * was edited.
     */
    private void findings(DocumentArray out, List<ReportedFinding> written,
                          DocumentSources sources,
                          PublishedRuleHandle.WhereARuleIs places) {
        findingsAndPatterns(out, written, List.of(), sources, places);
    }

    /**
     * The same entries, with the combinations no row makes written as the sets of choices they are
     * said as: an entry for each, where the first finding of a combination stood.
     *
     * <p>An entry about a set names its group and what it takes at each factor, which is how the
     * group of the account is joined to, and says how many choices it holds. A finding about one
     * combination is a finding about an obligation and an entry about a set is not, so the one is
     * joined to by the obligation's identity and the other is not given one.
     */
    private void findingsAndPatterns(DocumentArray out, List<ReportedFinding> written,
                                     List<UnobservedGroup> groups, DocumentSources sources,
                                     PublishedRuleHandle.WhereARuleIs places) {
        boolean patternsWritten = false;
        for (ReportedFinding reported : written) {
            if (reported.finding().about() instanceof About.ACombinationNoRowMakes) {
                if (!patternsWritten) {
                    patternsWritten = true;
                    for (UnobservedGroup group : groups) {
                        for (UnobservedChoices each : group.choices()) {
                            finding(out, each.finding(), group, each, sources, places);
                        }
                    }
                }
                continue;
            }
            finding(out, reported, null, null, sources, places);
        }
    }

    /** Each of {@code asks} into {@code into}: the type made, where it is written and what it
     *  asks. */
    private static void constructionsWritten(ArrayNode into, List<WhatAConstructionAsks> asks,
                                             DocumentSources sources) {
        for (WhatAConstructionAsks each : asks) {
            ObjectNode one = into.addObject();
            one.put("construction", each.construction().qualified());
            PublishedAt.of(Citation.of(each.at())).ifPresent(place -> at(one, place, sources));
            askedWritten(one.putObject("asked"), each.asks());
        }
    }

    /** A place a run may stop at, as a document writes it: what it is, where it is written, and
     *  of a call, the behavior and what it is told of its body. */
    private static void placeWritten(ObjectNode into, StopOrigin place, DocumentSources sources) {
        switch (place) {
            case StopOrigin.AConstruction(var _, var type) -> {
                into.put("kind", "construction");
                into.put("construction", type.qualified());
            }
            case StopOrigin.ACall(var _, var behavior, var passage) -> {
                into.put("kind", "call");
                into.put("module", behavior.module());
                into.put("behavior", behavior.name());
                passageWritten(into.putObject("passage"), passage, sources);
            }
            case StopOrigin.SomethingWorkedOut _ -> into.put("kind", "worked_out");
        }
        PublishedAt.of(Citation.of(place.at())).ifPresent(at -> at(into, at, sources));
    }

    /** What a behavior called is told of its body, as a document writes it: down every call to
     *  where the proof that a run gets past gave out. */
    private static void passageWritten(ObjectNode into, CallPassage passage,
                                       DocumentSources sources) {
        switch (passage) {
            case CallPassage.Past _ -> into.put("reason", "gotten_past");
            case CallPassage.Open(var why) -> {
                switch (why) {
                    case CallPassage.WhyOpen.NoBody _ -> into.put("reason", "no_body");
                    case CallPassage.WhyOpen.NotRead _ -> into.put("reason", "not_read");
                    case CallPassage.WhyOpen.MayStopAt(var place) -> {
                        into.put("reason", "may_stop");
                        placeWritten(into.putObject("place"), place, sources);
                    }
                }
            }
        }
    }

    /** Each of {@code notShown} into {@code into}: the type made, where it is written, what it
     *  asks where that is read, and why neither is shown. */
    private static void constructionsNotShownWritten(ArrayNode into,
                                                     List<AConstructionStopNotShown> notShown,
                                                     DocumentSources sources) {
        for (AConstructionStopNotShown each : notShown) {
            ObjectNode one = into.addObject();
            one.put("construction", each.construction().qualified());
            PublishedAt.of(Citation.of(each.at())).ifPresent(place -> at(one, place, sources));
            each.asked().ifPresent(asked -> askedWritten(one.putObject("asked"), asked));
            one.put("reason", word(each.why()));
        }
    }

    /** What a construction asks of a run as a document writes it: a form and how it stands to a
     *  number, or the parts of a conjunction or of a disjunction. */
    private static void askedWritten(ObjectNode into, WhatAConstructionAsks.Asked asked) {
        switch (asked) {
            case WhatAConstructionAsks.Is(var form, var rel, var against) -> {
                into.put("form", form);
                into.put("is", switch (rel) {
                    case GE -> "at_least";
                    case GT -> "above";
                    case LE -> "at_most";
                    case LT -> "below";
                    case EQ -> "equal";
                    case NE -> "not_equal";
                });
                into.put("than", against);
            }
            case WhatAConstructionAsks.AllOf(var each) -> {
                ArrayNode parts = into.putArray("allOf");
                each.forEach(part -> askedWritten(parts.addObject(), part));
            }
            case WhatAConstructionAsks.OneOf(var each) -> {
                ArrayNode parts = into.putArray("oneOf");
                each.forEach(part -> askedWritten(parts.addObject(), part));
            }
            case WhatAConstructionAsks.Never _ -> into.put("never", true);
        }
    }

    private void finding(DocumentArray out, ReportedFinding reported, UnobservedGroup group,
                         UnobservedChoices pattern, DocumentSources sources,
                         PublishedRuleHandle.WhereARuleIs places) {
        Adequacy.Finding finding = reported.finding();
        DocumentItem found = out.addObject();
        ObjectNode f = found.node();
        f.put("kind", word(finding.kind()));
        f.put("disposition", word(finding.disposition()));
        RuleHandleSurface.FINDING_SUBJECT.put(found, subject(finding, places),
                sources.rendering(), null);
        // Which rule this is about, where the finding is about one. The words in `subject` are
        // how a reader finds it, and two rules an author named alike have the same words — so a
        // consumer joining findings to the questions they came from wants this.
        //
        // Asked of the subject rather than matched against the kinds that have one. Listed
        // here, a kind added and not listed wrote no identity, and one rule's findings came out
        // identical in every field with nothing to join them by.
        if (finding.about() instanceof About.OfARule about) {
            ruleId(f.putObject("ruleId"), about.rule());
        }
        // And which thing a row is owed for, where the finding is about one. The words in
        // `subject` do not tell two of them apart — a rule read at one level in one role owes
        // two points where two cases stop the run in different places, and a fork whose caller
        // supplies the rule owes one arm per rule at one place — so a consumer joining a
        // finding to the account's entry joins on this.
        //
        // Asked of the subject, for the reason the rule above is: the accounts that keep such
        // things are not a list this holds, and one written here would leave a finding about
        // the next of them named by words that tell two of its obligations apart nowhere.
        if (pattern != null) {
            ObjectNode set = f.putObject("pattern");
            set.put("group", group.ordinal());
            ArrayNode fixed = set.putArray("fixed");
            pattern.fixed().forEach(outcome -> {
                if (outcome == null) {
                    fixed.addNull();
                } else {
                    fixed.add(outcome);
                }
            });
            f.put("combinations", pattern.count());
        } else if (finding.about() instanceof About.OfAnObligation owed) {
            obligationId(f.putObject("obligationId"), owed.obligationIdentity(), sources);
        }
        // And which limit stopped it, where the finding is about one being in the way. Two
        // conjuncts of one clause about one position can stop for two different limits, so
        // written without this a rule's findings there are one object twice — and the entry
        // beside them in `notRead` is keyed on the reason, which leaves nothing to join by.
        if (finding.about() instanceof About.OfSomethingNotRead about) {
            f.put("reason", word(about.finding().reason()));
        }
        // And where every run getting to a rule a run may stop in is shown to stop: the
        // operation it stops in, and the rows, as forms between their ends.
        List<EveryRunStops> proved = switch (finding.about()) {
            case About.AStepThatMayStopARun(var it) -> it.everyRunStops();
            case About.AStepWhoseStopIsNotShown(var it) -> it.everyRunStops();
            default -> List.of();
        };
        if (!proved.isEmpty()) {
            ArrayNode stops = f.putArray("everyRunStops");
            for (EveryRunStops each : proved) {
                ObjectNode one = stops.addObject();
                one.put("operation", each.operation());
                ArrayNode where = one.putArray("where");
                for (EveryRunStops.Within within : each.where()) {
                    ObjectNode bound = where.addObject();
                    bound.put("form", within.written());
                    if (within.least() != null) {
                        bound.put("least", within.least());
                    }
                    if (within.greatest() != null) {
                        bound.put("greatest", within.greatest());
                    }
                }
            }
        }
        // And the invariants that keep every run getting to a rule from stopping there, where its
        // stops are where the representation of a number stops, said of a stop shown or not.
        WhatIsShownOfAStop ofAStop = switch (finding.about()) {
            case About.AStepThatMayStopARun(var it) -> it;
            case About.AStepWhoseStopIsNotShown(var it) -> it;
            default -> null;
        };
        Optional<WhatKeepsEveryRunGoing> said = ofAStop == null ? Optional.empty()
                : ofAStop.keeping().flatMap(WhatKeepsEveryRunGoing::said);
        if (said.isPresent() && !said.get().bounds().isEmpty()) {
            WhatKeepsEveryRunGoing region = said.get();
            ArrayNode bounds = f.putArray("keeping");
            for (ABoundThatKeepsEveryRunGoing each : region.bounds()) {
                ObjectNode keeping = bounds.addObject();
                switch (each.holder()) {
                    case ABoundThatKeepsEveryRunGoing.Holder.AData data ->
                            keeping.put("data", data.data().key().qualified());
                    case ABoundThatKeepsEveryRunGoing.Holder.AParameter parameter -> {
                        keeping.put("parameter", parameter.parameter());
                        keeping.put("type", parameter.type());
                    }
                }
                keeping.put("invariant", invariantWritten(each));
                keeping.put("furthestOut", region.asFarOutAsCanBe(each));
            }
        }
        // And, of a rule where whether a run stops is not resolved, each operation that is not,
        // and why, and what each construction on the way asks of a run that works it out, which
        // the words beside the rule say from the same condition.
        if (finding.about() instanceof About.AStepWhoseStopIsNotShown(var it)
                && !it.notShown().isEmpty()) {
            ArrayNode unresolved = f.putArray("unresolved");
            for (AStopNotShown each : it.notShown()) {
                ObjectNode one = unresolved.addObject();
                each.operation().ifPresent(operation -> one.put("operation", operation));
                one.put("reason", word(each.why()));
                each.restsOn().ifPresent(place -> placeWritten(one.putObject("restsOn"), place,
                        sources));
            }
        }
        if (finding.about() instanceof About.AStepWhoseStopIsNotShown(var it)
                && !it.asks().isEmpty()) {
            constructionsNotShownWritten(f.putArray("asks"), it.asks(), sources);
        }
        // And, of a rule a run on the way to is shown to stop at a construction, what each such
        // construction asks that the run does not meet, as the words beside the rule say it.
        if (finding.about() instanceof About.AStepThatMayStopARun(var it)
                && !it.constructions().isEmpty()) {
            constructionsWritten(f.putArray("constructions"),
                    constructionsAsked(it.constructions()), sources);
        }
        // Present where the kind has one. A finding a build is not told about under any code is
        // not one with an empty code, and a consumer joining these to the diagnostics a build
        // printed reads the difference.
        finding.code().ifPresent(code -> f.put("code", code.name()));
        if (hasAPlaceOfItsOwn(finding)) {
            at(f, reported.at(), sources);
        }
    }

    /**
     * Where a finding is, for the kinds whose place is not the declaration they are under.
     *
     * <p>An arm's and a row's. A behavior with two {@code guard}s writes two arms labelled
     * {@code else}, and the label is what a finding's subject is — so two findings of one behavior
     * came out identical in every field, and which of them a reader was being told about could not be
     * worked out from the document at all. The place is what {@code branch.obligations} already
     * tells them apart by, and it is written here in the same shape, so the two join. A row is the
     * same case: a behavior's rows are as many as somebody wrote, and an unnamed one answers to
     * nothing outside this compiler.
     *
     * <p>The rest are cited at the declaration the entry sits under. Writing that coordinate
     * would say where the behavior is, under a finding about a line the model draws or a class of an
     * input — neither of which is there.
     *
     * <p>A switch and not a look at the citation. Whether a finding's place is its own is a fact
     * about what it is about, and reading it back off a coordinate would be this report working out
     * something the measure already knew.
     */
    private static boolean hasAPlaceOfItsOwn(Adequacy.Finding finding) {
        return switch (finding.about()) {
            // Both arm findings, for the same reason: what tells two arms of one behavior apart is
            // where they are, and that is as true of an arm whose row is waiting as of one with no
            // row.
            case About.AnArmNoRowGoesThrough _, About.ARowAtAnArmAwaitsItsAnswer _ -> true;
            // And a row's, for the same reason one arm is told from another by where it is: a
            // behavior's rows are as many as somebody wrote, and the one this is about is the one
            // at this place.
            case About.AnUnansweredRow _ -> true;
            // And a step a run may stop at, for the same reason: two steps of one body are told
            // apart by where they are written.
            case About.AStepThatMayStopARun _, About.AStepWhoseStopIsNotShown _ -> true;
            // A rule is a way through the whole body and stands at no one place in it. Where its
            // conditions are is said under the finding, one note apiece, so a coordinate here
            // would name whichever of them a walk reached first.
            //
            // A combination is the same shape: it is a meeting and the decisions that reach it,
            // which are as many places as it has decisions.
            //
            // And a combination of two classes stands at neither of the positions it is of.
            case About.ARuleNoRowTakes _, About.ACombinationNoRowMakes _,
                    About.ACombinationOfTwoClassesNoRowIsIn _ -> false;
            // A rewrite of an arm shown at its fork stands there, which is what tells two of a
            // body's rewrites apart where their siblings are, and one of a walk shown at its fold
            // stands there for the same reason; one of the whole body, and one of a fork or a fold
            // this compilation holds no source of, are shown at the behavior and stand nowhere in
            // it.
            case About.ARewriteNoRowTellsApart(var _, var _, var reportAt, var _, var _) ->
                    switch (reportAt) {
                        case ReplacementReportAnchor.AtTheFork _,
                             ReplacementReportAnchor.AtTheWalk _ -> true;
                        case ReplacementReportAnchor.AtTheBehavior _ -> false;
                    };
            case About.ACaseNoRowExpects _, About.ACaseNothingWasSeenToProduce _,
                    About.ACaseNoRowAppliesItTo _, About.AClassNoRowIsIn _,
                    About.APointOfABorder _, About.APointOfADeclaredBorder _,
                    About.ALineTheRowsDoNotTellFromAnother _,
                    About.ATiltOfADerivedValueNoRowShows _, About.APositionNoLineDivides _,
                    About.APositionThisCouldNotRead _, About.ARuleWithoutALine _,
                    About.ARuleNothingClassified _, About.AQuestionNothingAnswered _,
                    About.APositionWhoseRulesWereNotReached _,
                    About.APositionReadWiderThanItsRules _ -> false;
        };
    }

    /**
     * What one finding is about, in the one field every kind writes it in.
     *
     * <p>Spelled here per shape rather than taken from a payload in order. What a finding is about
     * is a value the measure established, and a document handing a consumer that value's fields in
     * the order some sentence took them would publish the shape of the sentence — which changes when
     * the sentence is reworded, and says nothing about which of the fields is the subject.
     *
     * <p>Written to join what is already in the document: a class name and its position are one of
     * an axis's {@code classes} under that axis, an arm's label is one in
     * {@code branch.obligations},
     * and an axis and a value name a {@code boundaries} entry. An input's case carries its position
     * with it, because two parameters of one type give two findings a class name alone cannot tell
     * apart — and a class of a position carries its position for exactly that reason, which this
     * used to say of the inputs and not of the axes.
     *
     * <p>What the field says rather than the words it says, because some of these are about a rule
     * and the handle for one is not this method's to spell. Handed the finished words, this field
     * would be the one place a handle reached a reader without the layer that owns the sentence
     * being asked ({@link RuleHandleSurface}).
     */
    private static PublishedSentence subject(Adequacy.Finding finding,
                                             PublishedRuleHandle.WhereARuleIs places) {
        return switch (finding.about()) {
            // The label and not the arm, and the same label `branch.obligations` writes: this field
            // exists to join to that entry, and a value spelled a second way here would join to
            // nothing.
            case About.AnArmNoRowGoesThrough(var arm) -> words(ArmVocabulary.label(arm));
            // The arm's label again, and the same one. What the document joins on is which arm the
            // finding is about; which of the two things is wrong with it is the finding's kind and
            // not a second way of naming the arm.
            case About.ARowAtAnArmAwaitsItsAnswer(var arm) -> words(ArmVocabulary.label(arm));
            // What the row calls itself, which is what says which row is meant from outside the
            // file. A row that wrote no name answers to nothing outside it and is shown as the
            // place it is written, which the entry carries beside this.
            case About.AnUnansweredRow(var rowRef, var _) -> words(rowRef.identity().shown());
            // The behavior whose decisions the combination is of, for the reason a rule's subject
            // is the behavior: what tells one combination from another is the decisions it is of,
            // held in the terms the account keys on, and a subject spelling those would publish
            // this compiler's own way of writing them as though it were the model's.
            case About.ACombinationNoRowMakes(var combination) -> words(combination.behavior());
            // The behavior, and the classes under it. What a consumer joins on is the identity
            // beside this; two combinations of one behavior are told apart there and not here.
            case About.ACombinationOfTwoClassesNoRowIsIn(var combination) ->
                    words(combination.behavior());
            // The behavior whose decision it is a rule of, and no more. What tells one rule from
            // another is the proposition each condition is keyed on, written the one way round
            // that makes a comparison and its denial one column — so a subject spelling it would
            // show an author a comparison they did not write. Two rules of one behavior are shown
            // alike here and are told apart by `obligationId`, which is what that field is for.
            case About.ARuleNoRowTakes(var behavior, var _) -> words(behavior);
            // The behavior whose body it is a rewrite of. A subject names something the document
            // holds, and no entry of it is called by a rewrite's words; which rewrite it is, is
            // `obligationId`, and where an arm's is shown at its fork, the place beside it.
            case About.ARewriteNoRowTellsApart(var behavior, var _, var _, var _, var _) ->
                    words(behavior);
            case About.ACaseNoRowExpects(var _, var missing) -> words(missing.name());
            case About.ACaseNothingWasSeenToProduce(var missing) -> words(missing.name());
            case About.AClassNoRowIsIn(var missing) ->
                    words(missing.name() + " (at " + missing.axis().name() + ")");
            case About.APositionNoLineDivides(var position) -> words(position.at().toString());
            case About.APositionThisCouldNotRead(var it) -> words(it.at());
            case About.ARuleWithoutALine(var it) -> words(it.at());
            // Where a reader is sent to look at the rule, which is what such a finding has instead
            // of a subject: what the rule states there is what nothing worked out.
            case About.ARuleNothingClassified(var it) -> words(it.at());
            // What the step works out, as written: where it is written is said beside it.
            case About.AStepThatMayStopARun(var it) -> words(it.shown().isEmpty()
                    ? it.constructions().getFirst().asks().construction().qualified()
                    : it.shown().getFirst().operation());
            case About.AStepWhoseStopIsNotShown(var it) -> words(
                    it.notShown().stream().flatMap(one -> one.operation().stream()).findFirst()
                            .orElseGet(() -> it.asks().isEmpty() ? "what it works out"
                                    : it.asks().getFirst().construction().qualified()));
            // The position and not a number measured of it: which of this position's rules went
            // unread is a fact about the location, and the measures on it are as many as the rules
            // name numbers there.
            case About.APositionWhoseRulesWereNotReached(var gap) -> words(gap.at().toString());
            // The position, as the two above write it. What is said of it is the kind's; there is
            // no rule to name and no class this is about, so the position is the whole subject.
            case About.APositionReadWiderThanItsRules(var it) -> words(it.at().toString());
            // The rule and what it was left saying. Named by the position alone, two rules nothing
            // took in at one position serialised as two identical objects, and the human line named
            // them while a consumer of the document could not tell them apart.
            // Written to join the `unanswered` entry this came out of, so the rule is named by the
            // one method that names it. Spelled a second way here, the join this exists for held
            // for a rule with a name and broke for every rule found by where it is written.
            // The handle, and what tells this rule from another beside it: two arms of one clause
            // may name the same case, so the words alone joined two questions into one row.
            case About.AQuestionNothingAnswered(var asked) -> new PublishedSentence.AroundAHandle(
                    PublishedRuleHandle.of(handle(asked.cited(), places), places),
                    new PublishedSentence.Around.ThenAsked(
                            asked(asked.asked(), subjectOf(asked))));
            case About.ACaseNoRowAppliesItTo(var input, var missing, var _) ->
                    words(missing.name() + " (in " + inputSaid(input.at()) + ")");
            // The point and the line, and no quantity: a body's line is owed once wherever it is
            // read, so what joins this to a `partition.obligations` entry is the role, where on
            // the line, and the rule — the same three that entry is keyed on.
            case About.APointOfABorder(var point) -> point.said(places);
            // Both lines, because what this is about is the pair: one is what the model drew and
            // the other is what its rows leave standing beside it, and a subject naming one of them
            // says nothing a reader could act on. Spelled the one way a form is spelled, so the
            // line that was written joins the `boundaries` entry it came from.
            case About.ALineTheRowsDoNotTellFromAnother untold ->
                    words(untold.line().border().label() + " / " + untold.allowed().label());
            // The total and the position whose weight in it is owed: the pair a weight is told
            // apart by, spelled the way `obligationId` spells them.
            case About.ATiltOfADerivedValueNoRowShows tilt ->
                    words(tilt.into().left() + " / " + tilt.position());
            // The same sentence, on what the declaration wrote. A line owed once over every reading
            // of it is named by the terms the author used and not by the position some behavior met
            // it at, which is what the debt is (issue #1062).
            case About.APointOfADeclaredBorder(var debt) -> words(debt.said());
        };
    }

    /** What a finding about something other than a rule says, which is words and no handle. */
    private static PublishedSentence words(String said) {
        return new PublishedSentence.Words(said);
    }

    /**
     * What a measure managed, where it managed nothing why, and what it went without.
     *
     * <p>Three fields and not one. {@code status} says whether there is a number; {@code reason}
     * says why there is not, and is absent where there is; {@code weakening} says what left the
     * measurement weaker than it looks, and is absent where nothing did.
     *
     * <p><b>The third is what makes the projection lossless.</b> Four words stand for five states,
     * and {@code unavailable} covers both a measurement nobody asked for and one that was started
     * and could not be finished. A document carrying a weakening beside {@code not measured} is
     * saying the second — which is not a not-measured with more explanation, and is what a reader of
     * this document could not get at all while the difference lived in a boolean on the reason
     * (issue #953).
     */
    private static void measured(ObjectNode of, Measure<?> measure) {
        measured(of, measure, (_, _) -> { });
    }

    /**
     * The same, together with the fields this measure's own value supplies.
     *
     * <p><b>One door.</b> Every field a document writes off what a measure made goes through here,
     * and {@code value} is called only where there is something to call it with. Written the other
     * way — a status here and an {@code ifPresent} beside it at each call site — the rule was a
     * convention, kept at five of the seven measures and forgotten at the other two, which wrote a
     * count and a boolean for measurements nobody had made (issue #997). It is not a compile-time
     * prohibition: {@code Measure.made()} is public, and a writer that wants to reach past this can.
     * What it does is leave one place to look, and make the shape of a correct measure-writer the
     * shape the next one is copied from.
     *
     * <p><b>What belongs inside and what does not.</b> Inside goes what the measure's value
     * supplies, and what qualifies that value — a count, what the count is of, the words that say
     * how to read it. Outside stays what the model says, which is true whether or not anybody
     * measured ({@code pairs.total}, a border's {@code relation} and {@code against}), and what a
     * different body of evidence establishes ({@code knownWritable} and {@code writableBecause},
     * whose grounds are {@link ItemAssessment.WritabilityEvidence.Ground} and only one of which this
     * measurement reads). The question to ask of a field is which evidence supplies it, not which
     * object it sits in.
     */
    private static <T> void measured(ObjectNode of, Measure<T> measure,
                                     BiConsumer<ObjectNode, T> value) {
        ReportMeasurement<T> said = ReportMeasurement.of(measure);
        of.put("status", wire(said.status()));
        if (said.reason() != null) {
            of.put("reason", word(said.reason()));
        }
        weakening(of, said.weakenedBy());
        said.ifMade(it -> value.accept(of, it));
    }

    /**
     * Which rows cover an obligation, written exactly where every one of them does not hold.
     *
     * <p>Absent everywhere else, which is the obligation being covered by some other row as well
     * or by none. Beside what says it is covered rather than instead of it: the obligation is met
     * either way, and this says the count has it only through these rows.
     */
    private static void onlyWitnessedBy(ObjectNode into, RowWitnesses by, WhereARowIs places,
                                        DocumentSources sources) {
        if (by instanceof RowWitnesses.OnlyRowsThatDoNotHold(var witnesses)) {
            ArrayNode all = into.putArray("onlyWitnessedBy");
            for (RowRef row : witnesses) {
                aRowThatDoesNotHold(all.addObject(), row, places.of(row), sources);
            }
        }
    }

    /** A row that does not hold, as which row it is — the key its behavior's
     *  {@code rowObligations} entry is under — and where it is written. */
    private static void aRowThatDoesNotHold(ObjectNode into, RowRef row,
                                            WhereARowIs.Shown shown, DocumentSources sources) {
        obligationId(into.putObject("row"), new ObligationIdentity.OfARow(row), sources);
        at(into, shown.at(), sources);
        into.put("failedAt", word(shown.failed()));
    }

    /**
     * What became of one obligation: the evidence, and where that evidence puts it.
     *
     * <p><b>Both, because they answer different questions.</b> The evidence says what was seen and
     * how far the seeing got; the disposition says how an account treats it. A consumer handed only
     * the evidence works the second out from the first — a status, a hit and a writability read
     * together — which is the derivation this report stopped doing internally, pushed onto whoever
     * reads the document.
     *
     * <p>The coverage is a fold of the readings and not a measurement ({@link ObligationCoverage}),
     * and the document says of it what it says of every other measure. Which word says how far it
     * got is {@link ReportMeasurement}'s, where the other measures ask it.
     */
    private static void owedIn(ObjectNode of, ObligationAssessment owed, WhereARowIs rowsAt,
                               DocumentSources sources) {
        ItemAssessment.WritabilityEvidence evidence = owed.writabilityEvidence();
        of.put("knownWritable", evidence.known());
        ArrayNode because = of.putArray("writableBecause");
        for (ItemAssessment.WritabilityEvidence.Ground ground : evidence.grounds().written()) {
            because.add(wire(ground));
        }
        ObligationCoverage coverage = owed.coverage();
        of.put("status", wire(ReportMeasurement.statusOf(coverage)));
        // One word, which is what a boundary item promises. What the readings gave is a set, and
        // asking for it as one is where an account with no room in the document says so.
        coverage.theReasonAsOne().ifPresent(why -> of.put("reason", word(why)));
        weakening(of, coverage.weakening());
        if (coverage.hasAnswer()) {
            of.put("hit", coverage.hasRowWitness());
        }
        if (coverage instanceof ObligationCoverage.Witnessed(RowWitnesses by)) {
            onlyWitnessedBy(of, by, rowsAt, sources);
        }
        of.put("disposition", wire(owed.disposition()));
        if (owed.disposition() instanceof ObligationDisposition.Undecided open) {
            // In the order the questions are said in, which the disposition holds them to. A
            // document ordering them again would be a second answer to which comes first.
            ArrayNode left = of.putArray("undecidedAbout");
            for (ObligationDisposition.Uncertainty question : open.because().written()) {
                left.add(wire(question));
            }
        }
    }

    /**
     * What a measurement went without, where it went without anything.
     *
     * <p>Written under one key at every level that has one, so a consumer reads the same shape of a
     * measure and of a module.
     *
     * <p><b>The kinds, once each.</b> Two rules this compiler could not read are two facts and one
     * word, and the word is all this field carries — which rule, which position, which row is named
     * where the document already names that thing. Written per fact the array would say
     * {@code rule_unread} five times and leave a reader counting repetitions of a word that
     * identifies nothing.
     */
    private static void weakening(ObjectNode of, WeakeningSet weakenedBy) {
        if (weakenedBy.isEmpty()) {
            return;
        }
        ArrayNode out = of.putArray("weakening");
        weakeningWords(weakenedBy).forEach(out::add);
    }

    /**
     * The words of a set of weakenings, once each and in the order the words are published in.
     *
     * <p>The same order whichever readers found which weakenings. What a consumer compares against
     * the last run is the array of these, so the order it comes out in may not be the order a walk
     * arrived at them. The page says them in the same order, so the two never differ.
     */
    private static List<String> weakeningWords(WeakeningSet weakenedBy) {
        return weakeningsSaid(weakenedBy).written().stream().map(AdequacyReport::word).toList();
    }

    /** The same, as the vocabulary each word is written in, for a surface that says more than the
     *  word. */
    private static CanonicalSelection<WeakeningVocabulary> weakeningsSaid(
            WeakeningSet weakenedBy) {
        List<WeakeningVocabulary> said = new ArrayList<>();
        for (Weakening each : weakenedBy.causes()) {
            said.add(vocabularyOf(each));
        }
        return PublicationOrders.WEAKENING_WORDS.keep(said);
    }

    /**
     * The published word for one weakening, whichever vocabulary it is written in.
     *
     * <p>An observation writes the {@code Incompleteness} code's own word rather than a second
     * spelling of it, which is what {@link #wordFor} refuses to answer for. Both surfaces that name
     * a weakening ask this, so a reader meeting one in either place meets the same word.
     */
    static String kindOf(Weakening weakening) {
        return word(vocabularyOf(weakening));
    }

    /**
     * Which vocabulary a weakening writes its word from, and the word inside it.
     *
     * <p>Named as a value rather than answered as a string, because the array these go into is a
     * sequence and a sequence takes an order — and an order is over one kind, which is what
     * {@link WeakeningVocabulary} is the name of. A surface that wants only the word asks
     * {@link #kindOf}, and the two cannot come apart because that one reads this.
     */
    static WeakeningVocabulary vocabularyOf(Weakening weakening) {
        return weakening instanceof Weakening.ObservationIncomplete gap
                ? new WeakeningVocabulary.AnObservationCode(gap.met().fact().code())
                : new WeakeningVocabulary.AWordOfThisDocuments(wordFor(weakening));
    }

    /** What a document calls one of them, whichever vocabulary it came from. */
    private static String word(WeakeningVocabulary said) {
        return switch (said) {
            case WeakeningVocabulary.AnObservationCode it -> word(it.code());
            case WeakeningVocabulary.AWordOfThisDocuments it -> word(it.word());
        };
    }

    /**
     * The facts holding the adequacy verdict open, one entry each, as what a document may say of
     * them.
     *
     * <p><b>Not the array beside it, and the difference is the unit.</b> A {@code weakening} is
     * about one measure or one module, its unit is the published kind, and it says each kind once —
     * which is right, because which rule or which position it was is named where the document
     * already names that thing. This is about the verdict, its unit is a fact, and it says each
     * fact once.
     *
     * <p><b>So nothing here is folded.</b> Two rules this compiler could not read are two entries
     * even where the two objects are equal, because the multiplicity is the fact's. Folded on the
     * pair written out, two facts one document calls the same thing would come back as one, which
     * is the collapse this whole field exists to have avoided — and the entries would then count
     * kinds, which the other array already does.
     *
     * <p>The one fold there is happens before this: {@link WeakeningSet#union} keeps one of two
     * equal facts, so a rule found from three behaviors is one thing to tell a person. That is a
     * fold on what the facts are and not on what they are printed as.
     *
     * <p>Written whether or not the verdict is open, and empty where it is not. What it holds is
     * what keeps the status undetermined, so a satisfied model has none and a refused one has none
     * either — a build refused over a gap has a verdict, whatever else went unmeasured.
     */
    private void keptOpenBy(ObjectNode root, DocumentSources sources) {
        ArrayNode out = root.putArray("keptOpenBy");
        List<PublishedOpening> said = new ArrayList<>();
        // Once for the fold below, for the reason the page's own line gives.
        PublishedRuleHandle.WhereARuleIs places = rulePlaces();
        List<AdequacyUncertainty> open = whatKeepsTheVerdictOpen();
        // Walked only for a verdict some fork holds open, which is the exception.
        Map<SourceConstructOrigin, List<PublishedOpening.ObservedIn>> observed =
                open.stream().anyMatch(it -> it instanceof AdequacyUncertainty.ByWeakening(
                        Weakening.ArmsUnsettled _)) ? forksLeftOutBy() : Map.of();
        for (AdequacyUncertainty each : open) {
            said.add(openingOf(each, sources, places, observed));
        }
        for (PublishedOpening each : PublicationOrders.WHAT_HOLDS_A_VERDICT_OPEN
                .arrange(said).written()) {
            ObjectNode fact = out.addObject();
            fact.put("kind", kindWord(each.kind()));
            // What it is about, under a word of its own rather than under `subject`. This document
            // already calls two other things that: what a standing question asks about, and what an
            // incompleteness is attributed to. Neither is this, and neither is shaped like it.
            about(fact.putObject("about"), each.about(), sources);
            each.reason().ifPresent(reason -> fact.put("reason", word(reason)));
            observedIn(fact, each.observedIn());
            fact.put("runSensitivity", word(each.runSensitivity()));
        }
    }

    /** The behaviors a fact was met under, where there are any: the field is absent otherwise. */
    static void observedIn(ObjectNode fact, List<PublishedOpening.ObservedIn> behaviors) {
        if (behaviors.isEmpty()) {
            return;
        }
        ArrayNode seenIn = fact.putArray("observedIn");
        for (PublishedOpening.ObservedIn behavior : behaviors) {
            ObjectNode seen = seenIn.addObject();
            seen.put("module", behavior.module());
            seen.put("behavior", behavior.behavior());
        }
    }

    /** What the document writes for one thing keeping the verdict open. */
    private static PublishedOpening openingOf(AdequacyUncertainty each, DocumentSources sources,
                                              PublishedRuleHandle.WhereARuleIs places,
                                              Map<SourceConstructOrigin,
                                                      List<PublishedOpening.ObservedIn>> observed) {
        // The reason beside it, where the kind is one that has one. A measure nobody made says
        // what it was waiting for, and that word is one this document already writes wherever a
        // measure has no number — so a reader meets one vocabulary and not two.
        Optional<NotMeasuredWord> why = each instanceof AdequacyUncertainty.NotMeasured it
                ? Optional.of(NotMeasuredWord.of(it.why())) : Optional.empty();
        List<PublishedOpening.ObservedIn> seenIn =
                each instanceof AdequacyUncertainty.ByWeakening(Weakening.ArmsUnsettled(var fork))
                        ? observed.getOrDefault(fork, List.of()) : List.of();
        return new PublishedOpening(kindOf(each), why, each.runSensitivity(),
                publishedSubject(each.subject(), sources, places), seenIn);
    }

    /**
     * The behaviors under which each fork was left out of the arm count, read off the arm accounts
     * the report already holds.
     *
     * <p>Only the forks an account excludes: a behavior that reaches a fork and counts its arms is
     * not one the fork's uncertainty showed up in.
     */
    Map<SourceConstructOrigin, List<PublishedOpening.ObservedIn>> forksLeftOutBy() {
        Map<SourceConstructOrigin, List<PublishedOpening.ObservedIn>> out = new LinkedHashMap<>();
        for (ModuleReport module : modules) {
            for (BehaviorReport behavior : module.behaviors()) {
                if (behavior.branch() == null) {
                    continue;
                }
                for (ArmSummary arms : behavior.branch().measured().made().stream().toList()) {
                    for (ArmExclusion left : arms.exclusions()) {
                        out.computeIfAbsent(left.fork(), _ -> new ArrayList<>()).add(
                                new PublishedOpening.ObservedIn(module.module(), behavior.name()));
                    }
                }
            }
        }
        return out;
    }

    /**
     * One subject, written out.
     *
     * <p>A {@code switch} with no {@code default}, for the reason the projection above has none.
     * What each arm writes is what that arm holds and no more: a shape with every field of every
     * kind would leave a consumer reading which of them are filled in to find out what it has.
     */
    static void about(ObjectNode into, PublishedSubject about, DocumentSources sources) {
        into.put("kind", word(about.kind()));
        switch (about) {
            case PublishedSubject.OfAModule it -> into.put("module", it.module());
            case PublishedSubject.OfABehavior it -> into.put("behavior", it.behavior());
            // Named as it is written, which is what puts it in the table of sources this document
            // owes an explanation of. Named while the entries were being arranged, the table would
            // follow the order they were projected in.
            case PublishedSubject.OfASource it ->
                    into.put("source", sources.written(it.source()));
            case PublishedSubject.OfARow it -> {
                into.put("behavior", it.behavior());
                // Named here and not where it was projected, as a source subject is: which source
                // a row is written in is an identity this document now owes an explanation of.
                into.put("source", sources.written(it.source()));
                if (it.name() == null) {
                    into.put("ordinal", it.ordinal());
                } else {
                    into.put("name", it.name());
                }
            }
            case PublishedSubject.AtASpelledPosition it -> {
                into.put("behavior", it.behavior());
                into.put("path", it.path());
            }
            case PublishedSubject.AtAPosition it -> {
                into.put("behavior", it.behavior());
                into.put("path", it.path());
                into.put("positionId", it.positionId());
            }
            case PublishedSubject.AtAnInput it -> {
                into.put("behavior", it.behavior());
                // `input` and not `at`: what a rule was read at is a position and what this names
                // is which of the behavior's inputs, and one key cannot be both a string and a
                // number in one object.
                into.put("input", it.at());
            }
            case PublishedSubject.AtARule it -> {
                into.put("at", it.at());
                into.set("ruleId", it.ruleId());
                // Through the surface, and told which object of the schema this is. Everything
                // that writes a handle says where it is writing it; a way in that worked the place
                // out for the caller would be the surface writing into itself, which is what this
                // document has one for.
                RuleHandleSurface.OPENING_RULE.put(
                        DocumentItem.at(into, "/$defs/subject/oneOf/8"), it.rule(),
                        sources.rendering(), null);
                if (!it.stopped().isEmpty()) {
                    ArrayNode stopped = into.putArray("stopped");
                    it.stopped().forEach(stopped::add);
                }
            }
            case PublishedSubject.AtABorder it -> {
                into.put("label", it.label());
                into.set("lineId", it.lineId());
            }
            case PublishedSubject.AtAPoint it -> into.set("obligationId", it.obligationId());
            case PublishedSubject.AtAFork it -> {
                into.put("module", it.module());
                into.set("writtenBy", it.writtenBy());
                into.put("construct", it.construct());
                into.put("lowered", it.lowered());
                into.put("said", it.said());
            }
            case PublishedSubject.AtAnArm it -> into.set("armId", it.armId());
            case PublishedSubject.OfAMeasure it -> {
                into.put("module", it.module());
                into.put("behavior", it.behavior());
                into.put("measure", word(it.measure()));
            }
            case PublishedSubject.OfAnAxisMeasure it -> {
                into.put("module", it.module());
                into.put("behavior", it.behavior());
                into.put("axis", it.axis());
            }
            case PublishedSubject.OfAReplacement it -> {
                into.put("module", it.module());
                into.set("replacementId", it.replacementId());
            }
        }
    }

    /**
     * One subject, as a person is shown it.
     *
     * <p>Every phrase is the owner's. A line says what a report calls it, a rule says the position
     * it was read at, a source is named by whoever handed it over — none of it is worded here,
     * because a second wording is a second answer to what a thing is called and a reader meeting
     * both has no way to say which one moved.
     *
     * <p>A {@code switch} with no {@code default}, so a subject added later is a compile error
     * rather than an entry printed with nothing said about it.
     */
    private static String said(Subject subject, Page page,
                               PublishedRuleHandle.WhereARuleIs places,
                               Map<Subject.OfAReplacement, String> rewrites,
                               Map<BorderObligationPoint, PublishedRuleHandle> writtenPoints) {
        SourceRendering rendering = page.rendering();
        return switch (subject) {
            case Subject.OfAModule it -> page.say(new ReportMessage.SubjectModule(it.module()));
            case Subject.OfABehavior it -> it.behavior();
            case Subject.OfASource it -> page.say(new ReportMessage.SubjectSource(
                    rendering.names().nameOf(it.source())));
            case Subject.OfARow it -> page.say(switch (it.rowRef().identity()) {
                case RowIdentity.Named named ->
                        new ReportMessage.SubjectNamedRow(named.name(), it.rowRef().behavior());
                case RowIdentity.Unnamed unnamed ->
                        new ReportMessage.SubjectUnnamedRow(unnamed.shown(),
                                it.rowRef().behavior());
            });
            case Subject.AtASpelledPosition it -> it.behavior() + "/" + it.path();
            case Subject.AtAPosition it -> it.behavior() + "/" + it.at();
            case Subject.AtAnInput it -> page.say(new ReportMessage.SubjectInput(
                    inputSaid(it.at()), it.behavior()));
            // The position and what stopped the reading there. A line telling a reader to read
            // the rule and what stopped it, and naming neither, sends them to another array for
            // both.
            case Subject.AtARule it -> {
                PartitionEvidence.Unanswered asked = new PartitionEvidence.Unanswered(it.question());
                yield page.say(new ReportMessage.SubjectRule(
                        RuleHandleProse.said(
                                PublishedRuleHandle.of(handle(asked.cited(), places), places),
                                page.rendering(), page.language(), null),
                        asked.at(),
                        reasons(page, ReportedReason.words(whyStanding(asked)).stream()
                                .map(each -> page.say(whyUnread(each))).toList())));
            }
            case Subject.AtABorder it -> it.line().target().label();
            // Composed here and not by what writes a point beside a line, which takes the account
            // of the point: which of the four roles it is and which side it is on are the line's
            // answers about it and need the readings of the line to give them. A point on its own
            // carries where it stands, and that is what is said.
            //
            // The line as a report calls it, the level it falls at, and where on it the point is.
            // All three: what a report calls a line leaves out where it stands, on purpose, and two
            // points of one behavior's comparisons are told apart by nothing else — which is the
            // shape this whole array was written to stop repeating.
            // A comparison a body wrote is at whatever value a call put it at, and what tells two
            // of its points apart is the line and where on it the point is.
            case Subject.AtAPoint it -> {
                String rule = switch (it.point().line().provenance()) {
                    case RuleRef.Named _ -> page.say(it.point().line().toldWithoutAPlace());
                    case RuleRef.Written _ -> {
                        PublishedRuleHandle handle = writtenPoints.get(it.point());
                        if (handle == null) {
                            throw new IllegalStateException("a point of a rule nobody named is"
                                    + " sent to by where the rule is, and no assessment of this"
                                    + " one said where: " + it.point());
                        }
                        yield page.say(it.point().line().toldAfter(RuleHandleProse.said(handle,
                                page.rendering(), page.language(), null)));
                    }
                };
                yield rule
                        + it.point().line().at().map(at -> " = " + at).orElse("")
                        + placeOn(it.point().point(), page);
            }
            case Subject.AtAFork it -> page.say(new ReportMessage.SubjectFork(it.fork().module()));
            case Subject.AtAnArm it -> page.say(new ReportMessage.SubjectArm(
                    it.arm().writtenIn().definition()));
            case Subject.OfAMeasure it -> page.say(new ReportMessage.SubjectMeasure(
                    measureNamed(it.measure()), it.behavior()));
            case Subject.OfAnAxisMeasure it -> page.say(new ReportMessage.SubjectAxis(
                    it.at().term(), it.behavior()));
            case Subject.OfAReplacement it -> {
                String words = rewrites.get(it);
                if (words == null) {
                    throw new IllegalStateException("this report was not assembled with the"
                            + " rewrite " + it + " that keeps its verdict open");
                }
                yield page.say(new ReportMessage.SubjectRewrite(
                        it.module() + "." + it.obligation().behavior(), words));
            }
        };
    }

    /**
     * One of a behavior's inputs as a person is shown it: {@code #1} for the first. Every line
     * naming an input asks this, so the signature line and the line saying what keeps a verdict
     * open name one input alike.
     */
    private static String inputSaid(int at) {
        return "#" + (at + 1);
    }

    /**
     * Where on a line a point stands, in the words this document writes for it.
     *
     * <p>The same three the location of an obligation is written under, spelled once and read from
     * there: two wordings of one place are two things to keep in step, and which of them a reader
     * had met would decide whether the two lines they were reading were about the same point.
     *
     * <p>Which of the four roles it is, is not this. That is the line's answer about the point and
     * needs the readings of the line to give it, which a point on its own does not carry.
     */
    private static String placeOn(DomainPoint point, Page page) {
        Message where = switch (point) {
            case DomainPoint.AtTheLine _ -> new ReportMessage.AtTheLine();
            case DomainPoint.BesideTheLine _ -> new ReportMessage.BesideTheLine();
            case DomainPoint.InTheRegion _ -> new ReportMessage.InTheRegion();
        };
        return page.say(point.side() == null ? new ReportMessage.PlacedOn(where)
                : new ReportMessage.PlacedOnASide(where, sideNamed(point.side())));
    }

    /**
     * What a reader does next with one thing holding the verdict open, and every figure it reached
     * where something beside them is what holds it.
     *
     * <p>Named either way. A reader sent to a rule nothing reads is owed the figure that stopped
     * the reading as well: raising it lifts nothing today, and it is what they meet once the rule
     * is read.
     */
    private static String next(AdequacyUncertainty unanswered, Page page) {
        ReaderDisposition disposition = ReaderDisposition.of(unanswered);
        Message next = next(disposition, page);
        if (!(disposition instanceof ReaderDisposition.StoppedAtAFigure)
                && !unanswered.figures().isEmpty()) {
            next = new ReportMessage.ItStoppedAtAsWell(next,
                    figuresSaid(unanswered.figures(), page));
        }
        // And where the runs of the rows tried for it stopped, which is what stopped it where a
        // reader is sent to read the rule and what stopped it.
        if (!unanswered.runsStopped().isEmpty()) {
            next = new ReportMessage.Reasons(next,
                    GeneratedRows.stoppedAt(unanswered.runsStopped(), page));
        }
        return page.say(next);
    }

    /** What a reader does next, as the disposition says. */
    private static Message next(ReaderDisposition disposition, Page page) {
        return switch (disposition) {
            // Each row as a line of this report names one, so two rows never read as one.
            case ReaderDisposition.WriteTheCaseOutIn it -> new ReportMessage.WriteEachCaseOut(
                    listed(page, it.unread().stream().map(row -> rowShown(row, page)).toList()));
            // The figures named here, as what stopped carried them, and nothing a run is given sets
            // them.
            case ReaderDisposition.StoppedAtAFigure it -> switch (it.settledBy()) {
                case NOTHING_NAMED -> new ReportMessage.StoppedAtWhichNoOptionSets(
                        figuresSaid(it.figures(), page));
                case A_ROW_OR_A_RULE_AT_THE_POINT -> new ReportMessage.TheSearchStoppedAt(
                        figuresSaid(it.figures(), page));
                // The search did not look past the figure, so nothing says there is no row.
                case A_ROW_THAT_TELLS_THE_REWRITE_APART ->
                        new ReportMessage.StoppedBeforeARowThatTellsTheRewriteApart(
                                figuresSaid(it.figures(), page));
            };
            case ReaderDisposition.LookAtTheRule _ -> new ReportMessage.ReadTheRule();
            // Without the word for it. What the document calls a weakening is for a consumer keyed
            // on this report; a person reading a line is owed a sentence, and the words a build
            // matches on do not reach one (ASourceThatProducedNoObservationSaysSo).
            case ReaderDisposition.LookAtWhatTheMeasureWentWithout _ ->
                    new ReportMessage.ReadWhatTheMeasureWentWithout();
            case ReaderDisposition.LookAtWhyNothingWasMeasured it ->
                    ReasonProse.of(it.why()).clause();
            case ReaderDisposition.LookAtWhatShowedNoRow _ ->
                    new ReportMessage.ReadWhatWasTried();
            case ReaderDisposition.LookAtTheFork _ -> new ReportMessage.ReadTheFork();
            case ReaderDisposition.LookAtThisCompilersProof _ ->
                    new ReportMessage.ReadThisCompilersProof();
            case ReaderDisposition.ReconsiderWhatThisBehaviorNeedsToDistinguish _ ->
                    new ReportMessage.WeighWhatToTellApart();
            case ReaderDisposition.Settled _ -> new ReportMessage.NothingToDo();
        };
    }

    /**
     * Figures as a line says them: what each counts, then its name and what it stood at.
     *
     * <p>The name beside the words, because the words are for a reader and the name is what the
     * figure is declared as — the one a person asking this compiler's maintainers about it can be
     * found by.
     */
    private static String figuresSaid(List<Figure> figures, Page page) {
        return reasons(page, figures.stream().map(each -> page.say(figureSaid(each))).toList());
    }

    /**
     * The figures a reading stopped at, as a clause after the word for what stopped it, and
     * nothing where it stopped at none.
     *
     * <p>Said as the line naming what keeps a verdict open says them ({@link #figuresSaid}), so a
     * figure reads alike wherever a reader meets it. The word before it is coarser than the
     * figures: several of them stop a reading under one word, and which one a reader would raise is
     * what this adds.
     *
     * <p>Several figures are joined with "and at" rather than the semicolon that line uses: the
     * lines this ends a clause of separate what a question stands on with semicolons, and two
     * figures of one stop read there as two stops.
     */
    private static String imagesNotShownSaid(
            Optional<BlockReason.RelationShownOverARegion> leftOpen, Page page) {
        return leftOpen.map(BlockReason.RelationShownOverARegion::imagesNotShown)
                .filter(names -> !names.isEmpty())
                .map(names -> page.say(new ReportMessage.TheImageIsNotShown(
                        String.join(", ", names))))
                .orElse("");
    }

    /**
     * The numbers a relation settles by the terms' ends and no row is shown computed in, as the
     * line a question's stops are written in says them: each run by its ends, joined with "or".
     */
    private static String numbersNotShownComputedSaid(Optional<NumberRegion> numbers, Page page) {
        return numbers.map(region -> page.say(new ReportMessage.NoRowShownComputedIn(
                eitherOf(page, region.runs().stream().map(run -> {
                    List<String> ends = new ArrayList<>();
                    if (run.from() != null) {
                        ends.add(page.say(run.from().inclusive()
                                ? new ReportMessage.AtLeast(run.from().at().spelled())
                                : new ReportMessage.Above(run.from().at().spelled())));
                    }
                    if (run.to() != null) {
                        ends.add(page.say(run.to().inclusive()
                                ? new ReportMessage.AtMost(run.to().at().spelled())
                                : new ReportMessage.Below(run.to().at().spelled())));
                    }
                    return ends.isEmpty() ? page.say(new ReportMessage.OfAnySize())
                            : both(page, ends);
                }).toList())))).orElse("");
    }

    /** Things of which any one will do: {@code a or b or c}. */
    static String eitherOf(Page page, List<String> each) {
        return page.say(Joined.either(Joined.asWritten(each)));
    }

    /**
     * Where the numbers a relation settles by the terms' ends and no row is shown computed in lie,
     * as an entry of a question's {@code stopped} writes them: the runs they make, in order. Each
     * end is spelled exactly, and absent where the run has none.
     */
    public static void numbersNotShownComputed(ObjectNode into, NumberRegion numbers) {
        ArrayNode runs = into.putArray("numbersNotShownComputed");
        for (NumberRegion.Run each : numbers.runs()) {
            ObjectNode run = runs.addObject();
            if (each.from() != null) {
                ObjectNode from = run.putObject("from");
                from.put("at", each.from().at().spelled());
                from.put("inclusive", each.from().inclusive());
            }
            if (each.to() != null) {
                ObjectNode to = run.putObject("to");
                to.put("at", each.to().at().spelled());
                to.put("inclusive", each.to().inclusive());
            }
        }
    }

    private static Message stoppedAt(List<Figure> figures) {
        if (figures.isEmpty()) {
            return new ReportMessage.Nothing();
        }
        Message said = figureSaid(figures.getLast());
        for (int i = figures.size() - 2; i >= 0; i--) {
            said = new ReportMessage.AndAt(figureSaid(figures.get(i)), said);
        }
        return new ReportMessage.StoppedAt(said);
    }

    /** One figure as a line says it: what it counts, then its name and what it stood at. */
    private static Message figureSaid(Figure figure) {
        return new ReportMessage.FigureSaid(figure.countsSaid(), figure.name(), figure.most());
    }

    /** The values a row built and run got to the rule at, as the model writes them, beside a word
     *  saying not every value is shown to: what is shown, and that nothing else is. */
    private static Message shownReached(List<String> values) {
        return values.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.ShownReachedAt(Joined.listed(Joined.asWritten(values)));
    }

    /**
     * Where the runs of the rows tried for a reason stopped, as a clause after the word and the
     * figures, and nothing where no run stopped. Each place said as the line of a search that
     * composed no row says it ({@link GeneratedRows#stoppedAt}), so a place reads alike wherever
     * a reader meets it.
     */
    private static Message runsStoppedSaid(List<WhereARunStopped> stops, Page page) {
        return stops.isEmpty() ? new ReportMessage.Nothing()
                : new ReportMessage.AndTheRunsStoppedAt(GeneratedRows.placesStoppedAt(stops, page));
    }

    /**
     * The same figures in a document: each by the name it is declared as, under {@code figures},
     * and absent where there is none, so an entry with no {@code figures} is one that stopped at no
     * figure rather than one nobody asked.
     *
     * <p>Each name once. What a figure stood at is not written, so one figure met at two numbers is
     * one word here.
     */
    private static void figuresMet(ObjectNode into, List<Figure> figures) {
        if (!figures.isEmpty()) {
            ArrayNode out = into.putArray("figures");
            figures.stream().map(figure -> word(figure.name())).distinct().forEach(out::add);
        }
    }

    /**
     * What one subject is, as the document writes it.
     *
     * <p>A {@code switch} with no {@code default}, so a subject added later is a compile error here
     * rather than an entry a document quietly writes nothing about.
     *
     * <p>Every nested identity is spelled by whoever already spells it. A point is written as the
     * obligations are, an arm as the branch account is, a fork by what wrote it: none of them is
     * spelled a second way here, because a second spelling is a second thing to keep true and the
     * one a reader joins on would be whichever they happened to read.
     */
    private static PublishedSubject publishedSubject(Subject subject, DocumentSources sources,
                                                     PublishedRuleHandle.WhereARuleIs places) {
        return switch (subject) {
            case Subject.OfAModule it -> new PublishedSubject.OfAModule(it.module());
            case Subject.OfABehavior it -> new PublishedSubject.OfABehavior(it.behavior());
            case Subject.OfASource it -> new PublishedSubject.OfASource(it.source());
            // Named where the row has a name, and which of its behavior's rows in that source
            // where it has none: a row without a name says of itself that nothing outside this
            // compiler can address it by a number.
            case Subject.OfARow it -> switch (it.rowRef().identity()) {
                case RowIdentity.Named named -> new PublishedSubject.OfARow(it.rowRef().behavior(),
                        it.rowRef().source(), named.name(), null);
                case RowIdentity.Unnamed unnamed -> new PublishedSubject.OfARow(
                        it.rowRef().behavior(), it.rowRef().source(), null, unnamed.ordinal());
            };
            case Subject.AtASpelledPosition it ->
                    new PublishedSubject.AtASpelledPosition(it.behavior(), it.path());
            // Both spellings. The first is what an author recognises and the second is what tells
            // apart two positions that one spells alike.
            case Subject.AtAPosition it -> new PublishedSubject.AtAPosition(it.behavior(),
                    it.at().toString(), it.at().at().discriminated());
            case Subject.AtAnInput it ->
                    new PublishedSubject.AtAnInput(it.behavior(), it.at());
            case Subject.AtARule it -> {
                PartitionEvidence.Unanswered asked = new PartitionEvidence.Unanswered(it.question());
                ObjectNode id = JSON.createObjectNode();
                ruleId(id, asked.rule());
                // And what stopped the reading, in the words the questions themselves are written
                // under. What a reader does with this entry is read the rule and what stopped it,
                // and an entry naming neither is one that says what to do and hands over none of
                // the material to do it with.
                yield new PublishedSubject.AtARule(asked.at(), id,
                        PublishedRuleHandle.of(handle(asked.cited(), places), places),
                        ReportedReason.words(whyStanding(asked)).stream()
                                .map(AdequacyReport::word).toList());
            }
            // The line the rules drew, as this document identifies one wherever it names one, and
            // the words for it out of the same value.
            case Subject.AtABorder it -> {
                ObjectNode id = JSON.createObjectNode();
                boundaryLineId(id, it.line());
                yield new PublishedSubject.AtABorder(it.line().target().label(), id);
            }
            case Subject.AtAPoint it -> {
                ObjectNode id = JSON.createObjectNode();
                obligationId(id, it.point());
                yield new PublishedSubject.AtAPoint(id);
            }
            case Subject.AtAFork it -> {
                ObjectNode wrote = JSON.createObjectNode();
                writtenBy(wrote, it.fork().owner(), sources);
                yield new PublishedSubject.AtAFork(it.fork().module(), wrote,
                        it.fork().ordinal(), it.fork().lowered(), word(it.fork().kind()));
            }
            case Subject.AtAnArm it -> {
                ObjectNode id = JSON.createObjectNode();
                armId(id, it.arm(), sources);
                yield new PublishedSubject.AtAnArm(id);
            }
            case Subject.OfAMeasure it -> new PublishedSubject.OfAMeasure(it.module(),
                    it.behavior(), it.measure());
            case Subject.OfAnAxisMeasure it -> new PublishedSubject.OfAnAxisMeasure(it.module(),
                    it.behavior(), it.at().toString());
            case Subject.OfAReplacement it -> {
                ObjectNode id = JSON.createObjectNode();
                obligationId(id, it.obligation(), sources);
                yield new PublishedSubject.OfAReplacement(it.module(), id);
            }
        };
    }

    /**
     * The published word for one thing keeping the verdict open.
     *
     * <p>Here rather than inside the writer, so that the words are a vocabulary and not a set of
     * literals spelled where they happen to be printed. What is written and what the schema allows
     * were kept in step by hand until this — the check that holds every other enumerated field of
     * the document against its enum had nothing to be pointed at.
     *
     * <p>A {@code switch} with no {@code default}, so an opening added later has to be given a
     * word; the word has to be one of {@link AdequacyOpeningWord}, which the schema is held
     * against. An opening that is a measure going without something writes that weakening's own
     * word instead, for the reason {@link AdequacyOpeningWord} gives.
     */
    static PublishedOpening.Kind kindOf(AdequacyUncertainty opening) {
        return switch (opening) {
            case AdequacyUncertainty.ByWeakening it ->
                    new PublishedOpening.Kind.AWeakening(vocabularyOf(it.cause()));
            case AdequacyUncertainty.NotMeasured _ ->
                    new PublishedOpening.Kind.AnOpening(AdequacyOpeningWord.NOT_MEASURED);
            // Two words for the two gaps, rather than one word and a reason beside it. Which of
            // them it was is what a reader acts on and what the sensitivity is read from, so it is
            // the kind: a value read for the point that did not come back, and a composing this
            // compiler declined to do, are not one kind of news.
            case AdequacyUncertainty.ShowingStopped it ->
                    new PublishedOpening.Kind.AnOpening(switch (it.by()) {
                        case EstablishmentGap.Observation _ ->
                                AdequacyOpeningWord.SHOWING_STOPPED;
                        case EstablishmentGap.Composition _ ->
                                AdequacyOpeningWord.NOTHING_WAS_COMPOSED;
                    });
            case AdequacyUncertainty.NothingShowedARowCanBeWritten _ ->
                    new PublishedOpening.Kind.AnOpening(AdequacyOpeningWord.NOTHING_SHOWED_IT);
            case AdequacyUncertainty.TheWayThereMayStop _ ->
                    new PublishedOpening.Kind.AnOpening(AdequacyOpeningWord.THE_WAY_THERE_MAY_STOP);
            case AdequacyUncertainty.EveryRowReachesAnUnreachable _ ->
                    new PublishedOpening.Kind.AnOpening(
                            AdequacyOpeningWord.EVERY_ROW_REACHES_AN_UNREACHABLE);
        };
    }

    /**
     * The one handle this document sends a reader to a rule by, out of everywhere it was offered.
     *
     * <p>Chosen where the choosing is decided and not here. A rule found by two readers has a
     * handle from each, the schema has room for one, and which one is a decision about what a
     * reader is shown rather than about which reader a walk reached first.
     */
    private static RuleCitation handle(Set<RuleCitation> offered,
                                       PublishedRuleHandle.WhereARuleIs places) {
        return PublicationOrders.handleFor(offered, places)
                .orElseThrow(() -> new IllegalStateException(
                        "a rule a reader is sent to is one some reader said how to find"));
    }

    /** What a document calls one of them, whichever of the two vocabularies it comes from. */
    private static String kindWord(PublishedOpening.Kind kind) {
        return switch (kind) {
            case PublishedOpening.Kind.AWeakening it -> word(it.said());
            case PublishedOpening.Kind.AnOpening it -> word(it.said());
        };
    }

    /**
     * One weakening, as a word a consumer can count and match against the next run.
     *
     * <p>A {@code switch} with no {@code default}: an arm added is a compile error here rather than
     * a fact that quietly stops being said. What each arm is about is written where the document
     * already names that thing — a rule, a position, a row — so this says which kind it is and does
     * not restate the subject.
     */
    public static WeakeningWord wordFor(Weakening weakening) {
        return switch (weakening) {
            // Its own vocabulary, which is the observation codes. Asking this to spell it a second
            // way would be a second set of words for one fact.
            case Weakening.ObservationIncomplete _ ->
                    throw new IllegalArgumentException("an observation writes its own code");
            case Weakening.OutputCasesUnreadable _ -> WeakeningWord.OUTPUT_CASES_UNREADABLE;
            case Weakening.InputCasesUnreadable _ -> WeakeningWord.INPUT_CASES_UNREADABLE;
            // Read through to what the reading met. Both of these leave a point undecided and a
            // reader acts on them differently, so a projection that answered one word for the pair
            // would take the difference back out one step after the reading carried it here.
            case Weakening.BorderValueUnreadable it -> switch (it.why()) {
                case ReadingGap.Observation _ -> WeakeningWord.BORDER_VALUE_UNREADABLE;
                case ReadingGap.NoValue _ -> WeakeningWord.BORDER_VALUE_ABSENT;
                // One word, and the reason underneath keeps which of the two it was. A position
                // that was read and holds nothing is news about the row; neither of these is, and a
                // reader weighing the document acts on both the same way.
                case ReadingGap.CouldNotWalk _, ReadingGap.CouldNotReadRow _,
                     ReadingGap.KeysNotTold _, ReadingGap.SamenessNotTold _ ->
                        WeakeningWord.BORDER_OBSERVATION_UNAVAILABLE;
                // The value was read and whether the run got to it through that element was not:
                // no news about the row either, and acted on the same way.
                case ReadingGap.ReachNotRead _ -> WeakeningWord.BORDER_OBSERVATION_UNAVAILABLE;
                // The value was read and the row stands at the point under what the cases were
                // said as; which of them it is in is what nobody worked out, which is no news
                // about the row either.
                case ReadingGap.CasesNotWorkedOut _ ->
                        WeakeningWord.BORDER_OBSERVATION_UNAVAILABLE;
                // Every value was read here, so it is not that word: what stopped is the
                // arithmetic. Both ways of that are one word, and the run sensitivity beside it
                // says which.
                case ReadingGap.CouldNotWorkOut _ -> WeakeningWord.BORDER_VALUE_NOT_WORKED_OUT;
            };
            // Beside those and not among them: what the readings that were made came to is above,
            // and this is the readings nobody made.
            case Weakening.BorderReadingsNotExhausted _ ->
                    WeakeningWord.BORDER_READINGS_NOT_EXHAUSTED;
            // A word for each thing that stood in the way, because what to do about them differs.
            // Which it is is the fact's own answer, asked here rather than read off whichever list
            // it arrived in.
            case Weakening.ABorderNotHeldAgainstTheLinesBesideIt it -> switch (it.why()) {
                case THE_ROWS_ARE_ALL_ON_ONE_SIDE ->
                        WeakeningWord.A_BORDERS_ROWS_ARE_ALL_ON_ONE_SIDE;
                case NOTHING_WATCHED_THE_RUNS -> WeakeningWord.A_BORDERS_RUN_NOT_WATCHED;
                case NO_REACHABLE_DISTINGUISHER ->
                        WeakeningWord.NO_REACHABLE_DISTINGUISHER_FOR_A_BORDER;
                case ARITHMETIC_COULD_NOT_HOLD_A_FAMILY_MEMBER ->
                        WeakeningWord.A_BORDERS_FAULT_FAMILY_NOT_WORKED_OUT;
            };
            // Whether a row is owed here at all, which the arithmetic gave out on before any row
            // was read against it — apart from `BorderValueUnreadable`, which is a row's value once
            // a line already known to ask for one.
            case Weakening.ItemsPlaceNotWorkedOut _ -> WeakeningWord.ITEMS_PLACE_NOT_WORKED_OUT;
            case Weakening.AWeightNotDecided _ -> WeakeningWord.A_WEIGHT_NOT_DECIDED;
            case Weakening.AReadingNotTiedToItsLine _ ->
                    WeakeningWord.A_READING_NOT_TIED_TO_ITS_LINE;
            case Weakening.ModelReadingIncomplete it -> switch (it.cause()) {
                case ClosureGap.PositionNotReachedInto _ ->
                        WeakeningWord.POSITION_NOT_READ;
                // Two words for the one gap, because a reader acts on them differently: a question
                // about a subject wants an answer to that question, and a rule nothing classified
                // wants this compiler to read further. Which of the two it is, is what the question
                // is, asked of it here rather than read off which list it arrived in.
                case ClosureGap.QuestionUnanswered one -> switch (one.question()) {
                    case StandingQuestion.Exact _ ->
                            WeakeningWord.QUESTION_UNANSWERED;
                    // Both are this compiler not having read far enough, which is the one thing
                    // this word says and the one thing a build held to it acts on. Which of them
                    // it is, is what the question beside it says.
                    case StandingQuestion.BoundaryUndetermined _,
                         StandingQuestion.NothingClassifiesIt _,
                         StandingQuestion.RegionUndetermined _ ->
                            WeakeningWord.RULE_UNREAD;
                };
                case ClosureGap.RulesNotReached _ ->
                        WeakeningWord.RULES_NOT_REACHED;
                // The same word as a rule nothing classified, and the same news: this compiler did
                // not read far enough. Which clause of the rule it stopped in is what the finding
                // at the position says, and is not what this word promises.
                case ClosureGap.LineNotDerived _ -> WeakeningWord.RULE_UNREAD;
            };
            case Weakening.BodyNotInEvaluation _ -> WeakeningWord.BODY_NOT_IN_EVALUATION;
            case Weakening.BehaviorToBeChangedFirst _ -> WeakeningWord.BEHAVIOR_TO_BE_CHANGED_FIRST;
            case Weakening.BoundaryNotDerived _ -> WeakeningWord.BEHAVIOR_BOUNDARY_NOT_DERIVED;
            case Weakening.InputNotRead _ -> WeakeningWord.BEHAVIOR_INPUT_NOT_READ;
            case Weakening.PairSpaceTruncated _ -> WeakeningWord.PAIR_SPACE_TRUNCATED;
            case Weakening.MeetingsNotWalked _ -> WeakeningWord.MEETINGS_NOT_WALKED;
            case Weakening.MeetingsNotJoined _ -> WeakeningWord.MEETINGS_NOT_JOINED;
            case Weakening.ProofContradicted _, Weakening.ProofOfAWayContradicted _ ->
                    WeakeningWord.PROOF_CONTRADICTED;
            case Weakening.ArmsUnsettled _ -> WeakeningWord.ARMS_UNSETTLED;
            // One word for the three shortfalls the reading can meet. A consumer acts on all of
            // them the same way — a rule nothing was seen taking may be where an unplaced row went
            // — and which of them it was is the reason the fact carries.
            case Weakening.DecisionOfRowUnreadable _ -> WeakeningWord.DECISION_OF_ROW_UNREADABLE;
            case Weakening.DecisionRunNotWatched _ -> WeakeningWord.DECISION_RUN_NOT_WATCHED;
            // What stopped the reading is the figure beside it. One word, because what a consumer
            // acts on is that the rules are not known — which figure it was is this compiler's
            // policy and travels as the reason.
            case Weakening.DecisionReadingIncomplete _ -> WeakeningWord.DECISION_NOT_FULLY_READ;
            case Weakening.DecisionRuleReadShort _ -> WeakeningWord.DECISION_RULE_READ_SHORT;
            case Weakening.KeyedOverwriteCasesUnmeasured _ ->
                    WeakeningWord.KEYED_OVERWRITE_CASES_UNMEASURED;
            case Weakening.ReachableNodeCasesUnmeasured _ ->
                    WeakeningWord.REACHABLE_NODE_CASES_UNMEASURED;
            case Weakening.RewriteUndecided _ -> WeakeningWord.REWRITE_UNDECIDED;
        };
    }

    /**
     * What a document calls a status, which is not what the compiler calls it.
     *
     * <p>The schema's word for a measure with no number is {@code unavailable}, and which of the two
     * kinds it is, is what the {@code reason} beside it says (spec §example-report-vocabulary). Written
     * out here rather than taken off the enum's own name, so that naming a state inside the compiler
     * is never a change to what a document says. The last time these two were the same string, a
     * field of the schema was whatever the enum happened to be called that week.
     */
    public static String wire(MeasurementStatus status) {
        return switch (status) {
            case COMPLETE -> "complete";
            case PARTIAL -> "partial";
            case NOT_APPLICABLE, NOT_MEASURED -> "unavailable";
        };
    }

    /** What a document calls a ground a row can be written at a point on. Written out for the same
     *  reason as the status above: widening what a consumer must handle is a decision about the
     *  contract, and renaming a constant is a decision about the compiler. Taken off the name, the
     *  second would silently be the first. */
    public static String wire(ItemAssessment.WritabilityEvidence.Ground ground) {
        return switch (ground) {
            case IT_IS_PROVED -> "it_is_proved";
            case A_ROW_IS_AT_IT -> "a_row_is_at_it";
            case A_VALUE_WAS_BUILT -> "a_value_was_built";
        };
    }

    /**
     * How an account treats one obligation, in the document's word for it.
     *
     * <p>Exhaustive, so a state added to {@link ObligationDisposition} arrives here as a compile
     * error rather than as an obligation the document has no word for.
     */
    public static String wire(ObligationDisposition disposition) {
        return switch (disposition) {
            case ObligationDisposition.Met _ -> "met";
            case ObligationDisposition.Unmet _ -> "unmet";
            case ObligationDisposition.Refuted _ -> "refuted";
            case ObligationDisposition.Undecided _ -> "undecided";
        };
    }

    /**
     * Which question about an obligation nothing answered, likewise exhaustive.
     *
     * <p>The question and not what it is open on. What left it open is said in the sentence under
     * the point, where a reader can act on it; a document keys on which question stands, and the
     * two halves of one question are one word here because a consumer asking "is whether a row is
     * there open" is asking one thing.
     */
    public static String wire(ObligationDisposition.Uncertainty question) {
        return switch (question) {
            case ObligationDisposition.Uncertainty.WhetherARowIsThere _ ->
                    "whether_a_row_is_at_it";
            case ObligationDisposition.Uncertainty.WhetherARowCanBeWritten _ ->
                    "whether_a_row_can_be_written";
        };
    }

    /**
     * How the arm account treats one arm, in the document's word for it.
     *
     * <p>Its own words beside {@link #wire(ObligationDisposition)} although three of the four are
     * spelled the same. The two accounts answer for different things and are told apart by what
     * takes something out of the count, so a word shared between them would be one string standing
     * for two propositions the day either account grows a state.
     */
    public static String wire(ArmDisposition disposition) {
        return switch (disposition) {
            case MET -> "met";
            case UNMET -> "unmet";
            case UNDECIDED -> "undecided";
            case NOT_COUNTED -> "not_counted";
        };
    }

    /** Why the arm account leaves an arm out, likewise exhaustive. */
    public static String wire(ArmExclusion because) {
        return switch (because) {
            case ArmExclusion.OccurrencesNotToldApart _ -> "occurrences_not_told_apart";
        };
    }

    /** What settles which rule one occurrence of a fork decides by, as a word. An arm out of the
     *  count is the third of these, so all three are reachable in a document. */
    public static String wire(DecidedBy decided) {
        return switch (decided) {
            case DecidedBy.ByTheDeclaration _ -> "the_declaration";
            case DecidedBy.BySupplied _ -> "the_caller";
            case DecidedBy.NotSaid _ -> "not_said";
        };
    }

    /** Case names, in the order this compiler shows a set of names in. The sets these come from keep
     * the order the rows happened to arrive in, which is a fact about a run and not about the model,
     * and two reports that put the cases differently cannot be compared. Asked of the names rather
     * than of their spellings, so that two modules declaring one spelling are still told apart
     * somewhere and not left in whichever order they arrived. */
    private static void names(ArrayNode into, Set<TypeSymbol> cases) {
        CanonicalNameOrder.shown(cases).stream().map(TypeSymbol::name).forEach(into::add);
    }
}
