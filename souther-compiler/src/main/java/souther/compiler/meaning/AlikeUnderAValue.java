package souther.compiler.meaning;

import souther.compiler.inputs.ElementKey;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermPath;

/**
 * Whether a statement answers alike for every element holding one value: one asked of the value
 * itself, of what the elements holding it come to, is then asked of any of them, and the values it
 * keeps are those some element meeting it holds ({@link Quantity.HowMany}).
 */
public final class AlikeUnderAValue {

    private AlikeUnderAValue() {}

    /**
     * Whether {@code stated} reads nothing of an element of {@code of} but its value at
     * {@code value} and what the elements holding that value come to: every number it reads is the
     * value itself, read off none of the elements or all of them as one, or read off the elements
     * holding the value under its key ({@link NumericTerm#amongTheElementsOf}) — how often it
     * occurs, the end of what they hold, what they are gathered into — and every place inside an
     * element it reads is the value's or one such a number is read from.
     *
     * <p>Where the elements are those of a container inside each element of another, a number
     * gathered under the value is of every element of all of those
     * ({@link NumericTerm.GatheredUnderItsKey} is a number of the run), and a place of the element
     * holding one of the containers is no place the others holding the value share: it is outside
     * the elements only where it is outside that one too.
     */
    public static boolean answers(Quantity.Elements of, Quantity.TheValue value,
                                  Proposition stated) {
        return of.container() instanceof DecisionSubject.AnInput(TermPath inner, var _)
                && of.subjects().getFirst() instanceof DecisionSubject.AnInput(
                        TermPath counted, var _)
                && alike(stated, new Apart(inner.element(), counted, value));
    }

    /**
     * The element a value is of, the container counted over whose element holds it —
     * the container of that element where the value is of the container's own — and
     * the value.
     */
    private record Apart(TermPath element, TermPath counted, Quantity.TheValue value) {

        /** Whether {@code at} is the value itself, which one place is only where the
         *  value stands at one place of every element. */
        boolean isTheValue(TermPath at) {
            return value.isAt(at);
        }

        /** Whether {@code key}, read from the elements, is where the value stands. */
        boolean filesUnderIt(ElementKey key) {
            return value.isWhereFiled(key, element);
        }
    }

    /**
     * Whether {@code stated} answers alike for every element holding one value, by
     * what each kind of statement is: proved of each kind that is, and refused of
     * every other. Which places a statement reads is not enough — which element
     * holding a value is the last to, as {@link Proposition.LastToHold} states, reads
     * no place but the value's and turns on which element it is.
     */
    private static boolean alike(Proposition stated, Apart apart) {
        return StatementReading.<Boolean>over((each, again) ->
                alikeAt(each, apart, again)).read(stated);
    }

    private static boolean alikeAt(Proposition stated, Apart apart,
                                   StatementReading<Boolean> again) {
        return switch (stated) {
            case Proposition.Always _ -> true;
            case Proposition.Compared compared -> switch (compared.relation()) {
                case Relation.Affine affine -> affine.form().coefs().keySet()
                        .stream().allMatch(each -> alike(each, apart));
                case Relation.Ordered ordered -> alike(ordered.term(), apart);
            };
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _ ->
                    stated.everyPart(again);
            case Proposition.Truth truth -> alike(truth.of(), apart);
            case Proposition.Present present -> alike(present.of(), apart);
            case Proposition.InCases cases -> alike(cases.of(), apart);
            case Proposition.SameValue same -> alike(same.one(), apart)
                    && (same.otherSubject() == null
                            || alike(same.otherSubject(), apart));
            case Proposition.StringInside inside ->
                    alike(inside.inner(), apart) && alike(inside.outer(), apart);
            // Which element holding the value is the last to, what some element of a
            // container meets, what an operation answered of something: each turns on
            // which element it is asked of, or on what nothing here reads. And which
            // strings a string is one of, which no model has been shown to ask of the
            // element a value is held by.
            case Proposition.LastToHold _, Proposition.Some _,
                 Proposition.OnAnApplication _, Proposition.SomeReachable _,
                 Proposition.Unread _, Proposition.Carried _,
                 Proposition.InTheStrings _ -> false;
        };
    }

    /** Whether {@code subject} is the value itself or a place of the input outside
     *  the elements. */
    private static boolean alike(DecisionSubject subject, Apart apart) {
        return subject instanceof DecisionSubject.AnInput(TermPath at, var _)
                && (apart.isTheValue(at) || outsideTheElements(at, apart));
    }

    /**
     * Whether the value at {@code at} is shown to be no value of one element of the
     * container counted over: read off none of them, or off what holds them all
     * ({@link NumericTerm.AmongTheElements#ofOnePlace}). A place nothing shows apart
     * from the elements is not.
     */
    private static boolean outsideTheElements(TermPath at, Apart apart) {
        return switch (NumericTerm.AmongTheElements.ofOnePlace(at, apart.counted())) {
            case NumericTerm.AmongTheElements.NoneOfThem _,
                 NumericTerm.AmongTheElements.AllOfThem _ -> true;
            case NumericTerm.AmongTheElements.ItAlone _,
                 NumericTerm.AmongTheElements.ThoseUnderItsKey _,
                 NumericTerm.AmongTheElements.Otherwise _ -> false;
        };
    }

    /**
     * Whether {@code number}, read as an element of the container counted over sees
     * it ({@link NumericTerm#amongTheElementsOf}), is the value itself, a number none
     * of the elements or all of them as one are read for, or one read off every
     * element holding the value at the place its key is read, across every occurrence
     * of the containers those stand in.
     */
    private static boolean alike(Quantity number, Apart apart) {
        if (!(number instanceof DecisionAtom.OfTheInput(NumericTerm term, var _))) {
            return false;
        }
        return switch (term.amongTheElementsOf(apart.counted())) {
            case NumericTerm.AmongTheElements.ItAlone _ ->
                    term instanceof NumericTerm.ValueOf(TermPath at)
                            && apart.isTheValue(at);
            case NumericTerm.AmongTheElements.NoneOfThem _,
                 NumericTerm.AmongTheElements.AllOfThem _ -> true;
            case NumericTerm.AmongTheElements.ThoseUnderItsKey key ->
                    key.selection() == null
                            && key.elements().standsAtTheSamePlaceOnEveryRow(
                                    apart.element())
                            && apart.filesUnderIt(key.key());
            case NumericTerm.AmongTheElements.Otherwise _ -> false;
        };
    }
}
