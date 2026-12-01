package souther.compiler.jvm;

import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * A class standing in for a behavior a host implements: a subclass of the base the JVM writes for
 * it, whose {@code apply} hands its arguments to a {@code Function<Object[], Object>} and answers
 * what that returns (spec §java-base-class).
 *
 * <p>What it is, said once for whoever builds one: which method a behavior's class is applied by,
 * what that method takes and answers, and what the subclass is called. An example's run and a
 * reader outside this compiler calling generated code with a host behind it both ask it, so a
 * change to how a behavior's {@code apply} is declared is followed here and nowhere else.
 *
 * <p>Nothing here decides what a stand-in answers, which loader it is defined into, or what is held
 * of its answer. A caller defines the image into the loader the base is in, where a base its module
 * does not expose can be extended, and hands each instance the function it answers through. Whatever
 * the behavior ensures of that answer is checked by the generated code that receives it, not here.
 */
public final class BehaviorStandIns {

    private static final ClassDesc CD_FUNCTION = ClassDesc.of(Function.class.getName());
    private static final MethodTypeDesc MTD_FUNCTION_APPLY =
            MethodTypeDesc.of(ConstantDescs.CD_Object, ConstantDescs.CD_Object);
    private static final String ANSWERS = "answers";

    private BehaviorStandIns() {
    }

    /** The name the stand-in for {@code behavior} is defined under. */
    public static JvmClassName nameOf(GeneratedClass.BehaviorInterface behavior) {
        return SoutherJvmAbi.nameOf(new GeneratedClass.BehaviorStandIn(behavior));
    }

    /**
     * The one abstract method {@code held} is applied by, whichever of the forms the JVM holds a
     * behavior as it is: the unary {@code Behavior}, a Java-supplied behavior's base, or a
     * Souther-implemented behavior's interface.
     *
     * @throws IllegalArgumentException where {@code held} has none or several, which is no class the
     *         JVM writes for a behavior; answering for one of several would answer for a method
     *         nothing said a stand-in is for
     */
    public static Method appliedBy(Class<?> held) {
        List<Method> abstracts = Arrays.stream(held.getMethods())
                .filter(m -> Modifier.isAbstract(m.getModifiers()))
                .toList();
        if (abstracts.size() != 1) {
            throw new IllegalArgumentException("`" + held.getName() + "` has " + abstracts.size()
                    + " abstract methods, and a behavior's class has the one it is applied by");
        }
        return abstracts.getFirst();
    }

    /**
     * The image of the stand-in for {@code behavior}, extending {@code base}, the class the JVM
     * wrote for it: public, taking the {@code Function<Object[], Object>} it answers through in its
     * one constructor, and implementing {@link #appliedBy} of {@code base} by handing that function
     * its arguments, in order, and casting what it returns to the method's return type.
     *
     * @throws IllegalArgumentException where {@code base} is not the class {@code behavior} is
     *         written as, or is not a class a stand-in can extend
     */
    public static ClassFileImage imageOf(GeneratedClass.BehaviorInterface behavior, Class<?> base) {
        if (!base.getName().equals(SoutherJvmAbi.nameOf(behavior).binaryName())) {
            throw new IllegalArgumentException("`" + base.getName() + "` is not the class `"
                    + behavior.module() + "." + behavior.behavior() + "` is written as");
        }
        if (base.isInterface() || Modifier.isFinal(base.getModifiers())) {
            throw new IllegalArgumentException("`" + base.getName() + "` is no base a stand-in"
                    + " extends: only a behavior a host implements is written as one");
        }
        Method apply = appliedBy(base);
        ClassDesc standIn = nameOf(behavior).classDesc();
        ClassDesc extended = base.describeConstable().orElseThrow();
        ClassDesc[] takes = Arrays.stream(apply.getParameterTypes())
                .map(each -> each.describeConstable().orElseThrow())
                .toArray(ClassDesc[]::new);
        ClassDesc answers = apply.getReturnType().describeConstable().orElseThrow();
        return ClassFileImage.of(ClassFile.of().build(standIn, cb -> {
            cb.withSuperclass(extended);
            cb.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER);
            cb.withField(ANSWERS, CD_FUNCTION, ClassFile.ACC_PRIVATE | ClassFile.ACC_FINAL);
            cb.withMethodBody(ConstantDescs.INIT_NAME,
                    MethodTypeDesc.of(ConstantDescs.CD_void, CD_FUNCTION), ClassFile.ACC_PUBLIC,
                    code -> {
                        code.aload(0);
                        code.invokespecial(extended, ConstantDescs.INIT_NAME,
                                MethodTypeDesc.of(ConstantDescs.CD_void));
                        code.aload(0);
                        code.aload(1);
                        code.putfield(standIn, ANSWERS, CD_FUNCTION);
                        code.return_();
                    });
            cb.withMethodBody(apply.getName(), MethodTypeDesc.of(answers, takes),
                    ClassFile.ACC_PUBLIC, code -> {
                        code.aload(0);
                        code.getfield(standIn, ANSWERS, CD_FUNCTION);
                        code.loadConstant(takes.length);
                        code.anewarray(ConstantDescs.CD_Object);
                        for (int i = 0; i < takes.length; i++) {
                            code.dup();
                            code.loadConstant(i);
                            // every parameter of a behavior's apply is a reference: Int is a Long
                            code.aload(i + 1);
                            code.aastore();
                        }
                        code.invokeinterface(CD_FUNCTION, "apply", MTD_FUNCTION_APPLY);
                        if (!answers.equals(ConstantDescs.CD_Object)) {
                            code.checkcast(answers);
                        }
                        code.areturn();
                    });
        }));
    }
}
