package souther.compiler.observe;

import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Whether two values are the same value, and where they are not.
 *
 * <p>Two questions are asked of this and they are not one question. Whether an answer is what a text
 * stated holds an {@link Asserted} against an {@link ObservedValue}: the first carries the names and
 * the forms a text wrote them under, the second is what a value turned out to be, and the two are
 * not one kind of thing. Whether two values that were both arrived at are the same holds an
 * {@link ObservedValue} against another, and nothing about it is a statement.
 *
 * <p>What being the same value means is one answer all the same — a set is its elements whichever
 * side asked, a decimal is the amount it stands for, a value is of its type before it is anything
 * else — so the two questions enter here and walk one walk. {@link Compared} is what that walk
 * reads, and each side is projected into it; a second walk beside this one would be the place a
 * {@code Set} came to be compared in order on one of the two routes.
 *
 * <p>{@code position} is what the declaration says stands here, so it says what the value on the
 * right is: an {@link ObservedValue.Sequence} is a {@code List} and a {@code Set} alike, and which
 * one it is comes from the type that produced it. A text that wrote which collection it meant is
 * held to that, and one that did not — {@code [ 1 ]} is how both are written — is read at what the
 * right-hand value is, since there is nothing else for it to be. An observation states no
 * container of its own, so a value arriving from one is read that way too.
 *
 * <p>What it reads of the declarations is one question ({@link ValueTypes}), so this is the same
 * comparison wherever it is made: by the compile that read the text, and by an output holding what
 * that compile decided.
 */
final class ValueMatch {

    private final ValueTypes types;

    ValueMatch(ValueTypes types) {
        this.types = types;
    }

    /**
     * Whether {@code answered} is what {@code stated} states.
     *
     * <p>The two grains in one place, so that what being the same answer means is settled once: a
     * reader that told them apart itself would have the other grain's comparison somewhere else,
     * and two comparisons of one statement can disagree.
     */
    Verdict verdict(Expectation.Asserts stated, ObservedValue answered, Position answers) {
        return switch (stated) {
            case Expectation.TheValue whole -> {
                Mismatch differs = compare(whole, answered, answers);
                yield differs == null ? Verdict.HELD : new Verdict.NotHeld(differs);
            }
            // The case, and nothing under it: there is no value under a case to compare, and
            // holding a whole value against one would report a difference nobody stated. Which case
            // an answer is is the declaration it is of, which the reading that produced the answer
            // already settled.
            case Expectation.TheCase(TypeSymbol name) -> {
                if (answered.unread() != null) {
                    yield new Verdict.NotHeld(new Mismatch(List.of(), Mismatch.Reason.UNREADABLE,
                            stated, answered, answers));
                }
                yield name.equals(answered.declaredAs()) ? Verdict.HELD
                        : new Verdict.NotHeld(new Mismatch(List.of(), Mismatch.Reason.TYPE, stated,
                                answered, answers));
            }
        };
    }

    /** Null where the two are the same value. */
    Mismatch compare(Expectation.TheValue stated, ObservedValue observed, Position position) {
        Difference differs = at(List.of(), stated(stated.value(), stated.of()), observed, position);
        return differs == null ? null : mismatch(differs);
    }

    /**
     * Whether two values that were both arrived at are the same value.
     *
     * <p>Answered as a yes or a no. Where a difference is, and what stood at either end of it, is
     * what a text is told when an answer did not keep what it stated; two values neither of which
     * states anything have nothing to be told about, and a {@link Mismatch} made of them would name
     * one of them as what was expected.
     */
    boolean same(ObservedValue left, ObservedValue right, Position position) {
        return at(List.of(), observed(left, position), right, position) == null;
    }

    /**
     * What one side of a comparison is, as the walk reads it.
     *
     * <p>The shapes deciding whether two values are the same takes: a value with no parts, a
     * construction, a sequence, a mapping, a tuple and an optional holding a value. Not a value:
     * nothing here is built to be held, passed on or compared against anything but the walk that
     * made it, and what {@link #from} carries is the value it was made from rather than a value of
     * its own. Kept inside this class for that reason — reachable from the package it would be a
     * third vocabulary beside the two {@link Asserted} and {@link ObservedValue} are, which are held
     * apart on purpose.
     */
    private sealed interface Compared {

