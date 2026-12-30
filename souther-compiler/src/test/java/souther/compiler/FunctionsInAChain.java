package souther.compiler;

import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Functions a body binds that each use the one before, in a body that nests. Each is within what a
 * source may nest, and what the last of them expands to is as deep as all of them together.
 */
public enum FunctionsInAChain {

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
    /** Handed to a fold, the first being one of two that a run chooses between, so that every one
     *  after it names a function where it is expanded. */
    THE_FIRST_CHOSEN(i -> HANDED_TO_A_FOLD.function.apply(i)),
    /** Applied, each being one of two that a run chooses between. */
    EACH_CHOSEN(i -> "if b then " + APPLIED.function.apply(i) + " else (x, i) -> i == " + i);

    private static final int NESTED = 24;

    private final IntFunction<String> function;

    FunctionsInAChain(IntFunction<String> function) {
        this.function = function;
    }

    /** A definition of so many. It is no behavior's, so that none of what is asked of the body of
     *  one is worked out as well. */
    public String source(int functions) {
        return "module m exposing (f)\nlet f = 1\nlet t (b: Bool) = " + body(functions);
    }

    /** The behavior {@code f} of so many. */
    public String behavior(int functions) {
        return "module m\nbehavior f : (b: Bool) -> Bool\nlet f (b) = " + body(functions);
    }

    private String body(int functions) {
        return "{\n    let g0 = " + (this == THE_FIRST_CHOSEN
                        ? "if b then (x, i) -> x else (x, i) -> i == 1" : "(x, i) -> x") + "\n"
                + IntStream.rangeClosed(1, functions)
                        .mapToObj(i -> "    let g" + i + " = " + function.apply(i) + "\n")
                        .collect(Collectors.joining())
                + "    g" + functions + "(b, 1)\n}\n";
    }

    private static String nested(String inner) {
        return "Bool.not(".repeat(NESTED) + inner + ")".repeat(NESTED);
    }
}
