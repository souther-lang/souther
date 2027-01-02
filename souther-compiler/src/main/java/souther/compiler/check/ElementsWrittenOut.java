package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.core.GrowingFold;
import souther.compiler.semantics.PieceOfAnElement;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import net.unit8.notation199x.ScalarValues;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.LongStream;

/**
 * Every element a container holds, written out, in the order a walk of it meets them and each with
 * what it was kept by — where the container is a list written in the source, the code points of a
 * text written in the source, a list an operation put together of a piece of each element of one —
 * the operation standing as itself or the walk it was expanded into ({@link #piecesOf}) — or a list
 * a choice answers ({@link Choice}), each of its arms one of these.
 *
 * <p>One walk for every reader that writes a container out, whatever it reads names in. The reading
 * of an input and the discharge of a rule read names in two environments, and each hands this the
 * two things it asks of one ({@link Reading}); which elements a container holds, in which order and
 * kept by what, is decided here and nowhere else. Two walks would be two answers the first time one
 * of them learned an operation the other did not — a rule measured as {@code c - 48} and checked as
 * {@code c} less some number.
 *
 * <p>What each piece is, is what the operation is proved to make of an element, and nothing read
 * off its name. A map's piece is the step's answer on the element, read where the step is handed
 * it; a filter's is the element itself, kept where the step's answer on it holds; a flatMap's is
 * every element of the step's answer on it, written out by this same walk. A choice's are every
 * element of each arm, kept where the arm is taken. What an occurrence was kept by is carried down
 * every level, each truth read where it was decided.
 *
 * <p>An occurrence a filter dropped is written out as well, kept where its truth holds. Whether it
 * holds is a question about the values, and the answer is a reader's. What this answers itself is
 * the narrower question of what is there on every run ({@link #sizeOf}, {@link #picked}), where a
 * truth that comes out the same every time is that answer on every run.
 */
public final class ElementsWrittenOut {

    /**
     * How many occurrences a walk writes out, at every level it passes, before it stops.
     *
     * <p>A bound on the work and not on what a reader takes: an occurrence a filter drops and one at
     * a level a flatMap goes through are written out as much as one in the answer. Past it the
     * container is one this could write out and does not. No reader of a condition takes more
     * applications of a closure than the readings it reads one condition in, so this is held above
     * that figure and leaves room for the levels on the way to it.
     */
    public static final int MOST_WALKED = 1024;

    private ElementsWrittenOut() {
    }

    /**
     * What a walk asks of the environment {@code E} a reader reads names in.
     *
     * @param <E> the environment
     */
    public interface Reading<E> {

        /** The library {@code Kernel}s are looked up against. */
        Symbols symbols();

        /** {@code e} where it stands in {@code at}, followed through the names it was given. */
        Stood<E> standing(Core e, E at);

        /** {@code at} with {@code element} handed {@code value}, as {@code on}, an application of a
         *  step to an element, hands its parameter one. */
        E handing(E at, BindingId element, Stood<E> value, Place.Applied<E> on);

        /** The same, where {@code operation} is what applies the step, to the {@code index}th
         *  element of what it walks: for a reader that tells what is evaluated in a step's body by
         *  the application it is evaluated on. */
        default E handing(E at, BindingId element, Stood<E> value, Place.Applied<E> on,
                          Stood<E> operation, int index) {
            return handing(at, element, value, on);
        }

        /** {@code at} with what choosing the arm {@code decidedBy} decides entered, as the arm's
         *  answer is read. */
        E choosing(E at, Choice.Decides decidedBy);

        /** What {@code value} comes to at compile time where it stands ({@link FoldedValue}), or
         *  empty where it is no constant. */
        Optional<Object> folded(Stood<E> value);

        /** How {@code truth} came out on the way to where it stands, where that says so of every run
         *  there; empty for a reader that knows nothing of the runs it reads. */
        default Optional<Boolean> settled(Stood<E> truth) {
            return Optional.empty();
        }

