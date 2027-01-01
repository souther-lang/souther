package souther.compiler.partition;

import souther.compiler.check.ClausesInOrder;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeView;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * What the declarations hold the elements of a container to, for whoever chooses them: what no two
 * of them may share, and what each of them has to meet.
 *
 * <p>An element is chosen for what a statement says of it, and stands for every value the statement
 * says the same of. That holds among the values its declarations admit and not beyond: one they
 * refuse stands for none. So the clauses of an element are statements about it like the ones it is
 * chosen for, and it is parted where they turn as it is where those do.
 *
 * @param keptApart what no two elements may share ({@link ElementsKeptApart})
 * @param byPlace   the clauses of every value standing in an element of a container of the input,
 *                  by where that value stands
 */
record ElementRules(List<List<String>> keptApart, Map<TermPath, List<AStatementAtARow>> byPlace) {

    /** Elements nothing is known of. */
    static final ElementRules NONE = new ElementRules(List.of(), Map.of());

    /**
     * Whether a clause of the value standing at {@code place} is shown to fail of it, where
     * {@code alone} is a row holding that value and nothing else. A clause that could not be read
     * there refuses nothing.
     */
    boolean refuse(TermPath place, BorderQuantity.Observation alone) {
        return byPlace.getOrDefault(place, List.of()).stream().anyMatch(each -> fails(each, alone));
    }

    /**
     * Those of {@code values}, each standing at {@code place} and read alone as {@code alone}
     * says, that no clause of the value there refuses.
     */
    InParts<ObservedValue> leave(TermPath place, InParts<ObservedValue> values,
                                 Function<ObservedValue, BorderQuantity.Observation> alone) {
        return sayAnythingOf(place) ? values.only(value -> !refuse(place, alone.apply(value)))
                : values;
    }

    /**
     * Those of these that can be asked of an element before the numbers standing at {@code moved}
     * in it are: a clause is asked once what it reads is settled, and one relating such a number to
     * another would be refusing an element for a number it is not to hold. A clause about one place
     * alone answers alike over the whole run a number is moved in, so it is asked before.
     */
    ElementRules before(Set<TermPath> moved) {
        if (moved.isEmpty()) {
            return this;
        }
        Map<TermPath, List<AStatementAtARow>> out = new LinkedHashMap<>();
        byPlace.forEach((place, clauses) -> {
            List<AStatementAtARow> settled = clauses.stream()
                    .filter(each -> !each.relatesToAnother(moved)).toList();
            if (!settled.isEmpty()) {
                out.put(place, settled);
            }
        });
        return new ElementRules(keptApart, Collections.unmodifiableMap(out));
    }

    /** Whether a clause of the element at {@code element}, or of a value inside it, is shown to
     *  fail, where {@code alone} is a row holding that element and no other. */
    boolean refuseAnyOf(TermPath element, BorderQuantity.Observation alone) {
        return byPlace.keySet().stream().anyMatch(each ->
                each.isAtOrUnder(element) && refuse(each, alone));
    }

    private static boolean fails(AStatementAtARow clause, BorderQuantity.Observation row) {
        return clause.at(row) instanceof AStatementAtARow.Answer.Fails;
    }

    /** Whether some value standing at {@code place} has a clause of its own. */
    boolean sayAnythingOf(TermPath place) {
        return byPlace.containsKey(place);
    }

    /** The clauses that may read a number of the value at {@code place}: its own, and those of the
     *  values it is a part of. */
    List<AStatementAtARow> reading(TermPath place) {
        List<AStatementAtARow> out = new ArrayList<>();
        byPlace.forEach((of, clauses) -> {
            if (place.isAtOrUnder(of)) {
                out.addAll(clauses);
            }
        });
        return Collections.unmodifiableList(out);
    }

    /** Whether a clause of a value {@code of} is a part of turns on which value stands at
     *  {@code place} ({@link AStatementAtARow#turnsOnTheValueAt}). */
    boolean askedAroundOf(TermPath of, TermPath place) {
        return byPlace.entrySet().stream()
                .filter(each -> !each.getKey().equals(of) && of.isAtOrUnder(each.getKey()))
                .anyMatch(each -> each.getValue().stream()
                        .anyMatch(one -> one.turnsOnTheValueAt(place)));
    }

