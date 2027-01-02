package souther.compiler.partition;

import souther.compiler.check.AffineForms;
import souther.compiler.check.Location;
import souther.compiler.check.ScopeStep;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.NameMet;
import souther.compiler.inputs.ReadMeaning;
import souther.compiler.meaning.Quantity;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which data a number is read out of: the one place that decides it.
 *
 * <p>A number a comparison is held against is data when it is a field of something the model
 * holds — a table a helper was handed, a record a call was given — and what tells two such numbers
 * apart is the data, never the number. The data is a {@link Location}: the binding it is rooted at
 * and the fields read from there, which is how the rest of the compiler says where a value is.
 *
 * <p>What a name stands for is read from where it was given, however many names that takes: a
 * parameter of a helper is the argument it was handed, so the same table under another name, or
 * passed from two calls, is the root it was bound at and not the parameter of each call. A field
 * read off a value is the origin of the value with the field added, to any depth, so a record of
 * tables names each of them apart. What a walk handed an element is the container it took it from,
 * with a step into an element, so a column of a table is the table and its column. A value a
 * condition or a {@code match} chooses is one of the values its arms are, which is more than one
 * origin and is said so — unless an arm is no place, and then it is a value of its own.
 *
 * <p>What a number is made of is the arithmetic's to say ({@link AffineForms.Consumed}): it tells
 * where it took a value, written or folded, and this answers where each of those is read out of.
 * What the arithmetic can take as a value is its own list, and this keeps none. A name given a
 * value that is no place — a literal, a call — is the root: it is the data, and there is nothing
 * further to follow. A value that names none is no origin, and a number with no origin is told
 * apart from nothing.
 */
final class DataOrigins {

    /** The step into an element of a container, which no field is spelled as. */
    private static final String ELEMENT = "[element]";

    private final InputReading read;

    /** The arithmetic a bound is read as a number by, which says what a number is made of. */
    private final AffineForms.Reading<Quantity, InputReads> arithmetic;

    /** What each root binding is called, for a reader; no part of which data it is. */
    private final Map<BindingId, String> called = new LinkedHashMap<>();

    DataOrigins(InputReading read, AffineForms.Reading<Quantity, InputReads> arithmetic) {
        this.read = read;
        this.arithmetic = arithmetic;
    }

    /** The data the numbers of {@code number} are read out of, in {@code reads}, and none where it
     *  is read out of none. */
    BoundHeldIn ofTheNumbersIn(Core number, InputReads reads) {
        Set<Location> origins = new LinkedHashSet<>();
        // What the number was made of is what the arithmetic that decided it took as a value, so it
        // is asked of that and this answers only where each of those was read out of.
        AffineForms.outcome(number, reads, arithmetic, new AffineForms.Consumed<>() {
            @Override
            public void read(Core expression, InputReads at) {
                origins.addAll(readAt(expression, at));
            }

            @Override
            public void written(Core expression, InputReads at) {
                origins.addAll(writtenAt(expression, at, Set.of()));
            }
        });
        return origins.isEmpty() ? null
                : new BoundHeldIn(List.copyOf(finest(origins)), called);
    }

    /**
     * The places read, less each one a field of it was read out of as well: a record is read to
     * read a field of it, and the number is the field's. What is left of a place is where nothing
     * finer was read — an element that is itself the number.
     */
    private static Set<Location> finest(Set<Location> places) {
        Set<Location> out = new LinkedHashSet<>();
        for (Location each : places) {
            boolean readFurther = places.stream().anyMatch(other -> !other.equals(each)
                    && other.root().equals(each.root())
                    && other.path().size() > each.path().size()
                    && other.path().subList(0, each.path().size()).equals(each.path()));
            if (!readFurther) {
                out.add(each);
            }
        }
        return out;
    }

    /**
     * Where a place the evaluation read is read out of: a field of some data, or an element of a
     * container. A name that is neither is nothing here, since the evaluation went on from what it
     * stands for and told what it read there.
     *
     * <p>Asked of what was read and not of what is written around it, so a value nothing evaluated
     * is no data of the number, and a name that stands for several values is told before it is
     * expanded to them.
     */
    private Set<Location> readAt(Core expression, InputReads at) {
        return switch (Core.withoutStanding(expression)) {
            case Core.FieldAccess field -> originsOf(field, at, Set.of());
            case Core.FieldProjection projection -> originsOf(projection, at, Set.of());
            case Core.Read name -> at.containersTheElementCameFrom(name).isEmpty() ? Set.of()
                    : originsOf(name, at, Set.of());
            default -> Set.of();
        };
    }

    /**
     * Where a value the evaluation ended in is read out of: found by following the names from
     * {@code leaf}, which is the one thing the evaluation did not do and so is done here, and
     * nothing where it is a value of no place, which a literal is.
     *
     * <p>{@code onPath} is the bindings this is inside of, which is what a cycle is.
     */
    private Set<Location> writtenAt(Core leaf, InputReads at, Set<NameMet> onPath) {
        return switch (Core.withoutStanding(leaf)) {
            case Core.FieldAccess field -> originsOf(field, at, onPath);
            case Core.FieldProjection projection -> originsOf(projection, at, onPath);
            case Core.Read name -> onPath.contains(at.met(name.binding())) ? Set.of()
                    : !at.containersTheElementCameFrom(name).isEmpty()
                            ? originsOf(name, at, onPath)
                            : writtenAtWhatNameWasGiven(name, at, onPath);
            default -> Set.of();
        };
    }

