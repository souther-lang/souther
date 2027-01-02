package souther.compiler.partition;

import souther.compiler.check.AffineForms;
import souther.compiler.cst.CstLexer;
import souther.compiler.check.ValueStanding;
import souther.compiler.check.DeclarationAccess;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.HowAValueIsMade;
import souther.compiler.check.NumericMeasures;
import souther.compiler.check.Symbols;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.core.Core;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.ElementProjection;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.InputTruth;
import souther.compiler.inputs.NameMet;
import souther.compiler.inputs.ReadMeaning;
import souther.compiler.inputs.TermPath;
import souther.compiler.inputs.TraversalDirection;
import souther.compiler.inputs.ValuesAt;
import souther.compiler.meaning.DecisionArgument;
import souther.compiler.meaning.DecisionArgument.WhatWorksItOut;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.InjectedAnswer;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.ReadThroughNames;
import souther.compiler.meaning.ValueIdentity;
import souther.compiler.types.BindingId;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a body's expressions name that a row can control.
 *
 * <p>One reading for every question the decision asks about a subject. A truth, a comparison and a
 * fork are three things to do with one of these, and each working out for itself what it was looking
 * at would be three accounts of one identity — after which a rule's columns could name two subjects
 * for one value and the table would admit an assignment the body never reaches.
 *
 * <p><b>Only what a row can control.</b> A position of the input is written at and an answer of a
 * dependency this behavior declares is stood in for. A call to anything else is a value the model
 * computes, and a row cannot be composed to make it come out one way rather than another. Which
 * calls are stood in for is the environment's to say ({@link InputReads#standsIn}), since it is a
 * fact about the body being read: a rule a declaration states is read where nothing is.
 */
