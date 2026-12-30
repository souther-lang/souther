package souther.compiler.check;

import souther.compiler.ast.Ast;
import souther.compiler.types.TypeKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The modules a module is written beside, itself among them, as each is written: what can be asked
 * of them before any name is resolved.
 *
 * <p>What a chain of names in an expression says rests on these. {@code a.b} is the type
 * {@code b} a module {@code a} publishes, or the field of a value, and an invariant reads the fields of its
 * record, some of which another module may write.
 */
public interface WrittenModules {

    /** Whether there is a module of that name, whatever can be read of it. */
    boolean has(String module);

    /** The types it publishes, which are all an expression names through a qualifier (spec
     *  §qualified-reference), and nothing where it cannot be read. */
    Set<String> types(String module);

    /** What a record of it writes, and nothing where there is no such record. */
    Fields fieldsOf(TypeKey record);

    /**
     * {@code record} and every record it includes, through however many, each with what it writes:
     * the records whose fields are fields of it. A name an including record writes comes before the
     * same name of what it includes.
     */
    default List<Fields> included(TypeKey record) {
        List<Fields> out = new ArrayList<>();
        include(record, new HashSet<>(), out);
        return Collections.unmodifiableList(out);
    }

    private void include(TypeKey record, Set<TypeKey> seen, List<Fields> out) {
        if (seen.add(record)) {
            Fields fields = fieldsOf(record);
            out.add(fields);
            fields.includes().forEach(each -> include(each, seen, out));
        }
    }

    /**
     * What one record writes.
     *
     * @param names    its own fields, in the order it writes them
     * @param includes the records it includes, each as the declaration its name is of in the module
     *                 that writes it there
     */
    record Fields(TypeKey record, List<String> names, List<TypeKey> includes) {

        public Fields {
            names = List.copyOf(names);
            includes = List.copyOf(includes);
        }
    }

    /**
     * What one module writes, read off it once.
     *
     * @param types   the types it publishes
     * @param records what each record of it writes, by the record's name
     */
    record Written(Set<String> types, Map<String, Fields> records) {

        private static final Written NOTHING = new Written(Set.of(), Map.of());

        public Written {
            types = Collections.unmodifiableSet(new LinkedHashSet<>(types));
            records = Collections.unmodifiableMap(new LinkedHashMap<>(records));
        }

        /** What {@code module} writes, which is null where there is none to read. */
        public static Written of(Ast.Module module) {
            if (module == null) {
                return NOTHING;
            }
            // The declaration each bare type name names there: the module's own, or the one an
            // import line lists.
            Map<String, TypeKey> named = new HashMap<>();
            Set<String> types = new LinkedHashSet<>();
            for (Ast.Def def : module.defs()) {
                named.put(def.name(), new TypeKey(module.name(), def.name()));
                types.add(def.name());
            }
            types.retainAll(module.published());
            for (Ast.Import line : module.imports()) {
                line.names().forEach(name ->
                        named.putIfAbsent(name, new TypeKey(line.module(), name)));
            }
            Map<String, Fields> records = new LinkedHashMap<>();
            for (Ast.Def def : module.defs()) {
                if (def instanceof Ast.Data data) {
                    records.putIfAbsent(data.name(), new Fields(
                            named.get(data.name()),
                            data.fields().stream().map(Ast.Field::name).toList(),
                            data.includes().stream()
                                    .map(each -> named.get(each.name().canonical()))
                                    .filter(Objects::nonNull).toList()));
                }
            }
            return new Written(types, records);
        }

        /** What {@code record} of this module writes, and nothing where it has no such record. */
        public Fields fieldsOf(TypeKey record) {
            Fields fields = records.get(record.name());
            return fields == null ? new Fields(record, List.of(), List.of()) : fields;
        }
    }

    /** These modules, and no others. */
    static WrittenModules of(Ast.Module... modules) {
        Map<String, Written> written = new HashMap<>();
        for (Ast.Module each : modules) {
            written.put(each.name(), Written.of(each));
        }
        return new WrittenModules() {
            @Override
            public boolean has(String module) {
                return written.containsKey(module);
            }

            @Override
            public Set<String> types(String module) {
                return written.getOrDefault(module, Written.NOTHING).types();
            }

            @Override
            public Fields fieldsOf(TypeKey record) {
                return written.getOrDefault(record.module(), Written.NOTHING).fieldsOf(record);
            }
        };
    }
}
