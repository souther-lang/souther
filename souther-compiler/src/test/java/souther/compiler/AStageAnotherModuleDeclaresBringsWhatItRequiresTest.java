package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Located;
import souther.compiler.diag.msg.ModuleMessage;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A composition requires what its stages require (spec §composition-with-requirements), and a stage
 * another module declares is no exception: what it requires is what its module worked out, whether
 * that module is compiled here or read off the path. The composition takes those dependencies
 * injected and hands them to the stage when it builds it, so both the composition's constructor and
 * the stage's constructor are read here, by running them.
 *
 * <p>Whether a class holds a behavior in a field or builds it is decided by whether Java supplies
 * it, and by nothing else. The rows at the end are the ones where being some other behavior's
 * dependency made a behavior with an implementation look like one Java supplies.
 */
class AStageAnotherModuleDeclaresBringsWhatItRequiresTest {

    /** A composition over an injected stage, and a behavior with a body that depends on it. */
    private static final String LIB = """
            module lib.q exposing ( rate, double, priced : Int, charged )
            behavior rate : (n: Int) -> Int
            behavior double : (n: Int) -> Int
            let double (n) = n + n
            behavior priced = rate >-> double
            behavior charged : (n: Int) -> Int depends on rate
            let charged (n, rate) = rate(n)
            """;

    /** Names neither `rate` nor anything that requires it by name. */
    private static final String APP = """
            module app.v
            import lib.q ( priced, double, charged )
            behavior again = priced >-> double
            behavior billed = charged >-> double
            """;

    private static final String RATE = """
            package lib.q;
            public final class RateImpl extends $Behavior.Rate {
                public Long apply(Long n) { return n * 10; }
            }
            """;

    /** Both modules compiled together, with a Java `rate`, once for every case that runs them: the
     *  classes are read and nothing a case does changes them. */
    private static final Map<String, ClassFileImage> TOGETHER = together();

