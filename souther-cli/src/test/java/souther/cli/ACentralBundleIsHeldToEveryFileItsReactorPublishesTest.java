package souther.cli;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.test.RepositoryLayout;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code bin/RequireCentralBundle.java}, the check every release bundle passes before it is kept,
 * accepts a bundle only where it holds every file its reactor publishes and nothing it does not.
 *
 * <p>Asked of a reactor of its own: a parent packaged as a pom, two modules packaged as jars, one
 * of which attaches the jar of its tests, and a module that sets {@code souther.publish.skip}. So
 * what is held is the rule and not this repository's modules as they are today.
 */
class ACentralBundleIsHeldToEveryFileItsReactorPublishesTest {

    private static final String VERSION = "1.2.3";

    /** The modules of the reactor below, as bin/reactor.py reads them for the check. */
    private static final List<String> MODULES = List.of("a", "b", "kept-back");

    @TempDir
    static Path work;

    private static URLClassLoader loader;
    private static Method check;
    private static Method wrongOf;
    private static Path reactor;

    /**
     * The check compiled once and called in this JVM, its {@code check} and not its {@code main}:
     * what a bundle is refused for is the answer, and {@code main} only prints it and exits.
     */
    @BeforeAll
    static void theCheckAndAReactor() throws Exception {
        Path source = RepositoryLayout.ofWorkingDirectory().root().resolve("bin/RequireCentralBundle.java");
        Path compiled = Files.createDirectories(work.resolve("classes"));
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-d", compiled.toString(), source.toString()), "the check compiles");
        loader = new URLClassLoader(new URL[] {compiled.toUri().toURL()});
        check = loader.loadClass("RequireCentralBundle").getDeclaredMethod("check", Path.class,
                Path.class, List.class);
        check.setAccessible(true);
        wrongOf = loader.loadClass("RequireCentralBundle$Checked").getDeclaredMethod("wrong");
        wrongOf.setAccessible(true);

        reactor = Files.createDirectories(work.resolve("reactor"));
        Files.writeString(reactor.resolve("pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                    <artifactId>parent</artifactId>
                    <version>%s</version>
                    <packaging>pom</packaging>
                    <modules>
                        <module>a</module>
                        <module>b</module>
                        <module>kept-back</module>
                    </modules>
                </project>
                """.formatted(VERSION));
        module("a", "");
        module("b", "");
        module("kept-back", "<properties><souther.publish.skip>true</souther.publish.skip></properties>");
    }

    @AfterAll
    static void closeTheCheck() throws IOException {
        loader.close();
    }

    @Test
    void aBundleOfEveryFileIsAccepted() throws Exception {
        Said said = check(complete());

        assertEquals(0, said.code(), said.text());
    }

    @Test
    void aBundleShortOfAnyFileARuleRequiresIsRefusedNamingIt() throws Exception {
        for (String gone : List.of("parent-1.2.3.pom", "a-1.2.3.pom", "a-1.2.3.jar",
                "a-1.2.3-sources.jar", "a-1.2.3-javadoc.jar")) {
            List<String> files = complete();
            files.removeIf(file -> file.endsWith("/" + gone));

            Said said = check(files);

            assertEquals(1, said.code(), gone + ": " + said.text());
            assertTrue(said.text().contains("lacks " + gone), said.text());
        }
    }

    @Test
    void aBundleShortOfAModuleIsRefused() throws Exception {
        List<String> files = complete();
        files.removeIf(file -> file.contains("/b/"));

        Said said = check(files);

        assertEquals(1, said.code(), said.text());
        assertTrue(said.text().contains("b lacks b-1.2.3.jar"), said.text());
    }

    @Test
    void whatTheReactorDoesNotPublishIsRefused() throws Exception {
        for (String extra : List.of(
                "org/souther-lang/kept-back/1.2.3/kept-back-1.2.3.jar",
                "org/souther-lang/a/1.2.2/a-1.2.2.jar",
                "org/souther-lang/a/1.2.3/a-1.2.3.jar.asc",
                "org/souther-lang/a/1.2.3/notes.txt",
                "org/souther-lang/a/1.2.3/a-1.2.3-other.jar.sha1",
                "org/elsewhere/x/1.2.3/x-1.2.3.jar")) {
            List<String> files = complete();
            files.add(extra);

            Said said = check(files);

            assertEquals(1, said.code(), extra + ": " + said.text());
        }
    }

    /** Every file the reactor publishes, the jar of a's tests, and a checksum of each. */
    private static List<String> complete() {
        List<String> files = new ArrayList<>();
        Consumer<String> with = file -> {
            files.add(file);
            files.add(file + ".sha1");
        };
        with.accept("org/souther-lang/parent/1.2.3/parent-1.2.3.pom");
        for (String module : List.of("a", "b")) {
            String base = "org/souther-lang/" + module + "/1.2.3/" + module + "-1.2.3";
            for (String suffix : List.of(".pom", ".jar", "-sources.jar", "-javadoc.jar")) {
                with.accept(base + suffix);
            }
        }
        with.accept("org/souther-lang/a/1.2.3/a-1.2.3-tests.jar");
        return files;
    }

    /**
     * A published pom that needs an unpublished module outside the tests is refused, its scope
     * read as Maven reads it: written on the dependency, or else managed by the parent, or else
     * {@code compile}. One case for each of the three, and one where the written scope and the
     * managed one differ, so that which of them wins is asked.
     */
    @Test
    void aPublishedPomThatNeedsAnUnpublishedModuleIsRefused() throws Exception {
        String needs = "<dependencies><dependency><groupId>org.souther-lang</groupId>"
                + "<artifactId>kept-back</artifactId>%s</dependency></dependencies>";
        String managing = "<dependencyManagement><dependencies><dependency>"
                + "<groupId>org.souther-lang</groupId><artifactId>kept-back</artifactId>%s"
                + "</dependency></dependencies></dependencyManagement>";
        record Case(String parent, String a, boolean refused) {}
        for (Case each : List.of(
                new Case("", needs.formatted(""), true),
                new Case("", needs.formatted("<scope>test</scope>"), false),
                new Case(managing.formatted("<scope>test</scope>"), needs.formatted(""), false),
                new Case(managing.formatted("<scope>test</scope>"),
                        needs.formatted("<scope>compile</scope>"), true))) {
            Said said = check(reactor, MODULES, complete(), Map.of("parent", each.parent(), "a", each.a()));

            assertEquals(each.refused() ? 1 : 0, said.code(), each + ": " + said.text());
            assertEquals(each.refused(), said.text().contains("a depends on kept-back"),
                    each + ": " + said.text());
        }
    }

    /** A published module that shades is refused: its jar could carry any class at all. */
    @Test
    void aPublishedModuleThatShadesIsRefused() throws Exception {
        Path shading = Files.createDirectories(work.resolve("shading"));
        Files.writeString(shading.resolve("pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                    <artifactId>parent</artifactId>
                    <version>%s</version>
                    <packaging>pom</packaging>
                    <modules><module>a</module><module>b</module></modules>
                </project>
                """.formatted(VERSION));
        module(shading, "a", "<profiles><profile><build><plugins><plugin>"
                + "<artifactId>maven-shade-plugin</artifactId></plugin></plugins></build>"
                + "</profile></profiles>");
        module(shading, "b", "");
        List<String> files = complete();
        files.removeIf(file -> file.endsWith("-tests.jar") || file.endsWith("-tests.jar.sha1"));

        Said said = check(shading, List.of("a", "b"), files, Map.of());

        assertEquals(1, said.code(), said.text());
        assertTrue(said.text().contains("a is published and shades"), said.text());
    }

    private record Said(int code, String text) {}

    private static Said check(List<String> files) throws Exception {
        return check(reactor, MODULES, files, Map.of());
    }

    /**
     * Runs the check on a bundle of {@code files} against {@code against}, whose modules are
     * {@code modules}. A pom in it is a pom of its artifact holding what {@code poms} gives for
     * that artifact; any other file holds its own name.
     */
    private static Said check(Path against, List<String> modules, List<String> files,
            Map<String, String> poms) throws Exception {
        Path bundle = Files.createTempFile(work, "bundle", ".zip");
        try (OutputStream out = Files.newOutputStream(bundle); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String file : files) {
                zip.putNextEntry(new ZipEntry(file));
                String artifact = file.split("/")[2];
                String content = file.endsWith(".pom") ? """
                        <project xmlns="http://maven.apache.org/POM/4.0.0">
                            <artifactId>%s</artifactId>
                            %s
                        </project>
                        """.formatted(artifact, poms.getOrDefault(artifact, "")) : file;
                zip.write(content.getBytes(StandardCharsets.UTF_8));
            }
        }
        Object checked = check.invoke(null, against, bundle, modules);
        @SuppressWarnings("unchecked")
        List<String> wrong = (List<String>) wrongOf.invoke(checked);
        return new Said(wrong.isEmpty() ? 0 : 1, String.join("\n", wrong));
    }

    private static void module(String name, String properties) throws IOException {
        module(reactor, name, properties);
    }

    private static void module(Path in, String name, String properties) throws IOException {
        Files.writeString(Files.createDirectories(in.resolve(name)).resolve("pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                    <artifactId>%s</artifactId>
                    %s
                </project>
                """.formatted(name, properties));
    }
}
