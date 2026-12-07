package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.DecoderKind;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.runtime.Contract;
import souther.runtime.IncompatibleLibraryError;

import net.unit8.raoh.Result;
import net.unit8.raoh.json.JsonDecoders;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * A generated class begins no computation on a runtime or a Raoh other than the one it was
 * generated for, nor on one whose version cannot be told; and a library a class does not use is
 * not one it asks for. Each case loads the classes the compiler emitted in a loader of its own,
 * over the class path this test runs on with one artifact replaced by a copy whose version
 * metadata says something else, or nothing.
 */
class GeneratedCodeRunsOnlyOnTheLibrariesItWasGeneratedForTest {

    private static final String RUNTIME_METADATA = "META-INF/souther/runtime.properties";
    private static final String RAOH_METADATA = "META-INF/maven/net.unit8.raoh/raoh/pom.properties";

    @TempDir
    Path temp;

    private static final Map<String, ClassFileImage> CLASSES =
            EveryMemberAHostCanNameIsOneOfFiveKindsTest.CLASSES;

    private static final String BEHAVIOR = Emitted.name(
            new GeneratedClass.BehaviorImpl("demo", "twice"));
    private static final String DECODER = Emitted.name(new GeneratedClass.Decoder(
            new GeneratedClass.Value(TypeSymbols.declared(new TypeKey("demo", "Circle"))),
            DecoderKind.VALUE));
    private static final String VALUE = Emitted.name(
            new GeneratedClass.Value(TypeSymbols.declared(new TypeKey("demo", "Circle"))));

