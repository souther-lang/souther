package souther.compiler.check;

import souther.compiler.check.OneTypeForAVariable.Answer;
import souther.compiler.check.OneTypeForAVariable.Reading;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;

import org.junit.jupiter.api.Test;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the arguments of an application say of one variable is weighed together: which of them is
 * written first decides nothing, and the type they come to is one they hold.
 *
 * <p>The world is two cases {@code A} and {@code B}, and two sums {@code S} and {@code T} of both.
 */
class AVariableIsDecidedByAllThatIsSaidOfItTest {

    private static final Type A = data("A");
    private static final Type B = data("B");
    private static final Type S = data("S");
    private static final Type T = data("T");
    private static final Type EITHER = Type.union(Set.of(name("A"), name("B")));

    private static final DeclarationKinds KINDS = key ->
            key.name().equals("S") || key.name().equals("T")
                    ? DeclarationKind.SUM : DeclarationKind.PRODUCT;
    private static final SumCases SUMS =
            _ -> new SumCases.NonEnumeration(List.of(name("A"), name("B")));

    private static TypeSymbol name(String name) {
        return TypeSymbols.declared(new TypeKey("m", name));
    }

    private static Type data(String name) {
        return Type.ref(name(name));
    }

    /** What values of {@code types}, in this order, come to, or null where they come to nothing. */
    private static Type given(Type... types) {
        return come(false, types);
    }

    private static Type come(boolean taken, Type... types) {
        List<Reading> readings = new ArrayList<>();
        for (Type type : types) {
            readings.add(new Reading(type, taken, readings.size()));
        }
        Answer answer = OneTypeForAVariable.of(readings, KINDS, SUMS);
        return answer.disagrees() == null ? answer.type() : null;
    }

    @Test
    void theValuesComeToTheOneTypeAmongThemThatTakesThemAll() {
        assertEquals(A, given(A, A), "a case alone is not taken for its sum");
        assertEquals(S, given(A, S));
        assertEquals(S, given(A, B, S), "two cases go together where a third value is their sum");
        assertNull(given(A, B), "no sum is looked for and no union is made");
        assertNull(given(Type.INT, Type.STRING));
        assertEquals(A, given(Type.NOTHING, A));
        assertEquals(Type.list(S), given(Type.list(A), Type.list(S)));
        assertEquals(Type.list(A), given(Type.list(Type.NOTHING), Type.list(A)));
        assertEquals(Type.tuple(List.of(S, S)),
                given(Type.tuple(List.of(A, S)), Type.tuple(List.of(S, A))));
    }

    @Test
    void sumsOfTheSameCasesKeepAnOnlyNameAndNoneOfSeveral() {
        assertEquals(S, given(S, EITHER));
        assertEquals(EITHER, given(S, T));
        assertEquals(EITHER, given(S, T, EITHER));
        assertEquals(Type.list(EITHER), given(Type.list(S), Type.list(T)));
        assertEquals(Type.tuple(List.of(EITHER, S)), given(Type.tuple(List.of(S, A)),
                Type.tuple(List.of(T, B)), Type.tuple(List.of(S, S))),
                "a tuple taking the others is not taken for the name it holds");
        assertTrue(TypeOps.assignable(EITHER, S, KINDS, SUMS)
                && TypeOps.assignable(EITHER, T, KINDS, SUMS), "and it stands as either");
    }

    /** A place found to be of the same variable later is weighed with what each before it said, and
     *  not with what they came to. */
    @Test
    void placesFoundToBeOfOneVariableSayTheSameInEveryOrder() {
        for (boolean taken : new boolean[] {true, false}) {
            for (List<Type> each : List.of(List.of(S, T, S), List.of(S, S, T))) {
                TypesSaid said = TypesSaid.NOTHING;
                for (Type type : each) {
                    said = said.and(TypesSaid.only(type), taken, KINDS, SUMS);
                }
                assertEquals(EITHER, said.type());
            }
        }
    }

    /** Where the values at one position part is found by the walk that types them, however many
     *  stand after it. */
    @Test
    void whichValuePartsFromThoseBeforeItIsFoundInOneWalk() {
        List<Type> values = new ArrayList<>(Collections.nCopies(100, Type.INT));
        values.set(1, Type.BOOL);
        int[] read = {0};
        List<Type> counted = new AbstractList<>() {
            @Override
            public Type get(int index) {
                read[0]++;
                return values.get(index);
            }

            @Override
            public int size() {
                return values.size();
            }
        };

        assertEquals(new OneTypeForAPosition(Type.INT, 1),
                OneTypeForAPosition.of(Type.INT, counted, KINDS, SUMS));
        assertTrue(read[0] < 3 * values.size(), () -> read[0] + " reads");
    }

    @Test
    void functionsComeToTheWidestEachOfThemTakes() {
        assertEquals(A, come(true, S, A));
        assertEquals(EITHER, come(true, S, T));
        assertNull(come(true, A, B));
    }

