package souther.compiler.partition;

import souther.compiler.check.Choice;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ScopeStep;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.ReadMeaning;
import souther.compiler.inputs.TermPath;
import souther.compiler.inputs.ValuesAt;
import souther.compiler.meaning.Derivation;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.WhereAnApplicationIsMade;
import souther.compiler.semantics.HowAClosureIsApplied;
import souther.compiler.types.ACallOfAnOperation;
import souther.compiler.types.AnApplicationOfAClosure;
import souther.compiler.types.ApplicationsReadOn;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * The applications of the closures a place in a body stands inside, where each is handed one of
 * the values a container was written with: in the order a run makes them, each read in the names
 * that application hands over and with what has to hold for a run to make it.
 *
 * <p>Carried down a walk beside the names it reads, and moved by the same steps. A comparison in a
 * closure is one construct the author wrote, met on every application, so what it states is read
 * once per application at the comparison — under the names that application binds on the way
 * there, which are the walk's own names with the value it was handed in place of the parameter.
 *
 * <p>What has to hold for an application to be made is said before anything is made of what the
 * comparison states on it ({@link WhereAnApplicationIsMade}): it is a fact about the order and the
 * operation, and two applications stating one thing are two applications.
 */
sealed interface ClosureApplications {

    /** Inside no closure at all. */
    ClosureApplications OUTSIDE = new Outside(ElementsMetOn.EVERY, MadeOnEvery.NONE_AROUND);

    /** These applications as a reader outside this package is told them: which of the four
     *  states they are in, and, where they are said one by one, each of them. */
    default AComparisonRead.AppliedOn told() {
        return switch (this) {
            case Outside _ -> new AComparisonRead.AppliedOn.Outside();
            case Each(var each) -> new AComparisonRead.AppliedOn.OnEach(
                    each.stream().map(Application::readOn).toList());
            case NotSaid _ -> new AComparisonRead.AppliedOn.NotSaid();
            case None _ -> new AComparisonRead.AppliedOn.OnNone();
        };
    }

    /**
     * Inside no closure handed values written out.
     *
     * @param metOn       which elements of the input a run makes what stands here on, where it
     *                    stands inside closures over the input's containers: nothing about each
     *                    application is said here, and which elements a run gets to still is
     * @param madeOnEvery the elements a run making what stands here once is shown to make it on
     *                    every one of
     */
    record Outside(ElementsMetOn metOn, MadeOnEvery madeOnEvery) implements ClosureApplications {

        public Outside {
            Objects.requireNonNull(metOn, "what stands here is made on some elements");
            Objects.requireNonNull(madeOnEvery, "and on every one of some, or of none shown");
        }
    }

    /**
     * The elements a run that makes what stands here once is shown to make it on every one of:
     * each closure around it applied by its operation to every element ({@link
     * HowAClosureIsApplied#TO_EVERY_ELEMENT}) of a container that is one position of the input,
     * holding its elements as the row writes them ({@link ElementsHeldFrom}), and nothing on the
     * way from where each closure's body is entered to here forking. A run that answers has made
     * every application each operation makes, and each application made gets here, so a run made
     * it on one element is a run that made it on all of them.
     *
     * <p>Not which elements a run gets to, which is {@link ElementsMetOn}'s to say and says it of
     * a run that stops short too. This is what a run that answers and was recorded here once is
     * shown to have done, and it is shown only where nothing on the way chose.
     *
     * @param elements the element of each such position ({@link TermPath#element}), outermost
     *                 first, and none inside no closure, where what stands here is made once; empty
     *                 where it is not shown — a closure applied to some elements, over what no
     *                 position holds as written, or a fork inside one
     */
    record MadeOnEvery(Optional<List<TermPath>> elements) {

        /** Inside no closure. */
        static final MadeOnEvery NONE_AROUND = new MadeOnEvery(Optional.of(List.of()));

        /** Not shown. */
        static final MadeOnEvery NOT_SHOWN = new MadeOnEvery(Optional.empty());

        public MadeOnEvery {
            elements = elements.map(List::copyOf);
        }

        /** The same, inside one more closure made on every element standing at
         *  {@code walked} — the elements of a position, or the keys of a map — or not shown where
         *  that is empty. */
        MadeOnEvery inside(Optional<TermPath> walked) {
            if (elements.isEmpty() || walked.isEmpty()) {
                return NOT_SHOWN;
            }
            List<TermPath> deeper = new ArrayList<>(elements.get());
            deeper.add(walked.get());
            return new MadeOnEvery(Optional.of(deeper));
        }

        /** The same, past a fork: inside a closure, an application the fork leaves out of here is
         *  one a run made without getting here. Outside every closure the run was recorded here,
         *  and so went the way it did. */
        MadeOnEvery forked() {
            return elements.filter(List::isEmpty).isPresent() ? this : NOT_SHOWN;
        }
    }

    /**
     * Inside closures whose applications are said, in the order a run makes them.
     *
     * @param each every application, nested ones taken together with the ones around them
     */
    record Each(List<Application> each) implements ClosureApplications {

