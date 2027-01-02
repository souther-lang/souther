package souther.compiler.meaning;

import souther.compiler.inputs.Case;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.HowItCameOut;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.TermPath;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * What a statement holds the values of the input to wherever it holds: which cases a value is, or
 * is not, and which truth a value is.
 *
 * <p>What every row the statement holds of is, and nothing that only some of them are. Read through
 * the whole of the statement and not off its outermost parts: where it is one of several things,
 * what it holds a value to is what each of them holds it to, taken together — the first term
 * where some {@code q} holds, or the first term where it does not, is the first term. A statement
 * one of whose ways says nothing of a value says nothing of it.
 *
 * <p>A value it holds to nothing is left out, so what is said is never more than what a row has to
 * be: where a statement is a relation, or one way of it does not ask which case a value is, the
 * row may be anything there.
 */
public final class CasesHeldTo {

    /** What one value of the input is held to. */
    public sealed interface Held {

        /** One of {@code cases}: one of some cases of a sum, holding a value or none. */
        record OneOf(CasesLeft cases) implements Held {

            public OneOf {
                Objects.requireNonNull(cases, "a value held to some cases is held to one at least");
            }
        }

        /** None of {@code cases}. */
        record NoneOf(CasesLeft cases) implements Held {

            public NoneOf {
                Objects.requireNonNull(cases, "a value held out of some cases is held out of one");
            }
        }

        /** The truth {@code holds}. */
        record ATruth(boolean holds) implements Held {}
    }

    /**
     * What is settled of each thing asked of one value: which case it is, and whether it holds.
     * What is settled of the one says nothing of the other.
     */
    private record Answers(HowItCameOut<Refinement> which, HowItCameOut<Boolean> truth) {

        static Answers ofWhichCase(HowItCameOut<Refinement> which) {
            return new Answers(which, HowItCameOut.noneOf(List.of()));
        }

        static Answers ofTheTruth(boolean holds) {
            return new Answers(HowItCameOut.noneOf(List.of()), HowItCameOut.as(holds));
        }

        Answers and(Answers other) {
            return new Answers(which.and(other.which), truth.and(other.truth));
        }

        Answers or(Answers other) {
            return new Answers(which.or(other.which), truth.or(other.truth));
        }

        /** Whether no value is so. */
        boolean isNone() {
            return which.isNone() || truth.isNone();
        }

        /** What the value is held to, or null where it is held to nothing: either truth is any. */
        Held held() {
            if (!which.isAny()) {
                CasesLeft cases = CasesLeft.ofEach(List.copyOf(which.outcomes()));
                return which.among() ? new Held.OneOf(cases) : new Held.NoneOf(cases);
            }
            return (truth.isAny() || truth.outcomes().size() > 1) ? null
                    : new Held.ATruth(truth.outcomes().contains(true));
        }
    }

    private CasesHeldTo() {
    }

    /**
     * What {@code stated} holds each value of the input to, by the position of the value, in the
     * order the statement names them.
     */
    public static Map<TermPath, Held> of(Proposition stated) {
        Map<TermPath, Held> out = new LinkedHashMap<>();
        StatementReading.<Optional<Map<TermPath, Answers>>>over(CasesHeldTo::heldTo).read(stated)
                .ifPresent(held -> held.forEach((at, each) -> out.put(at, each.held())));
        return Collections.unmodifiableMap(out);
    }

    /** The same, or none where {@code stated} holds nowhere. */
    private static Optional<Map<TermPath, Answers>> heldTo(
            Proposition stated, StatementReading<Optional<Map<TermPath, Answers>>> again) {
        return switch (stated) {
            case Proposition.WhereItAnswers where -> heldTo(
                    Proposition.all(List.of(where.answers(), where.states())), again);
            case Proposition.OfTheWays ways -> again.read(ways.written());
            case Proposition.All _ -> heldToByEvery(stated, again);
            case Proposition.Any _ -> heldToByAny(stated, again);
            default -> heldToAlone(stated);
        };
    }

