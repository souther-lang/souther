package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.DecoderKind;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.test.Nightly;

import org.jetbrains.kotlin.cli.common.ExitCode;
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Kotlin source in a module's own package reaches nothing the domain keeps inside, as
 * {@link NoHostSourceReachesWhatTheDomainKeepsInsideTest} asks of Java — and not the entries named
 * {@code :inside} either, which Kotlin could try to write between backticks where Java cannot write
 * them at all. Every statement that reaches is refused, each on a line of its own; every statement
 * that stands beside one, naming the same class, compiles.
 *
 * <p>Deferred to the nightly run: the Kotlin compiler takes a second or more to start, and the Java
 * test and the class-file table ({@link EveryMemberAHostCanNameIsOneOfFiveKindsTest}) ask the same
 * members of every change. What this adds is Kotlin's reading of synthetic members and of names
 * holding a {@code :}, which no change to this compiler moves, so it is as well found by the
 * morning.
 */
@Nightly
class NoKotlinSourceReachesWhatTheDomainKeepsInsideTest {

    /** A statement Kotlin takes, and one beside it that reaches something the domain keeps. */
    private record Reach(String pkg, String held, String reached) {}

    /** {@code generated} as Kotlin source in {@code pkg} names it: each segment between
     *  backticks, since a generated name may hold a {@code $}. */
    private static String kotlin(String pkg, GeneratedClass generated) {
        return Arrays.stream(Emitted.inJava(generated).substring(pkg.length() + 1).split("\\."))
                .map(each -> "`" + each + "`")
                .collect(Collectors.joining("."));
    }

    private static List<Reach> reaches() {
        List<Reach> out = new ArrayList<>();
        String range = "val v = Range.__construct(1L, 2L, listOf())";
        out.add(new Reach("demo", range, "val v = Range(1L, 2L, listOf())"));
        out.add(new Reach("demo", range, "val v = Range.`new:inside`(1L, 2L, listOf())"));
        out.add(new Reach("demo", range, "val v = Range.`__construct:inside`(1L, 2L, listOf())"));
        out.add(new Reach("demo", "val v = Empty.INSTANCE", "val v = Empty()"));
        for (String lambda : Emitted.lambdas(EveryMemberAHostCanNameIsOneOfFiveKindsTest.CLASSES
                .keySet(), "demo")) {
            String simple = "`" + lambda.substring(lambda.lastIndexOf('.') + 1) + "`";
            String held = "val k = " + simple + "::class.java";
            out.add(new Reach("demo", held, "val v = " + simple + "()"));
            out.add(new Reach("demo", held, "val v = " + simple + ".INSTANCE"));
            out.add(new Reach("demo", held, "val v = " + simple + ".`new:inside`()"));
        }
        out.add(new Reach("demo", "val k = `$Fns`::class.java", "val v = `$Fns`.depth(null)"));
        out.add(new Reach("demo", "val k = `$Fns`::class.java",
                "val v = `$Fns`.`depth:inside`(null)"));
        String ensures = kotlin("demo", new GeneratedClass.Ensures(
                new GeneratedClass.BehaviorInterface("demo", "twice")));
        out.add(new Reach("demo", "val k = " + ensures + "::class.java",
                ensures + ".check(null, null)"));
        out.add(new Reach("demo", "val k = " + ensures + "::class.java",
                ensures + ".`check:inside`(null, null)"));
        String impl = kotlin("demo", new GeneratedClass.BehaviorImpl("demo", "use"));
        out.add(new Reach("demo", "val k = " + impl + "::class.java",
                "val v = (null as " + impl + "?)?.`$dep0`"));
        out.add(new Reach("demo", "val k = " + impl + "::class.java",
                "val v = (null as " + impl + "?)?.`apply:inside`(null)"));
        GeneratedClass.Value circle = new GeneratedClass.Value(
                TypeSymbols.declared(new TypeKey("demo", "Circle")));
        String decoder = kotlin("demo", new GeneratedClass.Decoder(circle, DecoderKind.VALUE));
        out.add(new Reach("demo", "val v = " + decoder + ".INSTANCE", "val v = " + decoder + "()"));
        String ctfe = kotlin("shared", new GeneratedClass.Ctfe(new GeneratedClass.Value(
                TypeSymbols.declared(new TypeKey("shared", "Money")))));
        out.add(new Reach("shared", "val k = " + ctfe + "::class.java",
                "val b = " + ctfe + ".check(java.math.BigDecimal.ONE)"));
        out.add(new Reach("shared", "val k = " + ctfe + "::class.java",
                "val b = " + ctfe + ".`check:inside`(java.math.BigDecimal.ONE)"));
        return out;
    }