    private Set<Location> writtenAtWhatNameWasGiven(Core.Read name, InputReads at,
                                                    Set<NameMet> onPath) {
        return at.meaningOf(name, read.rules().symbols(), read.rules().newtypes())
                instanceof ReadMeaning.Through through
                ? writtenAt(through.denotes().value(), through.denotes().at(),
                        with(onPath, at.met(name.binding())))
                : Set.of();
    }

    private Set<Location> originsOf(Core value, InputReads at, Set<NameMet> onPath) {
        return switch (Core.withoutStanding(value)) {
            case Core.Read name -> ofAName(name, at, onPath);
            case Core.FieldAccess field -> deeper(originsOf(field.target(), at, onPath),
                    field.target().type(), field.field());
            case Core.FieldProjection projection -> {
                Set<Location> out = originsOf(projection.base(), at, onPath);
                Type from = projection.base().type();
                for (Core.FieldProjection.Step each : projection.steps().inOrder()) {
                    out = deeper(out, from, each.field());
                    from = each.type();
                }
                yield out;
            }
            // The value of a node that chooses or binds is what is in the children the scope steps
            // say are its answer, each read under the names in force there: the names a step goes
            // through are {@link ScopeStep}'s to say, and this keeps no list of its own.
            case Core.If _, Core.Match _, Core.IfConstructed _, Core.LetIn _ ->
                    answeredBy(Core.withoutStanding(value), at, onPath);
            default -> Set.of();
        };
    }

    /**
     * The origins of what {@code node} answers with: the body of a binding, or whichever arm a
     * condition chooses — all of theirs together, and none where any one of them has no place. A
     * value one arm of which is built where it stands, or computed, is a value of its own, and the
     * places of the others say only some of what it may be; the name it was given is then where the
     * data is.
     */
    private Set<Location> answeredBy(Core node, InputReads at, Set<NameMet> onPath) {
        List<Set<Location>> answers = new ArrayList<>();
        ScopeStep.forEachChild(node, (child, step) -> {
            if (step instanceof ScopeStep.Chosen || step instanceof ScopeStep.Let) {
                answers.add(originsOf(child, at.entering(step, read.rules().symbols(),
                        read.rules().newtypes()), onPath));
            }
        });
        Set<Location> out = new LinkedHashSet<>();
        for (Set<Location> each : answers) {
            if (each.isEmpty()) {
                return Set.of();
            }
            out.addAll(each);
        }
        return Collections.unmodifiableSet(out);
    }

    /** {@code path} and {@code name}: a walk that goes on from here has met it, and the walks
     *  beside this one have not. */
    private static Set<NameMet> with(Set<NameMet> path, NameMet name) {
        Set<NameMet> out = new HashSet<>(path);
        out.add(name);
        return out;
    }

    private Set<Location> ofAName(Core.Read name, InputReads at, Set<NameMet> before) {
        NameMet met = at.met(name.binding());
        if (before.contains(met)) {
            return Set.of(root(name));
        }
        Set<NameMet> onPath = with(before, met);
        // What a walk handed an element is the container the element came out of, and the step
        // into it: whichever table the fold ran over is the table, and the element's own field is
        // the column.
        List<Denotation> containers = at.containersTheElementCameFrom(name);
        if (!containers.isEmpty()) {
            Set<Location> out = new LinkedHashSet<>();
            for (Denotation container : containers) {
                for (Location each : originsOf(container.value(), container.at(), onPath)) {
                    out.add(new Location(each.root(), withElement(each.path())));
                }
            }
            return Collections.unmodifiableSet(out);
        }
        if (at.meaningOf(name, read.rules().symbols(), read.rules().newtypes())
                instanceof ReadMeaning.Through through) {
            Core given = Core.withoutStanding(through.denotes().value());
            Set<Location> out = originsOf(given, through.denotes().at(), onPath);
            if (!out.isEmpty()) {
                return out;
            }
        }
        // Given a value that is no place, or nothing: this is where the data is.
        return Set.of(root(name));
    }

    private Location root(Core.Read name) {
        called.putIfAbsent(name.binding(), name.name().replaceFirst("^\\$v\\d+_", ""));
        return Location.of(name.binding());
    }

    private Set<Location> deeper(Set<Location> of, Type readFrom, String field) {
        Set<Location> out = new LinkedHashSet<>();
        for (Location each : of) {
            out.add(each.then(readFrom, field, read.rules().newtypes()));
        }
        return Collections.unmodifiableSet(out);
    }

    private static List<String> withElement(List<String> path) {
        List<String> out = new ArrayList<>(path);
        out.add(ELEMENT);
        return out;
    }
}
