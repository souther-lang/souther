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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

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
     *  such a value now, kept by {@link #binding} and {@link #handing}. */
    private final Handed handed;
    /** What was bound when {@link #handed} came to be what it is. */
    private final Bindings boundBeforeHanded;
    /** Whether any name was handed a value on the way here. */
    private final boolean handsAnyOver;
    /** Whether an application of a closure handed any name what it is on the way here. */
    private final boolean onAnApplication;
    /** The application of each closure this is inside. */
    private final ApplicationsOn applications;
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

    /** The readings here that take some choice ({@link #reading(ChoicesTaken)}). */
    private volatile Map<ChoicesTaken, InputReads> readings;
    /** {@link #valuesRead}, once one was. */
    private volatile ValueRead.Known<ValueRead> values;
    /** {@link #valuesAsWorkedOut}, once one was. */
    private volatile ValueRead.Known<ValueRead> workedOut;
    /** {@link #armsTaken}, once it was asked. */
    private volatile ValueRead.Known<RunsWhere.OfEachArm> armsTaken;
    /** {@link #turningOn}, once it was asked. */
    private volatile ValueRead.Known<WhatAValueTurnsOn.On> turningOn;

    /** The environments one name further in ({@link #binding}), by the name and what it is. */
    private volatile Map<Bound, BindingEnvironment> inside;

    /** These names on other applications ({@link #on}). */
    private volatile Map<ApplicationsOn, BindingEnvironment> applied;

    private record Bound(BindingId name, WhatANameIs held) {}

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

        static final Handed NONE = new Handed(Map.of(), 0);

        /** What stands for whatever was handed where that is left out
         *  ({@link BindingEnvironment#butForWhatIsHanded}): equal to itself, and to nothing that
         *  was handed or not. Its hash is no hash of an empty map, which tells it from
         *  {@link #NONE}. */
        private static final Handed LEFT_OUT = new Handed(Map.of(), 1);

        private final Map<BindingId, Core> values;
        private final int hash;

        private Handed(Map<BindingId, Core> values, int hash) {
            this.values = values;
            this.hash = hash;
        }

        /** This, with {@code binding} handed {@code value} in place of whatever it held. */
        Handed with(BindingId binding, Core value) {
            Map<BindingId, Core> wider = new LinkedHashMap<>(values);
            Core was = wider.put(binding, value);
            int entry = binding.hashCode() ^ value.hashCode();
            return new Handed(Map.copyOf(wider),
                    hash - (was == null ? 0 : binding.hashCode() ^ was.hashCode()) + entry);
        }

        /** This, with {@code binding} bound to something that is no value handed, which is this
         *  itself where it was handed none. */
        Handed without(BindingId binding) {
            Core was = values.get(binding);
            if (was == null) {
                return this;
            }
            Map<BindingId, Core> fewer = new LinkedHashMap<>(values);
            fewer.remove(binding);
            return new Handed(Map.copyOf(fewer), hash - (binding.hashCode() ^ was.hashCode()));
        }

        /** What {@code binding} was handed here, or null. */
        Core to(BindingId binding) {
            return values.get(binding);
        }

        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof Handed that && hash == that.hash
                    && values.equals(that.values));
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

    /** What {@code binding} was handed on the way here, or null. */
    Core handedTo(BindingId binding) {
        return handed.to(binding);
    }

    /** Whether the values handed here are the very ones handed to {@code that}: none was handed on
     *  the way from the one to the other. */
    boolean isHandedWhat(BindingEnvironment that) {
        return handed == that.handed;
    }

    /**
     * What this is but for the values handed on the way to it: where two of these are equal, the
     * two they are of are the same but for those.
     *
     * <p>The other way round is not said. Which bindings are read without what was handed is told
     * by where on the way the last value was ({@link #isHandedWhat}), and two equal environments
     * may have come to be what they are on ways that differ there: a parameter handed again what
     * it holds already is one. So this is no question an environment answers as its equal does,
     * and a reader may take from it that two are the same but for what was handed and never that
     * they are not.
     *
     * <p>To be compared and not to be read in. A value that is the same in two environments
     * ({@link #valueOf}) is read to the same in both where these are equal, whatever else either
     * was handed, and that is all this is for. Whether they are is asked of the two values, which
     * hold everything it turns on, and not of the environments with the question where each stands
     * carried beside them: so it is an equality, and is held to what one is.
     */
    BindingEnvironment butForWhatIsHanded() {
        BindingEnvironment made = butForWhatIsHanded;
        if (made == null) {
            made = new BindingEnvironment(body, bound.butForWhatIsHanded(boundBeforeHanded, this),
                    Handed.LEFT_OUT, boundBeforeHanded, handsAnyOver, onAnApplication,
                    ApplicationsOn.NONE, entered);
            butForWhatIsHanded = made;
        }
        return made;
    }

    /** What is known where nothing has been bound yet but the names standing at {@code roots}. */
    BindingEnvironment(Map<BindingId, TermPath> roots, BodyRead body) {
        this(Bindings.standingAt(roots), body);
    }

    private BindingEnvironment(Bindings bound, BodyRead body) {
        this(body, bound, Handed.NONE, bound, false, false, ApplicationsOn.NONE, new Entered());
    }

    private BindingEnvironment(BodyRead body, Bindings bound, Handed handed,
                               Bindings boundBeforeHanded, boolean handsAnyOver,
                               boolean onAnApplication,
                               ApplicationsOn applications, Entered entered) {
        this.body = body;
        this.bound = bound;
        this.handed = handed;
        this.boundBeforeHanded = boundBeforeHanded;
        this.handsAnyOver = handsAnyOver;
        this.onAnApplication = onAnApplication;
        this.applications = applications;
        this.entered = entered;
    }

    /** This with {@code body} for what is known of the body. */
    private BindingEnvironment in(BodyRead body, Entered entered) {
        return new BindingEnvironment(body, bound, handed, boundBeforeHanded, handsAnyOver,
                onAnApplication, applications, entered);
    }

    /**
     * The reading in these names that takes no choice, one for each environment as the ones that
     * take some are ({@link #reading(ChoicesTaken)}).
     */
    InputReads reading() {
        InputReads made = reading;
        if (made == null) {
            made = new InputReads(this, ChoicesTaken.NONE);
            reading = made;
        }
        return made;
    }

    /**
     * The reading in these names with {@code choices} taken.
     *
     * <p>One for each environment and what is taken, which keeps what it was asked
     * ({@link InputReads#pathOf}): a value a name holds is come to by every way down to the name,
     * and made apart for each it would be read again on each, and what reads it as many times over
     * at every name above. Two made apart would be equal all the same; that there is one is what
     * asking it again costs, and no part of what it answers.
     */
    InputReads reading(ChoicesTaken choices) {
        if (choices.equals(ChoicesTaken.NONE)) {
            return reading();
        }
        Map<ChoicesTaken, InputReads> made = readings;
        if (made == null) {
            made = new ConcurrentHashMap<>();
            readings = made;
        }
        return made.computeIfAbsent(choices, taken -> new InputReads(this, taken));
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
            if (each.built() instanceof Denotation built && built.value().equals(construct)) {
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

    /** The value {@code e} is, read here ({@link ValueRead}). Worked out once for each node asked
     *  of. */
    ValueRead valueOf(Core e) {
        return ValueRead.of(ValueRead.placeOf(e), this);
    }

    /** The value a name of {@code binding} is, read here. */
    ValueRead valueOf(BindingId binding) {
        return ValueRead.of(binding, this);
    }

    /** The values read here that were asked after: no part of what this is. */
    ValueRead.Known<ValueRead> valuesRead() {
        ValueRead.Known<ValueRead> known = values;
        if (known == null) {
            known = new ValueRead.Known<>();
            values = known;
        }
        return known;
    }

    /** The values read here by what works them out ({@link ValueAsMade}) that were asked after: no
     *  part of what this is. */
    ValueRead.Known<ValueRead> valuesAsWorkedOut() {
        ValueRead.Known<ValueRead> known = workedOut;
        if (known == null) {
            known = new ValueRead.Known<>();
            workedOut = known;
        }
        return known;
    }

    /** The runs that take each arm of the choices read here ({@link RunsWhere#takingEach}), of
     *  those asked after: no part of what this is. */
    ValueRead.Known<RunsWhere.OfEachArm> armsTaken() {
        ValueRead.Known<RunsWhere.OfEachArm> known = armsTaken;
        if (known == null) {
            known = new ValueRead.Known<>();
            armsTaken = known;
        }
        return known;
    }

    /** What the values read here turn on ({@link WhatAValueTurnsOn}), of those asked after: no
     *  part of what this is. */
    ValueRead.Known<WhatAValueTurnsOn.On> turningOn() {
        ValueRead.Known<WhatAValueTurnsOn.On> known = turningOn;
        if (known == null) {
            known = new ValueRead.Known<>();
            turningOn = known;
        }
        return known;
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
            // What the option holds is given by no expression.
            case OPENED_BY_AN_ARM -> new BindingRole.Unknown();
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
     *
     * <p>One for each name and what it is, as a reading is one for each environment and what is
     * taken ({@link #reading(ChoicesTaken)}): a {@code let} is gone into by every walk that comes
     * to it, and what was answered inside it is kept by the environment it was answered in. A value
     * handed over is an entering of its own each time.
     */
    BindingEnvironment binding(BindingId binding, WhatANameIs held) {
        if (held.handedOver() != null) {
            return bindingAnew(binding, held);
        }
        Map<Bound, BindingEnvironment> made = inside;
        if (made == null) {
            made = new ConcurrentHashMap<>();
            inside = made;
        }
        return made.computeIfAbsent(new Bound(binding, held),
                _ -> bindingAnew(binding, held));
    }

    private BindingEnvironment bindingAnew(BindingId binding, WhatANameIs held) {
        boolean over = held.handedOver() != null;
        Handed left = handed.without(binding);
        return new BindingEnvironment(body, bound.with(binding, held), left,
                left == handed ? boundBeforeHanded : bound, handsAnyOver || over,
                onAnApplication || held.onAnApplication(), applications,
                over ? new Entered() : entered);
    }

    /**
     * The same, on the application of a closure that hands {@code binding} {@code value}: one of
     * the values a container was written with, naming no binding of its own. The value is held in
     * the index of those, and what the name is besides says only that an application handed it.
     */
    BindingEnvironment handing(BindingId binding, Core value) {
        Bindings with = bound.with(binding, WhatANameIs.NOTHING_SAID.byAnApplication());
        return new BindingEnvironment(body, with, handed.with(binding, value), with, handsAnyOver,
                true, applications, entered);
    }

    /**
     * The same, where a closure written in {@code written} that reads {@code names} may be read
     * too: each of those bound there and not here is what it is there.
     *
     * <p>A binding is made once and is one value wherever it is read, so one bound here already is
     * what the closure reads by it.
     */
    BindingEnvironment knowing(Set<BindingId> names, BindingEnvironment written) {
        BindingEnvironment out = this;
        for (BindingId each : names) {
            if (out.binds(each) || !written.binds(each)) {
                continue;
            }
            Core handedThere = written.handedTo(each);
            out = handedThere == null ? out.binding(each, written.holdingOf(each))
                    : out.handing(each, handedThere);
        }
        return out;
    }

    /** The same names, on the applications {@code on}: one for each of them, as one name further in
     *  is ({@link #binding}). */
    BindingEnvironment on(ApplicationsOn on) {
        if (on.equals(applications)) {
            return this;
        }
        Map<ApplicationsOn, BindingEnvironment> made = applied;
        if (made == null) {
            made = new ConcurrentHashMap<>();
            applied = made;
        }
        return made.computeIfAbsent(on, _ -> new BindingEnvironment(body, bound, handed,
                boundBeforeHanded, handsAnyOver, onAnApplication, on, entered));
    }

    /** The application of each closure this is inside. */
    ApplicationsOn applications() {
        return applications;
    }

    /**
     * These names where the operation handing {@code parameter} what it holds is: outside the
     * closure {@code parameter} is one of the parameters of, on the applications the operation is
     * on. What it takes the elements from is read here, and not where the closure reads them.
     */
    BindingEnvironment whereItIsHandedOver(BindingId parameter) {
        if (applications.isEmpty()) {
            return this;
        }
        ClosureUses ofIt = usesOf(parameter);
        return on(applications.outside(each -> each.equals(parameter)
                || (ofIt != null && ofIt == usesOf(each))));
    }

    /** The name the element {@code name} stands for is told by, which is itself unless it was read
     *  for another. */
    BindingId toldBy(BindingId name) {
        return holdingOf(name).toldBy().orElse(name);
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
                && onAnApplication == that.onAnApplication && applications.equals(that.applications)
                && body.equals(that.body)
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
        return "BindingEnvironment[bound=" + bound + ", handed=" + handed + ", callsStand="
                + callsStand() + "]";
    }
}
