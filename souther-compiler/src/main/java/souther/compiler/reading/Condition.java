package souther.compiler.reading;

import souther.compiler.core.Core;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.coverage.ArmOccurrence;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Relation;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumberSpace;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.partition.WhatTheDeclarationsLeave;
import souther.compiler.types.ResolvedCase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * One decision of a body coming out one way, said in terms of the input it is about.
 *
 * <p>Not the arm. A condition stops as soon as it is settled, so under {@code A && B} the arm taken
 * when the condition fails is reached both by a value that made {@code B} false and by one that
 * never evaluated {@code B} — an arm cannot say which comparison came out which way. What a row is
 * steered by is the comparison, so that is what is kept, on the id the comparison already has.
 */
public sealed interface Condition {

    /**
     * Whether no run settles both this and {@code other}.
     *
     * <p>Asked of the condition and answered by what it means, so that a reader holding two of them
     * never compares how they are held. Two conditions that may both hold are no contradiction
     * however differently they are written, and a path read as contradicting itself is a path the
     * body has thrown away.
     */
    boolean excludes(Condition other);

    /** The finalizer of a 32-bit murmur hash: every bit of the input moves every bit of the output. */
    static int mixed(int h) {
        int x = h;
        x ^= x >>> 16;
        x *= 0x85ebca6b;
        x ^= x >>> 13;
        x *= 0xc2b2ae35;
        x ^= x >>> 16;
        return x;
    }

    /**
     * That the value at a position is one of a set of cases of its union.
     *
     * <p>A set and held as one: the cases are kept once each and in the one order a set of them is
     * written in, so two arms admitting the same cases are the same condition whichever order they
     * name them in.
     *
     * @param names which cases, as the model spells them: the leaves of the union, and so several
     *              where the arm is written for several or for a case that is itself a union, since
     *              what the arm admits is each value it can be
     */
    record Case(TermPath at, List<String> names) implements Condition {

        public Case {
            names = names.stream().distinct().sorted().toList();
            if (names.isEmpty()) {
                throw new IllegalArgumentException("an arm at " + at + " answers for no case");
            }
        }

        /**
         * The case {@code arm} is of the value at {@code at}.
         *
         * <p>The leaves the arm reaches and not the names it is written with. A case that is itself
         * a sum stands for the leaves under it, and those are what a value at the position is; read
         * by the written name, an arm for such a case admitted none of them.
         */
        public static Case of(TermPath at, Core.Case arm) {
            List<String> names = new ArrayList<>();
            for (ResolvedCase each : arm.pattern().cases()) {
                if (each.atoms().isEmpty()) {
                    names.add(each.name().name());
                } else {
                    each.atoms().forEach(atom -> names.add(atom.name()));
                }
            }
            return new Case(at, names);
        }

        /**
         * Whether the value can be in both sets, which is where they share a case. A value is one
         * case, so two sets with none in common are one way and another of the same decision.
         */
        @Override
        public boolean excludes(Condition other) {
            return other instanceof Case that && that.at.equals(at)
                    && Collections.disjoint(that.names, names);
        }

        /** The cases as one word, which is how a document and a person are shown them. */
        public String spelled() {
            return String.join("|", names);
        }

        @Override
        public String toString() {
            return at + "=" + spelled();
        }
    }

