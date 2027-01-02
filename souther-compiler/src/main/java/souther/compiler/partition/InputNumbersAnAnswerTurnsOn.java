package souther.compiler.partition;

import souther.compiler.collect.EachNodeOnce;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.meaning.AnswerAsAnInput;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Rel;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The numbers of the input a statement about an answer turns on, put at values before the answer is
 * composed.
 *
 * <p>Which value a dependency has to answer with is a function of what the row writes at the
 * input: "some element is at most {@code on}" is met by an element for one {@code on} and by
 * another for the next. Composed apart from the row, the answer would be a value for a row nobody
 * wrote. So the numbers are put at values first, the answer is composed for those, and the row is
 * held to the same values — a pair that meets the statement together, which neither half composed
 * alone could promise.
 *
 * <p><b>Several pairs to try, and the first that composes is the one taken.</b> A value that suits
 * the way for the number need not suit the answer: the type of the answer may keep its elements
 * above ten, and the number then has to be ten or more for any element to be at most it. So a
 * number is offered at the values the answer's own bounds make the statement hold at, ahead of the
 * ones the way alone leaves, and the caller asks whether the answer composed for a pair, going on
 * to the next where it did not. Each pair puts the number at a value the region of the way takes
 * in, so a row that reaches the way is not given up for one that does not.
 *
 * <p><b>Two figures, and each bounds the walk and not only what it finds.</b> What is looked at is
 * {@link CompositionBudget#CHOICES_OF_INPUT_NUMBERS_LOOKED_AT}, counted whether or not the way took
 * the choice in, so a walk over a large product of values the way refuses stops where it is told
 * to; and what is offered to compose an answer for is
 * {@link CompositionBudget#PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED}. Where either ended the walk
 * with more to look at, {@link Pairs#stoppedBy} says which: a statement that none of those composed
 * for is one nothing was composed against, and never one no value meets.
 */
public final class InputNumbersAnAnswerTurnsOn {

    /**
     * The pairs to try, and which figure ended the looking where one did.
     *
     * @param tried     the pairs, the most promising first; one that puts nothing anywhere where
     *                  no statement names a number of the input
     * @param stoppedBy the figures that ended the walk with a choice left unlooked at, which is the
     *                  one thing a search that found no pair has to say about why; empty where
     *                  every choice was looked at
     */
    public record Pairs(List<InputNumbersAnAnswerTurnsOn> tried,
                        Set<CompositionBudget> stoppedBy) {

        public Pairs {
            tried = List.copyOf(tried);
            stoppedBy = Set.copyOf(stoppedBy);
        }

        /** Whether a figure ended the walk with something left unlooked at. */
        public boolean someLeftUntried() {
            return !stoppedBy.isEmpty();
        }
    }

    /** What the subject an answer is composed over is, which says where the answer's places can
     *  lie. */
    public interface AnswerSubjectOf {

        /** The subject for the whole of what {@code dependency} answers, or null where there is
         *  none — an answer that is a union of cases has one subject apiece. */
        MeasuredInput of(ValueName.Behavior dependency);
    }

    private final Map<NumericTerm, ExactRatio> values;
    private final Reachability.Reaching reaching;

    private InputNumbersAnAnswerTurnsOn(Map<NumericTerm, ExactRatio> values,
                                        Reachability.Reaching reaching) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        this.reaching = reaching;
    }

    /** The value each number was put at. */
    public Map<NumericTerm, ExactRatio> values() {
        return values;
    }

    /** The way, with each of those numbers held at its value. */
    public Reachability.Reaching reaching() {
        return reaching;
    }

    /**
     * The pairs to try for {@code demands} along {@code reaching}, the most promising first.
     *
     * <p>One, and the way itself, where no statement names a number of the input — which is every
     * way over an answer alone. And one where no value of the numbers the statements name is taken
     * in by the way: the way left as it was, and the statements for those numbers are ones no value
     * was composed against.
     *
     * @param ofTheRow what a statement about the behavior's own input asks of a row, which is how
     *                 the row is held to the values a pair puts its numbers at
     */
    public static Pairs of(AnswersDemanded demands, Reachability.Reaching reaching,
                           AnswerSubjectOf answers, StatementsOfAnInput ofTheRow) {
        InputNumbersAnAnswerTurnsOn unpinned =
                new InputNumbersAnAnswerTurnsOn(Map.of(), reaching);
        Map<NumericTerm, List<ExactRatio>> offered = new LinkedHashMap<>();
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        List<AnswerDemand.AStatement> naming = new ArrayList<>();
        for (AnswerDemand each : demands.stated()) {
            if (!(each instanceof AnswerDemand.AStatement statement)) {
                continue;
            }
            Set<NumericTerm> named = AnswerAsAnInput.inputNumbersIn(statement.statement());
            if (named == null || named.isEmpty()) {
                continue;
            }
            naming.add(statement);
            MeasuredInput subject = answers.of(statement.of().dependency());
            for (NumericTerm term : named) {
                offered.computeIfAbsent(term, _ -> new ArrayList<>())
                        .addAll(boundedByTheAnswer(statement, term, subject, stoppedBy));
            }
        }
        if (offered.isEmpty()) {
            return new Pairs(List.of(unpinned), Set.of());
        }
        SearchRegion region = reaching.region();
        List<NumericTerm> terms = new ArrayList<>(offered.keySet());
        List<List<ExactRatio>> candidates = new ArrayList<>();
        for (NumericTerm term : terms) {
            List<ExactRatio> pool = new ArrayList<>(offered.get(term));
            pool.addAll(allowedByTheWay(region, term));
            candidates.add(inTheOrderOffered(region, term, pool));
        }
        Set<OnTheWay.TakenIn> restated = restatedWithValues(naming, demands.read(), ofTheRow);
        CompositionBudget pairsFigure = CompositionBudget.PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED;
        CompositionBudget lookedFigure = CompositionBudget.CHOICES_OF_INPUT_NUMBERS_LOOKED_AT;
        int mostPairs = pairsFigure.maximum();
        List<InputNumbersAnAnswerTurnsOn> out = new ArrayList<>();
        // The walk is bounded before a choice is looked at: one past the figure is one that was
        // never put to the way.
        Tries looked = new Tries(lookedFigure.maximum());
        EveryWayOfChoosing.each(candidates, looked, choice -> {
            InputNumbersAnAnswerTurnsOn pair = pinned(reaching, terms, choice, naming, restated,
                    ofTheRow);
            if (pair == null) {
                return true;
            }
            if (out.size() == mostPairs) {
                stoppedBy.add(pairsFigure);
                return false;
            }
            out.add(pair);
            return true;
        });
        if (looked.cutShort()) {
            stoppedBy.add(lookedFigure);
        }
        return out.isEmpty() ? new Pairs(List.of(unpinned), stoppedBy) : new Pairs(out, stoppedBy);
    }

    /**
     * {@code reaching} with {@code terms} held at {@code choice}, or null where the way does not
     * take that in or the row cannot be asked to hold them.
     *
     * <p>Held where each statement names them, as what the statement asks of the row with them at
     * those values ({@link AnswerAsAnInput#ofTheRow}). A number of an element is held where the
     * statement reads it, inside the quantifier it is read under and beside what else the
     * statement asks of that element: held as a relation of its own, it is a second value written
     * at the container's location beside the element the quantifier asks for.
     */
    private static InputNumbersAnAnswerTurnsOn pinned(Reachability.Reaching reaching,
                                                     List<NumericTerm> terms,
                                                     List<ExactRatio> choice,
                                                     List<AnswerDemand.AStatement> naming,
                                                     Set<OnTheWay.TakenIn> restated,
                                                     StatementsOfAnInput ofTheRow) {
        SearchRegion region = reaching.region();
        Map<NumericTerm, ExactRatio> values = new LinkedHashMap<>();
        for (int at = 0; at < terms.size(); at++) {
            LinearForm<NumericTerm> pin = new LinearForm<>(choice.get(at).negated(),
                    Map.of(terms.get(at), ExactRatio.ONE));
            if (!(region.assuming(pin, Rel.EQ)
                    instanceof SearchRegion.Assumption.Taken(SearchRegion narrowed))) {
                return null;
            }
            region = narrowed;
            values.put(terms.get(at), choice.get(at));
        }
        List<OnTheWay.TakenIn> held = new ArrayList<>();
        for (AnswerDemand.AStatement statement : naming) {
            Proposition asked = AnswerAsAnInput.ofTheRow(statement.statement(), values);
            List<DemandReading.Read> reads = asked == null ? null : ofTheRow.asked(asked);
            if (reads == null) {
                return null;
            }
            for (DemandReading.Read read : reads) {
                switch (read) {
                    case DemandReading.Read.Demands(var demand, var _) ->
                            held.add(new OnTheWay.TakenIn(statement.anchor(), demand,
                                    NamedElements.NONE));
                    case DemandReading.Read.Settled(var thisWay) -> {
                        if (!thisWay) {
                            return null;
                        }
                    }
                    // A row holding the values one of several ways, or a part of it no row is
                    // composed toward: nothing here carries either on the way, and a pair whose
                    // row is not held to its values is no pair.
                    case DemandReading.Read.Narrows _, DemandReading.Read.OneOf _,
                         DemandReading.Read.Counted _, DemandReading.Read.Unread _ -> {
                        return null;
                    }
                }
            }
        }
        List<OnTheWay.TakenIn> cuts = new ArrayList<>();
        for (OnTheWay.TakenIn each : reaching.boundedOnTheWay()) {
            if (!restated.contains(each)) {
                cuts.add(each);
            }
        }
        cuts.addAll(held);
        return new InputNumbersAnAnswerTurnsOn(values, new Reachability.Reaching(region,
                reaching.requirements(), reaching.truths(), cuts, reaching.ways(),
                reaching.declined(), Optional.empty()));
    }

    /**
     * What the way took in of the statements in {@code naming}, which the row is asked with the
     * values in instead.
     *
     * <p>What the way took of a statement is what the row is asked of it with the answer left out,
     * and what it is asked with the values in is that and more: the same statement, read by the
     * same reading. Kept beside it, the part the way could read would be written first and on its
     * own — the container holding one, say — and the element the values are for would have to be
     * written beside it as a second value of that location.
     *
     * <p>Of the entries the statement's own condition put there, and not every entry placed where
     * it is written: a helper's comparison met at a second call is placed there too, and asks its
     * own call's values. And of those the ones that statement asks and no statement beside it that
     * is not asked with the values in, which the entry is all there is of.
     */
    private static Set<OnTheWay.TakenIn> restatedWithValues(
            List<AnswerDemand.AStatement> naming, List<AnswersDemanded.AsReadOnTheWay> read,
            StatementsOfAnInput ofTheRow) {
        Set<Proposition> withValues = naming.stream().map(AnswerDemand.AStatement::statement)
                .collect(Collectors.toSet());
        Set<OnTheWay.TakenIn> out = new LinkedHashSet<>();
        for (AnswersDemanded.AsReadOnTheWay condition : read) {
            Map<Boolean, Set<RowDemand>> asked = condition.together().stream().collect(
                    Collectors.partitioningBy(withValues::contains, Collectors.flatMapping(
                            each -> demandsIn(ofTheRow.asked(each)).stream(),
                            Collectors.toSet())));
            condition.entries().stream().filter(each -> asked.get(true).contains(each.demand())
                    && !asked.get(false).contains(each.demand())).forEach(out::add);
        }
        return out;
    }

    /** Everything {@code reads}, or null for none, ask of a row, inside each of several ways too. */
    private static Set<RowDemand> demandsIn(List<DemandReading.Read> reads) {
        Set<RowDemand> out = new LinkedHashSet<>();
        EachNodeOnce.visit(reads == null ? List.of() : reads,
                Collections.newSetFromMap(new IdentityHashMap<>()), DemandReading.Read::inside,
                each -> {
                    if (each instanceof DemandReading.Read.Demands(var demand, var _)) {
                        out.add(demand);
                    }
                });
        return out;
    }

    /**
     * The values of {@code term} at which {@code statement} can hold, given where the places of the
     * answer it is compared with can lie.
     *
     * <p>Each comparison that names the number and places of the answer alone is solved for the
     * number at the ends of those places' bounds: "{@code x - on <= 0}" with {@code x} at least ten
     * holds from {@code on = 10}. The value itself and the ones beside it, since a strict relation
     * holds one past. A comparison that names another number of the input is not solved here — that
     * number's value is not known yet.
     *
     * <p>Where the ends of the places were more than the figure lets be looked at, {@code stoppedBy}
     * gains that figure: the values returned are then not every one the answer's bounds offer.
     */
    private static List<ExactRatio> boundedByTheAnswer(AnswerDemand.AStatement statement,
                                                       NumericTerm term, MeasuredInput subject,
                                                       Set<CompositionBudget> stoppedBy) {
        if (subject == null) {
            return List.of();
        }
        String head = subject.parameters().getFirst();
        List<LinearForm<Quantity>> comparisons = AnswerAsAnInput.comparisonsIn(
                statement.statement(), head, subject.rules().inners(), subject.symbols());
        if (comparisons == null) {
            return List.of();
        }
        SearchRegion answerRegion = subject.quantities().region();
        List<ExactRatio> out = new ArrayList<>();
        for (LinearForm<Quantity> form : comparisons) {
            ExactRatio by = coefficientOf(form, term);
            if (by == null || by.signum() == 0) {
                continue;
            }
            List<NumericTerm> places = new ArrayList<>();
            List<ExactRatio> weights = new ArrayList<>();
            boolean solvable = true;
            for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
                if (!(each.getKey() instanceof DecisionAtom.OfTheInput(NumericTerm other, var _))
                        || other.equals(term)) {
                    continue;
                }
                if (!other.subjectPath().head().equals(head)) {
                    solvable = false;
                    break;
                }
                places.add(other);
                weights.add(each.getValue());
            }
            if (!solvable || places.isEmpty()) {
                continue;
            }
            for (ExactRatio solved : solvedAtTheEnds(form.constant(), by, places, weights,
                    answerRegion, stoppedBy)) {
                // The value and the ones beside it, each only where it is a number a ratio holds.
                out.add(solved);
                ExactRatio above = plusOne(solved);
                if (above != null) {
                    out.add(above);
                }
                ExactRatio below = minusOne(solved);
                if (below != null) {
                    out.add(below);
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    private static ExactRatio coefficientOf(LinearForm<Quantity> form, NumericTerm term) {
        for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
            if (each.getKey() instanceof DecisionAtom.OfTheInput(NumericTerm one, var _)
                    && one.equals(term)) {
                return each.getValue();
            }
        }
        return null;
    }

    /**
     * {@code term} such that {@code constant + by·term + Σ weights·places} is nought, with each
     * place at each end of what the answer's bounds hold of it.
     */
    private static List<ExactRatio> solvedAtTheEnds(ExactRatio constant, ExactRatio by,
                                                    List<NumericTerm> places,
                                                    List<ExactRatio> weights,
                                                    SearchRegion answerRegion,
                                                    Set<CompositionBudget> stoppedBy) {
        List<List<ExactRatio>> ends = new ArrayList<>();
        for (NumericTerm place : places) {
            List<ExactRatio> here = new ArrayList<>();
            if (answerRegion.projectionOf(place)
                    instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds bounds)) {
                for (Endpoint end : Arrays.asList(bounds.min(), bounds.max())) {
                    if (end != null && end.at() instanceof Count at) {
                        here.add(at.exactly());
                    }
                }
            }
            if (here.isEmpty()) {
                return List.of();
            }
            ends.add(here);
        }
        List<ExactRatio> out = new ArrayList<>();
        // The ends of every place, which is as many choices as the places have ends multiplied, so
        // the walk over them is held to what a walk over the input's numbers is.
        CompositionBudget lookedFigure = CompositionBudget.CHOICES_OF_INPUT_NUMBERS_LOOKED_AT;
        Tries looked = new Tries(lookedFigure.maximum());
        EveryWayOfChoosing.each(ends, looked, choice -> {
            // Every product first and then one sum of them: a run of additions asks every partial
            // sum to be held, and which partial sums there are is the order the places are in, which
            // is the names' and not anything the weights and ends say.
            List<ExactRatio> weighed = new ArrayList<>(choice.size() + 1);
            weighed.add(constant);
            for (int at = 0; at < choice.size(); at++) {
                weighed.add(weights.get(at).times(choice.get(at)).orNull());
            }
            ExactRatio rest = weighed.contains(null) ? null : ExactRatio.sum(weighed).orNull();
            ExactRatio solved = rest == null ? null : rest.negated().dividedBy(by).orNull();
            if (solved != null) {
                out.add(solved);
            }
            return true;
        });
        if (looked.cutShort()) {
            stoppedBy.add(lookedFigure);
        }
        return Collections.unmodifiableList(out);
    }

    private static ExactRatio plusOne(ExactRatio value) {
        return value.plus(ExactRatio.ONE).orNull();
    }

    private static ExactRatio minusOne(ExactRatio value) {
        return value.minus(ExactRatio.ONE).orNull();
    }

    /**
     * The values {@code term} may be put at that the way alone suggests: the ends of what it holds
     * of it, the values just inside them, and then nought and one.
     */
    private static List<ExactRatio> allowedByTheWay(SearchRegion region, NumericTerm term) {
        if (!(region.projectionOf(term)
                instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds bounds))) {
            return List.of();
        }
        List<ExactRatio> out = new ArrayList<>();
        if (bounds.min() != null && bounds.min().at() instanceof Count low) {
            out.add(low.exactly());
            out.add(low.plus(1).exactly());
        }
        if (bounds.max() != null && bounds.max().at() instanceof Count high) {
            out.add(high.exactly());
            out.add(high.minus(1).exactly());
        }
        out.add(ExactRatio.ZERO);
        out.add(ExactRatio.ONE);
        return Collections.unmodifiableList(out);
    }

    /** {@code pool} without repeats and without what the way does not allow, in the order it was
     *  offered. */
    private static List<ExactRatio> inTheOrderOffered(SearchRegion region, NumericTerm term,
                                                      List<ExactRatio> pool) {
        NumericDomain.Bounds bounds = region.projectionOf(term)
                instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds within)
                ? within : null;
        Set<ExactRatio> seen = new LinkedHashSet<>();
        for (ExactRatio each : pool) {
            if (bounds == null || admits(bounds, each)) {
                seen.add(each);
            }
        }
        return List.copyOf(seen);
    }

    private static boolean admits(NumericDomain.Bounds bounds, ExactRatio value) {
        return Count.written(value) instanceof ExactAnswer.Held<Optional<Count>>(var written)
                && written.isPresent() && bounds.admits(written.get());
    }
}
