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
import souther.compiler.types.BinOp;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.Type;
import souther.test.OnItsOwnStack;

import java.util.AbstractList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a name holds is a value and the names it was bound under, whatever is bound after it; which
 * choices are taken is the reader's, and reaches every value the reader comes to.
 */
class WhatANameHoldsIsSettledWhereItIsBoundTest {

    private static final SourcePos POS = new SourcePos(0, 0);
    private static final BindingOwner OWNER = new BindingOwner.OfValue("example", "f");
    private static final BindingId N = new BindingId(OWNER, 0);
    private static final BindingId K = new BindingId(OWNER, 1);
    private static final BindingId X = new BindingId(OWNER, 2);
    private static final BindingId Y = new BindingId(OWNER, 3);
    private static final BindingId SPARE = new BindingId(OWNER, 4);
    private static final ValuesAt AT_N = new ValuesAt.At(TermPath.of("n"));
    private static final ValuesAt AT_K = new ValuesAt.At(TermPath.of("k"));

    private static final Symbols SYMBOLS = Symbols.none(DefaultStdlib.get());
    private static final DeclarationNewtypes NEWTYPES = DeclarationNewtypes.asWritten(SYMBOLS);

    /** A reading of the two parameters, made anew: equal to every other and none of them. */
    private static InputReads top(ElementBindings elements) {
        return InputReads.written(Map.of(N, TermPath.of("n"), K, TermPath.of("k")), Map.of(),
                elements);
    }

    private static InputReads top() {
        return top(ElementBindings.NONE);
    }

    private static Core.Read read(BindingId binding) {
        return new Core.Read("a", binding, Type.INT, POS);
    }

    private static Core.Binder binder(BindingId binding) {
        return new Core.Binder("a", binding);
    }

    private static Core sum(Core left, Core right) {
        return new Core.Binary(BinOp.ADD, left, right, Core.BinaryReading.AS_THEY_STAND,
                ConstructOccurrence.unwritten(), Type.INT, POS);
    }

    private static ValuesAt standsAt(BindingId binding, InputReads reads) {
        return reads.pathOf(read(binding), NEWTYPES);
    }

    private static Denotation held(BindingId binding, InputReads reads) {
        return assertInstanceOf(ReadMeaning.Through.class,
                reads.meaningOf(read(binding), SYMBOLS, NEWTYPES)).denotes();
    }

    /** What is answered inside a {@code let} is kept by the reading it is answered in, so every
     *  walk that goes into it from one reading is in one reading there. */
    @Test
    void aLetGoneIntoAgainFromOneReadingIsReadInOneReading() {
        InputReads at = top();
        Core given = sum(read(N), read(K));

        InputReads inside = at.and(binder(X), given);

        assertSame(inside, at.and(binder(X), given));
        assertNotEquals(inside, at.and(binder(X), read(N)));
    }

    @Test
    void aNameBoundAgainIsNotWhatANameBoundBeforeItReads() {
        InputReads reads = top().and(binder(X), read(N)).and(binder(Y), read(X))
                .and(binder(X), read(K));

        assertEquals(AT_N, standsAt(Y, reads));
        assertEquals(AT_K, standsAt(X, reads));
    }

    @Test
    void aParameterHandedAnotherValueLeavesWhatTheCallBeforeItReadAlone() {
        InputReads first = top().handing(X, new Denotation(read(N), top()), NEWTYPES)
                .and(binder(Y), read(X));
        InputReads second = first.handing(X, new Denotation(read(K), top()), NEWTYPES);

        assertEquals(AT_N, standsAt(Y, second));
        assertEquals(AT_K, standsAt(X, second));
    }

    @Test
    void aChoiceTakenAfterANameWasBoundIsTakenInWhatItHolds() {
        Core choice = sum(read(N), read(K));
        InputReads reads = top().and(binder(X), choice);

        assertEquals(new ValuesAt.NotAPosition(), standsAt(X, reads));
        assertEquals(AT_K, standsAt(X, reads.taking(new Denotation(choice, reads),
                new Denotation(read(K), top()), 2)));
    }

