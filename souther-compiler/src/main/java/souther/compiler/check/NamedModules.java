package souther.compiler.check;

import souther.compiler.Reserved;
import souther.compiler.ast.Ast;
import souther.compiler.ast.WrittenName;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.TypeKey;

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
 * <p>Read off what the modules write, before any name is resolved. Which modules a compile reads,
 * and which of them close a cycle, is settled before there is a scope to resolve a name in.
 *
 * <p>All of what the module handed over writes. What only its rows name is something the rows are run
 * with and nothing the module depends on (spec §example-placement), and which of the two is asked
 * about is whether the module read has its rows in it.
 */
public final class NamedModules {

    /**
     * One place a module is named.
     *
     * @param module what is named there. The module itself only where an import line says it: one
     *               that imports itself is a cycle, and one that writes its own name out is not
     */
    public record Reference(String module, SourcePos pos) {}

    private final Ast.Module module;
    private final WrittenModules beside;
    private final Map<String, String> qualifiers;
    /** The types it declares, which it may write out by its own name, exposed or not. */
    private final Set<String> types = new HashSet<>();
    /** The names its import lines list, each with the module it is listed of. */
    private final Map<String, String> imported = new HashMap<>();
    /** The values and the behaviors it declares, and the same with the values its attached files
     *  declare, which only the rows name (spec §an-attached-files-values-are-for-its-rows). */
    private final Set<String> values = new HashSet<>();
    private final Set<String> valuesOfTheRows = new HashSet<>();
    private final List<Reference> out = new ArrayList<>();

    private NamedModules(Ast.Module m, WrittenModules beside) {
        this.module = m;
        this.beside = beside;
        this.qualifiers = Scoping.qualifiersWritten(m);
        m.defs().forEach(def -> types.add(def.name()));
        m.imports().forEach(line -> line.names().forEach(name -> imported.put(name, line.module())));
        m.behaviors().forEach(behavior -> values.add(behavior.name()));
        m.fns().forEach(fn -> (fn.role().isTheModels() ? values : valuesOfTheRows).add(fn.name()));
        valuesOfTheRows.addAll(values);
    }

    /**
     * What {@code m} names: on its import lines, in its declarations and definitions, and in the
     * examples and fakes it has.
     *
     * @param beside the modules {@code m} is written beside, and {@code m}
     */
    public static List<Reference> by(Ast.Module m, WrittenModules beside) {
        NamedModules walk = new NamedModules(m, beside);
        walk.declared();
        walk.statements();
        return Collections.unmodifiableList(walk.out);
    }

    private void declared() {
        for (Ast.Import line : module.imports()) {
            out.add(new Reference(line.module(), line.pos()));
        }
        module.exposedOutputs().values().forEach(this::type);
        module.defs().forEach(this::declaration);
        module.behaviors().forEach(this::behavior);
        definitions();
    }

    /** What the examples and the fakes name. */
    private void statements() {
        InForce rows = new InForce(valuesOfTheRows, Set.of());
        for (Ast.Example example : module.examples()) {
            for (Ast.ExampleRow row : example.rows()) {
                all(row.inputs(), rows);
                for (Ast.With supplied : row.withs()) {
                    behavior(supplied.dep());
                    expression(supplied.value(), rows);
                }
                if (row.expected() instanceof Ast.Expected.Asserted(Ast.Expr stated)) {
                    expression(stated, rows);
                }
            }
        }
        for (Ast.Fake fake : module.fakes()) {
            behavior(fake.target());
            for (Ast.FakeRow row : fake.rows()) {
                if (row.matched() instanceof Ast.Matched.Arguments(List<Ast.Expr> inputs)) {
                    all(inputs, rows);
                }
                expression(row.output(), rows);
            }
        }
    }

    /** A name written where only a declaration may be named, so everything before its last part is
     *  the qualifier. */
    private void written(WrittenName name) {
        String spelling = name.canonical();
        int dot = spelling.lastIndexOf('.');
        if (dot >= 0 && !Reserved.isQualifier(spelling.substring(0, dot))) {
            names(Scoping.moduleNamedBy(spelling, qualifiers), name);
        }
    }

    /**
     * A chain of names in an expression, whose root is no value there.
     *
     * <p>Read as {@link Resolve} reads it: the longest part of it that is a type some module
     * publishes is the name, and what follows is fields read off that. A value or a behavior is
     * reached through no qualifier here, so a module that publishes one under the name answers
     * nothing. Where no module answers any part, it is a
     * field read if the root is a type the module has, and otherwise a name the nearest module
     * there is was asked for and does not have.
     */
    private void chain(WrittenName name) {
        String spelling = name.canonical();
        String asked = null;
        int end = spelling.length();
        for (int dot = spelling.lastIndexOf('.'); dot >= 0;
                dot = spelling.lastIndexOf('.', dot - 1)) {
            String qualifier = spelling.substring(0, dot);
            if (Reserved.isQualifier(qualifier)) {
                return;
            }
            String named = qualifiers.getOrDefault(qualifier, qualifier);
            Set<String> answers = named.equals(module.name()) ? types : beside.types(named);
            if (answers.contains(spelling.substring(dot + 1, end))) {
                names(named, name);
                return;
            }
            if (asked == null && beside.has(named)) {
                asked = named;
            }
            end = dot;
        }
        String root = spelling.substring(0, end);
        if (asked != null && !types.contains(root) && !imported.containsKey(root)) {
            names(asked, name);
        }
    }

