package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.execute.jvm.JvmProgramImages;

import static org.junit.jupiter.api.Assertions.assertSame;

/** Every reading of a module is of one loader, so its classes are defined once however many sources
 *  write rows about it. */
class AProgramIsLoadedOnceForEveryReadingOfItTest {

    @Test
    void twoReadingsOfAModuleAreOfOneLoader() {
        JvmProgramImages images = ACompiledModel.compiles(Compilation.ofSource("""
                module m exposing ( t )
                behavior t : (n: Int) -> Int
                let t (n) = n
                """, "m")).jvmProgramImages();

        assertSame(images.evaluating("m").loader(), images.evaluating("m").loader());
        assertSame(images.compileTimeLoader("m"), images.compileTimeLoader("m"));
    }
}
