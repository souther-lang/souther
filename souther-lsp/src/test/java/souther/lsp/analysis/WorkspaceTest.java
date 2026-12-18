package souther.lsp.analysis;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class WorkspaceTest {

    @Test
    void snapshotScansRootForSoutherSources() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path a = dir.resolve("a.sou");
        Files.writeString(a, "module a exposing ( N )\ndata N = { v: Int }\n");
        Files.writeString(dir.resolve("readme.md"), "not souther");

        Workspace ws = new Workspace();
        ws.setRoots(List.of(dir.toUri().toString()));
        ModuleGraph graph = ws.snapshot(Map.of());

        assertEquals(1, graph.uris().size(), "only the .sou file is picked up");
        assertTrue(graph.text(a.toUri().toString()).contains("data N"));
    }

    @Test
    void aSourceThatIsALinkToAFileElsewhereIsNotRead() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path elsewhere = Files.writeString(Files.createTempFile("secret", ".txt"), "top secret");
        Path link = dir.resolve("link.sou");
        Files.createSymbolicLink(link, elsewhere);

        Workspace ws = new Workspace();
        ws.setRoots(List.of(dir.toUri().toString()));

        assertEquals(0, ws.snapshot(Map.of()).uris().size(), "a link is not followed out of the workspace");
    }

    @Test
    void aDirectoryTheEditorCannotOpenLeavesTheRestOfTheWorkspaceToBeRead() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path a = dir.resolve("a.sou");
        Files.writeString(a, "module a\ndata N = { v: Int }\n");
        Path closed = Files.createDirectories(dir.resolve("private"));
        Files.writeString(closed.resolve("hidden.sou"), "module hidden\n");
        Set<PosixFilePermission> had;
        try {
            had = Files.getPosixFilePermissions(closed);
        } catch (UnsupportedOperationException e) {
            assumeTrue(false, "permissions cannot be taken away here: " + e);
            return;
        }
        Files.setPosixFilePermissions(closed, Set.of());
        try {
            assumeFalse(Files.isReadable(closed), "this process reads a directory with no permissions");
            Workspace ws = new Workspace();
            ws.setRoots(List.of(dir.toUri().toString()));

            // An editor is open on a workspace that is somebody's repository: what it can read is
            // analysed, where a compile would refuse the whole tree.
            assertEquals(Set.of(a.toUri().toString()), Set.copyOf(ws.snapshot(Map.of()).uris()));
        } finally {
            Files.setPosixFilePermissions(closed, had);
        }
    }

    @Test
    void snapshotFindsSourcesInNestedDirectories() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path nested = Files.createDirectories(dir.resolve("src/main/souther"));
        Path a = nested.resolve("a.sou");
        Files.writeString(a, "module a\ndata N = { v: Int }\n");

        Workspace ws = new Workspace();
        ws.setRoots(List.of(dir.toUri().toString()));

        assertEquals(1, ws.snapshot(Map.of()).uris().size());
    }

    @Test
    void snapshotReusesTheDiskScanUntilAWatchedChangeInvalidatesIt() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path a = dir.resolve("a.sou");
        Files.writeString(a, "module a\ndata N = { v: Int }\n");
        String uri = a.toUri().toString();

        Workspace ws = new Workspace();
        ws.setRoots(List.of(dir.toUri().toString()));
        ws.snapshot(Map.of());   // first snapshot reads disk

        Files.writeString(a, "module a\ndata N = { v: String }\n");   // changed on disk, not announced
        assertTrue(ws.snapshot(Map.of()).text(uri).contains("Int"),
                "the cached disk scan is reused across snapshots — no re-read per keystroke");

        ws.markChanged();   // workspace/didChangeWatchedFiles
        assertTrue(ws.snapshot(Map.of()).text(uri).contains("String"),
                "after a watched-file change the next snapshot re-reads disk");
    }

    @Test
    void aFolderAddedAfterStartupIsReadAndARemovedOneIsNot() throws Exception {
        Path first = Files.createTempDirectory("ws");
        Path second = Files.createTempDirectory("ws");
        Path a = first.resolve("a.sou");
        Path b = second.resolve("b.sou");
        Files.writeString(a, "module a\ndata A = { v: Int }\n");
        Files.writeString(b, "module b\ndata B = { v: Int }\n");

        Workspace ws = new Workspace();
        ws.setRoots(List.of(first.toUri().toString()));
        assertEquals(Set.of(a.toUri().toString()), Set.copyOf(ws.snapshot(Map.of()).uris()));

        assertTrue(ws.changeRoots(List.of(second.toUri().toString()),
                List.of(first.toUri().toString())), "one folder left and another joined");
        assertEquals(Set.of(b.toUri().toString()), Set.copyOf(ws.snapshot(Map.of()).uris()),
                "the scan is of the roots as they are now");
    }

    @Test
    void aChangeThatLeavesTheRootsAsTheyWereKeepsTheScan() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path a = dir.resolve("a.sou");
        Files.writeString(a, "module a\ndata N = { v: Int }\n");
        String root = dir.toUri().toString();

        Workspace ws = new Workspace();
        ws.setRoots(List.of(root));
        ws.snapshot(Map.of());
        Files.writeString(a, "module a\ndata N = { v: String }\n");   // not announced

        assertFalse(ws.changeRoots(List.of(root), List.of(root)),
                "a folder named as leaving and joining is still a root");
        assertFalse(ws.changeRoots(List.of(root), List.of()), "a root added twice is one root");
        assertTrue(ws.snapshot(Map.of()).text(a.toUri().toString()).contains("Int"),
                "the roots did not change, so neither did what the scan describes");
    }

    @Test
    void anOpenBufferStaysAfterItsFolderLeaves() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path a = dir.resolve("a.sou");
        Files.writeString(a, "module a\ndata N = { v: Int }\n");
        String uri = a.toUri().toString();

        Workspace ws = new Workspace();
        ws.setRoots(List.of(dir.toUri().toString()));
        ws.changeRoots(List.of(), List.of(dir.toUri().toString()));

        assertEquals(List.of(uri), List.copyOf(
                ws.snapshot(Map.of(uri, "module a\ndata N = { v: Int }\n")).uris()),
                "what the editor has open is analysed wherever it is");
    }

    /** What the client is asked to watch, as the protocol's glob text: the sources and nothing else. */
    @Test
    void theSourcesAreWhatIsWatched() {
        assertEquals("**/*.sou", Workspace.sourceGlob());
    }

    @Test
    void anOpenBufferOverlaysTheOnDiskText() throws Exception {
        Path dir = Files.createTempDirectory("ws");
        Path a = dir.resolve("a.sou");
        Files.writeString(a, "module a\ndata N = { v: Int }\n");
        String uri = a.toUri().toString();

        Workspace ws = new Workspace();
        ws.setRoots(List.of(dir.toUri().toString()));
        ModuleGraph graph = ws.snapshot(Map.of(uri, "module a\ndata N = { v: String }\n"));

        assertTrue(graph.text(uri).contains("String"), "the unsaved buffer wins over disk");
    }
}
