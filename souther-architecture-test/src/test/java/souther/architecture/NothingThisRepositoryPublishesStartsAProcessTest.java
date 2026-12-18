package souther.architecture;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nothing this repository publishes starts a process.
 *
 * <p>A command reads the directory it is pointed at as data. A program started there reads it as
 * configuration: git runs the filters and monitors a repository's {@code .git/config} names, a
 * build tool runs what its build file says. Which of those a directory can make a started program
 * run is the program's to decide and grows with its versions, so a command that starts one has
 * handed the directory a way to run code, whatever flags it starts it with.
 *
 * <p>Where something here does have to start a process, it is written down below with what it
 * starts and why the directory it starts in cannot name what runs, and the list is reviewed with
 * the change that adds to it.
 *
 * <p>Read off the main output of every module, so a reference is a row here however it is spelled.
 * That takes in the test support no release carries, whose one start is written down below.
 */
class NothingThisRepositoryPublishesStartsAProcessTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    /** What starts a process, by the class that answers. */
    private static final Map<String, Set<String>> STARTING_A_PROCESS = Map.of(
            "java/lang/ProcessBuilder", Set.of("<init>", "start", "startPipeline"),
            "java/lang/Runtime", Set.of("exec"));

    /**
     * Who starts one, and with what. {@code GitIndex} asks git which files this repository holds,
     * for the tests of this repository: it starts git in the checkout the tests run from, which is
     * the developer's own and not a directory a command was pointed at, and its module is not
     * published.
     */
    private static final List<String> STARTS = List.of(
            "souther/test/GitIndex -> java/lang/ProcessBuilder#<init>",
            "souther/test/GitIndex -> java/lang/ProcessBuilder#start");

    @Test
    void everyPlaceAProcessIsStartedIsWrittenDownHere() {
        assertEquals(STARTS, starting(COMPILED.all()),
                "a program started in a directory a command was pointed at runs what that"
                        + " directory configures; answer the question from the files instead");
    }

    /**
     * The controls: the walk reads the command line, and what it looks for is what a start
     * compiles to. The command line's tests start git to lay a repository out, and a walk over
     * them that found nothing would be finding nothing anywhere.
     */
    @Test
    void theWalkSeesTheCommandLineAndWhatAStartCompilesTo() {
        assertTrue(COMPILED.all().stream().anyMatch(each -> each.thisClass().asInternalName()
                        .equals("souther/cli/init/InitCommand")),
                "the walk does not read the module init is written in");
        assertTrue(starting(COMPILED.testClassesOf(COMPILED.module("souther-cli"))).stream()
                        .anyMatch(row -> row.endsWith("java/lang/ProcessBuilder#start")),
                "the command line's tests start git, and the walk does not see it");
    }

    private static List<String> starting(List<ClassModel> classes) {
        Set<String> out = new TreeSet<>();
        for (ClassModel each : classes) {
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof MemberRefEntry member) {
                    String owner = member.owner().asInternalName();
                    String name = member.name().stringValue();
                    if (STARTING_A_PROCESS.getOrDefault(owner, Set.of()).contains(name)) {
                        out.add(each.thisClass().asInternalName() + " -> " + owner + "#" + name);
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }
}
