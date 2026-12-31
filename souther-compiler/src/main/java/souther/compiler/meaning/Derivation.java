package souther.compiler.meaning;

import net.unit8.notation199x.pattern.CodePoints;
import net.unit8.notation199x.pattern.PatternMeaning;

import souther.compiler.check.BoundOperationFacts;
import souther.compiler.check.DeclaredArgument;
import souther.compiler.check.DefaultBoundOperationFacts;
import souther.compiler.check.TheSignOfAnOrder;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.identity.DecidedByTheRest;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.semantics.CaseMapping;
import souther.compiler.semantics.CodePointClass;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.semantics.AnswerAspect;
import souther.compiler.semantics.LawNumber;
import souther.compiler.semantics.LawProposition;
import souther.compiler.semantics.LawSubject;
import souther.compiler.semantics.OperationLaw;
import souther.compiler.semantics.SideAnswered;
import souther.compiler.semantics.TakenAs;
import souther.compiler.types.ACallOfAnOperation;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.ValueName;
import souther.compiler.values.Operand;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * How what a condition states was arrived at: the rule each step applied and what it was applied to.
 *
 * <p>One rule, one kind. A step holds the derivations of its premises and nothing that says what it
 * concludes, because the conclusion is the rule's to compute: an {@code if} states what its arms do
 * under its condition and its denial, whatever its caller expected. So a proposition reaches a reader
 * only through a rule in this set, and a step no rule takes cannot be written.
 *
 * <p>A leaf is a ground of a kind — a value written out, a position of the input, a comparison read
 * as a relation over the input's quantities, a part that was not read — and builds its part from what
 * that ground says. Nothing here takes a proposition and hands it back as derived.
 *
 * <p>What is concluded is the proposition and nothing beside it. Two derivations of one proposition
 * conclude the same thing and are still two derivations, so the proposition is what a reader that
 * counts what a condition states compares, and the derivation is what one that explains it reads.
 */
public sealed interface Derivation {

    /**
     * What this concludes, with every part it could not read named as {@code numbering} says.
     *
     * <p>Premises are concluded in the order they are held, which is the order a reading meets
     * them, so the parts nothing read are numbered as they were met.
     */
    Proposition conclusion(Conclusion numbering);

    /** What this concludes, read at {@code where}, as it is handed to a reader of positions
     *  ({@link Conclusion#atOneValueEach}), for one that puts it together with nothing: its parts
     *  nothing read are numbered apart from those of whatever else is concluded. */
    default Proposition concludes(Optional<ModelOccurrence> where) {
        Conclusion numbering = new Conclusion(where);
        return numbering.atOneValueEach(numbering.of(this));
    }

    /**
     * The steps this one states what one of them states, each where it is taken — the arms of a
     * choice, the value a name stands for, what a body or each application states — or null where
     * this states something of its own.
     *
     * <p>What a law's comparison is read as is asked through these to the comparisons under them:
     * an argument chosen by cases is compared in each case, and every one of those is a comparison
     * the law states. A step that answers null here is taken as stating its own, so one added later
     * that does not say what it answers with is no reading of a law's comparison.
     */
    default List<Derivation> oneOf() {
        return null;
    }

    // The steps a construct of the language takes by its own semantics.

    /** A value read through the name or binding that stands for it: what the value states. */
    record ThroughABinding(Derivation value) implements Derivation {

        public ThroughABinding {
            Objects.requireNonNull(value, "a binding stands for a value");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(value);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(value);
        }
    }

    /**
     * What is stated of an element of a container together with what the operations that kept it
     * stated of it: an element of what was kept is one of those it was handed that met each
     * statement it was kept by.
     */
    record OfWhatWasKept(Derivation ofTheElement, List<Derivation> kept) implements Derivation {

        public OfWhatWasKept {
            Objects.requireNonNull(ofTheElement, "an element has something stated of it");
            kept = List.copyOf(kept);
            if (kept.isEmpty()) {
                throw new IllegalArgumentException("an element was kept by some statement");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> each = new ArrayList<>();
            each.add(numbering.of(ofTheElement));
            kept.forEach(one -> each.add(numbering.of(one)));
            return Proposition.all(each);
        }
    }

    /**
     * What a recursive helper a call names answers, read off its body where the call stands: what
     * {@code inItsBody} states of the walk the body makes ({@link AcrossAWalk}).
     */
    record ARecursionsBody(ValueName.Helper helper, Derivation inItsBody) implements Derivation {

        public ARecursionsBody {
            Objects.requireNonNull(helper, "a call names a helper");
            Objects.requireNonNull(inItsBody, "whose body states something");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(inItsBody);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(inItsBody);
        }
    }

    /**
     * What is read where a name stands for one of the values a container was written with, read once
     * for each of them: on an application the name is that value, so what is stated is what is
     * stated on the application handing it each ({@link Proposition.OnAnApplication}).
     */
    record OnEachValueWrittenOut(List<Derivation> each) implements Derivation {

        public OnEachValueWrittenOut {
            each = List.copyOf(each);
            if (each.isEmpty()) {
                throw new IllegalArgumentException("a name stands for some values");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> stated = new ArrayList<>();
            each.forEach(one -> stated.add(numbering.of(one)));
            return Proposition.onAnApplication(stated);
        }

        @Override
        public List<Derivation> oneOf() {
            return each;
        }
    }

    /**
     * A choice a construct of the model makes, and what it states.
     *
     * <p>What the choice states is the choice's, so this concludes nothing of its own. It says where
     * the construct stands, which is what tells a choice the author of a comparison wrote from one
     * in a value a caller handed in: each arm of the first is a line the author drew, and each arm
     * of the second is one more place the same line was put ({@link WrittenChoice}). Which of those
     * a choice is, is the comparison's question and is asked by whoever reads one
     * ({@link WrittenLines}); the same choice is read under many comparisons.
     *
     * <p>And a law an operation is read by, which chooses as a choice does: what the law joins are
     * the ways the answer comes out, and each is a line where the author applied the operation.
     *
     * @param at     the construct, in the copy of the body it stands in
     * @param choice the step the construct was read as: an {@code if}, a {@code match}, the cases
     *               of an operation or of a size, or an operation's law
     */
    record AChoiceAt(ConstructOccurrence at, Derivation choice) implements Derivation {

        public AChoiceAt {
            Objects.requireNonNull(at, "a choice is made by some construct");
            if (!(choice instanceof IfThenElse || choice instanceof MatchArms
                    || choice instanceof AnOperationsCases || choice instanceof ASizeInCases
                    || choice instanceof ByALaw)) {
                throw new IllegalArgumentException("a choice is an if, a match, the cases of an"
                        + " operation or a size, or a law: " + choice);
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(choice);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(choice);
        }
    }

    /**
     * A comparison a construct of the model writes, read inside what another statement states, and
     * what it states.
     *
     * <p>Concludes what the comparison does. It says which comparison the relations under it are
     * the relations of: one a reading met inside a value — the condition of an {@code if} a caller
     * handed in, a guard of an earlier call whose answer this one was given — states its own
     * relation, and a place where that relation turns the statement round is no place the
     * statement's own comparison was written at ({@link WrittenLines}). The comparison a reading
     * was asked of has none of these above its own relation.
     *
     * @param at the comparison, in the copy of the body it stands in
     */
    record AComparisonAt(ConstructOccurrence at, Derivation read) implements Derivation {

        public AComparisonAt {
            Objects.requireNonNull(at, "a comparison is some construct");
            Objects.requireNonNull(read, "and is read as something");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(read);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(read);
        }
    }

    /**
     * A comparison read as another one that holds exactly where it does, and what that one states:
     * a comparison of a rounded number as one of the number before rounding, of a quotient as one
     * of the dividend and the divisor.
     *
     * <p>Concludes what the other comparison does. The sides that comparison is read off are no
     * sides the source wrote, and its line can stand where the written comparison has a point
     * beside its own: {@code Rational.toInt(DOWN, x / 2) > 100} is {@code x / 2 >= 101}, whose
     * value holds where the written line's value does not. So its relations face nothing written,
     * and each claims what it draws ({@link WrittenLines}).
     */
    record Restated(Derivation read) implements Derivation {

        public Restated {
            Objects.requireNonNull(read, "a comparison is read as another");
        }

        /** What {@code how} was read by, past every comparison it was read as and the names it
         *  was read through ({@link ReadThrough}). */
        public static Derivation through(Derivation how) {
            Derivation out = readOff(how);
            while (out instanceof Restated(var inner)) {
                out = readOff(inner);
            }
            return out;
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(read);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(read);
        }
    }

    /**
     * A comparison read through an operation that answers nothing on some rows, and what it states
     * where the operation answers ({@link Proposition.WhereItAnswers}): a quotient's comparison
     * states something only where the divisor is not nought, since a run divides by nought
     * nowhere and stops there.
     *
     * @param answers where the operation answers
     * @param read    what the comparison states there
     */
    record WhereItAnswers(Derivation answers, Derivation read) implements Derivation {

        public WhereItAnswers {
            Objects.requireNonNull(answers, "an operation answers somewhere");
            Objects.requireNonNull(read, "and the comparison states something there");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.whereItAnswers(numbering.of(answers), numbering.of(read));
        }
    }

    /**
     * Where what {@code of} states answers at all, which every row answers: where each operation
     * it is read through answers ({@link Proposition#whereItAnswersAtAll}), and everywhere where none of
     * them may answer nothing.
     *
     * <p>For a number made of statements — how many of them hold — which is a number only where
     * every one of them answered, and is compared where that is said of the comparison.
     */
    record WhereItIsAnswered(Derivation of) implements Derivation {

        public WhereItIsAnswered {
            Objects.requireNonNull(of, "something is answered somewhere");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition answers = Proposition.whereItAnswersAtAll(numbering.of(of));
            return answers == null ? new Proposition.Always(true) : answers;
        }
    }

    /** An {@code if}: its arm under its condition, and its other arm under the denial of it — or
     *  what both state, where they state one thing. */
    record IfThenElse(Derivation condition, Derivation then, Derivation otherwise)
            implements Derivation {

        public IfThenElse {
            Objects.requireNonNull(condition, "an if is decided by a condition");
            Objects.requireNonNull(then, "an if has an arm for its condition");
            Objects.requireNonNull(otherwise, "an if has an arm for its denial");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return joined(numbering.of(condition), numbering.of(then), numbering.of(otherwise));
        }

        /** What an if states, given what its condition and its two arms state. */
        static Proposition joined(Proposition cond, Proposition yes, Proposition no) {
            // The condition is worked out before either arm, so where it stops the if does.
            if (yes.spelling().equals(no.spelling()) && Proposition.firstStopIn(yes) == null) {
                return Proposition.afterIt(cond, yes);
            }
            return Proposition.afterIt(cond, Proposition.any(List.of(
                    Proposition.all(List.of(cond, yes)),
                    Proposition.all(List.of(cond.denied(), no)))));
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(then, otherwise);
        }
    }

    /**
     * A {@code match}: an arm is taken where it selects the value and no arm before it does, and
     * what is stated is what the arm taken states.
     *
     * <p>Some arm is taken whatever the value. A match covers its scrutinee, a choice between
     * constructing and not covers both, and the cases the library defines an operation or a size
     * in cover everything the operation is given.
     */
    record MatchArms(List<Arm> arms) implements Derivation {

        public MatchArms {
            if (arms == null || arms.isEmpty()) {
                throw new IllegalArgumentException("a match has an arm");
            }
            arms = List.copyOf(arms);
        }

        /**
         * One arm: whether it selects the value, and what it states once taken.
         *
         * @param aboutTheEntry whether the arm states something of the value of the entry that
         *                      selecting it picked out, so that what it states holds of that entry
         *                      and not of some other
         */
        public record Arm(Derivation selects, Derivation states, boolean aboutTheEntry) {

            public Arm {
                Objects.requireNonNull(selects, "an arm selects some values");
                Objects.requireNonNull(states, "an arm states something");
            }

            public Arm(Derivation selects, Derivation states) {
                this(selects, states, false);
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> selecting = new ArrayList<>(arms.size());
            List<Proposition> stating = new ArrayList<>(arms.size());
            for (Arm arm : arms) {
                selecting.add(numbering.of(arm.selects()));
                stating.add(numbering.of(arm.states()));
            }
            // Some arm is always taken, so where every arm states one thing that is what is
            // stated, whichever arm selects. Not where an arm's statement is about the entry it
            // picked out, which is a different entry under each arm.
            Proposition first = stating.getFirst();
            if (stating.stream().allMatch(each -> each.spelling().equals(first.spelling()))
                    && arms.stream().noneMatch(Arm::aboutTheEntry)
                    && Proposition.firstStopIn(first) == null) {
                return afterWhatIsSelected(selecting, first);
            }
            List<Proposition> taken = new ArrayList<>();
            List<Proposition> before = new ArrayList<>();
            for (int i = 0; i < arms.size(); i++) {
                Arm arm = arms.get(i);
                Proposition selects = selecting.get(i);
                List<Proposition> arrives = new ArrayList<>(noArmBefore(before, selects));
                Proposition states = stating.get(i);
                // The entry an arm picks out is the one its statement is about: the statement
                // sits inside the quantifier that selected it, where its subjects under the
                // container's elements are that entry's. A statement that picks out another entry
                // of the same container is about two of them, which inside one quantifier would
                // be one subject; it is read of neither, as the two written in one comparison are.
                if (arm.aboutTheEntry() && selects instanceof Proposition.Some(
                        DecisionSubject container, Proposition ofTheEntry, boolean holds, var _)
                        && holds) {
                    arrives.add(numbering.theEntryMeeting(container,
                            Proposition.all(List.of(ofTheEntry, states))));
                } else {
                    arrives.add(selects);
                    arrives.add(states);
                }
                taken.add(Proposition.all(arrives));
                before.add(selects);
            }
            return afterWhatIsSelected(selecting, Proposition.any(taken));
        }

        @Override
        public List<Derivation> oneOf() {
            return statesOf(arms);
        }

        /** What each of {@code arms} states once taken. */
        static List<Derivation> statesOf(List<Arm> arms) {
            List<Derivation> out = new ArrayList<>(arms.size());
            arms.forEach(arm -> out.add(arm.states()));
            return out;
        }
    }

    /**
     * An arm of a {@code match} entered, or a case of the definition the library writes an
     * operation in: it selects the value, and no arm written before it does.
     *
     * @param before whether each arm written before it selects the value, in the order they are
     *               written
     */
    record AnArmTaken(List<Derivation> before, Derivation selects) implements Derivation {

        public AnArmTaken {
            before = List.copyOf(before);
            Objects.requireNonNull(selects, "an arm selects some values");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return taken(before.stream().map(numbering::of).toList(), numbering.of(selects));
        }
    }

    /**
     * Where an arm selecting {@code selects} is taken, the arms written before it selecting
     * {@code before}: it selects the value, and none of them does.
     */
    static Proposition taken(List<Proposition> before, Proposition selects) {
        List<Proposition> arrives = new ArrayList<>(noArmBefore(before, selects));
        arrives.add(selects);
        List<Proposition> selecting = new ArrayList<>(before);
        selecting.add(selects);
        return afterWhatIsSelected(selecting, Proposition.all(arrives));
    }

    /**
     * {@code stated}, read only where what each of {@code selecting} selects off answers. The value
     * a match selects by is worked out before any arm, so where it stops the match does — whichever
     * arm would have been taken, and whether or not an arm before it is apart from it.
     */
    private static Proposition afterWhatIsSelected(List<Proposition> selecting,
                                                   Proposition stated) {
        Proposition out = stated;
        for (Proposition each : selecting) {
            out = Proposition.afterIt(each, out);
        }
        return out;
    }

    /**
     * That none of the arms written before one selecting {@code selects} selects the value, as the
     * parts a value arriving at that arm meets: each of them denied, but an arm selecting cases of
     * the same subject that share none with the cases {@code selects} leaves, which every value it
     * selects is already outside.
     *
     * <p>A match over the cases of a sum, one case an arm, is then each arm's case and nothing
     * besides, rather than its case beside the denial of every case before it.
     */
    private static List<Proposition> noArmBefore(List<Proposition> before, Proposition selects) {
        List<Proposition> out = new ArrayList<>();
        for (Proposition each : before) {
            if (!apart(each, selects)) {
                out.add(each.denied());
            }
        }
        return out;
    }

    /**
     * Whether no value both {@code one} and {@code other} select can be: by the cases of one
     * subject each holds it to, or by where each puts one number against nought — {@code x < 0}
     * and {@code x == 0} are never both met, as the cases of a comparison the library writes are
     * not. The arm before is then no arm the second could have been taken in place of, and its
     * denial says nothing the second does not.
     */
    private static boolean apart(Proposition one, Proposition other) {
        if (one instanceof Proposition.InCases(
                DecisionSubject of, CasesLeft cases, boolean holds, Spelling _)) {
            return holds && other instanceof Proposition.InCases(
                    DecisionSubject same, CasesLeft chosen, boolean chosenHolds, Spelling _)
                    && chosenHolds && of.equals(same) && cases.meet(chosen) == null;
        }
        return one instanceof Proposition.Compared(
                Relation.Affine(LinearForm<Quantity> form, Rel rel), boolean holds, Spelling _,
                var _)
                && other instanceof Proposition.Compared(
                        Relation.Affine(LinearForm<Quantity> otherForm, Rel otherRel),
                        boolean otherHolds, Spelling _, var _)
                && apart(form, rel.whenHolding(holds), otherForm,
                        otherRel.whenHolding(otherHolds));
    }

    /** Whether {@code form rel 0} and {@code otherForm otherRel 0} are met on no sign the one
     *  number they are both of may have, where they are of one number at any scale, either way
     *  round. */
    private static boolean apart(LinearForm<Quantity> form, Rel rel, LinearForm<Quantity> otherForm,
                                 Rel otherRel) {
        ExactRatio scale = otherForm.multipleOf(form);
        if (scale == null) {
            return false;
        }
        Rel against = otherRel.scaledBySign(scale.signum());
        for (int sign = -1; sign <= 1; sign++) {
            if (rel.holds(sign) && against.holds(sign)) {
                return false;
            }
        }
        return true;
    }

    /**
     * An attempt that built its value: every clause of the invariant it checks held where it was
     * given what the attempt hands it.
     *
     * @param clauses whether each clause holds, in the order a construction checks them
     */
    record ItWasBuilt(List<Derivation> clauses) implements Derivation {

        public ItWasBuilt {
            clauses = List.copyOf(clauses);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.all(clauses.stream().map(numbering::of).toList());
        }
    }

    /**
     * An attempt that departed by one of its departures: the first clause of the invariant not to
     * hold is one the departure answers. A clause is checked only where every clause before it held,
     * so the departure is taken where, for some clause it answers, every clause before that one holds
     * and that one does not.
     *
     * @param clauses  whether each clause holds, in the order a construction checks them
     * @param answers  whether the departure answers each clause, beside it in {@code clauses}
     */
    record ItDeparted(List<Derivation> clauses, List<Boolean> answers) implements Derivation {

