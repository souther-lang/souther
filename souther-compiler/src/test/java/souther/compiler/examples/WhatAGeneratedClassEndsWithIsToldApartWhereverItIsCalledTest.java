package souther.compiler.examples;

import net.unit8.raoh.decode.Decoder;
import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.ast.Hir;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.Sig;
import souther.compiler.codegen.Backend;
import souther.compiler.evaluate.RanShort;
import souther.compiler.execute.BoundaryValues;
import souther.compiler.execute.ConstantConstruction;
import souther.compiler.execute.ConstantOutcome;
import souther.compiler.execute.ExampleExecution;
import souther.compiler.execute.RowTrials;
import souther.compiler.execute.WrittenValue;
import souther.compiler.execute.jvm.JvmDeadlines;
import souther.compiler.execute.jvm.JvmProgramExecution;
import souther.compiler.execute.jvm.JvmProgramImage;
import souther.compiler.execute.jvm.JvmProgramImages;
import souther.compiler.generated.EvaluationArtifact;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.generated.JsonBoundary;
import souther.compiler.generated.MemoryClassLoader;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.observe.ArmObservation;
import souther.compiler.observe.Shortage;
import souther.compiler.partition.FixtureTemplate;
import souther.compiler.query.Compilation;
import souther.compiler.query.ExampleExecutions;
import souther.compiler.query.Output;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeReachName;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;
import souther.runtime.ConstraintViolation;
import souther.runtime.InvariantFailure;

import tools.jackson.databind.node.StringNode;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeModel;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A class this compile generated is called to build a value, and to make a value a member of a union
 * and back. What it ends with there is told apart as it is where a behavior is applied: running short
 * says nothing of the value, an abort refuses it, and anything else is not about the value at all.
 *
 * <p>Held by classes that end so, put in the place of the ones that were generated.
 */
class WhatAGeneratedClassEndsWithIsToldApartWhereverItIsCalledTest {

    private static final String SOURCE = """
            module g

            data Code = String
            data Missing
            data Positive = Int
                invariant positive = value > 0

            behavior load : () -> Code
            behavior count : () -> Int | Missing
            behavior keep : (code: Code) -> Code
            let keep (code) = code
            """;

    private static final Compilation COMPILED =
            ACompiledModel.checks(Compilation.ofSource(SOURCE, "Main"));

    private static final Map<String, ClassFileImage> GENERATED = COMPILED.classes();

    private static final ExampleExecution ASKED =ExampleExecutions.of(COMPILED.db(), "g");

    /** Called by the class standing in for the generated codec. Ends as the text it reads names. */
    public static final class Failing {

        private Failing() {}

        // Ending is what it is called for, by bytecode that no annotation is read for.
        @SuppressWarnings("DoNotCallSuggester")
        public static void noRuntime() {
            throw new NoClassDefFoundError("souther/runtime/Sets");
        }

        public static Decoder<Object, Object> decoder() {
            return (raw, _) -> {
                switch ((String) raw) {
                    case "the stack" -> throw new StackOverflowError();
                    case "a rule" -> throw ConstraintViolation.notHeld(
                            InvariantFailure.unnamed("g", "Positive", "g", "Positive", 0));
                    case "the memory" -> throw new OutOfMemoryError();
                    case "no runtime" -> throw new NoClassDefFoundError("souther/runtime/Sets");
                    case "an initializer" -> throw new ExceptionInInitializerError(
                            new NullPointerException());
                    default -> throw new AssertionError(raw);
                }
            };
        }
    }

    @Test
    void aDecoderEndingIsReadAsAnyGeneratedCodeEndingIs() {
        Type.Ref code = assertInstanceOf(Type.Ref.class, sig("load").outputType());
        ClassDesc failing = Failing.class.describeConstable().orElseThrow();
        BoundaryValues values = FixtureReader.constructing(ASKED.forExamples(), ASKED.symbols(),
                ASKED.sums(), ASKED.kinds(), ASKED.fieldTypes(),
                loaderWhere("decoder",
                        in -> in.invokestatic(failing, "decoder", MethodTypeDesc.of(
                                Decoder.class.describeConstable().orElseThrow())).areturn()),
                ASKED.definitions());

        assertEquals(new BoundaryValues.Built.RanOut(),
                values.buildAlone(code, reading(code, "the stack")).orElseThrow());
        assertEquals(new BoundaryValues.Built.RanOut(),
                values.buildAnswer(sig("load").out(), reading(code, "the stack")));
        assertInstanceOf(BoundaryValues.Built.Refused.class,
                values.buildAlone(code, reading(code, "a rule")).orElseThrow());
        assertThrows(OutOfMemoryError.class,
                () -> values.buildAlone(code, reading(code, "the memory")));
        assertThrows(NoClassDefFoundError.class,
                () -> values.buildAlone(code, reading(code, "no runtime")));
        assertThrows(GeneratedClassDefect.class,
                () -> values.buildAlone(code, reading(code, "an initializer")));
        assertThrows(GeneratedClassDefect.class,
                () -> values.buildAlone(code, reading(code, "anything else")));
    }

