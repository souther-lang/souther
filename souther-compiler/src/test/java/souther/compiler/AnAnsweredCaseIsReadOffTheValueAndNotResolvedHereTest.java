package souther.compiler;

import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;

import souther.compiler.meta.ModulePath;
import souther.compiler.observe.RowOutcome;
import souther.compiler.query.Compilation;
import souther.compiler.query.Output;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.TypeSymbol;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which case a behavior answered with is read off the value, and the value carries its module.
 *
 * <p>A row's answer arrives as a live value of the class it was generated as, and that class names
 * the module that declares it. Asking instead what this module means by the class's simple name
 * answers for whatever this module has under that spelling: nothing, where the type is reached
 * through an alias, and the wrong declaration where the reading module spells something else the
 * same.
 *
 * <p>Two modules, because that is where the two ways of asking come apart. The reading module both
 * reaches the type through an alias and spells something else the same, and its rows hold, so a
 * difference here is a difference in what was recorded about rows that passed.
 */
class AnAnsweredCaseIsReadOffTheValueAndNotResolvedHereTest {

    private static final String LIB = """
            module lib exposing ( Yes, No, Answer )

            data Yes
            data No
            data Answer = Yes | No
            """;

    /**
     * Reaches the type through an alias and declares something else of the spelling its cases carry.
     * A lookup by that spelling answers with this module's declaration, which the rows never
     * mention and no value of theirs is.
     */
    private static final String SPELLS_ITS_OWN = """
            module shadows exposing ( In, Yes, h )

            import lib as up

            data In = { n: Int }
            data Yes = { irrelevant: String }

            behavior h : (i: In) -> up.Answer
            let h (i) = if i.n > 0 then up.Yes else up.No

            example h
                | "yes" : (In { n = 1 }) -> up.Yes
                | "no"  : (In { n = 0 }) -> up.No
            """;

    private static List<TypeSymbol> armsAnsweredIn(String module, String source) {
        Compilation compilation = Compilation.ofSources(List.of(LIB, source), ModulePath.EMPTY);
        ACompiledModel.compiles(compilation);
        SourceId sourceId = compilation.exampleSourcesOf(module).getFirst();
        List<RowOutcome> rows = compilation.db()
                .ask(new Output.Examples(module, sourceId))
                .value().rows();
        assertEquals(2, rows.size(), rows.toString());
        return rows.stream().map(RowOutcome::resultArm).toList();
    }

    /**
     * An answer of the wrong declaration is a reading that succeeded and means something else, and
     * nothing in the report says which of the two `Yes` a row confirmed.
     */
    @Test
    void aModuleThatSpellsSomethingElseTheSameObservesTheCasesItsRowsAnswerWith() {
        assertEquals(List.of(TypeSymbols.declared(new TypeKey("lib", "Yes")), TypeSymbols.declared(new TypeKey("lib", "No"))),
                armsAnsweredIn("shadows", SPELLS_ITS_OWN),
                "the case a row answered with is the one the value is, and this module's `Yes` is"
                        + " not a value any of these rows produced");
    }}
