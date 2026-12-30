package souther.compiler.meaning;

import souther.compiler.check.DefaultBoundOperationFacts;
import souther.compiler.collect.EachPairOnce;
import souther.compiler.identity.DecidedByTheRest;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.PlacesMoved;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.Text;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.observe.Figure;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.semantics.StringContainment;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.semantics.TakenAs;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.ValueName;
import souther.compiler.values.Operand;
import souther.compiler.values.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a condition states, about the subjects it is finally about.
 *
 * <p>Told apart by what it states and by nothing else: {@code p && q} and {@code q && p} are one
 * proposition, so are {@code p || p} and {@code p}, and so are every spelling of one comparison. A
 * conjunction or a disjunction is made through {@link #all} and {@link #any}, which put their parts in
 * one order and keep each once. Which construct each part was read from, and in what order a run
 * meets them, are not here: the first is {@link WhatAConditionSays}'s and the second the run's.
 *
 * <p>Denial is pushed down to the parts ({@link #denied}), so there is no arm for it: what a part
 * holds or fails is the {@code holds} it carries, and a quantifier denied is the other quantifier.
 */
public sealed interface Proposition {

    /** What holds exactly where this does not. */
    Proposition denied();

    /**
     * A spelling that tells two propositions apart exactly where they are two, and orders parts.
     *
     * <p>Spelled once, when the proposition is made: it is what parts are kept once and put in order
     * by, and asked of every part each time parts are joined, so a spelling built on asking would be
     * built again for every join a part goes into.
     *
     * <p>And what each of them hashes as. It is one of the values compared, so two equal
     * propositions spell it alike, and a spelling keeps its hash; worked out from the parts instead,
     * a hash walks the whole proposition each time one is used as a key.
     *
     * <p>Held as the pieces it is put together from and not written out ({@link Spelling}): a
     * proposition's spelling holds its parts', and written out at every level, a conjunction nested
     * as deep as a model's rules nest holds the text of everything below it once for each level.
     */
    Spelling spelling();

    /**
     * The spelling written out, for a reader of the text — a message, or a test asking what a
     * statement says. It writes the text of every part below this one, so nothing that tells
     * propositions apart, files them or orders them asks for it: {@link #spelling} is that.
     */
    default String spelledOut() {
        return spelling().toString();
    }

    /** {@code opening} and the spellings of {@code parts} in a list, each part's held as it is. */
    private static Spelling spellingOf(Spelling opening, List<Proposition> parts) {
        List<Spelling> pieces = new ArrayList<>(2 * parts.size() + 1);
        pieces.add(opening);
        for (int at = 0; at < parts.size(); at++) {
            if (at > 0) {
                pieces.add(Spelling.SEPARATOR);
            }
            pieces.add(parts.get(at).spelling());
        }
        pieces.add(Spelling.CLOSE);
        return Spelling.joined(pieces);
    }

    /**
     * The spelling of {@link #denied}, for a reader that wants no more of it than that.
     *
     * <p>A denial is made whole to be asked its spelling, and a part's spelling is asked for every
     * statement a reading projects; a proposition that spells its own denial from its spelling says
     * so here and makes none.
     */
    default Spelling deniedSpelling() {
        return denied().spelling();
    }

    /**
     * The denial of the proposition holding this, once a reader has made it, kept for as long as
     * that proposition is held.
     *
     * <p>A condition is stated where it holds and denied where it does not, so one statement is
     * denied again wherever it is read, and a denial made afresh writes out every part again — the
     * parts of a conjunction joined and ordered by their spellings, a comparison spelled from its
     * form atom by atom. Kept here it is made once. A map from each statement to its denial would
     * either let the denial go while the statement is still held or hold the two of them for ever,
     * since a denial's denial may be the statement; held by the statement, the two are let go
     * together once nothing else holds either.
     *
     * <p>What is kept is the statement's: while it is held, its denial is the one made first. Not
     * the other way round. The denial's own cell keeps the denial's denial, which is equal to the
     * statement and is the statement itself only where the statement is the equal one kept
     * ({@link SharedPropositions#shared}) — a statement made directly has its denial's denial made
     * as the one kept instead, and a denial held without its statement denies to that one.
     *
     * <p>Nothing a proposition is. What is kept is equal to what any other making would make, so
     * every cell is equal to every other and hashes alike: a proposition compares and hashes as it
     * would without one, whether its {@code equals} is written out or the record's own. Each kind
     * holding one says so at the component ({@link DecidedByTheRest}), so a walk of what an answer
     * is made of does not go into it.
     *
     * <p>Made outside the lock, since making it asks for the denial of every part. Two readers
     * asking at once may both make one, and both are handed the one kept first.
     */
    final class Denial {

        private volatile Proposition kept;

        Denial() {
        }

        /**
         * The denial kept, or the one {@code denying} makes of {@code stated}, kept from now on.
         *
         * <p>Handed the proposition rather than asked to close over it, so what makes the denial
         * holds nothing and is made once for the program, and a denial already kept is handed
         * back without anything being made to ask for it.
         */
        <P extends Proposition> Proposition of(P stated, Function<P, Proposition> denying) {
            Proposition held = kept;
            if (held != null) {
                return held;
            }
            Proposition made = denying.apply(stated);
            synchronized (this) {
                if (kept == null) {
                    kept = made;
                }
                return kept;
            }
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Denial;
        }

        @Override
        public int hashCode() {
            return 0;
        }

        /** Not the denial: its own cell may hold the proposition this is the cell of. */
        @Override
        public String toString() {
            return "Denial";
        }
    }

    /**
     * Whether {@code again} says yes of some part, going down each part once ({@link
     * StatementReading}).
     *
     * <p>The ways down the parts, for every reader outside this file: one handed a
     * {@link StatementReading} is one that asks each statement once, however many statements hold
     * it. {@link #partsHeld} is the owner's own.
     */
    default boolean anyPart(EachOnce<Boolean> again) {
        for (Proposition part : partsHeld()) {
            if (again.read(part)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code again} says yes of every part, going down each part once. */
    default boolean everyPart(EachOnce<Boolean> again) {
        for (Proposition part : partsHeld()) {
            if (!again.read(part)) {
                return false;
            }
        }
        return true;
    }

    /** {@code again} asked of each part, each once, in the order the parts are kept. */
    default void eachPart(EachOnce<?> again) {
        for (Proposition part : partsHeld()) {
            again.read(part);
        }
    }

    /** What {@code again} comes to of the parts, each part counted as often as it is held. */
    default long sumOverParts(EachOnce<Long> again) {
        long sum = 0;
        for (Proposition part : partsHeld()) {
            sum += again.read(part);
        }
        return sum;
    }

    /**
     * What {@code again} comes to of each part, in the order the parts are kept, each read when it
     * is asked for and not before: a reader whose answer is settled by the first part that fails
     * stops there and does not read the rest.
     */
    default <R> Iterable<R> overParts(EachOnce<R> again) {
        return () -> new ReadPartByPart<>(partsHeld().iterator(), again);
    }

    /**
     * The parts of a statement, each read as it is asked for.
     *
     * <p>Written out and not a stream of the parts: a reading asks for a part from inside the
     * reading of the statement holding it, so whatever stands between the two stands on the stack
     * once for every statement inside another.
     */
    record ReadPartByPart<R>(Iterator<Proposition> parts, EachOnce<R> again)
            implements Iterator<R> {

        @Override
        public boolean hasNext() {
            return parts.hasNext();
        }

        @Override
        public R next() {
            return again.read(parts.next());
        }
    }

    /**
     * What {@code again} comes to of the parts, put together one after another in the order they
     * are kept from {@code none}: for a reading whose answer for a statement is made of its parts'.
     */
    default <R> R foldParts(R none, BinaryOperator<R> together, EachOnce<R> again) {
        R out = none;
        for (Proposition part : partsHeld()) {
            out = together.apply(out, again.read(part));
        }
        return out;
    }

    /**
     * The statements this one holds as parts of what it states, in the order it keeps them.
     *
     * <p>The one place that says which they are. A reader asking something of every part — whether
     * one was not read, how many parts there are written out, whether one is about an answer —
     * asks this for them, so a statement a kind comes to hold is one every such reader meets. Each
     * reading the parts off the components for itself, a part added to a kind was met by none of
     * them. What a count is taken over is a statement inside a number and not a part here.
     *
     * <p>For this file, which goes down them through {@link StatementReading}, and for a test. A
     * reader elsewhere goes down the parts through {@link #anyPart}, {@link #everyPart},
     * {@link #eachPart} or {@link #sumOverParts}: asked for here, the parts are a list a reader
     * recurses into for every way down to each of them.
     */
    default List<Proposition> partsHeld() {
        return switch (this) {
            case All all -> all.parts();
            case Any any -> any.parts();
            case OnAnApplication applications -> applications.each();
            case SoManyHold counted -> counted.statements();
            case OfTheWays ways -> List.of(ways.written());
            case Some some -> List.of(some.ofTheElement());
            case WhereItAnswers where -> List.of(where.answers(), where.states());
            case SomeReachable reached -> reached.noneBelow()
                    .map(none -> List.of(reached.atANode(), none))
                    .orElseGet(() -> List.of(reached.atANode()));
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Unread _, Carried _ -> List.of();
        };
    }

    /**
     * Whether {@code one} and {@code other} are one statement: the same kind saying the same beside
     * its parts, of parts that are one statement in turn.
     *
     * <p>What every kind holding parts is equal by. A part held in several places is compared once
     * with what stands in its place in the other ({@link EachPairOnce}), so two statements made
     * apart are compared in what they hold and not in the ways down to it. The hash of what each
     * spells is asked first: two that differ almost always differ there. What they spell is not
     * read, since it is spelled from what is compared here.
     */
    private static boolean alike(Proposition one, Proposition other) {
        return EachPairOnce.alike(one, other, Proposition::comparedInside, (mine, theirs) ->
                switch (mine) {
                    case All _ -> theirs instanceof All && hashAlike(mine, theirs);
                    case Any _ -> theirs instanceof Any && hashAlike(mine, theirs);
                    case OnAnApplication _ -> theirs instanceof OnAnApplication
                            && hashAlike(mine, theirs);
                    case WhereItAnswers _ -> theirs instanceof WhereItAnswers
                            && hashAlike(mine, theirs);
                    case SoManyHold each -> theirs instanceof SoManyHold that
                            && hashAlike(mine, theirs) && each.weights.equals(that.weights)
                            && each.admitted.equals(that.admitted);
                    case Some each -> theirs instanceof Some that && hashAlike(mine, theirs)
                            && each.holds == that.holds && each.container.equals(that.container);
                    case SomeReachable each -> theirs instanceof SomeReachable that
                            && hashAlike(mine, theirs) && each.holds == that.holds
                            && each.at.equals(that.at) && each.writtenAt.equals(that.writtenAt)
                            && each.through.equals(that.through);
                    case OfTheWays _, Always _, Compared _, Truth _, InCases _, Present _,
                         InTheStrings _, SameValue _, StringInside _, LastToHold _, Unread _,
                         Carried _ -> mine.equals(theirs);
                });
    }

    private static boolean hashAlike(Proposition one, Proposition other) {
        return one.hashCode() == other.hashCode();
    }

    /** What {@link #alike} goes on to compare inside this. A statement over the ways is what it is
     *  written out from, and the cases that comes to are not written out to compare it. */
    private List<List<Proposition>> comparedInside() {
        return this instanceof OfTheWays ? List.of() : List.of(partsHeld());
    }

    /** The denial of each of {@code parts}, in their order. Gone through one after another here,
     *  as {@link ReadPartByPart} does and for the reason it does. */
    private static List<Proposition> eachDenied(List<Proposition> parts) {
        List<Proposition> out = new ArrayList<>(parts.size());
        for (Proposition part : parts) {
            out.add(part.denied());
        }
        return out;
    }

    /**
     * This statement with each part it holds put as what {@code again} comes to of it, and this
     * one itself where that is the part itself of every one ({@link OfOtherParts}): for a reading
     * that comes to a statement whatever it is asked of.
     */
    default Proposition withEachPart(EachOnce<Proposition> again) {
        OfOtherParts made = new OfOtherParts(this);
        for (Proposition part : made.held) {
            made.put(again.read(part));
        }
        return made.statement();
    }

    /**
     * The same, for a reading that may come to no statement and has nothing to say of why: nothing
     * where it comes to nothing of some part, the first of which is the last one read.
     */
    default Optional<Proposition> whereEachPartIs(EachOnce<Optional<Proposition>> again) {
        OfOtherParts made = new OfOtherParts(this);
        for (Proposition part : made.held) {
            Optional<Proposition> now = again.read(part);
            if (now.isEmpty()) {
                return now;
            }
            made.put(now.get());
        }
        return Optional.of(made.statement());
    }

    /**
     * What a statement is once its parts are others. Handed what each part is now, in the order
     * the statement keeps them, it is the statement its kind makes of those — and the statement it
     * was, where each is the part it was handed for.
     *
     * <p>What a statement says once its parts say something else is the kind's to say and turns on
     * nothing else, so a reader that changes statements says what becomes of the ones it changes
     * and asks this of the rest. How the parts are read is not here, and neither is what a reading
     * that comes to no statement comes to instead: a reading goes down the parts itself
     * ({@link #overParts}), and one that stops at a part answers why in its own words.
     *
     * <p>A statement none of whose parts changed is not put together again, and nothing is
     * gathered for it: joining parts orders them, which is no small thing to do for each statement
     * read, and most statements are read to no change.
     */
    final class OfOtherParts {

        private final Proposition was;
        private final List<Proposition> held;
        /** What the parts so far are now, or null while each is the part it was. */
        private List<Proposition> now;
        private int handed;

        OfOtherParts(Proposition was) {
            this.was = was;
            this.held = was.partsHeld();
        }

        /** The next part is {@code part} now. */
        void put(Proposition part) {
            if (now == null && part != held.get(handed)) {
                now = new ArrayList<>(held.size());
                now.addAll(held.subList(0, handed));
            }
            if (now != null) {
                now.add(part);
            }
            handed++;
        }

        /** The statement holding what was put, once every part was. */
        Proposition statement() {
            if (handed != held.size()) {
                throw new IllegalStateException(handed + " of the " + held.size() + " parts of "
                        + was + " were put");
            }
            return now == null ? was : was.holding(now);
        }
    }

    /** This statement holding {@code parts} in place of {@link #partsHeld}, one for each of them
     *  in that order ({@link OfOtherParts}). */
    private Proposition holding(List<Proposition> parts) {
        return switch (this) {
            case All _ -> all(parts);
            case Any _ -> any(parts);
            case OnAnApplication _ -> onAnApplication(parts);
            case SoManyHold counted ->
                    SoManyHold.counting(parts, counted.weights(), counted.admitted());
            // The ways are only another writing of the one statement they come to.
            case OfTheWays _ -> parts.getFirst();
            case Some some -> new Some(some.container(), parts.getFirst(), some.holds());
            case WhereItAnswers _ -> whereItAnswers(parts.getFirst(), parts.getLast());
            case SomeReachable reached -> new SomeReachable(reached.at(), reached.writtenAt(),
                    reached.through(), parts.getFirst(),
                    reached.noneBelow().map(_ -> parts.getLast()), reached.holds());
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Unread _, Carried _ ->
                    throw new IllegalStateException("holds no part to put another for: " + this);
        };
    }

    /**
     * This statement with each place held to a string or a number the source wrote put as the
     * comparison of the place with it ({@link SameValue#asAComparison}), or this statement where
     * none is.
     *
     * <p>A part nothing read the meaning of, where its operation's owner says what it would be
     * said as ({@link Unread#couldBe}), is that statement: the one a guard takes of the same call,
     * so a comparison over the count of what such a call chooses states what the call states.
     *
     * <p>The one place that says how a statement about a written value is read as a relation on
     * the order its place stands on, which is what draws a line there. Every reader of lines asks
     * this of the statement as a whole, so a written value is a comparison to all of them and
     * wherever it stands in the statement. The value it is held to stays a value for a reader that
     * asks which one: this is a second reading of the statement and does not replace it.
     *
     * <p>Asked of a statement whose counts were written out ({@link CountsWrittenOut}), and after
     * that was done. A count of statements is left as it stands, and so is a statement over the
     * ways of one and a search of a tree: what the first two come to is the statements their
     * choices are written out as, which this is then asked of, and one that is not written out is
     * past a figure, which no line is read of.
     */
    default Proposition withTheValuesItHoldsCompared() {
        return StatementReading.<Proposition>over((each, again) ->
                each.comparedAt(again)).read(this);
    }

    private Proposition comparedAt(StatementReading<Proposition> again) {
        return switch (this) {
            case SameValue same -> same.asAComparison() instanceof Compared compared
                    ? compared : this;
            case Unread unread -> unread.couldBe().isPresent()
                    ? unread.couldBe().get().on(unread.holds()) : this;
            case All _, Any _, OnAnApplication _, WhereItAnswers _, Some _ -> withEachPart(again);
            default -> this;
        };
    }

    /**
     * Whether this can come out one way for one element of the container at {@code container} and
     * the other way for another: whether it names a subject an element is, or holds something
     * nothing here sees into.
     *
     * <p>What cannot is the same for every element, so some element meeting it is it and the
     * container holding something — and a quantifier left holding it would turn on the container
     * without any part of it saying so.
     */
    default boolean mayTurnOnAnElementOf(DecisionSubject container) {
        return StatementReading.<Boolean>over((stated, again) ->
                stated.mayTurnOnAnElementOfAt(container, again)).read(this);
    }

    /** {@link #mayTurnOnAnElementOf}, of this statement alone, its parts read through
     *  {@code again}. */
    private boolean mayTurnOnAnElementOfAt(DecisionSubject container,
                                           StatementReading<Boolean> again) {
        return switch (this) {
            case All _, Any _, OnAnApplication _, SoManyHold _, WhereItAnswers _, OfTheWays _ ->
                    anyPart(again);
            case Some some -> isAnElementOf(some.container(), container) || anyPart(again);
            // What it is written over is not what it is about, so it is taken to turn on an element
            // wherever it might, as a part nothing sees into is.
            case SomeReachable reached ->
                    isAnElementOf(new DecisionSubject.AnInput(reached.at()), container)
                            || anyPart(again);
            default -> mayTurnOnAnElementOfAlone(container);
        };
    }

    /** {@link #mayTurnOnAnElementOf}, of a statement that holds none. */
    private boolean mayTurnOnAnElementOfAlone(DecisionSubject container) {
        return switch (this) {
            case Always _, Carried _ -> false;
            case Unread unread -> !unread.fixed();
            case Compared compared -> switch (compared.relation()) {
                case Relation.Affine affine -> affine.form().coefs().keySet().stream()
                        .anyMatch(quantity -> mayBeAnElementOf(quantity, container));
                case Relation.Ordered ordered -> mayBeAnElementOf(ordered.term(), container);
            };
            case Truth truth -> mayBeAnElementOf(truth.of(), container);
            case InCases cases -> mayBeAnElementOf(cases.of(), container);
            case Present present -> mayBeAnElementOf(present.of(), container);
            case InTheStrings(InTheStrings.Strings.AtAPosition(var at, var identity), var _,
                    var _, var _) -> isAnElementOf(new DecisionSubject.AnInput(at, identity),
                    container);
            // A piece is whatever the statement it is read inside says it is, which is about the
            // string and no container's element.
            case InTheStrings _ -> false;
            case SameValue same -> mayBeAnElementOf(same.one(), container)
                    || (same.otherSubject() != null
                            && mayBeAnElementOf(same.otherSubject(), container));
            case StringInside inside -> mayBeAnElementOf(inside.inner(), container)
                    || mayBeAnElementOf(inside.outer(), container);
            case LastToHold last -> isAnElementOf(last.position(), container);
            case All _, Any _, OnAnApplication _, SoManyHold _, WhereItAnswers _, OfTheWays _,
                 Some _, SomeReachable _ ->
                    throw new IllegalStateException("a join is asked of its parts");
        };
    }

    /** Whether {@code quantity} may be read off an element of {@code container}. A value a body
     *  bound or a dependency answered is computed from something nothing here names, so it may.
     *  A number of the input is asked of every place it is read off
     *  ({@link NumericTerm#placesReadOff}): a product is filed under one of its factors, and the
     *  other may be the element's. */
    private static boolean mayBeAnElementOf(Quantity quantity, DecisionSubject container) {
        return switch (quantity) {
            case DecisionAtom.OfTheInput(var term, var _) -> term.placesReadOff().stream()
                    .anyMatch(at -> isAnElementOf(new DecisionSubject.AnInput(at), container));
            // What a recursion carries stands for any number, which may be any element's.
            case DecisionAtom.OfAnAnswer _, Quantity.OfABinding _, Quantity.OfACall _,
                 Quantity.HowManyCarried _, Quantity.TheKeptTotal _ -> true;
            case DecisionAtom.TakenOfAnAnswer(var _, var _, var taken, var _) ->
                    isAnElementOf(taken, container);
            case DecisionAtom.ComputedOverAnAnswer computed ->
                    isAnElementOf(computed.list(), container);
            // Made of numbers of the input and nothing else: it may be an element's where one of
            // them may, asked of the answer for them once and not down every path to each.
            case Quantity.WhatAnOperationAnswers answers -> answers.positionsItIsMadeOf().stream()
                    .anyMatch(term -> mayBeAnElementOf(new DecisionAtom.OfTheInput(term), container));
            // A piece of a string is whatever the statement it is read inside says it is, and
            // that statement is about the string and no container's element.
            case Quantity.CodePointsOfAPiece _ -> false;
            case Quantity.APieceOf piece -> mayBeAnElementOf(piece.string(), container);
            case Quantity.ThePieceAt piece -> mayBeAnElementOf(piece.string(), container);
            case Quantity.IsAmongThePieces among -> mayBeAnElementOf(among.value(), container)
                    || mayBeAnElementOf(among.string(), container);
            case Quantity.HowManyMeet(DecisionSubject counted, Proposition each) ->
                    isAnElementOf(counted, container) || each.mayTurnOnAnElementOf(container);
            case Quantity.HowManyMeetAcross(DecisionSubject counted, DecisionSubject _,
                                            Proposition each) ->
                    isAnElementOf(counted, container) || each.mayTurnOnAnElementOf(container);
            case Quantity.HowManyHold(List<Proposition> each) -> each.stream()
                    .anyMatch(one -> one.mayTurnOnAnElementOf(container));
            case Quantity.HowManyDifferent(DecisionSubject counted, Quantity.TheValue _) ->
                    isAnElementOf(counted, container);
            case Quantity.HowManyDifferentMeet(DecisionSubject counted, Quantity.TheValue _,
                                               var meeting) -> isAnElementOf(counted, container)
                    || meeting.statement().mayTurnOnAnElementOf(container);
            case Quantity.HowManyDifferentAcross(DecisionSubject counted, DecisionSubject _) ->
                    isAnElementOf(counted, container);
            case Quantity.HowManyDifferentBelow below ->
                    isAnElementOf(new DecisionSubject.AnInput(below.root()), container)
                            || isAnElementOf(new DecisionSubject.AnInput(below.map()), container);
            case Quantity.SumOver(DecisionSubject summed, Quantity each) ->
                    isAnElementOf(summed, container) || mayBeAnElementOf(each, container);
            case Quantity.RemainderOfADividend(var _, var dividend, var _) ->
                    dividend.coefs().keySet().stream()
                            .anyMatch(each -> mayBeAnElementOf(each, container));
            case Quantity.RemainderByAnInput remainder -> remainder.operands().stream()
                    .anyMatch(term -> isAnElementOf(
                            new DecisionSubject.AnInput(term.subjectPath()), container));
            case Quantity.ProductOfTwo product -> product.factors().stream()
                    .anyMatch(term -> isAnElementOf(
                            new DecisionSubject.AnInput(term.subjectPath()), container));
        };
    }

    /** Whether {@code subject} may be an element of {@code container}, the same way. */
    private static boolean mayBeAnElementOf(DecisionSubject subject, DecisionSubject container) {
        return switch (subject) {
            case DecisionSubject.AnInput _ -> isAnElementOf(subject, container);
            case DecisionSubject.AnAnswer _ -> true;
        };
    }

    /** Whether {@code at} is an element of {@code container}, or a key of it, or under one. */
    private static boolean isAnElementOf(DecisionSubject at, DecisionSubject container) {
        return at.isAtOrUnder(container.element()) || at.isAtOrUnder(container.key());
    }

    /** Comes out {@code holds} for every row. */
    record Always(boolean holds) implements Proposition {

        @Override
        public Proposition denied() {
            return new Always(!holds);
        }

        private static final Spelling HOLDS = Spelling.of("true");
        private static final Spelling FAILS = Spelling.of("false");

        @Override
        public Spelling spelling() {
            return holds ? HOLDS : FAILS;
        }
    }

    /**
     * A relation over quantities, held or failing.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     * @param denial   a new one when it is made, whatever is handed in
     */
    record Compared(Relation relation, boolean holds, Spelling spelling,
                    @DecidedByTheRest Denial denial) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public Compared(Relation relation, boolean holds) {
            this(relation, holds, null, null);
        }

        public Compared {
            if (relation == null) {
                throw new IllegalArgumentException("a comparison states some relation");
            }
            if (ofCounts(relation) != null) {
                throw new IllegalArgumentException("counts held against nought are whether some"
                        + " element meets what is counted, and are written as that: " + relation);
            }
            spelling = Spelling.denying(holds, relation.spelling());
            denial = new Denial();
        }

        /** The spelling of the relation held, whichever way round this is: one for one relation. */
        public Spelling heldSpelling() {
            return holds ? spelling : spelling.denied();
        }

        /**
         * The comparison failing, made once while this is held ({@link Denial}). Its spelling is
         * put together from the form's, atom by atom, so made again for each reader it is spelled
         * again and compared with the one kept a character at a time.
         *
         * <p>A comparison is made afresh by every reader that reads one, so many equal ones are held
         * at once, each with a cell of its own. Asked for the first time, this is the denial of
         * the equal one kept ({@link SharedPropositions#shared}), and the denial made is kept the
         * same way, so equal comparisons share one denial. The denial's own denial is then the
         * comparison kept, and a reader denying back and forth makes nothing more.
         */
        @Override
        public Proposition denied() {
            return denial.of(this, stated -> {
                Proposition kept = SharedPropositions.shared(stated);
                return kept != stated ? kept.denied()
                        : SharedPropositions.shared(new Compared(stated.relation, !stated.holds));
            });
        }

        @Override
        public Spelling deniedSpelling() {
            return spelling.denied();
        }
    }

    /**
     * A subject read for its truth, holding or failing.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record Truth(DecisionSubject of, boolean holds, Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public Truth(DecisionSubject of, boolean holds) {
            this(of, holds, null);
        }

        public Truth {
            if (of == null) {
                throw new IllegalArgumentException("a truth is a truth of something");
            }
            spelling = Spelling.of((holds ? "" : "!") + of.spelled());
        }

        @Override
        public Proposition denied() {
            return new Truth(of, !holds);
        }
    }

    /**
     * A subject being one of {@code cases}, or not.
     *
     * <p>The cases selected and not the fork that selected them: a match of three arms is three
     * propositions about one subject, one per arm.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record InCases(DecisionSubject of, CasesLeft cases, boolean holds, Spelling spelling)
            implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public InCases(DecisionSubject of, CasesLeft cases, boolean holds) {
            this(of, cases, holds, null);
        }

        public InCases {
            if (of == null || cases == null) {
                throw new IllegalArgumentException("a case is some subject's, and some cases");
            }
            spelling = Spelling.of((holds ? "" : "!") + of.spelled() + " is " + cases.spelled());
        }

        @Override
        public Proposition denied() {
            return new InCases(of, cases, !holds);
        }
    }

    /**
     * An optional subject holding a value, or not.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record Present(DecisionSubject of, boolean holds, Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public Present(DecisionSubject of, boolean holds) {
            this(of, holds, null);
        }

        public Present {
            if (of == null) {
                throw new IllegalArgumentException("a value is present at some subject");
            }
            spelling = Spelling.of((holds ? "" : "!") + "present " + of.spelled());
        }

        @Override
        public Proposition denied() {
            return new Present(of, !holds);
        }
    }

    /**
     * A string being one of the strings a pattern accepts, or not.
     *
     * <p>Of a string a position holds, or of a piece of one: which of them is {@code of}. What
     * accepts says is the language and not the pattern that was written — the strings some piece
     * of a split string is in a pattern are the strings of another language, and that one is
     * what a statement about the string is read as. A statement and its denial hold the one
     * language, so turning a statement over spells nothing again.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record InTheStrings(Strings of, StringsLanguage accepts, boolean holds, Spelling spelling)
            implements Proposition {

        /** The string a statement of this kind is about. */
        public sealed interface Strings {

            String spelled();

            /**
             * The string that stands at a position of the input.
             *
             * <p>Of the input and of nothing a dependency answered: what the pieces of such a
             * string are is read off the string, and a string that no row writes is no string a
             * statement about its pieces divides.
             */
            record AtAPosition(TermPath at, ValueIdentity identity) implements Strings {

                public AtAPosition {
                    if (at == null || identity == null) {
                        throw new IllegalArgumentException("a string stands at some position");
                    }
                }

                /** The string at {@code at}, read through no name for an element. */
                public AtAPosition(TermPath at) {
                    this(at, ValueIdentity.AT_THE_POSITION);
                }

                @Override
                public String spelled() {
                    return at + identity.spelled();
                }
            }

            /**
             * The piece of a string that one statement about some piece is about.
             *
             * <p>Of the string {@code parted} says, where it says one: what a row reads the piece
             * off, and what tells this piece from the piece of another string that the witness
             * would also name, so the spelling carries it.
             */
            record OfAPiece(PieceWitness within, Optional<PartedString> parted)
                    implements Strings {

                public OfAPiece {
                    Objects.requireNonNull(within, "a piece is of some statement about a piece");
                    Objects.requireNonNull(parted, "the piece is of a string or of none");
                }

                @Override
                public String spelled() {
                    return "piece#" + within.spelled()
                            + parted.map(of -> "(" + of.spelled() + ")").orElse("");
                }
            }
        }

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public InTheStrings(Strings of, StringsLanguage accepts, boolean holds) {
            this(of, accepts, holds, null);
        }

        public InTheStrings {
            if (of == null || accepts == null) {
                throw new IllegalArgumentException("a string is one of the strings of a language");
            }
            spelling = Spelling.of((holds ? "" : "!") + of.spelled() + " in " + accepts.spelled());
        }

        @Override
        public Proposition denied() {
            return new InTheStrings(of, accepts, !holds);
        }
    }

    /**
     * A subject holding the same value as another subject, or as a value the source wrote, or not
     * — what a container holding a value asks of one of its elements.
     *
     * <p>A value written stands at no position and is no {@link DecisionSubject}, which is a value
     * a row controls, so it is the other side as an {@link Operand} and never the first. It is a
     * {@link Value}, the thing it denotes and not the text it was written with.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record SameValue(DecisionSubject one, Operand<DecisionSubject> other, boolean holds,
                     Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public SameValue(DecisionSubject one, Operand<DecisionSubject> other, boolean holds) {
            this(one, other, holds, null);
        }

        public SameValue(DecisionSubject one, DecisionSubject other, boolean holds) {
            this(one, new Operand.At<>(other), holds, null);
        }

        public SameValue {
            if (one == null || other == null) {
                throw new IllegalArgumentException("a sameness is of a subject and what it is"
                        + " against");
            }
            spelling = Spelling.of(one.spelled() + (holds ? " == " : " /= ") + switch (other) {
                case Operand.At<DecisionSubject>(DecisionSubject subject) -> subject.spelled();
                case Operand.Written<DecisionSubject>(Value value) -> value.identity();
            });
        }

        /** The other subject, or null where the other is a value written. Read for every row a
         *  statement is put to, so it allocates nothing. */
        public DecisionSubject otherSubject() {
            return other instanceof Operand.At<DecisionSubject>(DecisionSubject subject)
                    ? subject : null;
        }

        /**
         * What this states of a place against a string or a number the source wrote, as the
         * comparison with it written with {@code ==} states it — or null where it is anything
         * else.
         *
         * <p>The one statement read two ways: as a value the place is told apart at, which is how
         * a container is asked to hold it, and as a relation on the order the place stands on,
         * which is what draws a line there.
         */
        public Compared asAComparison() {
            if (!(one instanceof DecisionSubject.AnInput(TermPath place, ValueIdentity identity))
                    || !(other instanceof Operand.Written<DecisionSubject>(Value written))) {
                return null;
            }
            // Which value at the place it is says which element of a container it is, so the
            // relation is about the same value the sameness was.
            DecisionAtom atom = new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(place),
                    identity);
            Rel states = holds ? Rel.EQ : Rel.NE;
            return switch (written) {
                case Value.Text(String text) -> new Compared(
                        new Relation.Ordered(atom, new Text(text), Rel.EQ), holds);
                case Value.Number(var number) -> LinearForm.<Quantity>atom(atom)
                        .minus(LinearForm.constant(ExactRatio.of(number)))
                        instanceof ExactAnswer.Held<LinearForm<Quantity>>(var form)
                        ? comparedAs(Relation.OneWay.of(form, states)) : null;
                case Value.Truth _, Value.Case _ -> null;
            };
        }

        private static Compared comparedAs(Relation.OneWay<Quantity> one) {
            return new Compared(new Relation.Affine(one.form(), one.proposition()), one.holds());
        }

        @Override
        public Proposition denied() {
            return new SameValue(one, other, !holds);
        }
    }

    /**
     * One string standing inside another where {@code where} says, or not.
     *
     * <p>Both strings are values of the input or what an operation answers of them, so a string
     * made of another by {@code String.lowercase} is held as that answer and keeps what it was
     * made from; read down to the position, it would be a statement about a string nobody wrote.
     * It relates the two, as {@link SameValue} does. Whether either position is divided by it is
     * not said here: that follows from the values each position admits and from how the two
     * depend on each other, and is read where the relation is projected onto the positions.
     *
     * @param inner the string looked for
     * @param outer the string looked in
     * @param spelling  spelled from the rest when it is made, whatever is handed in
     */
    record StringInside(Quantity inner, Quantity outer, StringContainment where, boolean holds,
                        Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public StringInside(Quantity inner, Quantity outer, StringContainment where,
                            boolean holds) {
            this(inner, outer, where, holds, null);
        }

        public StringInside {
            if (inner == null || outer == null || where == null) {
                throw new IllegalArgumentException("a string inside another is of two strings");
            }
            spelling = Spelling.of(
                    (holds ? "" : "!") + inner.spelled() + " " + where + " " + outer.spelled());
        }

        @Override
        public Proposition denied() {
            return new StringInside(inner, outer, where, !holds);
        }
    }

    /**
     * The element of the container at {@code container} that a statement is about is the last of
     * those holding, at {@code position}, the value it holds there — or, where not {@code holds},
     * one that a later element holds the same value as.
     *
     * <p>Said of the element a quantifier over the container is about, so it is a part of what is
     * asked of that element and names no other. It is what a map filed from a list adds to the
     * element it answers: the entry under a key is the last element of that key, and an earlier
     * one is in no entry.
     *
     * @param container where the container stands: a position of the input, whose elements the row
     *                  writes, or a list a dependency answered, whose elements the answer is
     *                  composed with
     * @param position  a place under the container's element, which an element is told apart
     *                  from the others by
     * @param spelling      spelled from the rest when it is made, whatever is handed in
     */
    record LastToHold(DecisionSubject container, DecisionSubject position, boolean holds,
                      Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public LastToHold(DecisionSubject container, DecisionSubject position, boolean holds) {
            this(container, position, holds, null);
        }

        public LastToHold {
            if (container == null || position == null) {
                throw new IllegalArgumentException("a last is of a container's element by a place");
            }
            spelling = Spelling.of((holds ? "last " : "not last ") + container + " by " + position);
        }

        @Override
        public Proposition denied() {
            return new LastToHold(container, position, !holds);
        }
    }

    /**
     * What {@code states}, read only where {@code answers} holds: where it does not, an operation
     * the statement is read through answers nothing, and the run stops before the statement comes
     * out either way. Made through {@link #whereItAnswers}, and nowhere else, as {@link All} is.
     *
     * <p>Holds where both do, and its denial is the denial of {@code states} where {@code answers}
     * holds — not the denial of both, which would say that a run which stopped came out the other
     * way. {@code answers} is where the statement is about anything at all, and so never one of
     * its lines: a row where it fails is no row of either side.
     *
     * @param spelling spelled from the parts' own when it is made, whatever is handed in
     */
    record WhereItAnswers(Proposition answers, Proposition states, Spelling spelling)
            implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        public WhereItAnswers(Proposition answers, Proposition states) {
            this(answers, states, null);
        }

        public WhereItAnswers {
            if (answers == null || states == null) {
                throw new IllegalArgumentException("a statement is read somewhere, of something");
            }
            spelling = Spelling.of("where ", answers.spelling(), " [", states.spelling(), "]");
        }

        @Override
        public Proposition denied() {
            return whereItAnswers(answers, states.denied());
        }
    }

    /**
     * What a statement over the ways its elements are kept comes to, held as how it is written out
     * and written out where a reader asks for the cases.
     *
     * <p>Written out, a statement over the ways is a case for each way, which grows with the ways
     * and not with what is stated. Held as what the ways are and what states each, its key is
     * spelled from those, so it is held, compared and filed at the size of that. What is held is
     * all there is to the cases: written out again from it, they are the same however often and
     * by whoever.
     *
     * @param ways  what the cases are written out from, shared by this and its denial
     * @param holds whether the statement holds or its denial does
     * @param spelling  spelled from the ways' own when it is made, whatever is handed in
     */
    record OfTheWays(WaysToWrite ways, boolean holds, Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof OfTheWays that
                    && spelling.hashCode() == that.spelling.hashCode()
                    && spelling.equals(that.spelling));
        }

        public OfTheWays(WaysToWrite ways, boolean holds) {
            this(ways, holds, null);
        }

        public OfTheWays {
            Objects.requireNonNull(ways, "a statement over the ways is written out from something");
            spelling = holds ? ways.spelled() : Spelling.of("!", ways.spelled());
        }

        /** The statement written out: a case for each way, written once while the ways are held
         *  by anything. */
        public Proposition written() {
            Proposition out = SharedPropositions.writtenOut(ways,
                    () -> Conclusion.writtenOutOver(ways));
            return holds ? out : out.denied();
        }

        @Override
        public Proposition denied() {
            return new OfTheWays(ways, !holds);
        }
    }

    /**
     * What the cases of a statement over the ways are written out from: which truths keep which
     * elements, what each truth that decides a way states, the comparison read over the totals,
     * and the elements the totals are taken over. Written out by {@link Conclusion#writtenOutOver},
     * which numbers the parts nothing read the cases come to from {@code firstNumber} on, and has
     * {@code numbersOwed} of them to number.
     *
     * <p>Only what the cases follow from, so that it is a value: alike where it is spelled alike,
     * and the same cases come of it however often they are written out.
     */
    final class WaysToWrite {

        private final KeptWays kept;
        private final Map<Integer, Proposition> conditions;
        private final Proposition reading;
        private final List<LinearForm<Quantity>> forms;
        private final Quantity.TheKeptTotal sum;
        private final Optional<Quantity.TheKeptTotal> count;
        private final int counted;
        private final boolean fixed;
        private final Optional<ModelOccurrence> where;
        private final long firstNumber;
        private final long numbersOwed;
        private final Spelling spelled;

        /**
         * @param kept        which truths keep which elements
         * @param conditions  what each truth that decides a way states
         * @param reading     the comparison, read over the stand-ins for the totals
         * @param forms       what the elements of the total come to, in the order they are written
         * @param sum         the stand-in for the total
         * @param count       the stand-in for how many a way keeps, where the reading met a count
         * @param counted     how many elements the count is over, which follow those of the total
         * @param fixed       whether a number that cannot be held is the same whatever the input
         * @param where       the construct of the model the condition is, where it is known
         * @param firstNumber the number of the first part nothing read the cases come to
         * @param numbersOwed how many numbers the cases are written out with, at the most: a part
         *                    nothing read is made at a way or at a step that joins two, and no
         *                    more than once at either
         */
        public WaysToWrite(KeptWays kept, Map<Integer, Proposition> conditions,
                           Proposition reading, List<LinearForm<Quantity>> forms,
                           Quantity.TheKeptTotal sum, Optional<Quantity.TheKeptTotal> count,
                           int counted, boolean fixed, Optional<ModelOccurrence> where,
                           long firstNumber, long numbersOwed) {
            this.kept = Objects.requireNonNull(kept, "the ways are of some elements");
            this.conditions = Map.copyOf(conditions);
            this.reading = Objects.requireNonNull(reading, "the ways are given their totals");
            this.forms = List.copyOf(forms);
            this.sum = Objects.requireNonNull(sum, "the ways keep a total");
            this.count = Objects.requireNonNull(count, "the ways keep a count or none");
            this.counted = counted;
            this.fixed = fixed;
            this.where = Objects.requireNonNull(where, "the condition is somewhere or not known");
            this.firstNumber = firstNumber;
            this.numbersOwed = numbersOwed;
            this.spelled = spell();
        }

        KeptWays kept() {
            return kept;
        }

        Map<Integer, Proposition> conditions() {
            return conditions;
        }

        Proposition reading() {
            return reading;
        }

        List<LinearForm<Quantity>> forms() {
            return forms;
        }

        Quantity.TheKeptTotal sum() {
            return sum;
        }

        Optional<Quantity.TheKeptTotal> count() {
            return count;
        }

        int counted() {
            return counted;
        }

        boolean fixed() {
            return fixed;
        }

        Optional<ModelOccurrence> where() {
            return where;
        }

        long firstNumber() {
            return firstNumber;
        }

        long numbersOwed() {
            return numbersOwed;
        }

        /** What these are made of, which tells them from others. */
        Spelling spelled() {
            return spelled;
        }

        /** Spelled with the reading's and each condition's spelling held as it is, so a statement
         *  over the ways holds no second copy of what its conditions spell. */
        private Spelling spell() {
            List<Spelling> pieces = new ArrayList<>();
            pieces.add(Spelling.of("ways " + kept.spelled() + "|"));
            pieces.add(reading.spelling());
            new TreeMap<>(conditions).forEach((truth, condition) -> {
                pieces.add(Spelling.of("|" + truth + "="));
                pieces.add(condition.spelling());
            });
            pieces.add(Spelling.of("|" + forms + "|" + sum + "|" + count + "|" + counted + "|"
                    + fixed + "|" + where + "|" + firstNumber + "+" + numbersOwed));
            return Spelling.joined(pieces);
        }

        /** Alike where they are spelled alike: the cases follow from what is spelled. */
        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof WaysToWrite that
                    && spelled.hashCode() == that.spelled.hashCode()
                    && spelled.equals(that.spelled));
        }

        @Override
        public int hashCode() {
            return spelled.hashCode();
        }
    }

    /**
     * Every part holding. Made through {@link #all}, and nowhere else: joining the parts of one
     * again gives it back, so a reader that changes none of them may hand it back as it is.
     *
     * @param spelling spelled from the parts' own when it is made, whatever is handed in
     * @param denial   a new one when it is made, whatever is handed in
     */
    record All(List<Proposition> parts, Spelling spelling, @DecidedByTheRest Denial denial)
            implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        private static final Spelling OPENING = Spelling.of("all[");

        public All(List<Proposition> parts) {
            this(parts, null, null);
        }

        public All {
            parts = List.copyOf(parts);
            if (parts.size() < 2) {
                throw new IllegalArgumentException("a conjunction is of two or more parts");
            }
            spelling = spellingOf(OPENING, parts);
            denial = new Denial();
        }

        @Override
        public Proposition denied() {
            return denial.of(this,
                    stated -> any(eachDenied(stated.parts)));
        }
    }

    /**
     * Some part holding. Made through {@link #any}, and nowhere else, as {@link All} is.
     *
     * @param spelling spelled from the parts' own when it is made, whatever is handed in
     * @param denial   a new one when it is made, whatever is handed in
     */
    record Any(List<Proposition> parts, Spelling spelling, @DecidedByTheRest Denial denial)
            implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        private static final Spelling OPENING = Spelling.of("any[");

        public Any(List<Proposition> parts) {
            this(parts, null, null);
        }

        public Any {
            parts = List.copyOf(parts);
            if (parts.size() < 2) {
                throw new IllegalArgumentException("a disjunction is of two or more parts");
            }
            spelling = spellingOf(OPENING, parts);
            denial = new Denial();
        }

        /** Every part failing — which {@link #all} keeps as the cases of a condition where the
         *  parts are cases of one ({@link #byTheCases}). */
        @Override
        public Proposition denied() {
            return denial.of(this,
                    stated -> all(eachDenied(stated.parts)));
        }
    }

    /**
     * {@code conjuncts} as the cases of the first condition some of them say what follows from,
     * or null where none does.
     *
     * <p>A conjunct one part of which is the denial of a condition {@code X} says what holds
     * where {@code X} does — {@code ¬X ∨ A} is {@code X → A} — and one a part of which is {@code X}
     * says what holds where it does not. Where both are among them, {@code (¬X ∨ A) ∧ (X ∨ B) ∧ R}
     * holds exactly where {@code ((X ∧ A) ∨ (¬X ∧ B)) ∧ R} does: one statement, which an
     * {@code if} on {@code X}, the denial of the cases of {@code X} and the two implications
     * written out each state, and which comes to one proposition whichever of them wrote it. Kept
     * as the cases of {@code X}, several such statements are chosen once per case of it, where
     * each implication apart would be a choice of its own, every combination of which is a way.
     *
     * <p>Only of a condition whose denial holds wherever it fails ({@link
     * #deniedWhereverItFails}): the cases of one that may answer nothing, or hold on one
     * application and fail on another, are not every row. A conjunct with both {@code X} and its
     * denial among its parts holds on every row, and is left out. Two conjuncts that are each no
     * more than {@code X} and its denial are left as they stand: what is said of them is that the
     * two are asked at once, which is a reader's to say and not something to be worked out here.
     */
    private static Proposition byTheCases(List<Proposition> conjuncts) {
        List<Set<Spelling>> partsOfEach = new ArrayList<>(conjuncts.size());
        Set<Spelling> anywhere = new HashSet<>();
        for (Proposition conjunct : conjuncts) {
            Set<Spelling> keys = new HashSet<>();
            disjunctsOf(conjunct).forEach(each -> keys.add(each.spelling()));
            partsOfEach.add(keys);
            anywhere.addAll(keys);
        }
        for (Proposition conjunct : conjuncts) {
            for (Proposition against : disjunctsOf(conjunct)) {
                if (!anywhere.contains(against.deniedSpelling())) {
                    continue;
                }
                Proposition condition = against.denied();
                if (!deniedWhereverItFails(condition)) {
                    continue;
                }
                List<Proposition> whereItHolds = new ArrayList<>();
                List<Proposition> whereItFails = new ArrayList<>();
                List<Proposition> rest = new ArrayList<>();
                boolean saysMore = false;
                boolean everyRow = false;
                for (int at = 0; at < conjuncts.size(); at++) {
                    Proposition each = conjuncts.get(at);
                    boolean holding = partsOfEach.get(at).contains(against.spelling());
                    boolean failing = partsOfEach.get(at).contains(condition.spelling());
                    if (holding && failing) {
                        everyRow = true;
                    } else if (holding) {
                        whereItHolds.add(without(each, against));
                        saysMore |= each instanceof Any;
                    } else if (failing) {
                        whereItFails.add(without(each, condition));
                        saysMore |= each instanceof Any;
                    } else {
                        rest.add(each);
                    }
                }
                if (whereItHolds.isEmpty() || whereItFails.isEmpty() || !saysMore) {
                    if (everyRow) {
                        return all(conjuncts.stream().filter(each -> !(disjunctsOf(each)
                                .contains(against) && disjunctsOf(each).contains(condition)))
                                .toList());
                    }
                    continue;
                }
                rest.add(any(List.of(all(List.of(condition, all(whereItHolds))),
                        all(List.of(against, all(whereItFails))))));
                return all(rest);
            }
        }
        return null;
    }

    private static List<Proposition> disjunctsOf(Proposition stated) {
        return stated instanceof Any any ? any.parts() : List.of(stated);
    }

    /** What {@code stated} holds beside {@code part}, which fails where nothing else holds. */
    private static Proposition without(Proposition stated, Proposition part) {
        return any(disjunctsOf(stated).stream()
                .filter(each -> !each.spelling().equals(part.spelling())).toList());
    }

    /**
     * Some element of the container at {@code container} meeting {@code ofTheElement} — or, where
     * {@code holds} is false, no element meeting it.
     *
     * <p>The element is what stands at {@code container}'s element inside {@code ofTheElement}: a
     * subject under {@code container[*]} there is the element's — and of a map, whose element is an
     * entry, so is one under {@code container[key]} — and nothing else is. Which is why
     * the same container is never quantified twice inside one proposition: the two elements would be
     * one subject, and the proposition would say {@code x < x} where it was asked about two of them.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record Some(DecisionSubject container, Proposition ofTheElement, boolean holds, Spelling spelling)
            implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        public Some(DecisionSubject container, Proposition ofTheElement, boolean holds) {
            this(container, ofTheElement, holds, null);
        }

        public Some {
            if (container == null || ofTheElement == null) {
                throw new IllegalArgumentException("a quantifier is over some container");
            }
            if (quantifiesOver(container, ofTheElement)) {
                throw new IllegalArgumentException("a quantifier over " + container
                        + " says of its element another quantifier over it, which would read two"
                        + " elements as one: " + ofTheElement);
            }
            // Some element meeting a statement that answers nothing on some elements is no
            // statement of what an operation over them answers: that turns on which element a run
            // reaches first, which is said where the operation is read.
            if (holdsAnAnswering(ofTheElement)) {
                throw new IllegalArgumentException("a quantifier over " + container + " is of a"
                        + " statement answering on every element: " + ofTheElement);
            }
            spelling = Spelling.of((holds ? "some " : "no ") + container + " [",
                    ofTheElement.spelling(), Spelling.CLOSE);
        }

        /**
         * Whether {@code stated} quantifies {@code container} somewhere in it: what a reader that
         * would put {@code stated} inside a quantifier over {@code container} asks first, since
         * the two elements would be one subject there.
         *
         * <p>The container as {@code stated} names it where it stands, and not its spelling: what a
         * search asks of each node it reaches names the places under the node it was written of,
         * and those are the places under the node reached ({@link SomeReachable}). Where the
         * search starts below the node it was written of, no node it reaches is that node, so a
         * quantifier there over a container under it is over another container, whatever it is
         * spelled. Where it starts at that node, the node itself is reached, and the container
         * is the one spelled. What the search says of the node it starts at having none below is
         * said of that node as it stands, and its containers are the ones spelled.
         */
        public static boolean quantifiesOver(DecisionSubject container, Proposition stated) {
            return StatementReading.InContext.<List<TermPath>, Boolean>over((each, rebound,
                    again) -> quantifiesOverAt(container, each, rebound, again))
                    .read(stated, List.of());
        }

        /** {@link #quantifiesOver}, of {@code stated} inside searches written of each of
         *  {@code rebound}. */
        private static boolean quantifiesOverAt(
                DecisionSubject container, Proposition stated, List<TermPath> rebound,
                StatementReading.InContext<List<TermPath>, Boolean> again) {
            return switch (stated) {
                case Some some -> (some.container.equals(container)
                        && !reboundBy(some.container, rebound))
                        || again.read(some.ofTheElement, rebound);
                case All _, Any _, OnAnApplication _, SoManyHold _ ->
                        stated.anyPart(again.in(rebound));
                case SomeReachable reached -> {
                    List<TermPath> inside = rebound;
                    if (reached.startsBelowWhereItWasWritten()) {
                        inside = new ArrayList<>(rebound);
                        inside.add(reached.writtenAt());
                    }
                    yield again.read(reached.atANode(), inside)
                            || reached.noneBelow()
                                    .filter(each -> again.read(each, rebound))
                                    .isPresent();
                }
                case OfTheWays ways -> again.read(ways.written(), rebound);
                case WhereItAnswers where -> again.read(where.answers(), rebound)
                        || again.read(where.states(), rebound);
                case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                     SameValue _, StringInside _, LastToHold _, Carried _, Unread _ -> false;
            };
        }

        /** Whether {@code container} is a place under the node a search around it was written
         *  of, which names the place under each node the search reaches. */
        private static boolean reboundBy(DecisionSubject container, List<TermPath> rebound) {
            return container instanceof DecisionSubject.AnInput(TermPath at, var _)
                    && rebound.stream().anyMatch(at::isAtOrUnder);
        }

        @Override
        public Proposition denied() {
            return new Some(container, ofTheElement, !holds);
        }

        /** This quantifier with the parts it asks of its element, spelled once. */
        public ElementAsked elementAsked() {
            return new ElementAsked(this, switch (ofTheElement) {
                case All all -> all.parts().stream().map(Proposition::spelling)
                        .collect(Collectors.toUnmodifiableSet());
                case Always(boolean always) -> always ? Set.of() : Set.of(ofTheElement.spelling());
                // One part, whatever it says: two spelled alike are one statement.
                case Compared _, Truth _, InCases _, Present _, InTheStrings _, SameValue _,
                     StringInside _, LastToHold _, Any _, Some _, Carried _, SomeReachable _,
                     Unread _, OnAnApplication _, SoManyHold _, WhereItAnswers _, OfTheWays _ ->
                        Set.of(ofTheElement.spelling());
            });
        }

        /**
         * A quantifier and the spellings of the parts it asks of its element, each once.
         *
         * @param quantifier the quantifier
         * @param parts      what it asks of its element, part by part; none where it asks nothing
         */
        public record ElementAsked(Some quantifier, Set<Spelling> parts) {

            public ElementAsked {
                Objects.requireNonNull(quantifier, "the parts are some quantifier's");
                parts = Set.copyOf(parts);
            }

            /**
             * Whether {@code other} holds wherever this does, and is not the same statement: both
             * held, over one container, and every part {@code other} asks of its element one this
             * asks of its own, with more besides. An element meeting this meets {@code other}, so
             * the container holds one.
             *
             * <p>Read off the parts as they are written and nothing more: a part {@code other}
             * asks that this asks only in other words is no part this was seen to ask, and the
             * answer is no. And never both ways round, since each asks more than the other.
             *
             * <p>Asked of two quantifiers standing side by side in one statement, where a
             * container and a part spelled alike are one container and one part. Inside a search
             * a place is named by the node the search was written of ({@link SomeReachable}), so
             * a quantifier there is not compared with one outside it by how they are spelled.
             */
            public boolean holdsOnlyWhere(ElementAsked other) {
                return quantifier.holds && other.quantifier.holds
                        && quantifier.container.equals(other.quantifier.container)
                        && parts.size() > other.parts.size() && parts.containsAll(other.parts);
            }
        }
    }

    /**
     * What a walk carried into the step being read coming out on the side its end is asked about —
     * or, where {@code holds} is false, not.
     *
     * <p>Made only while a walk's step is concluded with nothing supposing what it carried, which a
     * reading does to decide how the walk closes: the same for every element the walk is handed,
     * and either way as far as anything here knows. Every concluding of a whole condition supposes
     * it ({@link Derivation.Supposing}), so no reader of what a condition states is handed one.
     *
     * @param spelling spelled from the rest when it is made, whatever is handed in
     */
    record Carried(ACarriedValue value, boolean holds, Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public Carried(ACarriedValue value, boolean holds) {
            this(value, holds, null);
        }

        public Carried {
            if (value == null) {
                throw new IllegalArgumentException("a walk carried something");
            }
            spelling = Spelling.of((holds ? "" : "!") + value);
        }

        @Override
        public Proposition denied() {
            return new Carried(value, !holds);
        }

        /** What a reader of what a condition states throws, handed one: a walk's step concluded
         *  outside every supposition of what it carried. */
        public IllegalStateException handedToAReader() {
            return new IllegalStateException(value + " is supposed wherever a condition is"
                    + " concluded whole, and reached a reader of it unsupposed");
        }
    }

    /**
     * Some node reachable from the one at {@code at} meeting {@code atANode} — the node itself, or
     * one an element of a container under {@code through} on a node reached — or, where
     * {@code holds} is false, none doing so.
     *
     * <p>{@code atANode} is written of the node at {@code writtenAt}, and it binds that place: a
     * subject under {@code writtenAt} there is the same place under the node reached, and every
     * other subject is the one it names wherever the node is. So the subjects it is written over do
     * not say what it is about, and nothing reads them as a statement of the input: a reader of what
     * holds where takes {@link #surely}, which says it of the subjects as they stand.
     *
     * <p>How deep a run goes is not bounded here. A reader that sees only so far into the input has
     * {@link #surely} for each side, which holds of a row only where the search comes out that way
     * whatever lies further down, and holding of neither says nothing of which way it comes out.
     *
     * @param through   the fields of a node whose elements are the nodes below it, in one order
     * @param noneBelow that the node at {@code at} has no node below it, where {@code at} is
     *                  {@code writtenAt} and the containers under it are measured
     * @param spelling      spelled from the rest when it is made, whatever is handed in
     */
    record SomeReachable(TermPath at, TermPath writtenAt, List<String> through,
                         Proposition atANode, Optional<Proposition> noneBelow, boolean holds,
                         Spelling spelling) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        public SomeReachable(TermPath at, TermPath writtenAt, List<String> through,
                             Proposition atANode, Optional<Proposition> noneBelow, boolean holds) {
            this(at, writtenAt, through, atANode, noneBelow, holds, null);
        }

        public SomeReachable {
            if (at == null || writtenAt == null || atANode == null || noneBelow == null) {
                throw new IllegalArgumentException("a search is from a node, of something on one");
            }
            through = List.copyOf(through);
            if (through.isEmpty()) {
                throw new IllegalArgumentException("a search goes below a node through something");
            }
            if (holdsAnAnswering(atANode)
                    || noneBelow.filter(Proposition::holdsAnAnswering).isPresent()) {
                throw new IllegalArgumentException("a search is of a statement answering on every"
                        + " node: " + atANode);
            }
            Spelling reached = Spelling.of((holds ? "reachable " : "unreachable ") + at + " from "
                    + writtenAt + " through " + through + " [", atANode.spelling(), Spelling.CLOSE);
            spelling = noneBelow.map(none -> Spelling.of(reached, " none below [", none.spelling(),
                    Spelling.CLOSE)).orElse(reached);
        }

        @Override
        public Proposition denied() {
            return new SomeReachable(at, writtenAt, through, atANode, noneBelow, !holds);
        }

        /**
         * Whether the search starts below the node {@code atANode} is written of, so that no node
         * it reaches is that node: the places {@code atANode} names under it are then places
         * under other nodes.
         */
        public boolean startsBelowWhereItWasWritten() {
            return at.isAtOrUnder(writtenAt) && !at.equals(writtenAt);
        }

        /**
         * What the search asks of a node, said of a node some levels below the one it starts at,
         * and the places a row writes at for it.
         *
         * @param meets  some node that deep meeting the statement moved to it: some element of the
         *               field, of some element of which there is some element, and so on down
         * @param places  the containers and elements on the way down and each place of the node
         *                reached that the statement reads
         * @param reached the node it is said of, which a place of the start node is moved to
         */
        public record NodeBelowMeeting(Proposition meets, List<TermPath> places,
                                       TermPath reached) {}

        /**
         * The statement the search asks of a node, moved to a node {@code levels} below the one it
         * starts at, by way of some node at each level between — or none where the search goes
         * down several fields, asks something other than a comparison of numbers at the node's own
         * places, or asks of a number that is no such number at the node moved to.
         *
         * <p>One depth of the nodes below and not what finding one below means: that is a node at
         * some depth, and a row composed for a depth is a candidate for the case which a run then
         * settles. The depth is the caller's to walk, and to stop walking at.
         */
        public Optional<NodeBelowMeeting> someNodeBelowMeetingIt(int levels) {
            if (levels < 1 || through.size() != 1
                    || !(atANode instanceof Compared(Relation.Affine affine, boolean asked, var _,
                            var _))) {
                return Optional.empty();
            }
            List<TermPath> containers = new ArrayList<>();
            TermPath node = at;
            for (int level = 0; level < levels; level++) {
                TermPath container = node.then(through.getFirst());
                containers.add(container);
                node = container.element();
            }
            TermPath reached = node;
            List<TermPath> places = new ArrayList<>(containers);
            places.add(reached);
            boolean[] strays = {false};
            PlacesMoved moved = PlacesMoved.by(place -> {
                TermPath to = place.movedFrom(at, reached);
                strays[0] |= to == null;
                return to == null ? place : to;
            });
            Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
            for (Map.Entry<Quantity, ExactRatio> each : affine.form().coefs().entrySet()) {
                if (!(each.getKey() instanceof DecisionAtom.OfTheInput(NumericTerm term, var _))) {
                    return Optional.empty();
                }
                // A number may be none where the places are put, which is the term's to say.
                NumericTerm there = term.movedTo(moved);
                if (there == null) {
                    return Optional.empty();
                }
                coefs.put(new DecisionAtom.OfTheInput(there), each.getValue());
                places.addAll(there.placesReadOff());
            }
            if (strays[0]) {
                return Optional.empty();
            }
            Proposition meets = new Compared(new Relation.Affine(
                    new LinearForm<>(affine.form().constant(), coefs), affine.proposition()),
                    asked);
            for (TermPath container : containers.reversed()) {
                meets = new Some(new DecisionSubject.AnInput(container), meets, true);
            }
            return Optional.of(new NodeBelowMeeting(meets, List.copyOf(places), reached));
        }

        /**
         * What holds of a row only where this comes out as {@code outcome} whatever lies below the
         * node — the node meeting the statement for a search that some node does, the node meeting
         * it not and having nothing below for one that none does — and never holds where that is not
         * said of the subjects as they stand.
         */
        public Proposition surely(boolean outcome) {
            if (!at.equals(writtenAt)) {
                return new Always(false);
            }
            // The outcome asked is the one some node meeting the statement gives.
            if (outcome == holds) {
                return atANode;
            }
            return noneBelow.<Proposition>map(none -> all(List.of(atANode.denied(), none)))
                    .orElse(new Always(false));
        }
    }

    /**
     * Part of a condition nothing read the meaning of, told apart by where the reading stopped.
     *
     * <p>The one proposition told apart by a name. Two parts nothing could read mean nothing to be
     * told apart by, so without one they would be one part, and a condition stating two things
     * nobody read would read as stating one.
     *
     * @param where   the construct of the model the condition is, where the reader knows it — a
     *                reader asking only which answers a condition can give has no construct to name
     *                and needs none, since it never compares two unread parts
     * @param ordinal which unread part of the condition this is, in the order the reading met them
     * @param why     what stopped it, in the stopping reader's words
     * @param fixed   whether it is the same whatever the input, which is all that is known of it
     * @param couldBe what the part would be said as were there words for it, or none where there is
     *                no such statement. Not a statement held as a part: a part nothing read the
     *                meaning of is no statement a reading divides by, and a reader of the parts
     *                that met it would read the string it is of. It is what a way through the body
     *                may take of the part, which is what the statement makes certain, on whichever
     *                side the way comes out
     * @param spelling    spelled from where and which it is when it is made, whatever is handed in
     */
    record Unread(Optional<ModelOccurrence> where, int ordinal, WhyUnread why, boolean fixed,
                  boolean holds, Optional<CouldBe> couldBe, Spelling spelling)
            implements Proposition {

        /**
         * A string at a position of the input being one of the strings of a language, as a part
         * that was nothing but read would have it, on the side the part holds.
         *
         * @param string  the string
         * @param accepts the strings it is one of
         */
        public record CouldBe(InTheStrings.Strings.AtAPosition string, StringsLanguage accepts) {

            /** The statement it is, as it stands where it {@code holds}. */
            public Proposition on(boolean holds) {
                return new InTheStrings(string, accepts, holds);
            }
        }

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        public Unread(Optional<ModelOccurrence> where, int ordinal, WhyUnread why, boolean fixed,
                      boolean holds, Optional<CouldBe> couldBe) {
            this(where, ordinal, why, fixed, holds, couldBe, null);
        }

        /** A part nothing could say as a statement. */
        public Unread(Optional<ModelOccurrence> where, int ordinal, WhyUnread why, boolean fixed,
                      boolean holds) {
            this(where, ordinal, why, fixed, holds, Optional.empty(), null);
        }

        public Unread {
            if (where == null || why == null || couldBe == null) {
                throw new IllegalArgumentException("an unread part stopped somewhere, for a reason");
            }
            spelling = Spelling.of((holds ? "" : "!") + "unread "
                    + where.map(String::valueOf).orElse("") + "#" + ordinal);
        }

        @Override
        public Proposition denied() {
            return new Unread(where, ordinal, why, fixed, !holds, couldBe);
        }
    }

    /**
     * What a condition inside a closure states on one application of it, where each application
     * hands the closure one of the values a container was written with: {@code each} is what it
     * states on each of them. Made through {@link #onAnApplication}.
     *
     * <p>Neither a disjunction nor a conjunction of them. A run meets the condition on an
     * application, and what holds there is that application's statement — and where the condition
     * fails, that statement's denial, on the same application. So it is denied statement by
     * statement, and whether it can hold is whether some statement can, as whether it can fail is
     * whether some denial can.
     *
     * <p><b>The applications a closure may be handed, and not the ones a run makes.</b> An
     * operation that stops at an answer hands what comes after it nothing — {@code List.any} stops
     * at the first element that holds — so a statement here may be of an application no run
     * reaches. Read for what can hold, that is a statement too many and never one too few; read for
     * what must, it would be a claim about a run that never happens. So a reader takes this only
     * for what can come out, and one that needs what must — what a path assumes, what a row is
     * asked for — declines it. Which application states which is not held here; a reader standing
     * on one application takes what that one states off the reading of the body made on it
     * ({@link MeaningsOfABody#onTheApplication}).
     *
     * @param spelling spelled from the statements' own when it is made, whatever is handed in
     * @param denial   a new one when it is made, whatever is handed in
     */
    record OnAnApplication(List<Proposition> each, Spelling spelling,
                           @DecidedByTheRest Denial denial) implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        private static final Spelling OPENING = Spelling.of("on an application[");

        public OnAnApplication(List<Proposition> each) {
            this(each, null, null);
        }

        public OnAnApplication {
            each = List.copyOf(each);
            if (each.size() < 2) {
                throw new IllegalArgumentException(
                        "a condition read on its applications states two or more things");
            }
            spelling = spellingOf(OPENING, each);
            denial = new Denial();
        }

        @Override
        public Proposition denied() {
            return denial.of(this, stated -> onAnApplication(eachDenied(stated.each)));
        }
    }

    /**
     * How many of {@code statements} hold, each weighed as many times as it was written, being one
     * of the counts {@code admitted}. Made through {@link #compared(Relation, boolean)}, and
     * only where the choices of which of them hold are more than the statements are.
     *
     * <p>The statements and the count, and not the choices. Written out, a choice names every
     * statement — each one chosen holding and, for a count that admits no more, each other one
     * failing — so exactly one of {@code n} is {@code n} choices of {@code n} statements each, and
     * exactly four of eight is seventy. Held here, each statement is held once; a reader that
     * reads a count reads this, and one that needs the choices is handed them through {@link
     * CountsWrittenOut}, held to how many they are and how many parts every count it is handed
     * comes to together.
     *
     * <p>Denied, it is the count being one of the others. No statement is denied by that, and no
     * choice is made.
     *
     * <p>Nothing is supposed of how the statements stand to one another. A statement and its denial
     * can both be among them, and then no choice holds both; which counts some choice comes to is
     * the choices', and not anything worked out from the weights alone.
     *
     * @param statements each kept once, in the order of their keys
     * @param weights    how many times each of {@code statements} was written, in the same order
     * @param admitted   the counts this holds at, rising — none of them every count there is, and
     *                   not none
     * @param spelling       spelled from the rest when it is made, whatever is handed in
     * @param denial         a new one when it is made, whatever is handed in
     */
    record SoManyHold(List<Proposition> statements, List<Integer> weights, List<Integer> admitted,
                      Spelling spelling, @DecidedByTheRest Denial denial)
            implements Proposition {

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Proposition that && alike(this, that);
        }

        public SoManyHold(List<Proposition> statements, List<Integer> weights,
                          List<Integer> admitted) {
            this(statements, weights, admitted, null, null);
        }

        public SoManyHold {
            statements = List.copyOf(statements);
            weights = List.copyOf(weights);
            admitted = List.copyOf(admitted);
            if (statements.isEmpty() || statements.size() != weights.size()) {
                throw new IllegalArgumentException("a count is of some statements, each weighed: "
                        + statements + " " + weights);
            }
            if (statements.stream().anyMatch(Proposition::holdsAnAnswering)) {
                throw new IllegalArgumentException("a count is of statements answering on every"
                        + " row: " + statements);
            }
            for (int at = 1; at < statements.size(); at++) {
                if (statements.get(at - 1).spelling().compareTo(statements.get(at).spelling()) >= 0) {
                    throw new IllegalArgumentException("statements are kept once, in the order of"
                            + " their keys: " + statements);
                }
            }
            if (weights.stream().anyMatch(weight -> weight < 1)) {
                throw new IllegalArgumentException("a statement counted is written at least once: "
                        + weights);
            }
            int all = weights.stream().mapToInt(Integer::intValue).sum();
            if (admitted.isEmpty() || admitted.size() > all) {
                throw new IllegalArgumentException("a count admitted at none or at every count is"
                        + " no count of statements: " + admitted);
            }
            for (int at = 0; at < admitted.size(); at++) {
                if (admitted.get(at) < 0 || admitted.get(at) > all
                        || (at > 0 && admitted.get(at - 1) >= admitted.get(at))) {
                    throw new IllegalArgumentException("the counts admitted rise, from nought to "
                            + all + ": " + admitted);
                }
            }
            List<Spelling> spelled = new ArrayList<>(2 * statements.size() + 1);
            spelled.add(Spelling.of("so many hold" + admitted + " of ["));
            for (int at = 0; at < statements.size(); at++) {
                spelled.add(Spelling.of((at == 0 ? "" : ", ") + weights.get(at) + "*"));
                spelled.add(statements.get(at).spelling());
            }
            spelled.add(Spelling.CLOSE);
            spelling = Spelling.joined(spelled);
            denial = new Denial();
        }

        /** How many the statements come to where every one of them holds. */
        public int weight() {
            return weights.stream().mapToInt(Integer::intValue).sum();
        }

        /**
         * A count of {@code statements}, each weighed as many times as {@code weights} says, being
         * one of {@code admitted} — with what the statements say of themselves taken out.
         *
         * <p>A statement that holds on every row adds its weight to every count, and one that fails
         * on every row adds none, so neither is counted: the counts admitted are the ones left once
         * the first are taken from them. Two statements written alike are one statement weighed
         * twice. What is left is the count again where it is a count, and otherwise what it comes
         * to for every row — a count admitted at none of the counts there are, or at every one,
         * which {@code SoManyHold} is not made for.
         *
         * @param admitted the counts admitted, rising; may reach past what the statements come to
         */
        public static Proposition counting(List<Proposition> statements, List<Integer> weights,
                                           List<Integer> admitted) {
            SortedMap<Spelling, Proposition> kept = new TreeMap<>();
            Map<Spelling, Integer> weighed = new HashMap<>();
            int always = 0;
            for (int at = 0; at < statements.size(); at++) {
                Proposition statement = statements.get(at);
                if (statement instanceof Always(boolean holds)) {
                    always += holds ? weights.get(at) : 0;
                    continue;
                }
                kept.putIfAbsent(statement.spelling(), statement);
                weighed.merge(statement.spelling(), weights.get(at), Integer::sum);
            }
            int all = weighed.values().stream().mapToInt(Integer::intValue).sum();
            List<Integer> counts = new ArrayList<>();
            for (int count : admitted) {
                int left = count - always;
                if (left >= 0 && left <= all) {
                    counts.add(left);
                }
            }
            if (counts.isEmpty()) {
                return new Always(false);
            }
            if (counts.size() == all + 1) {
                return new Always(true);
            }
            List<Integer> merged = kept.keySet().stream().map(weighed::get).toList();
            Boolean settled = settledByTheWeights(merged, counts);
            if (settled != null) {
                return new Always(settled);
            }
            return SharedPropositions.shared(new SoManyHold(List.copyOf(kept.values()), merged,
                    counts));
        }

        /**
         * What the weights alone say of a count admitted at {@code admitted}, whatever the
         * statements are: false where no set of them weighs a number it admits, true where every
         * set does, and null where some do and some do not.
         *
         * <p>Statements weighing two each come to an even number however they come out, so
         * admitting one of them is admitting nothing. A count like that is made — the denial of
         * one admitting every even number is — and is a fact of the model and not of any row.
         *
         * @param weights  how many times each statement was written
         * @param admitted the counts admitted
         */
        public static Boolean settledByTheWeights(List<Integer> weights, List<Integer> admitted) {
            int all = weights.stream().mapToInt(Integer::intValue).sum();
            boolean[] weighs = new boolean[all + 1];
            weighs[0] = true;
            for (int weight : weights) {
                for (int sum = all; sum >= weight; sum--) {
                    weighs[sum] |= weighs[sum - weight];
                }
            }
            boolean some = false;
            boolean other = false;
            for (int sum = 0; sum <= all; sum++) {
                if (weighs[sum]) {
                    if (admitted.contains(sum)) {
                        some = true;
                    } else {
                        other = true;
                    }
                }
            }
            return (some && other) ? null : some;
        }

        @Override
        public Proposition denied() {
            return denial.of(this, stated -> {
                List<Integer> others = new ArrayList<>();
                for (int count = 0; count <= stated.weight(); count++) {
                    if (Collections.binarySearch(stated.admitted, count) < 0) {
                        others.add(count);
                    }
                }
                return SharedPropositions.shared(
                        new SoManyHold(stated.statements, stated.weights, others));
            });
        }

        /** Which way a count comes out, as far as what each statement can come out as says. */
        public enum ComesOut {
            /** It holds however the statements come out. */
            HOLDING,
            /** It fails however the statements come out. */
            FAILING,
            /** Some way the statements come out holds it and some way fails it. */
            EITHER_WAY
        }

        /**
         * Which way this comes out, where each of {@link #statements} can hold as {@code mayHold}
         * says and fail as {@code mayFail} says, in the same order.
         *
         * <p>The counts the statements come to, each taken apart from the others, are every count
         * they do come to and maybe more: two statements that cannot hold together are counted
         * here as though they could. So it comes out one way only where every one of those counts
         * says so — never one way where the statements could bring it out the other.
         */
        public ComesOut comesOut(List<Boolean> mayHold, List<Boolean> mayFail) {
            boolean[] comesTo = new boolean[weight() + 1];
            comesTo[0] = true;
            for (int one = 0; one < statements.size(); one++) {
                int weighs = weights.get(one);
                boolean[] next = new boolean[comesTo.length];
                for (int count = 0; count < comesTo.length; count++) {
                    if (comesTo[count]) {
                        next[count] |= mayFail.get(one);
                        if (mayHold.get(one)) {
                            next[count + weighs] = true;
                        }
                    }
                }
                comesTo = next;
            }
            boolean holding = false;
            boolean failing = false;
            for (int count = 0; count < comesTo.length; count++) {
                if (comesTo[count]) {
                    if (Collections.binarySearch(admitted, count) >= 0) {
                        holding = true;
                    } else {
                        failing = true;
                    }
                }
            }
            return holding && failing ? ComesOut.EITHER_WAY
                    : holding ? ComesOut.HOLDING : ComesOut.FAILING;
        }

        /**
         * Some one of the choices of which statements hold that put the count where this admits it,
         * written out, with how many parts they come to — or none, where they are more than one
         * condition is read in ({@link CompositionBudget#READINGS_OF_ONE_CONDITION}) or written out
         * come to more parts than {@link CompositionBudget#PARTS_THE_CHOICES_OF_A_COUNT_COME_TO},
         * and which of the two.
         *
         * <p>What holds exactly where this does, for a reader that can read a disjunction of
         * conjunctions and not a count. Written out once for the count, and handed to a reader
         * only through {@link CountsWrittenOut}, which holds the reader to what every count it is
         * handed comes to together.
         */
        WhichOfThemHold.Written writtenForAReader() {
            return SharedPropositions.choices(this, this::writtenOutForAReader);
        }

        /** The choices written out no further than {@link #writtenForAReader} says, each time it
         *  is asked. */
        private WhichOfThemHold.Written writtenOutForAReader() {
            return WhichOfThemHold.of(this).written(CompositionBudget.READINGS_OF_ONE_CONDITION,
                    CompositionBudget.PARTS_THE_CHOICES_OF_A_COUNT_COME_TO);
        }
    }

    /**
     * What a condition states on one of the applications {@code each} is read on, each statement
     * kept once in one order, and one statement where every application states it.
     */
    static Proposition onAnApplication(List<Proposition> each) {
        SortedMap<Spelling, Proposition> kept = new TreeMap<>();
        each.forEach(one -> kept.putIfAbsent(one.spelling(), one));
        if (kept.isEmpty()) {
            throw new IllegalArgumentException("a condition is read on some application");
        }
        return kept.size() == 1 ? kept.firstEntry().getValue()
                : SharedPropositions.shared(new OnAnApplication(List.copyOf(kept.values())));
    }

    /**
     * Whether some part of {@code stated} is one nothing read. A count holds none
     * ({@link Quantity.HowManyMeet}), so a comparison is read through wherever it was made.
     */
    static boolean leavesSomethingUnread(Proposition stated) {
        return firstStopIn(stated) != null;
    }

    /** Why the first part of {@code stated} nothing read stopped, in the order its parts are
     *  kept, or null where every part was read. */
    static WhyUnread firstStopIn(Proposition stated) {
        return firstStops().read(stated).orElse(null);
    }

    /**
     * A reading of whether every part of a statement nothing read stopped for being past the parts
     * a step is concluded with ({@link WhyUnread.MorePartsThanAreConcluded}), which is so of a
     * statement that has no such part.
     *
     * <p>Asked of the statements of one concluding, so that each is read once however many
     * statements hold it.
     */
    static StatementReading<Boolean> stopsOnlyPastThePartsReading() {
        return StatementReading.over(Proposition::stopsOnlyPastThePartsAt);
    }

    private static Boolean stopsOnlyPastThePartsAt(Proposition stated,
                                                   StatementReading<Boolean> again) {
        return switch (stated) {
            case Unread unread -> unread.why() instanceof WhyUnread.MorePartsThanAreConcluded;
            case All _, Any _, OnAnApplication _, SoManyHold _, Some _, SomeReachable _,
                 WhereItAnswers _, OfTheWays _ -> {
                for (Proposition part : stated.partsHeld()) {
                    if (!again.read(part)) {
                        yield false;
                    }
                }
                yield true;
            }
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _ -> true;
        };
    }

    private static StatementReading<Optional<WhyUnread>> firstStops() {
        return StatementReading.over(Proposition::firstStopAt);
    }

    /**
     * Whether some relation of {@code stated} is over a number a call answers on a run
     * ({@link Quantity.OfACall}): a statement the runs place, which says nothing of where the
     * input has to stand, and so states less than one of the same condition read over the input.
     */
    public static boolean isOverWhatARunWorksOut(Proposition stated) {
        return StatementReading.<Boolean>over(Proposition::overWhatARunWorksOutAt).read(stated);
    }

    private static Boolean overWhatARunWorksOutAt(Proposition stated,
                                                  StatementReading<Boolean> again) {
        return switch (stated) {
            case Compared compared -> compared.relation() instanceof Relation.Affine affine
                    && affine.form().coefs().keySet().stream()
                            .anyMatch(Quantity.OfACall.class::isInstance);
            case All _, Any _, OnAnApplication _, SoManyHold _, Some _, SomeReachable _,
                 WhereItAnswers _, OfTheWays _ -> {
                for (Proposition part : stated.partsHeld()) {
                    if (again.read(part)) {
                        yield true;
                    }
                }
                yield false;
            }
            case Always _, Unread _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _ -> false;
        };
    }

    /** The figures counting how many times a condition is read that the parts of {@code stated}
     *  nothing read stopped at, each once, each part asked once however many ways there are down
     *  to it. */
    public static Set<Figure> figuresOfReadingsIn(Proposition stated) {
        Set<Figure> out = new LinkedHashSet<>();
        StatementReading.<Boolean>over((part, again) -> figuresAt(part, again, out)).read(stated);
        return Collections.unmodifiableSet(out);
    }

    /** Whether some part of {@code stated} stopped at such a figure, with each put into
     *  {@code into}. */
    private static Boolean figuresAt(Proposition stated, StatementReading<Boolean> again,
                                     Set<Figure> into) {
        return switch (stated) {
            case Unread unread -> unread.why().countsReadings()
                    && unread.why().figure().map(into::add).isPresent();
            case All _, Any _, OnAnApplication _, SoManyHold _, Some _, SomeReachable _,
                 WhereItAnswers _, OfTheWays _ -> {
                boolean stopped = false;
                for (Proposition part : stated.partsHeld()) {
                    stopped |= again.read(part);
                }
                yield stopped;
            }
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _ -> false;
        };
    }

    private static Optional<WhyUnread> firstStopAt(Proposition stated,
                                                   StatementReading<Optional<WhyUnread>> again) {
        return switch (stated) {
            case Unread unread -> Optional.of(unread.why());
            // Written out to be told: whether a number of some way cannot be held is not known of
            // the parts it is made of, and is found where the cases are.
            case All _, Any _, OnAnApplication _, SoManyHold _, Some _, SomeReachable _,
                 WhereItAnswers _, OfTheWays _ -> {
                for (Proposition part : stated.partsHeld()) {
                    Optional<WhyUnread> stop = again.read(part);
                    if (stop.isPresent()) {
                        yield stop;
                    }
                }
                yield Optional.empty();
            }
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _ -> Optional.empty();
        };
    }

    /** Why each part of {@code stated} nothing read stopped, in the order its parts are kept. */
    static List<WhyUnread> stopsIn(Proposition stated) {
        List<WhyUnread> out = new ArrayList<>();
        stopsIn(stated, out, firstStops());
        return List.copyOf(out);
    }

    /** Each stop in {@code stated} added to {@code into} in the order its parts are kept, a stop
     *  as often as the ways down to it: they are what the answer lists. A part that holds none is
     *  not gone down. */
    private static void stopsIn(Proposition stated, List<WhyUnread> into,
                                StatementReading<Optional<WhyUnread>> first) {
        if (first.read(stated).isEmpty()) {
            return;
        }
        if (stated instanceof Unread unread) {
            into.add(unread.why());
            return;
        }
        for (Proposition part : stated.partsHeld()) {
            stopsIn(part, into, first);
        }
    }

    /**
     * Whether {@code stated} says of some element that it is the last of those holding a value —
     * which a map filed from a list says of the entry under a key.
     */
    static boolean saysTheLastToHold(Proposition stated) {
        return StatementReading.<Boolean>over((each, again) ->
                each instanceof LastToHold || each.anyPart(again)).read(stated);
    }

    /**
     * Every statement inside this of which element is the last of those holding a value, in the
     * order they are met.
     *
     * <p>Each is a distinction of its own: a statement resting on two maps, each filed from a list,
     * rests on two orders, and reading one the other way round leaves the other as it is. A reader
     * that asks what an order decides asks it of one of these and not of the statement they are
     * parts of.
     */
    default List<LastToHold> lastsToHold() {
        return StatementReading.<List<LastToHold>>over((each, again) -> {
            if (each instanceof LastToHold last) {
                return List.of(last);
            }
            return each.foldParts(List.<LastToHold>of(), (so, more) -> more.isEmpty() ? so
                    : so.isEmpty() ? more : Stream.concat(so.stream(), more.stream()).toList(),
                    again);
        }).read(this);
    }

    /**
     * What it is for the entry {@code last} picks to be there: some element of the container, being
     * the last of its key and the one the key is looked up by. The quantifier nearest {@code last}
     * in {@code stated}, with what it says of an element cut down to those two parts.
     *
     * <p>A consequence of {@code stated} where it holds, and no rule's conclusion: it is what a
     * row has to be for the statement to look anything up at all, since a statement over an empty
     * container or an empty list of the things it looks up says nothing of any order. Each
     * quantifier around {@code last} is kept, so that every list the statement quantifies over
     * holds an element as well.
     *
     * <p>One order may be read in several places of {@code stated}, under the quantifiers of
     * different lists. The statement looks the entry up if it does so in any of them, so the
     * places are alternatives. Nothing where some place has no quantifier around {@code last}, or
     * what is left of it would quantify a container twice: an alternative left out would ask of a
     * row what the statement does not.
     */
    static Optional<Proposition> theEntryLookedUp(Proposition stated, LastToHold last) {
        List<List<Some>> places = new ArrayList<>();
        quantifiersAround(stated, last, List.of(), places);
        if (places.isEmpty()) {
            return Optional.empty();
        }
        List<Proposition> alternatives = new ArrayList<>();
        for (List<Some> chain : places) {
            Optional<Proposition> alternative = entryUnder(chain, last);
            if (alternative.isEmpty()) {
                return Optional.empty();
            }
            alternatives.add(alternative.get());
        }
        return Optional.of(any(alternatives));
    }

    /** {@link #theEntryLookedUp} for the place of {@code last} inside {@code chain}, which is the
     *  quantifiers around it, outermost first. */
    private static Optional<Proposition> entryUnder(List<Some> chain, LastToHold last) {
        if (chain.isEmpty()) {
            return Optional.empty();
        }
        Some around = chain.getLast();
        List<Proposition> parts = around.ofTheElement() instanceof All all
                ? all.parts() : List.of(around.ofTheElement());
        List<Proposition> kept = new ArrayList<>();
        for (Proposition part : parts) {
            if (part.equals(last) || (part instanceof SameValue same && same.holds())) {
                kept.add(part);
            }
        }
        if (kept.isEmpty() || Some.quantifiesOver(around.container(), all(kept))) {
            return Optional.empty();
        }
        Proposition built = new Some(around.container(), all(kept), true);
        for (int outer = chain.size() - 2; outer >= 0; outer--) {
            if (Some.quantifiesOver(chain.get(outer).container(), built)) {
                return Optional.empty();
            }
            built = new Some(chain.get(outer).container(), built, true);
        }
        return Optional.of(built);
    }

    /** Into {@code places}, the quantifiers {@code last} is inside of at each place it stands in
     *  {@code stated}, outermost first. */
    private static void quantifiersAround(Proposition stated, LastToHold last,
                                          List<Some> enclosing, List<List<Some>> places) {
        if (stated.equals(last)) {
            places.add(enclosing);
            return;
        }
        List<Some> here = enclosing;
        if (stated instanceof Some some) {
            here = new ArrayList<>(enclosing);
            here.add(some);
        }
        for (Proposition part : stated.partsHeld()) {
            quantifiersAround(part, last, here, places);
        }
    }

    /**
     * Whether {@code stated} is, or holds, a search from a node for some node below it meeting
     * something.
     */
    static boolean saysASearchReachesBelow(Proposition stated) {
        return StatementReading.<Boolean>over(Proposition::saysASearchReachesBelowAt)
                .read(stated);
    }

    private static boolean saysASearchReachesBelowAt(Proposition stated,
                                                     StatementReading<Boolean> again) {
        return switch (stated) {
            case SomeReachable _ -> true;
            case All _, Any _, OnAnApplication _, SoManyHold _, Some _, WhereItAnswers _,
                 OfTheWays _ -> stated.anyPart(again);
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, Unread _, Carried _, LastToHold _ -> false;
        };
    }

    /**
     * Whether some part of {@code stated} is about what a dependency answered, rather than about
     * the input alone.
     *
     * <p>A container a quantifier or a count is over is a part as much as what each element is
     * asked: an element of a list an answer holds is a place inside that answer whatever the
     * statement about it names.
     */
    static boolean aboutAnAnswer(Proposition stated) {
        return StatementReading.<Boolean>over(Proposition::aboutAnAnswerAt).read(stated);
    }

    private static boolean aboutAnAnswerAt(Proposition stated, StatementReading<Boolean> again) {
        return switch (stated) {
            case Always _, Unread _, Carried _ -> false;
            case LastToHold last -> last.container() instanceof DecisionSubject.AnAnswer;
            case Compared(Relation relation, boolean _, Spelling _, var _) -> switch (relation) {
                case Relation.Affine affine -> affine.form().coefs().keySet().stream()
                        .anyMatch(Proposition::anAnswerIn);
                case Relation.Ordered ordered -> anAnswerIn(ordered.term());
            };
            case Truth truth -> truth.of() instanceof DecisionSubject.AnAnswer;
            case InCases cases -> cases.of() instanceof DecisionSubject.AnAnswer;
            case Present present -> present.of() instanceof DecisionSubject.AnAnswer;
            // Of the input, and of no answer.
            case InTheStrings _ -> false;
            case SameValue same -> same.one() instanceof DecisionSubject.AnAnswer
                    || same.otherSubject() instanceof DecisionSubject.AnAnswer;
            case StringInside inside -> anAnswerIn(inside.inner()) || anAnswerIn(inside.outer());
            case All _, Any _, OnAnApplication _, SoManyHold _, SomeReachable _,
                 WhereItAnswers _, OfTheWays _ -> stated.anyPart(again);
            case Some some -> some.container() instanceof DecisionSubject.AnAnswer
                    || some.anyPart(again);
        };
    }

    /** Whether {@code quantity} is about what a dependency answered: a number of an answer, or a
     *  number over a container an answer holds or over elements asked something of one. */
    static boolean anAnswerIn(Quantity quantity) {
        return switch (quantity) {
            case DecisionAtom.OfAnAnswer _, DecisionAtom.TakenOfAnAnswer _,
                 DecisionAtom.ComputedOverAnAnswer _ -> true;
            case DecisionAtom.OfTheInput _, Quantity.OfABinding _, Quantity.OfACall _,
                 Quantity.CodePointsOfAPiece _, Quantity.RemainderOfADividend _,
                 Quantity.RemainderByAnInput _, Quantity.ProductOfTwo _,
                 Quantity.WhatAnOperationAnswers _, Quantity.HowManyCarried _,
                 Quantity.APieceOf _, Quantity.ThePieceAt _, Quantity.IsAmongThePieces _,
                 Quantity.TheKeptTotal _ -> false;
            case Quantity.HowManyMeet count -> count.container() instanceof DecisionSubject.AnAnswer
                    || aboutAnAnswer(count.ofTheElement());
            case Quantity.HowManyMeetAcross count ->
                    count.container() instanceof DecisionSubject.AnAnswer
                            || aboutAnAnswer(count.ofTheElement());
            case Quantity.HowManyHold held -> held.each().stream()
                    .anyMatch(Proposition::aboutAnAnswer);
            case Quantity.HowManyDifferent different ->
                    different.container() instanceof DecisionSubject.AnAnswer
                            || different.ofTheElement().where() instanceof DecisionSubject.AnAnswer;
            case Quantity.HowManyDifferentMeet different ->
                    different.container() instanceof DecisionSubject.AnAnswer
                            || different.ofTheElement().where()
                                    instanceof DecisionSubject.AnAnswer
                            || aboutAnAnswer(different.meeting().statement());
            case Quantity.HowManyDifferentAcross across ->
                    across.container() instanceof DecisionSubject.AnAnswer
                            || across.ofTheOccurrence() instanceof DecisionSubject.AnAnswer;
            case Quantity.HowManyDifferentBelow _ -> false;
            case Quantity.SumOver sum -> sum.container() instanceof DecisionSubject.AnAnswer
                    || anAnswerIn(sum.ofTheElement());
        };
    }

    /**
     * {@code relation} held or failing as {@code holds}, written as what it comes to where it holds
     * counts of elements against nought ({@link #ofCounts}), or, where it holds a count of
     * statements about values written out, as which of them hold ({@link WhichOfThemHold#stated}).
     */
    static Proposition compared(Relation relation, boolean holds) {
        Proposition counted = ofCounts(relation);
        if (counted == null) {
            WhichOfThemHold choosing = WhichOfThemHold.of(relation);
            if (choosing != null) {
                counted = choosing.stated();
            }
        }
        Proposition held = counted != null ? counted : new Compared(relation, true);
        return holds ? held : held.denied();
    }

    /**
     * What a relation over counts of elements meeting something, each weighed above nought, says,
     * where that is whether some element of one of them meets what it counts, or the same whatever
     * is counted — or null where it says how many.
     *
     * <p>A count is never fewer than none and comes to none exactly where no element meets what is
     * counted. So {@code count >= 1}, {@code count > 0} and {@code count /= 0} are some element
     * meeting it, {@code count == 0} and {@code count < 1} none doing so, and {@code count >= 0}
     * every row: one statement each, made one proposition whichever was written, and the same one
     * the element that witnesses a filter's answer holding something is read as. A relation that
     * says how many beyond that — exactly one, two or more — is kept as the relation.
     *
     * <p>A sum of counts weighed above nought is above nought exactly where one of them is, and is
     * then at least the least weight. So it held at or past nought and no further than that weight
     * is some element of one of them meeting what it counts — {@code #xs + #ys >= 1} is one of xs
     * or one of ys — and held to nought is none of them doing so. A weight below nought would let
     * one count make up for another, and the relation is kept.
     */
    private static Proposition ofCounts(Relation relation) {
        if (!(relation instanceof Relation.Affine(LinearForm<Quantity> form, Rel rel))
                || form.coefs().isEmpty()) {
            return null;
        }
        ExactRatio least = null;
        for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
            if (!(each.getKey() instanceof Quantity.HowManyMeet) || each.getValue().signum() <= 0) {
                return null;
            }
            least = least == null || each.getValue().compareTo(least) < 0 ? each.getValue() : least;
        }
        // Σ a·count + k rel 0 with every a positive, in steps of the least a: Σ (a/least)·count
        // rel t, which is nought or one step and more wherever it is above nought.
        ExactAnswer<ExactRatio> at = form.constant().negated().dividedBy(least);
        if (!(at instanceof ExactAnswer.Held<ExactRatio>(ExactRatio t))) {
            return null;
        }
        int againstNought = t.signum();
        boolean atMostOne = t.compareTo(ExactRatio.ONE) <= 0;
        boolean belowOne = t.compareTo(ExactRatio.ONE) < 0;
        return switch (rel) {
            case GE -> againstNought <= 0 ? new Always(true) : atMostOne ? someMeets(form) : null;
            case GT -> againstNought < 0 ? new Always(true)
                    : belowOne ? someMeets(form) : null;
            case EQ -> againstNought < 0 || (!t.isWhole() && inWholeSteps(form, least))
                    ? new Always(false)
                    : againstNought == 0 ? someMeets(form).denied() : null;
            case LE, LT, NE -> throw new IllegalStateException(
                    "a relation is written under the canonical one of it and its denial");
        };
    }

    /**
     * Whether {@code relation} is counts held against nought, which is written as whether some
     * element of one of them meets what it counts, or the same whatever is counted ({@link
     * #ofCounts}) — so that no relation of its own is left.
     */
    public static boolean comesToWhetherAnyMeets(Relation relation) {
        return ofCounts(relation) != null;
    }

    /** Some element of one of the containers {@code counts} counts meeting what it counts. */
    private static Proposition someMeets(LinearForm<Quantity> counts) {
        List<Proposition> meeting = new ArrayList<>(counts.coefs().size());
        for (Quantity count : counts.coefs().keySet()) {
            if (count instanceof Quantity.HowManyMeet meets) {
                meeting.add(meets.someMeets());
            }
        }
        return any(meeting);
    }

    /**
     * Whether every weight {@code counts} has is a whole number of {@code step}s, so that the sum
     * comes only to whole steps: two of each, held equal to three, is never.
     */
    private static boolean inWholeSteps(LinearForm<Quantity> counts, ExactRatio step) {
        return counts.coefs().values().stream().allMatch(weight ->
                weight.dividedBy(step) instanceof ExactAnswer.Held<ExactRatio>(ExactRatio steps)
                        && steps.isWhole());
    }

    /**
     * Every one of {@code parts} holding: what holds of all of them, with a part that always holds
     * left out, one that never does settling it, and each part kept once in one order.
     */
    static Proposition all(List<Proposition> parts) {
        return joined(parts, true);
    }

    /**
     * {@code states} read only where {@code answers} holds — {@code states} itself where it answers
     * on every row.
     */
    static Proposition whereItAnswers(Proposition answers, Proposition states) {
        if (answers instanceof Always(boolean everywhere) && everywhere) {
            return states;
        }
        // Where it answers is one region however many operations it was said of.
        return states instanceof WhereItAnswers(Proposition inner, Proposition stated, Spelling _)
                ? new WhereItAnswers(all(List.of(answers, inner)), stated)
                : new WhereItAnswers(answers, states);
    }

    /**
     * What a statement read through an operation no run gets past comes to: it answers on no row,
     * so it holds on none and fails on none, and its denial is the same. Not {@code Always(false)},
     * which fails on every row, and not an arm no run takes ({@link Derivation.NoRunTakesIt}),
     * where no run arrives: here a run arrives and the operation stops it.
     */
    static Proposition answersNowhere() {
        return new WhereItAnswers(new Always(false), new Always(false));
    }

    /** Whether {@code stated} answers on no row ({@link #answersNowhere}). */
    static boolean answersNowhere(Proposition stated) {
        return stated instanceof WhereItAnswers(Proposition answers, Proposition _, Spelling _)
                && answers instanceof Always(boolean everywhere) && !everywhere;
    }

    /**
     * The rows {@code stated} answers on, or null where it answers on every row: where each
     * operation a part of it is read through answers ({@link WhereItAnswers}), and past that, where
     * the parts that do answer decide it without the ones that do not.
     *
     * <p>Read off what the parts state and nothing else. Which part a run works out first is not in
     * a statement, so where that decides whether a run stops, it was said where the statement was
     * made ({@link #afterIt}).
     */
    static Proposition answeredWhere(Proposition stated) {
        if (!holdsAnAnswering(stated)) {
            return null;
        }
        if (stated instanceof WhereItAnswers(Proposition answers, Proposition states, Spelling _)) {
            Proposition inside = answeredWhere(states);
            return inside == null ? answers : all(List.of(answers, inside));
        }
        return any(List.of(stated, stated.denied()));
    }

    /**
     * The two positions of the input {@code stated} says hold one value, or null where it says
     * anything else.
     *
     * <p>Said two ways and read as one: {@link SameValue} of two positions, and the difference of
     * two positions held at nought ({@link Compared}), which is how a statement that two ordered
     * values are one is stated once a count is made of it.
     */
    public static List<TermPath> positionsHeldEqual(Proposition stated) {
        if (stated instanceof SameValue(DecisionSubject one, Operand<DecisionSubject> other,
                boolean holds, var _)) {
            return holds && one instanceof DecisionSubject.AnInput(TermPath at, var _)
                    && other instanceof Operand.At<DecisionSubject>(
                            DecisionSubject.AnInput(TermPath alsoAt, var _))
                    ? List.of(at, alsoAt) : null;
        }
        if (!(stated instanceof Compared(Relation relation, boolean holds, var _, var _))
                || !holds
                || !(relation instanceof Relation.Affine(LinearForm<Quantity> form, Rel rel))
                || rel != Rel.EQ || form.constant().signum() != 0 || form.coefs().size() != 2) {
            return null;
        }
        List<TermPath> positions = new ArrayList<>();
        List<ExactRatio> weights = new ArrayList<>();
        for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
            if (!(each.getKey() instanceof DecisionAtom.OfTheInput(
                    NumericTerm.ValueOf(TermPath position), var _))) {
                return null;
            }
            positions.add(position);
            weights.add(each.getValue());
        }
        // One minus the other, whichever way round.
        return weights.get(0).negated().compareTo(weights.get(1)) == 0
                && (weights.get(0).compareTo(ExactRatio.ONE) == 0
                        || weights.get(1).compareTo(ExactRatio.ONE) == 0) ? positions : null;
    }

    /**
     * Whether {@code stated} answers nothing on some rows: some part of it is read through an
     * operation that answers only on some ({@link WhereItAnswers}).
     */
    public static boolean mayAnswerNothing(Proposition stated) {
        return holdsAnAnswering(stated);
    }

    /**
     * The rows {@code stated} answers on, as a statement holding or failing on every row — or null
     * where it answers on every row ({@link #answeredWhere}, said with nothing in it that answers
     * nothing anywhere).
     *
     * <p>What a quantifier, a count or the way to an application is made of: each of those is of
     * statements every row answers, and {@link #answeredWhere} keeps a statement and its denial side
     * by side where the part that may answer nothing stands inside it.
     */
    public static Proposition whereItAnswersAtAll(Proposition stated) {
        return StatementReading.<Optional<Proposition>>over(Proposition::answeredAtAllAt)
                .read(stated).orElse(null);
    }

    private static Optional<Proposition> answeredAtAllAt(
            Proposition stated, StatementReading<Optional<Proposition>> again) {
        if (!holdsAnAnswering(stated)) {
            return Optional.empty();
        }
        // Where it answers may be written as a part and its denial side by side, which holds
        // where the part answers either way.
        if (stated instanceof WhereItAnswers(Proposition answers, Proposition states, Spelling _)) {
            Optional<Proposition> inside = again.read(states);
            return Optional.of(inside.isEmpty() ? whereItHolds(answers)
                    : all(List.of(whereItHolds(answers), inside.get())));
        }
        return Optional.of(any(List.of(whereItHolds(stated), whereItHolds(stated.denied()))));
    }

    /**
     * Where {@code stated} holds, as a statement holding or failing on every row: on the rows it
     * answers on and comes out holding, and on no other. A part read through an operation that
     * answers nothing on some rows holds where the operation answers and the part holds there.
     *
     * <p>The rows it fails on are {@code whereItHolds(stated.denied())}, and the two together are
     * the rows it answers on — never every row, where something in it answers nothing.
     */
    public static Proposition whereItHolds(Proposition stated) {
        return StatementReading.<Proposition>over(Proposition::whereItHoldsAt).read(stated);
    }

    private static Proposition whereItHoldsAt(Proposition stated,
                                              StatementReading<Proposition> again) {
        if (!holdsAnAnswering(stated)) {
            return stated;
        }
        return switch (stated) {
            case WhereItAnswers(Proposition answers, Proposition states, Spelling _) ->
                    all(List.of(again.read(answers), again.read(states)));
            case All _, Any _, OnAnApplication _ -> stated.withEachPart(again);
            case OfTheWays ways -> again.read(ways.written());
            // What one of these holds of is read on every row, by its constructor.
            case SoManyHold _, Some _, SomeReachable _ -> throw new IllegalStateException(
                    "a count or a quantifier is of statements answering on every row: " + stated);
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _, Unread _ -> stated;
        };
    }

    /** Whether some part of {@code stated} answers only where an operation does. */
    private static boolean holdsAnAnswering(Proposition stated) {
        return StatementReading.<Boolean>over(Proposition::holdsAnAnsweringAt).read(stated);
    }

    private static boolean holdsAnAnsweringAt(Proposition stated,
                                              StatementReading<Boolean> again) {
        return switch (stated) {
            case WhereItAnswers _ -> true;
            // What one of these holds answers on every row, which its constructor saw to, so
            // nothing under it is walked again for each one it stands inside.
            case Some _, SoManyHold _, SomeReachable _ -> false;
            case All _, Any _, OnAnApplication _, OfTheWays _ -> stated.anyPart(again);
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _, Unread _ -> false;
        };
    }

    /**
     * Whether the denial of {@code stated} holds on every row it fails, and on no row it holds:
     * whether the two are the two cases of one statement, as a condition and its denial are where
     * {@code c || !c} holds and {@code c && !c} does not.
     *
     * <p>Not every statement and its denial are. What is read through an operation that answers
     * only on some rows ({@link WhereItAnswers}) holds nowhere it answers nothing, and neither does
     * its denial. What a condition states on the applications of a closure ({@link
     * OnAnApplication}) holds where some application's statement does and is denied where some
     * application's denial is, so on two applications that differ both hold. And of a part nothing
     * read ({@link Unread}) nothing is known, that among the rest. A quantifier, a count and a
     * search are of statements every row answers, which their constructors saw to, and say on
     * each row how many elements or nodes meet them: a number, holding or failing.
     */
    static boolean deniedWhereverItFails(Proposition stated) {
        return StatementReading.<Boolean>over(Proposition::deniedWhereverItFailsAt).read(stated);
    }

    private static boolean deniedWhereverItFailsAt(Proposition stated,
                                                   StatementReading<Boolean> again) {
        return switch (stated) {
            case WhereItAnswers _, OnAnApplication _, Unread _ -> false;
            case All _, Any _ -> stated.everyPart(again);
            case OfTheWays ways -> again.read(ways.written());
            case Always _, Compared _, Truth _, InCases _, Present _, InTheStrings _,
                 SameValue _, StringInside _, LastToHold _, Carried _, Some _, SoManyHold _,
                 SomeReachable _ -> true;
        };
    }

    /**
     * {@code then}, read where {@code first} answers: what a run that works {@code first} out before
     * anything {@code then} reads comes to. Where {@code first} stops, the run stops there, whatever
     * the rest would have decided — which is what a statement of both parts side by side cannot
     * say, since a part that fails decides it there.
     */
    static Proposition afterIt(Proposition first, Proposition then) {
        Proposition answered = answeredWhere(first);
        return answered == null ? then : whereItAnswers(answered, then);
    }

    /** Some one of {@code parts} holding, the same way round. */
    static Proposition any(List<Proposition> parts) {
        return joined(parts, false);
    }

    /**
     * Whether {@code one} is some element of a container meeting something, beside a part of
     * {@code joined} saying the container holds something — or, joined by "and", whether it is no
     * element meeting it beside one saying the container holds nothing.
     *
     * <p>Some element meeting anything holds only where there is an element, so beside the
     * container holding something it adds nothing to an "or", and no element meeting it adds
     * nothing to an "and" beside the container holding nothing. Kept, a condition comes out two
     * ways by how it was spelt: {@code List.any(v -> true || v > 0, xs)} is the container holding
     * something, and so is {@code !List.isEmpty(xs) || List.any(v -> v > 0, xs)}.
     */
    private static boolean saidByAContainerHolding(Proposition one, List<Proposition> joined,
                                                   boolean every) {
        if (!(one instanceof Some(DecisionSubject container, Proposition _, boolean holds,
                Spelling _)) || holds == every) {
            return false;
        }
        for (Proposition other : joined) {
            if (holdsSomething(every ? other.denied() : other, container)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code stated} is that {@code container} holds something: how many it holds, as it
     *  stands, above nought. */
    private static boolean holdsSomething(Proposition stated, DecisionSubject container) {
        if (!(stated instanceof Compared(Relation.Affine(LinearForm<Quantity> form, Rel rel),
                        boolean holds, Spelling _, var _))
                || !holds || rel != Rel.GT || form.constant().signum() != 0
                || form.coefs().size() != 1
                || form.coefs().values().iterator().next().signum() <= 0) {
            return false;
        }
        return switch (form.coefs().keySet().iterator().next()) {
            case DecisionAtom.OfTheInput(NumericTerm.TakenOf size, var _) ->
                    container instanceof DecisionSubject.AnInput(TermPath at, var _)
                            && size.position().equals(at)
                            && size.transformation() == ValueTransformation.NONE
                            && countsWhatItHolds(size.operation(), size.arguments());
            case DecisionAtom.TakenOfAnAnswer size -> size.of().equals(container)
                    && countsWhatItHolds(size.operation(), size.arguments());
            default -> false;
        };
    }

    /** Whether {@code operation}, given {@code arguments} beside the value, takes how many the
     *  value holds. */
    private static boolean countsWhatItHolds(ValueName.Stdlib operation,
                                             TakenArguments arguments) {
        return arguments.equals(TakenArguments.NONE)
                && DefaultBoundOperationFacts.get().takenAs(operation, arguments)
                        instanceof TakenAs.HowManyItHolds;
    }

    private static Proposition joined(List<Proposition> parts, boolean every) {
        // In the order of their spellings, a part whose spelling is already kept left out.
        List<Proposition> kept = new ArrayList<>();
        for (Proposition part : parts) {
            List<Proposition> flat = switch (part) {
                case All all when every -> all.parts();
                case Any any when !every -> any.parts();
                default -> List.of(part);
            };
            for (Proposition one : flat) {
                if (one instanceof Always(boolean holds)) {
                    if (holds != every) {
                        return one;
                    }
                    continue;
                }
                keptInOrder(kept, one);
            }
        }
        if (kept.size() > 1 && kept.stream().anyMatch(Some.class::isInstance)) {
            List<Proposition> joinedAsKept = List.copyOf(kept);
            kept.removeIf(one -> saidByAContainerHolding(one, joinedAsKept, every));
        }
        if (every && kept.size() > 1) {
            Proposition byCases = byTheCases(List.copyOf(kept));
            if (byCases != null) {
                return byCases;
            }
        }
        return switch (kept.size()) {
            case 0 -> new Always(every);
            case 1 -> kept.getFirst();
            default -> SharedPropositions.shared(every ? new All(List.copyOf(kept))
                    : new Any(List.copyOf(kept)));
        };
    }

    /**
     * {@code one} put among {@code kept}, which is in the order of its spellings with no two
     * spelled alike, where its spelling puts it — left out where one spelled alike is kept.
     *
     * <p>Asked of the last first. Parts are mostly handed over in that order already — the parts of
     * a conjunction this made, put through something that changes a few of them, or with one more
     * beside them — and a part that goes after every one kept is placed by one comparison, where a
     * search from the middle would take as many as the halvings. A part that does not is searched
     * for.
     */
    private static void keptInOrder(List<Proposition> kept, Proposition one) {
        Spelling spelled = one.spelling();
        int last = kept.size() - 1;
        int afterLast = last < 0 ? 1 : spelled.compareTo(kept.get(last).spelling());
        if (afterLast > 0) {
            kept.add(one);
            return;
        }
        if (afterLast == 0) {
            return;
        }
        int low = 0;
        int high = last - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int against = spelled.compareTo(kept.get(middle).spelling());
            if (against == 0) {
                return;
            }
            if (against > 0) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        kept.add(low, one);
    }
}
