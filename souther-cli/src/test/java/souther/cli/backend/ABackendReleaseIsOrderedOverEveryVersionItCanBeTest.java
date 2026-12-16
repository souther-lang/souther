package souther.cli.backend;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A backend is released under the version of the Souther it is built against, and a fix to the
 * backend alone under that version and {@code -N}; so the versions a backend can be published under
 * are the Souther releases and candidates {@code bin/version.ere} admits, and a release followed by
 * {@code -N}. Snapshots are not published where a backend is fetched from.
 *
 * <p>The order is asked of every pair the small numbers below make, not of versions picked out of
 * them: numbers of one and two digits meet in every place, so a comparison of text where numbers
 * are meant is caught wherever it is.
 */
class ABackendReleaseIsOrderedOverEveryVersionItCanBeTest {

    /** In the order they are released in: by their numbers, and within one number the candidates by
     *  their number, then the release, then the fixes to the backend alone by theirs. */
    private static List<String> ascending() {
        List<String> versions = new ArrayList<>();
        for (String numbers : List.of("0.9.0", "0.9.10", "0.10.0", "0.10.9", "1.0.0", "9.0.0",
                "10.0.0")) {
            for (int candidate : new int[]{1, 2, 9, 10}) {
                versions.add(numbers + "-rc" + candidate);
            }
            versions.add(numbers);
            for (int fix : new int[]{1, 2, 9, 10}) {
                versions.add(numbers + "-" + fix);
            }
        }
        return versions;
    }

    @Test
    void everyPairIsOrderedAsItWasReleased() {
        List<String> versions = ascending();
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            for (int j = i + 1; j < versions.size(); j++) {
                String earlier = versions.get(i);
                String later = versions.get(j);
                if (Central.RELEASE_ORDER.compare(earlier, later) >= 0
                        || Central.RELEASE_ORDER.compare(later, earlier) <= 0) {
                    wrong.add(earlier + " is not below " + later);
                }
            }
        }
        assertEquals(List.of(), wrong);
    }
}
