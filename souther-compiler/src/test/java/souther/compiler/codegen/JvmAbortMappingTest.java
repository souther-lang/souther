package souther.compiler.codegen;

import souther.compiler.DefaultStdlib;
import souther.compiler.abort.AbortKind;
import souther.compiler.core.Kernel;
import souther.compiler.core.KernelContracts;
import souther.compiler.types.Type;
import souther.runtime.Admissions;
import souther.runtime.ConstraintFailure;
import souther.runtime.ConstraintViolation;
import souther.runtime.DecimalMath;
import souther.runtime.EnsuresFailure;
import souther.runtime.HALF_UP;
import souther.runtime.IntMath;
import souther.runtime.InvariantFailure;
import souther.runtime.Lists;
import souther.runtime.OutOfRoom;
import souther.runtime.Rational;
import souther.runtime.RationalMath;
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
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * {@link JvmAbortMapping} is exhaustive, and {@code souther-runtime} actually raises the class it
 * names, saying the very {@link AbortKind} the kernel's contract does — so an operation whose
 * runtime ends for one kind and says another fails here, though the two are one class.
 */
class JvmAbortMappingTest {

    private static final KernelContracts KERNELS =
            KernelContracts.of(DefaultStdlib.get().kernelSignatures());

    /**
     * The kernels whose answer has no place only for an input of some two billion code points or
     * elements. Each ends through a guard this module cannot call, held to its reason by the
     * runtime's own tests: the text ones by what {@code Strings} measures a built text with, the
     * others by {@code Capacity}.
     */
    private static final Set<Kernel> TOO_LARGE_TO_BUILD = EnumSet.of(
            Kernel.STRING_APPEND, Kernel.STRING_REVERSE, Kernel.STRING_LOWERCASE,
            Kernel.STRING_UPPERCASE, Kernel.MAP_INSERT, Kernel.SET_INSERT, Kernel.SET_UNION);

    /** What each kernel was raised for, by the tests {@link #everyReasonAContractNamesIsRaised}
     *  makes: they share one instance and run in order. */
    private final Map<Kernel, Set<AbortKind>> raised = new EnumMap<>(Kernel.class);

    /** The kinds read back off what was thrown, by the same tests. */
    private final Set<AbortKind> read = EnumSet.noneOf(AbortKind.class);

    @Test
    void everyAbortKindHasAJvmRepresentation() {
        for (AbortKind kind : AbortKind.values()) {
            Class<? extends RuntimeException> represented = JvmAbortMapping.representationOf(kind);
            assertTrue(RuntimeException.class.isAssignableFrom(represented),
                    () -> kind + " answers " + represented);
        }
    }

    /** {@code Int}'s three checked operators, each on the pair that overflows {@code long}. */
    private void intArithmeticOverflowsAsAnswerHasNoPlace() {
        assertKernelAborts(Kernel.INT_ADD, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> IntMath.addExact(Long.MAX_VALUE, 1));
        assertKernelAborts(Kernel.INT_SUBTRACT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> IntMath.subtractExact(Long.MIN_VALUE, 1));
        assertKernelAborts(Kernel.INT_MULTIPLY, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> IntMath.multiplyExact(Long.MAX_VALUE, 2));
    }

    /** {@code truncatingDivide} answers a zero divisor as a case; its abort is the one pair whose
     *  quotient no {@code Int} holds. */
    private void truncatingDivideAbortsOnlyWhereTheQuotientHasNoPlace() {
        assertKernelAborts(Kernel.INT_TRUNCATING_DIVIDE, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> IntMath.divideExact(Long.MIN_VALUE, -1));
    }