        public Each {
            each = List.copyOf(each);
            if (each.isEmpty()) {
                throw new IllegalArgumentException("a closure applied is applied some times");
            }
        }
    }

    /**
     * Inside a closure whose applications are not said — more of them than are read, or values
     * handed that this reading cannot name — so what is in it is read once, as it stands.
     *
     * <p>And which elements of the input a run makes what is in it on is not said either, for
     * the same reason: what the closures around it were known of is kept, and within any element
     * of theirs whether this one is made is what is not said.
     *
     * @param metOn which elements what stands here is made on: the closures around it, and nothing
     *              said of any element within them
     */
    record NotSaid(ElementsMetOn metOn) implements ClosureApplications {

        public NotSaid {
            Objects.requireNonNull(metOn, "what stands here is made on some elements, or unsaid ones");
        }
    }

    /**
     * Inside a closure no run applies: it is handed the elements of a container that holds none on
     * any row, inside every application around it that is made. Nothing in it is reached, so
     * nothing in it is read — and closures inside it are applied by nothing either.
     *
     * <p>The opposite of {@link NotSaid}, which reads what is in a closure once because some run
     * may apply it to something nobody wrote down.
     */
    record None() implements ClosureApplications {}

    /**
     * One application.
     *
     * @param reads             the names in force at it, with the value it was handed in place of
     *                          the parameter
     * @param reached           what has to hold for a run to make it
     * @param carriedIn         the walks from a seed this is inside, with what each carries into
     *                          its first step and the way down from there ({@link #taking})
     * @param metOn             which elements of the containers of the input it is made on, where
     *                          it is one application standing for every element of one: an
     *                          operation that stops at an answer makes it on an element only where
     *                          none before it stopped the operation
     * @param madeBy            which application of which call it is, for each closure it stands
     *                          inside whose call some source wrote, the outermost first
     * @param places            where it stands among the applications a run makes of each closure
     *                          it stands in that is applied to values written out, the outermost
     *                          first: which application of the run it is, which is what the run's
     *                          account of what it worked out is read by
     *                          ({@link WhereARunMayStop#applicationsOf}). Every application of one
     *                          closure stands in the same closures, so one standing for every
     *                          element of a container, which has no place, leaves none out of
     *                          step
     * @param madeOnEvery       the elements a run making what stands in it once is shown to make
     *                          it on every one of
     * @param handed            the values handed to each closure it stands in, the outermost
     *                          first, with where the walk handing each is entered
     * @param held              where it is the application of one value written out, and not one
     *                          standing for every element a container holds: what has to hold for
     *                          a run to make it beside what the applications before it answer,
     *                          which is where the containers hold that value
     */
    record Application(InputReads reads, Proposition reached,
                       WalksCarryingIn carriedIn, ElementsMetOn metOn,
                       List<MadeBy> madeBy, List<Integer> places, MadeOnEvery madeOnEvery,
                       List<Handed> handed, Optional<Proposition> held) {

        public Application {
            Objects.requireNonNull(reads, "an application is read in some names");
            Objects.requireNonNull(reached, "and is made under something");
            Objects.requireNonNull(held, "and is of one value or of every element");
            Objects.requireNonNull(metOn, "and on some elements");
            Objects.requireNonNull(madeOnEvery, "and on every one of some, or of none shown");
            Objects.requireNonNull(carriedIn, "and inside some walks from a seed, or none");
            madeBy = List.copyOf(madeBy);
            places = List.copyOf(places);
            handed = List.copyOf(handed);
        }

        /** The same application, a step further down. */
        Application down(UnaryOperator<InputReads> step) {
            return new Application(step.apply(reads), reached, carriedIn.down(step), metOn, madeBy,
                    places, madeOnEvery, handed, held);
        }

        /** The same application, made and held only past {@code stated}. */
        Application madePast(Proposition stated) {
            return new Application(reads, WhereAnApplicationIsMade.past(reached, stated),
                    carriedIn, metOn, madeBy, places, madeOnEvery, handed,
                    held.map(it -> WhereAnApplicationIsMade.past(it, stated)));
        }

        /**
         * The same application, held only past {@code stated} and made under what it was: where
         * a run may make it is no narrower, and where every run getting past the ones before it
         * makes it is ({@link #madeWhereverTheOnesBeforeItAreGotPast}). For a condition that holds
         * of one application and not shown of this one.
         */
        Application heldPast(Proposition stated) {
            return new Application(reads, reached, carriedIn, metOn, madeBy, places,
                    madeOnEvery, handed, held.map(it -> WhereAnApplicationIsMade.past(it, stated)));
        }

        /** The same application, of the step of a walk that takes what it carries on
         *  {@code accumulator} and starts from {@code seed}. */
        Application carrying(BindingId accumulator, Denotation seed) {
            return new Application(reads, reached, carriedIn.carrying(accumulator, seed, reads),
                    metOn, madeBy, places, madeOnEvery, handed, held);
        }

        /** The same application, past a fork ({@link MadeOnEvery#forked}). */
        Application forked() {
            return new Application(reads, reached, carriedIn, metOn, madeBy, places,
                    madeOnEvery.forked(), handed, held);
        }

        /**
         * An application made inside this one: read past {@code entered}, made under {@code where}
         * on {@code on}, carrying what this one carries, and made by the calls this one is and
         * by {@code by}, where a call some source wrote made it — and made on every element of
         * {@code everyOf}, where it is one application standing for every element of that
         * position, on every element this one is — and handed {@code values}, which are made
         * wherever {@code held} holds: where the container holds them. Of one value written out
         * where {@code apart} holds what it is made under apart from where the applications before
         * it answer ({@link Application#held}), and otherwise standing for every element a
         * container holds.
         *
         * <p>Which call made an application is carried here and handed on only by these, so
         * nothing a reading reads it in passing ({@code WhatExplainsACountIsReadOnlyWhereItIsTold}).
         */
        Application inside(UnaryOperator<InputReads> entered, InputReads names,
                           Proposition where, ElementsMetOn on,
                           Optional<MadeBy> by, OptionalInt place, Optional<TermPath> everyOf,
                           List<Denotation> values, Proposition held,
                           Optional<Proposition> apart) {
            List<MadeBy> deeper = new ArrayList<>(madeBy);
            by.ifPresent(deeper::add);
            List<Integer> placesDeeper = new ArrayList<>(places);
            place.ifPresent(placesDeeper::add);
            List<Handed> handedDeeper = new ArrayList<>(handed);
            values.forEach(value -> handedDeeper.add(new Handed(value, held)));
            return new Application(names, where, carriedIn.down(entered), on, deeper, placesDeeper,
                    madeOnEvery.inside(everyOf), handedDeeper, apart);
        }

        /** {@code stated}, said to be the statement of this application of each call it is
         *  made by ({@link Derivation.AnApplication}), the innermost nearest. */
        Derivation statedOn(Derivation stated) {
            Derivation out = stated;
            for (int at = madeBy.size() - 1; at >= 0; at--) {
                out = new Derivation.AnApplication(madeBy.get(at).call(),
                        madeBy.get(at).ordinal(), out);
            }
            return out;
        }

        /**
         * This application, as what a line drawn on it is read on: told by each call on the way
         * to it that is a construct of the model ({@link AnApplicationOfAClosure.Made#of}), and
         * nothing where none is.
         */
        ApplicationsReadOn readOn() {
            List<AnApplicationOfAClosure.Made> by = new ArrayList<>();
            for (MadeBy each : madeBy) {
                AnApplicationOfAClosure.Made.of(each.call(), each.ordinal()).ifPresent(by::add);
            }
            return ApplicationsReadOn.of(List.of(new AnApplicationOfAClosure(by)));
        }

        /** Whether a run makes it on some row: one the operation stops before on every row is
         *  made on none. */
        boolean isMadeOnSomeRow() {
            return !(reached instanceof Proposition.Always(boolean made) && !made);
        }
    }

