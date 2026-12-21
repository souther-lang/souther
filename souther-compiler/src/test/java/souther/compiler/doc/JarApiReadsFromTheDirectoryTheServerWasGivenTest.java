package souther.compiler.doc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code jar_api} reads under the directory the server was given, and reads a relative class path
 * entry from it, and not from the directory the JVM happens to run in.
 */
class JarApiReadsFromTheDirectoryTheServerWasGivenTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void aRelativeClassPathEntryIsReadFromTheDirectoryTheServerWasGiven(@TempDir Path workspace)
            throws IOException {
        Path source = Files.writeString(workspace.resolve("Here.java"), """
                package acme;

                public final class Here {
                    public static final String WHERE = "in the workspace";
                }
                """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null,
                OutputStream.nullOutputStream(), OutputStream.nullOutputStream(), "-proc:none",
                "-d", workspace.resolve("classes").toString(), source.toString()));
        ObjectNode request = JSON.createObjectNode();
        request.put("jsonrpc", "2.0");
        request.put("id", 1);
        request.put("method", "tools/call");
        ObjectNode params = request.putObject("params");
        params.put("name", "jar_api");
        ObjectNode arguments = params.putObject("arguments");
        arguments.put("name", "acme.Here");
        arguments.put("classpath", "classes");
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        McpServer.serve(new ByteArrayInputStream(
                        (JSON.writeValueAsString(request) + "\n").getBytes(StandardCharsets.UTF_8)),
                out, workspace, "");

        JsonNode result = JSON.readTree(out.toString(StandardCharsets.UTF_8)).get("result");
        String text = result.get("content").get(0).get("text").asString();
        assertTrue(text.contains("in the workspace"), text);
    }
}
