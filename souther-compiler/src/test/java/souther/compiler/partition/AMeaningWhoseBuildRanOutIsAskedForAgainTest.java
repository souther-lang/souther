package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.DefaultStdlib;
import souther.compiler.TestDay;
import souther.compiler.carrier.Membership;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.Symbols;
import souther.compiler.check.TypeCardinality;
import souther.compiler.inputs.InputDomain;
import souther.compiler.observe.ObservedValue;
import souther.compiler.partition.Generator.CandidateCheck.Built;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What a template means is worked out once, and a build that ran out has not worked it out. */
class AMeaningWhoseBuildRanOutIsAskedForAgainTest {

    @Test
    void whatABuildSaidIsKeptAndThatItRanOutIsNot() {
        Deque<Built> builds = new ArrayDeque<>(List.of(new Built.RanOut(),
                new Built.Value(new ObservedValue.Integer(7))));
        WrittenOut writtenOut = new WrittenOut(oneNumber(), (_, _) -> builds.remove());
        FixtureTemplate template = FixtureTemplate.integer(1);

        assertEquals("1", writtenOut.of(0, template).meaning());
        assertEquals("7", writtenOut.of(0, template).meaning());
        assertEquals("7", writtenOut.of(0, template).meaning(), "and not built a third time");
    }

    private static MeasuredInput oneNumber() {
        RuleReadingSource rules = RuleReadings.ofNoClauseFiled(Symbols.none(DefaultStdlib.get()));
        RuleReadingContext reading =
                RuleReadingContext.unshared(rules, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        return MeasuredInput.of("fee", InputDomain.of(
                        List.of(new InputDomain.Parameter("days", null, Type.INT)), reading,
                        TypeCardinality.Counts.workedOutIn(reading), Membership.none())
                        .reading(rules),
                AxesATestWrote.asAMeasurement("fee", List.of()));
    }
}
