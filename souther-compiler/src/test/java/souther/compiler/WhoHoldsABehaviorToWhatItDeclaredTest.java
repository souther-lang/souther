package souther.compiler;

import souther.compiler.codegen.Backend;
import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which bytecode carries a behavior's check, and how many times.
 *
 * <p>A clause is checked in exactly one of two places, and which one is decided by whether the
 * behavior's body is this compiler's to emit. A bodied behavior holds itself: its {@code apply} is
 * the one door every application goes through, so no caller emits anything. An injected one has no
 * body here — a Java implementation supplies {@code apply} (ADR-0056) — so what holds it is the
 * crossing, in the caller's own bytecode, on the line the Decoder draws for a value arriving from
 * outside.
 *
 * <p>Counted rather than merely looked for. "Checked somewhere" is satisfied by a clause checked
 * twice, which is silent and costs a run on every call, and by one checked in the wrong place, which
 * is silent until the other door is used.
 */
class WhoHoldsABehaviorToWhatItDeclaredTest {

    /**
     * How many times {@code classBytes} calls {@code owner}'s {@code check}, over every method it
     * has.
     *
     * <p>The owner is what is counted and not merely the name, because a class calling some other
     * behavior's check is not this class holding that one. And every method rather than
     * {@code apply}, because which method the call sits in is what this change moves: a caller that
     * gains a clause of its own has its body moved under {@code apply$body} and takes the crossing
     * with it, so a count over {@code apply} alone would quietly go to zero and read as "nothing is
     * checked here".
     */
    private static int checksOf(byte[] classBytes, String owner) {
        List<String> found = new ArrayList<>();
        ClassFile.of().parse(classBytes).methods()
                .forEach(m -> m.code().ifPresent(code -> code.forEach(e -> {
                    if (e instanceof InvokeInstruction inv
                            && inv.name().stringValue().equals(Backend.ensuresCheck(false))
                            && inv.owner().name().stringValue().equals(owner)) {
                        found.add(inv.owner().name().stringValue());
                    }
                })));
        return found.size();
    }

    /** The same, said of one method — for the two places that are about which method holds it. */
    private static int checksIn(byte[] classBytes, String method, String owner) {
        List<String> found = new ArrayList<>();
        ClassFile.of().parse(classBytes).methods().stream()
                .filter(m -> m.methodName().stringValue().equals(method))
                .forEach(m -> m.code().ifPresent(code -> code.forEach(e -> {
                    if (e instanceof InvokeInstruction inv
                            && inv.name().stringValue().equals(Backend.ensuresCheck(false))
                            && inv.owner().name().stringValue().equals(owner)) {
                        found.add(inv.owner().name().stringValue());
                    }
                })));
        return found.size();
    }

    /** A behavior with a body, and one calling it by name. Both are this module's, so nothing is
     *  injected — a behavior that depends on nothing is reached by name rather than handed over. */
    private static final String BODIED = """
            module demo

            data Amount = Int

            behavior twice : (a: Amount) -> Amount
                constructs Amount
                ensures doubled = value.value == a.value * 2
            let twice (a) = Amount { value = a.value * 2 }

            behavior twiceOver : (a: Amount) -> Amount
            let twiceOver (a) = twice(a)
            """;

    /** `fetch` has no `let`, so a Java implementation supplies it: the answer enters at the call. */
    private static final String INJECTED = """
            module demo

            data Amount = Int

            behavior fetch : (a: Amount) -> Amount
                ensures doubled = value.value == a.value * 2

            behavior use : (a: Amount) -> Amount
                depends on fetch
            let use (a, fetch) = fetch(a)
            """;

    private static final Map<String, ClassFileImage> BODIED_CLASSES = Compiler.compile(BODIED);
    private static final Map<String, ClassFileImage> INJECTED_CLASSES = Compiler.compile(INJECTED);

    @Test
    void aBodiedBehaviorChecksItselfOnceWhereItAnswers() {
        byte[] twice = BODIED_CLASSES.get(Emitted.impl("demo", "twice")).bytes();
        assertEquals(1, checksIn(twice, "apply:inside", ensuresOf("twice")),
                "`apply:inside` is the door every application goes through: the public `apply`"
                        + " after letting its arguments in, and generated code directly");
        assertEquals(0, checksIn(twice, "apply", ensuresOf("twice")),
                "the public `apply` lets the arguments in and leaves the holding to the door it opens");
        assertEquals(0, checksIn(twice, "apply$body", ensuresOf("twice")),
                "and the body is what is being held, not where the holding is written");
    }

    /** A caller emits nothing: what it calls holds itself, whatever door the caller came in by. */
    @Test
    void acallerOfABodiedBehaviorEmitsNoCheck() {
        assertEquals(0, checksOf(BODIED_CLASSES.get(Emitted.impl("demo", "twiceOver")).bytes(),
                        ensuresOf("twice")),
                "`twice` is checked by `twice`, in none of this class's methods");
    }

    @Test
    void anInjectedBehaviorIsCheckedAtTheCrossingByWhoeverCallsIt() {
        assertEquals(1, checksOf(INJECTED_CLASSES.get(Emitted.impl("demo", "use")).bytes(),
                        ensuresOf("fetch")),
                "the answer enters the domain here, so this is where it is held");
    }

    /**
     * The class the check lives in is emitted by the module that declares the behavior, whichever of
     * the two places calls it. A caller has nothing of the rule to restate.
     */
    @Test
    void theRuleHasOneHome() {
        assertTrue(INJECTED_CLASSES.containsKey(Emitted.ensures("demo", "fetch")),
                "the module declaring the clause carries it");
        assertFalse(INJECTED_CLASSES.containsKey(Emitted.ensures("demo", "use")),
                "the module calling it declares no clause of its own");
    }

    /** A behavior stating nothing has no class and no call. */
    @Test
    void aBehaviorThatDeclaresNothingIsHeldNowhere() {
        Map<String, ClassFileImage> classes = Compiler.compile("""
                module demo

                data Amount = Int

                behavior echo : (a: Amount) -> Amount
                let echo (a) = a
                """);

        assertFalse(classes.containsKey(Emitted.ensures("demo", "echo")));
        assertEquals(0, checksOf(classes.get(Emitted.impl("demo", "echo")).bytes(), ensuresOf("echo")));
    }

    /** The class holding what {@code behavior} of {@code demo} ensures, as a class file names it. */
    private static String ensuresOf(String behavior) {
        return Emitted.ensures("demo", behavior).replace('.', '/');
    }
}