    private static Map<String, ClassFileImage> together() {
        try {
            return Map.copyOf(withRate(Compiler.compileModules(List.of(LIB, APP))));
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Test
    void aCompositionOfAnotherModuleIsBuiltWithWhatItsStagesRequire() throws Exception {
        Object again = bound(TOGETHER, "app.v.again", "lib.q.rate");

        assertEquals(120L, Codecs.apply(again, 3L), "rate(3) is 30, doubled by priced and again");
    }

    @Test
    void aBehaviorOfAnotherModuleThatDependsOnSomethingIsBuiltWithIt() throws Exception {
        Object billed = bound(TOGETHER, "app.v.billed", "lib.q.rate");

        assertEquals(60L, Codecs.apply(billed, 3L));
    }

    /** The same two, with the declaring module read off the path. What its compositions require
     *  comes from what it published, since the stages behind them are not carried. */
    @Test
    void aModuleReadOffThePathAnswersTheSame() throws Exception {
        Map<String, ClassFileImage> lib = Compiler.compile(LIB);
        Map<String, ClassFileImage> classes = new HashMap<>(lib);
        classes.putAll(Compiler.compileModules(List.of(APP), ModulePath.of(lib)));
        Map<String, ClassFileImage> run = withRate(classes);

        assertEquals(120L, Codecs.apply(bound(run, "app.v.again", "lib.q.rate"), 3L));
        assertEquals(60L, Codecs.apply(bound(run, "app.v.billed", "lib.q.rate"), 3L));
    }

    /** Two dependencies from two modules, three modules deep, with the first two read off the path.
     *  The top composition takes them in the order the stages reach them. */
    @Test
    void whatIsRequiredCarriesThroughEveryModuleInOrder() throws Exception {
        Map<String, ClassFileImage> lower = Compiler.compileModules(List.of("""
                module lib.r exposing ( rate, double, step : Int )
                behavior rate : (n: Int) -> Int
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = rate >-> double
                """, """
                module lib.p exposing ( tax, priced : Int )
                import lib.r ( step )
                behavior tax : (n: Int) -> Int
                behavior priced = step >-> tax
                """));
        Map<String, ClassFileImage> classes = new HashMap<>(lower);
        classes.putAll(Compiler.compileModules(List.of("""
                module app.w
                import lib.p ( priced )
                behavior inc : (n: Int) -> Int
                let inc (n) = n + 1
                behavior again = priced >-> inc
                """), ModulePath.of(lower)));
        classes.put("lib.r.RateImpl", Subclasses.compile(classes, "lib.r.RateImpl", """
                package lib.r;
                public final class RateImpl extends $Behavior.Rate {
                    public Long apply(Long n) { return n * 10; }
                }
                """));
        classes.put("lib.p.TaxImpl", Subclasses.compile(classes, "lib.p.TaxImpl", """
                package lib.p;
                public final class TaxImpl extends $Behavior.Tax {
                    public Long apply(Long n) { return n + 1; }
                }
                """));

        Object again = bound(classes, "app.w.again", "lib.r.rate", "lib.p.tax");

        assertEquals(62L, Codecs.apply(again, 3L), "rate, then double, then tax, then inc");
    }

    /** A version of `lib.c` whose `step` takes and answers what the earlier one did, and which no
     *  longer declares the `rate` the earlier one's `step` required. */
    private static final String C_WITHOUT_RATE = """
            module lib.c exposing ( double, step : Int )
            behavior double : (n: Int) -> Int
            let double (n) = n + n
            behavior step = double >-> double
            """;

    private static final String BUILDS_ON_B = """
            module app.s
            import lib.b ( priced, inc )
            behavior again = priced >-> inc
            """;

    /** `lib.b`, built against the `lib.c` that declared `rate`: its `priced` requires it, and its
     *  `inc` requires nothing. */
    private static final Map<String, ClassFileImage> B_BUILT_WITH_RATE =
            Compiler.compileModules(List.of("""
                    module lib.b exposing ( inc, priced : Int )
                    import lib.c ( step )
                    behavior inc : (n: Int) -> Int
                    let inc (n) = n + 1
                    behavior priced = step >-> inc
                    """), ModulePath.of(Compiler.compile("""
                    module lib.c exposing ( rate, double, step : Int )
                    behavior rate : (n: Int) -> Int
                    behavior charged : (n: Int) -> Int depends on rate
                    let charged (n, rate) = rate(n)
                    behavior double : (n: Int) -> Int
                    let double (n) = n + n
                    behavior step = charged >-> double
                    """)));

    /**
     * A module on the path built against another version of one it depends on, where the version
     * this compilation reads no longer declares a behavior it was built requiring. Its import still
     * resolves — `step` is there, taking and answering the same — and what it requires is not in
     * its text, so nothing but the requirement names what went missing. A compile building on it is
     * refused with that, and not answered with no classes.
     */
    @Test
    void aRequirementBuiltAgainstAnotherVersionOfItsModuleIsSaid() {
        Map<String, ClassFileImage> path = new HashMap<>(B_BUILT_WITH_RATE);
        path.putAll(Compiler.compile(C_WITHOUT_RATE));

        assertRefusedForRate(assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(BUILDS_ON_B), ModulePath.of(path))));
    }