    /** Every three readings of the types here, against the rule stated of a whole set of them: an
     *  answer takes every value, is no wider than any reading that does, and is the same in every
     *  order. */
    @Test
    void everyThreeReadingsComeToTheSameInEveryOrder() {
        List<Type> types = List.of(A, B, S, T, EITHER, Type.INT, Type.NOTHING, Type.list(A),
                Type.list(B), Type.list(S), Type.list(T), Type.list(Type.NOTHING));
        int came = 0;
        for (Type x : types) {
            for (Type y : types) {
                for (Type z : types) {
                    Type answer = given(x, y, z);
                    List<Type> all = List.of(x, y, z);
                    assertEquals(answer, given(x, z, y), () -> "of " + all);
                    assertEquals(answer, given(y, x, z), () -> "of " + all);
                    assertEquals(answer, given(z, y, x), () -> "of " + all);
                    List<Type> takeAll = all.stream().filter(as -> all.stream()
                            .allMatch(is -> TypeOps.assignable(is, as, KINDS, SUMS))).toList();
                    assertEquals(!takeAll.isEmpty(), answer != null, () -> "of " + all);
                    if (answer != null) {
                        came++;
                        assertTrue(all.stream().allMatch(is ->
                                TypeOps.assignable(is, answer, KINDS, SUMS)), () -> "of " + all);
                        assertTrue(takeAll.stream().allMatch(as ->
                                TypeOps.assignable(answer, as, KINDS, SUMS)), () -> "of " + all);
                    }
                }
            }
        }
        assertTrue(came > 100, "most of these were to come to a type, and " + came + " did");
    }

    @Test
    void theReportIsOfTheFirstReadingThatDoesNotGoWithThoseBeforeIt() {
        Answer answer = OneTypeForAVariable.of(List.of(new Reading(A, false, 0),
                new Reading(S, false, 1), new Reading(Type.INT, false, 2)), KINDS, SUMS);

        assertNotNull(answer.disagrees());
        assertEquals(new Fit.Disagrees(S, Type.INT), answer.disagrees());
        assertEquals(2, answer.goTogether());
        assertEquals(S, answer.type());
    }

    /** What is kept of readings that part is what those before the parting one came to, whichever
     *  side each of them is on. */
    @Test
    void whatIsKeptIsWhatWasSaidBeforeTheReadingThatParts() {
        Answer answer = OneTypeForAVariable.of(List.of(new Reading(Type.INT, true, 0),
                new Reading(S, false, 1)), KINDS, SUMS);

        assertEquals(Type.INT, answer.type());
        assertEquals(new Fit.Disagrees(Type.INT, S), answer.disagrees());
    }

    /** A value holding nothing yet says what it is made of, and leaves what it holds to be said. */
    @Test
    void whatStandsStandsAtThePositionsItSaysSomethingOf() {
        assertEquals(S, OneTypeForAVariable.completed(Type.NOTHING, S));
        assertEquals(Type.list(S),
                OneTypeForAVariable.completed(Type.list(Type.NOTHING), Type.list(S)));
        assertEquals(A, OneTypeForAVariable.completed(A, S));
        assertEquals(Type.tuple(List.of(A, Type.list(S))), OneTypeForAVariable.completed(
                Type.tuple(List.of(A, Type.list(Type.NOTHING))),
                Type.tuple(List.of(S, Type.list(S)))));
    }

    /** A variable of the declaration applied and one of the body it is applied in are two, spelled
     *  alike or not: the first is what this application settles, and the second is a type. */
    @Test
    void anApplicationsVariablesAreNotThoseOfTheBodyItStandsIn() {
        Type a = Type.var("a");
        Type b = Type.var("b");
        SignatureApplication applied = SignatureApplication.ofDeclaration(
                new ValueName.Helper("m", "f"), new Type.FnOf(List.of(a, b), Type.tuple(
                        List.of(a, b, Type.var("c")))), null, EnclosingSums.none(KINDS, SUMS));

        applied.settleByValues(null, List.<Type>of(b, a)::get);

        assertEquals(Type.tuple(List.of(b, a, Type.NOTHING)), applied.result());
    }

    /** One standing inside another has variables of its own, though both are of one declaration. */
    @Test
    void anApplicationInsideAnotherOfItsDeclarationHasItsOwnVariables() {
        Type.FnOf declared = fn(Type.var("a"), Type.var("a"));
        ValueName callee = new ValueName.Helper("m", "f");
        EnclosingSums none = EnclosingSums.none(KINDS, SUMS);
        SignatureApplication outer =
                SignatureApplication.ofDeclaration(callee, declared, null, none);
        SignatureApplication inner =
                SignatureApplication.ofDeclaration(callee, declared, outer.decided(), none);

        inner.settleByValues(null, _ -> A);

        assertEquals(A, inner.result());
        assertTrue(outer.decided().open(outer.signature().result()));
    }

    /** What is said of a variable is said of the one it stands for, and which of several it was
     *  tied to first decides nothing. */
    @Test
    void whatIsSaidOfAVariableIsSaidOfThoseItIsTiedTo() {
        BindingOwner application = new BindingOwner.OfValue("m", "f");
        Type.MetaVar b = new Type.MetaVar(application, "b");
        Type.MetaVar c = new Type.MetaVar(application, "c");
        for (List<Type> tied : List.of(List.<Type>of(b, c), List.<Type>of(c, b))) {
            Substitution decided = new Substitution();
            decided.decideTogether(List.of(VAR, VAR), tied, KINDS, SUMS);
            decided.decideTogether(List.of(VAR, VAR), List.of(A, S), KINDS, SUMS);
            for (Type each : List.of(VAR, b, c)) {
                assertEquals(S, decided.zonk(each), () -> each + " tied as " + tied);
            }
        }
        Substitution inside = new Substitution();
        inside.decide(VAR, Type.list(b), KINDS, SUMS);
        inside.decide(VAR, Type.list(S), KINDS, SUMS);
        assertEquals(Type.list(S), inside.zonk(VAR));
    }