        /** What the walk handing {@code element} its elements answers, as the body the reading at
         *  {@code at} is of says ({@link ElementBindings#assembledAt}), or null where it says
         *  nothing. */
        ElementBindings.AssembledWalk assembledAt(BindingId element, E at);
    }

    /** An expression and the environment its names are read in, which travel together. */
    public record Stood<E>(Core value, E at) {

        public Stood {
            Objects.requireNonNull(value, "a value stands somewhere");
        }
    }

    /**
     * One element a container holds where every one of {@code keptWhere} holds.
     *
     * @param keptWhere the truths it was kept by, each read where it was decided, those decided
     *                  first first — none where nothing keeps it out
     * @param answered  which application of the step that made {@code value} this is, as a run
     *                  counts the applications it makes of that step while it works the container
     *                  out ({@link Progress#applied}). Empty where {@code value} is no step's
     *                  answer, and where the count is not the same on every run
     * @param within    the applications it was written out by, each after the ones what it was
     *                  handed was written out by
     * @param place     which element this is
     */
    public record Occurrence<E>(Stood<E> value, List<Kept<E>> keptWhere, OptionalInt answered,
                                List<Application> within, Place<E> place) {

        public Occurrence {
            Objects.requireNonNull(value, "an occurrence is of some value");
            keptWhere = List.copyOf(keptWhere);
            Objects.requireNonNull(answered,
                    "an occurrence is answered by some application or none");
            within = List.copyOf(within);
            Objects.requireNonNull(place, "an occurrence was written out by something");
        }

        /** {@code value}, the {@code index}th element the expression {@code by} writes. */
        static <E> Occurrence<E> always(Stood<E> value, Stood<E> by, int index) {
            return new Occurrence<>(value, List.of(), OptionalInt.empty(), List.of(),
                    new Place.Held<>(by, index));
        }

        Occurrence<E> keptAlsoWhere(List<Kept<E>> more) {
            return new Occurrence<>(value, joined(more, keptWhere), answered, within, place);
        }

        /** The same occurrence, as an element of the container that {@code made}, the last of
         *  {@code by}, answered. */
        Occurrence<E> among(Place.Applied<E> made, List<Application> by) {
            return new Occurrence<>(value, keptWhere, answered, joined(by, within),
                    new Place.Among<>(made, place));
        }
    }

    private static <T> List<T> joined(List<T> first, List<T> then) {
        List<T> all = new ArrayList<>(first);
        all.addAll(then);
        return Collections.unmodifiableList(all);
    }

    /**
     * Which element of a container one is, said by what wrote it out.
     *
     * <p>Nothing here is the value the element is. A list may hold one value twice, and two
     * applications of a step may answer one list bound outside it: each is an element of its own,
     * and a step handed both is applied twice. Neither is anything here an object made as the
     * container is walked, so a container walked again has its elements where it had them.
     *
     * <p>An application of a step is a place too, being the place of what it answers. Whatever is
     * evaluated in a step's body is evaluated once for each of its applications, so an evaluation is
     * told from another of the same expression by the application it is made on.
     */
    public sealed interface Place<E> {

        /** The {@code index}th of the values the expression {@code by} writes. */
        record Held<E>(Stood<E> by, int index) implements Place<E> {}

        /**
         * What the application of a step to the element at {@code to} answers, and that application.
         *
         * @param step the function as the operation applying it was handed it, which is one
         *             expression for each operation however many of them are handed one function
         */
        record Applied<E>(Stood<E> step, Place<E> to) implements Place<E> {}

        /** The element at {@code inside} of the container {@code made} answered. */
        record Among<E>(Applied<E> made, Place<E> inside) implements Place<E> {}
    }

    /**
     * One application of a step that a run makes while it works a container out, or that it may.
     *
     * <p>Told from the others of the step by {@code which}, counting from none those the walk meets.
     * One met again is the one it was: an expression is evaluated once for each application of the
     * innermost function whose body writes it, however many times a name for what it came to is
     * read, so a container bound outside a step and walked on each application of it was put
     * together once.
     *
     * @param body    the step's body, and not a copy of it, so that whether an expression is written
     *                in it is a question of where the expression is
     * @param counted which application of the step a run counts it as, or empty where a run makes
     *                none or the count is not the same on every run
     * @param made    whether a run makes it: on every run, on none, or null where that turns on the
     *                run
     */
    public record Application(Core body, int which, OptionalInt counted, Boolean made) {

