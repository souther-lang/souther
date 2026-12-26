package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.TypeMessage;
import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Giving a {@code ?} field a value from a behavior body (spec §algebraic-types): a plain value is wrapped in
 * {@code Some}, a value written {@code Some(...)} is the same optional, and {@code None} is the empty
 * one. {@link OptionalFieldReadsAWrittenNullTest} covers the codec side of the same field.
 */
class CompileOptionalFieldConstructionTest {

    /**
     * Every way a field is given its value, in one construction. An empty optional encodes to no key
     * at all, so what comes back holds the fields that were given something.
     *
     * <p>A branch is lifted before the branches are joined, so an {@code if} or a {@code match} giving
     * a value on one side and {@code None} on the other has one type, whichever side is which.
     */
    @Test
    void aFieldTakesAValueAnOptionalOrNothing() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data Note = String
                data Present = { n: Note }
                data Which = Absent | Present
                data In = { which: Which, read: Note? }
                data Out =
                    { plain: Note?, built: Note?, read: Note?, none: Note?
                    , thenArm: Note?, elseArm: Note?, matched: Note? }

                behavior run : (i: In) -> Out constructs Out, Note
                let run (i) = {
                    let note = Note("fresh")
                    Out { plain = note
                        , built = Note("built")
                        , read = i.read
                        , none = None
                        , thenArm = if i.read == Some(note) then None else note
                        , elseArm = if i.read == Some(note) then note else None
                        , matched = match i.which with
                            | Present { n } -> n
                            | Absent -> None }
                }
                """), getClass().getClassLoader());
        Object run = Emitted.behavior(loader, "demo", "run").getConstructor().newInstance();

        assertEquals(Map.of("plain", "fresh", "built", "built", "read", "kept", "thenArm", "fresh",
                "matched", "here"), answered(loader, run, Map.of("read", "kept",
                "which", Map.of("type", "Present", "n", "here"))));
        assertEquals(Map.of("plain", "fresh", "built", "built", "read", "fresh", "elseArm", "fresh"),
                answered(loader, run, Map.of("read", "fresh",
                        "which", Map.of("type", "Absent"))));
    }

    private static Object answered(BytesClassLoader loader, Object run, Map<String, Object> input)
            throws Exception {
        return Codecs.encode(loader, "demo.Out",
                Codecs.apply(run, Codecs.decoded(loader, "demo.In", input)));
    }

    /**
     * What is wrapped is a value of the field's own element, given to a field that takes an optional:
     * another type is the mismatch it is, and so is an optional where none is taken. A lambda's body
     * is no field's value, so nothing wraps one of its branches.
     */
    @Test
    void nothingElseIsWrapped() {
        for (String fields : List.of("id = id, note = id", "id = None, note = None")) {
            assertEquals("E1317", refused("let made (id: String) = Out { " + fields + " }").code(),
                    fields);
        }
        assertInstanceOf(TypeMessage.TheBranchesOfThisIfDisagree.class, refused(
                "let step (ids: List<String>) = "
                        + "List.filterMap(x -> if x == \"\" then x else None, ids)").said());
    }

    private static Diagnostic refused(String definition) {
        return assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data Note = String
                data Out = { id: String, note: Note? }
                """ + definition + "\n")).diagnostic();
    }

    @Test
    void aValueWrittenAsSomeIsTheOneAValueOnItsOwnIsWrappedIn() {
        Map<String, ClassFileImage> written = giving("Some(n)");
        Map<String, ClassFileImage> wrapped = giving("n");
        assertEquals(wrapped.keySet(), written.keySet());
        wrapped.forEach((name, image) ->
                assertArrayEquals(image.bytes(), written.get(name).bytes(), name));
    }

    private static Map<String, ClassFileImage> giving(String value) {
        return Compiler.compile("""
                module demo
                data Out = { note: Int? }
                behavior run : (n: Int) -> Out constructs Out
                let run (n) = Out { note = %s }
                """.formatted(value));
    }
}