        /** Where its own side says it stands, which is what says the type of one holding nothing. */
        Position of();

        /** The value this was projected from, which a report about a difference quotes. */
        Origin from();
    }

    /** A value with no parts, as the value it is. */
    private record Leaf(ObservedValue value, Position of, Origin from) implements Compared {}

    /** A construction, under the name it is of and with the parts it holds. */
    private record Built(TypeSymbol type, Map<String, Compared> fields, Position of,
                         Origin from) implements Compared {}

    /** A sequence, and which sequence its side said it was: a text may say, an observation does
     *  not. */
    private record Elements(Asserted.Container container, List<Compared> elements, Position of,
                            Origin from) implements Compared {}

    /** A mapping, as the pairs it holds in the order its side holds them. */
    private record Entries(List<Pair> entries, Position of, Origin from) implements Compared {}

    /** A tuple, as the parts it holds in their order. */
    private record Tuple(List<Compared> parts, Position of, Origin from) implements Compared {}

    /** An optional holding a value, where the reading keeps the optional. */
    private record Present(Compared value, Position of, Origin from) implements Compared {}

    /** One pair of a mapping. */
    private record Pair(Compared key, Compared value) {}

    /**
     * Which of the two a side was projected from.
     *
     * <p>Carried through the walk rather than worked out at the end, because what a report quotes
     * is the value at the place the two parted and not the value the comparison started from.
     */
    private sealed interface Origin {

        /** A text stated it. */
        record Stated(Asserted value) implements Origin {}

        /** An execution turned out to hold it. */
        record Observed(ObservedValue value) implements Origin {}
    }

    /**
     * Where two values parted, as the walk found it.
     *
     * <p>Everything a report needs, taken where the difference was found. A difference said as a
     * reason and a path alone would have whoever writes the report walk the two values again to
     * reach what stood there — which is the second walk this one traversal exists to do without.
     */
    private record Difference(List<PathElement> path, Mismatch.Reason reason, Compared left,
                              ObservedValue right, Position position) {}

    /** What a text stated this to be, where a text did. Every part of the left of a correspondence
     *  was projected from one, which is what lets a report write the statement out beside it. */
    private static Asserted statedOf(Compared c) {
        return c.from() instanceof Origin.Stated(Asserted value) ? value : null;
    }

    /** What a text stated at {@code of}, as the walk reads it. What stands inside a construction
     *  stands where the construction's own type declares it. */
    private Compared stated(Asserted stated, Position of) {
        Origin from = new Origin.Stated(stated);
        return switch (stated) {
            case Asserted.Value(ObservedValue value) -> new Leaf(value, of, from);
            case Asserted.Built built -> {
                Map<String, Compared> fields = new LinkedHashMap<>();
                built.fields().forEach((name, field) ->
                        fields.put(name, stated(field, types.field(built.type(), name))));
                yield new Built(built.type(), fields, of, from);
            }
            case Asserted.Elements elements -> {
                List<Compared> parts = new ArrayList<>();
                for (Asserted element : elements.elements()) {
                    parts.add(stated(element, of.element()));
                }
                yield new Elements(elements.stated(), parts, of, from);
            }
            case Asserted.Entries entries -> {
                List<Pair> pairs = new ArrayList<>();
                for (Asserted.Entry entry : entries.entries()) {
                    pairs.add(new Pair(stated(entry.key(), of.key()),
                            stated(entry.value(), of.value())));
                }
                yield new Entries(pairs, of, from);
            }
            case Asserted.Tuple(List<Asserted> parts) -> {
                List<Position> places = of.parts(parts.size());
                List<Compared> out = new ArrayList<>();
                for (int i = 0; i < parts.size(); i++) {
                    out.add(stated(parts.get(i), places.get(i)));
                }
                yield new Tuple(out, of, from);
            }
            case Asserted.Present(Asserted value) ->
                    new Present(stated(value, of.held()), of, from);
        };
    }