        /** What is evaluated outside every step of the walk. */
        private static final Application OUTSIDE =
                new Application(null, 0, OptionalInt.empty(), true);

        /** The last of {@code within}, each of which is inside those before it or beside them, whose
         *  step writes {@code expression}, or null where none does. */
        public static Application evaluating(Core expression, List<Application> within) {
            for (Application each : within.reversed()) {
                if (Core.writes(each.body(), expression)) {
                    return each;
                }
            }
            return null;
        }

        /** The same application of the same step, whatever is known of it. */
        @Override
        public boolean equals(Object other) {
            return other instanceof Application one && one.body == body && one.which == which;
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(body) + which;
        }
    }

    /**
     * How far one walk has got: how many occurrences it has written out, and the applications of
     * each step it has met.
     *
     * <p>Over the whole walk and not over the container a step is handed. An operation written in a
     * step is evaluated on each application of that step, and a run goes on counting the
     * applications the operation makes from one evaluation of it to the next.
     */
    private static final class Progress {

        /** The count of a step a run may have applied more times or fewer. */
        private static final int UNSETTLED = -1;

        private int walked;

        /** How many applications of each step a run has made. */
        private Map<Core, Integer> made = new IdentityHashMap<>();

        /** How many applications of each step this walk has met. */
        private final Map<Core, Integer> met = new IdentityHashMap<>();

        /** The applications each operation makes, by the application the operation is evaluated on:
         *  one to each element of what it is handed, in order. */
        private final Map<Application, Map<Core, List<Application>>> of = new HashMap<>();

        /** Whether one occurrence more is past {@link #MOST_WALKED}. */
        boolean pastTheFigure() {
            return ++walked > MOST_WALKED;
        }

        /**
         * The application of {@code body} that {@code operation}, evaluated on {@code on}, makes to
         * the {@code index}th element it is handed, which is there as {@code handed} says: on every
         * run, on none, or null where that turns on the run.
         */
        Application applied(Core operation, Application on, Core body, int index, Boolean handed) {
            List<Application> already = of.computeIfAbsent(on, _ -> new IdentityHashMap<>())
                    .computeIfAbsent(operation, _ -> new ArrayList<>());
            if (index == already.size()) {
                Boolean here = both(on.made(), handed);
                already.add(new Application(body, met.merge(body, 1, Integer::sum),
                        counted(body, here), here));
            }
            return already.get(index);
        }

        private OptionalInt counted(Core body, Boolean here) {
            if (Boolean.FALSE.equals(here)) {
                return OptionalInt.empty();
            }
            int before = made.getOrDefault(body, 0);
            if (here == null || before == UNSETTLED) {
                made.put(body, UNSETTLED);
                return OptionalInt.empty();
            }
            made.put(body, before + 1);
            return OptionalInt.of(before);
        }

        /** Whether two things are both so, each on every run, on none, or null where it turns on
         *  the run. */
        private static Boolean both(Boolean one, Boolean other) {
            if (Boolean.FALSE.equals(one) || Boolean.FALSE.equals(other)) {
                return false;
            }
            return (one == null || other == null) ? null : true;
        }

        /** What a run has made past a choice of which it takes one arm, each of {@code arms} being
         *  what it has made past that one: as many as the arms agree on. */
        private static Map<Core, Integer> pastAnyOf(List<Map<Core, Integer>> arms) {
            Map<Core, Integer> past = new IdentityHashMap<>(arms.getFirst());
            for (Map<Core, Integer> arm : arms) {
                past.replaceAll((body, count) -> count.equals(arm.get(body)) ? count : UNSETTLED);
                arm.keySet().forEach(body -> past.putIfAbsent(body, UNSETTLED));
            }
            return past;
        }
    }

