package souther.compiler.meaning;

import souther.compiler.inputs.ElementsNamed;
import souther.compiler.meaning.Supposition.LinesAreDrawn;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.types.ModelOccurrence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * One concluding of a derivation: what each of its steps comes to, with the parts nothing read
 * numbered in the order they are met.
 *
 * <p>The numbers are given here and not where the reading stopped. A reading may try more than one
 * rule at a place and keep one, and a part a rule it did not keep stopped at was never part of what
 * is stated — numbered as it was met, it would move the number of every part after it.
 *
 * <p><b>A part nothing read is the stop it was made at.</b> One stop is one number however often
 * and for whomever what stopped there is concluded, and two stops are two numbers however alike
 * they are. The numbers are of one concluding: statements put together with one another are
 * concluded by one, since a number of another is another part.
 *
 * <p>Kept by step, by identity, because a step and its conclusion are what a reader of where each
 * part was read off asks about: two steps alike in every component are still two places in the
 * condition. So a step made out of another is held by the one it is made out of, and is not made
 * again where it is asked for.
 *
 * <p><b>And under what it supposes ({@link Supposition}).</b> A walk's step is read once, with what
 * the walk carried into it standing as itself, and concluded once for each way that value is
 * supposed to have come out ({@link #supposing}). A step that never asks a supposition concludes the
 * same whichever way it is, so it is concluded once for both: what is kept of a step is the
 * suppositions it asked, and it is taken again wherever those are the same. Whether the lines drawn
 * or the rows asked are what is concluded is supposed as any other is.
 * Concluded where nothing supposes it, a carried value is itself ({@link Proposition.Carried}): a
 * part read, which a walk deciding how it closes takes either way.
 */
public final class Conclusion {

    /**
     * How many parts a step is concluded with
     * ({@link CompositionBudget#PARTS_A_DERIVATION_CONCLUDES}), read here and nowhere else.
     */
    private static final CompositionBudget PARTS = CompositionBudget.PARTS_A_DERIVATION_CONCLUDES;

    /**
     * How many ways of keeping elements a statement over them is written out from
     * ({@link CompositionBudget#WAYS_A_STATEMENT_IS_WRITTEN_OUT_OVER}), read here and nowhere
     * else.
     */
    private static final CompositionBudget WAYS =
            CompositionBudget.WAYS_A_STATEMENT_IS_WRITTEN_OUT_OVER;

    /**
     * The most ways that are written out where a statement over them is concluded. A statement
     * over more is held as what its cases are written out from, and written out where a reader
     * asks for them.
     */
    private static final long WRITTEN_AT_ONCE = 64;

    /** Why a number of a way is not held, each a stop of its own at the way. */
    private static final List<UnheldNumber> WHY_NOT_HELD = List.of(UnheldNumber.values());

    /** Whether the cases of a statement over {@code kept} are written out where it is concluded. */
    static boolean writtenAtOnce(KeptWays kept) {
        return kept.work(kept.undecided(), WRITTEN_AT_ONCE + 1, false) <= WRITTEN_AT_ONCE;
    }

    /** What every concluding made from one by supposing more shares: where, the numbering, and
     *  what each step came to. */
    private static final class Shared {
        private final Optional<ModelOccurrence> where;
        private final Map<Derivation, List<Kept>> kept = new IdentityHashMap<>();
        /** The carried values each step can turn on ({@link Conclusion#carriedInto}). */
        private final Map<Derivation, Set<ACarriedValue>> carriedInto = new IdentityHashMap<>();
        /** The concluding steps are taken from where what they come to is the same wherever they
         *  stand ({@link Conclusion#Conclusion(Optional, Conclusion)}), or null where none is. */
        private final Shared beside;
        /** Whether a statement stops for nothing but coming to too many parts. */
        private final StatementReading<Boolean> onlyPastTheParts =
                Proposition.stopsOnlyPastThePartsReading();
        /** How many parts each statement concluded here comes to written out, past the figure
         *  held at one past it. By identity, since a part held twice is one statement counted
         *  twice wherever it is held. */
        private final StatementReading<Long> parts =
                StatementReading.over((stated, again) -> partsAt(this, stated, again));
        /** The figure parts are counted up to, and held at one past. */
        private final long mostParts;
        /** Each statement handed on to a reader of positions, as it is handed on
         *  ({@link Conclusion#atOneValueEach}). By identity, as what is kept of a step is handed
         *  on again. */
        private final Map<Proposition, Proposition> handedOn = new IdentityHashMap<>();
        /** The number of each part nothing read, by the stop it is the part of ({@link AtAStep},
         *  {@link OfTwoElements}), and the first of those of the ways of a total ({@link
         *  AtEachWay}). */
        private final Map<Object, Integer> numbers = new HashMap<>();
        private int unread;

        private Shared(Optional<ModelOccurrence> where, CompositionBudget countedTo,
                       Shared beside) {
            this.where = where;
            this.mostParts = countedTo.maximum();
            this.beside = beside;
        }
    }

    /** What a step being concluded has met, at it or under it. */
    private static final class Met {
        /** The step being concluded. */
        private final Derivation step;
        /** What was asked of what is supposed. */
        private final Set<Supposition> asked = new HashSet<>();
        /** The steps this one asked for, as each was concluded. */
        private final List<Kept> under = new ArrayList<>();
        /** Whether something stopped besides coming to too many parts. */
        private boolean stopped;
        /** Whether a part nothing read was numbered, which is a number of the condition being
         *  concluded and of no other. */
        private boolean numbered;

        private Met(Derivation step) {
            this.step = step;
        }
    }

    /**
     * A stop at a step: the truth of that step, which nothing read for the reason {@code stopped}
     * has. One for each way of supposing the carried values the step can turn on
     * ({@link #carriedInto}), which are the step's own: not what concluding it asked, which is less
     * for the rows than for the lines where the two are said apart.
     */
    private record AtAStep(Derivation step, Map<ACarriedValue, Optional<Boolean>> carried,
                           Derivation.Stopped stopped) {

        /** Two steps alike in every component are still two places in the condition. */
        @Override
        public boolean equals(Object other) {
            return other instanceof AtAStep that && step == that.step
                    && carried.equals(that.carried) && stopped.equals(that.stopped);
        }

        @Override
        public int hashCode() {
            return Objects.hash(System.identityHashCode(step), carried, stopped);
        }
    }

    /**
     * The stops at each way of a total, as {@link AtAStep} has them where the ways are written out
     * as steps: a way turns on the carried values its reading does and on nothing that decides
     * which way is taken. A way has a number for each reason one of its numbers is not held,
     * counted from the first by where the way comes, so that which stop is which does not turn on
     * what else the ways come to or on when they are written out.
     */
    private record AtEachWay(Derivation.WaysWrittenWhenAsked step,
                             Map<ACarriedValue, Optional<Boolean>> carried) {

        @Override
        public boolean equals(Object other) {
            return other instanceof AtEachWay that && step == that.step
                    && carried.equals(that.carried);
        }

        @Override
        public int hashCode() {
            return Objects.hash(System.identityHashCode(step), carried);
        }
    }

    /**
     * A stop at a statement of two elements of one container: the truth of {@code statement}, met
     * by {@code met} at {@code of}.
     */
    private record OfTwoElements(Meeting met, Object of, Proposition statement) {}

    /** What met a statement of two elements of one container. */
    private enum Meeting {
        /** A reader of positions, holding one value at each. */
        AT_ONE_POSITION,
        /** The names a statement is read through, more than one of them standing for a value. */
        THROUGH_NAMES,
        /** The element a shape goes over, the statement holding another. */
        OF_ITS_OWN_ELEMENT,
        /** Some element of a container the statement quantifies already. */
        OF_SOME_ELEMENT,
        /** The element of a container picked out, the statement quantifying the container. */
        OF_ONE_ELEMENT
    }

    /**
     * What a step came to.
     *
     * @param step                  the step
     * @param asked                 how each supposition it asked was supposed then, absent where
     *                              nothing supposed it
     * @param concluded             what it came to
     * @param stoppedBesidesItsSize whether it, or a step under it, stopped for something besides
     *                              coming to too many parts
     * @param numbered              whether a part nothing read was numbered in it
     *                              ({@link Met#numbered})
     * @param under                 the steps it asked for, as each was concluded
     */
    private record Kept(Derivation step, Map<Supposition, Optional<Boolean>> asked,
                        Proposition concluded, boolean stoppedBesidesItsSize,
                        boolean numbered, List<Kept> under) {}

    private final Shared shared;
    private final Map<Supposition, Boolean> supposed;
    /** What the step being concluded has met, or null where this concludes for a reader. */
    private final Met at;
    /** What was supposed, or left unsupposed, within the step being concluded: how it is supposed
     *  is that step's and nothing the step asks. */
    private final Set<Supposition> within;

    /**
     * A concluding of a condition at {@code where}, where the reader knows it.
     *
     * <p>Each step is concluded once however many derivations hold it: a derivation is a value,
     * so what a step concludes under one supposition does not change, and a name used twice stands
     * for one step held twice. A part nothing read is then the one part wherever the step is held,
     * and is numbered where it is first met.
     */
    public Conclusion(Optional<ModelOccurrence> where) {
        this(new Shared(where, PARTS, null), Map.of(), null, Set.of());
    }

    /**
     * The same, a step that comes to one thing wherever it stands taken from {@code beside}, which
     * concluded it: what a step states is settled by the step but for the numbers of the parts
     * nothing read and for what is supposed, so every other step is concluded once whichever
     * conditions hold it.
     */
    public Conclusion(Optional<ModelOccurrence> where, Conclusion beside) {
        this(new Shared(where, PARTS, beside.shared), Map.of(), null, Set.of());
    }

    private Conclusion(Shared shared, Map<Supposition, Boolean> supposed, Met at,
                       Set<Supposition> within) {
        this.shared = shared;
        this.supposed = supposed;
        this.at = at;
        this.within = within;
    }

    /**
     * This supposing the same, concluding the lines {@code how} draws. It differs in the one place a
     * derivation says what a row is asked and what a line is drawn on apart
     * ({@link Derivation.LinesWithoutRows}), and there it concludes the second.
     *
     * <p>What {@code how} asks of rows is concluded first, so that whoever concludes the lines
     * numbers the parts nothing read in the one order, which is the order the rows meet them in.
     */
    public Conclusion drawingLines(Derivation how) {
        meaningOf(how);
        return with(LinesAreDrawn.LINES_ARE_DRAWN, Optional.of(true));
    }

    /**
     * This supposing the same, concluding the rows a statement asks: what a count of the elements
     * meeting a statement counts is the rows that statement holds at, so a count says the same
     * whether the lines drawn or the rows asked are what is read, as the relation naming it does.
     */
    Conclusion askingRows() {
        return with(LinesAreDrawn.LINES_ARE_DRAWN, Optional.empty());
    }

    /** Whether it is the lines drawn that are concluded, asked where a derivation says the two
     *  apart. */
    boolean concludingLinesApart() {
        return asked(LinesAreDrawn.LINES_ARE_DRAWN) != null;
    }

    /**
     * Whether some step {@code how} was concluded by says the lines it draws apart from the rows it
     * asks ({@link Derivation.LinesWithoutRows}): where none did, what it came to is what a reader of
     * lines is told as well.
     */
    public boolean tellsLinesFromRows(Derivation how) {
        return concluded(how).asked().containsKey(LinesAreDrawn.LINES_ARE_DRAWN);
    }

    /**
     * Whether some part this concluded is one nothing read, named by a number and by where the
     * condition stands. Where none is, what this concluded is what a concluding of the same
     * condition at any other place comes to.
     */
    public boolean namesWhereItStands() {
        return shared.unread > 0;
    }

    /** How many steps this has concluded, one kept being concluded no second time; each
     *  supposition a step was concluded under is another. */
    public long stepsConcluded() {
        return shared.kept.values().stream().mapToLong(List::size).sum();
    }

    /**
     * {@code element}, what a quantifier over {@code container} says of its element, where no call
     * said which names it was handed: every part at that element told a name a part nothing read
     * ({@link ReadThroughNames#ownedBy}).
     */
    Proposition ownedBy(DecisionSubject container, Proposition element) {
        return ReadThroughNames.ownedBy(container, _ -> true, element,
                twoElementsAsOne(Meeting.OF_ITS_OWN_ELEMENT, container));
    }

    /** What {@code step} concludes of the element of {@code container}, held to being the
     *  element of a call handed {@code given} ({@link Derivation.OfItsOwnElement}). */
    Proposition ofItsOwnElement(DecisionSubject container, ElementsNamed given, Derivation step) {
        return ReadThroughNames.ownedBy(container, given::stoodFor, of(step),
                twoElementsAsOne(Meeting.OF_ITS_OWN_ELEMENT, container));
    }

    /**
     * What {@code step} concludes, read through {@code names} ({@link Derivation.ReadThrough}):
     * each number and subject at an element of a container they hold told the name that stood
     * for it, and a part at one more than one name stood for a part nothing read.
     */
    Proposition readThrough(Derivation step, ElementsNamed names) {
        return ReadThroughNames.readThrough(of(step), names,
                twoElementsAsOne(Meeting.THROUGH_NAMES, names));
    }

    /** This concluding, with {@code what} supposed to come out as {@code holds}. */
    public Conclusion supposing(ACarriedValue what, boolean holds) {
        return with(what, Optional.of(holds));
    }

    /** This concluding, with {@code what} supposed as {@code how}, or not at all where that is
     *  absent. */
    private Conclusion with(Supposition what, Optional<Boolean> how) {
        Map<Supposition, Boolean> other = new HashMap<>(supposed);
        other.remove(Objects.requireNonNull(what, "a supposition is of something"));
        how.ifPresent(holds -> other.put(what, holds));
        Set<Supposition> own = new HashSet<>(within);
        own.add(what);
        return new Conclusion(shared, Map.copyOf(other), at, Set.copyOf(own));
    }

    /** What {@code step} concludes. */
    public Proposition of(Derivation step) {
        return concluded(step).concluded();
    }

    private Kept concluded(Derivation step) {
        Kept concluded = known(step);
        if (concluded == null) {
            concluded = concludedAfresh(step);
            shared.kept.computeIfAbsent(step, _ -> new ArrayList<>()).add(concluded);
        }
        if (at != null) {
            concluded.asked().keySet().forEach(this::asked);
            at.under.add(concluded);
            at.stopped |= concluded.stoppedBesidesItsSize();
            at.numbered |= concluded.numbered();
        }
        return concluded;
    }

    /** What {@code step} came to where it was concluded already under what this supposes of
     *  what it asks, or null where it was not. */
    private Kept known(Derivation step) {
        for (Kept each : shared.kept.getOrDefault(step, List.of())) {
            if (agrees(each.asked())) {
                return each;
            }
        }
        if (shared.beside != null) {
            for (Kept each : shared.beside.kept.getOrDefault(step, List.of())) {
                if (!each.numbered() && agrees(each.asked())) {
                    return each;
                }
            }
        }
        return null;
    }

    private Kept concludedAfresh(Derivation step) {
        Met met = new Met(step);
        Conclusion inTheStep = new Conclusion(shared, supposed, met, Set.of());
        Proposition out = step.conclusion(inTheStep);
        // Asked of what the step came to before it is given up for coming to too many parts: the
        // statement it is given up as says that and nothing of the stops inside it.
        met.stopped |= !shared.onlyPastTheParts.read(out);
        out = inTheStep.withinTheParts(out);
        return new Kept(step, supposedOf(met.asked), out, met.stopped, met.numbered,
                List.copyOf(met.under));
    }

    /** How each of {@code asked} is supposed here, absent where nothing supposes it. */
    private Map<Supposition, Optional<Boolean>> supposedOf(Set<Supposition> asked) {
        Map<Supposition, Optional<Boolean>> how = new HashMap<>();
        asked.forEach(each -> how.put(each, Optional.ofNullable(supposed.get(each))));
        return Map.copyOf(how);
    }

    /**
     * What each step {@code how} is concluded by came to, under what this supposes: the steps
     * asked for in concluding it and no other, so one of a rule that was tried and not kept is not
     * among them.
     */
    public Map<Derivation, Proposition> everyStepOf(Derivation how) {
        Map<Derivation, Proposition> out = new IdentityHashMap<>();
        everyStep(concluded(how), out, Collections.newSetFromMap(new IdentityHashMap<>()));
        return out;
    }

    /** In the order they were concluded, so that where one was concluded again it is told as it
     *  was the last time. */
    private void everyStep(Kept at, Map<Derivation, Proposition> into, Set<Kept> met) {
        if (!met.add(at)) {
            return;
        }
        for (Kept each : at.under()) {
            everyStep(each, into, met);
        }
        if (agrees(at.asked())) {
            into.put(at.step(), at.concluded());
        }
    }

    /**
     * Whether {@code step}, or a step under it, stopped for something besides coming to too many
     * parts.
     *
     * <p>A step that comes to too many parts is given up as one part nothing read, and what stopped
     * inside it is not in what it is given up as. So this is asked of the steps and not of what
     * they came to.
     */
    public boolean stoppedBesidesItsSize(Derivation step) {
        return concluded(step).stoppedBesidesItsSize();
    }

    /** That a part nothing read is numbered in the step being concluded. */
    private void numbered() {
        if (at != null) {
            at.numbered = true;
        }
    }

    /**
     * {@code out}, or the step given up where it comes to more parts than a step is concluded
     * with.
     *
     * <p>Counted as each step is concluded, so the steps it is made of are each within the figure
     * already and what is kept of it — here and by whoever asks again — is the step given up.
     */
    private Proposition withinTheParts(Proposition out) {
        return pastTheParts(out) ? pastTheParts() : out;
    }

    /** The step being concluded, given up for coming to more parts than a step is concluded
     *  with. */
    private Proposition.Unread pastTheParts() {
        return unread(new Derivation.Stopped(new WhyUnread.MorePartsThanAreConcluded(), false));
    }

    /** Whether {@code stated} comes to more parts than a step is concluded with. */
    private boolean pastTheParts(Proposition stated) {
        return partsIn(stated) > PARTS.maximum();
    }

    /**
     * What a comparison over the ways its elements are kept states: every way written out where
     * there are few, and otherwise held as what its cases are written out from
     * ({@link Proposition.OfTheWays}), with the conditions and the reading concluded now.
     *
     * <p>How many ways there are is what writing them out costs, and not how many parts they come
     * to, which the ways written out say: alike, they come to a few. So it is the work that is
     * bounded here, and what the cases come to is counted as they are written out. Past the
     * figure they are not written out, and the statement is a part nothing read.
     */
    Proposition overTheWays(Derivation.WaysWrittenWhenAsked ways) {
        KeptWays kept = ways.kept();
        long cases = waysWrittenOut(kept);
        if (cases > WAYS.maximum()) {
            return unread(new Derivation.Stopped(new WhyUnread.MoreWaysThanAreWrittenOut(),
                    ways.fixed()));
        }
        if (ways.written().isPresent()) {
            return of(ways.written().get().step());
        }
        Map<Integer, Proposition> conditions = new HashMap<>();
        ways.conditions().forEach((truth, condition) -> conditions.put(truth, of(condition)));
        Proposition reading = of(ways.reading());
        int first = numberOf(new AtEachWay(ways, supposedInto(ways.reading())),
                cases * WHY_NOT_HELD.size());
        return new Proposition.OfTheWays(new Proposition.WaysToWrite(kept, conditions, reading,
                ways.forms(), ways.sum(), ways.count(), ways.counted(), ways.fixed(), shared.where,
                first, pastTheParts()), true);
    }

    /** How many ways a statement over {@code kept} is written out over, or one past the most it
     *  is written out over where there are more. */
    private static long waysWrittenOut(KeptWays kept) {
        return kept.work(kept.undecided(), WAYS.maximum() + 1, false);
    }

    /** Whether a statement over {@code kept} is written out way by way, and not given up as a
     *  part nothing read for having more ways than are written out. */
    public static boolean everyWayIsWrittenOut(KeptWays kept) {
        return waysWrittenOut(kept) <= WAYS.maximum();
    }

    /**
     * The cases of a statement over the ways, written out from what it is held as: every way,
     * decided in turn, with the totals it makes given to the reading. Counted as each step of
     * them is, as a step of a derivation is concluded.
     *
     * <p>A part nothing read is numbered by the way it was made at ({@link AtEachWay}), so the
     * cases are the same however often and by whoever they are written out.
     *
     * <p>A step past the figure stands as a part nothing read while it is joined on, so that a
     * step above it that does not need it — one whose condition decides against it — is joined as
     * it would have been. The cases are one step, though, and a part nothing read that stands
     * for each step past the figure that is still needed would be told of once for each: the
     * step above a given-up one is small again, so the cases would hold as many of them as there
     * are such steps. So it is numbered below every part a concluding numbers, and where one is
     * still there when the cases are joined, the cases are given up as the step they are of is.
     */
    static Proposition writtenOutOver(Proposition.WaysToWrite ways) {
        Conclusion counting = new Conclusion(ways.where());
        KeptWays kept = ways.kept();
        int[] way = {0};
        int[] givenUp = {0};
        Proposition written = kept.made(new KeptWays.Making<Proposition>() {
            @Override
            public Proposition split(int truth, Proposition where, Proposition otherwise) {
                Proposition joined = Derivation.IfThenElse.joined(
                        ways.conditions().get(truth), where, otherwise);
                Proposition.Unread past = ways.pastTheParts();
                return counting.pastTheParts(joined)
                        ? new Proposition.Unread(past.where(), --givenUp[0], past.why(),
                                past.fixed(), past.holds())
                        : joined;
            }

            @Override
            public Proposition leaf(Boolean[] decided) {
                int first = ways.firstNumber() + way[0]++ * WHY_NOT_HELD.size();
                return Derivation.WithTheTotalsOfAWay.stated(
                        (why, fixed) -> partNothingRead(ways.where(),
                                first + WHY_NOT_HELD.indexOf(why), numberNotHeld(why, fixed)),
                        ways.reading(), ways.sum(), kept.thereOf(ways.forms(), decided),
                        ways.count(),
                        kept.countThere(ways.forms().size(), ways.counted(), decided),
                        ways.fixed());
            }
        }, kept.undecided());
        return (givenUp[0] < 0 && stepGivenUpStandsIn(written)) ? ways.pastTheParts() : written;
    }

    /** Whether a step of the cases given up while they were joined stands in {@code stated}. */
    private static boolean stepGivenUpStandsIn(Proposition stated) {
        return StatementReading.<Boolean>over((each, again) ->
                each instanceof Proposition.Unread(var _, int number, var _, var _, var _, var _,
                        var _) ? number < 0 : each.anyPart(again)).read(stated);
    }

    /** The step being concluded, as a part nothing read for a number of it that is not held. */
    Proposition.Unread numberNotHeldHere(UnheldNumber why, boolean fixed) {
        return unread(numberNotHeld(why, fixed));
    }

    /** Stopped for a number of a way that cannot be held. */
    private static Derivation.Stopped numberNotHeld(UnheldNumber why, boolean fixed) {
        return new Derivation.Stopped(new WhyUnread.ANumberNotHeld(why), fixed);
    }

    /**
     * A counting of parts written out, counted as a step is ({@link #partsIn}) and no further than
     * one past {@code figure} — for one that counts many statements sharing parts, each part
     * counted once and then known.
     */
    static Conclusion countingTo(CompositionBudget figure) {
        return new Conclusion(new Shared(Optional.empty(), figure, null), Map.of(), null,
                Set.of());
    }

    /** How many parts {@code stated} comes to written out, as {@link #countingTo} counts. */
    long partsWrittenOut(Proposition stated) {
        return partsIn(stated);
    }

    /**
     * How many parts {@code stated} comes to written out — each part as many times as it is held,
     * the statements a count is taken over among them — or one past the figure, where it is past
     * it.
     */
    private long partsIn(Proposition stated) {
        return shared.parts.read(stated);
    }

    /**
     * {@link #partsIn} of one statement, its parts read through {@code again}, which keeps what
     * each came to across every statement counted here.
     */
    private static long partsAt(Shared shared, Proposition stated,
                                StatementReading<Long> again) {
        // A statement held as how it is written out is one part until it is written out, and is
        // counted against the figure then, as the step that writes it out concludes it.
        if (stated instanceof Proposition.OfTheWays) {
            return 1;
        }
        // Its parts, and the statements a count or a sum in it is taken over, which a reader of the
        // number walks as much as a part.
        return Math.min(1 + stated.sumOverParts(again) + partsTakenOver(shared, stated),
                shared.mostParts + 1L);
    }

    /** The parts the statements a count or a sum in {@code stated} is taken over come to. */
    private static long partsTakenOver(Shared shared, Proposition stated) {
        return switch (stated) {
            case Proposition.Compared compared -> switch (compared.relation()) {
                case Relation.Affine affine -> {
                    long held = 0;
                    for (Quantity each : affine.form().coefs().keySet()) {
                        held += partsIn(shared, each);
                    }
                    yield held;
                }
                case Relation.Ordered _ -> 0;
            };
            case Proposition.StringInside inside ->
                    partsIn(shared, inside.inner()) + partsIn(shared, inside.outer());
            case Proposition.All _, Proposition.Any _, Proposition.OnAnApplication _,
                 Proposition.Some _, Proposition.SomeReachable _, Proposition.Always _,
                 Proposition.Truth _, Proposition.InCases _, Proposition.Present _,
                 Proposition.InTheStrings _, Proposition.SameValue _,                 Proposition.LastToHold _, Proposition.Unread _,
                 Proposition.Carried _, Proposition.SoManyHold _,
                 Proposition.WhereItAnswers _, Proposition.OfTheWays _ -> 0;
        };
    }

    /** The parts the statements {@code quantity} is a count or a sum over come to. */
    private static long partsIn(Shared shared, Quantity quantity) {
        return switch (quantity) {
            case Quantity.HowManyMeet(DecisionSubject _, Proposition each) ->
                    shared.parts.read(each);
            case Quantity.HowManyMeetAcross(DecisionSubject _, DecisionSubject _,
                                            Proposition each) -> shared.parts.read(each);
            case Quantity.HowManyDifferentMeet different ->
                    shared.parts.read(different.meeting().statement());
            case Quantity.HowManyHold(List<Proposition> each) ->
                    each.stream().mapToLong(shared.parts::read).sum();
            case Quantity.SumOver(DecisionSubject _, Quantity each) -> partsIn(shared, each);
            // Its arguments are numbers of the input and other such answers, which hold no
            // statement, so there is nothing to count however many paths lead to them.
            case Quantity.WhatAnOperationAnswers _ -> 0;
            case Quantity.APieceOf piece -> partsIn(shared, piece.string());
            case Quantity.ThePieceAt piece -> partsIn(shared, piece.string());
            case Quantity.IsAmongThePieces among ->
                    partsIn(shared, among.value()) + partsIn(shared, among.string());
            case DecisionAtom.OfTheInput _, DecisionAtom.OfAnAnswer _,
                 DecisionAtom.TakenOfAnAnswer _, DecisionAtom.ComputedOverAnAnswer _,
                 Quantity.OfABinding _, Quantity.OfACall _, Quantity.TheKeptTotal _,
                 Quantity.CodePointsOfAPiece _, Quantity.HowManyDifferent _,
                 Quantity.HowManyDifferentBelow _, Quantity.HowManyDifferentAcross _,
                 Quantity.RemainderOfADividend _, Quantity.RemainderByAnInput _,
                 Quantity.ProductOfTwo _, Quantity.HowManyCarried _ -> 0;
        };
    }

    /** What {@code how} concludes, beside {@code how}: the one way a meaning is made. */
    public MeaningsOfABody.Meaning meaningOf(Derivation how) {
        return new MeaningsOfABody.Meaning(atOneValueEach(of(how)), how);
    }

    /**
     * {@code stated}, as it is handed to whoever reads it at positions: holding one value at each
     * element's position, a part reading another a part nothing read
     * ({@link ReadThroughNames#oneValueAtEachElement}).
     */
    public Proposition atOneValueEach(Proposition stated) {
        Proposition known = shared.handedOn.get(stated);
        if (known == null) {
            known = ReadThroughNames.oneValueAtEachElement(stated,
                    twoElementsAsOne(Meeting.AT_ONE_POSITION, Meeting.AT_ONE_POSITION));
            shared.handedOn.put(stated, known);
        }
        return known;
    }

    /**
     * Some element of {@code container} meeting {@code element} — or, where {@code element}
     * quantifies {@code container} already, a part nothing read: two elements of one container
     * said of one element would be one subject ({@link Proposition.Some}). Every quantifier a
     * derivation concludes is made here, so no reading of two elements reaches a reader as one.
     */
    Proposition someElement(DecisionSubject container, Proposition element) {
        Proposition owned = ownedBy(container, element);
        return Proposition.Some.quantifiesOver(container, owned)
                ? twoElementsAsOne(Meeting.OF_SOME_ELEMENT, container).apply(owned)
                : new Proposition.Some(container, owned, true);
    }

    /**
     * Some element of {@code container} meeting {@code element}, where {@code element} picks out
     * the one element worked out — the entry a lookup found — and so where that one answers is
     * where the whole does: its divisor nought stops the run, and no other element is asked.
     * Read as some element meeting it where it holds, on the rows no element it picks out answers
     * nothing on ({@link #someElement}, of statements every row answers).
     */
    Proposition theEntryMeeting(DecisionSubject container, Proposition element) {
        Proposition answers = Proposition.whereItAnswersAtAll(element);
        return answers == null ? someElement(container, element)
                : Proposition.whereItAnswers(someElement(container, answers.denied()).denied(),
                        someElement(container, Proposition.whereItHolds(element)));
    }

    /**
     * {@code element} said of one element of {@code container} that a lookup picked out — or,
     * where {@code element} quantifies {@code container}, a part nothing read. The element picked
     * out stands at {@code container[*]} with no quantifier around it, so a quantifier over
     * {@code container} inside {@code element} takes it for its own element, and the two are one
     * subject just as two quantifiers would make them.
     */
    Proposition ofOneElement(DecisionSubject container, Proposition element) {
        return Proposition.Some.quantifiesOver(container, element)
                ? twoElementsAsOne(Meeting.OF_ONE_ELEMENT, container).apply(element) : element;
    }

    /** What a statement of two elements of one container is, where {@code met} at {@code of}: a
     *  part nothing read, the same one for the same statement. */
    private Function<Proposition, Proposition.Unread> twoElementsAsOne(Meeting met, Object of) {
        return statement -> unread(new OfTwoElements(met, of, statement),
                new Derivation.Stopped(new WhyUnread.TwoElementsOfOneContainer(), false));
    }

    /**
     * A part nothing read, for a statement about elements where what is stated of one may answer
     * nothing on some rows and nothing says which element a run reaches first
     * ({@link HowTheElementsAreAsked}): a quantifier, a count or a search is of statements every row
     * answers, so the one a step would make is not made.
     */
    Proposition whichElementARunStopsAt() {
        return unread(new Derivation.Stopped(new WhyUnread.WhichElementARunStopsAt(), false));
    }

    /** The step being concluded, as a part nothing read for the reason {@code stopped} has. */
    Proposition.Unread unread(Derivation.Stopped stopped) {
        return unread(new AtAStep(at.step, supposedInto(at.step), stopped), stopped);
    }

    /** How the carried values {@code step} can turn on are supposed here: asked, since a number
     *  given by them is of this way of supposing them. */
    private Map<ACarriedValue, Optional<Boolean>> supposedInto(Derivation step) {
        Map<ACarriedValue, Optional<Boolean>> how = new HashMap<>();
        carriedInto(step).forEach(each -> how.put(each, Optional.ofNullable(asked(each))));
        return Collections.unmodifiableMap(how);
    }

    /**
     * The carried values {@code step} can turn on: those standing in it or in a step under it, but
     * for the ones a step on the way supposes itself. Of the step alone, whatever is supposed and
     * whichever of the rows and the lines are concluded.
     *
     * <p>What a comparison counts is not among the steps under it: the relation it states names the
     * count with what is counted, so a comparison comes to nothing where that was supposed
     * otherwise ({@link Derivation.AComparisonRead}).
     */
    private Set<ACarriedValue> carriedInto(Derivation step) {
        Set<ACarriedValue> known = shared.carriedInto.get(step);
        if (known != null) {
            return known;
        }
        Set<ACarriedValue> into = new HashSet<>();
        if (step instanceof Derivation.WhatAWalkCarried(var carried)) {
            into.add(carried);
        }
        WrittenLines.premisesOf(step).forEach(each -> into.addAll(carriedInto(each)));
        if (step instanceof Derivation.LinesWithoutRows(var _, var rows)) {
            into.addAll(carriedInto(rows));
        }
        if (step instanceof Derivation.Supposing(var _, var carried, var _)) {
            into.remove(carried);
        }
        Set<ACarriedValue> out = Set.copyOf(into);
        shared.carriedInto.put(step, out);
        return out;
    }

    /** The part nothing read that {@code stop} is. */
    private Proposition.Unread unread(Object stop, Derivation.Stopped stopped) {
        return partNothingRead(shared.where, numberOf(stop, 1), stopped);
    }

    /**
     * The first of the {@code many} numbers {@code stop} is owed, the same ones however often and
     * in whatever order what stopped there is concluded: given where it is first met.
     */
    private int numberOf(Object stop, long many) {
        numbered();
        return shared.numbers.computeIfAbsent(stop, _ -> {
            int first = shared.unread;
            shared.unread += (int) many;
            return first;
        });
    }

    private static Proposition.Unread partNothingRead(Optional<ModelOccurrence> where, int number,
                                                      Derivation.Stopped stopped) {
        return new Proposition.Unread(where, number, stopped.why(), stopped.fixed(), true,
                stopped.couldBe());
    }

    /** What {@code carried} is supposed to have come out as, or itself where nothing supposes it. */
    Proposition carried(ACarriedValue carried) {
        Boolean holds = asked(carried);
        return holds != null ? new Proposition.Always(holds) : new Proposition.Carried(carried, true);
    }

    /** How {@code what} is supposed here, or null where nothing supposes it, for the step being
     *  concluded: the one place a step is told anything it does not hold itself. */
    private Boolean asked(Supposition what) {
        if (at != null && !within.contains(what)) {
            at.asked.add(what);
        }
        return supposed.get(what);
    }

    /** Whether each supposition {@code asked} says how it was supposed is supposed so here. */
    private boolean agrees(Map<Supposition, Optional<Boolean>> asked) {
        for (Map.Entry<Supposition, Optional<Boolean>> each : asked.entrySet()) {
            if (!each.getValue().equals(Optional.ofNullable(supposed.get(each.getKey())))) {
                return false;
            }
        }
        return true;
    }
}
