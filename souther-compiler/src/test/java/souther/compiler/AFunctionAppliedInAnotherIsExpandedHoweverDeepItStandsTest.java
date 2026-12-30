package souther.compiler;

import souther.compiler.ast.DefinitionName;
import souther.compiler.ast.Hir;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.types.BindingId;
import souther.compiler.types.ValueName;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
    void noneOfThemIsLeftNamed(FunctionsInAChain used) {
        Compilation compilation = Compilation.ofSource(used.source(14, 24), "m");
        ACompiledModel.checks(compilation);

        assertEquals(List.of(), leftNamed(compilation.db()
                .ask(new Bodies.LoweredBody("m", new DefinitionName("t")))
                .value().value().definition()), "emitted");
        assertEquals(List.of(), leftNamed(compilation.db()
                .ask(new Bodies.BodyForInvariantDischarge("m", "t")).value().value()),
                "analysed");
    }

    /** The functions bound in {@code definition} that it still names, found off the call stack. One
     *  may stay bound to be read there; what is asked is that what names it stands expanded. */
    private static List<String> leftNamed(Hir.FnDef definition) {
        Set<BindingId> bound = new HashSet<>();
        List<ValueName.Local> named = new ArrayList<>();
        List<Hir.Expr> todo = new ArrayList<>(
                List.of(((Hir.FnBody.Written) definition.body()).expr()));
        while (!todo.isEmpty()) {
            Hir.Expr node = todo.removeLast();
            if (node instanceof Hir.LetIn li && li.value() instanceof Hir.Block) {
                bound.add(li.binder().id());
            }
            if (node instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local) {
                named.add(local);
            }
            if (node instanceof Hir.Apply call && call.answered() != null
                    && call.answered().denotes() instanceof ValueName.Local local) {
                named.add(local);
            }
            Hir.forEachChild(node, child -> {
                if (child != null) {
                    todo.add(child);
                }
            });
        }
        return named.stream().filter(each -> bound.contains(each.id()))
                .map(ValueName.Local::toString).toList();
    }
}
