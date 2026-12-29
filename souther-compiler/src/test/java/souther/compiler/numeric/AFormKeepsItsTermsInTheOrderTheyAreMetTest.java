package souther.compiler.numeric;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The terms of a form stand in the order they are met in, whatever arithmetic made it: a reader
 * that takes them one after another finds the same thing first in every run.
 */
class AFormKeepsItsTermsInTheOrderTheyAreMetTest {

    /** Named so that neither their hashes nor their spellings run the way they are given. */
    private static final List<String> ATOMS =
            IntStream.range(0, 12).mapToObj(i -> "x" + (i * 7 % 12) + "y" + i).toList();

    @Test
    void everyOperationKeepsTheOrder() {
        List<LinearForm<String>> atoms = ATOMS.stream().map(LinearForm::atom).toList();
        LinearForm<String> summed = LinearForm.sum(atoms).orNull();
        LinearForm<String> added = LinearForm.constant(ExactRatio.ZERO);
        for (LinearForm<String> each : atoms) {
            added = added.plus(each).orNull();
        }

        assertEquals(ATOMS, termsOf(summed));
        assertEquals(ATOMS, termsOf(added));
        assertEquals(ATOMS, termsOf(summed.negate()));
        assertEquals(ATOMS, termsOf(summed.times(ExactRatio.of(3)).orNull()));
    }

    @Test
    void aFormOfTwoAtomsHoldsTheFirstGivenFirst() {
        for (int i = 1; i < ATOMS.size(); i++) {
            List<String> pair = List.of(ATOMS.get(i), ATOMS.get(i - 1));
            assertEquals(pair, termsOf(LinearForm.sumOfAtoms(pair.get(0), pair.get(1))));
            assertEquals(pair, termsOf(LinearForm.difference(pair.get(0), pair.get(1))));
        }
    }

    private static List<String> termsOf(LinearForm<String> form) {
        return List.copyOf(form.coefs().keySet());
    }
}
