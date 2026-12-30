package souther.compiler.codegen;

import static souther.compiler.codegen.Descriptors.CD_Boolean;
import static souther.compiler.codegen.Descriptors.CD_Long;
import static souther.compiler.codegen.Descriptors.CD_Object;
import static souther.compiler.codegen.Descriptors.MTD_Boolean_valueOf;
import static souther.compiler.codegen.Descriptors.MTD_Long_valueOf;

import java.lang.classfile.CodeBuilder;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What one generated method hands another that no source wrote as parameters: what a lambda's body
 * reads around it, and the values a value's method is given built.
 *
 * <p>How many there are is this compiler's own doing, so the argument slots of a JVM method are no
 * limit on them. Each is an argument of its own where a signature holds them, and where it does not
 * they are all handed over in one array. Whoever calls and whoever is called ask this, so the two
 * cannot come to different answers.
 *
 * @param held      what is handed over, each as it is held by both
 * @param startsAt  how many slots those before each take as arguments, and all of them at the end
 * @param inAnArray whether they are elements of one array and not arguments
 */
record HandedOver(List<ClassDesc> held, List<Integer> startsAt, boolean inAnArray) {

    /** {@code held}, handed to a constructor. */
    static HandedOver toAConstructor(List<ClassDesc> held) {
        return within(JvmLimits.INSTANCE_SLOTS, held);
    }

    /** So many objects, handed to a static method. */
    static HandedOver toAMethod(int objects) {
        return within(JvmLimits.SLOTS, Collections.nCopies(objects, CD_Object));
    }

    private static HandedOver within(int slots, List<ClassDesc> held) {
        List<Integer> startsAt = new ArrayList<>();
        int taken = 0;
        startsAt.add(taken);
        for (ClassDesc each : held) {
            taken += TypeKind.from(each).slotSize();
            startsAt.add(taken);
        }
        return new HandedOver(List.copyOf(held), List.copyOf(startsAt), taken > slots);
    }

    /** The method taking them, which answers {@code answers}. */
    MethodTypeDesc type(ClassDesc answers) {
        return MethodTypeDesc.of(answers,
                inAnArray ? List.of(CD_Object.arrayType()) : held);
    }

    /** Has them handed over from here, before the first is put on the stack. */
    void begin(CodeBuilder code) {
        if (inAnArray) {
            JvmTypes.pushInt(code, held.size());
            code.anewarray(CD_Object);
        }
    }

    /** Hands over the {@code i}th, which {@code put} leaves on the stack as it is held. */
    void hand(CodeBuilder code, int i, Runnable put) {
        if (!inAnArray) {
            put.run();
            return;
        }
        code.dup();
        JvmTypes.pushInt(code, i);
        put.run();
        if (held.get(i).equals(ConstantDescs.CD_long)) {
            code.invokestatic(CD_Long, "valueOf", MTD_Long_valueOf);
        } else if (held.get(i).equals(ConstantDescs.CD_boolean)) {
            code.invokestatic(CD_Boolean, "valueOf", MTD_Boolean_valueOf);
        }
        code.aastore();
    }

    /** Leaves the {@code i}th on the stack as it is held, in the method whose first argument is in
     *  {@code first}. */
    void take(CodeBuilder code, int first, int i) {
        ClassDesc each = held.get(i);
        if (!inAnArray) {
            code.loadLocal(TypeKind.from(each), first + startsAt.get(i));
            return;
        }
        code.aload(first);
        JvmTypes.pushInt(code, i);
        code.aaload();
        if (each.equals(ConstantDescs.CD_long)) {
            code.checkcast(CD_Long);
            code.invokevirtual(CD_Long, "longValue", MethodTypeDesc.of(each));
        } else if (each.equals(ConstantDescs.CD_boolean)) {
            code.checkcast(CD_Boolean);
            code.invokevirtual(CD_Boolean, "booleanValue", MethodTypeDesc.of(each));
        } else if (!each.equals(CD_Object)) {
            code.checkcast(each);
        }
    }

    /** Hands on, from the method whose first argument is in {@code first}, all that it was handed as
     *  it was handed it. */
    void handOn(CodeBuilder code, int first) {
        if (inAnArray) {
            code.aload(first);
            return;
        }
        for (int i = 0; i < held.size(); i++) {
            take(code, first, i);
        }
    }

    /** The slots the arguments take. */
    int slots() {
        return inAnArray ? 1 : startsAt.getLast();
    }
}
