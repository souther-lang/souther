package souther.compiler.meta;

import souther.compiler.ACompiledModel;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.query.Compilation;
import souther.compiler.types.TypeSymbol;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every class of another module that a module's classes name is one of a declaration the module
 * records it was built against, held on two modules written to reach one another in every way a
 * class can: calling a behavior by name, building a stage, holding a dependency, reading a field,
 * reading a published value, taking an answer apart through a bridge case, and holding a value of
 * the other module's data in a data of its own, which its codecs read and write through the other
 * data's. The module reached is {@code lib.class}, whose package is {@code lib.class$}, so a class
 * is held to its module by the module its package is written for and not by the package itself.
 *
 * <p>A class named is accounted for by a recorded declaration or by a recorded fact, and the fixture
 * goes both ways: what it reaches is said of each.
 *
 * <p>One direction only, and on purpose. A class can depend on another module's declaration without
 * naming any class of it — one holding a behavior of one input keeps it as the runtime's unary
 * {@code Behavior} — so what a module records is read where a fact is read, and that half is held by
 * the regressions that change such a fact and see the module refused. What is held here is the half
 * a class file can show: a name in a constant pool that nothing recorded would be a link site the
 * recording missed.
 *
 * <p>Asked on every change: it is how a change to what a module records, or to which classes a
 * declaration is generated as, is found. {@link EveryClassOfAnotherModuleAClassNamesIsOneItRecordsReadingTest}
 * asks the same of every model the repository carries, once a night.
 */
class AModuleNamesOfAnotherOnlyWhatItRecordsReadingTest {

    private static final List<String> REACHING_EVERY_WAY = List.of("""
            module lib.class exposing ( Money, Late, rate, twice, step : Int, limit, pick )
            data Money = { amount: Int }
            data Late
            behavior rate : (n: Int, m: Int) -> Int
            behavior twice : (n: Int) -> Int
            let twice (n) = n + n
            behavior double : (n: Int) -> Int
            let double (n) = n + n
            behavior step = twice >-> double
            let limit = List.length([1, 2, 3])
            behavior pick : (n: Int) -> Int | Late
            let pick (n) = if n > 0 then n else Late
            """, """
            module lib.b exposing ( Wallet, read, use, again : Int, capped, charged, chosen )
            import lib.class ( Money, Late, rate, twice, step, limit, pick )
            data Wallet = { cash: Money }
            behavior read : (m: Money) -> Int
            let read (m) = m.amount
            behavior use : (n: Int) -> Int
            let use (n) = twice(n)
            behavior again = step >-> twice
            behavior capped : (n: Int) -> Int
            let capped (n) = n + limit
            behavior charged : (n: Int) -> Int depends on rate
            let charged (n, rate) = rate(n, n)
            behavior chosen : (n: Int) -> Int
            let chosen (n) = match pick(n) with
              | Int as i -> i
              | Late -> 0
            """);

    @Test
    void everyClassOfAnotherModuleNamedIsOfADeclarationRecordedAsRead() {
        Compilation compiled = ACompiledModel.compiles(
                Compilation.ofSources(REACHING_EVERY_WAY, ModulePath.of(Map.of())));
        assertEquals(Set.of("lib.b", "lib.class"), Set.copyOf(compiled.modules()),
                "the fixture compiles, or it reaches nothing");

        WhatAModuleNamesOfAnother named = WhatAModuleNamesOfAnother.in(compiled);

        assertEquals(List.of(), named.unrecorded(),
                "a class names a class of another module no recorded declaration accounts for");
        // A kind the fixture stops reaching is a way of reaching another module this no longer holds.
        assertEquals(Set.of(GeneratedClass.Value.class, GeneratedClass.Codec.class,
                        GeneratedClass.Behaviors.class, GeneratedClass.BehaviorInterface.class,
                        GeneratedClass.BehaviorImpl.class, GeneratedClass.Values.class),
                named.kindsNamed(), "the kinds of lib.class's classes the fixture reaches");
        // The bridge case through which chosen takes pick's answer apart is lib.class's, as the union
        // is, and no declaration accounts for it: the fact chosen records of pick names it.
        assertEquals(Set.of(SoutherJvmAbi.nameOf(new GeneratedClass.BridgeCase("lib.class",
                        TypeSymbol.primitive("Int"))).binaryName()),
                named.namedThroughFacts(), "the classes of lib.class a recorded fact accounts for");
    }
}
