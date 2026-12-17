package souther.test;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
 * after the save downloads what is not saved. So in each job a cache is restored once, with no
 * condition, and saved once, as the job's last step: every step of the job runs between the two.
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
    void aRestoreOnAConditionAndAStepAfterTheSaveAreRefused() {
        Workflow cached = Workflow.of(".github/workflows/a.yml", """
                jobs:
                  whole:
                    steps:
                      - uses: %1$s
                        with: { cache: whole }
                      - run: mvn verify
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: whole }
                  conditioned:
                    steps:
                      - if: false
                        uses: %1$s
                        with: { cache: conditioned }
                      - run: mvn verify
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: conditioned }
                  early:
                    steps:
                      - uses: %1$s
                        with: { cache: early }
                      - if: success() || failure()
                        uses: %2$s
                        with: { cache: early }
                      - run: mvn verify
                """.formatted(RESTORE, SAVE));
        assertEquals(new Asked(List.of(
                ".github/workflows/a.yml conditioned steps[0]: " + RESTORE + ": restores conditioned on a condition: if: false",
                ".github/workflows/a.yml early: a step runs after the save of a cache, and what it downloads is not saved"), 3),
                asked(List.of(cached)));
    }

    /** What is wrong of the restores and saves of <workflows>, and how many caches are kept as they are to be. */
    private record Asked(List<String> wrong, int pairs) {
    }

    private static Asked asked(List<Workflow> workflows) {
        List<String> wrong = new ArrayList<>();
        int pairs = 0;
        for (Workflow workflow : workflows) {
            for (Workflow.Job job : workflow.jobs()) {
                Map<Object, Integer> restored = new LinkedHashMap<>();
                Map<Object, Integer> saved = new LinkedHashMap<>();
                List<Workflow.Step> steps = job.steps();
                for (int at = 0; at < steps.size(); at++) {
                    Workflow.Step step = steps.get(at);
                    Object cache = step.with().get("cache");
                    if (step.uses(RESTORE)) {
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
        return new Asked(wrong, pairs);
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
