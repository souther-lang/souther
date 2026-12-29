package souther.compiler.fmt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The file is a level of its own, and the lines it holds begin at column zero.
 *
 * <p>The indentation rule answers about a pair of levels, and the outermost pair is the file and the
 * first level written inside it. Without the file among them the pair has one member: a line written
 * under no nesting is at a column nothing decided, and a source that indented every one of its
 * definitions departed from a canonical form no rule could name.
 *
 * <p>That is what this holds — not that the formatter writes column zero, which the golden corpus
 * says, but that a source writing something else is told which rule it is about.
 */
class ALineTheFileHoldsIsWrittenAtColumnZeroTest {

    /**
     * The deviation is the indentation rule's, at the file's level.
     *
     * <p>Written out because a source indented at the top level also has every line under it
     * indented, and a report naming the levels inside would tell an author to move lines whose step
     * is right.
     */
    @Test
    void andTheRuleItNamesIsTheOneAboutColumns() {
        String source = """
                module m

                    let f (a: Int): Int = a
                """;

        Deviations.Report report = Deviations.of(source);

        assertEquals(1, report.deviations().size(), "one decision, and: " + report.deviations());
        assertEquals("a line the file holds begins at column zero",
                report.deviations().get(0).rule());
    }
}