    /** What an occurrence was kept by. */
    public sealed interface Kept<E> {

        /**
         * A truth, and which way it came out: a filter's step on the element.
         *
         * <p>Of one application of the step, and the occurrences made of what an application kept
         * are kept by that one application and say so. A flatMap after a filter writes the same
         * kept element out twice; the step was applied to it once, and two occurrences are not two
         * applications.
         *
         * @param application which application of the step this is, as a run counts them
         *                    ({@link Progress#applied}): the elements kept out on every run are
         *                    not handed it and are no application. Empty where the count is not
         *                    the same on every run
         */
        record ATruth<E>(Stood<E> truth, boolean holds, OptionalInt application)
                implements Kept<E> {

            public ATruth {
                Objects.requireNonNull(truth, "an occurrence is kept by some truth");
                Objects.requireNonNull(application,
                        "a truth is of some application or none that can be numbered");
                if (application.isPresent() && application.getAsInt() < 0) {
                    throw new IllegalArgumentException(
                            "applications are counted from none: " + application);
                }
            }
        }

        /**
         * The arm {@code part} of {@code fork} being the one a run takes, as {@link Choice}
         * numbers its arms.
         *
         * <p>The fork and not what decides the arm, because an arm is taken where its own way of
         * being decided holds and no arm before it was taken: which one is taken is a fact of the
         * whole fork.
         */
        record AnArm<E>(Stood<E> fork, int part) implements Kept<E> {

            public AnArm {
                Objects.requireNonNull(fork, "an arm is an arm of some fork");
            }
        }
    }

    /** What a walk of a container came to. */
    public sealed interface Walked<E> {

        /** The occurrences, in order — every one of them, or as many as were asked for. */
        record Each<E>(List<Occurrence<E>> each) implements Walked<E> {

            public Each {
                each = List.copyOf(each);
            }
        }

        /** More than {@link #MOST_WALKED} on the way. */
        record PastTheFigure<E>() implements Walked<E> {}

        /** Not a container this walk writes out. */
        record NotWrittenOut<E>() implements Walked<E> {}
    }

    /**
     * The list written in the source that {@code container} stands at, with where its elements are
     * read, or empty where it stands at any other container.
     *
     * <p>Followed through the names it was given and the helpers whose body answers it: a helper
     * is read where its parameters are the values it was handed. The elements of such a list are
     * the ones the walk of it writes out ({@link #of}), whichever way it was reached. What a run
     * works out to reach the list is not asked here, since the value a name or a {@code let}
     * stands at leaves it out; a reader that tells the elements asks it of the container as it is
     * written ({@link AffineForms#listWrittenOutBy}).
     */
    public static <E> Optional<AffineForms.ListWrittenOut<E>> listItStandsAt(
            Stood<E> container, Reading<E> reading) {
        Stood<E> here = reading.standing(container.value(), container.at());
        return Core.withoutStanding(here.value()) instanceof Core.ListLit list
                ? Optional.of(new AffineForms.ListWrittenOut<>(list, here.at()))
                : Optional.empty();
    }

    /**
     * Every element {@code container} holds.
     *
     * <p>Of the container as it stands, through the names it was given, the {@code let}s around it
     * and the helpers whose body answers it ({@link Reading#standing}): a container is asked here
     * as the walk below asks the one it takes its elements from, so what a reader hands over is not
     * made to stand for itself first.
     */
    public static <E> Walked<E> of(Stood<E> container, Reading<E> reading) {
        return of(standing(container, reading), reading, Integer.MAX_VALUE, List.of(),
                new Progress());
    }

    /** {@code container} where it stands. */
    private static <E> Stood<E> standing(Stood<E> container, Reading<E> reading) {
        return reading.standing(container.value(), container.at());
    }

