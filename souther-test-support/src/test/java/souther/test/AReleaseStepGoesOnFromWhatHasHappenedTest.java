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
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code bin/release-step} run against a repository and a GitHub that say how far a release has
 * got: a case for each place a step refuses, stops for a person, finds its work done, or changes
 * something.
 *
 * <p>origin is a bare repository on disk, in one of four states: develop ahead of main, the release
 * pull request merged, the version set on main, and the tag pushed. GitHub is a {@code gh} that
 * answers {@code gh api} from files and writes down every call that changes something; Maven Central
 * is a {@code curl} that answers 200 only where a file says the release is there. The repository's
 * own {@code bin/set-version.sh} and {@code bin/publish-to-central.sh} are stand-ins of the commit,
 * as the real ones are what the commit carries. One sets the version as the real one does, on every
 * reactor pom and with the schema a release keeps, unless told to leave some of it out. The other
 * writes down what it was given, runs what it is told to run before and after uploading, writes down
 * what GitHub had been told by the upload, and answers {@code FAKE_STATE} for a deployment's state.
 * {@code FAKE_FAILS} makes one of them fail.
 *
 * <p>The script is run by {@code /bin/bash}, the bash a Mac has, 3.2 there.
 *
 * <p>Every wait asks once, so a step that would wait stops for a person at once, except in the
 * cases about what a step asks for only once, where GitHub says the work is done the third time it
 * is asked ({@link Run#fromTheThirdAsk}). The cases run at the same time:
 * each is a process of the script with a clone and a GitHub of its own, and what they share, the
 * origins, is only read or copied.
 */
@Execution(ExecutionMode.CONCURRENT)
class AReleaseStepGoesOnFromWhatHasHappenedTest {

    private static final String API = "repos/souther-lang/souther/";
    private static final String VERSION = "0.5.1";
    private static final String RELEASED = "souther-compiler/src/test/resources/souther/compiler/schema/released/" + VERSION + "/";
    /** A pom's root element as the repository's poms open it, in Maven's namespace. */
    private static final String PROJECT = "<project xmlns=\"http://maven.apache.org/POM/4.0.0\">";
    private static final String OTHERWISE ="holds otherwise than setting the version on the merge makes, in ";
    private static final String POM = "https://repo1.maven.org/maven2/org/souther-lang/souther-compiler/"
            + VERSION + "/souther-compiler-" + VERSION + ".pom";

    private static final String SET_VERSION = """
            #!/usr/bin/env bash
            set -euo pipefail
            [ "${FAKE_FAILS:-}" != set-version ]
            cd "$(dirname "$(dirname "$0")")"
            # What the real one does: the version of the root pom and of every module it names, on
            # a line of its own and its line ending kept, and the schema a release ships.
            from="$(awk -F'[<>]' '/<version>/ { print $3; exit }' pom.xml)"
            modules="$(awk -F'[<>]' '$2 == "module" { print $3 "/pom.xml" }' pom.xml)"
            for pom in pom.xml $modules; do
                if [ "${FAKE_SETS_ROOT_ONLY:-}" = true ] && [ "$pom" != pom.xml ]; then
                    continue
                fi
                awk -v from="<version>$from</version>" -v to="<version>${FAKE_SETS_VERSION:-$1}</version>" '{
                    line = $0; cr = ""
                    if (sub(/\\r$/, "", line)) cr = "\\r"
                    indent = line; sub(/[^ \\t].*$/, "", indent)
                    print (substr(line, length(indent) + 1) == from ? indent to : line) cr
                }' "$pom" > "$pom.set"
                mv "$pom.set" "$pom"
            done
            case "$1" in
                *-SNAPSHOT) ;;
                *)
                    released="souther-compiler/src/test/resources/souther/compiler/schema/released/$1"
                    if [ "${FAKE_KEEPS_NO_SCHEMA:-}" != true ] && [ ! -e "$released" ]; then
                        schema="$(grep -o 'SCHEMA_VERSION = [0-9]*' souther-compiler/src/main/java/souther/compiler/report/AdequacyReport.java | grep -o '[0-9]*$')"
                        mkdir -p "$released"
                        cp "souther-compiler/src/main/resources/souther/adequacy-schema-$schema.json" "$released/"
                        git add "$released"
                    fi
                    ;;
            esac
            if [ "${FAKE_SETS_MORE:-}" = true ]; then
                printf 'and more\\n' >> docs/releases/0.5.2.md
            fi
            """;

    private static final String PUBLISH = """
            #!/usr/bin/env bash
            set -euo pipefail
            if [ "$1" = --state ]; then
                # As the real one: what is not the id of a deployment is not asked of the Portal.
                [[ "$2" =~ ^[A-Za-z0-9-]+$ ]] || exit 2
                printf 'state %s\\n' "$2" >> "$FAKE_LOG/published"
                [ "${FAKE_STATE:-}" != gone ] || exit 1
                printf '%s\\n' "${FAKE_STATE:-PUBLISHED}"
                exit 0
            fi
            [ "$1" = --submit ]
            shift
            test -f "$1"
            printf 'given %s\\n' "$1" >> "$FAKE_LOG/published"
            [ "${FAKE_FAILS:-}" != before-upload ]
            "$SOUTHER_BEFORE_UPLOAD"
            touch "$FAKE_GH/calls"
            cp "$FAKE_GH/calls" "$FAKE_LOG/calls-at-upload"
            printf 'uploaded\\n' >> "$FAKE_LOG/published"
            [ "${FAKE_FAILS:-}" != upload ]
            "$SOUTHER_AFTER_UPLOAD" dep-1
            """;

    private static final String GH = """
            #!/usr/bin/env bash
            # gh api, answered from the files under $FAKE_GH/<method>/, named for the path with / as ~.
            # Every call that changes something is written down in $FAKE_GH/calls, every other in
            # $FAKE_GH/asked.
            set -euo pipefail
            # A request that never ends, by a program that takes no signal a limit could end it with.
            if [ -n "${FAKE_HANGS:-}" ]; then
                trap '' ALRM TERM INT
                sleep 60
            fi
            [ "$1" = api ] || { echo "only gh api is faked" >&2; exit 2; }
            shift
            method=GET
            path=""
            fields=""
            while [ "$#" -gt 0 ]; do
                case "$1" in
                    -X) method="$2"; shift 2 ;;
                    -H) shift 2 ;;
                    --paginate) shift ;;
                    -f|-F)
                        case "$2" in
                            *=@*) fields="$fields ${2%%=@*}=$(tr '\\n' ' ' < "${2#*=@}")" ;;
                            *) fields="$fields $2" ;;
                        esac
                        shift 2 ;;
                    *) path="$1"; shift ;;
                esac
            done
            if [ "$method" != GET ]; then
                printf '%s %s%s\\n' "$method" "$path" "$fields" >> "$FAKE_GH/calls"
            else
                printf '%s\\n' "$path" >> "$FAKE_GH/asked"
            fi
            # Whoever asks is the releaser.
            if [ "$path" = user ]; then
                echo '{"login": "releaser"}'
                exit 0
            fi
            # A comment, once made, is among the comments GitHub gives, as the releaser's: from the
            # FAKE_LAGS-th ask of the list after it was made, the first by default. The first comment
            # whose body holds FAKE_LOSES is not made and the call fails; the first whose body holds
            # FAKE_MAKES_AND_FAILS is made and the call fails all the same.
            if [ "$method" = POST ] && [ "${path%/comments}" != "$path" ]; then
                body="${fields# body=}"
                if [ -n "${FAKE_LOSES:-}" ] && [ "${body#*"$FAKE_LOSES"}" != "$body" ] && [ ! -f "$FAKE_GH/lost" ]; then
                    touch "$FAKE_GH/lost"
                    echo "gh: Bad Gateway (HTTP 502)" >&2
                    exit 1
                fi
                list="$FAKE_GH/GET/$(printf '%s?per_page=100' "$path" | tr / '~')"
                jq -cn --arg body "$body" '{body: $body, user: {login: "releaser"}}' >> "$list.pending"
                echo "${FAKE_LAGS:-1}" > "$list.lag"
                if [ -n "${FAKE_MAKES_AND_FAILS:-}" ] && [ "${body#*"$FAKE_MAKES_AND_FAILS"}" != "$body" ] && [ ! -f "$FAKE_GH/failed" ]; then
                    touch "$FAKE_GH/failed"
                    echo "gh: Bad Gateway (HTTP 502)" >&2
                    exit 1
                fi
            fi
            # A pull request nobody commented on has an empty list of comments, and the list is not
            # given at all under FAKE_LIST_FAILS.
            if [ "$method" = GET ] && [ "${path%/comments?per_page=100}" != "$path" ] && [ -n "${FAKE_LIST_FAILS:-}" ]; then
                echo "gh: Bad Gateway (HTTP 502)" >&2
                exit 1
            fi
            if [ "$method" = GET ] && [ "${path%/comments?per_page=100}" != "$path" ]; then
                list="$FAKE_GH/GET/$(printf '%s' "$path" | tr / '~')"
                [ -f "$list" ] || echo '[]' > "$list"
            fi
            if [ "$method" = GET ] && [ -f "$FAKE_GH/GET/$(printf '%s' "$path" | tr / '~').pending" ]; then
                list="$FAKE_GH/GET/$(printf '%s' "$path" | tr / '~')"
                lag=$(( $(cat "$list.lag") - 1 ))
                echo "$lag" > "$list.lag"
                if [ "$lag" -le 0 ]; then
                    [ -f "$list" ] || echo '[]' > "$list"
                    jq -cs '.[0] + .[1:]' "$list" "$list.pending" > "$list.new"
                    mv "$list.new" "$list"
                    rm "$list.pending"
                fi
            fi
            answer="$FAKE_GH/$method/$(printf '%s' "$path" | tr / '~')"
            # The k-th ask of a path and every later one is answered from <file>#k when there is one.
            if [ "$method" = GET ]; then
                k="$(grep -cxF "$path" "$FAKE_GH/asked")"
                while [ "$k" -gt 0 ]; do
                    if [ -f "$answer#$k" ]; then
                        answer="$answer#$k"
                        break
                    fi
                    k=$((k - 1))
                done
            fi
            if [ -f "$answer" ]; then
                cat "$answer"
            elif [ "$method" = GET ]; then
                echo "gh: Not Found (HTTP 404)" >&2
                exit 1
            fi
            """;

    /** The status code of the last argument, a URL: what its file holds, 200 if it holds nothing,
     *  404 if there is none. */
    private static final String CURL = """
            #!/usr/bin/env bash
            for url; do :; done
            answer="$FAKE_CURL/$(printf '%s' "$url" | tr / '~')"
            if [ -f "$answer" ]; then
                code="$(cat "$answer")"
                printf '%s' "${code:-200}"
            else
                printf 404
            fi
            """;

    private static final String NOTHING = """
            #!/usr/bin/env bash
            exit 0
            """;

    @TempDir
    static Path shared;

    private static Path fakes;
    private static Origin seeded;
    private static Origin merged;
    private static Origin bumped;
    private static Origin tagged;

    @TempDir
    Path here;

    @BeforeAll
    static void makeTheOrigins() {
        fakes = shared.resolve("fakes");
        executable(fakes.resolve("gh"), GH);
        executable(fakes.resolve("curl"), CURL);
        executable(fakes.resolve("osascript"), NOTHING);

        Path seed = shared.resolve("seed");
        git(shared, "init", "--quiet", "--initial-branch=main", seed.toString());
        write(seed.resolve("pom.xml"), pom("0.5.0"));
        write(seed.resolve("souther-compiler/pom.xml"), modulePom("0.5.0"));
        write(seed.resolve("souther-compiler/src/main/resources/souther/adequacy-schema-0.json"), "{\"old\": true}\n");
        write(seed.resolve("souther-compiler/src/main/resources/souther/adequacy-schema-1.json"), "{}\n");
        write(seed.resolve("souther-compiler/src/main/java/souther/compiler/report/AdequacyReport.java"),
                "class AdequacyReport {\n    static final int SCHEMA_VERSION = 1;\n}\n");
        executable(seed.resolve("bin/set-version.sh"), SET_VERSION);
        executable(seed.resolve("bin/publish-to-central.sh"), PUBLISH);
        for (String script : List.of("release-step", "reactor.py", "limited.pl")) {
            executable(seed.resolve("bin").resolve(script),
                    read(RepositoryLayout.ofWorkingDirectory().root().resolve("bin").resolve(script)));
        }
        commit(seed, "released 0.5.0");
        git(seed, "switch", "--quiet", "-c", "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT"));
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT"));
        write(seed.resolve("docs/releases/" + VERSION + ".md"), "What 0.5.1 is for.\n");
        write(seed.resolve("docs/releases/0.5.2.md"), "What 0.5.2 is for.\n");
        commit(seed, "notes");
        seeded = Origin.of(seed, shared.resolve("seeded.git"));

        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther 0.5.1", "develop");
        merged = Origin.of(seed, shared.resolve("merged.git"));

        setTheVersion(seed);
        commit(seed, "Bump the reactor to " + VERSION);
        bumped = Origin.of(seed, shared.resolve("bumped.git"));

        git(Map.of("GIT_COMMITTER_DATE", "2026-12-19T00:00:00Z"), seed,
                "tag", "-a", "v" + VERSION, "-m", "Souther " + VERSION);
        tagged = Origin.of(seed, shared.resolve("tagged.git"));
    }

    // check

    @Test
    void aVersionWithAnythingAfterTheThreeNumbersIsRefused() {
        new Run(seeded).step("check", VERSION + "-rc1").refused("is not a version released this way");
    }

    @Test
    void aWaitThatIsNotANumberOfSecondsIsRefused() {
        new Run(seeded).env("RELEASE_STEP_WAIT", "soon").step("check", VERSION)
                .refused("RELEASE_STEP_WAIT is soon");
    }

    @Test
    void aPollOfNoSecondsIsRefused() {
        new Run(seeded).env("RELEASE_STEP_POLL", "0").step("check", VERSION)
                .refused("RELEASE_STEP_POLL is 0, and it is a number of seconds more than none");
    }

    @Test
    void aVersionDevelopHasNoNotesForIsRefused() {
        new Run(seeded).step("check", "0.5.3").refused("develop has no notes for 0.5.3");
    }

    @Test
    void aVersionDevelopIsNotTheSnapshotOfIsRefused() {
        new Run(seeded).step("check", "0.5.2").refused("develop is at 0.5.1-SNAPSHOT");
    }

    @Test
    void aDevelopWhoseModuleIsAtAnotherVersionIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom("0.5.0"));
        commit(seed, "a module left behind");
        new Run(Origin.of(seed, here.resolve("behind.git"))).step("check", VERSION).refused(
                "is not at one version: the root is at " + VERSION + "-SNAPSHOT, and the parent of souther-compiler/pom.xml is not");
    }

    /** A module's own version is its version, whatever its parent's is. */
    @Test
    void aModuleDeclaringAVersionOfItsOwnIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT")
                .replace("</parent>\n", "</parent>\n    <version>0.4.0</version>\n"));
        commit(seed, "a module at a version of its own");
        new Run(Origin.of(seed, here.resolve("own.git"))).step("check", VERSION)
                .refused("and souther-compiler/pom.xml declares 0.4.0");
    }

    /** The poms are read as Maven reads them: a module named over several lines is the same module. */
    @Test
    void aModuleNamedOverSeveralLinesIsReadAsOne() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT",
                "\n        <module>\n            souther-compiler\n        </module>\n    "));
        write(seed.resolve("souther-compiler/pom.xml"), modulePom("0.5.0"));
        commit(seed, "a module named over three lines");
        new Run(Origin.of(seed, here.resolve("lines.git"))).step("check", VERSION)
                .refused("the parent of souther-compiler/pom.xml is not");
    }

    @Test
    void modulesNamedInAProfileAreRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT").replace("</project>",
                "    <profiles><profile><modules><module>tools</module></modules></profile></profiles>\n</project>"));
        commit(seed, "a module in a profile");
        new Run(Origin.of(seed, here.resolve("profile.git"))).step("check", VERSION)
                .refused("names modules in a profile");
    }

    /** The release's version is the root's own, so a root that inherits one is not read. */
    @Test
    void aRootPomWithAParentIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT").replace(PROJECT,
                PROJECT + "\n    <parent><version>1.0</version></parent>"));
        commit(seed, "a root with a parent");
        new Run(Origin.of(seed, here.resolve("parented.git"))).step("check", VERSION)
                .refused("has a parent, and the release's version is read as the root's own");
    }

    @Test
    void aRootPomThatDeclaresNoVersionIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT").replace("<version>" + VERSION + "-SNAPSHOT</version>", ""));
        commit(seed, "a root with no version");
        new Run(Origin.of(seed, here.resolve("unversioned.git"))).step("check", VERSION)
                .refused("declares no version");
    }

    @Test
    void aPomThatIsNotXmlIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT").replace("</project>", ""));
        commit(seed, "a module pom cut short");
        new Run(Origin.of(seed, here.resolve("cut.git"))).step("check", VERSION)
                .refused("souther-compiler/pom.xml at ")
                .refused(" is not a pom this can read");
    }

    /** A module is a directory of the repository: one named past it is not read as one. */
    @Test
    void aModuleNamedOutsideTheRepositoryIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT",
                "\n        <module>souther-compiler</module>\n        <module>../elsewhere</module>\n    "));
        commit(seed, "a module outside");
        new Run(Origin.of(seed, here.resolve("outside.git"))).step("check", VERSION)
                .refused("names a module, '../elsewhere', by other than a relative path of plain names");
    }

    /** The reactor is read as fields between bars, so a version holding one is refused rather than split. */
    @Test
    void aVersionHoldingABarIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT|x"));
        commit(seed, "a version with a bar");
        new Run(Origin.of(seed, here.resolve("bar.git"))).step("check", VERSION)
                .refused("souther-compiler/pom.xml at ").refused("declares a version with a |");
    }

    @Test
    void aModuleWithModulesOfItsOwnIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT")
                .replace("</project>", "    <modules><module>inner</module></modules>\n</project>"));
        commit(seed, "a module with modules");
        new Run(Origin.of(seed, here.resolve("nested.git"))).step("check", VERSION)
                .refused("has modules of its own");
    }

    /** What setting the version makes is held to what Maven reads of it, so a version the lines
     *  do not carry is refused before anything is set. */
    @Test
    void aVersionDeclaredOverSeveralLinesIsNotSetLineByLine() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT")
                .replace("<version>" + VERSION + "-SNAPSHOT</version>",
                        "<version>\n            " + VERSION + "-SNAPSHOT\n        </version>"));
        commit(seed, "a version over three lines");
        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther " + VERSION, "develop");
        Origin origin = Origin.of(seed, here.resolve("spread.git"));
        new Run(origin).pulls(pull("closed", origin.develop, origin.develop, origin.main))
                .step("set-version", VERSION).refused("the parent of souther-compiler/pom.xml is not")
                .refused("a pom there declares the version otherwise than on a line of its own");
        assertEquals(origin.main, git(here, "--git-dir=" + origin.bare, "rev-parse", "main").strip());
    }

    @Test
    void aModuleWhoseParentIsBehindIsRefusedWhateverElseItNamesTheVersionOf() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom("0.5.0").replace("</project>",
                "    <dependency>\n        <version>" + VERSION + "-SNAPSHOT</version>\n    </dependency>\n</project>"));
        commit(seed, "a parent left behind");
        new Run(Origin.of(seed, here.resolve("parent.git"))).step("check", VERSION)
                .refused("the parent of souther-compiler/pom.xml is not");
    }

    @Test
    void aModuleTheRootNamesWithoutAPomIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT").replace("</modules>",
                "    <module>souther-gone</module>\n    </modules>"));
        commit(seed, "a module named and not there");
        new Run(Origin.of(seed, here.resolve("gone.git"))).step("check", VERSION)
                .refused("names a module whose pom, souther-gone/pom.xml, it does not hold");
    }

    @Test
    void aMainHoldingWhatDevelopDoesNotIsRefused() {
        Path seed = from(seeded, "main");
        write(seed.resolve("hotfix"), "on main alone\n");
        commit(seed, "a fix on main");
        new Run(Origin.of(seed, here.resolve("ahead.git"))).step("check", VERSION)
                .refused("main has 1 commits develop does not");
    }

    @Test
    void aTipCiFailedOnIsRefused() {
        new Run(seeded).ci("completed", "failure").step("check", VERSION)
                .refused("CI failed on develop at " + seeded.develop);
    }

    @Test
    void aTipCiIsStillOnStopsForAPerson() {
        new Run(seeded).ci("in_progress", null).step("check", VERSION).stopped("CI has not finished");
    }

    @Test
    void aTipTheSlowTestsFailedOnIsRefused() {
        new Run(seeded).ci("completed", "success").nightly(seeded.develop, "failure").step("check", VERSION)
                .refused("the slow tests failed on develop at " + seeded.develop);
    }

    @Test
    void aTipNoRunOfTheSlowTestsCheckedIsOneTheyAreAskedForOnce() {
        Run run = new Run(seeded).ci("completed", "success").nightly(seeded.main, "success")
                .fromTheThirdAsk().nightlies(byHand(2, "develop", "completed", "success", seeded.develop));
        run.step("check", VERSION).done("can be released as " + VERSION);
        assertEquals(List.of("POST " + API + "actions/workflows/ci.yml/dispatches ref=develop"),
                run.calls(), "the slow tests are asked for once, on develop, however long the wait");
    }

    @Test
    void aTipNoRunOfTheSlowTestsCheckedWaitsForTheOneAskedFor() {
        Run run = new Run(seeded).ci("completed", "success").nightly(seeded.main, "success");
        run.step("check", VERSION).stopped("the slow tests have not finished on develop at " + seeded.develop + " (none)");
    }

    @Test
    void theNewestJobThatTestedTheTipIsTheOneThatSays() {
        Run run = new Run(seeded).ci("completed", "success").nightlies(
                nightlyRun(3, null, null, null),
                nightlyRun(2, "completed", "success", seeded.develop),
                nightlyRun(1, "completed", "failure", seeded.develop));
        run.step("check", VERSION).done("can be released as " + VERSION);
    }

    @Test
    void aJobThatPassedOnTheTipIsNotWaitedPastForANewerOneStillGoingOn() {
        Run run = new Run(seeded).ci("completed", "success").nightlies(
                nightlyRun(2, "in_progress", null, null),
                nightlyRun(1, "completed", "success", seeded.develop));
        run.step("check", VERSION).done("can be released as " + VERSION);
    }

    @Test
    void aRunOfTheSlowTestsStartedByHandOnDevelopIsReadWithTheScheduledOnes() {
        Run run = new Run(seeded).ci("completed", "success").nightlies(
                byHand(2, "develop", "completed", "success", seeded.develop),
                nightlyRun(1, "completed", "failure", seeded.develop));
        run.step("check", VERSION).done("can be released as " + VERSION);
    }

    @Test
    void aRunOfTheSlowTestsThatListsNoJobYetIsWaitedForAndNoneIsAskedFor() {
        Run run = new Run(seeded).ci("completed", "success").nightlies(
                byHand(2, "develop", "queued", null, null),
                nightlyRun(1, "completed", "success", seeded.main));
        run.step("check", VERSION).stopped("(running)");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aWaitWrittenWithALeadingZeroIsRefused() {
        new Run(seeded).env("RELEASE_STEP_WAIT", "08").step("check", VERSION).refused("RELEASE_STEP_WAIT is 08");
    }

    @Test
    void aJobOfTheSlowTestsStillGoingOnIsWaitedForAndNoneIsAskedFor() {
        Run run = new Run(seeded).ci("completed", "success").nightlies(
                nightlyRun(2, "in_progress", null, null),
                nightlyRun(1, "completed", "failure", seeded.develop));
        run.step("check", VERSION).stopped("the slow tests have not finished on develop at " + seeded.develop + " (running)");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aTipCiAndTheSlowTestsPassedOnCanBeReleased() {
        Run run = new Run(seeded).ci("completed", "success").nightly(seeded.develop, "success");
        run.step("check", VERSION).done("can be released as " + VERSION);
        assertEquals(List.of(), run.calls());
    }

    // pr

    @Test
    void withNoReleasePullRequestOneIsOpenedSayingWhatWasChecked() {
        Run run = new Run(seeded).ci("completed", "success").nightly(seeded.develop, "success")
                .pulls().answer("POST", "pulls", "{\"number\": 9, \"html_url\": \"https://github.test/pull/9\"}");
        run.step("pr", VERSION).stopped("opened https://github.test/pull/9. Merge it as the commit checked, `"
                + "gh pr merge 9 --repo souther-lang/souther --merge --match-head-commit " + seeded.develop + "`");
        List<String> calls = run.calls();
        assertEquals(2, calls.size(), calls::toString);
        assertTrue(calls.getFirst().startsWith("POST " + API + "pulls title=Souther 0.5.1 head=develop base=main"),
                calls::toString);
        assertEquals(comment(checkedAt(seeded.develop)), calls.get(1));
    }

    /** The commit checked is what the releaser's comment says, and not what the body says: anyone
     *  with write access can edit the body. */
    @Test
    void anOpenPullRequestNoCommentOfTheReleasersSaysWasCheckedIsCheckedAgain() {
        Run run = new Run(seeded).ci("completed", "failure").pulls(pull("open", seeded.develop, null, null));
        run.step("pr", VERSION).refused("CI failed on develop at " + seeded.develop);
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aCommentOfTheStepsWrittenByAnotherLoginStopsTheStep() {
        new Run(seeded).pulls(pull("open", seeded.develop, null, null)).commentsBy("someone", checkedAt(seeded.develop))
                .step("pr", VERSION).stopped("written by someone, and this run is signed in as releaser");
    }

    /** A run waits until GitHub lists what it said, so the run after it reads it. */
    @Test
    void aRunEndsOnlyOnceGitHubListsWhatItSaid() {
        Run run = new Run(seeded).ci("completed", "success").nightly(seeded.develop, "success")
                .pulls(pull("open", seeded.develop, seeded.main, null)).env("FAKE_LAGS", "3")
                .env("RELEASE_STEP_WAIT", "60");
        run.step("pr", VERSION).stopped("--match-head-commit " + seeded.develop);
        run.step("pr", VERSION).stopped("--match-head-commit " + seeded.develop);
        assertEquals(1, run.calls().stream().filter(comment(checkedAt(seeded.develop))::equals).count(),
                run.calls()::toString);
    }

    @Test
    void aRunWhoseCommentGitHubDoesNotListRefusesSayingWhichComment() {
        new Run(seeded).ci("completed", "success").nightly(seeded.develop, "success")
                .pulls(pull("open", seeded.develop, seeded.main, null)).env("FAKE_LAGS", "1000")
                .env("RELEASE_STEP_WAIT", "0")
                .step("pr", VERSION).refused("GitHub does not list the comment on #9 that says \""
                        + checkedAt(seeded.develop) + "\", which this run made");
    }

    @Test
    void noReleasePullRequestIsOpenedForATipCiFailedOn() {
        Run run = new Run(seeded).ci("completed", "failure").pulls();
        run.step("pr", VERSION).refused("CI failed on develop at " + seeded.develop);
        assertEquals(List.of(), run.calls());
    }

    @Test
    void twoPullRequestsOfTheReleasesTitleAreRefused() {
        new Run(seeded).pulls(pull("open", seeded.develop, seeded.develop, null),
                        pull("closed", seeded.develop, seeded.develop, null))
                .step("pr", VERSION).refused("2 pull requests are titled Souther " + VERSION);
    }

    @Test
    void anOpenPullRequestOfTheCheckedCommitIsLeftForAPersonToMergeAtThatCommit() {
        Run run = new Run(seeded).pulls(pull("open", seeded.develop, seeded.develop, null));
        run.step("pr", VERSION).stopped("merge #9 as the commit checked, `gh pr merge 9 --repo souther-lang/souther"
                + " --merge --match-head-commit " + seeded.develop + "`");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void anOpenPullRequestMainMovedAheadOfIsNotLeftToBeMerged() {
        Path seed = from(seeded, "main");
        write(seed.resolve("hotfix"), "on main alone\n");
        commit(seed, "a fix on main");
        Run run = new Run(Origin.of(seed, here.resolve("ahead.git")))
                .pulls(pull("open", seeded.develop, seeded.develop, null));
        run.step("pr", VERSION).refused("main has commits #9 does not");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void anOpenPullRequestDevelopMovedUnderIsCheckedAgainAndSaysSo() {
        Run run = new Run(seeded).ci("completed", "success").nightly(seeded.develop, "success")
                .pulls(pull("open", seeded.develop, seeded.main, null));
        run.step("pr", VERSION).stopped("--match-head-commit " + seeded.develop);
        assertEquals(List.of(comment(checkedAt(seeded.develop))), run.calls(),
                "what was checked is in the record alone, which is made once the check passed");
    }

    @Test
    void anOpenPullRequestDevelopMovedUnderIsNotSaidToHoldATipCiFailedOn() {
        Run run = new Run(seeded).ci("completed", "failure").pulls(pull("open", seeded.develop, seeded.main, null));
        run.step("pr", VERSION).refused("CI failed on develop at " + seeded.develop);
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aPullRequestHeadThisCloneHasNotFetchedIsNotCheckedAsIfItHadNoNotes() {
        String unseen = "0123456789abcdef0123456789abcdef01234567";
        Run run = new Run(seeded).pulls(pull("open", unseen, seeded.develop, null));
        run.step("pr", VERSION).refused("this clone has not fetched " + unseen);
    }

    @Test
    void aPullRequestMergedAtTheCheckedCommitIsDone() {
        new Run(merged).pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("pr", VERSION).done("#9 is merged as " + merged.main + ", which holds what was checked, " + merged.develop);
    }

    @Test
    void aPullRequestMergedAtAnotherCommitIsRefused() {
        new Run(merged).pulls(pull("closed", merged.develop, seeded.main, merged.main))
                .step("pr", VERSION).refused("the release pull request was merged at " + merged.develop)
                .refused("under Giving a version up");
    }

    @Test
    void aCloneThatFetchesDevelopAloneStillReadsMainAsOriginHasIt() {
        Run run = new Run(merged).pulls(pull("closed", merged.develop, merged.develop, merged.main));
        git(run.clone, "config", "remote.origin.fetch", "+refs/heads/develop:refs/remotes/origin/develop");
        git(run.clone, "update-ref", "-d", "refs/remotes/origin/main");
        run.step("pr", VERSION).done("#9 is merged as " + merged.main);
    }

    /** What the pr step says is done is what the set-version step starts from. */
    @Test
    void aPullRequestWhoseMergeHoldsWhatWasNotCheckedIsNotDone() {
        Path seed = from(seeded, "main");
        git(seed, "merge", "--quiet", "--no-ff", "--no-commit", "develop");
        write(seed.resolve("hotfix"), "in with the merge\n");
        commit(seed, "Souther " + VERSION);
        Origin extra = Origin.of(seed, here.resolve("extra.git"));
        new Run(extra).pulls(pull("closed", extra.develop, extra.develop, extra.main))
                .step("pr", VERSION).refused("holds something the commit checked");
    }

    @Test
    void aPullRequestClosedUnmergedIsRefused() {
        new Run(seeded).pulls(pull("closed", seeded.develop, seeded.develop, null))
                .step("pr", VERSION).refused("#9 was closed without being merged");
    }

    // set-version

    @Test
    void theVersionIsNotSetBeforeThePullRequestIsMerged() {
        new Run(seeded).pulls(pull("open", seeded.develop, seeded.develop, null))
                .step("set-version", VERSION).refused("is not merged: run the pr step");
    }

    @Test
    void theVersionIsNotSetForAPullRequestMergedAtAnotherCommit() {
        new Run(merged).pulls(pull("closed", merged.develop, seeded.main, merged.main))
                .step("set-version", VERSION)
                .refused("merged at " + merged.develop + ", and what was checked is " + seeded.main);
    }

    @Test
    void theVersionIsNotSetWhereMainDoesNotHoldThePullRequestsMerge() {
        new Run(seeded).pulls(pull("closed", seeded.develop, seeded.develop, merged.main))
                .step("set-version", VERSION).refused("main does not hold the merge of the release pull request");
    }

    @Test
    void aMergeHoldingWhatWasNotCheckedIsRefused() {
        Path seed = from(seeded, "main");
        write(seed.resolve("hotfix"), "on main alone\n");
        commit(seed, "a fix on main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther 0.5.1", "develop");
        Origin origin = Origin.of(seed, here.resolve("unchecked.git"));
        new Run(origin).pulls(pull("closed", seeded.develop, seeded.develop, origin.main))
                .step("set-version", VERSION).refused("holds something the commit checked, " + seeded.develop + ", does not");
    }

    @Test
    void theVersionIsNotSetOnAMainThatMovedPastTheMerge() {
        Path seed = from(merged, "main");
        write(seed.resolve("later"), "on main after the merge\n");
        commit(seed, "a later commit");
        Origin origin = Origin.of(seed, here.resolve("later.git"));
        new Run(origin).pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("set-version", VERSION).refused("main has moved past the merge of the release pull request");
        assertEquals(origin.main, git(here, "--git-dir=" + origin.bare, "rev-parse", "main").strip());
    }

    @Test
    void aMainThatHoldsTheMergeOffItsFirstParentsIsRefused() {
        Path seed = from(merged, "main");
        git(seed, "reset", "--quiet", "--hard", "HEAD^1");
        write(seed.resolve("aside"), "made beside the release\n");
        commit(seed, "a commit beside the release");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "the release, taken in", merged.main);
        new Run(Origin.of(seed, here.resolve("aside.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("set-version", VERSION).refused("main's first parents do not pass through the merge");
    }

    /** What the pr step says is done is what the set-version step starts from, so a main moved past
     *  the merge otherwise than by setting the version is not said to be done. */
    @Test
    void aPullRequestMergedOnAMainThatMovedPastTheMergeIsNotDone() {
        Path seed = from(merged, "main");
        write(seed.resolve("later"), "on main after the merge\n");
        commit(seed, "a later commit");
        new Run(Origin.of(seed, here.resolve("later.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("pr", VERSION).refused("main has moved past the merge of the release pull request");
    }

    @Test
    void aMainAtAnotherVersionIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom("0.7.0"));
        commit(seed, "another version");
        new Run(Origin.of(seed, here.resolve("other.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("set-version", VERSION).refused("which does not set " + VERSION);
    }

    @Test
    void theVersionIsSetOnMainAndPushed() {
        Origin origin = merged.copy(here.resolve("origin.git"));
        Run run = new Run(origin).pulls(pull("closed", merged.develop, merged.develop, merged.main));
        run.step("set-version", VERSION).done("main is at " + VERSION);
        String git = "--git-dir=" + origin.bare;
        assertEquals(git(here, "--git-dir=" + bumped.bare, "rev-parse", "main^{tree}"),
                git(here, git, "rev-parse", "main^{tree}"));
        assertEquals("Bump the reactor to " + VERSION, git(here, git, "log", "-1", "--format=%s", "main").strip());
        assertEquals(merged.main, git(here, git, "rev-parse", "main~1").strip());
    }

    @Test
    void aSetVersionThatChangesMoreThanTheVersionPushesNothing() {
        aSetVersionThatPushesNothing("FAKE_SETS_MORE", "docs/releases/0.5.2.md");
    }

    @Test
    void aSetVersionThatSetsTheRootPomAlonePushesNothing() {
        aSetVersionThatPushesNothing("FAKE_SETS_ROOT_ONLY", "souther-compiler/pom.xml");
    }

    @Test
    void aSetVersionThatKeepsNoSchemaPushesNothing() {
        aSetVersionThatPushesNothing("FAKE_KEEPS_NO_SCHEMA", RELEASED + "adequacy-schema-1.json");
    }

    private void aSetVersionThatPushesNothing(String fault, String differs) {
        Origin origin = merged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .env(fault, "true").step("set-version", VERSION)
                .refused("the merge's bin/set-version.sh made otherwise than this script's expected_set says setting "
                        + VERSION + " makes, in " + differs + ", and nothing was pushed");
        assertEquals(merged.main, git(here, "--git-dir=" + origin.bare, "rev-parse", "main").strip());
    }

    /** What the merge would become, as the module list and the bytes of each pom say it. */
    @Test
    void aMergeWithAPomOfNoModuleAndACrlfPomIsSetAsItsModulesSay() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("tools/pom.xml"), pom(VERSION + "-SNAPSHOT"));
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT").replace("\n", "\r\n"));
        commit(seed, "a pom of no module, and one kept with CRLF");
        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther " + VERSION, "develop");
        Origin other = Origin.of(seed, here.resolve("other.git"));
        Run run = new Run(other).pulls(pull("closed", other.develop, other.develop, other.main));
        git(run.clone, "config", "core.autocrlf", "input");
        run.step("set-version", VERSION).done("main is at " + VERSION);
        String git = "--git-dir=" + other.bare;
        assertEquals(modulePom(VERSION).replace("\n", "\r\n"), git(here, git, "show", "main:souther-compiler/pom.xml"));
        assertEquals(pom(VERSION + "-SNAPSHOT"), git(here, git, "show", "main:tools/pom.xml"));
    }

    @Test
    void aMergeThatKeepsTheVersionsSchemaAlreadyIsSetWithoutAnother() {
        Path seed = from(seeded, "develop");
        write(seed.resolve(RELEASED + "adequacy-schema-0.json"), "{\"old\": true}\n");
        commit(seed, "the schema kept early");
        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther " + VERSION, "develop");
        Origin kept = Origin.of(seed, here.resolve("kept.git"));
        new Run(kept).pulls(pull("closed", kept.develop, kept.develop, kept.main))
                .step("set-version", VERSION).done("main is at " + VERSION);
        String git = "--git-dir=" + kept.bare;
        assertEquals("pom.xml\nsouther-compiler/pom.xml\n",
                git(here, git, "diff-tree", "-r", "--name-only", "main~1", "main"));
    }

    @Test
    void aSetVersionThatFailsPushesNothing() {
        Origin origin = merged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .env("FAKE_FAILS", "set-version").step("set-version", VERSION).failed();
        assertEquals(merged.main, git(here, "--git-dir=" + origin.bare, "rev-parse", "main").strip());
    }

    @Test
    void aMainAlreadyAtTheVersionIsLeftAsItIs() {
        new Run(bumped).pulls(pull("closed", bumped.develop, bumped.develop, merged.main))
                .step("set-version", VERSION).done("main is at " + VERSION + ", set by " + bumped.main);
    }

    // tag

    @Test
    void theTagIsMadeOnTheBumpAndPushed() {
        Origin origin = bumped.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", bumped.develop, bumped.develop, merged.main))
                .step("tag", VERSION).done("v" + VERSION + " is on " + bumped.main);
        String git = "--git-dir=" + origin.bare;
        assertEquals(bumped.main, git(here, git, "rev-parse", "v" + VERSION + "^{commit}").strip());
        assertEquals("tag", git(here, git, "cat-file", "-t", "v" + VERSION).strip());
    }

    @Test
    void aTagMadeHereAndNeverPushedIsMadeAgainOnTheBump() {
        Origin origin = bumped.copy(here.resolve("origin.git"));
        Run run = new Run(origin).pulls(pull("closed", bumped.develop, bumped.develop, merged.main));
        git(run.clone, "tag", "-a", "v" + VERSION, "-m", "left behind", merged.main);
        run.step("tag", VERSION).done("v" + VERSION + " is on " + bumped.main);
        assertEquals(bumped.main, git(here, "--git-dir=" + origin.bare, "rev-parse", "v" + VERSION + "^{commit}").strip());
    }

    @Test
    void aBumpNotMadeOnTheMergeIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("later"), "on main after the merge\n");
        commit(seed, "a later commit");
        setTheVersion(seed);
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("after.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("main has moved past the merge of the release pull request, " + merged.main);
    }

    @Test
    void aBumpThatChangesAFileSettingTheVersionDoesNotIsRefused() {
        aBump("extra", seed -> write(seed.resolve("hotfix"), "in with the bump\n"))
                .step("tag", VERSION).refused(OTHERWISE + "hotfix");
    }

    @Test
    void aBumpThatSetsTheRootPomAloneIsRefused() {
        aBump("root-only", seed -> write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT")))
                .step("tag", VERSION).refused(OTHERWISE + "souther-compiler/pom.xml");
    }

    @Test
    void aBumpThatSetsAModuleToAnotherVersionIsRefused() {
        aBump("module", seed -> write(seed.resolve("souther-compiler/pom.xml"), modulePom("0.5.2")))
                .step("tag", VERSION).refused(OTHERWISE + "souther-compiler/pom.xml");
    }

    @Test
    void aBumpThatKeepsNoSchemaIsRefused() {
        aBump("no-schema", seed -> {
            git(seed, "add", "-A");
            git(seed, "rm", "--quiet", "--force", RELEASED + "adequacy-schema-1.json");
        }).step("tag", VERSION).refused(OTHERWISE + RELEASED + "adequacy-schema-1.json");
    }

    @Test
    void aBumpThatChangesALineOfAPomBesidesTheVersionIsRefused() {
        aBump("pom-line", seed -> write(seed.resolve("pom.xml"),
                pom(VERSION).replace("</project>", "    <packaging>pom</packaging>\n</project>")))
                .step("tag", VERSION).refused(OTHERWISE + "pom.xml");
    }

    @Test
    void aBumpThatAddsALineOfTheVersionIsRefused() {
        aBump("added", seed -> write(seed.resolve("pom.xml"), pom(VERSION).replace("</project>",
                "    <plugin>\n        <version>" + VERSION + "</version>\n    </plugin>\n</project>")))
                .step("tag", VERSION).refused(OTHERWISE + "pom.xml");
    }

    @Test
    void aBumpThatKeepsASchemaOtherThanTheOneTheCompilerWritesIsRefused() {
        aBump("older", seed -> write(seed.resolve(RELEASED + "adequacy-schema-0.json"), "{\"old\": true}\n"))
                .step("tag", VERSION).refused(OTHERWISE + RELEASED + "adequacy-schema-0.json");
    }

    @Test
    void aMergeThatSaysNoSchemaVersionIsNotTagged() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/src/main/java/souther/compiler/report/AdequacyReport.java"),
                "class AdequacyReport {\n}\n");
        commit(seed, "no schema version");
        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther " + VERSION, "develop");
        Origin unsaid = Origin.of(seed, here.resolve("unsaid.git"));
        setTheVersion(seed);
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("unsaid-bumped.git")))
                .pulls(pull("closed", unsaid.develop, unsaid.develop, unsaid.main))
                .step("tag", VERSION).refused("says no SCHEMA_VERSION");
    }

    /** A run over a main whose bump, made on the merge, is what setting the version makes and then <change>. */
    private Run aBump(String name, Consumer<Path> change) {
        Path seed = from(merged, "main");
        setTheVersion(seed);
        change.accept(seed);
        commit(seed, "Bump the reactor to " + VERSION);
        return new Run(Origin.of(seed, here.resolve(name + ".git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main));
    }

    @Test
    void aBumpThatRaisesTheVersionOfADependencyIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT").replace("</project>",
                "    <dependency>\n        <version>1.0</version>\n    </dependency>\n</project>"));
        commit(seed, "a dependency");
        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther " + VERSION, "develop");
        Origin depending = Origin.of(seed, here.resolve("depending.git"));
        setTheVersion(seed);
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION).replace("</project>",
                "    <dependency>\n        <version>2.0</version>\n    </dependency>\n</project>"));
        commit(seed, "Bump the reactor to " + VERSION);
        Run run = new Run(Origin.of(seed, here.resolve("raised.git")))
                .pulls(pull("closed", depending.develop, depending.develop, depending.main));
        // What the clone makes of a diff is not what is compared.
        git(run.clone, "config", "color.ui", "always");
        write(run.clone.resolve(".git/info/attributes"), "pom.xml -diff\n");
        run.step("tag", VERSION).refused(OTHERWISE + "souther-compiler/pom.xml");
    }

    @Test
    void aBumpThatKeepsASchemaTheCompilerDoesNotShipIsRefused() {
        aBump("schema", seed -> write(seed.resolve(RELEASED + "adequacy-schema-1.json"), "{\"type\": \"object\"}\n"))
                .step("tag", VERSION).refused(OTHERWISE + RELEASED + "adequacy-schema-1.json");
    }

    @Test
    void aBumpThatChangesAFileSettingTheVersionDoesNotIsNotSaidToHaveSetIt() {
        aBump("extra", seed -> write(seed.resolve("hotfix"), "in with the bump\n"))
                .step("set-version", VERSION).refused(OTHERWISE + "hotfix");
    }

    @Test
    void aBumpThatSetsTheRootPomAloneIsNotSaidToHaveSetIt() {
        aBump("root-only", seed -> write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION + "-SNAPSHOT")))
                .step("set-version", VERSION).refused(OTHERWISE + "souther-compiler/pom.xml");
    }

    @Test
    void aTagOnAnotherCommitIsRefused() {
        Origin origin = bumped.copy(here.resolve("origin.git"));
        git(here, "--git-dir=" + origin.bare, "tag", "-a", "v" + VERSION, "-m", "elsewhere", merged.main);
        new Run(origin).pulls(pull("closed", bumped.develop, bumped.develop, merged.main))
                .step("tag", VERSION).refused("v" + VERSION + " is on " + merged.main + " and not on " + bumped.main);
    }

    @Test
    void aTagThatIsNotAnnotatedIsRefused() {
        Origin origin = bumped.copy(here.resolve("origin.git"));
        git(here, "--git-dir=" + origin.bare, "tag", "v" + VERSION, bumped.main);
        new Run(origin).pulls(pull("closed", bumped.develop, bumped.develop, merged.main))
                .step("tag", VERSION).refused("is not an annotated tag");
    }

    @Test
    void aTagAlreadyOnTheBumpIsLeftAsItIs() {
        new Run(tagged).pulls(pull("closed", tagged.develop, tagged.develop, merged.main))
                .step("tag", VERSION).done("v" + VERSION + " is on " + bumped.main);
    }

    /** What the steps read of a release is the commit after its merge, so it reads alike once main
     *  has moved on to the next one. */
    @Test
    void aReleaseMainHasMovedOnFromIsStillDone() {
        Path seed = from(tagged, "main");
        write(seed.resolve("pom.xml"), pom("0.5.2-SNAPSHOT"));
        commit(seed, "the next release");
        new Run(Origin.of(seed, here.resolve("moved-on.git")))
                .pulls(pull("closed", tagged.develop, tagged.develop, merged.main))
                .step("tag", VERSION).done("v" + VERSION + " is on " + bumped.main);
    }

    @Test
    void noTagIsMadeBeforeTheVersionIsSet() {
        new Run(merged).pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("main is not at " + VERSION + ": run the set-version step");
    }

    // build

    @Test
    void nothingIsBuiltBeforeTheTag() {
        Run run = new Run(bumped).pulls(pull("closed", bumped.develop, bumped.develop, merged.main));
        run.step("build", VERSION).refused("origin has no tag v" + VERSION + ": run the tag step");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aReleaseHoldingEveryAssetIsBuilt() {
        Run run = released().bundles(Map.of(5, "another build", 6, "the build")).release(true);
        run.step("build", VERSION).done("holds every asset, and run 6 keeps the bundle it records");
        assertEquals(List.of(), run.calls());
    }

    /** The bundle is kept before the assets are attached, so a run can fail after both: what the
     *  central step uploads is still there, and nothing is run again. */
    @Test
    void aRunThatFailedAfterAttachingEveryAssetIsBuilt() {
        Run run = released().releaseRuns(run(5, "completed", "failure", 1)).keeps(5, "the build").release(true);
        run.step("build", VERSION).done("run 5 keeps the bundle it records");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aVersionCentralServesIsBuiltWhateverBecameOfItsBundle() {
        Run run = released().onCentral("").bundles(Map.of(5, "another build")).release(true);
        run.step("build", VERSION).done("Maven Central serves " + VERSION);
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aReleaseWhoseBundleNoRunKeepsIsNotBuilt() {
        released().bundles(Map.of(5, "another build")).release(true)
                .step("build", VERSION).refused("no run of v" + VERSION + " keeps the bundle the release records");
    }

    @Test
    void aReleaseMissingAnAssetWithNoRunGoingOnIsRefused() {
        Run run = released().releaseRuns(run(5, "completed", "failure", 1)).release(false);
        run.step("build", VERSION).refused("the release v" + VERSION + " holds some of its assets")
                .refused("give " + VERSION + " up as docs/releasing.md says under Giving a version up");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aRunThatFailedHasItsFailedJobsRunAgainOnce() {
        Run run = released().keeps(5, "the build").releaseRuns(run(5, "completed", "failure", 1))
                .fromTheThirdAsk().releaseRuns(run(5, "completed", "success", 2)).release(true);
        run.step("build", VERSION).done("holds every asset");
        assertEquals(List.of("POST " + API + "actions/runs/5/rerun-failed-jobs"), run.calls(),
                "an attempt is run again once, however long the wait");
    }

    @Test
    void aRunThatFailedThreeTimesIsRefused() {
        Run run = released().releaseRuns(run(5, "completed", "failure", 3));
        run.step("build", VERSION).refused("failed three times");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aRunGoingOnIsWaitedFor() {
        Run run = released().releaseRuns(run(5, "in_progress", null, 1)).release(false);
        run.step("build", VERSION).stopped("release.yml has not finished");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aTagNoRunWasStartedOnHasOneAskedForOnce() {
        Run run = released().keeps(5, "the build").releaseRuns()
                .fromTheThirdAsk().releaseRuns(run(5, "completed", "success", 1)).release(true);
        run.step("build", VERSION).done("holds every asset");
        assertEquals(List.of("POST " + API + "actions/workflows/release.yml/dispatches ref=v" + VERSION),
                run.calls(), "a run is asked for once, however long the wait");
    }

    @Test
    void aTagMadeJustNowHasItsPushGivenTimeToStartARun() {
        Origin origin = bumped.copy(here.resolve("origin.git"));
        git(here, "--git-dir=" + origin.bare, "tag", "-a", "v" + VERSION, "-m", "Souther " + VERSION, bumped.main);
        Run run = new Run(origin).pulls(pull("closed", bumped.develop, bumped.develop, merged.main))
                .releaseRuns();
        run.step("build", VERSION).stopped("release.yml has not finished");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aReleaseARunMadeAndAttachedNothingToIsLeftForItsFailedJobsRunAgain() {
        Run run = released().releaseRuns(run(5, "completed", "failure", 1)).releaseHoldingNothing();
        run.step("build", VERSION).stopped("release.yml has not finished");
        assertEquals(List.of("POST " + API + "actions/runs/5/rerun-failed-jobs"), run.calls());
    }

    @Test
    void aRunThatPassedAndAttachedNothingIsRefused() {
        released().releaseRuns(run(5, "completed", "success", 1))
                .step("build", VERSION).refused("passed and the release v" + VERSION + " holds nothing");
    }

    // central

    @Test
    void aVersionCentralServesIsDone() {
        Run run = released().release(true).onCentral("");
        run.step("central", VERSION).done("Maven Central serves " + VERSION);
        assertFalse(Files.exists(run.log.resolve("published")));
    }

    @Test
    void nothingIsUploadedForAReleaseMissingAnAsset() {
        Run run = released().release(false);
        run.step("central", VERSION).refused("does not hold every asset: run the build step");
        assertFalse(Files.exists(run.log.resolve("published")));
    }

    @Test
    void anUploadNothingSaysFinishedIsLeftForAPerson() {
        Run run = released().release(true).comments(uploading());
        run.step("central", VERSION).stopped("an upload of souther-" + VERSION + " was started");
        assertFalse(Files.exists(run.log.resolve("published")));
        assertEquals(List.of(), run.calls());
    }

    @Test
    void anUploadCentralPublishedIsWaitedForAndNotMadeAgain() {
        Run run = released().release(true).comments(uploading(), published());
        run.step("central", VERSION).stopped("does not serve it yet");
        assertFalse(Files.exists(run.log.resolve("published")));
        assertEquals(List.of(), run.calls());
    }

    @Test
    void theBundleTheReleaseRecordsIsSaidToBeUploadedJustBeforeTheUploadAndPublishedAfterIt() {
        Run run = released().release(true).comments().bundles(Map.of(5, "another build", 6, "the build"));
        run.step("central", VERSION).stopped("does not serve it yet");
        List<String> published = lines(run.log.resolve("published"));
        assertEquals(3, published.size(), published::toString);
        assertTrue(published.get(0).startsWith("given ") && published.get(0).endsWith("/60/central-bundle.zip"),
                published::toString);
        assertEquals(List.of("uploaded", "state dep-1"), published.subList(1, 3));
        assertEquals(List.of(comment(uploading())), lines(run.log.resolve("calls-at-upload")),
                "the upload is said before it starts");
        assertEquals(List.of(comment(uploading()), comment(submitted("dep-1")), comment(published())), run.calls());
    }

    @Test
    void aBundleARunKeptAndFailedAfterIsUploaded() {
        Run run = released().release(true).comments()
                .releaseRuns(run(5, "completed", "failure", 1)).keeps(5, "the build");
        run.step("central", VERSION).stopped("does not serve it yet");
        assertTrue(lines(run.log.resolve("published")).getFirst().endsWith("/50/central-bundle.zip"));
    }

    @Test
    void theBundleOfAnyAttemptOfARunIsFound() {
        Run run = released().release(true).comments()
                .releaseRuns(run(5, "completed", "success", 2)).keeps(5, "an earlier attempt", "the build");
        run.step("central", VERSION).stopped("does not serve it yet");
        assertTrue(lines(run.log.resolve("published")).getFirst().endsWith("/51/central-bundle.zip"));
    }

    @Test
    void aCommentSomeoneElseWroteIsNotReadAsWhatHappened() {
        Run run = released().release(true).commentsBy("someone", uploading(), submitted("dep-7"), published())
                .bundles(Map.of(6, "the build"));
        run.step("central", VERSION).stopped("written by someone, and this run is signed in as releaser");
        assertFalse(Files.exists(run.log.resolve("published")));
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aDeploymentThePortalCannotSayIsRefusedWithWhatToDo() {
        released().release(true).comments(uploading(), submitted("dep-7")).env("FAKE_STATE", "gone")
                .step("central", VERSION).refused("did not say how deployment dep-7 of souther-" + VERSION + " is");
    }

    /** Nothing is uploaded before GitHub lists that it is: the run after reads what this one said. */
    @Test
    void noUploadIsMadeWhileGitHubDoesNotListThatItStarts() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_LAGS", "1000");
        run.step("central", VERSION).refused("stopped before it uploaded anything. Delete any comment on #9 that says it was uploading");
        assertFalse(lines(run.log.resolve("published")).contains("uploaded"));
    }

    /** A run goes on only once GitHub lists what it said, so the run after it uploads nothing again. */
    @Test
    void anUploadIsMadeOnceWhileGitHubsCommentsLagBehind() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build"))
                .env("FAKE_LAGS", "3").env("FAKE_STATE", "FAILED").env("RELEASE_STEP_WAIT", "60");
        run.step("central", VERSION).refused("the Central Portal failed deployment dep-1");
        run.step("central", VERSION).refused("the Central Portal failed deployment dep-1");
        assertEquals(1, lines(run.log.resolve("published")).stream().filter(line -> line.startsWith("given ")).count());
        assertEquals(List.of(comment(uploading()), comment(submitted("dep-1"))), run.calls());
    }

    /** The id the Portal gave is said by this run when what it handed the id to could not say it. */
    @Test
    void aDeploymentGitHubDidNotTakeTheCommentOfIsSaidAgain() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_LOSES", "as deployment");
        run.step("central", VERSION).stopped("does not serve it yet");
        assertEquals(List.of(comment(uploading()), comment(submitted("dep-1")), comment(submitted("dep-1")),
                comment(published())), run.calls());
        assertEquals("state dep-1", lines(run.log.resolve("published")).getLast());
    }

    /** A comment GitHub made while it answered with a failure is not said twice. */
    @Test
    void aDeploymentGitHubTookTheCommentOfThoughItFailedIsNotSaidAgain() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build"))
                .env("FAKE_MAKES_AND_FAILS", "as deployment");
        run.step("central", VERSION).stopped("does not serve it yet");
        assertEquals(List.of(comment(uploading()), comment(submitted("dep-1")), comment(published())), run.calls());
    }

    @Test
    void aPublishThatFailsBeforeUploadingWhoseCommentGitHubMadeSaysToDeleteIt() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build"))
                .env("FAKE_MAKES_AND_FAILS", "uploading");
        run.step("central", VERSION).refused("stopped before it uploaded anything. Delete any comment on #9 that says it was uploading");
        assertFalse(lines(run.log.resolve("published")).contains("uploaded"));
    }

    /** An upload whose run ended before the Portal named it is not made again by the run after. */
    @Test
    void anUploadARunEndedInIsNotMadeAgain() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_FAILS", "upload");
        run.step("central", VERSION).refused("did not end with the Portal saying what it took it as");
        run.environment.remove("FAKE_FAILS");
        run.step("central", VERSION).stopped("an upload of souther-" + VERSION + " was started");
        assertEquals(1, lines(run.log.resolve("published")).stream().filter(line -> line.startsWith("given ")).count());
    }

    @Test
    void aDeploymentSaidIsAskedAfterAndNothingIsUploadedAgain() {
        Run run = released().release(true).comments(uploading(), submitted("dep-7"));
        run.step("central", VERSION).stopped("does not serve it yet");
        assertEquals(List.of("state dep-7"), lines(run.log.resolve("published")));
        assertEquals(List.of(comment(published())), run.calls());
    }

    @Test
    void aDeploymentThePortalIsStillPublishingIsWaitedForUntilTheDeadline() {
        Run run = released().release(true).comments(uploading(), submitted("dep-7")).env("FAKE_STATE", "PUBLISHING");
        run.step("central", VERSION)
                .stopped("deployment dep-7 of souther-" + VERSION + " is PUBLISHING on the Central Portal");
        assertEquals(List.of("state dep-7"), lines(run.log.resolve("published")));
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aDeploymentThePortalFailedIsRefused() {
        Run run = released().release(true).comments(uploading(), submitted("dep-7")).env("FAKE_STATE", "FAILED");
        run.step("central", VERSION).refused("the Central Portal failed deployment dep-7");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void twoDeploymentsSaidAreRefused() {
        Run run = released().release(true).comments(uploading(), submitted("dep-7"), submitted("dep-8"));
        run.step("central", VERSION).refused("was uploaded as 2 deployments");
        assertFalse(Files.exists(run.log.resolve("published")));
    }

    /** A list of comments GitHub did not give is not read as one without the upload started. */
    @Test
    void aListOfCommentsGitHubDidNotGiveUploadsNothing() {
        Run run = released().release(true).comments(uploading()).bundles(Map.of(6, "the build"))
                .env("FAKE_LIST_FAILS", "true");
        run.step("central", VERSION).refused("GitHub did not answer");
        assertFalse(Files.exists(run.log.resolve("published")));
    }

    /** A run says the id again when it cannot tell whether GitHub took it, so the same id twice is one deployment. */
    @Test
    void oneDeploymentSaidTwiceIsOne() {
        Run run = released().release(true).comments(uploading(), submitted("dep-7"), submitted("dep-7"));
        run.step("central", VERSION).stopped("does not serve it yet");
        assertEquals(List.of("state dep-7"), lines(run.log.resolve("published")));
    }

    @Test
    void aDeploymentSaidThatIsNoIdIsRefused() {
        Run run = released().release(true).comments(uploading(), submitted("dep 7; rm"));
        run.step("central", VERSION).refused("which is not the id of a deployment");
        assertFalse(Files.exists(run.log.resolve("published")));
    }

    @Test
    void aPublishThatFailsBeforeUploadingLeavesNothingSaid() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_FAILS", "before-upload");
        run.step("central", VERSION).refused("stopped before it uploaded anything");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void anUploadThatFailsSaysWhereToLookAndIsNotSaidToBePublished() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_FAILS", "upload");
        run.step("central", VERSION).refused("did not end with the Portal saying what it took it as");
        assertEquals(List.of(comment(uploading())), run.calls());
    }

    @Test
    void noRunKeepingTheRecordedBundleIsRefusedBeforeAnythingIsSaid() {
        Run run = released().release(true).comments().bundles(Map.of(5, "another build"));
        run.step("central", VERSION).refused("no run of v" + VERSION + " keeps the bundle the release records");
        assertFalse(Files.exists(run.log.resolve("published")));
        assertEquals(List.of(), run.calls());
    }

    // develop

    @Test
    void developIsNotMovedBeforeCentralServesTheVersion() {
        released().step("develop", VERSION).refused("Maven Central does not serve " + VERSION + " yet");
    }

    @Test
    void anAnswerOfCentralThatSaysNeitherIsRefused() {
        released().onCentral("503").step("develop", VERSION).refused("Maven Central answered 503");
    }

    @Test
    void developTakesMainInAndMovesToTheNextSnapshot() {
        Origin origin = tagged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .step("develop", VERSION).done("develop holds v" + VERSION + " and is at 0.5.2-SNAPSHOT");
        String git = "--git-dir=" + origin.bare;
        assertEquals(pom("0.5.2-SNAPSHOT"), git(here, git, "show", "develop:pom.xml"));
        assertEquals(tagged.develop, git(here, git, "rev-parse", "develop^1").strip());
        assertEquals(tagged.main, git(here, git, "rev-parse", "develop^2").strip(),
                "one commit, the merge of main, which carries the tag");
        assertEquals("Take develop to the snapshot after the release",
                git(here, git, "log", "-1", "--format=%s", "develop").strip());
    }

    @Test
    void aDevelopHoldingTheTagAtTheNextSnapshotIsLeftAsItIs() {
        Origin origin = tagged.copy(here.resolve("origin.git"));
        Run run = new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("");
        run.step("develop", VERSION).done("and is at 0.5.2-SNAPSHOT");
        run.step("develop", VERSION).done("develop holds v" + VERSION + " and is at 0.5.2-SNAPSHOT");
    }

    @Test
    void aDevelopHoldingTheTagAtTheReleasedVersionIsRefused() {
        Path seed = from(tagged, "develop");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "main by hand", "main");
        Origin origin = Origin.of(seed, here.resolve("by-hand.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .step("develop", VERSION).refused("develop holds v" + VERSION + " and is at " + VERSION
                        + ", which is not the snapshot of a version after it");
    }

    @Test
    void aDevelopHoldingTheTagAtAnOlderSnapshotIsRefused() {
        aDevelopHoldingTheTagAt("0.5.0-SNAPSHOT", "0.5.0-SNAPSHOT")
                .refused("is at 0.5.0-SNAPSHOT, which is not the snapshot of a version after it");
    }

    @Test
    void aDevelopHoldingTheTagAtTheReleasedSnapshotIsRefused() {
        aDevelopHoldingTheTagAt(VERSION + "-SNAPSHOT", VERSION + "-SNAPSHOT")
                .refused("is at " + VERSION + "-SNAPSHOT, which is not the snapshot of a version after it");
    }

    @Test
    void aDevelopHoldingTheTagAtALaterVersionThatIsNoSnapshotIsRefused() {
        aDevelopHoldingTheTagAt("0.6.0", "0.6.0").refused("is at 0.6.0, which is not the snapshot of a version after it");
    }

    @Test
    void aDevelopHoldingTheTagAtALaterMinorSnapshotIsLeftAsItIs() {
        aDevelopHoldingTheTagAt("0.6.0-SNAPSHOT", "0.6.0-SNAPSHOT").done("is at 0.6.0-SNAPSHOT");
    }

    @Test
    void aDevelopHoldingTheTagWithAModuleAtAnotherVersionIsRefused() {
        aDevelopHoldingTheTagAt("0.5.2-SNAPSHOT", VERSION).refused(
                "is not at one version: the root is at 0.5.2-SNAPSHOT, and the parent of souther-compiler/pom.xml is not");
    }

    /** The develop step over a develop that took main in by hand and set its poms itself. */
    private Ran aDevelopHoldingTheTagAt(String root, String module) {
        Path seed = from(tagged, "develop");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "main by hand", "main");
        write(seed.resolve("pom.xml"), pom(root));
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(module));
        commit(seed, "a version by hand");
        Origin origin = Origin.of(seed, here.resolve("by-hand.git"));
        return new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .step("develop", VERSION);
    }

    @Test
    void aSetVersionThatLeavesAModuleBehindOnDevelopPushesNothing() {
        Origin origin = tagged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .env("FAKE_SETS_ROOT_ONLY", "true").step("develop", VERSION)
                .refused("bin/set-version.sh made otherwise than setting 0.5.2-SNAPSHOT on develop with main taken in"
                        + " makes, in souther-compiler/pom.xml, and nothing was pushed");
        assertEquals(tagged.develop, git(here, "--git-dir=" + origin.bare, "rev-parse", "develop").strip());
    }

    @Test
    void aSetVersionThatChangesMoreOnDevelopPushesNothing() {
        Origin origin = tagged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .env("FAKE_SETS_MORE", "true").step("develop", VERSION)
                .refused("on develop with main taken in makes, in docs/releases/0.5.2.md, and nothing was pushed");
        assertEquals(tagged.develop, git(here, "--git-dir=" + origin.bare, "rev-parse", "develop").strip());
    }

    /** The snapshot develop is set to is the next patch's, and a later one is as far from it as an earlier. */
    @Test
    void aSetVersionThatSetsAnotherSnapshotOnDevelopPushesNothing() {
        Origin origin = tagged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .env("FAKE_SETS_VERSION", "0.6.0-SNAPSHOT").step("develop", VERSION)
                .refused("bin/set-version.sh made otherwise than setting 0.5.2-SNAPSHOT");
        assertEquals(tagged.develop, git(here, "--git-dir=" + origin.bare, "rev-parse", "develop").strip());
    }

    @Test
    void aMainThatDoesNotMergeIntoDevelopIsRefusedAndNothingIsPushed() {
        Path seed = from(tagged, "develop");
        write(seed.resolve("pom.xml"), pom("0.6.0-SNAPSHOT"));
        commit(seed, "a version of its own");
        Origin origin = Origin.of(seed, here.resolve("conflict.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .step("develop", VERSION).refused("main does not merge into develop without a conflict");
        assertEquals(origin.develop, git(here, "--git-dir=" + origin.bare, "rev-parse", "develop").strip());
    }

    @Test
    void aSetVersionThatFailsOnDevelopPushesNothing() {
        Origin origin = tagged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", tagged.develop, tagged.develop, merged.main)).onCentral("")
                .env("FAKE_FAILS", "set-version").step("develop", VERSION).failed();
        assertEquals(tagged.develop, git(here, "--git-dir=" + origin.bare, "rev-parse", "develop").strip());
    }

    // the clone

    /** The cases run a copy, so the file itself is asked whether it can be run as the steps are
     *  written in the release procedure: by its path. */
    @Test
    void theScriptIsRunByItsPath() {
        assertTrue(Files.isExecutable(RepositoryLayout.ofWorkingDirectory().root().resolve("bin/release-step")),
                "bin/release-step is executable");
    }

    @Test
    void aStepIsRefusedWhileAnotherRunsInTheClone() {
        Run run = new Run(seeded);
        Path lock = Path.of(git(run.clone, "rev-parse", "--path-format=absolute", "--git-common-dir").strip())
                .resolve("release-step.lock");
        mkdirs(lock);
        run.step("check", VERSION).refused("another release step is running in this clone");
        assertTrue(Files.isDirectory(lock), "the lock of the step running is left where it is");
    }

    /**
     * A request that never ends, made by a program that ignores every signal a limit could send it,
     * is ended at the limit from outside it. The run ends as one whose command failed, and lets the
     * clone go: the next run is not refused as if this one were still running.
     */
    @Test
    void aRequestThatNeverEndsIsEndedAtItsLimitAndTheLockGoes() {
        Run run = new Run(seeded).env("RELEASE_STEP_REQUEST_LIMIT", "1").env("FAKE_HANGS", "true");
        long started = System.nanoTime();
        Ran ended = run.step("check", VERSION).refused("GitHub did not answer: gh api user");
        long took = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started);
        assertTrue(ended.err().contains("gh did not end within 1 seconds, and was ended"), ended.err());
        assertTrue(took < 30, "ended at the limit and its grace, not by the request: " + took + " s");
        run.environment.remove("FAKE_HANGS");
        Ran next = run.step("check", VERSION);
        assertFalse(next.err().contains("another release step is running"), next.err());
    }

    // The fixture

    /** The tagged origin with the release pull request merged, as every step after tag finds it. */
    private Run released() {
        return new Run(tagged).pulls(pull("closed", tagged.develop, tagged.develop, merged.main));
    }

    /** A clone of {@code origin} on {@code branch}, with main and develop both its own, to change
     *  and make another origin of. */
    private Path from(Origin origin, String branch) {
        Path seed;
        try {
            seed = Files.createTempDirectory(here, "seed");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        git(here, "clone", "--quiet", "--branch", branch, origin.bare.toString(), seed.toString());
        String other = branch.equals("main") ? "develop" : "main";
        git(seed, "branch", other, "origin/" + other);
        return seed;
    }

    /** A pull request #9 as GitHub gives it, and the commit the releaser's comment on it says was checked. */
    private record Pull(String json, String checked) {
    }

    private static Pull pull(String state, String head, String checked, String merge) {
        return new Pull("""
                {"number": 9, "title": "Souther %s", "state": "%s", "merged_at": %s,
                 "head": {"sha": "%s"}, "merge_commit_sha": %s, "html_url": "https://github.test/pull/9",
                 "body": "The notes."}
                """.formatted(VERSION, state, merge == null ? "null" : "\"2026-12-20T00:00:00Z\"", head,
                merge == null ? "null" : "\"" + merge + "\""), checked);
    }

    private static String checkedAt(String commit) {
        return "release-step: checked souther-" + VERSION + " at " + commit;
    }

    private static String run(int id, String status, String conclusion, int attempt) {
        return """
                {"id": %d, "head_sha": "%s", "created_at": "2026-12-20T00:00:0%dZ", "status": "%s",
                 "conclusion": %s, "run_attempt": %d, "html_url": "https://github.test/runs/%d"}
                """.formatted(id, tagged.main, id, status, quoted(conclusion), attempt, id);
    }

    /** A nightly run, scheduled or started by hand on {@code branch}: its develop job's status,
     *  conclusion and the commit it says it tested; no develop job at all when the status is null,
     *  and no job of any branch yet when it is "queued". */
    private record NightlyRun(int id, String branch, String status, String conclusion, String tested) {

        boolean byHand() {
            return branch != null;
        }

        String runStatus() {
            return (status == null || status.equals("completed")) ? "completed" : "in_progress";
        }
    }

    private static NightlyRun nightlyRun(int id, String status, String conclusion, String tested) {
        return new NightlyRun(id, null, status, conclusion, tested);
    }

    private static NightlyRun byHand(int id, String branch, String status, String conclusion, String tested) {
        return new NightlyRun(id, branch, status, conclusion, tested);
    }

    private static String quoted(String text) {
        return text == null ? "null" : "\"" + text + "\"";
    }

    private static String uploading() {
        return "release-step: uploading souther-" + VERSION + " to Maven Central";
    }

    private static String submitted(String deployment) {
        return "release-step: the Central Portal took souther-" + VERSION + " as deployment " + deployment;
    }

    private static String published() {
        return "release-step: Maven Central has published souther-" + VERSION;
    }

    private static String comment(String body) {
        return "POST " + API + "issues/9/comments body=" + body;
    }

    /** The root pom at {@code version}, naming the one module. */
    private static String pom(String version) {
        return pom(version, "\n        <module>souther-compiler</module>\n    ");
    }

    /** The root pom at {@code version}, whose {@code <modules>} holds {@code modules}. */
    private static String pom(String version, String modules) {
        return PROJECT + "\n    <version>" + version + "</version>\n    <modules>" + modules + "</modules>\n</project>\n";
    }

    /** The module's pom, whose parent is the root at {@code version}. */
    private static String modulePom(String version) {
        return PROJECT + "\n    <parent>\n        <version>" + version + "</version>\n    </parent>\n</project>\n";
    }

    /** What bin/set-version.sh makes of the merge: every pom's version, and the schema kept for the release. */
    private static void setTheVersion(Path seed) {
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("souther-compiler/pom.xml"), modulePom(VERSION));
        write(seed.resolve(RELEASED + "adequacy-schema-1.json"), "{}\n");
    }

    /** One run of the script: a clone of an origin, and the GitHub and Maven Central it sees. */
    private final class Run {

        final Path clone;
        final Path github;
        final Path central;
        final Path log;
        private final Map<String, String> environment = new HashMap<>();
        private final List<String> comments = new ArrayList<>();
        private String ask = "";

        Run(Origin origin) {
            Path at;
            try {
                at = Files.createTempDirectory(here, "run");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            this.clone = at.resolve("clone");
            this.github = at.resolve("github");
            this.central = at.resolve("central");
            this.log = at.resolve("log");
            git(here, "clone", "--quiet", origin.bare.toString(), clone.toString());
            mkdirs(github.resolve("GET"));
            mkdirs(github.resolve("POST"));
            mkdirs(central);
            mkdirs(log);
        }

        Run env(String name, String value) {
            environment.put(name, value);
            return this;
        }

        Run answer(String method, String path, String body) {
            write(answerOf(method, path), body);
            return this;
        }

        /** The file of an answer. What a waiting step asks again, a list of runs or a release, is
         *  numbered for the ask it answers; what those lead to is answered alike every time. */
        private Path answerOf(String method, String path) {
            boolean askedAgain = path.contains("/runs?") || path.startsWith("releases/tags/");
            return github.resolve(method).resolve((API + path).replace('/', '~') + (askedAgain ? ask : ""));
        }

        Run answer(String method, String path, byte[] body) {
            Path file = answerOf(method, path);
            try {
                Files.write(file, body);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return this;
        }

        Run ci(String status, String conclusion) {
            return answer("GET", "actions/workflows/ci.yml/runs?event=push&head_sha=" + seeded.develop + "&per_page=100",
                    """
                    {"workflow_runs": [{"created_at": "2026-12-20T00:00:00Z", "status": "%s", "conclusion": %s}]}
                    """.formatted(status, quoted(conclusion)));
        }

        /** One nightly run whose develop job tested {@code sha} and ended as {@code conclusion}. */
        Run nightly(String sha, String conclusion) {
            return nightlies(nightlyRun(1, "completed", conclusion, sha));
        }

        /** Nightly runs, a later id made later. A scheduled run has a job of main besides; a run
         *  started by hand has the job of its branch alone. */
        Run nightlies(NightlyRun... runs) {
            List<String> scheduled = new ArrayList<>();
            List<String> byHand = new ArrayList<>();
            for (NightlyRun each : runs) {
                (each.byHand() ? byHand : scheduled).add(
                        "{\"id\": %d, \"created_at\": \"2026-12-1%dT18:00:00Z\", \"status\": \"%s\", \"head_branch\": \"%s\"}"
                                .formatted(each.id(), each.id(), each.runStatus(),
                                        each.byHand() ? each.branch() : "main"));
                List<String> jobs = new ArrayList<>();
                if (!"queued".equals(each.status())) {
                    if (!each.byHand()) {
                        jobs.add("{\"name\": \"nightly (main)\", \"id\": %d, \"status\": \"completed\", \"conclusion\": \"success\"}"
                                .formatted(each.id() * 10));
                    }
                    if (each.status() != null) {
                        jobs.add("{\"name\": \"nightly (develop)\", \"id\": %d, \"status\": \"%s\", \"conclusion\": %s}"
                                .formatted(each.id() * 10 + 1, each.status(), quoted(each.conclusion())));
                    }
                }
                answer("GET", "actions/runs/" + each.id() + "/jobs?per_page=100",
                        "{\"jobs\": [" + String.join(",", jobs) + "]}");
                if (each.tested() != null) {
                    answer("GET", "check-runs/" + (each.id() * 10 + 1) + "/annotations?per_page=100", """
                            [{"title": "", "message": "Process completed"}, {"title": "Tested", "message": "%s"}]
                            """.formatted(each.tested()));
                }
            }
            answer("GET", "actions/workflows/ci.yml/runs?event=schedule&per_page=5",
                    "{\"workflow_runs\": [" + String.join(",", scheduled) + "]}");
            return answer("GET", "actions/workflows/ci.yml/runs?event=workflow_dispatch&branch=develop&per_page=5",
                    "{\"workflow_runs\": [" + String.join(",", byHand) + "]}");
        }

        /** The pull requests, and for each the releaser's comment on what was checked when it names a commit. */
        Run pulls(Pull... pulls) {
            List<String> json = new ArrayList<>();
            for (Pull each : pulls) {
                json.add(each.json());
                if (each.checked() != null) {
                    comments(checkedAt(each.checked()));
                }
            }
            return answer("GET", "pulls?state=all&base=main&head=souther-lang:develop&per_page=100",
                    "[" + String.join(",", json) + "]");
        }

        Run releaseRuns(String... runs) {
            return answer("GET", "actions/workflows/release.yml/runs?branch=v" + VERSION + "&per_page=100",
                    "{\"workflow_runs\": [" + String.join(",", runs) + "]}");
        }

        Run releaseHoldingNothing() {
            answer("GET", "releases/77/assets?per_page=100", "[]");
            return answer("GET", "releases/tags/v" + VERSION, "{\"draft\": false, \"id\": 77, \"assets\": []}");
        }

        /** The release, holding every asset its SHA256SUMS names or all but one of them. Its assets
         *  come in two pages, as gh --paginate writes them, one after the other; the release's own
         *  list of them holds the first page alone. */
        Run release(boolean complete) {
            answer("GET", "releases/assets/1", "0a  souther\n0b *souther.jar\n");
            answer("GET", "releases/assets/4", digest("the build") + "  central-bundle.zip\n");
            String first = "[{\"name\": \"SHA256SUMS\", \"id\": 1}, {\"name\": \"souther\", \"id\": 2}]";
            answer("GET", "releases/77/assets?per_page=100", first + "\n[%s{\"name\": \"central-bundle.zip.sha256\", \"id\": 4}]\n"
                    .formatted(complete ? "{\"name\": \"souther.jar\", \"id\": 3}, " : ""));
            return answer("GET", "releases/tags/v" + VERSION, "{\"draft\": false, \"id\": 77, \"assets\": " + first + "}");
        }

        /** Comments on the release pull request besides those already given, written by the releaser. */
        Run comments(String... said) {
            return commentsBy("releaser", said);
        }

        Run commentsBy(String login, String... said) {
            for (String each : said) {
                comments.add("{\"body\": \"" + each + "\", \"user\": {\"login\": \"" + login + "\"}}");
            }
            return answer("GET", "issues/9/comments?per_page=100", "[" + String.join(",", comments) + "]");
        }

        /** Runs of the tag that passed, each keeping a bundle that holds its build's text. The
         *  release records the digest of the one holding "the build". */
        Run bundles(Map<Integer, String> builds) {
            List<String> runs = new ArrayList<>();
            builds.keySet().stream().sorted().forEach(id -> {
                runs.add(run(id, "completed", "success", 1));
                keeps(id, builds.get(id));
            });
            return releaseRuns(runs.toArray(String[]::new));
        }

        /** Run {@code id} keeps a bundle for each of {@code builds}, one an attempt, however it
         *  ended, each on a page of its own as gh --paginate writes them. */
        Run keeps(int id, String... builds) {
            List<String> pages = new ArrayList<>();
            for (int attempt = 0; attempt < builds.length; attempt++) {
                int artifact = id * 10 + attempt;
                pages.add("{\"artifacts\": [{\"name\": \"central-bundle\", \"expired\": false, \"id\": " + artifact + "}]}");
                answer("GET", "actions/artifacts/" + artifact + "/zip", zipOf(builds[attempt]));
            }
            return answer("GET", "actions/runs/" + id + "/artifacts?per_page=100", String.join("\n", pages));
        }

        /** Maven Central's answer for the release's pom: {@code ""} for 200, or a status code. */
        Run onCentral(String answer) {
            write(central.resolve(POM.replace('/', '~')), answer);
            return this;
        }

        Ran step(String step, String version) {
            ProcessBuilder builder = new ProcessBuilder("/bin/bash", clone.resolve("bin/release-step").toString(), step, version)
                    .directory(here.toFile());
            Map<String, String> env = builder.environment();
            env.put("PATH", fakes + ":" + env.get("PATH"));
            env.put("FAKE_GH", github.toString());
            env.put("FAKE_CURL", central.toString());
            env.put("FAKE_LOG", log.toString());
            env.put("RELEASE_STEP_POLL", "0.01");
            env.put("RELEASE_STEP_WAIT", "0");
            env.putAll(environment);
            isolated(env);
            return Ran.of(builder);
        }

        List<String> calls() {
            Path calls = github.resolve("calls");
            return Files.exists(calls) ? lines(calls) : List.of();
        }

        /** What is answered after this is GitHub's answer the third time it is asked, so a step
         *  that waits asks twice before it sees the work done, and what it asks for only once is
         *  seen asked for once. The wait is long, as the answers end it. */
        Run fromTheThirdAsk() {
            ask = "#3";
            return env("RELEASE_STEP_WAIT", "60");
        }
    }

    /** What a run of the script printed and how it ended. */
    private record Ran(int status, String out, String err) {

        static Ran of(ProcessBuilder builder) {
            try {
                Path err = Files.createTempFile("release-step", ".err");
                try {
                    Process process = builder.redirectError(err.toFile()).start();
                    byte[] out = process.getInputStream().readAllBytes();
                    int status = process.waitFor();
                    return new Ran(status, new String(out, StandardCharsets.UTF_8), Files.readString(err));
                } finally {
                    Files.delete(err);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }

        Ran done(String says) {
            ended(0, out, "done: ", says);
            return this;
        }

        Ran stopped(String says) {
            ended(3, err, "stopped: ", says);
            return this;
        }

        Ran refused(String says) {
            ended(1, err, "refused: ", says);
            return this;
        }
        /** Ended with a failure of something it ran, which is not a refusal it wrote. */
        void failed() {
            ended(1, err, "failed: ", "ended with status");
        }

        private void ended(int expected, String where, String prefix, String says) {
            assertEquals(expected, status, shown());
            List<String> lines = where.lines().toList();
            assertFalse(lines.isEmpty(), shown());
            String last = lines.getLast();
            assertTrue(last.startsWith(prefix) && last.contains(says), shown());
        }

        private String shown() {
            return "exit " + status + "\n--- out\n" + out + "--- err\n" + err;
        }
    }

    /** A bare repository holding what a seed repository has, every branch and tag of it. */
    private record Origin(Path bare, String main, String develop) {

        static Origin of(Path seed, Path bare) {
            git(seed, "clone", "--quiet", "--bare", seed.toString(), bare.toString());
            return new Origin(bare, git(seed, "rev-parse", "main").strip(), git(seed, "rev-parse", "develop").strip());
        }

        Origin copy(Path to) {
            git(to.getParent(), "clone", "--quiet", "--bare", "--no-local", bare.toString(), to.toString());
            return new Origin(to, main, develop);
        }
    }

    private static void commit(Path repo, String message) {
        git(repo, "add", "-A");
        git(repo, "commit", "--quiet", "-m", message);
    }

    /** git with no configuration but this test's, so nothing of the machine's is run or asked. */
    private static String git(Path dir, String... args) {
        return git(Map.of(), dir, args);
    }

    private static String git(Map<String, String> env, Path dir, String... args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile());
        isolated(builder.environment());
        builder.environment().putAll(env);
        Ran ran = Ran.of(builder);
        if (ran.status() != 0) {
            throw new IllegalStateException(String.join(" ", command) + "\n" + ran.err());
        }
        return ran.out();
    }

    private static void isolated(Map<String, String> env) {
        env.put("GIT_CONFIG_GLOBAL", "/dev/null");
        env.put("GIT_CONFIG_NOSYSTEM", "1");
        env.put("GIT_AUTHOR_NAME", "release");
        env.put("GIT_AUTHOR_EMAIL", "release@example.test");
        env.put("GIT_COMMITTER_NAME", "release");
        env.put("GIT_COMMITTER_EMAIL", "release@example.test");
    }

    private static byte[] zipOf(String build) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("central-bundle.zip"));
            zip.write(build.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static String digest(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<String> lines(Path file) {
        try (Stream<String> lines = Files.lines(file)) {
            return lines.toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

    private static void mkdirs(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
