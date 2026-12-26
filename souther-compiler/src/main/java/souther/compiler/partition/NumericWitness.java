package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.ClassMembers;
import souther.compiler.check.HeldClass;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.UsualPlace;
import souther.compiler.numeric.WholeForm;
import souther.compiler.values.ValueSet;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One assignment of some numbers that a region admits, or nothing.
 *
 * <p>A number is a position's, or one taken over the values standing at a position — what the
 * elements of a container add up to. Both are chosen here as places on their order, and what
 * comes to a number of the second kind is composed afterwards, where its location is.
 *
 * <p><b>A witness and not a representative.</b> What a region leaves a position is a run, and every
 * value of it is as good as any other until the next position is asked — at which point most of
 * them may leave nothing. Asked one position at a time and answered with the first value each run
 * offers, a set of conditions that has an assignment comes back as one that has none: the first
 * choice was not wrong about its own position and was wrong about the pair.
 *
 * <p>So what this is asked for is the assignment, and the values it tries are its own business. A
 * caller holding conditions it wants a row written under puts them to the region and is told whether
 * there is one, which is a question about the region rather than about the order values happen to
 * be offered in.
 *
 * <p><b>Not a proof of the opposite.</b> Coming back with nothing says these values were tried and
 * none of them was an assignment. A region that leaves a position a run without an end is sampled
 * rather than walked, so what is here is bounded and a longer search may find one — which is the
 * same thing {@link SearchRegion#emptiness()} promises of itself: not being empty is not a value
 * existing, and this is where a caller finds out which.
 *
 * <p>Apart from {@link LevelRealizer} on purpose. That one is asked where a row has to stand for it
 * to be at a coverage item, which is a question about a border; this is asked whether a set of
 * conditions has an assignment at all, which is a question about a region and has no item in it.
 * Answered together, the realizer would be deciding what a row is as well as where its item is.
 */
final class NumericWitness {

    /**
     * How many values of one position are tried before this gives up on it.
     *
     * <p>Small, and bounded for the reason every other walk here is: a run without an end is
     * sampled. What stepping past a value buys is the next position having something left, and a
     * condition relating two positions gives that up within a step or two of the end it is written
     * against — past which the values being tried are ones the same condition already refused.
     */
    private static final int VALUES_A_POSITION_IS_TRIED_AT =
            CompositionBudget.VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT.maximum();

    /**
     * How many places of the run are walked past to find those values.
     *
     * <p>The other figure, because the two stopped being one number when the walk began stepping
     * over places the declarations and the rules refuse. This one bounds the looking: a run with no
     * end whose places are all refused is otherwise walked forever, and a reader told the figure
     * above where this one stopped the walk is sent to raise a number that changes nothing.
     */
    private static final int PLACES_A_POSITION_IS_LOOKED_AT =
            CompositionBudget.PLACES_A_POSITION_ON_THE_WAY_IS_LOOKED_AT.maximum();

    /**
     * Where each of {@code terms} may stand together inside {@code within}, with nothing asked of
     * the assignment beyond the region admitting it.
     */
    static Standing of(SearchRegion within, List<? extends NumericTerm> terms,
                       Function<NumericTerm, Carrier> on, WitnessSearch looking) {
        return of(within, terms, on, looking, Composing.ANY_ASSIGNMENT);
    }

    /**
     * Where each of {@code terms} may stand together inside {@code within} and a row can be composed
     * with them standing there, or what this found out about there being no such assignment.
     *
     * @param on        what each position is counted on, or null for one this has no order for —
     *                  which is a position no value is chosen at here, and the whole assignment is
     *                  refused rather than made without it
     * @param looking   what the declarations leave each position and what one crossing of such a
     *                  set with a run may cost. Both, and from the one place that pairs them: a
     *                  search given the sets alone would have to reach for an allowance, and what it
     *                  reached for would be a budget nothing granted it
     * @param composing asked of every assignment the region admits, once every number of it stands
     *                  somewhere
     */
    static Standing of(SearchRegion within, List<? extends NumericTerm> terms,
                       Function<NumericTerm, Carrier> on, WitnessSearch looking,
                       Composing composing) {
        // What the rules settle about the question, before any of it is looked for. Two ways for
        // them to settle it and both are the region as it was handed over: it may admit no
        // assignment at all, and it may admit one while leaving a position the question names
        // nowhere to stand. The second is not the first — an input holding an empty collection is a
        // value, and a position inside that collection has no value — and a walk that met either of
        // them would spend what it is allowed on values the rules refuse and come back naming a
        // figure.
        if (leavesTheQuestionNothing(within, terms)) {
            return new Standing.ProvedImpossible();
        }
        return walked(within, terms, on, looking, composing, null, aQuestionsTries());
    }

    /**
     * Where each of {@code terms} may stand together inside {@code within} with one of
     * {@code congruents} holding of them besides, tried in order, or what this found out about
     * there being none: none stands only where none stands under any of them.
     *
     * <p>The last of {@code terms} is the one the class is read for: once the others stand, the
     * values of it the congruence leaves are a class ({@link Congruent#leavesTheLast}), and those
     * are what it is walked over. A region holds runs and no class, so this is how a statement no
     * region carries is met without the form being put at a value before its numbers are.
     *
     * <p>The congruences are the remainders of one form, which differ in what the last is held to
     * and in nothing the region says. What the region leaves the terms, and where each usually
     * stands, is asked once for them all.
     */
    static Standing of(SearchRegion within, List<? extends NumericTerm> terms,
                       Function<NumericTerm, Carrier> on, WitnessSearch looking,
                       List<Congruent> congruents) {
        return of(within, terms, on, looking, Composing.ANY_ASSIGNMENT, congruents);
    }

    /**
     * The same, with {@code composing} asked of every assignment the walk reaches.
     *
     * <p>The numbers that have a place they usually stand near are walked first and from there, and
     * the last is one that has none, where there is one: the last is put wherever the class leaves
     * it, which is no place it usually stands — a string's length put by the class at fourteen beside
     * a format of thirteen digits is a row the format refuses.
     */
    static Standing of(SearchRegion within, List<? extends NumericTerm> terms,
                       Function<NumericTerm, Carrier> on, WitnessSearch looking,
                       Composing composing, List<Congruent> congruents) {
        if (congruents.isEmpty() || leavesTheQuestionNothing(within, terms)) {
            return new Standing.ProvedImpossible();
        }
        List<NumericTerm> nearFirst = new ArrayList<>();
        List<NumericTerm> rest = new ArrayList<>();
        for (NumericTerm term : terms) {
            Carrier carrier = on.apply(term);
            (carrier != null && looking.startingAt(term, carrier) instanceof UsualPlace.Near
                    ? nearFirst : rest).add(term);
        }
        nearFirst.addAll(rest);
        boolean proved = true;
        CompositionShortfall met = CompositionShortfall.NONE;
        Tries tries = aQuestionsTries();
        for (Congruent congruent : congruents) {
            // Every value the question may be tried at has been tried, so the congruences after
            // this one are left at the figure and not walked: a walk now would work out what the
            // region leaves each position only to be refused its first value.
            if (tries.spent()) {
                proved = false;
                met = met.and(CompositionShortfall.of(
                        Set.of(CompositionBudget.VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT)));
                break;
            }
            switch (walked(within, nearFirst, on, looking, composing, congruent, tries)) {
                case Standing.Found found -> {
                    return found;
                }
                case Standing.ProvedImpossible _ -> { }
                case Standing.NotFound(CompositionShortfall shortOf) -> {
                    proved = false;
                    met = met.and(shortOf);
                }
            }
        }
        return proved ? new Standing.ProvedImpossible() : new Standing.NotFound(met);
    }

    private static Standing walked(SearchRegion within, List<? extends NumericTerm> terms,
                                   Function<NumericTerm, Carrier> on, WitnessSearch looking,
                                   Composing composing, Congruent congruent, Tries tries) {
        SequencedMap<NumericTerm, Place> standing = new LinkedHashMap<>();
        Met met = new Met(tries);
        if (walk(within, terms, 0, on, looking, composing, congruent, standing, met)) {
            return Standing.Found.walked(standing);
        }
        return met.settlesTheQuestion()
                ? new Standing.ProvedImpossible()
                : new Standing.NotFound(met.shortfall());
    }

    /**
     * Why no value of the numbers of {@code dividend} is walked for as one of a class of whole
     * numbers, where it is no form of whole numbers the host writes
     * ({@link LinearForm#overWholeNumbers}): a number of it is not whole, and the form comes to no
     * whole number a class is read off
     * ({@link CompositionRepertoire#VALUES_AT_A_REMAINDER_OF_A_FORM_NOT_OF_WHOLE_NUMBERS}) — or one
     * is whole and too wide to hold, which is a number this could not hold on the way.
     *
     * <p>Said where a remainder is walked as a class, by every walk that does, so that a form one
     * of them declines is declined by all of them in the same words, and none of them reads a part
     * of one as the whole number below it.
     */
    static CompositionShortfall notOfWholeNumbers(LinearForm<NumericTerm> dividend) {
        List<ExactRatio> numbers = new ArrayList<>(dividend.coefs().values());
        numbers.add(dividend.constant());
        for (ExactRatio each : numbers) {
            if (!each.isWhole()) {
                return CompositionShortfall.writing(Set.of(
                        CompositionRepertoire.VALUES_AT_A_REMAINDER_OF_A_FORM_NOT_OF_WHOLE_NUMBERS));
            }
            if (each.floor() instanceof ExactAnswer.Unheld<BigInteger> notHeld) {
                return CompositionShortfall.of(Set.of(), Set.of(), Set.of(new CompositionCapacity(
                        CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                        notHeld.why())));
            }
        }
        throw new IllegalArgumentException(dividend + " is a form of whole numbers the host writes");
    }

    /**
     * That a form of whole numbers leaves {@code residue} divided by {@code divisor}.
     *
     * <p>Held as the whole numbers the arithmetic below works on, and not as a form whose numbers
     * are said to be whole: what is worked out modulo the divisor needs each of them written, and
     * a form one of whose numbers the host has no place for is no congruence this can work with
     * ({@link LinearForm#overWholeNumbers}).
     *
     * @param form    the form, its constant included
     * @param divisor what it is divided by, above nought
     * @param residue what it leaves
     */
    record Congruent(WholeForm<NumericTerm> form, BigInteger divisor, BigInteger residue) {

        Congruent {
            if (form == null || divisor == null || divisor.signum() <= 0 || residue == null) {
                throw new IllegalArgumentException("a form of whole numbers leaving a remainder by"
                        + " a divisor above nought: " + form + " by " + divisor);
            }
        }

        /** That {@code form} leaves {@code residue} divided by {@code divisor}, or null where a
         *  number of the form is no whole number the host writes. */
        static Congruent of(LinearForm<NumericTerm> form, BigInteger divisor, BigInteger residue) {
            WholeForm<NumericTerm> whole = form.overWholeNumbers();
            return whole == null ? null : new Congruent(whole, divisor, residue);
        }

        /**
         * The values of {@code last} that bring the form to the residue with every other number of
         * it at the place {@code standing} gives it: {@code a·t ≡ residue − c − Σ others (mod d)},
         * which is a class where the greatest number dividing {@code a} and {@code d} divides the
         * right side, and no value where it does not. Where the form does not weigh {@code last}
         * that is every value or none, as the others bring the form to the residue or not.
         */
        HeldClass leavesTheLast(NumericTerm last, Map<NumericTerm, Place> standing) {
            BigInteger right = residue.subtract(form.constant());
            for (Map.Entry<NumericTerm, BigInteger> each : form.weights().entrySet()) {
                if (each.getKey().equals(last)) {
                    continue;
                }
                Place at = standing.get(each.getKey());
                if (!(at instanceof Count count)
                        || !(count.exactly().wholeOrNull() instanceof BigInteger value)) {
                    return HeldClass.NO_VALUE;
                }
                right = right.subtract(each.getValue().multiply(value));
            }
            BigInteger a = form.weightOf(last).mod(divisor);
            BigInteger shared = a.gcd(divisor);
            if (right.mod(shared).signum() != 0) {
                return HeldClass.NO_VALUE;
            }
            BigInteger modulus = divisor.divide(shared);
            if (modulus.equals(BigInteger.ONE)) {
                return HeldClass.NONE;
            }
            BigInteger value = right.divide(shared).mod(modulus)
                    .multiply(a.divide(shared).modInverse(modulus)).mod(modulus);
            return new HeldClass.OfResidues(new Congruences(value, modulus));
        }

        /** Whether every number of the form stands at {@code standing} at a whole number that
         *  brings the form to the residue. */
        boolean metBy(Map<NumericTerm, Place> standing) {
            BigInteger sum = form.constant();
            for (Map.Entry<NumericTerm, BigInteger> each : form.weights().entrySet()) {
                Place at = standing.get(each.getKey());
                if (at == null || !(Count.number(at).exactly().wholeOrNull()
                        instanceof BigInteger value)) {
                    return false;
                }
                sum = sum.add(each.getValue().multiply(value));
            }
            return sum.mod(divisor).equals(residue);
        }
    }

    /**
     * Whether a row can be composed with every number of an assignment standing where it does.
     *
     * <p><b>Asked of the whole assignment and not of a number as it is placed.</b> Which value is
     * composed where a location is depends on every number standing there — how many a list holds
     * and what its elements add up to are built as one list, which neither of them alone is — so a
     * number asked about before the rest of its location is placed is asked a question the row
     * never puts.
     *
     * <p>What the region admits is a necessary condition and this is the rest of it: a number the
     * rules leave a value is not a number some value of the input comes to, and a walk that took the
     * first for the second offers a row at a number nothing builds.
     */
    @FunctionalInterface
    interface Composing {

        /** Every assignment the region admits, as a caller that composes nothing from it asks. */
        Composing ANY_ASSIGNMENT = _ -> new Composed.Built();

        /** What composing a row with {@code standing} came to. */
        Composed composes(SequencedMap<NumericTerm, Place> standing);
    }

    /**
     * What composing a row with one assignment came to.
     *
     * <p>A row was composed, the rules were shown to leave the assignment no value, or neither. The
     * second is about the model and the third about what this compiler built: what it fell short of
     * on the way travels beside it as one value ({@link CompositionShortfall}), empty where the
     * values it wrote were refused and filled where a figure was reached or a population written in
     * part. A case per vocabulary would have every reader decide again which of them it had.
     */
    sealed interface Composed {

        /** A row was composed. */
        record Built() implements Composed {}

        /**
         * The rules leave no value at the assignment: what composing it showed, and not that
         * composing it stopped.
         */
        record Refuted() implements Composed {}

        /** No row was composed, and this is what of this compiler's the composing met. */
        record NotBuilt(CompositionShortfall met) implements Composed {}
    }

    /**
     * What every assignment the walk did not take met, gathered over the whole walk: the figures
     * that stopped it, the values it could not hold, what composing a row with each assignment the
     * region admitted fell short of — and whether every one of them was shown to have no value, the
     * walk having been through every value the region admits.
     */
    private static final class Met {

        private final Tries tries;
        private final Set<CompositionBudget> figures = EnumSet.noneOf(CompositionBudget.class);
        private final Set<CompositionCapacity> unheld = new HashSet<>();
        private CompositionShortfall composing = CompositionShortfall.NONE;
        // Whether some assignment was shown to have no value, whether some was refused without
        // being shown, and whether some number's values were left unwalked — by a figure, by an
        // order with no step, or by there being nothing to read the number on.
        private boolean refuted;
        private boolean notBuilt;
        private boolean leftUnwalked;

        Met(Tries tries) {
            this.tries = tries;
        }

        CompositionShortfall shortfall() {
            return CompositionShortfall.of(figures, Set.of(), unheld).and(composing);
        }

        /**
         * Whether what the walk met shows the rules leave the question nothing: every value the
         * region admits walked, and every assignment of them shown to have no value.
         */
        boolean settlesTheQuestion() {
            return refuted && !notBuilt && !leftUnwalked && shortfall().nothing();
        }
    }

    /**
     * How many more values the positions of one question may be tried at, counted over every
     * position and every congruence it is asked under
     * ({@link CompositionBudget#VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT}).
     */
    private static Tries aQuestionsTries() {
        return new Tries(CompositionBudget.VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT.maximum());
    }

    /**
     * Whether {@code within} settles that {@code terms} have no assignment in it before any value
     * is chosen: it admits none at all, or leaves one of them nowhere to stand.
     *
     * <p>The region's proof and nothing walked, so a caller holding a region narrower than the
     * question — one an earlier choice was given to — asks it again of the region the question is
     * about.
     */
    static boolean leavesTheQuestionNothing(SearchRegion within,
                                            List<? extends NumericTerm> terms) {
        return within.emptiness().isPresent() || leavesNothing(within, terms);
    }

    /**
     * Whether the region leaves one of the positions the question names nowhere to stand.
     *
     * <p>Asked of the region as it was handed over and of nothing narrower. A position left nothing
     * once some other has been fixed is that fixing's answer and not the question's — another value
     * of the same position may leave it something — so a proof taken there would say of the whole
     * question what holds of one branch of it.
     */
    private static boolean leavesNothing(SearchRegion within,
                                         List<? extends NumericTerm> terms) {
        return terms.stream().anyMatch(term ->
                within.projectionOf(term) instanceof NumericDomain.FormProjection.NothingIsLeft);
    }

    /** A position held away from a place another stands at, as a way to try a question. */
    record HeldApart(NumericTerm.FromOnePosition term, Place from) {

        HeldApart {
            Objects.requireNonNull(term, "a position is held apart");
            Objects.requireNonNull(from, "from a place");
        }
    }

    /**
     * The same, tried first with each of {@code apart} held away from the place it names, and
     * where nothing stands that way, asked of {@code within} as the rules leave it.
     *
     * <p>Holding a position apart is a way to try and not a rule: the rules may say the two are
     * one value, and a row at which they are is as much a row. The narrower region is made here,
     * out of {@code within}, so an assignment found in it is one {@code within} admits.
     */
    static Standing triedApartFirst(SearchRegion within, List<HeldApart> apart,
                                    List<? extends NumericTerm> terms,
                                    Function<NumericTerm, Carrier> on, WitnessSearch looking,
                                    Composing composing) {
        SearchRegion narrower = within;
        for (HeldApart each : apart) {
            narrower = narrower.apartFrom(each.term(), each.from());
        }
        if (narrower == within) {
            return of(within, terms, on, looking, composing);
        }
        return askedOfTheWholeAfter(of(narrower, terms, on, looking, composing),
                () -> of(within, terms, on, looking, composing));
    }

    /**
     * What a question comes to that was asked first of a narrower region and, where that found
     * nothing, of the whole region it is about.
     *
     * <p>A proof is the whole region's alone. That the narrower one leaves nothing is no answer
     * about the rest of the question, and what the whole proves holds of the narrower part too.
     * Where neither found an assignment, each walk fell short in its own way and both are said:
     * raising what stopped the first may find one where the second stopped short.
     *
     * <p>Only for a narrower region made out of the whole ({@link #triedApartFirst}): an
     * assignment found in a region the whole does not hold would be one its rules refuse.
     */
    private static Standing askedOfTheWholeAfter(Standing narrower, Supplier<Standing> theWhole) {
        if (narrower instanceof Standing.Found) {
            return narrower;
        }
        Standing whole = theWhole.get();
        return switch (whole) {
            case Standing.Found _, Standing.ProvedImpossible _ -> whole;
            case Standing.NotFound(CompositionShortfall met) -> new Standing.NotFound(
                    (narrower instanceof Standing.NotFound(CompositionShortfall first)
                            ? first : CompositionShortfall.NONE).and(met));
        };
    }

    /**
     * Where the positions may stand together, or what this compiler knows about their standing
     * nowhere.
     *
     * <p>Three answers and not two. A walk that tried every value it had, a walk that stopped at a
     * figure of this compiler's, and rules that were shown to leave nothing all come back with no
     * assignment — and a reader may act on the third as they may act on neither of the others
     * (ADR-0091). Only the second names a figure somebody could raise.
     *
     * <p>Held as three cases rather than as a map beside a flag, so that a proof carrying a figure
     * or an assignment cannot be written down at all: those were the pairs a reader would have had
     * to know not to trust.
     */
    sealed interface Standing {

        /**
         * Where each position stands, which is an assignment the region admits.
         *
         * <p>In the order the walk fixed the positions in, which is the order a reader tells the
         * region of them in: the region is told one position at a time, and what it is told after
         * one is fixed is asked of a region that already knows it. So the order is part of what
         * this is, and two of these that place the same positions in two orders are two values:
         * held as a sequence, and not as a map, whose equality would not see it.
         *
         * <p>Made only by the walk that fixed the positions, which is what says what order they
         * were fixed in. A position is placed once.
         */
        final class Found implements Standing {

            private final List<Placed> inFixingOrder;

            private Found(List<Placed> inFixingOrder) {
                this.inFixingOrder = List.copyOf(inFixingOrder);
                Set<NumericTerm> seen = new HashSet<>();
                for (Placed each : this.inFixingOrder) {
                    if (!seen.add(each.term())) {
                        throw new IllegalArgumentException(
                                "a number is placed once: " + each.term());
                    }
                }
            }

            /** What the walk came to, its numbers in the order it fixed them. */
            private static Found walked(SequencedMap<NumericTerm, Place> standing) {
                List<Placed> placed = new ArrayList<>();
                standing.forEach((term, place) -> placed.add(new Placed(term, place)));
                return new Found(placed);
            }

            /** One number and the place the walk put it at. */
            record Placed(NumericTerm term, Place place) {

                public Placed {
                    Objects.requireNonNull(term, "a place is a number's");
                    Objects.requireNonNull(place, "a number is placed somewhere");
                }
            }

            /** The numbers and where each stands, in the order the walk fixed them. */
            List<Placed> inFixingOrder() {
                return inFixingOrder;
            }

            /** Where {@code term} stands, or null where this places no such number. */
            Place placeOf(NumericTerm term) {
                for (Placed each : inFixingOrder) {
                    if (each.term().equals(term)) {
                        return each.place();
                    }
                }
                return null;
            }

            @Override
            public boolean equals(Object other) {
                return other instanceof Found found && inFixingOrder.equals(found.inFixingOrder);
            }

            @Override
            public int hashCode() {
                return inFixingOrder.hashCode();
            }

            @Override
            public String toString() {
                return "Found" + inFixingOrder;
            }
        }

        /**
         * The rules leave the question nothing, which is the model's answer rather than this
         * compiler's.
         *
         * <p>Shown one of two ways, and no figure travels with either. The region leaves the
         * question no assignment, which is there before any value is chosen; or the walk went
         * through every value the region admits, and composing a row with each assignment of them
         * showed the rules leave it no value. Not where one of them was refused without that
         * being shown, or some value was left unwalked: a value nothing showed has none is one a
         * longer search may build at.
         */
        record ProvedImpossible() implements Standing {}

        /**
         * Nothing was found, and nothing follows about whether an assignment exists.
         *
         * <p>{@code met} is what of this compiler's the walk and the composing of each assignment it
         * reached fell short of, and it is empty as readily as not — a walk that tried everything it
         * had to try is not a walk that walked everything there is. One value for all of it, so a
         * caller that says why nothing was found says every part of it.
         */
        record NotFound(CompositionShortfall met) implements Standing {

            public NotFound {
                Objects.requireNonNull(met, "a walk that found nothing says what it met, or none");
            }
        }
    }

    /**
     * The walk from one position on, with the ones before it fixed in {@code within}.
     *
     * <p>Depth-first, and the region is narrowed as each is chosen rather than at the end: a value
     * that leaves the rest nothing is stepped past here, where there is still another to try, and
     * not reported once every position has been given one.
     *
     * <p>And an assignment the region admits is taken only where a row is composed with it. Asked
     * once every number stands somewhere ({@link Composing}), and one that comes to nothing is
     * stepped past as a value the rules refuse is: the last number tries its next value, and past
     * it the one before.
     */
    private static boolean walk(SearchRegion within, List<? extends NumericTerm> terms,
                                int at,
                                Function<NumericTerm, Carrier> on,
                                WitnessSearch looking,
                                Composing composing,
                                Congruent congruent,
                                SequencedMap<NumericTerm, Place> standing,
                                Met met) {
        if (at == terms.size()) {
            // An assignment outside the congruence is no witness of it, however it was reached:
            // offered to be composed it would be a row standing elsewhere. Not reached by any walk
            // above, so said as a walk that left something unwalked rather than as a proof.
            if (congruent != null && !congruent.metBy(standing)) {
                met.leftUnwalked = true;
                return false;
            }
            return switch (composing.composes(standing)) {
                case Composed.Built _ -> true;
                case Composed.Refuted _ -> {
                    met.refuted = true;
                    yield false;
                }
                case Composed.NotBuilt(CompositionShortfall shortOf) -> {
                    met.notBuilt = true;
                    met.composing = met.composing.and(shortOf);
                    yield false;
                }
            };
        }
        NumericTerm term = terms.get(at);
        Carrier carrier = on.apply(term);
        if (carrier == null) {
            met.leftUnwalked = true;
            return false;
        }
        // Where the term runs under what has been fixed so far. The rules leaving it nothing here is
        // this branch's answer and not the question's: the values fixed above are what took it away,
        // and another of them may leave it something. So the branch ends and the caller steps on,
        // which is what it does with a value the rules refuse.
        //
        // The question's own answer was taken before any of this ran, where the region is the one
        // that was handed over — read back as a range there, it would be the widest answer there is
        // out of the narrowest region there is.
        NumericDomain.Bounds runs;
        switch (within.projectionOf(term, terms.subList(at + 1, terms.size()))) {
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) -> runs = held;
            case NumericDomain.FormProjection.NothingIsLeft _ -> {
                return false;
            }
            // Nothing read of where the term runs, and nothing walked of it.
            case null -> {
                met.leftUnwalked = true;
                return false;
            }
        }
        if (runs == null) {
            met.leftUnwalked = true;
            return false;
        }
        for (NumericDomain.Bounds run : LevelRealizer.runsOf(runs, term, within)) {
            if (walkInside(run, within, terms, at, carrier, on, looking, composing, congruent,
                    standing, met)) {
                return true;
            }
        }
        return false;
    }

    /** {@link #walk}, of the term {@code at} at the values of it inside {@code runs}, which holds
     *  no gap the declarations left. */
    private static boolean walkInside(NumericDomain.Bounds runs, SearchRegion within,
                                      List<? extends NumericTerm> terms, int at, Carrier carrier,
                                      Function<NumericTerm, Carrier> on, WitnessSearch looking,
                                      Composing composing, Congruent congruent,
                                      SequencedMap<NumericTerm, Place> standing, Met met) {
        NumericTerm term = terms.get(at);
        // The three narrowings this position stands under, read once and handed to the walk whole.
        // What the arithmetic leaves the number is one of them; the walk is held to the other two
        // at every place it reaches, and not only at the one it starts from.
        ValueSet admits = admittedAt(term, looking, within);
        PlacesApart apart = apartAt(term, within);
        Place first = carrier.somethingOtherThan(apart, runs, admits, looking.meter(),
                looking.startingAt(term, carrier));
        if (first == null) {
            met.leftUnwalked = true;
            return false;
        }
        // A value held to a class is a value of the class, so its members are what is walked, in
        // the order a walk outward from the same place takes: a step of one reaches a member only by
        // luck, and every value between two members is one the rules refuse.
        HeldClass held = term instanceof NumericTerm.ValueOf value
                ? within.classAt(value) : HeldClass.NONE;
        // The last number of a congruence, which the others standing leave a class of. The class is
        // of the whole number the term counts to, whatever order it stands on, so it is walked as
        // that: held together with what the region holds the term to only where both are classes
        // of the numbers the order counts, and otherwise walked by itself, each member kept where
        // the region's class holds it. Joined with a class of days, a class of residues says
        // nothing of the days its members are — not that there are none.
        if (congruent != null && at == terms.size() - 1) {
            HeldClass left = congruent.leavesTheLast(term, standing);
            if (left instanceof HeldClass.NoValue) {
                return false;
            }
            boolean joined = left instanceof HeldClass.None || (left.countsOn(carrier)
                    && (held instanceof HeldClass.None || held instanceof HeldClass.OfResidues));
            if (joined) {
                held = held.and(left);
                if (held instanceof HeldClass.NoValue) {
                    return false;
                }
            } else {
                if (!(Count.number(first).exactly().floor()
                        instanceof ExactAnswer.Held<BigInteger> from)) {
                    met.leftUnwalked = true;
                    return false;
                }
                ClassMembers inside = left.nearest(from.value(), runs,
                        VALUES_A_POSITION_IS_TRIED_AT);
                for (Place tried : inside.notApart(apart)) {
                    if (Count.number(tried).exactly().floor()
                            instanceof ExactAnswer.Held<BigInteger>(BigInteger whole)
                            && held.holds(whole) && carrier.admitted(admits, tried)
                            && tryingAt(within, term, tried, terms, at, on, looking, composing,
                                    congruent, standing, met)) {
                        return true;
                    }
                }
                if (inside.stoppedShort()) {
                    met.leftUnwalked = true;
                    met.figures.add(CompositionBudget.VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT);
                }
                return false;
            }
        }
        if (!(held instanceof HeldClass.None) && held.countsOn(carrier)
                && Count.number(first).exactly().floor()
                        instanceof ExactAnswer.Held<BigInteger> from) {
            ClassMembers inside = held.nearest(from.value(), runs, VALUES_A_POSITION_IS_TRIED_AT);
            for (Place tried : inside.notApart(apart)) {
                if (carrier.admitted(admits, tried)
                        && tryingAt(within, term, tried, terms, at, on, looking, composing,
                                congruent, standing, met)) {
                    return true;
                }
            }
            if (inside.stoppedShort()) {
                met.leftUnwalked = true;
                met.figures.add(CompositionBudget.VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT);
            }
            return false;
        }
        Outwards.Walked walked = Outwards.from(first, Count.of(1), carrier, runs,
                VALUES_A_POSITION_IS_TRIED_AT, PLACES_A_POSITION_IS_LOOKED_AT, admits, apart);
        for (Place tried : walked) {
            if (tryingAt(within, term, tried, terms, at, on, looking, composing, congruent,
                    standing, met)) {
                return true;
            }
        }
        // What the walk of this position came to, read over the ways it can end rather than off one
        // of them. Each says something different about an empty hand, and a reading that asked only
        // whether a figure was met said the first of them about all three.
        if (walked.ended() != Outwards.Ended.HAVING_TRIED_THEM_ALL) {
            met.leftUnwalked = true;
        }
        switch (walked.ended()) {
            // Every value this position had to offer was tried and none of them led anywhere.
            case HAVING_TRIED_THEM_ALL -> { }
            // There were more, and a figure of this compiler's is why they were not tried, which is
            // what the caller is owed beside the empty hand. Which figure, because raising one of
            // them tries more of what the walk found and raising the other looks further for
            // something to find, and a reader handed the wrong one raises a number that reaches
            // nothing.
            case AT_THE_FIGURE_OF_CANDIDATES ->
                    met.figures.add(CompositionBudget.VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT);
            case AT_THE_FIGURE_OF_PLACES_LOOKED_AT ->
                    met.figures.add(CompositionBudget.PLACES_A_POSITION_ON_THE_WAY_IS_LOOKED_AT);
            // And an order with no step to take, where the one place this named is not the whole of
            // what the position holds. Nothing is recorded, because what was left is a population
            // and what travels from here is figures: an entry made here would tell a reader to raise
            // a number that reaches none of it. Said as the arm it is rather than left to the figure
            // above being false, which is how the same fact was lost at the pair search.
            case WITH_NO_STEP_TO_TAKE -> { }
            // And a place further out this could not hold. No figure reaches past it, so it is not
            // among the figures; it travels in its own vocabulary, with which way it went unheld.
            case AT_A_PLACE_IT_COULD_NOT_HOLD -> met.unheld.add(new CompositionCapacity(
                    CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                    walked.unheld()));
        }
        return false;
    }

    /**
     * The term {@code at} held at {@code tried} and the walk of every term after it, or nothing
     * where the rules leave nothing there — which steps on, as a value the rules refuse does.
     */
    private static boolean tryingAt(SearchRegion within, NumericTerm term, Place tried,
                                    List<? extends NumericTerm> terms, int at,
                                    Function<NumericTerm, Carrier> on, WitnessSearch looking,
                                    Composing composing, Congruent congruent,
                                    SequencedMap<NumericTerm, Place> standing, Met met) {
        if (!met.tries.spend()) {
            met.leftUnwalked = true;
            met.figures.add(CompositionBudget.VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT);
            return false;
        }
        SearchRegion next = within.given(term, tried);
        if (next.emptiness().isPresent()) {
            return false;
        }
        standing.put(term, tried);
        if (walk(next, terms, at + 1, on, looking, composing, congruent, standing, met)) {
            return true;
        }
        standing.remove(term);
        return false;
    }

    /**
     * What the declarations leave the position {@code term} is read at, or nothing narrowed where
     * it is read at none.
     *
     * <p>A number over a run, or how often a value occurs among a container's elements, is a
     * number of the values standing there and not one of them: a set a position admits says which
     * values may be written at it, and no value is written at such a number. What the rules leave
     * it is the region's, which the walk is held to already. The end of the values of a key is one
     * of the values at its place, so it is admitted no value the place is not.
     */
    private static ValueSet admittedAt(NumericTerm term, WitnessSearch looking,
                                       SearchRegion within) {
        return switch (term) {
            case NumericTerm.FromOnePosition one -> looking.toNarrowBy(one, within);
            // One of the values at its place, so none the place does not admit.
            case NumericTerm.ExtremeOfItsKey extreme ->
                    looking.toNarrowBy(extreme.valuesTakenFrom(), within);
            case NumericTerm.GatheredUnderItsKey gathered -> gathered.valuesTakenFrom() == null
                    ? ValueSet.ANY : looking.toNarrowBy(gathered.valuesTakenFrom(), within);
            // The same for the elements of the one key an input holds, which are some of them.
            case NumericTerm.GatheredUnderAKey asked ->
                    admittedAt(asked.gathered(), looking, within);
            case NumericTerm.TakenOver _, NumericTerm.Multiplicity _,
                 NumericTerm.OccurrencesOfItsValue _, NumericTerm.OccurrencesOfAKey _,
                 NumericTerm.ProductOf _ -> ValueSet.ANY;
        };
    }

    /** The places {@code within} holds the position {@code term} is read at away from, or none
     *  where it is read at none ({@link #admittedAt}). */
    private static PlacesApart apartAt(NumericTerm term, SearchRegion within) {
        return switch (term) {
            case NumericTerm.FromOnePosition one -> within.apartAt(one);
            case NumericTerm.TakenOver _, NumericTerm.Multiplicity _,
                 NumericTerm.OccurrencesOfItsValue _, NumericTerm.OccurrencesOfAKey _,
                 NumericTerm.ExtremeOfItsKey _, NumericTerm.GatheredUnderItsKey _,
                 NumericTerm.GatheredUnderAKey _, NumericTerm.ProductOf _ -> PlacesApart.NONE;
        };
    }

    private NumericWitness() {}
}
