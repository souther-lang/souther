package souther.compiler.codegen;

import souther.compiler.check.Scope;
import souther.compiler.check.Symbols;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.PhysicalPos;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.NameMessage;
import souther.compiler.ast.Hir;
import souther.compiler.check.BehaviorAnswers;
import souther.compiler.check.ValueTemplates;
import souther.compiler.check.CheckContext;
import souther.compiler.check.DataChecker;
import souther.compiler.check.DeclarationAccess;
import souther.compiler.check.EffectiveFieldTypes;
import souther.compiler.check.EnumerationListings;
import souther.compiler.check.FieldLayout;
import souther.compiler.check.NewtypeInners;
import souther.compiler.check.ReachedValueLocations;
import souther.compiler.check.ReqSig;
import souther.compiler.check.WhatARunMayEndFor;
import souther.compiler.abort.AbortSet;
import souther.compiler.types.BinOp;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.numeric.Rel;
import souther.compiler.check.Comparison;
import souther.compiler.check.ComparisonClaim;
import souther.compiler.check.Ordering;
import souther.compiler.core.BlockReaches;
import souther.compiler.core.Core;
import souther.compiler.core.Kernel;
import souther.compiler.core.KernelSignature;
import souther.compiler.core.GrowingFold;
import souther.compiler.coverage.ConditionOutcomeSite;
import souther.compiler.coverage.CoverageSites;
import souther.compiler.coverage.WalkProbe;
import souther.compiler.coverage.WalkRewrite;

import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.LinkageProjection;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.Refinement;
import souther.compiler.types.ValueName;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;
import java.lang.classfile.instruction.SwitchCase;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.DynamicConstantDesc;
import java.lang.constant.MethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.Set;
import java.util.function.Consumer;

import static souther.compiler.codegen.Descriptors.*;
import static souther.compiler.codegen.JvmTypes.*;

/**
 * Emits a behavior (or helper, or escaping lambda) body: it lowers each Core IR expression to
 * bytecode (ADR-0021), threading a slot environment and the injected requirements in scope. It is the
 * one generator that never reads a codec; the value-class and codec generators build a fresh instance
 * per method and drive it. Name resolution and the synthetic-class sink come from {@link
 * CodegenContext}; the type/bytecode helpers from {@link JvmTypes}; the shipped primitives from
 * {@link Intrinsics}.
 */
final class BodyGen {

    private final CodegenContext ctx;
    /** Aliases of {@link CodegenContext#pkg}/{@link CodegenContext#symbols}, read as bare names. */
    private final String pkg;
    private final Symbols symbols;

    /** What {@code kernel} was declared to take and answer. */
    KernelSignature kernelSignature(Kernel kernel) {
        return ctx.kernelSignature(kernel);
    }

    private ClassDesc cd(TypeSymbol typeName) {
        return ctx.cd(typeName);
    }

    private SequencedMap<String, Type> fieldTypes(Hir.Data data) {
        return ctx.laidOutFields(data);
    }

    private ClassDesc jvmType(Type type) {
        return JvmTypes.jvmType(type, ctx);
    }

    private ClassDesc[] fieldDescs(SequencedMap<String, Type> fields) {
        return JvmTypes.fieldDescs(fields, ctx);
    }

    private void unbox(CodeBuilder code, Type type, int slot) {
        JvmTypes.unbox(code, type, slot, ctx);
    }

    private void castFromObject(CodeBuilder code, Type type) {
        JvmTypes.castFromObject(code, type, ctx);
    }

        private final CodeBuilder code;
        private final Hir.Data data;
        private final ClassDesc cdName;
        /**
         * Where each binding this body holds lives.
         *
         * <p>Keyed by the binding rather than by its spelling, so an inner binding of the same
         * spelling takes a slot of its own and leaves the outer one where it was. Nothing has to be
         * put back when a scope ends, which is what a name-keyed table needed and did not always do.
         */
        private final Map<BindingId, Var> locals = new HashMap<>();
        private int nextSlot;
        private Set<ValueName.Behavior> reqNames = Set.of();
        /** The fields the class this body is emitted into keeps its injected behaviors in. */
        private InjectionSlots held = InjectionSlots.none();
        /** The last line already bound in this method's {@code LineNumberTable}; skips consecutive
         * same-line entries. Fresh per method, since one {@code BodyGen} emits one method's code. */
        private int lastEmittedLine = -1;
        /** Set while emitting a recursive helper method: the helper's name, its parameters, and the
         * label bound at the body entry. A tail-position call to this same helper reassigns the
         * parameter slots and jumps to {@code tcoEntry} rather than recursing, so a self-tail-recursive
         * helper runs in constant stack. Null for any other body (a behavior never self-recurses). */
        private String tcoName;
        private List<Core.Binder> tcoParams;
        private Label tcoEntry;
        /** Members of this body's declared output union that reach it through a bridge case; empty
         * for every other body. @see #injectsInto */
        private List<TypeSymbol> injectMembers = List.of();
        /**
         * Whether a coverage plan counted the arms and comparisons of a body.
         *
         * <p>Said by whoever makes a generator, with no default. Much of what goes through here is no
         * body the plan was made from — an invariant's clause, a codec — and a behavior's body and a
         * value's method ({@link souther.compiler.check.EmittedDefinition#onARun()}) are.
         * A recursive helper shared by every behavior that calls it is between the two. A default
         * would answer for a body of a new kind before anyone asked which it is.
         */
        enum Places {
            /** The plan was made from these very nodes, so a run through them is recorded. */
            COUNTED,
            /**
             * The plan numbered the comparisons of these nodes and none of their arms, so which way
             * a comparison came out is recorded and which arm a run took is not.
             *
             * <p>A recursive helper's body. No behavior owes an arm of it, and a comparison in it is
             * the rule of whichever call the run made — which only the caller's reading can say, so
             * the run is recorded and the reading decides whose it was.
             */
            COMPARISONS,
            /** The plan holds no place in this body, so nothing here is recorded. */
            NUMBERED_NOWHERE
        }

        /**
         * Whether the arms and comparisons of this body are places a coverage plan counted.
         *
         * <p>A body the plan was made from and said to be numbered nowhere is not missed quietly:
         * the places that were emitted are counted against the places that were planned, once at
         * the end.
         */
        private final Places places;

        /**
         * How many sibling expressions the emitter is inside, carried in another arm's place.
         *
         * <p>A carried copy carries nothing of its own. A run asks for one arm to be replaced at a
         * time, so the forks inside a copy are only ever run as written — and a copy carrying its
         * own siblings would be code that grows with every level of nesting for runs nobody makes.
         */
        private int carrying = 0;

        BodyGen(CodegenContext ctx, CodeBuilder code, Hir.Data data, ClassDesc cdName, int firstSlot,
                Places places) {
            this.places = places;
            this.ctx = ctx;
            this.pkg = ctx.pkg;
            this.symbols = ctx.symbols;
            this.code = code;
            this.data = data;
            this.cdName = cdName;
            this.nextSlot = firstSlot;
        }

        /**
         * Makes this body the implementation of a behavior whose declared output is a union, so its
         * returns leave the union's JVM representation rather than a bare Souther value.
         *
         * <p>Inside a body every value is a Souther value. It becomes a member of the result union at
         * the return, and a caller turns it back at the call. The two conversions are the only places
         * the two forms meet — nothing in between ever holds a bridge case, so no return can wrap one
         * a second time.
         */
        void injectsInto(Type out) {
            this.injectMembers = ctx.bridgedMembers(out);
        }

        /** Makes injected required behaviors callable inline from this body (spec §unmarked-output, §fn). */
        void requireds(Set<ValueName.Behavior> names, InjectionSlots held) {
            this.reqNames = names;
            this.held = held;
        }

        /**
         * The behavior {@code call} reaches, or null where it reaches something that is no behavior.
         *
         * <p>Read off what the call was resolved to. The rendered reach name is what a method is
         * spelled from and is not an identity: this module's own behavior and another module's may
         * be reached by one name, and a table asked with that name answers for one of them.
         */
        private static ValueName.Behavior behaviorOf(Core.Call call) {
            return call.fn() instanceof Core.Reached reached
                    && reached.denotes() instanceof ValueName.Behavior behavior ? behavior : null;
        }

        /** A {@code ReqSig} view of the injected behaviors in scope, for re-typing a closure body:
         *  what each takes and answers, as its projection says. */
        private Map<ValueName.Behavior, ReqSig> reqSigs() {
            Map<ValueName.Behavior, ReqSig> sigs = new HashMap<>();
            for (ValueName.Behavior n : reqNames) {
                LinkageProjection.Behavior linked = ctx.behavior(n);
                sigs.put(n, new ReqSig(linked.takes(), linked.answers()));
            }
            return sigs;
        }

        void bind(Core.Binder binder, int slot, Type type) {
            bind(binder.binding(), binder.name(), slot, type);
        }

        void bind(BindingId binding, String name, int slot, Type type) {
            put(locals, binding, new Var(slot, type, name));
        }

        /**
         * Turns the value on the stack, held as {@code held}, into how a value standing as {@code as}
         * is held. A value held as a reference is laid out as every type it may stand as: a case is
         * an instance of its sum's interface, and a collection, an optional and a tuple hold
         * references whatever they are of. A primitive is not. Standing as a union it is a case of,
         * it is held as its box, which is the class every reader that tells the cases apart tests it
         * against ({@link CodegenContext#caseCarrierClass}).
         */
        private void standAs(Type held, Type as) {
            if (isReference(as) && !isReference(held)) {
                box(code, held);
            }
        }

        /** Stores the value a {@code let} was just emitted as, at {@code stored} — what is on the
         * stack — and binds its name to that slot at {@link Core.LetIn#bindType}, the type the
         * checker read the body with. The two differ where the value is one case of the sum the
         * binding is read at. */
        private void storeLet(Core.LetIn let, Type stored) {
            int slot = slot(stored);
            store(code, slot, stored);
            bind(let.binder(), slot, let.bindType());
        }

        private <K> void put(Map<K, Var> where, K key, Var var) {
            where.put(key, var);
            nextSlot = Math.max(nextSlot, var.slot() + width(var.type()));
        }

        int slot(Type type) {
            int s = nextSlot;
            nextSlot += width(type);
            return s;
        }

        /**
         * The environment this body's slots hold, as an expression is checked against it.
         *
         * <p>Answered and not used here. Elaborating an AST expression is the codec emitters' —
         * they are the one AST-level path left in this backend (ADR-0021) — and what this emitter
         * knows that they do not is which names are bound to which slots. So the environment
         * crosses and the elaboration does not: a body, an invariant and a rule reach this emitter
         * as the Core the checker made (issue #1080).
         */
        CheckContext context() {
            // What each field holds is read off the world here, for the reason the context this
            // takes its other answers from reads what a name wraps off it: this backend is handed
            // no answer of the compilation's to read either from.
            return new CheckContext(symbols, new DeclarationAccess(ctx.published, ctx.kinds,
                    ctx.inners, EffectiveFieldTypes.asWritten(symbols),
                    FieldLayout.asWritten(symbols), ctx.sums, ctx.listed,
                    EnumerationListings.asWritten(symbols, ctx.kinds, ctx.sums),
                    BehaviorAnswers.NONE),
                    ReachedValueLocations.NOT_HELD, data, reqSigs());
        }

        /**
         * Reads a field onto the stack through the data's accessor. A data is a record, so its backing
         * field is private and the accessor is the read — for a data of this module as much as for an
         * imported one, whose field is out of reach across the module = package boundary anyway
         * (spec §field-visibility, §jvm-product).
         */
        private void emitFieldRead(CodeBuilder code, TypeSymbol ownerName, String field, Type ft) {
            MethodTypeDesc mtd = MethodTypeDesc.of(jvmType(ft));
            String accessor = SoutherJvmAbi.fieldName(field);
            if (symbols.declaredNode(ownerName) instanceof Hir.SumData) {
                // a field every case spreads is declared on the sum's sealed interface (issue #160)
                code.invokeinterface(cd(ownerName), accessor, mtd);
            } else {
                code.invokevirtual(cd(ownerName), accessor, mtd);
            }
        }

        /** Opens a single-value newtype on the stack to its underlying value (recursively, so a
         * newtype over a newtype reaches the base primitive), returning that value's type; leaves a
         * non-newtype operand untouched. Used so comparison operators read the value a newtype wraps. */
        private Type unwrapNewtypeValue(Type t) {
            if (t instanceof Type.Ref ref
                    && symbols.declaredNode(ref.name()) instanceof Hir.Data d && d.newtype()) {
                Type inner = fieldTypes(d).get(NewtypeInners.THE_ONE_VALUE);
                if (inner != null) {
                    emitFieldRead(code, ref.name(), NewtypeInners.THE_ONE_VALUE, inner);
                    return unwrapNewtypeValue(inner);
                }
            }
            return t;
        }

        private static String captureField(int i) {
            return "c" + i;
        }

        /** Generates a synthetic {@code Fn} class for an escaping lambda: captured free variables become
         * {@code final} fields set by the constructor, and the body compiles into {@code apply}, which
         * unboxes its arguments from the {@code Object[]} and boxes its result (spec §blocks). */
        private byte[] generateLambdaClass(ClassDesc cd, List<Core.Binder> params, Core body,
                                           List<Type> paramTypes,
                                           List<Core.Read> captures,
                                           List<ValueName.Behavior> injectedNames) {
            // The lambda is a class of its own, so it keeps the behaviors it calls in fields of its
            // own — at its own positions, which are not the enclosing class's.
            InjectionSlots carried = InjectionSlots.of(injectedNames, ctx);
            return ctx.build(cd, cb -> {
                cb.withFlags(ClassFile.ACC_FINAL | ClassFile.ACC_SUPER);
                cb.withInterfaceSymbols(CD_Fn);
                for (int i = 0; i < captures.size(); i++) {
                    cb.withField(captureField(i), jvmType(captures.get(i).type()),
                            ClassFile.ACC_PRIVATE | ClassFile.ACC_FINAL);
                }
                for (InjectionSlots.Slot slot : carried.all()) {   // what requiredCall reads
                    cb.withField(slot.fieldName(), slot.type(),
                            ClassFile.ACC_PRIVATE | ClassFile.ACC_FINAL);
                }
                List<ClassDesc> ctor = new ArrayList<>();
                for (Core.Read c : captures) {
                    ctor.add(jvmType(c.type()));
                }
                for (InjectionSlots.Slot slot : carried.all()) {
                    ctor.add(slot.type());
                }
                cb.withMethodBody("<init>", MethodTypeDesc.of(ConstantDescs.CD_void, ctor.toArray(new ClassDesc[0])),
                        ClassFile.ACC_PUBLIC, code -> {
                    code.aload(0);
                    code.invokespecial(CD_Object, "<init>", MTD_void);
                    int slot = 1;
                    for (int i = 0; i < captures.size(); i++) {
                        Type ct = captures.get(i).type();
                        code.aload(0);
                        load(code, slot, ct);
                        code.putfield(cd, captureField(i), jvmType(ct));
                        slot += width(ct);
                    }
                    for (InjectionSlots.Slot carriedSlot : carried.all()) {
                        code.aload(0);
                        code.aload(slot);
                        code.putfield(cd, carriedSlot.fieldName(), carriedSlot.type());
                        slot += 1;
                    }
                    code.return_();
                });
                if (captures.isEmpty() && injectedNames.isEmpty()) {
                    // Captures are this class's only fields, so capturing nothing makes it stateless
                    // and one instance per lambda site is enough. Two sites never share one, and
                    // Souther has no function equality, so this is unobservable. Package-private:
                    // every use site is in the module's own package.
                    emitSharedInstance(cb, cd, 0);
                }
                cb.withMethodBody("apply", MTD_Fn_apply, ClassFile.ACC_PUBLIC, code -> {
                    // Slot 0 is this, slot 1 the Object[] args. A lambda lifted out of a body is
                    // still that body's forks.
                    BodyGen g = new BodyGen(ctx, code, null, cd, 2, places);
                    if (!injectedNames.isEmpty()) {
                        // the captured behaviors live in this closure's own fields; requiredCall reads
                        // `this.<name>`, so route them the same way the enclosing behavior does
                        g.requireds(new HashSet<>(injectedNames), carried);
                    }
                    for (int i = 0; i < paramTypes.size(); i++) {
                        Type pt = paramTypes.get(i);
                        int s = g.slot(pt);
                        code.aload(1);
                        pushInt(code, i);
                        code.aaload();
                        unbox(code, pt, s);
                        g.bind(params.get(i), s, pt);
                    }
                    for (int i = 0; i < captures.size(); i++) {
                        Core.Read c = captures.get(i);
                        int s = g.slot(c.type());
                        code.aload(0);
                        code.getfield(cd, captureField(i), jvmType(c.type()));
                        store(code, s, c.type());
                        g.bind(c.binding(), c.name(), s, c.type());
                    }
                    box(code, g.emitValue(body, null));
                    code.areturn();
                });
            });
        }

