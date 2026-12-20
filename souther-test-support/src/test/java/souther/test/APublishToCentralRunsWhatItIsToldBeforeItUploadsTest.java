package souther.test;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code bin/publish-to-central.sh} runs the program {@code SOUTHER_BEFORE_UPLOAD} names after
 * everything that can fail without uploading and before the upload, and uploads nothing when it
 * fails. {@code bin/release-step} records there that an upload is starting, so a record made and an
 * upload not begun, or an upload begun and no record, would each send a later run the wrong way.
 * With {@code --submit} it hands the deployment the Portal took to the program
 * {@code SOUTHER_AFTER_UPLOAD} names and does not wait; {@code --state} prints the one word the
 * Portal says of a deployment. The tag's poms are read as the tag holds them, one of them marked
 * {@code export-ignore}.
 *
 * <p>Everything the script asks besides is a stand-in that agrees: gh says the bundle is attested
 * and recorded, gpg signs, java holds the bundle to the poms, and the settings hold a token. curl,
 * the upload, writes down that it was asked, as the program run before it does, in one log. java
 * fails unless it is given a reactor holding the tag's poms.
 */
@Execution(ExecutionMode.CONCURRENT)
class APublishToCentralRunsWhatItIsToldBeforeItUploadsTest {

    private static final String VERSION = "0.5.1";

    private static final String GH = """
            #!/usr/bin/env bash
            set -euo pipefail
            if [ "$1 $2" = "release download" ]; then
                while [ "$1" != -D ]; do shift; done
                printf '%s  central-bundle.zip\\n' "$FAKE_DIGEST" > "$2/central-bundle.zip.sha256"
            fi
            """;

    private static final String GPG = """
            #!/usr/bin/env bash
            set -euo pipefail
            while [ "$#" -gt 0 ]; do
                case "$1" in
                    --verify) exit 0 ;;
                    --output) printf 'signed\\n' > "$2"; shift ;;
                esac
                shift
            done
            """;

    private static final String CURL = """
            #!/usr/bin/env bash
            # The header curl reads from its standard input bears the token of the server central:
            # base64 of owner:token.
            if ! grep -q 'Authorization: Bearer b3duZXI6dG9rZW4=' ; then
                echo "curl was not given the token of the server central" >&2
                exit 2
            fi
            echo curl >> "$FAKE_LOG"
            case "$*" in
                *upload*)
                    # As curl ends when --max-time is reached.
                    if [ "${FAKE_PORTAL_SILENT:-}" = true ]; then
                        echo "curl: (28) Operation timed out" >&2
                        exit 28
                    fi
                    # The answer into the file after -o, and its status code as -w writes it.
                    while [ "$1" != -o ]; do shift; done
                    printf '%s' "${FAKE_ANSWER:-${FAKE_DEPLOYMENT:-dep-1}}" > "$2"
                    printf '%s' "${FAKE_CODE:-201}" ;;
                *) printf '%s' "${FAKE_STATUS:-{\\"deploymentState\\": \\"PUBLISHED\\"\\}}" ;;
            esac
            """;

    private static final String BEFORE_UPLOAD = """
            #!/usr/bin/env bash
            echo before-upload >> "$FAKE_LOG"
            [ "${FAKE_REFUSES:-}" != true ]
            """;

    private static final String AFTER_UPLOAD = """
            #!/usr/bin/env bash
            echo "after-upload $1" >> "$FAKE_LOG"
            [ "${FAKE_REFUSES_AFTER:-}" != true ]
            """;

    /**
     * RequireCentralBundle.java, given the reactor, the bundle and the modules bin/reactor.py read:
     * the one module, whose pom the reactor holds as the tag does.
     */
    private static final String JAVA = """
            #!/usr/bin/env bash
            set -euo pipefail
            test "$#" -eq 4
            test "$4" = souther-compiler
            test -f "$2/pom.xml"
            test -f "$2/souther-compiler/pom.xml"
            """;

    @TempDir
    static Path shared;

    private static Path fakes;
    private static Path clone;
    private static Path bundle;
    private static String digest;

    @TempDir
    Path here;

