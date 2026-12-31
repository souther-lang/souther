package souther.compiler.partition;

import souther.compiler.collect.SharingMap;
import souther.compiler.meaning.OnOneElement;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.meaning.TheElementComesRound;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.types.Type;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the statements only a run checks, taken in along one way, say of the input's numbers where
 * one of them holds an element to one class and others weigh it only in their remainders.
 *
 * <p>A statement of what a division leaves of the element alone, weighed by a whole number and
 * moved by one, against a number holds the element to the numbers some classes leave; where that
 * is one class, every element the statement admits is a member of it. A statement whose
 * remainders weighing the element come round over as few elements as the members are apart
 * ({@link TheElementComesRound#inItsRemainders}) leaves at every member what it leaves at any one
 * of them, so put at a member in its remainders ({@link OnOneElement#inItsRemainders}) it is a
 * statement every run passing both meets. Where that is a remainder of the input's numbers alone
 * against a number, what it leaves of the remainder is a condition on the input
 * ({@link RowDemand.OnARemainder}), naming the statements it follows from.
 *
 * <p><b>Read along a way, and never written into a condition.</b> What follows turns on every
 * statement a row has met, so it is a fact of a way and of no condition on it: a condition held in
 * two places says the same in both, and what follows beside it may not be. A walk of a way's
 * choices takes the statements in as it comes to them ({@link #taking}), and a way chosen is
 * handed to a composer with what follows beside the statements ({@link #withWhatFollows}).
 *
 * <p>Only among the statements of one condition, which read one binding at one application
 * ({@link NamedElements}): another condition may weigh the same binding at another application, so
 * nothing here reads the two beside each other.
 *
 * <p>Only what follows, and never in place of the statements: each is still the run's to check.
 * A class that is the element's beside the input's numbers, an element of something other than
 * whole numbers, a statement that weighs the element anywhere but its remainders, or one whose
 * remainders come round over more elements than the members are apart, says nothing here. Nor
 * does a statement leaving no remainder at the class: no condition on the input says that, and the
 * run is left to find it. But classes with no element in common are statements no run passes all
 * of, whatever the input.
 */
final class RemaindersOfAnElement {

    /** Nothing taken in. */
    static final RemaindersOfAnElement NONE = new RemaindersOfAnElement(SharingMap.empty());

    private final SharingMap<Element, Said> said;

    private RemaindersOfAnElement(SharingMap<Element, Said> said) {
        this.said = said;
    }

    /** The element {@code value} is where {@code condition} reads it. */
    private record Element(ConditionOccurrence condition, Quantity.OfABinding value) {}

    /**
     * What has been said of one element.
     *
     * @param members  the class it is held to, null where none holds it
     * @param holding  the statements holding it there
     * @param weighing the statements that may leave a remainder of the input's numbers at a class
     */
    private record Said(Congruences members, List<RowDemand.ForTheRun> holding,
                        List<OnTheWay.TakenIn> weighing) {

        static final Said NOTHING = new Said(null, List.of(), List.of());

        /** What follows from {@code weighed} and the statements holding the element, or null. */
        private RowDemand.OnARemainder beside(OnTheWay.TakenIn weighed, Element element) {
            RowDemand.ForTheRun run = (RowDemand.ForTheRun) weighed.demand();
            return members == null ? null : OneReading.followsFrom(
                    new AtTheMembers(run, element.value(), members, holding),
                    () -> Optional.ofNullable(leftAt((Proposition.Compared) run.statement(),
                            element.value(), members, and(holding, run))));
        }
    }

    /** A statement put at the members of a class of an element, held there by {@code holding}. */
    record AtTheMembers(RowDemand.ForTheRun weighed, Quantity.OfABinding element,
                        Congruences members, List<RowDemand.ForTheRun> holding) {}

    /** What taking one more statement in came to. */
    sealed interface Taken {

        /** The statements with it, and what follows from it and the ones before. */
        record Held(RemaindersOfAnElement remainders, List<RowDemand.OnARemainder> follows)
                implements Taken {}

        /** {@code statements} hold an element to classes with no element in common. */
        record NoElementLeft(List<RowDemand.ForTheRun> statements) implements Taken {}
    }

    /** The element {@code demand} is a statement of, where it is one this reads: a relation, only a
     *  run checks, that weighs one element and no other, and holds it to a class or weighs it in
     *  remainders that come round. */
    static Optional<Quantity.OfABinding> readsOf(RowDemand demand) {
        return demand instanceof RowDemand.ForTheRun run
                && run.statement() instanceof Proposition.Compared stated
                ? OnOneElement.theElementOf(stated).filter(element ->
                        classOf(stated, element) != null
                                || TheElementComesRound.inItsRemainders(stated).isPresent())
                : Optional.empty();
    }

    /** The element {@code entry} is a statement of, or null where it is none this reads. */
    private static Element elementOf(OnTheWay entry) {
        return entry instanceof OnTheWay.TakenIn taken && taken.named().condition() != null
                ? readsOf(taken.demand()).map(value ->
                        new Element(taken.named().condition(), value)).orElse(null)
                : null;
    }

    /** What {@code entry} states, where it is a statement of an element this reads. */
    static Optional<Proposition> statedOfAnElement(OnTheWay entry) {
        return elementOf(entry) == null ? Optional.empty() : Optional.of(
                ((RowDemand.ForTheRun) ((OnTheWay.TakenIn) entry).demand()).statement());
    }

    /** These with {@code entry} taken in. */
    Taken taking(OnTheWay entry) {
        Element element = elementOf(entry);
        if (element == null) {
            return new Taken.Held(this, List.of());
        }
        OnTheWay.TakenIn stated = (OnTheWay.TakenIn) entry;
        RowDemand.ForTheRun run = (RowDemand.ForTheRun) stated.demand();
        Said before = Objects.requireNonNullElse(said.get(element), Said.NOTHING);
        if (before.holding().contains(run)) {
            return new Taken.Held(this, List.of());
        }
        // A statement weighing the element says something at the class it is held to by now, and
        // a class says something of every statement before it.
        Said now;
        List<OnTheWay.TakenIn> newly;
        if (classOf((Proposition.Compared) run.statement(), element.value())
                instanceof Congruences one) {
            Congruences both = before.members() == null ? one : before.members().meet(one);
            if (both == null) {
                return new Taken.NoElementLeft(and(before.holding(), run));
            }
            now = new Said(both, and(before.holding(), run), before.weighing());
            newly = now.weighing();
        } else {
            now = new Said(before.members(), before.holding(), and(before.weighing(), stated));
            newly = List.of(stated);
        }
        List<RowDemand.OnARemainder> follows = new ArrayList<>();
        for (OnTheWay.TakenIn each : newly) {
            RowDemand.OnARemainder one = now.beside(each, element);
            if (one != null) {
                follows.add(one);
            }
        }
        return new Taken.Held(new RemaindersOfAnElement(said.with(element, now)),
                Collections.unmodifiableList(follows));
    }

    private static <T> List<T> and(List<T> these, T one) {
        List<T> out = new ArrayList<>(these);
        out.add(one);
        return Collections.unmodifiableList(out);
    }

    /**
     * {@code entries}, the conditions on top of a way, with each condition on the input that
     * follows from its statements put beside the statement it follows from: the entries
     * themselves where nothing does, or where no element meets them all and no row takes the way.
     */
    static List<OnTheWay> withWhatFollows(List<OnTheWay> entries) {
        RemaindersOfAnElement all = NONE;
        for (OnTheWay each : entries) {
            if (!(all.taking(each) instanceof Taken.Held(var with, var _))) {
                return entries;
            }
            all = with;
        }
        List<OnTheWay> out = new ArrayList<>(entries.size());
        for (OnTheWay each : entries) {
            out.add(each);
            Element element = elementOf(each);
            if (element != null && each instanceof OnTheWay.TakenIn stated
                    && all.said.get(element).beside(stated, element)
                            instanceof RowDemand.OnARemainder follows) {
                OnTheWay.TakenIn put =
                        new OnTheWay.TakenIn(stated.anchor(), follows, stated.named());
                if (!entries.contains(put)) {
                    out.add(put);
                }
            }
        }
        return out.size() == entries.size() ? entries : Collections.unmodifiableList(out);
    }

    /**
     * The class {@code stated} holds {@code element} to, where it states what a division leaves of
     * the element alone, weighed by a whole number and moved by one, against a number, and that
     * leaves one remainder — or null where it states no such thing, or leaves no class.
     */
    private static Congruences classOf(Proposition.Compared stated, Quantity.OfABinding element) {
        if (!(stated instanceof Proposition.Compared(Relation.Affine affine,
                boolean holds, var _, var _))
                || !(affine.form().loneAtom() instanceof Quantity.RemainderOfADividend remainder)
                || remainder.dividend().coefs().size() != 1
                || !element.equals(remainder.dividend().coefs().keySet().iterator().next())
                || !element.type().equals(Type.INT)
                || !(remainder.dividend().coefs().get(element).wholeOrNull()
                        instanceof BigInteger weight)
                || !(remainder.dividend().constant().wholeOrNull() instanceof BigInteger moved)) {
            return null;
        }
        Rel met = affine.proposition().whenHolding(holds);
        WholeNumberRuns leaves = RowDemand.OnARemainder.meeting(affine, met);
        if (leaves == null || leaves.runs().size() != 1
                || !leaves.runs().getFirst().isOneNumber()) {
            return null;
        }
        return Congruences.solving(weight, moved.subtract(leaves.runs().getFirst().from()),
                remainder.divisor());
    }

    /**
     * What {@code stated} leaves of a remainder of the input's numbers alone with
     * {@code element} at the members of {@code members}, following from {@code from} — or null
     * where it is no such statement there, or leaves none.
     */
    private static RowDemand.OnARemainder leftAt(Proposition.Compared stated,
                                                 Quantity.OfABinding element,
                                                 Congruences members,
                                                 List<RowDemand.ForTheRun> from) {
        if (!(TheElementComesRound.inItsRemainders(stated).orElse(null)
                        instanceof TheElementComesRound round)
                || !round.element().equals(element)
                || members.modulus().mod(round.every()).signum() != 0) {
            return null;
        }
        if (!(OnOneElement.inItsRemainders(stated, element,
                LinearForm.constant(ExactRatio.of(members.residue())))
                instanceof Proposition.Compared(Relation.Affine affine, boolean holds, var _,
                        var _))
                || !(affine.form().loneAtom() instanceof Quantity.RemainderOfADividend remainder)
                || remainder.overTheInput() == null) {
            return null;
        }
        WholeNumberRuns leaves = RowDemand.OnARemainder.meeting(affine,
                affine.proposition().whenHolding(holds));
        if (leaves == null || leaves.isNone()) {
            return null;
        }
        return new RowDemand.OnARemainder(remainder, leaves, from);
    }
}
