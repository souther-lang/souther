package souther.compiler.doc;

import org.junit.jupiter.api.Test;
import souther.compiler.jvm.Library;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The Gradle block the command reference shows is the one `init` writes, and `init` names the
 * Souther that runs it. The reference ships inside that Souther, so the version it shows is the
 * one this build is, as the generated code's runtime is pinned to it.
 */
class TheCommandReferenceNamesTheSoutherThatShipsItTest {

    private static final String DOC = "/META-INF/souther-docs/cli/commands.md";
    private static final Pattern SOUTHER_VERSION = Pattern.compile("southerVersion = \"([^\"]*)\"");

    @Test
    void theGradleBlockNamesThisBuildsVersion() throws IOException {
        String text;
        try (InputStream in = LibraryDocs.class.getResourceAsStream(DOC)) {
            assertNotNull(in, "the shipped documentation is not on the classpath: " + DOC);
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher m = SOUTHER_VERSION.matcher(text);
        List<String> named = m.results().map(r -> r.group(1)).toList();
        assertEquals(List.of(Library.RUNTIME.version()), named);
    }
}
