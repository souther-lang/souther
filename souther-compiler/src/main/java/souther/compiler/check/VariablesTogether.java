package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Which variables of the applications being read are one, and all that is said of each.
 *
 * <p>Two variables standing at one position are one, and what is said there is said of it wherever
 * else it stands. One telling may show another: a variable found to be one with a second is said all
 * that the second is, and what that holds may have two more variables stand at one position. So that
 * is followed until nothing more is shown, and nothing is weighed before it is. Weighed on the way,
 * what is said of a variable would be what had been found by then, and that follows from which
 * argument is written first.
 *
 * <p>Nothing is decided here and nothing is written. Each step reads only what the steps before it
 * found, so the order of the readings decides nothing either.
 */
final class VariablesTogether {

    /**
     * What is known of a variable before this.
     *
     * @param held what it stands for, as that was written, where that has a variable in it, and null
     *             where it does not
     * @param said every reading of it so far
     */
    record Known(Type held, List<OneTypeForAVariable.Reading> said) {}

    /**
     * Variables that are one.
     *
     * @param as      the one of them the others stand for
     * @param all     every one of them, {@code as} among them
     * @param said    what was said before of any of them, or where one of them was found to stand
     * @param now     what the readings now say of them
     * @param learned whether {@code said} is more than was said of {@code as} before
     * @param others  where another variable stands in what they are, or null where none does
     * @param itself  the readings given of them now that hold them inside something more, which no
     *                type goes with; what only followed from others is not among them
     */
    record One(Type.MetaVar as, List<Type.MetaVar> all, List<OneTypeForAVariable.Reading> said,
               List<OneTypeForAVariable.Reading> now, boolean learned, PositionsOfOthers others,
               List<OneTypeForAVariable.Reading> itself) {}

    /** What a term says: how the variable was written, what was said before, or what is now. */
    private enum When { HELD, BEFORE, NOW }

    private record Term(Type type, boolean taken, When when) {}

    private final Function<Type.MetaVar, Known> known;
    private final ToIntFunction<Type.MetaVar> depth;
    private final Map<Type.MetaVar, Type.MetaVar> standsFor = new LinkedHashMap<>();
    /** What is said of each variable that stands for no other, and which argument says it. */
    private final Map<Type.MetaVar, Map<Term, Integer>> terms = new LinkedHashMap<>();
    /** The ones that stood for another before. */
    private final Set<Type.MetaVar> stood = new HashSet<>();
    private final Set<Type.MetaVar> learned = new HashSet<>();

    private VariablesTogether(Function<Type.MetaVar, Known> known,
                              ToIntFunction<Type.MetaVar> depth) {
        this.known = known;
        this.depth = depth;
    }

    /**
     * What {@code now} and what is {@code known} say of the variables of {@code now} and of those met
     * in either, one that holds another before that other. Of several that are one, the others stand
     * for one of the least {@code depth}, which outlasts them, and the same one as before. Whatever was said before is put to
     * {@code tells}, an argument of now that tells what it is said of.
     */
    static List<One> of(Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> now,
                        Function<Type.MetaVar, Known> known, ToIntFunction<Type.MetaVar> depth,
                        int tells) {
        VariablesTogether together = new VariablesTogether(known, depth);
        now.forEach((variable, readings) -> {
            together.meet(variable, tells);
            readings.forEach(reading -> {
                together.meetThoseIn(reading.type(), tells);
                together.terms.get(variable).putIfAbsent(
                        new Term(reading.type(), reading.taken(), When.NOW), reading.argument());
            });
        });
        together.follow();
        return together.all(now);
    }

    private void meet(Type.MetaVar variable, int tells) {
        if (standsFor.putIfAbsent(variable, variable) != null) {
            return;
        }
        Map<Term, Integer> of = new LinkedHashMap<>();
        terms.put(variable, of);
        Known before = known.apply(variable);
        if (before.held() != null) {
            if (before.held() instanceof Type.MetaVar) {
                stood.add(variable);
            }
            of.put(new Term(before.held(), false, When.HELD), tells);
            meetThoseIn(before.held(), tells);
        }
        before.said().forEach(reading ->
                of.putIfAbsent(new Term(reading.type(), reading.taken(), When.BEFORE), tells));
    }

    private void meetThoseIn(Type type, int tells) {
        PositionsOfOthers.variablesIn(type).forEach(variable -> meet(variable, tells));
    }

