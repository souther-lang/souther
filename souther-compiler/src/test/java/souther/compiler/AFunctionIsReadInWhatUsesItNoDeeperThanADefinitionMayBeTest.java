package souther.compiler;

import souther.compiler.ast.DefinitionName;
import souther.compiler.ast.Hir;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Functions that use one another, each with a body that nests, are typed one inside another no
 * deeper than a definition may be (spec §source-structural-complexity-is-bounded), and so is what
 * they expand to, however deep that is.
 *
 * <p>Each is a construct of the definition, so what that counts as is how many they are and what
 * the deepest of them nests. One inside another they are as deep as all of them together. That is a
 * matter of how they are read: what is known of a function is what its body says, and none of it is
 * given up for how deep it stands.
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
                }""".formatted(nested("g%d(y, i)".formatted(i - 1))));

        private final IntFunction<String> function;

        Used(IntFunction<String> function) {
            this.function = function;
        }

        /** A definition of so many functions. It is no behavior's, so that none of what is asked of
         *  the body of one is worked out as well. */
        private String source(int functions) {
            return "module m exposing (f)\n"
                    + "let f = 1\nlet t (b: Bool) = {\n    let g0 = (x, i) -> x\n"
                    + IntStream.rangeClosed(1, functions)
                            .mapToObj(i -> "    let g" + i + " = " + function.apply(i) + "\n")
                            .collect(Collectors.joining())
                    + "    g" + functions + "(b, 1)\n}\n";
        }
    }

    private static String nested(String inner) {
        return "Bool.not(".repeat(NESTED) + inner + ")".repeat(NESTED);
    }

    @ParameterizedTest
    @EnumSource
    void theyCompileOnTheStackTheCompilerStates(Used used) {
        String source = used.source(60);

        assertNull(OnItsOwnStack.run("compiling functions used by one another", STACK,
                () -> Compiler.compile(source)));
    }

    /** In the tree that is emitted and in the one that is analysed, which would else say nothing of
     *  what the function is applied for. */
    @ParameterizedTest
    @EnumSource
    void noneOfThemIsLeftBound(Used used) {
        Compilation compilation = Compilation.ofSource(used.source(35), "m");
        ACompiledModel.checks(compilation);

        assertEquals(List.of(), leftBound(compilation.db()
                .ask(new Bodies.LoweredBody("m", new DefinitionName("t")))
                .value().value().definition()), "emitted");
        assertEquals(List.of(), leftBound(compilation.db()
                .ask(new Bodies.BodyForInvariantDischarge("m", "t")).value().value()),
                "analysed");
    }

    /** The functions a binding in {@code definition} still holds, found off the call stack. */
    private static List<String> leftBound(Hir.FnDef definition) {
        List<String> found = new ArrayList<>();
        List<Hir.Expr> todo = new ArrayList<>(
                List.of(((Hir.FnBody.Written) definition.body()).expr()));
        while (!todo.isEmpty()) {
            Hir.Expr node = todo.removeLast();
            if (node instanceof Hir.LetIn li && li.value() instanceof Hir.Block) {
                found.add(li.name());
            }
            Hir.forEachChild(node, child -> {
                if (child != null) {
                    todo.add(child);
                }
            });
        }
        return found;
    }
}
