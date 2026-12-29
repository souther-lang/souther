package souther.compiler.check;

import souther.compiler.ast.DefinitionRole;
import souther.compiler.ast.Hir;
import souther.compiler.ast.RowPosition;
import souther.compiler.ast.WrittenName;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The definitions a module emits so that what its {@code example} and {@code fake} rows write can be
 * run.
 *
 * <p>One per operand, taking nothing and answering with the value that operand is. It is emitted
 * beside the module's own methods, into the same generated program, so the value a row supplies and
 * the value the behavior is applied to are the one value: nothing is carried between them and
 * nothing converts one representation into another. That is the whole of what makes this a reading
 * of the language rather than a second one — a row runs its own operand the way the module runs its
 * own body.
 *
 * <p>Which operand a definition belongs to is constructed once, where the definitions are made:
 * {@link Emitted#methods()} pairs each operand with the name its method went under, and the reader
 * that invokes one reads that rather than counting the rows again. A second count would be a second
 * order, and a row would run the operand beside the one it wrote.
 *
 * <p>A row about a helper writes no application, and running it is applying the helper. So what is
 * emitted for its inputs is one definition, the helper applied to them, written here as an author
 * would write it in a body and typed as that is.
 */
public final class RowFixtures {

    private RowFixtures() {
    }

    /** The name the {@code n}th operand's method is emitted under. Written nowhere a source could
     *  spell, so what is emitted under it is reached from a row and from nothing else. */
    public static String methodFor(int n) {
        return "$row." + n;
    }

    /** An operand and the position it stands at, in the order the operands are read. */
    public record Placed(Hir.Expr operand, RowPosition position) {
    }

    /**
     * Whether nothing is computed for an operand: an expectation written as a bare type name states
     * which arm the behavior answered with and nothing under it, so there is no value to compute
     * and no method to emit.
     *
     * <p>An expectation and nowhere else. Everywhere a row supplies a value, a bare name is a value
     * like any other and is compiled as one: a unit data is constructed by being named, and a name
     * that stands for no value — a record's, a sum's — is refused where it is written, which is
     * what the language says of it in a body. Read at every position instead, a supplied bare name
     * was the one operand left to a reading of its own.
     */
    static boolean computesNothing(Placed placed) {
        return switch (placed.position()) {
            case RowPosition.Asserts _, RowPosition.AssertsTheAnswerOf _ ->
                    assertsAnArm(placed.operand());
            case RowPosition.Supplies _, RowPosition.AppliesAHelper _ -> false;
        };
    }

    /**
     * Every operand a module's rows write, with the position each stands at.
     *
     * <p>{@code signatures} is what each behavior takes and answers with, as the one place that
     * settles it ({@code PipelineSigs}) worked it out: a composition has no parameter list to read
     * and a dependency another module declares has no declaration here, so a walk over this
     * module's own {@code behavior} forms answers for neither. Reading the shapes back off the
     * syntax is the derivation this change exists to remove, one rung further out.
     *
     * <p>The walk, and the only one. What is emitted and what a row runs both come from here, and
     * they come from here together: {@link #emitted} pairs each operand with its method as it goes,
     * so nothing downstream counts the rows a second time. Two counts would be two orders, and a row
     * would run the value beside the one it wrote.
     *
     * <p>Of the rows that are run, and of no other. A row handing over another number of inputs, or
     * about something that cannot be run, is refused for that where the rows are read. What it writes
     * has no position to be typed at, and a type found wrong there would be said in place of what is
     * wrong with the row, and would stop the rows beside it.
     */
    public static List<Placed> placed(CheckSurface surface,
                                      Map<ValueName.Behavior, Sig> signatures) {
        Hir.Module module = surface.module();
        List<Placed> out = new java.util.ArrayList<>();
        for (Hir.Example ex : module.examples()) {
            // The target and each stand-in are read off what they resolved to: resolution is where a
            // name is told what it is, and a row's target is a declaration of this module while a
            // stand-in's may be another module's.
            switch (ex.subject()) {
                case Hir.ExampleSubject.OfABehavior(ValueName.Behavior behavior) ->
                        placeRows(ex, sigOf(signatures, behavior), signatures, out);
                case Hir.ExampleSubject.OfAHelper(ValueName.Helper _, int takes) ->
                        placeRowsOfAHelper(ex, takes, out);
                // Neither can be run, which is what is said of the block. A type found wrong inside
                // one of its rows would be said in place of that.
                case Hir.ExampleSubject.OfAValue _, Hir.ExampleSubject.NamesNothing _ -> { }
            }
        }
        // What a block stands in for is what the classification answered, never read off the block
        // again. One whose target reached no behavior stands in for nothing, so nothing runs it.
        for (FakeTables.Occurrence occurrence : surface.fakes().written()) {
            Sig sig = occurrence instanceof FakeTables.Occurrence.Resolved resolved
                    ? sigOf(signatures, resolved.behavior()) : null;
            if (sig == null) {
                continue;
            }
            for (Hir.FakeRow row : occurrence.read().rows()) {
                switch (row.matched()) {
                    case Hir.Matched.Arguments(List<Hir.Expr> inputs) -> {
                        if (inputs.size() != sig.inputTypes().size()) {
                            continue;
                        }
                        placeInputs(inputs, sig, out);
                    }
                    // A row that answers for anything names no argument, so there is no position
                    // for one to be supplied at.
                    case Hir.Matched.Anything _ -> { }
                }
                out.add(new Placed(row.output(), new RowPosition.Supplies(sig.outputType())));
            }
        }
        return out;
    }

    /** What each row of {@code ex} writes, standing at what {@code sig} takes and answers with.
     *  Nothing where the behavior has no shape to read them at. */
    private static void placeRows(Hir.Example ex, Sig sig,
                                  Map<ValueName.Behavior, Sig> signatures, List<Placed> out) {
        if (sig == null) {
            return;
        }
        for (Hir.ExampleRow row : ex.rows()) {
            if (row.inputs().size() != sig.inputTypes().size()) {
                continue;
            }
            placeInputs(row.inputs(), sig, out);
            for (Hir.With w : row.withs()) {
                Sig stoodInFor = sigOf(signatures, w.standsInFor());
                if (stoodInFor != null) {
                    out.add(new Placed(w.value(),
                            new RowPosition.Supplies(stoodInFor.outputType())));
                }
            }
            switch (row.expected()) {
                case Hir.Expected.Asserted(Hir.Expr answer) ->
                        out.add(new Placed(answer, new RowPosition.Asserts(sig.outputType())));
                // A row whose answer is owed writes no operand at the position, and neither
                // does one whose answer did not parse. An operand made up here would be a value
                // nobody wrote, emitted under a name and run.
                case Hir.Expected.Unanswered _, Hir.Expected.Unwritten _ -> { }
            }
        }
    }

    /**
     * What each row of {@code ex} computes, where the rows are about a helper taking {@code takes}
     * inputs: the helper applied to what the row writes, and what the row expects of that.
     *
     * <p>One operand for the application and none for each input. What a parameter of a helper takes
     * may be settled by the application itself, so an input has no position to stand at outside it;
     * and an input inside it is read as the argument it would be in a body.
     *
     * <p>The application stands where the row is written, which is what the run finds it by
     * ({@link Emitted#applications}).
     *
     * <p>Nothing for a row that is no application of the helper ({@link #appliesAHelper}). It is not
     * run, and what is wrong with it is said where the rows are.
     */
    private static void placeRowsOfAHelper(Hir.Example ex, int takes, List<Placed> out) {
        for (Hir.ExampleRow row : ex.rows()) {
            if (!appliesAHelper(row, takes)) {
                continue;
            }
            String application = methodFor(out.size());
            out.add(new Placed(Hir.Apply.synthetic(ex.target(), row.inputs(),
                    new ApplicationOrigin.Written(row.application()), row.pos(), null),
                    new RowPosition.AppliesAHelper(ex.target().name())));
            if (row.expected() instanceof Hir.Expected.Asserted(Hir.Expr answer)) {
                out.add(new Placed(answer, new RowPosition.AssertsTheAnswerOf(application)));
            }
        }
    }

    /** Whether a row about a helper taking {@code takes} inputs is an application of it: it hands over
     *  that many, and supplies no stand-in, which a helper has nothing to take one for. */
    private static boolean appliesAHelper(Hir.ExampleRow row, int takes) {
        return row.inputs().size() == takes && row.withsNotTaken().isEmpty();
    }

    /** The shape of the behavior a stand-in names, or null where the name denoted none. Asked here
     *  so that a name nothing resolved is told apart from a lookup under a key of the wrong kind,
     *  which answers null for every stand-in there is. */
    private static Sig sigOf(Map<ValueName.Behavior, Sig> signatures, ValueName.Behavior named) {
        return named == null ? null : signatures.get(named);
    }

    /** What a row hands over, each at the input it is for. Asked of a row handing over as many as
     *  {@code sig} takes. */
    private static void placeInputs(List<Hir.Expr> inputs, Sig sig, List<Placed> out) {
        for (int i = 0; i < inputs.size(); i++) {
            out.add(new Placed(inputs.get(i), new RowPosition.Supplies(sig.inputTypes().get(i))));
        }
    }

    /**
     * What a module emits for its rows, and which operand each emitted definition is for.
     *
     * <p>Both from the one walk that built them, so they cannot disagree. The map is the
     * correspondence itself, keyed on operand identity: a reader that invokes a method looks its
     * operand up here rather than walking the rows again, because a second walk is a second order —
     * a run reads one file's rows out of a module that holds every file's, and a count over the
     * subset numbers them from zero while the methods were emitted over the whole.
     *
     * @param applications which method applies the helper a row is about to what the row writes, by
     *                     where the row is written. No source wrote the application, so there is no
     *                     operand of the row to look it up by, and where a row stands is what tells
     *                     it from every other
     */
    public record Emitted(Map<String, Hir.FnDef> defs, Map<Hir.Expr, String> methods,
                          Map<SourcePos, String> applications) {
    }

    /**
     * The definitions to emit for {@code module}'s rows, by the name each is emitted under, and the
     * operand each is for.
     *
     * <p>An expectation written as a bare case name has none: it asserts which arm the behavior
     * answered with and nothing under it, so there is no value to compute and nothing to emit.
     *
     * <p>{@code placed} is {@link #placed}'s own answer, handed in rather than asked for here: a
     * caller minting more than one family of definition from one module's rows and fakes — a row's
     * operand, a fixture's value entry — asks {@link #placed} once and hands every miner the same
     * list, for the reason its own doc states: two walks are two orders.
     */
    public static Emitted emitted(CheckSurface surface, DeclarationNewtypes newtypes,
                                  List<Placed> placed) {
        Map<String, Hir.FnDef> out = new LinkedHashMap<>();
        Map<Hir.Expr, String> methods = new IdentityHashMap<>();
        Map<SourcePos, String> applications = new LinkedHashMap<>();
        for (int i = 0; i < placed.size(); i++) {
            Hir.Expr operand = placed.get(i).operand();
            RowPosition position = placed.get(i).position();
            if (computesNothing(placed.get(i))) {
                continue;
            }
            String name = methodFor(i);
            if (position instanceof RowPosition.AppliesAHelper) {
                if (applications.put(operand.pos(), name) != null) {
                    throw new IllegalStateException("two rows are written at " + operand.pos());
                }
            } else {
                methods.put(operand, name);
            }
            // Wrapped and then handed to the stage every definition of this module went through.
            // Which passes that is is the stage's to know: once a row's operand is a function, where
            // it came from stops mattering to the pipeline that reads functions, and a list of
            // passes here would be that pipeline written a second time — the shape this change
            // exists to remove.
            // Carrying no termination guarantee, because a row's operand does not claim one: what
            // stops it is the budget the row is evaluated under, which is why a row may apply a
            // `partial` helper at all. Claiming one here would hold the operand to a rule about
            // declarations — and report it as a declaration, under a name the author never wrote and
            // cannot mark.
            // What the position contributes, written as what this function answers with: it is
            // the channel the pipeline already pushes into a body, so a row's brackets take their
            // collection from it as an empty collection in any body takes its element type. For a
            // value the model is given the same type is also required, and the pipeline's own check
            // of a declared return holds it. An expectation contributes and requires nothing — a
            // row may state what the behavior does not answer with — so the check is not made of it.
            //
            // The position travels on the definition rather than beside it. Which of the two this
            // is, and every other question a rule has about the position, is then asked of the
            // definition the rule is holding; a set of names kept alongside is a second thing to
            // keep in step, and the rule that forgot to consult one asked whether the name was
            // authored instead — which is true of any definition another module wrote.
            Type given = position.contextual();
            Hir.RetType answers = given == null ? null : Hir.RetType.of(given, operand.pos());
            Hir.FnDef wrapped = new Hir.FnDef(WrittenName.synthetic(name, operand.pos()),
                    surface.name(), List.of(), answers, new Hir.FnBody.Written(operand),
                    new Hir.Modifiers(true, true), new DefinitionRole.RowValue(position),
                    operand.pos());
            out.put(name, Desugared.Fn.desugar(wrapped, newtypes).read());
        }
        return new Emitted(out, methods, Collections.unmodifiableMap(applications));
    }

    /** Whether an expression is a bare name standing for a declared type — the form an expectation
     *  takes when it asserts the arm and nothing under it. */
    static boolean assertsAnArm(Hir.Expr e) {
        return e instanceof Hir.Var.Denoting d
                && d.denotes() instanceof souther.compiler.types.ValueName.OfType;
    }
}