    /**
     * How many elements {@code container} holds where that is written down, or empty where it is
     * not.
     *
     * <p>A text written down holds as many as its code points, counted as a run counts them. A list
     * written in the source holds as many as it was written with, however each was arrived at and
     * however many there are. Any other container holds as many as the walk writes out that are
     * there on every run ({@link #onEveryRun}) — one a step keeps on a condition that turns on the
     * run makes the count turn on it too, and one past the figure leaves it unwritten.
     */
    public static <E> OptionalLong sizeOf(Stood<E> asked, Reading<E> reading) {
        Stood<E> container = standing(asked, reading);
        Core value = Core.withoutStanding(container.value());
        if (value instanceof Core.Str text) {
            return OptionalLong.of(ScalarValues.count(text.value()));
        }
        if (value instanceof Core.ListLit written) {
            return OptionalLong.of(written.elements().size());
        }
        if (!(of(container, reading) instanceof Walked.Each<E>(List<Occurrence<E>> each))) {
            return OptionalLong.empty();
        }
        long there = 0;
        for (Occurrence<E> one : each) {
            Boolean kept = onEveryRun(one, reading);
            if (kept == null) {
                return OptionalLong.empty();
            }
            there += kept ? 1 : 0;
        }
        return OptionalLong.of(there);
    }

    /**
     * The most elements {@code container} holds on any run where that is written down, or empty
     * where it is not: the elements the walk writes out, less those that are there on no run.
     * Where every one is there on every run it is the count {@link #sizeOf} answers.
     *
     * <p>The container is walked once: an occurrence there on every run or turning on the run is
     * counted and one there on no run is not, which, where none turns on the run, is the count of
     * those there on every run.
     */
    public static <E> OptionalLong mostOf(Stood<E> asked, Reading<E> reading) {
        Stood<E> container = standing(asked, reading);
        Core value = Core.withoutStanding(container.value());
        if (value instanceof Core.Str || value instanceof Core.ListLit) {
            return sizeOf(container, reading);
        }
        if (!(of(container, reading) instanceof Walked.Each<E>(List<Occurrence<E>> each))) {
            return OptionalLong.empty();
        }
        long there = 0;
        for (Occurrence<E> one : each) {
            there += Boolean.FALSE.equals(onEveryRun(one, reading)) ? 0 : 1;
        }
        return OptionalLong.of(there);
    }

    /**
     * Whether {@code one} is there on every run: false where one truth it was kept by comes out the
     * other way on every run, whatever the others do; true where every one comes out the way it was
     * kept by on every run; and null where neither is so, one of them turning on the run.
     *
     * <p>Which arm of a choice a run takes is not folded here, so an occurrence kept by one turns
     * on the run.
     */
    static <E> Boolean onEveryRun(Occurrence<E> one, Reading<E> reading) {
        boolean decided = true;
        for (Kept<E> kept : one.keptWhere()) {
            switch (kept) {
                case Kept.ATruth<E>(Stood<E> truth, boolean wanted, OptionalInt _) -> {
                    if (!(reading.folded(truth).or(() -> reading.settled(truth)).orElse(null)
                            instanceof Boolean holds)) {
                        decided = false;
                    } else if (holds != wanted) {
                        return false;
                    }
                }
                case Kept.AnArm<E> _ -> decided = false;
            }
        }
        return decided ? true : null;
    }

    /**
     * The element {@code List.get(index, list)} holds where it holds one, or null where which it is
     * is not one answer.
     *
     * <p>Where {@code option} stands as such a call, the index stands as a number written down and
     * the list is written out up to and including that element, with each of them there on every
     * run or on none ({@link #onEveryRun}). An element some step keeps on some runs and not others
     * moves every element after it, and is itself the one picked only where it is kept — so where
     * any of the elements up to and including the one picked turns on the run, nothing is said. One
     * there on no run moves nothing and is passed over. The list is written out that far and no
     * further, since the elements past the one picked move nothing.
     */
    public static <E> Occurrence<E> picked(Core option, E at, Reading<E> reading) {
        Stood<E> call = reading.standing(option, at);
        if (!(AnOperationApplied.of(call.value()) instanceof AnOperationApplied applied)
                || !(applied.picks() instanceof AnOperationApplied.Picked picked)
                || !(Core.withoutStanding(reading.standing(picked.index(), call.at()).value())
                        instanceof Core.Int index)
                || index.value() < 0 || index.value() >= MOST_WALKED) {
            return null;
        }
        Stood<E> list = reading.standing(picked.list(), call.at());
        // As many as the index reaches, and as many again for each passed over on the way.
        int enough = (int) index.value() + 1;
        while (true) {
            if (!(of(list, reading, enough, List.of(), new Progress())
                    instanceof Walked.Each<E>(List<Occurrence<E>> each))) {
                return null;
            }
            int left = (int) index.value();
            for (Occurrence<E> one : each) {
                Boolean there = onEveryRun(one, reading);
                if (there == null) {
                    return null;
                }
                if (there && left-- == 0) {
                    return one;
                }
            }
            if (each.size() < enough || enough >= MOST_WALKED) {
                return null;
            }
            enough = Math.min(MOST_WALKED, enough + left + 1);
        }
    }

