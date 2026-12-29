package souther.compiler.examples;

import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.generated.MemoryClassLoader;
import souther.compiler.codegen.Backend;
import souther.compiler.jvm.GeneratedClasses;

import java.lang.reflect.Method;

/**
 * Runs the method a row's operand was emitted as: a {@code static} method of the evaluated module's
 * taking nothing and answering with the value that operand is ({@link GeneratedClasses#method}).
 *
 * <p>This is where an {@code example} meets the JVM — the class, the method name, the reflection and
 * what a failure inside it means — so the reading that builds a row does not have to know any of it.
 *
 * <p>Nothing here names what ran. The operand is the row's own account of itself and is what every
 * report from the row quotes; the method it was emitted under is the module's own business, under a
 * name no source could spell, and an address like that reaching an author is the same kind of leak
 * as refusing a call for how it happens to be compiled.
 *
 * <p>One instance belongs to one row's evaluation, which is what its loader belongs to.
 */
final class OperandRunner {

    private final String module;
    private final MemoryClassLoader loader;

    OperandRunner(String module, MemoryClassLoader loader) {
        this.module = module;
        this.loader = loader;
    }

    /**
     * Runs the method emitted under {@code emittedAs}, answering with the value it computed.
     *
     * @throws GeneratedClassDefect where the method is not there or cannot be called. The operand
     *                              was compiled, so that is this compiler's output not being what
     *                              it was made as, and nothing about the value
     */
    Object run(String emittedAs) {
        Method method;
        try {
            method = GeneratedClasses.method(loader, module, Backend.helperMethod(emittedAs));
        } catch (ClassNotFoundException e) {
            throw new GeneratedClassDefect("the values `" + module + "` computes are in no class", e);
        }
        if (method == null) {
            throw new GeneratedClassDefect("no method was emitted as `" + emittedAs + "`", null);
        }
        return InvocationFailure.calling(emittedAs, () -> method.invoke(null));
    }
}
