package souther.compiler.check;

import souther.compiler.check.OneTypeForAVariable.Answer;
import souther.compiler.check.OneTypeForAVariable.Reading;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        assertEquals(2, answer.argument());
    }

    /** Both ways an application settles its variables, given the same arguments. */
    @Test
    void aStandingCallAndAnExpandedOneSettleTheSame() {
        List<Type> arguments = List.of(A, Type.option(B), Type.list(S));

        Map<String, Type> bind = new HashMap<>();
        SignatureApplication.settle(shapes(Type.var("a")), arguments, bind, KINDS, SUMS);
        assertEquals(S, bind.get("a"));

        Type.MetaVar variable = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "a");
        Substitution decided = new Substitution();
        assertTrue(decided.decideTogether(shapes(variable), arguments, KINDS, SUMS).stream()
                .allMatch(Fit.Fits.class::isInstance));
        assertEquals(S, decided.zonk(variable));
    }

    private static List<Type> shapes(Type variable) {
        return List.of(variable, Type.option(variable), Type.list(variable));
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
    void anUnreadArgumentLeavesOpenWhatItCouldMakeMoreOf() {
        Type.MetaVar variable = new Type.MetaVar(new BindingOwner.OfValue("m", "f"), "a");
        List<Type> unread = new ArrayList<>();
        unread.add(A);
        unread.add(null);

        Substitution ofData = new Substitution();
        ofData.decideTogether(List.of(variable, Type.option(variable)), unread, KINDS, SUMS);
        assertTrue(ofData.open(variable));

        unread.set(0, Type.INT);
        Substitution ofInt = new Substitution();
        ofInt.decideTogether(List.of(variable, Type.option(variable)), unread, KINDS, SUMS);
        assertEquals(Type.INT, ofInt.zonk(variable));
    }
}
