package souther.compiler;

import souther.compiler.diag.CompileException;

import souther.runtime.Behavior;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end test for {@code >->} composition and required-behavior injection : (spec §composition, §fn,
 *  §jvm-behavior). */
class CompilePipeTest {

    private static final String MODULE = """
            module demo

            data Wrap = String
            data Mid = String
            data Out = String

            behavior b : (m: Mid) -> Out constructs Out
            let b (m) = Out { value = m.value }

            behavior fetch : (w: Wrap) -> Mid
            behavior handle = fetch >-> b
            """;

    private BytesClassLoader loader() {
        return new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());
    }

    private Object decode(BytesClassLoader loader, String type, String value) throws Exception {
        return Codecs.decoded(loader, "demo." + type, value);
    }

    @Test
    void injectsRequiredBehaviorIntoPipeline() throws Exception {
        BytesClassLoader loader = loader();

        // The Java-side implementation of `fetch` returns the Mid case value directly.
        Object mid = Codecs.decoded(loader, "demo.Mid", "hello");
        Behavior<Object, Object> fetch = w -> mid;

        Object handle = Emitted.behavior(loader, "demo", "handle")
                .getConstructor(Behavior.class).newInstance(fetch);
        Object out = Codecs.apply(handle, decode(loader, "Wrap", "ignored"));

        assertEquals("hello", Codecs.encode(loader, "demo.Out", out));
    }

    @Test
    void mismatchedCompositionIsE1701() {
        // a: Wrap -> Mid; feeding Mid into a second `a` (which wants Wrap) accepts no case.
        String src = """
                module demo
                data Wrap = String
                data Mid = String
                behavior a : (w: Wrap) -> Mid constructs Mid
                let a (w) = Mid { value = w.value }
                behavior bad = a >-> a
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertEquals("E1701", e.code());
    }

    /**
     * Only stages after the first take one input (spec §sequential-composition): {@code >->} hands one value along.
     */
    @Test
    void aMultiInputBehaviorCannotFollowAnArrow() {
        String src = """
                module demo
                data Wrap = String
                data Mid = String
                behavior a : (w: Wrap) -> Mid constructs Mid
                let a (w) = Mid { value = w.value }
                behavior two : (m: Mid, k: String) -> Mid constructs Mid
                let two (m, k) = Mid { value = k }
                behavior bad = a >-> two
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(e.getMessage().contains("takes 2 inputs"), e.getMessage());
        assertTrue(e.getMessage().contains("Every stage after the first takes one input"), "the diagnostic should name the rule: " + e.getMessage());
    }

    /**
     * And a behavior that takes none is no more composable than one that takes two. The routing
     * reads the input before the rule about a stage's inputs is asked, so the arity is confirmed
     * there: an empty input list is a diagnostic and not an exception out of the routing.
     */
    @Test
    void aZeroInputBehaviorCannotFollowAnArrow() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data D = Int
                behavior now : () -> D constructs D
                let now = D { value = 1 }
                behavior inc : (d: D) -> D constructs D
                let inc (d) = D { value = d.value + 1 }
                behavior p = inc >-> now
                """));
        assertTrue(e.getMessage().contains("`now` takes 0 inputs"), e.getMessage());
    }

    /**
     * The first stage may take several — the pipeline then takes them too. 14.1 restricted the
     * whole chain, which rejected the spec DSL line it cited as its own justification:
     * `behavior 却下して差し戻す = 却下する >-> 差し戻す`, where `却下する` reads
     * `事前承認待ち AND 却下者ID`. Nothing in the routing rule needs the left operand to be unary.
     */
    @Test
    void theFirstStageMayTakeSeveralInputs() throws Exception {
        String src = """
                module demo
                data Id = String
                data Pending = { boss: Id }
                data Rejected = { v: Int }
                data Draft = { v: Int }
                data NoRight

                behavior reject : (p: Pending, by: Id) -> Rejected | NoRight
                    constructs Rejected

                let reject (p, by) = {
                    guard by == p.boss else NoRight
                    Rejected { v = 1 }
                }
                behavior sendBack : (r: Rejected) -> Draft constructs Draft
                let sendBack (r) = Draft { v = r.v }

                behavior rejectAndSendBack = reject >-> sendBack
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Class<?> flow = Emitted.behavior(loader, "demo", "rejectAndSendBack");
        // the pipeline takes what its first stage takes, so it is not a one-input Behavior
        var apply = flow.getMethod("apply", Object.class, Object.class);

        Object boss = Codecs.decoded(loader, "demo.Id", "boss");
        Object other = Codecs.decoded(loader, "demo.Id", "other");
        java.lang.reflect.Constructor<?> pc = loader.loadClass("demo.Pending").getDeclaredConstructors()[0];
        pc.setAccessible(true);
        Object pending = pc.newInstance(boss);

        Object o = flow.getConstructor().newInstance();
        assertEquals("demo.Draft", apply.invoke(o, pending, boss).getClass().getName());
        assertEquals("demo.NoRight", apply.invoke(o, pending, other).getClass().getName(),
                "NoRight leaves the main line at sendBack and comes out as the pipeline's output");
    }

    @Test
    void anUndefinedStageIsStillReportedAsUnknown() {
        String src = """
                module demo
                data Wrap = String
                data Mid = String
                behavior a : (w: Wrap) -> Mid constructs Mid
                let a (w) = Mid { value = w.value }
                behavior bad = a >-> nosuch
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(e.getMessage().contains("cannot find a behavior named"), e.getMessage());
    }
}