    /** The codecs the JSON boundary asks a class for, where the asking is what ends. */
    @Test
    void aCodecOfTheJsonBoundaryEndingIsReadAsAnyGeneratedCodeEndingIs() {
        Consumer<CodeBuilder> noRuntime = in -> in
                .invokestatic(Failing.class.describeConstable().orElseThrow(), "noRuntime",
                        ConstantDescs.MTD_void)
                .aconst_null().areturn();
        for (Function<Consumer<CodeBuilder>, InvocationFailure.Call> crossing
                : List.<Function<Consumer<CodeBuilder>, InvocationFailure.Call>>of(
                        instead -> () -> JsonBoundary.read(loaderWhere("jsonDecoder", instead),
                                sig("keep").ins().getFirst(), StringNode.valueOf("a")),
                        instead -> () -> JsonBoundary.write(loaderWhere("encoder", instead),
                                "g", "keep", sig("keep").out(), "a"))) {
            assertEquals(Shortage.STACK, assertThrows(RanShort.class,
                    () -> InvocationFailure.calling("keep", crossing.apply(runningOut()))).of());
            assertThrows(OutOfMemoryError.class, () -> InvocationFailure.calling("keep",
                    crossing.apply(throwing(OutOfMemoryError.class))));
            assertThrows(NoClassDefFoundError.class, () -> InvocationFailure.calling("keep",
                    crossing.apply(noRuntime)));
            assertThrows(GeneratedClassDefect.class, () -> InvocationFailure.calling("keep",
                    crossing.apply(throwing(NullPointerException.class))));
        }
    }

    private static MemoryClassLoader loaderWhere(String codec, Consumer<CodeBuilder> instead) {
        return new MemoryClassLoader(with(codecOfCode(), codec, instead),
                Failing.class.getClassLoader());
    }

    private static GeneratedClass codecOfCode() {
        return new GeneratedClass.Codec(new GeneratedClass.Value(
                assertInstanceOf(Type.Ref.class, sig("load").outputType()).name()));
    }

    /** A row whose building ran out is not a row nothing applies the behavior to. */
    @Test
    void aRowWhoseBuildingRanOutIsToldFromOneNothingApplies() {
        Type.Ref code = assertInstanceOf(Type.Ref.class, sig("load").outputType());
        EvaluationArtifact artifact = COMPILED.db()
                .ask(new Output.EvaluationLinked("g", ArmObservation.OMIT)).value();
        RowTrials trials = RowTrial.over(ASKED.forExamples(), ASKED.symbols(), ASKED.sums(),
                ASKED.kinds(), ASKED.fieldTypes(),
                loaderWhere("decoder", in -> in.invokestatic(
                        Failing.class.describeConstable().orElseThrow(), "decoder",
                        MethodTypeDesc.of(Decoder.class.describeConstable().orElseThrow()))
                        .areturn()),
                ASKED.definitions(), artifact.implementations(),
                ASKED.signatures(), ASKED.ensured(), artifact.probes(), ASKED.policy());

        assertEquals(new RowTrials.Preparing.RanOut(Optional.empty()),
                trials.forBehavior("keep", sig("keep"))
                        .prepare(List.of(reading(code, "the stack")), List.of()));
        assertEquals(new RowTrials.Preparing.NothingApplies(),
                trials.forBehavior("load", sig("load")).prepare(List.of(), List.of()));
    }

    /** A stand-in's answer is converted inside a call the evaluated code made, as deep as that is. */
    @Test
    void aBridgeCaseTheStackRanOutInIsNotThisCompilersOutputBeingWrong() {
        ValueName.Behavior count = new ValueName.Behavior("g", "count");
        Type out = sig("count").outputType();
        GeneratedClass.BridgeCase bridge = new GeneratedClass.BridgeCase("g",
                ((Type.Union) out).members().stream()
                        .filter(each -> !each.name().equals("Missing")).findFirst().orElseThrow());

        assertEquals(Shortage.STACK, assertThrows(RanShort.class,
                () -> members(with(bridge, ConstantDescs.INIT_NAME, runningOut()))
                        .asAMember(count, out, 1L)).of());
        UnionMembers reading = members(with(bridge, "value", runningOut()));
        Object member = reading.asAMember(count, out, 1L);
        assertEquals(Shortage.STACK, assertThrows(RanShort.class,
                () -> reading.asTheValue(count, out, member)).of());
    }

