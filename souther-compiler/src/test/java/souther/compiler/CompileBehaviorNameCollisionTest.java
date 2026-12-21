package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.TypeSymbol;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A behavior's generated class capitalizes its first letter (spec §jvm-behavior) and is a member of
 * a class no declaration can be named as, so what a module declares and what is generated for its
 * behaviors are never one class: {@code behavior quote} answering {@code data Quote} is a module
 * like any other, and so is a data named as anything a behavior is generated into. What is still
 * one class is two behaviors whose names differ in the case of their first letter alone.
 */
class CompileBehaviorNameCollisionTest {

    private static final String A_BEHAVIOR_AND_A_DATA_OF_ITS_NAME = """
            module demo
            data Price = Decimal
            data Quote = { subtotal: Decimal }
            behavior quote : (p: Price) -> Quote constructs Quote
            let quote (p) = Quote { subtotal = p.value }

            example quote
                | (Price(3.5m)) -> Quote { subtotal = 3.5m }
            """;

    @Test
    void aBehaviorAndADataOfItsNameCapitalizedAreTwoClasses() {
        Map<String, ClassFileImage> classes = Compiler.compile(A_BEHAVIOR_AND_A_DATA_OF_ITS_NAME);
        assertTrue(classes.containsKey(Emitted.value("demo", "Quote")), classes.keySet().toString());
        assertTrue(classes.containsKey(Emitted.behaviorInterface("demo", "quote")),
                classes.keySet().toString());
        assertTrue(classes.containsKey(Emitted.impl("demo", "quote")), classes.keySet().toString());
    }

    @Test
    void twoBehaviorsWhoseClassesCollideAreRejected() {
        // `run` and `Run` capitalize to the same class name.
        String src = """
                module demo
                data N = Int
                behavior run : (n: N) -> N constructs N
                let run (n) = n
                behavior Run : (n: N) -> N constructs N
                let Run (n) = n
                """;
        assertThrows(CompileException.class, () -> Compiler.compile(src));
    }

    /**
     * The order a module declares things in is no part of what any of them is generated as: the
     * same declarations in another order are the same classes under the same names, each a member
     * of what it was a member of.
     */
    @Test
    void theOrderOfDeclarationsNamesNoClassDifferently() throws Exception {
        String[] declarations = {
                "data Bill = { x: Int }",
                "data Req = { n: Int }",
                "data NotFound",
                "behavior bill : (r: Req) -> Bill | NotFound | Int constructs Bill\n"
                        + "let bill (r) = if r.n > 1 then Bill { x = r.n } else if r.n > 0 then r.n"
                        + " else NotFound",
                "behavior result : (r: Req) -> Bill | String constructs Bill\n"
                        + "let result (r) = if r.n > 1 then Bill { x = r.n } else \"none\""};
        Map<String, ClassFileImage> forward = Compiler.compile(
                "module demo\n" + String.join("\n", declarations) + "\n");
        List<String> reversed = new ArrayList<>(List.of(declarations));
        Collections.reverse(reversed);
        Map<String, ClassFileImage> backward = Compiler.compile(
                "module demo\n" + String.join("\n", reversed) + "\n");

        assertEquals(forward.keySet(), backward.keySet());
        BytesClassLoader one = new BytesClassLoader(forward, getClass().getClassLoader());
        BytesClassLoader other = new BytesClassLoader(backward, getClass().getClassLoader());
        for (String cls : forward.keySet()) {
            assertEquals(one.loadClass(cls).getCanonicalName(),
                    other.loadClass(cls).getCanonicalName(), cls);
        }
    }

    /** A module with a union output and a member the module does not declare, so that a result
     *  union and a bridge case are generated for it, and {@code more} declared beside them. */
    private static String billing(String more) {
        return """
                module demo
                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound
                behavior bill : (r: Req) -> Ok | NotFound | Int constructs Ok
                let bill (r) = if r.n > 1 then Ok { v = r.n } else if r.n > 0 then r.n else NotFound
                %s
                """.formatted(more);
    }

