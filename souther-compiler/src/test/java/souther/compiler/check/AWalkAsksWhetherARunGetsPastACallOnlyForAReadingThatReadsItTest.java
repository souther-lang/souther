package souther.compiler.check;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import souther.compiler.DefaultStdlib;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.numeric.LinearForm;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.OccurrenceLineage;
import souther.compiler.types.ReachName;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The affine walk asks whether a run of a row gets past a behavior called beside the value it
 * reads only for a reading that reads where a run may end ({@link AffineForms.Reading#isToldOfTheRun}),
 * at every part it is asked: the value bound before a body that did not read it, the parts of a
 * construction beside the field read off it, and what reaching a list written out works out
 * beside its elements.
 *
 * <p>The question is the called behavior's analysis, so a reading of the value alone that asked
 * it would wait on that analysis — which is what a check of a body calling a behavior of its own
 * module would then be. Counted here at the one thing the question reaches,
 * {@link BehaviorAnswers#passageOf}, over trees built for each part, so that a part of the walk
 * asking it of every reading is seen whichever model would have reached it.
 *
 * <p>And where the reading does read it, what it is told follows from the answer: a part beside
 * the value is told as one a run may end at where the call is not shown to be got past, and not
 * where it is.
 */
class AWalkAsksWhetherARunGetsPastACallOnlyForAReadingThatReadsItTest {

    private static final SourcePos POS = new SourcePos(1, 1);
    private static final BindingOwner OWNER = new BindingOwner.OfValue("demo", "go");
    private static final ValueName.Behavior PICK = new ValueName.Behavior("demo", "pick");
    private static final TypeSymbol.AtModule PAIR = TypeSymbols.declared(new TypeKey("demo", "Pair"));
    private static final String HERE = "here";

    /** A reading that reads where a run may end where {@code told} says, of a body whose one
     *  number is {@code x}, a name nothing was given. */
    private static final class Asking implements AffineForms.Reading<String, String> {

        private final boolean told;
        private final List<ValueName.Behavior> asked = new ArrayList<>();
        private final List<Core> unobserved = new ArrayList<>();
        private final List<Core.LetIn> bound = new ArrayList<>();
        private final DeclarationAccess declarations;
        private final Map<BindingId, Core> given = new HashMap<>();

        Asking(boolean told, boolean getsPast) {
            this.told = told;
            BehaviorAnswers answers = new BehaviorAnswers() {
                @Override
                public Optional<ARecursion> recursionOf(ValueName.Helper recursion) {
                    return Optional.empty();
                }

                @Override
                public CallPassage passageOf(ValueName.Behavior behavior) {
                    asked.add(behavior);
                    return getsPast ? new CallPassage.Past()
                            : new CallPassage.Open(new CallPassage.WhyOpen.NoBody());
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
            this.declarations = new DeclarationAccess(none.published(), none.kinds(),
                    none.inners(), none.fieldTypes(), none.layout(), none.sums(), none.listed(),
                    none.enumerations(), answers);
        }

        @Override
        public boolean isToldOfTheRun() {
            return told;
        }

        @Override
        public Symbols symbols() {
            return Symbols.none(DefaultStdlib.get());
        }

        @Override
        public DeclarationAccess declarations() {
            return declarations;
        }

        @Override
        public LinearForm<String> leafOf(Core e, String at) {
            return Core.withoutStanding(e) instanceof Core.Read read && read.name().equals("x")
                    ? LinearForm.atom("x") : null;
        }

        @Override
        public String inside(Core.LetIn li, String at) {
            return at;
        }

        @Override
        public ValueStanding.ReadThrough<String> readThrough(Core.Read read, String at) {
            Core value = given.get(read.binding());
            return value == null ? null : new ValueStanding.ReadThrough<>(value, at);
        }

        @Override
        public List<ValueStanding.ReadThrough<String>> alternativesOf(Core.Read read, String at) {
            return null;
        }

        @Override
        public boolean readsThrough(Core.FieldAccess fa, String at) {
            return false;
        }

        /** Every construction ends no run of itself, so what a run may end at beside the field is
         *  the parts and nothing about the making. */
        @Override
        public boolean makingEndsNoRunOver(Core.Construct construct, Core wrapped) {
            return true;
        }

        /** The list a {@code let} ends at, as well as one written where it is asked. */
        @Override
        public Optional<AffineForms.ListWrittenOut<String>> listItStandsAt(Core container,
                                                                           String at) {
            Core here = Core.withoutStanding(container);
            if (here instanceof Core.LetIn let) {
                here = Core.withoutStanding(let.body());
            }
            return here instanceof Core.ListLit list
                    ? Optional.of(new AffineForms.ListWrittenOut<>(list, at)) : Optional.empty();
        }

        @Override
        public void unobserved(Core node) {
            unobserved.add(node);
        }

        @Override
        public void bound(Core.LetIn binding, String at) {
            bound.add(binding);
        }
    }

    private static Core.Read x() {
        return new Core.Read("x", new BindingId(OWNER, 0), Type.INT, POS);
    }

    private static Core pick() {
        return new Core.Call(new Core.Reached.OfDeclaration(new ReachName.Own(PICK)), List.of(),
                ConstructOccurrence.unwritten(), Core.CallSettlement.None.INSTANCE, Type.INT, POS);
    }

    /** {@code let unused = pick() in body}. */
    private static Core.LetIn pickedAndUnusedBefore(Core body, Type type) {
        return new Core.LetIn(new Core.Binder("unused", new BindingId(OWNER, 1)), Type.INT, pick(),
                body, type, POS);
    }

    @ParameterizedTest(name = "told {0}, the call got past {1}")
    @CsvSource({"false, false", "true, false", "true, true"})
    void aValueBoundAndNotRead(boolean told, boolean getsPast) {
        Asking reading = new Asking(told, getsPast);
        Core.LetIn let = pickedAndUnusedBefore(x(), Type.INT);

        AffineForms.outcome(let, HERE, reading);

        assertEquals(told ? List.of(PICK) : List.of(), reading.asked);
        assertEquals((told && !getsPast) ? List.of(let) : List.of(), reading.bound);
    }

    @ParameterizedTest(name = "told {0}, the call got past {1}")
    @CsvSource({"false, false", "true, false", "true, true"})
    void aPartOfAConstructionBesideTheFieldReadOffIt(boolean told, boolean getsPast) {
        Asking reading = new Asking(told, getsPast);
        Core.Construct pair = new Core.Construct(PAIR, List.of(
                new Core.FieldValue("kept", x(), POS), new Core.FieldValue("other", pick(), POS)),
                Type.ref(PAIR), OccurrenceLineage.ORIGINAL, POS);
        Core.FieldAccess kept = new Core.FieldAccess(pair, "kept", Type.INT, POS);

        AffineForms.outcome(kept, HERE, reading);

        assertEquals(told ? List.of(PICK) : List.of(), reading.asked);
        assertEquals(told && !getsPast, reading.unobserved.contains(kept),
                () -> "told of the field read: " + reading.unobserved);
    }

    @ParameterizedTest(name = "told {0}, the call got past {1}")
    @CsvSource({"false, false", "true, false", "true, true"})
    void aListWrittenOutPastAValueWorkedOutOnTheWay(boolean told, boolean getsPast) {
        Asking reading = new Asking(told, getsPast);
        Core.ListLit list = new Core.ListLit(List.of(x(), x()), Type.list(Type.INT), POS);
        Core.LetIn container = pickedAndUnusedBefore(list, Type.list(Type.INT));

        Optional<AffineForms.ListWrittenOut<String>> written =
                AffineForms.listWrittenOutBy(container, HERE, reading);

        assertEquals(told ? List.of(PICK) : List.of(), reading.asked);
        assertEquals(!told || getsPast, written.isPresent());
    }

    /**
     * What a reading of the value alone is told it read ({@link AffineForms.Consumed}) is what the
     * value is made of: the name the field read off a construction was given, and not the name
     * given to a part beside it, which a run works out and the value is not made of. A walk asking
     * where a run may end at that part follows the name there, and would tell it as read.
     */
    @Test
    void aReadingOfTheValueIsToldOnlyOfWhatTheFieldReadOffAConstructionIsMadeOf() {
        Asking reading = new Asking(false, false);
        Core.Read kept = new Core.Read("kept", new BindingId(OWNER, 2), Type.INT, POS);
        Core.Read beside = new Core.Read("beside", new BindingId(OWNER, 3), Type.INT, POS);
        reading.given.put(kept.binding(), x());
        reading.given.put(beside.binding(), x());
        Core.Construct pair = new Core.Construct(PAIR, List.of(
                new Core.FieldValue("kept", kept, POS), new Core.FieldValue("other", beside, POS)),
                Type.ref(PAIR), OccurrenceLineage.ORIGINAL, POS);
        List<String> read = new ArrayList<>();

        AffineForms.outcome(new Core.FieldAccess(pair, "kept", Type.INT, POS), HERE, reading,
                new AffineForms.Consumed<>() {
                    @Override
                    public void read(Core expression, String at) {
                        if (Core.withoutStanding(expression) instanceof Core.Read name) {
                            read.add(name.name());
                        }
                    }

                    @Override
                    public void written(Core expression, String at) {
                    }
                });

        assertEquals(Set.of("kept", "x"), Set.copyOf(read));
    }
}