    /**
     * What an execution turned out to hold at {@code of}, as the walk reads it.
     *
     * <p>A sequence states no container. Which one it is is what the declaration reading it says,
     * and an observation that answered for it would be answering with the type that produced it —
     * which is the reading the position is here to make.
     */
    private Compared observed(ObservedValue observed, Position of) {
        Origin from = new Origin.Observed(observed);
        return switch (observed) {
            case ObservedValue.Constructed constructed -> {
                Map<String, Compared> fields = new LinkedHashMap<>();
                constructed.fields().forEach((name, field) ->
                        fields.put(name, observed(field, types.field(constructed.type(), name))));
                yield new Built(constructed.type(), fields, of, from);
            }
            case ObservedValue.Sequence sequence -> {
                List<Compared> parts = new ArrayList<>();
                for (ObservedValue element : sequence.elements()) {
                    parts.add(observed(element, of.element()));
                }
                yield new Elements(Asserted.Container.UNSTATED, parts, of, from);
            }
            case ObservedValue.Mapping mapping -> {
                List<Pair> pairs = new ArrayList<>();
                for (ObservedValue.Entry entry : mapping.entries()) {
                    pairs.add(new Pair(observed(entry.key(), of.key()),
                            observed(entry.value(), of.value())));
                }
                yield new Entries(pairs, of, from);
            }
            case ObservedValue.Tuple(List<ObservedValue> parts) -> {
                List<Position> places = of.parts(parts.size());
                List<Compared> out = new ArrayList<>();
                for (int i = 0; i < parts.size(); i++) {
                    out.add(observed(parts.get(i), places.get(i)));
                }
                yield new Tuple(out, of, from);
            }
            case ObservedValue.Present(ObservedValue value) ->
                    new Present(observed(value, of.held()), of, from);
            // Said arm by arm rather than as what is left over, so that a value with a new shape is
            // read here rather than arriving as one with no parts.
            case ObservedValue.Bool _, ObservedValue.Integer _, ObservedValue.Decimal _,
                 ObservedValue.Ratio _, ObservedValue.Text _, ObservedValue.Temporal _, ObservedValue.Unit _,
                 ObservedValue.Absent _, ObservedValue.Unknown _, ObservedValue.Truncated _ ->
                    new Leaf(observed, of, from);
        };
    }

    /** The difference, as a text that stated one side is told about it. */
    private static Mismatch mismatch(Difference differs) {
        if (!(differs.left().from() instanceof Origin.Stated(Asserted value))) {
            // The walk keeps each side's origin through every step, so a comparison entered with a
            // statement parts from the answer at a stated value. Reaching here is those two having
            // come apart, and what would be written instead is an observation reported as what a
            // text expected.
            throw new IllegalStateException("a comparison against what a text stated parted from it"
                    + " at a value no text stated");
        }
        return new Mismatch(differs.path(), differs.reason(),
                new Expectation.TheValue(value, differs.left().of()),
                differs.right(), differs.position());
    }

    /**
     * Two values holding nothing, which look alike whatever they would have held. What tells them
     * apart is what {@code stated} and {@code answers}, the places on the two sides, say of their
     * types; where the statement says no type, nothing does.
     */
    private Difference holdingNothing(List<PathElement> path, Compared left, ObservedValue right,
                                      Position position, Position stated, Position answers) {
        return types.shareAValue(stated, answers) ? null
                : differs(path, Mismatch.Reason.TYPE, left, right, position);
    }

    private Difference at(List<PathElement> path, Compared left, ObservedValue right,
                          Position position) {
        if (right.unread() != null) {
            return differs(path, Mismatch.Reason.UNREADABLE, left, right, position);
        }
        return switch (left) {
            case Leaf leaf -> leaf(path, leaf, right, position);
            case Built built -> constructed(path, built, right, position);
            case Elements elements -> sequence(path, elements, right, position);
            case Entries entries -> mapping(path, entries, right, position);
            case Tuple tuple -> tuple(path, tuple, right, position);
            case Present present -> present(path, present, right, position);
        };
    }

