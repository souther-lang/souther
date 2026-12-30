package souther.compiler.jvm;

import java.lang.reflect.Method;

/**
 * Entering a class this compilation emitted, from Java.
 *
 * <p>A caller says which generated class it wants and gets the class; what that class is called is
 * never in the caller's hands. This is ergonomics rather than a prohibition — a reader that genuinely
 * needs the name asks {@link SoutherJvmAbi#nameOf} and reads {@link JvmClassName#binaryName()} — but
 * it is what almost every reader wanted, and going through it means the name a reader is sent to is
 * the name that was emitted.
 */
public final class GeneratedClasses {

    private GeneratedClasses() {}

    /** The class {@code generated} was emitted as, loaded from {@code loader}. */
    public static Class<?> load(ClassLoader loader, GeneratedClass generated) throws ClassNotFoundException {
        return loader.loadClass(SoutherJvmAbi.nameOf(generated).binaryName());
    }

    /**
     * The codec {@code which} of {@code of}, as the classes {@code loader} holds offer it.
     *
     * <p>Reached whether or not the type is exposed. What a module exposes is what leaves it, and
     * a reader inside this compiler does not: the class of a type its module keeps is not public,
     * so the method is taken as declared and opened.
     *
     * @throws ReflectiveOperationException where the classes hold no such codec
     */
    public static Object codec(ClassLoader loader, GeneratedClass.Encodable of,
                               SoutherJvmAbi.CodecFactory which)
            throws ReflectiveOperationException {
        Method factory = load(loader, new GeneratedClass.Codec(of))
                .getDeclaredMethod(which.method());
        factory.setAccessible(true);
        return factory.invoke(null);
    }

    /**
     * The accessor the field a model calls {@code field} is read by on {@code data}, the class of
     * a value of a declared type.
     *
     * <p>Opened, for the reason {@link #codec} opens what it takes: the class of a type its module
     * keeps is not public.
     *
     * @throws ReflectiveOperationException where the class reads no such field
     */
    public static Method accessor(Class<?> data, String field)
            throws ReflectiveOperationException {
        Method accessor = data.getDeclaredMethod(SoutherJvmAbi.fieldName(field));
        accessor.setAccessible(true);
        return accessor;
    }
}
