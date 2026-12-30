package souther.compiler;

import souther.compiler.ast.DefinitionName;
import souther.compiler.ast.Hir;
import souther.compiler.ast.StructuralCost;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Functions that use one another, each with a body that nests, are read and expanded one inside
 * another no deeper than a definition may be (spec §source-structural-complexity-is-bounded).
 *
 * <p>Each is a construct of the definition, so what that counts as is how many they are and what
 * the deepest of them nests. One inside another they are as deep as all of them together.
 */
class AFunctionIsReadInWhatUsesItNoDeeperThanADefinitionMayBeTest {

    /** The 4 MB the compiler states. */
    private static final long STACK = 4 * 1024 * 1024;

    private static final int NESTED = 24;

    /** How a function uses the one before it. */
    enum Used {
        /** Handed to an operation that stands where it is written. */
        HANDED_TO_A_FOLD(i -> "(x, i) -> " + nested("List.fold(g%d, x, [i])".formatted(i - 1))),
        /** Applied. */
        APPLIED(i -> "(x, i) -> " + nested("g%d(x, i)".formatted(i - 1))),
        /** Under a second name, bound inside the function using it. */
        UNDER_ANOTHER_NAME(i -> """
                (x, i) -> {
                    let h = g%d
                    %s
                }""".formatted(i - 1, nested("h(x, i)"))),
        /** From a function bound inside the one using it. */
        FROM_A_FUNCTION_INSIDE(i -> """
                (x, i) -> {
                    let h = y -> %s
                    h(x)
                }""".formatted(nested("g%d(y, i)".formatted(i - 1)))),
        /** In one handed to a definition that applies it at the bottom of what that nests. */
        HANDED_TO_A_HELPER(i -> "(x, i) -> "
                + nested("under(y -> g%d(y, i), x)".formatted(i - 1)));

        private final IntFunction<String> function;

        Used(IntFunction<String> function) {
            this.function = function;
        }

        /** The definition {@code head} of so many functions, and of the one they are handed to. */
        private String source(String head, int functions) {
            return "module m exposing (f)\n"
                    + "let under (f: (Bool) -> Bool, b: Bool): Bool = " + nested("f(b)") + "\n"
                    + head + " = {\n    let g0 = (x, i) -> x\n"
                    + IntStream.rangeClosed(1, functions)
                            .mapToObj(i -> "    let g" + i + " = " + function.apply(i) + "\n")
                            .collect(Collectors.joining())
                    + "    g" + functions + "(b, 1)\n}\n";
        }
    }

    private static String nested(String inner) {
        return "Bool.not(".repeat(NESTED) + inner + ")".repeat(NESTED);
    }

    /** In a definition that is no behavior's, so that none of what is asked of the body of one is
     *  worked out as well. */
    @ParameterizedTest
    @EnumSource
    void theyCompileOnTheStackTheCompilerStates(Used used) {
        String source = used.source("let f = 1\nlet t (b: Bool)", 60);

        assertNull(OnItsOwnStack.run("compiling functions used by one another", STACK,
                () -> Compiler.compile(source)));
    }

    /** Both in the tree that is emitted and in the one that is analysed. */
    @ParameterizedTest
    @EnumSource
    void whatIsBuiltIsNoDeeperThanOneOfThemInADefinition(Used used) {
        Compilation compilation = Compilation.ofSource(
                used.source("behavior f : (b: Bool) -> Bool\nlet f (b)", 35), "m");
        ACompiledModel.checks(compilation);

        int emitted = depthOf(compilation.db()
                .ask(new Bodies.LoweredBody("m", new DefinitionName("f")))
                .value().value().definition());
        int analysed = depthOf(compilation.db()
                .ask(new Bodies.BodyForInvariantDischarge("m", "f")).value().value());

        assertTrue(Math.max(emitted, analysed) <= 2 * StructuralCost.MAX,
                "emitted " + emitted + " deep and analysed " + analysed);
    }

    /** The longest way down the body of {@code definition}, counted off the call stack. */
    private static int depthOf(Hir.FnDef definition) {
        List<Hir.Expr> level = List.of(((Hir.FnBody.Written) definition.body()).expr());
        int depth = 0;
        while (!level.isEmpty()) {
            depth++;
            List<Hir.Expr> below = new ArrayList<>();
            level.forEach(node -> Hir.forEachChild(node, child -> {
                if (child != null) {
                    below.add(child);
                }
            }));
            level = below;
        }
        return depth;
    }
}
