package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A sum may have a sum as a case — spec §sum-data's model of who bears a cost, where the company's own
 * share is itself one of three ways of paying. The derived codecs used to reject that: a case had to
 * be a product or a unit, so the spec's own model would not compile.
 */
class CompileNestedSumTest {

    private static final String MODULE = """
            module demo

            data Reimbursement
            data Advance
            data CorporateCard
            data Counterparty
            data OwnCompany = Reimbursement | Advance | CorporateCard
            data CostBearer = OwnCompany | Counterparty
            """;

    private BytesClassLoader loader() {
        return new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());
    }

    /**
     * The nested sum is a case of the outer one, so its class carries the outer interface — and by
     * inheritance so does every leaf under it. Without that the two halves of the model disagree:
     * the checker folds a nested sum to its leaves and accepts a {@code Reimbursement} where a
     * {@code CostBearer} is expected, the derived codec dispatches over those same leaves, and the
     * JVM then holds a {@code Reimbursement} that is not a {@code CostBearer} (issue #143).
     */
    @Test
    void aNestedSumIsASubtypeOfTheSumItIsACaseOf() throws Exception {
        BytesClassLoader loader = loader();
        Class<?> outer = loader.loadClass("demo.CostBearer");

        assertTrue(outer.isAssignableFrom(loader.loadClass("demo.OwnCompany")),
                "the nested sum implements the sum that names it as a case");
        assertTrue(outer.isAssignableFrom(loader.loadClass("demo.Reimbursement")),
                "and so a leaf under it is one too");
        assertEquals(Set.of(loader.loadClass("demo.OwnCompany"), loader.loadClass("demo.Counterparty")),
                Set.of(outer.getPermittedSubclasses()),
                "a Java switch over the outer sum can name both of its cases");
    }

    /**
     * The round trip the mismatch broke: a field typed as the outer sum puts a checkcast on the
     * decoder's own output, so the encoder wrote a value its decoder could not read back.
     */
    @Test
    void aFieldTypedAsTheOuterSumReadsBackWhatItWrote() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE + """
                data Expense = { bearer: CostBearer }
                """), getClass().getClassLoader());

        Object written = Codecs.decoded(loader, "demo.Expense",
                Map.of("bearer", "Reimbursement"));

        assertInstanceOf(loader.loadClass("demo.Expense"), written);
        assertEquals(Map.of("bearer", "Reimbursement"),
                Codecs.encode(loader, "demo.Expense", written));
    }

    @Test
    void theOuterAndInnerSumAgreeOnTheTag() throws Exception {
        BytesClassLoader loader = loader();

        java.lang.reflect.Constructor<?> c = loader.loadClass("demo.Reimbursement")
                .getDeclaredConstructors()[0];
        c.setAccessible(true);
        Object reimbursement = c.newInstance();

        assertEquals("Reimbursement", Codecs.encode(loader, "demo.CostBearer", reimbursement));
        assertEquals("Reimbursement", Codecs.encode(loader, "demo.OwnCompany", reimbursement),
                "both levels name the leaf, so a value encoded at one decodes at the other");
    }
}
