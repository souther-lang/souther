package souther.compiler.revision;

import souther.compiler.WhatWasCompiled;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassModel;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Work that holds a body to read says where the body is written ({@link RevisionWork#bodyRead}),
 * so a fault in reading it is said at the body.
 *
 * <p>Asked of the compiled work and not left to the default: the default is right for work that
 * reads no body, and a new work over a body that took it would be said in its module, with nothing
 * failing to say that a nearer place was known.
 */
class WorkHoldingABodySaysWhereTheBodyIsWrittenTest {

    private static final String A_BODY = "Lsouther/compiler/check/AnalysisBody;";

    @Test
    void everyWorkHoldingABodySaysWhereItIsWritten() {
        Set<String> silent = new TreeSet<>();
        int holding = 0;
        for (String name : WhatWasCompiled.implementing(RevisionWork.class)) {
            ClassModel work = WhatWasCompiled.compiled().find(name).orElseThrow();
            if (work.fields().stream()
                    .noneMatch(field -> field.fieldType().stringValue().equals(A_BODY))) {
                continue;
            }
            holding++;
            if (work.methods().stream()
                    .noneMatch(method -> method.methodName().stringValue().equals("bodyRead"))) {
                silent.add(name);
            }
        }
        assertNotEquals(0, holding, "no work holding a body was found, so this says nothing");
        assertEquals(Set.of(), silent, "work holding a body says where it is written");
    }
}
