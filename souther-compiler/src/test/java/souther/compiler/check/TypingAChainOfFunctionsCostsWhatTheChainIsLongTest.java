package souther.compiler.check;

import souther.compiler.Compiler;
import souther.test.Allocated;
import souther.test.Growth;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.LinkedHashMap;
import java.util.SequencedMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Where each function of a body is given what the one before it answers, and the body is refused at
 * nothing they take on the way, typing them costs what there are of them, however far what the first
 * is given has to be carried.
 *
 * <p>Every function here is found to take the sum only once the one before it is, so what they take
 * is settled one after another. Were the body read whole for each, twice as many functions would
 * cost four times as much.
 */
class TypingAChainOfFunctionsCostsWhatTheChainIsLongTest {

    /** How a function is given what the one before it answers. */
    private enum Chain {
        /** In an application of it, the last function of the chain written first. */
        APPLIED {
            @Override
            String body(int functions) {
                return lambdas(functions) + sum(IntStream.range(1, functions)
                        .map(i -> functions - i)
                        .mapToObj(i -> "pick(g%d(g%d(A)))".formatted(i, i - 1))
                        .collect(Collectors.joining(", ")));
            }
        },
        /** Handed over to an operation, so that it stays a value. */
        HANDED_OVER {
            @Override
            String body(int functions) {
                return lambdas(functions) + sum(IntStream.range(1, functions)
                        .map(i -> functions - i)
                        .mapToObj(i -> "List.length(List.map(g%d, [ g%d(A) ]))"
                                .formatted(i, i - 1))
                        .collect(Collectors.joining(", ")));
            }
        },
        /** Under a name bound to it. */
        NAMED {
            @Override
            String body(int functions) {
                return lambdas(functions) + IntStream.range(1, functions)
                        .mapToObj(i -> "    let v%d = g%d(A)\n".formatted(i, i - 1))
                        .collect(Collectors.joining())
                        + sum(IntStream.range(1, functions)
                                .map(i -> functions - i)
                                .mapToObj(i -> "pick(g%d(v%d))".formatted(i, i))
                                .collect(Collectors.joining(", ")));
            }
        },
        /** In what the body answers, which is of another type with each of them. */
        ANSWERED {
            @Override
            String body(int functions) {
                return lambdas(functions) + "    ([ " + IntStream.range(1, functions)
                        .map(i -> functions - i)
                        .mapToObj(i -> "g%d(g%d(A))".formatted(i, i - 1))
                        .collect(Collectors.joining(", ")) + ", g0(s) ], 1)\n";
            }
        };

        abstract String body(int functions);

        private static String lambdas(int functions) {
            return IntStream.range(0, functions).mapToObj("    let g%d = x -> x\n"::formatted)
                    .collect(Collectors.joining());
        }

        /** What is said of the first function comes last. */
        private static String sum(String uses) {
            return "    List.sum([ " + uses + ", pick(g0(s)) ])\n";
        }
    }

    private static void compile(Chain chain, int functions) {
        var _ = Compiler.compile("""
                module demo
                data A
                data B
                data S = A | B
                let pick (u: S): Int = match u with | A -> 1 | B -> 2
                let t (s: S) = {
                """ + chain.body(functions) + "}\n");
    }

    @ParameterizedTest
    @EnumSource(Chain.class)
    void twiceAsManyFunctionsCostAboutTwiceAsMuch(Chain chain) {
        compile(chain, 2);   // what is loaded once is no part of the cost
        SequencedMap<Integer, Long> bySize = new LinkedHashMap<>();
        for (int functions : new int[] {24, 48}) {
            bySize.put(functions, Allocated.by(() -> compile(chain, functions)));
        }
        Growth.eachAtMost(bySize, 9, 4);
    }
}