    /**
     * A comparison in the body coming out one way.
     *
     * <p><b>Said of the number it compares and not of the location that number is read from.</b>
     * Two numbers taken of one location — which hour of a time it is and which minute — are two
     * things to steer a row by and one path, so a reader given the path has to pick between them
     * and has nothing to pick with.
     *
     * @param at       which number, which is a location's own content or something taken of it
     * @param statedAt which construct stated the comparison, in which place in the tree that runs —
     *                 a comparison the author wrote, or an application of an operation that means
     *                 one. What tells one decision from another, and what a rule's line is filed
     *                 under too. The materialisation and not the construct of the model it is one
     *                 of: an operation that evaluates a closure it was handed twice compares two
     *                 values, so the two coming out different ways is a row doing two things and not
     *                 a row contradicting itself. Read as one, a path the body has would be thrown
     *                 away.
     *                 <p>The occurrence and not the number it is instrumented under — the number is
     *                 how a run is recorded and is no part of what this decision is
     * @param visit    which of a run's visits to the comparison this is the decision on, where the
     *                 comparison stands in a closure applied to each element of a list written out:
     *                 the same construct is then one decision per application, about that
     *                 application's own number, and two of them coming out different ways is a row
     *                 doing two things. Which application a visit is, is the reading's to have
     *                 shown and is not said here. Empty where the comparison is visited once
     * @param held     the way it came out
     * @param states   what coming out {@code held} states of the input's numbers, as the one
     *                 statement of the comparison its lines are drawn from has it
     *                 ({@link Stated#of}); empty where that is no one relation over them. It says
     *                 nothing {@code statedAt}, {@code visit} and {@code held} do not already
     *                 decide
     * @param reads    every place of the input the comparison is about, of which {@code at} is one
     *                 number: a comparison of two positions, or of a sum of several, is a decision
     *                 on each of them. Empty where it reads something that is no place. The others
     *                 decide this too
     */
    record Side(NumericTerm at, ConstructOccurrence statedAt, OptionalInt visit, boolean held,
                Optional<Stated> states, Optional<List<TermPath>> reads) implements Condition {

        public Side {
            reads = reads.map(List::copyOf);
            Objects.requireNonNull(visit, "a comparison is decided on some visit, or on the one");
            Objects.requireNonNull(states, "a comparison states a relation or says it states none");
        }

        /**
         * The decision that the comparison at {@code statedAt} came out {@code held}, off
         * {@code statement}, what it states; or empty where that is about no number of the input.
         *
         * @param written  the number one side of the comparison is, or null where neither is one
         * @param declared what each number is ordered by
         */
        static Optional<Side> of(Proposition statement, NumericTerm written,
                                 ConstructOccurrence statedAt, OptionalInt visit, boolean held,
                                 Quantities declared) {
            NumericTerm at = numberOf(statement, written);
            return at == null ? Optional.empty() : Optional.of(new Side(at, statedAt, visit, held,
                    Stated.of(statement, at, held, declared),
                    PositionsAStatementReads.everyPlaceOf(statement)));
        }

        /**
         * The number a decision of {@code statement} is said of: one the statement is over, and the
         * one {@code written} on a side of the comparison where it is over several of them. Where it
         * is no relation over numbers, the one written.
         */
        private static NumericTerm numberOf(Proposition statement, NumericTerm written) {
            if (!(statement.withTheValuesItHoldsCompared()
                    instanceof Proposition.Compared stated)) {
                return written;
            }
            return switch (stated.relation()) {
                case Relation.Ordered(DecisionAtom.OfTheInput(NumericTerm term, _), _, _) -> term;
                case Relation.Ordered _ -> written;
                case Relation.Affine(var form, _) -> {
                    LinearForm<NumericTerm> sum = WhatTheDeclarationsLeave.ofTheInput(form);
                    yield sum == null || (written != null && sum.coefs().containsKey(written))
                            ? written
                            : sum.coefs().keySet().stream().min(NumericTerm.inOneOrder())
                                    .orElse(written);
                }
            };
        }

        /**
         * What a comparison coming out one way states of the input's numbers.
         *
         * <p>What a reader needs to ask whether coming out one way is open to a value at all, and
         * whether decisions can be made together. Two comparisons of two positions with each other
         * are about no class of either, so the classes of the input cannot say that {@code x == y}
         * and {@code x > y} leave nothing; the relations they state can.
         *
         * <p>With how each number it is over is ordered, since a gap whole numbers leave empty is
         * one decimals fill.
         */
        public sealed interface Stated {

            /** The decision's own number stands in {@code rel} to {@code place} on its order. */
            record AtAPlace(Place place, Rel rel, Map<NumericTerm, NumberSpace> orders)
                    implements Stated {}

            /** A sum of the input's numbers stands in {@code rel} to nought, and is not the
             *  decision's own number held against a place of its order. */
            record OfASum(LinearForm<NumericTerm> sum, Rel rel,
                          Map<NumericTerm, NumberSpace> orders) implements Stated {}

            /**
             * What {@code comparison}, the statement of a comparison of {@code number}, states
             * where it comes out {@code held}: empty where it is no one relation over the input's
             * numbers.
             *
             * <p>Off the statement and never off the two sides. A line is drawn where the
             * statement puts it, so the place a decision is held against is the place of the
             * line it is the reading of, however the other side was written.
             *
             * @param declared what each number is ordered by
             */
            static Optional<Stated> of(Proposition comparison, NumericTerm number, boolean held,
                                       Quantities declared) {
                if (!(comparison.withTheValuesItHoldsCompared()
                        instanceof Proposition.Compared stated)) {
                    return Optional.empty();
                }
                Rel rel = stated.relation().proposition().whenHolding(stated.holds() == held);
                return switch (stated.relation()) {
                    case Relation.Ordered(DecisionAtom.OfTheInput(NumericTerm term, _), Place at, _)
                            when term.equals(number) ->
                            Optional.of(new AtAPlace(at, rel, ordersOf(Set.of(term), declared)));
                    case Relation.Ordered _ -> Optional.empty();
                    case Relation.Affine(var form, _) ->
                            Optional.ofNullable(WhatTheDeclarationsLeave.ofTheInput(form))
                                    .map(sum -> ofASum(sum, number, rel,
                                            ordersOf(sum.coefs().keySet(), declared)));
                };
            }

            private static Map<NumericTerm, NumberSpace> ordersOf(Set<NumericTerm> numbers,
                                                                  Quantities declared) {
                Map<NumericTerm, NumberSpace> out = new HashMap<>();
                for (NumericTerm each : numbers) {
                    TermOrders on = declared.ordersOf(each);
                    // Values that fill where nothing says how they lie, which leaves more.
                    out.put(each, on == null || on.answered() == null
                            ? NumberSpace.spacedOnly(Granularity.DENSE) : on.answered().space());
                }
                return Collections.unmodifiableMap(out);
            }

            private static Stated ofASum(LinearForm<NumericTerm> sum, NumericTerm number, Rel rel,
                                         Map<NumericTerm, NumberSpace> orders) {
                if (number.equals(sum.loneAtom())
                        && sum.weighingOne(number, rel).orNull() instanceof LinearForm.Stated<
                                NumericTerm>(var alone, Rel turned)
                        && placeOnItsOrder(alone.constant().negated(), turned,
                                orders.get(number).spacing()) instanceof Count place) {
                    return new AtAPlace(place, turned, orders);
                }
                return new OfASum(sum, rel, orders);
            }

            /**
             * The place a number standing in {@code rel} to {@code at} is held against: {@code at},
             * or, where the number is whole and {@code at} is not, the whole number beside it that
             * the relation says the same of, which is where the line stands ({@code n > 1 / 3} is
             * {@code n > 0}). Null where there is none: no whole number is a third, and no decimal
             * writes one.
             */
            private static Count placeOnItsOrder(ExactRatio at, Rel rel, Granularity spacing) {
                ExactAnswer<ExactRatio> beside =
                        spacing == Granularity.DENSE || at.wholeOrNull() != null
                                ? ExactAnswer.held(at)
                        : switch (rel) {
                            case GT, LE -> at.floor().map(ExactRatio::of);
                            case LT, GE -> at.ceiling().map(ExactRatio::of);
                            case EQ, NE -> ExactAnswer.held(at);
                        };
                Optional<Count> written = beside.flatMap(Count::written).orNull();
                return written == null ? null : written.orElse(null);
            }
        }

        /** The place of its order this holds the number against, where it holds it against one. */
        public Optional<Place> place() {
            return states.orElse(null) instanceof Stated.AtAPlace held
                    ? Optional.of(held.place()) : Optional.empty();
        }

        /**
         * {@code left} with what this states taken in: as it was where the number is held against a
         * place on an order that counts nothing, which no sum is written on, or where the
         * comparison states nothing.
         */
        public NumericDomain<NumericTerm> takenInto(NumericDomain<NumericTerm> left) {
            return switch (states.orElse(null)) {
                case Stated.OfASum(var sum, var rel, var orders) -> left.assume(sum, rel, orders);
                case Stated.AtAPlace(Count count, var rel, var orders) -> left.assume(
                        LinearForm.atomMinusConstant(at, count.exactly()), rel, orders);
                case Stated.AtAPlace _ -> left;
                case null -> left;
            };
        }

        /**
         * Spread over the whole of an int.
         *
         * <p>The decisions of one comparison in a closure applied to each element of a list differ
         * only in the visit and in the way it came out. Hashed as the fields are, those two enter
         * the hash linearly, and a set of such decisions — which hashes to the sum of its members —
         * then depends only on how many of them held: the combinations of a group fall into as many
         * buckets as there are counts, and a lookup among thousands of them compares deep values
         * against all the others in its bucket.
         *
         * <p>Without what it states and reads, which the others decide.
         */
        @Override
        public int hashCode() {
            return mixed(Objects.hash(at, statedAt, visit, held));
        }

        /** The same comparison coming out the other way. */
        @Override
        public boolean excludes(Condition other) {
            return other instanceof Side that && that.statedAt.equals(statedAt)
                    && that.visit.equals(visit) && that.held != held;
        }

        @Override
        public String toString() {
            return at + (held ? " holds" : " fails") + " at " + statedAt
                    + (visit.isPresent() ? " on visit " + visit.getAsInt() : "");
        }
    }

