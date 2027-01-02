package souther.compiler.check;

import souther.compiler.semantics.ArgumentsStand;
import souther.compiler.semantics.DefinitionCase;
import souther.compiler.core.Core;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.identity.DecidedByTheRest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * A value that is one of several: which several, and what decides each one.
 *
 * <p>One question with one answer. It was asked in four places and each wrote its own list — the
 * search for a split in a value position, the reading of what a split's arms are, the test of
 * whether a node is one, and the recording of what a value was computed from. All four said
 * {@code if} and {@code match}, and none said an attempted construction, which answers what it
 * built where its invariant held and what it departs with where it did not. So an attempt was a
 * value with a name and nothing recorded about the values it is one of, which is what
 * {@link Derivation.Chosen} was made for, standing under a third spelling.
 *
 * <p><b>Not every choice is written as one.</b> An operation the library defines by cases answers one
 * of the values it was given — {@code Int.min(a, b)} is {@code a} or it is {@code b} — and which it
 * is, is decided by how the arguments stand. Where the table saying so is read is here, so that a
 * call is one of these for every reader at once: it was read at one reader only, and a value written
 * where no clause stood over it came out of the walk with no range at all (#974).
 *
 * <p><b>What decides an arm is named here and read nowhere.</b> {@link Decides} is the node that
 * decides — a condition and which way it went, a case of a sum, an attempt that held or departed,
 * the arguments standing as a definition's case names — and this puts no interpretation on it. What
 * such a node means is asked of it in two places, and they ask different questions: what choosing the
 * arm <em>binds</em> is {@link Terms#choosing}'s answer, because what a binder denotes is that
 * class's throughout; what choosing it <em>settles</em> is {@link Conditions#settledBy}'s, where a
 * relation is stated, and needs a domain to come to anything. Keeping the two apart is what lets a
 * reader that only wants the values have them, while a reader that wants more is handed the node
 * rather than going back to the tree to find it for itself.
 *
 * <p>Which is also where a reader is made to stop. {@link Kind} on its own stops nobody: it is a
 * label, and a kind nothing produces is inert — adding one and answering for it compiles, and
 * should. What a new choice really needs is a case in {@link #of}, and then a way for each of its
 * arms to be decided. So the sum to switch over is {@link Decides}, which is what a reader has to
 * interpret to do anything at all, and a new way of deciding an arm fails exhaustiveness at every
 * such reader until it is handled. Every reader of it switches, and none tests for the arm it knows:
 * a reader written as an {@code instanceof} is one a new way of deciding passes straight through,
 * answering that nothing is settled where nobody has yet said what is.
 *
 * <p>That distinction is this class's own history. The forcing was first put on {@link Kind}, at a
 * reader that did not open anything, and a kind could be declared a split while no reader opened
 * one — a tripwire that read as holding, which is worse than none, since the words claimed it.
 *
 * <p><b>What a split asks is not here.</b> A split is what a walk over paths makes of a choice, and
 * it needs the one node deciding between the arms in order to read it where it stands. That node is
 * not something every choice has: {@code Int.min(a, b)} is decided by how two arguments stand and by
 * no expression written anywhere. Held here as a component, it was a field standing empty for such a
 * choice — the over-generalisation kept rather than answered — so it is projected out of
 * {@link Decides} by the reader that opens splits, which has an arm per way of deciding and stops at
 * the ways it does not open.
 */
public record Choice(Kind kind, List<Arm> arms) {

    /** What is being chosen between, for a reader whose answer differs by which it is. Named after
     * what decides the choice rather than after the syntax, since that is what a reader wanting more
     * than the values is asking about. */
    public enum Kind {

        /** A condition decides, and the values are its two branches. */
        A_CONDITION,

        /** Which case the scrutinee is decides, and the values are the arms' bodies. */
        A_CASE,

        /** Whether a construction's invariant held decides, and the values are what is answered
         * where it did and where it did not. */
        AN_ATTEMPT,

        /** How the arguments stand decides, and the values are the arguments the library's own
         * definition answers in each of its cases. */
        THE_ARGUMENTS
    }

    /** One value a choice may answer, and the node that decides it is the one. */
    public record Arm(Core answers, Decides decidedBy) {}

    /**
     * One case of the definition an operation is written in, in the values a call of it was
     * given: the arithmetic over them it answers, and how they stand for it to be reached. Lowered
     * out of the table's own way of naming an argument, as an arm is.
     */
    public record ADefinitionCase(LinearForm<Core> answers, List<FormsStand> given) {

        public ADefinitionCase {
            given = List.copyOf(given);
        }
    }

    /** Two forms of the values a call was given standing in a relation: {@code left rel right}. */
    public record FormsStand(LinearForm<Core> left, Rel rel, LinearForm<Core> right) {}

    /** Two values standing in a relation, as the values themselves. What a case of a library
     * definition is reached under, lowered out of the table's own way of naming an argument: a
     * reader below this asks what the relation says of two values, and not which position of which
     * call they arrived at. */
    public record ArgumentRelation(Core left, Rel rel, Core right) {}

    /**
     * What decides one arm, as the node that decides it.
     *
     * <p>Sealed, and one arm per way an arm is chosen rather than one per kind of choice: an attempt
     * that held and an attempt that departed are decided by different things and settle different
     * things, so a reader treating them alike would have to tell them apart again.
     */
    public sealed interface Decides {

        /** Which arm of its choice this decides, in the order {@link Choice#arms} holds them. */
        int part();

        /** The condition of {@code fork} held, or it did not. The fork travels with it: the arm it
         *  decides is the fork's, and an arm is where a run through the condition is seen. */
        record ACondition(Core.If fork, boolean holding) implements Decides {

            /** The condition that held or did not. */
            public Core cond() {
                return fork.cond();
            }

            @Override
            public int part() {
                return holding ? 0 : 1;
            }
        }

        /** The value {@code match} matches is one of the cases its arm {@code part} names, and of
         * none an arm before it does. The match travels with it: what an arm binds is the value
         * already there, refined to the case, and which cases are left to an arm is said by the
         * ones before. */
        record ACase(Core.Match match, int part) implements Decides {

            /** The arm taken. */
            public Core.Case arm() {
                return match.cases().get(part);
            }

            /** The value matched. */
            public Core scrutinee() {
                return match.scrutinee();
            }
        }

        /** The attempt's invariant held, so the value was built and its {@code as} name stands for
         * it. */
        record ItWasBuilt(Core.IfConstructed attempt) implements Decides {

            @Override
            public int part() {
                return 0;
            }
        }

        /** The attempt's invariant did not hold, so this departure was taken and nothing was
         * built. */
        record ItDeparted(Core.IfConstructed attempt, int part) implements Decides {

            /** The departure taken: the arm where the value was built is before every one. */
            public Core.ElseArm on() {
                return attempt.els().get(part - 1);
            }

            /**
             * Whether this departure is the one taken where {@code clause} is the first clause not
             * to hold: a departure naming a clause answers that clause, and one naming none answers
             * every clause no other departure of the attempt names.
             */
            public boolean answers(Clause.Ref clause) {
                Optional<ClauseName> naming = on().clause().map(ClauseName::new);
                if (naming.isPresent()) {
                    return clause.name().equals(naming);
                }
                return clause.name().map(name -> attempt.els().stream().noneMatch(arm ->
                        arm.clause().map(ClauseName::new).equals(Optional.of(name))))
                        .orElse(true);
            }
        }

        /**
         * The arguments stand as one case of the library's definition names, so the operation
         * answers what that case answers.
         *
         * <p>The relations and nothing about the call they were read off. Which argument of an
         * operation a rule meant is a question the table has already been asked
         * ({@link DischargeRules#chosenBy}), and a reader given the call and the row would be asking
         * it a second time — one table with two readers, which is what putting the arms here is for.
         */
        record ByArgumentRelations(int part, List<ArgumentRelation> relations)
                implements Decides {

            public ByArgumentRelations {
                relations = List.copyOf(relations);
            }
        }

        /**
         * What the arm this decides calls the value the choice was decided by, or null where it
         * names none: what an attempt built, or what a {@code match} was given. Worked out in
         * deciding the choice, so nothing of it is worked out in the arm.
         */
        default Core.Binder binds() {
            return switch (this) {
                case ItWasBuilt(Core.IfConstructed attempt) -> attempt.binder();
                case ACase matched -> matched.arm().binder();
                case ACondition _ -> null;
                case ItDeparted _ -> null;
                case ByArgumentRelations _ -> null;
            };
        }

        // One place makes each of these, and it is here. An arm is decided by the node it is
        // written under, and the node is what says which way of deciding it is: a walk that
        // spelled the record out for itself would be a second account of which arm of which node
        // decides what, agreeing with this one until a node gained a way of being entered.

        /** What decides the arm of {@code iff} taken where its condition comes out
         *  {@code holding}. */
        static ACondition ofCondition(Core.If iff, boolean holding) {
            return new ACondition(iff, holding);
        }

        /** What decides arm {@code part} of {@code match}. Asked of the {@code match} and not of
         *  its scrutinee, so that an arm is never paired with a node other than the one it stands
         *  in. */
        static ACase ofCase(Core.Match match, int part) {
            return new ACase(match, part);
        }

        /** What decides the success arm of {@code attempt}. */
        static ItWasBuilt ofBuilt(Core.IfConstructed attempt) {
            return new ItWasBuilt(attempt);
        }

        /** What decides the departure of {@code attempt} written {@code which}th, from nought. */
        static ItDeparted ofDeparture(Core.IfConstructed attempt, int which) {
            return new ItDeparted(attempt, 1 + which);
        }
    }

    public Choice {
        arms = List.copyOf(arms);
        if (arms.isEmpty()) {
            throw new IllegalArgumentException(kind + " is a value that is one of several and it was"
                    + " given none to be one of");
        }
    }

    /**
     * A value that is a choice, held with that choice.
     *
     * <p>For a reader that finds a choice in one place and reads its arms in another. Made only by
     * {@link #node}, out of the value itself, so what a holder reads the arms of is the value it
     * holds: a name standing for the choice, or any other value that is none, cannot be put in
     * one.
     */
    public static final class Node {

        private final Core value;
        @DecidedByTheRest
        private final Choice choice;

        private Node(Core value, Choice choice) {
            this.value = value;
            this.choice = choice;
        }

        /** The value, as it was handed. */
        public Core value() {
            return value;
        }

        /** The choice it is. */
        public Choice choice() {
            return choice;
        }

        /** The same value: the choice is read off it, and is the same with it. */
        @Override
        public boolean equals(Object other) {
            return other instanceof Node that && value.equals(that.value);
        }

        @Override
        public int hashCode() {
            return value.hashCode();
        }
    }

    /** {@code value} with the choice it is, or null where it answers one value. */
    public static Node node(Core value) {
        Choice choice = of(Core.withoutStanding(value));
        return choice == null ? null : new Node(value, choice);
    }

    /**
     * The choice {@code e} is, or null where {@code e} answers one value.
     *
     * <p>Read off the node and not off what stands in it. An arm that is itself a choice is a choice
     * standing in an arm, which is what a reader of the arms finds when it reads them; flattening
     * the two here would answer about a value nothing is written at.
     *
     * <p>A call is asked of the table rather than of its shape. What every value written at an
     * {@code if} has in common is being one of two; what a call answers depends on the operation,
     * and for all but a few of them it is one value.
     */
    public static Choice of(Core e) {
        return switch (e) {
            case Core.If iff -> new Choice(Kind.A_CONDITION, List.of(
                    new Arm(iff.then(), Decides.ofCondition(iff, true)),
                    new Arm(iff.els(), Decides.ofCondition(iff, false))));
            case Core.Match m -> new Choice(Kind.A_CASE, IntStream.range(0, m.cases().size())
                    .mapToObj(part -> new Arm(m.cases().get(part).body(), Decides.ofCase(m, part)))
                    .toList());
            case Core.IfConstructed ic -> new Choice(Kind.AN_ATTEMPT, attempted(ic));
            case Core.PreservedCall call -> defined(call);
            case null, default -> null;
        };
    }

    /**
     * What decides arm {@code part} of {@code fork}.
     *
     * <p>For a reader that holds a fork and which of its arms, and needs the node deciding it. Asked
     * here rather than handed in beside the pair, because a way of deciding passed beside a fork and
     * an arm is a third value that has to agree with the other two, and nothing would say which of
     * them to believe where it did not: a rule named after one departure and seen at another arm.
     *
     * @throws IllegalArgumentException where {@code fork} is not a choice or has no such arm
     */
    public static Decides decidingArm(Core fork, int part) {
        Choice choice = of(fork);
        if (choice == null || part < 0 || part >= choice.arms().size()) {
            throw new IllegalArgumentException("arm " + part + " of a "
                    + (fork == null ? "missing node" : fork.getClass().getSimpleName() + " at "
                            + fork.pos())
                    + " is no arm of a choice");
        }
        return choice.arms().get(part).decidedBy();
    }

    /** What an attempt answers: the value built where its invariant held, and what is taken where it
     * did not — one departure per clause the attempt names, and each of them a value of its own. */
    private static List<Arm> attempted(Core.IfConstructed ic) {
        List<Arm> out = new ArrayList<>();
        out.add(new Arm(ic.then(), Decides.ofBuilt(ic)));
        for (int which = 0; which < ic.els().size(); which++) {
            out.add(new Arm(ic.els().get(which).body(), Decides.ofDeparture(ic, which)));
        }
        return out;
    }

    /**
     * The cases {@code call}'s operation is defined in, in the values the call was given — or an
     * empty list where it is defined in none.
     *
     * <p>Every case of the definition, whatever it answers: where each is one of the values and
     * chosen by how two of them stand, the same cases are the arms of the choice the call is
     * ({@link #of}), and a reader taking the call as that choice does not read them here as well.
     */
    public static List<ADefinitionCase> casesOf(Core.PreservedCall call) {
        List<ADefinitionCase> out = new ArrayList<>();
        for (DefinitionCase<DeclaredArgument> one : DischargeRules.chosenBy(call)) {
            List<FormsStand> given = new ArrayList<>(one.given().size());
            for (ArgumentsStand<DeclaredArgument> stands : one.given()) {
                LinearForm<Core> left = atTheCall(stands.left(), call);
                LinearForm<Core> right = atTheCall(stands.right(), call);
                if (left == null || right == null) {
                    return List.of();
                }
                given.add(new FormsStand(left, stands.rel(), right));
            }
            LinearForm<Core> answers = atTheCall(one.answers(), call);
            if (answers == null) {
                return List.of();
            }
            out.add(new ADefinitionCase(answers, given));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * {@code form}, each argument it names written as the value {@code call} was given there, as
     * the form's own arithmetic puts it together ({@link LinearForm#over}): two arguments given
     * one value are that value, weighed by their weights added, and none where those come to
     * nought. Null where the arithmetic holds no number of it, and then no case of the definition
     * is read at this call, as none can be read in part.
     */
    private static LinearForm<Core> atTheCall(LinearForm<DeclaredArgument> form,
                                              Core.PreservedCall call) {
        return form.over(argument -> LinearForm.atom(CallArguments.of(argument, call)));
    }

    /**
     * The cases {@code call}'s operation is defined in, as arms, or null where it is defined in none.
     *
     * <p>The table is read through once, here, and what comes out of it is written in the values the
     * call was given. A reader below this one asks what a relation says of two values, which is a
     * question about the program; which argument of which operation those values arrived as is a
     * question about the library, and it is answered by the time an arm exists.
     */
    private static Choice defined(Core.PreservedCall call) {
        List<DefinitionCase<DeclaredArgument>> defined = DischargeRules.chosenBy(call);
        if (defined.isEmpty()) {
            return null;
        }
        // An arm is one of the values the call was given, chosen by how two of them stand. A case
        // answering arithmetic over them, or reached by one standing against a constant, is no
        // value written at the call, and an operation written in such cases is no choice between
        // its arguments: it is read case by case where it is read at all.
        if (!defined.stream().allMatch(DefinitionCase::choosesAnArgument)) {
            return null;
        }
        List<Arm> arms = new ArrayList<>(defined.size());
        for (DefinitionCase<DeclaredArgument> one : defined) {
            List<ArgumentRelation> relations = new ArrayList<>(one.given().size());
            for (ArgumentsStand<DeclaredArgument> stands : one.given()) {
                relations.add(new ArgumentRelation(
                        CallArguments.of(ArgumentsStand.theArgument(stands.left()), call),
                        stands.rel(),
                        CallArguments.of(ArgumentsStand.theArgument(stands.right()), call)));
            }
            arms.add(new Arm(CallArguments.of(ArgumentsStand.theArgument(one.answers()), call),
                    new Decides.ByArgumentRelations(arms.size(), relations)));
        }
        return new Choice(Kind.THE_ARGUMENTS, arms);
    }
}