    /** What the parts of {@code stated}, which holds where all of them do, hold a value to. */
    private static Optional<Map<TermPath, Answers>> heldToByEvery(
            Proposition stated, StatementReading<Optional<Map<TermPath, Answers>>> again) {
        Map<TermPath, Answers> out = new LinkedHashMap<>();
        for (Optional<Map<TermPath, Answers>> each : stated.overParts(again)) {
            if (each.isEmpty() || !holdBoth(out, each.get())) {
                return Optional.empty();
            }
        }
        return Optional.of(out);
    }

    /** Holds the values of {@code out} to {@code also} too, or answers false where one of them can
     *  be neither. */
    private static boolean holdBoth(Map<TermPath, Answers> out, Map<TermPath, Answers> also) {
        for (Map.Entry<TermPath, Answers> one : also.entrySet()) {
            if (out.merge(one.getKey(), one.getValue(), Answers::and).isNone()) {
                return false;
            }
        }
        return true;
    }

    /** What the parts of {@code stated}, which holds where one of them does, hold a value to. */
    private static Optional<Map<TermPath, Answers>> heldToByAny(
            Proposition stated, StatementReading<Optional<Map<TermPath, Answers>>> again) {
        Map<TermPath, Answers> out = null;
        for (Optional<Map<TermPath, Answers>> each : stated.overParts(again)) {
            if (each.isPresent()) {
                out = out == null ? each.get() : either(out, each.get());
            }
        }
        return Optional.ofNullable(out);
    }

    /** What a statement that is not read as its parts are holds a value to. */
    private static Optional<Map<TermPath, Answers>> heldToAlone(Proposition stated) {
        return switch (stated) {
            case Proposition.WhereItAnswers _, Proposition.OfTheWays _, Proposition.All _,
                 Proposition.Any _ ->
                    throw new IllegalArgumentException("a join is read as its parts are");
            case Proposition.Always(boolean holds) ->
                    holds ? Optional.of(new LinkedHashMap<>()) : Optional.empty();
            case Proposition.InCases(DecisionSubject.AnInput(TermPath of, var _), CasesLeft cases,
                    boolean holds, var _) -> Optional.of(one(of, Answers.ofWhichCase(holds
                            ? HowItCameOut.oneOf(cases.atoms())
                            : HowItCameOut.noneOf(cases.atoms()))));
            case Proposition.Present(DecisionSubject.AnInput(TermPath of, var _), boolean holds,
                    var _) -> Optional.of(one(of,
                    Answers.ofWhichCase(HowItCameOut.as(Refinement.of(new Case.Presence(holds))))));
            case Proposition.Truth(DecisionSubject.AnInput(TermPath of, var _), boolean holds,
                    var _) ->
                    Optional.of(one(of, Answers.ofTheTruth(holds)));
            // A count of statements holds no value to anything here: less than it may, never more.
            case Proposition.InCases _, Proposition.Present _, Proposition.Truth _,
                 Proposition.Compared _, Proposition.InTheStrings _, Proposition.SameValue _,                 Proposition.StringInside _, Proposition.LastToHold _, Proposition.Some _, Proposition.Carried _,
                 Proposition.SomeReachable _, Proposition.Unread _, Proposition.OnAnApplication _,
                 Proposition.SoManyHold _ ->
                    Optional.of(new LinkedHashMap<>());
        };
    }

    private static Map<TermPath, Answers> one(TermPath at, Answers held) {
        Map<TermPath, Answers> out = new LinkedHashMap<>();
        out.put(at, held);
        return out;
    }

    /** What {@code one} and {@code other} both hold a value to, each the statement on some rows. */
    private static Map<TermPath, Answers> either(Map<TermPath, Answers> one,
                                                 Map<TermPath, Answers> other) {
        Map<TermPath, Answers> out = new LinkedHashMap<>();
        one.forEach((at, held) -> {
            Answers both = other.containsKey(at) ? held.or(other.get(at)) : null;
            if (both != null && both.held() != null) {
                out.put(at, both);
            }
        });
        return out;
    }
}