    /** A variable read at one position of a type is settled there, and what is said at the others is
     *  weighed as it is where nothing is open, whichever is said first and at once or one by one. */
    @Test
    void whatIsOpenAtOnePositionLeavesTheOthersToBeWeighed() {
        Type.MetaVar open = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");
        Type empty = Type.list(Type.NOTHING);
        record Case(Type one, Type other, Type come, Type opened) {}
        for (Case each : List.of(
                new Case(pair(open, S), pair(open, T), pair(open, EITHER), open),
                new Case(pair(open, A), pair(S, open), pair(S, S), S),
                new Case(pair(open, S), pair(A, T), pair(A, EITHER), A),
                new Case(pair(empty, S), pair(empty, T), pair(empty, EITHER), open),
                new Case(pair(open, S), pair(Type.list(open), S), pair(Type.list(open), S), open))) {
            for (List<Type> said : List.of(List.of(each.one, each.other),
                    List.of(each.other, each.one))) {
                Substitution together = new Substitution();
                together.decideTogether(List.of(VAR, VAR), said, KINDS, SUMS);
                Substitution apart = new Substitution();
                said.forEach(type -> apart.decide(VAR, type, KINDS, SUMS));
                for (Substitution decided : List.of(together, apart)) {
                    assertEquals(each.come, decided.zonk(VAR), said::toString);
                    assertEquals(each.opened, decided.zonk(open), said::toString);
                }
            }
        }
    }

    /** What is said of one of two variables that are one is said of both, whichever of the arguments
     *  tells it and wherever it is written. */
    @Test
    void thatTwoVariablesAreOneIsToldBeforeEitherIsSettled() {
        Type.MetaVar open = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");
        for (List<Type> declared : List.of(List.<Type>of(VAR, VAR, open),
                List.<Type>of(open, VAR, VAR))) {
            Substitution decided = new Substitution();
            decided.decideTogether(declared, declared.getFirst().equals(open)
                    ? List.of(S, open, T) : List.of(open, T, S), KINDS, SUMS);
            assertEquals(EITHER, decided.zonk(VAR), declared::toString);
            assertEquals(EITHER, decided.zonk(open), declared::toString);
        }
    }

    /** Where several open variables stand at positions they share, which are one is found of all of
     *  them before anything is weighed, so which argument is written first decides nothing. */
    @Test
    void variablesFoundToBeOneByOneAnotherAreWeighedByAllThatIsSaid() {
        BindingOwner application = new BindingOwner.OfValue("m", "f");
        Type.MetaVar b = new Type.MetaVar(application, "b");
        Type.MetaVar c = new Type.MetaVar(application, "c");
        for (Type last : List.of(B, T)) {
            Type come = last.equals(B) ? S : EITHER;
            List<Type> said = List.of(pair(b, S), pair(A, c), pair(last, b));
            for (int[] order : new int[][] {
                    {0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}}) {
                List<Type> given = Arrays.stream(order).mapToObj(said::get).toList();
                Substitution decided = new Substitution();
                decided.decideTogether(List.of(VAR, VAR, VAR), given, KINDS, SUMS)
                        .forEach(fit -> assertEquals(Fit.FITS, fit, given::toString));
                assertEquals(pair(come, come), decided.zonk(VAR), given::toString);
                assertEquals(pair(come, come), decided.zonk(pair(b, c)), given::toString);
            }
        }
    }

    /** Variables that are one stand for the same one of them however often that is said again. */
    @Test
    void theVariableOthersStandForStaysTheOne() {
        Type.MetaVar open = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");
        Substitution decided = new Substitution();
        decided.decide(VAR, open, KINDS, SUMS);
        Type first = decided.zonk(VAR);
        for (List<Type> again : List.of(List.<Type>of(open, VAR), List.<Type>of(VAR, open))) {
            decided.decide(again.getFirst(), again.getLast(), KINDS, SUMS);
            assertEquals(first, decided.zonk(VAR), again::toString);
            assertEquals(first, decided.zonk(open), again::toString);
        }
    }

    /** Where what was said before does not go with two positions being one variable's, the argument
     *  that says they are is the one refused. */
    @Test
    void anArgumentMakingOneOfWhatPartsIsRefused() {
        Type.MetaVar open = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");
        Substitution decided = new Substitution();
        decided.decide(VAR, pair(A, Type.INT), KINDS, SUMS);
        assertInstanceOf(Fit.Disagrees.class,
                decided.decide(VAR, pair(open, open), KINDS, SUMS));
    }

