package souther.compiler.meta;

import souther.compiler.stdlib.Stdlib;
import souther.compiler.ast.Ast;
import souther.compiler.ast.Hir;
import souther.compiler.check.Exposing;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.check.ModuleUniverse;
import souther.compiler.check.Registry;
import souther.compiler.check.Resolve;
import souther.compiler.check.Scoping;
import souther.compiler.check.WrittenModules;
import souther.compiler.types.TypeKey;
import souther.compiler.types.ValueName;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The modules one set of published classes declares, read as the compiler reads them.
 *
 * <p>What a declaration means is the front end's answer and not something read off its text: which
 * declaration a name reaches, whether a name is a local binding or something declared elsewhere,
 * what a bare name an import brought in stands for. So a reader that has to compare two builds'
 * declarations reads both through this, and compares what comes back rather than what was written.
 *
 * <p>Everything here is the compiler's own: {@link ModuleReadback} puts the declarations back
 * together as source, {@link Exposing} reads what the import lines bring in, {@link Scoping} works
 * out what the names a module writes can mean, and {@link Resolve} answers them. What this adds is
 * only where a module of a given name is read from, which is the whole of what a universe is asked
 * ({@link ModuleUniverse}).
 *
 * <p>Not the query layer, because there are two universes and a compilation has one. The classes an
 * answer brings are not on this compile's path and never will be; they are a second set of
 * declarations to be read the same way, which is what this is for.
 */
public final class PublishedUniverse {

    private final Carried carried;
    /** Each module asked for with its names answered, kept because it is asked for again. What it
     *  is does not rest on what was asked before it. */
    private final Map<String, Readback<Read>> resolutions = new HashMap<>();

    /** The library a published module's names are resolved against. Handed over rather than
     *  reached for: reading a published module is resolving it, and what a name means there is the
     *  same question it is anywhere else. */
    private final Stdlib stdlib;

    private PublishedUniverse(PublishedClasses classes, Stdlib stdlib) {
        this.stdlib = stdlib;
        this.carried = new Carried(classes, stdlib, new HashMap<>());
    }

    /**
     * The modules these classes carry, each read when it is first asked for: as the universe a
     * module is resolved against, and as what can be asked of them before that.
     *
     * <p>What it says of a name is which of the three a reading of it came back as, and the two
     * kinds of absence are told apart the way a universe tells them apart: a name these classes
     * carry and this compiler could not read is not a name they say nothing about, and an import
     * of the second is the importer's mistake while an import of the first is not.
     */
    private record Carried(PublishedClasses classes, Stdlib stdlib, Map<String, AModule> read)
            implements ModuleUniverse, WrittenModules {

        /** One module and what is asked of it, worked out where it is read. {@code declared} is null
         *  where there is none to read. */
        private record AModule(Readback<ReadableModule> readback, InSight inSight,
                               Registry.Declared<Ast.Def> declared, Written written) {

            static AModule of(Readback<ReadableModule> readback) {
                return switch (readback) {
                    case Readback.Ready<ReadableModule>(ReadableModule readable) -> {
                        Registry.Declared<Ast.Def> declared = declaredBy(readable);
                        yield new AModule(readback, InSight.Read.of(readable.module(), declared),
                                declared, Written.of(readable.module()));
                    }
                    case Readback.NotReady.Unreadable<ReadableModule> _ ->
                            new AModule(readback, InSight.UNREADABLE, null, Written.of(null));
                    case Readback.NotReady.SaysNothing<ReadableModule> _ ->
                            new AModule(readback, InSight.UNKNOWN, null, Written.of(null));
                };
            }
        }

        private AModule read(String module) {
            return read.computeIfAbsent(module, name ->
                    AModule.of(ModuleReadback.read(name, classes, stdlib.names())));
        }

        @Override
        public InSight module(String name) {
            return read(name).inSight();
        }

        /** What resolution reads the declarations of a module by, off the same reading. */
        private Registry<Ast.Def> registry() {
            return Registry.reading(name -> read(name).declared(), Set.of());
        }

        @Override
        public boolean has(String module) {
            return module(module).isThere();
        }

        @Override
        public Set<String> types(String module) {
            return read(module).written().types();
        }

        @Override
        public Fields fieldsOf(TypeKey record) {
            return read(record.module()).written().fieldsOf(record);
        }
    }

    /** The universe those classes declare. Nothing is read until a module is asked for. */
    public static PublishedUniverse of(PublishedClasses classes, Stdlib stdlib) {
        return new PublishedUniverse(classes, stdlib);
    }

