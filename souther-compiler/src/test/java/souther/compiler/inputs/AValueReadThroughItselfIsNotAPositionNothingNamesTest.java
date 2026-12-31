package souther.compiler.inputs;

import org.junit.jupiter.api.Test;

import souther.compiler.DefaultStdlib;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.ElementProvenance;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.semantics.HowAClosureIsApplied;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A name whose value is read through itself is not a name that reaches no position.
 *
 * <p>The two answers are told apart because what a reader is told about the model depends on it.
 * Arithmetic over a position stands nowhere, and a rule about it is reported as being about a value
 * made from somewhere else — a sentence about the model, and a true one. An element handed on out
 * of a container that is read off the element is not a model at all: the lineage this compiler
 * builds runs one way, so a value read through itself is a representation it made and says it does
 * not make.
 *
 * <p>Handed one of those, the reading raises rather than answering. What it must not do is come back
 * with the answer a plain expression gets, which would put a report of this compiler's own state
 * into a document about somebody's model — the thing this reading was made to stop doing.
 *
 * <p>No source builds one, which is why what the elements came from is written out here: what is
 * being held is the reading's behavior over an environment it may be handed, and a walk over the
 * models that compile could never reach it. Two names holding each other are not among them, since
 * what a name was bound to is read in the names bound before it.
 */
class AValueReadThroughItselfIsNotAPositionNothingNamesTest {

    private static final SourcePos POS = new SourcePos(0, 0);
    private static final BindingOwner OWNER = new BindingOwner.OfValue("example", "f");
    private static final BindingId FIRST = new BindingId(OWNER, 1);
    private static final BindingId SECOND = new BindingId(OWNER, 2);

    private static Core.Read read(String name, BindingId binding) {
        return new Core.Read(name, binding, Type.INT, POS);
    }

    private static ValuesAt whereTheFirstStands(ElementBindings elements) {
        return InputReads.written(Map.of(), Map.of(), elements).pathOf(read("a", FIRST),
                DeclarationNewtypes.asWritten(Symbols.none(DefaultStdlib.get())));
    }

    private static List<HeldIn> anElementOf(Core container) {
        return List.of(new HeldIn(container, HeldIn.Part.ELEMENT,
                HowAClosureIsApplied.TO_EVERY_ELEMENT, false));
    }

    /** Raised where a value is read through itself, and named as this compiler's own state. */
    @Test
    void readingAValueThroughItselfIsRaised() {
        ElementBindings eachAnElementOfTheOther = new ElementBindings(
                Map.of(FIRST, anElementOf(read("b", SECOND)),
                        SECOND, anElementOf(read("a", FIRST))),
                Map.of(), ElementProvenance.NONE, Map.of());

        BindingTrail.ReadThroughItself raised = assertThrows(BindingTrail.ReadThroughItself.class,
                () -> whereTheFirstStands(eachAnElementOfTheOther));

        assertInstanceOf(IllegalStateException.class, raised,
                "a lineage that runs back to where it started is a graph nothing here builds, so"
                        + " what is wrong is this compiler's own state and not what a caller"
                        + " handed over");
    }

    /** And a name that reaches no position answers that, which is the other thing entirely. */
    @Test
    void aNameThatReachesNoPositionSaysSoInstead() {
        assertEquals(new ValuesAt.NotAPosition(), whereTheFirstStands(ElementBindings.NONE));
    }
}
