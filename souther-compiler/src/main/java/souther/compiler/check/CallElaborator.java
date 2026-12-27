package souther.compiler.check;

import souther.compiler.stdlib.Stdlib;
import souther.compiler.ast.Hir;
import souther.compiler.core.CompleteSignature;
import souther.compiler.core.Core;
import souther.compiler.core.Kernel;
import souther.compiler.core.KernelSignature;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.DiagnosticPlace;
import souther.compiler.diag.Region;
import souther.compiler.diag.msg.DeclarationMessage;
import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.msg.NameMessage;
import souther.compiler.diag.msg.BehaviorMessage;
import souther.compiler.diag.msg.Reported;
import souther.compiler.diag.msg.TypeMessage;
import souther.compiler.diag.Localizable;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ReachName;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;
import net.unit8.notation199x.pattern.PatternParser;
import net.unit8.notation199x.pattern.PatternRead;
import souther.temporal.TemporalForms;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Typing a call: a builtin, a helper, an injected behavior, or a data construction. Resolves the
 * argument types, binds any type variables the callee declares, and picks the result from them.
 */
public final class CallElaborator {

    private CallElaborator() {}

    /** Where the element whose order is required sits in a kernel's result. */
    private enum OrderedElement { OF_THE_LIST, OF_THE_OPTION }

    /**
     * The kernels whose element must be an ordered value, and where in the result to find it.
     *
     * <p>Souther has no type classes, so "the element is ordered" is not something a signature can
     * say (ADR-0053). The declaration states the shape and this states the rest, keyed by the kernel
     * it constrains — which is what {@code sort} has always done, written out by hand.
     */
    private static final Map<Kernel, OrderedElement> ORDERED_ELEMENT = Map.of(
            Kernel.LIST_SORT, OrderedElement.OF_THE_LIST,
            Kernel.LIST_MAX, OrderedElement.OF_THE_OPTION,
            Kernel.LIST_MIN, OrderedElement.OF_THE_OPTION);

    /**
     * Refuses an element with no natural order, and answers the element that was checked against —
     * null where this kernel places no such constraint. An ordered primitive has one, and so does a
     * newtype over one — it carries its ordering as {@code Comparable}. A product data does not and
     * would throw at run time, so it is refused here. The empty-list literal (element {@code
     * Nothing}) is fine: it sorts to itself and its max is {@code None}.
     */
    private static OrderingRequirement requiresOrdering(Kernel kernel, Hir.Apply call,
                                                        Type result, CheckContext ctx) {
        OrderedElement where = ORDERED_ELEMENT.get(kernel);
        if (where == null) {
            return null;
        }
        boolean inOption = where == OrderedElement.OF_THE_OPTION;
        Type element = switch (result) {
            case Type.OptionOf o when inOption -> o.element();
            case Type.ListOf l when !inOption -> l.element();
            default -> null;
        };
        if (element == null) {
            return null;
        }
        if (element instanceof Type.Nothing) {
            return OrderingRequirement.overNothingToOrder(element);
        }
        Ordering how = Ordering.of(element, ctx.declarations());
        if (how != null) {
            return OrderingRequirement.orderedBy(element, how);
        }
        String name = call.written().substring(call.written().indexOf('.') + 1);
        throw needsOrdered(call.pos(), name, element,
                name + " needs a list of ordered values (Int, String, Decimal, Date, Time, DateTime, Instant, a"
                        + " newtype over one of these, or an enumeration), but the element is "
                        + element + " — use its ordered field instead (e.g. map to it first)");
    }

    /**
     * Refuses a sort key with no natural order, and answers what it was checked against — null
     * where this kernel is not {@code sortBy}. The constraint is on what the key answers, not on
     * what the list holds, so it reads the binding the key's declared result took rather than the
     * call's result.
     */
    private static OrderingRequirement requiresOrderedKey(Kernel kernel, Hir.Apply call,
                                                          Type.FnOf declaredKey,
                                                          Map<String, Type> bindings,
                                                          CheckContext ctx) {
        if (kernel != Kernel.LIST_SORT_BY) {
            return null;
        }
        Type answered = TypeOps.substitute(declaredKey.result(), bindings);
        if (BottomInfer.isBottom(answered) || answered instanceof Type.Var) {
            return OrderingRequirement.overNothingToOrder(answered);
        }
        Ordering how = Ordering.of(answered, ctx.declarations());
        if (how != null) {
            return OrderingRequirement.orderedBy(answered, how);
        }
        throw CompileException.of(Diagnostic
                        .at(call.pos())
                        .hint(new TypeMessage.MapToAnOrderedFieldFirst()).say(new TypeMessage.TheKeyMustBeAnOrderedValue(call.written(), Type.show(answered))).build());
    }

    /**
     * What an ordering requirement was checked against and what orders it, which the check settles
     * in the step that admits the subject: an admitted subject is one that has an order, and that
     * answer is the one kept.
     *
     * @param ordering empty where the subject stands for no value to order yet
     */
    private record OrderingRequirement(Type subject, Optional<Core.OrderingBasis> ordering) {

        static OrderingRequirement orderedBy(Type subject, Ordering how) {
            return new OrderingRequirement(subject,
                    Optional.of(new Core.OrderingBasis(how.basis())));
        }

        static OrderingRequirement overNothingToOrder(Type subject) {
            return new OrderingRequirement(subject, Optional.empty());
        }
    }

    /**
     * A library name written where a value goes, or null where the name is not a library value.
     *
     * <p>A declaration with no parameter list is a value ([#fn-declaration]), and the library's are
     * the two empty collections. Their type comes from the context the way {@code []}'s does: the
     * expected type pins what the declaration left open, and what it does not pin is the bottom that
     * a later position fixes (ADR-0028).
     *
     * <p>The Core is the one the application spelling produced, so nothing downstream of here tells
     * the two apart — which is what keeps a growing fold's seed the seed it was.
     */
    static Core libraryValue(Hir.Var.Denoting v, CheckContext ctx, Type expected) {
        // An operation of the library. The namespace applied is a construction and not a value the
        // library declares, so it takes none of the paths below.
        if (!(v.denotes() instanceof ValueName.Stdlib.Operation lib)) {
            return null;
        }
        Stdlib.Entry entry = ctx.symbols().library().entry(lib);
        if (entry == null || !entry.declaration().params().isEmpty()) {
            return null;
        }
        Type declared = entry.signature().result();
        Map<String, Type> bindings = new HashMap<>();
        BottomInfer.pinResultTypeVars(declared, expected, bindings, ctx.kinds(), ctx.sums());
        // A name written where a value goes, and no call written anywhere: reading a value's name
        // is running its body, so the call is this compiler's and there is none to send anybody to.
        //
        // A kernel read this way is an application of it taking nothing, which is a settlement and
        // not the absence of one.
        Core.Reached reached = reached(new ReachName.OfLibrary(lib), ctx);
        Core.CallSettlement settlement = reached instanceof Core.Reached.OfKernel
                ? new Core.CallSettlement.AtKernel(List.of(), Core.KernelFact.None.INSTANCE)
                : Core.CallSettlement.None.INSTANCE;
        return new Core.Call(reached, List.of(), ConstructOccurrence.unwritten(), settlement,
                TypeOps.toBottom(TypeOps.substitute(declared, bindings)), v.pos());
    }

    /**
     * What a call to a name applies, as this compiler has settled it: the name the module reaches
     * the callee by, what that name denotes, and — where the declaration behind it is a kernel of
     * the standard library — which kernel that is.
     *
     * <p>The one place a {@link Core.Reached} is built. Two things reach it — an application, and a
     * library value written on its own — and each of them asking the library whether what it reached
     * is a kernel would be one rule kept in as many places as there are callers, which is how one of
     * them comes to be the one that forgets. {@code Core.Call} takes what is applied and no longer
     * takes a name, so there is no way past here to a call target built out of a spelling.
     *
     * <p>Asked of what the name denotes rather than of how it renders. Whether an operation is a
     * kernel is a property of the declaration the resolver picked, and the two are one string apart
     * only for as long as they happen to be.
     */
    private static Core.Reached reached(ReachName.Declaration name, CheckContext ctx) {
        if (name instanceof ReachName.OfLibrary library) {
            Stdlib.Intrinsic kernel = ctx.symbols().library().intrinsicOf(library.denotes());
            if (kernel != null) {
                return new Core.Reached.OfKernel(library, kernel.kernel());
            }
        }
        return new Core.Reached.OfDeclaration(name);
    }