    /**
     * A value a walk hands an application of a closure, and where it is made: where the container
     * holds it. A container holds every element of it before a walk hands any, so what making the
     * value works out is worked out wherever the container holds it, whether or not the
     * application is made.
     */
    record Handed(Denotation value, Proposition madeWhere) {

        public Handed {
            Objects.requireNonNull(value, "a value is handed");
            Objects.requireNonNull(madeWhere, "and is made somewhere");
        }
    }

    /**
     * One application a call makes of a closure: the call, and which of its applications it is,
     * counting from nought in the order a run makes them.
     */
    record MadeBy(ACallOfAnOperation call, int ordinal) {

        public MadeBy {
            Objects.requireNonNull(call, "an application is made by some call");
            if (ordinal < 0) {
                throw new IllegalArgumentException("applications are counted from nought: "
                        + ordinal);
            }
        }
    }

    /**
     * {@code call} as the author wrote it: of the sugar, where what is called is what the library
     * rewrote one to ({@link souther.compiler.stdlib.Stdlib#writtenAs}).
     */
    static ACallOfAnOperation asWritten(ACallOfAnOperation call, Symbols symbols) {
        return call.operation() instanceof ValueName.Stdlib.Operation library
                ? symbols.library().writtenAs(library)
                        .map(sugar -> new ACallOfAnOperation(sugar, call.at())).orElse(call)
                : call;
    }

    /**
     * Which elements of the input a comparison standing inside these is made on.
     *
     * <p>One answer however many applications there are, where they agree; where they say
     * different things — closures over values written out, around one over the input — which of
     * them a row's element was met through is not said. Never every element for want of knowing:
     * a closure whose applications are not said is made on elements nothing here says.
     *
     * <p>Inside a closure no run applies, nothing is read, so nothing asks; it is every element
     * only in the sense that no reading of it is ever put to a row.
     */
    default ElementsMetOn elementsMetOn() {
        return switch (this) {
            case Outside(var metOn, var _) -> metOn;
            case NotSaid(var metOn) -> metOn;
            case None _ -> ElementsMetOn.EVERY;
            case Each(var each) -> agreed(each);
        };
    }

