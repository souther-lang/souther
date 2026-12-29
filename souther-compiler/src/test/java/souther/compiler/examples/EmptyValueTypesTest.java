package souther.compiler.examples;

import org.junit.jupiter.api.Test;

import souther.compiler.check.DeclarationKind;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.SumCases;
import souther.compiler.observe.Asserted;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.PathElement;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Two values holding nothing are of one type where some value could be of both, and where they are
 * not, the place inside the value is said.
 */
class EmptyValueTypesTest {

    private static final TypeSymbol.AtModule RED = named("Red");
    private static final TypeSymbol.AtModule BLUE = named("Blue");
    private static final TypeSymbol.AtModule GREEN = named("Green");
    private static final TypeSymbol.AtModule COLOUR = named("Colour");
    private static final TypeSymbol.AtModule COOL = named("Cool");

    /** {@code Colour} and {@code Cool} have {@code Blue} in common and no more. */
    private static final Map<TypeSymbol, List<TypeSymbol>> SUMS =
            Map.of(COLOUR, List.of(RED, BLUE), COOL, List.of(BLUE, GREEN));
    private static final DeclarationKinds KINDS =
            key -> List.of(COLOUR.key(), COOL.key()).contains(key) ? DeclarationKind.SUM : null;
    private static final EmptyValueTypes TYPES = new EmptyValueTypes(KINDS,
            sum -> SumCases.Cases.of(SUMS.get(sum), KINDS));

    private static final Asserted NONE = new Asserted.Value(new ObservedValue.Absent());
    private static final Asserted NO_ELEMENT = sequence();
    private static final Asserted NO_ENTRY = new Asserted.Entries(false, List.of());

    private static Asserted sequence(Asserted... elements) {
        return new Asserted.Elements(Asserted.Container.UNSTATED, List.of(elements));
    }

    private static TypeSymbol.AtModule named(String name) {
        return TypeSymbols.declared(new TypeKey("demo", name));
    }

    @Test
    void twoTypesAreOneWhereSomeValueCouldBeOfBoth() {
        record Case(Asserted value, Type stated, Type answered, boolean same) {}
        for (Case each : List.of(
                new Case(NONE, Type.option(Type.STRING), Type.option(Type.INT), false),
                new Case(NONE, Type.option(Type.NOTHING), Type.option(Type.INT), true),
                new Case(NONE, Type.option(Type.option(Type.INT)), Type.option(Type.INT), false),
                new Case(NONE, Type.option(Type.ref(RED)), Type.option(Type.ref(COLOUR)), true),
                new Case(NONE, Type.option(Type.ref(BLUE)), Type.option(Type.ref(RED)), false),
                new Case(NONE, Type.option(Type.ref(COLOUR)), Type.option(Type.ref(COOL)), true),
                new Case(NONE, Type.option(Type.ref(COOL)), Type.option(Type.ref(RED)), false),
                new Case(NO_ELEMENT, Type.list(Type.STRING), Type.list(Type.INT), false),
                new Case(NO_ELEMENT, Type.set(Type.STRING), Type.set(Type.INT), false),
                new Case(NO_ENTRY, Type.map(Type.INT, Type.STRING), Type.map(Type.INT, Type.INT),
                        false))) {
            assertEquals(each.same() ? null
                            : new EmptyValueTypes.Apart(List.of(), each.stated(), each.answered()),
                    TYPES.apart(each.value(), each.stated(), each.answered()), each::toString);
        }
    }

    /** Inside what holds something, at the place the walk reached it by. */
    @Test
    void aPartHoldingNothingIsFoundWhereverItStands() {
        Type text = Type.option(Type.STRING);
        Type number = Type.option(Type.INT);
        Asserted one = new Asserted.Value(new ObservedValue.Integer(1));

        record Holding(Asserted value, Type stated, Type answered, List<PathElement> at) {}
        for (Holding each : List.of(
                new Holding(new Asserted.Present(NONE), Type.option(text), Type.option(number),
                        List.of()),
                new Holding(new Asserted.Tuple(List.of(one, NONE)),
                        Type.tuple(List.of(Type.INT, text)), Type.tuple(List.of(Type.INT, number)),
                        List.of(new PathElement.Index(1))),
                new Holding(sequence(NONE), Type.list(text), Type.list(number),
                        List.of(new PathElement.Index(0))),
                new Holding(sequence(NONE), Type.set(text), Type.set(number), List.of()),
                new Holding(new Asserted.Entries(false, List.of(new Asserted.Entry(one, NONE))),
                        Type.map(Type.INT, text), Type.map(Type.INT, number),
                        List.of(new PathElement.Key(one))),
                new Holding(new Asserted.Entries(false, List.of(new Asserted.Entry(NONE, one))),
                        Type.map(text, Type.INT), Type.map(number, Type.INT), List.of()))) {
            // Where no step leads to the part, the types are those of what holds it.
            boolean reached = !each.at().isEmpty();
            assertEquals(new EmptyValueTypes.Apart(each.at(), reached ? text : each.stated(),
                            reached ? number : each.answered()),
                    TYPES.apart(each.value(), each.stated(), each.answered()), each::toString);
        }
    }
}