    private Type.MetaVar one(Type.MetaVar variable) {
        Type.MetaVar at = variable;
        while (!standsFor.get(at).equals(at)) {
            at = standsFor.get(at);
        }
        return at;
    }

    /** Finds what is shown by all that is said so far, and then says that, until there is no more. */
    private void follow() {
        boolean more = true;
        while (more) {
            Shown shown = new Shown(new ArrayList<>(), new ArrayList<>());
            terms.forEach((variable, said) -> look(variable, said, shown));
            more = false;
            for (Same each : shown.same) {
                more |= join(one(each.variable()), one(each.other()));
            }
            for (Also each : shown.also) {
                more |= say(one(each.variable()), each.term(), each.argument());
            }
        }
    }

    private record Same(Type.MetaVar variable, Type.MetaVar other) {}

    private record Also(Type.MetaVar variable, Term term, int argument) {}

    private record Shown(List<Same> same, List<Also> also) {}

    private boolean join(Type.MetaVar variable, Type.MetaVar other) {
        if (variable.equals(other)) {
            return false;
        }
        int outlasts = Integer.compare(depth.applyAsInt(other), depth.applyAsInt(variable));
        // One that stood for another before goes on doing so: what a function is told it takes is
        // written with the one they stand for, and is the same as long as that is.
        boolean asOther = outlasts < 0
                || (outlasts == 0 && stood.contains(variable) && !stood.contains(other));
        Type.MetaVar as = asOther ? other : variable;
        Type.MetaVar gone = asOther ? variable : other;
        standsFor.put(gone, as);
        terms.remove(gone).forEach((term, argument) -> terms.get(as).putIfAbsent(term, argument));
        learned.add(as);
        return true;
    }

    private boolean say(Type.MetaVar variable, Term term, int argument) {
        boolean first = terms.get(variable).putIfAbsent(term, argument) == null;
        if (first && term.when() == When.BEFORE) {
            learned.add(variable);
        }
        return first;
    }

    /** Looks at what is said at one position, which is all that {@code of} is, or where that is null
     *  a position inside what some variable is. */
    private void look(Type.MetaVar of, Map<Term, Integer> here, Shown shown) {
        List<Type.MetaVar> alone = alone(of, here);
        if (of != null) {
            alone.forEach(variable -> shown.same.add(new Same(of, variable)));
        } else if (!alone.isEmpty()) {
            Type.MetaVar first = alone.getFirst();
            alone.forEach(variable -> shown.same.add(new Same(first, variable)));
            here.forEach((term, argument) -> {
                if (!(term.type() instanceof Type.MetaVar) && !(term.type() instanceof Type.Nothing)
                        && (term.when() != When.HELD
                                || PositionsOfOthers.holdsAVariable(term.type()))) {
                    shown.also.add(new Also(first, term, argument));
                }
            });
            return;
        }
        inside(of, here).forEach(position -> look(null, position, shown));
    }

    /** The variables that are what stands {@code here}. One inside of which is something else said
     *  here is not: what holds it while it is nothing is what is here. */
    private List<Type.MetaVar> alone(Type.MetaVar of, Map<Term, Integer> here) {
        Set<Type.MetaVar> alone = new LinkedHashSet<>();
        for (Term term : here.keySet()) {
            if (term.type() instanceof Type.MetaVar variable && !one(variable).equals(of)
                    && here.keySet().stream().noneMatch(beside ->
                            beside.type() instanceof Type.Compound
                                    && holds(beside.type(), one(variable)))) {
                alone.add(one(variable));
            }
        }
        return List.copyOf(alone);
    }

    /** What is said at each position inside what is said {@code here}, where a variable stands in
     *  any of it. */
    private List<Map<Term, Integer>> inside(Type.MetaVar of, Map<Term, Integer> here) {
        List<Term> compounds = here.keySet().stream()
                .filter(term -> term.type() instanceof Type.Compound && says(of, term.type()))
                .toList();
        Type shape = compounds.stream().map(Term::type).filter(PositionsOfOthers::holdsAVariable)
                .findFirst().orElse(null);
        if (shape == null) {
            return List.of();
        }
        List<Map<Term, Integer>> positions = new ArrayList<>();
        Type.forEachChild(shape, _ -> positions.add(new LinkedHashMap<>()));
        for (Term term : compounds) {
            if (Type.ofOneShape(shape, term.type())) {
                int argument = here.get(term);
                int taking = term.type() instanceof Type.FnOf function ? function.params().size() : 0;
                int[] at = {0};
                Type.forEachChild(term.type(), held -> {
                    positions.get(at[0]).putIfAbsent(new Term(held,
                            (at[0] < taking) != term.taken(), term.when()), argument);
                    at[0]++;
                });
            }
        }
        return Collections.unmodifiableList(positions);
    }

