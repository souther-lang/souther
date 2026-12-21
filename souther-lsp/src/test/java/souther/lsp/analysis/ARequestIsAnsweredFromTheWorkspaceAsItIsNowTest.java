package souther.lsp.analysis;

import org.junit.jupiter.api.Test;
import souther.lsp.protocol.CompletionItem;
import souther.lsp.protocol.Position;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A request between a change to the workspace and the next diagnose is answered from the workspace
 * as it now is.
 *
 * <p>The server answers a request that is waiting before it diagnoses, on purpose, so there is
 * such a gap after every change. What a request compiles against is then the workspace's sources as
 * they are after the change, and not the ones the last diagnose read: those are a workspace that no
 * longer exists.
 */
class ARequestIsAnsweredFromTheWorkspaceAsItIsNowTest {

    private static final String LIB = """
            module lib.rule exposing ( double )

            let double (n: Int): Int = n * 2
            """;

    private static final String APP = """
            module app
            import lib.rule

            let twice (n: Int): Int = lib.rule.
            """;

    private static final String APP_URI = "file:///app.sou";

    @Test
    void aFolderAddedWithItsSourcesIsReadByTheNextRequest() throws Exception {
        Path without = Files.createTempDirectory("ws");
        Path with = Files.createTempDirectory("ws");
        Files.writeString(with.resolve("rule.sou"), LIB);
        Map<String, String> open = Map.of(APP_URI, APP);

        Workspace workspace = new Workspace();
        workspace.setRoots(List.of(without.toUri().toString()));
        Analyzer analyzer = new Analyzer();
        analyzer.diagnostics(workspace.snapshot(open));   // the compile is made without the library

        workspace.changeRoots(List.of(with.toUri().toString()), List.of(without.toUri().toString()));
        int line = (int) APP.lines().takeWhile(l -> !l.startsWith("let twice")).count();
        List<String> offered = analyzer.completions(APP_URI,
                        new Position(line, APP.lines().toList().get(line).length()),
                        workspace.snapshot(open)).stream()
                .map(CompletionItem::label).toList();

        assertTrue(offered.contains("double"),
                "the module the added folder holds is what a dot after its name offers: " + offered);
    }
}
