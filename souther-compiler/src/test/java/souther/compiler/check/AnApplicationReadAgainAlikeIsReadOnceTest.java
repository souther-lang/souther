package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.DefaultStdlib;
import souther.compiler.ast.Hir;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ReachName;
import souther.compiler.types.SourceConstruct;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.SourceReferenceOrigin;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An application met again in the reading of one body is what it was read as before, where nothing
 * its answer is read off has changed, and is worked out anew where something has.
 */
class AnApplicationReadAgainAlikeIsReadOnceTest {

    private static final SourcePos POS = new SourcePos(1, 1);
    private static final BindingOwner BODY = new BindingOwner.OfValue("m", "f");
    private static final BindingId ARGUMENT = new BindingId(BODY, 0);
    private static final BindingId FUNCTION = new BindingId(BODY, 1);

    /** {@code Bool.not(x)}, {@code x} being what {@link #ARGUMENT} binds. */
    private static final Hir.Expr APPLICATION = Hir.Apply.synthetic("Bool.not",
            new ReachName.OfLibrary(ValueName.Stdlib.operation("Bool", "not")),
            new SourceReferenceOrigin(new WrittenOwner.Body("m", "f"), 0),
            new ApplicationOrigin.Written(SourceConstructOrigin.written(
                    new WrittenOwner.Body("m", "f"), 0, SourceConstruct.CALL)),
            List.of(Hir.Var.respelled("x", new ReachName.InScope(
                    new ValueName.Local("x", ARGUMENT)), null, POS, null)), POS, null);

    private final OneTypeForABinding functions =
            new OneTypeForABinding(DeclarationKinds.NONE, SumCases.NONE);
    private final CheckContext ctx = CheckContext.of(Symbols.none(DefaultStdlib.get()),
            PublishedDeclarations.NONE, DeclarationKinds.NONE).settling(functions);
    private int readings;

    /** Reads the application by {@code reader} where nothing it was read as before answers it. */
    private void read(Scope env, Supplier<Core> reader) {
        ApplicationsRead applications = functions.applications();
        ApplicationsRead.Reading before = applications.before(APPLICATION, env, ctx, null);
        if (before != null) {
            var _ = applications.again(before);
            return;
        }
        ApplicationsRead.Begun begun = applications.begins(env);
        try {
            begun.read(reader.get());
        } catch (CompileException refused) {
            begun.refused(refused);
        } finally {
            begun.ends();
        }
        var _ = begun.answers(APPLICATION, env, ctx, null);
    }

    private void read(Type argument, Type given) {
        Scope env = Scope.of(Map.of(ARGUMENT, new Scope.Binding("x", argument)));
        read(env, () -> {
            readings++;
            if (given != null) {
                functions.given(FUNCTION, 0, given);
            }
            return new Core.Bool(true, Type.BOOL, POS);
        });
    }

    @Test
    void itIsReadOnceForEachTypeItsNamesStandFor() {
        read(Type.BOOL, null);
        read(Type.BOOL, null);
        assertEquals(1, readings);

        read(Type.INT, null);
        read(Type.BOOL, null);
        assertEquals(2, readings);
    }

    /** And what it said of a function is said again, where that was put back in between. What
     *  another use gives that function is not known to it before the reading of the body ends. */
    @Test
    void itIsReadOnceForAllThatIsKnownOfAFunctionItAskedOf() {
        Runnable unread = functions.mark();
        read(Type.BOOL, Type.INT);
        unread.run();
        functions.given(FUNCTION, 0, Type.STRING);
        read(Type.BOOL, Type.INT);
        unread.run();
        read(Type.BOOL, Type.INT);

        assertEquals(1, readings);
        assertTrue(functions.toReadAgain());
        assertEquals(List.of(Type.INT), functions.takes(FUNCTION, 1));
    }

    /** One that was refused is refused again for the same, and what it said of a function before that
     *  is said again. */
    @Test
    void oneThatWasRefusedIsReadOnceToo() {
        Scope env = Scope.of(Map.of(ARGUMENT, new Scope.Binding("x", Type.BOOL)));
        CompileException refused = CompileException.of(Diagnostic.at(POS)
                .say(new HelperMessage.TheFunctionsTypeCannotBeRead("x")).build());
        Runnable unread = functions.mark();
        for (int time = 0; time < 2; time++) {
            unread.run();
            assertSame(refused, assertThrows(CompileException.class, () ->
                    read(env, () -> {
                        readings++;
                        functions.given(FUNCTION, 0, Type.INT);
                        throw refused;
                    })));
        }
        assertEquals(1, readings);
        assertTrue(functions.toReadAgain());
        assertEquals(List.of(Type.INT), functions.takes(FUNCTION, 1));
    }

    /** Each step is read at what its position names, at the case it is given and at each sum of that
     *  before it is known what it takes. Were the one inside it read anew each time, eleven of them
     *  would be read more often than anything waits for. */
    @Test
    void oneStandingInAnotherIsNotReadManyTimesAsOftenAtEachLevel() {
        String step = "s";
        for (int level = 0; level < 11; level++) {
            step = "List.fold((a%d, n%d) -> { let u%d: W = %s\n match a%d with | A -> B | B -> A }, A, [1])"
                    .formatted(level, level, level, step, level);
        }
        String model = """
                module demo
                data A
                data B
                data C
                data S = A | B
                data T = B | A
                data W = A | B | C
                let f (s: S, t: T): W = %s
                """.formatted(step);
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> Compiler.compile(model));
    }

    /** Nor is what a function's body said, where each function bound names the one before it. Were
     *  it said twice for each function it stands in, twenty of them would say it more often than
     *  anything waits for. */
    @Test
    void whatAFunctionNamedByAnotherSaidIsNotSaidManyTimesAsOftenAtEachLevel() {
        StringBuilder chain = new StringBuilder("""
                module demo
                data A
                data B
                data S = A | B
                let f (n: Int) = {
                    let g0 = (x, i) -> match x with
                        | A -> B
                        | B -> A
                """);
        for (int level = 1; level <= 20; level++) {
            chain.append("    let g%d = (x, i) -> List.fold(g%d, x, [i])\n"
                    .formatted(level, level - 1));
        }
        String model = chain + "    List.fold(g20, A, [n])\n}\n";
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> Compiler.compile(model));
    }
}
