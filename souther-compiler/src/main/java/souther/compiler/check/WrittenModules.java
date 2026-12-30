package souther.compiler.check;

import souther.compiler.ast.Ast;
import souther.compiler.types.TypeKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

        /** What {@code record} writes, read off its module, which is null where there is none. */
        public static Fields of(Ast.Module module, TypeKey record) {
            if (module != null) {
                for (Ast.Def def : module.defs()) {
                    if (def instanceof Ast.Data data && data.name().equals(record.name())) {
                        return new Fields(record,
                                data.fields().stream().map(Ast.Field::name).toList(),
                                data.includes().stream()
                                        .map(each -> named(module, each.name().canonical()))
                                        .toList());
                    }
                }
            }
            return new Fields(record, List.of(), List.of());
        }

        /** The declaration a bare type name of {@code module} names: its own, or the one an import
         *  line lists. */
        private static TypeKey named(Ast.Module module, String name) {
            if (module.defs().stream().noneMatch(def -> def.name().equals(name))) {
                for (Ast.Import line : module.imports()) {
                    if (line.names().contains(name)) {
                        return new TypeKey(line.module(), name);
                    }
                }
            }
            return new TypeKey(module.name(), name);
        }
    }

    /** The types {@code module} publishes, which is null where there is none. */
    static Set<String> typesOf(Ast.Module module) {
        if (module == null) {
            return Set.of();
        }
        Set<String> types = new LinkedHashSet<>();
        module.defs().forEach(def -> types.add(def.name()));
        types.retainAll(module.published());
        return Collections.unmodifiableSet(types);
    }

    /** These modules, and no others. */
    static WrittenModules of(Ast.Module... modules) {
        Map<String, Ast.Module> written = new HashMap<>();
        for (Ast.Module each : modules) {
            written.put(each.name(), each);
        }
        return new WrittenModules() {
            @Override
            public boolean has(String module) {
                return written.containsKey(module);
            }

            @Override
            public Set<String> types(String module) {
                return typesOf(written.get(module));
            }

            @Override
            public Fields fieldsOf(TypeKey record) {
                return Fields.of(written.get(record.module()), record);
            }
        };
    }
}
