package souther.compiler.meaning;

import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermPath;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * The positions of the input a proposition reads, where it reads nothing else.
 *
 * <p>What a fork turns on, where the fork's own tree could not name it: a condition that is the
 * answer of an operation over a container — {@code List.all(...)} — is no position, and what the
 * operation states of it is. Every position it names is one the fork may tell values apart at, and
 * none other is.
 *
 * <p>Empty where any part reads something no position is — an answer, a value the body bound, what
 * a walk carried, a part nothing read — since the fork may then turn on any position at all.
 *
 * <p>Or the positions it names beside what a dependency answered ({@link #besideAnAnswer}): an
 * answer is a value nothing relates to the input, so a statement about it narrows which answer a
 * row stands the dependency in with and leaves the input's values as they were, but at the
 * positions it names beside the answer.
 */
public final class PositionsAStatementReads {

    /** Where the positions go, and whether an answer is read as naming nothing of the input. */
    private final Set<TermPath> out = new LinkedHashSet<>();
    private final boolean answersNameNothing;
    /** Which places a number is read as naming. */
    private final Function<NumericTerm, List<TermPath>> ofANumber;
    /** Whether a value a binding holds is read as itself rather than as nothing a place is. */
    private final boolean valuesBound;
    private final Set<Quantity.OfABinding> bound = new LinkedHashSet<>();
    /** How many applications of a closure the part read is inside. */
    private int insideAnApplication;

    /** Whether a value a binding holds is read as the places what it is handed is of. */
    private final boolean handedOff;

    private PositionsAStatementReads(boolean answersNameNothing,
                                     Function<NumericTerm, List<TermPath>> ofANumber) {
        this(answersNameNothing, ofANumber, false);
    }

    private PositionsAStatementReads(boolean answersNameNothing,
                                     Function<NumericTerm, List<TermPath>> ofANumber,
                                     boolean valuesBound) {
        this(answersNameNothing, ofANumber, valuesBound, false);
    }

    private PositionsAStatementReads(boolean answersNameNothing,
                                     Function<NumericTerm, List<TermPath>> ofANumber,
                                     boolean valuesBound, boolean handedOff) {
        this.answersNameNothing = answersNameNothing;
        this.ofANumber = ofANumber;
        this.valuesBound = valuesBound;
        this.handedOff = handedOff;
    }

    /**
     * What a statement reads: a place of the input, or a value a binding holds.
     *
     * <p>Which a statement names and nothing more. Two of these that are not equal are not shown
     * to be two values: a value a binding holds may be a number some place holds, and the same
     * binding may hold one value on one application and another on the next. Whether two of them
     * are one value, or two, is asked of what they denote, and not of these.
     */
    public sealed interface ReadSubject {

        /** A place of the input. */
        record At(TermPath path) implements ReadSubject {}

        /** A value a binding holds where the statement is read, outside every application of a
         *  closure the statement is about. */
        record Bound(Quantity.OfABinding value) implements ReadSubject {}

        /** Each of {@code paths} as a place read. */
        static Set<ReadSubject> places(Set<TermPath> paths) {
            Set<ReadSubject> out = new LinkedHashSet<>();
            paths.forEach(path -> out.add(new At(path)));
            return Collections.unmodifiableSet(out);
        }

        /**
         * Whether something asked of what {@code one} reads can say something of what
         * {@code other} reads — the one answer to whether two of them are apart.
         *
         * <p>Where either is not known (null) it may read anything. A value a binding holds is
         * about every place: what it is held to — the list it is an element of, the places it was
         * worked out of — is nothing a statement need say. Two places bear on each other where
         * one stands at, under or around the other, narrowings to cases aside
         * ({@link TermPath#bearsOn}).
         */
        static boolean bearOnEachOther(Set<ReadSubject> one, Set<ReadSubject> other) {
            if (one == null || other == null) {
                return true;
            }
            if (one.stream().anyMatch(Bound.class::isInstance)
                    || other.stream().anyMatch(Bound.class::isInstance)) {
                return true;
            }
            for (ReadSubject here : one) {
                for (ReadSubject there : other) {
                    if (here instanceof At(TermPath at) && there instanceof At(TermPath to)
                            && at.bearsOn(to)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /**
     * Every place {@code stated} is read off ({@link #everyPlaceOf}) and every value a binding
     * holds that it reads outside every application of a closure it states something of — or
     * empty where it reads anything else, a value bound inside one of those included: a name a
     * closure binds holds what each application hands it, and is one value only on one
     * application.
     */
    public static Optional<Set<ReadSubject>> everyPlaceAndValueOf(Proposition stated) {
        PositionsAStatementReads reading = new PositionsAStatementReads(false,
                NumericTerm::placesReadOff, true);
        return reading.reads(stated) ? Optional.of(reading.placesAndValues()) : Optional.empty();
    }

    private Set<ReadSubject> placesAndValues() {
        Set<ReadSubject> all = new LinkedHashSet<>(ReadSubject.places(out));
        bound.forEach(value -> all.add(new ReadSubject.Bound(value)));
        return Collections.unmodifiableSet(all);
    }

    /**
     * Every place each number {@code quantity} is read off ({@link NumericTerm#placesReadOff}) —
     * both factors of a product, and not only the one it is filed under — and each value a binding
     * holds that it reads, the places first; or empty where it reads anything else: an answer,
     * what a walk carried, a piece of a string.
     */
    public static Optional<Set<ReadSubject>> ofANumber(Quantity quantity) {
        PositionsAStatementReads reading = new PositionsAStatementReads(false,
                NumericTerm::placesReadOff, true);
        return reading.reads(quantity) ? Optional.of(reading.placesAndValues()) : Optional.empty();
    }

    /** The positions {@code stated} reads, in the order it names them, or empty where it reads
     *  something else as well. */
    public static Optional<List<TermPath>> of(Proposition stated) {
        PositionsAStatementReads reading = new PositionsAStatementReads(false,
                PositionsAStatementReads::filedUnder);
        return reading.reads(stated) ? Optional.of(List.copyOf(reading.out)) : Optional.empty();
    }

    /**
     * Every place {@code stated} is read off, in the order it names them — each place a number is
     * read off ({@link NumericTerm#placesReadOff}) and not only the one it is filed under — or
     * empty where it reads something that is no place. Whatever the statement says of an element
     * stands at some of these places, and a form of statement this does not know is empty rather
     * than silent, so that no question asked of the places leaves one unasked.
     */
    public static Optional<List<TermPath>> everyPlaceOf(Proposition stated) {
        return everyPlaceOf(stated, NumericTerm::placesReadOff);
    }

    /** The same, with each number read as naming what {@code ofANumber} says. */
    public static Optional<List<TermPath>> everyPlaceOf(Proposition stated,
            Function<NumericTerm, List<TermPath>> ofANumber) {
        PositionsAStatementReads reading = new PositionsAStatementReads(false, ofANumber);
        return reading.reads(stated) ? Optional.of(List.copyOf(reading.out)) : Optional.empty();
    }

    /**
     * Every place {@code stated} turns on: those it is read off ({@link #everyPlaceOf}), and for a
     * value a binding holds the places what the binding was handed is of — the two ends of the
     * whole numbers a walk is handed, the container a walk walks and how many it holds, or the
     * container an index picks in. Empty where it reads anything else, a value bound that was
     * handed nothing included: that value may turn on any place.
     */
    public static Optional<List<TermPath>> everyPlaceItTurnsOn(Proposition stated) {
        PositionsAStatementReads reading =
                new PositionsAStatementReads(false, NumericTerm::placesReadOff, false,
                        true);
        return reading.reads(stated) ? Optional.of(List.copyOf(reading.out)) : Optional.empty();
    }

    /** The places a value handed to a step is of, or false where it is handed nothing that says. */
    private boolean readsWhatIsHanded(Quantity.OfABinding value) {
        if (value.handed().isEmpty()) {
            return false;
        }
        return switch (value.handed().get()) {
            case Quantity.AWholeNumberInTurn(var from, var to) -> {
                from.coefs().keySet().forEach(term -> out.addAll(term.placesReadOff()));
                to.coefs().keySet().forEach(term -> out.addAll(term.placesReadOff()));
                yield true;
            }
            case Quantity.PositionInTheWalk(TermPath container, var howMany) -> {
                out.add(container);
                out.addAll(howMany.placesReadOff());
                yield true;
            }
            case Quantity.PickedAtAnIndex(TermPath container, long _, TermPath element,
                                          var howMany) -> {
                out.add(container);
                out.add(element);
                out.addAll(howMany.placesReadOff());
                yield true;
            }
            case Quantity.KeptSoFar _ -> false;
        };
    }

    /**
     * The positions of the input {@code stated} names beside what a dependency answered, in the
     * order it names them — or empty where it reads something that is neither, or is about no
     * answer at all.
     */
    public static Optional<List<TermPath>> besideAnAnswer(Proposition stated) {
        if (!Proposition.aboutAnAnswer(stated)) {
            return Optional.empty();
        }
        PositionsAStatementReads reading = new PositionsAStatementReads(true,
                PositionsAStatementReads::filedUnder);
        return reading.reads(stated) ? Optional.of(List.copyOf(reading.out)) : Optional.empty();
    }

    /**
     * Each statement is read once, however many statements hold it, outside the applications of a
     * closure and again inside them: what a statement comes to there is not what it comes to here
     * ({@link #insideAnApplication}).
     */
    private final StatementReading.InContext<Boolean, Boolean> statements =
            StatementReading.InContext.over(this::readsAt);

    private boolean reads(Proposition stated) {
        return statements.read(stated, insideAnApplication > 0);
    }

    private boolean readsAt(Proposition stated, boolean inAnApplication,
                            StatementReading.InContext<Boolean, Boolean> again) {
        return switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _ ->
                    stated.everyPart(again.in(inAnApplication));
            default -> readsAlone(stated, again);
        };
    }

    /** Whether a statement that is not read as its parts are names nothing but what is read. */
    private boolean readsAlone(Proposition stated,
                               StatementReading.InContext<Boolean, Boolean> again) {
        return switch (stated) {
            case Proposition.Always _ -> true;
            case Proposition.Carried _, Proposition.Unread _, Proposition.SomeReachable _ -> false;
            case Proposition.Compared compared -> switch (compared.relation()) {
                case Relation.Affine affine -> affine.form().coefs().keySet().stream()
                        .allMatch(this::reads);
                case Relation.Ordered ordered -> reads(ordered.term());
            };
            case Proposition.Truth truth -> reads(truth.of());
            case Proposition.InCases cases -> reads(cases.of());
            case Proposition.Present present -> reads(present.of());
            case Proposition.InTheStrings(
                    Proposition.InTheStrings.Strings.AtAPosition(TermPath at,
                            ValueIdentity identity), var _, var _,
                    var _) -> reads(new DecisionSubject.AnInput(at, identity));
            // A piece is whatever the statement it is read inside says it is, and the string that
            // statement is about is no part of this statement to collect.
            case Proposition.InTheStrings _ -> false;
            // Against a value written, what is read is the one subject alone.
            case Proposition.SameValue same -> reads(same.one())
                    && (same.otherSubject() == null || reads(same.otherSubject()));
            case Proposition.StringInside inside -> reads(inside.inner()) && reads(inside.outer());
            case Proposition.LastToHold last -> reads(last.container()) && reads(last.position());
            case Proposition.OnAnApplication _ -> {
                insideAnApplication++;
                boolean read = stated.everyPart(again.in(true));
                insideAnApplication--;
                yield read;
            }
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _ ->
                    throw new IllegalArgumentException("a join is read as its parts are");
            case Proposition.Some some -> reads(some.container()) && reads(some.ofTheElement());
        };
    }

    private boolean reads(Quantity quantity) {
        return switch (quantity) {
            case DecisionAtom.OfTheInput(var term, var _) -> reads(term);
            case DecisionAtom.OfAnAnswer _, DecisionAtom.TakenOfAnAnswer _,
                 DecisionAtom.ComputedOverAnAnswer _ -> answersNameNothing;
            case Quantity.OfABinding value -> handedOff ? readsWhatIsHanded(value)
                    : valuesBound && insideAnApplication == 0 && kept(value);
            case Quantity.HowManyCarried _, Quantity.TheKeptTotal _ -> false;
            // What a call answers on a run is no place of the row and no value a name keeps.
            case Quantity.OfACall _ -> false;
            // Made of numbers of the input and nothing else, so it is read as each of them is, and
            // they are asked of the answer, which holds them once however many paths lead to them.
            case Quantity.WhatAnOperationAnswers answers ->
                    answers.positionsItIsMadeOf().stream().allMatch(this::reads);
            // A piece of a string is whatever the statement it is read inside says it is, and the
            // string that statement is about is no part of this quantity to collect.
            case Quantity.CodePointsOfAPiece _ -> false;
            case Quantity.APieceOf piece -> reads(piece.string());
            case Quantity.ThePieceAt piece -> reads(piece.string());
            case Quantity.IsAmongThePieces among -> reads(among.value()) && reads(among.string());
            case Quantity.HowMany count -> count.of().subjects().stream().allMatch(this::reads)
                    && count.differentAt().stream().allMatch(this::reads)
                    && reads(count.meeting());
            case Quantity.HowManyHold(List<Proposition> each) -> each.stream()
                    .allMatch(this::reads);
            case Quantity.HowManyDifferentBelow below -> {
                out.add(below.root());
                out.add(below.keyOfTheRoot());
                out.add(below.map());
                out.add(below.map().key());
                out.add(below.valueOfAnEntry());
                yield true;
            }
            case Quantity.SumOver(DecisionSubject summed, Quantity each) ->
                    reads(summed) && reads(each);
            case Quantity.RemainderOfADividend(var _, var dividend, var _) ->
                    dividend.coefs().keySet().stream().allMatch(this::reads);
            case Quantity.RemainderByAnInput remainder -> remainder.operands().stream()
                    .allMatch(this::reads);
            case Quantity.ProductOfTwo product -> product.factors().stream()
                    .allMatch(this::reads);
        };
    }

    /** {@code value} kept among what the statement reads, which is then read. */
    private boolean kept(Quantity.OfABinding value) {
        bound.add(value);
        return true;
    }

    /** The one place {@code term} is filed under. */
    private static List<TermPath> filedUnder(NumericTerm term) {
        return List.of(term.subjectPath());
    }

    private boolean reads(NumericTerm term) {
        out.addAll(ofANumber.apply(term));
        return true;
    }
    private boolean reads(DecisionSubject subject) {
        return switch (subject) {
            case DecisionSubject.AnInput(TermPath at, var _) -> {
                out.add(at);
                yield true;
            }
            case DecisionSubject.AnAnswer _ -> answersNameNothing;
        };
    }

    /** Where a value counted once each stands: the place, or every place its case is told and
     *  read at. */
    private boolean reads(Quantity.TheValue value) {
        return switch (value) {
            case Quantity.TheValue.AtAPlace(DecisionSubject at) -> reads(at);
            case Quantity.TheValue.ChosenByCase chosen -> {
                out.addAll(chosen.places());
                yield true;
            }
        };
    }
}
