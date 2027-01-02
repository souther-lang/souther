package souther.compiler.types;

import souther.compiler.Reserved;
import souther.compiler.SettledAnswer;
import souther.compiler.crossing.ObjectEqualityIsRepresentedByWhatItStandsFor;
import souther.compiler.hash.KeepsTheNumberItIsAskedFor;
import souther.compiler.hash.ValueHash;

/**
 * What a name written in the value namespace denotes — the answer {@link TypeSymbol} gives for the
 * type namespace.
 *
 * <p>A behavior is named from a {@code >->} stage and from a {@code depends on} clause; a body names a
 * local, a helper, a library function, an injected behavior, a type used as a value. Whether two
 * spellings mean one thing was a question each consumer used to answer for itself, in the order that
 * consumer happened to try. Resolution answers it once — a behavior name where the module's names are
 * bound, a name in a body where its bindings are known — and every name-bearing position carries the
 * answer from there on.
 *
 * <p>The interface is sealed and the switches over it carry no {@code default}, so a case added here
 * is a compile error at every place that reads one rather than something silently taken for another.
 */
public sealed interface ValueName extends SettledAnswer {

    /** The bare name, which is what a definition is reached by wherever it was declared. */
    String name();

    /**
     * This name as a reader of {@code module} is told it: the bare name where that module declares
     * it, and the declaring module's name before it where another does. A helper of another module
     * spliced into this one is that module's code, and the bare name would read as one of this
     * module's own.
     */
    default String saidIn(String module) {
        return this instanceof OfAModule declared && !declared.module().equals(module)
                ? declared.module() + "." + name() : name();
    }

    /**
     * Whether a call to this answers one value wherever it is written with the same arguments.
     *
     * <p>Asked of what the name was resolved to and of nothing else. A module's own helper is pure
     * and total, a value definition's body obeys a helper's rules, and the language's own
     * operations are what the language says they are. Whether a reading expanded that helper into
     * the body is a fact about the reading and not about the value: a helper that recurses is left
     * standing and a helper that does not is expanded, and the two answer the same question about
     * the same call.
     *
     * <p>A behavior does not (spec §invariant-discharge-terms). An injected one could not: its
     * implementation is outside the language and may read the outside world, so two asks are two
     * answers. What is applied through a binding is the same — the binding may hold an injected
     * behavior, and what it holds is not a question about the name.
     */
    default boolean answersAlikeWhereverAsked() {
        return switch (this) {
            case Behavior _, Local _ -> false;
            case Helper _, Stdlib _, Builtin _, OfType _ -> true;
        };
    }

    /**
     * A name a module of some compilation declares.
     *
     * <p>The two of them, said as a type. What is reached under a module's own name is exactly what
     * a module declares, so whoever writes that reference takes one of these and has nothing to
     * refuse — where this was a check, a name the language declares and a binding could be handed
     * over and turned away at run time, and every reader after it had to be told they could not be
     * here.
     *
     * <p>Which module, and under what name. A library operation is not one: {@code souther.list}
     * declares {@code foldFrom} and a reader reaches it under an alias the library publishes, which
     * is a different relation and has {@link ReachName.OfLibrary} for it.
     */
    sealed interface OfAModule extends ValueName permits Helper, Behavior {

        /** The module that declares it. */
        String module();
    }

    /**
     * A name that is not a declaration of anything: a binding in force, a type written where a
     * value goes, a name the language itself gives a meaning.
     *
     * <p>The third of the three worlds a name comes from, said as a type beside the other two. A
     * module declares one ({@link OfAModule}), the library declares one ({@link Stdlib}), or it
     * means what it means where it stands — and only the first two are things a call can be emitted
     * for, which is the division {@link ReachName.Declaration} is over.
     */
    sealed interface InScope extends ValueName permits Local, OfType, Builtin { }

