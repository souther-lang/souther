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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code bin/publish-to-central.sh} runs the program {@code SOUTHER_BEFORE_UPLOAD} names after
 * everything that can fail without uploading and before the upload, and uploads nothing when it
 * fails. {@code bin/release-step} records there that an upload is starting, so a record made and an
 * upload not begun, or an upload begun and no record, would each send a later run the wrong way.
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

    private static final String XMLLINT = """
            #!/usr/bin/env bash
            case "$*" in
                *username*) printf owner ;;
                *password*) printf token ;;
            esac
            """;

    private static final String CURL = """
            #!/usr/bin/env bash
            cat > /dev/null
            echo curl >> "$FAKE_LOG"
            case "$*" in
                *upload*) printf deployment ;;
                *) printf '{"deploymentState": "PUBLISHED"}' ;;
            esac
            """;

    private static final String BEFORE_UPLOAD = """
            #!/usr/bin/env bash
            echo before-upload >> "$FAKE_LOG"
            [ "${FAKE_REFUSES:-}" != true ]
            """;

    /** RequireCentralBundle.java, given the reactor and the bundle: the reactor holds the tag's poms. */
    private static final String JAVA = """
            #!/usr/bin/env bash
            set -euo pipefail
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
        executable(fakes.resolve("xmllint"), XMLLINT);
        executable(fakes.resolve("curl"), CURL);
        executable(fakes.resolve("java"), JAVA);
        executable(shared.resolve("before-upload"), BEFORE_UPLOAD);
        write(shared.resolve("home/.m2/settings.xml"), "<settings/>\n");

        clone = shared.resolve("clone");
        git(shared, "init", "--quiet", clone.toString());
        executable(clone.resolve("bin/publish-to-central.sh"),
                read(RepositoryLayout.ofWorkingDirectory().root().resolve("bin/publish-to-central.sh")));
        write(clone.resolve("pom.xml"), "<project/>\n");
        write(clone.resolve("souther-compiler/pom.xml"), "<project/>\n");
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

    private record Published(int status, String err, List<String> log) {
    }

    private Published publish(Map<String, String> env) {
        Path log = here.resolve("log");
        Path err = here.resolve("err");
        ProcessBuilder builder = new ProcessBuilder("/bin/bash", clone.resolve("bin/publish-to-central.sh").toString(),
                bundle.toString()).directory(here.toFile()).redirectError(err.toFile())
                .redirectOutput(here.resolve("out").toFile());
        Map<String, String> environment = builder.environment();
        environment.put("PATH", fakes + ":" + environment.get("PATH"));
        environment.put("HOME", shared.resolve("home").toString());
        environment.put("FAKE_LOG", log.toString());
        environment.put("FAKE_DIGEST", digest);
        environment.put("SOUTHER_BEFORE_UPLOAD", shared.resolve("before-upload").toString());
        environment.put("TMPDIR", here.toString());
        isolated(environment);
        environment.putAll(env);
        try {
            int status = builder.start().waitFor();
            return new Published(status, Files.readString(err), Files.exists(log) ? Files.readAllLines(log) : List.of());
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
