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
 * The compiler asks the process it runs in for the day or for a setting only in the places written
 * down here.
 *
 * <p>A compile is held to the day and the policy whoever asked for it said, through
 * {@code souther.compiler.CompileTerms}; a compile that read either off the process would answer
 * for the JVM holding it rather than for the run that asked, and two runs in one JVM handed
 * different environments would be checked alike. So the one place a compile's terms are read off
 * the process is {@code CompileTerms.ofThisProcess}, for a caller with nothing to say them from, and
 * a read anywhere else in the compiler fails here until it is written down with what it is for.
 *
 * <p>The day and a setting, and not every way of asking the process for something. Elapsed time is
 * how a deadline is kept and is not a term of the compile, so it is not asked about here.
 *
 * <p>Read off the compiled classes of the {@code souther-compiler} module, so a method reference
 * and a static import are rows as a call is.
 */
class TheCompilerAsksItsProcessForADayOrASettingOnlyWhereItSaysWhyTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    /** What asks the process for the day or for a setting, by the class that answers. */
    private static final Map<String, Set<String>> ASKING_THE_PROCESS = Map.of(
            "java/lang/System", Set.of("getenv", "getProperty", "getProperties"),
            "java/lang/Integer", Set.of("getInteger"),
            "java/lang/Long", Set.of("getLong"),
            "java/lang/Boolean", Set.of("getBoolean"),
            "java/time/LocalDate", Set.of("now"),
            "java/time/LocalDateTime", Set.of("now"),
            "java/time/ZonedDateTime", Set.of("now"),
            "java/time/ZoneId", Set.of("systemDefault"),
            "java/time/Clock", Set.of("systemDefaultZone"),
            "java/util/TimeZone", Set.of("getDefault"));

    /**
     * Who asks, and what. {@code CompileTerms} reads a compile's terms off the process for a caller
     * that has none of its own. {@code Environment} reads the process once for a run of the command
     * line, which then compiles on the terms it gives. The documentation commands ask for the class
     * path they look a Java dependency up on, and the JVM's execution asks how much stack a worker
     * is given; neither is a term of what the compile answers. The refusal of a file name the JVM
     * cannot hold as text asks which character set the JVM spells file names in, which is fixed when
     * the JVM starts and is what refused the name, to say so; that is the JVM's and not a run's, and
     * changes no answer.
     */
    private static final List<String> ASKS = List.of(
            "souther/compiler/CompileTerms -> java/lang/System#getProperty",
            "souther/compiler/CompileTerms -> java/time/LocalDate#now",
            "souther/compiler/CompileTerms -> java/time/ZoneId#systemDefault",
            "souther/compiler/command/Environment -> java/lang/System#getProperties",
            "souther/compiler/command/Environment -> java/lang/System#getenv",
            "souther/compiler/command/Environment -> java/time/LocalDate#now",
            "souther/compiler/command/Environment -> java/time/ZoneId#systemDefault",
            "souther/compiler/doc/JapiCommand -> java/lang/System#getProperty",
            "souther/compiler/doc/McpServer -> java/lang/System#getProperty",
            "souther/compiler/execute/jvm/JvmDeadlines -> java/lang/System#getProperty",
            "souther/compiler/io/UnspellableNameException -> java/lang/System#getProperty");

    /** What the compiler's classes ask, walked once for both tests below. */
    private static final List<String> ASKED = asking();

    @Test
    void everyPlaceTheCompilerAsksItsProcessForADayOrASettingIsWrittenDownHere() {
        assertEquals(ASKS, ASKED,
                "a compile takes its day and its policy from the CompileTerms it was made on;"
                        + " a caller with a run of its own says them from its Environment");
    }

    /** The control: the walk sees the place a compile's terms are read off the process, so the
     *  answer above is about the compiler's classes. */
    @Test
    void theWalkSeesWhereACompilesTermsAreRead() {
        assertTrue(ASKED.contains("souther/compiler/CompileTerms -> java/time/LocalDate#now"),
                "CompileTerms.ofThisProcess reads the day, so a walk not finding that is finding"
                        + " nothing");
    }

    private static List<String> asking() {
        Set<String> out = new TreeSet<>();
        for (ClassModel each : COMPILED.classesOf(COMPILED.module("souther-compiler"))) {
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
}
