package souther.compiler;

import net.unit8.raoh.Issue;
import net.unit8.raoh.Issues;
import net.unit8.raoh.Path;
import souther.compiler.generated.JsonBoundary;
import souther.compiler.types.MapRule;
import souther.runtime.EntryAdmission;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A decoder says an entry its map did not take as a failure at a path (spec
 * §what-a-collection-holds, §decoder-error), and the two places that build a map, a generated class
 * and {@link JsonBoundary}, say it the same way.
 *
 * <p>What a decoder does with each admission is asked of the step that reads one, as
 * {@link TextWithNoPlaceIsRefusedByEveryDecoderTheSameWayTest} asks it of text. That a decoder comes
 * to the step, and what it does after, is {@link WhatAFullCollectionMeansIsItsDoorsToSayTest}'s.
 */
class AnEntryAMapDoesNotTakeIsRefusedByEveryDecoderTheSameWayTest {

    private static final Path MAP = Path.ROOT.append("m");
    private static final Path KEY = MAP.append("k");

    private static List<Issue> generated(EntryAdmission admission) throws Exception {
        ClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data V = { m: Map<String, Int> }
                """), AnEntryAMapDoesNotTakeIsRefusedByEveryDecoderTheSameWayTest.class.getClassLoader());
        Method step = Codecs.decoder(loader, "demo.V").getClass()
                .getDeclaredMethod("__refusedEntry", EntryAdmission.class, Path.class, Path.class);
        step.setAccessible(true);
        return ((Issues) step.invoke(null, admission, MAP, KEY)).asList();
    }

    /** What each admission is reported as: its code, its message and the path it is reported at. */
    private static List<List<String>> said(List<Issue> issues) {
        return issues.stream()
                .map(i -> List.of(i.code(), i.message(), i.path().toJsonPointer())).toList();
    }

    private static List<List<String>> expected(EntryAdmission admission) {
        return switch (admission) {
            case ADMITTED -> List.of();
            case SAME_KEY -> List.of(
                    List.of(MapRule.DUPLICATE_KEY, MapRule.DUPLICATE_KEY_MESSAGE, "/m/k"));
            case NO_PLACE -> List.of(List.of(MapRule.REFUSED, MapRule.NO_PLACE, "/m"));
        };
    }

    @Test
    void aGeneratedDecoderSaysWhatAnAdmissionWas() throws Exception {
        for (EntryAdmission admission : EntryAdmission.values()) {
            assertEquals(expected(admission), said(generated(admission)));
        }
    }

    @Test
    void theRunnersReadingSaysItTheSameWay() {
        for (EntryAdmission admission : EntryAdmission.values()) {
            assertEquals(expected(admission),
                    said(JsonBoundary.refusedEntry(admission, MAP, KEY).asList()));
        }
    }
}
