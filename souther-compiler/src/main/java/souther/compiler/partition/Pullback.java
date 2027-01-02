package souther.compiler.partition;

import net.unit8.notation199x.pattern.CodePoints;

import souther.compiler.abort.AbortKind;
import souther.compiler.abort.GetsPast;
import souther.compiler.check.ARecursion;
import souther.compiler.check.ARowsRun;
import souther.compiler.check.AddsWhatItDoesNotHold;
import souther.compiler.check.InvariantChecker;
import souther.compiler.check.Scope;
import souther.compiler.check.AffineForms;
import souther.compiler.check.FoldedValue;
import souther.compiler.check.ScopeStep;
import souther.compiler.check.ValueStanding;
import souther.compiler.check.WalkElements;
import souther.compiler.check.AnOperationApplied;
import souther.compiler.check.BehaviorAnswers;
import souther.compiler.check.BooleanMeaning;
import souther.compiler.check.CalledBody;
import souther.compiler.check.Carrier;
import souther.compiler.check.BoundOperationFacts;
import souther.compiler.check.Choice;
import souther.compiler.check.ComparisonClaim;
import souther.compiler.check.ConstantComparison;
import souther.compiler.check.CallArguments;
import souther.compiler.check.ClausesInOrder;
import souther.compiler.check.ClosureUses;
import souther.compiler.check.DateMonthMoves;
import souther.compiler.check.DateShifts;
import souther.compiler.check.DeclarationAccess;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.DeclaredArgument;
import souther.compiler.check.DeclaredBounds;
import souther.compiler.check.DefaultBoundOperationFacts;
import souther.compiler.check.ElementAnswer;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.ElementsWrittenOut;
import souther.compiler.check.Extreme;
import souther.compiler.check.KeyedAccumulation;
import souther.compiler.check.LawAtACall;
import souther.compiler.check.Location;
import souther.compiler.check.NonAffineOperation;
import souther.compiler.check.NumericMeasures;
import souther.compiler.check.QuotientByAValue;
import souther.compiler.check.RecursionOverAList;
import souther.compiler.check.RecursionOverATree;
import souther.compiler.check.RemainderOfAShiftedValue;
import souther.compiler.check.RoundedToAWholeNumber;
import souther.compiler.check.SeededWalk;
import souther.compiler.check.PredicateStatement;
import souther.compiler.check.StatedComparison;
import souther.compiler.check.StringPredicates;
import souther.compiler.check.Symbols;
import souther.compiler.check.TheSignOfAnOrder;
import souther.compiler.check.TypeOps;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeView;
import souther.compiler.check.ContainerSizesUnderAWitness;
import souther.compiler.check.WhatARunMayEndFor;
import souther.compiler.check.WholeRounding;
import souther.compiler.check.WholeUnitsBetween;
import souther.compiler.collect.EachOnce;
import souther.compiler.core.ACopyOfAnApplication;
import souther.compiler.core.Core;
import souther.compiler.core.EnteredArm;
import souther.compiler.core.Evaluated;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.check.AnIndexedMap;
import souther.compiler.inputs.CaseCompared;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.ComparedNumber;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.HeldIn;
import souther.compiler.inputs.ElementComputation;
import souther.compiler.inputs.ElementKey;
import souther.compiler.inputs.ElementProjection;
import souther.compiler.inputs.ElementValue;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.ElementsMet;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputNumber;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.InputTruth;
import souther.compiler.inputs.MadeFrom;
import souther.compiler.inputs.NameMet;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.OnePerElement;
import souther.compiler.inputs.ReadMeaning;
import souther.compiler.inputs.ReadingQuestion;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.inputs.ValuesAt;
import souther.compiler.inputs.ValuesHeld;
import souther.compiler.inputs.WhatAConstructionAsks;
import souther.compiler.inputs.WhatARelationLeavesUndivided;
import souther.compiler.inputs.WrittenOutElements;
import souther.compiler.meaning.AlikeUnderAValue;
import souther.compiler.meaning.Conclusion;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.ReadThroughNames;
import souther.compiler.meaning.Derivation;
import souther.compiler.meaning.FormsReadApart;
import souther.compiler.meaning.GivenTotals;
import souther.compiler.meaning.Derivation.ALawJoinsWithoutWhatImpliesAnother.Disjunct;
import souther.compiler.meaning.HowTheElementsAreAsked;
import souther.compiler.meaning.PartedString;
import souther.compiler.meaning.PieceDemand;
import souther.compiler.meaning.PieceWitness;
import souther.compiler.meaning.MeaningsOfABody.Meaning;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.PositionsAStatementReads.ReadSubject;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.meaning.Spelling;
import souther.compiler.meaning.StatementReading;
import souther.compiler.meaning.StringsLanguage;
import souther.compiler.meaning.TruthTable;
import souther.compiler.meaning.WhereAnApplicationIsMade;
import souther.compiler.meaning.WhichCase;
import souther.compiler.meaning.ValueIdentity;
import souther.compiler.meaning.WhyUnread;
import souther.compiler.meaning.WrittenOfANode;
import souther.compiler.meaning.ACarriedValue;
import souther.compiler.numeric.CalendarMonths;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.MonthMoveCases;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.numeric.WholeForm;
import souther.compiler.partition.ReadingState.Bindings;
import souther.compiler.partition.ReadingState.Compared;
import souther.compiler.partition.ReadingState.Members;
import souther.compiler.partition.ReadingState.NoPartOfAReading;
import souther.compiler.partition.ReadingState.NoPartOfAReading.Why;
import souther.compiler.partition.ReadingState.Restore;
import souther.compiler.partition.ReadingState.Scoped;
import souther.compiler.partition.ReadingState.Layers;
import souther.compiler.regex.StringsByTheirPieces;
import souther.compiler.semantics.AnswerAspect;
import souther.compiler.semantics.BuiltFrom;
import souther.compiler.semantics.CaseMapping;
import souther.compiler.semantics.CodePointClass;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.semantics.ElementLineage;
import souther.compiler.semantics.HowAClosureIsApplied;
import souther.compiler.semantics.LawArguments;
import souther.compiler.semantics.LawNumber;
import souther.compiler.semantics.LawProposition;
import souther.compiler.semantics.LawSubject;
import souther.compiler.semantics.MapPart;
import souther.compiler.semantics.OperationLaw;
import souther.compiler.semantics.PieceOfAnElement;
import souther.compiler.semantics.ResultRange;
import souther.compiler.semantics.SideAnswered;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.semantics.TakenAs;
import souther.compiler.semantics.Unsayable;
import souther.compiler.semantics.WhereAnOperatorAnswers;
import souther.compiler.types.ACallOfAnOperation;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.BinOp;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;
import souther.compiler.values.Operand;
import souther.compiler.values.Value;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.SequencedSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * What a condition states about the subjects it is finally about, read off the tree where the
 * language's operations stand.
 *
 * <p>The one reading of what a condition means. What is asked of a value the body derived — that it
 * holds, that it holds anything, that it holds a value — is carried back through how the value was
 * derived, one step at a time, to a question about a position of the input; and a step is taken only
 * where the construct's own semantics or a law the library declares makes the two questions one.
 * Where none does, the part is left as unread and says why ({@link Proposition.Unread}), and nothing
 * past it is guessed.
 *
 * <p><b>The steps.</b> A name or a {@code let} is what it stands for. A denial asks the other way
 * round. A conjunction, a disjunction, an {@code if} and a {@code match} are what their parts state,
 * joined the way the construct joins them. A size held against a number that parts nought from every
 * size above it asks whether the container holds anything ({@link AnEmptinessCheck#checked}).
 * An operation's answer comes out as its law says of its arguments ({@link OperationLaw}): a filter
 * holds something where some element was kept, a take where it was asked for some and handed some,
 * and how many a filter keeps is how many elements its closure holds of. What is left is a
 * comparison, a truth, a case or a value being there at a subject a row controls — the parts a
 * proposition is made of.
 *
 * <p><b>Each step is a {@link Derivation}.</b> What is built here is how the condition was read, a
 * rule at a time; what it states is what that concludes, worked out once at the end. So nothing here
 * writes a proposition, and a step that is no rule of the set has nowhere to be written.
 *
 * <p>Each part is kept with the expression it was read off, in the order it was met ({@link Leaf}),
 * so a reader asking what a fork turns on and a reader sending an author to a part have what they
 * need without reading the condition a second time.
 */
final class Pullback {

    /**
     * A part of what a condition states, and the expression it was read off, where it stands.
     *
     * @param part what the part states, the way round it was met
     * @param from the expression, read in the names that hold where it stands
     * @param step how it was read, which says where its values come from
     */
    record Leaf(Proposition part, Denotation from, Derivation step) {}

    /**
     * What a condition states, how that was derived, and the parts it was read from.
     *
     * <p>What it states is held. The parts are worked out for a reader that asks them, off what the
     * reading was left with: each reading holds the parts it met itself, and every condition read
     * holding all of its own again would hold a part once for every condition it is a part of.
     */
    static final class Pulled {

        private final Meaning meaning;
        private final WhatWasLeft left;
        /** Whether this is what is told of the lines, where that differs from what is told of
         *  rows ({@link Conclusion#drawingLines}). */
        private final boolean ofTheLines;
        private final Pulled forTheLines;
        private final Function<Relation, UndividedByARelation.Working> workingOfRelation;
        /** Whether the meaning names where the condition stands
         *  ({@link Conclusion#namesWhereItStands}), which here is nowhere. */
        private final boolean namesWhereItStands;

        /**
         * What a condition states, no rule having told what a run works out in getting to it.
         *
         * @param meaning     what holds where the condition does, and how it was read a rule at a
         *                    time
         * @param left        what the reading was left with, which the parts are among
         * @param ofTheLines  whether this is what a reader of the lines alone is told
         * @param forTheLines what the condition states for a reader of the lines it draws, where
         *                    that differs from what a reader of rows is told
         *                    ({@link Derivation.LinesWithoutRows}), and null where it does not
         * @param namesWhereItStands whether {@code meaning} names where the condition stands
         */
        private Pulled(Meaning meaning, WhatWasLeft left, boolean ofTheLines, Pulled forTheLines,
                       boolean namesWhereItStands) {
            this(meaning, left, ofTheLines, forTheLines, namesWhereItStands, null);
        }

        /**
         * @param workingOfRelation what a run works out in getting to each relation the rule that
         *                          read the condition told the working of; null where it told none
         */
        private Pulled(Meaning meaning, WhatWasLeft left, boolean ofTheLines, Pulled forTheLines,
                       boolean namesWhereItStands,
                       Function<Relation, UndividedByARelation.Working> workingOfRelation) {
            this.meaning = meaning;
            this.left = left;
            this.ofTheLines = ofTheLines;
            this.forTheLines = forTheLines;
            this.workingOfRelation = workingOfRelation;
            this.namesWhereItStands = namesWhereItStands;
        }

        /** What a run works out in getting to {@code relation}, which the rule that read the
         *  condition told of it, or null where it told none. */
        Function<Relation, UndividedByARelation.Working> workingOfRelation() {
            return workingOfRelation == null ? _ -> null : workingOfRelation;
        }

        private Pulled withWorkingOfRelation(
                Function<Relation, UndividedByARelation.Working> working) {
            return new Pulled(meaning, left, ofTheLines,
                    forTheLines == null ? null : forTheLines.withWorkingOfRelation(working),
                    namesWhereItStands, working);
        }

        /** What the condition states as a reader of the lines it draws is told: the same pull
         *  where the lines drawn and the rows asked are one reading. Where they are two, the
         *  statement is where lines may be and no more ({@link Derivation.LinesWithoutRows}):
         *  only a reader of lines asks it. */
        Pulled forTheLines() {
            return forTheLines == null ? this : forTheLines;
        }

        private Pulled withTheLines(Pulled lines) {
            return new Pulled(meaning, left, ofTheLines, lines, namesWhereItStands);
        }

        Meaning meaning() {
            return meaning;
        }

        /** What the condition means standing at {@code construct}: the same, with each part
         *  nothing read named as one of that construct's. */
        Meaning meaningAt(Optional<ModelOccurrence> construct) {
            return namesWhereItStands
                    ? concluding(construct).meaningOf(meaning.how()) : meaning;
        }

        /** A concluding of this condition at {@code where}, for whoever this is told. */
        private Conclusion concluding(Optional<ModelOccurrence> where) {
            Conclusion rows = new Conclusion(where, left.trying());
            return ofTheLines ? rows.drawingLines(meaning.how()) : rows;
        }

        /**
         * Every part met, as what the condition concludes it came to, in the order they were met.
         *
         * <p>A part is a step the condition is derived by. A step met by a rule that was not kept
         * is in no derivation concluded here, so whatever was met on the way, the parts are the
         * derivation's own. A part met twice is one part.
         */
        List<Leaf> leaves() {
            List<Met> parts = left.parts();
            if (parts.isEmpty()) {
                return List.of();
            }
            Conclusion conclusion = concluding(Optional.empty());
            Map<Derivation, Proposition> steps = conclusion.everyStepOf(meaning.how());
            List<Leaf> leaves = new ArrayList<>();
            for (Met each : parts) {
                Proposition part = steps.get(each.step());
                if (part == null) {
                    continue;
                }
                Proposition concluded = conclusion.atOneValueEach(part);
                if (!(concluded instanceof Proposition.Always)) {
                    leaves.add(new Leaf(concluded, each.off().from(), each.step()));
                }
            }
            return Collections.unmodifiableList(leaves);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Pulled pulled && meaning.equals(pulled.meaning)
                    && leaves().equals(pulled.leaves())
                    && Objects.equals(forTheLines, pulled.forTheLines);
        }

        @Override
        public int hashCode() {
            return Objects.hash(meaning, forTheLines);
        }

        @Override
        public String toString() {
            return "Pulled[meaning=" + meaning + "]";
        }

        /** What holds where the condition does. */
        Proposition proposition() {
            return meaning.states();
        }

        /**
         * The parts the truth of {@link #proposition} turns on, each with where it was read off.
         *
         * <p>Read off the proposition and not off the parts met. A part a choice left out — an arm
         * of an {@code if} whose condition always fails, a conjunct beside one that never holds —
         * was met and turns nothing; and a part that comes out the same whatever the input is an
         * answer and not a question. Some element meeting a part turns on that part, and on whether
         * there is an element only through it: what no element decides was taken out of the
         * quantifier where it was made, so the container is a part wherever it is one.
         *
         * <p>One expression stating one part is one part, however many times it was met: a closure
         * read on each of its applications meets the same comparison once on each, and an author
         * wrote it once.
         *
         * <p>Gathered for whoever asks and not kept, as {@link #leaves} is.
         */
        List<Leaf> turnsOn() {
            Set<Spelling> parts = new HashSet<>();
            partsOf(proposition(), parts);
            List<Leaf> out = new ArrayList<>();
            Map<Core, Set<Spelling>> kept = new IdentityHashMap<>();
            for (Leaf leaf : leaves()) {
                if (parts.contains(leaf.part().spelling()) && kept
                        .computeIfAbsent(leaf.from().value(), _ -> new HashSet<>())
                        .add(leaf.part().spelling())) {
                    out.add(leaf);
                }
            }
            return List.copyOf(out);
        }

        /** The spelling of each part {@code stated} turns on, either way round, into {@code into}. */
        static void partsOf(Proposition stated, Set<Spelling> into) {
            StatementReading.<Boolean>over((each, again) -> partsAt(each, into, again))
                    .read(stated);
        }

        private static boolean partsAt(Proposition stated, Set<Spelling> into,
                                       StatementReading<Boolean> again) {
            switch (stated) {
                case Proposition.Always _ -> { }
                case Proposition.Unread unread when unread.fixed() -> { }
                case Proposition.All _, Proposition.Any _, Proposition.OnAnApplication _,
                     Proposition.SoManyHold _, Proposition.Some _, Proposition.OfTheWays _,
                     Proposition.WhereItAnswers _ -> stated.eachPart(again);
                case Proposition.Unread _, Proposition.Compared _, Proposition.Truth _,
                     Proposition.InCases _, Proposition.Present _, Proposition.InTheStrings _,
                     Proposition.SameValue _,                     Proposition.StringInside _, Proposition.LastToHold _,
                     Proposition.Carried _, Proposition.SomeReachable _ -> {
                    into.add(stated.spelling());
                    into.add(stated.deniedSpelling());
                }
            }
            return true;
        }
    }

    /** What a reader met, in the order it met it: a part it read, or a reading it was handed. */
    sealed interface Left {}

    /** A step a part was read at, and where it was read off. */
    private record Met(Derivation step, ReadOff off) implements Left {}

    /** A reading taken for what stands at {@code there}, whose parts are met there. Held and not
     *  opened: whoever asks for what was met goes into it ({@link Everything}). */
    private record Taken(AReading reading, Denotation there) implements Left {}

    /**
     * Everything a reading was left with, its own and what the readings it took were left with.
     *
     * <p>The one going into the readings taken. Each is gone into once for each place it was taken
     * for, however many of the readings on the way down took it for that place, so a reading used
     * twice at every step down is no more work than the readings there are.
     */
    private static final class Everything {

        /** The parts met, each once, in the order they were met. */
        private final EachOnce<Met> parts = new EachOnce<>();
        /** The call each count was read off, the one nearest what is asked where there are two. */
        private final Map<Quantity.HowMany, Core> readOff;
        private final Map<AReading, EachOnce<Denotation>> entered = new IdentityHashMap<>();

        /** What a reader was left with that met {@code left} and read counts off the calls
         *  {@code own}. */
        Everything(List<Left> left, Map<Quantity.HowMany, Core> own) {
            readOff = new LinkedHashMap<>(own);
            for (Left each : left) {
                switch (each) {
                    case Met part -> parts.add(part);
                    case Taken(AReading reading, Denotation there) -> into(reading, there);
                }
            }
        }

        private void into(AReading reading, Denotation there) {
            if (!entered.computeIfAbsent(reading, _ -> new EachOnce<>()).add(there)) {
                return;
            }
            reading.left.readOff().forEach(readOff::putIfAbsent);
            for (Left each : reading.left.met()) {
                switch (each) {
                    case Met part -> {
                        ReadOff off = part.off().standingAt(reading.itself, there);
                        parts.add(off == part.off() ? part : new Met(part.step(), off));
                    }
                    case Taken(AReading under, Denotation at) ->
                            into(under, at == reading.itself ? there : at);
                }
            }
        }
    }

    /**
     * What a reader was left with, as it holds it: what it met itself, the readings it took, and
     * the calls it read counts off. Gone through by whoever asks, and held by nobody gone through.
     *
     * @param met     what it met, each once
     * @param readOff the call each count of elements it read itself was read off
     * @param apart   the expression whose own statement is no part of what is asked, or null
     *                where every part is
     * @param trying  what the steps read come to, as the input keeps it
     *                ({@link KeptByTheInput#trying})
     */
    private record WhatWasLeft(List<Left> met, Map<Quantity.HowMany, Core> readOff,
                               Denotation apart, Conclusion trying) {

        /** The parts met, each once, in the order they were met. */
        List<Met> parts() {
            List<Met> all = new Everything(met, Map.of()).parts.inOrder();
            return apart == null ? all : all.stream()
                    .flatMap(each -> each.off().askedByNobodyAt(apart)
                            .map(off -> new Met(each.step(), off)).stream())
                    .toList();
        }

        /** The call each count of elements was read off ({@link #readOff}). */
        Map<Quantity.HowMany, Core> everyCountReadOff() {
            return Collections.unmodifiableMap(new Everything(met, readOff).readOff);
        }
    }

    /** What this was left with so far, but for what {@code apart}, where it is not null, states
     *  itself. */
    private WhatWasLeft left(Denotation apart) {
        return new WhatWasLeft(EachOnce.of(met), readOff.isEmpty() ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(readOff)), apart, trying);
    }

    /**
     * Where a part was read off.
     *
     * @param from  the expression it was read off, or the one that asked about it where one did
     * @param value the value it was read of, or null where that is {@code from} itself
     */
    private record ReadOff(Denotation from, Denotation value) {

        /** This, where what was read as {@code itself} stands at {@code there}. */
        ReadOff standingAt(Denotation itself, Denotation there) {
            return from == itself ? new ReadOff(there, value) : this;
        }

        /** This, asked by nobody at {@code itself}: read off the value alone, or off nothing
         *  where it is the statement of {@code itself} and of no part of it. */
        Optional<ReadOff> askedByNobodyAt(Denotation itself) {
            return from != itself ? Optional.of(this)
                    : Optional.ofNullable(value).map(of -> new ReadOff(of, null));
        }
    }

    /**
     * The state of a reading that readings kept to be taken again depend on and leave alone, made
     * of the parts the fields below are. Declared before them, which are made from it.
     */
    @NoPartOfAReading(Why.STATE)
    private final ReadingState state = new ReadingState();

    @NoPartOfAReading(Why.FIXED)
    private final InputReading read;
    /**
     * Which elements the names free in the innermost call being read about its own elements stood
     * for — the expression read, outside every such call. A part is told only these: a name the
     * call's closures bind is the element the call goes over, its own, and stands at the element's
     * position untold, so that a name told there is always one given from outside
     * ({@link #inTheScopeOf}).
     */
    private final Scoped<ElementsNamed> freeInTheScope = state.setting(Compared.BY_VALUE);
    /** Which elements the names free in the expression read stood for ({@link #pulled}). */
    @NoPartOfAReading(Why.FIXED)
    private final ElementsNamed freeInTheRoot;
    /**
     * What a value a row stands a dependency in for is, read as the decision table reads it: one
     * account of which answer a call is, so a column of the table and a part of what a condition
     * states are one subject.
     */
    @NoPartOfAReading(Why.FIXED)
    private final DecisionSubjects subjects;
    /**
     * The parts met and the readings taken, in the order they were met. A candidate tried at a
     * choice owns what was met from where it began, and a choice takes back out what the
     * candidates it does not keep met ({@link RuleChoice}). A part may be met twice, once by the
     * reading that made it and once by one that took it ({@link SharedReads}); it is one part to
     * whoever reads them ({@link Everything}).
     */
    @NoPartOfAReading(Why.LEDGER)
    private final List<Left> met = new ArrayList<>();
    /** What the candidates for each expression state, concluded once a step ({@link RuleChoice}),
     *  whichever reader of the input tries them ({@link KeptByTheInput#trying}). */
    @NoPartOfAReading(Why.CACHE)
    private final Conclusion trying;
    private final Members<DecisionSubject> quantifying = state.members();
    /**
     * The pieces of a string a statement about some one of is being read of, each with how many
     * such statements it is read inside of: a count of a piece is a count of the piece of one of
     * these, and names which ({@link Quantity.CodePointsOfAPiece}).
     */
    private final Bindings<Pieces, PieceWitness> parting = state.bindings();
    /** What entering each arm of a fork derives on this reading, by the fork and its names
     *  ({@link #keeping}). */
    @NoPartOfAReading(Why.CACHE)
    private final Map<NodeRead, List<Derivation>> entered = new HashMap<>();
    /**
     * Where whether a container holds anything was asked, while what it holds is being read.
     *
     * <p>What a size of a position is read off is the expression that asked about it — the check or
     * the comparison an author wrote — and not the position: a fork asking whether a list holds
     * anything is answered for by whoever reads that question, and a position as a whole is no
     * reader of it.
     */
    private final Scoped<Denotation> askedAt = state.setting(Compared.BY_VALUE);
    /**
     * The counts of elements the comparison being read names, as they are read, so the relation
     * holds how each was read ({@link Derivation.AComparisonRead#counts}) — or null where what is
     * read is no comparison that keeps them, and a count is not read there. Added to by a reading
     * and taken back from, and asked what is in.
     */
    private final Scoped<Ledger.Keyed<Quantity, Derivation.AComparisonRead.Counted>> counting =
            state.guarded();
    /**
     * The call each count of elements meeting a statement was read off, where a law of what the
     * call answers counts them ({@link OnTheInput#readOff}). A count read any other way is not
     * here: nothing here names the one expression it is the size of. One read off by a reading
     * taken is that reading's ({@link Everything}).
     */
    @NoPartOfAReading(Why.ACCRUES)
    private final Map<Quantity.HowMany, Core> readOff = new LinkedHashMap<>();
    /** Whether the comparisons being read are the parts of a quotient's statement, which work out
     *  a product the quotient does not. */
    private final Scoped<Boolean> restatingAQuotient = state.setting(Compared.BY_VALUE, false);
    /** Whether a call a run works out stands as the value it answers ({@link Quantity.OfACall}):
     *  under the last rule for a comparison only ({@link #ofBoundValues}), so that every rule
     *  reading the call over the input, and every way into it, is asked first. */
    private final Scoped<Boolean> callsStandAsValues = state.setting(Compared.BY_VALUE, false);
    /**
     * The candidates being tried, innermost on top. Everything a candidate says of the rows of what
     * it concludes is said into the one on top, so that what a candidate set aside said is said
     * into nothing the one kept holds ({@link #firstThatReadsIt}).
     */
    private final Layers<Trial> underTrial = state.trials();
    /** What each candidate that concluded something said, by what it concluded. */
    @NoPartOfAReading(Why.ACCRUES)
    private final Map<Derivation, Trial> triedAndConcluded = new IdentityHashMap<>();
    /** What decided each choice whose arms are being read, nearest on top: what every run works
     *  out before it takes an arm, or nothing where the choice was read other than as a fork,
     *  which tells nothing of what decides its arms ({@link #whatDecidedTheArm}). */
    private final Layers<Optional<UndividedByARelation.Working>> decidingTheArms = state.stack();
    /** The comparisons whose arms are being read, innermost on top: what a run taking an arm
     *  works out is read off the innermost ({@link #readOnAnArm}). */
    private final Layers<StatedComparison> armsOfAComparison = state.stack();
    /**
     * Whether an element being added up over takes an arm, as the statement read of it, with the
     * reading of the arm being taken ({@link #sizedByTheArmsOfAnElement}): what a count of the
     * elements taking it holds as how it was read. The first reading of an arm a count takes is
     * the one it keeps.
     */
    private final Bindings<Quantity, ArmTaken> armsTaken = state.bindings();

    /**
     * The reading of an arm an element takes, and what the walk that reads it was handed from
     * outside: the names free in the walk's step, which the elements it goes over are not
     * ({@link Derivation.OfItsOwnElement}).
     */
    private record ArmTaken(Derivation arm, ElementsNamed given) {}
    /**
     * The counts every element settles alike that the law's comparison being read needed, as they
     * are read ({@link Derivation.ALawComparison#alike}) — or null where what is read is no law's
     * comparison. Added to by a reading where there is one, and never asked what is in: whoever
     * set it up reads it after.
     */
    private final Scoped<Ledger.OfEntries<Derivation.AComparisonRead.Counted>> alike =
            state.writtenInto();
    /**
     * Where each count the comparison being read needed is a number at all, as they are read
     * ({@link Derivation.WhereItIsAnswered}): a count of statements some of which answer nothing on
     * some rows counts only where every one of them answers, and the comparison is read there — or
     * null where what is read is no comparison of numbers, and such a count is not read there.
     */
    private final Scoped<Ledger.OfEntries<Derivation>> answering =
            state.writtenIntoAndAskedAfter();
    /**
     * Each operator the sides of the comparison being read were worked out through, with the form
     * it came to, as they are read ({@link AffineForms.Reading#composed}) — or null where what is
     * read is no comparison of numbers. Where each answers is where the comparison is read
     * ({@link #whereEachOperatorAnswers}).
     */
    private final Scoped<Operators> operated = state.guardedByItsMark();
    /**
     * Whether what is walked is what the relation being read itself works out, whose divisions the
     * reader of the relation reads: a division is told only where it is not.
     */
    @NoPartOfAReading(Why.FIXED)
    private final boolean theRelationReadsItsOwnDivisions;
    /**
     * The elements of the containers the comparison being read is read of, which name stands for
     * each — held to one name for each container ({@link ElementsMet}). Nothing where what is read
     * is no comparison of two numbers. What a reading asked of it is its footprint, which a
     * reading kept is held to in place of a comparison.
     */
    private final Scoped<ElementsMet> elementsMet = state.notCompared(ElementsMet.NONE);
    /**
     * The expression one side of the comparison being read is, names followed to what they stand
     * for — or null where what is read is no side of a comparison of two numbers. A product of two
     * numbers is read only as the whole of such a side ({@link #productAt}). Looked up by identity.
     */
    private final Scoped<Core> sideAsWritten = state.askedAfter(Compared.BY_IDENTITY);
    /**
     * What each total over a container the body wrote out adds up to, and each container it counts,
     * in the way of keeping the comparison being read is read in ({@link #keepingOf}): the sum of
     * the elements that way keeps, and how many of them there are. And how many each answer of an
     * operation sized by cases holds, in the case of it being read ({@link #inEachCaseOf}): a number
     * of the input, where the arguments stand as that case says. Newest on top.
     */
    private final Layers<AnAggregateInACase> aggregatesInACase = state.aggregates();
    /**
     * While a comparison's numbers are put together to ask how they stand
     * ({@link #aWayIn(List, Supplier, BooleanSupplier)}): each count of the elements a filter
     * keeps that how many a container holds came to ({@link #sizeOf}), with the containers it was
     * asked of, in the order met. Null elsewhere.
     */
    private final Scoped<Ledger.Grouped<Quantity.HowManyHold, Denotation>> countsMet =
            state.writtenIntoAndAskedAfter();

    /**
     * That {@code of} is {@code form} in the way of keeping, or the case, being read: the total
     * call, which adds up to it, or the container, which holds that many.
     *
     * <p>Of the value ({@link InputReads#isTheValue}), and not of the node: a closure's body is one
     * node however many elements it is applied to, and what it holds is another number on each.
     */
    private record AnAggregateInACase(Denotation of, LinearForm<Quantity> form) {}

    /** What the total {@code call}, or the container it is, standing at {@code at} comes to in the
     *  way of keeping being read, or null where no way is being read for it. */
    private LinearForm<Quantity> aggregateInACase(Core call, InputReads at) {
        aggregatesAsked++;
        for (AnAggregateInACase each : aggregatesInACase.oldestFirst()) {
            if (at.isTheValue(call, each.of())) {
                return each.form();
            }
        }
        return null;
    }
    /**
     * What each walk whose step is being read carried into it, on the side its end is asked about
     * ({@link #acrossAWalk}).
     */
    private final Bindings<BindingId, Carried> carried = state.bindings();
    /**
     * What each call a recursion whose body is being read makes of itself is supposed to answer, on
     * the side the recursion is asked about ({@link #acrossARecursion}). By the call, since another
     * call of the same helper is not a step of this one.
     */
    private final Bindings<Core, Supposed> recursed = state.searchBindings();
    /**
     * The recursions whose body is being read. One reached again inside its own body through
     * another helper is a recursion through two, which is read as neither.
     */
    private final Members<ValueName.Helper> recursing = state.searchMembers();
    /**
     * The calls of a search down a tree whose body is being read for how many it answers, each
     * standing for how many it answers one node down ({@link #sizeOfASearch}).
     */
    private final Bindings<Core, SizedBelow> sizedBelow = state.searchBindings();
    /**
     * How many what a walk carried holds, by the name its step is handed it under, while the step
     * is read for how many it adds ({@link #sizeOfAWalk}).
     */
    private final Bindings<BindingId, LinearForm<Quantity>> sizedSoFar = state.bindings();
    /**
     * What a walk over a container the body wrote out has carried, by the name its step is handed
     * it under, while the step is read for the next element ({@link #foldOfWrittenOut}).
     */
    private final Bindings<BindingId, LinearForm<Quantity>> carriedSoFar = state.bindings();
    /**
     * How many more readings this reading of a condition makes in all
     * ({@link CompositionBudget#TOTAL_READINGS_OF_ONE_CONDITION}), across every case, value and
     * application it is split into and every rule tried on each. A part taken as it was read on
     * its own ({@link #handed}) was held to the figure there.
     */
    @NoPartOfAReading(Why.BUDGET)
    private long readingsLeft = CompositionBudget.TOTAL_READINGS_OF_ONE_CONDITION.maximum();
    /**
     * What the input is left as on the way to the arm being read: what the declarations hold of
     * it, and every condition of an arm taken on the way that holds of a run's own numbers
     * ({@link #armsLeftBy}). Null until an arm is first decided by one, which is the declarations
     * alone. Looked up by identity.
     */
    private final Scoped<SearchRegion> onTheWay = state.setting(Compared.BY_IDENTITY);
    /**
     * Whether this reading is asking where a walk's step answers, for the reading of what the walk
     * hands it ({@link #handedToTheStep}): what it hands is read as handed here, since this is
     * where that is being asked. Set where the reader is made.
     */
    private final Scoped<Boolean> askingWhereAStepAnswers =
            state.setting(Compared.BY_VALUE, false);
    /**
     * The calls that make what the comparison left out reads, and the answers of their closures:
     * what each may itself stop a run on is the relation's own arithmetic, said by the relation,
     * and is not left unsaid ({@link #leaveUnsaidWhatMayEndARunUnder}). A construction a clause of
     * its type may refuse is no arithmetic of the relation's, and what they work out in their
     * other parts is not either.
     */
    @NoPartOfAReading(Why.FIXED)
    private final Set<Core> callsMakingWhatTheRelationReads;

    /** What a value a walk or a recursion hands back to itself is supposed to be. */
    private sealed interface Supposed permits Carried, Descending, Reaching {}

    /** What a walk carried, on {@code aspect}: {@code value}, which each way of concluding the
     *  step supposes ({@link Derivation.Supposing}). */
    private record Carried(AnswerAspect aspect, ACarriedValue value) implements Supposed {}

    /**
     * A call a search from the node at {@code from} makes of itself, standing on {@code aspect}
     * for {@code value} where it is on a node below, with the field it went down through put into
     * {@code through}.
     */
    private record Descending(AnswerAspect aspect, int node, TermPath from, ACarriedValue value,
                              Set<String> through) implements Supposed {}

    /**
     * A call a search from the node at {@code from} makes of itself, standing for the search from
     * the node it is on where that is below, down {@code through} ({@link Derivation.AReachedNode}).
     */
    private record Reaching(AnswerAspect aspect, int node, TermPath from, List<String> through,
                            Derivation atANode, ConditionJoin how) implements Supposed {}

    /** A reading for the question {@code by} is of ({@link ReadingQuestion}), which is the one
     *  thing one is made for: it spends figures of its own, and what it comes to is kept. */
    private Pullback(InputReading.Answering by) {
        this(by, ElementsNamed.NONE);
    }

    /**
     * A reading of an expression in whose names {@code freeInTheRoot} are the elements the names
     * free in it — bound outside it — stood for: what each part read through one of those is
     * about ({@link #leaf}).
     */
    private Pullback(InputReading.Answering by, ElementsNamed freeInTheRoot) {
        this(by, freeInTheRoot, false, Set.of());
    }

    /**
     * The same, of what the relation being read itself works out where
     * {@code theRelationReadsItsOwnDivisions}, whose divisions the reader of the relation reads,
     * and where the calls making what the comparison left out reads are
     * {@code callsMakingWhatTheRelationReads}.
     */
    private Pullback(InputReading.Answering by, ElementsNamed freeInTheRoot,
                     boolean theRelationReadsItsOwnDivisions,
                     Set<Core> callsMakingWhatTheRelationReads) {
        this.callsMakingWhatTheRelationReads = callsMakingWhatTheRelationReads;
        this.theRelationReadsItsOwnDivisions = theRelationReadsItsOwnDivisions;
        this.read = by.read();
        this.keptByTheInput = read.settled(WhatReadersKept.ASKED, new WhatReadersKept());
        this.trying = keptByTheInput.trying;
        this.freeInTheRoot = freeInTheRoot;
        this.freeInTheScope.madeAs(freeInTheRoot);
        this.subjects = new DecisionSubjects(read.domain(), read.rules().symbols(),
                read.rules().declarations(), read.rules().newtypes(), KeptTruths.readIn(read));
    }

    /**
     * The number {@code comparison} is written against, as it is read in {@code reads}: the side
     * that is the same number on every run, where the other is not.
     *
     * <p>Before the statement is pulled back, which weighs the side that varies and divides the
     * number by it: a table bound held against an average of three months is the bound where it was
     * written and three times it on the total. Nothing where both sides are numbers or neither is,
     * since neither is then the bound.
     *
     * <p>And the data that number is read out of ({@link TheBound#heldIn}).
     */
    static TheBound boundOf(StatedComparison comparison, InputReading read, InputReads reads,
                            boolean inACopy) {
        return read.settled(BoundOf.ASKED,
                new BoundOf(new AComparison(comparison, reads), inACopy));
    }

    /** What the comparison {@code of} is held against ({@link #boundOf}). */
    private record BoundOf(AComparison of, boolean inACopy) {

        static final ReadingQuestion<BoundOf, TheBound> ASKED =
                new ReadingQuestion<>(BoundOf::workedOut);

        private TheBound workedOut(InputReading.Answering by) {
            return new Pullback(by).bound(of.comparison(), of.reads(), inACopy);
        }
    }

    private TheBound bound(StatedComparison comparison, InputReads reads, boolean inACopy) {
        TheSignOfAnOrder.Sides<InputReads> sides = sides();
        ExactRatio left = sides.constant(comparison.left(), reads);
        ExactRatio right = sides.constant(comparison.right(), reads);
        if (left == null == (right == null)) {
            return TheBound.NONE;
        }
        // What data a bound is read out of tells the lines of one comparison apart only where the
        // comparison is a copy of a helper's: written in a body of its own it is one line with one
        // data, and its place is what names it. Asked nowhere else, so what is not asked is not
        // walked.
        if (!inACopy) {
            return new TheBound(Optional.of(left == null ? right : left), Optional.empty());
        }
        BoundHeldIn data = new DataOrigins(read, quantities()).ofTheNumbersIn(
                left == null ? comparison.right() : comparison.left(), reads);
        return new TheBound(Optional.of(left == null ? right : left), Optional.ofNullable(data));
    }

    /**
     * What a comparison is held against, where one side is a number the same on every run.
     *
     * <p>Both answers from one reading of the two sides, which is what asking for them one after
     * the other would do twice.
     *
     * @param written the number, as it is read before the quantity it is held against is weighed
     * @param heldIn  the data it is read out of, where it is read out of data: a number the
     *                comparison or a call writes outright is none, so a helper applied to
     *                different values is not told apart by them, while a field read is, because
     *                what it stands for is written once in the table and the same table reached by
     *                two calls, or under another name, is the same data
     */
    record TheBound(Optional<ExactRatio> written, Optional<BoundHeldIn> heldIn) {

        static final TheBound NONE = new TheBound(Optional.empty(), Optional.empty());
    }

    /**
     * A question of what a condition of a body states, and of what a run works out in getting to
     * it.
     *
     * <p>Of the condition and the names it is read under, and of no place that asks: the lines
     * drawn, the ways to them, the decisions, the guards and the site a meaning is filed at ask
     * about the same conditions, and are handed the one reading of each.
     */
    private sealed interface OfACondition {}

    /** How many questions about what a condition states {@code read} has answered, which is what a
     *  walk that reads no condition leaves at nought. One condition is asked several: of itself, of
     *  its parts, and of what a comparison comes to. */
    static long conditionsRead(InputReading read) {
        return read.settledOf(OfACondition.class);
    }

    /** How the expression at {@code at} coming out so on {@code aspect} is read. */
    private record Observed(NodeRead at, AnswerAspect aspect) implements OfACondition {

        static final ReadingQuestion<Observed, AReading> ASKED =
                new ReadingQuestion<>(Observed::workedOut);

        private AReading workedOut(InputReading.Answering by) {
            Pullback reading = new Pullback(by, namesIn(at.node(), at.reads(), by.read()));
            return reading.readWhole(new Denotation(at.node(), at.reads()),
                    () -> reading.observe(at.node(), new Asked.OnASide(aspect), at.reads()));
        }
    }

    /**
     * A reading made of one expression and of nothing around it: how it was read, the parts met,
     * and what the rules that read it said. Handed to whoever asks what the expression states, and
     * to a reader going through an expression this one is written in, which reads it no second
     * time ({@link #handed}).
     *
     * <p>It holds what was found reading the expression itself, and the readings it was handed as
     * the readings they are. So what is found of a part is held by the one reading of that part,
     * and whoever needs all of it goes into the readings, each once. And it holds nothing of the
     * reader that made it: what is found of a step of a derivation by the step alone is the
     * input's ({@link KeptByTheInput#trying}), the rest is here, and what is worked out only
     * where it is asked is worked out of the input and of what is held here, by a method no
     * reader is in.
     */
    private static final class AReading {

        /** How it was read, or null where no rule took it. */
        private final Derivation how;
        /** What the reader was left with. */
        private final WhatWasLeft left;
        /** The expression read, as the parts read off it name it. */
        private final Denotation itself;
        /** Which elements the names free in the expression stood for. */
        private final ElementsNamed freeInIt;
        /** What the rule that read the whole of it said, or null where it is read by none of its
         *  own. */
        private final Trial rule;
        /** What every rule kept on the way said. */
        private final Trial said;
        private Pulled pulled;

        private AReading(Derivation how, WhatWasLeft left, Denotation itself,
                         ElementsNamed freeInIt, Trial rule, Trial said) {
            this.how = how;
            this.left = left;
            this.itself = itself;
            this.freeInIt = freeInIt;
            this.rule = rule;
            this.said = said;
        }

        /** What it states, worked out when it is first asked for. */
        Pulled pulled() {
            if (pulled == null) {
                pulled = Pullback.pulled(how, left, freeInIt, rule);
            }
            return pulled;
        }
    }

    /** {@code reading} made of the whole of {@code itself}, by a reader made for it. */
    private AReading readWhole(Denotation itself, Supplier<Derivation> reading) {
        Trial said = new Trial();
        Derivation how;
        try (Restore _ = underTrial.pushing(said)) {
            how = reading.get();
        }
        return new AReading(how, left(null), itself, freeInTheRoot, triedAndConcluded.get(how),
                keptByTheInput.readToItsEnd(said));
    }

    /**
     * {@code made}, taken by this reader for what stands at {@code there}: the parts met there,
     * what its rules said and the calls its counts were read off, as reading it here leaves them,
     * each held by the reading itself. What it spent of the figure for readings in all is its own
     * and is not spent again here.
     */
    private Derivation handed(AReading made, Denotation there) {
        if (made.how == null) {
            return null;
        }
        met.add(new Taken(made, there));
        if (!underTrial.isEmpty()) {
            underTrial.newest().absorb(made.said);
        }
        if (made.rule != null) {
            triedAndConcluded.putIfAbsent(made.how, made.rule);
        }
        return made.how;
    }

    /**
     * Whether {@code e} is read now as a reader made for it alone reads it, so that the reading
     * made of it once is the one to take ({@link #handed}): nothing has been entered and no element
     * met, and every name {@code e} reads an element through is one this reader was handed from outside, as it is for a reader
     * made for {@code e}. A name bound on the way down to {@code e} is no such one, and what is
     * read through it is not said to be ({@link #leaf}).
     */
    private boolean standsAlone(Core e, InputReads reads) {
        if (!state.standsAsMade() || elementsMet.get() != ElementsMet.NONE
                || theRelationReadsItsOwnDivisions || !callsMakingWhatTheRelationReads.isEmpty()) {
            return false;
        }
        ElementsNamed names = namesIn(e, reads, read);
        return names.keepingTheNamesOf(freeInTheScope.get()).equals(names);
    }

    /**
     * The comparison {@code part} means ({@link BooleanMeaning#asAComparison}), one object for each
     * part however many ask: a comparison this compiler composes, as an emptiness check is read as
     * a size against nought, is told apart by its sides ({@link AComparison}), and composed for
     * each asker it would be read for each.
     */
    static Optional<StatedComparison> asAComparison(Core part, InputReading read) {
        return read.settled(MeansAComparison.ASKED,
                new MeansAComparison(Core.withoutStanding(part)));
    }

    /** What comparison {@code part} means, by which node it is. */
    private record MeansAComparison(Core part) {

        static final ReadingQuestion<MeansAComparison, Optional<StatedComparison>> ASKED =
                new ReadingQuestion<>((asked, _) -> BooleanMeaning.asAComparison(asked.part()));

        @Override
        public boolean equals(Object other) {
            return other instanceof MeansAComparison that && part == that.part;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(part);
        }
    }

    /** A comparison under names, by the nodes its sides are and what it states of them. */
    private record AComparison(StatedComparison comparison, InputReads reads) {

        @Override
        public boolean equals(Object other) {
            return other instanceof AComparison that
                    && comparison.left() == that.comparison.left()
                    && comparison.right() == that.comparison.right()
                    && comparison.claim().equals(that.comparison.claim())
                    && comparison.reading().equals(that.comparison.reading())
                    && comparison.ordering().equals(that.comparison.ordering())
                    && reads.equals(that.reads);
        }

        @Override
        public int hashCode() {
            int hash = System.identityHashCode(comparison.left());
            hash = hash * 31 + System.identityHashCode(comparison.right());
            hash = hash * 31 + comparison.claim().hashCode();
            return hash * 31 + reads.hashCode();
        }
    }

    private static AReading observed(Core e, AnswerAspect aspect, InputReads reads,
                                     InputReading read) {
        return read.settled(Observed.ASKED, new Observed(new NodeRead(e, reads), aspect));
    }

    /** What {@code truth} holding states. */
    static Pulled ofATruth(Core truth, InputReads reads, InputReading read) {
        return observed(truth, AnswerAspect.TRUTH, reads, read).pulled();
    }

    /** Which elements the names in {@code e} stand for, read where {@code reads} reads it. */
    private static ElementsNamed namesIn(Core e, InputReads reads, InputReading read) {
        return reads.elementsNamedIn(e, read.rules().newtypes());
    }

    /** Which elements the names on either side of {@code comparison} stand for. */
    private static ElementsNamed namesIn(StatedComparison comparison, InputReads reads,
                                         InputReading read) {
        return namesIn(comparison.left(), reads, read)
                .and(namesIn(comparison.right(), reads, read));
    }

    /**
     * How an occurrence being kept by {@code kept} was derived on this reading: its truth coming
     * out the way it was kept by, or its arm being the one a run takes. What it states, asked
     * outside a reading, is {@link KeptTruths#stated}'s.
     *
     * <p>A fork is entered once on this reading ({@link #entered}): every occurrence of every arm
     * of it is kept by it, and the parts it is read off are met once however many of them are
     * read.
     */
    private Derivation keeping(ReadMeaning.Occurrence.Kept kept) {
        return switch (kept) {
            case ReadMeaning.Occurrence.Kept.ATruth(Denotation truth, boolean holds,
                                                    OptionalInt _) -> {
                Derivation stated = observe(truth.value(), AnswerAspect.TRUTH, truth.at());
                yield holds ? stated : new Derivation.UnderADenial(stated, true);
            }
            case ReadMeaning.Occurrence.Kept.AnArm(Denotation fork, int part) -> {
                NodeRead at = new NodeRead(fork.value(), fork.at());
                List<Derivation> arms = entered.get(at);
                if (arms == null) {
                    arms = entering(fork.value(), fork.at());
                    entered.put(at, arms);
                }
                yield arms.get(part);
            }
        };
    }

    /**
     * {@code stated} of an occurrence, together with what it was kept by: an occurrence is one of
     * the container's elements where each truth it was kept by came out as it did, and a
     * statement about some element is about one that is there.
     */
    private Derivation whereItIsKept(Derivation stated,
                                     List<ReadMeaning.Occurrence.Kept> keptWhere) {
        if (keptWhere.isEmpty()) {
            return stated;
        }
        List<Derivation> by = new ArrayList<>();
        for (ReadMeaning.Occurrence.Kept kept : keptWhere) {
            by.add(keeping(kept));
        }
        return new Derivation.OfWhatWasKept(stated, by);
    }

    /** What {@code optional} holding a value states. */
    static Pulled ofAPresence(Core optional, InputReads reads, InputReading read) {
        return observed(optional, AnswerAspect.PRESENCE, reads, read).pulled();
    }

    /** What {@code container} holding something states. */
    static Pulled ofHoldingSomething(Core container, InputReads reads, InputReading read) {
        return observed(container, AnswerAspect.EMPTINESS, reads, read).pulled();
    }

    /**
     * {@code about}, with what picked out each entry it states something of: a lookup answers one
     * entry, and a statement about its value is about that one.
     */
    private Derivation underTheEntriesLookedUp(Derivation about, StatedComparison comparison,
                                               InputReads reads) {
        Map<BindingId, InputReads.EntryLookedUp> entries = reads.entriesLookedUp();
        if (entries.isEmpty()) {
            return about;
        }
        // The entries of the names the comparison is written through, and not of every name in
        // force: two names for two entries of one map are one position, and which of them a
        // number is a number of is the name it was written with.
        Set<BindingId> written = ElementsMet.namesOfElementsIn(
                List.of(comparison.left(), comparison.right()), reads, read.rules().newtypes());
        Derivation out = about;
        for (Map.Entry<BindingId, InputReads.EntryLookedUp> each : entries.entrySet()) {
            if (!written.contains(each.getKey())) {
                continue;
            }
            Denotation lookup = each.getValue().lookup();
            Derivation picked = observe(lookup.value(), AnswerAspect.PRESENCE, lookup.at());
            // A lookup whose key no position holds says nothing of which entry it is, and a
            // statement about an entry it does not pick out is about another.
            if (!(picked.concludes(Optional.empty()) instanceof Proposition.Some some
                    && some.holds())) {
                WhyUnread stopped = Proposition.firstStopIn(picked.concludes(Optional.empty()));
                return new Derivation.Stopped(stopped != null ? stopped
                        : new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT),
                        false);
            }
            out = new Derivation.OfTheEntryUnderTheKey(picked, out);
        }
        return out;
    }

    /**
     * {@code asked}, which says no row is asked for what the statement is of, and the lines
     * {@code drawn} draws where it reads something of the elements.
     */
    private static Derivation withoutRows(Derivation drawn, Derivation asked) {
        return Derivation.readOff(drawn) instanceof Derivation.Stopped ? asked
                : new Derivation.LinesWithoutRows(drawn, asked);
    }

    /**
     * What a comparison states, and what the arithmetic over the input made of it on the way.
     *
     * <p>Held as what was read: the comparison's reading, what the rule that read it said, and the
     * input. The rest is worked out of those where it is asked.
     */
    static final class OnTheInput {

        private final Pulled stated;
        private final Once<AffineReading.OfAComparison> arithmetic;
        /** What the rule that read the comparison said, or null where none did. */
        private final Trial theRule;
        private final WhatWasLeft left;
        private final InputReading read;
        private final Once<AffineReading.WorkedOut> worksOut;
        private final Once<List<StopEvidence.OnAnArm>> onTheArms;

        private OnTheInput(Pulled stated, Once<AffineReading.OfAComparison> arithmetic,
                           Trial theRule, WhatWasLeft left, InputReading read) {
            this(stated, arithmetic, theRule, left, read,
                    new Once<>(() -> worksOut(theRule, arithmetic, read)),
                    new Once<>(() -> Pullback.onTheArms(stated, theRule)));
        }

        private OnTheInput(Pulled stated, Once<AffineReading.OfAComparison> arithmetic,
                           Trial theRule, WhatWasLeft left, InputReading read,
                           Once<AffineReading.WorkedOut> worksOut,
                           Once<List<StopEvidence.OnAnArm>> onTheArms) {
            this.stated = stated;
            this.arithmetic = arithmetic;
            this.theRule = theRule;
            this.left = left;
            this.read = read;
            this.worksOut = worksOut;
            this.onTheArms = onTheArms;
        }

        /** What the comparison states. */
        Pulled stated() {
            return stated;
        }

        /** This, with what it states as a reader of the lines it draws is told of it
         *  ({@link Pulled#forTheLines}). */
        OnTheInput forTheLines() {
            return new OnTheInput(stated.forTheLines(), arithmetic, theRule, left, read, worksOut,
                    onTheArms);
        }

        /** The arithmetic, read where a rule asked for it and not again, so a reader that needs to
         *  know where it stopped asks this rather than reading the comparison a second time. */
        Supplier<AffineReading.OfAComparison> arithmetic() {
            return arithmetic;
        }

        /** What a row of a line the comparison draws gets past. */
        UndividedByARelation.Working working() {
            return worksOut.get().toGetPast();
        }

        /** What the rule that read the comparison says of the rows of {@code relation}, or null
         *  where it says none. */
        UndividedByARelation.Working workingOf(Relation relation) {
            return theRule == null ? null : theRule.workingOf(relation);
        }

        /** The call each count of elements meeting a statement the reading made was read off, where
         *  a law of what the call answers counts them. A reader that has to know which expression a
         *  count is the size of asks this, and finds none for a count read any other way, rather
         *  than looking for one. */
        Map<Quantity.HowMany, Core> readOff() {
            return left.everyCountReadOff();
        }

        /** What a run getting to the comparison works out, for where a run stops in it: read off
         *  the reading {@link #working} is, and not what a row of a line gets past
         *  ({@link StopEvidence}). */
        StopEvidence stops() {
            return worksOut.get().stops();
        }

        /** What a run taking each arm of a choice the comparison was read through works out there,
         *  with where the arm is taken. */
        List<StopEvidence.OnAnArm> onTheArms() {
            return onTheArms.get();
        }

        /** What a run works out evaluating {@code value}, read with what the rule that read the
         *  comparison answers for, as the answer of an arm is. */
        StopEvidence evaluating(Denotation value) {
            return AffineReading.stopsOfEvaluating(value.value(), value.at(), read,
                    theRule == null ? AffineReading.WhatTheAnalysisAnswersFor.NOTHING
                            : answersOf(theRule, read));
        }
    }

    /**
     * The comparison a law's sameness is read as, and the reading it is read in.
     *
     * @param comparison the element, or the key, of a container, held against the value the call
     *                   was handed, as {@code own == value}
     * @param reads      the reading that has a name for that element or key, which the comparison's
     *                   left side is
     */
    record LawComparison(StatedComparison comparison, InputReads reads) {}

    /**
     * What a law's {@code same}, of an element or a key of a container and a value the call was
     * handed, comes to as the comparison of the two the source writes — or null where it is a
     * sameness of other things, or of two of a different type, or where the container stands on no
     * binding a name for its element can be owned by.
     *
     * <p>A name stands for the element at its place, which is what the parameter of a closure over
     * the container stands for, so that the law and the closure are one comparison to read. A key
     * is what a map's name stands for in the same way, by the part of the container it is of.
     */
    static LawComparison lawComparison(Core.PreservedCall call,
                                       LawProposition.Same<DeclaredArgument> same,
                                       AnOperationApplied applied, InputReads reads,
                                       InputReading read) {
        DeclaredArgument container;
        HeldIn.Part part;
        switch (same.one()) {
            case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument of) -> {
                container = of;
                part = HeldIn.Part.ELEMENT;
            }
            case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument of) -> {
                container = of;
                part = HeldIn.Part.KEY;
            }
            default -> {
                return null;
            }
        }
        if (!(same.other() instanceof LawSubject.Argument<DeclaredArgument>(DeclaredArgument at))) {
            return null;
        }
        // Only a call that answers whether some element is the value says nothing else of the
        // element: what a lookup answers is read of the very entry it is filed under, in a
        // statement the sameness is joined to.
        if (!Type.BOOL.equals(call.type())) {
            return null;
        }
        Core held = applied.argument(container);
        Core handed = applied.argument(at);
        if (held == null || handed == null) {
            return null;
        }
        Shape shape = TypeView.shapeOf(held.type(), read.rules().inners(),
                read.rules().symbols(), read.rules().kinds(), read.rules().sums());
        Type placeType = part == HeldIn.Part.KEY
                ? shape instanceof Shape.Mapping map ? map.key() : null
                : shape instanceof Shape.Container holding ? holding.element() : null;
        if (placeType == null || !placeType.equals(handed.type())) {
            return null;
        }
        BindingOwner within = ownerOfTheRootOf(held);
        if (within == null
                || !(call.application() instanceof ApplicationOrigin.Identified site)) {
            return null;
        }
        // The element the law of this operation names, at this call: told from the element of any
        // other call, and the same wherever the call is read and whatever else it is read beside.
        InputReads.ElementNamed named = reads.holdingAnElement(
                new BindingOwner.Expansion(within, applied.operation(), site),
                new HeldIn(held, part, HowAClosureIsApplied.UNTIL_ONE_HOLDS, false));
        Core own = new Core.Read("own", named.name(), placeType, call.pos());
        return new LawComparison(new StatedComparison(
                ComparisonClaim.stating(same.holds() ? Rel.EQ : Rel.NE), own, handed,
                new Core.BinaryReading.AsTheyStand()), named.reads());
    }

    /**
     * The comparison the law of the operation {@code call} applies is, where the law says only
     * that some element of a container, or some key of it, is the value the call was handed — or
     * null where it says anything else ({@link #lawComparison}).
     *
     * <p>Asked of the call and not of what was read of it, so that where the reading stopped before
     * the comparison was made, the comparison it stopped at is still the one the places are
     * said at.
     */
    static LawComparison lawComparisonOf(Core.PreservedCall call, InputReads reads,
                                         InputReading read) {
        AnOperationApplied applied = AnOperationApplied.of(call);
        if (applied == null || !(applied.operation() instanceof ValueName.Stdlib operation)
                || !(DefaultBoundOperationFacts.get().settled(operation,
                        OperationLaw.Observed.of(AnswerAspect.TRUTH))
                        instanceof BoundOperationFacts.Settled.ByALaw(
                                OperationLaw.Observation<DeclaredArgument> law, var _))
                || !(law.equivalentTo() instanceof LawProposition.SomeElement<DeclaredArgument>(
                        var _, LawProposition.Same<DeclaredArgument> same, boolean holds))
                || !holds) {
            return null;
        }
        return lawComparison(call, same, applied, reads, read);
    }

    /**
     * What the binding at the root of {@code container}, a place of the input read through its
     * fields, is owned by — or null where it stands on no binding, which is no place a name for
     * its element can be given.
     */
    private static BindingOwner ownerOfTheRootOf(Core container) {
        Core at = Core.withoutStanding(container);
        while (true) {
            switch (at) {
                case Core.Read name when name.binding() != null -> {
                    return name.binding().owner();
                }
                case Core.FieldAccess field -> at = Core.withoutStanding(field.target());
                case Core.FieldProjection projection ->
                        at = Core.withoutStanding(projection.base());
                default -> {
                    return null;
                }
            }
        }
    }

    /**
     * What a comparison states, read as any truth is, with the arithmetic it was read through: a
     * size held where it parts nought from every size above it is whether the container holds
     * anything.
     */
    static OnTheInput ofAComparisonOnTheInput(StatedComparison comparison, InputReads reads,
                                              InputReading read) {
        return read.settled(WhatItCompares.ASKED,
                new WhatItCompares(new AComparison(comparison, reads)));
    }

    /**
     * How the comparison {@code of} is read, by the rules for one, where nothing around it is read
     * into it ({@link #standsAlone}). As a comparison, as a truth and as a part of a condition it
     * is this reading that is asked.
     *
     * @param settled whether it is asked of as a truth that comes out the same on every run, which
     *                is followed back to no number of the input ({@link #ofBoundValues}); asked of
     *                as a comparison, what it compares is read whether or not it varies
     */
    private record HowItIsRead(AComparison of, boolean settled) implements OfACondition {

        static final ReadingQuestion<HowItIsRead, AComparisonRead> ASKED =
                new ReadingQuestion<>(HowItIsRead::workedOut);

        private AComparisonRead workedOut(InputReading.Answering by) {
            StatedComparison comparison = of.comparison();
            InputReads reads = of.reads();
            Pullback reading = new Pullback(by, namesIn(comparison, reads, by.read()));
            Once<AffineReading.OfAComparison> arithmetic =
                    arithmeticOf(comparison, reads, by.read());
            // The two sides together, which hold every name the comparison is written with.
            Denotation itself = new Denotation(new Core.Tuple(
                    List.of(comparison.left(), comparison.right()), Type.BOOL,
                    comparison.left().pos()), reads);
            return new AComparisonRead(reading.readWhole(itself, () -> reading.firstThatReadsIt(
                    reading.rulesFor(comparison, itself, settled, reads, arithmetic))), arithmetic);
        }
    }

    /** A comparison read, and the arithmetic over the input it was read through. */
    private record AComparisonRead(AReading reading,
                                   Once<AffineReading.OfAComparison> arithmetic) {}

    /** What the comparison {@code of} states ({@link #ofAComparisonOnTheInput}). */
    private record WhatItCompares(AComparison of) implements OfACondition {

        static final ReadingQuestion<WhatItCompares, OnTheInput> ASKED =
                new ReadingQuestion<>(WhatItCompares::workedOut);

        private OnTheInput workedOut(InputReading.Answering by) {
            AComparisonRead made = by.read().settled(HowItIsRead.ASKED, new HowItIsRead(of, false));
            return new Pullback(by, namesIn(of.comparison(), of.reads(), by.read()))
                    .onTheInput(made, of.comparison(), of.reads());
        }
    }

    /** What {@code made}, the reading of {@code comparison}, comes to for a reader asking after the
     *  comparison and not after a truth: what it states of itself is no part of it. */
    private OnTheInput onTheInput(AComparisonRead made, StatedComparison comparison,
                                  InputReads reads) {
        Once<AffineReading.OfAComparison> arithmetic = made.arithmetic();
        Denotation itself = made.reading().itself;
        Trial theRule = made.reading().rule;
        Derivation whole = underTheEntriesLookedUp(handed(made.reading(), itself), comparison,
                reads);
        WhatWasLeft left = left(itself);
        return new OnTheInput(pulled(whole, left), arithmetic, theRule, left, read);
    }

    /**
     * What a run taking each arm of a choice {@code stated} was read through works out there, with
     * where the arm is taken: each relation read on an arm, at the arms it is down, with what the
     * comparison read on that arm works out ({@link #readOnAnArm}).
     */
    private static List<StopEvidence.OnAnArm> onTheArms(Pulled stated, Trial theRule) {
        if (theRule == null) {
            return List.of();
        }
        // Where a way of a total is taken is put together with where its arm is, so one concluding
        // answers for every condition here.
        Conclusion at = stated.concluding(Optional.empty());
        List<StopEvidence.OnAnArm> out = new ArrayList<>();
        for (Meaning.ReadOnAnArm each : stated.meaning().relationsDownTheArms(at)) {
            for (OnThisArm arm : theRule.onTheArms(new ArmRead.OfARelation(each.relation()))) {
                out.add(new StopEvidence.OnAnArm(each.reached(), arm.stops()));
            }
        }
        for (Meaning.StepOnAnArm each : stated.meaning().stepsDownTheArms(
                ArmRead::drawsNoLine, at)) {
            for (OnThisArm arm : theRule.onTheArms(new ArmRead.OfAComparisonThatDrawsNoLine(
                    each.step()))) {
                out.add(new StopEvidence.OnAnArm(each.reached(), arm.stops()));
            }
        }
        // What a run works out evaluating the answer of an arm is the arm's own, and is asked
        // where the arm is taken: the comparison made of the answer is read where it stands.
        for (Meaning.StepOnAnArm each : stated.meaning().stepsDownTheArms(
                theRule::isTheAnswerOfAnArm, at)) {
            for (OnThisArm arm : theRule.onTheArms(new ArmRead.OfTheAnswerOfAnArm(each.step()))) {
                out.add(new StopEvidence.OnAnArm(each.reached(), arm.evaluatedStops()));
            }
        }
        // A total is worked out way by way, each way's where a run takes it, whatever the
        // comparison over it comes to there: read on each way, where the way's reading stands,
        for (Meaning.StepOnAnArm each : stated.meaning().stepsDownTheArms(
                theRule::isAWayOfATotal, at)) {
            for (OnThisArm arm : theRule.onTheArms(new ArmRead.OfAWayOfATotal(each.step()))) {
                out.add(new StopEvidence.OnAnArm(each.reached(), arm.stops()));
            }
        }
        // and read once for every way, where the ways are written out from.
        for (Meaning.StepOnAnArm each : stated.meaning().stepsDownTheArms(
                theRule::tellsOnTheWays, at)) {
            out.addAll(theRule.onTheWays((Derivation.WaysWrittenWhenAsked) each.step(),
                    each.reached(), at));
        }
        return List.copyOf(out);
    }

    /**
     * Whether what a written comparison states was carried past it to the input — so that what it
     * states is the parts it was carried to, and not a rule the comparison draws of its own.
     *
     * <p>Only a comparison read as one that leaves no relation of its own is carried anywhere: an
     * emptiness check, or counts held against nought, which is whether some element of one of them
     * meets what it counts. Any other comparison is the relation it states, through whatever
     * comparisons chose the values it compares. Which reading it was is what was read, however
     * the counts reached it: {@code c + d >= 1} with {@code c} and {@code d} named counts is one.
     *
     * <p>Carried past where every part it was carried to was read — one that stopped on the way is
     * a rule about a value made from the input, which the comparison still is — and what it states
     * turns on parts every one of which was read off another comparison, and is not relations
     * alone: {@code List.isEmpty(List.filter(x -> x > 5, xs))} is whether some element of
     * {@code xs} meets the closure, and the lines are the closure's on each element.
     *
     * <p>Not where what it states is relations and nothing else. Those are lines the check holds
     * across, as the same choices written out as {@code if}s are, and the check draws them beside
     * the lines of the comparisons it turns on: {@code List.isEmpty(List.filter(x -> x > 5, [a,
     * b]))} holds where {@code a} and {@code b} are each at most five, which is a line of the
     * check's on each, beside the closure's.
     *
     * <p>And not where some of the relations it states nothing else written there states. Those
     * are lines, and the comparison draws them: {@code List.isEmpty(List.take(n, xs))} holds where
     * {@code n} is below one or {@code xs} is empty, and neither is a comparison anybody wrote.
     * Turning on no part, what it states is stated by nothing else either.
     *
     * <p>An emptiness check is carried past what is no relation at all, the cases and values a
     * container holds where it holds anything: what it asks about is that container, which the
     * operation it was carried through answers. No other comparison is: {@code #xs + #ys >= 0}
     * holds on every row as {@code #xs >= 0} does, which is a rule of the comparison's that cuts
     * nothing.
     *
     * @param check  the node the check is written as
     * @param stated what the comparison was read to state
     */
    static boolean carriesPast(Core check, Pulled stated) {
        Derivation reading = readingUnderTheEntries(stated.meaning().how());
        boolean emptiness = reading instanceof Derivation.AnEmptinessCheck;
        return (emptiness || (reading instanceof Derivation.AComparisonRead read
                        && Proposition.comesToWhetherAnyMeets(read.relation())))
                && carriesPast(stated, check, emptiness);
    }

    /** The reading a comparison was read by, under the entries of lookups it was read through and
     *  the comparison a rule read it as. */
    private static Derivation readingUnderTheEntries(Derivation how) {
        Derivation read = Derivation.Restated.through(how);
        return read instanceof Derivation.OfTheEntryUnderTheKey(var _, var about)
                ? readingUnderTheEntries(about) : read;
    }

    /**
     * The same, of what a comparison written as {@code check} was read to state, read as an
     * emptiness check where {@code emptiness}.
     */
    private static boolean carriesPast(Pulled read, Core check, boolean emptiness) {
        // Unread anywhere in what is stated, and not among the parts it turns on: a part nothing
        // read that is the same on every run turns on nothing, and is still not read.
        Proposition stated = read.proposition();
        if (Proposition.leavesSomethingUnread(stated)) {
            return false;
        }
        // Values of the input stood against one another are a relation the check itself states,
        // unless something else written states it: a call answering a truth reads its own
        // relation, and the operation an emptiness check was carried through answers a set.
        if (Cutting.valuesItRelates(stated) != null) {
            return read.turnsOn().stream()
                    .allMatch(leaf -> aTruthStatedWhereItIsWritten(leaf.from().value(), check));
        }
        // Relations and nothing else are lines on the input the check itself holds across, as
        // the same choices written out as `if`s are, beside the lines of the comparisons it turns
        // on.
        return !Cutting.onlyRelations(stated)
                && ((emptiness && !Cutting.drawsLines(stated))
                        || (!read.turnsOn().isEmpty() && read.turnsOn().stream()
                                .allMatch(leaf -> anotherComparison(leaf.from().value(), check))));
    }

    /** Whether {@code from} is a comparison or a call answering a truth other than {@code check},
     *  which states its own relation. */
    private static boolean aTruthStatedWhereItIsWritten(Core from, Core check) {
        Core node = Core.withoutStanding(from);
        return anotherComparison(from, check)
                || (node != Core.withoutStanding(check) && node instanceof Core.PreservedCall call
                        && Type.BOOL.equals(call.type()));
    }

    /** Whether {@code from} is a comparison other than {@code check}, which draws its own
     *  lines. */
    private static boolean anotherComparison(Core from, Core check) {
        Core node = Core.withoutStanding(from);
        return node != Core.withoutStanding(check) && node instanceof Core.Binary
                && BooleanMeaning.asAComparison(node).isPresent();
    }

    /** What {@code stated} concludes, with every part met so far. */
    private Pulled pulled(Derivation stated) {
        return pulled(stated, left(null));
    }

    /** The same, of the parts among {@code left}. */
    private Pulled pulled(Derivation stated, WhatWasLeft left) {
        return pulled(stated, left, freeInTheRoot, triedAndConcluded.get(stated));
    }

    /** The same, where the names free in what was read stood for {@code freeInTheRoot} and the rule
     *  that read the whole of it said {@code theRule}, or null where none did. */
    private static Pulled pulled(Derivation stated, WhatWasLeft left, ElementsNamed freeInTheRoot,
                                 Trial theRule) {
        // Each part was told the names it was read through where it was read ({@link #leaf});
        // what no part was read off is read off the whole, through the names free in it. By
        // here what a call binds stands inside the quantifier or the count it made, which is
        // told nothing of names from outside it, so only what the whole was read off is told.
        Derivation whole = Derivation.ReadThrough.of(stated, freeInTheRoot);
        Conclusion asked = new Conclusion(Optional.empty(), left.trying());
        Pulled pulled = new Pulled(asked.meaningOf(whole), left, false, null,
                asked.namesWhereItStands());
        Pulled drawn = pulled;
        if (asked.tellsLinesFromRows(whole)) {
            Conclusion lines = asked.drawingLines(whole);
            drawn = pulled.withTheLines(new Pulled(lines.meaningOf(whole), left, true, null,
                    lines.namesWhereItStands()));
        }
        return theRule == null ? drawn
                : drawn.withWorkingOfRelation(relation -> theRule.workingOf(
                        ReadThroughNames.atThePositions(relation)));
    }

    /**
     * How {@code e} coming out on {@code aspect} was read: holding, holding something, holding a
     * value.
     */
    private Derivation observe(Core standing, AnswerAspect aspect, InputReads reads) {
        return standsAlone(standing, reads)
                ? handed(observed(standing, aspect, reads, read), new Denotation(standing, reads))
                : observe(standing, new Asked.OnASide(aspect), reads);
    }

    /**
     * What is asked of a value, read wherever the value is made: through the binding or name that
     * stands for it and into each arm of the choice that answers it, the same way whatever is asked.
     * A value made by none of those is asked by what is asked of it.
     */
    private sealed interface Asked {

        /**
         * How the value comes out on one side: holding, holding something, holding a value.
         *
         * <p>Asked the same way of a condition a fork decides by and of each element of a
         * container. Where a part is worked out only after another, or one element after another,
         * and the one before may answer nothing, that is said where the two are read together
         * ({@link Proposition#afterIt}, {@link HowTheElementsAreAsked}).
         */
        record OnASide(AnswerAspect aspect) implements Asked {}

        /**
         * Whether some element of the value, a container, meets {@code some}, which a law {@code
         * law} is being read at a call states of the container the call was handed.
         */
        record SomeElement(ALawRead law, LawProposition.SomeElement<DeclaredArgument> some)
                implements Asked {}
    }

    /** How {@code standing} answers {@code asked}, read where the value is made. */
    private Derivation observe(Core standing, Asked asked, InputReads reads) {
        Core e = Core.withoutStanding(standing);
        // What a walk carried, or a recursion's call answered, stands for how it came out on one
        // side, and for nothing else asked of it.
        AnswerAspect side = asked instanceof Asked.OnASide(AnswerAspect aspect) ? aspect : null;
        switch (e) {
            case Core.Read name when carried.get(name.binding()) instanceof Carried supposed -> {
                return supposed.aspect() == side
                        ? new Derivation.WhatAWalkCarried(supposed.value())
                        : unread(e, reads,
                                new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
            }
            case Core.Call call when recursed.get(call) instanceof Supposed supposed -> {
                Derivation answered = side == null ? null : supposedOf(call, supposed, side, reads);
                return answered != null ? answered : unread(e, reads,
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
            }
            case Core.LetIn let -> {
                return new Derivation.ThroughABinding(
                        observe(let.body(), asked, reads.and(let.binder(), let.value())));
            }
            case Core.Read name when reads.meaningOf(name, read.rules().symbols(),
                    read.rules().newtypes()) instanceof ReadMeaning.Through through -> {
                // A name stands for the same reading wherever it is used, so a chain of names each
                // used twice is read once for each name and not once for each way down it.
                Denotation denoted = through.denotes();
                if (!(asked instanceof Asked.OnASide(AnswerAspect aspect))) {
                    return new Derivation.ThroughABinding(
                            observe(denoted.value(), asked, denoted.at()));
                }
                return new Derivation.ThroughABinding(standsAlone(denoted.value(), denoted.at())
                        ? observe(denoted.value(), aspect, denoted.at())
                        : sharedObservations.shared(denoted.value(), denoted.at(), aspect,
                                () -> observe(denoted.value(), asked, denoted.at()),
                                this::readToTheEndOrToItsSize));
            }
            case Core.If iff -> {
                Derivation cond = observe(iff.cond(), AnswerAspect.TRUTH, reads);
                Derivation then = observe(iff.then(), asked, reads);
                return madeBy(iff,
                        new Derivation.IfThenElse(cond, then, observe(iff.els(), asked, reads)));
            }
            case Core.Match match -> {
                return madeBy(match,
                        armsOfAMatch(match, reads, (body, inside) -> observe(body, asked, inside)));
            }
            case Core.IfConstructed attempt -> {
                return madeBy(attempt, armsOfAnAttempt(attempt, reads,
                        (body, inside) -> observe(body, asked, inside)));
            }
            default -> { }
        }
        return switch (asked) {
            case Asked.OnASide(AnswerAspect aspect) -> switch (aspect) {
                case TRUTH -> truth(e, reads);
                case EMPTINESS -> holdingSomething(e, reads);
                case PRESENCE -> present(e, reads);
            };
            case Asked.SomeElement(ALawRead law, var some) ->
                    law.someElementOf(new Denotation(e, reads), some);
        };
    }

    /** What {@code e} comes to at compile time where {@code reads} reads it. */
    private Optional<Object> folded(Core e, InputReads reads) {
        return reads.folded(e, read.rules().symbols(), read.rules().newtypes());
    }

    /** What {@code e} writes where it is asked of a place, which holds it under whatever names
     *  the place wears: a newtype's constructor writes the value it wraps. */
    private Optional<Object> foldedUnderItsNames(Core e, InputReads reads) {
        return reads.foldedUnderItsNames(e, read.rules().symbols(), read.rules().newtypes());
    }

    /**
     * How a truth that is no binding, name or choice was read, by the first rule in this order that
     * reads all of it — or, where none does, the first that takes it at all.
     */
    private Derivation truth(Core standing, InputReads reads) {
        Core e = Core.withoutStanding(standing);
        AnOperationApplied applied = AnOperationApplied.of(e);
        Derivation taken = firstThatReadsIt(List.of(
                () -> writtenOut(e, AnswerAspect.TRUTH, reads),
                () -> ofAnElementOfAnAnswer(e, AnswerAspect.TRUTH, reads),
                () -> BooleanMeaning.underADenial(e, true).<Derivation>map(denied ->
                        new Derivation.UnderADenial(
                                observe(denied.part(), AnswerAspect.TRUTH, reads),
                                !denied.positive())).orElse(null),
                () -> BooleanMeaning.truthOf(folded(e, reads))
                        .<Derivation>map(Derivation.Folded::new).orElse(null),
                () -> joined(e, reads),
                () -> {
                    DecisionSubject subject = truthAt(e, reads);
                    return subject == null ? null
                            : leaf(new Derivation.ATruthOfASubject(subject, true), e, reads);
                },
                () -> asAComparison(e, read).map(stated -> aComparisonAt(e,
                        aTruthCompared(stated, new Denotation(e, reads))))
                        .orElse(null),
                () -> applied == null ? null
                        : new ALawRead(applied, e, reads).aCharacterInAClass(),
                () -> applied == null ? null
                        : new ALawRead(applied, e, reads).aPieceInALanguage(),
                () -> applied == null ? null
                        : new ALawRead(applied, e, reads).aStringInALanguage(),
                () -> byALaw(applied, e, AnswerAspect.TRUTH, reads, itself(e, reads)),
                () -> acrossAWalk(e, AnswerAspect.TRUTH, reads),
                () -> acrossARecursion(e, AnswerAspect.TRUTH, reads)));
        return taken != null ? taken
                : unread(e, reads, unreadAs(applied, AnswerAspect.TRUTH, reads));
    }

    /**
     * What a value the source wrote out answers about {@code aspect}, where {@code e} is one or
     * stands as one — or null where it is neither.
     *
     * <p>Stands as one through what a reading of it here follows: a field of a construction written
     * out, which is what an element a filter or a closure is handed holds. {@code x.keep} over an
     * element written {@code Item { keep = false, .. }} is false on every row. A name was followed
     * before this was asked ({@link #observe}), so only a field is followed here.
     */
    private Derivation writtenOut(Core e, AnswerAspect aspect, InputReads reads) {
        Derivation written = writtenOut(e, aspect);
        if (written != null || !(Core.withoutStanding(e) instanceof Core.FieldAccess
                || Core.withoutStanding(e) instanceof Core.FieldProjection)) {
            return written;
        }
        return writtenOut(reads.standing(e, read.rules().symbols(), read.rules().newtypes())
                .value(), aspect);
    }

    /**
     * What a value the source wrote out answers about {@code aspect}, or null where {@code standing}
     * is no such value.
     */
    private static Derivation writtenOut(Core standing, AnswerAspect aspect) {
        Core e = Core.withoutStanding(standing);
        return switch (aspect) {
            case TRUTH -> e instanceof Core.Bool written
                    ? new Derivation.WrittenOut(written.value()) : null;
            case EMPTINESS -> switch (e) {
                case Core.ListLit list -> new Derivation.WrittenOut(!list.elements().isEmpty());
                case Core.Str text -> new Derivation.WrittenOut(!text.value().isEmpty());
                default -> null;
            };
            case PRESENCE -> switch (e) {
                case Core.OptionSome _ -> new Derivation.WrittenOut(true);
                case Core.OptionNone _ -> new Derivation.WrittenOut(false);
                default -> null;
            };
        };
    }

    /**
     * How {@code e}, a name for an element a walk was handed from what an operation answered, comes
     * out on {@code aspect}, where every element of that answer comes out on that side
     * ({@link Derivation.OfAnElementOfAnAnswer}) — or null where it is no such name.
     */
    private Derivation ofAnElementOfAnAnswer(Core e, AnswerAspect aspect, InputReads reads) {
        Core container = reads.containerOfTheElement(e);
        AnOperationApplied made = container == null ? null : AnOperationApplied.of(reads.standing(
                container, read.rules().symbols(), read.rules().newtypes()).value());
        SideAnswered side = made == null ? null
                : DefaultBoundOperationFacts.get().everyElementOfItsAnswerIs(made.operation());
        return side == null || side.aspect() != aspect ? null
                : new Derivation.OfAnElementOfAnAnswer(made.operation(), side);
    }

    /** Two truths joined by a connective, or null where
     *  {@code standing} joins none. */
    private Derivation joined(Core standing, InputReads reads) {
        if (!(Core.withoutStanding(standing) instanceof Core.Binary binary)) {
            return null;
        }
        return ConditionJoin.of(binary.op()).<Derivation>map(join -> {
            Derivation left = observe(binary.left(), AnswerAspect.TRUTH, reads);
            return new Derivation.Joined(join.under(true), left,
                    observe(binary.right(), AnswerAspect.TRUTH, reads));
        }).orElse(null);
    }

    /** How the truth {@code at} was read, which holds where the comparison {@code stated} does. */
    private Derivation aTruthCompared(StatedComparison stated, Denotation at) {
        boolean settled = fixed(at.value(), at.at());
        return standsAlone(at.value(), at.at())
                ? handed(read.settled(HowItIsRead.ASKED,
                        new HowItIsRead(new AComparison(stated, at.at()), settled)).reading(), at)
                : comparison(stated, at, settled, at.at());
    }

    /**
     * How a comparison the source wrote was read, by the first of the rules for one that reads all
     * of it ({@link RuleChoice}).
     *
     * <p>A size held where it parts nought from every size above it is whether the container holds
     * anything; and every comparison is the relation it states — about a truth of the input, as a
     * cut on the input's arithmetic, as a line on an order that arithmetic does not count, or over
     * values the body bound — and a comparison of the sign an operation answers the order of its
     * arguments by is the comparison of those arguments, read by the same rules. More than one of
     * them takes some comparisons, and the one tried first is not the one kept where it leaves a
     * part unread and one after it reads all of it.
     *
     * @param at    the truth the comparison is read as, kept as a part met there; null where it is
     *              read as a comparison and no truth
     * @param fixed whether its answer is the same on every run
     */
    private Derivation comparison(StatedComparison stated, Denotation at, boolean fixed,
                                  InputReads reads) {
        return firstThatReadsIt(rulesFor(stated, at, fixed, reads));
    }

    /**
     * {@code stated}, a comparison a rule reads the written one as, read by the same rules: one
     * that holds exactly where the written one does, over sides the source did not write
     * ({@link Derivation.Restated}).
     */
    private Derivation restated(StatedComparison stated, Denotation at, boolean fixed,
                                InputReads reads) {
        Derivation read = comparison(stated, at, fixed, reads);
        if (read == null) {
            return null;
        }
        // It holds exactly where the written one does, over the same rows, so what the rule that
        // read it says of the operations they get past is said of the written one.
        Trial kept = triedAndConcluded.get(read);
        if (kept != null && kept.working() != null) {
            trial().says(kept.working());
        }
        trial().restatedAs(workingWhenAsked(kept, stated, reads, this.read));
        return new Derivation.Restated(read);
    }

    /**
     * Whether working out {@code written}, read in {@code reads}, ends no run but in
     * {@code operands}, which comparisons of them read whole, and in {@code operation} itself,
     * whose ending the rule's statement holds it to — none where it is null. The other side the
     * rule took by the number it folds to, which says nothing of what working it out runs.
     */
    private boolean besideTheOperandsNothingEndsARun(StatedComparison written, InputReads reads,
                                                     List<Core> operands, Core operation) {
        WorkedOutToReachIt theRest =
                WorkedOutToReachIt.of(read).besideWhatWasRestated(operands, operation);
        return theRest.endsNoRun(new Denotation(written.left(), reads))
                && theRest.endsNoRun(new Denotation(written.right(), reads));
    }

    /**
     * That the written comparison {@code written}, read in {@code reads}, works out what the
     * comparisons the rule read it as do, where {@code read} is what the rule concluded: each of
     * those is of {@code operands} against a number, and what {@code operation}, the one operation
     * on their side, read where it is written ({@code operationAt}), itself may end a run for,
     * the rule's statement says ({@link #heldToWhereItAnswers}). A comparison over the operands
     * reads all that working them out does, which a reading of the written one stopped at the
     * operation does not.
     *
     * <p>Only where nothing else the written comparison works out ends a run: the number on the
     * other side, which the rule took by what it folds to and not by working it out, and the
     * operation's other arguments. Otherwise the rule says nothing of the operations.
     */
    private Derivation worksOutWhatItIsRestatedAs(Derivation read, StatedComparison written,
                                                  InputReads reads, List<Core> operands,
                                                  Core operation, InputReads operationAt) {
        Trial theRule = trial();
        if (read != null && !theRule.restated().isEmpty()
                && besideTheOperandsNothingEndsARun(written, reads, operands, operation)) {
            theRule.says(heldToWhereItAnswers(UndividedByARelation.Working.together(
                    theRule.restated().stream().map(Supplier::get).toList()),
                    new Denotation(operation, operationAt)));
        }
        return read;
    }

    /**
     * Where each operator {@code body} works out whenever it is worked out answers
     * ({@link WhereAnOperatorAnswers}), with its names as {@code reads} has them — or null where
     * nothing here says it answers only somewhere.
     *
     * <p>For the applications of a closure one after another ({@link WhereAnApplicationIsMade}): a
     * run makes the next application only where this one got past every operator it works out, so
     * {@code x -> x + 1 > 0} applied to {@code a} lets a run on to the next element only where
     * {@code a + 1} is a number an {@code Int} holds.
     *
     * <p>The operators a run works out whatever it decides: the parts {@link Evaluated} says every
     * run evaluates, a binding's value and then its body. An operator under an arm or the right of
     * an operator that stops early is worked out on some runs only, and is left where nothing is
     * said of it, as is one under a part the arithmetic composes nothing out of — which says less
     * than what has to hold, and never more.
     */
    static OperatorsAnswer whereItsOperatorsAnswer(Core body, InputReads reads,
                                                   InputReading read) {
        return read.settled(WhereOperatorsAnswer.ASKED,
                new WhereOperatorsAnswer(new NodeRead(body, reads), null, null, Set.of(),
                        false, false));
    }

    /**
     * Where the operators of the body at {@code of} answer.
     *
     * @param apart         the read of a name the comparison left out is read in, or null
     * @param leftOut       the node of the body left out, or null
     * @param making        the calls making what the comparison left out reads, told apart by which
     *                      nodes they are
     * @param ofTheRelation whether what is asked is what the relation being read itself works out
     * @param ofAStep       whether this is asked of a walk's step, for the reading of what the
     *                      walk hands it ({@link #handedToTheStep})
     */
    private record WhereOperatorsAnswer(NodeRead of, Core.Read apart, Core leftOut,
                                        Set<Core> making, boolean ofTheRelation, boolean ofAStep)
            implements OfACondition {

        static final ReadingQuestion<WhereOperatorsAnswer, OperatorsAnswer> ASKED =
                new ReadingQuestion<>(WhereOperatorsAnswer::workedOut);

        private OperatorsAnswer workedOut(InputReading.Answering by) {
            Pullback reading = new Pullback(by, ElementsNamed.NONE, ofTheRelation, making);
            if (ofAStep) {
                reading.askingWhereAStepAnswers.beginAs(true);
            }
            return reading.whereItsOperatorsAnswerApartFrom(of.node(), of.reads(), apart, leftOut);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof WhereOperatorsAnswer that && of.equals(that.of)
                    && apart == that.apart && leftOut == that.leftOut
                    && making.equals(that.making)
                    && ofTheRelation == that.ofTheRelation && ofAStep == that.ofAStep;
        }

        @Override
        public int hashCode() {
            return (of.hashCode() * 31 + System.identityHashCode(apart)) * 31
                    + System.identityHashCode(leftOut);
        }
    }

    /**
     * The same, of what the relation being read itself works out: its own operators, which the
     * reader of the relation reads, among them the divisions it divides by.
     */
    static OperatorsAnswer whereTheRelationsOwnOperatorsAnswer(Core body, InputReads reads,
                                                               InputReading read) {
        return read.settled(WhereOperatorsAnswer.ASKED,
                new WhereOperatorsAnswer(new NodeRead(body, reads), null, null, Set.of(),
                        true, false));
    }

    /**
     * The same, leaving out what may stop a run under {@code leftOut}, a node of {@code body}: a
     * comparison a closure the body applies holds, which is the relation's own working out and
     * is read as the relation reads it, at the application it is reached in as at every one
     * before. What the calls {@code makingWhatItReads} may themselves stop a run on is said by the
     * relation, and left out as well.
     */
    static OperatorsAnswer whereItsOperatorsAnswerLeavingOut(Core body, Core leftOut,
                                                             Set<Core> makingWhatItReads,
                                                             InputReads reads,
                                                             InputReading read) {
        return read.settled(WhereOperatorsAnswer.ASKED,
                new WhereOperatorsAnswer(new NodeRead(body, reads), null, leftOut,
                        makingWhatItReads, false, false));
    }

    /**
     * The same, leaving out the comparison {@code apart} is read in, where it is not null, and
     * the values of the names it reads: that arithmetic is the relation it states.
     *
     * <p>And which operators it works out may stop a run where nothing here says it: a quotient,
     * a join, a sum whose number has no representation here, or one over operands no form says.
     * Left out of {@code answers}, they are told apart from an operator that never stops, since a
     * reader that takes a run to get past them everywhere is wrong about the rows that arrive.
     */
    private OperatorsAnswer whereItsOperatorsAnswerApartFrom(Core body, InputReads reads,
                                                            Core.Read apart, Core leftOut) {
        Set<BindingId> ofTheRelation = apart == null ? Set.of()
                : WhatABodyBinds.in(body, read).namesReadBy(comparisonHolding(body, apart));
        Operators[] told = new Operators[1];
        List<ConstructionAsk> asked = new ArrayList<>();
        List<Derivation> atTheEnds = new ArrayList<>();
        List<Derivation> answers = inAComparisonsScope(true, () -> {
            if (apart == null) {
                operated.get().readWithin(body);
            }
            operatorsIn(body, reads, apart, ofTheRelation);
            if (apart == null) {
                operated.get().leaveOut(leftOut == null ? null : Core.withoutStanding(leftOut));
                leaveUnsaidWhatMayEndARunUnder(body, reads, null);
            }
            told[0] = operated.get();
            return whereEachOperatorAnswers(told[0], asked, atTheEnds);
        });
        return told[0].answer(bothOf(answers), asked, bothOf(atTheEnds));
    }

    /** What {@code parts} state together, or nothing where there are none. */
    private Optional<Proposition> bothOf(List<Derivation> parts) {
        Derivation both = null;
        for (Derivation one : parts) {
            both = both == null ? one : new Derivation.Joined(ConditionJoin.BOTH, both, one);
        }
        return both == null ? Optional.empty() : Optional.of(pulled(both).proposition());
    }

    /**
     * Every operator {@code e} works out on every run that works {@code e} out, told to
     * {@link #operated} — but those of the comparison {@code apart} is read in, and of the values
     * of {@code ofTheRelation}.
     *
     * <p>Told here and nowhere else, one node at a time as this walk reaches it, under the
     * application {@link Operators#application} it is reading: what an operator answers is read
     * of the node by a reading that tells nothing ({@link #quantities}), and then the walk goes on
     * into its parts. A reading of what a value comes to reads parts no run need work out — the
     * body of a closure on an element it is handed, the arms a value may be one of, an attempt that
     * stops halfway — and an operator it reads there is no operator of the run.
     */
    private void operatorsIn(Core standing, InputReads reads, Core.Read apart,
                             Set<BindingId> ofTheRelation) {
        Core e = Core.withoutStanding(standing);
        switch (e) {
            case Core.Binary binary when apart != null && binary.op().compares()
                    && WhatABodyReads.holds(binary, apart) -> { }
            case Core.Binary _, Core.Neg _ when isAnOperator(e) -> {
                anOperator(e, reads);
                operatorsInEveryPartOf(e, reads, apart, ofTheRelation);
            }
            case Core.Binary quotient when quotient.op() == BinOp.DIV -> {
                aDivision(quotient, reads);
                operatorsInEveryPartOf(e, reads, apart, ofTheRelation);
            }
            case Core.Construct construct -> {
                aConstruction(construct, reads);
                operatorsInEveryPartOf(e, reads, apart, ofTheRelation);
            }
            case Core.PreservedCall call -> {
                aDivision(call, reads);
                oneOperationOfTheLibrary(call, reads);
                operatorsInEveryPartOf(e, reads, apart, ofTheRelation);
            }
            case Core.LetIn li -> {
                if (li.binder() == null || !ofTheRelation.contains(li.binder().binding())) {
                    operatorsIn(li.value(), reads, apart, ofTheRelation);
                }
                operatorsIn(li.body(), quantities().inside(li, reads), apart, ofTheRelation);
            }
            case Core.Block block -> operatorsInEachApplicationOf(block, reads, apart,
                    ofTheRelation);
            default -> operatorsInEveryPartOf(e, reads, apart, ofTheRelation);
        }
    }

    /**
     * {@link #operatorsIn} the body of {@code block} on each application a run makes of it, with
     * its names as that application hands them ({@link #applicationsOf}): {@code x -> x + 1}
     * handed {@code [a, b]} works out {@code a + 1} and {@code b + 1}, which answer at different
     * rows.
     *
     * <p>Only where every run applies it to every element written out: an application a filter's
     * truth or an operation that stops early decides is made on some runs only, and its operators
     * are left where nothing is said of them, as an arm's are. An operator of the body is told of
     * for the body only where it was told of on every application ({@link Operators#toldOnEach}):
     * one an application read no form of is left unsaid at all of them.
     */
    private void operatorsInEachApplicationOf(Core.Block block, InputReads reads, Core.Read apart,
                                              Set<BindingId> ofTheRelation) {
        InputReads.Applications applications = applicationsOf(block, reads, read);
        // Applied on no run, its body works nothing out on any. Said only outside every closure:
        // inside one, another application around it may hand it elements.
        if (applications instanceof InputReads.Applications.NoneMade
                && operated.get().application() == null) {
            operated.get().appliedOnNoRun(block);
            return;
        }
        if (!(applications instanceof InputReads.Applications.Each(var each, var how))
                || how != HowAClosureIsApplied.TO_EVERY_ELEMENT
                || each.stream().anyMatch(one -> !one.keptWhere().isEmpty())) {
            return;
        }
        int from = operated.get().toldSoFar();
        for (InputReads.Applications.Made one : each) {
            try (Restore _ = operated.get().onTheApplication(one)) {
                operatorsIn(block.body(), one.reads(), apart, ofTheRelation);
            }
        }
        operated.get().toldOnEach(each, from);
    }

    /**
     * {@code operator}, a sum, a difference, a product or a negation, told where the arithmetic
     * composes it into a form, as its own account says it answers
     * ({@link AffineForms#whereItAnswers}).
     */
    private void anOperator(Core operator, InputReads reads) {
        LinearForm<Quantity> form = composedAs(operator, reads);
        if (form == null) {
            return;
        }
        WhereAnOperatorAnswers where = AffineForms.whereItAnswers(operator);
        operated.get().tell(operator, new Answers.AsAnOperator(form, where));
    }

    /**
     * {@code operation}, a quotient or a call of the library, told where it ends a run on its
     * divisor alone ({@link WhatARunMayEndFor#theDivisorItAloneStopsOn}) and that divisor is a number the arithmetic
     * composes into a form, as its own account says it answers
     * ({@link WhereAnOperatorAnswers}): where the divisor is not nought. What it answers is no
     * form of the input and is not told; what it is asked of is the divisor, so the form told is
     * the divisor's. An operation that ends a run on more than its divisor, and a divisor the
     * arithmetic does not compose, are left to what may end a run
     * ({@link #leaveUnsaidWhatMayEndARunUnder}). So is a division of the relation itself, whose
     * divisor the reader of the relation reads as it reads the rest of what the relation states:
     * told here too, the divisor would be held off nought twice.
     */
    private void aDivision(Core operation, InputReads reads) {
        Core divisor = WhatARunMayEndFor.theDivisorItAloneStopsOn(operation);
        if (theRelationReadsItsOwnDivisions || divisor == null
                || !(AffineForms.outcome(divisor, reads, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form))) {
            return;
        }
        operated.get().tell(operation, new Answers.AsAnOperator(form,
                new WhereAnOperatorAnswers.WhereTheDivisorIsNotNought()));
    }

    /** The number {@code e} comes to where no number of the input is in it, written out as the
     *  library's own bound arithmetic is handed it — or null where it is none, or has no such
     *  writing. */
    private BigDecimal writtenConstant(Core e, InputReads reads) {
        return AffineForms.outcome(e, reads, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form)
                && form.coefs().isEmpty()
                && form.constant().writtenDecimal()
                        instanceof ExactAnswer.Held<Optional<BigDecimal>> held
                ? held.value().orElse(null) : null;
    }

    /** The form {@code e} is composed as, or null where the arithmetic composes it as none
     *  ({@link #quantities(Core, Consumer)}) — or as more than one, which is no one account of
     *  where it answers. */
    private LinearForm<Quantity> composedAs(Core e, InputReads reads) {
        SequencedSet<LinearForm<Quantity>> composed = new LinkedHashSet<>();
        AffineForms.outcome(e, reads, quantities(e, composed::add));
        return composed.size() == 1 ? composed.getFirst() : null;
    }

    /**
     * {@code construct}, told where it makes a newtype over a number: on every run where no run is
     * refused by it ({@link #isRefusedByNoRun}), which is asked first and whatever form the number
     * has; else where the number is in the run the
     * clauses leave ({@link DeclaredBounds#whereMakingSucceeds}) where they leave one — over the
     * number's form, or the rounding it is of ({@link #madeOfARounding}). Untold where they leave
     * anything else, and so left where nothing is said of it.
     */
    private void aConstruction(Core.Construct construct, InputReads reads) {
        if (construct.values().size() != 1) {
            return;
        }
        TypeView made = TypeView.asWritten(Type.ref(construct.typeName()), read.rules().symbols(),
                read.rules().declarations().kinds(), read.rules().declarations().sums());
        if (!made.isWrapped()) {
            return;
        }
        if (isRefusedByNoRun(construct, reads)) {
            operated.get().tell(construct, new Answers.Anywhere());
            return;
        }
        WhereAnOperatorAnswers where =
                DeclaredBounds.whereMakingSucceeds(construct, made, read.ruleReading());
        LinearForm<Quantity> value = composedAs(construct, reads);
        if (value == null) {
            if (!madeOfARounding(construct, where, reads)) {
                madeOfANumberStandingWithinARun(construct, where, reads);
            }
            return;
        }
        if (where instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld held) {
            operated.get().tell(construct, new Answers.AsAnOperator(value, held));
        } else {
            madeOfANumberStandingWithinARun(construct, where, reads);
        }
    }

    /**
     * Whether no run is refused by {@code construct}: nothing governs what it builds, or the check
     * of the declarations discharges every clause of it from what they say of the parameters
     * alone. The check is the owner of that proof, so what it settles is not read again here, and
     * the number the construction is made of needs no form for it.
     *
     * <p>The clauses and nothing else: that a value is one the type admits is not that working
     * the number out completes. An operation under the number — a quotient, a sum — is read where
     * it is worked out, as every operation of the body is.
     */
    private boolean isRefusedByNoRun(Core.Construct construct, InputReads reads) {
        if (ClausesInOrder.at(construct, read.rules()).governsNothing()) {
            return true;
        }
        Core.FieldValue field = construct.values().getFirst();
        Denotation number = reads.standing(field.value(), read.rules().symbols(),
                read.rules().newtypes());
        Scope params = Scope.NONE;
        for (InputDomain.Parameter each : read.domain().parameters()) {
            params = params.with(each.binding(), each.name(), each.type());
        }
        return InvariantChecker.discharges(new Core.Construct(construct.typeName(),
                List.of(new Core.FieldValue(field.field(), number.value(), field.pos())),
                construct.type(), construct.lineage(), construct.pos()), read.ruleReading(),
                params, reads.valueTemplates());
    }

    /**
     * Where what {@code call}, an operation of the library, answers lies, as the library bounds
     * it by the arguments that are constants in {@code reads} ({@link ResultRange}) and as a choice
     * between two values keeps an end of them ({@link Extreme#boundsOf}).
     */
    private NumericDomain.Bounds whatTheLibraryBounds(Core.PreservedCall call, InputReads reads) {
        Function<Core, BigDecimal> constant = argument -> writtenConstant(argument, reads);
        return ResultRange.of(DefaultBoundOperationFacts.get().boundsOnTheResult(call.operation()),
                        CallArguments.readAs(call, constant))
                .meet(Extreme.boundsOf(call, constant));
    }

    /**
     * {@code call}, an operation of the library, told as the one operation it is where what stops
     * a run at it is a number the arithmetic composes: a total of a list written out, which the
     * library adds up exactly and holds to its type as a sum is held
     * ({@link GetsPast.WhereTheTotalFits}), and a number rounded to a whole one, held to the ends
     * of what the rounding answers
     * ({@link RoundedToAWholeNumber#whereTheRoundedNumberIsHeld}), and an operation whose answer
     * the arithmetic composes as a form of what it is handed and which ends a run only where that
     * answer has no place, held to the ends of the type it answers
     * ({@link AffineForms#whereTheLibraryAnswers}) — a date moved by a count of days answers where
     * the date and the days added is a date. The operations of what it is handed are told by the
     * walk into its parts.
     */
    private void oneOperationOfTheLibrary(Core.PreservedCall call, InputReads reads) {
        if (WhatARunMayEndFor.completionApartFromTheClosuresWrittenAtIt(call)
                instanceof GetsPast.WhereTheTotalFits) {
            LinearForm<Quantity> total = totalOfWrittenOut(call, reads);
            if (total != null) {
                operated.get().tell(call, new Answers.AsAnOperator(total,
                        WhereAnOperatorAnswers.ofATotal(call.type())));
            }
            return;
        }
        // Where the numbers it is handed lie within what its answer is held to, it answers on
        // every run and there is nothing to tell: what is said of where it answers is a statement
        // over the form of what it is handed, which a name given a value no form says has none of.
        if (comesToWhereItAnswers(call, reads)) {
            return;
        }
        Rounding rounding = roundingOf(call, reads);
        WhereAnOperatorAnswers.WhereItsExactValueIsHeld ends = rounding == null ? null
                : RoundedToAWholeNumber.whereTheRoundedNumberIsHeld(call.type(),
                        read.rules().declarations());
        if (ends != null) {
            operated.get().tell(call, new Answers.Rounded(rounding.before(), rounding.way(), ends));
            return;
        }
        WhereAnOperatorAnswers.WhereItsExactValueIsHeld held =
                AffineForms.whereAFormItIsHandedAnswers(call, read.rules().declarations());
        if (held != null) {
            LinearForm<Quantity> form = composedAs(call, reads);
            if (form != null) {
                operated.get().tell(call, new Answers.AsAnOperator(form, held));
            }
        }
    }

    /**
     * {@code construct}, a newtype of the type {@code made}, where it is made of a number rounded
     * to a whole one: told as the rounding held to the run the type's clauses leave, which is
     * where making answers ({@code where}, of {@link DeclaredBounds#whereMakingSucceeds}).
     * {@code Yen(Rational.toInt(DOWN, x / 3))} answers where {@code x / 3} rounds to a number at
     * least nought. Untold where the clauses leave anything else.
     */
    private boolean madeOfARounding(Core.Construct construct, WhereAnOperatorAnswers where,
                                    InputReads reads) {
        Rounding rounding = roundingOf(construct.values().getFirst().value(), reads);
        if (rounding == null) {
            return false;
        }
        if (where instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld run) {
            operated.get().tell(construct,
                    new Answers.Rounded(rounding.before(), rounding.way(), run));
        }
        return true;
    }

    /**
     * {@code construct}, a newtype over a number that no one form says where making answers for,
     * as the lesser of two numbers is: told as each end of the run making answers within
     * ({@code where}) standing of the number. Where the number is the lesser or the greater of
     * two, each end stands of the two as {@link Extreme#bothMustStandAt} says. Untold where making
     * answers over no run, or a number comes to no form.
     */
    private void madeOfANumberStandingWithinARun(Core.Construct construct,
                                                 WhereAnOperatorAnswers where, InputReads reads) {
        NumericDomain.Bounds run = switch (where) {
            case WhereAnOperatorAnswers.WhereItsNumberLiesWithin within -> within.run();
            case WhereAnOperatorAnswers.WhereItsExactValueIsHeld(var least, var greatest) ->
                    new NumericDomain.Bounds(
                            Endpoint.inclusive(Count.of(new BigDecimal(least))),
                            Endpoint.inclusive(Count.of(new BigDecimal(greatest))));
            case null, default -> null;
        };
        if (run == null) {
            return;
        }
        Core number = construct.values().getFirst().value();
        // Each end the run has, and no more: an end it has not is nothing asked, and a number that
        // comes to no form at an end it has leaves the construction untold.
        List<Answers.Stands> ends = new ArrayList<>();
        if (run.min() != null) {
            Optional<Answers.Stands> least = standsAt(number, reads, run.min(), true);
            if (least.isEmpty()) {
                return;
            }
            ends.add(least.get());
        }
        if (run.max() != null) {
            Optional<Answers.Stands> greatest = standsAt(number, reads, run.max(), false);
            if (greatest.isEmpty()) {
                return;
            }
            ends.add(greatest.get());
        }
        if (ends.isEmpty()) {
            return;
        }
        operated.get().tell(construct, new Answers.OfAChoice(ends.size() == 1 ? ends.getFirst()
                : new Answers.Stands.AllOf(ends.get(0), ends.get(1))));
    }

    /**
     * How {@code e} stands at {@code end}, the lower end of a run where {@code lower}: over the
     * form of the number where it is one, and where it is the lesser or the greater of two numbers,
     * over how each of them stands there. Empty where a number comes to no form.
     */
    private Optional<Answers.Stands> standsAt(Core e, InputReads reads, Endpoint end,
                                              boolean lower) {
        Denotation number = reads.standing(e, read.rules().symbols(), read.rules().newtypes());
        if (Core.withoutStanding(number.value()) instanceof Core.PreservedCall call
                && Extreme.keptBy(call) instanceof Extreme kept) {
            Optional<Answers.Stands> one = standsAt(call.args().get(0), number.at(), end, lower);
            Optional<Answers.Stands> other = standsAt(call.args().get(1), number.at(), end, lower);
            if (one.isEmpty() || other.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(kept.bothMustStandAt(lower)
                    ? new Answers.Stands.AllOf(one.get(), other.get())
                    : new Answers.Stands.OneOf(one.get(), other.get()));
        }
        if (!(AffineForms.outcome(number.value(), number.at(), quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form))
                || !(end.at() instanceof Count count)) {
            return Optional.empty();
        }
        Rel rel = lower ? (end.inclusive() ? Rel.GE : Rel.GT) : (end.inclusive() ? Rel.LE : Rel.LT);
        return Optional.of(new Answers.Stands.Of(form,
                new ConstantComparison.Against(rel, count.exactly())));
    }

    /** A number rounded to a whole one, the form of the number before rounding and the way. */
    private record Rounding(LinearForm<Quantity> before, WholeRounding way) {}

    /**
     * {@code e} as a rounding to a whole number with a policy written out
     * ({@link RoundedToAWholeNumber#written}) of a number the arithmetic composes, or null where
     * it is none.
     */
    private Rounding roundingOf(Core e, InputReads reads) {
        RoundedToAWholeNumber.Written written = writtenRounding(e, reads);
        return written != null && AffineForms.outcome(written.value(), reads, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var before)
                ? new Rounding(before, written.way()) : null;
    }

    /** {@link #operatorsIn} each part of {@code e} every run that works {@code e} out works out. */
    private void operatorsInEveryPartOf(Core e, InputReads reads, Core.Read apart,
                                        Set<BindingId> ofTheRelation) {
        for (Evaluated.Step step : Evaluated.inOrder(e)) {
            if (step instanceof Evaluated.Step.Always(Core part)) {
                operatorsIn(part, reads, apart, ofTheRelation);
            }
        }
    }

    /**
     * What may end a run anywhere under {@code standing}, whether or not it is worked out on every
     * run, left unsaid over what it reads — but the operators already told of, which
     * {@link #whereEachOperatorAnswers} says or leaves unsaid itself.
     *
     * <p>Asked of the owner of what a node ends a run for ({@link WhatARunMayEndFor}) at every
     * node, so that no kind of node is enumerated here: a quotient, a kernel call, a library
     * operation, a construction and a call this does not know the callee of are all one question,
     * and a kind added to the IR is answered there. And under every part and not only those that
     * always run: a part worked out on some runs ends those runs, and the rows that arrive are the
     * rows of the others — which is no narrowing, since it is not known which, and is a place the
     * run may stop on.
     *
     * <p>A call of an operation of the library handed closures written at it is asked apart from
     * them ({@link WhatARunMayEndFor#itselfApartFromTheClosuresWrittenAtIt}): each is a child of
     * the call, and its body is asked here below, under the places its names stand for.
     *
     * <p>One whose owner says where it answers — where the collection it answers fits — is owed
     * as that ({@link StopObligation}) and ties nothing: a reader shows some run gets past it, or
     * holds the places it reads as ones it may stop on. One that answers where the numbers it is
     * handed say, which no such proof is about, ties the places it reads as an operation nothing
     * says the answers of does ({@link #owedAProof}).
     *
     * <p>Nothing in a closure no run applies ({@link Operators#neverApplied}): it ends no run. Nor
     * does a construction that no clause of its type refuses a run of, an operation that comes
     * to a number where it answers whatever its operands come to ({@link #completionOf}): what
     * those operands work out is still asked below.
     */
    private void leaveUnsaidWhatMayEndARunUnder(Core standing, InputReads reads, Bound bound) {
        Core e = Core.withoutStanding(standing);
        Operators operators = operated.get();
        if (e == operators.leftOut()) {
            operators.relationIsInside(bound == null ? WorkedOutWhere.ALWAYS : bound.where());
            return;
        }
        if (operators.isAppliedOnNoRun(e)) {
            return;
        }
        operators.readAt(e, reads);
        boolean told = operators.toldWhereverItRuns(e) || operators.toldWhereverItRuns(standing)
                || (!(e instanceof Core.Construct) && callsMakingWhatTheRelationReads.contains(e));
        GetsPast completion = told ? null : completionOf(e, reads);
        if (!told && !(completion instanceof GetsPast.Always)) {
            WorkedOutWhere where = bound == null ? WorkedOutWhere.ALWAYS : bound.where();
            operators.beginGroup(where);
            boolean[] hasOperands = {false};
            boolean elsewhereBefore = operators.unsaidElsewhere();
            // A quotient or a remainder stops where its divisor is nought, and what it divides is
            // no part of it.
            Core divisor = WhatARunMayEndFor.theDivisorItAloneStopsOn(e);
            Core.forEachChild(e, operand -> {
                if (divisor != null && operand != divisor) {
                    return;
                }
                hasOperands[0] = true;
                leaveUnsaidOverWhatItReads(operand, reads, bound);
            });
            if (!hasOperands[0]) {
                operators.leaveUnsaidOverUnreadOperands();
            }
            // What stops no run is said by its owner, and a place that is not named is not that: an
            // operation nothing says completes, reading no place, may still stop a run on a
            // number no place holds — a divisor that is nought however it is written.
            if (!owedAProof(completion) && operators.noPlaceUnsaidInTheGroup()
                    && operators.unsaidElsewhere() == elsewhereBefore
                    && !isProvenToComplete(e, divisor, reads)) {
                operators.leaveUnsaidOverUnreadOperands();
            }
            if (operators.owesWithin() && owedAProof(completion)) {
                operators.owe(e, elsewhereBefore, completion, where);
            }
        }
        SeededWalk walk = e instanceof Core.PreservedCall call
                ? SeededWalk.enteredHoweverFar(call, blocksAt(new Denotation(call, reads))) : null;
        KeyedAccumulation filed = walk == null ? null
                : KeyedAccumulation.of(e, reads, sides(), blocksAt(new Denotation(e, reads)));
        // Each child is read with what the names hold around this node, which is put back after
        // each: what the walk makes of them for one child is not what it makes for the next.
        Function<Core, UnaryOperator<WhatTheStepsNamesHold>> under = child -> around ->
                walk != null ? around.inTheWalk(walk.step(), filed, child) : around.under(e, child);
        // What a child is read in is the scope's own answer ({@link ScopeStep}), for every
        // step but the names this walk accounts for itself: a closure's parameters
        // ({@link #boundInside}). The same answer is asked where the operand a number is made
        // of is read ({@link #leaveUnsaidOverWhereItStands}), so a name an arm binds is read
        // in one world whichever walk meets it.
        BiConsumer<Core, ScopeStep> visit = (child, step) -> {
            InputReads within = reads;
            Bound inside = bound;
            try (Restore _ = operators.withTheStepsNamesFrom(under.apply(child))) {
                if (Core.withoutStanding(child) instanceof Core.Block block) {
                    inside = boundInside(e, block, reads, bound);
                } else if (!(step instanceof ScopeStep.Block)) {
                    within = reads.entering(step, read.rules().symbols(),
                            read.rules().newtypes());
                }
                if (walk != null && Core.withoutStanding(child) == walk.step()) {
                    leaveUnsaidUnderEachApplicationOf(walk, child, within, inside);
                } else {
                    leaveUnsaidWhatMayEndARunUnder(child, within, inside);
                }
            }
        };
        if (e instanceof Core.IfConstructed attempt) {
            WhatARunMayEndFor.forEachWorkedOut(attempt, visit);
        } else {
            ScopeStep.forEachChild(e, visit);
        }
    }

    /**
     * {@link #leaveUnsaidWhatMayEndARunUnder} {@code step}, the step of {@code walk} written at it,
     * on the applications a run makes of it: the first, handed the seed for what the walk
     * carries, with the rest of the run; and every one as the step stands, owed only of a run
     * walking more than one element ({@link AfterTheFirst}).
     *
     * <p>A run walking one element makes the first application and no other, so what the step may
     * stop it on is what the step works out of the seed and that element: {@code acc + i.price}
     * from {@code 0} is {@code i.price}, an {@code Int} wherever the element is one. What it
     * carries into a later application is made of the elements before, and a run reaching one is
     * a run walking more. That is what the applications before the one a comparison is reached in
     * are to a reader, and it is told the two the same way.
     */
    private void leaveUnsaidUnderEachApplicationOf(SeededWalk walk, Core step, InputReads reads,
                                                   Bound bound) {
        leaveUnsaidWhatMayEndARunUnder(step, reads.handing(walk.accumulator().binding(),
                new Denotation(walk.seed(), reads), read.rules().newtypes()), bound);
        Operators first = operated.get();
        Operators rest = first.ofTheApplicationsAfterTheFirst();
        try (Restore _ = operated.set(rest)) {
            leaveUnsaidWhatMayEndARunUnder(step, reads, bound);
        }
        OperatorsAnswer afterIt = rest.leftUnsaid();
        if (!afterIt.leavesNothingUnsaid()) {
            first.afterTheFirst(new AfterTheFirst(walk.container(), reads, afterIt));
        }
    }

    /**
     * What the names a walk that files under each key binds in its step to the value found under
     * the key hold ({@link KeyedAccumulation.Found}), where the walk of what may end a run stands.
     *
     * <p>Such a name holds what the walk's law says of every value found
     * ({@link KeyedAccumulation.Filed.Counted#endsOfWhatIsFound}), and is given it where it
     * receives the value: under the part of the site that binds it, in the step written at the
     * walk. The site is looked for in that step only — the walk's seed, what it walks, and the
     * step of a walk inside look for their own — since the law is of the values the walk hands
     * its step. Once given, the name holds the range wherever it is read under that part, since
     * one binder binds it and nothing else does.
     *
     * @param found where the step of the walk around binds the value found, until the walk of
     *              what may end a run reaches it; null elsewhere
     * @param range what the name bound at {@code found} holds, where {@code found} is not null
     * @param held  every name given a range here, with it
     */
    record WhatTheStepsNamesHold(KeyedAccumulation.Found found, FormRange range,
                                 Map<BindingId, FormRange> held) {

        static final WhatTheStepsNamesHold NOTHING =
                new WhatTheStepsNamesHold(null, null, Map.of());

        /** What is held at {@code child}, a part of a walk whose step is {@code step}, read as
         *  {@code filed} where that is not null: in the step, where it binds the value found. */
        WhatTheStepsNamesHold inTheWalk(Core step, KeyedAccumulation filed, Core child) {
            List<ExactRatio> ends = Core.withoutStanding(child) == step && filed != null
                    && filed.found() != null
                    && filed.filed() instanceof KeyedAccumulation.Filed.Counted counted
                    ? counted.endsOfWhatIsFound() : List.of();
            return ends.isEmpty() ? new WhatTheStepsNamesHold(null, null, held)
                    : new WhatTheStepsNamesHold(filed.found(),
                            new FormRange(ends.getFirst(), ends.getLast()), held);
        }

        /** What is held at {@code child}, a part of {@code e} that is no walk: at the site, the
         *  name it binds under the part that binds it. */
        WhatTheStepsNamesHold under(Core e, Core child) {
            if (found == null || e != found.site()) {
                return this;
            }
            if (Core.withoutStanding(child) != Core.withoutStanding(found.under())) {
                return new WhatTheStepsNamesHold(null, null, held);
            }
            Map<BindingId, FormRange> more = new HashMap<>(held);
            more.put(found.name(), range);
            return new WhatTheStepsNamesHold(null, null, Map.copyOf(more));
        }

        /** What {@code name} holds here, or null where it is given nothing. */
        FormRange of(BindingId name) {
            return held.get(name);
        }
    }

    /**
     * What a run gets past at {@code e}, apart from the closures written at it: on every run,
     * where it is a construction no clause of its type refuses
     * ({@link WorkedOutToReachIt#aConstructionEndsNoRun}), a reference to a value whose definition
     * ends no run ({@link WorkedOutToReachIt#endsNoRun}), comes to a number where it answers
     * whatever its operands are ({@link #comesToWhereItAnswers}); else as the owner of what a node
     * ends a run for says ({@link WhatARunMayEndFor}). An operation answering where the collection
     * it answers fits is owed ({@link StopObligation}), and a reader asks how many its collections
     * hold on the runs it reads.
     *
     * <p>Of the runs this reading is about, which are those of the rows a model's examples and a
     * search build, and not of every value an operation can be handed: an {@link GetsPast.Always}
     * here says a run of such a row gets past, where the owner's own account says where every run
     * does. The two are told apart by where this is read, which is nowhere a contract of an
     * operation is.
     */
    private GetsPast completionOf(Core e, InputReads reads) {
        if (endsNoRunWhereItsOwnerSays(e, reads) || comesToWhereItAnswers(e, reads)) {
            return new GetsPast.Always();
        }
        return ARowsRun.completionOf(e, read.rules().declarations().answers());
    }

    /**
     * Whether {@code e} ends no run, where {@link WhatARunMayEndFor#itself} leaves a node unknown
     * because what working it out ends a run for is its owner's: a construction's is its type's
     * invariant, and a reference to a value's is the value's definition. Either is asked of the
     * reader that follows both ({@link WorkedOutToReachIt}), so that a reference is no less read
     * than the definition it stands for.
     */
    private boolean endsNoRunWhereItsOwnerSays(Core e, InputReads reads) {
        return switch (Core.withoutStanding(e)) {
            case Core.Construct made ->
                    WorkedOutToReachIt.of(read).aConstructionEndsNoRun(made, reads);
            case Core.MaterialisedValue _ ->
                    WorkedOutToReachIt.of(read).endsNoRun(new Denotation(e, reads));
            default -> false;
        };
    }

    /**
     * Whether an operation answering where {@code completion} says, not shown to answer on every
     * run, is owed a proof that some run gets past it ({@link StopObligation}): where it answers
     * turns on how many the collections it builds hold, or on the text it converts, and a reader
     * shows that of a witness ({@link ContainerSizesUnderAWitness}). A product of a list's numbers,
     * a span between two numbers, a whole-number quotient and a whole number made of a number turn
     * on the numbers the places they read hold, which that reader does not read, and a text built
     * of texts on how long each is, so they tie the places they read as an operation nothing says
     * the answers of does.
     */
    private static boolean owedAProof(GetsPast completion) {
        return switch (completion) {
            case GetsPast.WhereTheAnswerFits _, GetsPast.WhereTheTotalFits _,
                 GetsPast.WhereTheTextFits _ -> true;
            case GetsPast.WhereTheProductFits _, GetsPast.WhereTheSpanFits _,
                 GetsPast.WhereTheQuotientFits _, GetsPast.WhereTheRoundedNumberFits _,
                 GetsPast.WhereTheWholeNumberFits _, GetsPast.WhereTheTextBuiltFits _,
                 GetsPast.Always _, GetsPast.NotKnown _ -> false;
        };
    }

    /**
     * Whether {@code e}, an operation that reads no place, is shown to stop no run: it is a
     * constant the fold reaches, which the fold does not where the run time aborts
     * ({@link ConstantAlgebra}), or it stops a run on {@code divisor} alone and the divisor is a
     * number whatever expression came to it, and not nought.
     */
    private boolean isProvenToComplete(Core e, Core divisor, InputReads reads) {
        if (folded(e, reads).isPresent()) {
            return true;
        }
        // An operation that ends a run only where its answer has no place, whose answer is a
        // container written out: the walk writes out no more elements than a walk is bounded to,
        // which is a long way under what a container holds.
        if (WhatARunMayEndFor.itself(e) instanceof WhatARunMayEndFor.Endings.Known(var kinds)
                && !kinds.kinds().isEmpty()
                && kinds.kinds().stream().allMatch(kind -> kind == AbortKind.REQUIRED_FORM_HAS_NO_PLACE)
                && WrittenOutElements.sizeOf(reads.standing(e, read.rules().symbols(),
                        read.rules().newtypes()), read.rules().symbols(),
                        read.rules().newtypes()).isPresent()) {
            return true;
        }
        return divisor != null && AffineForms.outcome(divisor, reads, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form)
                && form.coefs().isEmpty() && !form.constant().isZero();
    }

    /**
     * Whether {@code e}, worked out over operands that came to numbers, comes to a number where
     * its own account says it answers: an operator whose number an {@code Int} holds, a rounding
     * whose whole number its type holds ({@link RoundedToAWholeNumber#whereTheRoundedNumberIsHeld}),
     * an operation that ends a run only where the form it is handed has no place
     * ({@link AffineForms#whereAFormItIsHandedAnswers}), a total held to its type once it is added
     * up exactly ({@link GetsPast.WhereTheTotalFits}), a product held to its type once it is
     * multiplied out exactly ({@link GetsPast.WhereTheProductFits}) — and the number it comes to,
     * before it is held to anything, lies there whatever its operands are ({@link #exactRangeOf}).
     * A total of what an element meets is a count, which comes to no more than a list holds: it
     * is an {@code Int} on every run. And an operation that ends a run only past what a
     * {@code String} or a collection holds, on every run of a row
     * ({@link ARowsRun}). A whole-number quotient that stops only
     * on the least {@code Int} divided by minus one ({@link GetsPast.WhereTheQuotientFits}), where
     * what it divides never comes to the least or what it divides by never to minus one
     * ({@link #theQuotientFits}). A
     * whole number made of a number only where it is whole
     * ({@link GetsPast.WhereTheWholeNumberFits}), where every whole number the number comes to is
     * an {@code Int} ({@link #theWholeNumberFits}).
     *
     * <p>Of {@code e} alone. What its operands work out stops a run or not as each of them says,
     * and is asked of each: {@code Int.floorMod(m - k, 12) + 1} adds within an {@code Int}
     * whatever {@code m - k} is, and {@code m - k} may still pass one.
     */
    private boolean comesToWhereItAnswers(Core e, InputReads reads) {
        if (ARowsRun.completionOf(e, read.rules().declarations().answers())
                instanceof GetsPast.Always) {
            return true;
        }
        if (Core.withoutStanding(e) instanceof Core.PreservedCall call) {
            GetsPast completion = WhatARunMayEndFor.completionApartFromTheClosuresWrittenAtIt(call);
            if (completion instanceof GetsPast.WhereTheQuotientFits(int dividend, int divisor)) {
                return theQuotientFits(call, dividend, divisor, reads);
            }
            if (completion instanceof GetsPast.WhereTheWholeNumberFits(int operand)) {
                return theWholeNumberFits(call, operand, reads);
            }
        }
        WhereAnOperatorAnswers.WhereItsExactValueIsHeld held = whereItsNumberIsHeld(e);
        FormRange range = held == null ? null : exactRangeOf(e, reads);
        return range != null && range.liesWithin(held.least(), held.greatest());
    }

    /**
     * Whether the quotient of the operand of {@code call} at {@code dividend} by the one at
     * {@code divisor} is an {@code Int} on every run that works it out: what it divides comes to
     * no less than one above the least {@code Int} ({@link #exactRangeOf}), or what it divides by
     * never comes to minus one. Either keeps the run off the one pair whose quotient no
     * {@code Int} holds.
     */
    private boolean theQuotientFits(Core.PreservedCall call, int dividend, int divisor,
                                    InputReads reads) {
        WhereAnOperatorAnswers.WhereItsExactValueIsHeld ofAnInt = whereAnIntIsHeld();
        if (ofAnInt == null || dividend >= call.args().size() || divisor >= call.args().size()) {
            return false;
        }
        FormRange divided = exactRangeOf(call.args().get(dividend), reads);
        FormRange by = exactRangeOf(call.args().get(divisor), reads);
        return (divided != null && divided.least().compareTo(ExactRatio.of(ofAnInt.least())) > 0)
                || (by != null && !by.holds(ExactRatio.of(-1)));
    }

    /**
     * Whether every whole number the operand of {@code call} at {@code operand} comes to on a run
     * that works it out is an {@code Int}: from the least whole number at least the least it
     * comes to, to the greatest at most the greatest ({@link #exactRangeOf}). A number that comes
     * to no whole number is a case on every run.
     */
    private boolean theWholeNumberFits(Core.PreservedCall call, int operand, InputReads reads) {
        WhereAnOperatorAnswers.WhereItsExactValueIsHeld ofAnInt = whereAnIntIsHeld();
        FormRange range = ofAnInt == null || operand >= call.args().size() ? null
                : exactRangeOf(call.args().get(operand), reads);
        BigInteger least = range == null ? null : range.least().ceiling().orNull();
        BigInteger greatest = range == null ? null : range.greatest().floor().orNull();
        if (least == null || greatest == null) {
            return false;
        }
        return least.compareTo(greatest) > 0
                || (least.compareTo(ofAnInt.least()) >= 0
                        && greatest.compareTo(ofAnInt.greatest()) <= 0);
    }

    /** The least and the greatest an {@code Int} holds, which a whole number made of a number
     *  is held to as a rounded one is ({@link RoundedToAWholeNumber#whereTheRoundedNumberIsHeld}),
     *  or null where the declarations name no ends of it. */
    private WhereAnOperatorAnswers.WhereItsExactValueIsHeld whereAnIntIsHeld() {
        return RoundedToAWholeNumber.whereTheRoundedNumberIsHeld(Type.INT,
                read.rules().declarations());
    }

    /** Where {@code e} answers as the number it comes to is held, or null where its account is
     *  anything else, or it is none of the operations {@link #comesToWhereItAnswers} reads. */
    private WhereAnOperatorAnswers.WhereItsExactValueIsHeld whereItsNumberIsHeld(Core e) {
        Core here = Core.withoutStanding(e);
        if (isAnOperator(here)) {
            return AffineForms.whereItAnswers(here)
                    instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld held ? held : null;
        }
        if (!(here instanceof Core.PreservedCall call)) {
            return null;
        }
        GetsPast completion = WhatARunMayEndFor.completionApartFromTheClosuresWrittenAtIt(call);
        if (completion instanceof GetsPast.WhereTheTotalFits) {
            return WhereAnOperatorAnswers.ofATotal(call.type())
                    instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld held ? held : null;
        }
        if (completion instanceof GetsPast.WhereTheProductFits) {
            return WhereAnOperatorAnswers.ofAProduct(call.type())
                    instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld held ? held : null;
        }
        return completion instanceof GetsPast.WhereTheRoundedNumberFits
                ? RoundedToAWholeNumber.whereTheRoundedNumberIsHeld(call.type(),
                        read.rules().declarations())
                : AffineForms.whereAFormItIsHandedAnswers(call, read.rules().declarations());
    }

    /** Whether {@code e} is a sum, a difference, a product or a negation. */
    private static boolean isAnOperator(Core e) {
        Core here = Core.withoutStanding(e);
        return here instanceof Core.Neg || (here instanceof Core.Binary binary
                && (binary.op() == BinOp.ADD || binary.op() == BinOp.SUB
                        || binary.op() == BinOp.MUL));
    }

    /** {@code e} as a rounding to a whole number with its policy written out, the policy read
     *  where it stands in {@code reads} ({@link RoundedToAWholeNumber#written}), or null. */
    private RoundedToAWholeNumber.Written writtenRounding(Core e, InputReads reads) {
        return RoundedToAWholeNumber.written(e,
                policy -> WrittenOutElements.reading(read.rules().symbols(),
                        read.rules().newtypes()).standing(policy, reads).value(),
                read.rules().declarations().answers());
    }

    /**
     * The numbers {@code e} comes to on every run that works it out, as a number and before it is
     * held to its type — or null where they are not known: what the arithmetic composes it as,
     * over the numbers each says it lies between ({@link FormRange#ofNumbers}), held to what the
     * declarations say of it where it is a form of numbers of the input
     * ({@link FormRange#heldWhereItIsOfTheInput}); a number rounded
     * to a whole one, the numbers the ends of what it rounds round to, since rounding keeps their
     * order, and where the way it rounds is not written, from the greatest whole number at most
     * the least end to the least at least the greatest ({@link FormRange#roundedEitherWay}),
     * which every way lands within; the product of a list written out, what its elements come to
     * multiplied ({@link #productOfWrittenOut}); a whole number another operation of the library
     * answers, where the library bounds it ({@link #whatTheLibraryBounds}) — a remainder by a divisor below nought as by one above; a
     * name the step of a walk around binds to the value found under a key, what the walk's law
     * says it holds there ({@link WhatTheStepsNamesHold}), where nothing else says; the body of a
     * {@code let}; a choice, what its arms hold together ({@link #exactRangeOfTheArms}); the value
     * of a newtype, what its rules leave it, which meets what the arithmetic composes where it
     * composes the number as a place ({@link DeclaredBounds#ofTheValueReadOff}); and a sum, a
     * difference, a product or a negation of numbers each of which is known, where the arithmetic
     * composes it as no form; and a quotient by a whole number, which lies no farther from nought
     * than what it divides ({@link FormRange#quotientByAWholeNumber}).
     */
    private FormRange exactRangeOf(Core e, InputReads reads) {
        return exactRangeOf(e, reads, new HashMap<>());
    }

    /**
     * The same, with {@code known} the numbers the names met on the way to {@code e} come to, each
     * with the reading it was worked out in. A name bound to a value of names bound to values is
     * read once for each way it is reached, which doubles at each binding that reads the one
     * before it twice; the answer is of the name and the reading, so it is worked out once.
     */
    private FormRange exactRangeOf(Core e, InputReads reads,
                                   Map<BindingId, RangeOfAName> known) {
        DeclaredBounds.Range leftByTheRules = DeclaredBounds.ofTheValueReadOff(e, read.rules(),
                read.rules().newtypes(), read.ruleReading());
        FormRange ofTheNewtype = leftByTheRules == null ? null
                : FormRange.ofWhatTheRulesLeave(leftByTheRules);
        if (AffineForms.outcome(e, reads, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form)) {
            FormRange composed = rangeOfAComposedForm(form, reads, known);
            if (composed != null) {
                return ofTheNewtype == null ? composed : composed.meet(ofTheNewtype);
            }
        }
        RoundedToAWholeNumber.Written rounding = writtenRounding(e, reads);
        if (rounding != null) {
            FormRange before = exactRangeOf(rounding.value(), reads, known);
            ExactRatio least = before == null ? null : rounding.roundedFrom(before.least());
            ExactRatio greatest = before == null ? null : rounding.roundedFrom(before.greatest());
            return least == null || greatest == null ? null : new FormRange(least, greatest);
        }
        FormRange ofAForm = exactRangeOfAFormItIsHanded(e, reads, known);
        if (ofAForm != null) {
            return ofNewtype(ofAForm, ofTheNewtype);
        }
        // A call of an operation that computes what an operator does is that operator over its
        // arguments, as the arithmetic reads it ({@link AffineForms#asOperator}), so its numbers are
        // those of the operator below.
        Core here = Core.withoutStanding(AffineForms.asOperator(e));
        if (here instanceof Core.PreservedCall call) {
            GetsPast completion = WhatARunMayEndFor.completionApartFromTheClosuresWrittenAtIt(call);
            if (completion instanceof GetsPast.WhereTheProductFits(int operand)) {
                return operand < call.args().size()
                        ? productOfWrittenOut(call.args().get(operand), reads, known) : null;
            }
            if (completion instanceof GetsPast.WhereTheRoundedNumberFits(int operand)) {
                return operand < call.args().size() ? FormRange.roundedEitherWay(
                        exactRangeOf(call.args().get(operand), reads, known)) : null;
            }
            return call.type() == Type.INT
                    ? FormRange.ofTheWholeNumbersIn(whatTheLibraryBounds(call, reads)) : null;
        }
        if (here instanceof Core.Read name) {
            return exactRangeOfAName(name.binding(), reads, known);
        }
        if (here instanceof Core.LetIn li) {
            return exactRangeOf(li.body(), quantities().inside(li, reads), known);
        }
        if (here instanceof Core.FieldAccess || here instanceof Core.FieldProjection) {
            return ofTheNewtype;
        }
        // Every choice {@link Choice#of} reads, so that the arms of an attempt to build a value are
        // joined as those of an if and of a match are. The range is the one a run that comes out
        // has; whether the attempt itself stops a run is asked of the stops, not of this.
        if (here instanceof Core.If || here instanceof Core.Match
                || here instanceof Core.IfConstructed) {
            return exactRangeOfTheArms(Choice.of(here), reads, known);
        }
        if (here instanceof Core.Binary quotient && quotient.op() == BinOp.DIV
                && quotient.right().type() == Type.INT) {
            return FormRange.quotientByAWholeNumber(
                    exactRangeOf(quotient.left(), reads, known),
                    exactRangeOf(quotient.right(), reads, known));
        }
        if (!isAnOperator(here)) {
            return null;
        }
        return switch (here) {
            case Core.Neg negated -> FormRange.negated(
                    exactRangeOf(negated.operand(), reads, known));
            case Core.Binary binary -> FormRange.combined(binary.op(),
                    exactRangeOf(binary.left(), reads, known),
                    exactRangeOf(binary.right(), reads, known));
            default -> null;
        };
    }

    /**
     * The numbers {@code e} comes to, where it is a call of an operation the library says answers
     * a form of its arguments, over the numbers each of those arguments comes to — for the
     * arguments the arithmetic composes as no form, which the composition above does not reach.
     * Null where it is no such call or some argument's numbers are not known.
     */
    private FormRange exactRangeOfAFormItIsHanded(Core e, InputReads reads,
                                                  Map<BindingId, RangeOfAName> known) {
        AnOperationApplied applied = AnOperationApplied.of(Core.withoutStanding(e));
        LinearForm<DeclaredArgument> form = applied == null ? null
                : DefaultBoundOperationFacts.get().answersAFormOfItsArguments(applied.operation());
        if (form == null) {
            return null;
        }
        return FormRange.of(form, argument -> {
            Core handed = applied.argument(argument);
            return handed == null ? null : exactRangeOf(handed, reads, known);
        });
    }

    private static FormRange ofNewtype(FormRange range, FormRange ofTheNewtype) {
        return ofTheNewtype == null ? range : range.meet(ofTheNewtype);
    }

    /**
     * The numbers {@code form}, what the arithmetic composed a number as, comes to: over the
     * numbers each of its atoms says it lies between ({@link FormRange#ofNumbers}), held to what
     * the declarations say of it where it is a form of numbers of the input
     * ({@link FormRange#heldWhereItIsOfTheInput}). Null where some atom's numbers are not known.
     */
    private FormRange rangeOfAComposedForm(LinearForm<Quantity> form, InputReads reads,
                                           Map<BindingId, RangeOfAName> known) {
        FormRange composed = FormRange.ofNumbers(form, read,
                name -> exactRangeOfAName(name, reads, known));
        return composed == null ? null : composed.heldWhereItIsOfTheInput(form, read);
    }

    /** What a name comes to, worked out in {@code at}, which is the reading it holds in. */
    private record RangeOfAName(InputReads at, FormRange range) {}

    /**
     * The numbers a name bound to a value comes to, which are those of the value it is given where
     * the reading of the input says the two are one value ({@link ReadMeaning.Through}) — or null
     * where it says anything else, or the value's numbers are not known. Asked of the value and
     * not of what the arithmetic composes the name as: a value that composes as no form has no
     * form to read, and the numbers it lies between are no less known for that.
     */
    private FormRange exactRangeOfAName(BindingId name, InputReads reads,
                                        Map<BindingId, RangeOfAName> known) {
        FormRange ofAStep = operated.get().rangeOfAStepsName(name);
        if (ofAStep != null) {
            return ofAStep;
        }
        Denotation bound = reads.boundValue(name);
        if (bound == null) {
            return null;
        }
        // Held to the reading and not to the name alone: a reading that chose an arm may leave the
        // name a narrower run than the one that did not.
        RangeOfAName already = known.get(name);
        if (already != null && already.at() == bound.at()) {
            return already.range();
        }
        FormRange range = exactRangeOf(bound.value(), bound.at(), known);
        known.put(name, new RangeOfAName(bound.at(), range));
        return range;
    }

    /**
     * The numbers a choice comes to on every run that works it out: the smallest range holding
     * what each of its arms comes to, an arm read where the choice of it binds its names. Null
     * where any arm's numbers are not known, since the arm may be the one a run takes.
     */
    private FormRange exactRangeOfTheArms(Choice choice, InputReads reads,
                                          Map<BindingId, RangeOfAName> known) {
        FormRange joined = null;
        for (Choice.Arm arm : choice.arms()) {
            FormRange of = exactRangeOf(arm.answers(), reads.choosing(arm.decidedBy(),
                    read.rules().symbols(), read.rules().newtypes()), known);
            if (of == null) {
                return null;
            }
            joined = joined == null ? of : joined.hull(of);
        }
        return joined;
    }

    /**
     * The numbers the exact product of what {@code list} holds comes to on every run that works it
     * out, where it is a list written out: one, multiplied by what each element comes to in turn
     * ({@link FormRange#combined}), which takes a factor below nought and a nought as the product
     * of the ends does. An element there on some rows and not on others multiplies by one where it
     * is not. Null where the list is not written out, or some element's numbers are not known.
     */
    private FormRange productOfWrittenOut(Core list, InputReads reads,
                                          Map<BindingId, RangeOfAName> known) {
        Denotation container = reads.standing(list, read.rules().symbols(),
                read.rules().newtypes());
        if (!(WrittenOutElements.of(container, read.rules().symbols(), read.rules().newtypes())
                instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        FormRange one = new FormRange(ExactRatio.ONE, ExactRatio.ONE);
        FormRange product = one;
        for (ReadMeaning.Occurrence element : each.asWritten()) {
            FormRange factor = exactRangeOf(element.value().value(), element.value().at(), known);
            if (factor == null) {
                return null;
            }
            product = FormRange.combined(BinOp.MUL, product,
                    element.keptWhere().isEmpty() ? factor : factor.hull(one));
            if (product == null) {
                return null;
            }
        }
        return product;
    }

    /**
     * The names {@code block}, an argument of {@code applied}, binds, and the places they stand
     * for: what an operation of the library applies a closure to is what its other arguments hold,
     * so a name the closure binds is read off the places those read — and none this can name where
     * the closure is not an argument of such a call, which is applied to what its applications
     * say.
     */
    private Bound boundInside(Core applied, Core.Block block, InputReads reads, Bound outer) {
        Set<BindingId> names = new HashSet<>(outer == null ? Set.of() : outer.names());
        block.params().forEach(binder -> names.add(binder.binding()));
        Set<TermPath> standFor = null;
        Core call = Core.withoutStanding(applied);
        if (call instanceof Core.Call || call instanceof Core.PreservedCall
                || call instanceof Core.Apply) {
            Operators others = new Operators();
            try (Restore _ = operated.set(others)) {
                Core.forEachChild(applied, part -> {
                    if (!(Core.withoutStanding(part) instanceof Core.Block)) {
                        leaveUnsaidOverWhatItReads(part, reads, outer);
                    }
                });
            }
            if (!others.unsaidElsewhere() &&(outer == null || outer.standFor() != null)) {
                standFor = others.everyPlaceUnsaid();
                if (outer != null) {
                    standFor.addAll(outer.standFor());
                }
            }
        }
        WorkedOutWhere around = outer == null ? WorkedOutWhere.ALWAYS : outer.where();
        WorkedOutWhere where = switch (applicationsOf(block, reads, read)) {
            // Applied over what the input holds: a run is inside only where one of those holds
            // something, and where that is not read back to places nothing is said of it.
            case InputReads.Applications.NoneHanded _ ->
                    containersTheClosureIsAppliedOver(block, reads).map(around::and)
                            .orElseGet(around::notSaid);
            // Applied to values written out, or to none: no container of the input is asked.
            case InputReads.Applications.Each _, InputReads.Applications.NoneMade _ -> around;
            case InputReads.Applications.Unsaid _, InputReads.Applications.MoreThanAreRead _,
                 InputReads.Applications.PastWhatIsWrittenOut _ -> around.notSaid();
        };
        return new Bound(names, standFor, where);
    }

    /**
     * The containers of the input {@code block}, a closure an operation applies, is applied over,
     * of which one holding something is what a run being inside it comes to — or empty where that
     * is not said of every container it is applied over.
     *
     * <p>A closure is applied over the elements of a container, or the one value of an option, so
     * a run is inside it only where one of them holds something. What an option holding a value
     * comes to is what the library says of the operation that made it
     * ({@link #ofAPresence}): the map a lookup is made in, through {@code Option.map} of another
     * option and what binds names around it. A container that is no position of the input and no
     * map filed under the keys of one is not read back to a place.
     */
    private Optional<WorkedOutWhere> containersTheClosureIsAppliedOver(Core.Block block,
                                                                       InputReads reads) {
        List<InputReads.AppliedOver> over = reads.containersAppliedOver(block);
        if (over.isEmpty()) {
            return Optional.empty();
        }
        Set<TermPath> containers = new LinkedHashSet<>();
        Set<TermPath> decidedBy = new LinkedHashSet<>();
        for (InputReads.AppliedOver each : over) {
            Optional<WorkedOutWhere> held = each.anOption()
                    ? whereItHoldsWhat(ofAPresence(each.container().value(),
                            each.container().at(), read))
                    : whereItHoldsWhat(each.container());
            if (held.isEmpty()) {
                return Optional.empty();
            }
            containers.addAll(held.get().containers());
            decidedBy.addAll(held.get().decidedBy());
        }
        // A closure applied over a walk of whole numbers is applied where the walk holds one, and
        // no container of the input is asked for that: an empty set of containers of which one
        // holds an entry is no condition at all.
        return Optional.of(new WorkedOutWhere(containers.isEmpty() ? List.of()
                : List.of(containers), decidedBy, true));
    }

    /**
     * Where a walk of every whole number between two ends holds one, which is where the first end
     * is not past the second — and a list made of it by operations that keep whether a list holds
     * anything holds something exactly there: what the library says of the operation that made
     * the walk
     * ({@link BoundOperationFacts#holdsEachWholeNumberInTurn}). Whether a run gets to make the list
     * turns on the same places, the numbers it is made between. Empty where the container is no
     * such list, or an end is no form of the input's numbers.
     */
    private Optional<WorkedOutWhere> whereAWalkOfWholeNumbersHoldsOne(Denotation container) {
        Denotation stands = container.at().holdingSomethingExactlyWhereThisDoes(
                container.value(), read.rules().symbols(), read.rules().newtypes());
        if (!(Core.withoutStanding(stands.value()) instanceof Core.PreservedCall call)
                || !(call.declared().operation() instanceof ValueName.Stdlib operation)) {
            return Optional.empty();
        }
        BoundOperationFacts.Between between =
                DefaultBoundOperationFacts.get().holdsEachWholeNumberInTurn(operation);
        if (between == null) {
            return Optional.empty();
        }
        ElementsMet ends = new ElementsMet();
        LinearForm<NumericTerm> from = AffineReading.formOf(
                call.args().get(between.from().position()), stands.at(), read, ends,
                sharedFactorNames);
        LinearForm<NumericTerm> to = AffineReading.formOf(
                call.args().get(between.to().position()), stands.at(), read, ends,
                sharedFactorNames);
        if (from == null || to == null) {
            return Optional.empty();
        }
        Set<TermPath> reads = new LinkedHashSet<>();
        from.coefs().keySet().forEach(term -> reads.addAll(term.placesReadOff()));
        to.coefs().keySet().forEach(term -> reads.addAll(term.placesReadOff()));
        return Optional.of(new WorkedOutWhere(List.of(), reads, true));
    }

    /**
     * Where a container holds something: the container where it is a position of the input, or
     * where it is the answer of an operation, what the library says of that operation holding
     * something — a filter of a list holds something only where the list does. Necessary and not
     * enough: a filter of one may be empty with the list not, which is why a container made of one
     * is not read back to a position as one that holds exactly where it does
     * ({@link #positionHoldingWhatItHolds}).
     */
    private Optional<WorkedOutWhere> whereItHoldsWhat(Denotation container) {
        Optional<TermPath> at = positionHoldingWhatItHolds(container, read);
        if (at.isPresent()) {
            return Optional.of(new WorkedOutWhere(List.of(Set.of(at.get())), Set.of(), true));
        }
        Optional<WorkedOutWhere> walk = whereAWalkOfWholeNumbersHoldsOne(container);
        if (walk.isPresent()) {
            return walk;
        }
        return whereItHoldsWhat(ofHoldingSomething(container.value(), container.at(), read));
    }

    /** What an element kept by {@code said} meets, read once for every container the operation
     *  lies beneath, where nothing read around it is read into it ({@link #standsAlone}). */
    private Derivation whatItKeptBy(Kept.Said said) {
        NodeRead call = said.by();
        return standsAlone(call.node(), call.reads())
                ? handed(read.settled(WhatAnOperationKeptBy.ASKED, new WhatAnOperationKeptBy(said)),
                        new Denotation(call.node(), call.reads()))
                : lawOf(said).ofAnElementItKept(said);
    }

    /** How what {@code said} says an element was kept by is read, by which call it is of. */
    private record WhatAnOperationKeptBy(Kept.Said said) {

        static final ReadingQuestion<WhatAnOperationKeptBy, AReading> ASKED =
                new ReadingQuestion<>(WhatAnOperationKeptBy::workedOut);

        private AReading workedOut(InputReading.Answering by) {
            NodeRead call = said.by();
            Pullback reading = new Pullback(by, namesIn(call.node(), call.reads(), by.read()));
            return reading.readWhole(new Denotation(call.node(), call.reads()),
                    () -> reading.lawOf(said).ofAnElementItKept(said));
        }

        /** Of the call alone: what else tells two apart holds whole expressions. */
        @Override
        public int hashCode() {
            return said.by().hashCode();
        }
    }

    /** What {@code said} was kept by, read where the operation was called. */
    private ALawRead lawOf(Kept.Said said) {
        Core.PreservedCall call =
                (Core.PreservedCall) Core.withoutStanding(said.by().node());
        return new ALawRead(new AnOperationApplied(call.declared().operation(), call.args()),
                call, said.by().reads());
    }

    /**
     * Where {@code pulled} holds: the containers of the input of which one holding an entry is
     * necessary for it ({@link #containersHeldBy}), and the places it turns on, or nothing said
     * where either is not shown. What an option holding a value comes to is what the library says
     * of the operation that made it ({@link #ofAPresence}): the map a lookup is made in and the
     * key it is made at, through {@code Option.map} of another option and what binds names around
     * it.
     */
    private static Optional<WorkedOutWhere> whereItHoldsWhat(Pulled pulled) {
        Optional<Set<TermPath>> needs = containersHeldBy(pulled.proposition());
        Optional<List<TermPath>> reads = PositionsAStatementReads.everyPlaceOf(
                pulled.proposition());
        if (needs.isEmpty() || reads.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new WorkedOutWhere(List.of(needs.get()), Set.copyOf(reads.get()),
                true));
    }

    /**
     * The containers of the input of which one holding an entry is necessary for {@code stated},
     * or empty where it is not shown to need one: a statement that some element of a container
     * meets something needs the container to hold one; of several, every part needs what it
     * needs, and one of several alternatives needs one of what the alternatives each need.
     */
    private static Optional<Set<TermPath>> containersHeldBy(Proposition stated) {
        return StatementReading.<Optional<Set<TermPath>>>over(Pullback::containersHeldByAt)
                .read(stated);
    }

    private static Optional<Set<TermPath>> containersHeldByAt(
            Proposition stated, StatementReading<Optional<Set<TermPath>>> again) {
        return switch (stated) {
            case Proposition.Some(DecisionSubject.AnInput(TermPath at, var _), var _,
                                  boolean holds, var _) when holds -> Optional.of(Set.of(at));
            case Proposition.All _ -> {
                Set<TermPath> out = new LinkedHashSet<>();
                for (Optional<Set<TermPath>> needed : stated.overParts(again)) {
                    needed.ifPresent(out::addAll);
                }
                yield out.isEmpty() ? Optional.empty() : Optional.of(out);
            }
            case Proposition.Any _ -> {
                Set<TermPath> out = new LinkedHashSet<>();
                for (Optional<Set<TermPath>> needed : stated.overParts(again)) {
                    if (needed.isEmpty()) {
                        yield Optional.empty();
                    }
                    out.addAll(needed.get());
                }
                yield out.isEmpty() ? Optional.empty() : Optional.of(out);
            }
            default -> Optional.empty();
        };
    }

    /**
     * The names the closures around a part bind, and the places they stand for, or null where
     * they stand for nothing this can name; and where a part inside them is worked out
     * ({@link #containersTheClosureIsAppliedOver}).
     */
    record Bound(Set<BindingId> names, Set<TermPath> standFor, WorkedOutWhere where) {}

    /**
     * Where a part is worked out: only where, for each set of {@code oneHolds}, one of its
     * containers holds an entry, since a closure is applied only over what a container holds, and
     * that turns on what {@code decidedBy} reads — the key a lookup is made at, what a filter
     * keeps. Both are what a run has to be shown to be inside, and a stop worked out there is
     * asked of them as of the places it reads itself.
     *
     * @param known whether every closure around the part is applied over something said; where it
     *              is not, nothing is said of where the part is worked out
     */
    record WorkedOutWhere(List<Set<TermPath>> oneHolds, Set<TermPath> decidedBy, boolean known) {

        /** Worked out on every run that gets to it. */
        static final WorkedOutWhere ALWAYS = new WorkedOutWhere(List.of(), Set.of(), true);

        WorkedOutWhere {
            oneHolds = oneHolds.stream().map(each -> Set.copyOf(each)).toList();
            decidedBy = Set.copyOf(decidedBy);
        }

        /** This, inside a closure applied over {@code other}'s containers as well. */
        WorkedOutWhere and(WorkedOutWhere other) {
            if (other.equals(ALWAYS)) {
                return this;
            } else if (equals(ALWAYS)) {
                return other;
            }
            List<Set<TermPath>> both = new ArrayList<>(oneHolds);
            both.addAll(other.oneHolds);
            Set<TermPath> reads = new LinkedHashSet<>(decidedBy);
            reads.addAll(other.decidedBy);
            return new WorkedOutWhere(both, reads, known && other.known);
        }

        /** This, inside a closure applied over something not said. */
        WorkedOutWhere notSaid() {
            return new WorkedOutWhere(oneHolds, decidedBy, false);
        }

        /** Every container named among those of which one holds an entry. */
        Set<TermPath> containers() {
            Set<TermPath> out = new LinkedHashSet<>();
            oneHolds.forEach(out::addAll);
            return out;
        }

        /** Every place whether it is worked out turns on. */
        Set<TermPath> turnsOn() {
            Set<TermPath> out = containers();
            out.addAll(decidedBy);
            return out;
        }
    }

    /** The places {@code operand} reads, as the ones what is worked out over it may stop a run
     *  on: those of the numbers its form is over, or else those it stands at, and no place this
     *  can name where it is neither. */
    private void leaveUnsaidOverWhatItReads(Core operand, InputReads reads, Bound bound) {
        // A name the body gave the answer of an operation is that answer, and what it is made of
        // is where a run that works it out may stop. A name a closure binds is asked as it stands
        // for what the closure is handed ({@link #boundInside}).
        if (Core.withoutStanding(operand) instanceof Core.Read name
                && (bound == null || !bound.names().contains(name.binding()))
                && reads.givenTo(name) instanceof Denotation given) {
            leaveUnsaidOverWhatItReads(given.value(), given.at(), bound);
            return;
        }
        if (AffineForms.outcome(operand, reads, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form)) {
            operated.get().leaveUnsaid(form.coefs().keySet(), bound, reads);
        } else {
            leaveUnsaidOverWhereItStands(operand, reads, bound);
        }
    }

    private void leaveUnsaidOverWhereItStands(Core operand, InputReads reads, Bound bound) {
        if (Core.withoutStanding(operand) instanceof Core.Block) {
            // A closure is made here and applied elsewhere: what its body may stop on is asked
            // of the body, under the names it binds ({@link #boundInside}).
            return;
        }
        if (!operated.get().firstOverWhereItStands(operand, reads, bound)) {
            return;
        }
        switch (reads.pathOf(operand, read.rules().newtypes())) {
            case ValuesAt.At(TermPath path) -> operated.get().unsaidAt(path);
            default -> {
                // A value made from positions stands at none, and is as much theirs: it stops a
                // run on what they hold. So does a name that may stand at one of several places,
                // which is theirs and which a block handed to a walk over a list made of another
                // is made of as well: where it came from says every one.
                MadeFrom made = reads.cameFrom(operand, read.rules().newtypes());
                if (!(made instanceof MadeFrom.FromNothing)) {
                    operated.get().unsaidAtEach(made.places());
                    return;
                }
                // A name an arm of a match, an attempt or a let binds stands for what the value it
                // was bound to stands for, which is read in the arm and not where the node
                // stands: each part is read where its step into it puts it
                // ({@link ScopeStep#forEachChild}). What a match comes to is the body of the arm
                // taken, and which case that is says nothing of what else the value holds, so a
                // scrutinee that stands at a place is no place of the number; a worked out one is
                // what it is made of. The number of a let is its body's, and the value it binds
                // is theirs through the names the body reads.
                Core node = Core.withoutStanding(operand);
                Core skipped = switch (node) {
                    case Core.Match match -> {
                        ValuesAt selects = reads.pathOf(match.scrutinee(),
                                read.rules().newtypes());
                        yield selects instanceof ValuesAt.At
                                || selects instanceof ValuesAt.MayStandAt
                                ? match.scrutinee() : null;
                    }
                    case Core.LetIn li -> li.value();
                    default -> null;
                };
                boolean[] hasParts = {false};
                ScopeStep.forEachChild(node, (part, step) -> {
                    hasParts[0] = true;
                    if (part != skipped) {
                        leaveUnsaidOverWhereItStands(part, step instanceof ScopeStep.Block ? reads
                                : reads.entering(step, read.rules().symbols(),
                                        read.rules().newtypes()), bound);
                    }
                });
                if (!hasParts[0] && Core.withoutStanding(operand) instanceof Core.Read name) {
                    // A name stands for the value it was bound to, and a run that works the name
                    // out stops on what that value is made of.
                    Denotation stands = reads.standing(operand,
                            read.rules().symbols(), read.rules().newtypes());
                    Core standsFor = Core.withoutStanding(stands.value());
                    if (!(standsFor instanceof Core.Read same
                            && same.binding().equals(name.binding()))) {
                        leaveUnsaidOverWhereItStands(standsFor, stands.at(), bound);
                        return;
                    }
                    operated.get().leaveUnsaidOver(bound != null && !bound.names().contains(name.binding())
                            ? reads.namedBy(name.binding()) : name.binding(), bound);
                }
            }
        }
    }

    /** The comparison inside {@code e} that {@code read} is read in, or null where it is in
     *  none. */
    private static Core comparisonHolding(Core e, Core.Read read) {
        if (Core.withoutStanding(e) instanceof Core.Binary binary && binary.op().compares()
                && WhatABodyReads.holds(binary, read)) {
            return binary;
        }
        Core[] found = {null};
        Core.forEachChild(e, child -> {
            if (found[0] == null) {
                found[0] = comparisonHolding(child, read);
            }
        });
        return found[0];
    }

    /** The rules that take a comparison the source wrote, in the order they are tried. */
    private List<Supplier<Derivation>> rulesFor(StatedComparison stated, Denotation at,
                                                boolean fixed, InputReads reads) {
        return rulesFor(stated, at, fixed, reads, arithmeticOf(stated, reads, read));
    }

    /** The arithmetic over the input {@code stated} is read through, when a rule asks for it. */
    private static Once<AffineReading.OfAComparison> arithmeticOf(StatedComparison stated,
                                                                 InputReads reads,
                                                                 InputReading read) {
        return new Once<>(() -> AffineReading.read(stated, reads, read));
    }

    /** The same, read through {@code arithmetic}. */
    private List<Supplier<Derivation>> rulesFor(StatedComparison stated, Denotation at,
                                                boolean fixed, InputReads reads,
                                                Once<AffineReading.OfAComparison> arithmetic) {
        if (COMPARISONS_READ != null) {
            COMPARISONS_READ[0]++;
        }
        // Asked when a rule that needs it is tried, and once for all of them: a size alone and a
        // sum of sizes are one reading of the comparison, told apart by how many containers it
        // holds.
        AnEmptinessCheck.Standing standing = (e, where) -> where.standing(e,
                read.rules().symbols(), read.rules().newtypes());
        Once<Optional<AnEmptinessCheck.Checked>> sizes = new Once<>(() ->
                Optional.ofNullable(AnEmptinessCheck.checked(stated, reads, standing)));
        Asked emptiness = new Asked.OnASide(AnswerAspect.EMPTINESS);
        // Whether the arithmetic stops at a value to go into decides both of the last two rules:
        // the one goes in where it does, and the other takes the comparison only where it does
        // not. Asked of one reading, it is one answer, and reading the sides for it again would
        // make every reading under them a second time.
        Once<Optional<Inside>> wayIn = new Once<>(() -> Optional.ofNullable(aWayIn(List.of(
                new Weighed(new Denotation(stated.left(), reads), ExactRatio.ONE),
                new Weighed(new Denotation(stated.right(), reads), ExactRatio.ONE.negated())),
                Pullback::nothingElse, () -> false)));
        List<Supplier<Derivation>> rules = List.of(
                () -> sizes.get().filter(AnEmptinessCheck.Checked::ofOneContainer)
                        .map(checked -> new Derivation.AnEmptinessCheck(
                                holdingSomething(checked.containers().getFirst(), at, emptiness),
                                checked.emptyWhereItHolds())).orElse(null),
                () -> partOf(at, truthCompared(stated, reads)),
                () -> heldAgainstAWrittenTruth(stated, reads),
                () -> partOf(at, ofTwoValuesWrittenOut(stated, reads)),
                () -> partOf(at, ofACaseCompared(CaseCompared.of(stated, read, reads))),
                () -> partOf(at, asACut(stated, arithmetic.get(), fixed)),
                () -> partOf(at, onAnOrder(stated, arithmetic.get(), reads)),
                () -> ofTheYearOfADate(stated, at, fixed, reads),
                () -> ofACountOfWholeUnits(stated, at, fixed, reads),
                () -> ofAShiftedRemainder(stated, at, fixed, reads),
                () -> ofARoundedNumber(stated, at, fixed, reads),
                () -> ofAQuotientByAValue(stated, at, fixed, reads),
                () -> partOf(at, ofItsArguments(stated, fixed, reads)),
                () -> readingTheComparisonAgain(ofASizeInCases(stated, at, reads)),
                () -> readingTheComparisonAgain(ofAWalkKeepingAnEnd(stated, at, reads)),
                () -> readingTheComparisonAgain(ofTheEndOfAContainer(stated, at, reads)),
                () -> readingTheComparisonAgain(ofAWalkChoosingAnElement(stated, at, reads)),
                () -> {
                    Derivation read = ofAChoice(stated, at, reads);
                    if (read != null) {
                        // Each side that is a choice is read arm by arm, with the choice standing
                        // as that arm, so what it works out is this rule's to answer for.
                        answersForTheChoicesAmong(stated, reads);
                    }
                    return read;
                },
                () -> readingTheComparisonAgain(
                        throughWhatItStopsAt(stated, at, fixed, reads, wayIn.get())),
                // A sum given a name, before the one that takes the name as a number nothing
                // follows: the name stands for the sum, and where the arithmetic over the input
                // does not read the sum it is a statement about the containers rather than a
                // relation between numbers no position holds.
                () -> sizes.get().filter(checked -> !checked.ofOneContainer() && checked.named()
                                && AffineReading.read(checked.written(), checked.writtenAt(),
                                        read) instanceof AffineReading.OfAComparison.Stopped)
                        .map(checked -> new Derivation.AnEmptinessCheck(
                                holdingSomethingOfAny(checked.containers(), at, emptiness),
                                checked.emptyWhereItHolds())).orElse(null),
                () -> partOf(at, ofBoundValues(stated, fixed, reads, wayIn.get())),
                // Last, so that every rule reading the sizes as numbers of the input is asked
                // first: a sum of sizes written in the comparison is read as some one of the
                // containers holding something only where none of them reads it whole.
                () -> sizes.get().filter(checked -> !checked.ofOneContainer())
                        .map(checked -> new Derivation.AnEmptinessCheck(
                                holdingSomethingOfAny(checked.containers(), at, emptiness),
                                checked.emptyWhereItHolds())).orElse(null));
        return rules;
    }

    /** Whether {@code container} holds anything, asked at {@code at} where the comparison is
     *  read in a place. */
    private Derivation holdingSomething(Denotation container, Denotation at, Asked emptiness) {
        return at == null ? observe(container.value(), emptiness, container.at())
                : asking(at, () -> observe(container.value(), emptiness, container.at()));
    }

    /** Whether some one of {@code containers} holds anything. */
    private Derivation holdingSomethingOfAny(List<Denotation> containers, Denotation at,
                                             Asked emptiness) {
        Derivation some = holdingSomething(containers.getFirst(), at, emptiness);
        for (Denotation each : containers.subList(1, containers.size())) {
            some = new Derivation.Joined(ConditionJoin.EITHER, some,
                    holdingSomething(each, at, emptiness));
        }
        return some;
    }

    /**
     * What one candidate, a rule being tried at a comparison, says of the rows of what it
     * concludes where that is more than the reading of the comparison says.
     */
    static final class Trial implements ReadingState.Marked {

        /**
         * The changes to what the candidate has said besides the remainders it read, and to the
         * remainders it read. What it says is held in parts counted into one or the other
         * ({@link Tallied}), so what the candidate has said is the same while neither moves.
         */
        private final Tallied.Changes said = new Tallied.Changes();
        private final Tallied.Changes remaindersSaid = new Tallied.Changes();

        /** What a candidate has said, compared by the very candidate and the two counts. */
        private record SaidSoFar(Trial by, long besides, long remainders) {

            @Override
            public boolean equals(Object other) {
                return other instanceof SaidSoFar that && that.by == by && that.besides == besides
                        && that.remainders == remainders;
            }

            @Override
            public int hashCode() {
                return (System.identityHashCode(by) * 31 + Long.hashCode(besides)) * 31
                        + Long.hashCode(remainders);
            }
        }

        /** What a candidate has said besides the remainders it read, where it has said
         *  anything. */
        private record SaidBesides(Trial by, long besides) {

            @Override
            public boolean equals(Object other) {
                return other instanceof SaidBesides that && that.by == by
                        && that.besides == besides;
            }

            @Override
            public int hashCode() {
                return System.identityHashCode(by) * 31 + Long.hashCode(besides);
            }
        }

        /** What every candidate that has said nothing besides the remainders it read has said:
         *  one candidate is as good as another for that. */
        private static final Object NOTHING_BESIDES = new Object();

        /** What the candidate has said so far, which is the same only while it has said no more. */
        @Override
        public Object mark() {
            return new SaidSoFar(this, said.count(), remaindersSaid.count());
        }

        /** Whether the candidate has said nothing so far. */
        private boolean saidNothing() {
            return said.count() == 0 && remaindersSaid.count() == 0;
        }

        /** What the rows of the comparison get past is {@code told}. */
        void says(UndividedByARelation.Working told) {
            working.set(told);
        }

        /** What the rows of the comparison get past, as the rule worked it out; null where the
         *  rule worked out none. */
        UndividedByARelation.Working working() {
            return working.get();
        }

        /** The expressions the rule reads the comparison again with each value of are those
         *  {@code answers} holds for. */
        void answersFor(Predicate<Core> answers) {
            answersFor.set(answers);
        }

        /** The expressions the rule reads the comparison again with each value of, or null where
         *  it reads none so. */
        Predicate<Core> answersFor() {
            return answersFor.get();
        }

        // The tables of a candidate are made when the candidate first says something into them:
        // most say nothing, and an identity map holds a table before it holds anything.

        /** What the rows of the comparison get past, as the rule worked it out; null where the
         *  rule worked out none. */
        private final Tallied.Value<UndividedByARelation.Working> working = said.value(null);
        /** The expressions the rule reads the comparison again with each value of, the one the
         *  arithmetic stopped at among them, which tells what working them out may stop a run at;
         *  null where it reads none so. */
        private final Tallied.Value<Predicate<Core>> answersFor = said.value(null);
        /** The totals the rule reads once for each way of keeping their elements, each with
         *  whether what working it out may stop a run at is said on every way it reads it in
         *  ({@link #saidOnItsWays}). */
        private final Tallied.Table<Core, Boolean> saidOnItsWays =
                said.table(IdentityHashMap::new);
        /** The choices the rule read the comparison again on each arm of, each with whether what
         *  the comparison works out on every arm was kept where a reader of where a run stops
         *  finds it ({@link #saidOnItsArms}). */
        private final Tallied.Table<Core, Boolean> saidOnItsArms =
                said.table(IdentityHashMap::new);
        /** The expressions the rule read as the form of one operand of theirs, each with that
         *  operand ({@link AffineReading.WhatTheAnalysisAnswersFor#readByTheFormOf}). */
        private final Tallied.Table<Core, Core> readByTheFormOf =
                remaindersSaid.table(IdentityHashMap::new);
        /** The remainders the rule read without saying their rows are made where the dividend is
         *  worked out, each with its dividend
         *  ({@link AffineReading.WhatTheAnalysisAnswersFor#dividendBesideTheRows}). */
        private final Tallied.Table<Core, Core> dividendBesideTheRows =
                remaindersSaid.table(IdentityHashMap::new);
        /** The months a date at a place lands in moved by months, as the rule read them, each
         *  with the count of months the move comes to
         *  ({@link AffineReading.WhatTheAnalysisAnswersFor#landsInAMonth}). */
        private final Tallied.Table<Core, UndividedByARelation.IntOperation> landsInAMonth =
                said.table(IdentityHashMap::new);
        /** What each relation read under an arm of a choice works out, off the comparison read
         *  with the choice standing as that arm ({@link Pullback#tellWhatItWorksOut}). */
        private final Tallied.Table<Relation, UndividedByARelation.Working> relations =
                said.table(LinkedHashMap::new);
        /** What each comparison the rule read the written one as works out, asked only by a rule
         *  that says the written one works out the same ({@link #worksOutWhatItIsRestatedAs}). */
        private final Tallied.Sequence<Supplier<UndividedByARelation.Working>> restated =
                said.sequence();
        /** What a run taking an arm of a choice works out there, by each comparison the written
         *  one was read as with the choice standing as that arm ({@link Pullback#readOnAnArm}). */
        private final Tallied.Table<ArmRead, Tallied.Group<OnThisArm>> onTheArms =
                said.table(LinkedHashMap::new);
        /** The comparisons over a total read once for every way of keeping its elements
         *  ({@link Derivation.WaysWrittenWhenAsked}), each by its very step, with what a run taking
         *  a way works out making the total that way comes to ({@link Pullback#keptOnceFor}). */
        private final Tallied.Table<Derivation, TotalOnItsWays> onTheWays =
                said.table(IdentityHashMap::new);
        /** The candidates read under this one and kept, whose sayings this holds as its own
         *  ({@link #absorb}). Each is held as the one it is, so what it says is written down where
         *  it was found and nowhere else. */
        private final Tallied.Group<Trial> absorbed = said.group(EachOnce::new);
        /** What this and those it absorbed say together, for a reader asking what is said. */
        private final Tallied.WorkedOut<EverySaying> everySaying = said.workedOut(() -> {
            EverySaying all = new EverySaying();
            all.addAll(this, Collections.newSetFromMap(new IdentityHashMap<>()));
            return all;
        });

        void readByTheFormOf(Core call, Core dividend) {
            readByTheFormOf.put(call, dividend);
        }

        /** That the rule read {@code total} in one more way, and {@code said} whether what
         *  working it out may stop a run at is said there. One way it is not said in is every
         *  way's. */
        void saysOnItsWays(Core total, boolean said) {
            everyTime(saidOnItsWays::get, saidOnItsWays::put, Core.withoutStanding(total), said);
        }

        /**
         * Whether what working out {@code held} may stop a run at, of its own, is said on every way
         * the rule read it in, by what a run taking each way is kept to work out
         * ({@link #saysOnItsWays}): told as the operation it is, or said to be left untold. Neither
         * that no run stops in it nor that every stop is told; only that a reader need not say it
         * again. A reader that asks it so takes it as no stop of its own left untold, and nothing a
         * row is shown to get past.
         */
        boolean saidOnItsWays(Core held) {
            return Boolean.TRUE.equals(everySaying.get().saidOnItsWays.get(held));
        }

        /** That the rule read the comparison again on one more arm of {@code choice}, and
         *  {@code said} whether what it works out there was kept. One arm it was not kept on is
         *  every arm's. */
        void saysOnItsArms(Core choice, boolean said) {
            everyTime(saidOnItsArms::get, saidOnItsArms::put, Core.withoutStanding(choice), said);
        }

        /**
         * Whether the rule read the comparison again on every arm of {@code held}, a choice, and
         * kept what it works out on each where a reader of where a run stops finds it
         * ({@link #saysOnItsArms}): every operation the comparison works out over the choice's
         * value is then said on the arms, told or said to be untold. Not that any arm stops no
         * run.
         */
        boolean saidOnItsArms(Core held) {
            return Boolean.TRUE.equals(everySaying.get().saidOnItsArms.get(held));
        }

        Core readByTheFormOf(Core held) {
            return readByTheFormOf.get(held);
        }

        /**
         * What the candidate has said but for the remainders it read, which a remainder taken again
         * says again ({@link Pullback#remainderAt}): a reading that said anything else is not one
         * to take from another. The same for every candidate that has said nothing else, and
         * otherwise the same only for this candidate while it says nothing more: what another
         * candidate said is not compared with it.
         */
        Object markBesidesTheRemainders() {
            return said.count() == 0 ? NOTHING_BESIDES : new SaidBesides(this, said.count());
        }

        /** The remainders read so far, as two tables apart from the candidate's own. */
        List<Map<Core, Core>> remaindersRead() {
            return List.of(new IdentityHashMap<>(readByTheFormOf.view()),
                    new IdentityHashMap<>(dividendBesideTheRows.view()));
        }

        void dividendBesideTheRows(Core call, Core dividend) {
            dividendBesideTheRows.put(call, dividend);
        }

        Core dividendBesideTheRows(Core held) {
            return dividendBesideTheRows.get(held);
        }

        void landsInAMonth(Core node, UndividedByARelation.IntOperation count) {
            landsInAMonth.put(node, count);
        }

        UndividedByARelation.IntOperation landsInAMonth(Core held) {
            return landsInAMonth.get(held);
        }

        void restatedAs(Supplier<UndividedByARelation.Working> working) {
            restated.add(working);
        }

        /** What the rule worked out of each comparison it read the written one as; none where it
         *  read it as none. */
        List<Supplier<UndividedByARelation.Working>> restated() {
            return restated.view();
        }

        void readOnAnArm(ArmRead read, OnThisArm arm) {
            onTheArms.computeIfAbsent(read, _ -> said.group(EachOnce::new)).add(arm);
        }

        /** What runs taking the arms {@code read} was read on work out there; none where it was
         *  read on no arm. */
        List<OnThisArm> onTheArms(ArmRead read) {
            EachOnce<OnThisArm> arms = everySaying.get().onTheArms.get(read);
            return arms == null ? List.of() : arms.inOrder();
        }

        /** Whether {@code step} is what the answer of an arm of a choice this candidate read was
         *  read as. */
        boolean isTheAnswerOfAnArm(Derivation step) {
            return !onTheArms(new ArmRead.OfTheAnswerOfAnArm(step)).isEmpty();
        }

        /** Whether {@code step} is the reading of a comparison on a way of keeping the elements
         *  of a total this candidate read way by way ({@link ArmRead.OfAWayOfATotal}). */
        boolean isAWayOfATotal(Derivation step) {
            return !onTheArms(new ArmRead.OfAWayOfATotal(step)).isEmpty();
        }

        /**
         * That a run taking a way of {@code ways} works out what {@code totalOfAWay} says of the
         * total {@code total} that way comes to: what working the total out may stop a run at is
         * said on each way, by this and nothing else ({@link #saysOnItsWays}), so it is said
         * exactly where what each way works out is kept — told, or left untold where a way's
         * total is no form of the input's numbers ({@link #onTheWays}).
         */
        void readOnTheWays(Derivation.WaysWrittenWhenAsked ways, Core total,
                           Function<LinearForm<Quantity>, UndividedByARelation.Working>
                                   totalOfAWay) {
            onTheWays.put(ways, new TotalOnItsWays(total, totalOfAWay));
            saysOnItsWays(total, true);
        }

        /** Whether {@code step} is a comparison over a total this candidate tells, on each way of
         *  keeping its elements, what working the total out stops at
         *  ({@link #readOnTheWays}). */
        boolean tellsOnTheWays(Derivation step) {
            return everySaying.get().onTheWays.get(step) != null;
        }

        /**
         * What a run taking each way of {@code ways}, read where {@code reached} holds, works out
         * making the total the way comes to, at where the way is taken, concluded by
         * {@code concluding} as {@code reached} was. A way that tells no
         * operation ({@link StopEvidence#tellsNoOperation}) is not said; one whose total is no form of
         * the input's numbers, or whose sum cannot be held, leaves its stop untold. Ways too many
         * to write out are not taken one by one: what a run reaching them works out is left untold
         * where they are read.
         */
        List<StopEvidence.OnAnArm> onTheWays(Derivation.WaysWrittenWhenAsked ways,
                                             Proposition reached, Conclusion concluding) {
            TotalOnItsWays read = everySaying.get().onTheWays.get(ways);
            if (!Conclusion.everyWayIsWrittenOut(ways.kept())) {
                return List.of(new StopEvidence.OnAnArm(reached,
                        StopEvidence.ofWhatIsToldOf(read.untold())));
            }
            List<StopEvidence.OnAnArm> out = new ArrayList<>();
            ways.forEachWay(concluding, reached, (taken, there) -> {
                UndividedByARelation.Working worked = switch (LinearForm.sum(there)) {
                    case ExactAnswer.Held<LinearForm<Quantity>>(var total) ->
                            read.ofAWay().apply(total);
                    case ExactAnswer.Unheld<LinearForm<Quantity>> _ -> null;
                };
                StopEvidence stops = StopEvidence.ofWhatIsToldOf(
                        worked == null ? read.untold() : worked);
                if (!stops.tellsNoOperation()) {
                    out.add(StopEvidence.OnAnArm.takenWhere(taken, stops));
                }
            });
            return Collections.unmodifiableList(out);
        }

        void tell(Relation relation, UndividedByARelation.Working told) {
            tell(relations::get, relations::put, relation, told);
        }

        private static void tell(Function<Relation, UndividedByARelation.Working> before,
                                 BiConsumer<Relation, UndividedByARelation.Working> into,
                                 Relation relation, UndividedByARelation.Working told) {
            UndividedByARelation.Working already = before.apply(relation);
            into.accept(relation, already == null ? told
                    : UndividedByARelation.Working.together(List.of(already, told)));
        }

        /**
         * What the candidate says of the rows of {@code relation}, or null where it says none: what
         * it was told of the relation, and otherwise what a run taking the arm the relation was
         * read on gets past, together where it was read on several.
         */
        UndividedByARelation.Working workingOf(Relation relation) {
            UndividedByARelation.Working told = everySaying.get().relations.get(relation);
            List<OnThisArm> arms = onTheArms(new ArmRead.OfARelation(relation));
            if (told != null || arms.isEmpty() || !arms.stream().allMatch(OnThisArm::tellsEvery)) {
                return told;
            }
            return UndividedByARelation.Working.together(
                    arms.stream().map(OnThisArm::toGetPast).toList());
        }

        /** The relations the candidate {@code kept}, read under this one and read to its end,
         *  told of, held as this one's. What it worked out of its own comparison is its own: a
         *  comparison read under an arm is not this one. */
        void absorb(Trial kept) {
            if (kept.saysOfWhatIsUnderIt()) {
                absorbed.add(kept);
            }
        }

        /** Whether this says anything a candidate it is read under holds as its own. */
        private boolean saysOfWhatIsUnderIt() {
            return !(absorbed.isEmpty() && relations.isEmpty() && onTheArms.isEmpty()
                    && onTheWays.isEmpty() && saidOnItsWays.isEmpty() && saidOnItsArms.isEmpty());
        }

        /** That one more reading of {@code of} was said or not: one it was not said in is every
         *  one's. */
        private static void everyTime(Function<Core, Boolean> before,
                                      BiConsumer<Core, Boolean> into, Core of, boolean said) {
            if (!said || before.apply(of) == null) {
                into.accept(of, said);
            }
        }

        /** What a candidate and every one it absorbed say, together. */
        private static final class EverySaying {

            private final Map<Relation, UndividedByARelation.Working> relations =
                    new LinkedHashMap<>();
            private final Map<ArmRead, EachOnce<OnThisArm>> onTheArms = new LinkedHashMap<>();
            private final Map<Derivation, TotalOnItsWays> onTheWays = new IdentityHashMap<>();
            private final Map<Core, Boolean> saidOnItsWays = new IdentityHashMap<>();
            private final Map<Core, Boolean> saidOnItsArms = new IdentityHashMap<>();

            /** What {@code by} says, after what each candidate it absorbed does; one absorbed by
             *  several says it once. */
            private void addAll(Trial by, Set<Trial> added) {
                if (!added.add(by)) {
                    return;
                }
                by.absorbed.view().forEach(each -> addAll(each, added));
                by.relations.view().forEach((relation, told) ->
                        tell(relations::get, relations::put, relation, told));
                by.onTheArms.view().forEach((read, arms) -> onTheArms
                        .computeIfAbsent(read, _ -> new EachOnce<>()).addAll(arms.view()));
                onTheWays.putAll(by.onTheWays.view());
                // That a total's stop is said on its ways goes with what says it on each way.
                by.saidOnItsWays.view().forEach((total, said) ->
                        everyTime(saidOnItsWays::get, saidOnItsWays::put, total, said));
                by.saidOnItsArms.view().forEach((choice, said) ->
                        everyTime(saidOnItsArms::get, saidOnItsArms::put, choice, said));
            }
        }
    }

    /**
     * What a candidate read the written comparison as, which what a run taking an arm works out
     * is kept by. One read as a relation is told by the relation. One read as cutting nothing,
     * or stopped at what the reading cannot read, draws none, and is told by the step that reads
     * it; and what a run works out evaluating the answer of an arm is told by that answer. A step
     * stands for itself and no other that reads alike: two arms can cut nothing alike and work
     * different things out.
     */
    sealed interface ArmRead {

        /** The comparison read as {@code relation}. */
        record OfARelation(Relation relation) implements ArmRead {}

        /** The step {@code step}, a comparison read as drawing no line
         *  ({@link #drawsNoLine}). */
        record OfAComparisonThatDrawsNoLine(Derivation step) implements ArmRead {

            @Override
            public boolean equals(Object other) {
                return other instanceof OfAComparisonThatDrawsNoLine(Derivation same)
                        && same == step;
            }

            @Override
            public int hashCode() {
                return System.identityHashCode(step);
            }
        }

        /** The step {@code step}, what the answer of an arm is read as. */
        record OfTheAnswerOfAnArm(Derivation step) implements ArmRead {

            @Override
            public boolean equals(Object other) {
                return other instanceof OfTheAnswerOfAnArm(Derivation same) && same == step;
            }

            @Override
            public int hashCode() {
                return System.identityHashCode(step);
            }
        }

        /** The step {@code step}, the reading of a comparison on one way of keeping the elements
         *  of a total, read way by way: where a run taking the way works the total out. */
        record OfAWayOfATotal(Derivation step) implements ArmRead {

            @Override
            public boolean equals(Object other) {
                return other instanceof OfAWayOfATotal(Derivation same) && same == step;
            }

            @Override
            public int hashCode() {
                return System.identityHashCode(step);
            }
        }

        /** Whether {@code step} reads a comparison as drawing no line: as cutting nothing, or
         *  stopped at what the reading cannot read, which a run taking the arm works out all the
         *  same. */
        static boolean drawsNoLine(Derivation step) {
            return step instanceof Derivation.ACutThatCutsNothing
                    || step instanceof Derivation.Stopped;
        }

        /** Every comparison read in {@code derivation} that a run taking an arm works things out
         *  of. */
        static List<ArmRead> in(Derivation derivation) {
            List<ArmRead> out = new ArrayList<>();
            Meaning.relationsReadIn(derivation).forEach(each -> out.add(new OfARelation(each)));
            Meaning.stepsIn(derivation, ArmRead::drawsNoLine)
                    .forEach(each -> out.add(new OfAComparisonThatDrawsNoLine(each)));
            return out;
        }
    }

    /**
     * What a comparison read with a choice standing as one of its arms works out, off the one
     * reading of its arithmetic: what a run taking the arm gets past, and where it stops.
     *
     * @param worksOut   what the comparison works out with the choice standing as the arm; worked
     *                   out only when asked
     * @param evaluated  what a run taking the arm works out evaluating the answer of the arm
     * @param decidedBy  what every run works out before it takes the arm, the nearest choice
     *                   first: what decided the arm. None where the arm's choice was not read as a
     *                   fork, which is taken after what nothing here says, so that what a row
     *                   taking it gets past is not told
     */
    record OnThisArm(Supplier<AffineReading.WorkedOut> worksOut,
                     Supplier<StopEvidence> evaluated,
                     List<UndividedByARelation.Working> decidedBy) {

        /** What a row taking the arm gets past: what the arm works out, after what decided it. */
        UndividedByARelation.Working toGetPast() {
            UndividedByARelation.Working told = worksOut.get().toGetPast().notOnEveryRun();
            for (UndividedByARelation.Working earlier : decidedBy) {
                told = told.after(earlier);
            }
            return told;
        }

        /**
         * Whether what a row taking the arm gets past is told in full: something decided the arm,
         * and what it works out and what decided it are every operation that can stop a run.
         * Where something is left untold, a row is not shown to get past what it leaves, and the
         * relation is read as it is where nothing was said of the arm.
         */
        boolean tellsEvery() {
            return !decidedBy.isEmpty() && toGetPast().exact();
        }

        StopEvidence stops() {
            return worksOut.get().stops();
        }

        /** What a run taking the arm works out evaluating the answer of the arm. */
        StopEvidence evaluatedStops() {
            return evaluated.get();
        }
    }

    /** The candidate being tried; one to say into nothing where none is. */
    private Trial trial() {
        return underTrial.isEmpty() ? new Trial() : underTrial.newest();
    }

    /**
     * {@code rule}, tried with nothing said, and what it said held against what it concluded.
     */
    private Supplier<Derivation> underTrial(Supplier<Derivation> rule) {
        return () -> {
            Trial trial = new Trial();
            Derivation concluded;
            try (Restore _ = underTrial.pushing(trial)) {
                concluded = rule.get();
            }
            if (concluded != null) {
                // One that several candidates conclude is the one kept by the first of them.
                triedAndConcluded.putIfAbsent(concluded, keptByTheInput.readToItsEnd(trial));
            }
            return concluded;
        };
    }

    /**
     * {@code read}, a rule that goes into the value the arithmetic stopped at and reads the
     * comparison again with it taken, which answers for what the comparison works out beside that
     * value: each reading of it is a comparison read in full.
     */
    private Derivation readingTheComparisonAgain(Derivation read) {
        if (read != null) {
            trial().answersFor(_ -> true);
        }
        return read;
    }

    private void answersForTheChoicesAmong(StatedComparison stated, InputReads reads) {
        List<Core> choices = new ArrayList<>();
        for (Core side : List.of(stated.left(), stated.right())) {
            Core value = AffineReading.withoutBindings(side);
            if (Choice.of(value) != null) {
                choices.add(value);
            }
            // A choice a name was given is the side as well: the name stands for it.
            Inside.AChoice chosen = aChoiceAt(new Denotation(side, reads));
            if (chosen != null) {
                choices.add(Core.withoutStanding(chosen.node().value()));
            }
        }
        trial().answersFor(node -> choices.contains(Core.withoutStanding(node)));
    }

    /**
     * What the rows of a comparison read by a candidate work out: what the candidate says, and
     * otherwise what the arithmetic over the input made of the comparison, with the expressions
     * the candidate answers for held to it, and an expression held aside that this reads as the
     * value of a name taken for that value.
     */
    private static UndividedByARelation.Working workingOf(
            Trial theRule, Supplier<AffineReading.OfAComparison> arithmetic, InputReading read) {
        return worksOut(theRule, arithmetic, read).toGetPast();
    }

    /** The same of {@code stated}, read in {@code reads}, worked out when it is asked. */
    private static Supplier<UndividedByARelation.Working> workingWhenAsked(
            Trial theRule, StatedComparison stated, InputReads reads, InputReading read) {
        return new Once<>(() -> workingOf(theRule, arithmeticOf(stated, reads, read), read));
    }

    /**
     * The same, with what a run getting to the comparison works out, off the one reading of its
     * arithmetic: what a rule says a row gets past is what it says a run works out, and a reading
     * that stopped tells the two apart ({@link AffineReading.WorkedOut}).
     */
    private static AffineReading.WorkedOut worksOut(
            Trial theRule, Supplier<AffineReading.OfAComparison> arithmetic, InputReading read) {
        if (theRule != null && theRule.working() != null) {
            return AffineReading.WorkedOut.ofWhatIsToldOf(theRule.working());
        }
        return asRead(theRule, arithmetic, read);
    }

    /**
     * {@code rows}, what a rule says the rows of the comparisons it read get past, where those
     * rows are held to where {@code operation}, read where it is written, answers: a run off
     * them stops at the operation, which no row is at, unless working it out ends no run of its
     * own ({@link WorkedOutToReachIt#ownWorkingEndsNoRun}), as the reading asks of an operation
     * it passes over. A quotient's own stop is not one of these: a comparison asks the quotients
     * it works out of its own ({@link ComparisonReadings.Reading#quotients}).
     */
    private UndividedByARelation.Working heldToWhereItAnswers(UndividedByARelation.Working rows,
                                                              Denotation operation) {
        if (rows == null || operation.value() == null
                || WorkedOutToReachIt.of(read).ownWorkingEndsNoRun(operation)) {
            return rows;
        }
        return rows.leavingUntold(NotAccountedFor.aStopAt(operation.value(), operation.at()));
    }

    /** What {@link #worksOut} answers, off the reading of the arithmetic alone and not what the
     *  rule said the rows get past: what a run works out where nothing asks apart the stops of
     *  what the rule restated. */
    private static AffineReading.WorkedOut asRead(
            Trial theRule, Supplier<AffineReading.OfAComparison> arithmetic, InputReading read) {
        AffineReading.OfAComparison made = arithmetic.get();
        if (theRule == null || !(made instanceof AffineReading.OfAComparison.Stopped stopped)) {
            return AffineReading.OfAComparison.worksOut(made);
        }
        return stopped.worksOut(answersOf(theRule, read));
    }

    /**
     * What every reading of the input {@code read} reads with, whatever rule it reads: the one bound
     * value a name comes to, and where working an expression out moves the month of a date at a
     * place past the calendar. Facts of the input and of no rule, so a reader of what a step works
     * out where no comparison is read asks them as a comparison's reading does, and nothing a rule
     * answers for.
     */
    static AffineReading.WhatTheAnalysisAnswersFor whatEveryReadingReadsWith(InputReading read) {
        AffineReading.WhatTheAnalysisAnswersFor none =
                AffineReading.WhatTheAnalysisAnswersFor.NOTHING;
        return new AffineReading.WhatTheAnalysisAnswersFor(none.readAgain(),
                none.readByTheFormOf(), none.dividendBesideTheRows(),
                (held, at) -> read.settled(BoundValueOf.ASKED,
                        new BoundValueOf(new NodeRead(held, at)))
                        .orElse(null),
                none.landsInAMonth(), none.saidOnItsWays(), none.saidOnItsArms(),
                (e, at) -> read.settled(MonthsWorkedOutAt.ASKED,
                        new MonthsWorkedOutAt(new NodeRead(e, at)))
                        .orElse(null));
    }

    /** The one bound value a name comes to ({@link #boundValueOf}), or none. */
    private record BoundValueOf(NodeRead name) {

        static final ReadingQuestion<BoundValueOf, Optional<Quantity.OfABinding>> ASKED =
                new ReadingQuestion<>(BoundValueOf::workedOut);

        private Optional<Quantity.OfABinding> workedOut(InputReading.Answering by) {
            return Optional.ofNullable(new Pullback(by).boundValueOf(name.node(), name.reads()));
        }
    }

    /** Where working out the expression at {@code at} moves the month of a date
     *  ({@link #monthsWorkedOut}), or nothing. */
    private record MonthsWorkedOutAt(NodeRead at) {

        static final ReadingQuestion<MonthsWorkedOutAt,
                Optional<UndividedByARelation.IntOperation>> ASKED =
                new ReadingQuestion<>(MonthsWorkedOutAt::workedOut);

        private Optional<UndividedByARelation.IntOperation> workedOut(InputReading.Answering by) {
            return Optional.ofNullable(new Pullback(by).monthsWorkedOut(at.node(), at.reads()));
        }
    }

    /**
     * What the analysis of the candidate {@code theRule} answers for, as every reader of what a
     * run works out under it asks: the one place what the candidate said is made into what a
     * reading takes as answered, and the totals whose stop it says on each way among it. The rest
     * is the input's, the same whichever rule reads it ({@link #whatEveryReadingReadsWith}).
     */
    private static AffineReading.WhatTheAnalysisAnswersFor answersOf(Trial theRule,
                                                                     InputReading read) {
        AffineReading.WhatTheAnalysisAnswersFor every = whatEveryReadingReadsWith(read);
        Predicate<Core> readAgain = theRule.answersFor();
        return new AffineReading.WhatTheAnalysisAnswersFor(
                readAgain == null ? _ -> false : readAgain,
                held -> theRule.readByTheFormOf(Core.withoutStanding(held)),
                held -> theRule.dividendBesideTheRows(Core.withoutStanding(held)),
                every.boundAs(),
                held -> theRule.landsInAMonth(Core.withoutStanding(held)),
                held -> theRule.saidOnItsWays(Core.withoutStanding(held)),
                held -> theRule.saidOnItsArms(Core.withoutStanding(held)),
                every.monthsWorkedOut());
    }

    /**
     * The value of a name {@code held}, read in {@code at}, is read as by what this reads a
     * comparison's numbers as: the one bound value it comes to, weighed by one, where it comes
     * to that; null otherwise.
     */
    private Quantity.OfABinding boundValueOf(Core held, InputReads at) {
        return AffineForms.outcome(held, at, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                        LinearForm<Quantity> form)
                && form.constant().isZero() && form.coefs().size() == 1
                && form.coefs().entrySet().iterator().next() instanceof Map.Entry<Quantity,
                        ExactRatio> only
                && only.getValue().equals(ExactRatio.ONE)
                && only.getKey() instanceof Quantity.OfABinding bound ? bound : null;
    }

    /**
     * What each rule that takes {@code comparison} concludes, each read on its own and in the order
     * they are tried; a rule that does not take it is left out.
     *
     * <p>For holding the rules to one another: two of them that read all of one comparison have to
     * state one thing, or which was tried first would decide what the model says.
     */
    static List<Proposition> byEachRule(StatedComparison comparison, InputReads reads,
                                        InputReading read) {
        return read.settled(ByEachRule.ASKED, new ByEachRule(new AComparison(comparison, reads)));
    }

    /** What each rule that takes the comparison {@code of} concludes ({@link #byEachRule}). */
    private record ByEachRule(AComparison of) implements OfACondition {

        static final ReadingQuestion<ByEachRule, List<Proposition>> ASKED =
                new ReadingQuestion<>(ByEachRule::workedOut);

        private List<Proposition> workedOut(InputReading.Answering by) {
            StatedComparison comparison = of.comparison();
            InputReads reads = of.reads();
            int rules = new Pullback(by).rulesFor(comparison, null, false, reads).size();
            List<Proposition> out = new ArrayList<>();
            for (int i = 0; i < rules; i++) {
                Pullback alone = new Pullback(by, namesIn(comparison, reads, by.read()));
                Derivation taken = alone.rulesFor(comparison, null, false, reads).get(i).get();
                if (taken != null) {
                    out.add(alone.pulled(taken).proposition());
                }
            }
            return Collections.unmodifiableList(out);
        }
    }

    /** {@code step}, kept as a part met at {@code at} where there is one. */
    private Derivation partOf(Denotation at, Derivation step) {
        return (step == null || at == null) ? step : leaf(step, new ReadOff(at, null));
    }

    /**
     * How a container that is no binding, name or choice holding something was read, chosen as
     * {@link #truth} chooses.
     */
    private Derivation holdingSomething(Core standing, InputReads reads) {
        Core e = Core.withoutStanding(standing);
        AnOperationApplied applied = AnOperationApplied.of(e);
        // What the container's holding anything is read off, or where reading it stopped, is the
        // question that asked it, where something asked it.
        ReadOff asked = askedOf(e, reads);
        Derivation taken = firstThatReadsIt(List.of(
                () -> writtenOut(e, AnswerAspect.EMPTINESS, reads),
                () -> ofAnElementOfAnAnswer(e, AnswerAspect.EMPTINESS, reads),
                () -> byALaw(applied, e, AnswerAspect.EMPTINESS, reads, asked),
                () -> acrossAWalk(e, AnswerAspect.EMPTINESS, reads),
                () -> acrossARecursion(e, AnswerAspect.EMPTINESS, reads),
                () -> {
                    DecisionSubject held = reads.pathOf(e, read.rules().newtypes())
                            instanceof ValuesAt.At(TermPath at)
                            ? new DecisionSubject.AnInput(at) : answerAt(e, reads);
                    if (held == null) {
                        return null;
                    }
                    Derivation some = holdsSomethingAt(held, e.type());
                    return leaf(some != null ? some : new Derivation.Stopped(
                            new WhyUnread.NoMeasureOfItsSize(), fixed(e, reads)), asked);
                }));
        return taken != null ? taken : leaf(new Derivation.Stopped(
                unreadAs(applied, AnswerAspect.EMPTINESS, reads), fixed(e, reads)), asked);
    }

    /**
     * How an optional that is no binding, name or choice holding a value was read, chosen as
     * {@link #truth} chooses.
     */
    private Derivation present(Core standing, InputReads reads) {
        Core e = Core.withoutStanding(standing);
        AnOperationApplied applied = AnOperationApplied.of(e);
        Derivation taken = firstThatReadsIt(List.of(
                () -> writtenOut(e, AnswerAspect.PRESENCE, reads),
                () -> ofAnElementOfAnAnswer(e, AnswerAspect.PRESENCE, reads),
                () -> byALaw(applied, e, AnswerAspect.PRESENCE, reads, itself(e, reads)),
                // After the law, which says which element the entry is where the map stands at a
                // position: this says only that there is one.
                () -> reads.mapLookedUpUnderOneOfItsOwnKeys(e, read.rules().symbols(),
                        read.rules().newtypes()) != null
                        ? leaf(new Derivation.UnderOneOfItsOwnKeys(), e, reads) : null,
                () -> acrossAWalk(e, AnswerAspect.PRESENCE, reads),
                () -> acrossARecursion(e, AnswerAspect.PRESENCE, reads),
                () -> {
                    DecisionSubject subject = reads.pathOf(e, read.rules().newtypes())
                            instanceof ValuesAt.At(TermPath at)
                            ? new DecisionSubject.AnInput(at) : answerAt(e, reads);
                    return subject == null ? null
                            : leaf(new Derivation.PresentInASubject(subject), e, reads);
                }));
        return taken != null ? taken
                : unread(e, reads, unreadAs(applied, AnswerAspect.PRESENCE, reads));
    }

    /**
     * How many readings of one condition are made
     * ({@link CompositionBudget#READINGS_OF_ONE_CONDITION}), read here and nowhere else, at the
     * figure the compilation asking holds it to.
     */
    private static int readings() {
        return CompositionBudget.READINGS_OF_ONE_CONDITION.maximum();
    }


    /**
     * Why {@code more} readings of the condition, made at one place where it splits, are not
     * made — or null where they are, taken from what this reading has left to make.
     *
     * <p>Asked before any of them is read, so that what stops is the reading and not a count of
     * what was read; and asked of the readings a rule tried and gave up as much as of the ones it
     * kept, which were made all the same.
     *
     * <p>Two figures, each of its own. How many readings one way down comes to is
     * {@link #readings}: a reading of {@code reads} split into {@code more} is that many times as
     * many. How many are made in all, along every way, is the other: a value chosen by cases holds
     * the conditions that chose it, so ways that each stay under the first can come to more than
     * any figure in all.
     *
     * @param splitting the values the split is of, which decide how many readings it is one of
     *                  ({@link InputReads#readingsASplitIsOneOf}). Named by every split, so that
     *                  none counts the applications the values do not turn on
     */
    private WhyUnread splitInto(InputReads reads, long more, Denotation... splitting) {
        return splitInto(readingsASplitIsOneOf(reads, splitting), more);
    }

    /** The same, of a split whose readings are worked out by counting
     *  ({@link #splitInto(long, LongUnaryOperator)}). */
    private WhyUnread splitInto(InputReads reads, LongUnaryOperator count,
                                Denotation... splitting) {
        return splitInto(readingsASplitIsOneOf(reads, splitting), count);
    }

    /** How many readings of one condition splitting {@code splitting}, read under {@code reads},
     *  is one of. */
    private long readingsASplitIsOneOf(InputReads reads, Denotation... splitting) {
        return reads.readingsASplitIsOneOf(List.of(splitting));
    }

    /** {@code closure} and the values {@code occurrences} stand for, which a split into the
     *  closure's applications on them is of. */
    private static Denotation[] valuesOf(Denotation closure,
                                         List<ReadMeaning.Occurrence> occurrences) {
        List<Denotation> out = new ArrayList<>();
        out.add(closure);
        for (ReadMeaning.Occurrence each : occurrences) {
            out.add(each.value());
        }
        return out.toArray(Denotation[]::new);
    }

    /** The same, of a reading that is one of {@code readingsAlready} readings. */
    private WhyUnread splitInto(long readingsAlready, long more) {
        if (more > 0 && readingsAlready > readings() / more) {
            return WhyUnread.pastTheReadings();
        }
        return made(more);
    }

    /**
     * The same, of a split whose readings are worked out by counting {@code count}, which is asked
     * to count no further than the figures can tell.
     *
     * <p>That is one more than the larger of what either figure leaves: past it the split is
     * refused whatever the rest comes to, so a count that reaches it has said all there is to say.
     * Left to run on, a count of every combination of independent conditions is a work that no
     * figure bounds, done to find out that a figure was passed.
     *
     * @param readingsAlready how many readings of one condition the split is one of
     * @param count the readings the split makes, or the limit it was asked to count to where they
     *              are that many or more
     */
    private WhyUnread splitInto(long readingsAlready, LongUnaryOperator count) {
        long mostAsked = Math.max(readings() / readingsAlready, readingsLeft) + 1;
        return splitInto(readingsAlready, count.applyAsLong(mostAsked));
    }

    /** Why {@code more} readings are not made in all — or null where they are, taken from what is
     *  left ({@link #splitInto}, for a split no way down counts). */
    private WhyUnread made(long more) {
        if (more > readingsLeft) {
            readingsLeft = 0;
            return WhyUnread.pastTheTotalReadings();
        }
        readingsLeft -= more;
        return null;
    }

    /**
     * The position of the input whose holding something is what the container {@code container}
     * holding something comes to, or empty where there is none.
     *
     * <p>A container at a position of the input is that position. A map built by filing under the
     * key of each element of a list ({@link KeyedAccumulation}) has an entry for each element's
     * key, so it holds something exactly where the list does, and the list exactly where the
     * container it was made from does ({@link InputReads#holdingSomethingWhere}), whatever values it
     * made of that container's elements. Any other container — a filter of one, say — may be empty
     * with what it was made of not, and is not read back to it.
     */
    static Optional<TermPath> positionHoldingWhatItHolds(Denotation container,
                                                         InputReading read) {
        return container.at().pathOf(container.value(), read.rules().newtypes())
                instanceof ValuesAt.At(TermPath at) ? Optional.of(at)
                : read.settled(HeldWhere.ASKED,
                        new HeldWhere(new NodeRead(container.value(), container.at())));
    }

    /** The position the container at {@code container}, at no position itself, holds something
     *  where it does ({@link #positionHoldingWhatItHolds}). */
    private record HeldWhere(NodeRead container) {

        static final ReadingQuestion<HeldWhere, Optional<TermPath>> ASKED =
                new ReadingQuestion<>(HeldWhere::workedOut);

        private Optional<TermPath> workedOut(InputReading.Answering by) {
            return new Pullback(by).positionFiledFrom(container.node(), container.reads());
        }
    }

    private Optional<TermPath> positionFiledFrom(Core container, InputReads reads) {
        Symbols symbols = read.rules().symbols();
        DeclarationNewtypes newtypes = read.rules().newtypes();
        Denotation whole = reads.standing(container, symbols, newtypes);
        KeyedAccumulation filed = KeyedAccumulation.of(whole.value(), whole.at(), sides(),
                blocksAt(whole, symbols, newtypes));
        return filed != null && whole.at().holdingSomethingWhere(filed.walked(), symbols, newtypes)
                instanceof ValuesHeld.At(TermPath at) ? Optional.of(at) : Optional.empty();
    }

    /**
     * {@code block}'s body read on each of its applications in {@code at}, held to how many readings
     * of one condition are made, each handed an occurrence there on some row ({@link KeptTruths}) —
     * for every reader of a closure over values written out.
     */
    static InputReads.Applications applicationsOf(Core.Block block, InputReads at,
                                                  InputReading read) {
        return at.applicationsOf(block, read.rules().symbols(), read.rules().newtypes(),
                readings(), KeptTruths.readIn(read));
    }

    /**
     * The one of {@code rules} an expression is read by ({@link RuleChoice}). What each said of
     * the rows of what it concluded is held against it, and only the one kept says into the
     * candidate this is being tried under: what a rule set aside said is dropped with it.
     */
    private Derivation firstThatReadsIt(List<Supplier<Derivation>> rules) {
        List<Supplier<Derivation>> tried = new ArrayList<>(rules.size());
        for (Supplier<Derivation> rule : rules) {
            tried.add(underTrial(rule));
        }
        Derivation chosen = RuleChoice.firstThatReadsIt(tried, met, trying);
        Trial kept = triedAndConcluded.get(chosen);
        if (kept != null && !underTrial.isEmpty()) {
            underTrial.newest().absorb(kept);
        }
        return chosen;
    }

    /**
     * Some arm of {@code match} taken, and what {@code states} reads of that arm's body where it is
     * taken — for a match a condition is, and for one that chooses a value a condition compares.
     *
     * <p>An arm is taken where the value is one of its cases and none of an arm before it. Which
     * cases a value written in the source is is settled before any row ({@link
     * InputReads#whetherEveryRowTakes}); one a row controls is a case the row writes at its position
     * or stands the dependency in with.
     */
    private Derivation.MatchArms armsOf(Optional<UndividedByARelation.Working> decidedBy,
                                        Core.Match match, InputReads reads,
                                        BiFunction<Core, InputReads, Derivation> states) {
        // Which case a run takes is settled before it takes an arm, as the condition of an if is:
        // read in the layers around the choice, and not in the one for its arms.
        List<Derivation> selections = selectionsOf(match, reads);
        return decidingTheArms(decidedBy, () -> armsOfAMatch(match, reads, selections, states));
    }

    /**
     * The arms of {@code match}, read for what a condition states of them. No layer is added to
     * what decides the arms ({@link #decidingTheArms}): these are no arms of the comparison being
     * asked, and a layer is part of the state a reading kept to be taken again is keyed by, so one
     * here would make every reading of a {@code match} another.
     */
    private Derivation.MatchArms armsOfAMatch(Core.Match match, InputReads reads,
                                              BiFunction<Core, InputReads, Derivation> states) {
        return armsOfAMatch(match, reads, selectionsOf(match, reads), states);
    }

    private Derivation.MatchArms armsOfAMatch(Core.Match match, InputReads reads,
                                              List<Derivation> selections,
                                              BiFunction<Core, InputReads, Derivation> states) {
        boolean ofAnEntry = reads.holdsAnEntryLookedUp(match.scrutinee(),
                read.rules().symbols(), read.rules().newtypes());
        List<Derivation.MatchArms.Arm> arms = new ArrayList<>();
        for (int i = 0; i < match.cases().size(); i++) {
            Core.Case arm = match.cases().get(i);
            InputReads inside = reads.choosing(Choice.Decides.ofCase(match, arm),
                    read.rules().symbols(), read.rules().newtypes());
            Derivation found = onTheElementFound(match, arm, reads, inside, states);
            arms.add(new Derivation.MatchArms.Arm(selections.get(i),
                    found != null ? found : states.apply(arm.body(), inside),
                    ofAnEntry && arm.binding() instanceof Core.ArmBinding.Payload));
        }
        return new Derivation.MatchArms(arms);
    }

    /**
     * The arms of {@code attempt}, an attempt to build a value, each read as {@code states} reads
     * what the arm answers where it is taken: where the value was built, and where it was not.
     */
    private Derivation.MatchArms armsOf(Optional<UndividedByARelation.Working> decidedBy,
                                        Core.IfConstructed attempt, InputReads reads,
                                        BiFunction<Core, InputReads, Derivation> states) {
        List<Derivation> taken = attempted(attempt, reads);
        return decidingTheArms(decidedBy, () -> armsOfAnAttempt(attempt, reads, taken, states));
    }

    /** The same of an attempt to build a value, with no layer added ({@link #armsOfAMatch}). */
    private Derivation.MatchArms armsOfAnAttempt(Core.IfConstructed attempt, InputReads reads,
                                                 BiFunction<Core, InputReads, Derivation> states) {
        return armsOfAnAttempt(attempt, reads, attempted(attempt, reads), states);
    }

    private Derivation.MatchArms armsOfAnAttempt(Core.IfConstructed attempt, InputReads reads,
                                                 List<Derivation> taken,
                                                 BiFunction<Core, InputReads, Derivation> states) {
        List<Choice.Arm> arms = Choice.of(attempt).arms();
        List<Derivation.MatchArms.Arm> out = new ArrayList<>();
        for (int i = 0; i < arms.size(); i++) {
            InputReads inside = reads.choosing(arms.get(i).decidedBy(), read.rules().symbols(),
                    read.rules().newtypes());
            out.add(new Derivation.MatchArms.Arm(taken.get(i),
                    states.apply(arms.get(i).answers(), inside)));
        }
        return new Derivation.MatchArms(out);
    }

    /**
     * What {@code arm} states where it opens what an operation found among the elements of a
     * container written out — the element its closure holds of, applied to each in turn from the
     * first until one holds — read on each element as the arm taken where that is the one found:
     * where the closure holds of it and of none before it. Null where {@code arm} binds no such
     * value, or reading it on each element is past what one condition is read in.
     *
     * <p>The value found is the first the closure holds of. The law says it is an element the
     * closure holds of ({@link BoundOperationFacts#answersAnElementWhereTheClosureHolds}), and
     * the operation applies the closure no further than the first that holds
     * ({@link HowAClosureIsApplied#UNTIL_ONE_HOLDS}): of any element after it, nothing was asked.
     * Over what an operation kept, an element is one of them where it was kept, so the arm taken
     * on it is where it was kept and the closure holds of it, and of none before it were both.
     */
    private Derivation onTheElementFound(Core.Match match, Core.Case arm, InputReads reads,
                                         InputReads inside,
                                         BiFunction<Core, InputReads, Derivation> states) {
        if (!(arm.binding() instanceof Core.ArmBinding.Payload) || arm.binder() == null
                || !Boolean.TRUE.equals(LawAtACall.presentWhereTaken(arm))) {
            return null;
        }
        Denotation looked = reads.standing(match.scrutinee(), read.rules().symbols(),
                read.rules().newtypes());
        if (!(AnOperationApplied.of(Core.withoutStanding(looked.value()))
                instanceof AnOperationApplied applied)) {
            return null;
        }
        BoundOperationFacts.Found found = DefaultBoundOperationFacts.get()
                .answersAnElementWhereTheClosureHolds(applied.operation());
        int at = found == null ? -1 : CallArguments.positionOf(found.closure(),
                applied.operation());
        if (at < 0 || at >= applied.args().size()) {
            return null;
        }
        Denotation closure = looked.at().denotes(applied.args().get(at), read.rules().symbols(),
                read.rules().newtypes());
        if (closure == null || !(Core.withoutStanding(closure.value()) instanceof Core.Block block)
                || block.params().size() != 1 || block.params().getFirst() == null
                || block.params().getFirst().binding() == null
                || !(applicationsOf(block, closure.at(), read)
                        instanceof InputReads.Applications.Each(var each, var how))
                || how != HowAClosureIsApplied.UNTIL_ONE_HOLDS || each.isEmpty()
                || splitInto(inside, each.size(), looked) != null) {
            return null;
        }
        Core.Binder parameter = block.params().getFirst();
        Core.Read handed = new Core.Read(parameter.name(), parameter.binding(),
                block.paramTypes().getFirst(), block.pos());
        List<Derivation.MatchArms.Arm> onEach = new ArrayList<>();
        for (InputReads.Applications.Made made : each) {
            onEach.add(new Derivation.MatchArms.Arm(
                    whereItIsKept(observe(block.body(), AnswerAspect.TRUTH, made.reads()),
                            made.keptWhere()),
                    states.apply(arm.body(), inside.holdingOneItMayHold(arm,
                            new Denotation(handed, made.reads()), read.rules().newtypes()))));
        }
        return new Derivation.MatchArms(onEach);
    }

    /**
     * Whether each arm of {@code match} selects the value it matches, in the order the arms are
     * written — each on its own, and not yet that no arm before it does.
     */
    private List<Derivation> selectionsOf(Core.Match match, InputReads reads) {
        Set<TypeSymbol> written = reads.casesWritten(match.scrutinee(),
                read.rules().symbols(), read.rules().newtypes());
        DecisionSubject subject = subjectOf(new Denotation(match.scrutinee(), reads));
        // Which case the scrutinee is, read once for the match where no arm settles it on its own
        // and it is no value a row controls: every arm selects off the same reading of it.
        WhichCase scrutinee = null;
        List<Derivation> out = new ArrayList<>();
        for (Core.Case arm : match.cases()) {
            Optional<Boolean> every = InputReads.whetherEveryRowTakes(arm, written);
            if (every.isPresent()) {
                out.add(new Derivation.CasesWrittenOut(every.get()));
            } else if (arm.pattern() == null) {
                out.add(new Derivation.CasesWrittenOut(true));
            } else if (subject != null) {
                out.add(new Derivation.CasesOfASubject(subject,
                        CasesLeft.selectedBy(arm.pattern())));
            } else if (LawAtACall.presentWhereTaken(arm) instanceof Boolean present) {
                // An optional is of its present case exactly where it holds a value, which is the
                // observation the reading has a rule for whatever made the optional.
                out.add(new Derivation.UnderADenial(observe(match.scrutinee(),
                        AnswerAspect.PRESENCE, reads), !present));
            } else {
                if (scrutinee == null) {
                    scrutinee = answered(new Denotation(match.scrutinee(), reads),
                            WhyUnread.AtNoPosition.Place.SCRUTINEE);
                }
                out.add(selecting(scrutinee, arm));
            }
        }
        return out;
    }

    /** What a row controls that {@code value} is, where it is one: a position of the input, or what
     *  a dependency the row stands in answered. */
    private DecisionSubject subjectOf(Denotation value) {
        return value.at().pathOf(value.value(), read.rules().newtypes())
                instanceof ValuesAt.At(TermPath at)
                ? new DecisionSubject.AnInput(at) : answerAt(value.value(), value.at());
    }

    /** Whether a value that is {@code answered}, read once wherever it stands, is of a case
     *  {@code arm} selects. */
    private static Derivation selecting(WhichCase answered, Core.Case arm) {
        return switch (answered) {
            // One of several values the source wrote out, each of which may take another arm.
            case WhichCase.Written(var cases) ->
                    InputReads.whetherEveryRowTakes(arm, cases)
                            .<Derivation>map(Derivation.CasesWrittenOut::new)
                            .orElseGet(() -> new Derivation.Stopped(new WhyUnread.AtNoPosition(
                                    WhyUnread.AtNoPosition.Place.SCRUTINEE), false));
            case WhichCase.AtAnInput(TermPath at) -> new Derivation.CasesOfASubject(
                    new DecisionSubject.AnInput(at), CasesLeft.selectedBy(arm.pattern()));
            case WhichCase.AtAnAnswer(var answer) -> new Derivation.CasesOfASubject(
                    answer, CasesLeft.selectedBy(arm.pattern()));
            case WhichCase.Unread(WhyUnread why) -> new Derivation.Stopped(why, false);
            case WhichCase.ByItsArms(var arms) ->
                    new Derivation.OneOfItsArms(arms.stream().map(each ->
                            new Derivation.MatchArms.Arm(each.reached(),
                                    selecting(each.answers(), arm))).toList());
        };
    }

    /**
     * Which case {@code value} is, where it stands: written in arms where it is chosen by them, and
     * at each arm what that arm answers.
     *
     * <p>The one reading of it, for the value a {@code match} chooses its arm by and for what each
     * arm of a choice that value is answers.
     *
     * @param nowhere what the value is, as the place it stands at no position, where it is made of
     *                nothing followed back to the input
     */
    private WhichCase answered(Denotation value, WhyUnread.AtNoPosition.Place nowhere) {
        Inside.AChoice chosen = aChoiceAt(value);
        if (chosen != null) {
            WhyUnread past = splitInto(value.at(), readingsOf(value, readings(), false),
                    value);
            if (past != null) {
                return new WhichCase.Unread(past);
            }
            return answeredByItsArms(chosen, nowhere);
        }
        Set<TypeSymbol> written = value.at().casesWritten(value.value(), read.rules().symbols(),
                read.rules().newtypes());
        if (written != null && !written.isEmpty()) {
            return new WhichCase.Written(written);
        }
        if (value.at().pathOf(value.value(), read.rules().newtypes())
                instanceof ValuesAt.At(TermPath at)) {
            return new WhichCase.AtAnInput(at);
        }
        DecisionSubject.AnAnswer answer = answerAt(value.value(), value.at());
        if (answer != null) {
            return new WhichCase.AtAnAnswer(answer);
        }
        WhichCase called = calledFor(value);
        // Made of nothing followed back to the input: what an operation answers, or a value the
        // source works out.
        return called != null ? called : new WhichCase.Unread(
                new WhyUnread.AtNoPosition(nowhere));
    }

    /** {@code chosen}'s arms, each reached where a run takes it and answering what it does. */
    private WhichCase answeredByItsArms(Inside.AChoice chosen,
                                       WhyUnread.AtNoPosition.Place nowhere) {
        InputReads where = chosen.at();
        List<Derivation> taken = entering(chosen.node().value(), where);
        List<Choice.Arm> choice = chosen.node().choice().arms();
        List<WhichCase.Arm> arms = new ArrayList<>();
        for (int i = 0; i < choice.size(); i++) {
            InputReads inside = where.choosing(choice.get(i).decidedBy(), read.rules().symbols(),
                    read.rules().newtypes());
            arms.add(new WhichCase.Arm(taken.get(i),
                    answered(new Denotation(choice.get(i).answers(), inside), nowhere)));
        }
        return new WhichCase.ByItsArms(arms);
    }

    /**
     * What {@code value} answers where it is a call of a behavior that is no dependency the row
     * stands in: a value a run works out, whose case is not read where the call stands
     * ({@link #whatABehaviorAnswers}) — or null where it is no such call.
     */
    private WhichCase calledFor(Denotation value) {
        Denotation stands = value.at().standing(value.value(), read.rules().symbols(),
                read.rules().newtypes());
        if (!(AnOperationApplied.of(Core.withoutStanding(stands.value()))
                instanceof AnOperationApplied(ValueName.Behavior behavior, List<Core> _))
                || stands.at().standsIn(behavior)) {
            return null;
        }
        return new WhichCase.Unread(whatABehaviorAnswers(behavior, stands.at()));
    }

    /**
     * What a run getting past a construction states of one clause it is held to: that clause
     * holding of what the construction hands it.
     *
     * @param clause the clause, or that a declaration whose clauses govern the value was not
     *               reached and what is stated is that the invariant could not be read
     * @param stated what the clause holding states of the input
     */
    record OfAClause(ClauseOfAConstruction clause, Pulled stated) {

        OfAClause {
            Objects.requireNonNull(clause, "a statement is of a clause, or of an invariant not"
                    + " reached");
            Objects.requireNonNull(stated, "a clause holding states something, if only that it"
                    + " was not read");
        }
    }

    /**
     * What a run getting past {@code construction} states of this input, one clause at a time:
     * each clause of the invariant of the type it builds holding of what it is handed, in the order
     * the construction checks them, which is what the arm of an attempt of the same construction
     * that built the value states of them together. Read as an arm of a fork is read: off the
     * values the construction is handed.
     *
     * <p>A clause apiece, because a run along a way stops at the first clause the way's inputs
     * break, and which of them that is is a question of each clause and not of their conjunction.
     * One reading of the values for every clause: the clauses differ only in what is concluded.
     *
     * <p>One entry and no clause where a declaration governing the value was not reached.
     */
    static List<OfAClause> ofAConstruction(Core.Construct construction, InputReads reads,
                                           InputReading read) {
        return read.settled(GettingPast.ASKED, new GettingPast(construction, reads));
    }

    /** What a run getting past the construction {@code past} states ({@link #ofAConstruction}). */
    private record GettingPast(Core.Construct past, InputReads reads) implements OfACondition {

        static final ReadingQuestion<GettingPast, List<OfAClause>> ASKED =
                new ReadingQuestion<>(GettingPast::workedOut);

        private List<OfAClause> workedOut(InputReading.Answering by) {
            return eachClause(past, reads, by);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof GettingPast that && past == that.past
                    && reads.equals(that.reads);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(past) * 31 + reads.hashCode();
        }
    }

    private static List<OfAClause> eachClause(Core.Construct construction, InputReads reads,
                                              InputReading.Answering by) {
        Pullback reading = new Pullback(by, namesIn(construction, reads, by.read()));
        ClausesInOrder clauses = ClausesInOrder.at(construction, by.read().rules());
        if (!clauses.everyRuleReached()) {
            return List.of(new OfAClause(new ClauseOfAConstruction.NotReached(),
                    reading.pulled(new Derivation.Stopped(
                            new WhyUnread.AnInvariantNotReached(), false))));
        }
        List<Derivation> holds = reading.holding(clauses, reads);
        WhatWasLeft left = reading.left(null);
        List<OfAClause> out = new ArrayList<>(holds.size());
        for (int each = 0; each < holds.size(); each++) {
            out.add(new OfAClause(
                    new ClauseOfAConstruction.Held(clauses.inOrder().get(each).clause()),
                    reading.pulled(new Derivation.ItWasBuilt(List.of(holds.get(each))), left)));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * What a run entering each arm of {@code fork} — a {@code match}, or an attempted construction
     * — states, where {@code fork} is read in {@code reads} ({@link #entering}). Every arm at
     * once: what one arm states is a fact of the whole fork.
     */
    static List<Pulled> ofTheArms(Core fork, InputReads reads, InputReading read) {
        return read.settled(Entering.ASKED, new Entering(new NodeRead(fork, reads)));
    }

    /** The same, of its arm {@code part}. */
    static Pulled ofTheArm(Core fork, int part, InputReads reads, InputReading read) {
        return ofTheArms(fork, reads, read).get(part);
    }

    /** What a run entering each arm of the fork at {@code fork} states ({@link #ofTheArms}). */
    private record Entering(NodeRead fork) implements OfACondition {

        static final ReadingQuestion<Entering, List<Pulled>> ASKED =
                new ReadingQuestion<>(Entering::workedOut);

        private List<Pulled> workedOut(InputReading.Answering by) {
            // An arm is entered on what the fork tests: a match's scrutinee, or the construction
            // an attempt is of.
            Core tested = Core.withoutStanding(fork.node()) instanceof Core.Match match
                    ? match.scrutinee() : fork.node();
            Pullback reading = new Pullback(by, namesIn(tested, fork.reads(), by.read()));
            List<Derivation> entered = reading.entering(fork.node(), fork.reads());
            WhatWasLeft left = reading.left(null);
            return entered.stream().map(arm -> reading.pulled(arm, left)).toList();
        }
    }

    /**
     * The piece of a string of the input that {@code attempt} builds a newtype of, where the value
     * it is handed is one — or nothing where it is not.
     *
     * <p>The flow the clauses of the newtype are read over: the value is the piece, the piece is of
     * the string the split was handed, and that string stands at a position of the input, read in
     * {@code reads} as any other value is, through the names, closures and arms above it. Only a
     * string that is the position itself or a case conversion of it is read, since what another
     * operation answers is no string whose pieces the position's strings are parted into.
     */
    static List<PieceDemand> ofThePiecesAttempted(Core.IfConstructed attempt, InputReads reads,
                                                  InputReading read) {
        return read.settled(PiecesAttempted.ASKED,
                new PiecesAttempted(new NodeRead(attempt, reads)));
    }

    /** The pieces the attempt at {@code attempt} builds a newtype of
     *  ({@link #ofThePiecesAttempted}). */
    private record PiecesAttempted(NodeRead attempt) {

        static final ReadingQuestion<PiecesAttempted, List<PieceDemand>> ASKED =
                new ReadingQuestion<>(PiecesAttempted::workedOut);

        private List<PieceDemand> workedOut(InputReading.Answering by) {
            return new Pullback(by).piecesAttempted((Core.IfConstructed) attempt.node(),
                    attempt.reads());
        }
    }

    /**
     * The string at a position of the input that {@code call} comes out true for exactly when it
     * is one of the strings of {@code accepts}, where {@code call} asks of the pieces of a string
     * that some, or every, one of a window of them is in a language — or nothing where it asks
     * anything else.
     *
     * @param at      where the string the pieces are of stands
     * @param accepts the language of the strings, which {@code call} comes out true for where
     *                {@code holds} and false for otherwise
     * @param denied  whether {@code call} says the denial of what {@code says} reads off the
     *                pieces: every piece in a language is no piece out of it, and is read as that
     * @param says    what is asked of the pieces
     */
    record StringByItsPieces(TermPath at, StringsLanguage accepts, boolean holds, boolean denied,
                             Derivation.SomePieceInALanguage.Said says) {}

    /**
     * What the truth of {@code call}, read in {@code reads}, comes to as a statement about the
     * string whose pieces it asks about ({@link StringByItsPieces}): taken from the one reading of
     * the call every reader of the condition is handed.
     */
    static StringByItsPieces ofTheStringByItsPieces(Core call, InputReads reads,
                                                    InputReading read) {
        Pulled stated = ofATruth(call, reads, read);
        if (!(stated.proposition() instanceof Proposition.InTheStrings(
                Proposition.InTheStrings.Strings.AtAPosition(TermPath at, var _),
                StringsLanguage accepts, boolean holds, var _))) {
            return null;
        }
        for (Leaf each : stated.leaves()) {
            if (Derivation.readOff(each.step()) instanceof Derivation.SomePieceInALanguage found
                    && found.accepts().equals(accepts)) {
                return new StringByItsPieces(at, accepts, holds, found.holds() != holds,
                        found.says());
            }
        }
        return null;
    }

    private List<PieceDemand> piecesAttempted(Core.IfConstructed attempt, InputReads reads) {
        Core.Construct built = attempt.construct();
        if (built.values().size() != 1 || !read.rules().newtypes().of(built.typeName().key())) {
            return List.of();
        }
        Pieces piece = pieceThatWasKeptByIndex(built.values().getFirst().value(), reads);
        if (piece == null || piece.separator().isEmpty()) {
            return List.of();
        }
        Quantity string = valueOfTheInput(
                piece.split().args().get(piece.parted().string().position()), piece.at());
        CaseMapping through = string == null ? null : conversionOf(string);
        if (through == null) {
            return List.of();
        }
        List<NumericTerm> made = switch (string) {
            case DecisionAtom.OfTheInput(NumericTerm term, var _) -> List.of(term);
            case Quantity.WhatAnOperationAnswers answers -> answers.positionsItIsMadeOf();
            default -> List.of();
        };
        if (made.size() != 1 || made.getFirst().placesReadOff().size() != 1) {
            return List.of();
        }
        return List.of(new PieceDemand(made.getFirst().placesReadOff().getFirst(), through,
                piece.separator().getAsInt(), built.type()));
    }

    /**
     * What case conversions make of the position {@code string} is made of — none where it is the
     * position itself — or null where it is made of anything else, which is no string whose pieces
     * the position's strings are parted into.
     */
    private static CaseMapping conversionOf(Quantity string) {
        ConvertedText.Conversion made = ConvertedText.conversionOf(string);
        return made != null && made.from() instanceof DecisionAtom.OfTheInput
                ? made.through() : null;
    }

    /**
     * What a run entering each arm of the choice {@code fork} is ({@link Choice#of}) states, where
     * {@code fork} is read in {@code reads}.
     *
     * <p>Every arm at once, because what one arm states is a fact of the whole fork: the arms
     * before it not taken and its own taken. So the fork is read once — an {@code if}'s condition,
     * a {@code match}'s selections, an attempt's clauses, how a library operation's arguments
     * stand in each of its cases — and each arm concluded off that one reading.
     *
     * <p>The arms as {@link Choice} numbers them: an {@code if}'s branch taken where its condition
     * holds first, a {@code match}'s and a library operation's cases in the order they are
     * written, and an attempt's built arm first and then its departures as written.
     */
    private List<Derivation> entering(Core fork, InputReads reads) {
        return switch (Core.withoutStanding(fork)) {
            case Core.If iff -> {
                Derivation cond = observe(iff.cond(), AnswerAspect.TRUTH, reads);
                yield List.of(cond, new Derivation.UnderADenial(cond, true));
            }
            case Core.Match match -> {
                List<Derivation> selections = selectionsOf(match, reads);
                List<Derivation> out = new ArrayList<>();
                for (int part = 0; part < selections.size(); part++) {
                    out.add(new Derivation.AnArmTaken(selections.subList(0, part),
                            selections.get(part)));
                }
                yield out;
            }
            case Core.IfConstructed attempt -> attempted(attempt, reads);
            // An operation of the library answering one of its arguments by how they stand: each
            // case reached where they stand as it says and no case before it does.
            case Core call -> {
                Choice choice = Choice.of(call);
                if (choice == null) {
                    throw new IllegalArgumentException(call.getClass().getSimpleName() + " at "
                            + call.pos() + " is no choice with arms a run enters");
                }
                List<Derivation> stand = new ArrayList<>();
                for (Choice.Arm arm : choice.arms()) {
                    stand.add(howTheArgumentsStand(arm, reads, new Denotation(fork, reads)));
                }
                List<Derivation> out = new ArrayList<>();
                for (int part = 0; part < stand.size(); part++) {
                    out.add(new Derivation.AnArmTaken(stand.subList(0, part), stand.get(part)));
                }
                yield out;
            }
        };
    }

    /**
     * What each arm of {@code attempt} being taken states, in the order {@link Choice} numbers
     * them: the value built, where every clause of the invariant holds of what the attempt hands
     * it; and each departure, where the first clause not to hold is one it answers.
     *
     * <p>A departure naming a clause answers that clause, and one naming none answers every clause
     * no other departure names. A clause this reading could not read stands in its place, since
     * whether it holds decides the arms after it as much as one that was read.
     */
    private List<Derivation> attempted(Core.IfConstructed attempt, InputReads reads) {
        ClausesInOrder clauses = ClausesInOrder.at(attempt.construct(), read.rules());
        if (!clauses.everyRuleReached()) {
            return Collections.nCopies(1 + attempt.els().size(), new Derivation.Stopped(
                    new WhyUnread.AnInvariantNotReached(), false));
        }
        List<Derivation> holds = holding(clauses, reads);
        List<Derivation> out = new ArrayList<>();
        out.add(new Derivation.ItWasBuilt(holds));
        for (Core.ElseArm arm : attempt.els()) {
            Choice.Decides.ItDeparted departure = Choice.Decides.ofDeparture(attempt, arm);
            List<Boolean> answers = clauses.inOrder().stream()
                    .map(clause -> departure.answers(clause.clause()))
                    .toList();
            out.add(new Derivation.ItDeparted(holds, answers));
        }
        return out;
    }

    /** Each of {@code clauses} holding, read over what the construction hands it, in order. */
    private List<Derivation> holding(ClausesInOrder clauses, InputReads reads) {
        List<Derivation> holds = new ArrayList<>();
        for (ClausesInOrder.OneClause clause : clauses.inOrder()) {
            holds.add(switch (clause) {
                case ClausesInOrder.OneClause.Stated stated -> observe(stated.term(),
                        AnswerAspect.TRUTH, reads.forADeclaredRule(stated.elements())
                                .handingTheFields(stated.given(), reads, read.rules().newtypes()));
                case ClausesInOrder.OneClause.Unread unread -> new Derivation.Stopped(
                        new WhyUnread.AClauseOfAnInvariant(unread.clause(), unread.why()), false);
            });
        }
        return holds;
    }

    /**
     * What a call the domain has no words for would be said as, where it is a string held to a
     * pattern: the statement a way through the body may take what it makes certain of.
     */
    private Optional<Proposition.Unread.CouldBe> couldBeSaid(AnOperationApplied applied, Core e,
                                                             InputReads reads) {
        Derivation.AStringInALanguage held = new ALawRead(applied, e, reads).stringInALanguage();
        return held == null ? Optional.empty() : Optional.of(new Proposition.Unread.CouldBe(
                new Proposition.InTheStrings.Strings.AtAPosition(held.string()), held.accepts()));
    }

    /**
     * How {@code applied} coming out on {@code aspect} was read by what settles that side of its
     * answer: its law, read over the arguments it was handed, or the closing that names what the
     * domain has no words for, stopped at {@code stopsAt} — or null where nothing settles it.
     */
    private Derivation byALaw(AnOperationApplied applied, Core e, AnswerAspect aspect,
                              InputReads reads, ReadOff stopsAt) {
        if (applied == null || !(applied.operation() instanceof ValueName.Stdlib operation)) {
            return null;
        }
        return switch (DefaultBoundOperationFacts.get().settled(operation,
                OperationLaw.Observed.of(aspect))) {
            case null -> null;
            case BoundOperationFacts.Settled.Unsaid(Unsayable why) -> leaf(new Derivation.Stopped(
                    new WhyUnread.NoWordsFor(operation, OperationLaw.Observed.of(aspect), why),
                    fixed(e, reads), couldBeSaid(applied, e, reads)), stopsAt);
            case BoundOperationFacts.Settled.Open _ -> leaf(new Derivation.Stopped(
                    new WhyUnread.NotProvedOfItsBody(operation, OperationLaw.Observed.of(aspect)),
                    fixed(e, reads)), stopsAt);
            case BoundOperationFacts.Settled.ByALaw(
                    OperationLaw.Observation<DeclaredArgument> law, var _) ->
                    madeBy(e, new Derivation.ByALaw(callOf(operation, applied, reads,
                            LawArguments.named(law.equivalentTo())), aspect,
                            new ALawRead(applied, e, reads).of(law.equivalentTo())));
            case BoundOperationFacts.Settled.ByALaw(OperationLaw.Size<DeclaredArgument> _, var _) ->
                    throw new IllegalStateException(operation + " settles a side of its answer"
                            + " with how many it holds");
        };
    }

    /**
     * How many {@code value}, read in {@code at}, holds, as a number of the quantities a condition
     * is read over: the size of a position, or the size an operation's law says its answer has.
     */
    private sealed interface Sized {

        record AsAForm(LinearForm<Quantity> form) implements Sized {}

        record NotSized(WhyUnread why) implements Sized {}
    }

    /** What each number of a law's form was read as at a call, or why one was not. */
    private sealed interface Numbers {

        record EachNumber(Map<LawNumber<?>, LinearForm<Quantity>> each) implements Numbers {}

        record NotRead(WhyUnread why) implements Numbers {}
    }

    /** What an element a law names is, inside a statement about some element of its container. */
    private sealed interface ElementAt {

        /** The element of the container {@code container} is: one a row writes, or one inside what
         *  a dependency answered. */
        record AtASubject(DecisionSubject container) implements ElementAt {}

        /**
         * A value the element is, read in {@code at}: one the source wrote out, or what a walk
         * answered on one element of what it walked.
         */
        record AValue(Core value, InputReads at) implements ElementAt {}

        /** One of the pieces of a string a split leaves, or one of its characters, whichever one
         *  the statement is about. */
        record APiece(Pieces of) implements ElementAt {}

        /**
         * An entry of a map a fold built by filing under the key of each element of a list
         * ({@link KeyedAccumulation}): whichever element's key the entry is for. It is no value of
         * the input and stands at no position, so what a statement about it is about is what the
         * elements of its key come to.
         *
         * @param key where the key the entry is filed under stands among the places of the list's
         *            elements, or null where the key is no place of an element
         */
        record AnEntry(DecisionSubject key) implements ElementAt {}

        /**
         * A key of a map held at a position: an element of the list of the map's keys, standing
         * at the place the keys stand at.
         *
         * @param key where the keys of the map stand
         */
        record AKey(DecisionSubject key) implements ElementAt {}

        /**
         * Any element of what {@code operation} answered, of which nothing is known but the side
         * every element of that answer comes out on ({@link Derivation.EveryElementMeetsIt}). It
         * stands at no position, and is no value written out.
         */
        record OfAnAnswerEveryElementOfWhichIs(ValueName operation, SideAnswered side)
                implements ElementAt {}

        /**
         * An entry of a map filed from the list at {@code list}, a position of the input or a list
         * a dependency answered: the list's own element, under the key {@code key} makes of it.
         * Of two elements of one key the later is the entry, so what a statement is about is the
         * last element of its key.
         *
         * @param keysMayRepeat whether two elements of the list may come to one key. Not where
         *                      the rules of the list keep its elements apart at the fields the key
         *                      reads, and then every element is an entry
         */
        record AFiledElement(DecisionSubject list, Core.Block key, boolean keysMayRepeat)
                implements ElementAt {

            public AFiledElement {
                Objects.requireNonNull(list, "an entry is an element of some list");
                Objects.requireNonNull(key, "an element is filed under what some closure makes");
            }
        }
    }

    /**
     * What a container is made of beneath the operations that kept or reordered its elements:
     * what they were handed, and what each kept them by, read where that operation was called.
     *
     * @param last what the last of them that kept some kept them by, or null where none did
     */
    private record Beneath(Denotation at, Kept last, Beneath further) {

        /** This, and what {@link #at} is made of beneath {@code further}, which is held as it is:
         *  the containers made along the way share what lies beneath them all. */
        Beneath and(Beneath further) {
            return last == null ? further : new Beneath(further.at, last, further);
        }

        /** Whether every element of what they were handed is one of the container. */
        boolean keptAll() {
            return last == null;
        }

        /** What each operation kept the elements by, the last of them first. */
        List<Kept> kept() {
            List<Kept> out = new ArrayList<>();
            for (Beneath each = this; each != null; each = each.further) {
                if (each.last != null) {
                    out.add(each.last);
                }
            }
            return Collections.unmodifiableList(out);
        }
    }

    /**
     * What an operation kept the elements of what it was handed by.
     *
     * <p>Said is a statement, and what holds of an element it kept holds of the one it was kept
     * from. The statement is read through the closure the operation was handed, whose names say
     * where each value came from, so it is a statement about the source's elements however the
     * operations between rewrote their values: a key of a map made by {@code Map.mapValues} is a
     * key of the map it was made of, and what is said of the values it holds is said through what
     * the closure made of them. A statement is never a place standing for an element, which is
     * why it may be carried beneath an operation that kept only some of an element's parts.
     *
     * <p>Unsaid is what no statement says. An element of such an operation's answer is one of
     * what it was handed, and nothing more is known of it.
     */
    private sealed interface Kept {

        /**
         * An operation that kept the elements meeting a statement, the call of it, and what an
         * element is at the level of the container its closure is handed: what stands at a
         * position, or the answer a walk gave, which a closure is handed where nothing else stands
         * for it.
         */
        record Said(NodeRead by, LawNumber.HowManyMeet<DeclaredArgument> meeting, ElementAt each,
                    Denotation handed) implements Kept {}

        /**
         * An operation that held some of the elements by where they stand, as {@code List.take}
         * does, or by what is left out, as {@code Map.remove} does.
         *
         * @param window the call of the operation, whose answer may hold nothing
         */
        record Unsaid(Denotation window) implements Kept {}
    }

    /** Where a container's elements stand, what each is there for the statement quantified over
     *  them, and what was kept of them on the way — or, where they are the pieces of a string
     *  rather than something standing at a position, which pieces, and no place they stand at.
     *  What stands there is held only for a value a dependency answered, whose type nothing else
     *  says; a position of the input has its type from the declarations, which is asked where it
     *  is wanted. Where they are the elements of the containers inside the elements of another,
     *  put end to end, {@code outer} is that one and {@code held} the one inside each. */
    private record Located(DecisionSubject outer, DecisionSubject held, Type heldType,
                           ElementAt each, Denotation handed, List<Kept> kept, Pieces pieces,
                           Emitted emitted) {

        Located(DecisionSubject held, Type heldType, ElementAt each, Denotation handed,
                List<Kept> kept, Pieces pieces) {
            this(null, held, heldType, each, handed, kept, pieces, null);
        }

        /** Which elements they are. */
        Quantity.Elements elements() {
            return outer == null ? new Quantity.Elements.OfOne(held)
                    : new Quantity.Elements.OfAllInside(outer, held);
        }
    }

    /**
     * The choice that decided an element of a container was written at all, where the container is
     * the lists a closure answered of each element of another put end to end and the closure
     * answers one element at most: an element exists where the arm that writes it is taken.
     *
     * <p>What is stated of the element is stated of it under that arm, and that the arm is taken is
     * stated beside it. Held apart from {@link Kept}, which is a law's account of what an
     * operation kept: what decided here is a choice the source wrote.
     *
     * @param choice the choice the closure's body is
     * @param arm    which of its arms writes the element
     * @param at     the reading the choice stands in
     */
    private record Emitted(Choice.Node choice, int arm, InputReads at) {}

    /** The element an arm of a choice writes, read where that arm is taken. */
    private ElementAt writtenUnder(Core element, Choice.Arm arm, InputReads at) {
        return new ElementAt.AValue(element,
                at.choosing(arm.decidedBy(), read.rules().symbols(), read.rules().newtypes()));
    }

    /** One walk a container is the answer of: the step's answer on one element of what it walks,
     *  read where the walk is, the name the step gives that element, what it walks, and whether
     *  the container holds what a closure made of every element rather than one value for each. */
    private record AStep(Denotation answer, Core.Binder element, Denotation walked,
                         boolean holdsTheAnswers) {}

    /**
     * The pieces {@code split}, a call of {@code operation} read in {@code at}, answers of the
     * string {@code parted} says it was handed: what a split at {@code separator}, one code point,
     * leaves — or, with no separator, its characters, each code point a piece.
     *
     * <p>One call in one reading, taken to the same pieces, is one set of them: the call by
     * identity, since a name stands for the very node its binding was given, the reading by what it
     * holds, and which of the pieces were taken ({@code first}). What else is held is what that
     * call and reading say.
     *
     * <p>{@code window} is which of the pieces a container holds: whether some of the first few
     * meets a statement is not whether some piece does, and the first one and the first two are
     * not the same few ({@link PieceWindow}).
     */
    private record Pieces(Core.PreservedCall split, ValueName.Stdlib operation, InputReads at,
                          BoundOperationFacts.Pieces parted, OptionalInt separator,
                          PieceWindow window) {

        @Override
        public boolean equals(Object other) {
            return other instanceof Pieces that && split == that.split && at.equals(that.at)
                    && window.equals(that.window);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * System.identityHashCode(split) + at.hashCode())
                    + window.hashCode();
        }

        /** The same pieces held through {@code through}. */
        Pieces through(PieceWindow through) {
            return new Pieces(split, operation, at, parted, separator, through);
        }

        /**
         * How many of the first pieces a container holds when only those were taken, and nought
         * where it holds them all — of a window that starts at the first.
         */
        int first() {
            return window.until().isEmpty() ? 0 : Math.toIntExact(window.until().getAsLong());
        }

        /** The index of the first piece the container holds. */
        int from() {
            return Math.toIntExact(window.from());
        }
    }

    /**
     * The pieces {@code container} is, where it is what an operation answering the pieces of a
     * string answered — with a separator written as one code point where it parts the string
     * at one — or null where it is not.
     *
     * <p>A separator that is longer, or is not written out, is a call this does not say the
     * pieces of: a longer one can stand across where a shorter one is looked for, and one that
     * is not a constant is any of them.
     */
    private Pieces piecesOf(Denotation container) {
        if (!(Core.withoutStanding(container.value()) instanceof Core.PreservedCall call)
                || !(call.declared().operation() instanceof ValueName.Stdlib operation)) {
            return null;
        }
        BoundOperationFacts.Pieces parted = DefaultBoundOperationFacts.get().piecesOf(operation);
        if (parted == null) {
            return null;
        }
        OptionalInt separatedBy = OptionalInt.empty();
        if (parted.separator().isPresent()) {
            Denotation separator = container.at().standing(
                    call.args().get(parted.separator().get().position()),
                    read.rules().symbols(), read.rules().newtypes());
            if (!(Core.withoutStanding(separator.value()) instanceof Core.Str written)
                    || written.value().codePointCount(0, written.value().length()) != 1
                    || (written.value().length() == 1
                            && Character.isSurrogate(written.value().charAt(0)))) {
                return null;
            }
            separatedBy = OptionalInt.of(written.value().codePointAt(0));
        }
        return new Pieces(call, operation, container.at(), parted, separatedBy,
                PieceWindow.ALL);
    }

    /**
     * The pieces {@code container} is, or the window of them that the operations keeping the
     * elements of a list by their index left of the pieces, in the order they were applied — or
     * null where it is neither, or a count is not a number written out and not negative.
     *
     * <p>Which operations those are, and which side of the count each keeps, is what the library
     * declares of them ({@link BoundOperationFacts#holdsTheElementsByIndex}) and not their names:
     * one that keeps the elements below the count takes, and one that keeps those at or above it
     * drops.
     *
     * <p>A window that holds no piece is a window, and is not null: a container of none still has
     * some of them false and every one of them true. The window of what is taken from a window
     * ends at the count past where that began, and what is dropped from a window begins at the
     * count past where that did, which is why the two are read from the pieces outward.
     */
    private Pieces piecesInAWindow(Denotation container) {
        Pieces whole = piecesOf(container);
        if (whole != null) {
            return whole;
        }
        if (!(Core.withoutStanding(container.value()) instanceof Core.PreservedCall call)) {
            return null;
        }
        BoundOperationFacts.KeptByIndex kept =
                DefaultBoundOperationFacts.get().holdsTheElementsByIndex(call.declared().operation());
        if (kept == null || (kept.kept() != Rel.LT && kept.kept() != Rel.GE)) {
            return null;
        }
        Denotation count = container.at().standing(call.args().get(kept.count().position()),
                read.rules().symbols(), read.rules().newtypes());
        if (!(Core.withoutStanding(count.value()) instanceof Core.Int number)
                || number.value() < 0) {
            return null;
        }
        Pieces inner = piecesInAWindow(container.at().standing(
                call.args().get(kept.list().position()), read.rules().symbols(),
                read.rules().newtypes()));
        if (inner == null) {
            return null;
        }
        // The operation keeps the elements whose index is below the count, or at or above it, as
        // it is declared to; those are what taking and dropping are. A window no int says is not
        // followed, so that every reader of one is handed ends it can state as they are.
        PieceWindow left = kept.kept() == Rel.LT ? inner.window().taking(number.value())
                : inner.window().dropping(number.value());
        return left.isSaidInInts() ? inner.through(left) : null;
    }

    /**
     * The container {@code e}, read in {@code at}, is an element of, as it stands — or null where
     * {@code e} is no element of one.
     */
    private Denotation theContainerOfTheElement(Core e, InputReads at) {
        Denotation standing = at.standing(e, read.rules().symbols(), read.rules().newtypes());
        Core container = standing.at().containerOfTheElement(standing.value());
        // An element of what a walk answered stands as the walk's answer on its element, which
        // is no element of a container, so the container is the one the element itself names.
        InputReads in = standing.at();
        if (container == null) {
            Denotation named = at.handedOver(e);
            container = named.at().containerOfTheElement(named.value());
            in = named.at();
        }
        return container == null ? null
                : in.standing(container, read.rules().symbols(), read.rules().newtypes());
    }

    /**
     * The pieces {@code e}, read in {@code at}, is one of, whichever of them an operation kept by
     * their index — or null where it is not one.
     *
     * <p>Which piece it is is not said: that the value is a piece of this string, and the string
     * is the one the split was handed, is all a reader asking where a value comes from needs. A
     * statement about the kept pieces is about their indexes and is read by {@link #pieceThatIs},
     * which stops at an operation keeping by index.
     */
    private Pieces pieceThatWasKeptByIndex(Core e, InputReads at) {
        Denotation made = theContainerOfTheElement(e, at);
        while (made != null) {
            Beneath beneath = beneath(made, false);
            if (beneath != null) {
                made = beneath.at();
                continue;
            }
            if (!(Core.withoutStanding(made.value()) instanceof Core.PreservedCall call)) {
                break;
            }
            BoundOperationFacts.KeptByIndex kept = DefaultBoundOperationFacts.get()
                    .holdsTheElementsByIndex(call.declared().operation());
            if (kept == null) {
                break;
            }
            made = made.at().standing(call.args().get(kept.list().position()),
                    read.rules().symbols(), read.rules().newtypes());
        }
        return made == null ? null : piecesOf(made);
    }

    /**
     * The pieces {@code e}, read in {@code at}, is one of — where it is a parameter a walk
     * hands each element of what an operation answering the pieces of a string was given, or
     * of what only kept some of those — or null where it is not.
     *
     * <p>Of the pieces {@code held} says a container holds, so that a window of them is one a
     * piece is of ({@link #piecesInAWindow}).
     */
    private Pieces pieceThatIs(Core e, InputReads at, Function<Denotation, Pieces> held) {
        Denotation standing = at.standing(e, read.rules().symbols(), read.rules().newtypes());
        InputReads.PickedAtAnIndex picked = standing.at().pickedAtAnIndex(standing.value());
        if (picked != null) {
            return pieceAt(picked, held);
        }
        Denotation whole = theContainerOfTheElement(e, at);
        return whole == null ? null : piecesOfTheElementsOf(whole, held);
    }

    /**
     * The pieces the element {@code picked} names is one of: the window of the one piece at its
     * index among the pieces the list holds — or null where the list is no pieces of a string.
     */
    private Pieces pieceAt(InputReads.PickedAtAnIndex picked, Function<Denotation, Pieces> held) {
        Pieces inner = held.apply(picked.list());
        if (inner == null) {
            return null;
        }
        PieceWindow window = inner.window().dropping(picked.index()).taking(1);
        return window.isSaidInInts() ? inner.through(window) : null;
    }

    /**
     * The pieces every element of {@code whole} is one of, or null where its elements are not the
     * pieces of one string.
     *
     * <p>A container of each piece wrapped in a newtype holds the pieces, as the values it holds
     * are the same exactly where the pieces are. One put together of the lists a step answered
     * holds the elements of those lists: where every list is written with the one element, that
     * element, read where the arm that writes it is taken; and where the step answers a list
     * another operation made, the elements of that list.
     */
    private Pieces piecesOfTheElementsOf(Denotation whole, Function<Denotation, Pieces> held) {
        Beneath beneath = beneath(whole, false);
        Denotation made = beneath == null ? whole : beneath.at();
        Pieces direct = held.apply(made);
        if (direct != null) {
            return direct;
        }
        ElementBindings.StepOnEachElement wrapping =
                ElementBindings.stepAnsweredOnEachElement(made.value(), blocksAt(made));
        if (wrapping != null) {
            if (!wrapsItsElement(wrapping)) {
                return null;
            }
            Denotation walked = made.at().standing(wrapping.walked(), read.rules().symbols(),
                    read.rules().newtypes());
            Beneath beneathWalked = beneath(walked, false);
            return held.apply(beneathWalked == null ? walked : beneathWalked.at());
        }
        ElementBindings.PiecesOfEachElement assembled =
                ElementBindings.piecesOfEachElement(made.value(), blocksAt(made));
        if (assembled == null || assembled.piece() != PieceOfAnElement.WHAT_THE_CLOSURE_ANSWERS) {
            return null;
        }
        ElementBindings.ElementWritten written =
                ElementBindings.theOneElementWrittenAfter(assembled.step().body());
        if (written != null) {
            InputReads inside = made.at();
            for (Choice.Decides decided : written.decided()) {
                inside = inside.choosing(decided, read.rules().symbols(), read.rules().newtypes());
            }
            Denotation element = withoutTheNewtypesItWears(new Denotation(written.element(),
                    inside));
            return pieceThatIs(element.value(), element.at(), held);
        }
        return piecesOfTheElementsOf(made.at().standing(assembled.step().body(),
                read.rules().symbols(), read.rules().newtypes()), held);
    }

    /** Whether the step of {@code walk} answers its element wrapped in a newtype's constructor
     *  and nothing else. */
    private boolean wrapsItsElement(ElementBindings.StepOnEachElement walk) {
        return walk.element() != null
                && Core.withoutStanding(walk.step().body()) instanceof Core.Construct made
                && made.type() instanceof Type.Ref ref
                && ref.name() instanceof TypeSymbol.AtModule at
                && read.rules().newtypes().of(at.key()) && made.values().size() == 1
                && Core.withoutStanding(made.values().getFirst().value())
                        instanceof Core.Read element
                && element.binding().equals(walk.element().binding());
    }

    /**
     * What {@code container} is made of, beneath every operation that only puts the elements
     * of what it was handed in another order or keeps the ones meeting a statement — or null
     * where it is not the answer of one.
     */
    private Beneath beneath(Denotation container, boolean counting) {
        return beneath(container, counting, Through.EXACTLY);
    }

    /** How much of what the operations beneath a container did to its elements is looked through,
     *  for a question that stands to be asked of some of the elements of what they were handed. */
    private enum Through {
        /** Only what leaves the elements as they are, or keeps those meeting a statement. */
        EXACTLY,
        /** And what holds some of them, by where they stand or by what is left out. */
        SOME_OF_THEM,
        /** And what holds some of a map's keys, for a question about the keys and nothing else of
         *  the map: a key an answer holds is one its map held, and a value is not. */
        SOME_OF_THEM_OR_OF_THEIR_KEYS
    }

    /**
     * {@link #beneath(Denotation, boolean)}, looking {@code through} as far as it says. An
     * element of what an operation holding some of the elements of what it was handed answered is
     * an element of what it was handed, and the other way round it is not: that no statement says
     * which is a statement kept by ({@link Kept.Unsaid}).
     */
    private Beneath beneath(Denotation container, boolean counting, Through through) {
        return beneath(container, counting, through, read).orElse(null);
    }

    private static Optional<Beneath> beneath(Denotation container, boolean counting,
                                             Through through, InputReading read) {
        return read.settled(WhatIsBeneath.ASKED, new WhatIsBeneath(
                new NodeRead(container.value(), container.at()), counting, through));
    }

    /**
     * What a container is made of beneath the operations on it: what the last of them was handed,
     * and what that is made of in its turn, so each operation is looked through once however many
     * of the containers made along the way are asked about.
     */
    private record WhatIsBeneath(NodeRead at, boolean counting, Through through) {

        static final ReadingQuestion<WhatIsBeneath, Optional<Beneath>> ASKED =
                new ReadingQuestion<>(WhatIsBeneath::workedOut);

        private Optional<Beneath> workedOut(InputReading.Answering by) {
            Beneath last = beneathTheLast(new Denotation(at.node(), at.reads()), counting, through,
                    by.read());
            return last == null ? Optional.empty()
                    : Optional.of(beneath(last.at(), counting, through, by.read())
                            .map(last::and).orElse(last));
        }
    }

    /** What the last operation {@code container} is the answer of was handed, and what that
     *  operation kept of it — or null where it is the answer of none looked {@code through}. */
    private static Beneath beneathTheLast(Denotation container, boolean counting, Through through,
                                          InputReading read) {
        if (!(Core.withoutStanding(container.value()) instanceof Core.PreservedCall call)) {
            return null;
        }
        ValueName operation = call.declared().operation();
        BuiltFrom<DeclaredArgument> built =
                DefaultBoundOperationFacts.get().buildsItsResultFrom(operation);
        DeclaredArgument from = built == null ? null : built.permutesTheElementsOf();
        DeclaredArgument holds = built == null ? null : built.holdsTheElementsOf();
        Kept kept = (from == null && holds != null) ? keptByALaw(container) : null;
        if (kept != null) {
            from = holds;
        } else if (through != Through.EXACTLY && from == null) {
            from = holds != null ? holds
                    : through == Through.SOME_OF_THEM_OR_OF_THEIR_KEYS
                            ? DefaultBoundOperationFacts.get().keepsTheKeysOf(operation)
                            : null;
            kept = from == null ? null : new Kept.Unsaid(container);
        }
        // Whether some element meets a statement is the same of a container holding the
        // same values, however many times it holds each.
        if (from == null && !counting
                && DefaultBoundOperationFacts.get().holdsTheImageOfEveryElement(operation)
                instanceof ElementLineage.SameAs<DeclaredArgument> same) {
            from = same.source().argument();
        }
        return from == null ? null : new Beneath(container.at().standing(
                call.args().get(from.position()), read.rules().symbols(), read.rules().newtypes()),
                kept, null);
    }

    /**
     * What the call {@code at} stands for keeps the elements of a list by, as the law of its size
     * reads it — or null where it is no operation answering exactly the elements of a list that
     * meet a statement.
     */
    private static Kept.Said keptByALaw(Denotation at) {
        if (!(Core.withoutStanding(at.value()) instanceof Core.PreservedCall call)) {
            return null;
        }
        ValueName operation = call.declared().operation();
        BuiltFrom<DeclaredArgument> built =
                DefaultBoundOperationFacts.get().buildsItsResultFrom(operation);
        DeclaredArgument holds = built == null ? null : built.holdsTheElementsOf();
        LawNumber.HowManyMeet<DeclaredArgument> keeping =
                holds == null ? null : keepsWhatMeets(operation, holds);
        return keeping == null ? null : new Kept.Said(
                new NodeRead(at.value(), at.at()), keeping, null, null);
    }

    /**
     * The statement {@code operation}'s answer holds exactly the elements of {@code from}
     * meeting, as its size says: as many as meet it, and the elements its own — or null where
     * its size is any other number.
     */
    private static LawNumber.HowManyMeet<DeclaredArgument> keepsWhatMeets(
            ValueName operation, DeclaredArgument from) {
        return (theOneNumberSizing(operation)
                instanceof LawNumber.HowManyMeet<DeclaredArgument> meet
                && meet.container().equals(from)) ? meet : null;
    }

    /** The one number of its arguments the answer of {@code operation} holds as many as, or null
     *  where its size is no such number. */
    private static LawNumber<DeclaredArgument> theOneNumberSizing(ValueName operation) {
        if (!(DefaultBoundOperationFacts.get().settled(operation, OperationLaw.Observed.SIZE)
                instanceof BoundOperationFacts.Settled.ByALaw(
                        OperationLaw.Size<DeclaredArgument> law, var _))) {
            return null;
        }
        LinearForm<LawNumber<DeclaredArgument>> size = law.unconditional();
        if (size == null || size.constant().signum() != 0 || size.coefs().size() != 1) {
            return null;
        }
        Map.Entry<LawNumber<DeclaredArgument>, ExactRatio> only =
                size.coefs().entrySet().iterator().next();
        return ExactRatio.ONE.equals(only.getValue()) ? only.getKey() : null;
    }

    /**
     * That the value is one of {@code pieces}, where {@code read} says no more than that the piece
     * {@code within} statements in is the same value as it — or null where it says anything else.
     *
     * <p>Only that the piece is the value: the piece being another value is which piece it is, and
     * not what is said of them all. And only of pieces that are never none, since the value is
     * then one of them or not whatever the string holds; of the characters of a string that may
     * be empty it is none of them for every value, which divides the string.
     */
    private Quantity.IsAmongThePieces valueBeingOneOfThePieces(Proposition read,
                                                               PieceWitness within,
                                                               Pieces pieces) {
        if (!(read instanceof Proposition.Compared(
                Relation.Affine(LinearForm<Quantity> form, Rel rel), boolean holds, var _,
                var _))
                || rel != Rel.EQ || !holds || form.constant().signum() != 0
                || form.coefs().size() != 2 || !hasAPieceWhateverTheStringHolds(pieces)) {
            return null;
        }
        Quantity.APieceOf piece = null;
        Quantity value = null;
        for (Quantity each : form.coefs().keySet()) {
            if (each instanceof Quantity.APieceOf bound && bound.within().equals(within)
                    && piece == null) {
                piece = bound;
            } else {
                value = each;
            }
        }
        // The piece against the value: weighed the opposite ways, and by the same.
        if (piece == null || value == null
                || !form.coefs().get(piece).negated().equals(form.coefs().get(value))
                || !(value instanceof DecisionAtom.OfTheInput
                        || value instanceof Quantity.WhatAnOperationAnswers)) {
            return null;
        }
        return new Quantity.IsAmongThePieces(value, piece.operation(), piece.separator(),
                piece.string(), piece.from(), piece.among());
    }

    /**
     * An element that is one of the pieces, and the optional values of it that its being so says
     * present.
     */
    private record AnElementAmongThePieces(Quantity.IsAmongThePieces among,
                                           List<DecisionSubject> present) {}

    /**
     * That an element is one of {@code pieces}, where {@code read} says no more of it than that,
     * and that the optional value whose content it is is present — or null where it says anything
     * else.
     *
     * <p>A content is a value only where its optional holds one, so an element whose content is a
     * piece has one present, and saying both is saying the first. Only a value at a position the
     * present subject holds, and only of the input: what is said present of another is a
     * statement of its own.
     */
    private AnElementAmongThePieces elementBeingOneOfThePieces(Proposition read,
                                                               PieceWitness within,
                                                               Pieces pieces) {
        Quantity.IsAmongThePieces alone = valueBeingOneOfThePieces(read, within, pieces);
        if (alone != null) {
            return new AnElementAmongThePieces(alone, List.of());
        }
        if (!(read instanceof Proposition.All(List<Proposition> parts, var _, var _))) {
            return null;
        }
        Quantity.IsAmongThePieces among = null;
        List<DecisionSubject> present = new ArrayList<>();
        for (Proposition part : parts) {
            if (part instanceof Proposition.Present(DecisionSubject of, boolean holds, var _)
                    && holds) {
                present.add(of);
            } else if (among == null && valueBeingOneOfThePieces(part, within, pieces)
                    instanceof Quantity.IsAmongThePieces found) {
                among = found;
            } else {
                return null;
            }
        }
        if (among == null || present.isEmpty()
                || !(among.value() instanceof DecisionAtom.OfTheInput(
                        NumericTerm.ValueOf value, var _))) {
            return null;
        }
        for (DecisionSubject each : present) {
            if (!(each instanceof DecisionSubject.AnInput(TermPath optional, var _))
                    || !value.subjectPath().isAtOrUnder(optional)) {
                return null;
            }
        }
        return new AnElementAmongThePieces(among, present);
    }

    /** Whether what {@code pieces} are of has a piece however the string stands, as the library
     *  states and proves of the operation that parts it. */
    private static boolean hasAPieceWhateverTheStringHolds(Pieces pieces) {
        return DefaultBoundOperationFacts.get()
                .settled(pieces.operation(), OperationLaw.Observed.EMPTINESS)
                instanceof BoundOperationFacts.Settled.ByALaw(
                        OperationLaw<DeclaredArgument> law, var _)
                && law instanceof OperationLaw.Observation<DeclaredArgument>(
                        var _, LawProposition<DeclaredArgument> equivalentTo)
                && equivalentTo instanceof LawProposition.Always<DeclaredArgument>(
                        boolean holds) && holds;
    }

    /**
     * Where the quantifier {@code call} is stands: the call as the source wrote it, in the copy of
     * the body that holds it. Two statements about some piece are about the same piece only where
     * they are read at the same site, whatever string they are over. Null where the call is
     * none the source wrote: a piece it is about cannot be told from another's, so it is not read.
     */
    private static PieceWitness.Site siteOf(Core call) {
        ConstructOccurrence occurrence = switch (Core.withoutStanding(call)) {
            case Core.PreservedCall preserved -> preserved.occurrence();
            case Core.Call plain -> plain.occurrence();
            default -> null;
        };
        return PieceWitness.Site.quantifiedAt(occurrence);
    }

    /**
     * The piece of a statement about some piece that {@code subject}, read in {@code at}, is the
     * parameter of, where no statement about some piece is being read: the closure parameter that
     * stands for the piece is the one thing every statement about that piece names, so two
     * statements about two parameters are about two pieces. Null where {@code subject} is no
     * parameter: a piece it stands for cannot be told from another's, so it is not read.
     */
    private PieceWitness witnessOfTheParameter(Core subject, InputReads at) {
        Core stood = withoutTheNewtypesItWears(new Denotation(subject, at)).value();
        return Core.withoutStanding(stood) instanceof Core.Read named && named.binding() != null
                ? new PieceWitness(parting.size(), new PieceWitness.Site.Parameter(named.binding()))
                : null;
    }

    /**
     * The index of {@code piece} among the pieces a statement being read is about, or null where it
     * is none of them.
     *
     * <p>The same pieces are the same call parting the same window of a string standing at the
     * same position, whatever else the reading holds: an arm of an attempt to build a value
     * binds a name, and the pieces read inside it are no others than the ones read outside.
     */
    private PieceWitness partingOf(Pieces piece) {
        PieceWitness within = parting.get(piece);
        if (within != null) {
            return within;
        }
        for (Map.Entry<Pieces, PieceWitness> each : parting.entrySet()) {
            if (sameStringParted(each.getKey(), piece)) {
                return each.getValue();
            }
        }
        return null;
    }

    /**
     * The string {@code piece} is a piece of, as the pieces were taken: the position it stands at,
     * or the one it is made of by case conversions, and what they make of it — or none where it is
     * made of anything else.
     */
    private Optional<PartedString> partedStringOf(Pieces piece) {
        Core string = piece.split().args().get(piece.parted().string().position());
        Quantity quantity = valueOfTheInput(string, piece.at());
        ConvertedText text = quantity == null ? null : ConvertedText.of(quantity);
        return text == null || piece.separator().isEmpty() ? Optional.empty()
                : Optional.of(new PartedString(
                        text.place().subjectPath(), text.through(), piece.separator().getAsInt(),
                        piece.window().from(), piece.window().until()));
    }

    private boolean sameStringParted(Pieces one, Pieces other) {
        if (one.split() != other.split() || !one.window().equals(other.window())) {
            return false;
        }
        Core string = one.split().args().get(one.parted().string().position());
        ConvertedText inOne = convertedTextOf(string, one.at());
        return inOne != null && inOne.equals(convertedTextOf(string, other.at()));
    }

    /** The text {@code string} is where {@code at} reads it: the position it is made of, and what
     *  the case conversions done to it make of it — or null where it is made of anything else. */
    private ConvertedText convertedTextOf(Core string, InputReads at) {
        Quantity quantity = valueOfTheInput(string, at);
        return quantity == null ? null : ConvertedText.of(quantity);
    }

    /**
     * The piece {@code side} is, where it is one of the pieces of a string of the input — or null
     * where it is not.
     *
     * <p>One of the pieces a statement being read is about ({@link #parting}), or, where the
     * comparison is read on its own, the piece a statement about some piece would be about at the
     * depth this is read at: either way the one the same statement names.
     */

    private Quantity.APieceOf aPiece(Denotation side) {
        Denotation unwrapped = withoutTheNewtypesItWears(side);
        Pieces piece = pieceThatIs(unwrapped.value(), unwrapped.at(), this::piecesInAWindow);
        // A window of none holds no piece for a value to be, and is no number this says.
        if (piece == null || piece.window().isEmpty()) {
            return null;
        }
        PieceWitness taken = partingOf(piece);
        PieceWitness within = taken != null ? taken
                : witnessOfTheParameter(unwrapped.value(), unwrapped.at());

        Quantity string = valueOfTheInput(
                piece.split().args().get(piece.parted().string().position()), piece.at());
        return string == null || within == null ? null
                : new Quantity.APieceOf(piece.operation(), piece.separator(), string, within,
                        piece.from(), piece.first());
    }

    /** The piece {@code side} is: one of the pieces a statement is about, or the one at an index. */
    private Quantity aPieceOrTheOneAtAnIndex(Denotation side) {
        Quantity.APieceOf some = aPiece(side);
        return some != null ? some : thePieceAt(side);
    }

    /**
     * {@code side} as it stands, with the newtypes it wears taken off: a name wearing a string is
     * the string, and where the construction is attempted the value is the one handed it, which
     * is the case a comparison is reached in.
     */
    private Denotation withoutTheNewtypesItWears(Denotation side) {
        Denotation stands = side.at().standing(side.value(), read.rules().symbols(),
                read.rules().newtypes());
        while (Core.withoutStanding(stands.value()) instanceof Core.Construct made
                && made.values().size() == 1
                && made.typeName() instanceof TypeSymbol.AtModule named
                && read.rules().newtypes().of(named.key())) {
            stands = stands.at().standing(made.values().getFirst().value(),
                    read.rules().symbols(), read.rules().newtypes());
        }
        return stands;
    }

    /**
     * What {@code name} is read off a container's elements as — what a walk hands its step, or the
     * element an index written down picks — or empty where it is neither.
     */
    private Optional<Quantity.ReadOffABinding> readOffAContainer(Core.Read name,
                                                                 List<TermPath.Step> steps,
                                                                 InputReads at) {
        Optional<Quantity.ReadOffABinding> handed = steps.isEmpty()
                ? handedToTheStep(name, at).map(each -> (Quantity.ReadOffABinding) each)
                : Optional.empty();
        return handed.isPresent() ? handed : pickedAtAnIndex(name, steps, at);
    }

    /**
     * The element {@code name} is, where one operation hands it to its step from a list an
     * operation made of every whole number between two whose ends are forms of the input's numbers
     * — or empty where it is not.
     *
     * <p>Which list is the library's to say ({@link BoundOperationFacts#holdsEachWholeNumberInTurn}),
     * and the ends are the arguments it names, read where the call stands. Whether a run gets to
     * the element is the walk's to say, and nothing here asks it.
     */
    private Optional<Quantity.ReadOffABinding> wholeNumberInTurn(Core.Read name, InputReads at) {
        ClosureUses uses = at.usesOfTheClosureTaking(name.binding());
        if (uses == null || uses.theOnlyApplication().isEmpty()) {
            return Optional.empty();
        }
        ClosureUses.Application applied = uses.theOnlyApplication().get();
        if (!applied.held().contains(name.binding())) {
            return Optional.empty();
        }
        Denotation container = at.standing(applied.container(), read.rules().symbols(),
                read.rules().newtypes());
        if (!(Core.withoutStanding(container.value()) instanceof Core.PreservedCall call)
                || !(call.declared().operation() instanceof ValueName.Stdlib operation)) {
            return Optional.empty();
        }
        BoundOperationFacts.Between between =
                DefaultBoundOperationFacts.get().holdsEachWholeNumberInTurn(operation);
        if (between == null) {
            return Optional.empty();
        }
        // The two ends are subtracted where the element's numbers are read, so they are held to the
        // elements together, apart from the comparison's own.
        ElementsMet ends = new ElementsMet();
        LinearForm<NumericTerm> from = AffineReading.formOf(
                call.args().get(between.from().position()), container.at(), read, ends,
                sharedFactorNames);
        LinearForm<NumericTerm> to = AffineReading.formOf(
                call.args().get(between.to().position()), container.at(), read, ends,
                sharedFactorNames);
        return from == null || to == null ? Optional.empty()
                : Optional.of(new Quantity.AWholeNumberInTurn(from, to));
    }

    /**
     * The element {@code name} is, where it is the one an index written down picks of a list of
     * the input that no other container holds, read through the fields {@code steps} go into —
     * or empty where it is not, or a step goes anywhere but into a field.
     *
     * <p>Which element, and not only where the elements stand: a number read at the place of the
     * elements is read of whichever a row puts there, and a comparison made of the one at an index
     * is not about any of the others ({@link Quantity.PickedAtAnIndex}).
     */
    private Optional<Quantity.ReadOffABinding> pickedAtAnIndex(Core.Read name,
                                                               List<TermPath.Step> steps,
                                                               InputReads at) {
        InputReads.PickedAtAnIndex picked = at.pickedAtAnIndex(name);
        if (picked == null || !(picked.list().at().pathOf(picked.list().value(),
                read.rules().newtypes()) instanceof ValuesAt.At(var list))
                || list.insideAContainer()) {
            return Optional.empty();
        }
        List<String> fields = new ArrayList<>();
        for (TermPath.Step step : steps) {
            if (!(step instanceof TermPath.Step.Field field)) {
                return Optional.empty();
            }
            fields.add(field.name());
        }
        Sized size = sizeOf(picked.list().value(), picked.list().at());
        if (!(size instanceof Sized.AsAForm(LinearForm<Quantity> form))
                || !(soleQuantity(form) instanceof DecisionAtom.OfTheInput(
                        NumericTerm.FromOnePosition count, var _))
                || !Quantity.PositionInTheWalk.counts(count, list)) {
            return Optional.empty();
        }
        return Optional.of(new Quantity.PickedAtAnIndex(list, picked.index(),
                list.element().then(fields), count));
    }

    /**
     * The piece {@code side} is, where it is the element a list lookup at an index written down
     * picks of the pieces of a string of the input — or null where it is not.
     *
     * <p>The arm that opens the lookup binds the element, which InputReads records as picked at the
     * index of the list; the list is the pieces when it is what a split at one code point answered.
     * It is one piece, the one at that index, whichever statement it is read inside.
     */
    private Quantity.ThePieceAt thePieceAt(Denotation side) {
        Denotation stands = withoutTheNewtypesItWears(side);
        InputReads.PickedAtAnIndex picked = stands.at().pickedAtAnIndex(stands.value());
        if (picked == null || picked.index() > Integer.MAX_VALUE) {
            return null;
        }
        Pieces pieces = piecesOf(picked.list().at().standing(picked.list().value(),
                read.rules().symbols(), read.rules().newtypes()));
        if (pieces == null || pieces.separator().isEmpty()) {
            return null;
        }
        Quantity string = valueOfTheInput(
                pieces.split().args().get(pieces.parted().string().position()), pieces.at());
        return !(string instanceof DecisionAtom.OfTheInput)
                && !(string instanceof Quantity.WhatAnOperationAnswers) ? null
                : new Quantity.ThePieceAt(pieces.operation(), pieces.separator().getAsInt(),
                        string, (int) picked.index());
    }

    /** A statement read of each value a container written out holds, or why it was not. */
    private sealed interface WrittenOutRead {

        record Each(List<Derivation> each) implements WrittenOutRead {}

        record Stops(WhyUnread why) implements WrittenOutRead {}
    }

    /**
     * How many {@code value} holds, with each count of kept elements it comes to told to
     * {@link #countsMet}. A count that has ways of keeping to be read in is the size of the
     * container whose elements truths keep, so this is where each is met, whichever reading
     * asked. A count a law weighs of a statement about the elements, not as the size of anything,
     * has no container of kept elements, and is read as which of its statements hold.
     */
    private Sized sizeOf(Core value, InputReads at) {
        Sized sized = howManyItHolds(value, at);
        if (countsMet.get() != null && sized instanceof Sized.AsAForm(LinearForm<Quantity> form)) {
            for (Quantity atom : form.coefs().keySet()) {
                if (atom instanceof Quantity.HowManyHold count) {
                    countsMet.get().add(count, new Denotation(value, at));
                }
            }
        }
        return sized;
    }

    private Sized howManyItHolds(Core value, InputReads at) {
        // What a walk has carried so far, where its step is being read for how many it adds.
        if (Core.withoutStanding(value) instanceof Core.Read soFar
                && sizedSoFar.get(soFar.binding()) instanceof LinearForm<Quantity> carried) {
            return new Sized.AsAForm(carried);
        }
        // Where it stands once the names and the arms taken are followed.
        Denotation made = at.standing(value, read.rules().symbols(), read.rules().newtypes());
        if (made.at().pathOf(made.value(), read.rules().newtypes())
                instanceof ValuesAt.At(TermPath held)) {
            NumericTerm.TakenOf size = sizeAt(held);
            return size == null ? new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize())
                    : new Sized.AsAForm(LinearForm.atom(new DecisionAtom.OfTheInput(size)));
        }
        // What a dependency answered holds as many as the library counts of it.
        DecisionSubject.AnAnswer answered = answerAt(made.value(), made.at());
        if (answered != null) {
            DecisionAtom size = sizeOfSubject(answered, made.value().type());
            return size == null ? new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize())
                    : new Sized.AsAForm(LinearForm.atom(size));
        }
        // A container written out holds as many as were written, which the discharge of a rule
        // counts the same way.
        OptionalLong written = WrittenOutElements.sizeOf(made, read.rules().symbols(),
                read.rules().newtypes());
        if (written.isPresent()) {
            return new Sized.AsAForm(LinearForm.constant(ExactRatio.of(written.getAsLong())));
        }
        // How many of the container are kept in the way of keeping being read, or it holds in the
        // case of its size being read.
        LinearForm<Quantity> kept = aggregateInACase(Core.withoutStanding(made.value()),
                made.at());
        if (kept != null) {
            return new Sized.AsAForm(kept);
        }
        Sized searched = sizeOfARecursion(Core.withoutStanding(made.value()), made.at());
        if (searched != null) {
            return searched;
        }
        Sized walked = sizeOfAWalk(Core.withoutStanding(made.value()), made.at());
        if (walked != null) {
            return walked;
        }
        Sized byItsArms = sizedByTheArmsOfAnElement(Core.withoutStanding(made.value()),
                made.at());
        if (byItsArms != null) {
            return byItsArms;
        }
        if (!(AnOperationApplied.of(Core.withoutStanding(made.value()))
                instanceof AnOperationApplied applied
                && applied.operation() instanceof ValueName.Stdlib operation)) {
            return new Sized.NotSized(
                    new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
        }
        Core e = Core.withoutStanding(made.value());
        // The pieces of a string parted at one code point: the operation has no number for how
        // many, and this call's separator gives one.
        ALawRead call = new ALawRead(applied, e, made.at());
        if (piecesOf(made) instanceof Pieces pieces && pieces.separator().isPresent()) {
            return call.number(pieces.parted().howManyPartedAt(pieces.separator().getAsInt()));
        }
        return switch (DefaultBoundOperationFacts.get().settled(operation,
                OperationLaw.Observed.SIZE)) {
            case null -> {
                ValueName.Stdlib measure = NumericMeasures.takenOf(value.type(),
                        read.rules().inners());
                yield new Sized.NotSized(measure == null
                        ? new WhyUnread.NoMeasureOfItsSize()
                        : new WhyUnread.ANumberOfWhatAnOperationAnswers(measure, operation));
            }
            case BoundOperationFacts.Settled.Unsaid(Unsayable why) -> new Sized.NotSized(
                    new WhyUnread.NoWordsFor(operation, OperationLaw.Observed.SIZE, why));
            case BoundOperationFacts.Settled.Open _ -> new Sized.NotSized(
                    new WhyUnread.NotProvedOfItsBody(operation, OperationLaw.Observed.SIZE));
            case BoundOperationFacts.Settled.ByALaw(
                    OperationLaw.Size<DeclaredArgument> law, var _) -> {
                LinearForm<LawNumber<DeclaredArgument>> equalTo = law.unconditional();
                // Which number it is turns on how the arguments stand: a comparison over it is
                // read in each of its cases ({@link #inEachCaseOf}), and anywhere else it is no
                // one number, and stands at no position either.
                yield equalTo == null ? new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT))
                        : call.number(equalTo);
            }
            case BoundOperationFacts.Settled.ByALaw(
                    OperationLaw.Observation<DeclaredArgument> _, var _) ->
                    throw new IllegalStateException(operation + " settles how many it holds with"
                            + " a side of its answer");
        };
    }

    /**
     * How many {@code e} holds, where it is chosen by the arms of a {@code match} or an {@code if}
     * on the element of a container being added up over: how many each arm holds, where it is a
     * number every element settles alike, times whether the arm is taken — or null where {@code e}
     * is no such choice, or no element is being added up over.
     *
     * <p>Whether an arm is taken is a statement about the element, one for each arm, and how many
     * of them hold is the number read of each element ({@link Quantity.HowManyHold}); added up
     * over the elements, each is how many of them meet it ({@link #addedUpOver}). An arm holding a
     * number of its own beside its arm being taken is a product, which no form holds.
     *
     * <p>Arms holding one number are taken together, as the statement that one of them is
     * ({@link Derivation.OneOfItsArms}): an element takes one arm of a choice and no other, so how
     * many take one of them is how many take each, added up. Two arms answering a value each are
     * then the elements answering one, which is what keeps those elements.
     */
    private Sized sizedByTheArmsOfAnElement(Core e, InputReads at) {
        return byTheArmsOfAnElement(e, at, this::sizeOf);
    }

    /**
     * The number {@code e} is, where it is chosen by the arms of a {@code match} or an {@code if}
     * on the element of a container being added up over and {@code ofAnArm} reads each arm as a
     * number every element settles alike: that number times whether the arm is taken — or null
     * where {@code e} is no such choice, or no element is being added up over. What a number is
     * here is {@code ofAnArm}'s: how many an arm holds ({@link #sizedByTheArmsOfAnElement}), or
     * what a step adds to what it carried ({@link #accumulated}).
     */
    private Sized byTheArmsOfAnElement(Core e, InputReads at,
                                       BiFunction<Core, InputReads, Sized> ofAnArm) {
        Core chosen = Core.withoutStanding(e);
        if (quantifying.isEmpty() || !(chosen instanceof Core.Match || chosen instanceof Core.If
                || chosen instanceof Core.IfConstructed)) {
            return null;
        }
        Choice choice = Choice.of(chosen);
        List<Derivation> taken = entering(chosen, at);
        List<LinearForm<Quantity>> parts = new ArrayList<>();
        Map<ExactRatio, List<Derivation>> byWhatTheyHold = new LinkedHashMap<>();
        for (int i = 0; i < choice.arms().size(); i++) {
            Choice.Arm arm = choice.arms().get(i);
            InputReads inside = at.choosing(arm.decidedBy(), read.rules().symbols(),
                    read.rules().newtypes());
            Sized holds = ofAnArm.apply(arm.answers(), inside);
            if (!(holds instanceof Sized.AsAForm(LinearForm<Quantity> form))) {
                return holds;
            }
            if (!form.coefs().isEmpty()) {
                return new Sized.NotSized(new WhyUnread.NotArithmetic());
            }
            if (form.constant().signum() == 0) {
                continue;
            }
            Proposition stated = tried(taken.get(i));
            WhyUnread stopped = Proposition.firstStopIn(stated);
            if (stopped != null) {
                return new Sized.NotSized(stopped);
            }
            if (stated instanceof Proposition.Always(boolean holdsAlways)) {
                if (holdsAlways) {
                    parts.add(form);
                }
            } else if (Proposition.mayAnswerNothing(stated)
                    || quantifying.stream().noneMatch(stated::mayTurnOnAnElementOf)) {
                return new Sized.NotSized(new WhyUnread.NotArithmetic());
            } else {
                byWhatTheyHold.computeIfAbsent(form.constant(), _ -> new ArrayList<>())
                        .add(taken.get(i));
            }
        }
        for (Map.Entry<ExactRatio, List<Derivation>> each : byWhatTheyHold.entrySet()) {
            List<Derivation> arms = each.getValue();
            Derivation oneOf = arms.size() == 1 ? arms.getFirst()
                    : new Derivation.OneOfItsArms(arms.stream()
                            .map(arm -> new Derivation.MatchArms.Arm(arm,
                                    new Derivation.WrittenOut(true), false))
                            .toList());
            Proposition stated = tried(oneOf);
            WhyUnread stopped = Proposition.firstStopIn(stated);
            if (stopped != null) {
                return new Sized.NotSized(stopped);
            }
            Quantity.HowManyHold arrives = new Quantity.HowManyHold(List.of(stated));
            armsTaken.keepFirst(arrives, new ArmTaken(oneOf, freeInTheScope.get()));
            parts.add(new LinearForm<>(ExactRatio.ZERO, Map.of(arrives, each.getKey())));
        }
        LinearForm<Quantity> out = LinearForm.constant(ExactRatio.ZERO);
        for (LinearForm<Quantity> part : parts) {
            switch (out.plus(part)) {
                case ExactAnswer.Held<LinearForm<Quantity>>(var sum) -> out = sum;
                case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> {
                    return new Sized.NotSized(new WhyUnread.ANumberNotHeld(why));
                }
            }
        }
        return new Sized.AsAForm(out);
    }

    /** That an element of {@code held} takes the arm whose being taken is {@code arrives}, or null
     *  where it is no such arm. The arm is of the element of the walk that took it, handed what
     *  its step was. */
    private Derivation armTakenBy(DecisionSubject held, Quantity arrives) {
        return (arrives instanceof Quantity.HowManyHold
                && armsTaken.get(arrives) instanceof ArmTaken(Derivation arm, ElementsNamed given))
                ? new Derivation.OfItsOwnElement(held, given, arm) : null;
    }

    /** That {@code form}, a number of an element of {@code held}, is one — or null where it may be
     *  any number but one or none. */
    private Derivation isOne(DecisionSubject held, LinearForm<Quantity> form) {
        if (form.coefs().isEmpty()) {
            boolean one = ExactRatio.ONE.equals(form.constant());
            return (one || form.constant().signum() == 0) ? new Derivation.WrittenOut(one) : null;
        }
        Quantity only = soleQuantity(form);
        return only == null ? null : armTakenBy(held, only);
    }

    /**
     * How many of the elements of {@code held} take the arm whose being taken by one of them is
     * {@code arrives} ({@link #sizedByTheArmsOfAnElement}), told to the comparison being read as
     * any count of them is — or null where it is no such arm, or no comparison keeps its counts.
     */
    private Quantity armTakenOver(DecisionSubject.AnInput held, Quantity arrives) {
        Derivation taken = counting.get() == null ? null : armTakenBy(held, arrives);
        return taken == null ? null : howMany(new Quantity.Elements.OfOne(held), Optional.empty(),
                Proposition.whereItHolds(tried(taken)), taken);
    }

    /**
     * How many what a walk from a seed ends with holds ({@link SeededWalk}), where its step adds as
     * many to what it carried as some number of the element says: how many the seed holds and that
     * number added up over the elements — or null where {@code e} is no such walk, or the elements
     * it walks stand at no position.
     *
     * <p>By induction over the walk, which hands every element to the step once. The step is read
     * once with what it carried holding a number standing for any ({@link Quantity.HowManyCarried}),
     * and has to come to that number, once, and a form of the element that does not read it: then
     * it is so for every size there is, whatever arithmetic the laws of what it calls do. What it
     * adds of the element is added up as an operation's law sums over the elements
     * ({@link #addedUpOver}).
     *
     * <p>A part of what a walk carries that is a walk of its own ({@link #aPartOfAWalk}) is read
     * as that walk, so a list a fold carries beside a count holds what the same fold carrying the
     * list alone does.
     */
    private Sized sizeOfAWalk(Core e, InputReads reads) {
        WalkOfAPart part = aPartOfAWalk(e, reads);
        if (part != null) {
            return sizeOfAWalk(part.walk(), part.at(), null);
        }
        SeededWalk walk = SeededWalk.of(e, blocksAt(new Denotation(e, reads)));
        return walk == null ? null : sizeOfAWalk(walk, reads, new Denotation(e, reads));
    }

    /**
     * The same of {@code walk}, standing at {@code reads}.
     *
     * @param whole the call that is the walk, which a fold filing under a key is read off; null
     *              where the walk is of a part of what another carries, which files nothing
     */
    private Sized sizeOfAWalk(SeededWalk walk, InputReads reads, Denotation whole) {
        if (!(sizeOf(walk.seed(), reads) instanceof Sized.AsAForm(
                        LinearForm<Quantity> seed))) {
            return null;
        }
        // A step adding to what it carried each value it is handed that it does not hold yet adds
        // no number of its own; how many the walk ends with is how many different values it was
        // handed. Which a step is, is what the laws of how many its operation answers and of what
        // its answer holds say.
        Denotation step = reads.standing(walk.step().body(), read.rules().symbols(),
                read.rules().newtypes());
        if (AnOperationApplied.of(Core.withoutStanding(step.value()))
                instanceof AnOperationApplied applied
                && DefaultBoundOperationFacts.get().addsWhatItDoesNotHold(applied.operation())
                        instanceof AddsWhatItDoesNotHold adds) {
            return seed.equals(LinearForm.constant(ExactRatio.ZERO))
                    ? differentOverAWalk(walk, reads, step, applied, adds) : null;
        }
        // A fold filing each element under the key its case chooses, from nothing held, ends with
        // one entry for each different key it was handed.
        if (whole != null && seed.equals(LinearForm.constant(ExactRatio.ZERO))
                && keyChosenByCase(whole) instanceof ChosenKey chosen) {
            return differentAmong(new Quantity.Elements.OfOne(
                    new DecisionSubject.AnInput(chosen.container())), chosen.value(),
                    chosen.keptBy());
        }
        return accumulated(walk, reads, Accumulating.SIZE);
    }

    /** What a walk's reading of what it carries reads it as: how many it holds, or the number
     *  it is. */
    private enum Accumulating { SIZE, NUMBER }

    /** {@code e} read as {@code how} says, at {@code at}. */
    private Sized readAs(Accumulating how, Core e, InputReads at) {
        return switch (how) {
            case SIZE -> sizeOf(e, at);
            case NUMBER -> AffineForms.outcome(e, at, quantities())
                    instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form)
                    ? new Sized.AsAForm(form) : new Sized.NotSized(new WhyUnread.NotArithmetic());
        };
    }

    /** Where what a walk carried so far is told to the reading {@code how} names. */
    private Bindings<BindingId, LinearForm<Quantity>> carriedUnder(Accumulating how) {
        return switch (how) {
            case SIZE -> sizedSoFar;
            case NUMBER -> carriedSoFar;
        };
    }

    /**
     * What a walk from a seed over a container of the input ends with, read as {@code how} says,
     * where its step adds to what it carried, read the same way, what the element alone decides:
     * the seed, and what each element adds added up over them ({@link #addedUpOver}) — or null
     * where it is no such walk.
     *
     * <p>By induction over the walk, which hands every element to the step once. The step is read
     * once with what it carried standing for any number ({@link Quantity.HowManyCarried}), and has
     * to come to that number once and a number beside it that does not read it. A step that is a
     * {@code match} or an {@code if} on the element is read arm by arm
     * ({@link #byTheArmsOfAnElement}): what decides the arm may not read what it carried, so which
     * arm an element takes is a statement about the element alone, and an arm adding the same to
     * every element adds it as many times as elements take it. {@code if x == 0 then n + 1 else n}
     * is how many elements are nought, and {@code if x == 0 then acc ++ [x] else acc} holds as
     * many. An arm that starts over, {@code else 0}, keeps nothing it carried, and the walk is
     * none of these.
     */
    private Sized accumulated(SeededWalk walk, InputReads at, Accumulating how) {
        BindingId accumulator = walk.accumulator().binding();
        if (!(readAs(how, walk.seed(), at) instanceof Sized.AsAForm(LinearForm<Quantity> seed))) {
            return null;
        }
        Quantity.HowManyCarried soFar = new Quantity.HowManyCarried(ACarriedValue.made());
        return tentatively(soFar, () -> {
            try (Restore _ = carriedUnder(how).binding(accumulator, LinearForm.atom(soFar))) {
                Sized total = eachAddedUpOver(walk.container(), walk.step(), at, accumulator,
                        (arm, inside) -> addedBeside(how, arm, inside, soFar));
                if (!(total instanceof Sized.AsAForm(LinearForm<Quantity> over))) {
                    return total;
                }
                LinearForm<Quantity> all = seed.plus(over).orNull();
                return all == null ? new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize())
                        : new Sized.AsAForm(all);
            }
        });
    }

    /**
     * What {@code step} answers of each element of {@code container}, a container of the input,
     * as {@code each} reads it, added up over the elements ({@link #addedUpOver}) — or null where
     * the container is no container of the input or the answer is not read.
     *
     * <p>A step that is a {@code match} or an {@code if} on the element is read arm by arm
     * ({@link #byTheArmsOfAnElement}), and what decides the arm may not read {@code carried}, so
     * which arm an element takes is a statement about the element alone.
     *
     * @param carried what a walk carried from one element to the next, or null where it carries
     *                nothing
     */
    private Sized eachAddedUpOver(Core container, Core.Block step, InputReads at,
                                  BindingId carried, BiFunction<Core, InputReads, Sized> each) {
        Core answer = Core.withoutStanding(step.body());
        boolean chosen = answer instanceof Core.If || answer instanceof Core.Match;
        if (chosen && decidedByWhatItCarried(answer, carried)) {
            return null;
        }
        if (!(walkedContainer(container, at) instanceof DecisionSubject.AnInput held)) {
            // What is added alike for every element, over any container, is that many times how
            // many it holds: a filter's elements are as many as meet its closure.
            Sized alike = chosen ? null : each.apply(answer, at);
            if (!(alike instanceof Sized.AsAForm(LinearForm<Quantity> added))
                    || !added.coefs().isEmpty()) {
                return null;
            }
            if (added.constant().isZero()) {
                return alike;
            }
            return sizeOf(container, at) instanceof Sized.AsAForm(LinearForm<Quantity> size)
                    && size.times(added.constant())
                            instanceof ExactAnswer.Held<LinearForm<Quantity>>(var times)
                    ? new Sized.AsAForm(times) : null;
        }
        if (quantifying.contains(held)) {
            return new Sized.NotSized(new WhyUnread.TwoElementsOfOneContainer());
        }
        try (Restore _ = quantifying.adding(held); Restore _ = inTheScopeOf(step, at)) {
            Sized one = chosen ? byTheArmsOfAnElement(answer, at, each) : each.apply(answer, at);
            return one instanceof Sized.AsAForm(LinearForm<Quantity> added)
                    ? addedUpOver(held, added) : null;
        }
    }

    /**
     * The total {@code node} takes of what a walk answers on each element of a container of the
     * input, read as a walk from nought adding each answer is ({@link #accumulated}) — or null
     * where {@code node} is no such total.
     */
    private LinearForm<Quantity> totalOfWhatAWalkAnswers(Core node, InputReads at) {
        AnOperationApplied total = sumCall(node);
        if (total == null) {
            return null;
        }
        Denotation walk = at.standing(total.args().getFirst(), read.rules().symbols(),
                read.rules().newtypes());
        ElementBindings.StepOnEachElement step =
                ElementBindings.stepAnsweredOnEachElement(walk.value(), blocksAt(walk));
        return step != null && eachAddedUpOver(step.walked(), step.step(), walk.at(), null,
                (arm, inside) -> readAs(Accumulating.NUMBER, arm, inside))
                instanceof Sized.AsAForm(LinearForm<Quantity> form) ? form : null;
    }

    /** What {@code e}, read as {@code how} says at {@code at}, adds beside {@code carried}:
     *  {@code carried} once and a form beside it that does not read it. */
    private Sized addedBeside(Accumulating how, Core e, InputReads at,
                              Quantity.HowManyCarried carried) {
        LinearForm<Quantity> added = readAs(how, e, at) instanceof Sized.AsAForm(var form)
                ? addedBesideOnce(form, carried) : null;
        return added == null ? new Sized.NotSized(new WhyUnread.NotArithmetic())
                : new Sized.AsAForm(added);
    }

    /**
     * {@code reading}, which reads with {@code carried} standing for any number, where it
     * concludes a form over numbers none of which reads it — or what it concluded otherwise, or
     * null, with what it met for the comparison being read put back.
     *
     * <p>What a reading meets for the comparison — the counts it names, the counts every element
     * settles alike, the name standing for each element — is met by a reading that may not be the
     * one taken, and one not taken leaves none of it. A count it met that reads {@code carried} is
     * a number of no one size, which no reading taken names, so a reading that met one is not
     * taken either.
     *
     * @throws IllegalStateException where the form it concludes reads {@code carried}, which no
     *         reading of how many a recursion answers does
     */
    private Sized tentatively(Quantity.HowManyCarried carried, Supplier<Sized> reading) {
        Ledger.Keyed<Quantity, Derivation.AComparisonRead.Counted> counts = counting.get();
        Ledger.OfEntries<Derivation.AComparisonRead.Counted> settledAlike = alike.get();
        Ledger.Checkpoint countedBefore = counts == null ? null : counts.checkpoint();
        Ledger.Checkpoint alikeBefore = settledAlike == null ? null : settledAlike.checkpoint();
        ElementsMet.Mark metBefore = elementsMet.get().mark();
        Sized read = reading.get();
        if (read instanceof Sized.AsAForm(LinearForm<Quantity> form)) {
            if (carried.isIn(form)) {
                throw carried.reachedAReader();
            }
            if (counts == null || counts.keys().stream().noneMatch(carried::isIn)) {
                return read;
            }
            read = null;
        }
        if (counts != null) {
            counts.rewind(countedBefore);
        }
        if (settledAlike != null) {
            settledAlike.rewind(alikeBefore);
        }
        elementsMet.get().rewind(metBefore);
        return read;
    }

    /**
     * How many what {@code walk}, from nothing held, ends with holds, where its step
     * {@code applied}, standing as {@code step}, adds to what it carried each value it is handed
     * that what it carried does not hold yet ({@link AddsWhatItDoesNotHold}): how many different
     * values it was handed over the occurrences the list it walks holds one value each of — or
     * null where it adds to anything else, the list is no such run, or what it is handed is no
     * place of each of them.
     *
     * <p>By induction over the walk, which hands every element to the step once: what it holds
     * after a step is what it held and the values that step handed it, each once, so what it ends
     * with holds every value handed it once, which is how many differ among them.
     *
     * <p>Where the values handed stand is read down the list the walk is handed as a fold filing
     * under a key reads its keys ({@link InputReads#occurrencesOf}), so a list made by a map or put
     * end to end out of the lists inside each element is one way to the same places. A list some
     * of whose elements one statement kept is how many different values stand there over the
     * elements meeting it ({@link #differentAmong}).
     */
    private Sized differentOverAWalk(SeededWalk walk, InputReads reads, Denotation step,
                                     AnOperationApplied applied, AddsWhatItDoesNotHold adds) {
        if (!(Core.withoutStanding(step.at().standing(
                        applied.args().get(adds.holder().position()), read.rules().symbols(),
                        read.rules().newtypes()).value()) instanceof Core.Read carried)
                || !carried.binding().equals(walk.accumulator().binding())) {
            return null;
        }
        Core handed = applied.args().get(switch (adds) {
            case AddsWhatItDoesNotHold.OneValue one -> one.value().position();
            case AddsWhatItDoesNotHold.TheElementsOf elements -> elements.from().position();
        });
        OnePerElement.ReadOff value = step.at().readOff(handed, walk.element().binding(),
                read.rules().newtypes());
        if (value == null
                || !(reads.occurrencesOf(walk.container(), List.of(value),
                        this::theListAKeepingCallKeepsSomeOf, read.rules().symbols(),
                        read.rules().newtypes()) instanceof InputReads.Occurrences every)
                || !(every.reads().getFirst() instanceof InputReads.Occurrences.Read.At(
                        TermPath place, var _))) {
            return null;
        }
        DecisionSubject.AnInput at = new DecisionSubject.AnInput(place);
        return switch (adds) {
            case AddsWhatItDoesNotHold.OneValue _ -> differentAmong(elementsOf(every, place),
                    new Quantity.TheValue.AtAPlace(at), every.keptBy());
            // Every value of a container inside the element, which is as many values as it holds.
            case AddsWhatItDoesNotHold.TheElementsOf _ ->
                    (every instanceof InputReads.Occurrences.OfOneContainer(
                            TermPath container, var _, var _)
                            && Quantity.Elements.OfAllInside.isInsideEach(
                                    new DecisionSubject.AnInput(container), at))
                            ? differentAmong(allInside(container, place),
                                    new Quantity.TheValue.AtAPlace(at.element()), every.keptBy())
                            : null;
        };
    }

    /** The elements {@code every} is one value for each of, {@code place} being where the value
     *  stands in one: a list inside the element of another holds it where there are several — or
     *  null where no row holds the one lot of them ({@link #allInside}). */
    private static Quantity.Elements elementsOf(InputReads.Occurrences every, TermPath place) {
        return switch (every) {
            case InputReads.Occurrences.OfOneContainer(TermPath container, var _, var _) ->
                    new Quantity.Elements.OfOne(new DecisionSubject.AnInput(container));
            case InputReads.Occurrences.AcrossContainers(TermPath outer, var _, var _) ->
                    allInside(outer, place.containersHoldingIt().getLast());
        };
    }

    /** The elements of the container inside each element of the one at {@code outer}, or null where
     *  {@code outer} stands inside a container itself: a row holds as many lots of those as that
     *  one holds elements, and how many there are of one lot is no number of the row. */
    private static Quantity.Elements allInside(TermPath outer, TermPath container) {
        return outer.insideAContainer() ? null : new Quantity.Elements.OfAllInside(
                new DecisionSubject.AnInput(outer), new DecisionSubject.AnInput(container));
    }

    /**
     * What {@code form} adds beside {@code carried}, where it is {@code carried} once and a form
     * that reads it nowhere else — or null where it is anything else: {@code carried} twice, not
     * at all, or added up over some elements.
     */
    private static LinearForm<Quantity> addedBesideOnce(LinearForm<Quantity> form,
                                                        Quantity.HowManyCarried carried) {
        if (!ExactRatio.ONE.equals(form.coefs().get(carried))) {
            return null;
        }
        Map<Quantity, ExactRatio> rest = new LinkedHashMap<>(form.coefs());
        rest.remove(carried);
        LinearForm<Quantity> beside = new LinearForm<>(form.constant(), rest);
        return carried.isIn(beside) ? null : beside;
    }

    /**
     * What {@code each}, a number of every element of the container at {@code held}, adds up to
     * over them: what every element adds alike times how many elements there are, how many a
     * container inside each holds as how many occurrences of its elements there are
     * ({@link #theCountsInside}), and every other number as its sum over them.
     */
    private Sized addedUpOver(DecisionSubject.AnInput held, LinearForm<Quantity> each) {
        // Whether each element takes an arm, added up over them, is how many of them take it.
        LinearForm<Quantity> armsCounted = LinearForm.constant(ExactRatio.ZERO);
        Map<Quantity, ExactRatio> rest = new LinkedHashMap<>();
        for (Map.Entry<Quantity, ExactRatio> part : each.coefs().entrySet()) {
            if (!armsTaken.containsKey(part.getKey())) {
                rest.put(part.getKey(), part.getValue());
                continue;
            }
            Quantity count = armTakenOver(held, part.getKey());
            if (count == null) {
                return new Sized.NotSized(new WhyUnread.NotArithmetic());
            }
            switch (armsCounted.plus(new LinearForm<>(ExactRatio.ZERO,
                    Map.of(count, part.getValue())))) {
                case ExactAnswer.Held<LinearForm<Quantity>>(var sum) -> armsCounted = sum;
                case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> {
                    return new Sized.NotSized(new WhyUnread.ANumberNotHeld(why));
                }
            }
        }
        if (rest.size() < each.coefs().size()) {
            Sized others = addedUpOver(held, new LinearForm<>(each.constant(), rest));
            if (!(others instanceof Sized.AsAForm(LinearForm<Quantity> summed))) {
                return others;
            }
            return switch (summed.plus(armsCounted)) {
                case ExactAnswer.Held<LinearForm<Quantity>>(var sum) -> new Sized.AsAForm(sum);
                case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) ->
                        new Sized.NotSized(new WhyUnread.ANumberNotHeld(why));
            };
        }
        // What every element adds alike is that many times how many elements there are, which is
        // asked only where there is such a part.
        DecisionAtom size = each.constant().signum() == 0 ? null : sizeOfSubject(held, null);
        // How many elements of a container inside each meet a statement, added up, is how many of
        // all of those do, read as each was.
        for (Quantity part : each.coefs().keySet()) {
            if (counting.get() != null && part instanceof Quantity.HowMany count
                    && count.eachOfOne() && counting.get().get(count) instanceof
                            Derivation.AComparisonRead.Counted how
                    && Quantity.Elements.OfAllInside.isInsideEach(held, count.of().container())) {
                howMany(new Quantity.Elements.OfAllInside(held, count.of().container()),
                        Optional.empty(), count.meeting(), how.ofTheElement());
            }
        }
        LinearForm<Quantity> summed = Quantity.SumOver.over(held,
                withoutTheCountsInside(held, each), size);
        if (summed == null) {
            return new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize());
        }
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>(summed.coefs());
        coefs.putAll(theCountsInside(held, each));
        return new Sized.AsAForm(new LinearForm<>(summed.constant(), coefs));
    }

    /**
     * How many every element's container inside the elements of {@code held} holds, added up over
     * them, of the counts in {@code each}, with the weight each has there: the occurrences of that
     * container's element in every element, which is a number of a run
     * ({@link NumericTerm.TakenOver}) and no sum of a number of each element. Two counts of
     * different containers are counts of different occurrences, so none of them is another.
     */
    private Map<Quantity, ExactRatio> theCountsInside(DecisionSubject.AnInput held,
                                                      LinearForm<Quantity> each) {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        each.coefs().forEach((number, by) -> {
            NumericTerm.TakenOver occurrences = occurrencesCounted(held, number);
            if (occurrences != null) {
                coefs.put(new DecisionAtom.OfTheInput(occurrences), by);
            }
        });
        return coefs;
    }

    /** {@code each} with the counts {@link #theCountsInside} reads taken out. */
    private LinearForm<Quantity> withoutTheCountsInside(DecisionSubject.AnInput held,
                                                        LinearForm<Quantity> each) {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        each.coefs().forEach((number, by) -> {
            if (occurrencesCounted(held, number) == null) {
                coefs.put(number, by);
            }
        });
        return new LinearForm<>(each.constant(), coefs);
    }

    /**
     * The count of every occurrence of a container's element, where {@code number} is how many a
     * container inside the elements of {@code held} holds, taken of it as it stands — or null
     * where it is anything else.
     *
     * <p>Only where {@code held} stands inside no container. Inside one — the items of one order,
     * read under a statement about each order — what is added up is of that one, and every
     * occurrence of the path is of every order: the count of all of them is no number of it.
     */
    private NumericTerm.TakenOver occurrencesCounted(DecisionSubject.AnInput held,
                                                     Quantity number) {
        if (held.at().insideAContainer()
                || !(number instanceof DecisionAtom.OfTheInput(NumericTerm.TakenOf taken, var _))
                || !(taken.takenAs() instanceof TakenAs.HowManyItHolds)
                || !taken.arguments().none()
                || !ValueTransformation.NONE.equals(taken.transformation())
                || !taken.position().isAtOrUnder(held.at().element())) {
            return null;
        }
        return InputNumber.howManyStandAt(taken.position().element(), read.domain(), read.rules())
                instanceof NumericTerm.TakenOver occurrences ? occurrences : null;
    }

    /**
     * The law sizing what {@code value} answers by cases, with the call — or null where it is no
     * call of an operation whose size turns on how its arguments stand.
     */
    private SizedByCases sizedByCases(Core value, InputReads at) {
        Denotation made = at.standing(value, read.rules().symbols(), read.rules().newtypes());
        Core e = Core.withoutStanding(made.value());
        return AnOperationApplied.of(e) instanceof AnOperationApplied applied
                && applied.operation() instanceof ValueName.Stdlib operation
                && DefaultBoundOperationFacts.get().settled(operation, OperationLaw.Observed.SIZE)
                        instanceof BoundOperationFacts.Settled.ByALaw(
                                OperationLaw.Size<DeclaredArgument> law, var _)
                && law.unconditional() == null
                ? new SizedByCases(applied, operation, e, made.at(), law) : null;
    }

    /** A call of {@code operation}, at {@code e} where it stands in {@code reads}, sized by the
     *  cases of {@code law}. */
    private record SizedByCases(AnOperationApplied applied, ValueName.Stdlib operation, Core e,
                                InputReads reads, OperationLaw.Size<DeclaredArgument> law) {}

    /**
     * A call sized by cases whose size {@code value} takes somewhere inside it, and not in a case
     * already: the innermost, so that what an outer one's cases say of it is read in one of its
     * own — or null where it takes none.
     */
    private SizedByCases measuredByCases(Denotation value) {
        return measuredByCases(value, new IdentityHashMap<>());
    }

    /**
     * The same, walking each value once however many names stand for it: {@code walked} holds
     * each value this search has walked already, with each reading it was walked in.
     *
     * <p>The value by identity and the reading by what it holds. A name stands for the very node
     * its binding was given, so one value reached by two names is one node; the reading round it
     * is made again each time a name is followed, and two of those that hold the same are one
     * place to have been. Told by the node's contents, every visit hashed the tree under it; told
     * by the reading's identity, a chain of names each using the one before it twice was walked
     * once for every way down it.
     */
    private SizedByCases measuredByCases(Denotation value,
                                         Map<Core, Set<InputReads>> walked) {
        Denotation stands = value.at().standing(value.value(), read.rules().symbols(),
                read.rules().newtypes());
        Core e = Core.withoutStanding(stands.value());
        // A closure's body is read where it is applied, and is no part of this value.
        if (e instanceof Core.Block || !walked.computeIfAbsent(stands.value(),
                _ -> new HashSet<>()).add(stands.at())) {
            return null;
        }
        SizedByCases[] inner = {null};
        Core.forEachChild(e, child -> {
            if (inner[0] == null) {
                inner[0] = measuredByCases(new Denotation(child, stands.at()), walked);
            }
        });
        if (inner[0] != null) {
            return inner[0];
        }
        if (AnOperationApplied.of(e) instanceof AnOperationApplied measuring
                && measuring.operation() instanceof ValueName.Stdlib measure
                && DefaultBoundOperationFacts.get().takenAs(measure)
                        instanceof TakenAs.HowManyItHolds
                && measuring.args().size() == 1) {
            return notInACase(sizedByCases(measuring.args().getFirst(), stands.at()));
        }
        return null;
    }

    /** {@code sized}, or null where it is null or is being read in a case of its size already. */
    private SizedByCases notInACase(SizedByCases sized) {
        return (sized == null || aggregateInACase(sized.e(), sized.reads()) != null) ? null : sized;
    }

    /**
     * What {@code read} comes to in each case of how many {@code sized} answers: the arguments
     * standing as that case says, and {@code read} again with that many standing for the size.
     */
    private Derivation inEachCaseOf(SizedByCases sized, Denotation at,
                                    Supplier<Derivation> read) {
        ALawRead law = new ALawRead(sized.applied(), sized.e(), sized.reads());
        List<Derivation.MatchArms.Arm> arms = new ArrayList<>();
        for (OperationLaw.Size.Case<DeclaredArgument> each : sized.law().cases()) {
            Derivation reached = law.of(each.where());
            Derivation there = switch (law.number(each.equalTo())) {
                case Sized.NotSized(WhyUnread why) ->
                        partOf(at, new Derivation.Stopped(why, false));
                case Sized.AsAForm(LinearForm<Quantity> form) -> {
                    try (Restore _ = aggregatesInACase.pushing(new AnAggregateInACase(
                            new Denotation(sized.e(), sized.reads()), form))) {
                        yield read.get();
                    }
                }
            };
            arms.add(new Derivation.MatchArms.Arm(reached, there));
        }
        Set<DeclaredArgument> named = new HashSet<>();
        sized.law().cases().forEach(each -> named.addAll(LawArguments.named(each.where())));
        return madeBy(sized.e(), new Derivation.ASizeInCases(
                callOf(sized.operation(), sized.applied(), sized.reads(), named), arms));
    }

    /**
     * {@code applied}, a call of {@code operation} read in {@code reads}, with where each of the
     * arguments {@code named} stands: at the position of the input it is, for those that are one.
     */
    private Derivation.TheCall callOf(ValueName.Stdlib operation, AnOperationApplied applied,
                                      InputReads reads, Set<DeclaredArgument> named) {
        Map<DeclaredArgument, TermPath> standingAt = new HashMap<>();
        for (DeclaredArgument each : named) {
            Core argument = applied.argument(each);
            if (argument != null && reads.pathOf(argument, read.rules().newtypes())
                    instanceof ValuesAt.At(TermPath at)) {
                standingAt.put(each, at);
            }
        }
        return new Derivation.TheCall(operation, standingAt);
    }

    /** The number a size of the container at {@code held} is, or null where no type measures it. */
    private NumericTerm.TakenOf sizeAt(TermPath held) {
        Type container = read.domain().typeAt(held, read.rules());
        ValueName.Stdlib size = container == null ? null
                : NumericMeasures.takenOf(container, read.rules().inners());
        return size == null ? null : NumericTerm.TakenOf.asItStands(size, held, container,
                read.rules().inners(), read.rules().symbols());
    }

    /**
     * A law of {@code applied}, read over the arguments it was handed where it stands at {@code e}
     * in {@code reads}.
     *
     * <p>Each word of the law is read by the rule the reading of a condition already has for it:
     * an argument observed is that argument observed, a number of the arguments is what the
     * arithmetic reads, some element is the quantifier over the container's element. So a law says
     * only what the operation does, and every part of what it comes to is read where it stands.
     */
    private final class ALawRead implements LawAtACall.Reading<InputReads, Derivation, Sized> {

        private final AnOperationApplied applied;
        private final Core e;
        private final InputReads reads;
        /** The containers a statement about some element of each is being read inside, and what
         *  the element is there. */
        private final Map<DeclaredArgument, ElementAt> elements = new HashMap<>();
        /** Where the closure's body is read, where one application of it is: a container written
         *  out hands it one value at a time. */
        private InputReads application;
        /** How a walk of a container's elements reads names in this reading, one for a law's
         *  reading however far it is carried on. */
        private final ElementsWrittenOut.Reading<InputReads> walking;

        ALawRead(AnOperationApplied applied, Core e, InputReads reads) {
            this(applied, e, reads,
                    WrittenOutElements.reading(read.rules().symbols(), read.rules().newtypes()));
        }

        private ALawRead(AnOperationApplied applied, Core e, InputReads reads,
                         ElementsWrittenOut.Reading<InputReads> walking) {
            this.applied = applied;
            this.e = e;
            this.reads = reads;
            this.walking = walking;
        }

        /** {@code read}, part way through, carried on in {@code reads}. */
        private ALawRead(ALawRead read, InputReads reads) {
            this(read.applied, read.e, reads, read.walking);
            this.elements.putAll(read.elements);
            this.application = read.application;
        }

        /**
         * {@code law} read at the call: each part of it as the step that reads that part, with
         * what the arguments are read as — and what each part comes to is that step's to work
         * out ({@link Derivation.ALawPart}). Taken apart as the discharge of a rule takes it
         * ({@link LawAtACall}), which settles what elements written out come to on every run.
         */
        Derivation of(LawProposition<DeclaredArgument> law) {
            return LawAtACall.of(law, this);
        }

        @Override
        public ElementsWrittenOut.Reading<InputReads> elements() {
            return walking;
        }

        @Override
        public ElementsWrittenOut.Stood<InputReads> argument(DeclaredArgument argument) {
            Core given = applied.argument(argument);
            return given == null ? null : new ElementsWrittenOut.Stood<>(given, reads);
        }

        @Override
        public Derivation settles(LawProposition.Always<DeclaredArgument> always) {
            return new Derivation.ALawSettles(always);
        }

        @Override
        public Derivation joins(LawProposition.All<DeclaredArgument> all, List<Derivation> each) {
            return new Derivation.ALawJoins(all, each);
        }

        @Override
        public Derivation eitherOf(LawProposition.Any<DeclaredArgument> any,
                                   Function<LawProposition<DeclaredArgument>, Derivation> part) {
            List<Disjunct.ImpliesAnother> implies = new ArrayList<>();
            for (LawProposition<DeclaredArgument> one : any.parts()) {
                implies.add(anotherItImplies(any, one));
            }
            if (implies.stream().allMatch(Objects::isNull)) {
                return new Derivation.ALawJoins(any, any.parts().stream().map(part).toList());
            }
            List<Disjunct> each = new ArrayList<>();
            for (int i = 0; i < implies.size(); i++) {
                each.add(implies.get(i) != null ? implies.get(i)
                        : new Disjunct.Read(part.apply(any.parts().get(i))));
            }
            return new Derivation.ALawJoinsWithoutWhatImpliesAnother(any, each);
        }

        @Override
        public Derivation observed(LawProposition.Observed<DeclaredArgument> observed) {
            return new Derivation.OnTheSideALawNames(observed,
                    observed(observed.of(), observed.side().aspect()));
        }

        @Override
        public Derivation someElement(LawProposition.SomeElement<DeclaredArgument> some) {
            return new Derivation.ALawQuantifies(some, observe(applied.argument(some.container()),
                    new Asked.SomeElement(this, some), reads));
        }

        @Override
        public Derivation writtenOut(LawProposition.SomeElement<DeclaredArgument> some,
                                     boolean someMeets) {
            return new Derivation.ALawQuantifies(some, new Derivation.WrittenOut(someMeets));
        }

        @Override
        public Derivation same(LawProposition.Same<DeclaredArgument> same) {
            AsRowsAreAsked asked = sameAsAskedOfRows(same);
            // A value chosen by cases is read on each of them, which reads this again; every other
            // sameness is read for the lines it draws as the comparison the source writes of the
            // two, whether the rows are asked of it as the two being one, as their difference
            // being nought, or not at all.
            if (asked.onEachCase()) {
                return asked.derivation();
            }
            Derivation comparison = asTheSourceWritesIt(same);
            return comparison == null ? asked.derivation() : leaf(
                    new Derivation.TheSameAsAWrittenComparison(same, comparison,
                            asked.derivation()), e, reads);
        }

        /** What a row is asked of a sameness, and whether that is read on each case of a value
         *  chosen by cases instead of on the sameness itself. */
        private record AsRowsAreAsked(Derivation derivation, boolean onEachCase) {}

        /**
         * {@code same} read as what a row is asked: the two values being one, where each is a
         * subject or a value the source wrote.
         */
        private AsRowsAreAsked sameAsAskedOfRows(LawProposition.Same<DeclaredArgument> same) {
            Operand<DecisionSubject> one = operand(same.one());
            Operand<DecisionSubject> other = operand(same.other());
            if (one != null && other != null
                    && (one.place().isPresent() || other.place().isPresent())) {
                return new AsRowsAreAsked(
                        leaf(new Derivation.TheSameValue(same, one, other), e, reads), false);
            }
            // A value chosen by cases is the same as the other on each of them, as a comparison
            // the source wrote of it is read ({@link #comparedWhereItsCountsAre}).
            List<Denotation> values = new ArrayList<>();
            for (LawSubject<DeclaredArgument> each : List.of(same.one(), same.other())) {
                if (each instanceof LawSubject.Argument<DeclaredArgument>(DeclaredArgument at)) {
                    values.add(new Denotation(applied.argument(at), reads));
                }
            }
            Inside inside = aWayIn(values);
            if (inside != null) {
                return new AsRowsAreAsked(goingIn(inside, reads, new Denotation(e, reads),
                        fixed(e, reads),
                        taking -> new ALawRead(this, taking.apply(reads)).same(same)), true);
            }
            Derivation.TheSameNumber numbers = sameNumber(same);
            return new AsRowsAreAsked(numbers != null ? leaf(numbers, e, reads)
                    : unread(e, reads,
                            new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.VALUE)),
                    false);
        }

        /**
         * {@code same}, where it names the element standing at a position of the input and an
         * argument, read as the comparison {@code own == argument} the source writes of them, by
         * the rules a written comparison is read by — or null where it names no such two.
         *
         * <p>A name stands for the element at its position, which is what the parameter of a
         * closure over the container stands for, so the law and the closure are one comparison to
         * read. It is the lines the statement draws that are read so; which rows are asked is
         * what {@link #sameAsAskedOfRows} says.
         */
        private Derivation asTheSourceWritesIt(LawProposition.Same<DeclaredArgument> same) {
            // Inside the count of a comparison, what is counted is read by the count.
            if (counting.get() != null) {
                return null;
            }
            LawComparison law = Core.withoutStanding(e) instanceof Core.PreservedCall call
                    ? lawComparison(call, same, applied, reads, read) : null;
            if (law == null || !(elements.get(containerOf(same)) instanceof ElementAt.AtASubject(
                    DecisionSubject.AnInput _))) {
                return null;
            }
            Derivation comparison = restated(law.comparison(), null, fixed(e, reads),
                    law.reads());
            // What a run works out in getting to the relation is told of the relation, as a
            // comparison written tells it, so a reader of the rows of the relation is asked.
            if (comparison instanceof Derivation.Restated(Derivation as)
                    && tried(as) instanceof Proposition.Compared compared) {
                trial().tell(ReadThroughNames.atThePositions(compared.relation()),
                        workingOf(triedAndConcluded.get(as),
                                arithmeticOf(law.comparison(), law.reads(), read), read));
            }
            return comparison;
        }

        /** The container {@code same} names an element or a key of, or null where it names
         *  neither ({@link #lawComparison}). */
        private static DeclaredArgument containerOf(LawProposition.Same<DeclaredArgument> same) {
            return switch (same.one()) {
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument container) ->
                        container;
                case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument container) -> container;
                default -> null;
            };
        }

        /**
         * What {@code subject} is: the subject it is read as, or the value the source wrote — or
         * null where it is neither, a name chosen by cases or a value worked out of the input.
         */
        private Operand<DecisionSubject> operand(LawSubject<DeclaredArgument> subject) {
            DecisionSubject read = subject(subject);
            if (read != null) {
                return new Operand.At<>(read);
            }
            Value written = switch (subject) {
                case LawSubject.Argument<DeclaredArgument>(DeclaredArgument at) -> Value.folded(
                        foldedUnderItsNames(applied.argument(at), reads).orElse(null));
                // An element of a container the source wrote out is a value it wrote as much as
                // an argument it handed over is.
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at) ->
                        elements.get(at) instanceof ElementAt.AValue(Core value, InputReads in)
                                ? Value.folded(foldedUnderItsNames(value, in).orElse(null))
                                : null;
                default -> null;
            };
            return written == null ? null : new Operand.Written<>(written);
        }

        /**
         * {@code same}, where both values are numbers of the input on an order, as their
         * difference being nought — or null where one of them is not, or the two are one number
         * and the difference names nothing.
         */
        private Derivation.TheSameNumber sameNumber(LawProposition.Same<DeclaredArgument> same) {
            LinearForm<Quantity> one = numberOf(same.one());
            LinearForm<Quantity> other = numberOf(same.other());
            if (one == null || other == null
                    || !(FormsReadApart.difference(one, other)
                            instanceof ExactAnswer.Held<LinearForm<Quantity>>(
                                    LinearForm<Quantity> difference))
                    || difference.coefs().isEmpty()) {
                return null;
            }
            return aRelation(Derivation.ComparisonReading.AS_A_CUT, difference,
                    same.holds() ? Rel.EQ : Rel.NE,
                    Derivation.AComparisonRead.Facing.NOTHING_WRITTEN)
                    instanceof Derivation.AComparisonRead compared
                    ? new Derivation.TheSameNumber(same, one, other, compared) : null;
        }

        /**
         * The value {@code subject} names as a form over numbers, each a number of the input read
         * on an order or one a binding names, as a comparison the source wrote of it reads it — or
         * null where it is no such form: the element of a container that is no position, a value
         * whose arithmetic is not read, or one on no order. A constant is a form of no atom, which
         * the container holding it is compared with: a date written out is a number of days the
         * element is told apart at, as a whole number written is.
         */
        private LinearForm<Quantity> numberOf(LawSubject<DeclaredArgument> subject) {
            LinearForm<Quantity> form = switch (subject) {
                case LawSubject.Argument<DeclaredArgument>(DeclaredArgument at) ->
                        formOf(applied.argument(at), reads);
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at) ->
                        switch (elements.get(at)) {
                            case ElementAt.AtASubject(
                                    DecisionSubject.AnInput(TermPath container, var _)) ->
                                    LinearForm.atom(new DecisionAtom.OfTheInput(
                                            new NumericTerm.ValueOf(container.element())));
                            case ElementAt.AValue(Core value, InputReads in) -> formOf(value, in);
                            case ElementAt.AKey(DecisionSubject.AnInput(TermPath key, var _)) ->
                                    LinearForm.atom(new DecisionAtom.OfTheInput(
                                            new NumericTerm.ValueOf(key)));
                            case null, default -> null;
                        };
                case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument at) ->
                        elements.get(at) instanceof ElementAt.AtASubject(
                                DecisionSubject.AnInput(TermPath map, var _))
                                ? LinearForm.atom(new DecisionAtom.OfTheInput(
                                        new NumericTerm.ValueOf(map.key())))
                                : null;
                default -> null;
            };
            return form != null
                    && form.coefs().keySet().stream().allMatch(atom -> switch (atom) {
                case DecisionAtom.OfTheInput(NumericTerm term, var _) -> readOnAnOrder(term);
                case Quantity.OfABinding _ -> true;
                default -> false;
            }) ? form : null;
        }

        /** {@code value}, read in {@code in}, as a form over what its arithmetic is read as — or
         *  null where that is not read. */
        private LinearForm<Quantity> formOf(Core value, InputReads in) {
            return value != null && AffineForms.outcome(value, in, quantities())
                    instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                            LinearForm<Quantity> form) ? form : null;
        }

        @Override
        public Derivation inside(LawProposition.Inside<DeclaredArgument> inside) {
            Quantity inner = stringOf(inside.inner());
            Quantity outer = stringOf(inside.outer());
            return inner == null || outer == null
                    ? unread(e, reads,
                            new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.STRING))
                    : leaf(new Derivation.TheStringsInside(inside, inner, outer), e, reads);
        }

        /** The string the call was handed as {@code subject}, as a value of the input or what an
         *  operation answers of one — or null where it is neither. */
        private Quantity stringOf(LawSubject<DeclaredArgument> subject) {
            return subject instanceof LawSubject.Argument<DeclaredArgument>(DeclaredArgument at)
                    && applied.argument(at) instanceof Core given
                    ? valueOfAString(given, reads) : null;
        }

        @Override
        public Sized counted(LawNumber<DeclaredArgument> number) {
            return atom(number);
        }

        @Override
        public Sized writtenOut(LawNumber.HowManyMeet<DeclaredArgument> number, long many) {
            return new Sized.AsAForm(LinearForm.constant(ExactRatio.of(many)));
        }

        /**
         * The part of {@code any} that {@code part} implies at this call, where there is one
         * ({@link Derivation.ALawJoinsWithoutWhatImpliesAnother}) — or null where it implies none.
         */
        private Disjunct.ImpliesAnother anotherItImplies(LawProposition.Any<DeclaredArgument> any,
                                                         LawProposition<DeclaredArgument> part) {
            for (LawProposition<DeclaredArgument> other : any.parts()) {
                if (other instanceof LawProposition.SomeElement<DeclaredArgument> some
                        && some.holds() && Derivation.ALawJoinsWithoutWhatImpliesAnother
                                .holdsOnlyWhereItHoldsSomething(part, some.container())) {
                    ValueName made = answeredBy(applied.argument(some.container()), reads);
                    if (made != null
                            && Derivation.EveryElementMeetsIt.askedOfEveryElement(some, made)) {
                        return new Disjunct.ImpliesAnother(some, made);
                    }
                }
            }
            return null;
        }

        /**
         * Some element of {@code made} meeting {@code some}, where what {@code some} asks of an
         * element comes out the same for every one of them ({@link Derivation.EveryElementMeetsIt})
         * — or null where what is asked turns on which element it is, or nothing says what an
         * element is.
         *
         * <p>What an element is, is read down through what {@code made} was made of, as
         * {@link #locate} reads it, to a container nothing below makes: through each walk that
         * answers one value for each element of what it walks, or what a closure made of every
         * element and no more, the element is the step's answer on one there; through each
         * operation that only reorders the elements or keeps some, it is one of them, together
         * with what it was kept by. Some element of {@code made} is there exactly where that
         * container holds something. Of the container's own element nothing is known but the
         * side every element of the operation that answered it comes out on, where it is such an
         * answer — no position of the input is asked for, since what is asked of the element
         * settles without one, or is asked of a value written without the element at all: what
         * the outermost closure answers, where it never reads the element it is handed, is one
         * value for every element, and what is stated of it is stated once.
         *
         * @param standing what {@code made} stands for, once the names it is are followed
         */
        private Derivation everyElementMeets(Denotation made, Denotation standing,
                                             LawProposition.SomeElement<DeclaredArgument> some) {
            List<Kept> located = new ArrayList<>();
            List<Kept> pending = new ArrayList<>();
            ElementAt outerEach = null;
            Denotation outerHanded = null;
            Derivation.EveryElementMeetsIt.Alike.WrittenWithoutTheElement writtenWithout = null;
            Denotation at = standing;
            boolean peeled = false;
            while (true) {
                Beneath below = beneath(at, false);
                if (below != null) {
                    pending.addAll(below.kept());
                    at = below.at();
                    peeled = true;
                }
                AStep walk = stepBeneath(at, false);
                if (walk == null) {
                    break;
                }
                Denotation step = walk.answer();
                ElementAt each = new ElementAt.AValue(step.value(), step.at());
                Denotation handed = walk.holdsTheAnswers() ? step : null;
                settle(pending, each, handed, located);
                if (outerEach == null) {
                    outerEach = each;
                    outerHanded = handed;
                    BindingId element = walk.element().binding();
                    writtenWithout = element == null ? null
                            : WhatABodyReads.without(step.value(), element).map(
                                    Derivation.EveryElementMeetsIt.Alike
                                            .WrittenWithoutTheElement::new).orElse(null);
                }
                at = walk.walked();
                peeled = true;
            }
            AnOperationApplied answering = AnOperationApplied.of(at.value());
            ValueName operation = answering == null ? null : answering.operation();
            SideAnswered side = operation == null ? null
                    : DefaultBoundOperationFacts.get().everyElementOfItsAnswerIs(operation);
            ElementAt beneathAll = side == null ? null
                    : new ElementAt.OfAnAnswerEveryElementOfWhichIs(operation, side);
            if (beneathAll == null && (outerEach == null || !pending.isEmpty())) {
                return null;
            }
            settle(pending, beneathAll, null, located);
            Derivation ofTheElement;
            if (outerHanded != null) {
                ofTheElement = ofTheValue(some.container(), some.ofTheElement(), outerHanded);
            } else {
                elements.put(some.container(), outerEach != null ? outerEach : beneathAll);
                try {
                    ofTheElement = of(some.ofTheElement());
                } finally {
                    elements.remove(some.container());
                }
            }
            ofTheElement = alsoWhatWasKept(ofTheElement, located);
            Derivation.EveryElementMeetsIt.Alike alike =
                    tried(ofTheElement) instanceof Proposition.Always
                            ? new Derivation.EveryElementMeetsIt.Alike.Settled()
                            : writtenWithout != null && Derivation.EveryElementMeetsIt
                                    .keptOnlyByWhatSettlesTrue(ofTheElement)
                                    ? writtenWithout : null;
            if (alike == null) {
                return null;
            }
            Denotation holding = peeled ? at : made;
            return new Derivation.EveryElementMeetsIt(some, ofTheElement,
                    observe(holding.value(), AnswerAspect.EMPTINESS, holding.at()), alike);
        }

        /** The operation whose answer {@code given} stands for, read in {@code at}, or null where
         *  it stands for no operation's answer. */
        private ValueName answeredBy(Core given, InputReads at) {
            AnOperationApplied made = AnOperationApplied.of(
                    at.standing(given, read.rules().symbols(), read.rules().newtypes()).value());
            return made == null ? null : made.operation();
        }

        /** How {@code subject} coming out on {@code aspect}'s holding side was read. */
        private Derivation observed(LawSubject<DeclaredArgument> subject, AnswerAspect aspect) {
            return switch (subject) {
                case LawSubject.Argument<DeclaredArgument>(DeclaredArgument at) ->
                        observe(applied.argument(at), aspect, reads);
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at) ->
                        switch (elements.get(at)) {
                            // A value the element is is read as itself, where it was given.
                            case ElementAt.AValue(Core value, InputReads in) ->
                                    observe(value, aspect, in);
                            case ElementAt.AtASubject(DecisionSubject container) ->
                                    observedAt(container.element(), aspect);
                            case ElementAt.AFiledElement(DecisionSubject list, Core.Block _,
                                                         boolean _) ->
                                    observedAt(list.element(), aspect);
                            case ElementAt.AKey(DecisionSubject key) -> observedAt(key, aspect);
                            // Of an element known only by the side every element of an answer
                            // comes out on, that side is known and no other.
                            case ElementAt.OfAnAnswerEveryElementOfWhichIs(var operation,
                                                                          var side) ->
                                    side.aspect() == aspect
                                            ? new Derivation.OfAnElementOfAnAnswer(operation,
                                                    side)
                                            : unread(e, reads, new WhyUnread.AtNoPosition(
                                                    WhyUnread.AtNoPosition.Place.SUBJECT));
                            // A piece, and an entry filed by a fold, stand at no position of the
                            // input to be observed there.
                            case ElementAt.APiece _, ElementAt.AnEntry _ -> unread(e, reads,
                                    new WhyUnread.AtNoPosition(
                                            WhyUnread.AtNoPosition.Place.SUBJECT));
                        };
                case LawSubject.WhatTheClosureAnswers<DeclaredArgument>(DeclaredArgument at) -> {
                    Denotation answered = whatTheClosureAnswers(at);
                    yield answered != null ? observe(answered.value(), aspect, answered.at())
                            : unread(e, reads, aClosureNotMet());
                }
                case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument at) -> {
                    DecisionSubject key = keyAt(at);
                    yield key != null ? observedAt(key, aspect) : unread(e, reads,
                            new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
                }
                case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(subject);
            };
        }

        /** The value standing at {@code at} coming out on {@code aspect}'s holding side. */
        private Derivation observedAt(DecisionSubject at, AnswerAspect aspect) {
            return switch (aspect) {
                case TRUTH -> leaf(new Derivation.ATruthOfASubject(at, true), e, reads);
                case PRESENCE -> leaf(new Derivation.PresentInASubject(at), e, reads);
                case EMPTINESS -> {
                    Derivation some = holdsSomethingAt(at, null);
                    yield leaf(some != null ? some : new Derivation.Stopped(
                            new WhyUnread.NoMeasureOfItsSize(), false), e, reads);
                }
            };
        }

        /**
         * What the closure handed as the argument {@code at} answers: its body, read where one
         * application of it is, or where the closure stands where no application is being read —
         * or null where it stands for no block whose body the reading can read.
         */
        private Denotation whatTheClosureAnswers(DeclaredArgument at) {
            Denotation closure = reads.denotes(applied.argument(at), read.rules().symbols(),
                    read.rules().newtypes());
            return Core.withoutStanding(closure.value()) instanceof Core.Block block
                    ? new Denotation(block.body(),
                            application != null ? application : closure.at())
                    : null;
        }

        /**
         * The position the key the element of the map at {@code at} is filed under stands at, or
         * null where the element is a value written out rather than one standing at a position —
         * a value is handed on without the key it was filed under.
         */
        private DecisionSubject keyAt(DeclaredArgument at) {
            return switch (elements.get(at)) {
                case ElementAt.AtASubject(DecisionSubject map) -> map.key();
                // The entry under a key is an element of the list, so the key it stands under is
                // what the closure makes of that element.
                case ElementAt.AFiledElement(DecisionSubject list, Core.Block key, boolean _) ->
                        keyOfTheFiledElement(list, key);
                case ElementAt.AnEntry(DecisionSubject key) -> key;
                case ElementAt.AValue _, ElementAt.APiece _, ElementAt.AKey _,
                     ElementAt.OfAnAnswerEveryElementOfWhichIs _ -> null;
                case null -> null;
            };
        }

        /**
         * Where the key {@code key} makes of an element of the list {@code list} stands, or null
         * where it is no place of the element: a field of it, in the input's list or in the list
         * a dependency answered.
         */
        private DecisionSubject keyOfTheFiledElement(DecisionSubject list, Core.Block key) {
            return switch (list) {
                case DecisionSubject.AnInput(TermPath held, var _) -> {
                    TermPath filed = reads.keyOfTheElement(key, held.element(),
                            read.rules().newtypes());
                    yield filed == null ? null : new DecisionSubject.AnInput(filed);
                }
                case DecisionSubject.AnAnswer answer -> {
                    OnePerElement.Answered filed = reads.answeredOf(key.body(),
                            key.params().getFirst().binding(), read.rules().newtypes());
                    if (filed == null) {
                        yield null;
                    }
                    List<TermPath.Step> steps = new ArrayList<>(answer.steps());
                    steps.add(new TermPath.Step.Element());
                    steps.addAll(filed.at().steps());
                    yield new DecisionSubject.AnAnswer(answer.answered(), steps);
                }
            };
        }

        /** The subject a row controls {@code subject} is, or null where it is none. */
        private DecisionSubject subject(LawSubject<DeclaredArgument> subject) {
            return switch (subject) {
                case LawSubject.Argument<DeclaredArgument>(DeclaredArgument at) -> {
                    Core value = applied.argument(at);
                    yield reads.pathOf(value, read.rules().newtypes())
                            instanceof ValuesAt.At(TermPath held)
                            ? new DecisionSubject.AnInput(held) : answerAt(value, reads);
                }
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at) ->
                        switch (elements.get(at)) {
                            case ElementAt.AtASubject(DecisionSubject container) ->
                                    container.element();
                            case ElementAt.AFiledElement(DecisionSubject list, Core.Block _,
                                                         boolean _) ->
                                    list.element();
                            case ElementAt.AValue(Core value, InputReads in) ->
                                    in.pathOf(value, read.rules().newtypes())
                                            instanceof ValuesAt.At(TermPath held)
                                            ? new DecisionSubject.AnInput(held)
                                            : answerAt(value, in);
                            case ElementAt.AKey(DecisionSubject key) -> key;
                            case ElementAt.APiece _, ElementAt.AnEntry _,
                                 ElementAt.OfAnAnswerEveryElementOfWhichIs _ -> null;
                        };
                case LawSubject.WhatTheClosureAnswers<DeclaredArgument> _ -> null;
                case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument at) -> keyAt(at);
                case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(subject);
            };
        }

        /**
         * Some element of {@code made}, a container no binding, name or choice made, meeting
         * {@code some} — by the first of the rules for it that reads all of it ({@link RuleChoice}).
         *
         * <p>Read on the reading that takes the argument the call was handed as {@code made}
         * ({@link InputReads#taking}): where the argument is chosen by cases or answered by a body,
         * {@code made} is what it is on the case this is read on, and the elements the closure is
         * handed are that container's.
         */
        Derivation someElementOf(Denotation made,
                                 LawProposition.SomeElement<DeclaredArgument> some) {
            Core argument = applied.argument(some.container());
            // A node taken as itself is taken as nothing.
            ALawRead on = Core.withoutStanding(made.value()) == Core.withoutStanding(argument)
                    ? this : new ALawRead(this,
                            reads.taking(new Denotation(argument, reads), made, 1));
            Denotation container = made.at().standing(made.value(), read.rules().symbols(),
                    read.rules().newtypes());
            return firstThatReadsIt(List.of(
                    () -> on.meeting(made, container, some),
                    () -> on.everyElementMeets(made, container, some)));
        }

        /**
         * Some element of a container meeting a statement, read as the quantifier over the
         * container's element where it stands, or element by element where it was written out.
         *
         * @param standing what {@code made} stands for, once the names it is are followed
         */
        private Derivation meeting(Denotation made, Denotation standing,
                                   LawProposition.SomeElement<DeclaredArgument> some) {
            Core given = made.value();
            // A container the source wrote out has some element meeting a statement where one of
            // the occurrences it holds does and is kept; and so does a list an operation put
            // together of pieces of one, each occurrence kept where what made it says.
            WrittenOutElements.Walked whole = eachValue(standing);
            if (whole instanceof WrittenOutElements.Walked.Each each) {
                return someOf(some, there(each));
            }
            if (whole instanceof WrittenOutElements.Walked.PastTheFigure) {
                return unread(e, reads, new WhyUnread.MoreElementsThanAreWrittenOut());
            }
            Denotation container = standing;
            // Another order of the same elements has some element meeting a statement where they
            // do, and what an operation kept of them has one where some element it was handed
            // meets that and what it kept by.
            Beneath beneath = beneath(container, false);
            Core over = beneath == null ? given : beneath.at().value();
            InputReads in = beneath == null ? made.at() : beneath.at().at();
            List<Kept> kept = beneath == null ? List.of() : beneath.kept();
            if (beneath != null) {
                container = beneath.at();
            }
            WrittenOutElements.Walked values = beneath == null ? whole : eachValue(container);
            if (values instanceof WrittenOutElements.Walked.PastTheFigure) {
                return unread(e, reads, new WhyUnread.MoreElementsThanAreWrittenOut());
            }
            return ofTheElementsAt(some, container, over, in, kept, values, beneath == null);
        }

        /**
         * {@code drawn}, which says what is stated of an element, for a reader of the lines; and
         * for a reader of rows that none is asked for it. A row cannot be asked for an element that
         * is a given value and also met what it was kept by, since the value is written into the
         * container as an element of its own, nor for one of what holds some of the elements it
         * was handed, since no statement says which: a row holding the value anywhere in the
         * source is no row for it. The elements are still the source's and the value is still
         * one of them, which is what the lines are drawn on.
         */
        private Derivation rowsDeclined(Derivation drawn, Core over, InputReads in) {
            return withoutRows(drawn, unread(over, in,
                    new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER)));
        }

        /**
         * Some element of {@code container} meeting {@code some}, where {@code container} is what
         * {@code over} stands for once the operations that kept or reordered its elements are
         * taken off, {@code kept} being what they kept them by.
         *
         * @param beneathNothing whether nothing was taken off
         */
        private Derivation ofTheElementsAt(LawProposition.SomeElement<DeclaredArgument> some,
                                           Denotation container, Core over, InputReads in,
                                           List<Kept> kept, WrittenOutElements.Walked values,
                                           boolean beneathNothing) {
            if (values instanceof WrittenOutElements.Walked.Each each) {
                Derivation written = someOf(some, there(each));
                return kept.isEmpty() ? written : rowsDeclined(written, over, in);
            }
            // A container at a position has the element standing there; a walk's answer over one
            // has, for each element there, the step's answer on it.
            Located located = locate(container, over, in, kept, false);
            if (located == null) {
                Derivation through = someOfTheListsAnswered(container, some);
                if (through != null) {
                    return through;
                }
                Derivation across = acrossTheListsOfAFold(container, some);
                return across != null ? across : unread(over, in,
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            if (located.pieces() != null) {
                return somePiece(some, located, over, in);
            }
            DecisionSubject heldAt = located.held();
            Derivation answered = located.handed() == null
                    ? aboutAnElement(some.container(), heldAt, located.each(),
                            some.ofTheElement())
                    : aboutTheValue(some.container(), heldAt, some.ofTheElement(),
                            located.handed());
            if (answered == null) {
                return unread(e, reads, new WhyUnread.TwoElementsOfOneContainer());
            }
            // The entry a map holds under a key is the last element the key was made of, so what
            // is stated of an entry is stated of the last element of its key. Where no two
            // elements share a key, every element is the last of its own and there is nothing to
            // say.
            if (located.each() instanceof ElementAt.AFiledElement(DecisionSubject list,
                                                                   Core.Block key,
                                                                   boolean keysMayRepeat)
                    && keysMayRepeat) {
                DecisionSubject filedUnder = keyOfTheFiledElement(list, key);
                if (filedUnder == null) {
                    return unread(e, reads, new WhyUnread.AtNoPosition(
                            WhyUnread.AtNoPosition.Place.SUBJECT));
                }
                answered = leaf(new Derivation.OfTheLastToHoldItsValue(answered, list, filedUnder),
                        e, reads);
            }
            answered = ofItsOwnElement(heldAt, e, reads,
                    alsoWhatWasKept(answered, located.kept()));
            Proposition element = tried(answered);
            Optional<Derivation> holdsSomething = holdsSomething(heldAt, located, element, over, in);
            HowTheElementsAreAsked asked = !Proposition.mayAnswerNothing(element)
                    ? HowTheElementsAreAsked.NOT_SAID
                    : howItAsks(some.ofTheElement(), !located.kept().isEmpty(), beneathNothing
                            && located.held() instanceof DecisionSubject.AnInput(TermPath list,
                                    var _)
                            && read.domain().holdsItsElementsInTheOrderWritten(list, read.rules())
                            && located.each() instanceof ElementAt.AtASubject
                            && reads.orderLeftToTheRows());
            Derivation meeting = new Derivation.SomeElementMeeting(heldAt, answered, true,
                    holdsSomething, asked);
            return located.kept().stream().anyMatch(Kept.Unsaid.class::isInstance)
                    || (!kept.isEmpty() && statesTheValueOfTheElement(some.ofTheElement()))
                    ? rowsDeclined(meeting, over, in) : meeting;
        }

        /**
         * Some element of {@code container} meeting what {@code some} says, where it is the lists a
         * closure answered of each element of a list written out put end to end and the lists are
         * not themselves written out: some element of the list written out whose list holds one
         * that meets it, read once for each element written out, on the reading where the closure
         * is handed that element and the container stands for the list it answers — or null where
         * the container is no such flattening.
         *
         * <p>An element of the container is one of the list the closure answered of some element
         * of the one it walks, so some element of the container meets a statement exactly where
         * that holds of some element of one of those lists, and of an element not kept out of the
         * list walked. Each reading is the one-level case again, and a list that is itself such a
         * flattening is read the same way inside it.
         */
        private Derivation someOfTheListsAnswered(
                Denotation container, LawProposition.SomeElement<DeclaredArgument> some) {
            ElementBindings.PiecesOfEachElement assembled =
                    ElementBindings.piecesOfEachElement(container.value(), blockIn(container));
            if (assembled == null
                    || assembled.piece() != PieceOfAnElement.WHAT_THE_CLOSURE_ANSWERS
                    || assembled.element() == null || assembled.element().binding() == null) {
                return null;
            }
            Denotation walked = container.at().standing(assembled.walked(),
                    read.rules().symbols(), read.rules().newtypes());
            if (!(eachValue(walked) instanceof WrittenOutElements.Walked.Each each)) {
                return null;
            }
            List<ReadMeaning.Occurrence> occurrences = there(each);
            Denotation closure = container.at().standing(assembled.closure(),
                    read.rules().symbols(), read.rules().newtypes());
            WhyUnread past = splitInto(reads, occurrences.size(), valuesOf(closure, occurrences));
            if (past != null) {
                return unread(e, reads, past);
            }
            Denotation inside = new Denotation(applied.argument(some.container()), reads);
            List<Derivation> ofEach = new ArrayList<>();
            for (ReadMeaning.Occurrence occurrence : occurrences) {
                InputReads handing = closure.at().handing(assembled.element().binding(),
                        occurrence.value(), read.rules().newtypes());
                Denotation answered = handing.standing(assembled.step().body(),
                        read.rules().symbols(), read.rules().newtypes());
                ALawRead onIt = new ALawRead(this, reads.taking(inside, answered, 1)
                        .taking(container, answered, 1));
                ofEach.add(whereItIsKept(onIt.meeting(answered, answered, some),
                        occurrence.keptWhere()));
            }
            return ofEach.isEmpty()
                    ? new Derivation.OverElementsWrittenOut(ofEach, true,
                            HowTheElementsAreAsked.NOT_SAID)
                    : new Derivation.SomeElementOfTheListsAnswered(ofEach);
        }

        /**
         * Whether a map holds the key the lookup asks for, where the map is one a fold built by
         * filing under the key of each element of the lists of an outer list put end to end — or
         * null where it is not.
         *
         * <p>The map has an entry under the key where the key occurs among those elements: one
         * count ({@link NumericTerm.OccurrencesOfAKey}) at least one. The counter the entry holds
         * is read of the same count, so the lookup finding something and what it finds are of one
         * number ({@link #valueLookedUpUnderAKey}).
         */
        private Derivation acrossTheListsOfAFold(
                Denotation map, LawProposition.SomeElement<DeclaredArgument> some) {
            if (!some.holds()
                    || !(some.ofTheElement() instanceof LawProposition.Same<DeclaredArgument>(
                            LawSubject<DeclaredArgument> one, LawSubject<DeclaredArgument> other,
                            boolean alike))
                    || !alike
                    || !(one instanceof LawSubject.KeyOf<DeclaredArgument>(
                            DeclaredArgument entries))
                    || !entries.equals(some.container())
                    || !(other instanceof LawSubject.Argument<DeclaredArgument>(
                            DeclaredArgument asked))) {
                return null;
            }
            KeyedAccumulation filed = KeyedAccumulation.of(map.value(), map.at(), sides(),
                    blocksAt(map));
            NumericTerm.OccurrencesOfAKey occurrences = filed == null ? null
                    : occurrencesOfTheKeyAskedFor(map, filed, applied.argument(asked), reads);
            if (occurrences == null) {
                return null;
            }
            return new Derivation.SomeElementEqualToAKey(occurrences);
        }

        /**
         * That the container at {@code heldAt} holds something, where some element of it meeting
         * {@code element} has that as a part ({@link Derivation.SomeElementMeeting#asksWhetherItHoldsAnything}):
         * its size above nought, or a part nothing read where nothing measures its size, at
         * {@code over} read in {@code in}.
         */
        private Optional<Derivation> holdsSomething(DecisionSubject heldAt, Located located,
                                                    Proposition element, Core over,
                                                    InputReads in) {
            if (!Derivation.SomeElementMeeting.asksWhetherItHoldsAnything(heldAt, element)) {
                return Optional.empty();
            }
            DecisionAtom size = sizeOfSubject(heldAt, located.heldType());
            return Optional.of(size != null
                    ? leaf(new Derivation.SizeAboveNought(size),
                            askedOf(e, reads))
                    : unread(over, in, new WhyUnread.NoMeasureOfItsSize()));
        }

        /**
         * How the operation read here goes through the elements a statement about each of them,
         * {@code ofTheElement}, is about — some one of them meeting it, or how many do — as far as
         * that decides what it answers where what is stated of one may answer nothing
         * ({@link HowTheElementsAreAsked}).
         *
         * <p>Read off how the operation applies the closure the statement is of: to every element,
         * or to each in turn until it answers the way the statement says. In turn, the order is the
         * rows' only where {@code inTheRowsOrder}: the container is a list a row writes, each
         * element the one standing there, and nothing else in the bodies read reads the order a
         * list holds its elements in ({@link InputReads#orderLeftToTheRows}). A statement of
         * something besides what the closure answers, or about elements an operation kept
         * ({@code kept}), which it worked out of every element first, is not said.
         */
        private HowTheElementsAreAsked howItAsks(LawProposition<DeclaredArgument> ofTheElement,
                                                 boolean kept, boolean inTheRowsOrder) {
            if (kept
                    || !(ofTheElement instanceof LawProposition.Observed<DeclaredArgument>(
                            LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                                    DeclaredArgument named),
                            SideAnswered side))
                    || side.aspect() != AnswerAspect.TRUTH) {
                return HowTheElementsAreAsked.NOT_SAID;
            }
            Denotation closure = reads.denotes(applied.argument(named), read.rules().symbols(),
                    read.rules().newtypes());
            if (closure == null
                    || !(Core.withoutStanding(closure.value()) instanceof Core.Block block)) {
                return HowTheElementsAreAsked.NOT_SAID;
            }
            List<HowAClosureIsApplied> applying = closure.at().howItIsApplied(block);
            if (applying.size() != 1) {
                return HowTheElementsAreAsked.NOT_SAID;
            }
            return switch (applying.getFirst()) {
                case TO_EVERY_ELEMENT -> HowTheElementsAreAsked.EVERY_ONE;
                // In turn until the closure answers the way the statement is of: true for some
                // element holding it, false for some element failing it.
                case UNTIL_ONE_HOLDS, UNTIL_ONE_FAILS ->
                        (applying.getFirst() == HowAClosureIsApplied.UNTIL_ONE_HOLDS)
                                != side.holds() ? HowTheElementsAreAsked.NOT_SAID
                        : inTheRowsOrder
                                ? HowTheElementsAreAsked.UNTIL_ONE_MEETS_IT_IN_AN_ORDER_OF_THE_ROWS
                        : HowTheElementsAreAsked.UNTIL_ONE_MEETS_IT;
                case AT_MOST_ONE, TO_SOME -> HowTheElementsAreAsked.NOT_SAID;
            };
        }

        /**
         * Some piece of the string {@code located} holds the pieces of meeting {@code some}: what
         * is asked of one piece read of the piece of this statement, and then the string holding
         * a code point the pieces meeting that hold ({@link Derivation.SomePieceMeeting}) — where
         * that is all that was asked of the piece.
         *
         * <p>What else may be asked of a piece split at a separator is not what the string holds.
         * That it holds none, or how many, or that it is as long as something, turns on how the
         * separator stands in the string, and nothing of the input says that: it stops there. Of
         * a character, every code point the set holds, the string holding one is the string
         * holding anything, which is how long it is.
         *
         * <p>What the string holds is read as the statement it is about the string the call
         * parts, at that call ({@link Derivation.SomePieceMeeting#heldBy}): of the position it
         * stands at, or through what made it, as any argument of a call is read.
         */
        private Derivation somePiece(LawProposition.SomeElement<DeclaredArgument> some,
                                     Located located, Core over, InputReads in) {
            Pieces pieces = located.pieces();
            // Some of none of the pieces meets a statement never: the law that reads this applies
            // the quantifier to that, so none of them meeting it is true and every one of them is.
            if (pieces.window().isEmpty()) {
                return leaf(new Derivation.WrittenOut(false),
                        askedOf(e, reads));
            }
            if (partingOf(pieces) != null) {
                return unread(e, reads, new WhyUnread.TwoElementsOfOneContainer());
            }
            PieceWitness.Site site = siteOf(e);
            if (site == null) {
                return unread(e, reads, new WhyUnread.AtNoPosition(
                        WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            PieceWitness within = new PieceWitness(parting.size(), site);
            Derivation answered;
            try (Restore _ = parting.binding(pieces, within)) {
                answered = located.handed() == null
                        ? ofAnElement(some.container(), located.each(), some.ofTheElement())
                        : ofTheValue(some.container(), some.ofTheElement(), located.handed());
                answered = alsoWhatWasKept(answered, located.kept());
                // An element the closure writes under an arm exists where that arm is taken, and
                // that is read as the choice reads it, beside what is stated of the element.
                if (located.emitted() != null) {
                    answered = new Derivation.OfWhatWasKept(answered, List.of(
                            entering(located.emitted().choice().value(), located.emitted().at())
                                    .get(located.emitted().arm())));
                }
            }
            Proposition element = tried(answered);
            Derivation inALanguage = somePieceInALanguage(pieces, within, element, answered);
            if (inALanguage != null) {
                return inALanguage;
            }
            // Some piece being the same value as one of the input is that value being one of the
            // pieces of the window, which relates it to the string. What leaves the statement is
            // that, and never the piece, which the statement binds. It is said of the window it
            // is asked of: the pieces from a later index are the string's own pieces only where
            // it has that many, and that is the window's to say and not left out.
            Quantity.IsAmongThePieces among = valueBeingOneOfThePieces(element, within, pieces);
            if (among != null) {
                return leaf(new Derivation.SomePieceEqualling(answered, among),
                        askedOf(e, reads));
            }
            // And some element of a container being the same value as some piece is that element
            // being one of the pieces, which neither the pieces nor the container turn on.
            if (element instanceof Proposition.Some(DecisionSubject walked,
                    Proposition ofAnElement, boolean holds, var _) && holds
                    && elementBeingOneOfThePieces(ofAnElement, within, pieces)
                            instanceof AnElementAmongThePieces ofAnElementAmong) {
                return leaf(new Derivation.SomeElementEquallingSomePiece(walked, answered,
                        ofAnElementAmong.among(), ofAnElementAmong.present(), Optional.empty()),
                        askedOf(e, reads));
            }
            Derivation.SomeElementEquallingSomePiece elementInALanguage =
                    someElementBeingAPieceInALanguage(element, within, pieces, answered);
            if (elementInALanguage != null) {
                return leaf(elementInALanguage,
                        askedOf(e, reads));
            }
            // The pieces past the first few are not the string's own pieces, so what is said of
            // the string off all of them — which code points they hold — is not said of them.
            // Only which language they are in is, and which value one is.
            if (!pieces.window().startsAtTheFirst()) {
                return unread(over, in, new WhyUnread.AtNoPosition(
                        WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            CodePoints held = pieces.first() > 0 ? null
                    : Derivation.SomePieceMeeting.held(pieces.separator(), within.depth(),
                            element);
            if (held == null) {
                WhyUnread stopped = Proposition.firstStopIn(element);
                return unread(over, in, stopped != null ? stopped : new WhyUnread.AtNoPosition(
                        WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            AnOperationApplied split =
                    new AnOperationApplied(pieces.operation(), pieces.split().args());
            LawProposition<DeclaredArgument> holding =
                    Derivation.SomePieceMeeting.heldBy(pieces.operation(), held);
            Optional<Derivation> ofTheString = holding == null ? Optional.empty()
                    : Optional.of(new ALawRead(split, pieces.split(), pieces.at()).of(holding));
            // Met as a part of its own, as how many a container holds above nought is: it is a
            // statement about a number of the string, which is what a line is drawn on.
            return leaf(new Derivation.SomePieceMeeting(
                    callOf(pieces.operation(), split, pieces.at(), Set.of(pieces.parted().string())),
                    pieces.separator(), within.depth(), ofTheString, answered),
                    askedOf(e, reads));
        }

        /**
         * Some element of a container being the same value as some piece, and that piece being in
         * a language, as that element being one of the pieces and in that language — or null where
         * {@code element} is anything else.
         *
         * <p>The piece is the same value as the element, so what is held of the piece is held of
         * the element, and the element is a value of the input that a position stands for: the
         * language it is held to is a class of that position.
         */
        private Derivation.SomeElementEquallingSomePiece someElementBeingAPieceInALanguage(
                Proposition element, PieceWitness within, Pieces pieces, Derivation answered) {
            if (!(element instanceof Proposition.All(List<Proposition> parts, var _, var _))
                    || parts.size() != 2) {
                return null;
            }
            StringsLanguage language = null;
            Proposition.Some some = null;
            for (Proposition part : parts) {
                if (part instanceof Proposition.InTheStrings(
                        Proposition.InTheStrings.Strings.OfAPiece(PieceWitness of, var _),
                        StringsLanguage accepts, boolean inIt, var _)
                        && of.equals(within) && inIt && language == null) {
                    language = accepts;
                } else if (part instanceof Proposition.Some found && found.holds()
                        && some == null) {
                    some = found;
                }
            }
            if (language == null || some == null
                    || !(elementBeingOneOfThePieces(some.ofTheElement(), within, pieces)
                            instanceof AnElementAmongThePieces equalling)
                    || !(equalling.among().value() instanceof DecisionAtom.OfTheInput(
                            NumericTerm.ValueOf value, var _))) {
                return null;
            }
            return new Derivation.SomeElementEquallingSomePiece(some.container(), answered,
                    equalling.among(), equalling.present(),
                    Optional.of(new Derivation.SomeElementEquallingSomePiece.InALanguage(
                            value.subjectPath(), language)));
        }

        /**
         * Some piece of the window of the pieces meeting what is asked of it, where all that is
         * asked of a piece is that it is in a language ({@link Derivation.APieceInALanguage}) —
         * as the statement it is about the string those pieces are of, at the position it stands
         * at ({@link Derivation.SomePieceInALanguage}). Or null where something else is asked of
         * a piece, or the string stands at no position.
         *
         * <p>Whether some piece meets it or none does is the quantifier's, which the law that
         * reads this applies to what this concludes ({@link Derivation.ALawQuantifies}); so this
         * is always that some piece does. Some piece out of the language is the denial of every
         * piece being in it, which is the other language, and not the denial of some piece being
         * in it.
         */
        private Derivation somePieceInALanguage(Pieces pieces, PieceWitness within,
                                                Proposition element, Derivation answered) {
            if (pieces.separator().isEmpty()
                    || !(element instanceof Proposition.InTheStrings(
                            Proposition.InTheStrings.Strings.OfAPiece(PieceWitness of, var _),
                            StringsLanguage piece, boolean inIt, var _))
                    || !of.equals(within)
                    || !(subjectOf(pieces.split().args().get(pieces.parted().string().position()),
                            pieces.at()) instanceof DecisionSubject.AnInput(TermPath string,
                                    var _))) {
                return null;
            }
            // What the piece was held to is what the leaf that read it says, which is among the
            // steps this reading met.
            Derivation.APieceInALanguage held = null;
            for (Met each : left(null).parts()) {
                if (Derivation.readOff(each.step()) instanceof Derivation.APieceInALanguage read
                        && read.within().equals(within) && read.accepts().equals(piece)) {
                    held = read;
                    break;
                }
            }
            if (held == null) {
                throw new IllegalStateException(
                        "a piece in a language was read by a leaf of this reading: " + element);
            }
            PieceWindow window = pieces.window();
            int separator = pieces.separator().getAsInt();
            int from = (int) window.from();
            int until = window.until().isEmpty() ? StringsByTheirPieces.TO_THE_LAST
                    : (int) window.until().getAsLong();
            StringsLanguage language = new StringsLanguage(inIt
                    ? StringsByTheirPieces.someIn(piece.meaning(), separator, from, until)
                    : StringsByTheirPieces.everyIn(piece.meaning(), separator, from, until));
            Derivation.SomePieceInALanguage.Said says = new Derivation.SomePieceInALanguage.Said(
                    inIt, separator, held.operation(), held.written(), from,
                    until == StringsByTheirPieces.TO_THE_LAST ? OptionalInt.empty()
                            : OptionalInt.of(until));
            return leaf(new Derivation.SomePieceInALanguage(string, language, inIt, says,
                    answered), askedOf(e, reads));
        }

        /**
         * {@code ofTheElement} read of {@code element}, the element of {@code container}, which is
         * held one for each element of the container at {@code held} — or null where that
         * container is already quantified over: the element is what stands at the container's
         * element, so the same container quantified inside itself would name two elements one
         * subject.
         */
        private Derivation aboutAnElement(DeclaredArgument container, DecisionSubject held,
                                          ElementAt element,
                                          LawProposition<DeclaredArgument> ofTheElement) {
            if (quantifying.contains(held)) {
                return null;
            }
            try (Restore _ = quantifying.adding(held); Restore _ = inTheScopeOf(e, reads)) {
                return ofAnElement(container, element, ofTheElement);
            }
        }

        /** {@code ofTheElement} read of {@code element}, the element of {@code container}. */
        private Derivation ofAnElement(DeclaredArgument container, ElementAt element,
                                       LawProposition<DeclaredArgument> ofTheElement) {
            elements.put(container, element);
            try {
                return of(ofTheElement);
            } finally {
                elements.remove(container);
            }
        }

        /** As {@link #aboutAnElement}, of the element that is {@code value}
         *  ({@link #ofTheValue}). */
        private Derivation aboutTheValue(DeclaredArgument container, DecisionSubject held,
                                         LawProposition<DeclaredArgument> ofTheElement,
                                         Denotation value) {
            if (quantifying.contains(held)) {
                return null;
            }
            try (Restore _ = quantifying.adding(held); Restore _ = inTheScopeOf(e, reads)) {
                return ofTheValue(container, ofTheElement, value);
            }
        }


        /**
         * {@code answered}, what is stated of an element, together with what each operation that
         * kept the element kept it by states of it: the element is one of those it kept.
         */
        private Derivation alsoWhatWasKept(Derivation answered, List<Kept> kept) {
            return kept.isEmpty() ? answered
                    : new Derivation.OfWhatWasKept(answered, whatKept(kept));
        }

        /** Whether what {@code window} answers is shown to hold nothing, whatever the input is:
         *  {@code List.take(0, xs)} holds none. Where that is not shown, it may hold some. */
        private boolean holdsNothing(Denotation window) {
            return holdingSomething(window.value(), window.at()).concludes(Optional.empty())
                    instanceof Proposition.Always(boolean holds) && !holds;
        }

        /** What this call, which {@code said} is of, kept an element by, as the element is read. */
        private Derivation ofAnElementItKept(Kept.Said said) {
            LawNumber.HowManyMeet<DeclaredArgument> meeting = said.meeting();
            return said.handed() == null
                    ? ofAnElement(meeting.container(), said.each(), meeting.ofTheElement())
                    : ofTheValue(meeting.container(), meeting.ofTheElement(), said.handed());
        }

        /** How what each of {@code kept} kept its elements by was read, in their order. */
        private List<Derivation> whatKept(List<Kept> kept) {
            List<Derivation> by = new ArrayList<>();
            for (Kept one : kept) {
                switch (one) {
                    // What holds none of the elements it was handed holds none, so nothing is some
                    // element of it. Otherwise no row is asked for what no statement says, and the
                    // lines drawn on the elements are those of what is stated of them.
                    case Kept.Unsaid(Denotation window) -> by.add(holdsNothing(window)
                            ? new Derivation.WrittenOut(false)
                            : withoutRows(new Derivation.WrittenOut(true), unread(e, reads,
                                    new WhyUnread.AtNoPosition(
                                            WhyUnread.AtNoPosition.Place.CONTAINER))));
                    case Kept.Said said -> by.add(whatItKeptBy(said));
                }
            }
            return by;
        }

        /**
         * Every element of {@code container}, where they can all be written out: the values a list
         * was written with, or the pieces an operation put together of each element of such a list
         * — each occurrence with what it was kept by ({@link WrittenOutElements}).
         */
        private WrittenOutElements.Walked eachValue(Denotation container) {
            return WrittenOutElements.of(container, read.rules().symbols(),
                    read.rules().newtypes());
        }

        /** Some one of {@code occurrences} meeting what {@code some} says, each read where it is
         *  kept. */
        private Derivation someOf(LawProposition.SomeElement<DeclaredArgument> some,
                                  List<ReadMeaning.Occurrence> occurrences) {
            return switch (ofEachWrittenOut(some.container(), occurrences, some.ofTheElement())) {
                // In the order they were written, which is the one the operation goes in.
                case WrittenOutRead.Each(List<Derivation> each) ->
                        new Derivation.OverElementsWrittenOut(each, true, howItAsks(
                                some.ofTheElement(),
                                occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty()),
                                false));
                case WrittenOutRead.Stops(WhyUnread why) -> unread(e, reads, why);
            };
        }

        /**
         * The occurrences {@code each} holds on some row, each with the truths it is still kept by
         * ({@link KeptTruths}): one dropped on every row is no element, and nothing stated of it is
         * part of a statement about some element or of a count of them.
         */
        private List<ReadMeaning.Occurrence> there(WrittenOutElements.Walked.Each each) {
            return each.occurrencesWhere(KeptTruths.readIn(read));
        }

        /**
         * The position the elements of {@code container} stand at, and what each is there — or null
         * where they stand at none. Through every walk that answers one value for each element of
         * what it walks, each element is the step's answer on one there; and, where only whether
         * some element meets a statement is asked, through the walks that answer what a closure
         * made of every element and no more, as a set made of them does, each element is the step's
         * answer on some one there. Beneath each walk what was kept of the elements is read of the
         * elements the level it is at has.
         *
         * @param container where the container is standing, with what it is made of beneath the
         *                  operations that kept or reordered its elements read off already
         * @param kept      what those operations kept their elements by
         * @param counting  whether how many elements meet a statement is asked, which a set made
         *                  of what a closure answered does not say
         */
        private Located locate(Denotation container, Core over, InputReads in, List<Kept> kept,
                               boolean counting) {
            List<Kept> located = new ArrayList<>();
            List<Kept> pending = new ArrayList<>(kept);
            ElementAt outerEach = null;
            Denotation outerHanded = null;
            Denotation at = container;
            Core value = over;
            InputReads where = in;
            while (true) {
                DecisionSubject standing = subjectOf(value, where);
                if (standing != null) {
                    ElementAt each = new ElementAt.AtASubject(standing);
                    settle(pending, each, null, located);
                    Type heldType = Core.withoutStanding(value).type();
                    return outerEach == null
                            ? new Located(standing, heldType, each, null, located, null)
                            : new Located(standing, heldType, outerEach, outerHanded, located,
                                    null);
                }
                // The pieces of a string, each of which is one of the elements and no place a row
                // writes. Only whether some piece meets a statement is asked of them: how many of
                // the pieces do depends on how the separator stands in the string, which no number
                // of the input says.
                Pieces pieces = counting ? null : piecesInAWindow(at);
                if (pieces != null) {
                    ElementAt each = new ElementAt.APiece(pieces);
                    settle(pending, each, null, located);
                    return outerEach == null
                            ? new Located(null, null, each, null, located, pieces)
                            : new Located(null, null, outerEach, outerHanded, located, pieces);
                }
                AStep walk = stepBeneath(at, counting);
                // A map filed under the key of each element of a list: an entry is there for
                // some element of the list, so some entry is some element's. How many entries
                // meet a statement is not how many elements do — two elements of one key are one
                // entry — so only whether some one does is asked of them.
                if (walk == null && !counting) {
                    Located entries =
                            entriesOf(at, pending, located, outerEach, outerHanded, false);
                    if (entries != null) {
                        return entries;
                    }
                    // A map holding the elements of a list under their keys: an entry is one of
                    // the list's elements, the last of its key.
                    Located filed = filedElementsOf(at, pending, located, outerEach, outerHanded);
                    if (filed != null) {
                        return filed;
                    }
                    Located part = partOfAMap(at, pending, located, outerEach, outerHanded);
                    if (part != null) {
                        return part;
                    }
                }
                if (walk == null) {
                    Located emitting = counting || outerEach != null ? null
                            : emittingBeneath(at, pending, located);
                    if (emitting != null) {
                        return emitting;
                    }
                    Located inTheLists = counting
                            ? inTheListsOf(at, pending, located, outerEach, outerHanded) : null;
                    if (inTheLists != null) {
                        return inTheLists;
                    }
                    // What stands at no position may hold some of the elements of what does: they
                    // are those elements, and no more is known of them.
                    Beneath window = counting ? null : beneath(at, false, Through.SOME_OF_THEM);
                    if (window == null) {
                        return null;
                    }
                    pending.addAll(window.kept());
                    at = window.at();
                    value = at.value();
                    where = at.at();
                    continue;
                }
                Denotation step = walk.answer();
                ElementAt each = new ElementAt.AValue(step.value(), step.at());
                Denotation handed = walk.holdsTheAnswers() ? step : null;
                settle(pending, each, handed, located);
                if (outerEach == null) {
                    outerEach = each;
                    outerHanded = handed;
                }
                at = walk.walked();
                Beneath below = beneath(at, counting);
                if (below != null) {
                    pending.addAll(below.kept());
                    at = below.at();
                }
                value = at.value();
                where = at.at();
            }
        }

        /**
         * Where the elements of {@code container} stand, where it is the lists inside the elements
         * of another put end to end and its elements are theirs, with nothing made of one — or null
         * where it is not.
         */
        private Located inTheListsOf(Denotation container, List<Kept> pending,
                                     List<Kept> located, ElementAt outerEach,
                                     Denotation outerHanded) {
            if (!(container.at().occurrencesOf(container.value(),
                    List.of(OnePerElement.ReadOff.ITSELF),
                    Pullback.this::theListAKeepingCallKeepsSomeOf, read.rules().symbols(),
                    read.rules().newtypes())
                    instanceof InputReads.Occurrences.AcrossContainers every)
                    || !(every.reads().getFirst() instanceof InputReads.Occurrences.Read.At(
                            TermPath place, var _))
                    || !place.equals(place.containersHoldingIt().getLast().element())) {
                return null;
            }
            Quantity.Elements of = Pullback.elementsOf(every, place);
            if (of == null) {
                return null;
            }
            // What a call kept the elements of one of the lists by is said of them too.
            for (Denotation kept : every.keptBy()) {
                Kept law = keptByALaw(kept);
                if (law == null) {
                    return null;
                }
                pending.add(law);
            }
            return locatedIn(of, new ElementAt.AtASubject(of.container()), pending, located,
                    outerEach, outerHanded);
        }

        /** The elements {@code of}, one of them standing at {@code each} — or at what the walk
         *  above them answers, where one was met. */
        private Located locatedIn(Quantity.Elements of, ElementAt each,
                                  List<Kept> pending, List<Kept> located, ElementAt outerEach,
                                  Denotation outerHanded) {
            settle(pending, each, null, located);
            return new Located(of instanceof Quantity.Elements.OfAllInside(var outer, var _)
                    ? outer : null, of.container(), null, outerEach == null ? each : outerEach,
                    outerEach == null ? null : outerHanded, located, null, null);
        }

        /**
         * Where the elements of {@code container} stand, where it is the lists a closure answered
         * of each piece of a string put end to end, and the closure writes one element at most: in
         * the pieces, the statement about an element being about the element the closure writes
         * under the arm that writes it, beside that arm being taken ({@link Emitted}).
         *
         * <p>Only of a closure whose body is a choice with one arm writing one element and every
         * other writing none. Two arms writing, or an arm writing more than one, is a container
         * that is not read this way, since the element's existence would then turn on more than the
         * arm taken. And only of the pieces of a string, whose existence the statement of the arm
         * is read beside; every other reader of a located container takes the elements as they
         * are, without that.
         *
         * @return where the elements stand, or null where {@code container} is not so put together
         */
        private Located emittingBeneath(Denotation container, List<Kept> pending,
                                        List<Kept> located) {
            WrittenByOneArm written = writtenByOneArm(container, blockIn(container));
            if (written == null) {
                return null;
            }
            ElementBindings.PiecesOfEachElement assembled = written.assembled();
            Choice.Node chosen = written.choice();
            int writing = written.arm();
            Choice.Arm arm = chosen.choice().arms().get(writing);
            Core element = ((Core.ListLit) Core.withoutStanding(arm.answers())).elements()
                    .getFirst();
            Denotation walked = container.at().standing(assembled.walked(),
                    read.rules().symbols(), read.rules().newtypes());
            Beneath below = beneath(walked, false);
            Pieces pieces = piecesInAWindow(below == null ? walked : below.at());
            if (pieces == null) {
                return null;
            }
            ElementAt each = writtenUnder(element, arm, container.at());
            if (below != null) {
                pending.addAll(below.kept());
            }
            settle(pending, each, null, located);
            return new Located(null, null, null, each, null, located, pieces,
                    new Emitted(chosen, writing, container.at()));
        }

        /**
         * The walk {@code container} is the answer of: one value for each element of what it
         * walks, or — where how many elements meet a statement is not asked — what a closure made
         * of every element and no more, which a set made of its answers holds. Or null where it is
         * the answer of no walk.
         */
        private AStep stepBeneath(Denotation container, boolean counting) {
            ElementBindings.StepOnEachElement walk = aWalk(container);
            boolean holdsTheAnswers = false;
            if (walk == null && !counting) {
                walk = ElementBindings.stepHoldingTheAnswerOnEachElement(container.value(),
                        blockIn(container));
                holdsTheAnswers = walk != null;
            }
            return walk == null ? null : new AStep(
                    new Denotation(walk.step().body(), container.at()), walk.element(),
                    container.at().standing(walk.walked(), read.rules().symbols(),
                            read.rules().newtypes()),
                    holdsTheAnswers);
        }

        /**
         * The call, a pattern matched against one character of a string, as the character being
         * one of the code points the pattern accepts the string of alone ({@link
         * Derivation.ACharacterInAClass}) — or null where it is no such call: another predicate,
         * a subject that is not a character, or one of characters no statement about some
         * character being read is about.
         */
        Derivation aCharacterInAClass() {
            if (!(Core.withoutStanding(e) instanceof Core.PreservedCall call)
                    || !(call.settled() instanceof Core.KernelFact.StringMatches matches)
                    || !(call.operation() instanceof ValueName.Stdlib.Operation operation)) {
                return null;
            }
            StringPredicates predicate =
                    StringPredicates.of(read.rules().symbols().kernelOf(operation));
            Pieces piece = predicate == null ? null
                    : pieceThatIs(call.args().get(predicate.subject()), reads,
                            Pullback.this::piecesOf);
            PieceWitness within = piece == null ? null : partingOf(piece);
            return within == null || piece.separator().isPresent() ? null
                    : leaf(new Derivation.ACharacterInAClass(matches.meaning(), within.depth()),
                            e, reads);
        }

        /**
         * The call, a string predicate applied to a piece of a string parted at a code point, as
         * the piece being one of the strings the predicate holds of ({@link
         * Derivation.APieceInALanguage}) — or null where it is no such call: another operation, a
         * predicate whose text was not worked out, or a subject that is not a piece of the string
         * a statement about some piece being read is about.
         *
         * <p>What the predicate holds of is the table's to say ({@link StringPredicates#statedBy}),
         * the one reading of a rule about strings, so a predicate it learns is a predicate of the
         * pieces too. A piece of a window of the pieces counts: which pieces the statement is
         * about is the window's, and the language the piece is in is not changed by it.
         */
        Derivation aPieceInALanguage() {
            StringPredicates.Stated stated = acceptingStatement();
            if (stated == null
                    || !(stated.reading() instanceof StringPredicates.Reading.Accepting(
                            var accepts))
                    || !(stated.statement() instanceof PredicateStatement.Applying(
                            var operation, var written))) {
                return null;
            }
            Pieces piece = pieceThatIs(stated.subject(), reads, Pullback.this::piecesInAWindow);
            PieceWitness taken = piece == null ? null : partingOf(piece);
            if (piece == null || piece.separator().isEmpty()
                    || (taken == null && piece.window().isEmpty())) {
                return null;
            }
            // Where no statement about some piece is being read, the piece is the one a statement
            // about some piece would be about at the depth this is read at, as a comparison's is.
            PieceWitness within = taken != null ? taken
                    : witnessOfTheParameter(stated.subject(), reads);
            if (within == null) {
                return null;
            }
            return leaf(new Derivation.APieceInALanguage(new StringsLanguage(accepts), operation,
                    written, within, partedStringOf(piece)), e, reads);
        }

        /**
         * The call, a string predicate applied to the string a position of the input holds, as
         * that string being one of the strings the predicate holds of ({@link
         * Derivation.AStringInALanguage}) — or null where it is no such call: another operation,
         * a predicate whose text was not worked out, or a subject that stands at no position.
         *
         * <p>What the predicate holds of is the table's to say, as it is of a piece, so a
         * predicate it learns is a predicate of the string at a position too.
         */
        Derivation aStringInALanguage() {
            Derivation.AStringInALanguage held = stringInALanguage();
            // Only a string that is an element of a container being counted over is said here: a
            // string standing at a position of a row is a statement the decision reads of the row.
            return held != null && quantifying.stream().anyMatch(held::isAnElementOf)
                    ? leaf(held, e, reads) : null;
        }

        /**
         * The call as that string being one of the strings the predicate holds of, wherever the
         * string stands — or null where it is no such call.
         *
         * <p>What the call would be said as, which is not what a reading divides a position by
         * unless the string is an element being counted over ({@link #aStringInALanguage}).
         */
        Derivation.AStringInALanguage stringInALanguage() {
            StringPredicates.Stated stated = acceptingStatement();
            if (stated == null
                    || !(stated.reading() instanceof StringPredicates.Reading.Accepting(
                            var accepts))
                    || !(stated.statement() instanceof PredicateStatement.Applying(
                            var operation, var written))
                    || !(reads.pathOf(stated.subject(), read.rules().newtypes())
                            instanceof ValuesAt.At(TermPath at))) {
                return null;
            }
            return new Derivation.AStringInALanguage(at, new StringsLanguage(accepts), operation,
                    written);
        }

        /** What {@code e}, a string predicate applied, states and the strings it holds of. */
        private StringPredicates.Stated acceptingStatement() {
            return StringPredicates.statedBy(e, read.rules().symbols(),
                    text -> folded(text, reads).orElse(null) instanceof String written
                            ? written : null);
        }

        /**
         * Where the elements of {@code container} stand, where it lists the keys or the values of a
         * map standing at a position of the input: the container being the map, and each element
         * the place its keys or its values stand at. Null where it lists neither of a map there.
         */
        private Located partOfAMap(Denotation container, List<Kept> pending, List<Kept> located,
                                   ElementAt outerEach, Denotation outerHanded) {
            Denotation standing = container.at().standing(container.value(),
                    read.rules().symbols(), read.rules().newtypes());
            AnOperationApplied listing = AnOperationApplied.of(standing.value());
            BoundOperationFacts.Listed listed = listing == null ? null
                    : DefaultBoundOperationFacts.get().listsAPartOf(listing.operation());
            if (listed == null || listed.part() == MapPart.ENTRIES) {
                return null;
            }
            Denotation mapAt = new Denotation(listing.argument(listed.map()), standing.at());
            // A map made of another by operations that kept or reordered its entries, or held
            // some of them — or some of their keys, where the keys are what is listed.
            Beneath below = beneath(mapAt, false, listed.part() == MapPart.KEYS
                    ? Through.SOME_OF_THEM_OR_OF_THEIR_KEYS : Through.SOME_OF_THEM);
            DecisionSubject map = subjectOf(below == null ? mapAt : below.at());
            if (!(map instanceof DecisionSubject.AnInput)) {
                return null;
            }
            ElementAt each = listed.part() == MapPart.KEYS ? new ElementAt.AKey(map.key())
                    : new ElementAt.AtASubject(map);
            settle(pending, each, null, located);
            // What those operations kept the entries by is said of the entries of the map, whatever
            // part of it is listed.
            if (below != null) {
                settle(new ArrayList<>(below.kept()), new ElementAt.AtASubject(map), null,
                        located);
            }
            return outerEach == null ? new Located(map, null, each, null, located, null)
                    : new Located(map, null, outerEach, outerHanded, located, null);
        }

        /**
         * Where the entries of {@code container} stand, where it is a map filed under the key of
         * each element of a list holding something exactly where a container standing at a
         * position does ({@link InputReads#holdingSomethingWhere}) — or null where it is not.
         */
        private Located entriesOf(Denotation container, List<Kept> pending, List<Kept> located,
                                 ElementAt outerEach, Denotation outerHanded,
                                 boolean ofSeveralLists) {
            KeyedAccumulation filed = KeyedAccumulation.of(container.value(), container.at(),
                    sides(), blockIn(container));
            if (filed == null) {
                return null;
            }
            if (!(container.at().holdingSomethingWhere(filed.walked(),
                    read.rules().symbols(), read.rules().newtypes())
                    instanceof ValuesHeld.At(TermPath held))) {
                return entriesOfWhatWasKept(container, filed, pending, located, outerEach,
                        outerHanded, ofSeveralLists);
            }
            // The key stands where the walk's elements were given it: a place of the element
            // itself, or of a part of what a map built of each element.
            ElementAt each = new ElementAt.AnEntry(whereFiled(container, filed)
                    instanceof WhereFiled where ? new DecisionSubject.AnInput(where.key()) : null);
            settle(pending, each, null, located);
            DecisionSubject heldAt = new DecisionSubject.AnInput(held);
            return outerEach == null ? new Located(heldAt, null, each, null, located, null)
                    : new Located(heldAt, null, outerEach, outerHanded, located, null);
        }

        /**
         * Where the entries of {@code container} stand, where it is a map filed under the key of
         * each element of a list made of a position's elements by operations that keep the ones
         * meeting a statement, put them in another order, or answer one value for each — or null
         * where it is not.
         *
         * <p>An entry is there for some element the list holds, which is made of an element of the
         * position meeting what it was kept by, so some entry is some such element's, and the key
         * it is filed under is the key that element has. A statement a call kept them by is read
         * of the elements the call was handed, which stand at places of the position's elements
         * however a map beneath it got them there.
         */
        private Located entriesOfWhatWasKept(Denotation container, KeyedAccumulation filed,
                                             List<Kept> pending, List<Kept> located,
                                             ElementAt outerEach, Denotation outerHanded,
                                             boolean ofSeveralLists) {
            // Where the entries are does not turn on the key being read: an entry is some kept
            // element's, whatever key it was filed under, and the walk is the same with no read.
            OnePerElement.ReadOff key = readOff(container, filed, filed.key());
            InputReads.Occurrences every =
                    occurrencesOf(container, filed, key == null ? List.of() : List.of(key));
            TermPath keyAt = (every != null && !every.reads().isEmpty() && every.reads().getFirst()
                    instanceof InputReads.Occurrences.Read.At(TermPath at, var _)) ? at : null;
            if (every == null || (every instanceof InputReads.Occurrences.AcrossContainers
                    && (!ofSeveralLists || keyAt == null))) {
                return null;
            }
            Quantity.Elements of = Pullback.elementsOf(every, keyAt);
            if (of == null) {
                return null;
            }
            List<Kept> keptBy = new ArrayList<>();
            for (Denotation each : every.keptBy()) {
                Kept law = keptByALaw(each);
                if (law == null) {
                    return null;
                }
                keptBy.add(law);
            }
            settle(keptBy, new ElementAt.AtASubject(of.container()), null, located);
            return locatedIn(of, new ElementAt.AnEntry(
                    keyAt == null ? null : new DecisionSubject.AnInput(keyAt)), pending, located,
                    outerEach, outerHanded);
        }

        /**
         * Where the entries of {@code container} stand, where it is a map holding each element of a
         * list standing at a position under the key a closure makes of it ({@link AnIndexedMap})
         * — or null where it is not. Only whether some entry meets a statement is asked of them:
         * how many do is not how many elements do, since of two elements of one key one is an
         * entry.
         */
        private Located filedElementsOf(Denotation container, List<Kept> pending,
                                        List<Kept> located, ElementAt outerEach,
                                        Denotation outerHanded) {
            AnIndexedMap indexed = AnIndexedMap.of(container.value(), blockIn(container));
            if (indexed == null) {
                return null;
            }
            Denotation walked = container.at().standing(indexed.walked(),
                    read.rules().symbols(), read.rules().newtypes());
            DecisionSubject heldAt = subjectOf(walked);
            if (heldAt == null) {
                return null;
            }
            ElementAt each = new ElementAt.AFiledElement(heldAt, indexed.key(),
                    ElementsKeptApart.keysMayRepeat(walked.value(), indexed.key(),
                            read.ruleReading()));
            settle(pending, each, null, located);
            return outerEach == null ? new Located(heldAt, null, each, null, located, null)
                    : new Located(heldAt, null, outerEach, outerHanded, located, null);
        }

        /** What was kept at one level of a container, as the elements of that level are read. */
        private static void settle(List<Kept> pending, ElementAt each, Denotation handed,
                                   List<Kept> into) {
            pending.forEach(one -> into.add(switch (one) {
                case Kept.Said said -> new Kept.Said(said.by(), said.meeting(), each, handed);
                case Kept.Unsaid unsaid -> unsaid;
            }));
            pending.clear();
        }

        /** The walk {@code container} is the answer of, one value for each element of what it
         *  walks, or null where it is none ({@link ElementBindings#stepAnsweredOnEachElement}). */
        private ElementBindings.StepOnEachElement aWalk(Denotation container) {
            return ElementBindings.stepAnsweredOnEachElement(container.value(),
                    blockIn(container));
        }

        /** The block a closure is, read where {@code container} stands. */
        private Function<Core, Core.Block> blockIn(Denotation container) {
            return blocksAt(container);
        }

        /**
         * {@code law} read of the element that is {@code value}, where the closure it names is
         * handed that value: what the closure answers is its answer on that application, and the
         * element is the value. For a container whose elements stand for no parameter of the
         * closure, which is every element of a set made of what a closure answered.
         */
        private Derivation ofTheValue(DeclaredArgument container,
                                      LawProposition<DeclaredArgument> law, Denotation value) {
            DeclaredArgument named = closureIn(law);
            elements.put(container, new ElementAt.AValue(value.value(), value.at()));
            InputReads outer = application;
            try {
                if (named != null) {
                    Denotation closure = reads.denotes(applied.argument(named),
                            read.rules().symbols(), read.rules().newtypes());
                    if (!(Core.withoutStanding(closure.value()) instanceof Core.Block block)) {
                        return unread(e, reads, aClosureNotMet());
                    }
                    InputReads handing = handing(container, named, closure, block, value);
                    if (handing == null) {
                        return unread(e, reads, aClosureNotMet());
                    }
                    application = handing;
                }
                return of(law);
            } finally {
                elements.remove(container);
                application = outer;
            }
        }

        /**
         * Where {@code block}, which {@code closure} is and the operation is handed at
         * {@code named}, is read on the application handing it {@code value}, an element of what is
         * at {@code container}: the parameter the operation hands the element on is that value, so
         * a statement of the element and one of what the closure answers are of the same value.
         * Null where it hands the closure no element of that container.
         */
        private InputReads handing(DeclaredArgument container, DeclaredArgument named,
                                   Denotation closure, Core.Block block, Denotation value) {
            BindingId element = applied.parameterHandedAnElement(container, named, block);
            return element == null ? null
                    : closure.at().handing(element, value, read.rules().newtypes());
        }

        /**
         * {@code law} read on each of {@code applications} of the closure it names.
         *
         * <p>What a law says of the applications is the same at every reading of the comparison
         * that differs only in what the applications on the way to it handed to names it does not
         * read, as a sum is ({@link Pullback#sumOfWrittenOut}). Such a reading is taken again
         * and costs no reading; the first one is charged for what it made.
         */
        private WrittenOutRead onEachApplication(List<InputReads.Applications.Made> applications,
                                                 LawProposition<DeclaredArgument> law) {
            if (application != null) {
                return onEachApplicationAfresh(applications, law);
            }
            return sharedApplications.shared(e, reads,
                    new ApplicationsKey(law, applications, elements),
                    () -> onEachApplicationAfresh(applications, law),
                    read -> read instanceof WrittenOutRead.Each(List<Derivation> each)
                            && each.stream().allMatch(Pullback.this::readToTheEnd));
        }

        private WrittenOutRead onEachApplicationAfresh(
                List<InputReads.Applications.Made> applications,
                LawProposition<DeclaredArgument> law) {
            WhyUnread past = made(applications.size());
            if (past != null) {
                return new WrittenOutRead.Stops(past);
            }
            List<Derivation> ofEach = new ArrayList<>();
            InputReads outer = application;
            try {
                for (InputReads.Applications.Made one : applications) {
                    application = one.reads();
                    ofEach.add(whereItIsKept(of(law), one.keptWhere()));
                }
            } finally {
                application = outer;
            }
            return new WrittenOutRead.Each(ofEach);
        }

        /**
         * {@code law} read of each of {@code occurrences}, the elements of the container
         * {@code container}: of the value itself where the law names the element, of what the
         * closure states on the application that hands it that value where the law names what the
         * closure answers, and of both together, on that application, where it names both — each
         * together with what its occurrence is still kept by.
         *
         * @param occurrences the ones there on some row ({@link #there})
         */
        private WrittenOutRead ofEachWrittenOut(DeclaredArgument container,
                                                List<ReadMeaning.Occurrence> occurrences,
                                                LawProposition<DeclaredArgument> law) {
            if (occurrences.isEmpty()) {
                return new WrittenOutRead.Each(List.of());
            }
            DeclaredArgument named = closureIn(law);
            if (named == null) {
                WhyUnread past = occurrences.size() > readings()
                        ? WhyUnread.pastTheReadings() : made(occurrences.size());
                if (past != null) {
                    return new WrittenOutRead.Stops(past);
                }
                List<Derivation> ofEach = new ArrayList<>();
                for (ReadMeaning.Occurrence occurrence : occurrences) {
                    Denotation value = occurrence.value();
                    elements.put(container, new ElementAt.AValue(value.value(), value.at()));
                    try {
                        ofEach.add(whereItIsKept(of(law), occurrence.keptWhere()));
                    } finally {
                        elements.remove(container);
                    }
                }
                return new WrittenOutRead.Each(ofEach);
            }
            Denotation closure = reads.denotes(applied.argument(named), read.rules().symbols(),
                    read.rules().newtypes());
            if (!(Core.withoutStanding(closure.value()) instanceof Core.Block block)) {
                return new WrittenOutRead.Stops(aClosureNotMet());
            }
            if (namesTheElement(law, container)) {
                return onTheApplicationHandingEach(container, occurrences, closure, block, law);
            }
            // What the closure states on each application a run may make, where which it makes is
            // not said as much as where it is — each where the element it is handed is kept.
            List<InputReads.Applications.Made> applications;
            switch (applicationsOf(block, closure.at(), read)) {
                case InputReads.Applications.Each(var each, var _) -> applications = each;
                case InputReads.Applications.Unsaid(var each) -> applications = each;
                case InputReads.Applications.NoneHanded _ -> applications =
                        List.of(new InputReads.Applications.Made(closure.at(), List.of(),
                                Optional.empty()));
                // Applied to nothing, so nothing it states is part of what is read.
                case InputReads.Applications.NoneMade _ -> applications = List.of();
                case InputReads.Applications.MoreThanAreRead _ -> {
                    return new WrittenOutRead.Stops(WhyUnread.pastTheReadings());
                }
                case InputReads.Applications.PastWhatIsWrittenOut _ -> {
                    return new WrittenOutRead.Stops(
                            new WhyUnread.MoreElementsThanAreWrittenOut());
                }
            }
            return onEachApplication(applications, law);
        }

        /**
         * {@code law}, naming both an element of {@code container} and what {@code block}, the
         * closure, answers, read of each of {@code occurrences}: the element that value, and the
         * closure on the application that hands it that value — the two paired, as the law pairs
         * them, and together with what the occurrence was kept by.
         */
        private WrittenOutRead onTheApplicationHandingEach(DeclaredArgument container,
                                                           List<ReadMeaning.Occurrence> occurrences,
                                                           Denotation closure, Core.Block block,
                                                           LawProposition<DeclaredArgument> law) {
            WhyUnread past = splitInto(reads, occurrences.size(),
                    valuesOf(closure, occurrences));
            if (past != null) {
                return new WrittenOutRead.Stops(past);
            }
            List<Derivation> ofEach = new ArrayList<>();
            InputReads outer = application;
            try {
                for (ReadMeaning.Occurrence occurrence : occurrences) {
                    Denotation value = occurrence.value();
                    InputReads handing = handing(container, closureIn(law), closure, block, value);
                    if (handing == null) {
                        return new WrittenOutRead.Stops(aClosureNotMet());
                    }
                    elements.put(container, new ElementAt.AValue(value.value(), value.at()));
                    application = handing;
                    ofEach.add(whereItIsKept(of(law), occurrence.keptWhere()));
                }
            } finally {
                elements.remove(container);
                application = outer;
            }
            return new WrittenOutRead.Each(ofEach);
        }


        /**
         * {@code form states 0}, over numbers of the arguments, read as a relation over the
         * quantities a condition is read over — where every count read for it is a number
         * ({@link #answering}), whichever way it is read: a count a case of a size is read at
         * among them.
         */
        @Override
        public Derivation compared(LawProposition.Compared<DeclaredArgument> compared) {
            return answering.during(new Ledger.OfEntries<>(),
                    () -> whereItsCountsAnswer(comparedWhereItsCountsAre(compared)));
        }

        private Derivation comparedWhereItsCountsAre(
                LawProposition.Compared<DeclaredArgument> compared) {
            Derivation kept = whereAnOperationKeepsIt(compared);
            if (kept != null) {
                return kept;
            }
            Derivation inEachArm = inEachArmOfTheElement(compared);
            if (inEachArm != null) {
                return inEachArm;
            }
            LinearForm<LawNumber<DeclaredArgument>> form = compared.form();
            // An argument chosen by cases is compared on each of them, as a comparison the source
            // wrote is ({@link #throughWhatItStopsAt}).
            List<Weighed> numbers = new ArrayList<>();
            Map<LawNumber<DeclaredArgument>, ExactRatio> others = new LinkedHashMap<>();
            form.coefs().forEach((number, by) -> {
                if (number instanceof LawNumber.AnArgument<DeclaredArgument>(DeclaredArgument at)) {
                    numbers.add(new Weighed(new Denotation(applied.argument(at), reads), by));
                } else {
                    others.put(number, by);
                }
            });
            // The numbers that are no values are read apart from the reading this comparison is
            // read in, which reads them again.
            Inside inside = aWayIn(numbers, () -> others.isEmpty() ? nothingElse()
                    : inAComparisonsScope(false,
                            () -> number(new LinearForm<>(ExactRatio.ZERO, others))),
                    () -> others.keySet().stream().anyMatch(number -> number
                            instanceof LawNumber.SizeOf<DeclaredArgument>(
                                    LawSubject.Argument<DeclaredArgument>(DeclaredArgument at))
                            && keptByTruths(new Denotation(applied.argument(at), reads)) != null));
            if (inside != null) {
                return goingIn(inside, reads, new Denotation(e, reads), fixed(e, reads),
                        taking -> new ALawRead(this, taking.apply(reads)).compared(compared));
            }
            // And on each case of how many an argument holds, or a number an argument is takes,
            // where which number that is turns on how the arguments of what made it stand.
            for (LawNumber<DeclaredArgument> number : form.coefs().keySet()) {
                SizedByCases sized = switch (number) {
                    case LawNumber.AnArgument<DeclaredArgument>(DeclaredArgument at) ->
                            measuredByCases(new Denotation(applied.argument(at), reads));
                    case LawNumber.SizeOf<DeclaredArgument>(
                            LawSubject.Argument<DeclaredArgument>(DeclaredArgument at)) ->
                            notInACase(sizedByCases(applied.argument(at), reads));
                    // An element that is a value written out is that value, sized as it is.
                    case LawNumber.SizeOf<DeclaredArgument>(
                            LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at)) ->
                            elements.get(at) instanceof ElementAt.AValue(
                                    Core value, InputReads in)
                                    ? notInACase(sizedByCases(value, in)) : null;
                    case LawNumber.SizeOf<DeclaredArgument> _,
                         LawNumber.CodePointsOf<DeclaredArgument> _,
                         LawNumber.HowManyMeet<DeclaredArgument> _,
                         LawNumber.HowManyDifferent<DeclaredArgument> _,
                         LawNumber.SumOver<DeclaredArgument> _ -> null;
                };
                if (sized != null) {
                    return inEachCaseOf(sized, new Denotation(e, reads),
                            () -> compared(compared));
                }
            }
            // And on each arm of a container chosen by cases, which holds as many as that arm
            // answers: a helper answering a list written out in each arm of an if holds a number
            // of its own in each.
            for (LawNumber<DeclaredArgument> number : form.coefs().keySet()) {
                if (number instanceof LawNumber.SizeOf<DeclaredArgument>(
                        LawSubject.Argument<DeclaredArgument>(DeclaredArgument at))
                        && aChoiceAt(new Denotation(applied.argument(at), reads))
                                instanceof Inside.AChoice chosen) {
                    return goingIn(chosen, reads, new Denotation(e, reads), fixed(e, reads),
                            taking -> new ALawRead(this, taking.apply(reads)).compared(compared));
                }
            }
            Ledger.Keyed<Quantity, Derivation.AComparisonRead.Counted> counts =
                    new Ledger.Keyed<>();
            Ledger.OfEntries<Derivation.AComparisonRead.Counted> settledAlike =
                    new Ledger.OfEntries<>();
            try (Restore _ = counting.set(counts); Restore _ = alike.set(settledAlike)) {
                return switch (numbers(form)) {
                    case Numbers.NotRead(WhyUnread why) ->
                            leaf(new Derivation.Stopped(why, fixed(e, reads)), e, reads);
                    case Numbers.EachNumber(Map<LawNumber<?>, LinearForm<Quantity>> each) ->
                            leaf(Derivation.ALawComparison.of(compared, each, counts.view(),
                                    List.copyOf(settledAlike.view())), e, reads);
                };
            }
        }

        /**
         * {@code compared}, which says only whether a string holds a code point of a class, read
         * as the same statement of what the operation that answered the string was handed, where
         * that operation keeps whether it holds one ({@link Derivation.WhereAnOperationKeepsIt}) —
         * or null where it says more, or the string is no such answer.
         */
        private Derivation whereAnOperationKeepsIt(
                LawProposition.Compared<DeclaredArgument> compared) {
            CodePointClass counted = Derivation.WhereAnOperationKeepsIt.whetherItHoldsOne(compared);
            if (counted == null) {
                return null;
            }
            Map.Entry<LawNumber<DeclaredArgument>, ExactRatio> only =
                    compared.form().coefs().entrySet().iterator().next();
            if (!(only.getKey() instanceof LawNumber.CodePointsOf<DeclaredArgument>(
                    LawSubject.Argument<DeclaredArgument>(DeclaredArgument at), var _))) {
                return null;
            }
            Denotation string = reads.standing(applied.argument(at), read.rules().symbols(),
                    read.rules().newtypes());
            AnOperationApplied made = AnOperationApplied.of(string.value());
            if (made == null || !(DefaultBoundOperationFacts.get()
                    .keepsWhetherItHoldsACodePointOf(made.operation())
                    instanceof BoundOperationFacts.KeptCodePoints kept)
                    || !kept.counted().equals(counted)) {
                return null;
            }
            return new Derivation.WhereAnOperationKeepsIt(compared, made.operation(),
                    new ALawRead(made, string.value(), string.at()).of(
                            Derivation.WhereAnOperationKeepsIt.saidOfWhatItWasHanded(compared,
                                    kept)));
        }

        /**
         * {@code compared} in each arm of the choice an element it numbers is, where that element
         * is a value chosen by a fork — an {@code if} or a {@code match} a closure answered with:
         * in each arm the element is the value that arm answers, and the comparison is read of
         * that. Null where no element it numbers is such a value.
         */
        private Derivation inEachArmOfTheElement(
                LawProposition.Compared<DeclaredArgument> compared) {
            for (LawNumber<DeclaredArgument> number : compared.form().coefs().keySet()) {
                DeclaredArgument container = switch (number) {
                    case LawNumber.CodePointsOf<DeclaredArgument>(
                            LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at), var _) ->
                            at;
                    case LawNumber.SizeOf<DeclaredArgument>(
                            LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at)) -> at;
                    default -> null;
                };
                if (container == null || !(elements.get(container) instanceof ElementAt.AValue(
                        Core value, InputReads in))) {
                    continue;
                }
                Denotation stands = in.standing(value, read.rules().symbols(),
                        read.rules().newtypes());
                switch (Core.withoutStanding(stands.value())) {
                    case Core.If iff -> {
                        return madeBy(iff, new Derivation.IfThenElse(
                                observe(iff.cond(), AnswerAspect.TRUTH, stands.at()),
                                asTheElement(container, iff.then(), stands.at(), compared),
                                asTheElement(container, iff.els(), stands.at(), compared)));
                    }
                    case Core.Match match -> {
                        return madeBy(match, armsOfAMatch(match, stands.at(), (body, inside) ->
                                asTheElement(container, body, inside, compared)));
                    }
                    default -> { }
                }
            }
            return null;
        }

        /** {@code compared} read where the element of {@code container} is {@code value}. */
        private Derivation asTheElement(DeclaredArgument container, Core value, InputReads in,
                                        LawProposition.Compared<DeclaredArgument> compared) {
            ElementAt was = elements.put(container, new ElementAt.AValue(value, in));
            try {
                return compared(compared);
            } finally {
                elements.put(container, was);
            }
        }


        /** The argument a number of a law is of. */
        private static DeclaredArgument argumentOf(LawNumber<DeclaredArgument> number) {
            return switch (number) {
                case LawNumber.AnArgument<DeclaredArgument>(DeclaredArgument at) -> at;
                case LawNumber.SizeOf<DeclaredArgument>(LawSubject<DeclaredArgument> of) ->
                        argumentOf(of);
                case LawNumber.CodePointsOf<DeclaredArgument>(
                        LawSubject<DeclaredArgument> of, var _) -> argumentOf(of);
                case LawNumber.HowManyMeet<DeclaredArgument>(DeclaredArgument at, var _) -> at;
                case LawNumber.HowManyDifferent<DeclaredArgument>(DeclaredArgument at, var _) -> at;
                case LawNumber.SumOver<DeclaredArgument>(DeclaredArgument at, var _) -> at;
            };
        }

        /** The argument a subject of a law is of. */
        private static DeclaredArgument argumentOf(LawSubject<DeclaredArgument> of) {
            return switch (of) {
                case LawSubject.Argument<DeclaredArgument>(DeclaredArgument at) -> at;
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at) -> at;
                case LawSubject.WhatTheClosureAnswers<DeclaredArgument>(DeclaredArgument at) -> at;
                case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument at) -> at;
                case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(of);
            };
        }

        /** What of its argument a number of a law is, in the order the kinds are declared in. */
        private static int whatOfIt(LawNumber<DeclaredArgument> number) {
            return switch (number) {
                case LawNumber.AnArgument<DeclaredArgument> _ -> 0;
                case LawNumber.SizeOf<DeclaredArgument>(LawSubject<DeclaredArgument> of) ->
                        switch (of) {
                            case LawSubject.Argument<DeclaredArgument> _ -> 1;
                            case LawSubject.ElementOf<DeclaredArgument> _ -> 2;
                            case LawSubject.WhatTheClosureAnswers<DeclaredArgument> _ -> 3;
                            case LawSubject.KeyOf<DeclaredArgument> _ -> 4;
                            case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(of);
                        };
                case LawNumber.HowManyMeet<DeclaredArgument> _ -> 5;
                case LawNumber.HowManyDifferent<DeclaredArgument> _ -> 6;
                case LawNumber.SumOver<DeclaredArgument> _ -> 7;
                case LawNumber.CodePointsOf<DeclaredArgument> _ -> 8;
            };
        }

        /**
         * {@code form}, a number of the arguments, as a form over the quantities a condition is
         * read over: the law's form over what each of its numbers was read as, worked out where
         * a law's comparison is ({@link Derivation.ALawComparison#formOf}).
         */
        Sized number(LinearForm<LawNumber<DeclaredArgument>> form) {
            return switch (numbers(form)) {
                case Numbers.NotRead(WhyUnread why) -> new Sized.NotSized(why);
                case Numbers.EachNumber(var each) ->
                        switch (Derivation.ALawComparison.formOf(form, each)) {
                            case ExactAnswer.Held<LinearForm<Quantity>>(var held) ->
                                    new Sized.AsAForm(held);
                            case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) ->
                                    new Sized.NotSized(new WhyUnread.ANumberNotHeld(why));
                        };
            };
        }

        /**
         * What each number {@code form} names was read as, or why one was not — or why the form
         * over them is not held. Walked by the argument each number is of, and then by what of it
         * the number is, so that where two numbers have no form, which one the law is said to stop
         * at is the law's and not the order a map keeps its numbers in.
         */
        private Numbers numbers(LinearForm<LawNumber<DeclaredArgument>> form) {
            List<LawNumber<DeclaredArgument>> inOrder = new ArrayList<>(form.coefs().keySet());
            inOrder.sort(Comparator.comparingInt(
                            (LawNumber<DeclaredArgument> each) -> argumentOf(each).position())
                    .thenComparingInt(ALawRead::whatOfIt));
            Map<LawNumber<?>, LinearForm<Quantity>> out = new LinkedHashMap<>();
            for (LawNumber<DeclaredArgument> number : inOrder) {
                switch (LawAtACall.number(number, this)) {
                    case Sized.AsAForm(LinearForm<Quantity> each) -> out.put(number, each);
                    case Sized.NotSized(WhyUnread why) -> {
                        return new Numbers.NotRead(why);
                    }
                }
            }
            return Derivation.ALawComparison.formOf(form, out)
                    instanceof ExactAnswer.Unheld<LinearForm<Quantity>>(var why)
                    ? new Numbers.NotRead(new WhyUnread.ANumberNotHeld(why))
                    : new Numbers.EachNumber(out);
        }

        private Sized atom(LawNumber<DeclaredArgument> number) {
            return switch (number) {
                case LawNumber.AnArgument<DeclaredArgument>(DeclaredArgument at) ->
                        switch (AffineForms.outcome(applied.argument(at), reads, quantities())) {
                            case AffineForms.Outcome.Composed<Quantity, InputReads>(var form) ->
                                    new Sized.AsAForm(form);
                            case AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped ->
                                    new Sized.NotSized(noFormOf(stopped));
                        };
                case LawNumber.SizeOf<DeclaredArgument>(LawSubject<DeclaredArgument> of) ->
                        switch (of) {
                            case LawSubject.Argument<DeclaredArgument>(DeclaredArgument at) ->
                                    sizeOf(applied.argument(at), reads);
                            case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument at) ->
                                    switch (elements.get(at)) {
                                        case ElementAt.AValue(Core value, InputReads in) ->
                                                sizeOf(value, in);
                                        case ElementAt.AtASubject(DecisionSubject container) ->
                                                sizedAt(container.element());
                                        case ElementAt.AFiledElement(DecisionSubject list,
                                                                     Core.Block _, boolean _) ->
                                                sizedAt(list.element());
                                        case ElementAt.AKey(DecisionSubject key) -> sizedAt(key);
                                        case ElementAt.APiece _, ElementAt.AnEntry _,
                                             ElementAt.OfAnAnswerEveryElementOfWhichIs _ ->
                                                new Sized.NotSized(new WhyUnread.AtNoPosition(
                                                        WhyUnread.AtNoPosition.Place.SUBJECT));
                                    };
                            case LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                                    DeclaredArgument at) -> {
                                Denotation answered = whatTheClosureAnswers(at);
                                yield answered != null ? sizeOf(answered.value(), answered.at())
                                        : new Sized.NotSized(aClosureNotMet());
                            }
                            case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument at) -> {
                                DecisionSubject key = keyAt(at);
                                yield key != null ? sizedAt(key) : new Sized.NotSized(
                                        new WhyUnread.AtNoPosition(
                                                WhyUnread.AtNoPosition.Place.SUBJECT));
                            }
                            case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(of);
                        };
                case LawNumber.CodePointsOf<DeclaredArgument>(
                        LawSubject<DeclaredArgument> of, CodePointClass counted) ->
                        codePointsOf(of, counted);
                case LawNumber.HowManyMeet<DeclaredArgument> counted -> count(counted);
                case LawNumber.HowManyDifferent<DeclaredArgument>(DeclaredArgument at,
                                                                  var ofTheElement) ->
                        different(at, ofTheElement);
                case LawNumber.SumOver<DeclaredArgument>(DeclaredArgument at, var ofTheElement) ->
                        sumOver(at, ofTheElement);
            };
        }

        /**
         * How many of the code points of the string {@code of} names are in {@code counted}, where
         * the string stands at a position of the input.
         *
         * <p>A number of that position and no other: the string's own length is a second one, and
         * a rule over both is one over two numbers of one place.
         */
        private Sized codePointsOf(LawSubject<DeclaredArgument> of, CodePointClass counted) {
            // A value the element is is read as itself, where it was given.
            if (of instanceof LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument container)
                    && elements.get(container) instanceof ElementAt.AValue(Core value,
                                                                          InputReads in)) {
                return codePointsOfTheValue(value, in, counted);
            }
            if (of instanceof LawSubject.Argument<DeclaredArgument>(DeclaredArgument argument)) {
                return codePointsOfTheValue(applied.argument(argument), reads, counted);
            }
            TermPath at = switch (of) {
                case LawSubject.ElementOf<DeclaredArgument>(DeclaredArgument container) ->
                        elements.get(container) instanceof ElementAt.AtASubject(
                                DecisionSubject.AnInput(TermPath held, var _))
                                ? held.element() : null;
                case LawSubject.KeyOf<DeclaredArgument>(DeclaredArgument container) ->
                        keyAt(container) instanceof DecisionSubject.AnInput(TermPath key, var _)
                                ? key : null;
                case LawSubject.Argument<DeclaredArgument> _,
                     LawSubject.WhatTheClosureAnswers<DeclaredArgument> _ -> null;
                case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(of);
            };
            if (at == null) {
                // A piece of a string a split left stands at no position, and its count is the
                // one of a piece: what the statement about some piece it is read inside comes to
                // for the string is that statement's to say ({@link #somePiece}).
                return of instanceof LawSubject.ElementOf<DeclaredArgument>(
                        DeclaredArgument container)
                        && elements.get(container) instanceof ElementAt.APiece(Pieces pieces)
                        ? codePointsOfAPiece(pieces, counted)
                        : new Sized.NotSized(new WhyUnread.AtNoPosition(
                                WhyUnread.AtNoPosition.Place.SUBJECT));
            }
            return codePointsAt(at, counted, CaseMapping.NONE);
        }

        /**
         * How many of the code points of a piece of {@code pieces} are in {@code counted}: of the
         * piece the statement about some one of them being read is about — and of none where no
         * such statement is being read.
         */
        private Sized codePointsOfAPiece(Pieces pieces, CodePointClass counted) {
            PieceWitness within = partingOf(pieces);
            return within == null
                    ? new Sized.NotSized(new WhyUnread.AtNoPosition(
                            WhyUnread.AtNoPosition.Place.SUBJECT))
                    : new Sized.AsAForm(LinearForm.atom(
                            new Quantity.CodePointsOfAPiece(counted, within.depth())));
        }

        /**
         * How many of the code points of {@code value}, read in {@code in}, are in
         * {@code counted}: of the string at a position, where it stands at one; as many as are,
         * of a string written out; and of a piece, where it is one ({@link #somePiece}). Where it is
         * what an operation answered and none of those, the reason names the operation.
         */
        private Sized codePointsOfTheValue(Core value, InputReads in, CodePointClass counted) {
            if (in.pathOf(value, read.rules().newtypes()) instanceof ValuesAt.At(TermPath at)) {
                return codePointsAt(at, counted, CaseMapping.NONE);
            }
            Denotation standing = in.standing(value, read.rules().symbols(),
                    read.rules().newtypes());
            if (Core.withoutStanding(standing.value()) instanceof Core.Str written) {
                return new Sized.AsAForm(LinearForm.constant(ExactRatio.of(
                        written.value().codePoints().filter(counted::contains).count())));
            }
            // What a case conversion answers of the string at a position is counted as it is, by
            // asking the answer: its code points are no image of the string's own code by code.
            Sized converted = codePointsOfAConversion(standing, counted);
            if (converted != null) {
                return converted;
            }
            Pieces piece = pieceThatIs(value, in, Pullback.this::piecesOf);
            if (piece != null) {
                return codePointsOfAPiece(piece, counted);
            }
            return new Sized.NotSized(AnOperationApplied.of(Core.withoutStanding(standing.value()))
                    instanceof AnOperationApplied made
                    && made.operation() instanceof ValueName.Stdlib madeBy
                    ? new WhyUnread.CodePointsOfWhatAnOperationAnswers(madeBy)
                    : new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
        }

        /**
         * How many of the code points of {@code standing} are in {@code counted}, where it is what
         * case conversions, one made of another, answer of the string at a position — or null
         * where it is not.
         */
        private Sized codePointsOfAConversion(Denotation standing, CodePointClass counted) {
            List<ValueName> applied = new ArrayList<>();
            Denotation cursor = standing;
            Core inner = null;
            InputReads where = standing.at();
            while (Core.withoutStanding(cursor.value()) instanceof Core.PreservedCall call
                    && CaseMapping.isAConversion(call.declared().operation())) {
                applied.add(call.declared().operation());
                inner = call.args().getFirst();
                where = cursor.at();
                cursor = where.standing(inner, read.rules().symbols(), read.rules().newtypes());
            }
            if (inner == null || !(where.pathOf(inner, read.rules().newtypes())
                    instanceof ValuesAt.At(TermPath at))) {
                return null;
            }
            CaseMapping through = CaseMapping.NONE;
            for (ValueName each : applied.reversed()) {
                through = CaseMapping.applying(each, through);
            }
            return codePointsAt(at, counted, through);
        }

        /** How many of the code points of {@code through} of the string at {@code at} are in
         *  {@code counted}. */
        private Sized codePointsAt(TermPath at, CodePointClass counted, CaseMapping through) {
            Type type = read.domain().typeAt(at, read.rules());
            NumericTerm.CodePointClassCount term = type == null ? null
                    : NumericTerm.CodePointClassCount.of(at, counted, through, type,
                            read.rules().inners());
            return term == null ? new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize())
                    : new Sized.AsAForm(LinearForm.atom(new DecisionAtom.OfTheInput(term)));
        }

        /**
         * Where the elements of the argument {@code at} stand, beneath what only put them in
         * another order and through every walk answering one value for each of them — or null
         * where they stand at no position.
         *
         * <p>The same reading {@link #count} makes, so that what is asked of the elements of a
         * container does not turn on which number of them it is. How many of them there are, what
         * a number of each adds up to and how many differ are three numbers over one container.
         *
         * @param counting whether how often a value stands is asked, which a set made of what a
         *                 closure answered does not say
         */
        private Located elementsOf(DeclaredArgument at, boolean counting) {
            Core given = applied.argument(at);
            Denotation container = reads.standing(given, read.rules().symbols(),
                    read.rules().newtypes());
            return elementsOf(given, container, beneath(container, counting), counting);
        }

        /**
         * The same, of {@code given} standing as {@code container}, with what is beneath it read
         * off already.
         */
        private Located elementsOf(Core given, Denotation container, Beneath beneath,
                                   boolean counting) {
            Core over = beneath == null ? given : beneath.at().value();
            InputReads in = beneath == null ? reads : beneath.at().at();
            return locate(beneath == null ? container : beneath.at(), over, in,
                    beneath == null ? List.of() : beneath.kept(), counting);
        }

        /**
         * How many different values {@code ofTheElement} comes to over the elements of the
         * container at {@code at}, where they stand at a position and what is taken of each stands
         * at one inside it.
         *
         * <p>Of the elements a filter kept, it is the number of the values of those alone
         * ({@link #differentAmong}). And a closure's answer on an element is a place only
         * where it reads one inside that element —
         * {@code .currency} is {@code fs[*].currency}, and a value worked out of it is none.
         */
        private Sized different(DeclaredArgument at, LawSubject<DeclaredArgument> ofTheElement) {
            Sized written = differentWrittenOut(at, ofTheElement);
            if (written != null) {
                return written;
            }
            Sized below = differentBelow(at, ofTheElement);
            if (below != null) {
                return below;
            }
            Located located = elementsOf(at, false);
            if (located == null) {
                Sized across = ofEachElementAcross(at, ofTheElement);
                return across != null ? across : new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            // How many different values the elements come to is a number of the input's own
            // places, which what a dependency answered has none of.
            if (!(located.held() instanceof DecisionSubject.AnInput(TermPath held, var _))) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            TermPath each = switch (ofTheElement) {
                case LawSubject.ElementOf<DeclaredArgument> _ -> placeOfAnElement(located, held);
                // The key of an entry is a place of a map, which the declarations say where there
                // is one. Where the entries are a list's, a component of each is no place of an
                // input at all.
                case LawSubject.KeyOf<DeclaredArgument> _ ->
                        located.each() instanceof ElementAt.AtASubject(
                                DecisionSubject.AnInput(TermPath map, var _))
                                && read.domain().typeAt(map.key(), read.rules()) != null
                                ? map.key() : null;
                // What a closure takes out of the element stands where the element does, as far
                // in as it was taken; one it worked out stands at no position a row writes.
                case LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                        DeclaredArgument closure) -> {
                    TermPath element = placeOfAnElement(located, held);
                    OnePerElement.ReadOff taken = takenByTheClosure(closure);
                    OnePerElement.Answered place = taken == null ? null : taken.placed();
                    yield (element == null || place == null) ? null : place.at().from(element);
                }
                case LawSubject.Argument<DeclaredArgument> _ -> null;
                case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(ofTheElement);
            };
            // A place inside another container inside the element is as many values as that one
            // holds, and how many differ among them is no number of the elements.
            if (each == null || !located.elements().eachHoldOne(
                    new Quantity.TheValue.AtAPlace(new DecisionSubject.AnInput(each)))) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
            }
            // Of the elements what kept them keeps, a value is counted where one holding it was.
            if (counting.get() == null && !located.kept().isEmpty()) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            // The value is told by where it stands, and so are the elements it is one of each of.
            return differentMeeting(located.elements().toldAs(subject ->
                            new DecisionSubject.AnInput(subject.inputPosition())),
                    new Quantity.TheValue.AtAPlace(new DecisionSubject.AnInput(each)),
                    keptByAllOf(whatKept(located.kept())), false);
        }

        /** Where the element {@code located} found in the container at {@code held} stands, or null
         *  where it stands at no position of the input. */
        private TermPath placeOfAnElement(Located located, TermPath held) {
            return switch (located.each()) {
                case ElementAt.AtASubject(DecisionSubject.AnInput(TermPath container, var _)) ->
                        container.element();
                case ElementAt.AtASubject(DecisionSubject.AnAnswer _) -> null;
                case ElementAt.AFiledElement(DecisionSubject.AnInput(TermPath list, var _),
                                             Core.Block _, boolean _) -> list.element();
                case ElementAt.AFiledElement(DecisionSubject.AnAnswer _, Core.Block _,
                                             boolean _) -> null;
                case ElementAt.AValue(Core value, InputReads in) ->
                        (in.pathOf(value, read.rules().newtypes())
                                instanceof ValuesAt.At(TermPath inside)
                                && inside.isAtOrUnder(held.element())) ? inside : null;
                case ElementAt.AKey(DecisionSubject.AnInput(TermPath key, var _)) -> key;
                case ElementAt.AKey(DecisionSubject.AnAnswer _) -> null;
                case ElementAt.APiece _, ElementAt.AnEntry _,
                     ElementAt.OfAnAnswerEveryElementOfWhichIs _ -> null;
            };
        }

        /** What the closure handed as the argument {@code at} takes out of the element it is
         *  handed, as far as which answers are equal goes — or null where it stands for no block,
         *  or its answer is nothing taken out of the element. */
        private OnePerElement.ReadOff takenByTheClosure(DeclaredArgument at) {
            Denotation closure = reads.denotes(applied.argument(at), read.rules().symbols(),
                    read.rules().newtypes());
            return (Core.withoutStanding(closure.value()) instanceof Core.Block block
                    && block.params().size() == 1)
                    ? closure.at().readOff(block.body(), block.params().getFirst().binding(),
                            read.rules().newtypes())
                    : null;
        }

        /**
         * How many different values the elements of the container at {@code at} hold, or a closure
         * takes out of them, where it is the lists inside the elements of a container of the input
         * put end to end, each element of it standing at a place inside one of theirs — or null
         * where it is not.
         *
         * <p>Read down the list as a walk folding the same list reads its values
         * ({@link InputReads#occurrencesOf}), so a map above the flattening and a filter
         * anywhere on the way are one way to the same places: every value of them
         * ({@link Quantity.Elements.OfAllInside}), or the values of the elements a filter kept.
         */
        private Sized ofEachElementAcross(DeclaredArgument at,
                                          LawSubject<DeclaredArgument> ofTheElement) {
            OnePerElement.ReadOff taken = switch (ofTheElement) {
                case LawSubject.ElementOf<DeclaredArgument> _ -> OnePerElement.ReadOff.ITSELF;
                case LawSubject.WhatTheClosureAnswers<DeclaredArgument>(DeclaredArgument closure) ->
                        takenByTheClosure(closure);
                default -> null;
            };
            if (taken == null
                    || !(reads.occurrencesOf(applied.argument(at), List.of(taken),
                            Pullback.this::theListAKeepingCallKeepsSomeOf, read.rules().symbols(),
                            read.rules().newtypes())
                            instanceof InputReads.Occurrences.AcrossContainers every)
                    || !(every.reads().getFirst() instanceof InputReads.Occurrences.Read.At(
                            TermPath place, boolean _))) {
                return null;
            }
            return differentAmong(Pullback.elementsOf(every, place),
                    new Quantity.TheValue.AtAPlace(new DecisionSubject.AnInput(place)),
                    every.keptBy());
        }

        /**
         * How many different values {@code ofTheElement} comes to over the elements of the
         * container at {@code at}, where the container is what a search down a tree collects
         * ({@link CollectedBelowATree}) — or a value taken of each of its elements — or null where
         * it is not.
         *
         * <p>Of every element: a container that was kept by something, or a closure that does more
         * than take fields of the element, is not read so. Its elements stand at no position of
         * the input, so the number is of the nodes the search reaches and the entries their keys
         * pick ({@link Quantity.HowManyDifferentBelow}) and of no place that holds them all.
         */
        private Sized differentBelow(DeclaredArgument at,
                                     LawSubject<DeclaredArgument> ofTheElement) {
            if (!(ofTheElement instanceof LawSubject.ElementOf<DeclaredArgument>)) {
                return null;
            }
            Denotation container = reads.standing(applied.argument(at), read.rules().symbols(),
                    read.rules().newtypes());
            Beneath kept = beneath(container, false);
            if (kept != null && !kept.keptAll()) {
                return null;
            }
            Denotation top = kept == null ? container : kept.at();
            List<String> valueAt = List.of();
            AStep walk = stepBeneath(top, false);
            if (walk != null) {
                valueAt = fieldsTakenOf(walk.answer().value(), walk.element().binding());
                if (walk.holdsTheAnswers() || valueAt == null) {
                    return null;
                }
                top = walk.walked();
                Beneath below = beneath(top, false);
                if (below != null && !below.keptAll()) {
                    return null;
                }
                top = below == null ? top : below.at();
            }
            if (!(AnOperationApplied.of(Core.withoutStanding(top.value()))
                    instanceof AnOperationApplied(ValueName.Helper helper, List<Core> args))) {
                return null;
            }
            ARecursion recursion =
                    read.rules().declarations().answers().recursionOf(helper).orElse(null);
            CollectedBelowATree.Collected collected = recursion == null ? null
                    : CollectedBelowATree.of(top.at(), args, recursion, read.rules().symbols(),
                            read.rules().newtypes());
            return collected == null ? null : new Sized.AsAForm(LinearForm.atom(
                    new Quantity.HowManyDifferentBelow(collected.root(), collected.through(),
                            collected.map(), collected.keyAt(), valueAt)));
        }

        /**
         * The fields {@code value} takes of the element bound to {@code element}, in order from it
         * — or null where it is anything but that element or a way of fields of it
         * ({@link ElementProjection#read}).
         */
        private List<String> fieldsTakenOf(Core value, BindingId element) {
            ElementProjection taken = ElementProjection.read(value, element, Map.of(),
                    read.rules().newtypes());
            return taken == null ? null : taken.fields();
        }

        /**
         * How many different values {@code ofTheElement} comes to over the elements of the
         * container at {@code at}, where the container is written out and what is taken of each
         * element is a value written out — or null where it is not, which leaves the elements to
         * be looked for at a position.
         *
         * <p>A number and not a quantity: every value is written, so how many differ is the same on
         * every row. Only where every element there on some row is there on every row
         * ({@link #there}). One kept by a truth that turns on the row is counted where the truth
         * holds, and the count would turn on which of them do.
         */
        private Sized differentWrittenOut(DeclaredArgument at,
                                          LawSubject<DeclaredArgument> ofTheElement) {
            Denotation container = reads.standing(applied.argument(at), read.rules().symbols(),
                    read.rules().newtypes());
            List<ReadMeaning.Occurrence> occurrences;
            switch (eachValue(container)) {
                case WrittenOutElements.Walked.Each each -> occurrences = there(each);
                case WrittenOutElements.Walked.PastTheFigure _ -> {
                    return new Sized.NotSized(new WhyUnread.MoreElementsThanAreWrittenOut());
                }
                case WrittenOutElements.Walked.NotWrittenOut _ -> {
                    return null;
                }
            }
            if (occurrences.stream().anyMatch(each -> !each.keptWhere().isEmpty())) {
                return null;
            }
            List<Denotation> taken = new ArrayList<>();
            for (ReadMeaning.Occurrence occurrence : occurrences) {
                Denotation each = takenOf(at, ofTheElement, occurrence.value());
                if (each == null) {
                    return null;
                }
                taken.add(each);
            }
            Set<Object> different = new HashSet<>();
            for (Denotation each : taken) {
                Object value = writtenValueOf(each);
                if (value == null) {
                    return differentAt(at, taken);
                }
                different.add(value);
            }
            return new Sized.AsAForm(LinearForm.constant(ExactRatio.of(different.size())));
        }

        /**
         * How many different values {@code taken}, values standing at positions, come to: one for
         * each that is none of those before it, which is the law's sameness of two elements
         * denied of it and each of them — or null where one of them stands at no position.
         *
         * <p>Exactly, whatever the row: each of them adds one where it differs from every one
         * before it and nothing where it is one of them, so how many differ is how many of those
         * statements hold.
         */
        private Sized differentAt(DeclaredArgument at, List<Denotation> taken) {
            List<DecisionSubject> subjects = new ArrayList<>();
            for (Denotation each : taken) {
                DecisionSubject subject = subjectOf(each);
                if (subject == null) {
                    return null;
                }
                subjects.add(subject);
            }
            LawProposition.Same<DeclaredArgument> apart = new LawProposition.Same<>(
                    new LawSubject.ElementOf<>(at), new LawSubject.ElementOf<>(at), false);
            // The first of them is none of those before it, whatever it is.
            long settled = subjects.isEmpty() ? 0 : 1;
            List<Proposition> unsettled = new ArrayList<>();
            for (int i = 1; i < subjects.size(); i++) {
                Derivation fromEachBefore = null;
                for (int j = 0; j < i; j++) {
                    Derivation pair = leaf(new Derivation.TheSameValue(apart, subjects.get(i),
                            subjects.get(j)), e, reads);
                    fromEachBefore = fromEachBefore == null ? pair
                            : new Derivation.Joined(ConditionJoin.BOTH, fromEachBefore, pair);
                }
                Proposition stated = tried(fromEachBefore);
                if (stated instanceof Proposition.Always(boolean holds)) {
                    settled += holds ? 1 : 0;
                } else {
                    unsettled.add(stated);
                }
            }
            LinearForm<Quantity> counted = LinearForm.constant(ExactRatio.of(settled));
            return new Sized.AsAForm(unsettled.isEmpty() ? counted
                    : new LinearForm<>(counted.constant(),
                            Map.of(new Quantity.HowManyHold(unsettled), ExactRatio.ONE)));
        }

        /**
         * What {@code ofTheElement} takes of the element of the container at {@code at} that is
         * {@code value}: the value itself, or the closure's answer on the application handing it
         * that value — or null where it takes something else.
         */
        private Denotation takenOf(DeclaredArgument at, LawSubject<DeclaredArgument> ofTheElement,
                                  Denotation value) {
            return switch (ofTheElement) {
                case LawSubject.ElementOf<DeclaredArgument> _ -> value;
                case LawSubject.WhatTheClosureAnswers<DeclaredArgument>(DeclaredArgument named) -> {
                    Denotation closure = reads.denotes(applied.argument(named),
                            read.rules().symbols(), read.rules().newtypes());
                    if (!(Core.withoutStanding(closure.value()) instanceof Core.Block block)) {
                        yield null;
                    }
                    InputReads handing = handing(at, named, closure, block, value);
                    yield handing == null ? null : new Denotation(block.body(), handing);
                }
                case LawSubject.KeyOf<DeclaredArgument> _,
                     LawSubject.Argument<DeclaredArgument> _ -> null;
                case LawSubject.AnswerOf<DeclaredArgument> _ -> throw namedInNoLaw(ofTheElement);
            };
        }

        /**
         * The value {@code e} stands as, where it is one written with nothing in it that two values
         * are told apart by — a case with no fields, a whole number, a string, a truth — or null.
         * Two of these are one value exactly where they are equal.
         */
        private Object writtenValueOf(Denotation e) {
            return switch (Core.withoutStanding(e.at().standing(e.value(), read.rules().symbols(),
                    read.rules().newtypes()).value())) {
                case Core.UnitValue unit -> unit.data();
                case Core.Int number -> number.value();
                case Core.Str text -> text.value();
                case Core.Bool truth -> truth.value();
                case null, default -> null;
            };
        }

        /**
         * What {@code ofTheElement}, a number of each element of the container at {@code at}, adds
         * up to over them, where the elements stand at a position ({@link #elementsOf}) or are
         * values the source wrote out, or pieces an operation put together of such values.
         *
         * <p>Of every element, as {@link #different} is: a number over some of them is no sum a
         * quantity of the container states. So of the occurrences written out, only where every
         * one there on some row is there on every row ({@link #there}); a sum of the ones a truth
         * keeps on the row would turn on which of them it keeps.
         */
        private Sized sumOver(DeclaredArgument at, LawNumber<DeclaredArgument> ofTheElement) {
            Core given = applied.argument(at);
            Denotation container = reads.standing(given, read.rules().symbols(),
                    read.rules().newtypes());
            WrittenOutElements.Walked written = eachValue(container);
            Beneath beneath = null;
            if (written instanceof WrittenOutElements.Walked.NotWrittenOut) {
                beneath = beneath(container, true);
                if (beneath != null) {
                    written = eachValue(beneath.at());
                }
            }
            switch (written) {
                case WrittenOutElements.Walked.PastTheFigure _ -> {
                    return new Sized.NotSized(new WhyUnread.MoreElementsThanAreWrittenOut());
                }
                case WrittenOutElements.Walked.Each each -> {
                    List<ReadMeaning.Occurrence> occurrences = there(each);
                    if ((beneath != null && !beneath.keptAll())
                            || occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty())) {
                        return new Sized.NotSized(
                                new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
                    }
                    return sumOverWrittenOut(at,
                            occurrences.stream().map(ReadMeaning.Occurrence::value).toList(),
                            ofTheElement);
                }
                case WrittenOutElements.Walked.NotWrittenOut _ -> {
                }
            }
            Located located = elementsOf(given, container, beneath, true);
            if (located == null || !located.kept().isEmpty()) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            // A sum over the elements is a number of the input's own places, which what a
            // dependency answered has none of.
            if (!(located.held() instanceof DecisionSubject.AnInput held)) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            Sized each = numberOfEach(at, ofTheElement, located);
            return each instanceof Sized.AsAForm(LinearForm<Quantity> form)
                    ? addedUpOver(held, form) : each;
        }

        /**
         * What {@code ofTheElement} adds up to over {@code values}, the values a container of the
         * argument {@code at} was written out with: its number of each, read with the element that
         * value and a closure it names on the application handing it that value, added together.
         */
        private Sized sumOverWrittenOut(DeclaredArgument at, List<Denotation> values,
                                        LawNumber<DeclaredArgument> ofTheElement) {
            WhyUnread past = splitInto(reads, values.size(), values.toArray(Denotation[]::new));
            if (past != null) {
                return new Sized.NotSized(past);
            }
            DeclaredArgument named = closureIn(ofTheElement);
            Denotation closure = named == null ? null : reads.denotes(applied.argument(named),
                    read.rules().symbols(), read.rules().newtypes());
            Core.Block block = closure != null
                    && Core.withoutStanding(closure.value()) instanceof Core.Block written
                    ? written : null;
            if (closure != null && block == null) {
                return new Sized.NotSized(aClosureNotMet());
            }
            LinearForm<Quantity> total = LinearForm.constant(ExactRatio.ZERO);
            InputReads outer = application;
            try {
                for (Denotation value : values) {
                    if (block != null) {
                        InputReads handing = handing(at, named, closure, block, value);
                        if (handing == null) {
                            return new Sized.NotSized(aClosureNotMet());
                        }
                        application = handing;
                    }
                    elements.put(at, new ElementAt.AValue(value.value(), value.at()));
                    Sized each = number(LinearForm.atom(ofTheElement));
                    if (!(each instanceof Sized.AsAForm(LinearForm<Quantity> form))) {
                        return each;
                    }
                    switch (total.plus(form)) {
                        case ExactAnswer.Held<LinearForm<Quantity>>(var sum) -> total = sum;
                        case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> {
                            return new Sized.NotSized(new WhyUnread.ANumberNotHeld(why));
                        }
                    }
                }
            } finally {
                elements.remove(at);
                application = outer;
            }
            return new Sized.AsAForm(total);
        }

        /** How many what stands at {@code at} holds, as a number of the input. A place inside what
         *  a dependency answered has no type here to be counted by, and is none the declarations
         *  measure. */
        private Sized sizedAt(DecisionSubject at) {
            DecisionAtom size = sizeOfSubject(at, null);
            return size == null ? new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize())
                    : new Sized.AsAForm(LinearForm.atom(size));
        }

        /** How many elements of a container meet a statement, as one count of the quantities a
         *  relation is written over. */
        private Sized count(LawNumber.HowManyMeet<DeclaredArgument> counted) {
            Core given = applied.argument(counted.container());
            Denotation container = reads.standing(given, read.rules().symbols(),
                    read.rules().newtypes());
            // Of a container written out, or put together of pieces of one, every occurrence is
            // counted where it is kept.
            WrittenOutElements.Walked values = eachValue(container);
            Beneath beneath = null;
            if (values instanceof WrittenOutElements.Walked.NotWrittenOut) {
                // Another order of the same elements has as many of them meeting a statement, and
                // what an operation kept of them has as many as meet that and what it kept by.
                beneath = beneath(container, true);
                if (beneath != null) {
                    container = beneath.at();
                    values = eachValue(container);
                }
            }
            Core over = beneath == null ? given : beneath.at().value();
            InputReads in = beneath == null ? reads : beneath.at().at();
            List<Kept> kept = beneath == null ? List.of() : beneath.kept();
            if (values instanceof WrittenOutElements.Walked.PastTheFigure) {
                return new Sized.NotSized(new WhyUnread.MoreElementsThanAreWrittenOut());
            }
            // Of values written out, how many meet the statement is how many of the statements
            // about each of them hold: a number where each of them settles whether it does, and
            // beside that how many of the rest hold, which is read as which of them do where it is
            // compared.
            if (values instanceof WrittenOutElements.Walked.Each && !kept.isEmpty()) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            if (values instanceof WrittenOutElements.Walked.Each walked) {
                List<ReadMeaning.Occurrence> occurrences = there(walked);
                return switch (ofEachWrittenOut(counted.container(), occurrences,
                        counted.ofTheElement())) {
                    case WrittenOutRead.Stops(WhyUnread why) -> new Sized.NotSized(why);
                    case WrittenOutRead.Each(List<Derivation> each) -> {
                        long meeting = 0;
                        List<Proposition> unsettled = new ArrayList<>();
                        List<Derivation> answers = new ArrayList<>();
                        for (Derivation one : each) {
                            Proposition stated = tried(one);
                            WhyUnread stopped = Proposition.firstStopIn(stated);
                            if (stopped != null) {
                                yield new Sized.NotSized(stopped);
                            }
                            // Counted where it holds, on the rows every one of them answers on.
                            if (Proposition.mayAnswerNothing(stated)) {
                                answers.add(new Derivation.WhereItIsAnswered(one));
                                stated = Proposition.whereItHolds(stated);
                            }
                            if (stated instanceof Proposition.Always(boolean holds)) {
                                meeting += holds ? 1 : 0;
                            } else {
                                unsettled.add(stated);
                            }
                        }
                        if (!answers.isEmpty()) {
                            if (answering.get() == null || howItAsks(counted.ofTheElement(),
                                    occurrences.stream()
                                            .anyMatch(one -> !one.keptWhere().isEmpty()), false)
                                    != HowTheElementsAreAsked.EVERY_ONE) {
                                yield new Sized.NotSized(new WhyUnread.WhichElementARunStopsAt());
                            }
                            answering.get().addAll(answers);
                        }
                        LinearForm<Quantity> settled = LinearForm.constant(ExactRatio.of(meeting));
                        if (unsettled.isEmpty()) {
                            yield new Sized.AsAForm(settled);
                        }
                        // How many choices of which of them hold a comparison is read as turns on
                        // the number it is compared with, and is held to the readings of one
                        // condition where it is ({@link #aRelation}).
                        yield new Sized.AsAForm(new LinearForm<>(settled.constant(),
                                Map.of(new Quantity.HowManyHold(unsettled), ExactRatio.ONE)));
                    }
                };
            }
            // At a position, or a walk's answer over one: as many of its elements meet the
            // statement as elements there whose step's answer does.
            Located located = counting.get() == null ? null
                    : locate(container, over, in, kept, true);
            if (located == null) {
                Sized entries = counting.get() == null || beneath != null ? null
                        : entriesMeeting(counted, container);
                return entries != null ? entries : new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER));
            }
            DecisionSubject heldAt = located.held();
            Derivation answered = meetingOfEach(counted, located, located.kept());
            if (answered == null) {
                return new Sized.NotSized(new WhyUnread.TwoElementsOfOneContainer());
            }
            Proposition element = tried(answered);
            WhyUnread stopped = Proposition.firstStopIn(element);
            if (stopped != null) {
                return new Sized.NotSized(stopped);
            }
            // What is the same for every element counts all of them or none.
            if (!element.mayTurnOnAnElementOf(heldAt)) {
                if (element instanceof Proposition.Always(boolean holds)) {
                    if (alike.get() != null) {
                        alike.get().add(new Derivation.AComparisonRead.Counted(located.elements(),
                                answered, Optional.empty()));
                    }
                    DecisionAtom size = located.outer() == null
                            ? sizeOfSubject(heldAt, located.heldType())
                            : howManyThereAre(located.elements());
                    return !holds ? new Sized.AsAForm(LinearForm.constant(ExactRatio.ZERO))
                            : size == null ? new Sized.NotSized(new WhyUnread.NoMeasureOfItsSize())
                            : new Sized.AsAForm(LinearForm.atom(size));
                }
                return new Sized.NotSized(new WhyUnread.NotArithmetic());
            }
            if (!readWhereItIsAnswered(counted, located, answered, element, over, in)) {
                return new Sized.NotSized(new WhyUnread.WhichElementARunStopsAt());
            }
            Quantity count = howMany(located.elements(), Optional.empty(),
                    Proposition.whereItHolds(element), answered);
            if (count == null) {
                return new Sized.NotSized(new WhyUnread.TwoElementsOfOneContainer());
            }
            // Read off this call, which is what its law counts of: told to whoever has to know
            // which call a count of the reading is.
            if (count instanceof Quantity.HowMany read) {
                readOff.putIfAbsent(read, e);
            }
            return new Sized.AsAForm(LinearForm.atom(count));
        }

        /** What {@code counted} asks of an element of {@code located}, and what {@code kept} says it
         *  was kept by, read of one of them — or null where the container is quantified over already
         *  ({@link #aboutAnElement}). */
        private Derivation meetingOfEach(LawNumber.HowManyMeet<DeclaredArgument> counted,
                                         Located located, List<Kept> kept) {
            Derivation answered = aboutAnElement(counted.container(), located.held(),
                    located.each(), counted.ofTheElement());
            return answered == null ? null : ofItsOwnElement(located.held(), e, reads,
                    alsoWhatWasKept(answered, kept));
        }

        /**
         * Whether {@code element}, what {@code answered} says of an element, is read where it
         * holds: it answers on every element, or is counted on the rows every element answers on,
         * which is then said — an operation counting them works each of them out.
         */
        private boolean readWhereItIsAnswered(LawNumber.HowManyMeet<DeclaredArgument> counted,
                                              Located located, Derivation answered,
                                              Proposition element, Core over, InputReads in) {
            if (!Proposition.mayAnswerNothing(element)) {
                return true;
            }
            if (answering.get() == null || howItAsks(counted.ofTheElement(),
                    !located.kept().isEmpty(), false) != HowTheElementsAreAsked.EVERY_ONE) {
                return false;
            }
            answering.get().add(new Derivation.WhereItIsAnswered(new Derivation.SomeElementMeeting(
                    located.held(), answered, true,
                    holdsSomething(located.held(), located, element, over, in),
                    HowTheElementsAreAsked.EVERY_ONE)));
            return true;
        }

        /**
         * What an element this call keeps meets by being kept by it, {@code howMany} being how many
         * the call holds, and not what the calls beneath kept it by, each of which is asked that
         * itself ({@link #keptByAll}): read of one element of the container they stand in, whatever it comes to — or null where
         * they stand in none, it is not read, or an element adds any number but one or none.
         */
        private KeptAmong keptAmong(LawNumber<DeclaredArgument> howMany) {
            DeclaredArgument at = argumentOf(howMany);
            Core given = applied.argument(at);
            Denotation container = reads.standing(given, read.rules().symbols(),
                    read.rules().newtypes());
            Beneath beneath = beneath(container, true);
            Located located = elementsOf(given, container, beneath, true);
            if (located == null) {
                return null;
            }
            Derivation answered = switch (howMany) {
                case LawNumber.HowManyMeet<DeclaredArgument> keeping ->
                        meetingOfEach(keeping, located, List.of());
                case LawNumber.SumOver<DeclaredArgument>(var _, var ofTheElement) ->
                        addingOne(at, ofTheElement, located);
                case LawNumber.AnArgument<DeclaredArgument> _,
                     LawNumber.SizeOf<DeclaredArgument> _,
                     LawNumber.CodePointsOf<DeclaredArgument> _,
                     LawNumber.HowManyDifferent<DeclaredArgument> _ -> null;
            };
            if (answered == null) {
                return null;
            }
            Proposition element = tried(answered);
            boolean wasRead = Proposition.firstStopIn(element) == null
                    && (howMany instanceof LawNumber.HowManyMeet<DeclaredArgument> keeping
                            ? readWhereItIsAnswered(keeping, located, answered, element,
                                    beneath == null ? given : beneath.at().value(),
                                    beneath == null ? reads : beneath.at().at())
                            : !Proposition.mayAnswerNothing(element));
            return wasRead ? new KeptAmong(located.held(), answered) : null;
        }

        /** That an element of {@code located} adds one where {@code ofTheElement} is what each
         *  adds — or null where some element adds any number but one or none. */
        private Derivation addingOne(DeclaredArgument at, LawNumber<DeclaredArgument> ofTheElement,
                                     Located located) {
            Derivation one = numberOfEach(at, ofTheElement, located)
                    instanceof Sized.AsAForm(LinearForm<Quantity> form)
                    ? isOne(located.held(), form) : null;
            return one == null ? null : ofItsOwnElement(located.held(), e, reads, one);
        }

        /** {@code ofTheElement} read of one element of {@code located}, the elements of the
         *  argument {@code at}. */
        private Sized numberOfEach(DeclaredArgument at, LawNumber<DeclaredArgument> ofTheElement,
                                   Located located) {
            if (quantifying.contains(located.held())) {
                return new Sized.NotSized(new WhyUnread.TwoElementsOfOneContainer());
            }
            try (Restore _ = quantifying.adding(located.held());
                 Restore _ = inTheScopeOf(e, reads)) {
                elements.put(at, located.each());
                return number(LinearForm.atom(ofTheElement));
            } finally {
                elements.remove(at);
            }
        }

        /**
         * How many entries of the map {@code container} stands for meet what {@code counted}
         * asks of one, where the map is filed under the key of each element of a list at a
         * position ({@link #entriesOf}) — or null where it is not, or some of the list's elements
         * were kept by a statement.
         *
         * <p>An entry is there for each different key the elements hold, and what is asked of it
         * is asked of what the elements under its key come to: how many different keys there are
         * among the elements whose key's entry meets it ({@link
         * AlikeUnderAValue}). Not how many elements meet it —
         * two elements of one key are one entry.
         *
         * <p>Where some of the elements were kept by a statement before they were filed, an entry
         * is there for a key some kept element holds, and holds what the kept ones under it come
         * to. So a key is counted where some element holding it was kept and what was filed under
         * it meets the statement: asked of each element, as the two together, since the second
         * answers alike for every element under the key and the first need not.
         */
        private Sized entriesMeeting(LawNumber.HowManyMeet<DeclaredArgument> counted,
                                     Denotation container) {
            Located entries = entriesOf(container, new ArrayList<>(), new ArrayList<>(), null,
                    null, true);
            if (entries == null) {
                return null;
            }
            // The key of an entry is a place of each element, or the place its case chooses.
            Quantity.TheValue value = entries.each() instanceof ElementAt.AnEntry(
                    DecisionSubject.AnInput key) ? new Quantity.TheValue.AtAPlace(key)
                    : keyChosenByCase(container) instanceof ChosenKey chosen
                            && entries.each() instanceof ElementAt.AnEntry
                            && chosen.container().equals(entries.held().inputPosition())
                            ? chosen.value() : null;
            if (!(entries.held() instanceof DecisionSubject.AnInput held) || value == null) {
                return null;
            }
            Derivation answered = aboutAnElement(counted.container(), held, entries.each(),
                    counted.ofTheElement());
            if (answered == null) {
                return new Sized.NotSized(new WhyUnread.TwoElementsOfOneContainer());
            }
            if (entries.kept().isEmpty()) {
                return differentMeeting(entries.elements(), value, answered, true);
            }
            return differentMeeting(entries.elements(), value,
                    new Derivation.OfWhatWasKept(answered, whatKept(entries.kept())), false);
        }

        /**
         * How many different values stand at {@code at} over the elements {@code of} that meet what
         * {@code read} was read as — asked of each value, of what the elements holding it come to,
         * where {@code ofEachValue}, which every element holding one has to answer alike for the
         * elements to be what is counted ({@link AlikeUnderAValue}).
         */
        private Sized differentMeeting(Quantity.Elements of, Quantity.TheValue at,
                                       Derivation read, boolean ofEachValue) {
            Derivation meeting = ofItsOwnElement(of.container(), e, reads, read);
            Proposition stated = tried(meeting);
            WhyUnread stopped = Proposition.firstStopIn(stated);
            if (stopped != null) {
                return new Sized.NotSized(stopped);
            }
            if (Proposition.mayAnswerNothing(stated)) {
                return new Sized.NotSized(new WhyUnread.WhichElementARunStopsAt());
            }
            return (ofEachValue && !AlikeUnderAValue.answers(of, at, stated))
                    ? new Sized.NotSized(new WhyUnread.NotArithmetic())
                    : differentWhere(of, at, stated, meeting);
        }
    }

    /** How many different values stand at {@code at} over the elements {@code of} meeting
     *  {@code stated}, which {@code meeting} was read as: none where no element does, whatever
     *  the values are. */
    private Sized differentWhere(Quantity.Elements of, Quantity.TheValue at, Proposition stated,
                                 Derivation meeting) {
        if (stated instanceof Proposition.Always(boolean holds) && !holds) {
            return new Sized.AsAForm(LinearForm.constant(ExactRatio.ZERO));
        }
        if (of.subjects().stream().anyMatch(each ->
                Proposition.Some.quantifiesOver(each, stated))) {
            return new Sized.NotSized(new WhyUnread.TwoElementsOfOneContainer());
        }
        Quantity different = howMany(of, Optional.of(at), stated, meeting);
        return different == null ? new Sized.NotSized(new WhyUnread.NotArithmetic())
                : new Sized.AsAForm(LinearForm.atom(different));
    }

    /**
     * Why what a closure answers was read as nothing, where it stands for no block whose body the
     * reading can read.
     *
     * <p>A closure an operation is handed is written where it is handed or is a name for one — the
     * language refuses any other — and a name is read through to what it was given; so one standing
     * for no block is a body the reading did not meet.
     */
    private static WhyUnread aClosureNotMet() {
        return new WhyUnread.NotMetByTheReading();
    }

    /** Whether {@code law} says the element is the same value as another. */
    private static boolean statesTheValueOfTheElement(LawProposition<DeclaredArgument> law) {
        return law.anyStated(each -> each instanceof LawProposition.Same<DeclaredArgument>);
    }

    /** The closure {@code law} names what it answers of, or null where it names none. */
    private static DeclaredArgument closureIn(LawProposition<DeclaredArgument> law) {
        return law.firstStated(each -> switch (each) {
            case LawProposition.Compared<DeclaredArgument> compared -> {
                for (LawNumber<DeclaredArgument> number : compared.form().coefs().keySet()) {
                    DeclaredArgument closure = closureIn(number);
                    if (closure != null) {
                        yield closure;
                    }
                }
                yield null;
            }
            case LawProposition.Observed<DeclaredArgument> observed ->
                    observed.of() instanceof LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                            DeclaredArgument closure) ? closure : null;
            case LawProposition.Always<DeclaredArgument> _,
                 LawProposition.All<DeclaredArgument> _,
                 LawProposition.Any<DeclaredArgument> _,
                 LawProposition.SomeElement<DeclaredArgument> _,
                 LawProposition.Inside<DeclaredArgument> _,
                 LawProposition.Same<DeclaredArgument> _ -> null;
        });
    }

    /** The closure {@code number} names what it answers of, or null where it names none. */
    private static DeclaredArgument closureIn(LawNumber<DeclaredArgument> number) {
        return switch (number) {
            case LawNumber.AnArgument<DeclaredArgument> _ -> null;
            case LawNumber.HowManyDifferent<DeclaredArgument>(var _, var of) ->
                    of instanceof LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                            DeclaredArgument closure) ? closure : null;
            case LawNumber.SizeOf<DeclaredArgument>(var of) ->
                    of instanceof LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                            DeclaredArgument closure) ? closure : null;
            case LawNumber.CodePointsOf<DeclaredArgument>(var of, var _) ->
                    of instanceof LawSubject.WhatTheClosureAnswers<DeclaredArgument>(
                            DeclaredArgument closure) ? closure : null;
            case LawNumber.HowManyMeet<DeclaredArgument>(var _, var ofTheElement) ->
                    closureIn(ofTheElement);
            case LawNumber.SumOver<DeclaredArgument>(var _, var ofTheElement) ->
                    closureIn(ofTheElement);
        };
    }

    /** Whether {@code law} names an element of {@code container} anywhere in it. */
    private static boolean namesTheElement(LawProposition<DeclaredArgument> law,
                                           DeclaredArgument container) {
        return law.anyStated(each -> switch (each) {
            case LawProposition.Always<DeclaredArgument> _,
                 LawProposition.All<DeclaredArgument> _,
                 LawProposition.Any<DeclaredArgument> _,
                 LawProposition.SomeElement<DeclaredArgument> _ -> false;
            case LawProposition.Observed<DeclaredArgument> observed ->
                    observed.of().equals(new LawSubject.ElementOf<>(container));
            case LawProposition.Compared<DeclaredArgument> compared -> compared.form().coefs()
                    .keySet().stream().anyMatch(number -> switch (number) {
                        case LawNumber.AnArgument<DeclaredArgument> _ -> false;
                        case LawNumber.SizeOf<DeclaredArgument>(var of) ->
                                of.equals(new LawSubject.ElementOf<>(container));
                        case LawNumber.CodePointsOf<DeclaredArgument>(var of, var _) ->
                                of.equals(new LawSubject.ElementOf<>(container));
                        case LawNumber.HowManyMeet<DeclaredArgument> inner ->
                                namesTheElement(inner.ofTheElement(), container);
                        case LawNumber.HowManyDifferent<DeclaredArgument>(var _, var of) ->
                                of.equals(new LawSubject.ElementOf<>(container));
                        case LawNumber.SumOver<DeclaredArgument>(var _, var of) ->
                                namesTheElement(new LawProposition.Compared<>(
                                        LinearForm.atom(of), Rel.EQ), container);
                    });
            case LawProposition.Same<DeclaredArgument> same ->
                    same.one().equals(new LawSubject.ElementOf<>(container))
                            || same.other().equals(new LawSubject.ElementOf<>(container));
            case LawProposition.Inside<DeclaredArgument> inside ->
                    inside.inner().equals(new LawSubject.ElementOf<>(container))
                            || inside.outer().equals(new LawSubject.ElementOf<>(container));
        });
    }



    /** That the container at {@code held} holds something, as its size above nought — or null
     *  where its size is no term of this input. */
    private Derivation holdsSomethingAt(DecisionSubject held, Type type) {
        DecisionAtom count = sizeOfSubject(held, type);
        return count == null ? null : new Derivation.SizeAboveNought(count);
    }

    /**
     * How many what stands at {@code held} holds, as a number of the quantities a condition is read
     * over: a count of the input where it stands at a position, and the count of what a dependency
     * answered where it is that. Null where no type measures it.
     *
     * @param type what stands there, which an answer's count is taken by; the input's own type is
     *             what the declarations say of the position
     */
    private DecisionAtom sizeOfSubject(DecisionSubject held, Type type) {
        return switch (held) {
            case DecisionSubject.AnInput(TermPath at, var _) -> {
                NumericTerm.TakenOf size = sizeAt(at);
                yield size == null ? null : new DecisionAtom.OfTheInput(size);
            }
            case DecisionSubject.AnAnswer answer -> {
                ValueName.Stdlib measure = type == null ? null
                        : NumericMeasures.takenOf(type, read.rules().inners());
                yield measure == null ? null
                        : new DecisionAtom.TakenOfAnAnswer(measure, TakenArguments.NONE, answer,
                                type);
            }
        };
    }

    /**
     * A comparison read as a relation over the quantities a condition is read over: numbers of the
     * input, numbers dependencies answered, and numbers of values the body bound — or unread where
     * some part of it is none of them.
     *
     * <p>The last rule for a comparison, and the one that takes every comparison: what reads the
     * input alone is tried before it. It reads what those cannot: a number a row stands a
     * dependency in with, and a value whose making is unknown, such as what an attempt built. Which
     * value that is is still known, by the binding that names it, and two comparisons over one name
     * are about one number. The arithmetic is {@link AffineForms}'s, the one walk every
     * reader of a number in this compiler composes by; this says only what its atoms are.
     *
     * @param wayIn the value its arithmetic stops at that a reading can go into, where there is one
     *              ({@link #aWayIn}), which the rule before this one reads it through
     */
    private Derivation ofBoundValues(StatedComparison comparison, boolean fixed,
                                     InputReads reads, Optional<Inside> wayIn) {
        // A comparison whose answer is the same on every run is no relation between numbers that
        // vary: nothing it compares is followed back to the input.
        if (fixed) {
            return new Derivation.Stopped(
                    new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT), true);
        }
        Denotation left = new Denotation(comparison.left(), reads);
        Denotation right = new Denotation(comparison.right(), reads);
        // One whose arithmetic stops at a value the reading goes into is read through it, by the
        // rule before this one.
        if (wayIn.isPresent()) {
            return null;
        }
        try (Restore _ = callsStandAsValues.set(true)) {
            return overQuantities(ASide.of(left), ASide.of(right),
                    comparison.claim().statedRelation());
        }
    }

    /**
     * {@code left states right}, each side read where it stands, as a relation over the quantities
     * a condition is read over — or unread where a side is no form over them.
     *
     * <p>Each side in its own names, because what is related is two numbers and not two spellings:
     * an atom of these quantities is a number of the input, an answer or a binding, none of which
     * turns on the names in force where it was read, so two forms are put together wherever each
     * was read.
     */
    private Derivation overQuantities(ASide left, ASide right, Rel states) {
        return inAComparisonsScope(false, () ->
                whereItsCountsAnswer(overQuantitiesCounting(left, right, states)));
    }

    /**
     * What {@code reading} answers, read as one comparison over the quantities is: with nothing
     * that reading a comparison collects — the counts, what answers, the operators, the elements met
     * — carried in from around it or out to it. The operators are told of only where
     * {@code tellingOfOperators} asks for them, and nobody else keeps a table of them.
     */
    private <T> T inAComparisonsScope(boolean tellingOfOperators, Supplier<T> reading) {
        try (Restore _ = counting.set(new Ledger.Keyed<>());
             Restore _ = alike.set(null);
             Restore _ = answering.set(new Ledger.OfEntries<>());
             Restore _ = operated.set(tellingOfOperators ? new Operators() : null);
             Restore _ = elementsMet.set(new ElementsMet());
             Restore _ = sideAsWritten.set(null)) {
            return reading.get();
        }
    }

    /**
     * What the operators a run works out answer, and which of them answer nothing here.
     *
     * @param answers         where each of the operators said answers, or empty where none is
     * @param unsaidAt        the places the numbers are of that each operator not said may stop a
     *                        run on, a group to an operator
     * @param unsaidElsewhere whether an operator not said may stop a run on something that is no
     *                        number of a place, or on operands no form says
     * @param unsaidWhere     where each of those operators is worked out
     * @param relationStands  where a run works out the comparison left out of the part read, as
     *                        the closures it stands inside say; not said where it is not
     * @param asks            what each construction among the operators asks of a run that works
     *                        it out, which is the condition the same operator narrows the run by,
     *                        kept as a condition and not told yet; nothing of one the
     *                        declarations hold
     * @param atTheEnds       the part of {@code answers} said by operators that answer where the
     *                        number they come to is one their type holds: where a run stops at one
     *                        is where the representation stops, and no line of the model's
     */
    record OperatorsAnswer(Optional<Proposition> answers, List<Set<TermPath>> unsaidAt,
                           List<WorkedOutWhere> unsaidWhere,
                           boolean unsaidElsewhere, List<StopObligation> obligations,
                           List<AfterTheFirst> afterTheFirst, WorkedOutWhere relationStands,
                           List<ConstructionAsk> asks, Optional<Proposition> atTheEnds) {

        OperatorsAnswer {
            if (unsaidAt.size() != unsaidWhere.size()) {
                throw new IllegalArgumentException("each group of places an operator not said may"
                        + " stop a run on says where the operator is worked out");
            }
            List<Set<TermPath>> kept = new ArrayList<>();
            List<WorkedOutWhere> keptWhere = new ArrayList<>();
            for (int i = 0; i < unsaidAt.size(); i++) {
                if (!unsaidAt.get(i).isEmpty()) {
                    kept.add(Set.copyOf(unsaidAt.get(i)));
                    keptWhere.add(unsaidWhere.get(i));
                }
            }
            unsaidAt = List.copyOf(kept);
            unsaidWhere = List.copyOf(keptWhere);
            obligations = List.copyOf(obligations);
            afterTheFirst = List.copyOf(afterTheFirst);
            asks = List.copyOf(asks);
        }

        /** Whether nothing here may stop a run that nothing says of. */
        boolean leavesNothingUnsaid() {
            return unsaidAt.isEmpty() && !unsaidElsewhere && obligations.isEmpty()
                    && afterTheFirst.isEmpty();
        }
    }

    /**
     * What the applications of a walk's step after the first may stop a run on, which a run walking
     * one element makes none of: the first is handed the seed for what the walk carries, and is
     * read with the rest of the run ({@link #leaveUnsaidUnderEachApplicationOf}).
     *
     * @param container what the walk walks, as {@code reads} has the names
     * @param workedOut what the applications after the first leave unsaid, told nothing of where
     *                  each answers
     */
    record AfterTheFirst(Core container, InputReads reads, OperatorsAnswer workedOut) {}

    /**
     * An operator a run may stop at, whose owner says where it answers: wherever the collection
     * it answers fits ({@link GetsPast.WhereTheAnswerFits}), or the total it answers
     * ({@link GetsPast.WhereTheTotalFits}). Not a place it ties, since what is owed of it is a
     * proof that some run gets past it, which a reader asks ({@link ContainerSizesUnderAWitness})
     * and drops it on.
     *
     * <p>Told apart by which node it is and not by what it is made of: two obligations of one
     * reading at two nodes are two, and comparing the trees under them would walk them.
     */
    static final class StopObligation {
        private final Core operation;
        private final Set<TermPath> places;
        private final boolean onWhatNoPlaceHolds;
        private final GetsPast completion;
        private final Core within;
        private final Core startedIn;
        private final Map<Core, InputReads> readsAt;
        private final WorkedOutWhere where;

        /**
         * @param operation          the operator
         * @param places             the places what it is handed is read off, which it may stop on
         * @param onWhatNoPlaceHolds whether some of what it is handed is read off no place this
         *                           names, so that it may stop on any
         * @param completion         where it answers
         * @param within             the part the walk that met it read, which every name it is
         *                           handed is bound in
         * @param readsAt            how names read at each node of {@code within} are read there
         * @param where              where a run works it out, which what it stops on turns on as
         *                           much as the places it reads do
         */
        StopObligation(Core operation, Set<TermPath> places, boolean onWhatNoPlaceHolds,
                       GetsPast completion, Core within, Map<Core, InputReads> readsAt,
                       WorkedOutWhere where) {
            this(operation, places, onWhatNoPlaceHolds, completion, within, within, readsAt,
                    where);
        }

        private StopObligation(Core operation, Set<TermPath> places, boolean onWhatNoPlaceHolds,
                               GetsPast completion, Core within, Core startedIn,
                               Map<Core, InputReads> readsAt, WorkedOutWhere where) {
            if (!owedAProof(completion)) {
                throw new IllegalArgumentException("an operator is owed where it answers somewhere"
                        + " a witness shows, and only somewhere: " + completion);
            }
            this.operation = Objects.requireNonNull(operation, "some operator is owed");
            this.places = Set.copyOf(places);
            this.onWhatNoPlaceHolds = onWhatNoPlaceHolds;
            this.completion = Objects.requireNonNull(completion, "it answers somewhere");
            this.within = Objects.requireNonNull(within, "it stands somewhere");
            this.startedIn = Objects.requireNonNull(startedIn, "and was met somewhere");
            this.readsAt = Objects.requireNonNull(readsAt, "names are read somehow");
            this.where = Objects.requireNonNull(where, "it is worked out somewhere");
        }

        WorkedOutWhere where() {
            return where;
        }

        /**
         * Whether a run that works out the part this was met in works the operator out as well,
         * which is {@link WhatRunsWhenever}'s to say: no arm of a choice, no right operand of
         * a short-circuit operator and no body of a function value stands between the two.
         *
         * <p>Of the tree and not of {@link #where}, which says where a closure is applied and
         * nothing of the arms a closure's body is written in: a run that reaches the part and
         * takes the other arm never works the operator out.
         */
        boolean runsWheneverItsPartDoes(InputReading read) {
            return WhatRunsWhenever.runs(operation, within, read);
        }

        Core operation() {
            return operation;
        }

        Set<TermPath> places() {
            return places;
        }

        boolean onWhatNoPlaceHolds() {
            return onWhatNoPlaceHolds;
        }

        GetsPast completion() {
            return completion;
        }

        Core within() {
            return within;
        }

        /** The same, with its names read in {@code body}, a tree {@link #within} stands in: a
         *  name it is handed may be bound in a part of the body read apart from this one. */
        StopObligation readIn(Core body) {
            return new StopObligation(operation, places, onWhatNoPlaceHolds, completion, body,
                    startedIn, readsAt, where);
        }

        /**
         * How names read at {@code node} are read there: as the walk that met this read them, or
         * where it did not reach the node — a part of the body read apart from this one — as they
         * are read where that walk started, which every name of the input is read under alike.
         */
        InputReads readsAt(Core node) {
            InputReads met = readsAt.get(node);
            return met != null ? met : readsAt.get(Core.withoutStanding(startedIn));
        }
    }

    /** One operator a reading was told of, and where it answers, which the reading that met it
     *  says once. */
    record Operated(Core operation, Answers where) {}

    /**
     * Where an operator a reading was told of answers.
     *
     * <p>Over a form of the number it comes to, as the language says an operator does, or where a
     * number rounded to a whole one lies in a run, over the form of the number before rounding: a
     * rounding past the ends of an {@code Int}, and the making of a value whose clauses leave a
     * run, stop a run at the rounded number, which is no form of anything. Or on every run, with
     * no form at all, where the number it comes to is held to what it needs by the operation that
     * made it.
     */
    sealed interface Answers {

        /** Where the operator answers is a matter of a form of a number. */
        sealed interface ByTheFormOfANumber extends Answers {
            LinearForm<Quantity> form();
        }

        /** As {@code where} says, of {@code form}: the number the operator comes to, and for a
         *  quotient its divisor, which is the number its answer is asked of. */
        record AsAnOperator(LinearForm<Quantity> form, WhereAnOperatorAnswers where)
                implements ByTheFormOfANumber {}

        /** Where the number rounded {@code way}, which is {@code form} before it, lies in
         *  {@code run}. */
        record Rounded(LinearForm<Quantity> form, WholeRounding way,
                       WhereAnOperatorAnswers.WhereItsExactValueIsHeld run)
                implements ByTheFormOfANumber {}

        /** On every run, whatever the inputs are. */
        record Anywhere() implements Answers {}

        /** Where a number made of a choice between two numbers stands as {@code on} says. */
        record OfAChoice(Stands on) implements Answers {}

        /** How numbers stand, each as a form of the input's numbers. */
        sealed interface Stands {

            /** The number {@code form} is, standing as {@code held} says. */
            record Of(LinearForm<Quantity> form, ConstantComparison held) implements Stands {}

            /** Both stand as they are said to. */
            record AllOf(Stands first, Stands second) implements Stands {}

            /** One of the two stands as it is said to. */
            record OneOf(Stands first, Stands second) implements Stands {}

            /** Every quantity a form in this is over. */
            default Set<Quantity> quantities() {
                return switch (this) {
                    case Of(var form, _) -> form.coefs().keySet();
                    case AllOf(var first, var second) -> union(first, second);
                    case OneOf(var first, var second) -> union(first, second);
                };
            }

            private static Set<Quantity> union(Stands first, Stands second) {
                Set<Quantity> all = new LinkedHashSet<>(first.quantities());
                all.addAll(second.quantities());
                return all;
            }
        }
    }

    /**
     * Where each of {@code operated} answers, as the language says it does
     * ({@link WhereAnOperatorAnswers}): an {@code Int} sum where the number it comes to is one an
     * {@code Int} holds, and a quotient where its divisor is not nought. A run working a side out
     * stops at the first that does not, and the comparison comes out no way there.
     *
     * <p>Only what is said over these numbers. An operator whose region is not said is left where
     * nothing here says it.
     *
     * <p>A form with no number of the input in it is one number on every run, so the operator
     * answers on every run or on none: nothing is said of it where the number is one it answers
     * at, and where it is not, a run stops at it on what no place holds — a total of numbers
     * written out past the ends of an {@code Int} is past them on every run.
     *
     * <p>A rounding held to a run answers where the number before rounding stands as the way of
     * rounding puts the ends of the run ({@link RoundedToAWholeNumber#heldBetween}).
     *
     * <p>Of those, the ones that answer where the number they come to is one their type holds are
     * added to {@code atTheEnds} as well: where a run stops at one is where the representation
     * stops, which is no line the model draws, and a reader of the relation tells it apart from
     * the rest. Not a construction ({@link #answersWhereItsTypeStops}).
     */
    private List<Derivation> whereEachOperatorAnswers(Operators operators,
                                                      List<ConstructionAsk> asked,
                                                      List<Derivation> atTheEnds) {
        List<Derivation> out = new ArrayList<>();
        for (Operated each : operators.told()) {
            if (each.where() instanceof Answers.OfAChoice(var on)) {
                Derivation answers = whereItStands(on);
                if (answers != null) {
                    out.add(answers);
                    askedOf(asked, each.operation(), askedBy(on), on.quantities());
                } else {
                    operators.beginGroup();
                    operators.leaveUnsaid(on.quantities(), null);
                }
                continue;
            }
            // A construction no run is refused by asks nothing, and is kept as one every run gets
            // past.
            if (each.where() instanceof Answers.Anywhere) {
                askedOf(asked, each.operation(), ConstructionAsk.Requirement.ALWAYS, List.of());
                continue;
            }
            if (!(each.where() instanceof Answers.ByTheFormOfANumber over)) {
                continue;
            }
            LinearForm<Quantity> form = over.form();
            ConstantComparison held = switch (over) {
                case Answers.AsAnOperator(_, WhereAnOperatorAnswers.Everywhere _) ->
                        new ConstantComparison.Settled(true);
                case Answers.AsAnOperator(_, WhereAnOperatorAnswers.WhereTheDivisorIsNotNought _) ->
                        new ConstantComparison.Against(Rel.NE, ExactRatio.ZERO);
                case Answers.AsAnOperator(_,
                        WhereAnOperatorAnswers.WhereItsExactValueIsHeld(var least, var greatest)) ->
                        ConstantComparison.both(
                                new ConstantComparison.Against(Rel.LE, ExactRatio.of(greatest)),
                                new ConstantComparison.Against(Rel.GE, ExactRatio.of(least)));
                case Answers.AsAnOperator _ -> null;
                case Answers.Rounded(_, var way, var run) ->
                        RoundedToAWholeNumber.heldBetween(way, run.least(), run.greatest());
            };
            if (held instanceof ConstantComparison.Settled settled && settled.holds()) {
                askedOf(asked, each.operation(), ConstructionAsk.Requirement.ALWAYS, List.of());
                continue;
            }
            if (held != null && form.coefs().isEmpty()) {
                if (!held.holdsOf(form.constant())) {
                    operators.beginGroup();
                    operators.leaveUnsaidOverUnreadOperands();
                    askedOf(asked, each.operation(), ConstructionAsk.Requirement.NEVER,
                            List.of());
                } else {
                    askedOf(asked, each.operation(), ConstructionAsk.Requirement.ALWAYS,
                            List.of());
                }
                continue;
            }
            // A count is read with how it was read, which an operator's form does not carry, so a
            // form naming one says nothing of where the operator answers here.
            Derivation answers = (held == null || form.coefs().keySet().stream()
                    .anyMatch(Quantity::countsSomeMeeting)) ? null : whereItStands(form, held);
            if (answers != null) {
                out.add(answers);
                if (over instanceof Answers.AsAnOperator(var _,
                        WhereAnOperatorAnswers.WhereItsExactValueIsHeld _)
                        && answersWhereItsTypeStops(each.operation())) {
                    atTheEnds.add(answers);
                }
                askedOf(asked, each.operation(), askedBy(form, held), form.coefs().keySet());
            } else if (!comesOnlyToWhereItAnswers(over)) {
                operators.beginGroup();
                operators.leaveUnsaid(form.coefs().keySet(), null);
            } else {
                askedOf(asked, each.operation(), ConstructionAsk.Requirement.ALWAYS,
                        form.coefs().keySet());
            }
        }
        return out;
    }

    /**
     * Whether where {@code operation} answers is where the type it works its number out in stops:
     * every operation but a construction, whose number is one its type holds already and which
     * answers where the clauses of the type it makes leave the number, which the model states.
     */
    static boolean answersWhereItsTypeStops(Core operation) {
        return !(Core.withoutStanding(operation) instanceof Core.Construct);
    }

    /**
     * What {@code operation}, where it is a construction, asks of a run, as the condition it asks
     * was read ({@code asks}): the same condition that narrows the run, kept from the one place it
     * is read. Kept where it asks nothing the declarations do not hold too, as a construction every
     * run gets past.
     */
    private static void askedOf(List<ConstructionAsk> asked, Core operation,
                                ConstructionAsk.Requirement asks,
                                Collection<? extends Quantity> numbers) {
        if (Core.withoutStanding(operation) instanceof Core.Construct construct) {
            asked.add(new ConstructionAsk(construct, construct.pos(), bearingOf(numbers), asks));
        }
    }

    /**
     * Which rules a construction that asks something of {@code numbers} is told under: those that
     * read one of the places the numbers are of, and every rule where some number is of no place
     * that can be named, or the numbers are none.
     */
    private static WhatAConstructionAsks.Bearing bearingOf(
            Collection<? extends Quantity> numbers) {
        Set<TermPath> places = new LinkedHashSet<>();
        for (Quantity each : numbers) {
            Optional<Set<ReadSubject>> read = PositionsAStatementReads.ofANumber(each);
            if (read.isEmpty()) {
                return new WhatAConstructionAsks.OnEveryRule();
            }
            for (ReadSubject subject : read.get()) {
                if (!(subject instanceof ReadSubject.At(TermPath path))) {
                    return new WhatAConstructionAsks.OnEveryRule();
                }
                places.add(path);
            }
        }
        return places.isEmpty() ? new WhatAConstructionAsks.OnEveryRule()
                : new WhatAConstructionAsks.OnPlaces(places);
    }

    /**
     * What {@code on}, how the numbers a construction is made of stand at the ends of the run its
     * type leaves, asks of a run: the condition {@link #whereItStands} reads as the statement
     * that narrows the run, kept as a condition and not as that statement. A part the declarations
     * hold of every value is nothing asked, a part no number meets is a condition no run meets, and
     * neither is left to stand for the other.
     */
    private ConstructionAsk.Requirement askedBy(Answers.Stands on) {
        return switch (on) {
            case Answers.Stands.Of(var form, var held) -> askedBy(form, held);
            case Answers.Stands.AllOf(var first, var second) ->
                    ConstructionAsk.Requirement.and(askedBy(first), askedBy(second));
            case Answers.Stands.OneOf(var first, var second) ->
                    ConstructionAsk.Requirement.or(askedBy(first), askedBy(second));
        };
    }

    /** The same, of one form standing as {@code held} says. */
    private ConstructionAsk.Requirement askedBy(LinearForm<Quantity> form,
                                                ConstantComparison held) {
        return switch (held) {
            case ConstantComparison.Against(Rel rel, ExactRatio against) -> {
                if (form.coefs().isEmpty()) {
                    yield held.holdsOf(form.constant()) ? ConstructionAsk.Requirement.ALWAYS
                            : ConstructionAsk.Requirement.NEVER;
                }
                Derivation leaf = whereItStands(form, held);
                if (leaf == null) {
                    throw new IllegalStateException("a condition read whole is read in each of its"
                            + " parts, and nothing reads " + UndividedByARelation.written(form)
                            + " " + rel + " " + against);
                }
                Proposition stated = pulled(leaf).proposition();
                LinearForm<NumericTerm> overTheInput = WhatTheDeclarationsLeave.ofTheInput(form);
                yield DemandReading.heldByTheDeclarations(stated, read)
                        ? ConstructionAsk.Requirement.ALWAYS
                        : new ConstructionAsk.Requirement.Is(new WhatAConstructionAsks.Is(
                                UndividedByARelation.written(form), rel, against.spelled()),
                                stated, overTheInput == null ? null
                                        : new ConstructionAsk.Requirement.OverTheInput(
                                                overTheInput, rel, against));
            }
            case ConstantComparison.Settled(boolean holds) -> holds
                    ? ConstructionAsk.Requirement.ALWAYS : ConstructionAsk.Requirement.NEVER;
            case ConstantComparison.Both(var first, var second) -> ConstructionAsk.Requirement
                    .and(askedBy(form, first), askedBy(form, second));
            case ConstantComparison.Either(var first, var second) -> ConstructionAsk.Requirement
                    .or(askedBy(form, first), askedBy(form, second));
        };
    }

    /**
     * Whether {@code over}, an operator told where nothing says where it answers, comes only to
     * numbers where it answers, over what each of its numbers says it lies between: it then
     * answers on every run, as an operation is said to that comes to where it answers whatever
     * its operands are ({@link #comesToWhereItAnswers}). Twice how many elements meet something
     * is an {@code Int} however many do. A number of the input lies where the declarations leave
     * it ({@link FormRange#heldWhereItIsOfTheInput}).
     */
    private boolean comesOnlyToWhereItAnswers(Answers.ByTheFormOfANumber over) {
        return over instanceof Answers.AsAnOperator(var form,
                WhereAnOperatorAnswers.WhereItsExactValueIsHeld(var least, var greatest))
                && FormRange.ofNumbers(form, read, _ -> null) instanceof FormRange range
                && range.heldWhereItIsOfTheInput(form, read).liesWithin(least, greatest);
    }

    /** {@code on} read as the statement it makes of the numbers of the input, or null where a
     *  number in it is past what the exact arithmetic holds, or a count is among them. */
    private Derivation whereItStands(Answers.Stands on) {
        return switch (on) {
            case Answers.Stands.Of(var form, var held) -> {
                if (form.coefs().isEmpty()) {
                    yield new Derivation.WrittenOut(held.holdsOf(form.constant()));
                }
                yield form.coefs().keySet().stream().anyMatch(Quantity::countsSomeMeeting)
                        ? null : whereItStands(form, held);
            }
            case Answers.Stands.AllOf(var first, var second) ->
                    joined(ConditionJoin.BOTH, whereItStands(first), whereItStands(second));
            case Answers.Stands.OneOf(var first, var second) ->
                    joined(ConditionJoin.EITHER, whereItStands(first), whereItStands(second));
        };
    }

    /** {@code form} standing as {@code held} says, over the quantities it is a form of — or null
     *  where a line of it is past what the exact arithmetic holds, or it holds nowhere. */
    private Derivation whereItStands(LinearForm<Quantity> form, ConstantComparison held) {
        return switch (held) {
            case ConstantComparison.Against(Rel rel, ExactRatio against) ->
                    form.minus(LinearForm.constant(against))
                            instanceof ExactAnswer.Held<LinearForm<Quantity>>(var line)
                            ? aRelation(Derivation.ComparisonReading.OVER_BOUND_VALUES, line, rel,
                                    Derivation.AComparisonRead.Facing.NOTHING_WRITTEN)
                            : null;
            case ConstantComparison.Both(var first, var second) -> joined(ConditionJoin.BOTH,
                    whereItStands(form, first), whereItStands(form, second));
            case ConstantComparison.Either(var first, var second) -> joined(ConditionJoin.EITHER,
                    whereItStands(form, first), whereItStands(form, second));
            case ConstantComparison.Settled _ -> null;
        };
    }

    /**
     * {@code stated}, read where every count it was read over is a number ({@link #answering}):
     * past that, a statement counted something that answered nothing, and comes out no way.
     */
    private Derivation whereItsCountsAnswer(Derivation stated) {
        if (stated == null || Derivation.readOff(stated) instanceof Derivation.Stopped
                || answering.contents().isEmpty()) {
            return stated;
        }
        Derivation answered = null;
        for (Derivation one : answering.contents().view()) {
            answered = answered == null ? one
                    : new Derivation.Joined(ConditionJoin.BOTH, answered, one);
        }
        return new Derivation.WhereItAnswers(answered, stated);
    }

    /** The numbers of the input {@code forms} are over, the ones what an operation answers is
     *  made of among them, which is what a comparison read through them names however much of it
     *  cancels. */
    private static Set<NumericTerm> ofTheInputIn(List<LinearForm<Quantity>> forms) {
        Set<NumericTerm> out = new LinkedHashSet<>();
        for (LinearForm<Quantity> form : forms) {
            for (Quantity atom : form.coefs().keySet()) {
                if (atom instanceof DecisionAtom.OfTheInput(NumericTerm term, var _)) {
                    out.add(term);
                } else if (atom instanceof Quantity.WhatAnOperationAnswers answers) {
                    out.addAll(answers.positionsItIsMadeOf());
                } else if (atom instanceof Quantity.APieceOf piece) {
                    out.addAll(piece.positionsItIsMadeOf());
                } else if (atom instanceof Quantity.ThePieceAt piece) {
                    out.addAll(piece.positionsItIsMadeOf());
                } else if (atom instanceof Quantity.IsAmongThePieces among) {
                    out.addAll(among.positionsItIsMadeOf());
                }
            }
        }
        return out;
    }

    /**
     * {@code left states right} over the quantities a condition is read over.
     *
     * <p>A side the reading stopped in may be what an operation answers of the input
     * ({@link Quantity.WhatAnOperationAnswers}), and is read as that where the two sides come to
     * one value against another made of positions apart, or to one value on both
     * ({@link #answeredApart}). A side stopped in is one no form was read of, or a name for a value
     * whose making the reading stopped at, which is the same value under a name. A constant or a
     * sum beside such an answer is a line on it, which nothing here draws, so the side stays where
     * the reading stopped.
     */
    private Derivation overQuantitiesCounting(ASide left, ASide right, Rel states) {
        List<LinearForm<Quantity>> sides = new ArrayList<>();
        List<Denotation> calls = new ArrayList<>();
        List<Quantity> pieces = new ArrayList<>();
        Derivation unread = null;
        for (ASide each : List.of(left, right)) {
            Denotation side = each.whole();
            // A form of several values, or a constant: each value read as itself and none as the
            // whole of a side, so no product of two is read in it and no value is taken for what
            // an operation answers.
            if (side == null && each instanceof ASide.AForm(LinearForm<Core> written,
                                                            InputReads at)) {
                LinearForm<Quantity> form = LinearForm.constant(written.constant());
                for (Map.Entry<Core, ExactRatio> number : written.coefs().entrySet()) {
                    switch (AffineForms.outcome(number.getKey(), at, quantities())) {
                        case AffineForms.Outcome.Composed<Quantity, InputReads>(var read) -> {
                            LinearForm<Quantity> before = form;
                            switch (read.times(number.getValue()).flatMap(before::plus)) {
                                case ExactAnswer.Held<LinearForm<Quantity>>(var held) -> form = held;
                                case ExactAnswer.Unheld<LinearForm<Quantity>>(UnheldNumber why) -> {
                                    return new Derivation.Stopped(
                                            new WhyUnread.ANumberNotHeld(why), false);
                                }
                            }
                        }
                        case AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped -> {
                            if (abortsAt(stopped)) {
                                return new Derivation.TheRunStopsHere();
                            }
                            Derivation stop = new Derivation.Stopped(elementsMet.get().crowded()
                                    ? new WhyUnread.TwoElementsOfOneContainer()
                                    : noFormOf(stopped), false);
                            return unread != null ? unread : stop;
                        }
                    }
                }
                sides.add(form);
                calls.add(null);
                pieces.add(null);
                continue;
            }
            AffineForms.Outcome<Quantity, InputReads> outcome;
            try (Restore _ = sideAsWritten.set(Core.withoutStanding(side.at().standing(
                    side.value(), read.rules().symbols(), read.rules().newtypes()).value()))) {
                outcome = AffineForms.outcome(side.value(), side.at(), quantities());
            }
            switch (outcome) {
                case AffineForms.Outcome.Composed<Quantity, InputReads>(var form) -> {
                    // A value a walk was handed, such as a piece a closure wrapped, is a name for a
                    // value and may be a piece of a string.
                    Quantity piece = soleQuantity(form) instanceof Quantity.OfABinding
                            && !elementsMet.get().crowded() ? aPieceOrTheOneAtAnIndex(side) : null;
                    sides.add(form);
                    calls.add(piece == null && madeOfWhereItStopped(form) ? callOf(side) : null);
                    pieces.add(piece);
                }
                case AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped -> {
                    if (abortsAt(stopped)) {
                        return new Derivation.TheRunStopsHere();
                    }
                    // A comparison of two elements of one container is read of neither: they
                    // stand at one position, and a form would hold them as one number.
                    Derivation stop = new Derivation.Stopped(elementsMet.get().crowded()
                            ? new WhyUnread.TwoElementsOfOneContainer() : noFormOf(stopped), false);
                    // Only the call of an operation may be what one answers, or a piece of the
                    // string a statement about some piece is read of; nothing is read past any
                    // other stop.
                    Denotation call = elementsMet.get().crowded() ? null : callOf(side);
                    Quantity piece = call != null || elementsMet.get().crowded() ? null
                            : aPieceOrTheOneAtAnIndex(side);
                    if (call == null && piece == null) {
                        return unread != null ? unread : stop;
                    }
                    unread = unread != null ? unread : stop;
                    sides.add(null);
                    calls.add(call);
                    pieces.add(piece);
                }
            }
        }
        LinearForm<Quantity> form = null;
        if (calls.stream().anyMatch(Objects::nonNull) || pieces.stream().anyMatch(Objects::nonNull)) {
            Related related = answeredApart(sides, calls, pieces, states);
            if (related != null) {
                sides = related.sides();
                form = related.form();
            } else if (unread != null) {
                return unread;
            }
        }
        if (form == null) {
            switch (FormsReadApart.difference(sides.get(0), sides.get(1))) {
                case ExactAnswer.Held<LinearForm<Quantity>>(LinearForm<Quantity> held) ->
                        form = held;
                case ExactAnswer.Unheld<LinearForm<Quantity>>(UnheldNumber why) -> {
                    return new Derivation.Stopped(new WhyUnread.ANumberNotHeld(why), false);
                }
            }
        }
        if (form.coefs().isEmpty()) {
            return new Derivation.ACutThatCutsNothing(states.holds(form.constant().signum()),
                    ofTheInputIn(sides));
        }
        return aRelation(Derivation.ComparisonReading.OVER_BOUND_VALUES, form, states,
                counting.get().view(), Derivation.AComparisonRead.Facing.AS_WRITTEN);
    }

    /** The two sides of a comparison read with what an operation answers, and the form they come
     *  to. */
    private record Related(List<LinearForm<Quantity>> sides, LinearForm<Quantity> form) {}

    /**
     * The sides of a comparison with each of {@code calls} read as what its operation answers, where
     * they come to one value against another made of positions apart
     * ({@link #relatesPositionsApart}) or to one value on both — or null where they do not.
     *
     * <p>{@code asRead} is what each side was read as, null where the reading stopped in it, and
     * {@code calls} the call each may be read as instead, null where there is none.
     *
     * <p>Not where {@code states} draws a line. Two values that count to a number held in order
     * are a line on their difference, as {@code x < y} is, and a row at a point of it needs a value
     * of each side there — which nothing here writes for what an operation answers, so the
     * arithmetic says where it stopped. Two values being one, or not, draws no line whatever they
     * count to, and two values that count to nothing draw none however they are held.
     *
     * <p>Asked once both sides were read, so nothing of the comparison is read after what this
     * meets reading the arguments. Those are read beside what the sides met, so an argument naming
     * another element of a container already read of is refused there, as it is in any reading of
     * the two.
     */
    private Related answeredApart(List<LinearForm<Quantity>> asRead, List<Denotation> calls,
                                  List<Quantity> pieces, Rel states) {
        if (states != Rel.EQ && states != Rel.NE && calls.stream().anyMatch(call -> call != null
                && Carrier.ofValue(call.value().type(), read.rules().declarations())
                        instanceof Carrier carrier && carrier.counts())) {
            return null;
        }
        List<LinearForm<Quantity>> sides = new ArrayList<>();
        boolean answered = false;
        for (int i = 0; i < asRead.size(); i++) {
            Quantity answers = pieces.get(i) != null ? pieces.get(i)
                    : calls.get(i) == null ? null : whatAnOperationAnswers(calls.get(i));
            if (answers == null && asRead.get(i) == null) {
                return null;
            }
            sides.add(answers != null ? LinearForm.atom(answers) : asRead.get(i));
            answered |= answers != null;
        }
        LinearForm<Quantity> form =
                FormsReadApart.difference(sides.get(0), sides.get(1)).orNull();
        return !answered || form == null
                || !(form.coefs().isEmpty() || relatesPositionsApart(form))
                ? null : new Related(sides, form);
    }

    /** The one quantity {@code form} is, weighed by one and moved by nothing — or null where it
     *  is anything else. */
    private static Quantity soleQuantity(LinearForm<Quantity> form) {
        return form.constant().signum() == 0 && form.coefs().size() == 1
                && ExactRatio.ONE.equals(form.coefs().values().iterator().next())
                ? form.coefs().keySet().iterator().next() : null;
    }

    /** Whether {@code form} is a name for a value whose making the reading stopped at, and
     *  nothing besides. */
    private static boolean madeOfWhereItStopped(LinearForm<Quantity> form) {
        return soleQuantity(form) instanceof Quantity.OfABinding bound && bound.madeOf().isPresent();
    }

    /** Where {@code side} stands, where that is the application of an operation of the library to
     *  something — or null where it is not. */
    private Denotation callOf(Denotation side) {
        Denotation stands = side.at().standing(side.value(), read.rules().symbols(),
                read.rules().newtypes());
        return AnOperationApplied.of(Core.withoutStanding(stands.value()))
                instanceof AnOperationApplied applied
                && applied.operation() instanceof ValueName.Stdlib && !applied.args().isEmpty()
                ? stands : null;
    }

    /**
     * What the operation applied at {@code call} answers of values of the input, where it says
     * nothing of its answer as a number of them — or null where it does.
     *
     * <p>An operation that takes a number of its argument, or is defined by cases, is read as that
     * number or on each case, and is none of these. Every argument has to be one value of the
     * input, or another such answer: an argument that comes to anything else — a constant, a sum,
     * what a dependency answered — leaves the call unread.
     */
    private Quantity.WhatAnOperationAnswers whatAnOperationAnswers(Denotation call) {
        return whatAnOperationAnswers(call, new OperationsAnswered());
    }

    /**
     * What each call one question about an operation's answer came to, by the call and the
     * environment it was read in, as the objects they are. A call is read in one environment to one
     * answer however many arguments of the calls above it name it, so a chain of calls each given
     * the one before it, or the two before it, is read once for each call rather than once for each
     * way down to it.
     */
    private static final class OperationsAnswered {

        private final Map<Core, Map<InputReads, Optional<Quantity.WhatAnOperationAnswers>>> by =
                new IdentityHashMap<>();

        /** What {@code call} came to in {@code at}, where it was asked there: empty where it came
         *  to none, and null where it was not asked. */
        Optional<Quantity.WhatAnOperationAnswers> asked(Core call, InputReads at) {
            Map<InputReads, Optional<Quantity.WhatAnOperationAnswers>> inAt = by.get(call);
            return inAt == null ? null : inAt.get(at);
        }

        void answered(Core call, InputReads at, Quantity.WhatAnOperationAnswers answer) {
            by.computeIfAbsent(call, _ -> new IdentityHashMap<>()).put(at, Optional.ofNullable(answer));
        }
    }

    private Quantity.WhatAnOperationAnswers whatAnOperationAnswers(
            Denotation call, OperationsAnswered answered) {
        Core asked = Core.withoutStanding(call.value());
        Optional<Quantity.WhatAnOperationAnswers> already = answered.asked(asked, call.at());
        if (already != null) {
            return already.orElse(null);
        }
        Quantity.WhatAnOperationAnswers answer = whatAnOperationAnswersAfresh(call, answered);
        answered.answered(asked, call.at(), answer);
        return answer;
    }

    private Quantity.WhatAnOperationAnswers whatAnOperationAnswersAfresh(
            Denotation call, OperationsAnswered answered) {
        AnOperationApplied applied = AnOperationApplied.of(Core.withoutStanding(call.value()));
        ValueName.Stdlib operation = (ValueName.Stdlib) applied.operation();
        BoundOperationFacts facts = DefaultBoundOperationFacts.get();
        if (facts.takenAs(operation) != null || !facts.isDefinedByCases(operation).isEmpty()) {
            return null;
        }
        List<Quantity> of = new ArrayList<>();
        for (Core argument : applied.args()) {
            // A string is followed by the structure it is made by, and a number by the arithmetic:
            // asked of the arithmetic, every link of a chain of joined texts follows the chain
            // under it again.
            Quantity one = Type.STRING.equals(argument.type())
                    ? valueOfAString(argument, call.at(), answered)
                    : valueOfTheInput(argument, call.at(), answered);
            if (one == null) {
                return null;
            }
            of.add(one);
        }
        return new Quantity.WhatAnOperationAnswers(operation, of);
    }

    /**
     * {@code argument}, a string read in {@code at}, as the value of the input it is or what an
     * operation answers of one — or null where it is neither.
     *
     * <p>Asked of the structure and not of the arithmetic ({@link #valueOfTheInput}): the
     * arithmetic follows a name to what it was given, and a string made of a chain of joined
     * texts is followed link by link for every link it is asked about.
     */
    private Quantity valueOfAString(Core argument, InputReads at) {
        return valueOfAString(argument, at, new OperationsAnswered());
    }

    private Quantity valueOfAString(Core argument, InputReads at, OperationsAnswered answered) {
        if (at.pathOf(argument, read.rules().newtypes())
                instanceof ValuesAt.At(TermPath held)) {
            return new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(held));
        }
        return callOf(new Denotation(argument, at)) instanceof Denotation inner
                ? whatAnOperationAnswers(inner, answered) : null;
    }

    /** {@code argument}, read in {@code at}, as a number of the input or what an operation
     *  answers of one — or null where it is neither. */
    private Quantity valueOfTheInput(Core argument, InputReads at) {
        return valueOfTheInput(argument, at, new OperationsAnswered());
    }

    private Quantity valueOfTheInput(Core argument, InputReads at, OperationsAnswered answered) {
        return AffineForms.outcome(argument, at, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                        LinearForm<Quantity> form)
                && soleQuantity(form) instanceof DecisionAtom.OfTheInput input ? input
                : callOf(new Denotation(argument, at)) instanceof Denotation inner
                        ? whatAnOperationAnswers(inner, answered) : null;
    }

    /**
     * Whether {@code form} weighs one value against another and nothing else, each a number of the
     * input or what an operation answers of the input, the two made of positions apart.
     *
     * <p>{@code d == String.lowercase(s)} relates {@code d} to {@code s} as {@code d == s} does:
     * whatever {@code s} holds, some {@code d} meets it and some does not. Under {@code
     * String.lowercase(s) == String.uppercase(s)} both values are made of {@code s}, and what holds
     * there is which values {@code s} holds — a division of {@code s} this does not read. Positions
     * bearing on each other ({@link TermPath#bearsOn}) are the same position for this: a field of
     * {@code s} is a part of what {@code s} holds, and {@code s} narrowed to a case is {@code s}.
     */
    private static boolean relatesPositionsApart(LinearForm<Quantity> form) {
        if (form.constant().signum() != 0 || form.coefs().size() != 2) {
            return false;
        }
        List<List<TermPath>> sides = new ArrayList<>();
        ExactRatio weighed = null;
        for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
            List<NumericTerm> terms = switch (each.getKey()) {
                case DecisionAtom.OfTheInput(NumericTerm term, var _) -> List.of(term);
                case Quantity.WhatAnOperationAnswers answers -> answers.positionsItIsMadeOf();
                case Quantity.APieceOf piece -> piece.positionsItIsMadeOf();
                case Quantity.ThePieceAt piece -> piece.positionsItIsMadeOf();
                default -> null;
            };
            if (terms == null) {
                return false;
            }
            sides.add(terms.stream().flatMap(term -> term.placesReadOff().stream()).toList());
            if (weighed == null) {
                weighed = each.getValue();
                continue;
            }
            ExactRatio cancelled = weighed.plus(each.getValue()).orNull();
            if (cancelled == null || cancelled.signum() != 0) {
                return false;
            }
        }
        for (TermPath p : sides.get(0)) {
            for (TermPath q : sides.get(1)) {
                if (p.bearsOn(q)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * {@code form states 0}, read by {@code by}, written the one way every writing of a relation
     * comes to ({@link Relation.OneWay}).
     *
     * @param written how {@code form} faces the two sides of what was written: the left less the
     *                right, the other way about, or neither where no two written sides were read
     *                into it
     */
    private Derivation aRelation(Derivation.ComparisonReading by, LinearForm<Quantity> form,
                                 Rel states, Derivation.AComparisonRead.Facing written) {
        return aRelation(by, form, states, Map.of(), written);
    }

    /**
     * The same, holding how each count it names was read: the ones of {@code counted} it still
     * names — a count written on both sides comes to nought and names none.
     */
    private Derivation aRelation(Derivation.ComparisonReading by, LinearForm<Quantity> form,
                                 Rel states,
                                 Map<Quantity, Derivation.AComparisonRead.Counted> counted,
                                 Derivation.AComparisonRead.Facing written) {
        // The relation between the numbers: a product beside a factor of its own is the one
        // product, which numbers apart are the factors of, and each product stands where the
        // declarations of the input admit.
        form = ProductDeclarations.admittedIn(FactoredProducts.of(form), read);
        Relation.OneWay<Quantity> one = Relation.OneWay.of(form, states);
        // Turning the form to face the one way turns it against the written sides as well.
        Derivation.AComparisonRead.Facing facing = switch (written) {
            case NOTHING_WRITTEN -> written;
            case AS_WRITTEN -> Derivation.AComparisonRead.Facing.of(
                    Relation.OneWay.facesTheOtherWay(form));
            case TURNED -> Derivation.AComparisonRead.Facing.of(
                    !Relation.OneWay.facesTheOtherWay(form));
        };
        Relation.Affine relation = new Relation.Affine(one.form(), one.proposition());
        List<Derivation.AComparisonRead.Counted> named = new ArrayList<>();
        counted.forEach((count, how) -> {
            if (one.form().coefs().containsKey(count)) {
                named.add(how);
            }
        });
        return new Derivation.AComparisonRead(by, relation, one.holds(), named, facing);
    }

    /** The block a closure is, read where {@code container} stands. */
    private Function<Core, Core.Block> blocksAt(Denotation container) {
        return blocksAt(container, read.rules().symbols(), read.rules().newtypes());
    }

    /**
     * A container that is the lists a closure answered of each element of another put end to end,
     * where the closure's body is a choice with one arm writing one element and every other arm
     * writing none: an element of it exists where that arm is taken, and only there.
     *
     * @param assembled how the container is put together
     * @param choice    the closure's body, the choice
     * @param arm       which of its arms writes the element, as {@link Choice} numbers them
     */
    record WrittenByOneArm(ElementBindings.PiecesOfEachElement assembled, Choice.Node choice,
                           int arm) {}

    /**
     * {@link WrittenByOneArm} of {@code container}, its closures read through {@code blocks} — or
     * null where it is not so put together. Two arms writing, or an arm writing more than one, is
     * a container whose elements' existence turns on more than one arm, and is not one.
     */
    static WrittenByOneArm writtenByOneArm(Denotation container,
                                           Function<Core, Core.Block> blocks) {
        ElementBindings.PiecesOfEachElement assembled =
                ElementBindings.piecesOfEachElement(container.value(), blocks);
        if (assembled == null
                || assembled.piece() != PieceOfAnElement.WHAT_THE_CLOSURE_ANSWERS) {
            return null;
        }
        Choice.Node chosen = Choice.node(Core.withoutStanding(assembled.step().body()));
        if (chosen == null || chosen.choice().kind() == Choice.Kind.THE_ARGUMENTS) {
            return null;
        }
        Choice choice = chosen.choice();
        int writing = -1;
        for (int i = 0; i < choice.arms().size(); i++) {
            if (!(Core.withoutStanding(choice.arms().get(i).answers())
                    instanceof Core.ListLit list) || list.elements().size() > 1) {
                return null;
            }
            if (list.elements().size() == 1) {
                if (writing >= 0) {
                    return null;
                }
                writing = i;
            }
        }
        return writing < 0 ? null : new WrittenByOneArm(assembled, chosen, writing);
    }

    /** {@link WrittenByOneArm} of {@code container}, its closures read where it stands. */
    static WrittenByOneArm writtenByOneArm(Denotation container, Symbols symbols,
                                           DeclarationNewtypes newtypes) {
        return writtenByOneArm(container, blocksAt(container, symbols, newtypes));
    }

    private static Function<Core, Core.Block> blocksAt(Denotation container, Symbols symbols,
                                                       DeclarationNewtypes newtypes) {
        return closure -> Core.withoutStanding(container.at().standing(closure, symbols, newtypes)
                .value()) instanceof Core.Block block ? block : null;
    }

    /**
     * The value filed under the key of an entry, where {@code node} is the value a walk hands its
     * closure for each entry of a map built by filing under the key of each element of a list
     * ({@link KeyedAccumulation}) — or null where it is no such value.
     *
     * <p>The key of an element is one number of it, and what the elements of that key come to is
     * a number of the element the entry is about: how often the key occurs, for a counter, and the
     * end of the values its elements file, for an end kept. An element files under its own key, so
     * each element of a key reads the same number and some entry meets a statement exactly where
     * some element does.
     *
     * <p>The key and the value filed are read off the element the step is handed, and down one walk
     * of the list to the occurrences of the input it holds one value each of
     * ({@link InputReads#occurrencesOf}) as places standing there. A key read
     * anywhere else — off another walk's element, say — is the same for every element, and how
     * often it occurs is how many elements there are, not how many share a value. A key may wear
     * the value as a newtype, which keeps which keys are equal; the value an end is kept of may
     * not, since nothing says the newtype keeps the order.
     *
     * <p>A counter that never moves holds what it starts at under every key, whichever keys they
     * are, so it asks only that the map has an entry where the container has an element.
     */
    private LinearForm<Quantity> valueOfAnEntry(Core node, InputReads at) {
        Core container = at.containerOfTheElement(node);
        return container == null ? null : valueOfAnEntryOf(at.standing(container,
                read.rules().symbols(), read.rules().newtypes()));
    }

    /**
     * The value filed under the key of an entry, where {@code node} is what an arm of a lookup in
     * a map built so finds under one of that map's own keys — or null where it is anything else.
     *
     * <p>The key was read off the map, so the lookup finds the entry filed under it
     * ({@link InputReads#mapLookedUpUnderOneOfItsOwnKeys}): the value is the entry's
     * ({@link #valueOfAnEntry}), and the arm finding nothing is never taken.
     */
    private LinearForm<Quantity> valueUnderOneOfItsOwnKeys(Core node, InputReads at) {
        if (!(Core.withoutStanding(node) instanceof Core.Read name)
                || !(at.lookupOpenedBy(name.binding()) instanceof Denotation lookup)) {
            return null;
        }
        Denotation looked = lookup.at().mapLookedUpUnderOneOfItsOwnKeys(lookup.value(),
                read.rules().symbols(), read.rules().newtypes());
        return looked == null ? null : valueOfAnEntryOf(looked);
    }

    /** The value filed under the key of an entry of {@code whole}, where it is a map built by
     *  filing under the key of each element of a list — or null where it is not. */
    private LinearForm<Quantity> valueOfAnEntryOf(Denotation whole) {
        Symbols symbols = read.rules().symbols();
        DeclarationNewtypes newtypes = read.rules().newtypes();
        KeyedAccumulation filed = KeyedAccumulation.of(whole.value(), whole.at(), sides(),
                blocksAt(whole));
        if (filed == null) {
            return null;
        }
        if (filed.filed() instanceof KeyedAccumulation.Filed.Counted counted
                && counted.step().signum() == 0) {
            return whole.at().holdingSomethingWhere(filed.walked(), symbols, newtypes)
                    instanceof ValuesHeld.At ? LinearForm.constant(counted.first()) : null;
        }
        return switch (filed.filed()) {
            case KeyedAccumulation.Filed.Counted counted ->
                    counted(occurrencesOfTheKey(whole, filed), counted);
            case KeyedAccumulation.Filed.Kept kept -> {
                WhereFiled where = whereFiled(whole, filed);
                NumericTerm.ExtremeOfItsKey extreme = where == null || where.value() == null ? null
                        : NumericTerm.ExtremeOfItsKey.of(where.container(), where.key(),
                                where.value(), kept.extreme());
                if (extreme == null) {
                    yield gathered(whole, filed, kept.value(), kept.compared(),
                            new NumericTerm.GatheredUnderItsKey.Gathering.End(kept.extreme()));
                }
                yield readOnAnOrder(extreme)
                        ? LinearForm.atom(new DecisionAtom.OfTheInput(extreme)) : null;
            }
            case KeyedAccumulation.Filed.Summed summed -> gathered(whole, filed, summed.value(),
                    List.of(summed.added()), NumericTerm.GatheredUnderItsKey.Gathering.TOTAL);
            case KeyedAccumulation.Filed.SummedSinceAPut since -> {
                ElementsGathered gathered = elementsGathered(whole, filed, since.value(),
                        List.of(since.added()));
                NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut puts = gathered == null
                        ? null : putsOf(whole, filed, since, gathered);
                yield puts == null ? null : gathered(gathered, puts);
            }
        };
    }

    /** What the elements of each key come to by {@code gathering}, as a number of the input
     *  read on an order — or null where {@link #elementsGathered} reads none, or the term is
     *  not read on an order. */
    private LinearForm<Quantity> gathered(Denotation whole, KeyedAccumulation filed, Core value,
                                          List<Core> alike,
                                          NumericTerm.GatheredUnderItsKey.Gathering gathering) {
        ElementsGathered read = elementsGathered(whole, filed, value, alike);
        return read == null ? null : gathered(read, gathering);
    }

    /**
     * What the elements {@code read} reads come to by {@code gathering}, as a number of the input
     * read on an order — or null where the term is not read on an order.
     *
     * <p>A number of the input beside every element is put back as many times as there are
     * elements for a total, and once for an end. Where an element may put its number in place of
     * the ones before, how many are added after it is no number of the row, so none is.
     */
    private LinearForm<Quantity> gathered(ElementsGathered read,
                                          NumericTerm.GatheredUnderItsKey.Gathering gathering) {
        if (gathering instanceof NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut
                && !read.beside().equals(LinearForm.constant(ExactRatio.ZERO))) {
            return null;
        }
        LinearForm<Quantity> ofThePlace = endOfAMultipleOfAPlace(read, gathering);
        if (ofThePlace != null) {
            return ofThePlace;
        }
        NumericTerm term = NumericTerm.GatheredUnderItsKey.spelled(read.elements(), read.key(),
                read.number(), read.each(), gathering, read.selection(), this::stepsAt);
        if (!readOnAnOrder(term)) {
            return null;
        }
        // What stands beside every element is put back as the gathering puts it back.
        LinearForm<NumericTerm> moved = new ElementComputation(read.number(), read.beside())
                .gathered(gathering instanceof NumericTerm.GatheredUnderItsKey.Gathering.Total
                        ? ElementComputation.Gathering.A_TOTAL
                        : ElementComputation.Gathering.AN_END, term);
        if (moved == null) {
            return null;
        }
        return ofTheInput(moved);
    }

    /** The steps {@code operation} counts of the value at {@code position}, made against the type
     *  that stands there — or null where the operation counts none of it. */
    private NumericTerm.WholeUnitsOf stepsAt(ValueName.Stdlib operation, TermPath position) {
        return NumericTerm.WholeUnitsOf.of(operation, position,
                read.domain().typeAt(position, read.rules()), read.rules().inners(),
                read.rules().declarations());
    }

    /** {@code form}, each number of which is a number of the input, as a form of quantities. */
    private static LinearForm<Quantity> ofTheInput(LinearForm<NumericTerm> form) {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        form.coefs().forEach((each, by) -> coefs.put(new DecisionAtom.OfTheInput(each), by));
        return new LinearForm<>(form.constant(), coefs);
    }

    /**
     * The end of {@code w·p + c} over the elements of a key as {@code w} times the end of {@code p}
     * and {@code c} beside it — or null where the number is not a multiple of one place and a
     * constant, or no such multiple is read.
     *
     * <p>A multiple by a positive number keeps the order of the numbers, and by a negative one
     * turns it over, so the least of {@code -p} is the negation of the greatest of {@code p}. The
     * end then stands as the end of the place, which is the number the order of the place and what
     * the declarations leave it speak of; the multiple of it is the weight of the term.
     *
     * <p>What stands beside every element is no part of what the element is weighed: it is the
     * same for every element and is added to the end once, as it is. So the end of the place is
     * read with nothing beside it, weighed, and the constant and the number beside are added to
     * that.
     */
    private LinearForm<Quantity> endOfAMultipleOfAPlace(
            ElementsGathered read, NumericTerm.GatheredUnderItsKey.Gathering gathering) {
        ElementValue.MultipleOfPlaces multiple = read.number().asAPlace() != null ? null
                : ElementValue.asAMultipleOfPlaces(read.number());
        if (!(gathering instanceof NumericTerm.GatheredUnderItsKey.Gathering.End(Extreme extreme))
                || multiple == null || (multiple.weight().equals(ExactRatio.ONE)
                && multiple.constant().isZero())) {
            return null;
        }
        ElementsGathered ofThePlaces = new ElementsGathered(read.elements(), read.key(),
                multiple.ofPlaces(), LinearForm.constant(ExactRatio.ZERO), read.each(),
                read.selection(), read.walked());
        LinearForm<Quantity> end = gathered(ofThePlaces,
                new NumericTerm.GatheredUnderItsKey.Gathering.End(
                        multiple.weight().signum() < 0 ? extreme.other() : extreme));
        if (end == null || !(end.times(multiple.weight())
                instanceof ExactAnswer.Held<LinearForm<Quantity>>(LinearForm<Quantity> scaled))) {
            return null;
        }
        return LinearForm.sum(List.of(scaled, LinearForm.constant(multiple.constant()),
                ofTheInput(read.beside()))).orNull();
    }

    /**
     * The elements {@code read} reads gathered for the key an input holds at {@code asked}, which
     * is the number the lookup of that key finds ({@link #valueLookedUpUnderAKey}) — or null where
     * {@link #elementsGathered} read none.
     */
    private static NumericTerm.GatheredUnderAKey gatheredUnderAKey(
            ElementsGathered read, NumericTerm.GatheredUnderItsKey.Gathering gathering,
            TermPath asked) {
        // A key asked for is counted among every occurrence, and says nothing of which a
        // statement kept; and a number beside every element after a put is added as many times
        // as there are elements after it, which is no number of the row.
        return read == null || !read.beside().coefs().isEmpty() || read.selection() != null
                || (gathering instanceof NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut
                        && read.beside().constant().signum() != 0)
                ? null : NumericTerm.GatheredUnderAKey.of(read.elements(), read.key(), read.number(),
                        read.each(), gathering, asked);
    }

    /**
     * Where the elements a fold files stand, the way from one to its key, and the number each
     * contributes.
     *
     * @param number    what each element contributes of itself, read of it where it stands
     * @param beside    the numbers of the input added to it, the same for every element
     * @param each      what one element's number stands as
     * @param selection the occurrences filed where a statement keeps some of them, or null where
     *                  every one is
     * @param walked    what each element the fold walks is made of, which every number of the
     *                  element is read through
     */
    private record ElementsGathered(TermPath elements, ElementKey key,
                                    ElementValue number, LinearForm<NumericTerm> beside,
                                    Type each, KeptOccurrences selection,
                                    InputReads.WalkedElement walked) {}

    /**
     * Where the elements a fold files stand, and the key and the number of each — or null where
     * something in {@code alike} is another number of the element, the list is not every
     * occurrence of elements standing at a place of the input, or the key is no way of fields
     * from where they stand.
     *
     * <p>Where the elements stand is the walk's answer about the element itself ({@link
     * OnePerElement.ReadOff#ITSELF}, read down {@link InputReads#occurrencesOf} with the key), and
     * every number of the element is read from there: an element that is the value standing at a
     * place holds at each field what that place holds there. An element a walk made of an element
     * of the input is read as what it was made of, through the names the walks hand it by
     * ({@link #walkedElementOf}).
     *
     * <p>A list some of whose elements a statement keeps files those it keeps, and the statement
     * is read as a count of the kept ones reads it ({@link #selectedBy}).
     *
     * @param alike what the step files or compares as the same number of each element as
     *              {@code value}: a total adds it, an end is chosen against it
     */
    private ElementsGathered elementsGathered(Denotation whole, KeyedAccumulation filed,
                                              Core value, List<Core> alike) {
        InputReads.WalkedElement walked = walkedElementOf(whole, filed);
        if (walked == null) {
            return null;
        }
        ElementKey key = whole.at().keyOf(filed.key(), walked, read.rules().symbols(),
                read.rules().newtypes());
        if (key == null) {
            return null;
        }
        Selection selected = selectedBy(walked.keptBy());
        if (selected == null) {
            return null;
        }
        ElementComputation number = InputNumber.computedOfTheElementBeside(value, walked,
                whole.at(), read.rules());
        if (number == null) {
            return null;
        }
        for (Core each : alike) {
            if (!number.equals(InputNumber.computedOfTheElementBeside(each, walked, whole.at(),
                    read.rules()))) {
                return null;
            }
        }
        return new ElementsGathered(walked.elements(), key, number.relative(),
                number.invariant(), TypeOps.base(value.type(), read.rules().inners()),
                selected.kept(), walked);
    }

    /**
     * The elements a fold files under a key, where {@code whole} is a fold filing each element
     * under the key its case chooses ({@link ElementKey.ByCase}): the container they are the
     * elements of, the value the key is, and what kept some of them on the way — or null where
     * {@code whole} is no such fold, the key is one place of every element, or the elements are
     * no container's own.
     */
    private ChosenKey keyChosenByCase(Denotation whole) {
        KeyedAccumulation filed = KeyedAccumulation.of(whole.value(), whole.at(), sides(),
                blocksAt(whole));
        InputReads.WalkedElement walked = filed == null ? null : walkedElementOf(whole, filed);
        if (walked == null || !(whole.at().keyOf(filed.key(), walked, read.rules().symbols(),
                read.rules().newtypes()) instanceof ElementKey.ByCase key)) {
            return null;
        }
        List<TermPath> holding = walked.elements().containersHoldingIt();
        if (holding.isEmpty() || !holding.getLast().element().equals(walked.elements())) {
            return null;
        }
        return new ChosenKey(holding.getLast(),
                new Quantity.TheValue.ChosenByCase(walked.elements(), key), walked.keptBy());
    }

    /** What {@link #keyChosenByCase} found: where the elements are, the value they are filed
     *  under, and the calls that kept some of them. */
    private record ChosenKey(TermPath container, Quantity.TheValue.ChosenByCase value,
                             List<Denotation> keptBy) {}

    /**
     * What each element the fold {@code filed} walks is made of: the value standing at a place of
     * the input, where the walk's answer about the element itself is that place ({@link
     * OnePerElement.ReadOff#ITSELF}, read down {@link InputReads#occurrencesOf}); and otherwise
     * the value the walks beneath made of an element of the input ({@link
     * InputReads#walkedElementOf}) — or null where it is neither.
     */
    private InputReads.WalkedElement walkedElementOf(Denotation whole, KeyedAccumulation filed) {
        BindingId element = filed.element().binding();
        InputReads.Occurrences placed = occurrencesOf(whole, filed,
                List.of(OnePerElement.ReadOff.ITSELF));
        if (placed != null && placed.reads().getFirst() instanceof InputReads.Occurrences.Read.At(
                TermPath elements, boolean wrapped) && !wrapped) {
            return whole.at().walkedAsItStands(elements, element, placed.keptBy());
        }
        return whole.at().walkedElementOf(filed.walked(), element,
                this::theListAKeepingCallKeepsSomeOf, read.rules().symbols(),
                read.rules().newtypes());
    }

    /**
     * The value an arm of a lookup of a key opens, where the map is one a fold built by filing a
     * counter, a total or an end under the key of each element of a list ({@link
     * KeyedAccumulation}) — or null where it is not.
     *
     * <p>The key asked for is no key of an entry: it occurs among the elements as often as some of
     * them have it for their key, which is none where the lookup answers nothing. The arm is
     * opened where some element does, and the counter there is what it starts at, with the step
     * added once for each occurrence after the first. The elements counted are the ones the
     * lookup's own presence is read over, so the arm and the count are of one statement.
     * A total or an end is what the elements of that key come to ({@link
     * #gatheredLookedUp}), and no number where none has it.
     */
    private LinearForm<Quantity> valueLookedUpUnderAKey(Core node, InputReads readIn) {
        if (!(Core.withoutStanding(node) instanceof Core.Read name)
                || !(readIn.lookupOpenedBy(name.binding())
                        instanceof Denotation(Core lookup, InputReads at))) {
            return null;
        }
        AnOperationApplied applied = AnOperationApplied.of(lookup);
        Core map = applied == null ? null : KeyedAccumulation.mapOf(applied);
        if (map == null) {
            return null;
        }
        Denotation whole = at.standing(map, read.rules().symbols(), read.rules().newtypes());
        KeyedAccumulation filed = KeyedAccumulation.of(whole.value(), whole.at(), sides(),
                blocksAt(whole));
        if (filed == null) {
            return null;
        }
        return switch (filed.filed()) {
            case KeyedAccumulation.Filed.Counted counted ->
                    counting.get() == null ? null
                            : counterLookedUp(lookup, applied, whole, filed, counted, at);
            case KeyedAccumulation.Filed.Kept kept -> gatheredLookedUp(applied, whole, filed,
                    kept.value(), kept.compared(),
                    _ -> new NumericTerm.GatheredUnderItsKey.Gathering.End(kept.extreme()), at);
            case KeyedAccumulation.Filed.Summed summed -> gatheredLookedUp(applied, whole, filed,
                    summed.value(), List.of(summed.added()),
                    _ -> NumericTerm.GatheredUnderItsKey.Gathering.TOTAL, at);
            case KeyedAccumulation.Filed.SummedSinceAPut since -> gatheredLookedUp(applied,
                    whole, filed, since.value(), List.of(since.added()),
                    each -> putsOf(whole, filed, since, each), at);
        };
    }

    /** Where the elements {@code gathered} reads put their number in place of the ones before,
     *  as {@code since} says, in the order the fold {@code filed} hands them
     *  ({@link InputReads#putsOf}). */
    private NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut putsOf(
            Denotation whole, KeyedAccumulation filed,
            KeyedAccumulation.Filed.SummedSinceAPut since, ElementsGathered gathered) {
        return whole.at().putsOf(since.puts(), gathered.walked(), filed.walked(),
                filed.inTheListsOrder(), read.rules().symbols(), read.rules().newtypes());
    }

    /**
     * What the elements of the key asked for come to by {@code gathering}, where the map is one a
     * fold built by filing what each element holds under its key and keeping the total or an end
     * of it ({@link KeyedAccumulation}) — or null where that is not read.
     *
     * <p>The key asked for is no key of an entry, and the number is of the elements holding it
     * ({@link NumericTerm.GatheredUnderAKey}): none where the lookup answers nothing. The arm
     * finding something is opened by the lookup's own presence, which is read over the same
     * elements, so the arm and what it opens are of one statement.
     */
    private LinearForm<Quantity> gatheredLookedUp(
            AnOperationApplied applied, Denotation whole, KeyedAccumulation filed, Core value,
            List<Core> alike,
            Function<ElementsGathered, NumericTerm.GatheredUnderItsKey.Gathering> gathering,
            InputReads at) {
        if (applied.args().size() != 2
                || !(at.pathOf(applied.args().getFirst(), read.rules().newtypes())
                        instanceof ValuesAt.At(TermPath asked))) {
            return null;
        }
        ElementsGathered gathered = elementsGathered(whole, filed, value, alike);
        NumericTerm.GatheredUnderItsKey.Gathering by = gathered == null ? null
                : gathering.apply(gathered);
        NumericTerm.GatheredUnderAKey term = by == null ? null
                : gatheredUnderAKey(gathered, by, asked);
        return term != null && readOnAnOrder(term)
                ? LinearForm.atom(new DecisionAtom.OfTheInput(term)) : null;
    }

    private LinearForm<Quantity> counterLookedUp(
            Core lookup, AnOperationApplied applied, Denotation whole, KeyedAccumulation filed,
            KeyedAccumulation.Filed.Counted counted, InputReads at) {
        if (counted.step().signum() == 0) {
            return LinearForm.constant(counted.first());
        }
        Derivation.SomeElementMeeting meeting = someElementMeetingIn(
                observe(lookup, AnswerAspect.PRESENCE, at));
        if (meeting == null) {
            // The key asked for may occur among the lists of an outer list put end to end, which
            // no one container holds: the counter is read of the count the lookup's presence is
            // read of.
            NumericTerm.OccurrencesOfAKey across = applied.args().size() == 2
                    ? occurrencesOfTheKeyAskedFor(whole, filed, applied.args().getFirst(), at)
                    : null;
            return across != null && counted.first().plus(counted.step().negated())
                    instanceof ExactAnswer.Held<ExactRatio>(ExactRatio constant)
                    ? new LinearForm<>(constant,
                            Map.of(new DecisionAtom.OfTheInput(across), counted.step())) : null;
        }
        if (!meeting.holds()) {
            return null;
        }
        Derivation ofTheElement = asAComparisonOfTwoOrderedValues(meeting.ofTheElement());
        Quantity count = howMany(new Quantity.Elements.OfOne(meeting.container()),
                Optional.empty(), Proposition.whereItHolds(tried(ofTheElement)), ofTheElement);
        if (count == null) {
            return null;
        }
        return counted.first().plus(counted.step().negated())
                instanceof ExactAnswer.Held<ExactRatio>(ExactRatio constant)
                ? new LinearForm<>(constant, Map.of(count, counted.step())) : null;
    }

    /**
     * {@code read}, where it says two positions of the input are one value and both stand on an
     * order, as their difference being nought — the statement a row is composed for as it is for
     * any other comparison of two values on an order, numbers and strings alike — and
     * {@code read} itself where it says anything else, which a position on no order does.
     */
    private Derivation asAComparisonOfTwoOrderedValues(Derivation read) {
        if (read instanceof Derivation.ReadThrough(Derivation step, ElementsNamed names)) {
            Derivation stated = asAComparisonOfTwoOrderedValues(step);
            return stated == step ? read : Derivation.ReadThrough.of(stated, names);
        }
        if (read instanceof Derivation.OfItsOwnElement(DecisionSubject container,
                                                       ElementsNamed given, Derivation step)) {
            Derivation stated = asAComparisonOfTwoOrderedValues(step);
            return stated == step ? read
                    : new Derivation.OfItsOwnElement(container, given, stated);
        }
        if (read instanceof Derivation.OfWhatWasKept(Derivation ofTheElement,
                                                     List<Derivation> kept)) {
            Derivation stated = asAComparisonOfTwoOrderedValues(ofTheElement);
            return stated == ofTheElement ? read : new Derivation.OfWhatWasKept(stated, kept);
        }
        if (read instanceof Derivation.Joined(var how, Derivation left, Derivation right)) {
            Derivation one = asAComparisonOfTwoOrderedValues(left);
            Derivation other = asAComparisonOfTwoOrderedValues(right);
            return one == left && other == right ? read
                    : new Derivation.Joined(how, one, other);
        }
        Derivation asADifference = asADifferenceOfTwoOrderedValues(read);
        return asADifference == null ? read : asADifference;
    }

    /**
     * {@code read} as the difference of its two values being nought, where it concludes that two
     * positions on an order are one value or are not — or null where it concludes anything else.
     *
     * <p>Asked of the step the names it was read through were taken off, as every part of it is
     * until a wrapper tells it: so each value is the one at its position, and which element each
     * is, the wrapper tells the difference's numbers as it would have told the statement's.
     */
    private Derivation asADifferenceOfTwoOrderedValues(Derivation read) {
        if (!(tried(read) instanceof Proposition.SameValue(
                DecisionSubject.AnInput(TermPath one, ValueIdentity oneIs),
                Operand.At<DecisionSubject>(
                        DecisionSubject.AnInput(TermPath other, ValueIdentity otherIs)),
                boolean holds, var _))) {
            return null;
        }
        // One position inside an element, said of twice, is one number only where both are that
        // one element, and which element each is, is not settled here: a law's statement of an
        // element beside the element a name was handed is told by where each stands, and which of
        // them is the quantifier's own is said only by what goes over them. Their difference is
        // nought only where they are one, so it is not written for them.
        if (one.equals(other) && ElementsNamed.Slot.innermostOf(one) != null) {
            return null;
        }
        NumericTerm left = new NumericTerm.ValueOf(one);
        NumericTerm right = new NumericTerm.ValueOf(other);
        if (!readOnAnOrder(left) || !readOnAnOrder(right)) {
            return null;
        }
        // Each the value its subject was about: two elements of one container are two numbers.
        return aRelation(Derivation.ComparisonReading.AS_A_CUT,
                LinearForm.difference(new DecisionAtom.OfTheInput(left, oneIs),
                        new DecisionAtom.OfTheInput(right, otherIs)),
                holds ? Rel.EQ : Rel.NE, Derivation.AComparisonRead.Facing.NOTHING_WRITTEN);
    }

    /**
     * The reading of some element meeting a statement that {@code read} comes to, where it is a
     * law's reading of a lookup's presence — or null where it is none.
     *
     * <p>The wrappers a law's reading of {@code Map.get} comes in are the ones named here, and
     * what a wrapper not named hides is not found: the count is then left unread, never read of
     * another statement. {@code AFoldThatFilesACounterUnderEachKeyAnswersAnyKeyAskedOfItTest}
     * holds the line a lookup draws to be there, so a wrapper added to that reading fails it.
     */
    private static Derivation.SomeElementMeeting someElementMeetingIn(Derivation read) {
        return switch (read) {
            case Derivation.AChoiceAt(var _, Derivation choice) -> someElementMeetingIn(choice);
            case Derivation.ThroughABinding(Derivation value) -> someElementMeetingIn(value);
            case Derivation.ReadThrough(Derivation step, var _) -> someElementMeetingIn(step);
            case Derivation.ByALaw(var _, var _, Derivation of) -> someElementMeetingIn(of);
            case Derivation.ALawQuantifies(var _, Derivation meeting) ->
                    someElementMeetingIn(meeting);
            case Derivation.SomeElementMeeting meeting -> meeting;
            default -> null;
        };
    }

    /**
     * Where a fold that files under the key of each element of a list stands in the container of
     * the input the list walked holds one value for each element of.
     *
     * @param container the container
     * @param key       where the key stands, among the places of its elements
     * @param value     where the value an end is kept of stands, or null where the fold keeps no
     *                  end or the value is not the element's own: a value wearing a newtype keeps
     *                  which values are equal and nothing about their order
     */
    private record WhereFiled(TermPath container, TermPath key, TermPath value) {}

    /** Where {@code filed}, read where {@code whole} stands, files — or null where the list is no
     *  container of the input holding one value for each element, or the key is no place of it. */
    private WhereFiled whereFiled(Denotation whole, KeyedAccumulation filed) {
        OnePerElement.ReadOff key = readOff(whole, filed, filed.key());
        if (key == null) {
            return null;
        }
        List<OnePerElement.ReadOff> reads = new ArrayList<>(List.of(key));
        // The value the end is kept of, where what the closure compares the value found against
        // is taken out of the element the same way: one place, so one number of each element.
        if (filed.filed() instanceof KeyedAccumulation.Filed.Kept kept
                && readOff(whole, filed, kept.value()) instanceof OnePerElement.ReadOff value
                && kept.compared().stream().allMatch(
                        each -> value.equals(readOff(whole, filed, each)))) {
            reads.add(value);
        }
        // The key and the value are read down one walk, so that they stand in the same element of
        // the same container and the value of an element is the one filed under its key.
        if (!(occurrencesOf(whole, filed, reads) instanceof InputReads.Occurrences.OfOneContainer(
                TermPath container, List<InputReads.Occurrences.Read> placed,
                List<Denotation> keptBy))
                || !keptBy.isEmpty()
                || !(placed.getFirst() instanceof InputReads.Occurrences.Read.At(
                        TermPath keyAt, var _))) {
            return null;
        }
        TermPath value = placed.size() > 1
                && placed.get(1) instanceof InputReads.Occurrences.Read.At(
                        TermPath valueAt, boolean wrapped)
                && !wrapped ? valueAt : null;
        return new WhereFiled(container, keyAt, value);
    }

    /** What {@code answer}, made of the element the step of {@code filed} is handed, takes out of
     *  it, or null where it is no way through what the element is. */
    private OnePerElement.ReadOff readOff(Denotation whole, KeyedAccumulation filed, Core answer) {
        return whole.at().readOff(answer, filed.element().binding(), read.rules().newtypes());
    }

    /**
     * Which occurrences the list {@code filed} walks holds one value each of, with where the key
     * of each is taken out of it as the one read — or null where the list is not shown to be such
     * a run, or the key is read off no element.
     */
    private InputReads.Occurrences keysOf(Denotation whole, KeyedAccumulation filed) {
        OnePerElement.ReadOff key = readOff(whole, filed, filed.key());
        return key == null ? null : occurrencesOf(whole, filed, List.of(key));
    }

    /** The occurrences the list {@code filed} walks holds one value each of, with what each of
     *  {@code reads} takes out of each of them. */
    private InputReads.Occurrences occurrencesOf(Denotation whole, KeyedAccumulation filed,
                                                 List<OnePerElement.ReadOff> reads) {
        return whole.at().occurrencesOf(filed.walked(), reads,
                this::theListAKeepingCallKeepsSomeOf, read.rules().symbols(),
                read.rules().newtypes());
    }

    /**
     * How often the key of each element of the list a fold walks occurs among the occurrences the
     * list holds one value each of — or null where the list is not shown to be such a run, or the
     * key is no place of what it holds.
     *
     * <p>A list holding one value for each element of one container counts a key among the
     * elements of that container. A list holding one for each occurrence of a place inside many,
     * the lists of an outer list put end to end, counts it among the values of all of them. Either
     * may be some of the occurrences, kept by a statement, and then counts only the ones it keeps.
     */
    private NumericTerm occurrencesOfTheKey(Denotation whole, KeyedAccumulation filed) {
        InputReads.Occurrences every = keysOf(whole, filed);
        if (every == null
                || !(every.reads().getFirst() instanceof InputReads.Occurrences.Read.At(
                        TermPath place, var _))) {
            return null;
        }
        Selection selected = selectedBy(every.keptBy());
        if (selected == null) {
            return null;
        }
        KeptOccurrences selection = selected.kept();
        return switch (every) {
            case InputReads.Occurrences.OfOneContainer(TermPath container, var _, var _) ->
                    selection == null ? NumericTerm.Multiplicity.of(container, place)
                            : NumericTerm.OccurrencesOfItsValue.of(
                                    RunSource.overTheOccurrencesAt(place), selection);
            case InputReads.Occurrences.AcrossContainers _ ->
                    RunSource.overEveryOccurrenceAt(place)
                            instanceof RunSource.FlattenedOccurrences flat
                            ? (selection == null ? NumericTerm.OccurrencesOfItsValue.of(flat)
                                    : NumericTerm.OccurrencesOfItsValue.of(flat, selection))
                            : null;
        };
    }

    /**
     * How often the value {@code asked} stands for occurs among the keys of the elements of the
     * list a fold walks, across the containers the list puts end to end — or null where the list
     * is not so many containers, some of its elements are kept by a statement, or the value is no
     * input standing outside every container.
     *
     * <p>The count of {@link #occurrencesOfTheKey}, read for a value that is not one of the
     * elements': nought where it occurs among none.
     */
    private NumericTerm.OccurrencesOfAKey occurrencesOfTheKeyAskedFor(
            Denotation whole, KeyedAccumulation filed, Core asked, InputReads at) {
        if (asked == null || !(at.pathOf(asked, read.rules().newtypes())
                instanceof ValuesAt.At(TermPath key))) {
            return null;
        }
        // Every occurrence across the containers, since a count of a value asked for says nothing
        // about which of them a statement kept.
        return keysOf(whole, filed) instanceof InputReads.Occurrences.AcrossContainers(
                        var _, List<InputReads.Occurrences.Read> reads, List<Denotation> keptBy)
                && selectedBy(keptBy) instanceof Selection(KeptOccurrences some) && some == null
                && reads.getFirst() instanceof InputReads.Occurrences.Read.At(
                        TermPath place, var _)
                && RunSource.overEveryOccurrenceAt(place)
                        instanceof RunSource.FlattenedOccurrences flat
                ? NumericTerm.OccurrencesOfAKey.of(flat, key) : null;
    }

    /**
     * The list {@code call} keeps some of the elements of by a statement its answer meets, or
     * null where it is any other call: an operation whose answer holds exactly the elements of an
     * argument meeting something ({@link #keepsWhatMeets}), and not one that drops
     * repeats or cuts at a count.
     */
    private Core theListAKeepingCallKeepsSomeOf(Core call) {
        if (!(Core.withoutStanding(call) instanceof Core.PreservedCall kept)) {
            return null;
        }
        ValueName operation = kept.declared().operation();
        BuiltFrom<DeclaredArgument> built =
                DefaultBoundOperationFacts.get().buildsItsResultFrom(operation);
        DeclaredArgument holds = built == null ? null : built.holdsTheElementsOf();
        return holds == null || built.permutesTheElementsOf() != null
                || keepsWhatMeets(operation, holds) == null
                || holds.position() >= kept.args().size() ? null
                : kept.args().get(holds.position());
    }

    /**
     * What the elements every one of {@code keptBy}, the calls that kept some of the elements of
     * one container, keeps are kept by — every one of them where there is no such call or what
     * they keep by always holds — or null where that was not read, or no element is kept.
     */
    private Selection selectedBy(List<Denotation> keptBy) {
        if (keptBy.isEmpty()) {
            return Selection.EVERY_ONE;
        }
        // Said of each element on its own and held in a number of the whole run, so it is read
        // apart from whichever element a reading around it stands at: that element is not one
        // of these, and a container quantified there is not quantified again here.
        KeptAmong kept;
        try (Restore _ = quantifying.emptied()) {
            kept = keptByAll(keptBy);
        }
        if (kept == null) {
            return null;
        }
        Proposition meeting = Proposition.whereItHolds(tried(kept.by()));
        if (meeting instanceof Proposition.Always(boolean every)) {
            return every ? Selection.EVERY_ONE : null;
        }
        // Put to rows under no behavior's name: the name labels the quantities a statement is
        // read as, and nothing about a row turns on it.
        KeptOccurrences some = KeptOccurrences.of(kept.container(), meeting,
                AStatementAtARow.of(meeting, "", read.quantities()));
        return some == null ? null : new Selection(some);
    }

    /** Which occurrences of the elements of a container a number is of: those {@code kept} says,
     *  or every one where it is null. */
    private record Selection(KeptOccurrences kept) {

        static final Selection EVERY_ONE = new Selection(null);
    }

    /** What the elements kept of the container at {@code container} meet. */
    private record KeptAmong(DecisionSubject container, Derivation by) {}

    /** What an element {@code at}, a call answering some of the elements of a container, keeps
     *  meets, as how many of them it answers says — or null where that is not read of each. */
    private KeptAmong keptBy(Denotation at) {
        if (!(Core.withoutStanding(at.value()) instanceof Core.PreservedCall call)) {
            return null;
        }
        LawNumber<DeclaredArgument> howMany = theOneNumberSizing(call.declared().operation());
        return howMany == null ? null : new ALawRead(
                new AnOperationApplied(call.declared().operation(), call.args()), call, at.at())
                .keptAmong(howMany);
    }

    /**
     * What an element every one of {@code keptBy}, calls that each kept some of the elements of
     * one container, keeps meets: what each of them keeps by, all together, each read of the
     * element and not off how many the call keeps, which says nothing of what kept them where
     * that is all of them or none — or null where there is no call, one was not read, they are
     * of two containers, or the comparison read keeps no table of counts.
     */
    private KeptAmong keptByAll(List<Denotation> keptBy) {
        if (counting.get() == null || keptBy.isEmpty()) {
            return null;
        }
        DecisionSubject container = null;
        List<Derivation> each = new ArrayList<>();
        for (Denotation call : keptBy) {
            KeptAmong kept = keptBy(call);
            if (kept == null || (container != null && !container.equals(kept.container()))) {
                return null;
            }
            container = kept.container();
            each.add(kept.by());
        }
        return new KeptAmong(container, keptByAllOf(each));
    }

    /**
     * How many different values stand at {@code at} over the elements {@code of} that
     * {@code keptBy}, the calls that kept some of them, keep, over every one where there is no
     * such call — or null where they are none of a row's ({@link #allInside}), or what one of them
     * keeps by is not read of those elements ({@link #keptByAll}).
     *
     * <p>The statement is asked of each element, which a filter does: a value is counted where some
     * element holding it was kept by every call.
     */
    private Sized differentAmong(Quantity.Elements of, Quantity.TheValue at,
                                 List<Denotation> keptBy) {
        if (of == null) {
            return null;
        }
        KeptAmong kept = keptBy.isEmpty()
                ? new KeptAmong(of.container(), keptByAllOf(List.of())) : keptByAll(keptBy);
        if (kept == null) {
            return null;
        }
        Proposition stated = Proposition.whereItHolds(tried(kept.by()));
        // What keeps every element or none says nothing of which elements it is asked of.
        return (stated instanceof Proposition.Always || kept.container().equals(of.container()))
                ? differentWhere(of, at, stated, kept.by()) : null;
    }

    /** What an element every one of {@code each} keeps meets: all of them, and nothing where there
     *  is none. */
    private static Derivation keptByAllOf(List<Derivation> each) {
        return each.isEmpty() ? new Derivation.WrittenOut(true)
                : each.size() == 1 ? each.getFirst()
                : new Derivation.OfWhatWasKept(each.getFirst(), each.subList(1, each.size()));
    }

    /**
     * How many of the elements {@code of} meet {@code stated}, or, where {@code differentAt} says
     * so, how many different values those hold there — or null where that is no such number
     * ({@link Quantity.HowMany#of}). Where it turns on what an element meets, how that was read
     * is told to the comparison being read ({@link Derivation.AComparisonRead.Counted}).
     *
     * <p>A number is one quantity however it is written, and this is where a count of elements is
     * made one. Taking a value of each that no other shares ({@link ElementsKeptApart#tellsApart})
     * counts the elements, so {@code Set.size(Set.map(x -> x, xs))} is the {@code Set.size(xs)} it
     * is held against; and every element, each counted, is how many there are.
     *
     * @param read what {@code stated} was read as
     */
    private Quantity howMany(Quantity.Elements of, Optional<Quantity.TheValue> differentAt,
                             Proposition stated, Derivation read) {
        boolean eachItsOwn = differentAt.isPresent()
                && of instanceof Quantity.Elements.OfOne(
                        DecisionSubject.AnInput(TermPath container, var _))
                && ElementsKeptApart.tellsApart(container, differentAt.get(), this.read);
        Optional<Quantity.TheValue> at = eachItsOwn ? Optional.empty() : differentAt;
        if (at.isEmpty() && stated instanceof Proposition.Always(boolean every) && every) {
            return howManyThereAre(of);
        }
        Quantity.HowMany count = Quantity.HowMany.of(of, stated, at);
        if (count != null && count.countsSomeMeeting() && counting.get() != null) {
            counting.get().putIfAbsent(count,
                    new Derivation.AComparisonRead.Counted(of, read, at));
        }
        return count;
    }

    /** How many elements {@code of} are, as the number of the input it is, or null where the
     *  input measures them by none. */
    private DecisionAtom howManyThereAre(Quantity.Elements of) {
        if (!(of.container() instanceof DecisionSubject.AnInput(TermPath container, var _))) {
            return null;
        }
        NumericTerm many = switch (of) {
            case Quantity.Elements.OfOne _ -> sizeAt(container);
            case Quantity.Elements.OfAllInside _ ->
                    InputNumber.howManyStandAt(container.element(), read.domain(), read.rules());
        };
        return many == null ? null : new DecisionAtom.OfTheInput(many);
    }

    /**
     * How often the key occurs, as {@code occurrences} reads it, shifted and
     * scaled by what the fold starts the counter at and adds to it: the first element of a key
     * files {@code first} and each further one adds {@code step}, so the value is
     * {@code first + step * (occurrences - 1)}.
     */
    private LinearForm<Quantity> counted(NumericTerm occurrences,
                                         KeyedAccumulation.Filed.Counted filed) {
        if (!readOnAnOrder(occurrences)) {
            return null;
        }
        return filed.first().plus(filed.step().negated())
                instanceof ExactAnswer.Held<ExactRatio>(ExactRatio constant)
                ? new LinearForm<>(constant, Map.of(
                        new DecisionAtom.OfTheInput(occurrences), filed.step()))
                : null;
    }

    /**
     * Whether {@code term} is a number of the elements read on an order, and so one a statement
     * about an entry can be read as.
     *
     * <p>Which elements are of one key is the order the key stands on, so a key on none is a key
     * nothing here can tell apart: it is left unread rather than read as a number nothing reads.
     * The same for values on no order, one end of which is no number.
     */
    private boolean readOnAnOrder(NumericTerm term) {
        if (term == null) {
            return false;
        }
        TermOrders orders = read.quantities().ordersOf(term);
        return orders != null && orders.observed() != null
                && !(term instanceof NumericTerm.ExtremeOfItsKey extreme
                && orders.fieldCarrier(extreme.keyField()) == null)
                && !(term instanceof NumericTerm.GatheredUnderItsKey gathered
                && gathered.key().ways().stream()
                        .anyMatch(way -> orders.fieldCarrier(way) == null));
    }

    /**
     * What the container {@code node} adds up is the total of, as the sum of the forms its elements
     * read as — or null where {@code node} is no such total, the container is not written out, or an
     * element is there on some rows and not on others, which makes the total one form per way of
     * keeping and not one form. The elements are those {@link #sizeOf} counts.
     */
    private LinearForm<Quantity> totalOfWrittenOut(Core node, InputReads at) {
        AnOperationApplied total = sumCall(node);
        if (total == null) {
            return null;
        }
        LinearForm<Quantity> inACase = aggregateInACase(node, at);
        if (inACase != null) {
            return inACase;
        }
        return unlessUnread(() -> sumOfWrittenOut(total.args().getFirst(), at));
    }

    /** {@code node} as a call of the operation that adds up what a container holds, or null. */
    private static AnOperationApplied sumCall(Core node) {
        return AnOperationApplied.of(Core.withoutStanding(node)) instanceof AnOperationApplied total
                && total.operation() instanceof ValueName.Stdlib operation
                && DefaultBoundOperationFacts.get().takenAs(operation)
                        instanceof TakenAs.TheSumOfWhatItHolds
                && total.args().size() == 1 ? total : null;
    }

    /**
     * The total {@code node} is, read once for each way its elements are kept, where that is what
     * stops its being one form: some element is there on some rows and not on others, or one
     * element composes into no form. Null where {@code node} is no total of a container the body
     * wrote out, or where it is none of these.
     *
     * <p>An element kept by an arm of a choice is left to the reader of the choice, which is not
     * this one.
     */
    private Inside.ATotalByKeeping totalByKeeping(Core node, InputReads at) {
        AnOperationApplied total = sumCall(node);
        if (total == null || aggregateInACase(node, at) != null) {
            return null;
        }
        Denotation container = at.standing(total.args().getFirst(), read.rules().symbols(),
                read.rules().newtypes());
        if (!(WrittenOutElements.of(container, read.rules().symbols(), read.rules().newtypes())
                instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        List<ReadMeaning.Occurrence> occurrences = each.occurrencesWhere(KeptTruths.readIn(read));
        if (!WaysOfKeeping.allTruths(occurrences)) {
            return null;
        }
        boolean kept = occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty());
        if (!kept && occurrences.stream().allMatch(one -> AffineForms.outcome(one.value().value(),
                one.value().at(), quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>)) {
            return null;
        }
        return new Inside.ATotalByKeeping(Core.withoutStanding(node), at, occurrences, false);
    }

    /**
     * The count {@code node} is, where it is a call of the operation that counts what a container
     * holds, the container is one the body wrote out, and some of its elements are kept by truths:
     * how many are there is then one number for each way of keeping. Null where it is none of
     * these.
     *
     * <p>Keyed by the container, as a size is asked of it ({@link #sizeOf}), so that every count of
     * it is the number of the way being read.
     */
    private Inside.ATotalByKeeping countByKeeping(Core node, InputReads at) {
        if (!(AnOperationApplied.of(Core.withoutStanding(node)) instanceof AnOperationApplied count
                && count.operation() instanceof ValueName.Stdlib operation
                && DefaultBoundOperationFacts.get().takenAs(operation)
                        instanceof TakenAs.HowManyItHolds
                && count.args().size() == 1)) {
            return null;
        }
        return keptByTruths(new Denotation(count.args().getFirst(), at));
    }

    /**
     * How many {@code given} holds, where it is a container the body wrote out and some of its
     * elements are kept by truths: one number for each way of keeping them. Null where it is
     * none of these.
     */
    private Inside.ATotalByKeeping keptByTruths(Denotation given) {
        Denotation container = given.at().standing(given.value(), read.rules().symbols(),
                read.rules().newtypes());
        Core held = Core.withoutStanding(container.value());
        if (aggregateInACase(held, container.at()) != null
                || !(WrittenOutElements.of(container, read.rules().symbols(),
                        read.rules().newtypes()) instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        List<ReadMeaning.Occurrence> occurrences = each.occurrencesWhere(KeptTruths.readIn(read));
        if (!WaysOfKeeping.allTruths(occurrences)
                || occurrences.stream().allMatch(one -> one.keptWhere().isEmpty())) {
            return null;
        }
        return new Inside.ATotalByKeeping(held, container.at(), occurrences, true);
    }

    /**
     * {@code again} read once for each way the elements of the total {@code call} are kept: the
     * truths that keep them decided in turn, as the condition of a choice is, and the total in
     * each way the sum of the elements that way keeps. An element that composes into no form stops
     * only the ways that keep it.
     *
     * <p>Where the comparison is read over the totals as quantities of their own and states
     * relations of them ({@link #keptOnceFor}), it is read once and each way is given its totals.
     *
     * @param reads where the reading being split stands, which counts the readings it is one of
     * @param at    where what is read again is a part of a larger condition, or null
     * @param fixed whether its answer is the same on every run
     */
    private Derivation keepingOf(Inside.ATotalByKeeping total, InputReads reads, Denotation at,
                                 boolean fixed,
                                 Function<UnaryOperator<InputReads>, Derivation> again) {
        aggregatesKept++;
        Derivation once = total.counted()
                ? (keptReading.get() == null ? null : countInTheReading(total, again))
                : (keptReading.get() == null && truthsDecided.isEmpty()
                        ? keptOnceFor(total, reads, at, fixed, again) : null);
        if (once != null) {
            return once;
        }
        WaysOfKeeping ways = new WaysOfKeeping(total.occurrences());
        Boolean[] decided = alreadyDecided(ways);
        // The elements the leaves of the tree read, as a total of elements kept by nothing reads
        // them ({@link #sumOfWrittenOut}); a count reads none of them.
        WhyUnread past = splitInto(reads, limit -> ways.work(decided, limit, !total.counted()),
                new Denotation(total.call(), total.at()));
        if (past != null) {
            return partOf(at, new Derivation.Stopped(past, fixed));
        }
        return new Derivation.AComparisonOfAChoice(
                keptAs(total, ways, decided, new Derivation[ways.truthCount()], at, fixed, again));
    }

    /**
     * The reading of a comparison over the totals of the elements a way keeps, made once for all
     * the ways ({@link #keptOnceFor}): which count it met while it was read, and whether it met
     * more than it can give a way.
     */
    private static final class KeptReading {
        private final int number;
        private List<ReadMeaning.Occurrence> counted;
        private Quantity.TheKeptTotal count;
        private boolean refused;

        private KeptReading(int number) {
            this.number = number;
        }
    }

    /** The reading of a comparison over totals that is being made, or null. Whether there is one,
     *  and not which, is what another reading is read in: a reading that reads another aggregate
     *  is not kept. */
    private final Scoped<KeptReading> keptReading = state.setting(Compared.BY_PRESENCE);

    @NoPartOfAReading(Why.COUNTER)
    private int keptReadings;

    /**
     * {@code again} read once with the total {@code total} adds up to standing as a quantity of
     * its own, and the count of the elements a way keeps that the reading meets standing as
     * another, and each way of keeping given what it makes of them
     * ({@link Derivation.WithTheTotalsOfAWay}) — or null where the comparison is not one that can
     * be, and is read once for each way.
     *
     * <p>A comparison reads the same in every way but for what the totals are, so reading it for
     * each way reads it again and again. It can be given them where every element composes into a
     * form, so that a way's total is a sum of forms, and where what is read states relations of
     * the totals and their joins and nothing else ({@link GivenTotals#canBeGiven}).
     *
     * <p>Charged as a leaf for each way and a reading for each element, which each is read once
     * for all of them.
     */
    private Derivation keptOnceFor(Inside.ATotalByKeeping total, InputReads reads, Denotation at,
                                   boolean fixed,
                                   Function<UnaryOperator<InputReads>, Derivation> again) {
        List<LinearForm<Quantity>> forms = formsOfTheKept(total);
        if (forms == null) {
            return null;
        }
        KeptReading reading = new KeptReading(++keptReadings);
        Quantity.TheKeptTotal sum = new Quantity.TheKeptTotal(reading.number, false);
        AnAggregateInACase standing = new AnAggregateInACase(
                new Denotation(total.call(), total.at()), LinearForm.atom(sum));
        ElementsMet.Mark metBefore = elementsMet.get().mark();
        Derivation read;
        try (Restore _ = aggregatesInACase.pushing(standing);
             Restore _ = keptReading.set(reading)) {
            read = again.apply(on -> on);
        } finally {
            elementsMet.get().rewind(metBefore);
        }
        if (reading.refused || read == null
                || !GivenTotals.canBeGiven(new Conclusion(Optional.empty()).of(read))) {
            return null;
        }
        List<ReadMeaning.Occurrence> every = new ArrayList<>(total.occurrences());
        if (reading.counted != null) {
            every.addAll(reading.counted);
        }
        WaysOfKeeping ways = new WaysOfKeeping(every);
        Boolean[] decided = ways.undecided();
        // What is made here is the reading, a condition for each truth and a form for each
        // element; the cases are made where a reader asks for them. Where the reading is one of
        // several, one for each application of a closure, what each is asked for is its cases, and
        // the readings are held to them.
        Denotation splitting = new Denotation(total.call(), total.at());
        // The conditions of the truths are the aggregate's and not this comparison's: a comparison
        // of the same elements read in the same names is given those already read, and is charged
        // for its own reading only.
        Derivation[] conditions = new Derivation[ways.truthCount()];
        TruthsKey truths = new TruthsKey(truthsOf(ways));
        SharedReads.Found<Left, Derivation[]> shared = ways.truthCount() == 0 ? null
                : sharedConditions.find(total.call(), total.at(), truths);
        long made = shared != null ? 1L : 1L + ways.truthCount() + forms.size();
        WhyUnread past = shared != null
                ? splitInto(reads, limit -> Math.min(limit, made), splitting)
                : readingsASplitIsOneOf(reads, splitting) > 1
                ? splitInto(reads, limit -> ways.work(decided, limit, true), splitting)
                : splitInto(reads, limit -> Math.min(limit, made), splitting);
        if (past != null) {
            return partOf(at, new Derivation.Stopped(past, fixed));
        }
        if (shared != null) {
            System.arraycopy(sharedConditions.take(shared), 0, conditions, 0, conditions.length);
        } else if (conditions.length > 0) {
            sharedConditions.read(total.call(), total.at(), truths, () -> {
                conditionsOf(ways, decided, conditions);
                return conditions.clone();
            }, this::readToTheEnd);
        }
        Map<Integer, Derivation> deciding = new HashMap<>();
        Map<Integer, ConstructOccurrence> madeAt = new HashMap<>();
        for (int truth = 0; truth < conditions.length; truth++) {
            if (conditions[truth] != null) {
                deciding.put(truth, conditions[truth]);
                ConstructOccurrence constructed = occurrenceMadeBy(ways.truth(truth).value());
                if (constructed != null) {
                    madeAt.put(truth, constructed);
                }
            }
        }
        int counted = reading.counted == null ? 0 : reading.counted.size();
        Derivation.WaysWrittenWhenAsked written = new Derivation.WaysWrittenWhenAsked(ways.kept(),
                deciding, read, forms, sum, Optional.ofNullable(reading.count), counted, madeAt,
                fixed);
        // What a run taking a way works out is the sum of the forms that way keeps, held to an
        // Int, which the comparison read once need not be read again for. Which ways there are,
        // and what each works out, is asked where a reader asks what a run taking them works out
        // ({@link Trial#onTheWays}): a way whose total is no form of the input's numbers leaves
        // its stop untold there.
        if (Core.withoutStanding(total.call()).type() == Type.INT) {
            InputReading ofTheInput = this.read;
            trial().readOnTheWays(written, total.call(),
                    form -> whatAnIntTotalWorksOut(form, ofTheInput));
        }
        return written;
    }

    /**
     * A total read once for every way of keeping its elements: the call that makes it, and what a
     * run taking a way works out making the total that way comes to.
     */
    private record TotalOnItsWays(Core total,
                                  Function<LinearForm<Quantity>, UndividedByARelation.Working>
                                          ofAWay) {

        /** What a run works out making the total where no reading tells its stop: no operation
         *  told, and a stop that may be left at the call, which the report says as not every one
         *  told and names there. */
        UndividedByARelation.Working untold() {
            return new UndividedByARelation.Working(List.of(),
                    WhatARelationLeavesUndivided.Told.EVERY, true, List.of(), true,
                    NotAccountedFor.aStopAt(total, null));
        }
    }

    /**
     * What the elements of {@code total} come to as forms, in the order they are written, or null
     * where one composes into none.
     */
    private List<LinearForm<Quantity>> formsOfTheKept(Inside.ATotalByKeeping total) {
        ElementsMet.Mark metBefore = elementsMet.get().mark();
        try {
            List<LinearForm<Quantity>> forms = new ArrayList<>();
            for (ReadMeaning.Occurrence occurrence : total.occurrences()) {
                Denotation element = occurrence.value();
                if (!(AffineForms.outcome(element.value(), element.at(), quantities())
                        instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                                LinearForm<Quantity> form))) {
                    return null;
                }
                forms.add(form);
            }
            return forms;
        } finally {
            elementsMet.get().rewind(metBefore);
        }
    }

    /**
     * The count of the elements a way keeps, met while a comparison over totals is read
     * ({@link #keptOnceFor}): read with the count standing as a quantity of its own, or null
     * where the reading has met another count, which is then given no ways.
     */
    private Derivation countInTheReading(Inside.ATotalByKeeping total,
                                         Function<UnaryOperator<InputReads>, Derivation> again) {
        KeptReading reading = keptReading.get();
        if (reading.counted != null && !reading.counted.equals(total.occurrences())) {
            reading.refused = true;
            return null;
        }
        if (reading.counted == null) {
            reading.counted = total.occurrences();
            reading.count = new Quantity.TheKeptTotal(reading.number, true);
        }
        AnAggregateInACase standing = new AnAggregateInACase(
                new Denotation(total.call(), total.at()), LinearForm.atom(reading.count));
        ElementsMet.Mark metBefore = elementsMet.get().mark();
        try (Restore _ = aggregatesInACase.pushing(standing)) {
            return again.apply(on -> on);
        } finally {
            elementsMet.get().rewind(metBefore);
        }
    }

    /**
     * What each truth that decides a way states, read once, in the order the ways meet the truths:
     * the ways are walked down to where every truth has been met, which is the reading each
     * condition is owed under the truths decided before it.
     */
    private void conditionsOf(WaysOfKeeping ways, Boolean[] decided, Derivation[] conditions) {
        if (Arrays.stream(conditions).allMatch(Objects::nonNull)) {
            return;
        }
        int next = ways.nextEvaluated(decided);
        if (next < 0) {
            return;
        }
        if (conditions[next] == null) {
            Denotation truth = ways.truth(next);
            conditions[next] = observe(truth.value(), AnswerAspect.TRUTH, truth.at());
        }
        for (int way = 0; way < 2; way++) {
            ATruthDecided now = new ATruthDecided(ways.truth(next), way == 0);
            decided[next] = now.holds();
            try (Restore _ = truthsDecided.pushing(now)) {
                conditionsOf(ways, decided, conditions);
            } finally {
                decided[next] = null;
            }
            if (Arrays.stream(conditions).allMatch(Objects::nonNull)) {
                return;
            }
        }
    }

    /**
     * What a truth that keeps an element decided, in the way of keeping being read: the total and
     * the count of one list are given in the same ways, so a truth one of them decided is not
     * decided again by the other.
     */
    private record ATruthDecided(Denotation truth, boolean holds) {}

    /** The truths decided in the ways of keeping being read, newest on top. */
    private final Layers<ATruthDecided> truthsDecided = state.stack();

    /** {@code ways} with the truths that are decided in the way being read decided as they are. */
    private Boolean[] alreadyDecided(WaysOfKeeping ways) {
        Boolean[] decided = ways.undecided();
        for (int i = 0; i < decided.length; i++) {
            for (ATruthDecided each : truthsDecided.oldestFirst()) {
                if (each.truth().equals(ways.truth(i))) {
                    decided[i] = each.holds();
                }
            }
        }
        return decided;
    }

    /**
     * The total read with the truths {@code decided} so far and the next one that is evaluated
     * still to decide.
     *
     * @param conditions what each truth states, read the first time it is a node and the same at
     *                   every way that reaches it
     */
    private Derivation keptAs(Inside.ATotalByKeeping total, WaysOfKeeping ways,
                              Boolean[] decided, Derivation[] conditions, Denotation at,
                              boolean fixed,
                              Function<UnaryOperator<InputReads>, Derivation> again) {
        int next = ways.nextEvaluated(decided);
        if (next >= 0) {
            if (conditions[next] == null) {
                Denotation truth = ways.truth(next);
                conditions[next] = observe(truth.value(), AnswerAspect.TRUTH, truth.at());
            }
            Derivation[] each = new Derivation[2];
            for (int way = 0; way < 2; way++) {
                ATruthDecided now = new ATruthDecided(ways.truth(next), way == 0);
                decided[next] = now.holds();
                try (Restore _ = truthsDecided.pushing(now)) {
                    each[way] = keptAs(total, ways, decided, conditions, at, fixed, again);
                } finally {
                    decided[next] = null;
                }
            }
            // The truth decides a choice its comparison writes, as the condition of an if does:
            // each way is read under its own arm, and what the truth states is how the arm is
            // selected and not this comparison's own line.
            return madeBy(ways.truth(next).value(),
                    new Derivation.IfThenElse(conditions[next], each[0], each[1]));
        }
        if (total.counted()) {
            long there = IntStream.range(0, total.occurrences().size())
                    .filter(i -> ways.isThere(i, decided)).count();
            return readWithTheAggregate(total, LinearForm.constant(ExactRatio.of(there)),
                    elementsMet.get().mark(), again);
        }
        return sumOfKept(total, ways, decided, 0, null, List.of(), elementsMet.get().mark(), at,
                fixed,
                again);
    }

    /**
     * The elements of {@code total} that the ways decided keep, from the one at {@code from}, added
     * up and read in {@code again}: {@code forms} are what the elements before it came to, and
     * {@code replacing} is the element at {@code from} read where a choice in it has an arm taken,
     * or null.
     *
     * <p>An element with a choice in it is read once for each arm of the choice, each arm where a
     * run takes it, as a choice stood at anywhere else is ({@link #goingIn}). The arm is taken as
     * the choice and nothing wider, so what stands around the choice in the element is read as it
     * is written.
     */
    private Derivation sumOfKept(Inside.ATotalByKeeping total, WaysOfKeeping ways,
                                 Boolean[] decided, int from, Denotation replacing,
                                 List<LinearForm<Quantity>> forms, ElementsMet.Mark metBefore,
                                 Denotation at, boolean fixed,
                                 Function<UnaryOperator<InputReads>, Derivation> again) {
        List<LinearForm<Quantity>> sofar = new ArrayList<>(forms);
        for (int i = from; i < total.occurrences().size(); i++) {
            if (!ways.isThere(i, decided)) {
                continue;
            }
            Denotation element = i == from && replacing != null ? replacing
                    : total.occurrences().get(i).value();
            ElementsMet.Mark beforeTheElement = elementsMet.get().mark();
            switch (AffineForms.outcome(element.value(), element.at(), quantities())) {
                case AffineForms.Outcome.Composed<Quantity, InputReads>(
                        LinearForm<Quantity> form) -> sofar.add(form);
                case AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped -> {
                    if (aWayInAt(stopped) instanceof Inside.AChoice choice) {
                        Denotation chosen = choice.value();
                        int arms = choice.node().choice().arms().size();
                        WhyUnread past = splitInto(element.at(), arms, chosen);
                        if (past != null) {
                            elementsMet.get().rewind(metBefore);
                            return partOf(at, new Derivation.Stopped(past, fixed));
                        }
                        int next = i;
                        List<LinearForm<Quantity>> before = sofar;
                        InputReads application = element.at();
                        // The arms are alternatives: each reads the element from where the ones
                        // before it stood, and none from what another arm met.
                        Derivation byArm = byItsCases(choice, at, Optional.empty(), arm -> {
                            elementsMet.get().rewind(beforeTheElement);
                            return sumOfKept(total, ways, decided, next,
                                    new Denotation(element.value(),
                                            application.taking(chosen, arm, arms)),
                                    before, metBefore, at, fixed, again);
                        });
                        if (byArm != null) {
                            return new Derivation.AComparisonOfAChoice(byArm);
                        }
                    }
                    elementsMet.get().rewind(metBefore);
                    return partOf(at, abortsAt(stopped) ? new Derivation.TheRunStopsHere()
                            : new Derivation.Stopped(noFormOf(stopped), fixed));
                }
            }
        }
        LinearForm<Quantity> sum;
        switch (LinearForm.sum(sofar)) {
            case ExactAnswer.Held<LinearForm<Quantity>>(var held) -> sum = held;
            case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> {
                elementsMet.get().rewind(metBefore);
                return partOf(at, new Derivation.Stopped(new WhyUnread.ANumberNotHeld(why), fixed));
            }
        }
        return readWithTheAggregate(total, sum, metBefore, again);
    }

    /**
     * {@code again} read with what {@code total} adds up to, or counts, in this way of keeping
     * {@code form}.
     *
     * <p>A total of whole numbers stops a run where it passes an {@code Int}: in this way, where
     * the sum {@code form} of the elements it keeps does. That is told as what a run taking this
     * way works out, as a choice's arm is ({@link #readOnAnArm}), and the rule then tells where
     * working the total out stops — only where every way it reads the total in tells it.
     */
    private Derivation readWithTheAggregate(Inside.ATotalByKeeping total,
                                            LinearForm<Quantity> form, ElementsMet.Mark metBefore,
                                            Function<UnaryOperator<InputReads>, Derivation> again) {
        AnAggregateInACase inThisWay = new AnAggregateInACase(
                new Denotation(total.call(), total.at()), form);
        try (Restore _ = aggregatesInACase.pushing(inThisWay)) {
            Derivation read = again.apply(on -> on);
            if (!total.counted() && Core.withoutStanding(total.call()).type() == Type.INT) {
                trial().saysOnItsWays(total.call(), toldOnTheArms(read, form));
            }
            return read;
        } finally {
            // The ways are independent readings of one comparison: what one met of the container's
            // elements is no part of what the next meets.
            elementsMet.get().rewind(metBefore);
        }
    }

    /**
     * Whether where a total of whole numbers that comes to {@code form} stops is told on the way
     * {@code read} reads it in: nowhere, where every number it may come to is an {@code Int}; and
     * otherwise as what a run taking the way works out, recorded on the way's reading itself
     * ({@link ArmRead.OfAWayOfATotal}), which stands where the way is taken. Not by a relation
     * the reading holds: one may be the condition of a choice inside the way, worked out before
     * any way is taken, and a relation alike may be read where no way is. Each relation it holds
     * is told what a row of it gets past, and nothing of where a run stops. Not told where there
     * is no reading, or no form of the input's numbers to tell: what says it was told is what was
     * recorded.
     */
    private boolean toldOnTheArms(Derivation read, LinearForm<Quantity> form) {
        UndividedByARelation.Working worked = whatAnIntTotalWorksOut(form, this.read);
        if (worked == null) {
            return false;
        }
        if (worked.operations().isEmpty()) {
            return true;
        }
        if (read == null) {
            return false;
        }
        List<UndividedByARelation.Working> decided = whatDecidedTheArm();
        trial().readOnAnArm(new ArmRead.OfAWayOfATotal(read),
                new OnThisArm(() -> AffineReading.WorkedOut.ofWhatIsToldOf(worked),
                        () -> StopEvidence.ofWhatIsToldOf(UndividedByARelation.Working.AS_THE_FORM),
                        decided));
        StopEvidence asTheForm =
                StopEvidence.ofWhatIsToldOf(UndividedByARelation.Working.AS_THE_FORM);
        OnThisArm forTheRows = new OnThisArm(() -> new AffineReading.WorkedOut(worked,
                asTheForm), () -> asTheForm, decided);
        for (ArmRead each : ArmRead.in(read)) {
            trial().readOnAnArm(each, forTheRows);
        }
        return true;
    }

    /**
     * What a run works out making a total of whole numbers that comes to {@code form}: the one
     * operation it is, held to an {@code Int}, or nothing where every number it may come to is
     * one. Null where {@code form} is no form of the input's numbers. {@code read} is the
     * reading the input's numbers range over.
     */
    private static UndividedByARelation.Working whatAnIntTotalWorksOut(LinearForm<Quantity> form,
                                                                       InputReading read) {
        LinearForm<NumericTerm> ofTheInput = WhatTheDeclarationsLeave.ofTheInput(form);
        if (ofTheInput == null || !(WhereAnOperatorAnswers.ofATotal(Type.INT)
                instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld held)) {
            return null;
        }
        if (FormRange.liesWithin(ofTheInput, read, Map.of(), held.least(), held.greatest())) {
            return UndividedByARelation.Working.NO_STOPS;
        }
        return new UndividedByARelation.Working(List.of(UndividedByARelation.IntOperation
                .overTheInput(ofTheInput, held.least(), held.greatest(), List.of())),
                WhatARelationLeavesUndivided.Told.EVERY);
    }

    /**
     * {@code reading}, which reads numbers one element at a time, with what it met of the
     * container's elements kept only where it concluded a form: a reading that stopped halfway has
     * named elements no reading taken names, and a later number would be refused beside them.
     */
    private LinearForm<Quantity> unlessUnread(Supplier<LinearForm<Quantity>> reading) {
        ElementsMet.Mark metBefore = elementsMet.get().mark();
        LinearForm<Quantity> form = reading.get();
        if (form == null) {
            elementsMet.get().rewind(metBefore);
        }
        return form;
    }

    /** What a reading must leave as it found it: the state its parts say so of, and whether it
     *  read another aggregate. */
    private record Guards(List<Object[]> fields, int aggregatesKept) {}

    /** The readings kept and taken against this reader's state. */
    private final class TheScene implements SharedReads.Scene<ReadingState.Inputs, Guards, Left> {

        @Override
        public boolean mayShare() {
            return !elementsMet.get().crowded() && state.holdsNothing();
        }

        @Override
        public ReadingState.Inputs inputs() {
            return state.inputs();
        }

        @Override
        public boolean sameInputs(ReadingState.Inputs then, ReadingState.Inputs now,
                                  boolean askedAggregates, int consulted) {
            return state.sameInputs(then, now, askedAggregates, consulted);
        }

        @Override
        public int requiredInputsHash(ReadingState.Inputs inputs) {
            return state.requiredInputsHash(inputs);
        }

        @Override
        public int startConsulting() {
            return state.startConsulting();
        }

        @Override
        public int endConsulting(int before) {
            return state.endConsulting(before);
        }

        @Override
        public void consultAgain(int consulted) {
            state.consultAgain(consulted);
        }

        @Override
        public Guards guards() {
            return new Guards(state.guards(), aggregatesKept);
        }

        @Override
        public boolean sameGuards(Guards then, Guards now) {
            return then.aggregatesKept() == now.aggregatesKept()
                    && state.sameGuards(then.fields(), now.fields());
        }

        @Override
        public ElementsMet elementsMet() {
            return elementsMet.get();
        }

        @Override
        public int metCount() {
            return met.size();
        }

        @Override
        public List<Left> metSince(int from) {
            return met.subList(from, met.size());
        }

        @Override
        public void meetAgain(List<Left> left) {
            met.addAll(left);
        }

        @Override
        public int aggregatesAsked() {
            return aggregatesAsked;
        }
    }

    /** The sums of containers the body wrote out, kept ({@link #sumOfWrittenOut}). */
    @NoPartOfAReading(Why.MEMO)
    private final SharedReads<ReadingState.Inputs, Guards, Left, LinearForm<Quantity>> sharedSums =
            new SharedReads<>(new TheScene());

    /** The way into the value an arithmetic stopped at, kept ({@link #aWayInAt}). */
    @NoPartOfAReading(Why.MEMO)
    private final SharedReads<ReadingState.Inputs, Guards, Left, Spendless<Optional<Inside>>>
            sharedWaysIn = new SharedReads<>(new TheScene());

    /** What reading a factor of a product as a form comes to, kept ({@link #formOfAFactor}). */
    @NoPartOfAReading(Why.MEMO)
    private final SharedReads<ReadingState.Inputs, Guards, Left, Spendless<FormRead>>
            sharedForms = new SharedReads<>(new TheScene());


    /**
     * What the value a name was given came to, for each question asked of it, kept
     * ({@link ValueStanding.Names#answerOfAName}). One for each family of readings: what a name
     * comes to as a form of the quantities is not what it comes to as a form of the input's
     * numbers.
     *
     * <p>Held by a class of its own: an answer that stopped carries the environment it stopped in,
     * and a field of that type would make this class one that keeps an environment and walks it.
     */
    private final class KeptNames implements AffineReading.NamesKept {

        private final SharedReads<ReadingState.Inputs, Guards, Left, Spendless<Object>> shared =
                new SharedReads<>(new TheScene());

        @Override
        public <T> T answerOf(ValueStanding.NameQuestion question, Core value, InputReads at,
                              ElementsMet elements, Supplier<T> fresh, IntSupplier figureAsked) {
            int askedBefore = figureAsked.getAsInt();
            @SuppressWarnings("unchecked")
            T answer = (T) shared.shared(value, at, question, elements,
                    () -> spendingNothing(fresh::get),
                    kept -> KeptAnswers.keepable(kept.spentNothing(), askedBefore,
                            figureAsked.getAsInt(), kept.value())).value();
            return answer;
        }
    }

    @NoPartOfAReading(Why.MEMO)
    private final KeptNames sharedNames = new KeptNames();

    @NoPartOfAReading(Why.MEMO)
    private final KeptNames sharedFactorNames = new KeptNames();

    /** How the value a name stands for answered each side, kept ({@link #observe}), by the side. */
    @NoPartOfAReading(Why.MEMO)
    private final SharedReads<ReadingState.Inputs, Guards, Left, Derivation> sharedObservations =
            new SharedReads<>(new TheScene());

    /** What a law says on each application of a closure, kept ({@link ALawRead#onEachApplication}). */
    @NoPartOfAReading(Why.MEMO)
    private final SharedReads<ReadingState.Inputs, Guards, Left, WrittenOutRead>
            sharedApplications = new SharedReads<>(new TheScene());

    /**
     * What each reader of one input kept to be taken again ({@link #kept}): the remainders read,
     * at each node and the reading it was read at ({@link #remainderKept}), and why a node is no
     * number of the input, at each reading it was asked at ({@link #noRuleFor}).
     *
     * <p>One for the input and not one for each reader. A reader is made for each truth the
     * body states, and each of them reads the chain of names under its own: kept for itself, each
     * works out the same reasons down to the bottom, and a chain of n names is read as many times
     * as there are truths. A reading is taken by another reader where it finds the state it was
     * made in ({@link #kept}), as it is by the one that made it.
     *
     * <p>By identity of the node.
     * What is kept here is not what the input and a key settle: each reading is kept with the state
     * it was made in, compared with it and told again where it is taken, as a reader's own is.
     */
    static final class KeptByTheInput {

        private final Map<Core, List<ReadingTaken<Quantity.RemainderOfADividend>>> remainders =
                new IdentityHashMap<>();

        private final Map<Core, List<ReadingTaken<WhyUnread>>> reasons =
                new IdentityHashMap<>();

        /**
         * What each step of a derivation states, as a reader trying candidates asks: settled by
         * the step, so concluded once whichever reader asks and however many derivations of the
         * input hold it. Held by each reader for itself, a derivation handed to a reader would be
         * concluded again from the bottom by every one it is handed to.
         *
         * <p>What a condition states to whoever asks after it numbers the parts nothing read of
         * that condition, and is concluded for that condition, with each step that numbers none
         * taken from here ({@link Pullback#pulled}).
         */
        private final Conclusion trying = new Conclusion(Optional.empty());

        /** What every candidate read to its end with nothing said is kept as: it says nothing
         *  after, so there is one such account however many candidates there are. */
        private final Trial nothingSaid = new Trial();

        /** {@code candidate}, read to its end, as it is held for as long as a reading is. */
        private Trial readToItsEnd(Trial candidate) {
            return candidate.saidNothing() ? nothingSaid : candidate;
        }
    }

    /** How many steps the readers of {@code read} concluded trying candidates. */
    static long stepsTried(InputReading read) {
        return read.settled(WhatReadersKept.ASKED, new WhatReadersKept()).trying.stepsConcluded();
    }

    /** The one {@link KeptByTheInput} of a reading of the input. */
    private record WhatReadersKept() {

        static final ReadingQuestion<WhatReadersKept, KeptByTheInput> ASKED =
                new ReadingQuestion<>((asked, _) -> asked.workedOut());

        private KeptByTheInput workedOut() {
            return new KeptByTheInput();
        }
    }

    @NoPartOfAReading(Why.MEMO)
    private final KeptByTheInput keptByTheInput;

    /** Where a test counts the remainders and reasons read afresh rather than taken ({@link
     *  #kept}), and null everywhere else. What a chain costs is not something an answer says. */
    static long[] READINGS_MADE;

    /** Where a test counts how many times the rules for a comparison are gone through ({@link
     *  #rulesFor}), and null everywhere else, as {@link #READINGS_MADE} is. */
    static long[] COMPARISONS_READ;


    /** What the remainders read so far in the reading of one remainder told the candidate, where
     *  one is being read ({@link #remainderKept}). Whether there is one, which a remainder taken
     *  tells again, and not what it holds, is what a reading may ask after. */
    private final Scoped<Set<Notice>> telling = state.askedAfter(Compared.BY_PRESENCE);

    /** What the truths that keep an aggregate's elements state, kept ({@link #keptOnceFor}). */
    @NoPartOfAReading(Why.MEMO)
    private final SharedReads<ReadingState.Inputs, Guards, Left, Derivation[]> sharedConditions =
            new SharedReads<>(new TheScene());

    /** Whether {@code derivation} was read to the end, with no part of it that stopped. */
    private boolean readToTheEnd(Derivation derivation) {
        return !Proposition.leavesSomethingUnread(tried(derivation));
    }

    /**
     * Whether {@code derivation} was read to the end, or stopped only at coming to more parts than
     * a step is concluded with. That stop is told by the derivation alone, so taking it again
     * gives the same stop wherever it is taken. A name past that size is read once for all its
     * uses, where reading it again for each use makes a chain of names each used twice cost the
     * ways down it.
     *
     * <p>Asked of the steps under it and not of what it states: a step past that size states one
     * part nothing read, and a stop that depends on the reading, such as the readings having
     * run out, is not in that.
     */
    private boolean readToTheEndOrToItsSize(Derivation derivation) {
        trying.of(derivation);
        return !trying.stoppedBesidesItsSize(derivation);
    }

    /** What a law says on {@code applications}, and what else the reading of it turns on. */
    private static final class ApplicationsKey {

        private final LawProposition<DeclaredArgument> law;
        private final List<InputReads.Applications.Made> applications;
        private final Map<DeclaredArgument, ElementAt> elements;

        ApplicationsKey(LawProposition<DeclaredArgument> law,
                        List<InputReads.Applications.Made> applications,
                        Map<DeclaredArgument, ElementAt> elements) {
            this.law = law;
            this.applications = List.copyOf(applications);
            this.elements = Map.copyOf(elements);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ApplicationsKey that && law.equals(that.law)
                    && elements.equals(that.elements)
                    && sameApplications(applications, that.applications);
        }

        @Override
        public int hashCode() {
            return law.hashCode();
        }
    }

    /** The truths that keep the elements of an aggregate, each by what it is read to. */
    private static final class TruthsKey {

        private final List<Denotation> truths;

        TruthsKey(List<Denotation> truths) {
            this.truths = truths;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof TruthsKey that && sameTruths(truths, that.truths);
        }

        @Override
        public int hashCode() {
            return truths.size();
        }
    }

    /** The truths {@code ways} are decided by, in the order they are met. */
    private static List<Denotation> truthsOf(WaysOfKeeping ways) {
        List<Denotation> truths = new ArrayList<>(ways.truthCount());
        for (int i = 0; i < ways.truthCount(); i++) {
            truths.add(ways.truth(i));
        }
        return truths;
    }

    /** Whether {@code now} are the truths {@code then} were, each read to the same
     *  ({@link Denotation#isReadAs}). */
    private static boolean sameTruths(List<Denotation> then, List<Denotation> now) {
        if (then.size() != now.size()) {
            return false;
        }
        for (int i = 0; i < then.size(); i++) {
            if (!then.get(i).isReadAs(now.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether every condition read was read to the end, and some were read.
     *
     * <p>A condition that is not read is the truth of a way the walk does not reach
     * ({@link #conditionsOf}): the walk reads a truth as soon as it meets it, so which truths it
     * meets is the walk's and the same for the same truths, whatever was read of them.
     */
    private boolean readToTheEnd(Derivation[] conditions) {
        boolean some = false;
        for (Derivation each : conditions) {
            if (each != null) {
                some = true;
                if (!readToTheEnd(each)) {
                    return false;
                }
            }
        }
        return some;
    }

    /** How many aggregates have been read through {@link #keepingOf}, which a reading that
     *  reads none of them is not one of the ones that counted. */
    @NoPartOfAReading(Why.COUNTER)
    private int aggregatesKept;

    /** How many times the aggregates of the way being read were asked after
     *  ({@link #aggregateInACase}), which a reading that asked none of them does not stand in. */
    @NoPartOfAReading(Why.COUNTER)
    private int aggregatesAsked;

    /** Whether {@code now} are the applications {@code then} were, each but for what was handed
     *  to the names it is read in. */
    private static boolean sameApplications(List<InputReads.Applications.Made> then,
                                            List<InputReads.Applications.Made> now) {
        if (then.size() != now.size()) {
            return false;
        }
        for (int i = 0; i < then.size(); i++) {
            if (!then.get(i).reads().butForWhatIsHanded()
                            .equals(now.get(i).reads().butForWhatIsHanded())
                    || !then.get(i).keptWhere().equals(now.get(i).keptWhere())) {
                return false;
            }
        }
        return true;
    }

    /**
     * What {@code added}, a container the body wrote out, adds up to ({@link #totalOfWrittenOut}).
     *
     * <p>The sum of a node is read at many readings of one comparison, and they differ in what the
     * applications on the way to them handed to names, which are no part of what a node that is not
     * read through those names is. A sum already read is taken again where the container is read to
     * the same ({@link Denotation#isReadAs}), and the comparison stands as it did for the elements
     * that one asked of. It costs no reading.
     */
    private LinearForm<Quantity> sumOfWrittenOut(Core added, InputReads at) {
        return sharedSums.shared(added, at, null, () -> sumOfWrittenOutAfresh(added, at),
                _ -> true);
    }

    private LinearForm<Quantity> sumOfWrittenOutAfresh(Core added, InputReads at) {
        Denotation container = at.standing(added, read.rules().symbols(),
                read.rules().newtypes());
        if (!(WrittenOutElements.of(container, read.rules().symbols(), read.rules().newtypes())
                instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        List<ReadMeaning.Occurrence> occurrences = each.occurrencesWhere(KeptTruths.readIn(read));
        if (occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty())
                || splitInto(at, occurrences.size(), container) != null) {
            return null;
        }
        List<LinearForm<Quantity>> forms = new ArrayList<>();
        for (ReadMeaning.Occurrence occurrence : occurrences) {
            Denotation element = occurrence.value();
            if (!(AffineForms.outcome(element.value(), element.at(), quantities())
                    instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                            LinearForm<Quantity> form))) {
                return null;
            }
            forms.add(form);
        }
        return LinearForm.sum(forms) instanceof ExactAnswer.Held<LinearForm<Quantity>>(var sum)
                ? sum : null;
    }

    /**
     * What a walk from a seed ends with, where {@code node} is one over a container the body wrote
     * out and every element is there on every row — or null where it is anything else.
     * Read from {@link #seedPlusWhatEachElementAdds}, which has already stood the node, and has
     * asked the walk over a position first.
     *
     * <p>The walk hands every element to its step once, in order, so what it ends with is the step
     * read once per element with what it carried standing for what the elements before came to.
     * Whatever the step does with it, it is read as it is written: a step that does not compose
     * into a form of the input is no form.
     *
     * @param call {@code node} as it stands, which the walk is read from
     */
    private LinearForm<Quantity> foldOfWrittenOut(Denotation call) {
        SeededWalk walk = SeededWalk.of(call.value(), blocksAt(call));
        // Unrolled in the order the container is written, which is the order of the walk only where
        // the operation hands the step its elements in the order the container holds them.
        if (walk == null || !walk.inTheContainersOrder()) {
            return null;
        }
        Denotation container = call.at().standing(walk.container(), read.rules().symbols(),
                read.rules().newtypes());
        if (!(WrittenOutElements.of(container, read.rules().symbols(), read.rules().newtypes())
                instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        List<ReadMeaning.Occurrence> occurrences = each.occurrencesWhere(KeptTruths.readIn(read));
        if (occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty())
                || splitInto(call.at(), occurrences.size(), container) != null
                || !(AffineForms.outcome(walk.seed(), call.at(), quantities())
                        instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                                LinearForm<Quantity> seed))) {
            return null;
        }
        BindingId accumulator = walk.accumulator().binding();
        LinearForm<Quantity> carried = seed;
        for (ReadMeaning.Occurrence occurrence : occurrences) {
            InputReads handing = call.at().handing(walk.element().binding(), occurrence.value(),
                    read.rules().newtypes());
            try (Restore _ = carriedSoFar.binding(accumulator, carried)) {
                if (!(AffineForms.outcome(walk.step().body(), handing, quantities())
                        instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                                LinearForm<Quantity> next))) {
                    return null;
                }
                carried = next;
            }
        }
        return carried;
    }

    /**
     * The seed and what the step adds over every element, where {@code node} is a walk from a seed
     * whose step only adds to the answer so far ({@link InputNumber#ofAWalkAdding}) — or null where
     * it is not.
     */
    private LinearForm<Quantity> seedPlusWhatEachElementAdds(Core node, InputReads at) {
        Core stands = Core.withoutStanding(node);
        if (SeededWalk.Part.taken(stands) != null) {
            return unlessUnread(() -> addedUpInAPartOfAWalk(node, at));
        }
        if (!(stands instanceof Core.PreservedCall) && !(stands instanceof Core.Read)) {
            return null;
        }
        Denotation walk = at.standing(node, read.rules().symbols(), read.rules().newtypes());
        InputNumber.SeedAndAdded added = InputNumber.ofAWalkAdding(walk.value(), read.domain(),
                walk.at(), read.rules(), blocksAt(walk));
        if (added == null) {
            added = InputNumber.ofAWalkJoiningTwoMaps(walk.value(), read.domain(), walk.at(),
                    read.rules(), blocksAt(walk));
        }
        if (added == null) {
            LinearForm<Quantity> ofAnAnswer =
                    unlessUnread(() -> seedPlusWhatEachElementOfAnAnswerAdds(walk));
            if (ofAnAnswer != null) {
                return ofAnAnswer;
            }
            LinearForm<Quantity> counted = unlessUnread(() -> addedUpByTheStep(walk));
            return counted != null ? counted : unlessUnread(() -> foldOfWrittenOut(walk));
        }
        return ofTheInput(added);
    }

    /** {@code added} as a form of the input's numbers. */
    private static LinearForm<Quantity> ofTheInput(InputNumber.SeedAndAdded added) {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        added.added().coefs().forEach((term, by) -> coefs.put(new DecisionAtom.OfTheInput(term),
                by));
        return new LinearForm<>(added.seed(), coefs);
    }

    /**
     * What a part of what a walk from a seed ends with comes to, where {@code node} takes that part
     * of such a walk ({@link #aPartOfAWalk}): the seed and the total of what its step adds, or how
     * many elements take each arm of it. Null where it is none of these.
     *
     * <p>A part that only adds is the total a fold over that part alone is, so a comparison of
     * {@code state(xs).score}, or of {@code s} out of {@code let (s, _) = state(xs)}, draws the line
     * {@code List.sum} of the same numbers draws, whatever the other parts do.
     */
    private LinearForm<Quantity> addedUpInAPartOfAWalk(Core node, InputReads at) {
        WalkOfAPart part = aPartOfAWalk(node, at);
        if (part == null) {
            return null;
        }
        InputNumber.SeedAndAdded added = InputNumber.ofAWalkAdding(part.walk(), read.domain(),
                part.at(), read.rules());
        return added != null ? ofTheInput(added)
                : addedUpByTheStep(part.walk(), part.at());
    }

    /**
     * A part of what a walk carries read as a walk of its own, and where the walk stands.
     *
     * @param walk the walk of the part alone ({@link SeededWalk#ofThePart})
     * @param at   where the walk it is a part of stands
     */
    private record WalkOfAPart(SeededWalk walk, InputReads at) {}

    /**
     * The walk of the part {@code node} takes of what a walk from a seed ends with, where that part
     * is a walk of its own ({@link SeededWalk#ofThePart}), a field of a record and a component of a
     * tuple alike. Null where {@code node} takes no such part.
     */
    private WalkOfAPart aPartOfAWalk(Core node, InputReads at) {
        SeededWalk.Taken taken = SeededWalk.Part.taken(node);
        if (taken == null) {
            return null;
        }
        Denotation whole = at.standing(taken.whole(), read.rules().symbols(),
                read.rules().newtypes());
        SeededWalk walk = SeededWalk.of(whole.value(), blocksAt(whole));
        InputReads walkAt = whole.at();
        // A part of a part is a part of the walk of the outer one.
        if (walk == null && aPartOfAWalk(whole.value(), whole.at()) instanceof WalkOfAPart outer) {
            walk = outer.walk();
            walkAt = outer.at();
        }
        SeededWalk part = walk == null ? null : walk.ofThePart(taken);
        return part == null ? null : new WalkOfAPart(part, walkAt);
    }

    /**
     * What a walk hands its step as {@code name}: the end it kept of what it carried, or where the
     * element stands — or empty where it is neither.
     *
     * <p>Either is handed past the first element only by a run that got through the whole step at
     * every element before, so where something says the step answers only somewhere
     * ({@link #whereItsOperatorsAnswer}) — {@code Int.max + i} anywhere in it, before the reading
     * or after it — the values read are not all handed, and it is neither. The comparison it is
     * read in is left out: what its arithmetic does is the relation's form. What may stop the walk
     * where nothing here says where is filed on the way to the reading as what may stop a run
     * there ({@code PathReachability}), as anywhere else.
     */
    private Optional<Quantity.HandedToTheStep> handedToTheStep(Core.Read name, InputReads at) {
        Optional<Quantity.KeptSoFar> kept = keptSoFar(name, at);
        Optional<Quantity.HandedToTheStep> handed = kept.isPresent() ? Optional.of(kept.get())
                : positionInTheWalk(name, at);
        if (handed.isEmpty() || askingWhereAStepAnswers.get()) {
            return handed;
        }
        Core.Block step = at.usesOfTheClosureTaking(name.binding()).applications().getFirst()
                .step();
        return read.settled(WhereOperatorsAnswer.ASKED,
                        new WhereOperatorsAnswer(new NodeRead(step.body(), at), name, null,
                                Set.of(), false, true)).answers().isEmpty()
                ? handed : Optional.empty();
    }

    /**
     * Where the element stands, where {@code name} is what a walk hands its step as the position
     * of the element it is applied to ({@link ClosureUses.Application#position}) — or empty where
     * it is anything else.
     *
     * <p>Only one operation may apply the step, to every element and from the first, and it has to
     * walk a container of the input that no other container holds: the values the name takes in a
     * run are then every position of that container, each once, which is what a reader of the
     * name is told ({@link Quantity.PositionInTheWalk}). A walk that stops early, or starts past
     * the first, hands some of them; a container inside another is one of many, and how many the
     * one walked holds is no number of one place.
     *
     * <p>And the name has to be read wherever the step runs ({@link WhatRunsWhenever}). Read
     * in a branch, an arm or a right operand, it is read at the positions of the applications that
     * enter it — under {@code i > 0} at none of a list of one — which are some of the positions and
     * not every one.
     *
     * <p>And a position past the first is read only by a run that got through the whole step at
     * every element before it, which is asked of what the walk hands the step whichever it is
     * ({@link #handedToTheStep}).
     */
    private Optional<Quantity.HandedToTheStep> positionInTheWalk(Core.Read name,
                                                                 InputReads at) {
        ClosureUses uses = at.usesOfTheClosureTaking(name.binding());
        if (uses == null || uses.theOnlyApplication().isEmpty()) {
            return Optional.empty();
        }
        ClosureUses.Application applied = uses.theOnlyApplication().get();
        if (!name.binding().equals(applied.position())
                || applied.applied() != HowAClosureIsApplied.TO_EVERY_ELEMENT
                || !WhatRunsWhenever.runs(name, applied.step().body(), read)
                || !(subjectOf(applied.container(), at) instanceof DecisionSubject.AnInput(
                        TermPath container, var _))
                || container.insideAContainer()
                || !(sizeOf(applied.container(), at) instanceof Sized.AsAForm(
                        LinearForm<Quantity> size))
                || !(soleQuantity(size) instanceof DecisionAtom.OfTheInput(
                        NumericTerm.FromOnePosition count, var _))
                || !Quantity.PositionInTheWalk.counts(count, container)) {
            return Optional.empty();
        }
        return Optional.of(new Quantity.PositionInTheWalk(container, count));
    }

    /**
     * The end a walk has kept by the element its step is applied to, where {@code name} is what the
     * walk carries into the step and the step keeps an end of it and a number of the element
     * ({@link SeededWalk#endKept}) — or empty where it is anything else.
     *
     * <p>Only one operation may apply the step, and the walk has to start from a number written
     * out or one number of the input outside what it walks, and walk a container of the input
     * whose elements the number is read off: what is kept is then that end of the seed and of the
     * number on the elements before, which is what the range of the carried value is worked out
     * from.
     */
    private Optional<Quantity.KeptSoFar> keptSoFar(Core.Read name, InputReads at) {
        ClosureUses uses = at.usesOfTheClosureTaking(name.binding());
        if (uses == null || uses.theOnlyApplication().isEmpty()) {
            return Optional.empty();
        }
        Denotation call = new Denotation(uses.theOnlyApplication().get().call(), at);
        SeededWalk walk = SeededWalk.of(call.value(), blocksAt(call));
        if (walk == null || !name.binding().equals(walk.accumulator().binding())) {
            return Optional.empty();
        }
        SeededWalk.AnEndKept<InputReads> kept = walk.endKept(at, sides());
        Quantity.KeptSoFar.Seed seed = kept == null ? null : seedOf(walk.seed(), at);
        if (seed == null || !(AffineForms.outcome(kept.value().value(), kept.value().at(),
                quantities()) instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                        LinearForm<Quantity> value))
                || !(soleQuantity(value) instanceof DecisionAtom.OfTheInput(
                        NumericTerm.FromOnePosition each, var _))
                || !(subjectOf(walk.container(), at) instanceof DecisionSubject.AnInput(
                        TermPath container, var _))
                || !each.placesReadOff().stream()
                        .allMatch(place -> place.isAtOrUnder(container.element()))
                || (seed instanceof Quantity.KeptSoFar.Seed.OfTheInput(var from)
                        && from.placesReadOff().stream()
                                .anyMatch(place -> place.isAtOrUnder(container)))) {
            return Optional.empty();
        }
        NumericTerm.FromOnePosition howMany = sizeOf(walk.container(), at)
                instanceof Sized.AsAForm(LinearForm<Quantity> size)
                && soleQuantity(size) instanceof DecisionAtom.OfTheInput(
                        NumericTerm.FromOnePosition count, var _) ? count : null;
        return Optional.of(new Quantity.KeptSoFar(kept.extreme(), seed, container, each,
                howMany));
    }

    /**
     * The end kept of the numbers of the earlier elements of one key, where {@code name} is what
     * the step of a fold filing the least or the greatest of each key's numbers finds under the
     * element's key ({@link KeyedAccumulation}): the value an operation filing under a key hands
     * its closure, or the one an arm of a lookup of the key opens — or empty where it is anything
     * else.
     *
     * <p>The fold is reached from the map the filing or the lookup reads, which is the answer so
     * far of the step, and the name has to be the one that fold's reading of its step says it
     * finds the value under. The key has to be a place of the element: a key worked out of it is
     * no place two elements can share, and the fold is not read as keyed then.
     */
    private Optional<Quantity.KeptSoFar> keptUnderAKey(Core.Read name, InputReads at) {
        Symbols symbols = read.rules().symbols();
        DeclarationNewtypes newtypes = read.rules().newtypes();
        Denotation opened = at.lookupOpenedBy(name.binding());
        Denotation asked;
        if (opened != null) {
            asked = opened;
        } else {
            ClosureUses uses = at.usesOfTheClosureTaking(name.binding());
            if (uses == null || uses.theOnlyApplication().isEmpty()) {
                return Optional.empty();
            }
            asked = new Denotation(uses.theOnlyApplication().get().call(), at);
        }
        Core map = AnOperationApplied.of(asked.value()) instanceof AnOperationApplied applied
                ? KeyedAccumulation.mapOf(applied) : null;
        if (map == null || !(Core.withoutStanding(
                asked.at().standing(map, symbols, newtypes).value())
                instanceof Core.Read answerSoFar)) {
            return Optional.empty();
        }
        ClosureUses folds = at.usesOfTheClosureTaking(answerSoFar.binding());
        if (folds == null || folds.theOnlyApplication().isEmpty()) {
            return Optional.empty();
        }
        Denotation whole = at.standing(folds.theOnlyApplication().get().call(), symbols, newtypes);
        KeyedAccumulation filed = KeyedAccumulation.of(whole.value(), whole.at(), sides(),
                blocksAt(whole));
        if (filed == null || !(filed.filed() instanceof KeyedAccumulation.Filed.Kept kept)
                || !name.binding().equals(kept.found())) {
            return Optional.empty();
        }
        WhereFiled where = whereFiled(whole, filed);
        if (where == null || where.value() == null) {
            return Optional.empty();
        }
        NumericTerm.FromOnePosition each = new NumericTerm.ValueOf(where.value());
        if (!readOnAnOrder(each)
                || Quantity.KeptSoFar.Seed.OfTheKey.holdsTheNumber(where.key(), each)) {
            return Optional.empty();
        }
        NumericTerm.FromOnePosition howMany = sizeOf(filed.walked(), whole.at())
                instanceof Sized.AsAForm(LinearForm<Quantity> size)
                && soleQuantity(size) instanceof DecisionAtom.OfTheInput(
                        NumericTerm.FromOnePosition count, var _) ? count : null;
        return Optional.of(new Quantity.KeptSoFar(kept.extreme(),
                new Quantity.KeptSoFar.Seed.OfTheKey(where.key(), opened == null
                        ? Optional.empty() : Optional.of(new EnteredArm(name.binding()))),
                where.container(), each, howMany));
    }

    /** What a walk starting from {@code seed} starts from: a number written out, or one number
     *  of the input — or null where it is anything else. */
    private Quantity.KeptSoFar.Seed seedOf(Core seed, InputReads at) {
        ExactRatio written = sides().constant(seed, at);
        if (written != null) {
            return new Quantity.KeptSoFar.Seed.Written(written);
        }
        return AffineForms.outcome(seed, at, quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                        LinearForm<Quantity> form)
                && soleQuantity(form) instanceof DecisionAtom.OfTheInput(
                        NumericTerm.FromOnePosition number, var _)
                ? new Quantity.KeptSoFar.Seed.OfTheInput(number) : null;
    }

    /**
     * What this reading calls an atom of a number: a number of the input where the expression is
     * one, what a division by a written number leaves of a form of them, a number a dependency
     * answered where the call is written, and otherwise a number of a
     * value the body bound, named by its binding and the fields read off it — an answer given a name
     * among them.
     *
     * <p>A name is one value only where it is one on a run. A name handed each element of a
     * container, or one that can be any of several values, stands for a different value each time
     * it is read, so a relation over it relates nothing and it is no atom.
     *
     * <p>It reads and tells nothing of the operations it reads through: what a run works out is
     * told by the walk of it ({@link #operatorsIn}), node by node.
     */
    private AffineForms.Reading<Quantity, InputReads> quantities() {
        return quantities(null, null);
    }

    /**
     * The same, handing {@code composedAs} the form {@code asked} is composed as where the
     * arithmetic composes it — as an operator, or as a newtype's construction over the number it
     * wraps — and nothing where it reads the node some other way: a product of two numbers read
     * as one number stands for the product an {@code Int} holds, and is no account of where the
     * product answers. What else the reading composes on the way is not handed over.
     */
    private AffineForms.Reading<Quantity, InputReads> quantities(
            Core asked, Consumer<LinearForm<Quantity>> composedAs) {
        return quantities(asked, composedAs, elementsOfAForm());
    }

    // What a form read here holds is held to one element of each container, whether or not it is
    // a side of a comparison: a form holds a number once, and two elements of one container stand
    // at one position, so a form holding both would hold one number twice — and cancel or add up
    // to what was not written. The comparison's own where one is being read, so that its sides
    // are held together; else this form's.
    private ElementsMet elementsOfAForm() {
        ElementsMet held = elementsMet.get();
        return held == ElementsMet.NONE ? new ElementsMet() : held;
    }

    private AffineForms.Reading<Quantity, InputReads> quantities(
            Core asked, Consumer<LinearForm<Quantity>> composedAs, ElementsMet held) {
        return new AffineForms.Reading<>() {

            @Override
            public void composed(Core operation, LinearForm<Quantity> form) {
                if (asked != null && Core.withoutStanding(operation) == asked) {
                    composedAs.accept(form);
                }
            }

            @Override
            public void constructed(Core.Construct construct, TypeView type,
                                    LinearForm<Quantity> value, InputReads at) {
                if (asked != null && Core.withoutStanding(construct) == asked) {
                    composedAs.accept(value);
                }
            }

            @Override
            public void answeredByTheLibrary(Core call, LinearForm<Quantity> form,
                                             WhereAnOperatorAnswers where) {
                AffineForms.Reading.super.answeredByTheLibrary(call, form, where);
                if (asked != null && Core.withoutStanding(call) == asked) {
                    composedAs.accept(form);
                }
            }

            // A reading handed a node to tell of is told the operations the walk inside a name
            // composed, which an answer kept would not tell. What a name folds to tells nothing.
            @Override
            public <T> T answerOfAName(ValueStanding.NameQuestion question, Core value,
                                       InputReads at, Supplier<T> fresh) {
                return asked != null && question == ValueStanding.NameQuestion.FORM
                        ? fresh.get()
                        : sharedNames.answerOf(question, value, at, held, fresh, () -> 0);
            }

            @Override
            public Symbols symbols() {
                return read.rules().symbols();
            }

            @Override
            public DeclarationAccess declarations() {
                return read.rules().declarations();
            }

            @Override
            public LinearForm<Quantity> leafOf(Core node, InputReads at) {
                return leafOf(node, at, null);
            }

            // Every leaf asked of its elements once, at the door, whichever reading of it answers,
            // and the readings it goes on into held to the same: a reading of a leaf that returns
            // before the number reading would otherwise put in what nothing held.
            @Override
            public LinearForm<Quantity> leafOf(
                    Core node, InputReads at,
                    AffineForms.Outcome.StoppedAt<Quantity, InputReads> inside) {
                try (Restore _ = elementsMet.set(held)) {
                    return held.admits(node, Set.of(), at, read.rules().newtypes())
                            ? leafHeld(node, at, inside) : null;
                }
            }

            private LinearForm<Quantity> leafHeld(
                    Core node, InputReads at,
                    AffineForms.Outcome.StoppedAt<Quantity, InputReads> inside) {
                if (Core.withoutStanding(node) instanceof Core.Read name
                        && carriedSoFar.get(name.binding()) instanceof LinearForm<Quantity> carried) {
                    return carried;
                }
                LinearForm<Quantity> filedUnder = valueOfAnEntry(node, at);
                if (filedUnder != null) {
                    return filedUnder;
                }
                LinearForm<Quantity> underItsOwnKey = valueUnderOneOfItsOwnKeys(node, at);
                if (underItsOwnKey != null) {
                    return underItsOwnKey;
                }
                LinearForm<Quantity> lookedUp = valueLookedUpUnderAKey(node, at);
                if (lookedUp != null) {
                    return lookedUp;
                }
                LinearForm<Quantity> added = seedPlusWhatEachElementAdds(node, at);
                if (added != null) {
                    return added;
                }
                LinearForm<NumericTerm> numbers = InputNumber.formOf(node, read.domain(), at,
                        read.rules(), elementsMet.get());
                if (numbers != null) {
                    return numbers.over(term ->
                            LinearForm.<Quantity>atom(new DecisionAtom.OfTheInput(term)));
                }
                LinearForm<Quantity> totalOfAWalk = totalOfWhatAWalkAnswers(node, at);
                if (totalOfAWalk != null) {
                    return totalOfAWalk;
                }
                // A name for another element of a container the comparison is already read of is
                // no number of the input, and what it is made of is not followed further.
                if (elementsMet.get().crowded()) {
                    return null;
                }
                // How many an operation's answer holds, as its law says of its arguments.
                if (AnOperationApplied.of(Core.withoutStanding(node)) instanceof AnOperationApplied
                        measured && measured.operation() instanceof ValueName.Stdlib measure
                        && DefaultBoundOperationFacts.get().takenAs(measure)
                                instanceof TakenAs.HowManyItHolds
                        && measured.args().size() == 1) {
                    // Where its law says nothing of what it was handed, it is still a number a
                    // run may work out, which is asked below.
                    return sizeOf(measured.args().getFirst(), at)
                            instanceof Sized.AsAForm(LinearForm<Quantity> form) ? form
                            : whatACallAnswersOnARun(node, Core.withoutStanding(node), at);
                }
                // What a container the body wrote out adds up to, element by element.
                LinearForm<Quantity> total = totalOfWrittenOut(node, at);
                if (total != null) {
                    return total;
                }
                // What a division by a written number leaves of a form of the input's numbers,
                // which is the same number however the comparison it is met in is written: in it,
                // behind a name, or with arithmetic round it.
                Quantity.RemainderOfADividend remainder =
                        stoppedForANonConstantDivisor(node, inside) ? null : remainderAt(node, at);
                if (remainder != null) {
                    return LinearForm.atom(remainder);
                }
                // The month a date moved by months lands in, which is a remainder of the month of
                // the date moved.
                LinearForm<Quantity> landedIn = monthAMoveLandsIn(node, at);
                if (landedIn != null) {
                    return landedIn;
                }
                // What two numbers of the input come to multiplied, where the arithmetic stopped at
                // the product itself: one number, whichever factor was written first.
                LinearForm<Quantity> product = productAt(node, at, inside);
                if (product != null) {
                    return product;
                }
                // And what one of them leaves of another divided by it, likewise.
                LinearForm<Quantity> byAnInput = remainderByAnInputAt(node, at, inside);
                if (byAnInput != null) {
                    return byAnInput;
                }
                List<TermPath.Step> steps = new ArrayList<>();
                Core under = Core.withoutStanding(node);
                while (true) {
                    if (under instanceof Core.FieldProjection projection) {
                        under = Core.withoutStanding(projection.lastAccess());
                    } else if (under instanceof Core.FieldAccess access) {
                        if (Location.isStep(access.target().type(), access.field(),
                                read.rules().newtypes())) {
                            steps.addFirst(new TermPath.Step.Field(access.field()));
                        }
                        under = Core.withoutStanding(access.target());
                    } else {
                        break;
                    }
                }
                NumericMeasures.Measured measured =
                        subjects.measureWhereAnAnswerMayBeHeld(node, at);
                if (measured != null) {
                    DecisionAtom takenOfAnAnswer = subjects.takenOfAnAnswer(measured, at);
                    if (takenOfAnAnswer != null) {
                        return LinearForm.atom(takenOfAnAnswer);
                    }
                    LinearForm<Quantity> summed = sumOverTheElementsOfAnAnswer(measured, at);
                    if (summed != null) {
                        return summed;
                    }
                }
                // A number a dependency answered, which a row stands in and so controls, named as
                // the decision table names it: the evaluation of the call, whether it is written
                // here or a name for it is.
                DecisionSubject.AnAnswer answered = answerAt(node, at);
                if (answered != null) {
                    return LinearForm.atom(new DecisionAtom.OfAnAnswer(answered));
                }
                if (!(under instanceof Core.Read name)) {
                    return whatACallAnswersOnARun(node, under, at);
                }
                // A binding whose value turns on which application this is holds another value on
                // the next, and its name would name them alike.
                if (at.turnsOnAnApplication(name)) {
                    return null;
                }
                // What a fold filing an end of each key's numbers finds under the key is the end
                // of the earlier elements of that key, however the name is given.
                if (steps.isEmpty()) {
                    Optional<Quantity.KeptSoFar> underAKey = keptUnderAKey(name, at);
                    if (underAKey.isPresent()) {
                        return LinearForm.atom(new Quantity.OfABinding(name.binding(), steps,
                                node.type(), Optional.empty(), Optional.of(underAKey.get())));
                    }
                }
                return switch (at.meaningOf(name, read.rules().symbols(), read.rules().newtypes())) {
                    // An element no position holds and no reading writes out may still be one of
                    // every whole number between two, which says where it lies and which values
                    // it takes.
                    case ReadMeaning.Element _ when steps.isEmpty() -> wholeNumberInTurn(name, at)
                            .map(number -> LinearForm.<Quantity>atom(new Quantity.OfABinding(
                                    name.binding(), steps, node.type(), Optional.empty(),
                                    Optional.of(number))))
                            .orElse(null);
                    case ReadMeaning.Element _, ReadMeaning.OneOf _, ReadMeaning.NoneHeld _,
                         ReadMeaning.MoreThanAreWrittenOut _, ReadMeaning.Position _ -> null;
                    // A name given a choice between values holds whichever arm was taken, which
                    // is a number for each case and not one the body bound.
                    case ReadMeaning.Through(Denotation denotes)
                            when Choice.of(underItsAccesses(denotes).value()) != null -> null;
                    // And so does one given a value worked out from such a choice: the reading
                    // reads it on each arm.
                    case ReadMeaning.Through _ when inside != null && aWayInAt(inside) != null ->
                            null;
                    // A name for one value the source wrote out stands for that value, which no
                    // binding of the body works out: it is no atom of its own, as the value written
                    // where the name is is none. Where the reading of it stopped is still the stop
                    // the walk reports, at the name. A name for one of several written values is
                    // not one value, and stays a name.
                    case ReadMeaning.Through _ when at.writtenOutAsOneValue(name,
                            read.rules().symbols(), read.rules().newtypes()) -> null;
                    // A name read through to what it was given, which the reading stopped inside
                    // where it did: the value is named by its binding, and why its number is none
                    // of the input's goes with it.
                    case ReadMeaning.Through _ -> LinearForm.atom(new Quantity.OfABinding(
                            name.binding(), steps, node.type(),
                            Optional.ofNullable(inside).map(Pullback.this::noFormOf),
                            Optional.empty()));
                    // A name nothing is bound to here may still be what a walk hands its step,
                    // which says where its value lies, or the element an index written down
                    // picks, which says which element it is.
                    case ReadMeaning.Unknown _ -> LinearForm.atom(new Quantity.OfABinding(
                            name.binding(), steps, node.type(), Optional.empty(),
                            readOffAContainer(name, steps, at)));
                };
            }

            /**
             * The whole number {@code under}, a call some source wrote, answers on a run, where
             * a run works it out and no reading does ({@link GuardThresholds#isWorkedOutByARun})
             * — or null where it is no such call, or its value turns on which application this
             * is. One value, as a name bound to the call would stand for: a comparison over it
             * is the same statement whether or not the body named it.
             */
            private LinearForm<Quantity> whatACallAnswersOnARun(Core node, Core under,
                                                              InputReads at) {
                ConstructOccurrence call = switch (Core.withoutStanding(under)) {
                    case Core.Call made -> made.occurrence();
                    case Core.PreservedCall kept -> kept.occurrence();
                    default -> null;
                };
                if (!callsStandAsValues.get() || call == null
                        || call.equals(ConstructOccurrence.unwritten())
                        || !Type.INT.equals(node.type())
                        || !GuardThresholds.isWorkedOutByARun(under, at, read)
                        || at.turnsOnAnApplication(under)) {
                    return null;
                }
                return LinearForm.atom(new Quantity.OfACall(call, node.type(),
                        Optional.of(noRuleFor(under, at))));
            }

            @Override
            public InputReads inside(Core.LetIn li, InputReads at) {
                return at.and(li.binder(), li.value());
            }

            @Override
            public ValueStanding.ReadThrough<InputReads> readThrough(Core.Read name, InputReads at) {
                // A name given what a dependency answered is read through to the call, which is
                // the evaluation it names ({@link InputReads#answerAt}): the answer a row stands in
                // and a reader walking the tree relates by that evaluation.
                return NameAnswers.denoting(name, at, read.rules().symbols(),
                        read.rules().newtypes());
            }

            @Override
            public List<ValueStanding.ReadThrough<InputReads>> alternativesOf(Core.Read name,
                                                                           InputReads at) {
                return NameAnswers.alternativesOf(name, at, read.rules().symbols(),
                        read.rules().newtypes(), subjects.kept());
            }

            @Override
            public ValueStanding.ReadThrough<InputReads> taken(Core node, InputReads at) {
                return NameAnswers.taken(node, at);
            }

            @Override
            public LinearForm<Core> takenAsAForm(Core node, InputReads at) {
                return NameAnswers.takenAsAForm(node, at);
            }

            @Override
            public boolean readsThrough(Core.FieldAccess fa, InputReads at) {
                // A field of a value that stands nowhere is arithmetic's to walk into, as it is for
                // the reading of the input's own numbers ({@link AffineReading}).
                boolean stands = !(at.pathOf(fa.target(), read.rules().newtypes())
                        instanceof ValuesAt.NotAPosition);
                return !stands && !Location.isStep(fa.target().type(), fa.field(),
                        read.rules().newtypes());
            }

        };
    }

    /** A form over the input's numbers, as one over the quantities a relation is written over. */
    private static LinearForm<Quantity> asQuantities(LinearForm<DecisionAtom> form) {
        return new LinearForm<>(form.constant(), new LinkedHashMap<>(form.coefs()));
    }

    /**
     * A comparison of a truth a row controls against a truth written out, or null where it is no
     * such comparison.
     *
     * <p>A truth of the input as the reading of the input reads one, and one a dependency answered
     * as the decision table does: {@code known(name) == false} holding is {@code known(name)} not
     * holding, over either.
     */
    private Derivation truthCompared(StatedComparison comparison, InputReads reads) {
        InputTruth truth = InputTruth.compared(comparison, true, reads, read.rules().symbols(),
                read.rules().newtypes());
        if (truth != null) {
            return new Derivation.ATruthCompared(new DecisionSubject.AnInput(truth.at()),
                    truth.held());
        }
        return BooleanMeaning.againstATruth(comparison, true, side -> folded(side, reads),
                        side -> subjects.isTheTruthOfAnAnswer(side, reads))
                .map(against -> subjects.truthOf(against.side(), against.held(), reads))
                .<Derivation>map(stood -> new Derivation.ATruthCompared(stood.condition().of(),
                        stood.held()))
                .orElse(null);
    }

    /**
     * A truth held against a truth the source settles, as that truth or its denial — or null where
     * neither side is a truth held against one written out.
     *
     * <p>Whatever the truth is: what it states is read as any truth is ({@link #observe}), through
     * a name, a denial or a choice by cases. The truth of a subject a row controls is read by the
     * rule before this one, which keeps the comparison as the part it is; this is every other.
     */
    private Derivation heldAgainstAWrittenTruth(StatedComparison stated, InputReads reads) {
        return BooleanMeaning.againstATruth(stated, true, side -> folded(side, reads),
                        side -> BooleanMeaning.truthOf(folded(side, reads)).isEmpty())
                .<Derivation>map(against -> new Derivation.HeldAgainstAWrittenTruth(
                        observe(against.side(), AnswerAspect.TRUTH, reads), against.held()))
                .orElse(null);
    }

    /**
     * Whether two values, each standing as a case written with nothing in it or each as a string
     * written out, are the same — or null where the comparison is no such one.
     *
     * <p>Neither side is a place a row writes at, so there is nothing a line could be drawn on: what
     * it states is the same on every row, and it is what the two values are. {@code Alice == Alice}
     * holds and {@code Alice == Bob} does not, which a filter handed the values written out asks
     * of each element it keeps; and {@code "b" == "a"} does not, which a choice of strings read in
     * each of its cases asks of the case taken ({@link #throughWhatItStopsAt}).
     */
    private Derivation ofTwoValuesWrittenOut(StatedComparison stated, InputReads reads) {
        Rel rel = stated.claim().statedRelation();
        if (rel != Rel.EQ && rel != Rel.NE) {
            return null;
        }
        Object left = valueWrittenAt(stated.left(), reads);
        Object right = left == null ? null : valueWrittenAt(stated.right(), reads);
        // Two of one kind: a case and a string are not compared, and are no answer here.
        return right == null || left.getClass() != right.getClass() ? null
                : new Derivation.WrittenOut(left.equals(right) == (rel == Rel.EQ));
    }

    /**
     * A value of a sum compared with one of its cases, as that value being the case or not — or
     * null where the comparison is no such one ({@link CaseCompared}).
     *
     * <p>What an arm of a {@code match} selecting the case states, so that the two writings state
     * one thing and no line is drawn on the order the cases are declared in.
     */
    private static Derivation ofACaseCompared(CaseCompared compared) {
        if (compared == null) {
            return null;
        }
        return new Derivation.UnderADenial(new Derivation.CasesOfASubject(
                new DecisionSubject.AnInput(compared.at()), compared.selected()),
                !compared.heldAtTheCase());
    }

    /** The case {@code side} stands as, where it stands as one written with nothing in it, or the
     *  string, where it stands as one written out — or null. */
    private Object valueWrittenAt(Core side, InputReads reads) {
        return switch (Core.withoutStanding(reads.standing(side, read.rules().symbols(),
                read.rules().newtypes()).value())) {
            case Core.UnitValue unit -> unit.data();
            case Core.Str text -> text.value();
            default -> null;
        };
    }

    /**
     * The subject a row controls that {@code e} is the truth of: a position, or what a dependency
     * answered — or null where it is neither.
     */
    private DecisionSubject truthAt(Core e, InputReads reads) {
        TermPath position = InputTruth.positionOf(e, reads, read.rules().newtypes());
        return position != null ? new DecisionSubject.AnInput(position) : answerAt(e, reads);
    }

    /** The subject a row controls that {@code e} stands for: a position the input is written at, or
     *  what a dependency answered — or null where it is neither. */
    private DecisionSubject subjectOf(Core e, InputReads reads) {
        return reads.pathOf(e, read.rules().newtypes()) instanceof ValuesAt.At(TermPath at)
                ? new DecisionSubject.AnInput(at) : answerAt(e, reads);
    }

    /**
     * The subject whose elements a walk over {@code walked} quantifies: what {@link #subjectOf}
     * says {@code walked} is, or else the container whose every element {@code walked} holds, each
     * as often — which is where a reordering of a list's elements is quantified, though it is no
     * place a row writes. Null where it is neither.
     *
     * <p>Only the container is named here. What the walk answers still depends on the order it
     * takes, which its step is read for.
     */
    private DecisionSubject walkedContainer(Core walked, InputReads reads) {
        DecisionSubject itself = subjectOf(walked, reads);
        if (itself != null) {
            return itself;
        }
        TermPath from = reads.containerWhoseEveryElementIsIn(walked, read.rules().newtypes());
        return from == null ? null : new DecisionSubject.AnInput(from);
    }

    /** What a dependency answered, or a place inside it, that {@code e} is — or null where it is
     *  no such thing. */
    private DecisionSubject.AnAnswer answerAt(Core e, InputReads reads) {
        return subjects.anAnswer(e, reads);
    }

    /**
     * What the sum {@code measured} takes over what a closure answers of each element of a list a
     * dependency answered adds up to, or null where it is no such sum.
     *
     * <p>Read as the input's sums over a run are: the closure's answer on one element is a form of
     * that element's numbers, and the sum is those numbers' sums over the elements and the constant
     * times how many there are. Only a form of the element's own numbers is one: a number of the
     * input beside them is added once for each element, which no sum of the answer says. And only
     * a walk handed every element of the answer's list, each as often, through the operations
     * that keep every element, or one handed what filters, takes and drops keep of it, which is
     * every element counting nought where they do not keep it ({@link #sumOfWhatIsComputed}). The
     * same operations may stand between the sum and the walk, since a sum does not turn on the
     * order of what it adds up.
     */
    private LinearForm<Quantity> sumOverTheElementsOfAnAnswer(NumericMeasures.Measured measured,
                                                              InputReads at) {
        if (!measured.arguments().none()
                || !(measured.takenAs() instanceof TakenAs.TheSumOfWhatItHolds)) {
            return null;
        }
        Symbols symbols = read.rules().symbols();
        DeclarationNewtypes newtypes = read.rules().newtypes();
        // The outermost walk first, since it may be the one that makes the numbers; where it does
        // not, what puts them in another order, or answers each as it is, beside it is the same
        // sum, and the one beneath is asked.
        Denotation walk = at.standing(measured.of(), symbols, newtypes);
        while (walk != null) {
            ElementBindings.StepOnEachElement step =
                    ElementBindings.stepAnsweredOnEachElement(walk.value(), blocksAt(walk));
            Denotation standing = walk;
            LinearForm<Quantity> summed =
                    unlessUnread(() -> sumOverTheWalk(measured, standing, step));
            if (summed != null) {
                return summed;
            }
            walk = walk.at().stepKeepingEveryElement(walk, symbols, newtypes);
        }
        return null;
    }

    /** What {@code step}, applied by {@code walk}, adds up to over every element of the list a
     *  dependency answered ({@link #sumOverTheElementsOfAnAnswer}) — or null where it is not
     *  handed one. */
    private LinearForm<Quantity> sumOverTheStep(NumericMeasures.Measured measured, Denotation walk,
                                                ElementBindings.StepOnEachElement step) {
        Denotation walked = walk.at().standing(step.walked(), read.rules().symbols(),
                read.rules().newtypes());
        DecisionSubject.AnAnswer list = answerWhoseEveryElementIsHeldBy(walked);
        if (list == null || !(AffineForms.outcome(step.step().body(), walk.at(), quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var each))) {
            return null;
        }
        return addedUpOverTheElementsOfAnAnswer(list, walked.value(), each, measured.operation());
    }

    /**
     * What {@code walk} adds up to over the elements of a list a dependency answered, where it is
     * a step applied to each element, or a take or drop that keeps some of them by where each
     * stands — or null where it is neither.
     *
     * <p>A step that is handed the position is read for what it computes of an element, as the
     * input's is, and what that comes to is {@link #sumOfWhatIsComputed}'s to say. A step that
     * computes the same whatever the position was handed is the sum of the elements' own numbers
     * the answer's sums already say, which is asked first, so one number is one term however a
     * closure that ignores its position was spelled; only where that reads nothing is the
     * computation asked of, since a test of the position that holds of every position or of none
     * is read away to a number that turns on none.
     */
    private LinearForm<Quantity> sumOverTheWalk(NumericMeasures.Measured measured, Denotation walk,
                                                ElementBindings.StepOnEachElement step) {
        if (step != null) {
            ElementAnswer closure = walk.at().answerAt(step.element().binding());
            ElementValue computed = closure == null ? null
                    : InputNumber.computedOfAnAnswersElement(closure, walk.at(), read.rules());
            Type each = closure == null ? null : closure.body().type();
            ValueName.Stdlib operation = measured.operation();
            LinearForm<Quantity> summed = computed == null || !computed.readsThePosition() ? null
                    : sumOfWhatIsComputed(operation, step.walked(), walk.at(), computed, each);
            if (summed == null) {
                summed = sumOverTheStep(measured, walk, step);
            }
            if (summed == null && computed != null && !computed.readsThePosition()) {
                summed = sumOfWhatIsComputed(operation, step.walked(), walk.at(), computed, each);
            }
            return summed;
        }
        InputNumber.KeptOfAList kept = InputNumber.keptOfAnAnswer(walk, null, null, read.rules());
        return kept == null ? null
                : sumOfWhatIsComputed(measured.operation(), kept.list().value(),
                        kept.list().at(), kept.computed(), kept.each());
    }

    /**
     * What {@code computed}, made of each element of the list {@code list} holds, adds up to — or
     * null where the list is not one a dependency answered, or the elements are not shown to be
     * handed in an order the computation needs.
     *
     * <p>The numbers the input's are ({@code InputNumber.overTheElements}). A computation that
     * turns on where each element stands is a number of its own: the sum is of the elements in the
     * order they are handed in, so a list put in any other order is none of it
     * ({@link InputReads#answerHandedInOrder}). A form of the elements' own numbers is nought where
     * it is, every element where it is the element, and in either case the same in any order the
     * elements stand. A choice of numbers written out counts the elements meeting it, which is the
     * count's to say, and any other choice is a number of its own over the elements in no order.
     *
     * <p>A computation reading no position, of what filters, takes and drops keep of an answer, is
     * that computation over the answer counting nought where they do not keep the element
     * ({@link InputNumber#keptOfAnAnswer}), as over the input.
     */
    private LinearForm<Quantity> sumOfWhatIsComputed(ValueName.Stdlib operation,
                                                     Core list, InputReads at,
                                                     ElementValue computed, Type each) {
        Denotation listed = at.standing(list, read.rules().symbols(), read.rules().newtypes());
        ElementValue counted = computed;
        if (!computed.readsThePosition()) {
            InputNumber.KeptOfAList kept =
                    InputNumber.keptOfAnAnswer(listed, computed, each, read.rules());
            if (kept != null) {
                listed = kept.list();
                counted = kept.computed();
            }
        }
        if (counted.readsThePosition()) {
            DecisionSubjects.AnAnswerInOrder ordered =
                    subjects.anAnswerHandedInOrder(listed.value(), listed.at());
            return ordered == null || each == null ? null
                    : LinearForm.atom(new DecisionAtom.ComputedOverAnAnswer(operation,
                            ordered.list(), counted, each, ordered.direction()));
        }
        DecisionSubject.AnAnswer answer = answerWhoseEveryElementIsHeldBy(listed);
        if (answer == null) {
            return null;
        }
        if (counted instanceof ElementValue.Affine(var form)) {
            return addedUpOverTheElementsOfAnAnswer(answer, listed.value(),
                    DecisionSubjects.overTheElementsOf(answer, form), operation);
        }
        return counted.weighsOnlyWhatTheElementMeets() || each == null ? null
                : LinearForm.atom(new DecisionAtom.ComputedOverAnAnswer(operation, answer,
                        counted, each, null));
    }

    /**
     * What a dependency answered, or a place inside it, whose every element {@code walked} holds,
     * each as often — or null where it is no such thing.
     */
    private DecisionSubject.AnAnswer answerWhoseEveryElementIsHeldBy(Denotation walked) {
        return subjects.anAnswerWhoseEveryElementIsHeldBy(walked.value(), walked.at());
    }

    /**
     * What {@code each}, a form over the numbers of each element of the list {@code list} is,
     * adds up to over all of them, where it is over the elements' own numbers — or null where
     * a number of the input stands beside them, or the size is not in hand.
     *
     * <p>Where {@code each} is the element and nothing else, the sum is the number {@code sum}
     * takes of the list itself, the term a total written of the list is, so one number has one
     * term however the walk that makes it was spelled.
     */
    private LinearForm<Quantity> addedUpOverTheElementsOfAnAnswer(
            DecisionSubject.AnAnswer list, Core walked, LinearForm<Quantity> each,
            ValueName.Stdlib sum) {
        DecisionSubject element = list.element();
        boolean ofTheElementsOwn = each.coefs().keySet().stream().allMatch(number ->
                number instanceof DecisionAtom.OfAnAnswer(DecisionSubject.AnAnswer of)
                        && of.isAtOrUnder(element));
        if (ofTheElementsOwn && each.constant().signum() == 0 && each.coefs().size() == 1
                && each.coefs().containsKey(new DecisionAtom.OfAnAnswer(
                        (DecisionSubject.AnAnswer) element))
                && ExactRatio.ONE.equals(each.coefs().values().iterator().next())) {
            return LinearForm.atom(new DecisionAtom.TakenOfAnAnswer(sum, TakenArguments.NONE,
                    list, walked.type()));
        }
        DecisionAtom size = each.constant().signum() == 0 ? null
                : sizeOfSubject(list, walked.type());
        return !ofTheElementsOwn || (size == null && each.constant().signum() != 0) ? null
                : Quantity.SumOver.over(list, each, size);
    }

    /**
     * What a walk from a seed ends with, where {@code call} is one over the elements of a list a
     * dependency answered whose step adds a number of the element alone to what it carried: the
     * seed and those numbers added up over the elements — or null where it is anything else.
     *
     * <p>By induction over the walk, which hands every element to the step once. The step is read
     * once with what it carried standing for any number, and has to come to that number once and
     * a form of the element's own numbers that does not read it: then it is so for every answer
     * so far, and the walk is {@code seed + Σ w(x)}, which is what the sum of the same numbers
     * is ({@link #sumOverTheElementsOfAnAnswer}).
     */
    private LinearForm<Quantity> seedPlusWhatEachElementOfAnAnswerAdds(Denotation call) {
        SeededWalk walk = SeededWalk.of(call.value(), blocksAt(call));
        if (walk == null) {
            return null;
        }
        Denotation walked = call.at().standing(walk.container(), read.rules().symbols(),
                read.rules().newtypes());
        DecisionSubject.AnAnswer list = answerWhoseEveryElementIsHeldBy(walked);
        Denotation over = walked;
        if (list == null) {
            // A walk over what a walk answered for each element of a list is a walk over those
            // elements, the step read through what was answered of each, as a total of what was
            // answered is (sumOverTheWalk).
            ElementBindings.StepOnEachElement beneath =
                    ElementBindings.stepAnsweredOnEachElement(walked.value(), blocksAt(walked));
            if (beneath != null) {
                over = walked.at().standing(beneath.walked(), read.rules().symbols(),
                        read.rules().newtypes());
                list = answerWhoseEveryElementIsHeldBy(over);
            }
        }
        ExactRatio seed = sides().constant(walk.seed(), call.at());
        if (seed == null) {
            return null;
        }
        ValueName.Stdlib summing = InputNumber.SUM;
        LinearForm<Quantity> added = list == null ? null
                : addedOverTheElementsOfAnAnswer(walk, list, over, call.at(), summing);
        if (added == null) {
            // What the step adds of each element as a walk over the input's elements reads it:
            // a choice on the element, over what filters, takes and drops keep.
            ElementValue ofEach =
                    InputNumber.addedOfAnAnswersElement(walk, call.at(), read.rules());
            added = ofEach == null ? null : sumOfWhatIsComputed(summing, walk.container(),
                    call.at(), ofEach, walk.step().body().type());
        }
        return added == null ? null : LinearForm.<Quantity>constant(seed).plus(added).orNull();
    }

    /** What {@code walk}'s step adds beside what it carried, as a form of each element's own
     *  numbers, added up over the elements of {@code list} — or null where it is no such form. */
    private LinearForm<Quantity> addedOverTheElementsOfAnAnswer(SeededWalk walk,
                                                                DecisionSubject.AnAnswer list,
                                                                Denotation walked, InputReads at,
                                                                ValueName.Stdlib summing) {
        Quantity.HowManyCarried soFar = new Quantity.HowManyCarried(ACarriedValue.made());
        BindingId accumulator = walk.accumulator().binding();
        LinearForm<Quantity> stepped;
        try (Restore _ = carriedSoFar.binding(accumulator, LinearForm.atom(soFar))) {
            if (!(AffineForms.outcome(walk.step().body(), at, quantities())
                    instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(var form))) {
                return null;
            }
            stepped = form;
        }
        LinearForm<Quantity> each = addedBesideOnce(stepped, soFar);
        return each == null ? null
                : addedUpOverTheElementsOfAnAnswer(list, walked.value(), each, summing);
    }

    /**
     * The number a walk from a seed over a container of the input ends with, where its step adds
     * to what it carried what the element alone decides ({@link #accumulated}) — or null where it
     * is anything else.
     */
    private LinearForm<Quantity> addedUpByTheStep(Denotation call) {
        SeededWalk walk = SeededWalk.of(call.value(), blocksAt(call));
        return walk == null ? null : addedUpByTheStep(walk, call.at());
    }

    /** The same, of {@code walk} as it is handed, read where it stands at {@code at}. */
    private LinearForm<Quantity> addedUpByTheStep(SeededWalk walk, InputReads at) {
        return accumulated(walk, at, Accumulating.NUMBER)
                instanceof Sized.AsAForm(LinearForm<Quantity> all) ? all : null;
    }

    /** Whether what decides which arm of {@code fork} is taken reads {@code carried}, or
     *  {@code fork} is no {@code match} or {@code if}. */
    private static boolean decidedByWhatItCarried(Core fork, BindingId carried) {
        return switch (Core.withoutStanding(fork)) {
            case Core.If iff -> WhatABodyReads.binding(iff.cond(), carried);
            case Core.Match match -> WhatABodyReads.binding(match.scrutinee(), carried);
            default -> true;
        };
    }


    /**
     * A comparison as the cut the arithmetic of the input reads it to, or as one that cuts nothing —
     * or null where that arithmetic read it to neither.
     *
     * <p>Off the same reading a border on it is drawn from everywhere a comparison is, so what it
     * states here is what a border on it is drawn at.
     */
    private Derivation asACut(StatedComparison comparison,
                              AffineReading.OfAComparison arithmetic, boolean fixed) {
        return switch (arithmetic) {
            case AffineReading.OfAComparison.Cuts(var affine, var mirrored, var worked) -> {
                Rel states = affine.claim().statedRelation();
                LinearForm<NumericTerm> against;
                switch (affine.form().minus(LinearForm.constant(affine.cut()))) {
                    case ExactAnswer.Held<LinearForm<NumericTerm>>(var held) -> against = held;
                    case ExactAnswer.Unheld<LinearForm<NumericTerm>>(UnheldNumber why) -> {
                        yield new Derivation.Stopped(new WhyUnread.ANumberNotHeld(why), fixed);
                    }
                }
                Derivation cut = aRelation(Derivation.ComparisonReading.AS_A_CUT,
                        asQuantities(DecisionAtom.ofTheInput(against)), states,
                        mirrored ? Derivation.AComparisonRead.Facing.TURNED
                                : Derivation.AComparisonRead.Facing.AS_WRITTEN);
                tellWhatItWorksOut(cut, worked.toGetPast());
                yield cut;
            }
            case AffineReading.OfAComparison.CutsNothing constant ->
                    new Derivation.ACutThatCutsNothing(
                            constant.holds(comparison.claim().statedRelation()), constant.read());
            case AffineReading.OfAComparison.NotHeld _, AffineReading.OfAComparison.Stopped _ ->
                    null;
        };
    }

    /**
     * {@code reading} of the arms of a choice, with what decided them: {@code before}, what every
     * run works out before it takes an arm, or nothing where the choice is not read as a fork.
     * Every reader of the arms of a choice the comparison asked is read through says it, so that
     * none is read without ({@link #armsOf}, {@link #byItsCases}). A reading of what a condition
     * states of a choice's arms adds none: the layers are state a kept reading is keyed by
     * ({@link ReadingState#stack}), and one on every such reading keeps none from being taken
     * again.
     */
    private <T> T decidingTheArms(Optional<UndividedByARelation.Working> before,
                                  Supplier<T> reading) {
        try (Restore _ = decidingTheArms.pushing(before)) {
            return reading.get();
        }
    }

    /**
     * What every run works out before it takes the arm being read, the nearest choice first — or
     * nothing where the arm is no arm of a choice read as a fork, or any choice around it was read
     * otherwise: a run taking the arm is then decided by something not told, and what it gets past
     * is not.
     */
    private List<UndividedByARelation.Working> whatDecidedTheArm() {
        List<UndividedByARelation.Working> out = new ArrayList<>();
        for (Optional<UndividedByARelation.Working> each : decidingTheArms.newestFirst()) {
            if (each.isEmpty()) {
                return List.of();
            }
            out.add(each.get());
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * That the relation {@code cut} is read where a run has taken an arm of a choice, off a
     * comparison that works out {@code working} with the choice standing as that arm: its rows
     * get past that and what decided the arm. Kept for the relation, since the comparison as
     * written works out the operations of whichever arm is taken.
     */
    private void tellWhatItWorksOut(Derivation cut, UndividedByARelation.Working working) {
        List<UndividedByARelation.Working> decided = whatDecidedTheArm();
        if (decided.isEmpty() || restatingAQuotient.get()
                || !(Derivation.readOff(cut) instanceof Derivation.AComparisonRead)) {
            return;
        }
        // Kept by the relation as the reading will state it, of the values it was read through:
        // two comparisons of two elements at one position work out two things.
        if (!(new Conclusion(Optional.empty()).of(Derivation.ReadThrough.of(cut, freeInTheRoot))
                instanceof Proposition.Compared(Relation said, var _, var _, var _))) {
            return;
        }
        UndividedByARelation.Working told = working.notOnEveryRun();
        for (UndividedByARelation.Working earlier : decided) {
            told = told.after(earlier);
        }
        trial().tell(said, told);
    }

    /**
     * A comparison as a line on an order the arithmetic of the input stopped at, or null where it
     * did not stop or no line is drawn on what it stopped at.
     *
     * <p>Only where it stopped: a date against a written date and a case of an enumeration ordered
     * against the value are values it does not count, and the comparison states a line on their
     * order. A case held equal to the value or not places nothing on it, so no line comes here,
     * and is read as which case the value is ({@link #ofACaseCompared}). A comparison
     * the arithmetic read is that arithmetic's, which is the reading a border is drawn by.
     */
    private Derivation onAnOrder(StatedComparison comparison,
                                 AffineReading.OfAComparison arithmetic, InputReads reads) {
        if (!(arithmetic instanceof AffineReading.OfAComparison.Stopped)) {
            return null;
        }
        ComparedLine drawn = ComparedLine.asWritten(comparison, read, reads);
        if (drawn == null) {
            return null;
        }
        Rel states = drawn.claim().statedRelation();
        Rel proposition = states.orItsDenial();
        // The term against the place it is held at, so above the line is where the term is above
        // it: the left side where the term was written there, and the right where it was not.
        Derivation.AComparisonRead.Facing facing =
                ComparedNumber.writtenOnTheRight(comparison, read, reads)
                        .map(Derivation.AComparisonRead.Facing::of)
                        .orElse(Derivation.AComparisonRead.Facing.NOTHING_WRITTEN);
        return new Derivation.AComparisonRead(Derivation.ComparisonReading.ON_AN_ORDER,
                new Relation.Ordered(new DecisionAtom.OfTheInput(drawn.term()), drawn.value(),
                        proposition),
                states == proposition, facing);
    }

    /**
     * A comparison of the number an operation answering the order of its two arguments answered, as
     * the comparison of those two arguments it states — or null where neither side is such a number,
     * or the other side is no number the same on every run.
     *
     * <p>What it states of them is {@link TheSignOfAnOrder}'s answer, the one the check reads such a
     * comparison by; what is this reading's own is the environment ({@link #sides}). The arguments
     * are read where the operation was applied, which is not where the comparison stands when a
     * name was given the answer, and by the rules for a comparison, as any comparison is: over the
     * input, on an order, or over values the body bound.
     */
    private Derivation ofItsArguments(StatedComparison comparison, boolean fixed,
                                      InputReads reads) {
        return switch (TheSignOfAnOrder.read(comparison, reads, sides())) {
            case null -> null;
            // What the comparison means, so only where the order of the two is all it states: one
            // that only proves an order is a rule about the number, which is no order's to read.
            case TheSignOfAnOrder.Read.OfTheArguments<InputReads> ordered
                    when !ordered.isTheCondition() -> null;
            case TheSignOfAnOrder.Read.OfTheArguments<InputReads> ordered
                    when ordered.operation() instanceof ValueName.Stdlib operation -> {
                Once<AffineReading.OfAComparison> arithmetic =
                        arithmeticOf(ordered.arguments(), ordered.at(), read);
                Derivation arguments = firstThatReadsIt(
                        rulesFor(ordered.arguments(), null, fixed, ordered.at(), arithmetic));
                // Where answering the order ends no run, and nothing else the written comparison
                // works out does, the comparison of the arguments reads all it works out.
                if (arguments != null
                        && WhatARunMayEndFor.ofAnOperation(operation).endsNone()
                        && besideTheOperandsNothingEndsARun(comparison, reads,
                                List.of(ordered.arguments().left(), ordered.arguments().right()),
                                null)) {
                    trial().says(workingOf(triedAndConcluded.get(arguments), arithmetic, read));
                }
                yield new Derivation.AnOrderOfItsArguments(callOfAnOrder(operation, ordered),
                        ordered.sign(), arguments);
            }
            case TheSignOfAnOrder.Read.Settled<InputReads> settled
                    when settled.operation() instanceof ValueName.Stdlib ->
                    new Derivation.ASignItsBoundsSettle(settled.sign());
            // An order the library declares is of one of its own operations.
            case TheSignOfAnOrder.Read.OfTheArguments<InputReads> _,
                 TheSignOfAnOrder.Read.Settled<InputReads> _ -> null;
        };
    }

    /**
     * The call of {@code operation} an order of its arguments is read of, with where its greater
     * and its lesser argument stand: the two sides of what the comparison states of them.
     */
    private Derivation.TheCall callOfAnOrder(
            ValueName.Stdlib operation, TheSignOfAnOrder.Read.OfTheArguments<InputReads> ordered) {
        List<DeclaredArgument> arguments = TheSignOfAnOrder.orderedArguments(operation);
        List<Core> terms = List.of(ordered.arguments().left(), ordered.arguments().right());
        Map<DeclaredArgument, TermPath> standingAt = new HashMap<>();
        for (int i = 0; i < arguments.size(); i++) {
            if (ordered.at().pathOf(terms.get(i), read.rules().newtypes())
                    instanceof ValuesAt.At(TermPath at)) {
                standingAt.put(arguments.get(i), at);
            }
        }
        return new Derivation.TheCall(operation, standingAt);
    }

    /**
     * A comparison whose arithmetic stops at a value a reading can go into, read through it — or
     * null where its arithmetic stops at none, or goes through.
     *
     * <p>A value chosen by cases is read as the choice: in each case, the same comparison read again
     * with the choice standing for what that case answers. Wherever the choice stands in it — added
     * to a number, under a field taken off what each case builds, as the argument of an operation —
     * the comparison holds exactly where it holds of the answer of the case taken, which is
     * {@link #ofAChoice}'s rule for a choice standing anywhere and not only as a whole side. Each
     * reading is every rule for a comparison again, so a case comes out as a cut on the input where
     * its answer is one. A call of a behavior no row stands in is no value gone into: it is a value
     * a run works out ({@link #whatABehaviorAnswers}), and the arithmetic stops at it.
     *
     * <p>A value is gone into once: read again with it taken, the arithmetic goes through it, and
     * where it stops next is another such value or none at all.
     *
     * @param wayIn the value its arithmetic stops at that a reading can go into, where there is one
     *              ({@link #aWayIn})
     */
    private Derivation throughWhatItStopsAt(StatedComparison stated, Denotation at, boolean fixed,
                                            InputReads reads, Optional<Inside> wayIn) {
        return wayIn.map(inside -> onTheArmsOf(stated, () -> goingIn(inside, reads, at, fixed,
                taking -> comparison(stated, at, fixed, taking.apply(reads)))))
                .orElse(null);
    }

    /**
     * Where {@code side}, a choice, stands, with {@code arm}, one of the cases it chooses by, taken
     * for it — as a comparison read through the choice reads that case ({@link #goingIn}); null
     * where {@code side} is no choice of the language's arms.
     */
    private InputReads takenAs(Denotation side, Denotation arm) {
        Inside.AChoice chosen = aChoiceAt(side);
        return chosen == null ? null : side.at().taking(chosen.value(), arm,
                chosen.node().choice().arms().size());
    }

    /** {@code reading}, of the arms of choices {@code stated} is read through. */
    private <T> T onTheArmsOf(StatedComparison stated, Supplier<T> reading) {
        try (Restore _ = armsOfAComparison.pushing(stated)) {
            return reading.get();
        }
    }

    /**
     * {@code read}, what the comparison whose arms are being read was read as where a choice
     * stands as one of its arms ({@code there}), with what a run working the comparison out there
     * works out kept for each relation it was read as: the comparison the run makes on that arm,
     * which a run taking another does not ({@link StopEvidence.OnAnArm}). Read off the comparison
     * as written, with the choice standing as the arm, by the rule that read it — the one this
     * arm concluded, or the one it is read under. Worked out only when asked.
     *
     * <p>Whether what the comparison works out on the arm was kept so is told of {@code choice},
     * the choice the arm is one of ({@link Trial#saysOnItsArms}): kept where the reading holds a
     * relation or a comparison read as cutting nothing to keep it by, which is where a reader of
     * where a run stops finds it.
     */
    private Derivation readOnAnArm(Derivation read, InputReads there, Core choice) {
        return readOnAnArm(read, there, null, choice, null, null);
    }

    /**
     * The same, where the arm is the answer {@code answered} of a choice, {@code fork} read at
     * {@code forkAt}: what a run taking it works out evaluating that answer is worked out before
     * the comparison it is made of, and a reading that stops at the choice (as an argument of an
     * operation) does not tell it. It is asked of the runs that enter the arm
     * ({@link #onTheArmItAnswers}).
     */
    private Derivation readOnAnArm(Derivation read, InputReads there, Denotation answered,
                                   Core choice, Core fork, InputReads forkAt) {
        if (read == null || there == null || armsOfAComparison.isEmpty()) {
            trial().saysOnItsArms(choice, false);
            return read;
        }
        StatedComparison stated = armsOfAComparison.newest();
        Trial concluded = triedAndConcluded.get(read);
        Trial theRule = concluded != null ? concluded : trial();
        // What a row taking the arm gets past is what the rule says; where a run taking it stops
        // is what the reading says. A rule that read the comparison again leaves the stop of
        // each operation it restated to where the comparison asks it apart
        // ({@link ComparisonReadings.Reading#quotients}), which asks only what every run works
        // out, and nothing on an arm.
        OnThisArm arm = new OnThisArm(asReadOnAnArm(theRule, stated, there, this.read),
                whatTheAnswerWorksOut(theRule, answered, fork, forkAt, this.read),
                restatingAQuotient.get() ? List.of() : whatDecidedTheArm());
        List<ArmRead> keptBy = ArmRead.in(read);
        for (ArmRead each : keptBy) {
            trial().readOnAnArm(each, arm);
        }
        trial().saysOnItsArms(choice, !keptBy.isEmpty());
        if (answered != null) {
            trial().readOnAnArm(new ArmRead.OfTheAnswerOfAnArm(read), arm);
        }
        return read;
    }

    /** What {@code stated} works out read in {@code there}, where a choice stands as an arm of it:
     *  what {@code theRule} says a row gets past, and what the reading says a run stops at. */
    private static Once<AffineReading.WorkedOut> asReadOnAnArm(
            Trial theRule, StatedComparison stated, InputReads there, InputReading read) {
        return new Once<>(() -> {
            AffineReading.WorkedOut asItIsRead =
                    asRead(theRule, arithmeticOf(stated, there, read), read);
            return theRule.working() == null ? asItIsRead
                    : new AffineReading.WorkedOut(theRule.working(), asItIsRead.stops());
        });
    }

    /** What a run taking the arm of {@code fork} that answers {@code answered} works out evaluating
     *  that answer, where the arm answers one. */
    private static Once<StopEvidence> whatTheAnswerWorksOut(
            Trial theRule, Denotation answered, Core fork, InputReads forkAt, InputReading read) {
        return new Once<>(() -> answered == null
                ? StopEvidence.ofWhatIsToldOf(UndividedByARelation.Working.AS_THE_FORM)
                : AffineReading.stopsOfEvaluating(answered.value(), answered.at(), read,
                        answersOf(theRule, read),
                        onTheArmItAnswers(answered, fork, forkAt, read)));
    }

    /**
     * What a run works out, asked of the runs entering the arm of {@code fork}, read at
     * {@code forkAt}, that answers {@code answered}: the arm whose answer is written as that node,
     * and none where no arm is, or more than one is, which says nothing of which was entered.
     */
    private static WorkedOutToReachIt onTheArmItAnswers(Denotation answered, Core fork,
                                                        InputReads forkAt, InputReading read) {
        WorkedOutToReachIt reached = WorkedOutToReachIt.of(read);
        Choice choice = fork == null ? null : Choice.of(Core.withoutStanding(fork));
        if (choice == null) {
            return reached;
        }
        int part = -1;
        for (int each = 0; each < choice.arms().size(); each++) {
            if (choice.arms().get(each).answers() == answered.value()) {
                if (part >= 0) {
                    return reached;
                }
                part = each;
            }
        }
        return part < 0 ? reached : reached.onTheArm(fork, part, forkAt);
    }

    /** A value the arithmetic of a number stopped at, that a reading can go into. */
    private sealed interface Inside {

        /** The value itself, where it was found: everything else of this is of it, read there. */
        Denotation value();

        /**
         * A value chosen by cases: {@code node} is the choice itself, read {@code at}, and never a
         * name that stands for it, since only a value that is a choice makes one
         * ({@link Choice#node}).
         */
        record AChoice(Choice.Node node, InputReads at) implements Inside {

            @Override
            public Denotation value() {
                return new Denotation(node.value(), at);
            }
        }

        /**
         * {@code value}, a walk from {@code seed} over elements written out whose step is
         * {@code step}, an {@code if} that keeps what the walk carried on one side and answers a
         * value of the element on the other. {@code carried} is the step's name for what was
         * carried, and {@code applications} are the step's applications in the order the elements
         * are written.
         */
        record AFiniteSelection(Denotation value, Denotation seed, Core.If step, BindingId carried,
                                List<InputReads> applications) implements Inside {}

        /**
         * {@code value}, a name standing for one of the values a container was written with, where
         * it was found to, which is where no application hands it one: {@code values} are what it
         * can be handed.
         */
        record OneOfTheValues(Denotation value, List<Denotation> values) implements Inside {}

        /**
         * A call of an operation the library defines in {@code cases} that are no choice between
         * the values it was given — arithmetic over them, reached by how they stand against a
         * constant — read where the call stands, {@code at}.
         */
        record ACallDefinedByCases(Core call, ValueName.Stdlib operation,
                                   List<Choice.ADefinitionCase> cases, InputReads at)
                implements Inside {

            @Override
            public Denotation value() {
                return new Denotation(call, at);
            }
        }

        /**
         * A total, or a count, over a container the body wrote out, which is no one form of the
         * input's numbers: some of {@code occurrences} are there on some rows and not on others,
         * each kept by truths, or one composes into no form ({@link #totalByKeeping},
         * {@link #countByKeeping}). For a count, {@code call} is the container.
         */
        record ATotalByKeeping(Core call, InputReads at, List<ReadMeaning.Occurrence> occurrences,
                               boolean counted)
                implements Inside {

            @Override
            public Denotation value() {
                return new Denotation(call, at);
            }
        }
    }

    /**
     * {@code again} read through {@code inside}, handed what puts a reading there
     * ({@link InputReads#taking}): once for each arm of a choice, as the choice, each arm where a
     * run takes it.
     *
     * @param reads where the reading being split stands, which counts the readings it is one of
     * @param at    where what is read again is a part of a larger condition, or null
     * @param fixed whether its answer is the same on every run
     */
    private Derivation goingIn(Inside inside, InputReads reads, Denotation at, boolean fixed,
                               Function<UnaryOperator<InputReads>, Derivation> again) {
        return switch (inside) {
            // A choice whose condition stops at a value a reading goes into is read with that value
            // taken first: its condition then reads as the comparison it is on that way, which is
            // what the arms taken on the way can settle ({@link #armsLeftBy}). Read in the other
            // order, the condition is every case of the value it stops at, written out.
            case Inside.AChoice(Choice.Node node, InputReads where)
                    when Core.withoutStanding(node.value()) instanceof Core.If iff -> {
                Denotation choiceAt = new Denotation(node.value(), where);
                Inside first = whereTheConditionStops(iff, choiceAt.at());
                if (first != null) {
                    yield goingIn(first, reads, at, fixed, again);
                }
                Derivation condition = observe(iff.cond(), AnswerAspect.TRUTH, choiceAt.at());
                ArmsLeft left = armsLeftBy(condition);
                // Counted in all and not along the way: an arm no run takes is not read, and the
                // arms that are read are the work, wherever on the way they stand. Nor is the
                // reading one of more for being down an arm of it
                // ({@link CompositionBudget#READINGS_OF_ONE_CONDITION}).
                WhyUnread past = made(left.read());
                if (past != null) {
                    yield partOf(at, new Derivation.Stopped(past, fixed));
                }
                // Taken as the if itself and not as whatever stood for it here: a name for the
                // choice read again elsewhere on this reading is the same choice, taken.
                yield new Derivation.AComparisonOfAChoice(madeBy(iff, armsOf(
                        Optional.of(AffineReading.workingOfWhatDecides(iff, choiceAt.at(), read,
                                answersOf(trial(), read))),
                        iff, choiceAt.at(), condition, left,
                        arm -> readOnAnArm(again.apply(on -> on.taking(choiceAt, arm, 1)),
                                reads.taking(choiceAt, arm, 1), arm, choiceAt.value(), iff,
                                choiceAt.at()))));
            }
            case Inside.AChoice aChoice -> {
                Denotation chosen = aChoice.value();
                int arms = aChoice.node().choice().arms().size();
                WhyUnread past = splitInto(reads, arms, chosen);
                if (past != null) {
                    yield partOf(at, new Derivation.Stopped(past, fixed));
                }
                Core choice = chosen.value();
                yield new Derivation.AComparisonOfAChoice(byItsCases(aChoice, at,
                        Optional.of(AffineReading.workingOfWhatDecides(
                                Core.withoutStanding(chosen.value()), chosen.at(), read,
                                answersOf(trial(), read))),
                        arm -> readOnAnArm(again.apply(on -> on.taking(chosen, arm, arms)),
                                reads.taking(chosen, arm, arms), arm, choice, choice,
                                chosen.at())));
            }
            // The walk ends with the value of the last application whose condition holds, or with
            // the seed where none does. Read from the seed out: what the walk ends with after an
            // element is this step's answer for it where the condition selects it, and what it
            // ended with before the element where it does not, which is a reading made already.
            // Each candidate is the walk taken as one value, so no node stands for two of them.
            case Inside.AFiniteSelection(Denotation walk, Denotation seed, Core.If step,
                                         BindingId carried, List<InputReads> applications) -> {
                int candidates = applications.size() + 1;
                WhyUnread past = splitInto(reads, candidates, walk, seed);
                if (past != null) {
                    yield partOf(at, new Derivation.Stopped(past, fixed));
                }
                Derivation ending = again.apply(on -> on.taking(walk, seed, candidates));
                // Each application said to be the walk's, numbered as the elements are written:
                // the step is one construct on every one of them.
                ACallOfAnOperation applying = aCallMadeBy(walk.value());
                if (applying != null) {
                    applying = ClosureApplications.asWritten(applying, read.rules().symbols());
                }
                for (int ordinal = 0; ordinal < applications.size(); ordinal++) {
                    InputReads application = applications.get(ordinal);
                    Derivation before = ending;
                    Derivation condition = observe(step.cond(), AnswerAspect.TRUTH, application);
                    ArmsLeft left = armsLeftBy(condition);
                    Derivation chosen = madeBy(step, armsOf(Optional.empty(), step, application,
                            condition, left,
                            arm -> Core.withoutStanding(arm.value()) instanceof Core.Read name
                                    && name.binding().equals(carried) ? before
                                    : again.apply(on -> on.taking(walk, arm, candidates))));
                    ending = applying == null ? chosen
                            : new Derivation.AnApplication(applying, ordinal, chosen);
                }
                yield applications.isEmpty() ? ending : new Derivation.AComparisonOfAChoice(ending);
            }
            case Inside.OneOfTheValues(Denotation name, List<Denotation> values) -> {
                WhyUnread past = splitInto(reads, values.size(), values.toArray(Denotation[]::new));
                if (past != null) {
                    yield partOf(at, new Derivation.Stopped(past, fixed));
                }
                List<Derivation> each = new ArrayList<>();
                for (Denotation value : values) {
                    each.add(again.apply(on -> on.settling(name, value)));
                }
                yield new Derivation.OnEachValueWrittenOut(each);
            }
            // Once for each case, with the call standing for the arithmetic the case answers, where
            // the arguments stand as the case says and as none before it does — which is what the
            // library proved its body answers ({@link Choice#casesOf}).
            case Inside.ACallDefinedByCases(Core call, ValueName.Stdlib operation,
                                            List<Choice.ADefinitionCase> cases, InputReads where) -> {
                Denotation called = new Denotation(call, where);
                WhyUnread past = splitInto(reads, cases.size(), called);
                if (past != null) {
                    yield partOf(at, new Derivation.Stopped(past, fixed));
                }
                List<Derivation.MatchArms.Arm> each = new ArrayList<>();
                for (Choice.ADefinitionCase one : cases) {
                    each.add(new Derivation.MatchArms.Arm(reachedIn(one, where, at),
                            again.apply(on -> on.takingAForm(called, one.answers(),
                                    cases.size()))));
                }
                yield madeBy(call, new Derivation.AnOperationsCases(operation, each));
            }
            case Inside.ATotalByKeeping total -> keepingOf(total, reads, at, fixed, again);
        };
    }

    /**
     * The values a call was given standing as {@code one}, a case of the definition the library
     * writes its operation in, says they do for it to be reached — each relation read as the
     * comparison it is, where the call stands, as one the source wrote is.
     */
    private Derivation reachedIn(Choice.ADefinitionCase one, InputReads where, Denotation at) {
        List<Derivation> each = new ArrayList<>();
        for (Choice.FormsStand stands : one.given()) {
            each.add(comparedCase(new ASide.AForm(stands.left(), where),
                    new ASide.AForm(stands.right(), where), stands.rel(), at));
        }
        return allOf(each, one);
    }

    /**
     * The relations a case of a library definition is reached under, all of them holding.
     *
     * @param theCase the case, which a library writing none is said of
     */
    private static Derivation allOf(List<Derivation> relations, Object theCase) {
        Derivation reached = null;
        for (Derivation relation : relations) {
            reached = reached == null ? relation
                    : new Derivation.Joined(ConditionJoin.BOTH, reached, relation);
        }
        if (reached == null) {
            // A case reached whatever the arguments are is no case of a choice, and the cases after
            // it would never be reached; the library writes none.
            throw new IllegalStateException("a case of a library operation is reached by no"
                    + " standing of its arguments: " + theCase);
        }
        return reached;
    }

    /**
     * The first value the arithmetic of one of {@code numbers} stops at that a reading can go into
     * and has not gone into yet — or null where it stops at none.
     */
    private Inside aWayIn(List<Denotation> numbers) {
        return aStopIn(numbers).wayIn();
    }

    /**
     * What the arithmetic of a comparison's numbers came to, as a way into the comparison is looked
     * for.
     *
     * @param wayIn     the first value it stopped at that a reading can go into and has not gone
     *                  into yet, or null
     * @param composed  the form of each number whose arithmetic composed, in the order of the
     *                  numbers: one for each of them where every one did
     * @param notLinear the atoms each of which, were it a constant, would make a product or a
     *                  quotient it stopped at a form ({@link AffineForms.Halt.NotLinear#over}),
     *                  each of them a number of its own wherever it was read
     */
    private record NumbersRead(Inside wayIn, List<LinearForm<Quantity>> composed,
                               Set<Quantity> notLinear) {}

    /**
     * A number of a comparison with its weight there: the comparison is the sum of its numbers so
     * weighed, stated against nought.
     */
    private record Weighed(Denotation number, ExactRatio by) {}

    /**
     * The same, of a comparison of {@code numbers} and {@code rest}, the numbers it weighs that are
     * no values — and failing a value to go into, a count of the elements a filter keeps where it
     * stands in the way of reading the comparison. Such a count is one number for each way the
     * elements are kept ({@link #keepingOf}), as a value chosen by cases is one for each case; but
     * it composes as one number ({@link Quantity.HowManyHold}), so the arithmetic does not stop at
     * it as it stops at a choice. Only a count weighed alone has a reader
     * ({@link WhichOfThemHold}): one weighed beside another number, or one inside a product or a
     * quotient no linear form was made of, is read in its ways, where it is a constant.
     *
     * <p>Which counts are weighed is asked of the comparison with every number put together, so
     * that a count written on both sides and cancelled is read as the nought it comes to.
     *
     * @param restMayCount whether {@code rest} asks how many a container holds whose elements
     *                     truths keep, which is the one way a count of kept elements comes of it.
     *                     The rest is put together only where some count was met or can be:
     *                     elsewhere there is nothing to read in its ways, and the reading that is
     *                     taken puts it together anyway
     */
    private Inside aWayIn(List<Weighed> numbers, Supplier<Sized> rest,
                          BooleanSupplier restMayCount) {
        try (Restore _ = countsMet.set(new Ledger.Grouped<>())) {
            NumbersRead read = aStopIn(numbers.stream().map(Weighed::number).toList());
            if (read.wayIn() != null) {
                return read.wayIn();
            }
            if (!read.notLinear().isEmpty()) {
                return aCountToKeep(read.notLinear()::contains);
            }
            if (read.composed().size() < numbers.size()) {
                return null;
            }
            if (countsMet.contents().isEmpty() && !restMayCount.getAsBoolean()) {
                return null;
            }
            if (!(rest.get() instanceof Sized.AsAForm(LinearForm<Quantity> others))
                    || countsMet.contents().isEmpty()) {
                return null;
            }
            List<LinearForm<Quantity>> weighed = new ArrayList<>(List.of(others));
            for (int i = 0; i < numbers.size(); i++) {
                LinearForm<Quantity> one =
                        read.composed().get(i).times(numbers.get(i).by()).orNull();
                if (one == null) {
                    return null;
                }
                weighed.add(one);
            }
            LinearForm<Quantity> relation = LinearForm.sum(weighed).orNull();
            return relation == null || relation.coefs().size() < 2 ? null
                    : aCountToKeep(relation.coefs()::containsKey);
        }
    }

    /**
     * The first container, of those a count {@code standsInTheWay} names was met as how many it
     * holds ({@link #countsMet}), whose elements truths keep — read in each way they are kept, or
     * null where there is none.
     *
     * <p>Named by the count and not by where it was written: a count is the same number wherever
     * it was read, and a container read through a call or a closure's body is not written where
     * the comparison is.
     */
    private Inside.ATotalByKeeping aCountToKeep(Predicate<Quantity.HowManyHold> standsInTheWay) {
        Ledger.Grouped<Quantity.HowManyHold, Denotation> counted = countsMet.contents();
        for (Quantity.HowManyHold count : counted.keys()) {
            if (!standsInTheWay.test(count)) {
                continue;
            }
            for (Denotation container : counted.under(count)) {
                Inside.ATotalByKeeping kept = keptByTruths(container);
                if (kept != null) {
                    return kept;
                }
            }
        }
        return null;
    }

    /** What a comparison weighs besides its values, where it weighs them alone. */
    private static Sized nothingElse() {
        return new Sized.AsAForm(LinearForm.constant(ExactRatio.ZERO));
    }

    /** What the arithmetic of {@code numbers} came to, read one after another. */
    private NumbersRead aStopIn(List<Denotation> numbers) {
        List<LinearForm<Quantity>> composed = new ArrayList<>();
        Set<Quantity> notLinear = new LinkedHashSet<>();
        for (Denotation number : numbers) {
            AffineForms.Outcome<Quantity, InputReads> outcome =
                    AffineForms.outcome(number.value(), number.at(), quantities());
            if (outcome instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                    LinearForm<Quantity> form)) {
                composed.add(form);
                // A name for a piece of a string that a name standing for one of several values is
                // handed to is read on each of them, which is where the string is a position.
                Inside throughThePiece = soleQuantity(form) instanceof Quantity.OfABinding
                        ? aWayIntoTheStringOfAPiece(number) : null;
                if (throughThePiece != null && !(throughThePiece instanceof Inside.OneOfTheValues(
                        Denotation name, var _) && number.at().isOnOneOf(name))) {
                    return new NumbersRead(throughThePiece, composed, notLinear);
                }
            }
            if (outcome instanceof AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped) {
                if (stopped.firstStop().why() instanceof AffineForms.Halt.NotLinear<Quantity,
                        InputReads>(var _, Set<Quantity> over)) {
                    notLinear.addAll(over);
                }
                Inside found = aWayInAt(stopped);
                boolean goneInto = switch (found) {
                    case null -> true;
                    case Inside.AChoice _, Inside.AFiniteSelection _,
                         Inside.ACallDefinedByCases _ -> number.at().takes(found.value());
                    case Inside.ATotalByKeeping(Core call, InputReads where, var _, var _) ->
                            aggregateInACase(call, where) != null;
                    // A name an application handed a value is that one value, and stops nothing.
                    // Met again as several, it was reached through a value handed another name and
                    // read where that value was written, which no application handed it: handed
                    // here once more, it would be met there again without end.
                    case Inside.OneOfTheValues(Denotation name, var _) ->
                            number.at().isOnOneOf(name);
                };
                if (!goneInto) {
                    return new NumbersRead(found, composed, notLinear);
                }
            }
        }
        return new NumbersRead(null, composed, notLinear);
    }

    /**
     * The value a reading can go into in the string {@code number}, a piece of a string, is a
     * piece of, where that string is no position of the input as it stands — or null where
     * {@code number} is no piece of one, or its string is a position.
     */
    private Inside aWayIntoTheStringOfAPiece(Denotation number) {
        Denotation unwrapped = withoutTheNewtypesItWears(number);
        Pieces piece = pieceThatIs(unwrapped.value(), unwrapped.at(), this::piecesInAWindow);
        if (piece == null) {
            return null;
        }
        Core string = piece.split().args().get(piece.parted().string().position());
        return valueOfTheInput(string, piece.at()) != null ? null
                : aWayIntoAPart(new Denotation(string, piece.at()), new Gone());
    }

    /**
     * The value the arithmetic stopped at, where a reading can go into it — through an argument of
     * a call it reads the form of, under the accesses taken off it, and as what an operation it has
     * no form for was handed — or null where what it stopped at is no such value.
     */
    private Inside aWayInAt(AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped) {
        // A stop inside the arguments of a call is the way in of the innermost stop, so what is
        // asked, and what the answer is kept by, is that one: the node it stopped at and the
        // reading it stopped at. Only a stop for want of a rule, or for values that disagree, has
        // a way in, and nothing else of the stop says.
        AffineForms.Outcome.StoppedAt<Quantity, InputReads> innermost = stopped.firstStop();
        if (!(innermost.why() instanceof AffineForms.Halt.NoRule<Quantity, InputReads>
                || innermost.why() instanceof AffineForms.Halt.ValuesDisagree<Quantity,
                        InputReads>)) {
            return null;
        }
        // Asked at every name a stop was read inside of, and each asking searches the value down
        // to the way in: a stop is one node read at one reading, and is searched once.
        Denotation where = new Denotation(innermost.node(), innermost.at());
        return sharedWaysIn.shared(where.value(), where.at(), null,
                () -> spendingNothing(() -> Optional.ofNullable(
                        aWayIntoAfresh(underItsAccesses(where), new Gone()))),
                Spendless::spentNothing).value().orElse(null);
    }

    /**
     * What a reading that is shared came to, and whether it spent none of the readings the
     * figures allow ({@link #readingsLeft}).
     *
     * <p>A reading taken again charges nothing, so one that was charged is not one to take again:
     * the figure would be spent once by the reading and not at all by the ones that took it. Nor is
     * a search that answered from more than the part it was asked of ({@link #goneIntoAlone}).
     */
    private record Spendless<R>(R value, boolean spentNothing) {}

    private <R> Spendless<R> spendingNothing(Supplier<R> reading) {
        long before = readingsLeft;
        R value = reading.get();
        return new Spendless<>(value, readingsLeft == before);
    }

    /**
     * The first value a reading can go into at {@code value} or inside it — what it is chosen by
     * cases, a name standing for one of several values written out, or, failing those, one of them
     * inside what an operation was handed or an operator works out — or null where there is none.
     *
     * <p>Wherever inside: a size of a container one of whose parts is chosen by cases is the size
     * of what the case taken answers, however deep the choice stands, and the reading reads it on
     * each.
     *
     * <p>Worked out here and nowhere but by the two that keep what it comes to
     * ({@link #aWayInAt}, {@link #aWayIntoAPart}): a part of a value gone into from anywhere else is
     * gone into again for everything above it.
     *
     * <p>{@code gone} holds what the search has gone into. The way in is the first found, so a
     * search that reaches a value again has been in it and found none: a value several names stand
     * for, or one that several of the operands of an operator are made of, is gone into once and not
     * once for every way down to it.
     */
    private Inside aWayIntoAfresh(Denotation value, Gone gone) {
        Inside.AChoice chosen = aChoiceAt(value);
        if (chosen != null) {
            return chosen;
        }
        Inside.AFiniteSelection selected = intoAFiniteSelection(value);
        if (selected != null) {
            return selected;
        }
        Denotation stands = value.at().standing(value.value(), read.rules().symbols(),
                read.rules().newtypes());
        Core e = Core.withoutStanding(stands.value());
        if (!gone.firstGoingInto(stands.value(), stands.at())) {
            return null;
        }
        // A move by months, or a number of a date, that this reading takes as the arithmetic of a
        // case has been gone into: what is left to go into is what that arithmetic is made of,
        // which the reading of it reaches.
        if (stands.at().takenAsAForm(e) != null && isAMoveOrANumberOfADate(e, stands.at())) {
            return null;
        }
        // Every value it may be handed on some row: what is read on each is a statement of an
        // application it may be handed ({@link Proposition.OnAnApplication}), and one dropped on
        // every row is handed on none. Where none is left there is no value to go into.
        if (e instanceof Core.Read name
                && stands.at().meaningOf(name, read.rules().symbols(), read.rules().newtypes())
                        instanceof ReadMeaning.OneOf one) {
            List<Denotation> values = one.valuesWhere(KeptTruths.readIn(read));
            return values.isEmpty() ? null
                    : new Inside.OneOfTheValues(new Denotation(name, stands.at()), values);
        }
        // A closure's body is read where it is applied, and is no part of this value.
        if (e instanceof Core.Block) {
            return null;
        }
        // A date moved by months, and the day, the month or the year of one, is read in the cases
        // of the move before what it is made of is: what it is made of is stated by the cases.
        Inside.ACallDefinedByCases ofAMove = aMoveOrANumberOfOneInCases(e, stands.at());
        if (ofAMove != null) {
            return ofAMove;
        }
        Inside[] found = {null};
        Core.forEachChild(e, child -> {
            if (found[0] == null) {
                found[0] = aWayIntoAPart(new Denotation(child, stands.at()), gone);
            }
        });
        // A call defined by cases is gone into once what it was handed reads as one number on
        // each reading, since its cases are relations over those numbers.
        if (found[0] != null) {
            return found[0];
        }
        Inside.ACallDefinedByCases byCases = definedByCases(e, stands.at());
        if (byCases != null) {
            return byCases;
        }
        Inside.ATotalByKeeping total = totalByKeeping(e, stands.at());
        return total != null ? total : countByKeeping(e, stands.at());
    }

    /** What tells the search of a part of a value from the search of a stop ({@link #aWayInAt}),
     *  which goes into the value under its accesses. */
    private static final Object A_PART_OF_A_VALUE = new Object();

    /**
     * The way into {@code part}, a part of a value being gone into, kept as the way into a stop is.
     *
     * <p>The same question of one node read at one reading, asked by whoever has it among its parts:
     * a stop that reads a name asks it of the value the name stands for, which is the stop another
     * name was read inside of, so a chain of names that each stand for a call of the one before is
     * gone into once and not once for every name above it.
     */
    private Inside aWayIntoAPart(Denotation part, Gone gone) {
        return sharedWaysIn.shared(part.value(), part.at(), A_PART_OF_A_VALUE,
                () -> goneIntoAlone(part, gone), Spendless::spentNothing).value().orElse(null);
    }

    /**
     * {@code part} gone into in the search {@code gone} holds, kept only where what came of it is of
     * the part and the reading alone: a search that turned back at something it met before the part
     * began had its answer from the search it is part of, and the part gone into on its own, with
     * nothing met, could answer otherwise.
     */
    private Spendless<Optional<Inside>> goneIntoAlone(Denotation part, Gone gone) {
        int from = gone.met;
        int outer = gone.oldestTurnedBackAt;
        gone.oldestTurnedBackAt = Integer.MAX_VALUE;
        Spendless<Optional<Inside>> spent = spendingNothing(
                () -> Optional.ofNullable(aWayIntoAfresh(part, gone)));
        boolean ofThePartAlone = gone.oldestTurnedBackAt >= from;
        gone.oldestTurnedBackAt = Math.min(outer, gone.oldestTurnedBackAt);
        return new Spendless<>(spent.value(), spent.spentNothing() && ofThePartAlone);
    }

    /**
     * What a search for a way in has gone into: each value at the reading it stood at, numbered in
     * the order they were met. The reading by what it is, since one value come to along two ways is
     * read in two made apart.
     *
     * <p>What it keeps a search from is going into what it has been in: a value reached by several
     * ways is gone into once and not once for each, and a search never comes back to what it is part
     * way into. The numbers say how old what a search turned back at was, which is what tells a part
     * answered from the search it was asked in from one answered on its own
     * ({@link #goneIntoAlone}).
     */
    static final class Gone {

        private final Map<Core, Map<InputReads, Integer>> values = new IdentityHashMap<>();
        /** How many values have been met, which is the number the next one gets. */
        int met;
        /** The oldest of what the search has turned back at since this was last set. */
        int oldestTurnedBackAt = Integer.MAX_VALUE;

        /** Whether {@code node}, read at {@code at}, has not been gone into: it is marked as it is
         *  asked. */
        boolean firstGoingInto(Core node, InputReads at) {
            Integer before = values.computeIfAbsent(node, _ -> new HashMap<>()).putIfAbsent(at, met);
            if (before != null) {
                oldestTurnedBackAt = Math.min(oldestTurnedBackAt, before);
                return false;
            }
            met++;
            return true;
        }
    }

    /**
     * {@code e}, where it is a call of an operation the library defines in cases that are no choice
     * between the values it was given ({@link Inside.ACallDefinedByCases}), or null.
     *
     * <p>Not one whose cases are such a choice: those are read as the choice it is
     * ({@link #aChoiceAt}), and read here as well they would be read twice.
     */
    private Inside.ACallDefinedByCases definedByCases(Core e, InputReads at) {
        if (!(Core.withoutStanding(e) instanceof Core.PreservedCall call)
                || Choice.of(call) != null
                || !(AnOperationApplied.of(call) instanceof AnOperationApplied applied
                        && applied.operation() instanceof ValueName.Stdlib operation)) {
            return null;
        }
        List<Choice.ADefinitionCase> cases = Choice.casesOf(call);
        return cases.isEmpty() ? null
                : new Inside.ACallDefinedByCases(call, operation, cases, at);
    }

    /**
     * {@code e}, where it is a date moved by months written out, or the day, the month or the year
     * of one, as a call defined in the cases the calendar tells apart ({@link MonthMovesInCases})
     * — or null where it is neither.
     */
    private Inside.ACallDefinedByCases aMoveOrANumberOfOneInCases(Core e, InputReads at) {
        return isAMoveOrANumberOfADate(e, at) ? inCases(e, at) : null;
    }

    /** Whether {@code e} is a date moved by months written out, or a day, a month or a year. */
    private boolean isAMoveOrANumberOfADate(Core e, InputReads at) {
        if (!(Core.withoutStanding(e) instanceof Core.PreservedCall call)) {
            return false;
        }
        if (DateMonthMoves.stepOf(call, each -> at.folded(each, read.rules().symbols(),
                read.rules().newtypes())) != null) {
            return true;
        }
        return call.args().size() == 1
                && call.operation() instanceof ValueName.Stdlib operation
                && DefaultBoundOperationFacts.get().takenAs(operation)
                        instanceof TakenAs.PartOfDate;
    }

    private Inside.ACallDefinedByCases inCases(Core e, InputReads at) {
        MonthMovesInCases.Read cases = MonthMovesInCases.of(e, at, read.rules().symbols(),
                read.rules().newtypes(), move -> theMonthStartOf(move.date(), at,
                        move.law().day().operation(), 0));
        return cases == null ? null
                : new Inside.ACallDefinedByCases(cases.call(), cases.move(), cases.cases(), at);
    }

    /** How many steps from a date to the date whose month it is the first of are followed. */
    private static final int MOST_STEPS_TO_A_MONTH = 8;

    /**
     * The date whose month {@code date} is the first of, and how many months on from the first of
     * that month it is — or null where {@code date} is not the first of a month, or the moves
     * are not a chain read in cases ({@link souther.compiler.numeric.MonthMoveCases#chained}).
     *
     * <p>The first of a month is a date moved by one less than its own day of the month, and a
     * date the first of a month is moved by months is the first of the month it lands in
     * ({@link MonthMovesInCases.MonthStart}). So the first of a month of a date moved by months
     * is the first of the month of what it moves, moved by the same months.
     */
    private MonthMovesInCases.MonthStart theMonthStartOf(Core date, InputReads at,
                                                         ValueName dayOfTheMonth, int steps) {
        if (steps > MOST_STEPS_TO_A_MONTH) {
            return null;
        }
        Denotation stands = at.standing(date, read.rules().symbols(), read.rules().newtypes());
        Denotation whose = theDateWhoseMonthItStarts(stands, dayOfTheMonth);
        if (whose != null) {
            return theMonthOf(whose, dayOfTheMonth, steps + 1);
        }
        DateMonthMoves.Step moved = DateMonthMoves.stepOf(stands.value(),
                each -> stands.at().folded(each, read.rules().symbols(),
                        read.rules().newtypes()));
        MonthMovesInCases.MonthStart inner = moved == null ? null
                : theMonthStartOf(moved.date(), stands.at(), dayOfTheMonth, steps + 1);
        return inner == null ? null : inner.movedBy(moved.months());
    }

    /**
     * The date whose month the first of the month of {@code date} is the first of, and how many
     * months on it is: {@code date} itself where it is a date no more is known of, and what it
     * moves or is the first of the month of otherwise — or null where the moves are not a chain
     * read in cases.
     */
    private MonthMovesInCases.MonthStart theMonthOf(Denotation date, ValueName dayOfTheMonth,
                                                    int steps) {
        Denotation stands = date.at().standing(date.value(), read.rules().symbols(),
                read.rules().newtypes());
        Denotation whose = steps > MOST_STEPS_TO_A_MONTH ? null
                : theDateWhoseMonthItStarts(stands, dayOfTheMonth);
        if (whose != null) {
            return theMonthOf(whose, dayOfTheMonth, steps + 1);
        }
        DateMonthMoves.Step moved = steps > MOST_STEPS_TO_A_MONTH ? null
                : DateMonthMoves.stepOf(stands.value(), each -> stands.at().folded(each,
                        read.rules().symbols(), read.rules().newtypes()));
        if (moved == null) {
            return new MonthMovesInCases.MonthStart(writtenOutside(date).value(), 0);
        }
        MonthMovesInCases.MonthStart inner = theMonthOf(
                writtenOutside(new Denotation(moved.date(), stands.at())), dayOfTheMonth,
                steps + 1);
        return inner == null ? null : inner.movedBy(moved.months());
    }

    /**
     * The date {@code stands}, a date moved by a count of days, is the first of the month of — or
     * null where it is not the first of any month.
     *
     * <p>A date moved by a count of days that is one less than the day of the month of the date it
     * moves is the first of that date's month, however the call is written: read as the
     * arithmetic reads a count, the count is one and the day of the month of that date taken
     * away. A date the month starts on is in that date's month and year, and has no day of its own
     * to state.
     */
    private Denotation theDateWhoseMonthItStarts(Denotation stands, ValueName dayOfTheMonth) {
        DateShifts.Moved shifted = DateShifts.movedBy(stands.value());
        if (shifted == null || shifted.weight().compareTo(ExactRatio.ONE) != 0) {
            return null;
        }
        Denotation datum = writtenOutside(new Denotation(shifted.date(), stands.at()));
        LinearForm<AffineForms.ACall<InputReads>> count = sides().overTheCalls(shifted.count(),
                stands.at(), call -> AnOperationApplied.of(call) instanceof AnOperationApplied
                        applied && applied.operation().equals(dayOfTheMonth)
                        && applied.args().size() == 1);
        if (count == null || count.coefs().size() != 1
                || count.constant().compareTo(ExactRatio.ONE) != 0) {
            return null;
        }
        Map.Entry<AffineForms.ACall<InputReads>, ExactRatio> day =
                count.coefs().entrySet().iterator().next();
        return day.getValue().compareTo(ExactRatio.ONE.negated()) == 0
                && AnOperationApplied.of(day.getKey().call()) instanceof AnOperationApplied taken
                && isTheSameDate(taken.args().getFirst(), day.getKey().at(), datum.value(),
                        datum.at()) ? datum : null;
    }

    /**
     * {@code date} as it is written outside what a helper was expanded into: a name a helper's
     * parameter was given is the value it was given, which is written where the helper was called
     * and is read the same wherever the call is.
     */
    private Denotation writtenOutside(Denotation date) {
        Denotation datum = date;
        Set<NameMet> met = new HashSet<>();
        while (Core.withoutStanding(datum.value()) instanceof Core.Read name
                && met.add(datum.at().met(name.binding()))
                && datum.at().givenTo(name) instanceof Denotation given) {
            datum = given;
        }
        return datum;
    }

    /** Whether {@code one}, read at {@code atOne}, and {@code other}, read at {@code atOther},
     *  are one date: a name for the same binding, or what stands at one place. */
    private boolean isTheSameDate(Core one, InputReads atOne, Core other, InputReads atOther) {
        Denotation first = atOne.standing(one, read.rules().symbols(), read.rules().newtypes());
        Denotation second = atOther.standing(other, read.rules().symbols(),
                read.rules().newtypes());
        Core a = Core.withoutStanding(first.value());
        Core b = Core.withoutStanding(second.value());
        if (first.at().isTheValue(a, second)) {
            return true;
        }
        return first.at().pathOf(a, read.rules().newtypes())
                instanceof ValuesAt.At(TermPath placeA)
                && second.at().pathOf(b, read.rules().newtypes())
                        instanceof ValuesAt.At(TermPath placeB)
                && placeA.equals(placeB);
    }

    /**
     * {@code value}, where it is a walk from a seed over a container the body wrote out, whose step
     * is an {@code if} keeping what it carried on one side and answering a value of the element on
     * the other — or null where it is anything else.
     *
     * <p>Such a walk ends with the answer of the last application whose condition holds, and with
     * the seed where none does, whatever the earlier applications answered; over no element it
     * ends with the seed. That holds only where nothing the walk works out can stop a run: no
     * application, which is what {@link WhatARunMayEndFor} answers of the condition and of the
     * value it selects, and neither the seed nor the container ({@link #endsNoRun}); and where
     * neither the condition nor the value it selects reads what the walk carried. Whether the accumulator is a number is no part of it: a
     * walk the arithmetic reads is not offered here, because this is asked only where the
     * arithmetic stopped.
     */
    private Inside.AFiniteSelection intoAFiniteSelection(Denotation value) {
        // Asked of every value a reading goes into, so the ones a walk cannot be are turned away
        // before they are stood.
        Core written = Core.withoutStanding(value.value());
        if (!(written instanceof Core.PreservedCall) && !(written instanceof Core.Read)) {
            return null;
        }
        Denotation call = value.at().standing(value.value(), read.rules().symbols(),
                read.rules().newtypes());
        SeededWalk walk = SeededWalk.of(call.value(), blocksAt(call));
        if (walk == null || !walk.inTheContainersOrder()
                || !(Core.withoutStanding(walk.step().body()) instanceof Core.If step)) {
            return null;
        }
        BindingId carried = walk.accumulator().binding();
        boolean keptThen = keeps(step.then(), carried);
        boolean keptElse = keeps(step.els(), carried);
        Core selected = keptThen ? step.els() : step.then();
        BehaviorAnswers answers = read.rules().declarations().answers();
        if (keptThen == keptElse || !ARowsRun.getsPastBeneath(step.cond(), answers)
                || !ARowsRun.getsPastBeneath(selected, answers)
                || WhatABodyReads.binding(step.cond(), carried)
                || WhatABodyReads.binding(selected, carried)) {
            return null;
        }
        Denotation container = call.at().standing(walk.container(), read.rules().symbols(),
                read.rules().newtypes());
        // The seed and the container are worked out before any application, and a candidate takes
        // the whole walk as a value: a run one of them ends is a run with no answer to compare.
        if (!endsNoRunOnTheWayTo(value, call.value())
                || !endsNoRun(new Denotation(walk.seed(), call.at()))
                || !endsNoRun(new Denotation(walk.container(), call.at()))
                || !(WrittenOutElements.of(container, read.rules().symbols(),
                        read.rules().newtypes()) instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        List<ReadMeaning.Occurrence> occurrences = each.occurrencesWhere(KeptTruths.readIn(read));
        if (occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty())) {
            return null;
        }
        List<InputReads> applications = new ArrayList<>();
        for (ReadMeaning.Occurrence occurrence : occurrences) {
            applications.add(call.at().handing(walk.element().binding(), occurrence.value(),
                    read.rules().newtypes()));
        }
        return new Inside.AFiniteSelection(call,
                new Denotation(walk.seed(), call.at()), step, carried, applications);
    }

    /**
     * Whether working out {@code value} is known to end no run that reaches it.
     *
     * <p>Being the same value on every run is another fact: a negation of the least {@code Int} is
     * written out all the way down and ends the run. What ends a run is {@link WhatARunMayEndFor}'s
     * to say, except for a construction, which it leaves unknown because the invariant that may end
     * it is the declaration's ({@link #endsNoRun(Denotation)}).
     */
    private boolean endsNoRun(Denotation value) {
        return WorkedOutToReachIt.asking(read).endsNoRun(value);
    }

    /**
     * Whether what is run to reach {@code walk} from {@code value}, a name or a {@code let}
     * around it, ends no run: the initializer of each {@code let} on the way, and nothing but a
     * name bound to one value or a {@code let} stands between them. Where something else does, the
     * way is not one this knows the runs of.
     */
    private boolean endsNoRunOnTheWayTo(Denotation value, Core walk) {
        Core written = Core.withoutStanding(value.value());
        if (written == Core.withoutStanding(walk)) {
            return true;
        }
        return switch (written) {
            case Core.LetIn let -> endsNoRun(new Denotation(let.value(), value.at()))
                    && endsNoRunOnTheWayTo(new Denotation(let.body(),
                            value.at().and(let.binder(), let.value())), walk);
            case Core.Read name -> value.at().boundTo(name, read.rules().symbols(),
                    read.rules().newtypes()) instanceof List<Denotation> bound
                    && bound.size() == 1 && endsNoRunOnTheWayTo(bound.getFirst(), walk);
            case Core.Widen widen -> endsNoRunOnTheWayTo(
                    new Denotation(widen.value(), value.at()), walk);
            default -> false;
        };
    }


    /** Whether {@code arm} is the name of what a walk carried. */
    private static boolean keeps(Core arm, BindingId carried) {
        return Core.withoutStanding(arm) instanceof Core.Read name
                && name.binding().equals(carried);
    }

    /**
     * How what a walk from a seed ends with coming out on {@code aspect} was read, by induction
     * over the elements it walks ({@link Derivation.AcrossAWalk}) — or null where {@code e} is no
     * such walk, the elements it walks stand at no subject, or its step does not keep what it
     * carried on that side.
     *
     * <p>The step is read once, with what it was carried standing as itself, and concluded with
     * that supposed to have come out each way. Where every part of both was read and one of them
     * comes out as what was carried whatever those parts are, the step keeps that side, and the
     * other is what an element has to meet. Read once, a walk inside the step is read once for it
     * however deep the walks go.
     */
    private Derivation acrossAWalk(Core e, AnswerAspect aspect, InputReads reads) {
        SeededWalk walk = SeededWalk.of(e, blocksAt(new Denotation(e, reads)));
        DecisionSubject container =
                walk == null ? null : walkedContainer(walk.container(), reads);
        if (container == null || quantifying.contains(container)) {
            return null;
        }
        ACarriedValue value = ACarriedValue.made();
        Derivation step;
        try (Restore _ = quantifying.adding(container); Restore _ = inTheScopeOf(e, reads)) {
            step = stepCarrying(walk, aspect, value, reads);
        }
        return closed(observe(walk.seed(), aspect, reads), container, walk.container(), step,
                value, e, reads);
    }

    /**
     * How what a recursion over a list ({@link RecursionOverAList}) answers coming out on
     * {@code aspect} was read, by induction over the elements it walks, as a walk's end is
     * ({@link #acrossAWalk}) — or null where {@code e} calls no such recursion, the list it is
     * handed stands at no position, or its step does not keep what the rest answered on that side.
     *
     * <p>The step is the arm taken where the list holds something, read with its head standing for
     * an element of the list and its calls of itself standing for what the rest answered; the end is
     * the arm taken where it holds nothing, which is read only where it comes out the same whatever
     * the row is — read on the list as handed, it would be read of a list that holds something.
     */
    private Derivation acrossARecursion(Core e, AnswerAspect aspect, InputReads reads) {
        if (!(AnOperationApplied.of(e) instanceof AnOperationApplied(
                ValueName.Helper helper, List<Core> args)) || recursing.contains(helper)) {
            return null;
        }
        try (Restore _ = recursing.adding(helper)) {
            return ofARecursion(helper, args, aspect, e, reads);
        }
    }

    private Derivation ofARecursion(ValueName.Helper helper, List<Core> args, AnswerAspect aspect,
                                    Core e, InputReads reads) {
        ARecursion recursion =
                read.rules().declarations().answers().recursionOf(helper).orElse(null);
        if (recursion == null) {
            return null;
        }
        CalledBody body = recursion.body();
        RecursionOverAList walk = recursion.walk().orElse(null);
        if (walk == null) {
            return recursion.search().map(search -> acrossATree(helper, body, search, args,
                    aspect, e, reads)).orElse(null);
        }
        Core walked = args.get(walk.walked());
        TermPath list = reads.pathOf(walked, read.rules().newtypes())
                instanceof ValuesAt.At(TermPath at) ? at
                        : reads.containerWhoseEveryElementIsIn(walked, read.rules().newtypes());
        if (list == null) {
            return null;
        }
        InputReads step = reads.steppingThrough(body, args, walk.element().binding(),
                list.element(), read.rules().newtypes());
        DecisionSubject container = new DecisionSubject.AnInput(list);
        if (step == null || quantifying.contains(container)) {
            return null;
        }
        ACarriedValue rest = ACarriedValue.made();
        Derivation end;
        Derivation stepped;
        try (Restore _ = quantifying.adding(container); Restore _ = inTheScopeOf(e, reads)) {
            end = observe(walk.none().body(), aspect, step);
            if (!(tried(end) instanceof Proposition.Always)) {
                return null;
            }
            stepped = supposing(walk.again(), new Carried(aspect, rest),
                    () -> observe(walk.some().body(), aspect, step));
        }
        Derivation closed = closed(end, container, args.get(walk.walked()), stepped, rest, e,
                reads);
        return closed == null ? null : new Derivation.ARecursionsBody(helper, closed);
    }

    /** What {@code reading} reads, with each of {@code calls} supposed to answer {@code supposed}. */
    private Derivation supposing(List<Core.Call> calls, Supposed supposed,
                                 Supplier<Derivation> reading) {
        try (Restore _ = recursed.bindingEach(calls, supposed)) {
            return reading.get();
        }
    }

    /**
     * What a call of a recursion whose body is being read answers on {@code aspect}, as it is
     * supposed to — or null where it is asked on another side, or a call of a search is on no node
     * below the one the search is read from, or below it through a field the search was not read
     * going down.
     */
    private Derivation supposedOf(Core.Call call, Supposed supposed, AnswerAspect aspect,
                                  InputReads reads) {
        return switch (supposed) {
            case Carried carried -> carried.aspect() == aspect
                    ? new Derivation.WhatAWalkCarried(carried.value()) : null;
            case Descending down -> {
                String field = down.aspect() == aspect
                        ? belowOneStep(call.args().get(down.node()), down.from(), reads) : null;
                if (field == null) {
                    yield null;
                }
                down.through().add(field);
                yield new Derivation.WhatAWalkCarried(down.value());
            }
            case Reaching reaching -> {
                String field = reaching.aspect() == aspect
                        ? belowOneStep(call.args().get(reaching.node()), reaching.from(), reads)
                        : null;
                yield field == null || !reaching.through().contains(field) ? null
                        : new Derivation.AReachedNode(reaching.from().then(field).element(),
                                reaching.from(), reaching.through(), reaching.atANode(),
                                reaching.how());
            }
        };
    }

    /**
     * The field of the node at {@code from} whose element {@code node} stands at — or null where it
     * stands at none, so a call handed it is on no node one step below.
     */
    private String belowOneStep(Core node, TermPath from, InputReads reads) {
        if (!(reads.pathOf(node, read.rules().newtypes()) instanceof ValuesAt.At(
                TermPath at)) || at.steps().size() != from.steps().size() + 2
                || !(at.steps().get(from.steps().size()) instanceof TermPath.Step.Field(
                        String field))) {
            return null;
        }
        return at.equals(from.then(field).element()) ? field : null;
    }

    /**
     * How what a search from a node ({@link RecursionOverATree}) answers coming out on
     * {@code aspect} was read, by induction over the nodes below it
     * ({@link Derivation.ATreeSearched}) — or null where it is not read so.
     *
     * <p>It is read where the node it is handed stands at a position, every other value it is
     * handed does too and is neither under the node nor holds it, and every call it makes of itself
     * is on an element of a field of the node. The body is read once with those calls standing for
     * one value, concluded with it supposed to have come out the way that leaves the answer to the
     * node — failed, and where that does not close, held — which is what a node has to meet; that
     * has to be read whole and say the same of any node it is moved to ({@link WrittenOfANode}). It
     * is read again with each call standing for the search from its node, and what that says has to
     * be the search one step down whatever its parts are.
     */
    private Derivation acrossATree(ValueName.Helper helper, CalledBody body,
                                   RecursionOverATree search, List<Core> args, AnswerAspect aspect,
                                   Core e, InputReads reads) {
        if (!(reads.pathOf(args.get(search.node()), read.rules().newtypes())
                instanceof ValuesAt.At(TermPath node))) {
            return null;
        }
        List<TermPath> staying = new ArrayList<>();
        for (int at = 0; at < args.size(); at++) {
            if (at == search.node()) {
                continue;
            }
            // One under the node or holding it is refused before the body is read.
            if (!(reads.pathOf(args.get(at), read.rules().newtypes())
                    instanceof ValuesAt.At(TermPath stays))
                    || !WrittenOfANode.apart(stays, node)) {
                return null;
            }
            staying.add(stays);
        }
        InputReads inside = reads.searching(body, args, read.rules().newtypes());
        if (inside == null) {
            return null;
        }
        ACarriedValue below = ACarriedValue.made();
        Set<String> went = new TreeSet<>();
        Derivation atAnyNode = supposing(search.again(),
                new Descending(aspect, search.node(), node, below, went),
                () -> observe(body.body(), aspect, inside));
        if (went.isEmpty()) {
            return null;
        }
        List<String> through = List.copyOf(went);
        for (ConditionJoin how : List.of(ConditionJoin.EITHER, ConditionJoin.BOTH)) {
            Derivation searched = searched(body, search, node, staying, through,
                    new Derivation.Supposing(atAnyNode, below, how == ConditionJoin.BOTH), how,
                    aspect, e, reads, inside);
            if (searched != null) {
                return new Derivation.ARecursionsBody(helper, searched);
            }
        }
        return null;
    }

    /** {@link #acrossATree}, with the calls supposed to have come out the way {@code how} leaves
     *  the answer to the node, which is {@code atANode}. */
    private Derivation searched(CalledBody body, RecursionOverATree search, TermPath node,
                                List<TermPath> staying, List<String> through, Derivation atANode,
                                ConditionJoin how, AnswerAspect aspect, Core e, InputReads reads,
                                InputReads inside) {
        Proposition stated = tried(atANode);
        if (Proposition.leavesSomethingUnread(stated)
                || !WrittenOfANode.movesWithIt(stated, node, staying)) {
            return null;
        }
        Derivation unfolded = supposing(search.again(),
                new Reaching(aspect, search.node(), node, through, atANode, how),
                () -> observe(body.body(), aspect, inside));
        Proposition oneStepDown = tried(unfolded);
        if (Proposition.leavesSomethingUnread(oneStepDown) || !Derivation.ATreeSearched
                .unfoldsOnce(oneStepDown, stated, node, through, how)) {
            return null;
        }
        List<Derivation> below = new ArrayList<>();
        for (String field : through) {
            DecisionAtom size = sizeOfSubject(new DecisionSubject.AnInput(node.then(field)), null);
            if (size == null) {
                below = null;
                break;
            }
            below.add(leaf(new Derivation.SizeAboveNought(size),
                    askedOf(e, reads)));
        }
        return new Derivation.ATreeSearched(node, through, atANode, Optional.ofNullable(below),
                unfolded, how);
    }

    /**
     * How many each call of a search being read for how many it answers stands for, {@code each},
     * the call being handed as its argument {@code node} a node one step below the node at
     * {@code from} — and the fields it went below through, gathered into {@code through}.
     */
    private record SizedBelow(int node, TermPath from, Set<String> through,
                              LinearForm<Quantity> each) {}

    /**
     * How many {@code e} holds where it is a call of a search down a tree, or one of its calls of
     * itself while its body is being read ({@link #sizeOfASearch}) — or null where it is neither.
     */
    private Sized sizeOfARecursion(Core e, InputReads reads) {
        if (!(AnOperationApplied.of(e) instanceof AnOperationApplied(
                ValueName.Helper helper, List<Core> args))) {
            return null;
        }
        SizedBelow supposed = sizedBelow.get(e);
        if (supposed != null) {
            String field = belowOneStep(args.get(supposed.node()), supposed.from(), reads);
            if (field == null) {
                return new Sized.NotSized(
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT));
            }
            supposed.through().add(field);
            return new Sized.AsAForm(supposed.each());
        }
        if (recursing.contains(helper)) {
            return null;
        }
        try (Restore _ = recursing.adding(helper)) {
            Sized searched = sizeOfASearch(helper, args, reads);
            return searched != null ? searched : sizeOfALine(helper, args, reads);
        }
    }

    /**
     * How many nodes the line holds that a search down a tree answers ({@link LineDownATree}),
     * where it answers the nodes from the one it is handed down to the first that holds the value
     * it is handed beside it — or null where it is not read so.
     *
     * <p>A number of the tree and the value together, which no sum over the nodes comes to: the
     * line stops at the first node holding the value in the order the search goes down.
     */
    private Sized sizeOfALine(ValueName.Helper helper, List<Core> args, InputReads reads) {
        ARecursion recursion =
                read.rules().declarations().answers().recursionOf(helper).orElse(null);
        LineDownATree.Line line = recursion == null ? null : LineDownATree.of(reads, args,
                recursion, read.rules().symbols(), read.rules().newtypes());
        if (line == null || !comparesAsTheyStand(line.matched())) {
            return null;
        }
        RunSource run = RunSource.overTheLineDown(line.root(), line.through(), line.matchAt(),
                line.key());
        Type nodeType = args.get(recursion.search().orElseThrow().node()).type();
        NumericTerm.TakenOver count = run == null ? null
                : InputNumber.howManyHeld(run, nodeType, read.rules());
        return count == null ? null
                : new Sized.AsAForm(LinearForm.atom(new DecisionAtom.OfTheInput(count)));
    }

    /** Whether two values of {@code type} are one value where they stand the same, which is what
     *  a row says of them. */
    private boolean comparesAsTheyStand(Type type) {
        Type base = TypeOps.base(type, read.rules().inners());
        return Type.INT.equals(base) || Type.STRING.equals(base) || Type.BOOL.equals(base);
    }

    /**
     * How many a search down a tree ({@link RecursionOverATree}) answers, where that is the same
     * number for every node it reaches added up over them: how many nodes there are, or how many a
     * container of each node holds in all, or a form of those — or null where it is not read so.
     *
     * <p>By induction over the tree, which is finite whatever its depth. The body is read once
     * with each call of itself standing for a number standing for any
     * ({@link Quantity.HowManyCarried}), and has to come to that number added up once over the
     * nodes below through each field it went down, and what the node adds of its own: written-out
     * values and how many containers at its own places hold, each with a weight, reading the
     * number nowhere else. Then how many it answers from a node is those weights on how many
     * nodes, and how many of each container's elements, there are from it down — the one number a
     * tree has that does what the body does. A call made twice, of some of the nodes below, or
     * read any other way, is not that, and is not read.
     *
     * <p>Every other value it is handed stands at a position apart from the node, as a search's
     * are ({@link #acrossATree}).
     */
    private Sized sizeOfASearch(ValueName.Helper helper, List<Core> args, InputReads reads) {
        ARecursion recursion =
                read.rules().declarations().answers().recursionOf(helper).orElse(null);
        RecursionOverATree search = recursion == null ? null : recursion.search().orElse(null);
        // Asked before the body is read: no run is over the nodes below a root that is one tree of
        // many.
        if (search == null || !(reads.pathOf(args.get(search.node()), read.rules().newtypes())
                instanceof ValuesAt.At(TermPath node)) || !RunSource.oneTreeStandsAt(node)) {
            return null;
        }
        for (int at = 0; at < args.size(); at++) {
            if (at != search.node() && !(reads.pathOf(args.get(at), read.rules().newtypes())
                    instanceof ValuesAt.At(TermPath stays)
                    && WrittenOfANode.apart(stays, node))) {
                return null;
            }
        }
        CalledBody body = recursion.body();
        InputReads inside = reads.searching(body, args, read.rules().newtypes());
        if (inside == null) {
            return null;
        }
        Quantity.HowManyCarried below = new Quantity.HowManyCarried(ACarriedValue.made());
        return tentatively(below, () -> {
            Set<String> went = new TreeSet<>();
            if (!(sizedBelowWith(search, node, went, LinearForm.atom(below),
                    () -> sizeOf(body.body(), inside)) instanceof Sized.AsAForm(
                            LinearForm<Quantity> stepped)) || went.isEmpty()) {
                return null;
            }
            // Each field it went down, the nodes there added up once each.
            Map<Quantity, ExactRatio> own = new LinkedHashMap<>(stepped.coefs());
            for (String field : went) {
                if (!ExactRatio.ONE.equals(own.remove(new Quantity.SumOver(
                        new DecisionSubject.AnInput(node.then(field)), below)))) {
                    return null;
                }
            }
            LinearForm<Quantity> ofItsOwn = new LinearForm<>(stepped.constant(), own);
            if (below.isIn(ofItsOwn)) {
                return null;
            }
            List<String> through = List.copyOf(went);
            Map<List<String>, ExactRatio> weights = addedByEachNode(ofItsOwn, node, through);
            LinearForm<Quantity> fromHere = weights == null ? null
                    : heldFromANodeDown(node, through, weights, args.get(search.node()).type());
            return fromHere == null ? null : new Sized.AsAForm(fromHere);
        });
    }

    /** {@code reading}, with each call of {@code search} on a node one step below the node at
     *  {@code from} standing for {@code each}. */
    private Sized sizedBelowWith(RecursionOverATree search, TermPath from, Set<String> through,
                                 LinearForm<Quantity> each, Supplier<Sized> reading) {
        SizedBelow supposed = new SizedBelow(search.node(), from, through, each);
        try (Restore _ = sizedBelow.bindingEach(search.again(), supposed)) {
            return reading.get();
        }
    }

    /**
     * What a node at {@code node} adds of its own, as weights: on how many nodes there are, keyed
     * by no fields, for what it adds alike; and on how many elements the container at fields of
     * the node holds, keyed by those fields — or null where {@code own} is anything else, or a
     * weight is on a container below the node through one of {@code through}, which is a node's
     * and not this one's.
     */
    private static Map<List<String>, ExactRatio> addedByEachNode(LinearForm<Quantity> own,
                                                                 TermPath node,
                                                                 List<String> through) {
        Map<List<String>, ExactRatio> weights = new LinkedHashMap<>();
        if (own.constant().signum() != 0) {
            weights.put(List.of(), own.constant());
        }
        for (Map.Entry<Quantity, ExactRatio> part : own.coefs().entrySet()) {
            if (!(part.getKey() instanceof DecisionAtom.OfTheInput(NumericTerm.TakenOf taken,
                    var _))
                    || !(taken.takenAs() instanceof TakenAs.HowManyItHolds)
                    || !taken.arguments().none()
                    || !ValueTransformation.NONE.equals(taken.transformation())) {
                return null;
            }
            List<String> fields = taken.position().fieldsUnder(node);
            if (fields == null || fields.isEmpty()) {
                return null;
            }
            if (through.contains(fields.getFirst())) {
                return null;
            }
            weights.put(fields, part.getValue());
        }
        return weights;
    }

    /**
     * What {@code weights} come to from the node at {@code at} down, through {@code through}: each
     * weight on how many nodes there are, or on how many elements its container holds over every
     * node — or null where one of those is no number of a run.
     */
    private LinearForm<Quantity> heldFromANodeDown(TermPath at, List<String> through,
                                                   Map<List<String>, ExactRatio> weights,
                                                   Type nodeType) {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        for (Map.Entry<List<String>, ExactRatio> weight : weights.entrySet()) {
            RunSource nodes = RunSource.overTheNodesBelow(at, through, weight.getKey());
            NumericTerm.TakenOver count = nodes == null ? null
                    : InputNumber.howManyHeld(nodes, nodeType, read.rules());
            if (count == null) {
                return null;
            }
            coefs.put(new DecisionAtom.OfTheInput(count), weight.getValue());
        }
        return new LinearForm<>(ExactRatio.ZERO, coefs);
    }

    /**
     * What a walk over {@code container} ends with, from {@code start}, where its step was read
     * with what it was carried standing as {@code value} — or null where the step concluded with
     * that supposed either way keeps it whatever its parts are on neither side, or some part of
     * them was not read.
     *
     * @param walked the expression the container is, whose size is read where some element meeting
     *               the step has the container's holding anything as a part
     */
    private Derivation closed(Derivation start, DecisionSubject container, Core walked,
                              Derivation step, ACarriedValue value, Core e, InputReads reads) {
        Derivation carriedNothing = new Derivation.Supposing(step, value, false);
        Derivation carriedSomething = new Derivation.Supposing(step, value, true);
        Proposition whereNothing = tried(carriedNothing);
        Proposition whereSomething = tried(carriedSomething);
        if (Proposition.leavesSomethingUnread(whereNothing)
                || Proposition.leavesSomethingUnread(whereSomething)) {
            return null;
        }
        ConditionJoin how;
        Derivation meets;
        Derivation keeps;
        if (TruthTable.holdsWhateverItsPartsAre(whereSomething)) {
            how = ConditionJoin.EITHER;
            meets = carriedNothing;
            keeps = carriedSomething;
        } else if (TruthTable.failsWhateverItsPartsAre(whereNothing)) {
            how = ConditionJoin.BOTH;
            meets = carriedSomething;
            keeps = carriedNothing;
        } else {
            return null;
        }
        // Past the first element meeting the step's statement the step keeps what it carried
        // without working the statement out, so the walk asks each element in turn until one meets
        // it — in the walk's order, which a fold over a list reads.
        return acrossTheElements(start, container, walked, meets, keeps, how,
                HowTheElementsAreAsked.UNTIL_ONE_MEETS_IT, e, reads);
    }

    /**
     * What a walk over {@code container} ends with, from {@code start}, where an element meeting
     * {@code meets} decides it and the step keeps what it carried otherwise ({@code keeps}): the
     * seed or some element meeting it, where {@code how} is either, and the seed and every element
     * meeting it, where it is both.
     *
     * @param walked the expression the container is, whose size is read where some element meeting
     *               the step has the container's holding anything as a part
     * @param asked  how the step goes through the elements, where what an element meets may answer
     *               nothing: which is the step's to say, and not the statement's
     */
    private Derivation acrossTheElements(Derivation start, DecisionSubject container, Core walked,
                                         Derivation meets, Derivation keeps, ConditionJoin how,
                                         HowTheElementsAreAsked asked, Core e, InputReads reads) {
        return new Derivation.AcrossAWalk(start,
                someElementMeeting(container, walked, meets, how == ConditionJoin.EITHER, asked,
                        e, reads),
                keeps, how);
    }

    /**
     * Some element of {@code container} meeting {@code meets}, where {@code holds}, and some
     * element failing it where not: the quantifier a walk keeping an end, and an end of a
     * container, are read through.
     *
     * @param walked the expression the container is, whose size is read where some element meeting
     *               the statement has the container's holding anything as a part
     */
    private Derivation.SomeElementMeeting someElementMeeting(DecisionSubject container,
                                                             Core walked, Derivation meets,
                                                             boolean holds,
                                                             HowTheElementsAreAsked asked, Core e,
                                                             InputReads reads) {
        Derivation meeting = ofItsOwnElement(container, e, reads, meets);
        Proposition element = holds ? tried(meeting) : tried(meeting).denied();
        Optional<Derivation> holdsSomething = Optional.empty();
        if (Derivation.SomeElementMeeting.asksWhetherItHoldsAnything(container, element)) {
            DecisionAtom size = sizeOfSubject(container, Core.withoutStanding(walked).type());
            holdsSomething = Optional.of(size != null
                    ? leaf(new Derivation.SizeAboveNought(size),
                            askedOf(e, reads))
                    : unread(walked, reads, new WhyUnread.NoMeasureOfItsSize()));
        }
        return new Derivation.SomeElementMeeting(container, meeting, holds, holdsSomething,
                Proposition.mayAnswerNothing(element) ? asked : HowTheElementsAreAsked.NOT_SAID);
    }

    /** {@code walk}'s step coming out on {@code aspect}, with what it was carried standing as
     *  {@code value} there. */
    private Derivation stepCarrying(SeededWalk walk, AnswerAspect aspect, ACarriedValue value,
                                    InputReads reads) {
        BindingId accumulator = walk.accumulator().binding();
        try (Restore _ = carried.binding(accumulator, new Carried(aspect, value))) {
            return observe(walk.step().body(), aspect, reads);
        }
    }

    /**
     * A comparison of the year of a date no position holds with a year written out, read as the
     * comparison of that date with where the year begins — or null where it is no such comparison.
     *
     * <p>A year is a run of days, so the years from one on are the dates from the first day of it
     * on, and {@code Date.year(Date.addDays(n, b)) >= 2027} says what
     * {@code Date.addDays(n, b) >= Date("2027-01-01")} does. That comparison is read where the date
     * is a form of the input's own, which is where a year of it has no term of its own: a taking is
     * of a position, or of a position's date moved by a count of days written out
     * ({@link NumericTerm.TakenOf#transformation()}). A date that is either is left to the term
     * that stands for its year, and what is read here is a date moved by a count an input supplies.
     *
     * <p>Equality is the dates of that year, and a difference is the dates outside it. A date the
     * shift takes off the end of the range is no date, and which inputs make it so is not this
     * reading's: the comparison is read over the dates it is about, as
     * {@code Date.addDays(n, b) >= Date("2027-01-01")} is, and a row that would abort there is
     * never a row that reached a line.
     *
     * <p>Only the parts that are runs of days. A month or a day of the month repeats every year,
     * so it is no line on the date.
     */
    private Derivation ofTheYearOfADate(StatedComparison stated, Denotation at, boolean fixed,
                                        InputReads reads) {
        StatedComparison.Numbered<Core.PreservedCall> year =
                stated.at(side -> theYearOfADateNoPositionHolds(side, reads));
        BigDecimal written = year == null ? null
                : FoldedValue.number(folded(year.other(), reads));
        if (written == null) {
            return null;
        }
        Core.PreservedCall taking = year.number();
        // A year past either end of the dates is the same one for the comparison, so it is held
        // just past the end and the sum with one below cannot leave the range of a long.
        long below = Year.MIN_VALUE - 2L;
        long above = Year.MAX_VALUE + 2L;
        long from = written.compareTo(BigDecimal.valueOf(below)) <= 0 ? below
                : written.compareTo(BigDecimal.valueOf(above)) >= 0 ? above
                : written.longValue();
        Derivation read = switch (year.claim().statedRelation()) {
            case GE -> comparedWithTheStartOf(from, Rel.GE, taking, at, fixed, reads);
            case GT -> comparedWithTheStartOf(from + 1, Rel.GE, taking, at, fixed, reads);
            case LE -> comparedWithTheStartOf(from + 1, Rel.LT, taking, at, fixed, reads);
            case LT -> comparedWithTheStartOf(from, Rel.LT, taking, at, fixed, reads);
            case EQ -> new Derivation.Joined(ConditionJoin.BOTH,
                    comparedWithTheStartOf(from, Rel.GE, taking, at, fixed, reads),
                    comparedWithTheStartOf(from + 1, Rel.LT, taking, at, fixed, reads));
            case NE -> new Derivation.Joined(ConditionJoin.EITHER,
                    comparedWithTheStartOf(from, Rel.LT, taking, at, fixed, reads),
                    comparedWithTheStartOf(from + 1, Rel.GE, taking, at, fixed, reads));
        };
        // Where taking the year of a date ends no run, the date is what the written comparison
        // works out of it, and the comparisons of it with where years begin read it.
        return WhatARunMayEndFor.itself(taking).endsNone()
                ? worksOutWhatItIsRestatedAs(read, stated, reads, taking.args(), taking, reads)
                : read;
    }

    /**
     * A comparison of a count of whole units between two values, read as the comparison of the steps
     * between them it states ({@link WholeUnitsBetween}) — or null where it is no such comparison.
     *
     * <p>The count drops what is left of a unit toward zero, so it is no form of the two values and
     * the walk over arithmetic has nothing to say of it. What it states is exact all the same, and
     * is read here as the difference of the two against the steps it comes to: a count of minutes
     * above five is a difference of six minutes' seconds or more. Equality is the steps between two
     * thresholds, which is a stretch of both signs around nought and not the two values being equal,
     * and a difference is the steps outside it.
     */
    private Derivation ofACountOfWholeUnits(StatedComparison stated, Denotation at, boolean fixed,
                                            InputReads reads) {
        WholeUnitsBetween.Read<InputReads> counted =
                WholeUnitsBetween.read(stated, reads, sides());
        if (counted == null) {
            return null;
        }
        Core to = counted.to();
        Core difference = new Core.Binary(BinOp.SUB, to, counted.from(),
                Core.BinaryReading.AS_THEY_STAND, ConstructOccurrence.unwritten(), Type.INT,
                to.pos());
        return theStatementStands(counted.statement(), difference, at, fixed, counted.at());
    }

    /**
     * A comparison of what a division leaves of a place moved by a number, read as the comparison of
     * what it leaves of the place ({@link RemainderOfAShiftedValue}) — or null where it is no such
     * comparison.
     *
     * <p>What a rule over {@code Int.floorMod(x + 1, 7)} states of {@code x} is exactly what a rule
     * over {@code Int.floorMod(x, 7)} states of it, over the one stretch of remainders or the other.
     * The call is read as it is written when its first argument is the place, which is the number
     * taken of a place, and the moving is peeled off here and nowhere else.
     */
    private Derivation ofAShiftedRemainder(StatedComparison stated, Denotation at, boolean fixed,
                                           InputReads reads) {
        RemainderOfAShiftedValue.Read<InputReads> shifted =
                RemainderOfAShiftedValue.read(stated, reads, sides());
        if (shifted == null || !isAPositionsOwnRemainder(shifted.remainder(), shifted.at())) {
            return null;
        }
        // A run works out the value moved, which the place's remainder is not: where it stops
        // in that is read off the call as it is written, and is nothing a row gets past.
        trial().dividendBesideTheRows(Core.withoutStanding(shifted.moved()),
                shifted.moved().args().getFirst());
        return switch (shifted) {
            case RemainderOfAShiftedValue.Read.AgainstANumber<InputReads> number ->
                    theStatementStands(number.statement(), number.remainder(), at, fixed,
                            number.at());
            case RemainderOfAShiftedValue.Read.AgainstAValue<InputReads> value ->
                    onEachStretch(value, at, fixed, reads);
        };
    }

    /**
     * A comparison of a moved remainder against another value, as the stretch of the place's
     * remainder a run is on and the comparison there: the place's remainder moved by a number,
     * against the value. One stretch or the other — or null where the remainder is not written
     * beside the value ({@link InputReads#writtenHere}).
     *
     * @param reads where the comparison is read, and so the value
     */
    private Derivation onEachStretch(RemainderOfAShiftedValue.Read.AgainstAValue<InputReads> value,
                                     Denotation at, boolean fixed, InputReads reads) {
        // A position's own remainder is of a position, and a position is a parameter's.
        Denotation beside = reads.writtenHere(new Denotation(value.remainder(), value.at()),
                read.domain().parameters().getFirst().binding().owner());
        if (beside == null) {
            return null;
        }
        Core remainder = beside.value();
        Derivation out = null;
        for (RemainderOfAShiftedValue.Stretch stretch : value.stretches()) {
            Core by = new Core.Int(stretch.by().longValue(), Type.INT, remainder.pos());
            Core moved = stretch.negated()
                    ? new Core.Binary(BinOp.SUB, by, remainder, Core.BinaryReading.AS_THEY_STAND,
                            ConstructOccurrence.unwritten(), Type.INT, remainder.pos())
                    : stretch.by().signum() == 0 ? remainder
                    : new Core.Binary(BinOp.ADD, remainder, by, Core.BinaryReading.AS_THEY_STAND,
                            ConstructOccurrence.unwritten(), Type.INT, remainder.pos());
            Derivation here = new Derivation.Joined(ConditionJoin.BOTH,
                    theStatementStands(stretch.within(), remainder, at, fixed, beside.at()),
                    restated(new StatedComparison(ComparisonClaim.stating(value.written()),
                            moved, value.other(), Core.BinaryReading.AS_THEY_STAND), at, fixed,
                            beside.at()));
            out = out == null ? here : new Derivation.Joined(ConditionJoin.EITHER, out, here);
        }
        return out;
    }

    /**
     * A comparison of a number rounded to a whole one, read as the comparison of the number before
     * rounding it states ({@link RoundedToAWholeNumber}) — or null where it is no such comparison.
     *
     * <p>{@code Rational.toInt(DOWN, x / 2) >= 100} is a line on {@code x / 2} and so on {@code x},
     * though the rounded number is no form of {@code x}: what was rounded is read as any number is,
     * and the rounding moves the line and gives the call no form.
     */
    private Derivation ofARoundedNumber(StatedComparison stated, Denotation at, boolean fixed,
                                        InputReads reads) {
        RoundedToAWholeNumber.Read<InputReads> rounded =
                RoundedToAWholeNumber.read(stated, reads, sides());
        if (rounded == null) {
            return null;
        }
        // The statement holds the rounding to the ends of what it answers, past which it aborts.
        return worksOutWhatItIsRestatedAs(theStatementStands(rounded.statement(),
                rounded.rounded(), at, fixed, rounded.at()), stated, reads,
                List.of(rounded.rounded()), rounded.rounding(), rounded.at());
    }

    /**
     * A comparison of a quotient by a value with a number, read on each sign of the divisor as the
     * comparison of the dividend with the number times the divisor ({@link QuotientByAValue}) — or
     * null where it is no such comparison.
     *
     * <p>{@code n / d >= 100} is, where {@code d /= 0}, {@code d > 0 && n >= 100 * d} or
     * {@code !(d > 0) && n <= 100 * d}; where {@code d == 0} the division aborts, and the
     * comparison comes out no way ({@link Derivation.WhereItAnswers}). Each part is read as any
     * comparison is, so a dividend or divisor no form says is left unread for that, and a sign the
     * path or the declarations rule out is a side no row reaches. The divisor's sign is read once
     * and denied for the other side, which is the one atom both sides turn on.
     *
     * <p>Which part is worked out first is said where the parts are joined
     * ({@link Proposition#afterIt}), and which element or application first is said where what is
     * stated of each is read as a statement about them all: where a quantifier is read
     * ({@link Derivation.SomeElementMeeting}), where values written out are gone through
     * ({@link Derivation.OverElementsWrittenOut}), and where each application is reached
     * ({@link WhereAnApplicationIsMade#reached}). A count, a quantifier or a search is of statements
     * answering on every row, so one reading this where nothing says which first leaves it unread.
     *
     * <p>Not one whose divisor is a value written out read once for every application of a closure
     * it stands in ({@link #readOnceForEveryValue}): which of the values a run is on is no part of
     * that reading, and neither is whether one before it stopped the run.
     *
     * <p>The lines it draws are over the dividend and the divisor, and the program works out no
     * product of the divisor with the number: the operations its rows get past are those of the
     * dividend and the divisor, and the quotient answers wherever the divisor is not nought, which
     * the statement keeps its rows to ({@link QuotientByAValue.Read#answers}). That is what the
     * comparison written as the product does not say, which works the product out.
     */
    private Derivation ofAQuotientByAValue(StatedComparison stated, Denotation at, boolean fixed,
                                           InputReads reads) {
        QuotientByAValue.Read<InputReads> quotient =
                QuotientByAValue.read(stated, reads, sides(), read.rules().symbols());
        if (quotient == null
                || readOnceForEveryValue(quotient.divisor(), quotient.at(), new HashSet<>())) {
            return null;
        }
        Derivation answers;
        Derivation signed;
        Derivation states;
        try (Restore _ = restatingAQuotient.set(true)) {
            answers = restated(quotient.answers(), at, fixed, quotient.at());
            signed = restated(quotient.signed(), at, fixed, quotient.at());
            states = joined(ConditionJoin.EITHER,
                    joined(ConditionJoin.BOTH, signed,
                            restated(quotient.above(), at, fixed, quotient.at())),
                    joined(ConditionJoin.BOTH,
                            signed == null ? null : new Derivation.UnderADenial(signed, true),
                            restated(quotient.below(), at, fixed, quotient.at())));
        }
        if (answers == null || states == null) {
            return null;
        }
        // What this comparison, over these names, works out: its own reading, and no other's,
        // asked once what it was restated as has been read, so that what that reading tells of a
        // total's stop on each way is what this one answers for.
        UndividedByARelation.Working told = null;
        if (AffineReading.read(stated, reads, read)
                instanceof AffineReading.OfAComparison.Stopped stopped) {
            // The quotient may be written at the stop, behind a name, or around it.
            Core division = divisionBy(quotient.divisor(), stopped.node());
            division = division != null ? division
                    : divisionBy(quotient.divisor(), stated.left());
            division = division != null ? division
                    : divisionBy(quotient.divisor(), stated.right());
            if (division != null) {
                told = stopped.ofTheQuotientAwayFromNought(division, answersOf(trial(), read));
            }
        }
        trial().says(told);
        return new Derivation.WhereItAnswers(answers, states);
    }

    /** The quotient by {@code divisor} written in {@code within}, or null where there is none. */
    private static Core divisionBy(Core divisor, Core within) {
        if (Core.withoutStanding(within) instanceof Core.Binary division
                && division.op() == BinOp.DIV && division.right().equals(divisor)) {
            return division;
        }
        Core[] found = {null};
        Core.forEachChild(Core.withoutStanding(within), child -> {
            if (found[0] == null) {
                found[0] = divisionBy(divisor, child);
            }
        });
        return found[0];
    }

    /**
     * Whether {@code e}, read in {@code at}, reads one of the values a container was written with
     * as any of them at once — a closure's parameter where its applications are not each read —
     * itself or through the names it was given.
     */
    private boolean readOnceForEveryValue(Core e, InputReads at, Set<NameMet> met) {
        if (Core.withoutStanding(e) instanceof Core.Read name) {
            if (!met.add(at.met(name.binding()))) {
                return false;
            }
            return switch (at.meaningOf(name, read.rules().symbols(), read.rules().newtypes())) {
                case ReadMeaning.Through(Denotation denotes) ->
                        readOnceForEveryValue(denotes.value(), denotes.at(), met);
                case ReadMeaning.OneOf _, ReadMeaning.NoneHeld _,
                     ReadMeaning.MoreThanAreWrittenOut _ -> true;
                case ReadMeaning.Position _, ReadMeaning.Element _, ReadMeaning.Unknown _ -> false;
            };
        }
        // What a closure is handed is the closure's own, applied wherever it is applied: reading
        // its parameters is no reading of a value of the container. What it reads of the names
        // outside it is.
        if (Core.withoutStanding(e) instanceof Core.Block block) {
            Set<NameMet> own = new HashSet<>(met);
            block.params().forEach(each -> own.add(at.met(each.binding())));
            return readOnceForEveryValue(block.body(), at, own);
        }
        boolean[] found = {false};
        Core.forEachChild(e, child -> found[0] = found[0] || readOnceForEveryValue(child, at, met));
        return found[0];
    }

    /**
     * Whether {@code remainder}, read in {@code at}, is the number taken of one position of the
     * input — and so a remainder of that position moved by a number is the position's own over one
     * stretch or the other ({@link #ofAShiftedRemainder}).
     *
     * <p>Asked of the call over the unmoved place, by the reading and by the arithmetic both, so
     * which of the two a remainder is is one answer however it was written. A remainder of anything
     * else is a number of its own, its moving part of its dividend ({@link #remainderAt}).
     */
    private boolean isAPositionsOwnRemainder(Core.PreservedCall remainder, InputReads at) {
        return InputNumber.ofAlone(remainder, read.domain(), at, read.rules()) != null;
    }

    /**
     * The remainder {@code node} is, as a number of its own — or null where it is no remainder by a
     * written number of a form of the input's numbers, or is a position's own remainder moved.
     *
     * <p>{@code Int.floorMod(a - d, 7) >= 1} is no line on {@code a} or on {@code d}: the values it
     * holds of come round every seventh of their difference. It is a line on the remainder, which is
     * a number of its own between nought and six, and a row is a pair of values whose difference
     * leaves it ({@link Quantity.RemainderOfADividend}). The same number in the comparison, behind a
     * name or with arithmetic round it.
     *
     * <p>The dividend is read as any number is, so it is the form the arithmetic makes of it however
     * it is spelled, and it is read whole: what it is moved by is its constant, taken by the
     * divisor's own remainder so a dividend moved by a whole turn is the dividend it was. Only whole
     * numbers: a remainder of a form that weighs a number by a fraction is the remainder of what
     * the host cannot hold, and is left unread.
     */
    private Quantity.RemainderOfADividend remainderAt(Core node, InputReads at) {
        // Every number the arithmetic meets is asked, so what is no call of a floor remainder is
        // turned away before anything is read through. A name comes here only once what it was
        // given has been asked and stopped, so it is no remainder either.
        if (!(Core.withoutStanding(node) instanceof Core.PreservedCall call)
                || DefaultBoundOperationFacts.get().divisorOfAFloorRemainder(call.operation())
                        .isEmpty()) {
            return null;
        }
        return remainderKept(node, at);
    }

    /**
     * What a remainder was read as, and what reading it left: what the candidate was told and the
     * elements it asked of. The dividend of a remainder is read through the names it is made of,
     * and the value of each is read through its own, so a chain of names each holding a remainder
     * is read once for every way down it unless a remainder already read is taken again.
     *
     * <p>Taken again where the reading would come to the same and leave the same: the reading is
     * the one at the same place ({@code at} is the object it was made at), what it asks after
     * stands as it did, nothing but what is told again was told to the candidate, and nothing it
     * leaves is a thing a reading taken could not leave. What it told the candidate is told again,
     * and to whoever is noting what the reading it is part of tells.
     */
    private Quantity.RemainderOfADividend remainderKept(Core node, InputReads at) {
        return kept(keptByTheInput.remainders, node, at, () -> remainderAtAfresh(node, at));
    }

    /**
     * What {@code fresh} comes to, a reading of {@code node} at {@code at} that is read through
     * the names it is made of and so reads the readings of the nodes under it, taken from the
     * reading made before where there is one ({@code table} holds them).
     *
     * <p>A reading is taken where the inputs it asked after stand as they did. Of the side being
     * read, what an answer is collected into, the counts met and whether the candidate is being
     * told ({@link ReadingState#askedAfter}), that is the ones it asked after and no others: a
     * reading that did not look at one comes to the same whatever it stands as, and one that wrote
     * into the lists is not kept at all, since it changed what it must leave alone. What a reading
     * taken again asked after is asked after by the reading it is taken in, so that is told to it,
     * as it is for a reading {@link SharedReads} takes. Every other input is compared as it is, so
     * that which of them are asked after only decides how often a reading is found.
     *
     * <p>Only a reading that spent none of the readings the figures allow is kept here, so taking
     * one never changes where they are reached. A reading {@link SharedReads} keeps may have spent
     * some, and under another rule for taking it that place moves, which a report says: so the
     * rule for what is asked after is this one's and not that one's.
     */
    private <R> R kept(Map<Core, List<ReadingTaken<R>>> table, Core node, InputReads at,
                       Supplier<R> fresh) {
        if (elementsMet.get().crowded() || !state.holdsNothing()) {
            return fresh.get();
        }
        Trial told = underTrial.newest();
        Object said = told == null ? null : told.markBesidesTheRemainders();
        ReadingState.Inputs inputs = state.inputs();
        Setting setting = new Setting(freeInTheRoot,theRelationReadsItsOwnDivisions);
        List<ReadingTaken<R>> before =
                table.computeIfAbsent(node, _ -> new ArrayList<>());
        for (ReadingTaken<R> each : before) {
            if (each.at() == at && each.setting().equals(setting)
                    && state.sameAskedInputsBut(each.inputs(), inputs, each.consulted(), operated)
                    && elementsMet.get().agrees(each.footprint())
                    && Objects.equals(each.said(), said)) {
                elementsMet.get().takes(each.footprint());
                state.consultAgain(each.consulted());
                met.addAll(each.met());
                each.told().forEach(this::tell);
                return each.result();
            }
        }
        long[] made = READINGS_MADE;
        if (made != null) {
            made[0]++;
        }
        List<Object[]> guards = state.guards();
        List<Map<Core, Core>> remainders = told == null ? null : told.remaindersRead();
        int metFrom = met.size();
        long spent = readingsLeft;
        int kept = aggregatesKept;
        int asked = aggregatesAsked;
        int keptReadingsBefore = keptReadings;
        // What the reading tells is told to whoever is noting what the reading around tells, and
        // that there is one is what the reading is made for, so the reading around asks after it;
        // what the reading reads of its own notes is its own.
        Set<Notice> outer = telling.get();
        Set<Notice> mine = new LinkedHashSet<>();
        int consultedHere;
        R result;
        ElementsMet.Footprint footprint;
        try (ElementsMet.Noting noting = elementsMet.get().noting()) {
            int consultedBefore = state.startConsulting();
            try (Restore _ = telling.set(mine)) {
                // The operators told so far are no part of what a reading kept here comes to, and
                // it is made without them: one that asked for them would stop, and not be taken by
                // a reader whose operators were not the ones it was made with.
                result = operated.during(null, fresh);
            } finally {
                consultedHere = state.endConsulting(consultedBefore);
            }
            footprint = noting.ended();
        }
        if (outer != null) {
            outer.addAll(mine);
        }
        if (footprint != null && met.size() >= metFrom && readingsLeft == spent
                && kept == aggregatesKept && asked == aggregatesAsked
                && keptReadingsBefore == keptReadings
                && state.sameGuardsBut(guards, state.guards(), guard -> guard instanceof Trial)
                && (told == null || (Objects.equals(said, told.markBesidesTheRemainders())
                        && told.remaindersRead().equals(withTold(remainders, mine))))) {
            before.add(new ReadingTaken<>(result, at, setting, List.copyOf(mine), footprint, inputs,
                    said, ReadingState.without(consultedHere, telling),
                    EachOnce.of(met.subList(metFrom, met.size()))));
        }
        return result;
    }

    /** What the candidate was told of a remainder: that its rows are made where the form of its
     *  dividend is worked out, or beside where its dividend is. */
    private record Notice(boolean besideTheRows, Core call, Core dividend) {

        /** The same notice where it is of the very call and dividend: what the candidate holds is
         *  held by identity, and a remainder read again tells it the same again. */
        @Override
        public boolean equals(Object other) {
            return other instanceof Notice that && besideTheRows == that.besideTheRows
                    && call == that.call && dividend == that.dividend;
        }

        @Override
        public int hashCode() {
            return (System.identityHashCode(call) * 31 + System.identityHashCode(dividend)) * 2
                    + (besideTheRows ? 1 : 0);
        }
    }

    /** A reading made, with what it told the candidate and left behind. */
    private record ReadingTaken<R>(R result, InputReads at, Setting setting, List<Notice> told,
                                   ElementsMet.Footprint footprint, ReadingState.Inputs inputs,
                                   Object said, int consulted, List<Left> met) {}

    /** What a reader is set up with and does not change, which a reading it makes is taken by
     *  another reader only where it is the same: the elements the names free in the expression
     *  stand for, and whether the relation reads its own divisions. */
    private record Setting(ElementsNamed freeInTheRoot,
                           boolean theRelationReadsItsOwnDivisions) {}

    /** {@code remainders}, the two tables the candidate holds, with {@code notices} told. */
    private static List<Map<Core, Core>> withTold(List<Map<Core, Core>> remainders,
                                                  Collection<Notice> notices) {
        List<Map<Core, Core>> out = List.of(new IdentityHashMap<>(remainders.get(0)),
                new IdentityHashMap<>(remainders.get(1)));
        for (Notice each : notices) {
            out.get(each.besideTheRows() ? 1 : 0).put(each.call(), each.dividend());
        }
        return out;
    }

    /** Tells the candidate {@code notice}, and whoever is noting what it is told. */
    private void tell(Notice notice) {
        if (notice.besideTheRows()) {
            trial().dividendBesideTheRows(notice.call(), notice.dividend());
        } else {
            trial().readByTheFormOf(notice.call(), notice.dividend());
        }
        if (telling.get() != null) {
            telling.get().add(notice);
        }
    }

    private Quantity.RemainderOfADividend remainderAtAfresh(Core node, InputReads at) {
        RemainderOfAShiftedValue.OfADivision<InputReads> division =
                RemainderOfAShiftedValue.ofADivision(node, at, sides());
        if (division == null) {
            return null;
        }
        RemainderOfAShiftedValue.OfADivision<InputReads> unmoved = division.unmoved(sides());
        if (unmoved != null && isAPositionsOwnRemainder(unmoved.call(), unmoved.at())) {
            return null;
        }
        LinearForm<NumericTerm> form = AffineReading.formOf(division.dividend(), division.at(),
                read, new ElementsMet(), sharedFactorNames);
        if (form == null) {
            return remainderOverABoundValue(division);
        }
        if (form.coefs().isEmpty()
                || !(form.overWholeNumbers() instanceof WholeForm<NumericTerm> whole)) {
            return null;
        }
        // Its rows are made where the form is worked out, each sum on the way a part of it
        // ({@link UndividedByARelation}), and the divisor is a number above nought.
        tell(new Notice(false, Core.withoutStanding(division.call()), division.dividend()));
        return Quantity.RemainderOfADividend.ofTheInput(division.call().operation(),
                new LinearForm<>(ExactRatio.of(whole.constant().mod(division.divisor())),
                        form.coefs()), division.divisor());
    }

    /**
     * The month a date moved by a number of months written out lands in, where {@code node} takes
     * the month of such a date — or null where it takes none.
     *
     * <p>{@code Date.month(Date.addMonths(k, d))} is what {@code Date.month(d) - 1 + k} leaves by
     * twelve, plus one, whatever year and day {@code d} has ({@link CalendarMonths#monthLandedIn}):
     * a remainder of a number of the input, read as a remainder of a form is. So a comparison of
     * it is a line on the remainder, and a row is a date whose month leaves it.
     *
     * <p>Only the month. The year a move lands in turns on the month as well as the year, and the
     * day on how long the month it lands in is, and neither is read here.
     *
     * <p>A run works out the months from year nought to the one the move lands in, and stops past
     * the calendar's first or last year. Of a date at a place that is a count over its year and
     * its month, and is told as what working the month out works out
     * ({@link Trial#landsInAMonth}); of a date moved first, which may stop a run as well, nothing
     * is told, and the operations told are not every one.
     */
    private LinearForm<Quantity> monthAMoveLandsIn(Core node, InputReads at) {
        if (!(AnOperationApplied.of(Core.withoutStanding(node)) instanceof AnOperationApplied taken)
                || !(taken.operation() instanceof ValueName.Stdlib measure)
                || taken.args().size() != 1) {
            return null;
        }
        Symbols symbols = read.rules().symbols();
        DeclarationNewtypes newtypes = read.rules().newtypes();
        Denotation moved = at.standing(taken.args().getFirst(), symbols, newtypes);
        DateMonthMoves.Step step = DateMonthMoves.stepOf(moved.value(),
                each -> moved.at().folded(each, symbols, newtypes));
        if (step == null || !measure.equals(step.law().month().operation())) {
            return null;
        }
        NumericTerm month = InputNumber.takenOf(measure, step.date(), read.domain(), moved.at(),
                read.rules());
        if (month == null) {
            return null;
        }
        UndividedByARelation.IntOperation count = monthsToWhereAMoveLands(step, month, moved.at(),
                read);
        if (count != null) {
            trial().landsInAMonth(Core.withoutStanding(node), count);
        }
        long movedBy = Math.floorMod(Math.floorMod(step.months(), CalendarMonths.A_YEAR)
                - CalendarMonths.FIRST, CalendarMonths.A_YEAR);
        Quantity.RemainderOfADividend left = new Quantity.RemainderOfADividend(
                step.law().remainder().operation(),
                new LinearForm<>(ExactRatio.of(movedBy),
                        Map.of(new DecisionAtom.OfTheInput(month), ExactRatio.ONE)),
                BigInteger.valueOf(CalendarMonths.A_YEAR));
        return new LinearForm<>(ExactRatio.of(CalendarMonths.FIRST), Map.of(left, ExactRatio.ONE));
    }

    /**
     * The months from year nought to the one {@code step} lands in, as an operation a run stops
     * at past the calendar: twelve times the year of the date moved, its month, and the months it
     * is moved by less one, between the first month of the calendar's first year and the last of
     * its last. Null where the date moved is no date at a place as it stands, which {@code month},
     * the month of it, says.
     */
    private static UndividedByARelation.IntOperation monthsToWhereAMoveLands(
            DateMonthMoves.Step step, NumericTerm month, InputReads at, InputReading read) {
        if (!(month instanceof NumericTerm.TakenOf ofTheDate)
                || !ValueTransformation.NONE.equals(ofTheDate.transformation())
                || !(step.law().year().operation() instanceof ValueName.Stdlib yearOf)) {
            return null;
        }
        NumericTerm year = InputNumber.takenOf(yearOf, step.date(), read.domain(), at,
                read.rules());
        if (year == null) {
            return null;
        }
        BigInteger[] held = MonthCount.monthsHeld();
        return UndividedByARelation.IntOperation.overTheInput(
                MonthCount.of(year, month, BigInteger.valueOf(step.months())
                        .subtract(BigInteger.valueOf(CalendarMonths.FIRST))),
                held[0], held[1], List.of());
    }

    /**
     * What working {@code e} out, read where {@code at} is, may stop a run at, where that is
     * where the month of a date at a place lands: an operation over the count of that month
     * ({@link MonthCount}) — or null where {@code e} is none of these.
     *
     * <p>A move by a count of months written out stops past the calendar's first or last month
     * ({@link #monthsToWhereAMoveLands}). The date it moves is the date at the place, or the
     * first of a month of it moved by months ({@link #theMonthStartOf}), which is in the month
     * those months on from the place's. A move by a count of days written out of such a first of
     * a month stops where that first day moved is no day of the calendar, which the first days
     * do in a run of the months. And the first of a date's own month is a day of the calendar
     * wherever the date is, so the move to it stops no run; told as an operation whose ends are
     * every month there is, which no place is past.
     */
    UndividedByARelation.IntOperation monthsWorkedOut(Core e, InputReads at) {
        Symbols symbols = read.rules().symbols();
        DeclarationNewtypes newtypes = read.rules().newtypes();
        Denotation stands = at.standing(e, symbols, newtypes);
        DateMonthMoves.Step step = DateMonthMoves.stepOf(stands.value(),
                each -> stands.at().folded(each, symbols, newtypes));
        if (step != null) {
            MonthMovesInCases.MonthStart start = theMonthStartOf(step.date(), stands.at(),
                    step.law().day().operation(), 0);
            if (start == null) {
                return step.law().month().operation() instanceof ValueName.Stdlib month
                        && InputNumber.takenOf(month, step.date(), read.domain(), stands.at(),
                                read.rules()) instanceof NumericTerm ofTheDate
                        ? monthsToWhereAMoveLands(step, ofTheDate, stands.at(), read) : null;
            }
            OptionalLong months = MonthMoveCases.chained(start.moved(), step.months());
            return months.isEmpty() ? null : monthsOn(start.of(), stands.at(),
                    months.getAsLong() - CalendarMonths.FIRST, MonthCount.monthsHeld());
        }
        DateShifts.Moved shifted = DateShifts.movedBy(stands.value());
        ValueName.Stdlib dayOfTheMonth =
                DefaultBoundOperationFacts.get().takesThePart(TakenAs.DatePart.DAY);
        if (shifted == null || dayOfTheMonth == null) {
            return null;
        }
        if (theDateWhoseMonthItStarts(stands, dayOfTheMonth) != null) {
            MonthMovesInCases.MonthStart start = theMonthStartOf(e, at, dayOfTheMonth, 0);
            return start == null ? null : monthsOn(start.of(), stands.at(),
                    start.moved() - CalendarMonths.FIRST, MonthCount.monthsHeld());
        }
        // Moves by counts of days written out, one over another, down to a first of a month: the
        // last stops where that first day moved by all of them is no day of the calendar, every
        // move under it having got its own day.
        BigInteger days = BigInteger.ZERO;
        Denotation moving = stands;
        DateShifts.Moved move = shifted;
        while (true) {
            if (move.weight().compareTo(ExactRatio.ONE) != 0
                    || !(moving.at().folded(move.count(), symbols, newtypes).orElse(null)
                            instanceof Long by)) {
                return null;
            }
            days = days.add(BigInteger.valueOf(by));
            MonthMovesInCases.MonthStart start = theMonthStartOf(move.date(), moving.at(),
                    dayOfTheMonth, 0);
            if (start != null) {
                BigInteger[] counts = days.bitLength() >= Long.SIZE ? null
                        : MonthCount.countsWhoseFirstDayMoves(days.longValueExact());
                return counts == null ? null
                        : monthsOn(start.of(), moving.at(), start.moved(), counts);
            }
            moving = moving.at().standing(move.date(), symbols, newtypes);
            move = DateShifts.movedBy(moving.value());
            if (move == null) {
                return null;
            }
        }
    }

    /**
     * The count of the month of {@code of}, read where {@code at} is, and {@code more}, as an
     * operation between the counts {@code within} — or null where {@code of} is no date at a
     * place as it stands.
     */
    private UndividedByARelation.IntOperation monthsOn(Core of, InputReads at, long more,
                                                       BigInteger[] within) {
        NumericTerm year = takenOfThePart(of, at, TakenAs.DatePart.YEAR);
        NumericTerm month = takenOfThePart(of, at, TakenAs.DatePart.MONTH);
        return (year == null || month == null) ? null
                : UndividedByARelation.IntOperation.overTheInput(
                        MonthCount.of(year, month, BigInteger.valueOf(more)), within[0],
                        within[1], List.of());
    }

    /** The number {@code part} of the date {@code of} is, at a place as it stands, or null. */
    private NumericTerm takenOfThePart(Core of, InputReads at, TakenAs.DatePart part) {
        ValueName.Stdlib taking = DefaultBoundOperationFacts.get().takesThePart(part);
        NumericTerm taken = taking == null ? null
                : InputNumber.takenOf(taking, of, read.domain(), at, read.rules());
        return (taken instanceof NumericTerm.TakenOf it
                && ValueTransformation.NONE.equals(it.transformation())) ? taken : null;
    }

    /**
     * The remainder {@code division} leaves of a dividend over values read off bindings as well as
     * the input's numbers — or null where the dividend is no whole form of those.
     *
     * <p>Only a value read off a binding that is a number of its own ({@link
     * UndividedByARelation.IntOperand.OfABinding#isOne}): the element of a list of every whole
     * number between two, and where an element stands in a walk. The form is not read by its
     * rows as one of the input's numbers is, so nothing says its rows are made where it is worked
     * out. A run works it out all the same, and where it stops in that is read off the dividend
     * as it is written ({@link AffineReading.WhatTheAnalysisAnswersFor#dividendBesideTheRows}).
     */
    private Quantity.RemainderOfADividend remainderOverABoundValue(
            RemainderOfAShiftedValue.OfADivision<InputReads> division) {
        if (!(AffineForms.outcome(division.dividend(), division.at(), quantities())
                instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                        LinearForm<Quantity> form))
                || form.coefs().isEmpty()
                || !(form.overWholeNumbers() instanceof WholeForm<Quantity> whole)) {
            return null;
        }
        for (Quantity each : form.coefs().keySet()) {
            if (!(each instanceof DecisionAtom.OfTheInput
                    || (each instanceof Quantity.OfABinding bound
                            && UndividedByARelation.IntOperand.OfABinding.isOne(bound)))) {
                return null;
            }
        }
        tell(new Notice(true, Core.withoutStanding(division.call()), division.dividend()));
        return new Quantity.RemainderOfADividend(division.call().operation(),
                new LinearForm<>(ExactRatio.of(whole.constant().mod(division.divisor())),
                        form.coefs()), division.divisor());
    }

    /**
     * {@code node} as what two numbers of the input come to multiplied — or null where it is no
     * such product.
     *
     * <p>Only where the arithmetic stopped at {@code node} for being a product of two values that
     * are not constants, {@code node} is the whole of a side of the comparison being read
     * ({@link #sideAsWritten}), and each factor is a number of one position as it is written, with
     * no arithmetic of its own. The product is then the value the run compares, at every row it
     * has one: a row whose product passes where its type stops has none, and is no row of either
     * side. Anything more is arithmetic the run does in the type, before or after the product,
     * and the value it comes to is not the one a form says. {@code 2 * p} and {@code -p} pass
     * where the type stops for values of {@code p} the product's reading would count as rows, and
     * {@code p * q * 2}, {@code p * q - 5} and {@code -(p * q)} for products the reading would hold
     * against the level. A square and a product of three are not read here either, and for each of
     * these the stop stands.
     *
     * <p>And only of two whole numbers on the line drawn through the two factors
     * ({@link OrderedAffineBoundary#productAt}). A product of decimals is answered at a scale the
     * run settles, so it is read only as one number among the others of the comparison.
     */
    private LinearForm<Quantity> productAt(Core node, InputReads at,
                                           AffineForms.Outcome.StoppedAt<Quantity, InputReads>
                                                   inside) {
        if (inside == null
                || !(Core.withoutStanding(node) instanceof Core.Binary written)
                || written.op() != BinOp.MUL || inside.node() != written
                || !(inside.why() instanceof AffineForms.Halt.NotLinear<Quantity, InputReads>(
                        NonAffineOperation operation, var _))
                || operation != NonAffineOperation.PRODUCT_OF_NON_CONSTANT_VALUES) {
            return null;
        }
        NumericTerm.FromOnePosition left = aFactor(written.left(), at);
        NumericTerm.FromOnePosition right = aFactor(written.right(), at);
        if (isTheSideAsWritten(written) && left != null && right != null
                && !left.position().equals(right.position()) && countsWhole(left)
                && countsWhole(right)) {
            return LinearForm.atom(new Quantity.ProductOfTwo(left, right));
        }
        // Otherwise one number of its own among the others of the comparison: the product of two
        // forms of the input's numbers, read as the arithmetic of the comparison reads them.
        return productOfTwoForms(written, at);
    }

    /**
     * Whether {@code written}, an operator a walk stopped at, is the whole of the side being read
     * ({@link #sideAsWritten}): the side itself, or the library's call the walk read as that
     * operator ({@link AffineForms#asOperator}), which it makes anew for each walk and so is told
     * by the operator and the operands it was made of.
     */
    private boolean isTheSideAsWritten(Core.Binary written) {
        Core whole = sideAsWritten.get();
        return whole != null
                && AffineForms.asOperator(whole) instanceof Core.Binary side
                && side.op() == written.op() && side.left() == written.left()
                && side.right() == written.right();
    }

    /**
     * What a factor of a product comes to as a form of the input's numbers, held to the elements
     * {@code met} has met. A factor that is a name's value made of products is read through the
     * products inside it, each factor of each, so read afresh for every way down to it the reads
     * are two to the depth of the chain of names; taken again, it is read once.
     */
    private LinearForm<NumericTerm> formOfAFactor(Core factor, InputReads at, ElementsMet met) {
        // A name stands for the same reading wherever it is used, and each use of it is a node of
        // its own: what is read, and what the answer is kept by, is the value it stands for at the
        // reading that value is read at, so a name used twice is read once.
        Denotation read = Core.withoutStanding(factor) instanceof Core.Read name
                && at.meaningOf(name, this.read.rules().symbols(), this.read.rules().newtypes())
                        instanceof ReadMeaning.Through through
                ? through.denotes() : new Denotation(factor, at);
        return sharedForms.shared(read.value(), read.at(), null, met,
                () -> spendingNothing(() -> FormRead.of(AffineReading.outcomeOf(read.value(),
                        read.at(), this.read, met, sharedFactorNames))),
                answer -> answer.spentNothing() && !answer.value().reachedAFigure())
                .value().form().orElse(null);
    }

    /**
     * What reading a factor as a form of the input's numbers came to: the form, or none where the
     * arithmetic stopped, and whether it stopped at a figure of this compiler's work.
     *
     * <p>What a reading that stopped at a figure is not kept to be taken again: that the work was
     * past the figure is a fact of the work done and of the figure it is counted against, which a
     * reading that takes it again is not asked to do again. Any other stop is the expression's, at
     * the reading it was read at, and is kept as an answer.
     */
    private record FormRead(Optional<LinearForm<NumericTerm>> form, boolean reachedAFigure) {

        static FormRead of(AffineForms.Outcome<NumericTerm, InputReads> outcome) {
            return switch (outcome) {
                case AffineForms.Outcome.Composed<NumericTerm, InputReads>(var form) ->
                        new FormRead(Optional.of(form), false);
                case AffineForms.Outcome.StoppedAt<NumericTerm, InputReads> stopped ->
                        new FormRead(Optional.empty(), stopped.why().declinedFigure().isPresent());
            };
        }
    }

    /**
     * What two forms of the input's whole numbers come to multiplied, as a number of the input —
     * or null where either form is none, or a number of one is read off a place a number of the
     * other is. The comparison's arithmetic reads the same product ({@code AffineReading}), and
     * the two are one term.
     */
    private LinearForm<Quantity> productOfTwoForms(Core.Binary written, InputReads at) {
        if (written.type() != Type.INT && written.type() != Type.DECIMAL) {
            return null;
        }
        // The two factors held to the same elements, and to those of the form the product stands
        // in where one is being read: a product of two elements' numbers is no number of one.
        ElementsMet met = elementsOfAForm();
        LinearForm<NumericTerm> left = formOfAFactor(written.left(), at, met);
        LinearForm<NumericTerm> right = formOfAFactor(written.right(), at, met);
        NumericTerm.ProductOf.Signed made = NumericTerm.ProductOf.signed(left, right);
        if (made == null) {
            return null;
        }
        NumericTerm.ProductOf.Signed product = ProductDeclarations.admitted(made, read);
        return new LinearForm<>(ExactRatio.ZERO,
                Map.of(new DecisionAtom.OfTheInput(product.product()), product.sign()));
    }

    /**
     * {@code node} as what one number of the input leaves of another divided by it — or null where
     * it is no such remainder.
     *
     * <p>Only where the arithmetic stopped at {@code node} for being a floor remainder by a value
     * that is not a constant, {@code node} is the whole of a side of the comparison being read
     * ({@link #sideAsWritten}), and the dividend and the divisor are each a number of one position
     * as it is written, with no arithmetic of its own. {@code Int.floorMod(n + 1, p)} adds before it
     * divides, in the type, and the remainder it leaves at {@code n} the greatest {@code Int} is not
     * the one a remainder of {@code n} says; a divisor {@code p + 1} is no number of one position
     * either. For each of those the stop stands.
     *
     * <p>And only of two whole numbers, which are the numbers a remainder is worked out of at a row
     * ({@link OrderedAffineBoundary#remainderByAnInputAt}).
     */
    private LinearForm<Quantity> remainderByAnInputAt(Core node, InputReads at,
            AffineForms.Outcome.StoppedAt<Quantity, InputReads> inside) {
        if (inside == null
                || !(Core.withoutStanding(node) instanceof Core.PreservedCall written)
                || inside.node() != written || written != sideAsWritten.get()
                || !(inside.why() instanceof AffineForms.Halt.NotLinear<Quantity, InputReads>(
                        NonAffineOperation operation, var _))
                || operation != NonAffineOperation.REMAINDER_BY_NON_CONSTANT_VALUE) {
            return null;
        }
        OptionalInt divides =
                DefaultBoundOperationFacts.get().divisorOfAFloorRemainder(written.operation());
        if (divides.isEmpty() || written.args().size() != 2) {
            return null;
        }
        NumericTerm.FromOnePosition divisor = aFactor(written.args().get(divides.getAsInt()), at);
        NumericTerm.FromOnePosition dividend =
                aFactor(written.args().get(1 - divides.getAsInt()), at);
        if (dividend == null || divisor == null || dividend.position().equals(divisor.position())
                || !countsWhole(dividend) || !countsWhole(divisor)) {
            return null;
        }
        return LinearForm.atom(
                new Quantity.RemainderByAnInput(written.operation(), dividend, divisor));
    }

    /**
     * Whether the arithmetic stopped at {@code node} for being a floor remainder by a value that
     * is not a constant. The walk composed the divisor to find that out, so {@link #remainderAt},
     * which reads a remainder by a constant, has nothing to ask of it again.
     */
    private static boolean stoppedForANonConstantDivisor(
            Core node, AffineForms.Outcome.StoppedAt<Quantity, InputReads> inside) {
        return inside != null && inside.node() == Core.withoutStanding(node)
                && inside.why() instanceof AffineForms.Halt.NotLinear<Quantity, InputReads>(
                        NonAffineOperation operation, var _)
                && operation == NonAffineOperation.REMAINDER_BY_NON_CONSTANT_VALUE;
    }

    /** Whether the reading counts {@code term} in whole numbers. */
    private boolean countsWhole(NumericTerm term) {
        return read.quantities().countsWhole(term);
    }

    /**
     * {@code factor} as one number of one position, read where its names stand for it and with no
     * arithmetic of its own — or null where it is anything else.
     */
    private NumericTerm.FromOnePosition aFactor(Core factor, InputReads at) {
        Denotation stands = at.standing(factor, read.rules().symbols(), read.rules().newtypes());
        return InputNumber.of(stands.value(), read.domain(), stands.at(), read.rules(),
                elementsMet.get()) instanceof NumericTerm.FromOnePosition term ? term : null;
    }

    /**
     * What {@code statement} says of {@code subject}, read as the comparisons of it that it is.
     *
     * <p>Each comparison is read as any comparison is, so a rule that turns one thing into another
     * hands over the tree of what the other states and nothing of how it is read. A comparison the
     * range of the number settles is the same for every value and has nothing to be written against.
     * Null where a number it is against is one nothing written beside the subject says
     * ({@link ConstantComparison#stated}), and then the statement is not read in part.
     */
    private Derivation theStatementStands(ConstantComparison statement, Core subject,
                                          Denotation at, boolean fixed, InputReads reads) {
        return switch (statement) {
            case ConstantComparison.Settled(boolean holds) -> new Derivation.WrittenOut(holds);
            case ConstantComparison.Both(var first, var second) ->
                    joined(ConditionJoin.BOTH,
                            theStatementStands(first, subject, at, fixed, reads),
                            theStatementStands(second, subject, at, fixed, reads));
            case ConstantComparison.Either(var first, var second) ->
                    joined(ConditionJoin.EITHER,
                            theStatementStands(first, subject, at, fixed, reads),
                            theStatementStands(second, subject, at, fixed, reads));
            case ConstantComparison.Against(Rel rel, ExactRatio against) -> {
                StatedComparison written = ConstantComparison.stated(rel, subject, against);
                yield written == null ? null : restated(written, at, fixed, reads);
            }
        };
    }

    /** Both or either of two statements read, or null where either was not. */
    private static Derivation joined(ConditionJoin join, Derivation first, Derivation second) {
        return first == null || second == null ? null
                : new Derivation.Joined(join, first, second);
    }

    /** {@code side}, where it is the year of a date that stands at no position. */
    private Core.PreservedCall theYearOfADateNoPositionHolds(Core side, InputReads reads) {
        if (!(Core.withoutStanding(side) instanceof Core.PreservedCall call)
                || !call.operation().equals(ValueName.Stdlib.operation("Date", "year"))
                || call.args().size() != 1) {
            return null;
        }
        Core date = call.args().getFirst();
        return Type.DATE.equals(date.type()) && reads.pathOf(date, read.rules().newtypes())
                instanceof ValuesAt.NotAPosition ? call : null;
    }

    /**
     * The date {@code taking} is the year of, compared with the first day of {@code year}: on or
     * after it, or before it.
     *
     * <p>A year no date has is before every date or after every one, so the comparison is the same
     * for all of them and there is no day to write it against.
     */
    private Derivation comparedWithTheStartOf(long year, Rel relation, Core.PreservedCall taking,
                                              Denotation at, boolean fixed, InputReads reads) {
        if (year < Year.MIN_VALUE || year > Year.MAX_VALUE) {
            boolean onOrAfter = year < Year.MIN_VALUE;
            return new Derivation.WrittenOut(relation == Rel.GE ? onOrAfter : !onOrAfter);
        }
        Core start = new Core.Temporal(Type.Prim.DATE, LocalDate.of((int) year, 1, 1).toString(),
                taking.application(), taking.pos());
        return restated(new StatedComparison(ComparisonClaim.stating(relation),
                taking.args().getFirst(), start, new Core.BinaryReading.AsTheyStand()), at, fixed,
                reads);
    }

    /**
     * A comparison over how many an operation answers, where which number that is turns on how the
     * operation's arguments stand: read in each case of it, as a choice is read in each of its
     * cases — or null where neither side takes such a size.
     */
    private Derivation ofASizeInCases(StatedComparison stated, Denotation at, InputReads reads) {
        Denotation left = new Denotation(stated.left(), reads);
        Denotation right = new Denotation(stated.right(), reads);
        if (measuredByCases(left) == null && measuredByCases(right) == null) {
            return null;
        }
        return new Derivation.AComparisonOfAChoice(onTheArmsOf(stated, () ->
                comparedCase(left, right, stated.claim().statedRelation(), at)));
    }

    /**
     * A comparison one side of which is a value chosen by cases, read as the choice: in each case,
     * the comparison of what that case answers — or null where neither side is such a value.
     *
     * <p>The cases are the language's — an {@code if}, a {@code match} — and the library's, where an
     * operation answers one of its arguments by how its arguments stand — the arms of one
     * {@link Choice} either way. What a case answers is compared with the other side
     * wherever each was read, so a case reached through a name given the choice is compared with a
     * side read where the comparison stands ({@link #overQuantities}).
     */
    private Derivation ofAChoice(StatedComparison stated, Denotation at, InputReads reads) {
        Denotation left = new Denotation(stated.left(), reads);
        Denotation right = new Denotation(stated.right(), reads);
        // What each case answers is related as a number ({@link #overQuantities}), so this takes
        // the comparisons of values counted on a carrier and no others. A truth held against one
        // written out is that truth, which a rule before this reads whatever chooses it.
        Carrier counted = Carrier.ofValue(Core.withoutStanding(stated.left()).type(),
                read.rules().declarations());
        if (counted == null || !counted.counts()
                || (aChoiceAt(left) == null && aChoiceAt(right) == null)) {
            return null;
        }
        // Each case of one side is compared with each of the other's, on every application this
        // reading is one of: counted before any is made.
        long most = readings();
        WhyUnread past = splitInto(reads,
                readingsOf(left, most, true) * readingsOf(right, most, true), left, right);
        if (past != null) {
            return partOf(at, new Derivation.Stopped(past, false));
        }
        return new Derivation.AComparisonOfAChoice(onTheArmsOf(stated, () ->
                comparedCase(left, right, stated.claim().statedRelation(), at)));
    }

    /**
     * A comparison one side of which is a field of what a walk over a container written out ends
     * with, where the step answers the element when a condition of it holds and what it carried
     * when it does not.
     *
     * <p>The walk ends with the last element the condition holds of, or with the seed where it
     * holds of none. So the comparison holds exactly where, for some element, the condition holds
     * of it and of no element after it and the field of that element stands as the comparison
     * says — or the condition holds of none and the field of the seed does. Each condition is read
     * on the application that hands it its element, once, and every case is built of those.
     * Nothing is assumed of the order the elements are written in.
     */
    private Derivation ofAWalkChoosingAnElement(StatedComparison stated, Denotation at,
                                                InputReads reads) {
        boolean onTheLeft = true;
        ChosenField chosen = chosenField(stated.left(), reads);
        if (chosen == null) {
            onTheLeft = false;
            chosen = chosenField(stated.right(), reads);
        }
        if (chosen == null) {
            return null;
        }
        SeededWalk walk = chosen.walk();
        Denotation call = chosen.call();
        Denotation container = call.at().standing(walk.container(), read.rules().symbols(),
                read.rules().newtypes());
        if (!(WrittenOutElements.of(container, read.rules().symbols(), read.rules().newtypes())
                instanceof WrittenOutElements.Walked.Each each)) {
            return null;
        }
        List<ReadMeaning.Occurrence> occurrences = each.occurrencesWhere(KeptTruths.readIn(read));
        if (occurrences.stream().anyMatch(one -> !one.keptWhere().isEmpty())) {
            return null;
        }
        WhyUnread past = splitInto(call.at(), occurrences.size() + 1L, container);
        if (past != null) {
            return partOf(at, new Derivation.Stopped(past, false));
        }
        List<Derivation> conditions = new ArrayList<>();
        for (ReadMeaning.Occurrence occurrence : occurrences) {
            conditions.add(truth(chosen.condition(), call.at().handing(walk.element().binding(),
                    occurrence.value(), read.rules().newtypes())));
        }
        List<Derivation> picks = new ArrayList<>();
        List<Derivation> passes = new ArrayList<>();
        for (Derivation condition : conditions) {
            Derivation denied = new Derivation.UnderADenial(condition, true);
            picks.add(chosen.pickedWhereItHolds() ? condition : denied);
            passes.add(chosen.pickedWhereItHolds() ? denied : condition);
        }
        Rel states = stated.claim().statedRelation();
        Denotation other = new Denotation(onTheLeft ? stated.right() : stated.left(), reads);
        // The walk after k elements ends with the k-th where its condition picks it and with what
        // it ended with after k - 1 where it does not, so the comparison of the end after k is
        // built of the one after k - 1: one case and one carrying on for each element.
        Derivation reached = comparedField(walk.seed(), call.at(), chosen, other, onTheLeft,
                states, at);
        for (int i = 0; i < occurrences.size() && reached != null; i++) {
            Denotation value = occurrences.get(i).value();
            Derivation compared = comparedField(value.value(), value.at(), chosen, other,
                    onTheLeft, states, at);
            reached = joined(ConditionJoin.EITHER,
                    joined(ConditionJoin.BOTH, picks.get(i), compared),
                    joined(ConditionJoin.BOTH, passes.get(i), reached));
        }
        return reached == null ? null : partOf(at, reached);
    }

    /** The comparison of the field {@code chosen} takes of {@code row}, standing at {@code where},
     *  with {@code other}. */
    private Derivation comparedField(Core row, InputReads where, ChosenField chosen,
                                     Denotation other, boolean onTheLeft, Rel states,
                                     Denotation at) {
        Denotation field = new Denotation(chosen.fieldOf(row), where);
        return onTheLeft ? comparedCase(field, other, states, at)
                : comparedCase(other, field, states, at);
    }

    /**
     * A field of what a walk from a seed ends with, and how the walk's step chooses.
     *
     * @param walk    the walk
     * @param call    the call of it, where it stands
     * @param fields  the fields taken of what it ends with, outermost first
     * @param condition the condition the step chooses by
     * @param pickedWhereItHolds whether the element is the answer where the condition holds, and
     *                what was carried where it does not — or the other way round
     */
    private record ChosenField(SeededWalk walk, Denotation call, List<Core.FieldAccess> fields,
                               Core condition, boolean pickedWhereItHolds) {

        /** The same fields taken of {@code row}. */
        Core fieldOf(Core row) {
            Core taken = row;
            for (Core.FieldAccess field : fields.reversed()) {
                taken = new Core.FieldAccess(taken, field.field(), field.type(), field.pos());
            }
            return taken;
        }
    }

    /**
     * The walk {@code side} takes a field of, where the walk's step answers the element or what
     * was carried by a condition that reads nothing of what was carried — or null where it is
     * anything else.
     */
    private ChosenField chosenField(Core side, InputReads reads) {
        List<Core.FieldAccess> fields = new ArrayList<>();
        Core node = Core.withoutStanding(side);
        while (node instanceof Core.FieldAccess access) {
            fields.add(access);
            node = Core.withoutStanding(access.target());
        }
        if (fields.isEmpty()) {
            return null;
        }
        Denotation call = reads.standing(node, read.rules().symbols(), read.rules().newtypes());
        SeededWalk walk = SeededWalk.of(call.value(), blocksAt(call));
        if (walk == null || !walk.inTheContainersOrder()
                || !(Core.withoutStanding(walk.step().body()) instanceof Core.If iff)
                || WhatABodyReads.binding(iff.cond(), walk.accumulator().binding())) {
            return null;
        }
        BindingId element = walk.element().binding();
        BindingId carried = walk.accumulator().binding();
        boolean elementThen = aReadOf(iff.then(), element) && aReadOf(iff.els(), carried);
        boolean elementElse = aReadOf(iff.els(), element) && aReadOf(iff.then(), carried);
        return elementThen == elementElse ? null
                : new ChosenField(walk, call, fields, iff.cond(), elementThen);
    }

    private static boolean aReadOf(Core e, BindingId binding) {
        return Core.withoutStanding(e) instanceof Core.Read name && binding.equals(name.binding());
    }

    /**
     * A comparison one side of which is what a walk from a seed ends with, where the walk's step
     * keeps one end of what it carried and a value of the element ({@link SeededWalk#endKept}):
     * read by induction over the elements, as a walk's end is ({@link Derivation.AcrossAWalk}) — or
     * null where neither side is such a walk, or what it walks stands at no subject.
     *
     * <p>The greatest of the seed and the values is at or below a number exactly where the seed is
     * and the value on every element is, and at or above it where the seed is or the value on some
     * element is; the least is the other way round. So the comparison is the same comparison of the
     * seed, and of the value on every element or on some, each read as a comparison of a case is
     * ({@link #comparedCase}): the seed and the value where the walk stands, and the other side
     * where the comparison does. Equality is the end at or below and at or above, and a difference
     * is the end below or above.
     *
     * <p>Each side, and what the step chooses, is read past its names and past the value a newtype
     * wears ({@link Extreme#comparedAs}), which orders as what wears it: {@code worst.value <=
     * 0.10m} over a walk keeping the greatest rate is the comparison of every rate.
     */
    private Derivation ofAWalkKeepingAnEnd(StatedComparison stated, Denotation at,
                                           InputReads reads) {
        StatedComparison.Numbered<AWalkKeepingAnEnd> numbered = stated.at(side -> {
            ValueStanding.ReadThrough<InputReads> resolved =
                    Extreme.comparedAs(side, reads, sides());
            Denotation stands = new Denotation(resolved.value(), resolved.at());
            SeededWalk walk = SeededWalk.of(stands.value(), blocksAt(stands));
            SeededWalk.AnEndKept<InputReads> kept = walk == null ? null
                    : walk.endKept(stands.at(), sides());
            return kept == null ? null : new AWalkKeepingAnEnd(stands, walk, kept);
        });
        if (numbered == null) {
            return null;
        }
        Denotation ends = numbered.number().ends();
        SeededWalk walk = numbered.number().walk();
        SeededWalk.AnEndKept<InputReads> kept = numbered.number().kept();
        DecisionSubject container = subjectOf(walk.container(), ends.at());
        if (container == null) {
            return null;
        }
        Denotation other = new Denotation(numbered.other(), reads);
        Denotation seed = new Denotation(walk.seed(), ends.at());
        Denotation value = new Denotation(kept.value().value(), kept.value().at());
        Rel states = numbered.claim().statedRelation();
        // The seed and the value are each compared with the other side, once for each end an
        // equality or a difference is read as.
        long most = readings();
        long readAs = states == Rel.EQ || states == Rel.NE ? 2 : 1;
        WhyUnread past = splitInto(reads, readAs * (readingsOf(seed, most, true)
                + readingsOf(value, most, true)) * readingsOf(other, most, true),
                seed, value, other);
        if (past != null) {
            return partOf(at, new Derivation.Stopped(past, false));
        }
        Function<Rel, Derivation> endedSo = rel -> {
            boolean every = everyElementMeets(rel, kept.extreme() instanceof Extreme.Greatest);
            ConditionJoin how = every ? ConditionJoin.BOTH : ConditionJoin.EITHER;
            // Past the elements that decide it, the step answers the side of what it carried. It
            // still compares every element's value with what it carried, so every element is
            // asked.
            ACarriedValue carried = ACarriedValue.made();
            return acrossTheElements(comparedCase(seed, other, rel, at),
                    container, walk.container(), comparedCase(value, other, rel, at),
                    new Derivation.Supposing(new Derivation.WhatAWalkCarried(carried), carried,
                            !every),
                    how, HowTheElementsAreAsked.EVERY_ONE, ends.value(), ends.at());
        };
        return readAtEachEndOf(states, endedSo);
    }

    /**
     * Whether the greatest (or the least) of some elements is related to a number by {@code rel}
     * where every element is, and not where some element is: the greatest is at or below a number
     * where every element is, the least at or above it.
     */
    private static boolean everyElementMeets(Rel rel, boolean greatest) {
        return (rel == Rel.LT || rel == Rel.LE) == greatest;
    }

    /**
     * {@code states} as an end of some elements is read at it: an order as itself, equality as the
     * end at or below and at or above, and a difference as the end below or above.
     */
    private static Derivation readAtEachEndOf(Rel states, Function<Rel, Derivation> endedSo) {
        return switch (states) {
            case LT, LE, GT, GE -> endedSo.apply(states);
            case EQ -> new Derivation.Joined(ConditionJoin.BOTH, endedSo.apply(Rel.LE),
                    endedSo.apply(Rel.GE));
            case NE -> new Derivation.Joined(ConditionJoin.EITHER, endedSo.apply(Rel.LT),
                    endedSo.apply(Rel.GT));
        };
    }

    /**
     * A comparison one side of which is the greatest or the least element of a container, as an
     * operation answering one says ({@link BoundOperationFacts#answersAnExtremeElementOf}), read
     * at the elements — or null where neither side is such an element, or the container stands on
     * no binding a name for its element can be owned by.
     *
     * <p>The greatest is at or below a number exactly where every element is, and at or above it
     * where some element is; the least is the other way round. Equality is the end at or below and
     * at or above, and a difference is the end below or above. Each is read as a comparison of an
     * element is ({@link #comparedCase}), the element standing as the name the container's own
     * elements are given. Where the container is empty the operation answers no value, which the
     * statement the end is read under says.
     */
    private Derivation ofTheEndOfAContainer(StatedComparison stated, Denotation at,
                                            InputReads reads) {
        StatedComparison.Numbered<AnEndOfAContainer> numbered = stated.at(side -> {
            ValueStanding.ReadThrough<InputReads> resolved =
                    Extreme.comparedAs(side, reads, sides());
            return endOfAContainer(resolved.value(), resolved.at());
        });
        if (numbered == null) {
            return null;
        }
        return theEndCompared(numbered.number(), ASide.of(new Denotation(numbered.other(), reads)),
                numbered.claim().statedRelation(), at);
    }

    /**
     * {@code end} related to {@code other} by {@code states}, as every element or some element is.
     */
    private Derivation theEndCompared(AnEndOfAContainer end, ASide other, Rel states,
                                      Denotation at) {
        Function<Rel, Derivation> endedSo = rel -> {
            boolean every = everyElementMeets(rel, end.end() == BoundOperationFacts.End.GREATEST);
            Derivation some = someElementMeeting(end.container(), end.held(),
                    comparedCase(ASide.of(end.element()), other, rel, at), !every,
                    HowTheElementsAreAsked.EVERY_ONE, end.call().value(), end.call().at());
            return every ? new Derivation.UnderADenial(some, true) : some;
        };
        return readAtEachEndOf(states, endedSo);
    }

    /**
     * {@code left states right} where one side is the greatest or the least of a container, which
     * the side as one value is — or null where neither is.
     */
    private Derivation comparedAsAnEnd(ASide left, ASide right, Rel states, Denotation at) {
        for (boolean onTheLeft : new boolean[] {true, false}) {
            ASide side = onTheLeft ? left : right;
            // The end of a container is a name an arm bound, worn or not by a newtype: no other
            // shape is resolved.
            if (side.whole() == null || !(Core.withoutStanding(side.whole().value())
                    instanceof Core.Read || Core.withoutStanding(side.whole().value())
                    instanceof Core.FieldAccess || Core.withoutStanding(side.whole().value())
                    instanceof Core.FieldProjection)) {
                continue;
            }
            ValueStanding.ReadThrough<InputReads> resolved = Extreme.comparedAs(
                    side.whole().value(), side.whole().at(), sides());
            AnEndOfAContainer end = endOfAContainer(resolved.value(), resolved.at());
            if (end != null) {
                return onTheLeft ? theEndCompared(end, right, states, at)
                        : theEndCompared(end, left, states.turned(), at);
            }
        }
        return null;
    }

    /** {@code value}, read where {@code where} stands, as the end of a container it answers —
     *  or null where it is no such call. */
    private AnEndOfAContainer endOfAContainer(Core value, InputReads reads) {
        // The value is the payload of the call an arm opened, a name that is no expression.
        if (!(Core.withoutStanding(value) instanceof Core.Read name) || name.binding() == null
                || !(reads.elementOpenedBy(name.binding()) instanceof Denotation opened)
                || !(Core.withoutStanding(opened.value()) instanceof Core.PreservedCall call)) {
            return null;
        }
        InputReads where = opened.at();
        AnOperationApplied applied = AnOperationApplied.of(call);
        if (applied == null) {
            return null;
        }
        BoundOperationFacts.Extremity extremity = DefaultBoundOperationFacts.get()
                .answersAnExtremeElementOf(applied.operation());
        Core held = extremity == null ? null : applied.argument(extremity.container());
        if (held == null) {
            return null;
        }
        // The elements of a container made of each element of another by a step are what the step
        // answers on the elements of that other, so the end is read at the elements of the
        // container that stands on the input, and each step is read on the element it is handed.
        List<ElementBindings.StepOnEachElement> steps = new ArrayList<>();
        Core base = held;
        ElementBindings.StepOnEachElement step;
        while ((step = ElementBindings.stepAnsweredOnEachElement(base,
                blocksAt(new Denotation(base, where)))) != null) {
            // A step that may end a run does so on every run that hands it such an element,
            // whatever the comparison of its answers comes to, and what ends the run is told by
            // the reading of the step's own application, which this one does not make.
            if (!ARowsRun.getsPastBeneath(step.step().body(),
                    read.rules().declarations().answers())) {
                return null;
            }
            steps.add(step);
            base = step.walked();
        }
        Shape shape = TypeView.shapeOf(base.type(), read.rules().inners(),
                read.rules().symbols(), read.rules().kinds(), read.rules().sums());
        // The name for an element is owned within the call that answers the end, which says where
        // it is: the binding the container stands on, or one it is made of.
        BindingOwner within = ownerOfTheRootOf(base);
        if (within == null) {
            within = WhatABodyReads.freeIn(base).stream().filter(Objects::nonNull).findFirst()
                    .map(BindingId::owner).orElse(null);
        }
        if (!(shape instanceof Shape.Container holding) || within == null
                || !(call.application() instanceof ApplicationOrigin.Identified site)) {
            return null;
        }
        DecisionSubject container = subjectOf(base, where);
        if (container == null) {
            return null;
        }
        InputReads.ElementNamed named = where.holdingAnElement(
                new BindingOwner.Expansion(within, applied.operation(), site),
                new HeldIn(base, HeldIn.Part.ELEMENT, HowAClosureIsApplied.TO_EVERY_ELEMENT,
                        false));
        Core element = new Core.Read("own", named.name(), holding.element(), call.pos());
        InputReads at = named.reads();
        for (ElementBindings.StepOnEachElement each : steps.reversed()) {
            at = at.handing(each.element().binding(), new Denotation(element, at),
                    read.rules().newtypes());
            element = each.step().body();
        }
        return new AnEndOfAContainer(new Denotation(call, where), base, container,
                new Denotation(element, at), extremity.end());
    }

    /**
     * The greatest or the least element of a container.
     *
     * @param call      the call that answers it, where it stands
     * @param held      the container, as the call was handed it
     * @param container what the container is, as a decision is about it
     * @param element   an element of the container, standing as the name its own are given
     * @param end       which end of the elements it is
     */
    private record AnEndOfAContainer(Denotation call, Core held, DecisionSubject container,
                                     Denotation element, BoundOperationFacts.End end) {}

    /**
     * A side of a comparison that is what a walk keeping an end ends with.
     *
     * @param ends the walk's call, where it stands
     * @param walk the walk the call is
     * @param kept the end its step keeps, and the value of the element where it is read
     */
    private record AWalkKeepingAnEnd(Denotation ends, SeededWalk walk,
                                     SeededWalk.AnEndKept<InputReads> kept) {}

    /**
     * {@code left states right}, each side split into its cases where it is chosen by them, and
     * related as numbers where neither is.
     */
    private Derivation comparedCase(Denotation left, Denotation right, Rel states,
                                    Denotation at) {
        return comparedCase(ASide.of(left), ASide.of(right), states, at);
    }

    /**
     * The same, of two sides each a form of values where it stands: a written side is the one
     * value it is, and a case of a library definition stands its arguments in forms of them.
     *
     * <p>What a whole side is asked — whether it is chosen by cases, whether how many it holds is —
     * is asked only of a side that is one value. A value inside a form is gone into as a value
     * inside a written side is ({@link #aWayIn}).
     */
    private Derivation comparedCase(ASide left, ASide right, Rel states, Denotation at) {
        // An if on either side is gone into as any choice a comparison is read through is
        // ({@link #goingIn}): the value its condition stops at first, and only the arms a run
        // takes, each counted where it is read.
        for (ASide side : List.of(left, right)) {
            if (side.whole() instanceof Denotation one
                    && aChoiceAt(one) instanceof Inside.AChoice chosen
                    && Core.withoutStanding(chosen.node().value()) instanceof Core.If) {
                return goingIn(chosen, one.at(), at, false,
                        taking -> comparedCase(left.in(taking.apply(left.at())),
                                right.in(taking.apply(right.at())), states, at));
            }
        }
        Derivation asAnEnd = comparedAsAnEnd(left, right, states, at);
        if (asAnEnd != null) {
            return asAnEnd;
        }
        Derivation byLeft = left.whole() == null ? null : byItsCases(left.whole(), at,
                Optional.empty(),
                side -> readOnAnArm(comparedCase(ASide.of(side), right, states, at),
                        takenAs(left.whole(), side), left.whole().value()));
        if (byLeft != null) {
            return byLeft;
        }
        Derivation byRight = right.whole() == null ? null : byItsCases(right.whole(), at,
                Optional.empty(),
                side -> readOnAnArm(comparedCase(left, ASide.of(side), states, at),
                        takenAs(right.whole(), side), right.whole().value()));
        if (byRight != null) {
            return byRight;
        }
        // A choice inside a side rather than the whole of it is split on as well, and a call of a
        // behavior entered, both sides read there ({@link #throughWhatItStopsAt}).
        List<Weighed> numbers = new ArrayList<>(left.numbers(false));
        numbers.addAll(right.numbers(true));
        Inside inside = aWayIn(numbers, Pullback::nothingElse, () -> false);
        if (inside != null) {
            return goingIn(inside, left.at(), at, false, taking -> comparedCase(
                    left.in(taking.apply(left.at())), right.in(taking.apply(right.at())),
                    states, at));
        }
        // And how many an operation answers, where which number that is turns on how its
        // arguments stand.
        SizedByCases sized = left.whole() == null ? null : measuredByCases(left.whole());
        if (sized == null && right.whole() != null) {
            sized = measuredByCases(right.whole());
        }
        if (sized != null) {
            return inEachCaseOf(sized, at, () -> comparedCase(left, right, states, at));
        }
        return partOf(at, overQuantities(left, right, states));
    }

    /**
     * One side of a comparison: a value where it stands, or a form of values where they stand.
     *
     * <p>A written side is the one value it is, held as that and not as a form of it, which would
     * key the form by the whole expression. A case of a library definition stands its arguments in
     * forms of them.
     */
    private sealed interface ASide {

        /** The written side {@code value} is. */
        static ASide of(Denotation value) {
            return new One(value);
        }

        /** Where the values stand. */
        InputReads at();

        /** The side as the one value it is, weighed by one and moved by nothing — or null where
         *  it is a constant or a form of several. */
        Denotation whole();

        /** Each value the side weighs, where it stands, with its weight in the comparison: as it
         *  is on the side, or {@code subtracted} from the other. */
        List<Weighed> numbers(boolean subtracted);

        /** The same side, standing where {@code other} puts it. */
        ASide in(InputReads other);

        /** One value. */
        record One(Denotation value) implements ASide {

            @Override
            public InputReads at() {
                return value.at();
            }

            @Override
            public Denotation whole() {
                return value;
            }

            @Override
            public List<Weighed> numbers(boolean subtracted) {
                return List.of(new Weighed(value,
                        subtracted ? ExactRatio.ONE.negated() : ExactRatio.ONE));
            }

            @Override
            public ASide in(InputReads other) {
                return new One(new Denotation(value.value(), other));
            }
        }

        /**
         * A form of values.
         *
         * @param form the values and the weight of each, and what is added to them
         * @param at   where the values stand
         */
        record AForm(LinearForm<Core> form, InputReads at) implements ASide {

            @Override
            public Denotation whole() {
                return form.constant().signum() == 0 && form.coefs().size() == 1
                        && ExactRatio.ONE.equals(form.coefs().values().iterator().next())
                        ? new Denotation(form.coefs().keySet().iterator().next(), at) : null;
            }

            @Override
            public List<Weighed> numbers(boolean subtracted) {
                return form.coefs().entrySet().stream()
                        .map(each -> new Weighed(new Denotation(each.getKey(), at),
                                subtracted ? each.getValue().negated() : each.getValue()))
                        .toList();
            }

            @Override
            public ASide in(InputReads other) {
                return new AForm(form, other);
            }
        }
    }

    /**
     * How many comparisons {@code side} is split into where a comparison over it is read as its
     * cases ({@link #comparedCase}): one where it is chosen by none, and otherwise one for what
     * each case answers and one for each relation of the values a library operation's case is
     * reached under — or one more than {@code most}, where it is more than that.
     *
     * @param ifsGoneInto whether the reader goes into an if rather than splitting it here. A
     *                    comparison does ({@link #comparedCase}), and its arms are counted there,
     *                    in all and only for the arms a run takes ({@link #goingIn}): counted here
     *                    as well, they would be counted twice and one no run takes among them. The
     *                    case a value is ({@link #answered}) splits an if where it meets it, and
     *                    counts its arms here.
     */
    private long readingsOf(Denotation side, long most, boolean ifsGoneInto) {
        Inside.AChoice chosen = aChoiceAt(side);
        if (chosen == null) {
            return 1;
        }
        if (ifsGoneInto && Core.withoutStanding(chosen.node().value()) instanceof Core.If) {
            return 1;
        }
        Choice choice = chosen.node().choice();
        long readings = 0;
        for (Choice.Arm arm : choice.arms()) {
            InputReads inside = chosen.at().choosing(arm.decidedBy(), read.rules().symbols(),
                    read.rules().newtypes());
            readings += readingsOf(new Denotation(arm.answers(), inside), most, ifsGoneInto);
            List<Choice.ArgumentRelation> reachedUnder = switch (choice.kind()) {
                case THE_ARGUMENTS -> relationsDeciding(arm);
                // An arm a condition or a case decides is reached by reading that once, and not
                // by comparisons split on its own.
                case A_CONDITION, A_CASE, AN_ATTEMPT -> List.of();
            };
            // A relation the arguments stand in is a comparison, which goes into an if whoever
            // asked.
            for (Choice.ArgumentRelation stands : reachedUnder) {
                readings += readingsOf(new Denotation(stands.left(), inside), most, true)
                        * readingsOf(new Denotation(stands.right(), inside), most, true);
            }
            if (readings > most) {
                return most + 1;
            }
        }
        return readings;
    }

    /**
     * A reading going into the choice {@code side} stands for — or null where it stands for none.
     */
    private Inside.AChoice aChoiceAt(Denotation side) {
        Denotation stands = side.at().standing(side.value(), read.rules().symbols(),
                read.rules().newtypes());
        Choice.Node node = Choice.node(stands.value());
        if (node == null) {
            return null;
        }
        Inside.AChoice chosen = new Inside.AChoice(node, stands.at());
        return switch (node.choice().kind()) {
            case A_CONDITION, A_CASE, AN_ATTEMPT -> chosen;
            // A case is about values the call was given, and one it was not given is no value to
            // compare.
            case THE_ARGUMENTS -> node.choice().arms().stream().allMatch(
                    arm -> arm.answers() != null && relationsDeciding(arm).stream().allMatch(
                            each -> each.left() != null && each.right() != null))
                    ? chosen : null;
        };
    }

    /**
     * The value the condition of {@code iff}, read {@code where} it stands, stops at, that a reading
     * goes into — or null where the condition is no comparison, or its arithmetic stops at nothing
     * of the kind.
     *
     * <p>A choice: what the condition compares is then one of several values, and read as it stands
     * the condition is each of them written out. Gone into first, it is one of them, which is a
     * comparison the arms taken on the way can settle.
     */
    private Inside whereTheConditionStops(Core.If iff, InputReads where) {
        if (!(Core.withoutStanding(iff.cond()) instanceof Core.Binary compared)
                || BooleanMeaning.asAComparison(compared).isEmpty()) {
            return null;
        }
        Inside inside = aWayIn(List.of(new Denotation(compared.left(), where),
                new Denotation(compared.right(), where)));
        return inside instanceof Inside.AChoice ? inside : null;
    }

    /**
     * Which arms of an {@code if} a run on the way here takes, and what the input is left as down
     * each.
     *
     * @param then      what the way leaves the input taking the arm the condition holding takes,
     *                  or null where the condition leaves it as it was
     * @param otherwise the same, of the other arm
     */
    private record ArmsLeft(SearchRegion then, boolean thenTaken, SearchRegion otherwise,
                            boolean otherwiseTaken) {

        /** Both arms, the way left as it was: what nothing here settles. */
        static final ArmsLeft BOTH = new ArmsLeft(null, true, null, true);

        /** How many arms are read. */
        int read() {
            return (thenTaken ? 1 : 0) + (otherwiseTaken ? 1 : 0);
        }
    }

    /**
     * Which arms of a choice decided by {@code condition} a run takes, given the arms taken on the
     * way here and what the declarations hold.
     *
     * <p>An arm is left out only where the input is proved to hold nothing down it: a condition
     * that does not read as a comparison of the input's own numbers, or one the region cannot take
     * in, leaves both arms as they were, and so does a way that already holds nothing — that is no
     * proof about this choice. Numbers inside a container are not taken in: the same position names
     * every element, and what one element was compared with on the way says nothing of another.
     */
    private ArmsLeft armsLeftBy(Derivation condition) {
        if (!(condition.concludes(Optional.empty()) instanceof Proposition.Compared(
                Relation.Affine(LinearForm<Quantity> form, Rel relation), boolean holds, var _,
                var _))) {
            return ArmsLeft.BOTH;
        }
        LinearForm<NumericTerm> onTheInput = WhatTheDeclarationsLeave.ofTheInput(form);
        if (onTheInput == null || !onTheInput.coefs().keySet().stream().allMatch(term ->
                term instanceof NumericTerm.ValueOf(TermPath position)
                        && !position.insideAContainer())) {
            return ArmsLeft.BOTH;
        }
        SearchRegion here = onTheWay.get() != null ? onTheWay.get() : read.quantities().region();
        Rel holding = relation.whenHolding(holds);
        // Where the form runs on the way here, worked out once for both arms: an arm whose
        // condition the run leaves no value for is one no run takes, and only an arm that is read
        // has the way narrowed to it.
        if (!(here.projectionOf(onTheInput) instanceof NumericDomain.FormProjection.Within(
                NumericDomain.Bounds runs))) {
            return ArmsLeft.BOTH;
        }
        boolean thenTaken =
                !WhatTheDeclarationsLeave.ruledOutByBounds(runs, holding, Count.ZERO);
        boolean otherwiseTaken =
                !WhatTheDeclarationsLeave.ruledOutByBounds(runs, holding.denied(), Count.ZERO);
        if (!thenTaken && !otherwiseTaken) {
            return ArmsLeft.BOTH;
        }
        return new ArmsLeft(thenTaken ? narrowedTo(here, onTheInput, holding) : null, thenTaken,
                otherwiseTaken ? narrowedTo(here, onTheInput, holding.denied()) : null,
                otherwiseTaken);
    }

    /** {@code here} with {@code form rel 0} taken in, or null where it cannot carry it: the way
     *  is then left as it was. */
    private static SearchRegion narrowedTo(SearchRegion here, LinearForm<NumericTerm> form,
                                           Rel rel) {
        return here.assuming(form, rel) instanceof SearchRegion.Assumption.Taken(
                SearchRegion narrowed) ? narrowed : null;
    }

    /**
     * An {@code if} decided by {@code condition}, with {@code compared} read of what each arm a run
     * takes answers, the way narrowed to that arm while it is read.
     */
    private Derivation armsOf(Optional<UndividedByARelation.Working> decidedBy, Core.If iff,
                              InputReads where, Derivation condition, ArmsLeft left,
                              Function<Denotation, Derivation> compared) {
        return decidingTheArms(decidedBy, () -> new Derivation.IfThenElse(condition,
                left.thenTaken() ? along(left.then(),
                        () -> compared.apply(new Denotation(iff.then(), where)))
                        : new Derivation.NoRunTakesIt(),
                left.otherwiseTaken() ? along(left.otherwise(),
                        () -> compared.apply(new Denotation(iff.els(), where)))
                        : new Derivation.NoRunTakesIt()));
    }

    /** {@code reading} read with the way left as {@code there}, or as it was where that is null. */
    private Derivation along(SearchRegion there, Supplier<Derivation> reading) {
        if (there == null) {
            return reading.get();
        }
        return onTheWay.during(there, reading);
    }

    /**
     * The choice {@code side} is, with {@code compared} read of what each case answers — or null
     * where {@code side} is chosen by no cases.
     *
     * @param at the comparison the choice is a side of, where it is a part of a larger condition:
     *           how the arguments of an operation stand is a part read off it
     * @param decidedBy what every run works out before it takes an arm, where the choice is read
     *           as a fork — and none where nothing of what decides its arms is told
     *           ({@link #whatDecidedTheArm})
     */
    private Derivation byItsCases(Denotation side, Denotation at,
                                  Optional<UndividedByARelation.Working> decidedBy,
                                  Function<Denotation, Derivation> compared) {
        Inside.AChoice chosen = aChoiceAt(side);
        return chosen == null ? null : byItsCases(chosen, at, decidedBy, compared);
    }

    /** The same, of the choice {@code chosen} found where a side stands. */
    private Derivation byItsCases(Inside.AChoice chosen, Denotation at,
                                  Optional<UndividedByARelation.Working> decidedBy,
                                  Function<Denotation, Derivation> compared) {
        InputReads where = chosen.at();
        Core node = Core.withoutStanding(chosen.node().value());
        Derivation choice = switch (node) {
            case Core.If iff -> {
                Derivation condition = observe(iff.cond(), AnswerAspect.TRUTH, where);
                yield armsOf(decidedBy, iff, where, condition, armsLeftBy(condition), compared);
            }
            case Core.Match match -> armsOf(decidedBy, match, where,
                    (body, inside) -> compared.apply(new Denotation(body, inside)));
            case Core.IfConstructed attempt -> armsOf(decidedBy, attempt, where,
                    (body, inside) -> compared.apply(new Denotation(body, inside)));
            case Core e -> decidingTheArms(decidedBy,
                    () -> ofAnOperationsCases(e, chosen.node().choice(), where, at, compared));
        };
        return choice == null ? null : madeBy(node, choice);
    }

    /**
     * What the comparison {@code node} was read as, said to be that comparison's, where the node is
     * a construct some source wrote ({@link Derivation.AComparisonAt}); the reading alone where it
     * is not, or where nothing was read.
     */
    private static Derivation aComparisonAt(Core node, Derivation read) {
        ConstructOccurrence at = ACopyOfAnApplication.occurrenceOf(node);
        return read == null || at == null || !at.isWritten() ? read
                : new Derivation.AComparisonAt(at, read);
    }

    /**
     * {@code choice}, said to be the one {@code node} makes, where the node is a construct some
     * source wrote ({@link Derivation.AChoiceAt}); {@code choice} alone where it is not.
     */
    private static Derivation madeBy(Core node, Derivation choice) {
        ConstructOccurrence at = occurrenceMadeBy(node);
        return at == null ? choice : new Derivation.AChoiceAt(at, choice);
    }

    /** The call of one of the language's operations some source wrote that {@code node} is, or
     *  null where it is none. */
    private static ACallOfAnOperation aCallMadeBy(Core node) {
        ConstructOccurrence at = occurrenceMadeBy(node);
        ValueName operation = switch (Core.withoutStanding(node)) {
            case Core.PreservedCall kept -> kept.declared().operation();
            case Core.Call call when call.fn() instanceof Core.Reached reached ->
                    reached.denotes();
            default -> null;
        };
        return at == null || !(operation instanceof ValueName.Stdlib library) ? null
                : new ACallOfAnOperation(library, at);
    }

    /** The construct some source wrote that {@code node} is, or null where it is none. */
    private static ConstructOccurrence occurrenceMadeBy(Core node) {
        // A call a representation kept standing says where it stands as a call does, whatever
        // wider type it stands as; the copies of an application are asked of the node's own shape.
        ConstructOccurrence at = Core.withoutStanding(node) instanceof Core.PreservedCall kept
                ? kept.occurrence() : ACopyOfAnApplication.occurrenceOf(node);
        return at == null || !at.isWritten() ? null : at;
    }

    /**
     * The cases the library writes the definition of the operation {@code call} applies in, as the
     * arms of its choice ({@link Choice}): each reached where the values the call was given stand as
     * the case says and none before it does, with {@code compared} read of the value that case
     * answers.
     */
    private Derivation ofAnOperationsCases(Core call, Choice choice, InputReads where,
                                           Denotation at,
                                           Function<Denotation, Derivation> compared) {
        if (!(AnOperationApplied.of(call) instanceof AnOperationApplied applied
                && applied.operation() instanceof ValueName.Stdlib operation)) {
            return null;
        }
        List<Derivation.MatchArms.Arm> cases = new ArrayList<>();
        for (Choice.Arm arm : choice.arms()) {
            cases.add(new Derivation.MatchArms.Arm(howTheArgumentsStand(arm, where, at),
                    compared.apply(new Denotation(arm.answers(), where))));
        }
        return new Derivation.AnOperationsCases(operation, cases);
    }

    /**
     * The arguments of a call standing as {@code arm}, one case of the definition the library
     * writes the operation in, says they do for it to be reached — each relation read as the
     * comparison it is, where the call stands.
     */
    private Derivation howTheArgumentsStand(Choice.Arm arm, InputReads where, Denotation at) {
        List<Derivation> each = new ArrayList<>();
        for (Choice.ArgumentRelation stands : relationsDeciding(arm)) {
            each.add(comparedCase(new Denotation(stands.left(), where),
                    new Denotation(stands.right(), where), stands.rel(), at));
        }
        return allOf(each, arm);
    }

    /**
     * How the values a call was given stand where {@code arm} of the case the library defines it in
     * is taken. Every way an arm is decided is named: a call is chosen by its values standing, and
     * an arm decided any other way is no arm of one.
     */
    private static List<Choice.ArgumentRelation> relationsDeciding(Choice.Arm arm) {
        return switch (arm.decidedBy()) {
            case Choice.Decides.ByArgumentRelations by -> by.relations();
            case Choice.Decides.ACondition other -> noArmOfACall(other);
            case Choice.Decides.ACase other -> noArmOfACall(other);
            case Choice.Decides.ItWasBuilt other -> noArmOfACall(other);
            case Choice.Decides.ItDeparted other -> noArmOfACall(other);
        };
    }

    private static List<Choice.ArgumentRelation> noArmOfACall(Choice.Decides decidedBy) {
        throw new IllegalStateException("a call is chosen by how the values it was given stand,"
                + " and " + decidedBy + " is not that");
    }

    /**
     * What this reading answers about its environment for a comparison of a sign: a name is what
     * it stands for where it was given it, and the number against the sign is read as any number
     * here is ({@link #quantities}).
     */
    private TheSignOfAnOrder.Sides<InputReads> sides() {
        return new TheSignOfAnOrder.Sides<>() {

            // A name the body gave a value is that value however it is read, so one standing at a
            // position is followed to what it was given as well: a step choosing between `d` and
            // `w` under `let d = l.discount` chooses between `l.discount` and `w`.
            @Override
            public ValueStanding.ReadThrough<InputReads> standing(Core e, InputReads at) {
                Set<NameMet> met = new HashSet<>();
                Denotation stands = at.standing(e, read.rules().symbols(),
                        read.rules().newtypes());
                while (Core.withoutStanding(stands.value()) instanceof Core.Read name
                        && met.add(stands.at().met(name.binding()))
                        && stands.at().givenTo(name) instanceof Denotation given) {
                    stands = given.at().standing(given.value(), read.rules().symbols(),
                            read.rules().newtypes());
                }
                return new ValueStanding.ReadThrough<>(stands.value(), stands.at());
            }

            @Override
            public ExactRatio constant(Core e, InputReads at) {
                return AffineForms.outcome(e, at, quantities())
                        instanceof AffineForms.Outcome.Composed<Quantity, InputReads>(
                                LinearForm<Quantity> number)
                        && number.coefs().isEmpty() ? number.constant() : null;
            }

            @Override
            public LinearForm<AffineForms.ACall<InputReads>> overTheCalls(
                    Core e, InputReads at, Predicate<Core> taken) {
                return AffineForms.of(e, at, AffineForms.overTheCalls(quantities(), taken));
            }

            @Override
            public DeclarationAccess declarations() {
                return read.rules().declarations();
            }

            @Override
            public DeclarationNewtypes newtypes() {
                return read.rules().newtypes();
            }
        };
    }

    /** A value worked out by the first rule that asks for it, and not before or again. What it was
     *  worked out of is let go with that: an answer kept keeps no way of making it. */
    static final class Once<T> implements Supplier<T> {

        /** What makes it, and null once it is made. */
        private Supplier<T> making;
        private T made;

        Once(Supplier<T> making) {
            this.making = making;
        }

        @Override
        public T get() {
            if (making != null) {
                made = making.get();
                making = null;
            }
            return made;
        }
    }

    /** {@code step}, kept as a part met at the expression it was read off. */
    private Derivation leaf(Derivation step, Core from, InputReads reads) {
        return leaf(step, itself(from, reads));
    }

    /** {@code e}, read off as itself. */
    private static ReadOff itself(Core e, InputReads reads) {
        return new ReadOff(new Denotation(e, reads), null);
    }

    /** {@code e}, read off as the value whoever asked after it asked of, or as itself where nobody
     *  did ({@link #askedAt}). */
    private ReadOff askedOf(Core e, InputReads reads) {
        Denotation by = askedAt.get();
        return by == null ? itself(e, reads) : new ReadOff(by, new Denotation(e, reads));
    }

    /**
     * What {@code step} states, as this reading tries its candidates: of one value at each
     * element's position, as everything a reading hands on to a reader of positions is
     * ({@link Conclusion#atOneValueEach}).
     */
    private Proposition tried(Derivation step) {
        return trying.atOneValueEach(trying.of(step));
    }

    /**
     * {@code step}, read through the names {@code from} holds for elements of containers
     * ({@link Derivation.ReadThrough}), kept as a part met there. Told here, where the names are
     * read, the part states its values whoever concludes it; told only the names given from
     * outside the call it is read in ({@link #freeInTheScope}).
     */
    private Derivation leaf(Derivation step, ReadOff off) {
        Denotation from = off.from();
        Derivation part = Derivation.ReadThrough.of(step, from.at().elementsNamedIn(from.value(),
                read.rules().newtypes()).keepingTheNamesOf(freeInTheScope.get()));
        met.add(new Met(part, off));
        return part;
    }

    /**
     * {@code step}, what {@code owner}, a call going over the elements of {@code container}, states
     * of its element, held to that element being the call's own: the names the call was handed
     * from outside are the ones free in it ({@link Derivation.OfItsOwnElement}).
     */
    private Derivation ofItsOwnElement(DecisionSubject container, Core owner, InputReads reads,
                                       Derivation step) {
        return new Derivation.OfItsOwnElement(container,
                reads.elementsNamedIn(owner, read.rules().newtypes()), step);
    }

    /**
     * Enters {@code owner}, a call read about its own elements, for the parts read inside it: they
     * are told only the names free in it ({@link #freeInTheScope}), until what is returned is
     * closed.
     */
    private Restore inTheScopeOf(Core owner, InputReads reads) {
        return freeInTheScope.set(reads.elementsNamedIn(owner, read.rules().newtypes()));
    }

    /** {@code reading}, with whether a container holds anything asked at {@code where}. */
    private Derivation asking(Denotation where, Supplier<Derivation> reading) {
        return askedAt.during(where, reading);
    }

    /**
     * {@code e}, which nothing here reads the meaning of — and what its operation's owner says of
     * it, where it is a string held to a predicate: the statement stays with the part, whatever
     * stopped the reading of the call.
     */
    private Derivation unread(Core e, InputReads reads, WhyUnread why) {
        AnOperationApplied applied = AnOperationApplied.of(Core.withoutStanding(e));
        return leaf(new Derivation.Stopped(why, fixed(e, reads),
                applied == null ? Optional.empty() : couldBeSaid(applied, e, reads)), e, reads);
    }

    /**
     * Why {@code applied} — or, where nothing is applied, the value it is asked of — coming out on
     * {@code aspect} was read as nothing, once no rule took it.
     */
    private WhyUnread unreadAs(AnOperationApplied applied, AnswerAspect aspect,
                               InputReads reads) {
        if (applied == null) {
            return new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
        }
        return switch (applied.operation()) {
            case ValueName.Stdlib operation -> new WhyUnread.NoLawFor(operation, aspect);
            case ValueName.Behavior behavior -> aspect == AnswerAspect.EMPTINESS
                    && reads.standsIn(behavior)
                    ? new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT)
                    : whatABehaviorAnswers(behavior, reads);
            case ValueName.Helper _ -> new WhyUnread.WhatARecursiveHelperAnswers();
            default -> new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
        };
    }

    /** A law naming {@code subject}, which the binding of laws refuses: what another operation
     *  answers, and the key an element is filed under, are named in lemmas and nowhere a reader
     *  is handed. */
    private static IllegalStateException namedInNoLaw(LawSubject<DeclaredArgument> subject) {
        return new IllegalStateException("a law names " + subject
                + ", which only a lemma about a library body may name");
    }

    /**
     * Why what {@code behavior} answered was read as nothing.
     *
     * <p>A dependency's answer is the one a row stands in wherever the model writes the call
     * ({@link DecisionSubjects#anAnswer}), so one of them unread is a call no source wrote. Any other
     * behavior's is what a run works out: its body is the behavior's own account, and no part of
     * what the caller's body states of the input.
     */
    private static WhyUnread whatABehaviorAnswers(ValueName.Behavior behavior, InputReads reads) {
        return reads.standsIn(behavior)
                ? new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT)
                : new WhyUnread.WhatACalledBehaviorAnswers();
    }

    /** Whether the arithmetic stopped where a run aborts, so that no number is there to compare. */
    private static boolean abortsAt(AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped) {
        return stopped.why() instanceof AffineForms.Halt.NoNumberOnARun<Quantity, InputReads>;
    }

    /**
     * Why the arithmetic stopped where it did, as a reason about the domain.
     *
     * <p>The arithmetic says why ({@link AffineForms.Halt}), and that is what this says, in these
     * words. Only where it had no rule for the expression is anything asked of the expression
     * itself, and then of what kind of value it is and not of how the arithmetic would have read it.
     */
    private WhyUnread noFormOf(AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped) {
        return switch (stopped.why()) {
            case AffineForms.Halt.NoRule<Quantity, InputReads> _ ->
                    noRuleFor(stopped.node(), stopped.at());
            case AffineForms.Halt.NotLinear<Quantity, InputReads>(
                    NonAffineOperation operation, var _) ->
                    new WhyUnread.OutsideTheLinearFragment(operation);
            case AffineForms.Halt.NoNumberOnARun<Quantity, InputReads> _ ->
                    new WhyUnread.NoNumberOnARun();
            case AffineForms.Halt.NotHeld<Quantity, InputReads>(UnheldNumber why) ->
                    new WhyUnread.ANumberNotHeld(why);
            // Several values a name stands for, which only values written out are: a closure's
            // parameter applied to each of them. A reading goes into such a name once for each
            // value ({@link #aWayInAt}); this rule does not, and that is all it can say of why it
            // stopped — nothing was counted against a figure here.
            case AffineForms.Halt.ValuesDisagree<Quantity, InputReads> _ ->
                    new WhyUnread.SeveralValuesNotGoneInto();
            case AffineForms.Halt.AnArgumentStopped<Quantity, InputReads>(var argument) ->
                    noFormOf(argument);
            case AffineForms.Halt.DeclinedAtAFigure<Quantity, InputReads>(WhyUnread why) -> why;
        };
    }

    /**
     * What {@code value} takes a part of: what it stands as through the names and bindings it is
     * reached by ({@link InputReads#standing}), and then what each access that takes a part of a
     * value is of, as far as they go.
     *
     * <p>Where a reading has no rule for a value, what stopped it is what stands there, however the
     * value was spelled on the way to it. Beside {@link #aChoiceAt}, which stops at the first access:
     * a comparison is split into the cases of what it compares, which through an access it cannot
     * yet be.
     */
    private Denotation underItsAccesses(Denotation value) {
        Denotation at = value;
        while (true) {
            Denotation stands = at.at().standing(Core.withoutStanding(at.value()),
                    read.rules().symbols(), read.rules().newtypes());
            Core e = Core.withoutStanding(stands.value());
            Core whole = switch (e) {
                case Core.FieldProjection projection -> projection.lastAccess();
                case Core.FieldAccess access -> access.target();
                case Core.TupleGet get -> get.tuple();
                default -> null;
            };
            if (whole == null) {
                return new Denotation(e, stands.at());
            }
            at = new Denotation(whole, stands.at());
        }
    }

    /**
     * Why an expression the arithmetic has no rule for, read in {@code reads}, is no number of the
     * input: what stands at the end of the accesses it is made of.
     */
    private WhyUnread noRuleFor(Core stopped, InputReads reads) {
        return kept(keptByTheInput.reasons, stopped, reads, () -> noRuleForAfresh(stopped, reads));
    }

    private WhyUnread noRuleForAfresh(Core stopped, InputReads reads) {
        Denotation end = underItsAccesses(new Denotation(stopped, reads));
        Core e = Core.withoutStanding(end.value());
        InputReads in = end.at();
        if (e instanceof Core.Read name) {
            return switch (in.meaningOf(name, read.rules().symbols(), read.rules().newtypes())) {
                // An element of a container this reading cannot write out, or of one that holds
                // none, stands at no position.
                case ReadMeaning.Element _, ReadMeaning.NoneHeld _ ->
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.CONTAINER);
                // Read once for each value it can be handed where a reading goes into it
                // ({@link #aWayInAt}), and counted against the figure there; this reading did not
                // go in.
                case ReadMeaning.OneOf _ -> new WhyUnread.SeveralValuesNotGoneInto();
                // One of a container holding more than a walk writes out, which no reading goes
                // into one value at a time.
                case ReadMeaning.MoreThanAreWrittenOut _ ->
                        new WhyUnread.MoreElementsThanAreWrittenOut();
                // A name read through is followed above to what it was given, so one that stands
                // here came round to itself.
                case ReadMeaning.Through _, ReadMeaning.Unknown _, ReadMeaning.Position _ ->
                        new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
            };
        }
        switch (e) {
            // An operator that is no arithmetic: what it answers is no number of anything.
            case Core.Binary _ -> {
                return new WhyUnread.NotArithmetic();
            }
            // A choice between values, where what is chosen is one of the arms. A number is read
            // through a choice once for each arm where a reading goes into it
            // ({@link #throughWhatItStopsAt}), and counted against the figure there; this reading
            // did not go in.
            case Core.If _, Core.IfConstructed _, Core.Match _ -> {
                return new WhyUnread.SeveralValuesNotGoneInto();
            }
            default -> { }
        }
        AnOperationApplied applied = AnOperationApplied.of(e);
        if (applied == null) {
            return new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
        }
        BoundOperationFacts facts = DefaultBoundOperationFacts.get();
        return switch (applied.operation()) {
            case ValueName.Behavior behavior -> whatABehaviorAnswers(behavior, in);
            case ValueName.Helper _ -> new WhyUnread.WhatARecursiveHelperAnswers();
            case ValueName.Stdlib operation -> {
                // The same, of an operation the library defines by cases.
                if (!facts.isDefinedByCases(operation).isEmpty()) {
                    yield new WhyUnread.SeveralValuesNotGoneInto();
                }
                if (facts.takenAs(operation) != null && !applied.args().isEmpty()) {
                    yield noNumberOf(operation, applied.args().getFirst(), in);
                }
                // A move by months is stated, and as where it lands in the calendar, which is no
                // count of days.
                if (facts.movesADateByMonths(operation) != null) {
                    yield new WhyUnread.ADateMovedByMonths(operation);
                }
                WhyUnread ofTheDividend = whyTheDividendIsNoForm(e, in);
                yield ofTheDividend != null ? ofTheDividend
                        : new WhyUnread.NoFormOfWhatItAnswers(operation);
            }
            default -> new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
        };
    }

    /**
     * Why {@code e}, a remainder by a written number, is no number here because its dividend is
     * none — or null where it is no such remainder, or its dividend is a form this reads a
     * remainder of or one over nothing that stopped.
     *
     * <p>A remainder is read of its dividend's form ({@link #remainderAt}), so where the dividend
     * has none the reason is the dividend's, which is where an author would change it: why its
     * reading stopped, or why a value the body worked out that it is made of is no number of the
     * input. The same reason whether the dividend is written in the call or behind a name.
     */
    private WhyUnread whyTheDividendIsNoForm(Core e, InputReads in) {
        RemainderOfAShiftedValue.OfADivision<InputReads> division =
                RemainderOfAShiftedValue.ofADivision(e, in, sides());
        if (division == null) {
            return null;
        }
        return switch (AffineForms.outcome(division.dividend(), division.at(), quantities())) {
            case AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped -> noFormOf(stopped);
            case AffineForms.Outcome.Composed<Quantity, InputReads>(LinearForm<Quantity> form) -> {
                for (Quantity each : form.coefs().keySet()) {
                    if (each instanceof Quantity.OfABinding bound && bound.madeOf().isPresent()) {
                        yield bound.madeOf().get();
                    }
                }
                yield null;
            }
        };
    }

    /**
     * Why a number {@code measure} takes of {@code measured} is no number of the input: what stands
     * there is no position, and what made it says nothing of that number in terms of what it was
     * handed — or does, by a step not taken yet.
     */
    private WhyUnread noNumberOf(ValueName.Stdlib measure, Core measured, InputReads reads) {
        // Read again for why: the arithmetic says only that nothing named the size, and what
        // stopped the reading of it is the reading's to say.
        if (DefaultBoundOperationFacts.get().takenAs(measure) instanceof TakenAs.HowManyItHolds
                && sizeOf(measured, reads) instanceof Sized.NotSized(WhyUnread why)) {
            return why;
        }
        Core made = Core.withoutStanding(reads.standing(measured, read.rules().symbols(),
                read.rules().newtypes()).value());
        if (!(AnOperationApplied.of(made) instanceof AnOperationApplied applied
                && applied.operation() instanceof ValueName.Stdlib madeBy)) {
            return new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
        }
        WhyUnread element = whyAnElementOfTheRunIsNoForm(measure, measured, reads);
        if (element != null) {
            return element;
        }
        return DefaultBoundOperationFacts.get().movesADateByMonths(madeBy) != null
                ? new WhyUnread.APartOfADateMovedByMonths(measure, madeBy)
                : new WhyUnread.ANumberOfWhatAnOperationAnswers(measure, madeBy);
    }

    /**
     * Why the total {@code measure} takes of the walk {@code measured} over a container of the
     * input is no number of it, where the walk answers one value per element and the arithmetic
     * stops on that value: the value is not linear, or has no rule. Null where the total is of no
     * such walk, or the arithmetic read the value — what stopped the total is then not the value,
     * and nothing is said of it.
     */
    private WhyUnread whyAnElementOfTheRunIsNoForm(ValueName.Stdlib measure, Core measured,
                                                   InputReads reads) {
        if (!(DefaultBoundOperationFacts.get().takenAs(measure)
                instanceof TakenAs.TheSumOfWhatItHolds)) {
            return null;
        }
        Denotation met = reads.denotes(measured, read.rules().symbols(), read.rules().newtypes());
        BindingId element = WalkElements.elementBindingOf(met.value(), met.at(),
                read.rules().symbols(), read.rules().newtypes());
        ElementAnswer answer = element == null ? null : met.at().answerAt(element);
        if (answer == null || !(AffineForms.outcome(answer.body(), met.at(), quantities())
                instanceof AffineForms.Outcome.StoppedAt<Quantity, InputReads> stopped)) {
            return null;
        }
        return switch (stopped.why()) {
            case AffineForms.Halt.NotLinear<Quantity, InputReads> _,
                 AffineForms.Halt.NoRule<Quantity, InputReads> _ -> noFormOf(stopped);
            default -> null;
        };
    }

    /**
     * Whether {@code e} is the same whatever the input, as far as what it is made of says: a value
     * written out, or an operator or an operation applied to values written out.
     */
    private boolean fixed(Core standing, InputReads reads) {
        Core e = Core.withoutStanding(standing);
        if (reads.writtenOut(e, read.rules().symbols(), read.rules().newtypes())) {
            return true;
        }
        if (e instanceof Core.Binary binary) {
            return fixed(binary.left(), reads) && fixed(binary.right(), reads);
        }
        AnOperationApplied applied = AnOperationApplied.of(e);
        return applied != null && applied.args().stream().allMatch(arg -> reads.writtenOut(arg,
                read.rules().symbols(), read.rules().newtypes()));
    }
}
