package souther.compiler.jvm;

import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import java.util.ArrayList;
import java.util.List;

/**
 * The classes this compiler generates for one declaration, by its naming rules: what a test that
 * asks which classes a declaration accounts for reads, rather than listing them itself.
 *
 * <p>A class generated for a module rather than a declaration — its declarations, its helpers, its
 * lambdas, the bridge cases of what it unions — is not here: which of those a module has depends on
 * the module, and the test that compiles it lists them.
 *
 * <p>What holds this to the compiler is {@code EveryMemberAHostCanNameIsOneOfFiveKindsTest}: every
 * class its modules emit is one of these for a declaration of the module, or one of the module's
 * own, and the modules emit every kind of class there is. A class left out here for a declaration
 * is a class emitted that nothing accounts for.
 */
public final class DeclarationClasses {

    private DeclarationClasses() {
    }

    /** The classes a declared data, sum or unit type is generated as. */
    public static List<GeneratedClass> ofType(TypeSymbol type) {
        GeneratedClass.Value value = new GeneratedClass.Value(type);
        List<GeneratedClass> out = new ArrayList<>(derivedFrom(value));
        out.add(new GeneratedClass.Ctfe(value));
        for (DecoderKind kind : DecoderKind.values()) {
            out.add(new GeneratedClass.Decoder(value, kind));
        }
        return out;
    }

    /** The classes a behavior is generated as, the module's class they are member types of among them. */
    public static List<GeneratedClass> ofBehavior(String module, String behavior) {
        GeneratedClass.BehaviorInterface declared =
                new GeneratedClass.BehaviorInterface(module, behavior);
        List<GeneratedClass> out = new ArrayList<>(List.of(new GeneratedClass.Behaviors(module),
                declared, new GeneratedClass.BehaviorImpl(module, behavior),
                new GeneratedClass.Ensures(declared)));
        out.addAll(derivedFrom(new GeneratedClass.BehaviorResult(module, behavior)));
        return out;
    }

    /** The class a published value of {@code module} is read through. */
    public static List<GeneratedClass> ofValue(String module) {
        return List.of(new GeneratedClass.Values(module));
    }

    /** The classes the declaration {@code target} links to is generated as. */
    public static List<GeneratedClass> of(LinkageTarget target) {
        return switch (target) {
            case LinkageTarget.Data data -> ofType(TypeSymbols.declared(data.key()));
            case LinkageTarget.Behavior behavior -> ofBehavior(behavior.module(), behavior.name());
            case LinkageTarget.Value value -> ofValue(value.module());
        };
    }

    /** {@code encodable} and what is derived from anything encodable: its encoder and its codecs. */
    private static List<GeneratedClass> derivedFrom(GeneratedClass.Encodable encodable) {
        return List.of(encodable, new GeneratedClass.Encoder(encodable),
                new GeneratedClass.Codec(encodable));
    }
}
