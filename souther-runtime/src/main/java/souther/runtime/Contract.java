package souther.runtime;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.jspecify.annotations.Nullable;

/**
 * What generated classes ask of the libraries they run on before they begin a computation
 * ({@code [#generated-classes-run-on-their-compilers-runtime]}): each one the version they were
 * generated for, and no other.
 *
 * <p>A generated class says what it depends on, and this only checks what it is told: which
 * libraries a class needs, and which class of each it uses, is the class's own to say, since it is
 * what the class names that it runs on. This runtime knows nothing of any library it is asked about.
 *
 * <p>A version is read from the artifact the class was actually loaded from — where the class's
 * code source is — and not looked up by name on the class path, which finds the first copy of a
 * file and not the one beside the class that runs. What it reads there is the metadata the
 * artifact carries about itself: the {@code pom.properties} Maven writes into every jar it builds,
 * and for this runtime a file of its own that its build writes beside its classes. A version that
 * cannot be read, or metadata that names another artifact or contradicts the jar's manifest, is
 * refused as a version that differs is: a check that let through what it could not tell would not
 * be one. This tells a mismatched library from the right one; it proves nothing about where either
 * came from.
 */
public final class Contract {

    private Contract() {}

    /** Where this runtime's build writes which artifact and version it is, beside its classes. */
    static final String RUNTIME_METADATA = "META-INF/souther/runtime.properties";

    private static final String RUNTIME_GROUP = "org.souther-lang";

    private static final String RUNTIME_ARTIFACT = "souther-runtime";

    /** What each class's artifact was found to be, by the metadata asked of it. */
    private static final ClassValue<ConcurrentMap<String, Found>> FOUND = new ClassValue<>() {
        @Override
        protected ConcurrentMap<String, Found> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    /** Refuses to go on unless this runtime is {@code version}. */
    public static void requireRuntime(String version) {
        require(Contract.class, RUNTIME_METADATA, RUNTIME_GROUP, RUNTIME_ARTIFACT, version);
    }

    /**
     * Refuses to go on unless the artifact {@code loaded} was loaded from is
     * {@code groupId:artifactId} at {@code version}. {@code loaded} is a class of that artifact
     * the caller uses.
     */
    public static void requireLibrary(Class<?> loaded, String groupId, String artifactId,
                                      String version) {
        require(loaded, "META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties", groupId,
                artifactId, version);
    }

    private static void require(Class<?> loaded, String metadata, String groupId,
                                String artifactId, String required) {
        Found found = FOUND.get(loaded).computeIfAbsent(metadata,
                at -> found(loaded, at, groupId, artifactId));
        String library = groupId + ":" + artifactId;
        switch (found) {
            case Found.Version v -> {
                if (!v.version().equals(required)) {
                    throw IncompatibleLibraryError.mismatch(library, required, v.version(), v.from());
                }
            }
            case Found.Undetermined u ->
                    throw IncompatibleLibraryError.undetermined(library, required, u.reason());
        }
    }

    /** What the artifact a class came from says it is. */
    private sealed interface Found {

        /** It says it is {@code version}, read at {@code from}. */
        record Version(String version, String from) implements Found {}

        /** It says nothing that can be held to, for {@code reason}. */
        record Undetermined(String reason) implements Found {}
    }

    /** What the artifact {@code loaded} came from says it is, read from {@code metadata} there. */
    private static Found found(Class<?> loaded, String metadata, String groupId,
                               String artifactId) {
        CodeSource source = loaded.getProtectionDomain().getCodeSource();
        URL location = source == null ? null : source.getLocation();
        if (location == null) {
            return new Found.Undetermined(loaded.getName() + " was loaded from no location");
        }
        Properties said = new Properties();
        try (InputStream in = open(location, metadata)) {
            if (in == null) {
                return new Found.Undetermined("version metadata is missing at " + location);
            }
            said.load(in);
        } catch (IOException | URISyntaxException | IllegalArgumentException e) {
            return new Found.Undetermined("version metadata at " + location + " cannot be read: "
                    + e);
        }
        String version = said.getProperty("version");
        if (!groupId.equals(said.getProperty("groupId"))
                || !artifactId.equals(said.getProperty("artifactId"))
                || version == null || version.isEmpty()) {
            return new Found.Undetermined("the version metadata at " + location + " says "
                    + said.getProperty("groupId") + ":" + said.getProperty("artifactId") + ":"
                    + version);
        }
        String manifest;
        try (InputStream in = open(location, "META-INF/MANIFEST.MF")) {
            manifest = in == null ? null : new Manifest(in).getMainAttributes()
                    .getValue(Attributes.Name.IMPLEMENTATION_VERSION);
        } catch (IOException | URISyntaxException | IllegalArgumentException e) {
            return new Found.Undetermined("the manifest at " + location + " cannot be read: " + e);
        }
        if (manifest != null && !manifest.equals(version)) {
            return new Found.Undetermined("the manifest at " + location + " says " + manifest
                    + " and its version metadata says " + version);
        }
        return new Found.Version(version, location.toString());
    }

    /**
     * {@code resource} within the artifact at {@code location}, or null where it holds none:
     * a directory of classes, a jar file, or an archive a URL reaches inside of, such as a jar
     * nested in another.
     */
    private static @Nullable InputStream open(URL location, String resource)
            throws IOException, URISyntaxException {
        if ("file".equals(location.getProtocol())) {
            Path at = Path.of(location.toURI());
            if (Files.isDirectory(at)) {
                Path file = at.resolve(resource);
                return Files.isRegularFile(file) ? Files.newInputStream(file) : null;
            }
            try (ZipFile archive = new ZipFile(at.toFile())) {
                ZipEntry entry = archive.getEntry(resource);
                if (entry == null) {
                    return null;
                }
                try (InputStream in = archive.getInputStream(entry)) {
                    return new ByteArrayInputStream(in.readAllBytes());
                }
            }
        }
        String root = location.toString();
        if (!root.endsWith("/")) {
            throw new IOException("an archive at " + root + " cannot be read inside");
        }
        URLConnection connection = new URI(root + resource).toURL().openConnection();
        connection.setUseCaches(false);
        try {
            return connection.getInputStream();
        } catch (FileNotFoundException e) {
            return null;
        }
    }
}