    /**
     * A fork coming out one way, where the reading could not say which input position it is about.
     *
     * <p>Still two outcomes and not one. What the position is decides whether a row can be steered
     * into this outcome; whether the outcomes are two is decided by the fork having two arms, and
     * running them together would report a factor the body has as one it does not.
     *
     * <p>Nothing can place one of these at a class of a position, so a group made of one is not a
     * group anything offers. That it is here at all is what says so: the walk found a decision it
     * could not name, and a reading that left it out instead would offer the group with one of the
     * ways it can be settled quietly missing.
     *
     * @param arm which arm of which fork. The fork as the tree that runs has it and not the number
     *            a plan handed its arms: an operation that applies the block it was handed twice
     *            settles the fork inside it twice, on values of its own, so the two are two
     *            decisions — and the number that told them apart was the walk's and not theirs
     * @param decidedBy the construct whose answer decides the fork, where what decides it is one
     *                  ({@link #decidingConstructOf}): what a reading that could name no subject
     *                  for the fork can still ask another reading about
     * @param comesOutBy every way the fork's condition comes out this arm's way, each a
     *                   conjunction, where all of them were written down and a run is not seen to
     *                   tell them apart; none where they were not. Never some of them: it is what
     *                   a row has to be for a run to take the arm, which the arm itself does not
     *                   say, since a run is seen at the arm whichever way it came. A reading of the
     *                   arm and so no part of which arm it is: two of these are the same arm
     *                   whatever each was told of it
     */
    record Arm(ArmOccurrence arm, Optional<ConstructOccurrence> decidedBy,
               List<List<Condition>> comesOutBy) implements Condition {

        public Arm {
            Objects.requireNonNull(arm, "an arm of some fork");
            Objects.requireNonNull(decidedBy, "decided by some construct, or by none said");
            comesOutBy = comesOutBy.stream().map(List::copyOf).toList();
        }

        /** An arm whose ways in were not written down. */
        public Arm(ArmOccurrence arm, Optional<ConstructOccurrence> decidedBy) {
            this(arm, decidedBy, List.of());
        }

        /** The same arm, told the ways its condition comes out to it by. */
        public Arm comingOutBy(List<List<Condition>> ways) {
            return new Arm(arm, decidedBy, ways);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Arm that && that.arm.equals(arm)
                    && that.decidedBy.equals(decidedBy);
        }

        /**
         * Spread over the whole of an int, for the reason {@link Side#hashCode} is: the arms of
         * one fork differ in their part number alone, which the hash of the fields takes in
         * linearly, so a set of arms of several forks depends only on the sum of the parts taken.
         */
        @Override
        public int hashCode() {
            return mixed(Objects.hash(arm, decidedBy));
        }

        /**
         * The construct whose answer {@code decides} comes to, past the names bound on the way to
         * it: a comparison, a call, a fork. Empty where it ends at anything else.
         *
         * <p>Past the names because that is what an expansion leaves of a closure applied in an
         * operation's body: its parameter bound to what the operation handed it, around the body
         * the model wrote. The same answer for the closure as written, so the two readings of a
         * body meet at the construct the model wrote.
         */
        public static Optional<ConstructOccurrence> decidingConstructOf(Core decides) {
            Core at = Core.withoutStanding(decides);
            while (at instanceof Core.LetIn let) {
                at = Core.withoutStanding(let.body());
            }
            ConstructOccurrence construct = switch (at) {
                case Core.Binary binary -> binary.occurrence();
                case Core.Call call -> call.occurrence();
                case Core.PreservedCall call -> call.occurrence();
                case Core.If iff -> iff.occurrence();
                case Core.Match match -> match.occurrence();
                default -> null;
            };
            // A construct no author wrote is one place for every such construct, and so names none.
            return construct == null || !construct.isWritten() ? Optional.empty()
                    : Optional.of(construct);
        }

        /** Another arm of the same fork. */
        @Override
        public boolean excludes(Condition other) {
            return other instanceof Arm that && that.arm.fork().equals(arm.fork())
                    && that.arm.part() != arm.part();
        }

        @Override
        public String toString() {
            return String.valueOf(arm);
        }
    }
}
