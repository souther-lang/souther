package souther.compiler.codegen;

import souther.compiler.jvm.SoutherJvmAbi;

import java.lang.classfile.Annotation;
import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassElement;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.classfile.attribute.RuntimeVisibleAnnotationsAttribute;
import java.lang.classfile.attribute.SourceFileAttribute;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The JVM class and method descriptors the backend emits against (spec §jvm-output, §compiler-pipeline). These name
 * the runtime classes ({@code Result}/{@code Behavior}/{@code Maps}/{@code Sets}/...), the Raoh
 * decode/encode targets (spec §codec-generation), and the boxed-primitive and collection interfaces. Shared by
 * every generator in this package; a call site references one through a static import.
 */
final class Descriptors {

    private Descriptors() {
    }

    // Generated classes aren't loadable while we compile, so stack-map merging (e.g. an
    // `if` producing a union of two data types) can't resolve their common supertype.
    // Treat any class we can't resolve as a plain class extending Object.
    private static final ClassFile CF = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(
            desc -> {
                ClassHierarchyResolver.ClassHierarchyInfo info =
                        ClassHierarchyResolver.defaultResolver().getClassInfo(desc);
                return info != null
                        ? info
                        : ClassHierarchyResolver.ClassHierarchyInfo.ofClass(ConstantDescs.CD_Object);
            }));

    /**
     * Builds a class targeting Java 25 (spec §target-jdk), carrying JSpecify's {@code @NullMarked}.
     *
     * <p>The version is pinned rather than left to {@link ClassFile#of}, which defaults to the
     * JDK running the compiler: the generated code would then track whatever JDK built it, and
     * two developers on different JDKs would emit mutually incompatible artifacts.
     *
     * <p>The marking says that in this class a type saying nothing about null is not null — which is what the
     * generated code already is, since absence is {@code Option} and a failure is a case of the output union
     * (spec §algebraic-types, §behavior). Saying it is what lets a caller's compiler know: Kotlin reads the
     * annotation off the class file and types what it names as non-null instead of falling back to a platform
     * type, where a null check is neither required nor possible — every member but a record component's
     * accessor, which says it on the return type itself ({@link #CD_NonNull}). It rides on each class rather
     * than on a {@code package-info} because a module's own package is where a consumer's hand-written {@code
     * package-info.java} lives — theirs would be the declaration, and the marking would reach only the
     * modules that own no Java of their own (issue #150). It is read by name, so neither this compiler nor
     * anything downstream needs the JSpecify jar.
     */
    static byte[] build(ClassDesc cd, ClassElement memberClasses,
                        Consumer<ClassBuilder> handler) {
        return CF.build(cd, cb -> {
            cb.withVersion(ClassFile.JAVA_25_VERSION, 0);
            cb.with(SourceFileAttribute.of(sourceFileName(cd)));
            cb.with(RuntimeVisibleAnnotationsAttribute.of(Annotation.of(CD_NullMarked)));
            handler.accept(cb);
            // After everything the handler gave the class, so that it is written after it and
            // reads a constant pool nothing is added to any more.
            cb.with(memberClasses);
        });
    }

    /**
     * The {@code .sou} source file a generated class came from, for its {@code SourceFile} attribute:
     * the module's simple name plus {@code .sou}. A class's package is its module's
     * ({@link SoutherJvmAbi#packageOf}), so the file name is derived from
     * {@link ClassDesc#packageName()} without threading the original path down. A single-file
     * module named after its file (ADR-0043) makes this exact; a multi-segment module resolves to
     * its last segment.
     */
    private static String sourceFileName(ClassDesc cd) {
        String module = SoutherJvmAbi.moduleIn(cd.packageName());
        if (module.isEmpty()) {
            return "source.sou";
        }
        return module.substring(module.lastIndexOf('.') + 1) + ".sou";
    }

    static final ClassDesc CD_Object = ConstantDescs.CD_Object;
    static final ClassDesc CD_String = ConstantDescs.CD_String;
    static final ClassDesc CD_Long = ClassDesc.of("java.lang.Long");
    static final ClassDesc CD_CharSequence = ClassDesc.of("java.lang.CharSequence");
    static final ClassDesc CD_Map = ClassDesc.of("java.util.Map");
    static final ClassDesc CD_List = ClassDesc.of("java.util.List");
    static final ClassDesc CD_Set = ClassDesc.of("java.util.Set");
    static final ClassDesc CD_LinkedHashMap = ClassDesc.of("java.util.LinkedHashMap");
    static final ClassDesc CD_ArrayList = ClassDesc.of("java.util.ArrayList");
    static final ClassDesc CD_Collection = ClassDesc.of("java.util.Collection");
    static final ClassDesc CD_Result = ClassDesc.of("souther.runtime.Result");
    static final ClassDesc CD_ResultOk = CD_Result.nested("Ok");
    static final ClassDesc CD_ResultErr = CD_Result.nested("Err");
    static final ClassDesc CD_Behavior = ClassDesc.of("souther.runtime.Behavior");
    /** JSpecify's nullness annotation, referenced by name: the jar is on nobody's classpath. */
    static final ClassDesc CD_NullMarked = ClassDesc.of("org.jspecify.annotations.NullMarked");
    /**
     * JSpecify's per-type nullness annotation. {@code @NullMarked} on the class says the same thing
     * for every type in it, and that is what a Kotlin reader acts on — except on a record's component
     * accessors, which Kotlin types from the record component and reaches without applying the
     * marking, so those say it on the return type itself (spec §jvm-nullness).
     */
    static final ClassDesc CD_NonNull = ClassDesc.of("org.jspecify.annotations.NonNull");
    /** The superclass of a data / unit class: they are records (spec §jvm-product). */
    static final ClassDesc CD_Record = ClassDesc.of("java.lang.Record");
    static final ClassDesc CD_Fn = ClassDesc.of("souther.runtime.Fn");
    static final MethodTypeDesc MTD_Fn_apply =
            MethodTypeDesc.of(ClassDesc.of("java.lang.Object"), ClassDesc.of("java.lang.Object").arrayType());
    static final ClassDesc CD_ConstraintViolation =
            ClassDesc.of("souther.runtime.ConstraintViolation");
    static final ClassDesc CD_UnreachableReached =
            ClassDesc.of("souther.runtime.UnreachableReached");
    /**
     * Where a run went, called by classes generated for measuring and by nothing that ships.
     *
     * <p>The compiler's own class rather than the runtime's. A probed class is loaded by a loader
     * whose parent chain ends at the compiler's, so this resolves while measuring; and since only the
     * measuring build emits the call, a shipped jar has no reference to it to fail on.
     */
    static final ClassDesc CD_Probe = ClassDesc.of("souther.compiler.coverage.Probe");
    /** {@code Probe.hit(int)}: records one arm and leaves the stack as it was. */
    static final MethodTypeDesc MTD_Probe_hit =
            MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_int);
    /** {@code Probe.condition(boolean, int)}: records one condition and the value it answered,
     * taking a copy of that value off the stack and leaving the original where it was. */
    static final MethodTypeDesc MTD_Probe_condition = MethodTypeDesc.of(ConstantDescs.CD_void,
            ConstantDescs.CD_boolean, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_Probe_compared = MethodTypeDesc.of(ConstantDescs.CD_void,
            ConstantDescs.CD_boolean, ConstantDescs.CD_long, ConstantDescs.CD_long,
            ConstantDescs.CD_int);
    /**
     * What a run of the measuring classes is asked to answer with at an arm that carries its
     * siblings. Reached the way {@link #CD_Probe} is, and for the same reason.
     */
    static final ClassDesc CD_Intervention = ClassDesc.of("souther.compiler.coverage.Intervention");
    /** {@code Intervention.replacementAt(int)}: the part to answer with at a site, or {@code -1}. */
    static final MethodTypeDesc MTD_Intervention_replacementAt =
            MethodTypeDesc.of(ConstantDescs.CD_int, ConstantDescs.CD_int);
    /** {@code Intervention.walkAt(int)}: the rewrite to run a walk as, or {@code -1}. The same
     *  shape as {@link #MTD_Intervention_replacementAt}. */
    static final MethodTypeDesc MTD_Intervention_walkAt = MTD_Intervention_replacementAt;
    /**
     * What an evaluation is allowed, called by classes generated for evaluating and by nothing that
     * ships. Reached the way {@link #CD_Probe} is, and for the same reason.
     */
    static final ClassDesc CD_EvaluationContext =
            ClassDesc.of("souther.compiler.evaluate.EvaluationContext");
    /** {@code EvaluationContext.tick()}, {@code enter()} and {@code leave()}: each counts and leaves
     * the stack as it was, throwing where the budget is gone. */
    static final MethodTypeDesc MTD_EvaluationContext_count =
            MethodTypeDesc.of(ConstantDescs.CD_void);
    /** What a runtime operation an evaluated class calls is handed, as its last argument, to pass
     *  as it works. */
    static final ClassDesc CD_WorkCheckpoint = ClassDesc.of("souther.runtime.WorkCheckpoint");
    /** {@code EvaluationContext.checkpoint()}: the evaluation's checkpoint, asked once a call. */
    static final MethodTypeDesc MTD_EvaluationContext_checkpoint = MethodTypeDesc.of(CD_WorkCheckpoint);
    /** The runtime operations a class generated for evaluating binds as a function, each under the
     *  name and type of the runtime's own: what {@link CodegenContext#boundRuntime} binds there. */
    static final ClassDesc CD_BoundUnderEvaluation =
            ClassDesc.of("souther.compiler.evaluate.BoundUnderEvaluation");
    /** {@code UnreachableReached.reached(String, String, int, int)}: aborts with what it says and
     *  where it is written, typed as answering the position's value. */
    static final MethodTypeDesc MTD_reached = MethodTypeDesc.of(CD_Object, CD_String, CD_String,
            ConstantDescs.CD_int, ConstantDescs.CD_int);
    /** The failure side of {@code __construct}: which clause of which type did not hold. */
    static final ClassDesc CD_InvariantFailure = ClassDesc.of("souther.runtime.InvariantFailure");
    static final ClassDesc CD_InvariantFailureDeclared =
            ClassDesc.of("souther.runtime.InvariantFailure$Declared");
    static final MethodTypeDesc MTD_failureOf = MethodTypeDesc.of(CD_InvariantFailure, CD_String,
            CD_String, CD_String, CD_String, CD_String, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_failureUnnamed = MethodTypeDesc.of(CD_InvariantFailure,
            CD_String, CD_String, CD_String, CD_String, ConstantDescs.CD_int);
    /** {@code clause()}: the failing clause's name, or null where it was declared without one. */
    static final MethodTypeDesc MTD_failureClause = MethodTypeDesc.of(CD_String);
    /** {@code meta()}: the rejecting type, and the clause where it has a name. */
    static final MethodTypeDesc MTD_failureMeta = MethodTypeDesc.of(CD_Map);
    /** The failure side of a behavior's declared relation: which clause of which behavior did not
     *  hold, and which case of the answer it was about. */
    static final ClassDesc CD_EnsuresFailure = ClassDesc.of("souther.runtime.EnsuresFailure");
    /** The case a failure names, as the module that declares it and the name written there. */
    static final ClassDesc CD_DeclaredCase = ClassDesc.of("souther.runtime.DeclaredCase");
    /** Its constructor. */
    static final MethodTypeDesc MTD_declaredCase =
            MethodTypeDesc.of(ConstantDescs.CD_void, CD_String, CD_String);
    /** Its constructor. Written rather than a factory per shape of the two nullable parts, which
     *  would be four names for one value; a null is pushed for the part that is not there. */
    static final MethodTypeDesc MTD_ensuresFailure = MethodTypeDesc.of(ConstantDescs.CD_void,
            CD_String, CD_String, CD_String, CD_DeclaredCase, CD_DeclaredCase);
    /** The one abort either kind of broken constraint leaves by. */
    static final ClassDesc CD_ConstraintFailure = ClassDesc.of("souther.runtime.ConstraintFailure");
    static final MethodTypeDesc MTD_notHeld =
            MethodTypeDesc.of(CD_ConstraintViolation, CD_ConstraintFailure);
    static final ClassDesc CD_IntMath = ClassDesc.of("souther.runtime.IntMath");
    /** {@code (long, long) -> long}: overflow-checked Int arithmetic (spec §stdlib-int). */
    static final MethodTypeDesc MTD_intExact =
            MethodTypeDesc.of(ConstantDescs.CD_long, ConstantDescs.CD_long, ConstantDescs.CD_long);
    /** {@code (long) -> long}: overflow-checked Int negation (spec §stdlib-int) — the one value
     *  with no positive counterpart aborts here the same way a sum, a difference or a product
     *  outside the range does. */
    static final MethodTypeDesc MTD_intNegate =
            MethodTypeDesc.of(ConstantDescs.CD_long, ConstantDescs.CD_long);
    static final ClassDesc CD_DivisionByZero = ClassDesc.of("souther.runtime.DivisionByZero");
    static final ClassDesc CD_NotANumber = ClassDesc.of("souther.runtime.NotANumber");
    static final ClassDesc CD_Boolean = ClassDesc.of("java.lang.Boolean");
    static final ClassDesc CD_BigDecimal = ClassDesc.of("java.math.BigDecimal");
    static final ClassDesc CD_DecimalMath = ClassDesc.of("souther.runtime.DecimalMath");
    /** {@code DecimalMath add/subtract/multiply/divide(BigDecimal, BigDecimal) -> BigDecimal}: the
     *  four Decimal operators. One descriptor because the four kernels take and answer the same
     *  thing — the operator picks the name, not the shape. */
    static final MethodTypeDesc MTD_bdArith =
            MethodTypeDesc.of(CD_BigDecimal, CD_BigDecimal, CD_BigDecimal);
    /** The exact quotient a {@code /} answers, carried by a value of the runtime's own (ADR-0112,
     *  ADR-0116). */
    static final ClassDesc CD_Rational = ClassDesc.of("souther.runtime.Rational");
    static final ClassDesc CD_RationalMath = ClassDesc.of("souther.runtime.RationalMath");
    /** {@code RationalMath add/subtract/multiply/divide(Rational, Rational) -> Rational}: the four
     *  Rational operators, which take and answer the same thing. */
    static final MethodTypeDesc MTD_ratArith =
            MethodTypeDesc.of(CD_Rational, CD_Rational, CD_Rational);
    /** {@code (long, long) -> Rational}: the quotient of two whole numbers, which is exact and so
     *  leaves the operand type (ADR-0116). */
    static final MethodTypeDesc MTD_ratOfWholeNumbers =
            MethodTypeDesc.of(CD_Rational, ConstantDescs.CD_long, ConstantDescs.CD_long);
    /** {@code (long) -> Rational} and {@code (BigDecimal) -> Rational}: an operand read at its exact
     *  value where the operator has a Rational on the other side. */
    static final MethodTypeDesc MTD_ratFromInt =
            MethodTypeDesc.of(CD_Rational, ConstantDescs.CD_long);
    static final MethodTypeDesc MTD_ratFromDecimal = MethodTypeDesc.of(CD_Rational, CD_BigDecimal);
    /** {@code (Rational) -> Rational}: the negation, which answers the type it is given. */
    static final MethodTypeDesc MTD_ratNegate = MethodTypeDesc.of(CD_Rational, CD_Rational);
    /** The Souther value ([#stdlib-decimal]); the runtime maps it to {@code java.math.RoundingMode}. */
    static final ClassDesc CD_RoundingMode = ClassDesc.of("souther.runtime.RoundingMode");
    static final ClassDesc CD_LocalDate = ClassDesc.of("java.time.LocalDate");
    static final ClassDesc CD_LocalTime = ClassDesc.of("java.time.LocalTime");
    static final ClassDesc CD_LocalDateTime = ClassDesc.of("java.time.LocalDateTime");
    static final ClassDesc CD_Instant = ClassDesc.of("java.time.Instant");
    static final ClassDesc CD_Lists = ClassDesc.of("souther.runtime.Lists");
    static final ClassDesc CD_Strings = ClassDesc.of("souther.runtime.Strings");
    static final ClassDesc CD_Predicate = ClassDesc.of("java.util.function.Predicate");
    /** {@code Predicate.test(Object)}: whether the whole of a subject is one of the strings a
     *  pattern's machine accepts, asked of the constant {@link #BSM_pattern} loads. */
    static final MethodTypeDesc MTD_predicate_test =
            MethodTypeDesc.of(ConstantDescs.CD_boolean, ConstantDescs.CD_Object);
    static final ClassDesc CD_Patterns = ClassDesc.of("souther.runtime.Patterns");
    /** {@code Patterns.matches(Predicate, String)} as an evaluated class reaches it: the machine's
     *  walk, given the checkpoint {@link CodegenContext#callRuntime} adds. No class that ships calls
     *  it, so there is no entry without the checkpoint to call. */
    static final MethodTypeDesc MTD_Patterns_matches =
            MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_Predicate, CD_String);
    /** {@code Patterns.read(Lookup, String, Class, String...)}: the bootstrap of the constant a
     *  pattern's machine is loaded as, handed the strings its image was cut into. The constant is a
     *  {@code Predicate}, so a class names this runtime and the JDK and nothing of what runs it. */
    static final DirectMethodHandleDesc BSM_pattern = ConstantDescs.ofConstantBootstrap(
            CD_Patterns, "read", CD_Predicate, ConstantDescs.CD_String.arrayType());
    static final ClassDesc CD_Maps = ClassDesc.of("souther.runtime.Maps");
    static final ClassDesc CD_Sets = ClassDesc.of("souther.runtime.Sets");
    static final ClassDesc CD_Representations = ClassDesc.of("souther.runtime.Representations");
    static final ClassDesc CD_Temporals = ClassDesc.of("souther.runtime.Temporals");    static final ClassDesc CD_Option = ClassDesc.of("souther.runtime.Option");
    static final ClassDesc CD_Options = ClassDesc.of("souther.runtime.Options");
    static final ClassDesc CD_OptionSome = CD_Option.nested("Some");
    static final ClassDesc CD_OptionNone = CD_Option.nested("None");
    static final ClassDesc CD_IllegalStateException = ClassDesc.of("java.lang.IllegalStateException");

    static final MethodTypeDesc MTD_void = MethodTypeDesc.of(ConstantDescs.CD_void);
    static final MethodTypeDesc MTD_Result_Object = MethodTypeDesc.of(CD_Result, CD_Object);
    static final MethodTypeDesc MTD_Object = MethodTypeDesc.of(CD_Object);
    static final MethodTypeDesc MTD_size = MethodTypeDesc.of(ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_ArrayList_add = MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_Object);
    static final MethodTypeDesc MTD_List_copyOf = MethodTypeDesc.of(CD_List, CD_Collection);
    static final MethodTypeDesc MTD_Lists_concat = MethodTypeDesc.of(CD_List, CD_List, CD_List);
    static final MethodTypeDesc MTD_Lists_append = MethodTypeDesc.of(CD_List, CD_List, CD_Object);
    static final MethodTypeDesc MTD_Lists_sort = MethodTypeDesc.of(CD_List, CD_List);
    static final MethodTypeDesc MTD_Lists_build =
            MethodTypeDesc.of(CD_List, CD_Fn, CD_List, ConstantDescs.CD_long);
    static final MethodTypeDesc MTD_Lists_grow = MethodTypeDesc.of(CD_List, CD_List, CD_Object);
    static final MethodTypeDesc MTD_Lists_growAll = MethodTypeDesc.of(CD_List, CD_List, CD_List);
    static final MethodTypeDesc MTD_Maps_build =
            MethodTypeDesc.of(CD_Map, CD_Fn, CD_List, ConstantDescs.CD_long);
    static final MethodTypeDesc MTD_Maps_put = MethodTypeDesc.of(CD_Map, CD_Map, CD_Object, CD_Object);
    static final MethodTypeDesc MTD_Lists_builder = MethodTypeDesc.of(CD_List);
    static final MethodTypeDesc MTD_Lists_sealed = MethodTypeDesc.of(CD_List, CD_List);
    static final MethodTypeDesc MTD_Maps_builder = MethodTypeDesc.of(CD_Map);
    static final MethodTypeDesc MTD_Maps_sealed = MethodTypeDesc.of(CD_Map, CD_Map);
    static final MethodTypeDesc MTD_next = MethodTypeDesc.of(CD_Object);
    static final MethodTypeDesc MTD_Strings_split = MethodTypeDesc.of(CD_List, CD_String, CD_String);
    static final MethodTypeDesc MTD_Strings_join = MethodTypeDesc.of(CD_String, CD_List, CD_String);
    static final MethodTypeDesc MTD_Strings_replace =
            MethodTypeDesc.of(CD_String, CD_String, CD_String, CD_String);
    static final MethodTypeDesc MTD_Strings_words = MethodTypeDesc.of(CD_List, CD_String);
    static final MethodTypeDesc MTD_Strings_fromInt = MethodTypeDesc.of(CD_String, ConstantDescs.CD_long);
    static final ClassDesc CD_Comparable = ClassDesc.of("java.lang.Comparable");
    static final MethodTypeDesc MTD_compareTo_Object = MethodTypeDesc.of(ConstantDescs.CD_int, CD_Object);
    /** {@code Strings.compare(String, String)}: the language's order on text. */
    static final MethodTypeDesc MTD_Strings_compare =
            MethodTypeDesc.of(ConstantDescs.CD_int, CD_String, CD_String);

    /** {@code Integer.compare(int, int)}: the sign of two places in an enumeration's declaration,
     *  which is what a {@code compareTo} over a newtype wrapping one answers with. */
    static final ClassDesc CD_Integer = ClassDesc.of("java.lang.Integer");
    static final MethodTypeDesc MTD_Integer_compare =
            MethodTypeDesc.of(ConstantDescs.CD_int, ConstantDescs.CD_int, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_Map_put = MethodTypeDesc.of(CD_Object, CD_Object, CD_Object);
    static final MethodTypeDesc MTD_Map_containsKey =
            MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_Object);
    static final MethodTypeDesc MTD_apply = MethodTypeDesc.of(CD_Object, CD_Object);
    static final MethodTypeDesc MTD_orThrow = MethodTypeDesc.of(CD_Object, CD_Result);
    /** {@code orThrow(Result, module, line, column)}: the same, naming the construction. */
    static final MethodTypeDesc MTD_orThrowAt = MethodTypeDesc.of(CD_Object, CD_Result, CD_String,
            ConstantDescs.CD_int, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_placedAt = MethodTypeDesc.of(CD_ConstraintViolation, CD_String,
            ConstantDescs.CD_int, ConstantDescs.CD_int);
    static final ClassDesc CD_StepsGotPast = ClassDesc.of("souther.compiler.execute.StepsGotPast");
    static final MethodTypeDesc MTD_passed = MethodTypeDesc.of(ConstantDescs.CD_void, CD_String,
            ConstantDescs.CD_int, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_left = MethodTypeDesc.of(ConstantDescs.CD_void);
    static final ClassDesc CD_StringBuilder = ClassDesc.of("java.lang.StringBuilder");
    static final MethodTypeDesc MTD_SB_appendString =
            MethodTypeDesc.of(CD_StringBuilder, CD_String);
    static final MethodTypeDesc MTD_SB_appendObject =
            MethodTypeDesc.of(CD_StringBuilder, CD_Object);
    static final MethodTypeDesc MTD_SB_appendLong =
            MethodTypeDesc.of(CD_StringBuilder, ConstantDescs.CD_long);
    static final MethodTypeDesc MTD_SB_appendBoolean =
            MethodTypeDesc.of(CD_StringBuilder, ConstantDescs.CD_boolean);
    static final MethodTypeDesc MTD_toString = MethodTypeDesc.of(CD_String);
    static final MethodTypeDesc MTD_Long_valueOf = MethodTypeDesc.of(CD_Long, ConstantDescs.CD_long);
    static final MethodTypeDesc MTD_Boolean_valueOf =
            MethodTypeDesc.of(CD_Boolean, ConstantDescs.CD_boolean);

    // --- Raoh 0.6.0 decode/encode targets (generated code depends on Raoh directly; spec §codec-generation) ---
    static final ClassDesc CD_Class = ClassDesc.of("java.lang.Class");
    static final ClassDesc CD_RDecoder = ClassDesc.of("net.unit8.raoh.decode.Decoder");
    static final ClassDesc CD_REncoder = ClassDesc.of("net.unit8.raoh.encode.Encoder");
    static final ClassDesc CD_RResult = ClassDesc.of("net.unit8.raoh.Result");
    static final ClassDesc CD_ROk = ClassDesc.of("net.unit8.raoh.Ok");
    static final ClassDesc CD_RErr = ClassDesc.of("net.unit8.raoh.Err");
    static final ClassDesc CD_RIssues = ClassDesc.of("net.unit8.raoh.Issues");
    static final ClassDesc CD_RPath = ClassDesc.of("net.unit8.raoh.Path");
    static final ClassDesc CD_ObjectDecoders = ClassDesc.of("net.unit8.raoh.decode.ObjectDecoders");
    static final ClassDesc CD_MapDecoders = ClassDesc.of("net.unit8.raoh.decode.map.MapDecoders");
    static final ClassDesc CD_JsonDecoders = ClassDesc.of("net.unit8.raoh.json.JsonDecoders");
    /** Jackson's node, which a JSON decoder reads: the shape it holds is asked of the node itself. */
    static final ClassDesc CD_JsonNode = ClassDesc.of("tools.jackson.databind.JsonNode");
    static final ClassDesc CD_JsonNodeType = ClassDesc.of("tools.jackson.databind.node.JsonNodeType");
    static final ClassDesc CD_Locale = ClassDesc.of("java.util.Locale");
    static final MethodTypeDesc MTD_nodePredicate = MethodTypeDesc.of(ConstantDescs.CD_boolean);
    static final MethodTypeDesc MTD_getNodeType = MethodTypeDesc.of(CD_JsonNodeType);
    static final MethodTypeDesc MTD_enumName = MethodTypeDesc.of(CD_String);
    static final MethodTypeDesc MTD_toLowerCase = MethodTypeDesc.of(CD_String, CD_Locale);
    static final ClassDesc CD_JooqDecoders = ClassDesc.of("net.unit8.raoh.jooq.JooqRecordDecoders");
    static final ClassDesc CD_RDecoders = ClassDesc.of("net.unit8.raoh.decode.Decoders");
    static final ClassDesc CD_RVariant = CD_RDecoders.nested("Variant");
    /** Raoh's {@code CombinePart}: what a {@code field(...)} answers. Deliberately not a
     *  {@code Decoder} — what field a component consumes is part of a schema, and an ordinary
     *  decoder wrapper would erase it — so it carries its own {@code decode} and an
     *  {@code asDecoder()} for the positions that want a decoder. */
    static final ClassDesc CD_CombinePart = ClassDesc.of("net.unit8.raoh.decode.combinator.CombinePart");
    static final ClassDesc CD_StringDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.StringDecoder");
    static final ClassDesc CD_LongDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.LongDecoder");
    static final ClassDesc CD_BoolDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.BoolDecoder");
    static final ClassDesc CD_DecimalDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.DecimalDecoder");
    static final ClassDesc CD_TemporalDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.TemporalDecoder");
    static final ClassDesc CD_ListDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.ListDecoder");
    static final ClassDesc CD_RecordDecoder = ClassDesc.of("net.unit8.raoh.decode.builtin.RecordDecoder");
    static final ClassDesc CD_ObjectEncoders = ClassDesc.of("net.unit8.raoh.encode.ObjectEncoders");
    static final ClassDesc CD_MapEncoders = ClassDesc.of("net.unit8.raoh.encode.MapEncoders");
    static final ClassDesc CD_MapEncVariant = CD_MapEncoders.nested("Variant");

    // Souther Result stays for the behavior/__construct side (Raoh-free)
    static final MethodTypeDesc MTD_Result_ok = MethodTypeDesc.of(CD_Result, CD_Object);
    static final MethodTypeDesc MTD_Result_err = MethodTypeDesc.of(CD_Result, CD_Object);
    // Raoh decode/encode SAMs, factories, combinators
    static final MethodTypeDesc MTD_Rdecode = MethodTypeDesc.of(CD_RResult, CD_Object, CD_RPath);
    static final MethodTypeDesc MTD_Rencode = MethodTypeDesc.of(CD_Object, CD_Object);
    static final MethodTypeDesc MTD_Rdecoder = MethodTypeDesc.of(CD_RDecoder);
    static final MethodTypeDesc MTD_Rencoder = MethodTypeDesc.of(CD_REncoder);
    static final MethodTypeDesc MTD_leafString = MethodTypeDesc.of(CD_StringDecoder);
    /** {@code Strings.admit(String):String}, text let into the domain, lifted into a
     *  {@code Function} at the call site that reaches for one. */
    static final MethodTypeDesc MTD_admit = MethodTypeDesc.of(CD_String, CD_String);
    /** What asking whether text is a {@code String} answers ({@code Strings.admission}) and the
     *  two refusals a decoder says apart. */
    static final ClassDesc CD_TextAdmission = ClassDesc.of("souther.runtime.TextAdmission");
    static final ClassDesc CD_TextAdmitted = ClassDesc.of("souther.runtime.TextAdmission$Admitted");
    static final ClassDesc CD_TextNotText = ClassDesc.of("souther.runtime.TextAdmission$NotText");
    static final MethodTypeDesc MTD_admission = MethodTypeDesc.of(CD_TextAdmission, CD_String);
    /** A generated decoder's {@code __text(TextAdmission, Path)}: the {@code Result} an admission
     *  is, for {@code Decoder.flatMapWithPath}. */
    static final MethodTypeDesc MTD_textOfAdmission =
            MethodTypeDesc.of(CD_RResult, CD_TextAdmission, CD_RPath);
    static final MethodTypeDesc MTD_admittedText = MethodTypeDesc.of(CD_String);
    static final MethodTypeDesc MTD_mapOfNone = MethodTypeDesc.of(CD_Map);
    /** {@code StringDecoder.from(Decoder<I,String>)} — wraps a plain string-producing decoder back
     *  into a {@link CD_StringDecoder} so the fluent constraint methods after it (following
     *  {@code Strings.admission}, not {@code StringDecoder.normalize()}) still resolve. */
    static final MethodTypeDesc MTD_stringDecoderFrom = MethodTypeDesc.of(CD_StringDecoder, CD_RDecoder);
    /** {@code StringDecoder.oneOf(String...)}: Raoh's constraint that a string is one of these. */
    static final MethodTypeDesc MTD_stringOneOf =
            MethodTypeDesc.of(CD_StringDecoder, CD_String.arrayType());
    static final MethodTypeDesc MTD_leafLong = MethodTypeDesc.of(CD_LongDecoder);
    /** {@code new LongDecoder(Decoder)} and its siblings, over a decoder that asks the language
     *  first. */
    static final MethodTypeDesc MTD_wrappingInit =
            MethodTypeDesc.of(ConstantDescs.CD_void, CD_RDecoder);
    static final ClassDesc CD_BoundaryScalars = ClassDesc.of("souther.runtime.BoundaryScalars");
    static final MethodTypeDesc MTD_leafBool = MethodTypeDesc.of(CD_BoolDecoder);
    static final MethodTypeDesc MTD_leafDecimal = MethodTypeDesc.of(CD_DecimalDecoder);
    static final MethodTypeDesc MTD_leafTemporal = MethodTypeDesc.of(CD_TemporalDecoder);
    /** {@code Object.getClass()}, {@code Class.getSimpleName()}, {@code Map.of} of two entries and
     *  {@code JsonNode}'s yes-or-no questions about the number it holds. */
    static final MethodTypeDesc MTD_getClass = MethodTypeDesc.of(CD_Class);
    static final MethodTypeDesc MTD_getSimpleName = MethodTypeDesc.of(CD_String);
    static final MethodTypeDesc MTD_mapOf2 =
            MethodTypeDesc.of(CD_Map, CD_Object, CD_Object, CD_Object, CD_Object);
    static final MethodTypeDesc MTD_nodeIs = MethodTypeDesc.of(ConstantDescs.CD_boolean);
    static final ClassDesc CD_Number = ClassDesc.of("java.lang.Number");
    /** {@code JsonNode.numberValue():Number} — the carrier a JSON number node holds. */
    static final MethodTypeDesc MTD_nodeNumberValue = MethodTypeDesc.of(CD_Number);
    /** What a string decoder's {@code flatMapWithPath} calls a temporal's text question at: the text
     *  and the path in, the result out. */
    static final MethodTypeDesc MTD_temporalText = MethodTypeDesc.of(CD_RResult, CD_String, CD_RPath);
    /** {@code Temporals.dateRefusal(Object):String} and its siblings. */
    static final MethodTypeDesc MTD_temporalRefusal = MethodTypeDesc.of(CD_String, CD_Object);
    static final MethodTypeDesc MTD_field = MethodTypeDesc.of(CD_CombinePart, CD_String, CD_RDecoder);
    static final MethodTypeDesc MTD_nullableField = MethodTypeDesc.of(CD_CombinePart, CD_String, CD_RDecoder);
    /** {@code CombinePart}'s own decode, and the conversion for a position that wants a decoder. */
    static final MethodTypeDesc MTD_partDecode = MethodTypeDesc.of(CD_RResult, CD_Object, CD_RPath);
    static final MethodTypeDesc MTD_asDecoder = MethodTypeDesc.of(CD_RDecoder);
    static final MethodTypeDesc MTD_listDec = MethodTypeDesc.of(CD_ListDecoder, CD_RDecoder);
    /** {@code nullable(dec)} — reads null as an absent value rather than a required one. */
    static final MethodTypeDesc MTD_nullableDec = MethodTypeDesc.of(CD_RDecoder, CD_RDecoder);
    static final MethodTypeDesc MTD_mapDec = MethodTypeDesc.of(CD_RecordDecoder, CD_RDecoder);
    static final MethodTypeDesc MTD_Rvariant = MethodTypeDesc.of(CD_RVariant, CD_String, CD_RDecoder);
    static final MethodTypeDesc MTD_Rdiscriminate =
            MethodTypeDesc.of(CD_RDecoder, CD_String, CD_RDecoder, CD_RVariant.arrayType());
    static final MethodTypeDesc MTD_Rok = MethodTypeDesc.of(CD_RResult, CD_Object);
    static final MethodTypeDesc MTD_Rerr = MethodTypeDesc.of(CD_RResult, CD_RIssues);
    static final MethodTypeDesc MTD_Rfail = MethodTypeDesc.of(CD_RResult, CD_RPath, CD_String, CD_String);
    static final MethodTypeDesc MTD_Rencode_leaf = MethodTypeDesc.of(CD_REncoder);
    static final MethodTypeDesc MTD_Rencode_list = MethodTypeDesc.of(CD_REncoder, CD_REncoder);
    static final ClassDesc CD_Function = ClassDesc.of("java.util.function.Function");
    // Newtype-keyed Map codec: decode remaps String keys into the key newtype via
    // flatMapWithPath + a generated $Dec.__rekey helper; encode renders keys bare via Maps.mapKeys.
    static final ClassDesc CD_BiFunction = ClassDesc.of("java.util.function.BiFunction");
    static final ClassDesc CD_Iterator = ClassDesc.of("java.util.Iterator");
    static final ClassDesc CD_MapEntry = CD_Map.nested("Entry");
    static final MethodTypeDesc MTD_flatMapWithPath = MethodTypeDesc.of(CD_RDecoder, CD_BiFunction);
    static final MethodTypeDesc MTD_rekey = MethodTypeDesc.of(CD_RResult, CD_Map, CD_RPath);
    static final MethodTypeDesc MTD_fromName = MethodTypeDesc.of(CD_RResult, CD_String, CD_RPath);
    /** The synthetic {@code static String __tag(Object)} an enumeration's sealed interface carries:
     *  which case a value is, as the name its boundary form uses. */
    static final String TAG_METHOD = "__tag";
    static final MethodTypeDesc MTD_tag = MethodTypeDesc.of(CD_String, CD_Object);
    /** {@code static int __order(Object)} / {@code static Comparator __ordering()}: an enumeration's
     *  declaration order, held by the sum rather than by its case values. */
    static final String ORDER_METHOD = "__order";
    static final String ORDERING_METHOD = "__ordering";

    static final MethodTypeDesc MTD_order = MethodTypeDesc.of(ConstantDescs.CD_int, CD_Object);
    static final ClassDesc CD_Comparator = ClassDesc.of("java.util.Comparator");
    static final ClassDesc CD_ToIntFunction = ClassDesc.of("java.util.function.ToIntFunction");
    static final MethodTypeDesc MTD_ordering = MethodTypeDesc.of(CD_Comparator);
    static final MethodTypeDesc MTD_entrySet = MethodTypeDesc.of(CD_Set);
    static final MethodTypeDesc MTD_iterator = MethodTypeDesc.of(CD_Iterator);
    static final MethodTypeDesc MTD_hasNext = MethodTypeDesc.of(ConstantDescs.CD_boolean);
    static final MethodTypeDesc MTD_getKeyValue = MethodTypeDesc.of(CD_Object);
    static final MethodTypeDesc MTD_Path_append = MethodTypeDesc.of(CD_RPath, CD_String);
    static final MethodTypeDesc MTD_mapKeys = MethodTypeDesc.of(CD_Map, CD_Map, CD_Function);
    static final MethodTypeDesc MTD_mapKeysWith = MethodTypeDesc.of(CD_Map, CD_Function, CD_Map);
    /** {@code Lists.map(Function, List)} — a crossing's canonicalization recursing into a
     *  {@code List}'s elements. */
    static final MethodTypeDesc MTD_Lists_map = MethodTypeDesc.of(CD_List, CD_Function, CD_List);
    /** {@code Sets.map(Function, Set)} — the same, deduplicating where canonicalization collapses
     *  two elements into one. */
    static final MethodTypeDesc MTD_Sets_map = MethodTypeDesc.of(CD_Set, CD_Function, CD_Set);
    /** {@code Options.mapWith(Function, Option)} — the same, keeping the {@code Option} shape
     *  rather than unwrapping it the way {@link #MTD_encodedOrNull} does. */
    static final MethodTypeDesc MTD_optionMapWith = MethodTypeDesc.of(CD_Option, CD_Function, CD_Option);
    /** {@code Maps.canonicalizeWith(Map, Function, Function)} — key and value in one pass, failing
     *  on a canonicalization collision rather than the encoder-side {@link #MTD_mapKeysWith}'s
     *  overwrite ({@code CanonicalizeAtCrossing}). */
    static final MethodTypeDesc MTD_mapsCanonicalizeWith =
            MethodTypeDesc.of(CD_Map, CD_Map, CD_Function, CD_Function);
    /** {@code Maps.canonicalizeWithCaptured(Function, Function, Map)} — the same, the map last, for
     *  a {@code Map} nested inside another container's single captured element function. */
    static final MethodTypeDesc MTD_mapsCanonicalizeWithCaptured =
            MethodTypeDesc.of(CD_Map, CD_Function, CD_Function, CD_Map);
    /** {@code Function.identity()} — the side of a crossing's {@code Map} canonicalization that
     *  does not reach a {@code String}. */
    static final MethodTypeDesc MTD_functionIdentity = MethodTypeDesc.of(CD_Function);
    /** {@code Encoder.contramap(Function)}: pre-processes the value an element encoder receives —
     * a nested Set is listed, a nested newtype-keyed Map has its keys rendered bare. */
    static final MethodTypeDesc MTD_Rencoder_contramap = MethodTypeDesc.of(CD_REncoder, CD_Function);
    /** {@code Encoder.andThen(Encoder)}: post-processes what an element encoder produced — a Set's
     * array and a Map's object are put in the order their own external representations give. */
    static final MethodTypeDesc MTD_Rencoder_andThen = MethodTypeDesc.of(CD_REncoder, CD_REncoder);
    static final MethodTypeDesc MTD_Sets_toList = MethodTypeDesc.of(CD_List, CD_Set);
    /** {@code Sets.repeated(List)}: the repeats {@link RaohListUnique} reports, found by the
     *  language's equality, Raoh-free like the rest of {@code Sets} (souther.runtime.Sets). */
    static final MethodTypeDesc MTD_Sets_repeated = MethodTypeDesc.of(CD_List, CD_List);
    /** {@code Representations.sortedArray/sortedObject}: an encoded collection, put in order. */
    static final MethodTypeDesc MTD_Representations_sorted = MethodTypeDesc.of(CD_Object, CD_Object);
    /** {@code Representations.canonicalNumber}: an amount, written the one way an amount is. */
    static final MethodTypeDesc MTD_canonicalNumber = MethodTypeDesc.of(CD_BigDecimal, CD_BigDecimal);
    /** {@code Decoder.map(Function)}: turns a {@code Decoder<I, List<T>>} into a {@code Decoder<I, Set<T>>}. */
    static final MethodTypeDesc MTD_Rdecoder_map = MethodTypeDesc.of(CD_RDecoder, CD_Function);
    // A newtype's invariant as Raoh constraints on its leaf decoder (issue #83): the recognised
    // shapes call the typed decoder's own constraint, and what is left calls `refine` with the
    // invariant as a predicate.
    /** {@code TemporalDecoder.refine(Predicate, code, message)}: the temporal leaf narrowed to what
     *  the language can hold — a {@code Time} and a {@code DateTime} to the second. Returns the
     *  temporal decoder itself, so a chain stays one. */
    static final MethodTypeDesc MTD_refineTemporal =
            MethodTypeDesc.of(CD_TemporalDecoder, CD_Predicate, CD_String, CD_String);
    /** {@code StringDecoder.refine(Predicate, code, message)}: the text held to what the type can
     *  name, before a parse that would fold what it says into something else. Returns the string
     *  decoder itself, so the parse still chains off it. */
    static final MethodTypeDesc MTD_refineString =
            MethodTypeDesc.of(CD_StringDecoder, CD_Predicate, CD_String, CD_String);
    static final MethodTypeDesc MTD_strLengthBound = MethodTypeDesc.of(CD_StringDecoder, ConstantDescs.CD_int);
    /** {@code StringDecoder.refine(Predicate, BiFunction)}: the failure built by the caller, and the
     *  string decoder itself back so the chain of string constraints goes on. */
    static final MethodTypeDesc MTD_refineStringFailing =
            MethodTypeDesc.of(CD_StringDecoder, CD_Predicate, CD_BiFunction);
    /** {@code Map.of(key, value)}: the metadata of one entry. */
    static final MethodTypeDesc MTD_mapOfOne = MethodTypeDesc.of(CD_Map, CD_Object, CD_Object);
    static final MethodTypeDesc MTD_longBound = MethodTypeDesc.of(CD_LongDecoder, ConstantDescs.CD_long);
    static final MethodTypeDesc MTD_longSign = MethodTypeDesc.of(CD_LongDecoder);
    static final MethodTypeDesc MTD_decBound = MethodTypeDesc.of(CD_DecimalDecoder, CD_BigDecimal);
    static final MethodTypeDesc MTD_decSign = MethodTypeDesc.of(CD_DecimalDecoder);
    /** A list's element-count bound ({@code minSize}/{@code maxSize}/{@code fixedSize}) and its
     *  argument-free constraints ({@code nonempty}/{@code unique}). */
    static final MethodTypeDesc MTD_listSizeBound =
            MethodTypeDesc.of(CD_ListDecoder, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_listSign = MethodTypeDesc.of(CD_ListDecoder);
    /** {@code Decoder.refine(Predicate, BiFunction)}: the failure is built by the caller, so it is a
     *  {@code Result.fail} (resolvable) rather than the {@code failCustom} the message overload makes. */
    static final MethodTypeDesc MTD_Rrefine = MethodTypeDesc.of(CD_RDecoder, CD_Predicate, CD_BiFunction);
    /** {@code Decoder.refine(Predicate, code, message)}, on a decoder that is no longer a typed one. */
    static final MethodTypeDesc MTD_Rrefine_message =
            MethodTypeDesc.of(CD_RDecoder, CD_Predicate, CD_String, CD_String);
    static final MethodTypeDesc MTD_invariantFailure = MethodTypeDesc.of(CD_RResult, CD_Object, CD_RPath);
    /** The same helper with the failing clause's name captured ahead of the two SAM arguments. */
    static final MethodTypeDesc MTD_invariantFailureNamed =
            MethodTypeDesc.of(CD_RResult, CD_String, CD_Object, CD_RPath);
    /** The invariant's helper, with which clause it is captured beside the name: the declaration's
     *  module, the declaration, and the clause's place among its clauses. */
    static final MethodTypeDesc MTD_invariantFailureOfAClause = MethodTypeDesc.of(CD_RResult,
            CD_String, CD_String, CD_String, ConstantDescs.CD_int, CD_Object, CD_RPath);
    static final MethodTypeDesc MTD_Rfail4 =
            MethodTypeDesc.of(CD_RResult, CD_RPath, CD_String, CD_String, CD_Map);
    static final MethodTypeDesc MTD_Rencode_variant =
            MethodTypeDesc.of(CD_MapEncVariant, CD_Class, CD_String, CD_REncoder);
    static final MethodTypeDesc MTD_Rencode_discriminate =
            MethodTypeDesc.of(CD_REncoder, CD_String, CD_MapEncVariant.arrayType());
    static final MethodTypeDesc MTD_Issues_merge = MethodTypeDesc.of(CD_RIssues, CD_RIssues);
    static final MethodTypeDesc MTD_Issues_isEmpty = MethodTypeDesc.of(ConstantDescs.CD_boolean);
    static final MethodTypeDesc MTD_Err_issues = MethodTypeDesc.of(CD_RIssues);
    static final MethodTypeDesc MTD_nested = MethodTypeDesc.of(CD_RDecoder, CD_RDecoder);
    static final MethodTypeDesc MTD_ofNullable = MethodTypeDesc.of(CD_Option, CD_Object);
    /** {@code Options.encodedOrNull(inner, opt)} — an absent member is written null. */
    static final MethodTypeDesc MTD_encodedOrNull =
            MethodTypeDesc.of(CD_Object, CD_Function, CD_Option);
    static final MethodTypeDesc MTD_error = MethodTypeDesc.of(CD_Object);
    // Per-source (JSON / jOOQ) decode targets (spec §codec-generation). Every source's `field` answers a
    // `CombinePart`; the three differ only in the input type they read, which is erased.
    static final ClassDesc CD_JooqRecordDecoder = ClassDesc.of("net.unit8.raoh.jooq.JooqRecordDecoder");
    /**
     * The classes generated code names from a library this compiler is not built against, each a
     * class of its package and a member of none.
     *
     * <p>A class of the runtime or of the platform is asked what it is, and these cannot be: a
     * program reading database records brings the library, and a compiler run without it still
     * writes the decoders that call it. So what each is, is said here beside its name.
     */
    static final Set<ClassDesc> OF_A_LIBRARY_NOT_HELD = Set.of(
            CD_JooqDecoders, CD_JooqRecordDecoder,
            ClassDesc.of("org.jooq.Record"));
    static final MethodTypeDesc MTD_fieldJooq =
            MethodTypeDesc.of(CD_CombinePart, CD_String, CD_RDecoder);
    static final MethodTypeDesc MTD_nullableFieldJooq =
            MethodTypeDesc.of(CD_CombinePart, CD_String, CD_RDecoder);

    // Value-equality / hashCode targets, shared by the value-class equality codegen and `==`. The
    // rule is the runtime's: what a Decimal's identity ignores and what a container answers is
    // written once in `Values`, and the emitted call selects the overload the static type allows.
    static final ClassDesc CD_Values = ClassDesc.of("souther.runtime.Values");
    static final ClassDesc CD_Tuple = ClassDesc.of("souther.runtime.Tuple");
    static final MethodTypeDesc MTD_Tuple_ofOwned =
            MethodTypeDesc.of(CD_Tuple, CD_Object.arrayType());
    static final ClassDesc CD_TuplePair = ClassDesc.of("souther.runtime.Tuple$Pair");
    static final MethodTypeDesc MTD_TuplePair_init =
            MethodTypeDesc.of(ConstantDescs.CD_void, CD_Object, CD_Object);
    static final MethodTypeDesc MTD_Tuple_get =
            MethodTypeDesc.of(CD_Object, ConstantDescs.CD_int);
    static final MethodTypeDesc MTD_Values_equal =
            MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_Object, CD_Object);
    static final MethodTypeDesc MTD_Values_equalDecimal =
            MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_BigDecimal, CD_BigDecimal);
    static final MethodTypeDesc MTD_Values_hash =
            MethodTypeDesc.of(ConstantDescs.CD_int, CD_Object);
    static final MethodTypeDesc MTD_Values_hashDecimal =
            MethodTypeDesc.of(ConstantDescs.CD_int, CD_BigDecimal);
    /** {@code Values.compare(Object, Object, WorkCheckpoint)}: the order an evaluated class reads off
     *  two values whose own {@code compareTo} is the order. */
    static final MethodTypeDesc MTD_Values_compare =
            MethodTypeDesc.of(ConstantDescs.CD_int, CD_Object, CD_Object, CD_WorkCheckpoint);
    /** {@code Object.equals(Object)} — a constant receiver compares against a value that may be null. */
    static final MethodTypeDesc MTD_equalsObject =
            MethodTypeDesc.of(ConstantDescs.CD_boolean, CD_Object);
    static final MethodTypeDesc MTD_Long_hashCode =
            MethodTypeDesc.of(ConstantDescs.CD_int, ConstantDescs.CD_long);
}
