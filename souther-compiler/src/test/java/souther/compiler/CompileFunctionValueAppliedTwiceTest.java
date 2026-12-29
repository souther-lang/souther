package souther.compiler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A value answering a function, applied twice in one body. Each application is the value applied,
 * so two of them are two applications and not one value named twice. A local name bound to it is a
 * second name for the value, and applying the name is applying the value.
 */
class CompileFunctionValueAppliedTwiceTest {

    private static final String ADDER = """
            let adder (n: Int) = (x) -> x + n
            """;

    @Test
    void twoApplicationsAreSummed() throws Exception {
        assertEquals(84L, answered("""
                let inc = adder(1)
                """, "Count(inc(c.value) + inc(c.value))", 41L));
    }

    @Test
    void anApplicationOfAnApplicationIsApplied() throws Exception {
        assertEquals(43L, answered("""
                let inc = adder(1)
                """, "Count(inc(inc(c.value)))", 41L));
    }

    @Test
    void aValueWithTheTypeWrittenIsAppliedTheSame() throws Exception {
        assertEquals(84L, answered("""
                let inc: (Int) -> Int = adder(1)
                """, "Count(inc(c.value) + inc(c.value))", 41L));
    }

    @Test
    void aValueBodyThatNamesAValueTwiceIsAppliedTwice() throws Exception {
        assertEquals(52L, answered("""
                let base = List.length([1, 2, 3])
                let inc = adder(base)
                let twice (x: Int) = inc(x) + inc(x)
                """, "Count(twice(c.value) + twice(c.value))", 10L));
    }

    @Test
    void aValueWithABranchInItsBodyIsAppliedTwice() throws Exception {
        assertEquals(24L, answered("""
                let pick = if List.length([1, 2]) > 1 then adder(1) else adder(2)
                """, "Count(pick(c.value) + pick(c.value))", 11L));
    }

    @Test
    void twoApplicationsThroughALocalNameAreApplied() throws Exception {
        assertEquals(84L, answered("""
                let inc = adder(1)
                """, "{ let g = inc\n Count(g(c.value) + g(c.value)) }", 41L));
    }

    @Test
    void aLocalNameWithTheTypeWrittenIsAppliedTheSame() throws Exception {
        assertEquals(42L, answered("""
                let inc = adder(1)
                """, "{ let g: (Int) -> Int = inc\n Count(g(c.value)) }", 41L));
    }

    @Test
    void aLocalNameForTheLocalNameIsAppliedTheSame() throws Exception {
        assertEquals(42L, answered("""
                let inc = adder(1)
                """, "{ let g = inc\n let h = g\n Count(h(c.value)) }", 41L));
    }

    @Test
    void aValueHandedToAnOperationAndAppliedIsApplied() throws Exception {
        assertEquals(6L, answered("""
                let inc = adder(1)
                """, "Count(List.sum(List.map((y) -> inc(y), [c.value, inc(c.value)])) + inc(0))", 1L));
    }

    /** What `use` answers for {@code input}, with {@code values} declared beside it. */
    private long answered(String values, String result, long input) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module shop exposing ( Count, use )

                data Count = Int

                %s
                %s
                behavior use : (c: Count) -> Count constructs Count
                let use (c) = %s
                """.formatted(ADDER, values, result)), getClass().getClassLoader());
        Object behavior = Emitted.behavior(loader, "shop", "use").getDeclaredConstructor().newInstance();
        Object in = Codecs.decoded(loader, "shop.Count", input);

        return (long) Codecs.encode(loader, "shop.Count", Codecs.apply(behavior, in));
    }
}