    /** One that comes to stand for another hands it what is bound at it, what the application's
     *  position takes it as and that this names it, and so does one another is a part of. */
    @Test
    void whatWasSaidOfAVariableIsSaidOfTheOneItComesToStandFor() {
        Type.MetaVar open = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");

        Substitution bound = new Substitution();
        bound.decide(VAR, A, KINDS, SUMS);
        bound.stand();
        bound.decide(VAR, open, KINDS, SUMS);
        bound.decide(open, S, KINDS, SUMS);
        assertEquals(A, bound.zonk(VAR));

        Substitution taken = new Substitution();
        taken.standsWhereTaken(VAR, S, KINDS, SUMS);
        taken.decide(VAR, open, KINDS, SUMS);
        taken.decide(open, A, KINDS, SUMS);
        assertTrue(taken.name(VAR, KINDS, SUMS));
        assertEquals(S, taken.zonk(VAR));

        Substitution named = new Substitution();
        named.standsWhereTaken(VAR, S, KINDS, SUMS);
        named.decide(VAR, A, KINDS, SUMS);
        named.name(VAR, KINDS, SUMS);
        named.decide(VAR, open, KINDS, SUMS);
        named.grow(VAR, List.of(T), EnclosingSums.none(KINDS, SUMS));
        assertEquals(S, named.zonk(VAR));

        Substitution part = new Substitution();
        part.standsWhereTaken(VAR, pair(S, S), KINDS, SUMS);
        part.decide(VAR, pair(open, A), KINDS, SUMS);
        part.decide(open, A, KINDS, SUMS);
        assertEquals(pair(A, A), part.allSaidOf((Type.MetaVar) VAR).type());
        assertTrue(part.name(VAR, KINDS, SUMS));
        assertEquals(pair(S, S), part.zonk(VAR));
    }

    /** What the application's position leaves open takes nothing from what it says beside it. */
    @Test
    void thePositionNamesWhatItSaysBesideWhatItLeavesOpen() {
        Type.MetaVar around = new Type.MetaVar(new BindingOwner.OfValue("m", "g"), "c");
        Substitution decided = new Substitution();
        decided.standsWhereTaken(VAR, pair(S, around), KINDS, SUMS);
        decided.decide(VAR, pair(A, Type.INT), KINDS, SUMS);
        assertTrue(decided.name(VAR, KINDS, SUMS));
        assertEquals(pair(S, Type.INT), decided.zonk(VAR));
    }

    private static Type pair(Type first, Type second) {
        return Type.tuple(List.of(first, second));
    }

    /** A case at a position of a variable is taken as no sum around it, whether or not that position
     *  is another variable's. */
    @Test
    void aCaseInsideAVariableIsNotTakenAsItsSum() {
        Type.MetaVar open = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");
        EnclosingSums enclosing = new EnclosingSums(KINDS, SUMS,
                type -> type.equals(A) ? List.of(S) : List.of());
        for (Type first : List.of(A, open)) {
            Substitution decided = new Substitution();
            decided.decide(VAR, pair(A, Type.INT), KINDS, SUMS);
            decided.decide(VAR, pair(first, Type.INT), KINDS, SUMS);
            assertInstanceOf(Fit.Disagrees.class, decided.grow(VAR,
                    List.of(pair(B, Type.INT)), enclosing).getFirst(), first::toString);
        }
    }

    /** What a position the variable has left open is filled with may be open again as often as
     *  there are positions to fill it from, those the function itself left open among them. One
     *  filled from itself has no end, however many beside it stay as they were. */
    @Test
    void whatIsFilledFromAnotherPositionHasAnEndAndWhatIsFilledFromItselfNone() {
        Type empty = Type.list(Type.NOTHING);
        Type seed = Type.tuple(List.of(empty, empty, empty));
        Type come = Type.tuple(List.of(Type.list(empty), Type.list(empty), Type.list(empty)));
        assertEquals(come, decidedFrom(seed, new Handed(is -> Type.tuple(
                List.of(elements(is).get(1), elements(is).get(2), Type.list(empty))))));
        assertEquals(Type.list(come), decidedFrom(empty, new Handed(is -> {
            List<Type> held = ((Type.ListOf) is).element() instanceof Type.TupleOf each
                    ? each.elements() : List.of(empty, empty, empty);
            return Type.list(Type.tuple(List.of(held.get(1), held.get(2), Type.list(empty))));
        })));
        for (Function<Type, Type> endless : List.<Function<Type, Type>>of(
                is -> Type.tuple(List.of(Type.list(elements(is).get(0)), elements(is).get(1),
                        elements(is).get(2))),
                is -> Type.tuple(elements(is).stream().<Type>map(Type::list).toList()))) {
            Handed itself = new Handed(endless);
            decidedFrom(seed, itself);
            assertTrue(itself.read <= 3, "at the seed, at what it answered and at what that filled");
        }
    }

    private static List<Type> elements(Type tuple) {
        return ((Type.TupleOf) tuple).elements();
    }

    /** A function written where it is given, of no type of its own but where it says one. */
    private interface WrittenInPlace extends FunctionsGiven.Given {
        @Override
        default Type own() {
            return null;
        }

        @Override
        default Set<List<Type>> notReadTaking() {
            return Set.of();
        }
    }

    /** A step answering {@code answers} of what it is handed. */
    private static final class Handed implements WrittenInPlace {

