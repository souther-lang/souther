package souther.compiler.partition;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.unit8.notation199x.Normalization;
import net.unit8.notation199x.pattern.CodePoints;
import net.unit8.notation199x.pattern.Meter;

import org.junit.jupiter.api.Test;

import souther.compiler.evaluate.BoundUnderEvaluation;
import souther.compiler.regex.Language;
import souther.compiler.regex.PatternPlan;
import souther.compiler.semantics.CaseMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CaseMaps#answeredAsTheyStand} says a string made only of code points one conversion
 * leaves alone, and held as a {@code String} holds it, is its own answer. That is a statement
 * about the run time's conversion, so each string drawn here is asked of the run time itself.
 */
class AStringACaseConversionLeavesAsItStandsIsItsOwnAnswerTest {

    private static final Meter METER = PatternPlan.Budget.OF_THE_PIECES_OF_A_LANGUAGE.meter();

    private static final int DRAWS = 20_000;

    /**
     * The code points of the set the run time has a character for, and the ends of each range of
     * it. The run time converts no code point it has none for and composes nothing with it, so
     * those between are asked nothing the ends are not.
     */
    private static List<Integer> codePointsOf(CodePoints set) {
        List<Integer> out = new ArrayList<>();
        for (CodePoints.Range range : set.ranges()) {
            for (int cp = range.from(); cp <= range.to(); cp++) {
                int type = Character.getType(cp);
                if ((type != Character.UNASSIGNED && type != Character.PRIVATE_USE)
                        || cp == range.from() || cp == range.to()) {
                    out.add(cp);
                }
            }
        }
        return out;
    }

    /** Strings of one to four of the code points, a quarter of them drawn from those that combine
     *  with what stands before them so that the ones the form changes are asked as well. */
    private static List<String> drawn(List<Integer> from) {
        List<Integer> combining = from.stream()
                .filter(cp -> Normalization.combiningClass(cp) != 0).toList();
        Random random = new Random(3165);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < DRAWS; i++) {
            int length = 1 + random.nextInt(4);
            StringBuilder text = new StringBuilder();
            for (int at = 0; at < length; at++) {
                List<Integer> pool = !combining.isEmpty() && random.nextInt(4) == 0
                        ? combining : from;
                text.appendCodePoint(pool.get(random.nextInt(pool.size())));
            }
            out.add(text.toString());
        }
        return out;
    }

    @Test
    void aStringOfTheCodePointsAConversionLeavesAloneThatIsHeldAsItIsIsItsOwnAnswer() {
        for (CaseMapping mapping : List.of(CaseMapping.LOWERCASE, CaseMapping.UPPERCASE)) {
            List<Integer> alone = codePointsOf(CaseMaps.of(mapping).leftAlone());
            Language stands = CaseMaps.answeredAsTheyStand(mapping, Language.EVERY_STRING, METER);
            int held = 0;
            for (String text : drawn(alone)) {
                assertTrue(stands.has(text), () -> mapping + " " + text);
                if (Normalization.nfc(text).equals(text)) {
                    held++;
                    assertEquals(text, BoundUnderEvaluation.mapped(mapping, text),
                            () -> mapping + " " + text);
                }
            }
            assertTrue(held > 0, () -> mapping + " drew no string a String holds");
        }
    }

    /**
     * Every code point of the set that is a character, asked beside a letter before, a mark after, and the other
     * cased letter the conversion turns on before it: the set is closed over the code points, so
     * it is asked of each and not of a draw from it.
     */
    @Test
    void everyCodePointAConversionLeavesAloneIsLeftAloneBesideALetterAndAMark() {
        for (CaseMapping mapping : List.of(CaseMapping.LOWERCASE, CaseMapping.UPPERCASE)) {
            String letter = mapping.equals(CaseMapping.LOWERCASE) ? "a" : "A";
            String other = mapping.equals(CaseMapping.LOWERCASE) ? "ς" : "Σ";
            String[][] around = {{letter, ""}, {"", "́"}, {other, ""}};
            List<String> broken = new ArrayList<>();
            for (int cp : codePointsOf(CaseMaps.of(mapping).leftAlone())) {
                if (CodePoints.isSurrogate(cp)) {
                    continue;
                }
                for (String[] beside : around) {
                    String text = beside[0] + Character.toString(cp) + beside[1];
                    if (Normalization.nfc(text).equals(text)
                            && !text.equals(BoundUnderEvaluation.mapped(mapping, text))) {
                        broken.add(Integer.toHexString(cp) + " beside " + beside[0]
                                + beside[1]);
                    }
                }
            }
            assertEquals(List.of(), broken.stream().limit(10).toList(), mapping.toString());
        }
    }

    @Test
    void aCodePointANeighbourChangesIsNotOneTheConversionLeavesAlone() {
        CodePoints alone = CaseMaps.of(CaseMapping.LOWERCASE).leftAlone();
        assertFalse(alone.has('Σ'));
        assertFalse(alone.has('İ'));
        assertFalse(CaseMaps.answeredAsTheyStand(CaseMapping.LOWERCASE, Language.EVERY_STRING,
                METER).has("ΟΣ"));
    }

    /**
     * The outer conversion leaves {@code ß} alone, and the two together answer {@code ss} of it,
     * since the inner one does not: so a string is answered as it stands by two only where each
     * leaves it alone, as a combining acute is.
     */
    @Test
    void twoConversionsAnswerAsItStandsOnlyWhatEachLeavesAlone() {
        CaseMapping both = new CaseMapping.Lowercase(CaseMapping.UPPERCASE);
        assertEquals("ss", BoundUnderEvaluation.mapped(both, "ß"));
        Language standing = CaseMaps.answeredAsTheyStand(both, Language.EVERY_STRING, METER);
        assertFalse(standing.has("ß"));
        assertTrue(standing.has("́"));
        assertEquals("́", BoundUnderEvaluation.mapped(both, "́"));
    }

    /**
     * The strings a witness is chosen from are values, so a string is chosen from the strings the
     * conversion is exactly a map on, which hold no sequence that is no value.
     */
    @Test
    void theStringsAWitnessIsChosenFromAreAllValues() {
        for (CaseMapping mapping : List.of(CaseMapping.LOWERCASE, CaseMapping.UPPERCASE)) {
            Language chosenFrom = CaseMaps.of(mapping).strings(METER);
            Language noValue = Language.EVERY_STRING.heldAsWritten().language(METER).not(METER);
            assertTrue(chosenFrom.and(noValue, METER).isEmpty(), mapping.toString());
        }
    }

    /** Only the strings of the language asked of are answered as they stand. */
    @Test
    void onlyTheStringsOfTheLanguageAskedOfAreAnswered() {
        Language upper = Language.ofWords(List.of("ABC", "abc"), METER);
        Language stands = CaseMaps.answeredAsTheyStand(CaseMapping.LOWERCASE, upper, METER);
        assertTrue(stands.has("abc"));
        assertFalse(stands.has("ABC"));
    }
}
