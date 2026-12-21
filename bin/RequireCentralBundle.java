import java.io.IOException;
import java.io.InputStream;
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
import org.w3c.dom.NodeList;

/**
 * Holds a bundle for Maven Central to the reactor it is the release of:
 *
 * <pre>java bin/RequireCentralBundle.java &lt;reactor&gt; &lt;central-bundle.zip&gt; &lt;module&gt;...</pre>
 *
 * <p>{@code <reactor>} is the directory of the root pom the bundle was built from, and each
 * {@code <module>} the directory of a module of it, as bin/reactor.py read the reactor: the check
 * walks those modules and does not read the root's {@code <modules>} again, so it holds the bundle
 * to the reactor every release step read. bin/publish-to-central.sh gives it the poms of the tag,
 * or of the tree a rehearsal built.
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
 *
 * <p>Nothing a module that sets {@code souther.publish.skip} holds reaches a user of the bundle.
 * Its own files are none of what the reactor publishes, above. A published jar holds its module's
 * classes and no other module's, because no published module shades: a pom of the reactor that
 * names the shade plugin and is published is refused. And no published pom needs such a module
 * outside the tests: each pom the bundle carries is read, with the scope a dependency leaves out
 * taken from the root pom's {@code dependencyManagement}, and a dependency on one in any other
 * scope is refused.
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
        if (args.length < 2) {
            System.err.println("usage: java bin/RequireCentralBundle.java <reactor> <central-bundle.zip> <module>...");
            System.exit(2);
        }
        Checked checked = check(Path.of(args[0]), Path.of(args[1]), List.of(args).subList(2, args.length));
        if (!checked.wrong().isEmpty()) {
            System.err.println(args[1] + " is not what " + args[0] + " publishes at "
                    + checked.version() + ":");
            checked.wrong().forEach(line -> System.err.println("  " + line));
            System.exit(1);
        }
        System.out.println(args[1] + " holds what " + checked.publications() + " publish at "
                + checked.version() + ", unsigned");
    }

    /** What {@code reactor} publishes at {@code version}, and what is wrong with the bundle. */
    record Checked(String version, Set<String> publications, List<String> wrong) {}

    /**
     * Holds the bundle at {@code bundlePath} to {@code reactor}, whose modules are {@code modules};
     * empty {@code wrong} is a pass.
     */
    static Checked check(Path reactor, Path bundlePath, List<String> modules) throws Exception {
        Element root = pom(reactor.resolve("pom.xml"));
        String version = text(root, "version");
        TreeMap<String, Publication> publications = new TreeMap<>();
        Set<String> unpublished = new TreeSet<>();
        List<String> wrong = new ArrayList<>();
        add(publications, root);
        for (String module : modules) {
            Element pom = pom(reactor.resolve(module).resolve("pom.xml"));
            Element properties = element(pom, "properties");
            if (!"true".equals(properties == null ? null : text(properties, "souther.publish.skip"))) {
                add(publications, pom);
                if (shades(pom)) {
                    wrong.add(text(pom, "artifactId") + " is published and shades other classes"
                            + " into its jar, which could carry what no release does");
                }
            } else {
                unpublished.add(text(pom, "artifactId"));
            }
        }

        TreeMap<String, Set<String>> held = new TreeMap<>();
        try (ZipFile bundle = new ZipFile(bundlePath.toFile())) {
            wrong.addAll(needingWhatIsNotPublished(bundle, text(root, "artifactId"),
                    publications.keySet(), unpublished, version));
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
        return new Checked(version, publications.keySet(), wrong);
    }

    private static void add(Map<String, Publication> publications, Element pom) {
        String packaging = text(pom, "packaging");
        String artifactId = text(pom, "artifactId");
        publications.put(artifactId, new Publication(artifactId, packaging == null ? "jar" : packaging));
    }

    /**
     * What the poms in {@code bundle} make a user of them fetch that the reactor does not publish:
     * a dependency on one of its {@code unpublished} modules in any scope but {@code test}, which
     * a build depending on the publication resolves and Central cannot answer. Read from the poms
     * the bundle carries, the scope a dependency leaves out taken from the root pom's
     * {@code dependencyManagement}, as Maven takes it. A pom the bundle lacks is said elsewhere.
     *
     * <p>Read for the shape this reactor's poms have, and not a resolver of Maven's model: a
     * dependency is known by its artifactId, its scope is the one written on it or managed in the
     * root pom, and an imported BOM, a parent other than the root or a property standing for a
     * scope is not followed. What it cannot read errs toward refusal — a scope it cannot read is
     * not {@code test}, and an artifact of another group with a module's name is taken for the
     * module. Should the poms take a shape beyond this, the check reads the model Maven resolved
     * rather than growing a second one here.
     */
    private static List<String> needingWhatIsNotPublished(ZipFile bundle, String rootId,
            Set<String> published, Set<String> unpublished, String version) throws Exception {
        List<String> wrong = new ArrayList<>();
        Element root = carried(bundle, rootId, version);
        Map<String, String> managed = new TreeMap<>();
        if (root != null) {
            for (Element dependency : children(element(element(root, "dependencyManagement"),
                    "dependencies"), "dependency")) {
                String scope = text(dependency, "scope");
                managed.put(text(dependency, "artifactId"), scope == null ? "compile" : scope);
            }
        }
        for (String artifactId : published) {
            Element pom = carried(bundle, artifactId, version);
            if (pom == null) {
                continue;
            }
            for (Element dependency : children(element(pom, "dependencies"), "dependency")) {
                String needed = text(dependency, "artifactId");
                String scope = text(dependency, "scope");
                String effective = scope != null ? scope : managed.getOrDefault(needed, "compile");
                if (unpublished.contains(needed) && !"test".equals(effective)) {
                    wrong.add(artifactId + " depends on " + needed + " in " + effective
                            + " scope, and " + needed + " is not published");
                }
            }
        }
        return wrong;
    }

    /** The pom of {@code artifactId} at {@code version} as {@code bundle} carries it, or null. */
    private static Element carried(ZipFile bundle, String artifactId, String version)
            throws Exception {
        ZipEntry entry = bundle.getEntry(GROUP + artifactId + "/" + version + "/" + artifactId
                + "-" + version + ".pom");
        if (entry == null) {
            return null;
        }
        try (InputStream in = bundle.getInputStream(entry)) {
            return parse(in);
        }
    }

    /** Whether {@code pom} names the shade plugin anywhere, a profile's build included. */
    private static boolean shades(Element pom) {
        NodeList plugins = pom.getElementsByTagNameNS("*", "plugin");
        for (int i = 0; i < plugins.getLength(); i++) {
            if ("maven-shade-plugin".equals(text((Element) plugins.item(i), "artifactId"))) {
                return true;
            }
        }
        return false;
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
        try (InputStream in = Files.newInputStream(file)) {
            return parse(in);
        }
    }

    private static Element parse(InputStream in) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(in).getDocumentElement();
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
