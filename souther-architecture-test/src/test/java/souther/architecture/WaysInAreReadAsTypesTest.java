package souther.architecture;

import org.junit.jupiter.api.Test;
import souther.architecture.WaysIn.Kind;
import souther.architecture.WaysIn.WayIn;
import souther.compiler.meta.ModulePath;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.constant.ClassDesc;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.SecureClassLoader;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link WaysIn} reads a way in as a relation between types, whatever shape the class takes.
 *
 * <p>The classes below are each one shape a way in can take — a type spelled directly, reached
 * through an interface or a superclass, made by a lambda, called through a subtype — and one that
 * takes none. What {@link CodeFromOutsideComesInOnlyWhereItIsNamedTest} finds in the shipped classes
 * is only as complete as this reading, and a reading that lost a shape would find nothing new there
 * and pass, so each shape is asked of it here.
 */
class WaysInAreReadAsTypesTest {

    private static final CompiledOutputs HERE = CompiledOutputs.ofEverythingCompiledHere();

    private static final String PATH = WaysIn.MODULE_PATH;
    private static final String LOADER = "java/lang/ClassLoader";
    private static final String OWN = "souther/architecture/WaysInAreReadAsTypesTest$";

    static class DirectPath implements ModulePath {
        @Override
        public byte[] bytes(String binaryName) {
            return null;
        }
    }

    interface NarrowerPath extends ModulePath {
    }

    abstract static class ThroughAnInterface implements NarrowerPath {
    }

    static class ThroughASuperclass extends DirectPath {
    }

    static final class MakesAPath {
        static ModulePath made() {
            return _ -> null;
        }
    }

    static final class MakesANarrowerPath {
        static NarrowerPath made() {
            return _ -> null;
        }
    }

    static class ALoader extends ClassLoader {
    }

    static final class ALoaderOfALoader extends ALoader {
    }

    static final class ALoaderOfASecureLoader extends SecureClassLoader {
    }

    static final class MakesALoader {
        static ClassLoader made() {
            return new ALoaderOfALoader();
        }
    }

    static class AUrlLoader extends URLClassLoader {
        AUrlLoader() {
            super(new URL[0]);
        }
    }

    static final class CallsThroughASubtype {
        static ClassLoader made() {
            return AUrlLoader.newInstance(new URL[0]);
        }
    }

    static final class NothingOfThese {
        static Function<String, byte[]> made() {
            return _ -> null;
        }
    }

    @Test
    void everyShapeOfAWayInIsReadAsOne() {
        List<ClassModel> classes = List.of(
                own("DirectPath"), own("NarrowerPath"), own("ThroughAnInterface"),
                own("ThroughASuperclass"), own("MakesAPath"), own("MakesANarrowerPath"),
                own("ALoader"), own("ALoaderOfALoader"), own("ALoaderOfASecureLoader"),
                own("MakesALoader"), own("AUrlLoader"), own("CallsThroughASubtype"),
                own("NothingOfThese"));

        Set<WayIn> read = WaysIn.in(classes, new Supertypes(HERE::find));

        assertEquals(List.of(
                        way("ALoader", "is a " + LOADER),
                        way("ALoaderOfALoader", "is a " + LOADER),
                        way("ALoaderOfASecureLoader", "is a " + LOADER),
                        way("AUrlLoader", "is a " + LOADER),
                        way("AUrlLoader", "java/net/URLClassLoader#<init>"),
                        way("CallsThroughASubtype", "java/net/URLClassLoader#newInstance"),
                        way("DirectPath", "is a " + PATH),
                        way("MakesALoader", OWN + "ALoaderOfALoader#<init>"),
                        way("MakesANarrowerPath", "an invokedynamic call site producing a " + PATH),
                        way("MakesAPath", "an invokedynamic call site producing a " + PATH),
                        way("NarrowerPath", "is a " + PATH),
                        way("ThroughASuperclass", "is a " + PATH),
                        way("ThroughAnInterface", "is a " + PATH)),
                read.stream().map(WayIn::toString).sorted().toList());
    }

    /** A class whose supertype is nowhere to be read is not taken to be of no type: it is said. */
    @Test
    void aSupertypeThatCannotBeReadIsSaidRatherThanTakenAsNone() {
        ClassFile files = ClassFile.of();
        ClassModel orphan = files.parse(files.build(ClassDesc.of("fixture.Orphan"),
                builder -> builder.withSuperclass(ClassDesc.of("nowhere.Missing"))));
        Function<String, Optional<ClassModel>> only = name -> name.equals("fixture/Orphan")
                ? Optional.of(orphan) : HERE.find(name);

        IllegalStateException said = assertThrows(IllegalStateException.class,
                () -> WaysIn.in(List.of(orphan), new Supertypes(only)));
        assertTrue(said.getMessage().contains("nowhere/Missing"), said.getMessage());
    }

    private static ClassModel own(String simple) {
        return HERE.find(OWN + simple).orElseThrow(() -> new AssertionError("not compiled: " + simple));
    }

    private static String way(String simple, String through) {
        return new WayIn(OWN + simple, through, Kind.CLASS_LOADING).toString();
    }
}
