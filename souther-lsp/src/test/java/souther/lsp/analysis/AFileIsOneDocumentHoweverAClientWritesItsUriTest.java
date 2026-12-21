package souther.lsp.analysis;

import org.junit.jupiter.api.Test;
import souther.lsp.protocol.DocumentUri;
import souther.lsp.rpc.InboundDecoders;
import souther.lsp.rpc.Params;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A file the editor has open and the same file read from disk are one document, however the client
 * writes the file's URI. VS Code writes {@code ws%402} where the path says {@code ws@2}, as
 * vscode-uri's {@code URI.file} does, and {@code Path.toUri} writes it as it is: the disk is read
 * and the client is heard through {@link DocumentUri}, so the two are one file, and the open buffer
 * is the text of it.
 */
class AFileIsOneDocumentHoweverAClientWritesItsUriTest {

    @Test
    void anOpenBufferUnderAUriWrittenAnotherWayIsTheFileOnDisk() throws Exception {
        Path root = Files.createDirectories(
                Files.createTempDirectory("uri").resolve("ws@2").resolve("C++ (copy)"));
        Path file = Files.writeString(root.resolve("a.sou"), "module a\ndata N = { v: Int }\n");
        String asVsCodeWritesIt = asVsCodeWrites(file);
        String unsaved = "module a\ndata N = { v: String }\n";
        JsonNode didOpen = JsonMapper.builder().build().valueToTree(Map.of("textDocument",
                Map.of("uri", asVsCodeWritesIt, "text", unsaved)));
        Params.DidOpen opened = InboundDecoders.decode(InboundDecoders.DID_OPEN, didOpen).orElseThrow();
        Workspace workspace = new Workspace();
        workspace.setRoots(List.of(root.toUri().toString()));

        ModuleGraph graph = workspace.snapshot(Map.of(opened.uri(), opened.text()));

        assertEquals(List.of(DocumentUri.of(file)), List.copyOf(graph.uris()));
        assertEquals(unsaved, graph.text(DocumentUri.of(file)));
    }

    /**
     * The URI vscode-uri's {@code URI.file} writes for {@code file}, from the one {@link Path#toUri}
     * writes on this machine: the same path, with {@code @ + ( )} escaped as well, and a drive
     * written {@code /c%3A/} where Windows has one.
     */
    private static String asVsCodeWrites(Path file) {
        String path = file.toUri().getRawPath().replace("@", "%40").replace("+", "%2B")
                .replace("(", "%28").replace(")", "%29");
        if (path.length() > 3 && path.charAt(2) == ':' && path.charAt(3) == '/') {
            path = "/" + Character.toLowerCase(path.charAt(1)) + "%3A" + path.substring(3);
        }
        return "file://" + path;
    }
}
