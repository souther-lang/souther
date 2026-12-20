package souther.compiler.meta;

import souther.compiler.conformance.RepositoryModels;
import souther.test.ClosedWorldContract;
import souther.test.Nightly;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every class of another module that a module's classes name is one of a declaration the module
 * records it was built against, over every model this repository carries, as they are compiled once
 * for the JVM that asks ({@link RepositoryModels}).
 *
 * <p>The check itself, and each way a class can reach another module, is held on every change by
 * {@link AModuleNamesOfAnotherOnlyWhatItRecordsReadingTest}. This asks it of what the repository's
 * models happen to reach.
 *
 * <p>Asked once a night. It is a property of every model the repository carries as the corpus runs
 * it, and no smaller set stands for that; what it finds is as well found by the morning as by the
 * change that caused it.
 */
@ClosedWorldContract
@Nightly
class EveryClassOfAnotherModuleAClassNamesIsOneItRecordsReadingTest {

    @Test
    void everyClassOfAnotherModuleNamedIsOfADeclarationRecordedAsRead() {
        List<String> unrecorded = new ArrayList<>();
        int named = 0;
        for (RepositoryModels.Model model : RepositoryModels.all()) {
            WhatAModuleNamesOfAnother of = WhatAModuleNamesOfAnother.in(model.answered());
            unrecorded.addAll(of.unrecorded());
            named += of.named();
        }

        assertTrue(named > 0, "no class named a class of another module, so nothing was held");
        assertEquals(List.of(), unrecorded,
                "a class names a class of another module no recorded declaration accounts for");
    }
}
