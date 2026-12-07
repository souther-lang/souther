package souther.compiler.jvm;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.constant.ClassDesc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Each library generated code names a class of, other than the JDK, and the packages it names
 * them in ({@code [#generated-classes-run-on-their-compilers-runtime]}).
 *
 * <p>A class is a library's by its package, matched whole: a package is of one artifact, so a
 * package a library has is not a module's ({@code [#no-module-is-in-a-package-of-a-library]}),
 * and a package under one of its packages is no package of it. What each artifact holds is read
 * off the artifact itself by the test that holds this table to the classes the compiler emits.
 *
 * <p>A library is pinned to a version, the one this compiler was built against, or is the host's:
 * a representation the host hands in — a JSON tree — whose version the host chooses and which
 * generated code reads only through Raoh, which is pinned. A jOOQ record is read through Raoh
 * alone, so generated code names no class of jOOQ.
 */
public enum Library {

    RUNTIME("org.souther-lang", "souther-runtime", true,
            "souther.exact", "souther.runtime", "souther.runtime.meta", "souther.temporal"),
    RAOH("net.unit8.raoh", "raoh", true, "net.unit8.raoh", "net.unit8.raoh.decode",
            "net.unit8.raoh.decode.builtin", "net.unit8.raoh.decode.combinator",
            "net.unit8.raoh.decode.map", "net.unit8.raoh.encode"),
    RAOH_JSON("net.unit8.raoh", "raoh-json", true, "net.unit8.raoh.json"),
    RAOH_JOOQ("net.unit8.raoh", "raoh-jooq", true, "net.unit8.raoh.jooq"),
    JACKSON("tools.jackson.core", "jackson-databind", false, "tools.jackson.databind",
            "tools.jackson.databind.node");

    private final String groupId;
    private final String artifactId;
    private final boolean pinned;
    private final List<String> packages;

    Library(String groupId, String artifactId, boolean pinned, String... packages) {
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.pinned = pinned;
        this.packages = List.of(packages);
    }

    public String groupId() {
        return groupId;
    }

    public String artifactId() {
        return artifactId;
    }

    /** Whether generated code is pinned to the version this compiler was built against. */
    public boolean pinned() {
        return pinned;
    }

    /** The packages generated code names a class of this library in, dotted. */
    public List<String> packages() {
        return packages;
    }

    /** The version generated code is pinned to, as this compiler's build wrote it. */
    public String version() {
        String version = Versions.SAID.getProperty(groupId + ":" + artifactId);
        if (!pinned || version == null || version.isEmpty() || version.startsWith("${")) {
            throw new IllegalStateException("the compiler was built saying no version of "
                    + groupId + ":" + artifactId);
        }
        return version;
    }

    /** The library whose package {@code dotted} is, if one is. */
    public static Optional<Library> ofPackage(String dotted) {
        return Optional.ofNullable(ByPackage.OF.get(dotted));
    }

    /** The library {@code cls} is a class of, if it is one's. */
    public static Optional<Library> of(ClassDesc cls) {
        return ofPackage(cls.packageName());
    }

    private static final class ByPackage {

        static final Map<String, Library> OF = byPackage();

        private static Map<String, Library> byPackage() {
            Map<String, Library> out = new HashMap<>();
            for (Library each : values()) {
                for (String in : each.packages) {
                    if (out.put(in, each) != null) {
                        throw new IllegalStateException("the package " + in + " is of one artifact");
                    }
                }
            }
            return Map.copyOf(out);
        }
    }

    private static final class Versions {

        static final Properties SAID = read();

        private static Properties read() {
            Properties out = new Properties();
            try (InputStream in = Library.class.getResourceAsStream("libraries.properties")) {
                if (in == null) {
                    throw new IllegalStateException("the compiler carries no libraries.properties;"
                            + " its build writes one beside this class");
                }
                out.load(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return out;
        }
    }
}
