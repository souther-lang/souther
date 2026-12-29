package souther.compiler.check;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.query.Compilation;
import souther.compiler.query.Shapes;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What a behavior's implementation is required to take, said as a list.
 *
 * <p>The rule is the language's: the {@code let} that implements a behavior takes the behavior's
 * inputs and then the behaviors it depends on, in the order they were declared, and the trailing
 * ones are named by what they inject rather than by whatever the author felt like. That is what
 * E1615 is about, and until now it lived only inside the check that reports it — as two counts added
 * together and an index walked twice — so anything else wanting to know the shape had to work it out
 * again from the signature.
 *
 * <p>The three arms are told apart because a reader has to do something different with each. An
 * input is a position whose name is the author's, so it is a suggestion; an injected one is a
 * position whose name is settled, so it is a name; and a {@code depends on} entry that reaches
 * nothing settles neither, which is reported where it is written and is not a shape anything can be
 * held to.
 */
class AnImplementationsParametersAreStatedOnceTest {

    private static final String TWO_OF_EACH = """
            module example.shape

            data MemberId = String
            data Found = { id: MemberId }
            data Missing = { why: String }

            behavior findMember : (id: MemberId) -> Found | Missing

            behavior logLookup : (id: MemberId) -> Found | Missing

            behavior place : (id: MemberId, other: MemberId) -> Found | Missing
                depends on findMember, logLookup

            let place (id, other, findMember, logLookup) = match findMember(id) with
                | Found   -> logLookup(other)
                | Missing -> findMember(other)
            """;

    /** The inputs first, in declared order, then what is injected, in declared order. */
    @Test
    void theInputsComeFirstAndTheInjectedOnesFollowInDeclaredOrder() {
        assertEquals(List.of(
                        new SpecImplementation.Parameter.Input("id"),
                        new SpecImplementation.Parameter.Input("other"),
                        new SpecImplementation.Parameter.Injected("findMember"),
                        new SpecImplementation.Parameter.Injected("logLookup")),
                SpecImplementation.parameters(behaviorOf(TWO_OF_EACH, "place")));
    }

    /** An implementation that takes them in another order is refused for that. */
    @Test
    void anInjectedParameterOutOfOrderIsRefused() {
        CompileException swapped = assertThrows(CompileException.class,
                () -> Compiler.compile(TWO_OF_EACH.replace(
                        "let place (id, other, findMember, logLookup)",
                        "let place (id, other, logLookup, findMember)")));
        assertEquals("E1615", swapped.code(), "the injected parameters are named in declared order");
    }

    private static Hir.SpecBehavior behaviorOf(String source, String name) {
        Compilation compilation = ACompiledModel.answered(source);
        String module = compilation.modules().get(0);
        Prepared prepared = compilation.db().ask(new Shapes.Prepared(module)).value();
        assertNotNull(prepared, "the model under test compiles");
        return (Hir.SpecBehavior) prepared.behaviors().stream()
                .filter(behavior -> behavior.name().equals(name))
                .findFirst().orElseThrow();
    }
}
