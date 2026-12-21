package souther.test;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every module {@link ShippedNowhere} names sets {@code souther.publish.skip}, the property
 * {@code bin/RequireCentralBundle.java} reads off the reactor: a module that sets it has no file in
 * the bundle, no published pom needs it outside the tests, and no published module shades. With
 * that check run on the bundle each release builds, this is what holds Maven Central to the list,
 * as the shaded jars are held to it where they are built.
 */
class WhatShipsNowhereIsPublishedNowhereTest {

    @Test
    void everyModuleThatShipsNowhereIsKeptOutOfTheCentralBundle() throws Exception {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        List<String> published = new ArrayList<>();
        for (String module : ShippedNowhere.MODULES) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Element pom = factory.newDocumentBuilder()
                    .parse(root.resolve(module).resolve("pom.xml").toFile()).getDocumentElement();
            if (!"true".equals(property(pom, "souther.publish.skip"))) {
                published.add(module);
            }
        }

        assertEquals(List.of(), published, "set souther.publish.skip to true in each");
    }

    /** The text of {@code name} among the pom's own {@code properties}, or null. */
    private static String property(Element pom, String name) {
        for (Element properties : children(pom, "properties")) {
            for (Element property : children(properties, name)) {
                return property.getTextContent().trim();
            }
        }
        return null;
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> found = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getLocalName())) {
                found.add(element);
            }
        }
        return found;
    }
}
