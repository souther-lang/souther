package souther.compiler.inputs;

import souther.compiler.check.RuleKey;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A parameter-rooted location: a parameter, and the steps taken from it.
 *
 * <p>It says where, and not what the location belongs to. An input reading writes its positions down
 * this way and so does a plan for building a value, and those are not one set of positions — what a
 * path is about is owned by whatever holds it ({@link Position}, {@code ConstructionPlan.Node}) and
 * is not readable off the path. Read off it, a position of one would be looked up in the
 * other, which is the thing that has to stay impossible.
 *
 * <p>One spelling for both, and not because they happen to write alike. A class fixes an input
 * position, and the value that goes there is chosen at a position of the plan; the two meet by being
 * written the same way, so a second type would put a conversion exactly where the meeting is — and
 * the meeting is the protocol. Spelled the way {@code InvariantChecker} spells the same location for
 * that same reason: a partition derived from a parameter's type and a threshold read off a
 * {@code guard} are about one location or they are not, and if the two spellings disagree the same
 * position becomes two axes, one of which no row ever covers.
 *
 * <p><b>Two kinds of step, and they are not the same kind of thing.</b> A field, an element and a
 * map's key go somewhere: what is at the end of one is inside what is at the start of it. A
 * {@link Step.Refine} goes nowhere — it narrows which values may stand at the position it is taken
 * at, and the value at the end of it is the value at the start of it. So a refinement takes no
 * level of the structure, reaches no field of a record it is under, and states a requirement about
 * the value rather than a place in it ({@link #requirements}).
 *
 * <p><b>A location, and nothing about how many values stand at one.</b> A {@link Step.Element}
 * says the position is inside the container above it; it does not say some element, or every element,
 * or one in particular. How many elements of a list a class has to hold is a property of what is
 * owed there and of the row that answers it, and putting it here would make two paths out of one
 * location — after which a rule written about the location and a row walked to it would no longer
 * meet, which is the whole of what one spelling is for.
 *
 * <p>Steps are fields, elements, keys and refinements, and nothing else. That a newtype contributes
 * no step is not this type's rule and nothing here enforces it — whoever reads a structure takes its
 * steps from whichever question about a shape it is asking, off a shape {@code TypeView} has already
 * taken the worn names off. So {@code data Amount = Int} is one location whether it is written
 * {@code request.cost} or {@code request.cost.value}, and a path ends at the newtype itself.
 */
public record TermPath(String head, List<Step> steps) {

    /** One step of a path: three that go somewhere, and one that stays and narrows. */
    public sealed interface Step {

        /**
         * How this is written where a narrowing says which kind it is as well.
         *
         * <p>The same text for every step that carries no narrowing, which is why this is here
         * rather than at the one that does: a caller spelling a path asks each step how it is
         * written, and a caller that reached inside a step to add the kind would be deciding a
         * step's separator somewhere other than the step.
         */
        default String discriminated() {
            return toString();
        }

        /** The field of a record. */
        record Field(String name) implements Step {

            @Override
            public String toString() {
                return name;
            }
        }

        /**
         * Inside the container the path has reached so far: what a list or a set holds, or a map's
         * values.
         *
         * <p>Which element is not something a path can say, and not something it is short of
         * saying: a list holds as many as it holds, and they are one position because one rule is
         * written about them. What a class here means, and how many elements a row has to put in
         * one, are settled where the class and the row are and not here.
         *
         * <p>A map's values and not its keys. The values are what a walk over a map hands on as
         * the element, and a key is a value of another type standing beside each of them, so the
         * two are not one position ({@link Key}).
         */
        record Element() implements Step {

            @Override
            public String toString() {
                return "[*]";
            }
        }

        /**
         * Inside the map the path has reached so far, at its keys.
         *
         * <p>Its own step and not an {@link Element} written another way. A key and the value filed
         * under it are values of two types, each with rules of its own, so they are two positions;
         * at one path, what is written about one would be read at the other. What they share is the
         * entry, and that is said where a row is read ({@code ElementsTaken}), not here.
         */
        record Key() implements Step {

            @Override
            public String toString() {
                return "[key]";
            }
        }

        /**
         * The same position, with which values may stand at it narrowed.
         *
         * <p>Not a place inside the value. {@code query@GlobalQuery} is the value {@code query} is,
         * read as the case it turned out to be, and {@code query@GlobalQuery.tag} is a field of
         * that case at the same remove from the parameter as a field of a record parameter is. What
         * it adds is a requirement, and a row whose value does not meet it stands nowhere below it
         * rather than being a row nothing could read.
         *
         * <p>To the cases a value is left, which may be several. An arm naming a case that is a sum
         * leaves {@code kind@{Hospital|Station}}, and what an arm inside it names is
         * {@code kind@Station} — one narrowing of the same position, stronger, and not a second
         * one stacked on the first.
         */
        record Refine(CasesLeft cases) implements Step {

            @Override
            public String toString() {
                return "@" + cases.spelled();
            }

            @Override
            public String discriminated() {
                return "@" + cases.discriminated();
            }
        }
    }

    public TermPath {
        // A path is rooted somewhere. Rooted at nothing it is a place with no parameter to be a
        // place of, and every answer that carries one says a position was reached.
        Objects.requireNonNull(head, "a path is rooted at a parameter");
        // Steps of a path being made are one step further than a path that already holds each
        // position narrowed once (within), so only steps handed in from outside are folded here.
        steps = steps instanceof Steps own && own.head.equals(head) && own.id == 0
                ? steps : Steps.plain(head, eachPositionNarrowedOnce(steps));
    }

    /**
     * What a narrowing to {@code cases} taken right after {@code last} comes to: the narrowing
     * {@code last} becomes, where the two are narrowings of one position; or null where the new
     * one is of another position, taken after it.
     *
     * <p>The one rule of what a narrowing after a narrowing is, which every way of making a path
     * keeps, so that each refinement of a path is about a position of its own
     * ({@link #requirements}). A narrowing to several cases leaves the value standing where it
     * stood ({@link #position}), so a narrowing after it is of the same value, and the two are the
     * cases both leave ({@link CasesLeft#meet}): {@code kind@{Hospital|Station}} narrowed to
     * {@code Station|Depot} is {@code kind@Station}. A narrowing to one case is a position of its
     * own — the case's value, or what an optional holds — so a narrowing after it is of that
     * value: {@code x@Some@Some} is the inner optional holding something too.
     *
     * @throws IllegalArgumentException where the two are of one position and leave it no case in
     *                                  common: no value stands at a place narrowed to both, so no
     *                                  path is one
     */
    static CasesLeft narrowedOnce(Step last, CasesLeft cases) {
        CasesLeft had = severalCasesOf(last);
        if (had == null) {
            return null;
        }
        CasesLeft both = had.meet(cases);
        if (both == null) {
            throw new IllegalArgumentException("a value left " + had.spelled() + " is never "
                    + cases.spelled() + ", so no place is narrowed to both");
        }
        return both;
    }

    /** The cases {@code step} leaves a value, where it narrows the value to several and so a
     *  narrowing after it is of the same position; null otherwise. */
    private static CasesLeft severalCasesOf(Step step) {
        return step instanceof Step.Refine(CasesLeft had) && had.only() == null ? had : null;
    }

    /**
     * Whether narrowing this path to {@code cases} is a place ({@link #refine(CasesLeft)}): false
     * only where this path narrows the position to several cases that share none with
     * {@code cases}, which no value is both of ({@link #narrowedOnce}). For a reader asking
     * whether a value can be those cases before it names where it would stand.
     */
    public boolean admits(CasesLeft cases) {
        CasesLeft had = steps.isEmpty() ? null : severalCasesOf(steps.getLast());
        return had == null || had.meet(cases) != null;
    }

    /** {@code steps} with each narrowing taken after a narrowing of the same position folded into
     *  it ({@link #narrowedOnce}). */
    static List<Step> eachPositionNarrowedOnce(List<Step> steps) {
        List<Step> out = new ArrayList<>(steps.size());
        for (Step step : steps) {
            CasesLeft folded = step instanceof Step.Refine(CasesLeft cases) && !out.isEmpty()
                    ? narrowedOnce(out.getLast(), cases) : null;
            if (folded != null) {
                out.set(out.size() - 1, new Step.Refine(folded));
            } else {
                out.add(step);
            }
        }
        return List.copyOf(out);
    }

    /**
     * The head's hash and the steps', folded as a record folds its components, so a table keyed
     * by paths holds them in the order it always has. Written out because a path is hashed far
     * more often than it is made, and a record's own hash goes through a method handle that the
     * steps' cached hash does not spare.
     */
    @Override
    public int hashCode() {
        return 31 * head.hashCode() + steps.hashCode();
    }

    /** The same head and the same steps; the steps are asked first, since they know their hash. */
    @Override
    public boolean equals(Object other) {
        return other == this || (other instanceof TermPath path && steps.equals(path.steps)
                && head.equals(path.head));
    }

    /**
     * The steps of a path, which know their own hash.
     *
     * <p>A path is a key of the tables a search keeps, so it is hashed far more often than it is
     * made, and its hash is its steps' — which are records, hashed through a method handle one step
     * at a time. A record cannot hold a field of its own, so the steps hold it: an immutable list
     * that works its hash out once and says it ever after, and that tells two lists apart by it
     * before it walks them.
     */
    private static final class Steps extends AbstractList<Step> implements RandomAccess {

        /** The head these steps are under: the steps of a path are never shared with another head,
         *  since what they remember about the path derived from them is about this head. */
        private final String head;
        private final List<Step> of;
        private int hash;

        /** The path these steps are one step further than; null for a root and for a path built
         *  by the constructor. */
        private final TermPath parent;

        /** What the table of derived paths calls the path these are the steps of, or nought where
         *  that is not the one path of its head that derivations return. A number and not a
         *  reference, so that what the table files a path under keeps no path alive. What is
         *  derived from a path is kept beside this type ({@link #FILED}) and not in it: a path is
         *  carried by a great many answers, and a path that held the paths made from it would
         *  hold itself through them. */
        private long id;

        /** How a path under one head spells these, kept for the last head asked: a path is spelled
         *  to be put in an order or into a message far more often than it is made, and one value
         *  holds head and text together so that a thread sees both or neither. */
        private volatile Spelling spelling;

        private record Spelling(String head, String text) {}

        private Steps(String head, List<Step> of, TermPath parent) {
            this.head = head;
            this.of = of;
            this.parent = parent;
        }

        static Steps plain(String head, List<Step> of) {
            return new Steps(head, of, null);
        }

        /** The path made with these steps, which is the one derivations return once it is filed;
         *  numbered before it is handed to anybody, since the constructor does not share the steps
         *  of a numbered path with a path of its own. */
        static TermPath numberedPath(String head, List<Step> of, TermPath parent) {
            Steps made = new Steps(head, of, parent);
            TermPath path = new TermPath(head, made);
            made.id = NUMBERS.incrementAndGet();
            return path;
        }

        /** The path under {@code head} written out, as {@link TermPath#toString} writes it. */
        String spelledUnder(String head) {
            Spelling had = spelling;
            if (had != null && had.head().equals(head)) {
                return had.text();
            }
            StringBuilder out = new StringBuilder(head);
            for (Step step : of) {
                spell(out, step, false);
            }
            String text = out.toString();
            spelling = new Spelling(head, text);
            return text;
        }

        @Override
        public Step get(int at) {
            return of.get(at);
        }

        @Override
        public int size() {
            return of.size();
        }

        @Override
        public int hashCode() {
            // One word, so a thread that sees it sees all of it. Nought stands for not worked out,
            // which leaves a list that hashes to nought worked out each time it is asked: the
            // same answer, without the saving, and a second field for the flag would be two plain
            // writes that another thread may see apart.
            int had = hash;
            if (had == 0) {
                had = of.hashCode();
                hash = had;
            }
            return had;
        }

        /**
         * Two of these are compared step by step on the lists they hold. Equal hashes are what a
         * table hands over, so this is asked once for every hit; walked through an iterator of this
         * list, it would ask the size and each step through this wrapper at every step.
         */
        @Override
        public boolean equals(Object other) {
            if (other == this) {
                return true;
            }
            if (!(other instanceof Steps steps)) {
                return super.equals(other);
            }
            int size = of.size();
            if (steps.hashCode() != hashCode() || steps.of.size() != size) {
                return false;
            }
            for (int at = 0; at < size; at++) {
                if (!of.get(at).equals(steps.of.get(at))) {
                    return false;
                }
            }
            return true;
        }
    }

    private static final Step ELEMENT = new Step.Element();
    private static final Step KEY = new Step.Key();

    /** The numbers paths are filed under; nought is no path, and stands for the place roots are
     *  filed from. */
    private static final AtomicLong NUMBERS = new AtomicLong();

    /**
     * Every path derivations return, by the place it is filed at: the number of the path it is one
     * step further than and that step, or, for a root, no path and the field named by its
     * parameter. A process shares this across every compile it makes, so it lets go of whatever
     * nothing else holds.
     *
     * <p>Its keys are numbers and steps and name no path, which is what lets a path go: a key that
     * held the parent would keep it, and everything above it, for as long as the entry stayed,
     * and the entry stays until it is swept. A path made from another holds that one itself, so a
     * parent is filed for as long as a path made from it is, and a number is never given twice.
     * What is swept is the entry of a path that was collected, and it is swept at every ask, since
     * the ask that finds nothing to sweep costs a read.
     */
    private static final ConcurrentHashMap<Place, Filed> FILED = new ConcurrentHashMap<>();
    private static final ReferenceQueue<TermPath> COLLECTED = new ReferenceQueue<>();

    /** Where a path is filed. Compared in the code and not through a record's own, which goes
     *  through a method handle: this is asked at every derivation of a path. */
    private record Place(long under, Step step) {

        @Override
        public int hashCode() {
            return 31 * Long.hashCode(under) + step.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Place place && place.under == under && place.step.equals(step);
        }
    }

    /** A path filed, weakly, with the place to take the entry out of by. */
    private static final class Filed extends WeakReference<TermPath> {

        private final Place place;

        Filed(TermPath path, Place place) {
            super(path, COLLECTED);
            this.place = place;
        }
    }

    /** How many places are filed, which is what a test asks to know that the entries of paths
     *  nothing holds are gone as well. */
    static int placesFiled() {
        sweep();
        return FILED.size();
    }

    /** Takes out the entries of the paths that were collected; an entry that has been filed again
     *  since is not the one taken out. */
    private static void sweep() {
        for (Reference<? extends TermPath> gone = COLLECTED.poll(); gone != null;
             gone = COLLECTED.poll()) {
            FILED.remove(((Filed) gone).place, gone);
        }
    }

    /** The path filed at {@code place}, or null where none is held. */
    private static TermPath filedAt(Place place) {
        sweep();
        Filed held = FILED.get(place);
        return held == null ? null : held.get();
    }

    /** {@code made} filed at {@code place}, or the path another thread filed there first. */
    private static TermPath filing(Place place, TermPath made) {
        Filed mine = new Filed(made, place);
        while (true) {
            Filed held = FILED.putIfAbsent(place, mine);
            if (held == null) {
                return made;
            }
            TermPath had = held.get();
            if (had != null) {
                return had;
            }
            if (FILED.replace(place, held, mine)) {
                return made;
            }
        }
    }

    /** The path of the parameter itself, which is the same instance for as long as one is held. */
    public static TermPath of(String head) {
        Objects.requireNonNull(head, "a path is rooted at a parameter");
        Place place = new Place(0, new Step.Field(head));
        TermPath root = filedAt(place);
        return root != null ? root : filing(place, Steps.numberedPath(head, List.of(), null));
    }

    /**
     * The path under {@code head} that takes {@code steps}, which is the one every derivation of
     * the same steps from the same head returns; equal to {@code new TermPath(head, steps)}.
     */
    public static TermPath of(String head, List<Step> steps) {
        return of(head).continuedBy(steps);
    }

    /** The one path equal to this, which is this one where it was derived. */
    private TermPath canonical() {
        return held().id != 0 ? this : of(head, steps);
    }

    private Steps held() {
        return (Steps) steps;
    }

    /**
     * The path one step further than this filed one, made the first time it is asked. A narrowing
     * of the position the last step narrowed is folded into that step ({@link #narrowedOnce}),
     * since every path is made through here.
     */
    private TermPath within(Step step) {
        if (step instanceof Step.Refine(CasesLeft cases) && !steps.isEmpty()) {
            CasesLeft folded = narrowedOnce(steps.getLast(), cases);
            if (folded != null) {
                return prefix(steps.size() - 1).within(new Step.Refine(folded));
            }
        }
        Place place = new Place(held().id, step);
        TermPath had = filedAt(place);
        if (had != null) {
            return had;
        }
        List<Step> longer = new ArrayList<>(steps.size() + 1);
        longer.addAll(steps);
        longer.add(step);
        return filing(place, Steps.numberedPath(head, List.copyOf(longer), this));
    }

    /** This canonical path taken on by each of {@code more}. */
    private TermPath continuedBy(List<Step> more) {
        TermPath at = this;
        for (int i = 0; i < more.size(); i++) {
            at = at.within(more.get(i));
        }
        return at;
    }

    /** The path of the first {@code length} steps of this one. */
    public TermPath prefix(int length) {
        if (length < 0 || length > steps.size()) {
            throw new IndexOutOfBoundsException(length);
        }
        TermPath at = canonical();
        while (at.steps.size() > length) {
            at = at.held().parent;
        }
        return at;
    }

    /**
     * One order for paths that ties no two that are not equal.
     *
     * <p>Every part is compared and none is spelled: two paths written alike can hold narrowings
     * that are not equal, and an order by the words leaves those two where the walk found them.
     * The head, then each step in turn — a field by its name, a narrowing by which kind it is and
     * then by what it narrows to — and a path that is a prefix of another before it.
     */
    public static Comparator<TermPath> structuralOrder() {
        return STRUCTURAL;
    }

    private static final Comparator<TermPath> STRUCTURAL = (one, other) -> {
        int byHead = one.head.compareTo(other.head);
        if (byHead != 0) {
            return byHead;
        }
        int common = Math.min(one.steps.size(), other.steps.size());
        for (int at = 0; at < common; at++) {
            int byStep = compareSteps(one.steps.get(at), other.steps.get(at));
            if (byStep != 0) {
                return byStep;
            }
        }
        return Integer.compare(one.steps.size(), other.steps.size());
    };

    private static int compareSteps(Step one, Step other) {
        int byKind = Integer.compare(kindOf(one), kindOf(other));
        if (byKind != 0) {
            return byKind;
        }
        return switch (one) {
            case Step.Field field -> field.name().compareTo(((Step.Field) other).name());
            case Step.Element _, Step.Key _ -> 0;
            case Step.Refine refine -> CasesLeft.compare(refine.cases(),
                    ((Step.Refine) other).cases());
        };
    }

    private static int kindOf(Step step) {
        return switch (step) {
            case Step.Field _ -> 0;
            case Step.Element _ -> 1;
            case Step.Key _ -> 2;
            case Step.Refine _ -> 3;
        };
    }

    /** The same path, one field further in. */
    public TermPath then(String field) {
        return append(new Step.Field(field));
    }

    /** The same path, each of {@code fields} further in, made once rather than once per field. */
    public TermPath then(List<String> fields) {
        if (fields.isEmpty()) {
            return this;
        }
        TermPath at = canonical();
        for (String field : fields) {
            at = at.within(new Step.Field(field));
        }
        return at;
    }

    /**
     * The same way in, taken into what stands at {@code root} instead of into what {@link #head}
     * names: a way into a behavior's parameter, as the same way into what a call handed it.
     */
    public TermPath under(TermPath root) {
        return root.canonical().continuedBy(steps);
    }

    /** The same path, inside the container it has reached. */
    public TermPath element() {
        return append(ELEMENT);
    }

    /** The same path, inside the map it has reached, at its keys. */
    public TermPath key() {
        return append(KEY);
    }

    /** The map this position is the keys of, or null where it is not at a map's keys. */
    public TermPath mapOfTheKeys() {
        return !steps.isEmpty() && steps.getLast() instanceof Step.Key
                ? prefix(steps.size() - 1) : null;
    }

    /** The same position, narrowed to the values {@code refinement} leaves. */
    public TermPath refine(Refinement refinement) {
        return refine(CasesLeft.of(refinement));
    }

    /**
     * The same position, narrowed to the values {@code cases} leaves.
     *
     * <p>A position this path already narrowed to several cases is narrowed once, to the cases
     * both leave, and not a second time after the first ({@link #narrowedOnce}).
     *
     * @throws IllegalArgumentException where this path narrowed the position to cases that share
     *                                  none with {@code cases}
     */
    public TermPath refine(CasesLeft cases) {
        return append(new Step.Refine(cases));
    }

    private TermPath append(Step step) {
        return canonical().within(step);
    }

    /**
     * What has to be true of the parameter for this position to exist in it.
     *
     * <p>One entry per refinement step, keyed by the position it was taken at — so a position two
     * refinements deep says both, and each is about the position that had to be narrowed rather
     * than about this one. Read here and nowhere else: every reader that decides whether two
     * positions or two classes can be in one row asks {@link Requirements#merge}, and none of them
     * keeps an account of its own.
     *
     * <p>Every refinement is kept: no two steps of a path narrow one position, since a narrowing of
     * a position the step before narrowed to several cases is folded into it where the path is
     * made ({@link #narrowedOnce}). So what this requires is every refinement the path holds.
     */
    public Requirements requirements() {
        Map<TermPath, CasesLeft> out = null;
        for (int at = 0; at < steps.size(); at++) {
            if (steps.get(at) instanceof Step.Refine refine) {
                if (out == null) {
                    out = new LinkedHashMap<>();
                }
                // Keyed by where the value stands: under a narrowing to several cases, a name is
                // the name read at the sum, and what is required of it is required there. A path
                // is built only where it is a key, and not at every step on the way.
                TermPath position = prefix(at).position();
                CasesLeft had = out.put(position, refine.cases());
                if (had != null) {
                    throw new IllegalStateException("`" + this + "` narrows `" + position
                            + "` twice, which every way of making a path folds into one");
                }
            }
        }
        return out == null ? Requirements.NONE : new Requirements(out, List.of());
    }

    /**
     * Whether this path's last step narrows the position it reaches.
     *
     * <p>The last step and not any of them: what is asked is whether <em>this</em> position is a
     * narrowing of the one above it, which is what says a caller asked something of it. A field of a
     * case is not one — the narrowing is at the case, which is a position of its own, and a caller
     * wanting to know whether this stands under one asks {@link #requirements}.
     */
    public boolean narrowsWhatItReaches() {
        return !steps.isEmpty() && steps.get(steps.size() - 1) instanceof Step.Refine;
    }

    /**
     * The position the last step narrows, which is this path with that step dropped.
     *
     * <p>Beside {@link #narrowing}, and the pair is what tells a question from its answer. A fork
     * asks one thing of the scrutinee's position and its arms are the answers to it, so a reader
     * that has to say which conditions two arms of one fork are needs the position on its own —
     * held only as the narrowed path, every arm is a value of its own and the fork is no question
     * anything asked.
     */
    public TermPath narrowedFrom() {
        requireNarrowing();
        return prefix(steps.size() - 1);
    }

    /** Which values the last step leaves, which is what the arm that took it came out as. */
    public CasesLeft narrowing() {
        return ((Step.Refine) requireNarrowing().get(steps.size() - 1)).cases();
    }

    /**
     * Where the value this path reads stands: this path with every narrowing to several cases taken
     * out.
     *
     * <p>A position is held at each case of a sum and at the sum, and at no set of its cases: a
     * value left {@code Station} or {@code Hospital} is the value at the sum's position, narrowed,
     * and its {@code code} is the name {@code code} read at the sum — the name the cases holding it
     * stand at, one under each ({@link NameReach#standingOf}). That the value was left those cases
     * is what the way to it says, and no part of which value it is. So a reader asking where a
     * value stands, or which position a fork on it is about, asks it of this; a narrowing to one
     * case is kept, since the case's position is a position of its own.
     */
    public TermPath position() {
        List<Step> kept = new ArrayList<>();
        for (Step step : steps) {
            if (!(step instanceof Step.Refine refine && refine.cases().only() == null)) {
                kept.add(step);
            }
        }
        return kept.size() == steps.size() ? this : of(head, kept);
    }

    private List<Step> requireNarrowing() {
        if (!narrowsWhatItReaches()) {
            throw new IllegalStateException(
                    "a position whose last step narrows nothing was asked what it narrows: " + this);
        }
        return steps;
    }

    /** How many of {@code steps} reach inside a container, which is how many containers a place
     *  they lead to stands inside. */
    public static int containersAlong(List<Step> steps) {
        int inside = 0;
        for (Step step : steps) {
            if (reachesInsideAContainer(step)) {
                inside++;
            }
        }
        return inside;
    }

    /** Whether any step of this reaches inside a container. */
    public boolean insideAContainer() {
        for (Step step : steps) {
            if (reachesInsideAContainer(step)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code step} goes inside a container.
     *
     * <p>Exhaustive over {@link Step}, with no {@code default}, and the one place the question is
     * decided. Three readers ask it — whether this position is inside one at all, which one a clause
     * can name, and which ones have to hold a value for it to exist — and a step added later would
     * have joined whichever side each reader's condition happened to leave it on.
     */
    private static boolean reachesInsideAContainer(Step step) {
        return switch (step) {
            // What a container holds, and the keys a map files it under: either is there only where
            // the container holds something.
            case Step.Element _, Step.Key _ -> true;
            // A field goes into the value and a narrowing stays at it. Neither is a container's
            // contents, so neither puts the position inside one.
            case Step.Field _, Step.Refine _ -> false;
        };
    }

    /**
     * Whether what is asked of the value at this path can say something of the value at
     * {@code other}: one stands at, under or around the other, or the cases each requires of some
     * value leave it none in common.
     *
     * <p>A narrowing says which case the value is, and leaves it the same value: a name read at a
     * sum is the name read at each case holding it. So the two are matched on two counts. Whether
     * the cases each path requires hold together is asked of
     * {@link Requirements#compatibleWith}, which every reader putting two requirements together
     * asks: two that leave a value no case in common bear on each other by excluding each other,
     * whatever is asked under each. Where they hold together, the steps that go somewhere are
     * matched, and the two bear on each other where one runs out within the other. This is the one
     * answer to whether two things asked of the input are apart; a reader that sets them apart, to
     * ask one without the other, asks it here. Whether one value moves with another, or is read by
     * what reads it, is {@link #standsAtUnderOrAround}.
     *
     * <p>False only where the two are shown apart. Cases that may leave a value none in common
     * through a name the cases of a sum share, which a path cannot tell ({@link Cases}), bear.
     */
    public boolean bearsOn(TermPath other) {
        return casesBeside(other) != Cases.HOLD_TOGETHER || placed(other) != Placed.APART;
    }

    /**
     * Whether the cases this path requires of some value and the cases {@code other} requires of
     * it leave it none in common: a row where the value is what one asks for is no row where it is
     * what the other does, so no value stands at both. {@code x@Hospital.code} and
     * {@code x@Station.code} are so, and {@code x@Station.code} and {@code x.name} are not,
     * whether or not they are the same place — the steps going to places apart is no case
     * excluding another ({@link #bearsOn} is false for both).
     *
     * <p>True only where it is shown. Cases that may leave a value none in common through a name
     * the cases of a sum share, which a path cannot tell ({@link Cases}), are not.
     */
    public boolean excludesTheCasesOf(TermPath other) {
        return casesBeside(other) == Cases.EXCLUDE;
    }

    /**
     * Whether one of this path and {@code other} stands at, under or around the other as the value
     * is reached: the cases each requires holding together, as {@link #bearsOn} asks, and the steps
     * that go somewhere one within the other. Two that leave some value no case in common are two
     * places apart.
     *
     * <p>For a reader asking whether the value at one place moves with the value at the other, or
     * is read by what reads the other — not whether two things stated of them can hold together,
     * which is {@link #bearsOn}. A narrowing stated of a value excludes another case of it, so two
     * statements under two cases cannot both hold; but the value under one case neither moves with
     * nor reads the value under another, and a place read under a case, as a rule of a sum reads
     * each case, says nothing of which case the value is.
     *
     * <p>False only where the two are shown apart: their steps apart, or their cases shown to
     * leave some value none in common. Cases that may do so through a name the cases of a sum
     * share, which a path cannot tell ({@link Cases}), are taken to stand together.
     */
    public boolean standsAtUnderOrAround(TermPath other) {
        return casesBeside(other) != Cases.EXCLUDE && placed(other) != Placed.APART;
    }

    /**
     * Whether the value at this path is the value at {@code other}, or one inside it, as the value
     * is reached: the cases each requires holding together, as {@link #bearsOn} asks, and the steps
     * that go somewhere of {@code other} running out within this one's. Two that leave some value
     * no case in common are neither inside the other: each says which case the value is, and so
     * stands around whatever is asked under the other.
     *
     * <p>The one-way half of {@link #bearsOn}, for a reader that tells what is asked of a value
     * itself from what is asked of a value it sits in. False only where it is shown not to be, as
     * {@link #standsAtUnderOrAround} is.
     */
    public boolean standsAtOrUnder(TermPath other) {
        Placed placed = placed(other);
        return casesBeside(other) != Cases.EXCLUDE
                && (placed == Placed.AT || placed == Placed.UNDER);
    }

    /**
     * Whether on every row this path stands anywhere, it stands at {@code other} or inside it: it
     * stands at or under it ({@link #standsAtOrUnder}), and every case {@code other} requires of a
     * value this requires too, or fewer of them. Put together by {@link Requirements#merge}, the
     * other's requirements then add nothing to this one's.
     *
     * <p>For a reader that claims of this path what is shown of {@code other} — what accounts for a
     * place, what is inside a container, what moves with a node. {@code x@Station.code} is within
     * {@code x@{Hospital|Station}.code} and within {@code x.code}; {@code x.code} is within neither
     * of the narrowed ones, since on a row where {@code x} is a {@code Hospital} it stands at no
     * {@code x@Station}.
     *
     * <p>True only where it is shown: cases that may leave a value none in common through a name
     * the cases of a sum share ({@link Cases}) are not.
     */
    public boolean standsAtOrUnderOnEveryRow(TermPath other) {
        if (casesBeside(other) != Cases.HOLD_TOGETHER || !standsAtOrUnder(other)) {
            return false;
        }
        if (!other.narrowsAnywhere()) {
            return true;
        }
        Requirements mine = requirements();
        return mine.merge(other.requirements()) instanceof Requirements.Merge.Merged(
                Requirements both) && both.equals(mine);
    }

    /**
     * How the value at this path stands to the elements of the container at {@code container}, as
     * the value is reached.
     *
     * <p>The one answer to it. Three of the answers are claims, each true on every row: inside the
     * element ({@link #standsAtOrUnderOnEveryRow} of the element), holding them all (the container
     * stands at or under this on every row), or apart from them ({@link #standsAtUnderOrAround}
     * false). The fourth is that none of those is shown, and it is no claim: a reader that needs
     * one of the others does not have it.
     */
    public ToTheElements toTheElementsOf(TermPath container) {
        if (standsAtOrUnderOnEveryRow(container.element())) {
            return ToTheElements.INSIDE_ONE;
        }
        if (container.standsAtOrUnderOnEveryRow(this)) {
            return ToTheElements.HOLDING_THEM;
        }
        return standsAtUnderOrAround(container) ? ToTheElements.NOT_SHOWN
                : ToTheElements.APART;
    }

    /**
     * Whether this path and {@code other} name one place on every row either stands on: each
     * stands at or inside the other there ({@link #standsAtOrUnderOnEveryRow}). Two narrowings of
     * a value to cases that are not the same cases are two places, though one holds what the
     * other does on some rows.
     */
    public boolean standsAtTheSamePlaceOnEveryRow(TermPath other) {
        return standsAtOrUnderOnEveryRow(other) && other.standsAtOrUnderOnEveryRow(this);
    }

    /** How a value stands to the elements of a container ({@link #toTheElementsOf}). */
    public enum ToTheElements {

        /** Inside the element on every row it stands on: a value of each element alone. */
        INSIDE_ONE,

        /** Holding the container on every row the container stands on: a value of all of them. */
        HOLDING_THEM,

        /** Shown apart from the container and everything in it. */
        APART,

        /** None of the others shown. */
        NOT_SHOWN
    }

    /**
     * How the cases two paths require of the values they pass through stand to each other.
     *
     * <p>Each refinement is read as what it requires of the position it is taken at
     * ({@link #requirements}), and the two are put together by {@link Requirements#compatibleWith},
     * the one rule of which cases hold together: two narrowings of one position hold together where
     * they leave it some case in common, so {@code x@{Hospital|Station}} and {@code x@Station} do
     * and {@code x@Hospital} and {@code x@Station} do not; and narrowings at two positions, as
     * {@code x@Some} and {@code x@Some@Some} are, ask nothing of each other.
     *
     * <p>A path carries no account of where a name the cases of a sum share stands under each case
     * ({@link NameReach}), so a narrowing at such a name, {@code r.q.flag@Some}, and one under a case,
     * {@code r.q@A.flag@None}, are of two positions here and of one value on a row where {@code r.q}
     * is an {@code A}. Two such narrowings that leave the value no case in common are neither shown
     * to hold together nor shown apart, and each question about two places answers them on its own
     * side: what bears says they bear, what stands says they stand, and what is shown of every row
     * says nothing is.
     */
    private enum Cases {
        /** Every value both pass through can be what both require. */
        HOLD_TOGETHER,
        /** Some value is required cases by one that the other leaves it none of. */
        EXCLUDE,
        /** They may exclude each other through a name the cases of a sum share, which a path
         *  cannot tell. */
        MAY_EXCLUDE
    }

    /** How the cases this path and {@code other} require stand to each other ({@link Cases}). */
    private Cases casesBeside(TermPath other) {
        if (!head.equals(other.head) || !narrowsAnywhere() || !other.narrowsAnywhere()) {
            return Cases.HOLD_TOGETHER;
        }
        Requirements mine = requirements();
        Requirements theirs = other.requirements();
        if (!mine.compatibleWith(theirs)) {
            return Cases.EXCLUDE;
        }
        for (Map.Entry<TermPath, CasesLeft> here : mine.refinements().entrySet()) {
            for (Map.Entry<TermPath, CasesLeft> there : theirs.refinements().entrySet()) {
                if (here.getValue().meet(there.getValue()) == null
                        && mayBeOneValueThroughASharedName(here.getKey(), there.getKey())) {
                    return Cases.MAY_EXCLUDE;
                }
            }
        }
        return Cases.HOLD_TOGETHER;
    }

    /**
     * Whether {@code one} and {@code other} are two positions that may be one value: written alike
     * but that one of them, somewhere on the way, narrows a value to cases of a sum where the other
     * does not, and goes on by a name — which, read without the narrowing, may be a name the cases
     * share. A narrowing of an optional, or narrowings both sides take that differ, make two
     * positions of what a path says, and so do the steps that go somewhere differing.
     */
    private static boolean mayBeOneValueThroughASharedName(TermPath one, TermPath other) {
        if (one.equals(other) || !one.head.equals(other.head)) {
            return false;
        }
        int here = 0;
        int there = 0;
        while (true) {
            int hereNarrowed = pastNarrowings(one.steps, here);
            int thereNarrowed = pastNarrowings(other.steps, there);
            List<Step> mine = one.steps.subList(here, hereNarrowed);
            List<Step> theirs = other.steps.subList(there, thereNarrowed);
            boolean hereEnds = hereNarrowed == one.steps.size();
            boolean thereEnds = thereNarrowed == other.steps.size();
            if (!mine.equals(theirs) && !(!hereEnds && !thereEnds
                    && one.steps.get(hereNarrowed) instanceof Step.Field
                    && ((mine.isEmpty() && toCasesOfASum(theirs))
                            || (theirs.isEmpty() && toCasesOfASum(mine))))) {
                return false;
            }
            if (hereEnds || thereEnds) {
                return hereEnds && thereEnds;
            }
            if (!one.steps.get(hereNarrowed).equals(other.steps.get(thereNarrowed))) {
                return false;
            }
            here = hereNarrowed + 1;
            there = thereNarrowed + 1;
        }
    }

    /** Whether {@code narrowings} narrow a value to cases of a sum, and to nothing else. */
    private static boolean toCasesOfASum(List<Step> narrowings) {
        for (Step step : narrowings) {
            if (!(step instanceof Step.Refine(CasesLeft cases)) || cases.atoms().stream()
                    .anyMatch(atom -> !(atom instanceof Refinement.SumCase))) {
                return false;
            }
        }
        return !narrowings.isEmpty();
    }

    /** Where this path's steps that go somewhere stand to {@code other}'s, narrowings set aside. */
    private enum Placed {
        /** Each runs out where the other does. */
        AT,
        /** The other runs out within this. */
        UNDER,
        /** This runs out within the other. */
        AROUND,
        /** Neither reaches the other. */
        APART
    }

    /** Where this path's steps that go somewhere stand to {@code other}'s, matched step for step
     *  until one path runs out, narrowings set aside. */
    private Placed placed(TermPath other) {
        if (!head.equals(other.head)) {
            return Placed.APART;
        }
        int here = 0;
        int there = 0;
        while (true) {
            here = pastNarrowings(steps, here);
            there = pastNarrowings(other.steps, there);
            boolean hereEnds = here == steps.size();
            boolean thereEnds = there == other.steps.size();
            if (hereEnds || thereEnds) {
                return hereEnds && thereEnds ? Placed.AT
                        : thereEnds ? Placed.UNDER : Placed.AROUND;
            }
            if (!steps.get(here).equals(other.steps.get(there))) {
                return Placed.APART;
            }
            here++;
            there++;
        }
    }

    /** Whether some step of this path narrows a position to cases. */
    private boolean narrowsAnywhere() {
        for (Step step : steps) {
            if (step instanceof Step.Refine) {
                return true;
            }
        }
        return false;
    }

    /** The first of {@code steps} from {@code from} on that is no narrowing to cases. */
    private static int pastNarrowings(List<Step> steps, int from) {
        int at = from;
        while (at < steps.size() && steps.get(at) instanceof Step.Refine) {
            at++;
        }
        return at;
    }

    /**
     * Whether {@code other} is this path or a path below it.
     *
     * <p>Asked of the steps and never of how they are written. A rendering runs the steps together
     * with whatever each wears, so a test on the text has to name every separator a step can have —
     * and a position one collection or one refinement further in follows its container with no dot.
     */
    public boolean isAtOrUnder(TermPath other) {
        if (!head.equals(other.head) || steps.size() < other.steps.size()) {
            return false;
        }
        // Each step against its own, by position: a prefix taken as a list and compared would make
        // a view and two iterators for every question, and this is asked of every pair of places a
        // search sets side by side.
        for (int at = 0; at < other.steps.size(); at++) {
            if (!steps.get(at).equals(other.steps.get(at))) {
                return false;
            }
        }
        return true;
    }

    /**
     * The name the rules of the value at {@code root} call this position by, or null where none of
     * them can name it.
     *
     * <p>{@link #ruleKey} asked of a value that is not the parameter. The rules of a
     * {@code GlobalQuery} are written about {@code tag} and the position is
     * {@code query@GlobalQuery.tag}: the translation belongs to whoever knows which value's rules
     * are being read, and putting it in {@link #ruleKey} would make this path know that too.
     *
     * <p>The one way a position becomes a name. Which of the steps below the root are names is
     * decided here and nowhere else — a step into a container and a narrowing to a case are places
     * a value can be and are not names any rule writes — so a name is never assembled out of the
     * steps by anybody who would have to remember that.
     *
     * <p>Null for a position under no such value as readily as for one no clause can name. A
     * reading of one value has nothing to say about a position in another, and answering with a
     * name would be that value's rules read at somebody else's position.
     */
    public RuleKey ruleKeyUnder(TermPath root) {
        List<String> fields = fieldsUnder(root);
        return fields == null ? null : new RuleKey(fields);
    }

    /**
     * The fields read from a value at {@code root} to come to this, none where this is that value,
     * or null where this is not reached from it by fields alone.
     *
     * <p>The way through a value, for a reader that holds one and reads or writes what is there.
     * {@link #ruleKeyUnder} is the same way as the rules of the value name it.
     */
    public List<String> fieldsUnder(TermPath root) {
        List<Step> below = below(root);
        return below == null ? null : fieldsOf(below);
    }

    /** The fields {@code steps} take, one after another, or null where one of them is no field. */
    static List<String> fieldsOf(List<Step> steps) {
        List<String> named = new ArrayList<>();
        for (Step step : steps) {
            switch (step) {
                case Step.Field field -> named.add(field.name());
                case Step.Element _, Step.Key _, Step.Refine _ -> {
                    return null;
                }
            }
        }
        return Collections.unmodifiableList(named);
    }

    /**
     * The name the rules of a value call what {@code steps} reach below it, or null where none of
     * them can name it: {@link #ruleKeyUnder} asked of steps that stand below a value no path is
     * rooted at, such as one a body bound to a name.
     */
    public static RuleKey ruleKeyOf(List<Step> steps) {
        List<String> fields = fieldsOf(steps);
        return fields == null ? null : new RuleKey(fields);
    }

    /**
     * The position as far under {@code to} as this is under {@code from}, or null where this is
     * not under {@code from}: the same place inside another value of the same shape.
     */
    public TermPath movedFrom(TermPath from, TermPath to) {
        List<Step> below = below(from);
        if (below == null) {
            return null;
        }
        return to.canonical().continuedBy(below);
    }

    /** The steps of this below {@code root}, or null where this is not under it. */
    private List<Step> below(TermPath root) {
        return isAtOrUnder(root) ? steps.subList(root.steps.size(), steps.size()) : null;
    }

    /**
     * The outermost container this position is inside, or this path where it is inside none.
     *
     * <p>Up to the first step inside a container, which is the container a clause of the value can
     * name — what is written about what a list holds is written about the list. A position two
     * containers deep answers with the outer one, since that is where the naming stops either way.
     */
    public TermPath outermostContainer() {
        for (int i = 0; i < steps.size(); i++) {
            if (reachesInsideAContainer(steps.get(i))) {
                return prefix(i);
            }
        }
        return this;
    }

    /**
     * Every container this position stands inside, outermost first.
     *
     * <p>One per step inside a container. A position two containers deep stands inside both, and a
     * value stands at it only where each of them holds something — so a reader asking what has to
     * hold a value for this one to exist is owed all of them. {@link #outermostContainer} answers
     * with the first and is asked the other question: which container a clause of the value can
     * name.
     */
    public List<TermPath> containersHoldingIt() {
        List<TermPath> out = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            if (reachesInsideAContainer(steps.get(i))) {
                out.add(prefix(i));
            }
        }
        return List.copyOf(out);
    }

    /**
     * The name the clauses of a value call this position by, or null where no clause of the value
     * this is rooted at can name it.
     *
     * <p>Null for two unlike reasons, and both of them are the same shape of answer. The clauses of
     * a record relate the fields of that record, and a position inside a container is not one of
     * them — {@code items.charge} is a field of what a list holds, and no clause of the record
     * holding the list is written at that name. And a clause is not written across a refinement
     * either: what a {@code GlobalQuery} says about its {@code tag} is written in
     * {@code GlobalQuery}, not in the sum, so a reader with those rules in hand asks
     * {@link #ruleKeyUnder} the case rather than this.
     *
     * <p>Joined without those steps the name would be looked up as a field of the value itself,
     * which is either nothing or, on the day such a field exists, another position's rules.
     *
     * <p>What does state a relation over the elements of a container is read as a quantifier over
     * the clause (spec §invariant-discharge-quantified) and is not one of these keys. So null says
     * this reading has nothing to say about the position, and not that nothing does.
     */
    public RuleKey ruleKey() {
        return ruleKeyUnder(TermPath.of(head));
    }

    /**
     * The same path, with each narrowing saying which kind it is.
     *
     * <p>For a message about this compiler and never for one about a model. Two paths spelled alike
     * can hold narrowings that are not equal — an optional's present carrier and a sum's case
     * declared as {@code Some} are both written {@code @Some} — and a message that spelled only the
     * path would say two positions this compiler holds apart are one place, which leaves an author
     * reading a sentence that is true of the words and false of the model.
     */
    public String discriminated() {
        StringBuilder out = new StringBuilder(head);
        for (Step step : steps) {
            spell(out, step, true);
        }
        return out.toString();
    }

    /**
     * One step, as it is written after what came before it.
     *
     * <p>Exhaustive over {@link Step}, with no {@code default}, and the one place a step's
     * separator is decided. A step added later stops this compiling rather than arriving in a
     * report under a dot that says it is a field.
     */
    private static void spell(StringBuilder out, Step step, boolean discriminating) {
        switch (step) {
            case Step.Field field -> {
                if (!out.isEmpty()) {
                    out.append('.');
                }
                out.append(field);
            }
            // None wears a separator: what a container holds and the keys a map files it under
            // follow the container, a narrowing of a position follows the position, and a dot
            // before any of them would read as a field of it.
            case Step.Element _, Step.Key _, Step.Refine _ ->
                    out.append(discriminating ? step.discriminated() : step.toString());
        }
    }

    @Override
    public String toString() {
        return ((Steps) steps).spelledUnder(head);
    }
}