        /**
         * Emits {@code e} in tail position: every path ends in an {@code areturn}.
         *
         * <p>Constructing an invariant-bearing data goes through {@code __construct}, which checks the
         * invariant and returns a {@code Result}; {@code ConstraintViolation.orThrow} turns that into
         * either the value (returned) or a thrown {@code ConstraintViolation} — an invariant violation
         * aborts rather than riding an output case (spec §algebraic-types, §violation-destination).
         * Because a desugared {@code guard} (spec §guard) is an {@code if} whose branches are tail,
         * this is reached for constructions on both sides of a guard — there is no second, unchecked
         * construction path.
         *
         * <p>{@code expected} is the declared return/output type of the body being emitted: it is
         * threaded to a tail-position fold the same way {@link #genExpr} threads it in value
         * position, so a fold over an empty-collection seed materialises its step at the accumulator
         * type the checker pinned rather than a bottom. Null when no declared type is in scope.
         */
        void emitTail(Core e, ClassDesc cdB, Set<ValueName.Behavior> requiredNames,
                      Type expected) {
            emitLine(e);
            // Where an application answers, the answer is recorded as a value, and in tail position
            // a node that answers with one of its parts never has its value in one place: each part
            // returns on its own. So it is worked out as a value and returned.
            if (answers(e)) {
                Type rt = emitValue(e, expected);
                box(code, rt);
                returnValue();
                return;
            }
            switch (e) {
                case Core.LetIn li -> {
                    Type vt = li.value().type();
                    emitValue(li.value(), vt);
                    storeLet(li, vt);
                    emitLine(li);   // re-pin: a bound value may have moved the line off the call
                    emitTail(li.body(), cdB, requiredNames, expected);
                }
                case Core.If iff -> {
                    genExpr(iff.cond());
                    Label elseL = code.newLabel();
                    code.ifeq(elseL);
                    Consumer<Core> tail = body -> emitTail(body, cdB, requiredNames, expected);
                    arm(iff, 0, List.of(iff.then(), iff.els()), tail, true);
                    code.labelBinding(elseL);
                    arm(iff, 1, List.of(iff.then(), iff.els()), tail, true);
                }
                // Both branches stay in tail position, so a self-recursive helper guarded by an
                // attempt loops exactly as one guarded by a plain condition does. Falling through to
                // the value emitter would leave the recursive call a real call and grow the stack.
                case Core.IfConstructed ic -> {
                    Attempt a = emitAttempt(ic);
                    bind(ic.binder(), a.slot(), ic.construct().type());
                    arm(ic, 0, armsOf(ic), body -> emitTail(body, cdB, requiredNames, expected),
                            true);
                    code.labelBinding(a.elseLabel());
                    // Each departure is in tail position too, so it returns on its own and needs no
                    // jump past the ones emitted after it.
                    emitDepartures(ic, a,
                            body -> emitTail(body, cdB, requiredNames, expected),
                            null);
                }
                case Core.Match m -> emitTailMatch(m, cdB, requiredNames, expected);
                // What it holds is in tail position: the value returned is the value it holds.
                case Core.Widen w ->
                        emitTail(w.value(), cdB, requiredNames, expected);
                case Core.Call call when tcoName != null && call.name().equals(tcoName)
                        && call.args().size() == tcoParams.size() -> emitSelfTailCall(call);
                case Core.Construct nd when DataChecker.isInvariantBearing(nd.typeName(), symbols) -> {
                    SequencedMap<String, Type> flds = fieldTypes((Hir.Data) symbols.declaredNode(nd.typeName()));
                    emitFieldValues(flds, nd.values());
                    emitLine(nd);   // re-pin: a field init may have moved the line off the construction
                    invoke(ctx.constructionInside(nd.typeName()));
                    refusedAt(nd);
                    returnValue();
                }
                // None of these answers with one of its parts, so what it answers is computed as a
                // value and returned. Every construct is named on one side or the other: one added
                // to Core does not compile here until it is placed.
                case Core.Int _, Core.Decimal _, Core.Str _, Core.Bool _, Core.Temporal _,
                     Core.Read _, Core.UnitValue _, Core.MaterialisedValue _, Core.Neg _,
                     Core.FieldAccess _, Core.FieldProjection _, Core.Binary _, Core.Call _,
                     Core.PreservedCall _, Core.Apply _, Core.Block _, Core.ListLit _,
                     Core.OptionSome _, Core.OptionNone _, Core.Tuple _, Core.TupleGet _,
                     Core.Construct _, Core.Unreachable _ -> {
                    Type rt = emitValue(e, expected);
                    box(code, rt);
                    returnValue();
                }
            }
        }

        /**
         * Returns the Souther value on the stack as a member of the declared output union: a member
         * this module declared is the member itself, any other is put into its bridge case. The
         * dispatch runs over the union's members, which are known here, so nothing is guessed from
         * the value alone.
         */
        private void returnValue() {
            ResultBoundary.inject(code, ctx, injectMembers, slot(Type.NOTHING));
        }

        /** Marks the entry of a self-tail-recursive helper. The parameters are already bound to their
         * slots; a later tail-position self-call jumps back here after reassigning them, so the helper
         * loops instead of recursing (see {@link #emitTail} and {@link #emitSelfTailCall}). */
        void beginSelfRecursion(String name, List<Core.Binder> params) {
            this.tcoName = name;
            this.tcoParams = params;
            this.tcoEntry = code.newLabel();
            code.labelBinding(tcoEntry);
        }

        /** A tail-position call to the helper being emitted: recompute the arguments — each still reads
         * the current parameter slots — then overwrite the slots and loop. Arguments are pushed
         * left-to-right and stored in reverse so no slot is overwritten before every argument has been
         * read (e.g. {@code loop(acc + n, n - 1)} reads both {@code acc} and {@code n}). */
        private void emitSelfTailCall(Core.Call call) {
            List<Var> params = new ArrayList<>(tcoParams.size());
            for (Core.Binder p : tcoParams) {
                params.add(locals.get(p.binding()));
            }
            for (int i = 0; i < call.args().size(); i++) {
                standAs(emitArgument(call, i), params.get(i).type());
            }
            for (int i = call.args().size() - 1; i >= 0; i--) {
                store(code, params.get(i).slot(), params.get(i).type());
            }
            countOneStep();
            code.goto_(tcoEntry);
        }

        /** One counted point — see {@link CodegenContext#countOneStep}. */
        private void countOneStep() {
            ctx.countOneStep(code);
        }

        /** Pushes what each field is given, in the order the construction holds them — which is
         * declaration order, and which a construction settled when it was built (ADR-0021). Nothing
         * is worked out here: a field a spread supplied holds the read of it, like any other value. */
        void emitFieldValues(Map<String, Type> fields, List<Core.FieldValue> values) {
            for (Core.FieldValue given : values) {
                // push the field's declared type so a field valued by a fold over an empty seed
                // materialises its step closure at the field's type (issue #70)
                genExpr(given.value(), fields.get(given.field()));
            }
        }

        /** Builds an ArrayList of the literal's elements and returns it immutably. An empty {@code []}
         * adopts a pushed-down list type, as {@code Map.empty}/{@code Set.empty} do and as the checker
         * already does: a written {@code let xs: List<Int> = []} otherwise emits at {@code List<_>},
         * and reading an element back unboxes the bottom (issue #74). */
        private void listLit(Core.ListLit lit) {
            code.new_(CD_ArrayList);
            code.dup();
            code.invokespecial(CD_ArrayList, "<init>", MTD_void);
            for (Core el : lit.elements()) {
                code.dup();
                box(code, emitValue(el, null));
                code.invokevirtual(CD_ArrayList, "add", MTD_ArrayList_add);
                code.pop();
            }
            code.invokestatic(CD_List, "copyOf", MTD_List_copyOf, true);
        }

        /** Builds a tuple {@code (e1, e2, ...)}, boxing each element (ADR-0036). The elements go into
         * an array and the array is handed to {@code Tuple.of}, which takes ownership of it: it was
         * built one instruction earlier and nothing else holds it. A pushed-down tuple type reaches
         * each element, as it does in the checker, so a written {@code (Map<String, Int>,
         * List<String>)} seed materialises at those types (issue #74). */
        private void tuple(Core.Tuple t) {
            if (t.elements().size() == 2) {
                // the arity every fold-carried tuple has: built outright, with no array between
                code.new_(CD_TuplePair);
                code.dup();
                box(code, emitValue(t.elements().get(0), null));
                box(code, emitValue(t.elements().get(1), null));
                code.invokespecial(CD_TuplePair, "<init>", MTD_TuplePair_init);
                return;
            }
            pushInt(code, t.elements().size());
            code.anewarray(CD_Object);
            for (int i = 0; i < t.elements().size(); i++) {
                code.dup();
                pushInt(code, i);
                box(code, emitValue(t.elements().get(i), null));
                code.aastore();
            }
            code.invokestatic(CD_Tuple, "ofOwned", MTD_Tuple_ofOwned, true);
        }

        /** Reads a tuple element by index, cast back to the element's type. */
        private void tupleGet(Core.TupleGet tg) {
            genExpr(tg.tuple());
            if (tg.tuple().type() instanceof Type.TupleOf tu && tu.elements().size() == 2) {
                code.getfield(CD_TuplePair, tg.index() == 0 ? "first" : "second", CD_Object);
            } else {
                pushInt(code, tg.index());
                code.invokeinterface(CD_Tuple, "get", MTD_Tuple_get);
            }
            castFromObject(code, tg.type());
        }

        /**
         * Records that this comparison produced a value and which value it was, where it is one a
         * guard's condition is made of.
         *
         * <p>After the value and not before it. What a boundary is met by is the comparison having
         * answered, and an operand can abort on the way — {@code x /= 0 && 100 / x > 1} is why the
         * operators stop when the answer is settled in the first place. A probe in front of the
         * emission would record a comparison that never produced anything as one that did.
         *
         * <p>The value itself is handed over, copied off the stack rather than recomputed. Which way
         * a comparison came out is not something the arm below it can say — a condition stops as soon
         * as it is settled — so anything that worked it out afterwards would be reasoning where the
         * value is right there. {@code comparisonMaterialize} has already brought it to an
         * {@code iconst_0} or {@code iconst_1}, so the copy is of a plain boolean and the original is
         * left exactly as the emission that follows expects it.
         *
         * <p>Absent is ordinary here, unlike an arm's: what has a site is every comparison of a
         * condition this plan instruments, and the emitter walks comparisons everywhere else too.
         */
        private void comparisonProbe(Core.Binary bin, int[] sides) {
            if (!probed(bin)) {
                return;
            }
            comparisonProbeAt(ctx.comparisonSiteOf(bin).orElseThrow(), sides);
        }

        /** Whether a run through the comparison {@code bin} is recorded. */
        private boolean probed(Core.Binary bin) {
            return places != Places.NUMBERED_NOWHERE && ctx.measuring()
                    && ctx.comparisonSiteOf(bin).isPresent();
        }

        /**
         * The right side of a comparison of two whole numbers whose left side is on the stack,
         * pushed after it — each kept in a slot on the way where {@code keep} says the run is
         * recorded, so that the probe after the comparison hands both over ({@link Compared}).
         *
         * @return the two slots, left then right; null where nothing was kept
         */
        private int[] rightOfTwoWholeNumbers(Comparison comparison, boolean keep) {
            if (!keep) {
                operand(comparison, comparison.right());
                return null;
            }
            int left = slot(Type.INT);
            code.lstore(left);
            operand(comparison, comparison.right());
            int right = slot(Type.INT);
            code.lstore(right);
            code.lload(left);
            code.lload(right);
            return new int[] {left, right};
        }

        /**
         * Records which way an application of one of the language's operations answered, where the
         * node just emitted is where an application the model states answers.
         *
         * <p>After the value, for the reason a comparison's is: the application answered only once
         * its value is on the stack. That value is the truth the node works out, so it is copied
         * off as it stands.
         *
         * <p>A node that is itself a comparison the plan numbers was recorded where the comparison
         * was, at the same place; recording it here too would be the one place written twice.
         */
        private void answerProbe(Core e) {
            if (places != Places.COUNTED || !ctx.measuring()
                    || ctx.comparisonSiteOf(e).isPresent()) {
                return;
            }
            ctx.answerSiteOf(e).ifPresent(this::comparisonProbeAt);
        }

        /** Whether {@code e} is where an application the model states answers, in a build that
         *  records it. */
        private boolean answers(Core e) {
            return places == Places.COUNTED && ctx.measuring() && ctx.answerSiteOf(e).isPresent();
        }

        /**
         * The call itself, written for the place a run through this truth is recorded at.
         *
         * <p>The number is asked of the place twice for the one act: the emitter records that it
         * wrote this number, and writes it into the instruction. What the instruction carries is a
         * number and nothing else — a probed class has no numbering to ask what it addresses.
         */
        private void comparisonProbeAt(ConditionOutcomeSite site) {
            comparisonProbeAt(site, null);
        }

