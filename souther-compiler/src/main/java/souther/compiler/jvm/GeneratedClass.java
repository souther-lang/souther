package souther.compiler.jvm;

import souther.compiler.types.TypeSymbol;

/**
 * A JVM class this compiler invents, said in Souther's terms: which declaration it stands for and
 * what it is to that declaration. Not a name — {@link SoutherJvmAbi#nameOf} is the one place that
 * turns one of these into a spelling.
 *
 * <p>Each case takes exactly what it needs to be one class and nothing else, because what identifies
 * a generated class differs by what it is. A value class is a declared type. A behavior's
 * implementation is a behavior of the module that declares it. A bridge case is a member and the
 * module that emits the case for it, which is not the member's own module and is the distinction a
 * reader assembling {@code module + "." + member.name() + "Case"} loses. One record carrying a role
 * enum beside every field any role might want would admit a lambda with a member and a module class
 * with a name, and those states mean nothing.
 *
 * <p>A codec and a compile-time evaluator are derived from another generated class rather than from a
 * name, so they hold that class: the encoder of a behavior's result union is
 * {@code Encoder(BehaviorResult(m, foo))}, and a caller never has to know what the union is
 * called in order to ask for the encoder beside it.
 */
public sealed interface GeneratedClass {

    /**
     * The classes a derived encoder is emitted beside. A declared type has one, and so does the
     * union a behavior's anonymous output is generated as; nothing else does, and a
     * {@code $Enc$Enc} or an encoder beside a lambda is not a class this compiler has any way to
     * emit. Said as a type, so it is not a class anyone has any way to name either.
     */
    sealed interface Encodable extends GeneratedClass {}

    /** The class a declared data, sum or unit type is emitted as. */
    record Value(TypeSymbol type) implements Encodable {
        public Value {
            if (type == null) {
                throw new IllegalArgumentException("a value class stands for a declared type");
            }
        }
    }

    /**
     * The class a module's behaviors are member types of. It holds nothing: it is the place in the
     * module's package a behavior's class is named from, so that the class takes no name a
     * declaration of the module could have.
     */
    record Behaviors(String module) implements GeneratedClass {
        public Behaviors {
            Require.module(module);
        }
    }

    /** The interface a behavior is declared as, in the module that declares the behavior. */
    record BehaviorInterface(String module, String behavior) implements GeneratedClass {
        public BehaviorInterface {
            Require.named(module, behavior);
        }
    }

    /** The class holding a fn/pipe behavior's fields, constructor and erased {@code apply} — what a
     *  caller entering a compiled behavior loads. An injected behavior has none. */
    record BehaviorImpl(String module, String behavior) implements GeneratedClass {
        public BehaviorImpl {
            Require.named(module, behavior);
        }
    }

    /** The sealed interface a behavior's anonymous union output is emitted as, in the module that
     *  declares the behavior. */
    record BehaviorResult(String module, String behavior) implements Encodable {
        public BehaviorResult {
            Require.named(module, behavior);
        }
    }

    /**
     * The record a union member reaches its result unions through, emitted by the module that holds
     * the union.
     *
     * <p>{@code emittingModule} is that module, and it is not the member's. A member declared
     * elsewhere, or a primitive, is bridged by whoever unions it, so the same member reached from two
     * modules is two classes. Reading the module off the reader instead is right exactly when the
     * reader happens to be the emitter.
     */
    record BridgeCase(String emittingModule, TypeSymbol member) implements GeneratedClass {
        public BridgeCase {
            if (emittingModule == null || emittingModule.isEmpty() || member == null) {
                throw new IllegalArgumentException("a bridge case is a member and the module emitting it: "
                        + emittingModule + ", " + member);
            }
        }
    }

    /** The derived encoder beside the class it encodes. */
    record Encoder(Encodable of) implements GeneratedClass {
        public Encoder {
            Require.derivedFrom(of);
        }
    }

    /** One of the derived decoders beside the value class it builds. Only a declared type is decoded
     *  into: a union a behavior answers with is written, never read. */
    record Decoder(Value of, DecoderKind kind) implements GeneratedClass {
        public Decoder {
            Require.derivedFrom(of);
            if (kind == null) {
                throw new IllegalArgumentException("which decoder is part of what it is called");
            }
        }
    }