    static Core elaborateCall(Hir.Apply call, Scope env, CheckContext ctx,
                                      Type expected) {
        if (call.function() instanceof Hir.Var.Unanswered) {
            // reported where the name was written; this definition has no meaning to work out
            throw new Unanswerable(call.pos());
        }
        // What this applies, as the name that names it — null where what is applied is not a name,
        // which the typing below refuses where it reads the callee.
        Hir.Var.Denoting callee = call.answered();
        // A call this representation said it keeps standing, asked before anything tries to expand or
        // resolve it: what it names is settled, and the only question left is its signature. Asked of
        // the representation and not of the operation — whether anything downstream has a rule about
        // it is not this walk's business, and a kept call with no rule types like any other.
        CompleteSignature kept = callee == null
                ? null : ctx.preserved().signatureOf(callee.denotes());
        if (kept != null) {
            return preservedCall(call, kept, env, ctx, expected);
        }
        if (callee != null && ValueName.Builtin.SOME.equals(callee.denotes())) {
            return present(call, env, ctx, expected);
        }
        CallArgs ca = new CallArgs(call.args(), env, ctx);
        // A temporal written out is a value, not an application: which it is was settled when the
        // callee was resolved, and it becomes a value of its own here so that nothing downstream is
        // left asking a call whether it is one. Three readers were asking, each off a different
        // thing in reach — the spelling, the answered type, the shape of the argument — and each was
        // right only about programs that name none of the four temporals themselves. Asked of what
        // the name denotes, which is what the library says about itself.
        if (callee != null && callee.denotes() instanceof ValueName.Stdlib library
                && library.constructs() instanceof Type.Prim kind) {
            return temporalLiteral(call, kind, ca);
        }
        TypedCall typed = typeOfCall(ca, call, env, ctx, expected);
        Type result = typed.type();
        // applying something this body binds is a different operation from calling something
        // declared elsewhere, and it is the only one that carries a binding into the emitted tree
        if (callee != null && callee.denotes() instanceof ValueName.Local local
                && env.typeOf(local.id()) instanceof Type.FnOf) {
            // The binding's own name, as every other read of one is built with. What the author
            // applied is the application's answer and not this read's: where a lowering bound what
            // was applied, the two are a field read and the name it was bound to.
            return new Core.Apply(
                    new Core.Read(local.name(), local.id(), env.typeOf(local.id()), call.pos()),
                    typed.args(), result, call.pos());
        }
        // Typing the call above refuses what is not a name outright, so what is left here names a
        // declaration and says which one and how this module reaches it.
        //
        // A trailing parameter an implementation takes its `depends on` as is written as a binding
        // and reaches the behavior the clause named: the call is to that behavior, and everything
        // below asks what a call reaches rather than which parameter carried it here.
        //
        // Which makes it a different reference, and it is worked out as one. The parameter's is a
        // reference to a binding, so keeping it beside the behavior would be a route to one thing
        // paired with a denotation of another — the pairing `ReachName` holds both halves to
        // prevent. What this module reaches the behavior by is asked of the behavior.
        ValueName dependency = callee.denotes() instanceof ValueName.Local local
                ? ctx.dependencyOf(local.id()) : null;
        ReachName reaches = dependency == null
                ? callee.reachedAs()
                : ReachName.of(dependency, callee.name(), ctx.symbols().module());
        if (!(reaches instanceof ReachName.Declaration declaration)) {
            // The typing above refused what is not a name, and a binding applied became an apply
            // rather than a call. So what is left reaches a declaration, and one that does not is
            // this compiler having built a call for something no method stands behind.
            throw new IllegalStateException("`" + call.written() + "` was elaborated as a call and"
                    + " reaches " + reaches + ", which no method is emitted for");
        }
        return new Core.Call(reached(declaration, ctx), typed.args(), wroteIt(call, ctx),
                typed.settlement(), result, call.pos());
    }

    /**
     * {@code Some(e)}: the optional holding what {@code e} comes to.
     *
     * <p>A value built where it is written, as a tuple is, and no call: the node is the one a value
     * given to a {@code ?} field is wrapped in. What is expected of the optional is expected of what
     * it holds, so a case is held as the sum the position asks for; where the position asks for
     * nothing, or for something this is not, it is an optional of what it holds and the position
     * reports the difference.
     */
    private static Core present(Hir.Apply call, Scope env, CheckContext ctx, Type expected) {
        arity(call, 1);
        Type want = expected instanceof Type.OptionOf optional ? optional.element() : null;
        Core held = Elaborator.elaborate(call.args().getFirst(), env, ctx, want);
        return want != null && TypeOps.assignable(held.type(), want, ctx.kinds(), ctx.sums())
                ? new Core.OptionSome(Core.standingAs(held, want), expected, call.pos())
                : new Core.OptionSome(held, Type.option(held.type()), call.pos());
    }

    /**
     * Which call of the model this is, in the copy of the body being elaborated.
     *
     * <p>Read off what the application says it is here for, which is the one answer to that: a call
     * an author wrote is a construct their text counted, and it is that construct in every copy an
     * expansion makes of the body around it. Minted here instead, two copies of one call would be
     * two calls of the model.
     *
     * <p>Nothing for an application no author wrote. A composed call, an eta-expansion and a
     * derived one are this compiler's, so there is no call for a reader to be sent to — and a
     * construct invented for one would point at something nobody can edit.
     */
    private static ConstructOccurrence wroteIt(Hir.Apply call, CheckContext ctx) {
        return call.application() instanceof ApplicationOrigin.Written(SourceConstructOrigin wrote)
                ? ctx.occurrenceOf(wrote) : ConstructOccurrence.unwritten();
    }

    /**
     * A kept call, typed by applying the signature it was declared with.
     *
     * <p>The same application a recursive helper's call goes through: a declaration that is not
     * expanded is typed from what it declares, and its type variables are settled by the arguments it
     * was given. What differs is only that this one is a node of its own, so a reader that has no
     * business with a call left standing meets it as itself rather than as an ordinary call it might
     * try to emit.
     *
     * <p>What is applied comes from {@code kept} and is not taken from the call a second time. The
     * signature was looked up under what the callee denotes, and it says which operation it is the
     * signature of, so the two cannot come apart.
     */
    private static Core preservedCall(Hir.Apply call, CompleteSignature kept, Scope env,
                                      CheckContext ctx, Type expected) {
        List<Type> params = kept.params();
        CallArgs ca = new CallArgs(call.args(), env, ctx);
        if (call.args().size() != params.size()) {
            arity(call, params.size());
        }
        Map<String, Type> bind = SignatureApplication.settledByValues(
                params, kept.result(), expected, i -> ca.type(i, params.get(i)), ctx.kinds(),
                ctx.sums());
        requireValueArgs(call, params, ca, bind);
        for (int i = 0; i < params.size(); i++) {
            if (params.get(i) instanceof Type.FnOf declared) {
                Type.FnOf at = (Type.FnOf) TypeOps.substitute(declared, bind);
                Type answered = ca.block(i, call.written(), at);
                // What the function answers settles the rest: this is an application of a declared
                // signature and nothing more. The fold rule that reads a step's result as an
                // accumulator to grow is one operation's meaning, and an operation kept standing is
                // kept because its meaning belongs to whoever reads it, not to this.
                //
                // Refused here rather than inside the walk, and by the sentence a value argument is
                // refused by: both kinds of argument are one rule, and this is the reader that
                // still has the argument to point at.
                if (TypeOps.unify(declared.result(), answered, bind, ctx.kinds(), ctx.sums())
                        instanceof Fit.Disagrees d) {
                    throw Elaborator.doesNotFit(call.args().get(i), d.actual(), d.expected(),
                            argument(i, call));
                }
            }
        }
        // Every argument stands as what the signature settled it to be taken as, which is known once
        // every argument has been read.
        Applied applied = new Applied(new Type.FnOf(params, kept.result()), bind);
        List<Core> placed = materialized(call, applied, null, ca);
        // The operation as the signature that just typed this call says it: what was applied and
        // what it takes are one answer, and asking anything a second time for the name would be
        // reaching for a declaration this already has in hand.
        // Which application of which source this is, taken from the node the source was read into.
        // Worked out here instead, it would be a second answer to a question the frontend settled.
        // Both answers carried and neither decided here. Which occurrence of the operation's name
        // this applies is the callee's, and why the application is here is the application's — and
        // a call kept for a reader to quote is not always one an author wrote, a library operation
        // used as a value being expanded into a block whose application is kept the same way.
        return asTheMapItIs(new Core.PreservedCall(kept.declaring(), placed,
                new Core.KeptCallPlace(call.answered().origin(), call.application(),
                        ctx.lineage()),
                settledWhereKept(call, env, ctx), applied.result(), call.pos()), ctx);
    }