    /**
     * Whether which value stands at {@code at} in an element of {@code container} decides what the
     * rest of the element may be: a clause of a value around that place reads it.
     */
    boolean tieTheValueAt(TermPath container, Quantity.TheValue at) {
        return byPlace.entrySet().stream()
                .filter(each -> !at.heldAt().contains(each.getKey()))
                .anyMatch(each -> each.getValue().stream()
                        .anyMatch(one -> one.readsTheValueAt(container, at, Optional.empty())));
    }

    /**
     * The clauses of every value standing in an element of a container of {@code read}'s input, by
     * where it stands.
     *
     * <p>Every value whose rules the reading opened inside a container
     * ({@link InputDomain.RuleRoot}), and the values reached from it through fields alone, which are
     * the ones no opening of their own is made for.
     */
    static Map<TermPath, List<AStatementAtARow>> clausesInside(String behavior,
                                                               InputReading read) {
        Map<TermPath, List<AStatementAtARow>> out = new LinkedHashMap<>();
        Clauses clauses = new Clauses(behavior, read, out, new HashMap<>(), new HashSet<>());
        for (InputDomain.RuleRoot root : read.domain().ruleRoots().roots()) {
            if (root.at().insideAContainer()) {
                clauses.ofTheValueAt(root.at(), root.type());
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /** The clauses of the values of one input, gathered by where each value stands. */
    private record Clauses(String behavior, InputReading read,
                           Map<TermPath, List<AStatementAtARow>> into,
                           Map<TypeSymbol.AtModule, ClausesInOrder> written,
                           Set<TypeSymbol> expanding) {

        void ofTheValueAt(TermPath at, Type type) {
            RuleReadingSource source = read.rules();
            TypeView view = TypeView.of(type, source.inners(), source.symbols(), source.kinds(),
                    source.sums());
            for (TypeSymbol each : view.wrappers()) {
                of(at, each);
            }
            if (view.shape() instanceof Shape.Product product && expanding.add(product.name())) {
                of(at, product.name());
                product.fields().forEach((field, of) -> ofTheValueAt(at.then(field), of));
                expanding.remove(product.name());
            }
        }

        private void of(TermPath at, TypeSymbol name) {
            if (!(name instanceof TypeSymbol.AtModule declared)) {
                return;
            }
            ClausesInOrder clauses = written.computeIfAbsent(declared,
                    each -> ClausesInOrder.ofAValueOf(each, read.rules()));
            if (clauses.inOrder().isEmpty()) {
                return;
            }
            // One name for the value, and each field of it taken off that name: the fields a clause
            // reads are then the fields of one element, which names of their own would not say.
            Map<String, BindingId> fields = read.rules().bindings().of(declared);
            BindingId value = new BindingId(new BindingOwner.OfFields(declared), fields.size());
            InputReads reads = InputReads.ofADeclaredClause(Map.of(value, at), read.declared());
            Map<String, Type> types = read.rules().fieldTypes().of(declared);
            for (ClausesInOrder.OneClause each : clauses.inOrder()) {
                if (!(each instanceof ClausesInOrder.OneClause.Stated stated)) {
                    continue;
                }
                Core itself = new Core.Read("value", value, Type.ref(declared),
                        stated.term().pos());
                InputReads named = reads.forADeclaredRule(stated.elements());
                for (Map.Entry<String, BindingId> field : fields.entrySet()) {
                    named = named.and(new Core.Binder(field.getKey(), field.getValue()),
                            Core.FieldProjection.then(itself, field.getKey(),
                                    types.get(field.getKey())));
                }
                Proposition says = Pullback.ofATruth(stated.term(), named, read).proposition();
                // What is held together is each held of the value: one that cannot be read, or that
                // another field decides, leaves the rest saying what they say.
                for (Proposition one : says instanceof Proposition.All all ? all.parts()
                        : List.of(says)) {
                    // A type written in terms of itself is opened so far and no further, and a
                    // clause about a value past there is about one the quantities say nothing of.
                    if (AStatementAtARow.numbersOf(one).stream()
                            .allMatch(read.quantities()::answersFor)) {
                        into.computeIfAbsent(at, _ -> new ArrayList<>()).add(
                                AStatementAtARow.of(one, behavior, read.quantities()));
                    }
                }
            }
        }
    }
}