        public ItDeparted {
            clauses = List.copyOf(clauses);
            answers = List.copyOf(answers);
            if (clauses.size() != answers.size()) {
                throw new IllegalArgumentException("a departure answers each clause or does not");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> holds = clauses.stream().map(numbering::of).toList();
            List<Proposition> firstFailing = new ArrayList<>();
            for (int i = 0; i < holds.size(); i++) {
                if (answers.get(i)) {
                    List<Proposition> taken = new ArrayList<>(holds.subList(0, i));
                    taken.add(holds.get(i).denied());
                    firstFailing.add(Proposition.all(taken));
                }
            }
            return Proposition.any(firstFailing);
        }
    }

    /**
     * Arms a run takes one of: an arm holds where it is reached and what it answers holds there. The
     * arms exclude each other, each written with every arm before it, so no arm is reached where
     * another is.
     */
    record OneOfItsArms(List<MatchArms.Arm> arms) implements Derivation {

        public OneOfItsArms {
            if (arms == null || arms.isEmpty()) {
                throw new IllegalArgumentException("a value chosen by arms has an arm");
            }
            arms = List.copyOf(arms);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> taken = new ArrayList<>();
            for (MatchArms.Arm arm : arms) {
                taken.add(Proposition.all(List.of(numbering.of(arm.selects()),
                        numbering.of(arm.states()))));
            }
            return Proposition.any(taken);
        }

        @Override
        public List<Derivation> oneOf() {
            return MatchArms.statesOf(arms);
        }
    }

    /**
     * A comparison of a value chosen by cases: the choice, with the comparison of what each case
     * answers in that case's place. A value is what the case taken answers, so a comparison of it
     * holds exactly where the comparison of that answer does.
     */
    record AComparisonOfAChoice(Derivation byItsCases) implements Derivation {

        public AComparisonOfAChoice {
            Objects.requireNonNull(byItsCases, "a choice is made by its cases");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(byItsCases);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(byItsCases);
        }
    }

    /**
     * A comparison read once over the totals of the elements a way keeps
     * ({@link Quantity.TheKeptTotal}), stated for one way: what it states with each total given as
     * that way makes it.
     *
     * <p>The reading is one however many ways there are; what a way adds is the elements it keeps.
     * The total is the sum of their forms, the count is how many of the elements it is over there
     * are, and the statement is {@link GivenTotals#in} of the reading, which a reading that makes
     * this has already found the reading to be made of ({@link GivenTotals#canBeGiven}). A reading
     * that is that holds no part nothing read and no carried value, so what it concludes does not
     * turn on how parts are numbered or on what a walk carried.
     *
     * @param reading the comparison, read over the stand-ins
     * @param sum     the stand-in for the total
     * @param there   the forms of the elements this way keeps, whose sum the total is
     * @param count   the stand-in for how many this way keeps, where the reading met a count
     * @param kept    how many of the elements the count is over this way keeps
     * @param fixed   whether a total that cannot be held is the same whatever the input
     */
    record WithTheTotalsOfAWay(Derivation reading, Quantity.TheKeptTotal sum,
                               List<LinearForm<Quantity>> there,
                               Optional<Quantity.TheKeptTotal> count, long kept, boolean fixed)
            implements Derivation {

        public WithTheTotalsOfAWay {
            Objects.requireNonNull(reading, "a way states what a reading does");
            Objects.requireNonNull(sum, "a way keeps a total");
            there = List.copyOf(there);
            Objects.requireNonNull(count, "a way keeps a count or none");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return stated(numbering::unread, numbering.of(reading), sum, there, count, kept,
                    fixed);
        }

        /**
         * What {@code reading} states of a way that keeps the elements whose forms are
         * {@code there}, {@code kept} of those the count is over: each total given as the way
         * makes it, or the part nothing read {@code stops} makes of it where a number of the way
         * cannot be held.
         */
        static Proposition stated(Function<Stopped, Proposition.Unread> stops,
                                  Proposition reading, Quantity.TheKeptTotal sum,
                                  List<LinearForm<Quantity>> there,
                                  Optional<Quantity.TheKeptTotal> count, long kept,
                                  boolean fixed) {
            LinearForm<Quantity> total;
            switch (FormsReadApart.sum(there)) {
                case ExactAnswer.Held<LinearForm<Quantity>>(var held) -> total = held;
                case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> {
                    return stops.apply(Conclusion.numberNotHeld(why, fixed));
                }
            }
            Map<Quantity, LinearForm<Quantity>> totals = new HashMap<>();
            totals.put(sum, total);
            count.ifPresent(each -> totals.put(each, LinearForm.constant(ExactRatio.of(kept))));
            return switch (GivenTotals.in(reading, totals)) {
                case ExactAnswer.Held<Proposition>(var given) -> given;
                case ExactAnswer.Unheld<Proposition>(var why) ->
                        stops.apply(Conclusion.numberNotHeld(why, false));
            };
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(reading);
        }
    }

    /**
     * What a comparison over the ways its elements are kept states, concluded as how it is written
     * out ({@link Proposition.OfTheWays}): the conditions that decide the ways and the reading
     * every way is given its totals in are concluded now, and the cases are written out where a
     * reader asks for them.
     *
     * <p>Held as what the ways are and what states each. Where the ways are few the derivation of
     * every way is {@link #written}. Past that nothing holds it: the cases of the statement are
     * written out from what {@link Conclusion} concluded of the conditions and the reading, where a
     * reader of the statement asks for them.
     *
     * @param kept       which truths keep which elements, and so which ways there are
     * @param conditions what decides each truth that decides a way, each read once
     * @param reading    the comparison, read over the totals
     * @param forms      what the elements of the total come to as forms, in the order they are
     *                   written
     * @param sum        the stand-in for how much the elements a way keeps come to
     * @param count      the stand-in for how many a way keeps, where the reading met a count
     * @param counted    how many elements the count is over, which follow those of the total
     * @param madeAt     the construct of the model a truth is, where some source wrote it
     * @param fixed      whether a number that cannot be held is the same whatever the input
     * @param written    the ways, decided in turn, each leaf given its totals, where they are few
     *                   enough to be concluded written out. Made when this is made, whatever is
     *                   handed in, and not where it is asked: a step is told apart by the step it
     *                   is, so whoever goes into this goes into the one derivation
     */
    record WaysWrittenWhenAsked(KeptWays kept, Map<Integer, Derivation> conditions,
                                Derivation reading, List<LinearForm<Quantity>> forms,
                                Quantity.TheKeptTotal sum, Optional<Quantity.TheKeptTotal> count,
                                int counted, Map<Integer, ConstructOccurrence> madeAt,
                                boolean fixed, @DecidedByTheRest Optional<StepMade> written)
            implements Derivation {

        public WaysWrittenWhenAsked(KeptWays kept, Map<Integer, Derivation> conditions,
                                    Derivation reading, List<LinearForm<Quantity>> forms,
                                    Quantity.TheKeptTotal sum,
                                    Optional<Quantity.TheKeptTotal> count, int counted,
                                    Map<Integer, ConstructOccurrence> madeAt, boolean fixed) {
            this(kept, conditions, reading, forms, sum, count, counted, madeAt, fixed,
                    Optional.empty());
        }

        public WaysWrittenWhenAsked {
            Objects.requireNonNull(kept, "the ways are of some elements");
            conditions = Map.copyOf(conditions);
            Objects.requireNonNull(reading, "the ways are given their totals in a reading");
            forms = List.copyOf(forms);
            Objects.requireNonNull(sum, "the ways keep a total");
            Objects.requireNonNull(count, "the ways keep a count or none");
            madeAt = Map.copyOf(madeAt);
            written = Conclusion.writtenAtOnce(kept)
                    ? Optional.of(new StepMade(everyWay(kept, conditions, reading, forms, sum,
                            count, counted, madeAt, fixed)))
                    : Optional.empty();
        }

        private static Derivation everyWay(KeptWays kept, Map<Integer, Derivation> conditions,
                                           Derivation reading, List<LinearForm<Quantity>> forms,
                                           Quantity.TheKeptTotal sum,
                                           Optional<Quantity.TheKeptTotal> count, int counted,
                                           Map<Integer, ConstructOccurrence> madeAt,
                                           boolean fixed) {
            return new AComparisonOfAChoice(kept.made(new KeptWays.Making<Derivation>() {
                @Override
                public Derivation split(int truth, Derivation where, Derivation otherwise) {
                    Derivation choice = new IfThenElse(conditions.get(truth), where, otherwise);
                    ConstructOccurrence at = madeAt.get(truth);
                    return at == null ? choice : new AChoiceAt(at, choice);
                }

                @Override
                public Derivation leaf(Boolean[] decided) {
                    return new WithTheTotalsOfAWay(reading, sum, kept.thereOf(forms, decided),
                            count, kept.countThere(forms.size(), counted, decided), fixed);
                }
            }, kept.undecided()));
        }

        /**
         * Each way handed to {@code at}: where the way is taken — {@code reached}, and what
         * decides each truth it is split on holding or not as the way has it — and the forms of
         * the elements it keeps, whose sum its total is.
         *
         * <p>A run taking a way works out that way's total and no other's, so what is said of a
         * way is said where it is taken. Where it is taken is worked out when {@code at} asks for
         * it, by {@code concluding}, which concluded {@code reached} as well: the two are put
         * together, and a number of a part nothing read is of one part in both.
         */
        public void forEachWay(Conclusion concluding, Proposition reached,
                               BiConsumer<Supplier<Proposition>, List<LinearForm<Quantity>>> at) {
            kept.made(new KeptWays.Making<Void>() {
                @Override
                public Void split(int truth, Void where, Void otherwise) {
                    return null;
                }

                @Override
                public Void leaf(Boolean[] decided) {
                    Boolean[] way = decided.clone();
                    at.accept(() -> takenWhere(concluding, reached, way),
                            kept.thereOf(forms, decided));
                    return null;
                }
            }, kept.undecided());
        }

        /** Where the way {@code decided} is taken: {@code reached}, and what decides each truth
         *  it is split on holding or not as it has it. */
        private Proposition takenWhere(Conclusion concluding, Proposition reached,
                                       Boolean[] decided) {
            List<Proposition> taken = new ArrayList<>();
            taken.add(reached);
            for (int truth = 0; truth < decided.length; truth++) {
                Derivation condition = conditions.get(truth);
                if (decided[truth] == null || condition == null) {
                    continue;
                }
                Proposition holds = concluding.meaningOf(condition).states();
                taken.add(decided[truth] ? holds : holds.denied());
            }
            return Proposition.all(taken);
        }

        /**
         * The steps this is made of, for a reader that walks every step: the ways where there are
         * few, and where there are many what every way shares — the conditions that decide them and
         * the reading each is given its totals in.
         *
         * <p>A way adds only which elements it keeps, so a walk down every way meets the one
         * reading once for each of them. Walked once, a stop in the reading is found under the
         * conditions that stand above this and not under the choice of a way, so it is found for
         * more rows than reach it, which a stop is allowed to be.
         */
        public List<Derivation> premises() {
            return written.map(made -> List.of(made.step())).orElseGet(this::madeOf);
        }

        /**
         * What the ways are written out of, whether or not they are written: the conditions that
         * decide them and the reading each is given its totals in. A part these do not state is
         * one the totals made, and so one these ways made.
         */
        List<Derivation> madeOf() {
            List<Derivation> shared = new ArrayList<>(new TreeMap<>(conditions).values());
            shared.add(reading);
            return Collections.unmodifiableList(shared);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.overTheWays(this);
        }

        /** The reading, which is what every way states, given the totals the way makes. */
        @Override
        public List<Derivation> oneOf() {
            return List.of(reading);
        }
    }