    private static final ValueName FLAT_MAP = ValueName.Stdlib.operation("List", "flatMap");
    private static final ValueName MAP = ValueName.Stdlib.operation("List", "map");

    /**
     * {@code call}, or the map it is where it puts end to end the lists its closure writes and the
     * closure writes a list of one element in every case: {@code List.flatMap(x -> [f(x)], xs)}
     * answers {@code List.map(x -> f(x), xs)}, one element for each, and is kept as it so that a
     * reader of a map reads it whichever way it was written.
     *
     * <p>Only a closure written there with the one element in every case. One written under a
     * choice ({@code if keep(x) then [x] else []}) answers none for some elements, and a closure
     * named elsewhere says nothing here of what it writes. A kept call reaches no emitter, so what
     * runs is what was written.
     */
    private static Core.PreservedCall asTheMapItIs(Core.PreservedCall call, CheckContext ctx) {
        // What a closure answers does not turn on the type it stands as, and the map is kept with
        // the type the call answers, which is the one the flatMap was given.
        if (!call.declared().operation().equals(FLAT_MAP) || call.args().size() != 2
                || !(Core.withoutStanding(call.args().getFirst()) instanceof Core.Block step)
                || !(Core.withoutStanding(step.body()) instanceof Core.ListLit written)
                || written.elements().size() != 1) {
            return call;
        }
        CompleteSignature map = ctx.preserved().signatureOf(MAP);
        if (map == null) {
            return call;
        }
        Core.Block each = new Core.Block(step.params(), step.paramTypes(),
                written.elements().getFirst(), step.pos());
        return new Core.PreservedCall(map.declaring(), List.of(each, call.args().get(1)),
                call.place(), call.settled(), call.type(), call.pos());
    }

    /**
     * What the checker settles about a kept application, which is what only it can settle.
     *
     * <p>The pattern of {@code String.matches}, read by {@link #settledPattern} as it is for an
     * emitted call, so a reader of the kept call takes the meaning from the call and no reader works
     * it out from the text again. Nothing else: what a kept operation means beyond that is left to
     * whoever reads it, which is why it was kept.
     */
    private static Core.KernelFact settledWhereKept(Hir.Apply call, Scope env, CheckContext ctx) {
        if (call.answered().denotes() instanceof ValueName.Stdlib.Operation operation
                && ctx.symbols().library().intrinsicOf(operation) instanceof Stdlib.Intrinsic kernel
                && kernel.kernel() == Kernel.STRING_MATCHES) {
            return settledPattern(new BoundExpr(call.args().get(0), env.values()), ctx.symbols());
        }
        return Core.KernelFact.None.INSTANCE;
    }

    /**
     * The arguments of one call, as the call's typing rule reaches them. A rule types its arguments
     * in its own order and shape — some through a required type, a step through the accumulator the
     * other arguments fixed — so the Core for each argument is collected here rather than by a
     * separate walk that would have to reconstruct that context.
     *
     * <p>A value argument is elaborated once ({@link #type}); what it is is not a question the
     * settlement changes, only where it is placed. A function argument is elaborated at the
     * parameters the settlement stood at when it was reached, which is evidence for settling and
     * may not be what the call holds: where the final settlement has it take something else, it is
     * elaborated again there ({@link #settledAs}), because what a block's body read its parameters
     * at is part of the block.
     *
     * <p>So what is collected while the rule settles the signature's variables is not what the call
     * holds. The call holds {@link #cores} once {@link #materialized} has placed every argument at
     * the settlement that is final.
     */
    static final class CallArgs {
        private final List<Hir.Expr> args;
        private final Core[] cores;
        private final Scope env;
        private final CheckContext ctx;

        CallArgs(List<Hir.Expr> args, Scope env, CheckContext ctx) {
            this.args = args;
            this.cores = new Core[args.size()];
            this.env = env;
            this.ctx = ctx;
        }

        /**
         * The type of argument {@code i}, elaborated the first time it is asked, where {@code takes}
         * is what its position takes so far as is known, and remembered.
         *
         * <p>Remembered because elaborating an argument is not a question with a stable answer:
         * typing it can decide a variable of the application it stands in, and the decision is
         * written into the enclosing substitution. A second elaboration would then read the state the
         * first one left, so two readers of one argument would be reading two arguments — and the
         * Core that reached the tree would be the later one while the type a rule reasoned about was
         * the earlier. A rule may ask in whatever order it types in ({@link #requireTyped} already
         * rests on this), so the guarantee belongs here rather than in each rule remembering to ask
         * once. It is a value argument's: a function argument is read at parameters, and read again
         * where those move ({@link #settledAs}).
         */
        Type type(int i, Type takes) {
            if (cores[i] == null) {
                cores[i] = Elaborator.elaborate(args.get(i), env, ctx, Elaborator.stated(takes));
            }
            return cores[i].type();
        }

        /** Argument {@code i} checked against {@code expected}, as {@link Elaborator#requireType}
         *  does, and handed to the call standing as {@code expected}. */
        void require(int i, Type expected, String what) {
            cores[i] = Elaborator.requireTyped(args.get(i), expected, env, ctx, what);
        }

        /** Argument {@code i}, elaborated once by {@link #type}, required to fit {@code required}
         *  while the signature's variables are still being settled. Nothing is handed to the call:
         *  what it is placed at is decided by {@link #requireTyped} once the settlement is final. */
        void fits(int i, Type required, String what) {
            if (cores[i] == null) {
                throw new IllegalStateException(
                        "argument " + (i + 1) + " required before it was typed");
            }
            Elaborator.requireType(args.get(i), cores[i].type(), required, ctx.kinds(),
                    ctx.sums(), what);
        }

        /** Argument {@code i}, elaborated once by {@link #type}, required to fit {@code required}
         *  now that the signature's variables are settled, and handed to the call standing as
         *  {@code required}. Reads the stored core — the expression's own type did not change, only
         *  what is asked of it — so nothing is elaborated twice. */
        void requireTyped(int i, Type required, String what) {
            if (cores[i] == null) {
                throw new IllegalStateException(
                        "argument " + (i + 1) + " required before it was typed");
            }
            cores[i] = Elaborator.standing(args.get(i), cores[i], required, ctx.kinds(),
                    ctx.sums(), what);
        }

        /** Argument {@code i} as a block (or a function value standing in for one), returning the
         * result type the block yields at what {@code takes} says it takes. What {@code takes}
         * says it answers is what a body that is itself a function is read against. */
        Type block(int i, String fnName, Type.FnOf takes) {
            Core c = Elaborator.elaborateBlockArg(fnName, null, args.get(i), takes, env, ctx);
            cores[i] = c;
            return ((Type.FnOf) c.type()).result();
        }

        void put(int i, Core c) {
            cores[i] = c;
        }

