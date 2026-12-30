package souther.compiler.check;

import souther.compiler.ast.Ast;
import souther.compiler.check.NamedModules.Part;
import souther.compiler.frontend.CstFrontend;
import souther.compiler.types.TypeKey;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every place a qualified name may be written names the module it says, and a chain of names in an
 * expression names the one the longest part of it answers in.
 *
 * <p>Asked of what is written, so nothing here is compiled. Each place names a module of its own,
 * called after the place, and one that is not read is the name missing from the answer.
 */
class AModuleIsNamedWhereverAQualifiedNameIsWrittenTest {

    /** There is a module of every name, and nothing can be read of any. */
    private static final WrittenModules EVERY_MODULE = new WrittenModules() {
        @Override
        public boolean has(String module) {
            return true;
        }

        @Override
        public Set<String> types(String module) {
            return Set.of();
        }

        @Override
        public Fields fieldsOf(TypeKey record) {
            return new Fields(record, List.of("a"), List.of());
        }
    };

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
                named(Part.THE_MODEL, EVERY_MODULE, """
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
                        """));
    }

    @Test
    void inWhatOnlyTheRowsAreRunWith() {
        String rows = """
                module app

                example spec
                    | "row" : (input.x) with supplied.b = supply.x -> expected.x

                fake target.b
                    | (asked.x) -> answered.x
                """;

        assertEquals(new TreeSet<>(Set.of("input", "supplied", "supply", "expected",
                        "target", "asked", "answered")),
                named(Part.THE_ROWS, EVERY_MODULE, rows));
        assertEquals(Set.of(), named(Part.THE_MODEL, EVERY_MODULE, rows),
                "and the model names none of them");
    }

    @Test
    void norIsAFieldOfWhatIsBoundThere() {
        assertEquals(Set.of("shared"), named("""
                module app

                import shared ( Outer )

                data Base = { included: Int }
                data Record = { ...Base, ...Outer, own: Int }
                    invariant own.x == included.x && outer.x == inner.x && far.x == 0

                behavior spec : (param: Int) -> Int
                    ensures kept = value.x == param.x

                let body (param) = {
                    let bound = param.x
                    let block = List.map(e -> e.x, bound.x)
                    let tried = if Record(1) as ok then ok.x else 0
                    match param.x with
                        | Record as m -> m.x
                }
                """, """
                module shared exposing ( Outer )

                import further ( Far )

                data Outer = { ...Inner, ...Far, outer: Int }
                data Inner = { ...Outer, inner: Int }
                """, """
                module further exposing ( Far )

                data Far = { far: Int }
                """, "module included", "module outer", "module inner", "module far",
                "module own", "module value", "module param", "module bound", "module e",
                "module ok", "module m"));
    }

    /** Which module a chain names, in the modules it is written beside. */
    @Test
    void aChainNamesTheModuleTheLongestPartOfItAnswersIn() {
        String both = "module a exposing ( b )\n\ndata b\n";
        String value = "module a exposing ( b )\n\nlet b = 1\n";
        String longer = "module a.b exposing ( Id )\n\ndata Id = Int\n";

        assertEquals(Set.of("a.b"), ofTheChain("a.b.Id", both, longer), "both answer a part");
        assertEquals(Set.of("a"), ofTheChain("a.b.size", both, longer), "the shorter alone does");
        assertEquals(Set.of("a.b"), ofTheChain("a.b.none", longer), "neither, and it was asked");
        assertEquals(Set.of(), ofTheChain("a.b.Id"), "there is neither");
        assertEquals(Set.of("a.b"), ofTheChain("a.b.none", value, longer),
                "nor is a value reached through a qualifier");
        assertEquals(Set.of("a"), ofTheChain("here.b", "module here", both), "an alias");
    }

    /** A name the module has is read for its fields where no module answers the chain. */
    @Test
    void aChainOfANameTheModuleHasIsAFieldReadWhereNoModuleAnswersIt() {
        String unrelated = "module own exposing ( Other, b )\n\ndata Other = Int\nlet b = 1\n";

        assertEquals(Set.of(), ofTheChain("own.b", unrelated));
        assertEquals(Set.of("own"), ofTheChain("own.Other", unrelated));
        assertEquals(Set.of(), ofTheChain("app.Here.b", "module app.Here"),
                "written out by the module's own name");
    }

    /** What {@code chain} names in a module that has {@code own}, and calls {@code a} by
     *  {@code here} as well. */
    private static Set<String> ofTheChain(String chain, String... beside) {
        return named("""
                module app

                %s
                data Here
                let own = 1

                let body = %s
                """.formatted(chain.startsWith("here") ? "import a as here" : "", chain), beside);
    }

    /** A module that imports itself is a cycle, and one that writes its own name out is not. */
    @Test
    void theModuleItselfOnlyOnAnImportLine() {
        assertEquals(Set.of("app"), named(Part.THE_MODEL, EVERY_MODULE, """
                module app

                import app ( X )
                """));
        assertEquals(Set.of(), named(Part.THE_MODEL, EVERY_MODULE, """
                module app

                data X = { y: app.Y }
                """));
    }

    private static Set<String> named(Part part, WrittenModules beside, String source) {
        return modules(NamedModules.by(part, CstFrontend.parse(source), beside));
    }

    /** What the model of {@code source} names, written beside the modules of {@code beside}. */
    private static Set<String> named(String source, String... beside) {
        List<Ast.Module> all = new ArrayList<>(List.of(CstFrontend.parse(source)));
        for (String each : beside) {
            all.add(CstFrontend.parse(each));
        }
        return modules(NamedModules.by(Part.THE_MODEL, all.getFirst(),
                WrittenModules.of(all.toArray(Ast.Module[]::new))));
    }

    private static Set<String> modules(List<NamedModules.Reference> named) {
        Set<String> out = new TreeSet<>();
        named.forEach(each -> out.add(each.module()));
        return out;
    }
}
