package souther.compiler.inputs;

import souther.compiler.check.BooleanMeaning;
import souther.compiler.check.CanonicalComparison;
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

import java.util.List;
import java.util.Objects;

/**
 * Which value an expression is, by how it is made of which values and not by where it is written
 * ({@link HowAValueIsMade}).
 *
 * <p>A name is the value it was given where the names that stand for it end, whether or not a name
 * on the way is a position of the input: what a helper makes of what it was handed is made of the
 * value it was handed. A {@code let} is what its body comes to. An expression whose parts run under
 * names it binds, and one that may answer twice with two values, is told by where it stands.
 *
 * <p>Asked of what the names are bound to and of nothing a reading says beside them: what was taken
 * on the way, and which of several values a name is read as, differ between readings in one
 * environment. So each value is made once in the environment it is read in.
 */
record ValueAsMade(Symbols symbols, DeclarationNewtypes newtypes)
        implements OfEachValue<Denotation, ValueRead> {

    ValueAsMade {
        Objects.requireNonNull(symbols, "a value is made of what its declarations say");
        Objects.requireNonNull(newtypes, "a value is made of what its declarations say");
    }

    @Override
    public ValueRead known(Denotation value) {
        return value.at().names().valuesAsWorkedOut().at(ValueRead.placeOf(value.value()));
    }

    @Override
    public void keep(Denotation value, ValueRead made) {
        value.at().names().valuesAsWorkedOut().keep(ValueRead.placeOf(value.value()), made);
    }

    @Override
    public NameMet nameMet(Denotation value) {
        return ValueRead.placeOf(value.value()) instanceof BindingId name
                ? new NameMet(name, value.at().names()) : null;
    }

    @Override
    public Step<Denotation, ValueRead> step(Denotation value) {
        Denotation at = value.at().names().reading().standing(value.value(), symbols, newtypes);
        Core node = Core.withoutStanding(at.value());
        if (node instanceof Core.Read name) {
            WhatANameIs held = at.at().names().holdingOf(name.binding());
            if (held.oneOf().isPresent() || held.given().isEmpty()) {
                return itself(at);
            }
            return switch (held.given().get().how()) {
                case GIVEN_BY_THE_BODY, BUILT_BY_AN_ATTEMPT, HANDED_OVER ->
                        standingFor(held.value());
                case OPENED_BY_AN_ARM -> new Step<>(List.of(held.value()),
                        option -> ValueRead.workedOut(new Held(), option));
            };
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

    /** What an option holds, which is a value of its own: which case it is says nothing of whether
     *  the option holds it. */
    private record Held() {}

    /** That one value is the same as another, or stands below it, on an order. */
    private record Stated(boolean below, TypeSymbol order, Core.BinaryReading opened) {}

    /** That what is denied does not hold. */
    private record Denied() {}

    /** {@code value} with a denial of it taken off: what it denies, where it is one. */
    static ValueRead undenied(ValueRead value) {
        return value.of(Denied.class) == null ? value : value.parts().getFirst();
    }

    private static ValueRead denied(ValueRead value) {
        return value.of(Denied.class) != null ? value.parts().getFirst()
                : ValueRead.workedOut(new Denied(), List.of(value));
    }

    /** That {@code left rel right}, as the value it is. */
    static ValueRead comparing(Rel rel, ValueRead left, ValueRead right) {
        return compared(ComparisonClaim.stating(rel), List.of(left, right),
                new AsValues(null, null));
    }

    /** What a comparison states, as the value it is: the six ways to write one come to two. */
    private record AsValues(TypeSymbol order, Core.BinaryReading opened)
            implements CanonicalComparison.Expression<ValueRead, ValueRead> {

        /** Which side of an equality a value is on says nothing about it. */
        @Override
        public ValueRead theSameValue(ValueRead left, ValueRead right) {
            return ValueRead.workedOutOfAPair(new Stated(false, order, opened), left, right);
        }

        @Override
        public ValueRead below(ValueRead left, ValueRead right) {
            return ValueRead.workedOut(new Stated(true, order, opened), List.of(left, right));
        }

        @Override
        public ValueRead denied(ValueRead statement) {
            return ValueAsMade.denied(statement);
        }
    }
}
