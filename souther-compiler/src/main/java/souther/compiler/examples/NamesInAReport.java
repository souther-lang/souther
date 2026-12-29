package souther.compiler.examples;

import souther.compiler.observe.Asserted;
import souther.compiler.observe.Expectation;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * How one report writes the types it names, in the values it shows and beside them.
 *
 * <p>A type is written by its own name. Where the report names two of one name, declared by two
 * modules, each is written with its module: what the report is about may be that very difference,
 * and either name alone reads as the other.
 *
 * <p>One of these for a whole report. Whether a name is enough turns on what else the report names,
 * so it is no question for the writing of one value or of one type to answer about itself.
 */
final class NamesInAReport {

    /** A report that names nothing yet. */
    static final NamesInAReport NONE = new NamesInAReport(Set.of());

    private final Set<TypeSymbol> named;
    /** The simple names two of {@link #named} are written by. */
    private final Set<String> shared;

    private NamesInAReport(Set<TypeSymbol> named) {
        this.named = named;
        Map<String, TypeSymbol> first = new HashMap<>();
        Set<String> twice = new HashSet<>();
        for (TypeSymbol each : named) {
            TypeSymbol other = first.putIfAbsent(each.name(), each);
            if (other != null && !other.equals(each)) {
                twice.add(each.name());
            }
        }
        this.shared = twice;
    }

    /** {@code name}, as this report writes it. */
    String of(TypeSymbol name) {
        return shared.contains(name.name()) && name instanceof TypeSymbol.AtModule at
                ? at.key().qualified() : name.name();
    }

    /** {@code type}, as this report writes it. */
    String of(Type type) {
        return Type.showAs(type, this::of, false);
    }

    /** This, of a report that names {@code types} as well. */
    NamesInAReport and(Collection<TypeSymbol> types) {
        return with(types::forEach);
    }

    /** This, of a report that writes {@code type} as well. */
    NamesInAReport and(Type type) {
        return with(out -> Type.forEachName(type, out));
    }

    /** This, of a report that shows {@code value} as well. */
    NamesInAReport and(ObservedValue value) {
        return with(out -> in(value, out));
    }

    /** This, of a report that shows {@code value} as well. */
    NamesInAReport and(Asserted value) {
        return with(out -> in(value, out));
    }

    /** This, of a report that shows what a row states as well. */
    NamesInAReport and(Expectation stated) {
        return switch (stated) {
            case Expectation.TheValue(Asserted value) -> and(value);
            case Expectation.TheCase(TypeSymbol name) -> and(Set.of(name));
            case Expectation.Owed _ -> this;
        };
    }

    private NamesInAReport with(Consumer<Consumer<TypeSymbol>> more) {
        Set<TypeSymbol> all = new LinkedHashSet<>(named);
        more.accept(all::add);
        return new NamesInAReport(all);
    }

    private static void in(ObservedValue value, Consumer<TypeSymbol> out) {
        switch (value) {
            case ObservedValue.Unit unit -> out.accept(unit.type());
            case ObservedValue.Constructed built -> {
                out.accept(built.type());
                built.fields().values().forEach(each -> in(each, out));
            }
            case ObservedValue.Present(ObservedValue held) -> in(held, out);
            case ObservedValue.Tuple tuple -> tuple.parts().forEach(each -> in(each, out));
            case ObservedValue.Sequence sequence ->
                    sequence.elements().forEach(each -> in(each, out));
            case ObservedValue.Mapping mapping -> mapping.entries().forEach(each -> {
                in(each.key(), out);
                in(each.value(), out);
            });
            case ObservedValue.Bool _, ObservedValue.Integer _, ObservedValue.Decimal _,
                 ObservedValue.Ratio _, ObservedValue.Text _, ObservedValue.Temporal _,
                 ObservedValue.Absent _, ObservedValue.Unknown _, ObservedValue.Truncated _ -> { }
        }
    }

    private static void in(Asserted value, Consumer<TypeSymbol> out) {
        switch (value) {
            case Asserted.Value(ObservedValue observed) -> in(observed, out);
            case Asserted.Built built -> {
                out.accept(built.type());
                built.fields().values().forEach(each -> in(each, out));
            }
            case Asserted.Present(Asserted held) -> in(held, out);
            case Asserted.Tuple tuple -> tuple.parts().forEach(each -> in(each, out));
            case Asserted.Elements elements -> elements.elements().forEach(each -> in(each, out));
            case Asserted.Entries entries -> entries.entries().forEach(each -> {
                in(each.key(), out);
                in(each.value(), out);
            });
        }
    }
}
