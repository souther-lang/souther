package souther.compiler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Located;
import souther.compiler.diag.msg.ModuleMessage;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.Library;
import souther.compiler.jvm.SoutherJvmAbi;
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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * A module whose classes the JVM cannot hold — two of its identities spelled as one class, or as two
 * names a file system that ignores case keeps as one file — is refused by the check of the module,
 * and not only where the classes are made. So what is asked
 * is the check's own answer, with nothing measured and no class made: one refusal, said once, and
 * a module that is neither observable nor shippable.
 *
 * <p>What is generated for a behavior is no name a declaration has, so a declaration spelled as
 * one of those names, in any case, is told nothing of the kind.
 */
class AJvmClassCollisionIsRefusedByTheCheckTest {

    private static final String TWO_DATA_APART_ONLY_IN_CASE = """
            module probe

            data Admit = { greets: Bool }
            data admit = { greets: Bool }
            """;

    /** {@code source} held to be refused with {@code codes} by the check of the module. */
    private static void checkedAndRefusedWith(List<String> codes, String source) {
        ACompiledModel.refusedWith(codes, Compilation.ofSource(source, "Main"));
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
    void aBehaviorAndADataOfItsNameCapitalizedAreToldNothingOfTheKind() {
        checkedAndRefusedWith(List.of(), """
                module probe

                data Quote = { subtotal: Int }

                behavior quote : (n: Int) -> Quote
                    constructs Quote
                let quote (n) = Quote { subtotal = n }
                """);
    }

    @Test
    void aDataSpelledAsAResultUnionIsToldNothingOfTheKind() {
        for (String data : List.of("BillResult", "Billresult", "Bill", "bill_")) {
            checkedAndRefusedWith(List.of(), """
                    module probe

                    data Req = { n: Int }
                    data Ok = { v: Int }
                    data NotFound
                    data %s = { x: Int }

                    behavior bill : (r: Req) -> Ok | NotFound
                        constructs Ok
                    let bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                    """.formatted(data));
        }
    }

    @Test
    void aBehaviorSpelledAsAResultUnionIsToldNothingOfTheKind() {
        checkedAndRefusedWith(List.of(), """
                module probe

                data Req = { n: Int }
                data Ok = { v: Int }
                data NotFound

                behavior bill : (r: Req) -> Ok | NotFound
                    constructs Ok
                let bill (r) = if r.n > 0 then Ok { v = r.n } else NotFound
                behavior billResult : (r: Req) -> Ok
                    constructs Ok
                let billResult (r) = Ok { v = r.n }
                """);
    }

    @Test
    void aDeclarationSpelledAsABridgeCaseIsToldNothingOfTheKind() {
        for (String beside : List.of("data IntCase = { x: Int }", "data Intcase = { x: Int }",
                "behavior intCase : (n: Int) -> Bool\nlet intCase (n) = n > 0")) {
            checkedAndRefusedWith(List.of(), """
                    module probe

                    data NotFound

                    behavior count : (n: Int) -> Int | NotFound
                    let count (n) = if n > 0 then n else NotFound
                    %s
                    """.formatted(beside));
        }
    }

    /** Two members of one spelling from two places are two cases, each named after the whole of
     *  what it is. */
    @Test
    void twoMembersOfOneSpellingAreBridgedAsTwoCases() {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("lib.sou", """
                module lib exposing ( INT )

                data INT = Int
                """);
        sources.put("probe.sou", """
                module probe

                import lib ( INT )

                data NotFound

                behavior count : (n: Int) -> Int | NotFound
                let count (n) = if n > 0 then n else NotFound
                behavior wrap : (n: Int) -> INT | NotFound
                let wrap (n) = if n > 0 then INT(n) else NotFound
                """);
        ACompiledModel.refusedWith(List.of(),
                Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                        .writtenOn(TestDay.DATE));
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

    /** What is generated from each of two behaviors of one class is one class too, and the model
     *  is told of the behaviors, once. */
    @Test
    void twoBehaviorsOfOneClassThatAnswerUnionsAreSaidOnceAsTheBehaviors() {
        checkedAndRefusedWith(List.of("E2105", "E1006", "E1006"), """
                module probe

                data N = Int
                data Refused

                behavior run : (n: N) -> N | Refused | Int
                    constructs N
                let run (n) = if n.value > 1 then n else if n.value > 0 then 1 else Refused
                behavior Run : (n: N) -> N | Refused | Int
                    constructs N
                let Run (n) = if n.value > 1 then n else if n.value > 0 then 1 else Refused
                """);
    }

    /** A declaration written twice is one class named twice, which is no two classes under one
     *  name: it is refused as the second declaration of its name and as nothing else. */
    @Test
    void aDataDeclaredTwiceIsRefusedAsDeclaredTwice() {
        checkedAndRefusedWith(List.of("E1011"), """
                module probe

                data Admit = { greets: Bool }
                data Admit = { greets: Bool }
                """);
    }

    @Test
    void aBehaviorDeclaredTwiceIsRefusedAsDeclaredTwice() {
        checkedAndRefusedWith(List.of("E1011"), """
                module probe

                data N = Int

                behavior run : (n: N) -> N | Int
                let run (n) = if n.value > 1 then n else 1
                behavior run : (n: N) -> N | Int
                let run (n) = if n.value > 1 then n else 1
                """);
    }

    @Test
    void twoDataWhoseNamesDifferOnlyInCaseAreSaidOnce() {
        checkedAndRefusedWith(List.of("E2105"), TWO_DATA_APART_ONLY_IN_CASE);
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

    /**
     * A name a module is under is held to the rule as the module's own is: the classes of
     * {@code shop.order} and of {@code Shop.customer} go under {@code shop} and {@code Shop},
     * one directory where case is not told apart. Two modules under one spelling are not refused.
     */
    @Test
    void twoModulesUnderNamesThatDifferOnlyInCaseAreSaidAtTheSecond() {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("a.sou", "module shop.order\n\ndata Cart = { n: Int }\n");
        sources.put("b.sou", "module shop.customer\n\ndata Card = { n: Int }\n");
        sources.put("c.sou", "module Shop.customer\n\ndata Till = { n: Int }\n");
        Compilation compilation = Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);

        ACompiledModel.refusedWith(List.of("E2105"), compilation);
        Map<SourceId, List<Diagnostic>> said = Located.diagnosticsOf(compilation.diagnostics());
        assertEquals(List.of(), said.getOrDefault(new SourceId("a.sou"), List.of()));
        assertEquals(List.of(), said.getOrDefault(new SourceId("b.sou"), List.of()),
                "two modules under one spelling of a name stand together");
        assertEquals(new ModuleMessage.TwoModulesDifferOnlyInCase(
                        "Shop.customer", "Shop", "shop.order", "shop"),
                said.get(new SourceId("c.sou")).getFirst().said());
    }

    /**
     * The rule is asked of the packages the classes are written in, and not of the modules'
     * names. {@code int} and {@code new} are words Java keeps, written {@code int$} and
     * {@code new$}, which no disk takes for {@code INT} or {@code NEW}. {@code record} is a word
     * a package may be called, so it is written as it is and stands in the way of {@code Record}.
     */
    @ParameterizedTest
    @CsvSource({
        "shop.int,       shop.INT,          false",
        "shop.new.order, shop.NEW.customer, false",
        "shop.record,    shop.Record,       true",
    })
    void modulesAreApartInCaseByThePackagesTheyAreWrittenIn(String first, String second,
                                                           boolean refused) {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("a.sou", "module " + first + "\n\ndata Cart = { n: Int }\n");
        sources.put("b.sou", "module " + second + "\n\ndata Card = { n: Int }\n");

        ACompiledModel.refusedWith(refused ? List.of("E2105") : List.of(),
                Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                        .writtenOn(TestDay.DATE));
    }

    private static final String A_TYPE_CALLED_ORDER = """
            module demo

            data Order = { n: Int }
            """;

    /**
     * A type's class and a module's package of one name are refused at the type, whether the
     * package is the module's own or one its own is under. Java reads {@code demo.Order} as one
     * of the two and so names neither.
     */
    @Test
    void aTypeCalledWhatAModulesPackageIsCalledIsRefusedAtTheType() {
        for (String module : List.of("demo.Order", "demo.Order.shipping.internal")) {
            Map<String, String> sources = new LinkedHashMap<>();
            sources.put("a.sou", A_TYPE_CALLED_ORDER);
            sources.put("b.sou", """
                    module %s

                    data Parcel = { n: Int }
                    """.formatted(module));
            Compilation compilation = Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                    .writtenOn(TestDay.DATE);
            ACompiledModel.refusedWith(List.of("E2111"), compilation);
            assertEquals(1, Located.diagnosticsOf(compilation.diagnostics())
                    .get(new SourceId("a.sou")).size(), module);
        }
    }

    /** A package beside the type's class, and one the type's module is under, are no clash. */
    @Test
    void aModuleBesideOrAboveATypeIsToldNothingOfTheKind() {
        for (String module : List.of("demo.Orders", "demo.order.shipping", "de")) {
            Map<String, String> sources = new LinkedHashMap<>();
            sources.put("a.sou", A_TYPE_CALLED_ORDER);
            sources.put("b.sou", """
                    module %s

                    data Parcel = { n: Int }
                    """.formatted(module));
            ACompiledModel.refusedWith(List.of(),
                    Compilation.ofDocuments(sources, Set.of(), ModulePath.EMPTY)
                            .writtenOn(TestDay.DATE));
        }
    }

    /**
     * A module is not compiled into a package of a library its classes run on, each library's
     * asked by one of its packages; and a package above or under one is no package of it. The
     * runtime's packages are under the reserved {@code souther} namespace, which no module outside
     * the core takes in the first place.
     */
    @Test
    void aModuleInAPackageOfALibraryIsRefusedAndOneBesideItIsNot() {
        for (Library library : Library.values()) {
            if (library == Library.RUNTIME) {
                continue;
            }
            ACompiledModel.refusedWith(List.of("E2112"), Compilation.ofSource(
                    "module " + library.packages().getFirst() + "\n\ndata Parcel = { n: Int }\n",
                    "Main").writtenOn(TestDay.DATE));
        }
        for (String beside : List.of("net.unit8.raoh.demo", "net.unit8")) {
            ACompiledModel.refusedWith(List.of(), Compilation.ofSource(
                    "module " + beside + "\n\ndata Parcel = { n: Int }\n", "Main")
                    .writtenOn(TestDay.DATE));
        }
    }

    /**
     * What the class path holds is asked as well: a module compiled under a class that is there,
     * which the path is asked by name, and a type compiled as the package of a module that is
     * there and is read. A module there that nothing reads is not asked after.
     */
    @Test
    void aClassOnThePathAndAPackageCompiledHereOfOneNameAreRefused() {
        ModulePath aTypeThere = onThePath(A_TYPE_CALLED_ORDER);
        ACompiledModel.refusedWith(List.of("E2111"), Compilation.ofSource("""
                module demo.Order.shipping

                data Parcel = { n: Int }
                """, "Main", aTypeThere).writtenOn(TestDay.DATE));

        ModulePath aModuleThere = onThePath("""
                module demo.Order exposing ( Parcel )

                data Parcel = { n: Int }
                """);
        ACompiledModel.refusedWith(List.of("E2111"), Compilation.ofSource("""
                module demo

                import demo.Order ( Parcel )

                data Order = { parcel: Parcel }
                """, "Main", aModuleThere).writtenOn(TestDay.DATE));
        ACompiledModel.refusedWith(List.of(),
                Compilation.ofSource(A_TYPE_CALLED_ORDER, "Main", aModuleThere)
                        .writtenOn(TestDay.DATE));
    }

    /**
     * What is compared is the name each is written under and not the one the model gives it. A
     * type called {@code record} is the class {@code record$} and a module's part called that is
     * the package {@code record}, so the two stand together, compiled at once or one of them read
     * off the class path; {@code int} is written {@code int$} in both places, and is refused.
     */
    @Test
    void aTypeAndAModuleAreHeldToTheNamesTheyAreWrittenUnder() {
        String aModule = """
                module demo.%s exposing ( Line )

                data Line = { n: Int }
                """;
        String aType = """
                module demo

                import demo.%1$s ( Line )

                data %1$s = { line: Line }
                """;
        Map<String, String> together = new LinkedHashMap<>();
        together.put("a.sou", aType.formatted("record"));
        together.put("b.sou", aModule.formatted("record"));
        ACompiledModel.refusedWith(List.of(),
                Compilation.ofDocuments(together, Set.of(), ModulePath.EMPTY)
                        .writtenOn(TestDay.DATE));
        ACompiledModel.refusedWith(List.of(), Compilation.ofSource(aType.formatted("record"),
                "Main", onThePath(aModule.formatted("record"))).writtenOn(TestDay.DATE));

        ACompiledModel.refusedWith(List.of("E2111"), Compilation.ofSource(aType.formatted("int"),
                "Main", onThePath(aModule.formatted("int"))).writtenOn(TestDay.DATE));

        // Every word that is kept as a type's name and not as a package's is written apart.
        for (String word : List.of("record", "permits", "sealed", "var", "yield")) {
            assertNotEquals(SoutherJvmAbi.packageOf("demo." + word),
                    SoutherJvmAbi.declaredValueClass("demo", word), word);
        }
    }

    /**
     * A module and a type called words Java keeps are read off the class path by the names the
     * model gives them, their classes being found under the names the ABI writes.
     */
    @Test
    void aModuleOfWordsJavaKeepsIsReadOffTheClassPathByItsOwnName() {
        ModulePath there = onThePath("""
                module shop.new exposing ( record )

                data record = { class: Int }
                """);

        ACompiledModel.refusedWith(List.of(), Compilation.ofSource("""
                module till

                import shop.new ( record )

                data Drawer = { held: record }
                    invariant held.class >= 0
                """, "Main", there).writtenOn(TestDay.DATE));
    }

    /** The classes {@code source} compiles to, as a class path another compile is given. */
    private static ModulePath onThePath(String source) {
        Map<String, ClassFileImage> classes =
                Compilation.ofSource(source, "Main").writtenOn(TestDay.DATE).classes();
        return name -> classes.containsKey(name) ? classes.get(name).bytes() : null;
    }

    @Test
    void aModuleTheCheckRefusesIsNeitherObservableNorShippable() {
        Compilation compilation = Compilation.ofSource(TWO_DATA_APART_ONLY_IN_CASE, "Main");
        assertFalse(compilation.db().ask(new Bodies.Observable("probe")).present(),
                "no program to run rows against");
        assertFalse(compilation.db().ask(new Bodies.Checked("probe")).present(), "and none to ship");
        ACompiledModel.refusedWith(List.of("E2105"), compilation);
    }

    /** A measure asks the check as it asks everything it rests on, and is told the same. */
    @Test
    void aMeasureIsToldWhatTheCheckSays() {
        Compilation compilation = Compilation.ofSource(TWO_DATA_APART_ONLY_IN_CASE, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        compilation.db().ask(new Adequacy.Coverage("probe"));
        ACompiledModel.refusedWith(List.of("E2105"), compilation);
    }
}