    /**
     * {@code module} as the front end reads it, in the same three states reading one off these
     * classes answers with.
     *
     * <p>A reading that got no further than the classes is answered as the reading found it, and
     * one that got as far as this stage and stopped says why here. Answered with a null instead,
     * every reason found on this side of the seam — an import line naming a module these classes do
     * not carry, one asking for a name a module does not declare, a spelling two lines both bring
     * in — had nowhere to be said, and a caller could tell the states apart only by asking the
     * classes something else and reading the answer as a reason.
     *
     * <p>Resolved once, and against what the modules it names say, each read as it is named. So
     * the answer is the same whatever else was asked of this universe first.
     */
    public Readback<Read> resolved(String module) {
        Readback<Read> already = resolutions.get(module);
        if (already == null) {
            already = switch (carried.read(module).readback()) {
                // The reason travels rather than being worked out again.
                case Readback.NotReady<ReadableModule> notRead -> notRead.asTheAnswerOf();
                case Readback.Ready<ReadableModule>(ReadableModule readable) ->
                        resolve(module, readable);
            };
            resolutions.put(module, already);
        }
        return already;
    }

    /**
     * A module as the front end reads it, with what its declarations do not say.
     *
     * <p>Where a behavior's body comes from is not written in a declaration and does not survive as
     * source, so it travels beside the module ({@link ReadableModule}). It decides whether an
     * implementation may be supplied for a behavior at all, which is as much a fact about a crossing
     * as the behavior's signature is — so it travels this far too, rather than being dropped where a
     * reading turns into declarations. What constructing a behavior requires travels for the same
     * reason: it is what an implementation of the behavior is handed, in that order.
     */
    public record Read(Hir.Module module,
                       Map<String, BehaviorImplementation> behaviorImplementations,
                       Map<String, List<ValueName.Behavior>> behaviorRequirements) {
    }

    /** What a registry has under one reading's name. What the module publishes is read here, on
     *  this side of the seam, and by nothing downstream of it. */
    private static Registry.Declared<Ast.Def> declaredBy(ReadableModule readable) {
        return new Registry.Declared<>(readable.declarations(), readable.asDeclared(),
                readable.module().published());
    }

    /**
     * {@code module} with every name it writes answered, or why none of them could be.
     *
     * <p>The scope is {@link Scoping}'s and not this class's. What an import line brought in, what a
     * bare type name denotes, what a bare name in the value namespace reaches — a reader that worked
     * any of them out for itself would be a second answer to a question a compilation already
     * answers, and the two came to differ: a model compiled in the project that wrote it and refused
     * to be imported anywhere else.
     *
     * <p>A refusal is this reader taking the module as one it cannot read, and saying why. A
     * published module was compiled before it was published, so an import line that cannot do its
     * job here is a fact about what these classes carry rather than about what an author wrote —
     * which is what makes it one of the facts a reading answers with, told to whoever asked in the
     * words the reading uses for every other one. Left as nothing at all, which reason a reader was
     * given followed from which side of this seam the refusal was found on: the lines that name the
     * standard library are read where no other module has to be in sight, so those had a name and
     * the rest did not.
     */
    private Readback<Read> resolve(String module, ReadableModule readable) {
        // The module itself comes from the reading this universe was built out of, and not from
        // what the universe answers about it: a neighbour is settled facts, and only the module
        // being scoped is read from.
        Scoping.Scoped scoped = Scoping.of(carried, new Scoping.Subject(readable.module(),
                declaredBy(readable), readable.libraryClaims(), Set.of()));
        if (!scoped.refused().isEmpty()) {
            return new Readback.NotReady.Unreadable<>(module,
                    ScopeRefusals.of(scoped.refused()));
        }
        Resolve.Resolution resolution = Resolve.resolving(readable.module(),
                scoped.meanings().writtenSymbols(carried.registry(), carried, stdlib), scoped.values());
        if (!resolution.unresolved().isEmpty()) {
            // What resolution has for each of them is a report, written for an author holding the
            // file and quoting the line — a line of the text this reading assembled. So what
            // crosses is that they did not resolve, and nothing taken out of a diagnostic.
            return new Readback.NotReady.Unreadable<>(module,
                    new Readback.Failure.UnresolvedPublishedNames());
        }
        return new Readback.Ready<>(new Read(resolution.module(),
                readable.behaviorImplementations(), readable.behaviorRequirements()));
    }
}