    /** Two tuples: part against part, each at what its own place declares. */
    private Difference tuple(List<PathElement> path, Tuple left, ObservedValue right,
                             Position position) {
        if (!(right instanceof ObservedValue.Tuple(List<ObservedValue> ys))) {
            return differs(path, Mismatch.Reason.TYPE, left, right, position);
        }
        if (left.parts().size() != ys.size()) {
            return differs(path, Mismatch.Reason.SHAPE, left, right, position);
        }
        List<Position> places = position.parts(ys.size());
        for (int i = 0; i < ys.size(); i++) {
            Difference under = at(into(path, new PathElement.Index(i)), left.parts().get(i),
                    ys.get(i), places.get(i));
            if (under != null) {
                return under;
            }
        }
        return null;
    }

    /** An optional holding a value against what stood there. Only another one holding the same value
     *  is the same: a value on its own is not of the optional's type, however it is written at a
     *  place that wraps one. */
    private Difference present(List<PathElement> path, Present left, ObservedValue right,
                               Position position) {
        if (right instanceof ObservedValue.Absent) {
            return differs(path, Mismatch.Reason.ABSENCE, left, right, position);
        }
        return right instanceof ObservedValue.Present(ObservedValue held)
                ? at(path, left.value(), held, position.held())
                : differs(path, Mismatch.Reason.TYPE, left, right, position);
    }

    private static Difference differs(List<PathElement> path, Mismatch.Reason reason, Compared left,
                                      ObservedValue right, Position position) {
        return new Difference(path, reason, left, right, position);
    }

    private static List<PathElement> into(List<PathElement> path, PathElement step) {
        List<PathElement> out = new ArrayList<>(path);
        out.add(step);
        return List.copyOf(out);
    }

    /** A value with no parts against one. Absence is neither a type nor a value of one: a position
     *  holds nothing or holds something, and that is its own answer. */
    private Difference leaf(List<PathElement> path, Leaf left, ObservedValue right,
                            Position position) {
        ObservedValue value = left.value();
        if (value.unread() != null) {
            return differs(path, Mismatch.Reason.UNREADABLE, left, right, position);
        }
        if (value instanceof ObservedValue.Absent || right instanceof ObservedValue.Absent) {
            return value instanceof ObservedValue.Absent && right instanceof ObservedValue.Absent
                    ? holdingNothing(path, left, right, position, left.of(), position)
                    : differs(path, Mismatch.Reason.ABSENCE, left, right, position);
        }
        // Of one type before anything else, and which type a value with no parts is has one answer
        // for every reader of it. A text writing `1` where a `Decimal` came out wrote an `Int` — the
        // difference is written in the language, and reading a whole number as an amount is what a
        // boundary does and not what the text did.
        Type.Prim stated = value.primitive();
        Type.Prim answered = right.primitive();
        if (stated == null || stated != answered) {
            return value instanceof ObservedValue.Unit x && right instanceof ObservedValue.Unit y
                    && x.type().equals(y.type())
                    ? null : differs(path, Mismatch.Reason.TYPE, left, right, position);
        }
        return switch (value) {
            case ObservedValue.Bool x ->
                    differsUnless(path, x.value() == ((ObservedValue.Bool) right).value(), left,
                            right, position);
            case ObservedValue.Integer x ->
                    differsUnless(path, x.value() == ((ObservedValue.Integer) right).value(), left,
                            right, position);
            // A decimal is the amount it stands for, so two that differ only in scale are one amount
            // — the rule `Values.equal` states for the run-time values.
            case ObservedValue.Decimal x -> differsUnless(path,
                    x.value().compareTo(((ObservedValue.Decimal) right).value()) == 0, left, right,
                    position);
            case ObservedValue.Ratio x ->
                    differsUnless(path, x.equals(right), left, right, position);
            case ObservedValue.Text x ->
                    differsUnless(path, x.value().equals(((ObservedValue.Text) right).value()), left,
                            right, position);
            case ObservedValue.Temporal x ->
                    differsUnless(path, x.iso().equals(((ObservedValue.Temporal) right).iso()), left,
                            right, position);
            default -> differs(path, Mismatch.Reason.UNREADABLE, left, right, position);
        };
    }

