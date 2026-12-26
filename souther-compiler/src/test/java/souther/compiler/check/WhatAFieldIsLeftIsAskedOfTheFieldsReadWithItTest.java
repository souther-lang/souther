package souther.compiler.check;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Where a number stops with some rules taken away, asked of the fields some rule reads together
 * with it, is where it stops in the whole declaration read again without those rules.
 *
 * <p>Over fields no rule relates, a chain of rules relating several, a field holding a record that
 * the outer rules read and one they do not, a choice, a hole at an end, and rules that leave no
 * value because of a field the question is not about.
 */
class WhatAFieldIsLeftIsAskedOfTheFieldsReadWithItTest {

    private static final String SOURCE = """
            module demo exposing ( Step, Span, Apart, Related, keep )

            data Step = Int
                invariant floor = value >= 1
                invariant hole = value /= 1

            data Span = { from: Int, to: Int }
                invariant start = from >= 0 && from /= 0
                invariant order = from + 5 <= to
                invariant last = to <= 90

            data Apart = { span: Span, one: Step, other: Step, a: Int, b: Int, name: String }
                invariant low = a >= 0
                invariant order = a <= b
                invariant high = b <= 10 && b /= 10
                invariant either = a >= 1 || a == 3
                invariant named = String.length(name) >= 2 && String.length(name) /= 2

            data Related = { span: Span, step: Step, limit: Int, free: Int }
                invariant within = span.to <= limit
                invariant most = limit <= 50 && limit /= 50
                invariant some = free >= 2 && free /= 2

            behavior keep : (r: Related) -> Related

            let keep (r) = r
            """;

    /** No value of {@code a} is left, and {@code b} has rules of its own beside it. */
    private static final String REFUSED = """
            module demo exposing ( Refused )

            data Refused = { a: Int, b: Int }
                invariant none = a > 1 && a < 0
                invariant some = b >= 0 && b /= 0
            """;

    /**
     * Every end with every part taken away. {@code apart} is whether any of them is answered by a
     * reading of less than the declaration, which none is where the rules leave no value or their
     * choices are not held apart.
     */
    @ParameterizedTest
    @CsvSource({"Apart, false, true", "Related, false, true", "Refused, false, false",
            "Apart, true, false"})
    void itStopsWhereTheWholeDeclarationReadAgainStopsIt(String declaration, boolean merging,
                                                         boolean apart) {
        FieldDomains reading = reading(declaration, merging
                ? ReadAs.MERGING_WHAT_A_CHOICE_LEAVES : ReadAs.THE_COMPILATION_DOES);
        List<FieldDomains.AboutOneCoordinate> about = reading.aboutOneCoordinate();

        boolean readLess = false;
        for (FieldDomains.AboutOneCoordinate asked : about) {
            for (FieldDomains.AboutOneCoordinate left : about) {
                Set<PartId<RuleRef.Invariant>> without = Set.of(left.part());
                FieldDomains whole = reading.leavingOut(without);
                List<FieldDomains> read = new ArrayList<>();
                assertEquals(whole.statedLeftAt(asked.at().position(), asked.at().of()),
                        reading.readAgain(InvariantChecker.Reach.withoutParts(without),
                                asked.at().position(), (here, path) -> {
                                    read.add(here);
                                    return here.statedLeftAt(path, asked.at().of());
                                }),
                        () -> asked.at() + " without " + left.part());
                readLess |= read.getFirst() != whole;
            }
        }
        assertEquals(apart, readLess);
    }

    /** What a field no rule of the record reads is left is its type's to say, so it is said once
     *  for every field of that type. */
    @Test
    void twoFieldsOfOneTypeAreAnsweredByOneReading() {
        FieldDomains reading = reading("Apart", ReadAs.THE_COMPILATION_DOES);
        InvariantChecker.Reach withoutTheStep = InvariantChecker.Reach.withoutClausesOf(
                Set.of(TypeSymbols.declared(new TypeKey("demo", "Step"))));

        List<FieldDomains> read = new ArrayList<>();
        for (String field : List.of("one", "other")) {
            reading.readAgain(withoutTheStep, RuleKey.of(field), (here, _) -> {
                read.add(here);
                return null;
            });
        }

        assertSame(read.get(0), read.get(1));
    }

    private static FieldDomains reading(String declaration, ReadingPolicy policy) {
        if (declaration.equals("Refused")) {
            Compilation refused = Compilation.ofSource(REFUSED, "Main");
            ACompiledModel.refusedWith(List.of("E1013"), refused);
            return read(refused, declaration, policy);
        }
        Compilation checked = Compilation.ofSource(SOURCE, "Main");
        ACompiledModel.checks(checked);
        return read(checked, declaration, policy);
    }

    private static FieldDomains read(Compilation compilation, String declaration,
                                     ReadingPolicy policy) {
        return FieldDomains.of(TypeSymbols.declared(new TypeKey("demo", declaration)),
                RuleReadingContext.unshared(
                        RuleReadings.of(compilation, compilation.modules().get(0)),
                        policy, TestDay.TODAY));
    }
}