    /** One node read of a name that is one value and then another, as a closure's body is on two
     *  applications: two choices, and what was taken of the first is not taken of the second. */
    @Test
    void aChoiceTakenIsNotTakenOfWhatTheSameNodeIsOnceANameItReadsIsAnotherValue() {
        Core choice = sum(read(X), read(K));
        Denotation first = new Denotation(choice,
                top().handing(X, new Denotation(integer(3), top()), NEWTYPES));
        Denotation second = new Denotation(choice,
                top().handing(X, new Denotation(integer(7), top()), NEWTYPES));
        InputReads taken = top().taking(first, new Denotation(read(K), top()), 2);

        assertTrue(taken.takes(first));
        assertFalse(taken.takes(second));
    }

    /** A name the value does not read makes no other of it, though one it does read was given what
     *  it is where that name was bound already. */
    @Test
    void aChoiceIsOneWhateverIsBoundBesideTheNamesItReads() {
        Core choice = sum(read(X), read(K));
        Core given = sum(read(N), read(N));
        Denotation narrow = new Denotation(choice, top().and(binder(X), given));
        Denotation wide = new Denotation(choice,
                top().and(binder(SPARE), read(K)).and(binder(X), given));

        assertTrue(top().taking(narrow, new Denotation(read(K), top()), 2).takes(wide));
    }

    /** A name read as one of what it may be, and then bound again: what was given it before is that
     *  one still, and the name as it is bound now is none of them. */
    @Test
    void aNameBoundAgainIsNotReadAsWhatItWasSettledAsBefore() {
        Denotation one = new Denotation(integer(1), top());
        BindingEnvironment bound = NothingBound.yet().binding(X, oneOf(one.value(), integer(2)));
        InputReads again = bound.binding(Y, WhatANameIs.of(new Denotation(read(X), bound.reading()),
                WhatANameIs.How.GIVEN_BY_THE_BODY)).binding(X, oneOf(integer(3), integer(4)))
                .reading().settling(new Denotation(read(X), bound.reading()), one);

        assertEquals(integer(1), again.denotes(read(Y), SYMBOLS, NEWTYPES).value());
        assertEquals(List.of(integer(3), integer(4)), assertInstanceOf(ReadMeaning.OneOf.class,
                again.meaningOf(read(X), SYMBOLS, NEWTYPES)).everyValueItMayBe().stream()
                .map(Denotation::value).toList());
    }

    private static Core integer(long value) {
        return new Core.Int(value, Type.INT, POS);
    }

    private static WhatANameIs oneOf(Core first, Core second) {
        return WhatANameIs.oneOf(List.of(
                ReadMeaning.Occurrence.always(new Denotation(first, top()), 0),
                ReadMeaning.Occurrence.always(new Denotation(second, top()), 1)));
    }

    /** One of the values a name may hold, settled after another name was given it. */
    @Test
    void aNameReadAsOneOfItsValuesIsThatValueUnderANameGivenItBefore() {
        Core written = new Core.ListLit(List.of(read(N), read(K)), Type.list(Type.INT), POS);
        InputReads reads = top(new ElementBindings(Map.of(X, List.of(new HeldIn(written,
                HeldIn.Part.ELEMENT, HowAClosureIsApplied.TO_EVERY_ELEMENT, false))), Map.of(),
                ElementProvenance.NONE, Map.of())).and(binder(Y), read(X));

        assertEquals(AT_K, standsAt(Y, reads.settling(new Denotation(read(X), reads),
                new Denotation(read(K), reads))));
    }