    /**
     * A name bound inside a body: a parameter, a {@code let}, a {@code match} arm's binding, or a
     * block's parameter. {@code id} is the binding it was answered with, which is what tells two
     * bindings of one spelling apart; {@code name} is only how it was written.
     */
    record Local(String name, BindingId id) implements InScope {

        @Override
        public String toString() {
            return name;
        }
    }

    /** A module's own {@code let} — a helper, which is expanded into the body that called it. */
    record Helper(String module, String name) implements OfAModule {

        /** Whether the language declares it rather than a module of some compilation.
         *  @see TypeSymbol#isDeclaredByLanguage() */
        public boolean isDeclaredByLanguage() {
            return Reserved.isNamespace(module);
        }

        @Override
        public String toString() {
            return module + "." + name;
        }
    }

    /**
     * A standard-library function: the alias the library publishes it under ({@code List}) and the
     * operation that alias reaches ({@code map}). A prelude helper, a prelude intrinsic and a checker
     * built-in are one thing to a name: what is on the other side of the name is the library's own
     * business.
     *
     * <p>The alias is not the module that declares the operation and cannot be made into one:
     * {@code souther.list} declares {@code foldFrom}, and a reader reaches it as
     * {@code List.foldFrom}. Both parts are held here so that a reader wanting one of them takes it
     * rather than splitting {@link #qualified()} back apart — a name written by joining two values is
     * a name somebody downstream will try to read them back out of.
     */
    sealed interface Stdlib extends ValueName permits Stdlib.Operation, Stdlib.Namespace {

        /** The alias the library publishes it under. */
        String alias();

        /**
         * The namespace itself, applied: {@code Date("2026-09-30")} constructs from the module the
         * alias names, and there is no operation for it to name.
         *
         * <p>The second shape a library name has, and the reason it is two types rather than one
         * with an absence in it. Which of the two a name is, the type says — not the spelling: an
         * operation a library gave its own module's name would render the same either way, and
         * telling them apart by comparing renderings is the reading-a-name-back-out this type
         * exists to stop.
         */
        static Namespace namespace(String alias) {
            return new Namespace(alias);
        }

        /** An operation of the library module published as {@code alias}. */
        static Operation operation(String alias, String name) {
            return new Operation(alias, name);
        }

        /** Whether this is the namespace applied rather than an operation of it. A caller that goes
         *  on to use the answer matches on the two instead, which carries it into the type. */
        default boolean isNamespace() {
            return this instanceof Namespace;
        }

        /** An operation the library publishes: the alias it is under, and the operation that alias
         *  reaches. Both parts are held so that a reader wanting one of them takes it rather than
         *  splitting {@link #qualified()} back apart — a name written by joining two values is a
         *  name somebody downstream will try to read them back out of. */
        final class Operation
                implements Stdlib, KeepsTheNumberItIsAskedFor, ObjectEqualityIsRepresentedByWhatItStandsFor {

            /** The whole of what an operation is, in one value: the equality and the number are
             *  both over this, so neither can hold a part the other does not. */
            public record Parts(String alias, String name) implements SettledAnswer {
            }

            private final Parts parts;

            private final int hash;

            public Operation(String alias, String name) {
                if (alias == null || name == null) {
                    throw new IllegalArgumentException(
                            "an operation is a name under an alias: " + alias + "." + name);
                }
                this.parts = new Parts(alias, name);
                this.hash = ValueHash.ofOnePart(Operation.class, parts.hashCode());
            }

            /** What an operation is, handed over so that two builds are compared part by part. */
            public Parts parts() {
                return parts;
            }

            /** The number kept, handed over for the same reason. */
            public int hash() {
                return hash;
            }

            @Override
            public String alias() {
                return parts.alias();
            }

            @Override
            public String name() {
                return parts.name();
            }

            @Override
            public Parts standsFor() {
                return parts;
            }

            @Override
            public boolean equals(Object other) {
                return this == other
                        || (other instanceof Operation that && hash == that.hash
                        && parts.alias().equals(that.parts.alias())
                        && parts.name().equals(that.parts.name()));
            }

            @Override
            public int hashCode() {
                return hash;
            }

            @Override
            public Type.Prim constructs() {
                return null;   // applying an operation computes; only the namespace builds
            }

            @Override
            public String qualified() {
                return parts.alias() + "." + parts.name();
            }

            @Override
            public String toString() {
                return qualified();
            }
        }