        private final Function<Type, Type> answers;
        private int read;

        private Handed(Function<Type, Type> answers) {
            this.answers = answers;
        }

        @Override
        public Type.FnOf declared() {
            return fn(VAR, VAR);
        }

        @Override
        public Type readAt(Type.FnOf takes) {
            read++;
            return triedAt(takes);
        }

        @Override
        public Type triedAt(Type.FnOf takes) {
            return Type.fn(takes.params(),
                    answers.apply(takes.params().getFirst()));
        }

        @Override
        public List<List<Type>> saysItTakes(boolean contested) {
            return List.of();
        }
    }

    /** A parameter is bound at what the values came to, so what a function says afterwards cannot
     *  move it. */
    @Test
    void whatAValueIsBoundAtIsNotMovedByAFunction() {
        Type.MetaVar variable = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "a");
        Substitution decided = new Substitution();
        decided.decide(variable, A, KINDS, SUMS);
        decided.stand();

        decided.decide(variable, S, KINDS, SUMS);

        assertEquals(A, decided.zonk(variable));
        assertInstanceOf(Fit.Disagrees.class, decided.hold(variable, S, KINDS, SUMS));
    }

    /** An argument the reader could not read may hold more, so nothing is said where it could. */
    @Test
    void anUnreadArgumentLeavesOpenWhatItIsWrittenIn() {
        Type.MetaVar variable = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "a");
        Type.MetaVar beside = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");
        List<Type> unread = new ArrayList<>(List.of(Type.INT, Type.INT));
        unread.add(null);
        Substitution decided = new Substitution();

        decided.decideTogether(List.of(variable, beside, Type.option(variable)), unread, KINDS,
                SUMS);

        assertTrue(decided.open(variable), "an `Int` may stand beside a union it is a member of");
        assertEquals(Type.INT, decided.zonk(beside));
    }

    /** A reading put back leaves what was said before it, here and around it, and what is said after
     *  is weighed with that alone. */
    @Test
    void aReadingPutBackSaysNothing() {
        BindingOwner around = new BindingOwner.OfValue("m", "f");
        BindingOwner inside = new BindingOwner.OfValue("m", "g");
        Type.MetaVar outer = new Type.MetaVar(around, "a");
        Type.MetaVar inner = new Type.MetaVar(inside, "a");
        Substitution decided = new Substitution(around, null);
        Substitution within = new Substitution(inside, decided);
        decided.decide(outer, S, KINDS, SUMS);

        Runnable tried = decided.mark();
        within.decide(outer, T, KINDS, SUMS);
        within.decide(inner, A, KINDS, SUMS);
        assertEquals(EITHER, decided.zonk(outer));
        tried.run();

        assertEquals(S, decided.zonk(outer));
        assertTrue(within.open(inner));
        decided.decide(outer, S, KINDS, SUMS);
        assertEquals(S, decided.zonk(outer), "the other name is not among what was said");
    }

    /** What a use in a reading put back gave a function is not among what the function takes. */
    @Test
    void aUseInAReadingPutBackGivesAFunctionNothing() {
        BindingId function = new BindingId(new BindingOwner.OfValue("m", "f"), 0);
        OneTypeForABinding functions = new OneTypeForABinding(KINDS, SUMS);
        functions.given(function, 0, A);

        Runnable read = functions.mark();
        assertEquals(S, functions.given(function, 0, S));
        read.run();
        functions.given(function, 0, T);

        assertTrue(functions.toReadAgain());
        assertEquals(List.of(T), functions.takes(function, 1), "and not the cases of both");
    }

    /** What a value holding nothing left open is what the functions say of it, all of them. */
    @Test
    void whatAnEmptyValueLeftOpenTheFunctionsSayTogether() {
        Type.MetaVar variable = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "a");
        Substitution decided = new Substitution();
        decided.decide(Type.list(variable), Type.list(Type.NOTHING), KINDS, SUMS);
        decided.stand();

        decided.decide(variable, A, KINDS, SUMS);
        decided.decide(variable, S, KINDS, SUMS);

        assertEquals(S, decided.zonk(variable));
    }

    private static final Type VAR =
            new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "a");
    private static final Type BESIDE =
            new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "b");

    private static Type.FnOf fn(Type takes, Type answers) {
        return (Type.FnOf) Type.fn(List.of(takes), answers);
    }

    /** A function given: one with a type of its {@code own}, or one answering {@code answers}
     *  whatever it is told it takes, null where it reads at nothing it is told, and taking
     *  {@code takes} by its own account where nothing tells it. */
    private record Fn(Type.FnOf declared, Type own, Type answers, Type takes)
            implements WrittenInPlace {
        static Fn answering(Type answers) {
            return new Fn(fn(Type.INT, VAR), null, answers, null);
        }

        static Fn taking(Type takes) {
            return new Fn(fn(VAR, Type.BOOL), null, Type.BOOL, takes);
        }

        @Override
        public Type readAt(Type.FnOf told) {
            return answers == null ? null : fn(told.params().getFirst(), answers);
        }

        @Override
        public Type triedAt(Type.FnOf told) {
            return readAt(told);
        }

        @Override
        public List<List<Type>> saysItTakes(boolean contested) {
            return takes == null ? List.of() : List.of(List.of(takes));
        }
    }

    private static Type decidedBy(FunctionsGiven.Given... functions) {
        return decidedFrom(null, functions);
    }

    /** What the variable comes to where values said {@code from} of it, {@code S} being the sum
     *  declared with {@code A}. */
    private static Type decidedFrom(Type from, FunctionsGiven.Given... functions) {
        return decidedFrom(null, from == null ? List.of() : List.of(from), functions);
    }

    /** And where the position the application stands in takes it as {@code expected}. */
    private static Type decidedFrom(Type expected, List<Type> from,
                                    FunctionsGiven.Given... functions) {
        SignatureApplication applied = SignatureApplication.ofHeld(null, new Type.FnOf(
                Stream.concat(from.stream().map(_ -> VAR), Stream.of(fn(VAR, VAR))).toList(), VAR),
                Scope.NONE, new EnclosingSums(KINDS, SUMS,
                        type -> type.equals(A) ? List.of(S) : List.of()));
        applied.settleByValues(expected, from::get);
        FunctionsGiven.decideBy(List.of(functions), applied.decisions(null));
        Type at = applied.at(VAR);
        return at.equals(VAR) ? null : at;
    }

    /** One answering the variable it takes, which it is handed next. */
    private static Fn step(Type answers) {
        return new Fn(fn(VAR, VAR), null, answers, null);
    }

    /** A step's answer and the seed are values of one variable, position by position. */
    @Test
    void aStepGrowsWhatItAccumulates() {
        assertEquals(A, decidedFrom(A, step(A)));
        assertEquals(S, decidedFrom(A, step(S)));
        assertEquals(S, decidedFrom(S, step(A)));
        assertEquals(S, decidedFrom(A, step(B)), "the sum declared with the seed takes both");
        assertEquals(Type.tuple(List.of(S, Type.list(Type.INT))), decidedFrom(
                Type.tuple(List.of(A, Type.list(Type.NOTHING))),
                step(Type.tuple(List.of(S, Type.list(Type.INT))))));
        assertEquals(A, decidedFrom(A, step(Type.INT)));
    }

    /** What a step answers is weighed with all that was said before it, and not with what that came
     *  to: two names among them leave none, whichever of them is said once more, and a position the
     *  step grows changes nothing of one beside it. */
    @Test
    void aStepIsWeighedWithEveryReadingBeforeIt() {
        assertEquals(EITHER, decidedFrom(S, step(T)));
        assertEquals(EITHER, decidedFrom(null, List.of(S, T), step(S)));
        assertEquals(Type.tuple(List.of(EITHER, A)), decidedFrom(Type.tuple(List.of(S, A)),
                step(Type.tuple(List.of(T, A)))));
        assertEquals(Type.tuple(List.of(EITHER, S)), decidedFrom(Type.tuple(List.of(S, A)),
                step(Type.tuple(List.of(T, S)))));
    }

    /** The name the position an application stands in gives is the author's to give. */
    @Test
    void whatThePositionTakesNamesWhatAStepGrows() {
        assertEquals(S, decidedFrom(S, List.of(A), step(T)));
        assertEquals(S, decidedFrom(S, List.of(A), step(B)));
        assertEquals(S, decidedFrom(A, List.of(A), step(S)), "and no less than was answered");
    }

    /** Two variables that are one keep what was said of either together. */
    @Test
    void aStepGrowsTheVariableAnotherStandsFor() {
        BindingOwner application = new BindingOwner.OfValue("m", "f");
        Type.MetaVar variable = new Type.MetaVar(application, "a");
        Type.MetaVar same = new Type.MetaVar(application, "b");
        Substitution decided = new Substitution();
        decided.decide(variable, same, KINDS, SUMS);
        decided.decideTogether(List.of(same, same), List.of(S, T), KINDS, SUMS);

        decided.grow(variable, List.of(S), EnclosingSums.none(KINDS, SUMS));

        assertEquals(EITHER, decided.zonk(variable));
        assertEquals(EITHER, decided.zonk(same));
    }

    /** What a position takes of a variable written at several places is said by all of them. */
    @Test
    void whatIsExpectedAtSeveralPlacesIsWeighedTogether() {
        for (List<Type> expected : List.of(List.of(S, T, S), List.of(S, S, T), List.of(T, S, S))) {
            assertEquals(EITHER, expectedAt(expected), () -> "of " + expected);
        }
        assertEquals(S, expectedAt(List.of(A, B, S)));
        assertEquals(VAR, expectedAt(List.of(A, B, A)), "what does not go together says nothing");
    }

    private static Type expectedAt(List<Type> expected) {
        Substitution decided = new Substitution();
        decided.expect(Type.tuple(List.of(VAR, VAR, VAR)), Type.tuple(expected), KINDS, SUMS);
        return decided.zonk(VAR);
    }

    /** One that does not read at a case is read at the sum declared with it, and at nothing after
     *  that. */
    @Test
    void aStepThatDoesNotReadAtACaseIsReadAtItsSum() {
        assertEquals(S, decidedFrom(A, step(null)));
        assertEquals(B, decidedFrom(B, step(null)));
    }

    /** A function that reads only where it is told it takes one of {@code at}. */
    private record ReadingOnlyAt(Set<Type> at, Type answers) implements WrittenInPlace {
        @Override
        public Type.FnOf declared() {
            return fn(VAR, VAR);
        }

        @Override
        public Type readAt(Type.FnOf takes) {
            Type told = takes.params().getFirst();
            return at.contains(told) ? fn(told, answers) : null;
        }

        @Override
        public Type triedAt(Type.FnOf takes) {
            return readAt(takes);
        }

        @Override
        public List<List<Type>> saysItTakes(boolean contested) {
            return List.of();
        }
    }

    /** Two functions sharing a variable have a case be one sum they both read at and that takes what
     *  each of them answers, whichever of them is written first. */
    @Test
    void functionsSharingAVariableGrowACaseToOneSumTogether() {
        Type c = data("C");
        Type wide = data("Wide");
        DeclarationKinds kinds = key -> key.name().equals("Wide")
                ? DeclarationKind.SUM : KINDS.of(key);
        SumCases sums = sum -> sum.equals(name("Wide"))
                ? new SumCases.NonEnumeration(List.of(name("A"), name("B"), name("C")))
                : SUMS.of(sum);
        ReadingOnlyAt answersB = new ReadingOnlyAt(Set.of(S, wide), B);
        ReadingOnlyAt answersC = new ReadingOnlyAt(Set.of(S, wide), c);
        ReadingOnlyAt onlyNarrow = new ReadingOnlyAt(Set.of(S), B);

        for (List<Type> declared : List.of(List.of(S, wide), List.of(wide, S))) {
            EnclosingSums enclosing = new EnclosingSums(kinds, sums,
                    type -> type.equals(A) ? declared : List.of());
            assertEquals(wide, grownFromA(enclosing, answersB, answersC));
            assertEquals(wide, grownFromA(enclosing, answersC, answersB));
            assertEquals(S, grownFromA(enclosing, answersB, answersB), "and no wider than it must");
            assertEquals(S, grownFromA(enclosing, onlyNarrow, answersC),
                    "the one sum both read at, which the answer of one is then held to");
            assertEquals(S, grownFromA(enclosing, answersC, onlyNarrow));
        }
    }

    /** A function answering {@code answers} of all it is told it takes. */
    private record Told(Type.FnOf declared, Function<List<Type>, Type> answers)
            implements WrittenInPlace {
        @Override
        public Type readAt(Type.FnOf takes) {
            Type answer = answers.apply(takes.params());
            return answer == null ? null : Type.fn(takes.params(), answer);
        }

        @Override
        public Type triedAt(Type.FnOf takes) {
            return readAt(takes);
        }

        @Override
        public List<List<Type>> saysItTakes(boolean contested) {
            return List.of();
        }
    }

    /** The sum a case is taken as is one the functions read at beside what the others of the round
     *  answered, whichever of them is written first. */
    @Test
    void aSumIsChosenByWhatTheRoundSaysOfTheOtherVariables() {
        Type wide = data("Wide");
        DeclarationKinds kinds = key -> key.name().equals("Wide")
                ? DeclarationKind.SUM : KINDS.of(key);
        SumCases sums = sum -> sum.equals(name("Wide"))
                ? new SumCases.NonEnumeration(List.of(name("A"), name("B"), name("C")))
                : SUMS.of(sum);
        EnclosingSums enclosing = new EnclosingSums(kinds, sums,
                type -> type.equals(A) ? List.of(S, wide) : List.of());
        Told step = new Told(fn(VAR, VAR), _ -> B);
        Told beside = new Told(fn(VAR, BESIDE), _ -> Type.INT);
        Told both = new Told((Type.FnOf) Type.fn(List.of(VAR, BESIDE), Type.BOOL),
                takes -> takes.getLast().equals(Type.INT) ? Type.BOOL : null);

        assertEquals(S, grownFromA(enclosing, step, beside, both));
        assertEquals(S, grownFromA(enclosing, beside, step, both));
    }

    /** Of two sums of the same cases, one a function answers is named and one only tried is not. */
    @Test
    void aSumThatWasOnlyTriedIsNotOneThatWasNamed() {
        Set<Type> both = Set.of(S, T);
        for (List<Type> declared : List.of(List.of(S, T), List.of(T, S))) {
            EnclosingSums enclosing = new EnclosingSums(KINDS, SUMS,
                    type -> type.equals(A) ? declared : List.of());
            assertEquals(S, grownFromA(enclosing, new ReadingOnlyAt(both, S)));
            assertEquals(EITHER, grownFromA(enclosing, new ReadingOnlyAt(both, B)));
            assertEquals(EITHER, grownFromA(enclosing, new ReadingOnlyAt(both, S),
                    new ReadingOnlyAt(both, T)));
        }
    }

    /** What a function says it takes stays what the variable is where it takes every answer, though
     *  the answers alone come to nothing. */
    @Test
    void whatAFunctionTakesHoldsAnswersThatPart() {
        Fn takesS = new Fn(fn(VAR, VAR), null, A, S);
        assertEquals(S, decidedFrom(null, takesS, step(B)));
        assertEquals(S, decidedFrom(null, step(B), takesS));
    }

    private static Type grownFromA(EnclosingSums enclosing, FunctionsGiven.Given... functions) {
        Substitution decided = new Substitution();
        decided.decide(VAR, A, enclosing.kinds(), enclosing.sums());
        FunctionsGiven.decideBy(List.of(functions), decided.with(enclosing, null));
        return decided.zonk(VAR);
    }

    /** One answering what it is given inside a list would be told something deeper each time. */
    @Test
    void aFunctionThatNeverAnswersWhatItIsToldIsNotReadForEver() {
        List<Type> told = new ArrayList<>();
        FunctionsGiven.Given wrapping = new WrittenInPlace() {
            @Override
            public Type.FnOf declared() {
                return fn(VAR, VAR);
            }

            @Override
            public Type readAt(Type.FnOf takes) {
                told.add(takes.params().getFirst());
                return fn(takes.params().getFirst(), Type.list(takes.params().getFirst()));
            }

            @Override
            public Type triedAt(Type.FnOf takes) {
                return readAt(takes);
            }

            @Override
            public List<List<Type>> saysItTakes(boolean contested) {
                return List.of();
            }
        };
        Substitution decided = new Substitution();
        decided.decide(VAR, Type.list(Type.NOTHING), KINDS, SUMS);

        FunctionsGiven.decideBy(List.of(wrapping),
                decided.with(EnclosingSums.none(KINDS, SUMS), null));

        Type empty = Type.list(Type.NOTHING);
        assertEquals(List.of(empty, Type.list(empty), Type.list(Type.list(empty))), told,
                "at what the value left open, at what it answered, and once at what that filled");
    }

    /** No position of such a function lines up with one of the declaration's. */
    @Test
    void aFunctionOfAnotherNumberOfParametersSaysNothing() {
        Type two = Type.fn(List.of(A, A), B);
        for (Type.FnOf declared : List.of(fn(VAR, Type.BOOL), fn(VAR, VAR), fn(Type.INT, VAR))) {
            assertNull(decidedBy(new Fn(declared, two, null, null)));
        }
    }

    /** The values decide a position they say something of, and the functions the one beside it. */
    @Test
    void whatTheValuesLeaveOpenInsideACollectionTheFunctionsSay() {
        Reading value = new Reading(Type.tuple(List.of(A, Type.list(Type.NOTHING))), false, 0);
        Reading function = new Reading(Type.tuple(List.of(S, Type.list(Type.INT))), true, 1);
        Type come = Type.tuple(List.of(A, Type.list(Type.INT)));

        assertEquals(come, OneTypeForAVariable.of(List.of(value, function), KINDS, SUMS).type());
        assertEquals(come, OneTypeForAVariable.of(List.of(function, value), KINDS, SUMS).type());
    }

    @Test
    void theFunctionsOfARoundDecideTogether() {
        assertEquals(S, decidedBy(Fn.answering(A), Fn.answering(B), Fn.answering(S)));
        assertEquals(A, decidedBy(Fn.taking(S), Fn.taking(A)));
    }

    /** What one answers is what another is told it takes, so what that one takes by its own account
     *  is not asked, wherever the two are written. */
    @Test
    void aFunctionIsToldWhatAnotherDecides() {
        assertEquals(S, decidedBy(Fn.taking(A), Fn.answering(S)));
        assertEquals(S, decidedBy(Fn.answering(S), Fn.taking(A)));
    }

    @Test
    void aVariableIsContestedWhereTwoFunctionsSaySomethingOfIt() {
        Type.FnOf answers = Fn.answering(A).declared();
        Type.FnOf takes = Fn.taking(A).declared();

        assertEquals(Set.of(0, 2), FunctionsGiven.contesting(
                List.of(answers, fn(Type.INT, BESIDE), takes), _ -> true));
        assertEquals(Set.of(), FunctionsGiven.contesting(List.of(answers, takes), _ -> false));
        assertEquals(Set.of(), FunctionsGiven.contesting(List.of(fn(VAR, VAR)), _ -> true));
    }

    /** One with a type of its own says what it takes when the others do, and no sooner. */
    @Test
    void aFunctionWithATypeOfItsOwnDoesNotSayWhatItTakesAheadOfTheRest() {
        Fn own = new Fn(fn(VAR, Type.BOOL), fn(S, Type.BOOL), null, null);

        assertEquals(A, decidedBy(own, Fn.taking(A)));
        assertEquals(A, decidedBy(Fn.taking(A), own));
    }

    /** Where nothing says what several of them take, what they answer whatever it is decides. */
    @Test
    void functionsNothingSaysTheParametersOfAnswerTogether() {
        Fn a = new Fn(fn(VAR, VAR), null, A, null);
        Fn s = new Fn(fn(VAR, VAR), null, S, null);

        assertEquals(S, decidedBy(a, s));
        assertEquals(S, decidedBy(s, a));
    }

    /** What a function takes decides a variable only where none of the others would answer it. */
    @Test
    void aFunctionIsNotAskedWhatItTakesWhereAnotherWillAnswerIt() {
        Fn through = new Fn(fn(BESIDE, VAR), null, S, Type.INT);

        assertEquals(S, decidedBy(through, Fn.taking(A)));
        assertEquals(S, decidedBy(Fn.taking(A), through));
    }
}
