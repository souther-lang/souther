package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.carrier.Membership;
import souther.compiler.check.Carrier;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.TypeCardinality;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Position;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.meta.ModulePath;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A container the rules hold to more elements than a count is composed with is one the figure
 * stopped, and not one the model has none of: seventeen numbers, one of them above half of what
 * they come to — a hundred and sixteen noughts — is a container, and the composer, held to
 * sixteen, says so as the figure it stopped at.
 */
class AContainerPastTheMostAComposerHoldsIsStoppedAndNotAbsentTest {

    private record Read(RuleReadingSource rules, RuleReadingContext reading, InputDomain input,
                        TermPath xs, List<String> alikeAt, Quantities measuring) {

        void isStoppedAtTheFigure(TermRealizations.Realization composed) {
            TermRealizations.Realization.Stopped stopped = assertInstanceOf(
                    TermRealizations.Realization.Stopped.class, composed, composed::toString);
            assertTrue(stopped.met().figures().contains(
                    CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH), stopped.toString());
        }
    }

    private static Read read(String container, String... alikeAt) {
        Compilation compilation = ACompiledModel.compiles(Compilation.ofSources(List.of("""
                module g

                data V = { k: Int }

                data Apart = List<V> invariant List.allDistinctBy(.k, value)

                data Many = List<Int> invariant List.length(value) >= 17

                data Box = { xs: %s }

                data Ok

                behavior counted : (b: Box) -> Ok
                """.formatted(container)), ModulePath.EMPTY));
        String module = compilation.modules().get(0);
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        RuleReadingContext reading = RuleReadingContext.unshared(rules,
                ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        InputDomain input = InputDomain.of(compilation.db().ask(
                        new Bodies.DeclaredSignatures(module)).value().get("counted"), reading,
                TypeCardinality.Counts.workedOutIn(reading), Membership.none());
        TermPath xs = input.positions().stream().map(Position::path)
                .filter(each -> each.toString().equals("b.xs")).findFirst().orElseThrow();
        return new Read(rules, reading, input, xs, List.of(alikeAt), input.quantities(rules));
    }

    @Test
    void seventeenNumbersOneAboveHalfOfTheirTotalAreStoppedAtTheFigure() {
        Read read = read("Many");
        TermPath xs = read.xs();
        RuleReadingSource rules = read.rules();
        Quantities measuring = read.measuring();
        NumericTerm.ValueOf number = new NumericTerm.ValueOf(xs.element());
        NumericTerm total = NumericTerm.TakenOver.of(ValueName.Stdlib.operation("List", "sum"),
                new RunSource.ProjectedOccurrences(xs.element()), Type.INT, rules.inners(),
                rules.symbols());
        // the total less twice the number is below nought
        Proposition above = new Proposition.Compared(new Relation.Affine(new LinearForm<>(
                ExactRatio.ZERO, Map.of(new DecisionAtom.OfTheInput(total), ExactRatio.ONE,
                        new DecisionAtom.OfTheInput(number), ExactRatio.of(-2))), Rel.GE), false);
        RealizationTarget.ACount count = new RealizationTarget.ACount(CountedElements.of(
                "counted", Quantity.HowMany.meeting(new DecisionSubject.AnInput(xs), above),
                measuring, AnElementMeeting.UNREAD));
        SequencedMap<RealizationTarget, AskedAt> demands = new LinkedHashMap<>();
        demands.put(count, AskedAt.oneNumberOf(NumbersAskedFor.of(LevelRegion.point(
                new Level.OfTheQuantity(ExactRatio.ONE))), Count.of(1)));
        read.isStoppedAtTheFigure(CardinalityComposer.compose(
                read.input().typeAt(xs, rules), ElementRules.NONE, xs, List.of(count), List.of(),
                List.of(), demands, null, List.of(), List.of(), measuring, measuring.region(),
                read.reading()));
    }

    /**
     * So many alike and so many in all are one thing asked of a container, stopped where there is
     * one and the figure left it out: none holds more alike than it holds, nor two alike where
     * its elements are kept apart at what they are alike at, and no figure stopped those.
     */
    @Test
    void howManyAlikeAndHowManyInAllAreStoppedOnlyWhereAContainerHoldsBoth() {
        Read list = read("List<Int>");
        alike(list, 2, 17, true);
        alike(list, 17, 2, false);
        Read set = read("Set<Int>");
        alike(set, 1, 17, true);
        alike(set, 2, 17, false);
        Read byNumber = read("Apart", "k");
        alike(byNumber, 1, 17, true);
        alike(byNumber, 2, 17, false);
    }

    private static void alike(Read read, int often, int inAll, boolean stopped) {
        RealizationTarget.OfANumber alike = RealizationTarget.of(NumericTerm.Multiplicity.of(
                read.xs(), read.xs().element().then(read.alikeAt()))).orElseThrow();
        RealizationTarget.OfANumber holds =
                RealizationTarget.ofAPlace(new NumericTerm.ValueOf(read.xs()));
        SequencedMap<RealizationTarget, AskedAt> demands = new LinkedHashMap<>();
        demands.put(alike, asOften(often));
        demands.put(holds, asOften(inAll));
        TermRealizations.Realization composed = CardinalityComposer.composeAlike(
                read.input().typeAt(read.xs(), read.rules()), ElementRules.NONE, alike, holds,
                demands, read.measuring(), read.measuring().region(), read.reading());
        if (stopped) {
            read.isStoppedAtTheFigure(composed);
        } else {
            assertInstanceOf(TermRealizations.Realization.None.class, composed,
                    () -> often + " alike of " + inAll + ": " + composed);
        }
    }

    private static AskedAt asOften(int count) {
        return AskedAt.theClass(new NumericSet.At(Count.of(count)), Carrier.WHOLE);
    }
}
