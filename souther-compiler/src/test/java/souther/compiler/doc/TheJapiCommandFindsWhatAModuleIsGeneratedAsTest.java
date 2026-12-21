package souther.compiler.doc;

import souther.compiler.Compiler;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.JvmClassName;
import souther.compiler.jvm.SoutherJvmAbi;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A Java author asking what a compiled module holds is led to every class Java names in it. The
 * classes generated for a behavior are named with a {@code $}, as a member class javac compiled is
 * and as the classes nobody outside the module names are, so which of them a package publishes and
 * which are members of which is read from each class file and not from how it is named.
 */
class TheJapiCommandFindsWhatAModuleIsGeneratedAsTest {

    @TempDir
    static Path classes;

    @BeforeAll
    static void compiled() throws Exception {
        Map<String, ClassFileImage> emitted = Compiler.compile("""
                module demo exposing ( Id, Admit, Refused, find, admit )

                data Id = String
                data Admit = { n: Int }
                data Refused

                behavior find : (id: Id) -> Admit

                behavior admit : (n: Int) -> Admit | Refused | String
                    constructs Admit
                let admit (n) =
                    if n > 1 then Admit { n = n } else if n > 0 then "one" else Refused
                """);
        for (Map.Entry<String, ClassFileImage> each : emitted.entrySet()) {
            Path at = classes.resolve(JvmClassName.classFile(each.getKey()));
            Files.createDirectories(at.getParent());
            Files.write(at, each.getValue().bytes());
        }
    }

    private record Answer(int code, String out, String err) {}

    private static String nameOf(GeneratedClass generated) {
        return SoutherJvmAbi.nameOf(generated).binaryName();
    }

    private static Answer asked(String name) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.run(new String[] {name, "-cp", classes.toString()},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Answer(code, out.toString(StandardCharsets.UTF_8),
                err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void thePackageListsTheClassesOfItThatJavaNamesAndNoMemberOfOne() {
        Answer answer = asked("demo");

        assertEquals(0, answer.code(), answer.err());
        List<String> listed = answer.out().lines().toList();
        assertTrue(listed.containsAll(List.of("demo.Admit", "demo.Refused", "demo.Id",
                "demo.$Behavior", "demo.$Case$Primitive$String")), answer.out());
        assertTrue(listed.contains(nameOf(new GeneratedClass.BehaviorImpl("demo", "admit"))),
                "an implementation is a class of the package:\n" + answer.out());
        assertTrue(listed.stream().noneMatch(Set.of(
                        nameOf(new GeneratedClass.BehaviorInterface("demo", "admit")),
                        nameOf(new GeneratedClass.BehaviorResult("demo", "admit")),
                        nameOf(new GeneratedClass.BehaviorInterface("demo", "find")))::contains),
                "a member is listed by the class it is a member of:\n" + answer.out());
        assertTrue(listed.stream().noneMatch(
                        nameOf(new GeneratedClass.ModuleDeclarations("demo"))::equals),
                "what is not public is not published:\n" + answer.out());    }

    @Test
    void theClassBehaviorsAreMembersOfListsEachUnderTheNameItIsAskedForBy() {
        Answer answer = asked("demo.$Behavior");

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("public static interface Admit;  // demo.$Behavior$Admit"),
                answer.out());
        assertTrue(answer.out().contains("public static abstract class Find;  // demo.$Behavior$Find"),
                answer.out());
    }

    @Test
    void aBehaviorsClassIsAnsweredUnderThatNameAndListsTheUnionItAnswers() {
        Answer answer = asked("demo.$Behavior$Admit");

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("public interface demo.$Behavior$Admit"), answer.out());
        assertTrue(answer.out().contains(
                "public static interface Result;  // demo.$Behavior$Admit$Result"), answer.out());
    }
}
