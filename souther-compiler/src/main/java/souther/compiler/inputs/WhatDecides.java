package souther.compiler.inputs;

import souther.compiler.check.BooleanMeaning;
import souther.compiler.check.CanonicalComparison;
import souther.compiler.check.Choice;
import souther.compiler.check.ComparisonClaim;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.HowAValueIsMade;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.numeric.Rel;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a run asks to find the arm of a choice it takes: a value.
 *
 * <p>A value has one answer on a run. So two choices that ask one value are decided together,
 * wherever each is written and however each names its arms, and a reading on an arm of one of them
 * holds what that arm settled of it ({@link #settledBy}) against the arms of the other. A condition
 * and its denial ask one value, and come out on opposite sides of it.
 *
 * @param value the value asked: the condition of an {@code if} with its denials taken off, what a
 *           {@code match} matches, the construction that is attempted, or the call whose answer is
 *           defined by cases
 */
public record WhatDecides(ValueRead value) implements ChoicesTaken.Settled {

    public WhatDecides {
        Objects.requireNonNull(value, "a choice is decided by a value");
    }

    /** What decides {@code choice}; null where it is no choice. */
    public static WhatDecides of(Denotation choice, Symbols symbols, DeclarationNewtypes newtypes) {
        Core fork = Core.withoutStanding(choice.value());
        if (Choice.of(fork) == null) {
            return null;
        }
        Core asked = switch (fork) {
            case Core.If iff -> iff.cond();
            case Core.Match match -> match.scrutinee();
            case Core.IfConstructed attempt -> attempt.construct();
            default -> fork;
        };
        return new WhatDecides(undenied(new ByHowItIsMade(symbols, newtypes).of(
                new Denotation(asked, choice.at()))));
    }

    /** That the run built what an attempt names, as an outcome beside the clauses it departs by. */
    private enum Attempted { BUILT }

    /**
     * What taking the arm {@code by} decides settles, of a choice read in {@code at}: of which
     * values, and how each came out.
     *
     * <p>The cases of a {@code match} are tried in order, so an arm is taken on the cases it names
     * that none before it does. A case of a definition the library writes is reached where the
     * values the call was given stand as it says, which is a comparison of each two of them.
     */
    static Map<WhatDecides, HowItCameOut> settledBy(Choice.Decides by, InputReads at,
                                                    Symbols symbols,
                                                    DeclarationNewtypes newtypes) {
        ByHowItIsMade values = new ByHowItIsMade(symbols, newtypes);
        return switch (by) {
            case Choice.Decides.ACondition(Core.If fork, boolean holding) ->
                    aTruth(values.of(new Denotation(fork.cond(), at)), holding);
            case Choice.Decides.ACase(Core.Match match, Core.Case arm) ->
                    of(values.of(new Denotation(match.scrutinee(), at)), casesOf(match, arm));
            case Choice.Decides.ItWasBuilt(Core.IfConstructed attempt) ->
                    of(values.of(new Denotation(attempt.construct(), at)),
                            HowItCameOut.as(Attempted.BUILT));
            case Choice.Decides.ItDeparted(Core.IfConstructed attempt, Core.ElseArm on) ->
                    of(values.of(new Denotation(attempt.construct(), at)), departing(attempt, on));
            case Choice.Decides.ByArgumentRelations(List<Choice.ArgumentRelation> relations) -> {
                Map<WhatDecides, HowItCameOut> out = new HashMap<>();
                for (Choice.ArgumentRelation each : relations) {
                    if (each.left() != null && each.right() != null) {
                        aTruth(comparing(each.rel(), values.of(new Denotation(each.left(), at)),
                                values.of(new Denotation(each.right(), at))), true)
                                .forEach((what, how) -> out.merge(what, how, HowItCameOut::and));
                    }
                }
                yield out;
            }
        };
    }

    private static Map<WhatDecides, HowItCameOut> of(ValueRead value, HowItCameOut how) {
        return how == null ? Map.of() : Map.of(new WhatDecides(value), how);
    }

    private static Map<WhatDecides, HowItCameOut> aTruth(ValueRead value, boolean holding) {
        ValueRead asked = undenied(value);
        return of(asked, HowItCameOut.as(asked == value ? holding : !holding));
    }

    /** The cases {@code arm} is taken on; null where what it names is not known as cases. */
    private static HowItCameOut casesOf(Core.Match match, Core.Case arm) {
        List<Object> before = new ArrayList<>();
        for (Core.Case each : match.cases()) {
            if (each == arm) {
                break;
            }
            CasesLeft named = each.pattern() == null ? null : CasesLeft.selectedBy(each.pattern());
            if (named != null) {
                before.addAll(named.atoms());
            }
        }
        if (arm.pattern() == null) {
            return HowItCameOut.noneOf(before);
        }
        CasesLeft named = CasesLeft.selectedBy(arm.pattern());
        return named == null ? null
                : HowItCameOut.oneOf(named.atoms()).and(HowItCameOut.noneOf(before));
    }

    private static HowItCameOut departing(Core.IfConstructed attempt, Core.ElseArm on) {
        if (on.clause().isPresent()) {
            return HowItCameOut.as(on.clause().get());
        }
        List<Object> others = new ArrayList<>(List.of(Attempted.BUILT));
        attempt.els().forEach(each -> each.clause().ifPresent(others::add));
        return HowItCameOut.noneOf(others);
    }

    /** That one value is the same as another, or stands below it, on an order. */
    private record Stated(boolean below, TypeSymbol order, Core.BinaryReading opened) {}

    /** That what is denied does not hold. */
    private record Denied() {}

    private static ValueRead undenied(ValueRead value) {
        return value.of(Denied.class) == null ? value : value.parts().getFirst();
    }

    private static ValueRead denied(ValueRead value) {
        return value.of(Denied.class) != null ? value.parts().getFirst()
                : ValueRead.workedOut(new Denied(), List.of(value));
    }

    private static ValueRead comparing(Rel rel, ValueRead left, ValueRead right) {
        AsValues as = new AsValues(null, null);
        return switch (rel) {
            case LT -> as.below(left, right);
            case GT -> as.below(right, left);
            case LE -> as.denied(as.below(right, left));
            case GE -> as.denied(as.below(left, right));
            case EQ -> as.theSameValue(left, right);
            case NE -> as.denied(as.theSameValue(left, right));
        };
    }

    /** What a comparison states, as the value it is: the six ways to write one come to two. */
    private record AsValues(TypeSymbol order, Core.BinaryReading opened)
            implements CanonicalComparison.Expression<ValueRead, ValueRead> {

        /** Which side of an equality a value is on says nothing about it. */
        @Override
        public ValueRead theSameValue(ValueRead left, ValueRead right) {
            return ValueRead.workedOut(new Stated(false, order, opened),
                    left.hashCode() <= right.hashCode() ? List.of(left, right)
                            : List.of(right, left));
        }

        @Override
        public ValueRead below(ValueRead left, ValueRead right) {
            return ValueRead.workedOut(new Stated(true, order, opened), List.of(left, right));
        }

        @Override
        public ValueRead denied(ValueRead statement) {
            return WhatDecides.denied(statement);
        }
    }

    /**
     * Which value an expression is, by how it is made of which values and not by where it is
     * written ({@link HowAValueIsMade}).
     *
     * <p>A name is the value it was given where the names that stand for it end, whether or not a
     * name on the way is a position of the input: what a helper makes of what it was handed is made
     * of the value it was handed. A {@code let} is what its body comes to. An expression whose
     * parts run under names it binds, and one that may answer twice with two values, is told by
     * where it stands.
     *
     * <p>Asked of what the names are bound to and of nothing a reading says beside them: what was
     * taken on the way, and which of several values a name is read as, differ between readings in
     * one environment. So each value is made once in the environment it is read in.
     */
    private record ByHowItIsMade(Symbols symbols, DeclarationNewtypes newtypes)
            implements OfEachValue<Denotation, ValueRead> {

        private ByHowItIsMade {
            Objects.requireNonNull(symbols, "a value is made of what its declarations say");
            Objects.requireNonNull(newtypes, "a value is made of what its declarations say");
        }

        /** What is kept under: a list of no elements is another list at another type. */
        private static Object placeOf(Denotation value) {
            return (Core.withoutStanding(value.value()) instanceof Core.ListLit list
                    && list.elements().isEmpty()) ? value.value()
                    : ValueRead.placeOf(value.value());
        }

        @Override
        public ValueRead known(Denotation value) {
            return value.at().names().valuesAsWorkedOut().at(placeOf(value));
        }

        @Override
        public void keep(Denotation value, ValueRead made) {
            value.at().names().valuesAsWorkedOut().keep(placeOf(value), made);
        }

        @Override
        public NameMet nameMet(Denotation value) {
            return placeOf(value) instanceof BindingId name
                    ? new NameMet(name, value.at().names()) : null;
        }

        @Override
        public Step<Denotation, ValueRead> step(Denotation value) {
            Denotation at = value.at().names().reading().standing(value.value(), symbols, newtypes);
            Core node = Core.withoutStanding(at.value());
            if (node instanceof Core.Read name) {
                WhatANameIs held = at.at().names().holdingOf(name.binding());
                return (held.oneOf().isPresent() || held.value() == null) ? itself(at)
                        : standingFor(held.value());
            }
            if (node.type() == Type.BOOL && BooleanMeaning.underADenial(node, true).orElse(null)
                    instanceof BooleanMeaning.UnderADenial(Core part, boolean positive)) {
                Denotation under = new Denotation(part, at.at());
                return positive ? standingFor(under)
                        : new Step<>(List.of(under), made -> denied(made.getFirst()));
            }
            HowAValueIsMade.Of made = HowAValueIsMade.of(at.value());
            if (made == null || (made.how() instanceof HowAValueIsMade.Called
                    && !isOneAnswerOf(made.parts(), at))) {
                return itself(at);
            }
            List<Denotation> parts = made.parts().stream()
                    .map(each -> new Denotation(each, at.at())).toList();
            return new Step<>(parts, made.how()
                    instanceof HowAValueIsMade.Compared(var claim, var order, var opened)
                    ? of -> compared(claim, of, new AsValues(order, opened))
                    : of -> ValueRead.workedOut(made.how(), of));
        }

        private static ValueRead compared(ComparisonClaim claim, List<ValueRead> of,
                                          AsValues as) {
            return claim.canonical(of.getFirst(), of.getLast()).expressedAs(as);
        }

        private static Step<Denotation, ValueRead> standingFor(Denotation value) {
            return new Step<>(List.of(value), List::getFirst);
        }

        private static Step<Denotation, ValueRead> itself(Denotation value) {
            return new Step<>(List.of(), _ -> value.what());
        }

        /** Whether what a call works out of {@code args} is one answer wherever it is made of them:
         *  what a function among them asks for one call, it asks again for another. */
        private boolean isOneAnswerOf(List<Core> args, Denotation call) {
            return args.stream().allMatch(each -> WhatABodyReads.appliesToOneAnswer(
                    call.at().standing(each, symbols, newtypes).value()));
        }
    }
}