    /**
     * Declaring something spelled as a generated class used to be spelled changes nothing: every
     * class the module was generated as before is generated still, byte for byte, and what was
     * added is beside them.
     */
    @Test
    void aDeclarationSpelledLikeAGeneratedNameLeavesEveryOtherClassAsItWas() {
        Map<String, ClassFileImage> alone = Compiler.compile(billing(""));
        for (String more : new String[] {
                "data BillResult = { x: Int }",
                "data IntCase = { x: Int }",
                "data Bill = { x: Int }",
                "behavior billResult : (r: Req) -> Ok constructs Ok\nlet billResult (r) = Ok { v = r.n }",
                "behavior intCase : (r: Req) -> Ok constructs Ok\nlet intCase (r) = Ok { v = r.n }"}) {
            Map<String, ClassFileImage> beside = new TreeMap<>(Compiler.compile(billing(more)));
            assertTrue(beside.keySet().containsAll(alone.keySet()), more);
            for (String cls : alone.keySet()) {
                // The class the module's own declarations are published on, and the class its
                // behaviors are members of, say what the module declares, which is what changed.
                if (cls.equals(Emitted.declarations("demo")) || cls.equals("demo.$Behavior")) {
                    continue;
                }
                assertEquals(alone.get(cls), beside.get(cls), cls + " beside " + more);
            }
        }
    }

    @Test
    void aBridgeCaseIsNamedAfterItsMemberWhateverTheModuleDeclares() {
        Map<String, ClassFileImage> classes = Compiler.compile(billing("data IntCase = { x: Int }"));
        assertTrue(classes.containsKey(Emitted.bridgeCase("demo", TypeSymbol.primitive("Int"))),
                classes.keySet().toString());
        assertTrue(classes.containsKey(Emitted.result("demo", "bill")), classes.keySet().toString());
    }

    /** Behaviors written with a capital first letter, as their classes are called, one of them
     *  injected and standing in through a fake while the other's rows run. */
    private static final String WRITTEN_AS_THEIR_CLASSES = """
            module demo

            data MemberId = String
            data Member = { id: MemberId }
            data NoSuchMember
            data Entered = { id: MemberId }
            data Refused

            behavior FindMember : (id: MemberId) -> Member | NoSuchMember

            behavior Enter : (id: MemberId) -> Entered | Refused
                depends on FindMember
                constructs Entered

            let Enter (id, FindMember) = match FindMember(id) with
                | Member       -> Entered { id = id }
                | NoSuchMember -> Refused

            fake FindMember
                | (MemberId("m-1")) -> Member { id = MemberId("m-1") }
                | (MemberId("m-2")) -> NoSuchMember

            example Enter
                | (MemberId("m-1")) -> Entered { id = MemberId("m-1") }
                | (MemberId("m-2")) -> %s
            """;

    @Test
    void behaviorsWrittenWithACapitalAreTheirClassesAndTheirRowsRun() {
        Map<String, ClassFileImage> classes =
                Compiler.compile(WRITTEN_AS_THEIR_CLASSES.formatted("Refused"));
        assertTrue(classes.containsKey(Emitted.behaviorInterface("demo", "Enter")),
                classes.keySet().toString());
        assertTrue(classes.containsKey(Emitted.behaviorInterface("demo", "FindMember")),
                classes.keySet().toString());
        assertTrue(classes.containsKey(Emitted.result("demo", "Enter")), classes.keySet().toString());
    }

    /** And the rows above are run rather than read past: one that answers otherwise is refused. */
    @Test
    void aRowABehaviorWrittenWithACapitalDoesNotAnswerIsRefused() {
        assertThrows(CompileException.class, () -> Compiler.compile(
                WRITTEN_AS_THEIR_CLASSES.formatted("Entered { id = MemberId(\"m-2\") }")));
    }
}
