package souther.compiler;

import souther.compiler.query.Compilation;
import souther.compiler.query.Shapes;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A module with two helpers to complain about complains about the earlier one first.
 *
 * <p>The helpers are checked one after another and each one wrong is reported as it is met, so the
 * order of the reports comes from the order the table holds them in — and the order the table
 * holds them in should be the order they were written. An author reads their file from the top; a
 * report about the last of eight helpers before one about the first sends them to the wrong end of
 * it.
 *
 * <p>Nothing about a helper table makes this true. A table built for lookup keeps whatever order its
 * hashing gives it, and the two orders agree often enough that a reordering shows up as a report
 * moving rather than as anything failing. So it is stated here, with a helper at each end of the
 * module wrong the same way, and the names written in the opposite order to the alphabet's.
 */
class AModuleIsToldAboutItsHelpersInTheOrderItWroteThemTest {

    /** The first and the last say nothing about what they take and have a body that settles nothing
     *  either. The six between them are right, and put the two ends apart. */
    @Test
    void twoHelpersWrongTheSameWayAreReportedInTheOrderTheyWereWritten() {
        Compilation model = Compilation.ofSource("""
                module demo

                let zulu (n) = n
                let golf (n: Int) = n
                let foxtrot (n: Int) = n
                let echo (n: Int) = n
                let delta (n: Int) = n
                let charlie (n: Int) = n
                let bravo (n: Int) = n
                let alpha (n) = n
                """, "demo");

        assertEquals(List.of("zulu", "alpha"), ACompiledModel.diagnosticsOf(model).stream()
                .map(d -> d.values().get("helper")).toList());
    }

    /** Declarations are worked out from a table too, and the first refused is the one an author is
     *  sent to. */
    @Test
    void declarationsAreWorkedOutInTheOrderTheyWereWritten() {
        Compilation model = ACompiledModel.resolves(Compilation.ofSource("""
                module demo

                data Zulu = Int
                data Golf = Int
                data Foxtrot = Int
                data Echo = Int
                data Delta = Int
                data Alpha = Int
                """, "demo"));

        assertEquals(List.of("Zulu", "Golf", "Foxtrot", "Echo", "Delta", "Alpha"),
                List.copyOf(model.db().ask(new Shapes.DerivedDeclarations("demo")).value().keySet()));
    }
}
