package souther.runtime;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What a {@code String} holds is a number of code points (spec §what-a-string-holds), and what is
 * bounded is the string an operation builds, not the numbers it is given. The bound is the
 * language's, so these ask {@link Strings#repeat} and {@link Strings#pad} of a small one: a text
 * that long cannot be built to ask the real one, and a test that passes a count past every bound
 * says only that some bound is there.
 */
class WhatABuiltStringHoldsIsMeasuredInCodePointsTest {

    /** One code point, two UTF-16 units. */
    private static final String YOSHI = "𠮷";

    private static final long LIMIT = 5;

    @Test
    void repeatIsMeasuredInTheCopiesItBuilds() {
        assertEquals("xxxxx", Strings.repeat("x", 5, LIMIT));
        assertThrows(ConstraintViolation.class, () -> Strings.repeat("x", 6, LIMIT));
        assertThrows(ConstraintViolation.class, () -> Strings.repeat("ab", 3, LIMIT));
        assertEquals("abab", Strings.repeat("ab", 2, LIMIT));
    }

    /** Two units and one code point: five copies are five code points, not ten. */
    @Test
    void repeatCountsCodePointsAndNotUnits() {
        assertEquals(YOSHI.repeat(5), Strings.repeat(YOSHI, 5, LIMIT));
        assertThrows(ConstraintViolation.class, () -> Strings.repeat(YOSHI, 6, LIMIT));
    }

    @Test
    void appendIsMeasuredInTheJoinItBuilds() {
        assertEquals("abcde", Strings.append("ab", "cde", LIMIT));
        assertEquals(ViolationReason.REQUIRED_FORM_HAS_NO_PLACE, assertThrows(
                ConstraintViolation.class, () -> Strings.append("ab", "cdef", LIMIT)).reason());
    }

    @Test
    void appendCountsCodePointsAndNotUnits() {
        assertEquals(YOSHI.repeat(5), Strings.append(YOSHI.repeat(2), YOSHI.repeat(3), LIMIT));
        assertThrows(ConstraintViolation.class,
                () -> Strings.append(YOSHI.repeat(3), YOSHI.repeat(3), LIMIT));
    }

    /** The two code points of "a" and a combining circumflex join as one, which fits a bound of
     *  one; the join is measured before it is canonicalized, so it is refused all the same. */
    @Test
    void appendIsMeasuredBeforeItIsCanonicalized() {
        assertEquals("â", Strings.append("a", "̂", 2));
        assertThrows(ConstraintViolation.class, () -> Strings.append("a", "̂", 1));
    }

    /** Both are NFC, and the join canonicalizes to three code points: the join is measured as it
     *  is built as well, and not only as it is handed over. */
    @Test
    void appendIsMeasuredAfterItIsCanonicalizedToo() {
        String joined = Strings.append("ǖ", "̣", 3);
        assertEquals(3, joined.codePointCount(0, joined.length()));
        assertThrows(ConstraintViolation.class, () -> Strings.append("ǖ", "̣", 2));
    }

    @Test
    void repeatOfNothingIsNothingWhateverTheCount() {
        assertEquals("", Strings.repeat("", Long.MAX_VALUE, LIMIT));
        assertEquals("", Strings.repeat("x", 0, LIMIT));
        assertEquals("", Strings.repeat("x", Long.MIN_VALUE, LIMIT));
    }

    /** The count near the top of {@code Int}, which the JVM's own bound used to be, is not what
     *  decides: it is the copies' length. */
    @Test
    void aCountThatWasTheHostsBoundIsAbortedForItsCopies() {
        assertThrows(ConstraintViolation.class, () -> Strings.repeat("ab", Integer.MAX_VALUE));
        assertThrows(ConstraintViolation.class,
                () -> Strings.repeat("ab", Strings.LONGEST_TEXT / 2 + 1));
    }

    @Test
    void padWidthIsMeasuredInCodePoints() {
        assertEquals("00000", Strings.pad("", 5, "0", true, LIMIT));
        assertThrows(ConstraintViolation.class, () -> Strings.pad("", 6, "0", true, LIMIT));
        assertThrows(ConstraintViolation.class, () -> Strings.pad("x", 6, "0", false, LIMIT));
        assertEquals(YOSHI.repeat(5), Strings.pad("", 5, YOSHI, true, LIMIT));
        assertThrows(ConstraintViolation.class, () -> Strings.pad("", 6, YOSHI, true, LIMIT));
    }

    @Test
    void padBuildsNothingWhereItFillsNothingOrHasNothingToFill() {
        assertEquals("x", Strings.pad("x", Long.MAX_VALUE, "", true, LIMIT));
        assertEquals("abcdef", Strings.pad("abcdef", 3, "0", true, LIMIT));
        assertEquals("abcde", Strings.pad("abcde", 5, "0", false, LIMIT));
    }

    @Test
    void padWithNoPlaceForTheWidthAbortsWhateverTheCarrierIs() {
        assertThrows(ConstraintViolation.class,
                () -> Strings.padLeft("x", Long.MAX_VALUE, "0"));
        assertThrows(ConstraintViolation.class,
                () -> Strings.padRight("x", Strings.LONGEST_TEXT + 1, "0"));
    }

    /** What text arriving with room for {@code longest} code points is canonicalized to, or null
     *  where it has no place. */
    private static @Nullable String canonicalWithin(String text, long longest) {
        return Strings.admission(text, longest) instanceof TextAdmission.Admitted admitted
                ? admitted.text() : null;
    }

    @Test
    void theBoundIsInCodePointsWhereTextIsCanonicalized() {
        assertNotNull(canonicalWithin(YOSHI.repeat(5), 5));
        assertNull(canonicalWithin(YOSHI.repeat(6), 5));
        assertNotNull(canonicalWithin(YOSHI.repeat(4) + "é", 5));
        assertNull(canonicalWithin(YOSHI.repeat(5) + "é", 5));
    }

    @Test
    void textArrivingFromOutsideIsMeasuredInCodePoints() {
        assertEquals(new TextAdmission.Admitted(YOSHI.repeat(5)),
                Strings.admission(YOSHI.repeat(5), 5));
        assertEquals(new TextAdmission.NoPlace(), Strings.admission(YOSHI.repeat(6), 5));
    }
}
