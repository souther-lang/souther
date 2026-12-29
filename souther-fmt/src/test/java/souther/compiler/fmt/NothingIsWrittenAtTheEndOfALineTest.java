package souther.compiler.fmt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A line ends where what is written on it does.
 *
 * <p>The layout writes whitespace after a newline, as the indent of the line it opens, and never
 * before one. So a source with a space at the end of a line has departed from the canonical form —
 * and the rules that answer about the same characters do not say it: the break rules count how many
 * lines end at a boundary, the spacing rule answers about boundaries written on a line, and a
 * blank line carrying spaces is at no level's column.
 *
 * <p>Every line of the source, and not only the ones the canonical form has. What the rule expects
 * is nothing, which is true of a line wherever it stands, so this needs no correspondence to ask.
 */
class NothingIsWrittenAtTheEndOfALineTest {

    @Test
    void aSpaceAfterTheLastTokenOfALineIsSomeRules() {
        String source = "module m\n\nlet f (a: Int): Int = a   \n";

        Deviations.Report report = Deviations.of(source);

        assertTrue(!report.deviations().isEmpty(), "no rule named it");
        assertTrue(report.whole(), "and what is named is not all of it");
        assertEquals("a line ends where what is written on it does",
                report.deviations().get(0).rule());
    }
}