    /** The first {@code enough} occurrences {@code container} holds, or every one where it holds
     *  fewer, read on the applications {@code within} and counting into {@code progress}. */
    private static <E> Walked<E> of(Stood<E> container, Reading<E> reading, int enough,
                                    List<Application> within, Progress progress) {
        E at = container.at();
        Core value = Core.withoutStanding(container.value());
        if (value instanceof Core.ListLit written) {
            // Which value each member is does not turn on the type it stands as in the list.
            return written(written.elements().stream().map(Core::withoutStanding).iterator(), at,
                    container, enough, progress);
        }
        AnOperationApplied listing = AnOperationApplied.of(value);
        if (listing != null && listing.whoseCodePointsItLists() != null) {
            return codePointsOf(reading.standing(listing.whoseCodePointsItLists(), at), container,
                    enough, progress);
        }
        if (listing != null && listing.between() != null) {
            return rangeOf(listing.between(), container, reading, enough, progress);
        }
        Pieces<E> pieces = piecesOf(value, at, reading);
        if (pieces == null) {
            Choice choice = Choice.of(value);
            return choice == null ? new Walked.NotWrittenOut<>()
                    : chosen(value, choice, at, reading, enough, within, progress);
        }
        E stepAt = pieces.at();
        // A map's and a filter's pieces are one to an element, so as many elements are enough; a
        // flatMap's are any number to an element, so its elements are walked until enough pieces
        // are.
        int ofTheSource = switch (pieces.piece()) {
            case THE_CLOSURES_ANSWER, THE_ELEMENT_WHERE_IT_HOLDS -> enough;
            case WHAT_THE_CLOSURE_ANSWERS -> Integer.MAX_VALUE;
        };
        Walked<E> from = of(reading.standing(pieces.walked(), at), reading, ofTheSource, within,
                progress);
        if (!(from instanceof Walked.Each<E>(List<Occurrence<E>> elements))) {
            return from;
        }
        BindingId element = pieces.element();
        Application evaluated = Application.evaluating(value, within);
        List<Occurrence<E>> out = new ArrayList<>();
        for (int i = 0; i < elements.size() && out.size() < enough; i++) {
            Occurrence<E> each = elements.get(i);
            Application application = progress.applied(value,
                    evaluated == null ? Application.OUTSIDE : evaluated, pieces.body(), i,
                    onEveryRun(each, reading));
            List<Application> by = joined(each.within(), List.of(application));
            Place.Applied<E> on =
                    new Place.Applied<>(new Stood<>(pieces.step(), at), each.place());
            // The step's body read on the application handing it this element.
            Stood<E> answered = new Stood<>(pieces.body(), reading.handing(stepAt, element,
                    each.value(), on, new Stood<>(value, at), i));
            switch (pieces.piece()) {
                case THE_CLOSURES_ANSWER -> {
                    if (progress.pastTheFigure()) {
                        return new Walked.PastTheFigure<>();
                    }
                    out.add(new Occurrence<>(answered, each.keptWhere(), application.counted(), by,
                            on));
                }
                case THE_ELEMENT_WHERE_IT_HOLDS -> {
                    if (progress.pastTheFigure()) {
                        return new Walked.PastTheFigure<>();
                    }
                    List<Kept<E>> kept = new ArrayList<>(each.keptWhere());
                    kept.add(new Kept.ATruth<>(answered, true, application.counted()));
                    out.add(new Occurrence<>(each.value(), kept, each.answered(), each.within(),
                            each.place()));
                }
                case WHAT_THE_CLOSURE_ANSWERS -> {
                    Walked<E> inside = of(reading.standing(answered.value(), answered.at()),
                            reading, enough - out.size(), joined(within, by), progress);
                    if (!(inside instanceof Walked.Each<E>(List<Occurrence<E>> made))) {
                        return inside;
                    }
                    made.forEach(one ->
                            out.add(one.keptAlsoWhere(each.keptWhere()).among(on, by)));
                }
            }
        }
        return new Walked.Each<>(out);
    }

