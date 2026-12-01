package souther.compiler.jvm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Iterator;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import souther.compiler.Compiler;
import souther.compiler.generated.MemoryClassLoader;
import souther.runtime.Behavior;

/**
 * What {@link BehaviorStandIns} builds is the behavior a host implements, as generated code calls
 * it: whatever number of inputs the behavior takes, its {@code apply} hands them to the function in
 * the order they were given, and answers what the function returns.
 */
class AStandInAnswersThroughWhatItIsHandedTest {

    /** A behavior of each number of inputs whose {@code apply} differs: none, one, and two. */
    private static final String MODULE = """
            module demo

            behavior none : () -> Int
            behavior one : (n: Int) -> Int
            behavior two : (a: Int, b: Int) -> Int

            behavior run : (n: Int) -> Int depends on none, one, two

            let run (n, none, one, two) = none() + one(n) + two(n, 1)
            """;

    @Test
    void eachStandInAnswersWithWhatItsFunctionMakesOfItsArgumentsInOrder() throws Exception {
        MemoryClassLoader loader = new MemoryClassLoader(Compiler.compile(MODULE),
                getClass().getClassLoader());
        Object none = standIn(loader, "none", arguments -> 100L * (arguments.length + 1));
        Object one = standIn(loader, "one", arguments -> (Long) arguments[0] + 1);
        Object two = standIn(loader, "two",
                arguments -> (Long) arguments[0] * 10 + (Long) arguments[1]);
        Object run = GeneratedClasses.load(loader, new GeneratedClass.BehaviorInterface("demo", "run"))
                .getMethod("bind", base(loader, "none"), base(loader, "one"), base(loader, "two"))
                .invoke(null, none, one, two);

        // none() is 100, one(3) is 4, two(3, 1) is 31: each saw as many arguments as it takes, in
        // the order the call gave them.
        assertEquals(135L, applied(run, 3L));
    }

    @Test
    void aClassWithOtherThanOneAbstractMethodIsNoBehaviors() {
        assertThrows(IllegalArgumentException.class, () -> BehaviorStandIns.appliedBy(Iterator.class));
    }

    @Test
    void aStandInExtendsOnlyTheBaseItsBehaviorIsWrittenAs() throws Exception {
        MemoryClassLoader loader = new MemoryClassLoader(Compiler.compile(MODULE),
                getClass().getClassLoader());

        // Another behavior's base, and the interface of one Souther implements.
        assertThrows(IllegalArgumentException.class, () -> BehaviorStandIns.imageOf(
                new GeneratedClass.BehaviorInterface("demo", "two"), base(loader, "one")));
        assertThrows(IllegalArgumentException.class, () -> BehaviorStandIns.imageOf(
                new GeneratedClass.BehaviorInterface("demo", "run"), base(loader, "run")));
    }

    private static Object standIn(MemoryClassLoader loader, String behavior,
                                  Function<Object[], Object> answers) throws Exception {
        GeneratedClass.BehaviorInterface of = new GeneratedClass.BehaviorInterface("demo", behavior);
        Class<?> base = base(loader, behavior);
        return loader.define(BehaviorStandIns.nameOf(of).binaryName(),
                        () -> BehaviorStandIns.imageOf(of, base).bytes())
                .getConstructor(Function.class).newInstance(answers);
    }

    private static Class<?> base(ClassLoader loader, String behavior) throws ClassNotFoundException {
        return GeneratedClasses.load(loader, new GeneratedClass.BehaviorInterface("demo", behavior));
    }

    @SuppressWarnings("unchecked")
    private static Object applied(Object behavior, Object input) {
        return ((Behavior<Object, Object>) behavior).apply(input);
    }
}