    private static Path artifactOf(Class<?> loaded) throws URISyntaxException {
        return Path.of(loaded.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    /**
     * A jar holding what {@code artifact} — a directory or a jar — holds, with {@code entry}
     * replaced by {@code content}, or left out where that is null.
     */
    private Path rewritten(Path artifact, String entry, @Nullable String content) throws IOException {
        Path jar = Files.createTempFile(temp, "artifact", ".jar");
        try (OutputStream out = Files.newOutputStream(jar);
             ZipOutputStream archive = new ZipOutputStream(out)) {
            if (Files.isDirectory(artifact)) {
                try (Stream<Path> files = Files.walk(artifact)) {
                    for (Path file : files.filter(Files::isRegularFile).toList()) {
                        String name = artifact.relativize(file).toString().replace('\\', '/');
                        if (!name.equals(entry)) {
                            archive.putNextEntry(new ZipEntry(name));
                            Files.copy(file, archive);
                            archive.closeEntry();
                        }
                    }
                }
            } else {
                try (ZipFile from = new ZipFile(artifact.toFile())) {
                    Enumeration<? extends ZipEntry> entries = from.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry each = entries.nextElement();
                        if (!each.isDirectory() && !each.getName().equals(entry)) {
                            archive.putNextEntry(new ZipEntry(each.getName()));
                            try (InputStream in = from.getInputStream(each)) {
                                in.transferTo(archive);
                            }
                            archive.closeEntry();
                        }
                    }
                }
            }
            if (content != null) {
                archive.putNextEntry(new ZipEntry(entry));
                archive.write(content.getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return jar;
    }

    /** What {@code artifact}'s metadata says, with its version replaced by {@code version}. */
    private static String withVersion(Path artifact, String entry, String version) throws IOException {
        String said;
        if (Files.isDirectory(artifact)) {
            said = Files.readString(artifact.resolve(entry));
        } else {
            try (ZipFile from = new ZipFile(artifact.toFile());
                 InputStream in = from.getInputStream(from.getEntry(entry))) {
                said = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        assertTrue(said.contains("\nversion="), said);
        return said.replaceAll("(?m)^version=.*$", "version=" + version);
    }

    /**
     * A loader over the generated classes and the class path this test runs on, with each artifact
     * in {@code replaced} swapped for the one it maps to, or left out where that maps to itself.
     */
    private URLClassLoader loader(Map<Path, Path> replaced) throws IOException {
        Path generated = Files.createDirectories(temp.resolve("generated"));
        for (Map.Entry<String, ClassFileImage> each : CLASSES.entrySet()) {
            Path file = generated.resolve(each.getKey().replace('.', '/') + ".class");
            Files.createDirectories(file.getParent());
            Files.write(file, each.getValue().bytes());
        }
        List<URL> urls = new ArrayList<>();
        urls.add(generated.toUri().toURL());
        int swapped = 0;
        for (String each : System.getProperty("java.class.path").split(File.pathSeparator)) {
            Path entry = Path.of(each).toAbsolutePath();
            Path instead = replaced.get(entry);
            if (instead == null) {
                urls.add(entry.toUri().toURL());
            } else {
                swapped++;
                if (!instead.equals(entry)) {
                    urls.add(instead.toUri().toURL());
                }
            }
        }
        assertEquals(replaced.size(), swapped, "an artifact to replace is not on the class path");
        return new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getPlatformClassLoader());
    }

    /** The error initializing {@code className} in {@code loader} stops with: none where it
     *  initializes. */
    private static @Nullable Throwable initializing(URLClassLoader loader, String className) {
        try {
            Class.forName(className, true, loader);
            return null;
        } catch (Throwable e) {
            return e;
        }
    }

    private static void refused(Throwable e, String startsWith) {
        if (e == null) {
            fail("a generated class began on a library it was not generated for");
        }
        assertEquals(IncompatibleLibraryError.class.getName(), e.getClass().getName(), e.toString());
        assertTrue(String.valueOf(e.getMessage()).startsWith(startsWith), e.getMessage());
    }

    @Test
    void theLibrariesThisTestRunsOnAreTheOnesTheClassesWereGeneratedFor() throws Exception {
        try (URLClassLoader loader = loader(Map.of())) {
            for (String each : CLASSES.keySet()) {
                Throwable e = initializing(loader, each);
                if (e != null) {
                    throw new AssertionError(each, e);
                }
            }
        }
    }

    @Test
    void noGeneratedClassBeginsOnAnotherRuntime() throws Exception {
        Path runtime = artifactOf(Contract.class);
        Path other = rewritten(runtime, RUNTIME_METADATA,
                withVersion(runtime, RUNTIME_METADATA, "0.0.1"));
        for (String each : CLASSES.keySet()) {
            try (URLClassLoader loader = loader(Map.of(runtime, other))) {
                refused(initializing(loader, each),
                        "Incompatible org.souther-lang:souther-runtime version:");
            }
        }
    }

    @Test
    void aDecoderBeginsOnNoRaohOtherThanItsOwnAndOnNoneThatSaysNothing() throws Exception {
        Path raoh = artifactOf(Result.class);
        Path patch = rewritten(raoh, RAOH_METADATA, withVersion(raoh, RAOH_METADATA, "0.9.1-x"));
        try (URLClassLoader loader = loader(Map.of(raoh, patch))) {
            refused(initializing(loader, DECODER), "Incompatible net.unit8.raoh:raoh version:");
            assertEquals(null, initializing(loader, BEHAVIOR),
                    "a behavior that names no Raoh class asks for Raoh");
        }
        Path silent = rewritten(raoh, RAOH_METADATA, null);
        try (URLClassLoader loader = loader(Map.of(raoh, silent))) {
            refused(initializing(loader, DECODER),
                    "Cannot determine the version of the loaded net.unit8.raoh:raoh library:");
        }
    }

    @Test
    void aLibraryNoClassUsesIsNotAskedFor() throws Exception {
        Path json = artifactOf(JsonDecoders.class);
        try (URLClassLoader loader = loader(Map.of(json, json))) {
            for (String each : List.of(VALUE, BEHAVIOR, DECODER)) {
                Throwable e = initializing(loader, each);
                if (e != null) {
                    throw new AssertionError(each + " asks for raoh-json", e);
                }
            }
        }
    }
}
