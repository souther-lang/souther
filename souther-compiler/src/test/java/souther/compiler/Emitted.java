package souther.compiler;

import souther.compiler.jvm.DecoderKind;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.GeneratedClasses;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.TypeSymbol;

/**
 * What a test reaches for when it wants a class this compiler emitted.
 *
 * <p>A test that loads {@code demo.Run$Impl} to check what a behavior computes is asserting two
 * things at once: that the behavior computes it, and that a behavior called {@code run} is emitted
 * under that name. Only the first is what such a test is for. Spelled out at every one of them, the
 * second turns a deliberate change to the ABI into a few hundred failures that all say the same
 * thing, and none of them says what changed.
 *
 * <p>So the spelling is asked for here, from the one place that decides it, and the ABI is held to
 * its spellings in exactly one test — {@code souther.compiler.jvm.SoutherJvmAbiTest} — which is
 * written against the specification rather than against this. That test and the production mapping
 * are independent, which is what makes it a check rather than a mirror.
 */
public final class Emitted {

    private Emitted() {}

    /** The class carrying a behavior's constructor and erased {@code apply}, loaded. */
    public static Class<?> behavior(ClassLoader loader, String module, String name)
            throws ClassNotFoundException {
        return GeneratedClasses.load(loader, new GeneratedClass.BehaviorImpl(module, name));
    }

    /** The interface a behavior is declared as, loaded. */
    public static Class<?> behaviorInterface(ClassLoader loader, String module, String name)
            throws ClassNotFoundException {
        return GeneratedClasses.load(loader, new GeneratedClass.BehaviorInterface(module, name));
    }

    /** The class a declared type is emitted as, loaded. */
    public static Class<?> value(ClassLoader loader, TypeSymbol type) throws ClassNotFoundException {
        return GeneratedClasses.load(loader, new GeneratedClass.Value(type));
    }

    public static String impl(String module, String name) {
        return name(new GeneratedClass.BehaviorImpl(module, name));
    }

    public static String behaviorInterface(String module, String name) {
        return name(new GeneratedClass.BehaviorInterface(module, name));
    }

    public static String result(String module, String name) {
        return name(new GeneratedClass.BehaviorResult(module, name));
    }

    /**
     * The interface a behavior is declared as, as Java source names it. It is a member type, so
     * what a Java implementation extends is written through the class it is a member of, which is
     * not how the class file is named.
     */
    public static String behaviorInJava(String module, String name) {
        return inJava(new GeneratedClass.BehaviorInterface(module, name));
    }

    /** The class holding what a behavior declares it {@code ensures}. */
    public static String ensures(String module, String name) {
        return name(new GeneratedClass.Ensures(new GeneratedClass.BehaviorInterface(module, name)));
    }

    /** {@code generated} as Java source names it: through the class it is a member of, where it is
     *  one. */
    public static String inJava(GeneratedClass generated) {
        SoutherJvmAbi.Member member = SoutherJvmAbi.memberOf(generated);
        if (member == null) {
            return name(generated);
        }
        // The class a behavior's union is a member of is a member itself, and is written as one.
        String of = generated instanceof GeneratedClass.BehaviorResult r
                ? inJava(new GeneratedClass.BehaviorInterface(r.module(), r.behavior()))
                : member.of().binaryName();
        return of + "." + member.name();
    }

    public static String bridgeCase(String emittingModule, TypeSymbol member) {
        return name(new GeneratedClass.BridgeCase(emittingModule, member));
    }

    /** The bridge case a type {@code declaringModule} declares reaches a union of
     *  {@code emittingModule} through. */
    public static String bridgeCase(String emittingModule, String declaringModule, String type) {
        return bridgeCase(emittingModule, TypeSymbols.declared(new TypeKey(declaringModule, type)));
    }

    /** The bridge case a primitive reaches a union of {@code emittingModule} through. */
    public static String bridgeCase(String emittingModule, Type.Prim primitive) {
        return bridgeCase(emittingModule, new TypeSymbol.Primitive(primitive));
    }

    public static String value(String module, String type) {
        return name(new GeneratedClass.Value(TypeSymbols.declared(new TypeKey(module, type))));
    }

    /** The encoder of a behavior's anonymous output union. */
    public static String resultEncoder(String module, String behavior) {
        return name(new GeneratedClass.Encoder(new GeneratedClass.BehaviorResult(module, behavior)));
    }

    public static String encoder(String module, String type) {
        return name(new GeneratedClass.Encoder(valueOf(module, type)));
    }

    public static String decoder(String module, String type, DecoderKind kind) {
        return name(new GeneratedClass.Decoder(valueOf(module, type), kind));
    }

    public static String ctfe(String module, String type) {
        return name(new GeneratedClass.Ctfe(valueOf(module, type)));
    }

    /**
     * The synthetic lambda classes {@code emitted} holds for {@code module}, in the order they were
     * numbered. Asked for by number rather than recognised by name, so a test that wants the lambdas
     * a module emitted does not need to know what one is called.
     */
    public static java.util.List<String> lambdas(java.util.Set<String> emitted, String module) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (int id = 0; ; id++) {
            String name = name(new GeneratedClass.Lambda(module, id));
            if (!emitted.contains(name)) {
                return out;
            }
            out.add(name);
        }
    }

    public static String helpers(String module) {
        return name(new GeneratedClass.Helpers(module));
    }

    public static String declarations(String module) {
        return name(new GeneratedClass.ModuleDeclarations(module));
    }

    private static GeneratedClass.Value valueOf(String module, String type) {
        return new GeneratedClass.Value(TypeSymbols.declared(new TypeKey(module, type)));
    }

    /** The binary name {@code generated} is emitted under. */
    public static String name(GeneratedClass generated) {
        return SoutherJvmAbi.nameOf(generated).binaryName();
    }
}
