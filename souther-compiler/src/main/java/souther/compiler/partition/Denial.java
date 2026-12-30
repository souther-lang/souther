package souther.compiler.partition;

import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputWork;
import souther.compiler.meaning.Proposition;

/**
 * What holds exactly where {@code stated} does not, made once for each statement a reading of the
 * input answers.
 *
 * <p>By which statement it is the denial of, and not by what that says. A condition coming out each
 * way is asked for both, and a denial is made whole each time it is made: two of them are equal and
 * two values, and a reader matching one against the other compares them part by part, down every
 * condition inside.
 */
record Denial(Proposition stated) implements InputWork<Proposition> {

    static Proposition of(Proposition stated, InputReading read) {
        return read.settled(new Denial(stated));
    }

    @Override
    public Proposition workedOut(InputReading.Answering by) {
        return stated.denied();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Denial that && stated == that.stated;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(stated);
    }
}
