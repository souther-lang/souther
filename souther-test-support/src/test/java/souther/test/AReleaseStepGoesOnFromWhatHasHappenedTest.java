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
 * as the real ones are what the commit carries: one writes the version, the other writes down what
 * it was given, runs what it is told to run before uploading, and writes down what GitHub had been
 * told by the upload. {@code FAKE_FAILS} makes one of them fail.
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
    private static final String POM = "https://repo1.maven.org/maven2/org/souther-lang/souther-compiler/"
            + VERSION + "/souther-compiler-" + VERSION + ".pom";

    private static final String SET_VERSION = """
            #!/usr/bin/env bash
            set -euo pipefail
            [ "${FAKE_FAILS:-}" != set-version ]
            top="$(dirname "$(dirname "$0")")"
            printf '<project>\\n    <version>%s</version>\\n</project>\\n' "$1" > "$top/pom.xml"
            if [ "${FAKE_SETS_MORE:-}" = true ]; then
                printf 'and more\\n' >> "$top/docs/releases/0.5.2.md"
            fi
            """;

    private static final String PUBLISH = """
            #!/usr/bin/env bash
            set -euo pipefail
            test -f "$1"
            printf 'given %s\\n' "$1" >> "$FAKE_LOG/published"
            [ "${FAKE_FAILS:-}" != before-upload ]
            "$SOUTHER_BEFORE_UPLOAD"
            touch "$FAKE_GH/calls"
            cp "$FAKE_GH/calls" "$FAKE_LOG/calls-at-upload"
            printf 'uploaded\\n' >> "$FAKE_LOG/published"
            [ "${FAKE_FAILS:-}" != upload ]
            """;

    private static final String GH = """
            #!/usr/bin/env bash
            # gh api, answered from the files under $FAKE_GH/<method>/, named for the path with / as ~.
            # Every call that changes something is written down in $FAKE_GH/calls, every other in
            # $FAKE_GH/asked.
            set -euo pipefail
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
            # A comment, once made, is among the comments GitHub gives.
            if [ "$method" = POST ] && [ "${path%/comments}" != "$path" ]; then
                list="$FAKE_GH/GET/$(printf '%s?per_page=100' "$path" | tr / '~')"
                [ -f "$list" ] || echo '[]' > "$list"
                jq -c --arg body "${fields# body=}" '. + [{body: $body}]' "$list" > "$list.new"
                mv "$list.new" "$list"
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
        write(seed.resolve("souther-compiler/pom.xml"), pom("0.5.0"));
        write(seed.resolve("souther-compiler/src/main/resources/souther/adequacy-schema-0.json"), "{\"old\": true}\n");
        write(seed.resolve("souther-compiler/src/main/resources/souther/adequacy-schema-1.json"), "{}\n");
        write(seed.resolve("souther-compiler/src/main/java/souther/compiler/report/AdequacyReport.java"),
                "class AdequacyReport {\n    static final int SCHEMA_VERSION = 1;\n}\n");
        executable(seed.resolve("bin/set-version.sh"), SET_VERSION);
        executable(seed.resolve("bin/publish-to-central.sh"), PUBLISH);
        executable(seed.resolve("bin/release-step"),
                read(RepositoryLayout.ofWorkingDirectory().root().resolve("bin/release-step")));
        commit(seed, "released 0.5.0");
        git(seed, "switch", "--quiet", "-c", "develop");
        write(seed.resolve("pom.xml"), pom(VERSION + "-SNAPSHOT"));
        write(seed.resolve("souther-compiler/pom.xml"), pom(VERSION + "-SNAPSHOT"));
        write(seed.resolve("docs/releases/" + VERSION + ".md"), "What 0.5.1 is for.\n");
        write(seed.resolve("docs/releases/0.5.2.md"), "What 0.5.2 is for.\n");
        commit(seed, "notes");
        seeded = Origin.of(seed, shared.resolve("seeded.git"));

        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther 0.5.1", "develop");
        merged = Origin.of(seed, shared.resolve("merged.git"));

        // What bin/set-version.sh changes: the poms' versions, and the schema kept for the release.
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("souther-compiler/pom.xml"), pom(VERSION));
        write(seed.resolve("souther-compiler/src/test/resources/souther/compiler/schema/released/"
                + VERSION + "/adequacy-schema-1.json"), "{}\n");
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
    void aVersionDevelopHasNoNotesForIsRefused() {
        new Run(seeded).step("check", "0.5.3").refused("develop has no notes for 0.5.3");
    }

    @Test
    void aVersionDevelopIsNotTheSnapshotOfIsRefused() {
        new Run(seeded).step("check", "0.5.2").refused("develop is at 0.5.1-SNAPSHOT");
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
        assertEquals(1, calls.size(), calls::toString);
        assertTrue(calls.getFirst().startsWith("POST " + API + "pulls title=Souther 0.5.1 head=develop base=main"),
                calls::toString);
        assertTrue(calls.getFirst().contains("release-step-checked: " + seeded.develop), calls::toString);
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
        List<String> calls = run.calls();
        assertEquals(1, calls.size(), calls::toString);
        assertTrue(calls.getFirst().startsWith("PATCH " + API + "pulls/9 body="), calls::toString);
        assertTrue(calls.getFirst().contains("release-step-checked: " + seeded.develop), calls::toString);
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
                .step("pr", VERSION).done("#9 is merged at " + merged.develop);
    }

    @Test
    void aPullRequestMergedAtAnotherCommitIsRefused() {
        new Run(merged).pulls(pull("closed", merged.develop, seeded.main, merged.main))
                .step("pr", VERSION).refused("#9 was merged at " + merged.develop);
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
    void aMainAtAnotherVersionIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom("0.7.0"));
        commit(seed, "another version");
        new Run(Origin.of(seed, here.resolve("other.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("set-version", VERSION).refused("main is at 0.7.0, which is neither");
    }

    @Test
    void theVersionIsSetOnMainAndPushed() {
        Origin origin = merged.copy(here.resolve("origin.git"));
        Run run = new Run(origin).pulls(pull("closed", merged.develop, merged.develop, merged.main));
        run.step("set-version", VERSION).done("main is at " + VERSION);
        String git = "--git-dir=" + origin.bare;
        assertEquals(pom(VERSION), git(here, git, "show", "main:pom.xml"));
        assertEquals("Bump the reactor to " + VERSION, git(here, git, "log", "-1", "--format=%s", "main").strip());
        assertEquals(merged.main, git(here, git, "rev-parse", "main~1").strip());
    }

    @Test
    void aSetVersionThatChangesMoreThanTheVersionPushesNothing() {
        Origin origin = merged.copy(here.resolve("origin.git"));
        new Run(origin).pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .env("FAKE_SETS_MORE", "true").step("set-version", VERSION)
                .refused("changes docs/releases/0.5.2.md, which setting the version does not");
        assertEquals(merged.main, git(here, "--git-dir=" + origin.bare, "rev-parse", "main").strip());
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
        write(seed.resolve("pom.xml"), pom(VERSION));
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("after.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("is not made on the merge of the release pull request, " + merged.main);
    }

    @Test
    void aBumpThatChangesAFileSettingTheVersionDoesNotIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("hotfix"), "in with the bump\n");
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("extra.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("changes hotfix, which setting the version does not");
    }

    @Test
    void aBumpThatChangesALineOfAPomBesidesTheVersionIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom(VERSION).replace("</project>", "    <packaging>pom</packaging>\n</project>"));
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("pom-line.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("changes pom.xml other than by setting each");
    }

    @Test
    void aBumpThatAddsALineOfTheVersionIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom(VERSION).replace("</project>",
                "    <plugin>\n        <version>" + VERSION + "</version>\n    </plugin>\n</project>"));
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("added.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("changes pom.xml other than by setting each");
    }

    @Test
    void aBumpThatKeepsASchemaOtherThanTheOneTheCompilerWritesIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("souther-compiler/src/test/resources/souther/compiler/schema/released/"
                + VERSION + "/adequacy-schema-0.json"), "{\"old\": true}\n");
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("older.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("changes souther-compiler/src/test/resources/souther/compiler/schema/released/"
                        + VERSION + "/adequacy-schema-0.json, which setting the version does not");
    }

    @Test
    void aBumpThatRaisesTheVersionOfADependencyIsRefused() {
        Path seed = from(seeded, "develop");
        write(seed.resolve("souther-compiler/pom.xml"), pom(VERSION + "-SNAPSHOT").replace("</project>",
                "    <dependency>\n        <version>1.0</version>\n    </dependency>\n</project>"));
        commit(seed, "a dependency");
        git(seed, "switch", "--quiet", "main");
        git(seed, "merge", "--quiet", "--no-ff", "-m", "Souther " + VERSION, "develop");
        Origin depending = Origin.of(seed, here.resolve("depending.git"));
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("souther-compiler/pom.xml"), pom(VERSION).replace("</project>",
                "    <dependency>\n        <version>2.0</version>\n    </dependency>\n</project>"));
        commit(seed, "Bump the reactor to " + VERSION);
        Run run = new Run(Origin.of(seed, here.resolve("raised.git")))
                .pulls(pull("closed", depending.develop, depending.develop, depending.main));
        // What the clone makes of a diff is not what is compared.
        git(run.clone, "config", "color.ui", "always");
        write(run.clone.resolve(".git/info/attributes"), "pom.xml -diff\n");
        run.step("tag", VERSION).refused("changes souther-compiler/pom.xml other than by setting each");
    }

    @Test
    void aBumpThatKeepsASchemaTheCompilerDoesNotShipIsRefused() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("souther-compiler/src/test/resources/souther/compiler/schema/released/"
                + VERSION + "/adequacy-schema-1.json"), "{\"type\": \"object\"}\n");
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("schema.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("tag", VERSION).refused("which is not the schema the compiler ships");
    }

    @Test
    void aBumpThatChangesAFileSettingTheVersionDoesNotIsNotSaidToHaveSetIt() {
        Path seed = from(merged, "main");
        write(seed.resolve("pom.xml"), pom(VERSION));
        write(seed.resolve("hotfix"), "in with the bump\n");
        commit(seed, "Bump the reactor to " + VERSION);
        new Run(Origin.of(seed, here.resolve("extra.git")))
                .pulls(pull("closed", merged.develop, merged.develop, merged.main))
                .step("set-version", VERSION).refused("changes hotfix, which setting the version does not");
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
        Run run = released().releaseRuns(run(5, "completed", "success", 1)).release(true);
        run.step("build", VERSION).done("holds every asset");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aReleaseMissingAnAssetWithNoRunGoingOnIsRefused() {
        Run run = released().releaseRuns(run(5, "completed", "failure", 1)).release(false);
        run.step("build", VERSION).refused("the release v" + VERSION + " holds some of its assets");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void aRunThatFailedHasItsFailedJobsRunAgainOnce() {
        Run run = released().releaseRuns(run(5, "completed", "failure", 1))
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
        Run run = released().releaseRuns()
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
        assertEquals(2, published.size(), published::toString);
        assertTrue(published.get(0).startsWith("given ") && published.get(0).endsWith("/6/central-bundle.zip"),
                published::toString);
        assertEquals("uploaded", published.get(1));
        assertEquals(List.of(comment(uploading())), lines(run.log.resolve("calls-at-upload")),
                "the upload is said before it starts");
        assertEquals(List.of(comment(uploading()), comment(published())), run.calls());
    }

    @Test
    void aPublishThatFailsBeforeUploadingLeavesNothingSaid() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_FAILS", "before-upload");
        run.step("central", VERSION).refused("failed before it uploaded anything");
        assertEquals(List.of(), run.calls());
    }

    @Test
    void anUploadThatFailsSaysWhereToLookAndIsNotSaidToBePublished() {
        Run run = released().release(true).comments().bundles(Map.of(6, "the build")).env("FAKE_FAILS", "upload");
        run.step("central", VERSION).refused("the upload of souther-" + VERSION + " did not end as published");
        assertEquals(List.of(comment(uploading())), run.calls());
    }

    @Test
    void noRunKeepingTheRecordedBundleIsRefusedBeforeAnythingIsSaid() {
        Run run = released().release(true).comments().bundles(Map.of(5, "another build"));
        run.step("central", VERSION).refused("no run of v" + VERSION + " kept the bundle the release records");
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
                .step("develop", VERSION).refused("develop holds v" + VERSION + " and is at " + VERSION);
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

    private static String pull(String state, String head, String checked, String merge) {
        return """
                {"number": 9, "title": "Souther %s", "state": "%s", "merged_at": %s,
                 "head": {"sha": "%s"}, "merge_commit_sha": %s, "html_url": "https://github.test/pull/9",
                 "body": "The notes.\\r\\n\\r\\nrelease-step-checked: %s"}
                """.formatted(VERSION, state, merge == null ? "null" : "\"2026-12-20T00:00:00Z\"", head,
                merge == null ? "null" : "\"" + merge + "\"", checked);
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

    private static String published() {
        return "release-step: Maven Central has published souther-" + VERSION;
    }

    private static String comment(String body) {
        return "POST " + API + "issues/9/comments body=" + body;
    }

    private static String pom(String version) {
        return "<project>\n    <version>" + version + "</version>\n</project>\n";
    }

    /** One run of the script: a clone of an origin, and the GitHub and Maven Central it sees. */
    private final class Run {

        final Path clone;
        final Path github;
        final Path central;
        final Path log;
        private final Map<String, String> environment = new HashMap<>();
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
            return answer("GET", "actions/workflows/ci.yml/runs?event=push&head_sha=" + seeded.develop + "&per_page=20",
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

        Run pulls(String... pulls) {
            return answer("GET", "pulls?state=all&base=main&head=souther-lang:develop&per_page=100",
                    "[" + String.join(",", pulls) + "]");
        }

        Run releaseRuns(String... runs) {
            return answer("GET", "actions/workflows/release.yml/runs?branch=v" + VERSION + "&per_page=20",
                    "{\"workflow_runs\": [" + String.join(",", runs) + "]}");
        }

        Run releaseHoldingNothing() {
            return answer("GET", "releases/tags/v" + VERSION, "{\"draft\": false, \"assets\": []}");
        }

        /** The release, holding every asset its SHA256SUMS names or all but one of them. */
        Run release(boolean complete) {
            answer("GET", "releases/assets/1", "0a  souther\n0b *souther.jar\n");
            answer("GET", "releases/assets/4", digest("the build") + "  central-bundle.zip\n");
            return answer("GET", "releases/tags/v" + VERSION, """
                    {"draft": false, "assets": [{"name": "SHA256SUMS", "id": 1}, {"name": "souther", "id": 2},
                     %s{"name": "central-bundle.zip.sha256", "id": 4}]}
                    """.formatted(complete ? "{\"name\": \"souther.jar\", \"id\": 3}, " : ""));
        }

        Run comments(String... said) {
            List<String> comments = new ArrayList<>();
            for (String each : said) {
                comments.add("{\"body\": \"" + each + "\"}");
            }
            return answer("GET", "issues/9/comments?per_page=100", "[" + String.join(",", comments) + "]");
        }

        /** Runs of the tag that passed, each keeping a bundle that holds its build's text. The
         *  release records the digest of the one holding "the build". */
        Run bundles(Map<Integer, String> builds) {
            List<String> runs = new ArrayList<>();
            builds.keySet().stream().sorted().forEach(id -> {
                runs.add(run(id, "completed", "success", 1));
                answer("GET", "actions/runs/" + id + "/artifacts",
                        "{\"artifacts\": [{\"name\": \"central-bundle\", \"expired\": false, \"id\": " + (id * 10) + "}]}");
                answer("GET", "actions/artifacts/" + (id * 10) + "/zip", zipOf(builds.get(id)));
            });
            return releaseRuns(runs.toArray(String[]::new));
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
            env.put("RELEASE_STEP_POLL", "0");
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

        void done(String says) {
            ended(0, out, "done: ", says);
        }

        void stopped(String says) {
            ended(3, err, "stopped: ", says);
        }

        void refused(String says) {
            ended(1, err, "refused: ", says);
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