    /** So a question asked of the value is one question, whatever was bound on the ways to it. */
    @Test
    void whatIsReachedFromTwoPlacesUnderOneChoiceIsOneValueInOneReading() {
        Core choice = sum(read(N), read(K));
        Core value = sum(read(N), read(N));
        InputReads bound = top().and(binder(X), value)
                .taking(new Denotation(choice, top()), new Denotation(read(K), top()), 2);

        assertEquals(held(X, bound.and(binder(Y), read(N))).at(),
                held(X, bound.and(binder(SPARE), read(K))).at());
    }

    /** A parameter handed what the same parameter was handed before: the second one met is not the
     *  first come round, and is read through to what the first was handed. */
    @Test
    void aParameterHandedWhatItWasHandedBeforeIsReadThroughBoth() {
        Core value = sum(read(N), read(K));
        InputReads first = top().handing(X, new Denotation(value, top()), NEWTYPES);
        InputReads second = top().handing(X, new Denotation(read(X), first), NEWTYPES);

        assertEquals(value, second.denotes(read(X), SYMBOLS, NEWTYPES).value());
    }

    /** Every way a name comes to be something, after every other: nothing the earlier one said is
     *  left beside what the later says. */
    @Test
    void aNameBoundAgainIsWhatTheLaterBindingAloneMakesIt() {
        InputReads elsewhere = top();
        List<UnaryOperator<BindingEnvironment>> ways = List.of(
                names -> names.binding(X, WhatANameIs.standingAt(TermPath.of("n"))),
                names -> names.binding(X, WhatANameIs.of(new Denotation(read(K), elsewhere),
                        WhatANameIs.How.GIVEN_BY_THE_BODY)),
                names -> names.binding(X, WhatANameIs.of(new Denotation(read(N), elsewhere),
                        WhatANameIs.How.HANDED_OVER)),
                names -> names.binding(X, WhatANameIs.NOTHING_SAID),
                names -> names.handing(X, new Core.Int(1, Type.INT, POS)));

        for (UnaryOperator<BindingEnvironment> before : ways) {
            for (UnaryOperator<BindingEnvironment> later : ways) {
                BindingEnvironment alone = later.apply(NothingBound.yet());
                BindingEnvironment again = later.apply(before.apply(NothingBound.yet()));

                assertEquals(alone.holdingOf(X), again.holdingOf(X));
                assertEquals(alone.roleOf(X), again.roleOf(X));
            }
        }
    }