    /**
     * How a container is put together of a piece of each element of another: {@code body} read
     * with {@code element} handed one of the elements of {@code walked}, in {@code at}, is what the
     * piece is made of. {@code step} is the function as the operation was handed it
     * ({@link Place.Applied}).
     */
    private record Pieces<E>(Core step, Core body, BindingId element, E at, Core walked,
                             PieceOfAnElement piece) {}

    /**
     * How {@code value}, standing in {@code at}, is put together of a piece of each element of
     * another container, or null where nothing says it is.
     *
     * <p>Two things can say so, and one answer comes of either. Where the operation still stands
     * as itself, its declaration does ({@link ElementBindings#piecesOfEachElement}), and the step is
     * the block the call was handed. Where it has been expanded and the walk it answered rewritten,
     * the expansion wrote it down ({@link ElementBindings#assembledAt}): the walk is found by the
     * element it hands ({@link GrowingFold#elementBindingOf}), and what the closure answers is what
     * the {@code let} binding its parameter answers, wherever in the walk's step that stands. The
     * walk is looked into for that binding and for nothing else: what its step does with the
     * piece is what was proved and not read. Once for each walk of the container, over the step
     * the walk then reads on every element, so looking costs no more than one element does.
     */
    private static <E> Pieces<E> piecesOf(Core value, E at, Reading<E> reading) {
        // Each block the call's closures stand as, with where it was written: the step's body is
        // read there, under the element it is handed, and not where the call stands.
        Map<Core.Block, E> written = new IdentityHashMap<>();
        ElementBindings.PiecesOfEachElement declared = ElementBindings.piecesOfEachElement(value,
                closure -> {
                    Stood<E> stood = reading.standing(closure, at);
                    if (!(Core.withoutStanding(stood.value()) instanceof Core.Block block)) {
                        return null;
                    }
                    written.put(block, stood.at());
                    return block;
                });
        if (declared != null) {
            return declared.element() == null || declared.element().binding() == null ? null
                    : new Pieces<>(declared.closure(), declared.step().body(),
                            declared.element().binding(),
                            written.getOrDefault(declared.step(), at), declared.walked(),
                            declared.piece());
        }
        BindingId handed = GrowingFold.elementBindingOf(value);
        ElementBindings.AssembledWalk assembled =
                handed == null ? null : reading.assembledAt(handed, at);
        Core.LetIn applied = assembled == null ? null : bound(value, assembled.parameter());
        // The closure is written where the walk stands, which is where its body is read, and the walk
        // is handed the step it is written in.
        return applied == null ? null
                : new Pieces<>(Core.withoutStanding(value) instanceof Core.Call walk
                                ? walk.args().getFirst() : value,
                        applied.body(), assembled.parameter(), at, assembled.walked(),
                        assembled.piece());
    }

    /** The {@code let} in {@code e} that binds {@code binding}, or null where none does. */
    private static Core.LetIn bound(Core e, BindingId binding) {
        if (e instanceof Core.LetIn let && let.binder() != null
                && binding.equals(let.binder().binding())) {
            return let;
        }
        Core.LetIn[] found = {null};
        Core.forEachChild(e, child -> {
            if (found[0] == null) {
                found[0] = bound(child, binding);
            }
        });
        return found[0];
    }

