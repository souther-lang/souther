package souther.compiler.meaning;

import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.UnheldNumber;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A statement read over {@link Quantity.TheKeptTotal}, written for one way its elements are kept:
 * each total replaced by what the way makes of it.
 *
 * <p>The one place a comparison read once for every way of keeping is made into the statement of a
 * way. It takes only statements built of relations over quantities and of the joins of them, where
 * the total is no more than a number in a form; any other part may hold it anywhere, and is no
 * statement to give a way to ({@link #canBeGiven}).
 */
public final class GivenTotals {

    private GivenTotals() {
    }

    /** Whether {@code stated} is made of parts that {@link #in} can give a way. */
    public static boolean canBeGiven(Proposition stated) {
        return StatementReading.<Boolean>over(GivenTotals::canBeGivenAt).read(stated);
    }

    private static boolean canBeGivenAt(Proposition stated, StatementReading<Boolean> again) {
        return switch (stated) {
            case Proposition.Always _, Proposition.Truth _, Proposition.InCases _,
                 Proposition.Present _, Proposition.SameValue _, Proposition.InTheStrings _,
                 Proposition.StringInside _, Proposition.LastToHold _ -> true;
            case Proposition.Compared compared -> compared.relation() instanceof Relation.Affine
                    || compared.relation() instanceof Relation.Ordered;
            case Proposition.All _, Proposition.Any _ -> stated.everyPart(again);
            case Proposition.WhereItAnswers where -> again.read(where.answers())
                    && again.read(where.states());
            case Proposition.Some _, Proposition.SomeReachable _, Proposition.OnAnApplication _,
                 Proposition.Carried _, Proposition.SoManyHold _, Proposition.Unread _,
                 Proposition.OfTheWays _ -> false;
        };
    }

    /**
     * {@code stated} with each total in it given as {@code totals} says — or why a number in it
     * could not be held. Only for a statement {@link #canBeGiven}.
     */
    public static ExactAnswer<Proposition> in(Proposition stated,
                                              Map<Quantity, LinearForm<Quantity>> totals) {
        // The first number that could not be held is the last thing read, so it is the only one.
        List<UnheldNumber> unheld = new ArrayList<>();
        return StatementReading.<Optional<Proposition>>over((each, again) ->
                givenAt(each, totals, unheld, again)).read(stated)
                .map(ExactAnswer::held)
                .orElseGet(() -> ExactAnswer.unheld(unheld.getFirst()));
    }

    private static Optional<Proposition> givenAt(
            Proposition stated, Map<Quantity, LinearForm<Quantity>> totals,
            List<UnheldNumber> unheld, StatementReading<Optional<Proposition>> again) {
        return switch (stated) {
            case Proposition.Compared compared -> switch (comparedGiven(compared, totals)) {
                case ExactAnswer.Held<Proposition>(var given) -> Optional.of(given);
                case ExactAnswer.Unheld<Proposition>(var why) -> {
                    unheld.add(why);
                    yield Optional.empty();
                }
            };
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _ ->
                    stated.whereEachPartIs(again);
            case Proposition.Always _, Proposition.Truth _, Proposition.InCases _,
                 Proposition.Present _, Proposition.SameValue _, Proposition.InTheStrings _,
                 Proposition.StringInside _, Proposition.LastToHold _ -> Optional.of(stated);
            case Proposition.Some _, Proposition.SomeReachable _, Proposition.OnAnApplication _,
                 Proposition.Carried _, Proposition.SoManyHold _, Proposition.Unread _,
                 Proposition.OfTheWays _ ->
                    throw new IllegalArgumentException("a total is given to a statement of"
                            + " relations and their joins: " + stated);
        };
    }

    private static ExactAnswer<Proposition> comparedGiven(
            Proposition.Compared compared, Map<Quantity, LinearForm<Quantity>> totals) {
        if (!(compared.relation() instanceof Relation.Affine(LinearForm<Quantity> form, Rel rel))
                || form.coefs().keySet().stream().noneMatch(totals::containsKey)) {
            return ExactAnswer.held(compared);
        }
        LinearForm<Quantity> given;
        switch (formGiven(form, totals)) {
            case ExactAnswer.Held<LinearForm<Quantity>>(var held) -> given = held;
            case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> {
                return ExactAnswer.unheld(why);
            }
        }
        Rel stated = rel.whenHolding(compared.holds());
        if (given.coefs().isEmpty()) {
            return ExactAnswer.held(new Proposition.Always(
                    stated.holds(given.constant().signum())));
        }
        Relation.OneWay<Quantity> oneWay = Relation.OneWay.of(given, stated);
        return ExactAnswer.held(Proposition.compared(
                new Relation.Affine(oneWay.form(), oneWay.proposition()), oneWay.holds()));
    }

    /** {@code form} with each atom that is a total read as the form {@code totals} gives it. */
    private static ExactAnswer<LinearForm<Quantity>> formGiven(
            LinearForm<Quantity> form, Map<Quantity, LinearForm<Quantity>> totals) {
        List<LinearForm<Quantity>> parts = new ArrayList<>();
        Set<UnheldNumber> unheld = new LinkedHashSet<>();
        parts.add(LinearForm.constant(form.constant()));
        form.coefs().forEach((atom, weight) -> {
            LinearForm<Quantity> read = totals.containsKey(atom)
                    ? totals.get(atom) : LinearForm.atom(atom);
            switch (read.times(weight)) {
                case ExactAnswer.Held<LinearForm<Quantity>>(var weighed) -> parts.add(weighed);
                case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> unheld.add(why);
            }
        });
        return unheld.isEmpty() ? FormsReadApart.sum(parts)
                : ExactAnswer.unheld(UnheldNumber.ofAll(unheld));
    }
}
