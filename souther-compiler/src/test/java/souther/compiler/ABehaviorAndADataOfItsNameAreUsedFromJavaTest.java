package souther.compiler;

import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import javax.tools.ToolProvider;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A module declaring a behavior {@code admit} and a data {@code Admit} is two classes to Java, each
 * under the name the model gave it: the data is {@code demo.Admit}, the behavior
 * {@code demo.$Behavior.Admit}, and the union the behavior answers with {@code Admit.Result} of
 * that. A Java class of another package names all three in one file, binds the behavior, calls it
 * and switches over every case of what it answers (spec §jvm-behavior, §jvm-anonymous-union).
 */
class ABehaviorAndADataOfItsNameAreUsedFromJavaTest {

    private static final String MODULE = """
            module demo

            data Admit = { n: Int }
            data Refused

            behavior admit : (n: Int) -> Admit | Refused | String
                constructs Admit
            let admit (n) =
                if n > 1 then Admit { n = n } else if n > 0 then "one" else Refused
            """;

    private static final String CALLER = """
            package caller;

            import demo.Admit;
            import demo.Refused;
            import demo.$Behavior;
            import demo.$Case$Primitive$String;

            public final class Caller {
                public static String ask(long n) {
                    $Behavior.Admit admit = $Behavior.Admit.of();
                    $Behavior.Admit.Result answer = admit.apply(n);
                    return switch (answer) {
                        case Admit admitted -> "admitted " + Admit.encoder().encode(admitted);
                        case Refused refused -> "refused";
                        case $Case$Primitive$String text -> "said " + text.value();
                    };
                }
            }
            """;

    @Test
    void javaNamesTheDataTheBehaviorAndItsAnswerInOneFile() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(MODULE));
        classes.put("caller.Caller", compiled(classes, "caller.Caller", CALLER));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Class<?> caller = loader.loadClass("caller.Caller");

        assertEquals("admitted {n=5}", caller.getMethod("ask", long.class).invoke(null, 5L));
        assertEquals("said one", caller.getMethod("ask", long.class).invoke(null, 1L));
        assertEquals("refused", caller.getMethod("ask", long.class).invoke(null, 0L));
    }

    /**
     * A behavior called {@code result} answers a union that is the member {@code Result} of the
     * class {@code Result}. Java source may not declare a member under the name of the class
     * around it, and a class file may hold one; Java names it as it is written here, beside a data
     * of the same name.
     */
    @Test
    void theUnionOfABehaviorCalledResultIsNamedFromJava() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile("""
                module demo

                data Result = { n: Int }
                data Refused

                behavior result : (n: Int) -> Result | Refused
                    constructs Result
                let result (n) = if n > 0 then Result { n = n } else Refused
                """));
        classes.put("caller.Caller", compiled(classes, "caller.Caller", """
                package caller;

                import demo.Refused;
                import demo.Result;
                import demo.$Behavior;

                public final class Caller {
                    public static String ask(long n) {
                        $Behavior.Result.Result answer = $Behavior.Result.of().apply(n);
                        return switch (answer) {
                            case Result made -> "made " + Result.encoder().encode(made);
                            case Refused refused -> "refused";
                        };
                    }
                }
                """));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Class<?> caller = loader.loadClass("caller.Caller");

        assertEquals("made {n=5}", caller.getMethod("ask", long.class).invoke(null, 5L));
        assertEquals("refused", caller.getMethod("ask", long.class).invoke(null, 0L));
        assertEquals("demo.$Behavior.Result.Result",
                loader.loadClass(Emitted.result("demo", "result")).getCanonicalName());
    }

    /** What reflection says of the behavior's class is what Java source writes. */
    @Test
    void theBehaviorIsAMemberOfTheModulesBehaviorsUnderItsOwnName() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE),
                getClass().getClassLoader());
        Class<?> behavior = Emitted.behaviorInterface(loader, "demo", "admit");

        assertEquals("Admit", behavior.getSimpleName());
        assertEquals("demo.$Behavior.Admit", behavior.getCanonicalName());
        assertEquals("demo.$Behavior", behavior.getDeclaringClass().getName());
        Class<?> result = loader.loadClass(Emitted.result("demo", "admit"));
        assertEquals("demo.$Behavior.Admit.Result", result.getCanonicalName());
        assertEquals(behavior, result.getDeclaringClass());
        assertEquals("demo.Admit", loader.loadClass(Emitted.value("demo", "Admit")).getCanonicalName());
    }

    /** {@code source}, the class {@code className}, compiled against {@code generated}. */
    private static ClassFileImage compiled(Map<String, ClassFileImage> generated, String className,
                                           String source) throws Exception {
        Path classesDir = Files.createTempDirectory("souther-gen");
        for (Map.Entry<String, ClassFileImage> e : generated.entrySet()) {
            Path p = classesDir.resolve(e.getKey().replace('.', '/') + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue().bytes());
        }
        Path srcFile = classesDir.resolve(className.replace('.', '/') + ".java");
        Files.createDirectories(srcFile.getParent());
        Files.writeString(srcFile, source);
        Path outDir = Files.createTempDirectory("souther-caller");
        String cp = classesDir + File.pathSeparator + System.getProperty("java.class.path");
        int rc = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-encoding", "UTF-8", "-classpath", cp, "-d", outDir.toString(), srcFile.toString());
        assertEquals(0, rc, "javac takes the caller as it is written");
        return ClassFileImage.of(
                Files.readAllBytes(outDir.resolve(className.replace('.', '/') + ".class")));
    }
}
