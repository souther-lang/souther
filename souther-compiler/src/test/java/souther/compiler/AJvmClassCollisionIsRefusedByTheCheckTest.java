package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Located;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.source.SourceId;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A module whose classes the JVM cannot hold — two of its identities spelled as one class, or as two
 * names a file system that ignores case keeps as one file — is refused by the check of the module,
 * and not only where the classes are made. So what is asked
 * is the check's own answer, with nothing measured and no class made: one refusal, said once, and
 * a module that is neither observable nor shippable.
 */
class AJvmClassCollisionIsRefusedByTheCheckTest {

    private static final String A_BEHAVIOR_ON_A_DATA = """
            module probe

            data Quote = { subtotal: Int }

            behavior quote : (n: Int) -> Quote
                constructs Quote
            let quote (n) = Quote { subtotal = n }
            """;

    /** {@code source} held to be refused with {@code codes} by the check of the module. */
    private static void checkedAndRefusedWith(List<String> codes, String source) {
        ACompiledModel.refusedWith(codes, Compilation.ofSource(source, "Main"));
    }

    @Test
    void aBehaviorCapitalizedOntoADataIsSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), A_BEHAVIOR_ON_A_DATA);
    }

    @Test
    void twoBehaviorsCapitalizedOntoOneClassAreSaidOnce() {
        // `Run` is a name a behavior does not take on its own account, which is said as well.
        checkedAndRefusedWith(List.of("E2105", "E1006", "E1006"), """
                module probe

                data N = Int

                behavior run : (n: N) -> N
                    constructs N
                let run (n) = n
                behavior Run : (n: N) -> N
                    constructs N
                let Run (n) = n
                """);
    }

    @Test
    void aResultUnionCapitalizedOntoADataIsSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound
                data BillResult = { x: Int }

                behavior bill : (r: Req) -> Ok | NotFound
                    constructs Ok
                let bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                """);
    }

    @Test
    void namesThatDoNotCollideAreToldNothingOfTheKind() {
        checkedAndRefusedWith(List.of(), """
                module probe

                data Quote = { subtotal: Int }

                behavior makeQuote : (n: Int) -> Quote
                    constructs Quote
                let makeQuote (n) = Quote { subtotal = n }
                """);
    }

    @Test
    void aBehaviorNamedAsADataIsOneSpelling() {
        checkedAndRefusedWith(List.of("E1012"), """
                module probe

                data Quote = { subtotal: Int }

                behavior Quote : (n: Int) -> Quote
                    constructs Quote
                let Quote (n) = Quote { subtotal = n }
                """);
    }

    @Test
    void anInjectedBehaviorNamedAsADataIsOneSpelling() {
        checkedAndRefusedWith(List.of("E1012"), """
                module probe

                data Quote = { subtotal: Int }

                behavior Quote : (n: Int) -> Quote
                """);
    }

    /** Said once, as the one spelling it is, and still nothing is emitted from it. */
    @Test
    void aBehaviorNamedAsADataIsNotShipped() {
        Compilation compilation = Compilation.ofSource("""
                module probe

                data Quote = { subtotal: Int }

                behavior Quote : (n: Int) -> Quote
                    constructs Quote
                let Quote (n) = Quote { subtotal = n }
                """, "Main");
        assertFalse(compilation.db().ask(new Bodies.Checked("probe")).present(), "nothing to ship");
        ACompiledModel.refusedWith(List.of("E1012"), compilation);
    }

    @Test
    void twoDataWhoseNamesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data Admit = { greets: Bool }
                data admit = { greets: Bool }
                """);
    }

    @Test
    void aBehaviorAndADataWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data admit = { greets: Bool }

                behavior Admit : (n: Int) -> admit
                    constructs admit
                let Admit (n) = admit { greets = n > 0 }
                """);
    }

    @Test
    void twoBehaviorsWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data N = Int

                behavior aDmit : (n: N) -> Bool
                let aDmit (n) = n.value > 0
                behavior adMit : (n: N) -> Bool
                let adMit (n) = n.value > 1
                """);
    }

    @Test
    void aResultUnionAndADataWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound
                data Billresult = { x: Int }

                behavior Bill : (r: Req) -> Ok | NotFound
                    constructs Ok
                let Bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                """);
    }

    @Test
    void aResultUnionAndABehaviorWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound

                behavior Bill : (r: Req) -> Ok | NotFound
                    constructs Ok
                let Bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                behavior Billresult : (r: Req) -> Ok
                    constructs Ok
                let Billresult (r) = Ok { v = r.n }
                """);
    }

    @Test
    void aBridgeCaseAndADataWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data NotFound
                data Intcase = { x: Int }

                behavior Count : (n: Int) -> Int | NotFound
                let Count (n) = if n > 0 then n else NotFound
                """);
    }

    @Test
    void aBridgeCaseAndABehaviorWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), """
                module probe

                data NotFound

                behavior Count : (n: Int) -> Int | NotFound
                let Count (n) = if n > 0 then n else NotFound
                behavior Intcase : (n: Int) -> Bool
                let Intcase (n) = n > 0
                """);
    }

    @Test
    void twoBridgeCasesWhoseClassesDifferOnlyInCaseAreSaidOnce() {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("lib.sou", """
                module lib exposing ( INT )

                data INT = Int
                """);
        sources.put("probe.sou", """
                module probe

                import lib ( INT )

                data NotFound

                behavior Count : (n: Int) -> Int | NotFound
                let Count (n) = if n > 0 then n else NotFound
                behavior Wrap : (n: Int) -> INT | NotFound
                let Wrap (n) = if n > 0 then INT(n) else NotFound
                """);
        ACompiledModel.refusedWith(List.of("E2105"),
                Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                        .writtenOn(TestDay.DATE));
    }

    @Test
    void twoModulesWhoseNamesDifferOnlyInCaseAreSaidAtTheSecond() {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("a.sou", """
                module shop

                data Cart = { n: Int }
                """);
        sources.put("b.sou", """
                module Shop

                data Till = { n: Int }
                """);
        sources.put("c.sou", """
                module counter

                import Shop

                data Drawer = { till: Shop.Till }
                """);
        Compilation compilation = Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        ACompiledModel.refusedWith(List.of("E2105"), compilation);
        Map<SourceId, List<Diagnostic>> said = Located.diagnosticsOf(compilation.diagnostics());
        assertEquals(1, said.get(new SourceId("b.sou")).size(),
                "the later of the two is the one refused");
        assertEquals(List.of(), said.getOrDefault(new SourceId("a.sou"), List.of()));
        assertEquals(List.of(), said.getOrDefault(new SourceId("c.sou"), List.of()),
                "the module is declared all the same: what imports it reads it, and only where it"
                        + " would be written out is it refused");
    }

    @Test
    void aModuleTheCheckRefusesIsNeitherObservableNorShippable() {
        Compilation compilation = Compilation.ofSource(A_BEHAVIOR_ON_A_DATA, "Main");
        assertFalse(compilation.db().ask(new Bodies.Observable("probe")).present(),
                "no program to run rows against");
        assertFalse(compilation.db().ask(new Bodies.Checked("probe")).present(), "and none to ship");
        ACompiledModel.refusedWith(List.of("E2105"), compilation);
    }

    /** A measure asks the check as it asks everything it rests on, and is told the same. */
    @Test
    void aMeasureIsToldWhatTheCheckSays() {
        Compilation compilation = Compilation.ofSource(A_BEHAVIOR_ON_A_DATA, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        compilation.db().ask(new Adequacy.Coverage("probe"));
        ACompiledModel.refusedWith(List.of("E2105"), compilation);
    }
}
