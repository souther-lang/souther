package souther.compiler.partition;

import souther.compiler.check.NumericMeasures;
import souther.compiler.check.TypeView;
import souther.compiler.collect.EachNodeOnce;
import souther.compiler.collect.EachPairOnce;
import souther.compiler.core.Core;
import souther.compiler.inputs.Case;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.DeclaredInput;
import souther.compiler.inputs.Distinctions;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.ReadingQuestion;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.CountsWrittenOut;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.PartedString;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.PositionsAStatementReads.ReadSubject;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.ReadThroughNames;
import souther.compiler.meaning.Relation;
import souther.compiler.meaning.Spelling;
import souther.compiler.meaning.WhyNotTaken;
import souther.compiler.meaning.WhyUnread;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.observe.Figure;
import souther.compiler.values.Operand;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.core.ACopyOfAnApplication;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.semantics.TakenAs;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.ModelOccurrences;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What one condition coming out one way asks of a row, and nothing about where it stood.
 *
 * <p>The reading of a condition and not of a way. Where a condition was met, which construct of the
 * model it is and what a report about it is sent to are the walk's, and a reader that is handed a
 * condition from somewhere that is no way at all — what a quantifier asks of each element — asks
 * this and has none of them to make up. So the answer is a {@link RowDemand} or the reason there is
 * none, and putting it on the way is {@link ReachingCuts}'s.
 *
 * <p><b>What a condition states is not read here.</b> It is the proposition the condition states
 * ({@link Pullback}), and what this does is put that proposition in the words a row is composed in:
 * a relation a region carries, a truth written at a position, a container some or every element of
 * which meets something. What those words cannot carry is said as what stopped it.
 */
final class DemandReading {

    private DemandReading() {
    }

    /**
     * How many ways an element may meet what a quantifier asks are read one by one
     * ({@link CompositionBudget#READINGS_OF_ONE_CONDITION}), read here and nowhere else, at the
     * figure the compilation asking holds it to.
     */
    private static int readings() {
        return CompositionBudget.READINGS_OF_ONE_CONDITION.maximum();
    }

    /**
     * What a condition asks of a row, or why this reading has no words for it.
     *
     * <p>Two halves, and no third. What was taken ({@link Taken}) is the condition said in a row's
     * words, whether or not anything composes a row for it; what was not ({@link Unread}) carries
     * only why the meaning was not read or the words stop. Whether a row was then found, ran, or
     * was shown impossible is the search's answer and is never written here.
     */
    sealed interface Read {

        /**
         * The reads this holds, in the lists it holds them in: each alternative of several things,
         * and what each statement counted asks on either side; none for any other.
         *
         * <p>The one place that says where a read is inside another. A read used twice is held in
         * two, so the reads are a graph, and a reader goes down it by {@link EachNodeOnce} or, down
         * two at once, by {@link EachPairOnce}.
         */
        default List<List<Read>> inside() {
            return List.of();
        }

        /** Each of {@code reads} and each read inside one, given to {@code visit} once. */
        static void eachOnce(List<Read> reads, Consumer<Read> visit) {
            EachNodeOnce.visit(reads, Collections.newSetFromMap(new IdentityHashMap<>()),
                    Read::inside, visit);
        }

        private static boolean alike(Read one, Read other) {
            return EachPairOnce.alike(one, other, Read::inside, (mine, theirs) -> switch (mine) {
                case OneOf each -> theirs instanceof OneOf that && each.hash == that.hash
                        && each.stated.equals(that.stated);
                case Counted each -> theirs instanceof Counted that && each.hash == that.hash
                        && each.weights().equals(that.weights())
                        && each.admitted.equals(that.admitted) && each.stated.equals(that.stated);
                case Demands _, Settled _, Narrows _, Unread _ -> mine.equals(theirs);
            });
        }

        /** What a condition asks of a row, said in a row's words. */
        sealed interface Taken extends Read {}

        /**
         * A demand a composer can build a row against.
         *
         * @param elements the elements the names in what states it stood for. The demand is said at
         *                 positions, and two asking alike of two elements of one container are two
         *                 things asked: which of them holds of a row is which element it is of
         */
        record Demands(RowDemand.OfACondition demand, ElementsNamed elements) implements Taken {

            /** One of the row, or of an element whoever made this has not said the name of. */
            Demands(RowDemand.OfACondition demand) {
                this(demand, ElementsNamed.NONE);
            }

            public Demands {
                Objects.requireNonNull(elements, "the elements a demand is of, or none");
            }
        }

        /**
         * Nothing to build against, because the answer is the same for every row: it asks nothing
         * of one where that answer is the way asked, and no row comes out of it that way where it
         * is not.
         *
         * <p>Apart from {@link Unread}, which says this reading could not state what is asked. A
         * condition the source settles was read to the end, and taken for one that was not, a way
         * past it would be reported as a way this compiler fell short on.
         */
        record Settled(boolean thisWay) implements Taken {}

        /**
         * The value at {@code at} being one of {@code cases}: a position read as some of its
         * cases, which a composer writes and the walk carries as a narrowing.
         *
         * @param elements the elements the names in what states it stood for, as those of
         *                 {@link Demands} are
         */
        record Narrows(TermPath at, CasesLeft cases, ElementsNamed elements) implements Taken {

            /** One of the row, or of an element whoever made this has not said the name of. */
            Narrows(TermPath at, CasesLeft cases) {
                this(at, cases, ElementsNamed.NONE);
            }

            public Narrows {
                Objects.requireNonNull(elements, "the elements a narrowing is of, or none");
                if (at == null || cases == null) {
                    throw new IllegalArgumentException("a position is read as some of its cases");
                }
            }
        }

        /**
         * One of several things, each asked whole: a row is past the condition where it meets
         * every demand of one alternative, and an alternative is no less a way for the others
         * beside it.
         *
         * <p>A value, compared by what it holds, and hashed once: a disjunction inside an
         * alternative of another is gathered into a set at every level it nests at, and hashed
         * afresh each time, what is inside was walked once per level.
         */
        static final class OneOf implements Taken {

            /** What each alternative asks, each once and in the order the parts are kept; two or
             *  more, since one is no choice. */
            private final List<List<Read>> alternatives;
            /** The statement the alternatives are the ways of, where one proposition says it:
             *  what a composer holding all of it at once composes against without taking any one
             *  way. */
            private final Optional<Proposition> stated;
            private final int hash;

            OneOf(List<List<Read>> alternatives, Optional<Proposition> stated) {
                this.alternatives = alternatives.stream().map(List::copyOf).distinct().toList();
                if (this.alternatives.size() < 2) {
                    throw new IllegalArgumentException("one of several things is two or more: "
                            + this.alternatives);
                }
                this.stated = Objects.requireNonNull(stated, "a statement of the ways, or none");
                this.hash = 31 * this.alternatives.hashCode() + stated.hashCode();
            }

            List<List<Read>> alternatives() {
                return alternatives;
            }

            @Override
            public List<List<Read>> inside() {
                return alternatives;
            }

            Optional<Proposition> stated() {
                return stated;
            }

            @Override
            public boolean equals(Object other) {
                return this == other || (other instanceof OneOf that && hash == that.hash
                        && alike(this, that));
            }

            @Override
            public int hashCode() {
                return hash;
            }

            @Override
            public String toString() {
                return "OneOf[alternatives=" + alternatives + "]";
            }
        }

        /**
         * A count of statements, each asked whole whether it holds and whether it fails: a row is
         * past the condition where it meets what each statement asks on the side it comes out, and
         * the number that hold is one of {@code admitted}.
         *
         * <p>The statements and the count, as {@link Proposition.SoManyHold} holds them, and not
         * the choices of which of them hold. Taken apart as choices, a count of {@code n}
         * statements is as many alternatives as there are sets of them that come to a count it
         * admits, and the denial of it is the same again.
         *
         * <p>A value, compared by what it holds, and hashed once, as {@link OneOf} is.
         */
        static final class Counted implements Taken {

            /**
             * One statement counted: how many times it was written, and what a row meets where it
             * holds and where it fails.
             */
            record Statement(int weight, List<Read> holding, List<Read> failing) {

                Statement {
                    holding = List.copyOf(holding);
                    failing = List.copyOf(failing);
                }
            }

            private final List<Statement> statements;
            private final List<Integer> admitted;
            private final Proposition stated;
            private final int hash;

            Counted(List<Statement> statements, List<Integer> admitted, Proposition stated) {
                this.statements = List.copyOf(statements);
                this.admitted = List.copyOf(admitted);
                this.stated = Objects.requireNonNull(stated, "the statement counted");
                if (this.statements.isEmpty()) {
                    throw new IllegalArgumentException("a count is of some statements");
                }
                this.hash = Objects.hash(this.statements, this.admitted, stated);
            }

            List<Statement> statements() {
                return statements;
            }

            List<Integer> admitted() {
                return admitted;
            }

            Proposition stated() {
                return stated;
            }

            private List<Integer> weights() {
                return statements.stream().map(Statement::weight).toList();
            }

            @Override
            public List<List<Read>> inside() {
                return statements.stream()
                        .flatMap(each -> Stream.of(each.holding(), each.failing())).toList();
            }

            @Override
            public boolean equals(Object other) {
                return this == other || (other instanceof Counted that && hash == that.hash
                        && alike(this, that));
            }

            @Override
            public int hashCode() {
                return hash;
            }

            @Override
            public String toString() {
                return "Counted[admitted=" + admitted + ", statements=" + statements + "]";
            }
        }

        /**
         * None, and everything that stopped it, each once.
         *
         * @param besideAnAnswer where the condition is about what a dependency answered, the
         *                       positions of the input it names beside the answer
         *                       ({@link PositionsAStatementReads#besideAnAnswer}); empty where it
         *                       is about no answer or names something else
         */
        record Unread(List<WhyNotTaken> whys, Optional<List<TermPath>> besideAnAnswer)
                implements Read {

            Unread(List<WhyNotTaken> whys) {
                this(whys, Optional.empty());
            }

            Unread(WhyNotTaken why) {
                this(List.of(why));
            }

            public Unread {
                Objects.requireNonNull(besideAnAnswer, "the positions beside an answer, or none");
                whys = List.copyOf(new LinkedHashSet<>(whys));
                if (whys.isEmpty()) {
                    throw new IllegalArgumentException("what stopped a condition is something");
                }
            }
        }
    }

    /** {@code stated}, read to the end, asked of a row as a statement only the run decides. */
    private static Read forTheRun(Proposition stated, RowDemand.NoComposer why) {
        return forTheRun(stated, why, List.of());
    }

    /** The same, with where the reading of what the values it is over were made from stopped. */
    private static Read forTheRun(Proposition stated, RowDemand.NoComposer why,
                                  List<WhyUnread> past) {
        return forTheRun(stated, why, past, Optional.empty());
    }

    /** The same, over the pieces of the string {@code parted} says. */
    private static Read forTheRun(Proposition stated, RowDemand.NoComposer why,
                                  List<WhyUnread> past,
                                  Optional<PartedString> parted) {
        return new Read.Demands(new RowDemand.ForTheRun(stated, why, past, parted));
    }

    /**
     * What a dependency answered that {@code stated} asks, which a row stands in rather than
     * writes. Told what it names of the input beside the answer
     * ({@link PositionsAStatementReads#besideAnAnswer}).
     */
    private static Read.Unread anAnswerARowStandsIn(Proposition stated) {
        return new Read.Unread(List.of(new WhyNotTaken.OutsideDomain(
                WhyNotTaken.DomainLimit.AN_ANSWER_A_ROW_STANDS_IN)),
                PositionsAStatementReads.besideAnAnswer(stated));
    }

    /**
     * One thing a condition asks, which condition of the shape asks it, and which copies of the
     * model's code each thing it asks was read off.
     *
     * @param readOff which copies {@code read}, and every read inside an alternative of it, was
     *                read off. A comparison over a value another call of a helper worked out asks
     *                what that call's fork decided beside what it compares, and the two parts are
     *                read off two calls
     */
    record Stated(Condition where, Read read, ReadOff readOff) {}

    /**
     * Which copies of the model's code each thing a condition asks was read off, by the read
     * itself.
     *
     * <p>Told where a part of the statement was read off another construct ({@link Pullback.Leaf})
     * — the fork a value the condition compares came out of, in the call that worked it out — and
     * kept by the read made of it rather than by what the read says: two parts asking one thing
     * of a row are one thing to compose against, and they may be read off two calls. A read of a
     * part nothing else was read off is what the condition itself states, in the copy it stands
     * in. And one of several things is read off what each of them was.
     */
    static final class ReadOff {

        private final Map<Read, ModelOccurrences> each;
        private final ModelOccurrences own;
        /** What each read of several was read off, put together from what its parts were: the
         *  same each time it is asked, and asked of every read on the way to the parts, so a read
         *  inside many others would be put together again for each of them. */
        private final EachNodeOnce<Read, ModelOccurrences> gathered = new EachNodeOnce<>();

        /** What {@code each} tells of a read, and {@code own} of one it tells nothing of. Nothing
         *  more is told to {@code each} once this is asked anything, so that what was put together
         *  from it stays what it comes to. */
        ReadOff(Map<Read, ModelOccurrences> each, ModelOccurrences own) {
            this.each = each;
            this.own = own;
        }

        /** The copies {@code read} was read off. */
        ModelOccurrences of(Read read) {
            ModelOccurrences copies = each.get(read);
            return copies != null ? copies : gathered.ofPartsFirst(read,
                    one -> each.containsKey(one) ? List.of() : one.inside(), this::putTogether);
        }

        /** What {@code read} was read off, every read inside one nothing is told of known. */
        private ModelOccurrences putTogether(Read read) {
            ModelOccurrences copies = each.get(read);
            if (copies != null) {
                return copies;
            }
            ModelOccurrences.Gathering out = new ModelOccurrences.Gathering();
            read.inside().forEach(held -> held.forEach(one -> out.add(gathered.known(one))));
            return out.isEmpty() ? own : out.gathered();
        }

        /**
         * What the halves of a joined condition were read off, and what the whole asks — one of
         * them, or what settles it — read off the halves it is made of.
         *
         * <p>Two halves asking alike are one alternative of what the whole asks, and the one kept
         * stands for both: what the other was read off is told of it too.
         */
        static ReadOff joined(Read made, List<List<Stated>> parts) {
            Map<Read, ModelOccurrences> each = new IdentityHashMap<>();
            ModelOccurrences.Gathering gathering = new ModelOccurrences.Gathering();
            for (List<Stated> part : parts) {
                for (Stated one : part) {
                    Read.eachOnce(List.of(one.read()), inside -> each.merge(inside,
                            one.readOff().of(inside), ModelOccurrences::and));
                    gathering.add(one.readOff().own);
                }
            }
            ModelOccurrences own = gathering.gathered();
            if (made instanceof Read.OneOf oneOf) {
                for (List<Read> kept : oneOf.alternatives()) {
                    for (List<Stated> part : parts) {
                        List<Read> asked = part.stream().map(Stated::read).toList();
                        if (asked.equals(kept)) {
                            for (int at = 0; at < kept.size(); at++) {
                                ReadOff told = new ReadOff(each, own);
                                each.putAll(told.ofBoth(kept.get(at), asked.get(at), told));
                            }
                        }
                    }
                }
            } else {
                ModelOccurrences.Gathering settledBy = new ModelOccurrences.Gathering();
                parts.forEach(part -> part.forEach(one -> settledBy.add(each.get(one.read()))));
                each.put(made, settledBy.gathered());
            }
            return new ReadOff(each, own);
        }

        /**
         * The same, with {@code kept} — which asks what {@code dropped} asks — told what both
         * were read off, {@code dropped} as {@code its} says, and each read inside an alternative
         * of it told so of the read at the same place in the other.
         */
        ReadOff alike(Read kept, Read dropped, ReadOff its) {
            Map<Read, ModelOccurrences> both = new IdentityHashMap<>(each);
            both.putAll(ofBoth(kept, dropped, its));
            return new ReadOff(both, own);
        }

