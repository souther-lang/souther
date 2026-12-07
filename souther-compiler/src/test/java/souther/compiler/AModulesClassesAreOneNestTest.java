package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.SoutherJvmAbi;

import org.junit.jupiter.api.Test;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.attribute.NestHostAttribute;
import java.lang.classfile.attribute.NestMembersAttribute;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A module's classes are one JVM nest, hosted by the class its behaviors are members of, so that a
 * class of the module builds a data through a constructor nothing outside the module can call.
 */
class AModulesClassesAreOneNestTest {

    private static final String DATA_ONLY = """
            module demo

            data Point = { x: Int, label: String }
            """;

    private static final String BUILDING = """
            module demo

            data Point = { x: Int }

            behavior one : (x: Int) -> Point constructs Point
            let one (x) = Point { x = x }

            behavior many : (xs: List<Int>) -> List<Point> constructs Point
            let many (xs) = List.map((x) -> Point { x = x }, xs)
            """;

    @Test
    void everyClassOfAModuleWithNoBehaviorIsHostedByOneClassThatListsThemAll() {
        assertOneNest("demo", Compiler.compile(DATA_ONLY));
    }

    @Test
    void everyClassOfAModuleBuildingItsDataIsInItsNest() {
        assertOneNest("demo", Compiler.compile(BUILDING));
    }

    /** A behavior's body and a function value inside it build a data through its private
     *  constructor, which the JVM lets them do as nestmates. */
    @Test
    void theModulesOwnClassesBuildThroughThePrivateConstructor() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(BUILDING), getClass().getClassLoader());

        Object one = Codecs.apply(Emitted.behavior(loader, "demo", "one").getConstructor().newInstance(), 4L);
        assertEquals(4L, field(one, "x"));

        Object many = Codecs.apply(Emitted.behavior(loader, "demo", "many").getConstructor().newInstance(),
                List.of(1L, 2L));
        assertEquals(2, ((List<?>) many).size());
        assertEquals(2L, field(((List<?>) many).get(1), "x"));
    }

    private static final String READER_SRC = """
            package demo;
            public final class Reader {
                public static long x(Object value) {
                    return value instanceof Point(long x) ? x : -1;
                }
            }
            """;

    /** Java reads a data whose canonical constructor is private as it reads any record: by its
     *  accessors, and by a record pattern, which javac compiles against the components. */
    @Test
    void javaReadsADataByARecordPattern() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(BUILDING));
        classes.put("demo.Reader", Subclasses.compile(classes, "demo.Reader", READER_SRC));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());

        Object point = Codecs.apply(Emitted.behavior(loader, "demo", "one").getConstructor().newInstance(), 9L);
        Method x = loader.loadClass("demo.Reader").getMethod("x", Object.class);
        assertEquals(9L, x.invoke(null, point));
    }

    private static void assertOneNest(String module, Map<String, ClassFileImage> classes) {
        String host = SoutherJvmAbi.nameOf(new GeneratedClass.Behaviors(module)).binaryName();
        assertTrue(classes.containsKey(host), "the module emits " + host + ": " + classes.keySet());

        TreeSet<String> listed = new TreeSet<>();
        ClassModel hosting = ClassFile.of().parse(classes.get(host).bytes());
        hosting.findAttribute(Attributes.nestMembers())
                .map(NestMembersAttribute::nestMembers).orElse(List.of())
                .forEach(member -> listed.add(member.asInternalName().replace('/', '.')));

        TreeSet<String> hosted = new TreeSet<>();
        for (Map.Entry<String, ClassFileImage> each : classes.entrySet()) {
            if (each.getKey().equals(host)) {
                continue;
            }
            Optional<NestHostAttribute> said = ClassFile.of().parse(each.getValue().bytes())
                    .findAttribute(Attributes.nestHost());
            assertEquals(Optional.of(host), said.map(a -> a.nestHost().asInternalName().replace('/', '.')),
                    each.getKey() + " says which class hosts it");
            hosted.add(each.getKey());
        }
        assertEquals(hosted, listed, "the host lists exactly the module's other classes");
    }

    private static Object field(Object value, String name) throws Exception {
        return value.getClass().getMethod(name).invoke(value);
    }
}
