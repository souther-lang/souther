package souther.compiler.meta;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.Emitted;
import souther.compiler.diag.Diagnostic;
import souther.compiler.query.Compilation;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeReachName;
import souther.compiler.types.TypeSymbol;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.TypeSymbols;

import org.junit.jupiter.api.Test;

import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.ClassFile;
import java.lang.classfile.attribute.RuntimeInvisibleAnnotationsAttribute;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A behavior that declares stages has its signature computed, and the computed one is published as
 * source (spec {@code [#a-published-signature-is-written-in-names-its-module-has]}). So it is
 * written in the names the module publishing it has — asked of the module, never assembled from the
 * type's own identity, which says which declaration it is and not what anyone calls it.
 *
 * <p>Which leaves the case where the module has no name for it. That is refused here, at the
 * behavior whose signature it is: the alternatives are an artifact naming something a reader
 * resolves to nothing — or worse, to whatever it has under that spelling — and an artifact missing a
 * declaration it says nothing about.
 */
class APublishedSignatureIsWrittenInNamesItsModuleHasTest {

    private static final String PRICING = """
            module shop.pricing exposing ( Cart, Priced, quote )
            data Cart = { n: Int }
            data Priced = { total: Int }
            behavior quote : (c: Cart) -> Priced constructs Priced
            let quote (c) = Priced { total = c.n }
            """;

    /** One type, three modules, three spellings — and none of them is the one the type would give
     *  of itself. What differs is only what each module wrote at the top of its own file. */
    @Test
    void oneTypeIsSpelledByWhateverNameTheModulePublishingItHas() {
        assertEquals("behavior checkout : (in0: Cart) -> Done",
                computedSignature("""
                        module shop.bare exposing ( Done, checkout : Done )
                        import shop.pricing ( Cart, Priced, quote )
                        data Done = { total: Int }
                        behavior place : (p: Priced) -> Done constructs Done
                        let place (p) = Done { total = p.total }
                        behavior checkout = quote >-> place
                        """, Emitted.behaviorInterface("shop.bare", "checkout")),
                "imported bare, so bare");

        assertEquals("behavior checkout : (in0: P.Cart) -> Done",
                computedSignature("""
                        module shop.aliased exposing ( Done, checkout : Done )
                        import shop.pricing as P ( Priced, quote )
                        data Done = { total: Int }
                        behavior place : (p: Priced) -> Done constructs Done
                        let place (p) = Done { total = p.total }
                        behavior checkout = quote >-> place
                        """, Emitted.behaviorInterface("shop.aliased", "checkout")),
                "reached under the alias this module gave the module that declares it");

        assertEquals("behavior checkout : (in0: shop.pricing.Cart) -> Done",
                computedSignature("""
                        module shop.qualified exposing ( Done, checkout : Done )
                        import shop.pricing ( Priced, quote )
                        data Done = { total: Int }
                        behavior place : (p: Priced) -> Done constructs Done
                        let place (p) = Done { total = p.total }
                        behavior checkout = quote >-> place
                        """, Emitted.behaviorInterface("shop.qualified", "checkout")),
                "no bare name and no alias for it here, so the module that declares it names it");
    }

    /** And what is published resolves where it is read: the module comes back under the import lines
     *  it travelled with, so its own names mean there what they meant here. */
    @Test
    void whatIsPublishedIsReadBackAsTheSameDeclaration() {
        Map<String, ClassFileImage> classes = Compiler.compileModules(List.of(PRICING, """
                module shop.bare exposing ( Done, checkout : Done )
                import shop.pricing ( Cart, Priced, quote )
                data Done = { total: Int }
                behavior place : (p: Priced) -> Done constructs Done
                let place (p) = Done { total = p.total }
                behavior checkout = quote >-> place
                """));

        // A second project, holding only the classes: it reads shop.bare's declarations back and
        // composes with the composition, typing a stage against what it takes and answers, which
        // is the round trip the published text exists for.
        Map<String, ClassFileImage> downstream = Compiler.compileModules(List.of("""
                module app exposing ( Total, run : Total )
                import shop.bare ( Done, checkout )
                data Total = { n: Int }
                behavior summed : (d: Done) -> Total constructs Total
                let summed (d) = Total { n = d.total }
                behavior run = checkout >-> summed
                """), ModulePath.of(classes));

        assertTrue(downstream.containsKey(Emitted.behaviorInterface("app", "run")),
                "app typed against what shop.bare published; got " + downstream.keySet());
    }

    /**
     * A composition takes and answers with types nobody wrote where it is declared, so the module
     * can be left without a name for one: its alias stands where the name of the type's module
     * would, or the type is a case its module keeps. Said at the composition, exposed or not.
     *
     * <p>Only of what is taken and answered with. A type one stage hands the next is in no
     * signature.
     */
    @Test
    void aTypeTheModuleHasNoNameForIsRefusedAtTheComposition() {
        String takes = "behavior stage : (x: a.Id) -> Int\nlet stage (x) = x.value\n";
        String answers = "behavior stage : (n: Int) -> a.Id constructs a.Id\n"
                + "let stage (n) = a.Id(n)\n";
        assertEquals(List.of("E1629"), saidOfRun(takes, "import b as a", "a.stage >-> inc"));
        assertEquals(List.of("E1629"), saidOfRun(answers, "import b as a", "inc >-> a.stage"));
        assertEquals(List.of(), saidOfRun(takes, "import b as q", "q.stage >-> inc"));
        assertEquals(List.of(), saidOfRun(answers + """
                behavior opened : (x: a.Id) -> Int
                let opened (x) = x.value
                """, "import b as a", "a.stage >-> a.opened"));
    }

    @Test
    void aCaseItsModuleKeepsIsRefusedAtTheCompositionThatAnswersWithIt() {
        assertEquals(List.of("E1629"), codes(ModulePath.EMPTY, """
                module up exposing ( Way, Shown, choose )
                data Shown = { n: Int }
                data Kept = { n: Int }
                data Way = Shown | Kept
                behavior choose : (n: Int) -> Way constructs Shown
                let choose (n) = Shown { n = n }
                """, """
                module app
                import up ( Shown, choose )
                behavior opened : (x: Shown) -> Int
                let opened (x) = x.n
                behavior run = choose >-> opened
                """));
    }

    /** What is said of {@code run} composed as {@code stages}, over a path where {@code b} declares
     *  {@code stage} in terms of the {@code Id} of a module {@code a} that nothing here imports. */
    private static List<String> saidOfRun(String stage, String imported, String stages) {
        ModulePath path = ModulePath.of(Compiler.compileModules(List.of(
                "module a exposing ( Id )\ndata Id = Int\n", "module b\n" + stage)));
        return codes(path, """
                module app
                %s
                behavior inc : (n: Int) -> Int
                let inc (n) = n + 1
                behavior run = %s
                """.formatted(imported, stages));
    }

    private static List<String> codes(ModulePath path, String... modules) {
        return ACompiledModel.diagnosticsOf(Compilation.ofSources(List.of(modules), path)).stream()
                .map(Diagnostic::code).toList();
    }

    /**
     * The state that does not arrive, said as one.
     *
     * <p>A composition is refused where it takes or answers with a type its module has no name for,
     * so every type reaching here is one the module has a word for. There is therefore no source that produces this, and none is invented for it: the naming is asked to
     * answer that way directly, which is the only way it can be reached. What it is held to is that
     * it stays a failure rather than becoming a signature published without the type, or one
     * published under a spelling nobody gave.
     */
    @Test
    void aTypeTheModuleHasNoNameForIsAFailureOfThisCompilerAndNotOfAProgram() {
        TypeSymbol.AtModule hidden = TypeSymbols.declared(new TypeKey("far.a", "Hidden"));
        Type type = new Type.Ref(hidden);

        assertEquals("Hidden",
                ModuleMetadata.computed("go", type, TypeReachName.Bare::new));

        IllegalStateException said = assertThrows(IllegalStateException.class,
                () -> ModuleMetadata.computed("go", type, TypeReachName.Unnameable::new));
        assertTrue(said.getMessage().contains("go"), said.getMessage());
        assertTrue(said.getMessage().contains("far.a.Hidden"), said.getMessage());
    }

    private static String computedSignature(String module, String binaryName) {
        return computedSignature(List.of(PRICING, module), binaryName);
    }

    private static String computedSignature(List<String> modules, String binaryName) {
        Map<String, ClassFileImage> classes = Compiler.compileModules(modules);
        ClassFileImage image = classes.get(binaryName);
        assertTrue(image != null, binaryName + " was not generated; got " + classes.keySet());
        for (RuntimeInvisibleAnnotationsAttribute attr : ClassFile.of().parse(image.bytes())
                .findAttributes(java.lang.classfile.Attributes.runtimeInvisibleAnnotations())) {
            for (Annotation a : attr.annotations()) {
                if (a.className().stringValue().endsWith("SoutherBehavior;")) {
                    for (AnnotationElement e : a.elements()) {
                        if (e.name().stringValue().equals("signature")) {
                            return ((AnnotationValue.OfString) e.value()).stringValue();
                        }
                    }
                }
            }
        }
        throw new AssertionError("no published signature on " + binaryName);
    }
}
