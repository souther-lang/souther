package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.types.BindingId;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Some fields of a record, and the rules of the record that read any of them, where no rule reads
 * one of them beside a field that is not here.
 *
 * <p>What such rules leave these fields is what all of the record's rules leave them, as long as
 * those leave it any value: a value of these fields stands beside every value of the rest. So where
 * one of these fields stops, whichever rules are taken away, is asked of these alone.
 *
 * <p>Which fields a rule reads is read off its clause, as the bindings it takes from outside
 * itself. A rule reaching a field some way a reader here does not follow still reads its binding.
 *
 * @param fields the fields, as the record names them
 * @param rules  the rules of the record that read one of them; what a field's own type says of it
 *               reads that field alone and is not among these
 */
record FieldsReadTogether(Set<String> fields, Set<RuleRef.Invariant> rules) {

    /** The fields {@code bindings} names, each with the ones {@code clauses} read it together
     *  with. */
    static Map<String, FieldsReadTogether> of(Map<String, BindingId> bindings,
                                              Map<RuleRef.Invariant, Core> clauses) {
        Map<String, FieldsReadTogether> out = new LinkedHashMap<>();
        bindings.keySet().forEach(field ->
                out.put(field, new FieldsReadTogether(Set.of(field), Set.of())));
        clauses.forEach((rule, clause) -> {
            Set<BindingId> read = WhatABodyReads.freeIn(clause);
            Set<String> fields = new LinkedHashSet<>();
            Set<RuleRef.Invariant> rules = new LinkedHashSet<>(Set.of(rule));
            bindings.forEach((field, binding) -> {
                if (read.contains(binding)) {
                    fields.addAll(out.get(field).fields());
                    rules.addAll(out.get(field).rules());
                }
            });
            FieldsReadTogether together = new FieldsReadTogether(
                    Collections.unmodifiableSet(fields), Collections.unmodifiableSet(rules));
            fields.forEach(field -> out.put(field, together));
        });
        return Collections.unmodifiableMap(out);
    }
}
