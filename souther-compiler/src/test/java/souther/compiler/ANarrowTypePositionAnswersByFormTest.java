package souther.compiler;

import souther.compiler.diag.msg.ParseMessage;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A position that reads the narrow type production answers about the form the author wrote.
 *
 * <p>A data field, a type argument and a tuple's member read a narrower production than a behavior's
 * parameter does, so an anonymous union is not a form any of the three is written in. Each forbidden
 * continuation is recognized where it stands, ahead of the delimiter recovery that would erase it and
 * report the token the parser wanted, about text the author did not write.
 */
class ANarrowTypePositionAnswersByFormTest {

    private static Diagnostic diagnosticOf(String src) {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        return e.diagnostic();
    }

    @Test
    void aUnionOnAFieldNamesTheFieldAndTheRepair() {
        Diagnostic d = diagnosticOf("""
                module demo
                data A = { a: Int }
                data B = { b: Int }
                data Holder = { ticket: A | B }
                """);
        assertEquals("E2307", d.code());
        assertInstanceOf(ParseMessage.AFieldTypeIsNotAnAnonymousUnion.class, d.said());
        assertEquals("ticket", d.values().get("field"));
    }

    // The rule this code names is not the one E1402 names, and this is what tells them apart: E1402
    // refuses a `?` a user model writes where the core may write one, and the core writes `'b?` on a
    // function type's result. Inside another type there is nothing to be privileged about — the
    // production reads no `?` for anyone — so the reserved namespace is answered the same.
    @Test
    void anOptionalInsideATypeIsNotACorePrivilege() {
        Diagnostic d = diagnosticOf("""
                module souther.probe
                data Out = { v: Int }
                let aux (xs: List<Int?>) = 1
                behavior run : (i: Out) -> Out constructs Out
                let run (i) = Out { v = 1 }
                """);
        assertEquals("E2308", d.code());
        assertInstanceOf(ParseMessage.AnOptionalIsNotWrittenInsideAnotherType.class, d.said());
    }
}
