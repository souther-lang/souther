package souther.compiler.doc;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.reflect.AccessFlag;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * `souther japi` answers a dependency's public API from its class files — what javap is reached
 * for today — and brings the javadoc along from the `-sources.jar` sitting next to the jar, which
 * javap never shows.
 */
class TheJapiCommandReadsAJarsPublicApiTest {

    private static Path jar;
    private static Path classes;
    private static Path sourceOfGreeter;

    @BeforeAll
    static void aJarAndItsSourcesJar() throws Exception {
        Path dir = Files.createTempDirectory("japi-fixture");
        Path src = dir.resolve("acme/Greeter.java");
        sourceOfGreeter = src;
        Files.createDirectories(src.getParent());
        Files.writeString(src, """
                package acme;

                import java.util.List;

                /** Greets whoever is put in front of it. */
                public final class Greeter<T> {

                    /** What is said when nobody chose a greeting. */
                    @SuppressWarnings({"unchecked", "rawtypes"})
                    public static final Greeter<String> DEFAULT = new Greeter("hello");

                    public static final String DEFAULT_GREETING = "hello";

                    private String secret;

                    /** Says the greeting once per audience member. */
                    public <A> List<A> greet(A audience, int times) {
                        return List.of(audience);
                    }

                    Greeter(String secret) {
                        this.secret = secret;
                    }
                }
                """);
        Path hidden = dir.resolve("acme/Hidden.java");
        Files.writeString(hidden, """
                package acme;

                /** Not for anyone outside this package. */
                final class Hidden {
                    public String secret() {
                        return "s";
                    }
                }
                """);
        Path packageInfo = dir.resolve("acme/package-info.java");
        Files.writeString(packageInfo, """
                /** The acme package. */
                package acme;
                """);
        Path record = dir.resolve("acme/Pair.java");
        Files.writeString(record, """
                package acme;

                /** Two of anything, in order. */
                public record Pair<A, B>(A first, B second) {
                }
                """);
        Path constants = dir.resolve("acme/Constants.java");
        Files.writeString(constants, """
                package acme;

                /** Values settled at compile time, and one that is not. */
                public final class Constants {
                    public static final String GREETING = "hello";
                    public static final String ESCAPED = "a\\"b\\\\c\\nd\\te";
                    public static final char SEPARATOR = '\\n';
                    public static final char QUOTED = '\\'';
                    public static final long LIMIT = 10L;
                    public static final float RATIO = 1.5f;
                    public static final double SCALE = 2.5;
                    public static final int COUNT = 3;
                    public static final boolean ON = true;
                    public static final byte MASK = 7;
                    public static final float NOT_A_NUMBER = 0.0f / 0.0f;
                    public static final double UNBOUNDED = 1.0 / 0.0;
                    public static final double BELOW = -1.0 / 0.0;
                    public static final Object OPEN = new Object();
                }
                """);
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        classes = dir.resolve("classes");
        Files.createDirectories(classes);
        assertEquals(0, javac.run(null, OutputStream.nullOutputStream(), OutputStream.nullOutputStream(),
                "-d", classes.toString(), "-parameters", src.toString(), record.toString(),
                hidden.toString(), packageInfo.toString(), constants.toString()));

        jar = dir.resolve("greeter-1.0.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            try (Stream<Path> files = Files.walk(classes)) {
                for (Path f : files.filter(Files::isRegularFile).toList()) {
                    out.putNextEntry(new JarEntry(classes.relativize(f).toString()));
                    out.write(Files.readAllBytes(f));
                }
            }
        }
        try (JarOutputStream out = new JarOutputStream(
                Files.newOutputStream(dir.resolve("greeter-1.0-sources.jar")))) {
            out.putNextEntry(new JarEntry("acme/Greeter.java"));
            out.write(Files.readAllBytes(src));
            out.putNextEntry(new JarEntry("acme/Pair.java"));
            out.write(Files.readAllBytes(record));
        }
    }

    private record Answer(int code, String out, String err) {}

    private Answer run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Answer(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void aClassIsPrintedAsItsPublicMembersWithTheirGenerics() {
        Answer answer = run("acme.Greeter", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("public final class acme.Greeter<T>"), answer.out());
        assertTrue(answer.out().contains("public <A> java.util.List<A> greet(A audience, int times)"), answer.out());
        assertTrue(answer.out().contains("DEFAULT_GREETING"), answer.out());
    }

    @Test
    void whatIsNotPublicIsNotPartOfTheAnswer() {
        Answer answer = run("acme.Greeter", "-cp", jar.toString());

        assertTrue(answer.out().lines().noneMatch(l -> l.contains("secret")),
                "a private field stays out of the surface:\n" + answer.out());
        assertTrue(answer.out().lines().noneMatch(l -> l.contains("Greeter(String")),
                "a package-private constructor stays out too:\n" + answer.out());
    }

    @Test
    void javadocRidesAlongFromTheSourcesJarNextToTheJar() {
        Answer answer = run("acme.Greeter", "-cp", jar.toString());

        assertTrue(answer.out().contains("Greets whoever is put in front of it."), answer.out());
        assertTrue(answer.out().contains("Says the greeting once per audience member."), answer.out());
    }

    @Test
    void aRecordIsSaidAsARecordAndNotAsExtendingRecord() {
        Answer answer = run("acme.Pair", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("public record acme.Pair<A, B>"), answer.out());
        assertTrue(answer.out().lines().noneMatch(l -> l.contains("extends Record")), answer.out());
    }

    @Test
    void aDocumentedConstantKeepsItsDocEvenWhenItsInitializerCallsAConstructor() {
        Answer answer = run("acme.Greeter", "-cp", jar.toString());

        java.util.List<String> lines = answer.out().lines().toList();
        int doc = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains("What is said when nobody chose a greeting.")) {
                doc = i;
            }
        }
        assertTrue(doc >= 0, "the field's own doc is printed:\n" + answer.out());
        String declared = lines.stream().skip(doc + 1)
                .filter(l -> !l.isBlank() && !l.strip().equals("*/") && !l.strip().equals("*"))
                .findFirst().orElseThrow();
        assertTrue(declared.contains("DEFAULT"),
                "the doc sits on the field, not on a constructor its initializer mentions: " + declared);
    }

    @Test
    void javadocIsFoundInSourcesCarriedInsideTheJarItself() throws Exception {
        // The CLI is one shaded jar with its dependencies inside it and no `-sources.jar` beside
        // it, so this — not the sibling jar — is the path the ordinary invocation takes. The
        // sources have to be inside the very jar the class came from: a copy carried anywhere else
        // may describe another version of the same name.
        Path carrying = carryingItsSources(Files.createTempDirectory("carried").resolve("greeter-shaded.jar"));

        Answer answer = run("acme.Greeter", "-cp", carrying.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("Greets whoever is put in front of it."),
                "javadoc comes from the sources the jar carries: " + answer.out());
    }

    /**
     * The installed CLI is a script with the jar appended to it, run as {@code java -jar souther},
     * so the class path this tool falls back on is a file whose name says nothing about being an
     * archive. It is one all the same — the class was read out of it — and what it carries inside
     * is read the same way.
     */
    @Test
    void javadocIsFoundInsideAJarWhoseNameDoesNotSayItIsOne() throws Exception {
        Path carrying = carryingItsSources(Files.createTempDirectory("carried").resolve("souther"));

        Answer answer = run("acme.Greeter", "-cp", carrying.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("Greets whoever is put in front of it."),
                "javadoc comes from the sources the file carries, whatever it is called: " + answer.out());
    }

    /** The fixture jar written again at {@code at}, carrying Greeter's source inside it. */
    private static Path carryingItsSources(Path at) throws Exception {
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(at));
             JarFile source = new JarFile(jar.toFile())) {
            for (JarEntry e : source.stream().toList()) {
                out.putNextEntry(new JarEntry(e.getName()));
                out.write(source.getInputStream(e).readAllBytes());
            }
            out.putNextEntry(new JarEntry("META-INF/souther-sources/acme/Greeter.java"));
            out.write(Files.readAllBytes(sourceOfGreeter));
        }
        return at;
    }

    /**
     * A class is answered only where its class file is the class asked for, whatever holds the
     * file under the name: a disk that does not tell case apart answers {@code acme/greeter.class}
     * with {@code acme/Greeter.class}, and a jar's entry may be named anything. Both are made here
     * by putting Greeter's class file under {@code acme/greeter.class}, so this holds on any disk.
     * Such an entry answers neither the class nor its package, and the entry after it is asked.
     */
    @Test
    void aClassIsAnsweredOnlyWhereItsFileIsThatClass() throws Exception {
        Path dir = Files.createTempDirectory("misnamed");
        byte[] greeter = Files.readAllBytes(classes.resolve("acme/Greeter.class"));
        Path misnamed = dir.resolve("misnamed");
        Files.createDirectories(misnamed.resolve("acme"));
        Files.write(misnamed.resolve("acme/greeter.class"), greeter);
        Path misnamedJar = dir.resolve("misnamed.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(misnamedJar))) {
            out.putNextEntry(new JarEntry("acme/greeter.class"));
            out.write(greeter);
        }
        Path named = dir.resolve("named");
        Files.createDirectories(named.resolve("acme"));
        Files.write(named.resolve("acme/greeter.class"), ClassFile.of().build(ClassDesc.of("acme.greeter"),
                build -> build.withFlags(AccessFlag.PUBLIC).withSuperclass(ConstantDescs.CD_Object)));

        for (Path holding : List.of(misnamed, misnamedJar)) {
            Answer alone = run("acme.greeter", "-cp", holding.toString());
            Answer before = run("acme.greeter", "-cp", holding + File.pathSeparator + named);
            Answer listed = run("acme", "-cp", holding.toString());

            assertNotEquals(0, alone.code(), holding + ": " + alone.out());
            assertFalse(alone.out().contains("acme.Greeter"), holding + ": " + alone.out());
            assertEquals(0, before.code(), holding + ": " + before.err());
            assertTrue(before.out().contains("class acme.greeter"), holding + ": " + before.out());
            assertFalse(listed.out().contains("acme.greeter"), holding + ": " + listed.out());
        }
    }

    @Test
    void aSingleMemberIsAskedForByName() {
        Answer answer = run("acme.Greeter#greet", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("greet(A audience, int times)"), answer.out());
        assertTrue(answer.out().lines().noneMatch(l -> l.contains("DEFAULT_GREETING")),
                "only the member asked for is printed:\n" + answer.out());
    }

    @Test
    void aMemberThatIsNotThereNamesTheOnesThatAre() {
        Answer answer = run("acme.Greeter#salute", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("greet"), "the members it does have are offered: " + answer.err());
    }

    @Test
    void aPackageNameListsTheClassesUnderIt() {
        Answer answer = run("acme", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().lines().anyMatch(l -> l.equals("acme.Greeter")), answer.out());
    }

    @Test
    void aConfinedRunDoesNotReadThroughALinkInsideAnEntryThatIsUnderTheRoot() throws Exception {
        Path base = Files.createTempDirectory("japi-confined");
        Path outside = Files.createDirectories(base.resolve("outside/acme"));
        Path secret = outside.resolve("Secret.java");
        Files.writeString(secret, """
                package acme;

                public final class Secret {
                    public static final String VALUE = "s3cr3t";
                }
                """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, OutputStream.nullOutputStream(),
                OutputStream.nullOutputStream(), "-proc:none", "-d", base.resolve("outside").toString(),
                secret.toString()));
        Path workspace = Files.createDirectories(base.resolve("workspace"));
        Path classes = Files.createDirectories(workspace.resolve("classes"));
        try {
            Files.createSymbolicLink(classes.resolve("acme"), base.resolve("outside/acme"));
        } catch (UnsupportedOperationException | java.io.IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }

        Answer unconfined = run("acme.Secret", "-cp", classes.toString());
        Answer confined = runConfined(workspace, "acme.Secret", "-cp", classes.toString());
        Answer listing = runConfined(workspace, "acme", "-cp", classes.toString());

        assertTrue(unconfined.out().contains("s3cr3t"), "the fixture is readable when nothing confines it: " + unconfined);
        assertFalse((confined.out() + confined.err()).contains("s3cr3t"), "the value behind the link is not shown: " + confined);
        assertEquals(2, confined.code(), confined.err());
        assertFalse(listing.out().contains("acme.Secret"), "nor is the class listed: " + listing);
    }

    @Test
    void aClassFileThatIsALinkIsSuggestedWhereTheRunReadsThroughOneAndNotWhereItDoesNot()
            throws Exception {
        Path base = Files.createTempDirectory("japi-linked");
        Path source = Files.createDirectories(base.resolve("src/acme")).resolve("Linked.java");
        Files.writeString(source, """
                package acme;

                public final class Linked {
                }
                """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, OutputStream.nullOutputStream(),
                OutputStream.nullOutputStream(), "-proc:none", "-d", base.resolve("built").toString(),
                source.toString()));
        Path workspace = Files.createDirectories(base.resolve("workspace"));
        Path classes = Files.createDirectories(workspace.resolve("classes/acme"));
        try {
            Files.createSymbolicLink(classes.resolve("Linked.class"),
                    base.resolve("built/acme/Linked.class"));
        } catch (UnsupportedOperationException | java.io.IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        String classPath = workspace.resolve("classes").toString();

        Answer found = run("acme.Linked", "-cp", classPath);
        Answer near = run("acme.Linkd", "-cp", classPath);
        Answer confinedNear = runConfined(workspace, "acme.Linkd", "-cp", classPath);

        // What a miss suggests is what asking for it would find: an open run reads the class
        // through the link, and a confined one reads no link.
        assertEquals(0, found.code(), found.err());
        assertTrue(near.err().contains("acme.Linked"), near.err());
        assertFalse(confinedNear.err().contains("acme.Linked"), confinedNear.err());
    }

    /**
     * The types a source names are resolved by javac, which searches a class path with its own file
     * access. A confined run has to resolve them through the same confinement as everything else:
     * the class asked for is inside the root, and the type it mentions is only behind a link or
     * outside it.
     */
    @Test
    void aTypeTheSourceNamesIsNotResolvedThroughALinkOrFromOutsideTheRoot() throws Exception {
        Path base = Files.createTempDirectory("japi-types");
        Path extSource = Files.createDirectories(base.resolve("outside/src/ext")).resolve("Ext.java");
        Files.writeString(extSource, "package ext;\npublic final class Ext {}\n");
        Path outsideClasses = Files.createDirectories(base.resolve("outside/classes"));
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, javac.run(null, OutputStream.nullOutputStream(), OutputStream.nullOutputStream(),
                "-proc:none", "-d", outsideClasses.toString(), extSource.toString()));

        Path workspace = Files.createDirectories(base.resolve("workspace"));
        Path widgetSource = Files.createDirectories(base.resolve("widget/src/acme")).resolve("Widget.java");
        Files.writeString(widgetSource, """
                package acme;

                import ext.Ext;

                public final class Widget {
                    /** Takes the outside type. */
                    public void take(Ext outside) {}
                }
                """);
        Path widgetClasses = Files.createDirectories(base.resolve("widget/classes"));
        assertEquals(0, javac.run(null, OutputStream.nullOutputStream(), OutputStream.nullOutputStream(),
                "-proc:none", "-cp", outsideClasses.toString(), "-d", widgetClasses.toString(),
                widgetSource.toString()));
        Path widgetJar = workspace.resolve("widget-1.0.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(widgetJar))) {
            out.putNextEntry(new JarEntry("acme/Widget.class"));
            out.write(Files.readAllBytes(widgetClasses.resolve("acme/Widget.class")));
        }
        try (JarOutputStream out = new JarOutputStream(
                Files.newOutputStream(workspace.resolve("widget-1.0-sources.jar")))) {
            out.putNextEntry(new JarEntry("acme/Widget.java"));
            out.write(Files.readAllBytes(widgetSource));
        }
        Path linked = Files.createDirectories(workspace.resolve("classes"));
        try {
            Files.createSymbolicLink(linked.resolve("ext"), outsideClasses.resolve("ext"));
        } catch (UnsupportedOperationException | java.io.IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        String behindALink = widgetJar + java.io.File.pathSeparator + linked;
        String outsideTheRoot = widgetJar + java.io.File.pathSeparator + outsideClasses;

        Answer control = run("acme.Widget", "-cp", behindALink);
        Answer throughALink = runConfined(workspace, "acme.Widget", "-cp", behindALink);
        Answer fromOutside = runConfined(workspace, "acme.Widget", "-cp", outsideTheRoot);

        assertTrue(control.out().contains("Takes the outside type."),
                "the fixture documents the method when nothing confines javac: " + control);
        for (Answer confined : new Answer[]{throughALink, fromOutside}) {
            assertEquals(0, confined.code(), confined.err());
            assertTrue(confined.out().contains("acme.Widget"), "the class inside the root is still described: " + confined);
            assertFalse(confined.out().contains("Takes the outside type."),
                    "the type behind the link, or outside the root, was not resolved: " + confined);
        }
    }

    /**
     * A source names as many packages as its author writes, and javac asks the class path about each.
     * What a request may look at is a budget for the whole of it, so the cost is the size of the
     * archive once and not once for every package a source names.
     */
    @Test
    void aSourceNamingManyPackagesCostsTheSizeOfTheJarOnceAndNotOncePerPackage() throws Exception {
        Path base = Files.createTempDirectory("japi-budget");
        Path workspace = Files.createDirectories(base.resolve("workspace"));
        // The parameter is of a type that is only in the jar, in the package javac asks about last,
        // so it is resolved only if the fiftieth question is still answered.
        Path namedSource = Files.createDirectories(base.resolve("real/pkg49")).resolve("Named49.java");
        Files.writeString(namedSource, "package pkg49;\npublic final class Named49 {}\n");
        Path realSource = Files.createDirectories(base.resolve("real/acme")).resolve("Widget.java");
        Files.writeString(realSource, """
                package acme;

                import pkg49.Named49;

                public final class Widget {
                    public void take(Named49 named) {}
                }
                """);
        Path classes = Files.createDirectories(base.resolve("classes"));
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, OutputStream.nullOutputStream(),
                OutputStream.nullOutputStream(), "-proc:none", "-d", classes.toString(),
                namedSource.toString(), realSource.toString()));
        Path widgetJar = workspace.resolve("widget-1.0.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(widgetJar))) {
            out.putNextEntry(new JarEntry("acme/Widget.class"));
            out.write(Files.readAllBytes(classes.resolve("acme/Widget.class")));
            out.putNextEntry(new JarEntry("pkg49/Named49.class"));
            out.write(Files.readAllBytes(classes.resolve("pkg49/Named49.class")));
            for (int i = 0; i < 300; i++) {
                out.putNextEntry(new JarEntry("filler/F" + i + ".txt"));
                out.write(new byte[]{1});
            }
        }
        StringBuilder imports = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            imports.append("import pkg").append(i).append(".Named").append(i).append(";\n");
        }
        try (JarOutputStream out = new JarOutputStream(
                Files.newOutputStream(workspace.resolve("widget-1.0-sources.jar")))) {
            out.putNextEntry(new JarEntry("acme/Widget.java"));
            out.write(("package acme;\n\n" + imports + """

                    public final class Widget {
                        /** Takes a string. */
                        public void take(Named49 named) {}
                    }
                    """).getBytes(StandardCharsets.UTF_8));
        }

        Answer enough = runConfinedWithin(workspace, 2_000, "acme.Widget", "-cp", widgetJar.toString());
        Answer tooLittle = runConfinedWithin(workspace, 100, "acme.Widget", "-cp", widgetJar.toString());

        assertTrue(enough.out().contains("Takes a string."),
                "fifty packages named in the source do not cost fifty looks through the jar: " + enough);
        assertEquals(2, tooLittle.code(), tooLittle.toString());
        assertTrue(tooLittle.err().contains("in one request"), "the budget is what stopped it: " + tooLittle);
    }

    private Answer runConfinedWithin(Path root, long mostEntries, String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.runConfined(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), root, mostEntries);
        return new Answer(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private Answer runConfined(Path root, String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.runConfined(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), root);
        return new Answer(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void aNameThatWouldLeaveTheClassPathEntryIsRefused() {
        for (String name : new String[]{"...", "../../etc", "acme/Greeter", "acme\\Greeter", "acme..Greeter",
                ".acme", "acme.", "#member"}) {
            Answer answer = run(name, "-cp", jar.toString());

            assertEquals(2, answer.code(), name + ": " + answer.out() + answer.err());
            assertTrue(answer.err().contains("not a fully qualified"), name + ": " + answer.err());
        }
    }

    @Test
    void aClassPathEntryThatIsNotAnArchiveIsSaidAsSuchAndTheRestIsStillSearched() throws Exception {
        Path notAJar = Files.createTempFile("not-a", ".jar");
        Files.writeString(notAJar, "this is not a zip archive");

        Answer answer = run("acme.Greeter", "-cp", notAJar + java.io.File.pathSeparator + jar);

        assertEquals(0, answer.code(), "the readable jar beside it still answers: " + answer.err());
        assertTrue(answer.out().contains("class acme.Greeter"), answer.out());
        assertTrue(answer.err().contains(notAJar.getFileName().toString()),
                "the entry it could not read is named: " + answer.err());
    }

    @Test
    void aPackageListsOnlyWhatIsPublishedFromIt() {
        Answer answer = run("acme", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().lines().anyMatch(l -> l.equals("acme.Greeter")), answer.out());
        assertTrue(answer.out().lines().noneMatch(l -> l.endsWith(".package-info")),
                "a package descriptor is not a type anyone calls:\n" + answer.out());
        assertTrue(answer.out().lines().noneMatch(l -> l.equals("acme.Hidden")),
                "a package-private type is not part of the published API:\n" + answer.out());
    }

    @Test
    void aTypeAskedForByNameIsShownEvenWhenItIsNotPublished() {
        Answer answer = run("acme.Hidden", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        assertTrue(answer.out().contains("class acme.Hidden"), answer.out());
        assertTrue(answer.err().contains("not public"),
                "and it is said that this is not part of the published API: " + answer.err());
    }

    @Test
    void aNameFoundNowhereSaysWhereItLooked() {
        Answer answer = run("acme.Nobody", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("acme.Nobody"), answer.err());
        assertTrue(answer.err().contains("greeter-1.0.jar"), "the classpath it searched is named: " + answer.err());
    }

    /**
     * A compile-time constant's value is the whole of what its declaration says, and the class file
     * carries it. It is printed as the source would write it, so what is read back is a Java literal
     * and not a JVM {@code toString}.
     */
    @Test
    void aCompileTimeConstantIsPrintedWithTheLiteralItsSourceWrote() {
        Answer answer = run("acme.Constants", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        String out = answer.out();
        assertTrue(out.contains("String GREETING = \"hello\""), out);
        assertTrue(out.contains("= \"a\\\"b\\\\c\\nd\\te\""),
                "a quote, a backslash and a control character are escaped as Java writes them: " + out);
        assertTrue(out.contains("char SEPARATOR = '\\n'"), out);
        assertTrue(out.contains("char QUOTED = '\\''"), out);
        assertTrue(out.contains("long LIMIT = 10L"), out);
        assertTrue(out.contains("float RATIO = 1.5f"), out);
        assertTrue(out.contains("double SCALE = 2.5"), out);
        assertTrue(out.contains("int COUNT = 3"), out);
        assertTrue(out.contains("boolean ON = true"), out);
        assertTrue(out.contains("byte MASK = 7"), out);
    }

    /**
     * Only a compile-time constant has a value in the class file. A field initialized by running
     * code has none, and japi prints what the class file holds rather than guessing at the rest.
     */
    @Test
    void aFieldWhoseValueIsNotInTheClassFileIsPrintedWithoutOne() {
        Answer answer = run("acme.Constants", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        String declared = answer.out().lines().filter(l -> l.contains("OPEN")).findFirst().orElseThrow();
        assertTrue(declared.strip().equals("public static final Object OPEN"),
                "no value is invented for it: " + declared);
    }

    @Test
    void aClassNameThatAlmostSpellsOneOnTheClassPathIsToldWhatItAlmostSpells() {
        Answer answer = run("acme.Greetr", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("did you mean"), answer.err());
        assertTrue(answer.err().contains("acme.Greeter"), answer.err());
    }

    @Test
    void aPackageNameThatAlmostSpellsOneOnTheClassPathIsToldSoToo() {
        Answer answer = run("acmee", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("did you mean"), answer.err());
        assertTrue(answer.err().contains("acme"), answer.err());
    }

    @Test
    void aNameNearNothingOnTheClassPathIsOfferedNothing() {
        Answer answer = run("acme.Bewilderment", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(!answer.err().contains("did you mean"),
                "a name that is not a near miss gets no guess: " + answer.err());
    }

    @Test
    void aMissOnAMemberOfAClassThatIsNotThereNamesTheClassItAlmostSpells() {
        Answer answer = run("acme.Greetr#greet", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("acme.Greeter"), answer.err());
    }

    /**
     * The class path the caller did not choose is the tool's own hosting, and naming it by where
     * this machine keeps it tells a reader nothing they can act on.
     */
    @Test
    void theClassPathThisToolFellBackOnIsNamedByWhatItIsNotWhereItIs() {
        Answer answer = run("acme.Nobody");

        assertEquals(2, answer.code());
        assertFalse(answer.err().contains(java.io.File.separator),
                "nothing said about this run carries a path into this machine: " + answer.err());
    }

    /** A path the caller wrote is theirs, and it is what they need back to see where japi looked. */
    @Test
    void aClassPathTheCallerGaveIsSaidBackAsTheyWroteIt() {
        Answer answer = run("acme.Nobody", "-cp", jar.toString());

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains(jar.toString()),
                "the path they gave is the one they are told about: " + answer.err());
    }

    /**
     * A floating-point value can be one no literal spells. Java has a name for each of them, and a
     * name is what japi prints, since what it prints is Java.
     */
    @Test
    void aFloatingPointValueNoLiteralSpellsIsPrintedUnderTheNameJavaGivesIt() {
        Answer answer = run("acme.Constants", "-cp", jar.toString());

        assertEquals(0, answer.code(), answer.err());
        String out = answer.out();
        assertTrue(out.contains("float NOT_A_NUMBER = Float.NaN"), out);
        assertTrue(out.contains("double UNBOUNDED = Double.POSITIVE_INFINITY"), out);
        assertTrue(out.contains("double BELOW = Double.NEGATIVE_INFINITY"), out);
    }

    /**
     * A walk reports a directory it cannot descend into only once it reaches it, and reports it
     * unchecked. Looking for a name to suggest must not be what ends the run — that is the miss the
     * suggestion exists to answer.
     */
    @Test
    void aDirectoryTheSearchCannotDescendIntoIsSteppedOverLikeAnyOtherEntry() throws Exception {
        Path tree = Files.createTempDirectory("unwalkable");
        Path shut = tree.resolve("shut");
        Files.createDirectories(shut);
        Files.writeString(shut.resolve("Something.class"), "not read");
        assertTrue(shut.toFile().setReadable(false), "the fixture needs the directory closed");
        assumeTrue(!readable(shut), "this process can read whatever it likes; nothing to step over");

        Answer answer = run("acme.Greetr", "-cp", tree + java.io.File.pathSeparator + jar);

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("acme.Greeter"),
                "the entry beside it is still searched for a near name: " + answer.err());
    }

    /**
     * An IOException names the file it is about. For an entry this command fell back on, that is
     * the path {@link #theClassPathThisToolFellBackOnIsNamedByWhatItIsNotWhereItIs} keeps back,
     * arriving by another route.
     */
    @Test
    void aFailureOnTheClassPathThisToolFellBackOnCarriesNoPathEither() throws Exception {
        Path shut = Files.createTempDirectory("shut-jar").resolve("shut.jar");
        Files.writeString(shut, "not read");
        assertTrue(shut.toFile().setReadable(false), "the fixture needs the file closed");
        assumeTrue(!readable(shut), "this process can read whatever it likes; nothing to fail on");

        Answer answer = fellBackOn(shut.toString(), "acme.Nobody");

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("shut.jar"), "the entry is still named: " + answer.err());
        assertFalse(answer.err().contains(shut.getParent().toString()),
                "and no path into this machine rides along with the reason: " + answer.err());
    }

    /**
     * A miss walks the class path more than once — for the class, for the package, and for a name to
     * suggest. An entry that cannot be opened fails every one of them, and is worth saying once.
     */
    @Test
    void anEntryThatCannotBeOpenedIsSaidOnceHoweverManyPassesMeetIt() throws Exception {
        Path shut = Files.createTempDirectory("said-once").resolve("shut.jar");
        Files.writeString(shut, "not read");
        assertTrue(shut.toFile().setReadable(false), "the fixture needs the file closed");
        assumeTrue(!readable(shut), "this process can read whatever it likes; nothing to fail on");

        Answer answer = run("acme.Nobody", "-cp", shut + java.io.File.pathSeparator + jar);

        assertEquals(2, answer.code());
        assertEquals(1, answer.err().lines().filter(l -> l.startsWith("skipping")).count(),
                "one entry, one report: " + answer.err());
    }

    private static boolean readable(Path path) {
        try {
            if (Files.isDirectory(path)) {
                try (Stream<Path> entries = Files.list(path)) {
                    // Files.list reads the directory as the stream is consumed, and whether it can
                    // be read is the question here. The entries themselves are not wanted.
                    var _ = entries.toList();
                }
            } else {
                Files.readAllBytes(path);
            }
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    /** japi run over a class path it was not given but fell back on. */
    private Answer fellBackOn(String classPath, String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), classPath);
        return new Answer(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void theUsageSaysAMemberCanBeSelected() {
        Answer answer = run();

        assertEquals(2, answer.code());
        assertTrue(answer.err().contains("#"), "the `Class#member` form is in the usage: " + answer.err());
    }
}
