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
 * save after it would never be saved either, and a second save of one cache would save it twice. So
 * in each job a cache is restored once and saved once, after.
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
        List<String> wrong = new ArrayList<>();
        int pairs = 0;
        for (Workflow workflow : Workflow.everyOne(RepositoryLayout.ofWorkingDirectory().root())) {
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
        assertTrue(pairs > 0, "no cache restored and saved: what is asked here asks nothing");
        assertEquals(List.of(), wrong, "restores and saves of a Maven cache that would not keep what a job downloaded");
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
