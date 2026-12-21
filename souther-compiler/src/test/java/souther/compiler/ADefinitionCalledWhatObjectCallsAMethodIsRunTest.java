package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A helper and a value are static methods called what the model calls them, in classes Java code
 * does not name. A static method called what {@code Object} calls one of its own is a method of
 * its own to the JVM, so a definition called {@code clone}, {@code hashCode}, {@code finalize} or
 * {@code wait} is emitted under that name and runs, in its module and from another.
 */
class ADefinitionCalledWhatObjectCallsAMethodIsRunTest {

    @Test
    void aHelperAndAnExposedValueOfSuchANameAreCalled() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compileModules(List.of("""
                module lib exposing ( clone, wait )
                let clone = 30
                let wait = 4
                """, """
                module demo exposing ( use )
                import lib ( clone, wait )
                let toString = 100
                let finalize (x) = x + toString
                let hashCode (x) = x * 2
                behavior use : (n: Int) -> Int
                let use (n) = finalize(n) + hashCode(n) + clone + wait
                """)), getClass().getClassLoader());

        Object use = Emitted.behavior(loader, "demo", "use").getConstructor().newInstance();

        assertEquals(137L, Codecs.apply(use, 1L));
    }
}