        /**
         * The same, where {@code sides} holds the slots a comparison of two whole numbers kept its
         * sides in: the call then hands over the way it came out and what each side came to as
         * one visit — kept as the comparison worked them out, so handing them over works nothing
         * out again.
         */
        private void comparisonProbeAt(ConditionOutcomeSite site, int[] sides) {
            ctx.emitted(site.raw());
            int raw = site.raw();
            code.dup();
            if (sides == null) {
                code.loadConstant(raw);
                code.invokestatic(CD_Probe, "condition", MTD_Probe_condition);
                return;
            }
            code.lload(sides[0]);
            code.lload(sides[1]);
            code.loadConstant(raw);
            code.invokestatic(CD_Probe, "compared", MTD_Probe_compared);
        }

        /**
         * Arm {@code part} of {@code fork}: its probe, and the expression a run answers with there —
         * the arm's own, or a sibling's where the run asked for that sibling in its place.
         *
         * <p>The switch is in front of the arm's own expression and after its probe, so a run
         * through the arm is recorded as one whichever expression it then answers with, and a run
         * that asked for nothing goes through one call that answers {@code -1}. Each sibling is the
         * same emission the sibling gets in its own place, through {@code emit}; nothing about how
         * an arm's value reaches the code after the fork differs for the copy.
         *
         * @param bodies every arm's expression, by part
         * @param tail   whether each expression ends the method itself, so that nothing jumps past
         *               the ones emitted after it
         */
        private void arm(Core fork, int part, List<Core> bodies, Consumer<Core> emit,
                         boolean tail) {
            probe(fork, part);
            int[] carried = carrying > 0 || places != Places.COUNTED || !ctx.measuring()
                    || ctx.probesOf(fork)[part] == CoverageSites.NO_SITE
                    ? new int[0] : ctx.carriedAt(fork, part);
            if (carried.length == 0) {
                emit.accept(bodies.get(part));
                return;
            }
            code.loadConstant(ctx.probesOf(fork)[part]);
            code.invokestatic(CD_Intervention, "replacementAt", MTD_Intervention_replacementAt);
            Label own = code.newLabel();
            Label after = tail ? null : code.newLabel();
            List<SwitchCase> cases = new ArrayList<>();
            for (int sibling : carried) {
                cases.add(SwitchCase.of(sibling, code.newLabel()));
            }
            code.lookupswitch(own, cases);
            carrying++;
            try {
                for (SwitchCase each : cases) {
                    code.labelBinding(each.target());
                    emit.accept(bodies.get(each.caseValue()));
                    if (!tail) {
                        code.goto_(after);
                    }
                }
            } finally {
                carrying--;
            }
            code.labelBinding(own);
            emit.accept(bodies.get(part));
            if (!tail) {
                code.labelBinding(after);
            }
        }

        /**
         * Records that this arm ran, where this generation is one that measures.
         *
         * <p>Nothing before it on the stack and nothing after: an {@code int} constant in, nothing out.
         * So it can go at the head of any arm without the arm's own emission having to know it is
         * there. A measuring build and a shipping build differ by these calls and by the switches
         * {@link #arm} puts after them, and by nothing else.
         */
        private void probe(Core node, int arm) {
            if (places != Places.COUNTED || !ctx.measuring()) {
                return;
            }
            int site = ctx.probesOf(node)[arm];
            if (site == souther.compiler.coverage.CoverageSites.NO_SITE) {
                return;   // an arm that answers nothing is not one a row can be in
            }
            ctx.emitted(site);
            code.loadConstant(site);
            code.invokestatic(CD_Probe, "hit", MTD_Probe_hit);
        }

        /**
         * Binds the bytecode that follows to {@code e}'s source line, for the {@code LineNumberTable}
         * (spec §target-jdk). Every {@code Core} node keeps its {@code SourcePos}, so a runtime stack
         * trace — an invariant abort above all — points back to the {@code .sou} line. Consecutive
         * nodes on the same line (a subexpression tree, or a tail node re-lined by {@code genExpr})
         * collapse to one entry.
         *
         * <p>A node written in another text writes nothing. The class carries one
         * {@code SourceFile}, which is this module's, and a helper declared in another file of the
         * same compile keeps the positions it was written at — so its line is a line of a file this
         * class does not name, and the file it does name may be shorter than it. Leaving the entry
         * out is what the table has for saying so: the pc then falls under the entry before it,
         * which is a line of this class's own file because that is the only kind of line written
         * here.
         *
         * <p>Which entry stands there is the {@code let} the copy is the body of. The bindings an
         * expansion makes carry the call's own position, and between them and the copy the bound
         * value is emitted — an argument written on its own line binds that line, and the copy binds
         * nothing to move it back. So the call is bound again before the body, which is the same
         * re-pin a construction does once its fields are on the stack. Binding it where the body
         * binds a line of its own costs nothing: two lines at one offset are one entry, the last.
         */
        private void emitLine(Core e) {
            PhysicalPos sits = ctx.sits(e.pos());
            int line = sits == null ? 0 : sits.line();
            if (line > 0 && line != lastEmittedLine) {
                code.lineNumber(line);
                lastEmittedLine = line;
            }
        }

        /**
         * Emits a Core expression — the single expression emitter (ADR-0021); every node kind is
         * handled here. A {@code let} whose value is a runtime-selected function still asks the
         * type checker (which works on the AST) whether the value is such a function and for its
         * parameter types, so those calls go through the tree the checker reads: Core is untyped and type
         * inference lives in the checker, so the backend reuses it rather than re-deriving types.
         */
        Type genExpr(Core e) {
            return genExpr(e, null);
        }

        /**
         * Emits {@code e} and yields its type: the one the checker decided, read off the node
         * (issue #81). Nothing here derives a type of its own — where a type drives the emission
         * (which instruction, which descriptor, which slot), it is read from the node that carries it.
         *
         * <p>{@code expected} mirrors the checker's bidirectional pass (issue #70): it is pushed into
         * a fold call so codegen materialises the step closure at the same accumulator type the
         * checker validated. Only the passthrough arms (if/let/match/call) forward it.
         */
        Type genExpr(Core e, Type expected) {
            WhatARunMayEndFor.Endings ends = whatMayEndARunAt(e);
            if (ends.endsNone()) {
                return emitted(e, expected);
            }
            boolean itself = ends instanceof WhatARunMayEndFor.Endings.Known;
            Label start = code.newLabel();
            Label end = code.newLabel();
            Label left = code.newLabel();
            Label after = code.newLabel();
            code.labelBinding(start);
            Type out = emitted(e, expected);
            code.labelBinding(end);
            Optional<TextsOfModules.WrittenAt> at = ctx.writtenAt(e.pos());
            if (itself && at.isPresent()) {
                placed(at.get());
                code.invokestatic(CD_StepsGotPast, "passed", MTD_passed);
            }
            code.goto_(after);
            code.labelBinding(left);
            if (itself) {
                writtenAt(e.pos());
            } else {
                code.aconst_null();
                code.loadConstant(0);
                code.loadConstant(0);
            }
            code.invokevirtual(CD_ConstraintViolation, "placedAt", MTD_placedAt);
            code.athrow();
            code.exceptionCatch(start, end, left, CD_ConstraintViolation);
            code.labelBinding(after);
            return out;
        }

        /**
         * What {@code e} itself may end a run for, where this generation says where runs stop; that
         * it ends none where it does not say, or {@code e} is an {@code unreachable}, which says
         * where it is reached.
         *
         * <p>Which steps may end a run is {@link WhatARunMayEndFor#itself}'s, read of the step and
         * not of what it is made of: what it is made of is a step of its own, emitted inside this
         * one, which says it ended the run first as the run leaves it. A step that ends a run for
         * a reason that is known says where it is written, or that it is written nowhere this
         * compilation holds laid out. One that may end a run for what is not known here — a call
         * into another declaration's body, a function applied, a construction — says only that
         * the run ended inside it, at a step it cannot name: the step was in code that may not say
         * where it is, and it is not this one, which the run never finished working out. A
         * construction's refusal carries its own place, and nothing said here moves it.
         */
        private WhatARunMayEndFor.Endings whatMayEndARunAt(Core e) {
            return (!ctx.sayingWhereRunsStop() || Core.withoutStanding(e) instanceof Core.Unreachable)
                    ? new WhatARunMayEndFor.Endings.Known(AbortSet.NONE)
                    : WhatARunMayEndFor.itself(e);
        }

        /** Pushes the module, line and column of {@code at}. */
        private void placed(TextsOfModules.WrittenAt at) {
            code.loadConstant(at.module());
            code.loadConstant(at.sits().line());
            code.loadConstant(at.sits().column());
        }

        /** Emits {@code e} and yields its type, saying nothing of where a run stops. */
        private Type emitted(Core e, Type expected) {
            if (e.type() == null) {
                throw new IllegalStateException("this node reached the emitter untyped: "
                        + e.getClass().getSimpleName() + " at " + e.pos());
            }
            emitLine(e);
            switch (e) {
                // A call a representation kept standing for an analysis to read. Refused by what the
                // node is, not by whether the operation is one this emitter knows: the tree this
                // emits from keeps none, and one arriving means it was handed another tree.
                case Core.PreservedCall p -> throw p.unexpectedIn("the emitter");
                case Core.Int x -> code.loadConstant(x.value());
                // A literal is a constant of the class it is written in, and is loaded as one: a
                // dynamic constant the JVM resolves once, by running the BigDecimal constructor
                // on the spelling, and answers from the constant pool thereafter. Constructing it
                // where it stands would parse the spelling on every evaluation, and a literal in
                // the step of a fold is evaluated once per element.
                case Core.Decimal x -> code.ldc(DynamicConstantDesc.ofNamed(
                        ConstantDescs.BSM_INVOKE, "decimal", CD_BigDecimal,
                        MethodHandleDesc.ofConstructor(CD_BigDecimal, CD_String),
                        x.value().toString()));
                case Core.Str x -> code.loadConstant(x.value());
                case Core.Bool x -> {
                    if (x.value()) code.iconst_1(); else code.iconst_0();
                }
                case Core.Temporal t -> temporal(t);
                case Core.Read v -> {
                    Var var = locals.get(v.binding());
                    if (var == null) {
                        throw new IllegalStateException("unbound identifier `" + v.name() + "`");
                    }
                    load(code, var.slot(), var.type());
                }
                // a unit type has exactly one value, and naming it is that value (spec §unit-data).
                // Which unit is on the node: a body expanded in from another module's published
                // helper names that module's unit, which this module need not declare at all — and,
                // if it declares one spelled the same, is not the same unit.
                case Core.UnitValue u -> loadSharedInstance(code, cd(u.data()));
                // Negating a Decimal or a Rational goes to the runtime that owns its arithmetic, as
                // the binary operators do (ADR-0112); both are total there, since neither changes
                // scale nor exponent. Int is not: the smallest Int has no positive counterpart, so
                // its negation goes through the same overflow-checked runtime as `+ - *` rather than
                // the host's own (unchecked) `lneg` (spec §stdlib-int).
                case Core.Neg n -> {
                    Type negated = genExpr(n.operand());
                    if (negated == Type.DECIMAL) {
                        ctx.callRuntime(code, CD_DecimalMath, "negate",
                                MethodTypeDesc.of(CD_BigDecimal, CD_BigDecimal), Work.CHECKPOINTED);
                    } else if (negated == Type.RATIONAL) {
                        ctx.callRuntime(code, CD_RationalMath, "negate", MTD_ratNegate, Work.CHECKPOINTED);
                    } else {
                        code.invokestatic(CD_IntMath, "negateExact", MTD_intNegate);
                    }
                }
                case Core.FieldAccess fa -> {
                    Type targetType = genExpr(fa.target());
                    emitFieldRead(code, ((Type.Ref) targetType).name(), fa.field(), fa.type());
                }
                // What reading a type's guarantees reaches a value by. What is emitted reads a field
                // an access at a time.
                case Core.FieldProjection p -> throw p.unexpectedIn("the emitter");
                case Core.If iff -> {
                    Type want = shapeOf(iff, expected);
                    fork(iff, arm -> genExpr(arm, want));
                }
                case Core.IfConstructed ic -> {
                    Type want = shapeOf(ic, expected);
                    attempt(ic, arm -> genExpr(arm, want));
                }
                case Core.OptionSome s -> {
                    // `Option.some` takes the value as an Object, so a primitive element boxes here
                    // the way a list element does.
                    genExpr(s.value());
                    JvmTypes.box(code, s.value().type());
                    code.invokestatic(CD_Option, "some",
                            MethodTypeDesc.of(CD_Option, ConstantDescs.CD_Object), true);
                }
                case Core.OptionNone _ ->
                        code.invokestatic(CD_Option, "none", MethodTypeDesc.of(CD_Option), true);
                // What the position asks for is handed on and nothing more. Standing as a type is
                // not a position stating one: an `unreachable` a comparison or an operator is
                // handed still has nothing that says what it leaves, whatever the checker let it
                // stand as.
                case Core.Widen w -> standAs(genExpr(w.value(), expected), w.type());
                case Core.Unreachable u -> unreachable(u, expected);
                // A build in the tree an analysis reads. What is emitted calls the value's method.
                case Core.MaterialisedValue m -> throw new IllegalStateException(
                        "the tree that is emitted holds no build of a value, and this holds one of "
                                + m.value());
                case Core.ListLit lit -> listLit(lit);
                case Core.Tuple t -> tuple(t);
                case Core.TupleGet tg -> tupleGet(tg);
                case Core.Binary bin -> {
                    if (binary(bin) instanceof Compared compared) {
                        comparisonProbe(bin, compared.sides());
                    }
                }
                case Core.Construct nd -> construct(nd);
                case Core.Match m -> {
                    Type want = shapeOf(m, expected);
                    match(m, arm -> genExpr(arm, want));
                }
                case Core.Call c -> call(c);
                case Core.Apply a -> applyFn(a, (Type.FnOf) a.fn().type());
                case Core.LetIn li -> {
                    // a `let` outside tail position: bind, then value the body
                    Type vt = li.value().type();
                    emitValue(li.value(), vt);
                    storeLet(li, vt);
                    emitLine(li);   // re-pin: a bound value may have moved the line off the call
                    genExpr(li.body(), expected);
                }
                // A block is expanded where it is applied, and a position that keeps one asks for it
                // through emitValue; one reaching here was handed to a position that does neither.
                case Core.Block _ -> throw new IllegalStateException("a block is not a value");
            }
            answerProbe(e);
            // `unreachable` is typed Never, and what is on the stack is the shape the position asked
            // for, so that is what the caller is told is there.
            if (e instanceof Core.Unreachable && expected != null && !(expected instanceof Type.Never)) {
                return expected;
            }
            return e.type();
        }

        private Type shapeOf(Core e, Type expected) {
            return Core.shapeOf(e, expected);
        }

