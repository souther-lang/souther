package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.TestDay;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which modules a module names is worked out of the module an edit is in and of no other, and
 * reading the path and looking for cycles rest on the names and not on the text.
 *
 * <p>Observed as the questions the store works out after the edit.
 */
class AnEditReadsThePathAgainOnlyWhereItNamesAnotherModuleTest {

    private static final ModulePath LIB = ModulePath.of(Compiler.compile("""
            module lib exposing ( Id )

            data Id = Int
            """));

    private static final String APP = """
            module app

            import lib ( Id )

            let one = Id(1)
            """;

    private static final String BESIDE = """
            module beside

            let two = 2
            """;

    @Test
    void anEditThatNamesWhatWasNamedWalksItsOwnModule() {
        assertEquals(Set.of("ModulesNamed app"),
                workedOutAgain(APP.replace("Id(1)", "Id(1 + 1)")));
    }

    @Test
    void oneThatNamesAnotherIsReadForAndLookedForInACycle() {
        assertEquals(Set.of("ModulesNamed app", "FromPath null", "Cycles null"),
                workedOutAgain(APP.replace("Id(1)", "lib.Id(1)")));
    }

    private static Set<String> workedOutAgain(String edited) {
        Compilation c = Compilation.ofDocuments(sources(APP), Set.of(), LIB)
                .writtenOn(TestDay.DATE);
        ACompiledModel.resolves(c);
        c.db().ask(new Front.FromPath());
        c.update(sources(edited), Set.of(), TestDay.DATE);
        Set<String> again = new TreeSet<>();
        c.db().tell(new Answering() {
            @Override
            public void started(Key<?> key) {
                if (key instanceof Front.ModulesNamed || key instanceof Front.FromPath
                        || key instanceof Names.Cycles) {
                    again.add(key.getClass().getSimpleName() + " " + key.module());
                }
            }

            @Override
            public void finished(Key<?> key) {
            }

            @Override
            public void startedOn(String module, String behavior) {
            }

            @Override
            public void finishedOn(String module, String behavior) {
            }
        });
        ACompiledModel.resolves(c);
        c.db().ask(new Front.FromPath());
        return again;
    }

    private static Map<String, String> sources(String app) {
        return Map.of("app.sou", app, "beside.sou", BESIDE);
    }
}
