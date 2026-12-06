package souther.compiler.apt;

import souther.compiler.Emitted;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two builds, as two projects would run them: one compiles a module and keeps its classes, the other
 * depends on those classes and imports the module. The second has no {@code .sou} of the first and
 * is told nothing beyond its ordinary compile classpath — which is what depending on a jar already
 * puts there.
 */
class CrossProjectProcessorTest {

    @Test
    void anAppImportsAModuleAnotherProjectCompiled(@TempDir Path dir) throws IOException {
        Path libClasses = build(dir, "lib", """
                module shared.money exposing ( Amount )
                data Amount = Int
                    invariant value >= 0
                """, List.of());

        Path appClasses = build(dir, "app", """
                module app.order exposing ( Order, place )
                import shared.money ( Amount )
                data Order = { total: Amount }
                behavior place : (a: Amount) -> Order constructs Order
                let place (a) = Order { total = a }
                """, List.of(libClasses));

        assertTrue(Files.exists(appClasses.resolve("app/order/Order.class")));
        assertTrue(Files.exists(appClasses.resolve(Emitted.declarations("app.order").replace('.', '/') + ".class")),
                "the module's declarations go through the Filer with everything else");
        assertFalse(Files.exists(appClasses.resolve("shared/money/Amount.class")),
                "the dependency's classes belong to its own build");
    }

    /**
     * A lone source with no header may import off the classpath like any other: what it leaves out
     * is a name another module could import, not the ability to import. It is named after its file.
     */
    @Test
    void aLoneHeaderLessSourceImportsAModuleAnotherProjectCompiled(@TempDir Path dir)
            throws IOException {
        Path libClasses = build(dir, "lib", """
                module shared.money exposing ( Amount )
                data Amount = Int
                    invariant value >= 0
                """, List.of());

        Path appClasses = build(dir, "app", "orders.sou", """
                import shared.money ( Amount )
                data Order = { total: Amount }
                """, List.of(libClasses));

        assertTrue(Files.exists(appClasses.resolve("orders/Order.class")),
                "named after its file, whatever it imports");
    }

    /** With nothing on the classpath the import is what is wrong, and says so where it is written. */
    @Test
    void withoutTheDependencyTheImportIsUnknown(@TempDir Path dir) {
        IOException failure = null;
        try {
            build(dir, "app", """
                    module app.order
                    import shared.money ( Amount )
                    data Order = { total: Amount }
                    """, List.of());
        } catch (IOException e) {
            failure = e;
        }
        assertTrue(failure != null && failure.getMessage().contains("shared.money"),
                String.valueOf(failure));
    }

    /**
     * A module, a type, a unit and a field called what Java keeps as words of its own are classes
     * the processor writes, under names the Java of the same run writes: each such word with
     * {@code $} after it, by the rule of the place it stands in. {@code record} is a word Java
     * keeps a type off and lets a field be called.
     */
    @Test
    void javaOfTheSameRunNamesWhatIsCalledAWordJavaKeeps(@TempDir Path dir) throws IOException {
        Path classes = build(dir, "app", "module.sou", """
                module shop.new exposing ( int, record, native, default )
                data int = Int
                data record = { class: int, record: Int }
                data native
                behavior default : (given: record) -> record | native
                    constructs record
                """, List.of(), """
                import shop.new$.$Behavior;
                import shop.new$.int$;
                import shop.new$.native$;
                import shop.new$.record$;

                public class Dummy extends $Behavior.Default {
                    @Override
                    public Result apply(record$ given) {
                        int$ held = given.class$();
                        return held.value() > given.record() ? native$() : record$(held, 0L);
                    }
                }
                """);

        assertTrue(Files.exists(classes.resolve("shop/new$/record$.class")));
        assertTrue(Files.exists(classes.resolve("Dummy.class")));

        Path reader = build(dir, "reader", """
                module till exposing ( Drawer, open )
                import shop.new ( record, int )
                data Drawer = { held: record }
                    invariant held.class.value >= 0
                behavior open : (given: record) -> Drawer constructs Drawer
                let open (given) = Drawer { held = given }
                """, List.of(classes));
        assertTrue(Files.exists(reader.resolve("till/Drawer.class")),
                "a module read off the class path is found under the same names");
    }

    /**
     * A class javac does not make for a processor is found before any class is written. Here it is
     * a module called what the Java of the same run calls a class of its own; the middle dot a
     * Souther name may hold and a Java name may not is refused the same way.
     */
    @Test
    void aClassJavacDoesNotMakeLeavesNoClassOfTheCompileWritten(@TempDir Path dir)
            throws IOException {
        for (String module : List.of("""
                module shop
                data Dummy = Int
                data Order = Int
                """, """
                module shop
                data Line = Int
                data 注文・明細 = Int
                """)) {
            Path root = dir.resolve(String.valueOf(module.hashCode()));
            IOException failure = null;
            try {
                build(root, "app", "module.sou", module, List.of(),
                        "package shop; public class Dummy {}\n");
            } catch (IOException e) {
                failure = e;
            }

            assertTrue(failure != null && failure.getMessage().contains("none of the"),
                    String.valueOf(failure));
            try (Stream<Path> written = Files.walk(root.resolve("app/classes"))) {
                assertEquals(List.of(), written.filter(Files::isRegularFile).toList(),
                        "no class of the compile is left behind");
            }
        }
    }

    /** Runs one project's build: javac over a throwaway Java file with the processor pointed at the
     * {@code .sou}, {@code classPath} on the compile classpath. Returns where the classes landed. */
    private static Path build(Path dir, String project, String source, List<Path> classPath)
            throws IOException {
        return build(dir, project, "module.sou", source, classPath);
    }

    /** As above, with the {@code .sou} written under {@code fileName}. */
    private static Path build(Path dir, String project, String fileName, String source,
                              List<Path> classPath) throws IOException {
        return build(dir, project, fileName, source, classPath, "public class Dummy {}\n");
    }

    /** As above, with {@code java} as the Java source the same run compiles. */
    private static Path build(Path dir, String project, String fileName, String source,
                              List<Path> classPath, String java) throws IOException {
        Path root = Files.createDirectories(dir.resolve(project));
        Files.writeString(root.resolve(fileName), source);
        Files.writeString(root.resolve("Dummy.java"), java);
        Path classes = Files.createDirectories(root.resolve("classes"));

        StringBuilder cp = new StringBuilder(System.getProperty("java.class.path"));
        for (Path entry : classPath) {
            cp.append(File.pathSeparator).append(entry);
        }
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> collected = new DiagnosticCollector<>();
        boolean ok;
        try (StandardJavaFileManager files =
                     javac.getStandardFileManager(collected, null, StandardCharsets.UTF_8)) {
            ok = javac.getTask(null, files, collected, List.of(
                    "-processor", SoutherProcessor.class.getName(),
                    "-Asouther.source=" + root.resolve(fileName),
                    "-Asouther.lang=en",
                    "-d", classes.toString(),
                    "-classpath", cp.toString()),
                    null, files.getJavaFileObjects(root.resolve("Dummy.java"))).call();
        }
        if (!ok) {
            List<String> reported = new ArrayList<>();
            for (Diagnostic<? extends JavaFileObject> d : collected.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR) {
                    reported.add(d.getMessage(Locale.ENGLISH));
                }
            }
            throw new IOException(project + " did not build: " + String.join("\n", reported));
        }
        return classes;
    }
}
