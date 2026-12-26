package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.CountDomain;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.UsualPlace;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.semantics.WhereAnOperatorAnswers;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;
import souther.compiler.values.ValueSet;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * What the rules written on a type leave a value of it between, and which of the names it wears
 * said so.
 *
 * <p>Read here rather than by whoever needs it, because more than one thing needs it and they are
 * not the same reader: what a position is divided and bounded at, and what values can be produced to
 * stand for it. Each working it out for itself is how a reading of one invariant came to mean two
 * things.
 *
 * <p>And read off the one walk that goes inside a conjunct. What a declaration's rules leave is
 * established where the statements are ({@link FieldDomains}); what is done here is narrowing that
 * to one number of one position and dropping the lines. A reading of its own here would be a second
 * account of what the rules say, free to answer about fewer of them than the author wrote.
 *
 * <p>A range, and only what a range can hold. What the rules leave out between their ends is not
 * here — a caller asking whether some particular value is admitted is asking the domain the rules
 * seed ({@link OccurrenceCounts#mayHoldAtMost}) and not this.
 *
 * <p>Below whoever composes it with anything else. What a declaration's rules say is a fact about the
 * declaration, and a reader that had to reach a generator to ask it would be reaching past the
 * question.
 */
public final class DeclaredBounds {

    /**
     * One end of a range, and everything the readings established about what put it there.
     *
     * <p>Evidence, plural. Two layers can state the same bound — a wrapper repeating what it wraps —
     * and they are two rules a row could be owed to, which is the accounting a cut already keeps.
     * Holding one would drop an obligation rather than a line of text.
     *
     * <p>The clauses and not the declarations they are written on. Held as declarations, two clauses
     * of one declaration at one value came out as one rule, and a report owed one line for a
     * boundary two rules had drawn ({@link Clause}).
     *
     * <p><b>What was established, and not the lines it comes to.</b> Which lines an end is owed to
     * is a question about the end: a conjunct taken away moves an end that one of its own statements
     * placed, and what that shows is the statement's line found a second way rather than a line
     * beside it. Answered where each piece of evidence is made, that reading has only its own piece
     * in hand and there is no answer to give — so it is answered here, where every piece about this
     * end is ({@link #drawn}).
     */
    public record End(Endpoint at, List<LineProvenance> found) {

        public Place value() {
            return at.at();
        }

        /**
         * The lines this end is owed to, read off everything established about it.
         *
         * <p>A statement's line where a comparison placed the end, which is the one reading that
         * establishes a statement placed anything. What the other reading takes away is a whole
         * conjunct, so the line it establishes is the conjunct's however few of its statements are
         * on this number.
         *
         * <p>And the conjunct's line only where none of the statements it is paired with is a line
         * here already. Taking a conjunct away takes away every statement it made, so where one of
         * them placed this end on its own the intervention was bound to move it — what the coarser
         * reading established is the line that is already here, and nothing beside it. Read as a
         * line of its own, {@code n >= 0 && n /= 100} written into one conjunct owes two rows at the
         * bottom of its range, where the author drew one.
         *
         * <p>Not a rule about which reading wins. Where the ends are apart there is no such
         * subsumption to make and both are lines: {@code n >= 0 && n /= 0} places one at nought and
         * leaves the values starting at one, and the second is a line no statement of the conjunct
         * drew.
         */
        public List<DeclaredLine> drawn() {
            Set<InvariantStatementId> here = new LinkedHashSet<>();
            for (LineProvenance each : found) {
                InvariantStatementId placed = each.placedBy();
                if (placed != null) {
                    here.add(placed);
                }
            }
            List<DeclaredLine> out = new ArrayList<>();
            here.forEach(each -> out.add(new DeclaredLine.OfAStatement(each)));
            for (LineProvenance each : found) {
                if (each.placedBy() != null
                        || each.statements().stream().anyMatch(here::contains)) {
                    continue;
                }
                DeclaredLine conjunct = new DeclaredLine.OfAConjunct(each.statements());
                if (!out.contains(conjunct)) {
                    out.add(conjunct);
                }
            }
            return List.copyOf(out);
        }

        /**
         * This end, or {@code other} where it is the stronger, or both where they agree.
         *
         * <p>Which number survives and whether the value is one of the range's own are the same
         * question asked of {@link Endpoint}, so that this and the domain cannot disagree about it.
         * Where the two are at one number both names are kept: each is a rule the line is owed to,
         * however far into the range each of them reaches.
         */
        public static End tighter(End had, End one, boolean upper) {
            if (one == null) {
                return had;
            }
            if (had == null) {
                return one;
            }
            Endpoint at = upper ? Endpoint.upper(had.at(), one.at()) : Endpoint.lower(had.at(), one.at());
            if (had.value().compareTo(one.value()) != 0) {
                return at == had.at() ? had : one;
            }
            List<LineProvenance> both = new ArrayList<>(had.found());
            one.found().stream().filter(n -> !both.contains(n)).forEach(both::add);
            return new End(at, List.copyOf(both));
        }
    }

    /**
     * What a newtype's rules leave the value between, and which of the names it wears said so.
     *
     * <p>The layer is kept because a boundary is reported by the rule that drew it, and a value
     * wearing two names is bounded by rules written on either. Read off the outermost name, an edge
     * that `Minute` drew would be reported as `StartMinute`'s.
     */
    public record Bounds(End min, End max, Carrier carrier) {

        public boolean isEmpty() {
            return min == null && max == null;
        }

        /** Where the value stops, with the lines left behind — for a caller asking how wide the
         *  value is rather than what the model draws through it. */
        public Range range() {
            return new Range(min == null ? null : min.at(), max == null ? null : max.at(), carrier);
        }

        /**
         * The end on one side, or null where nothing stops the values that way.
         *
         * <p>Asked by the side rather than by name, so that a reader walking both ends chooses which
         * it is on once. Everything an end is read beside — where the position's own type stops,
         * which declarations hold it, which way a bound keeps its values — is a second answer to
         * that same choice, and a reader making it once per lookup makes it as many times as it
         * looks.
         */
        public End at(souther.compiler.numeric.EndSide side) {
            return side == souther.compiler.numeric.EndSide.LOWER ? min : max;
        }
    }

    /**
     * Where the rules a value wears stop it, with nothing about which of them said so.
     *
     * <p>Two numbers and no line. What a caller asking how wide a value is wants is where it stops;
     * which rule stopped it there is a line of the model, and a line is owed a row. Held as ends
     * with names on them, this reading's names met the reading of lines' names at the same value and
     * the model owed two rows for one line.
     *
     * <p>Which is all this has to give. The ends come from the reading lines are read from
     * ({@link FieldDomains#placed}), narrowed to one number of the position, and what a line is
     * named by is left there — a caller wanting to know which rule stopped the values asks that
     * reading rather than taking a name off a width.
     */
    public record Range(Endpoint min, Endpoint max, Carrier carrier) {}

    /**
     * What the rules of a type leave the number {@code read} takes off a value of it, or null
     * where it takes none off one or the rules leave it open: a value of the type exists only
     * where its rules held, whatever made it. A newtype's own value is what its rules leave it,
     * and a field of a record is what the record's rules place on that field, the ends a position
     * of the input holding it is bounded by. A run that makes the value may still stop, which is
     * asked of what makes it.
     */
    public static Range ofTheValueReadOff(Core read, RuleReadingSource rules,
                                          DeclarationNewtypes newtypes, RuleReadingContext reading) {
        Core.FieldAccess access = switch (Core.withoutStanding(read)) {
            case Core.FieldAccess one -> one;
            case Core.FieldProjection projection -> projection.lastAccess();
            default -> null;
        };
        if (access == null) {
            return null;
        }
        Type from = access.target().type();
        if (!Location.isStep(from, access.field(), newtypes)) {
            return of(TypeView.asWritten(from, rules.symbols(), rules.kinds(), rules.sums()),
                    reading);
        }
        Carrier carrier = Carrier.ofPrimitive(access.type());
        if (carrier == null || !(TypeView.shapeOf(from, rules.inners(), rules.symbols(),
                rules.kinds(), rules.sums()) instanceof Shape.Product(
                        TypeSymbol.AtModule record, var _))) {
            return null;
        }
        Bounds placed = placed(FieldDomains.of(record, reading)
                .placedAt(TermPath.ruleKeyOf(List.of(new TermPath.Step.Field(access.field())))),
                NumberAt.OfWhatNumber.OWN_VALUE, carrier);
        return placed == null ? null : placed.range();
    }

    /** What a numeric newtype's own rules leave its value between, for a caller that is asking about
     * the value and not about anything taken of it. */
    public static Range of(TypeView view, RuleReadingContext reading) {
        return of(view, reading,
                Carrier.ofValue(view.declared(), reading.source().declarations()), null);
    }

    /**
     * Where a value of the position is chosen, on the order {@code carrier} counts.
     *
     * <p>Not {@link Range}, which is what the rules say and is where their lines are drawn. A value
     * is one the program works the rules out at as well, so this is that range less the values it
     * stops at, the runs the order leaves of it, and the class the rules hold the value to.
     *
     * @param ordered the runs the order leaves the value, or null where it leaves no gap between
     *                the ends of {@code chosen} that a rule was read to say
     */
    public record Values(ChosenIn chosen, OrderedRuns ordered, HeldClass heldTo,
                         Carrier carrier) {

        /** The same, of a value something else holds to {@code within} and {@code held}. */
        public Values and(ChosenIn within, HeldClass held) {
            return new Values(chosen.meet(within), ordered, heldTo.and(held), carrier);
        }

        /** Whether the value is held to a class of the numbers {@code carrier} counts. */
        public boolean isOfAClass() {
            return !(heldTo instanceof HeldClass.None) && heldTo.countsOn(carrier);
        }

        /** Whether nothing here says that a value stands in one place rather than another. */
        public boolean saysNothing() {
            return chosen.saysNothing() && ordered == null && !isOfAClass();
        }

        /** Whether {@code at} is a value that can stand here. */
        public boolean holds(Place at) {
            return chosen.holds(at) && (ordered == null || ordered.admits(at))
                    && (!isOfAClass() || heldTo.holds(at));
        }

        /**
         * The places a value is offered at, by index, and null past the last of them.
         *
         * <p>The one walk every reader choosing a value here takes: the value standing for the
         * position is the first of these, a second value is the next, and the elements of a set are
         * as many as it holds. The first is where the run is entered ({@link
         * ChosenIn#enteredNear}), and each of the rest is the next one away from there: of the class
         * where the value is held to one, a step of the order where it has one, and otherwise a
         * place between the ones before. What no value stands at ({@link ChosenIn#apart}) is stepped
         * past and never offered, so one of them where the run is entered leaves the next. Of runs
         * apart, the lowest first, and the next where that one has no more.
         *
         * <p>Each index is worked out from the one before, so a caller filling a collection holds on
         * to what this answers.
         */
        public IntFunction<Place> places(Today today) {
            if (ordered == null) {
                return placesOfOneRun(today);
            }
            List<IntFunction<Place>> runs = ordered.partsOf(chosen.run()).stream()
                    .map(run -> new Values(chosen.inside(run), null, heldTo, carrier)
                            .placesOfOneRun(today)).toList();
            List<Place> found = new ArrayList<>();
            int[] at = {0, 0};
            return index -> {
                while (found.size() <= index && at[0] < runs.size()) {
                    Place next = runs.get(at[0]).apply(at[1]++);
                    if (next == null) {
                        at[0]++;
                        at[1] = 0;
                    } else {
                        found.add(next);
                    }
                }
                return index < found.size() ? found.get(index) : null;
            };
        }

        /** {@link #places}, of a value in one run. */
        private IntFunction<Place> placesOfOneRun(Today today) {
            List<Place> found = new ArrayList<>();
            if (isOfAClass()) {
                // Asked for twice as many each time they run out, since a caller asks index by index,
                // and not again once fewer came back than were asked for.
                int[] asked = {0};
                return index -> {
                    if (index >= found.size() && found.size() == asked[0]) {
                        asked[0] = Math.max(index + 1, 2 * asked[0]);
                        List<Place> more = members(today, asked[0]);
                        found.clear();
                        found.addAll(more.subList(0, Math.min(more.size(), asked[0])));
                    }
                    return index < found.size() ? found.get(index) : null;
                };
            }
            Place entered = entered(today);
            if (entered == null) {
                return index -> null;
            }
            Supplier<Place> next = carrier.spacing() == Granularity.DENSE
                    ? () -> between(entered, found)
                    : stepsFrom(entered, chosen.enteredNear(carrier, today));
            return index -> {
                while (found.size() <= index) {
                    Place at = next.get();
                    if (at == null) {
                        return null;
                    }
                    if (!chosen.apart().has(at)) {
                        found.add(at);
                    }
                }
                return found.get(index);
            };
        }

        /** The members of the class that stand for the run, the first of them first: {@code most}
         *  of them, or as many as there are. */
        private List<Place> members(Today today, int most) {
            return heldTo.standingIn(chosen.run(), carrier, chosen.enteredNear(carrier, today),
                    most + chosen.apart().count()).notApart(chosen.apart());
        }

        /** Where the run is entered: a value standing for it ({@link Carrier#aPlaceInside}), as a
         *  date nobody bounded on a side is the date nearest today, or null where the run holds
         *  none. */
        private Place entered(Today today) {
            Place between = carrier.aPlaceInside(chosen.run().min(), chosen.run().max(),
                    chosen.enteredNear(carrier, today));
            if (between == null) {
                return null;
            }
            // On the carrier's own grid, and then still inside. A number between two counts it can
            // hold is not always one of them (see Carrier#onTheGrid).
            Place held = carrier.onTheGrid(between);
            return (held != null && chosen.run().admits(held)) ? held : null;
        }

        /** The next place on an order with no step: where the run is entered, and past that one
         *  between the ones taken and the ones no value stands at, above where it is entered before
         *  below. */
        private Place between(Place entered, List<Place> taken) {
            if (taken.isEmpty() && !chosen.apart().has(entered)) {
                return entered;
            }
            PlacesApart tried = chosen.apart().and(PlacesApart.of(taken));
            Place above = carrier.somewhereInHand(ValueSet.ANY, new OrderedInterval(
                    Endpoint.exclusive(entered), chosen.run().max()), tried);
            return above != null ? above : carrier.somewhereInHand(ValueSet.ANY,
                    new OrderedInterval(chosen.run().min(), chosen.run().max()), tried);
        }

        /**
         * The places a step apart from {@code from} on, itself the first of them, away from the one
         * end the run has, and null past the last the carrier and the run hold. Each is a step from
         * where the one before was found, so that a caller asking for many walks the run once.
         *
         * <p>Away from that end because a run bounded only above is entered at its end, and a step
         * up from there is a value the rules refuse. On the carrier's grid because a step past the
         * end of what the carrier holds — the second after the last of the day — is no value.
         *
         * <p>And outward from {@code from} where it is where the number is usually near, in a run
         * left open on a side ({@link Carrier#aPlaceInside}): the one above before the one below at
         * each step out, as every outward walk here does. Stepped one way from there, a run whose
         * far end is before today would hold today's nearest date and nothing else.
         */
        private Supplier<Place> stepsFrom(Place from, UsualPlace usual) {
            NumericDomain.Bounds run = chosen.run();
            Count origin = Count.number(from);
            boolean outward = usual instanceof UsualPlace.Near near
                    && near.leftOpenIn(run.min(), run.max());
            boolean downwards = !outward && run.min() == null && run.max() != null;
            Deque<Place> waiting = new ArrayDeque<>(List.of(from));
            long[] away = {0};
            return () -> {
                // A run of a discrete carrier holds every place between two it holds, so a step out
                // that finds none is one past which there is none.
                if (waiting.isEmpty()) {
                    away[0]++;
                    if (!downwards) {
                        addIfHeld(origin.plus(away[0]), waiting);
                    }
                    if (downwards || outward) {
                        addIfHeld(origin.minus(away[0]), waiting);
                    }
                }
                return waiting.poll();
            };
        }

        /** Adds {@code at} to {@code held} where the carrier and the run hold it. */
        private void addIfHeld(Count at, Deque<Place> held) {
            Place on = carrier.onTheGrid(at);
            if (on != null && chosen.run().admits(on)) {
                held.add(on);
            }
        }
    }

    /** Where a value of the position {@code view} is chosen by the rules of the names it wears, or
     *  null where nothing here reads the position's values. */
    public static Values ofItsValues(TypeView view, RuleReadingContext reading) {
        Range stated = of(view, reading);
        if (stated == null) {
            return null;
        }
        ChosenIn within = ChosenIn.ofTheRules(new NumericDomain.Bounds(stated.min(), stated.max()));
        if (!(view.outermostName() instanceof TypeSymbol.AtModule outermost)) {
            return new Values(within, null, HeldClass.NONE, stated.carrier());
        }
        FieldDomains.ConstructionLimits itself =
                FieldDomains.of(outermost, reading).limitsOfTheValue();
        return new Values(within.meet(itself.chosen()), itself.ordered(), itself.heldTo(),
                stated.carrier());
    }

    /**
     * What the rules a position wears leave {@code measure} of it between, or null where nothing
     * here reads the position's values.
     *
     * <p><b>A projection of the reading that reaches the statements, and not a second reading of the
     * clauses.</b> What the rules leave a number is read once, by the walk that goes inside each
     * authored conjunct ({@link FieldDomains#placed}); this narrows that to one number of the
     * position and drops the lines, which is what a width is. Read here instead as one comparison
     * per conjunct, a rule stated through a helper, one written as the denial of its opposite and
     * one reaching the count through a name it wraps each arrived as a shape that reading made
     * nothing of — so a position was offered values its own rules refuse, and which of the two
     * readings had seen the rule decided what the model admitted.
     *
     * <p>The outermost name and no walk of the rest. What a value wears is a chain of names and the
     * rules of every one of them are the rules of the value, which is a fact the reading of a
     * declaration already has: asked of the name a position is written under, it comes back with
     * the ends every name below placed as well. A caller reading each name and intersecting would
     * count the inner ones once per name above them.
     *
     * @param view    the position as it was read: the rules of every name it wears are the rules of
     *                its value, and which names those are is that reading's answer rather than one
     *                worked out again here
     * @param carrier what the clauses' values are read on, or null where nothing here reads them
     * @param measure the operation the number is taken by, or null where the number is the value
     *                itself
     */
    public static Range of(TypeView view, RuleReadingContext reading, Carrier carrier,
                           ValueName measure) {
        return of(view.outermostName(), reading, carrier, measure);
    }

    /** The same, read off the name a position is written under on the outside — null where it
     *  wears none — which is all of the position this reads. */
    private static Range of(TypeSymbol worn, RuleReadingContext reading, Carrier carrier,
                            ValueName measure) {
        if (carrier == null) {
            return null;
        }
        // Nothing wears a rule here, which is a position the rules leave everything rather than one
        // nothing reads. Told apart from the null above, because a caller asking what is left of a
        // number needs a number that is left of it.
        Range everything = new Range(null, null, carrier);
        if (!(worn instanceof TypeSymbol.AtModule outermost)) {
            return everything;
        }
        NumberAt.OfWhatNumber kind = measure == null
                ? NumberAt.OfWhatNumber.OWN_VALUE
                : new NumberAt.OfWhatNumber.OfWhatAnOperationAnswers(measure,
                        TakenArguments.NONE, ValueTransformation.NONE);
        FieldDomains own = FieldDomains.of(outermost, reading);
        Bounds bounds = placed(own.placedAt(RuleKey.THE_VALUE), kind, carrier);
        return bounds == null ? everything : bounds.range();
    }

    /**
     * The run of numbers the rules of the type {@code view} wears leave its value, every one of
     * which they leave it — or null where the bounds are not shown to be the whole of what the
     * rules say.
     *
     * <p>Not {@link #of}: that is where the rules stop the value, and a rule such as
     * {@code value /= 50} or {@code value == 0 || value == 100} leaves holes inside it. Making a
     * value of the type stops a run at exactly the numbers outside this one, so a caller telling
     * where a construction stops asks this and takes nothing from the other.
     */
    public static NumericDomain.Bounds wholeRunOf(TypeView view, RuleReadingContext reading) {
        if (!(view.outermostName() instanceof TypeSymbol.AtModule outermost)) {
            return null;
        }
        return FieldDomains.of(outermost, reading).wholeRunAt(RuleKey.THE_VALUE);
    }

    /**
     * The run of numbers the rules of the record {@code record} leave the place they call
     * {@code place}, every one of which is the number there of some value of the record its rules
     * all hold of — or null where the bounds are not shown to be the whole of what the rules leave
     * it ({@link FieldDomains#wholeRunAt}).
     */
    public static NumericDomain.Bounds wholeRunAt(TypeSymbol.AtModule record, RuleKey place,
                                                  RuleReadingContext reading) {
        return FieldDomains.of(record, reading).wholeRunAt(place);
    }

    /**
     * Where making {@code construct}, a value of {@code type}, answers: for the numbers the whole
     * run its clauses leave ({@link #wholeRunOf}) holds, as the number it wraps is. Over an
     * {@code Int} that is the run within the ends of an {@code Int}
     * ({@link WhereAnOperatorAnswers.WhereItsExactValueIsHeld}), and over any other number the run
     * itself ({@link WhereAnOperatorAnswers.WhereItsNumberLiesWithin}). Null where they leave none
     * that is shown to be the whole of what they say, or what it wraps is no number.
     *
     * <p>Every reader that tells a construction as the operation it is asks this, so a run is held
     * to the same numbers at a construction whichever reading meets it.
     */
    public static WhereAnOperatorAnswers whereMakingSucceeds(
            Core.Construct construct, TypeView type, RuleReadingContext reading) {
        Type wrapped = construct.values().get(0).value().type();
        if (wrapped == Type.INT) {
            return whereMakingSucceedsOverAnInt(type, reading);
        }
        if (wrapped != Type.DECIMAL && wrapped != Type.RATIONAL) {
            return null;
        }
        NumericDomain.Bounds run = wholeRunOf(type, reading);
        return run == null ? null : new WhereAnOperatorAnswers.WhereItsNumberLiesWithin(run);
    }

    private static WhereAnOperatorAnswers.WhereItsExactValueIsHeld whereMakingSucceedsOverAnInt(
            TypeView type, RuleReadingContext reading) {
        NumericDomain.Bounds run = wholeRunOf(type, reading);
        if (run == null) {
            return null;
        }
        WhereAnOperatorAnswers.WhereItsExactValueIsHeld ofAnInt =
                WhereAnOperatorAnswers.WHAT_AN_INT_HOLDS;
        BigInteger least = ofAnInt.least();
        BigInteger greatest = ofAnInt.greatest();
        if (run.min() != null) {
            BigInteger end = run.min().wholeAdmitted(true);
            if (end == null) {
                return null;
            }
            least = least.max(end);
        }
        if (run.max() != null) {
            BigInteger end = run.max().wholeAdmitted(false);
            if (end == null) {
                return null;
            }
            greatest = greatest.min(end);
        }
        return least.compareTo(greatest) > 0 ? null
                : new WhereAnOperatorAnswers.WhereItsExactValueIsHeld(least, greatest);
    }

    /**
     * The ends {@code placed} puts on one coordinate, or null where it puts none there.
     *
     * <p>The clauses of the value a position sits in, read as what they are: a clause naming one
     * coordinate and a constant places an end exactly as one written on that coordinate's own type
     * does, and which declaration held it is what the line is named by (ADR-0090). Here with the
     * rules a type states rather than beside the reader of them, because an end is an end whichever
     * declaration wrote it and both come out as the same {@link Bounds}.
     *
     * @param kind which of the position's numbers these are wanted for — its own value, or what
     *             some operation answers of it. The operation and not a flag, since a path measured
     *             two ways by two operations has two of these and a flag brings them to one. The
     *             path is the caller's already, which is what {@code placed} is a list of
     */
    public static Bounds placed(List<FieldDomains.Placed> placed,
                                NumberAt.OfWhatNumber kind, Carrier carrier) {
        End min = null;
        End max = null;
        for (FieldDomains.Placed each : placed) {
            if (!each.at().of().equals(kind)) {
                continue;
            }
            End end = new End(each.end(), List.of(each.from()));
            if (each.lower()) {
                min = End.tighter(min, end, false);
            } else {
                max = End.tighter(max, end, true);
            }
        }
        return min == null && max == null ? null : new Bounds(min, max, carrier);
    }

    /**
     * Both, intersected, with every declaration that put an end where it is kept.
     *
     * <p>One coordinate can be bounded from either side of the same rule set — a newtype's own clause
     * and the record holding a field of it — and neither is the other's context. Which number
     * survives is {@link End#tighter}'s, the same answer two layers of newtype already get.
     */
    public static Bounds and(Bounds had, Bounds one) {
        if (one == null) {
            return had;
        }
        if (had == null) {
            return one;
        }
        return new Bounds(End.tighter(had.min(), one.min(), false),
                End.tighter(had.max(), one.max(), true),
                had.carrier() == null ? one.carrier() : had.carrier());
    }

    /**
     * How many of whatever counts a value the rules on its type require it to hold, or 0 where they
     * require none.
     *
     * <p>Which operation counts it is asked of {@link NumericMeasures}, the one list of them, so that
     * a rule this reads and a rule a boundary is drawn on are read off the same call. Not asked of the
     * decoder's constraints: Raoh has no entry for a set's size — a set crosses the boundary as a list
     * and a size chained after the mapping that drops duplicates would count the wrong things — and
     * that absence is a fact about the decoder rather than about what the rule says.
     *
     * <p>What is being counted follows from the type. A string's rule reaches this as readily as a
     * list's, and comes back a floor on characters; a caller reading every floor above zero as a
     * collection that cannot be empty would be answering a question this did not.
     *
     * <p>Of the position as it was read, like every other question about the rules on it. How many a
     * value holds is what the rules of every name it wears say, so this needs the same reading
     * {@link #of} does — and a caller that had already read the position and handed a type over here
     * would have it read a second time, which is one more answer to which names it wears.
     */
    public static int leastCountOf(TypeView view, RuleReadingContext reading) {
        return countsHeld(view, reading, null).least();
    }

    /**
     * The same, where the record the position sits in has a rule about it too.
     *
     * <p>The higher of the two, because both are rules the construction has to satisfy. A value
     * clearing one and not the other is refused as surely as one clearing neither, so a reader taking
     * either alone offers a position a value something refuses: ask only the type and a field whose
     * floor is its record's is handed the value that holds nothing.
     *
     * <p>Both readings end at {@link CountDomain#leastFrom}, so what a floor comes to as a count is
     * settled once. A second reading here could put a record's {@code > 3} at three while the type's
     * came to four, and the two would disagree about one rule written twice.
     */
    public static int leastCountOf(TypeView view, RuleReadingContext reading,
                                   FieldDomains.Held held) {
        return countsHeld(view, reading, held).least();
    }

    /**
     * How many a value of the position may hold, both ends of one reading of the rules.
     *
     * <p>Both together, because a caller choosing how many to build needs the pair and neither end
     * alone is safe to stand in for it. A reader holding only the floor builds the fewest a rule
     * allows and never asks whether that many can carry what it is for; one holding only the cap
     * never asks whether the rules leave room to go higher. The two ends are one answer about one
     * snapshot of the rules, and a caller taking them from two calls can be handed a floor above the
     * cap and read it as a range.
     *
     * <p>Empty where the rules leave no count at all, which is a value nothing holds and not a range
     * to walk. That is the model's answer, and a caller that walked an inverted range would step
     * over it silently.
     */
    public static CountRange countsHeld(TypeView view, RuleReadingContext reading,
                                        FieldDomains.Held held) {
        return countsHeld(view.declared(), view.outermostName(), reading, held);
    }

    /**
     * The same, for a caller holding the type and not a reading of the position. The outermost
     * name is all of the names this reads, so that is the one step taken off the type.
     */
    public static CountRange countsHeld(Type type, RuleReadingContext reading,
                                        FieldDomains.Held held) {
        TypeOps.Unwrapped outer = TypeOps.outermost(type, reading.source().inners());
        return countsHeld(type, outer == null ? null : outer.layer().named(), reading, held);
    }

    private static CountRange countsHeld(Type declared, TypeSymbol worn, RuleReadingContext reading,
                                         FieldDomains.Held held) {
        ValueName.Stdlib counts =
                NumericMeasures.takenOf(declared, reading.source().inners());
        Range sized = counts == null ? null : of(worn, reading, Carrier.WHOLE, counts);
        Endpoint least = sized == null ? null : sized.min();
        Endpoint most = sized == null ? null : sized.max();
        return new CountRange(
                Math.max(CountDomain.leastFrom(least),
                        held == null ? 0 : CountDomain.leastFrom(held.bounds().min())),
                Math.min(CountDomain.mostFrom(most),
                        held == null ? Integer.MAX_VALUE
                                : CountDomain.mostFrom(held.bounds().max())));
    }

    /**
     * How many a value may hold, from the fewest to the most.
     *
     * <p>Inclusive at both ends, and counted in values. {@code Integer.MAX_VALUE} at the top is the
     * rules capping it in no way, which is not a number to build up to — how far a search goes there
     * is the search's own budget and is nothing this says.
     */
    public record CountRange(int least, int most) {

        /** Whether the rules leave no count at all. */
        public boolean empty() {
            return least > most;
        }
    }

    private DeclaredBounds() {}
}
