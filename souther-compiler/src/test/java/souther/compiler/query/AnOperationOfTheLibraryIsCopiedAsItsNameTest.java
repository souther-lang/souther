package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.ast.Hir;
import souther.compiler.check.HelperInliner;
import souther.compiler.check.InliningPolicy;
import souther.compiler.copied.CopiedIdentity;
import souther.compiler.copied.CopyRecord;
import souther.compiler.copied.CopyTarget;
import souther.compiler.meta.ModulePath;
import souther.compiler.types.ReachName;
import souther.compiler.types.ValueName;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * What a module offers to be copied holds an operation of the library as what names it and what it
 * is given. What the operation does is what the boundary revision stands for, so a copy that held
 * its body would write out, in every module, what every module has.
 */
class AnOperationOfTheLibraryIsCopiedAsItsNameTest {

    private static final Compilation COMPILED = ACompiledModel.compiles(Compilation.ofSources(
            List.of("""
                    module lib.b exposing ( has )
                    let has (xs: List<Int>, y: Int): Bool = List.contains(y, xs)
                    """), ModulePath.of(Map.of())));

    @Test
    void theBodyOfAnOperationClosingExpandedIsNotPartOfTheOffer() {
        Hir.FnDef has = closed(InliningPolicy.FULL);
        Hir.Expansion contains = assertInstanceOf(Hir.Expansion.class, has.writtenBody());
        Hir.Expansion otherwise = new Hir.Expansion(contains.callee(),
                contains.asWritten(), contains.applies(),
                contains.handover(), contains.application(), contains.at(), contains.bound(),
                contains.given(), contains.declaredReturn(),
                new Hir.BoolLit(true, contains.pos(), contains.region()),
                contains.pos(), contains.region());

        assertEquals(offered(has), offered(has.withBody(new Hir.FnBody.Written(otherwise))));
    }

    @Test
    void theOfferIsOfTheBodyWithItsOperationsLeftStanding() {
        assertEquals(offered(closed(InliningPolicy.DISCHARGE)),
                COMPILED.db().ask(new Copies.Provided("lib.b")).value().provides()
                        .get(new CopyTarget.Helper(new ValueName.Helper("lib.b", "has"))));
    }

    private static Hir.FnDef closed(InliningPolicy policy) {
        Hir.Module settled = COMPILED.db().ask(new Bodies.Settled("lib.b")).value();
        return Bodies.carriedClosure(settled, List.of(HelperInliner.helpersOf(settled).get("has")),
                against(policy)).get("lib.b.has");
    }

    private static CopyRecord offered(Hir.FnDef closed) {
        return CopiedIdentity.helper(closed, new CopiedIdentity.Owner("lib.b", helper ->
                against(InliningPolicy.FULL).table().reached(new ReachName.Own(helper))));
    }

    private static Bodies.Expanding.Of against(InliningPolicy policy) {
        return COMPILED.db().ask(new Bodies.Expanding("lib.b", policy)).value();
    }
}
