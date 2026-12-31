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

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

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
        assertEquals(AT_K, standsAt(X, reads.taking(choice, new Denotation(read(K), top()), 2)));
    }

    /** One of the values a name may hold, settled after another name was given it. */
    @Test
    void aNameReadAsOneOfItsValuesIsThatValueUnderANameGivenItBefore() {
        Core written = new Core.ListLit(List.of(read(N), read(K)), Type.list(Type.INT), POS);
        InputReads reads = top(new ElementBindings(Map.of(X, List.of(new HeldIn(written,
                HeldIn.Part.ELEMENT, HowAClosureIsApplied.TO_EVERY_ELEMENT, false))), Map.of(),
                ElementProvenance.NONE, Map.of())).and(binder(Y), read(X));

        assertEquals(AT_K, standsAt(Y, reads.settling(X, new Denotation(read(K), reads))));
    }

    /** So a question asked of the value is one question, whatever was bound on the ways to it. */
    @Test
    void whatIsReachedFromTwoPlacesUnderOneChoiceIsOneValueInOneReading() {
        Core choice = sum(read(N), read(K));
        Core value = sum(read(N), read(N));
        InputReads bound = top().and(binder(X), value)
                .taking(choice, new Denotation(read(K), top()), 2);

        assertSame(held(X, bound.and(binder(Y), read(N))).at(),
                held(X, bound.and(binder(SPARE), read(K))).at());
    }

    /** Built apart, one name at a time, each reading the one before it twice: as many ways to the
     *  first as double with each name, and one comparison for each name. */
    @Test
    void readingsBoundAlikeAreEqualHoweverManyWaysLeadToWhatTheyShare() {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            InputReads one = chained(40, N);
            InputReads other = chained(40, N);

            assertEquals(one, other);
            assertEquals(one.hashCode(), other.hashCode());
            assertNotEquals(one, chained(40, K));
            Core choice = sum(read(N), read(K));
            assertNotEquals(one, other.taking(choice, new Denotation(read(K), top()), 2));
        });
    }

    private static InputReads chained(int length, BindingId first) {
        InputReads reads = top().and(binder(new BindingId(OWNER, 10)), read(first));
        for (int i = 1; i <= length; i++) {
            Core before = read(new BindingId(OWNER, 9 + i));
            reads = reads.handing(new BindingId(OWNER, 10 + i),
                    new Denotation(sum(before, before), reads), NEWTYPES);
        }
        return reads;
    }
}