        /**
         * Argument {@code i}, a function value already read, handed to the call as one taking and
         * answering what {@code takes} says, now that the signature's variables are settled.
         *
         * <p>Read again where what it was read taking is not what the call takes. A block's
         * parameter types are what its body read its parameters at, so a block read at a
         * substitution that moved afterwards cannot be given the settled ones, and it cannot stand
         * as a function taking them either: one that takes less does not take what the call hands
         * it. What it answers stands as what the call takes it to answer, as {@link
         * Elaborator#answering} says, except where that is a variable nothing settled, which is no
         * type to stand as.
         *
         * <p>Held to that here, whether it was read again or not. A {@link Core.Widen} says the
         * checker decided the one type may stand as the other, and it is placed here, so this is
         * where that is decided: a settlement that stopped short of what the function answers would
         * otherwise have its answer stand as something narrower.
         *
         * <p>{@code handover} is the parameter the function was handed to, where the callee names
         * one, and null for a kernel; a function answering something else is reported against it.
         */
        void settledAs(int i, String fnName, Hir.FunctionHandover handover, Type.FnOf takes,
                       String what) {
            Core read = cores[i];
            if (!((Type.FnOf) read.type()).params().equals(takes.params())) {
                read = Elaborator.elaborateBlockArg(fnName, handover, args.get(i), takes, env,
                        ctx);
            }
            if (takes.result() instanceof Type.Var) {
                cores[i] = read;
                return;
            }
            Type answered = ((Type.FnOf) read.type()).result();
            if (!TypeOps.assignable(answered, takes.result(), ctx.kinds(), ctx.sums())) {
                if (handover != null) {
                    throw Elaborator.theBlockAnswersAnotherType(handover, takes.result(),
                            answered, Elaborator.answerRegion(args.get(i)));
                }
                throw Elaborator.doesNotFit(args.get(i), answered, takes.result(), what);
            }
            cores[i] = Elaborator.answering(read, takes.result());
        }

        /** The elaborated arguments. Every argument must have been reached: a rule that yields a type
         * without touching one of its arguments would leave the emitter a node with no type. */
        List<Core> cores() {
            List<Core> out = new ArrayList<>();
            for (int i = 0; i < cores.length; i++) {
                if (cores[i] == null) {
                    throw new IllegalStateException(
                            "argument " + (i + 1) + " was never typed at " + args.get(i).pos());
                }
                out.add(cores[i]);
            }
            return out;
        }
    }

    /**
     * The answer for a call this module has no callee for. Resolution already said what the name is,
     * and by here every answer it can give is something: a name it could not place is thrown out at
     * the top of {@link #typeOfCall}, where the report belongs to the position it was written at.
     * Telling the author of a name the compiler classified that it "is not a behavior or a builtin"
     * is discarding what the compiler knows and sending them after a typo they did not make — what is
     * wrong is the position, not the name.
     *
     * <p>Exhaustive over {@link ValueName} on purpose, with no default: a classification added later
     * cannot quietly fall through to a sentence that would be false about it. The three that reach an
     * author are the three a program can be written into. The rest name a call that should have been
     * expanded, substituted or rewritten before the check ran, which is this compiler disagreeing
     * with itself and not something an author can act on.
     */
    static RuntimeException noCallee(Hir.Apply call, Symbols symbols,
                                     ReachedValueLocations locations) {
        if (call.answered() == null) {
            return new IllegalStateException("`" + call.written()
                    + "` applies something that is not a name, at " + call.pos());
        }
        return switch (call.answered().denotes()) {
            // a behavior named from a helper `let` or a `>->` composition, neither of which reaches
            // one (spec [#calling-a-behavior])
            case ValueName.Behavior _ -> CompileException.of(Diagnostic.at(call.appliedAt())
                            .hint(new BehaviorMessage.WhatReachesABehavior(call.written()))
                            .say(new BehaviorMessage.ABehaviorCannotBeCalledFromHere(call.written())).build());
            // A type applied to an argument is a construction, and every place a construction is
            // allowed rewrites it before the check reads it — where what was written is one. A
            // newtype wraps a single value, so an application of one to any other count is not a
            // construction of it and is left as it was written; it reaches here from a place the
            // rewrite covers, and what is wrong with it is the count and not the place.
            case ValueName.OfType named when isANewtype(named, symbols) && call.args().size() != 1 ->
                    CompileException.of(Diagnostic.at(call.appliedAt())
                            .say(new DataMessage.ANewtypeWrapsOneValue(
                                    call.written(), String.valueOf(call.args().size())))
                            .build());
            // Any other application of a type reached here from somewhere no rewrite covers, so say
            // what it is rather than what it is not.
            case ValueName.OfType named -> CompileException.of(Diagnostic
                            .at(call.appliedAt()).say(new DataMessage.AConstructionCannotBeWrittenHere(named.name())).build());
            // A binding applied to arguments, whose type here is not a function. Either it is not one
            // — a value applied as though it were — or it has no type yet, which is what an inference
            // probe sees when it types a body before the binding it asks about has one and reads the
            // report to find out. The same sentence answers both: at the point of the report, this
            // name is not a function here.
            case ValueName.Local _ -> CompileException.of(hidden(Diagnostic.at(call.appliedAt())
                            .say(new NameMessage.ItIsNotAFunctionHere(call.written())),
                    call, locations).build());
            case ValueName.Helper _ -> unelaborated("a helper", call);
            case ValueName.Stdlib _ -> unelaborated("a standard-library function", call);
            // A name the language itself gives, applied, that takes nothing: `None` is the absence
            // whole. `Some` applied is the optional it makes and is answered before this.
            case ValueName.Builtin b -> CompileException.of(Diagnostic
                            .at(call.appliedAt()).say(new NameMessage.ANameTheLanguageGivesIsNotAFunction(b.name())).build());
            case null -> unelaborated("nothing", call);
        };
    }

    /**
     * {@code said}, pointing as well at what the applied binding hid, where it hid something and
     * the reading holds somewhere to ask where that is.
     *
     * <p>What was hidden is what resolution said when it chose the binding, and nothing here looks
     * the spelling up again. The label says it is hidden and no more: whether it could be applied
     * here is another question, and a behavior a helper cannot reach is hidden all the same.
     */
    private static Diagnostic.Builder hidden(Diagnostic.Builder said, Hir.Apply call,
                                             ReachedValueLocations locations) {
        if (!(call.applied().shadowing() instanceof Hir.Shadowing.Hides(
                ReachName.Declaration reached))) {
            return said;
        }
        return switch (locations) {
            case ReachedValueLocations.NotHeld _ -> said;
            case ReachedValueLocations.Held(ReachedValueLocations.Where where) -> {
                NameMessage.ABindingInScopeHidesIt label =
                        new NameMessage.ABindingInScopeHidesIt(call.written(), reached.rendered());
                yield switch (where.of(reached)) {
                    case DiagnosticPlace.InSource in -> said.secondary(in, label);
                    case DiagnosticPlace.Unavailable out ->
                            said.secondaryOutOfSight(out.provenance(), label);
                };
            }
        };
    }

    /** Whether the applied name is a newtype — read from the declaration, which says so, and not
     *  from the shape of what was written. */
    private static boolean isANewtype(ValueName.OfType named, Symbols symbols) {
        return symbols != null
                && symbols.declaredNode(named.type()) instanceof Hir.Data data && data.newtype();
    }

    private static IllegalStateException unelaborated(String what, Hir.Apply call) {
        return new IllegalStateException("`" + call.written() + "` denotes " + what
                + " and reached call elaboration unexpanded, at " + call.pos());
    }

    /**
     * What one application of a declared signature settled: the substitution of the signature's
     * variables, from which what it takes and what it answers are both read. Held as the one
     * substitution so the two cannot come to answer from different settlements — a kernel that
     * settles a variable further ({@link #settlingTheElement}) settles both at once. Copied at
     * construction, not shared with the unifier.
     */
    private record Applied(Type.FnOf signature, Map<String, Type> substitution) {

        private Applied {
            substitution = Map.copyOf(substitution);
        }

        /** What the application takes each argument as. */
        List<Type> takes() {
            List<Type> out = new ArrayList<>();
            for (Type param : signature.params()) {
                out.add(TypeOps.substitute(param, substitution));
            }
            return out;
        }

        /** What the application answers. */
        Type result() {
            return TypeOps.substitute(signature.result(), substitution);
        }

        /** This application with {@code variable} settled as {@code as}. */
        Applied settling(Type.Var variable, Type as) {
            Map<String, Type> settled = new HashMap<>(substitution);
            settled.put(variable.name(), as);
            return new Applied(signature, settled);
        }
    }