    /** The same, with the version that no longer declares it compiled here rather than read off the
     *  path. A module on the path does not reach one compiled here at all, so that is what is said,
     *  and not a rebuild against it that would leave the module still not reaching it. */
    @Test
    void aRequirementOfAModuleCompiledHereIsSaidAsReachingIt() {
        CompileException refused = assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(C_WITHOUT_RATE, BUILDS_ON_B),
                        ModulePath.of(B_BUILT_WITH_RATE)));

        assertEquals(List.of(new ModuleMessage.AModuleOnThePathNeedsOneCompiledHere("lib.b",
                        "lib.c")),
                refused.diagnostics().stream().map(d -> d.said()).toList(), refused.getMessage());
    }

    /** A compile that uses only what of `lib.b` requires nothing. What the module was built against
     *  is a fact about the module, and is held for all of it: the module is refused whichever of its
     *  behaviors anything goes on to use. */
    @Test
    void aModuleBuiltAgainstAnotherVersionIsRefusedWhateverOfItIsUsed() {
        Map<String, ClassFileImage> path = new HashMap<>(B_BUILT_WITH_RATE);
        path.putAll(Compiler.compile(C_WITHOUT_RATE));

        assertRefusedForRate(assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(USES_ONLY_INC), ModulePath.of(path))));
    }

    /**
     * `lib.b` built against {@code before}, read off the path beside {@code after}, and a compile of
     * {@code app} against the two.
     */
    private static Map<String, ClassFileImage> builtAgainst(String before, String b, String after) {
        Map<String, ClassFileImage> path = new HashMap<>(Compiler.compileModules(List.of(b),
                ModulePath.of(Compiler.compile(before))));
        path.putAll(Compiler.compile(after));
        return path;
    }

    private static final String B_ON_STEP = """
            module lib.b exposing ( inc, priced : Int )
            import lib.c ( step )
            behavior inc : (n: Int) -> Int
            let inc (n) = n + 1
            behavior priced = step >-> inc
            """;

    /** Calls `inc`, which requires nothing, by name — and so asks nothing of what `lib.b` requires
     *  or builds. That the module is held all the same is what holding it for all of it means. */
    private static final String USES_ONLY_INC = """
            module app.u
            import lib.b ( inc )
            behavior twice : (n: Int) -> Int
            let twice (n) = inc(inc(n))
            """;

    /** What {@code app} is refused with, against {@code path}. */
    private static ModuleMessage refusal(Map<String, ClassFileImage> path, String app) {
        CompileException refused = assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(app), ModulePath.of(path)));
        assertEquals("E1510", refused.diagnostic().code(), refused.getMessage());
        return assertInstanceOf(ModuleMessage.class, refused.diagnostic().said());
    }

    /**
     * The stage `lib.b` builds still exists, takes and answers the same, and the behavior it was
     * built requiring is still declared — and the stage now requires something else. `lib.b` links
     * against a constructor the stage no longer has.
     */
    @Test
    void aStageRequiringSomethingElseNowIsSaid() {
        Map<String, ClassFileImage> path = builtAgainst("""
                module lib.c exposing ( rate, double, step : Int )
                behavior rate : (n: Int) -> Int
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = rate >-> double
                """, B_ON_STEP, """
                module lib.c exposing ( rate, bonus, double, step : Int )
                behavior rate : (n: Int) -> Int
                behavior bonus : (n: Int) -> Int
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = bonus >-> double
                """);

        ModuleMessage.ItWasBuiltAgainstAnotherLinkage said = assertInstanceOf(
                ModuleMessage.ItWasBuiltAgainstAnotherLinkage.class, refusal(path, USES_ONLY_INC));
        assertEquals("lib.b", said.module());
        assertEquals("step", said.name());
        assertEquals("lib.c", said.declaredIn());
        assertEquals("built with", said.fact());
    }

    /** The same two dependencies, taken in the other order. */
    @Test
    void aStageTakingItsDependenciesInAnotherOrderIsSaid() {
        Map<String, ClassFileImage> path = builtAgainst("""
                module lib.c exposing ( rate, tax, step : Int )
                behavior rate : (n: Int) -> Int
                behavior tax : (n: Int) -> Int
                behavior step = rate >-> tax
                """, B_ON_STEP, """
                module lib.c exposing ( rate, tax, step : Int )
                behavior rate : (n: Int) -> Int
                behavior tax : (n: Int) -> Int
                behavior step = tax >-> rate
                """);

        ModuleMessage.ItWasBuiltAgainstAnotherLinkage said = assertInstanceOf(
                ModuleMessage.ItWasBuiltAgainstAnotherLinkage.class, refusal(path, USES_ONLY_INC));
        assertEquals("step", said.name());
        assertEquals("built with", said.fact());
    }

    /** The same dependency, by the same name, taking two inputs where it took one. It is held as
     *  its own class rather than the unary Behavior, so the constructor taking it is another one —
     *  the one `step` declares — and `lib.b`'s own `priced`, handed the same dependency, holds it
     *  as it no longer is. Both are said about `lib.b`, whose classes read both. */
    @Test
    void aDependencyTakingOtherInputsChangesTheConstructorAndIsSaid() {
        Map<String, ClassFileImage> path = builtAgainst("""
                module lib.c exposing ( rate, double, step : Int )
                behavior rate : (n: Int) -> Int
                behavior charged : (n: Int) -> Int depends on rate
                let charged (n, rate) = rate(n)
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = charged >-> double
                """, B_ON_STEP, """
                module lib.c exposing ( rate, double, step : Int )
                behavior rate : (n: Int, m: Int) -> Int
                behavior charged : (n: Int) -> Int depends on rate
                let charged (n, rate) = rate(n, n)
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = charged >-> double
                """);

        List<Object> said = saidCompiling(List.of("E1510", "E1510"), USES_ONLY_INC, path);

        assertTrue(said.stream().anyMatch(each ->
                        each instanceof ModuleMessage.ItWasBuiltAgainstAnotherLinkage b
                                && b.module().equals("lib.b") && b.name().equals("step")),
                "lib.b builds step through a constructor it no longer has: " + said);
        assertTrue(said.stream().anyMatch(each ->
                        each instanceof ModuleMessage.ItWasBuiltAgainstAnotherLinkage b
                                && b.module().equals("lib.b") && b.name().equals("rate")),
                "lib.b's own priced holds rate as it no longer is: " + said);
    }

    /** A stage `lib.b` builds is one Java supplies now, so there is no implementation of it to build. */
    @Test
    void aStageJavaSuppliesNowIsSaid() {
        Map<String, ClassFileImage> path = builtAgainst("""
                module lib.c exposing ( double, step : Int )
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = double >-> double
                """, B_ON_STEP, """
                module lib.c exposing ( step )
                behavior step : (n: Int) -> Int
                """);

        ModuleMessage.ItWasBuiltAgainstAnotherLinkage said = assertInstanceOf(
                ModuleMessage.ItWasBuiltAgainstAnotherLinkage.class, refusal(path, USES_ONLY_INC));
        assertEquals("step", said.name());
        assertEquals("realized as", said.fact());
        assertEquals("implemented", said.built());
        assertEquals("supplied by Java", said.now());
    }

    /** A behavior of another module `lib.b` calls by name, built where it is called with nothing to
     *  hand it, which requires something now. */
    @Test
    void aBehaviorCalledByNameThatRequiresSomethingNowIsSaid() {
        Map<String, ClassFileImage> path = builtAgainst("""
                module lib.c exposing ( twice )
                behavior twice : (n: Int) -> Int
                let twice (n) = n + n
                """, """
                module lib.b exposing ( inc, use )
                import lib.c ( twice )
                behavior inc : (n: Int) -> Int
                let inc (n) = n + 1
                behavior use : (n: Int) -> Int
                let use (n) = twice(n)
                """, """
                module lib.c exposing ( rate, twice )
                behavior rate : (n: Int) -> Int
                behavior twice : (n: Int) -> Int depends on rate
                let twice (n, rate) = rate(n)
                """);

        ModuleMessage.ItWasBuiltAgainstAnotherLinkage said = assertInstanceOf(
                ModuleMessage.ItWasBuiltAgainstAnotherLinkage.class, refusal(path, USES_ONLY_INC));
        assertEquals("twice", said.name());
        assertEquals("built with", said.fact());
        assertTrue(said.built().startsWith("() through ") && said.built().endsWith("()V"),
                said.built());
        assertTrue(said.now().startsWith("(lib.c.rate) through ")
                && said.now().endsWith("(Lsouther/runtime/Behavior;)V"), said.now());
    }

    /** `lib.b` without the module whose behavior it builds. Nothing `lib.b` publishes names `lib.c` —
     *  the body that calls `twice` is not published, and the import goes with it — so only what its
     *  classes build says `lib.c` is needed, and that it is not there is said. */
    @Test
    void aModuleOnlyItsClassesBuildFromIsNeededAllTheSame() {
        Map<String, ClassFileImage> path = Compiler.compileModules(List.of("""
                module lib.b exposing ( inc, use )
                import lib.c ( twice )
                behavior inc : (n: Int) -> Int
                let inc (n) = n + 1
                behavior use : (n: Int) -> Int
                let use (n) = twice(n)
                """), ModulePath.of(Compiler.compile("""
                module lib.c exposing ( twice )
                behavior twice : (n: Int) -> Int
                let twice (n) = n + n
                """)));

        CompileException refused = assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(USES_ONLY_INC), ModulePath.of(path)));

        ModuleMessage.AModuleItNeedsIsNotOnThePath said = assertInstanceOf(
                ModuleMessage.AModuleItNeedsIsNotOnThePath.class, refused.diagnostic().said());
        assertEquals("lib.c", said.needed());
        assertEquals("lib.b", said.module());
    }

    /** A version of `lib.c` that builds everything `lib.b` builds the way it did, with something
     *  added beside it. Nothing `lib.b` links against moved, and it is taken. */
    @Test
    void aVersionBuildingWhatItBuildsTheSameWayIsTaken() {
        Map<String, ClassFileImage> path = builtAgainst("""
                module lib.c exposing ( rate, double, step : Int )
                behavior rate : (n: Int) -> Int
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = rate >-> double
                """, B_ON_STEP, """
                module lib.c exposing ( rate, bonus, double, step : Int )
                behavior rate : (n: Int) -> Int
                behavior bonus : (n: Int) -> Int
                behavior double : (n: Int) -> Int
                let double (n) = n + n + 0
                behavior step = rate >-> double
                """);

        assertDoesNotThrow(() -> Compiler.compileModules(List.of(USES_ONLY_INC),
                ModulePath.of(path)));
    }

    /** Every report a compile of {@code app} against {@code path} says, as what each says. */
    private static List<Object> saidCompiling(List<String> codes, String app,
            Map<String, ClassFileImage> path) {
        Compilation compilation = ACompiledModel.refusedWith(codes,
                Compilation.ofSources(List.of(app), ModulePath.of(path)));
        List<Object> said = new ArrayList<>();
        for (Located found : compilation.errors()) {
            said.add(found.diagnostic().said());
        }
        for (Located found : compilation.warnings()) {
            said.add(found.diagnostic().said());
        }
        return said;
    }

    private static final String D_TAKING_ONE = """
            module lib.d exposing ( rate )
            behavior rate : (n: Int) -> Int
            """;

    private static final String D_TAKING_TWO = """
            module lib.d exposing ( rate )
            behavior rate : (n: Int, m: Int) -> Int
            """;

    private static final String C_ON_ONE = """
            module lib.c exposing ( double, step : Int )
            import lib.d ( rate )
            behavior charged : (n: Int) -> Int depends on rate
            let charged (n, rate) = rate(n)
            behavior double : (n: Int) -> Int
            let double (n) = n + n
            behavior step = charged >-> double
            """;

    private static final String C_ON_TWO = """
            module lib.c exposing ( double, step : Int )
            import lib.d ( rate )
            behavior charged : (n: Int) -> Int depends on rate
            let charged (n, rate) = rate(n, n)
            behavior double : (n: Int) -> Int
            let double (n) = n + n
            behavior step = charged >-> double
            """;

    /**
     * `lib.b` built against a `lib.c` and a `lib.d` that agree with each other, and read beside an
     * older `lib.c` that was built against an older `lib.d`. `lib.b` builds `step` handing it
     * `lib.d.rate` as the class of its own, which is what `step` takes against this `lib.d`; the
     * `lib.c` on the path declares it taking the unary Behavior, which is what it took against the
     * `lib.d` it was built with. What `lib.b` links against is held to what that `lib.c` offers,
     * as its classes record it, and what that `lib.c` was built against is held to this `lib.d` —
     * both are said, each about the module whose classes read the declaration.
     */
    @Test
    void aModuleOnThePathIsHeldToWhatItsClassesDeclareAndNotToWhatItWouldDeclareNow() {
        Map<String, ClassFileImage> newer = Compiler.compileModules(List.of(D_TAKING_TWO, C_ON_TWO));
        Map<String, ClassFileImage> path = new HashMap<>(Compiler.compileModules(
                List.of(B_ON_STEP), ModulePath.of(newer)));
        path.putAll(Compiler.compileModules(List.of(D_TAKING_ONE, C_ON_ONE)));
        path.putAll(Compiler.compile(D_TAKING_TWO));

        List<Object> said = saidCompiling(List.of("E1510", "E1510"), USES_ONLY_INC, path);

        assertTrue(said.stream().anyMatch(each ->
                        each instanceof ModuleMessage.ItWasBuiltAgainstAnotherLinkage c
                                && c.module().equals("lib.c") && c.name().equals("rate")),
                "the lib.c on the path was built against another lib.d's rate: " + said);
        assertTrue(said.stream().anyMatch(each ->
                        each instanceof ModuleMessage.ItWasBuiltAgainstAnotherLinkage b
                                && b.module().equals("lib.b") && b.name().equals("step")),
                "lib.b links against a constructor the lib.c on the path does not declare: "
                        + said);
    }

    /**
     * Old `lib.b` and `lib.c` beside a `lib.d` that no longer declares the `rate` both were built
     * requiring. Holding `lib.b` asks how `lib.c` builds `step`, and that is read off `lib.c`'s
     * classes rather than worked out through what `lib.c` requires — so the missing `rate` is said
     * about `lib.c`, and nothing on the way stops the compiler.
     */
    @Test
    void aDependencyGoneFromUnderAModuleOnThePathIsSaidAndStopsNothing() {
        Map<String, ClassFileImage> older = Compiler.compileModules(List.of(D_TAKING_ONE, """
                module lib.c exposing ( double, step : Int )
                import lib.d ( rate )
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior step = rate >-> double
                """));
        Map<String, ClassFileImage> path = new HashMap<>(older);
        path.putAll(Compiler.compileModules(List.of(B_ON_STEP), ModulePath.of(older)));
        path.putAll(Compiler.compile("""
                module lib.d exposing ( bonus )
                behavior bonus : (n: Int) -> Int
                """));

        List<Object> said = saidCompiling(List.of("E1506", "E1506"), USES_ONLY_INC, path);

        assertTrue(said.stream().anyMatch(each ->
                        each instanceof ModuleMessage.ItWasBuiltRequiringWhatTheModuleDoesNotDeclare c
                                && c.module().equals("lib.c") && c.name().equals("rate")),
                "lib.c requires a rate this lib.d does not declare: " + said);
    }

    private static void assertRefusedForRate(CompileException refused) {
        ModuleMessage.ItWasBuiltRequiringWhatTheModuleDoesNotDeclare said = assertInstanceOf(
                ModuleMessage.ItWasBuiltRequiringWhatTheModuleDoesNotDeclare.class,
                refused.diagnostic().said());
        assertEquals("E1506", refused.diagnostic().code());
        assertEquals("lib.b", said.module());
        assertEquals("rate", said.name());
        assertEquals("lib.c", said.declaredIn());
    }

    /** A dependency the module never names that takes two inputs: held as its own class and not
     *  as the unary Behavior, which is decided by its signature, so the signature has to reach
     *  here without an import bringing it. */
    @Test
    void aDependencyNobodyHereNamesIsHeldAsWhatItsSignatureSays() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compileModules(List.of("""
                module lib.m exposing ( double, priced : Int )
                behavior pair : (n: Int, m: Int) -> Int
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior priced = pair >-> double
                """, """
                module app.m
                import lib.m ( priced, double )
                behavior again = priced >-> double
                """)));
        classes.put("lib.m.PairImpl", Subclasses.compile(classes, "lib.m.PairImpl", """
                package lib.m;
                public final class PairImpl extends $Behavior.Pair {
                    public Long apply(Long n, Long m) { return n * 10 + m; }
                }
                """));

        Object again = bound(classes, "app.m.again", "lib.m.pair");

        assertEquals(136L, applied(again, 3L, 4L), "pair(3, 4) is 34, doubled twice");
    }

    /** A behavior one behavior depends on and a composition builds as a stage. The composition was
     *  handed what the stage requires, not the stage, so it builds it. */
    @Test
    void aStageAnotherBehaviorDependsOnIsStillBuilt() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compileModules(List.of("""
                module one.m
                behavior rate : (n: Int) -> Int
                behavior x : (n: Int) -> Int depends on rate
                let x (n, rate) = rate(n)
                behavior a : (n: Int) -> Int depends on x
                let a (n, x) = x(n)
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior c = x >-> double
                """)));
        classes.put("one.m.RateImpl", Subclasses.compile(classes, "one.m.RateImpl", """
                package one.m;
                public final class RateImpl extends $Behavior.Rate {
                    public Long apply(Long n) { return n * 10; }
                }
                """));

        Object c = bound(classes, "one.m.c", "one.m.rate");

        assertEquals(60L, Codecs.apply(c, 3L));
    }

    /** The same with two inputs, where the stage is the first one and is applied on its own class:
     *  the one built here, and not a base Java extends. */
    @Test
    void aFirstStageAnotherBehaviorDependsOnIsAppliedOnWhatWasBuilt() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compileModules(List.of("""
                module three.m
                behavior rate : (n: Int) -> Int
                behavior x : (n: Int, m: Int) -> Int depends on rate
                let x (n, m, rate) = rate(n) + m
                behavior a : (n: Int) -> Int depends on x
                let a (n, x) = x(n, n)
                behavior double : (n: Int) -> Int
                let double (n) = n + n
                behavior c = x >-> double
                """)));
        classes.put("three.m.RateImpl", Subclasses.compile(classes, "three.m.RateImpl", """
                package three.m;
                public final class RateImpl extends $Behavior.Rate {
                    public Long apply(Long n) { return n * 10; }
                }
                """));

        Object c = bound(classes, "three.m.c", "three.m.rate");

        assertEquals(68L, applied(c, 3L, 4L), "x(3, 4) is 34, doubled");
    }

    /** A dependency with a body of its own that takes two inputs is held as its interface, and a
     *  call on it is linked against the interface rather than a class Java extends. */
    @Test
    void aDependencyWithABodyIsCalledThroughItsInterface() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compileModules(List.of("""
                module two.m
                behavior rate : (n: Int) -> Int
                behavior x : (n: Int, m: Int) -> Int depends on rate
                let x (n, m, rate) = rate(n) + m
                behavior a : (n: Int) -> Int depends on x
                let a (n, x) = x(n, n)
                """)));
        classes.put("two.m.RateImpl", Subclasses.compile(classes, "two.m.RateImpl", """
                package two.m;
                public final class RateImpl extends $Behavior.Rate {
                    public Long apply(Long n) { return n * 10; }
                }
                """));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Object rate = loader.loadClass("two.m.RateImpl").getConstructor().newInstance();
        Class<?> xs = Emitted.behaviorInterface(loader, "two.m", "x");
        Object x = xs.getMethod("bind", Emitted.behaviorInterface(loader, "two.m", "rate"))
                .invoke(null, rate);
        Object a = Emitted.behaviorInterface(loader, "two.m", "a").getMethod("bind", xs)
                .invoke(null, x);

        assertEquals(33L, Codecs.apply(a, 3L));
    }

    /**
     * An example of the composition stands in for each dependency its foreign stage brings in, in
     * the order the constructor takes them. The row only answers 14 with `rate` applied first and
     * `bonus` to what it answered; with the two tables bound the other way round it answers 0.
     */
    private static final String TWO_DEPENDENCIES = """
            module lib.e exposing ( rate, bonus, double, priced : Int )
            behavior rate : (n: Int) -> Int
            behavior bonus : (n: Int) -> Int
            behavior double : (n: Int) -> Int
            let double (n) = n + n
            behavior priced = rate >-> bonus
            """;

    private static String exampled(int answer) {
        return """
                module app.e
                import lib.e ( priced, double )
                behavior again = priced >-> double

                fake lib.e.rate
                    | (1) -> 10
                    | _   -> 0

                fake lib.e.bonus
                    | (10) -> 7
                    | _    -> 0

                example again
                    | (1) -> %d
                """.formatted(answer);
    }

    @Test
    void anExampleHandsEachFakeToTheDependencyItStandsFor() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of(TWO_DEPENDENCIES, exampled(14))));
        assertEquals("E1905", assertThrows(CompileException.class,
                        () -> Compiler.compileModules(List.of(TWO_DEPENDENCIES, exampled(0))))
                .diagnostic().code(), "the row is run, so a wrong answer is refused");
    }

    private static Map<String, ClassFileImage> withRate(Map<String, ClassFileImage> classes)
            throws Exception {
        Map<String, ClassFileImage> all = new HashMap<>(classes);
        all.put("lib.q.RateImpl", Subclasses.compile(classes, "lib.q.RateImpl", RATE));
        return all;
    }

    /**
     * {@code behavior} built by its {@code bind}, handed one implementation of each behavior named,
     * in that order — so a factory that takes them in another order, or other ones, does not link.
     * Each is named as Souther does, its module and its name, and its implementation is the class
     * {@code <Name>Impl} this test wrote into that module's package.
     */
    private static Object bound(Map<String, ClassFileImage> classes, String behavior,
                                String... required) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(classes, AStageAnotherModuleDeclaresBringsWhatItRequiresTest.class.getClassLoader());
        Class<?>[] types = new Class<?>[required.length];
        Object[] args = new Object[required.length];
        for (int i = 0; i < required.length; i++) {
            String module = moduleOf(required[i]);
            String name = nameOf(required[i]);
            types[i] = Emitted.behaviorInterface(loader, module, name);
            args[i] = loader.loadClass(module + "." + Character.toUpperCase(name.charAt(0))
                    + name.substring(1) + "Impl").getConstructor().newInstance();
        }
        return Emitted.behaviorInterface(loader, moduleOf(behavior), nameOf(behavior))
                .getMethod("bind", types).invoke(null, args);
    }

    private static String moduleOf(String behavior) {
        return behavior.substring(0, behavior.lastIndexOf('.'));
    }

    private static String nameOf(String behavior) {
        return behavior.substring(behavior.lastIndexOf('.') + 1);
    }

    /** Applies a behavior taking two inputs through its erased {@code apply}. */
    private static Object applied(Object behavior, Object first, Object second) throws Exception {
        Method apply = Arrays.stream(behavior.getClass().getMethods())
                .filter(m -> m.getName().equals("apply") && m.getParameterCount() == 2
                        && m.getParameterTypes()[0] == Object.class)
                .findFirst().orElseThrow();
        return apply.invoke(behavior, first, second);
    }
}