        /**
         * What {@code kept} and each read inside it were read off, with what each read of
         * {@code dropped} it stands for was, as {@code its} says. A read kept that stands for
         * several, as one held in several places may, is told what every one of them was.
         *
         * <p>Told to nobody here, so that what the two say is the same for every read asked of
         * them.
         */
        private Map<Read, ModelOccurrences> ofBoth(Read kept, Read dropped, ReadOff its) {
            Map<Read, ModelOccurrences> out = new IdentityHashMap<>();
            EachPairOnce.visit(kept, dropped, Read::inside, (one, other) -> out.merge(one,
                    of(one).and(its.of(other)), ModelOccurrences::and));
            return Collections.unmodifiableMap(out);
        }
    }

    /** What a statement a count is of asks where it holds and where it fails. */
    private record BothWays(List<Read> holding, List<Read> failing) {}

    /**
     * One projection of a statement: what some element meeting each statement already asked, and
     * what each read made of it was read off ({@link ReadOff}).
     *
     * <p>Told by the parts: each part of what a condition states was read off one expression, and
     * a read made of a statement is read off the parts it turns on.
     */
    private static final class Projection {

        /** What some element meeting each statement already asked, by the statement's key. */
        final Map<Spelling,List<Read>> met = new HashMap<>();
        /** What each statement counted asks both ways. A count and its denial are of the same
         *  statements, and a count is asked both ways where another is of it, so asked afresh each
         *  time a count inside others would be asked twice for each of them. */
        final Map<Proposition, BothWays> bothWays = new IdentityHashMap<>();
        /** The copy each part was read off, by the part's key either way round. */
        private final Map<Spelling,ModelOccurrences> byPart;
        /** What a read of a part read off nothing else was read off: the copy of the code that
         *  states it. */
        private final ModelOccurrences own;
        private final Map<Read, ModelOccurrences> readIn = new IdentityHashMap<>();
        /** What the parts of each statement read were read off ({@link #readOff}), which is
         *  {@link #byPart}'s answer about the statement and the same each time it is read: a
         *  statement of several asks one part at as many places as it is written. */
        private final Map<Proposition, ModelOccurrences> partsReadOff = new HashMap<>();
        /** The reads that say which elements they are of, the part each was made of having told it
         *  ({@link #readThrough}). */
        private final Set<Read> told = Collections.newSetFromMap(new IdentityHashMap<>());
        /** The elements the statement projected names. */
        private final ElementsNamed whole;

        private Projection(Map<Spelling,ModelOccurrences> byPart, ModelOccurrences own,
                           ElementsNamed whole) {
            this.byPart = byPart;
            this.own = own;
            this.whole = whole;
        }

        /** A projection nothing says the parts of. */
        static Projection unplaced() {
            return new Projection(Map.of(), ModelOccurrences.NONE, ElementsNamed.NONE);
        }

        /** A projection of {@code stated}, which {@code pulled} states, each part read off where it
         *  was, and what nothing else was read off read off {@code own}. */
        static Projection over(Pullback.Pulled pulled, Proposition stated, ModelOccurrences own) {
            Map<Spelling,ModelOccurrences.Gathering> found = new LinkedHashMap<>();
            if (pulled != null) {
                for (Pullback.Leaf leaf : pulled.turnsOn()) {
                    Optional<ModelOccurrence> copy = copyOf(leaf);
                    if (copy.isPresent()) {
                        for (Spelling key : List.of(leaf.part().spelling(),
                                leaf.part().deniedSpelling())) {
                            found.computeIfAbsent(key, _ -> new ModelOccurrences.Gathering())
                                    .add(copy.get());
                        }
                    }
                }
            }
            Map<Spelling,ModelOccurrences> byPart = new LinkedHashMap<>();
            found.forEach((key, copies) -> byPart.put(key, copies.gathered()));
            return new Projection(byPart, own, ReadThroughNames.namedIn(stated));
        }

        /**
         * {@code made}, one of several things whose alternatives were {@code parts}, with what
         * every part was read off told of the alternative it is.
         *
         * <p>Two parts asking alike are one alternative, and the one kept stands for both: dropped
         * with what it was read off, a statement asking the same of two calls would name one of
         * them.
         */
        List<Read> joinedAlike(List<Read> made, List<List<Read>> parts) {
            // One of several things keeps each alternative once; anything else made of the parts
            // is the one part they all came to.
            List<List<Read>> kept = made.size() == 1 && made.getFirst() instanceof Read.OneOf oneOf
                    ? oneOf.alternatives() : List.of(made);
            for (List<Read> alternative : kept) {
                for (List<Read> part : parts) {
                    if (part.equals(alternative)) {
                        for (int at = 0; at < alternative.size(); at++) {
                            alike(alternative.get(at), part.get(at));
                        }
                    }
                }
            }
            return made;
        }

        /** {@code kept}, which asks what {@code dropped} asks, told what both were read off. */
        private void alike(Read kept, Read dropped) {
            if (kept != dropped) {
                ReadOff told = told();
                readIn.putAll(told.ofBoth(kept, dropped, told));
            }
        }

        /**
         * {@code reads}, made of {@code from}, each told it was read off the parts {@code from}
         * turns on where those were read off another construct.
         *
         * <p>Told of a part and of what some element meets, and not of a conjunction, of one of
         * several things or of a count of them: what those ask is what their parts ask, each read
         * off where that part was, and a read of one part told every part's copies would send a
         * reader to calls the part never read.
         */
        List<Read> readOff(List<Read> asked, Proposition from) {
            if (from instanceof Proposition.All
                    || from instanceof Proposition.Any
                    || from instanceof Proposition.OnAnApplication
                    || from instanceof Proposition.SoManyHold
                    || from instanceof Proposition.SomeReachable
                    || from instanceof Proposition.WhereItAnswers) {
                return asked;
            }
            // Which elements the part is about, as its numbers and subjects say: what it asks is
            // said at positions past here. A read inside made of a part of its own was told then.
            List<Read> reads = told.containsAll(asked) ? asked
                    : readThrough(asked, ReadThroughNames.namedIn(from, whole));
            if (byPart.isEmpty()) {
                return reads;
            }
            ModelOccurrences readOff = partsReadOff.computeIfAbsent(from, this::copiesOfThePartsOf);
            if (!readOff.isEmpty()) {
                reads.forEach(each -> readIn.putIfAbsent(each, readOff));
            }
            return reads;
        }

        /** The copies the parts {@code from} turns on were read off. */
        private ModelOccurrences copiesOfThePartsOf(Proposition from) {
            Set<Spelling> keys = new HashSet<>();
            Pullback.Pulled.partsOf(from, keys);
            ModelOccurrences.Gathering copies = new ModelOccurrences.Gathering();
            byPart.forEach((key, those) -> {
                if (keys.contains(key)) {
                    copies.add(those);
                }
            });
            return copies.gathered();
        }

        /**
         * {@code reads} read of {@code elements}, but for each read a part of its own was told of:
         * what a statement reads through a name is said at a position, and is of the element the
         * name stood for.
         *
         * <p>Two alternatives that come to one once each says whose value it is of are one of
         * several things no more.
         */
        private List<Read> readThrough(List<Read> reads, ElementsNamed elements) {
            EachNodeOnce<Read, List<Read>> once = new EachNodeOnce<>();
            Function<List<Read>, List<Read>> each = these -> these.stream()
                    .flatMap(one -> once.known(one).stream()).toList();
            for (Read read : reads) {
                once.ofPartsFirst(read, one -> told.contains(one) ? List.of() : one.inside(),
                        one -> {
                            if (told.contains(one)) {
                                return List.of(one);
                            }
                            List<Read> made = elements.isEmpty() ? List.of(one) : switch (one) {
                                case Read.Demands(var demand, var _) ->
                                        List.of(new Read.Demands(demand, elements));
                                case Read.Narrows(TermPath at, CasesLeft cases, var _) ->
                                        List.of(new Read.Narrows(at, cases, elements));
                                case Read.OneOf several -> {
                                    List<List<Read>> ways = several.alternatives().stream()
                                            .map(each).distinct().toList();
                                    yield ways.size() == 1 ? ways.getFirst()
                                            : List.of(new Read.OneOf(ways, several.stated()));
                                }
                                case Read.Counted counted -> List.of(new Read.Counted(
                                        counted.statements().stream().map(statement ->
                                                new Read.Counted.Statement(statement.weight(),
                                                        each.apply(statement.holding()),
                                                        each.apply(statement.failing()))).toList(),
                                        counted.admitted(), counted.stated()));
                                case Read.Settled _, Read.Unread _ -> List.of(one);
                            };
                            told.addAll(made);
                            return made;
                        });
            }
            return each.apply(reads);
        }

        /** What this projection told, with every read it told nothing of read off the copy the
         *  code that states it stands in. */
        ReadOff told() {
            return new ReadOff(readIn, own);
        }
    }

    /** The copy of the model's code {@code leaf} was read off, where it was read off one. */
    private static Optional<ModelOccurrence> copyOf(Pullback.Leaf leaf) {
        ConstructOccurrence at = ACopyOfAnApplication.occurrenceOf(leaf.from().value());
        return at != null && at.isWritten() ? ModelOccurrence.statedAt(at) : Optional.empty();
    }

    /**
     * The copy of the model's code {@code condition} stands in, which is what a part of its
     * statement read off nothing else was read off — the copies both halves stand in, for a joined
     * one.
     */
    private static ModelOccurrences own(Condition condition) {
        return switch (condition) {
            case Condition.Joined joined -> own(joined.left()).and(own(joined.right()));
            case Condition.Compares one -> ModelOccurrence.statedAt(one.stands())
                    .map(ModelOccurrences::of).orElse(ModelOccurrences.NONE);
            case Condition.Truth truth -> {
                ConstructOccurrence at = ACopyOfAnApplication.occurrenceOf(truth.value());
                yield at != null && at.isWritten()
                        ? ModelOccurrence.statedAt(at).map(ModelOccurrences::of)
                                .orElse(ModelOccurrences.NONE)
                        : ModelOccurrences.NONE;
            }
        };
    }

    /** What {@code at} states, read as the one reading of it reads it, or null for a joined
     *  condition, whose statement is its halves'. */
    private static Pullback.Pulled pulledOf(Condition at, InputReading read) {
        return switch (at) {
            case Condition.Joined _ -> null;
            case Condition.Compares one ->
                    Pullback.ofAComparisonOnTheInput(one.comparison().stated(), one.reads(),
                            read).stated();
            case Condition.Truth truth -> Pullback.ofATruth(truth.value(), truth.reads(), read);
        };
    }

    /**
     * The parts {@code stated} is asked by, each asked by itself ({@link #askedAt}) and in the
     * order written, or none where it is not asked so.
     *
     * <p>A conjunction asks what each of its parts asks, in order ({@link #projected}), and
     * nothing besides. Each part's reads are made of that part, and what one projection keeps
     * across the parts is the same whichever part asks it: what some element meeting a statement
     * asks is kept by the statement, and which copies a read was read off is told of that read by
     * the statement it was made of. So what the conjunction asks at a condition is what each part
     * asks there, joined in order, and a reader may ask each part once. Where writing out its
     * counts changes the conjunction ({@link CountsWrittenOut#writesNothingOutOf}), it asks what it
     * is written out as, and is asked whole.
     */
    static Optional<List<Proposition>> askedPartByPart(Proposition stated) {
        return stated instanceof Proposition.All all && CountsWrittenOut.writesNothingOutOf(stated)
                ? Optional.of(all.parts()) : Optional.empty();
    }

    /**
     * What {@code stated} asks of a row, each thing put at {@code at} and read off the parts of
     * {@code at}'s statement it turns on — a proposition no condition of the shape states, such
     * as where a line of a statement of several decides.
     */
    static List<Stated> askedAt(Condition at, Proposition stated, InputReading read) {
        Projected made = projectedOff(pulledOf(at, read), stated, read, own(at));
        return made.reads().stream()
                .map(each -> new Stated(at, each, made.readOff())).toList();
    }

    /**
     * What a condition coming out {@code holding} asks of a row, one entry for each thing it asks,
     * each with the condition of the shape it was read off — the one a report about it is sent to.
     *
     * <p>A conjunction coming out the way that gives both halves asks both. The other way it says
     * one of two things, and that asks neither — {@code A && B} failing names no half that failed —
     * unless the source settles a half: one that always comes out this way settles the whole, and
     * one that never does leaves the other half as all that is said. Which nodes are conjunctions
     * is {@link Condition#of}'s answer, the one place a condition becomes a shape, and taken as it
     * gave it; and this is the one place what a conjunction asks is composed, so a way on to a
     * border and a predicate asked of each element read one connective one way.
     *
     * @param done what each condition asked coming out this way. A condition is one however often
     *             it is read ({@link Condition#of}), so a name used on both sides of a connective
     *             is the one condition held twice, and it asks what it asks once
     */
    static List<Stated> stated(Condition condition, InputReading read, boolean holding,
                               EachNodeOnce<Condition, List<Stated>> done) {
        return done.ofPartsFirst(condition, Condition::inside,
                each -> statedOfItsParts(each, read, holding, done));
    }

    /** What {@code condition} asks, with what the conditions inside it asked in {@code done}. */
    private static List<Stated> statedOfItsParts(Condition condition, InputReading read,
                                                 boolean holding,
                                                 EachNodeOnce<Condition, List<Stated>> done) {
        return switch (condition) {
            case Condition.Joined joined -> {
                List<Stated> left = done.known(joined.left());
                List<Stated> right = done.known(joined.right());
                if (joined.how().under(holding) == ConditionJoin.BOTH) {
                    yield List.copyOf(both(left, right));
                }
                // Each half an alternative, and each read off where that half was: the halves of
                // a condition may stand in two calls of a helper, and the one way a row takes is
                // along one of them.
                List<List<Stated>> halves = List.of(left, right);
                yield keptAlike(oneOf(halves, Stated::read,
                        (each, parts) -> new Stated(joined, each, ReadOff.joined(each, parts)),
                        Optional.of(holdingAs(statedBy(joined, read), holding))),
                        halves);
            }
            // What a comparison states, read as what it states: a size held against a number that
            // parts nought from every size above it asks what the container holding something
            // asks, and any other comparison is the relation it states.
            case Condition.Compares one -> {
                Pullback.Pulled pulled = pulledOf(one, read);
                yield statedOff(one, pulled, holding, read);
            }
            case Condition.Truth truth -> {
                Pullback.Pulled pulled = pulledOf(truth, read);
                yield statedOff(truth, pulled, holding, read);
            }
        };
    }

    /**
     * {@code made}, what one of {@code halves} came to, with what a half asking alike was read off
     * told of it too.
     *
     * <p>Where every half that could hold asks the same, the whole asks what one of them asks, and
     * that one stands for all of them: dropped with what it was read off, a condition asking the
     * same of two calls would name one of them.
     */
    private static List<Stated> keptAlike(List<Stated> made, List<List<Stated>> halves) {
        List<Read> asked = made.stream().map(Stated::read).toList();
        List<Stated> out = new ArrayList<>(made);
        for (List<Stated> half : halves) {
            if (half != made && half.stream().map(Stated::read).toList().equals(asked)) {
                for (int at = 0; at < out.size(); at++) {
                    Stated kept = out.get(at);
                    Stated other = half.get(at);
                    out.set(at, new Stated(kept.where(), kept.read(),
                            kept.readOff().alike(kept.read(), other.read(), other.readOff())));
                }
            }
        }
        return List.copyOf(out);
    }

    /** What {@code pulled}, the statement of {@code where}, coming out {@code holding} asks, each
     *  read off the parts it turns on. */
    private static List<Stated> statedOff(Condition where, Pullback.Pulled pulled,
                                          boolean holding, InputReading read) {
        Projected made = projectedOff(pulled, holdingAs(pulled.proposition(), holding), read,
                own(where));
        return made.reads().stream().map(each -> new Stated(where, each, made.readOff()))
                .toList();
    }

