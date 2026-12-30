package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.core.CompleteSignature;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Localizable;
import souther.compiler.diag.Region;
import souther.compiler.diag.msg.DeclarationMessage;
import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.msg.NameMessage;
import souther.compiler.diag.msg.TypeMessage;
import souther.compiler.diag.msg.ModuleMessage;
import souther.compiler.diag.msg.AttemptMessage;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.OccurrenceLineage;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ApplicationDerivationCause;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.DerivedReferenceOrigin;
import souther.compiler.types.ReachName;
import souther.compiler.types.ReferenceDerivationCause;
import souther.compiler.types.ReferenceOrigin;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Types an expression and produces the Core node for it, carrying the type this decided (issue #81):
 * the backend emits from what this returns instead of inferring the same types a second time.
 *
 * <p>The switch over expression kinds is here; the kinds with rules of their own live next door —
 * {@link CallElaborator}, {@link BinaryElaborator}, {@link MatchElaborator} — and the bottom an
 * empty collection carries is {@link BottomInfer}'s.
 */
public final class Elaborator {

    private Elaborator() {}

    // --- expression typing (shared with the backend) ---

    /** No required behaviors are in scope (decoders, encoders, invariants — spec §invariant-expressions, §purity). */
    static final Map<ValueName.Behavior, ReqSig> NO_REQS = Map.of();


    public static Type typeOf(Hir.Expr e, Scope env, CheckContext ctx) {
        return typeOf(e, env, ctx, null);
    }

    /** The type of {@code e}, discarding the Core the elaboration produced — for the checks that ask
     * only whether an expression types (a decoder, a helper's standalone check). What a clause of a
     * declaration comes to is not one of them: it is elaborated once and kept, because something
     * runs it (issue #1080). */
    public static Type typeOf(Hir.Expr e, Scope env, CheckContext ctx, Type expected) {
        return elaborate(e, env, ctx, expected).type();
    }

    /**
     * {@code body}, the whole of a definition or a clause, typed, with each function it binds of one
     * type ({@link OneTypeForABinding}): read again for as long as a reading finds a function used
     * at more than it was read at. One refused is read on past everything it is refused for, since a
     * use after that may say more, and is refused only where that said nothing new: what could not
     * be read may be readable by what was learned beside it.
     */
    static Core elaborateWhole(Hir.Expr body, Scope env, CheckContext ctx, Type expected) {
        OneTypeForABinding functions = new OneTypeForABinding(ctx.kinds(), ctx.sums());
        Core typed;
        try {
            typed = elaborateOver(functions, FunctionsAnswered.boundIn(body), env, ctx, expected);
        } catch (CompileException refused) {
            throw functions.refusedOne() ? refused : ofNoKnownType(functions, refused);
        }
        CompileException unknown = ofNoKnownType(functions, null);
        if (unknown != null) {
            throw unknown;
        }
        return typed;
    }

    /** The same, where nothing in {@code body} may say what a function it binds takes: that is no
     *  refusal, and {@code functions} is left holding what was found of each. */
    static Core elaborateOver(OneTypeForABinding functions, Hir.Expr body, Scope env,
                              CheckContext ctx, Type expected) {
        CheckContext settling = ctx.settling(functions);
        return elaborateOver(functions, () -> elaborate(body, env, settling, expected));
    }

    /**
     * Reads {@code body}, some of which is said where its definition is read, for what it settles
     * itself. What a function it answers takes, or one it binds that nothing in it says the type of,
     * is read as nothing known. Read to its end whatever is refused in it, {@code functions} then
     * holding each part that is ({@link OneTypeForABinding#refusedWhateverIsSaid}).
     */
    static void elaborateForItsReaders(OneTypeForABinding functions, Hir.Expr body, Scope env,
                                       CheckContext ctx) {
        CheckContext settling = ctx.settling(functions);
        OptionalInt arity = functionArity(body);
        Supplier<Core> reading = arity.isEmpty() ? () -> elaborate(body, env, settling, null)
                : () -> elaborateFunctionValueOfUnknownAnswer(body,
                        Collections.nCopies(arity.getAsInt(), Type.NEVER), env, settling);
        functions.leavesTheRestToReaders();
        try {
            elaborateOver(functions, reading);
            if (functions.ofNoKnownType(false) == null) {
                return;
            }
        } catch (CompileException | Unanswerable _) {
            // what it is refused for is asked of the reading that goes on past it
        }
        if (functions.goingOn()) {
            return;
        }
        // What the uses give a function is all in hand only once they are weighed. One not weighed
        // yet is not one a reader has to say the type of.
        try {
            while (learnsGoingOn(functions, reading)) { }
        } catch (CompileException _) {
            // the uses of one do not go together, which is asked of each function apart
        }
    }

    private static Core elaborateOver(OneTypeForABinding functions, Supplier<Core> reading) {
        while (true) {
            functions.read(false);
            Core typed;
            try {
                typed = reading.get();
            } catch (CompileException refused) {
                if (!functions.anyLambda() || !learnsGoingOn(functions, reading)) {
                    throw refused;
                }
                continue;
            }
            if (!functions.toReadAgain()) {
                return typed;
            }
            functions.settleByParts();
        }
    }

    /** The refusal of a function nothing says the type of, or {@code otherwise} where there is
     *  none. */
    private static CompileException ofNoKnownType(OneTypeForABinding functions,
                                                  CompileException otherwise) {
        Hir.LetIn li = functions.ofNoKnownType(otherwise != null);
        if (li == null) {
            return otherwise;
        }
        // What rests on a name that denotes nothing is not known to apply nothing.
        Hir.Var.Unanswered nothing = HelperInliner.theFirstUnansweredIn(li);
        if (nothing != null) {
            throw new Unanswerable(nothing.pos());
        }
        return ofNoKnownType(li);
    }

    /** The refusal of the function {@code li} binds, nothing saying its type. */
    static CompileException ofNoKnownType(Hir.LetIn li) {
        return ofNoKnownType(li, li.body().pos());
    }

    /** The same, said {@code at} there where the function has a name an author wrote. */
    static CompileException ofNoKnownType(Hir.LetIn li, SourcePos at) {
        Hir.Binder binder = li.binder();
        return CompileException.of(HelperInliner.isComposed(binder.name())
                ? Diagnostic.at(binder.pos())
                        .say(new NameMessage.NothingSaysWhatThisFunctionTakes()).build()
                : Diagnostic.at(at)
                        .say(new HelperMessage.TheFunctionsTypeCannotBeRead(binder.name()))
                        .build());
    }

    /** Whether the reading a body was refused in, or reading it on past that, learned more of what a
     *  function takes. */
    private static boolean learnsGoingOn(OneTypeForABinding functions, Supplier<Core> reading) {
        readGoingOn(functions, reading);
        return functions.toReadAgain();
    }

    private static void readGoingOn(OneTypeForABinding functions, Supplier<Core> reading) {
        functions.read(true);
        try {
            // What it says of the functions is what it is read for, and not what it comes to.
            var _ = reading.get();
        } catch (CompileException | Unanswerable _) {
            // what was found before that stands
        }
    }

    /**
     * Types {@code e} and produces the Core node for it, carrying the type this decided (issue #81).
     * The backend emits from what this returns instead of inferring the same types a second time.
     *
     * <p>Bidirectional typing: {@code expected} is the type this expression is checked against, pushed
     * down from the surrounding context (a declared field type, a declared return type). It may be
     * {@code null} — no context — in which case this behaves exactly as pure bottom-up synthesis.
     * Every caller says which: one whose position is of a type hands that over ({@link #stated}).
     * Only a few arms consume it: the empty-collection leaves ([], Map.empty, Set.empty) adopt it,
     * and a generic call pre-binds its result-type variables from it, so a fold whose seed is an
     * empty collection has its accumulator pinned by context before the step is checked.
     */
    public static Core elaborate(Hir.Expr e, Scope env, CheckContext ctx, Type expected) {
        if (ctx.functions() == null) {
            return elaborateWhole(e, env, ctx, expected);
        }
        int before = ctx.functions().begins(e);
        try {
            PartsOfABody.Place place = opens(e, env, ctx, expected);
            if (place != null) {
                return elaborateAt(place, e, env, ctx, expected);
            }
            Core read;
            try {
                read = equatableCollections(elaborating(e, env, ctx, expected));
            } catch (CompileException refused) {
                if (!goingOn(ctx)) {
                    throw refused;
                }
                ctx.functions().refuses(e, before, refused);
                readUnread(e, before, env, ctx);
                read = new Core.Unreachable("", ofThoughRefused(e, expected, ctx), ctx.lineage(),
                        e.pos());
            }
            ctx.functions().comesTo(e, read.type());
            return read;
        } finally {
            ctx.functions().ends();
        }
    }

    /** {@code e} read at {@code opened}, which no reading that goes on past a refusal opens. It is
     *  apart from what is read at none: that stands on the call stack at each body in a body, and
     *  would hold there what it has no use for. */
    private static Core elaborateAt(PartsOfABody.Place opened, Hir.Expr e, Scope env,
                                    CheckContext ctx, Type expected) {
        try (PartsOfABody.Place place = opened) {
            Core read = place.standsAs() instanceof Core stood ? stood
                    : equatableCollections(elaborating(e, env, ctx, expected));
            place.comesTo(read, read.type());
            ctx.functions().comesTo(e, read.type());
            return read;
        }
    }

    /** The place {@code e} is read at as a part of the body, or null where it is none, which is
     *  asked here and not by what reads it: that stands on the call stack while it does. */
    private static PartsOfABody.Place opens(Hir.Expr e, Scope env, CheckContext ctx,
                                            Type expected) {
        if (!ctx.functions().parts().standsApart(e, env)) {
            return null;
        }
        return ctx.functions().parts().opens(e, env, expected, (scope, place) -> {
            Core again = equatableCollections(elaborating(e, scope, ctx, expected));
            place.comesTo(again, again.type());
        });
    }

    /** What {@code li} binds, read as a part of the body where it is one. */
    private static Bound boundHere(Hir.LetIn li, Scope env, CheckContext ctx) {
        BindingId binding = li.binder().id();
        try (PartsOfABody.Place place = opensBinding(li, env, ctx)) {
            Bound bound = (place != null && place.standsAs() instanceof Bound stood)
                    ? new Bound(stood.value(), stood.type(), env.binding(li.binder(),
                            stood.type(), stood.inner().writtenAs(binding), li.value()))
                    : bound(li, env, ctx);
            if (place != null) {
                place.comesTo(bound, bound.inner().bindings().get(binding));
            }
            return bound;
        }
    }

    /** The place what {@code li} binds is read at as a part of the body, or null likewise. */
    private static PartsOfABody.Place opensBinding(Hir.LetIn li, Scope env, CheckContext ctx) {
        return ctx.functions().parts().opensBinding(li, env, (scope, place) -> {
            Bound again = bound(li, scope, ctx);
            place.comesTo(again, again.inner().bindings().get(li.binder().id()));
        });
    }

    /** Whether {@code e} compares two values or joins two conditions, and so is a {@code Bool}
     *  whatever stands on either side. */
    static boolean answersATruth(Hir.Expr e) {
        return e instanceof Hir.Binary two
                && (two.op().compares() || two.op().joinsTwoConditions());
    }

    /** The type that {@code e}, refused for a part whose type is yet to be said, is of whatever that
     *  is said to be, or {@link Type#NEVER} where it has none: that of a comparison or of what is
     *  built, and of a choice what its branches come to. Refused with every part known, it is wrong
     *  and of no type. */
    private static Type ofThoughRefused(Hir.Expr e, Type expected, CheckContext ctx) {
        boolean[] unsaid = {false};
        Hir.forEachChild(e, part -> unsaid[0] |= Type.mentions(ctx.functions().cameTo(part),
                t -> t instanceof Type.Never));
        if (!unsaid[0]) {
            return Type.NEVER;
        }
        if (answersATruth(e)) {
            return Type.BOOL;
        }
        if (e instanceof Hir.NewData built && built.typeName() instanceof Hir.Name.Denoting name) {
            return Type.ref(name.type());
        }
        if (!(e instanceof Hir.If || e instanceof Hir.IfConstructed || e instanceof Hir.Match)) {
            return Type.NEVER;
        }
        List<Type> branches = answeredBy(e).stream().map(ctx.functions()::cameTo).toList();
        if (branches.stream().anyMatch(each -> Type.mentions(each, t -> t instanceof Type.Never))) {
            return Type.NEVER;
        }
        OneTypeForAPosition one =
                OneTypeForAPosition.of(expected, branches, ctx.kinds(), ctx.sums());
        return one.goTogether() == branches.size() ? one.type() : Type.NEVER;
    }

    /**
     * Reads each part of {@code e} that was not read since {@code before}, {@code e} having been
     * refused ahead of it: what it gives the functions it uses is given whatever {@code e} is
     * refused for. A name {@code e} binds over it that nothing written says the type of is of none
     * that is known.
     */
    private static void readUnread(Hir.Expr e, int before, Scope env, CheckContext ctx) {
        BiConsumer<Hir.Expr, Scope> reading = (part, scope) -> {
            if (!ctx.functions().readSince(before, part)) {
                elaborate(part, scope, ctx, null);
            }
        };
        switch (e) {
            // What one stands for is no part of the body.
            case Hir.Materialised _ -> { }
            // Named as what is applied, a function is handed to nothing.
            case Hir.Apply call -> {
                if (!(call.function() instanceof Hir.Var)) {
                    reading.accept(call.function(), env);
                }
                call.args().forEach(each -> reading.accept(each, env));
            }
            case Hir.LetIn li -> {
                reading.accept(li.value(), env);
                Type written = annotatedType(li, ctx.symbols());
                reading.accept(li.body(), written == null ? ofNoType(List.of(li.binder()), env, ctx)
                        : env.binding(li.binder(), written, li.value()));
            }
            case Hir.Block block -> reading.accept(block.body(),
                    ofNoType(block.params(), env, ctx));
            case Hir.Match match -> {
                reading.accept(match.scrutinee(), env);
                match.cases().forEach(each -> reading.accept(each.body(), each.binding() == null
                        ? env : ofNoType(List.of(each.binding()), env, ctx)));
            }
            case Hir.IfConstructed choice -> {
                reading.accept(choice.construct(), env);
                reading.accept(choice.then(), choice.binder() == null
                        ? env : ofNoType(List.of(choice.binder()), env, ctx));
                choice.els().forEach(each -> reading.accept(each.body(), env));
            }
            case Hir.Expansion ex -> {
                ex.bound().forEach(each -> reading.accept(each.value(), env));
                reading.accept(ex.body(),
                        ofNoType(ex.bound().stream().map(Hir.Bound::binder).toList(), env, ctx));
            }
            default -> Hir.forEachChild(e, each -> reading.accept(each, env));
        }
    }

    /** {@code env} with {@code binders} bound, whose types nothing that was read says. */
    private static Scope ofNoType(List<Hir.Binder> binders, Scope env, CheckContext ctx) {
        Scope inner = env;
        for (Hir.Binder each : binders) {
            ctx.functions().leavesUnsaid(each.id());
            inner = inner.with(each, Type.NEVER);
        }
        return inner;
    }

    /**
     * Refuses a {@code Set} or a {@code Map} that would have to compare a function. Asked of what
     * elaboration decided rather than of what was written, because such a collection need not be
     * written to exist: {@code List.distinct} grows a seen-set of its elements, and only the
     * elaborated type says what those are.
     */
    private static Core equatableCollections(Core c) {
        TypeOps.UncomparableIn bad = TypeOps.uncomparableCollection(c.type());
        if (bad == null) {
            return c;
        }
        // which collection asked is part of the answer: a Set asks whether two elements are equal and
        // a Map whether two keys are, and the report says which of the two it was
        throw CompileException.of(Diagnostic.at(c.pos())
                .say(bad instanceof TypeOps.UncomparableIn.MapKey
                        ? new TypeMessage.AMapKeyIsComparedAndAFunctionIsNot(Type.show(bad.type()))
                        : new TypeMessage.ASetElementIsComparedAndAFunctionIsNot(
                                Type.show(bad.type())))
                .build());
    }

    /** {@code e} typed where it stands, or before what it stands in where that is too deep. */
    private static Core elaborating(Hir.Expr e, Scope env, CheckContext ctx, Type expected) {
        return ReadFromLessDeep.of(e, env, ctx, expected, () -> readingOf(e, env, ctx, expected));
    }

    /** {@code e} typed as the form it is. Each form that reads what stands in it does so in a method
     *  of its own: this stands on the call stack once for every expression around the one being read,
     *  and what one form works with would be room taken by all of them. */
    private static Core readingOf(Hir.Expr e, Scope env, CheckContext ctx,
                                  Type expected) {
        return switch (e) {
            case Hir.IntLit x -> new Core.Int(x.value(), Type.INT, x.pos());
            case Hir.DecimalLit x -> new Core.Decimal(x.value(), Type.DECIMAL, x.pos());
            case Hir.StringLit x -> new Core.Str(x.value(), Type.STRING, x.pos());
            case Hir.BoolLit x -> new Core.Bool(x.value(), Type.BOOL, x.pos());
            // It answers no value, so its type is `Never` — but the position it stands in still has a
            // shape to leave behind, and where the position states one that is what is recorded. A
            // position that states none leaves `Never`, and a sibling branch may still fix it at the
            // join (a `match` arm beside one that answers a value).
            case Hir.Unreachable u ->
                    new Core.Unreachable(u.reason(), decided(expected) == null ? Type.NEVER : expected,
                            ctx.lineage(), u.pos());
            case Hir.Tuple tup -> elaborateTuple(tup, env, ctx, expected);
            case Hir.TupleGet tg -> elaborateTupleGet(tg, env, ctx);
            case Hir.Neg neg -> elaborateNeg(neg, env, ctx);
            case Hir.LetIn li -> elaborateLetIn(li, env, ctx, expected);
            case Hir.Expansion ex -> ApplicationsRead.of(ex, env, ctx, expected,
                    () -> expansion(ex, env, ctx, expected));
            // A build of a value elaborates as the value does, in the copy the build is: the walk
            // is where the copy it stands in is known, and the node says which build this is.
            case Hir.ValueBuild build -> materialisedValue(build, ctx);
            case Hir.ValueInvocation call -> valueInvocation(call, env, ctx);
            case Hir.Materialised m ->
                    elaborate(m.body(), env, ctx.building(m.value(), m.site()), expected);
            // A block where a function is expected is that function: the context said what it
            // takes, so nothing has to be read off its applications. Where the position keeps it
            // rather than applies it, the emitter makes it a closure (spec §blocks).
            // A function is no optional, so where one is stated it is what the optional holds.
            case Hir.Block block when (expected instanceof Type.OptionOf held
                    ? held.element() : expected) instanceof Type.FnOf want ->
                    elaborateFunctionValue(block, want, env, ctx);
            // A name written where a value goes is the function it names, and that function's
            // declaration says what it takes where no position does. Anywhere else no position
            // says what function it is, so there is nothing to type it as and it is refused where
            // it is written.
            case Hir.Block block -> elaborateBlockNoPositionTypes(block, env, ctx);
            // A name nothing answered has no meaning to work out, and the definition it is in has
            // none either: reported where it is written, and abandoned here.
            case Hir.Var.Unanswered v -> throw new Unanswerable(v.pos());
            case Hir.Var.Denoting v -> elaborateName(v, env, ctx, expected);
            case Hir.FieldAccess fa -> elaborateFieldAccess(fa, env, ctx);
            case Hir.Apply call -> elaborateApply(call, env, ctx, expected);
            case Hir.Binary bin -> BinaryElaborator.elaborateBinary(bin, env, ctx, expected);
            case Hir.NewData nd -> elaborateNewData(nd, env, ctx);
            case Hir.Match m -> MatchElaborator.elaborateMatch(m, env, ctx, expected);
            case Hir.If iff -> elaborateIf(iff, env, ctx, expected);
            case Hir.IfConstructed ic -> elaborateIfConstructed(ic, env, ctx, expected);
            case Hir.ListLit lit -> elaborateListLit(lit, env, ctx, expected);
            case Hir.RowCollection row -> elaborateRowCollection(row, env, ctx, expected);
            case Hir.ListComp comp -> elaborateListComp(comp, env, ctx, expected);
        };
    }

    private static Core elaborateTuple(Hir.Tuple tup, Scope env, CheckContext ctx, Type expected) {
        // A pushed-down tuple type reaches each element, so a written `(Set<Int>, List<Int>)`
        // fixes the empty collections the tuple seeds rather than leaving them bottoms (#74).
        List<Type> want = (expected instanceof Type.TupleOf te
                && te.elements().size() == tup.elements().size()) ? te.elements() : null;
        List<Core> elems = new ArrayList<>();
        List<Type> elemTypes = new ArrayList<>();
        for (int i = 0; i < tup.elements().size(); i++) {
            Core el = elaborate(tup.elements().get(i), env, ctx,
                    want == null ? null : want.get(i));
            elems.add(el);
            elemTypes.add(el.type());
        }
        return new Core.Tuple(elems, Type.tuple(elemTypes), tup.pos());
    }

    private static Core elaborateTupleGet(Hir.TupleGet tg, Scope env, CheckContext ctx) {
        Core tuple = elaborate(tg.tuple(), env, ctx, null);
        Type tt = tuple.type();
        if (!(tt instanceof Type.TupleOf to)) {
            throw CompileException.of(Diagnostic
                            .at(tg.pos()).say(new TypeMessage.ATuplePatternNeedsATuple(Type.show(tt))).build());
        }
        if (to.elements().size() != tg.arity()) {   // exact arity, in either direction (Elm)
            throw CompileException.of(Diagnostic
                            .at(tg.pos()).say(new TypeMessage.ThePatternBindsAnotherNumberOfNames(String.valueOf(tg.arity()), String.valueOf(to.elements().size()))).build());
        }
        return new Core.TupleGet(tuple, tg.index(), tg.arity(),
                to.elements().get(tg.index()), tg.pos());
    }

    private static Core elaborateNeg(Hir.Neg neg, Scope env, CheckContext ctx) {
        Core operand = elaborate(neg.operand(), env, ctx, null);
        Type t = operand.type();
        // A Rational among them: the negation answers the type it is given, and a model able
        // to write `0 - r` and not `-r` would have the negation of a number depend on which
        // spelling reaches an operator table (ADR-0116).
        if (t != Type.INT && t != Type.DECIMAL && t != Type.RATIONAL) {
            throw CompileException.of(Diagnostic
                            .at(neg.reportedAt())
                            .say(new TypeMessage.UnaryMinusNeedsANumber(Type.show(t))).build());
        }
        return new Core.Neg(operand, t, ctx.lineage(), neg.pos());
    }

    private static Core elaborateLetIn(Hir.LetIn li, Scope env, CheckContext ctx, Type expected) {
        // Asked ahead of the body, so that the outermost let is what it is first asked of.
        boolean onlyChecked = li.value() instanceof Hir.Block
                && !ctx.functions().readInTheirScope().reads(li);
        Bound bound = boundHere(li, env, ctx);
        Core body = elaborate(li.body(), bound.inner(), ctx, expected);
        if (onlyChecked) {
            return body;   // it stood here to be checked
        }
        return new Core.LetIn(CoreBinders.of(li.binder()), bound.type(),
                Core.standingAs(bound.value(), bound.type()), body, body.type(), li.pos());
    }

    /** A block where no position says what function it is. */
    private static Core elaborateBlockNoPositionTypes(Hir.Block block, Scope env,
                                                      CheckContext ctx) {
        List<Type> takes = declaredTakes(block, env, ctx);
        if (takes == null && block.named() != null
                && block.named().target() instanceof ValueName.Behavior behavior) {
            // Its declaration says, and nothing here may reach the behavior it is.
            throw CompileException.of(namesAnotherThing(Diagnostic.at(block.pos()),
                    behavior.name(), "kind.behavior").build());
        }
        if (takes == null) {
            throw CompileException.of(Diagnostic
                    .at(block.pos()).say(new NameMessage.NothingSaysWhatThisFunctionTakes()).build());
        }
        return elaborateFunctionValueOfUnknownAnswer(block, takes, env, ctx);
    }

    /** What the name is was answered when the module's names were resolved; what is left here is its
     *  type. A binding is looked up, a unit data is its own value (spec §unit-data), and anything
     *  else is not a value — reported under the name that was written. */
    private static Core elaborateName(Hir.Var.Denoting v, Scope env, CheckContext ctx,
                                      Type expected) {
        return switch (v.denotes()) {
            // A binding with no type here is not a naming question: an inference probe types a
            // body before the binding it asks about has one, and reads the report to find out.
            case ValueName.Local local when expected instanceof Type.FnOf wanted
                    && givenTo(v, wanted, ctx) instanceof Type answers ->
                    new Core.Unreachable("", isSaidByUses(wanted) ? env.typeOf(local.id())
                            : Type.fn(wanted.params(), answers), ctx.lineage(), v.pos());
            case ValueName.Local local when env.typeOf(local.id()) != null ->
                    new Core.Read(v.name(), local.id(), env.typeOf(local.id()), v.pos());
            case ValueName.OfType named when named.type() instanceof TypeSymbol.AtModule declared
                    && ctx.kinds().of(declared.key()) == DeclarationKind.UNIT ->
                    new Core.UnitValue(named.type(), Type.ref(named.type()), v.pos());
            // `None`: the empty optional. What it is an optional of is the position's to say,
            // and where the position says nothing it is the bottom a later one fixes, as the
            // element of `[]` is.
            case ValueName.Builtin b when b.equals(ValueName.Builtin.NONE) ->
                    new Core.OptionNone(expected instanceof Type.OptionOf ? expected
                            : Type.option(Type.NOTHING), v.pos());
            // a library name written with no parameter list where it was declared: a value,
            // typed from the context as `[]` is
            case ValueName.Stdlib _ -> {
                Core value = CallElaborator.libraryValue(v, ctx, expected);
                if (value == null) {
                    throw notAValue(v, env, ctx);   // a library function, not a library value
                }
                yield value;
            }
            // A value this representation kept standing, read under the signature its own check
            // settled. What the value is a constant of is not asked here: that is folded into
            // the reference where the reference is written, so nothing downstream of this has
            // to learn that a name can stand for one.
            case ValueName.Helper _ when ctx.preserved().valueKept(v.denotes()) != null ->
                    keptValue(ctx.preserved().valueKept(v.denotes()), v.origin(), v.pos());
            default -> throw notAValue(v, env, ctx);
        };
    }

    private static Core elaborateApply(Hir.Apply call, Scope env, CheckContext ctx,
                                       Type expected) {
        if (expected != null && ctx.functions() != null) {
            ctx.functions().statesAnswer(call, expected);
        }
        Core answered = ApplicationsRead.of(call, env, ctx, expected,
                () -> CallElaborator.elaborateCall(call, env, ctx, decided(expected)));
        // What it answers is a function this reads by now, and is handed over here.
        return (expected instanceof Type.FnOf wanted
                && givenTo(call, wanted, ctx) instanceof Type answers && !isSaidByUses(wanted))
                ? new Core.Unreachable("", Type.fn(wanted.params(), answers), ctx.lineage(),
                        call.pos())
                : answered;
    }

    private static Core elaborateNewData(Hir.NewData nd, Scope env, CheckContext ctx) {
        if (!(nd.typeName() instanceof Hir.Name.Denoting built)) {
            // reported where the name is written; this definition has no meaning to work out
            throw new Unanswerable(nd.pos());
        }
        // Which form the name was declared in, asked of what was settled when its module
        // was indexed. A construction builds a product and nothing else, and reading the
        // declaration to find that out is reading a tree to answer a question about its
        // form — which is how a body came to be checked again for a declaration of another
        // module that had only moved.
        if (!(built.type() instanceof TypeSymbol.AtModule constructed)
                || ctx.kinds().of(constructed.key()) != DeclarationKind.PRODUCT) {
            throw CompileException.of(Diagnostic
                            .at(built.name().reportedAt())
                            .say(new DataMessage.ItCannotBeConstructedHere(built.name().quoted())).build());
        }
        // By here every spread that names a value names a binding in force: a value spread
        // was bound ahead of the construction when it was inlined, so Core reads the binding
        // it copies from. What remains unbound is a name that stands for no value — a
        // behavior, a function, a name nothing declares — and a spread reads a value's
        // fields, so it is refused the way the name would be anywhere else a value goes.
        List<Core.Read> spreads = new ArrayList<>();
        for (Hir.Var s : nd.spreads()) {
            if (!(s instanceof Hir.Var.Denoting named
                    && named.denotes() instanceof ValueName.Local local)) {
                throw notAValue(s, env, ctx);
            }
            spreads.add(new Core.Read(s.name(), local.id(), env.typeOf(local.id()), s.pos()));
        }
        List<Core.FieldValue> values = DataChecker.checkConstruction(built.written(),
                nd.inits(), spreads, nd.pos(),
                ctx.layout().of(constructed), ctx.fieldTypes().of(constructed), env, ctx,
                nd.mayOmitOptionalFields());
        return new Core.Construct(constructed, values, Type.ref(constructed), ctx.lineage(),
                nd.pos());
    }

    private static Core elaborateIf(Hir.If iff, Scope env, CheckContext ctx, Type expected) {
        Core cond = requireTyped(iff.cond(), Type.BOOL, env, ctx, "if condition");
        // Each branch is lifted before the join, so a field taking `T?` can be given a value
        // on one side and `None` on the other and still have one type (spec §algebraic-types).
        Core then = liftIntoOption(elaborate(iff.then(), env, ctx, expected), expected,
                ctx.kinds(), ctx.sums());
        Core els = liftIntoOption(elaborate(iff.els(), env, ctx, expected), expected,
                ctx.kinds(), ctx.sums());
        Type tt = then.type();
        Type et = els.type();
        OneTypeForAPosition one = OneTypeForAPosition.of(expected, List.of(tt, et),
                ctx.kinds(), ctx.sums());
        if (one.goTogether() == 2) {
            Type joined = one.type();
            return new Core.If(cond, Core.standingAs(then, joined),
                    Core.standingAs(els, joined),
                    new Core.ForkPlace(ctx.occurrenceOf(iff.origin()), ctx.within()),
                    joined, iff.pos());
        }
        if (tt instanceof Type.FnOf && et instanceof Type.FnOf) {
            throw CompileException.of(Diagnostic.at(iff.pos(), 2)
                    .say(new HelperMessage.TheBranchesAnswerDifferentFunctionTypes(
                            Type.show(tt), Type.show(et)))
                    .build());
        }
        throw CompileException.of(Diagnostic
                        .at(iff.pos(), 2)
                        .secondary(iff.then().reportedAt(),
                                new TypeMessage.TheThenBranchProduces(Type.show(tt)))
                        .secondary(iff.els().reportedAt(),
                                new TypeMessage.TheElseBranchProduces(Type.show(et)))
                        .hint(new TypeMessage.MakeBothBranchesProduceOneType())
                        .say(new TypeMessage.TheBranchesOfThisIfDisagree()).build());
    }

    private static Core elaborateIfConstructed(Hir.IfConstructed ic, Scope env, CheckContext ctx,
                                               Type expected) {
        Attempted attempted = attempted(ic, env, ctx);
        Core.Construct construct = attempted.construct();
        Core then = liftIntoOption(elaborate(ic.then(), attempted.then(), ctx, expected),
                expected, ctx.kinds(), ctx.sums());
        List<Core.ElseArm> arms = new ArrayList<>();
        List<Type> answers = new ArrayList<>(List.of(then.type()));
        for (Hir.ElseArm arm : ic.els()) {
            Core body = liftIntoOption(elaborate(arm.body(), env, ctx, expected), expected,
                    ctx.kinds(), ctx.sums());
            arms.add(new Core.ElseArm(arm.clause(), body));
            answers.add(body.type());
        }
        OneTypeForAPosition one = OneTypeForAPosition.of(expected, answers, ctx.kinds(),
                ctx.sums());
        Type joined = one.type();
        if (one.goTogether() < answers.size()) {
            // What the arm conflicts with is what the branches before it come to and not
            // the `then` branch's type: labelling `then` with that would name a type the
            // arm was not refused at and leave the arms between them out of the report.
            throw CompileException.of(Diagnostic
                            .at(ic.els().get(one.goTogether() - 1).body().reportedAt())
                            .say(new TypeMessage.ThisBranchAndThePrecedingOnes(
                                    Type.show(answers.get(one.goTogether())),
                                    Type.show(joined)))
                            .hint(new TypeMessage.MakeBothBranchesProduceOneType())
                            .build());
        }
        // Each arm stands as what all of them joined at, which is known only once the last
        // has been read.
        List<Core.ElseArm> standing = new ArrayList<>();
        for (Core.ElseArm arm : arms) {
            standing.add(new Core.ElseArm(arm.clause(), Core.standingAs(arm.body(), joined)));
        }
        return new Core.IfConstructed(construct, CoreBinders.of(ic.binder()),
                Core.standingAs(then, joined), standing,
                new Core.ForkPlace(ctx.occurrenceOf(ic.origin()), ctx.within()), joined,
                ic.pos());
    }

    private static Core elaborateListLit(Hir.ListLit lit, Scope env, CheckContext ctx,
                                         Type expected) {
        if (lit.elements().isEmpty()) {
            // `[]`: element type fixed by context (ADR-0028); adopt an expected list type
            return new Core.ListLit(List.of(),
                    expected instanceof Type.ListOf le ? le : Type.EMPTY_LIST, lit.pos());
        }
        List<Core> elements = new ArrayList<>();
        // an expected list type reaches each element, so a list of functions says what its
        // elements take without every one of them being annotated
        Type want = expected instanceof Type.ListOf le ? le.element() : null;
        for (Hir.Expr el : lit.elements()) {
            elements.add(elaborate(el, env, ctx, want));
        }
        OneTypeForAPosition one = OneTypeForAPosition.of(want,
                elements.stream().map(Core::type).toList(), ctx.kinds(), ctx.sums());
        Type elem = one.type();
        if (one.goTogether() < elements.size()) {
            // The element that parts from those before it is pointed at. What it conflicts
            // with is what they come to — one element's type only when there is one, which
            // is a fact about how long the list is rather than about where the type came
            // from. It is said instead, so `[1, "x", 2]` and `[1, 2, "x"]` are reported the
            // one way.
            throw CompileException.of(Diagnostic
                    .at(lit.elements().get(one.goTogether()).reportedAt())
                    .say(new TypeMessage.ThisElementAndThePrecedingOnes(
                            Type.show(elements.get(one.goTogether()).type()),
                            Type.show(elem)))
                    .hint(new TypeMessage.MakeEveryElementTheSameType())
                    .build());
        }
        // Each element stands as what all of them joined at, which is known only once the
        // last has been read.
        List<Core> standing = new ArrayList<>();
        for (Core element : elements) {
            standing.add(Core.standingAs(element, elem));
        }
        return new Core.ListLit(standing, Type.list(elem), lit.pos());
    }

    /**
     * A row's brackets, which say which collection they are only through the position they stand at
     * (spec §example-evaluable). Resolved into the form a body writes for that collection and
     * elaborated as that form, so a row and a body come to one value by one reading — there is no
     * second account of what a set or a map written this way is.
     *
     * <p>What is read from the position is which collection the brackets are and nothing else.
     * Whether the value belongs at the position is a different question, and one an input is held to
     * while an expectation is not ({@link RowPosition}), so it is not asked here.
     */
    private static Core elaborateRowCollection(Hir.RowCollection row, Scope env, CheckContext ctx,
                                               Type expected) {
        // The same brackets the author wrote, read as the list they are: one collection of
        // the source and not a second one made here.
        Hir.Expr written = new Hir.ListLit(row.elements(), row.origin(), row.pos(),
                row.region());
        Brackets brackets = contextualCollection(expected);
        // `[ ]` at a set or a map is the empty one, which is the value a body names rather
        // than a conversion of an empty list: what it holds has no element to say, and the
        // name takes it from the position as `Set.empty` does wherever it is written.
        boolean none = row.elements().isEmpty();
        return switch (brackets) {
            case SET -> elaborate(none ? empty("Set", row) : fromList("Set", written, row),
                    env, ctx, expected);
            case MAP -> elaborate(none ? empty("Map", row) : fromList("Map", written, row),
                    env, ctx, expected);
            case LIST -> elaborate(written, env, ctx, expected);
        };
    }

    /** A comprehension never reaches the backend: the Lower stage rewrites it to an {@code if}
     *  before a body is emitted, and the codec emitters desugar the expression they hold before
     *  elaborating it. It still types here, on the pre-lowering paths (a helper's standalone check),
     *  so the node produced is a type carrier, not something to emit. */
    private static Core elaborateListComp(Hir.ListComp comp, Scope env, CheckContext ctx,
                                          Type expected) {
        for (Hir.Expr g : comp.guards()) {
            requireType(g, Type.BOOL, env, ctx, "guard of a comprehension");
        }
        Core element = elaborate(comp.element(), env, ctx,
                expected instanceof Type.ListOf le ? le.element() : null);
        return new Core.ListLit(List.of(element), Type.list(element.type()), comp.pos());
    }

    /** Which collection a row's brackets are, read off the type the position contributes. */
    private enum Brackets { LIST, SET, MAP }

    /**
     * The collection {@code contextual} says the brackets are.
     *
     * <p>A list where nothing says, which is what the brackets are in a body and so what a row's
     * are wherever the position adds nothing — inside a lambda, at a `let` with no written type,
     * or at an expectation of a type that is not a collection. An optional position is read through:
     * a `?` field holding a set is a set written where the field admits absence, and the notation
     * question is about the collection rather than about whether it may be missing.
     */
    private static Brackets contextualCollection(Type contextual) {
        return switch (contextual) {
            case Type.SetOf _ -> Brackets.SET;
            case Type.MapOf _ -> Brackets.MAP;
            case Type.OptionOf o -> contextualCollection(o.element());
            case null, default -> Brackets.LIST;
        };
    }

    /** {@code <collection>.fromList(written)} — the form a body writes for the collection a row
     *  wrote in brackets, applied where the row wrote them. */
    private static Hir.Expr fromList(String collection, Hir.Expr written, Hir.RowCollection row) {
        souther.compiler.types.ValueName.Stdlib.Operation fromList =
                souther.compiler.types.ValueName.Stdlib.operation(collection, "fromList");
        // The operation is this pass's and the collection is the author's, so which reference of it
        // this is comes from the brackets they wrote. A row writes one collection and the value it
        // stands for is one operation, so it is the first thing that collection derived — and the
        // empty one below is the same first thing, the two being the two ways one row is read.
        return Hir.Apply.synthetic(collection + ".fromList",
                new souther.compiler.types.ReachName.OfLibrary(fromList),
                new DerivedReferenceOrigin(
                        new ReferenceDerivationCause.CollectionLiteral(row.origin()), 0),
                new ApplicationOrigin.Derived(
                        new ApplicationDerivationCause.CollectionLiteral(row.origin()), 0),
                List.of(written), row.pos(), row.region());
    }

    /** {@code <collection>.empty} — the value a body names for the empty collection a row writes
     *  in brackets, standing where the row wrote them. */
    private static Hir.Expr empty(String collection, Hir.RowCollection row) {
        souther.compiler.types.ValueName.Stdlib.Operation empty =
                souther.compiler.types.ValueName.Stdlib.operation(collection, "empty");
        // No source wrote this reference: the author wrote an empty collection, and the operation
        // it stands for is this pass's. Which reference it is comes from the brackets they did
        // write — the first thing that collection derived, as the filled one is.
        return Hir.Var.respelled(collection + ".empty",
                new souther.compiler.types.ReachName.OfLibrary(empty),
                new DerivedReferenceOrigin(
                        new ReferenceDerivationCause.CollectionLiteral(row.origin()), 0),
                row.pos(), row.region());
    }

    /** Elaborates {@code e} where {@code expected} is taken and checks it against that, returning
     * its Core standing as {@code expected}. */
    static Core requireTyped(Hir.Expr e, Type expected, Scope env, CheckContext ctx, String what) {
        return standing(e, elaborate(e, env, ctx, stated(expected)), expected, ctx.kinds(),
                ctx.sums(), what);
    }

    /**
     * {@code value}, which {@code e} elaborated to, placed where {@code expected} is taken: refused
     * where it may not stand there, and standing as {@code expected} where it may.
     *
     * <p>The check and what it decided in one step, so that a position that asks whether a value may
     * stand there holds the answer in the tree it builds rather than having asked and kept nothing.
     */
    static Core standing(Hir.Expr e, Core value, Type expected, DeclarationKinds kinds,
                         SumCases sums, String what) {
        requireType(e, value.type(), expected, kinds, sums, what);
        return Core.standingAs(value, expected);
    }


    static Core elaborateFieldAccess(Hir.FieldAccess fa, Scope env, CheckContext ctx) {
        Core targetCore = elaborate(fa.target(), env, ctx, null);
        Type target = targetCore.type();
        // What a `.` may name here, asked of the one reader of it: a record's own fields, a name
        // every case of a sum spreads, and a newtype's `value` and nothing of what it wraps. Which
        // of those this position is, and how far the names it wears come off, are answered there —
        // an elaboration deciding either for itself is a second reading of a field access, and the
        // reading a text is typed by and the reading an editor is told would then be two.
        Type read = fieldRead(ctx).of(target, fa.field());
        if (read != null) {
            return new Core.FieldAccess(targetCore, fa.field(), read, fa.pos());
        }
        // Nothing is readable, and what is left here is saying so. Asked of a sum only: what a type
        // is made of answers for anything — a data that is no sum is the one atom it is — and the
        // question is whether there are cases the author could open, which a type that is its own
        // single leaf has not.
        if (TypeOps.isSumType(target, ctx.kinds())) {
            List<TypeSymbol> cases = AtomSpace.subjectAtoms(target, ctx.kinds(), ctx.sums());
            // A sum carries no fields of its own — its cases do, and which case it is is not known
            // until it is opened. Saying that is the difference between "this value has no such
            // field" and "read it in each case", which is what the author has to write.
            List<String> without = new ArrayList<>();
            for (TypeSymbol c : cases) {
                if (!(ctx.symbols().declaredNode(c) instanceof Hir.Data cd)
                        || !TypeOps.hasField(cd, fa.field(), ctx.symbols())) {
                    without.add(c.name());
                }
            }
            Diagnostic.Builder d = Diagnostic
                    .at(fa.name().reportedAt());
            if (!without.isEmpty()) {
                d = d.hint(new ModuleMessage.TheseCasesHaveNoSuchField(fa.field(), String.join(", ", without)));
            } else if (target instanceof Type.Ref) {
                // Every case has the field and the read still fails, so what is missing is the shared
                // spread. Without saying so the author reads "a sum has no fields" while looking at
                // the field in every case.
                d = d.hint(new ModuleMessage.EveryCaseDeclaresItsOwn(fa.field()));
            }
            throw CompileException.of(d.say(new ModuleMessage.CannotReadAFieldOnASum(fa.field(), Type.show(target))).build());
        }
        throw CompileException.of(Diagnostic
                        .at(fa.name().reportedAt()).say(new DeclarationMessage.CannotReadAFieldOnThisValue(fa.field())).build());
    }

    /** What a {@code .} may name, in the world an elaboration reads: the declarations as this text
     *  has resolved them, which is what a check settling them has to go on — and refusing where one
     *  of them does not read, which a check is what reports. */
    private static FieldRead fieldRead(CheckContext ctx) {
        return new FieldRead(ctx.symbols(), ctx.sums(), ctx.kinds(), ctx.inners(),
                new ResolvedFieldTypes(ctx.symbols(), ctx.inners()),
                FieldRead.Unreadable.REFUSED);
    }

    /**
     * A function handed to a call left standing answering {@code returns} where what the call came to
     * takes {@code must}.
     *
     * <p>{@code handover} is the parameter it was handed to, where the callee names one and declares
     * it to answer a type of its own. One that {@code accumulates} answers what the call is building,
     * which is no parameter's to report, and it is said as that of the call by its name
     * {@code fnName}. Of a call no name is of, it is an argument that does not fit.
     */
    static CompileException theFunctionAnswersAnotherType(String fnName,
                                                          Hir.FunctionHandover handover,
                                                          boolean accumulates, Hir.Expr function,
                                                          Type must, Type returns, String what) {
        if (handover != null) {
            return theBlockAnswersAnotherType(handover, must, returns, answerRegion(function));
        }
        if (!accumulates || !HelperInliner.isAuthored(fnName)) {
            return doesNotFit(function, returns, must, what);
        }
        return CompileException.of(Diagnostic.at(answerRegion(function))
                .say(new HelperMessage.TheStepAnswersAnotherTypeThanTheAccumulator(fnName,
                        Type.show(returns), Type.show(must)))
                .build());
    }

    /**
     * {@code function}, a function value handed to a call, answering {@code result} where the call
     * takes what it answers as {@code result}: the accumulator a fold's step grows, or what a kept
     * operation's signature settled its function argument to answer.
     *
     * <p>A block written there answers it from its body, so the body is what stands as the wider
     * type and the block is of the parameters its body was read with; and a block under the
     * bindings it captures is that block, under those bindings. Any other function value stands as
     * a function answering {@code result}, taking what it took.
     *
     * <p>A function already standing as one taking less is answered for as the function it is, and
     * stands as before around what that comes to. Its own type is what its body was read with and
     * the type around it is what the call takes; rebuilt at the second, a block would say its body
     * was read with parameters it never was.
     */
    static Core answering(Core function, Type result) {
        Type.FnOf own = (Type.FnOf) function.type();
        if (own.result().equals(result)) {
            return function;
        }
        Type answers = Type.fn(own.params(), result);
        return switch (function) {
            case Core.Widen standing ->
                    Core.standingAs(answering(standing.value(), result), answers);
            case Core.Block block -> new Core.Block(block.params(), block.paramTypes(),
                    Core.standingAs(block.body(), result), block.pos());
            case Core.LetIn captures -> new Core.LetIn(captures.binder(), captures.bindType(),
                    captures.value(), answering(captures.body(), result), answers, captures.pos());
            default -> Core.standingAs(function, answers);
        };
    }

    /**
     * Types a block argument, binding its parameters to {@code paramTypes} (spec §blocks). The node
     * it answers with carries the {@link Type.FnOf} of the block — the parameter types the call
     * fixed, and the body's result.
     *
     * <p>The parameters are visible only inside the block's body, and its requirement set is
     * whatever it calls — which flows outward into the enclosing behavior's, so nothing about
     * requirements has to be written down (spec §requirement-propagation).
     *
     * <p>{@code handover} is the parameter the argument was handed to, where the callee declares
     * one by name, and null for a kernel. Where there is one, a value written in place of a function
     * and a block of another arity are reported against it, as they are at a call that is expanded.
     * {@code fnName} is what the call goes by, and a report names it where its author did.
     */
    static Core elaborateBlockArg(String fnName, Hir.FunctionHandover handover, Hir.Expr arg,
                                  Type.FnOf takes, Scope env, CheckContext ctx) {
        List<Type> paramTypes = takes.params();
        boolean named = HelperInliner.isAuthored(fnName);
        if (!(arg instanceof Hir.Block block)) {
            // a function-typed value — a helper's function parameter (spec §fn-declaration) —
            // stands in for a block: check its shape and yield its result type.
            Core value = elaborateFunctionValue(arg, takes, env, ctx);
            if (value.type() instanceof Type.FnOf fn) {
                if (fn.params().size() != paramTypes.size()) {
                    if (!named) {
                        throw AnotherNumberOfArguments.ofNoName(arg.pos(), fn.params().size(),
                                paramTypes.size());
                    }
                    throw new AnotherNumberOfArguments(Diagnostic.at(arg.pos())
                            .say(new HelperMessage.TheFunctionTakesAnotherNumberOfArguments(fnName,
                                    String.valueOf(paramTypes.size()),
                                    String.valueOf(fn.params().size())))
                            .build());
                }
                for (int i = 0; i < paramTypes.size(); i++) {
                    if (!TypeOps.assignable(paramTypes.get(i), fn.params().get(i),
                            ctx.kinds(), ctx.sums())) {
                        String given = Type.show(paramTypes.get(i));
                        String taken = Type.show(fn.params().get(i));
                        Diagnostic.Builder at = Diagnostic.at(arg.pos());
                        throw CompileException.of((named
                                ? at.say(new HelperMessage.TheFunctionTakesAnotherType(fnName,
                                        given, taken))
                                : at.say(new HelperMessage.TheFunctionHereTakesAnotherType(
                                        given, taken))).build());
                    }
                }
                // A function taking what the call hands its block, or more, stands as one taking
                // what the call hands it.
                return Core.standingAs(value, Type.fn(paramTypes, fn.result()));
            }
            if (goingOn(ctx) && value.type() instanceof Type.Never) {
                // Refused itself, and read on past that: a function that answers nothing.
                return new Core.Unreachable("", Type.fn(paramTypes, Type.NEVER), ctx.lineage(),
                        arg.pos());
            }
            if (handover != null) {
                throw aValueWhereAFunctionIsTaken(handover, arg);
            }
            Diagnostic.Builder at = Diagnostic.at(arg.pos());
            throw CompileException.of((named
                    ? at.say(new HelperMessage.ThisExpectsABlock(fnName))
                    : at.say(new HelperMessage.AFunctionIsTakenHere())).build());
        }
        if (handover != null && block.params().size() != paramTypes.size()) {
            throw new AnotherNumberOfArguments(Diagnostic.at(block.pos())
                    .say(new HelperMessage.TheBlockTakesAnotherNumberOfArguments(
                            handover.parameter(), handover.call(),
                            String.valueOf(paramTypes.size()),
                            String.valueOf(block.params().size())))
                    .build());
        }
        if (block.params().size() != paramTypes.size()) {
            throw new AnotherNumberOfArguments(Diagnostic.at(block.pos())
                    .say(new HelperMessage.TheBlockIsWrittenWithAnotherNumberOfParameters(
                            String.valueOf(paramTypes.size()),
                            String.valueOf(block.params().size())))
                    .build());
        }
        Scope inner = env;
        for (int i = 0; i < paramTypes.size(); i++) {
            inner = inner.with(block.params().get(i), paramTypes.get(i));
        }
        Core body = elaborate(block.body(), inner, ctx, settledAnswer(takes.result()));
        return new Core.Block(CoreBinders.all(block.params()), paramTypes, body, block.pos());
    }

    /** Whether an expression bound to a {@code let} is a function value: a lambda, or an {@code if}
     * whose branches are functions. Such a value cannot be inlined (the inliner leaves it), so it
     * becomes a first-class {@code Fn} (spec §blocks). */
    public static boolean producesFunction(Hir.Expr e) {
        return functionArity(e).isPresent();
    }

    /** How many arguments the function {@code e} is takes, and empty where it is no function value. */
    static OptionalInt functionArity(Hir.Expr e) {
        if (e instanceof Hir.Block block) {
            return OptionalInt.of(block.params().size());
        }
        for (Hir.Expr answer : answeredBy(e)) {
            OptionalInt arity = functionArity(answer);
            if (arity.isPresent()) {
                return arity;
            }
        }
        return OptionalInt.empty();
    }

    /**
     * A constructor pattern outside a {@code match} — {@code let Tags(xs) = t}, a parameter written
     * as {@code (Tags(xs))}. Two things have to hold, and neither has anything standing behind it
     * here: a {@code match} arm's name is one of the scrutinee's cases, which the exhaustiveness
     * pass has already established, while a binding names a type on its own authority. So the name
     * MUST be a newtype — a product has fields to read by name and a sum has arms, neither of which
     * a binding opens — and the value MUST be of that very type, or the pattern claims a shape the
     * value does not have and {@code .value} would be read off the wrong nominal type.
     */
    private static void checkOpens(Hir.LetIn li, Type valueType, Symbols symbols) {
        String opened = li.opens().written();
        // A name nothing declares was reported where it is written, and what is left here is not a
        // question about it: what the binding opens has no type, so the body under it would be
        // checked against a shape nothing states. Abandoned as a name standing anywhere else in a
        // body is, rather than passed on as an absent type for the reading below to take for one.
        if (!(li.opens() instanceof Hir.Name.Denoting opens)) {
            throw new Unanswerable(li.opens().pos());
        }
        TypeSymbol layer = opens.type();
        if (TypeOps.newtypeInner(layer, symbols) == null) {
            throw CompileException.of(Diagnostic
                            .at(li.pos())
                            .hint(new TypeMessage.ABindingOpensOnlyWhatEveryValueHas()).say(new TypeMessage.NotANewtypeToOpenInABinding(opened)).build());
        }
        // compared as types, not as the text of a name: a type is reachable through the module that
        // declares it, so `probe.a.Tags` and an imported bare `Tags` are the one type
        if (!(valueType instanceof Type.Ref r) || !r.name().equals(layer)) {
            String shown = layer.name();
            String actual = Type.show(valueType);
            throw CompileException.of(Diagnostic
                            .at(li.pos())
                            .diff(actual, shown).say(new TypeMessage.ThePatternOpensAnotherType(shown, actual)).build());
        }
    }

    /**
     * What a {@code let} brings into force: the value as elaborated, the type its name is bound at,
     * and the scope its body is read in.
     */
    record Bound(Core value, Type type, Scope inner) {}

    /**
     * {@code li}'s binding brought into force over its body: what it was given typed, held to what
     * its pattern opens, and bound. A binding the language refuses is refused here and brings
     * nothing into force.
     *
     * <p>The one place that decides it, for every reader that reads a {@code let}'s body with its
     * binding in force — the elaboration and a function value's own bindings.
     *
     * <p>The binding is visible only inside the body, so a sibling branch cannot see it. What it was
     * given goes with it: a reader below that asks what an expression comes to reads the name
     * through the scope, and the value is read under what was in force where it was written rather
     * than under the binding it makes.
     */
    static Bound bound(Hir.LetIn li, Scope env, CheckContext ctx) {
        Hir.Expr value = li.value();
        Type annotation = annotatedType(li, ctx.symbols());
        Core elaborated;
        Type type;
        // What is written on the binding is asked first, whatever form the value has. Whether its
        // uses could say what it takes is a question only of one nothing is written on.
        if (annotation instanceof Type.FnOf declared) {
            // the written type says what the function takes, so nothing has to be read off
            // the applications — which is what a function passed on rather than applied has
            // none of, and what a function applied only inside a lambda cannot give
            elaborated = elaborateFunctionValue(value, declared, env, ctx);
            checkLetAnnotation(li, declared, elaborated.type(), ctx.kinds(), ctx.sums());
            type = declared;
        } else if (annotation != null) {
            // An ordinary type does not describe a function. A lambda has no type of its own to
            // show beside it; a name of one is read below and shown as what it is.
            if (producesFunction(value) && !(annotation instanceof Type.OptionOf)) {
                throw functionAnnotation(li);
            }
            // the written type is the value's expected type, so an empty collection bound here
            // takes its element/value type from the annotation rather than staying a bottom
            elaborated = elaborate(value, env, ctx, annotation);
            checkLetAnnotation(li, annotation, elaborated.type(), ctx.kinds(), ctx.sums());
            type = annotation;
        } else if (!(value instanceof Hir.Var) && applicationIn(value) == null
                && arityOfOneTakingWhatItIsGiven(value, ctx).isPresent()) {
            // a function bound to a local that could not be inlined (e.g. chosen by an `if`):
            // it is a first-class function value. A name is the function it names, and what an
            // application answers is the function that answers; the declaration of either
            // says what it takes. A lambda's parameter types are unannotated,
            // so infer them from how the body applies it (spec §blocks).
            List<Type> paramTypes = declaredTakes(value, env, ctx);
            if (paramTypes == null) {
                elaborated = takingWhatItsUsesGive(li, env, ctx);
            } else {
                elaborated = elaborateFunctionValueOfUnknownAnswer(value, paramTypes, env, ctx);
                if (elaborated.type() instanceof Type.FnOf is
                        && declaredTakes(value, env.reaching(Map.of()), ctx) == null) {
                    // No declaration writes it: what says it is the body of a value named, which
                    // stands here and is copied where this is expanded.
                    ctx.functions().isOf(li, is);
                }
            }
            type = elaborated.type();
        } else {
            elaborated = elaborate(value, env, ctx, li.declaredType() == null ? null
                    : stated(TypeOps.resolveParamType(li.declaredType())));
            type = carriedType(li, elaborated.type(), ctx.kinds(), ctx.sums());
        }
        if (annotation == null) {
            // One a type is written on is a function of that type, and what it is given is held to
            // that. What it holds was handed over there, at what is written.
            naming(li.binder(), value, ctx);
        }
        if (li.opens() != null) {
            checkOpens(li, type, ctx.symbols());
        }
        return new Bound(elaborated, type, env.binding(li.binder(), type,
                type instanceof Type.FnOf ? writtenOn(li, env::writtenAs) : List.of(), value));
    }

    /**
     * The function types written on the functions {@code e} may be, {@code of} answering those of a
     * binding: a name is what its binding holds, an application of one what that answers, and a
     * choice each of what it chooses between.
     */
    static List<Hir.FnType> writtenAs(Hir.Expr e, Function<BindingId, List<Hir.FnType>> of) {
        return switch (e) {
            case Hir.Var.Denoting v when v.denotes() instanceof ValueName.Local local ->
                    of.apply(local.id());
            case Hir.Expansion ex when ex.declaredReturn() != null ->
                    Stream.ofNullable(ex.declaredReturn().asFn()).toList();
            case Hir.Block block -> block.named() == null ? List.of()
                    : Stream.ofNullable(block.named().writtenAs()).toList();
            case Hir.Apply call -> writtenAs(call.function(), of).stream()
                    .map(each -> each.result().asFn()).filter(Objects::nonNull).toList();
            case Hir.LetIn li -> {
                List<Hir.FnType> here = writtenOn(li, of);
                yield writtenAs(li.body(), id -> id.equals(li.binder().id()) ? here : of.apply(id));
            }
            default -> answeredBy(e).stream().flatMap(each -> writtenAs(each, of).stream()).toList();
        };
    }

    /** What any of the functions {@code writtenAs} are written on does not read taking. */
    static Set<List<Type>> notReadTaking(List<Hir.FnType> writtenAs) {
        return writtenAs.stream().flatMap(each -> each.notReadTaking().stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static List<Hir.FnType> writtenOn(Hir.LetIn li,
                                              Function<BindingId, List<Hir.FnType>> of) {
        if (li.annotation() == null) {
            return writtenAs(li.value(), of);
        }
        Hir.FnType written = li.annotation().asFn();
        return written == null ? List.of() : List.of(written);
    }

    /** The function {@code li} binds, where nothing but its uses says what it takes. */
    private static Core takingWhatItsUsesGive(Hir.LetIn li, Scope env, CheckContext ctx) {
        OneTypeForABinding functions = ctx.functions();
        List<Type> takes = functions.takes(li.binder().id(),
                arityOfOneTakingWhatItIsGiven(li.value(), ctx).orElseThrow());
        // Read on past what the body is refused for, a function refused as a whole answers nothing.
        functions.standsTaking(li, takes, (at, expected) -> functionValue(li.value(), at, expected,
                env, ctx).type() instanceof Type.FnOf read ? read.result() : Type.NEVER);
        boolean said = !takes.contains(Type.NEVER);
        List<Type> ofAType = functions.ofATypeTaking(li.binder().id(), takes);
        if (said && !goingOn(ctx) && ofAType.equals(takes)) {
            return elaborateFunctionValueOfUnknownAnswer(li.value(), takes, env, ctx);
        }
        Type answers = Type.NEVER;
        if (said || functions.readsWhatIsLeftToReaders()) {
            try {
                Type read = functions.answersWhereItStands(li.binder().id());
                // One that nothing says the type of is read for what it is refused for alone.
                answers = said ? read : Type.NEVER;
            } catch (CompileException refused) {
                if (!goingOn(ctx)) {
                    throw refused;
                }
                functions.refusesTheFunction(li.value(), refused);
            }
        }
        return new Core.Unreachable("", Type.fn(ofAType, answers), ctx.lineage(), li.pos());
    }

    /** Whether the body is being read for what its functions are given, past what it is refused for.
     *  What stands in place of what was refused is in no answer. */
    static boolean goingOn(CheckContext ctx) {
        return ctx.functions() != null && ctx.functions().goingOn();
    }

    /** Says the function {@code read} reads is handed over where one of type {@code wanted} is taken
     *  ({@link OneTypeForABinding#handedOver}). */
    static Type givenTo(Hir.Expr read, Type.FnOf wanted, CheckContext ctx) {
        return ctx.functions() == null ? null : ctx.functions().handedOver(read, wanted);
    }

    /** Whether {@code given} says what a function is given at each parameter. The element of an empty
     *  collection is said: whatever a function takes, it takes that. */
    static boolean saysWhatIsGiven(List<Type> given) {
        return given.stream().allMatch(each -> states(each)
                && (each instanceof Type.Nothing || !BottomInfer.answersNoValue(each)));
    }

    /** The value of the function {@code read} names, where its uses say what it takes
     *  ({@link OneTypeForABinding#valueNamed}), and null where it names none. */
    static Hir.Expr valueNamed(Hir.Expr read, CheckContext ctx) {
        return ctx.functions() == null ? null : ctx.functions().valueNamed(read);
    }

    /** The same, where {@code read} may stand under the bindings {@code inside} the expression it is
     *  answered by, which are read with that. */
    private static Hir.Expr valueNamed(Hir.Expr read, Map<BindingId, Hir.Expr> inside,
                                       CheckContext ctx) {
        return (read instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local
                && inside.get(local.id()) instanceof Hir.Expr value)
                        ? value : valueNamed(read, ctx);
    }

    /** {@code inside}, and what {@code e} binds over what it answers. */
    private static Map<BindingId, Hir.Expr> and(Map<BindingId, Hir.Expr> inside, Hir.Expr e) {
        if (!(e instanceof Hir.LetIn li)) {
            return inside;
        }
        Map<BindingId, Hir.Expr> with = new HashMap<>(inside);
        with.put(li.binder().id(), li.value());
        return Collections.unmodifiableMap(with);
    }

    /** Says that {@code binder} names what {@code value} does, where that is a name or comes to an
     *  application. What comes to a name bound in {@code value}, or to one of several, is a function
     *  of its own, whose uses each it may be is given. */
    private static void naming(Hir.Binder binder, Hir.Expr value, CheckContext ctx) {
        if (ctx.functions() == null) {
            return;
        }
        if (value instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local) {
            ctx.functions().names(binder.id(), local.id());
        } else if (applicationIn(value) instanceof Hir.Apply call) {
            ctx.functions().names(binder.id(), call);
        }
    }

    /** The application that {@code e} comes to under whatever bindings and in whatever is copied
     *  there, or null where it comes to none. A copy of what is declared to answer a function is
     *  one of the type declared. */
    private static Hir.Apply applicationIn(Hir.Expr e) {
        Hir.Expr answered = e;
        while (answered instanceof Hir.LetIn
                || (answered instanceof Hir.Expansion ex && declaredFunction(ex) == null)) {
            answered = answeredBy(answered).getFirst();
        }
        return answered instanceof Hir.Apply call ? call : null;
    }

    /** How many arguments the function {@code e} is takes, where it is a lambda, a name of one, what
     *  applying one answers, or a choice of these, under whatever bindings, so that nothing it is
     *  written with says what they are. */
    private static OptionalInt arityOfOneTakingWhatItIsGiven(Hir.Expr e, CheckContext ctx) {
        return FunctionsAnswered.lambdaIn(e,each -> valueNamed(each, ctx))
                instanceof Hir.Block lambda
                        ? OptionalInt.of(lambda.params().size()) : OptionalInt.empty();
    }

    /**
     * What an attempted construction brings into force over the branch it succeeds into: the
     * construction, and the scope that branch is read in.
     */
    record Attempted(Core.Construct construct, Scope then) {}

    /**
     * {@code ic}'s binding brought into force over its success branch: what it attempts held to
     * being a construction of a type with an invariant whose clauses its departures answer, and
     * bound to what it built. An attempt the language refuses is refused here and brings nothing
     * into force.
     */
    static Attempted attempted(Hir.IfConstructed ic, Scope env, CheckContext ctx) {
        Core built = elaborate(ic.construct(), env, ctx, null);
        if (!(built instanceof Core.Construct made)) {
            throw CompileException.of(Diagnostic.at(ic.construct().reportedAt())
                    .say(new AttemptMessage.ThisIsNotAConstruction())
                    .hint(new AttemptMessage.WriteTheConstructionWhoseInvariantDecides())
                    .build());
        }
        // What decides the branch is the invariant, so a type with none has no failing side
        // and the else value could never be reached. Reported rather than compiled into a
        // branch that is not one — the same call a unit data's forbidden invariant makes.
        if (!DataChecker.isInvariantBearing(made.typeName(), ctx.symbols())) {
            throw CompileException.of(Diagnostic.at(ic.construct().reportedAt())
                    .say(new AttemptMessage.TheTypeDeclaresNoInvariant(made.typeName().name()))
                    .hint(new AttemptMessage.ConstructItDirectlyOrGiveItAnInvariant(
                            made.typeName().name()))
                    .build());
        }
        checkArmsAnswerClauses(ic, made.typeName(), ctx.symbols());
        // The binder names the built value, so the success branch reads it at the data's own
        // type — with the invariant established, which is why the discharge check may seed it.
        return new Attempted(made, env.with(ic.binder(), made.type()));
    }

    /** The type a source annotation declares on a binding ({@code let x: T = e}), or null when the
     * binding carries none. Read wherever a binding's type is needed, so the annotation and the
     * inference, the checker and the backend cannot drift apart. */
    static Type annotatedType(Hir.LetIn li, Symbols symbols) {
        return li.annotation() == null ? null : TypeOps.successType(li.annotation());
    }

    /**
     * A local binding's written type must be the type of its value (spec §let). A declared type that
     * the value does not have is an error rather than a comment the checker ignores — the same rule a
     * helper's declared return type follows.
     */
    static void checkLetAnnotation(Hir.LetIn li, Type declared, Type valueType,
                                           DeclarationKinds kinds,
                                           SumCases sums) {
        if (TypeOps.assignable(valueType, declared, kinds, sums)) {
            return;
        }
        throw CompileException.of(Diagnostic
                        .at(li.pos())
                        .diff(Type.show(valueType, declared), Type.show(declared, valueType)).say(new NameMessage.TheBindingDeclaresAnotherType(li.name(), Type.show(declared), Type.show(valueType))).build());
    }

    /**
     * The type to bind an un-annotated binding at. A binding carrying an inlined helper's declared
     * parameter type is of that type where the declaration says what it is, so the body reads what
     * the helper was written against and not what this call handed it: a case handed over is read as
     * its sum (spec §sum-data), at whatever depth it stands, and an empty collection or a
     * {@code None} as one of what the declaration says it is of. A declared type carrying a variable
     * says no such thing, and is left to the argument's own type. So is a function's, which is
     * assigned only where it is the type declared.
     */
    static Type carriedType(Hir.LetIn li, Type valueType, DeclarationKinds kinds,
                            SumCases sums) {
        return carriedType(li.declaredType(), valueType, kinds, sums);
    }

    static Type carriedType(Hir.RetType declared, Type valueType, DeclarationKinds kinds,
                            SumCases sums) {
        return declared == null ? valueType
                : carriedType(TypeOps.resolveParamType(declared), valueType, kinds, sums);
    }

    /** The same, for a caller holding the declared type as this application settled it rather than
     *  as it was written — which is what a reader of an expansion has once it has decided the
     *  application's variables. */
    static Type carriedType(Type declared, Type valueType, DeclarationKinds kinds,
                            SumCases sums) {
        boolean says = states(declared) && !(declared instanceof Type.FnOf);
        return says && TypeOps.assignable(valueType, declared, kinds, sums)
                ? declared : valueType;
    }

    /**
     * One application of a helper, typed as one thing.
     *
     * <p>The callee's signature arrives instantiated into this application's own variables
     * ({@link Type.MetaVar}), over its parameters and its result together. Reading the arguments
     * against the parameters decides them, and the result is read with what they decided already
     * written in — which is how a declaration that says only that its result holds what its argument
     * held ({@code (xs: List<'a>) : List<'a>}) reaches a body that says nothing about what it
     * answers.
     *
     * <p>The order is not an accident. Once the arguments have been read, a variable still open
     * cannot appear in any parameter that became a binding — if it did, that binding's value would
     * have decided it. What remains open is in the result or in a function parameter, and neither is
     * in scope as a value. One a function accumulates may still come to more, and then the body is
     * read again.
     *
     * <p>What it produces is the bindings it always produced. Grouping them is a statement about
     * typing, not about what runs.
     */
    private static Core expansion(Hir.Expansion ex, Scope env, CheckContext ctx, Type expected) {
        return expansion(ex, env, ctx, expected, Map.of(), null);
    }

    /**
     * The same, each variable of {@code grown} beginning with all that a reading of the body before
     * this one said of it.
     *
     * <p>A function given to the call is applied inside the body, and what one answers there may have
     * a variable be more than another, or the same one, was applied at. The body is then read at
     * that, which is what holds each function to all that it is declared to take. What the reading at
     * less left behind is of a type the variable is not, and is put back. Each reading begins at more than the one before it,
     * and {@code fillings}, null before the first, is whether that comes to an end.
     */
    private static Core expansion(Hir.Expansion ex, Scope env, CheckContext ctx, Type expected,
                                  Map<Type.MetaVar, WhatIsSaidOfAVariable> grown,
                                  Fillings fillings) {
        Runnable unread = Substitution.markTheBody(env.decisions(), ctx.functions());
        Applied applied = arguments(ex, env, ctx, expected, grown);
        givenToWhatIsExpanded(ex, applied, ctx);
        Substitution decided = applied.decided();
        Scope inner = applied.inner();
        Type declaredResult = declaredResult(ex);
        // The declaration is what an empty collection inside the body has to go on: at a call site
        // that expects nothing concrete, nothing else says what it holds. Pushed in only once this
        // application has settled it — before that it names variables, and a variable states no type
        // but what the call site expects of it.
        Type want = declaredResult == null ? expected : decided.told(declaredResult, expected);
        // Everything the copy holds stands in this expansion, which is what a fork inside it needs
        // in order to say which copy it is — the call site is here and nowhere below.
        Core body = elaborate(ex.body(), inner.deciding(decided),
                ctx.inside(ex.application(), ex.asWritten(), ex.at()), want);
        Type type = body.type();
        for (HeldFunction f : applied.functions()) {
            // One the caller was given itself answers a variable of the caller's, which the body may
            // have grown, and what this one accumulates in it is grown with that.
            if (f.declared() instanceof Type.FnOf declared && FunctionsGiven.accumulates(declared)
                    && f.type() instanceof Type.FnOf is) {
                decided.grow(declared.result(), List.of(is.result()), enclosing(ctx));
            }
        }
        Map<Type.MetaVar, WhatIsSaidOfAVariable> more = readAtLess(ex, decided, grown);
        if (!more.isEmpty()) {
            List<Taking> taking = taking(ex);
            List<Type> now = taking.stream()
                    .map(each -> decided.settle(each.variable())).toList();
            if (fillings != null && fillings.haveNoEnd(now)) {
                int goesOn = IntStream.range(0, now.size()).filter(i ->
                        Fillings.fills(fillings.now().get(i), now.get(i))).findFirst().orElseThrow();
                refuse(new Fit.Disagrees(fillings.now().get(goesOn), now.get(goesOn)),
                        taking.get(goesOn).function(), taking.get(goesOn).what());
            }
            unread.run();
            return expansion(ex, env, ctx, expected, more,
                    fillings == null ? Fillings.since(now) : fillings.and(now));
        }
        if (declaredResult != null) {
            if (ex.handover() != null) {
                // A block the caller wrote and handed to a call, expanded where the callee applies
                // it. What it answers decides and is held to what that call's parameter declared,
                // and a block answering something else is the caller's error, said in the words of
                // the call they wrote.
                answered(ex.handover(), decided, declaredResult, accumulates(ex), ex.body(),
                        body.type(), ctx);
            } else {
                // What the body answers decides a variable the arguments left open — a result the
                // signature relates to a function parameter rather than to a value one.
                decide(decided, declaredResult, ex.body(), body.type(), ctx.kinds(), ctx.sums(),
                        "the result of `" + shown(ex) + "`");
            }
            if (ex.handover() == null && ex.callee() instanceof ValueName.Local) {
                // A function the caller supplied, expanded where the callee applies it. What it was
                // declared to answer is what the caller was held to when it handed the function
                // over, so a body answering something else is the caller's error and is reported
                // here — a helper's own declared return is its promise, and is reported against it.
                hold(decided, declaredResult, ex.body(), body.type(), ctx.kinds(), ctx.sums(),
                        "what `" + shown(ex) + "` was given to answer");
            }
            type = decided.settle(declaredResult);
            if (!TypeOps.assignable(body.type(), type, ctx.kinds(), ctx.sums())) {
                type = body.type();   // the declaration is wrong, and is reported against the helper
            }
        }
        for (HeldFunction f : applied.functions()) {
            hold(decided, f.declared(), f.function(), f.type(), ctx.kinds(), ctx.sums(), f.what());
            if (f.readOpen() && !env.readAgain()) {
                elaborate(f.function(), env, ctx, stated(decided.zonk(f.declared())));
            }
        }
        if (Type.mentions(type, x -> x instanceof Type.MetaVar)) {
            // The expansion is where its variables live and die. One leaving here would be a type
            // nothing below can read: neither what may be assigned to what, nor what to emit for it,
            // is a question about a variable one call left open.
            throw new IllegalStateException(
                    "an expansion answered with a type it had not decided: " + Type.show(type));
        }
        return applied.wrap(Core.standingAs(body, type), type, ex.pos());
    }

    /** Says what {@code ex} gives the function it is a copy of, where a binding holds that. The
     *  binding stands beside its copies wherever its name is read as a value, and is of the type
     *  its applications say, written out or not. The application the copy belongs to names that
     *  binding whatever name it was applied under, and is moved with it when both are copied. */
    private static void givenToWhatIsExpanded(Hir.Expansion ex, Applied applied,
                                              CheckContext ctx) {
        if (ctx.functions() != null
                && ex.application() instanceof BindingOwner.Expansion copy
                && copy.expanded() instanceof ValueName.Local held) {
            List<Type> given = applied.arguments().stream().map(AppliedArgument::bindType).toList();
            if (saysWhatIsGiven(given)) {
                ctx.functions().expandedAt(held.id(), given, ex.pos());
            }
        }
    }

    /** All that is said of each variable that a function given to {@code ex} takes, where the body
     *  applied that function at less than the variable came to and has not been read beginning at
     *  that, as {@code grown} says; and with them what {@code grown} says of the others. Nothing
     *  where there is no such variable. */
    private static Map<Type.MetaVar, WhatIsSaidOfAVariable> readAtLess(
            Hir.Expansion ex, Substitution decided,
            Map<Type.MetaVar, WhatIsSaidOfAVariable> grown) {
        if (!decided.handedOnAny()) {
            return Map.of();
        }
        Map<Type.MetaVar, WhatIsSaidOfAVariable> more = new LinkedHashMap<>();
        for (Taking each : taking(ex)) {
            Type.MetaVar variable = each.variable();
            if (decided.handedAtLess(variable)) {
                WhatIsSaidOfAVariable now = decided.allSaidOf(variable);
                if (!(grown.get(variable) instanceof WhatIsSaidOfAVariable before)
                        || !before.type().equals(now.type())) {
                    more.put(variable, now);
                }
            }
        }
        if (!more.isEmpty()) {
            grown.forEach(more::putIfAbsent);
        }
        return Collections.unmodifiableMap(more);
    }

    /** A function given to an application, that takes a {@code variable} of it, and what it is called
     *  in a report. */
    private record Taking(Type.MetaVar variable, Hir.Expr function, String what) {}

    /** The functions given to {@code ex}, by each variable of it they take. */
    private static List<Taking> taking(Hir.Expansion ex) {
        List<Taking> all = new ArrayList<>();
        ex.bound().forEach(b -> taken(ex, b.declaredType()).forEach(variable ->
                all.add(new Taking(variable, b.value(), what(ex, b)))));
        ex.given().forEach(g -> taken(ex, g.declaredType()).forEach(variable ->
                all.add(new Taking(variable, g.value(), argument(ex, "a function")))));
        return Collections.unmodifiableList(all);
    }

    /** The variables of {@code ex} a function {@code declared} there takes, in the order they are
     *  written. */
    private static Set<Type.MetaVar> taken(Hir.Expansion ex, Hir.RetType declared) {
        Set<Type.MetaVar> variables = new LinkedHashSet<>();
        if (declared != null && TypeOps.resolveParamType(declared) instanceof Type.FnOf function) {
            function.params().forEach(p -> Type.mentions(p, t -> {
                if (t instanceof Type.MetaVar m && m.application().equals(ex.application())) {
                    variables.add(m);
                }
                return false;   // a collector, not a test: every position is visited
            }));
        }
        return Collections.unmodifiableSet(variables);
    }

    /** What reading this application's arguments decided, and the scope its body is read in. */
    private record Applied(Substitution decided, List<AppliedArgument> arguments, Scope inner,
                           List<HeldFunction> functions) {

        /** {@code body} under the bindings the arguments became, wrapped innermost-first so the
         * value parameters bind in declared order. */
        Core wrap(Core body, Type type, SourcePos pos) {
            Core out = body;
            for (AppliedArgument a : arguments.reversed()) {
                out = new Core.LetIn(a.binder(), a.bindType(), a.value(), out, type, pos);
            }
            return out;
        }
    }

    /** One argument as {@link #arguments} read it: the value, and the type its binding is in force
     * at in the callee's body — the one {@code inner} holds it at, which a declared sum parameter
     * makes wider than the value. */
    private record AppliedArgument(Core.Binder binder, Type bindType, Core value) {}

    /**
     * A function an application was given, of {@code type} where {@code declared} is written. A
     * variable no value decided may come to more as the body is read, and then a function that took
     * what it stood at may not take what it stands at, so each is held again once the body is read.
     *
     * <p>{@code readOpen} is whether it was read here while what it takes was open. Its type may then
     * be that variable's and say nothing of its own, so it is read again at what the variable came
     * to — once, by the outermost application it is read again for ({@link Scope#readAgain}).
     */
    private record HeldFunction(Type declared, Hir.Expr function, Type type, String what,
                                boolean readOpen) {}

    /**
     * The arguments of one application, read against the signature it instantiated.
     *
     * <p>The one place an application's arguments are typed. What the callee answers — a value, or a
     * function the caller binds and applies — decides what is done with the body afterwards and
     * nothing about the arguments, so the two readers of an expansion come through here rather than
     * each doing this again. That a helper answers a function is not a reason for its own parameters
     * to go unchecked.
     *
     * <p>{@code expected} is what the position the application stands in takes, or null, and
     * {@code grown} all that a reading before this one had said of a variable.
     */
    private static Applied arguments(Hir.Expansion ex, Scope env, CheckContext ctx, Type expected,
                                     Map<Type.MetaVar, WhatIsSaidOfAVariable> grown) {
        Substitution decided = new Substitution(ex.application(), env.decisions());
        if (expected != null && declaredResult(ex) instanceof Type result && takesAFunction(ex)) {
            decided.standsWhereTaken(result, expected, ctx.kinds(), ctx.sums());
        }
        AppliedArgument[] read = new AppliedArgument[ex.bound().size()];
        // A function a name reaches takes what its declaration says.
        List<Type> declares = ex.applies() == null ? null
                : closed(takenBy(ex.applies(), ex.pos(), env, ctx));
        List<Integer> order = lambdasLast(ex.bound());
        // Every value handed to a parameter that states a type is read before any argument is held
        // to one. A variable is what all of them say of it together, so what each is bound at, and
        // what a function is told it takes, is known only then.
        Core[] values = new Core[ex.bound().size()];
        Type[] parameters = new Type[values.length];
        Type[] arrives = new Type[values.length];
        for (int i : order) {
            Hir.Bound b = ex.bound().get(i);
            if (b.declaredType() != null && b.handover() == null) {
                parameters[i] = TypeOps.resolveParamType(b.declaredType());
                values[i] = elaborate(b.value(), env, ctx, stated(parameters[i]));
                arrives[i] = values[i].type();
            }
        }
        if (accumulates(ex)) {
            // The callee's body hands it what it answered, and where that body is a fold of its own
            // it is there that the accumulator is found to be more than its seed.
            Type variable = declaredResult(ex);
            List<Type> handed = IntStream.range(0, values.length)
                    .filter(i -> variable.equals(parameters[i])).mapToObj(i -> arrives[i]).toList();
            if (!handed.isEmpty()) {
                decided.grow(variable, handed, enclosing(ctx));
            }
        }
        List<Fit> fits = decided.decideTogether(Arrays.asList(parameters),
                Arrays.asList(arrives), ctx.kinds(), ctx.sums());
        grown.forEach(decided::beginWith);
        if (ex.handover() != null) {
            ex.bound().stream().map(Hir.Bound::declaredType).filter(Objects::nonNull)
                    .flatMap(type -> FunctionsGiven.variablesIn(TypeOps.resolveParamType(type),
                            _ -> true).stream())
                    .forEach(variable -> decided.handedBy(ex.application(), variable));
        }
        decided.stand();
        List<GivenFunction> functions = new ArrayList<>();
        for (int i : order) {
            Hir.Bound b = ex.bound().get(i);
            Type declared = b.declaredType() == null ? null
                    : TypeOps.resolveParamType(b.declaredType());
            if (b.handover() != null && declared instanceof Type.FnOf takes) {
                functions.add(new GivenFunction(takes, what(ex, b), b, i, decided, env, ctx));
                continue;
            }
            Core value = values[i];
            if (value == null) {
                value = elaborate(b.value(), env, ctx,
                        declares != null && b.argument() < declares.size()
                                ? stated(declares.get(b.argument())) : null);
            }
            Type bindType = value.type();
            if (declared != null) {
                refuse(fits.get(i), b.value(), what(ex, b));
                hold(decided, declared, b.value(), value.type(), ctx.kinds(), ctx.sums(),
                        what(ex, b));
                bindType = boundAt(decided, declared, value, ctx);
            }
            values[i] = value;
            read[i] = new AppliedArgument(CoreBinders.of(b.binder()), bindType,
                    Core.standingAs(value, bindType));
        }
        List<HeldFunction> held = new ArrayList<>();
        for (GivenFunction f : decidedByFunctions(ex, functions, decided, env, ctx)) {
            f.settle();
            f.hold(held);
            if (f.bound != null) {
                Type required = decided.zonk(f.declared);
                Type bindType = states(required)
                        ? carriedType(required, f.read.type(), ctx.kinds(), ctx.sums())
                        : f.read.type();
                read[f.at] = new AppliedArgument(CoreBinders.of(f.bound.binder()), bindType,
                        Core.standingAs(f.read, bindType));
            }
        }
        for (int i = 0; i < read.length; i++) {
            // A function may have had a variable be more than the values did, and the body is read
            // with what is handed to it at what the variable is.
            if (parameters[i] != null) {
                Type bindType = boundAt(decided, parameters[i], values[i], ctx);
                if (!bindType.equals(read[i].bindType())) {
                    read[i] = new AppliedArgument(read[i].binder(), bindType,
                            Core.standingAs(values[i], bindType));
                }
            }
        }
        List<AppliedArgument> arguments = List.of(read);
        Scope inner = env;
        for (int i = 0; i < read.length; i++) {
            // What the argument was, under what it was written against. It is elaborated in the
            // caller's scope above, so that is where a reader below reads it: read under the
            // bindings this expansion makes instead, a name in it would be answered by whatever
            // the callee's body binds under that spelling.
            Hir.Bound b = ex.bound().get(i);
            inner = inner.binding(b.binder(), read[i].bindType(), b.value(), env.values());
        }
        return new Applied(decided, arguments, inner, held);
    }

    /** Whether what {@code ex} applies declares a parameter taking a function. */
    private static boolean takesAFunction(Hir.Expansion ex) {
        return Stream.concat(ex.bound().stream().map(Hir.Bound::declaredType),
                        ex.given().stream().map(Hir.Given::declaredType))
                .anyMatch(type -> type != null
                        && TypeOps.resolveParamType(type) instanceof Type.FnOf);
    }

    /** What {@code value} is bound at where {@code declared} is written, as far as this application
     *  has decided what it takes there. */
    private static Type boundAt(Substitution decided, Type declared, Core value,
                                CheckContext ctx) {
        Type required = decided.zonk(declared);
        return states(required)
                ? carriedType(required, value.type(), ctx.kinds(), ctx.sums()) : value.type();
    }

    /** What the argument {@code b} binds is called in a report. */
    private static String what(Hir.Expansion ex, Hir.Bound b) {
        return HelperInliner.isComposed(b.binder().name())
                ? "argument " + (b.argument() + 1) + " of " + shown(ex)
                : argument(ex, b.binder().name());
    }

    /** In the order they are written, save that one answering a lambda comes after the rest: it is
     *  told what it takes by its declaration, and a variable in that may be one an argument beside
     *  it decides. */
    private static List<Integer> lambdasLast(List<Hir.Bound> bound) {
        return IntStream.range(0, bound.size()).boxed()
                .sorted(Comparator.comparing(i -> producesFunction(bound.get(i).value()))).toList();
    }

    /**
     * The functions this call was given, held to what the callee declared of them.
     *
     * <p>A name held here as a value is refused at every one of them, applied or not: it is the
     * caller's mistake in the caller's scope, and the one place that scope and the call are both
     * in hand is here. Read inside the callee's body it would be a value applied in code the
     * author did not write.
     *
     * <p>Otherwise only the ones no application in the callee reads ({@link Hir.Given#applied}) are
     * held here. Where one does, that application is an expansion like any other and carries what the
     * callee declared of the parameter, so the function is held there — in the one place the types
     * this application decided are in force. Where none does, there is no such place, and this is the
     * only reader that holds the signature and the argument at once.
     *
     * <p>What they decide they decide together ({@link FunctionsGiven}), the {@code bound} ones and
     * the given alike, before any is held. Answers the ones the caller is to settle and hold.
     *
     * <p>The whole function type is read, parameters and result together. A signature says something
     * at each position — {@code (f: ('a) -> Bool, x: 'a)} relates the argument to what {@code f}
     * takes, {@code (f: (Int) -> 'a, x: 'a)} to what it answers — and reading one position would
     * carry one of them and drop the other.
     */
    private static List<GivenFunction> decidedByFunctions(Hir.Expansion ex,
                                                          List<GivenFunction> bound,
                                                          Substitution decided, Scope env,
                                                          CheckContext ctx) {
        List<GivenFunction> all = new ArrayList<>(bound);
        List<GivenFunction> applied = new ArrayList<>();
        for (Hir.Given g : ex.given()) {
            if (g.declaredType() == null
                    || !(TypeOps.resolveParamType(g.declaredType())
                            instanceof Type.FnOf declared)) {
                continue;
            }
            // A name is read as the value it names, whatever the callee does with it: a declaration
            // taking arguments is written out as a block before a call is given it, so what a name
            // still standing here names is a function only where the scope holds it as one. Asked
            // before what it is declared as, which for a value is the value's own declared type and
            // would be refused as a mismatch of types rather than as what it is.
            Type read = null;
            if (g.value() instanceof Hir.Var.Denoting v && inSight(v, env, ctx)
                    && valueNamed(v, ctx) == null) {
                read = elaborate(v, env, ctx, decided.zonk(declared)).type();
                if (!(read instanceof Type.FnOf)) {
                    throw aValueWhereAFunctionIsTaken(g.handover(), v);
                }
            }
            Type is = g.arrivesAs() != null ? TypeOps.resolveParamType(g.arrivesAs())
                    : (read != null && GivenFunction.hasItsType(read)) ? read : null;
            Type arrives = is == null ? null : instantiated(is, ex);
            if (arrives != null) {
                // Both sides are one statement each, so both are read as one. Each was instantiated
                // once — the receiving declaration when this call was expanded, the arriving one
                // here — and reading them against each other decides those variables together: a
                // variable written at two positions is one variable, and the two readings of it must
                // agree. `('a) -> 'a` given `(Int) -> String` is refused for that reason and no
                // other, because at each position on its own there is nothing wrong.
                // What this reading settles is this application's, like every other. A signature
                // relates a function parameter to the rest of what it wrote — `(f: ('a) -> Bool):
                // List<'a>` answers a list of what the function takes — so what the function says
                // about a variable is what that variable is at every other position of the call.
                List<Hir.FnType> writtenAs = g.arrivesAs() == null
                        ? writtenAs(g.value(), env::writtenAs)
                        : Stream.ofNullable(g.arrivesAs().asFn()).toList();
                all.add(new GivenFunction(declared, g.value(), argument(ex, "a function"), arrives,
                        writtenAs, g.applied(), decided, env, ctx));
            } else if (inSight(g.value(), env, ctx)) {
                (g.applied() ? applied : all).add(new GivenFunction(declared, g.value(),
                        argument(ex, "a function"), null, writtenAs(g.value(), env::writtenAs),
                        g.applied(), decided, env, ctx));
            }
        }
        // A lambda the callee applies is read at that application, and one application after
        // another. It is read ahead of that where what the callee applies it to does not say what it
        // takes: where another function says something of a variable it does, where it may have a
        // case be more than that, where the position the call stands in names what it takes, and
        // where nothing but its own declaration says that. One that is no lambda is expanded at no
        // application, so none says here what it answers, and it is read as one bound here is.
        List<GivenFunction> read = all;
        FunctionsGiven.Decisions decisions = decided.with(enclosing(ctx), ctx.functions());
        if (!applied.isEmpty()) {
            List<GivenFunction> every = new ArrayList<>(all);
            every.addAll(applied);
            List<Type.FnOf> declared = every.stream().map(GivenFunction::declared).toList();
            // One a value settled is still open to a function that answers what it is given.
            Set<Integer> contesting = FunctionsGiven.contesting(declared, variable ->
                    FunctionsGiven.grown(declared, variable)
                            || !Substitution.settled(decided.zonk(variable)));
            read = new ArrayList<>(all);
            for (int i = all.size(); i < every.size(); i++) {
                GivenFunction each = every.get(i);
                if (!(each.function instanceof Hir.Block) || contesting.contains(i)
                        || growsACase(each.declared, decided, ctx)
                        || takesWhatIsNamed(each.declared, decisions)
                        || (!settledParameters(each.declared, decided)
                                && declaredTakes(each.function, env, ctx) != null)) {
                    read.add(each);
                }
            }
        }
        List<Fit> fits = FunctionsGiven.decideBy(read, decisions);
        for (int i = 0; i < all.size(); i++) {
            refuse(fits.get(i), all.get(i).function, all.get(i).what);
        }
        for (int i = all.size(); i < read.size(); i++) {
            // Where the callee applies it, it is held to what it is given there, which may be less
            // than the variable grew to. What it answers amiss is said there, in the callee's words.
            if (fits.get(i) instanceof Fit.Fits
                    && FunctionsGiven.accumulates(read.get(i).declared)) {
                read.get(i).settle();
            }
        }
        return all;
    }

    /** Whether a function declared as this may have a case in what {@code decided} says of the
     *  variable it accumulates be the sum of that case. */
    private static boolean growsACase(Type.FnOf declared, Substitution decided,
                                      CheckContext ctx) {
        return FunctionsGiven.accumulates(declared) && Type.mentions(
                decided.zonk(declared.result()), at -> !enclosing(ctx).of(at).isEmpty());
    }

    private static boolean settledParameters(Type.FnOf declared, Substitution decided) {
        return declared.params().stream().map(decided::zonk).allMatch(Substitution::settled);
    }

    /**
     * Whether the position the application stands in names a variable that a function declared as
     * {@code each} takes as anything but what the values came to. One it does not move is named by it
     * all the same, there being nothing of the functions to ask.
     */
    private static boolean takesWhatIsNamed(Type.FnOf each, FunctionsGiven.Decisions decisions) {
        boolean moves = false;
        for (Type taken : each.params()) {
            for (Type variable : FunctionsGiven.variablesIn(taken, _ -> true)) {
                Runnable unnamed = decisions.mark();
                if (decisions.name(variable)) {
                    moves = true;
                    unnamed.run();
                }
            }
        }
        return moves;
    }

    /**
     * A function an expansion is given, as far as it has been read. One bound to a name is bound at
     * what is read here, and any other is read for what it says and held to what the callee declares.
     */
    private static final class GivenFunction implements FunctionsGiven.Given {

        private final Type.FnOf declared;
        private final Hir.Expr function;
        private final String what;
        private final Type own;
        /** The function types written on the functions it may be. */
        private final List<Hir.FnType> writtenAs;
        /** Whether the callee may apply it, and so give it what it takes. */
        private final boolean applied;
        private final Hir.Bound bound;
        private final int at;
        private final Substitution decided;
        private final Scope env;
        private final CheckContext ctx;
        private boolean readOpen;
        /** What it was read as, where it is bound to a name. */
        private Core read;
        /** The type it was read at, or null where it was not or did not read. */
        private Type is;
        /** What it was last read taking, whether or not it read at that. */
        private List<Type> readTaking;
        /** What was wrong where it did not. */
        private RuntimeException failed;

        private GivenFunction(Type.FnOf declared, Hir.Expr function, String what, Type own,
                              List<Hir.FnType> writtenAs, boolean applied, Substitution decided,
                              Scope env, CheckContext ctx) {
            this.declared = declared;
            this.function = function;
            this.what = what;
            this.own = own;
            this.writtenAs = writtenAs;
            this.applied = applied;
            this.bound = null;
            this.at = -1;
            this.decided = decided;
            this.env = env;
            this.ctx = ctx;
        }

        /** One bound to a name, the {@code at}th of them. What is no function written in place is
         *  read at once, and that is its type where it {@linkplain #hasItsType has one}. */
        private GivenFunction(Type.FnOf declared, String what, Hir.Bound bound, int at,
                              Substitution decided, Scope env, CheckContext ctx) {
            this.declared = declared;
            this.function = bound.value();
            this.writtenAs = Elaborator.writtenAs(function, env::writtenAs);
            this.what = what;
            this.applied = true;
            this.bound = bound;
            this.at = at;
            this.decided = decided;
            this.env = env;
            this.ctx = ctx;
            if (arityOfOneTakingWhatItIsGiven(function, ctx).isPresent()) {
                this.own = null;
            } else {
                readBound(decided.zonk(declared));
                this.own = hasItsType(is) ? is : null;
            }
        }

        /** Whether what was read as {@code type} is that whatever it is given to. A name of a
         *  lambda takes what its uses give it, and where they leave part of that open, a use saying
         *  more has it take more. */
        private static boolean hasItsType(Type type) {
            return !(type instanceof Type.FnOf fn) || fn.params().stream().noneMatch(taken ->
                    Type.mentions(taken, at -> at instanceof Type.Nothing));
        }

        @Override
        public Type.FnOf declared() {
            return declared;
        }

        @Override
        public Type own() {
            return own;
        }

        @Override
        public Set<List<Type>> notReadTaking() {
            return Elaborator.notReadTaking(writtenAs);
        }

        @Override
        public Type readAt(Type.FnOf takes) {
            try {
                if (bound != null) {
                    readBound(takes);
                } else {
                    readGiven(takes);
                }
                return is;
            } catch (CompileException | Unanswerable e) {
                // Where it is read once more, at what the application came to or where the callee
                // applies it, is where what is wrong with it is said.
                is = null;
                failed = e;
                return null;
            }
        }

        @Override
        public Type triedAt(Type.FnOf takes) {
            boolean readOpenBefore = readOpen;
            Core readBefore = read;
            Type isBefore = is;
            List<Type> readTakingBefore = readTaking;
            RuntimeException failedBefore = failed;
            Type tried = readAt(takes);
            readOpen = readOpenBefore;
            read = readBefore;
            is = isBefore;
            readTaking = readTakingBefore;
            failed = failedBefore;
            return tried;
        }

        /** One the callee gives nothing is asked for itself: its body is all that says what it
         *  takes. */
        @Override
        public List<List<Type>> saysItTakes(boolean contested) {
            return Elaborator.saysItTakes(function, contested || !applied,
                    declared.params().size(),
                    ((Type.FnOf) decided.zonk(declared)).result(), env, ctx);
        }

        private void readGiven(Type.FnOf takes) {
            readTaking = takes.params();
            Substitution.ToldWhatIsOpen open = new Substitution.ToldWhatIsOpen(takes);
            is = open.back(elaborateFunctionValue(function, open.told(), env, ctx).type());
        }

        private void readBound(Type takes) {
            Type position = stated(takes);
            readTaking = takes instanceof Type.FnOf fn ? fn.params() : null;
            readOpen = position instanceof Type.FnOf fn
                    && !fn.params().stream().allMatch(Elaborator::states);
            read = elaborate(function, readOpen ? env.toBeReadAgain() : env, ctx, position);
            is = read.type();
            if (!(read.type() instanceof Type.FnOf || read.type() instanceof Type.Never
                    || read.type() instanceof Type.Erroneous)) {
                throw aValueWhereAFunctionIsTaken(bound.handover(), function);
            }
        }

        /** Reads it at what the application came to, where that is not what it was read taking. One
         *  bound to a name is read again after the body where some of that is open, and any other is
         *  read taking nothing there, as what nothing settled leaves the application. */
        private void settle() {
            if (own != null) {
                return;
            }
            Type.FnOf takes = (Type.FnOf) (bound != null ? decided.zonk(declared)
                    : decided.settle(declared));
            if (takes.params().equals(readTaking)) {
                if (failed != null && is == null) {
                    throw failed;
                }
                return;
            }
            if (bound != null) {
                readBound(takes);
            } else {
                readGiven(takes);
            }
        }

        /** Holds it to what the callee declares, and leaves it to be held again after the body. */
        private void hold(List<HeldFunction> held) {
            Type type = own != null ? own : is;
            if (type != null) {
                Elaborator.hold(decided, declared, function, type, ctx.kinds(), ctx.sums(), what);
                held.add(new HeldFunction(declared, function, type, what, readOpen));
            }
        }
    }

    /**
     * {@code declared} with the variables it left open standing at this boundary's own.
     *
     * <p>One per variable, not one per position: {@code ('a) -> 'a} is a function answering what it
     * was given, and instantiating each occurrence separately would say only that it takes something
     * and answers something.
     *
     * <p>And one per scope, which within one expansion is one. The declarations that arrive under a
     * variable are the enclosing definition's — a helper handing its own function parameters on
     * writes them in one signature, where one spelling is one variable — so two of them sharing a
     * spelling share a variable, and instantiating each boundary separately would lose that. What
     * arrives from anywhere else arrives already instantiated, carrying the variables of the call
     * that supplied it, and has no spelling left to share.
     *
     * <p>It is instantiated here because the declaration is another's — the receiving side was
     * instantiated when this call was expanded — and the two are read against each other once both
     * stand at variables this application decides.
     */
    static Type instantiated(Type declared, Hir.Expansion ex) {
        Map<String, Type> theirs = new HashMap<>();
        Type.mentions(declared, t -> {
            if (t instanceof Type.Var v) {
                theirs.computeIfAbsent(v.name(),
                        name -> new Type.MetaVar(ex.application(), "given " + name));
            }
            return false;   // a collector, not a test: every position is visited
        });
        return theirs.isEmpty() ? declared : TypeOps.substitute(declared, theirs);
    }

    /** {@code expected}, or null where something in it is still to be decided. A function written
     *  there is told what it takes by what the position does say; anything else is told nothing. */
    private static Type decided(Type expected) {
        return expected == null || Type.mentions(expected, t -> t instanceof Type.MetaVar
                || (t instanceof Type.Var v && v.inferred())) ? null : expected;
    }

    /** What a value written where {@code taken} is taken is told of its type: that type, or null
     *  where something in it is still to be known. A function is told as much of what it takes as
     *  a declaration says, though what it answers is open. */
    static Type stated(Type taken) {
        return taken == null || Type.mentions(taken, t -> t instanceof Type.Never
                || (t instanceof Type.Open && !(taken instanceof Type.FnOf))) ? null : taken;
    }

    /**
     * What {@code value} is told where a function is given it whose uses say it takes
     * {@code taken} there. This use may say more, so it is held to nothing: only a function that
     * does not itself say what it takes is told that, and never what it answers.
     */
    static Type saidByUses(Hir.Expr value, Type taken, Scope env, CheckContext ctx) {
        return taken instanceof Type.FnOf fn
                && arityOfOneTakingWhatItIsGiven(value, ctx).isPresent()
                && declaredTakes(value, env, ctx) == null
                ? stated(Type.fn(fn.params(), SAID_BY_USES)) : null;
    }

    /** What a function that {@link #saidByUses} tells what it takes answers. */
    private static final Type SAID_BY_USES = new Type.Var("said", true);

    /** Whether {@code wanted} is what {@link #saidByUses} tells. A function whose own uses say what
     *  it takes is given that, and is of its own type there all the same: said to be of what it was
     *  told, it would have the one it is handed to take that for good. */
    private static boolean isSaidByUses(Type.FnOf wanted) {
        return wanted.result().equals(SAID_BY_USES);
    }

    /**
     * Whether a declared type says what a value at that position is. A variable does not, whichever
     * kind it is: one this application has not decided stands for what it settles on, and one the
     * declaration wrote stands for whatever each use makes it. Holding a value to either would be
     * comparing it against something that is not a type.
     */
    private static boolean states(Type t) {
        return !Type.mentions(t, x -> x instanceof Type.Open);
    }

    /**
     * Whether a declared type says what a value at that position is <em>and</em> is done saying it.
     * A type carrying the empty-collection bottom is an answer so far: it says what the value is
     * made of and not what it holds, and a later reading widens it (ADR-0028).
     */
    static boolean settled(Type t) {
        return states(t) && !Type.mentions(t, x -> x instanceof Type.Nothing);
    }

    /**
     * Whether a function argument is something this scope can type at all.
     *
     * <p>A name given to a function parameter is not always a value: where a helper hands its own
     * function parameter on to another, the name stands for a block the inliner is holding and
     * answers by substituting it into the body. Nothing binds it, so there is nothing here to read
     * it as, and what it is declared as is carried on the boundary instead. A value of a module is
     * read as what its own check settled it as. One it settled as nothing was refused there, and
     * what it is is that report's to say: one holding a function whose type nobody wrote is
     * settled as nothing too, and is written out as a block before it can be handed over
     * ({@link HelperInliner}).
     */
    private static boolean inSight(Hir.Expr function, Scope env, CheckContext ctx) {
        if (!(function instanceof Hir.Var.Denoting v)) {
            return reads(function, env);
        }
        return switch (v.denotes()) {
            case ValueName.Local local -> env.holds(local.id());
            case ValueName.Helper value -> ctx.preserved().valueKept(value) != null;
            default -> true;
        };
    }

    /**
     * Whether every name inside {@code e} is one this scope can answer. A recursive helper is
     * reached by its declaration rather than by a binding, and which declarations a scope reaches
     * depends on where it was built — so a function argument whose body calls one may be readable
     * where it is applied and not here. Where it is not, it is left to the body that applies it.
     */
    private static boolean reads(Hir.Expr e, Scope env) {
        if (e instanceof Hir.Apply call && call.function() instanceof Hir.Var.Denoting callee
                && callee.denotes() instanceof ValueName.Helper
                && env.of(callee.denotes(), callee.reaches()) == null) {
            return false;
        }
        boolean[] all = {true};
        Hir.forEachChild(e, child -> all[0] &= reads(child, env));
        return all[0];
    }

    /**
     * What a function given to a call says it takes, for where nothing beside it settles that: what
     * the declaration it names wrote, and for a lambda, asked only where what it takes is
     * {@code contested}, what its body reads each parameter as. One entry for each function a choice
     * may come to, null at a position its body says nothing of.
     */
    static List<List<Type>> saysItTakes(Hir.Expr function, boolean contested, int params,
                                        Type answers, Scope env, CheckContext ctx) {
        return saysItTakes(function, Map.of(), contested, params, answers, env, ctx);
    }

    private static List<List<Type>> saysItTakes(Hir.Expr function, Map<BindingId, Hir.Expr> inside,
                                                boolean contested, int params, Type answers,
                                                Scope env, CheckContext ctx) {
        List<Type> declares = declaredTakes(function, env, ctx);
        if (declares != null) {
            return declares.size() == params ? List.of(declares) : List.of();
        }
        Hir.Expr named = valueNamed(function, inside, ctx);
        if (named != null) {
            return saysItTakes(named, inside, contested, params, answers, env, ctx);
        }
        if (!(function instanceof Hir.Block lambda)) {
            Map<BindingId, Hir.Expr> under = and(inside, function);
            return HelperParams.answeredIn(function, env, ctx).stream()
                    .flatMap(each -> saysItTakes(each.expr(), under, contested, params, answers,
                            each.scope(), ctx).stream()).toList();
        }
        if (!contested || lambda.params().size() != params) {
            return List.of();
        }
        List<Type> says = new ArrayList<>();
        for (Hir.Binder param : lambda.params()) {
            Type read = HelperParams.readFromBody(param, lambda.body(), env, ctx,
                    settled(answers) ? answers : null);
            says.add((read == null || !settled(read)) ? null : read);
        }
        return Collections.singletonList(says);
    }

    private static String argument(Hir.Expansion ex, String name) {
        return "`" + name + "` of `" + shown(ex) + "`";
    }

    /** The type the callee declares for its result, or null where it declares none. A union is one
     * type here as it is on a binding: the body is read against it and the call answers it. */
    static Type declaredResult(Hir.Expansion ex) {
        return ex.declaredReturn() == null ? null : TypeOps.successType(ex.declaredReturn());
    }

    /** Whether {@code ex} is a block handed over being applied, where the parameter it was handed to
     *  declares it to answer a variable it is given ({@link FunctionsGiven#accumulates}). */
    private static boolean accumulates(Hir.Expansion ex) {
        Type answers = declaredResult(ex);
        return ex.handover() != null && answers instanceof Type.MetaVar
                && ex.bound().stream().anyMatch(b -> b.declaredType() != null
                        && Type.mentions(TypeOps.resolveParamType(b.declaredType()),
                                answers::equals));
    }

    /** The sums a case may be taken as where it does not stand as what it is, which are those
     *  declared with it. */
    static EnclosingSums enclosing(CheckContext ctx) {
        return new EnclosingSums(ctx.kinds(), ctx.sums(), type ->
                TypeOps.enclosingSums(type, ctx.symbols(), ctx.kinds(), ctx.listed()));
    }

    /**
     * What a block handed over answered, read against what the parameter it was handed to declared
     * it to answer: a variable the declaration leaves open is decided by it, and everything the
     * declaration states it is held to. One that {@code accumulates} may move what it was given.
     */
    private static void answered(Hir.FunctionHandover handover, Substitution decided,
                                 Type declared, boolean accumulates, Hir.Expr body, Type actual,
                                 CheckContext ctx) {
        Fit said = accumulates
                ? decided.grow(declared, List.of(actual), enclosing(ctx)).getFirst()
                : decided.decide(declared, actual, ctx.kinds(), ctx.sums());
        if (said instanceof Fit.Disagrees
                || decided.hold(declared, actual, ctx.kinds(), ctx.sums())
                        instanceof Fit.Disagrees) {
            throw theBlockAnswersAnotherType(handover, decided.zonk(declared), actual,
                    answering(body).reportedAt());
        }
    }

    /**
     * A block handed to {@code handover} answering {@code returns} where the parameter declared
     * {@code must}, reported at {@code at}.
     *
     * <p>{@code must} is shown as the declaration writes it. What this application has decided is
     * written in, and a variable it has not is shown by the name the declaration gave it rather than
     * as an open type: the parameter is what the report names, so its own variable is a word the
     * reader can find there.
     */
    static CompileException theBlockAnswersAnotherType(Hir.FunctionHandover handover, Type must,
                                                       Type returns, Region at) {
        return CompileException.of(Diagnostic.at(at)
                .say(new HelperMessage.TheBlockAnswersAnotherType(handover.parameter(),
                        handover.call(), Type.show(asDeclared(must)), Type.show(returns)))
                .build());
    }

    /** {@code t} with each variable an application left open standing as the declaration's own. */
    static Type asDeclared(Type t) {
        return t instanceof Type.MetaVar open ? new Type.Var(open.spelling(), false)
                : Type.mapChildren(t, Elaborator::asDeclared);
    }

    /** What {@code handover}'s call was given in place of a function, which is a value. */
    static CompileException aValueWhereAFunctionIsTaken(Hir.FunctionHandover handover,
                                                        Hir.Expr value) {
        Diagnostic.Builder at = Diagnostic.at(value.pos());
        if (value instanceof Hir.Var.Denoting named && HelperInliner.isAuthored(named.name())) {
            return CompileException.of(at.say(new HelperMessage.AValueWhereAFunctionIsTaken(
                    handover.parameter(), handover.call(), named.name())).build());
        }
        at.say(new HelperMessage.ThisArgumentTakesAFunction(handover.call(),
                String.valueOf(handover.argument() + 1), handover.parameter()));
        if (handover.order() != null) {
            at.hint(new HelperMessage.WriteTheCallThisWay(handover.call(),
                    String.join(", ", handover.order())));
        }
        return CompileException.of(at.build());
    }

    /** The callee as the caller wrote it, for a message about the call. A function the caller
     * supplied is bound under the parameter it was given to, marked as the inliner's own; the mark
     * says nothing to whoever wrote the call, so it is not shown. */
    private static String shown(Hir.Expansion ex) {
        if (ex.callee() == null) {
            return "a helper";
        }
        // a function applied where it is written has a name no one wrote
        return ex.handover() == null && HelperInliner.isComposed(ex.callee().name())
                ? "a function" : HelperInliner.asWritten(ex.callee().name());
    }

    /** {@code let f: T = <function>} where {@code T} is not a function type. No ordinary type describes
     * a function, so the annotation settles nothing. Raised from the surface check below and from the
     * value path, so the two shapes a function binding takes (a bare lambda, one an {@code if} chooses)
     * read the same. */
    static CompileException functionAnnotation(Hir.LetIn li) {
        return CompileException.of(Diagnostic.at(li.pos())
                .say(new HelperMessage.AnAnnotationOnAFunctionBindingIsNotAFunctionType(li.name()))
                .hint(new HelperMessage.WriteAFunctionTypeOrLeaveTheAnnotationOff())
                .build());
    }

    /**
     * Types a function value against inferred parameter types: a lambda binds its parameters and
     * yields {@code FnOf(params, resultOfBody)}; an {@code if} requires both branches to be the same
     * function type (spec §blocks).
     *
     * <p>A function's body is not the value a {@code ?} field is being given, whatever encloses the
     * function, so nothing here wraps one: a step handed to {@code List.filterMap} writes
     * {@code Some(e)} where it answers a value.
     */
    static Core elaborateFunctionValue(Hir.Expr value, Type.FnOf expected, Scope env,
                                       CheckContext outer) {
        return functionValue(value, expected.params(), expected.result(), env, outer);
    }

    /**
     * As {@link #elaborateFunctionValue(Hir.Expr, Type.FnOf, Scope, CheckContext)}, where only the
     * parameters are known: they were read off how the function is applied, or off a declaration
     * that says nothing of what it answers. What the body answers is the function's result, and
     * nothing is expected of it.
     */
    static Core elaborateFunctionValueOfUnknownAnswer(Hir.Expr value, List<Type> inferredParams,
                                                      Scope env, CheckContext outer) {
        return functionValue(value, inferredParams, null, env, outer);
    }

    /** What a function answers where nothing says. */
    private static final Type ANSWERS_ANYTHING = new Type.Var("answer", true);

    /** The one reading of a function value, {@code result} being what the body is expected to
     *  answer or null where nothing says. Reached only through the two above and for a function its
     *  uses say the type of, so that a function type known whole is never taken apart on the way. */
    private static Core functionValue(Hir.Expr value, List<Type> paramTypes, Type result,
                                      Scope env, CheckContext ctx) {
        Type answers = settledAnswer(result);
        return switch (value) {
            case Hir.Block b -> {
                if (b.params().size() != paramTypes.size()) {
                    throw AnotherNumberOfArguments.ofNoName(b.pos(),b.params().size(),
                            paramTypes.size());
                }
                Scope inner = env;
                for (int i = 0; i < paramTypes.size(); i++) {
                    inner = inner.with(b.params().get(i), paramTypes.get(i));
                }
                // It answers what its body does. Standing as one answering what it was expected to
                // is the place's it is put at, and a reader deciding by it reads its own answer.
                Core body = elaborate(b.body(), inner, ctx, answers);
                yield new Core.Block(CoreBinders.all(b.params()), paramTypes, body, b.pos());
            }
            // Chosen between, answered by a helper or standing under bindings: read as that is
            // anywhere, for a function of this type.
            default -> elaborate(value, env, ctx,
                    Type.fn(paramTypes, answers == null ? ANSWERS_ANYTHING : answers));
        };
    }

    /**
     * What a function value says it takes without a position saying so: the parameters of the
     * function a name written where a value goes reaches, or null where the value is not one, or
     * the function leaves one of them open.
     *
     * <p>A name is the function it names, so a value that is one — a name, or a choice between
     * names that agree — has its type from that function's declaration, wherever the value stands.
     * An author's lambda has none, and is typed by its position or by how it is applied.
     */
    static List<Type> declaredTakes(Hir.Expr value, Scope env, CheckContext ctx) {
        return switch (value) {
            case Hir.Block block -> block.named() == null
                    ? null : closed(takenBy(block.named(), block.pos(), env, ctx));
            case Hir.Expansion ex -> declaredFunction(ex) instanceof Type.FnOf declared
                    ? declared.params() : declaredTakes(ex.body(), env, ctx);
            case Hir.Var.Denoting name when valueNamed(name, ctx) != null -> null;
            case Hir.Var.Denoting name when name.denotes() instanceof ValueName.Local local
                    && env.typeOf(local.id()) instanceof Type.FnOf is -> closed(is.params());
            default -> {
                List<Hir.Expr> answered = answeredBy(value);
                List<Type> first = answered.isEmpty() ? null
                        : declaredTakes(answered.getFirst(), env, ctx);
                yield first != null && answered.stream().skip(1).allMatch(each ->
                        first.equals(declaredTakes(each, env, ctx))) ? first : null;
            }
        };
    }

    /** What {@code e} answers one of, where it is a choice or stands under bindings: what it is
     *  answered as is what each of these is, and none of them is a value of its own. */
    static List<Hir.Expr> answeredBy(Hir.Expr e) {
        return switch (e) {
            case Hir.If iff -> List.of(iff.then(), iff.els());
            case Hir.IfConstructed ic -> Stream.concat(Stream.of(ic.then()),
                    ic.els().stream().map(Hir.ElseArm::body)).toList();
            case Hir.Match m -> m.cases().stream().map(Hir.Case::body).toList();
            // a lambda returned under its capture bindings, e.g. inlining `adder(5)` leaves
            // `let $n = 5 in (x) -> x + $n` (spec §blocks)
            case Hir.LetIn li -> List.of(li.body());
            case Hir.Expansion ex -> List.of(ex.body());
            default -> List.of();
        };
    }

    /** The function type {@code ex} is declared to answer, or null where it declares none or
     *  leaves one of its positions open. */
    static Type.FnOf declaredFunction(Hir.Expansion ex) {
        return settledFunction(declaredResult(ex));
    }

    private static Type.FnOf settledFunction(Type type) {
        return (type instanceof Type.FnOf fn && settled(fn)) ? fn : null;
    }

    /** What {@code named}, written at {@code at}, takes, asked of what stands for that kind of function here: a binding
     *  holds its own type, a behavior is typed by the requirements the body is checked under, and
     *  every other declaration wrote its parameters, or is a value a call of is left standing here
     *  on the type its body says. */
    private static List<Type> takenBy(Hir.NamedFunction named, SourcePos at, Scope env,
                                      CheckContext ctx) {
        return switch (named.target()) {
            case ValueName.Local local -> {
                if (env.typeOf(local.id()) instanceof Type.FnOf fn) {
                    yield fn.params();
                }
                ValueName.Behavior injected = ctx.dependencyOf(local.id());
                yield injected == null ? null : behaviorTakes(injected, ctx);
            }
            case ValueName.Behavior behavior -> behaviorTakes(behavior, ctx);
            default -> {
                StandingSignature.Declared standing = named.declaredTakes() != null ? null
                        : env.standingOn(named.target(), named.reaches().rendered(), at);
                yield standing == null ? named.declaredTakes() : standing.type().params();
            }
        };
    }

    private static List<Type> behaviorTakes(ValueName.Behavior behavior, CheckContext ctx) {
        ReqSig required = ctx.reqs().get(behavior);
        if (required == null) {
            required = ctx.callees().get(behavior);
        }
        return required == null ? null : required.params();
    }

    /** {@code takes}, where none of them is a variable or the empty-collection bottom: those say
     *  nothing until something instantiates them, and a function standing alone is not that. */
    private static List<Type> closed(List<Type> takes) {
        if (takes == null || takes.stream().anyMatch(t -> Type.mentions(t,
                each -> each instanceof Type.Open || BottomInfer.isBottom(each)))) {
            return null;
        }
        return takes;
    }

    /**
     * What a function value's body is expected to answer: the result the context gave it, where
     * that is a type. A result still carrying a variable or the empty-collection bottom is nothing
     * the context has settled, so it is no expectation and the body is read as it stands.
     */
    private static Type settledAnswer(Type result) {
        if (result == null
                || Type.mentions(result, t -> t instanceof Type.Open || BottomInfer.isBottom(t))) {
            return null;
        }
        return result;
    }

    static void requireType(Hir.Expr e, Type expected, Scope env, CheckContext ctx, String what) {
        requireTyped(e, expected, env, ctx, what);
    }

    /** As {@link #requireType}, but with the
     * operand's type already computed — a caller that has typed {@code e} does not re-type its
     * subtree. */
    static void requireType(Hir.Expr e, Type actual, Type expected, DeclarationKinds kinds,
                                    SumCases sums, String what) {
        // a case widens to its sum (spec §sum-data)
        if (!TypeOps.assignable(actual, expected, kinds, sums)) {
            throw doesNotFit(e, actual, expected, what);
        }
    }

    /**
     * The report for a value that does not have the type its position states, drawn at the operand
     * that supplied it.
     *
     * <p>One rule, so one sentence. Every check that refuses a value for this reason builds its
     * report here rather than writing a second one beside it: which of two sentences a reader gets
     * would otherwise depend on which check ran, and that is not something a reader can see.
     */
    static CompileException doesNotFit(Hir.Expr operand, Type actual, Type expected, String what) {
        return doesNotFit(operand.reportedAt(), actual, expected, what);
    }

    private static CompileException doesNotFit(souther.compiler.diag.Region at, Type actual,
                                               Type expected, String what) {
        return CompileException.of(Diagnostic
                        .at(at)
                        .diff(Type.show(actual, expected), Type.show(expected, actual))
                        .hint(new TypeMessage.AdjustTheValueOrThePosition())
                        .say(new TypeMessage.ItDoesNotHaveTheTypeItNeedsHere(what)).build());
    }

    /**
     * What {@code actual} says about the variables {@code declared} carries, refusing a variable
     * this application has already read at a type that does not go with this one.
     *
     * <p>A disagreement is the caller's error and is reported here rather than swallowed on the
     * grounds that another pass would report it too: what {@link Substitution} holds is the whole
     * signature at once, so it is the only reader that can see two positions of one variable
     * disagree. Reported here rather than inside it because this is what still has {@code operand}.
     */
    static void decide(Substitution decided, Type declared, Hir.Expr operand, Type actual,
                       DeclarationKinds kinds, SumCases sums, String what) {
        refuse(decided.decide(declared, actual, kinds, sums), operand, what);
    }

    /** Refuses {@code operand} where what it says of a variable does not go with what else is said
     *  of it. */
    static void refuse(Fit fit, Hir.Expr operand, String what) {
        if (fit instanceof Fit.Disagrees d) {
            throw CompileException.of(Diagnostic
                            .at(operand.reportedAt())
                            .diff(Type.show(d.actual(), d.expected()), Type.show(d.expected(), d.actual()))
                            .say(new TypeMessage.ItExpectedOneTypeAndGotAnother(what,
                                    Type.show(d.expected(), d.actual()),
                                    Type.show(d.actual(), d.expected()))).build());
        }
    }

    /**
     * {@code actual} held to what {@code declared} states, recording nothing about its variables.
     *
     * <p>A variable is a hole, not a licence. {@code List<'a>} says the value is a list and leaves
     * what it holds open; {@code Map<String, 'a>} says it is a map with String keys. So an argument
     * is held to the constructors, the arities and the ground positions of a declared type however
     * many variables stand inside it — and only the positions a variable stands at are free.
     */
    static void hold(Substitution decided, Type declared, Hir.Expr operand, Type actual,
                     DeclarationKinds kinds, SumCases sums, String what) {
        if (decided.hold(declared, actual, kinds, sums) instanceof Fit.Disagrees d) {
            throw CompileException.of(Diagnostic
                            .at(operand.reportedAt())
                            .diff(Type.show(d.actual(), d.expected()), Type.show(d.expected(), d.actual()))
                            .say(new DeclarationMessage.ItExpectsAnotherType(what,
                                    Type.show(d.expected(), d.actual()),
                                    Type.show(d.actual(), d.expected()))).build());
        }
    }

    /**
     * Wraps a value being given to a {@code ?} field, so {@code Out { note = n }} puts {@code n}
     * where an optional is asked for (spec §where-a-value-is-wrapped). Asked where a field is given
     * its value and of each branch of an {@code if} or a {@code match}, so a value on one side and
     * {@code None} on the other are of one type; and not a coercion applied wherever two shapes
     * nearly line up — a value handed to a call, or the whole body of a helper declared to answer an
     * optional, is written {@code Some(n)}. A lambda handed to a stdlib combinator is read against no
     * optional, since what its application declared it to answer stays open until the lambda's own
     * answer decides it ({@link #expansion}), so a step for {@code List.filterMap} answers an
     * optional of its own.
     *
     * <p>A value that is already the optional — read from another field, or {@code None} — is
     * returned untouched, and so is one whose type has nothing to do with the field, which the
     * caller then reports as the mismatch it is.
     */
    static Core liftIntoOption(Core value, Type expected, DeclarationKinds kinds,
                               SumCases sums) {
        if (!(expected instanceof Type.OptionOf opt)
                || TypeOps.assignable(value.type(), expected, kinds, sums)
                || !TypeOps.assignable(value.type(), opt.element(), kinds, sums)) {
            return value;
        }
        return new Core.OptionSome(Core.standingAs(value, opt.element()), expected, value.pos());
    }

    /**
     * A build of a value in the tree an analysis reads: where it is built, and the type the value's
     * own check settled it as.
     *
     * <p>Its body is not read here, and is not in the node. What the value means is its template,
     * which is elaborated once for the value, whichever bodies build it, and carries no trace of which
     * build asked.
     */
    private static Core materialisedValue(Hir.ValueBuild build, CheckContext ctx) {
        if (!ctx.preserved().valuesAreTemplates()) {
            throw new IllegalStateException("a build of " + build.value() + " is by reference,"
                    + " and this representation holds no templates to refer to");
        }
        CompleteSignature settled = ctx.preserved().valueKept(build.value());
        // A value whose own check found nothing to settle it as is reported at itself, and what
        // builds it has nothing to be typed by: it is abandoned there rather than reported again.
        if (settled == null) {
            throw new Unanswerable(build.pos());
        }
        return new Core.MaterialisedValue(build.reaches(), build.site(), settled.result(),
                build.pos());
    }

    /**
     * A build the emitted tree makes by calling the method its value is emitted as, typed by the
     * signature the value's own check settled.
     *
     * <p>Nobody applied anything, so the call is no construct of the author's: it is this
     * representation's, in no copy, and there is nothing for a reader to be sent to. What it is
     * handed are bindings already made, so each is read as the binding it is.
     */
    private static Core valueInvocation(Hir.ValueInvocation call, Scope env, CheckContext ctx) {
        CompleteSignature settled = ctx.preserved().valueKept(call.value());
        // A value whose own check found nothing to settle it as is reported at itself, and what
        // calls it has nothing to be typed by: it is abandoned there rather than reported again.
        if (settled == null) {
            throw new Unanswerable(call.pos());
        }
        List<Core> handed = new ArrayList<>();
        for (Hir.Var.Denoting each : call.arguments()) {
            BindingId binding = ((ValueName.Local) each.denotes()).id();
            Type type = env.typeOf(binding);
            if (type == null) {
                throw new IllegalStateException("`" + each.written() + "` is handed to the method of "
                        + call.value() + " and is no binding in force");
            }
            handed.add(new Core.Read(each.name(), binding, type, each.pos()));
        }
        // A value another module declares runs there: what this module calls is that module's entry
        // for it, so the reference is to a published value and not to a method held here. One this
        // module declares runs here, as the method this module holds for it.
        Core.Reached callee = call.target() instanceof ReachName.OfModule of
                && !of.denotes().module().equals(ctx.symbols().module())
                ? new Core.Reached.OfPublishedValue(of)
                : new Core.Reached.OfValue(call.target());
        return new Core.Call(callee, handed, ConstructOccurrence.unwritten(),
                Core.CallSettlement.None.INSTANCE, settled.result(), call.pos());
    }

    /**
     * A reference to a value the representation keeps standing, as the node one becomes.
     *
     * <p>An application of no arguments, which is what a reference to a value is: reading a value's
     * name is running its body (ADR-0072), and a representation that did not substitute it kept
     * that. So it is built the way a kept call is — from the signature the name was settled with —
     * and is held to it the same way. Nothing about this node says it came from a name rather than
     * from a call, because nothing downstream asks.
     */
    private static Core keptValue(CompleteSignature settled, ReferenceOrigin reference,
                                  SourcePos pos) {
        // A name read where a value goes, and no application was written over it. What it is built
        // as is a call, and that call is this reading's: nobody applied anything there, so it is
        // derived from the name that was written rather than being an application of a source. The
        // reference is that name's and is carried, not made again.
        return new Core.PreservedCall(settled.declaring(), List.of(),
                // In no copy, because there is nothing it is a copy of: the application is this
                // reading's and no author wrote it, so there is no construct of theirs to stand in
                // one — the same answer {@code ConstructOccurrence.unwritten} gives.
                new Core.KeptCallPlace(reference, new ApplicationOrigin.Derived(
                        new ApplicationDerivationCause.NameReadAsAValue(reference), 0),
                        OccurrenceLineage.ORIGINAL),
                // A value's name takes nothing, so there is nothing about its application to settle.
                Core.KernelFact.None.INSTANCE, settled.result(), pos);
    }

    /**
     * A name written where a value goes that is not one, refused for what it names.
     *
     * <p>Every kind of name is answered here, so that what a report says of one does not depend on
     * where it was written: as an operand, in a spread, or handed to a function parameter.
     */
    private static RuntimeException notAValue(Hir.Var v, Scope env, CheckContext ctx) {
        if (v instanceof Hir.Var.Unanswered) {
            // reported where the name was written; this definition has no meaning to work out
            return new Unanswerable(v.pos());
        }
        Diagnostic.Builder report = Diagnostic.at(v.written().reportedAt());
        Diagnostic.Builder refused = switch (v.answered().denotes()) {
            case ValueName.Builtin _ -> report
                    .say(new DeclarationMessage.SomeIsWrittenWithTheValueItHolds())
                    .hint(new DeclarationMessage.HandOverAFunctionThatWritesIt());
            case ValueName.Stdlib.Operation member
                    when ctx.symbols().library().entry(member) == null ->
                    report.say(new NameMessage.NotAStandardLibraryFunction(v.name()));
            case ValueName.Stdlib.Namespace _ ->
                    namesAnotherThing(report, v.name(), "kind.library.qualifier");
            case ValueName.OfType _ -> namesAnotherThing(report, v.name(), "kind.type");
            // One that requires something is reached through what the `let` takes for it.
            case ValueName.Behavior named when ctx.reqs().containsKey(named) ->
                    namesAnotherThing(report, v.name(), "kind.behavior")
                            .hint(new DeclarationMessage.TakeItThroughDependsOn(v.name()));
            case ValueName.Behavior _ -> namesAnotherThing(report, v.name(), "kind.behavior");
            // Reached from a name slot the inliner does not substitute into — a spread. In an
            // expression slot the inliner has already put the function's block here, and the block
            // is refused as one.
            case ValueName.Helper _, ValueName.Stdlib.Operation _ ->
                    namesAnotherThing(report, v.name(), "kind.function");
            // A binding this scope does not hold.
            case ValueName.Local _ -> report
                    .repair(v.written().reportedAt(), Suggest.candidate(v.name(), env.spellings()))
                    .say(new NameMessage.NoValueOfThatNameInScope(v.name()));
        };
        return CompileException.of(refused.build());
    }

    private static Diagnostic.Builder namesAnotherThing(Diagnostic.Builder report, String name,
                                                        String kind) {
        return report.say(new DeclarationMessage.ItCannotBeHeldAsAValueHere(name,
                Localizable.of(kind)));
    }

    /**
     * That an attempt's departure arms answer the clauses of the type being attempted, and answer all
     * of them. A failure reaches exactly one arm, so the arms have to be total over what can fail:
     * every named clause is answered by name, and {@code | _ -> …} answers the clauses carrying no
     * name — required when there are such clauses and refused when there are none, so that reading an
     * arm says which rule it is for and reading {@code _} says there are rules it cannot name.
     *
     * <p>Nothing is checked for the {@code else e} form: it already answers any failure.
     */
    private static void checkArmsAnswerClauses(Hir.IfConstructed ic, TypeSymbol.AtModule typeName,
                                               Symbols symbols) {
        if (!ic.mapsClauses()) {
            return;
        }
        LinkedHashSet<String> named = new LinkedHashSet<>();
        boolean unnamed = false;
        for (InvariantHeader clause : TypeOps.invariantHeadersGoverning(typeName, symbols)) {
            if (clause.name().isPresent()) {
                named.add(clause.name().get());
            } else {
                unnamed = true;
            }
        }
        boolean wildcard = false;
        Set<String> answered = new HashSet<>();
        for (Hir.ElseArm arm : ic.els()) {
            if (arm.clause().isEmpty()) {
                wildcard = true;
                continue;
            }
            String name = arm.clause().get();
            answered.add(name);
            if (!named.contains(name)) {
                throw CompileException.of(Diagnostic.at(arm.pos(), name.length())
                        .say(new AttemptMessage.NoClauseOfThatName(name, typeName.name()))
                        .hint(new AttemptMessage.TheClausesThatCanBeAnswered(
                                named.isEmpty() ? "-" : String.join(", ", named)))
                        .build());
            }
        }
        List<String> missing = new ArrayList<>(named);
        missing.removeAll(answered);
        if (!missing.isEmpty()) {
            throw CompileException.of(Diagnostic.at(ic.pos(), 2)
                    .say(new AttemptMessage.TheseClausesHaveNoArm(String.join(", ", missing),
                            typeName.name()))
                    .hint(new AttemptMessage.AnswerEachOfThemOrGiveTheElseOneValue())
                    .build());
        }
        if (unnamed && !wildcard) {
            throw CompileException.of(Diagnostic.at(ic.pos(), 2)
                    .say(new AttemptMessage.UnnamedClausesAreLeftUnanswered(typeName.name()))
                    .hint(new AttemptMessage.AddACatchAllArmOrNameThem())
                    .build());
        }
        if (!unnamed && wildcard) {
            throw CompileException.of(Diagnostic.at(ic.pos(), 2)
                    .say(new AttemptMessage.TheCatchAllArmAnswersNothing(typeName.name()))
                    .hint(new AttemptMessage.DropTheCatchAllArm(typeName.name()))
                    .build());
        }
    }

    /**
     * What a report about the value a function argument answered with underlines.
     *
     * <p>A block answers with its body, and the block's own position is where its parameters start —
     * so a report drawn there names what the block returned while pointing at what takes its
     * arguments. The bindings written above the answer are stepped over: a {@code let} holds the
     * value it binds, which is not the value the block answered with.
     *
     * <p>Nothing else is stepped over. An {@code if} and a {@code match} have the type their arms
     * join to, so no one arm supplied it and the construct is what did. An expansion is left alone
     * for its own reason: its body is the callee's, and a report drawn inside it names a place the
     * author did not write this value at.
     *
     * <p>A function value written where a block goes is eta-expanded into a block by the time this
     * is asked, and the expansion it answers with is what stops the descent — the expression that
     * answered is in that function's own declaration, and the argument is as far as this source
     * goes.
     */
    public static Region answerRegion(Hir.Expr fnArg) {
        Hir.Expr answered = fnArg instanceof Hir.Block block ? answering(block.body()) : fnArg;
        return answered.reportedAt();
    }

    /** {@code body} with the bindings written above its answer stepped over. */
    static Hir.Expr answering(Hir.Expr body) {
        return body instanceof Hir.LetIn li ? answering(li.body()) : body;
    }

}