        /**
         * {@code unreachable "reason"}: the abort, and the shape the position it stands in holds.
         *
         * <p>The abort is a call rather than an {@code athrow} so that the arm leaves a value where
         * its siblings leave one, and the code around it verifies as any other arm's does. The shape
         * is what the position asked for, or what the checker recorded when it asked for nothing;
         * neither leaves one where {@code Never} survives to here, and that position is refused
         * rather than emitted.
         */
        private void unreachable(Core.Unreachable u, Type expected) {
            Type shape = u.shapeAt(expected);
            if (shape instanceof Type.Never) {
                throw CompileException.of(Diagnostic
                                .at(u.pos(), "unreachable".length())
                                .hint(new NameMessage.WriteItWhereTheTypeIsStated()).say(new NameMessage.NothingSaysWhatThisPositionHolds()).build());
            }
            code.loadConstant(abortMessage(u));
            reachedAt(u);
            code.invokestatic(CD_UnreachableReached, "reached", MTD_reached);
            castFromObject(code, shape);
        }

        /**
         * Pushes where {@code u} is written, for the abort to carry beside its message
         * ({@link #writtenAt}).
         *
         * <p>Where it is written, and not where this class's line table could put it, for the
         * reason a refused construction's site is ({@link #refusedAt}).
         */
        private void reachedAt(Core.Unreachable u) {
            writtenAt(u.pos());
        }

        /**
         * Pushes where {@code place} is written: the module whose text it is in and the line and
         * column there, or no module and a line of nought where this compilation holds no such
         * place ({@link CodegenContext#writtenAt}), which the runtime reads as no place.
         */
        private void writtenAt(SourcePos place) {
            Optional<TextsOfModules.WrittenAt> at = ctx.writtenAt(place);
            if (at.isPresent()) {
                placed(at.get());
            } else {
                code.aconst_null();
                code.loadConstant(0);
                code.loadConstant(0);
            }
        }

        /**
         * What the abort says: the reason the model wrote, and the line and column it wrote it at.
         *
         * <p>No file name. This compiler is not given one — a generated class's {@code SourceFile}
         * is derived from its module name rather than threaded down from a path — and deriving one
         * here would name a file that need not exist. A reader at run time has the frame's own file
         * and line; a reader of E1911 has the row's place beside this one.
         *
         * <p>Which is why an {@code unreachable} that came in with an inlined helper of another file
         * says its reason and no numbers. A place with no file beside it is read against the frame's,
         * and the frame's file is this class's — so a line of the helper's file put here would be
         * read as a line of this one. The reason is what the model wrote and stands on its own; the
         * helper's module and its line there travel beside the message as data ({@link #reachedAt}),
         * where nothing reads them against the frame.
         */
        private String abortMessage(Core.Unreachable u) {
            PhysicalPos sits = ctx.sits(u.pos());
            return sits == null ? u.reason() : u.reason() + " (" + sits + ")";
        }

        /** An {@code if} outside tail position, each branch emitted by {@code arm}, the two joining
         *  after the second. Which branch a row took is the plan's to be told about whatever the
         *  branches answer with. */
        private void fork(Core.If iff, Consumer<Core> arm) {
            genExpr(iff.cond());
            Label elseL = code.newLabel();
            Label end = code.newLabel();
            code.ifeq(elseL);
            arm(iff, 0, List.of(iff.then(), iff.els()), arm, false);
            code.goto_(end);
            code.labelBinding(elseL);
            arm(iff, 1, List.of(iff.then(), iff.els()), arm, false);
            code.labelBinding(end);
        }

        /** A match's arms by part. */
        private static List<Core> armsOf(Core.Match m) {
            List<Core> bodies = new ArrayList<>();
            for (Core.Case each : m.cases()) {
                bodies.add(each.body());
            }
            return bodies;
        }

        /** An attempt's arms by part: what follows it, and then each departure. */
        private static List<Core> armsOf(Core.IfConstructed ic) {
            List<Core> bodies = new ArrayList<>();
            bodies.add(ic.then());
            for (Core.ElseArm each : ic.els()) {
                bodies.add(each.body());
            }
            return bodies;
        }

        /** An attempt outside tail position, what follows it and each departure emitted by
         *  {@code arm}, all joining after the last. */
        private void attempt(Core.IfConstructed ic, Consumer<Core> arm) {
            Attempt a = emitAttempt(ic);
            Label end = code.newLabel();
            bind(ic.binder(), a.slot(), ic.construct().type());
            arm(ic, 0, armsOf(ic), arm, false);
            code.goto_(end);

            code.labelBinding(a.elseLabel());
            emitDepartures(ic, a, arm, end);
            code.labelBinding(end);
        }

        /** A {@code match} outside tail position, each arm's body emitted by {@code arm}, the arms
         *  joining after the last. */
        private void match(Core.Match m, Consumer<Core> arm) {
            Type st = genExpr(m.scrutinee());
            int sSlot = slot(st);
            store(code, sSlot, st);
            Label end = code.newLabel();
            for (int i = 0; i < m.cases().size(); i++) {
                Core.Case c = m.cases().get(i);
                Label nextCase = code.newLabel();
                // A case binding is scoped to its arm: save any outer binding it shadows and restore it
                // after the arm, or a later arm reusing the name would resolve to this arm's slot.

                emitCaseGuard(c, sSlot, st, nextCase);
                arm(m, i, armsOf(m), arm, false);
                if (c.binder() != null) {
                }
                code.goto_(end);
                code.labelBinding(nextCase);
            }
            emitMatchFallthrough();
            code.labelBinding(end);
        }

        /** Emits {@code match} in tail position: each arm body is emitted through {@link #emitTail}, so
         * a tail-position self-call inside an arm (as a self-hosted fold makes, matching {@code
         * List.get}) loops rather than recursing. Each arm returns (or tail-loops), so no join label is
         * needed — the next arm's dispatch follows its predecessor's {@code nextCase}. */
        private void emitTailMatch(Core.Match m, ClassDesc cdB,
                                   Set<ValueName.Behavior> requiredNames, Type expected) {
            Type st = genExpr(m.scrutinee());
            int sSlot = slot(st);
            store(code, sSlot, st);
            for (int i = 0; i < m.cases().size(); i++) {
                Core.Case c = m.cases().get(i);
                Label nextCase = code.newLabel();
                // A case binding is scoped to its arm (see {@link #match}): restore any outer binding it
                // shadows before the next arm's dispatch.

                emitCaseGuard(c, sSlot, st, nextCase);
                arm(m, i, armsOf(m), body -> emitTail(body, cdB, requiredNames, expected), true);
                if (c.binder() != null) {
                }
                code.labelBinding(nextCase);
            }
            emitMatchFallthrough();
        }

        /**
         * The dispatch and case binding for one {@code match} arm; on no match, jumps to
         * {@code nextCase}. Shared by value-position {@link #match} and tail-position
         * {@link #emitTailMatch} so the two stay in step.
         *
         * <p>What each selector tests and what the arm binds are read off the pattern the checker
         * resolved. Nothing here asks whether the subject was an optional or what a case name means:
         * a carrier that is the value, one that wraps it, and one that holds nothing are three arms
         * of {@link Refinement}, and the emission follows the arm rather than working out which it
         * would have been.
         */
        private void emitCaseGuard(Core.Case c, int sSlot, Type st, Label nextCase) {
            CaseGen.jumpUnlessAny(code, ctx, c.pattern().selectors(), sSlot, nextCase);
            bindArm(c, sSlot, st);
        }

        /** Reads the arm's value out of the carrier and binds it, where the arm names it. An arm that
         *  binds nothing reads nothing: opening the carrier and casting what is under it would name
         *  the class of a value nobody asked for. */
        private void bindArm(Core.Case c, int sSlot, Type st) {
            // What is cast is asked of the arm: the same question is asked of it wherever it matters
            // which classes an emitted `match` names.
            Type cast = c.castOnBinding(st);
            switch (c.binding()) {
                case Core.ArmBinding.Unbound _ -> { }
                case Core.ArmBinding.Payload payload -> {
                    CaseGen.pushBound(code, payload.carrier(), sSlot);
                    int bslot = slot(cast);
                    unbox(code, cast, bslot);
                    bind(payload.binder(), bslot, cast);
                }
                case Core.ArmBinding.Selected selected -> {
                    if (cast == null) {
                        // nothing narrowed it: the value is the subject, where it already is
                        bind(selected.binder(), sSlot, st);
                        return;
                    }
                    // a data case binds the instance; a primitive case (e.g. Int) unboxes the value
                    code.aload(sSlot);
                    int bslot = slot(cast);
                    unbox(code, cast, bslot);
                    bind(selected.binder(), bslot, cast);
                }
            }
        }

        /** The unreachable tail of a {@code match}: it is exhaustive by construction (the checker), so
         * falling past every arm throws rather than returning a bogus value. */
        private void emitMatchFallthrough() {
            code.new_(CD_IllegalStateException);
            code.dup();
            code.invokespecial(CD_IllegalStateException, "<init>", MTD_void);
            code.athrow();
        }

        private void construct(Core.Construct nd) {
            Hir.Data owner = (Hir.Data) symbols.declaredNode(nd.typeName());
            SequencedMap<String, Type> flds = fieldTypes(owner);
            ClassDesc cdType = cd(nd.typeName());
            TypeSymbol.AtModule built = nd.typeName();
            // A type of another module is built through its checked entry: `new` reaches a constructor
            // that is not public, and the checked entry is the declared path either way.
            if (DataChecker.isInvariantBearing(built, symbols) || symbols.scope().isForeign(built)) {
                // In value position (a match arm, a non-tail let, a call argument, ...) the checked
                // construction goes through __construct just as it does in tail (see emitTail): the
                // invariant runs and orThrow either yields the value or aborts with a
                // ConstraintViolation. orThrow returns Object, so narrow it back to the value type.
                emitFieldValues(flds, nd.values());
                emitLine(nd);   // re-pin: a field init may have moved the line off the construction
                invoke(ctx.constructionInside(built));
                refusedAt(nd);
                code.checkcast(cdType);
                return;
            }
            MethodTypeDesc ctor = MethodTypeDesc.of(ConstantDescs.CD_void, fieldDescs(flds));
            if (!walksInside(nd)) {
                code.new_(cdType);
                code.dup();
                emitFieldValues(flds, nd.values());
                code.invokespecial(cdType, "<init>", ctor);
                return;
            }
            // A field built by a walk is built through a loop, and a value under construction may not
            // be live across a backwards branch: the reference `new` leaves is uninitialised until
            // `<init>`, and the verifier will not carry one over a jump. So the fields are built first
            // and held in slots, exactly as a newtype's single field already is, and the construction
            // itself is the straight line at the end.
            emitFieldValues(flds, nd.values());
            List<Type> fieldTypes = new ArrayList<>(flds.values());
            int[] held = new int[fieldTypes.size()];
            for (int i = fieldTypes.size() - 1; i >= 0; i--) {
                held[i] = slot(fieldTypes.get(i));
                store(code, held[i], fieldTypes.get(i));
            }
            code.new_(cdType);
            code.dup();
            for (int i = 0; i < fieldTypes.size(); i++) {
                load(code, held[i], fieldTypes.get(i));
            }
            code.invokespecial(cdType, "<init>", ctor);
        }

        /** Whether emitting {@code e} emits a loop — a fold, or the walk a fold that grows a collection
         *  became. What it decides is whether a value being constructed can stay on the stack while its
         *  fields are built. */
        private boolean walksInside(Core e) {
            if (e instanceof Core.Call c
                    && ((c.fn() instanceof Core.Reached r
                            && ctx.symbols.theWalk().operation().equals(r.denotes()))
                    || c.fn() == Core.Emitted.BUILD_LIST || c.fn() == Core.Emitted.BUILD_MAP)) {
                return true;
            }
            boolean[] found = {false};
            Core.forEachChild(e, child -> found[0] |= walksInside(child));
            return found[0];
        }

        /** Where an attempt's failing side continues, and the slot holding the value its success side
         * names. The binder is the caller's to scope, because how far the success branch reaches
         * differs between value and tail position. */
        private record Attempt(Label elseLabel, int slot, int resultSlot) {}

        /**
         * Emits an attempted construction up to its branch: the same {@code __construct} a plain
         * construction calls, with the {@code Result} branched on rather than handed to
         * {@code ConstraintViolation.orThrow}. The success value is left in the returned slot and the
         * Err side jumps to the returned label; the caller emits the two branches, which is where
         * value position and tail position part company.
         */
        private Attempt emitAttempt(Core.IfConstructed ic) {
            Core.Construct nd = ic.construct();
            SequencedMap<String, Type> flds = fieldTypes((Hir.Data) symbols.declaredNode(nd.typeName()));
            ClassDesc cdType = cd(nd.typeName());
            emitFieldValues(flds, nd.values());
            emitLine(ic);   // re-pin: a field init may have moved the line off the construction
            invoke(ctx.constructionInside(nd.typeName()));

            int rSlot = slot(Type.STRING);   // a reference slot, as the codecs take for the same Result
            code.astore(rSlot);
            code.aload(rSlot);
            code.instanceOf(CD_ResultErr);
            Label elseL = code.newLabel();
            code.ifne(elseL);

            int bound = slot(nd.type());
            code.aload(rSlot);
            code.checkcast(CD_ResultOk);
            code.invokevirtual(CD_ResultOk, "value", MTD_Object);
            code.checkcast(cdType);
            store(code, bound, nd.type());
            return new Attempt(elseL, bound, rSlot);
        }

        /**
         * Emits an attempt's departures at its else label. One departure naming no clause is the whole
         * of it — any failure is that value. Several are a lookup on the clause the {@code Result}
         * carries: the arms are compared in turn and one is left to fall through, so nothing is emitted
         * for the case where no clause matches. The checker has established there is none — every named
         * clause has an arm, and {@code | _ ->} is there exactly when clauses carry no name.
         *
         * <p>{@code end} is where a departure jumps once its value is built, or null in tail position,
         * where each departure returns instead.
         */
        private void emitDepartures(Core.IfConstructed ic, Attempt a, Consumer<Core> emit, Label end) {
            List<Core.ElseArm> arms = ic.els();
            // The attempt's own arm is 0, so a departure's number is one past where it sits.
            if (arms.size() == 1 && arms.get(0).clause().isEmpty()) {
                arm(ic, 1, armsOf(ic), emit, end == null);
                return;
            }
            code.aload(a.resultSlot());
            code.checkcast(CD_ResultErr);
            code.invokevirtual(CD_ResultErr, "error", MTD_Object);
            code.checkcast(CD_InvariantFailure);
            code.invokevirtual(CD_InvariantFailure, "clause", MTD_failureClause);
            int cSlot = slot(Type.STRING);
            code.astore(cSlot);
            // One arm is left to fall through, so it needs no comparison: the `| _ ->` where there is
            // one, and otherwise the last arm — with every clause named and answered, a failure that
            // matched none of the others is that one.
            int fallthrough = arms.size() - 1;
            for (int i = 0; i < arms.size(); i++) {
                if (arms.get(i).clause().isEmpty()) {
                    fallthrough = i;
                }
            }
            List<Label> labels = new ArrayList<>();
            for (int i = 0; i < arms.size(); i++) {
                if (i == fallthrough) {
                    labels.add(null);
                    continue;
                }
                Label armL = code.newLabel();
                labels.add(armL);
                // The clause is null for a rule declared without a name, so the constant is the
                // receiver of the comparison and the read value the argument.
                code.loadConstant(arms.get(i).clause().get());
                code.aload(cSlot);
                code.invokevirtual(CD_String, "equals", MTD_equalsObject);
                code.ifne(armL);
            }
            arm(ic, fallthrough + 1, armsOf(ic), emit, end == null);
            for (int i = 0; i < arms.size(); i++) {
                if (i == fallthrough) {
                    continue;
                }
                if (end != null) {
                    code.goto_(end);
                }
                code.labelBinding(labels.get(i));
                arm(ic, i + 1, armsOf(ic), emit, end == null);
            }
        }

