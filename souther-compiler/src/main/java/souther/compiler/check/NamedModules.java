package souther.compiler.check;

import souther.compiler.Reserved;
import souther.compiler.ast.Ast;
import souther.compiler.ast.WrittenName;
import souther.compiler.diag.SourcePos;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which other modules a module names, and where: on an import line, and as the qualifier of a name
 * written anywhere one may be. A qualified name needs no import line (spec §qualified-reference),
 * so the lines alone are not all of them.
 *
 * <p>Read off what is written, before any name is resolved. Which modules a compile reads, and
 * which of them close a cycle, is settled before there is a scope to resolve a name in.
 *
 * <p>Two answers and not one. A module is the same module with its rows and without (spec
 * §example-placement), so what only its rows name is something the rows are run with and nothing
 * the module depends on.
 */
public final class NamedModules {

    /**
     * One place a module is named.
     *
     * @param module what the qualifier or the import line names. Whether there is a module of that
     *               name is not asked. The module itself only where an import line says it: one that
     *               imports itself is a cycle, and one that writes its own name out is not
     * @param member the name reached through the qualifier, or null on an import line
     * @param field  whether the characters are a field read as well: {@code a.b} in an expression
     *               is the {@code b} of a module {@code a} where that module publishes one, and the
     *               field of a value otherwise
     */
    public record Reference(String module, String member, boolean field, SourcePos pos) {}

    private final Map<String, String> qualifiers;
    private final String own;
    private final Map<String, Ast.Data> records = new HashMap<>();
    private final List<Reference> out = new ArrayList<>();

    private NamedModules(Ast.Module m) {
        this.qualifiers = Scoping.qualifiersWritten(m);
        this.own = m.name();
        for (Ast.Def def : m.defs()) {
            if (def instanceof Ast.Data data) {
                records.put(data.name(), data);
            }
        }
    }

    /** What the model of {@code m} names: its import lines, its declarations, and the definitions
     *  that are the model's. */
    public static List<Reference> byTheModel(Ast.Module m) {
        NamedModules walk = new NamedModules(m);
        for (Ast.Import line : m.imports()) {
            walk.out.add(new Reference(line.module(), null, false, line.pos()));
        }
        m.exposedOutputs().values().forEach(walk::type);
        m.defs().forEach(walk::declaration);
        m.behaviors().forEach(walk::behavior);
        walk.definitions(m, true);
        return Collections.unmodifiableList(walk.out);
    }

    /** What the rows of {@code m} name: the examples, the fakes, and the definitions an attached
     *  file declares for them. */
    public static List<Reference> byTheRows(Ast.Module m) {
        NamedModules walk = new NamedModules(m);
        walk.definitions(m, false);
        for (Ast.Example example : m.examples()) {
            for (Ast.ExampleRow row : example.rows()) {
                walk.all(row.inputs(), Set.of());
                for (Ast.With supplied : row.withs()) {
                    walk.behavior(supplied.dep());
                    walk.expression(supplied.value(), Set.of());
                }
                if (row.expected() instanceof Ast.Expected.Asserted(Ast.Expr stated)) {
                    walk.expression(stated, Set.of());
                }
            }
        }
        for (Ast.Fake fake : m.fakes()) {
            walk.behavior(fake.target());
            for (Ast.FakeRow row : fake.rows()) {
                if (row.matched() instanceof Ast.Matched.Arguments(List<Ast.Expr> inputs)) {
                    walk.all(inputs, Set.of());
                }
                walk.expression(row.output(), Set.of());
            }
        }
        return Collections.unmodifiableList(walk.out);
    }

    private void written(WrittenName name, boolean field) {
        String spelling = name.canonical();
        int dot = spelling.lastIndexOf('.');
        if (dot < 0 || Reserved.isQualifier(spelling.substring(0, dot))) {
            return;
        }
        String module = Scoping.moduleNamedBy(spelling, qualifiers);
        if (!module.equals(own)) {
            out.add(new Reference(module, spelling.substring(dot + 1), field, name.pos()));
        }
    }

    private void types(List<Ast.Name> names) {
        if (names != null) {
            names.forEach(each -> written(each.name(), false));
        }
    }

    private void type(Ast.RetType type) {
        if (type != null) {
            type.cases().forEach(this::type);
        }
    }

    private void type(Ast.TypeTerm term) {
        switch (term) {
            case null -> { }
            case Ast.FnType function -> {
                function.params().forEach(this::type);
                type(function.result());
            }
            case Ast.TypeRef ref -> {
                if (ref.written() != null) {
                    written(ref.written(), false);
                }
                type(ref.arg());
                if (ref.tupleElems() != null) {
                    ref.tupleElems().forEach(this::type);
                }
            }
        }
    }

    /** A name in the behavior namespace, where the qualifier of a codec is a type's. */
    private void behavior(Ast.Var name) {
        if (!Resolve.namesABoundaryEdge(name.name())) {
            written(name.written(), false);
        }
    }

    private void declaration(Ast.Def def) {
        switch (def) {
            case Ast.Data data -> {
                types(data.includes());
                data.fields().forEach(field -> type(field.type()));
                Set<String> fields = new HashSet<>();
                fieldsOf(data, new HashSet<>(), fields);
                data.invariants().forEach(clause -> expression(clause.expr(), fields));
            }
            case Ast.SumData sum -> types(sum.cases());
            case Ast.UnitData _ -> { }
        }
    }

