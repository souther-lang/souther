package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.meta.ModulePath;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What each refused definition is refused for is read off the settling its module is read from.
 * Settled again for each of them, a module takes as many readings of the whole of itself as it has
 * definitions refused.
 */
class WhatADefinitionIsRefusedForIsReadOffTheOneSettlingOfItsModuleTest {

    @Test
    void aDefinitionRefusedReadsNothingButThatSettling() {
        Compilation refused = ACompiledModel.refusedWith(List.of("E1807"),
                Compilation.ofDocuments(Map.of("demo.sou", """
                        module demo
                        let f (n: Int) = {
                          let g = x -> true
                          g(n) && g(true)
                        }
                        """), Set.of(), ModulePath.EMPTY));

        assertEquals(Set.of(new Bodies.SettledFn("demo", "f"),
                        new Bodies.FunctionsSettled("demo", ModuleReading.THE_MODEL)),
                refused.db().dependenciesOf(new Bodies.WhyRefusedAsWritten("demo", "f")));
    }
}