        /**
         * Emits {@code orThrow} over the {@code Result} a checked construction left on the stack:
         * the value, or an abort naming {@code nd} by the module whose text it is written in and the
         * line and column it is written at there. A construction this compilation holds no laid-out
         * text for names none.
         *
         * <p>Where it is written, and not where this class's line table could put it: a body inlined
         * from another module's helper writes its constructions in that module's text, and the site
         * is data a reader of the run is handed, not a line of this class ({@link
         * CodegenContext#writtenAt}).
         */
        private void refusedAt(Core.Construct nd) {
            writtenAt(nd.pos());
            code.invokestatic(CD_ConstraintViolation, "orThrow", MTD_orThrowAt);
        }

        // --- the surface Intrinsics drives to emit a shipped primitive (ADR-0028) ---

        /** Boxes an {@code Int}/{@code Bool} on the stack for an erased ({@code Object}) runtime slot;
         * a no-op for a reference, which is already an {@code Object}. */
        void emitBox(Type type) {
            box(code, type);
        }

        void emitInvokeStatic(ClassDesc owner, String method, MethodTypeDesc desc) {
            code.invokestatic(owner, method, desc);
        }

        /** A call into the runtime, handing an evaluated class's checkpoint in where {@code work}
         *  says to ({@link CodegenContext#callRuntime}). */
        void emitRuntimeCall(ClassDesc owner, String method, MethodTypeDesc shipped, Work work) {
            ctx.callRuntime(code, owner, method, shipped, work);
        }

        /** Whether this generation counts, and so hands runtime calls a checkpoint. */
        boolean counting() {
            return ctx.counting();
        }

        /** The evaluation's checkpoint, on the stack. */
        void emitCheckpoint() {
            ctx.pushCheckpoint(code);
        }

        void emitInvokeVirtual(ClassDesc owner, String method, MethodTypeDesc desc) {
            code.invokevirtual(owner, method, desc);
        }

        /** Puts a function value on the stack as an {@code Fn}, at the parameter types the position
         * fixed. A kernel that applies a function needs one; see {@link Intrinsics.TakesAFunction}. */
        void emitFn(Core value, List<Type> paramTypes) {
            emitFunctionValue(value, paramTypes);
        }

        /**
         * Emits a call to a kernel.
         *
         * <p>What is written here is what a table row cannot say, and it is of two kinds. An
         * enumeration's order lives on its sum, and text's is not what a {@code java.lang.String}
         * compares by, so for those the ordered family is handed a comparator rather than reading a
         * {@code Comparable} off the value — the arm puts the comparator on the stack and the row
         * still says what is called with it. A partial Int division answers
         * a case rather than a number when its divisor is zero, so it emits a branch, which the row
         * shape of one call with one result has nowhere to put; those two are the whole of what this
         * emits itself, and {@code WRITTEN_OUT} is where they are named. {@code Decimal.divide} was
         * a third: it is an ordinary kernel now, and its zero divisor is answered by the runtime
         * that owns the operation (ADR-0112).
         *
         * <p>An ordered arm falls through to the table where its own condition does not hold — the
         * checker settled nothing to take a comparator off (an element the JVM already compares).
         * What no arm and no row answers is this backend being behind the library, which {@link
         * Intrinsics#emit} says.
         */
        private void kernel(Kernel kernel, Core.Call call) {
            if (call.settlement() instanceof Core.CallSettlement.AtKernel(
                    _, Core.KernelFact.OrderingSubject ordered)) {
                boolean pushed = comparatorFor(ordered);
                if (pushed) {
                    Intrinsics.emitWithComparator(this, kernel, call);
                    return;
                }
            }
            switch (kernel) {
                case INT_TRUNCATING_DIVIDE -> {
                    intDivide(call, true);
                    return;
                }
                case INT_TRUNCATING_REMAINDER -> {
                    intDivide(call, false);
                    return;
                }
                case STRING_MATCHES -> {
                    matches(call);
                    return;
                }
                default -> { }
            }
            Intrinsics.emit(this, kernel, call);
        }

        /** The kernels this emits itself, which are the kernels {@link Intrinsics}' table has no row
         *  for. Named rather than left to be read off the arms above, so the two sets can be held
         *  apart: a kernel emitted here and held there too would be one operation with two answers,
         *  and the one that ran would be whichever the arm above happened to reach first. */
        static final Set<Kernel> WRITTEN_OUT = Set.of(Kernel.INT_TRUNCATING_DIVIDE,
                Kernel.INT_TRUNCATING_REMAINDER, Kernel.STRING_MATCHES);

        /**
         * {@code String.matches}, run as the machine what the checker read the pattern as builds.
         *
         * <p>The pattern argument is not evaluated. It is text the checker folded at compile time,
         * and what the call carries is what that text means, so what the runtime is handed is a
         * machine built from the meaning ({@link PatternConstants}) and no text reaches it.
         */
        private void matches(Core.Call call) {
            // The call cannot be built without this settlement, so a different one is the
            // checker's contract broken and not something this backend lacks.
            if (!(call.settlement() instanceof Core.CallSettlement.AtKernel(
                    _, Core.KernelFact.StringMatches settled))) {
                throw new IllegalStateException(
                        "a String.matches call carries the pattern the checker read: " + call);
            }
            // The machine before the subject, since it is what the subject is asked of. Loading
            // it has no effect, so the subject is still the one argument evaluated.
            code.ldc(ctx.patterns.of(settled.meaning(), settled.written(),
                    Diagnostic.at(call.args().get(0).pos())));
            genExpr(call.args().get(1));
            if (ctx.counting()) {
                // The machine's own walk, passing the evaluation's checkpoint as it goes: what a
                // Predicate's test runs passes none, and the walk is as long as the subject.
                ctx.callRuntime(code, CD_Patterns, "matches", MTD_Patterns_matches, Work.CHECKPOINTED);
            } else {
                code.invokeinterface(CD_Predicate, "test", MTD_predicate_test);
            }
        }

        private void call(Core.Call call) {
            // Which kernel a call reaches is on the call, so what is emitted for one is asked of
            // the operation. Matched against the rendered reach name instead, these arms would turn
            // on the alias the library publishes the operation under.
            if (call.fn() instanceof Core.Reached.OfKernel(_, Kernel kernel)) {
                kernel(kernel, call);
                return;
            }
            if (call.fn() == Core.Emitted.BUILD_LIST) {
                buildList(call);
                return;
            }
            if (call.fn() == Core.Emitted.GROW_LIST) {
                growList(call);
                return;
            }
            if (call.fn() == Core.Emitted.BUILD_MAP) {
                buildMap(call);
                return;
            }
            if (call.fn() == Core.Emitted.PUT_MAP) {
                putIntoMap(call);
                return;
            }
            // What running this call means, asked of the call. Matched against the tables this
            // emitter happens to hold, the answer was whichever table the rendered name hit first —
            // and a helper the module holds under a name this call renders differently was no
            // helper at all.
            Core.Reaches reaches = switch (call.fn()) {
                case Core.Reached.OfDeclaration reached -> reached.reaches();
                case Core.Reached.OfValue value -> value.reaches();
                case Core.Reached.OfPublishedValue published -> published.reaches();
                default -> throw new IllegalStateException("unknown function `" + call.name() + "`");
            };
            Core.Reached reached = (Core.Reached) call.fn();
            switch (reaches) {
                case Core.Reaches.APublishedValue(ValueName.Helper value) -> {
                    // The value runs in the module that declares it. What is called is that module's
                    // entry, which is public and takes nothing, so no type the value is built from
                    // is named here; what its answer is taken as is what the entry offers.
                    LinkageProjection.Value entered = ctx.publishedValue(value);
                    boolean inside = entering(call);
                    code.invokestatic(entered.entry().ownerClass(), entered.entry().method(),
                            entered.entry().methodType());
                    left(inside);
                    castFromObject(code, entered.answers());
                }
                case Core.Reaches.AHelper _ -> {
                    // The one loop the language has is emitted where it stands, not called.
                    if (!ctx.symbols.theWalk().operation().equals(reached.denotes())
                            || !folded(call)) {
                        recursiveHelperCall(call);
                    }
                }
                // A value runs as a method of this module's `$Fns`, beside its recursions, and is
                // called the way one of them is.
                case Core.Reaches.AValue _ -> recursiveHelperCall(call);
                // Which of the two it is, is where the value of the behavior stands in this frame:
                // one supplied to the class being emitted is read off it, one implemented elsewhere
                // is called. Neither is a question about what the call reaches.
                case Core.Reaches.ABehavior(ValueName.Behavior behavior) -> {
                    if (reqNames.contains(behavior)) {
                        requiredCall(call);
                    } else {
                        behaviorCall(call);
                    }
                }
            }
        }

        /** A temporal the source spelled out. The checker read the text when it typed the form, so
         * this is a parse of a constant that is known to parse, and which parse to run is the kind
         * on the node.
         *
         * <p>It used to be a call whose spelling this compared against the four temporals, so a
         * model declaring a behavior of its own named {@code Date} had its own behavior emitted as
         * this. A written temporal is a value here, and a call is a call. */
        private void temporal(Core.Temporal t) {
            ClassDesc cd = JvmTypes.boxedPrim(t.kind());
            code.loadConstant(t.text());
            code.invokestatic(cd, "parse", MethodTypeDesc.of(cd, CD_CharSequence));
        }

        /** Calls a recursive helper as a static method on {@code $Fns} (spec §fn-declaration): each argument is
         * evaluated and boxed, the {@code invokestatic} returns {@code Object}, and the result is cast
         * back to the helper's declared return type. A self- or mutual call reaches here the same way.
         * A function parameter is passed as a first-class {@code Fn} value (a closure): the argument
         * block is materialised rather than evaluated as a plain value, and an {@code Fn} is already a
         * reference, so it fits the {@code Object} slot without boxing. */
        private void recursiveHelperCall(Core.Call call) {
            // The checker resolved this call's type variables when it typed it — the accumulator a
            // fold's step runs at, the result the caller casts to — and left the decision on the
            // nodes, so nothing is resolved a second time here (issue #81).
            for (int i = 0; i < call.args().size(); i++) {
                box(code, emitArgument(call, i));
            }
            reachedAsACall(call);
            boolean entered = entering(call);
            invokeRecursiveHelper(call);
            left(entered);
            castFromObject(code, call.type());
        }

        /**
         * Records that a walk the language owes rows of was reached, where it is run as a call of
         * the library's method and not as the loop it is. Called with the arguments worked out, so
         * a run that stopped working them out has not reached the walk.
         *
         * <p>Only that it was reached: the method is one for every walk of the program, so there is
         * no switch to carry here and no second element to take note of.
         */
        private void reachedAsACall(Core.Call call) {
            Optional<WalkProbe> site = places == Places.COUNTED && ctx.measuring()
                    ? ctx.walkSiteOf(call) : Optional.empty();
            if (site.isPresent()) {
                ctx.emitted(site.get().raw());
                code.loadConstant(site.get().raw());
                code.invokestatic(CD_Probe, "walked", MTD_Probe_hit);
            }
        }

        /**
         * Emits what {@code call} hands over at {@code index}, and answers what is on the stack.
         *
         * <p>A function is handed over as {@link Core.Call#functionArgument} says: {@code Fn.NEVER}
         * where it is never applied, and a value of its own otherwise. Asked here for every call a
         * helper is entered by, whether it runs as a method call or, in tail position, as the jump
         * back to the helper's own entry, so which of the two emits a call does not change what it
         * hands over.
         */
        private Type emitArgument(Core.Call call, int index) {
            Core arg = call.args().get(index);
            if (!(arg.type() instanceof Type.FnOf)) {
                return genExpr(arg);
            }
            switch (call.functionArgument(index, ctx.symbols.theWalk())) {
                case NEVER_APPLIED -> code.getstatic(CD_Fn, "NEVER", CD_Fn);
                case HANDED_OVER -> emitValue(arg, null);
                // Run where it stands, the call is not emitted as a call at all.
                case RUNS_WHERE_IT_STANDS -> throw new IllegalStateException(
                        "the step of `" + call.name() + "` runs where it stands and is not"
                                + " handed over");
            }
            return arg.type();
        }

        /**
         * A fold that only grows a list: the walk carries a builder and seals it at the end
         * ({@code GrowingFold}). The step is materialised as it is for the fold this was rewritten
         * from — an empty list still hands over {@code Fn.NEVER} — and the seed is gone, because the
         * builder is the seed.
         */
        private void buildList(Core.Call call) {
            // A list's builder compares nothing it is given, so making one is the same call
            // everywhere.
            if (call.runsAsALoop(ctx.symbols.theWalk())
                    && walked(call, CD_Lists, MTD_Lists_builder, MTD_Lists_sealed, Work.FIXED)) {
                return;
            }
            emitStep(call);
            genExpr(call.args().get(1));      // the list walked
            genExpr(call.args().get(2));      // the index walked from (a long)
            reachedAsACall(call);
            ctx.callRuntime(code, CD_Lists, "build", MTD_Lists_build, Work.CHECKPOINTED);
        }

        /**
         * {@code acc ++ …} inside such a walk: the accumulator is the builder, so this adds to it
         * rather than building a new vector. As with {@code ++} itself, a one-element list literal on
         * the right pushes its element instead of the list around it.
         */
        private void growList(Core.Call call) {
            genExpr(call.args().get(0));
            Core added = call.args().get(1);
            if (Core.withoutStanding(added) instanceof Core.ListLit lit
                    && lit.elements().size() == 1) {
                box(code, emitValue(lit.elements().get(0), null));
                code.invokestatic(CD_Lists, "grow", MTD_Lists_grow);
            } else {
                genExpr(added);
                ctx.callRuntime(code, CD_Lists, "growAll", MTD_Lists_growAll, Work.CHECKPOINTED);
            }
        }

        /** The same walk for a fold accumulating a map: the builder is the seed and the map it built
         *  is handed over at the end. */
        private void buildMap(Core.Call call) {
            // A map's builder compares the keys written into it, so an evaluated class makes one that
            // holds the checkpoint they are compared under.
            if (call.runsAsALoop(ctx.symbols.theWalk())
                    && walked(call, CD_Maps, MTD_Maps_builder, MTD_Maps_sealed, Work.CHECKPOINTED)) {
                return;
            }
            emitStep(call);
            genExpr(call.args().get(1));      // the list walked
            genExpr(call.args().get(2));      // the index walked from (a long)
            reachedAsACall(call);
            ctx.callRuntime(code, CD_Maps, "build", MTD_Maps_build, Work.CHECKPOINTED);
        }