    /**
     * Which elements a line is met on, where it is drawn by {@code readBy} of the applications and
     * not by all of them: what those applications agree on, as {@link #elementsMetOn} says it of
     * all. A line one application draws is met through that application, and what another says of
     * the elements it is made on is no part of whether a run met this one.
     *
     * <p>Every application's answer where {@code readBy} names none of them.
     */
    default ElementsMetOn elementsMetOn(ApplicationsReadOn readBy) {
        if (!(this instanceof Each(var each))) {
            return elementsMetOn();
        }
        List<Application> drawing = each.stream()
                .filter(one -> !one.readOn().isEmpty()
                        && readBy.each().containsAll(one.readOn().each()))
                .toList();
        return drawing.isEmpty() ? agreed(each) : agreed(drawing);
    }

    /** What {@code applications} agree on, and where they say different things, that which of
     *  them a row's element was met through is not said. */
    private static ElementsMetOn agreed(List<Application> applications) {
        ElementsMetOn first = applications.getFirst().metOn();
        return applications.stream().allMatch(one -> one.metOn().equals(first)) ? first
                : ElementsMetOn.EVERY.notSaidAnywhere(ReadingGap.REACH_IS_NO_VALUE_OF_THE_ROW);
    }

    /**
     * The elements a run making what stands inside these once is shown to make it on every one
     * of: one answer where every application agrees, and not shown where they do not, or where
     * which applications are made is not said.
     */
    default MadeOnEvery madeOnEvery() {
        return switch (this) {
            case Outside(var _, var made) -> made;
            case NotSaid _, None _ -> MadeOnEvery.NOT_SHOWN;
            case Each(var each) -> {
                MadeOnEvery first = each.getFirst().madeOnEvery();
                yield each.stream().allMatch(one -> one.madeOnEvery().equals(first)) ? first
                        : MadeOnEvery.NOT_SHOWN;
            }
        };
    }

    /**
     * The applications inside {@code block}, entered by {@code step} from where it stands, which
     * is read in {@code reads} by a walk that is inside these.
     */
    default ClosureApplications into(Core.Block block, ScopeStep step, InputReads reads,
                                     InputReading read, boolean saysWhereEachIsMade) {
        return switch (this) {
            case Outside(var metOn, var made) -> applied(block, step,
                    List.of(new Application(reads, WhereAnApplicationIsMade.nothingAsked(),
                            WalksCarryingIn.NONE, metOn, List.of(), List.of(), made, List.of(),
                            Optional.empty())),
                    read, true, saysWhereEachIsMade);
            case Each(var outer) -> applied(block, step, outer, read, false, saysWhereEachIsMade);
            case NotSaid _, None _ -> this;
        };
    }