    /**
     * The cases the library writes {@code operation}'s definition in: a case is taken where its
     * arguments stand as it says and none before it, and what is stated is what the case taken
     * states. The library's cases cover everything the operation can be given, which is what makes
     * the choice between them the operation.
     *
     * <p>One arm for each case the library defines the operation by, in its order, so a choice
     * the definition does not make is refused where it is made.
     */
    record AnOperationsCases(ValueName.Stdlib operation, List<MatchArms.Arm> cases)
            implements Derivation {

        public AnOperationsCases {
            Objects.requireNonNull(operation, "cases are an operation's");
            if (cases == null || cases.isEmpty()) {
                throw new IllegalArgumentException("an operation defined by cases has a case");
            }
            cases = List.copyOf(cases);
            int defined = DefaultBoundOperationFacts.get().isDefinedByCases(operation).size();
            // The cases a move of a date by months is read in are the calendar's and not the
            // library's, and which they are turns on the months the move is by.
            if (defined != cases.size()
                    && DefaultBoundOperationFacts.get().movesADateByMonths(operation) == null) {
                throw new IllegalArgumentException(operation + " is defined in " + defined
                        + " cases and is read in " + cases.size());
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new MatchArms(cases).conclusion(numbering);
        }

        @Override
        public List<Derivation> oneOf() {
            return MatchArms.statesOf(cases);
        }
    }

    /**
     * How many {@code operation} answers holds, by the cases its law says it in: a case is taken
     * where its arguments stand as it says and none before it, and what is stated is what is read
     * with the answer holding as many as that case says.
     *
     * <p>The law is the one the library settles the operation's size by, and each arm is taken
     * under a reading of its case ({@link ByALaw#readsTheLaw}) of {@code call}, one for each
     * case, in its order.
     */
    record ASizeInCases(TheCall call, List<MatchArms.Arm> cases) implements Derivation {

        public ASizeInCases {
            Objects.requireNonNull(call, "a size is of what a call of an operation answers");
            cases = List.copyOf(cases);
            if (!(settled(call.operation(), OperationLaw.Observed.SIZE)
                    instanceof OperationLaw.Size<DeclaredArgument> law)
                    || law.cases().size() != cases.size()) {
                throw new IllegalArgumentException("how many " + call.operation()
                        + " answers is read in " + cases.size() + " cases, and no law says it in"
                        + " those");
            }
            for (int i = 0; i < cases.size(); i++) {
                if (!ByALaw.readsTheLaw(law.cases().get(i).where(), cases.get(i).selects(),
                        call)) {
                    throw new IllegalArgumentException(cases.get(i).selects() + " is no reading"
                            + " of case " + (i + 1) + " of how many " + call.operation()
                            + " answers: " + law.cases().get(i).where());
                }
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new MatchArms(cases).conclusion(numbering);
        }

        @Override
        public List<Derivation> oneOf() {
            return MatchArms.statesOf(cases);
        }
    }

    /**
     * The law the library settles {@code observed} of what {@code operation} answers by, or null
     * where none settles it: a law a step of a reading names is taken from here and from nowhere
     * else.
     */
    private static OperationLaw<DeclaredArgument> settled(ValueName.Stdlib operation,
                                                          OperationLaw.Observed observed) {
        return DefaultBoundOperationFacts.get().settled(operation, observed)
                instanceof BoundOperationFacts.Settled.ByALaw(
                        OperationLaw<DeclaredArgument> law, var _) ? law : null;
    }

    /**
     * A truth held against a truth the source settles: {@code x == true} holding is {@code x}
     * holding, and {@code x == false} holding is {@code x} not holding.
     */
    record HeldAgainstAWrittenTruth(Derivation truth, boolean held) implements Derivation {

        public HeldAgainstAWrittenTruth {
            Objects.requireNonNull(truth, "a truth is held against one written out");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition stated = numbering.of(truth);
            return held ? stated : stated.denied();
        }
    }

    /** A denial: what is under it, the other way round where it denies. */
    record UnderADenial(Derivation part, boolean denies) implements Derivation {

        public UnderADenial {
            Objects.requireNonNull(part, "a denial is of something");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition under = numbering.of(part);
            return denies ? under.denied() : under;
        }
    }

    /** Two truths joined by a connective, coming out true. */
    record Joined(ConditionJoin how, Derivation left, Derivation right) implements Derivation {

        public Joined {
            Objects.requireNonNull(how, "a join is one of two");
            Objects.requireNonNull(left, "a join has a left half");
            Objects.requireNonNull(right, "a join has a right half");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition first = numbering.of(left);
            List<Proposition> parts = List.of(first, numbering.of(right));
            // The left half is worked out first, so where it stops the join does; the right is
            // worked out only where the left leaves it open, which is where its own stops count.
            return Proposition.afterIt(first,
                    how == ConditionJoin.BOTH ? Proposition.all(parts) : Proposition.any(parts));
        }
    }

    /**
     * A size held against a number that parts nought from every size above it: whether the container
     * holds anything, or the denial of that where the comparison holds of an empty one.
     */
    record AnEmptinessCheck(Derivation holdsSomething, boolean emptyWhereItHolds)
            implements Derivation {

        public AnEmptinessCheck {
            Objects.requireNonNull(holdsSomething, "an emptiness check asks whether a container"
                    + " holds anything");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition some = numbering.of(holdsSomething);
            return emptyWhereItHolds ? some.denied() : some;
        }
    }

    // The steps a law the library declares licenses.

    /**
     * Where the arguments of one call of {@code operation} stand: the position of the input each
     * argument a law names stands at, for those that stand at one. An argument that stands at none
     * is an expression, and is not in the map.
     *
     * <p>What a reading of a law is held to. A law names its arguments, and a reading of it says
     * where each of them is read off; a reading that has one standing at another argument's
     * position, or at the position of an argument of some other call, says something of a call
     * that was not made.
     */
    record TheCall(ValueName.Stdlib operation, Map<DeclaredArgument, TermPath> standingAt) {

        public TheCall {
            Objects.requireNonNull(operation, "a call is of an operation");
            standingAt = Map.copyOf(standingAt);
        }
    }

    /**
     * An operation whose answer comes out on {@code aspect}'s holding side exactly where its law
     * says of the arguments, read as {@code ofTheArguments}.
     *
     * <p>The law is the one the library settles that side by, taken from the settlement and never
     * handed in. What the reading concludes is the law's to compute: each step of it holds the
     * part of the law it reads ({@link ALawPart}) and works its conclusion out from that part and
     * from what the arguments were read as — a connective joins as the law joins, a side is denied
     * where the law denies it, a comparison is the law's own form over the numbers the arguments
     * were read as. So a reading is held to be of the law part for part, at every step: a step
     * holding a part of another law, or the right part at the wrong place, is refused where it is
     * made, and no step hands in a relation, a polarity or a container of its own.
     *
     * <p>And it is held to the call, in two things that are each their own obligation. Which
     * argument a step is of: where an argument stands is what {@code call} says, and a step that
     * reads a position for one — the container some element is of, the subject a side is observed
     * of — reads exactly the position the argument stands at, the position of an element of it or
     * of the key one is filed under where the law says so. And what is read of it: a side observed
     * is that side observed, and a number the law names is the number of its own kind — the
     * argument's own number, how many it holds, how many different values its elements come to,
     * how many meet a statement, what a number of each adds up to — so that one kind of an
     * argument's number is never taken for another of the same position. How an argument that
     * stands at no position is read, and what a closure states of an element, are the reading
     * rules' own and are held to nothing here.
     */
    record ByALaw(TheCall call, AnswerAspect aspect, Derivation ofTheArguments)
            implements Derivation {

        public ByALaw {
            Objects.requireNonNull(call, "a law is of a call of an operation");
            Objects.requireNonNull(aspect, "a law is about one side of what it answers");
            Objects.requireNonNull(ofTheArguments, "and comes to something of its arguments");
            if (!(settled(call.operation(), OperationLaw.Observed.of(aspect))
                    instanceof OperationLaw.Observation<DeclaredArgument> law)) {
                throw new IllegalArgumentException(call.operation() + " settles no side "
                        + aspect + " of its answer by a law");
            }
            if (!readsTheLaw(law.equivalentTo(), ofTheArguments, call)) {
                throw new IllegalArgumentException(ofTheArguments + " is no reading of what the"
                        + " law of " + call.operation() + " states of " + call.standingAt()
                        + ": " + law.equivalentTo());
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(ofTheArguments);
        }

        /**
         * Whether {@code read} is a reading of {@code law}, part for part: a step holding the very
         * part at each place, with the steps under it readings of that part's own parts — or a
         * place the reading stopped at, which is said rather than read. Each position a step reads
         * for an argument is the one {@code call} has that argument at.
         */
        static boolean readsTheLaw(LawProposition<DeclaredArgument> law, Derivation read,
                                   TheCall call) {
            return new Standing(call, Set.of()).reads(law, read);
        }

        /**
         * A call and the containers a reading is inside the written-out values of: the elements of
         * those are values, and stand at no position of the input.
         */
        private record Standing(TheCall call, Set<DeclaredArgument> writtenOut) {

            /** Whether {@code answers} says only where counts are numbers: each statement counted
             *  answering, and those together. */
            private static boolean onlyWhereCountsAnswer(Derivation answers) {
                return switch (answers) {
                    case WhereItIsAnswered _ -> true;
                    case Joined(ConditionJoin how, Derivation left, Derivation right) ->
                            how == ConditionJoin.BOTH && onlyWhereCountsAnswer(left)
                                    && onlyWhereCountsAnswer(right);
                    default -> false;
                };
            }

            // Each of these asks which rule made the step, past the names it was read through.
            boolean reads(LawProposition<DeclaredArgument> law, Derivation step) {
                Derivation read = readOff(step);
                if (read instanceof Stopped) {
                    return true;
                }
                // What the operations that kept the element state of it is no part of the law.
                if (read instanceof OfWhatWasKept(Derivation ofTheElement, var _)) {
                    return reads(law, ofTheElement);
                }
                // And what a map filed from a list adds to the element each entry is.
                if (read instanceof OfTheLastToHoldItsValue(Derivation ofTheElement, var _,
                        var _)) {
                    return reads(law, ofTheElement);
                }
                // And where each count it compares is a number: that every statement counted
                // answers is said of the elements counted, and is no part of the law.
                if (read instanceof WhereItAnswers(Derivation answers, Derivation stated)
                        && onlyWhereCountsAnswer(answers)) {
                    return reads(law, stated);
                }
                return switch (law) {
                    case LawProposition.Always<DeclaredArgument> _ ->
                            read instanceof ALawSettles(var part) && part.equals(law);
                    case LawProposition.All<DeclaredArgument>(var parts) ->
                            joins(law, parts, read);
                    case LawProposition.Any<DeclaredArgument>(var parts) ->
                            joins(law, parts, read);
                    case LawProposition.Observed<DeclaredArgument> observed ->
                            read instanceof OnTheSideALawNames(var part, Derivation seen)
                                    && part.equals(law) && observes(observed, seen);
                    case LawProposition.Same<DeclaredArgument> same -> isTheSame(same, read);
                    case LawProposition.Inside<DeclaredArgument> inside ->
                            read instanceof TheStringsInside(var part, var inner, var outer)
                                    && part.equals(law) && standsAsAString(inside.inner(), inner)
                                    && standsAsAString(inside.outer(), outer);
                    case LawProposition.SomeElement<DeclaredArgument> some ->
                            read instanceof ALawQuantifies(var part, Derivation meeting)
                                    && part.equals(law) && meets(some, meeting);
                    case LawProposition.Compared<DeclaredArgument> compared ->
                            compares(compared, read);
                };
            }

            /**
             * Whether {@code read} joins a reading of each of {@code parts}, in order, as
             * {@code law} joins them — or, for an "or", of each part it did not leave out for
             * implying another ({@link ALawJoinsWithoutWhatImpliesAnother}, which holds what was
             * left out to that).
             */
            private boolean joins(LawProposition<DeclaredArgument> law,
                                  List<LawProposition<DeclaredArgument>> parts, Derivation read) {
                if (read instanceof ALawJoinsWithoutWhatImpliesAnother(var part, var each)) {
                    if (!part.equals(law)) {
                        return false;
                    }
                    for (int i = 0; i < parts.size(); i++) {
                        if (each.get(i) instanceof ALawJoinsWithoutWhatImpliesAnother.Disjunct
                                .Read(Derivation one) && !reads(parts.get(i), one)) {
                            return false;
                        }
                    }
                    return true;
                }
                if (!(read instanceof ALawJoins(var part, List<Derivation> joined))
                        || !part.equals(law) || joined.size() != parts.size()) {
                    return false;
                }
                for (int i = 0; i < parts.size(); i++) {
                    if (!reads(parts.get(i), joined.get(i))) {
                        return false;
                    }
                }
                return true;
            }

            /**
             * Whether {@code read} is some element meeting a reading of what {@code some} says it
             * meets: of the element standing at the container's element, or of each value the
             * container was written with — or a step that states what one of the steps under it
             * states, a container chosen by cases or answered through a body, every one of which
             * is some element meeting it in its turn.
             */
            private boolean meets(LawProposition.SomeElement<DeclaredArgument> some,
                                  Derivation step) {
                Derivation read = readOff(step);
                return switch (read) {
                    case Stopped _ -> true;
                    // What a row is asked is what the law says; the lines drawn on the elements
                    // are no part of it.
                    case LinesWithoutRows(var _, Derivation asked) -> meets(some, asked);
                    // What the container holding something was read as is a reading of what made
                    // the container, held to that call where it was made.
                    case EveryElementMeetsIt(var part, Derivation ofTheElement, var _, var _) ->
                            part.equals(some) && reads(some.ofTheElement(), ofTheElement);
                    case SomeElementMeeting(DecisionSubject container, Derivation ofTheElement,
                                            boolean holds, var _, var _) ->
                            holds && standsAt(some.container(), container)
                                    && reads(some.ofTheElement(), ofTheElement);
                    // The elements of the lists of an outer list put end to end, which stand at no
                    // one position: what is read is that the key occurs among them.
                    // Counted for the value the call has at the argument the key is asked to be.
                    case SomeElementEqualToAKey(var occurrences, var _) -> some.holds()
                            && some.ofTheElement() instanceof LawProposition.Same<
                                    DeclaredArgument>(var one, var asked, var alike)
                            && alike && one instanceof LawSubject.KeyOf<DeclaredArgument>(
                                    DeclaredArgument entries)
                            && entries.equals(some.container())
                            && asked instanceof LawSubject.Argument<DeclaredArgument>(
                                    DeclaredArgument argument)
                            && occurrences.key().equals(call.standingAt().get(argument));
                    // The pieces of a string are the elements of a container an operation made,
                    // which stands at no position.
                    case SomePieceMeeting(var _, var _, var _, var _, Derivation ofThePiece) ->
                            positionOf(some.container()) == null
                                    && reads(some.ofTheElement(), ofThePiece);
                    case SomePieceEqualling(Derivation ofThePiece, var _) ->
                            positionOf(some.container()) == null
                                    && reads(some.ofTheElement(), ofThePiece);
                    case SomeElementEquallingSomePiece(var _, Derivation ofThePieces, var _, var _,
                                                       var _) ->
                            positionOf(some.container()) == null
                                    && reads(some.ofTheElement(), ofThePieces);
                    case SomePieceInALanguage(var _, var _, var _, var _, Derivation ofThePiece) ->
                            positionOf(some.container()) == null
                                    && reads(some.ofTheElement(), ofThePiece);
                    // Each is the same quantifier read over the list one application answered.
                    case SomeElementOfTheListsAnswered(List<Derivation> inEach) ->
                            inEach.stream().allMatch(each -> meets(some,
                                    each instanceof OfWhatWasKept(Derivation list, var _)
                                            ? list : each));
                    case OverElementsWrittenOut(List<Derivation> ofEach, boolean holds, var _) -> {
                        Set<DeclaredArgument> inside = new HashSet<>(writtenOut);
                        inside.add(some.container());
                        Standing within = new Standing(call, inside);
                        yield holds && ofEach.stream()
                                .allMatch(each -> within.reads(some.ofTheElement(), each));
                    }
                    // Settled by the elements written out, the same on every run (LawAtACall): a
                    // container written out stands at no position, so there is none to hold the
                    // reading to.
                    case WrittenOut _ -> positionOf(some.container()) == null;
                    default -> {
                        List<Derivation> oneOf = armsTakenAtTheCall(read);
                        yield oneOf != null && !oneOf.isEmpty()
                                && oneOf.stream().allMatch(each -> meets(some, each));
                    }
                };
            }

            /**
             * Whether {@code read} reads {@code law}: as the sameness of the two subjects, or of
             * the two numbers, it is of the positions the call has them at — or on each of the
             * cases a value it is of is chosen by, as a comparison is.
             */
            private boolean isTheSame(LawProposition.Same<DeclaredArgument> law,
                                      Derivation step) {
                Derivation read = readOff(step);
                return switch (read) {
                    case Stopped _ -> true;
                    case TheSameValue(var part, var one, var other) -> part.equals(law)
                            && stands(law.one(), one) && stands(law.other(), other);
                    case TheSameAsAWrittenComparison written ->
                            written.part().equals(law) && written.comparesWhatTheLawSays(law)
                                    && isTheSame(law, written.asked());
                    case TheSameNumber(var part, var one, var other, var _) -> part.equals(law)
                            && standsAsANumber(law.one(), one)
                            && standsAsANumber(law.other(), other);
                    default -> {
                        List<Derivation> oneOf = armsTakenAtTheCall(read);
                        yield oneOf != null && !oneOf.isEmpty()
                                && oneOf.stream().allMatch(each -> isTheSame(law, each));
                    }
                };
            }

            /**
             * Whether {@code read} is {@code law}'s comparison, read over the arguments: the law's
             * own comparison, with each of its numbers read of the argument it names, or a step
             * that states what one of the steps under it states — an argument chosen by cases
             * compared in each, one answered through a body — every one of which is the law's
             * comparison in its turn.
             */
            private boolean compares(LawProposition.Compared<DeclaredArgument> law,
                                     Derivation step) {
                Derivation read = readOff(step);
                if (read instanceof Stopped) {
                    return true;
                }
                // The same statement of what the operation that made the string was handed, read
                // at that call and held to it there.
                if (read instanceof WhereAnOperationKeepsIt(var part, var _, var _)) {
                    return part.equals(law);
                }
                if (read instanceof ALawComparison leaf) {
                    return leaf.part().equals(law) && law.form().coefs().keySet().stream()
                            .allMatch(number -> numberStands(number, leaf.numbers().get(number),
                                    leaf));
                }
                List<Derivation> oneOf = armsTakenAtTheCall(read);
                return oneOf != null && !oneOf.isEmpty()
                        && oneOf.stream().allMatch(each -> compares(law, each));
            }

            /**
             * What the choice {@code read} states, in the arms a value the call is made of can be
             * taken by.
             *
             * <p>A call stands at a position, and a position says which cases the value is. An arm
             * of a {@code match} that selects cases of a subject the position narrows to cases
             * sharing none with them is one no value of the call takes, and what it reads is of
             * another position than the call's whatever it reads. Only where the position itself
             * narrows that subject apart from the arm: an arm a shared name may make the same
             * value is read, as every arm of any other choice is.
             */
            private List<Derivation> armsTakenAtTheCall(Derivation read) {
                if (!(read instanceof MatchArms(List<MatchArms.Arm> arms))) {
                    return read.oneOf();
                }
                List<Derivation> taken = new ArrayList<>(arms.size());
                for (MatchArms.Arm arm : arms) {
                    if (!(arm.selects() instanceof CasesOfASubject(
                            DecisionSubject.AnInput(TermPath of, var _), CasesLeft cases))
                            || call.standingAt().values().stream()
                                    .noneMatch(at -> narrowsApartFrom(at, of, cases))) {
                        taken.add(arm.states());
                    }
                }
                return taken;
            }

            /** Whether {@code at} is of a value {@code subject} narrowed to cases that share none
             *  with {@code cases}. */
            private static boolean narrowsApartFrom(TermPath at, TermPath subject,
                                                    CasesLeft cases) {
                CasesLeft there = at.requirements().refinements().get(subject);
                return there != null && there.meet(cases) == null;
            }

            /** Whether the container {@code argument} is, read at {@code container}, stands
             *  there: at the position the call has it at, where it has it at one. */
            // Where a value was read is asked of where it stands, whichever element's value at
            // the position it was told it is ({@link ReadThroughNames#atThePositions}).
            private boolean standsAt(DeclaredArgument argument, DecisionSubject container) {
                TermPath at = call.standingAt().get(argument);
                return at == null || new DecisionSubject.AnInput(at)
                        .equals(ReadThroughNames.atThePositions(container));
            }

            /**
             * The position {@code argument} stands at, or null where a reading of it is held to
             * none: it stands at no position, or is read as the values it was written with.
             */
            private TermPath positionOf(DeclaredArgument argument) {
                return writtenOut.contains(argument) ? null : call.standingAt().get(argument);
            }

            /**
             * The position {@code subject} is, exactly: the argument's, an element of it, or the
             * key an element is filed under — or null where a reading of it is held to none. What a
             * closure answers is read in the closure's body, which stands at no position of the
             * call's.
             */
            private TermPath positionOf(LawSubject<DeclaredArgument> subject) {
                return switch (subject) {
                    case LawSubject.Argument<DeclaredArgument>(var argument) ->
                            positionOf(argument);
                    case LawSubject.ElementOf<DeclaredArgument>(var container) -> {
                        TermPath at = positionOf(container);
                        yield at == null ? null : at.element();
                    }
                    case LawSubject.KeyOf<DeclaredArgument>(var container) -> {
                        TermPath at = positionOf(container);
                        yield at == null ? null : at.key();
                    }
                    case LawSubject.WhatTheClosureAnswers<DeclaredArgument> _,
                         LawSubject.AnswerOf<DeclaredArgument> _ -> null;
                };
            }

            /**
             * Whether {@code seen} is exactly what observing the subject of {@code observed} on
             * its side says of the position the call has it at: that it is true, that it is
             * present, that it holds something.
             */
            private boolean observes(LawProposition.Observed<DeclaredArgument> observed,
                                     Derivation seen) {
                TermPath at = positionOf(observed.of());
                if (at == null) {
                    return true;
                }
                Proposition concluded = ReadThroughNames.atThePositions(
                        seen.concludes(Optional.empty()));
                if (concluded instanceof Proposition.Unread) {
                    return true;
                }
                DecisionSubject subject = new DecisionSubject.AnInput(at);
                return switch (observed.side().aspect()) {
                    case TRUTH -> concluded.equals(
                            new ATruthOfASubject(subject, true).concludes(Optional.empty()));
                    case PRESENCE -> concluded.equals(
                            new PresentInASubject(subject).concludes(Optional.empty()));
                    case EMPTINESS -> concluded instanceof Proposition.Compared(
                            Relation.Affine(var form, var rel), boolean holds, var _, var _)
                            && holds && rel == Rel.GT && howManyAt(soleAtom(form), at);
                };
            }

            /** Whether {@code read}, the string {@code subject} was read as, is the one at the
             *  position the call has it at — or an answer of the input, where the call has it
             *  at none. */
            private boolean standsAsAString(LawSubject<DeclaredArgument> subject, Quantity read) {
                TermPath at = positionOf(subject);
                return at == null || new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(at))
                        .equals(ReadThroughNames.atThePositions(read));
            }

            /** Whether {@code read}, the number {@code subject} was read as, is the value at the
             *  position the call has it at — or a number of the input, where it has it at none. */
            private boolean standsAsANumber(LawSubject<DeclaredArgument> subject,
                                            LinearForm<Quantity> read) {
                TermPath at = positionOf(subject);
                return at == null || ReadThroughNames.atThePositions(read).equals(LinearForm.atom(
                        new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(at))));
            }

            /** Whether {@code read}, the subject {@code subject} was read as, is the position the
             *  call has it at. */
            private boolean stands(LawSubject<DeclaredArgument> subject,
                                   Operand<DecisionSubject> read) {
                TermPath at = positionOf(subject);
                return at == null || read.place().isEmpty()
                        || ReadThroughNames.atThePositions(read.place().get())
                                .equals(new DecisionSubject.AnInput(at));
            }

            /**
             * Whether {@code form}, what {@code number} was read as, is the number the law means
             * of the argument it names: the argument's own number, how many it holds, how many
             * different values its elements come to, how many of them meet a statement, what a
             * number of each adds up to. Each is a number of its own kind, and one kind read as
             * another is no reading of the law even where both are of the same position. And a
             * count of the elements that meet a statement is a count of those meeting the law's
             * statement: the way {@code leaf} read what the elements meet is a reading of it.
             */
            private boolean numberStands(LawNumber<DeclaredArgument> number,
                                         LinearForm<Quantity> read, ALawComparison leaf) {
                LinearForm<Quantity> form = ReadThroughNames.atThePositions(read);
                Quantity atom = soleAtom(form);
                return switch (number) {
                    case LawNumber.AnArgument<DeclaredArgument>(var argument) -> {
                        TermPath at = positionOf(argument);
                        yield at == null || new DecisionAtom.OfTheInput(
                                new NumericTerm.ValueOf(at)).equals(atom);
                    }
                    case LawNumber.SizeOf<DeclaredArgument>(var of) -> {
                        TermPath at = positionOf(of);
                        yield at == null || howManyAt(atom, at);
                    }
                    case LawNumber.CodePointsOf<DeclaredArgument>(var of, var counted) -> {
                        TermPath at = positionOf(of);
                        yield at == null || (atom instanceof DecisionAtom.OfTheInput(
                                NumericTerm term, var _)
                                && term instanceof NumericTerm.CodePointClassCount count
                                && count.position().equals(at)
                                && count.through().equals(CaseMapping.NONE)
                                && count.counted().equals(counted));
                    }
                    case LawNumber.HowManyDifferent<DeclaredArgument>(var container, var each) -> {
                        TermPath at = positionOf(container);
                        TermPath element = positionOf(each);
                        DecisionSubject.AnInput over = at == null ? null
                                : new DecisionSubject.AnInput(at);
                        yield at == null || element == null
                                || (Quantity.HowManyDifferent.oneOfEach(over,
                                        new DecisionSubject.AnInput(element))
                                && new Quantity.HowManyDifferent(over,
                                        new Quantity.TheValue.AtAPlace(
                                                new DecisionSubject.AnInput(element)))
                                        .equals(atom));
                    }
                    // A sum is held spread over the numbers of each element and how many elements
                    // there are ({@link Quantity.SumOver#over}), so what each element adds is
                    // taken back out of it and is the law's number of the element.
                    case LawNumber.SumOver<DeclaredArgument>(var container, var each) -> {
                        TermPath at = positionOf(container);
                        if (at == null) {
                            yield true;
                        }
                        // How many a container inside each element holds, added up, is held as
                        // the count of every occurrence of that container's element, and is the
                        // law's number where what each element adds is that container's size.
                        Map<TermPath, ExactRatio> counted = new LinkedHashMap<>();
                        Map<Quantity, ExactRatio> rest = new LinkedHashMap<>();
                        form.coefs().forEach((part, by) -> {
                            TermPath inside = containerCountedInside(part, at);
                            if (inside != null) {
                                counted.put(inside, by);
                            } else {
                                rest.put(part, by);
                            }
                        });
                        if (!counted.isEmpty()) {
                            TermPath sized = each instanceof LawNumber.SizeOf<DeclaredArgument>(
                                    var of) ? positionOf(of) : null;
                            yield each instanceof LawNumber.SizeOf<DeclaredArgument>
                                    && (sized == null || (rest.isEmpty()
                                            && form.constant().signum() == 0
                                            && counted.equals(Map.of(sized, ExactRatio.ONE))));
                        }
                        LinearForm<Quantity> added = Quantity.SumOver.addedByEach(
                                new DecisionSubject.AnInput(at), form,
                                part -> howManyAt(part, at));
                        yield added != null && numberStands(each, added, leaf);
                    }
                    case LawNumber.HowManyMeet<DeclaredArgument>(var container, var statement) -> {
                        TermPath at = positionOf(container);
                        yield at == null || counts(statement, at, form, atom, leaf);
                    }
                };
            }

            /**
             * Whether {@code form}, with {@code atom} its one quantity, is how many elements of
             * the container at {@code at} meet {@code statement}, as {@code leaf} read it: the
             * count of the elements meeting what was read as the statement, or, where every element
             * settles the statement alike, all of them or none.
             */
            private boolean counts(LawProposition<DeclaredArgument> statement, TermPath at,
                                   LinearForm<Quantity> form, Quantity atom, ALawComparison leaf) {
                Conclusion asked = new Conclusion(Optional.empty());
                DecisionSubject container = new DecisionSubject.AnInput(at);
                if (atom instanceof Quantity.HowManyMeet(DecisionSubject counted, var _)) {
                    return counted.equals(container) && leaf.counts().stream().anyMatch(count ->
                            ReadThroughNames.atThePositions(count.container()).equals(container)
                                    && atom.equals(ReadThroughNames.atThePositions(
                                            count.counted(asked)))
                                    && reads(statement, count.ofTheElement()));
                }
                return leaf.alike().stream().anyMatch(count -> count.container().equals(container)
                        && reads(statement, count.ofTheElement())
                        && count.ofTheElement().concludes(Optional.empty())
                        instanceof Proposition.Always(boolean all)
                        && (all ? howManyAt(atom, at)
                        : form.coefs().isEmpty() && form.constant().signum() == 0));
            }

            /** The one quantity {@code form} is, once, or null where it is anything else. */
            private static Quantity soleAtom(LinearForm<Quantity> form) {
                if (form.coefs().size() != 1 || form.constant().signum() != 0) {
                    return null;
                }
                Map.Entry<Quantity, ExactRatio> only = form.coefs().entrySet().iterator().next();
                return ExactRatio.ONE.equals(only.getValue()) ? only.getKey() : null;
            }

            /**
             * The container inside each element of the container at {@code at} whose element
             * {@code atom} counts every occurrence of — or null where it is no such count, or the
             * container at {@code at} stands inside another, whose every occurrence the count is
             * of.
             */
            private static TermPath containerCountedInside(Quantity atom, TermPath at) {
                if (!(atom instanceof DecisionAtom.OfTheInput(NumericTerm.TakenOver over, var _))
                        || !(over.takenAs() instanceof TakenAs.HowManyItHolds)
                        || !(over.source() instanceof RunSource.FlattenedOccurrences(
                                TermPath every))) {
                    return null;
                }
                TermPath inside = every.containersHoldingIt().getLast();
                return !at.insideAContainer() && inside.isAtOrUnder(at.element()) ? inside : null;
            }

            /** Whether {@code atom} is how many what stands at {@code at} holds. */
            private static boolean howManyAt(Quantity atom, TermPath at) {
                return atom instanceof DecisionAtom.OfTheInput(
                        NumericTerm.TakenOf taken, var _) && taken.position().equals(at)
                        && taken.takenAs() instanceof TakenAs.HowManyItHolds;
            }
        }
    }

    /** A step that reads one part of a law, which it holds. */
    sealed interface ALawPart extends Derivation
            permits ALawSettles, ALawJoins, OnTheSideALawNames, TheSameValue,
                    TheSameAsAWrittenComparison, TheSameNumber, TheStringsInside,
                    ALawQuantifies, ALawComparison, ALawJoinsWithoutWhatImpliesAnother, WhereAnOperationKeepsIt {

        /** The part of the law this reads. */
        LawProposition<?> part();
    }

    /** A part of a law that says the same thing whatever the arguments are. */
    record ALawSettles(LawProposition.Always<?> part) implements ALawPart {

        public ALawSettles {
            Objects.requireNonNull(part, "a step reads a part of a law");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(part.holds());
        }
    }

    /** A part of a law that states every one of its parts, or at least one, read as {@code parts}
     *  in its order. */
    record ALawJoins(LawProposition<?> part, List<Derivation> parts) implements ALawPart {

        public ALawJoins {
            parts = List.copyOf(parts);
            int joined = switch (part) {
                case LawProposition.All<?>(var each) -> each.size();
                case LawProposition.Any<?>(var each) -> each.size();
                case null, default -> throw new IllegalArgumentException(
                        "a law joins statements with a connective: " + part);
            };
            if (joined != parts.size()) {
                throw new IllegalArgumentException("a law joining " + joined
                        + " statements is read as " + parts.size());
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> each = new ArrayList<>(parts.size());
            parts.forEach(one -> each.add(numbering.of(one)));
            return part instanceof LawProposition.All<?> ? Proposition.all(each)
                    : Proposition.any(each);
        }
    }

    /**
     * A part of a law that states a value comes out on a side, with {@code observed} what that
     * value coming out on the side's holding side was read as; the law's part says which of the
     * two sides.
     */
    record OnTheSideALawNames(LawProposition.Observed<?> part, Derivation observed)
            implements ALawPart {

        public OnTheSideALawNames {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(observed, "a side is of something read");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition read = numbering.of(observed);
            return part.side().holds() ? read : read.denied();
        }
    }

    /**
     * A part of a law that states two values are one, or not, with the two read as {@code one} and
     * {@code other}: each a subject, or a value the source wrote, and at least one a subject.
     */
    record TheSameValue(LawProposition.Same<?> part, Operand<DecisionSubject> one,
                        Operand<DecisionSubject> other) implements ALawPart {

        public TheSameValue {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(one, "a sameness is of two values");
            Objects.requireNonNull(other, "a sameness is of two values");
            if (one.place().isEmpty() && other.place().isEmpty()) {
                throw new IllegalArgumentException("a sameness of two values written is settled,"
                        + " and is read as that: " + one + " " + other);
            }
        }

        public TheSameValue(LawProposition.Same<?> part, DecisionSubject one,
                            DecisionSubject other) {
            this(part, new Operand.At<>(one), new Operand.At<>(other));
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            // The value written is the other side, whichever the law wrote it as.
            boolean subjectFirst = one.place().isPresent();
            return new Proposition.SameValue((subjectFirst ? one : other).place().orElseThrow(),
                    subjectFirst ? other : one, part.holds());
        }
    }

    /**
     * A part of a law that states two values are one, or not, for a reader of the lines it draws
     * the comparison the source writes of them with {@code ==} or {@code !=}: {@code comparison}
     * is that comparison read, of a name standing for the element the law names and the argument
     * it names. For a reader of rows it is what the rows are asked, {@code asked}: which rows hold
     * the two values at one is not what the lines of a comparison say.
     */
    record TheSameAsAWrittenComparison(LawProposition.Same<?> part, Derivation comparison,
                                       Derivation asked) implements ALawPart {

        public TheSameAsAWrittenComparison {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(comparison, "the two read as a comparison");
            Objects.requireNonNull(asked, "rows are asked of the two being one");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.concludingLinesApart() ? numbering.of(comparison)
                    : numbering.of(asked);
        }

        /**
         * Whether {@code comparison} is what {@code law} says of the two it names: the comparison
         * of an element or a key of a container with the value the call was handed, stated as the
         * law states it and no other — the relation the two being one is, held where the law holds
         * them one and not where it holds them apart.
         *
         * <p>What the sides are is the law's to say and the reading's to bind, so it is checked
         * here and not left to what was bound: a comparison of another relation, or of the other
         * polarity, is the reading of another statement. Every other reading of the comparison —
         * one no reading took to the end, a truth held against one written out — is of the sides
         * the comparison was bound with and states no relation to hold the law's against.
         */
        public boolean comparesWhatTheLawSays(LawProposition.Same<?> law) {
            if (!(law.other() instanceof LawSubject.Argument<?>)
                    || !(law.one() instanceof LawSubject.ElementOf<?>
                            || law.one() instanceof LawSubject.KeyOf<?>)) {
                return false;
            }
            return !(Restated.through(comparison) instanceof AComparisonRead(
                    var _, Relation relation, boolean holds, var _, var _))
                    || (holds == law.holds() && switch (relation) {
                        case Relation.Affine(var _, Rel rel) -> rel == Rel.EQ;
                        case Relation.Ordered(var _, var _, Rel rel) -> rel == Rel.EQ;
                    });
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(comparison, asked);
        }
    }

    /**
     * A part of a law that states two values are one value, or not, read where they are numbers on
     * an order and one of them stands at no position: as their difference being nought, the
     * relation a comparison of the two written with {@code ==} states.
     *
     * <p>Not a sameness of two subjects. {@code Set.contains(Date.addDays(1, d), s)} asks of some
     * element of {@code s} that it is a day after {@code d}, and a day after {@code d} is no value
     * a row writes: it is a number of {@code d}, and a row is asked for it as for any relation of
     * its numbers.
     *
     * @param one        what the law's first value was read as
     * @param other      what its second was read as
     * @param difference the first less the second, against nought as the law states it
     */
    record TheSameNumber(LawProposition.Same<?> part, LinearForm<Quantity> one,
                         LinearForm<Quantity> other, AComparisonRead difference)
            implements ALawPart {

        public TheSameNumber {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(one, "a sameness is of two numbers");
            Objects.requireNonNull(other, "a sameness is of two numbers");
            Objects.requireNonNull(difference, "the two read as a relation");
            if (!difference.counts().isEmpty()) {
                throw new IllegalArgumentException("a sameness of two numbers counts nothing: "
                        + difference);
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return difference.conclusion(numbering);
        }
    }

    /** A part of a law that states one string stands inside another, or not, with the two read
     *  as {@code inner} and {@code outer}. */
    record TheStringsInside(LawProposition.Inside<?> part, Quantity inner, Quantity outer)
            implements ALawPart {

        public TheStringsInside {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(inner, "a string inside another is of two strings");
            Objects.requireNonNull(outer, "a string inside another is of two strings");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.StringInside(inner, outer, part.where(), part.holds());
        }
    }

    /**
     * A part of a law that states some element of a container meets a statement, or none does,
     * with {@code meeting} some element meeting it read: over the element standing at a position,
     * or over each value written out.
     */
    record ALawQuantifies(LawProposition.SomeElement<?> part, Derivation meeting)
            implements ALawPart {

        public ALawQuantifies {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(meeting, "some element meeting a statement is read");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition some = numbering.of(meeting);
            return part.holds() ? some : some.denied();
        }
    }

    /**
     * A part of a law that compares a form over numbers of the arguments with nought, with each of
     * those numbers read as {@code numbers} says: the law's own form over what they were read as,
     * standing as the law's part says.
     *
     * <p>The form is worked out here and not handed in, so the relation a reading concludes is
     * the law's at every place — a reading can say only what each number of the law was read as,
     * and says it for every number the part names and no other.
     *
     * @param counts how each count the numbers needed was read: what the elements counted meet, as
     *               {@link AComparisonRead} holds it. The ones the form still names are held to
     *               it there; a count on both sides comes to nought and names none
     * @param alike  how each count every element settles alike was read: the statement came out
     *               the same for each, so the count is all of the container or none of it
     */
    record ALawComparison(LawProposition.Compared<?> part,
                          Map<LawNumber<?>, LinearForm<Quantity>> numbers,
                          List<AComparisonRead.Counted> counts,
                          List<AComparisonRead.Counted> alike)
            implements ALawPart {

        /**
         * {@code part} with its numbers read as {@code numbers}, the counts they needed read as
         * {@code counting} and {@code alike}.
         */
        public static ALawComparison of(LawProposition.Compared<?> part,
                                        Map<LawNumber<?>, LinearForm<Quantity>> numbers,
                                        Map<Quantity, AComparisonRead.Counted> counting,
                                        List<AComparisonRead.Counted> alike) {
            return new ALawComparison(part, numbers, List.copyOf(counting.values()), alike);
        }

        /**
         * The relation {@code part} states over {@code numbers}, faced the one way, or null where
         * the numbers cancel and it is settled.
         *
         * @throws IllegalArgumentException where the form is over numbers it cannot hold
         */
        public static Relation.OneWay<Quantity> relationOf(
                LawProposition.Compared<?> part, Map<LawNumber<?>, LinearForm<Quantity>> numbers) {
            if (!(formOf(part.form(), numbers)
                    instanceof ExactAnswer.Held<LinearForm<Quantity>>(LinearForm<Quantity> form))) {
                throw new IllegalArgumentException("a comparison over numbers it cannot hold is"
                        + " stopped at, and not read: " + part);
            }
            return form.coefs().isEmpty() ? null : Relation.OneWay.of(form, part.states());
        }

        public ALawComparison {
            Objects.requireNonNull(part, "a step reads a part of a law");
            numbers = Map.copyOf(numbers);
            counts = List.copyOf(counts);
            alike = List.copyOf(alike);
            if (!numbers.keySet().equals(part.form().coefs().keySet())) {
                throw new IllegalArgumentException("a comparison over " + part.form().coefs()
                        .keySet() + " is read with " + numbers.keySet());
            }
        }

        /**
         * {@code form}, a form a law writes over numbers of the arguments, over {@code numbers},
         * what each of those was read as at a call: each weighed as the law weighs it — or which
         * way that is not held. The one place a law's number is put together from its arguments'.
         */
        public static ExactAnswer<LinearForm<Quantity>> formOf(
                LinearForm<?> form, Map<LawNumber<?>, LinearForm<Quantity>> numbers) {
            List<LinearForm<Quantity>> scaled = new ArrayList<>();
            scaled.add(LinearForm.constant(form.constant()));
            Set<UnheldNumber> unheld = EnumSet.noneOf(UnheldNumber.class);
            form.coefs().forEach((number, weight) -> {
                switch (numbers.get(number).times(weight)) {
                    case ExactAnswer.Held<LinearForm<Quantity>>(var held) -> scaled.add(held);
                    case ExactAnswer.Unheld<LinearForm<Quantity>>(var why) -> unheld.add(why);
                }
            });
            // Every part's weights added at once, so whether they are held does not turn on which
            // came first; and where some are not, which way is said of all of them.
            return !unheld.isEmpty() ? ExactAnswer.unheld(UnheldNumber.ofAll(unheld))
                    : FormsReadApart.sum(scaled);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Relation.OneWay<Quantity> one = relationOf(part, numbers);
            if (one == null) {
                LinearForm<Quantity> form = ((ExactAnswer.Held<LinearForm<Quantity>>)
                        formOf(part.form(), numbers)).value();
                return new Proposition.Always(part.states().holds(form.constant().signum()));
            }
            // The counts the relation still names: one on both sides came to nought and names none.
            Conclusion asked = new Conclusion(Optional.empty());
            List<AComparisonRead.Counted> named = counts.stream()
                    .filter(count -> one.form().coefs().containsKey(count.counted(asked)))
                    .toList();
            return new AComparisonRead(ComparisonReading.BY_A_LAW,
                    new Relation.Affine(one.form(), one.proposition()), one.holds(), named,
                    AComparisonRead.Facing.NOTHING_WRITTEN).conclusion(numbering);
        }
    }

    /**
     * The number an operation answering the order of its two arguments answered, compared as
     * {@code sign} says, read as the comparison of the two arguments that sign stands for.
     *
     * <p>Which comparison of the arguments it stands for is the operation's: the sign held to the
     * bounds the library states of what the operation answers
     * ({@link TheSignOfAnOrder#betweenTheArguments}). Where the two leave the arguments open, or
     * settle the comparison whatever they are, there is no order to read and the step is refused.
     *
     * <p>And what it concludes is that order of the two arguments the call has, as a reading of a
     * law is of the call ({@link ByALaw}): the greater standing as the sign says to the lesser,
     * where both stand at positions, and no other relation between them or of either to anything
     * else.
     */
    record AnOrderOfItsArguments(TheCall call, TheSignOfAnOrder.TheSign sign,
                                 Derivation ofTheArguments) implements Derivation {

        public AnOrderOfItsArguments {
            Objects.requireNonNull(call, "an order is of the arguments of a call");
            Objects.requireNonNull(sign, "an order is answered by an operation");
            Objects.requireNonNull(ofTheArguments, "an order is of the arguments");
            Rel between = TheSignOfAnOrder.betweenTheArguments(sign.operation(), sign.spacing(),
                    sign.written(), sign.against());
            if (between == null || !call.operation().equals(sign.operation())) {
                throw new IllegalArgumentException(sign + " states no order of the arguments of "
                        + call.operation());
            }
            List<DeclaredArgument> ordered = TheSignOfAnOrder.orderedArguments(sign.operation());
            TermPath greater = call.standingAt().get(ordered.get(0));
            TermPath lesser = call.standingAt().get(ordered.get(1));
            if (greater != null && lesser != null) {
                // Where the arguments stand, whichever element's values they were told they are.
                Proposition read = ReadThroughNames.atThePositions(
                        ofTheArguments.concludes(Optional.empty()));
                if (!(read instanceof Proposition.Unread)
                        && !read.equals(theGreaterAgainstTheLesser(greater, lesser, between))) {
                    throw new IllegalArgumentException(ofTheArguments + " is not the order the"
                            + " library states of " + call.standingAt() + ": the greater " + between
                            + " the lesser");
                }
            }
        }

        /**
         * What the order says of the numbers at the two positions: the one at {@code greater}
         * standing {@code between} to the one at {@code lesser}. Where the two are one position
         * their difference is nought, and what is said is whether nought stands so to nought.
         */
        private static Proposition theGreaterAgainstTheLesser(TermPath greater, TermPath lesser,
                                                               Rel between) {
            LinearForm<Quantity> apart = LinearForm.difference(
                    new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(greater)),
                    new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(lesser)));
            if (apart.coefs().isEmpty()) {
                return new Proposition.Always(between.holds(apart.constant().signum()));
            }
            Relation.OneWay<Quantity> one = Relation.OneWay.of(apart, between);
            return Proposition.compared(new Relation.Affine(one.form(), one.proposition()),
                    one.holds());
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(ofTheArguments);
        }
    }

    /**
     * The number an operation answering the order of its two arguments answered, compared as
     * {@code sign} says, where every answer the library says it can give comes out the same way:
     * that way, worked out here from the bounds ({@link TheSignOfAnOrder#settledByItsBounds}).
     */
    record ASignItsBoundsSettle(TheSignOfAnOrder.TheSign sign) implements Derivation {

        public ASignItsBoundsSettle {
            Objects.requireNonNull(sign, "an order is answered by an operation");
            if (holds(sign) == null) {
                throw new IllegalArgumentException(sign + " is not the same on every answer");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(holds(sign));
        }

        private static Boolean holds(TheSignOfAnOrder.TheSign sign) {
            return TheSignOfAnOrder.settledByItsBounds(sign.operation(), sign.spacing(),
                    sign.written(), sign.against());
        }
    }

    /**
     * Some element of a container written out making a closure answer some way: some one of what
     * the closure's body states of each element, read on the application that hands it that
     * element — and nothing where none is written.
     *
     * <p>Where what is stated of one may answer nothing on some rows, what the operation answers is
     * read as {@code asked} says it goes through them ({@link HowTheElementsAreAsked}). Asking every
     * one, it answers where each does. Asking each in turn until one meets the statement, it is the
     * statement of the first, and past it, where that answered and failed, the statement of the
     * rest: the order they were written in is the one a run goes in, so this is what every run
     * comes to, and not a reading of one order among others.
     *
     * @param ofEach what is stated of each, in the order the elements were written
     */
    record OverElementsWrittenOut(List<Derivation> ofEach, boolean holds,
                                  HowTheElementsAreAsked asked) implements Derivation {

        public OverElementsWrittenOut {
            ofEach = List.copyOf(ofEach);
            Objects.requireNonNull(asked, "the elements are gone through some way, or an unsaid one");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> each = new ArrayList<>();
            for (Derivation one : ofEach) {
                Proposition answered = numbering.of(one);
                each.add(holds ? answered : answered.denied());
            }
            if (each.stream().noneMatch(Proposition::mayAnswerNothing)) {
                return Proposition.any(each);
            }
            return switch (asked) {
                case EVERY_ONE -> {
                    List<Proposition> answering = new ArrayList<>();
                    for (Proposition one : each) {
                        Proposition answers = Proposition.whereItAnswersAtAll(one);
                        if (answers != null) {
                            answering.add(answers);
                        }
                    }
                    yield Proposition.whereItAnswers(Proposition.all(answering), Proposition.any(
                            each.stream().map(Proposition::whereItHolds).toList()));
                }
                case UNTIL_ONE_MEETS_IT, UNTIL_ONE_MEETS_IT_IN_AN_ORDER_OF_THE_ROWS -> {
                    Proposition rest = each.getLast();
                    for (int at = each.size() - 2; at >= 0; at--) {
                        Proposition first = each.get(at);
                        rest = Proposition.afterIt(first, Proposition.any(List.of(first, rest)));
                    }
                    yield rest;
                }
                case NOT_SAID -> numbering.whichElementARunStopsAt();
            };
        }
    }

    /**
     * Some element of the lists a closure answered of each element of a list written out put end
     * to end meeting a statement: some one of the elements written out whose list holds one that
     * does, each read on the application that hands the closure that element.
     *
     * <p>Each step is a reading of the same quantifier over the list that application answered, so
     * what is held of the container is held of that list there, and what is concluded is that some
     * one of them holds it. Where what is stated of an element may answer nothing, which element
     * a run stops at is not said.
     *
     * @param inEach what is read of the list answered on each application, in the order the
     *               elements were written
     */
    record SomeElementOfTheListsAnswered(List<Derivation> inEach) implements Derivation {

        public SomeElementOfTheListsAnswered {
            inEach = List.copyOf(inEach);
            if (inEach.isEmpty()) {
                throw new IllegalArgumentException("lists are answered of some element");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> each = inEach.stream().map(numbering::of).toList();
            return each.stream().noneMatch(Proposition::mayAnswerNothing)
                    ? Proposition.any(each) : numbering.whichElementARunStopsAt();
        }
    }

    /**
     * A condition inside a closure applied to each of the values a container was written with, read
     * on each application: what it states on the one a run meets it on.
     */
    record OnEachApplication(List<Derivation> each) implements Derivation {

        public OnEachApplication {
            each = List.copyOf(each);
            if (each.isEmpty()) {
                throw new IllegalArgumentException("a condition is read on some application");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.onAnApplication(each.stream().map(numbering::of).toList());
        }

        @Override
        public List<Derivation> oneOf() {
            return each;
        }
    }

    /**
     * What one application of a closure states, said to be that application: the one the call at
     * {@code madeBy} makes {@code ordinal}th, counting from nought in the order a run makes them.
     *
     * <p>Concludes what {@code derived} concludes and nothing more, so whatever reads what is
     * stated reads through it. What it adds is which application a step was read on, which the
     * step cannot say: the body of a closure is one construct whichever application reads it, and
     * its applications differ only in what each was handed. A reader explaining what the ways of
     * choosing a case came from names the applications, and two of them stating alike are still
     * two applications.
     *
     * @param madeBy  the call that applies the closure
     * @param ordinal which of the call's applications this is
     * @param derived what the application states
     */
    record AnApplication(ACallOfAnOperation madeBy, int ordinal, Derivation derived)
            implements Derivation {

        public AnApplication {
            Objects.requireNonNull(madeBy, "an application is made by some call");
            Objects.requireNonNull(derived, "and states something");
            if (ordinal < 0) {
                throw new IllegalArgumentException("applications are counted from nought: "
                        + ordinal);
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(derived);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(derived);
        }
    }

    /**
     * Some element of a container no position holds being the key a lookup asks for, read as how
     * often that key occurs among the elements being at least one.
     *
     * <p>The elements are the lists of an outer list put end to end, so there is no one container
     * for {@link SomeElementMeeting} to be of: the elements are counted across the containers they
     * stand in ({@link NumericTerm.OccurrencesOfAKey}), and a number that counts is what the
     * statement about them is a comparison of. The same count is the one the counter an entry holds
     * is read of, so the lookup finding something and what it finds are of one number.
     *
     * <p>What it concludes is the count at least one, worked out from the count here, so no reading
     * can hand it another statement to conclude.
     * {@link ByALaw} holds it to the key the call was handed. That the elements counted are the
     * ones the map the call was handed was filed from is the reading's, which makes this only of
     * the fold that built that map ({@code Pullback.acrossTheListsOfAFold}).
     *
     * @param occurrences how often the key occurs among the elements
     * @param atLeastOne  the count compared with one, which is all an element's being the key comes
     *                    to; made when this is made, whatever is handed in, so that it is one step
     *                    to whoever asks
     */
    record SomeElementEqualToAKey(NumericTerm.OccurrencesOfAKey occurrences,
                                  @DecidedByTheRest StepMade atLeastOne) implements Derivation {

        public SomeElementEqualToAKey(NumericTerm.OccurrencesOfAKey occurrences) {
            this(occurrences, null);
        }

        public SomeElementEqualToAKey {
            Objects.requireNonNull(occurrences, "a key occurs as often as it does");
            Relation.OneWay<Quantity> one = Relation.OneWay.of(new LinearForm<>(
                    ExactRatio.of(-1), Map.of(new DecisionAtom.OfTheInput(occurrences),
                            ExactRatio.ONE)), Rel.GE);
            atLeastOne = new StepMade(new AComparisonRead(ComparisonReading.AS_A_CUT,
                    new Relation.Affine(one.form(), one.proposition()), one.holds(),
                    AComparisonRead.Facing.NOTHING_WRITTEN));
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(atLeastOne.step());
        }
    }

    /**
     * Some element of the container at {@code container} meeting what the closure's body states of
     * it, with what no element decides taken out of the quantifier.
     *
     * <p>What comes out the same for every element is itself and there being an element at all — one
     * that never holds settles it, one that always does leaves whether there is an element. A
     * disjunct no element decides is that disjunct and there being an element, beside some element
     * meeting the rest; a conjunct is that conjunct, beside some element meeting the rest. Left
     * inside, whether the container holds anything would be something the proposition turns on that
     * none of its parts names, and a reader of the parts would hand nobody the container.
     *
     * <p>Where what is stated of one element answers nothing on some rows, some element meeting it
     * is what the operation answers only as far as {@code asked} says, and on the rows it says the
     * operation answers on ({@link HowTheElementsAreAsked}). The quantifier itself is of where the
     * statement holds, and of where it answers, which every row answers.
     *
     * @param holdsSomething that the container holds something, held only where the conclusion
     *                       has it as a part ({@link #asksWhetherItHoldsAnything})
     * @param asked          how the operation goes through the elements, as far as that decides
     *                       what it answers where what is stated of one may answer nothing
     */
    record SomeElementMeeting(DecisionSubject container, Derivation ofTheElement, boolean holds,
                              Optional<Derivation> holdsSomething, HowTheElementsAreAsked asked)
            implements Derivation {

        public SomeElementMeeting {
            Objects.requireNonNull(container, "an element is of a container");
            Objects.requireNonNull(ofTheElement, "an element meets something");
            Objects.requireNonNull(holdsSomething, "whether it holds anything is read or not asked");
            Objects.requireNonNull(asked, "the elements are gone through some way, or an unsaid one");
        }

        /**
         * Whether some element meeting {@code ofTheElement} has the container's holding anything as
         * a part — of where it holds or of where it answers, where it answers nothing on some rows.
         */
        public static boolean asksWhetherItHoldsAnything(DecisionSubject container,
                                                         Proposition ofTheElement) {
            Proposition answers = Proposition.whereItAnswersAtAll(ofTheElement);
            if (answers != null) {
                return asksWhetherItHoldsAnything(container,
                        Proposition.whereItHolds(ofTheElement))
                        || asksWhetherItHoldsAnything(container, answers.denied());
            }
            if (!ofTheElement.mayTurnOnAnElementOf(container)) {
                return !(ofTheElement instanceof Proposition.Always(boolean holds) && !holds);
            }
            if (!(ofTheElement instanceof Proposition.Any any)) {
                return false;
            }
            List<Proposition> decided = any.parts().stream()
                    .filter(part -> !part.mayTurnOnAnElementOf(container)).toList();
            return !decided.isEmpty()
                    && asksWhetherItHoldsAnything(container, Proposition.any(decided));
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition answered = numbering.of(ofTheElement);
            Proposition element = holds ? answered : answered.denied();
            Proposition answers = Proposition.whereItAnswersAtAll(element);
            if (answers == null) {
                return meeting(element, numbering);
            }
            // Some element meeting it, and every element answering, each of them a statement every
            // row answers; what the operation answers is the first, on the rows asked says.
            Proposition some = meeting(Proposition.whereItHolds(element), numbering);
            Proposition every = meeting(answers.denied(), numbering).denied();
            boolean alike = !answers.mayTurnOnAnElementOf(container);
            return switch (asked) {
                case EVERY_ONE -> Proposition.whereItAnswers(every, some);
                case UNTIL_ONE_MEETS_IT -> alike ? Proposition.whereItAnswers(every, some)
                        : numbering.whichElementARunStopsAt();
                case UNTIL_ONE_MEETS_IT_IN_AN_ORDER_OF_THE_ROWS -> alike
                        ? Proposition.whereItAnswers(every, some)
                        : Proposition.whereItAnswers(Proposition.any(List.of(some, every)), some);
                case NOT_SAID -> numbering.whichElementARunStopsAt();
            };
        }

        private Proposition meeting(Proposition element, Conclusion numbering) {
            if (!element.mayTurnOnAnElementOf(container)) {
                return element instanceof Proposition.Always(boolean holds) && !holds
                        ? element
                        : Proposition.all(List.of(element, numbering.of(holdsSomething
                                .orElseThrow(() -> new IllegalStateException(
                                        "whether " + container + " holds anything is a part of"
                                                + " what is concluded and was not read")))));
            }
            List<Proposition> parts = switch (element) {
                case Proposition.All all -> all.parts();
                case Proposition.Any any -> any.parts();
                // A count turning on the element is met by some element as one statement.
                case Proposition.Always _, Proposition.Compared _, Proposition.Truth _,
                     Proposition.InCases _, Proposition.Present _, Proposition.InTheStrings _,
                     Proposition.SameValue _,                     Proposition.StringInside _,
                     Proposition.LastToHold _, Proposition.Some _,
                     Proposition.Carried _, Proposition.SomeReachable _, Proposition.Unread _,
                     Proposition.OnAnApplication _, Proposition.SoManyHold _,
                     Proposition.WhereItAnswers _, Proposition.OfTheWays _ -> List.of(element);
            };
            List<Proposition> decided = parts.stream()
                    .filter(part -> !part.mayTurnOnAnElementOf(container)).toList();
            if (decided.isEmpty()) {
                return numbering.someElement(container, element);
            }
            List<Proposition> undecided = parts.stream()
                    .filter(part -> part.mayTurnOnAnElementOf(container)).toList();
            return element instanceof Proposition.Any
                    ? Proposition.any(List.of(meeting(Proposition.any(decided), numbering),
                            numbering.someElement(container, Proposition.any(undecided))))
                    : Proposition.all(List.of(Proposition.all(decided),
                            numbering.someElement(container, Proposition.all(undecided))));
        }
    }

    /**
     * What a walk from a seed ends with, coming out on the side asked of it, read by induction over
     * the elements walked: the step keeps what it carried where that came out one way, so the end
     * comes out that way where the seed did or where the step's answer on some element did.
     *
     * <p>A recursion over a list by its head is such a walk taken from the other end: what it
     * answers on the rest is what the step is carried, and what it answers on a list holding
     * nothing is the seed.
     *
     * <p>Read as a step whose answer {@code F} turns on what it was carried only through that
     * coming out on the same side. Where {@code F} holds whenever what was carried does, {@code F}
     * is what it is where nothing held carried, or what was carried: so the end holds where the
     * seed does or some element meets the step carried nothing that held ({@link
     * ConditionJoin#EITHER}). Where {@code F} fails whenever what was carried does, the end holds
     * where the seed does and every element meets the step carried something that held ({@link
     * ConditionJoin#BOTH}) — no element failing it, which is what {@code walked} states denied.
     *
     * <p>Whether the walk ends, and in what order it hands the elements, is not a premise. Each
     * element is walked once, and a run that does not end comes to no answer to be read.
     *
     * @param seed     what the seed comes out as
     * @param walked   some element meeting the step's answer on it: carried nothing that held,
     *                 where {@code how} is either; carried something that held and denied, where it
     *                 is both
     * @param keeps    the step's answer on the other of the two, which comes out as what was
     *                 carried whatever the element is, and is what lets the walk be read so
     * @param how      which of the two the step keeps
     */
    record AcrossAWalk(Derivation seed, SomeElementMeeting walked, Derivation keeps,
                       ConditionJoin how) implements Derivation {

        public AcrossAWalk {
            Objects.requireNonNull(seed, "a walk starts from a seed");
            Objects.requireNonNull(walked, "and walks the elements of something");
            Objects.requireNonNull(keeps, "with a step that keeps what it carried");
            Objects.requireNonNull(how, "one way or the other");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition start = numbering.of(seed);
            Proposition some = numbering.of(walked);
            return switch (how) {
                case EITHER -> Proposition.any(List.of(start, some));
                case BOTH -> Proposition.all(List.of(start, some.denied()));
            };
        }
    }

    /**
     * What a search from a node answers, coming out on the side asked of it, read by induction over
     * the nodes below it: some node reachable from it meeting what the body states with every call
     * of itself supposed to have come out the other way ({@link Proposition.SomeReachable}).
     *
     * <p>The body is read twice. Read with every call it makes of itself on a node below supposed
     * to have come out the way that leaves the answer to the node itself, it is what a node has to
     * meet ({@code atANode}). Read with each of those calls standing for the search from the node it
     * is on ({@link AReachedNode}), it is {@code unfoldedOnce}, which was found to be the node
     * meeting that or some node below it from which the search does, whatever its parts are
     * ({@link #unfoldsOnce}). Each call goes to an element of a container the node holds, so a run
     * goes down a finite value, and where it ends every call it made answered what the search from
     * its node does: the search is the least such answer, and the one the run gives.
     *
     * <p>Where {@code how} is {@link ConditionJoin#BOTH} it is read the other way round: the calls
     * supposed to have held, and the answer holding where every reachable node meets that — no node
     * failing it.
     *
     * @param node          where the node the search is from stands
     * @param through       the fields of a node whose elements are the nodes below it
     * @param atANode       the body with every call of itself supposed to have come out the way that
     *                      leaves the answer to the node: failed where {@code how} is either, held
     *                      where it is both
     * @param below         whether each container under {@code through} on the node holds
     *                      something, where each is measured
     * @param unfoldedOnce  the body with each call of itself standing for the search from its node
     * @param how           which side a call of itself coming out the other way leaves to the node
     */
    record ATreeSearched(TermPath node, List<String> through, Derivation atANode,
                         Optional<List<Derivation>> below, Derivation unfoldedOnce,
                         ConditionJoin how) implements Derivation {

        public ATreeSearched {
            Objects.requireNonNull(node, "a search is from a node");
            through = List.copyOf(through);
            Objects.requireNonNull(atANode, "of what a node meets");
            below = below.map(List::copyOf);
            Objects.requireNonNull(unfoldedOnce, "found by reading the body one step down");
            Objects.requireNonNull(how, "one way or the other");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition read = numbering.of(atANode);
            Optional<Proposition> noneBelow = below.map(each -> Proposition.all(each.stream()
                    .map(one -> numbering.of(one).denied()).toList()));
            // A node whose statement answers nothing on some rows stops the search where it is
            // reached, and a node is reached after every node above it: which nodes those are is
            // the tree's, and no order a row chooses.
            if (Proposition.mayAnswerNothing(read)
                    || noneBelow.filter(Proposition::mayAnswerNothing).isPresent()) {
                return numbering.whichElementARunStopsAt();
            }
            return searchFrom(node, node, through, read, noneBelow, how);
        }

        /**
         * Whether {@code unfolded}, the body read with each call of itself on a node below standing
         * for the search from there, says what the search from the node at {@code node} does one
         * step down, whatever its parts are: the node meeting {@code atANode} or some node below
         * from which the search does — or, the other way round, the node meeting it and every node
         * below doing so.
         *
         * <p>Which quantifier a container of nodes below is read under is part of what is compared:
         * some node below and every node below are two parts, and one is never taken for the other.
         */
        public static boolean unfoldsOnce(Proposition unfolded, Proposition atANode, TermPath node,
                                          List<String> through, ConditionJoin how) {
            // A search is of a statement answering on every node ({@link #conclusion}).
            if (Proposition.mayAnswerNothing(atANode)) {
                return false;
            }
            List<Proposition> parts = new ArrayList<>();
            parts.add(atANode);
            for (String field : through) {
                Proposition reached = searchFrom(node.then(field).element(), node, through,
                        atANode, Optional.empty(), how);
                DecisionSubject nodes = new DecisionSubject.AnInput(node.then(field));
                parts.add(switch (how) {
                    case EITHER -> new Proposition.Some(nodes, reached, true);
                    case BOTH -> new Proposition.Some(nodes, reached.denied(), false);
                });
            }
            Proposition expected = switch (how) {
                case EITHER -> Proposition.any(parts);
                case BOTH -> Proposition.all(parts);
            };
            return sameWhateverItsPartsAre(unfolded, expected)
                    || sameWhateverItsPartsAre(distributed(unfolded), distributed(expected));
        }

        /** Whether {@code actual} and {@code required} come out alike whichever way their parts do. */
        private static boolean sameWhateverItsPartsAre(Proposition actual, Proposition required) {
            return TruthTable.holdsWhateverItsPartsAre(Proposition.any(List.of(
                    Proposition.all(List.of(actual, required)),
                    Proposition.all(List.of(actual.denied(), required.denied())))));
        }

        /**
         * {@code stated} with some element meeting either of two things written as some element
         * meeting the one or some element meeting the other, and no element meeting either as no
         * element meeting the one and none the other, under the joins it is made of. A truth table
         * takes each quantified part for a part of its own, so without this it cannot see that one
         * node-wide quantifier over a join is the join of the quantifiers. It is tried only after
         * the comparison as stated fails, since each join it splits adds a part for the table to
         * work through, and a table past {@link TruthTable#PARTS_TRIED} parts answers no. The
         * inside of a search
         * ({@link Proposition.SomeReachable}) is left as it is: its parts are of the node it was
         * written at.
         */
        private static Proposition distributed(Proposition stated) {
            return StatementReading.<Proposition>over(ATreeSearched::distributedAt).read(stated);
        }

        private static Proposition distributedAt(Proposition stated,
                                                 StatementReading<Proposition> again) {
            return switch (stated) {
                case Proposition.All _, Proposition.Any _ -> stated.withEachPart(again);
                case Proposition.Some some
                        when some.ofTheElement() instanceof Proposition.Any either -> {
                    List<Proposition> each = either.parts().stream()
                            .map(part -> distributed(new Proposition.Some(some.container(), part,
                                    some.holds())))
                            .toList();
                    yield some.holds() ? Proposition.any(each) : Proposition.all(each);
                }
                default -> stated;
            };
        }
    }

    /**
     * A call a search makes of itself on a node below the one it is from, standing for the search
     * from there while the body is read one step down ({@link ATreeSearched}).
     *
     * @param at       where the node the call is on stands
     * @param from     where the node the search is read from stands
     * @param through  the fields of a node whose elements are the nodes below it
     * @param atANode  the body with every call of itself supposed to have come out the way that
     *                 leaves the answer to the node
     * @param how      which side that is
     */
    record AReachedNode(TermPath at, TermPath from, List<String> through, Derivation atANode,
                        ConditionJoin how) implements Derivation {

        public AReachedNode {
            Objects.requireNonNull(at, "a call is on a node");
            Objects.requireNonNull(from, "below the one the search is read from");
            through = List.copyOf(through);
            Objects.requireNonNull(atANode, "of what a node meets");
            Objects.requireNonNull(how, "one way or the other");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition read = numbering.of(atANode);
            // As where the search is read from ({@link ATreeSearched#conclusion}).
            return Proposition.mayAnswerNothing(read)
                    ? numbering.whichElementARunStopsAt()
                    : searchFrom(at, from, through, read, Optional.empty(), how);
        }
    }

    /** The search from the node at {@code at} coming out as the body read with every call of itself
     *  supposed to have come out the way {@code how} leaves to the node, {@code read}, says. */
    private static Proposition searchFrom(TermPath at, TermPath writtenAt, List<String> through,
                                          Proposition read, Optional<Proposition> noneBelow,
                                          ConditionJoin how) {
        return switch (how) {
            case EITHER -> new Proposition.SomeReachable(at, writtenAt, through, read, noneBelow,
                    true);
            case BOTH -> new Proposition.SomeReachable(at, writtenAt, through, read.denied(),
                    noneBelow, false);
        };
    }

    // The grounds: a part made from what one kind of thing says, and nothing else.

    /**
     * An arm of a choice no run takes: what the arms taken on the way to it and the declarations
     * hold leave no input that brings its condition out its way. Nothing down it holds, which is
     * not that nothing down it was read — it is no arm of a run at all.
     */
    record NoRunTakesIt() implements Derivation {

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(false);
        }
    }

    /**
     * A comparison read through an operation that stops every run that reaches it, such as a
     * division by nought: the run arrives and the operation aborts it, so the comparison states
     * nothing on either side. Not {@link NoRunTakesIt}, where no run arrives.
     */
    record TheRunStopsHere() implements Derivation {

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.answersNowhere();
        }
    }

    /** A truth, a container's holding anything or an optional's holding a value, written out. */
    record WrittenOut(boolean holds) implements Derivation {

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(holds);
        }
    }

    /**
     * What a walk carried into its step, on the side the walk's end is asked about: what the
     * concluding supposes it came out as ({@link Supposing}), and a part nothing read where it
     * supposes nothing of it.
     */
    record WhatAWalkCarried(ACarriedValue carried) implements Derivation {

        public WhatAWalkCarried {
            Objects.requireNonNull(carried, "a walk carried something");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.carried(carried);
        }
    }

    /**
     * What {@code step} states where what a walk carried into it came out as {@code holds}: the
     * step read once, and concluded under each way its walk needs it ({@link AcrossAWalk}).
     */
    record Supposing(Derivation step, ACarriedValue carried, boolean holds) implements Derivation {

        public Supposing {
            Objects.requireNonNull(step, "something is read under a supposition");
            Objects.requireNonNull(carried, "of something a walk carried");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.supposing(carried, holds).of(step);
        }
    }

    /** A truth whose answer the language works out from values written out. */
    record Folded(boolean holds) implements Derivation {

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(holds);
        }
    }

    /**
     * A {@code Bool} a row controls, holding {@code held}: one at a position of the input, or one a
     * dependency answered.
     */
    record ATruthOfASubject(DecisionSubject of, boolean held) implements Derivation {

        public ATruthOfASubject {
            Objects.requireNonNull(of, "a truth is some subject's");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Truth(of, held);
        }
    }

    /** An optional a row controls holding a value. */
    record PresentInASubject(DecisionSubject of) implements Derivation {

        public PresentInASubject {
            Objects.requireNonNull(of, "an optional is some subject's");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Present(of, true);
        }
    }

    /**
     * A lookup in a map under a key read off that same map, which answers a value on every run:
     * the key is one the map holds an entry under.
     */
    record UnderOneOfItsOwnKeys() implements Derivation {

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(true);
        }
    }