    /** What a bridge case holds fails to be read the same way in both; whose class it is says whose
     *  failure that is. */
    @Test
    void aBridgeCaseThatCannotBeReadIsTheFailureOfWhoeverBuiltItsClass() {
        ValueName.Behavior count = new ValueName.Behavior("g", "count");
        Type out = sig("count").outputType();
        Map<String, ClassFileImage> classes = with(new GeneratedClass.BridgeCase("g",
                ((Type.Union) out).members().stream()
                        .filter(each -> !each.name().equals("Missing")).findFirst().orElseThrow()),
                "value", throwing(NoSuchMethodError.class));
        UnionMembers own = members(classes);
        Object member = own.asAMember(count, out, 1L);

        assertThrows(GeneratedClassDefect.class, () -> own.asTheValue(count, out, member));
        assertInstanceOf(NoSuchMethodError.class, assertThrows(InvocationFailure.class,
                () -> members(classes).asTheValue(count, out, member)).getCause());
    }

    /** The check of the whole invariant, and the check of a clause asked where that one failed. */
    @Test
    void aCheckOfAConstantEndingIsReadAsAnyGeneratedCodeEndingIs() {
        assertEquals(new ConstantOutcome.Violates(Optional.of("positive")),
                checked(GENERATED));
        for (String check : List.of(Backend.invariantCheck(), Backend.clauseCheck(0))) {
            assertThrows(OutOfMemoryError.class,
                    () -> checked(ending(check, OutOfMemoryError.class)));
            assertThrows(GeneratedClassDefect.class,
                    () -> checked(ending(check, NullPointerException.class)));
        }
        assertEquals(new ConstantOutcome.NotEvaluatedHere(),
                checked(ending(Backend.invariantCheck(), StackOverflowError.class)));
        assertEquals(new ConstantOutcome.Violates(Optional.empty()),
                checked(ending(Backend.clauseCheck(0), StackOverflowError.class)));
    }

    private static final TypeSymbol.AtModule POSITIVE =
            TypeSymbols.declared(new TypeKey("g", "Positive"));

    private static Map<String, ClassFileImage> ending(String check,
                                                      Class<? extends Throwable> ended) {
        return with(new GeneratedClass.Ctfe(new GeneratedClass.Value(POSITIVE)), check,
                throwing(ended));
    }

    /** What the check of {@code Positive(0)} says, over {@code classes}. */
    private static ConstantOutcome checked(Map<String, ClassFileImage> classes) {
        JvmProgramImages images = new JvmProgramImages() {

            @Override
            public ClassLoader compileTimeLoader(String module) {
                return new MemoryClassLoader(classes, Failing.class.getClassLoader());
            }

            @Override
            public JvmProgramImage evaluating(String module) {
                throw new IllegalStateException("the check of a constant evaluates no module");
            }

            @Override
            public RowsBeside besideTheRowsOf(String module, Set<String> declaring) {
                throw new IllegalStateException("the check of a constant reads no rows");
            }
        };
        return new JvmProgramExecution(images, JvmDeadlines.onWorkers())
                .check(new ConstantConstruction("g", "Positive", POSITIVE,
                        new WrittenValue.Whole(0),
                        List.of(new ConstantConstruction.Clause(Optional.of("positive"))), null));
    }

    private static UnionMembers members(Map<String, ClassFileImage> classes) {
        return new UnionMembers(new MemoryClassLoader(classes, Failing.class.getClassLoader()),
                ASKED.kinds(), ASKED.sums());
    }

    private static Consumer<CodeBuilder> runningOut() {
        return throwing(StackOverflowError.class);
    }

    private static Consumer<CodeBuilder> throwing(Class<? extends Throwable> ended) {
        ClassDesc error = ended.describeConstable().orElseThrow();
        return in -> in.new_(error).dup()
                .invokespecial(error, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void).athrow();
    }

    /** The classes of the model, with {@code method} of {@code of} doing {@code instead}. */
    private static Map<String, ClassFileImage> with(GeneratedClass of, String method,
                                                    Consumer<CodeBuilder> instead) {
        Map<String, ClassFileImage> classes = new HashMap<>(GENERATED);
        classes.computeIfPresent(SoutherJvmAbi.nameOf(of).binaryName(), (_, image) -> {
            ClassFile files = ClassFile.of();
            return ClassFileImage.of(files.transformClass(files.parse(image.bytes()),
                    ClassTransform.transformingMethods(
                            each -> each.methodName().equalsString(method),
                            (built, part) -> {
                                if (part instanceof CodeModel) {
                                    built.withCode(instead);
                                } else {
                                    built.with(part);
                                }
                            })));
        });
        return classes;
    }

    private static Sig sig(String behavior) {
        return COMPILED.signatures("g").get(behavior);
    }

    private static Hir.Expr reading(Type.Ref code, String text) {
        return FixtureTemplate.newtype(assertInstanceOf(TypeReachName.Written.class,
                        RuleReadings.of(COMPILED, "g").symbols().scope().reach(code.name())),
                FixtureTemplate.string(text)).value();
    }
}