    /**
     * The occurrences each arm of {@code choice}, which {@code fork} is, answers — the arms in the
     * order {@link Choice} numbers them, each read where its arm is entered and kept where it is
     * taken.
     *
     * <p>Every arm walked or nothing: an arm this cannot write out holds elements a run taking it
     * walks, so the others alone are not every element the container may hold. The arms past the
     * first {@code enough} occurrences are not walked, as the elements past them are not by any
     * other step of this walk: what is asked for is the first ones. What taking an arm states
     * is not said here, however the arm is decided: it is a fact of the whole fork, and its reader
     * is the reader of conditions.
     */
    private static <E> Walked<E> chosen(Core fork, Choice choice, E at, Reading<E> reading,
                                        int enough, List<Application> within,
                                        Progress progress) {
        List<Occurrence<E>> out = new ArrayList<>();
        Map<Core, Integer> before = progress.made;
        List<Map<Core, Integer>> past = new ArrayList<>();
        for (int part = 0; part < choice.arms().size() && out.size() < enough; part++) {
            Choice.Arm arm = choice.arms().get(part);
            Kept<E> taken = new Kept.AnArm<>(new Stood<>(fork, at), part);
            progress.made = new IdentityHashMap<>(before);
            Walked<E> inside = of(reading.standing(arm.answers(),
                    reading.choosing(at, arm.decidedBy())), reading, enough - out.size(), within,
                    progress);
            if (!(inside instanceof Walked.Each<E>(List<Occurrence<E>> made))) {
                return inside;
            }
            past.add(progress.made);
            made.forEach(one -> out.add(one.keptAlsoWhere(List.of(taken))));
        }
        progress.made = past.isEmpty() ? before : Progress.pastAnyOf(past);
        return new Walked.Each<>(out);
    }

    /** The first {@code enough} of the values {@code each}, read in {@code at}, that the expression
     *  {@code by} writes. */
    private static <E> Walked<E> written(Iterator<Core> each, E at, Stood<E> by, int enough,
                                         Progress progress) {
        List<Occurrence<E>> out = new ArrayList<>();
        while (each.hasNext() && out.size() < enough) {
            if (progress.pastTheFigure()) {
                return new Walked.PastTheFigure<>();
            }
            out.add(Occurrence.always(new Stood<>(each.next(), at), by, out.size()));
        }
        return new Walked.Each<>(out);
    }

    /**
     * The numbers {@code List.rangeInclusive(from, to)} holds, from {@code from} up to and
     * including {@code to}, where both stand as numbers written down — none where {@code from} is
     * past {@code to}, and nothing written out where either turns on the run.
     */
    private static <E> Walked<E> rangeOf(AnOperationApplied.Between bounds, Stood<E> call,
                                         Reading<E> reading, int enough, Progress progress) {
        E at = call.at();
        if (!(reading.folded(reading.standing(bounds.from(), at)).orElse(null) instanceof Long from)
                || !(reading.folded(reading.standing(bounds.to(), at)).orElse(null)
                        instanceof Long to)) {
            return new Walked.NotWrittenOut<>();
        }
        // Made as they are asked for, so a span no long holds stops at the figure.
        return written(LongStream.rangeClosed(from, to)
                .<Core>mapToObj(each -> new Core.Int(each, Type.INT, call.value().pos()))
                .iterator(), at, call, enough, progress);
    }

    /** The code points of the text {@code text} stands as ({@link WrittenCodePoints}), or nothing
     *  written out where it is not one written down. */
    private static <E> Walked<E> codePointsOf(Stood<E> text, Stood<E> call, int enough,
                                              Progress progress) {
        return Core.withoutStanding(text.value()) instanceof Core.Str written
                ? written(WrittenCodePoints.of(written.value(), Math.min(enough, MOST_WALKED + 1),
                        call.value().pos()).iterator(), text.at(), call, enough, progress)
                : new Walked.NotWrittenOut<>();
    }
}
