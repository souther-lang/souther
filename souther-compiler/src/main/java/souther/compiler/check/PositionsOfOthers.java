package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The positions of what one variable of an application is that are other variables'.
 *
 * <p>Each position of a type is decided on its own, so a position something still open was read at
 * takes nothing from those beside it: what is said there is said of the variable it is, and what is
 * said anywhere else is weighed as it is where nothing is open.
 *
 * @param at a type holding the variable at each of those positions and {@link Type#NOTHING} at every
 *           other
 */
record PositionsOfOthers(Type at) {

    /**
     * Where a variable standing for {@code held}, as that was written, is others' once
     * {@code readings} say what it is, or null where it is nowhere. {@code held} is null where it
     * stands for nothing yet.
     *
     * <p>A position of {@code held} that is a variable's stays that one's. Of several variables read
     * at one, any is the one it is, since what is said there then has them be one. A variable beside
     * something it stands inside is not what is there, whichever was read first: what holds both
     * while the variable is nothing is what holds it.
     */
    static PositionsOfOthers of(Type held, List<Type> readings) {
        Type at = positions(held, readings);
        return at == null ? null : new PositionsOfOthers(at);
    }

    private static Type positions(Type held, List<Type> readings) {
        List<Type> compounds = Stream.concat(Stream.ofNullable(held), readings.stream())
                .filter(Type.Compound.class::isInstance).toList();
        if (standsAlone(held, compounds)) {
            return held;
        }
        for (Type each : readings) {
            if (standsAlone(each, compounds)) {
                return each;
            }
        }
        Type shape = compounds.stream().filter(PositionsOfOthers::holdsAVariable).findFirst()
                .orElse(null);
        if (shape == null) {
            return null;
        }
        List<List<Type>> alike = compounds.stream().filter(each -> Type.ofOneShape(shape, each))
                .map(PositionsOfOthers::children).toList();
        List<Type> holds = (held != null && Type.ofOneShape(shape, held)) ? children(held) : null;
        List<Type> come = new ArrayList<>();
        for (int i = 0; i < children(shape).size(); i++) {
            int position = i;
            Type here = positions(holds == null ? null : holds.get(i),
                    alike.stream().map(each -> each.get(position)).toList());
            come.add(here == null ? Type.NOTHING : here);
        }
        var next = come.iterator();
        Type at = Type.mapChildren(shape, _ -> next.next());
        return holdsAVariable(at) ? at : null;
    }

    private static boolean standsAlone(Type type, List<Type> compounds) {
        return type instanceof Type.MetaVar && compounds.stream()
                .noneMatch(compound -> Type.mentions(compound, type::equals));
    }

    private static List<Type> children(Type type) {
        List<Type> children = new ArrayList<>();
        Type.forEachChild(type, children::add);
        return Collections.unmodifiableList(children);
    }

    static boolean holdsAVariable(Type type) {
        return Type.mentions(type, each -> each instanceof Type.MetaVar);
    }

    /** The one variable that all of it is, or null where it is not one's. */
    Type.MetaVar whole() {
        return at instanceof Type.MetaVar one ? one : null;
    }

    Set<Type.MetaVar> variables() {
        Set<Type.MetaVar> variables = new LinkedHashSet<>();
        Type.mentions(at, each -> {
            if (each instanceof Type.MetaVar variable) {
                variables.add(variable);
            }
            return false;   // a collector, not a test: every position is visited
        });
        return Collections.unmodifiableSet(variables);
    }

    /** What {@code readings} say of each variable where it stands, one saying nothing there left
     *  out. */
    Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> said(
            List<OneTypeForAVariable.Reading> readings) {
        Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> said = new LinkedHashMap<>();
        for (OneTypeForAVariable.Reading reading : readings) {
            OneTypeForAVariable.eachPosition(at, reading.type(), (here, is, turned) -> {
                if (here instanceof Type.MetaVar variable && !(is instanceof Type.Nothing)) {
                    said.computeIfAbsent(variable, _ -> new ArrayList<>())
                            .add(new OneTypeForAVariable.Reading(is, turned != reading.taken(),
                                    reading.argument()));
                }
                return here instanceof Type.MetaVar;
            });
        }
        return Collections.unmodifiableMap(said);
    }

    /** What {@code type}, null being nothing, says where {@code variable} stands, or null where it
     *  says nothing there. */
    Type said(Type type, Type.MetaVar variable) {
        List<OneTypeForAVariable.Reading> there = type == null ? null
                : said(List.of(new OneTypeForAVariable.Reading(type, false, 0))).get(variable);
        return there == null ? null : there.getFirst().type();
    }

    /** {@code type} saying nothing at any of them. */
    Type without(Type type) {
        return without(type, at);
    }

    private static Type without(Type type, Type at) {
        return at instanceof Type.MetaVar ? Type.NOTHING
                : Type.ofOneShape(type, at) ? Type.zipped(type, at, PositionsOfOthers::without)
                        : type;
    }

    /** {@code type} with the variable at each of them. */
    Type with(Type type) {
        return with(type, at);
    }

    private static Type with(Type type, Type at) {
        return at instanceof Type.MetaVar ? at
                : Type.ofOneShape(type, at) ? Type.zipped(type, at, PositionsOfOthers::with) : type;
    }
}
