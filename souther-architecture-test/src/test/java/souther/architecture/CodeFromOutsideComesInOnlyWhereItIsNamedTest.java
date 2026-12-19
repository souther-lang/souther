package souther.architecture;

import org.junit.jupiter.api.Test;
import souther.test.ShippedNowhere;

import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.InvokeDynamicEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.constant.ClassDesc;
import java.lang.classfile.constantpool.PoolEntry;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every place this repository's classes let code from outside the compiler run is written down
 * here.
 *
 * <p>A command and the language server read the directory they are pointed at as data. Code is
 * what a started program runs, and what a class loaded from disk runs: git runs the filters and
 * monitors a repository's own configuration names, and a class file left in a workspace runs the
 * moment a row calls into it. So each way in — starting a process, loading classes, loading a
 * native library — is here, with who takes it and why what it runs is what somebody chose to run
 * rather than what a directory holds.
 *
 * <p>Read off the main output of every module, so a reference is a row here however it is spelled.
 * What this holds is the references this repository's own classes make; what a library they call
 * does inside itself is not read here, and what the classes do when they run is held by the tests
 * of the commands and the editor.
 */
class CodeFromOutsideComesInOnlyWhereItIsNamedTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    /** What a way in lets run. */
    enum Kind {
        /** A program started beside this one. */
        PROCESS,
        /** Classes defined in this JVM from bytes, or a class path that hands bytes to one. */
        CLASS_LOADING,
        /** A native library loaded into this JVM. */
        NATIVE_LOADING
    }

    /** {@code from} takes a way in of {@code kind}, by {@code through}. */
    record WayIn(String from, String through, Kind kind) {
        @Override
        public String toString() {
            return from + " -> " + through + " (" + kind + ")";
        }
    }

    /** A call that is a way in: a member of {@code owner} named one of {@code names}. */
    private record Call(String owner, Set<String> names, Kind kind) {}

    private static final List<Call> CALLS = List.of(
            new Call("java/lang/ProcessBuilder", Set.of("<init>", "start", "startPipeline"),
                    Kind.PROCESS),
            new Call("java/lang/Runtime", Set.of("exec"), Kind.PROCESS),
            new Call("java/lang/Runtime", Set.of("load", "loadLibrary"), Kind.NATIVE_LOADING),
            new Call("java/lang/System", Set.of("load", "loadLibrary"), Kind.NATIVE_LOADING),
            new Call("java/lang/invoke/MethodHandles$Lookup",
                    Set.of("defineClass", "defineHiddenClass", "defineHiddenClassWithClassData"),
                    Kind.CLASS_LOADING),
            new Call("java/lang/foreign/SymbolLookup", Set.of("libraryLookup"),
                    Kind.NATIVE_LOADING),
            new Call("java/net/URLClassLoader", Set.of("<init>", "newInstance"),
                    Kind.CLASS_LOADING),
            new Call("java/lang/ModuleLayer", Set.of("defineModules",
                    "defineModulesWithOneLoader", "defineModulesWithManyLoaders"),
                    Kind.CLASS_LOADING),
            new Call("souther/compiler/meta/ModulePath",
                    Set.of("ofClassPath", "ofCompileClassPath", "of"), Kind.CLASS_LOADING),
            new Call("souther/compiler/meta/ModulePath$CompileClassPath", Set.of("<init>"),
                    Kind.CLASS_LOADING),
            new Call("souther/compiler/meta/ModulePath$ClassPath", Set.of("<init>"),
                    Kind.CLASS_LOADING),
            new Call("souther/compiler/meta/ModulePath$Withholding", Set.of("<init>"),
                    Kind.CLASS_LOADING),
            new Call("souther/compiler/meta/ModulePath$Held", Set.of("<init>"),
                    Kind.CLASS_LOADING));

    /** What a module path is, by its binary name. */
    private static final String MODULE_PATH = "souther/compiler/meta/ModulePath";

    /**
     * The kinds of module path there are. A path's bytes are what compile-time code runs, so the
     * rows of {@link #CALLS} that make a path say where code comes in only if these are all the
     * paths there are.
     */
    private static final Set<String> PATHS = Set.of(
            MODULE_PATH + "$Empty", MODULE_PATH + "$Held", MODULE_PATH + "$ClassPath",
            MODULE_PATH + "$Withholding", MODULE_PATH + "$CompileClassPath");

    /**
     * A class loader of this repository's own is a way in by being one: whatever bytes it is
     * handed it runs, and the call that defines them is its own method, spelled against itself.
     */
    private static final Set<String> LOADERS = Set.of(
            "java/lang/ClassLoader", "java/security/SecureClassLoader", "java/net/URLClassLoader");

    /**
     * Who takes one.
     *
     * <p>The class path a compile runs code from is named by whoever asked for the compile: the
     * command line's {@code --class-path}, the build's own class path, which the build already
     * runs, and the compile class path javac hands the annotation processor, which is the same
     * build's. {@code ModulePath} makes the kinds of path it reads, and the one over classes a caller
     * already holds. A backend is a jar from the
     * user's own {@code SOUTHER_HOME} or home directory, put there by the user or fetched by a
     * command they ran. The three loaders define what a compile produced in memory
     * ({@code MemoryClassLoader}) and what a {@code ModulePath} holds ({@code ModulePath}'s own, and
     * {@code Output}'s, which counts the path's loops), so what they run is the compile's own or
     * came in at one of the rows above. {@code GitIndex} asks git which files this repository
     * holds, for its own tests, in the checkout they run from; that it starts a process is let
     * through by {@link #aProcessIsStartedOnlyWhereNoReleaseCarriesIt}, not by this list alone.
     */
    private static final Set<WayIn> TAKEN = Set.of(
            new WayIn("souther/build/driver/CompilerBuildDriver",
                    "souther/compiler/meta/ModulePath#ofClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/cli/Main",
                    "souther/compiler/meta/ModulePath#ofClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/cli/Runner",
                    "souther/compiler/meta/ModulePath#ofClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/cli/backend/BackendCommand",
                    "java/net/URLClassLoader#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/generated/MemoryClassLoader",
                    "extends java/lang/ClassLoader", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/meta/ModulePath",
                    "souther/compiler/meta/ModulePath$ClassPath#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/meta/ModulePath",
                    "souther/compiler/meta/ModulePath$Withholding#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/meta/ModulePath",
                    "souther/compiler/meta/ModulePath$Held#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/meta/ModulePath",
                    "souther/compiler/meta/ModulePath$CompileClassPath#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/apt/SoutherProcessor",
                    "souther/compiler/meta/ModulePath#ofCompileClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/meta/ModulePath$1",
                    "extends java/lang/ClassLoader", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/query/Output$1",
                    "extends java/lang/ClassLoader", Kind.CLASS_LOADING),
            new WayIn("souther/test/GitIndex",
                    "java/lang/ProcessBuilder#<init>", Kind.PROCESS),
            new WayIn("souther/test/GitIndex",
                    "java/lang/ProcessBuilder#start", Kind.PROCESS));

    @Test
    void everyWayInIsWrittenDownHere() {
        assertEquals(shown(TAKEN), shown(waysIn(COMPILED.all())),
                "what a command or the editor runs is what somebody named to run, never what the"
                        + " directory it reads holds; answer the question from the files instead");
    }

    /**
     * Every module path is one of the kinds {@code ModulePath} declares.
     *
     * <p>Compile-time code runs the bytes a path hands over, so a path is a way in, and the rows
     * above name the callers that make one. A class or a lambda elsewhere that is a path would hand
     * over bytes from wherever it reads them, through a loader already listed, and no row would
     * change. So the paths are held here as a set: the declared kinds, and nothing else that is one.
     */
    @Test
    void everyModulePathIsOneOfTheKindsDeclaredBesideIt() {
        ClassDesc path = ClassDesc.ofInternalName(MODULE_PATH);
        Set<String> paths = new TreeSet<>();
        for (ClassModel each : COMPILED.all()) {
            String name = each.thisClass().asInternalName();
            if (each.interfaces().stream().anyMatch(i -> i.asInternalName().equals(MODULE_PATH))) {
                paths.add(name);
            }
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof InvokeDynamicEntry made
                        && made.typeSymbol().returnType().equals(path)) {
                    paths.add(name + " (a lambda)");
                }
            }
        }
        assertEquals(new TreeSet<>(PATHS), paths,
                "a module path that is not one of ModulePath's own kinds hands compile-time code"
                        + " bytes no row here names; make it one of them, or add a kind there");
    }

    /**
     * A process is started only by a module no release carries, so whatever it starts is started
     * for this repository's own tests and never on a user's machine. Which modules those are is
     * {@link ShippedNowhere}'s list, which every jar a release ships with other modules inside it
     * is held to where it is built, so what this lets through is what the artifacts are held to.
     */
    @Test
    void aProcessIsStartedOnlyWhereNoReleaseCarriesIt() {
        List<String> starting = new ArrayList<>();
        for (Path module : COMPILED.modules()) {
            if (waysIn(COMPILED.classesOf(module)).stream()
                    .anyMatch(way -> way.kind() == Kind.PROCESS)) {
                starting.add(module.getFileName().toString());
            }
        }
        assertFalse(starting.isEmpty(), "the test support starts git, and the walk does not see it");
        assertTrue(ShippedNowhere.MODULES.containsAll(starting),
                "a module a release carries starts a process: " + starting);
    }

    /** The control: the walk reads the command line and the language server. */
    @Test
    void theWalkReadsTheCommandLineAndTheLanguageServer() {
        List<String> read = COMPILED.all().stream()
                .map(each -> each.thisClass().asInternalName()).toList();
        assertTrue(read.contains("souther/cli/init/InitCommand"), "the walk does not read init");
        assertTrue(read.contains("souther/lsp/analysis/Workspace"),
                "the walk does not read the language server");
    }

    private static Set<WayIn> waysIn(List<ClassModel> classes) {
        Set<WayIn> out = new TreeSet<>(Comparator.comparing(WayIn::toString));
        for (ClassModel each : classes) {
            String from = each.thisClass().asInternalName();
            each.superclass().map(s -> s.asInternalName()).filter(LOADERS::contains).ifPresent(
                    loader -> out.add(new WayIn(from, "extends " + loader, Kind.CLASS_LOADING)));
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof MemberRefEntry member) {
                    String owner = member.owner().asInternalName();
                    String name = member.name().stringValue();
                    for (Call call : CALLS) {
                        if (call.owner().equals(owner) && call.names().contains(name)) {
                            out.add(new WayIn(from, owner + "#" + name, call.kind()));
                        }
                    }
                }
            }
        }
        return out;
    }

    /** The ways in as a reader compares them, one to a line, in one order. */
    private static List<String> shown(Set<WayIn> ways) {
        return ways.stream().map(WayIn::toString).sorted().toList();
    }
}