    /**
     * The applications of {@code block} made inside each of {@code outer} — and where the block is
     * handed nothing written out, each of {@code outer} past the step into it, or nothing at all
     * where {@code outer} stands for being inside no closure. Inside an application around it where
     * the block is applied to nothing, it adds no application; where that is so inside every one,
     * no run applies it ({@link None}).
     */
    private static ClosureApplications applied(Core.Block block, ScopeStep step,
                                               List<Application> outer, InputReading read,
                                               boolean outside, boolean saysWhereEachIsMade) {
        Symbols symbols = read.symbols();
        DeclarationNewtypes newtypes = read.newtypes();
        List<Application> out = new ArrayList<>();
        boolean handed = false;
        boolean asked = false;
        for (Application around : outer) {
            switch (Pullback.applicationsOf(block, around.reads(), read)) {
                case InputReads.Applications.NoneMade _ -> handed = true;
                case InputReads.Applications.Each(var each, var how) -> {
                    handed = true;
                    Optional<ACallOfAnOperation> madeBy = around.reads().handingCall(block);
                    // What each application states, where the body is a truth, read only where
                    // every operator the body works out answers: a run gets past an application
                    // only there. A body applied to every value that is no truth states nothing
                    // read here, and is past where its operators answer.
                    boolean aTruth = Type.BOOL.equals(block.body().type());
                    List<Proposition> regions = new ArrayList<>();
                    if (saysWhereEachIsMade) {
                        each.forEach(one -> regions.add(Pullback
                                .whereItsOperatorsAnswer(block.body(), one.reads(), read)
                                .answers().orElse(null)));
                    }
                    List<Proposition> answers = null;
                    if (saysWhereEachIsMade && (aTruth
                            || how != HowAClosureIsApplied.TO_EVERY_ELEMENT
                            || regions.stream().anyMatch(Objects::nonNull))) {
                        answers = new ArrayList<>();
                        for (int at = 0; at < each.size(); at++) {
                            Proposition states = aTruth ? Pullback.ofATruth(block.body(),
                                    each.get(at).reads(), read).proposition()
                                    : WhereAnApplicationIsMade.nothingAsked();
                            answers.add(WhereAnApplicationIsMade.whereItAnswers(regions.get(at),
                                    states));
                        }
                    }
                    List<List<Proposition>> keptBy = each.stream()
                            .map(one -> keptBy(one.keptWhere(), read)).toList();
                    List<Proposition> reached = WhereAnApplicationIsMade.reached(answers, keptBy,
                            saysWhereEachIsMade ? how : HowAClosureIsApplied.TO_EVERY_ELEMENT,
                            around.reached());
                    // Where the container holds each element, which is where it is made: kept,
                    // whatever the applications before it answered.
                    List<Proposition> held = WhereAnApplicationIsMade.reached(null, keptBy,
                            HowAClosureIsApplied.TO_EVERY_ELEMENT, around.reached());
                    // An operation that stops at an answer makes an application only where the
                    // ones before it did not answer so: that is what it is made under apart from
                    // where they answer at all.
                    boolean stopsShort = saysWhereEachIsMade
                            && how != HowAClosureIsApplied.TO_EVERY_ELEMENT;
                    for (int at = 0; at < each.size(); at++) {
                        int ordinal = at;
                        InputReads names = each.get(at).reads();
                        List<Denotation> values = new ArrayList<>();
                        for (int param = 0; param < block.params().size(); param++) {
                            Core.Binder binder = block.params().get(param);
                            if (names.meaningOf(new Core.Read(binder.name(), binder.binding(),
                                    block.paramTypes().get(param), block.pos()), symbols,
                                    newtypes) instanceof ReadMeaning.Through(var written)) {
                                values.add(written);
                            }
                        }
                        out.add(around.inside(
                                from -> onApplication(ordinal, each.size(), block, from, read),
                                names, reached.get(at), around.metOn(),
                                madeBy.map(call -> new MadeBy(asWritten(call, symbols), ordinal)),
                                OptionalInt.of(ordinal), Optional.empty(), values, held.get(at), Optional.of(stopsShort
                                        ? reached.get(at) : held.get(at))));
                    }
                }
                case InputReads.Applications.NoneHanded _ -> {
                    List<InputReads.AppliedOver> appliedOver =
                            around.reads().containersAppliedOver(block);
                    List<Denotation> containers = appliedOver.stream()
                            .map(InputReads.AppliedOver::container).toList();
                    Optional<WhereAClosureIsApplied> where =
                            WhereAClosureIsApplied.of(appliedOver, read);
                    asked |= where.isPresent();
                    UnaryOperator<InputReads> into =
                            from -> from.entering(step, symbols, newtypes);
                    InputReads entered = into.apply(around.reads());
                    out.add(around.inside(into, entered,
                            where.map(some -> WhereAnApplicationIsMade.past(around.reached(),
                                    some.holdingSomething())).orElse(around.reached()),
                            saysWhereEachIsMade ? metOn(block, containers, around, entered, read)
                                    : around.metOn(), Optional.empty(), OptionalInt.empty(),
                            everyElementOf(block, containers, around, read), List.of(),
                            around.reached(), Optional.empty()));
                }
                case InputReads.Applications.Unsaid _ -> {
                    return new NotSaid(around.metOn().notSaidAnywhere(new ReadingGap.ReachNotRead(
                            ReadingGap.ReachNotRead.Why.A_PART_NOT_READ)));
                }
                case InputReads.Applications.MoreThanAreRead _ -> {
                    return new NotSaid(around.metOn().notSaidAnywhere(new ReadingGap.ReachNotRead(
                            ReadingGap.ReachNotRead.Why.MORE_READINGS_THAN_ARE_MADE)));
                }
                case InputReads.Applications.PastWhatIsWrittenOut _ -> {
                    return new NotSaid(around.metOn().notSaidAnywhere(new ReadingGap.ReachNotRead(
                            ReadingGap.ReachNotRead.Why.MORE_ELEMENTS_THAN_ARE_WRITTEN_OUT)));
                }
            }
        }
        if (out.isEmpty()) {
            return new None();
        }
        // Outside every closure handed values written out, there is one application, and what is
        // kept of it is which elements it is made on.
        return handed || asked || !outside ? new Each(out)
                : new Outside(out.getFirst().metOn(), out.getFirst().madeOnEvery());
    }

    /**
     * The position whose every element the operation applying {@code block} over
     * {@code containers} hands it, as the row writes them — or empty where it hands some, or
     * what no one position of the input holds as written, or the elements of several.
     *
     * <p>Only a position held on every run ({@link ElementsHeldFrom} under nothing): one chosen
     * between it and a list written empty holds nothing on some runs, and inside another closure
     * which runs those are is what each application of that one chose.
     */
    private static Optional<TermPath> everyElementOf(Core.Block block, List<Denotation> containers,
                                                     Application around, InputReading read) {
        if (containers.size() != 1 || !around.reads().howItIsApplied(block).stream()
                .allMatch(HowAClosureIsApplied.TO_EVERY_ELEMENT::equals)) {
            return Optional.empty();
        }
        return ElementsHeldFrom.of(containers.getFirst(), read)
                .filter(held -> held.where() instanceof Proposition.Always(boolean always)
                        && always)
                .map(ElementsHeldFrom::elements);
    }

