package souther.architecture;

import org.junit.jupiter.api.Test;
import souther.test.RepositoryLayout;

import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
 * moment a row calls into it. So each way in — starting a process, putting class files from disk
 * on the path a compile runs code from, loading a jar — is here, with who takes it and why what
 * it runs is what somebody chose to run rather than what a directory holds.
 *
 * <p>Read off the main output of every module, so a reference is a row here however it is spelled.
 * What this holds is the references this repository's own classes make; what a library they call
 * does inside itself is not read here.
 */
class CodeFromOutsideComesInOnlyWhereItIsNamedTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    private static final String START = "java/lang/ProcessBuilder";

    /**
     * The ways in that are a call, by the class that answers: starting a process, loading a native
     * library, defining a class through a lookup, and making a class path out of what is on disk.
     */
    private static final Map<String, Set<String>> WAYS_IN = Map.of(
            START, Set.of("<init>", "start", "startPipeline"),
            "java/lang/Runtime", Set.of("exec", "load", "loadLibrary"),
            "java/lang/System", Set.of("load", "loadLibrary"),
            "java/lang/invoke/MethodHandles$Lookup",
                    Set.of("defineClass", "defineHiddenClass", "defineHiddenClassWithClassData"),
            "java/net/URLClassLoader", Set.of("<init>", "newInstance"),
            "souther/compiler/meta/ModulePath", Set.of("ofClassPath"),
            "souther/compiler/meta/ModulePath$ClassPath", Set.of("<init>"),
            "souther/compiler/meta/ModulePath$Withholding", Set.of("<init>"));

    /**
     * The other way in is a class loader of this repository's own: whatever bytes it is handed, it
     * runs, and the call that defines them is its own method, spelled against itself. So the class
     * is the row, whatever it calls.
     */
    private static final Set<String> LOADERS = Set.of(
            "java/lang/ClassLoader", "java/security/SecureClassLoader", "java/net/URLClassLoader");

    /**
     * Who takes one, and which.
     *
     * <p>The class path a compile runs code from is named by whoever asked for the compile: the
     * command line's {@code --class-path}, and the build's own class path, which the build already
     * runs. {@code ModulePath} makes the two kinds of path it reads. A backend is a jar from the
     * user's own {@code SOUTHER_HOME} or home directory, put there by the user or fetched by a
     * command they ran. The three loaders define what a compile produced in memory
     * ({@code MemoryClassLoader}) and what a {@code ModulePath} holds ({@code ModulePath}'s own, and
     * {@code Output}'s, which counts the path's loops), so what they run is the compile's own or
     * came in at one of the rows above. {@code GitIndex} asks git which files this repository
     * holds, for its own tests, in the checkout they run from — and is carried by no release, which
     * {@link #aProcessIsStartedOnlyWhereNoReleaseCarriesIt} holds.
     */
    private static final List<String> TAKEN = List.of(
            "souther/build/driver/CompilerBuildDriver -> souther/compiler/meta/ModulePath#ofClassPath",
            "souther/cli/Main -> souther/compiler/meta/ModulePath#ofClassPath",
            "souther/cli/Runner -> souther/compiler/meta/ModulePath#ofClassPath",
            "souther/cli/backend/BackendCommand -> java/net/URLClassLoader#<init>",
            "souther/compiler/generated/MemoryClassLoader extends java/lang/ClassLoader",
            "souther/compiler/meta/ModulePath -> souther/compiler/meta/ModulePath$ClassPath#<init>",
            "souther/compiler/meta/ModulePath -> souther/compiler/meta/ModulePath$Withholding#<init>",
            "souther/compiler/meta/ModulePath$1 extends java/lang/ClassLoader",
            "souther/compiler/query/Output$1 extends java/lang/ClassLoader",
            "souther/test/GitIndex -> java/lang/ProcessBuilder#<init>",
            "souther/test/GitIndex -> java/lang/ProcessBuilder#start");

    @Test
    void everyWayInIsWrittenDownHere() {
        assertEquals(TAKEN, waysIn(COMPILED.all()),
                "what a command or the editor runs is what somebody named to run, never what the"
                        + " directory it reads holds; answer the question from the files instead");
    }

    /**
     * A process is started only by a module no release carries ({@link
     * RepositoryLayout#carriedByNoRelease}), so whatever it starts is started for this repository's
     * own tests and never on a user's machine. The reason is read from the poms that decide it, not
     * written beside the row.
     */
    @Test
    void aProcessIsStartedOnlyWhereNoReleaseCarriesIt() {
        List<String> carriedByNone = RepositoryLayout.ofWorkingDirectory().carriedByNoRelease()
                .stream().map(module -> module.getFileName().toString()).toList();
        List<String> starting = new ArrayList<>();
        for (Path module : COMPILED.modules()) {
            if (waysIn(COMPILED.classesOf(module)).stream().anyMatch(row -> row.contains(START))) {
                starting.add(module.getFileName().toString());
            }
        }
        assertFalse(starting.isEmpty(), "the test support starts git, and the walk does not see it");
        assertTrue(carriedByNone.containsAll(starting),
                "a module a release carries starts a process: " + starting + " against "
                        + carriedByNone);
        assertFalse(carriedByNone.contains("souther-cli"), "the command line is in every release");
        assertFalse(carriedByNone.contains("souther-lsp"), "the language server is in every release");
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

    private static List<String> waysIn(List<ClassModel> classes) {
        Set<String> out = new TreeSet<>();
        for (ClassModel each : classes) {
            each.superclass().map(s -> s.asInternalName()).filter(LOADERS::contains).ifPresent(
                    loader -> out.add(each.thisClass().asInternalName() + " extends " + loader));
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof MemberRefEntry member) {
                    String owner = member.owner().asInternalName();
                    String name = member.name().stringValue();
                    if (WAYS_IN.getOrDefault(owner, Set.of()).contains(name)) {
                        out.add(each.thisClass().asInternalName() + " -> " + owner + "#" + name);
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }
}