    /**
     * What {@code stated} asks of a row, and what each read of it was read off.
     *
     * @param reads   one entry for each thing it asks
     * @param readOff what each of them, and every read inside an alternative of one, was read off
     */
    record Projected(List<Read> reads, ReadOff readOff) {}

    /**
     * What {@code stated} — a statement {@code pulled} read, or one about what it read — asks of a
     * row, each read told the copies of the parts of {@code pulled} it is made of, and a read of a
     * part read off nothing else told {@code own}: the copy of the code that states it.
     *
     * <p>A part of a statement is read off another construct only on the way to what is compared
     * — the fork a value came out of in the call that worked it out — and is kept with that
     * construct ({@link Pullback.Leaf}). What the code itself states is no such part.
     */
    static Projected projectedOff(Pullback.Pulled pulled, Proposition stated, InputReading read,
                                  ModelOccurrences own) {
        Projection projection = Projection.over(pulled, stated, own);
        List<Read> reads = switch (CountsWrittenOut.outsideElementsOf(stated)) {
            case CountsWrittenOut.Written(Proposition written) ->
                    projected(written, read, projection);
            case CountsWrittenOut.PastAFigure(var figure) -> pastTheChoices(figure);
        };
        return new Projected(reads, projection.told());
    }

    /**
     * What {@code condition} coming out true states, whole, as the one reading of a truth reads it.
     *
     */
    static Proposition statedBy(Condition condition, InputReading read) {
        return switch (condition) {
            case Condition.Joined joined ->
                    Pullback.ofATruth(joined.value(), joined.reads(), read).proposition();
            case Condition.Compares one -> Pullback.ofAComparisonOnTheInput(
                    one.comparison().stated(),
                    one.reads(), read).stated().proposition();
            case Condition.Truth truth ->
                    Pullback.ofATruth(truth.value(), truth.reads(), read).proposition();
        };
    }

    /**
     * Whether {@link #regionAnswered} can be asked {@code stated} under {@code read}: every place
     * it is read off is one the reading holds a value at, and every other thing it reads is a
     * value a binding holds outside every application of a closure
     * ({@link PositionsAStatementReads#everyPlaceAndValueOf}).
     *
     * <p>A statement read where a closure is handed what an optional of the input holds is of a
     * place under that optional, which no reading of this behavior's input names: what such a
     * statement says holds on the runs it is said of, and no region of this input carries it.
     */
    static boolean placedInTheRegion(Proposition stated, InputReading read) {
        return PositionsAStatementReads.everyPlaceAndValueOf(stated)
                .map(subjects -> subjects.stream().allMatch(each ->
                        !(each instanceof ReadSubject.At(TermPath place))
                                || read.quantities().answersFor(new NumericTerm.ValueOf(place))))
                .orElse(false);
    }

    /**
     * What a run's working out every operator of a part asks of a row ({@code answers}, where
     * {@link Pullback#whereItsOperatorsAnswer} says it), as far as the numbers of places outside
     * a container say it.
     *
     * <p>Not the way's entries and not a condition: an operator answering is a fact about the run
     * and no statement of a row's values, so it is kept apart from what a condition coming out a
     * way asks, and no reader of that — a count, a composer — is handed it. What a region can
     * carry of it narrows the region and what it cannot is left out, which is wider and never
     * narrower than the rows that get through — and the places that is left tying together are
     * told apart from it, for a reader asking whether a number is free of what the run works out.
     *
     * <p><b>What a condition is asked of is what stood before it.</b> Whether the region carries a
     * condition, and whether the declarations already hold it, are asked of the region of
     * {@code read}, which is the declarations and nothing a run got past. What a run got past the
     * operator narrows is taken in afterwards ({@link Reachability.Reaching#gettingPast}), so that
     * what an operator asks is never held by what it was itself asked for.
     */
    static Answered regionAnswered(Proposition answers, InputReading read) {
        List<TakenConstraint> narrowing = new ArrayList<>();
        List<Tie> tied = new ArrayList<>();
        boolean unsaid = false;
        for (Read each : projected(answers, read)) {
            if (each instanceof Read.Settled(boolean thisWay)) {
                // An operator answering nowhere stops every run, which no place says.
                unsaid |= !thisWay;
                continue;
            }
            if (!(each instanceof Read.Demands(RowDemand.Relational(
                    TakenConstraint constraint), var _))) {
                // A condition no region carries is a stop, tied by the places it names where it
                // is made of relations and unsaid where it is not; it is never dropped.
                Optional<Set<TermPath>> named = placesOfRelations(each);
                if (named.isPresent()) {
                    tied.add(new Tie.Refusable(named.get(), each,
                            Pullback.WorkedOutWhere.ALWAYS));
                } else {
                    unsaid |= !heldOver(each, read.quantities().region());
                }
                continue;
            }
            // What every row the declarations leave meets is no stop and narrows nothing. What a
            // region carries is told, and what it cannot is tied; whether the way holds it is
            // asked where the way is known ({@link Reachability.Reaching#gettingPast}).
            if (heldOver(constraint, read.quantities().region())) {
                continue;
            }
            if (constraint.terms().stream().allMatch(DemandReading::ofValuesOutsideEveryContainer)
                    && theRegionCarries(constraint, read)) {
                narrowing.add(constraint);
            } else {
                tied.add(Tie.by(constraint));
            }
        }
        return new Answered(narrowing, tied, unsaid);
    }

    /** The places a disjunction of relations names, or none where any part of it is something
     *  else, which names no place a stop could be told by. */
    private static Optional<Set<TermPath>> placesOfRelations(Read each) {
        Set<TermPath> places = new LinkedHashSet<>();
        AtomicBoolean everyPart = new AtomicBoolean(true);
        Read.eachOnce(List.of(each), part -> {
            if (part instanceof Read.Demands(RowDemand.Relational(TakenConstraint constraint),
                    var _)) {
                places.addAll(RowDemand.placesReadOff(constraint.terms()));
            } else if (!(part instanceof Read.OneOf)) {
                everyPart.set(false);
            }
        });
        return everyPart.get() ? Optional.of(places) : Optional.empty();
    }

    /**
     * Whether every statement {@code answers} makes of the numbers of the input is one the
     * declarations already hold: asked of each as {@link #regionAnswered} asks whether a
     * statement ties or narrows anything. False where it makes none that can be read as such, which
     * does not say it is held.
     */
    static boolean heldByTheDeclarations(Proposition answers, InputReading read) {
        return heldBy(answers, read, read.quantities().region());
    }

    /**
     * The same of what {@code region} leaves, which is a region of the way to somewhere: every
     * statement {@code answers} makes of the numbers of the input holds of every row it leaves.
     * Asked of the way before the operator that makes the statement, never of what the run got
     * past it.
     */
    static boolean heldBy(Proposition answers, InputReading read, SearchRegion region) {
        List<Read> reads = projected(answers, read);
        return !reads.isEmpty() && eachHeldOver(reads, region, new EachNodeOnce<>());
    }

    private static boolean eachHeldOver(List<Read> reads, SearchRegion region,
                                        EachNodeOnce<Read, Boolean> once) {
        for (Read each : reads) {
            if (!heldOver(each, region, once)) {
                return false;
            }
        }
        return true;
    }

    /** Whether every row {@code region} leaves meets {@code each}: a relation it proves, or a
     *  disjunction of which some alternative it proves whole. */
    static boolean heldOver(Read each, SearchRegion region) {
        return heldOver(each, region, new EachNodeOnce<>());
    }

    private static boolean heldOver(Read each, SearchRegion region,
                                    EachNodeOnce<Read, Boolean> once) {
        Boolean known = once.known(each);
        return known != null ? known : once.keep(each, switch (each) {
            case Read.Settled(boolean thisWay) -> thisWay;
            case Read.Demands(RowDemand.Relational(TakenConstraint constraint), var _) ->
                    heldOver(constraint, region);
            case Read.OneOf oneOf -> {
                for (List<Read> alternative : oneOf.alternatives()) {
                    if (eachHeldOver(alternative, region, once)) {
                        yield true;
                    }
                }
                yield false;
            }
            default -> false;
        });
    }

    /**
     * Whether the region of {@code read} can take {@code constraint} in. A number the region holds
     * in a place is carried; a product of two is carried only where the region's algebra has a
     * line for it, and a constraint it cannot carry is not one the region is narrowed by.
     */
    private static boolean theRegionCarries(TakenConstraint constraint, InputReading read) {
        if (constraint.terms().stream().allMatch(term -> term instanceof NumericTerm.ValueOf)) {
            return true;
        }
        return constraint instanceof TakenConstraint.Affine(var form, var rel, var _)
                && read.quantities().region().assuming(form, rel)
                        instanceof SearchRegion.Assumption.Taken;
    }

    /**
     * Whether {@code term} is a value outside every container, a total of what a position holds
     * or of a run, or a product of such numbers. Not a length or a count, whose ties part what the
     * position holds and are not a line on the number.
     */
    private static boolean ofValuesOutsideEveryContainer(NumericTerm term) {
        return switch (term) {
            case NumericTerm.ValueOf value -> !value.position().insideAContainer();
            case NumericTerm.TakenOf taken -> taken.takenAs() instanceof TakenAs.TheSumOfWhatItHolds
                    && !taken.position().insideAContainer();
            case NumericTerm.TakenOver _ -> true;
            case NumericTerm.ProductOf product -> product.one().coefs().keySet().stream()
                    .allMatch(DemandReading::ofValuesOutsideEveryContainer)
                    && product.other().coefs().keySet().stream()
                    .allMatch(DemandReading::ofValuesOutsideEveryContainer);
            default -> false;
        };
    }

    /** Whether every row {@code region} leaves meets {@code constraint}, shown by the form's
     *  least and greatest value over the runs the region holds its numbers to, which is what an
     *  operator over {@code Date.year} of two dates answers wherever it cannot pass the ends of
     *  an {@code Int}. */
    static boolean heldOver(TakenConstraint constraint, SearchRegion region) {
        return constraint instanceof TakenConstraint.Affine(
                        LinearForm<NumericTerm> form, Rel rel, var _)
                && TakenConstraint.holdsOverTheRunsOf(form, rel, region);
    }

    /**
     * What ties places on the way to a comparison, of one of two kinds that are not one fact: a
     * statement the way makes of the numbers of several places ({@link Stating}), and the places
     * an operator nobody says where it answers may stop a run on ({@link Unsaid}). The first
     * relates the values of the places and says which they may be; the second relates nothing,
     * and says only that some run is stopped on some of their numbers. A reader that asks what a
     * tie states asks the first, and one that asks whether a run may be stopped there asks the
     * second, and a tie that is read as both is read as whichever its kind says.
     *
     * <p>A tie is equal to every tie of the same kind over the same places and, of the first, the
     * same statement, wherever it is worked out. It is not the site that works it out, and no
     * reader may take two equal ties to be one run: what is asked of a tie is what it states.
     */
    sealed interface Tie {

        /** The places the tie names, in the order they were met. */
        Set<TermPath> places();

        /** Where a run works the operator out, as the closures it is inside of say it. */
        Pullback.WorkedOutWhere where();

        /**
         * What the operator asks of a run, where that is known: a way that holds it whole
         * releases the tie ({@link Reachability.Reaching#gettingPast}). Nothing for a tie that
         * says only that some run stops there.
         */
        default Optional<Read> asked() {
            return Optional.empty();
        }

        /**
         * The tie a statement of numbers makes, between every place its numbers are read off
         * ({@link RowDemand#placesReadOff}).
         */
        static Tie by(TakenConstraint constraint) {
            return new Stating(RowDemand.placesReadOff(constraint.terms()), constraint,
                    Pullback.WorkedOutWhere.ALWAYS);
        }

        /** The tie of places an operator not said of may stop the run on. */
        static Tie between(Set<TermPath> places) {
            return between(places, Pullback.WorkedOutWhere.ALWAYS);
        }

        /** The same, of an operator a run works out where {@code where} says. */
        static Tie between(Set<TermPath> places, Pullback.WorkedOutWhere where) {
            return new Unsaid(places, where);
        }

        /**
         * What the way states of the numbers read off {@code places}.
         *
         * @param by    what is stated of their numbers
         * @param where where a run works the statement out
         */
        record Stating(Set<TermPath> places, TakenConstraint by, Pullback.WorkedOutWhere where)
                implements Tie {

            public Stating {
                places = Collections.unmodifiableSet(new LinkedHashSet<>(places));
            }

            @Override
            public Optional<Read> asked() {
                return Optional.of(new Read.Demands(new RowDemand.Relational(by)));
            }
        }

        /**
         * The places a condition the compiler states exactly may stop a run on, where it is no
         * single relation and no region carries it.
         *
         * @param read what the operator asks of a run, as it was read
         */
        record Refusable(Set<TermPath> places, Read read, Pullback.WorkedOutWhere where)
                implements Tie {

            public Refusable {
                places = Collections.unmodifiableSet(new LinkedHashSet<>(places));
            }

            @Override
            public Optional<Read> asked() {
                return Optional.of(read);
            }
        }

        /**
         * The places the numbers are of that an operator not said of may stop a run on, which is
         * all that is known of it.
         */
        record Unsaid(Set<TermPath> places, Pullback.WorkedOutWhere where) implements Tie {

            public Unsaid {
                places = Collections.unmodifiableSet(new LinkedHashSet<>(places));
            }
        }
    }

