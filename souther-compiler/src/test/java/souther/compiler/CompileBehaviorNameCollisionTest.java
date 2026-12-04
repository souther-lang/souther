package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A behavior's generated class capitalizes its first letter (spec §jvm-behavior). Data names are already
 * capitalized, so {@code behavior quote} producing {@code data Quote} would generate two classes
 * named {@code Quote}. The compiler rejects the collision rather than let one class silently
 * overwrite the other.
 */
class CompileBehaviorNameCollisionTest {

    @Test
    void aBehaviorWhoseClassCollidesWithADataIsRejected() {
        String src = """
                module demo
                data Price = Decimal
                data Quote = { subtotal: Decimal }
                behavior quote : (p: Price) -> Quote constructs Quote
                let quote (p) = Quote { subtotal = p.value }
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(e.getMessage().contains("Quote"), e.getMessage());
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

    @Test
    void aResultUnionWhoseClassCollidesWithADataIsRejected() {
        String src = """
                module demo
                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound
                data BillResult = { x: Int }
                behavior bill : (r: Req) -> Ok | NotFound constructs Ok
                let bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(e.getMessage().contains("BillResult"), e.getMessage());
    }

    @Test
    void aResultUnionWhoseClassCollidesWithABehaviorIsRejected() {
        String src = """
                module demo
                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound
                behavior bill : (r: Req) -> Ok | NotFound constructs Ok
                let bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                behavior billResult : (r: Req) -> Ok constructs Ok
                let billResult (r) = Ok { v = r.n }
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(e.getMessage().contains("BillResult"), e.getMessage());
    }

    @Test
    void distinctBehaviorAndDataNamesCompile() {
        // The idiomatic split: a verb behavior and its noun output that do not share a base name.
        String src = """
                module demo
                data Price = Decimal
                data Quote = { subtotal: Decimal }
                behavior makeQuote : (p: Price) -> Quote constructs Quote
                let makeQuote (p) = Quote { subtotal = p.value }
                """;
        assertTrue(Compiler.compile(src).containsKey("demo.MakeQuote"),
                "the behavior class is MakeQuote, distinct from data Quote");
        assertTrue(Compiler.compile(src).containsKey("demo.Quote"), "the data class is still Quote");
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
        assertTrue(classes.containsKey("demo.Enter"), classes.keySet().toString());
        assertTrue(classes.containsKey("demo.FindMember"), classes.keySet().toString());
        assertTrue(classes.containsKey("demo.EnterResult"), classes.keySet().toString());
    }

    /** And the rows above are run rather than read past: one that answers otherwise is refused. */
    @Test
    void aRowABehaviorWrittenWithACapitalDoesNotAnswerIsRefused() {
        assertThrows(CompileException.class, () -> Compiler.compile(
                WRITTEN_AS_THEIR_CLASSES.formatted("Entered { id = MemberId(\"m-2\") }")));
    }
}
