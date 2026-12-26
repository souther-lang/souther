package souther.compiler.query;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.RowIdentity;
import souther.compiler.observe.RowRef;
import souther.compiler.partition.GenerationPlan;
import souther.compiler.partition.Generator;
import souther.compiler.partition.Replacement;
import souther.compiler.partition.ReplacementDisposition;
import souther.compiler.partition.ReplacementOwed;
import souther.compiler.partition.RewriteSearch;
import souther.compiler.source.SourceId;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * What a search found out and whether it looked at everything are two facts, and a value that was
 * never built for want of room is the second: said beside the first, whatever that is and whichever
 * of the attempts it was chosen from.
 */
class AValueNeverBuiltIsSaidBesideWhatWasFoundOutWithoutItTest {

    /**
     * Where a value for one case of what a dependency answers was not built, the rows of the other
     * cases all being answered alike is not all there is to say: the case nothing was built for may
     * be where the rewrite is told apart, and here it is. Nor is there nothing to compose where no
     * case was built.
     */
    @Test
    void aCaseOfADependencyNothingWasBuiltForIsSaidBesideTheRowsOfTheOthers() {
        assertInstanceOf(ReplacementDisposition.Witnessed.class, alwaysFalse(FITS, FITS));
        assertEquals(new ReplacementDisposition.NoneFound(Map.of(
                        ReplacementDisposition.Ended.EVERY_ROW_ANSWERED_ALIKE,
                        ReplacementDisposition.Met.AT_NO_FIGURE,
                        ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK,
                        ReplacementDisposition.Met.AT_NO_FIGURE)),
                alwaysFalse(RUNS_OUT, FITS));
        assertEquals(new ReplacementDisposition.NoneFound(
                        ReplacementDisposition.Ended.A_RUN_DID_NOT_COME_BACK),
                alwaysFalse(RUNS_OUT, RUNS_OUT));
    }

    /** And so it is at a point of a line, whose rows are made one for each case there is a value
     *  for. */
    @Test
    void aCaseNothingWasBuiltForIsSaidAtAPointOfALine() {
        assertEquals(0, pointsWithSomethingUntried(finding(FITS, FITS)));
        assertNotEquals(0, pointsWithSomethingUntried(finding(RUNS_OUT, FITS)));
    }

    /**
     * And where it is a value of the row itself, tried after one that was built and did not get as
     * far as the line: what is said of the point is what the first came to, and that the next was
     * left untried is said beside it.
     */
    @Test
    void aValueNotBuiltAfterOneThatDidNotReachTheLineIsSaidAtThePoint() {
        assertEquals(0, pointsWithSomethingUntried(reaching("true")));
        assertNotEquals(0, pointsWithSomethingUntried(reaching(
                "Decimal.round(value * 5000000000, HALF_UP, 1.5m) > 0.0m")));
    }

    /** A line at a hundred that no number near it gets as far as, where each number but the two at
     *  the line is held to {@code elsewhere}. */
    private static Compilation reaching(String elsewhere) {
        return ACompiledModel.measured("""
                module example.hr

                data Place = Int
                    invariant value == 99 || value == 100 || %s

                behavior find : (at: Place) -> Bool

                let find (at) =
                    if at.value * at.value < 50 then at.value < 100 else false
                """.formatted(elsewhere), Adequacy.Asked.fullReport());
    }

    private static long pointsWithSomethingUntried(Compilation c) {
        return c.db()
                .ask(new Adequacy.BoundarySearch("example.hr", "find")).value().stream()
                .flatMap(line -> line.items().values().stream())
                .filter(ItemAssessment.Owed.class::isInstance)
                .filter(item -> ((ItemAssessment.Owed) item).searches().each().stream()
                        .anyMatch(each -> each instanceof ItemAssessment.Attempt.Unresolved none
                                && none.why().reason() == Generator.UnresolvedCombination.Reason
                                        .THE_SEARCH_LEFT_SOMETHING_UNTRIED))
                .count();
    }

    /** A rule every number keeps. */
    private static final String FITS = "";

    /** A rule no number is ever seen to keep or not: working it out runs out of room. */
    private static final String RUNS_OUT =
            "invariant value >= 5000000000 && Decimal.round(value, HALF_UP, 1.5m) > 0.0m";

    /** What looking for a row a body always answering false is told apart on came to, where the
     *  numbers of the two cases its dependency answers are held to {@code found} and
     *  {@code missing}. */
    private static ReplacementDisposition alwaysFalse(String found, String missing) {
        Compilation c = finding(found, missing);
        Adequacy.Generated.Environment here =
                Adequacy.Generated.Environment.of(c.db(), "example.hr", "find");
        ReplacementOwed owed = new ReplacementOwed.ByOneAnswer(new Replacement.ByOneAnswer(
                new ObservedValue.Bool(false),
                new RowRef("find", new SourceId("Main"), new RowIdentity.Unnamed(1))), List.of());
        return here.searchedFor(GenerationPlan.of(here.subject(), List.of(), List.of(), List.of(),
                List.of(), List.of(owed), new RewriteSearch(RewriteSearch.For.THE_MEASURE, 4)))
                .discharge().at(owed);
    }

    private static Compilation finding(String found, String missing) {
        return ACompiledModel.measured("""
                module example.hr

                data Place = Int
                    %s
                data Reason = Int
                    %s
                data Found = { at: Place }
                data Missing = { why: Reason }

                behavior load : () -> Found | Missing

                behavior find : (at: Int) -> Bool
                    depends on load

                let find (at, load) =
                    match load() with
                        | Found -> at > 0
                        | Missing -> false
                """.formatted(found, missing), Adequacy.Asked.fullReport());
    }
}