    /**
     * What is stated of the value of an entry a lookup answered, and with it what picked the entry
     * out: that the element stated of is the one under the key asked for.
     *
     * <p>A statement about an entry's value is about the one entry the lookup answered. Said alone
     * it is about every element of the container, and a row would stand at it through an element
     * the lookup never reaches.
     *
     * @param selection whether the lookup answered a value, read as the quantifier it is: some
     *                  element holds the key
     * @param about     what is stated of the value
     */
    record OfTheEntryUnderTheKey(Derivation selection, Derivation about) implements Derivation {

        public OfTheEntryUnderTheKey {
            Objects.requireNonNull(selection, "an entry is picked out by a lookup");
            Objects.requireNonNull(about, "something is stated of the entry");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            Proposition stated = numbering.of(about);
            return numbering.of(selection) instanceof Proposition.Some(
                    DecisionSubject container, Proposition ofTheEntry, boolean holds, var _)
                    && holds
                    ? numbering.ofOneElement(container,
                            Proposition.all(List.of(stated, ofTheEntry)))
                    : stated;
        }
    }

    /**
     * What is stated of an element, where the element is the last of the container's to hold the
     * value it holds at {@code position}: what a map filed from a list holds under a key is the
     * element that came last of those the key was made of, so what is said of an entry is said
     * of that one.
     */
    record OfTheLastToHoldItsValue(Derivation ofTheElement, DecisionSubject container,
                                   DecisionSubject position) implements Derivation {

        public OfTheLastToHoldItsValue {
            Objects.requireNonNull(ofTheElement, "something is stated of the element");
            Objects.requireNonNull(container, "a last is of some container's elements");
            Objects.requireNonNull(position, "an element is told apart by some place");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.all(List.of(numbering.of(ofTheElement),
                    new Proposition.LastToHold(container, position, true)));
        }
    }