    /** Whether {@code name} is a value where {@code there} holds: one in force there, or one an
     *  import line brings in, which is what a listed name is unless its module has a type of it. */
    private boolean isAValue(String name, InForce there) {
        return there.has(name) || (!types.contains(name) && imported.containsKey(name)
                && !beside.types(imported.get(name)).contains(name));
    }

    private void names(String named, WrittenName at) {
        if (!named.equals(module.name())) {
            out.add(new Reference(named, at.pos()));
        }
    }

    private void types(List<Ast.Name> names) {
        if (names != null) {
            names.forEach(each -> written(each.name()));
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
                    written(ref.written());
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
            written(name.written());
        }
    }

    private void declaration(Ast.Def def) {
        switch (def) {
            case Ast.Data data -> {
                data.fields().forEach(field -> type(field.type()));
                if (!data.invariants().isEmpty()) {
                    Set<String> fields = new HashSet<>();
                    beside.included(new TypeKey(module.name(), data.name()))
                            .forEach(each -> fields.addAll(each.names()));
                    data.invariants().forEach(clause ->
                            expression(clause.expr(), new InForce(values, fields)));
                }
            }
            // The cases of a sum are written bare, as what a record includes is.
            case Ast.SumData _, Ast.UnitData _ -> { }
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
                        expression(arm.expr(), new InForce(values, params));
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

    private void definitions() {
        for (Ast.FnDef fn : module.fns()) {
            Set<String> params = new HashSet<>();
            for (Ast.FnParam param : fn.params()) {
                type(param.type());
                params.add(param.binder().name());
            }
            type(fn.declaredReturn());
            if (fn.body() instanceof Ast.FnBody.Written(Ast.Expr body)) {
                expression(body, new InForce(
                        fn.role().isTheModels() ? values : valuesOfTheRows, params));
            }
        }
    }

    private void all(Collection<? extends Ast.Expr> expressions, InForce bound) {
        expressions.forEach(each -> expression(each, bound));
    }

    /** {@code e}, with the values of {@code bound} in force over it. A chain of names rooted at a
     *  value is a read of its fields ({@link Resolve}), whatever else is spelled that way. */
    private void expression(Ast.Expr e, InForce bound) {
        switch (e) {
            case Ast.Var name -> chain(name.written());
            case Ast.FieldAccess read -> {
                Ast.Var root = Resolve.rootName(read);
                if (root == null) {
                    expression(read.target(), bound);
                } else if (!isAValue(root.name(), bound)) {
                    chain(Resolve.dottedName(read));
                }
            }
            case Ast.NewData made -> {
                written(made.typeName().name());
                made.inits().forEach(each -> expression(each.value(), bound));
                all(made.spreads(), bound);
            }
            case Ast.LetIn let -> {
                expression(let.value(), bound);
                type(let.declaredType());
                if (let.opens() != null) {
                    written(let.opens().name());
                }
                expression(let.body(), bound.and(let.binder()));
            }
            case Ast.Block block -> {
                InForce inside = bound;
                for (Ast.Binder param : block.params()) {
                    inside = inside.and(param);
                }
                expression(block.body(), inside);
            }
            case Ast.IfConstructed attempt -> {
                expression(attempt.construct(), bound);
                expression(attempt.then(), bound.and(attempt.binder()));
                attempt.els().forEach(each -> expression(each.body(), bound));
            }
            case Ast.Match match -> {
                expression(match.scrutinee(), bound);
                for (Ast.Case arm : match.cases()) {
                    types(arm.caseTypes());
                    types(arm.unwrapAsserts());
                    expression(arm.body(), bound.and(arm.binding()));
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

    /**
     * The values in force over an expression.
     *
     * @param declared what the module declares, for whoever wrote the expression
     * @param bound    what is bound around it
     */
    private record InForce(Set<String> declared, Set<String> bound) {

        boolean has(String name) {
            return bound.contains(name) || declared.contains(name);
        }

        InForce and(Ast.Binder binder) {
            if (binder == null || bound.contains(binder.name())) {
                return this;
            }
            Set<String> more = new HashSet<>(bound);
            more.add(binder.name());
            return new InForce(declared, more);
        }
    }
}