    /**
     * What a run's working out the operators of a part asks of a row.
     *
     * <p>What it narrows is of two kinds, told apart where it is asked and not worked out again
     * from what the relation works out: what the run to the relation narrows, which any statement
     * the way makes may be held beside; and what the relation's own working narrows, which the
     * reader of the relation tells of by the operations it works out
     * ({@link UndividedByARelation.Working}). {@link #narrowing} is both, for a region.
     *
     * @param onTheWay    what the operators of the run to the relation narrow: the numbers of
     *                    places outside a container, which a region carries
     * @param ofTheRelation what the operators of the relation itself narrow, as far as a region
     *                    carries it ({@link #ofTheRelationItself})
     * @param tied      the conditions of more than one place, or one a region cannot carry, and the
     *                  places of the numbers an operator not said may stop the run on: places the
     *                  run no longer leaves free of one another, which a reader that takes two
     *                  places to take any pair of values asks
     * @param unsaid    whether an operator not said may stop the run on something that is no
     *                  number of a place: no two places are then known free of one another
     * @param owed      the operators the run may stop at whose owner says where they answer, each
     *                  owed a proof that some run gets past it ({@link Pullback.StopObligation}):
     *                  until a reader shows that, the places it reads are as tied as those above
     * @param before    what the applications a run walking one element does not make work out
     *                  ({@link PriorApplications}): until a reader shows a run with none, as much
     *                  the run's as the above
     * @param relationStands where the relation is worked out, as the closures it stands inside
     *                  say: what a run needs to get to it. Nowhere in particular for what states
     *                  nothing of where the relation stands
     * @param atTheEnds those of {@link #narrowing} that operators put on a row where the number
     *                  they come to is one their type holds ({@link Pullback.OperatorsAnswer#atTheEnds}):
     *                  a run stops past one where the representation does, which is no line of the
     *                  model ({@link #withoutTheEnds}), and is still a run that stops
     */
    record Answered(List<TakenConstraint> onTheWay, List<TakenConstraint> ofTheRelation,
                    List<Tie> tied, boolean unsaid, List<Pullback.StopObligation> owed,
                    List<PriorApplications> before, Pullback.WorkedOutWhere relationStands,
                    List<TakenConstraint> atTheEnds) {

        static final Answered NOTHING = new Answered(List.of(), List.of(), false);

        Answered {
            onTheWay = List.copyOf(onTheWay);
            ofTheRelation = List.copyOf(ofTheRelation);
            tied = List.copyOf(tied);
            owed = List.copyOf(owed);
            before = List.copyOf(before);
            // Asked by hash: a run's reading is put together part by part, each part handing
            // this everything the parts before it narrowed, so going down the list for each one
            // of these would ask every pair of them again at every part.
            Set<TakenConstraint> narrowing = new HashSet<>(onTheWay);
            narrowing.addAll(ofTheRelation);
            atTheEnds = atTheEnds.stream().filter(narrowing::contains).distinct().toList();
        }

        /** What a run asks of a row, none of it at the ends of a representation. */
        Answered(List<TakenConstraint> onTheWay, List<TakenConstraint> ofTheRelation,
                 List<Tie> tied, boolean unsaid, List<Pullback.StopObligation> owed,
                 List<PriorApplications> before, Pullback.WorkedOutWhere relationStands) {
            this(onTheWay, ofTheRelation, tied, unsaid, owed, before, relationStands, List.of());
        }

        /** What a run asks of a row, and says nothing of where the relation stands. */
        Answered(List<TakenConstraint> onTheWay, List<TakenConstraint> ofTheRelation,
                 List<Tie> tied, boolean unsaid, List<Pullback.StopObligation> owed,
                 List<PriorApplications> before) {
            this(onTheWay, ofTheRelation, tied, unsaid, owed, before,
                    Pullback.WorkedOutWhere.ALWAYS);
        }

        /** This, with {@code ends} among what it narrows said to be put on it at the ends of a
         *  representation. */
        Answered atTheEndsOfARepresentation(List<TakenConstraint> ends) {
            List<TakenConstraint> all = new ArrayList<>(atTheEnds);
            all.addAll(ends);
            return new Answered(onTheWay, ofTheRelation, tied, unsaid, owed, before,
                    relationStands, all);
        }

        /**
         * This without what the run to the relation narrows at the ends of a representation
         * ({@link #atTheEnds}): what the model states of the rows that get to the relation, which
         * no end of a representation is part of.
         */
        Answered withoutTheEnds() {
            if (atTheEnds.isEmpty() || onTheWay.stream().noneMatch(atTheEnds::contains)) {
                return this;
            }
            return new Answered(onTheWay.stream().filter(each -> !atTheEnds.contains(each))
                    .toList(), ofTheRelation, tied, unsaid, owed, before, relationStands,
                    List.of());
        }

        /** What the run to a relation asks of a row, with what the applications before it work
         *  out. */
        Answered(List<TakenConstraint> narrowing, List<Tie> tied, boolean unsaid,
                 List<Pullback.StopObligation> owed, List<PriorApplications> before) {
            this(narrowing, List.of(), tied, unsaid, owed, before);
        }

        /** What a run asks of a row with no application before it. */
        Answered(List<TakenConstraint> narrowing, List<Tie> tied, boolean unsaid,
                 List<Pullback.StopObligation> owed) {
            this(narrowing, tied, unsaid, owed, List.of());
        }

        /** What a run asks of a row with nothing owed beside it. */
        Answered(List<TakenConstraint> narrowing, List<Tie> tied, boolean unsaid) {
            this(narrowing, tied, unsaid, List.of());
        }

        /** Everything the operators narrow, which a region carries: the run's, then the
         *  relation's own. */
        List<TakenConstraint> narrowing() {
            if (ofTheRelation.isEmpty()) {
                return onTheWay;
            }
            List<TakenConstraint> both = new ArrayList<>(onTheWay);
            both.addAll(ofTheRelation);
            return both;
        }

        /** The places each of {@code tied} names, and each owed operator reads — those the
         *  applications before work out among them. */
        List<Set<TermPath>> tiedOrOwed() {
            List<Set<TermPath>> out = new ArrayList<>(tied.stream().map(Tie::places).toList());
            owed.forEach(each -> out.add(each.places()));
            before.forEach(each -> out.addAll(each.workedOut().tiedOrOwed()));
            return out;
        }

        /** Whether the run may stop on something no place names, unsaid or owed — here or in the
         *  applications before. */
        boolean unsaidOrOwedOnWhatNoPlaceHolds() {
            return unsaid || owed.stream().anyMatch(Pullback.StopObligation::onWhatNoPlaceHolds)
                    || before.stream()
                            .anyMatch(each -> each.workedOut().unsaidOrOwedOnWhatNoPlaceHolds());
        }

        /** The same, where the relation is also worked out where {@code more} says. */
        Answered alsoNeedingToGetToTheRelation(Pullback.WorkedOutWhere more) {
            return new Answered(onTheWay, ofTheRelation, tied, unsaid, owed, before,
                    relationStands.and(more), atTheEnds);
        }

        /** This, with {@code prior} worked out by the applications before it. */
        Answered after(PriorApplications prior) {
            List<PriorApplications> all = new ArrayList<>(before);
            all.add(prior);
            return new Answered(onTheWay, ofTheRelation, tied, unsaid, owed, all, relationStands,
                    atTheEnds);
        }

        /** The same, without the statements of {@code met} among what the operators narrow; what
         *  the run is owed and what the applications before work out stay. */
        Answered without(Collection<TakenConstraint.Affine> met) {
            return new Answered(notAmong(onTheWay, met), notAmong(ofTheRelation, met), tied,
                    unsaid, owed, before, relationStands, atTheEnds);
        }

        /** Every container some tie or operator owed here, or among what the applications before
         *  work out, names as one an operator is worked out only where it or another of its set
         *  holds an entry. */
        Set<TermPath> containersAnOperatorIsWorkedOutInside() {
            Set<TermPath> out = new LinkedHashSet<>();
            tied.forEach(each -> out.addAll(each.where().containers()));
            owed.forEach(each -> out.addAll(each.where().containers()));
            before.forEach(each ->
                    out.addAll(each.workedOut().containersAnOperatorIsWorkedOutInside()));
            return out;
        }

        /** The same, without the ties and the operators owed that are worked out where
         *  {@code missed} says no run is, among what the applications before work out as well. */
        Answered withoutWhatIsWorkedOutWhere(Predicate<Pullback.WorkedOutWhere> missed) {
            return new Answered(onTheWay, ofTheRelation,
                    tied.stream().filter(each -> !missed.test(each.where())).toList(), unsaid,
                    owed.stream().filter(each -> !missed.test(each.where())).toList(),
                    before.stream().map(each -> new PriorApplications(each.walked(),
                            each.workedOut().withoutWhatIsWorkedOutWhere(missed))).toList(),
                    relationStands, atTheEnds);
        }

        /** The same, without the operators owed that {@code metBy} says a run got past: a proof
         *  that some run gets past one is what each of those was owed. */
        Answered withoutOwedThat(Predicate<Pullback.StopObligation> metBy) {
            return new Answered(onTheWay, ofTheRelation, tied, unsaid,
                    owed.stream().filter(each -> !metBy.test(each)).toList(), before,
                    relationStands, atTheEnds);
        }

        private static List<TakenConstraint> notAmong(List<TakenConstraint> narrowing,
                                                      Collection<TakenConstraint.Affine> met) {
            return narrowing.stream().filter(each ->
                    !(each instanceof TakenConstraint.Affine affine) || !met.contains(affine))
                    .toList();
        }

        /**
         * {@code declarations}, the rows the declarations leave, with what the run got past taken
         * in: the one region of the rows the run lets on, for every reader that goes back to the
         * declarations because the way's own region holds what it states and the reader asks
         * without. A reader that picks a region of its own and does not ask this one answers for
         * rows the run stopped on.
         *
         * <p>Where the run leaves no row the declarations are returned as they are: that nothing
         * arrives is the walk's to prove.
         */
        SearchRegion leaving(SearchRegion declarations) {
            if (onTheWay.isEmpty() && ofTheRelation.isEmpty()) {
                return declarations;
            }
            SearchRegion left = TakenConstraint.narrowedBy(narrowing(), declarations);
            return left.emptiness().isPresent() ? declarations : left;
        }

        /**
         * What the arithmetic of the comparison itself asks of a row, as far as a region carries
         * it without refusing the runs of the numbers it names.
         *
         * <p>A condition on several numbers makes each of them run as far as the others let it,
         * which a region says by not answering for the whole run of any: a sum of two numbers
         * that run to the ends of the type holds back only where the type ends, which the
         * relation reads as the arithmetic's line, and carrying it would leave every such sum
         * unread. So the numbers of the comparison alone are told when it binds inside the
         * declarations — every number it names is held at both ends, and some row of them
         * breaks it. The ties and the operators not said are the run's before the comparison,
         * and the comparison's are its relation's.
         */
        Answered ofTheRelationItself(SearchRegion declarations) {
            return new Answered(List.of(), narrowing().stream()
                    .filter(each -> each.terms().size() == 1
                            || bindsInsideTheDeclaredRuns(each, declarations))
                    .toList(), List.of(), false, List.of(), List.of(),
                    Pullback.WorkedOutWhere.ALWAYS, atTheEnds);
        }

        /**
         * Whether {@code each} is bound by the declarations alone: every number it names is held
         * at both ends, and some row of those runs breaks it.
         */
        private static boolean bindsInsideTheDeclaredRuns(TakenConstraint each,
                                                          SearchRegion declarations) {
            if (!(each instanceof TakenConstraint.Affine(var form, var rel, var _))) {
                return false;
            }
            boolean everyNumberIsHeld = form.coefs().keySet().stream().allMatch(term ->
                    term instanceof NumericTerm.FromOnePosition one
                            && declarations.wholeRunOf(one) != null
                            && declarations.wholeRunOf(one).min() != null
                            && declarations.wholeRunOf(one).max() != null);
            return everyNumberIsHeld
                    && !TakenConstraint.holdsOverTheRunsOf(form, rel, declarations);
        }

        /** What the operators not said of ({@link Pullback.OperatorsAnswer}) leave of a run, the
         *  part they were read in standing in {@code body}, where the names an owed operator is
         *  handed are bound. */
        static Answered leavingUnsaid(Pullback.OperatorsAnswer operators, Core body) {
            if (operators.leavesNothingUnsaid()
                    && operators.relationStands().equals(Pullback.WorkedOutWhere.ALWAYS)) {
                return NOTHING;
            }
            return new Answered(List.of(), List.of(),
                    IntStream.range(0, operators.unsaidAt().size())
                            .mapToObj(i -> Tie.between(operators.unsaidAt().get(i),
                                    operators.unsaidWhere().get(i)))
                            .toList(),
                    operators.unsaidElsewhere(),
                    operators.obligations().stream().map(each -> each.readIn(body)).toList(),
                    operators.afterTheFirst().stream().map(each ->
                            new PriorApplications(Optional.of(List.of(
                                    new PriorApplications.WalkedOver(each.container(),
                                            each.reads()))),
                                    leavingUnsaid(each.workedOut(), body)))
                            .toList(),
                    operators.relationStands());
        }

        /** This and {@code other}, both. */
        Answered and(Answered other) {
            List<TakenConstraint> onTheWayBoth = new ArrayList<>(onTheWay);
            onTheWayBoth.addAll(other.onTheWay);
            List<TakenConstraint> ofTheRelationBoth = new ArrayList<>(ofTheRelation);
            ofTheRelationBoth.addAll(other.ofTheRelation);
            List<Tie> places = new ArrayList<>(tied);
            places.addAll(other.tied);
            List<Pullback.StopObligation> both = new ArrayList<>(owed);
            both.addAll(other.owed);
            List<PriorApplications> priors = new ArrayList<>(before);
            priors.addAll(other.before);
            List<TakenConstraint> ends = new ArrayList<>(atTheEnds);
            ends.addAll(other.atTheEnds);
            return new Answered(onTheWayBoth, ofTheRelationBoth, places, unsaid || other.unsaid,
                    both, priors, relationStands.and(other.relationStands), ends);
        }
    }

    /**
     * What the applications of closures that a run walking one element of each container does not
     * make work out: those of a closure a comparison stands in before the one it is reached in,
     * and those of a walk's step after the first ({@link Pullback.AfterTheFirst}). The first runs
     * the closure's body whole, the comparison's own working out apart, and the call works out
     * what it does between them; the second runs the step on what the elements before it came to.
     *
     * <p>A run whose every walked container holds one element makes none: its one application of
     * each closure is the one the comparison is reached in, and the one a walk hands its seed. So
     * what they work out is owed only of a run that holds more, and a reader showing a run of one
     * owes nothing of it.
     *
     * <p>Equal only to itself, as an owed operator is.
     */
    static final class PriorApplications {

        private final Optional<List<WalkedOver>> walked;
        private final Answered workedOut;

        /**
         * @param walked    what each call applying one of the closures walks, as the names stand
         *                  there — or empty where some call is not shown to apply its closure to
         *                  its elements one after another from the first, so that no run is shown
         *                  to make none before
         * @param workedOut what those applications work out
         */
        PriorApplications(Optional<List<WalkedOver>> walked, Answered workedOut) {
            this.walked = walked.map(List::copyOf);
            this.workedOut = workedOut;
        }

        Optional<List<WalkedOver>> walked() {
            return walked;
        }

        Answered workedOut() {
            return workedOut;
        }

        /** A container a closure is applied over, with the names as they stand where it is. */
        record WalkedOver(Core container, InputReads reads) {}
    }


    /**
     * What two halves ask that both are asked: each thing once, in the order it is first asked.
     * A thing is one however many halves hold it, and a condition used on both sides of a
     * connective is held by both, so what it asks is not asked twice.
     */
    private static List<Stated> both(List<Stated> left, List<Stated> right) {
        List<Stated> out = new ArrayList<>(left);
        Set<Stated> asked = Collections.newSetFromMap(new IdentityHashMap<>());
        asked.addAll(left);
        for (Stated each : right) {
            if (asked.add(each)) {
                out.add(each);
            }
        }
        return out;
    }

    /**
     * What one of several things asks, each given as everything it asks — the one rule for a
     * disjunction, however it was written, so a condition written with {@code ||} and the same
     * condition written as a denied conjunction say the same.
     *
     * <p>Settled where one of them always comes out the way asked, and the one left where every
     * other never does — or where every other asks the same as it. Otherwise each that could be
     * what holds is one alternative ({@link Read.OneOf}); one that never comes out the way asked is
     * none.
     *
     * @param readOf  what an entry of a part is read as
     * @param asWhole an entry standing for what the whole asks, made of the parts given
     * @param stated  the statement the parts are the ways of, where one proposition says it
     */
    private static <T> List<T> oneOf(List<List<T>> parts, Function<T, Read> readOf,
                                     BiFunction<Read, List<List<T>>, T> asWhole,
                                     Optional<Proposition> stated) {
        List<List<Read>> open = new ArrayList<>();
        List<List<T>> openParts = new ArrayList<>();
        List<T> lastOpen = parts.getLast();
        for (List<T> part : parts) {
            List<Read> asked = part.stream().map(readOf).toList();
            switch (Settling.of(asked)) {
                case THIS_WAY -> {
                    return List.of(asWhole.apply(new Read.Settled(true), List.of(part)));
                }
                case NEVER -> { }
                case OPEN -> {
                    open.add(asked);
                    openParts.add(part);
                    lastOpen = part;
                }
            }
        }
        List<List<Read>> each = open.stream().distinct().toList();
        return each.size() <= 1 ? lastOpen
                : List.of(asWhole.apply(new Read.OneOf(each, stated), openParts));
    }

    /**
     * Whether what was read of a condition is settled for every row.
     *
     * <p>Never where something it asks never comes out the way asked, since all of it is asked at
     * once; the way asked where every part of it always does; and otherwise not settled.
     */
    private enum Settling {
        THIS_WAY, NEVER, OPEN;

        static Settling of(List<Read> read) {
            boolean every = true;
            for (Read each : read) {
                if (each instanceof Read.Settled(boolean thisWay)) {
                    if (!thisWay) {
                        return NEVER;
                    }
                } else {
                    every = false;
                }
            }
            return every ? THIS_WAY : OPEN;
        }
    }

    /**
     * What {@code stated} asks of a row, one entry for each thing it asks — a proposition no
     * condition of the shape states, such as where a line of a statement of several decides.
     */
    static List<Read> asked(Proposition stated, InputReading read) {
        return switch (CountsWrittenOut.of(stated)) {
            case CountsWrittenOut.Written(Proposition written) -> projected(written, read);
            case CountsWrittenOut.PastAFigure(var figure) -> pastTheChoices(figure);
        };
    }