    /** Whether a value a row controls is one of the cases an arm selects. */
    record CasesOfASubject(DecisionSubject of, CasesLeft cases) implements Derivation {

        public CasesOfASubject {
            Objects.requireNonNull(of, "a value is some subject's");
            Objects.requireNonNull(cases, "an arm selects some cases");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            // Whether an optional holds a value is one fact however the arm that selects it was
            // written, so it is the statement a row answers of its own values.
            if (cases.only() instanceof Refinement.Presence presence) {
                return new Proposition.Present(of, presence.present());
            }
            return new Proposition.InCases(of, cases, true);
        }
    }

    /** Whether every row takes an arm, settled by the cases the source wrote. */
    record CasesWrittenOut(boolean every) implements Derivation {

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(every);
        }
    }

    /**
     * That a container holds something: its size above nought. The container is one at a position
     * of the input or one a dependency answered, and the size is the count of either.
     */
    record SizeAboveNought(DecisionAtom size) implements Derivation {

        public SizeAboveNought {
            Objects.requireNonNull(size, "a size is taken of something");
            if (size instanceof DecisionAtom.OfTheInput(var term, var _)
                    && !(term instanceof NumericTerm.TakenOf)) {
                throw new IllegalArgumentException(size + " is no size of a container");
            }
            if (size instanceof DecisionAtom.OfAnAnswer) {
                throw new IllegalArgumentException(size + " is no size of a container");
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Compared(new Relation.Affine(
                    LinearForm.<Quantity>atom(size), Rel.GT), true);
        }
    }

