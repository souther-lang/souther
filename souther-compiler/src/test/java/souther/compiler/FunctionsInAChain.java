package souther.compiler;

import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Functions a body binds that each use the one before, in a body that nests. Each is within what a
 * source may nest, and what the last of them expands to is as deep as all of them together.
 */
public enum FunctionsInAChain {

    /** Handed to an operation that stands where it is written. */
    HANDED_TO_A_FOLD((i, nested) -> "(x, i) -> "
            + nested.formatted("List.fold(g%d, x, [i])".formatted(i - 1))),
    /** Applied. */
    APPLIED((i, nested) -> "(x, i) -> " + nested.formatted("g%d(x, i)".formatted(i - 1))),
    /** Under a second name, bound inside the function using it. */
    UNDER_ANOTHER_NAME((i, nested) -> """
            (x, i) -> {
                let h = g%d
                %s
            }""".formatted(i - 1, nested.formatted("h(x, i)"))),
    /** From a function bound inside the one using it. */
    FROM_A_FUNCTION_INSIDE((i, nested) -> """
            (x, i) -> {
                let h = y -> %s
                h(x)
            }""".formatted(nested.formatted("g%d(y, i)".formatted(i - 1)))),
    /** Handed to a fold, the first being one of two that a run chooses between, so that every one
     *  after it names a function where it is expanded. */
    THE_FIRST_CHOSEN((i, nested) -> HANDED_TO_A_FOLD.function.apply(i, nested)),
    /** Applied, each being one of two that a run chooses between. */
    EACH_CHOSEN((i, nested) -> "if b then " + APPLIED.function.apply(i, nested)
            + " else (x, i) -> i == " + i);

    /** The {@code i}th of them, whose body is what a format nests what it is given in. */
    private final BiFunction<Integer, String, String> function;

    FunctionsInAChain(BiFunction<Integer, String, String> function) {
        this.function = function;
    }

    /** A definition of so many {@code functions}, each {@code nested} deep. It is no behavior's, so
     *  that none of what is asked of the body of one is worked out as well. */
    public String source(int functions, int nested) {
        return "module m exposing (f)\nlet f = 1\nlet t (b: Bool) = " + body(functions, nested);
    }

    /** The behavior {@code f} of as many. */
    public String behavior(int functions, int nested) {
        return "module m\nbehavior f : (b: Bool) -> Bool\nlet f (b) = " + body(functions, nested);
    }

    private String body(int functions, int nested) {
        String within = "Bool.not(".repeat(nested) + "%s" + ")".repeat(nested);
        return "{\n    let g0 = " + (this == THE_FIRST_CHOSEN
                        ? "if b then (x, i) -> x else (x, i) -> i == 1" : "(x, i) -> x") + "\n"
                + IntStream.rangeClosed(1, functions)
                        .mapToObj(i -> "    let g" + i + " = " + function.apply(i, within) + "\n")
                        .collect(Collectors.joining())
                + "    g" + functions + "(b, 1)\n}\n";
    }
}
