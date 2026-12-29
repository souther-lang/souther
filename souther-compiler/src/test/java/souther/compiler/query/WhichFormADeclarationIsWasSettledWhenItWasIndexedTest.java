package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.check.DeclarationKind;
import souther.compiler.meta.ModulePath;
import souther.compiler.types.TypeKey;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which form a declaration is, and what it says, are two facts with two lifetimes.
 *
 * <p>The form is settled when the module is indexed: what the author wrote is a product, a sum or a
 * unit, and nothing below changes which. What the declaration says is worked out much further up,
 * out of the names in it resolving — so it moves when a field's type changes, when a clause is
 * rewritten, and when a line above the declaration moves.
 *
 * <p>Held as one answer, a reader that only had to tell a sum from a product would be told about
 * every one of those. Held apart, it is told about the one thing it asked: this pins what the form
 * is read off, and what it is where no module of the compilation wrote the declaration.
 */
class WhichFormADeclarationIsWasSettledWhenItWasIndexedTest {

    private static final TypeKey AMOUNT = new TypeKey("shop.prices", "Amount");

    private static final String PRODUCT = """
            module shop.prices exposing ( Amount )

            data Amount = { value: Int }
                invariant value >= 0

            data Note = Int
            """;

    /** Nothing is any form where nothing declares it. */
    @Test
    void anAddressNothingDeclaresHasNoForm() {
        Compilation c = compiling(PRODUCT);
        assertNull(kind(c, new TypeKey("shop.prices", "Nothing")),
                "a name its module does not write");
    }

    /**
     * The form of what the language declares, which no module of this compilation wrote.
     *
     * <p>Beside {@link Names.CompilationDeclares}, which answers no for the same name: whether
     * <em>this compilation</em> declares something and which form a declaration is are two
     * questions, and a reader asking a library name's form is asking the second.
     */
    @Test
    void whatTheLanguageDeclaresHasAFormToo() {
        Compilation c = compiling(PRODUCT);
        assertEquals(DeclarationKind.SUM,
                kind(c, new TypeKey("souther.decimal", "RoundingMode")),
                "the language's rounding modes are a sum, whoever is asking");
        assertEquals(Boolean.FALSE,
                c.db().ask(new Names.CompilationDeclares(
                        new TypeKey("souther.decimal", "RoundingMode"))).value(),
                "and no module of this compilation declares it, which is the other question");
    }

    /**
     * What the form is read off, said as what it depends on rather than as prose.
     *
     * <p>The declaration as it was indexed, and the library for the names no module wrote. Nothing
     * of what resolving, normalising or publishing made of it — which is the whole of why a reader
     * of the form is left alone by an edit that moves the declaration or changes what it says. Held
     * as a sentence in a comment this would go quiet the day something else was asked; held here it
     * reddens.
     */
    @Test
    void theFormIsReadOffTheDeclarationAsItWasIndexedAndNothingFurtherUp() {
        Compilation c = compiling(PRODUCT);
        kindOf(c);

        Set<String> asked = c.db().dependenciesOf(new Names.DeclarationKindOf(AMOUNT)).stream()
                .map(each -> each.getClass().getName())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        assertEquals(Set.of("souther.compiler.query.Names$Declaration"), asked,
                "the form comes off the indexed declaration and off nothing that reads one");
    }

    private static DeclarationKind kindOf(Compilation c) {
        return kind(c, AMOUNT);
    }

    private static DeclarationKind kind(Compilation c, TypeKey named) {
        Answer<DeclarationKind> answer = c.db().ask(new Names.DeclarationKindOf(named));
        return answer.present() ? answer.value() : null;
    }

    private static Compilation compiling(String source) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("prices.sou", source);
        Compilation c = ACompiledModel.compiles(
                Compilation.ofDocuments(byId, Set.of(), ModulePath.EMPTY)
                        .writtenOn(TestDay.DATE));
        assertTrue(c.db().allReports().isEmpty(), "the workspace compiles to begin with: "
                + c.db().allReports());
        return c;
    }
}
