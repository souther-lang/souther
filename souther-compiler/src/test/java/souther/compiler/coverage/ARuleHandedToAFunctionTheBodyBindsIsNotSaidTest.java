package souther.compiler.coverage;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A fork deciding by a rule handed to a function the body binds is one nothing says who decides at.
 *
 * <p>Which copy of a declaration a fork stands in says which rule arrived, and a function a body
 * binds is a copy of nothing. Two applications of it may hand in two rules, so counted as the
 * declaration's own its arms would be covered by a row through either — a rule nothing exercised
 * reported as covered. What a value handed to such a function decides is the function's own fork,
 * and so is one the body makes from what the function answered.
 */
class ARuleHandedToAFunctionTheBodyBindsIsNotSaidTest {

    private static final String MODEL = """
            module example.bound
            let choose (p: (Int) -> Bool, x: Int): Int = if p(x) then 1 else 0
            let minor (n: Int): Bool = n < 18
            behavior alias : (a: Int) -> Int
            let alias (a) = {
                let f = choose
                f(n -> n < 18, a) + f(m -> 65 <= m, a)
            }
            behavior lambda : (a: Int) -> Int
            let lambda (a) = {
                let f = (p, x) -> if p(x) then 1 else 0
                f(minor, a) + f(m -> 65 <= m, a)
            }
            behavior through : (a: Int) -> Int
            let through (a) = {
                let k = (h, x) -> h(x)
                let f = (p, x) -> {
                    let q = p
                    if k(q, x) then 1 else 0
                }
                f(minor, a)
            }
            behavior value : (a: Int) -> Int
            let value (a) = {
                let f = x -> if x < 18 then 1 else 0
                f(a)
            }
            behavior answered : (a: Int) -> Int
            let answered (a) = {
                let f = (p, x) -> p(x)
                if f(minor, a) then 1 else 0
            }
            example alias
                | "one" : (1) -> 1
            example lambda
                | "one" : (1) -> 1
            example through
                | "one" : (1) -> 1
            example value
                | "one" : (1) -> 1
            example answered
                | "one" : (1) -> 1
            """;

    @Test
    void onlyTheForkTheRuleReachesIsNotCounted() {
        Compilation compilation = ACompiledModel.measured(MODEL, Adequacy.Asked.fullReport());
        Map<String, List<Integer>> countedAndNot = new TreeMap<>();
        compilation.db().ask(new Adequacy.BranchCoverage("example.bound")).value()
                .forEach((behavior, said) -> countedAndNot.put(behavior,
                        List.of(said.arms().counted(), said.arms().exclusions().size())));

        assertEquals(Map.of("alias", List.of(0, 1), "lambda", List.of(0, 1),
                "through", List.of(0, 1), "value", List.of(2, 0), "answered", List.of(2, 0)),
                countedAndNot);
    }
}