    /** Whether {@code type} says what {@code of} is. One holding it does not: a list of itself is a
     *  value that would have to hold itself. */
    private boolean says(Type.MetaVar of, Type type) {
        return of == null || !holds(type, of);
    }

    /** Whether {@code variable} stands in {@code type}, or in what one standing there is. */
    private boolean holds(Type type, Type.MetaVar variable) {
        return holds(type, variable, new HashSet<>());
    }

    private boolean holds(Type type, Type.MetaVar variable, Set<Type.MetaVar> through) {
        return Type.mentions(type, each -> each instanceof Type.MetaVar held
                && (one(held).equals(variable) || (through.add(one(held))
                        && terms.get(one(held)).keySet().stream()
                                .anyMatch(term -> holds(term.type(), variable, through)))));
    }

    private List<One> all(Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> now) {
        Map<Type.MetaVar, List<Type.MetaVar>> ones = new LinkedHashMap<>();
        standsFor.keySet().forEach(variable ->
                ones.computeIfAbsent(one(variable), _ -> new ArrayList<>()).add(variable));
        Map<Type.MetaVar, One> found = new LinkedHashMap<>();
        ones.forEach((as, all) -> {
            Type at = whereOthersStand(as, terms.get(as));
            found.put(as, new One(as, Collections.unmodifiableList(all),
                    said(as, When.BEFORE), said(as, When.NOW), learned.contains(as),
                    at == null ? null : new PositionsOfOthers(at),
                    all.stream().flatMap(each -> now.getOrDefault(each, List.of()).stream())
                            .filter(reading -> !(reading.type() instanceof Type.MetaVar)
                                    && !says(as, reading.type())).toList()));
        });
        List<One> last = new ArrayList<>();
        Set<Type.MetaVar> placed = new HashSet<>();
        found.keySet().forEach(as -> placeAfterThoseItHolds(as, found, placed, last));
        return Collections.unmodifiableList(last.reversed());
    }

    private static void placeAfterThoseItHolds(Type.MetaVar as, Map<Type.MetaVar, One> found,
                                               Set<Type.MetaVar> placed, List<One> last) {
        if (!placed.add(as)) {
            return;
        }
        One one = found.get(as);
        if (one.others() != null) {
            one.others().variables()
                    .forEach(held -> placeAfterThoseItHolds(held, found, placed, last));
        }
        last.add(one);
    }

    private List<OneTypeForAVariable.Reading> said(Type.MetaVar as, When when) {
        List<OneTypeForAVariable.Reading> said = new ArrayList<>();
        terms.get(as).forEach((term, argument) -> {
            if (term.when() == when && !(term.type() instanceof Type.MetaVar)
                    && says(as, term.type())) {
                said.add(new OneTypeForAVariable.Reading(term.type(), term.taken(), argument));
            }
        });
        return Collections.unmodifiableList(said);
    }

    /** A type with the variable standing at each position of what is said {@code here} that one does,
     *  and {@link Type#NOTHING} at every other, or null where none does. */
    private Type whereOthersStand(Type.MetaVar of, Map<Term, Integer> here) {
        if (of == null) {
            List<Type.MetaVar> alone = alone(null, here);
            if (!alone.isEmpty()) {
                return alone.getFirst();
            }
        }
        List<Type> come = new ArrayList<>();
        for (Map<Term, Integer> position : inside(of, here)) {
            Type at = whereOthersStand(null, position);
            come.add(at == null ? Type.NOTHING : at);
        }
        if (come.stream().noneMatch(PositionsOfOthers::holdsAVariable)) {
            return null;
        }
        Type shape = here.keySet().stream().map(Term::type)
                .filter(type -> type instanceof Type.Compound && says(of, type)
                        && PositionsOfOthers.holdsAVariable(type)).findFirst().orElseThrow();
        var next = come.iterator();
        return Type.mapChildren(shape, _ -> next.next());
    }
}
