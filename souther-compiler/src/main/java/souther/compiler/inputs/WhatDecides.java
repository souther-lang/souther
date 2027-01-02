package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What a run asks to find the arm of a choice it takes: a value, and the answers it may come to,
 * one for each arm in the order the arms are written.
 *
 * <p>A value has one answer on a run. So two choices that ask the same of one value are decided
 * together, wherever each is written and whatever each answers in its arms, and a reading on an arm
 * of one of them is on that arm of the other ({@link InputReads#onTheArm}).
 *
 * <p>Two of these that are not equal may still be decided together: a condition and its denial are
 * two values. A reader is told nothing of the second by the first, and reads both of its arms.
 *
 * @param of    the value asked: the condition of an {@code if}, what a {@code match} matches, the
 *              construction that is attempted, or the call whose answer is defined by cases
 * @param among what tells its arms apart beside the value: the pattern of each arm of a
 *              {@code match}, and the clause each departure of an attempt is for
 */
public record WhatDecides(ValueRead of, List<Object> among) implements ChoicesTaken.Settled {

    public WhatDecides {
        Objects.requireNonNull(of, "a choice is decided by a value");
        among = List.copyOf(among);
    }

    /** What decides {@code choice}; null where it is no choice. */
    public static WhatDecides of(Denotation choice, Symbols symbols, DeclarationNewtypes newtypes) {
        Core fork = Core.withoutStanding(choice.value());
        if (Choice.of(fork) == null) {
            return null;
        }
        return switch (fork) {
            case Core.If iff -> asking(iff.cond(), List.of(), choice, symbols, newtypes);
            case Core.Match match -> asking(match.scrutinee(), match.cases().stream()
                    .<Object>map(each -> Optional.ofNullable(each.pattern())).toList(),
                    choice, symbols, newtypes);
            case Core.IfConstructed attempt -> asking(attempt.construct(), attempt.els().stream()
                    .<Object>map(Core.ElseArm::clause).toList(), choice, symbols, newtypes);
            // How the values a call was given stand is the call's own, and a call of the same
            // values is the same.
            default -> asking(fork, List.of(), choice, symbols, newtypes);
        };
    }

    private static WhatDecides asking(Core value, List<Object> among, Denotation choice,
                                      Symbols symbols, DeclarationNewtypes newtypes) {
        return new WhatDecides(valueOf(new Denotation(value, choice.at()), symbols, newtypes),
                among);
    }

    /** What an operation or a literal is, beside the values it is of: its kind, and what it says
     *  that tells it from another of the kind. */
    private record How(Class<? extends Core> kind, List<Object> said) {}

    /**
     * One step of finding which value an expression is: the value {@code how} works out of the
     * values of {@code parts}; the value of its one part where {@code how} is null, and a name or a
     * node only stands for that; or {@code itself}, where nothing tells it from where it stands.
     */
    private record Step(How how, List<Denotation> parts, ValueRead itself) {

        static Step standingFor(Denotation value) {
            return new Step(null, List.of(value), null);
        }

        static Step told(ValueRead itself) {
            return new Step(null, List.of(), itself);
        }
    }

    /** A value being made, and as many of the values it is made of as were made so far. */
    private record Making(Denotation of, Step step, List<ValueRead> made) {

        ValueRead value() {
            return step.itself() != null ? step.itself() : step.how() == null ? made.getFirst()
                    : ValueRead.workedOut(step.how(), made);
        }
    }

    /**
     * Which value {@code asked} is, by what it works out of which values and not by where it is
     * written ({@link ValueRead#workedOut}).
     *
     * <p>A name is the value it was given where the names that stand for it end, whether or not a
     * name on the way is a position of the input: what a helper makes of what it was handed is made
     * of the value it was handed. A {@code let} is what its body comes to. An expression whose
     * parts run under names it binds, and one that may answer twice with two values, is told by
     * where it stands.
     *
     * <p>Asked of what the names are bound to and of nothing a reading says beside them: what was
     * taken on the way, and which of several values a name is read as, differ between readings in
     * one environment. So each value is made once in the environment it is read in
     * ({@link BindingEnvironment#valuesAsWorkedOut}). How many names stand between a value and what
     * it is made of is a model's to say, so this goes down no call for each.
     */
    private static ValueRead valueOf(Denotation asked, Symbols symbols,
                                     DeclarationNewtypes newtypes) {
        Deque<Making> open = new ArrayDeque<>();
        Set<NameMet> met = new HashSet<>();
        Denotation next = asked;
        while (true) {
            ValueRead made = known(next);
            if (made == null) {
                if (nameMet(next) instanceof NameMet name && !met.add(name)) {
                    throw new BindingTrail.ReadThroughItself(name);
                }
                open.push(new Making(next, stepAt(next, symbols, newtypes), new ArrayList<>()));
            } else if (open.isEmpty()) {
                return made;
            } else {
                open.peek().made().add(made);
            }
            Making last = open.peek();
            while (last.made().size() == last.step().parts().size()) {
                ValueRead value = last.value();
                last.of().at().names().valuesAsWorkedOut().keep(
                        ValueRead.placeOf(last.of().value()), value);
                open.pop();
                met.remove(nameMet(last.of()));
                if (open.isEmpty()) {
                    return value;
                }
                last = open.peek();
                last.made().add(value);
            }
            next = last.step().parts().get(last.made().size());
        }
    }

    /** The name {@code asked} is, as it is met there; null where it is none. */
    private static NameMet nameMet(Denotation asked) {
        return ValueRead.placeOf(asked.value()) instanceof BindingId name
                ? new NameMet(name, asked.at().names()) : null;
    }

    private static ValueRead known(Denotation asked) {
        return asked.at().names().valuesAsWorkedOut().at(ValueRead.placeOf(asked.value()));
    }

    private static Step stepAt(Denotation asked, Symbols symbols, DeclarationNewtypes newtypes) {
        Denotation at = asked.at().names().reading().standing(asked.value(), symbols, newtypes);
        Core node = Core.withoutStanding(at.value());
        return switch (node) {
            case Core.Read name -> {
                WhatANameIs held = at.at().names().holdingOf(name.binding());
                yield (held.oneOf().isPresent() || held.value() == null) ? Step.told(at.what())
                        : Step.standingFor(held.value());
            }
            case Core.FieldProjection run ->
                    Step.standingFor(new Denotation(run.lastAccess(), at.at()));
            case Core.Int written -> made(at, List.of(), written.value());
            case Core.Decimal written -> made(at, List.of(), written.value());
            case Core.Str written -> made(at, List.of(), written.value());
            case Core.Bool written -> made(at, List.of(), written.value());
            case Core.Temporal written -> made(at, List.of(), written.kind(), written.text());
            case Core.UnitValue written -> made(at, List.of(), written.data());
            case Core.Neg neg -> made(at, List.of(neg.operand()));
            case Core.Binary binary -> made(at, List.of(binary.left(), binary.right()),
                    binary.op(), binary.reading(), binary.ordering());
            case Core.FieldAccess access -> made(at, List.of(access.target()), access.field());
            case Core.Tuple tuple -> made(at, tuple.elements());
            case Core.TupleGet get -> made(at, List.of(get.tuple()), get.index());
            case Core.ListLit list -> made(at, list.elements());
            case Core.OptionSome some -> made(at, List.of(some.value()));
            case Core.OptionNone _ -> made(at, List.of());
            case Core.Construct built -> made(at,
                    built.values().stream().map(Core.FieldValue::value).toList(),
                    built.typeName(), built.values().stream().map(Core.FieldValue::field).toList());
            case Core.PreservedCall call when isOneAnswerOf(call.args(), at, symbols, newtypes) ->
                    made(at, call.args(), call.operation(), call.settled());
            case Core.Call call when call.fn() instanceof Core.Reached reached
                    && reached.denotes().answersAlikeWhereverAsked()
                    && isOneAnswerOf(call.args(), at, symbols, newtypes) ->
                    made(at, call.args(), reached.denotes(), call.settlement());
            default -> Step.told(at.what());
        };
    }

    /** Whether what a call works out of {@code args} is one answer wherever it is made of them:
     *  what a function among them asks for one call, it asks again for another. */
    private static boolean isOneAnswerOf(List<Core> args, Denotation call, Symbols symbols,
                                         DeclarationNewtypes newtypes) {
        return args.stream().allMatch(each -> WhatABodyReads.appliesToOneAnswer(
                call.at().standing(each, symbols, newtypes).value()));
    }

    private static Step made(Denotation at, List<Core> of, Object... said) {
        return new Step(new How(Core.withoutStanding(at.value()).getClass(), List.of(said)),
                of.stream().map(each -> new Denotation(each, at.at())).toList(), null);
    }
}