    /**
     * What a statement holding a count of statements whose choices are not written out asks of a
     * row: nothing a row is written toward, past {@code figure}.
     *
     * <p>A count of statements inside the element of a container is asked as the choices of which
     * of them hold, every count in the statement written out together and held to one figure
     * ({@link CountsWrittenOut}); one outside it is asked as a count ({@link Read.Counted}).
     */
    private static List<Read> pastTheChoices(Figure.Budget figure) {
        return List.of(new Read.Unread(new WhyNotTaken.MoreChoicesThanAreWrittenOut(figure)));
    }

    /**
     * What an element of {@code count}'s container meeting what is counted asks: the reading a
     * condition that some element meets it comes to, read once.
     *
     * <p>Held to relations, as a region is narrowed by, where what is counted is no more than
     * relations about the element and the numbers beside it. Handed on, where it is no more than one
     * demand on another container about the element — some entry of it keyed by the element, or
     * some element of it the element's value. Neither, where it is a statement an element meets one
     * of several ways or by both at once. Every element meets what keeps none out, so that asks
     * nothing of it.
     */
    static AnElementMeeting anElementMeeting(Quantity.HowMany count, InputReading read) {
        if (count.everyElement()) {
            return new AnElementMeeting(Optional.of(List.of()), Optional.empty());
        }
        List<Read> reads = asked(count.someOfOneContainerMeets(), read);
        if (reads.size() != 1
                || !(reads.getFirst() instanceof Read.Demands(RowDemand.Exists exists, var _))) {
            return AnElementMeeting.UNREAD;
        }
        List<RowDemand.OfAnElement> way = theWayAnElementMeets(exists.ofAnElement(), read);
        if (way == null) {
            return AnElementMeeting.UNREAD;
        }
        // Relations of the element itself, as the reading states the way: what some element of
        // a container inside it is asked is no relation of the element, though a row written
        // alike writes it into every one of them.
        List<List<RowDemand.AskedOfAnElement>> asAsked = exists.ofAnElement().asAsked();
        Optional<List<TakenConstraint>> heldTo = asAsked.size() == 1
                ? relationsAlone(asAsked.getFirst()) : Optional.empty();
        Optional<RowDemand.WithinIt> handedOn =
                way.size() == 1 && way.getFirst() instanceof RowDemand.WithinIt within
                        ? Optional.of(within) : Optional.empty();
        return new AnElementMeeting(heldTo, handedOn);
    }

    /**
     * The one way an element meets {@code meets}, or null where it meets it several ways.
     *
     * <p>Two ways where every element of a container inside the element is to meet something: that
     * they do, or that the container holds none. The second is no other way of meeting it — a
     * container holding none is one every element of which meets anything — so the first is the
     * one way, and what it asks of the container is met by one holding none as by any other.
     */
    private static List<RowDemand.OfAnElement> theWayAnElementMeets(
            RowDemand.AnElementMeets meets, InputReading read) {
        List<List<RowDemand.OfAnElement>> ways = meets.ways();
        if (ways.size() == 1) {
            return ways.getFirst();
        }
        if (ways.size() != 2) {
            return null;
        }
        for (int each = 0; each < 2; each++) {
            List<RowDemand.OfAnElement> every = ways.get(each);
            if (every.size() == 1
                    && every.getFirst() instanceof RowDemand.WithinIt(TermPath container,
                            boolean some, var _)
                    && !some
                    && ways.get(1 - each).equals(List.of(sizeAgainst(container, read, false)))) {
                return every;
            }
        }
        return null;
    }

    /** What {@code way} asks, where it asks nothing but relations of the element itself. */
    private static Optional<List<TakenConstraint>> relationsAlone(
            List<RowDemand.AskedOfAnElement> way) {
        List<TakenConstraint> out = new ArrayList<>();
        for (RowDemand.AskedOfAnElement each : way) {
            if (!(each instanceof RowDemand.Relational(TakenConstraint relation))) {
                return Optional.empty();
            }
            out.add(relation);
        }
        return Optional.of(List.copyOf(out));
    }

    /**
     * The value at {@code at} being none of {@code cases}: one of the others its type divides into
     * ({@link Distinctions#ofType}), which no row is where there are none.
     *
     * <p>Read off the type that stands there and not off a position. A name the cases of a sum
     * share stands at one position under each case and at none of its own, and what its type
     * divides into is the same under every one of them — so the cases left are said of the name,
     * and a composer writes them under whichever case the row is.
     *
     * <p>A type stands there: the statement was read off a value at a position of the input, and
     * the reading of the input holds every position a condition names.
     */
    private static Read notOfItsCases(TermPath at, CasesLeft cases, InputReading read) {
        Type type = read.domain().typeAt(at.position(), read.rules());
        if (type == null) {
            throw new IllegalStateException("a statement of which case the value at `" + at
                    + "` is was read, and the reading of the input holds no type there");
        }
        List<Refinement> others = new ArrayList<>();
        Set<Refinement> named = Set.copyOf(cases.atoms());
        for (Case each : Distinctions.ofType(TypeView.shapeOf(type, read.rules().inners(),
                        read.rules().symbols(), read.rules().kinds(), read.rules().sums()),
                read.rules().symbols(), read.rules().kinds(), read.rules().sums())) {
            Refinement one = Refinement.of(each);
            if (one != null && !named.contains(one)) {
                others.add(one);
            }
        }
        CasesLeft left = CasesLeft.ofEach(others);
        return left == null ? new Read.Settled(false) : new Read.Narrows(at, left);
    }

    private static Proposition holdingAs(Proposition stated, boolean holding) {
        return holding ? stated : stated.denied();
    }

    /**
     * What a proposition asks of a row, one entry for each thing it asks.
     *
     * <p>Every part of a conjunction is asked; a disjunction is asked as {@link #oneOf} asks one
     * written with {@code ||}; a relation is asked where a region can carry it, and a truth where
     * it stands at a position. What some element meets, and what every element meets, are asked of the container
     * the elements are in ({@link #ofSomeElement}).
     */
    private static List<Read> projected(Proposition stated, InputReading read) {
        return projected(stated, read, Projection.unplaced());
    }

    /**
     * What a count of statements asks of a row: what each of its statements asks where it holds
     * and where it fails, and the counts admitted. No choice of which of them hold is made here;
     * the way a row takes through the count is found where the statements are judged together
     * ({@link WayToTheBorder#along}).
     */
    private static Read counted(Proposition.SoManyHold counted, InputReading read,
                                Projection projection) {
        // A count the weights alone settle is the same for every row, and is read as that: no
        // assignment of its statements is to be found, or any is.
        Boolean settled = Proposition.SoManyHold.settledByTheWeights(counted.weights(),
                counted.admitted());
        if (settled != null) {
            return new Read.Settled(settled);
        }
        List<Read.Counted.Statement> each = new ArrayList<>(counted.statements().size());
        for (int at = 0; at < counted.statements().size(); at++) {
            Proposition statement = counted.statements().get(at);
            BothWays asked = projection.bothWays.get(statement);
            if (asked == null) {
                asked = new BothWays(projected(statement, read, projection),
                        projected(statement.denied(), read, projection));
                projection.bothWays.put(statement, asked);
            }
            each.add(new Read.Counted.Statement(counted.weights().get(at), asked.holding(),
                    asked.failing()));
        }
        return new Read.Counted(each, counted.admitted(), counted);
    }

    /**
     * The same, with what some element meeting each statement already asked kept in
     * {@code projection} by the statement's key, and each read told there which copies it was
     * read off.
     *
     * <p>A count of statements outside the element of a container is read as it is
     * ({@link Read.Counted}); inside one, it is written out as the choices of which of them hold
     * ({@link CountsWrittenOut}), and every choice names each statement, holding or failing — so
     * one element statement is met once in every choice.
     *
     * <p>A read is told the parts of the statement it was made of, the parts first: what an
     * alternative or a conjunct asks was read off that part, and not off the whole the part is
     * in.
     */
    private static List<Read> projected(Proposition stated, InputReading read,
                                        Projection projection) {
        if (stated instanceof Proposition.SoManyHold count) {
            return projection.readOff(List.of(counted(count, read, projection)), stated);
        }
        List<Proposition> parts = switch (stated) {
            case Proposition.All all -> all.parts();
            case Proposition.Any any -> any.parts();
            case Proposition.WhereItAnswers where -> List.of(where.answers(), where.states());
            case Proposition.OnAnApplication applications -> applications.each();
            default -> null;
        };
        if (parts == null) {
            return projection.readOff(projectedAlone(stated, read, projection), stated);
        }
        // Read here and joined there, so that what stands on the stack for each join inside
        // another is this and not the locals of every kind there is.
        List<List<Read>> asked = new ArrayList<>(parts.size());
        for (Proposition part : parts) {
            asked.add(projected(part, read, projection));
        }
        return projection.readOff(joined(stated, asked, projection), stated);
    }

    /** What {@code stated}, a statement joining parts, asks where each part asks what
     *  {@code parts} says, in the order it keeps them. */
    private static List<Read> joined(Proposition stated, List<List<Read>> parts,
                                     Projection projection) {
        return switch (stated) {
            // What each part asks, joined in order and nothing besides: a conjunction is asked
            // part by part on that ({@link #askedPartByPart}). A row past a statement read where
            // an operation answers is one it answered at and came out this way at: both are asked.
            case Proposition.All _, Proposition.WhereItAnswers _ ->
                    parts.stream().flatMap(List::stream).toList();
            case Proposition.Any any -> projection.joinedAlike(oneOf(parts, each -> each,
                    (each, _) -> each, Optional.of(any)), parts);
            // One of several statements, which one turning on which application a run meets the
            // condition on: one alternative per statement that can hold, as a disjunction is. A
            // statement of an application no run makes is an alternative too many and never one
            // too few, so a row is held to none of them alone — and one that holds of every row
            // settles nothing, since the application may not be one a run makes.
            case Proposition.OnAnApplication applications -> {
                List<List<Read>> open = parts.stream()
                        .filter(asked -> Settling.of(asked) != Settling.NEVER).toList();
                yield switch ((int) open.stream().distinct().count()) {
                    case 0 -> List.of(new Read.Settled(false));
                    case 1 -> projection.joinedAlike(open.getFirst(), open);
                    default -> projection.joinedAlike(
                            List.of(new Read.OneOf(open, Optional.of(applications))), open);
                };
            }
            default -> throw new IllegalArgumentException("joins no parts: " + stated);
        };
    }

    /** What {@code stated}, which joins no parts and counts none, asks of a row. */
    private static List<Read> projectedAlone(Proposition stated, InputReading read,
                                             Projection projection) {
        Map<Spelling,List<Read>> met = projection.met;
        return switch (stated) {
            case Proposition.Always(boolean holds) -> List.of(new Read.Settled(holds));
            // A relation over anything an answer holds, a count of a list it holds among them, is
            // one a row writes no value toward. Asked once here and not of each kind of number a
            // relation weighs: a count over an answer's list is no number of the answer itself,
            // and asked by the kind it would be read as a count a row composes.
            case Proposition.Compared compared when Proposition.aboutAnAnswer(compared) ->
                    List.of(anAnswerARowStandsIn(compared));
            case Proposition.Compared compared -> List.of(RelationsAsked.of(read)
                    .of(compared, () -> ofARelation(compared, read)));
            case Proposition.Truth(DecisionSubject.AnInput(TermPath at, var _), boolean holds,
                                   var _) ->
                    List.of(new Read.Demands(new RowDemand.ATruth(at, holds)));
            case Proposition.Truth(DecisionSubject.AnAnswer _, boolean _, var _),
                 Proposition.InCases(DecisionSubject.AnAnswer _, var _, boolean _, var _),
                 Proposition.Present(DecisionSubject.AnAnswer _, boolean _, var _) ->
                    List.of(anAnswerARowStandsIn(stated));
            case Proposition.InCases(DecisionSubject.AnInput(TermPath at, var _), CasesLeft cases,
                                     boolean holds, var _) ->
                    List.of(holds ? new Read.Narrows(at, cases) : notOfItsCases(at, cases, read));
            // Holding a value or holding none is which of an optional's two carriers stands there.
            case Proposition.Present(DecisionSubject.AnInput(TermPath at, var _), boolean holds,
                                     var _) ->
                    List.of(new Read.Narrows(at,
                            CasesLeft.of(Refinement.of(new Case.Presence(holds)))));
            // A map's key being another position's value, or a value written, read at one element
            // of the map: the map holds an entry filed under it.
            case Proposition.SameValue same when keyOf(same) != null ->
                    ofAnEntryKeyedAs(keyOf(same), stated, read);
            // A part of an element being the value at a position outside it, both on an order: the
            // difference of the two held at nought, which a region places and a composer writes the
            // element toward as it does for any other relation between them.
            case Proposition.SameValue(DecisionSubject.AnInput(TermPath one, var _),
                                       Operand.At<DecisionSubject>(
                                               DecisionSubject.AnInput(TermPath other, var _)),
                                       boolean holds, var _)
                    when aPartOfAnElementAgainstAnotherPosition(one, other, read) ->
                    List.of(ofAFormOfTheInput(LinearForm.difference(
                            new NumericTerm.ValueOf(one), new NumericTerm.ValueOf(other)),
                            holds ? Rel.EQ : Rel.NE, read));
            // Two positions of the row being one value, or not, which is what a row writes at
            // them.
            case Proposition.SameValue(DecisionSubject.AnInput(TermPath one, var _),
                                       Operand.At<DecisionSubject>(
                                               DecisionSubject.AnInput(TermPath other, var _)),
                                       boolean holds, var _)
                    when RowDemand.OneValueAtBoth.of(one, other, holds) != null ->
                    List.of(new Read.Demands(RowDemand.OneValueAtBoth.of(one, other, holds)));
            case Proposition.SameValue _ ->
                    List.of(forTheRun(stated, RowDemand.NoComposer.TWO_SUBJECTS_ONE_VALUE));
            // A piece held to a language depends on the string it is a piece of, which the
            // proposition says.
            case Proposition.InTheStrings(
                    Proposition.InTheStrings.Strings.OfAPiece(var _, var parted), var _, var _,
                    var _) ->
                    List.of(forTheRun(stated, RowDemand.NoComposer.A_STRING_IN_A_LANGUAGE,
                            List.of(), parted));
            case Proposition.InTheStrings _ ->
                    List.of(forTheRun(stated, RowDemand.NoComposer.A_STRING_IN_A_LANGUAGE));
            case Proposition.StringInside _ ->
                    List.of(forTheRun(stated, RowDemand.NoComposer.A_STRING_INSIDE_ANOTHER));
            // The elements of a container are written alike, so the last of them is the last of
            // its value as well; that a later element holds the same value is two of them being
            // one, which no composer writes.
            case Proposition.LastToHold last -> List.of(last.holds() ? new Read.Settled(true)
                    : forTheRun(stated, RowDemand.NoComposer.TWO_SUBJECTS_ONE_VALUE));
            case Proposition.Unread unread -> List.of(new Read.Unread(
                    new WhyNotTaken.MeaningUnread(unread.why())));
            case Proposition.Carried carried -> throw carried.handedToAReader();
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.OnAnApplication _, Proposition.SoManyHold _ ->
                    throw new IllegalArgumentException("a join asks what its parts ask");
            case Proposition.OfTheWays ways -> projected(ways.written(), read, projection);
            // The elements of a container a dependency answered are what a row stands the
            // dependency in with and writes no value at, as the answer's own numbers are.
            case Proposition.Some some
                    when some.container() instanceof DecisionSubject.AnAnswer ->
                    List.of(anAnswerARowStandsIn(stated));
            case Proposition.Some some -> {
                List<Read> had = met.get(some.spelling());
                if (had == null) {
                    had = ofSomeElement(some, read, projection);
                    met.put(some.spelling(), had);
                }
                yield had;
            }
            // What the search asks of the node it starts at, where that settles it, or some node
            // further down settling it, which no row is written toward.
            case Proposition.SomeReachable reached -> {
                List<List<Read>> parts = List.of(
                        projected(reached.surely(true), read, projection),
                        List.of(new Read.Unread(new WhyNotTaken.OutsideDomain(
                                WhyNotTaken.DomainLimit.A_NODE_BELOW_WHAT_A_ROW_WRITES))));
                yield projection.joinedAlike(oneOf(parts, each -> each, (each, _) -> each,
                        Optional.of(reached)), parts);
            }
        };
    }

