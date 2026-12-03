package souther.compiler.inputs;

import org.junit.jupiter.api.Test;
import souther.compiler.DefaultStdlib;
import souther.compiler.check.ARecursion;
import souther.compiler.check.BehaviorAnswers;
import souther.compiler.check.CallPassage;
import souther.compiler.check.ClauseLocations;
import souther.compiler.check.DeclarationAccess;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ElementAnswer;
import souther.compiler.check.ExpandedClauseLookup;
import souther.compiler.check.FieldBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ReachName;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * One closure's answer read two ways: as the value an element comes to, which asks nothing of the
 * behaviors called beside it, and as the operations it works out, which asks whether a run gets
 * past each of them.
 *
 * <p>The one reading serves both, and which it is is said by whether the operations are asked
 * for. The value is what the inputs of a behavior are read with, and the operations are what
 * where a run stops is read with: asked by the first, the called behavior's analysis would be
 * something reading the inputs waits on.
 */
class AnElementsValueAsksNothingOfACallItsOperationsWouldTest {

    private static final SourcePos POS = new SourcePos(1, 1);
    private static final BindingOwner OWNER = new BindingOwner.OfValue("demo", "go");
    private static final ValueName.Behavior PICK = new ValueName.Behavior("demo", "pick");

    /** {@code it -> let unused = pick() in 1}. */
    private static final ElementAnswer ANSWER = new ElementAnswer(new BindingId(OWNER, 0),
            new Core.LetIn(new Core.Binder("unused", new BindingId(OWNER, 1)), Type.INT,
                    new Core.Call(new Core.Reached.OfDeclaration(new ReachName.Own(PICK)),
                            List.of(), ConstructOccurrence.unwritten(),
                            Core.CallSettlement.None.INSTANCE, Type.INT, POS),
                    new Core.Int(1, Type.INT, POS), Type.INT, POS),
            null);

    private static final ElementValue.ElementsAt ELEMENTS =
            new ElementValue.ElementsAt(TermPath.of("items"), DeclaredInput.NONE);

    /** A reading of the rules whose behaviors answer by being counted. */
    private static RuleReadingSource counting(List<ValueName.Behavior> asked) {
        BehaviorAnswers answers = new BehaviorAnswers() {
            @Override
            public Optional<ARecursion> recursionOf(ValueName.Helper recursion) {
                return Optional.empty();
            }

            @Override
            public CallPassage passageOf(ValueName.Behavior behavior) {
                asked.add(behavior);
                return new CallPassage.Open(new CallPassage.WhyOpen.NoBody());
            }

            @Override
            public boolean builtWhereItsModuleIsBuilt(String module, SourcePos construction) {
                return false;
            }

            @Override
            public boolean shownToHold(String module, Core.Construct made) {
                return false;
            }
        };
        DeclarationAccess none = DeclarationAccess.NONE;
        Symbols symbols = Symbols.none(DefaultStdlib.get());
        return new RuleReadingSource(symbols, ExpandedClauseLookup.NONE,
                new DeclarationAccess(none.published(), none.kinds(), none.inners(),
                        none.fieldTypes(), none.layout(), none.sums(), none.listed(),
                        none.enumerations(), answers),
                DeclarationNewtypes.asWritten(symbols), FieldBindings.asWritten(symbols),
                ClauseLocations.NONE);
    }

    @Test
    void theValueAsksNothing() {
        List<ValueName.Behavior> asked = new ArrayList<>();
        ElementValue.read(ANSWER, Map.of(), counting(asked), ELEMENTS);
        assertEquals(List.of(), asked);
    }

    @Test
    void theOperationsAskOfTheCallWorkedOutBesideTheValue() {
        List<ValueName.Behavior> asked = new ArrayList<>();
        ElementValue.operationsOf(ANSWER, Map.of(), counting(asked), ELEMENTS);
        assertEquals(Set.of(PICK), Set.copyOf(asked));
    }
}
