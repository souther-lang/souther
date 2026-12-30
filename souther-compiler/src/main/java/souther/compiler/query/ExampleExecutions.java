package souther.compiler.query;

import souther.compiler.ast.DefinitionRole;
import souther.compiler.ast.Hir;
import souther.compiler.ast.RowPosition;
import souther.compiler.check.BehaviorBodies;
import souther.compiler.check.BehaviorRequirement;
import souther.compiler.check.CheckedDeclarations;
import souther.compiler.check.CheckedEnsures;
import souther.compiler.check.EmittedDefinition;
import souther.compiler.check.Prepared;
import souther.compiler.check.Sig;
import souther.compiler.check.DerivedSymbols;
import souther.compiler.core.Contract;
import souther.compiler.core.EnsuresEnforcement;
import souther.compiler.core.ValueShape;
import souther.compiler.execute.DeclaredEnsures;
import souther.compiler.execute.ExampleExecution;
import souther.compiler.observe.Comparisons;
import souther.compiler.observe.FieldTypes;
import souther.compiler.observe.Limits;
import souther.compiler.observe.Position;
import souther.compiler.observe.ValueTypes;
import souther.compiler.partition.BehaviorInputs;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What an evaluation of one module's examples reads, put together in one place.
 *
 * <p>Four readers wanted the same thing and each worked it out again: running a source's rows,
 * building the fakes it wrote, comparing what two written statements say, and handing the rows to a
 * caller that runs them one at a time. The same six questions asked of the same module, and the
 * same lines deciding whether the answers were there yet, written four times.
 *
 * <p>What that cost is not the repetition. It is that "this module can have its examples evaluated"
 * had four definitions and nothing said they were the same one — a reader added later got whichever
 * of them it was copied from, and a condition tightened in one place stayed loose in the other
 * three. Asked here, there is one.
 *
 * <p><b>Not a key, and it must not become one.</b> What this hands back is not a value: a
 * {@code Symbols} closes over the store it resolves against, so an answer holding one would be tied
 * to the session it was taken from and could never equal its own recomputation — which is the one
 * thing this store's answers may not do. It is why the symbols are reached through a helper rather
 * than a key of their own. Each of the six parts is memoised where it is answered; putting them
 * side by side is the cheap part and is done afresh.
 *
 * <p>Null where any part of it is missing, and it does not say which. What a caller does about a
 * module that cannot be read yet differs — one goes absent, one has nothing to report, one raises —
 * and each of those is the caller's answer to its own question rather than a shade of this one.
 */
public final class ExampleExecutions {

    private ExampleExecutions() {}

    /** The environment {@code module}'s examples are evaluated in, or null where this compile has
     *  not settled it or is not the one that makes the module. */
    public static ExampleExecution of(Db db, String module) {
        // A module read off the path is checked and declares its behaviors as one compiled here
        // does, and its rows are not published: they were run where it was compiled. So every
        // question below has an answer for it, and there is no row of it to evaluate and no class
        // of this compile to evaluate one on.
        if (!Front.declaredHere(db, module)) {
            return null;
        }
        Answer<Prepared> prepared =
                db.ask(new Shapes.Prepared(module, ModuleReading.WITH_ITS_ROWS));
        Answer<DerivedSymbols> scope = Names.derivedSymbols(db, module);
        // Every behavior the rows may name, keyed by the declaration it is. A row targets one of
        // this module's own and a stand-in may name one another module declares, and both are asked
        // of this one answer — the narrower question, this module's own signatures under their bare
        // names, cannot tell a borrowed dependency from a namesake declared here.
        Answer<Map<ValueName.Behavior, Sig>> sigs =
                db.ask(new Bodies.Reachable(module, ModuleReading.WITH_ITS_ROWS));
        if (!prepared.present() || !scope.present() || !sigs.present()) {
            return null;
        }
        // What may be observed rather than what may be published. A module one of whose bodies did
        // not come out has nothing to ship, and the rest of its bodies came out all the same — so
        // the condition here is that there is an image to run against, and which rows that image
        // can answer for is each row's own question, asked where the row is run.
        Answer<Bodies.Elaborated> observable =
                db.ask(new Bodies.Observable(module, ModuleReading.WITH_ITS_ROWS));
        if (!observable.present()) {
            return null;   // nothing of this module can be emitted, so nothing of it can be run
        }
        // Asked for as a readiness condition rather than as an input to reading them: a module
        // whose requirements are not settled is not one to read statements off yet.
        Map<String, List<BehaviorRequirement>> requirements =
                db.ask(new Bodies.Requirements(module)).value();
        // Every behavior a row or a stand-in here may state something about, its clause under the
        // declaration it belongs to. A stand-in for a dependency another module declares is held to
        // that module's clause, by the check that module emitted.
        Map<ValueName.Behavior, CheckedEnsures> declared =
                db.ask(new Bodies.ReachableContracts(module, ModuleReading.WITH_ITS_ROWS))
                        .value();
        if (requirements == null || declared == null) {
            return null;
        }
        // The reading that runs. What decides a row is the emitted check (spec §example-ensures),
        // and this is what that check was emitted from.
        Map<ValueName.Behavior, Contract> contracts = CheckedEnsures.executableOf(declared);
        DeclaredEnsures ensured = heldByTheirModules(db, sigs.value().keySet(), contracts);
        if (ensured == null) {
            return null;
        }
        // The one part that may be empty rather than missing. A module defining no value of its own
        // reaches none by name, which is a module rather than an unanswered question.
        Map<String, Hir.FnDef> values =
                db.ask(new Bodies.ModuleDefinitions(module, ModuleReading.WITH_ITS_ROWS)).value();
        return new ExampleExecution(prepared.value(), scope.value(),
                Shapes.sumCases(db), Shapes.declarationKinds(db),
                checkedFieldTypes(db), sigs.value(),
                requirements, values == null ? Map.of() : values,
                ensured,
                helperRowTypes(prepared.value(), observable.value()),
                Output.policyOf(db));
    }

