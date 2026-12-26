package souther.compiler.partition;

import souther.compiler.check.RuleReadingContext;
import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.inputs.TermPath;
import souther.compiler.observe.ElementsTaken;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What one parameter's value hands on to the containers of the parameters composed after it, out
 * of what building it came to.
 *
 * <p>Read off what was built, where something built it. Between what a row writes and the value a
 * behavior is handed are the decoders and whatever the module states — a value written by its name
 * is the value the module gives that name — so what stands at a position of it is the boundary's
 * to say, and the same for a value written by name and a value composed here. What the row writes
 * there is all there is only where nothing built it, and a position it does not write is then
 * nothing to hand over.
 *
 * <p>Decided here and once, for every way a parameter is written. Asked at each, the two readings
 * part: a value composed was read off what was built while a value written by name was read off
 * its text, and a field the name stands for was nothing a container could be handed.
 */
final class HandedOn {

    /** What building a parameter's value came to, as what it hands on. */
    sealed interface Came {

        /** The model refused the value. */
        record Refused(SearchMessage why) implements Came {}

        /** What stands at each position handed on, and what each container read holds. */
        record Values(ValuesHandedOn at) implements Came {}

        /** The value was not refused, and what is to be handed on out of it is nothing this can
         *  write: building it ran out, or it stands and what is there has no writing. */
        record NotWritable(SearchMessage why) implements Came {}
    }

    /**
     * What a value built as {@code built} hands on at {@code read}.
     *
     * @param written what the row writes at each position it writes one at, which is what is
     *                handed on where nothing built the value. Asked for only then, since working
     *                it out may mean composing each position again
     */
    static Came of(Generator.CandidateCheck.Built built,
                   Supplier<Map<TermPath, FixtureTemplate>> written,
                   ContentsAsked.ToHandOn read, BehaviorInputs inputs,
                   RuleReadingContext reading) {
        return switch (built) {
            case Generator.CandidateCheck.Built.Refused(SearchMessage why) -> new Came.Refused(why);
            case Generator.CandidateCheck.Built.RanOut _ ->
                    new Came.NotWritable(new SearchMessage.BuildingTheValueRanOut());
            case Generator.CandidateCheck.Built.Value(var observed) ->
                    switch (ObservedFixtures.handedOn(inputs, observed, read, written, reading)) {
                        case ObservedFixtures.Writing.Written<ValuesHandedOn>(var at) ->
                                new Came.Values(at);
                        case ObservedFixtures.Writing.NotWritable<ValuesHandedOn>(SearchMessage why) ->
                                new Came.NotWritable(why);
                    };
            case Generator.CandidateCheck.Built.NothingBuiltIt _ -> {
                // What the row writes is one value at a position, and nothing about how many
                // elements a container it writes whole holds.
                if (!read.containers().isEmpty()) {
                    yield new Came.NotWritable(new SearchMessage.NothingBuiltTheValueToSayWhichElements(
                            String.valueOf(read.containers().iterator().next())));
                }
                Map<TermPath, FixtureTemplate> writes = written.get();
                Map<TermPath, List<ValuesHandedOn.Standing>> out = new LinkedHashMap<>();
                Map<TermPath, ValuesHandedOn.Standing> chosen = new LinkedHashMap<>();
                for (TermPath each : read.positions()) {
                    FixtureTemplate value = writes.get(each);
                    if (value == null) {
                        yield new Came.NotWritable(
                                new SearchMessage.NothingBuiltTheValueToSayWhatStandsThere(
                                        String.valueOf(each)));
                    }
                    ValuesHandedOn.Standing standing =
                            new ValuesHandedOn.Standing(ElementsTaken.NONE, value);
                    if (read.each().contains(each)) {
                        out.put(each, List.of(standing));
                    }
                    if (read.one().contains(each)) {
                        chosen.put(each, standing);
                    }
                }
                yield new Came.Values(new ValuesHandedOn(out, chosen, Map.of()));
            }
        };
    }

    private HandedOn() {}
}
