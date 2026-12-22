package souther.test;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What maven-repository-restore and maven-repository-save ask of the job that runs them, which
 * neither can tell from a job that failed.
 *
 * <p>The save reads what the restore of the job's cache recorded, under the cache's name, and where
 * it finds no record it saves nothing and says the job was not restored, which a job that failed
 * before its restore makes true. A save named otherwise than the job's restore would say the same on
 * every run of a job that was restored, and the cache would never be saved again; a restore with no
 * save after it would never be saved either, and a second save of one cache would save it twice. A
 * restore on a condition leaves the save of a run where it was skipped with no record, and a step
 * after the save downloads what is not saved, and a step before the restore may download what the
 * restore then lays a cache over, older than its record and so not counted. So in each job a cache
 * is restored once, with no condition, and saved once, as the job's last step; and before the last
 * restore, a job uses nothing but the other restores and the actions that put the job in place and
 * run no build, named in {@link #BEFORE_A_RESTORE}. A job that restores keeps no other cache of the
 * directory its cache is, or of one in it or around it: not {@code actions/setup-java}'s own, and
 * not one of {@code actions/cache}, either of which would restore over it and save it apart from the
 * job's save, in a step of the job or of a composite action of this repository a step uses, however
 * deep. Which steps resolve from Maven's repository is a question of what they run, which is not read
 * here; what is read is that every step but those runs between the restore and the save.
 *
 * <p>All of that is read of a job as it runs the steps: an action that restores or saves inside it
 * is refused, since what runs before and after it is not read. A fallback names a cache some job
 * restores, by the names its matrix gives it, so that a cache renamed is not one no restore finds.
 *
 * <p>The save is run where the job passed and where it failed, and not where it was cancelled, whose
 * downloads may have been cut anywhere: as its description says, with {@code success() ||
 * failure()}. That is the one condition taken. Whether another holds the same is a question of how
 * GitHub evaluates it, which a test reading the text could only answer by evaluating it again; a
 * condition that differs is refused, and changed here and in the description where it is meant to.
 */
class EveryMavenCacheSavedIsOneItsJobRestoredTest {

    private static final String RESTORE = "./.github/actions/maven-repository-restore";
    private static final String SAVE = "./.github/actions/maven-repository-save";

    /**
     * The actions a job may use before its last restore: they put the job in place, write nothing a
     * restore lays a cache over and build nothing. An artifact a job downloads is downloaded after.
     */
    private static final List<String> BEFORE_A_RESTORE = List.of("actions/checkout", "actions/setup-java");

    /** The actions that keep a cache of a directory a step names. */
    private static final List<String> CACHES = List.of("actions/cache", "actions/cache/restore", "actions/cache/save");

    /** A value of the job's matrix, by the names that lead to it. */
    private static final Pattern MATRIX_VALUE = Pattern.compile("\\$\\{\\{\\s*matrix\\.([A-Za-z0-9_.-]+)\\s*}}");

    /** The condition the save's description names, as {@link #read} reads it. */
    private static final String ON_A_PASSED_OR_FAILED_JOB = "success()||failure()";

    @Test
    void eachCacheAJobRestoresItSavesOnceAfterWhetherItPassedOrFailed() {
        Asked asked = asked(Workflow.everyOne(RepositoryLayout.ofWorkingDirectory().root()));
        assertTrue(asked.pairs() > 0, "no cache restored and saved: what is asked here asks nothing");
        assertEquals(List.of(), asked.wrong(),
                "restores and saves of a Maven cache that would not keep what a job downloaded");
    }

    @Test
    void aRestoreOrASaveOutOfItsPlaceIsRefused() {
        Workflow restore = Workflow.of(".github/actions/maven-repository-restore/action.yml", """
                inputs:
                  path:
                    default: ~/.m2/repository/cached
                runs:
                  using: composite
                  steps:
                    - uses: actions/cache/restore@v5
                """);
        Workflow wrapped = Workflow.of(".github/actions/wrapped/action.yml", """
                runs:
                  using: composite
                  steps:
                    - uses: %1$s/
                      with: { cache: wrapped }
                    - uses: %2$s
                      with: { cache: wrapped }
                """.formatted(RESTORE, SAVE));
        Workflow setup = Workflow.of(".github/actions/setup/action.yml", """
                runs:
                  using: composite
                  steps:
                    - uses: actions/setup-java@v5
                      with: { cache: maven }
                """);
        Workflow outer = Workflow.of(".github/actions/outer/action.yml", """
                runs:
                  using: composite
                  steps:
                    - uses: ./.github/actions/outer
                    - uses: ./.github/actions/setup
                """);
        Workflow cached = Workflow.of(".github/workflows/a.yml", """
                jobs:
                  whole:
                    strategy:
                      matrix:
                        shard: [{ name: a }, { name: b }]
                        include:
                          - shard: { name: d }
                    steps:
                      - uses: %1$s
                        with: { cache: 'whole-${{ matrix.shard.name }}' }
                      - uses: actions/setup-java@v5
                        with: { cache: maven }
                      - run: mvn verify
                      - uses: ./.github/actions/outer/
                      - if: ${{ Success() || failure() }}
                        uses: %2$s
                        with: { cache: 'whole-${{ matrix.shard.name }}' }
                  others:
                    steps:
                      - uses: actions/setup-java@v5
                        with: { cache: maven }
                      - uses: actions/cache@v5
                        with: { path: ~/.m2/repository }
                  conditioned:
                    steps:
                      - if: false
                        uses: %1$s
                        with: { cache: conditioned, fallback: whole-b }
                      - run: mvn verify
                      - if: always()
                        uses: %2$s/
                        with: { cache: conditioned }
                  early:
                    steps:
                      - uses: %1$s
                        with: { cache: early, fallback: whole-c }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: early }
                      - run: mvn verify
                  twice:
                    steps:
                      - uses: %1$s
                        with: { cache: twice }
                      - uses: %1$s
                        with: { cache: twice }
                      - uses: %1$s
                        with: { cache: never }
                      - uses: actions/cache/restore@v5
                        with:
                          path: |
                            ~/go
                            ~/.m2/repository/cached/t
                      - uses: actions/cache@v5
                        with: { path: ~/.m2 }
                      - uses: actions/cache@v5
                        with: { path: ~/.m2/repository/cachedness }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: twice }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: twice }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: unrestored }
                  late:
                    steps:
                      - uses: actions/checkout@v5
                      - uses: actions/setup-java@v5
                      - uses: actions/download-artifact@v5
                        with: { path: dist }
                      - run: mvn verify
                      - uses: actions/setup-java@v5
                        with: { cache: maven }
                      - uses: ./.github/actions/build
                      - uses: actions/download-artifact@v5
                      - uses: actions/checkout
                      - uses: %1$s
                        with: { cache: late }
                      - run: mvn verify
                      - uses: %1$s
                        with: { cache: later, path: ~/elsewhere, fallback: whole-d }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: late }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: later }
                """.formatted(RESTORE, SAVE));
        String before = ": runs before the restore, and what it downloads is not saved";
        String overlaid = ": a cache of its own of the directory a Maven cache of the job is, restored and saved apart from it";
        assertEquals(new Asked(List.of(
                ".github/actions/wrapped/action.yml steps[0]: " + RESTORE + "/: restores or saves a Maven cache inside an action, where what runs around it is not read",
                ".github/actions/wrapped/action.yml steps[1]: " + SAVE + ": restores or saves a Maven cache inside an action, where what runs around it is not read",
                ".github/workflows/a.yml whole steps[1]: actions/setup-java@v5" + overlaid,
                ".github/workflows/a.yml whole steps[3]: ./.github/actions/outer/" + overlaid,
                ".github/workflows/a.yml conditioned steps[0]: " + RESTORE + ": restores conditioned on a condition: if: false",
                ".github/workflows/a.yml conditioned steps[2]: " + SAVE + "/: run on another condition than success() || failure(): if: always()",
                ".github/workflows/a.yml early: a step runs after the save of a cache, and what it downloads is not saved",
                ".github/workflows/a.yml twice steps[1]: " + RESTORE + ": restores twice a second time",
                ".github/workflows/a.yml twice steps[7]: " + SAVE + ": saves twice a second time",
                ".github/workflows/a.yml twice steps[3]: actions/cache/restore@v5" + overlaid,
                ".github/workflows/a.yml twice steps[4]: actions/cache@v5" + overlaid,
                ".github/workflows/a.yml twice: restores never, and saves it nowhere after",
                ".github/workflows/a.yml twice: a step runs after the save of a cache, and what it downloads is not saved",
                ".github/workflows/a.yml twice: saves unrestored, which it did not restore before",
                ".github/workflows/a.yml late steps[4]: actions/setup-java@v5" + overlaid,
                ".github/workflows/a.yml late steps[2]: actions/download-artifact@v5" + before,
                ".github/workflows/a.yml late steps[3]: mvn verify" + before,
                ".github/workflows/a.yml late steps[5]: ./.github/actions/build" + before,
                ".github/workflows/a.yml late steps[6]: actions/download-artifact@v5" + before,
                ".github/workflows/a.yml late steps[7]: actions/checkout" + before,
                ".github/workflows/a.yml late steps[9]: mvn verify" + before,
                ".github/workflows/a.yml early steps[0]: " + RESTORE + ": falls back on whole-c, which no job restores"), 6),
                asked(List.of(restore, wrapped, setup, outer, cached)));
    }

    /** What is wrong of the restores and saves of <workflows>, and how many caches are kept as they are to be. */
    private record Asked(List<String> wrong, int pairs) {
    }

    private static Asked asked(List<Workflow> workflows) {
        List<String> wrong = new ArrayList<>();
        int pairs = 0;
        Object byDefault = workflows.stream().filter(it -> it.name().equals(RESTORE.substring(2) + "/action.yml"))
                .map(it -> it.inputDefault("path")).findFirst().orElse(null);
        Map<String, Workflow> actions = new LinkedHashMap<>();
        workflows.stream().filter(Workflow::isAction).forEach(it -> actions.put(it.usedAs(), it));
        Set<String> names = new LinkedHashSet<>();
        Map<String, Workflow.Step> fallbacks = new LinkedHashMap<>();
        for (Workflow workflow : workflows) {
            if (workflow.isAction()) {
                for (Workflow.Step step : workflow.steps()) {
                    if (step.uses(RESTORE) || step.uses(SAVE)) {
                        wrong.add(step.where() + ": restores or saves a Maven cache inside an action, where what runs around it is not read");
                    }
                }
            }
            for (Workflow.Job job : workflow.jobs()) {
                Map<Object, Integer> restored = new LinkedHashMap<>();
                Map<Object, Integer> saved = new LinkedHashMap<>();
                List<String> directories = new ArrayList<>();
                List<Workflow.Step> steps = job.steps();
                for (int at = 0; at < steps.size(); at++) {
                    Workflow.Step step = steps.get(at);
                    Object cache = step.with().get("cache");
                    if (step.uses(RESTORE)) {
                        names.addAll(namesOf(job, cache == null ? "" : String.valueOf(cache)));
                        Object fallback = step.with().get("fallback");
                        if (fallback != null && !String.valueOf(fallback).isEmpty()) {
                            fallbacks.put(String.valueOf(fallback), step);
                        }
                        Object path = step.with().containsKey("path") ? step.with().get("path") : byDefault;
                        directories.add(path == null ? "" : String.valueOf(path));
                        if (restored.putIfAbsent(cache, at) != null) {
                            wrong.add(step.where() + ": restores " + cache + " a second time");
                        }
                        if (step.yaml().containsKey("if")) {
                            wrong.add(step.where() + ": restores " + cache + " on a condition: if: " + step.condition());
                        }
                    } else if (step.uses(SAVE)) {
                        if (saved.putIfAbsent(cache, at) != null) {
                            wrong.add(step.where() + ": saves " + cache + " a second time");
                        }
                        if (!ON_A_PASSED_OR_FAILED_JOB.equals(read(step.condition()))) {
                            wrong.add(step.where() + ": run on another condition than success() || failure(): if: "
                                    + step.condition());
                        }
                    }
                }
                if (!restored.isEmpty()) {
                    for (Workflow.Step step : steps) {
                        if (keepsACacheOf(step, directories, actions, new LinkedHashSet<>())) {
                            wrong.add(step.where() + ": a cache of its own of the directory a Maven cache of the job is,"
                                    + " restored and saved apart from it");
                        }
                    }
                }
                int last = restored.values().stream().max(Integer::compare).orElse(0);
                for (Workflow.Step step : steps.subList(0, last)) {
                    if (!step.uses(RESTORE) && BEFORE_A_RESTORE.stream().noneMatch(step::uses)) {
                        wrong.add(step.where() + ": runs before the restore, and what it downloads is not saved");
                    }
                }
                restored.forEach((cache, at) -> {
                    if (!saved.containsKey(cache)) {
                        wrong.add(job.where() + ": restores " + cache + ", and saves it nowhere after");
                    }
                });
                List<Integer> saves = saved.values().stream().sorted().toList();
                for (int at = 0; at < saves.size(); at++) {
                    if (saves.get(at) != steps.size() - saves.size() + at) {
                        wrong.add(job.where() + ": a step runs after the save of a cache, and what it downloads is not saved");
                        break;
                    }
                }
                for (Map.Entry<Object, Integer> save : saved.entrySet()) {
                    Integer restore = restored.get(save.getKey());
                    if (restore == null || restore > save.getValue()) {
                        wrong.add(job.where() + ": saves " + save.getKey() + ", which it did not restore before");
                    } else {
                        pairs++;
                    }
                }
            }
        }
        fallbacks.forEach((fallback, step) -> {
            if (!names.contains(fallback)) {
                wrong.add(step.where() + ": falls back on " + fallback + ", which no job restores");
            }
        });
        return new Asked(wrong, pairs);
    }

    /**
     * Whether <step> keeps a cache of its own of one of <directories>, a Maven cache's, or of one in
     * it or around it: {@code actions/setup-java} with a cache, which keeps all of
     * {@code ~/.m2/repository}, or a cache of {@link #CACHES} with a path, of the lines it names, one
     * of those or within or around one, a path read as written, by whole names between {@code /}; or
     * it uses an action of <actions>, by what a step writes to use it, a step of which does, however
     * deep, each action read once.
     */
    private static boolean keepsACacheOf(Workflow.Step step, List<String> directories, Map<String, Workflow> actions,
                                         Set<String> read) {
        if (step.uses(RESTORE) || step.uses(SAVE)) {
            return false;
        }
        Workflow action = actions.get(step.uses().replaceAll("/+$", ""));
        if (action != null) {
            return read.add(action.usedAs())
                    && action.steps().stream().anyMatch(it -> keepsACacheOf(it, directories, actions, read));
        }
        if (step.uses("actions/setup-java")) {
            return step.with().containsKey("cache");
        }
        if (CACHES.stream().noneMatch(step::uses)) {
            return false;
        }
        return String.valueOf(step.with().getOrDefault("path", "")).lines().map(String::strip)
                .filter(it -> !it.isEmpty())
                .anyMatch(path -> directories.stream().anyMatch(it -> within(path, it) || within(it, path)));
    }

    /** Whether <path> is <directory> or a path in it, by whole names. */
    private static boolean within(String path, String directory) {
        String inner = path.replaceAll("/+$", "");
        String outer = directory.replaceAll("/+$", "");
        return inner.equals(outer) || inner.startsWith(outer + "/");
    }

    /**
     * The names <cache>, as a restore of <job> writes it, stands for: each a value of the job's
     * matrix gives a {@code ${{ matrix.<name>... }}} in it, from its lists and what it includes, and
     * the name as written where it reads none.
     */
    private static List<String> namesOf(Workflow.Job job, String cache) {
        Matcher reference = MATRIX_VALUE.matcher(cache);
        if (!reference.find()) {
            return List.of(cache);
        }
        Object strategy = job.yaml().get("strategy");
        Object matrix = strategy instanceof Map<?, ?> map ? map.get("matrix") : null;
        if (!(matrix instanceof Map<?, ?> values)) {
            return List.of();
        }
        String[] path = reference.group(1).split("\\.");
        List<Object> found = new ArrayList<>();
        if (values.get(path[0]) instanceof List<?> listed) {
            found.addAll(listed);
        } else if (values.get(path[0]) != null) {
            found.add(values.get(path[0]));
        }
        if (values.get("include") instanceof List<?> included) {
            for (Object entry : included) {
                if (entry instanceof Map<?, ?> each && each.get(path[0]) != null) {
                    found.add(each.get(path[0]));
                }
            }
        }
        List<String> names = new ArrayList<>();
        for (Object value : found) {
            Object at = value;
            for (int deeper = 1; deeper < path.length && at != null; deeper++) {
                at = at instanceof Map<?, ?> fields ? fields.get(path[deeper]) : null;
            }
            if (at != null) {
                String name = cache.substring(0, reference.start()) + at + cache.substring(reference.end());
                names.addAll(namesOf(job, name));
            }
        }
        return List.copyOf(names);
    }

    /**
     * <condition> as GitHub reads its words: with no space, whose names are of any case, and the
     * same in {@code ${{ }}} as bare.
     */
    private static String read(String condition) {
        String read = condition.replaceAll("\\s", "").toLowerCase(Locale.ROOT);
        return (read.startsWith("${{") && read.endsWith("}}")) ? read.substring(3, read.length() - 2) : read;
    }
}
