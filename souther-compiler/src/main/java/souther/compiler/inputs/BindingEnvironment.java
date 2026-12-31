package souther.compiler.inputs;

import souther.compiler.check.ClosureUses;
import souther.compiler.check.ElementAnswer;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.ElementProvenance;
import souther.compiler.check.OrderOfElements;
import souther.compiler.core.Core;
import souther.compiler.types.ACallOfAnOperation;
import souther.compiler.types.BindingId;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * What is known of the names in a tree, as answers to the questions a walk over them asks.
 *
 * <p>Two readings are built out of this and they are not the same reading. What a name stands for
 * ({@link ReadMeaning}) is one, and which position of the input an expression reaches
 * ({@link InputPath}) is the other; the first is written in terms of the second, and both are
 * written in terms of what is here.
 *
 * <p><b>What a name was given is held with where it was given.</b> A binding is a value and the
 * reading the binding was made in ({@link Denotation}), which nothing bound after it is in. So what
 * a name stands for is settled when it is bound: a reader that comes to it from further in, or
 * through another call, comes to the same value in the same names, and has no names of its own to
 * supply. The readings held are ones made before this environment, and each holds only ones made
 * before it, so following names from one to the next comes to an end.
 *
 * <p><b>And the facts themselves do not come back.</b> Which of them wins where a binding is more
 * than one of them, and what an edge between two bindings' elements licenses, are decisions with one
 * place each ({@link BindingRole}, {@link souther.compiler.check.ElementProvenance#stepFrom}) —
 * and a caller holding the tables would be free to make them again, in an order or with a licence of
 * its own. So what is published is the questions, and the tables are not among them.
 *
 * <p>Which is also what keeps a traversal from measuring itself against the environment. How many
 * names are known here is not how far a value's provenance runs — a name bound in one arm is read
 * under bindings written elsewhere — and there is nothing to count with: what stops a walk over
 * these facts is where it has been ({@link BindingTrail}), never how much there is.
 *
 * <p>A value, compared by what it holds. It travels inside a reading, which is compared the same
 * way, and an identity that told two equal environments apart would make a name's meaning depend on
 * which copy of them a caller had.
 */
final class BindingEnvironment {

    private final Map<BindingId, TermPath> roots;
    /** What one application of a closure handed a parameter: one of the values written out, which
     *  names nothing, so it is read the same wherever it is read. */
    private final Handed handed;
    /** What every other name bound on the way here holds, and where it was bound. */
    private final Bindings bound;
    private final ElementBindings elements;
    /** What the values built here are defined as, and where a definition is read: whichever tree
     *  this is of, the definitions are in the one an analysis reads. */
    private final ValueDefinitions values;
    private final boolean callsStand;
    /** The lookup that picked out the entry each such name is the value of: the name is read of
     *  that entry and no other. By the name and not by the element it stands at, since two names
     *  for entries of one map are two entries at one element. */
    private final Map<BindingId, InputReads.EntryLookedUp> selected;
    /** The lookup each name opens: the call that asked a map for a key, whose answer the arm
     *  binding the name is under holds the value of. */
    private final Map<BindingId, InputReads.ArmOpened> opened;
    /** The place inside what a dependency answered each such name is the value at, for a name
     *  given the entry a lookup in a map filed from an answer's list picked out. */
    private final Map<BindingId, InputReads.AnAnswerAt> answered;
    /** {@link #hashCode}, worked out the first time it is asked: nothing here changes, and what
     *  it is worked out from is every value bound, which a reader asking it of one environment
     *  many times would otherwise walk each time. Nought where it has not been. */
    private int hash;
    /** {@link #hashButForWhatIsHanded}, worked out the first time it is asked, for the same
     *  reason as {@link #hash}: a reading kept is found by it, once for each time it is asked
     *  for. Nought where it has not been. */
    private int hashWithoutWhatWasHanded;
    /**
     * The hash of {@link #elements} and {@link #values}, shared by every environment made from
     * this one, which holds the same two.
     *
     * <p>Both hold the trees of a body and of the values it builds, so their hash is a walk of
     * all of them. An environment is made at every name a reading follows, and one that worked the
     * hash out again would walk every tree the body holds once per name followed.
     */
    private final HeldHash heldHash;

    /** The hash of what a body holds, worked out the first time an environment holding it is
     *  asked for one, and not before: most environments are never asked. */
    private static final class HeldHash {

        private final ElementBindings elements;
        private final ValueDefinitions values;
        /** Nought where it has not been worked out; worked out again, it is the same number. */
        private int hash;

        HeldHash(ElementBindings elements, ValueDefinitions values) {
            this.elements = elements;
            this.values = values;
        }

        int get() {
            int h = hash;
            if (h == 0) {
                h = Objects.hash(elements, values);
                hash = h;
            }
            return h;
        }
    }

    /**
     * What the applications on the way here handed, and the hash of all of it, which is its
     * {@link Map#hashCode}: worked out as each value is handed, once for that value.
     *
     * <p>Two environments that are one application apart differ in what it handed and in nothing
     * else, and an environment is asked for its hash where a reading is kept by it. Hashed by the
     * names alone, every application of a closure over the values written out is one hash, and
     * telling them apart walks the values each time two of them meet.
     */
    static final class Handed {

        static final Handed NONE = new Handed(Map.of(), 0, null, null);

        private final Map<BindingId, Core> values;
        private final int hash;
        private final Handed parent;
        private final BindingId step;
        /** How many applications there were on the way here: none for {@link #NONE}, which every
         *  application comes from. */
        private final int depth;

        private Handed(Map<BindingId, Core> values, int hash, Handed parent, BindingId step) {
            this.values = values;
            this.hash = hash;
            this.parent = parent;
            this.step = step;
            this.depth = parent == null ? 0 : parent.depth + 1;
        }

        /** This, with {@code binding} handed {@code value} in place of whatever it held. */
        Handed with(BindingId binding, Core value) {
            Map<BindingId, Core> wider = new LinkedHashMap<>(values);
            Core was = wider.put(binding, value);
            int entry = binding.hashCode() ^ value.hashCode();
            return new Handed(Map.copyOf(wider),
                    hash - (was == null ? 0 : binding.hashCode() ^ was.hashCode()) + entry,
                    this, binding);
        }

        /**
         * What {@code binding} was handed here, or null.
         *
         * <p>Not a reading that a {@link Watch} sees: a reading asks {@link Watch#read}, which
         * asks this once it has placed the read. Whoever calls this directly is answering a
         * question about the values handed and not reading one.
         */
        Core unwatched(BindingId binding) {
            return values.get(binding);
        }

        /** Where a read of {@code binding} here stands to the environment {@code began} a watch
         *  on. */
        private Placing placing(Handed began, BindingId binding) {
            boolean handedSince = false;
            for (Handed each = this; each != null; each = each.parent) {
                if (each == began) {
                    return handedSince ? Placing.HANDED_SINCE : Placing.AS_BEGUN;
                }
                handedSince |= binding.equals(each.step);
            }
            // Not reached from here, whatever was handed on the way up: a step that hands the name
            // in an environment apart from the one the watch began on is not a step since it.
            return Placing.OFF_THE_WAY;
        }

        /**
         * The names handed on the way from the environment {@code began} to this one, or null where
         * this does not come from it. A name in the answer is handed again since: what a reading
         * made here was answered of it is no answer of {@code began}.
         *
         * <p>The same walk as {@link #placing}, once for a set and not once for each name in it.
         * It goes up as many applications as there are between the two and no further: an
         * environment with fewer applications than {@code began} does not come from it.
         */
        Steps stepsSince(Handed began) {
            if (this == began) {
                return Steps.NONE;
            }
            if (depth < began.depth) {
                return null;
            }
            Since last = lastSince;
            if (last != null && last.began() == began) {
                return last.steps();
            }
            Set<BindingId> steps = new HashSet<>();
            Handed each = this;
            while (each.depth > began.depth) {
                AskedNames.counted(3, 1);
                steps.add(each.step);
                each = each.parent;
            }
            if (each != began) {
                return null;
            }
            Steps made = new Steps(steps);
            lastSince = new Since(began, made);
            return made;
        }

        /** The steps since an ancestor, which is a fact of this application and the ancestor and
         *  of nothing else. */
        private record Since(Handed began, Steps steps) {}

        /** The last one asked, held by this application and so for as long as it is: a watch
         *  taking in again from an application it took in from before does not walk to the ancestor
         *  again, and holds no record of the applications it met to know it. Replaced whole, so
         *  that other threads see one or the other; an ancestor is held already, by the parent. */
        private volatile Since lastSince;

        /**
         * Whether the names are handed the same here and in {@code other}.
         *
         * <p>Two applications hand a name differently only where a step on the way from the one
         * they share hands it, so those steps are the names looked at, and what either holds apart
         * from them is not. Where the reading asked of no name, nothing is looked at.
         */
        boolean agreesOn(AskedNames names, Handed other) {
            if (this == other || !names.hasNames()) {
                return true;
            }
            Handed mine = this;
            Handed theirs = other;
            while (mine != theirs) {
                if (mine.depth >= theirs.depth) {
                    if (differsOn(mine.step, names, other)) {
                        return false;
                    }
                    mine = mine.parent;
                } else {
                    if (differsOn(theirs.step, names, other)) {
                        return false;
                    }
                    theirs = theirs.parent;
                }
            }
            return true;
        }

        private boolean differsOn(BindingId name, AskedNames names, Handed other) {
            AskedNames.counted(1, 1);
            return names.contains(name)
                    && !Objects.equals(values.get(name), other.values.get(name));
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            Watch.compared();
            return other instanceof Handed that && hash == that.hash
                    && values.equals(that.values);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public String toString() {
            return values.toString();
        }
    }

    /**
     * Where a read of a name's handed value stands to the environment a watch began on.
     *
     * <p>Every read is one of these three, so a watch that places a read places all of them: a
     * read that is none is not a read the watch may ignore, and {@link #OFF_THE_WAY} says so.
     */
    private enum Placing {

        /** Made on the way from the environment the watch began on, with the name not handed
         *  since: what it was answered is what the environment began with, and what the reading
         *  asked after. */
        AS_BEGUN,

        /** Made on the way from it, with the name handed a value since: the reading decided that
         *  value itself, and it asked nothing of what was handed before. */
        HANDED_SINCE,

        /** Made in an environment that does not come from the one the watch began on: an
         *  ancestor of it, or one made apart from it. What it was answered is no answer of the
         *  environment another reading is compared with, so nothing the watch says would hold of
         *  it. */
        OFF_THE_WAY
    }

    /**
     * A reading that is asking which of the values an application handed matter to it.
     *
     * <p>Environments made while it runs are made from the one it started on, and a name handed a
     * value in one of them is either handed it by a step made since, which the reading decides for
     * itself, or by the environment it started on, which is what it asks after and what another
     * environment is asked to agree with. A hand comparing environments as wholes, or one that
     * cannot be placed, says the reading is not one to be told apart by those answers alone.
     */
    static final class Watch {

        private static final ThreadLocal<Watch> RUNNING = new ThreadLocal<>();

        private final Handed started;
        /** The names this reading read itself, which were answered as {@link #started} has them. */
        private final Set<BindingId> asked = new HashSet<>();
        /** What the readings taken in asked, or null where none was: most watches take in none. */
        private Takings takings;
        private boolean unsure;

        private Watch(Handed started) {
            this.started = started;
        }

        /** What {@code reading} comes to, and what it asked of {@code on}'s handed values, which
         *  is {@link HandedAnswers#UNTOLD} where it cannot be told by those alone.
         *
         *  <p>A reading inside another is watched on its own, and what it asked is then asked by
         *  the one it is inside as well, placed from where the inner one began. */
        static <T> Watched<T> over(BindingEnvironment on, Supplier<T> reading) {
            Watch outer = RUNNING.get();
            Watch watch = new Watch(on.handed);
            RUNNING.set(watch);
            try {
                T result = reading.get();
                AskedNames names = watch.unsure ? AskedNames.NONE
                        : AskedNames.of(watch.asked,
                                watch.takings == null ? List.of() : watch.takings.sets);
                if (outer != null) {
                    outer.note(on.handed, names, watch.unsure);
                }
                return new Watched<>(result,
                        watch.unsure ? HandedAnswers.UNTOLD : new HandedAnswers(on.handed, names));
            } finally {
                if (outer == null) {
                    RUNNING.remove();
                } else {
                    RUNNING.set(outer);
                }
            }
        }

        /** What a reading taken again asked, asked of the watch running now as the reading it
         *  stands for would have. */
        static void replay(BindingEnvironment at, HandedAnswers answers) {
            Watch watch = RUNNING.get();
            assert !answers.toldApart() || answers.holdsOf(at)
                    : "a reading is taken again where what it asked is handed what it was handed";
            if (watch != null) {
                watch.note(at.handed, answers.names(), !answers.toldApart());
            }
        }

        /**
         * What was asked of the values handed in {@code in}, noted as this watch notes a read
         * there: the names asked are taken in as they are, but for the ones handed again on the
         * way from where this began to {@code in}, and are none of this one's where {@code in}
         * does not come from there.
         *
         * <p>Placed once for the set and not for each name, and the set is shared and not copied
         * ({@link AskedNames}).
         */
        private void note(Handed in, AskedNames names, boolean notTold) {
            if (notTold) {
                unsure = true;
                return;
            }
            if (!names.hasNames()) {
                return;
            }
            AskedNames.counted(2, 1);
            Steps since = in.stepsSince(started);
            if (since == null) {
                unsure = true;
                return;
            }
            if (takings == null) {
                takings = new Takings();
            }
            takings.add(takings.projection(names, since));
        }

        static boolean running() {
            return RUNNING.get() != null;
        }

        static void compared() {
            Watch watch = RUNNING.get();
            if (watch != null) {
                watch.unsure = true;
            }
        }

        /**
         * What {@code binding} was handed in {@code in}, which a watch running on this thread
         * takes note of.
         *
         * <p>The one way a value that was handed is read. A read the watch cannot place makes it
         * unsure, so that it is neither left without that read nor taken for one that holds of
         * every reading it is compared with.
         */
        private static Core read(Handed in, BindingId binding) {
            Core answer = in.unwatched(binding);
            Watch watch = RUNNING.get();
            if (watch != null) {
                switch (in.placing(watch.started, binding)) {
                    case AS_BEGUN -> watch.asked.add(binding);
                    case HANDED_SINCE -> { }
                    case OFF_THE_WAY -> watch.unsure = true;
                }
            }
            return answer;
        }
    }

    /**
     * The names handed on the way from one application to another, compared by what they are and
     * with the hash worked out once: a set is asked for its hash at each use, which walks it.
     */
    static final class Steps {

        static final Steps NONE = new Steps(Set.of());

        private final Set<BindingId> names;
        private final int hash;

        Steps(Set<BindingId> names) {
            this.names = names;
            this.hash = names.hashCode();
        }

        Set<BindingId> names() {
            return names;
        }

        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof Steps that && hash == that.hash
                    && names.equals(that.names));
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    /** A set of names asked, by what object it is, and the names left out of it, by what they are. */
    private record Without(AskedNames names, Steps out) {

        @Override
        public boolean equals(Object other) {
            return other instanceof Without that && names == that.names && out.equals(that.out);
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(names) + out.hashCode();
        }
    }

    /**
     * What one watch took in, and how each came to be.
     *
     * <p>What is kept is what the watch took in, and not the applications it met: those are made
     * for the occasion and let go, and what was asked of one that handed nothing the watch was
     * told of is nothing to keep. A set left out of the same names, whichever applications they
     * came from, is the one set; a set that is no different without them is itself, and is not
     * kept.
     */
    private static final class Takings {

        /** The sets taken in, as each stands to where the watch began, each once. */
        final List<AskedNames> sets = new ArrayList<>();
        private final Set<AskedNames> distinct = Collections.newSetFromMap(new IdentityHashMap<>());
        private Map<Without, AskedNames> projected;

        /** {@code names} as it stands to where the watch began, which is without the names handed
         *  again on the way ({@code since}). */
        AskedNames projection(AskedNames names, Steps since) {
            if (since.names().isEmpty()) {
                return names;
            }
            Without key = new Without(names, since);
            AskedNames kept = projected == null ? null : projected.get(key);
            if (kept != null) {
                return kept;
            }
            AskedNames made = names.without(since.names());
            if (made != names) {
                if (projected == null) {
                    projected = new HashMap<>();
                }
                projected.put(key, made);
                AskedNames.counted(4, 1);
            }
            return made;
        }

        void add(AskedNames passed) {
            if (passed.hasNames() && distinct.add(passed)) {
                sets.add(passed);
            }
        }
    }

    /** What {@code binding} was handed on the way here, or null. */
    private Core handedTo(BindingId binding) {
        return Watch.read(handed, binding);
    }

    /** Whether every name of {@code names} is handed here what it is handed in the application
     *  {@code began}: the question {@link HandedAnswers} asks. Unwatched. */
    boolean handedAgrees(Handed began, AskedNames names) {
        return began.agreesOn(names, handed);
    }

    /**
     * Whether {@code that} is this but for what was handed.
     *
     * <p>A value bound since the last of it was handed is read with the same values handed as is
     * read here, so where that is so of both, its reading may differ in them as well. One bound
     * before a value was handed is read without it: what it reads is no answer of this environment,
     * and has to be the same.
     */
    boolean sameButForWhatIsHanded(BindingEnvironment that) {
        return this == that || (callsStand == that.callsStand
                && roots.equals(that.roots)
                && bound.alike(that.bound, (mine, theirs) -> {
                    boolean handedAsHere = mine.isHandedWhat(this);
                    return handedAsHere == theirs.isHandedWhat(that) && (handedAsHere
                            ? mine.sameButForWhatIsHanded(theirs) : mine.equals(theirs));
                })
                && selected.equals(that.selected)
                && opened.equals(that.opened)
                && answered.equals(that.answered)
                && (elements == that.elements || elements.equals(that.elements))
                && (values == that.values || values.equals(that.values)));
    }

    /** Whether the values handed here are the very ones handed to {@code that}: none was handed on
     *  the way from the one to the other. */
    boolean isHandedWhat(BindingEnvironment that) {
        return handed == that.handed;
    }

    /** {@link #hashCode} but for what was handed. */
    int hashButForWhatIsHanded() {
        int h = hashWithoutWhatWasHanded;
        if (h == 0) {
            h = Objects.hash(roots, bound.each().keySet(), heldHash.get(), callsStand,
                    selected.keySet(), opened.keySet(), answered.keySet());
            hashWithoutWhatWasHanded = h;
        }
        return h;
    }

    /** What is known where nothing has been bound yet but the names standing at {@code roots}. */
    BindingEnvironment(Map<BindingId, TermPath> roots, ElementBindings elements,
                       ValueDefinitions values, boolean callsStand) {
        this(Map.copyOf(roots), Handed.NONE, Bindings.NONE, elements, values,
                new HeldHash(elements, values), callsStand, Map.of(), Map.of(), Map.of());
    }

    private BindingEnvironment(Map<BindingId, TermPath> roots, Handed handed,
                               Bindings bound, ElementBindings elements,
                               ValueDefinitions values, HeldHash heldHash, boolean callsStand,
                               Map<BindingId, InputReads.EntryLookedUp> selected,
                               Map<BindingId, InputReads.ArmOpened> opened,
                               Map<BindingId, InputReads.AnAnswerAt> answered) {
        this.selected = selected;
        this.opened = opened;
        this.answered = answered;
        this.roots = roots;
        this.handed = handed;
        this.bound = bound;
        this.elements = elements;
        this.values = Objects.requireNonNull(values,
                "a reading says what the values it meets are defined as, if none");
        this.heldHash = heldHash;
        this.callsStand = callsStand;
    }

    /** What the values built here are defined as, and where a definition is read. */
    ValueDefinitions values() {
        return values;
    }

    /** Whether the bodies read here read the order their lists hold their elements in. */
    OrderOfElements order() {
        return elements.order();
    }

    /**
     * The construction {@code binding} names, where it names what an {@code if ... as} built and
     * stands only where the building succeeded, or null. What a run works out to give it its value
     * is what the attempt worked out, and the attempt ends no run of its own: a value it refused
     * takes the other arm. Only the name the attempt writes: a name given the whole
     * {@code if ... as} is given whichever arm it answers.
     */
    Denotation builtFor(BindingId binding) {
        return (bound.of(binding) instanceof Bindings.Bound(var as, var how)
                && how == Bindings.How.BUILT_BY_AN_ATTEMPT) ? as : null;
    }

    /**
     * Whether {@code construct} is what an attempt bound on the way here built, read where the
     * name the attempt writes stands for it ({@link #builtFor}): the attempt makes it, and a value
     * it refuses takes the other arm rather than ending the run.
     */
    boolean builtByAnAttempt(Core.Construct construct) {
        for (Bindings.Bound each : bound.each().values()) {
            if (each.how() == Bindings.How.BUILT_BY_AN_ATTEMPT
                    && each.as().value() == construct) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where {@code binding} came from, as the one ordering of the facts held here
     * ({@link BindingRole}).
     *
     * <p>Every reader of these facts asks this rather than the three of them, so that which of them
     * wins is settled once. Read separately, the winner is whichever the reader looked at first, and
     * a binding that is more than one of these — a closure parameter of a walk joined to the one
     * before it is handed an element and bound to what the earlier closure made — comes back
     * differently to each of them.
     */
    BindingRole roleOf(BindingId binding) {
        TermPath root = roots.get(binding);
        if (root != null) {
            return new BindingRole.Root(root);
        }
        // The element an application handed it, before the container it is an element of: on this
        // application the name is that one value.
        Core given = handedTo(binding);
        if (given != null) {
            return new BindingRole.WrittenOut(given);
        }
        List<HeldIn> containers = elements.containersOf(binding);
        if (containers.size() == 1) {
            return new BindingRole.Element(containers.get(0));
        }
        if (containers.size() > 1) {
            return new BindingRole.ElementOfSeveral(containers);
        }
        return switch (bound.of(binding)) {
            case null -> new BindingRole.Unknown();
            case Bindings.Bound(var as, var how) -> switch (how) {
                case GIVEN_BY_THE_BODY, BUILT_BY_AN_ATTEMPT -> new BindingRole.Alias(as);
                case HANDED_OVER -> new BindingRole.HandedOver(as);
            };
        };
    }

    /**
     * What {@code binding} holds, however it was bound, whatever else it is: a closure's parameter
     * handed a value is that value on the application a reading is on, and is an element of the
     * container the closure is applied over as well. Null where nothing bound it on the way here.
     */
    Denotation boundTo(BindingId binding) {
        return bound.of(binding) instanceof Bindings.Bound(var as, var _) ? as : null;
    }

    /** What {@code binding} was handed on the way here ({@link BindingRole.HandedOver}), whatever
     *  else it is, or null. */
    Denotation handedOverTo(BindingId binding) {
        return (bound.of(binding) instanceof Bindings.Bound(var as, var how)
                && how == Bindings.How.HANDED_OVER) ? as : null;
    }

    /** Whether any name was handed a value on the way here ({@link #handedOverTo}). */
    boolean handsAnyOver() {
        return bound.anyHandedOver();
    }

    /**
     * What the body gave {@code binding}, a name standing at a position of the input — or null
     * where it stands at none or was given nothing. A name taken off a value standing for an
     * element stands at a place inside the element, and is that element's: the position says the
     * place, and what it was given says whose.
     */
    Denotation givenWhereItStands(BindingId binding) {
        return (roots.containsKey(binding) && handedOverTo(binding) == null) ? boundTo(binding)
                : null;
    }

    /** What the operations applying the closure {@code binding} is a parameter of hand it, each
     *  container and how, whatever else the name has come to stand for on the way here. */
    List<HeldIn> handedFrom(BindingId binding) {
        return elements.containersOf(binding);
    }

    /** Which calls of the language's operations handed the closure {@code binding} is a
     *  parameter of what it holds ({@link ElementBindings#handedBy}). */
    Set<ACallOfAnOperation> handedBy(BindingId binding) {
        return elements.handedBy(binding);
    }

    /** The containers the closure {@code binding} is a parameter of is applied over, where every
     *  application of it is an operation's ({@link ElementBindings#enteredOver}). */
    List<Core> enteredOver(BindingId binding) {
        return elements.enteredOver(binding);
    }

    /** Every use of the closure {@code binding} is a parameter of, or null where no operation
     *  applies it ({@link ElementBindings#usesOf}). */
    ClosureUses usesOf(BindingId binding) {
        return elements.usesOf(binding);
    }

    /** Where in the element handed to {@code binding} the value a walk answered stands, or null
     *  where the walk answered no place of it ({@link ElementProjection}). */
    ElementAnswer answerAt(BindingId binding) {
        return elements.answerAt(binding);
    }

    /** What the walk handing {@code element} its elements answers, where an expansion wrote that
     *  down ({@link ElementBindings#assembledAt}). */
    ElementBindings.AssembledWalk assembledAt(BindingId element) {
        return elements.assembledAt(element);
    }

    /** What each binding the body made holds, over the whole of it. */
    Map<BindingId, Core> heldByTheBody() {
        return elements.held();
    }

    ElementProjection projectionAt(BindingId binding) {
        return elements.projectionAt(binding);
    }

    /**
     * What the body binds {@code binding} to, wherever it does, or null where it binds it nowhere.
     *
     * <p>Beside {@link #roleOf} and not one of the facts it orders. That one answers what a name
     * means where it is read, and the way to a name is the way this walk came; this answers where a
     * container's elements are, and a container built by one operation and handed to the next is
     * bound beside the closure that reads it rather than above it — so the way to it is not the way
     * here. Read for that one question ({@link InputPath}), where nothing bound the name on the way
     * here, and for no other: given to a reader after what a name means, it would answer with a
     * binding the reader never passed.
     */
    Core boundAnywhereInTheBody(BindingId binding) {
        return elements.boundTo(binding);
    }

    /**
     * What a walk asking {@code question} about {@code part} of what {@code binding} holds may do
     * there ({@link ElementStep}).
     *
     * <p>The edge itself does not come back. What one licenses depends on what is being asked, and a
     * walk that held an edge would be answering that for itself beside the one place that answers it
     * ({@link souther.compiler.check.ElementProvenance#stepFrom}).
     */
    ElementStep stepFrom(BindingId binding, ElementQuestion question, HeldIn.Part part) {
        return elements.provenance().stepFrom(binding, question, part);
    }

    /**
     * Whether an operation the language defines the meaning of is left standing in this tree.
     *
     * <p>It is in the representation a declaration's own rules are read in and it is not in the one
     * that runs. A call left standing names no location, which is an answer where such a tree is
     * what was handed over and a fault in the caller where it is not.
     */
    boolean callsStand() {
        return callsStand;
    }

    /**
     * The same, with {@code binding} holding {@code value} the way {@code how} says.
     *
     * <p>What the name is given is held as it was written: a build of a value is read as its
     * definition, in the reading a definition is read in, by the one place that says what a name
     * stands for ({@link InputReads#meaningOf}).
     *
     * <p>A name handed a value stands at no position, whatever it was on an earlier way into the
     * body it is a parameter of. One the body gave a value may stand at a position as well, which
     * is where the value stands.
     */
    BindingEnvironment binding(BindingId binding, Denotation value, Bindings.How how) {
        Map<BindingId, TermPath> standing = roots;
        if (how == Bindings.How.HANDED_OVER && roots.containsKey(binding)) {
            Map<BindingId, TermPath> fewer = new LinkedHashMap<>(roots);
            fewer.remove(binding);
            standing = Map.copyOf(fewer);
        }
        return new BindingEnvironment(standing, handed,
                bound.with(binding, new Bindings.Bound(value, how)), elements, values, heldHash,
                callsStand, selected, opened, answered);
    }

    /** The same, over a tree that keeps the language's operations standing as calls, which the
     *  body of what a call names is, as the call reads it. */
    BindingEnvironment overStandingCalls() {
        return new BindingEnvironment(roots, handed, bound, elements, values, heldHash,
                true, selected, opened, answered);
    }

    /** The same, with {@code binding} an element of the container {@code held} names, as a
     *  parameter an operation hands the elements of a container is. */
    BindingEnvironment holdingAnElement(BindingId binding, HeldIn held) {
        ElementBindings wider = elements.and(new ElementBindings(Map.of(binding, List.of(held)),
                Map.of(), ElementProvenance.NONE, Map.of()));
        return new BindingEnvironment(roots, handed, bound, wider, values,
                new HeldHash(wider, values), callsStand, selected, opened, answered);
    }

    /** The same, with {@code binding} standing at {@code path}. */
    BindingEnvironment naming(BindingId binding, TermPath path) {
        Map<BindingId, TermPath> wider = new LinkedHashMap<>(roots);
        wider.put(binding, path);
        return new BindingEnvironment(Map.copyOf(wider), handed, bound, elements, values,
                heldHash, callsStand, selected, opened, answered);
    }

    /** The same, with {@code binding} standing at {@code place}, inside what a dependency
     *  answered. */
    BindingEnvironment namingAPlaceInAnAnswer(BindingId binding, InputReads.AnAnswerAt place) {
        Map<BindingId, InputReads.AnAnswerAt> wider = new LinkedHashMap<>(answered);
        wider.put(binding, place);
        return new BindingEnvironment(roots, handed, bound, elements, values, heldHash,
                callsStand, selected, opened, Map.copyOf(wider));
    }

    /** The place inside what a dependency answered {@code binding} stands at, or null where it
     *  stands at none. */
    InputReads.AnAnswerAt placeInAnAnswer(BindingId binding) {
        return answered.get(binding);
    }

    /**
     * The same, where {@code binding} is the value of the entry {@code entry} names: a statement
     * about it holds of that entry and of no other element of the container.
     */
    BindingEnvironment selecting(BindingId binding, InputReads.EntryLookedUp entry) {
        Map<BindingId, InputReads.EntryLookedUp> wider = new LinkedHashMap<>(selected);
        wider.put(binding, entry);
        return new BindingEnvironment(roots, handed, bound, elements, values, heldHash,
                callsStand, Map.copyOf(wider), opened, answered);
    }

    /** The entries names are the value of, by the name. */
    Map<BindingId, InputReads.EntryLookedUp> selected() {
        return selected;
    }

    /** The same, where {@code binding} is what the lookup {@code lookup} found under its key. */
    BindingEnvironment opening(BindingId binding, InputReads.ArmOpened lookup) {
        Map<BindingId, InputReads.ArmOpened> wider = new LinkedHashMap<>(opened);
        wider.put(binding, lookup);
        return new BindingEnvironment(roots, handed, bound, elements, values, heldHash,
                callsStand, selected, Map.copyOf(wider), answered);
    }

    /** What {@code binding} is the value of, or null where it is no such name. */
    InputReads.ArmOpened openedBy(BindingId binding) {
        return opened.get(binding);
    }

    /**
     * The same, on the application of a closure that hands {@code binding} {@code value}: one of
     * the values a container was written with, naming no binding of its own.
     */
    BindingEnvironment handing(BindingId binding, Core value) {
        return new BindingEnvironment(roots, handed.with(binding, value), bound, elements,
                values, heldHash, callsStand, selected, opened, answered);
    }

    /**
     * The same, where another body is read as well, the one a call names: what that body binds to
     * the elements of what, beside what this one does. Its bindings are its own, so none of them is
     * one of these — and the values it builds are defined beside the ones this one does.
     */
    BindingEnvironment entering(ElementBindings called) {
        ElementBindings joined = elements.and(called);
        ValueDefinitions defined = values.and(called);
        return new BindingEnvironment(roots, handed, bound.inABodyEntered(), joined, defined,
                new HeldHash(joined, defined), callsStand, selected, opened, answered);
    }

    /** Which entering of a body the names here are of ({@link Bindings#entered}). */
    Object entered() {
        return bound.entered();
    }

    /** The parameters as positions, which is what a name in a tree stands for. */
    static Map<BindingId, TermPath> rooted(Map<BindingId, String> named) {
        Map<BindingId, TermPath> out = new LinkedHashMap<>();
        named.forEach((binding, name) -> out.put(binding, TermPath.of(name)));
        return out;
    }

    @Override
    public boolean equals(Object other) {
        return this == other
                || (other instanceof BindingEnvironment that
                        && callsStand == that.callsStand
                        && roots.equals(that.roots)
                        && handed.equals(that.handed)
                        && bound.alike(that.bound, InputReads::equals)
                        && selected.equals(that.selected)
                        && opened.equals(that.opened)
                        && answered.equals(that.answered)
                        && (elements == that.elements || elements.equals(that.elements))
                        && (values == that.values || values.equals(that.values)));
    }

    /**
     * Of what {@link #equals} compares, the parts that are cheap to hash.
     *
     * <p>What is bound is hashed as {@link Bindings#hashOfWhatIsBound} says: two environments the
     * body gave the same names different values in are told apart by {@link #equals}. What the body
     * holds is the hash worked out once, where it was first held ({@link #heldHash}), and what was
     * handed is hashed by the values too, each worked out once as it was handed
     * ({@link Handed}).
     */
    @Override
    public int hashCode() {
        int h = hash;
        if (h == 0) {
            // What was handed, whose hash was worked out as each value was handed, and the names
            // of what was selected, as of what was bound: what each of those is picked out by is
            // a tree, and equality reads it where a hash would walk it for every environment made.
            h = Objects.hash(roots, handed, bound.hashOfWhatIsBound(), heldHash.get(), callsStand,
                    selected.keySet(), opened.keySet(), answered.keySet());
            hash = h;
        }
        return h;
    }

    @Override
    public String toString() {
        Watch.compared();
        return "BindingEnvironment[roots=" + roots + ", handed=" + handed + ", bound="
                + bound
                + ", elements=" + elements + ", callsStand=" + callsStand
                + ", selected=" + selected + ", opened=" + opened.keySet() + "]";
    }
}