        /**
         * A fold as the loop it is: the seed in a local, the list walked by its iterator, and the
         * step's own body as the loop body reading the accumulator and the element from locals.
         * Answers whether it was emitted that way — a walk that starts past the head, or whose step
         * is one that never runs, is left to the {@code foldFrom} method (spec §fn-declaration).
         *
         * <p>A step that is not written where the fold hands it over — chosen as the program runs,
         * or reached as a value — is evaluated once before the walk and applied as a function in
         * the loop. The loop is the same one, so what is recorded and what a run can switch at the
         * walk does not depend on how the step is run.
         *
         * <p>This is what makes a fold cost what a loop costs, and {@code fold} is the one loop the
         * language has, so it is the whole of what a program's loops cost. Handed to a method instead,
         * the step has to be a first-class {@code Fn}: a class of its own, an {@code Object[]} of
         * boxed arguments per element, an accumulator that is boxed because {@code apply} answers with
         * an {@code Object} — and, where the method walks for every fold in the program, a call site
         * seeing so many different steps that it stops being inlined at all. Emitted here, the step's
         * body reads the locals it closes over directly, an {@code Int} accumulator stays a
         * {@code long} in its slot, and each walk is straight-line code the JIT sees on its own.
         */
        private boolean folded(Core.Call call) {
            if (!call.runsAsALoop(ctx.symbols.theWalk())) {
                return false;
            }
            Core seed = call.args().get(1);
            return walked(call, call.args().get(0), call.args().get(2), () -> {
                Type produced = emitValue(seed, null);
                asAccumulator(produced, accumulatorOf(call.args().get(0)));
            }, () -> { }, false);
        }

        /** The same walk, accumulating into a builder that is sealed at the end (see
         *  {@link GrowingFold}): the seed is the builder, and the list or map it built is what the
         *  walk answers with. */
        private boolean walked(Core.Call call, ClassDesc helpers,
                               MethodTypeDesc builder, MethodTypeDesc sealed, Work making) {
            return walked(call, call.args().get(0), call.args().get(1),
                    () -> ctx.callRuntime(code, helpers, "builder", builder, making),
                    () -> code.invokestatic(helpers, "sealed", sealed), true);
        }

        /** The accumulator's type, as the checker put it on the step. */
        private static Type accumulatorOf(Core step) {
            return ((Type.FnOf) step.type()).params().get(0);
        }

        /** Leaves the value on the stack in the accumulator's own form: boxed where the accumulator is
         *  a reference, and left as it is where the accumulator is an {@code Int} or a {@code Bool},
         *  which stays in its slot as a primitive for the length of the walk. */
        private void asAccumulator(Type produced, Type accType) {
            if (accType != Type.INT && accType != Type.BOOL) {
                box(code, produced);
            }
        }

        /**
         * The loop {@code call} is, over {@code walked}, with {@code stepValue}'s body as the loop
         * body.
         *
         * <p>Where this generation measures and the plan numbered the walk, entering it is recorded,
         * and where the classes carry its switch, the run is asked how to walk it
         * ({@link WalkRewrite}): stopping after the first step, or handing each step the seed where
         * it is handed what the step before it answered. The seed handed again is the value the
         * walk started from, worked out once, or — where the seed is a builder, which the steps
         * write into — a new builder, which is what an empty seed is.
         *
         * @param freshSeed whether the seed is a builder the steps write into, so that handing it
         *                  again is making another rather than reading the first
         */
        private boolean walked(Core.Call call, Core stepValue, Core walked, Runnable seed,
                               Runnable answer, boolean freshSeed) {
            Core.Block step = Core.runsWhereItStands(stepValue);
            Type.FnOf stepType = (Type.FnOf) stepValue.type();
            Type accType = step != null ? step.paramTypes().get(0) : stepType.params().get(0);
            Type elementType = step != null ? step.paramTypes().get(1) : stepType.params().get(1);

            // A step handed over as a value is worked out once, before the walk, and applied at
            // each element: choosing it again at an element would be another fold.
            int handedOver = -1;
            if (step == null) {
                handedOver = slot(Type.STRING);   // a reference slot; the type is not read back
                emitValue(stepValue, null);
                code.astore(handedOver);
            }

            Optional<WalkProbe> site = places == Places.COUNTED && ctx.measuring()
                    ? ctx.walkSiteOf(call) : Optional.empty();
            // A copy carried in another arm's place carries nothing of its own, as at a fork.
            boolean switched = site.isPresent() && carrying == 0 && ctx.carriesTheWalk(call);

            // In the order the call writes them: the step, the seed, then the list.
            int acc = slot(accType);
            seed.run();
            store(code, acc, accType);

            int iterator = slot(Type.STRING);   // a reference slot; the type is not read back
            genExpr(walked);
            code.invokeinterface(CD_List, "iterator", MTD_iterator);
            code.astore(iterator);
            // Recorded once what the walk is handed has been worked out, as at a call of the
            // library's method: a run that stopped working it out has not entered the walk.
            if (site.isPresent()) {
                ctx.emitted(site.get().raw());
                code.loadConstant(site.get().raw());
                code.invokestatic(CD_Probe, "walked", MTD_Probe_hit);
            }
            // How many elements the walk has taken, where entering it is recorded: so is its
            // taking a second, which is what tells a list of one element from a longer one.
            int taken = -1;
            if (site.isPresent()) {
                taken = slot(Type.BOOL);   // an int slot
                code.iconst_0();
                code.istore(taken);
            }
            int how = -1;
            int startedFrom = -1;
            if (switched) {
                how = slot(Type.BOOL);   // an int slot, holding a rewrite's code or -1
                code.loadConstant(site.get().raw());
                code.invokestatic(CD_Intervention, "walkAt", MTD_Intervention_walkAt);
                code.istore(how);
                if (!freshSeed) {
                    startedFrom = slot(accType);
                    load(code, acc, accType);
                    store(code, startedFrom, accType);
                }
            }

            // The step's body is emitted here rather than in a class of its own, so the names it binds
            // would otherwise stay bound after the walk — and a step that destructures its accumulator
            // binds ordinary names (`let (i, ys) = acc`), which are the caller's names as often as not.
            // The whole scope is put back, the slots it took staying taken.
            Map<BindingId, Var> enclosing = new HashMap<>(locals);
            int element = slot(elementType);
            if (step != null) {
                bind(step.params().get(0), acc, accType);
                bind(step.params().get(1), element, elementType);
            }

            Label next = code.newLabel();
            Label done = code.newLabel();
            code.labelBinding(next);
            code.aload(iterator);
            code.invokeinterface(CD_Iterator, "hasNext", MTD_hasNext);
            code.ifeq(done);
            code.aload(iterator);
            code.invokeinterface(CD_Iterator, "next", MTD_next);
            unbox(code, elementType, element);
            if (site.isPresent()) {
                Label notTheSecond = code.newLabel();
                code.iload(taken);
                code.iconst_1();
                code.if_icmpne(notTheSecond);
                code.loadConstant(site.get().raw());
                code.invokestatic(CD_Probe, "walkedOn", MTD_Probe_hit);
                code.labelBinding(notTheSecond);
                code.iinc(taken, 1);
            }
            if (switched) {
                Label asCarried = code.newLabel();
                code.iload(how);
                code.loadConstant(WalkRewrite.STEPS_FROM_THE_SEED.code());
                code.if_icmpne(asCarried);
                if (freshSeed) {
                    seed.run();
                } else {
                    load(code, startedFrom, accType);
                }
                store(code, acc, accType);
                code.labelBinding(asCarried);
            }
            if (step != null) {
                Type stepped = emitValue(step.body(), null);   // the accumulator the step answers with
                asAccumulator(stepped, accType);
            } else {
                code.aload(handedOver);
                pushInt(code, 2);
                code.anewarray(CD_Object);
                code.dup();
                pushInt(code, 0);
                load(code, acc, accType);
                box(code, accType);
                code.aastore();
                code.dup();
                pushInt(code, 1);
                load(code, element, elementType);
                box(code, elementType);
                code.aastore();
                code.invokeinterface(CD_Fn, "apply", MTD_Fn_apply);
                castFromObject(code, accType);
            }
            store(code, acc, accType);
            countOneStep();
            if (switched) {
                code.iload(how);
                code.loadConstant(WalkRewrite.STOPS_AFTER_ONE_STEP.code());
                code.if_icmpeq(done);
            }
            code.goto_(next);
            code.labelBinding(done);

            locals.clear();
            locals.putAll(enclosing);
            load(code, acc, accType);
            answer.run();
            return true;
        }

        /** {@code Map.insert(key, value, acc)} inside such a walk: a write into the builder. */
        private void putIntoMap(Core.Call call) {
            genExpr(call.args().get(0));
            box(code, genExpr(call.args().get(1)));
            box(code, emitValue(call.args().get(2), null));
            code.invokestatic(CD_Maps, "put", MTD_Maps_put);
        }

        /** The step of a build, as the fold it was rewritten from would have materialised it — an
         *  empty list still hands over {@code Fn.NEVER}. */
        private void emitStep(Core.Call build) {
            emitArgument(build, 0);
        }

        private void invokeRecursiveHelper(Core.Call call) {
            ClassDesc[] params = new ClassDesc[call.args().size()];
            java.util.Arrays.fill(params, CD_Object);
            code.invokestatic(ctx.cd(new GeneratedClass.Helpers(pkg)), CodegenContext.helperMethod(call.name()),
                    MethodTypeDesc.of(CD_Object, params));
        }

        /**
         * {@code truncatingDivide}/{@code truncatingRemainder} on Int: a zero divisor takes the
         * DivisionByZero case, otherwise the quotient/remainder is boxed (spec §stdlib-int).
         *
         * <p>The quotient is truncated toward zero, which is the policy that operation's name states.
         * The one pair no {@code Int} holds a quotient of aborts: a raw {@code ldiv} stood here and
         * wrapped {@code Long.MIN_VALUE / -1} back to {@code Long.MIN_VALUE}, which is the overflow
         * §stdlib-int says aborts, answered as a quotient.
         *
         * <p>The remainder is a raw {@code lrem}: it is exact for every pair, {@code MIN_VALUE}
         * against {@code -1} included, so there is no overflow for it to abort on.
         */
        private void intDivide(Core.Call call, boolean divide) {
            genExpr(call.args().get(0));
            int aSlot = slot(Type.INT);
            code.lstore(aSlot);
            genExpr(call.args().get(1));
            int bSlot = slot(Type.INT);
            code.lstore(bSlot);
            code.lload(bSlot);
            code.lconst_0();
            code.lcmp();
            Label zero = code.newLabel();
            Label end = code.newLabel();
            code.ifeq(zero);                       // b == 0 -> DivisionByZero case
            code.lload(aSlot);
            code.lload(bSlot);
            if (divide) {
                code.invokestatic(CD_IntMath, "divideExact", MTD_intExact);
            } else {
                code.lrem();
            }
            code.invokestatic(CD_Long, "valueOf", MTD_Long_valueOf);   // box the quotient
            code.goto_(end);
            code.labelBinding(zero);
            code.getstatic(CD_DivisionByZero, "INSTANCE", CD_DivisionByZero);
            code.labelBinding(end);
        }

        /**
         * Calls a behavior that depends on nothing (spec {@code [#calling-a-behavior]}). It is built
         * here rather than read out of a field: with an empty requirement set there is nothing to
         * inject, so its {@code $Impl} has a no-argument constructor. This is the same sequence a
         * {@code >->} stage already emits for a behavior it builds, and it reaches an imported one
         * the same way, because {@link CodegenContext#cdBehaviorImpl} resolves the declaring
         * module's package.
         *
         * <p>A behavior of this module is called through {@code apply$inside}, which takes the
         * arguments as the values the domain holds ({@link CodegenContext#applyInside}). Another
         * module's is called through its interface: a single-input behavior's interface extends
         * {@code Behavior}, so the erased {@code apply} links; one with any other arity declares a
         * typed {@code apply} of its own.
         */
        private void behaviorCall(Core.Call call) {
            ValueName.Behavior callee = behaviorOf(call);
            LinkageProjection.Behavior linked = ctx.behavior(callee);
            LinkageProjection.Construction built = linked.construction().orElseThrow(() ->
                    new IllegalStateException("`" + call.name() + "` reaches the behavior "
                            + callee + ", which is neither supplied to this class nor has an"
                            + " implementation to build"));
            if (!built.dependencies().isEmpty()) {
                throw new IllegalStateException("`" + callee + "` is called by name and its"
                        + " implementation is handed " + built.dependencies());
            }
            code.new_(built.implementationClass());
            code.dup();
            code.invokespecial(built.implementationClass(), "<init>", built.constructorType());
            for (Core arg : call.args()) {
                Type at = genExpr(arg);
                box(code, at);
            }
            boolean entered = entering(call);
            invoke(ctx.applyInside(callee, built, linked.apply()));
            left(entered);
            project(linked);
            castFromObject(code, linked.answers());
        }

        /**
         * Records that a run entered what {@code call} calls, where this generation says where runs
         * stop: with its arguments worked out, so a run that stopped working one out stopped at a
         * step of the caller. A call written in no text this compilation holds laid out is entered
         * all the same, with no place, so the calls a run ended inside are every one it was in.
         * Answers whether it recorded one, for {@link #left}.
         *
         * <p>What a run stopped inside when it stopped at a step of another declaration's body: a
         * finding of the caller names the call and not that step. Not a build of a value the
         * module declares, run as a method though it is: the analysis goes through the value's
         * template as part of the body that builds it ({@link ValueTemplates#builtBy}), so a step
         * of the template is a step of that body, and a finding of it names that step.
         */
        private boolean entering(Core.Call call) {
            if (!ctx.sayingWhereRunsStop() || call.fn() instanceof Core.Reached.OfValue) {
                return false;
            }
            writtenAt(call.pos());
            code.invokestatic(CD_StepsGotPast, "entering", MTD_passed);
            return true;
        }

        /** Records that a run came back out of the call {@link #entering} recorded it entering. */
        private void left(boolean entered) {
            if (entered) {
                code.invokestatic(CD_StepsGotPast, "left", MTD_left);
            }
        }

        /** Emits the instruction {@code invocation} describes. */
        private void invoke(LinkageProjection.Invocation invocation) {
            CodegenContext.invoke(code, invocation);
        }

