package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.runtime.ConstraintViolation;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * This repository's classes loaded apart, with one bound of the runtime written as {@link #MOST},
 * and generated classes beside them: for what a run does past a bound no test can build a value to.
 *
 * <p>Every part of the runtime sees that bound, as every part of it sees its own: a bound given to
 * one call would leave out the parts that read it for themselves. It is found by its number, so what
 * else the runtime holds to the same number is shortened too.
 */
public final class ShortRuntime extends ClassLoader {

    /** What the bound is here. */
    public static final long MOST = 2;

    private final long bound;
    private final Map<String, ClassFileImage> generated;

    /** The runtime holding {@link #MOST} where it is written to hold {@code bound}. */
    public ShortRuntime(long bound, Map<String, ClassFileImage> generated) {
        super(ShortRuntime.class.getClassLoader());
        this.bound = bound;
        this.generated = generated;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded != null) {
                return loaded;
            }
            if (generated.containsKey(name)) {
                byte[] bytes = generated.get(name).bytes();
                return defineClass(name, bytes, 0, bytes.length);
            }
            return name.startsWith("souther.") ? again(name) : super.loadClass(name, resolve);
        }
    }

    /** The class of that name defined here too, from the artifact it is in, whose version is what
     *  generated code asks of the runtime it is on. */
    private Class<?> again(String name) throws ClassNotFoundException {
        Class<?> theirs = getParent().loadClass(name);
        try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (in == null) {
                throw new ClassNotFoundException(name);
            }
            byte[] bytes = in.readAllBytes();
            if (name.startsWith("souther.runtime.")) {
                bytes = shortened(bytes);
            }
            return defineClass(name, bytes, 0, bytes.length, theirs.getProtectionDomain());
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
    }

    private byte[] shortened(byte[] bytes) {
        ClassFile files = ClassFile.of();
        CodeTransform shorter = (code, element) -> {
            if (element instanceof ConstantInstruction constant
                    && constant.constantValue().equals(bound)) {
                code.loadConstant(MOST);
            } else {
                code.with(element);
            }
        };
        return files.transformClass(files.parse(bytes), ClassTransform.transformingMethodBodies(shorter));
    }

    /** What the public static {@code method} of {@code owner} taking so many arguments answers
     *  here. */
    public Object call(Class<?> owner, String method, Object... arguments) throws Exception {
        Method found = Arrays.stream(loadClass(owner.getName()).getMethods())
                .filter(m -> m.getName().equals(method) && Modifier.isStatic(m.getModifiers())
                        && m.getParameterCount() == arguments.length)
                .findFirst().orElseThrow();
        return found.invoke(null, arguments);
    }

    /** The {@link ConstraintViolation} of this runtime that call ends with. */
    public Throwable violation(Class<?> owner, String method, Object... arguments) {
        Throwable thrown = assertThrows(InvocationTargetException.class,
                () -> call(owner, method, arguments), owner.getSimpleName() + "." + method)
                .getCause();
        assertEquals(ConstraintViolation.class.getName(), thrown.getClass().getName(),
                thrown::toString);
        return thrown;
    }

    /** The name of the reason that call ends the run for. */
    public String reason(Class<?> owner, String method, Object... arguments) throws Exception {
        Throwable thrown = violation(owner, method, arguments);
        return thrown.getClass().getMethod("reason").invoke(thrown).toString();
    }
}