    /**
     * Which elements the application of {@code block} that stands for every element of what it is
     * handed — {@code containers} — is made on: those {@code around} is made on, and where the operation stops at an
     * answer, the elements no element before stopped it at — what the closure answers on one,
     * read in the names {@code entered} it with.
     *
     * <p>Only over a container holding the elements of a position of the input in the row's order,
     * which is the position itself or one chosen between it and a list written empty
     * ({@link ElementsHeldFrom}): a run that applies the closure at all is one where the position's
     * elements are what it holds, and that it applied it is what the run records. Anything made of
     * one — a filter, a reversal, a map filed from a
     * list — is applied over in an order and over elements the row does not write, so which element
     * stopped the operation there is said not to be said. An operation applying its closure to
     * every element adds nothing. One applying it to an element it picks out, or to some, makes it
     * on elements nothing here reads, and so does one handing a parameter the elements of several
     * containers each applied its own way: said not to be said of those containers, and never
     * every element for want of knowing. A closure handed no element at all is made on the
     * elements {@code around} is.
     */
    private static ElementsMetOn metOn(Core.Block block, List<Denotation> containers,
                                       Application around, InputReads entered,
                                       InputReading read) {
        List<HowAClosureIsApplied> applied = around.reads().howItIsApplied(block);
        if (applied.stream().allMatch(HowAClosureIsApplied.TO_EVERY_ELEMENT::equals)) {
            return around.metOn();
        }
        if (applied.size() > 1) {
            return notSaid(around.metOn(), containers, read,
                    new ReadingGap.ReachNotRead(ReadingGap.ReachNotRead.Why.A_PART_NOT_READ));
        }
        HowAClosureIsApplied how = applied.getFirst();
        return switch (how) {
            case TO_EVERY_ELEMENT -> around.metOn();
            case AT_MOST_ONE, TO_SOME -> notSaid(around.metOn(), containers, read,
                    new ReadingGap.ReachNotRead(ReadingGap.ReachNotRead.Why.A_PART_NOT_READ));
            case UNTIL_ONE_HOLDS, UNTIL_ONE_FAILS -> {
                Optional<ElementsHeldFrom> held = containers.size() == 1
                        ? ElementsHeldFrom.of(containers.getFirst(), read) : Optional.empty();
                if (held.isEmpty()) {
                    yield notSaid(around.metOn(), containers, read,
                            ReadingGap.REACH_IS_NO_VALUE_OF_THE_ROW);
                }
                Proposition answered = Pullback.ofATruth(block.body(), entered, read)
                        .proposition();
                yield around.metOn().stoppingIn(
                        held.get().position(),
                        how == HowAClosureIsApplied.UNTIL_ONE_HOLDS ? answered
                                : Denial.of(answered, read));
            }
        };
    }

    /**
     * {@code around}, inside a closure made on elements of {@code containers} nothing here says
     * which of: of each container that is a position of the input, or of whichever a reading
     * chooses an element of where one is not — or where which containers is not said at all.
     */
    private static ElementsMetOn notSaid(ElementsMetOn around, List<Denotation> containers,
                                         InputReading read, ReadingGap why) {
        List<TermPath> positions = new ArrayList<>();
        for (Denotation each : containers) {
            if (!(each.at().pathOf(each.value(), read.newtypes())
                    instanceof ValuesAt.At(TermPath container))) {
                return around.notSaidAnywhere(why);
            }
            positions.add(container);
        }
        if (positions.isEmpty()) {
            return around.notSaidAnywhere(why);
        }
        ElementsMetOn out = around;
        for (TermPath container : positions) {
            out = out.notSaidOf(container, why);
        }
        return out;
    }

    /**
     * What each thing an element was kept by states, read where it was decided
     * ({@link KeptTruths#stated}). One this cannot read is said as one it did not read, and
     * not as one that holds: an application it decides is one a run may not make.
     */
    private static List<Proposition> keptBy(List<ReadMeaning.Occurrence.Kept> keptWhere,
                                            InputReading read) {
        return keptWhere.stream().map(kept -> KeptTruths.stated(kept, read)).toList();
    }

    /**
     * Whether a run that takes the way the walk carried to a place inside a function value gets
     * there whatever the row is, by an application {@code by} picks: one of those is made on every
     * such run ({@link #madeWhateverTheRow}). Never where the applications are not said one by
     * one, or none is made: whether a run makes one is then nothing these say, and
     * {@link Outside} says nothing of an application inside a closure handed values nobody wrote
     * out.
     */
    default boolean reachedWheneverTheWayIs(Predicate<Application> by) {
        return this instanceof Each(var each) && each.stream().filter(by)
                .anyMatch(ClosureApplications::madeWhateverTheRow);
    }

