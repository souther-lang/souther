package souther.compiler.inputs;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.TypeCardinality;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;

import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A list no two of whose elements share a value holds no more of them than there are such values,
 * whichever value's rules keep them apart.
 */
class AListHoldsNoMoreThanTheValuesItIsKeptApartAtTest {

    /** Where the size of each list of the input stops, by where the list is. */
    private static Map<String, Endpoint> mostOf(String declared, String input) {
        Compilation compilation = ACompiledModel.answered("""
                module bounded

                %s

                data Ok

                behavior f : (x: %s) -> Ok
                """.formatted(declared, input));
        RuleReadingContext reading = RuleReadingContext.unshared(
                RuleReadings.of(compilation, "bounded"), ReadAs.THE_COMPILATION_DOES,
                TestDay.TODAY);
        Map<String, Endpoint> out = new TreeMap<>();
        for (var at : InputDomain.of(compilation.db().ask(new Bodies.DeclaredSignatures("bounded"))
                        .value().get("f"), reading,
                TypeCardinality.Counts.workedOutIn(reading),
                souther.compiler.carrier.Membership.none()).positions()) {
            at.bounds().stream().filter(each -> each.term().toString().startsWith("List.length("))
                    .forEach(each -> out.put(at.path().toString(), each.admissible().max()));
        }
        return out;
    }

    /** The place with the fewest values is the one that decides. */
    @Test
    void theFewestOfSeveralPlacesDecide() {
        assertEquals(Map.of("x", Endpoint.inclusive(Count.of(2))), mostOf("""
                data Side = One | Other | Neither
                data V = { side: Side, on: Bool, n: Int }
                data Vs = List<V>
                    invariant List.allDistinctBy(.side, value)
                    invariant List.allDistinctBy(.on, value)
                    invariant List.allDistinctBy(.n, value)
                """, "Vs"));
    }

    @Test
    void aRuleAboveASumKeepsTheElementsOfAListTheCasesShare() {
        Endpoint two = Endpoint.inclusive(Count.of(2));
        assertEquals(Map.of("x.q@A.flags", two, "x.q@B.flags", two), mostOf("""
                data Flagged = { flags: List<Bool> }
                data A = { ...Flagged, a: Int }
                data B = { ...Flagged, b: Int }
                data Q = A | B
                data Holder = { q: Q }
                    invariant List.allDistinctBy(k -> k, q.flags)
                """, "Holder"));
    }
}
