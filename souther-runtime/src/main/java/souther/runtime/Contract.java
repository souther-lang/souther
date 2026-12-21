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
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.jspecify.annotations.Nullable;

/**
 * What generated classes ask of the libraries they run on before they begin a computation
 * ({@code [#generated-classes-run-on-their-compilers-runtime]}): each one the version they were
 * generated for, and no other.
 *
 * <p>A generated class says what it depends on, and this only checks what it is told: which
 * libraries a class needs, and which of their classes it names, is the class's own to say. This
 * runtime is asked of itself the way any library is, and knows nothing of any other.
 *
 * <p>Every class named is found as the asking class's own code would find it, and its version is
 * read from the artifact it was loaded from — where its code source is — and not looked up by name
 * on the class path, which finds the first copy of a file and not the one beside the class that
 * runs. What is read there is the {@code pom.properties} the artifact carries about itself, at the
 * path of that artifact's group and id: an archive that holds several artifacts, such as a shaded
 * jar, holds one of these for each, and nothing else in it speaks for one of them. A version that
 * cannot be read, a class that is not there, or metadata that names another artifact is refused
 * as a version that differs is: a check that let through what it could not tell would not be one.
 * This tells a mismatched library from the right one; it proves nothing about where either came
 * from.
 */
public final class Contract {

    private Contract() {}

    /**
     * What the artifact each loaded class came from was found to say, by the artifact asked of it.
     * Kept by the class itself, which is what was checked: a class of another loader is asked
     * again, even from a file at the same path, and what is kept goes with its loader.
     */
    private static final ClassValue<ConcurrentMap<String, Found>> FOUND = new ClassValue<>() {
        @Override
        protected ConcurrentMap<String, Found> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    /**
     * Refuses to go on unless every one of {@code classes}, found as {@code asking} finds them,
     * was loaded from {@code groupId:artifactId} at {@code version}.
     */
    public static void require(Class<?> asking, String groupId, String artifactId, String version,
                               String... classes) {
        String library = groupId + ":" + artifactId;
        for (String each : classes) {
            switch (found(asking, each, groupId, artifactId)) {
                case Found.Version v -> {
                    if (!v.version().equals(version)) {
                        throw IncompatibleLibraryError.mismatch(library, version, v.version(),
                                v.from());
                    }
                }
                case Found.Undetermined u ->
                        throw IncompatibleLibraryError.undetermined(library, version, u.reason());
            }
        }
    }

    /** What an artifact says it is. */
    private sealed interface Found {

        /** It says it is {@code version}, read at {@code from}. */
        record Version(String version, String from) implements Found {}

        /** It says nothing that can be held to, for {@code reason}. */
        record Undetermined(String reason) implements Found {}
    }

    /** What the artifact the class {@code named}, as {@code asking} finds it, was loaded from says. */
    private static Found found(Class<?> asking, String named, String groupId, String artifactId) {
        Class<?> loaded;
        try {
            loaded = Class.forName(named, false, asking.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return new Found.Undetermined(named + " is not found where " + asking.getName()
                    + " finds its classes");
        }
        return FOUND.get(loaded).computeIfAbsent(groupId + ":" + artifactId,
                _ -> read(loaded, groupId, artifactId));
    }

    /** What the artifact {@code loaded} came from says {@code groupId:artifactId} is. */
    private static Found read(Class<?> loaded, String groupId, String artifactId) {
        CodeSource source = loaded.getProtectionDomain().getCodeSource();
        URL location = source == null ? null : source.getLocation();
        if (location == null) {
            return new Found.Undetermined(loaded.getName() + " was loaded from no location");
        }
        Properties said = new Properties();
        String metadata = "META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties";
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
