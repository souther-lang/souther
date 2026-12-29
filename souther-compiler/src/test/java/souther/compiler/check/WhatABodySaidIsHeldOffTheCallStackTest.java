package souther.compiler.check;

import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * What a body says of its functions is held beside the reading of it, and nothing of what holds it
 * stands on the call stack under what is read.
 *
 * <p>A function handed over in the body of another is read inside the reading of that one, and so on
 * down, so how many a source may hold is how much of the stack each takes. A frame there for the
 * sake of what is held would be one at every body.
 *
 * <p>Asked of what stands there when the stack ends, and not of how many it takes to end it: that
 * is another number with each state the code of the compiler is run in.
 */
class WhatABodySaidIsHeldOffTheCallStackTest {

    /** Far fewer than the default stack holds, on far less of it. */
    private static final int FUNCTIONS = 100;
    private static final long STACK = 512 * 1024;

    private static final List<Class<?>> HOLDING = List.of(PartsOfABody.class, PartOfABody.class,
            RoundsOverParts.class, WhatIsSaid.class, SaidOrGiven.class);

    @Test
    void whatHoldsItStandsUnderNoReading() {
        String chain = """
                module demo
                let t (s: Bool) = {
                    let g0 = (x, i) -> x
                """ + IntStream.range(1, FUNCTIONS)
                .mapToObj(i -> "    let g%d = (x, i) -> Bool.not(List.fold(g%d, x, [i]))\n"
                        .formatted(i, i - 1))
                .collect(Collectors.joining())
                + "    List.fold(g%d, s, [1])\n}\n".formatted(FUNCTIONS - 1);

        Throwable ended = OnItsOwnStack.run("typing a function in a function", STACK, () -> {
            var _ = Compilation.ofSources(List.of(chain), ModulePath.EMPTY).classes();
        });

        assertInstanceOf(StackOverflowError.class, ended, "the stack is to end in the chain");
        List<String> underAReading = Arrays.stream(ended.getStackTrace())
                .dropWhile(each -> !each.getClassName().equals(Elaborator.class.getName()))
                .toList().stream().map(StackTraceElement::getClassName).toList();
        assertEquals(List.of(), underAReading.stream()
                .filter(each -> HOLDING.stream().anyMatch(holding -> each.equals(holding.getName())
                        || each.startsWith(holding.getName() + "$"))).distinct().toList());
        assertEquals(true, underAReading.stream()
                .filter(OneTypeForABinding.class.getName()::equals).count() > 10,
                "the functions are to stand one inside another where it ends");
    }
}
