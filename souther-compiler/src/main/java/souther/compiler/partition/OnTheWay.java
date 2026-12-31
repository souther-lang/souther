package souther.compiler.partition;

import souther.compiler.collect.EachNodeOnce;
import souther.compiler.collect.EachPairOnce;
import souther.compiler.core.EnteredArm;
import souther.compiler.identity.DecidedByTheRest;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.NameReach;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.WhyNotTaken;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One condition on the way to a comparison, and what became of it.
 *
 * <p>Both halves, because a region says nothing about how it was arrived at. What the walk took in
 * is what a composer builds a row to meet, and a region carries the part of that it can say; what
 * the walk could not take in is why the search may be looking over rows that never arrive. Kept as
 * one sequence in the order the walk met them, so that a reader asking either question asks the
 * same list — split into two at the seam, "nothing stood on the way" and "everything on the way was
 * taken in" come out as the same empty answer, which is the reading a report cannot make and the
 * one an author needs.
 *
 * <p><b>Every condition is one of these, and which is not a choice about the shape it was written
 * in.</b> A condition either lands in a vocabulary a search can compose against — the arithmetic's
 * ({@link TakenIn}) or the positions' ({@link Narrowed}) — or its answer is the same for every row
 * ({@link Settled}), or it is {@link Declined}. What a search composes against is one list either
 * way: what a condition taken in asks of a row is {@link RowDemand}'s answer and not another arm
 * here. So a fork this reading learns to walk later widens what a search can reach and can never
 * quietly leave a condition off: a reader that cannot state one says so here, and a row composed
 * under a declined condition is a row that may not arrive rather than a row nothing knew about.
 *
 * <p>And a condition the source settles is not one this reading could not state. That it asks
 * nothing of a row, or that no row comes out of it this way, is what it says — and read as declined,
 * a way past one would be reported as a way this compiler fell short on, and a way no row takes as
 * one a row was owed for.
 *
 * <p>Collected where the condition is met and never worked out afterwards from where a comparison
 * sits, which is the rule {@link souther.compiler.reach.PathDecision} is written to as well.
 */
public sealed interface OnTheWay {

    /**
     * Each of {@code entries}, and each condition inside an alternative of one or a statement of a
     * count, given to {@code visit} once, in the order it is first met: the condition, then what is
     * inside it.
     *
     * <p>The one walk down the conditions of a way, for every reader that wants each of them and
     * not each way to it. A condition used on two sides of a connective is one object held in two
     * places, and conditions made through a name used twice are two to the depth of the chain, so a
     * reader that goes down them itself pays for every way. A reader whose answer for a condition
     * differs by where it stands is not one that wants each of them, and goes down the way as the
     * walk of its owner does ({@link WayToTheBorder#along}).
     *
     * @param met    the conditions already met, which are not visited again; kept by identity
     * @param inside which of the conditions met are gone down into
     */
    static void eachOnce(List<OnTheWay> entries, Set<OnTheWay> met, Consumer<OnTheWay> visit,
                         Predicate<OnTheWay> inside) {
        EachNodeOnce.visit(entries, met, each -> inside.test(each) ? each.inside() : List.of(),
                visit);
    }

    /**
     * The conditions this holds, in the lists it holds them in: each alternative of one of several
     * ways, and what each statement counted asks on either side; none for any other.
     *
     * <p>The one place that says where a condition is inside another. Not {@link #alternatives},
     * which a narrowing has as well: those are the cases it leaves, each made afresh as a narrowing
     * to that case, and state nothing the narrowing did not.
     */
    default List<List<OnTheWay>> inside() {
        return List.of();
    }

    /** Whether two conditions are equal, each pair inside them compared once ({@link
     *  EachPairOnce}). */
    private static boolean alike(OnTheWay one, OnTheWay other) {
        return EachPairOnce.alike(one, other, OnTheWay::inside, (mine, theirs) -> switch (mine) {
            case OneOf each -> theirs instanceof OneOf that && each.hash == that.hash
                    && each.condition.equals(that.condition)
                    && Objects.equals(each.anchor, that.anchor)
                    && each.stated.equals(that.stated);
            case Counted each -> theirs instanceof Counted that && each.hash == that.hash
                    && each.condition.equals(that.condition)
                    && Objects.equals(each.anchor, that.anchor)
                    && each.weights().equals(that.weights())
                    && each.admitted.equals(that.admitted) && each.stated.equals(that.stated);
            case Narrowed _, Declined _, TakenIn _, Settled _ -> mine.equals(theirs);
        });
    }

