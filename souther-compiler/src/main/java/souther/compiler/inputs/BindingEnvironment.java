package souther.compiler.inputs;

import souther.compiler.check.ClosureUses;
import souther.compiler.check.ElementAnswer;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.ElementProvenance;
import souther.compiler.check.OrderOfElements;
import souther.compiler.core.Core;
import souther.compiler.types.ACallOfAnOperation;
import souther.compiler.types.BindingId;
import souther.compiler.types.ValueName;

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
 * What is known of the names in a tree, as answers to the questions a walk over them asks: all of
 * what a reading is but for which choices it takes ({@link ChoicesTaken}).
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
 * <p><b>And all of what it is, is one value.</b> What bound a name last says everything there is to
 * say of it ({@link WhatANameIs}), and there is one place a name is bound
 * ({@link #binding}): nothing here is said of a name beside what binds it, so nothing is left said
 * of what it was before.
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

    /** What is known of the body, the same for every name bound in it. */
    private final BodyRead body;
    /** What each name in force is. */
    private final Bindings bound;
    /** Of the names an application handed one of the values written out, which value: one that
     *  names nothing, so it is read the same wherever it is read. An index of the names that are
     *  such a value now, kept by {@link #binding} and {@link #handing}, for the question which of
     *  them a reading asked after ({@link Watch}). */
    private final Handed handed;
    /** What was bound when {@link #handed} came to be what it is. */
    private final Bindings boundBeforeHanded;
    /** Whether any name was handed a value on the way here. */
    private final boolean handsAnyOver;
    /** Whether an application of a closure handed any name what it is on the way here. */
    private final boolean onAnApplication;
    /** The body last entered on the way here: by a call, or by what handed a name of it a value.
     *  No part of what this is. */
    private final Entered entered;
    /** {@link #hashCode}, worked out the first time it is asked, since it is asked wherever a
     *  reading is a key. Nought where it has not been. */
    private int hash;
    private final KnownAlike equalTo = new KnownAlike();
    /** The reading of this that takes no choice ({@link #reading}), once it was asked for. */
    private InputReads reading;
    /** {@link #butForWhatIsHanded}, once it was asked. */
    private BindingEnvironment butForWhatIsHanded;

    /** One entering of a body, told from every other and from nothing else. */
    private static final class Entered {}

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

        /** What stands for whatever was handed where that is left out
         *  ({@link BindingEnvironment#butForWhatIsHanded}): equal to itself, and to nothing that
         *  was handed or not. Its hash is no hash of an empty map, which tells it from
         *  {@link #NONE}. */
        private static final Handed LEFT_OUT = new Handed(Map.of(), 1, null, null);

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

        /** This, with {@code binding} bound to something that is no value handed: a step since
         *  this, as handing it another is, and this itself where it was handed none. */
        Handed without(BindingId binding) {
            Core was = values.get(binding);
            if (was == null) {
                return this;
            }
            Map<BindingId, Core> fewer = new LinkedHashMap<>(values);
            fewer.remove(binding);
            return new Handed(Map.copyOf(fewer), hash - (binding.hashCode() ^ was.hashCode()),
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

    /** Whether the values handed here are the very ones handed to {@code that}: none was handed on
     *  the way from the one to the other. */
    boolean isHandedWhat(BindingEnvironment that) {
        return handed == that.handed;
    }

    /**
     * What this is but for the values handed on the way to it: a value like any other, equal to
     * another's where the two are the same but for those.
     *
     * <p>To be compared and not to be read in. A reading that asked of what was handed only what
     * two environments answer alike ({@link HandedAnswers}) comes to the same in both where these
     * are equal, and that is all this is for. Whether they are is asked of the two values, which
     * hold everything it turns on, and not of the environments with the question where each stands
     * carried beside them: so it is an equality, and is held to what one is.
     */
    BindingEnvironment butForWhatIsHanded() {
        BindingEnvironment made = butForWhatIsHanded;
        if (made == null) {
            made = new BindingEnvironment(body, bound.butForWhatIsHanded(boundBeforeHanded, this),
                    Handed.LEFT_OUT, boundBeforeHanded, handsAnyOver, onAnApplication, entered);
            butForWhatIsHanded = made;
        }
        return made;
    }

    /** What is known where nothing has been bound yet but the names standing at {@code roots}. */
    BindingEnvironment(Map<BindingId, TermPath> roots, BodyRead body) {
        this(Bindings.standingAt(roots), body);
    }

    private BindingEnvironment(Bindings bound, BodyRead body) {
        this(body, bound, Handed.NONE, bound, false, false, new Entered());
    }

    private BindingEnvironment(BodyRead body, Bindings bound, Handed handed,
                               Bindings boundBeforeHanded, boolean handsAnyOver,
                               boolean onAnApplication, Entered entered) {
        this.body = body;
        this.bound = bound;
        this.handed = handed;
        this.boundBeforeHanded = boundBeforeHanded;
        this.handsAnyOver = handsAnyOver;
        this.onAnApplication = onAnApplication;
        this.entered = entered;
    }

    /** This with {@code body} for what is known of the body. */
    private BindingEnvironment in(BodyRead body, Entered entered) {
        return new BindingEnvironment(body, bound, handed, boundBeforeHanded, handsAnyOver,
                onAnApplication, entered);
    }

    /**
     * The reading in these names that takes no choice.
     *
     * <p>One for each environment, which keeps what it was asked ({@link InputReads#pathOf}): a
     * value a name holds is read in it by every reader that comes to the value with no choice
     * taken.
     */
    InputReads reading() {
        InputReads made = reading;
        if (made == null) {
            made = new InputReads(this, ChoicesTaken.NONE);
            reading = made;
        }
        return made;
    }

    /** What the values built here are defined as, and where a definition is read. */
    ValueDefinitions values() {
        return body.values();
    }

    /** What the declarations put under the parameters. */
    DeclaredInput declared() {
        return body.declared();
    }

    /** The behaviors a row stands in for. */
    souther.compiler.carrier.Membership<ValueName.Behavior> dependencies() {
        return body.dependencies();
    }

    /** Whether the bodies read here read the order their lists hold their elements in. */
    OrderOfElements order() {
        return body.elements().order();
    }

    /**
     * The construction {@code binding} names, where it names what an {@code if ... as} built and
     * stands only where the building succeeded, or null. What a run works out to give it its value
     * is what the attempt worked out, and the attempt ends no run of its own: a value it refused
     * takes the other arm. Only the name the attempt writes: a name given the whole
     * {@code if ... as} is given whichever arm it answers.
     */
    Denotation builtFor(BindingId binding) {
        return holdingOf(binding).built();
    }

    /**
     * Whether {@code construct} is what an attempt bound on the way here built, read where the
     * name the attempt writes stands for it ({@link #builtFor}): the attempt makes it, and a value
     * it refuses takes the other arm rather than ending the run.
     */
    boolean builtByAnAttempt(Core.Construct construct) {
        for (WhatANameIs each : bound.lookedFor().values()) {
            if (each.built() instanceof Denotation built && built.value() == construct) {
                return true;
            }
        }
        return false;
    }

    /** What {@code binding} is as what bound it last says, or that nothing is said of it. */
    WhatANameIs holdingOf(BindingId binding) {
        WhatANameIs held = bound.of(binding);
        return held == null ? WhatANameIs.NOTHING_SAID : held;
    }

    /** Whether anything on the way here bound {@code binding}. */
    boolean binds(BindingId binding) {
        return bound.of(binding) != null;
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
        WhatANameIs held = holdingOf(binding);
        if (held.at().isPresent()) {
            return new BindingRole.Root(held.at().get());
        }
        // The element an application handed it, before the container it is an element of: on this
        // application the name is that one value.
        Core given = handedTo(binding);
        if (given != null) {
            return new BindingRole.WrittenOut(given);
        }
        List<HeldIn> containers = body.elements().containersOf(binding);
        if (containers.size() == 1) {
            return new BindingRole.Element(containers.get(0));
        }
        if (containers.size() > 1) {
            return new BindingRole.ElementOfSeveral(containers);
        }
        if (held.given().isEmpty()) {
            return new BindingRole.Unknown();
        }
        Denotation value = held.given().get().value();
        return switch (held.given().get().how()) {
            case GIVEN_BY_THE_BODY, BUILT_BY_AN_ATTEMPT -> new BindingRole.Alias(value);
            case HANDED_OVER -> new BindingRole.HandedOver(value);
        };
    }

    /** Whether any name was handed a value on the way here ({@link WhatANameIs#handedOver}). */
    boolean handsAnyOver() {
        return handsAnyOver;
    }

    /** Whether an application of a closure handed any name what it is on the way here. */
    boolean isOnAnApplication() {
        return onAnApplication;
    }

    /**
     * What the body gave {@code binding}, a name standing at a position of the input — or null
     * where it stands at none or was given nothing. A name taken off a value standing for an
     * element stands at a place inside the element, and is that element's: the position says the
     * place, and what it was given says whose.
     */
    Denotation givenWhereItStands(BindingId binding) {
        WhatANameIs held = holdingOf(binding);
        return (held.at().isPresent() && held.handedOver() == null) ? held.value() : null;
    }

    /** What the operations applying the closure {@code binding} is a parameter of hand it, each
     *  container and how, whatever else the name has come to stand for on the way here. */
    List<HeldIn> handedFrom(BindingId binding) {
        return body.elements().containersOf(binding);
    }

    /** Which calls of the language's operations handed the closure {@code binding} is a
     *  parameter of what it holds ({@link ElementBindings#handedBy}). */
    Set<ACallOfAnOperation> handedBy(BindingId binding) {
        return body.elements().handedBy(binding);
    }

    /** The containers the closure {@code binding} is a parameter of is applied over, where every
     *  application of it is an operation's ({@link ElementBindings#enteredOver}). */
    List<Core> enteredOver(BindingId binding) {
        return body.elements().enteredOver(binding);
    }

    /** Every use of the closure {@code binding} is a parameter of, or null where no operation
     *  applies it ({@link ElementBindings#usesOf}). */
    ClosureUses usesOf(BindingId binding) {
        return body.elements().usesOf(binding);
    }

    /** Where in the element handed to {@code binding} the value a walk answered stands, or null
     *  where the walk answered no place of it ({@link ElementProjection}). */
    ElementAnswer answerAt(BindingId binding) {
        return body.elements().answerAt(binding);
    }

    /** What the walk handing {@code element} its elements answers, where an expansion wrote that
     *  down ({@link ElementBindings#assembledAt}). */
    ElementBindings.AssembledWalk assembledAt(BindingId element) {
        return body.elements().assembledAt(element);
    }

    /** What each binding the body made holds, over the whole of it. */
    Map<BindingId, Core> heldByTheBody() {
        return body.elements().held();
    }

    ElementProjection projectionAt(BindingId binding) {
        return body.elements().projectionAt(binding);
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
        return body.elements().boundTo(binding);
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
        return body.elements().provenance().stepFrom(binding, question, part);
    }

    /**
     * Whether an operation the language defines the meaning of is left standing in this tree.
     *
     * <p>It is in the representation a declaration's own rules are read in and it is not in the one
     * that runs. A call left standing names no location, which is an answer where such a tree is
     * what was handed over and a fault in the caller where it is not.
     */
    boolean callsStand() {
        return body.callsStand();
    }

    /**
     * The same, with {@code binding} being {@code held}, and nothing it was before.
     *
     * <p>The one place a name comes to be anything but one of the values written out
     * ({@link #handing}). What the name is given is held as it was written: a build of a value is
     * read as its definition, in the reading a definition is read in, by the one place that says
     * what a name stands for ({@link InputReads#meaningOf}).
     */
    BindingEnvironment binding(BindingId binding, WhatANameIs held) {
        boolean over = held.handedOver() != null;
        Handed left = handed.without(binding);
        return new BindingEnvironment(body, bound.with(binding, held), left,
                left == handed ? boundBeforeHanded : bound, handsAnyOver || over,
                onAnApplication || held.onAnApplication(), over ? new Entered() : entered);
    }

    /**
     * The same, on the application of a closure that hands {@code binding} {@code value}: one of
     * the values a container was written with, naming no binding of its own. The value is held in
     * the index of those, and what the name is besides says only that an application handed it.
     */
    BindingEnvironment handing(BindingId binding, Core value) {
        Bindings with = bound.with(binding, WhatANameIs.NOTHING_SAID.byAnApplication());
        return new BindingEnvironment(body, with, handed.with(binding, value), with, handsAnyOver,
                true, entered);
    }

    /** The same, with {@code binding} an element of the container {@code held} names, as a
     *  parameter an operation hands the elements of a container is. */
    BindingEnvironment holdingAnElement(BindingId binding, HeldIn held) {
        return in(body.holding(body.elements().and(new ElementBindings(
                Map.of(binding, List.of(held)), Map.of(), ElementProvenance.NONE, Map.of()))),
                entered);
    }

    /** The same, inside another body as well, the one a call names or a rule is
     *  ({@link BodyRead#entering}). */
    BindingEnvironment entering(ElementBindings called) {
        return in(body.entering(called), new Entered());
    }

    /** The same, where a row stands in for no call. */
    BindingEnvironment standingNothingIn() {
        return in(body.standingNothingIn(), entered);
    }

    /** The entries names are the value of, by the name, in the order they were bound. */
    Map<BindingId, InputReads.EntryLookedUp> entriesLookedUp() {
        Map<BindingId, InputReads.EntryLookedUp> out = new LinkedHashMap<>();
        bound.lookedFor().forEach((name, held) ->
                held.entry().ifPresent(entry -> out.put(name, entry)));
        return Collections.unmodifiableMap(out);
    }

    /** Whether some name is an element an application is handed that is picked by an index
     *  ({@link InputReads.PickedAtAnIndex#handedByAnApplication}). */
    boolean picksWhatAnApplicationIsHanded() {
        return bound.lookedFor().values().stream().anyMatch(each -> each.picked()
                .filter(InputReads.PickedAtAnIndex::handedByAnApplication).isPresent());
    }

    /**
     * {@code binding} as a walk meets it here: with what bound it, or where nothing on the way here
     * says what it is, with which entering of a body this is.
     *
     * <p>Such a name is one the body says something of wherever it is read, as an element of a
     * container, and one body entered by two calls says it twice.
     */
    NameMet met(BindingId binding) {
        WhatANameIs held = holdingOf(binding);
        return new NameMet(binding, held == WhatANameIs.NOTHING_SAID ? entered : held);
    }

    /** The parameters as positions, which is what a name in a tree stands for. */
    static Map<BindingId, TermPath> rooted(Map<BindingId, String> named) {
        Map<BindingId, TermPath> out = new LinkedHashMap<>();
        named.forEach((binding, name) -> out.put(binding, TermPath.of(name)));
        return out;
    }

    /**
     * The same body, the same of the same names, and the same values handed.
     *
     * <p>What two of these hold is reached along many ways, so two found equal are known to be from
     * then on ({@link KnownAlike}), and are not gone into again along any other.
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BindingEnvironment that)) {
            return false;
        }
        if (equalTo.to(that.equalTo)) {
            return true;
        }
        boolean equal = hashCode() == that.hashCode() && handsAnyOver == that.handsAnyOver
                && onAnApplication == that.onAnApplication && body.equals(that.body)
                && handed.equals(that.handed) && bound.equals(that.bound);
        if (equal) {
            equalTo.foundTo(that.equalTo);
        }
        return equal;
    }

    /** Of what {@link #equals} compares, the parts that are cheap to hash
     *  ({@link WhatANameIs#hashCode}). */
    @Override
    public int hashCode() {
        int h = hash;
        if (h == 0) {
            h = Objects.hash(body, handed, bound);
            hash = h;
        }
        return h;
    }

    @Override
    public String toString() {
        Watch.compared();
        return "BindingEnvironment[bound=" + bound + ", handed=" + handed + ", callsStand="
                + callsStand() + "]";
    }
}