        /** Emits an inline call to an injected required behavior, leaving its success value on
         * the stack cast to the success type (spec §unmarked-output, §fn). */
        private void requiredCall(Core.Call call) {
            ValueName.Behavior callee = behaviorOf(call);
            LinkageProjection.Behavior linked = ctx.behavior(callee);
            Type success = linked.answers();
            // An injected behavior's body is supplied from outside, so there is no `apply` of this
            // compiler's to hold it to what it declared. The line is the one the Decoder draws: where
            // an answer enters the domain. What the arguments were has to survive the call to be
            // handed to the check, so they are put in slots first — the call consumes what it is
            // pushed.
            //
            // project, then admit, then the ensures check, then the cast a caller reads: not
            // project-check-admit-cast, which would hold `ensures` to a value that is not yet a value
            // of its type. Admission runs on the Souther value project leaves, before
            // checkAtCrossing hands anything to `Ensures.check`.
            //
            // Whether it is checked is the callee's projection's answer, which is the same in every
            // module that calls it: an answer Java supplies enters the program at this call whether
            // the module declaring the behavior is this one or another.
            List<Integer> saved = linked.checkedWhereCalled().isPresent() ? new ArrayList<>() : null;
            // Held as its projection says — the unary Behavior for one input, its own class for any
            // other number — and applied by what it says a caller applies one held that way with: a
            // base Java extends virtually, an interface through the interface. A `() -> R`
            // produces, so the call hands it nothing.
            InjectionSlots.Slot slot = held.of(callee);
            code.aload(0);
            code.getfield(cdName, slot.fieldName(), slot.type());
            for (Core arg : call.args()) {
                Type at = genExpr(arg);
                box(code, at);   // a primitive boxes to its apply-param type; a reference already matches
                keepForTheCheck(saved);
            }
            boolean entered = entering(call);
            invoke(linked.apply());
            left(entered);
            project(linked);
            Admission.emit(ctx, code, success, CD_Object);
            checkAtCrossing(linked, saved);
            castFromObject(code, success);
        }

        /** Keeps a copy of the boxed argument on the stack in a slot of its own, where a check is
         *  going to want it after the call has consumed it. Does nothing where none is coming. */
        private void keepForTheCheck(List<Integer> saved) {
            if (saved == null) {
                return;
            }
            int slot = slot(Type.NOTHING);
            code.dup();
            code.astore(slot);
            saved.add(slot);
        }

        /**
         * Holds an injected behavior's answer to what it declared, with the answer on the stack as
         * the boxed carrier {@code project} left it.
         *
         * <p>Between the projection and the cast, which is where the value is a Souther value and is
         * not yet the representation the code below runs on. A rule is written about the answer, so
         * it is read after the boundary's carrier is off it and before a primitive is taken out of
         * it.
         */
        private void checkAtCrossing(LinkageProjection.Behavior callee, List<Integer> saved) {
            if (saved == null) {
                return;
            }
            int carrier = slot(Type.NOTHING);
            code.astore(carrier);
            for (int slot : saved) {
                code.aload(slot);
            }
            code.aload(carrier);
            invoke(callee.checkedWhereCalled().orElseThrow());
            code.aload(carrier);
        }

        /**
         * Turns the result of a behavior call back into a Souther value: a member the callee's module
         * declared arrives as itself, one that reached the union through a bridge case has its value
         * taken out. Runs over the callee's union members, which are known at the call, so the value
         * is never asked whether it happens to be wrapped.
         *
         * <p>Done at the call rather than at the {@code match} arm that reads it, because not every
         * result is matched: a body may answer with a call's result directly, and the bridge cases of
         * the callee's module are not members of this module's union. Projected here, the value is a
         * Souther value again and this behavior's own return puts it into its own bridge case.
         */
        private void project(LinkageProjection.Behavior callee) {
            ResultBoundary.project(code, callee, slot(Type.NOTHING));
        }

        /**
         * The operator, emitted; and the comparison it was, where it was one.
         *
         * <p>A switch expression, because an enum switch statement is not held to covering its
         * type. What is wanted here is that an operator added to the language stops the compile
         * until this has decided what to emit for it, and only an expression asks javac for that.
         *
         * <p>What comes back is what the probe after a comparison records, so a caller has it
         * from the emission rather than from the node and a lookup that answers for everything else.
         */
        private Compared binary(Core.Binary bin) {
            return switch (bin.op()) {
                // Left to right, stopping as soon as the answer is settled. Not an optimisation:
                // `/` aborts on a zero divisor and `Int` overflows, so a left operand is how the
                // domain the right one is evaluated in gets narrowed, and `x /= 0 && 100 / x > 1`
                // is a guard or it is nothing. `iand` and `ior` are the eager conjunction of two
                // booleans, which is a different operator from the one the language has.
                case AND -> {
                    genExpr(bin.left());
                    Label settled = code.newLabel();
                    Label end = code.newLabel();
                    code.ifeq(settled);
                    genExpr(bin.right());
                    code.goto_(end);
                    code.labelBinding(settled);
                    code.iconst_0();
                    code.labelBinding(end);
                    yield null;
                }
                case OR -> {
                    genExpr(bin.left());
                    Label settled = code.newLabel();
                    Label end = code.newLabel();
                    code.ifne(settled);
                    genExpr(bin.right());
                    code.goto_(end);
                    code.labelBinding(settled);
                    code.iconst_1();
                    code.labelBinding(end);
                    yield null;
                }
                // `+ - * /` work on two numbers of one type — Int, Decimal or Rational (spec
                // §an-operator-takes-the-types-it-is-defined-for). The two arms below are the
                // carriers' kernels and so are reached by the first two; arithmetic any Rational
                // takes part in is exact and went to the arm above. Int aborts on overflow, and `/`
                // aborts on a zero divisor; a Decimal sum, difference or product always has an
                // answer, and `/` over two of them answers an exact quotient that leaves the type
                // and aborts on a zero divisor as well. Case handling for a zero divisor is the
                // divide/remainder functions, not the operator.
                //
                // Both go through the runtime that owns the arithmetic — IntMath and DecimalMath —
                // rather than to a host method. What an operator means is the runtime's: a
                // BigDecimal has no place for an answer past its scales and reports it as a
                // java.lang.ArithmeticException, which DecimalMath says as the run having no room
                // to write it (ADR-0112).
                //
                // One arm each, and the runtime's method named in it. Read off the operator a
                // second time inside a single arm, the last of the four is whatever is left over,
                // and an arithmetic operator added to that arm takes the leftover's method.
                case ADD -> { arithmetic(bin, "add", "addExact"); yield null; }
                case SUB -> { arithmetic(bin, "subtract", "subtractExact"); yield null; }
                case MUL -> { arithmetic(bin, "multiply", "multiplyExact"); yield null; }
                // `/` answers an exact quotient over either pair of numbers (spec §stdlib-rational),
                // so there is no kernel of either number for it to name: every pair goes to the
                // exact arm above and nothing reaches the two below it.
                case DIV -> { arithmetic(bin, null, null); yield null; }
                case CONCAT -> {
                    Type lt = genExpr(bin.left());
                    // `++` over two strings is Elm's appendable on String; the checker guarantees both
                    // sides are String here. `Strings.append`, not `String.concat`: NFC is not closed
                    // under concatenation, and this is the same join `String.append` names — `a ++ b`
                    // and `append(a, b)` cannot answer differently.
                    if (lt == Type.STRING) {
                        genExpr(bin.right());
                        ctx.callRuntime(code, CD_Strings, "append",
                                MethodTypeDesc.of(CD_String, CD_String, CD_String), Work.CHECKPOINTED);
                    } else if (Core.withoutStanding(bin.right()) instanceof Core.ListLit lit
                            && lit.elements().size() == 1) {
                        // `acc ++ [x]` is how every fold-derived combinator grows its list
                        // (souther.list's map/filter), so it runs once per element. Push the element
                        // itself: building a one-element list for `concat` to immediately take apart
                        // costs an ArrayList, a copyOf, and an iterator on the hot path.
                        box(code, emitValue(lit.elements().get(0), null));
                        ctx.callRuntime(code, CD_Lists, "append", MTD_Lists_append, Work.CHECKPOINTED);
                    } else {
                        genExpr(bin.right());
                        ctx.callRuntime(code, CD_Lists, "concat", MTD_Lists_concat, Work.CHECKPOINTED);
                    }
                    yield null;
                }
                case EQ, NE, LT, LE, GT, GE -> {
                    // The recognition is here whenever this arm is, because what an operator places
                    // is a claim exactly where it compares — which is a law and not an agreement
                    // between two lists ({@code WhatAnOperatorPlacesIsOneAnswerTest}). Asked for
                    // rather than assumed all the same, so that a comparison this arm names and
                    // that law stops holding for is said rather than emitted against.
                    Comparison comparison =
                            Comparison.of(bin).orElseThrow(() -> placedNothing(bin));
                    yield new Compared(emitComparison(comparison, probed(bin)));
                }
            };
        }

        /**
         * A comparison just emitted, and the slots its two sides were kept in for the probe after
         * it — null where they were not kept: the sides are no pair of whole numbers a coverage plan
         * numbers, or no run through the comparison is recorded.
         *
         * <p>Handed back from the emission and not left in a field for the probe to find. Left
         * there, which comparison the slots were of was a matter of nothing being emitted between
         * the two, and a comparison emitted with no probe after it left its slots for the next.
         */
        private record Compared(int[] sides) {}

        /** That an operator this arm names as one that compares placed nothing, which is the law
         *  above having stopped holding for it. */
        private static IllegalStateException placedNothing(Core.Binary bin) {
            return new IllegalStateException(
                    "an operator that compares placed nothing: " + bin.op());
        }

        /** What the operator computes of two numbers, through the runtime that owns the arithmetic
         *  — {@code IntMath} and {@code DecimalMath} — rather than a host method. The operands are
         *  numbers here: newtype arithmetic is a construction over the values its operands wrap,
         *  and it was written as one where the tree was built (spec §newtype-arithmetic), so
         *  nothing is opened or re-wrapped at the operator. */
        private void arithmetic(Core.Binary bin, String onDecimal, String onInt) {
            // An operation beside a Rational reads the other side at its exact value (ADR-0116),
            // which the checker settled and the tree says; each operand is pushed as the Rational
            // the operation reads it as.
            switch (bin.reading()) {
                case Core.BinaryReading.ExactNumbers _ -> {
                    pushExact(bin.left());
                    pushExact(bin.right());
                    ctx.callRuntime(code, CD_RationalMath, exactly(bin.op()), MTD_ratArith, Work.CHECKPOINTED);
                    return;
                }
                // Newtype arithmetic is the operation over what the newtypes wrap, which the tree
                // already holds as such, so nothing reaches here read in a newtype.
                case Core.BinaryReading.In in -> throw new IllegalStateException(
                        "arithmetic reads numbers, not values in " + Type.show(in.type()));
                case Core.BinaryReading.Opened opened -> throw new IllegalStateException(
                        "arithmetic reads numbers, not a " + Type.show(opened.newtype())
                                + " opened beside one");
                case Core.BinaryReading.AsTheyStand _ -> { }
            }
            // Read as they stand, the operator may still answer an exact value: a quotient of two
            // whole numbers or two decimals leaves them (ADR-0116), and two Rationals are exact
            // already. Each is computed as Rationals, which leaves one kind of value on the stack
            // for the kernel and for every reader of the result.
            if (bin.type() == Type.RATIONAL) {
                if (bin.left().type() == Type.INT && bin.right().type() == Type.INT) {
                    genExpr(bin.left());
                    genExpr(bin.right());
                    code.invokestatic(CD_RationalMath, "divideWholeNumbers", MTD_ratOfWholeNumbers);
                    return;
                }
                pushExact(bin.left());
                pushExact(bin.right());
                ctx.callRuntime(code, CD_RationalMath, exactly(bin.op()), MTD_ratArith, Work.CHECKPOINTED);
                return;
            }
            Type t = genExpr(bin.left());
            genExpr(bin.right());
            boolean decimal = t == Type.DECIMAL;
            String kernel = decimal ? onDecimal : onInt;
            if (kernel == null) {
                // An operator with no kernel for this number reached it, which the exact arm above
                // was to have taken. Said rather than emitted against: what the null stands for is
                // that nothing comes here, and a call built from it would answer a number of its
                // own.
                throw new IllegalStateException(
                        "no kernel for " + bin.op() + " over " + Type.show(t));
            }
            ctx.callRuntime(code, decimal ? CD_DecimalMath : CD_IntMath, kernel,
                    decimal ? MTD_bdArith : MTD_intExact, decimal ? Work.CHECKPOINTED : Work.FIXED);
        }

        /** What the exact kernel for {@code op} is called. Named from the operator rather than handed
         *  in beside the other two, so an operator that answers a Rational and has no exact kernel
         *  says so here instead of being emitted as whichever name was passed. */
        private static String exactly(BinOp op) {
            return switch (op) {
                case ADD -> "add";
                case SUB -> "subtract";
                case MUL -> "multiply";
                case DIV -> "divide";
                default -> throw new IllegalStateException("no exact arithmetic for " + op);
            };
        }

        /**
         * An operand of an exact operation, pushed as the Rational that operation reads it as.
         *
         * <p>The conversion is the operator's semantics and belongs where the carrier is known, which
         * is here: an {@code Int} in a Rational position is refused where it is written, and the same
         * {@code Int} beside a Rational operand is read at its exact value because that is what the
         * operator means (ADR-0116).
         */
        private void pushExact(Core operand) {
            Type t = genExpr(operand);
            if (t == Type.INT) {
                code.invokestatic(CD_RationalMath, "fromInt", MTD_ratFromInt);
            } else if (t == Type.DECIMAL) {
                ctx.callRuntime(code, CD_RationalMath, "fromDecimal", MTD_ratFromDecimal, Work.CHECKPOINTED);
            }
        }

        /**
         * The comparison, emitted from what it placed.
         *
         * <p>An order and a value singled out are the two things a comparison places, and which of
         * the two this is comes from the claim the recognition carries. Read off the operator here
         * instead, the same six would be divided a second time and the two divisions would agree
         * only for as long as somebody kept them so.
         *
         * <p>Each operand is pushed as the pair is read ({@link #operand}), which says how far it
         * is opened. Where {@code recorded} says a run through it is recorded and the two are whole
         * numbers, what each came to is kept for the probe after it.
         *
         * @return the slots the two sides were kept in, left then right; null where none were
         */
        private int[] emitComparison(Comparison comparison, boolean recorded) {
            return switch (comparison.claim()) {
                case ComparisonClaim.Cut cut -> ordered(comparison, cut, recorded);
                case ComparisonClaim.Singled singled -> same(comparison, singled, recorded);
            };
        }

        /**
         * Pushes one operand of {@code comparison} as the checker read the pair, and answers the
         * type it is pushed as.
         *
         * <p>How far an operand is opened is the reading's answer and not its type's. Read as they
         * stand, the two are one type and a newtype compares as what it wraps, so both are opened
         * through every name they wear. Opened beside a literal, the newtype's side is. Read in a
         * type, neither is: {@code Code} beside a {@code Key} listing it is that {@code Key}, and
         * opened to the {@code Int} it wraps it would be pushed beside a reference as a long. Read
         * at their exact values, each is pushed as the Rational it is read as.
         */
        private Type operand(Comparison comparison, Core side) {
            return switch (comparison.reading()) {
                case Core.BinaryReading.ExactNumbers _ -> {
                    pushExact(side);
                    yield Type.RATIONAL;
                }
                case Core.BinaryReading.AsTheyStand _ -> unwrapNewtypeValue(genExpr(side));
                case Core.BinaryReading.Opened opened -> side.type().equals(opened.newtype())
                        ? unwrapNewtypeValue(genExpr(side)) : genExpr(side);
                case Core.BinaryReading.In _ -> genExpr(side);
            };
        }

