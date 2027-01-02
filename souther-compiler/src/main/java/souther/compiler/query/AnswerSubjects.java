package souther.compiler.query;

import souther.compiler.inputs.CasesLeft;
import souther.compiler.partition.AnswerDemand;
import souther.compiler.partition.AnswersDemanded;
import souther.compiler.partition.EveryWayOfChoosing;
import souther.compiler.partition.MeasuredInput;
import souther.compiler.partition.StatementsOfAnInput;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * What the values of one dependency's answers are composed over.
 *
 * <p>A position for each value, of the answer's type where a position stands at that, and of one of
 * its cases where it is a union of them. A behavior may answer with an anonymous union —
 * {@code Shipped | NotWritten} — which no parameter names and no position holds, so what there is,
 * is a value of one of its cases, and each of those is a type a position stands at.
 *
 * <p><b>Which case is not this type's to choose, and is not chosen here at all.</b> A way that reads
 * the answer as one of them says which ({@link AnswerDemand.ACase}) and leaves one; a way that says
 * nothing about it leaves every case, because that is what the way states. Narrowed to one here,
 * which case a row stands the dependency in with would follow from something about the cases that is
 * not about the model — and what a row goes on to reach follows from the case.
 *
 * @param types   the type of the answer, or of each case of it where it is a union, in the order
 *                those are enumerated in. The order decides which of several equally good rows a
 *                reader is offered and decides nothing about what is searched
 * @param aUnion  whether it is one
 * @param over    the subject standing for a value of each type it is handed, or null where nothing
 *                could be read for one of them
 */
record AnswerSubjects(List<Type> types, boolean aUnion, Function<List<Type>, Standing> over) {

    /**
     * What values are composed over, and what a statement about them asks of the values.
     *
     * <p>The two beside each other and not one inside the other: a subject is held apart from the
     * reading it was made by, and a statement made over it is turned into demands by that reading.
     */
    record Standing(MeasuredInput subject, StatementsOfAnInput statements) {}

    AnswerSubjects {
        types = List.copyOf(types);
    }

    /** The subject for the whole of the answer, or null where it is a union or nothing could be
     *  read for it. */
    Standing whole() {
        return aUnion ? null : over.apply(types);
    }

    /**
     * Every choice of a type for each value {@code asked} looks for, with the demands left for the
     * values to meet.
     *
     * <p>Candidates and not a choice. What a way states about an answer is what narrows them: a
     * way naming a case leaves that case alone, and a way saying nothing leaves all of them — so a
     * caller holding several is holding what the model left open rather than a question this
     * declined to answer.
     *
     * <p>Every demand on which case an answer is narrows them, and together they leave the cases
     * each of them leaves: a fork leaving {@code Station} or {@code Hospital} and one inside it
     * leaving {@code Station} leave {@code Station}. A case chosen answers all of them, so none of
     * them travels on: passed to a composer working over the case's own type, it would ask for a
     * narrowing of a position the case does not have. A way that asks something else of a union
     * answer — its truth, or a comparison over it — is one nothing here composes for: the demand
     * stays in hand, and no value meets it.
     */
    Feasible against(AnswersDemanded.Asked asked) {
        List<List<Type>> ofEach = new ArrayList<>();
        for (int value = 0; value < asked.many(); value++) {
            ofEach.add(new ArrayList<>(types));
        }
        List<AnswerDemand> rest = new ArrayList<>();
        for (AnswerDemand each : asked.demands()) {
            if (aUnion && each instanceof AnswerDemand.ACase(var of, var _, var steps, CasesLeft to)
                    && steps.isEmpty()) {
                Set<?> left = to.leavesOfASum();
                of.answers().forEach(answer -> ofEach.get(asked.values().get(answer)).removeIf(
                        type -> !(type instanceof Type.Ref(var name) && left.contains(name))));
            } else {
                rest.add(each);
            }
        }
        return new Feasible(EveryWayOfChoosing.inTurn(ofEach),
                new AnswersDemanded.Asked(rest, asked.values()));
    }

    /**
     * What the demands on which case an answer is leave.
     *
     * @param ways each choice of a type for every value looked for
     * @param left what is left for the values to meet, whichever was chosen
     */
    record Feasible(Iterable<List<Type>> ways, AnswersDemanded.Asked left) {}
}
