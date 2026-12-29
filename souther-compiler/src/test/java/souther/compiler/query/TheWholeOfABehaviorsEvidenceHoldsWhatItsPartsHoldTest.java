package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.WhatWasCompiled;
import souther.compiler.check.RuleCitation;
import souther.compiler.check.RuleCitations;
import souther.compiler.report.AdequacyReport;

import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.constant.ClassDesc;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * What a behavior's evidence holds handles for is what its parts hold handles for, on a model that
 * reads the invariants of its types and a guard that divides a position.
 *
 * <p>The union over the parts and nothing else. What it costs to get this wrong: the parts are
 * fields, the union is written out by hand, and a part left out of it reaches nobody while the
 * whole answers as though it had been asked. A page then names a rule with nowhere to point, or
 * never names it at all, and nothing fails either way.
 *
 * <p><b>Walked over the values, not over the field types.</b> A part is a measurement of some value
 * and the handles are the value's, so the type of the field says {@code Measure} and answers
 * nothing. What a run holds is what it holds: the model is compiled, and each part of each
 * behavior is asked whether the value in it is one of the things that answers for a rule it read.
 */
class TheWholeOfABehaviorsEvidenceHoldsWhatItsPartsHoldTest {

    private static final String WAITLIST = """
            module waitlist exposing ( Ticket, Party, Seated, seat )

            data Ticket = String
                invariant String.length(value) >= 1

            data Party = Int
                invariant value >= 1 && value <= 8

            data Seated = { ticket: Ticket, party: Party }

            behavior seat : (ticket: Ticket, party: Party)
                -> Seated | NotOnTheList | TooManyForOneTicket
                constructs Seated

            let seat (ticket, party) = {
                guard String.startsWith("w-", ticket.value) else NotOnTheList
                guard party.value <= 4 else TooManyForOneTicket
                Seated { ticket = ticket, party = party }
            }
            """;

    private static Compilation model() {
        return ACompiledModel.measured(WAITLIST, Adequacy.Asked.fullReport());
    }

    /** The union over the parts, of every behavior of the model. */
    @Test
    void theWholeHoldsWhatEveryPartHolds() {
        int walked = 0;
        Compilation compilation = model();
        for (BehaviorEvidence evidence : behaviorsOf(compilation)) {
            Set<RuleCitation> held = new LinkedHashSet<>();
            for (RecordComponent part : BehaviorEvidence.class.getRecordComponents()) {
                held.addAll(handlesIn(valueOf(evidence, part)));
            }
            assertEquals(held, evidence.ruleCitations(),
                    "a behavior's evidence holds the handles its parts hold");
            walked += held.size();
        }
        // The walk found something to be about. Every assertion above holds of a walk that read no
        // value at all, which is what a check written from the field types would have been.
        assertTrue(walked > 0, "the model holds behaviors whose measures read rules");
    }

    /**
     * And the whole reads each of the parts that hold one.
     *
     * <p>The account's handles are the ones its lines already hold, so a union that never asked the
     * account comes out the same and the equality in {@link #theWholeHoldsWhatEveryPartHolds} is
     * green. What this asks is the other thing: which parts the method actually reads, taken off
     * what javac made of it rather than off what the answer came to.
     */
    @Test
    void andTheWholeReadsEachPartThatHoldsOne() {
        assertEquals(partsHoldingAHandle(model()), partsReadBy("ruleCitations"),
                "the parts a behavior's evidence reads when it is asked for its handles");
    }

    /** Which parts a run of {@code compilation} finds a handle in. */
    private static Set<String> partsHoldingAHandle(Compilation compilation) {
        Set<String> holding = new LinkedHashSet<>();
        for (BehaviorEvidence evidence : behaviorsOf(compilation)) {
            for (RecordComponent part : BehaviorEvidence.class.getRecordComponents()) {
                if (!handlesIn(valueOf(evidence, part)).isEmpty()) {
                    holding.add(part.getName());
                }
            }
        }
        return holding;
    }

    /** Which parts of the record {@code method} reads, as the compiled method reads them. */
    private static Set<String> partsReadBy(String method) {
        ClassDesc owner = BehaviorEvidence.class.describeConstable().orElseThrow();
        Set<String> read = new LinkedHashSet<>();
        ClassModel model = WhatWasCompiled.compiled()
                .find(BehaviorEvidence.class.getName()).orElseThrow();
        Set<String> components = new LinkedHashSet<>();
        for (RecordComponent each : BehaviorEvidence.class.getRecordComponents()) {
            components.add(each.getName());
        }
        for (MethodModel each : model.methods()) {
            if (!each.methodName().stringValue().equals(method)) {
                continue;
            }
            each.code().ifPresent(code -> {
                for (var element : code) {
                    if (element instanceof FieldInstruction field
                            && field.owner().asSymbol().equals(owner)
                            && components.contains(field.name().stringValue())) {
                        read.add(field.name().stringValue());
                    }
                }
            });
        }
        return read;
    }

    /**
     * The handles one part holds, which is the part's own answer wherever it has one.
     *
     * <p><b>Nothing unknown is read as empty.</b> A shape this walk does not know is a shape it
     * cannot say holds no handle, and saying it anyway is how an oracle comes to share the omission
     * it is checking: a part added to the record and forgotten by the union would be nought here
     * and nought there, and the two would agree. So the kinds that hold no handle say so by being
     * written down, and anything else stops the check.
     */
    private static Set<RuleCitation> handlesIn(Object value) {
        Set<RuleCitation> out = new LinkedHashSet<>();
        switch (value) {
            case null -> { }
            case RuleCitations it -> out.addAll(it.ruleCitations());
            case Measure<?> it -> it.made().ifPresent(made -> out.addAll(handlesIn(made)));
            case List<?> it -> it.forEach(each -> out.addAll(handlesIn(each)));
            // Read and known to carry no handle for a rule: what the rows themselves came to, what
            // they establish about the cases, about the arms, which rules of the body's decision
            // they took, and which combinations of those decisions the rows made. The last two are
            // read off the body's own forks and comparisons, which is where a run is recorded and
            // not a rule the model states. None of them is a reading of a rule of the model. Nor
            // is which rewrites of the body the rows tell apart, which is read off the arms and
            // the rows' answers.
            case Adequacy.RowReading _, Adequacy.SignatureEvidence _,
                 Adequacy.BranchEvidence _, DecisionEvidence _, InteractionEvidence _,
                 ReplacementEvidence _ -> { }
            default -> fail("a part of a behavior's evidence has not said whether it holds a handle"
                    + " for a rule it read: " + value.getClass());
        }
        return out;
    }

    private static Object valueOf(BehaviorEvidence evidence, RecordComponent part) {
        try {
            return part.getAccessor().invoke(evidence);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("a part of a behavior's evidence is readable", e);
        }
    }

    private static List<BehaviorEvidence> behaviorsOf(Compilation compilation) {
        List<BehaviorEvidence> out = new ArrayList<>();
        AdequacyReport.of(compilation).modules()
                .forEach(module -> module.behaviors()
                        .forEach(behavior -> out.add(behavior.evidence())));
        return out;
    }
}
