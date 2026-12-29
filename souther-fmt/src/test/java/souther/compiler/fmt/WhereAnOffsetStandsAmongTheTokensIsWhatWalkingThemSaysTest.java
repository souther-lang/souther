package souther.compiler.fmt;

import org.junit.jupiter.api.Test;

import souther.compiler.cst.CstParser;
import souther.compiler.cst.SyntaxToken;
import souther.test.ClosedWorldContract;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The table an offset is answered from says what walking the tokens said.
 *
 * <p>The families ask two questions of a run of code tokens — which adjacency an offset stands in,
 * and which token stands in front of it — and both used to be answered by walking the run from its
 * first token. The walk is what the rules were written against, so the table that replaced it is
 * held against the walk rather than against a second statement of what the answers ought to be.
 *
 * <p>Asked at every offset of every source written for the corpus, and not at the offsets the
 * families happen to ask about. Which of them a family asks is that family's to change, and a table
 * that agreed only where it is asked today would be one the next question can find a hole in.
 */
@ClosedWorldContract
class WhereAnOffsetStandsAmongTheTokensIsWhatWalkingThemSaysTest {

    /** Which adjacency {@code at} stands in, by walking: the first one it is inside. */
    private static int walkToTheAdjacency(List<SyntaxToken> tokens, int at) {
        for (int i = 0; i + 1 < tokens.size(); i++) {
            if (tokens.get(i).end() <= at && at <= tokens.get(i + 1).start()) {
                return i;
            }
        }
        return -1;
    }

    /** Which token stands in front of {@code at}, by walking: the last one to have ended. */
    private static int walkToTheTokenInFront(List<SyntaxToken> tokens, int at) {
        int found = -1;
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).end() <= at) {
                found = i;
            }
        }
        return found;
    }

    /** Every offset of a text, and a few on either side of it. */
    private static void heldAtEveryOffset(String text, List<SyntaxToken> tokens, String said) {
        Witnesses.Run run = new Witnesses.Run(tokens);
        for (int at = -2; at <= text.length() + 2; at++) {
            assertEquals(walkToTheAdjacency(tokens, at), run.adjacencyAt(at),
                    "the adjacency at offset " + at + " of " + said);
            assertEquals(walkToTheTokenInFront(tokens, at), run.inFrontOf(at),
                    "the token in front of offset " + at + " of " + said);
        }
    }

    /**
     * Over the sources written for the corpus, as they are written and in canonical form.
     *
     * <p>Not the library's sources beside them. What the table answers from is where tokens start
     * and end, and the written sources already hold every way two tokens stand: touching, apart on
     * a line, and apart across lines. A file of the library is more of the same runs, and asking
     * at its every offset asks the walk the square of its length for nothing these do not already
     * ask.
     */
    @Test
    void theTableSaysWhatTheWalkSaidOverTheWrittenSources() {
        for (String source : WhatGoesBetweenTwoTokensOnALineTest.written()) {
            String canonical = Formatter.format(CstParser.parse(source).root());
            heldAtEveryOffset(source, Witnesses.code(CstParser.parse(source).root()),
                    "a written source");
            heldAtEveryOffset(canonical, Witnesses.code(CstParser.parse(canonical).root()),
                    "the canonical form of a written source");
        }
    }

    /**
     * And a run with nothing in it, or one token, which the corpus has neither of.
     *
     * <p>Both are runs with no adjacency at all, and the second still has a token that can stand in
     * front of an offset. A table sized from the last token is where those two part company.
     */
    @Test
    void andOverARunTheCorpusDoesNotHave() {
        heldAtEveryOffset("", List.of(), "an empty run");

        String one = "module m exposing (a)\n";
        List<SyntaxToken> tokens = Witnesses.code(CstParser.parse(one).root());
        heldAtEveryOffset(one, tokens.subList(0, 1), "a run of one token");
        heldAtEveryOffset(one, tokens.subList(0, 2), "a run of two tokens");
    }
}
