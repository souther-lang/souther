package souther.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link Contract}: each class a generated class names is the version the artifact it was loaded
 * from says that library is, and nothing else is let through — not another version, not an
 * artifact that says nothing, not metadata that names another artifact, not a class that is not
 * there. Each artifact here is a directory or a jar of its own, loaded by a loader of its own, so
 * what is read is the metadata beside the class and not a copy elsewhere on the class path.
 */
class ALibraryIsTheVersionItsArtifactSaysItIsTest {

    private static final String GROUP = "org.example";
    private static final String ARTIFACT = "lib";
    private static final String ANCHOR = "example.lib.Anchor";
    private static final String OTHER = "example.lib.Other";

    @TempDir
    Path temp;

    private static String metadata(String groupId, String artifactId) {
        return "META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties";
    }

    private static final String METADATA = metadata(GROUP, ARTIFACT);

    private static String pom(String groupId, String artifactId, String version) {
        return "groupId=" + groupId + "\nartifactId=" + artifactId + "\nversion=" + version + "\n";
    }

    private static String classFile(String name) {
        return name.replace('.', '/') + ".class";
    }

    private static byte[] emptyClass(String name) {
        return ClassFile.of().build(ClassDesc.of(name), cb -> cb.withFlags(ClassFile.ACC_PUBLIC));
    }

    /** A directory holding the class {@code name} and {@code files} beside it. */
    private Path directory(String dir, String name, Map<String, String> files) throws IOException {
        Path root = Files.createDirectories(temp.resolve(dir));
        Path cls = root.resolve(classFile(name));
        Files.createDirectories(cls.getParent());
        Files.write(cls, emptyClass(name));
        for (Map.Entry<String, String> each : files.entrySet()) {
            Path file = root.resolve(each.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, each.getValue());
        }
        return root;
    }

