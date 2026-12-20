package souther.compiler.jvm;

import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The classes this compiler generates for one declaration, by its naming rules: what a test that
 * asks which classes a declaration accounts for reads, rather than listing them itself.
 *
 * <p>Every kind of {@link GeneratedClass} is either among what one of these answers or in
 * {@link #OF_NO_DECLARATION} with the reason, and
 * {@link EveryKindOfGeneratedClassIsOfADeclarationOrSaysWhyNotTest} holds that, so a kind added to
 * the compiler is placed here before any test reads the list.
 */
public final class DeclarationClasses {

    private DeclarationClasses() {
    }

    /** The kinds of class no declaration is generated as, and why each is not. */
    public static final Map<Class<? extends GeneratedClass>, String> OF_NO_DECLARATION = Map.of(
            GeneratedClass.BridgeCase.class,
            "emitted by the module that unions a member, for whatever member it unions",
            GeneratedClass.ModuleDeclarations.class, "a module's, carrying what it declares",
            GeneratedClass.Helpers.class, "a module's, carrying its recursive helpers",
            GeneratedClass.Lambda.class, "a module's, numbered within it",
            GeneratedClass.BehaviorStandIn.class,
            "defined into a run that answers for an injected behavior, not emitted with a module");

    /** The classes a declared data, sum or unit type is generated as. */
    public static List<GeneratedClass> ofType(TypeSymbol type) {
        GeneratedClass.Value value = new GeneratedClass.Value(type);
        List<GeneratedClass> out = new ArrayList<>(List.of(value, new GeneratedClass.Encoder(value),
                new GeneratedClass.Codec(value), new GeneratedClass.Ctfe(value)));
        for (DecoderKind kind : DecoderKind.values()) {
            out.add(new GeneratedClass.Decoder(value, kind));
        }
        return out;
    }

    /** The classes a behavior is generated as, the module's class they are member types of among them. */
    public static List<GeneratedClass> ofBehavior(String module, String behavior) {
        GeneratedClass.BehaviorInterface declared =
                new GeneratedClass.BehaviorInterface(module, behavior);
        GeneratedClass.BehaviorResult result = new GeneratedClass.BehaviorResult(module, behavior);
        return List.of(new GeneratedClass.Behaviors(module), declared,
                new GeneratedClass.BehaviorImpl(module, behavior), result,
                new GeneratedClass.Encoder(result), new GeneratedClass.Codec(result),
                new GeneratedClass.Ensures(declared));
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
}