    private static Difference differsUnless(List<PathElement> path, boolean equal, Compared left,
                                            ObservedValue right, Position position) {
        return equal ? null : differs(path, Mismatch.Reason.VALUE, left, right, position);
    }

    /**
     * Two constructions. The names first, because a value is of its type before it is anything else:
     * a {@code Receipt} whose {@code total} was written as a number and one whose {@code total} is
     * an {@code AmountN} are not one value written two ways.
     */
    private Difference constructed(List<PathElement> path, Built left, ObservedValue right,
                                   Position position) {
        if (!(right instanceof ObservedValue.Constructed b) || !left.type().equals(b.type())) {
            return differs(path, Mismatch.Reason.TYPE, left, right, position);
        }
        Set<String> names = new LinkedHashSet<>(left.fields().keySet());
        names.addAll(b.fields().keySet());
        for (String name : names) {
            Compared x = left.fields().get(name);
            ObservedValue y = b.field(name);
            if (x == null || y == null) {
                // At the construction and not at the field: what differs is which places the two
                // hold, which is a fact about them rather than about a place one of them has not
                // got. Said at the field, the path would name somewhere the values beside it are
                // not from — and there is no value there to name it with.
                return differs(path, Mismatch.Reason.SHAPE, left, right, position);
            }
            List<PathElement> inside = into(path, new PathElement.Field(name));
            // The child's position comes from what this value's own type declares that field to be,
            // so nothing outside the value supplies one for what stands under it.
            Difference under = at(inside, x, y, types.field(left.type(), name));
            if (under != null) {
                return under;
            }
        }
        return null;
    }

    /**
     * Two sequences, ordered or not as what they are says. A {@code List} is its elements in order and
     * a {@code Set} is its elements; the value on the right is whichever its declaration made it, and
     * the one on the left is whichever it said it was — a side that said neither is read at the
     * right's, since {@code [ 1 ]} is how both are written and states no preference between them.
     */
    private Difference sequence(List<PathElement> path, Elements left, ObservedValue right,
                                Position position) {
        if (!(right instanceof ObservedValue.Sequence ys)) {
            return differs(path, Mismatch.Reason.TYPE, left, right, position);
        }
        Type open = position.opened() instanceof Position.At(Type type) ? type : null;
        Asserted.Container answered = open instanceof Type.SetOf ? Asserted.Container.SET
                : open instanceof Type.ListOf ? Asserted.Container.LIST : Asserted.Container.UNSTATED;
        if (left.container() != Asserted.Container.UNSTATED
                && answered != Asserted.Container.UNSTATED && left.container() != answered) {
            return differs(path, Mismatch.Reason.TYPE, left, right, position);
        }
        Asserted.Container reading =
                left.container() != Asserted.Container.UNSTATED ? left.container() : answered;
        Position element = switch (open) {
            case Type.ListOf l -> Position.at(l.element());
            case Type.SetOf s -> Position.at(s.element());
            case null, default -> Position.UNREAD;
        };
        if (left.elements().size() != ys.elements().size()) {
            return differs(path, Mismatch.Reason.SHAPE, left, right, position);
        }
        // By what each holds and not by which collection each is, which a text need not have said.
        if (left.elements().isEmpty()) {
            return holdingNothing(path, left, right, position, left.of().element(), element);
        }
        if (reading == Asserted.Container.SET) {
            return unordered(path, left, ys.elements(), element, right, position);
        }
        for (int i = 0; i < left.elements().size(); i++) {
            Difference under = at(into(path, new PathElement.Index(i)), left.elements().get(i),
                    ys.elements().get(i), element);
            if (under != null) {
                return under;
            }
        }
        return null;
    }

