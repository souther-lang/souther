import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Holds a bundle for Maven Central to the reactor it is the release of:
 *
 * <pre>java bin/RequireCentralBundle.java &lt;reactor&gt; &lt;central-bundle.zip&gt;</pre>
 *
 * <p>{@code <reactor>} is the directory of the root pom the bundle was built from. The release
 * workflow gives it the tree it built; bin/publish-to-central.sh gives it the poms of the tag.
 *
 * <p>What the reactor publishes is a set of files, not of artifacts. Each module it lists whose pom
 * does not set {@code souther.publish.skip}, and the root pom, is one publication. What a
 * publication must hold is decided by its packaging alone ({@link Publication#required}): a
 * {@code pom} is its pom, and a {@code jar} is its pom, its jar, and the sources and Javadoc jars
 * Maven Central refuses a jar without. The bundle must hold every file every publication requires,
 * at the root pom's version.
 *
 * <p>Beside those it may hold a file named as an artifact of a publication under a classifier,
 * such as the jar of a module's tests, and the checksums of each file. That is held as a name: the
 * check does not ask whether the module attaches the file, which is the plugins' doing and not
 * written in one place a pom states. Nothing else: no file of another group, of
 * another version or another artifact, and no signature, which is the publisher's to make
 * (bin/publish-to-central.sh) and in the bundle would be one made by whatever built it.
 *
 * <p>The publications are read from the poms rather than from the bundle, so what the bundle lacks
 * is told apart from what the reactor publishes.
 */
public final class RequireCentralBundle {

    private static final String GROUP = "org/souther-lang/";

    private static final Set<String> CHECKSUMS = Set.of(".md5", ".sha1", ".sha256", ".sha512");

    /** One artifact the reactor publishes, and what its packaging makes it hold. */
    record Publication(String artifactId, String packaging) {

        /** The files a publication of this packaging must hold at {@code version}. */
        Set<String> required(String version) {
            String base = artifactId + "-" + version;
            return switch (packaging) {
                case "pom" -> Set.of(base + ".pom");
                case "jar" -> Set.of(base + ".pom", base + ".jar", base + "-sources.jar",
                        base + "-javadoc.jar");
                default -> throw new IllegalStateException(artifactId + " is packaged as `"
                        + packaging + "`, and what that publishes is not written down here");
            };
        }

        /**
         * Whether {@code file} is named as an artifact of this publication under a classifier:
         * {@code <artifactId>-<version>-<classifier>.<extension>}. It says the name is of that
         * shape, not that a module attaches it; which modules attach what is what the plugins
         * that ran decided, which no pom states in one place. The classifier is letters and digits
         * only, which is this repository's rule and not Maven's: every classifier it attaches
         * ({@code tests}, {@code sources}, {@code javadoc}) is one, and a classifier with a hyphen
         * or a dot could not be told from the version or the extension by its name.
         */
        boolean isClassified(String file, String version) {
            String base = artifactId + "-" + version + "-";
            int dot = file.lastIndexOf('.');
            return file.startsWith(base) && dot > base.length()
                    && file.substring(base.length(), dot).matches("[A-Za-z0-9]+");
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: java bin/RequireCentralBundle.java <reactor> <central-bundle.zip>");
            System.exit(2);
        }
        Path reactor = Path.of(args[0]);
        Element root = pom(reactor.resolve("pom.xml"));
        String version = text(root, "version");
        TreeMap<String, Publication> publications = new TreeMap<>();
        add(publications, root);
        for (Element module : children(element(root, "modules"), "module")) {
            Element pom = pom(reactor.resolve(module.getTextContent().trim()).resolve("pom.xml"));
            Element properties = element(pom, "properties");
            if (!"true".equals(properties == null ? null : text(properties, "souther.publish.skip"))) {
                add(publications, pom);
            }
        }

        TreeMap<String, Set<String>> held = new TreeMap<>();
        List<String> wrong = new ArrayList<>();
        try (ZipFile bundle = new ZipFile(args[1])) {
            for (Enumeration<? extends ZipEntry> all = bundle.entries(); all.hasMoreElements();) {
                ZipEntry entry = all.nextElement();
                if (!entry.isDirectory()) {
                    String name = entry.getName();
                    String[] parts = name.startsWith(GROUP)
                            ? name.substring(GROUP.length()).split("/") : new String[0];
                    if (parts.length != 3 || !parts[1].equals(version)) {
                        wrong.add(name + " is not <artifact>/" + version + "/<file> of " + GROUP);
                    } else {
                        held.computeIfAbsent(parts[0], _ -> new TreeSet<>()).add(parts[2]);
                    }
                }
            }
        }

        Set<String> foreign = new TreeSet<>(held.keySet());
        foreign.removeAll(publications.keySet());
        foreign.forEach(artifact -> wrong.add(artifact + " is not published by the reactor"));
        for (Publication publication : publications.values()) {
            Set<String> files = held.getOrDefault(publication.artifactId(), Set.of());
            Set<String> required = publication.required(version);
            for (String file : new TreeSet<>(required)) {
                if (!files.contains(file)) {
                    wrong.add(publication.artifactId() + " lacks " + file);
                }
            }
            for (String file : files) {
                String of = checksumOf(file);
                if (file.endsWith(".asc")) {
                    wrong.add(file + " is a signature, and the build signs nothing");
                } else if (of != null ? !files.contains(of)
                        : !required.contains(file) && !publication.isClassified(file, version)) {
                    wrong.add(file + " is none of what " + publication.artifactId() + " publishes");
                }
            }
        }
        if (!wrong.isEmpty()) {
            System.err.println(args[1] + " is not what " + reactor + " publishes at " + version + ":");
            wrong.forEach(line -> System.err.println("  " + line));
            System.exit(1);
        }
        System.out.println(args[1] + " holds what " + publications.keySet() + " publish at "
                + version + ", unsigned");
    }

    private static void add(Map<String, Publication> publications, Element pom) {
        String packaging = text(pom, "packaging");
        String artifactId = text(pom, "artifactId");
        publications.put(artifactId, new Publication(artifactId, packaging == null ? "jar" : packaging));
    }

    /** The file {@code file} is a checksum of, or null where it is none. */
    private static String checksumOf(String file) {
        for (String suffix : CHECKSUMS) {
            if (file.endsWith(suffix)) {
                return file.substring(0, file.length() - suffix.length());
            }
        }
        return null;
    }

    private static Element pom(Path file) throws Exception {
        if (!Files.isRegularFile(file)) {
            throw new IOException("no " + file);
        }
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(file.toFile()).getDocumentElement();
    }

    private static String text(Element parent, String name) {
        Element found = element(parent, name);
        return found == null ? null : found.getTextContent().trim();
    }

    private static Element element(Element parent, String name) {
        List<Element> found = children(parent, name);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> found = new ArrayList<>();
        if (parent == null) {
            return found;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getLocalName())) {
                found.add(element);
            }
        }
        return found;
    }
}
