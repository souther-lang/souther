package souther.architecture;

import org.junit.jupiter.api.Test;
import souther.architecture.WaysIn.Kind;
import souther.architecture.WaysIn.WayIn;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.meta.ModulePath;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.DynamicCallSiteDesc;
import java.lang.constant.MethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandles;
import java.lang.module.Configuration;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.SecureClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link WaysIn} reads a way in as a relation between types, whatever shape the class takes, and
 * every rule it reads by is met by something here.
 *
 * <p>The classes below are each one shape a way in can take — a type spelled directly, reached
 * through an interface or a superclass, made by a lambda or a constructor, called through a
 * subtype — and one that takes none. What {@link CodeFromOutsideComesInOnlyWhereItIsNamedTest}
 * finds in the shipped classes is only as complete as this reading, and a reading that lost a shape
 * or a rule would find nothing new there and pass, so each is asked of it here. A rule nothing
 * that ships meets yet is held here and nowhere else, which is why a rule added without a class
 * here that meets it is red.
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

    static final class MakesAPathByItsConstructor {
        static ModulePath made() {
            return new DirectPath();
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

    /** A reference to each member a rule names. Compiled to be read, and never run. */
    static final class EveryReference {
        // The native loading a rule names is restricted, and naming it is what this is for.
        @SuppressWarnings("restricted")
        static List<Object> made() throws Throwable {
            byte[] none = new byte[0];
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Runtime runtime = Runtime.getRuntime();
            System.load("");
            System.loadLibrary("");
            runtime.load("");
            runtime.loadLibrary("");
            Configuration configuration = Configuration.empty();
            ModuleLayer boot = ModuleLayer.boot();
            List<Object> made = new ArrayList<>();
            made.add(new ProcessBuilder().start());
            made.add(ProcessBuilder.startPipeline(List.of()));
            made.add(runtime.exec(new String[0]));
            made.add(SymbolLookup.libraryLookup("", Arena.global()));
            made.add(lookup.defineClass(none));
            made.add(lookup.defineHiddenClass(none, true));
            made.add(lookup.defineHiddenClassWithClassData(none, "", true));
            made.add(URLClassLoader.newInstance(new URL[0]));
            made.add(boot.defineModules(configuration, _ -> null));
            made.add(boot.defineModulesWithOneLoader(configuration, null));
            made.add(boot.defineModulesWithManyLoaders(configuration, null));
            made.add(ModulePath.ofClassPath(List.of()));
            made.add(ModulePath.ofCompileClassPath(null));
            made.add(ModulePath.of(Map.of()));
            made.add(ClassFileImage.of(none));
            return made;
        }
    }

    @Test
    void everyShapeOfAWayInIsReadAsOne() {
        List<ClassModel> classes = List.of(
                own("DirectPath"), own("NarrowerPath"), own("ThroughAnInterface"),
                own("ThroughASuperclass"), own("MakesAPath"), own("MakesANarrowerPath"),
                own("MakesAPathByItsConstructor"), own("ALoader"), own("ALoaderOfALoader"),
                own("ALoaderOfASecureLoader"), own("MakesALoader"), own("AUrlLoader"),
                own("CallsThroughASubtype"), own("NothingOfThese"));

        Set<WayIn> read = WaysIn.in(classes, new Supertypes(HERE::find));

        assertEquals(List.of(
                        way("ALoader", LOADER + "#<init>"),
                        way("ALoader", "is a " + LOADER),
                        way("ALoaderOfALoader", "is a " + LOADER),
                        way("ALoaderOfALoader", OWN + "ALoader#<init>"),
                        way("ALoaderOfASecureLoader", "is a " + LOADER),
                        way("ALoaderOfASecureLoader", "java/security/SecureClassLoader#<init>"),
                        way("AUrlLoader", "is a " + LOADER),
                        way("AUrlLoader", "java/net/URLClassLoader#<init>"),
                        way("CallsThroughASubtype", "java/net/URLClassLoader#newInstance"),
                        way("DirectPath", "is a " + PATH),
                        way("MakesALoader", OWN + "ALoaderOfALoader#<init>"),
                        way("MakesANarrowerPath", "an invokedynamic call site producing a " + PATH),
                        way("MakesAPath", "an invokedynamic call site producing a " + PATH),
                        way("MakesAPathByItsConstructor", OWN + "DirectPath#<init>"),
                        way("NarrowerPath", "is a " + PATH),
                        way("ThroughASuperclass", OWN + "DirectPath#<init>"),
                        way("ThroughASuperclass", "is a " + PATH),
                        way("ThroughAnInterface", "is a " + PATH)).stream().sorted().toList(),
                read.stream().map(WayIn::toString).sorted().toList());
    }

    /**
     * Every rule is met by a class here. No lambda can be a loader, so the call site producing one
     * is a class built for it.
     */
    @Test
    void everyRuleIsMetBySomethingHere() {
        ClassModel producesALoader = producingALoader();
        Function<String, Optional<ClassModel>> withIt = name -> name.equals("fixture/ProducesALoader")
                ? Optional.of(producesALoader) : HERE.find(name);
        List<ClassModel> classes = new ArrayList<>(HERE.all().stream()
                .filter(each -> each.thisClass().asInternalName().startsWith(OWN)).toList());
        classes.add(producesALoader);

        assertEquals(WaysIn.rules(), WaysIn.rulesMet(classes, new Supertypes(withIt)));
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

    /** A class with one method whose {@code invokedynamic} produces a class loader. */
    private static ClassModel producingALoader() {
        ClassDesc loader = ClassDesc.of("java.lang.ClassLoader");
        DirectMethodHandleDesc bootstrap = MethodHandleDesc.ofMethod(
                DirectMethodHandleDesc.Kind.STATIC, ClassDesc.of("fixture.Bootstraps"), "bootstrap",
                MethodTypeDesc.of(ConstantDescs.CD_CallSite, ConstantDescs.CD_MethodHandles_Lookup,
                        ConstantDescs.CD_String, ConstantDescs.CD_MethodType));
        ClassFile files = ClassFile.of();
        return files.parse(files.build(ClassDesc.of("fixture.ProducesALoader"),
                builder -> builder.withMethodBody("made", MethodTypeDesc.of(loader),
                        ClassFile.ACC_STATIC, code -> code
                                .invokedynamic(DynamicCallSiteDesc.of(bootstrap, "made",
                                        MethodTypeDesc.of(loader)))
                                .areturn())));
    }

    private static ClassModel own(String simple) {
        return HERE.find(OWN + simple).orElseThrow(() -> new AssertionError("not compiled: " + simple));
    }

    private static String way(String simple, String through) {
        return new WayIn(OWN + simple, through, Kind.CLASS_LOADING).toString();
    }
}
