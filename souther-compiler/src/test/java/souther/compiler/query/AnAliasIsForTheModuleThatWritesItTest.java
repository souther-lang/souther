package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.Compiler;
import souther.compiler.DefaultStdlib;
import souther.compiler.meta.ModulePath;
import souther.compiler.meta.PublishedUniverse;
import souther.compiler.meta.Readback;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Whether an alias may be taken is settled by the module that takes it and what is compiled
 * together with it. A module on the class path is in the way of no alias but its importer's.
 */
class AnAliasIsForTheModuleThatWritesItTest {

    private static final String SHARED = """
            module shared exposing ( Base )

            data Base = Int
            """;

    private static final String THE_NAME = """
            module a exposing ( Box )

            data Box = Int
            """;

    /** Calls {@code shared} by the name the other module has. */
    private static String calling(String module) {
        return """
                module %s exposing ( Obj )

                import shared as a

                data Obj = { item: a.Base }
                """.formatted(module);
    }

    /** The importer and what it imports, compiled where there is no module of the other name. */
    private static final Map<String, ClassFileImage> WITHOUT_THE_NAME =
            Compiler.compileModules(List.of(SHARED, calling("lib")));

    private static final Map<String, ClassFileImage> PUBLISHED = published();

    private static Map<String, ClassFileImage> published() {
        Map<String, ClassFileImage> classes = new HashMap<>(WITHOUT_THE_NAME);
        classes.putAll(Compiler.compile(THE_NAME));
        return classes;
    }

    /** Neither one written here nor one read off the path, though another module here reads the
     *  module of that name. */
    @Test
    void aModuleOnThePathTakesNoneFromIt() {
        ACompiledModel.resolves(Compilation.ofSources(List.of(calling("app"), """
                module client

                import lib ( Obj )
                import a ( Box )

                data Both = { obj: Obj, box: Box }
                """), ModulePath.of(PUBLISHED)));
    }

    @Test
    void aModuleCompiledHereTakesNoneFromOneOnThePath() {
        ACompiledModel.resolves(Compilation.ofSources(List.of(THE_NAME, """
                module client

                import lib ( Obj )

                data One = { obj: Obj }
                """), ModulePath.of(WITHOUT_THE_NAME)));
    }

    @Test
    void oneCompiledTogetherWithItDoesAndSoDoesOneItImports() {
        ACompiledModel.refusedWith(List.of("E1508"), Compilation.ofSources(
                List.of(SHARED, THE_NAME, UNUSED), ModulePath.EMPTY));
        ACompiledModel.refusedWith(List.of("E1508"), Compilation.ofDocuments(
                Map.of("shared.sou", SHARED, "app.sou", UNUSED), Set.of("a"), ModulePath.EMPTY));
        ACompiledModel.refusedWith(List.of("E1508"), Compilation.ofSources(
                List.of(UNUSED + "import a ( Box )\n\ndata Held = { box: Box }\n"),
                ModulePath.of(PUBLISHED)));
    }

    private static final String UNUSED = """
            module app

            import shared as a
            """;

    /** What a published module says is the same whatever was asked of the classes before it. */
    @Test
    void whatWasAskedForFirstTakesNoneEither() {
        PublishedUniverse universe = PublishedUniverse.of(
                ModulePath.of(PUBLISHED).declarations(), DefaultStdlib.get());

        assertInstanceOf(Readback.Ready.class, universe.resolved("a"));
        assertInstanceOf(Readback.Ready.class, universe.resolved("lib"));
    }
}
