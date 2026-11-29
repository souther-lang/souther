package souther.lsp.analysis;

import souther.compiler.cst.SourceLayout;
import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.query.Abandonment;
import souther.compiler.query.Compilation;
import souther.compiler.sites.Evidence;
import souther.compiler.sites.MemberReceiver;
import souther.compiler.sites.SemanticSnapshot;
import souther.compiler.sites.TypeFact;
import souther.compiler.source.SourceId;
import souther.compiler.types.Type;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The parser reads {@code m.name} and {@code x.field} the same way, so what may be written after a
 * {@code .} is not a question the syntax answers. It is answered on the source as it stands
 * mid-edit, and the answer says which of the two the author is looking at.
 *
 * <p>The two are asked together because they pull the probe's rule in opposite directions. What may
 * be read off a repaired source is what was written before anything was put in, and the access
 * around the cursor never is: it runs to the end of the name the probe supplied. The receiver does —
 * a value's occurrence stops at the {@code .}, and so does a qualifier. So the rule is put to where
 * the receiver is written, which is what {@link MemberReceiver#writtenAt} carries.
 */
class WhatIsLeftOfADotIsSaidByTheSnapshotAndNotGuessedTest {

    /** The probe finishes the line off with a name of its own, which no declaration has a field
     *  by; a line ending at a value is refused with this. */
    private static final List<String> NO_SUCH_FIELD = List.of("E1321");

    /** And a line ending at a module alias is finished off as a name nothing in scope is called. */
    private static final List<String> NO_SUCH_NAME = List.of("E1023");

    /** A helper that writes no type for its parameter, which is what its body is read for. */
    private static final List<String> UNTYPED_HELPER_THEN_NO_SUCH_FIELD = List.of("E1811", "E1321");

    private static final String MODEL_URI = "file:///m.sou";
    private static final String LIB_URI = "file:///lib.sou";

    private static final String LIB = """
            module lib exposing ( Cost )

            data Cost = { value: Int }
            """;

    private static String model(String body) {
        return """
                module m

                import lib as l ( Cost )

                data Draft = { plannedCost: Cost }

                behavior submit : (request: Draft) -> Int
                let submit (request) = \
                """ + body;
    }

    /**
     * The line the issue is about, answered from declarations alone.
     *
     * <p>Two steps, and neither is inference. What arrives as {@code request} is on the
     * {@code behavior} line; what {@code plannedCost} is is in the {@code data} declaration — in
     * another module, which is where a field list is least guessable and most wanted. Nothing here
     * needs the body to have compiled, which is the point: it has not, and cannot, while the line
     * ends at a {@code .}.
     */
    @Test
    void aFieldTakenOffAParameterIsTheTypeTheDeclarationsSay() {
        MemberReceiver receiver = leftOfTheDot(model("request.plannedCost.\n"), NO_SUCH_FIELD);

        TypeFact fact = assertInstanceOf(MemberReceiver.Value.class, receiver).type();
        assertEquals("Cost",
                assertInstanceOf(Type.Ref.class, fact.type()).name().name(),
                "`request.plannedCost` is a `Cost`, said by a signature and a data declaration");
        assertInstanceOf(Evidence.Declared.class, fact.evidence(),
                "and said by declarations, which is what a reader is entitled to know");
    }

    /**
     * And a behavior that is handed what it depends on has its parameters spoken for like any
     * other's.
     *
     * <p>Such a {@code let} takes the behaviors it is injected with beside its inputs, so it always
     * writes more parameters than the signature has input types. Told apart by comparing those two
     * lengths, none of its parameters was spoken for at all — so an author working inside any
     * behavior that depends on anything was shown nothing after a {@code .}, while the same line one
     * behavior up answered.
     */
    @Test
    void aParameterOfABehaviorThatIsHandedWhatItDependsOnIsSpokenForToo() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                import lib as l ( Cost )

                data Draft = { plannedCost: Cost }

                behavior price : (draft: Draft) -> Int

                behavior submit : (request: Draft) -> Int
                    depends on price

                let submit (request, price) = request.plannedCost.
                """, NO_SUCH_FIELD);

        assertEquals("Cost",
                assertInstanceOf(Type.Ref.class,
                        assertInstanceOf(MemberReceiver.Value.class, receiver).type().type())
                        .name().name(),
                "the signature says what `request` is whatever else the `let` was handed");
    }

    /**
     * And an injected parameter is a value the declarations type, not one they are silent about.
     *
     * <p>The signature above the {@code let} says nothing about it — it is not an input. What it is
     * is the behavior the {@code depends on} clause names, and that behavior's own signature says
     * what it takes and answers. So the answer here is a typed value that offers no names after the
     * {@code .}, which is a different thing to say than that nothing states what it is: a behavior
     * is not a record, and an author writing a {@code .} on one is writing on something the
     * declarations do account for.
     */
    @Test
    void anInjectedParameterIsTypedAsTheBehaviorItNames() {
        Probed probed = probe("""
                module m

                import lib as l ( Cost )

                data Draft = { plannedCost: Cost }

                behavior price : (draft: Draft) -> Cost

                behavior submit : (request: Draft) -> Cost
                    depends on price

                let submit (request, price) = price.
                """, NO_SUCH_NAME);

        Type.FnOf takes = assertInstanceOf(Type.FnOf.class,
                assertInstanceOf(MemberReceiver.Value.class, probed.receiver()).type().type());
        assertEquals("Draft",
                assertInstanceOf(Type.Ref.class, takes.params().getFirst()).name().name(),
                "what `price` takes");
        assertEquals("Cost", assertInstanceOf(Type.Ref.class, takes.result()).name().name(),
                "and what it answers");
        assertTrue(probed.snapshot().fieldsOf(
                        ((MemberReceiver.Value) probed.receiver()).type()).isEmpty(),
                "a behavior carries no field for a `.` to name");
    }

    /**
     * A call of a helper is what the helper's body states, read at what it was applied to.
     *
     * <p>The helper declares nothing about its answer — a Souther helper never does — so what states
     * the type is its body, read with its parameter standing for what arrived. That is the step the
     * expansion below takes at every call, and until it was taken here a body that called something
     * and took a field off the answer was unanswered from the {@code .} onwards.
     */
    @Test
    void aCallOfAHelperIsWhatItsBodyStatesAtWhatItWasAppliedTo() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                import lib as l ( Cost )

                data Draft = { plannedCost: Cost }

                behavior submit : (request: Draft) -> Int
                let costOf (d) = d.plannedCost
                let submit (request) = costOf(request).
                """, UNTYPED_HELPER_THEN_NO_SUCH_FIELD);

        assertEquals("Cost",
                assertInstanceOf(Type.Ref.class,
                        assertInstanceOf(MemberReceiver.Value.class, receiver).type().type())
                        .name().name(),
                "`costOf(request)` is what its body takes off a `Draft`");
    }

    /**
     * And a call of the behavior an implementation was handed is what that behavior answers.
     *
     * <p>The name itself was already a value the declarations spoke for — it arrives as what the
     * behavior takes and answers — and nothing could spend that type on a call, so {@code price(x)}
     * was unanswered while {@code price} alone was not.
     */
    @Test
    void aCallOfAnInjectedBehaviorIsWhatThatBehaviorAnswers() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                import lib as l ( Cost )

                data Draft = { plannedCost: Cost }

                behavior price : (draft: Draft) -> Cost

                behavior submit : (request: Draft) -> Int
                    depends on price
                let submit (request, price) = price(request).
                """, NO_SUCH_FIELD);

        assertEquals("Cost",
                assertInstanceOf(Type.Ref.class,
                        assertInstanceOf(MemberReceiver.Value.class, receiver).type().type())
                        .name().name(),
                "what the injected behavior answers is what the call is");
    }

    /**
     * A declaration a function argument would close is read as far as the other arguments settled
     * it.
     *
     * <p>{@code List.distinctBy} says its key answers something and relates that to nothing else it
     * wrote, so what the call answers is settled by the list alone. Held to the declaration as a
     * whole, the one position the key would close refuses the call — and a reader who wrote down
     * what the key is gets less than one who left it to a block, which is information taking an
     * answer away.
     */
    @Test
    void aFunctionArgumentDeclaredWhereTheSignatureLeftAVariableOpenIsAdmitted() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                data Item  = { id: String }
                data Shelf = { items: List<Item> }

                behavior keyOf : (item: Item) -> String

                behavior distinct : (of: Shelf) -> Int
                    depends on keyOf
                let distinct (of, keyOf) = List.distinctBy(keyOf, of.items).
                """, NO_SUCH_FIELD);

        Type.ListOf holds = assertInstanceOf(Type.ListOf.class,
                assertInstanceOf(MemberReceiver.Value.class, receiver).type().type());
        assertEquals("Item", assertInstanceOf(Type.Ref.class, holds.element()).name().name(),
                "the list says what the call answers, whatever the key answers");
    }

    /**
     * And what the arguments did settle is still held to.
     *
     * <p>The other half of the same rule: a position a declaration states and an argument answers
     * for is read, and the key here answers for a position the list settled to something else. Read
     * as nothing because part of the declaration is open, a call the check refuses would come back
     * with a type.
     */
    @Test
    void andAFunctionArgumentDisagreeingWhereTheyDidSettleIsNot() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                data Item  = { id: String }
                data Basket = { items: List<Int> }

                behavior keyOf : (item: Item) -> String

                behavior distinct : (of: Basket) -> Int
                    depends on keyOf
                let distinct (of, keyOf) = List.distinctBy(keyOf, of.items).
                """, List.of("E1317"));

        assertInstanceOf(MemberReceiver.UntypedValue.class, receiver,
                "a key of `Item` over a list of `Int` is a call no declaration states a type for");
    }

    /**
     * A call of a behavior is what that behavior's signature answers.
     *
     * <p>Which is a declaration, and the one the author wrote a line above. Read as a value nothing
     * speaks for, everything from the {@code .} onwards was unanswered in a body that calls
     * anything, however completely the declarations settled both halves of it.
     */
    @Test
    void aCallOfABehaviorIsWhatItsSignatureAnswers() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                import lib as l ( Cost )

                data Draft = { plannedCost: Cost }

                behavior make : () -> Draft
                behavior submit : (request: Draft) -> Cost
                let submit (request) = make().
                """, NO_SUCH_FIELD);

        assertEquals("Draft",
                assertInstanceOf(Type.Ref.class,
                        assertInstanceOf(MemberReceiver.Value.class, receiver).type().type())
                        .name().name(),
                "`make()` answers what `behavior make` says it answers");
    }

    /**
     * And a receiver the declarations really do say nothing about is still a value.
     *
     * <p>What is missing there is the type and not the receiver, and the two are different answers:
     * a reader told the second knows the author is not writing a {@code .} on anything. A helper
     * answering a fork is one such receiver — what a fork answers is the join of its arms, which is
     * the elaboration's and not a declaration.
     */
    @Test
    void aReceiverNoDeclarationSpeaksForIsStillAValue() {
        MemberReceiver receiver = leftOfTheDot("""
                module m

                data Draft = { plannedCost: Int }

                let larger (a, b) = if a.plannedCost > b.plannedCost then a else b

                behavior submit : (request: Draft) -> Int
                let submit (request) = larger(request, request).
                """, UNTYPED_HELPER_THEN_NO_SUCH_FIELD);

        assertInstanceOf(MemberReceiver.UntypedValue.class, receiver,
                "the helper answers a fork, and no declaration read here says what that is");
    }

    @Test
    void anAliasIsAnsweredAsTheModuleItNames() {
        MemberReceiver receiver = leftOfTheDot(model("l.\n"), NO_SUCH_NAME);

        assertEquals(new MemberReceiver.Namespace.OfModule("lib", receiver.writtenAt()), receiver,
                "the alias is resolved here, so nothing downstream has to resolve `l` again");
    }

    @Test
    void aCursorOnNoAccessIsToldSo() {
        String text = model("request\n");
        Probed probed = probe(model("request.plannedCost.\n"), NO_SUCH_FIELD);
        SourceLayout lines = SourceLayout.of(text, new SourceId(MODEL_URI));

        assertTrue(probed.snapshot().memberReceiverAround(lines.placeAt(0)).isEmpty(),
                "the first character of `module m` is in no field read");
    }

    /**
     * And what every answer here rests on is source the author wrote.
     *
     * <p>The other half — that the access around it is not — is what
     * {@code WhatIsAskedOfAHalfWrittenLineIsAskedOfWhatItSaysNowTest} holds, on the access node
     * itself. What is checked here is that the receiver an editor is handed clears the rule, which
     * is the thing that makes the receiver usable and the access not.
     */
    @Test
    void whatTheAnswerRestsOnIsSourceTheAuthorWrote() {
        assertReceiverMayBeRead("request.plannedCost.\n", NO_SUCH_FIELD);
        assertReceiverMayBeRead("l.\n", NO_SUCH_NAME);
    }

    private static void assertReceiverMayBeRead(String body, List<String> refusedWith) {
        Probed probed = probe(model(body), refusedWith);
        assertTrue(probed.reading().mayBeRead(probed.receiver().writtenAt()),
                "the receiver of `" + body.strip() + "` stops at the `.`, so it may be read");
    }

    private record Probed(SemanticProbe.Reading reading, SemanticSnapshot snapshot,
                          MemberReceiver receiver) {}

    private static MemberReceiver leftOfTheDot(String text, List<String> refusedWith) {
        return probe(text, refusedWith).receiver();
    }

    /** The buffer with its half-written line finished off, which the compiler refuses with
     *  {@code refusedWith}, and what the snapshot says about the access the cursor is in — which is
     *  the question an editor puts, cursor and all. */
    private static Probed probe(String text, List<String> refusedWith) {
        Map<String, String> joining = new LinkedHashMap<>();
        joining.put(LIB_URI, LIB);
        int cursor = text.lastIndexOf(".\n") + 1;
        SemanticProbe.Reading reading = new SemanticProbe().of(joining, Set.of(), ModulesOnThePath.NONE,
                MODEL_URI, text, cursor, TestDay.terms(), Abandonment.NEVER);
        if (reading == null) {
            throw new AssertionError("the half-written line is one the probe finishes off");
        }
        Compilation compilation = reading.compilation();
        ACompiledModel.refusedWith(refusedWith, compilation);
        SemanticSnapshot snapshot = SemanticSnapshot.of(compilation.db(), "m")
                .orElseThrow(() -> new AssertionError("the repaired source has a snapshot"));
        // The reading's own layout, which is of the text it compiled and not of the buffer.
        MemberReceiver receiver = snapshot.memberReceiverAround(reading.placeAt(cursor))
                .orElseThrow(() -> new AssertionError("nothing is written at the cursor"));
        return new Probed(reading, snapshot, receiver);
    }
}
