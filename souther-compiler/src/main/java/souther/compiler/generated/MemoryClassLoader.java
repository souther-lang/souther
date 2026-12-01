package souther.compiler.generated;

import souther.compiler.jvm.ClassFileImage;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Loads freshly generated classes from an in-memory binary-name → class-file map, delegating
 * anything unknown to the parent loader. Used to run generated code without writing {@code .class}
 * files: the compiler's compile-time {@code $Ctfe.check} evaluation, the rows an {@code example}
 * states, and the behavior {@code souther run} drives. None of the three is the reason it exists —
 * it is how a compilation's classes become classes at all.
 *
 * <p>Holds the classes as what they are and asks for their octets where the JVM is handed them. A
 * loader keeping a map of arrays would be the compilation's classes back in a form anything holding
 * the map could write into, for as long as the loader lives — which is longer than any of them.
 */
public final class MemoryClassLoader extends ClassLoader {

    private final Map<String, ClassFileImage> classes;
    /** Classes defined on the fly (the stand-in for an injected behavior an example answers for,
     * {@code jvm.BehaviorStandIns}), cached so a name is never defined twice — which would be a
     * {@code LinkageError}. */
    private final Map<String, Class<?>> defined = new java.util.concurrent.ConcurrentHashMap<>();

    public MemoryClassLoader(Map<String, ClassFileImage> classes, ClassLoader parent) {
        super(parent);
        this.classes = classes;
    }

    /**
     * A name this loader holds is loaded from what this loader holds, and every other name is left
     * to the parent.
     *
     * <p>The default order is the other way round, and that is wrong here. A compile's classes sit
     * over a module path, and the point of putting them there is that a module being compiled is the
     * one that runs; delegating first hands the name to the path, so a class file left from an
     * earlier build answers instead. What ran was then the old code — an example was compared against
     * an implementation this compile did not produce, and a correct model was reported as one whose
     * example does not hold. It also runs code this compile did not generate, which is code with none
     * of the counting in it, so the budget that is supposed to bound an evaluation is not there.
     *
     * <p>Only for names this loader holds. Everything else — the JDK, the runtime, the compiler's own
     * classes that generated code calls into — is the parent's, and taking those away from it would
     * define a second copy of a class the caller already has.
     */
    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> already = findLoadedClass(name);
            if (already == null && (classes.containsKey(name) || defined.containsKey(name))) {
                already = findClass(name);
            }
            if (already == null) {
                return super.loadClass(name, resolve);
            }
            if (resolve) {
                resolveClass(already);
            }
            return already;
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        Class<?> onTheFly = defined.get(name);
        if (onTheFly != null) {
            return onTheFly;
        }
        ClassFileImage image = classes.get(name);
        if (image == null) {
            throw new ClassNotFoundException(name);
        }
        byte[] b = image.bytes();
        return defineClass(name, b, 0, b.length);
    }

    /** Defines {@code name} once, generating the bytes lazily only on the first (cache-miss) call — a
     * second call with the same name returns the already-defined class without rebuilding the bytecode
     * (the bytes are identical; what a stand-in answers is handed to each instance at construction,
     * not baked into the class).
     *
     * <p>Public for the caller that needs it: the stand-in for an injected behavior an
     * {@code example} answers for is defined while it runs, which is in another package. Everything this package publishes is public
     * for that kind of reason and none of it is a supported API (see {@code package-info}). */
    public Class<?> define(String name, Supplier<byte[]> bytes) {
        return defined.computeIfAbsent(name, n -> {
            byte[] b = bytes.get();
            return defineClass(n, b, 0, b.length);
        });
    }
}