    /** {@link #eachOnce(List, Set, Consumer, Predicate)} going down into every condition. */
    static void eachOnce(List<OnTheWay> entries, Set<OnTheWay> met, Consumer<OnTheWay> visit) {
        eachOnce(entries, met, visit, _ -> true);
    }

    /** {@link #eachOnce(List, Set, Consumer)} with no condition met yet. */
    static void eachOnce(List<OnTheWay> entries, Consumer<OnTheWay> visit) {
        eachOnce(entries, Collections.newSetFromMap(new IdentityHashMap<>()), visit);
    }

    /**
     * Which question a report about it asks for its place.
     *
     * <p>An anchor and not a place. A location held here reaches whoever reads a finding, so a
     * helper whose conditions move — saying the same thing — would move every answer about them;
     * what is held is which question to put, and the place is worked out where a sentence is
     * written.
     */
    ConditionReportAnchor anchor();

    /**
     * The ways a row past this may take, each as what it asks; empty where every row past it is
     * asked the one thing.
     *
     * <p>What a composer looks along and not what the way states. A row is one value, so a row
     * past a condition leaving it one of several things is past one of them, and composed against
     * them all at once it is composed against less than any one of them asks
     * ({@link WayToTheBorder#along}).
     */
    default List<List<OnTheWay>> alternatives() {
        return List.of();
    }

    /** Whether {@link #alternatives} is not empty, asked without making them. */
    default boolean ofSeveralWays() {
        return false;
    }

    /**
     * Whether a row past this is along one of several ways that the walk of the way finds, which
     * are the alternatives of a condition of several ways, and for a count the assignments of its
     * statements ({@link CountedWays}).
     */
    default boolean splitsTheWay() {
        return ofSeveralWays();
    }