    /**
     * What some element of a container meeting something — or no element meeting it — asks of a
     * row.
     *
     * <p>No element meeting something is every element meeting its denial, so the two ways round
     * are two demands and not four. Neither is a relation a region can be narrowed by: a region
     * reads a term inside the elements as the value of one that is there, and what every element
     * meets is met by a container holding none ({@link RowDemand.ForAll}), while what some element
     * meets is met by one element and not the rest ({@link RowDemand.Exists}).
     *
     * <p>What the element is asked is said in the words an element is written in: a relation, a
     * truth or a case of a position inside it, and what a quantifier over a container inside it
     * asks of that container's elements, which are positions inside the element too. What every
     * element meets may be about what stands beside the element as well, since a container holding
     * none meets it whatever that part says, and that is the other way {@link RowDemand.ForAll}
     * is met.
     *
     * <p>Where the element may meet it several ways — one of several things it meets, or a
     * container inside it holding none where the rest of it is what every element of that
     * container meets — the ways stay inside the one demand ({@link RowDemand.AnElementMeets}).
     * Every element meeting one of several things is not every element meeting the same one of
     * them, so taken apart into one alternative per way, a row whose elements meet different ones
     * would be past the whole and along none of them. Only what a way asks of the row beside the
     * element — a part this reading could not state, or one only the run decides — parts the ways
     * into alternatives of the row, since that is no element's to meet.
     *
     * <p>The element is what stands at the container's elements — and of a map, at its keys as
     * well, since an entry is its key and its value.
     */
    private static List<Read> ofSomeElement(Proposition.Some some, InputReading read,
                                            Projection projection) {
        TermPath held = some.container().inputPosition();
        List<TermPath> element = elementOf(held);
        boolean everyElement = !some.holds();
        Proposition asked = everyElement ? some.ofTheElement().denied() : some.ofTheElement();
        List<Proposition> parts = asked instanceof Proposition.All all ? all.parts()
                : List.of(asked);
        List<List<AnElementsWay>> choices = new ArrayList<>();
        for (Proposition part : parts) {
            // What a container holding a value asks of an element is that it be that value, which
            // a composer writes into the container and no region narrows by. The element itself:
            // the key a map files it under being a value is no value the map holds.
            List<AnElementsWay> these = memberWays(part, held, element);
            choices.add(these != null ? these
                    : waysOf(projected(part, read, projection), element, everyElement, some,
                    read));
        }
        List<AnElementsWay> ways = AnElementsWay.eachWhole(choices, read);
        Optional<Quantity.HowMany> counted = countOf(some);
        return everyElement ? everyElementMeeting(held, ways, read, counted, Optional.of(some))
                : someElementMeeting(held, ways, read, counted, Optional.of(some));
    }

    /**
     * How many elements meet what {@code some} states of one, where that is a count a row can be
     * composed for: a statement read through, about the element.
     */
    private static Optional<Quantity.HowMany> countOf(Proposition.Some some) {
        Proposition statement = some.ofTheElement();
        return (statement.mayTurnOnAnElementOf(some.container())
                && !Proposition.leavesSomethingUnread(statement)
                && AStatementAtARow.askable(statement))
                ? Optional.ofNullable(Quantity.HowMany.of(new Quantity.Elements.OfOne(
                        some.container()), statement, Optional.empty()))
                : Optional.empty();
    }

    /**
     * How many times the ways an element may meet a statement have been walked, for a test holding
     * the readers of one input to walking the same parts once.
     *
     * <p>Counted rather than timed, for the reason {@link
     * souther.compiler.check.InvariantChecker#readingsMade} gives: what is held is that asking the
     * same parts again walks nothing, which is a shape and not a speed.
     */
    static long walksMade() {
        return AnElementsWay.WALKS.get();
    }

