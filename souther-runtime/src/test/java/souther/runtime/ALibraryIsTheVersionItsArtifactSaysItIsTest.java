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
import java.util.Map;
import java.util.Properties;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link Contract}: a library is the version the artifact its class was loaded from says it is,
 * and nothing else is let through — not another version, not an artifact that says nothing, not
 * one whose metadata names another artifact or disagrees with its manifest. Each artifact here is
 * a directory or a jar holding one class, loaded by a loader of its own, so what is read is the
 * metadata beside that class and not a copy elsewhere on the class path.
 */
class ALibraryIsTheVersionItsArtifactSaysItIsTest {

    private static final String GROUP = "org.example";
    private static final String ARTIFACT = "lib";
    private static final String METADATA = "META-INF/maven/" + GROUP + "/" + ARTIFACT
            + "/pom.properties";
    private static final String ANCHOR = "example.lib.Anchor";

    @TempDir
    Path temp;

    private static byte[] anchor() {
        return ClassFile.of().build(ClassDesc.of(ANCHOR), cb -> cb.withFlags(ClassFile.ACC_PUBLIC));
    }

    private static String pom(String groupId, String artifactId, String version) {
        return "groupId=" + groupId + "\nartifactId=" + artifactId + "\nversion=" + version + "\n";
    }

    /** A directory holding the anchor class and {@code files} beside it. */
    private Path directory(String name, Map<String, String> files) throws IOException {
        Path root = Files.createDirectories(temp.resolve(name));
        Path cls = root.resolve(ANCHOR.replace('.', '/') + ".class");
        Files.createDirectories(cls.getParent());
        Files.write(cls, anchor());
        for (Map.Entry<String, String> each : files.entrySet()) {
            Path file = root.resolve(each.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, each.getValue());
        }
        return root;
    }

    /** A jar holding the anchor class and {@code files}, with {@code manifestVersion} as its
     *  Implementation-Version where it is not null. */
    private Path jar(String name, Map<String, String> files, @Nullable String manifestVersion)
            throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        if (manifestVersion != null) {
            manifest.getMainAttributes().put(Attributes.Name.IMPLEMENTATION_VERSION, manifestVersion);
        }
        Path jar = temp.resolve(name + ".jar");
        try (OutputStream out = Files.newOutputStream(jar);
             JarOutputStream archive = new JarOutputStream(out, manifest)) {
            archive.putNextEntry(new JarEntry(ANCHOR.replace('.', '/') + ".class"));
            archive.write(anchor());
            archive.closeEntry();
            for (Map.Entry<String, String> each : files.entrySet()) {
                archive.putNextEntry(new JarEntry(each.getKey()));
                archive.write(each.getValue().getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return jar;
    }

    /** The anchor class, loaded from {@code artifact} by a loader that sees nothing else of it. */
    private static Class<?> loadedFrom(Path artifact) throws Exception {
        URLClassLoader loader = new URLClassLoader(new URL[] {artifact.toUri().toURL()},
                ClassLoader.getPlatformClassLoader());
        return Class.forName(ANCHOR, false, loader);
    }

    private static void require(Class<?> anchor, String version) {
        Contract.requireLibrary(anchor, GROUP, ARTIFACT, version);
    }

    private static String said(Throwable e) {
        return String.valueOf(e.getMessage());
    }

    @Test
    void theVersionTheArtifactSaysIsLetThroughAndNoOther() throws Exception {
        for (Path artifact : new Path[] {
                directory("dir", Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3"))),
                jar("jar", Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")), null),
                jar("agreeing", Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")), "1.2.3")}) {
            Class<?> anchor = loadedFrom(artifact);
            require(anchor, "1.2.3");
            IncompatibleLibraryError patch = assertThrows(IncompatibleLibraryError.class,
                    () -> require(anchor, "1.2.4"));
            assertEquals("""
                    Incompatible org.example:lib version:
                      required: 1.2.4
                      loaded:   1.2.3
                      from:     %s""".formatted(artifact.toUri().toURL()), patch.getMessage());
        }
    }

    @Test
    void anArtifactThatSaysNothingIsRefused() throws Exception {
        for (Path artifact : new Path[] {directory("bare", Map.of()), jar("bare", Map.of(), null),
                jar("manifestOnly", Map.of(), "1.2.3")}) {
            IncompatibleLibraryError e = assertThrows(IncompatibleLibraryError.class,
                    () -> require(loadedFrom(artifact), "1.2.3"));
            assertTrue(said(e).startsWith("""
                    Cannot determine the version of the loaded org.example:lib library:
                      required: 1.2.3
                      reason: version metadata is missing"""), said(e));
        }
    }

    @Test
    void metadataThatNamesAnotherArtifactOrDisagreesWithItsManifestIsRefused() throws Exception {
        for (Path artifact : new Path[] {
                directory("otherGroup", Map.of(METADATA, pom("org.other", ARTIFACT, "1.2.3"))),
                directory("otherArtifact", Map.of(METADATA, pom(GROUP, "other", "1.2.3"))),
                directory("noVersion", Map.of(METADATA, "groupId=" + GROUP + "\nartifactId="
                        + ARTIFACT + "\n")),
                jar("disagreeing", Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")), "1.2.4")}) {
            IncompatibleLibraryError e = assertThrows(IncompatibleLibraryError.class,
                    () -> require(loadedFrom(artifact), "1.2.3"));
            assertTrue(said(e).startsWith(
                    "Cannot determine the version of the loaded org.example:lib library:"),
                    said(e));
        }
    }

    @Test
    void whatIsReadIsBesideTheClassAndNotTheFirstCopyOnTheClassPath() throws Exception {
        Path first = directory("first", Map.of(METADATA, pom(GROUP, ARTIFACT, "1.2.3")));
        Path second = jar("second", Map.of(METADATA, pom(GROUP, ARTIFACT, "9.9.9")), null);
        Files.delete(first.resolve(ANCHOR.replace('.', '/') + ".class"));
        URLClassLoader loader = new URLClassLoader(
                new URL[] {first.toUri().toURL(), second.toUri().toURL()},
                ClassLoader.getPlatformClassLoader());
        Class<?> anchor = Class.forName(ANCHOR, false, loader);
        require(anchor, "9.9.9");
        assertThrows(IncompatibleLibraryError.class, () -> require(anchor, "1.2.3"));
    }

    @Test
    void thisRuntimeIsTheVersionItsBuildWroteBesideIt() throws IOException {
        Properties said = new Properties();
        try (InputStream in = Contract.class.getClassLoader()
                .getResourceAsStream(Contract.RUNTIME_METADATA)) {
            said.load(in);
        }
        String version = said.getProperty("version");
        assertTrue(!version.isBlank() && !version.contains("${"), version);
        Contract.requireRuntime(version);
        IncompatibleLibraryError e = assertThrows(IncompatibleLibraryError.class,
                () -> Contract.requireRuntime(version + ".1"));
        assertTrue(said(e).startsWith("Incompatible org.souther-lang:souther-runtime version:"),
                said(e));
    }
}