    /**
     * The class Java code asks for the codecs of {@code of} on: a member type of the class it is
     * derived from, holding one static method for each codec there is. It holds no codec itself;
     * each method answers the shared instance of the class that is one.
     *
     * <p>A member type and not methods of the class itself, because that class's own members are
     * the model's: a field is read by a method of the field's name, and a field may be called
     * {@code encoder}.
     */
    record Codec(Encodable of) implements GeneratedClass {
        public Codec {
            Require.derivedFrom(of);
        }
    }

    /** The class carrying a declared type's compile-time evaluation entry point. */
    record Ctfe(Value of) implements GeneratedClass {
        public Ctfe {
            Require.derivedFrom(of);
        }
    }

    /** The class a module's own declarations are published on. It carries nothing but them. */
    record ModuleDeclarations(String module) implements GeneratedClass {
        public ModuleDeclarations {
            Require.module(module);
        }
    }

    /** The class a module's recursive helpers are lowered onto as static methods. */
    record Helpers(String module) implements GeneratedClass {
        public Helpers {
            Require.module(module);
        }
    }

    /**
     * The class holding what a module's rows are run by and its model has no use for: the values
     * the rows write, what an attached file declares, and what only those reach.
     *
     * <p>A module is the same module with its rows and without (spec §example-placement), so what
     * its rows add stands beside {@link Helpers} and not on it. It extends that class, since a row
     * calls what the model has as well as what is here: everything a row reaches is reached through
     * this one, and nothing of the model names it. Emitted for an evaluation and never shipped.
     */
    record RowMethods(String module) implements GeneratedClass {
        public RowMethods {
            Require.module(module);
        }
    }

    /**
     * The class a module's published values are read through: one public static method per value,
     * taking nothing and answering with it.
     *
     * <p>Public, unlike the class its bodies live on, because it is the one place another module's
     * code reaches into. What a value is built from stays where it is declared, so a type the
     * declaring module does not expose is never named from outside it.
     */
    record Values(String module) implements GeneratedClass {
        public Values {
            Require.module(module);
        }
    }

    /**
     * A class standing in for an injected behavior: a subclass of that behavior's base, answering
     * through what it is handed, defined into a run rather than emitted with the module
     * ({@link BehaviorStandIns}). An example builds one for each injected behavior it has to answer
     * for, and so does a caller outside this compiler with a host to put behind generated code.
     *
     * <p>Not part of what a module ships, and here anyway. It is a class this compiler invents and
     * then loads by name, which is the whole of what makes a name a rule two places can disagree
     * about. Only an injected behavior gets one, so it is that behavior's base it stands in for.
     *
     * <p>It is defined into the loader a run uses rather than emitted with the module, and a class
     * defined there is preferred to one of the same name among the module's own. So it is outside
     * what the emission registry holds one of each of, and a name it took from a module's class would
     * shadow that class for the length of the run rather than collide with it. That is why the base
     * it is built from is a behavior's interface: a module cannot declare anything whose name ends
     * this way.
     */
    record BehaviorStandIn(BehaviorInterface of) implements GeneratedClass {
        public BehaviorStandIn {
            Require.derivedFrom(of);
        }
    }

    /**
     * The class carrying a behavior's declared relation as the check a violation is found by.
     *
     * <p>Its own class rather than a method on the behavior's interface or its {@code $Impl},
     * because three callers reach it and one of them is in another module: the behavior's own
     * {@code apply}, the crossing where an injected answer enters generated code, and a row
     * validating a fixture through reflection. A static method on a class named from the behavior's
     * interface is one address all three name the same way, and the interface is a name a module
     * cannot declare anything else under.
     *
     * <p>Built from the interface for the reason {@link BehaviorStandIn} is: a behavior with a body and
     * an injected one are both under {@link BehaviorInterface}, so one key reaches either.
     */
    record Ensures(BehaviorInterface of) implements GeneratedClass {
        public Ensures {
            Require.derivedFrom(of);
        }
    }

    /** A synthetic class for an escaping lambda, numbered within the module that emits it. */
    record Lambda(String module, int id) implements GeneratedClass {
        public Lambda {
            Require.module(module);
            if (id < 0) {
                throw new IllegalArgumentException("a lambda is numbered from zero: " + id);
            }
        }
    }

}