    /**
     * One way an element may meet what is asked of it: what it is asked, what is asked of the row
     * beside it, and whether no element meets it at all.
     *
     * @param ofTheElement what the element is asked
     * @param ofTheRow     what is asked of the row whichever element it is — a part about nothing
     *                     of the element, one this reading could not state, or one only the run
     *                     decides
     * @param never        whether something asked of the element is something no element meets
     */
    private record AnElementsWay(List<RowDemand.AskedOfAnElement> ofTheElement,
                                 List<Read> ofTheRow, boolean never) {

        static final AnElementsWay ASKING_NOTHING = new AnElementsWay(List.of(), List.of(), false);

        static final AnElementsWay NEVER = new AnElementsWay(List.of(), List.of(), true);

        AnElementsWay {
            ofTheElement = List.copyOf(ofTheElement);
            ofTheRow = List.copyOf(ofTheRow);
        }

        static AnElementsWay asking(RowDemand.AskedOfAnElement one) {
            return new AnElementsWay(List.of(one), List.of(), false);
        }

        static AnElementsWay asking(List<RowDemand.AskedOfAnElement> these) {
            return new AnElementsWay(these, List.of(), false);
        }

        static AnElementsWay ofTheRow(Read one) {
            return new AnElementsWay(List.of(), List.of(one), false);
        }

        /**
         * The ways a figure of this compiler's work left unlooked at, as one way of their own: the
         * row is asked something nothing here read, which is neither a way no element meets nor
         * one an element is composed for. Kept beside the ways that were looked at, so those are
         * composed for and a way past all of them is not said to be closed.
         */
        static AnElementsWay leftUnread() {
            return ofTheRow(new Read.Unread(WhyNotTaken.pastTheWaysRead()));
        }

        /**
         * Every way of taking one choice of each of {@code parts} together, each whole.
         *
         * <p>Any of them meeting is enough, whether some element is asked it or every element is:
         * a row along one way meets what all of them ask together. So the ways are made whole one
         * at a time and those made are kept however many are not, with {@link #leftUnread} beside
         * them where a figure stopped the making — what is kept is composed for, and what was not
         * looked at is said to be so rather than lost or taken as closed.
         *
         * <p>A way no element meets is not taken further: some element meeting it is no row's, and
         * every element meeting it is the container holding none, whatever else is asked beside
         * it. Which ways those are is proved and not guessed: what the declarations leave, which is
         * what every element holds, with what the way asks of the element taken in, left with
         * nothing ({@link WhatAnElementIsLeft}). A choice between relations of one number written
         * as a conjunction of disjunctions is, taken apart, mostly ways like that.
         *
         * <p>What is looked at is held to the figure — each way a choice of several opens — whether
         * or not it turns out closed, so a walk among closed ways stops where it is told to.
         */
        static List<AnElementsWay> eachWhole(List<List<AnElementsWay>> parts, InputReading read) {
            return read.settled(EachWhole.ASKED, new EachWhole(parts));
        }

        private static final AtomicLong WALKS = new AtomicLong();

        /**
         * The ways made whole out of {@code parts}.
         *
         * <p>What a walk makes is settled by the parts and by what the declarations leave every
         * element. And the same parts are walked many times: a choice between statements is read
         * wherever a statement it names is asked, and each of those readings walks it.
         */
        private record EachWhole(List<List<AnElementsWay>> parts) {

            static final ReadingQuestion<EachWhole, List<AnElementsWay>> ASKED =
                    new ReadingQuestion<>(EachWhole::workedOut);

            private List<AnElementsWay> workedOut(InputReading.Answering by) {
                return walkedWhole(parts, by.read());
            }
        }

        /** {@link #eachWhole}, worked out. */
        private static List<AnElementsWay> walkedWhole(List<List<AnElementsWay>> parts,
                                                       InputReading read) {
            WALKS.incrementAndGet();
            Set<AnElementsWay> open = new LinkedHashSet<>();
            int[] looked = {0};
            if (!walk(parts, 0, ASKING_NOTHING, WhatAnElementIsLeft.of(read.quantities().region()),
                    open, looked)) {
                open.add(leftUnread());
            }
            return open.isEmpty() ? List.of(NEVER) : List.copyOf(open);
        }

        /**
         * {@code so} taken one choice of each part from {@code at} on, each way made whole put in
         * {@code open}.
         *
         * @param left what the declarations leave an element with everything {@code so} asks of
         *             it taken in, carried down the walk so each choice takes in what it adds and
         *             no more
         * @return whether every way was looked at, which is false where the figure stopped it
         */
        private static boolean walk(List<List<AnElementsWay>> parts, int at, AnElementsWay so,
                                    WhatAnElementIsLeft left, Set<AnElementsWay> open,
                                    int[] looked) {
            int most = readings();
            if (at == parts.size()) {
                // A way kept is as many ways as rows written alike meet it in, each of which a
                // composer is handed: what is past the first is counted as a choice opening it.
                Optional<List<List<RowDemand.OfAnElement>>> alike =
                        RowDemand.writtenAlike(so.ofTheElement, most - looked[0] + 1);
                if (alike.isEmpty()) {
                    return false;
                }
                looked[0] += alike.get().size() - 1;
                open.add(so);
                return true;
            }
            List<AnElementsWay> choices = parts.get(at);
            // A part with one choice is taken and not chosen, so a long conjunction of single
            // relations costs nothing of the figure: what is counted is each way a choice opens.
            boolean aChoice = choices.size() > 1;
            for (AnElementsWay choice : choices) {
                if (aChoice) {
                    if (looked[0] == most) {
                        return false;
                    }
                    looked[0]++;
                }
                if (choice.never) {
                    continue;
                }
                Optional<WhatAnElementIsLeft> further = left.with(choice.ofTheElement);
                if (further.isEmpty()) {
                    continue;
                }
                if (!walk(parts, at + 1, so.with(choice), further.get(), open, looked)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * The ways of every one of {@code alternatives}, any of which is enough.
         *
         * <p>One no element meets is none of them, and only where every one is closed is the
         * whole. Those left open are held to the figure, and past it the rest are said to be
         * {@link #leftUnread} and not dropped: the ones kept are composed for all the same.
         */
        static List<AnElementsWay> oneOfEach(List<List<AnElementsWay>> alternatives) {
            int most = readings();
            Set<AnElementsWay> open = new LinkedHashSet<>();
            boolean someLeft = false;
            for (List<AnElementsWay> alternative : alternatives) {
                for (AnElementsWay way : alternative) {
                    if (way.never || open.contains(way)) {
                        continue;
                    }
                    if (open.size() == most) {
                        someLeft = true;
                        break;
                    }
                    open.add(way);
                }
            }
            if (someLeft) {
                open.add(leftUnread());
            }
            return open.isEmpty() ? List.of(NEVER) : List.copyOf(open);
        }

        /** This way and {@code choice} together; whether an element meets them is the walk's to
         *  ask ({@link #walk}). */
        private AnElementsWay with(AnElementsWay choice) {
            List<RowDemand.AskedOfAnElement> element = new ArrayList<>(ofTheElement);
            element.addAll(choice.ofTheElement);
            List<Read> row = new ArrayList<>(ofTheRow);
            row.addAll(choice.ofTheRow);
            return new AnElementsWay(element, row, false);
        }
    }

    /**
     * The ways an element may meet what {@code reads} asks of it, each part of it taken together
     * with every other.
     *
     * @param whole what the quantifier states, which is what a part only the run decides asks of
     *              the run
     */
    private static List<AnElementsWay> waysOf(List<Read> reads, List<TermPath> element,
                                              boolean everyElement, Proposition.Some whole,
                                              InputReading read) {
        return waysOf(reads, element, everyElement, whole, read, new EachNodeOnce<>());
    }

    /** The same, a read held in several alternatives asked once. */
    private static List<AnElementsWay> waysOf(List<Read> reads, List<TermPath> element,
                                              boolean everyElement, Proposition.Some whole,
                                              InputReading read,
                                              EachNodeOnce<Read, List<AnElementsWay>> once) {
        List<List<AnElementsWay>> choices = new ArrayList<>();
        for (Read each : reads) {
            choices.add(once.of(each,
                    _ -> choicesOf(each, element, everyElement, whole, read, once)));
        }
        return AnElementsWay.eachWhole(choices, read);
    }

    /**
     * The ways an element may meet what one entry asks.
     *
     * <p>What some element meets, the parts of it about nothing of the element hold of the row
     * whichever element it is, so those are what the row is asked like any other. What every
     * element meets is asked of the element whatever it is about, since a container holding none
     * meets all of it.
     */
    private static List<AnElementsWay> choicesOf(Read each, List<TermPath> element,
                                                 boolean everyElement, Proposition.Some whole,
                                                 InputReading read,
                                                 EachNodeOnce<Read, List<AnElementsWay>> once) {
        return switch (each) {
            case Read.Unread _ -> List.of(AnElementsWay.ofTheRow(each));
            // Met by every element whatever it is, which holds the element to nothing.
            case Read.Settled(boolean thisWay) ->
                    List.of(thisWay ? AnElementsWay.ASKING_NOTHING : AnElementsWay.NEVER);
            case Read.Demands(RowDemand.Relational relation, var _) ->
                    List.of(everyElement || aboutAny(relation, element)
                            ? AnElementsWay.asking(relation) : AnElementsWay.ofTheRow(each));
            case Read.Demands(RowDemand.ATruth truth, var _) ->
                    List.of(everyElement || inside(truth.at(), element)
                            ? AnElementsWay.asking(truth) : AnElementsWay.ofTheRow(each));
            case Read.Narrows(TermPath at, var cases, var _) -> everyElement || inside(at, element)
                    ? aCaseOfTheElement(at, cases, read)
                    : List.of(AnElementsWay.ofTheRow(each));
            // A quantifier over a container: what it asks of its own elements is asked of
            // positions inside the element, where the container is inside it.
            // Some element of it meeting one of several things is a way of the outer element for
            // each of them, exactly — each asked of an element of that container of its own, which
            // another quantifier over it may find in another element.
            case Read.Demands(RowDemand.Exists inner, var _) -> {
                if (!everyElement && !anyInside(inner.positions(), element)) {
                    yield List.of(AnElementsWay.ofTheRow(each));
                }
                List<AnElementsWay> out = new ArrayList<>();
                for (List<RowDemand.AskedOfAnElement> way : inner.ofAnElement().asAsked()) {
                    out.add(AnElementsWay.asking(
                            new RowDemand.SomeElementWithin(inner.container(), way)));
                }
                yield out;
            }
            // And every element of such a container meeting something is elements that meet it,
            // or the container holding none: two ways of the outer element, exactly, where what
            // it meets is one way. Where it is one of several, each element meets whichever, and
            // the ways stay one demand: a way of the outer element per way would be every element
            // meeting the same one, and an inner container holding one of each kind is along
            // none of them.
            case Read.Demands(RowDemand.ForAll inner, var _) -> {
                if (!everyElement && !anyInside(inner.positions(), element)) {
                    yield List.of(AnElementsWay.ofTheRow(each));
                }
                List<List<RowDemand.AskedOfAnElement>> ways = inner.ofEachElement().asAsked();
                if (ways.size() > 1) {
                    yield List.of(AnElementsWay.asking(new RowDemand.EveryElementWithin(
                            inner.container(), ways, inner.holdingNone())));
                }
                yield List.of(
                        AnElementsWay.asking(everyElementWithin(inner.container(), ways.getFirst())),
                        AnElementsWay.asking(inner.holdingNone()));
            }
            case Read.Demands(RowDemand.SoMany count, var _) ->
                    List.of(everyElement || anyInside(count.positions(), element)
                            ? AnElementsWay.ofTheRow(forTheRun(whole,
                                    RowDemand.NoComposer.A_COUNT_WITHIN_AN_ELEMENT))
                            : AnElementsWay.ofTheRow(each));
            // A remainder, asked of the row where its numbers are none of the element's. Of the
            // element's numbers it is no relation an element is written to meet here.
            case Read.Demands(RowDemand.OnARemainder remainder, var _) ->
                    List.of(everyElement || anyInside(remainder.positions(), element)
                            ? AnElementsWay.ofTheRow(forTheRun(whole,
                                    RowDemand.NoComposer.A_REMAINDER_OF_A_FORM))
                            : AnElementsWay.ofTheRow(each));
            // Two values being one, asked of the row where neither is inside the element. Inside
            // it, the element is written alike with every other and no value is written into it
            // from another position here.
            case Read.Demands(RowDemand.OneValueAtBoth both, var _) ->
                    List.of(everyElement || anyInside(both.positions(), element)
                            ? AnElementsWay.ofTheRow(forTheRun(whole,
                                    RowDemand.NoComposer.TWO_SUBJECTS_ONE_VALUE))
                            : AnElementsWay.ofTheRow(each));
            case Read.Demands(RowDemand.ForTheRun(var _, var why, var past, var parted, var _),
                              var _) ->
                    List.of(AnElementsWay.ofTheRow(forTheRun(whole, why, past, parted)));
            // Each way of each alternative: one alternative a figure stopped is said to be, and
            // the others are the ways they are.
            case Read.OneOf oneOf -> {
                List<List<AnElementsWay>> ofEach = new ArrayList<>();
                for (List<Read> alternative : oneOf.alternatives()) {
                    ofEach.add(waysOf(alternative, element, everyElement, whole, read, once));
                }
                yield AnElementsWay.oneOfEach(ofEach);
            }
            // A count of statements met by an element is written out as its choices before it is
            // read there, so this one is never reached by a reading of an element; were it, no
            // composer writes a row toward it.
            case Read.Counted _ -> List.of(AnElementsWay.ofTheRow(forTheRun(whole,
                    RowDemand.NoComposer.A_COUNT_WITHIN_AN_ELEMENT)));
        };
    }

    /**
     * The element's value at {@code at} being one of {@code cases}, as what the declarations leave
     * every element says: asked of the element where they leave it more than those — with the
     * places on its order the cases left out, as a narrowing on the way carries them — met by
     * every element where they leave it only those, and by none where they leave it none of them.
     */
    private static List<AnElementsWay> aCaseOfTheElement(TermPath at, CasesLeft cases,
                                                         InputReading read) {
        return List.of(switch (ReachingCuts.taking(at, cases, read)) {
            case DeclaredInput.Taking.Narrows(TermPath to) -> {
                List<RowDemand.AskedOfAnElement> asked = new ArrayList<>();
                asked.add(new RowDemand.InCases(to, read.domain().reach().crossings()));
                for (TakenConstraint.AwayFrom hole : ReachingCuts.onItsOrder(to, read)) {
                    asked.add(new RowDemand.Relational(hole));
                }
                yield AnElementsWay.asking(asked);
            }
            case DeclaredInput.Taking.Implied _ -> AnElementsWay.ASKING_NOTHING;
            case DeclaredInput.Taking.Excluded _ -> AnElementsWay.NEVER;
        });
    }

    /**
     * Whether {@code one} and {@code other} are two positions on an order, of which one stands
     * inside a container as a part of its element and not as the element itself, and the other
     * stands outside that container.
     *
     * <p>The element itself is what a container holds, which a composer writes into it
     * ({@link RowDemand.SameAs}); a part of it is a number of the element, like any other.
     */
    private static boolean aPartOfAnElementAgainstAnotherPosition(TermPath one, TermPath other,
                                                                  InputReading read) {
        if (!one.insideAContainer() || one.equals(one.containersHoldingIt().getLast().element())
                || other.insideAContainer() || one.mapOfTheKeys() != null
                || other.mapOfTheKeys() != null) {
            return false;
        }
        return onAnOrder(one, read) && onAnOrder(other, read);
    }

    private static boolean onAnOrder(TermPath at, InputReading read) {
        TermOrders orders = read.quantities().ordersOf(new NumericTerm.ValueOf(at));
        return orders != null && orders.observed() != null;
    }

    /**
     * What an entry of the map at {@code map} being filed under a key — or under another than it —
     * asks of a row: the map holds one, which is some element of it asked this.
     */
    private static List<Read> ofAnEntryKeyedAs(TermPath map, Proposition stated,
                                                InputReading read) {
        List<AnElementsWay> ways = memberWays(stated, map, elementOf(map));
        if (ways == null) {
            return List.of(forTheRun(stated, RowDemand.NoComposer.TWO_SUBJECTS_ONE_VALUE));
        }
        return someElementMeeting(map, ways, read, Optional.empty(), Optional.of(stated));
    }

    /**
     * The map a sameness is about the keys of: one of the two values it relates is a key of it and
     * the other is a value written or the value at a position outside it — or null where it is
     * not about a map's keys.
     */
    private static TermPath keyOf(Proposition.SameValue same) {
        if (!(same.one() instanceof DecisionSubject.AnInput(TermPath one, var _))) {
            return null;
        }
        Operand<TermPath> other = same.other().placedAs(DemandReading::positionOf);
        if (other == null) {
            return null;
        }
        TermPath at = other.place().orElse(null);
        TermPath map = one.mapOfTheKeys() != null ? one.mapOfTheKeys()
                : at == null ? null : at.mapOfTheKeys();
        TermPath outside = one.mapOfTheKeys() != null ? at : one;
        return map == null || (outside != null && outside.isAtOrUnder(map)) ? null : map;
    }

    /** The position {@code subject} stands at, or null where it is no value of the input. */
    private static TermPath positionOf(DecisionSubject subject) {
        return subject instanceof DecisionSubject.AnInput(TermPath at, var _) ? at : null;
    }

    /**
     * What an element of the container at {@code held} is asked where {@code part} says its
     * element, or its key where it is a map's, is the value at another position or a value
     * written — or null where {@code part} says no such thing.
     *
     * <p>A value written stands at no position, so nothing is read from the row for it: what a row
     * has to do is to hold that value, or not to, in the container.
     */
    private static List<AnElementsWay> memberWays(Proposition part, TermPath held,
                                                  List<TermPath> element) {
        if (!(part instanceof Proposition.SameValue(
                DecisionSubject.AnInput(TermPath one, var _), Operand<DecisionSubject> other,
                boolean holds, var _))) {
            return null;
        }
        Operand<TermPath> against = other.placedAs(DemandReading::positionOf);
        if (against == null) {
            return null;
        }
        if (one.equals(held.element())) {
            return List.of(AnElementsWay.asking(holds ? new RowDemand.SameAs(against)
                    : new RowDemand.DifferentFrom(against)));
        }
        // The key of an entry, whichever side of the sameness it is written on.
        TermPath key = held.key();
        Operand<TermPath> keyedAs = one.equals(key) ? against
                : against.place().filter(key::equals).isPresent() ? new Operand.At<>(one) : null;
        if (keyedAs == null || keyedAs.place().filter(at -> inside(at, element)).isPresent()) {
            return null;
        }
        return List.of(AnElementsWay.asking(holds ? new RowDemand.KeyedAs(keyedAs)
                : new RowDemand.NotKeyedAs(keyedAs)));
    }

    /**
     * What every element of the container at {@code container} is asked, as what is asked of
     * positions inside the element of the outer one: what names its own position as it is, and an
     * element being another position's value as that of the inner container.
     *
     * <p>What every element meets, each of them does, so it is asked of the positions inside them
     * as it stands — and what some element of a container further in is asked stays asked of an
     * element of its own ({@link RowDemand.SomeElementWithin}), whichever of them it is in.
     */
    private static List<RowDemand.AskedOfAnElement> everyElementWithin(
            TermPath container, List<RowDemand.AskedOfAnElement> asked) {
        List<RowDemand.AskedOfAnElement> out = new ArrayList<>();
        for (RowDemand.AskedOfAnElement each : asked) {
            switch (each) {
                case RowDemand.OfAnElement one -> out.add(switch (one) {
                    case RowDemand.SameAs _, RowDemand.DifferentFrom _, RowDemand.KeyedAs _,
                         RowDemand.NotKeyedAs _ -> new RowDemand.WithinIt(container, false, one);
                    case RowDemand.Relational _, RowDemand.ATruth _, RowDemand.InCases _,
                         RowDemand.WithinIt _ -> one;
                });
                case RowDemand.SomeElementWithin some -> out.add(some);
                case RowDemand.EveryElementWithin every -> out.add(every);
            }
        }
        return List.copyOf(out);
    }

    /**
     * Whether some way an element meets what is asked reads how many elements of a container
     * inside it meet something, which no composer writes toward as a condition of the element: the
     * elements of the outer container are chosen as a count of them is, each read whole.
     */
    private static boolean readsACountWithinTheElement(List<AnElementsWay> ways) {
        return ways.stream().anyMatch(way -> way.ofTheRow().stream().anyMatch(each ->
                each instanceof Read.Demands(RowDemand.ForTheRun(var _, var why, var _, var _,
                        var _), var _) && why == RowDemand.NoComposer.A_COUNT_WITHIN_AN_ELEMENT));
    }

    /** {@code counted} held against {@code level} as {@code met} says, as the whole demand. */
    private static List<Read> countedWhole(Quantity.HowMany counted, Rel met,
                                           ExactRatio level) {
        return List.of(new Read.Demands(new RowDemand.SoMany(counted, met, level,
                new LinearForm<>(ExactRatio.ZERO, Map.of()), AnElementMeeting.UNREAD)));
    }

    /**
     * What some element meeting one of {@code ways} asks of a row.
     *
     * <p>Some element meeting one of several things is some element meeting the first or some
     * meeting the second, so the ways that ask the row the same beside the element are one demand
     * with those ways inside it, and ways asking the row different things are alternatives of the
     * row. One no element meets is none of them, and where every one is that, no row is past it.
     *
     * @param counted how many elements meet the statement, which the demand is where it is the
     *                whole of it: one demand, asking nothing of the row beside the element
     * @param stated  the statement read, where one proposition says it
     */
    private static List<Read> someElementMeeting(TermPath held, List<AnElementsWay> ways,
                                                 InputReading read,
                                                 Optional<Quantity.HowMany> counted,
                                                 Optional<Proposition> stated) {
        if (counted.isPresent() && readsACountWithinTheElement(ways)) {
            return countedWhole(counted.get(), Rel.GE, ExactRatio.ONE);
        }
        RowDemand.Relational holdingOne = sizeAgainst(held, read, true);
        Map<List<Read>, List<List<RowDemand.AskedOfAnElement>>> byTheRow =
                new LinkedHashMap<>();
        Set<List<Read>> anyElement = new LinkedHashSet<>();
        for (AnElementsWay way : ways) {
            if (way.never()) {
                continue;
            }
            // The value is written into the container as an element of its own, so an element
            // that is to be it and to meet something besides is no element a composer writes.
            if (stated.isPresent() && way.ofTheElement().size() > 1
                    && way.ofTheElement().stream().anyMatch(each -> each instanceof RowDemand.SameAs)) {
                return List.of(forTheRun(stated.get(), RowDemand.NoComposer.TWO_SUBJECTS_ONE_VALUE));
            }
            List<List<RowDemand.AskedOfAnElement>> these =
                    byTheRow.computeIfAbsent(way.ofTheRow(), _ -> new ArrayList<>());
            // An element meeting nothing this reading could state is any element, and the
            // container holding one is all that is left to ask.
            if (way.ofTheElement().isEmpty()) {
                anyElement.add(way.ofTheRow());
            } else {
                these.add(way.ofTheElement());
            }
        }
        if (byTheRow.isEmpty()) {
            return List.of(new Read.Settled(false));
        }
        boolean whole = byTheRow.size() == 1 && byTheRow.containsKey(List.of());
        List<List<Read>> alternatives = new ArrayList<>();
        byTheRow.forEach((ofTheRow, ofTheElement) -> {
            List<Read> out = new ArrayList<>(ofTheRow);
            out.add(new Read.Demands(anyElement.contains(ofTheRow) ? holdingOne
                    : new RowDemand.Exists(held, new RowDemand.AnElementMeets(ofTheElement),
                            holdingOne, whole ? counted : Optional.empty())));
            alternatives.add(List.copyOf(out));
        });
        return oneOf(alternatives, each -> each, (each, _) -> each, stated);
    }

    /**
     * What every element meeting one of {@code ways} asks of a row.
     *
     * <p>One demand, each element along whichever of the ways it meets — the ways that ask
     * nothing of the row beside the element. A way that does ask the row something is no
     * element's to meet: the row meeting it and every element meeting that way or one of the
     * others is enough, so it is an alternative of the row, beside every element meeting one of
     * the rest. A way no element meets is none of them, and where every one is that, the container
     * holds none and nothing else is asked of an element that is not there.
     *
     * @param counted how many elements meet the statement whose denial every element is to meet,
     *                which the demand is where it is the whole of it
     * @param stated  the statement read, where one proposition says it
     */
    private static List<Read> everyElementMeeting(TermPath held, List<AnElementsWay> ways,
                                                  InputReading read,
                                                  Optional<Quantity.HowMany> counted,
                                                  Optional<Proposition> stated) {
        if (counted.isPresent() && readsACountWithinTheElement(ways)) {
            return countedWhole(counted.get(), Rel.EQ, ExactRatio.ZERO);
        }
        RowDemand.Relational holdingNone = sizeAgainst(held, read, false);
        List<List<RowDemand.AskedOfAnElement>> ofTheElement = new ArrayList<>();
        List<AnElementsWay> withTheRow = new ArrayList<>();
        for (AnElementsWay way : ways) {
            if (way.never()) {
                continue;
            }
            if (!way.ofTheRow().isEmpty()) {
                withTheRow.add(way);
            } else if (way.ofTheElement().isEmpty()) {
                // Every element meeting what every element meets, whatever the container holds.
                return List.of(new Read.Settled(true));
            } else {
                ofTheElement.add(way.ofTheElement());
            }
        }
        if (ofTheElement.isEmpty() && withTheRow.isEmpty()) {
            return List.of(new Read.Demands(holdingNone));
        }
        List<List<Read>> alternatives = new ArrayList<>();
        if (!ofTheElement.isEmpty()) {
            alternatives.add(List.of(new Read.Demands(new RowDemand.ForAll(held,
                    new RowDemand.AnElementMeets(ofTheElement), holdingNone,
                    withTheRow.isEmpty() ? counted : Optional.empty()))));
        }
        for (AnElementsWay way : withTheRow) {
            List<Read> out = new ArrayList<>(way.ofTheRow());
            if (!way.ofTheElement().isEmpty()) {
                List<List<RowDemand.AskedOfAnElement>> these = new ArrayList<>(ofTheElement);
                these.add(way.ofTheElement());
                out.add(new Read.Demands(new RowDemand.ForAll(held,
                        new RowDemand.AnElementMeets(these), holdingNone, Optional.empty())));
            }
            alternatives.add(List.copyOf(out));
        }
        return alternatives.size() == 1 ? alternatives.getFirst()
                : oneOf(alternatives, each -> each, (each, _) -> each, stated);
    }

    /**
     * Where an element of the container at {@code held} stands: at its elements, and at its keys —
     * which only a map has, so of anything else nothing stands there.
     */
    private static List<TermPath> elementOf(TermPath held) {
        return List.of(held.element(), held.key());
    }

    /** Whether {@code at} stands inside the element. */
    private static boolean inside(TermPath at, List<TermPath> element) {
        return element.stream().anyMatch(at::isAtOrUnder);
    }

    /** Whether some of {@code positions} stands inside the element. */
    private static boolean anyInside(Set<TermPath> positions, List<TermPath> element) {
        return positions.stream().anyMatch(each -> inside(each, element));
    }

    /** Whether some term {@code relation} is over stands inside the element. */
    private static boolean aboutAny(RowDemand.Relational relation, List<TermPath> element) {
        return relation.constraint().terms().stream().anyMatch(term ->
                element.stream().anyMatch(term.subjectPath()::isAtOrUnder));
    }

    /** How many the container at {@code held} holds, as the term that names it, or null where its
     *  type measures none. */
    private static NumericTerm.TakenOf sizeOf(TermPath held, InputReading read) {
        Type container = read.domain().typeAt(held, read.rules());
        ValueName.Stdlib size = container == null ? null
                : NumericMeasures.takenOf(container, read.rules().inners());
        return size == null ? null : NumericTerm.TakenOf.asItStands(size, held, container,
                read.rules().inners(), read.rules().symbols());
    }

    /**
     * That the container at {@code held} holds at least one, or none, as its size against one or
     * against nought.
     *
     * <p>The size is the one that counts what a value of the container's type holds
     * ({@link NumericMeasures#takenOf}), and there always is one. A statement about some element
     * of a container is read off a container standing at a position of the input, every type a
     * container can be measures how many it holds, and the reading of the input holds every
     * position a condition names — so a container whose size this cannot say is the reading
     * contradicting what it read, and is said as that.
     */
    private static RowDemand.Relational sizeAgainst(TermPath held, InputReading read,
                                                    boolean atLeastOne) {
        NumericTerm.TakenOf count = sizeOf(held, read);
        if (count == null) {
            throw new IllegalStateException("a statement about the elements of `" + held
                    + "` was read, and the reading of the input measures no size of it: "
                    + read.domain().typeAt(held, read.rules()));
        }
        // `count - 1 >= 0`, or `count <= 0`.
        LinearForm<NumericTerm> form = atLeastOne
                ? LinearForm.<NumericTerm>atomMinusConstant(count, ExactRatio.ONE)
                : LinearForm.<NumericTerm>atom(count);
        Rel rel = atLeastOne ? Rel.GE : Rel.LE;
        return switch (read.quantities().region().assuming(form, rel)) {
            case SearchRegion.Assumption.Taken _ ->
                    new RowDemand.Relational(new TakenConstraint.Affine(form, rel));
            case SearchRegion.Assumption.Refused(var why) -> throw new IllegalStateException(
                    "how many `" + held + "` holds is a count, and a region refused it: " + why);
        };
    }

    /**
     * What a relation coming out the way it does asks of a row, where a region can carry it.
     *
     * <p>Whether a region can carry it is asked of a region rather than decided from the shape of
     * the form. That a reading reached the end of a comparison is a fact about the arithmetic's
     * reading; whether the values it is over stand on anything a region measures them on is the
     * region's, and the two are not each other — a difference between two positions holding records
     * is read perfectly and is a distance on nothing.
     *
     * <p>A relation on an order is a bound where the relation says where the run stops and a hole
     * where it does not, which are two shapes and not one with a flag: an end moves where a chooser
     * looks, and a hole leaves the run where it was and takes one value out of it.
     */
    private static Read ofARelation(Proposition.Compared compared, InputReading read) {
        Rel proposition = compared.relation().proposition();
        Rel met = proposition.whenHolding(compared.holds());
        return switch (compared.relation()) {
            // How many elements meet a statement against a number, which is no number a row
            // writes and is composed for: the count is held against the one number the form
            // weighs it against, and its weight is above nought, as a relation's first weight is.
            case Relation.Affine affine
                    when AStatementAtARow.countIn(affine) instanceof Quantity.HowMany count
                    && AStatementAtARow.askable(count) -> {
                ExactRatio weight = affine.form().coefs().values().iterator().next();
                yield affine.form().constant().negated().dividedBy(weight)
                        instanceof ExactAnswer.Held<ExactRatio>(ExactRatio level)
                        ? new Read.Demands(new RowDemand.SoMany(count, met, level,
                                new LinearForm<>(ExactRatio.ZERO, Map.of()),
                                anElementMeeting(count, read)))
                        : forTheRun(compared, RowDemand.NoComposer.A_COUNT_AGAINST_A_NUMBER_NOT_HELD);
            }
            // The same count with numbers of the input added to it. Scaled to weigh the count by
            // one, so what a row is asked for is the count and the form it is to come to together
            // and not a count against a number that is not yet there.
            case Relation.Affine affine when countAndNumbers(affine, read) != null ->
                    soManyAgainstNumbers(compared, affine, met, read);
            // What a division leaves of a form of numbers a row writes, alone against a number:
            // the remainders that meet it, which a composer places a value of the form at.
            case Relation.Affine affine
                    when onARemainderAlone(affine, met, read) instanceof RowDemand.OnARemainder on ->
                    new Read.Demands(on);
            // How many elements meet statements against one another and how many the container
            // holds. The run decides it, and a row is composed for the counts with the relation
            // holding of the elements it is chosen with.
            case Relation.Affine affine
                    when composedOf(affine, compared.holds(), read)
                            instanceof RowDemand.ForTheRun.ComposedAs composed ->
                    new Read.Demands(new RowDemand.ForTheRun(compared,
                            RowDemand.NoComposer.A_COUNT_OF_ELEMENTS, List.of(), Optional.empty(),
                            Optional.of(composed)));
            case Relation.Affine(LinearForm<Quantity> form, Rel _) -> {
                LinearForm<NumericTerm> against = WhatTheDeclarationsLeave.ofTheInput(form);
                if (against == null) {
                    yield overNoRowNumber(compared, form);
                }
                yield ofAFormOfTheInput(against, met, read);
            }
            case Relation.Ordered(DecisionAtom.OfTheInput(NumericTerm.FromOnePosition term, var _),
                                  var at, Rel _) ->
                    new Read.Demands(new RowDemand.Relational(TakenConstraint.Ordered.isABound(met)
                            ? new TakenConstraint.Ordered(term, at, met)
                            : new TakenConstraint.AwayFrom(term, at)));
            case Relation.Ordered _ ->
                    forTheRun(compared, RowDemand.NoComposer.AN_ORDER_OF_NO_ONE_POSITION);
        };
    }

    /**
     * What {@code against} coming out {@code met} asks of a row, where it is a form over numbers of
     * the input: a relation a region places, or two values the row writes where they stand on no
     * order the region measures.
     */
    private static Read ofAFormOfTheInput(LinearForm<NumericTerm> against, Rel met,
                                          InputReading read) {
        return switch (read.quantities().region().assuming(against, met)) {
            case SearchRegion.Assumption.Taken _ -> new Read.Demands(
                    new RowDemand.Relational(new TakenConstraint.Affine(against, met)));
            // Two values on no order held equal or unequal, which is what a row writes
            // and not a relation a region places. Held one above the other, they are a
            // distance on nothing, and the region's word for why is what is said.
            case SearchRegion.Assumption.Refused(var why) -> {
                RowDemand.OneValueAtBoth both = oneValueAtBoth(against, met);
                yield both != null ? new Read.Demands(both) : new Read.Unread(whyDeclined(why));
            }
        };
    }

    /**
     * The count {@code affine} weighs beside numbers of the input, or null where it is no such
     * relation: one count a row is composed for, and nothing but numbers a row writes at one place
     * each beside it.
     */
    private static Quantity.HowMany countAndNumbers(Relation.Affine affine, InputReading read) {
        if (affine.form().coefs().size() < 2) {
            return null;
        }
        Quantity.HowMany count = null;
        for (Quantity each : affine.form().coefs().keySet()) {
            if (each instanceof Quantity.HowMany counted && count == null) {
                count = counted;
            } else if (each instanceof DecisionAtom.OfTheInput(NumericTerm term, var _)
                    && term.atOnePosition() != null) {
                TermOrders orders = read.quantities().ordersOf(term);
                if (orders == null || orders.observed() == null || orders.answered() == null
                        || !orders.answered().counts()) {
                    return null;
                }
            } else {
                return null;
            }
        }
        return (count != null && AStatementAtARow.askable(count)) ? count : null;
    }

    /**
     * That so many elements of a container meet a statement, with numbers of the input added to
     * the count, as what a row is asked: the relation scaled to weigh the count by one, turned over
     * where that takes a negative.
     */
    private static Read soManyAgainstNumbers(Proposition.Compared compared,
                                             Relation.Affine affine, Rel met, InputReading read) {
        Quantity.HowMany count = countAndNumbers(affine, read);
        if (!(affine.form().weighingOne(count, met)
                instanceof ExactAnswer.Held<LinearForm.Stated<Quantity>>(var one))) {
            return forTheRun(compared, RowDemand.NoComposer.A_COUNT_AGAINST_A_NUMBER_NOT_HELD);
        }
        Map<NumericTerm, ExactRatio> added = new LinkedHashMap<>();
        one.form().coefs().forEach((quantity, by) -> {
            if (quantity instanceof DecisionAtom.OfTheInput(NumericTerm term, var _)) {
                added.put(term, by);
            }
        });
        return new Read.Demands(new RowDemand.SoMany(count,
                one.rel(), one.form().constant().negated(),
                new LinearForm<>(ExactRatio.ZERO, added),
                anElementMeeting(count, read)));
    }

    /**
     * The remainders {@code affine} coming out {@code met} leaves, where it holds what a division
     * leaves of a form against a number and nothing else — or null where it is no such relation,
     * where a number of the form is none a row writes at one place and counts, or where no
     * remainder meets it ({@link RowDemand.OnARemainder#meeting}).
     */
    private static RowDemand.OnARemainder onARemainderAlone(Relation.Affine affine, Rel met,
                                                            InputReading read) {
        if (!(affine.form().loneAtom() instanceof Quantity.RemainderOfADividend remainder)
                || !(remainder.overTheInput() instanceof LinearForm<NumericTerm> dividend)
                || !(dividend.constant().floor() instanceof ExactAnswer.Held<?>)) {
            return null;
        }
        for (NumericTerm term : dividend.coefs().keySet()) {
            TermOrders orders = read.quantities().ordersOf(term);
            if (term.atOnePosition() == null || orders == null || orders.answered() == null
                    || !orders.answered().counts()) {
                return null;
            }
        }
        WholeNumberRuns leaves = RowDemand.OnARemainder.meeting(affine, met);
        return leaves == null || leaves.isNone() ? null
                : new RowDemand.OnARemainder(remainder, leaves);
    }

    /**
     * How many elements of one container meet statements, against one another and how many the
     * container holds, where {@code affine} is a relation among nothing else — or null where it
     * is none, or where a count in it is of a statement a row is not composed for.
     *
     * <p>The size is no number a row writes beside the counts: it is how many elements the
     * container is composed with, which composing the counts settles together with them, so held as
     * a number of the input it would be asked of the very thing it is composed with
     * ({@link AggregateRelation}). Each count is asked at every number; the relation is what holds
     * them to one another.
     */
    private static RowDemand.ForTheRun.ComposedAs composedOf(Relation.Affine affine,
                                                              boolean holds, InputReading read) {
        AggregateRelation relation = AggregateRelation.in(affine, holds, at -> sizeOf(at, read));
        if (relation == null) {
            return null;
        }
        List<RowDemand.SoMany> counts = new ArrayList<>();
        for (Quantity.HowMany each : relation.counts().keySet()) {
            counts.add(new RowDemand.SoMany(each, Rel.GE, ExactRatio.ZERO,
                    new LinearForm<>(ExactRatio.ZERO, Map.of()), anElementMeeting(each, read)));
        }
        return new RowDemand.ForTheRun.ComposedAs(relation, counts);
    }

    /**
     * What a relation over {@code form}, which is over some number no row writes, asks of a row.
     *
     * <p>What a dependency answered is no number a row writes, and is said as that. Otherwise the
     * relation is asked of the run: a value the body works out, or how many elements meet
     * something, is a number a row comes to and not one it writes, and only the count has a
     * composer at all — for a count alone against a number, which this is not.
     */
    private static Read overNoRowNumber(Proposition.Compared compared, LinearForm<Quantity> form) {
        boolean counted = false;
        boolean overElements = false;
        boolean remainder = false;
        boolean remainderByAnInput = false;
        boolean product = false;
        boolean answered = false;
        List<WhyUnread> past = new ArrayList<>();
        for (Quantity atom : form.coefs().keySet()) {
            switch (atom) {
                case DecisionAtom.OfAnAnswer _, DecisionAtom.TakenOfAnAnswer _,
                     DecisionAtom.ComputedOverAnAnswer _ -> {
                    return anAnswerARowStandsIn(compared);
                }
                case Quantity.HowMany count when count.countsSomeMeeting() -> counted = true;
                case Quantity.HowManyHold _ -> counted = true;
                case Quantity.HowMany _, Quantity.HowManyDifferentBelow _, Quantity.SumOver _,
                     Quantity.CodePointsOfAPiece _ -> overElements = true;
                case Quantity.RemainderOfADividend _ -> remainder = true;
                case Quantity.RemainderByAnInput _ -> remainderByAnInput = true;
                case Quantity.ProductOfTwo _ -> product = true;
                case Quantity.OfABinding bound -> bound.madeOf().ifPresent(past::add);
                case Quantity.OfACall call -> call.madeOf().ifPresent(past::add);
                case Quantity.WhatAnOperationAnswers _, Quantity.APieceOf _,
                     Quantity.ThePieceAt _, Quantity.IsAmongThePieces _ -> answered = true;
                case DecisionAtom.OfTheInput _ -> { }
                case Quantity.HowManyCarried carried -> throw carried.reachedAReader();
                case Quantity.TheKeptTotal kept -> throw kept.reachedAReader();
            }
        }
        if (answered) {
            return forTheRun(compared, RowDemand.NoComposer.A_VALUE_AN_OPERATION_ANSWERS);
        }
        if (overElements) {
            return forTheRun(compared, RowDemand.NoComposer.A_NUMBER_OVER_ELEMENTS);
        }
        if (remainder) {
            return forTheRun(compared, RowDemand.NoComposer.A_REMAINDER_OF_A_FORM);
        }
        if (remainderByAnInput) {
            return forTheRun(compared, RowDemand.NoComposer.A_REMAINDER_BY_AN_INPUT);
        }
        if (product) {
            return forTheRun(compared, RowDemand.NoComposer.A_PRODUCT_OF_TWO_NUMBERS);
        }
        return counted ? forTheRun(compared, RowDemand.NoComposer.A_COUNT_OF_ELEMENTS)
                : forTheRun(compared, RowDemand.NoComposer.A_VALUE_THE_BODY_WORKS_OUT, past);
    }

    /**
     * {@code form met 0} as the values at two positions being one, or not — where the form weighs
     * the value at one position by one and the value at another by minus one, adds nothing, and is
     * held equal or unequal; null for any other.
     */
    private static RowDemand.OneValueAtBoth oneValueAtBoth(LinearForm<NumericTerm> form, Rel met) {
        if ((met != Rel.EQ && met != Rel.NE) || form.constant().signum() != 0
                || form.coefs().size() != 2) {
            return null;
        }
        List<TermPath> at = new ArrayList<>();
        ExactRatio sum = ExactRatio.ZERO;
        for (Map.Entry<NumericTerm, ExactRatio> each : form.coefs().entrySet()) {
            if (!(each.getKey() instanceof NumericTerm.ValueOf(TermPath position))
                    || each.getValue().abs().compareTo(ExactRatio.ONE) != 0
                    || !(sum.plus(each.getValue()) instanceof ExactAnswer.Held<ExactRatio>(
                            ExactRatio added))) {
                return null;
            }
            at.add(position);
            sum = added;
        }
        return sum.signum() == 0
                ? RowDemand.OneValueAtBoth.of(at.get(0), at.get(1), met == Rel.EQ) : null;
    }

    /** What a relation over a quantity the region measures on no order is left for. */
    static final WhyNotTaken ON_NO_ORDER =
            new WhyNotTaken.OutsideDomain(WhyNotTaken.DomainLimit.A_QUANTITY_ON_NO_ORDER);

    /**
     * A region's refusal in the words an account of the way is written in.
     *
     * <p>Two vocabularies because they answer to two readers. What a region says is about its own
     * algebra and names the term it has no order for; what an account of the way says is what an
     * author is to make of a condition that narrowed nothing. Written as one, either the region
     * would be naming conditions or the report would be reading terms.
     */
    private static WhyNotTaken whyDeclined(SearchRegion.Refusal why) {
        return switch (why) {
            case SearchRegion.Refusal.NoOrderUnderATerm _ -> ON_NO_ORDER;
        };
    }
}