    /**
     * A condition a search can compose a row against, and what it came to.
     *
     * <p>The demand is what says which condition this is. Two of them asking one thing of a row are
     * one thing to compose against, and nothing here needs to tell them apart.
     *
     * <p>What it asks is {@link RowDemand}'s answer and not a second arm here. A rule over numbers,
     * a rule over a carrier's own values and whatever a composer learns to build next are all
     * conditions a row has to pass, and a reader asking what the way took in asks one list.
     *
     * <p>And which elements the names in the condition stood for. The demand is said at
     * positions, and two names for two elements of one container are one position, so two
     * entries alike but for the names are two conditions until the way is put together
     * ({@link ElementsOnTheWay}).
     *
     * <p><b>A record holding its hash, where {@link OneOf} is a class for its.</b> An entry is taken
     * apart by what it holds at far more places than a choice is, by patterns that name the demand
     * inside it, and a class would leave each of those to ask for the parts one at a time. So the
     * hash is a component the rest decides, and nothing that reads an entry for what it is reads
     * it: it is no part of what an entry is written as, and a pattern passes over it.
     *
     * @param hash worked out from the rest when it is made, whatever is handed in: an entry is a
     *             member of the sets a way is compared by and is asked for its hash at every
     *             lookup in them, and what it is made of is a tree of records down to where the
     *             condition was written
     */
    record TakenIn(ConditionReportAnchor anchor, RowDemand.OfACondition demand,
                   NamedElements named, @DecidedByTheRest int hash) implements OnTheWay {

        public TakenIn {
            Objects.requireNonNull(named, "the elements a condition was read of, or none");
            // Folded as the record folds its components, so the entry hashes as it always has.
            hash = (31 * Objects.hashCode(anchor) + Objects.hashCode(demand)) * 31
                    + named.hashCode();
        }

        public TakenIn(ConditionReportAnchor anchor, RowDemand.OfACondition demand,
                       NamedElements named) {
            this(anchor, demand, named, 0);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        /** Written as the three things it is, and not the hash beside them. */
        @Override
        public String toString() {
            return "TakenIn[anchor=" + anchor + ", demand=" + demand + ", named=" + named + "]";
        }

        /** Whether {@code other} states this where it is written, through whichever copy of the
         *  code either was read: equal, but for which element of a run each is of. */
        boolean statesAs(OnTheWay other) {
            return other instanceof TakenIn that && anchor.equals(that.anchor)
                    && demand.equals(that.demand)
                    && named.ofNoOneElement().equals(that.named.ofNoOneElement());
        }

        /** This, which {@code same} states on another way: of its element where {@code inTheOther}
         *  has that stand for the element {@code same} is of, or for none yet, and otherwise of
         *  none. */
        TakenIn asOneWith(TakenIn same, Map<OneValue, OneValue> inTheOther) {
            OneValue there = same.named.ofARun();
            return named.ofARun() != null && there != null && there.equals(
                    inTheOther.computeIfAbsent(named.ofARun(), _ -> there))
                    ? this : new TakenIn(anchor, demand, named.ofNoOneElement());
        }

        /** Whether {@code follows} is a remainder that follows from this, among others the same
         *  condition states ({@link RowDemand.OnARemainder#from}). */
        boolean isStatedFor(OnTheWay follows) {
            return follows instanceof TakenIn(var at, RowDemand.OnARemainder remainder, var _,
                    var _) && anchor.equals(at) && demand instanceof RowDemand.ForTheRun run
                    && remainder.from().contains(run);
        }

        /**
         * What a composer is asked of a row for this: each count it writes a row toward where the
         * demand has some beside the run's ({@link RowDemand.ForTheRun#composedAs}), and this as it
         * is otherwise.
         */
        public List<TakenIn> forComposing() {
            if (demand instanceof RowDemand.ForTheRun(var _, var _, var _, var _,
                    Optional<RowDemand.ForTheRun.ComposedAs> composedAs) && composedAs.isPresent()) {
                return composedAs.get().counts().stream()
                        .map(count -> new TakenIn(anchor, count, named)).toList();
            }
            return List.of(this);
        }

        /** The rest compared, the hash first: two entries that differ almost always differ in
         *  it. */
        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof TakenIn that && hash == that.hash
                    && Objects.equals(anchor, that.anchor) && Objects.equals(demand, that.demand)
                    && named.equals(that.named));
        }
    }

    /**
     * A condition that says which values a position is one of, as the position it narrows.
     *
     * <p>What a fork on a sum states. Reaching the arm is the scrutinee having turned out to be the
     * case the arm selects, and that is a narrowing of the position the scrutinee is at — which is
     * a thing a row can be composed to be, while "this arm was taken" is not.
     *
     * <p>The narrowed position and not the pair it is made of. What has to hold of the parameter
     * for such a position to exist in it is {@link #requirements()}, read off the position, which
     * is where every other reader of a narrowing asks; carried as a position and a refinement side
     * by side, this would be the one place that splits them its own way.
     *
     * <p><b>Or a name the cases of a sum share, narrowed.</b> {@code r.q.flag} is readable on a
     * value of {@code Q} and stands under whichever case the value turns out to be, so a fork on it
     * narrows the value at the name, and that is a requirement under each case rather than at any
     * one position. The crossings are what says where the name stands once a case is chosen, and
     * they are what makes the requirement move there ({@link Requirements}); at an ordinary
     * position there are none.
     *
     * <p>The position is what says which condition this is, the way a cut does for the one above.
     *
     * <p><b>And what the same narrowing says on the position's own order, where it has one.</b> The
     * cases of an enumeration are places on the order its declaration writes, so a value that
     * turned out to be {@code Low} or {@code Mid} is a value away from {@code High} — one fact said
     * in the second vocabulary, which a region can carry and a requirement cannot. Read off the
     * position when the entry is made and not here, because which order a position stands on is
     * the reading's answer.
     *
     * @param position   the scrutinee's position with the arm's case narrowed onto it
     * @param crossings  where the names {@code position} steps through stand once the sum above
     *                   each is one of its cases; only the ones some name of it crosses are kept
     * @param onItsOrder the places of its order the narrowing leaves out, one hole each; empty
     *                   where the position stands on no enumeration's order
     * @param named      which elements the names in the scrutinee stood for, as a
     *                   {@link TakenIn} keeps them
     */
    record Narrowed(ConditionReportAnchor anchor, TermPath position,
                    List<NameReach.Crossing> crossings,
                    List<TakenConstraint.AwayFrom> onItsOrder, NamedElements named)
            implements OnTheWay {

        public Narrowed {
            Objects.requireNonNull(named, "the elements a condition was read of, or none");
            if (position == null || !position.narrowsWhatItReaches()) {
                throw new IllegalArgumentException(
                        "a narrowing on the way is a position read as one of its cases: " + position);
            }
            crossings = Requirements.of(position, crossings).crossings();
            onItsOrder = List.copyOf(onItsOrder);
        }

        /** What has to hold of the parameter for a row to be past this narrowing. */
        public Requirements requirements() {
            return Requirements.of(position, crossings);
        }

        /**
         * Each case the narrowing leaves, as a narrowing to that case alone, where it leaves
         * several.
         *
         * <p>A row is built as one case. Composed against several, it is built as whatever the
         * declaration puts at the position, and that may be a case the narrowing leaves out — a row
         * that does not take the way. Composed along each, it is built as a case the narrowing
         * leaves, and the first that takes the way is one of the cases the arm wrote.
         *
         * <p>What each says on the position's order is what the narrowing whole says. The case
         * each one leaves is what its requirement says, and the region a row is looked for over is
         * allowed to hold more than the rows that take the way.
         */
        @Override
        public List<List<OnTheWay>> alternatives() {
            if (!ofSeveralWays()) {
                return List.of();
            }
            List<List<OnTheWay>> out = new ArrayList<>();
            for (Refinement each : position.narrowing().atoms()) {
                out.add(List.of(new Narrowed(anchor,
                        position.refine(CasesLeft.of(each)), crossings,
                        onItsOrder, named)));
            }
            return List.copyOf(out);
        }

        @Override
        public boolean ofSeveralWays() {
            return position.narrowing().only() == null;
        }
    }

    /**
     * A condition whose answer is the same for every row, and whether that answer is the way the
     * walk went.
     *
     * <p>Two facts about the model and neither a demand nor a decline. Coming out this way for
     * every row, it asks nothing of one — a composer has nothing to build against and nothing was
     * left unstated. Coming out the other way for every row, no row takes the way past it, which is
     * {@link Reachability.NothingComesOutThatWay}: a border down it is one nothing reaches, and a
     * search composing for it would be looking for a row that does not exist.
     *
     * <p>Named, for the reason {@link Declined} is: what this carries beside the anchor is one bit,
     * and two conditions settled the same way are not one condition.
     *
     * @param condition which condition of the reading is settled
     * @param thisWay   whether every row brings it out the way the walk went
     */
    record Settled(ConditionOccurrence condition, ConditionReportAnchor anchor, boolean thisWay)
            implements OnTheWay {

        public Settled {
            if (condition == null) {
                throw new IllegalArgumentException(
                        "a condition the source settles is some condition the reading met");
            }
            // Named and placed as {@link Declined} is, and held to the same: the anchor and the
            // name are one answer said twice.
            if (anchor instanceof ConditionReportAnchor.WhereTheReadingMetIt(
                    String _, ConditionOccurrence anchored) && !condition.equals(anchored)) {
                throw new IllegalArgumentException("a condition settled here is reported here: "
                        + condition + " reported at " + anchored);
            }
        }
    }

    /**
     * A condition that came out one of several ways a row can take: past it, a row met everything
     * on one of {@code alternatives}.
     *
     * <p>Narrows nothing on its own, since no one alternative is what every arriving row met. What
     * each alternative asks is a way of its own ({@link Reachability#of}), and a row is
     * looked for along each of them; nothing reaches past the condition only where nothing reaches
     * along any of them.
     *
     * <p>And the statement the alternatives are the ways of, where one proposition says it. Where
     * the ways are more than are looked along, a composer holding the statement whole composes a
     * row against all of them at once instead of along none ({@link Generator}).
     *
     * <p><b>A class and not a record, for its hash.</b> An alternative holds conditions that are
     * one of several things themselves, so the value is a tree as deep as the conditions inside
     * one another, and it is a key wherever a way files what put it there
     * ({@link SaidOnTheWay}). Worked out from the parts each time it is asked, the hash walks the
     * whole tree at every filing; worked out once, it is the one a record would give.
     */
    final class OneOf implements OnTheWay {

        private final ConditionOccurrence condition;
        private final ConditionReportAnchor anchor;
        private final List<List<OnTheWay>> alternatives;
        private final Optional<Proposition> stated;
        private final int hash;
        /** The elements the names inside every alternative stood for, worked out once from the
         *  alternatives as the hash is: no part of which condition this is. */
        private final ElementsNamed elementsNamed;

        /**
         * The ways made, each kept while it is held somewhere. Every path through a condition of
         * several ways reads the condition again, and what each reads is one of the same few
         * conditions. Kept whole and not by slot: a way made again while an equal one is held is
         * that one, so the ways inside one another are the same objects at every depth and an
         * equality stops at them. Where one slot kept the newest of those that fell in it, a way
         * pushed out was made again as a second equal object, and comparing two of them went down
         * both through every way inside, as many ways as there are paths to it.
         *
         * <p>Held weakly both ways, as the propositions are kept: a way refers to the model it was
         * read from, and a compile is done with it.
         */
        private static final Map<OneOf, WeakReference<OneOf>> MADE = new WeakHashMap<>();
        /**
         * The condition {@code condition}, come out one of {@code alternatives} — the one made
         * before, where it is still held.
         *
         * @param alternatives what each alternative asks, in the order they are kept; two or more
         * @param stated       the statement read, where one proposition says it
         */
        public static OneOf of(ConditionOccurrence condition, ConditionReportAnchor anchor,
                               List<List<OnTheWay>> alternatives, Optional<Proposition> stated) {
            OneOf made = new OneOf(condition, anchor, alternatives, stated);
            synchronized (MADE) {
                WeakReference<OneOf> held = MADE.get(made);
                OneOf kept = held == null ? null : held.get();
                if (kept != null) {
                    return kept;
                }
                MADE.put(made, new WeakReference<>(made));
                return made;
            }
        }

        private OneOf(ConditionOccurrence condition, ConditionReportAnchor anchor,
                      List<List<OnTheWay>> alternatives, Optional<Proposition> stated) {
            if (condition == null || stated == null) {
                throw new IllegalArgumentException(
                        "a condition of several ways is some condition the reading met");
            }
            if (alternatives.size() < 2) {
                throw new IllegalArgumentException("one of several ways is two or more");
            }
            this.condition = condition;
            this.anchor = anchor;
            this.alternatives = alternatives.stream().map(List::copyOf).toList();
            this.stated = stated;
            this.hash = Objects.hash(condition, anchor, this.alternatives, stated);
            this.elementsNamed = ElementsOnTheWay.namedInside(this);
        }

        /** The elements the names inside every alternative stood for
         *  ({@link ElementsOnTheWay#namedIn}). */
        ElementsNamed elementsNamed() {
            return elementsNamed;
        }

        public ConditionOccurrence condition() {
            return condition;
        }

        @Override
        public ConditionReportAnchor anchor() {
            return anchor;
        }

        @Override
        public List<List<OnTheWay>> alternatives() {
            return alternatives;
        }

        @Override
        public List<List<OnTheWay>> inside() {
            return alternatives;
        }

        public Optional<Proposition> stated() {
            return stated;
        }

        @Override
        public boolean equals(Object other) {
            return this == other
                    || (other instanceof OneOf that && hash == that.hash && alike(this, that));
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public String toString() {
            return "OneOf[condition=" + condition + ", anchor=" + anchor + ", alternatives="
                    + alternatives + ", stated=" + stated + "]";
        }

        @Override
        public boolean ofSeveralWays() {
            return true;
        }
    }

    /**
     * A condition that is how many of some statements hold: a row past it meets what each statement
     * asks on the side it comes out, and the number that hold is one of {@code admitted}.
     *
     * <p>Not a condition of several ways. Which of the statements hold is not chosen where the
     * walk of the way's choices ({@link OneOfEach}) is, since the sets of statements that come to an
     * admitted count are most of what the statements could come out as; whether the statements can
     * come out as a count admitted, beside everything else on the way, is
     * {@link WayToTheBorder#along}'s to judge, and the ways a row takes through it are the
     * assignments it finds.
     *
     * <p><b>A class and not a record, for its hash</b>, for the reason {@link OneOf} is.
     */
    final class Counted implements OnTheWay {

        /**
         * One statement counted.
         *
         * @param weight how many times it was written
         * @param holding what a row meets where it holds
         * @param failing what a row meets where it fails
         */
        public record Statement(int weight, List<OnTheWay> holding, List<OnTheWay> failing) {

            public Statement {
                if (weight < 1) {
                    throw new IllegalArgumentException(
                            "a statement counted is written at least once: " + weight);
                }
                holding = List.copyOf(holding);
                failing = List.copyOf(failing);
            }
        }

        private final ConditionOccurrence condition;
        private final ConditionReportAnchor anchor;
        private final List<Statement> statements;
        private final List<Integer> admitted;
        private final Proposition stated;
        private final int hash;
        /** The elements the names inside every statement stood for, worked out once as those of
         *  {@link OneOf} are. */
        private final ElementsNamed elementsNamed;

        /**
         * The condition {@code condition}, a count of {@code statements} that is one of
         * {@code admitted}.
         *
         * @param admitted the counts it holds at, rising
         * @param stated   the statement read
         */
        public Counted(ConditionOccurrence condition, ConditionReportAnchor anchor,
                       List<Statement> statements, List<Integer> admitted, Proposition stated) {
            if (condition == null || stated == null || statements.isEmpty()) {
                throw new IllegalArgumentException(
                        "a count is of some statements of some condition the reading met");
            }
            if (Proposition.SoManyHold.settledByTheWeights(
                    statements.stream().map(Statement::weight).toList(), admitted) != null) {
                throw new IllegalArgumentException("a count the weights alone settle is the same"
                        + " for every row, and is settled and not counted: " + admitted);
            }
            this.condition = condition;
            this.anchor = anchor;
            this.statements = List.copyOf(statements);
            this.admitted = List.copyOf(admitted);
            this.stated = stated;
            this.hash = Objects.hash(condition, anchor, this.statements, this.admitted, stated);
            this.elementsNamed = ElementsOnTheWay.namedInside(this);
        }

        public ConditionOccurrence condition() {
            return condition;
        }

        @Override
        public ConditionReportAnchor anchor() {
            return anchor;
        }

        @Override
        public boolean splitsTheWay() {
            return true;
        }

        public List<Statement> statements() {
            return statements;
        }

        public List<Integer> admitted() {
            return admitted;
        }

        /** The statement read. */
        public Proposition stated() {
            return stated;
        }

        private List<Integer> weights() {
            return statements.stream().map(Statement::weight).toList();
        }

        @Override
        public List<List<OnTheWay>> inside() {
            return statements.stream()
                    .flatMap(each -> Stream.of(each.holding(), each.failing())).toList();
        }

        /** The elements the names inside every statement stood for
         *  ({@link ElementsOnTheWay#namedIn}). */
        ElementsNamed elementsNamed() {
            return elementsNamed;
        }

        @Override
        public boolean equals(Object other) {
            return this == other
                    || (other instanceof Counted that && hash == that.hash && alike(this, that));
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public String toString() {
            return "Counted[condition=" + condition + ", admitted=" + admitted + ", statements="
                    + statements + "]";
        }
    }

    /**
     * A condition nothing here could turn into a cut, and what stopped it.
     *
     * <p><b>One that has to say which condition it is.</b> What a demand or a narrowing carries
     * beside the anchor already tells one from its neighbours: a cut is an inequality over a form,
     * a narrowing is a position. What this carries beside the anchor is only why it was
     * declined, and two conditions declined for one reason are one reason — so without a name for
     * the condition, two conditions this compiler does tell apart would be one value.
     *
     * <p>Named and not placed. Where two of them are written is what used to tell them apart, which
     * is a location doing identity's work because nothing else was doing it.
     *
     * <p>Every reason, and not the first. A condition made of parts can be declined for one reason
     * in one part and another in the next — one part's meaning unread, the whole a shape this
     * reading has no demand for — and each is a different thing for somebody to do, so none stands
     * in for another.
     *
     * @param condition which condition of the reading was declined
     * @param whys      why, each once, in the order met
     * @param arm       the arm of a match the condition is the entering of, as the tree read has
     *                  it, or none where it is no arm's. Beside the name and not in place of it: a
     *                  reader asking whether a condition is the entering of one particular arm
     *                  asks here, and the name is what tells the conditions apart
     * @param besideAnAnswer where the condition is about what a dependency answered, the positions
     *                  of the input it names beside the answer — empty where it is about no answer
     *                  or names something else. An answer is an unknown value no number of the
     *                  input is related to, so such a condition narrows the way without relating
     *                  any numbers of the input but those at the positions it names
     */
    record Declined(ConditionOccurrence condition, ConditionReportAnchor anchor,
                    List<WhyNotTaken> whys, Optional<EnteredArm> arm,
                    Optional<List<TermPath>> besideAnAnswer)
            implements OnTheWay {

        public Declined(ConditionOccurrence condition, ConditionReportAnchor anchor,
                        WhyNotTaken why) {
            this(condition, anchor, List.of(why), Optional.empty(), Optional.empty());
        }

        public Declined(ConditionOccurrence condition, ConditionReportAnchor anchor,
                        List<WhyNotTaken> whys) {
            this(condition, anchor, whys, Optional.empty(), Optional.empty());
        }

        public Declined(ConditionOccurrence condition, ConditionReportAnchor anchor,
                        List<WhyNotTaken> whys, Optional<EnteredArm> arm) {
            this(condition, anchor, whys, arm, Optional.empty());
        }

        public Declined {
            Objects.requireNonNull(arm, "an arm, or none");
            Objects.requireNonNull(besideAnAnswer, "the positions beside an answer, or none");
            if (condition == null) {
                throw new IllegalArgumentException(
                        "a condition this reading declined is some condition it met");
            }
            whys = List.copyOf(new LinkedHashSet<>(whys));
            if (whys.isEmpty()) {
                throw new IllegalArgumentException("a condition is declined for some reason");
            }
            // And the one it is named after is the one a report is sent to. Where the reading
            // places it, the anchor says which condition of the reading that is — so the two are
            // one answer said twice, and a value whose halves named different conditions would be
            // reported at a condition other than the one it says was declined.
            if (anchor instanceof ConditionReportAnchor.WhereTheReadingMetIt(
                    String _, ConditionOccurrence anchored) && !condition.equals(anchored)) {
                throw new IllegalArgumentException("a condition declined here is reported here: "
                        + condition + " reported at " + anchored);
            }
        }

        /**
         * Whether the condition is about what a dependency answered and names no position of the
         * input under any of {@code parameters}: then it narrows which answer a row stands the
         * dependency in with, and leaves the values of those parameters as they were. No
         * declaration relates one parameter to another, so the places it names leave theirs alone.
         */
        public boolean namesNoneOf(Set<String> parameters) {
            return parametersNamed().map(named -> Collections.disjoint(named, parameters))
                    .orElse(false);
        }

        /** The parameters the condition names a position of the input under, where it is about
         *  what a dependency answered — and empty where it is not, and may name any. */
        public Optional<Set<String>> parametersNamed() {
            return besideAnAnswer.map(named -> named.stream().map(TermPath::head)
                    .collect(Collectors.toUnmodifiableSet()));
        }

        /** Whether the condition is about what a dependency answered and names no position of the
         *  input at all. */
        public boolean namesNothingOfTheInput() {
            return besideAnAnswer.map(List::isEmpty).orElse(false);
        }
    }
}
