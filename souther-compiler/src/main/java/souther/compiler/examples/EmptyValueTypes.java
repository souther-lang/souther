package souther.compiler.examples;

import souther.compiler.check.AtomSpace;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.SumCases;
import souther.compiler.observe.Asserted;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.PathElement;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.List;

/**
 * Whether the parts of a value that hold nothing are of one type on both sides of a row about a
 * helper.
 *
 * <p>Asked of two sides that are the same value, and for what that leaves open. A value says its type
 * by what it holds, so two that are the same are of one type wherever they hold something. A
 * {@code None} and an empty collection are the same whatever they would have held, and there the
 * types of the two expressions say it.
 *
 * <p>Asked of a row about a helper and of no other. A row about a behavior is held wherever its
 * answer is, by the equality the running program has there, and that equality is of the two values.
 */
final class EmptyValueTypes {

    private final DeclarationKinds kinds;
    private final SumCases sums;

    EmptyValueTypes(DeclarationKinds kinds, SumCases sums) {
        this.kinds = kinds;
        this.sums = sums;
    }

    /**
     * Where a part holding nothing keeps the two sides from being of one type, and what each side is
     * of there.
     *
     * <p>The types are those of the value the path leads to. An element of a set, a key of a map and
     * what an optional holds stand at no place a path has a step for, so a part under one of them is
     * said by the types of the set, the map or the optional: {@code Set<Option<String>>} and not the
     * {@code Option<String>} inside it.
     */
    record Apart(List<PathElement> path, Type stated, Type answered) {}

    /**
     * The first part of {@code value} that holds nothing and is of two types, or null where there is
     * none: {@code stated} is the type of the expression that writes the value, and
     * {@code answered} the type of the application that answered with the same one.
     *
     * <p>Two types some value could be of both of are of parts that each could be too, so there is
     * nothing to find in the value and it is not gone into: a row that holds costs what its types
     * are, however much it holds.
     */
    Apart apart(Asserted value, Type stated, Type answered) {
        return shareAValue(stated, answered) ? null : apart(List.of(), value, stated, answered);
    }

    private Apart apart(List<PathElement> path, Asserted value, Type stated, Type answered) {
        if (stated.equals(answered)) {
            return null;
        }
        return switch (value) {
            case Asserted.Value(ObservedValue.Absent _) -> empty(path, stated, answered);
            // Of the type it says it is, and what a construction holds is of the types that type
            // declares.
            case Asserted.Value _, Asserted.Built _ -> null;
            case Asserted.Present(Asserted held) -> {
                Apart under = stated instanceof Type.OptionOf(Type one)
                        && answered instanceof Type.OptionOf(Type other)
                        ? apart(path, held, one, other) : null;
                yield under != null && under.path().equals(path)
                        ? new Apart(path, stated, answered) : under;
            }
            case Asserted.Tuple(List<Asserted> parts) ->
                    stated instanceof Type.TupleOf(List<Type> ones)
                            && answered instanceof Type.TupleOf(List<Type> others)
                            ? eachApart(path, parts, ones, others) : null;
            case Asserted.Elements elements -> elements(path, elements, stated, answered);
            case Asserted.Entries entries -> entries(path, entries, stated, answered);
        };
    }

    private Apart eachApart(List<PathElement> path, List<Asserted> parts, List<Type> ones,
                            List<Type> others) {
        for (int i = 0; i < parts.size(); i++) {
            Apart under = apart(into(path, new PathElement.Index(i)), parts.get(i), ones.get(i),
                    others.get(i));
            if (under != null) {
                return under;
            }
        }
        return null;
    }

    private Apart elements(List<PathElement> path, Asserted.Elements written, Type stated,
                           Type answered) {
        if (written.elements().isEmpty()) {
            return empty(path, stated, answered);
        }
        Type one = elementOf(stated);
        Type other = elementOf(answered);
        if (one == null || other == null) {
            return null;
        }
        boolean placed = answered instanceof Type.ListOf;
        for (int i = 0; i < written.elements().size(); i++) {
            Apart under = apart(placed ? into(path, new PathElement.Index(i)) : path,
                    written.elements().get(i), one, other);
            if (under != null) {
                return placed ? under : new Apart(path, stated, answered);
            }
        }
        return null;
    }

    private Apart entries(List<PathElement> path, Asserted.Entries written, Type stated,
                          Type answered) {
        if (written.entries().isEmpty()) {
            return empty(path, stated, answered);
        }
        if (!(stated instanceof Type.MapOf one) || !(answered instanceof Type.MapOf other)) {
            return null;
        }
        for (Asserted.Entry entry : written.entries()) {
            if (apart(path, entry.key(), one.key(), other.key()) != null) {
                return new Apart(path, stated, answered);
            }
        }
        for (Asserted.Entry entry : written.entries()) {
            Apart under = apart(into(path, new PathElement.Key(entry.key())), entry.value(),
                    one.value(), other.value());
            if (under != null) {
                return under;
            }
        }
        return null;
    }

    private Apart empty(List<PathElement> path, Type stated, Type answered) {
        return shareAValue(stated, answered) ? null : new Apart(path, stated, answered);
    }

    /**
     * Whether some value could be of both types, read position by position: two collections where
     * what they hold could, and two names where some case is under both, which is what makes a list
     * of a case a list of its sum. A type that states nothing rules nothing out.
     *
     * <p>No equality of types, and none of values. Two sums that share a case are held together by
     * it, and one of them and a third may share none, so nothing may group values by this.
     */
    private boolean shareAValue(Type one, Type other) {
        if (one.equals(other) || statesNothing(one) || statesNothing(other)) {
            return true;
        }
        if (one instanceof Type.Compound) {
            return Type.everyPaired(one, other, this::shareAValue);
        }
        List<TypeSymbol> cases = AtomSpace.subjectAtoms(one, kinds, sums);
        return AtomSpace.subjectAtoms(other, kinds, sums).stream().anyMatch(cases::contains);
    }

    private static boolean statesNothing(Type type) {
        return type instanceof Type.Nothing || type instanceof Type.Never
                || type instanceof Type.Erroneous || type instanceof Type.Open;
    }

    private static Type elementOf(Type collection) {
        return switch (collection) {
            case Type.ListOf list -> list.element();
            case Type.SetOf set -> set.element();
            default -> null;
        };
    }

    private static List<PathElement> into(List<PathElement> path, PathElement step) {
        List<PathElement> out = new ArrayList<>(path);
        out.add(step);
        return List.copyOf(out);
    }
}