    /**
     * What each definition emitted for a row about a helper answers with, as the check typed it: the
     * application the row is, and the value it states of that.
     *
     * <p>Read off the definitions the run runs, so a row is compared at the types of the two values
     * that come back.
     */
    private static Map<String, Type> helperRowTypes(Prepared prepared, Bodies.Elaborated checked) {
        Map<String, Type> types = new LinkedHashMap<>();
        for (Hir.FnDef minted : prepared.mintedDefs()) {
            if (!(minted.role() instanceof DefinitionRole.RowValue(RowPosition position))
                    || !(position instanceof RowPosition.AppliesAHelper
                            || position instanceof RowPosition.AssertsTheAnswerOf)) {
                continue;
            }
            EmittedDefinition emitted = checked.emittedDefinitions().get(minted.name());
            if (emitted == null) {
                throw new IllegalStateException("what the row at " + minted.pos()
                        + " runs was emitted as `" + minted.name() + "` and checked as nothing");
            }
            types.put(minted.name(), emitted.body().type());
        }
        return Collections.unmodifiableMap(types);
    }

    /**
     * How the module declaring each of {@code reachable} holds what it declares, or null where one
     * of those modules has not classified its behaviors.
     *
     * <p>By the rule the declaring module's own compilation places its checks by
     * ({@link EnsuresEnforcement#of}), from the same two facts: the clause, and whether Java supplies
     * the body as that module classifies it. Asked of each behavior's own module rather than of the
     * one whose rows these are, which has decided nothing about another module's behaviors — and a
     * module read off the path is answered with what it published.
     */
    private static DeclaredEnsures heldByTheirModules(Db db, Set<ValueName.Behavior> reachable,
                                                      Map<ValueName.Behavior, Contract> contracts) {
        Map<ValueName.Behavior, EnsuresEnforcement> held = new LinkedHashMap<>();
        for (ValueName.Behavior behavior : reachable) {
            BehaviorBodies bodies = db.ask(new Bodies.Implementation(behavior.module())).value();
            if (bodies == null) {
                return null;
            }
            held.put(behavior, EnsuresEnforcement.of(contracts.get(behavior),
                    bodies.of(behavior).isInjectionTarget()));
        }
        return new DeclaredEnsures(held);
    }

    /**
     * What the check settled the declarations hold, for a reading that is going to run rows.
     *
     * <p>Made here and nowhere else. A reading that runs a row is downstream of the module having
     * checked — which is what {@link #of(Db, String)} establishes before anything is built
     * — and that is the warrant for the one thing this answer does that no other reading may: a
     * declaration it can see that the check settled nothing about is a broken world rather than a
     * value with no fields. Handed out to whoever asked for it with a {@code Db} and a scope, that
     * warrant would be nobody's to hold, and the first reading of a text that had not been accepted
     * would turn what it could not measure into a fault.
     *
     * <p>Reached by the declaration's own identity: a data names the module that wrote it, and that
     * module's shapes say what a value of it is made of. So there is no order in which one module's
     * declarations are tried before another's, and nothing is gathered into a table beforehand.
     */
    static FieldTypes checkedFieldTypes(Db db) {
        return FieldTypes.over(new CheckedDeclarations(Shapes.publishedDeclarations(db), declared -> {
            Map<TypeSymbol.AtModule, ValueShape> shapes =
                    db.ask(new Shapes.ValueShapes(declared.module())).value();
            return shapes == null ? null : shapes.get(declared);
        }));
    }

    /**
     * Whether two values of a type are the same value, as the language says and not as the values
     * are written or held: a decimal is the amount it stands for whatever scale it was written at,
     * and a set is its elements in whatever order they were met. Answered no for a value that is
     * not there in full, which the language asks of a value it compares.
     *
     * <p>The one place a reading that compares the values of a row asks, so that what is the same
     * value is not settled twice.
     */
    static BehaviorInputs.SameValue sameValue(Db db) {
        ValueTypes types = ValueTypes.over(checkedFieldTypes(db));
        return (found, expected, type) -> Limits.UNBOUNDED.stoppedBy(found) == null
                && Limits.UNBOUNDED.stoppedBy(expected) == null
                && Comparisons.same(found, expected, types, Position.at(type));
    }

    /**
     * The reading of each module {@code asked} writes a stand-in for a behavior of: what holding the
     * two modules' statements to each other takes ({@link Output.Disagreements}), and no part of
     * what running either module's rows does.
     *
     * <p>Read off the stand-ins, so a module is here because a statement written here is about one
     * of its behaviors — not because an import line reached it. Both forms: a {@code with} states
     * what a dependency answers as a {@code fake} does, and taking the tables for the whole of what
     * is written here would pass over every behavior a row supplies without one. The module's own is
     * not among them: its rows are what the reading already has.
     *
     * <p>A module with no reading here is left out, and only that module: one this compile has not
     * settled, and one read off the path, whose rows it does not have. Nothing was compared with
     * it, and what is written about every other module's behaviors is compared all the same.
     */
    static Map<String, ExampleExecution> declaring(Db db, ExampleExecution asked) {
        Map<String, ExampleExecution> out = new LinkedHashMap<>();
        for (ValueName.Behavior each : asked.forExamples().standsInFor()) {
            if (each.module().equals(asked.module()) || out.containsKey(each.module())) {
                continue;
            }
            ExampleExecution reading = of(db, each.module());
            if (reading != null) {
                out.put(each.module(), reading);
            }
        }
        return out;
    }
}
