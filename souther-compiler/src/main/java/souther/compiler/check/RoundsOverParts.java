package souther.compiler.check;

import souther.compiler.diag.CompileException;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Settles what the functions of a body take by reading {@linkplain PartsOfABody parts} of it again,
 * round after round.
 *
 * <p>All that every use gives is in hand after each round ({@link WhatIsSaid}), as it is after a
 * reading of the whole body, and is weighed by the same rule
 * ({@link OneTypeForABinding#settleByWhatChanged}). A round reads each part after those inside it and
 * after the bindings it names, at what was settled before the round, and what a use gives in it is
 * told to no other use before it ends.
 *
 * <p>A part is read again where that may say something else of a function: where one it rests on took
 * more, or where a name or a part inside it is of another type and it decides something by that. One
 * that only hands the type on is read again for whatever takes its own, and so not where that stays
 * as it is, nor where it goes into the type of the body and nowhere else. Read again, a part takes
 * each inside it that none of this is so of as that was.
 *
 * <p>What the rounds settle is all they are for. The body is read whole after them, and what it
 * comes to and what it is refused for are that reading's to say. A round in which a part is refused,
 * or that comes to anything a reading of the whole body would have to weigh otherwise, is dropped,
 * and that reading takes over from the round before it.
 */
final class RoundsOverParts {

    private final OneTypeForABinding functions;
    private final PartsOfABody parts;
    private final PartOfABody body;
    private final WhatIsSaid said = new WhatIsSaid();
    /** The parts deciding something by each name, and those only handing its type on. */
    private final Map<BindingId, Set<PartOfABody>> decidingBy = new HashMap<>();
    private final Map<BindingId, Set<PartOfABody>> handingOn = new HashMap<>();
    /** The bindings that came to another type than the whole body was read with. */
    private final Map<BindingId, Scope.Binding> bound = new HashMap<>();
    /** The parts this round is still to read. */
    private final NavigableMap<Integer, PartOfABody> toRead = new TreeMap<>();
    /** What each part being read came to before. */
    private final Map<PartOfABody, Object> cameBefore = new HashMap<>();

    RoundsOverParts(OneTypeForABinding functions, PartsOfABody parts, PartOfABody body) {
        this.functions = functions;
        this.parts = parts;
        this.body = body;
    }

    /** Settles all it can, {@code moved} being what took more last. Ends where nothing moves, or
     *  where a round is dropped. */
    void settle(Set<OneTypeForABinding.Parameter> moved) {
        Set<OneTypeForABinding.Parameter> last = canBegin() ? moved : null;
        while (last != null && !last.isEmpty()) {
            last = next(last);
        }
    }

    /** Whether the parts may be read again apart: each binding a part makes stands for the parts
     *  naming it as that part made it. */
    private boolean canBegin() {
        List<PartOfABody> all = new ArrayList<>();
        addAll(body, all);
        Map<BindingId, Object> made = new HashMap<>();
        for (PartOfABody part : all) {
            if (part.binds() != null && made.put(part.binds(), part.came()) != null) {
                return false;
            }
        }
        for (PartOfABody part : all) {
            Set<BindingId> decides = part.namesItDecidesBy();
            if (!standAsMade(decides, part, made)
                    || !standAsMade(part.namesItHandsOn().keySet(), part, made)) {
                return false;
            }
            holds(part, decides);
        }
        return true;
    }

    private static void addAll(PartOfABody part, List<PartOfABody> to) {
        to.add(part);
        part.inside().forEach(each -> addAll(each, to));
    }

    private static boolean standAsMade(Set<BindingId> names, PartOfABody part,
                                       Map<BindingId, Object> made) {
        return names.stream().allMatch(name -> made.get(name) == null || !part.env().holds(name)
                || part.env().bindings().get(name) == made.get(name));
    }

    /** Holds what {@code part} says as it was last read, and that it {@code decides} by those. */
    private void holds(PartOfABody part, Set<BindingId> decides) {
        said.says(part, part.said());
        part.countsWhatItHandsOn();
        decides.forEach(each ->
                decidingBy.computeIfAbsent(each, _ -> new LinkedHashSet<>()).add(part));
        part.namesItHandsOn().keySet().forEach(each ->
                handingOn.computeIfAbsent(each, _ -> new LinkedHashSet<>()).add(part));
    }

    /** One round, after which the parameters it answers take more, or null where it is dropped. */
    private Set<OneTypeForABinding.Parameter> next(Set<OneTypeForABinding.Parameter> moved) {
        Set<OneTypeForABinding.Parameter> weighed = new LinkedHashSet<>(moved);
        said.beginsARound();
        Set<BindingId> movedFunctions = new LinkedHashSet<>();
        moved.forEach(each -> movedFunctions.add(each.function()));
        readAfter(-1, said.askingOf(movedFunctions, -1));
        while (!toRead.isEmpty()) {
            PartOfABody part = toRead.pollFirstEntry().getValue();
            if (part.gone()) {
                continue;
            }
            part.isIn(asBoundNow(part));
            functions.forgetsApplications();
            cameBefore.put(part, part.came());
            try (PartsOfABody.Place place = parts.opensAgain(part)) {
                part.again().read(part.env(), place);
            } catch (CompileException | Unanswerable | ReadWhereItIsBound _) {
                return null;   // the reading of the whole body says what for, or reads it there
            }
        }
        weighed.addAll(said.changed());
        return functions.settleByWhatChanged(weighed, said::givenTo);
    }

    /** What {@code part} is read in, each name bound as it is now. */
    private Scope asBoundNow(PartOfABody part) {
        Scope env = part.env();
        for (BindingId name : part.names()) {
            Scope.Binding is = bound.get(name);
            if (is != null && env.holds(name)) {
                env = env.withNow(name, is);
            }
        }
        return env;
    }

    private void readAfter(int order, Collection<PartOfABody> of) {
        for (PartOfABody each : of) {
            if (each.order() > order && !each.gone() && !each.beingRead()) {
                toRead.put(each.order(), each);
            }
        }
    }

    /** Whether {@code part}, come to in {@code env} where {@code expected} is taken, is what it was
     *  last read as. */
    boolean standsAsItWas(PartOfABody part, Scope env, Type expected) {
        return !toRead.containsKey(part.order()) && Objects.equals(part.expected(), expected)
                && part.names().stream().allMatch(name -> Objects.equals(
                        env.bindings().get(name),
                        bound.getOrDefault(name, part.env().bindings().get(name))));
    }

    /** Says that {@code part} is read again for the part it stands in. */
    void reads(PartOfABody part) {
        toRead.remove(part.order());
        cameBefore.put(part, part.came());
    }

    /** Says that {@code part} was read again. What it says is what is said of the functions now, and
     *  what rests on it is read after it. */
    void wasRead(PartOfABody part) {
        part.leftOut().forEach(this::leaves);
        holds(part, part.namesItDecidesBy());
        Object was = cameBefore.remove(part);
        BindingId binds = part.binds();
        if (binds != null) {
            if (!part.came().equals(was)) {
                isBoundTo(part, binds, (Scope.Binding) was, (Scope.Binding) part.came());
            }
            readAfter(part.order(), said.readingTheBodyOf(binds, part.order()));
        } else if (!part.came().equals(was) && part.around() != null && !part.onlyAnswers()
                && !(part.around().handsOn(part)
                        && staysAsItIs(part.around(), (Type) was, (Type) part.came(), 1))) {
            readAfter(part.order(), Set.of(part.around()));
        }
    }

    private void isBoundTo(PartOfABody part, BindingId binds, Scope.Binding was,
                           Scope.Binding now) {
        bound.put(binds, now);
        readAfter(part.order(), decidingBy.getOrDefault(binds, Set.of()));
        readAfter(part.order(), handingOn.getOrDefault(binds, Set.of()).stream()
                .filter(each -> !each.onlyAnswers() && !staysAsItIs(each, was.type(), now.type(),
                        each.namesItHandsOn().get(binds)))
                .toList());
    }

    private boolean staysAsItIs(PartOfABody part, Type was, Type now, int times) {
        return functions.staysAsItIs(part, was, now, times);
    }

    /** Says that the body comes to {@code part} no more, nor to what stands inside it. */
    private void leaves(PartOfABody part) {
        said.saysNothing(part);
        part.isGone();
        part.inside().forEach(this::leaves);
    }
}
