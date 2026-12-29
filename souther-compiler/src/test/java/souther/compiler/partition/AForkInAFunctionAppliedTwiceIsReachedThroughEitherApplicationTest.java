package souther.compiler.partition;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.ArmSummary;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A fork in a function handed to a helper is one fork of the model however often the helper applies
 * it, and a run goes down an arm of it through whichever application it went through.
 */
class AForkInAFunctionAppliedTwiceIsReachedThroughEitherApplicationTest {

    @Test
    void anArmIsMetByOneOfTheApplications() {
        ArmSummary arms = ACompiledModel.measured("""
                module m exposing (f)

                let twice (w: (Int) -> Int, a: Int) : Int = w(a) + w(3)

                behavior f : (p: Int) -> Int
                let f (p) = twice(x -> if x > 1 then 1 else 2, p)

                example f
                    | "both ways" : (0) -> 3
                """, Adequacy.Asked.fullReport())
                .db().ask(new Adequacy.BranchCoverage("m")).value().get("f").arms();

        assertEquals(2, arms.met().size(), "0 goes one way and 3 the other");
        assertEquals(0, arms.unmet().size());
    }
}