    /** Whether every one of these is made, and gets to the place, whatever the row is:
     *  {@link #reachedWheneverTheWayIs} of each of them and not of some. */
    default boolean everyOneReachedWheneverTheWayIs() {
        return this instanceof Each(var each)
                && each.stream().allMatch(ClosureApplications::madeWhateverTheRow);
    }

    /** The names the {@code ordinal}-th of {@code of} applications of {@code block} is made in from
     *  {@code from}, or null where as many are not made there. */
    private static InputReads onApplication(int ordinal, int of, Core.Block block, InputReads from,
                                            InputReading read) {
        return (Pullback.applicationsOf(block, from, read)
                instanceof InputReads.Applications.Each(var each, var _) && each.size() == of)
                ? each.get(ordinal).reads() : null;
    }

    /**
     * Whether these are one application, made whatever the row is ({@link #madeWhateverTheRow}):
     * a body they stand in runs once on a run that gets to the place, nested ones taken together
     * with the ones around them.
     */
    default boolean oneMadeWhateverTheRow() {
        return this instanceof Each(var each) && each.size() == 1
                && madeWhateverTheRow(each.getFirst());
    }

    /**
     * Whether {@code one} is made on every run that takes the way the walk carried: nothing met
     * inside the closures on the way asks more of it ({@link Application#reached}), it stands for
     * no element of a container of the input, which a row may hold none of, and nothing beside
     * the way is asked of a row for it to be made through it ({@link ElementsMetOn#made}) — what
     * the step of a helper read at a call is made under, the arm taking an element being on
     * neither.
     */
    static boolean madeWhateverTheRow(Application one) {
        return one.reached() instanceof Proposition.Always(boolean holds) && holds
                && madeWhereverTheContainerHoldsIt(one);
    }

    /**
     * Whether every run that gets past the applications before {@code one} makes it, whatever
     * the row: what {@link #madeWhateverTheRow} asks, with where the applications before it answer
     * left to whoever reads them: it is the application of one value written out, held whatever
     * the row ({@link Application#held}).
     */
    static boolean madeWhereverTheOnesBeforeItAreGotPast(Application one) {
        return one.held().orElse(null) instanceof Proposition.Always(boolean held) && held
                && madeWhereverTheContainerHoldsIt(one);
    }

    /** Whether nothing beside what {@code one} is made under is asked of a row for it to be made:
     *  no container of the input it stops short in, and no way to a call of a helper it is in. */
    static boolean madeWhereverTheContainerHoldsIt(Application one) {
        return one.metOn().levels().isEmpty()
                && one.metOn().made() instanceof Proposition.Always(boolean made) && made;
    }

    /**
     * Whether {@code one}, standing for every element a container holds, is made on the first
     * element of a container holding one whatever the row: nothing but where an operation stops
     * short in a container is asked ({@link ElementsMetOn.Level.StopsAt}), which is of the
     * elements before it, and there are none before the first.
     */
    static boolean madeOnTheFirstElementWhateverTheRow(Application one) {
        return one.metOn().levels().stream().allMatch(ElementsMetOn.Level.StopsAt.class::isInstance)
                && one.metOn().made() instanceof Proposition.Always(boolean made) && made;
    }

    /**
     * Whether what holds on the way to a place inside these is said of each application. Where it
     * is, a condition met inside the closure goes onto what each application is reached under,
     * read in that application's names, and not onto the way every application shares — read
     * there, it would be read with the parameter standing for any of the values at once.
     */
    default boolean saysWhatStandsInIt() {
        return this instanceof Each || this instanceof None;
    }

    /**
     * The same applications past {@code condition} coming out {@code holding} on each of them.
     *
     * <p>A condition on what a walk carried says nothing a row can be asked for, but on the walk's
     * first step what it carried is its seed. Where the condition, read with each walk around the
     * application carrying its seed, comes out {@code holding} whatever the row is, the first step
     * gets past it, so a run making the application at all makes one past it, and it is left
     * standing under what it was reached under. That is said of the first step and of no other:
     * a later step is handed what the one before it answered, which the seed says nothing of, so
     * the application is not held to be made past it wherever the ones before it are got past
     * ({@link Application#heldPast}). Anything less settled than that is no such account.
     */
    default ClosureApplications taking(Core condition, boolean holding, InputReading read) {
        return switch (this) {
            case Each(var each) -> new Each(each.stream().map(one -> {
                Proposition stated = Pullback.ofATruth(condition, one.reads(), read).proposition();
                Proposition past = holding ? stated : Denial.of(stated, read);
                return (Proposition.leavesSomethingUnread(past)
                        && pastOnTheFirstStep(condition, holding, one, read)
                        ? one.heldPast(past) : one.madePast(past))
                                .forked();
            }).toList());
            case Outside(var metOn, var made) -> new Outside(metOn, made.forked());
            case NotSaid _, None _ -> this;
        };
    }