    /**
     * That some piece of the string {@code split} parts meets what was read of one piece,
     * {@code ofThePiece}: the string holding a code point the pieces meeting it hold, read at
     * {@code split} as {@code ofTheString} — or, where no piece can meet it, nothing at all.
     *
     * <p>The pieces are what a split at {@code separator}, one code point, leaves, or with no
     * separator the characters, each one code point. Either way they hold every code point of the
     * string but the separator, so a piece holding a code point of a class is there exactly where
     * the string holds one in the class that is not the separator. Of a split piece only that is
     * read: a statement about how many it holds, or that it holds none, turns on where the
     * separator stands. A character holds exactly one, so what is read of it is which classes that
     * one is in, and comes to a set of code points ({@link #held}).
     *
     * <p>Which code points those are is worked out here from what was read of the piece, and
     * {@code ofTheString} is held to it: a reading, at {@code split}, of the string the operation
     * parts holding one of them, or holding anything where every code point is one ({@link
     * #heldBy}). It is read as any statement about an argument of a call is — of the position the
     * string stands at, where it stands at one, and of what the operation that made it was
     * handed, where that operation keeps whether it holds one.
     *
     * <p>{@code within} is how many statements about some piece this one is read inside of, and
     * what was read of the piece is read of the counts of that piece and of no other. It tells
     * apart the statements being read at once, one inside another, and nothing more: two
     * statements read one after the other have the same one, and each takes only what was read
     * of its own piece while it was being read.
     *
     * <p>Which string's pieces the container a law quantifies over holds is the reading's to
     * follow, down through the walks and operations that made the container, and is not held
     * here: a container made that way stands at no position of the input, which is all of it a
     * law's call says ({@link ByALaw}).
     */
    record SomePieceMeeting(TheCall split, OptionalInt separator, int within,
                            Optional<Derivation> ofTheString, Derivation ofThePiece)
            implements Derivation {

        public SomePieceMeeting {
            Objects.requireNonNull(split, "the pieces are of the string a call parts");
            Objects.requireNonNull(separator, "parted at a code point, or into characters");
            Objects.requireNonNull(ofTheString, "what the string holds is read, or none is");
            Objects.requireNonNull(ofThePiece, "a piece is read as meeting something");
            CodePoints meeting = held(separator, within, ofThePiece.concludes(Optional.empty()));
            if (meeting == null) {
                throw new IllegalArgumentException(ofThePiece
                        + " says more of a piece than which code points it holds");
            }
            LawProposition<DeclaredArgument> holding = heldBy(split.operation(), meeting);
            if (holding == null ? ofTheString.isPresent() : ofTheString.isEmpty()
                    || !ByALaw.readsTheLaw(holding, ofTheString.get(), split)) {
                throw new IllegalArgumentException(ofTheString + " is no reading of "
                        + meeting + " held by what " + split.operation() + " parts");
            }
        }

        /**
         * The code points the string holding one of is what {@code read}, said of one piece
         * parted at {@code separator} and {@code within} statements about some piece, comes to —
         * or null where it says more than that.
         */
        public static CodePoints held(OptionalInt separator, int within, Proposition read) {
            if (separator.isEmpty()) {
                return charactersMeeting(within, read);
            }
            return pieceMustHoldOneOf(within, read) instanceof CodePointClass.NotWhitespace
                    ? new CodePointClass.NotWhitespaceNorEqualTo(separator.getAsInt()).held()
                    : null;
        }

        /**
         * The statement that the string {@code operation} parts holds one of {@code meeting},
         * over the call's arguments — or null where it is none.
         *
         * <p>Said as whether it holds one and not as how many it holds. Where every code point
         * is one, it is the string holding something, which the laws say of an operation's answer
         * where they say nothing of its length — a string lowercased holds something where the
         * string did, and is not as long. Otherwise it is how many of its code points are in that
         * class being above nought, which is the statement an operation is declared to keep.
         */
        public static LawProposition<DeclaredArgument> heldBy(ValueName.Stdlib operation,
                                                              CodePoints meeting) {
            BoundOperationFacts.Pieces parted = DefaultBoundOperationFacts.get().piecesOf(operation);
            if (parted == null) {
                throw new IllegalArgumentException(operation + " parts no string");
            }
            if (meeting.isEmpty()) {
                return null;
            }
            LawSubject<DeclaredArgument> string = new LawSubject.Argument<>(parted.string());
            if (meeting.isEverything()) {
                return new LawProposition.Observed<>(string,
                        new SideAnswered(AnswerAspect.EMPTINESS, true));
            }
            return new LawProposition.Compared<>(LinearForm.atom(
                    new LawNumber.CodePointsOf<>(string, CodePointClass.of(meeting))), Rel.GT);
        }

        /**
         * The class {@code read} says a piece holds a code point of, where that is all it says —
         * and null where it says anything else.
         *
         * <p>A relation over the one count of a piece: it holds exactly where the piece holds
         * none and does not where it holds one or more. Asked at the three counts that tell it
         * from every other relation over one number — a count of none, of one, and of two — and a
         * relation over one number comes out one way at the first, the other at the second, and
         * the second's way again at the third only where it is the number being one or more.
         */
        private static CodePointClass pieceMustHoldOneOf(int within, Proposition read) {
            if (!(read instanceof Proposition.Compared(Relation relation, boolean holds, var _,
                    var _))
                    || !(relation instanceof Relation.Affine(LinearForm<Quantity> form, Rel rel))
                    || form.coefs().size() != 1) {
                return null;
            }
            Map.Entry<Quantity, ExactRatio> only = form.coefs().entrySet().iterator().next();
            if (!(only.getKey() instanceof Quantity.CodePointsOfAPiece(
                    CodePointClass counted, int of)) || of != within) {
                return null;
            }
            boolean[] expected = {false, true, true};
            for (int count = 0; count < expected.length; count++) {
                ExactRatio value = only.getValue().times(ExactRatio.of(count))
                        .flatMap(form.constant()::plus).orNull();
                if (value == null || (rel.holds(value.signum()) == holds) != expected[count]) {
                    return null;
                }
            }
            return counted;
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return ofTheString.map(numbering::of).orElse(new Proposition.Always(false));
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(ofThePiece);
        }

        /**
         * The code points a character meeting {@code element} is one of, where {@code element}
         * says nothing but which classes the character's code point is in — the character
         * {@code within} statements about some piece — or null where it says anything else.
         *
         * <p>A character is one code point, so each count of it is nought or one. Worked out over
         * the code points the classes it names tell apart ({@link CodePointClass#toldApart}): each
         * set of those is in or out as a whole, and is asked once, with each count of the
         * character one where the set is in that class and nought where not.
         */
        private static CodePoints charactersMeeting(int within, Proposition element) {
            Set<CodePointClass> named = new LinkedHashSet<>();
            if (!onlyOfACharacter(within, element, named)) {
                return null;
            }
            CodePoints meeting = CodePoints.NONE;
            for (CodePoints cell : CodePointClass.toldApart(
                    named.stream().map(CodePointClass::held).toList())) {
                int one = cell.least();
                if (holds(element, counted -> counted.contains(one) ? 1 : 0)) {
                    meeting = meeting.or(cell);
                }
            }
            return meeting;
        }

        /** Whether {@code element} is made of nothing but settled truths and relations over the
         *  counts of the one character {@code within} statements about some piece, joined or
         *  counted, gathering the classes those count into {@code named}. */
        private static boolean onlyOfACharacter(int within, Proposition element,
                                                Set<CodePointClass> named) {
            return StatementReading.<Boolean>over((each, again) ->
                    onlyOfACharacterAt(within, each, named, again)).read(element);
        }

        private static boolean onlyOfACharacterAt(int within, Proposition element,
                                                  Set<CodePointClass> named,
                                                  StatementReading<Boolean> again) {
            return switch (element) {
                case Proposition.Always _ -> true;
                case Proposition.All _, Proposition.Any _, Proposition.SoManyHold _ ->
                        element.everyPart(again);
                case Proposition.Compared(Relation.Affine(LinearForm<Quantity> form, var _),
                                          var _, var _, var _) -> {
                    for (Quantity each : form.coefs().keySet()) {
                        if (!(each instanceof Quantity.CodePointsOfAPiece(
                                CodePointClass counted, int of)) || of != within) {
                            yield false;
                        }
                        named.add(counted);
                    }
                    yield true;
                }
                case Proposition.Compared _, Proposition.Truth _, Proposition.InCases _,
                     Proposition.Present _, Proposition.InTheStrings _, Proposition.SameValue _,
                     Proposition.StringInside _,
                     Proposition.LastToHold _, Proposition.Some _, Proposition.Carried _,
                     Proposition.SomeReachable _, Proposition.Unread _,
                     Proposition.OnAnApplication _, Proposition.WhereItAnswers _,
                     Proposition.OfTheWays _ -> false;
            };
        }

        /** Whether {@code element} holds where each count of the character is what
         *  {@code countOf} says of its class. */
        private static boolean holds(Proposition element,
                                     ToIntFunction<CodePointClass> countOf) {
            return StatementReading.<Boolean>over((each, again) -> holdsAt(each, countOf, again))
                    .read(element);
        }

        private static boolean holdsAt(Proposition element, ToIntFunction<CodePointClass> countOf,
                                       StatementReading<Boolean> again) {
            return switch (element) {
                case Proposition.Always(boolean holds) -> holds;
                case Proposition.All _ -> element.everyPart(again);
                case Proposition.Any _ -> element.anyPart(again);
                case Proposition.Compared(Relation.Affine(LinearForm<Quantity> form, Rel rel),
                                          boolean holds, var _, var _) -> {
                    ExactRatio value = form.constant();
                    for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
                        CodePointClass counted =
                                ((Quantity.CodePointsOfAPiece) each.getKey()).counted();
                        value = each.getValue().times(ExactRatio.of(countOf.applyAsInt(counted)))
                                .flatMap(value::plus).orNull();
                        if (value == null) {
                            throw new IllegalStateException(
                                    "a count of nought or one held no number in " + form);
                        }
                    }
                    yield rel.holds(value.signum()) == holds;
                }
                case Proposition.SoManyHold counted -> {
                    int holding = 0;
                    for (int one = 0; one < counted.statements().size(); one++) {
                        if (again.read(counted.statements().get(one))) {
                            holding += counted.weights().get(one);
                        }
                    }
                    yield counted.admitted().contains(holding);
                }
                case Proposition.Compared _, Proposition.Truth _, Proposition.InCases _,
                     Proposition.Present _, Proposition.InTheStrings _, Proposition.SameValue _,
                     Proposition.StringInside _,
                     Proposition.LastToHold _, Proposition.Some _, Proposition.Carried _,
                     Proposition.SomeReachable _, Proposition.Unread _,
                     Proposition.OnAnApplication _, Proposition.WhereItAnswers _,
                     Proposition.OfTheWays _ ->
                        throw new IllegalStateException(element
                                + " is not made of the counts of one character");
            };
        }
    }

