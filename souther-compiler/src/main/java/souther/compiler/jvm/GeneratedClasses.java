package souther.compiler.jvm;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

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
     * The methods an evaluated module's definitions run as, by name: what is on the class handed
     * in and on every class it extends, made callable once.
     *
     * <p>Filed once per class rather than looked up per operand. Finding a method by name walks all
     * of them: asked for every operand of every row, that is the module's size again for each value
     * a row writes. The class is the loader's, and the loader is shared by every row of the module,
     * so one filing serves them all and goes when the loader does.
     */
    private static final ClassValue<Map<String, Method>> METHODS = new ClassValue<>() {
        @Override
        protected Map<String, Method> computeValue(Class<?> rows) {
            Map<String, Method> out = new HashMap<>();
            for (Class<?> each = rows; each != Object.class; each = each.getSuperclass()) {
                for (Method method : each.getDeclaredMethods()) {
                    method.setAccessible(true);   // package-private in every module
                    out.putIfAbsent(method.getName(), method);
                }
            }
            return Map.copyOf(out);
        }
    };

    /**
     * The method {@code name} of the evaluated module {@code module}, whether the model or its rows
     * are what it was emitted for, or null where none was emitted under that name.
     */
    public static Method method(ClassLoader loader, String module, String name)
            throws ClassNotFoundException {
        return METHODS.get(load(loader, new GeneratedClass.RowMethods(module))).get(name);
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