record DecisionSubjects(InputDomain inputs, Symbols symbols, DeclarationAccess declarations,
                        DeclarationNewtypes newtypes, ReadMeaning.WhereKept kept) {

    DecisionSubjects {
        if (declarations == null || newtypes == null) {
            throw new IllegalArgumentException("reading what a row controls asks the declarations"
                    + " what they say, which form each of them is, which of them wrap one value"
                    + " and what each of those wraps, so it is handed somewhere to read every one"
                    + " of them");
        }
    }

    /**
     * What {@code e} names, or null where it is nothing a row controls.
     *
     * <p>The input is asked first, because a name that is a position is that position however it
     * was given its value. So is a name the cases of a sum share, which is no position and stands
     * at one under whichever case the row is: what the body decides on is the value at the name,
     * and a row controls it by what it writes under its case. What is left is read as an answer:
     * the fields taken off it, and under them a call this behavior stands a dependency in for.
     *
     * <p>A position inside an element is the value there the names {@code e} is read through stood
     * for ({@link ReadThroughNames#identityAt}), and no one subject where two names stood for one
     * element.
     */
    DecisionSubject of(Core e, InputReads at) {
        if (at.pathOf(e, newtypes) instanceof ValuesAt.At(TermPath stands)) {
            TermPath position = inputs.at(stands) != null ? stands
                    : WhereANameIsWritten.ofAName(inputs, stands) != null
                            // Read at the sum, as a name on a value left several cases is.
                            ? stands.position() : null;
            if (position != null) {
                ValueIdentity identity = ReadThroughNames.identityAt(position,
                        at.elementsNamedIn(e, newtypes));
                return identity == null ? null : new DecisionSubject.AnInput(position, identity);
            }
        }
        return anAnswer(e, at);
    }

    /**
     * What a dependency answered, or a place inside it, that {@code e} is — or null where it is no
     * such thing.
     *
     * <p>The second half of {@link #of}, for a reader asking only this: what a position is takes
     * resolving where {@code e} stands, and which evaluation an answer is is
     * {@link InputReads#answerAt}'s. A newtype's value is the value it wraps, one subject and not a
     * step inside one: read as a step, {@code riskScore(c).value} and {@code riskScore(c)} would be
     * two columns over one answer.
     */
    DecisionSubject.AnAnswer anAnswer(Core e, InputReads at) {
        InputReads.AnAnswerAt found = at.answerAt(e, symbols, newtypes);
        return found == null ? null : subjectOf(found);
    }

    /**
     * What a dependency answered, or a place inside it, whose every element {@code e} holds, each
     * as often — {@code e} itself, or what puts them in another order or answers each as it is —
     * or null where it is no such thing.
     */
    DecisionSubject.AnAnswer anAnswerWhoseEveryElementIsHeldBy(Core e, InputReads at) {
        InputReads.AnAnswerAt found = at.answerWhoseEveryElementIsHeldBy(e, symbols, newtypes);
        return found == null ? null : subjectOf(found);
    }

    /** A list a dependency answered, and the direction the elements are handed in relative to the
     *  order the answer lists them. */
    record AnAnswerInOrder(DecisionSubject.AnAnswer list, TraversalDirection direction) {}

    /**
     * The answer whose elements {@code e} holds once each, with the direction it holds them in,
     * or null where it holds no answer's in an order that is shown
     * ({@link InputReads#answerHandedInOrder}).
     */
    AnAnswerInOrder anAnswerHandedInOrder(Core e, InputReads at) {
        InputReads.AnAnswerInOrder found = at.answerHandedInOrder(e, symbols, newtypes);
        return found == null ? null
                : new AnAnswerInOrder(subjectOf(found.answer()), found.direction());
    }

    /**
     * {@code form}, a form of places inside one element, as a form of the numbers the answer
     * {@code list} holds at those places of its element.
     */
    static LinearForm<Quantity> overTheElementsOf(DecisionSubject.AnAnswer list,
                                                  LinearForm<ElementProjection> form) {
        DecisionSubject.AnAnswer element = (DecisionSubject.AnAnswer) list.element();
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        form.coefs().forEach((projection, weight) -> {
            List<TermPath.Step> steps = new ArrayList<>(element.steps());
            steps.addAll(projection.steps());
            coefs.put(new DecisionAtom.OfAnAnswer(
                    new DecisionSubject.AnAnswer(element.answered(), steps)), weight);
        });
        return new LinearForm<>(form.constant(), coefs);
    }

    private DecisionSubject.AnAnswer subjectOf(InputReads.AnAnswerAt found) {
        // What a report names the answer by is what it was asked about.
        List<DecisionArgument> arguments = new ArrayList<>();
        for (Core argument : found.arguments()) {
            arguments.add(argumentOf(argument, found.at()));
        }
        return new DecisionSubject.AnAnswer(new InjectedAnswer(found.evaluation(), arguments),
                found.steps());
    }

    /**
     * The number {@code e} takes of one value, or null where it takes none or no answer is held
     * where it is read.
     *
     * <p>Asked of every number a comparison names, so a body with no answer in it is not asked
     * what an operation takes of one. Which calls take a number of a value is
     * {@link NumericMeasures#takenIn}'s answer, the one the input's numbers are read by, so a
     * count of a list is one wherever the list stands.
     */
    NumericMeasures.Measured measureWhereAnAnswerMayBeHeld(Core e, InputReads at) {
        return at.mayHoldAnAnswer() ? NumericMeasures.takenIn(e, symbols,
                each -> at.folded(each, symbols, newtypes)) : null;
    }

    /**
     * The number {@code measured} takes of what a dependency answered, or null where the value it
     * is taken of is no answer. What this adds to the measure is only whose value it is taken of.
     *
     * <p>A number that does not turn on the order of the elements is the number of the answer
     * whose every element the value holds, each as often, as the input's is of the container
     * ({@code inputs.InputNumber}): what {@code List.reverse} answered of a list adds up to what the
     * list does.
     */
    DecisionAtom.TakenOfAnAnswer takenOfAnAnswer(NumericMeasures.Measured measured,
                                                 InputReads at) {
        DecisionSubject.AnAnswer answer = anAnswer(measured.of(), at);
        if (answer == null && measured.takenAs().theSameInEveryOrder()) {
            answer = anAnswerWhoseEveryElementIsHeldBy(measured.of(), at);
        }
        if (answer == null) {
            return null;
        }
        return new DecisionAtom.TakenOfAnAnswer(measured.operation(), measured.arguments(),
                answer, Core.withoutStanding(measured.of()).type());
    }

    /**
     * {@code truth} coming out {@code holding} as the truth of a subject a row controls, or null
     * where it is the truth of none.
     *
     * <p>Through what {@link InputTruth#asked} reads through — a {@code let}, a name, a denial — and
     * so the one way through them for a truth here as for a truth of a position. Read without it,
     * {@code Bool.not(known(name))} was no column, while the reading of the input, which looks
     * through the denial, found {@code known(name)} under it and handed it over: a condition both
     * readings let go.
     */
    DecidedCondition.Stood truthOf(Core truth, boolean holding, InputReads reads) {
        InputTruth.Asked asked = InputTruth.asked(truth, holding, reads, symbols, newtypes);
        DecisionSubject subject = of(asked.value(), asked.reads());
        return subject == null ? null : new DecidedCondition.Stood(
                new DecisionCondition.ATruth(subject), asked.holding());
    }

    /**
     * Whether {@code e} is a {@code Bool} whose truth, read as {@link #truthOf} reads it, is that of
     * what a dependency answered.
     *
     * <p>Only a truth. An answer that is a value inside a condition — compared, or handed to an
     * operation — is not what the condition decides.
     */
    boolean isTheTruthOfAnAnswer(Core e, InputReads reads) {
        DecidedCondition.Stood truth = Core.withoutStanding(e).type() == Type.Prim.BOOL
                ? truthOf(e, true, reads) : null;
        return truth != null && truth.condition().of() instanceof DecisionSubject.AnAnswer;
    }

    /**
     * What {@code e} asks the dependency about.
     *
     * <p>Something a row controls, or a number the model settles or works out of what a row writes.
     * The second is asked of the same walk the arithmetic folds a call with, so an expression this
     * compiler works out to a number is the number it works out to — the question a body asks by
     * writing it is the question it asks by writing the answer. Anything else is a value the model
     * works out of others, each of which is asked the same ({@link DecisionArgument.WorkedOut}).
     */
    private DecisionArgument argumentOf(Core e, InputReads at) {
        return argumentOf(e, at, new Met(new HashMap<>(), Map.of()));
    }

    /**
     * What was met on the way to a value an argument is made of.
     *
     * @param names what each name read so far stands for, so that one is read once — null as long
     *              as it is being read: a name that comes round to itself is told by where it stands
     * @param bound the names an expression on the way here binds for its own parts, as which of
     *              them each is: such a name is no value of the place the argument is read at, and
     *              two expressions that differ in what they call theirs are one
     */
    private record Met(Map<NameMet, DecisionArgument> names,
                       Map<BindingId, WhatWorksItOut.BoundInside> bound) {

        /** The same, for the parts of {@code e}. */
        Met inside(Core e) {
            Set<BindingId> made = new LinkedHashSet<>();
            Core.binderOf(e, made);
            if (made.isEmpty()) {
                return this;
            }
            Map<BindingId, WhatWorksItOut.BoundInside> inside = new HashMap<>(bound);
            made.forEach(each ->
                    inside.put(each, new WhatWorksItOut.BoundInside(inside.size())));
            return new Met(names, inside);
        }
    }

    private DecisionArgument argumentOf(Core standing, InputReads at, Met met) {
        // Beside a newtype, what holds the value may hold one of another wrapping the same.
        if (standing instanceof Core.Widen(Core value, var _) && newtypes.wraps(value.type())) {
            return new DecisionArgument.WorkedOut(value.type().toString(),
                    new WhatWorksItOut.StandingAs(value.type()),
                    List.of(argumentOf(value, at, met)));
        }
        Core e = Core.withoutStanding(standing);
        if (e instanceof Core.Read name && met.bound().get(name.binding())
                instanceof WhatWorksItOut.BoundInside own) {
            return new DecisionArgument.WorkedOut(name.name(), own, List.of());
        }
        DecisionSubject stands = of(e, at);
        if (stands != null) {
            return new DecisionArgument.OfASubject(stands);
        }
        if (AffineForms.outcome(e, at, ofTheNumbersOfTheInput())
                instanceof AffineForms.Outcome.Composed<NumericTerm, InputReads>(var form)) {
            return new DecisionArgument.OfNumbers(form);
        }
        Denotation taken = at.taken(e, symbols, newtypes);
        if (taken != null) {
            return argumentOf(taken.value(), taken.at(), met);
        }
        return switch (e) {
            case Core.Read name -> named(name, at, met);
            case Core.LetIn let -> argumentOf(let.body(), at.and(let.binder(), let.value()), met);
            // A newtype made of one value is that value wearing a name.
            case Core.Construct construct when newtypes.of(construct.typeName().key())
                    && construct.values().size() == 1 ->
                    argumentOf(construct.values().getFirst().value(), at, met);
            default -> {
                Denotation here = new Denotation(e, at);
                HowAValueIsMade.Of made = here.made(symbols, newtypes);
                List<Core> parts = new ArrayList<>();
                if (made == null) {
                    Core.forEachChild(e, parts::add);
                } else {
                    parts.addAll(made.parts());
                }
                Met inside = met.inside(e);
                yield new DecisionArgument.WorkedOut(what(e), made == null ? whatMakes(here)
                        : new WhatWorksItOut.AnyValue(made.how()),
                        parts.stream().map(part -> argumentOf(part, at, inside)).toList());
            }
        };
    }

    /** What {@code name} stands for: what it was given where it is read through, and where it is one
     *  of several that one beside all it may be, as the values or as what holds them. */
    private DecisionArgument named(Core.Read name, InputReads at, Met met) {
        NameMet here = at.met(name.binding());
        if (met.names().containsKey(here)) {
            DecisionArgument known = met.names().get(here);
            return known != null ? known : oneOf(name.name(), name, List.of(), met);
        }
        met.names().put(here, null);
        DecisionArgument made = switch (at.meaningOf(name, symbols, newtypes)) {
            case ReadMeaning.Through(Denotation denotes) ->
                    argumentOf(denotes.value(), denotes.at(), met);
            case ReadMeaning.OneOf one -> oneOf("one of ", name, one.valuesWhere(kept), met);
            case ReadMeaning.Position _, ReadMeaning.Element _, ReadMeaning.NoneHeld _,
                 ReadMeaning.MoreThanAreWrittenOut _, ReadMeaning.Unknown _ ->
                    oneOf(name.name(), name, at.containersTheElementCameFrom(name), met);
        };
        met.names().put(here, made);
        return made;
    }

    private DecisionArgument oneOf(String word, Core.Read name, List<Denotation> of, Met met) {
        return new DecisionArgument.WorkedOut(word, new WhatWorksItOut.OneOfThem(name.binding()),
                of.stream().map(each -> argumentOf(each.value(), each.at(), met)).toList());
    }

    /** What works {@code made} out of its parts, where no reader of a value tells it by how it is
     *  made ({@link Denotation#made}). */
    private static WhatWorksItOut whatMakes(Denotation made) {
        return switch (Core.withoutStanding(made.value())) {
            case Core.If _ -> new WhatWorksItOut.ByATruth();
            case Core.Match match -> new WhatWorksItOut.ByItsCase(match.cases().stream()
                    .map(arm -> Optional.ofNullable(arm.pattern())
                            .map(Core.ResolvedPattern::selectors)).toList());
            case Core.IfConstructed attempt -> new WhatWorksItOut.ByWhatRefusesIt(
                    attempt.els().stream().map(Core.ElseArm::clause).toList());
            case Core.Block block -> new WhatWorksItOut.AFunctionOf(block.paramTypes());
            case Core.Call call -> new WhatWorksItOut.OneEvaluation(
                    ModelOccurrence.statedAt(call.occurrence()), made.readOn());
            case Core.PreservedCall call -> new WhatWorksItOut.OneEvaluation(
                    ModelOccurrence.statedAt(call.occurrence()), made.readOn());
            default -> new WhatWorksItOut.OneEvaluation(Optional.empty(), made.readOn());
        };
    }

    /** What kind of expression {@code e} is, or which operation it applies, as a word. */
    private static String what(Core standing) {
        Core e = Core.withoutStanding(standing);
        return switch (e) {
            case Core.Str written -> CstLexer.literalOf(written.value());
            case Core.Bool written -> Boolean.toString(written.value());
            case Core.Temporal written -> written.text();
            case Core.UnitValue unit -> unit.data().name();
            case Core.Construct built -> built.typeName().name();
            case Core.Call call -> call.fn().rendered();
            case Core.PreservedCall call -> call.declared().operation().toString();
            case Core.Binary binary -> binary.op().toString();
            case Core.FieldAccess access -> "." + access.field();
            // The names read off a value, written as the accesses they stand for.
            case Core.FieldProjection run -> what(run.lastAccess());
            default -> e.getClass().getSimpleName();
        };
    }

    /**
     * The arithmetic over the numbers a row writes at one position, and nothing else.
     *
     * <p>The same walk a comparison is read with, asked for less: what a name denotes is the one
     * answer there is about a name, so a number reached through a binding is the number. Where it
     * meets anything the language does not settle, it stops and there is no number here.
     */
    private AffineForms.Reading<NumericTerm, InputReads> ofTheNumbersOfTheInput() {
        return new AffineForms.Reading<NumericTerm, InputReads>() {

            @Override
            public Symbols symbols() {
                return symbols;
            }

            @Override
            public DeclarationAccess declarations() {
                return declarations;
            }

            @Override
            public LinearForm<NumericTerm> leafOf(Core node, InputReads at) {
                NumericTerm.ValueOf number = of(node, at) instanceof DecisionSubject subject
                        ? WhatARowAsks.writtenAt(subject) : null;
                return number == null ? null : LinearForm.atom(number);
            }

            @Override
            public InputReads inside(Core.LetIn li, InputReads at) {
                return at.and(li.binder(), li.value());
            }

            @Override
            public ValueStanding.ReadThrough<InputReads> readThrough(Core.Read read, InputReads at) {
                return NameAnswers.denoting(read, at, symbols, newtypes);
            }

            @Override
            public List<ValueStanding.ReadThrough<InputReads>> alternativesOf(Core.Read read,
                                                                           InputReads at) {
                return NameAnswers.alternativesOf(read, at, symbols, newtypes, kept);
            }

            @Override
            public ValueStanding.ReadThrough<InputReads> taken(Core node, InputReads at) {
                return NameAnswers.taken(node, at, symbols, newtypes);
            }

            @Override
            public LinearForm<Core> takenAsAForm(Core node, InputReads at) {
                return NameAnswers.takenAsAForm(node, at);
            }

            @Override
            public boolean readsThrough(Core.FieldAccess fa, InputReads at) {
                // A field of something is a place and not a number this settles. What the input's
                // own places are is the question above this one, asked first.
                return false;
            }
        };
    }
}
