package souther.compiler.check;

import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What reading a result against the position it stands in leaves behind when it does not fit.
 *
 * <p>The position is tried before anything is given, and one the result does not go with is reported
 * by whoever holds the call to it. A caller goes on to read the arguments, and could not tell a
 * variable a refused reading settled from one the position did. So one that does not fit settles
 * nothing.
 */
class AFailedSolveCommitsNothingTest {

    private static final Type.MetaVar A =
            new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "'a");
    private static final Type.MetaVar SETTLED =
            new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "'settled");

    private static void expect(Substitution decided, Type first, Type second) {
        decided.expect(Type.tuple(List.of(A, Type.INT)), Type.tuple(List.of(first, second)),
                DeclarationKinds.NONE, SumCases.NONE);
    }

    /** {@code ('a, Int)} read against {@code (String, Bool)}: the first position settles
     * {@code 'a}, the second disagrees. The disagreement is the whole answer, so {@code 'a} was
     * never settled. */
    @Test
    void aVariableSettledBeforeTheDisagreementIsNotKept() {
        Substitution decided = new Substitution();

        expect(decided, Type.STRING, Type.BOOL);

        assertEquals(A, decided.zonk(A));
    }

    /** The same reading when it does fit keeps what it settled — the contract is about failure, and
     * a success that settled nothing would be no contract at all. */
    @Test
    void aReadingThatFitsKeepsWhatItSettled() {
        Substitution decided = new Substitution();

        expect(decided, Type.STRING, Type.INT);

        assertEquals(Type.STRING, decided.zonk(A));
    }

    /**
     * What the contract says is that what was decided is as it was, which is not the same as
     * nothing. A reading that emptied it on the way out would answer this test's first case and
     * still take away what another had settled before this one was tried.
     */
    @Test
    void whatWasSettledBeforeIsStillThereAfterwards() {
        Substitution decided = new Substitution();
        decided.decide(SETTLED, Type.STRING, DeclarationKinds.NONE, SumCases.NONE);

        expect(decided, Type.BOOL, Type.STRING);

        assertEquals(Type.STRING, decided.zonk(SETTLED));
        assertEquals(A, decided.zonk(A));
    }
}
