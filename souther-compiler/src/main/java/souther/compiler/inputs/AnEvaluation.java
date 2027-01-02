package souther.compiler.inputs;

import souther.compiler.types.ExpansionLineage;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * One evaluation of a call to a dependency a row stands in: which dependency, and which call of it
 * the model writes.
 *
 * <p><b>The call and not what it was handed.</b> A dependency is the outside world — a clock, a
 * counter handing out the next number — and two calls of one with one argument are two answers
 * that need not agree. Keyed by the dependency and its arguments, {@code nextId() > 5} written twice
 * would be one question, and the way through the first denied and the second held would be read as
 * no way at all.
 *
 * <p><b>A name is the evaluation it was bound to, and nothing else is.</b> {@code let y = x} is the
 * value {@code x} names, and {@code x + 1} is arithmetic over it. That a name is the first and not
 * the second is settled where names are given a meaning ({@link InputReads#answerAt}), and that is
 * the only place one of these is made: what is not known to be a call, or a name for one, has no
 * evaluation to be.
 *
 * <p>Which call is the construct of the model it is ({@link ModelOccurrence}), which is what the
 * two readings of a body agree about. A call to a dependency stands in the behavior's own body,
 * where the dependency was handed, so no copy of a helper holds one.
 *
 * <p><b>And which application, where the call stands in a closure.</b> A closure's body is one
 * expression and is worked out once for each element it is applied to, so a call in it is asked as
 * many times and may be answered apart each time, whether or not two of the elements are one value.
 * A call on an application nothing tells from the others is no evaluation that can be named
 * ({@link #of}).
 *
 * <p>On the application to an element no reading writes out, it is the answer at an element, as a
 * position inside a container is the value at one: one identity whichever name the element is read
 * through, so that two statements about some element of one container are about the same answers.
 * That two names are two elements is the names' to say ({@link InputReads#elementsNamedIn}).
 */
public final class AnEvaluation {

    private final ValueName.Behavior dependency;
    private final ModelOccurrence call;
    /** The application of each closure the call stands in, the outermost first. */
    private final List<On> on;

    /** What the call is asked on. */
    private sealed interface On {

        String spelled();
    }

    /** Applications of closures it is not said which of. */
    private enum Somewhere implements On {

        SOMEWHERE;

        @Override
        public String spelled() {
            return " somewhere";
        }
    }

    /**
     * One application.
     *
     * @param applying the call applying the closure, or empty where it is whichever does
     * @param written  which of the elements written out it is handed, or empty for an element of a
     *                 container that is not written out and for the one value the call hands over
     */
    private record Applied(Optional<ModelOccurrence> applying, OptionalInt written)
            implements On {

        @Override
        public String spelled() {
            String element = written.isPresent() ? String.valueOf(written.getAsInt()) : "an element";
            return " on " + element + applying.map(call -> " of " + AnEvaluation.spelled(call))
                    .orElse("");
        }
    }

    private AnEvaluation(ValueName.Behavior dependency, ModelOccurrence call, List<On> on) {
        this.dependency = Objects.requireNonNull(dependency, "an evaluation is of some dependency");
        this.call = Objects.requireNonNull(call, "an evaluation is of some call the model writes");
        this.on = List.copyOf(on);
    }

    /** The evaluation of {@code call} on the applications {@code inside}, or null where nothing
     *  tells one of them. */
    static AnEvaluation of(ValueName.Behavior dependency, ModelOccurrence call,
                           ApplicationsOn inside) {
        List<On> on = new ArrayList<>();
        for (ApplicationsOn.One each : inside.each()) {
            switch (each) {
                case ApplicationsOn.One.ToTheWritten(var application, var _) -> on.add(new Applied(
                        Optional.of(application.call()), OptionalInt.of(application.written())));
                case ApplicationsOn.One.ToAnElement(var applying, var _, var _) ->
                        on.add(new Applied(Optional.of(applying), OptionalInt.empty()));
                case ApplicationsOn.One.TheOnly(var applying, var _) ->
                        on.add(new Applied(Optional.of(applying), OptionalInt.empty()));
                case ApplicationsOn.One.Whichever _ ->
                        on.add(new Applied(Optional.empty(), OptionalInt.empty()));
                case ApplicationsOn.One.Somewhere _ -> on.add(Somewhere.SOMEWHERE);
                case ApplicationsOn.One.Untold _ -> {
                    return null;
                }
            }
        }
        return new AnEvaluation(dependency, call, on);
    }

    /** Which behavior the row stands in for, named as the provisioning names it. */
    public ValueName.Behavior dependency() {
        return dependency;
    }

    /** Which call this is among the constructs of its body, as an identity spells it — in which
     *  copy, where it stands in one, and on which applications, where it stands in a closure. */
    public String spelled() {
        StringBuilder out = new StringBuilder(spelled(call));
        on.forEach(each -> out.append(each.spelled()));
        return out.toString();
    }

    private static String spelled(ModelOccurrence call) {
        return "#" + call.origin().ordinal()
                + (call.lineage() instanceof ExpansionLineage.Original ? "" : " in " + call.lineage());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AnEvaluation that && dependency.equals(that.dependency)
                && call.equals(that.call) && on.equals(that.on);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dependency, call, on);
    }

    @Override
    public String toString() {
        return dependency + spelled();
    }
}
