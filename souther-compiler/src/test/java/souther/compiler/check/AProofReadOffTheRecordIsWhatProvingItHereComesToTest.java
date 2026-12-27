package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.semantics.OperationLaw;
import souther.compiler.stdlib.Stdlib;
import souther.compiler.types.ValueName;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Binding the facts of a library that differs from the shipped one reads what proving an operation
 * came to when this compiler was built only where the operation's proofs read nothing that
 * differs, and the facts come out as proving every one of them here makes them.
 *
 * <p>Held over a library with operations no other written operation calls rewritten, and an
 * operation another calls, whose caller is proved again with it. None of the operations rewritten
 * calls another of them, so one library holds them all, and it is compared with proving the whole
 * of it here once, observation by observation, statement by statement and operation by operation
 * of what each ends a run for.
 */
class AProofReadOffTheRecordIsWhatProvingItHereComesToTest {

    private static final ValueName.Stdlib.Operation MAP = ValueName.Stdlib.operation("List", "map");
    private static final ValueName.Stdlib.Operation ALL_DISTINCT_BY =
            ValueName.Stdlib.operation("List", "allDistinctBy");
    private static final ValueName.Stdlib.Operation IS_EMPTY =
            ValueName.Stdlib.operation("List", "isEmpty");
    private static final ValueName.Stdlib.Operation FILTER =
            ValueName.Stdlib.operation("List", "filter");

    private record Rewrite(String what, UnaryOperator<String> how) {}

    private static final List<Rewrite> REWRITES = List.of(
            new Rewrite("map lists each image twice",
                    text -> text.replace("acc ++ [f(x)], [], xs)", "acc ++ [f(x), f(x)], [], xs)")),
            new Rewrite("filter keeps each element twice",
                    text -> text.replace("if keep(x) then acc ++ [x] else acc",
                            "if keep(x) then acc ++ [x, x] else acc")),
            new Rewrite("isEmpty asks for one element",
                    text -> text.replace("List.length(xs) == 0", "List.length(xs) == 1")));

    /** The shipped library with each of {@code rewrites} made, each held to having changed it. */
    private static Stdlib rewritten(List<Rewrite> rewrites) {
        Set<String> changed = new HashSet<>();
        Stdlib library = StdlibLoader.load(text -> {
            String out = text;
            for (Rewrite rewrite : rewrites) {
                String next = rewrite.how().apply(out);
                if (!next.equals(out)) {
                    changed.add(rewrite.what());
                }
                out = next;
            }
            return out;
        });
        for (Rewrite rewrite : rewrites) {
            assertTrue(changed.contains(rewrite.what()), rewrite.what() + " rewrote nothing");
        }
        return library;
    }

    @Test
    void theFactsAreWhatProvingEveryOperationHereMakesThem() {
        Stdlib library = rewritten(REWRITES);
        BoundOperationFacts read = OperationFactBinder.bindAll(library);
        BoundOperationFacts proved = OperationFactBinder.bindAll(library, LibraryProofs.PROVING);
        assertEquals(settlings(proved), settlings(read));
        assertEquals(proved.notProvedOfTheirBodies(), read.notProvedOfTheirBodies());
        LibraryEndings readEndings = LibraryEndings.of(library, () -> read);
        LibraryEndings provedEndings = LibraryEndings.of(library, () -> proved);
        for (ValueName.Stdlib.Operation operation : library.helpers().keySet()) {
            assertEquals(provedEndings.of(operation), readEndings.of(operation),
                    () -> "what " + operation + " ends a run for");
        }
    }

    /**
     * And the record is what is read where nothing differs, and not where something does: the
     * operation rewritten and an operation calling it are proved here, and one calling neither is
     * read off the record.
     */
    @Test
    void anOperationIsProvedHereExactlyWhereItsProofsReadWhatDiffers() {
        BoundOperationFacts read = OperationFactBinder.bindAll(rewritten(List.of(REWRITES.getFirst())));
        assertFalse(provedWhenBuilt(read, MAP), "the operation rewritten is proved here");
        assertFalse(provedWhenBuilt(read, ALL_DISTINCT_BY),
                "and so is one whose body calls it");
        assertTrue(provedWhenBuilt(read, FILTER), "and one that calls neither is read off");
        assertTrue(provedWhenBuilt(read, IS_EMPTY), "the record");
    }

    private static boolean provedWhenBuilt(BoundOperationFacts facts,
                                           ValueName.Stdlib.Operation operation) {
        Map<OperationLaw.Observed, BoundOperationFacts.Settled> of = facts.settled().get(operation);
        assertFalse(of == null || of.isEmpty(), operation + " has something settled of it");
        return of.values().stream().allMatch(settled ->
                settled instanceof BoundOperationFacts.Settled.ByALaw(var _,
                        BoundOperationFacts.Grounds.ProvedWhenBuilt _));
    }

    /** How each observation is settled, told apart by what settles it and not by how it came to
     *  be known. */
    private static Map<ValueName, Map<OperationLaw.Observed, Object>> settlings(
            BoundOperationFacts facts) {
        Map<ValueName, Map<OperationLaw.Observed, Object>> out = new LinkedHashMap<>();
        facts.settled().forEach((operation, of) -> {
            Map<OperationLaw.Observed, Object> each = new LinkedHashMap<>();
            of.forEach((observed, settled) -> each.put(observed, switch (settled) {
                case BoundOperationFacts.Settled.ByALaw(var law, var _) -> law;
                case BoundOperationFacts.Settled.Unsaid unsaid -> unsaid;
                case BoundOperationFacts.Settled.Open open -> open;
            }));
            out.put(operation, each);
        });
        return out;
    }
}
