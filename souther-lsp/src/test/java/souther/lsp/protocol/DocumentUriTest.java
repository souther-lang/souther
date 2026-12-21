package souther.lsp.protocol;

import org.junit.jupiter.api.Test;

import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Two ways of writing one file's URI are one document, a URI already written so is left as it is,
 * and nothing that may be two files is taken for one. Asked of URIs alone: nothing is read.
 */
class DocumentUriTest {

    /** A path under a root of this machine: a drive's, where it has drives. Nothing is there. */
    private static final Path FILE = FileSystems.getDefault().getRootDirectories().iterator().next()
            .resolve("ws@2").resolve("C++ (copy)").resolve("a.sou");

    @Test
    void aUriWrittenWithItsEscapesIsTheDocumentThePathIs() {
        String asVsCodeWritesIt = DocumentUri.of(FILE).replace("@", "%40").replace("+", "%2B")
                .replace("(", "%28").replace(")", "%29");

        assertEquals(DocumentUri.of(FILE), DocumentUri.canonical(asVsCodeWritesIt));
    }

    /**
     * Windows takes {@code C:} and {@code c:} for one drive, and {@code Path.toUri} writes the
     * letter as the path had it. Where this machine has no drives, {@code /C:/} is a directory
     * named {@code C:}, and it is not {@code /c:/}.
     */
    @Test
    void aDriveIsOneDocumentInEitherCaseAndADirectoryIsNot() {
        String upper = DocumentUri.canonical("file:///C:/ws/a.sou");
        String lower = DocumentUri.canonical("file:///c%3A/ws/a.sou");

        if (FILE.getRoot().toString().contains(":")) {
            assertEquals(upper, lower);
        } else {
            assertNotEquals(upper, lower);
            assertEquals("file:///C:/ws/a.sou", upper);
        }
    }

    /** What a drive is, answered on any machine: the letter in one case, and nothing else folded. */
    @Test
    void aDrivesLetterIsWrittenInOneCaseAndTheRestAsItIs() {
        assertEquals("file:///c:/Ws/A.sou", DocumentUri.written("file:///C:/Ws/A.sou", "C:\\"));
        assertEquals("file:///c:/Ws/A.sou", DocumentUri.written("file:///c:/Ws/A.sou", "c:\\"));
        assertEquals("file:///C:/Ws/A.sou", DocumentUri.written("file:///C:/Ws/A.sou", "/"));
        assertEquals("file://server/share/A.sou",
                DocumentUri.written("file://server/share/A.sou", "\\\\server\\share\\"));
    }

    @Test
    void whatItAnswersItAnswersAgain() {
        for (String uri : List.of(DocumentUri.of(FILE), "file:///C:/ws/a.sou", "file:///c%3A/ws%402/a.sou",
                "untitled:Untitled-1")) {
            String once = DocumentUri.canonical(uri);

            assertEquals(once, DocumentUri.canonical(once), uri);
        }
    }

    @Test
    void aUriOfAnythingButAFileIsKeptAsWritten() {
        for (String uri : List.of("untitled:Untitled-1", "git:/ws/a.sou?%7B%7D", "not a uri")) {
            assertEquals(uri, DocumentUri.canonical(uri));
        }
    }
}
