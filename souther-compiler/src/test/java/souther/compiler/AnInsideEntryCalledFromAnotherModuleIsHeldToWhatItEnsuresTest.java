package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.runtime.ConstraintViolation;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A behavior another module calls is called through its domain's entry, where no value is let in
 * again, and that entry still holds the body to what the behavior ensures. Here {@code m.b}
 * composes {@code m.a}'s {@code dbl} twice; {@code dbl} ensures its answer grew, which its body
 * meets for a positive input and not for zero, so a run from zero stops at the check inside
 * {@code m.a} while the run from one answers.
 */
class AnInsideEntryCalledFromAnotherModuleIsHeldToWhatItEnsuresTest {

    private static final String A = """
            module m.a exposing ( N, dbl )

            data N = Int

            behavior dbl : (n: N) -> N
                constructs N
                ensures grew = value.value > n.value
            let dbl (n) = N { value = n.value * 2 }
            """;

    private static final String B = """
            module m.b

            import m.a ( N, dbl )

            behavior twice = dbl >-> dbl
            """;

    @Test
    void theCheckRunsWhereTheOtherModuleCallsTheEntry() throws Exception {
        Map<String, ClassFileImage> classes = Compiler.compileModules(List.of(A, B));

        String dbl = Emitted.impl("m.a", "dbl").replace('.', '/');
        boolean callsTheEntry = false;
        for (Map.Entry<String, ClassFileImage> each : classes.entrySet()) {
            if (!each.getKey().startsWith("m.b.")) {
                continue;
            }
            ClassModel model = ClassFile.of().parse(each.getValue().bytes());
            callsTheEntry |= model.methods().stream()
                    .flatMap(m -> m.code().stream())
                    .flatMap(code -> code.elementStream())
                    .anyMatch(e -> e instanceof InvokeInstruction call
                            && call.name().equalsString("apply:inside")
                            && (call.owner().asInternalName().equals(dbl)
                                || call.owner().asInternalName().equals(
                                        Emitted.behaviorInterface("m.a", "dbl").replace('.', '/'))));
        }
        assertTrue(callsTheEntry, "m.b calls dbl other than through its domain's entry");

        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Object twice = Emitted.behavior(loader, "m.b", "twice").getConstructor().newInstance();
        assertEquals(4L, Codecs.encode(loader, "m.a.N",
                Codecs.apply(twice, Codecs.decoded(loader, "m.a.N", 1L))));
        ConstraintViolation stopped = assertThrows(ConstraintViolation.class,
                () -> Codecs.apply(twice, Codecs.decoded(loader, "m.a.N", 0L)));
        assertTrue(String.valueOf(stopped.getMessage()).contains("grew"), stopped.getMessage());
    }
}