    /** A jar holding the class {@code name} and {@code files}, whose manifest says
     *  {@code manifestVersion} of the jar as a whole. */
    private Path jar(String file, String name, Map<String, String> files, String manifestVersion)
            throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.IMPLEMENTATION_VERSION, manifestVersion);
        Path jar = temp.resolve(file + ".jar");
        try (OutputStream out = Files.newOutputStream(jar);
             JarOutputStream archive = new JarOutputStream(out, manifest)) {
            archive.putNextEntry(new JarEntry(classFile(name)));
            archive.write(emptyClass(name));
            archive.closeEntry();
            for (Map.Entry<String, String> each : files.entrySet()) {
                archive.putNextEntry(new JarEntry(each.getKey()));
                archive.write(each.getValue().getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return jar;
    }

    /** The anchor class, loaded by a loader over {@code artifacts} alone. */
    private static Class<?> loadedFrom(Path... artifacts) throws Exception {
        URL[] urls = new URL[artifacts.length];
        for (int i = 0; i < artifacts.length; i++) {
            urls[i] = artifacts[i].toUri().toURL();
        }
        return Class.forName(ANCHOR, false,
                new URLClassLoader(urls, ClassLoader.getPlatformClassLoader()));
    }

    private static void require(Class<?> asking, String version, String... classes) {
        Contract.require(asking, GROUP, ARTIFACT, version, classes);
    }

    private static String said(Throwable e) {
        return String.valueOf(e.getMessage());
    }

    /**
     * What the artifact says is let through and nothing else, whatever the manifest says of the
     * archive it is in: in a shaded jar that is the application's version, and the library's own
     * is the metadata at its group and id, beside another artifact's.
     */
    @Test
    void theVersionTheArtifactSaysIsLetThroughAndNoOther() throws Exception {
        Map<String, String> shaded = new LinkedHashMap<>();
        shaded.put(METADATA, pom(GROUP, ARTIFACT, "1.2.3"));
        shaded.put(metadata("org.example", "app"), pom("org.example", "app", "7.0.0"));
        for (Path artifact : new Path[] {
                directory("dir", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3"))),
                jar("jar", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")), "1.2.3"),
                jar("shaded", ANCHOR, shaded, "7.0.0")}) {
            Class<?> anchor = loadedFrom(artifact);
            require(anchor, "1.2.3", ANCHOR);
            IncompatibleLibraryError patch = assertThrows(IncompatibleLibraryError.class,
                    () -> require(anchor, "1.2.4", ANCHOR));
            assertEquals("""
                    Incompatible org.example:lib version:
                      required: 1.2.4
                      loaded:   1.2.3
                      from:     %s""".formatted(artifact.toUri().toURL()), patch.getMessage());
        }
    }

    @Test
    void anArtifactThatSaysNothingIsRefused() throws Exception {
        for (Path artifact : new Path[] {directory("bare", ANCHOR, Map.of()),
                jar("bare", ANCHOR, Map.of(), "1.2.3")}) {
            IncompatibleLibraryError e = assertThrows(IncompatibleLibraryError.class,
                    () -> require(loadedFrom(artifact), "1.2.3", ANCHOR));
            assertTrue(said(e).startsWith("""
                    Cannot determine the version of the loaded org.example:lib library:
                      required: 1.2.3
                      reason: version metadata is missing"""), said(e));
        }
    }

    @Test
    void metadataThatNamesAnotherArtifactIsRefused() throws Exception {
        for (Path artifact : new Path[] {
                directory("otherGroup", ANCHOR, Map.of(METADATA, pom("org.other", ARTIFACT, "1.2.3"))),
                directory("otherArtifact", ANCHOR, Map.of(METADATA, pom(GROUP, "other", "1.2.3"))),
                directory("noVersion", ANCHOR, Map.of(METADATA, "groupId=" + GROUP
                        + "\nartifactId=" + ARTIFACT + "\n"))}) {
            IncompatibleLibraryError e = assertThrows(IncompatibleLibraryError.class,
                    () -> require(loadedFrom(artifact), "1.2.3", ANCHOR));
            assertTrue(said(e).startsWith(
                    "Cannot determine the version of the loaded org.example:lib library:"),
                    said(e));
        }
    }

    /**
     * Every class named is asked, each where it was loaded from: one of the right version does not
     * speak for another loaded from an artifact of another, nor for one that is not there.
     */
    @Test
    void everyClassNamedIsAskedWhereItWasLoadedFrom() throws Exception {
        Path right = directory("right", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")));
        Path wrong = jar("wrong", OTHER, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.4")), "1.2.4");
        Class<?> anchor = loadedFrom(right, wrong);
        require(anchor, "1.2.3", ANCHOR);
        IncompatibleLibraryError split = assertThrows(IncompatibleLibraryError.class,
                () -> require(anchor, "1.2.3", ANCHOR, OTHER));
        assertTrue(said(split).contains("loaded:   1.2.4"), said(split));

        IncompatibleLibraryError missing = assertThrows(IncompatibleLibraryError.class,
                () -> require(loadedFrom(right), "1.2.3", ANCHOR, OTHER));
        assertTrue(said(missing).startsWith(
                "Cannot determine the version of the loaded org.example:lib library:"),
                said(missing));
        assertTrue(said(missing).contains(OTHER + " is not found"), said(missing));
    }

    /**
     * What was read is kept for the class it was read of, and not for the place it was read at: a
     * jar put where another was, loaded by a loader of its own, is read again, and what the first
     * loader's class was found to be stays its own.
     */
    @Test
    void aClassLoadedAgainFromTheSamePlaceIsReadAgain() throws Exception {
        Path at = jar("replaced", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")), "1.2.3");
        Class<?> before = loadedFrom(at);
        require(before, "1.2.3", ANCHOR);
        Files.delete(at);
        assertEquals(at, jar("replaced", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.4")),
                "1.2.4"));
        Class<?> after = loadedFrom(at);
        require(after, "1.2.4", ANCHOR);
        assertThrows(IncompatibleLibraryError.class, () -> require(after, "1.2.3", ANCHOR));
        require(before, "1.2.3", ANCHOR);
    }

    @Test
    void whatIsReadIsBesideTheClassAndNotTheFirstCopyOnTheClassPath() throws Exception {
        Path first = directory("first", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")));
        Path second = jar("second", ANCHOR, Map.of(METADATA, pom(GROUP, ARTIFACT, "9.9.9")), "9.9.9");
        Files.delete(first.resolve(classFile(ANCHOR)));
        Class<?> anchor = loadedFrom(first, second);
        require(anchor, "9.9.9", ANCHOR);
        assertThrows(IncompatibleLibraryError.class, () -> require(anchor, "1.2.3", ANCHOR));
    }

    /** This runtime is asked as any library is, by the metadata its build writes beside it. */
    @Test
    void thisRuntimeIsTheVersionItsBuildWroteBesideIt() throws IOException {
        String group = "org.souther-lang";
        String artifact = "souther-runtime";
        Properties said = new Properties();
        try (InputStream in = Contract.class.getClassLoader()
                .getResourceAsStream(metadata(group, artifact))) {
            said.load(in);
        }
        String version = said.getProperty("version");
        assertTrue(!version.isEmpty() && !version.contains("${"), version);
        String contract = Contract.class.getName();
        Contract.require(getClass(), group, artifact, version, contract);
        IncompatibleLibraryError e = assertThrows(IncompatibleLibraryError.class,
                () -> Contract.require(getClass(), group, artifact, version + ".1", contract));
        assertTrue(said(e).startsWith("Incompatible org.souther-lang:souther-runtime version:"),
                said(e));
    }
}