    /**
     * Types an application against a declared signature — the same four steps whichever holds the
     * signature, a kernel declaration or a function type in scope (a function-typed parameter, a
     * recursive helper's signature):
     *
     * <ol>
     *   <li>pin the result's type variables from the expected type, only where a function argument
     *       waits on them — a fold whose seed is {@code []}/{@code Map.empty} has its accumulator
     *       bound from the context before the step is checked (issue #70). With no function
     *       argument nothing waits, and pinning anyway would answer an argument mismatch against
     *       the type the context wanted rather than the one the declaration asks for;</li>
     *   <li>type the value arguments, settle what they say of the signature's variables, and
     *       require each of them against the parameter it was given to;</li>
     *   <li>type the function arguments last, against parameter types the earlier arguments
     *       settled. A failure that is genuinely an empty-collection seed nothing typed — one that
     *       reported the unresolved bottom — is re-pointed at the seed rather than at the
     *       arithmetic the bottom reached; an unrelated error in the step is rethrown untouched
     *       (issue #70);</li>
     *   <li>substitute into the declared result.</li>
     * </ol>
     *
     * <p>The value arguments are required before a function argument is typed because a function
     * argument is typed against what they settled. Where one of them does not fit, what the
     * signature says the function takes was worked out from a type the call does not have — and a
     * body checked against that reports something wrong with the block, which is the reader's cue
     * to look at a block that is not the problem. Held in the other order, {@code List.sortBy(x ->
     * String.length(x), n)} on an {@code n} that is no list answers about {@code String.length}.
     *
     * <p>Arity is the caller's to check first, in its own words; this throws where the two
     * disagree rather than walking off the shorter list.
     *
     * <p>{@code declared} is the declaration standing behind the signature, which names the
     * parameters a function argument is reported against, and null for a kernel, which names none.
     */
    private static Applied applySignature(Hir.Apply call, Type.FnOf signature,
                                          StandingSignature declared, CallArgs ca,
                                          Type expected, Scope env, CheckContext ctx) {
        List<Hir.Expr> args = call.args();
        if (args.size() != signature.params().size()) {
            throw new IllegalStateException("`" + call.written() + "` reached signature application"
                    + " with " + args.size() + " argument(s) against " + signature.params().size());
        }
        Map<String, Type> bind = SignatureApplication.settledByValues(
                signature.params(), signature.result(), expected,
                i -> ca.type(i, signature.params().get(i)), ctx.kinds(), ctx.sums());
        requireValueArgs(call, signature.params(), ca, bind);
        try {
            Set<Integer> read = answersTogether(call, signature, declared, ca, bind, env, ctx);
            for (int i = 0; i < args.size(); i++) {
                if (signature.params().get(i) instanceof Type.FnOf declaredStep
                        && !read.contains(i)) {
                    ca.put(i, Elaborator.resolveStepBinding(call.written(),
                            handedTo(call, declared, i), declaredStep, args.get(i), bind, env,
                            ctx));
                }
            }
        } catch (CompileException stepError) {
            int seed = BottomInfer.untypedEmptySeed(ctx.symbols().library(), args, signature, bind);
            if (seed < 0 || !BottomInfer.reportsUnresolvedBottom(stepError)) {
                throw stepError;
            }
            Diagnostic.Builder b = Diagnostic
                    .at(args.get(seed).reportedAt());
            // The step's own place, where it has one a reader can be sent to. A report about code
            // out of sight, or one in a text this compile cannot name, has no place to lend: the
            // region it holds is not one this label could be read at.
            if (stepError.diagnostic() != null
                    && stepError.diagnostic().primary()
                            instanceof souther.compiler.diag.Primary.InSource(
                                    souther.compiler.diag.DiagnosticPlace.InSource place)) {
                b.secondary(place, new NameMessage.TheAccumulatorsTypeStaysUnknown());
            }
            throw CompileException.of(b.say(new NameMessage.TheElementTypeCannotBeInferredHere()).build());
        }
        return new Applied(signature, bind);
    }

    /**
     * Where several functions this call is given say something of a variable no value settled,
     * settles it by all of those ({@link FunctionsGiven}). Answers which arguments it read, each of
     * which is held to the settlement with the rest ({@link #materialized}).
     *
     * <p>A step that does not stand at the accumulator the others settle is not among them: that may
     * be a case the step grows into its sum, which is {@link Elaborator#resolveStepBinding}'s.
     */
    private static Set<Integer> answersTogether(Hir.Apply call, Type.FnOf signature,
                                                StandingSignature declared, CallArgs ca,
                                                Map<String, Type> bind, Scope env,
                                                CheckContext ctx) {
        List<StepGiven> steps = new ArrayList<>();
        for (int i = 0; i < signature.params().size(); i++) {
            if (signature.params().get(i) instanceof Type.FnOf step) {
                steps.add(new StepGiven(call, i, step, handedTo(call, declared, i), bind, env, ctx));
            }
        }
        List<StepGiven> contesting = new ArrayList<>();
        for (int i : FunctionsGiven.contesting(steps.stream().map(StepGiven::declared).toList(),
                variable -> !Elaborator.settled(TypeOps.substitute(variable, bind)))) {
            contesting.add(steps.get(i));
        }
        List<Fit> fits = FunctionsGiven.decideBy(contesting,
                new SignatureApplication.After(bind, ctx.kinds(), ctx.sums()));
        Set<Integer> read = new HashSet<>();
        for (int i = 0; i < contesting.size(); i++) {
            StepGiven step = contesting.get(i);
            if (step.read != null
                    && !(step.accumulates() && fits.get(i) instanceof Fit.Disagrees)) {
                ca.put(step.argument, step.read);
                read.add(step.argument);
            }
        }
        return Collections.unmodifiableSet(read);
    }

    /** A function a standing call is given, as far as it has been read. */
    private static final class StepGiven implements FunctionsGiven.Given {

        private final Hir.Apply call;
        private final int argument;
        private final Type.FnOf declared;
        private final Hir.FunctionHandover handover;
        private final Map<String, Type> bind;
        private final Scope env;
        private final CheckContext ctx;
        private Core read;

        private StepGiven(Hir.Apply call, int argument, Type.FnOf declared,
                          Hir.FunctionHandover handover, Map<String, Type> bind, Scope env,
                          CheckContext ctx) {
            this.call = call;
            this.argument = argument;
            this.declared = declared;
            this.handover = handover;
            this.bind = bind;
            this.env = env;
            this.ctx = ctx;
        }

        /** Whether it answers the next of what it takes, and so may grow it. */
        private boolean accumulates() {
            return declared.result() instanceof Type.Var accumulator
                    && declared.params().stream()
                            .anyMatch(param -> Type.mentions(param, accumulator::equals));
        }

        @Override
        public Type.FnOf declared() {
            return declared;
        }

        /** What a name in scope is bound at, where that is a function. */
        @Override
        public Type own() {
            return (call.args().get(argument) instanceof Hir.Var.Denoting name
                    && name.denotes() instanceof ValueName.Local local
                    && env.typeOf(local.id()) instanceof Type.FnOf is) ? is : null;
        }

        @Override
        public Type.FnOf readAt(Type.FnOf takes) {
            try {
                read = Elaborator.elaborateBlockArg(call.written(), handover,
                        call.args().get(argument), takes, env, ctx);
            } catch (CompileException e) {
                if (accumulates()
                        || !takes.params().stream().allMatch(Elaborator::settled)) {
                    return null;   // read again, and reported, once the others have settled it
                }
                throw e;
            }
            return (Type.FnOf) read.type();
        }

        @Override
        public List<List<Type>> saysItTakes() {
            return Elaborator.saysItTakes(call.args().get(argument), declared.params().size(),
                    TypeOps.substitute(declared.result(), bind), env, ctx);
        }
    }

