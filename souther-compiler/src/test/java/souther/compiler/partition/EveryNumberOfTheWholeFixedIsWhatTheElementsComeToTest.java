package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.carrier.Membership;
import souther.compiler.check.DeclaredSig;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.TypeCardinality;
import souther.compiler.check.TypeView;
import souther.compiler.inputs.ElementProjection;
import souther.compiler.inputs.ElementValue;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Position;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Relation;
import souther.compiler.meta.ModulePath;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.observe.ObservedValue;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What {@link ContainerAsAWhole.Fixed} hands over comes to every number of the whole it fixed, and
 * a group of elements is read with those numbers where they are fixed.
 *
 * <p>Two totals of one place — what the numbers come to, and what each plus one comes to — are
 * one number of the place for so many elements, and the two agree or no elements meet both. The
 * oracle is the arithmetic: each total worked out of the values handed back, and the two agreeing
 * exactly where the second is the first and one for each element.
 */
class EveryNumberOfTheWholeFixedIsWhatTheElementsComeToTest {

    private static final String SOURCE = """
            module g

            data Ok

            behavior counted : (xs: List<Int>) -> Ok
            """;

    private record Read(Quantities measuring, RuleReadingContext reading, TermPath xs,
                        TypeView view, NumericTerm total, NumericTerm totalOfEachAndOne) {}