    /**
     * That some element of a container is one of the pieces of a string, as {@code ofThePieces}
     * reads some piece being the same value as some element of it.
     *
     * <p>Some piece being the same value as some element is some element being one of the pieces:
     * the container and the pieces are each walked once and neither turns on the other, which is
     * what the value being a value of the input says ({@link Quantity.IsAmongThePieces}). What it
     * concludes is that of the element, and the quantifier over the container is the one the
     * reading met.
     *
     * <p>What else the piece was held to is held of the element that is the piece: some piece in a
     * language and the same value as some element is some element that is one of the pieces and in
     * that language, the value being the one thing both are of.
     *
     * @param container   the container whose elements are held to the pieces
     * @param ofThePieces what was read of the pieces being the same as some element
     * @param among       the element being one of the pieces
     * @param alsoPresent the optional values of the element that the value it is the piece of is
     *                    the content of, said present: an element whose content is a piece has
     *                    one, so this is the same element and not another
     * @param alsoIn      the strings the piece was also held to be one of, and the position of
     *                    the element that is the piece, where it was
     */
    record SomeElementEquallingSomePiece(DecisionSubject container, Derivation ofThePieces,
                                         Quantity.IsAmongThePieces among,
                                         List<DecisionSubject> alsoPresent,
                                         Optional<InALanguage> alsoIn) implements Derivation {

        /**
         * The strings an element that is a piece was also held to be one of.
         *
         * @param at      the position of the element
         * @param accepts the strings it is one of
         */
        public record InALanguage(TermPath at, StringsLanguage accepts) {

            public InALanguage {
                Objects.requireNonNull(at, "the element stands at some position");
                Objects.requireNonNull(accepts, "the element is one of the strings of a language");
            }
        }

        public SomeElementEquallingSomePiece {
            Objects.requireNonNull(container, "an element is of a container");
            Objects.requireNonNull(ofThePieces, "a piece is read as the same as something");
            Objects.requireNonNull(among, "and the element is one of the pieces");
            alsoPresent = List.copyOf(alsoPresent);
            Objects.requireNonNull(alsoIn, "the piece was also held to a language or was not");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> ofTheElement = new ArrayList<>();
            ofTheElement.add(Proposition.compared(new Relation.Affine(
                    LinearForm.atomMinusConstant(among, ExactRatio.ONE), Rel.EQ), true));
            alsoPresent.forEach(subject -> ofTheElement.add(new Proposition.Present(subject, true)));
            alsoIn.ifPresent(language -> ofTheElement.add(new Proposition.InTheStrings(
                    new Proposition.InTheStrings.Strings.AtAPosition(language.at()),
                    language.accepts(), true)));
            return numbering.someElement(container, ofTheElement.size() == 1
                    ? ofTheElement.getFirst() : Proposition.all(ofTheElement));
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(ofThePieces);
        }
    }

    /**
     * That some piece of a string is the same value as a value of the input, as {@code ofThePiece}
     * reads one piece compared with it ({@link Quantity.APieceOf}).
     *
     * <p>What it concludes is that the value is one of the pieces ({@code among}), and its denial is
     * that it is none of them. It is not what was read of the one piece: that piece is bound by the
     * statement and stands for whichever one the value is, so held outside it, "the piece is the
     * value" and "the piece is another value" would be each other's denial, where a string of two
     * pieces has one of each. It relates that value to the string, and says nothing of which code
     * points the string holds ({@link SomePieceMeeting}). Whether it divides either position is
     * not said here: a string has a piece for the value to be or not to be only where the window
     * of the pieces holds one, and a window of none, or a string that is empty, has none.
     *
     * @param ofThePiece what was read of the piece, inside the statement
     * @param among      the value being one of the pieces, which is what leaves the statement
     */
    record SomePieceEqualling(Derivation ofThePiece, Quantity.IsAmongThePieces among)
            implements Derivation {

        public SomePieceEqualling {
            Objects.requireNonNull(ofThePiece, "a piece is read as the same as something");
            Objects.requireNonNull(among, "and the value is one of the pieces");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.compared(new Relation.Affine(
                    LinearForm.atomMinusConstant(among, ExactRatio.ONE), Rel.EQ), true);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(ofThePiece);
        }
    }

    /**
     * A piece of a string held to a string predicate that {@code accepts}: the piece being one of
     * the strings the predicate holds of — a pattern it matches, or text it starts with, ends with
     * or holds.
     *
     * <p>A predicate holds of the whole of a string, so the piece is in the language and not in a
     * class of code points; a piece is as long as the separator leaves it, and a character, which
     * is one code point, is {@link ACharacterInAClass}.
     * What this says of the pieces of a string is the statement about the string that some piece,
     * or every piece, is in it ({@link SomePieceInALanguage}).
     *
     * <p>The piece is the one {@code within} statements about some piece: the one the statement it
     * is read inside of is about.
     *
     * @param accepts   the strings the predicate holds of
     * @param operation what the model calls the predicate, as an author writes it
     * @param written   the text the author wrote in it, which is what a class the statement makes
     *                  is called by
     * @param parted    where the piece comes from, which the proposition about it says as well:
     *                  the string it is a piece of, how it was parted and which of its pieces
     *                  were held — or none where the string stands at no one position
     */
    record APieceInALanguage(StringsLanguage accepts, String operation, String written,
                             PieceWitness within, Optional<PartedString> parted)
            implements Derivation {

        public APieceInALanguage {
            Objects.requireNonNull(accepts, "a piece is held to some predicate");
            Objects.requireNonNull(operation, "the predicate was written as some operation");
            Objects.requireNonNull(written, "the predicate was written with some text");
            Objects.requireNonNull(parted, "the string is parted or is at no one position");
            Objects.requireNonNull(within, "a piece is of some statement about a piece");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.InTheStrings(
                    new Proposition.InTheStrings.Strings.OfAPiece(within, parted), accepts, true);
        }
    }

    /**
     * The string at a position of the input held to a string predicate that {@code accepts}: the
     * string being one of the strings the predicate holds of.
     *
     * <p>Said of the string at its position, which is what divides the position into classes,
     * and so the same statement {@link SomePieceInALanguage} makes of the string its pieces are
     * of, with the whole of the string in the language and not a piece of it.
     *
     * @param string    the position of the input the string stands at
     * @param accepts   the strings the predicate holds of
     * @param operation what the model calls the predicate, as an author writes it
     * @param written   the text the author wrote in it
     */
    record AStringInALanguage(TermPath string, StringsLanguage accepts, String operation,
                              String written) implements Derivation {

        public AStringInALanguage {
            Objects.requireNonNull(string, "a string stands at some position");
            Objects.requireNonNull(accepts, "a string is held to some predicate");
            Objects.requireNonNull(operation, "the predicate was written as some operation");
            Objects.requireNonNull(written, "the predicate was written with some text");
        }

        /** Whether the string is an element of the container {@code container} holds. */
        public boolean isAnElementOf(DecisionSubject container) {
            return said().mayTurnOnAnElementOf(container);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return said();
        }

        private Proposition said() {
            return new Proposition.InTheStrings(
                    new Proposition.InTheStrings.Strings.AtAPosition(string), accepts, true);
        }
    }

    /**
     * Some piece of the string at {@code string}, or no piece of it, in a language — the
     * statement about the string that is the strings with such a piece in a window of the pieces,
     * {@code accepts}.
     *
     * <p>Said of the string at its position and not of a piece: which piece it is not one of the
     * numbers of the input, but whether the string is one of the strings with such a piece is
     * what divides the position into classes. {@code holds} is the side of that language the
     * statement is of, so the strings with no piece in it are the language's other side and not a
     * second language.
     *
     * @param string     the position of the input the string the pieces are of stands at
     * @param accepts    the strings with a piece in the window in the language, or with every piece
     *                   there in it
     * @param holds      whether the string is one of them
     * @param says       the statement in the words of the pieces, for a reader that names what it
     *                   divides the string into
     * @param ofThePiece what was read of the piece, inside the statement
     */
    record SomePieceInALanguage(TermPath string, StringsLanguage accepts, boolean holds,
                                Said says, Derivation ofThePiece) implements Derivation {

        /**
         * What is asked of the pieces: which of them, held to what, and how many of them.
         *
         * <p>Of some piece being so held, which is what the quantifier of a law reads and the law
         * turns over; that the statement is of none, or of every piece, is how {@link #holds}
         * stands against what the reading of a call came to.
         *
         * @param inIt      whether a piece is asked to be in the language, and not out of it
         * @param separator the code point the string is parted at
         * @param operation what the model calls the predicate, as an author writes it
         * @param written   the text the author wrote in it
         * @param from      how many of the first pieces are not asked about
         * @param until     the index the pieces asked about stop before, or none where they run to
         *                  the last
         */
        public record Said(boolean inIt, int separator, String operation, String written,
                           int from, OptionalInt until) {

            public Said {
                Objects.requireNonNull(operation, "the predicate was written as some operation");
                Objects.requireNonNull(written, "the predicate was written with some text");
                Objects.requireNonNull(until, "the pieces stop somewhere or run to the last");
            }
        }

        public SomePieceInALanguage {
            Objects.requireNonNull(string, "the pieces are of a string");
            Objects.requireNonNull(accepts, "the string is one of the strings of a language");
            Objects.requireNonNull(says, "the statement is said of the pieces");
            Objects.requireNonNull(ofThePiece, "a piece is read as being in the language");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.InTheStrings(
                    new Proposition.InTheStrings.Strings.AtAPosition(string), accepts, holds);
        }

        @Override
        public List<Derivation> oneOf() {
            return List.of(ofThePiece);
        }
    }

    /**
     * A character — one code point of a string, one of its pieces — matched against a pattern
     * that {@code accepts}: the character being one of the code points the string of which alone
     * the pattern accepts ({@link #accepted}). A count of the character's code points in that set,
     * above nought.
     *
     * <p>A pattern is matched against the whole of a string (spec §string-patterns), and a
     * character is one code point, so it matches exactly where the pattern accepts the string of
     * that one code point. The set is worked out here from what the pattern means, which is what
     * the checker read it as.
     *
     * <p>The character is the piece {@code within} statements about some piece: the one the
     * statement it is read inside of is about.
     */
    record ACharacterInAClass(PatternMeaning accepts, int within) implements Derivation {

        public ACharacterInAClass {
            Objects.requireNonNull(accepts, "a character is matched against some pattern");
            if (within < 0) {
                throw new IllegalArgumentException(
                        "a character is of a statement some number of statements in: " + within);
            }
        }

        /** The code points the string of which alone {@code accepts} accepts. */
        public CodePointClass accepted() {
            return CodePointClass.of(alone(accepts));
        }

        /** The code points the string of which alone {@code meaning} accepts. */
        public static CodePoints alone(PatternMeaning meaning) {
            return switch (meaning) {
                case PatternMeaning.Nothing _, PatternMeaning.Never _ -> CodePoints.NONE;
                case PatternMeaning.Symbols(CodePoints held) -> held;
                case PatternMeaning.EitherOf(List<PatternMeaning> arms) -> {
                    CodePoints all = CodePoints.NONE;
                    for (PatternMeaning arm : arms) {
                        all = all.or(alone(arm));
                    }
                    yield all;
                }
                // One part takes the code point, and every other takes nothing.
                case PatternMeaning.InTurn(List<PatternMeaning> parts) -> {
                    CodePoints all = CodePoints.NONE;
                    for (int at = 0; at < parts.size(); at++) {
                        boolean restTakeNothing = true;
                        for (int other = 0; other < parts.size(); other++) {
                            restTakeNothing &= other == at || acceptsNothing(parts.get(other));
                        }
                        if (restTakeNothing) {
                            all = all.or(alone(parts.get(at)));
                        }
                    }
                    yield all;
                }
                // One turn takes the code point, and as many more as it asks take nothing.
                case PatternMeaning.Repeated(PatternMeaning what, int least, int most) ->
                        most == 0 ? CodePoints.NONE
                                : least <= 1 || acceptsNothing(what) ? alone(what)
                                        : CodePoints.NONE;
            };
        }

        /** Whether {@code meaning} accepts the empty string. */
        private static boolean acceptsNothing(PatternMeaning meaning) {
            return switch (meaning) {
                case PatternMeaning.Nothing _ -> true;
                case PatternMeaning.Never _, PatternMeaning.Symbols _ -> false;
                case PatternMeaning.EitherOf(List<PatternMeaning> arms) ->
                        arms.stream().anyMatch(ACharacterInAClass::acceptsNothing);
                case PatternMeaning.InTurn(List<PatternMeaning> parts) ->
                        parts.stream().allMatch(ACharacterInAClass::acceptsNothing);
                case PatternMeaning.Repeated(PatternMeaning what, int least, int _) ->
                        least == 0 || acceptsNothing(what);
            };
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Compared(new Relation.Affine(LinearForm.<Quantity>atom(
                    new Quantity.CodePointsOfAPiece(accepted(), within)), Rel.GT), true);
        }
    }

    /**
     * Some element of a container meeting what {@code part} asks of it, where that comes out the
     * same for every element, as {@code alike} says: {@code ofTheElement} is it read of an element
     * known only by what made it — the side every element of an operation's answer comes out on,
     * the answer a closure gives on one, what it was kept by. Some element meets it exactly where
     * the container the elements were made one for each element of holds something, read as
     * {@code holdsSomething}, and it holds.
     *
     * <p>Whether the statement is written of the element ({@code w} holds something) or of what a
     * closure answers on it ({@code w -> Bool.not(String.isEmpty(w))}) is no part of this: both
     * are read of the same element. A statement that turns on which element it is — how long a
     * word is — is no statement this reads.
     */
    record EveryElementMeetsIt(LawProposition.SomeElement<?> part, Derivation ofTheElement,
                               Derivation holdsSomething, Alike alike) implements Derivation {

        /** Why what is stated of one element is stated of every one. */
        public sealed interface Alike {

            /** It settles one way, whichever element it is read of. */
            record Settled() implements Alike {}

            /**
             * The element is what a closure answers, written without the element it is handed:
             * the walk over the value found it reading the name the closure gives its element
             * nowhere ({@code walked}, which only that walk makes) — so it is one value for every
             * element, whatever is stated of it. What the element was kept by is stated of the
             * element the closure was handed, so each of those settles true.
             */
            record WrittenWithoutTheElement(WhatABodyReads.ReadsNothingOf walked)
                    implements Alike {

                public WrittenWithoutTheElement {
                    Objects.requireNonNull(walked, "the value was walked for the element's name");
                }
            }
        }

        public EveryElementMeetsIt {
            Objects.requireNonNull(part, "some element meets a statement");
            Objects.requireNonNull(ofTheElement, "which is read of an element of it");
            Objects.requireNonNull(holdsSomething, "which is read as holding something");
            Objects.requireNonNull(alike, "and comes out the same for every element");
            boolean same = switch (alike) {
                case Alike.Settled _ -> ofTheElement.concludes(Optional.empty())
                        instanceof Proposition.Always;
                case Alike.WrittenWithoutTheElement _ -> keptOnlyByWhatSettlesTrue(ofTheElement);
            };
            if (!same) {
                throw new IllegalArgumentException(ofTheElement
                        + " comes out differently for different elements");
            }
        }

        /** Whether every statement {@code ofTheElement} says the element was kept by settles
         *  true, which it does where it says it was kept by none. */
        public static boolean keptOnlyByWhatSettlesTrue(Derivation ofTheElement) {
            return !(ofTheElement instanceof OfWhatWasKept(var _, List<Derivation> kept))
                    || kept.stream().allMatch(one -> new Proposition.Always(true).equals(
                            one.concludes(Optional.empty())));
        }

        /** Whether {@code part} asks of the element of its container the side every element of
         *  what {@code operation} answers comes out on. */
        public static boolean askedOfEveryElement(LawProposition.SomeElement<?> part,
                                                  ValueName operation) {
            return DefaultBoundOperationFacts.get().everyElementOfItsAnswerIs(operation)
                    instanceof SideAnswered side
                    && part.ofTheElement() instanceof LawProposition.Observed<?>(
                            LawSubject.ElementOf<?>(var container), SideAnswered asked)
                    && container.equals(part.container()) && asked.equals(side);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return Proposition.all(List.of(numbering.of(holdsSomething),
                    numbering.of(ofTheElement)));
        }
    }

    /**
     * An element of what {@code operation} answered coming out on {@code side}'s holding side, which
     * is the side every element of that answer comes out on: the answer {@code side} says.
     *
     * <p>The side is the operation's, taken from what is bound of it and never handed in.
     */
    record OfAnElementOfAnAnswer(ValueName operation, SideAnswered side) implements Derivation {

