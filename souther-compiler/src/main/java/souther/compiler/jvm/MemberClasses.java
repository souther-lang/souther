package souther.compiler.jvm;

import java.lang.classfile.AttributeMapper;
import java.lang.classfile.AttributedElement;
import java.lang.classfile.Attributes;
import java.lang.classfile.BufWriter;
import java.lang.classfile.ClassElement;
import java.lang.classfile.ClassReader;
import java.lang.classfile.CustomAttribute;
import java.lang.classfile.attribute.InnerClassInfo;
import java.lang.classfile.attribute.InnerClassesAttribute;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * What a class file says of the classes it names that are members of other classes.
 *
 * <p>A class file names a class by its binary name, and whether that class is a member of another
 * is not in the name. Each file says it of every member it names and of every member it has, its
 * own class among them where that is one, and of the class each of those is a member of in turn.
 * A reader holding the one file, a Java compiler or a tool, learns it from nowhere else.
 *
 * <p>So it is one thing every class this compiler builds is handed ({@link #said}), which reads
 * what the class names once that is settled, and not something the code writing a class remembers
 * at each class it mentions. A class that names no member says so with nothing listed. What a named class is comes from whoever knows that class and never from how its
 * name is spelled: a generated name holds {@code $} whether or not the class is a member.
 */
public final class MemberClasses {

    private MemberClasses() {}

    /** The modifiers a class file writes of a member class. */
    private static final int WRITTEN = Arrays.stream(AccessFlag.values())
            .filter(flag -> flag.locations().contains(AccessFlag.Location.INNER_CLASS))
            .mapToInt(AccessFlag::mask).reduce(0, (all, each) -> all | each);

    /** One answer per class this compiler is built against: a class is a member of what it is for
     *  as long as it is loaded. */
    private static final Map<String, Optional<InnerClassInfo>> OF_THIS_COMPILERS =
            new ConcurrentHashMap<>();

    /**
     * What the class being built says of every member class it names or has, to be handed to its
     * builder after everything else the class holds.
     *
     * <p>Worked out as the class is written and not as it is built. Which classes a class names is
     * settled only then: the frames a method is verified by are made while it is written, and name
     * classes nothing in its code does. The attributes of a class are written after its methods,
     * so by then its constant pool holds every class it names.
     *
     * @param has    the classes that are members of the class being built
     * @param whatIs what a class naming the given class says of it, or nothing where it is a class
     *               of its package
     */
    public static ClassElement said(Collection<String> has,
                                    Function<String, Optional<InnerClassInfo>> whatIs) {
        return new Said(has, whatIs);
    }

    private static final class Said extends CustomAttribute<Said> {
        private final Collection<String> has;
        private final Function<String, Optional<InnerClassInfo>> whatIs;

        Said(Collection<String> has, Function<String, Optional<InnerClassInfo>> whatIs) {
            super(WRITTEN_LAST);
            this.has = List.copyOf(has);
            this.whatIs = whatIs;
        }
    }

    private static final AttributeMapper<Said> WRITTEN_LAST = new AttributeMapper<>() {
        @Override
        public String name() {
            return Attributes.NAME_INNER_CLASSES;
        }

        @Override
        public Said readAttribute(AttributedElement enclosing, ClassReader cf, int pos) {
            throw new UnsupportedOperationException("read as the attribute it is written as");
        }

        @Override
        public void writeAttribute(BufWriter buf, Said said) {
            Deque<String> named = new ArrayDeque<>(said.has);
            for (PoolEntry entry : buf.constantPool()) {
                if (entry instanceof ClassEntry cls) {
                    named.add(cls.name().stringValue());
                }
            }
            // By the name, so two generations that wrote the same class say the same members in
            // the same order. Only the members are kept: a constant pool names a class once, so
            // a class is met again only as the class a member is a member of.
            SequencedMap<String, InnerClassInfo> members = new TreeMap<>();
            while (!named.isEmpty()) {
                String each = named.remove();
                if (each.startsWith("[")) {
                    // An array is named by its descriptor, and what it holds is the class in
                    // question.
                    ClassDesc held = ClassDesc.ofDescriptor(each);
                    while (held.isArray()) {
                        held = held.componentType();
                    }
                    if (held.isPrimitive()) {
                        continue;
                    }
                    each = held.descriptorString()
                            .substring(1, held.descriptorString().length() - 1);
                }
                InnerClassInfo member = said.whatIs.apply(each).orElse(null);
                if (member != null && members.putIfAbsent(each, member) == null) {
                    member.outerClass().ifPresent(outer -> named.add(outer.name().stringValue()));
                }
            }
            Attributes.innerClasses().writeAttribute(buf,
                    InnerClassesAttribute.of(List.copyOf(members.values())));
        }

        @Override
        public AttributeStability stability() {
            return AttributeStability.CP_REFS;
        }
    };

    /**
     * What a class naming {@code named} says of it where it is a class this compiler is itself
     * built against: one of the runtime, of a library the generated code calls, or of the platform.
     * Nothing where it is a class of its package.
     *
     * <p>Asked of the class itself, which answers from its own file, so nothing here knows which of
     * those classes are members or keeps a list a new call into the runtime would have to be added
     * to.
     *
     * @throws IllegalStateException where this compiler has no such class
     */
    public static Optional<InnerClassInfo> ofThisCompilers(String named) {
        return OF_THIS_COMPILERS.computeIfAbsent(named,
                each -> asLoadedBy(MemberClasses.class.getClassLoader(), each));
    }

    /**
     * What a class naming {@code named} says of it, as the class {@code loader} finds under that
     * name answers; nothing where it is a class of its package.
     *
     * @throws IllegalStateException where {@code loader} finds no such class. A class nothing can
     *         be asked about is not a class of its package for that, and saying nothing of it
     *         would leave a member unsaid with nothing to show for it
     */
    public static Optional<InnerClassInfo> asLoadedBy(ClassLoader loader, String named) {
        String binaryName = named.replace('/', '.');
        Class<?> cls;
        try {
            cls = Class.forName(binaryName, false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            throw new IllegalStateException("a generated class names " + binaryName
                    + ", which is no class of the program being compiled and none that can be"
                    + " asked what it is a member of", e);
        }
        if (cls.getEnclosingClass() == null) {
            return Optional.empty();
        }
        // A class declared in a method or an expression is enclosed and is no member, and one with
        // no name has none to say.
        return Optional.of(InnerClassInfo.of(ClassDesc.ofInternalName(named),
                Optional.ofNullable(cls.getDeclaringClass())
                        .map(outer -> ClassDesc.ofDescriptor(outer.descriptorString())),
                cls.isAnonymousClass() ? Optional.empty() : Optional.of(cls.getSimpleName()),
                cls.getModifiers() & WRITTEN));
    }
}