    private static Read read() {
        Compilation compilation = ACompiledModel.compiles(
                Compilation.ofSources(List.of(SOURCE), ModulePath.EMPTY));
        String module = compilation.modules().get(0);
        Map<String, DeclaredSig> sigs =
                compilation.db().ask(new Bodies.DeclaredSignatures(module)).value();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        RuleReadingContext reading = RuleReadingContext.unshared(rules,
                ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        InputDomain input = InputDomain.of(sigs.get("counted"), reading,
                TypeCardinality.Counts.workedOutIn(reading), Membership.none());
        TermPath xs = input.positions().stream().map(Position::path)
                .filter(each -> each.toString().equals("xs")).findFirst().orElseThrow();
        ValueName.Stdlib sum = ValueName.Stdlib.operation("List", "sum");
        NumericTerm total = NumericTerm.TakenOver.of(sum,
                new RunSource.ProjectedOccurrences(xs.element()), Type.INT, rules.inners(),
                rules.symbols());
        ElementValue eachAndOne = new ElementValue.Affine(new LinearForm<>(ExactRatio.ONE,
                Map.of(ElementProjection.ofFields(List.of()), ExactRatio.ONE)));
        NumericTerm totalOfEachAndOne = NumericTerm.TakenOver.of(sum,
                new RunSource.ComputedOccurrences(xs.element(), eachAndOne, Type.INT, null),
                Type.INT, rules.inners(), rules.symbols());
        TypeView view = TypeView.of(new Type.ListOf(Type.INT), rules.inners(), rules.symbols(),
                rules.kinds(), rules.sums());
        return new Read(input.quantities(rules), reading, xs, view, total, totalOfEachAndOne);
    }

    private static ContainerAsAWhole.ATotal asked(Read read, NumericTerm term, long at) {
        return new ContainerAsAWhole.ATotal(term, new NumericSet.At(Count.of(at)), Count.of(at),
                read.measuring().ordersOf(term));
    }

    /** Elements nothing keeps apart. */
    private static ElementsSideBySide anyBesideAny(RuleReadingContext reading) {
        return new ElementsSideBySide(Type.INT, List.of(), reading);
    }

    private static ContainerAsAWhole whole(Read read, List<ContainerAsAWhole.ATotal> totals,
                                           long many) {
        ContainerAsAWhole whole = ContainerAsAWhole.of(read.xs(), read.view(), true, List.of(),
                totals,
                Map.of(), new NumericSet.At(Count.of(many)), read.measuring(),
                read.measuring().region(), read.reading());
        assertNotNull(whole, "whole numbers are fixed");
        return whole;
    }

    /** Elements drawn each on its own, each starting from where it was drawn or from any of those
     *  it answers {@code alike} to. */
    private static ContainerAsAWhole.Drawn drawn(List<ObservedValue> elements,
                                                 List<List<ObservedValue>> alike) {
        ElementsSideBySide.Way way = new ElementsSideBySide.Way(null, alike);
        return ContainerAsAWhole.Drawn.of(
                new ElementsSideBySide.Placed(List.of(way), elements, List.of(elements)),
                List.of(new ElementsSideBySide.InOneOf(List.of(way))), null, _ -> null,
                _ -> true, _ -> true);
    }

    private static ContainerAsAWhole.Drawn drawn(List<ObservedValue> elements) {
        return drawn(elements, elements.stream().map(List::of).toList());
    }

    /** {@code drawn} moved to come to what {@code fixed} fixes, in {@code region}, each element of
     *  {@code xs} a whole number: the turns {@code turns} part the runs. */
    private static List<ObservedValue> spread(Read read, ContainerAsAWhole.Fixed fixed,
                                              SearchRegion region, ContainerAsAWhole.Drawn drawn,
                                              List<TurningPlace<ExactRatio>> turns) {
        return fixed.holding(region, drawn.holds()).spread(drawn, _ -> turns,
                List.of(read.xs().element()), anyBesideAny(read.reading()),
                _ -> { });
    }

    private static long totalOf(List<ObservedValue> values, long eachAdds) {
        long out = 0;
        for (ObservedValue each : values) {
            out += ((ObservedValue.Integer) each).value() + eachAdds;
        }
        return out;
    }

    /**
     * Every choice of the two totals for two elements: the elements handed back come to both,
     * and where the second is not the first and two, none are handed back and the choice is said
     * to ask two things of the place.
     */
    @Test
    void twoTotalsOfOnePlaceAreMetTogetherOrNotAtAll() {
        Read read = read();
        ContainerAsAWhole.Drawn drawn = drawn(List.of(new ObservedValue.Integer(0),
                new ObservedValue.Integer(0)));
        int met = 0;
        int refused = 0;
        List<List<Place>> every = new ArrayList<>();
        List<ContainerAsAWhole> wholes = new ArrayList<>();
        for (long second : List.of(6L, 7L, 8L)) {
            ContainerAsAWhole whole = whole(read, List.of(asked(read, read.total(), 5),
                    asked(read, read.totalOfEachAndOne(), second)), 2);
            for (List<Place> chosen : whole.choices().each()) {
                every.add(chosen);
                wholes.add(whole);
            }
        }
        assertEquals(3, every.size(), "one choice of each pair");
        for (int each = 0; each < every.size(); each++) {
            List<Place> chosen = every.get(each);
            ContainerAsAWhole whole = wholes.get(each);
            ContainerAsAWhole.Fixed fixed = whole.at(chosen);
            Map<NumericTerm, Place> at = fixed.beside(Map.of());
            long first = Count.number(at.get(read.total())).at().longValueExact();
            long second = Count.number(at.get(read.totalOfEachAndOne())).at().longValueExact();
            boolean agree = second == first + 2;
            assertEquals(agree, fixed.comesTogetherIn(2), chosen::toString);
            List<ObservedValue> values = spread(read, fixed, read.measuring().region(), drawn,
                    List.of());
            if (agree) {
                assertNotNull(values, chosen::toString);
                assertEquals(first, totalOf(values, 0), "the first total, read back");
                assertEquals(second, totalOf(values, 1), "the second total, read back");
                met++;
            } else {
                assertNull(values, chosen::toString);
                refused++;
            }
        }
        assertEquals(1, met, "five and seven agree");
        assertEquals(2, refused, "five and six, five and eight do not");
    }

    /** Where the region leaves the place nothing, there is no run to move an element inside, and
     *  no elements are handed back: nothing left is not every number. */
    @Test
    void aPlaceTheRegionLeavesNothingMovesNoElement() {
        Read read = read();
        ContainerAsAWhole whole = whole(read, List.of(asked(read, read.total(), 5)), 2);
        ContainerAsAWhole.Fixed fixed = whole.at(whole.choices().each().getFirst());
        NumericTerm.ValueOf number = new NumericTerm.ValueOf(read.xs().element());
        SearchRegion nothing = read.measuring().region()
                .assuming(new LinearForm<>(ExactRatio.of(-10), Map.of(number, ExactRatio.ONE)),
                        Rel.GT).taken()
                .assuming(LinearForm.atom(number), Rel.LT).taken();
        assertNull(spread(read, fixed, nothing, drawn(List.of(new ObservedValue.Integer(0),
                new ObservedValue.Integer(0))), List.of()));
    }

    /**
     * A total the elements reach only from a start between the furthest ones is reached from it:
     * one element coming to five, alike to the statements at nought, five and ten, each a place
     * they turn at, is five — whichever of the three it tries first.
     */
    @Test
    void aTotalOnlyAStartBetweenTheFurthestReachesIsReachedFromIt() {
        Read read = read();
        ContainerAsAWhole whole = whole(read, List.of(asked(read, read.total(), 5)), 1);
        ContainerAsAWhole.Fixed fixed = whole.at(whole.choices().each().getFirst());
        List<ObservedValue> alike = List.of(new ObservedValue.Integer(0),
                new ObservedValue.Integer(5), new ObservedValue.Integer(10));
        List<TurningPlace<ExactRatio>> turns = Stream.of(0, 5, 10)
                .map(at -> new TurningPlace<>(ExactRatio.of(at), Rel.EQ)).toList();
        for (ObservedValue from : alike) {
            assertEquals(List.of(new ObservedValue.Integer(5)), spread(read, fixed,
                    read.measuring().region(), drawn(List.of(from), List.of(alike)), turns),
                    "tried first from " + from);
        }
    }

    /**
     * An element is moved exactly through the whole numbers answered as the one it holds is: to
     * those with none between them answered the other way, a place no whole number stands at
     * parting none that are answered alike.
     */
    @Test
    void anElementIsMovedAsFarAsItsAnswersStayTheSame() {
        Read read = read();
        for (long to = 0; to <= 4; to++) {
            ContainerAsAWhole whole = whole(read, List.of(asked(read, read.total(), to)), 1);
            ContainerAsAWhole.Fixed fixed = whole.at(whole.choices().each().getFirst());
            for (TurningPlace<ExactRatio> turn : Stream.of(Rel.values()).flatMap(rel ->
                    Stream.of(ExactRatio.of(2), ExactRatio.of(new BigDecimal("2.5")))
                            .map(at -> new TurningPlace<>(at, rel))).toList()) {
                for (long from = 0; from <= 4; from++) {
                    boolean alike = LongStream.rangeClosed(Math.min(from, to), Math.max(from, to))
                            .mapToObj(each -> turn.holding().holds(
                                    ExactRatio.of(each).compareTo(turn.at())))
                            .distinct().count() == 1;
                    assertEquals(alike, spread(read, fixed, read.measuring().region(),
                                    drawn(List.of(new ObservedValue.Integer(from))),
                                    List.of(turn)) != null,
                            turn + " from " + from + " to " + to);
                }
            }
        }
    }

    /**
     * Elements kept apart are moved to come to a total still apart: two numbers drawn at minus
     * one and nought, coming to nought, are not both moved to nought — the last moved where it
     * started leaves the first nothing but the value it holds, and is moved on.
     */
    @Test
    void elementsKeptApartAreMovedToComeToATotalStillApart() {
        Read read = read();
        ContainerAsAWhole whole = whole(read, List.of(asked(read, read.total(), 0)), 2);
        ContainerAsAWhole.Fixed fixed = whole.at(whole.choices().each().getFirst());
        ContainerAsAWhole.Drawn drawn = drawn(List.of(new ObservedValue.Integer(-1),
                new ObservedValue.Integer(0)));
        List<ObservedValue> together = spread(read, fixed, read.measuring().region(), drawn,
                List.of());
        assertNotNull(together, "the control: alike, they come to nought");
        List<ObservedValue> apart = fixed.holding(read.measuring().region(), 2).spread(drawn,
                _ -> List.of(), List.of(read.xs().element()),
                new ElementsSideBySide(Type.INT, List.of(List.of()), read.reading()),
                _ -> { });
        assertNotNull(apart, "two numbers apart come to nought");
        assertEquals(0, totalOf(apart, 0), "what they come to, read back: " + apart);
        assertTrue(!apart.get(0).equals(apart.get(1)), "and they are apart: " + apart);
    }

    /**
     * A group read with the numbers of the whole fixed answers what it answers in a container
     * coming to them: one element of nought, in a container of one element fixed to come to a
     * hundred, is not at or above half of it — though alone it is half of what it comes to.
     */
    @Test
    void aGroupIsReadWithTheTotalFixedAndNotWithWhatItComesTo() {
        Read read = read();
        ContainerAsAWhole whole = whole(read, List.of(asked(read, read.total(), 100)), 1);
        ContainerAsAWhole.Fixed fixed = whole.at(whole.choices().each().getFirst());
        NumericTerm.ValueOf number = new NumericTerm.ValueOf(read.xs().element());
        // the total less twice the number is not above nought
        AStatementAtARow atOrAboveHalf = AStatementAtARow.of(new Proposition.Compared(
                new Relation.Affine(new LinearForm<>(ExactRatio.ZERO, Map.of(
                        new DecisionAtom.OfTheInput(read.total()), ExactRatio.ONE,
                        new DecisionAtom.OfTheInput(number), ExactRatio.of(-2))), Rel.GT),
                false), "counted", read.measuring());
        BorderQuantity.Observation alone = ElementValues.holding(read.xs(), read.reading(),
                new Type.ListOf(Type.INT), List.of(new ObservedValue.Integer(0)));
        assertInstanceOf(AStatementAtARow.Answer.Holds.class, atOrAboveHalf.at(alone),
                "the control: alone, nought is half of what it comes to");
        assertInstanceOf(AStatementAtARow.Answer.Fails.class, atOrAboveHalf.at(
                        CardinalityComposer.withNumbersBeside(alone, fixed.beside(Map.of()))),
                "read with the total fixed at a hundred");
        assertNull(whole.ofNone(), "and the container of none does not come to a hundred");
        ContainerAsAWhole.Fixed none = whole(read, List.of(asked(read, read.total(), 0)), 1)
                .ofNone();
        assertNotNull(none, "where nought is asked, it does");
        assertTrue(none.holding(read.measuring().region(), 0).admits(List.of(), List.of(),
                anyBesideAny(read.reading())), "and the region leaves it");
    }

    /**
     * Totals of two places of each element: an element moved at the first place keeps what it
     * was moved to while it is moved at the second, though it starts from a value it answers
     * alike to that holds something else at the first.
     */
    @Test
    void anElementMovedAtOnePlaceKeepsItWhileItIsMovedAtAnother() {
        Compilation compilation = ACompiledModel.compiles(Compilation.ofSources(List.of("""
                module g

                data Line = { a: Int, q: Int }
                data Ok

                behavior counted : (ys: List<Line>) -> Ok
                """), ModulePath.EMPTY));
        String module = compilation.modules().get(0);
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        RuleReadingContext reading = RuleReadingContext.unshared(rules,
                ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        InputDomain input = InputDomain.of(compilation.db().ask(
                        new Bodies.DeclaredSignatures(module)).value().get("counted"), reading,
                TypeCardinality.Counts.workedOutIn(reading), Membership.none());
        Quantities measuring = input.quantities(rules);
        TermPath ys = TermPath.of("ys");
        ValueName.Stdlib sum = ValueName.Stdlib.operation("List", "sum");
        NumericTerm ofA = NumericTerm.TakenOver.of(sum, new RunSource.ProjectedOccurrences(
                ys.element().then("a")), Type.INT, rules.inners(), rules.symbols());
        NumericTerm ofQ = NumericTerm.TakenOver.of(sum, new RunSource.ProjectedOccurrences(
                ys.element().then("q")), Type.INT, rules.inners(), rules.symbols());
        Type lines = input.typeAt(ys, rules);
        ContainerAsAWhole whole = ContainerAsAWhole.of(ys, TypeView.of(lines, rules.inners(),
                        rules.symbols(), rules.kinds(), rules.sums()), true, List.of(),
                List.of(new ContainerAsAWhole.ATotal(ofA, new NumericSet.At(Count.of(0)),
                                Count.of(0), measuring.ordersOf(ofA)),
                        new ContainerAsAWhole.ATotal(ofQ, new NumericSet.At(Count.of(2)),
                                Count.of(2), measuring.ordersOf(ofQ))),
                Map.of(), new NumericSet.At(Count.of(2)), measuring, measuring.region(), reading);
        assertNotNull(whole);
        ContainerAsAWhole.Fixed fixed = whole.at(whole.choices().each().getFirst());
        ObservedValue nought = element(0, 0);
        ObservedValue five = element(5, 0);
        // the first starts from nought or five, alike to the statements; the second from one
        List<ObservedValue> values = fixed.holding(measuring.region(), 2).spread(
                drawn(List.of(nought, element(1, 0)),
                        List.of(List.of(nought, five), List.of(element(1, 0)))), _ -> List.of(),
                List.of(ys.element().then("a"), ys.element().then("q")),
                new ElementsSideBySide(input.typeAt(ys.element(), rules), List.of(), reading),
                _ -> { });
        assertNotNull(values, "two elements come to nought at a and two at q");
        long a = 0;
        long q = 0;
        for (ObservedValue each : values) {
            Map<String, ObservedValue> fields = ((ObservedValue.Constructed) each).fields();
            a += ((ObservedValue.Integer) fields.get("a")).value();
            q += ((ObservedValue.Integer) fields.get("q")).value();
        }
        assertEquals(0, a, "what the elements come to at a, read back: " + values);
        assertEquals(2, q, "what they come to at q, read back: " + values);
    }

    private static ObservedValue element(long a, long q) {
        return new ObservedValue.Constructed(TypeSymbols.declared(new TypeKey("g", "Line")),
                Map.of("a", new ObservedValue.Integer(a), "q", new ObservedValue.Integer(q)));
    }
}
