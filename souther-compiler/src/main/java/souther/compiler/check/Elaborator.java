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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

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

    public static Core elaborate(Hir.Expr e, Scope env, CheckContext ctx) {
        return elaborate(e, env, ctx, null);
    }

    /**
     * {@code body}, the whole of a definition or a clause, typed, with each function it binds of one
     * type ({@link OneTypeForABinding}): read again for as long as a reading finds a function used
     * at more than it was read at. One refused is read on past everything it is refused for, since
     * what the function takes may be said by a use after that.
     */
    static Core elaborateWhole(Hir.Expr body, Scope env, CheckContext ctx, Type expected) {
        OneTypeForABinding functions = new OneTypeForABinding();
        CheckContext settling = ctx.settling(functions);
        while (true) {
            functions.read(false);
            Core typed;
            try {
                typed = elaborate(body, env, settling, expected);
            } catch (CompileException refused) {
                if (!functions.anyLambda() || !usedAtMore(body, env, settling, expected)) {
                    throw refused;
                }
                continue;
            }
            if (!functions.settle(body, ctx.kinds(), ctx.sums())) {
                return typed;
            }
        }
    }

    /** Whether reading {@code body} on past what it is refused for finds a function used at more
     *  than it was read at. */
    private static boolean usedAtMore(Hir.Expr body, Scope env, CheckContext ctx, Type expected) {
        ctx.functions().read(true);
        try {
            elaborate(body, env, ctx, expected);
        } catch (CompileException | Unanswerable _) {
            // what was found before that stands
        }
        return ctx.functions().settle(body, ctx.kinds(), ctx.sums());
    }

    /**
     * Types {@code e} and produces the Core node for it, carrying the type this decided (issue #81).
     * The backend emits from what this returns instead of inferring the same types a second time.
     *
     * <p>Bidirectional typing: {@code expected} is the type this expression is checked against, pushed
     * down from the surrounding context (a declared field type, a declared return type). It may be
     * {@code null} — no context — in which case this behaves exactly as pure bottom-up synthesis.
     * Only a few arms consume it: the empty-collection leaves ([], Map.empty, Set.empty) adopt it,
     * and a generic call pre-binds its result-type variables from it, so a fold whose seed is an
     * empty collection has its accumulator pinned by context before the step is checked.
     */
    public static Core elaborate(Hir.Expr e, Scope env, CheckContext ctx, Type expected) {
        try {
            return equatableCollections(elaborating(e, env, ctx, expected), ctx);
        } catch (CompileException refused) {
            if (!goingOn(ctx)) {
                throw refused;
            }
            return new Core.Unreachable("", Type.NEVER, ctx.lineage(), e.pos());
        }
    }

    /**
     * Refuses a {@code Set} or a {@code Map} that would have to compare a function. Asked of what
     * elaboration decided rather than of what was written, because such a collection need not be
     * written to exist: {@code List.distinct} grows a seen-set of its elements, and only the
     * elaborated type says what those are.
     */
    private static Core equatableCollections(Core c, CheckContext ctx) {
        TypeOps.UncomparableIn bad = TypeOps.uncomparableCollection(c.type(), ctx.symbols());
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

    private static Core elaborating(Hir.Expr e, Scope env, CheckContext ctx,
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
                    new Core.Unreachable(u.reason(), expected == null ? Type.NEVER : expected,
                            ctx.lineage(), u.pos());
            case Hir.Tuple tup -> {
                // A pushed-down tuple type reaches each element, so a written `(Set<Int>, List<Int>)`
                // fixes the empty collections the tuple seeds rather than leaving them bottoms (#74).
                List<Type> want = expected instanceof Type.TupleOf te
                        && te.elements().size() == tup.elements().size() ? te.elements() : null;
                List<Core> elems = new ArrayList<>();
                List<Type> elemTypes = new ArrayList<>();
                for (int i = 0; i < tup.elements().size(); i++) {
                    Core el = elaborate(tup.elements().get(i), env, ctx,
                            want == null ? null : want.get(i));
                    elems.add(el);
                    elemTypes.add(el.type());
                }
                yield new Core.Tuple(elems, Type.tuple(elemTypes), tup.pos());
            }
            case Hir.TupleGet tg -> {
                Core tuple = elaborate(tg.tuple(), env, ctx);
                Type tt = tuple.type();
                if (!(tt instanceof Type.TupleOf to)) {
                    throw CompileException.of(Diagnostic
                                    .at(tg.pos()).say(new TypeMessage.ATuplePatternNeedsATuple(Type.show(tt))).build());
                }
                if (to.elements().size() != tg.arity()) {   // exact arity, in either direction (Elm)
                    throw CompileException.of(Diagnostic
                                    .at(tg.pos()).say(new TypeMessage.ThePatternBindsAnotherNumberOfNames(String.valueOf(tg.arity()), String.valueOf(to.elements().size()))).build());
                }
                yield new Core.TupleGet(tuple, tg.index(), tg.arity(),
                        to.elements().get(tg.index()), tg.pos());
            }
            case Hir.Neg neg -> {
                Core operand = elaborate(neg.operand(), env, ctx);
                Type t = operand.type();
                // A Rational among them: the negation answers the type it is given, and a model able
                // to write `0 - r` and not `-r` would have the negation of a number depend on which
                // spelling reaches an operator table (ADR-0116).
                if (t != Type.INT && t != Type.DECIMAL && t != Type.RATIONAL) {
                    throw CompileException.of(Diagnostic
                                    .at(neg.reportedAt())
                                    .say(new TypeMessage.UnaryMinusNeedsANumber(Type.show(t))).build());
                }
                yield new Core.Neg(operand, t, ctx.lineage(), neg.pos());
            }
            case Hir.LetIn li -> {
                Bound bound = bound(li, env, ctx);
                Core body = elaborate(li.body(), bound.inner(), ctx, expected);
                if (li.value() instanceof Hir.Block
                        && !HelperInliner.references(li.body(), li.binder().id())) {
                    yield body;   // it stood here to be checked
                }
                yield new Core.LetIn(CoreBinders.of(li.binder()), bound.type(),
                        Core.standingAs(bound.value(), bound.type()), body, body.type(), li.pos());
            }
            case Hir.Expansion ex -> expansion(ex, env, ctx, expected);
            // A build of a value elaborates as the value does, in the copy the build is: the walk
            // is where the copy it stands in is known, and the node says which build this is.
            case Hir.ValueBuild build -> materialisedValue(build, ctx);
            case Hir.ValueInvocation call -> valueInvocation(call, env, ctx);
            case Hir.Materialised m ->
                    elaborate(m.body(), env, ctx.building(m.value(), m.site()), expected);
            // A block where a function is expected is that function: the context said what it
            // takes, so nothing has to be read off its applications. Where the position keeps it
            // rather than applies it, the emitter makes it a closure (spec §blocks).
            case Hir.Block block when expected instanceof Type.FnOf want ->
                    elaborateFunctionValue(block, want, env, ctx);
            // A name written where a value goes is the function it names, and that function's
            // declaration says what it takes where no position does. Anywhere else no position
            // says what function it is, so there is nothing to type it as and it is refused where
            // it is written.
            case Hir.Block block -> {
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
                yield elaborateFunctionValueOfUnknownAnswer(block, takes, env, ctx);
            }
            // What the name is was answered when the module's names were resolved; what is left here
            // is its type. A binding is looked up, a unit data is its own value (spec §unit-data), and
            // anything else is not a value — reported below under the name that was written.
            // A name nothing answered has no meaning to work out, and the definition it is in has
            // none either: reported where it is written, and abandoned here.
            case Hir.Var.Unanswered v -> throw new Unanswerable(v.pos());
            case Hir.Var.Denoting v -> switch (v.denotes()) {
                // A binding with no type here is not a naming question: an inference probe types a
                // body before the binding it asks about has one, and reads the report to find out.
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
            case Hir.FieldAccess fa -> elaborateFieldAccess(fa, env, ctx);
            case Hir.Apply call -> CallElaborator.elaborateCall(call, env, ctx, expected);
            case Hir.Binary bin -> BinaryElaborator.elaborateBinary(bin, env, ctx);
            case Hir.NewData nd -> {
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
                yield new Core.Construct(constructed, values, Type.ref(constructed), ctx.lineage(),
                        nd.pos());
            }
            case Hir.Match m -> MatchElaborator.elaborateMatch(m, env, ctx, expected);
            case Hir.If iff -> {
                Core cond = requireTyped(iff.cond(), Type.BOOL, env, ctx, "if condition");
                // Each branch is lifted before the join, so a field taking `T?` can be given a value
                // on one side and `None` on the other and still have one type (spec §algebraic-types).
                Core then = liftIntoOption(elaborate(iff.then(), env, ctx, expected), expected,
                        ctx.kinds(), ctx.sums());
                Core els = liftIntoOption(elaborate(iff.els(), env, ctx, expected), expected,
                        ctx.kinds(), ctx.sums());
                Type tt = then.type();
                Type et = els.type();
                Type joined = TypeOps.join(tt, et);
                if (joined == null) {
                    joined = TypeOps.joinAt(expected, tt, et);
                }
                if (joined != null) {
                    yield new Core.If(cond, Core.standingAs(then, joined),
                            Core.standingAs(els, joined),
                            new Core.ForkPlace(ctx.occurrenceOf(iff.origin()), ctx.within()),
                            joined, iff.pos());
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
            case Hir.IfConstructed ic -> {
                Attempted attempted = attempted(ic, env, ctx);
                Core.Construct construct = attempted.construct();
                Core then = liftIntoOption(elaborate(ic.then(), attempted.then(), ctx, expected),
                        expected, ctx.kinds(), ctx.sums());
                List<Core.ElseArm> arms = new ArrayList<>();
                Type joined = then.type();
                for (Hir.ElseArm arm : ic.els()) {
                    Core body = liftIntoOption(elaborate(arm.body(), env, ctx, expected), expected,
                            ctx.kinds(), ctx.sums());
                    arms.add(new Core.ElseArm(arm.clause(), body));
                    Type next = TypeOps.join(joined, body.type());
                    if (next == null) {
                        // An `else` answering per clause folds its arms, so what this arm conflicts
                        // with is the join of the branches before it and not the `then` branch's
                        // type — labelling `then` with it named a type the join was not refused at
                        // and left the arms between them out of the report altogether.
                        throw CompileException.of(Diagnostic.at(arm.body().reportedAt())
                                        .say(new TypeMessage.ThisBranchAndThePrecedingOnes(
                                                Type.show(body.type()), Type.show(joined)))
                                        .hint(new TypeMessage.MakeBothBranchesProduceOneType())
                                        .build());
                    }
                    joined = next;
                }
                // Each arm stands as what all of them joined at, which is known only once the last
                // has been read.
                List<Core.ElseArm> standing = new ArrayList<>();
                for (Core.ElseArm arm : arms) {
                    standing.add(new Core.ElseArm(arm.clause(), Core.standingAs(arm.body(), joined)));
                }
                yield new Core.IfConstructed(construct, CoreBinders.of(ic.binder()),
                        Core.standingAs(then, joined), standing,
                        new Core.ForkPlace(ctx.occurrenceOf(ic.origin()), ctx.within()), joined,
                        ic.pos());
            }
            case Hir.ListLit lit -> {
                if (lit.elements().isEmpty()) {
                    // `[]`: element type fixed by context (ADR-0028); adopt an expected list type
                    yield new Core.ListLit(List.of(),
                            expected instanceof Type.ListOf le ? le : Type.EMPTY_LIST, lit.pos());
                }
                List<Core> elements = new ArrayList<>();
                Type elem = null;
                // an expected list type reaches each element, so a list of functions says what its
                // elements take without every one of them being annotated
                Type want = expected instanceof Type.ListOf le ? le.element() : null;
                for (Hir.Expr el : lit.elements()) {
                    Core c = elaborate(el, env, ctx, want);
                    elements.add(c);
                    if (elem == null) {
                        elem = c.type();
                        continue;
                    }
                    Type joined = BottomInfer.unifyElem(elem, c.type());
                    if (joined == null) {
                        // The element is where the join was refused and is pointed at. What it
                        // conflicts with is `elem`, the join of the elements before it — one
                        // element's type only when one has been read, which is a fact about how
                        // long the list is rather than about where the type came from. It is said
                        // instead, so `[1, "x", 2]` and `[1, 2, "x"]` are reported the one way.
                        throw CompileException.of(Diagnostic.at(el.reportedAt())
                                .say(new TypeMessage.ThisElementAndThePrecedingOnes(
                                        Type.show(c.type()), Type.show(elem)))
                                .hint(new TypeMessage.MakeEveryElementTheSameType())
                                .build());
                    }
                    elem = joined;
                }
                // Each element stands as what all of them joined at, which is known only once the
                // last has been read.
                List<Core> standing = new ArrayList<>();
                for (Core element : elements) {
                    standing.add(Core.standingAs(element, elem));
                }
                yield new Core.ListLit(standing, Type.list(elem), lit.pos());
            }
            // A row's brackets, which say which collection they are only through the position they
            // stand at (spec §example-evaluable). Resolved into the form a body writes for that
            // collection and elaborated as that form, so a row and a body come to one value by one
            // reading — there is no second account of what a set or a map written this way is.
            //
            // What is read from the position is which collection the brackets are and nothing else.
            // Whether the value belongs at the position is a different question, and one an input is
            // held to while an expectation is not ({@link RowPosition}), so it is not asked here.
            case Hir.RowCollection row -> {
                // The same brackets the author wrote, read as the list they are: one collection of
                // the source and not a second one made here.
                Hir.Expr written = new Hir.ListLit(row.elements(), row.origin(), row.pos(),
                        row.region());
                Brackets brackets = contextualCollection(expected);
                // `[ ]` at a set or a map is the empty one, which is the value a body names rather
                // than a conversion of an empty list: what it holds has no element to say, and the
                // name takes it from the position as `Set.empty` does wherever it is written.
                boolean none = row.elements().isEmpty();
                yield switch (brackets) {
                    case SET -> elaborate(none ? empty("Set", row) : fromList("Set", written, row),
                            env, ctx, expected);
                    case MAP -> elaborate(none ? empty("Map", row) : fromList("Map", written, row),
                            env, ctx, expected);
                    case LIST -> elaborate(written, env, ctx, expected);
                };
            }
            case Hir.ListComp comp -> {
                // A comprehension never reaches the backend: the Lower stage rewrites it to an `if`
                // before a body is emitted, and the codec emitters desugar the expression they hold
                // before elaborating it. It still types here, on the pre-lowering paths (a helper's
                // standalone check), so the node produced is a type carrier, not something to emit.
                for (Hir.Expr g : comp.guards()) {
                    requireType(g, Type.BOOL, env, ctx, "guard of a comprehension");
                }
                Core element = elaborate(comp.element(), env, ctx);
                yield new Core.ListLit(List.of(element), Type.list(element.type()), comp.pos());
            }
        };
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

    /** Elaborates {@code e} and checks it against {@code expected}, returning its Core standing as
     * {@code expected}. The check is bottom-up, as {@link #requireType} is: the expected type is not
     * pushed into the expression. */
    static Core requireTyped(Hir.Expr e, Type expected, Scope env, CheckContext ctx, String what) {
        return standing(e, elaborate(e, env, ctx), expected, ctx.kinds(), ctx.sums(), what);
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
        Core targetCore = elaborate(fa.target(), env, ctx);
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
     * Resolves the accumulator type for one function argument (a fold's step) of a helper call,
     * updating {@code bind}. The step is first typed at the accumulator the value arguments fixed —
     * the seed's type, which may be a narrow case. That type stands when the step is a fixpoint there
     * (it reads the seed's fields and returns the same case). Only when the narrow case does not type
     * (the step matches on the accumulator, which needs its sum) or is not a fixpoint (the step grows
     * the accumulator into its sum) is the accumulator widened to the sum that case belongs to, and the
     * step re-typed there. An empty-collection seed's bottom is refined from the block's result along
     * the way.
     *
     * <p>Answers the step as it was read while settling, which is not always what the call holds. A
     * bottom refined here moves the accumulator after the step was read at the seed's type, so the
     * step answered was read taking what the call no longer takes. Which step the call holds is
     * decided once the settlement is final, by {@link CallElaborator}.
     *
     * <p>{@code handover} is the parameter the step was handed to, where the callee declares one by
     * name, and null for a kernel. A step is an accumulator's where what it is declared to answer
     * is a variable — the one the seed settles and the widening above grows — and answering what
     * that accumulator does not hold is said as that. Where it is declared to answer a type of its
     * own there is no accumulator, and the step is reported against the parameter it was handed to.
     */
    public static Core resolveStepBinding(String fnName, Hir.FunctionHandover handover,
                                          Type.FnOf declaredStep, Hir.Expr stepArg,
                                          Map<String, Type> bind, Scope env, CheckContext ctx) {
        Type.FnOf narrow = (Type.FnOf) TypeOps.substitute(declaredStep, bind);
        Core narrowCore = null;
        Type narrowGot = null;
        CompileException narrowFailed = null;
        try {
            narrowCore = elaborateBlockArg(fnName, handover, stepArg, narrow, env, ctx);
            narrowGot = ((Type.FnOf) narrowCore.type()).result();
        } catch (CompileException e) {
            narrowFailed = e;
        }
        if (narrowGot != null) {
            // What the step answers is one more reading of the variables its result carries, weighed
            // by the rule every other reading is: it settles what the seed left carrying the bottom
            // where the seed may stand as it, and nothing else.
            TypeOps.bindVars(declaredStep.result(), narrowGot, bind, ctx.kinds(), ctx.sums());
            Type want = TypeOps.substitute(declaredStep.result(), bind);
            if (want instanceof Type.Var) {
                return narrowCore;
            }
            if (TypeOps.assignable(narrowGot, want, ctx.kinds(), ctx.sums())) {
                return narrowCore;   // the narrow accumulator is a fixpoint
            }
        }
        // The step matches on, or grows the accumulator into, the sum the seed's case belongs to.
        if (declaredStep.result() instanceof Type.Var accVar) {
            Type sum = TypeOps.enclosingSum(TypeOps.substitute(declaredStep.result(), bind),
                    ctx.symbols(), ctx.kinds(), ctx.listed());
            if (sum != null) {
                Map<String, Type> widened = new HashMap<>(bind);
                widened.put(accVar.name(), sum);
                Type.FnOf widenedStep = (Type.FnOf) TypeOps.substitute(declaredStep, widened);
                Core widenedCore = elaborateBlockArg(fnName, handover, stepArg, widenedStep, env,
                        ctx);
                Type got = ((Type.FnOf) widenedCore.type()).result();
                if (TypeOps.assignable(got, sum, ctx.kinds(), ctx.sums())) {
                    bind.put(accVar.name(), sum);
                    return widenedCore;
                }
            }
        }
        if (narrowGot == null) {
            throw narrowFailed;   // the narrow type errored and there was no sum to fall back to
        }
        if (handover != null && !(declaredStep.result() instanceof Type.Var)) {
            throw theBlockAnswersAnotherType(handover,
                    TypeOps.substitute(declaredStep.result(), bind), narrowGot,
                    answerRegion(stepArg));
        }
        throw CompileException.of(Diagnostic.at(answerRegion(stepArg))
                .say(new HelperMessage.TheStepAnswersAnotherTypeThanTheAccumulator(fnName,
                        Type.show(narrowGot),
                        Type.show(TypeOps.substitute(declaredStep.result(), bind))))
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
     */
    static Core elaborateBlockArg(String fnName, Hir.FunctionHandover handover, Hir.Expr arg,
                                  Type.FnOf takes, Scope env, CheckContext ctx) {
        List<Type> paramTypes = takes.params();
        if (!(arg instanceof Hir.Block block)) {
            // a function-typed value — a helper's function parameter (spec §fn-declaration) —
            // stands in for a block: check its shape and yield its result type.
            Core value = elaborate(arg, env, ctx);
            if (value.type() instanceof Type.FnOf fn) {
                givenTo(arg, paramTypes, ctx);
                if (fn.params().size() != paramTypes.size()) {
                    throw CompileException.of(Diagnostic.at(arg.pos())
                            .say(new HelperMessage.TheFunctionTakesAnotherNumberOfArguments(fnName,
                                    String.valueOf(paramTypes.size()),
                                    String.valueOf(fn.params().size())))
                            .build());
                }
                for (int i = 0; i < paramTypes.size(); i++) {
                    if (!TypeOps.assignable(paramTypes.get(i), fn.params().get(i),
                            ctx.kinds(), ctx.sums())) {
                        throw CompileException.of(Diagnostic.at(arg.pos())
                                .say(new HelperMessage.TheFunctionTakesAnotherType(fnName,
                                        Type.show(paramTypes.get(i)),
                                        Type.show(fn.params().get(i))))
                                .build());
                    }
                }
                // A function taking what the call hands its block, or more, stands as one taking
                // what the call hands it.
                return Core.standingAs(value, Type.fn(paramTypes, fn.result()));
            }
            if (handover != null && arg instanceof Hir.Var.Denoting named) {
                throw aValueWhereAFunctionIsTaken(handover, named);
            }
            throw CompileException.of(Diagnostic.say(new HelperMessage.ThisExpectsABlock(fnName)).at(arg.pos()).build());
        }
        if (handover != null && block.params().size() != paramTypes.size()) {
            throw CompileException.of(Diagnostic.at(block.pos())
                    .say(new HelperMessage.TheBlockTakesAnotherNumberOfArguments(
                            handover.parameter(), handover.call(),
                            String.valueOf(paramTypes.size()),
                            String.valueOf(block.params().size())))
                    .build());
        }
        if (block.params().size() != paramTypes.size()) {
            throw CompileException.of(Diagnostic.at(block.pos())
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
        return switch (e) {
            case Hir.Block block -> OptionalInt.of(block.params().size());
            case Hir.If iff -> {
                OptionalInt then = functionArity(iff.then());
                yield then.isPresent() ? then : functionArity(iff.els());
            }
            // a lambda returned under its capture bindings, e.g. inlining `adder(5)` leaves
            // `let $n = 5 in (x) -> x + $n` (spec §blocks)
            case Hir.LetIn li -> functionArity(li.body());
            case Hir.Expansion ex -> functionArity(ex.body());
            default -> OptionalInt.empty();
        };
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
        if (annotation instanceof Type.FnOf declared && producesFunction(value)) {
            // the written type says what the function takes, so nothing has to be read off
            // the applications — which is what a function passed on rather than applied has
            // none of, and what a function applied only inside a lambda cannot give
            elaborated = elaborateFunctionValue(value, declared, env, ctx);
            checkLetAnnotation(li, declared, elaborated.type(), ctx.kinds(), ctx.sums());
            type = declared;
        } else if (isFunctionSelection(value)) {
            // a function bound to a local that could not be inlined (e.g. chosen by an `if`):
            // it is a first-class function value. A name is the function it names, and its
            // declaration says what it takes. A lambda's parameter types are unannotated,
            // so infer them from how the body applies it (spec §blocks).
            if (annotation != null) {
                throw functionAnnotation(li);   // an ordinary type does not describe a function
            }
            List<Type> paramTypes = declaredTakes(value, env, ctx);
            if (paramTypes == null) {
                elaborated = takingWhatItsUsesGive(li, env, ctx);
            } else {
                elaborated = elaborateFunctionValueOfUnknownAnswer(value, paramTypes, env, ctx);
            }
            type = elaborated.type();
        } else if (annotation != null) {
            // the written type is the value's expected type, so an empty collection bound here
            // takes its element/value type from the annotation rather than staying a bottom
            elaborated = elaborate(value, env, ctx, annotation);
            checkLetAnnotation(li, annotation, elaborated.type(), ctx.kinds(), ctx.sums());
            type = annotation;
        } else {
            // a function takes what it is carried as, which its own text does not say
            elaborated = elaborate(value, env, ctx, li.declaredType() == null ? null
                    : settledFunction(TypeOps.resolveParamType(li.declaredType())));
            type = carriedType(li, elaborated.type(), ctx.kinds(), ctx.sums());
        }
        if (ctx.functions() != null && value instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local) {
            ctx.functions().names(li.binder().id(), local.id());
        }
        if (li.opens() != null) {
            checkOpens(li, type, ctx.symbols());
        }
        return new Bound(elaborated, type, env.binding(li.binder(), type, value));
    }

    /** The function {@code li} binds, where nothing but its uses says what it takes. */
    private static Core takingWhatItsUsesGive(Hir.LetIn li, Scope env, CheckContext ctx) {
        OneTypeForABinding functions = ctx.functions();
        List<Type> takes = functions == null ? null : functions.takes(li.binder().id());
        try {
            if (takes == null) {
                takes = inferFnParamTypes(li, env, ctx);
            }
            if (functions != null) {
                functions.standsTaking(li.binder(), takes);
            }
            return elaborateFunctionValueOfUnknownAnswer(li.value(), takes, env, ctx);
        } catch (CompileException refused) {
            OptionalInt arity = functionArity(li.value());
            if (!goingOn(ctx) || arity.isEmpty()) {
                throw refused;
            }
            if (takes == null) {
                takes = Collections.nCopies(arity.getAsInt(), Type.NEVER);
                functions.standsTaking(li.binder(), takes);
            }
            return new Core.Unreachable("", Type.fn(takes, Type.NEVER), ctx.lineage(), li.pos());
        }
    }

    /** Whether the body is being read for what its functions are given, past what it is refused for.
     *  What stands in place of what was refused is in no answer. */
    private static boolean goingOn(CheckContext ctx) {
        return ctx.functions() != null && ctx.functions().goingOn();
    }

    /** Says the function {@code read} reads is given {@code given}, where those are types
     *  ({@link OneTypeForABinding#givenTo}). */
    static void givenTo(Hir.Expr read, List<Type> given, CheckContext ctx) {
        if (goingOn(ctx) && closed(given) != null) {
            ctx.functions().givenTo(read, given);
        }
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
        Core built = elaborate(ic.construct(), env, ctx);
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
     * have decided it — so nothing in scope holds a type this could still change, and the
     * substitution stays inside this call. What remains open is in the result or in a function
     * parameter, and neither is in scope as a value.
     *
     * <p>What it produces is the bindings it always produced. Grouping them is a statement about
     * typing, not about what runs.
     */
    private static Core expansion(Hir.Expansion ex, Scope env, CheckContext ctx, Type expected) {
        Applied applied = arguments(ex, env, ctx);
        Substitution decided = applied.decided();
        Scope inner = applied.inner();
        Type declaredResult = declaredResult(ex);
        // The declaration is what an empty collection inside the body has to go on: at a call site
        // that expects nothing concrete, nothing else says what it holds. Pushed in only once this
        // application has settled it — before that it names variables, and a variable states no type.
        Type want = declaredResult != null && !decided.open(declaredResult)
                ? decided.zonk(declaredResult) : expected;
        // Everything the copy holds stands in this expansion, which is what a fork inside it needs
        // in order to say which copy it is — the call site is here and nowhere below.
        Core body = elaborate(ex.body(), inner.deciding(decided), ctx.inside(ex.application(), ex.callee(), ex.at()), want);
        Type type = body.type();
        if (declaredResult != null) {
            if (ex.handover() != null) {
                // A block the caller wrote and handed to a call, expanded where the callee applies
                // it. What it answers decides and is held to what that call's parameter declared,
                // and a block answering something else is the caller's error, said in the words of
                // the call they wrote.
                answered(ex.handover(), decided, declaredResult, ex.body(), body.type(), ctx);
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
        if (Type.mentions(type, x -> x instanceof Type.MetaVar)) {
            // The expansion is where its variables live and die. One leaving here would be a type
            // nothing below can read: neither what may be assigned to what, nor what to emit for it,
            // is a question about a variable one call left open.
            throw new IllegalStateException(
                    "an expansion answered with a type it had not decided: " + Type.show(type));
        }
        return applied.wrap(Core.standingAs(body, type), type, ex.pos());
    }

    /** What reading this application's arguments decided, and the scope its body is read in. */
    private record Applied(Substitution decided, List<AppliedArgument> arguments, Scope inner) {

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
     * The arguments of one application, read against the signature it instantiated.
     *
     * <p>The one place an application's arguments are typed. What the callee answers — a value, or a
     * function the caller binds and applies — decides what is done with the body afterwards and
     * nothing about the arguments, so the two readers of an expansion come through here rather than
     * each doing this again. That a helper answers a function is not a reason for its own parameters
     * to go unchecked.
     */
    private static Applied arguments(Hir.Expansion ex, Scope env, CheckContext ctx) {
        Substitution decided = new Substitution(ex.application(), env.decisions());
        List<AppliedArgument> arguments = new ArrayList<>();
        Scope inner = env;
        ValueName.Local function = settledByItsUses(ex, env, ctx);
        List<Type> takes = function == null ? null : ctx.functions().takes(function.id());
        for (Hir.Bound b : ex.bound()) {
            // A lambda bound rather than applied needs to be told what it takes — it is a block, and a
            // block is a value only where something says its parameter types. The declaration this
            // binding came from says them, and nothing else here does.
            Type says = b.value() instanceof Hir.Block && b.declaredType() != null
                    ? TypeOps.resolveParamType(b.declaredType()) : null;
            Core value = elaborate(b.value(), env, ctx, says instanceof Type.FnOf ? says : null);
            Type bindType = value.type();
            if (b.declaredType() != null) {
                Type declared = TypeOps.resolveParamType(b.declaredType());
                // The argument is held to everything the declaration states, whether or not the
                // callee's body ever reads it, and however many variables stand inside it.
                constrain(decided, declared, b.value(), value.type(), ctx.kinds(), ctx.sums(),
                        HelperInliner.isComposed(b.binder().name())
                                ? "argument " + (b.argument() + 1) + " of " + shown(ex)
                                : argument(ex, b.binder().name()));
                Type required = decided.zonk(declared);
                if (states(required)) {
                    bindType = carriedType(required, value.type(), ctx.kinds(), ctx.sums());
                }
            }
            if (takes != null) {
                bindType = carriedType(takes.get(arguments.size()), bindType, ctx.kinds(),
                        ctx.sums());
            }
            arguments.add(new AppliedArgument(CoreBinders.of(b.binder()), bindType,
                    Core.standingAs(value, bindType)));
            // What the argument was, under what it was written against. It is elaborated in the
            // caller's scope above, so that is where a reader below reads it: read under the
            // bindings this expansion makes instead, a name in it would be answered by whatever
            // the callee's body binds under that spelling.
            inner = inner.binding(b.binder(), bindType, b.value(), env.values());
        }
        if (function != null) {
            ctx.functions().applied(function, ex.application(),
                    arguments.stream().map(AppliedArgument::bindType).toList(), ctx.within());
        }
        givenFunctions(ex, decided, env, ctx);
        return new Applied(decided, List.copyOf(arguments), inner);
    }

    /** The binding of the function {@code ex} applies, where its uses say what it takes: a function
     *  a name reaches takes what its declaration says, and each use is held to that. */
    private static ValueName.Local settledByItsUses(Hir.Expansion ex, Scope env, CheckContext ctx) {
        return ctx.functions() == null
                || (ex.applies() != null && closed(takenBy(ex.applies(), env, ctx)) != null)
                ? null : OneTypeForABinding.appliedBy(ex);
    }

    /**
     * The functions this call was given, held to what the callee declared of them.
     *
     * <p>A name held here as a value is refused at every one of them, applied or not: it is the
     * caller's mistake in the caller's scope, and the one place that scope and the call are both
     * in hand is here. Read inside the callee's body it would be a value applied in code the
     * author did not write.
     *
     * <p>Otherwise only the ones no application in the callee reads ({@link Hir.Given#applied}).
     * Where one does, that application is an expansion like any other and carries what the callee
     * declared of the parameter, so the function is read there — in the one place the types this
     * application decided are in force. Where none does, there is no such place, and this is the
     * only reader that holds the signature and the argument at once.
     *
     * <p>The whole function type is read, parameters and result together. A signature says something
     * at each position — {@code (f: ('a) -> Bool, x: 'a)} relates the argument to what {@code f}
     * takes, {@code (f: (Int) -> 'a, x: 'a)} to what it answers — and reading one position would
     * carry one of them and drop the other.
     */
    private static void givenFunctions(Hir.Expansion ex, Substitution decided, Scope env,
                                       CheckContext ctx) {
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
            if (g.value() instanceof Hir.Var.Denoting v && inSight(v, env, ctx)) {
                read = elaborate(v, env, ctx).type();
                if (!(read instanceof Type.FnOf)) {
                    throw aValueWhereAFunctionIsTaken(g.handover(), v);
                }
                if (decided.zonk(declared) instanceof Type.FnOf handed) {
                    givenTo(v, handed.params(), ctx);
                }
            }
            Type is = g.arrivesAs() != null ? TypeOps.resolveParamType(g.arrivesAs()) : read;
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
                constrain(decided, declared, g.value(), arrives, ctx.kinds(), ctx.sums(),
                        argument(ex, "a function"));
                continue;
            }
            if (g.applied() || !inSight(g.value(), env, ctx)) {
                continue;   // a lambda the callee applies is read at that application
            }
            List<Type> takes = takes(declared, decided, g.value(), env, ctx);
            if (takes == null) {
                continue;   // nothing says what it takes, and its own body does not either
            }
            Core function = elaborateFunctionValueOfUnknownAnswer(g.value(), takes, env, ctx);
            constrain(decided, declared, g.value(), function.type(), ctx.kinds(), ctx.sums(),
                    argument(ex, "a function"));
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
    private static Type instantiated(Type declared, Hir.Expansion ex) {
        Map<String, Type> theirs = new HashMap<>();
        Type.mentions(declared, t -> {
            if (t instanceof Type.Var v) {
                theirs.computeIfAbsent(v.name(),
                        name -> new Type.MetaVar(ex.application(), "given " + name));
            }
            return false;   // a collector, not a test: every position is visited
        });
        return theirs.isEmpty() ? declared : TypeOps.substituteVars(declared, theirs);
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
    private static boolean settled(Type t) {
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
     * What to read a function this call was given at: what the signature settled, and for a position
     * it left open, what the lambda's own body says.
     *
     * <p>Reading it off the body is right here and nowhere else. This is a function the callee never
     * applies, so no application of it will ever settle what it takes — where one would, that
     * application is the reader and this is not asked at all. Null where a position is open and the
     * body does not say what stands there either, which is a function nothing in the program
     * describes.
     */
    private static List<Type> takes(Type.FnOf declared, Substitution decided, Hir.Expr function,
                                    Scope env, CheckContext ctx) {
        Type.FnOf want = decided.zonk(declared) instanceof Type.FnOf w ? w : declared;
        List<Type> takes = new ArrayList<>();
        for (int i = 0; i < want.params().size(); i++) {
            Type stated = want.params().get(i);
            if (settled(stated)) {
                takes.add(stated);
                continue;
            }
            if (!(function instanceof Hir.Block lambda) || i >= lambda.params().size()) {
                return null;
            }
            Type read = HelperParams.readFromBody(lambda.params().get(i), lambda.body(), env, ctx,
                    settled(want.result()) ? want.result() : null);
            if (read == null || !settled(read)) {
                return null;
            }
            takes.add(read);
        }
        return takes;
    }

    private static String argument(Hir.Expansion ex, String name) {
        return "`" + name + "` of `" + shown(ex) + "`";
    }

    /** The type the callee declares for its result, or null where it declares none. A union is one
     * type here as it is on a binding: the body is read against it and the call answers it. */
    private static Type declaredResult(Hir.Expansion ex) {
        return ex.declaredReturn() == null ? null : TypeOps.successType(ex.declaredReturn());
    }

    /**
     * What a block handed over answered, read against what the parameter it was handed to declared
     * it to answer: a variable the declaration leaves open is decided by it, and everything the
     * declaration states it is held to.
     */
    private static void answered(Hir.FunctionHandover handover, Substitution decided,
                                 Type declared, Hir.Expr body, Type actual, CheckContext ctx) {
        if (decided.decide(declared, actual, ctx.kinds(), ctx.sums()) instanceof Fit.Disagrees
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
    private static Type asDeclared(Type t) {
        return t instanceof Type.MetaVar open ? new Type.Var(open.spelling(), false)
                : Type.mapChildren(t, Elaborator::asDeclared);
    }

    /** A name {@code handover}'s call was given in place of a function, which here is a value. */
    static CompileException aValueWhereAFunctionIsTaken(Hir.FunctionHandover handover,
                                                        Hir.Var.Denoting value) {
        return CompileException.of(Diagnostic.at(value.pos())
                .say(new HelperMessage.AValueWhereAFunctionIsTaken(handover.parameter(),
                        handover.call(), value.name()))
                .build());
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

    /** A value that is a function, whatever it was written as. One applied where it is bound is
     * expanded there and never reaches this; what does is one that escaped, and it becomes a
     * first-class {@code Fn} at the parameter types the context or its applications give. */
    public static boolean isFunctionSelection(Hir.Expr e) {
        return producesFunction(e);
    }


    /** Infers a let-bound function's parameter types from how the body applies it: every
     * {@code f(args)} in the body must be at types one of them takes (spec §blocks). A function that
     * is never applied cannot have its type inferred. */
    static List<Type> inferFnParamTypes(Hir.LetIn li, Scope env, CheckContext ctx) {
        Hir.Binder binder = li.binder();
        Hir.Expr body = li.body();
        List<List<Type>> uses = new ArrayList<>();
        collectApplications(binder, body, env, ctx, uses, new HashSet<>());
        if (uses.isEmpty()) {
            // What rests on a name that denotes nothing is not known to apply nothing.
            Hir.Var.Unanswered nothing = HelperInliner.theFirstUnansweredIn(li);
            if (nothing != null) {
                throw new Unanswerable(nothing.pos());
            }
        }
        if (uses.isEmpty() && HelperInliner.isComposed(binder.name())) {
            throw CompileException.of(Diagnostic.at(binder.pos())
                    .say(new NameMessage.NothingSaysWhatThisFunctionTakes()).build());
        }
        if (uses.isEmpty()) {
            throw CompileException.of(Diagnostic.at(body.pos())
                    .say(new HelperMessage.TheFunctionsTypeCannotBeRead(binder.name()))
                    .build());
        }
        return OneTypeForABinding.covering(binder.name(), uses, i -> body.pos(), ctx.kinds(),
                ctx.sums());
    }

    /**
     * Collects the argument-type lists of every application {@code name(args)} in {@code e} that this
     * scope can read.
     *
     * <p>{@code inner} names what a binder below this point has introduced — a lambda's parameters, a
     * {@code let}, a {@code match} arm's binding. An application whose arguments reach one of those is
     * not in this scope and says nothing about the parameter types here, which is exactly where a
     * combinator's own expansion puts the application. It is skipped rather than typed: typing it
     * would report a name that is bound, only not here, and the report would name what the expansion
     * renamed it to.
     *
     * <p>Every other application is typed against {@code env}, so a mistake inside its arguments is
     * still reported as the mistake it is.
     */
    static void collectApplications(Hir.Binder binder, Hir.Expr e, Scope env,
                                            CheckContext ctx, List<List<Type>> out,
                                            Set<BindingId> inner) {
        // Handed to something that declares what it takes. A call a representation keeps standing
        // holds the application inside itself, so a function passed to one is applied nowhere this
        // walk can see — but the declaration says the parameter types as plainly as an application
        // would, and it says them at the position the function was given to.
        if (e instanceof Hir.Apply call) {
            handedOver(binder, call, env, ctx, out);
        }
        if (e instanceof Hir.Apply call && call.answered() != null
                && call.answered().denotes() instanceof ValueName.Local applied
                && applied.id().equals(binder.id())
                && call.args().stream().noneMatch(a -> reaches(a, inner))) {
            List<Type> argTypes = new ArrayList<>();
            for (Hir.Expr a : call.args()) {
                argTypes.add(typeOf(a, env, ctx));
            }
            out.add(argTypes);
        }
        switch (e) {
            case Hir.Block b -> {
                List<BindingId> added = b.params().stream().map(Hir.Binder::id).toList();
                added.forEach(inner::add);
                collectApplications(binder, b.body(), env, ctx, out, inner);
                added.forEach(inner::remove);
            }
            case Hir.LetIn li -> {
                collectApplications(binder, li.value(), env, ctx, out, inner);
                BindingId added = li.binder().id();
                inner.add(added);
                collectApplications(binder, li.body(), env, ctx, out, inner);
                inner.remove(added);
                // A name given to this function is this function: what the second name is used for is
                // what the first one is used for. Followed rather than left to the applications alone,
                // because an alias may be the only thing that is ever applied or handed over.
                if (isRead(binder, li.value())) {
                    collectApplications(li.binder(), li.body(), env, ctx, out, inner);
                }
            }
            case Hir.IfConstructed ic -> {
                collectApplications(binder, ic.construct(), env, ctx, out, inner);
                BindingId added = ic.binder().id();
                inner.add(added);
                collectApplications(binder, ic.then(), env, ctx, out, inner);
                inner.remove(added);
                for (Hir.ElseArm arm : ic.els()) {
                    collectApplications(binder, arm.body(), env, ctx, out, inner);
                }
            }
            case Hir.Match m -> {
                collectApplications(binder, m.scrutinee(), env, ctx, out, inner);
                for (Hir.Case c : m.cases()) {
                    if (c.binding() == null) {
                        collectApplications(binder, c.body(), env, ctx, out, inner);
                        continue;
                    }
                    BindingId added = c.binding().id();
                    inner.add(added);
                    collectApplications(binder, c.body(), env, ctx, out, inner);
                    inner.remove(added);
                }
            }
            // A call written out: what the callee declared of a function it was given says what that
            // function takes, and what the callee's body binds is in force over that body alone.
            case Hir.Expansion ex -> {
                ex.bound().forEach(b ->
                        collectApplications(binder, b.value(), env, ctx, out, inner));
                ValueName.Local applied = OneTypeForABinding.appliedBy(ex);
                if (applied != null && applied.id().equals(binder.id())
                        && ex.bound().stream().noneMatch(b -> reaches(b.value(), inner))) {
                    out.add(ex.bound().stream().map(b -> typeOf(b.value(), env, ctx)).toList());
                }
                for (Hir.Given g : ex.given()) {
                    if (isRead(binder, g.value()) && g.declaredType() != null
                            && TypeOps.resolveParamType(g.declaredType()) instanceof Type.FnOf takes
                            && closed(takes.params()) != null) {
                        out.add(takes.params());
                    }
                }
                List<BindingId> added = ex.bound().stream().map(b -> b.binder().id()).toList();
                inner.addAll(added);
                collectApplications(binder, ex.body(), env, ctx, out, inner);
                added.forEach(inner::remove);
            }
            default -> TypeChecker.forEachChild(e,
                    sub -> collectApplications(binder, sub, env, ctx, out, inner));
        }
    }

    /** Whether {@code e} is a read of what {@code binder} binds. */
    private static boolean isRead(Hir.Binder binder, Hir.Expr e) {
        return e instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local
                && local.id().equals(binder.id());
    }

    /**
     * What {@code call} says the parameter types are, where {@code binder} is the function it was
     * given at a position declared to take one.
     *
     * <p>The declaration is polymorphic, so what it says depends on the call: {@code List.filter}
     * takes {@code ('a) -> Bool} and the list beside it decides {@code 'a}. The other arguments are
     * read first for that reason, and one that cannot be read yet leaves this call saying nothing —
     * another use, or the author's annotation, answers instead.
     */
    private static void handedOver(Hir.Binder binder, Hir.Apply call, Scope env, CheckContext ctx,
                                   List<List<Type>> out) {
        Type.FnOf callee = call.answered() == null ? null : declaredOf(call.answered(), env, ctx);
        if (callee == null || callee.params().size() != call.args().size()) {
            return;
        }
        for (int i = 0; i < call.args().size(); i++) {
            if (!isRead(binder, call.args().get(i))
                    || !(callee.params().get(i) instanceof Type.FnOf declared)) {
                continue;
            }
            Map<String, Type> bind;
            try {
                // The same settling the call itself does — this walk is reading that call's own
                // question one position early, and an answer that differed from the one the call
                // reaches would be a parameter type nothing later agrees with.
                bind = SignatureApplication.settledByValues(callee.params(), callee.result(), null,
                        j -> typeOf(call.args().get(j), env, ctx), ctx.kinds(), ctx.sums());
            } catch (CompileException _) {
                return;   // this call decides nothing here; what is wrong with it is reported there
            }
            Type.FnOf decided = (Type.FnOf) TypeOps.substitute(declared, bind);
            if (decided.params().stream().allMatch(Elaborator::settled)) {
                out.add(decided.params());
            }
        }
    }

    /** What a call left standing is declared as: an operation this representation keeps, or a
     *  recursion, which the scope holds under the name it is reached by. */
    private static Type.FnOf declaredOf(Hir.Var.Denoting callee, Scope env, CheckContext ctx) {
        CompleteSignature kept = ctx.preserved().signatureOf(callee.denotes());
        return kept != null ? new Type.FnOf(kept.params(), kept.result())
                : env.of(callee.denotes(), callee.reaches()) instanceof Type.FnOf held ? held : null;
    }

    /**
     * Whether {@code e} reads a binding a binder below the inference point introduced. A binder
     * inside {@code e} introduces another binding, so nothing has to be taken off the set for what it
     * covers: how either happens to be spelled decides nothing.
     */
    private static boolean reaches(Hir.Expr e, Set<BindingId> inner) {
        if (inner.isEmpty()) {
            return false;
        }
        ValueName denotes = switch (e) {
            case Hir.Var.Denoting v -> v.denotes();
            case Hir.Apply c when c.answered() != null -> c.answered().denotes();
            default -> null;
        };
        if (denotes instanceof ValueName.Local local && inner.contains(local.id())) {
            return true;
        }
        return switch (e) {
            case Hir.Block b -> reaches(b.body(), inner);
            case Hir.LetIn li -> reaches(li.value(), inner) || reaches(li.body(), inner);
            case Hir.IfConstructed ic -> reaches(ic.construct(), inner)
                    || reaches(ic.then(), inner)
                    || ic.els().stream().anyMatch(arm -> reaches(arm.body(), inner));
            case Hir.Match m -> {
                if (reaches(m.scrutinee(), inner)) {
                    yield true;
                }
                for (Hir.Case c : m.cases()) {
                    if (reaches(c.body(), inner)) {
                        yield true;
                    }
                }
                yield false;
            }
            default -> {
                boolean[] found = {false};
                TypeChecker.forEachChild(e, sub -> found[0] |= reaches(sub, inner));
                yield found[0];
            }
        };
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

    /** The one reading of a function value, {@code result} being what the body is expected to
     *  answer or null where nothing says. Reached only through the two above, so that a function
     *  type known whole is never taken apart on the way. */
    private static Core functionValue(Hir.Expr value, List<Type> paramTypes, Type result,
                                      Scope env, CheckContext ctx) {
        Type answers = settledAnswer(result);
        return switch (value) {
            case Hir.Block b -> {
                if (b.params().size() != paramTypes.size()) {
                    throw CompileException.of(Diagnostic.at(b.pos())
                            .say(new HelperMessage.TheLambdaIsAppliedWithAnotherNumberOfArguments(
                                    String.valueOf(b.params().size()),
                                    String.valueOf(paramTypes.size())))
                            .build());
                }
                Scope inner = env;
                for (int i = 0; i < paramTypes.size(); i++) {
                    inner = inner.with(b.params().get(i), paramTypes.get(i));
                }
                Core body = elaborate(b.body(), inner, ctx, answers);
                // A case is answered as the sum the function is written to answer, as it is where a
                // binding is written at one.
                if (answers != null
                        && TypeOps.assignable(body.type(), answers, ctx.kinds(), ctx.sums())) {
                    body = Core.standingAs(body, answers);
                }
                yield new Core.Block(CoreBinders.all(b.params()), paramTypes, body, b.pos());
            }
            case Hir.If iff -> {
                Core cond = requireTyped(iff.cond(), Type.BOOL, env, ctx, "if condition");
                Core then = functionValue(iff.then(), paramTypes, result, env, ctx);
                Core els = functionValue(iff.els(), paramTypes, result, env, ctx);
                Type t = then.type();
                Type f = els.type();
                if (!t.equals(f)) {
                    throw CompileException.of(Diagnostic.at(iff.pos(), 2)
                            .say(new HelperMessage.TheBranchesAnswerDifferentFunctionTypes(
                                    Type.show(t), Type.show(f)))
                            .build());
                }
                yield new Core.If(cond, then, els,
                        new Core.ForkPlace(ctx.occurrenceOf(iff.origin()), ctx.within()), t,
                        iff.pos());
            }
            // a helper that answers a function: `adder(5)` expands to the lambda under the bindings
            // its arguments became, and what those captured is what the lambda closes over
            case Hir.Expansion ex -> {
                Applied applied = arguments(ex, env, ctx);
                // Everything the copy holds stands in this expansion, here as in {@link #expansion}.
                // What it is declared to answer is what it is read as, whatever is asked of it here.
                Type.FnOf declared = declaredFunction(ex);
                Core body = functionValue(ex.body(),
                        declared == null ? paramTypes : declared.params(),
                        declared == null ? result : declared.result(), applied.inner(),
                        ctx.inside(ex.application(), ex.callee(), ex.at()));
                yield applied.wrap(body, body.type(), ex.pos());
            }
            case Hir.LetIn li -> {
                // a capture binding around the function (e.g. `let $n = 5 in (x) -> x + $n`), brought
                // into force as any binding is: written `let s: S = A { ... }`, `s` is the sum
                Bound bound = bound(li, env, ctx);
                Core body = functionValue(li.body(), paramTypes, result, bound.inner(), ctx);
                yield new Core.LetIn(CoreBinders.of(li.binder()), bound.type(),
                        Core.standingAs(bound.value(), bound.type()), body, body.type(), li.pos());
            }
            default -> elaborate(value, env, ctx);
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
                    ? null : closed(takenBy(block.named(), env, ctx));
            case Hir.If iff -> {
                List<Type> then = declaredTakes(iff.then(), env, ctx);
                yield then != null && then.equals(declaredTakes(iff.els(), env, ctx)) ? then : null;
            }
            case Hir.LetIn li -> declaredTakes(li.body(), env, ctx);
            case Hir.Expansion ex -> declaredFunction(ex) instanceof Type.FnOf declared
                    ? declared.params() : declaredTakes(ex.body(), env, ctx);
            default -> null;
        };
    }

    /** The function type {@code ex} is declared to answer, or null where it declares none or
     *  leaves one of its positions open. */
    private static Type.FnOf declaredFunction(Hir.Expansion ex) {
        return settledFunction(declaredResult(ex));
    }

    private static Type.FnOf settledFunction(Type type) {
        return (type instanceof Type.FnOf fn && settled(fn)) ? fn : null;
    }

    /** What {@code named} takes, asked of what stands for that kind of function here: a binding
     *  holds its own type, a behavior is typed by the requirements the body is checked under, and
     *  every other declaration wrote its parameters. */
    private static List<Type> takenBy(Hir.NamedFunction named, Scope env, CheckContext ctx) {
        return switch (named.target()) {
            case ValueName.Local local -> {
                if (env.typeOf(local.id()) instanceof Type.FnOf fn) {
                    yield fn.params();
                }
                ValueName.Behavior injected = ctx.dependencyOf(local.id());
                yield injected == null ? null : behaviorTakes(injected, ctx);
            }
            case ValueName.Behavior behavior -> behaviorTakes(behavior, ctx);
            default -> named.declaredTakes();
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
        requireType(e, typeOf(e, env, ctx), expected, ctx.kinds(), ctx.sums(), what);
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
     * Reads {@code actual} against {@code declared} for this application: records what it says about
     * the variables {@code declared} carries, and holds it to everything {@code declared} states.
     *
     * <p>A variable is a hole, not a licence. {@code List<'a>} says the value is a list and leaves
     * what it holds open; {@code Map<String, 'a>} says it is a map with String keys. So an argument
     * is held to the constructors, the arities and the ground positions of a declared type however
     * many variables stand inside it — and only the positions a variable stands at are free.
     *
     * <p>A variable takes the first type it is read at, and every later reading must agree. The
     * empty-collection bottom is the one exception, in both directions: it settles nothing, so a
     * variable standing at the bottom is widened by a later concrete reading and a bottom reading
     * leaves a concrete one alone (ADR-0028). That is what lets an empty seed take its element type
     * from the argument that decided it rather than from itself.
     *
     * <p>A disagreement is the caller's error and is reported here rather than swallowed on the
     * grounds that another pass would report it too: what {@link Substitution} holds is the whole
     * signature at once, so it is the only reader that can see two positions of one variable
     * disagree. Reported here rather than inside it because this is what still has {@code operand}.
     */
    static void constrain(Substitution decided, Type declared, Hir.Expr operand, Type actual,
                          DeclarationKinds kinds, SumCases sums, String what) {
        decide(decided, declared, operand, actual, kinds, sums, what);
        hold(decided, declared, operand, actual, kinds, sums, what);
    }

    /** What {@code actual} says about the variables {@code declared} carries, refusing a variable
     * this application has already read at a type that does not go with this one. */
    static void decide(Substitution decided, Type declared, Hir.Expr operand, Type actual,
                       DeclarationKinds kinds, SumCases sums, String what) {
        if (decided.decide(declared, actual, kinds, sums) instanceof Fit.Disagrees d) {
            throw CompileException.of(Diagnostic
                            .at(operand.reportedAt())
                            .diff(Type.show(d.actual(), d.expected()), Type.show(d.expected(), d.actual()))
                            .say(new TypeMessage.ItExpectedOneTypeAndGotAnother(what,
                                    Type.show(d.expected(), d.actual()),
                                    Type.show(d.actual(), d.expected()))).build());
        }
    }

    /** {@code actual} held to what {@code declared} states, recording nothing about its variables. */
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
    private static Hir.Expr answering(Hir.Expr body) {
        return body instanceof Hir.LetIn li ? answering(li.body()) : body;
    }

}
