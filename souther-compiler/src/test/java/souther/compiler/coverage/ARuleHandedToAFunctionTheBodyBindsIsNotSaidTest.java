package souther.compiler.coverage;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A fork deciding by a rule handed to a function the body binds is one nothing says who decides at.
 *
 * <p>Which copy of a declaration a fork stands in says which rule arrived, and a function a body
 * binds is a copy of nothing. Two applications of it may hand in two rules, so counted as the
 * declaration's own its arms would be covered by a row through either — a rule nothing exercised
 * reported as covered. That holds however the rule reaches the fork: through another name of a
 * function, one chosen as it runs, a list or an arm's name. What a value handed to such a function
 * decides is the function's own fork, and so is one the body makes from what the function answered.
 * Which parameter arrived with what is a matter of the parameter and not of its name: one named as
 * another round it is, or standing in a copy, is read as it would be under a name of its own.
 */
class ARuleHandedToAFunctionTheBodyBindsIsNotSaidTest {

    private static final String MODEL = """
            module example.bound
            let choose (p: (Int) -> Bool, x: Int): Int = if p(x) then 1 else 0
            let anyOf (ps: List<(Int) -> Bool>, x: Int): Int =
                if List.any(p -> p(x), ps) then 1 else 0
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
                let j = k
                let f = (p, x) -> {
                    let q = p
                    if j(q, x) then 1 else 0
                }
                f(minor, a)
            }
            behavior chosen : (a: Int) -> Int
            let chosen (a) = {
                let f = (p, x) -> {
                    let q = if x > 0 then p else minor
                    if q(x) then 1 else 0
                }
                f(minor, a)
            }
            behavior listed : (a: Int) -> Int
            let listed (a) = {
                let f = (ps, x) -> if List.any(p -> p(x), ps) then 1 else 0
                f([ minor ], a)
            }
            behavior listedByName : (a: Int) -> Int
            let listedByName (a) = anyOf([ minor ], a)
            behavior arm : (a: Int) -> Int
            let arm (a) = {
                let f = (p, x) -> match Some(p(x)) with
                    | Some v -> if v then 1 else 0
                    | None -> 0
                f(minor, a)
            }
            behavior value : (a: Int) -> Int
            let value (a) = {
                let f = (p, x) -> if x < 18 then 1 else 0
                f(minor, a)
            }
            behavior answered : (a: Int) -> Int
            let answered (a) = {
                let f = (p, x) -> p(x)
                if f(minor, a) then 1 else 0
            }
            behavior shadowed : (a: Int) -> Int
            let shadowed (a) = {
                let f: ((Int) -> Bool) -> (Int) -> Int =
                    if a < 0 then p -> q -> 0
                    else p -> p -> if p < 18 then 1 else 0
                let g = f(minor)
                g(a)
            }
            behavior shadowedRule : (a: Int) -> Int
            let shadowedRule (a) = {
                let f: ((Int) -> Bool) -> (Int) -> Int =
                    if a < 0 then p -> q -> 0
                    else p -> {
                        let k = p
                        p -> if k(p) then 1 else 0
                    }
                let g = f(minor)
                g(a)
            }
            let shadows (n: Int): ((Int) -> Bool) -> (Int) -> Int =
                p -> p -> if p < n then 1 else 0
            behavior shadowedInAHelper : (a: Int) -> Int
            let shadowedInAHelper (a) = {
                let g = shadows(18)(minor)
                g(a)
            }
            behavior insideItself : (a: Int) -> Int
            let insideItself (a) = {
                let f: (Int, (Int) -> Int, Int) -> Int = (y, h, x) -> {
                    let r = h(x)
                    if y < 18 then r else 0
                }
                f(a, y -> f(y, z -> 1, y), a)
            }
            example shadowed
                | "one" : (1) -> 1
            example shadowedRule
                | "one" : (1) -> 1
            example shadowedInAHelper
                | "one" : (1) -> 1
            example insideItself
                | "one" : (1) -> 1
            example alias
                | "one" : (1) -> 1
            example lambda
                | "one" : (1) -> 1
            example through
                | "one" : (1) -> 1
            example chosen
                | "one" : (1) -> 1
            example listed
                | "one" : (1) -> 1
            example listedByName
                | "one" : (1) -> 1
            example arm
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

        assertEquals(new TreeMap<>(Map.ofEntries(
                entry("alias", List.of(0, 1)), entry("lambda", List.of(0, 1)),
                entry("through", List.of(0, 1)), entry("chosen", List.of(2, 1)),
                entry("listed", List.of(0, 1)), entry("listedByName", List.of(0, 1)),
                entry("arm", List.of(0, 2)), entry("value", List.of(2, 0)),
                entry("answered", List.of(2, 0)), entry("shadowed", List.of(4, 0)),
                entry("shadowedRule", List.of(2, 1)), entry("shadowedInAHelper", List.of(2, 0)),
                entry("insideItself", List.of(2, 0)))), countedAndNot);
    }
}