    /** A set: each element of one stands for one of the other, and which one is not part of the value. */
    private Difference unordered(List<PathElement> path, Elements left, List<ObservedValue> ys,
                                 Position element, ObservedValue right, Position position) {
        List<ObservedValue> remaining = new ArrayList<>(ys);
        for (Compared x : left.elements()) {
            int found = standing(path, x, remaining, Function.identity(), element);
            if (found < 0) {
                return differs(path, Mismatch.Reason.SHAPE, left, right, position);
            }
            remaining.remove(found);
        }
        return null;
    }

    /**
     * Which of {@code among} stands for {@code x}, or {@code -1} where none does.
     *
     * <p>The one step a set and a map are both matched by, and the one thing either of them asks
     * beyond what everything else is compared by: which value of the answer is the one the
     * statement is about, where nothing but the values says. Written once because it is one
     * question — a second way of finding it would be a second answer to what being the same value
     * means, held somewhere the first one is not.
     *
     * <p>{@code of} says how to reach the value from what the caller is holding: a set holds the
     * values and a map holds pairs whose keys are matched. Said that way rather than by having each
     * caller hand over a list of what is to be compared, because building one is work done once per
     * member of a scan that is already one per member — the same question, asked of what the caller
     * has, and nothing made to ask it.
     */
    private <T> int standing(List<PathElement> path, Compared x, List<T> among,
                             Function<T, ObservedValue> of, Position at) {
        for (int i = 0; i < among.size(); i++) {
            if (at(path, x, of.apply(among.get(i)), at) == null) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Which part of {@code answered} stands for which part of what {@code stated} states.
     *
     * <p>The correspondence the comparison settles, said out so that a report writing the two side
     * by side does not settle it again. A map's entries are paired by key and a set's elements
     * without an order, and both are answered by {@link #standing} — the same step, asked of the
     * same values at the same positions, so that two entries the comparison matched are two a
     * report puts together.
     *
     * <p><b>All of it, where a comparison stops at the first difference.</b> What is written out is
     * the whole answer, so the pairing is wanted under the parts that differ as much as under the
     * ones that do not. Nothing here decides whether they are the same, which is why walking on
     * says nothing it should not: a part that stands against nothing is recorded as standing
     * against nothing.
     */
    Alignment align(Expectation.TheValue stated, ObservedValue answered, Position position) {
        return align(stated(stated.value(), stated.of()), answered, position);
    }

    private Alignment align(Compared left, ObservedValue right, Position position) {
        return switch (left) {
            case Built built when right instanceof ObservedValue.Constructed b
                    && built.type().equals(b.type()) -> {
                Map<String, Alignment> fields = new LinkedHashMap<>();
                for (Map.Entry<String, Compared> each : built.fields().entrySet()) {
                    ObservedValue under = b.field(each.getKey());
                    if (under != null) {
                        fields.put(each.getKey(), align(each.getValue(), under,
                                types.field(built.type(), each.getKey())));
                    }
                }
                yield new Alignment.Built(fields);
            }
            case Elements elements when right instanceof ObservedValue.Sequence s ->
                    aligned(elements, s, position);
            case Entries entries when right instanceof ObservedValue.Mapping m ->
                    aligned(entries, m, position);
            // Two shapes that do not line up. What stands under one of them stands under nothing of
            // the other, which is what there is to say about it. A tuple and an optional are written
            // whole, each by its own order, so nothing under them is put anywhere either.
            case Leaf _, Built _, Elements _, Entries _, Tuple _, Present _ ->
                    new Alignment.Leaf();
        };
    }

    /** A sequence, element by element: where it is read as a set, each of the answer's stands for
     *  whichever of the statement's it was found to be; otherwise for the one in its place. */
    private Alignment aligned(Elements left, ObservedValue.Sequence s, Position position) {
        Type open = position.opened() instanceof Position.At(Type type) ? type : null;
        Position element = switch (open) {
            case Type.ListOf l -> Position.at(l.element());
            case Type.SetOf set -> Position.at(set.element());
            case null, default -> Position.UNREAD;
        };
        boolean asASet = left.container() == Asserted.Container.SET || open instanceof Type.SetOf;
        if (!asASet) {
            List<Alignment> byElement = new ArrayList<>();
            for (int i = 0; i < s.elements().size(); i++) {
                byElement.add(i < left.elements().size()
                        ? align(left.elements().get(i), s.elements().get(i), element)
                        : new Alignment.Nothing());
            }
            return new Alignment.InOrder(byElement);
        }
        // Each of the statement's elements takes the one of the answer's it stands for, asked the
        // way a set is matched everywhere else, and kept beside it. Neither side's own sequence is a
        // fact about the value, so what a report does with these is the report's to settle; what is
        // said here is only which of them go together.
        List<ObservedValue> remaining = new ArrayList<>(s.elements());
        List<Alignment.Stood> written = new ArrayList<>();
        for (Compared x : left.elements()) {
            int at = standing(List.of(), x, remaining, Function.identity(), element);
            if (at < 0) {
                continue;
            }
            ObservedValue stood = remaining.remove(/* index */ at);
            written.add(new Alignment.Stood(statedOf(x), stood, align(x, stood, element)));
        }
        return new Alignment.Unordered(written, remaining);
    }

    /** A mapping: the answer's entries that have a counterpart, each beside it, then the rest. */
    private Alignment aligned(Entries left, ObservedValue.Mapping m, Position position) {
        Position key = position.key();
        Position value = position.value();
        List<ObservedValue.Entry> remaining = new ArrayList<>(m.entries());
        List<Alignment.Placed> written = new ArrayList<>();
        for (Pair each : left.entries()) {
            int found = standing(List.of(), each.key(), remaining, ObservedValue.Entry::key, key);
            if (found < 0) {
                continue;
            }
            ObservedValue.Entry taken = remaining.remove(found);
            written.add(new Alignment.Placed(
                    new Asserted.Entry(statedOf(each.key()), statedOf(each.value())),
                    taken, align(each.value(), taken.value(), value)));
        }
        return new Alignment.Entries(written, List.copyOf(remaining));
    }

    /**
     * Two maps, matched by key rather than looked up by one. A key is the same key under the same rule
     * everything else here is compared by, which a hash lookup would answer with Java's equality — and
     * a key written under a name is not the base it wraps.
     */
    private Difference mapping(List<PathElement> path, Entries left, ObservedValue right,
                               Position position) {
        if (!(right instanceof ObservedValue.Mapping ys)) {
            return differs(path, Mismatch.Reason.TYPE, left, right, position);
        }
        Position key = position.key();
        Position value = position.value();
        if (left.entries().size() != ys.entries().size()) {
            return differs(path, Mismatch.Reason.SHAPE, left, right, position);
        }
        if (left.entries().isEmpty()) {
            return holdingNothing(path, left, right, position, left.of().element(),
                    position.element());
        }
        List<ObservedValue.Entry> remaining = new ArrayList<>(ys.entries());
        for (Pair entry : left.entries()) {
            int found = standing(path, entry.key(), remaining, ObservedValue.Entry::key, key);
            if (found < 0) {
                return differs(path, Mismatch.Reason.SHAPE, left, right, position);
            }
            ObservedValue.Entry match = remaining.remove(found);
            // The key the entry was found by, which says which entry this is. Every leaf of it was
            // compared to get here, so it is a value that is there — which is what a step naming an
            // entry has to be. A key that no text stated names no step: what a path is read for is a
            // report about a statement, and the comparison of two arrived-at values makes none.
            List<PathElement> inside = entry.key().from() instanceof Origin.Stated(Asserted stated)
                    ? into(path, new PathElement.Key(stated)) : path;
            Difference under = at(inside, entry.value(), match.value(), value);
            if (under != null) {
                return under;
            }
        }
        return null;
    }
}