    /** Each value argument held to the parameter it was given to, at its own position — the
     * refusal {@link SignatureApplication#settledByValues} leaves to whoever has the argument in
     * hand. Held and not placed: a function argument read afterwards may settle further a variable
     * the parameter reads. */
    private static void requireValueArgs(Hir.Apply call, List<Type> params, CallArgs ca,
                                         Map<String, Type> bind) {
        for (int i = 0; i < params.size(); i++) {
            Type param = params.get(i);
            if (!(param instanceof Type.FnOf)) {
                ca.fits(i, TypeOps.substitute(param, bind),
                        argument(i, call));
            }
        }
    }

    /**
     * The arguments the call holds: each placed at what {@code applied} says the application takes
     * it as, once the settlement is final.
     *
     * <p>The one place a call's arguments are decided. Every argument was read while the signature's
     * variables were being settled, and what a function argument settled afterwards, or a kernel's
     * own rule, may have settled further a variable an earlier argument was read against. A value
     * stands as what its parameter settled to, and a function is read again where it was read
     * taking something else ({@link CallArgs#settledAs}).
     *
     * <p>{@code standing} is as {@link #applySignature} has it.
     */
    private static List<Core> materialized(Hir.Apply call, Applied applied,
                                           StandingSignature standing, CallArgs ca) {
        List<Type> declared = applied.signature().params();
        List<Type> takes = applied.takes();
        for (int i = 0; i < declared.size(); i++) {
            String what = argument(i, call);
            if (declared.get(i) instanceof Type.FnOf step) {
                // A step declared to answer a variable answers an accumulator, which is no
                // parameter's to report (Elaborator#resolveStepBinding).
                ca.settledAs(i, call.written(),
                        step.result() instanceof Type.Var ? null : handedTo(call, standing, i),
                        (Type.FnOf) takes.get(i), what);
            } else {
                ca.requireTyped(i, takes.get(i), what);
            }
        }
        return ca.cores();
    }

    /** What argument {@code i} of {@code call} was handed to, where {@code declared} names the
     *  parameters, and null where nothing does. */
    private static Hir.FunctionHandover handedTo(Hir.Apply call, StandingSignature declared,
                                                 int i) {
        return declared == null ? null
                : new Hir.FunctionHandover(declared.parameters().get(i), call.written(), i,
                        declared.parameters());
    }

    /**
     * What typing a call answers: the arguments the call holds, the result type, and what the
     * checker settled about this application along the way ({@link Core.CallSettlement}) — for a
     * kernel, what it takes each argument as and any fact of its own; {@code None} for any other
     * call.
     *
     * <p>One answer, so the arguments and the type are read off one settlement. Collected apart, the
     * arguments would be whatever the typing left behind when it finished, read against whichever
     * substitution stood when each was read.
     */
    record TypedCall(List<Core> args, Type type, Core.CallSettlement settlement) {

        TypedCall {
            args = List.copyOf(args);
        }

        TypedCall(List<Core> args, Type type) {
            this(args, type, Core.CallSettlement.None.INSTANCE);
        }
    }

    /**
     * The type of a call, by what the name it applies denotes.
     *
     * <p>Which of these a name is was answered when the module's names were resolved, so the order
     * the cases are written in here decides nothing. Before that this was a sequence of attempts —
     * the library, then a function-typed binding, then an injected behavior — and a name that could
     * be read two ways was whichever came first.
     */
    static TypedCall typeOfCall(CallArgs ca, Hir.Apply call, Scope env, CheckContext ctx,
                                        Type expected) {
        List<Hir.Expr> args = call.args();
        if (call.function() instanceof Hir.Var.Unanswered) {
            // reported where the name was written; this definition has no meaning to work out
            throw new Unanswerable(call.pos());
        }
        Hir.Var.Denoting callee = call.answered();
        if (callee == null) {
            throw new IllegalStateException("`" + call.written()
                    + "` applies something that is not a name, at " + call.pos());
        }
        // Asked with the name the library keys itself by, which the denotation carries. Asked with
        // the reference rendered, this would be the library looked up by a spelling — the same
        // string today, and the library's to change.
        Stdlib.Entry entry = callee.denotes() instanceof ValueName.Stdlib.Operation operation
                ? ctx.symbols().library().entry(operation) : null;
        // A declaration written with no parameter list is a value ([#fn-declaration]), and an empty
        // `()` would be a second spelling of it. The library was the last place that spelling was
        // still accepted.
        if (entry != null && entry.declaration().params().isEmpty()) {
            throw CompileException.of(Diagnostic
                            .at(call.appliedAt())
                            .hint(new NameMessage.WriteItOnItsOwn(call.written())).say(new NameMessage.ItIsNotAFunctionHere(call.written())).build());
        }
        // A shipped kernel behaves like a built-in: check the call against the declared signature
        // and yield its result type; the backend emits the primitive the call says it reaches. A
        // Souther-bodied library call — a recursive helper such as `List.foldFrom` — is not one of
        // these and takes the paths below, as any helper does.
        Stdlib.Intrinsic declaredKernel = callee.denotes() instanceof ValueName.Stdlib.Operation
                operation
                ? ctx.symbols().library().intrinsicOf(operation) : null;
        if (declaredKernel != null) {
            Kernel kernel = declaredKernel.kernel();
            KernelSignature intrinsic = declaredKernel.signature();
            if (args.size() != intrinsic.parameters().size()) {
                throw CompileException.of(Diagnostic
                                .at(call.appliedAt())
                                .say(new DeclarationMessage.AppliedToAnotherNumberOfArguments(call.written(), String.valueOf(intrinsic.parameters().size()), String.valueOf(args.size()))).build());
            }
            Applied applied = applySignature(call,
                    new Type.FnOf(intrinsic.parameters(), intrinsic.result()), null, ca, expected,
                    env, ctx);
            // What remains is the kernel's own: constraints the kernel places on the outcome the
            // signature could not state, and the emitter's special cases. They read the settled
            // substitution and result — they are checks on what the application became, not part
            // of how an application is typed.
            OrderingRequirement orderingSubject = null;
            for (Type param : intrinsic.parameters()) {
                if (param instanceof Type.FnOf declaredStep) {
                    orderingSubject = requiresOrderedKey(kernel, call, declaredStep,
                            applied.substitution(), ctx);
                }
            }
            OrderingRequirement orderedElement = requiresOrdering(kernel, call, applied.result(),
                    ctx);
            if (orderedElement != null) {
                orderingSubject = orderedElement;
            }
            if (DefaultBoundOperationFacts.get().foldsNumbers(callee.denotes())) {
                applied = settlingTheElement(call, applied, expected);
            }
            Core.KernelFact fact;
            if (kernel == Kernel.STRING_MATCHES) {
                fact = settledPattern(new BoundExpr(args.get(0), env.values()), ctx.symbols());
            } else if (orderingSubject != null) {
                fact = new Core.KernelFact.OrderingSubject(orderingSubject.subject(),
                        orderingSubject.ordering());
            } else {
                fact = Core.KernelFact.None.INSTANCE;
            }
            return new TypedCall(materialized(call, applied, null, ca), applied.result(),
                    new Core.CallSettlement.AtKernel(applied.takes(), fact));
        }
        // a function-typed value in scope (a helper's function parameter) applied to
        // arguments — f(x) (spec §fn-declaration). A newtype construction 金額(500) never
        // reaches here — NewtypeDesugar has lowered it to a NewData literal.
        // a function value in force, or a recursive helper's signature: which of the two
        // is the denotation's to say, and only one of them is bound here.
        //
        // Looked up by what the callee reaches. The signatures are keyed by the reference a call is
        // left standing on, and what a report quotes is the name the author applied — which a
        // rewrite of the callee leaves alone, so a lookup on that finds the sugar and not the
        // operation it stands for.
        if (env.of(callee.denotes(), callee.reaches()) instanceof Type.FnOf fn) {
            if (callee.denotes() instanceof ValueName.Local && ctx.functions() != null
                    && ctx.functions().givenTo(callee, () -> IntStream.range(0, args.size())
                            .mapToObj(i -> ca.type(i, i >= fn.params().size() ? null
                                    : Elaborator.saidByUses(args.get(i), fn.params().get(i), env,
                                            ctx)))
                            .toList()) instanceof Type answers) {
                return new TypedCall(ca.cores(), answers);
            }
            if (args.size() != fn.params().size()) {
                throw CompileException.of(Diagnostic
                                .at(call.appliedAt())
                                .say(new DeclarationMessage.AppliedToAnotherNumberOfArguments(call.written(), String.valueOf(fn.params().size()), String.valueOf(args.size()))).build());
            }
            // A recursive helper's declaration names its parameters, which a function value in
            // force does not.
            StandingSignature declared = env.standingOn(callee.denotes(), callee.reaches());
            Applied applied = applySignature(call, fn, declared, ca, expected, env, ctx);
            return new TypedCall(materialized(call, applied, declared, ca), applied.result());
        }
        // A library name that matched no builtin or intrinsic above. Which of the two it is the
        // library says, and the two are not one report. A name it declares reached here without
        // having been expanded or bound, and neither is something an author can write or undo —
        // it is this compiler disagreeing with itself, which is what the helper arm below says of
        // the same failure and is said the same way here. A spelling it declares nothing under is
        // a wrong stdlib call (spec §stdlib) and is reported as that, not as a missing behavior.
        //
        // A sugar declares nothing, so a call of one that got this far is a call the rewrite did
        // not take: `List.fold` written with two arguments is not the three-argument call it is
        // sugar for, and what is wrong with it is what was written.
        //
        // Asked of which kind of name this reaches and not of whether the spelling holds a dot: a
        // field read applied (`deps.count(x)`) is quoted with a dot in it and reaches a binding,
        // and what is wrong with it is that it is not a function, which the report below says.
        if (callee.reachedAs() instanceof ReachName.OfLibrary) {
            if (entry != null) {
                throw unelaborated("a standard-library function", call);
            }
            throw CompileException.of(Diagnostic
                            .at(call.appliedAt()).say(new NameMessage.NotAStandardLibraryFunction(call.written())).build());
        }
        // A helper another module declares is expanded where it is called, or — where it
        // recurses — bound as a signature and answered above. Reaching here it is neither,
        // which is this compiler having failed to do one of them rather than anything the
        // author wrote. Said outright: reported as a wrong library call, it named a library
        // the author never wrote.
        if (callee.denotes() instanceof ValueName.Helper) {
            throw unelaborated("a helper", call);
        }
        // a required behavior called inline (spec §unmarked-output, §fn), or one that requires nothing and
        // is called by name (spec [#calling-a-behavior]). Both are typed against the callee's
        // declaration; where the behavior comes from at run time is the backend's to know.
        // Asked of the declaration the call reaches. Two modules may declare a behavior
        // of one name, and a table asked with the name this module writes answers for
        // whichever of them the entry happens to be.
        // A behavior named outright, or the trailing parameter an implementation takes it
        // as — which is a binding, and which behavior it stands for was settled where the
        // `depends on` clause was resolved.
        ValueName.Behavior reached = switch (callee.denotes()) {
            case ValueName.Behavior behavior -> behavior;
            case ValueName.Local local -> ctx.dependencyOf(local.id());
            default -> null;
        };
        ReqSig required = reached == null ? null : ctx.reqs().get(reached);
        if (required == null && reached != null) {
            required = ctx.callees().get(reached);
        }
        if (required == null) {
            // The name answered to something here, so the report is about what it answered to,
            // whatever the library publishes under the same spelling.
            throw noCallee(call, ctx.symbols(), ctx.reachedLocations());
        }
        arity(call, required.params().size());
        for (int i = 0; i < required.params().size(); i++) {
            ca.require(i, required.params().get(i), argument(i, call));
        }
        return new TypedCall(ca.cores(), required.success());
    }

