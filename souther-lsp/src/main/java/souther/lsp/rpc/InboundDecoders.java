package souther.lsp.rpc;

import net.unit8.raoh.Ok;
import net.unit8.raoh.Result;
import net.unit8.raoh.decode.Decoder;
import souther.lsp.protocol.Position;
import souther.lsp.protocol.Range;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static net.unit8.raoh.json.JsonDecoders.combine;
import static net.unit8.raoh.json.JsonDecoders.field;
import static net.unit8.raoh.json.JsonDecoders.flat;
import static net.unit8.raoh.json.JsonDecoders.int_;
import static net.unit8.raoh.json.JsonDecoders.list;
import static net.unit8.raoh.json.JsonDecoders.string;

/**
 * Raoh decoders for the inbound LSP payloads. This is where the language server dogfoods Raoh: each
 * client message is validated and shaped by a declarative decoder over the Jackson JSON tree, rather
 * than by ad-hoc {@code node.get(...)} navigation.
 *
 * <p>{@code field(...)} answers a {@code CombinePart} rather than a {@code Decoder}: what field a
 * component consumes is part of a schema, and a plain decoder wrapper would erase it. So a part used
 * as a decoder in its own right — read on its own, or nested inside another field — says
 * {@code asDecoder()}, and a decoder that reads the whole input as one component of a combine says
 * {@code flat(...)}.
 */
public final class InboundDecoders {

    private InboundDecoders() {
    }

    /**
     * A {@code uri}, as this server writes the one of a file: the URI of the path it names
     * ({@link Path#toUri}), which is what the files read from disk are held by. A client writes a
     * file's URI its own way ({@code ws%402} for {@code ws@2}, {@code c%3A} for {@code C:}), and
     * a file must be one document whoever wrote its URI. Any other URI is kept as written.
     */
    private static final Decoder<JsonNode, String> URI_OF_A_FILE =
            string().map(InboundDecoders::asThisServerWritesIt);

    private static String asThisServerWritesIt(String uri) {
        try {
            URI parsed = new URI(uri);
            return "file".equals(parsed.getScheme()) ? Path.of(parsed).toUri().toString() : uri;
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException notAPath) {
            return uri;
        }
    }

    /** {@code { textDocument: { uri, text } }} */
    public static final Decoder<JsonNode, Params.DidOpen> DID_OPEN =
            field("textDocument",
                    combine(field("uri", URI_OF_A_FILE), field("text", string())).map(Params.DidOpen::new))
                    .asDecoder();

    /** {@code { textDocument: { uri }, contentChanges: [ { text }, ... ] }} — full sync, so the last
     * change carries the whole document. */
    public static final Decoder<JsonNode, Params.DidChange> DID_CHANGE =
            combine(field("textDocument", field("uri", URI_OF_A_FILE).asDecoder()),
                    field("contentChanges", list(field("text", string()).asDecoder())))
                    .map((uri, texts) -> new Params.DidChange(uri, texts.get(texts.size() - 1)));

    /** {@code { changes: [ { uri, type }, ... ] }} — which way a file changed is not read. */
    public static final Decoder<JsonNode, Params.WatchedFiles> WATCHED_FILES =
            field("changes", list(field("uri", URI_OF_A_FILE).asDecoder())).asDecoder()
                    .map(Params.WatchedFiles::new);

    /** {@code [ { uri, name }, ... ]} — the name is the client's label for a folder and not read. */
    private static final Decoder<JsonNode, List<String>> FOLDER_URIS =
            list(field("uri", URI_OF_A_FILE).asDecoder());

    /** {@code { event: { added: [ { uri, name } ], removed: [ { uri, name } ] } }} */
    public static final Decoder<JsonNode, Params.WorkspaceFoldersChange> WORKSPACE_FOLDERS_CHANGE =
            field("event", combine(field("added", FOLDER_URIS), field("removed", FOLDER_URIS))
                    .map(Params.WorkspaceFoldersChange::new))
                    .asDecoder();

    /** {@code { textDocument: { uri } }} */
    public static final Decoder<JsonNode, Params.DocRef> DOC_REF =
            field("textDocument", field("uri", URI_OF_A_FILE).asDecoder()).asDecoder().map(Params.DocRef::new);

    /** A {@code { line, character }} position object. */
    private static final Decoder<JsonNode, Position> POSITION =
            combine(field("line", int_()), field("character", int_())).map(Position::new);

    /** {@code { textDocument: { uri }, position: { line, character } }} */
    public static final Decoder<JsonNode, Params.PositionParams> POSITION_PARAMS =
            combine(field("textDocument", field("uri", URI_OF_A_FILE).asDecoder()), field("position", POSITION))
                    .map(Params.PositionParams::new);

    /** {@code { query }} */
    public static final Decoder<JsonNode, Params.Query> QUERY =
            field("query", string()).asDecoder().map(Params.Query::new);

    /** {@code { textDocument: { uri }, positions: [ { line, character }, ... ] }} */
    public static final Decoder<JsonNode, Params.PositionsParams> POSITIONS_PARAMS =
            combine(field("textDocument", field("uri", URI_OF_A_FILE).asDecoder()),
                    field("positions", list(POSITION)))
                    .map(Params.PositionsParams::new);

    /** {@code { textDocument: { uri }, position: { line, character }, newName }} */
    public static final Decoder<JsonNode, Params.RenameParams> RENAME =
            combine(flat(POSITION_PARAMS), field("newName", string()))
                    .map((pos, newName) ->
                            new Params.RenameParams(pos.uri(), pos.position(), newName));

    /** {@code { textDocument: { uri }, range: { start, end } }} — the codeAction context is ignored. */
    public static final Decoder<JsonNode, Params.RangeParams> DOC_RANGE =
            combine(field("textDocument", field("uri", URI_OF_A_FILE).asDecoder()),
                    field("range", combine(field("start", POSITION), field("end", POSITION)).map(Range::new)))
                    .map(Params.RangeParams::new);

    /** Decodes {@code node} with {@code decoder}, or empty on any validation failure — a malformed
     * request is dropped rather than crashing the server. */
    public static <T> Optional<T> decode(Decoder<JsonNode, T> decoder, JsonNode node) {
        if (node == null) {
            return Optional.empty();
        }
        Result<T> result = decoder.decode(node);
        if (result instanceof Ok<T> ok) {
            return Optional.of(ok.value());
        }
        return Optional.empty();
    }
}
