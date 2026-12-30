package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.check.Resolve;
import souther.compiler.meta.ModulePath;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which module a chain of names is taken to name, before any name is resolved, is the one it is
 * resolved to.
 *
 * <p>Asked of {@code a.b.c} in every way its parts can be answered: a module {@code a} and a module
 * {@code a.b}, each not there, there without the name, or publishing it as a type or as a value,
 * and a value {@code a} the module that writes the chain declares, imports or has none of. What
 * each is resolved to is the truth the other is held to, and is the same whether the modules are
 * compiled beside or read off the path. With a value {@code a} it is that value, whatever modules
 * there are.
 */
class AChainNamesTheModuleItIsResolvedToTest {

    /** What a module there may be has under the name the chain asks it for. */
    private enum Has { NO_MODULE, NOTHING, A_TYPE, A_VALUE }

    /** Where the value the chain is rooted at is, in the module that writes it. */
    private enum Root { DECLARED, IMPORTED, NONE }

    /** The modules the chains are read against, and the ones that write them, each way of
     *  answering a chain under a name of its own. */
    private final List<String> beside = new ArrayList<>();
    private final List<String> writing = new ArrayList<>();
    /** The module each of those chains is of. */
    private final List<String> said = new ArrayList<>();

    @Test
    void inEveryWayItsPartsAreAnswered() {
        for (Has a : Has.values()) {
            for (Has ab : Has.values()) {
                if (a == Has.A_TYPE && ab != Has.NO_MODULE) {
                    continue;   // a type and a module of one name are refused (E2111)
                }
                write(a, ab, Root.DECLARED);
                write(a, ab, Root.IMPORTED);
                if (a == Has.A_TYPE || ab == Has.A_TYPE) {
                    write(a, ab, Root.NONE);   // the rest are refused, there being nothing to name
                }
            }
        }
        List<String> all = new ArrayList<>(beside);
        all.addAll(writing);

        assertEquals(said, resolvedTo(Compilation.ofSources(all, ModulePath.EMPTY)), "beside");
        assertEquals(said, resolvedTo(Compilation.ofSources(writing,
                ModulePath.of(Compiler.compileModules(beside)))), "off the path");
    }

    private void write(Has a, Has ab, Root root) {
        String name = "a" + writing.size();
        module(name, "b", a);
        module(name + ".b", "c", ab);
        String value = """
                data Inner = { c: Int }
                data Outer = { b: Inner }
                let %s = Outer { b = Inner { c = 1 } }
                """.formatted(name);
        if (root == Root.IMPORTED) {
            beside.add("module has." + name + " exposing ( Inner, Outer, " + name + " )\n" + value);
        }
        writing.add("module writes." + name + "\n" + switch (root) {
            case DECLARED -> value;
            case IMPORTED -> "import has." + name + " ( " + name + " )\n";
            case NONE -> "";
        } + "let read = " + name + ".b.c\n");
        said.add(switch (root) {
            case DECLARED -> "writes." + name;
            case IMPORTED -> "has." + name;
            case NONE -> ab == Has.A_TYPE ? name + ".b" : name;
        });
    }

    private void module(String name, String asked, Has has) {
        switch (has) {
            case NO_MODULE -> { }
            case NOTHING -> beside.add("module " + name + "\ndata Other\n");
            case A_TYPE -> beside.add("module %s exposing ( %s )\ndata %s\n"
                    .formatted(name, asked, asked));
            case A_VALUE -> beside.add("module %s exposing ( %s )\nlet %s = 1\n"
                    .formatted(name, asked, asked));
        }
    }

    /** The module each chain is resolved to, held to the one it was taken to name. */
    private List<String> resolvedTo(Compilation c) {
        ACompiledModel.resolves(c);
        List<String> out = new ArrayList<>();
        for (int at = 0; at < writing.size(); at++) {
            String root = "a" + at;
            String writes = "writes." + root;
            Set<String> to = new TreeSet<>();
            for (Resolve.ValueUse use : c.db().ask(new Names.Facts(writes)).value().values()) {
                if (use.written().canonical().startsWith(root)) {
                    to.add(moduleOf(use.denotes()));
                }
            }
            assertEquals(1, to.size(), writes);
            out.add(to.iterator().next());
            to.remove(writes);
            assertEquals(List.copyOf(to), c.db().ask(new Linkages.Named(writes)).value(), writes);
        }
        return out;
    }

    private static String moduleOf(ValueName denotes) {
        return switch (denotes) {
            case ValueName.Helper value -> value.module();
            case ValueName.OfType(String _, TypeSymbol.AtModule type) -> type.module();
            default -> throw new AssertionError(denotes);
        };
    }
}
