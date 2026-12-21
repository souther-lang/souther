package souther.compiler;

import souther.compiler.jvm.DecoderKind;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Java source in a module's own package reaches nothing the domain keeps inside: no constructor of
 * a value, a lambda or a codec, no lambda's one instance, no helper, no check of what a behavior
 * ensures or of an invariant, no dependency a behavior holds. Each refusal stands beside a statement
 * javac takes that names the same class, so what is refused is the member and not the class.
 *
 * <p>What {@link EveryMemberAHostCanNameIsOneOfFiveKindsTest} reads off the class files, asked of the
 * compiler a host writes Java with. Kotlin is asked the same, and the entries named {@code :inside}
 * as well, by {@code NoKotlinSourceReachesWhatTheDomainKeepsInsideTest}.
 */
class NoHostSourceReachesWhatTheDomainKeepsInsideTest {

    /** A statement javac takes, and one beside it that reaches something the domain keeps. */
    private record Reach(String pkg, String held, String reached) {}

    /** {@code generated} as Java source in {@code pkg}, its package, names it. */
    private static String java(String pkg, GeneratedClass generated) {
        return Emitted.inJava(generated).substring(pkg.length() + 1);
    }

    private static List<Reach> reaches() {
        List<Reach> out = new ArrayList<>();
        out.add(new Reach("demo", "Object v = Range.__construct(1L, 2L, java.util.List.of());",
                "Object v = new Range(1L, 2L, java.util.List.of());"));
        out.add(new Reach("demo", "Object v = Empty.INSTANCE;", "Object v = new Empty();"));
        for (String lambda : Emitted.lambdas(EveryMemberAHostCanNameIsOneOfFiveKindsTest.CLASSES
                .keySet(), "demo")) {
            String simple = lambda.substring(lambda.lastIndexOf('.') + 1);
            out.add(new Reach("demo", "Class<?> k = " + simple + ".class;",
                    "Object v = new " + simple + "();"));
            out.add(new Reach("demo", "Class<?> k = " + simple + ".class;",
                    "Object v = " + simple + ".INSTANCE;"));
        }
        out.add(new Reach("demo", "Class<?> k = $Fns.class;", "Object v = $Fns.depth(null);"));
        String ensures = java("demo", new GeneratedClass.Ensures(
                new GeneratedClass.BehaviorInterface("demo", "twice")));
        out.add(new Reach("demo", "Class<?> k = " + ensures + ".class;",
                ensures + ".check(null, null);"));
        String impl = java("demo", new GeneratedClass.BehaviorImpl("demo", "use"));
        out.add(new Reach("demo", "Class<?> k = " + impl + ".class;",
                "Object v = ((" + impl + ") null).$dep0;"));
        GeneratedClass.Value circle = new GeneratedClass.Value(
                TypeSymbols.declared(new TypeKey("demo", "Circle")));
        String decoder = java("demo", new GeneratedClass.Decoder(circle, DecoderKind.VALUE));
        out.add(new Reach("demo", "Object v = " + decoder + ".INSTANCE;",
                "Object v = new " + decoder + "();"));
        String ctfe = java("shared", new GeneratedClass.Ctfe(new GeneratedClass.Value(
                TypeSymbols.declared(new TypeKey("shared", "Money")))));
        out.add(new Reach("shared", "Class<?> k = " + ctfe + ".class;",
                "boolean b = " + ctfe + ".check(java.math.BigDecimal.ONE);"));
        return out;
    }

    @Test
    void javacRefusesEveryReachAndTakesWhatStandsBesideIt() throws Exception {
        List<Reach> reaches = reaches();
        assertTrue(reaches.stream().anyMatch(r -> r.reached().contains("$Fn")),
                "the fixture emits no lambda");

        // Held statements first and the reaches after them, so index i is a held statement and
        // i + reaches.size() the reach beside it.
        List<String> statements = new ArrayList<>();
        List<String> packages = new ArrayList<>();
        for (Reach reach : reaches) {
            statements.add(reach.held());
            packages.add(reach.pkg());
        }
        for (Reach reach : reaches) {
            statements.add(reach.reached());
            packages.add(reach.pkg());
        }
        Set<Integer> refused = refused(statements, packages);

        List<String> refusedBeside = new ArrayList<>();
        List<String> taken = new ArrayList<>();
        for (int i = 0; i < reaches.size(); i++) {
            if (refused.contains(i)) {
                refusedBeside.add(reaches.get(i).held());
            }
            if (!refused.contains(i + reaches.size())) {
                taken.add(reaches.get(i).reached());
            }
        }
        assertEquals(List.of(), refusedBeside, "what stands beside a reach is refused too");
        assertEquals(List.of(), taken, "javac takes a reach into what the domain keeps inside");
    }

    /**
     * The indices of {@code statements} javac refuses, compiled in one run: each in a method of its
     * own on a line of its own, in a class of the package it is written in.
     */
    private static Set<Integer> refused(List<String> statements, List<String> packages)
            throws Exception {
        Map<String, List<String>> lines = new TreeMap<>();
        Map<String, Map<Long, Integer>> statementAt = new HashMap<>();
        for (int i = 0; i < statements.size(); i++) {
            String pkg = packages.get(i);
            List<String> of = lines.computeIfAbsent(pkg,
                    p -> new ArrayList<>(List.of("package " + p + ";", "final class Probe {")));
            of.add("static void r" + i + "() throws Exception { " + statements.get(i) + " }");
            statementAt.computeIfAbsent(pkg, _ -> new HashMap<>()).put((long) of.size(), i);
        }
        Map<String, String> sources = new HashMap<>();
        lines.forEach((pkg, of) -> sources.put(pkg + ".Probe", String.join("\n", of) + "\n}\n"));
        Set<Integer> out = new TreeSet<>();
        for (Diagnostic<? extends JavaFileObject> error : Subclasses.refusals(
                EveryMemberAHostCanNameIsOneOfFiveKindsTest.CLASSES, sources)) {
            String file = error.getSource().toUri().getPath();
            String pkg = file.substring(1, file.lastIndexOf('/')).replace('/', '.');
            Integer index = statementAt.get(pkg).get(error.getLineNumber());
            if (index == null) {
                throw new AssertionError("javac refused a line that holds no statement: "
                        + error.getMessage(Locale.ROOT));
            }
            out.add(index);
        }
        return out;
    }
}
