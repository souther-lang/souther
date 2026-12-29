package souther.compiler.ast;

import souther.compiler.RecordOfTheBuilding;

/**
 * What a definition of a module was made as, which is what decides the rules it is held to.
 *
 * <p>A module's fns do not all come from a {@code let}. A pass mints one to carry the value a row
 * writes at a position, so that the row runs its own operand the way the module runs its own body;
 * and a module emits a definition another module wrote, under the reference it reaches it by,
 * because the artifact has to carry a method for it. Those two are unlike in every way a rule cares
 * about, and both arrive without a spelling — {@link Hir.FnDef#reachedAs} mints a name for the
 * second precisely because a reach name is not the declaration's name, and keeps the reference so
 * that the declaration is not left to be read back out of that name.
 *
 * <p>So {@link WrittenName#authored} cannot tell them apart, and a rule that asked it was asking
 * about the name when what it meant was the definition. What is asked here instead is what the
 * definition is. A definition that stands at a row's position carries the position, so a rule with
 * a question about that position — what it contributes to reading the value, whether it requires
 * the value to be of its type — asks the position rather than a set of names kept beside the tree.
 *
 * <p>A role answers which rules apply to a definition. Some definitions are the model's — one the
 * module wrote, and one another module declared and this one emits — and others are made by this
 * compilation for its own purposes: a value a row writes at a position, a definition an attached
 * file declares for its rows, and the entry a module publishes for a value another module calls.
 * {@link #isTheModels} is what a rule about declarations asks, and a rule that differs between
 * the compilation's own definitions asks which of them it is. A definition another module declared
 * says which module wrote it in the one place that answers that ({@link Hir.FnDef#declaredIn}).
 */
public sealed interface DefinitionRole extends RecordOfTheBuilding {

    /**
     * Whether the definition is the model's: what the module's own source declares, what a jar of
     * the module carries, and what another declaration of the model may name.
     *
     * <p>Answered by each case rather than by a test against one of them, so a case added later is
     * one somebody had to answer for. Read as "not a row's value" it would put every new case on
     * the model's side by default, which is the side that publishes and the side the model may
     * reach.
     */
    boolean isTheModels();

    /**
     * Whether the module's classes carry a method for the definition where it needs one.
     *
     * <p>What the model is, and the entry another module reads one of its values through. What the
     * rows and the fakes are run by is emitted for running them and stays out of what ships.
     */
    default boolean isShipped() {
        return switch (this) {
            case Ordinary _, TakenOn _, PublishedValueEntry _ -> true;
            case AttachedDefinition _, RowValue _, FixtureValueEntry _ -> false;
        };
    }

    /** A definition read as a definition: a {@code let} its module wrote in its own source. */
    record Ordinary() implements DefinitionRole {

        /** The one of these there is. A role holds nothing here, so a second instance would be a
         *  second name for one answer. */
        public static final Ordinary INSTANCE = new Ordinary();

        @Override
        public boolean isTheModels() {
            return true;
        }
    }

    /**
     * A value or a helper an attached file declares, for the rows written beside it to use.
     *
     * <p>An {@code examples for} file's definitions join the module its rows join, so from
     * resolution onwards they sit among the module's own under one set of names. What tells them
     * apart is this, and not where their text is: whether a jar of the module happens to carry a
     * slice for one is how the artifact is written, and the question every rule here asks is whose
     * the declaration is. Nor is it whether one takes parameters, which is the shape of a definition
     * and says nothing about whose it is.
     *
     * <p>What follows from it is that the model is the same with the attached file and without. Such
     * a definition is not published, so there is no source of it in a jar to carry. The model may not
     * name one (spec §an-attached-files-values-are-for-its-rows): a model that reached into the
     * file would be a model its fixtures hold up. And it implements no behavior, so a behavior the
     * model leaves unimplemented is one whatever its rows are written with.
     */
    record AttachedDefinition() implements DefinitionRole {

        /** The one of these there is, for the same reason {@link Ordinary#INSTANCE} is. */
        public static final AttachedDefinition INSTANCE = new AttachedDefinition();

        @Override
        public boolean isTheModels() {
            return false;
        }
    }

    /**
     * The value a row writes at {@code position}, compiled as a definition so that it runs in the
     * program the behavior it is about is applied in.
     *
     * <p>{@code position} is what the row's notation is read against and what the value may be
     * required to be. Carried rather than looked up: it is settled where this definition is made,
     * and a reader that had to find it again would be finding it by the definition's name.
     */
    record RowValue(RowPosition position) implements DefinitionRole {

        public RowValue {
            if (position == null) {
                throw new IllegalArgumentException("a row's value stands at a position");
            }
        }

        @Override
        public boolean isTheModels() {
            return false;
        }
    }

    /**
     * The entry a module publishes for one of its values, which another module calls in place of
     * holding a copy of the value.
     *
     * <p>Not a row's value and not the module's own {@code let}: nothing wrote it, no row stands
     * behind it and no position is read from it. It is the module's, since another module reaches
     * the value through it, but it declares nothing a rule about declarations applies to — the
     * value it enters is what is declared.
     *
     * <p>{@code of} is the value it enters. Carried here rather than read back out of the name the
     * entry is emitted under, which says nothing a reader may rely on.
     */
    record PublishedValueEntry(souther.compiler.types.ValueName.Helper of) implements DefinitionRole {

        public PublishedValueEntry {
            if (of == null) {
                throw new IllegalArgumentException("an entry is for a value");
            }
        }

        @Override
        public boolean isTheModels() {
            return false;
        }
    }

    /**
     * The entry a fixture reads one of this module's values through, in place of interpreting the
     * value's own body a second time.
     *
     * <p>Not {@link PublishedValueEntry}: publication answers what another module may call, and this
     * answers what a fixture may call, and the two sets are not one — a value kept private to its
     * module, or declared by an attached file, has no published entry and still needs this one. Not a
     * row's value and not the module's own {@code let} either, for the same reasons
     * {@code PublishedValueEntry} is neither.
     *
     * <p>{@code of} is the value it enters, carried here for the reason {@code PublishedValueEntry#of}
     * is: the name an entry is emitted under says nothing a reader may rely on.
     */
    record FixtureValueEntry(souther.compiler.types.ValueName.Helper of) implements DefinitionRole {

        public FixtureValueEntry {
            if (of == null) {
                throw new IllegalArgumentException("an entry is for a value");
            }
        }

        @Override
        public boolean isTheModels() {
            return false;
        }
    }

    /**
     * A definition another module declares, which this module emits as a method of its own because
     * a call to it was left standing.
     *
     * <p>{@code reachedAs} is the reference that call reaches it by, carried here rather than left
     * as the name the definition was renamed to. Which declaration this is a copy of is that
     * reference's to say and cannot be read back out of the renaming: {@code souther.list} declares
     * {@code foldFrom} and a module emits it under {@code List.foldFrom}, so a reader holding the
     * spelling has an alias and a name joined by a dot and no way to tell which part is which.
     *
     * <p>The model's, and declared elsewhere. Which module wrote it is {@link Hir.FnDef#declaredIn},
     * as it is for any definition; what is here is how this module got to it.
     */
    record TakenOn(souther.compiler.types.ReachName.Declaration reachedAs)
            implements DefinitionRole {

        public TakenOn {
            if (reachedAs == null) {
                throw new IllegalArgumentException(
                        "a definition emitted for a call is emitted for the reference that reached it");
            }
        }

        @Override
        public boolean isTheModels() {
            return true;
        }
    }
}
