package souther.compiler.jvm;

import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every kind of class this compiler generates is placed by {@link DeclarationClasses}: generated for
 * a declaration, or listed as generated for none, with the reason. A kind it places nowhere is one a
 * test reading which classes a declaration accounts for would not know of, and the test would find
 * the class only when a model happened to name it.
 */
class EveryKindOfGeneratedClassIsOfADeclarationOrSaysWhyNotTest {

    @Test
    void everyKindIsPlaced() {
        List<GeneratedClass> ofDeclarations = new ArrayList<>();
        ofDeclarations.addAll(DeclarationClasses.ofType(TypeSymbols.declared(new TypeKey("m", "T"))));
        ofDeclarations.addAll(DeclarationClasses.ofBehavior("m", "b"));
        ofDeclarations.addAll(DeclarationClasses.ofValue("m"));

        Set<String> placed = new TreeSet<>();
        ofDeclarations.forEach(c -> placed.add(c.getClass().getSimpleName()));
        DeclarationClasses.OF_NO_DECLARATION.keySet().forEach(c -> placed.add(c.getSimpleName()));

        assertEquals(kinds(GeneratedClass.class), placed);
    }

    /** The records under {@code type}, through every sealed interface between. */
    private static Set<String> kinds(Class<?> type) {
        Set<String> out = new TreeSet<>();
        for (Class<?> each : type.getPermittedSubclasses()) {
            if (each.isSealed()) {
                out.addAll(kinds(each));
            } else {
                out.add(each.getSimpleName());
            }
        }
        return out;
    }
}
