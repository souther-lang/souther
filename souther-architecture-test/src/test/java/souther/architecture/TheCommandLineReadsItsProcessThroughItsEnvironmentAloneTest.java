package souther.architecture;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.LoadableConstantEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.MethodHandleEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The command line reads the process it runs in through
 * {@code souther.compiler.command.Environment} and nothing else: its variables, its properties, its
 * streams, the directory a path is read from, the day, and the proxy a request is sent through.
 * And what it compiles is compiled on the terms that environment gives.
 *
 * <p>A run is a function of its arguments and the environment it is handed, which is what lets a
 * test run the command line in its own JVM with the environment it names. A class of the command
 * line that asks the process for one of these instead reads the JVM running the test, and answers
 * the same in every environment a test names. A path is one of them because a relative path made
 * into a file without a directory is read from the JVM's directory; the proxy is one because the
 * JVM's selector reads the JVM's properties.
 *
 * <p>Read off the compiled classes of the {@code souther-cli} module and of the package the
 * compiler declares what a command is handed in, so a reference is a row here however it is
 * spelled: a method reference or a static import names the same member.
 */
class TheCommandLineReadsItsProcessThroughItsEnvironmentAloneTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    /** What asks the process, by the class that answers. */
    private static final Map<String, Set<String>> ASKING_THE_PROCESS = Map.of(
            "java/lang/System", Set.of("getenv", "getProperty", "getProperties", "in", "out", "err",
                    "console"),
            "java/nio/file/Path", Set.of("of"),
            "java/nio/file/Paths", Set.of("get"),
            "java/io/File", Set.of("<init>"),
            "java/net/ProxySelector", Set.of("getDefault"),
            "java/time/LocalDate", Set.of("now"),
            "java/time/ZoneId", Set.of("systemDefault"));

    /**
     * Who asks, and what. {@code Environment} is where the process is read, once, into what a run
     * is handed. {@code ProxyProperties} asks the JVM's selector for the system's own proxies,
     * which are not a property and which the JVM alone reads.
     */
    private static final List<String> ASKS = List.of(
            "souther/cli/backend/ProxyProperties -> java/net/ProxySelector#getDefault",
            "souther/compiler/command/Environment -> java/lang/System#console",
            "souther/compiler/command/Environment -> java/lang/System#err",
            "souther/compiler/command/Environment -> java/lang/System#getProperties",
            "souther/compiler/command/Environment -> java/lang/System#getenv",
            "souther/compiler/command/Environment -> java/lang/System#in",
            "souther/compiler/command/Environment -> java/lang/System#out",
            "souther/compiler/command/Environment -> java/nio/file/Path#of",
            "souther/compiler/command/Environment -> java/time/LocalDate#now",
            "souther/compiler/command/Environment -> java/time/ZoneId#systemDefault");

    /** The package of the compiler that declares what a command of the command line is handed. */
    private static final String HANDED_TO_A_COMMAND = "souther/compiler/command/";

    /** What a compile's terms are written as, in a descriptor. */
    private static final String TERMS = "Lsouther/compiler/CompileTerms;";

    /**
     * The ways into a compile, by the class that offers them. One handed no {@code CompileTerms}
     * takes the process's, and so does asking for those terms outright.
     */
    private static final Map<String, Set<String>> INTO_A_COMPILE = Map.of(
            "souther/compiler/Compiler", Set.of("compile", "compiled", "compiledModules",
                    "analyzed", "analyzedModules"),
            "souther/compiler/program/CheckedProgram", Set.of("of"),
            "souther/compiler/query/Compilation", Set.of("ofSource", "ofSources", "ofDocuments",
                    "ofCoreSource"),
            "souther/compiler/CompileTerms", Set.of("ofThisProcess"));

    /**
     * Where the command line compiles on the process's terms, by the method that does. Each is an
     * entry for a caller that holds no run and has no environment to say the terms from; a command
     * is handed one, and compiles on {@code Environment.compileTerms}.
     */
    private static final List<String> ON_THE_PROCESSS_TERMS = List.of(
            "souther/cli/Main#compileToDir(Ljava/util/List;Ljava/nio/file/Path;Ljava/util/List;"
                    + "Ljava/util/List;Lsouther/compiler/query/Adequacy$Asked;)Ljava/util/List;"
                    + " -> souther/compiler/CompileTerms#ofThisProcess",
            "souther/cli/Runner#compile(Ljava/nio/file/Path;)Lsouther/cli/Runner$Program;"
                    + " -> souther/compiler/CompileTerms#ofThisProcess",
            "souther/cli/Runner#run(Ljava/nio/file/Path;Ljava/lang/String;Ljava/lang/String;"
                    + "Ljava/util/List;Lsouther/compiler/meta/ModulePath;)Ljava/lang/String;"
                    + " -> souther/compiler/CompileTerms#ofThisProcess");

    /** What the command line asks, and the calls it makes into a compile, each walked once for the
     *  tests below. */
    private static final List<String> ASKED = asking();
    private static final List<Call> INTO = intoACompile();

    @Test
    void everyPlaceTheCommandLineAsksItsProcessIsWrittenDownHere() {
        assertEquals(ASKS, ASKED,
                "read it from the Environment the run is handed: a path through Environment.path,"
                        + " a variable or a property through the Environment, a stream through its"
                        + " in, out and err");
    }

    /**
     * A command compiles on the terms of its run.
     *
     * <p>Asked apart from the reads above, because a way into a compile that takes no terms reads
     * the day and the settings of the JVM without the command line naming {@code System} at all.
     */
    @Test
    void everyPlaceTheCommandLineCompilesOnTheProcesssTermsIsWrittenDownHere() {
        assertEquals(ON_THE_PROCESSS_TERMS, compilingOnTheProcesssTerms(),
                "hand the compile Environment.compileTerms(), the terms of the run");
    }

    /** The control: the walk sees the calls into a compile, so the answer above is about them. */
    @Test
    void theWalkSeesTheCommandLineCompile() {
        assertTrue(intoACompileRows().stream().anyMatch(row -> row.startsWith("souther/cli/Main#")
                        && row.endsWith(" -> souther/compiler/Compiler#compiled")),
                "the compile command compiles, so a walk not finding that is finding nothing");
    }

    /** The control: the walk sees the command line's own classes, so the answer above is about
     *  them. */
    @Test
    void theWalkSeesTheCommandLine() {
        assertTrue(ASKED.stream().anyMatch(row -> row.startsWith(HANDED_TO_A_COMMAND)),
                "the Environment reads the process, so a walk not finding that is finding nothing");
        assertTrue(theCommandLine().stream().anyMatch(each -> each.thisClass().asInternalName()
                        .equals("souther/cli/Main")),
                "the walk reads the module the command line is written in");
    }

    private static List<ClassModel> theCommandLine() {
        List<ClassModel> out = new ArrayList<>(COMPILED.classesOf(COMPILED.module("souther-cli")));
        for (ClassModel each : COMPILED.classesOf(COMPILED.module("souther-compiler"))) {
            if (each.thisClass().asInternalName().startsWith(HANDED_TO_A_COMMAND)) {
                out.add(each);
            }
        }
        return out;
    }

    private static List<String> asking() {
        Set<String> out = new TreeSet<>();
        for (ClassModel each : theCommandLine()) {
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof MemberRefEntry member) {
                    String owner = member.owner().asInternalName();
                    String name = member.name().stringValue();
                    if (ASKING_THE_PROCESS.getOrDefault(owner, Set.of()).contains(name)) {
                        out.add(each.thisClass().asInternalName() + " -> " + owner + "#" + name);
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }

    /** The calls into a compile that take the process's terms, as the calling method and what it
     *  calls. */
    private static List<String> compilingOnTheProcesssTerms() {
        Set<String> out = new TreeSet<>();
        for (Call call : INTO) {
            if (call.onTheProcesssTerms()) {
                out.add(call.row());
            }
        }
        return new ArrayList<>(out);
    }

    /** Every call into a compile, as the calling method and what it calls. */
    private static List<String> intoACompileRows() {
        return INTO.stream().map(Call::row).sorted().toList();
    }

    private static List<Call> intoACompile() {
        List<Call> out = new ArrayList<>();
        for (ClassModel each : theCommandLine()) {
            for (MethodModel method : each.methods()) {
                String caller = each.thisClass().asInternalName() + "#"
                        + method.methodName().stringValue() + method.methodType().stringValue();
                method.code().ifPresent(code -> code.forEach(element -> {
                    for (MemberRefEntry called : calledBy(element)) {
                        String owner = called.owner().asInternalName();
                        String name = called.name().stringValue();
                        if (INTO_A_COMPILE.getOrDefault(owner, Set.of()).contains(name)) {
                            String type = called.type().stringValue();
                            String handed = type.substring(0, type.indexOf(')') + 1);
                            out.add(new Call(caller + " -> " + owner + "#" + name,
                                    name.equals("ofThisProcess") || !handed.contains(TERMS)));
                        }
                    }
                }));
            }
        }
        return out;
    }

    /** A call into a compile, and whether it takes the process's terms. */
    private record Call(String row, boolean onTheProcesssTerms) {}

    /** What {@code element} calls: the method an invocation names, or one a method reference
     *  hands to its bootstrap. */
    private static List<MemberRefEntry> calledBy(CodeElement element) {
        List<MemberRefEntry> out = new ArrayList<>();
        if (element instanceof InvokeInstruction invoke) {
            out.add(invoke.method());
        } else if (element instanceof InvokeDynamicInstruction dynamic) {
            for (LoadableConstantEntry argument : dynamic.invokedynamic().bootstrap().arguments()) {
                if (argument instanceof MethodHandleEntry handle) {
                    out.add(handle.reference());
                }
            }
        }
        return out;
    }
}
