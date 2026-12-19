package souther.architecture;

import org.junit.jupiter.api.Test;
import souther.architecture.WaysIn.Kind;
import souther.architecture.WaysIn.WayIn;
import souther.test.ShippedNowhere;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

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
 * rather than what a directory holds. What a way in is, is {@link WaysIn}'s to say, and
 * {@link WaysInAreReadAsTypesTest} holds that reading to the shapes a way in can take.
 *
 * <p>Read off the main output of every module, by class: the types each class is and the
 * references its constant pool holds, so a reference is a row here however it is spelled. What this
 * holds is which classes reach a way in. What a library they call does inside itself, a member
 * reached by reflection, and what bytes a class hands over when it runs are not read here; what
 * the classes do when they run is held by the tests of the commands and the editor.
 */
class CodeFromOutsideComesInOnlyWhereItIsNamedTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    private static final Supertypes SUPERTYPES = new Supertypes(COMPILED::find);

    private static final String MODULE_PATH = WaysIn.MODULE_PATH;

    private static final String MEMORY = "souther/compiler/generated/MemoryClassLoader";

    /**
     * Who takes one.
     *
     * <p>The class path a compile runs code from is named by whoever asked for the compile: the
     * command line's {@code --class-path}, the build's own class path, which the build already
     * runs, and the compile class path javac hands the annotation processor, which is the same
     * build's. {@code ModulePath}'s kinds are those paths, the path over classes a caller already
     * holds, and the empty one, and only {@code ModulePath} makes them. A backend is a jar from the
     * user's own {@code SOUTHER_HOME} or home directory, put there by the user or fetched by a
     * command they ran.
     *
     * <p>The loaders define what a compile produced in memory ({@code MemoryClassLoader}) and what
     * a {@code ModulePath} holds ({@code ModulePath}'s own, and {@code Output}'s, which counts the
     * path's loops); each names its supertype's constructor in its own. What
     * {@code MemoryClassLoader} and the held path define is class file images, and the rows here
     * hold which classes make one: the code generator's {@code Emissions} and
     * {@code BehaviorStandIns}. That what those two hand over is what the generator emitted is
     * their contract, kept by them and by the tests of the generator, not something this list can
     * say. {@code GitIndex} asks git which files this repository holds, for its own tests, in
     * the checkout they run from; that it starts a process is let through by
     * {@link #aProcessIsStartedOnlyWhereNoReleaseCarriesIt}, not by this list alone.
     */
    private static final Set<WayIn> TAKEN = Set.of(
            // The paths a compile reads, and who names them.
            new WayIn("souther/build/driver/CompilerBuildDriver",
                    MODULE_PATH + "#ofClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/cli/Main", MODULE_PATH + "#ofClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/cli/Runner", MODULE_PATH + "#ofClassPath", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/apt/SoutherProcessor",
                    MODULE_PATH + "#ofCompileClassPath", Kind.CLASS_LOADING),
            // ModulePath's kinds, made by ModulePath alone.
            new WayIn(MODULE_PATH + "$Empty", "is a " + MODULE_PATH, Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH + "$Held", "is a " + MODULE_PATH, Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH + "$ClassPath", "is a " + MODULE_PATH, Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH + "$Withholding", "is a " + MODULE_PATH, Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH + "$CompileClassPath", "is a " + MODULE_PATH,
                    Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH, MODULE_PATH + "$Empty#<init>", Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH, MODULE_PATH + "$Held#<init>", Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH, MODULE_PATH + "$ClassPath#<init>", Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH, MODULE_PATH + "$Withholding#<init>", Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH, MODULE_PATH + "$CompileClassPath#<init>", Kind.CLASS_LOADING),
            // The images the code generator makes of what it emitted.
            new WayIn("souther/compiler/codegen/Emissions",
                    "souther/compiler/jvm/ClassFileImage#of", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/jvm/BehaviorStandIns",
                    "souther/compiler/jvm/ClassFileImage#of", Kind.CLASS_LOADING),
            // The loaders, and where they are made.
            new WayIn(MEMORY, "is a java/lang/ClassLoader", Kind.CLASS_LOADING),
            new WayIn(MEMORY, "java/lang/ClassLoader#<init>", Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH + "$1", "is a java/lang/ClassLoader", Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH + "$1", "java/lang/ClassLoader#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/query/Output$1", "java/lang/ClassLoader#<init>",
                    Kind.CLASS_LOADING),
            new WayIn(MODULE_PATH, MODULE_PATH + "$1#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/query/Output$1", "is a java/lang/ClassLoader",
                    Kind.CLASS_LOADING),
            new WayIn("souther/compiler/query/Output", "souther/compiler/query/Output$1#<init>",
                    Kind.CLASS_LOADING),
            // A loader over images, which only the code generator makes, made wherever a
            // compile's classes are run.
            new WayIn("souther/compiler/query/Output", MEMORY + "#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/compiler/examples/ExampleStatements", MEMORY + "#<init>",
                    Kind.CLASS_LOADING),
            new WayIn("souther/compiler/examples/ExampleVerifier", MEMORY + "#<init>",
                    Kind.CLASS_LOADING),
            new WayIn("souther/compiler/examples/FixtureReader", MEMORY + "#<init>",
                    Kind.CLASS_LOADING),
            new WayIn("souther/compiler/examples/RowTrial", MEMORY + "#<init>",
                    Kind.CLASS_LOADING),
            new WayIn("souther/compiler/execute/jvm/JvmProgramExecution", MEMORY + "#<init>",
                    Kind.CLASS_LOADING),
            new WayIn("souther/bench/Generated", MEMORY + "#<init>", Kind.CLASS_LOADING),
            new WayIn("souther/cli/backend/BackendCommand",
                    "java/net/URLClassLoader#<init>", Kind.CLASS_LOADING),
            // Processes, for this repository's own tests.
            new WayIn("souther/test/GitIndex",
                    "java/lang/ProcessBuilder#<init>", Kind.PROCESS),
            new WayIn("souther/test/GitIndex",
                    "java/lang/ProcessBuilder#start", Kind.PROCESS));

    @Test
    void everyWayInIsWrittenDownHere() {
        assertEquals(shown(TAKEN), shown(WaysIn.in(COMPILED.all(), SUPERTYPES)),
                "what a command or the editor runs is what somebody named to run, never what the"
                        + " directory it reads holds; answer the question from the files instead");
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
            if (WaysIn.in(COMPILED.classesOf(module), SUPERTYPES).stream()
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

    /** The ways in as a reader compares them, one to a line, in one order. */
    private static List<String> shown(Set<WayIn> ways) {
        return ways.stream().map(WayIn::toString).sorted().toList();
    }
}