    @Test
    void kotlinRefusesEveryReachAndTakesWhatStandsBesideIt() throws Exception {
        List<Reach> reaches = reaches();

        Set<Integer> heldRefused = refusedLines(reaches.stream().map(Reach::held).toList(), reaches);
        assertEquals(Set.of(), heldRefused, "what stands beside a reach is refused too");

        Set<Integer> refused = refusedLines(reaches.stream().map(Reach::reached).toList(), reaches);
        List<String> taken = new ArrayList<>();
        for (int i = 0; i < reaches.size(); i++) {
            if (!refused.contains(i)) {
                taken.add(reaches.get(i).reached());
            }
        }
        assertEquals(List.of(), taken, "Kotlin takes a reach into what the domain keeps inside");
    }

    private static final Pattern ERROR = Pattern.compile("([^\\s:]+)\\.kt:(\\d+):\\d+: error:");

    /**
     * The indices of {@code statements} Kotlin refuses, compiled in one run: each in a function of
     * its own on a line of its own, in a file of the package its reach is written in.
     */
    private static Set<Integer> refusedLines(List<String> statements, List<Reach> reaches)
            throws Exception {
        Path root = Files.createTempDirectory("souther-kotlin");
        Path classes = root.resolve("classes");
        for (Map.Entry<String, ClassFileImage> each
                : EveryMemberAHostCanNameIsOneOfFiveKindsTest.CLASSES.entrySet()) {
            Path file = classes.resolve(each.getKey().replace('.', '/') + ".class");
            Files.createDirectories(file.getParent());
            Files.write(file, each.getValue().bytes());
        }
        // One line per statement, so a line number names the statement; line 1 is the package.
        Map<String, List<String>> byPackage = Map.of("demo", new ArrayList<>(List.of("package demo")),
                "shared", new ArrayList<>(List.of("package shared")));
        Map<String, Map<Integer, Integer>> lineOf = Map.of("demo", new HashMap<>(),
                "shared", new HashMap<>());
        for (int i = 0; i < statements.size(); i++) {
            List<String> lines = byPackage.get(reaches.get(i).pkg());
            lines.add("fun r" + i + "() { " + statements.get(i) + " }");
            lineOf.get(reaches.get(i).pkg()).put(lines.size(), i);
        }
        List<String> args = new ArrayList<>();
        for (Map.Entry<String, List<String>> each : byPackage.entrySet()) {
            Path source = root.resolve(each.getKey() + ".kt");
            Files.write(source, each.getValue());
            args.add(source.toString());
        }
        args.addAll(List.of("-no-stdlib", "-no-reflect", "-d", root.resolve("out").toString(),
                "-classpath", classes + File.pathSeparator + System.getProperty("java.class.path")));
        ByteArrayOutputStream said = new ByteArrayOutputStream();
        ExitCode exit = new K2JVMCompiler().exec(new PrintStream(said, true, StandardCharsets.UTF_8),
                args.toArray(new String[0]));
        String output = said.toString(StandardCharsets.UTF_8);
        Set<Integer> out = new TreeSet<>();
        Matcher m = ERROR.matcher(output);
        while (m.find()) {
            String file = m.group(1);
            String pkg = file.substring(file.lastIndexOf(File.separatorChar) + 1);
            Integer index = lineOf.get(pkg).get(Integer.parseInt(m.group(2)));
            if (index == null) {
                throw new AssertionError("Kotlin refused a line that holds no statement:\n" + output);
            }
            out.add(index);
        }
        if (exit != ExitCode.OK && out.isEmpty()) {
            throw new AssertionError("Kotlin failed without refusing a statement:\n" + output);
        }
        return out;
    }
}