    /** The names an invariant of {@code data} reads as its fields: its own, and those of the
     *  records of this module it includes. One included from another module says its fields there,
     *  and no spelling here does. */
    private void fieldsOf(Ast.Data data, Set<String> seen, Set<String> into) {
        if (!seen.add(data.name())) {
            return;
        }
        data.fields().forEach(field -> into.add(field.name()));
        for (Ast.Name include : data.includes()) {
            String spelling = include.name().canonical();
            Ast.Data included = records.get(spelling.startsWith(own + ".")
                    ? spelling.substring(own.length() + 1) : spelling);
            if (included != null) {
                fieldsOf(included, seen, into);
            }
        }
    }

    private void behavior(Ast.BehaviorDef behavior) {
        switch (behavior) {
            case Ast.SpecBehavior spec -> {
                // The answer is in force over a clause beside the parameters, under this name.
                Set<String> params = new HashSet<>(Set.of("value"));
                for (Ast.Param param : spec.params()) {
                    type(param.type());
                    params.add(param.name());
                }
                type(spec.ret());
                types(spec.constructs());
                spec.dependsOn().forEach(this::behavior);
                for (Ast.EnsuresClause clause : spec.ensures()) {
                    for (Ast.EnsuresArm arm : clause.arms()) {
                        types(arm.cases());
                        expression(arm.expr(), params);
                    }
                }
            }
            case Ast.PipeBehavior pipe -> {
                switch (pipe.composition()) {
                    case Ast.Composition.Stages stages -> {
                        stages.stages().forEach(this::behavior);
                        type(stages.declaredOut());
                    }
                    case Ast.Composition.Elsewhere elsewhere -> {
                        elsewhere.takes().forEach(this::type);
                        type(elsewhere.answers());
                    }
                }
            }
        }
    }

    private void definitions(Ast.Module m, boolean theModels) {
        for (Ast.FnDef fn : m.fns()) {
            if (fn.role().isTheModels() != theModels) {
                continue;
            }
            Set<String> params = new HashSet<>();
            for (Ast.FnParam param : fn.params()) {
                type(param.type());
                params.add(param.binder().name());
            }
            type(fn.declaredReturn());
            if (fn.body() instanceof Ast.FnBody.Written(Ast.Expr body)) {
                expression(body, params);
            }
        }
    }

    private void all(Collection<? extends Ast.Expr> expressions, Set<String> bound) {
        expressions.forEach(each -> expression(each, bound));
    }

    /** {@code e}, with the names in {@code bound} in force over it. A chain of names rooted at one
     *  of those is a read of its fields ({@link Resolve}), whatever else is spelled that way. */
    private void expression(Ast.Expr e, Set<String> bound) {
        switch (e) {
            case Ast.Var name -> written(name.written(), true);
            case Ast.FieldAccess read -> {
                Ast.Var root = Resolve.rootName(read);
                if (root != null && !bound.contains(root.name())) {
                    written(Resolve.dottedName(read), true);
                }
                expression(read.target(), bound);
            }
            case Ast.NewData made -> {
                written(made.typeName().name(), false);
                made.inits().forEach(each -> expression(each.value(), bound));
                all(made.spreads(), bound);
            }
            case Ast.LetIn let -> {
                expression(let.value(), bound);
                type(let.declaredType());
                if (let.opens() != null) {
                    written(let.opens().name(), false);
                }
                expression(let.body(), and(bound, let.binder()));
            }
            case Ast.Block block -> {
                Set<String> inside = bound;
                for (Ast.Binder param : block.params()) {
                    inside = and(inside, param);
                }
                expression(block.body(), inside);
            }
            case Ast.IfConstructed attempt -> {
                expression(attempt.construct(), bound);
                expression(attempt.then(), and(bound, attempt.binder()));
                attempt.els().forEach(each -> expression(each.body(), bound));
            }
            case Ast.Match match -> {
                expression(match.scrutinee(), bound);
                for (Ast.Case arm : match.cases()) {
                    types(arm.caseTypes());
                    types(arm.unwrapAsserts());
                    expression(arm.body(), and(bound, arm.binding()));
                }
            }
            case Ast.Apply call -> {
                expression(call.function(), bound);
                all(call.args(), bound);
            }
            case Ast.Neg negated -> expression(negated.operand(), bound);
            case Ast.Binary both -> {
                expression(both.left(), bound);
                expression(both.right(), bound);
            }
            case Ast.If choice -> {
                expression(choice.cond(), bound);
                expression(choice.then(), bound);
                expression(choice.els(), bound);
            }
            case Ast.ListLit list -> all(list.elements(), bound);
            case Ast.ListComp list -> {
                expression(list.element(), bound);
                all(list.guards(), bound);
            }
            case Ast.Tuple tuple -> all(tuple.elements(), bound);
            case Ast.TupleGet part -> expression(part.tuple(), bound);
            case Ast.IntLit _, Ast.DecimalLit _, Ast.StringLit _, Ast.BoolLit _,
                 Ast.Unreachable _ -> { }
        }
    }

    private static Set<String> and(Set<String> bound, Ast.Binder binder) {
        if (binder == null || bound.contains(binder.name())) {
            return bound;
        }
        Set<String> more = new HashSet<>(bound);
        more.add(binder.name());
        return Collections.unmodifiableSet(more);
    }
}