        public OfAnElementOfAnAnswer {
            Objects.requireNonNull(operation, "an element of what an operation answered");
            Objects.requireNonNull(side, "comes out on a side");
            if (!side.equals(DefaultBoundOperationFacts.get().everyElementOfItsAnswerIs(
                    operation))) {
                throw new IllegalArgumentException(operation
                        + " says no element of what it answers comes out " + side);
            }
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(side.holds());
        }
    }

    /**
     * A part of a law joining its parts by "or", read without the parts that each imply another of
     * them: the "or" of the rest is the same statement, and that is what this concludes.
     *
     * <p>A part is left out where it holds only where a container an argument stands for holds
     * something, and another part, read here, is some element of that container meeting what
     * every element of it — what an operation answered — meets. Wherever the first holds the
     * container has an element, that element meets it, and the second holds; so the first adds
     * nothing to the "or". Which part implies which, and by what, is held here, and what is
     * concluded is the whole "or", never a part on its own.
     *
     * @param each for each part of {@code part}, in its order, its reading or what it implies
     */
    record ALawJoinsWithoutWhatImpliesAnother(LawProposition.Any<?> part, List<Disjunct> each)
            implements ALawPart {

        /** One part of the "or": read, or left out for implying another. */
        public sealed interface Disjunct {

            /** A part read as {@code read}. */
            record Read(Derivation read) implements Disjunct {

                public Read {
                    Objects.requireNonNull(read, "a part kept is read");
                }
            }

            /** A part left out: it implies {@code implied}, some element of what
             *  {@code operation} answered meeting what every element of that meets. */
            record ImpliesAnother(LawProposition.SomeElement<?> implied, ValueName operation)
                    implements Disjunct {

                public ImpliesAnother {
                    Objects.requireNonNull(implied, "a part left out implies another");
                    Objects.requireNonNull(operation, "by what an operation answers");
                }
            }
        }

        public ALawJoinsWithoutWhatImpliesAnother {
            Objects.requireNonNull(part, "a step reads a part of a law");
            each = List.copyOf(each);
            if (each.size() != part.parts().size()) {
                throw new IllegalArgumentException("a law joining " + part.parts().size()
                        + " statements is read as " + each.size());
            }
            boolean leftOut = false;
            for (int i = 0; i < each.size(); i++) {
                if (each.get(i) instanceof Disjunct.ImpliesAnother(var implied, var operation)) {
                    int at = part.parts().indexOf(implied);
                    if (at < 0 || !(each.get(at) instanceof Disjunct.Read) || !implied.holds()
                            || !EveryElementMeetsIt.askedOfEveryElement(implied, operation)
                            || !holdsOnlyWhereItHoldsSomething(part.parts().get(i),
                                    implied.container())) {
                        throw new IllegalArgumentException(part.parts().get(i)
                                + " does not imply a part of " + part + " that is read");
                    }
                    leftOut = true;
                }
            }
            if (!leftOut) {
                throw new IllegalArgumentException("an \"or\" read whole is joined as it is");
            }
        }

        /**
         * Whether {@code part} holds only where {@code container} holds something: it is, or
         * joins with "and", a comparison of how many {@code container} holds alone that fails
         * where it holds none.
         */
        public static boolean holdsOnlyWhereItHoldsSomething(LawProposition<?> part,
                                                             Object container) {
            return switch (part) {
                case LawProposition.All<?>(var parts) -> parts.stream()
                        .anyMatch(each -> holdsOnlyWhereItHoldsSomething(each, container));
                case LawProposition.Compared<?>(var form, Rel states) ->
                        form.coefs().size() == 1 && form.coefs().containsKey(
                                new LawNumber.SizeOf<>(new LawSubject.Argument<>(container)))
                                && !states.holds(form.constant().signum());
                default -> false;
            };
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Proposition> kept = new ArrayList<>();
            for (Disjunct one : each) {
                if (one instanceof Disjunct.Read(Derivation read)) {
                    kept.add(numbering.of(read));
                }
            }
            return Proposition.any(kept);
        }
    }

    /**
     * A part of a law that says only whether a string holds a code point of a class — the same for
     * every count of them of one or more — where the string is what {@code operation} answered, and
     * that holds one exactly where its argument does, or some element of it: read as
     * {@code ofWhatItWasHanded}, the same statement of that argument, or of some element of it, at
     * the call of {@code operation}.
     */
    record WhereAnOperationKeepsIt(LawProposition.Compared<?> part, ValueName operation,
                                   Derivation ofWhatItWasHanded) implements ALawPart {

        public WhereAnOperationKeepsIt {
            Objects.requireNonNull(part, "a step reads a part of a law");
            Objects.requireNonNull(operation, "about what an operation answers");
            Objects.requireNonNull(ofWhatItWasHanded, "read of what it was handed");
            CodePointClass counted = whetherItHoldsOne(part);
            if (counted == null || !(operation instanceof ValueName.Stdlib library)
                    || !(DefaultBoundOperationFacts.get()
                            .keepsWhetherItHoldsACodePointOf(operation)
                            instanceof BoundOperationFacts.KeptCodePoints kept)
                    || !kept.counted().equals(counted)) {
                throw new IllegalArgumentException(part + " is not kept by " + operation);
            }
            if (!ByALaw.readsTheLaw(saidOfWhatItWasHanded(part, kept), ofWhatItWasHanded,
                    new TheCall(library, Map.of()))) {
                throw new IllegalArgumentException(ofWhatItWasHanded + " is no reading of "
                        + part + " said of what " + operation + " was handed");
            }
        }

        /**
         * {@code part}, said of what {@code kept} says the answer keeps it of: the same
         * comparison of the string the operation was handed, or some element of the strings it
         * was handed meeting it — or none of them, where {@code part} holds of a string holding
         * none.
         */
        public static LawProposition<DeclaredArgument> saidOfWhatItWasHanded(
                LawProposition.Compared<?> part, BoundOperationFacts.KeptCodePoints kept) {
            Map.Entry<? extends LawNumber<?>, ExactRatio> only =
                    part.form().coefs().entrySet().iterator().next();
            DeclaredArgument from = kept.string();
            return switch (kept.held()) {
                case THE_STRING -> comparedOf(part, only.getValue(),
                        new LawSubject.Argument<>(from), kept.counted());
                case SOME_ELEMENT -> {
                    LawProposition.Compared<DeclaredArgument> ofAnElement = comparedOf(part,
                            only.getValue(), new LawSubject.ElementOf<>(from), kept.counted());
                    ExactRatio atOne = only.getValue().plus(part.form().constant()).orNull();
                    yield atOne != null && part.states().holds(atOne.signum())
                            ? new LawProposition.SomeElement<>(from, ofAnElement, true)
                            : new LawProposition.SomeElement<>(from, ofAnElement.denied(), false);
                }
            };
        }

        /** {@code part}'s relation over how many code points of {@code of} are in
         *  {@code counted}. */
        private static LawProposition.Compared<DeclaredArgument> comparedOf(
                LawProposition.Compared<?> part, ExactRatio by, LawSubject<DeclaredArgument> of,
                CodePointClass counted) {
            return new LawProposition.Compared<>(new LinearForm<>(part.form().constant(),
                    Map.of(new LawNumber.CodePointsOf<>(of, counted), by)), part.states());
        }

        /**
         * The class {@code part} asks whether a string holds a code point of, where it says that
         * and nothing more — or null where it says anything else.
         *
         * <p>A relation over the one count: it comes out one way at none and the other at one, and
         * as at one at two. A relation over one number that does is the same at every count of one
         * or more, since a half-line, one point or all but one point that parts nought from one and
         * not one from two parts nought from everything above it.
         */
        public static CodePointClass whetherItHoldsOne(LawProposition.Compared<?> part) {
            if (part.form().coefs().size() != 1) {
                return null;
            }
            Map.Entry<? extends LawNumber<?>, ExactRatio> only =
                    part.form().coefs().entrySet().iterator().next();
            if (!(only.getKey() instanceof LawNumber.CodePointsOf<?>(
                    LawSubject.Argument<?> _, CodePointClass counted))) {
                return null;
            }
            boolean[] holds = new boolean[3];
            for (int count = 0; count < holds.length; count++) {
                ExactRatio value = only.getValue().times(ExactRatio.of(count))
                        .flatMap(part.form().constant()::plus).orNull();
                if (value == null) {
                    return null;
                }
                holds[count] = part.states().holds(value.signum());
            }
            return holds[0] != holds[1] && holds[1] == holds[2] ? counted : null;
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.of(ofWhatItWasHanded);
        }
    }

    /**
     * A comparison read as the relation it states, by the reading named — what the relation is is
     * that reading's answer, and this is where it entered.
     *
     * <p>A count of elements among its quantities was read too, and is held here as how: each count
     * the relation names is one of {@code counts}, concluded from the reading of what its elements
     * meet, and a count the relation names that none of these reads is refused where it is
     * concluded.
     *
     * <p>A count of statements about values written out is concluded as which of them hold, written
     * out as choices or held as the count where those are too many ({@link Proposition#compared}).
     *
     * @param facing which way the relation faces the sides the comparison was written with
     */
    record AComparisonRead(ComparisonReading by, Relation relation, boolean holds,
                           List<Counted> counts, Facing facing)
            implements Derivation {

        public AComparisonRead(ComparisonReading by, Relation relation, boolean holds,
                               Facing facing) {
            this(by, relation, holds, List.of(), facing);
        }

        /**
         * Which way a relation faces the comparison it was read off.
         *
         * <p>A relation is written facing one way whichever side an author put first
         * ({@link Relation.OneWay}), so {@code a >= b} and {@code b <= a} are one relation. Which
         * of the comparison's two sides is above the other on either side of its line is then the
         * reading's to say, and it says it here: where the relation's form is the left side less
         * the right, above the line is where the left is above, and where it was turned to face the
         * one way, the other way about. A relation no comparison's two sides were read into — what
         * a law states, a term against a place on an order — faces nothing written.
         */
        public enum Facing {

            /** The form is the left side less the right. */
            AS_WRITTEN,

            /** The form is the right side less the left. */
            TURNED,

            /** No two written sides were read into the form. */
            NOTHING_WRITTEN;

            /** How {@code form}, the left side less the right, came to face the one way. */
            public static Facing of(boolean turned) {
                return turned ? TURNED : AS_WRITTEN;
            }
        }

        public AComparisonRead {
            Objects.requireNonNull(by, "a comparison is read by something");
            Objects.requireNonNull(relation, "a comparison states a relation");
            Objects.requireNonNull(facing, "a relation faces its comparison some way, or none");
            counts = List.copyOf(counts);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            List<Quantity> read = new ArrayList<>(counts.size());
            counts.forEach(count -> read.add(count.counted(numbering)));
            List<Quantity> named = switch (relation) {
                case Relation.Affine affine -> affine.form().coefs().keySet().stream()
                        .filter(quantity -> quantity instanceof Quantity.HowManyMeet
                                || quantity instanceof Quantity.HowManyDifferentMeet).toList();
                case Relation.Ordered _ -> List.of();
            };
            if (!read.containsAll(named) || !named.containsAll(read)) {
                throw new IllegalStateException("a relation over " + named
                        + " is read from counts of " + read);
            }
            return Proposition.compared(relation, holds);
        }

        /**
         * How many elements of the container at {@code container} meet what {@code ofTheElement}
         * was read as — or, where {@code different} says so, how many different values stand
         * there over the elements meeting it ({@link Quantity.HowManyDifferentMeet}).
         */
        public record Counted(DecisionSubject container, Derivation ofTheElement,
                              Optional<Different> different) {

            public Counted {
                Objects.requireNonNull(container, "a count is of a container");
                Objects.requireNonNull(ofTheElement, "of the elements meeting something");
                Objects.requireNonNull(different, "each element is counted, or each value");
            }

            /**
             * Where the values counted once each stand, and whether what {@code ofTheElement} was
             * read as is asked of each value rather than of each element.
             */
            public record Different(Quantity.TheValue at, boolean ofEachValue) {

                public Different {
                    Objects.requireNonNull(at, "the values counted stand somewhere");
                }
            }

            /** The count this reads: of the elements it holds on, which on a row every element
             *  answers on is how many meet it ({@link Derivation.WhereItIsAnswered}), or of their
             *  different values. */
            public Quantity counted(Conclusion numbering) {
                Proposition meeting = Proposition.whereItHolds(
                        numbering.askingRows().of(ofTheElement));
                return different.<Quantity>map(values -> new Quantity.HowManyDifferentMeet(
                        container, values.at(), values.ofEachValue()
                                ? new Quantity.HowManyDifferentMeet.Selection.OfEachValue(meeting)
                                : new Quantity.HowManyDifferentMeet.Selection.OfEachElement(
                                        meeting)))
                        .orElseGet(() -> new Quantity.HowManyMeet(container, meeting));
            }
        }
    }

    /** The readings a comparison is turned into a relation by. */
    enum ComparisonReading {

        /** A form over the input's numbers against a cut. */
        AS_A_CUT,

        /** A term of the input against a place on an order it stands on. */
        ON_AN_ORDER,

        /** A form over numbers of values the body bound. */
        OVER_BOUND_VALUES,

        /** A form over numbers of an operation's arguments, which its law states a comparison of. */
        BY_A_LAW
    }

    /** A {@code Bool} a row controls compared with a truth the source settles. */
    record ATruthCompared(DecisionSubject of, boolean held) implements Derivation {

        public ATruthCompared {
            Objects.requireNonNull(of, "a truth is some subject's");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Truth(of, held);
        }
    }

    /**
     * A comparison whose answer the arithmetic settles whatever the input.
     *
     * @param named the numbers of the input the comparison was read over, whether or not they
     *              survived the cancelling: {@code a - a <= 0} is about {@code a} and cuts nothing.
     *              Empty where the reading named none of the input's own
     */
    record ACutThatCutsNothing(boolean holds, Set<NumericTerm> named) implements Derivation {

        public ACutThatCutsNothing {
            named = Set.copyOf(named);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return new Proposition.Always(holds);
        }
    }

    /**
     * {@code step}, read off an expression through names that stood for elements of containers
     * ({@code names}): what it states of a value at an element's position is about the element its
     * name stood for ({@link ReadThroughNames}).
     *
     * <p>A step and not a note beside one, so that whoever concludes the derivation — the reading
     * that tries candidates, the one that files what a body states, the one that asks again on each
     * application — concludes the same values. Told nowhere, a part at an element's position would
     * be the one value at the position, and two names for two elements of one container one value.
     */
    record ReadThrough(Derivation step, ElementsNamed names) implements Derivation {

        public ReadThrough {
            Objects.requireNonNull(step, "a step is read through names");
            if (names == null || names.isEmpty()) {
                throw new IllegalArgumentException("a step read through no name is that step");
            }
        }

        /** {@code step}, read through {@code names} — {@code step} itself where they are none. */
        public static Derivation of(Derivation step, ElementsNamed names) {
            return names.isEmpty() ? step : new ReadThrough(step, names);
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.readThrough(step, names);
        }

        /** It states what its step states, of the values the names stood for. */
        @Override
        public List<Derivation> oneOf() {
            return List.of(step);
        }
    }

    /**
     * {@code step}, what a quantifier or a count over {@code container} states of the element it
     * goes over, held to that element being its own: {@code given} are the elements the names
     * free in the call that goes over it stood for, the names it was handed from outside.
     *
     * <p>At the element's position a name it was not given is one its own closures bound, read
     * through a call inside it, and is its element whatever it was called; a name it was given is
     * another element of the container, which a statement of its element has no place for, and
     * that part is a part nothing read ({@link ReadThroughNames#ownedBy}). Held by the call that
     * knows which names it was handed, and not guessed from where a name stands.
     */
    record OfItsOwnElement(DecisionSubject container, ElementsNamed given, Derivation step)
            implements Derivation {

        public OfItsOwnElement {
            Objects.requireNonNull(container, "an element is of a container");
            Objects.requireNonNull(given, "a call was handed some names or none");
            Objects.requireNonNull(step, "what is stated of the element");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.ofItsOwnElement(container, given, step);
        }

        /** It states what its step states, of the element it goes over. */
        @Override
        public List<Derivation> oneOf() {
            return List.of(step);
        }
    }

    /**
     * {@code step}, past the names it was read through ({@link ReadThrough}) and the element it is
     * held to ({@link OfItsOwnElement}): the rule that made it, for a reader that asks which rule
     * that was.
     */
    static Derivation readOff(Derivation step) {
        Derivation out = step;
        while (true) {
            if (out instanceof ReadThrough(Derivation read, var _)) {
                out = read;
            } else if (out instanceof OfItsOwnElement(var _, var _, Derivation read)) {
                out = read;
            } else {
                return out;
            }
        }
    }

    /**
     * A part this reading took no step into, and why.
     *
     * @param couldBe what the part would be said as were there words for it, where there is such a
     *                statement ({@link Proposition.Unread#couldBe})
     */
    record Stopped(WhyUnread why, boolean fixed, Optional<Proposition.Unread.CouldBe> couldBe)
            implements Derivation {

        public Stopped {
            Objects.requireNonNull(why, "a reading stops for a reason");
            Objects.requireNonNull(couldBe, "a statement is there or it is not");
        }

        /** A part there is no statement for. */
        public Stopped(WhyUnread why, boolean fixed) {
            this(why, fixed, Optional.empty());
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.unread(this);
        }
    }

    /**
     * A statement of the elements of a container that a row cannot be asked for and that still
     * draws the lines a comparison of those elements draws.
     *
     * <p>Which lines a statement draws needs the elements to be the source's and the value asked
     * of them to be one of them. A row asked for needs more: where the container was kept by a
     * statement and the value is an element of its own, or where the container holds some of the
     * source's elements by where they stand or by what is left out, there is no one position a row
     * is asked of. So the statement is
     * {@code asked}, a part nothing read, for a reader of rows and {@code drawn} for a reader of
     * lines ({@link Conclusion#drawingLines}).
     *
     * <p>{@code drawn} is not what the statement states. Some element of what holds some of the
     * source's elements meeting a value is not some element of the source meeting it, and the
     * statement that none does says nothing of the source. It says where a line may be, and a
     * reader of lines may draw one nothing holds a row at ({@code List.take(0, xs)} holds no
     * element, and is still a line on the elements of {@code xs}). It says of an element what is
     * said of every element the source holds, so it draws the lines the statement does and may
     * draw more. Nothing may be concluded from it of which rows there are or which way the
     * statement comes out.
     *
     * @param drawn what the statement is read as where only the lines it draws are asked
     * @param asked what a reader of rows is told, which is that no row is asked for it and why
     */
    record LinesWithoutRows(Derivation drawn, Derivation asked) implements Derivation {

        public LinesWithoutRows {
            Objects.requireNonNull(drawn, "lines are drawn of some reading");
            Objects.requireNonNull(asked, "rows are not asked for some reason");
        }

        @Override
        public Proposition conclusion(Conclusion numbering) {
            return numbering.concludingLinesApart() ? numbering.of(drawn) : numbering.of(asked);
        }
    }
}
