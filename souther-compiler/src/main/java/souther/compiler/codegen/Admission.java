package souther.compiler.codegen;

import souther.compiler.check.TypeOps;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.lang.classfile.CodeBuilder;
import java.lang.constant.ClassDesc;
import java.util.ArrayList;
import java.util.List;

import static souther.compiler.codegen.Descriptors.*;

/**
 * Lets in a value a host hands over as a value of a declared {@code Type}: what the type guarantees
 * of every value of it is established here, once, from the type, and a crossing only asks for it.
 *
 * <p>The guarantee is the runtime's {@code Admissions}, one part per kind of type. This composes the
 * parts for a type into one {@code java.util.function.Function} by walking the type's structure —
 * a container's part is handed its members' — and applies it to the value on the stack. Every kind
 * of {@code Type} is a case of that walk, so a kind added to {@code Type} is a walk that does not
 * compile until it says what a value of it is let in as.
 *
 * <p>A host crosses with a value that has an external representation
 * ({@code [#what-crosses-the-boundary-has-an-external-representation]}): a data's field, a
 * behavior's input and its answer. So the type a crossing is asked for is one whose values have a
 * representation settled at that crossing. A tuple, a function, a {@code Rational}, a type variable
 * and a type inference has not finished with have none, and meeting one here is the compiler having
 * let a type through that the boundary refuses.
 *
 * <p>Where a value is let in, and where one the domain built is passed on as it is, is the
 * crossing's to say and not this class's: nothing about a value tells the two apart.
 */
final class Admission {

    private Admission() {}

    /**
     * Admits the value on top of the stack as a {@code type}, leaving the admitted value there held
     * as {@code held}. A value held as a primitive is an {@code Int} or a {@code Bool} already of its
     * type, and is left as it is.
     */
    static void emit(CodegenContext ctx, CodeBuilder code, Type type, ClassDesc held) {
        if (held.isPrimitive()) {
            return;
        }
        push(ctx, code, type);
        code.swap();
        code.invokeinterface(CD_Function, "apply", MTD_apply);
        if (!held.equals(CD_Object)) {
            code.checkcast(held);
        }
    }

    /** Pushes the {@code Function} that admits a value of {@code type}. */
    private static void push(CodegenContext ctx, CodeBuilder code, Type type) {
        switch (type) {
            case Type.Prim p -> primitive(ctx, code, p);
            case Type.Ref r -> ofAClass(ctx, code, "carrier", ctx.caseClass(r.name()));
            case Type.ListOf t -> {
                push(ctx, code, t.element());
                ofOne(ctx, code, "list", Work.CHECKPOINTED);
            }
            case Type.SetOf t -> {
                push(ctx, code, t.element());
                ofOne(ctx, code, "set", Work.CHECKPOINTED);
            }
            case Type.OptionOf t -> {
                push(ctx, code, t.element());
                // One value through the part it holds, which counts what it does itself.
                ofOne(ctx, code, "option", Work.FIXED);
            }
            case Type.MapOf t -> {
                push(ctx, code, t.key());
                push(ctx, code, t.value());
                code.invokedynamic(Lambdas.callSite(Lambdas.Sam.FUNCTION,
                        ctx.boundRuntime(CD_Admissions, "map", MTD_Admissions_map, Work.CHECKPOINTED),
                        MTD_apply, CD_Function, CD_Function));
            }
            case Type.Union u -> union(ctx, code, new ArrayList<>(u.members()), 0);
            case Type.TupleOf _, Type.FnOf _, Type.Open _, Type.Nothing _, Type.Never _,
                 Type.Erroneous _ -> throw noRepresentation(type);
        }
    }

    private static void primitive(CodegenContext ctx, CodeBuilder code, Type.Prim p) {
        switch (p) {
            case STRING -> code.invokedynamic(Lambdas.callSite(Lambdas.Sam.FUNCTION,
                    ctx.boundRuntime(CD_Admissions, "text", MTD_Admissions_text, Work.CHECKPOINTED),
                    MTD_apply));
            case TIME, DATETIME -> ofAClass(ctx, code, "toTheSecond", JvmTypes.boxedPrim(p));
            case INT, BOOL, DECIMAL, DATE, INSTANT -> ofAClass(ctx, code, "carrier", JvmTypes.boxedPrim(p));
            case RATIONAL -> throw noRepresentation(p);
        }
    }

    /** A part that asks the value's class: {@code Admissions.<part>(Class, Object)} with the class
     *  bound. */
    private static void ofAClass(CodegenContext ctx, CodeBuilder code, String part, ClassDesc carrier) {
        code.loadConstant(carrier);
        code.invokedynamic(Lambdas.callSite(Lambdas.Sam.FUNCTION,
                ctx.boundRuntime(CD_Admissions, part, MTD_Admissions_ofAClass, Work.FIXED),
                MTD_apply, CD_Class));
    }

    /** A container's part, {@code Admissions.<part>(Function, Object)}, bound to the part of what it
     *  holds, which is on the stack. */
    private static void ofOne(CodegenContext ctx, CodeBuilder code, String part, Work work) {
        code.invokedynamic(Lambdas.callSite(Lambdas.Sam.FUNCTION,
                ctx.boundRuntime(CD_Admissions, part, MTD_Admissions_ofOne, work),
                MTD_apply, CD_Function));
    }

    /**
     * The members of a union from {@code from} on, each tried by its carrier class in the order the
     * union lists them. The last is admitted by its own part, which refuses a value that is none of
     * them, since every part asks for its carrier first.
     */
    private static void union(CodegenContext ctx, CodeBuilder code, List<TypeSymbol> members, int from) {
        TypeSymbol member = members.get(from);
        if (from == members.size() - 1) {
            push(ctx, code, TypeOps.caseBindType(member));
            return;
        }
        code.loadConstant(ctx.caseCarrierClass(member));
        push(ctx, code, TypeOps.caseBindType(member));
        union(ctx, code, members, from + 1);
        code.invokedynamic(Lambdas.callSite(Lambdas.Sam.FUNCTION,
                ctx.boundRuntime(CD_Admissions, "either", MTD_Admissions_either, Work.FIXED),
                MTD_apply, CD_Class, CD_Function, CD_Function));
    }

    /** A type the checker lets no host crossing hold, reaching one: a fault of the compiler, not of
     *  the model. */
    private static IllegalStateException noRepresentation(Type type) {
        return new IllegalStateException("a host crossing holds a " + type + ", whose value has no"
                + " settled representation there; a type that appears at a host boundary must be one"
                + " whose concrete representation of a value at that boundary is settled"
                + " ([#what-crosses-the-boundary-has-an-external-representation])");
    }
}
