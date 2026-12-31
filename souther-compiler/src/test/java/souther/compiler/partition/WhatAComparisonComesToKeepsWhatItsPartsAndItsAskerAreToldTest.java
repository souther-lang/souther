package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.check.StatedComparison;
import souther.compiler.core.Core;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.WhyUnread;
import souther.compiler.types.ValueName;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A comparison read once for every reader of it is handed on with all the reading found: the call
 * a count in it was read off, to the comparison it is a side of; and asked of as a comparison, why
 * what it compares is not read, which a truth the same on every run does not say.
 */
class WhatAComparisonComesToKeepsWhatItsPartsAndItsAskerAreToldTest {

    /** What the comparison of {@code condition} no other comparison holds comes to. */
    private static Pullback.OnTheInput whole(String condition) {
        ReadComparisons read = ReadComparisons.ofTheAnalysis("""
                module w1
                behavior m : (xs: List<Int>) -> Bool
                let m (xs) = %s
                """.formatted(condition), "m");
        ComparisonReadings.Reading outer = read.comparisons().stream()
                .filter(each -> !(each.statement()
                        instanceof ComparisonReadings.Stated.AComparison(StatedComparison stated)
                        && Core.withoutStanding(stated.right()) instanceof Core.Int))
                .findFirst().orElseThrow();
        StatedComparison comparison = assertInstanceOf(
                ComparisonReadings.Stated.AComparison.class, outer.statement()).comparison();
        return Pullback.ofAComparisonOnTheInput(comparison, outer.reads(),
                read.inputs().reading(read.rules()));
    }

    @Test
    void aCountInAComparisonHeldAgainstATruthNamesTheCallItWasReadOff() {
        assertEquals(1, whole("(List.length(List.filter(x -> x > 3, xs)) > 2) == true")
                .readOff().size());
    }

    @Test
    void aComparisonTheSameOnEveryRunSaysWhyWhatItComparesIsNotRead() {
        Proposition.Unread unread = assertInstanceOf(Proposition.Unread.class,
                whole("String.trim(\"abc\") == \"abc\"").stated().proposition());
        assertEquals(new WhyUnread.NoFormOfWhatItAnswers(
                new ValueName.Stdlib.Operation("String", "trim")), unread.why());
    }
}