    /**
     * What readings are but for what was handed, compared in every order and with what they share
     * shared: whether two are the same is decided by the two alone, so it is what it is for two
     * made apart that nothing was compared with, and two that are each the same as a third are the
     * same.
     */
    @Test
    void beingTheSameButForWhatIsHandedIsOneRelationInWhateverOrderItIsAsked() {
        Supplier<BindingEnvironment> begun = () -> givenX(handed(NothingBound.yet(), 1));
        List<UnaryOperator<BindingEnvironment>> made = List.of(
                names -> names,
                names -> handed(names, 2),
                _ -> givenX(handed(NothingBound.yet(), 2)),
                names -> handed(names, 1));
        int size = made.size();
        boolean[][] same = new boolean[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                same[i][j] = made.get(i).apply(begun.get()).butForWhatIsHanded()
                        .equals(made.get(j).apply(begun.get()).butForWhatIsHanded());
            }
        }
        for (int first = 0; first < size * size; first++) {
            BindingEnvironment shared = begun.get();
            List<BindingEnvironment> kept = made.stream().map(each -> each.apply(shared)).toList();
            for (int n = 0; n < size * size; n++) {
                int pair = (first + n) % (size * size);
                assertEquals(same[pair / size][pair % size],
                        kept.get(pair / size).butForWhatIsHanded()
                                .equals(kept.get(pair % size).butForWhatIsHanded()));
            }
        }
        for (int i = 0; i < size; i++) {
            assertTrue(same[i][i]);
            for (int j = 0; j < size; j++) {
                assertEquals(same[i][j], same[j][i]);
                for (int k = 0; k < size; k++) {
                    assertTrue(!same[i][j] || !same[j][k] || same[i][k]);
                }
            }
        }
        assertTrue(same[0][2], "the name is given the same, on applications handing other values");
    }

    /** What a value is read to turns on what was handed to the names it reads, itself or through
     *  what they were given, and on nothing handed to another. */
    @Test
    void aValueIsReadAsAnotherWhereTheNamesItReadsWereHandedTheSame() {
        InputReads one = givenX(handed(NothingBound.yet(), 1)).reading();
        InputReads other = givenX(handed(NothingBound.yet(), 2)).reading();

        assertFalse(new Denotation(read(X), one).isReadAs(new Denotation(read(X), other)));
        assertFalse(new Denotation(read(Y), one).isReadAs(new Denotation(read(Y), other)));
        assertTrue(new Denotation(read(N), one).isReadAs(new Denotation(read(N), other)));
        assertTrue(new Denotation(read(Y), one).isReadAs(new Denotation(read(Y),
                givenX(handed(NothingBound.yet(), 1)).reading())));
    }

    /** And an element of a container is another where what the container reads was handed another,
     *  whatever the name of the element is said to be beside that. */
    @Test
    void anElementIsReadAsAnotherWhereItsContainerIs() {
        Core written = new Core.ListLit(List.of(read(X)), Type.list(Type.INT), POS);
        BindingEnvironment held = NothingBound.yet().holdingAnElement(Y, new HeldIn(written,
                HeldIn.Part.ELEMENT, HowAClosureIsApplied.TO_EVERY_ELEMENT, false));
        Denotation one = new Denotation(read(Y), handed(held, 1).reading());

        assertFalse(one.isReadAs(new Denotation(read(Y), handed(held, 2).reading())));
        assertTrue(one.isReadAs(new Denotation(read(Y), handed(held, 1).reading())));
    }

    /** The same where the container is one the body binds beside the way to the element. */
    @Test
    void anElementIsAnotherWhereAContainerBoundBesideTheWayIs() {
        Core written = new Core.ListLit(List.of(read(X)), Type.list(Type.INT), POS);
        InputReads beside = top(new ElementBindings(Map.of(Y, List.of(new HeldIn(read(SPARE),
                HeldIn.Part.ELEMENT, HowAClosureIsApplied.TO_EVERY_ELEMENT, false))),
                Map.of(SPARE, written), ElementProvenance.NONE, Map.of()));
        InputReads one = beside.and(binder(X), integer(1));

        assertFalse(one.isTheValue(read(Y), new Denotation(read(Y),
                beside.and(binder(X), integer(2)))));
        assertTrue(one.isTheValue(read(Y), new Denotation(read(Y),
                beside.and(binder(X), integer(1)))));
    }

    /** What an arm opens is a part of what the name it binds is: two calls are two names, by what
     *  each reads as much as by how each is written. */
    @Test
    void aNameAnArmBindsIsAnotherWhereTheCallItOpensIs() {
        for (boolean underAKey : new boolean[] {true, false}) {
            BindingEnvironment one = opening(1, underAKey);

            assertNotEquals(one, opening(2, underAKey));
            assertNotEquals(one.valueOf(Y), opening(2, underAKey).valueOf(Y));
            assertEquals(one, opening(1, underAKey));
            assertEquals(one.valueOf(Y), opening(1, underAKey).valueOf(Y));
        }
    }

    private static BindingEnvironment opening(long handed, boolean underAKey) {
        return NothingBound.yet().binding(Y, WhatANameIs.NOTHING_SAID.opening(
                new WhatANameIs.Opened(new Denotation(read(X),
                        handed(NothingBound.yet(), handed).reading()), underAKey)));
    }

    /** The entries names are the value of are found in the order they were bound, so names bound
     *  in another order are other names where that order is. */
    @Test
    void namesAreTheSameOnlyWhereTheEntriesAreFoundInOneOrder() {
        WhatANameIs entry = anEntry();

        assertNotEquals(NothingBound.yet().binding(X, entry).binding(Y, entry),
                NothingBound.yet().binding(Y, entry).binding(X, entry));
        assertEquals(NothingBound.yet().binding(X, entry).binding(K, WhatANameIs.NOTHING_SAID),
                NothingBound.yet().binding(K, WhatANameIs.NOTHING_SAID).binding(X, entry));
    }

    /** And that order is the one each name was last bound in: a name bound again to the very entry
     *  it held is where that binding is, as one bound there alone is. */
    @Test
    void aNameBoundAgainIsFoundWhereItWasBoundLast() {
        WhatANameIs entry = anEntry();

        assertEquals(NothingBound.yet().binding(Y, entry).binding(X, entry),
                NothingBound.yet().binding(X, entry).binding(Y, entry).binding(X, entry));
    }

    private static WhatANameIs anEntry() {
        return WhatANameIs.NOTHING_SAID.ofTheEntry(new InputReads.EntryLookedUp(
                TermPath.of("n").element(), new Denotation(read(N), top())));
    }

    /** How long a chain of names is, is a model's to say: a value at the end of one is made and
     *  compared on a stack that holds no call for each. */
    @Test
    void aValueAtTheEndOfAChainOfNamesIsMadeAndComparedWithoutACallForEach() {
        assertTrue(OnItsOwnStack.ask("comparing the ends of two chains of names", 512 * 1024,
                () -> endOfAChain().equals(endOfAChain())));
    }

    private static ValueRead endOfAChain() {
        BindingEnvironment names = NothingBound.yet();
        for (int i = 1; i <= 2_000; i++) {
            names = names.binding(new BindingId(OWNER, 10 + i), WhatANameIs.of(
                    new Denotation(read(new BindingId(OWNER, 9 + i)), names.reading()),
                    WhatANameIs.How.GIVEN_BY_THE_BODY));
        }
        return names.valueOf(read(new BindingId(OWNER, 2_010)));
    }

    private static BindingEnvironment handed(BindingEnvironment names, long value) {
        return names.handing(X, new Core.Int(value, Type.INT, POS));
    }

    private static BindingEnvironment givenX(BindingEnvironment names) {
        return names.binding(Y, WhatANameIs.of(new Denotation(read(X), names.reading()),
                WhatANameIs.How.GIVEN_BY_THE_BODY));
    }

    /** Built apart, each name reading the one before it: what the last holds is reached along as
     *  many ways as double with each name, and each name is held against the other's once. */
    @Test
    void readingsBoundAlikeAreEqualAndEachNameIsComparedOnce() {
        int names = 8;
        int[] compared = {0};

        assertEquals(chained(names, N, compared), chained(names, N, compared));
        assertEquals(names, compared[0]);
        assertNotEquals(chained(names, N, compared), chained(names, K, compared));
    }

    private static InputReads chained(int length, BindingId first, int[] compared) {
        InputReads reads = top().and(binder(new BindingId(OWNER, 10)), read(first));
        for (int i = 1; i <= length; i++) {
            Core before = new Core.ListLit(new Counted(read(new BindingId(OWNER, 9 + i)), compared),
                    Type.list(Type.INT), POS);
            reads = reads.and(binder(new BindingId(OWNER, 10 + i)), before);
        }
        return reads;
    }

    /** One value, counting how often it is held against another. */
    private static final class Counted extends AbstractList<Core> {

        private final Core only;
        private final int[] compared;

        Counted(Core only, int[] compared) {
            this.only = only;
            this.compared = compared;
        }

        @Override
        public Core get(int index) {
            return Objects.checkIndex(index, 1) == 0 ? only : null;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public boolean equals(Object other) {
            compared[0]++;
            return super.equals(other);
        }

        @Override
        public int hashCode() {
            return super.hashCode();
        }
    }
}
