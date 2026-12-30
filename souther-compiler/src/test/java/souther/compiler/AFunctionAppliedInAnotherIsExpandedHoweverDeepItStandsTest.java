package souther.compiler;

import souther.compiler.ast.DefinitionName;
import souther.compiler.ast.Hir;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What is known of a function a body binds is what its own body says, and none of that is given up
 * for how deep it stands once functions that use one another are expanded one inside another.
 */
class AFunctionAppliedInAnotherIsExpandedHoweverDeepItStandsTest {

    /** In the tree that is emitted and in the one that is analysed, which would else say nothing of
     *  what the function is applied for. */
    @ParameterizedTest
    @EnumSource(value = FunctionsInAChain.class, mode = EnumSource.Mode.EXCLUDE,
            names = {"THE_FIRST_CHOSEN", "EACH_CHOSEN"})
    void noneOfThemIsLeftBound(FunctionsInAChain used) {
        Compilation compilation = Compilation.ofSource(used.source(35), "m");
        ACompiledModel.checks(compilation);

        assertEquals(List.of(), leftBound(compilation.db()
                .ask(new Bodies.LoweredBody("m", new DefinitionName("t")))
                .value().value().definition()), "emitted");
        assertEquals(List.of(), leftBound(compilation.db()
                .ask(new Bodies.BodyForInvariantDischarge("m", "t")).value().value()),
                "analysed");
    }

    /** The functions a binding in {@code definition} still holds, found off the call stack. */
    private static List<String> leftBound(Hir.FnDef definition) {
        List<String> found = new ArrayList<>();
        List<Hir.Expr> todo = new ArrayList<>(
                List.of(((Hir.FnBody.Written) definition.body()).expr()));
        while (!todo.isEmpty()) {
            Hir.Expr node = todo.removeLast();
            if (node instanceof Hir.LetIn li && li.value() instanceof Hir.Block) {
                found.add(li.name());
            }
            Hir.forEachChild(node, child -> {
                if (child != null) {
                    todo.add(child);
                }
            });
        }
        return found;
    }
}