    @BeforeAll
    static void makeTheCloneAndTheBundle() {
        fakes = shared.resolve("fakes");
        executable(fakes.resolve("gh"), GH);
        executable(fakes.resolve("gpg"), GPG);
        executable(fakes.resolve("curl"), CURL);
        executable(fakes.resolve("java"), JAVA);
        executable(shared.resolve("before-upload"), BEFORE_UPLOAD);
        executable(shared.resolve("after-upload"), AFTER_UPLOAD);
        write(shared.resolve("home/.m2/settings.xml"), """
                <settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
                    <servers>
                        <server><id>other</id><username>someone</username><password>else</password></server>
                        <server>
                            <id>central</id>
                            <username>owner</username>
                            <password>token</password>
                        </server>
                    </servers>
                </settings>
                """);

        clone = shared.resolve("clone");
        git(shared, "init", "--quiet", clone.toString());
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        for (String script : List.of("publish-to-central.sh", "reactor.py", "limited.pl")) {
            executable(clone.resolve("bin").resolve(script), read(root.resolve("bin").resolve(script)));
        }
        // The module named over several lines, which a pom may: the reactor is read as XML.
        write(clone.resolve("pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                    <version>%s</version>
                    <modules>
                        <module>
                            souther-compiler
                        </module>
                    </modules>
                </project>
                """.formatted(VERSION));
        write(clone.resolve("souther-compiler/pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                    <parent><version>%s</version></parent>
                </project>
                """.formatted(VERSION));
        // A pom an archive of the tag would leave out is still one the tag holds.
        write(clone.resolve(".gitattributes"), "souther-compiler/pom.xml export-ignore\n");
        git(clone, "add", "-A");
        git(clone, "commit", "--quiet", "-m", "released");
        git(clone, "tag", "v" + VERSION);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("org/souther-lang/souther-compiler/" + VERSION
                    + "/souther-compiler-" + VERSION + ".pom"));
            zip.write("<project/>\n".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        bundle = shared.resolve("central-bundle.zip");
        try {
            Files.write(bundle, bytes.toByteArray());
            digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void whatItIsToldIsRunBeforeTheUpload() {
        Published published = publish(Map.of());
        assertEquals(0, published.status(), published.err());
        assertEquals(List.of("before-upload", "curl", "curl"), published.log(), "run, then the upload, then its state");
    }

    @Test
    void nothingIsUploadedWhenWhatItIsToldFails() {
        Published published = publish(Map.of("FAKE_REFUSES", "true"));
        assertEquals(1, published.status(), published.err());
        assertEquals(List.of("before-upload"), published.log());
        assertTrue(published.err().contains("failed, and nothing was uploaded"), published.err());
    }

    /** The token is the last thing asked before the upload: a run without it never gets there. */
    @Test
    void whatItIsToldIsNotRunWhenACheckBeforeTheUploadFails() {
        Published published = publish(Map.of("HOME", here.toString()));
        assertEquals(1, published.status(), published.err());
        assertEquals(List.of(), published.log());
        assertTrue(published.err().contains("holds the token of the server central"), published.err());
    }

    @Test
    void aSubmissionNamesTheDeploymentToWhatItIsToldAndDoesNotWait() {
        Published published = publish(Map.of(), "--submit", bundle.toString());
        assertEquals(0, published.status(), published.err());
        assertEquals(List.of("before-upload", "curl", "after-upload dep-1"), published.log());
    }

    @Test
    void aSubmissionWhoseAfterFailsSaysWhatWasUploaded() {
        Published published = publish(Map.of("FAKE_REFUSES_AFTER", "true"), "--submit", bundle.toString());
        assertEquals(1, published.status(), published.err());
        assertTrue(published.err().contains("uploaded as deployment dep-1, and"), published.err());
    }

    @Test
    void aSubmissionThePortalAnsweredWithNoIdNamesNone() {
        Published published = publish(Map.of("FAKE_DEPLOYMENT", "{\"error\": 1}"), "--submit", bundle.toString());
        assertEquals(1, published.status(), published.err());
        assertEquals(List.of("before-upload", "curl"), published.log());
        assertTrue(published.err().contains("which is not the id of a deployment"), published.err());
    }

    @Test
    void anUploadThePortalRefusesSaysWhy() {
        Published published = publish(Map.of("FAKE_CODE", "403", "FAKE_ANSWER", "{\"error\": \"the namespace is not yours\"}"),
                "--submit", bundle.toString());
        assertEquals(1, published.status(), published.err());
        assertTrue(published.err().contains("the Portal did not take the upload (403): {\"error\": \"the namespace is not yours\"}"),
                published.err());
        assertEquals(List.of("before-upload", "curl"), published.log());
    }

    /** An upload with no answer may have been taken, and is not said to have been refused. */
    @Test
    void anUploadThePortalDidNotAnswerIsNotKnownToHaveFailed() {
        Published published = publish(Map.of("FAKE_PORTAL_SILENT", "true"), "--submit", bundle.toString());
        assertEquals(1, published.status(), published.err());
        assertTrue(published.err().contains("the upload had no answer, so whether the Portal took it is not known"),
                published.err());
        assertFalse(published.err().contains("did not take the upload"), published.err());
    }

    /** An error answered on the way back, as a proxy gives for a request the Portal may have taken,
     *  is not a refusal. */
    @Test
    void anUploadAnsweredWithAGatewayErrorIsNotKnownToHaveFailed() {
        Published published = publish(Map.of("FAKE_CODE", "502", "FAKE_ANSWER", "Bad Gateway"),
                "--submit", bundle.toString());
        assertEquals(1, published.status(), published.err());
        assertTrue(published.err().contains("the Portal answered the upload 502 (Bad Gateway), so whether the Portal took it is not known"),
                published.err());
        assertFalse(published.err().contains("did not take the upload"), published.err());
    }

    @Test
    void aStateIsTheOneWordThePortalAnswers() {
        Published published = publish(Map.of(), "--state", "dep-7");
        assertEquals(0, published.status(), published.err());
        assertEquals("PUBLISHED\n", published.out());
        assertEquals(List.of("curl"), published.log());
    }

    /** A status that says no state ends the wait, which would otherwise ask it for ever. */
    @Test
    void aStatusSayingNoStateEndsTheWait() {
        Published published = publish(Map.of("FAKE_STATUS", "{\"errors\": []}"));
        assertEquals(1, published.status(), published.err());
        assertTrue(published.err().contains("the Portal said no state of deployment dep-1: {\"errors\": []}"),
                published.err());
    }

    @Test
    void aStateIsNotAskedOfWhatIsNoId() {
        Published published = publish(Map.of(), "--state", "dep 7");
        assertEquals(2, published.status(), published.err());
        assertEquals(List.of(), published.log());
    }

    private record Published(int status, String out, String err, List<String> log) {
    }

    private Published publish(Map<String, String> env) {
        return publish(env, bundle.toString());
    }

    private Published publish(Map<String, String> env, String... args) {
        Path log = here.resolve("log");
        Path err = here.resolve("err");
        Path out = here.resolve("out");
        List<String> command = new ArrayList<>(List.of("/bin/bash", clone.resolve("bin/publish-to-central.sh").toString()));
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).directory(here.toFile()).redirectError(err.toFile())
                .redirectOutput(out.toFile());
        Map<String, String> environment = builder.environment();
        environment.put("PATH", fakes + ":" + environment.get("PATH"));
        environment.put("HOME", shared.resolve("home").toString());
        environment.put("FAKE_LOG", log.toString());
        environment.put("FAKE_DIGEST", digest);
        environment.put("SOUTHER_BEFORE_UPLOAD", shared.resolve("before-upload").toString());
        environment.put("SOUTHER_AFTER_UPLOAD", shared.resolve("after-upload").toString());
        environment.put("TMPDIR", here.toString());
        isolated(environment);
        environment.putAll(env);
        try {
            int status = builder.start().waitFor();
            return new Published(status, Files.readString(out), Files.readString(err),
                    Files.exists(log) ? Files.readAllLines(log) : List.of());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void git(Path dir, String... args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true);
        isolated(builder.environment());
        try {
            Process process = builder.start();
            String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) {
                throw new IllegalStateException(String.join(" ", command) + "\n" + said);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void isolated(Map<String, String> env) {
        env.put("GIT_CONFIG_GLOBAL", "/dev/null");
        env.put("GIT_CONFIG_NOSYSTEM", "1");
        env.put("GIT_AUTHOR_NAME", "release");
        env.put("GIT_AUTHOR_EMAIL", "release@example.test");
        env.put("GIT_COMMITTER_NAME", "release");
        env.put("GIT_COMMITTER_EMAIL", "release@example.test");
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void executable(Path file, String text) {
        write(file, text);
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwxr-xr-x"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
