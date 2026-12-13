package souther.cli;

import org.junit.jupiter.api.Test;
import souther.test.RepositoryLayout;

import java.nio.file.Files;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The version the reactor is built at is one {@code bin/version.ere} admits: three numbers, then
 * {@code -rcN}, {@code -SNAPSHOT} or nothing. The Linux packages and the Windows archives are named
 * and ordered by a spelling defined on those versions alone, and each refuses any other; this is
 * where a version outside them is refused first, on the change that sets it, rather than at the
 * release that would publish it.
 */
class TheVersionIsOneTheDistributionsAreDefinedOnTest {

    private static final RepositoryLayout LAYOUT = RepositoryLayout.ofWorkingDirectory();

    @Test
    void theReactorsVersionIsASoutherVersion() throws Exception {
        Pattern grammar = grammar();
        String version = LAYOUT.rootVersion();

        assertTrue(grammar.matcher(version).matches(),
                version + " is not a version the distributions can be named by");
    }

    /** The control: the grammar is read, and refuses the spellings it exists to refuse. */
    @Test
    void theGrammarRefusesWhatTheDistributionsCannotOrder() throws Exception {
        Pattern grammar = grammar();
        for (String admitted : List.of("0.6.0", "0.6.0-rc1", "0.6.0-rc10", "0.6.0-SNAPSHOT",
                "10.0.0")) {
            assertTrue(grammar.matcher(admitted).matches(), admitted);
        }
        for (String refused : List.of("0.6.0-rc.1", "0.6.0-1", "0.6.0-RC1", "0.6.0-rc0",
                "0.6.0-rc01", "0.6.0-snapshot", "0.6", "0.06.0", "v0.6.0",
                "0.6.0-rc1-SNAPSHOT", "")) {
            assertFalse(grammar.matcher(refused).matches(), refused);
        }
    }

    private static Pattern grammar() throws Exception {
        return Pattern.compile(Files.readString(LAYOUT.root().resolve("bin/version.ere")).trim());
    }
}
