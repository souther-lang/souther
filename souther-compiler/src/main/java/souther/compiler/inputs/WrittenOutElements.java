package souther.compiler.inputs;

import souther.compiler.check.AffineForms;
import souther.compiler.check.Choice;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.ElementsWrittenOut;
import souther.compiler.check.LawAtACall;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.types.BindingId;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Every element a container holds, written out ({@link ElementsWrittenOut}), each read in this
 * reading of names.
 *
 * <p>The walk is {@link ElementsWrittenOut}'s, which the discharge of a rule walks as well; this
 * hands it how names are followed here and how an application of a step hands its parameter an
 * element ({@link InputReads#handing}), and takes what it wrote out as {@link ReadMeaning}'s
 * occurrences. What a name an operation handed an element on stands for
 * ({@link InputReads#meaningOf}) and what a statement about some element of a container is read
 * element by element over are the same elements.
 *
 * <p>An occurrence a filter dropped is written out as well, kept where its truth holds. Whether it
 * holds is a question about the values, and the answer is a reader's: one that only states what
 * every value supports may take every occurrence, and one placing an application of a closure must
 * not.
 */
public final class WrittenOutElements {

    private WrittenOutElements() {
    }

    /** What a walk of a container came to. */
    public sealed interface Walked {

        /**
         * Every element, in order, each with what it was kept by — none where it holds none. A
         * reader outside this reading of names takes them as {@link ReadMeaning.OneOf} hands them
         * out: through what decides which of them are there.
         */
        final class Each implements Walked {

            private final List<ReadMeaning.Occurrence> each;

            Each(List<ReadMeaning.Occurrence> each) {
                this.each = List.copyOf(each);
            }

            /** The occurrences there on some row ({@link ReadMeaning.OneOf#occurrencesWhere}). */
            public List<ReadMeaning.Occurrence> occurrencesWhere(ReadMeaning.WhereKept kept) {
                return thereWhere(kept).stream().map(ReadMeaning.There::occurrence).toList();
            }

            /** The same, each with the runs it is there on. */
            public List<ReadMeaning.There> thereWhere(ReadMeaning.WhereKept kept) {
                return ReadMeaning.decided(each, kept);
            }

            /** Every occurrence as written, in the order a walk of the container meets them. */
            public List<ReadMeaning.Occurrence> asWritten() {
                return each;
            }
        }

        /** More than {@link ElementsWrittenOut#MOST_WALKED} on the way. */
        record PastTheFigure() implements Walked {}

        /** Not a container this walk writes out. */
        record NotWrittenOut() implements Walked {}
    }

    /**
     * The list written in the source that {@code container} stands at, with where its elements
     * are read, or empty where it stands at any other container
     * ({@link ElementsWrittenOut#listItStandsAt}).
     *
     * <p>Followed through the parameters a helper was handed its arguments by and not through a
     * name the author wrote: what is worked out where a name is given is not worked out where it
     * is read, and the list is not taken as written where it is asked.
     */
    public static Optional<AffineForms.ListWrittenOut<InputReads>> listItStandsAt(
            Denotation container, Symbols symbols, DeclarationNewtypes newtypes) {
        return ElementsWrittenOut.listItStandsAt(new ElementsWrittenOut.Stood<>(container.value(),
                container.at()), new Names(symbols, newtypes, new HashSet<>(),
                InputReads.NamesFollowed.THE_PARAMETERS_OF_AN_EXPANSION));
    }

    /** Every element {@code container}, standing where it is followed to, holds. */
    public static Walked of(Denotation container, Symbols symbols, DeclarationNewtypes newtypes) {
        return of(container, symbols, newtypes, new HashSet<>());
    }

    /** The same, inside a walk that has already met the names {@code met}. */
    static Walked of(Denotation container, Symbols symbols, DeclarationNewtypes newtypes,
                     Set<NameMet> met) {
        return from(ElementsWrittenOut.of(new ElementsWrittenOut.Stood<>(container.value(),
                container.at()), new Names(symbols, newtypes, met)));
    }

    /** What a walk in this reading of names came to, as its occurrences. */
    private static Walked from(ElementsWrittenOut.Walked<InputReads> walked) {
        return switch (walked) {
            case ElementsWrittenOut.Walked.Each<InputReads>(var each) -> {
                ReadMeaning.Occurrence[] made = new ReadMeaning.Occurrence[each.size()];
                for (int at = 0; at < made.length; at++) {
                    made[at] = occurrence(each.get(at), at);
                }
                yield new Walked.Each(List.of(made));
            }
            case ElementsWrittenOut.Walked.PastTheFigure<InputReads> _ ->
                    new Walked.PastTheFigure();
            case ElementsWrittenOut.Walked.NotWrittenOut<InputReads> _ ->
                    new Walked.NotWrittenOut();
        };
    }

    /** How many elements {@code container}, standing where it is followed to, holds where it is
     *  written out with each of them there on every run ({@link ElementsWrittenOut#sizeOf}). */
    public static OptionalLong sizeOf(Denotation container, Symbols symbols,
                                      DeclarationNewtypes newtypes) {
        return ElementsWrittenOut.sizeOf(new ElementsWrittenOut.Stood<>(container.value(),
                container.at()), new Names(symbols, newtypes, Set.of()));
    }

    /** The most elements {@code container}, standing where it is followed to, holds on any run
     *  where it is written out ({@link ElementsWrittenOut#mostOf}). */
    public static OptionalLong mostOf(Denotation container, Symbols symbols,
                                      DeclarationNewtypes newtypes) {
        return ElementsWrittenOut.mostOf(new ElementsWrittenOut.Stood<>(container.value(),
                container.at()), new Names(symbols, newtypes, Set.of()));
    }

    /** How a walk of the elements of a container reads names here, for a reading that walks them
     *  itself ({@link LawAtACall}). */
    public static ElementsWrittenOut.Reading<InputReads> reading(Symbols symbols,
                                                                 DeclarationNewtypes newtypes) {
        return new Names(symbols, newtypes, Set.of());
    }

    /** {@code one}, the {@code written}th the walk wrote out, as this reading's occurrence. Most
     *  are kept by nothing, and a walk writes out every occurrence each time it is asked, so the
     *  truths are turned over by hand and none is made where there is none. */
    private static ReadMeaning.Occurrence occurrence(ElementsWrittenOut.Occurrence<InputReads> one,
                                                     int written) {
        List<ElementsWrittenOut.Kept<InputReads>> keptWhere = one.keptWhere();
        List<ReadMeaning.Occurrence.Kept> kept;
        if (keptWhere.isEmpty()) {
            kept = List.of();
        } else {
            ReadMeaning.Occurrence.Kept[] made = new ReadMeaning.Occurrence.Kept[keptWhere.size()];
            for (int at = 0; at < made.length; at++) {
                made[at] = kept(keptWhere.get(at));
            }
            kept = List.of(made);
        }
        return new ReadMeaning.Occurrence(denotation(one.value()), kept, one.answered(),
                one.within(), written);
    }

    private static ReadMeaning.Occurrence.Kept kept(ElementsWrittenOut.Kept<InputReads> kept) {
        return switch (kept) {
            case ElementsWrittenOut.Kept.ATruth<InputReads>(var truth, boolean holds,
                                                            OptionalInt application) ->
                    new ReadMeaning.Occurrence.Kept.ATruth(denotation(truth), holds, application);
            case ElementsWrittenOut.Kept.AnArm<InputReads>(var fork, int part) ->
                    new ReadMeaning.Occurrence.Kept.AnArm(denotation(fork), part);
        };
    }

    private static Denotation denotation(ElementsWrittenOut.Stood<InputReads> stood) {
        return new Denotation(stood.value(), stood.at());
    }

    /**
     * How the walk reads names here: followed by this reading ({@link InputReads#standing}), stopping
     * at the names {@code met} already, and handed to a step's parameter as an application hands one.
     */
    private record Names(Symbols symbols, DeclarationNewtypes newtypes, Set<NameMet> met,
                         InputReads.NamesFollowed followed)
            implements ElementsWrittenOut.Reading<InputReads> {

        Names {
            Objects.requireNonNull(symbols, "names are followed against some library");
            Objects.requireNonNull(newtypes, "and some declarations' newtypes");
            Objects.requireNonNull(met, "having met some names, or none");
        }

        Names(Symbols symbols, DeclarationNewtypes newtypes, Set<NameMet> met) {
            this(symbols, newtypes, met, InputReads.NamesFollowed.EVERY_ONE);
        }

        @Override
        public ElementsWrittenOut.Stood<InputReads> standing(Core e, InputReads at) {
            Denotation stood = InputReads.standing(new Denotation(e, at), symbols, newtypes,
                    new HashSet<>(met), followed);
            return new ElementsWrittenOut.Stood<>(stood.value(), stood.at());
        }

        @Override
        public InputReads handing(InputReads at, BindingId element,
                                  ElementsWrittenOut.Stood<InputReads> value,
                                  ElementsWrittenOut.Place.Applied<InputReads> on) {
            return at.handing(element, denotation(value), newtypes);
        }

        @Override
        public InputReads handing(InputReads at, BindingId element,
                                  ElementsWrittenOut.Stood<InputReads> value,
                                  ElementsWrittenOut.Place.Applied<InputReads> on,
                                  ElementsWrittenOut.Stood<InputReads> operation, int index) {
            return at.handing(element, denotation(value),
                    ApplicationsOn.of(denotation(operation)).toTheWritten(element, index),
                    newtypes);
        }

        @Override
        public InputReads choosing(InputReads at, Choice.Decides decidedBy) {
            return at.choosing(decidedBy, symbols, newtypes);
        }

        @Override
        public Optional<Object> folded(ElementsWrittenOut.Stood<InputReads> value) {
            return value.at().folded(value.value(), symbols, newtypes);
        }

        @Override
        public Optional<Boolean> settled(ElementsWrittenOut.Stood<InputReads> truth) {
            return ATruthAsked.settled(denotation(truth), symbols, newtypes);
        }

        @Override
        public ElementBindings.AssembledWalk assembledAt(BindingId element, InputReads at) {
            return at.assembledAt(element);
        }
    }
}
