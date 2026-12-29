package souther.compiler.check;

import souther.compiler.DefaultStdlib;
import souther.compiler.ast.Hir;
import souther.compiler.ast.WrittenName;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ReachName;
import souther.compiler.types.SourceConstruct;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a body says of its functions is held beside the reading of it, and nothing of what holds it
 * stands on the call stack under what is read.
 *
 * <p>A function bound in the body of another is read inside the reading of that one, and so on
 * down, so how many a source may hold is how much of the stack each takes. A frame there for the
 * sake of what is held would be one at every body.
 *
 * <p>Asked of what stands there when the stack ends, and not of how many it takes to end it: that
 * is another number with each state the code of the compiler is run in. And asked of one reading
 * whose parts are held, since a compile reads the body first without, and would end there.
 */
class WhatABodySaidIsHeldOffTheCallStackTest {

    /** Many times what the stack that is to end holds, whatever state the code is run in, and far
     *  fewer than the one with room for them does. */
    private static final int FUNCTIONS = 800;
    private static final long STACK = 256 * 1024;
    private static final long ROOM = 64 * 1024 * 1024;

    private static final SourcePos POS = new SourcePos(1, 1);
    private static final BindingOwner BODY = new BindingOwner.OfValue("m", "f");
    private static final ApplicationOrigin WROTE = new ApplicationOrigin.Written(
            SourceConstructOrigin.written(new WrittenOwner.Body("m", "f"), 0,
                    SourceConstruct.CALL));

    private static final List<Class<?>> HOLDING = List.of(PartsOfABody.class, PartOfABody.class,
            RoundsOverParts.class, WhatIsSaid.class, SaidOrGiven.class);

    @Test
    void whatHoldsItStandsUnderNoReading() {
        // Each is bound in the body of the one around it, so that none of the stack goes to
        // reaching the first of them.
        Hir.Expr answers = parameter(FUNCTIONS - 1);
        for (int i = FUNCTIONS - 1; i >= 0; i--) {
            Hir.Expr to = i == 0 ? new Hir.BoolLit(true, POS, null) : parameter(i - 1);
            answers = new Hir.LetIn(binder("g" + i, function(i)),
                    new Hir.Block(List.of(binder("x" + i, argument(i))), answers, null,
                            null, POS, null),
                    null, applied(i, to), POS, null);
        }
        Hir.Expr chain = answers;
        OneTypeForABinding functions =
                new OneTypeForABinding(DeclarationKinds.NONE, SumCases.NONE);
        CheckContext ctx = CheckContext.of(Symbols.none(DefaultStdlib.get()),
                PublishedDeclarations.NONE, DeclarationKinds.NONE);
        // Read once where there is room for it. What is worked out of the body only once is then
        // known, and the readings after the first are those whose parts are held.
        assertNull(OnItsOwnStack.run("typing it with room", ROOM, () -> {
            var _ = Elaborator.elaborateOver(functions, chain, Scope.NONE, ctx, null);
        }), "there is to be room for it");

        Throwable ended = OnItsOwnStack.run("typing a function in a function", STACK, () -> {
            var _ = Elaborator.elaborateOver(functions, chain, Scope.NONE, ctx, null);
        });

        assertInstanceOf(StackOverflowError.class, ended, "the stack is to end in the chain");
        assertTrue(functions.parts().standsApart(applied(0, parameter(0)), Scope.NONE),
                "it is to end in a reading whose parts are held");
        List<String> underAReading = Arrays.stream(ended.getStackTrace())
                .map(StackTraceElement::getClassName)
                .dropWhile(each -> !each.equals(Elaborator.class.getName())).toList();
        assertEquals(List.of(), underAReading.stream()
                .filter(each -> HOLDING.stream().anyMatch(holding -> each.equals(holding.getName())
                        || each.startsWith(holding.getName() + "$"))).distinct().toList());
        assertTrue(underAReading.stream()
                .filter(Elaborator.class.getName()::equals).count() > 50,
                "the functions are to stand one inside another where it ends");
    }

    private static BindingId function(int i) {
        return new BindingId(BODY, 2 * i);
    }

    private static BindingId argument(int i) {
        return new BindingId(BODY, 2 * i + 1);
    }

    private static Hir.Binder binder(String name, BindingId binding) {
        return new Hir.Binder(WrittenName.synthetic(name, POS), binding, POS);
    }

    private static Hir.Expr parameter(int i) {
        return Hir.Var.respelled("x" + i, reaching("x" + i, argument(i)), null, POS, null);
    }

    private static Hir.Expr applied(int i, Hir.Expr to) {
        return Hir.Apply.synthetic("g" + i, reaching("g" + i, function(i)), null, WROTE,
                List.of(to), POS, null);
    }

    private static ReachName reaching(String name, BindingId binding) {
        return new ReachName.InScope(new ValueName.Local(name, binding));
    }
}
