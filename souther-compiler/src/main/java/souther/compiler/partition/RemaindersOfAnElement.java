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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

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
 * <p>Only among statements of one value ({@link OneValue}), and each statement put at a class
 * once: a class held to fewer elements leaves what it left, so a statement that said something of
 * the input is not asked again as the class narrows, and what it said names the statements that
 * held the element when it did.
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

    private final SharingMap<OneValue.OfARun, Said> said;

    private RemaindersOfAnElement(SharingMap<OneValue.OfARun, Said> said) {
        this.said = said;
    }

    /**
     * What has been said of one element.
     *
     * @param members the class it is held to, null where none holds it
     * @param holding the statements holding it there, each of which left it fewer elements
     * @param waiting the statements weighing it that leave no remainder of the input's numbers at
     *                the class, and may at one of fewer elements
     */
    private record Said(Congruences members, List<OnTheWay.TakenIn> holding,
                        List<OnTheWay.TakenIn> waiting) {

        static final Said NOTHING = new Said(null, List.of(), List.of());
    }

    /** A statement put at the members of a class of an element. */
    record AtTheMembers(RowDemand.ForTheRun weighed, Quantity.OfABinding element,
                        Congruences members) {}

    /** What taking one more statement in came to. */
    sealed interface Taken {

        /** The statements with it, and what now follows from each of those weighing the element,
         *  which followed from none before. */
        record Held(RemaindersOfAnElement remainders,
                    Map<OnTheWay.TakenIn, RowDemand.OnARemainder> follows) implements Taken {}

        /** {@code statements} hold an element to classes with no element in common. */
        record NoElementLeft(List<OnTheWay.TakenIn> statements) implements Taken {}
    }

    /** The element {@code demand} is a statement of, where it is one this reads: a relation, only a
     *  run checks, that weighs one element and no other, and holds it to a class or weighs it in
     *  remainders that come round. */
    static Optional<Quantity.OfABinding> readsOf(RowDemand demand) {
        return (demand instanceof RowDemand.ForTheRun run
                && run.statement() instanceof Proposition.Compared stated)
                ? OnOneElement.theElementOf(stated).filter(element ->
                        classOf(stated, element) != null
                                || TheElementComesRound.inItsRemainders(stated).isPresent())
                : Optional.empty();
    }

    /** The element {@code entry} is a statement of, or null where it is none this reads. */
    static OneValue.OfARun elementOf(OnTheWay entry) {
        return entry instanceof OnTheWay.TakenIn(var _, RowDemand.ForTheRun _, var named, var _)
                ? named.ofARun() : null;
    }

    /** These with {@code entry} taken in. */
    Taken taking(OnTheWay entry) {
        OneValue.OfARun element = elementOf(entry);
        if (element == null) {
            return new Taken.Held(this, Map.of());
        }
        OnTheWay.TakenIn stated = (OnTheWay.TakenIn) entry;
        RowDemand.ForTheRun run = (RowDemand.ForTheRun) stated.demand();
        Said before = Objects.requireNonNullElse(said.get(element), Said.NOTHING);
        Congruences members = before.members();
        List<OnTheWay.TakenIn> holding = before.holding();
        List<OnTheWay.TakenIn> asked = List.of(stated);
        List<OnTheWay.TakenIn> waiting = new ArrayList<>(before.waiting());
        if (classOf((Proposition.Compared) run.statement(), element.binding())
                instanceof Congruences one) {
            holding = and(holding, stated);
            members = members == null ? one : members.meet(one);
            if (members == null) {
                return new Taken.NoElementLeft(holding);
            }
            if (members.equals(before.members())) {
                return new Taken.Held(this, Map.of());
            }
            asked = before.waiting();
            waiting.clear();
        }
        Map<OnTheWay.TakenIn, RowDemand.OnARemainder> follows = new LinkedHashMap<>();
        for (OnTheWay.TakenIn each : asked) {
            Optional<RowDemand.OnARemainder> left = members == null ? Optional.empty()
                    : leftAt(new AtTheMembers((RowDemand.ForTheRun) each.demand(),
                            element.binding(), members));
            if (left.isPresent()) {
                follows.put(each, new RowDemand.OnARemainder(left.get().remainder(),
                        left.get().leaves(), and(holding, each)));
            } else {
                waiting.add(each);
            }
        }
        return new Taken.Held(new RemaindersOfAnElement(said.with(element,
                new Said(members, holding, Collections.unmodifiableList(waiting)))),
                Collections.unmodifiableMap(follows));
    }

    private static <T> List<T> and(List<T> these, T one) {
        List<T> out = new ArrayList<>(these);
        out.add(one);
        return Collections.unmodifiableList(out);
    }

    /**
     * What the conditions on top of one way come to.
     *
     * @param follows  what follows from each statement, in the order it came to follow
     * @param closedBy the statements no element meets all of, which leave nothing to follow, or
     *                 none
     */
    record Along(Map<OnTheWay, RowDemand.OnARemainder> follows,
                 List<OnTheWay.TakenIn> closedBy) {}

    /** What {@code entries}, the conditions on top of a way, come to. */
    static Along along(List<OnTheWay> entries) {
        RemaindersOfAnElement all = NONE;
        Map<OnTheWay, RowDemand.OnARemainder> follows = new LinkedHashMap<>();
        for (OnTheWay each : entries) {
            switch (all.taking(each)) {
                case Taken.NoElementLeft(var statements) -> {
                    return new Along(Map.of(), statements);
                }
                case Taken.Held(var with, var now) -> {
                    all = with;
                    follows.putAll(now);
                }
            }
        }
        return new Along(Collections.unmodifiableMap(follows), List.of());
    }

    /**
     * {@code entries}, the conditions on top of a way, with each condition on the input that
     * follows from its statements put beside the statement it follows from: the entries
     * themselves where nothing does, or where no element meets them all and no row takes the way.
     */
    static List<OnTheWay> withWhatFollows(List<OnTheWay> entries) {
        return beside(entries, along(entries).follows());
    }

    /** {@code entries} with what {@code follows} from each put beside it. */
    static List<OnTheWay> beside(List<OnTheWay> entries,
                                 Map<OnTheWay, RowDemand.OnARemainder> follows) {
        if (follows.isEmpty()) {
            return entries;
        }
        // Where a statement stands twice, what follows from it is put beside the first.
        Set<OnTheWay> out = new LinkedHashSet<>();
        for (OnTheWay each : entries) {
            out.add(each);
            if (each instanceof OnTheWay.TakenIn stated && follows.containsKey(each)) {
                out.add(new OnTheWay.TakenIn(stated.anchor(), follows.get(each),
                        stated.named().of(null)));
            }
        }
        return List.copyOf(out);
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

    /** What a statement leaves of a remainder of the input's numbers alone at the members of a
     *  class, or empty where it is no such statement there, or leaves none. */
    private static Optional<RowDemand.OnARemainder> leftAt(AtTheMembers at) {
        return OneReading.leftAt(at, () -> Optional.ofNullable(leftAt(
                (Proposition.Compared) at.weighed().statement(), at.element(), at.members())));
    }

    /** {@link #leftAt(AtTheMembers)}, worked out, or null. */
    private static RowDemand.OnARemainder leftAt(Proposition.Compared stated,
                                                 Quantity.OfABinding element,
                                                 Congruences members) {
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
        return new RowDemand.OnARemainder(remainder, leaves);
    }
}
