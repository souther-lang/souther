package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.FunctionsInAChain;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The expressions of a body are read one inside another no deeper than a definition may be (spec
 * §source-structural-complexity-is-bounded), however deep the body is and whatever it names, and so
 * on the 4 MB the compiler states.
 *
 * <p>How they are read turns on what is deeper than the bound and not on what the bound is, so all
 * but the stack is asked at a low one, of sources no larger than it takes to be past that.
 */
class ExpressionsAreReadNoDeeperThanADefinitionMayBeTest {

    private static final int BOUND = 20;
    /** As many as cost more than all else does where each is put off by itself. */
    private static final int MANY = 30;

    /** Each of these names a function where it is expanded, and so little of it is expanded that the
     *  rest of a compile is of no size. Read whole, they do not go on that stack. */
    @Test
    void theyAreReadOnTheStackTheCompilerStates() {
        String source = FunctionsInAChain.EACH_CHOSEN.behavior(60, 24);

        assertNull(OnItsOwnStack.run("compiling functions used by one another", 4 * 1024 * 1024,
                () -> Compiler.compile(source)));
    }

    @ParameterizedTest
    @EnumSource
    void whereFunctionsUseOneAnother(FunctionsInAChain used) {
        areReadSo(used.source(5, 8));
    }

    /** Where many stand beside one another, in a list or each inside the binding before it, they are
     *  put off together and not one by one, wherever they stand to the bound and to what is read from
     *  less deep: each depth of what they stand in is asked, over as many as those lie apart. */
    @ParameterizedTest
    @ValueSource(strings = {"a list in applications", "a list in bindings", "bindings"})
    void whereManyStandBesideOneAnother(String so) {
        String list = "[" + String.join(", ", Collections.nCopies(MANY, "Bool.not(x)")) + "] == [x]";
        for (int deep = 0; deep < BOUND / 2; deep++) {
            areReadSo(beside(switch (so) {
                case "a list in applications" -> nested(deep, list);
                case "a list in bindings" -> bindings("v", deep, "x") + list;
                default -> bindings("v", deep, "x") + bindings("w", MANY, "Bool.not(x)") + "x";
            }));
        }
    }

    private static String beside(String body) {
        return definition("    let g0 = x -> {\n" + body + "\n}\n" + chained("g", 3) + "    g3(b)");
    }

    /** Where many stand little deep and each is too deep by itself, putting off what stands in one
     *  comes to none of the others again. */
    @Test
    void whereEachOfThoseIsDeep() {
        areReadSo(definition("    let g0 = x -> x\n" + chained("g", 3) + "    " + listOf(40, "g3(b)")));
    }

    /**
     * Past the bound every expression others stand in is put off, so the deepest read is one that
     * holds none. What is tried apart from the rest is read to that bound from where it is tried,
     * which is no deeper than that itself. Abandoning a reading for that loses no more than stand one inside another in half
     * of the bound, and as many are read for good by it, which makes twice as many at most.
     */
    private static void areReadSo(String source) {
        ReadFromLessDeep.Counting putOff = counted(source, BOUND);
        ReadFromLessDeep.Counting whole = counted(source, Integer.MAX_VALUE);

        assertTrue(whole.deepest > 3 * BOUND / 2, "nothing there is too deep");
        assertTrue(putOff.deepest <= 2 * (BOUND + 1), "read " + putOff.deepest + " deep");
        assertTrue(putOff.comeTo <= 2 * whole.comeTo,
                "come to " + putOff.comeTo + " where " + whole.comeTo + " are read whole");
    }

    private static ReadFromLessDeep.Counting counted(String source, int noDeeperThan) {
        ReadFromLessDeep.Counting counting = new ReadFromLessDeep.Counting(noDeeperThan);
        ReadFromLessDeep.COUNTING = counting;
        try {
            Compiler.compile(source);
        } finally {
            ReadFromLessDeep.COUNTING = null;
        }
        return counting;
    }

    private static String definition(String body) {
        return "module m exposing (f)\nlet f = 1\nlet t (b: Bool) = {\n" + body + "\n}\n";
    }

    private static String listOf(int many, String each) {
        return "List.length([" + String.join(", ", Collections.nCopies(many, each)) + "]) == 0";
    }

    private static String bindings(String name, int many, String each) {
        return IntStream.range(0, many).mapToObj(i -> "let " + name + i + " = " + each + "\n")
                .collect(Collectors.joining());
    }

    private static String chained(String name, int functions) {
        return IntStream.rangeClosed(1, functions).mapToObj(i -> "    let " + name + i + " = x -> "
                + nested(8, name + (i - 1) + "(x)") + "\n").collect(Collectors.joining());
    }

    private static String nested(int deep, String inner) {
        return "Bool.not(".repeat(deep) + inner + ")".repeat(deep);
    }
}