    /** {@code floorMod} aborts on a zero divisor like {@code /} does, and never overflows. */
    private void floorModAbortsOnAZeroDivisor() {
        assertKernelAborts(Kernel.INT_FLOOR_MOD, AbortKind.DIVISION_BY_ZERO,
                () -> IntMath.floorMod(7, 0));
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

    /** {@code Decimal.round} at a scale a {@code BigDecimal} does not take is short of room, and
     *  {@code Decimal.toInt} of a value past every {@code Int} is refused as the language refuses
     *  one. */
    private void decimalRoundIsShortOfRoomAndToIntRefusesWhatNoIntHolds() {
        assertShortOfRoom(Kernel.DECIMAL_ROUND, Type.DECIMAL,
                () -> DecimalMath.round(Long.MAX_VALUE, HALF_UP.INSTANCE, BigDecimal.ONE));
        assertKernelAborts(Kernel.DECIMAL_TO_INT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> DecimalMath.toInt(HALF_UP.INSTANCE,
                        new BigDecimal(BigDecimal.valueOf(Long.MAX_VALUE).unscaledValue())
                                .multiply(BigDecimal.TEN)));
        assertKernelAborts(Kernel.DECIMAL_TO_INT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> DecimalMath.toInt(HALF_UP.INSTANCE,
                        new BigDecimal(BigInteger.ONE, Integer.MIN_VALUE)));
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

    /** {@code repeat}, {@code padLeft} and {@code padRight}: a count or a width no {@code String}
     *  could hold, the same law {@code Int} overflow answers to. */
    @Test
    void stringRepeatAndPaddingAbortWhereTheResultHasNoPlace() {
        assertKernelAborts(Kernel.STRING_REPEAT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.repeat("x", Integer.MAX_VALUE + 2L));
        assertKernelAborts(Kernel.STRING_PAD_LEFT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.padLeft("x", Integer.MAX_VALUE + 2L, "y"));
        assertKernelAborts(Kernel.STRING_PAD_RIGHT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.padRight("x", Integer.MAX_VALUE + 2L, "y"));
    }

    /**
     * What a {@code String} holds is measured in the units a text is kept in, not in the count or the
     * width asked for, and each of these asks for more from inputs a few kilobytes wide: two units
     * repeated more times than half of what a length counts, a pad of one code point and two units,
     * one string listed many times over, a short target replaced by a long text. Each is past what
     * a length counts, so a build that were not measured first would be refused by the host with
     * {@code OutOfMemoryError} at once, rather than built and then found too long.
     */
    private void aTextNoStringHoldsAbortsWhereverItIsBuilt() {
        String kilo = "x".repeat(40_000);
        List<String> many = Collections.nCopies(60_000, kilo);
        assertKernelAborts(Kernel.STRING_REPEAT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.repeat("ab", 1_200_000_000L));
        assertKernelAborts(Kernel.STRING_PAD_LEFT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.padLeft("x", 1_200_000_000L, "𠮷"));
        // a width at the top of Int, where working out the copies from it would overflow
        assertKernelAborts(Kernel.STRING_PAD_LEFT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.padLeft("x", Long.MAX_VALUE, "abc"));
        assertKernelAborts(Kernel.STRING_PAD_RIGHT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.padRight("x", Long.MAX_VALUE, "abc"));
        assertKernelAborts(Kernel.STRING_JOIN, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.join(many, ","));
        assertKernelAborts(Kernel.STRING_CONCAT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.concat(many));
        assertKernelAborts(Kernel.STRING_REPLACE, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Strings.replace(kilo, "x", kilo + kilo));
    }

    /** {@code String.slice}'s bounds may name nothing to slice at all — a different reason than an
     *  answer with no place. */
    private void stringSliceAbortsOnInvalidBounds() {
        assertKernelAborts(Kernel.STRING_SLICE, AbortKind.INVALID_BOUNDS,
                () -> Strings.slice("abc", 0, 9));
        assertKernelAborts(Kernel.STRING_SLICE, AbortKind.INVALID_BOUNDS,
                () -> Strings.slice("abc", 2, 0));
    }

    /** {@code List.rangeInclusive}'s span longer than a {@code List} can hold — the same law an
     *  {@code Int} overflow answers to (spec §stdlib-list). */
    private void listRangeInclusiveAbortsWhereTheSpanHasNoPlace() {
        assertKernelAborts(Kernel.LIST_RANGE_INCLUSIVE, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Lists.rangeInclusive(0, Long.MAX_VALUE));
    }

    /** {@code List.sum} and {@code List.product} reach {@code Int} overflow through their {@code
     *  Int} instantiation — a fact the kernel signature does not distinguish by element type. */
    private void listSumAndProductOverflowThroughTheirIntInstantiation() {
        assertKernelAborts(Kernel.LIST_SUM, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Lists.sumInt(List.of(Long.MAX_VALUE, 1L)));
        assertKernelAborts(Kernel.LIST_PRODUCT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Lists.productInt(List.of(Long.MAX_VALUE, 2L)));
    }

    /** And through their {@code Decimal} instantiation, which the kernel answers at the number it
     *  answers: the same pairs {@code +} and {@code *} are pushed past a {@code BigDecimal}'s
     *  scales with above, and are short of room. */
    @Test
    void listSumAndProductOfDecimalsAreShortOfRoomPastABigDecimalsScales() {
        BigDecimal huge = new BigDecimal(BigDecimal.ONE.unscaledValue(), Integer.MIN_VALUE + 1);
        assertShortOfRoom(Kernel.LIST_SUM, Type.DECIMAL,
                () -> Lists.sumDecimal(List.of(huge, BigDecimal.valueOf(0.1))));
        assertShortOfRoom(Kernel.LIST_PRODUCT, Type.DECIMAL,
                () -> Lists.productDecimal(List.of(huge, huge)));
    }

    /** {@code fromDecimal}: a value a few bytes wide whose plain notation no {@code String} holds —
     *  at the floor of the scale range, where {@code toPlainString} overflows, and one step above
     *  it and at the ceiling, where it runs out of room. */
    private void fromDecimalAbortsWhereTheTextHasNoPlace() {
        for (int scale : new int[] {Integer.MIN_VALUE, Integer.MIN_VALUE + 1, Integer.MAX_VALUE}) {
            BigDecimal d = new BigDecimal(BigInteger.ONE, scale);
            assertKernelAborts(Kernel.STRING_FROM_DECIMAL, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                    () -> Strings.fromDecimal(d));
        }
    }

    /** Every calendar shift, run off the end of what its temporal holds. */
    private void everyCalendarShiftAbortsWhereTheResultHasNoPlace() {
        LocalDate late = LocalDate.of(999999999, 12, 31);
        assertKernelAborts(Kernel.DATE_ADD_DAYS, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Temporals.addDays(late, Long.MAX_VALUE));
        assertKernelAborts(Kernel.DATE_ADD_MONTHS, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Temporals.addMonths(late, Long.MAX_VALUE));
        assertKernelAborts(Kernel.DATE_ADD_YEARS, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Temporals.addYears(late, Long.MAX_VALUE));
        LocalDateTime latest = LocalDateTime.MAX;
        assertKernelAborts(Kernel.DATETIME_ADD_MINUTES, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Temporals.addMinutes(latest, 1));
        assertKernelAborts(Kernel.DATETIME_ADD_HOURS, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Temporals.addHours(latest, 1));
        assertKernelAborts(Kernel.DATETIME_ADD_DAYS, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> Temporals.addDateTimeDays(latest, 1));
    }

    /** {@code Rational}'s two narrowings to an {@code Int}, of a whole number past every one. */
    private void rationalNarrowingToAnIntRefusesWhatNoIntHolds() {
        Rational wide = RationalMath.fromDecimal(BigDecimal.valueOf(Long.MAX_VALUE).add(BigDecimal.ONE));
        assertKernelAborts(Kernel.RATIONAL_TO_WHOLE_NUMBER, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> RationalMath.toWholeNumber(wide));
        assertKernelAborts(Kernel.RATIONAL_TO_INT, AbortKind.REQUIRED_FORM_HAS_NO_PLACE,
                () -> RationalMath.toInt(HALF_UP.INSTANCE, wide));
    }

    private void unreachableAbortsAsTheClassJvmAbortMappingNames() {
        assertAborts(AbortKind.UNREACHABLE_REACHED,
                () -> UnreachableReached.reached("never", "m", 1, 1));
    }

    /**
     * {@code InvariantFailure} is what {@code __construct} answers on its failure side (spec
     * §invariant-mvp), and {@code ConstraintViolation.notHeld} is the one place any
     * {@link ConstraintFailure} leaves as an abort ({@code BodyGen}'s
     * {@code ConstraintViolation.orThrow} calls it for a construction; this calls it directly for
     * the same reason the kernel assertions above call {@code souther-runtime} directly, rather than
     * compiling and running a Souther program to reach the one line that does).
     */
    private void invariantNotHeldAbortsAsTheClassJvmAbortMappingNames() {
        InvariantFailure failure = InvariantFailure.unnamed("demo", "Positive", "demo", "Positive",
                0);

        assertAborts(AbortKind.INVARIANT_NOT_HELD,
                () -> { throw ConstraintViolation.notHeld(failure); });
    }

    /**
     * {@code EnsuresFailure} is what the check {@code EnsuresGen} emits at
     * {@link souther.compiler.core.EnsuresEnforcement.AtTheCallee} and
     * {@link souther.compiler.core.EnsuresEnforcement.AtEachCrossing} builds and throws through the
     * same {@code ConstraintViolation.notHeld}.
     */
    private void ensuresNotHeldAbortsAsTheClassJvmAbortMappingNames() {
        EnsuresFailure failure = new EnsuresFailure("demo", "halve", null, null, null);

        assertAborts(AbortKind.ENSURES_NOT_HELD,
                () -> { throw ConstraintViolation.notHeld(failure); });
    }

    /**
     * Calls {@code raises}, checks it aborts for {@code kind} as {@link JvmAbortMapping} reads what
     * it threw, and checks {@code kernel}'s own {@link KernelContracts} answer actually names
     * {@code kind} — so a kernel whose contract forgot the reason this call demonstrates fails here
     * rather than only in the runtime.
     */
    private void assertKernelAborts(Kernel kernel, AbortKind kind, Executable raises) {
        assertTrue(KERNELS.contractOf(kernel).aborts().contains(kind),
                () -> kernel + "'s contract does not name " + kind
                        + ", which souther-runtime demonstrably raises");
        assertAborts(kind, raises);
        raised.computeIfAbsent(kernel, _ -> EnumSet.noneOf(AbortKind.class)).add(kind);
    }

    /** Calls {@code raises}, and checks it throws the class {@code kind} is represented by and that
     *  what it threw says it is that kind and no other. */
    private void assertAborts(AbortKind kind, Executable raises) {
        RuntimeException thrown = assertThrows(JvmAbortMapping.representationOf(kind), raises,
                () -> "was expected to abort with " + kind);
        assertEquals(Optional.of(kind), JvmAbortMapping.kindOf(thrown));
        read.add(kind);
    }

    /**
     * Every kind is read back off something thrown for it, and every kernel is raised for every kind
     * its contract names, but for the ones whose input is too large to build. So a kernel or a kind
     * added without a call here fails: the last of these compares what the ones before it raised.
     */
    @TestFactory
    List<DynamicTest> everyReasonAContractNamesIsRaised() {
        return List.of(
                dynamicTest("intArithmeticOverflowsAsAnswerHasNoPlace",
                        this::intArithmeticOverflowsAsAnswerHasNoPlace),
                dynamicTest("truncatingDivideAbortsOnlyWhereTheQuotientHasNoPlace",
                        this::truncatingDivideAbortsOnlyWhereTheQuotientHasNoPlace),
                dynamicTest("floorModAbortsOnAZeroDivisor",
                        this::floorModAbortsOnAZeroDivisor),
                dynamicTest("decimalRoundIsShortOfRoomAndToIntRefusesWhatNoIntHolds",
                        this::decimalRoundIsShortOfRoomAndToIntRefusesWhatNoIntHolds),
                dynamicTest("aTextNoStringHoldsAbortsWhereverItIsBuilt",
                        this::aTextNoStringHoldsAbortsWhereverItIsBuilt),
                dynamicTest("stringSliceAbortsOnInvalidBounds",
                        this::stringSliceAbortsOnInvalidBounds),
                dynamicTest("listRangeInclusiveAbortsWhereTheSpanHasNoPlace",
                        this::listRangeInclusiveAbortsWhereTheSpanHasNoPlace),
                dynamicTest("listSumAndProductOverflowThroughTheirIntInstantiation",
                        this::listSumAndProductOverflowThroughTheirIntInstantiation),
                dynamicTest("fromDecimalAbortsWhereTheTextHasNoPlace",
                        this::fromDecimalAbortsWhereTheTextHasNoPlace),
                dynamicTest("everyCalendarShiftAbortsWhereTheResultHasNoPlace",
                        this::everyCalendarShiftAbortsWhereTheResultHasNoPlace),
                dynamicTest("rationalNarrowingToAnIntRefusesWhatNoIntHolds",
                        this::rationalNarrowingToAnIntRefusesWhatNoIntHolds),
                dynamicTest("anExactDivisionAbortsOnAZeroDivisor",
                        this::anExactDivisionAbortsOnAZeroDivisor),
                dynamicTest("unreachableAbortsAsTheClassJvmAbortMappingNames",
                        this::unreachableAbortsAsTheClassJvmAbortMappingNames),
                dynamicTest("invariantNotHeldAbortsAsTheClassJvmAbortMappingNames",
                        this::invariantNotHeldAbortsAsTheClassJvmAbortMappingNames),
                dynamicTest("ensuresNotHeldAbortsAsTheClassJvmAbortMappingNames",
                        this::ensuresNotHeldAbortsAsTheClassJvmAbortMappingNames),
                dynamicTest("nothingAContractNamesIsLeftOut",
                        this::nothingAContractNamesIsLeftOut));
    }

    private void nothingAContractNamesIsLeftOut() {
        Map<Kernel, Set<AbortKind>> named = new EnumMap<>(Kernel.class);
        for (Kernel kernel : Kernel.values()) {
            Set<AbortKind> kinds = EnumSet.noneOf(AbortKind.class);
            for (AbortKind kind : AbortKind.values()) {
                if (KERNELS.contractOf(kernel).aborts().contains(kind)) {
                    kinds.add(kind);
                }
            }
            if (!kinds.isEmpty() && !TOO_LARGE_TO_BUILD.contains(kernel)) {
                named.put(kernel, kinds);
            }
        }
        assertEquals(named, raised);
        assertEquals(EnumSet.allOf(AbortKind.class), read);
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

    /** The two forms the exact {@code /} takes: over {@code Rational}, which is a kernel, and over
     *  two {@code Int}s, which is none. */
    private void anExactDivisionAbortsOnAZeroDivisor() {
        assertAborts(AbortKind.DIVISION_BY_ZERO, () -> RationalMath.divideWholeNumbers(1, 0));
        assertKernelAborts(Kernel.RATIONAL_DIVIDE, AbortKind.DIVISION_BY_ZERO,
                () -> RationalMath.divide(Rational.of(1), Rational.of(0)));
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
