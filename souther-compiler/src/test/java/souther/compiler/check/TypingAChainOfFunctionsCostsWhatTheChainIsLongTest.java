package souther.compiler.check;

import souther.compiler.Compiler;
import souther.test.Allocated;
import souther.test.Growth;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.LinkedHashMap;
import java.util.SequencedMap;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Where each function of a body is given what the one before it answers, and the body is refused at
 * nothing they take on the way, typing them costs what there are of them, however far what the first
 * is given has to be carried and whatever is made of what they answer.
 *
 * <p>Every function of a chain is found to take the sum only once the one before it is, so what they
 * take is settled one after another. Were the body read whole for each, or the list that all of them
 * answer into, twice as many functions would cost four times as much.
 */
class TypingAChainOfFunctionsCostsWhatTheChainIsLongTest {

    /** How a function is given what the one before it answers, and where what it answers goes. The
     *  last function of the chain is written first, and what is said of the first comes last. */
    enum Chain {
        /** In an application of it, into an operation. */
        APPLIED {
            @Override
            String body(int functions) {
                return lambdas(functions) + "    List.sum([ " + lastFirst(functions,
                        i -> "pick(g%d(g%d(A)))".formatted(i, i - 1)) + ", pick(g0(s)) ])\n";
            }
        },
        /** Handed over to an operation, so that it stays a value. */
        HANDED_OVER {
            @Override
            String body(int functions) {
                return lambdas(functions) + "    List.sum([ " + lastFirst(functions,
                        i -> "List.length(List.map(g%d, [ g%d(A) ]))".formatted(i, i - 1))
                        + ", pick(g0(s)) ])\n";
            }
        },
        /** Under a name bound to it. */
        NAMED {
            @Override
            String body(int functions) {
                return lambdas(functions) + IntStream.range(1, functions)
                        .mapToObj(i -> "    let v%d = g%d(A)\n".formatted(i, i - 1))
                        .collect(Collectors.joining())
                        + "    List.sum([ " + lastFirst(functions,
                                i -> "pick(g%d(v%d))".formatted(i, i)) + ", pick(g0(s)) ])\n";
            }
        },
        /** Into what the body answers, which is of another type with each of them. */
        ANSWERED {
            @Override
            String body(int functions) {
                return lambdas(functions) + "    (" + lastFirst(functions,
                        i -> "g%d(g%d(A))".formatted(i, i - 1)) + ", g0(s))\n";
            }
        },
        /** Into one list that an operation is given. */
        LISTED {
            @Override
            String body(int functions) {
                return lambdas(functions) + "    List.length([ " + lastFirst(functions,
                        i -> "g%d(g%d(A))".formatted(i, i - 1)) + ", g0(s) ])\n";
            }
        },
        /** Into the same, as a name bound to it. */
        LISTED_BY_NAME {
            @Override
            String body(int functions) {
                return lambdas(functions) + IntStream.range(1, functions)
                        .mapToObj(i -> "    let v%d = g%d(g%d(A))\n".formatted(i, i, i - 1))
                        .collect(Collectors.joining())
                        + "    List.length([ " + lastFirst(functions, "v%d"::formatted)
                        + ", g0(s) ])\n";
            }
        },
        /** Nowhere: each is given what takes the rest by what it answers itself, and nothing of
         *  another. */
        EACH_BY_ITSELF {
            @Override
            String body(int functions) {
                return each(functions, "    let g%d = x -> if flag then x else C\n"::formatted, "")
                        + "    List.sum([ " + each(functions,
                                i -> "pickU(g%1$d(g%1$d(A))), pickU(g%1$d(s))".formatted(i), ", ")
                        + " ])\n";
            }
        },
        /** All in one body, which is itself applied as many times. No function is given what
         *  another answers here, and each application rests on all of them. */
        IN_ONE_BODY_APPLIED_BY_EACH {
            @Override
            String body(int functions) {
                return each(functions,
                        "    let g%d = if flag then (x -> x) else (x -> 1)\n"::formatted, "")
                        + "    let w = if flag then (z -> List.sum([ "
                        + each(functions, "g%d(z)"::formatted, ", ") + " ])) else (z -> z)\n"
                        + "    List.sum([ " + each(functions, "w(%d)"::formatted, ", ") + " ])\n";
            }
        };

        abstract String body(int functions);

        private static String lambdas(int functions) {
            return each(functions, "    let g%d = x -> x\n"::formatted, "");
        }

        private static String each(int functions, IntFunction<String> written, String between) {
            return IntStream.range(0, functions).mapToObj(written)
                    .collect(Collectors.joining(between));
        }

        private static String lastFirst(int functions, IntFunction<String> written) {
            return IntStream.range(1, functions).map(i -> functions - i).mapToObj(written)
                    .collect(Collectors.joining(", "));
        }
    }

    /** The definition is not exposed: how much a class file may say of one that is has a limit. */
    private static void compile(Chain chain, int functions) {
        var _ = Compiler.compile("""
                module demo exposing (one)
                let one = 1
                data A
                data B
                data C
                data S = A | B
                data U = A | B | C
                let pick (u: S): Int = match u with | A -> 1 | B -> 2
                let pickU (u: U): Int = match u with | A -> 1 | B -> 2 | C -> 3
                let t (s: S, flag: Bool) = {
                """ + chain.body(functions) + "}\n");
    }

    /** Twice as many more cost twice as much more. What a compile costs whatever is in it is in
     *  neither, and would hide at these sizes what grows faster. */
    @ParameterizedTest
    @EnumSource(Chain.class)
    void twiceAsManyMoreFunctionsCostAboutTwiceAsMuchMore(Chain chain) {
        compile(chain, 2);   // what is loaded once is no part of the cost
        SequencedMap<Integer, Long> more = new LinkedHashMap<>();
        long before = 0;
        for (int functions : new int[] {24, 48, 96}) {
            long now = Allocated.by(() -> compile(chain, functions));
            if (before > 0) {
                more.put(functions, now - before);
            }
            before = now;
        }
        Growth.eachAtMost(more, 5, 2);
    }
}