    /**
     * The constant a newtype construction wraps, if its {@code value} argument folds — for
     * {@code 金額(500)} (lowered to {@code 金額 { value = 500 }} by NewtypeDesugar) or the record
     * form written directly. Empty when the argument is a runtime value or the data is not a
     * single-{@code value} wrapper (e.g. a product).
     */
    static Optional<Object> newtypeConstantArg(Hir.NewData nd, Symbols symbols, BoundValues at) {
        if (nd.spreads().isEmpty() && nd.inits().size() == 1
                && nd.inits().get(0).name().equals("value")) {
            return ConstEval.against(symbols).eval(new BoundExpr(nd.inits().get(0).value(), at));
        }
        return Optional.empty();
    }

    /**
     * What the pattern of {@code String.matches} means, which is settled here or the call is
     * refused.
     *
     * <p>The pattern must evaluate to a string at compile time, so it is read there: text that is
     * no pattern of the language is a compile error, not a runtime exception, and the value it
     * constrains is proven at construction (spec §stdlib-string). A literal is one such expression
     * and so is a {@code ++} of literals and of a module's values, which is what lets several
     * formats share a part. What is read is the string the whole expression composes to, not the
     * pieces it was written in.
     *
     * <p>Read by {@link PatternParser}, which is the language's reader, and by nothing a host
     * supplies: which text is a pattern and which strings it accepts is what the specification
     * states, and a host engine accepting more would make a pattern valid because of the compiler
     * it was checked with. What the reading comes to is carried onto the call, so every output
     * lowers the meaning read here and none of them reads the text.
     */
    static Core.KernelFact.StringMatches settledPattern(BoundExpr e, Symbols symbols) {
        String pattern = ConstEval.against(symbols).evalString(e).orElse(null);
        if (pattern == null) {
            throw refusedAt(e, new TypeMessage.ThePatternMustBeWrittenOut());
        }
        return switch (PatternParser.read(pattern)) {
            case PatternRead.Read read -> new Core.KernelFact.StringMatches(pattern, read.meaning());
            case PatternRead.Refused refused -> throw refusedAt(e, switch (refused.why()) {
                case SOMETHING_UNCLOSED, A_COUNT_THIS_CANNOT_READ, AN_ESCAPE_THIS_DOES_NOT_READ ->
                        refused.construct().isEmpty()
                                ? new TypeMessage.ThePatternEndsBeforeItIsWhole()
                                : new TypeMessage.ThePatternIsNotAPatternAt(refused.construct());
                // Whatever the pattern says about it is about text that never arrives, so writing
                // one is a mistake about the text.
                case A_CHARACTER_NO_STRING_HOLDS ->
                        new TypeMessage.ThePatternWritesHalfASurrogatePair(refused.construct());
                case AN_ANCHOR_THIS_CANNOT_PLACE ->
                        new TypeMessage.ThePatternPlacesAnAnchorTheStringDecides();
                case A_GROUP_THE_GRAMMAR_DOES_NOT_HAVE, A_BACK_REFERENCE, A_CHARACTER_PROPERTY, A_BOUNDARY,
                     A_QUOTATION, A_CLASS_OF_CLASSES, A_POSSESSIVE_REPETITION ->
                        new TypeMessage.ThePatternWritesWhatNoPatternHas(refused.construct());
            });
            case PatternRead.Beyond beyond -> throw pastALimit(e, pattern, beyond);
        };
    }

    /** A pattern past one of the limits every implementation holds a pattern to, which is a
     *  pattern of the language and one no implementation is asked to run. */
    private static CompileException pastALimit(BoundExpr e, String pattern, PatternRead.Beyond beyond) {
        String most = String.valueOf(beyond.limit().most());
        Diagnostic.Builder at = Diagnostic.at(e.expr().pos());
        Diagnostic.Builder said = switch (beyond.limit()) {
            case REPETITION_COUNT -> at.say(
                    new TypeMessage.ThePatternCountsMoreThanAPatternMay(beyond.construct(), most));
            case NESTING_DEPTH -> at.say(
                    new TypeMessage.ThePatternNestsDeeperThanAPatternMay(beyond.construct(), most));
            case MACHINE_STATES -> at.say(
                    new TypeMessage.ThePatternComesToMoreStatesThanAPatternMay(pattern, most))
                    .hint(new DeclarationMessage.WriteTheRepetitionsOfAPatternSmaller());
        };
        return CompileException.of(said.build());
    }

    private static <M extends TypeMessage & Reported> CompileException refusedAt(BoundExpr e,
                                                                                M message) {
        return CompileException.of(Diagnostic.at(e.expr().pos()).say(message).build());
    }