        /**
         * An order, emitted from the order the operands open to and from nothing else.
         *
         * <p>The switch carries no {@code default}: reading the representation instead is what let
         * {@code StageN < StageN} fall past every ordering arm into an equality test, and an order
         * added to {@link Ordering} would fall the same way through an {@code instanceof} chain.
         *
         * @return the slots two whole numbers were kept in, left then right; null where none were
         */
        private int[] ordered(Comparison comparison, ComparisonClaim.Cut cut, boolean recorded) {
            // Whether the two may be compared at all, and what orders them, was settled by
            // BinaryElaborator against the types as written; this lowers that order.
            Core.OrderingBasis basis = comparison.ordering().orElseThrow(
                    () -> new IllegalStateException("a comparison the checker admitted says what"
                            + " orders it: " + comparison.left().type() + " "
                            + cut.statedRelation() + " " + comparison.right().type()));
            int[] kept = null;
            switch (Ordering.ofBasis(basis)) {
                case Ordering.Longs _ -> {
                    operand(comparison, comparison.left());
                    kept = rightOfTwoWholeNumbers(comparison, recorded);
                    comparisonMaterialize(cut.statedRelation(), true);
                }
                case Ordering.Strings _ -> {
                    // Text's own compareTo orders UTF-16 code units, which is not the language's
                    // order on it (spec §equality).
                    operand(comparison, comparison.left());
                    code.checkcast(CD_String);
                    operand(comparison, comparison.right());
                    code.checkcast(CD_String);
                    ctx.callRuntime(code, CD_Strings, "compare", MTD_Strings_compare, Work.CHECKPOINTED);
                    code.iconst_0();
                    comparisonMaterialize(cut.statedRelation(), false);
                }
                case Ordering.Natural _ -> {
                    // These all carry as a Comparable whose compareTo is the order — BigDecimal,
                    // Rational, LocalDate, LocalTime, LocalDateTime, Instant — so one compareTo
                    // reduces the order to its sign against 0. BigDecimal.compareTo ignores scale,
                    // which matches Decimal equality (spec §equality); a Rational compares by exact
                    // value; the others order in time.
                    operand(comparison, comparison.left());
                    operand(comparison, comparison.right());
                    if (ctx.counting()) {
                        // A Decimal's or a Rational's compareTo is as long as its digits, and takes
                        // no checkpoint; the runtime's order pays for it first.
                        ctx.pushCheckpoint(code);
                        code.invokestatic(CD_Values, "compare", MTD_Values_compare);
                    } else {
                        code.invokeinterface(CD_Comparable, "compareTo", MTD_compareTo_Object);
                    }
                    code.iconst_0();
                    comparisonMaterialize(cut.statedRelation(), false);
                }
                case Ordering.Places places -> {
                    // An enumeration compares by where its case stands in the declaration, which
                    // the sum answers for both operands — `stage < Won` pairs a sum with one of its
                    // cases, and `x < StageN(Qualified)` two wrappers over one sum.
                    operand(comparison, comparison.left());
                    code.invokestatic(cd(places.enumeration()), ORDER_METHOD, MTD_order, true);
                    operand(comparison, comparison.right());
                    code.invokestatic(cd(places.enumeration()), ORDER_METHOD, MTD_order, true);
                    comparisonMaterialize(cut.statedRelation(), false);
                }
                // `opened` answers for the value the operands are opened to, which is never one a
                // name is still worn over.
                case Ordering.Wrapped _ -> throw new IllegalStateException(
                        "an opened order is never a wrapped one: " + comparison.left().type());
            }
            return kept;
        }

        /**
         * A value singled out, tested for sameness.
         *
         * <p>{@link ComparisonClaim.Singled#holdsAtTheValue} says which of the two classes the
         * comparison selects, so a comparison met where the value is not the one named is this test
         * inverted.
         *
         * @return the slots two whole numbers were kept in, left then right; null where none were
         */
        private int[] same(Comparison comparison, ComparisonClaim.Singled singled,
                           boolean recorded) {
            // Read at their exact values, the two are Rationals, equal by exact mathematical value,
            // which is what the runtime value's own equality is: one representation per value, so
            // `Values.equal` asking it is asking this.
            Type lt = operand(comparison, comparison.left());
            if (lt == Type.INT) {
                int[] kept = rightOfTwoWholeNumbers(comparison, recorded);
                comparisonMaterialize(singled.statedRelation(), true);
                return kept;
            }
            operand(comparison, comparison.right());
            if (lt == Type.STRING && !ctx.counting()) {
                code.invokevirtual(CD_String, "equals",
                        MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_Object));
                selecting(singled);
                return null;
            }
            if (isReference(lt)) {
                // What sameness is, is the runtime's to say: a data compares by its fields, an
                // amount ignores its scale, a collection asks that of what it holds (spec
                // §equality). A pair of Decimals takes the overload for them. Two texts are
                // asked here too where this generation counts, since the host's own comparison of
                // them is as long as they are and passes nothing.
                emitValueEquals(ctx, code, lt == Type.DECIMAL);
                selecting(singled);
                return null;
            }
            comparisonMaterialize(singled.statedRelation(), false);
            return null;
        }

        /** Turns a test of sameness into the class the comparison selects: the one it is met at is
         *  what was emitted, and the other is its denial. */
        private void selecting(ComparisonClaim.Singled singled) {
            if (!singled.holdsAtTheValue()) {
                code.iconst_1();
                code.ixor();
            }
        }

        /**
         * Pushes the comparator the values of a sort are ordered by, where the value's own
         * {@code compareTo} is not the order, and answers whether it pushed one.
         *
         * <p>An enumeration's order is on its sum, and text's is {@code Strings.ordering()}. Where
         * the JVM value's own {@code compareTo} is the order nothing is pushed, and the call goes to
         * the table row, which is the same runtime method without the comparator. Nothing is pushed
         * either where the checker settled no order because there was no value to order.
         */
        private boolean comparatorFor(Core.KernelFact.OrderingSubject ordered) {
            if (ordered.ordering().isEmpty()) {
                return false;
            }
            Type t = ordered.type();
            Ordering held = Ordering.held(t, ordered.ordering().get(), ctx.newtypes());
            return switch (held) {
                case Ordering.Places places -> {
                    code.invokestatic(cd(places.enumeration()), ORDERING_METHOD, MTD_ordering, true);
                    yield true;
                }
                case Ordering.Strings _ -> {
                    // Made for this one sort where this generation counts, holding the checkpoint
                    // each comparison passes.
                    ctx.callRuntime(code, CD_Strings, "ordering", MTD_ordering, Work.CHECKPOINTED);
                    yield true;
                }
                case Ordering.Longs _, Ordering.Natural _ -> false;
                case Ordering.Wrapped _ ->
                        throw new IllegalStateException("a held order is never a wrapped one: " + t);
            };
        }

        /**
         * The relation the comparison states, brought to a boolean on the stack.
         *
         * <p>Taken as what the comparison states rather than as the operator it was written with:
         * the claim is what a reader holds below a recognition, and reaching back for the operator
         * to emit it would be the last step of an emission asking the question the recognition
         * settled.
         *
         * <p>The {@code default} is here though the six arms are the whole of {@link Rel} today. An
         * enum switch statement is not held to covering its type, so a relation added later would
         * emit no branch at all and leave the stack to the {@code iconst_0} below.
         */
        private void comparisonMaterialize(Rel rel, boolean isLong) {
            Label t = code.newLabel();
            Label end = code.newLabel();
            if (isLong) {
                code.lcmp();
                switch (rel) {
                    case LT -> code.iflt(t);
                    case LE -> code.ifle(t);
                    case GT -> code.ifgt(t);
                    case GE -> code.ifge(t);
                    case EQ -> code.ifeq(t);
                    case NE -> code.ifne(t);
                    default -> throw new IllegalStateException();
                }
            } else {
                switch (rel) {
                    case LT -> code.if_icmplt(t);
                    case LE -> code.if_icmple(t);
                    case GT -> code.if_icmpgt(t);
                    case GE -> code.if_icmpge(t);
                    case EQ -> code.if_icmpeq(t);
                    case NE -> code.if_icmpne(t);
                    default -> throw new IllegalStateException();
                }
            }
            code.iconst_0();
            code.goto_(end);
            code.labelBinding(t);
            code.iconst_1();
            code.labelBinding(end);
        }

        /** What the body may name here: the bindings this emitter holds. */
        private Scope bound() {
            Map<BindingId, Scope.Binding> held = new LinkedHashMap<>();
            locals.forEach((binding, v) -> held.put(binding, new Scope.Binding(v.name(), v.type())));
            return Scope.of(held);
        }

        /** {@link #bound} plus what a call left standing is typed against, so re-typing an
         * expression that holds one (a nested {@code foldFrom} in a fold's seed) resolves it as a
         * function.
         *
         * <p>Read from the check's own answer rather than from the methods this module emits. Which
         * names a standing call can hold follows from the declarations in reach; which methods are
         * emitted follows from what this module turned out to need. Typing against the second
         * answered that a rule reaching a fold had no fold to call, in a module whose only reach to
         * one was that rule. */
        Scope scope() {
            return bound().reaching(ctx.standingCalls);
        }

        /**
         * Emits {@code e} where the position keeps what it answers as a JVM value of its own: bound,
         * returned, held in a list, a tuple or a map, or handed to a function value or to a kernel
         * that may keep it.
         *
         * <p>A block is second-class and {@link #genExpr} refuses one, because an operand or a call
         * it is expanded into never needs it as a value. A position that keeps the answer does, so a
         * function answer is made an {@code Fn} here, and a block under it becomes a class of its
         * own. The checker lets a block reach only a position whose type is a function, which is what
         * decides it here too. Any other answer is what {@link #genExpr} leaves.
         */
        Type emitValue(Core e, Type expected) {
            if (e.type() instanceof Type.FnOf fn) {
                emitFunctionValue(e, fn.params());
                return e.type();
            }
            return genExpr(e, expected);
        }

        /** Emits a function value from its elaborated node: the parameter and result types are the
         * ones the checker decided, so nothing is inferred here. A node that answers with one of its
         * parts emits its own control flow and hands each part back here. */
        private void emitFunctionValue(Core value, List<Type> paramTypes) {
            switch (value) {
                case Core.Block b -> emitLambda(b, paramTypes);
                case Core.If iff -> fork(iff, arm -> emitFunctionValue(arm, paramTypes));
                case Core.IfConstructed ic -> attempt(ic, arm -> emitFunctionValue(arm, paramTypes));
                case Core.Match m -> match(m, arm -> emitFunctionValue(arm, paramTypes));
                case Core.LetIn li -> {
                    // a capture binding around the function: bind it here so the lambda captures it
                    Type vt = li.value().type();
                    emitValue(li.value(), vt);
                    storeLet(li, vt);
                    emitFunctionValue(li.body(), paramTypes);
                }
                // A function standing as one that answers more, or takes less, is the function it
                // is, emitted at the parameter types it was checked at.
                case Core.Widen w -> emitFunctionValue(w.value(),
                        ((Type.FnOf) w.value().type()).params());
                // None of these answers with one of its parts, so the function it answers is the
                // value genExpr leaves.
                case Core.Int _, Core.Decimal _, Core.Str _, Core.Bool _, Core.Temporal _,
                     Core.Read _, Core.UnitValue _, Core.MaterialisedValue _, Core.Neg _,
                     Core.FieldAccess _, Core.FieldProjection _, Core.Binary _, Core.Call _,
                     Core.PreservedCall _, Core.Apply _, Core.ListLit _, Core.OptionSome _,
                     Core.OptionNone _, Core.Tuple _, Core.TupleGet _, Core.Construct _,
                     Core.Unreachable _ -> genExpr(value);
            }
        }

        /** Compiles a lambda to a synthetic {@code Fn} class and emits {@code new} of it, passing the
         * captured free variables (and any injected behaviors it calls) to its constructor. Its
         * parameter and result types are the ones the checker put on the block (issue #81). */
        private void emitLambda(Core.Block block, List<Type> paramTypes) {
            BlockReaches reaches = BlockReaches.of(block, reqNames);
            List<Core.Read> captures = reaches.bindings();
            List<ValueName.Behavior> injectedNames = reaches.requirements();
            GeneratedClass.Lambda lambda = new GeneratedClass.Lambda(pkg, ctx.nextLambdaId());
            ClassDesc cd = ctx.cd(lambda);
            ctx.addSynth(lambda, generateLambdaClass(cd, block.params(), block.body(), paramTypes,
                    captures, injectedNames));

            // the same condition generateLambdaClass interned on — it must stay the same one
            if (captures.isEmpty() && injectedNames.isEmpty()) {
                loadSharedInstance(code, cd);
                return;
            }

            code.new_(cd);
            code.dup();
            List<ClassDesc> ctorDescs = new ArrayList<>();
            for (Core.Read c : captures) {
                Var local = locals.get(c.binding());
                if (local == null) {
                    throw new IllegalStateException("a block reaches binding " + c.binding()
                            + " but the enclosing JVM frame does not hold it");
                }
                load(code, local.slot(), c.type());
                ctorDescs.add(jvmType(c.type()));
            }
            for (ValueName.Behavior inj : injectedNames) {
                InjectionSlots.Slot slot = held.of(inj);
                code.aload(0);                              // the enclosing behavior instance
                code.getfield(cdName, slot.fieldName(), slot.type());   // its injected field
                ctorDescs.add(slot.type());
            }
            code.invokespecial(cd, "<init>",
                    MethodTypeDesc.of(ConstantDescs.CD_void, ctorDescs.toArray(new ClassDesc[0])));
        }

        /** Applies a first-class function value: {@code f.apply(new Object[]{args...})}, then casts
         * the {@code Object} result back to the function's result type. */
        private void applyFn(Core.Apply call, Type.FnOf fnType) {
            applyValue(locals.get(call.fn().binding()), call.args(), fnType);
        }

        private void applyValue(Var fv, List<Core> args, Type.FnOf fnType) {
            load(code, fv.slot(), fv.type());   // the Fn receiver
            pushInt(code, args.size());
            code.anewarray(CD_Object);
            for (int i = 0; i < args.size(); i++) {
                code.dup();
                pushInt(code, i);
                box(code, emitValue(args.get(i), null));
                code.aastore();
            }
            code.invokeinterface(CD_Fn, "apply", MTD_Fn_apply);
            castFromObject(code, fnType.result());   // Object result -> the function's result type
        }

    /** Where a value lives and what it is. {@code name} is what it is called — a diagnostic quotes
     * it, and the checker's inference helpers are handed a view keyed by it; nothing is found by it. */
    private record Var(int slot, Type type, String name) {}
}
