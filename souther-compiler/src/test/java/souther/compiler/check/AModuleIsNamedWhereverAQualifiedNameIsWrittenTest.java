package souther.compiler.check;

import souther.compiler.frontend.CstFrontend;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every place a qualified name may be written names the module it says.
 *
 * <p>Asked of the spelling alone, so nothing here is compiled. Each place names a module of its
 * own, called after the place, and one that is not read is the name missing from the answer.
 */
class AModuleIsNamedWhereverAQualifiedNameIsWrittenTest {

    @Test
    void inTheModel() {
        assertEquals(new TreeSet<>(Set.of("line", "aliased", "exposed",
                        "field", "argument", "element", "rule", "inner",
                        "param", "answer", "constructed", "needed", "arm", "promise",
                        "first", "second",
                        "taken", "given", "value", "built", "part", "spread",
                        "stated", "opened", "parted",
                        "scrutinee", "matched", "unwrapped", "branch", "attempted", "otherwise",
                        "inblock", "operand", "listed", "paired")),
                modules(NamedModules.byTheModel(CstFrontend.parse("""
                        module app exposing ( pipe : exposed.T )

                        import line ( X )
                        import aliased as short

                        data Record = { a: field.T, b: List<argument.T>, c: (Int, element.T) }
                            invariant rule.f(a)
                        data Newtype = inner.T

                        behavior spec : (p: param.T) -> answer.T
                            constructs constructed.T
                            depends on needed.b
                            ensures kept = arm.T -> promise.f(p)

                        behavior pipe = first.b >-> second.b

                        let typed (x: taken.T): given.T = value.x

                        let body (x) = {
                            let kept: stated.T = 1
                            let opened.T(inside) = parted.x
                            let made = built.R { ...spread.r, n = part.n }
                            let block = List.map(e -> inblock.f(e), [ listed.x ])
                            let pair = (paired.x, 1 + operand.x)
                            let tried = if attempted.T(1) as ok then ok else otherwise.x
                            match scrutinee.x with
                                | matched.T(unwrapped.T(m)) -> branch.x
                        }
                        """))));
    }

    @Test
    void inWhatOnlyTheRowsAreRunWith() {
        String rows = """
                example spec
                    | "row" : (input.x) with supplied.b = supply.x -> expected.x

                fake target.b
                    | (asked.x) -> answered.x
                """;
        Set<String> named = Set.of("input", "supplied", "supply", "expected",
                "target", "asked", "answered");

        assertEquals(new TreeSet<>(named),
                modules(NamedModules.byTheRows(CstFrontend.parse("module app\n\n" + rows))));
        assertEquals(Set.of(),
                modules(NamedModules.byTheModel(CstFrontend.parse("module app\n\n" + rows))),
                "and the model names none of them");
    }

    @Test
    void norIsAFieldOfWhatIsBoundThere() {
        assertEquals(Set.of(), modules(NamedModules.byTheModel(CstFrontend.parse("""
                module app

                data Base = { included: Int }
                data Record = { ...Base, own: Int }
                    invariant own.x == included.x

                behavior spec : (param: Int) -> Int
                    ensures kept = value.x == param.x

                let body (param) = {
                    let bound = param.x
                    let block = List.map(e -> e.x, bound.x)
                    let tried = if Record(1) as ok then ok.x else 0
                    match param.x with
                        | Record as m -> m.x
                }
                """))));
    }

    /** A module that imports itself is a cycle, and one that writes its own name out is not. */
    @Test
    void theModuleItselfOnlyOnAnImportLine() {
        assertEquals(Set.of("app"), modules(NamedModules.byTheModel(CstFrontend.parse("""
                module app

                import app ( X )
                """))));
        assertEquals(Set.of(), modules(NamedModules.byTheModel(CstFrontend.parse("""
                module app

                data X = { y: app.Y }
                """))));
    }

    private static Set<String> modules(List<NamedModules.Reference> named) {
        Set<String> out = new TreeSet<>();
        named.forEach(each -> out.add(each.module()));
        return out;
    }
}