    /**
     * {@code applied} with the element {@code List.sum} / {@code List.product} folds settled. It is
     * {@code Int}, {@code Decimal} or {@code Rational} — the types {@code +} and {@code *} are
     * defined for (ADR-0116) — and nothing else: a newtype over one of them declares neither an
     * addition nor a zero, so it is rejected here rather than folded as the value it wraps.
     *
     * <p>Over the empty-list literal there is no element to read, and the seed the fold answers with
     * is the nought or the one of whichever of them this is. That comes from the position the call
     * is written in — the field, the annotated binding, the declared output it feeds. A {@code ?}
     * field asks for the value it wraps rather than for an optional (ADR-0011), so the optional is
     * peeled before the position is read, exactly as a written literal has it peeled. What the
     * position says settles the signature's element variable, so the list the call takes is a list
     * of it as well as the answer being one.
     *
     * <p>Three things the position can be, and they are three different reports. It states one of
     * the numbers arithmetic is defined for: that is the answer. It states nothing: the answer is asked for rather than defaulted,
     * since defaulting to {@code Int} would make a numeric-literal default rule out of one library
     * function. It states something else: nothing about the element is unknown, and what is wrong is
     * that a sum does not go here — asking for an annotation would send the reader after something
     * the position already carries.
     */
    private static Applied settlingTheElement(Hir.Apply call, Applied applied, Type expected) {
        Type element = applied.result();
        if (foldsANumber(element)) {
            return applied;
        }
        if (BottomInfer.isBottom(element)) {
            Type position = expected instanceof Type.OptionOf o ? o.element() : expected;
            if (foldsANumber(position)) {
                if (!(applied.signature().result() instanceof Type.Var variable)) {
                    throw new IllegalStateException("`" + call.written() + "` answers "
                            + Type.show(applied.signature().result())
                            + ", which is no element for its position to settle");
                }
                return applied.settling(variable, position);
            }
            if (position == null || BottomInfer.isBottom(position)) {
                throw CompileException.of(Diagnostic
                                .at(call.appliedAt())
                                .hint(new TypeMessage.AnnotateThePositionTheCallFeeds()).say(new TypeMessage.OverTheEmptyListTheSeedDecides(call.written())).build());
            }
            throw CompileException.of(Diagnostic
                            .at(call.appliedAt())
                            
                            .hint(new TypeMessage.ANewtypeIsBuiltFromTheResult(call.written())).say(new TypeMessage.ItAnswersANumberAndThisPositionNeedsAnother(call.written(), Type.show(position))).build());
        }
        throw CompileException.of(Diagnostic
                        .at(call.appliedAt())
                        
                        .hint(new TypeMessage.MapToTheNumericFieldFirst(call.written())).say(new DeclarationMessage.ItNeedsANumericElement(call.written(), Localizable.of("kind.numeric.list"), Type.show(element))).build());
    }

    /** Whether a numeric fold takes this as its element: the types {@code +} and {@code *} are
     *  defined for, each closed under both and each with an exact nought and one the primitives
     *  construct. Rational is the third (ADR-0116, amending ADR-0082). Asked in the one place, so the
     *  element and the position a call over the empty list reads cannot come to differ. */
    private static boolean foldsANumber(Type t) {
        return t == Type.INT || t == Type.DECIMAL || t == Type.RATIONAL;
    }

    /** A stdlib error where a list's element (or a key) must be an ordered primitive to sort/compare. */
    static CompileException needsOrdered(SourcePos pos, String subject, Type element, String legacy) {
        return CompileException.of(Diagnostic.at(pos)
                        
                        .hint(new TypeMessage.MapToAnOrderedFieldFirst()).say(new DeclarationMessage.ItNeedsAnOrderedElement(subject, Localizable.of("kind.ordered.list"), Type.show(element))).build());
    }

    /** A written temporal — {@code Date("2026-07-01")}, {@code Time("09:00")},
     * {@code DateTime("2026-07-01T09:00")}, {@code Instant("2026-07-01T09:00:00Z")}. The argument
     * must be a string literal: the compiler parses it here, so malformed text fails the build
     * rather than a run (and an {@code example} fixture, which may only hold literals, can carry a
     * temporal at all). This form spells one out; a temporal computed from values comes from the
     * boundary, from the arithmetic, or from {@code Date.fromParts} / {@code Time.fromParts}, which
     * answer a case where the parts name no such moment.
     *
     * <p>{@code kind} is handed in rather than read off the spelling: which temporal this builds is
     * what the callee's denotation said ({@link ValueName.Stdlib#constructs()}), and the spelling is
     * only what a report quotes. The node this answers with is the value itself, so the text is read
     * here once and nothing downstream reconstructs it from a call. */
    static Core.Temporal temporalLiteral(Hir.Apply call, Type.Prim kind, CallArgs ca) {
        arity(call, 1);
        ca.type(0, null);   // the text, typed where it stands
        if (!(call.args().get(0) instanceof Hir.StringLit lit)) {
            throw CompileException.of(Diagnostic
                            .at(call.appliedAt()).say(new TypeMessage.ATemporalTakesAWrittenString(call.written())).build());
        }
        parseTemporal(kind, call.written(), lit.value(), lit.reportedAt());
        // The construction this was written as, carried across the fold. A temporal reaches Core as
        // the value it denotes, and the application it was spelled with is folded away — not which
        // one it was, which a reader writing the construction back out needs and the place cannot
        // answer for.
        return new Core.Temporal(kind, lit.value(), call.application(), call.pos());
    }

    /** Parses a written temporal, reporting a malformed one against {@code at} — the text the
     * message quotes, which is the part of the form a reader cannot work out from the message.
     * Returns the parsed value so the backend and the example verifier share this one reading of
     * the text.
     *
     * <p>Which text a temporal may be written as is {@link TemporalForms#inSource}'s, asked before
     * anything is parsed: what {@code java.time} would take is wider, and the difference is not
     * the checker's to decide. {@code kind} decides which value is built and {@code fn} is only what
     * a report quotes. They were one value, and the caller that had a name for a temporal it had not
     * resolved got the parse the name spelled. */
    public static Object parseTemporal(Type.Prim kind, String fn, String text, Region at) {
        TemporalForms.Kind form = switch (kind) {
            case DATE -> TemporalForms.Kind.DATE;
            case TIME -> TemporalForms.Kind.TIME;
            case DATETIME -> TemporalForms.Kind.DATETIME;
            case INSTANT -> TemporalForms.Kind.INSTANT;
            case INT, STRING, BOOL, DECIMAL, RATIONAL ->
                    throw new IllegalStateException("`" + fn + "` names no temporal");
        };
        TemporalForms.inSource(form, text).ifPresent(refusal -> {
            throw CompileException.of(Diagnostic.at(at).say(switch (refusal) {
                case MALFORMED -> new TypeMessage.ThatIsNotATemporalOfThatKind(fn, text);
                case SUB_SECOND -> new TypeMessage.ATimeOfDayIsWrittenToTheSecond(fn, text);
                case LEAP_SECOND -> new TypeMessage.ALeapSecondIsNotAMoment(text);
                case NOT_UTC -> new TypeMessage.AnInstantIsWrittenInUtc(text);
            }).build());
        });
        // The text is in the language, so what reads it here only builds the value.
        return switch (kind) {
            case DATE -> LocalDate.parse(text);
            case TIME -> LocalTime.parse(text);
            case DATETIME -> LocalDateTime.parse(text);
            case INSTANT -> Instant.parse(text);
            case INT, STRING, BOOL, DECIMAL, RATIONAL -> throw new IllegalStateException();
        };
    }

    static void arity(Hir.Apply call, int n) {
        if (call.args().size() != n) {
            throw CompileException.of(Diagnostic
                            .at(call.appliedAt())
                            .say(new DeclarationMessage.AppliedToAnotherNumberOfArguments(call.written(), String.valueOf(n),
                                    String.valueOf(call.args().size()))).build());
        }
    }

    /** Argument {@code i} of {@code call} for a message, which names what is applied where the
     *  source did. */
    private static String argument(int i, Hir.Apply call) {
        return "argument " + (i + 1) + (call.written().isEmpty() ? "" : " of " + call.written());
    }
}