    /**
     * The same applications past a condition no one reads: each is where it was, and only what
     * says which of them there are and which call made each is kept. What {@link #taking} adds
     * on top is where each is made, which {@link #told} does not say.
     */
    default ClosureApplications takingNothingRead() {
        return switch (this) {
            case Each(var each) -> new Each(each.stream().map(Application::forked).toList());
            case Outside(var metOn, var made) -> new Outside(metOn, made.forked());
            case NotSaid _, None _ -> this;
        };
    }

    /** Whether {@code condition} comes out {@code holding} on {@code one} whatever the row is,
     *  read with every walk around it carrying its seed. */
    private static boolean pastOnTheFirstStep(Core condition, boolean holding, Application one,
                                              InputReading read) {
        if (one.carriedIn().isEmpty()) {
            return false;
        }
        InputReads first = one.carriedIn().readCarrying(seed -> seed, read.newtypes());
        return first != null && Pullback.ofATruth(condition, first, read).proposition()
                instanceof Proposition.Always(boolean holds) && holds == holding;
    }

    /**
     * The same applications, inside the step of a walk from a seed that takes what it carries on
     * {@code accumulator} and starts from {@code seed}.
     */
    default ClosureApplications carryingIntoTheFirst(Core.Binder accumulator, Denotation seed) {
        if (!(this instanceof Each(var each))) {
            return this;
        }
        return new Each(each.stream().map(one -> one.carrying(accumulator.binding(), seed))
                .toList());
    }

    /**
     * The same applications past {@code step}, which is no step into an arm.
     *
     * <p>An arm is entered by name ({@link #choosing}), with what entering it states, so every
     * application is reached under that as well. Entered here, an arm would add nothing to any of
     * them, and an application taking another arm would be read as one that reached this one — so
     * it is refused rather than answered.
     */
    default ClosureApplications entering(ScopeStep step, Symbols symbols,
                                         DeclarationNewtypes newtypes) {
        if (step instanceof ScopeStep.Chosen) {
            throw new IllegalStateException("an arm is entered by naming what entering it states,"
                    + " and was entered by a step: " + step);
        }
        return moved(reads -> reads.entering(step, symbols, newtypes));
    }

    /** The same applications with {@code binder} standing for {@code value}. */
    default ClosureApplications and(Core.Binder binder, Core value) {
        return moved(reads -> reads.and(binder, value));
    }

    /**
     * The applications that enter the arm {@code decidedBy} decides, inside it, each reached under
     * what entering the arm states on it as well.
     *
     * <p>An application handed a value of a case the arm does not take never enters it, so it is
     * left out rather than read in an arm it does not reach. Where none enters, no run reaches
     * what is in the arm ({@link None}).
     *
     * <p>One that may enter it enters it where what {@code entered} states of it holds, read in
     * that application's names: a run making the application on one value and taking another arm
     * did not get to what is in this one. Null where nothing is added: an {@code if} whose
     * condition was already {@link #taking taken}, or an arm entered by a step that says no more
     * than which arm it is ({@link #entering}).
     */
    default ClosureApplications choosing(Choice.Decides decidedBy, Symbols symbols,
                                         DeclarationNewtypes newtypes,
                                         Function<InputReads, Proposition> entered) {
        if (this instanceof Outside(var metOn, var made)) {
            return new Outside(metOn, made.forked());
        }
        if (!(this instanceof Each(var each))) {
            return this;
        }
        List<Application> entering = each.stream()
                .filter(one -> mayEnter(one, decidedBy, symbols, newtypes))
                .map(one -> {
                    Application in = one.down(from -> from.choosing(decidedBy, symbols, newtypes));
                    return (entered == null ? in : in.madePast(entered.apply(one.reads())))
                            .forked();
                })
                .toList();
        return entering.isEmpty() ? new None() : new Each(entering);
    }

    /**
     * Whether {@code one} may enter the arm {@code decidedBy} decides: everywhere but an arm of a
     * case its value is known not to take. Every other way of deciding an arm turns on what the row
     * holds, and an application is read in it as one the row may take.
     */
    private static boolean mayEnter(Application one, Choice.Decides decidedBy, Symbols symbols,
                                    DeclarationNewtypes newtypes) {
        return switch (decidedBy) {
            case Choice.Decides.ACase arm -> !one.reads()
                    .whetherEveryRowTakes(arm.arm(), arm.scrutinee(), symbols, newtypes)
                    .equals(Optional.of(false));
            case Choice.Decides.ACondition _ -> true;
            case Choice.Decides.ItWasBuilt _ -> true;
            case Choice.Decides.ItDeparted _ -> true;
            case Choice.Decides.ByArgumentRelations _ -> true;
        };
    }

    private ClosureApplications moved(UnaryOperator<InputReads> step) {
        return switch (this) {
            case Each(var each) -> new Each(each.stream()
                    .map(one -> one.down(step))
                    .toList());
            case Outside _, NotSaid _, None _ -> this;
        };
    }
}
