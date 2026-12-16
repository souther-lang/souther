import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Holds the bundle a {@code -Prelease} build wrote for Maven Central to the reactor that wrote it.
 * Run from the repository root, at the commit that was built:
 *
 * <pre>java bin/RequireCentralBundle.java target/central-publishing/central-bundle.zip</pre>
 *
 * <p>The bundle holds every artifact the reactor publishes, the root pom and each module whose pom
 * does not set {@code souther.publish.skip}, and nothing else; each at the version the root pom
 * holds and nowhere else, with its pom. Nothing in it is signed: the signature is the publisher's,
 * made by bin/publish-to-central.sh, and a signature in the bundle would be one made by whatever
 * built it.
 *
 * <p>The modules are read from the poms rather than from the build, so a publishing plugin that
 * left one out, or a module that stopped saying it is not published, is told apart from the
 * reactor as written.
 */
public final class RequireCentralBundle {

    private static final String GROUP = "org/souther-lang/";

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("usage: java bin/RequireCentralBundle.java <central-bundle.zip>");
            System.exit(2);
        }
        Element root = pom(Path.of("pom.xml"));
        String version = child(root, "version");
        Set<String> expected = new TreeSet<>();
        expected.add(child(root, "artifactId"));
        for (Element module : children(element(root, "modules"), "module")) {
            Element pom = pom(Path.of(module.getTextContent().trim(), "pom.xml"));
            Element properties = element(pom, "properties");
            String skip = properties == null ? null : child(properties, "souther.publish.skip");
            if (!"true".equals(skip)) {
                expected.add(child(pom, "artifactId"));
            }
        }

        List<String> wrong = new ArrayList<>();
        TreeMap<String, Set<String>> versions = new TreeMap<>();
        Set<String> poms = new TreeSet<>();
        try (ZipFile bundle = new ZipFile(args[0])) {
            for (Enumeration<? extends ZipEntry> all = bundle.entries(); all.hasMoreElements();) {
                ZipEntry entry = all.nextElement();
                String name = entry.getName();
                if (entry.isDirectory()) {
                    continue;
                }
                if (!name.startsWith(GROUP)) {
                    wrong.add(name + " is not of " + GROUP);
                    continue;
                }
                if (name.endsWith(".asc")) {
                    wrong.add(name + " is a signature, and the build signs nothing");
                }
                String[] parts = name.substring(GROUP.length()).split("/");
                if (parts.length != 3) {
                    wrong.add(name + " is not <artifact>/<version>/<file>");
                    continue;
                }
                versions.computeIfAbsent(parts[0], _ -> new TreeSet<>()).add(parts[1]);
                if (parts[2].equals(parts[0] + "-" + parts[1] + ".pom")) {
                    poms.add(parts[0]);
                }
            }
        }
        if (!versions.keySet().equals(expected)) {
            Set<String> missing = new TreeSet<>(expected);
            missing.removeAll(versions.keySet());
            Set<String> extra = new TreeSet<>(versions.keySet());
            extra.removeAll(expected);
            wrong.add("the reactor publishes " + expected + "; the bundle lacks " + missing
                    + " and holds " + extra + " besides");
        }
        versions.forEach((artifact, held) -> {
            if (!held.equals(Set.of(version))) {
                wrong.add(artifact + " is at " + held + " rather than " + version);
            }
            if (!poms.contains(artifact)) {
                wrong.add(artifact + " has no pom");
            }
        });
        if (!wrong.isEmpty()) {
            System.err.println(args[0] + " is not what the reactor publishes at " + version + ":");
            wrong.forEach(line -> System.err.println("  " + line));
            System.exit(1);
        }
        System.out.println(args[0] + " holds " + expected + " at " + version + ", unsigned");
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

    private static String child(Element parent, String name) {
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
