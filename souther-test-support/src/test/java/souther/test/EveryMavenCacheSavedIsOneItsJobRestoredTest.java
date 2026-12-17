package souther.test;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What maven-repository-save asks of the job that runs it, which it cannot tell from a job that
 * failed.
 *
 * <p>It reads what the restore of the job's cache recorded, under the cache's name, and where it
 * finds no record it saves nothing and says the job was not restored, which a job that failed before
 * its restore makes true. A save named otherwise than the job's restore would say the same on every
 * run of a job that was restored, and the cache would never be saved again. So the save names a cache
 * the same job restored, earlier.
 *
 * <p>It is there to keep what a job downloaded before it failed. A save with no condition runs only
 * where every step before it passed, and a job that failed would start from nothing again on every
 * run. So it is run on a failed job too: its condition asks {@code failure()}, {@code always()} or
 * {@code !cancelled()}.
 */
class EveryMavenCacheSavedIsOneItsJobRestoredTest {

    private static final String RESTORE = "./.github/actions/maven-repository-restore";
    private static final String SAVE = "./.github/actions/maven-repository-save";

    @Test
    void everySaveIsOfACacheItsJobRestoredBeforeAndRunsOnAFailedJob() {
        List<String> wrong = new ArrayList<>();
        int saves = 0;
        for (Workflow workflow : Workflow.everyOne(RepositoryLayout.ofWorkingDirectory().root())) {
            for (Workflow.Job job : workflow.jobs()) {
                List<Object> restored = new ArrayList<>();
                for (Workflow.Step step : job.steps()) {
                    if (step.uses(RESTORE)) {
                        restored.add(step.with().get("cache"));
                    } else if (step.uses(SAVE)) {
                        saves++;
                        if (!restored.contains(step.with().get("cache"))) {
                            wrong.add(step.where() + ": saves " + step.with().get("cache") + ", which the job did not restore before");
                        }
                        if (!runsOnAFailedJob(step.condition())) {
                            wrong.add(step.where() + ": not run on a failed job: if: " + step.condition());
                        }
                    }
                }
            }
        }
        assertTrue(saves > 0, "no save of a Maven cache found: what is asked here asks nothing");
        assertEquals(List.of(), wrong, "saves of a Maven cache that would not save what a job downloaded");
    }

    private static boolean runsOnAFailedJob(String condition) {
        String asked = condition.toLowerCase(Locale.ROOT).replaceAll("\\s", "");
        return asked.contains("failure()") || asked.contains("always()") || asked.contains("!cancelled()");
    }
}
