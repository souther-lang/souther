package souther.compiler.check;

import souther.compiler.ACompiledModel;
import souther.compiler.ImplicitModuleName;
import souther.compiler.check.InvariantChecker.Said;
import souther.compiler.check.InvariantChecker.Verdict;
import souther.compiler.diag.Located;
import souther.compiler.diag.Severity;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A name given a computed value is read as the value it was given, and so is a field taken off it.
 *
 * <p>Whether a newtype's {@code .value} is the value it wraps was once asked of how the target was
 * written: a call was read through it and a name given that call was not. So {@code gross} was the
 * arithmetic behind it and {@code gross.value} was an atom of its own, and a guard over the one
 * settled nothing about a construction over the other — while the same two expressions written out
 * where they stand settled it (#676). Asked instead of what the target denotes, a name given a
 * computed value is no more a place than the call it was given, and the two are one reading.
 *
 * <p>A guard and a construction are written by different hands and there is no spelling they have to
 * agree on: either may name a total or write it out, and either may compare the newtypes or their
 * {@code .value}s. Under one reading they meet whichever pair they are, so the routes below take
 * each difference in spelling once and not every pair of them.
 *
 * <p>Every route is held to two answers: the difference the guard bounds is proved, and one step
 * past that difference is not. A route silent on both is a route the check never read, which is the
 * silence this file would otherwise be satisfied by, so the verdicts are what these assert.
 */
class ANamedComputedValueIsReadAsWhatItWasGivenTest {

    /**
     * Two totals over a monthly remuneration, and the net taken off them. {@code Net} is built only
     * at the site under test, so what is asserted of it is not what a helper's own arithmetic
     * answered.
     */
    private static final String MODEL = """
            module demo

            data Yen = Decimal
                invariant value >= 0.0m

            data Net = Decimal
                invariant value >= 0.0m

            data Rem = { base: Yen, commute: Yen }
            data TooMuch

            let grossOf (r: Rem, uplift: Yen): Yen = r.base + uplift
            let takenOf (r: Rem, si: Yen): Yen = r.commute + si

            behavior boundFirst : (r: Rem, uplift: Yen, si: Yen) -> Net | TooMuch
                constructs Net

            """;

    /** How the check came out on each construction of {@code source}. */
    private static List<Said> verdictsIn(String source) {
        List<Said> said = Collections.synchronizedList(new ArrayList<>());
        InvariantChecker.WATCHING = said;
        try {
            checked(source);
        } finally {
            InvariantChecker.WATCHING = null;
        }
        assertFalse(said.isEmpty(), "nothing was checked, so nothing here is being held to anything");
        return said;
    }

    /** The verdict on every {@code Net} the body builds, which is at least one: a type nothing was
     * said of is a construction the check never reached. */
    private static void reads(Verdict expected, String body) {
        String source = MODEL + body;
        List<Verdict> on = verdictsIn(source).stream()
                .filter(s -> s.type().equals("Net")).map(Said::verdict).toList();
        assertFalse(on.isEmpty(), "no construction of `Net` was checked at all:\n" + body);
        for (Verdict verdict : on) {
            assertEquals(expected, verdict, "on the `Net` built by:\n" + body);
        }
    }

    private static boolean warns(String body) {
        return checked(MODEL + body).stream().map(Located::diagnostic)
                .anyMatch(d -> d.severity() == Severity.WARNING && "E2011".equals(d.code()));
    }

    /**
     * The warnings the compile of {@code source} leaves, which compiles.
     *
     * <p>What every test here reads is what the invariant check said, and the warnings it leaves
     * are among the module's.
     */
    private static List<Located> checked(String source) {
        Compilation compilation = ACompiledModel.compiles(
                Compilation.ofSource(source, ImplicitModuleName.OF_A_TEXT));
        return compilation.warnings();
    }

    /**
     * One route, held to the boundary its guard draws. The difference the guard bounds is proved,
     * and the same difference less one is an unknown the author is told about — which is what says
     * the route was read at all, rather than passed over.
     */
    private static void bounds(String settled, String past) {
        reads(Verdict.PROVED, settled);
        assertFalse(warns(settled), "nothing is reported of a construction the guard settled");
        reads(Verdict.UNKNOWN, past);
        assertTrue(warns(past), "and an author is told where it reaches no further");
    }

    // --- a name given a parameter ---------------------------------------------------------------

    @Test
    void namesGivenAParameterComparedAsTheNewtypesTheyAre() {
        bounds("""
                let boundFirst (r, uplift, si) = {
                    let gross = uplift
                    let taken = si
                    guard gross >= taken else TooMuch
                    Net(gross.value - taken.value)
                }
                """, """
                let boundFirst (r, uplift, si) = {
                    let gross = uplift
                    let taken = si
                    guard gross >= taken else TooMuch
                    Net(gross.value - taken.value - 1.0m)
                }
                """);
    }

    // --- a name given a computed value ----------------------------------------------------------

    @Test
    void namesGivenACallComparedOnTheirValues() {
        bounds("""
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross.value >= taken.value else TooMuch
                    Net(gross.value - taken.value)
                }
                """, """
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross.value >= taken.value else TooMuch
                    Net(gross.value - taken.value - 1.0m)
                }
                """);
    }

    /** One side a name given a computed value and the other a parameter: a place is read as the
     * place it is, and a name as what it was given, in one comparison. */
    @Test
    void oneNameGivenACallAndOneParameter() {
        bounds("""
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    guard gross >= si else TooMuch
                    Net(gross.value - si.value)
                }
                """, """
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    guard gross >= si else TooMuch
                    Net(gross.value - si.value - 1.0m)
                }
                """);
    }

    // --- the guard written one way and the construction the other -------------------------------

    /**
     * One side written the other way round from the guard. Putting an initializer back where its
     * name stands changes nothing about what is built, so a guard over the names reaches it.
     */
    @Test
    void theGuardOverNamesAndTheConstructionOverOneInitializer() {
        bounds("""
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross >= taken else TooMuch
                    Net(gross.value - takenOf(r, si).value)
                }
                """, """
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross >= taken else TooMuch
                    Net(gross.value - takenOf(r, si).value - 1.0m)
                }
                """);
    }

    // --- a name standing inside the comparison ---------------------------------------------------

    /** A name inside an operand rather than being one: what the comparison is about is arithmetic
     * over the name, and the construction takes the same arithmetic. */
    @Test
    void aNameStandingInsideTheComparison() {
        bounds("""
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross + si >= taken else TooMuch
                    Net(gross.value + si.value - taken.value)
                }
                """, """
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross + si >= taken else TooMuch
                    Net(gross.value + si.value - taken.value - 1.0m)
                }
                """);
    }

    /** And a guard states an order and not an equality: what is on the other side of the one the
     * author wrote is no more settled for having been named. */
    @Test
    void theOrderAGuardStatesIsTheOneItStates() {
        reads(Verdict.UNKNOWN, """
                let boundFirst (r, uplift, si) = {
                    let gross = grossOf(r, uplift)
                    let taken = takenOf(r, si)
                    guard gross >= taken else TooMuch
                    Net(taken.value - gross.value)
                }
                """);
    }
}
