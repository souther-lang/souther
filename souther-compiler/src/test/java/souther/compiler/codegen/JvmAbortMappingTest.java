package souther.compiler.codegen;

import souther.compiler.DefaultStdlib;
import souther.compiler.ShortRuntime;
import souther.compiler.abort.AbortKind;
import souther.compiler.core.Kernel;
import souther.compiler.core.KernelContracts;
import souther.compiler.types.Type;
import souther.runtime.Admissions;
import souther.runtime.Capacity;
import souther.runtime.ConstraintFailure;
import souther.runtime.ConstraintViolation;
import souther.runtime.DecimalMath;
import souther.runtime.EnsuresFailure;
import souther.runtime.HALF_UP;
import souther.runtime.IntMath;
import souther.runtime.InvariantFailure;
import souther.runtime.Lists;
import souther.runtime.Maps;
import souther.runtime.OutOfRoom;
import souther.runtime.Rational;
import souther.runtime.RationalMath;
import souther.runtime.Sets;
import souther.runtime.Strings;
import souther.runtime.Temporals;
import souther.runtime.UnreachableReached;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.function.Executable;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URL;
import java.net.URLClassLoader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * {@link JvmAbortMapping} is exhaustive, and {@code souther-runtime} actually raises the class it
 * names, saying the very {@link AbortKind} the kernel's contract does — so an operation whose
 * runtime ends for one kind and says another fails here, though the two are one class.
 *
 * <p>The calls are declared, in {@link #OF_A_KERNEL}, {@link #ON_A_SHORT_RUNTIME} and
 * {@link #OF_NO_KERNEL}, and no reason is left out of them for a test elsewhere. Whether each ends as
 * it is declared to is one question, asked of each by a test of its own; whether they reach
 * everything a contract names is another, read off the declarations alone.
 */
class JvmAbortMappingTest {

    private static final KernelContracts KERNELS =
            KernelContracts.of(DefaultStdlib.get().kernelSignatures());

    /** One reason one kernel's contract names. */
    private record Reason(Kernel kernel, AbortKind kind) {}

    /** A call of {@code reason}'s kernel, on {@code input}, that ends for its kind. */
    private record KernelCall(Reason reason, String input, Executable raises) {}

    /** An end for {@code kind} that no kernel's contract names: {@code what} it is of. */
    private record OtherEnd(AbortKind kind, String what, Executable raises) {}

    private static KernelCall noPlace(Kernel kernel, String input, Executable raises) {
        return new KernelCall(new Reason(kernel, AbortKind.REQUIRED_FORM_HAS_NO_PLACE), input, raises);
    }

    private static KernelCall byZero(Kernel kernel, String input, Executable raises) {
        return new KernelCall(new Reason(kernel, AbortKind.DIVISION_BY_ZERO), input, raises);
    }

    private static KernelCall badBounds(Kernel kernel, String input, Executable raises) {
        return new KernelCall(new Reason(kernel, AbortKind.INVALID_BOUNDS), input, raises);
    }

    /** A call of {@code reason}'s kernel, the runtime's {@code method} of {@code owner}, that ends
     *  for its kind where the runtime's {@code bound} is a short one. */
    private record ShortCall(Reason reason, long bound, Class<?> owner, String method,
                             List<Object> arguments) {}

    private static ShortCall ofText(Kernel kernel, String method, Object... arguments) {
        return new ShortCall(new Reason(kernel, AbortKind.REQUIRED_FORM_HAS_NO_PLACE),
                Strings.LONGEST_TEXT, Strings.class, method, List.of(arguments));
    }

    private static ShortCall ofACollection(Kernel kernel, Class<?> owner, String method,
                                           Object... arguments) {
        return new ShortCall(new Reason(kernel, AbortKind.REQUIRED_FORM_HAS_NO_PLACE),
                Capacity.MOST_ELEMENTS, owner, method, List.of(arguments));
    }

    private static final LocalDate LATE = LocalDate.of(999999999, 12, 31);
    private static final LocalDateTime LATEST = LocalDateTime.MAX;

    /** A whole number one past the greatest {@code Int}. */
    private static final Rational WIDE =
            RationalMath.fromDecimal(BigDecimal.valueOf(Long.MAX_VALUE).add(BigDecimal.ONE));

    private static final String KILO = "x".repeat(40_000);

    /** One string listed so many times that the text of them all is past what a length counts. */
    private static final List<String> MANY = Collections.nCopies(60_000, KILO);

    /**
     * What a {@code String} holds is measured in the units a text is kept in, not in the count or
     * the width asked for, so the text operations are each asked for more from inputs a few
     * kilobytes wide. Each text is past what a length counts, so a build that were not measured
     * first would be refused by the host with {@code OutOfMemoryError} at once, rather than built
     * and then found too long.
     *
     * <p>{@code List.sum} and {@code List.product} reach {@code Int} overflow through their
     * {@code Int} instantiation, a fact the kernel signature does not distinguish by element type.
     */
    private static final List<KernelCall> OF_A_KERNEL = List.of(
            noPlace(Kernel.INT_ADD, "the greatest and 1", () -> IntMath.addExact(Long.MAX_VALUE, 1)),
            noPlace(Kernel.INT_SUBTRACT, "the least and 1",
                    () -> IntMath.subtractExact(Long.MIN_VALUE, 1)),
            noPlace(Kernel.INT_MULTIPLY, "the greatest and 2",
                    () -> IntMath.multiplyExact(Long.MAX_VALUE, 2)),
            noPlace(Kernel.INT_TRUNCATING_DIVIDE, "the least and -1",
                    () -> IntMath.divideExact(Long.MIN_VALUE, -1)),
            byZero(Kernel.INT_FLOOR_MOD, "a zero divisor", () -> IntMath.floorMod(7, 0)),
            byZero(Kernel.RATIONAL_DIVIDE, "a zero divisor",
                    () -> RationalMath.divide(Rational.of(1), Rational.of(0))),

            noPlace(Kernel.DECIMAL_TO_INT, "ten times the greatest Int",
                    () -> DecimalMath.toInt(HALF_UP.INSTANCE,
                            BigDecimal.valueOf(Long.MAX_VALUE).multiply(BigDecimal.TEN))),
            noPlace(Kernel.DECIMAL_TO_INT, "a value at the least scale",
                    () -> DecimalMath.toInt(HALF_UP.INSTANCE,
                            new BigDecimal(BigInteger.ONE, Integer.MIN_VALUE))),
            noPlace(Kernel.RATIONAL_TO_WHOLE_NUMBER, "one past the greatest Int",
                    () -> RationalMath.toWholeNumber(WIDE)),
            noPlace(Kernel.RATIONAL_TO_INT, "one past the greatest Int",
                    () -> RationalMath.toInt(HALF_UP.INSTANCE, WIDE)),

            noPlace(Kernel.STRING_REPEAT, "a count no length counts",
                    () -> Strings.repeat("x", Integer.MAX_VALUE + 2L)),
            noPlace(Kernel.STRING_REPEAT, "two units more times than half a length",
                    () -> Strings.repeat("ab", 1_200_000_000L)),
            noPlace(Kernel.STRING_PAD_LEFT, "a width no length counts",
                    () -> Strings.padLeft("x", Integer.MAX_VALUE + 2L, "y")),
            noPlace(Kernel.STRING_PAD_LEFT, "a pad of one code point and two units",
                    () -> Strings.padLeft("x", 1_200_000_000L, "𠮷")),
            // working out the copies from this width would overflow
            noPlace(Kernel.STRING_PAD_LEFT, "a width at the top of Int",
                    () -> Strings.padLeft("x", Long.MAX_VALUE, "abc")),
            noPlace(Kernel.STRING_PAD_RIGHT, "a width no length counts",
                    () -> Strings.padRight("x", Integer.MAX_VALUE + 2L, "y")),
            noPlace(Kernel.STRING_PAD_RIGHT, "a width at the top of Int",
                    () -> Strings.padRight("x", Long.MAX_VALUE, "abc")),
            noPlace(Kernel.STRING_JOIN, "one string many times over", () -> Strings.join(MANY, ",")),
            noPlace(Kernel.STRING_CONCAT, "one string many times over", () -> Strings.concat(MANY)),
            noPlace(Kernel.STRING_REPLACE, "a short target and a long text",
                    () -> Strings.replace(KILO, "x", KILO + KILO)),
            // at the least scale toPlainString overflows; one above it and at the greatest it runs
            // out of room
            noPlace(Kernel.STRING_FROM_DECIMAL, "a value at the least scale",
                    () -> Strings.fromDecimal(new BigDecimal(BigInteger.ONE, Integer.MIN_VALUE))),
            noPlace(Kernel.STRING_FROM_DECIMAL, "a value one above the least scale",
                    () -> Strings.fromDecimal(new BigDecimal(BigInteger.ONE, Integer.MIN_VALUE + 1))),
            noPlace(Kernel.STRING_FROM_DECIMAL, "a value at the greatest scale",
                    () -> Strings.fromDecimal(new BigDecimal(BigInteger.ONE, Integer.MAX_VALUE))),
            badBounds(Kernel.STRING_SLICE, "an end past the text", () -> Strings.slice("abc", 0, 9)),
            badBounds(Kernel.STRING_SLICE, "an end before the start",
                    () -> Strings.slice("abc", 2, 0)),

            noPlace(Kernel.LIST_RANGE_INCLUSIVE, "a span longer than a list",
                    () -> Lists.rangeInclusive(0, Long.MAX_VALUE)),
            noPlace(Kernel.LIST_SUM, "Ints past the greatest",
                    () -> Lists.sumInt(List.of(Long.MAX_VALUE, 1L))),
            noPlace(Kernel.LIST_PRODUCT, "Ints past the greatest",
                    () -> Lists.productInt(List.of(Long.MAX_VALUE, 2L))),

            noPlace(Kernel.DATE_ADD_DAYS, "the last date",
                    () -> Temporals.addDays(LATE, Long.MAX_VALUE)),
            noPlace(Kernel.DATE_ADD_MONTHS, "the last date",
                    () -> Temporals.addMonths(LATE, Long.MAX_VALUE)),
            noPlace(Kernel.DATE_ADD_YEARS, "the last date",
                    () -> Temporals.addYears(LATE, Long.MAX_VALUE)),
            noPlace(Kernel.DATETIME_ADD_MINUTES, "the last moment",
                    () -> Temporals.addMinutes(LATEST, 1)),
            noPlace(Kernel.DATETIME_ADD_HOURS, "the last moment",
                    () -> Temporals.addHours(LATEST, 1)),
            noPlace(Kernel.DATETIME_ADD_DAYS, "the last moment",
                    () -> Temporals.addDateTimeDays(LATEST, 1)));

    /**
     * The calls of a reason met only by an input too large to build here: each is made on a
     * {@link ShortRuntime}, of an answer one past the two that runtime holds, and
     * {@link JvmAbortMapping} is asked there too. Every argument is within the two: it is the answer
     * that is past them.
     */
    private static final List<ShortCall> ON_A_SHORT_RUNTIME = List.of(
            ofText(Kernel.STRING_APPEND, "append", "aa", "b"),
            ofText(Kernel.STRING_REVERSE, "reverse", "\u0323\u01d6"),
            ofText(Kernel.STRING_LOWERCASE, "lowercase", "\u0130\u0130"),
            ofText(Kernel.STRING_UPPERCASE, "uppercase", "\u00df\u00df"),
            ofACollection(Kernel.MAP_INSERT, Maps.class, "insert", "c", 1L, Map.of("a", 1L, "b", 1L)),
            ofACollection(Kernel.SET_INSERT, Sets.class, "insert", "c", Set.of("a", "b")),
            ofACollection(Kernel.SET_UNION, Sets.class, "union", Set.of("a", "b"), Set.of("c")));

    /**
     * The ends that are of no kernel. {@code InvariantFailure} is what {@code __construct} answers
     * on its failure side (spec §invariant-mvp) and {@code EnsuresFailure} what the check
     * {@code EnsuresGen} emits builds, and {@code ConstraintViolation.notHeld} is the one place any
     * {@link ConstraintFailure} leaves as an abort. It is called directly, for the reason the
     * kernels' operations are: a Souther program would only be a way of reaching this one line.
     */
    private static final List<OtherEnd> OF_NO_KERNEL = List.of(
            new OtherEnd(AbortKind.DIVISION_BY_ZERO, "the exact / over two Ints",
                    () -> RationalMath.divideWholeNumbers(1, 0)),
            new OtherEnd(AbortKind.UNREACHABLE_REACHED, "an unreachable reached",
                    () -> UnreachableReached.reached("never", "m", 1, 1)),
            new OtherEnd(AbortKind.INVARIANT_NOT_HELD, "a construction",
                    () -> {
                        throw ConstraintViolation.notHeld(InvariantFailure.unnamed(
                                "demo", "Positive", "demo", "Positive", 0));
                    }),
            new OtherEnd(AbortKind.ENSURES_NOT_HELD, "an answer",
                    () -> {
                        throw ConstraintViolation.notHeld(
                                new EnsuresFailure("demo", "halve", null, null, null));
                    }));

    @Test
    void everyAbortKindHasAJvmRepresentation() {
        for (AbortKind kind : AbortKind.values()) {
            Class<? extends RuntimeException> represented = JvmAbortMapping.representationOf(kind);
            assertTrue(RuntimeException.class.isAssignableFrom(represented),
                    () -> kind + " answers " + represented);
        }
    }

    @TestFactory
    Stream<DynamicTest> everyCallEndsForTheKindItIsDeclaredWith() {
        return Stream.concat(
                OF_A_KERNEL.stream().map(call -> dynamicTest(
                        call.reason().kernel() + " on " + call.input(),
                        () -> assertAborts(call.reason().kind(), call.raises()))),
                OF_NO_KERNEL.stream().map(end -> dynamicTest(end.what(),
                        () -> assertAborts(end.kind(), end.raises()))));
    }

    @Test
    void everyCallOnAShortRuntimeEndsForTheKindItIsDeclaredWith() throws Exception {
        Map<Long, ShortRuntime> runtimes = Map.of(
                Strings.LONGEST_TEXT, new ShortRuntime(Strings.LONGEST_TEXT, Map.of()),
                Capacity.MOST_ELEMENTS, new ShortRuntime(Capacity.MOST_ELEMENTS, Map.of()));
        for (ShortCall call : ON_A_SHORT_RUNTIME) {
            ShortRuntime runtime = runtimes.get(call.bound());
            Throwable thrown = runtime.violation(call.owner(), call.method(),
                    call.arguments().toArray());
            // the kind is that loader's own, so it is told by its name
            assertEquals(Optional.of(call.reason().kind()).toString(),
                    runtime.call(JvmAbortMapping.class, "kindOf", thrown).toString(),
                    () -> call.reason().kernel().toString());
        }
    }

    /** A kernel whose contract comes to name a reason, or stops naming one, fails here until a call
     *  is declared for it or taken away. */
    @Test
    void theCallsDeclaredAreOfExactlyTheReasonsTheContractsName() {
        Set<Reason> named = new HashSet<>();
        for (Kernel kernel : Kernel.values()) {
            for (AbortKind kind : AbortKind.values()) {
                if (KERNELS.contractOf(kernel).aborts().contains(kind)) {
                    named.add(new Reason(kernel, kind));
                }
            }
        }
        Set<Reason> called = new HashSet<>();
        OF_A_KERNEL.forEach(call -> called.add(call.reason()));

        ON_A_SHORT_RUNTIME.forEach(call -> called.add(call.reason()));
        assertEquals(named, called);
    }

    @Test
    void someCallIsDeclaredForEveryKind() {
        Set<AbortKind> kinds = EnumSet.noneOf(AbortKind.class);
        OF_A_KERNEL.forEach(call -> kinds.add(call.reason().kind()));
        OF_NO_KERNEL.forEach(end -> kinds.add(end.kind()));
        assertEquals(EnumSet.allOf(AbortKind.class), kinds);
    }

    /** {@code Decimal}'s three operators, each pushed past {@code BigDecimal}'s own scales: the
     *  answer is a decimal this run has no room to write, and the contract names no reason. */
    @Test
    void decimalArithmeticPastWhatABigDecimalHoldsIsShortOfRoom() {
        BigDecimal huge = new BigDecimal(BigDecimal.ONE.unscaledValue(), Integer.MIN_VALUE + 1);
        assertShortOfRoom(Kernel.DECIMAL_ADD, Type.DECIMAL,
                () -> DecimalMath.add(huge, BigDecimal.valueOf(0.1)));
        assertShortOfRoom(Kernel.DECIMAL_SUBTRACT, Type.DECIMAL,
                () -> DecimalMath.subtract(huge, BigDecimal.valueOf(0.1)));
        assertShortOfRoom(Kernel.DECIMAL_MULTIPLY, Type.DECIMAL,
                () -> DecimalMath.multiply(huge, huge));
    }

    /** {@code Decimal.round} at a scale a {@code BigDecimal} does not take. */
    @Test
    void decimalRoundAtAScaleNoBigDecimalTakesIsShortOfRoom() {
        assertShortOfRoom(Kernel.DECIMAL_ROUND, Type.DECIMAL,
                () -> DecimalMath.round(Long.MAX_VALUE, HALF_UP.INSTANCE, BigDecimal.ONE));
    }

    /** {@code Decimal.divide} answers a zero divisor as a case; a quotient at a scale a
     *  {@code BigDecimal} does not take is short of room. */
    @Test
    void decimalDivideIsShortOfRoomOnlyWhereTheQuotientHasNoPlaceHere() {
        assertShortOfRoom(Kernel.DECIMAL_DIVIDE, Type.DECIMAL,
                () -> DecimalMath.divide(BigDecimal.ONE, BigDecimal.valueOf(3), Long.MAX_VALUE,
                        HALF_UP.INSTANCE));
    }

    /**
     * {@code Rational.toFiniteDecimal}: a finite decimal whose scale is one step past what a
     * {@code BigDecimal} counts. Reached without a huge intermediate — a {@code Decimal} of scale
     * {@code Integer.MAX_VALUE} read into {@code Rational} exactly stays compact, and multiplying by
     * a tenth pushes the scale one step past what {@link Rational#asDecimal()} can name.
     */
    @Test
    void rationalToFiniteDecimalPastAScaleIsShortOfRoom() {
        Rational compact = RationalMath.fromDecimal(new BigDecimal(BigInteger.ONE, Integer.MAX_VALUE));
        Rational beyond = compact.times(RationalMath.fromDecimal(new BigDecimal("0.1")));

        assertShortOfRoom(Kernel.RATIONAL_TO_FINITE_DECIMAL, Type.DECIMAL,
                () -> RationalMath.toFiniteDecimal(beyond));
    }

    /** {@code List.sum} and {@code List.product} in their {@code Decimal} instantiation, which the
     *  kernel answers at the number it answers: the same pairs {@code +} and {@code *} are pushed
     *  past a {@code BigDecimal}'s scales with above, and are short of room. */
    @Test
    void listSumAndProductOfDecimalsAreShortOfRoomPastABigDecimalsScales() {
        BigDecimal huge = new BigDecimal(BigDecimal.ONE.unscaledValue(), Integer.MIN_VALUE + 1);
        assertShortOfRoom(Kernel.LIST_SUM, Type.DECIMAL,
                () -> Lists.sumDecimal(List.of(huge, BigDecimal.valueOf(0.1))));
        assertShortOfRoom(Kernel.LIST_PRODUCT, Type.DECIMAL,
                () -> Lists.productDecimal(List.of(huge, huge)));
    }

    /** A value a host handed over that is no value of its type is refused for no kind: what is wrong
     *  is the host's, whether or not a run was under way. */
    @Test
    void aValueRefusedAtACrossingIsNoAbortKind() {
        for (Executable refused : List.<Executable>of(
                () -> Admissions.carrier(Long.class, null),
                () -> Admissions.carrier(Long.class, "text"),
                () -> Admissions.list(each -> each, "text"),
                () -> Admissions.toTheSecond(LocalTime.class, LocalTime.of(1, 2, 3, 4)),
                () -> Admissions.map(_ -> "one key", each -> each, Map.of("a", 1L, "b", 2L)),
                () -> Admissions.either(String.class, each -> each, each -> each, null),
                () -> Strings.admit("\ud800"))) {
            assertEquals(Optional.empty(), JvmAbortMapping.kindOf(
                    assertThrows(ConstraintViolation.class, refused)));
        }
    }

    @Test
    void whatIsNoAbortIsNoKind() {
        assertEquals(Optional.empty(), JvmAbortMapping.kindOf(new OutOfRoom("a number")));
        assertEquals(Optional.empty(), JvmAbortMapping.kindOf(new IllegalStateException("x")));
    }

    /** An abort of a runtime another loader defined is refused, and not answered as no abort. */
    @Test
    void anAbortOfAnotherLoadersRuntimeIsRefused() throws Exception {
        URL runtime = IntMath.class.getProtectionDomain().getCodeSource().getLocation();
        try (URLClassLoader apart = new URLClassLoader(new URL[] {runtime},
                ClassLoader.getPlatformClassLoader())) {
            Throwable thrown = assertThrows(InvocationTargetException.class,
                    () -> apart.loadClass(IntMath.class.getName())
                            .getMethod("addExact", long.class, long.class)
                            .invoke(null, Long.MAX_VALUE, 1L)).getCause();

            assertTrue(JvmAbortMapping.isAnAbort(thrown), () -> "was " + thrown);
            assertThrows(IllegalArgumentException.class, () -> JvmAbortMapping.kindOf(thrown));
        }
    }

    /** Calls {@code raises}, and checks it throws the class {@code kind} is represented by and that
     *  what it threw says it is that kind and no other. */
    private static void assertAborts(AbortKind kind, Executable raises) {
        RuntimeException thrown = assertThrows(JvmAbortMapping.representationOf(kind), raises,
                () -> "was expected to abort with " + kind);
        assertEquals(Optional.of(kind), JvmAbortMapping.kindOf(thrown));
    }

    /**
     * Calls {@code raises}, checks the run is short of room ({@link OutOfRoom}), and checks that
     * {@code kernel} answering {@code answer} names no reason a run may end for: the shortage is
     * the platform's, and no contract of the language is about it.
     */
    private static void assertShortOfRoom(Kernel kernel, Type answer, Executable raises) {
        assertTrue(KernelContracts.abortsAnswering(kernel, answer).isEmpty(),
                () -> kernel + " answering " + Type.show(answer) + " names "
                        + KernelContracts.abortsAnswering(kernel, answer)
                        + ", and its answer is a number of its type wherever it is handed one");
        assertThrows(OutOfRoom.class, raises,
                () -> kernel + " was expected to be short of room");
    }
}