        /** The namespace itself, which is a name and reaches no operation of its own. */
        record Namespace(String alias) implements Stdlib {

            public Namespace {
                if (alias == null) {
                    throw new IllegalArgumentException("a library name is reached under an alias");
                }
            }

            /** What is reached is the alias, there being no operation under it here. */
            @Override
            public String name() {
                return alias;
            }

            @Override
            public String qualified() {
                return alias;
            }

            @Override
            public String toString() {
                return alias;
            }
        }

        /**
         * The primitive this builds when it is applied, or null where applying it builds nothing.
         *
         * <p>The one place that says what a library name applied to an argument <em>constructs</em>,
         * as against computing something. Only the namespace itself builds a value —
         * {@code Date("2026-09-30")} — and only where the namespace is one of the temporals;
         * {@code Date.fromParts} is an operation and answers a case, and {@code List} builds nothing
         * by being applied.
         *
         * <p>Asked here rather than at each reader, because a reader that had to answer it took the
         * only thing in reach, which was the spelling in front of the argument. Three of them did,
         * each with a different reading of it, and a model declaring a behavior of its own called
         * {@code Date} was compiled as this construction.
         *
         * <p>What is read is the alias, through {@link Type.Prim#named} — the backwards reading of
         * the one table that writes a primitive out, not a second list of the four spellings. That
         * a namespace constructs the primitive its alias is written as holds because the library
         * publishes it under that alias; a library that published a temporal under some other name
         * would be deciding this here, and this is where it would be decided.
         */
        default Type.Prim constructs() {
            Type.Prim prim = Type.Prim.named(alias());
            return prim != null && prim.temporal() ? prim : null;
        }

        /** The name the library is keyed by, and the one a reader reaches it under. */
        String qualified();
    }

    /**
     * A type written where a value goes: a unit data as a value, or a newtype applied to the value
     * it wraps. Which of the two is decided by what the type is, not by how the name was written.
     *
     * <p>Where the construction came from is not said here. A unit data is constructed by being
     * named, and the permission check does not collect one (spec §constructs-excludes-unit-data): a
     * unit has no fields, can carry no invariant, and has one value, so minting another is not
     * tellable from passing the existing one through. Nothing asks this name what it was handed, and
     * a mark it carried would be one no reader reads.
     */
    record OfType(String name, TypeSymbol type) implements InScope {

        @Override
        public String toString() {
            return type.toString();
        }
    }

    /** A name the language itself gives a meaning, which is one of the two an optional is written
     * with. Declared by no module and bound by no body. */
    record Builtin(String name) implements InScope {

        /** {@code Some}, applied to the value the optional holds. */
        public static final Builtin SOME = new Builtin("Some");

        /** {@code None}, the empty optional. */
        public static final Builtin NONE = new Builtin("None");

        /** The one {@code written} spells, or null where it spells neither. */
        public static Builtin named(String written) {
            return written.equals(SOME.name) ? SOME : written.equals(NONE.name) ? NONE : null;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** A behavior, and the module that declares it. */
    record Behavior(String module, String name) implements OfAModule {

        public Behavior {
            if (module == null || name == null) {
                throw new IllegalArgumentException("module and name are required: " + module + "."
                        + name);
            }
        }

        /** Whether the language declares it rather than a module of some compilation.
         *  @see TypeSymbol#isDeclaredByLanguage() */
        public boolean isDeclaredByLanguage() {
            return Reserved.isNamespace(module);
        }

        @Override
        public String toString() {
            return module + "." + name;
        }
    }
}
