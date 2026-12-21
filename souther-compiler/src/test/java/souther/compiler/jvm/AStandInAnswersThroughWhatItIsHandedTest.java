package souther.compiler.jvm;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import souther.compiler.Compiler;
import souther.compiler.generated.MemoryClassLoader;
import souther.runtime.Behavior;

/**
 * What {@link BehaviorStandIns} builds is the behavior a host implements, as generated code calls
 * it: whatever number of inputs the behavior takes, its {@code apply} hands them to the function in
 * the order they were given, and answers what the function returns.
 *
 * <p>The class belongs to the behavior and the loader it is defined into, and the answer belongs to
 * the instance: an example's run and a conformance runner both define one class and make an
 * instance of it for each row or case, so two instances of one class never answer for each other.
 *
 * <p>What it builds on is the base §java-base-class says is written for the behavior, read off the
 * class it is handed; a class that differs from that base in any one of those facts is refused.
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

    /** Compiled once: a loader made from it defines its own classes, so tests share nothing. */
    private static final Map<String, ClassFileImage> CLASSES = Compiler.compile(MODULE);

    @Test
    void eachStandInAnswersWithWhatItsFunctionMakesOfItsArgumentsInOrder() throws Exception {
        MemoryClassLoader loader = loader();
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
    void twoStandInsOfOneClassEachAnswerWithTheirOwnFunction() throws Exception {
        MemoryClassLoader loader = loader();
        Object first = standIn(loader, "one", arguments -> 10L);
        Object second = standIn(loader, "one", arguments -> 20L);

        assertSame(first.getClass(), second.getClass());
        // Asked in turn, so one made after the other leaves nothing of itself in the first.
        assertEquals(10L, applied(first, 0L));
        assertEquals(20L, applied(second, 0L));
        assertEquals(10L, applied(first, 0L));
    }

    @Test
    void aStandInIsTheClassOfTheLoaderItIsDefinedInto() throws Exception {
        MemoryClassLoader one = loader();
        MemoryClassLoader another = loader();
        Object here = standIn(one, "one", arguments -> 10L);
        Object there = standIn(another, "one", arguments -> 20L);

        assertNotSame(here.getClass(), there.getClass());
        assertSame(base(one, "one"), here.getClass().getSuperclass());
        assertSame(base(another, "one"), there.getClass().getSuperclass());
        assertEquals(10L, applied(here, 0L));
        assertEquals(20L, applied(there, 0L));
    }

    @Test
    void aClassWithOtherThanOneAbstractMethodIsNoBehaviors() {
        assertThrows(IllegalArgumentException.class, () -> BehaviorStandIns.appliedBy(Iterator.class));
    }

    @Test
    void aStandInExtendsOnlyTheBaseItsBehaviorIsWrittenAs() throws Exception {
        MemoryClassLoader loader = loader();

        // Another behavior's base, and the interface of one Souther implements.
        assertThrows(IllegalArgumentException.class, () -> BehaviorStandIns.imageOf(
                new GeneratedClass.BehaviorInterface("demo", "two"), base(loader, "one")));
        assertThrows(IllegalArgumentException.class, () -> BehaviorStandIns.imageOf(
                new GeneratedClass.BehaviorInterface("demo", "run"), base(loader, "run")));
    }

    private static final int PUBLIC_ABSTRACT = ClassFile.ACC_PUBLIC | ClassFile.ACC_ABSTRACT;
    private static final MethodTypeDesc TAKES_NOTHING = MethodTypeDesc.of(ConstantDescs.CD_void);
    private static final ClassDesc LONG = ConstantDescs.CD_Long;

    /** A class differing from the base in one fact, and what the refusal of it says. */
    private record Broken(String about, String said, Executable imaged) {
    }

    /**
     * Each of the facts §java-base-class says of the base, broken alone in a class otherwise as the
     * base is written, which is accepted as it stands. Each refusal is asked to name its fact: a
     * class can also be refused by something that builds on the fact without stating it (a cast to
     * a primitive is refused by the class-file builder), and a test that took any refusal would hold
     * nothing of the check.
     */
    @Test
    void aClassThatIsNotTheBaseInAnyOneFactIsRefusedForThatFact() {
        MethodTypeDesc applies = MethodTypeDesc.of(LONG, LONG);
        assertDoesNotThrow(() -> imageOfHandWritten(
                PUBLIC_ABSTRACT, ClassFile.ACC_PROTECTED, TAKES_NOTHING, applies));

        List<Broken> broken = List.of(
                new Broken("not public", "public abstract class", () -> imageOfHandWritten(
                        ClassFile.ACC_ABSTRACT, ClassFile.ACC_PROTECTED, TAKES_NOTHING, applies)),
                new Broken("not abstract", "public abstract class", () -> imageOfHandWritten(
                        ClassFile.ACC_PUBLIC, ClassFile.ACC_PROTECTED, TAKES_NOTHING, applies)),
                new Broken("a constructor a subclass cannot call", "constructor",
                        () -> imageOfHandWritten(
                                PUBLIC_ABSTRACT, ClassFile.ACC_PRIVATE, TAKES_NOTHING, applies)),
                new Broken("a constructor taking something", "constructor",
                        () -> imageOfHandWritten(PUBLIC_ABSTRACT, ClassFile.ACC_PROTECTED,
                                MethodTypeDesc.of(ConstantDescs.CD_void, LONG), applies)),
                new Broken("a primitive taken", "primitive", () -> imageOfHandWritten(
                        PUBLIC_ABSTRACT, ClassFile.ACC_PROTECTED, TAKES_NOTHING,
                        MethodTypeDesc.of(LONG, ConstantDescs.CD_long))),
                new Broken("a primitive answered", "primitive", () -> imageOfHandWritten(
                        PUBLIC_ABSTRACT, ClassFile.ACC_PROTECTED, TAKES_NOTHING,
                        MethodTypeDesc.of(ConstantDescs.CD_long, LONG))));
        assertAll(broken.stream().map(each -> () -> {
            IllegalArgumentException refused =
                    assertThrows(IllegalArgumentException.class, each.imaged(), each.about());
            assertTrue(refused.getMessage().contains(each.said()),
                    each.about() + " was refused for: " + refused.getMessage());
        }));
    }

    /**
     * The image of the stand-in for {@code demo.bad}, built on a class written by hand under the
     * name its base is written under, with one abstract {@code apply} of {@code applies}.
     */
    private static ClassFileImage imageOfHandWritten(int flags, int constructorFlags,
                                                     MethodTypeDesc constructor,
                                                     MethodTypeDesc applies) throws Exception {
        GeneratedClass.BehaviorInterface bad = new GeneratedClass.BehaviorInterface("demo", "bad");
        String name = SoutherJvmAbi.nameOf(bad).binaryName();
        byte[] bytes = ClassFile.of().build(ClassDesc.of(name), cb -> {
            cb.withFlags(flags | ClassFile.ACC_SUPER);
            cb.withMethodBody(ConstantDescs.INIT_NAME, constructor, constructorFlags, code -> {
                code.aload(0);
                code.invokespecial(ConstantDescs.CD_Object, ConstantDescs.INIT_NAME, TAKES_NOTHING);
                code.return_();
            });
            cb.withMethod("apply", applies, PUBLIC_ABSTRACT, method -> { });
        });
        MemoryClassLoader loader = new MemoryClassLoader(Map.of(name, ClassFileImage.of(bytes)),
                AStandInAnswersThroughWhatItIsHandedTest.class.getClassLoader());
        return BehaviorStandIns.imageOf(bad, loader.loadClass(name));
    }

    private static MemoryClassLoader loader() {
        return new MemoryClassLoader(CLASSES, AStandInAnswersThroughWhatItIsHandedTest.class.getClassLoader());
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
