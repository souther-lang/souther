package souther.compiler.query;

import souther.compiler.check.BoundaryOutput;
import souther.compiler.check.FakeTables;
import souther.compiler.examples.ExampleProvisioning;
import souther.compiler.examples.ExampleStatements;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.partition.AnAnswerComposed;
import souther.compiler.partition.AnswerDemand;
import souther.compiler.partition.AnswersDemanded;
import souther.compiler.partition.AnswersStoodIn;
import souther.compiler.partition.CompositionAccount;
import souther.compiler.partition.DemandGap;
import souther.compiler.partition.EveryWayOfChoosing;
import souther.compiler.partition.FixtureTemplate;
import souther.compiler.partition.Generator;
import souther.compiler.partition.LookingForARow;
import souther.compiler.partition.MeasuredInput;
import souther.compiler.meaning.AnswersOfADependency;
import souther.compiler.meaning.InjectedAnswer;
import souther.compiler.partition.StandInAttempt;
import souther.compiler.partition.StoodInAnswer;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * What a row takes to stand a behavior's dependencies in for one way through its body.
 *
 * <p>Every dependency the behavior requires, and not only the ones the way turns on. A row that
 * answers what the way asks and leaves a clock unanswered is a row nothing applies, so the two are
 * composed together — the first against what the way demands, the rest against what their own
 * answer type leaves.
 *
 * <p><b>One value per dependency, which is what a row writes as a {@code with}.</b> A way that
 * needs one to answer differently at different calls needs a table, and a table is written once for
 * a module — it belongs to the environment several rows share rather than to a row. Nothing here
 * composes one.
 *
 * <p><b>What the module already states is that environment, and a row is composed inside it.</b> A
 * dependency the module writes a {@code fake} for is answered by that table, and the row writes at
 * it only what it has to say of its own — which is where the way turns on what the dependency
 * answers and a value serving every call composes. So a way that wants a table is a way this
 * compiler has a row for wherever the module states one, and a way that wants nothing of a
 * dependency the module answers leaves it answered rather than writing over it: a row of a module
 * runs in the environment the module's written rows run in, or what a search certified is not what
 * an author pastes.
 *
 * <p>Whether the table answers what the way needs is the run's to settle and is not decided here.
 * Reading the table to find out would be a second answer to which of its rows answers a call, and
 * it would be a reading — which is the thing a trial exists because it may be wrong.
 *
 * <p><b>What could not be composed is an answer and never an absence.</b> A row short of a stand-in
 * its target requires is a row nothing applies, and one that wants a table no module states is one
 * this compiler does not write — both are said in the words a search comes back with, so that no
 * reader downstream has to work out what an empty list meant.
 */
final class AnswersForARule {

    private final RequiredDependencies requires;

    private final Map<ValueName.Behavior, AnswerSubjects> standing;

    private final FakeTables blocks;

    private final Map<ValueName.Behavior, List<Long>> mostValues;

    private final Function<BoundaryOutput, Generator.CandidateCheck> checking;

    /**
     * What composing an answer nothing is asked of came to, for each dependency that was.
     *
     * <p>Every search for a row at a point asks nothing of any dependency, and what is composed
     * then turns on the dependency alone: the numbers a row is put at reach a value only through a
     * statement about it. An answer that is asked something is composed each time it is asked for,
     * and so is one whose composing ran out as it built a value: that says how far this run got and
     * not what the dependency can answer.
     */
    private final Map<ValueName.Behavior, Composing> askedNothing = new ConcurrentHashMap<>();

    /**
     * One for the searches of one behavior, which between them compose an answer nothing is asked
     * of once.
     *
     * @param requires what the behavior has to stand in for, in the order it requires them
     * @param standing one subject per dependency a value can be composed for, and no entry for one
     *                 whose answer no position stands at. Handed in rather than made: where a
     *                 reading of a type is made is where every reading of a behavior's input is made
     * @param blocks   what the module's {@code fake} blocks declare, which is what says whether a
     *                 dependency is answered without the row writing anything
     * @param mostValues for each dependency, how many values each of its parameters takes at most,
     *                   -1 where nothing bounds them. What lets a table with no {@code _} row be
     *                   known to answer every call
     * @param checking what says whether a value can be built as what a dependency answers, which
     *                 every value composed here is put through
     */
    AnswersForARule(RequiredDependencies requires,
                    Map<ValueName.Behavior, AnswerSubjects> standing,
                    FakeTables blocks,
                    Map<ValueName.Behavior, List<Long>> mostValues,
                    Function<BoundaryOutput, Generator.CandidateCheck> checking) {
        this.requires = requires;
        this.standing = standing;
        this.blocks = blocks;
        this.mostValues = mostValues;
        this.checking = checking;
    }

    /**
     * The subject a value for the whole of what {@code dependency} answers is composed over, or
     * null where there is none: nothing stands in for it, or its answer is a union of cases and has
     * a subject for each.
     */
    MeasuredInput subjectOf(ValueName.Behavior dependency) {
        AnswerSubjects subjects = standing.get(dependency);
        return subjects == null || subjects.whole() == null ? null : subjects.whole().subject();
    }

    /**
     * Every way a row taking {@code demanded} could stand the dependencies in, or the one answer
     * saying nothing stands them in.
     *
     * <p>Several where a way leaves the case of a union answer open: each case a value composes for
     * is a row the way admits, and which of them reaches what is not something a reading of the way
     * says. They are searched with rather than chosen between, so what a search comes to about a
     * model does not follow from which of them was taken first.
     *
     * <p>The ways of the dependencies taken together, which is why this is a product. Two
     * dependencies each left open are answered by a row apiece, and a walk pairing them off would
     * search some of the rows a way admits and report about the model as though it had searched
     * them all.
     *
     * <p>A behavior requiring nothing has one way of answering nothing, which is what the product
     * of no lists is. Written as no way, a row of such a behavior would be a row nothing composes.
     *
     * <p>Each made as it is asked for, so a caller held to a figure asks whether it may spend on
     * one more before it asks for it.
     *
     * <p>These are the ways there are only where {@code looking} is not told that a build ran out.
     * A value that was not built is in none of them, so a way that is short of one and a way there
     * never was are alike to whoever is handed the rest.
     */
    Iterable<StandInAttempt> of(AnswersDemanded demanded, LookingForARow looking) {
        return of(demanded, Map.of(), looking);
    }

    /**
     * The same, for a row that writes {@code pinned} at the numbers of the input a way's statement
     * about an answer names: what the answer has to be turns on them.
     */
    Iterable<StandInAttempt> of(AnswersDemanded demanded, Map<NumericTerm, ExactRatio> pinned,
                                LookingForARow looking) {
        Map<ValueName.Behavior, Map<AnswersOfADependency, List<AnswerDemand>>> asked = byDependency(
                demanded.byAnswers());
        List<List<Alternative>> apiece = new ArrayList<>();
        // What is known where no row of this comes of any of it, which is the evidence of the
        // dependencies decided so far. A demand one of them composed a value for is one something
        // composed a value for however the standing-in then ended, and reading it as a demand
        // nothing met would put this compiler's word on a value it has.
        Evidence withoutARow = Evidence.NOTHING;
        for (RequiredDependencies.Required each : requires.inOrder()) {
            StandingIn here = standingIn(each, asked.getOrDefault(each.dependency(), Map.of()),
                    pinned, looking);
            if (here instanceof StandingIn.None(var why, var evidence)) {
                return List.of(new StandInAttempt(new AnswersStoodIn.NothingComposed(why),
                        account(demanded, withoutARow.and(evidence))));
            }
            withoutARow = withoutARow.and(((StandingIn.Any) here).whereNoRowIsChosen());
            apiece.add(((StandingIn.Any) here).alternatives());
        }
        // Made a way at a time, as the caller asks for them: the ways are as many as the
        // dependencies' alternatives multiply, and a caller bounded by a figure takes only as many
        // as it can spend on ({@link EveryWayOfChoosing}).
        Iterable<List<Alternative>> ways = EveryWayOfChoosing.inTurn(apiece);
        return () -> new Iterator<>() {
            private final Iterator<List<Alternative>> next = ways.iterator();

            @Override
            public boolean hasNext() {
                return next.hasNext();
            }

            @Override
            public StandInAttempt next() {
                // What this row met, and not what was tried for it. A union answer is composed
                // case by case and a case that came to nothing is not what the row carries — read
                // as the row's shortfall, a row composed against everything the way asks would be
                // reported as short of it.
                List<StoodInAnswer> stood = new ArrayList<>();
                Evidence evidence = Evidence.NOTHING;
                for (Alternative each : next.next()) {
                    stood.add(each.stood());
                    evidence = evidence.and(each.evidence());
                }
                return new StandInAttempt(new AnswersStoodIn.Stood(stood, answering()),
                        account(demanded, evidence));
            }
        };
    }

    /**
     * The position an answer of each dependency is a value at, for the dependencies whose answer is
     * one value of one type. An answer that is a union of cases is no one position's value, so it
     * has none.
     */
    private Map<ValueName.Behavior, MeasuredInput> answering() {
        Map<ValueName.Behavior, MeasuredInput> out = new LinkedHashMap<>();
        for (RequiredDependencies.Required each : requires.inOrder()) {
            MeasuredInput subject = subjectOf(each.dependency());
            if (subject != null) {
                out.put(each.dependency(), subject);
            }
        }
        return out;
    }

    /**
     * One way of standing one dependency in, and the evidence about the demands that value left.
     *
     * <p>The evidence and not one half of it. Which demands a value met and what a stage said of
     * the ones it did not are answers about the same value, and the account reads them together —
     * so they travel as one thing rather than as two lists a caller pairs off. Handed over
     * separately, the two came from different places: what every case of a union could not do was
     * read beside what the one case the row carries met.
     */
    private record Alternative(StoodInAnswer stood, Evidence evidence) {}

    /**
     * What is known about the demands of one asking, from one value or from the absence of one.
     *
     * <p>Both halves at one scope, which is the whole of why this is a value. What a row is short
     * of is taken as what the way stated less what this met, with what a stage said kept for its
     * wording — and the two halves read together are an answer about one row only where they are
     * about one row.
     *
     * @param met  the demands a value was composed against
     * @param said what a stage had to say about demands no value here met, which may be nothing
     */
    private record Evidence(List<AnswerDemand> met, List<DemandGap> said) {

        static final Evidence NOTHING = new Evidence(List.of(), List.of());

        private Evidence {
            met = List.copyOf(met);
            said = List.copyOf(said);
        }

        /** One that met nothing, and says what a stage said of the asking it was. */
        static Evidence metNothing(List<DemandGap> said) {
            return new Evidence(List.of(), said);
        }

        /** The two together, which is what a row standing several dependencies in leaves. */
        Evidence and(Evidence more) {
            List<AnswerDemand> bothMet = new ArrayList<>(met);
            bothMet.addAll(more.met);
            List<DemandGap> bothSaid = new ArrayList<>(said);
            bothSaid.addAll(more.said);
            return new Evidence(bothMet, bothSaid);
        }
    }

    /**
     * What the answer side of the way came to, as one value beside whatever was stood in.
     *
     * <p><b>Every demand the way stated, and not the ones a walk reached.</b> The account is what
     * the row was not composed against, so it is the difference between what the way asks and what
     * the row met — taken here, where the whole of what the way asks is in hand. Accumulated as a
     * walk goes instead, a demand is lost wherever an asking ends early: the dependency whose
     * stand-in came to nothing is not asked about again, the ones after it are not asked at all,
     * and the conditions of every one of them are ones the reading took up, so the account of the
     * way over the input drops them too and nothing anywhere names them.
     *
     * <p>What a composer said of a demand is kept where it said something, since it says which
     * stage let the demand go and why; a demand nothing said anything about is what this adds.
     */
    private static CompositionAccount account(AnswersDemanded demanded, Evidence of) {
        List<DemandGap> gaps = new ArrayList<>(demanded.declined());
        // What was said of a demand this one did meet is another value's answer and not this
        // one's, which is what keeps the two halves of the evidence one value: a case that came to
        // nothing is not what the row carries, and neither is what that case could not do.
        of.said().stream().filter(gap -> !(gap instanceof DemandGap.Uncomposed(var about, var _)
                && of.met().contains(about))).forEach(gaps::add);
        for (AnswerDemand each : demanded.stated()) {
            if (!of.met().contains(each) && !named(of.said(), each)) {
                gaps.add(new DemandGap.Uncomposed(each,
                        new DemandGap.WhyNotComposed.NothingComposedAValueOfTheAnswer()));
            }
        }
        // One entry per demand nothing was composed against, however many times it was asked. A
        // union answer is composed for case by case and a demand none of them carries comes back
        // once per case, which is this reading's arithmetic rather than anything about the
        // condition.
        return new CompositionAccount(List.of(),
                gaps.isEmpty() ? List.of() : List.copyOf(new LinkedHashSet<>(gaps)),
                demanded.takenUp());
    }

    /** Whether one of these already says what became of {@code demand}. */
    private static boolean named(List<DemandGap> said, AnswerDemand demand) {
        return said.stream().anyMatch(gap -> gap instanceof DemandGap.Uncomposed(
                AnswerDemand of, var _) && of.equals(demand));
    }

    /**
     * What one dependency can be stood in with, or why nothing stands it in.
     *
     * <p>Alternatives and not one answer, for the reason {@link #of} is a product: a dependency
     * whose case a way leaves open has a value apiece and every one of them is a row.
     */
    private sealed interface StandingIn {

        /**
         * The ways it can be answered, each with the evidence its own value leaves, and the
         * evidence for a caller that ends with no row at all.
         *
         * <p>Two scopes because there are two questions, and each is answered at its own. What a
         * row carries is one of these alternatives and nothing about the others; what is known
         * where no row is composed is that some value of this dependency met what it met, whichever
         * alternative it was.
         */
        record Any(List<Alternative> alternatives, Evidence whereNoRowIsChosen)
                implements StandingIn {

            public Any {
                alternatives = List.copyOf(alternatives);
                if (alternatives.isEmpty()) {
                    throw new IllegalArgumentException(
                            "a dependency something stands in for has a way of standing in");
                }
            }
        }

        /** Nothing does, in the words a search comes back with. */
        record None(Generator.UnresolvedCombination.Reason why, Evidence evidence)
                implements StandingIn {}
    }

    /**
     * What one dependency is stood in with.
     *
     * <p>A dependency the way asks nothing of is left to the module where the module answers it,
     * and answered with a value of the row's own where nothing else does: what such a row needs is
     * something to run against, and where the module already says what that is, saying it again on
     * the row puts this row somewhere none of the module's own rows are.
     *
     * <p>A dependency the way does ask something of is answered by the row wherever one value
     * serves every asking, that being the one thing that certainly meets what the way asks. Where
     * no such value composes, the module's table stands where it states one — the way may be one
     * the module was written for — and what the run reaches decides whether it was.
     */
    private StandingIn standingIn(RequiredDependencies.Required required,
                                  Map<AnswersOfADependency, List<AnswerDemand>> asked,
                                  Map<NumericTerm, ExactRatio> pinned,
                                  LookingForARow looking) {
        if (asked.isEmpty() && stated(required.dependency())) {
            return byTheModule(required, Evidence.NOTHING);
        }
        // A row writes one value for a dependency, which answers every call of it, so what every
        // asking wants is asked of that one value together. Which askings are which is
        // InjectedAnswer's and stays in the account; it is no reason to compose a value apiece and
        // look for one they share, since two askings with a value each may have none in common
        // and still have a value that meets both. A way that asks nothing wants any one value.
        LookingForARow.Mark from = looking.from();
        if (asked.keySet().stream().flatMap(each -> each.answers().stream()).distinct()
                .count() != 1) {
            List<AnswerDemand> every = new ArrayList<>();
            asked.values().forEach(every::addAll);
            Composing together = composed(required, every, pinned, looking);
            if (!together.values().isEmpty()) {
                List<Alternative> alternatives = new ArrayList<>();
                List<AnswerDemand> met = new ArrayList<>();
                for (Candidate each : together.values()) {
                    alternatives.add(new Alternative(
                            new StoodInAnswer.OnTheRow(required.dependency(), each.value()),
                            new Evidence(each.met(), each.said())));
                    met.addAll(each.met());
                }
                return new StandingIn.Any(alternatives,
                        new Evidence(met, together.written()));
            }
            if (asked.isEmpty()) {
                // No two calls are asked to answer apart, so a table is not what is missing: this
                // composed no value of the answer.
                return none(from, Generator.UnresolvedCombination.Reason
                        .NOTHING_STANDS_IN_FOR_A_DEPENDENCY, Evidence.metNothing(together.written()));
            }
        }
        Map<AnswersOfADependency, List<Candidate>> values = new LinkedHashMap<>();
        List<DemandGap> said = new ArrayList<>();
        List<AnswerDemand> metBySomething = new ArrayList<>();
        // What relates two answers was asked above of the one value standing for both, and none
        // met it: it is met only where the two answer apart. So a value is composed here for what
        // is asked of one answer, and where something relates two no value serves every asking.
        boolean relatesTwo = false;
        for (Map.Entry<AnswersOfADependency, List<AnswerDemand>> each : asked.entrySet()) {
            if (each.getKey().answers().size() > 1) {
                relatesTwo = true;
                continue;
            }
            Composing composed = composed(required, each.getValue(), pinned, looking);
            said.addAll(composed.written());
            composed.values().forEach(candidate -> metBySomething.addAll(candidate.met()));
            if (composed.values().isEmpty()) {
                // The row leans on the table the module states, which is a row that runs and not
                // a row composed against what the way asks. Nothing of this dependency is met by
                // it — not the asking that came to nothing, not the askings a value was composed
                // for and the row does not write, and not the ones after this one, which are not
                // asked at all. Which demands those are is the account's to say, and it says it of
                // what the way stated rather than of what this loop reached.
                Evidence evidence = new Evidence(metBySomething, said);
                return stated(required.dependency()) ? byTheModule(required, evidence)
                        : none(from, Generator.UnresolvedCombination.Reason
                                .NOTHING_STANDS_IN_FOR_A_DEPENDENCY, evidence);
            }
            values.put(each.getKey(), composed.values());
        }
        List<Candidate> serving = relatesTwo ? List.of() : servingEveryAsking(values);
        if (!serving.isEmpty()) {
            List<Alternative> alternatives = new ArrayList<>();
            for (Candidate each : serving) {
                alternatives.add(new Alternative(
                        new StoodInAnswer.OnTheRow(required.dependency(), each.value()),
                        new Evidence(each.met(), each.said())));
            }
            // And where no row comes of the standing-in at all, what some value of this dependency
            // met is still met: the demands under it were composed for, whatever then ended the
            // rest. Read as the row's own, it would answer for a value the row does not carry.
            return new StandingIn.Any(alternatives, new Evidence(metBySomething, said));
        }
        // The way wants the dependency to answer differently at different calls, which wants a
        // table — written once for a module and part of the environment several rows share rather
        // than part of a row. Nothing here composes one, so the row leans on the one the module
        // states, and where the module states none there is nothing for this way to be tried with.
        //
        // Said of every demand of every asking, because that is what such a row does not meet: the
        // values that were composed answer one asking apiece and the row writes none of them.
        List<DemandGap> everyAsking = new ArrayList<>(said);
        asked.values().forEach(demands -> demands.forEach(demand ->
                everyAsking.add(new DemandGap.Uncomposed(demand,
                        new DemandGap.WhyNotComposed.OneValueAnswersEveryCall()))));
        Evidence wanting = new Evidence(metBySomething, everyAsking);
        return stated(required.dependency()) ? byTheModule(required, wanting)
                : none(from, Generator.UnresolvedCombination.Reason.A_TABLE_IS_WHAT_THIS_NEEDS,
                        wanting);
    }

    /**
     * Whether the module answers {@code dependency} for whatever a row asks of it.
     *
     * <p>Both halves, and the second is not a reading of what this way needs. A table the module
     * states with no {@code _} row answers the calls its rows state and refuses the rest, and a row
     * leaning on it is a row that fails where it is pasted the moment it asks about anything else —
     * which is a call only running the row finds, and which the surfaces that offer a row without
     * running it would never find at all.
     *
     * <p>So what is asked here is of the table alone: can it refuse a call. A way whose calls a
     * partial table happens to answer is a row this compiler then does not offer, which is a row
     * lost rather than a row wrong — and the answer for such a way is the one it had before, that a
     * table is what it needs and this compiler writes none.
     */
    private boolean stated(ValueName.Behavior dependency) {
        // A dependency nobody counted is one nothing bounds.
        List<Long> most = mostValues.get(dependency);
        return ExampleProvisioning.standingIn(List.of(), dependency, blocks)
                instanceof ExampleProvisioning.Standin.InTheModule(var table)
                && ExampleStatements.answersEveryCall(table.read(),
                        most == null ? List.of(-1L) : most);
    }

    /**
     * A row that leans on the table the module states.
     *
     * <p>The row meets nothing the way asks of the dependency, since what it writes for it is
     * nothing: a value this composed for one asking is a value that row does not carry. What is
     * known where no row comes of the standing-in at all is the other question and keeps what was
     * composed, which is why the two are handed over apart.
     */
    private static StandingIn byTheModule(RequiredDependencies.Required required,
                                          Evidence evidence) {
        return new StandingIn.Any(List.of(new Alternative(
                new StoodInAnswer.InTheModule(required.dependency()),
                Evidence.metNothing(evidence.said()))), evidence);
    }

    /** Nothing stands in, which {@code why} says where every value looked for {@code from} there on
     *  was built or refused. Where building one ran out, that one may be what stands in. */
    private static StandingIn none(LookingForARow.Mark from,
                                   Generator.UnresolvedCombination.Reason why,
                                   Evidence evidence) {
        return new StandingIn.None(from.leftAt().aBuildRanOut()
                ? Generator.UnresolvedCombination.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED : why,
                evidence);
    }

    /**
     * Every value that serves every asking, which is what the askings have in common.
     *
     * <p>Asked of what the row would write, which is what a {@code with} is. It is not a question
     * about which askings are one — that is {@link InjectedAnswer}'s and was settled where the body
     * was read — but about whether one value answers the askings a row makes.
     *
     * <p>An intersection and not a comparison of two, because an asking may leave several values
     * open: two askings that leave the cases of a union open leave the cases they share, and a walk
     * taking one apiece and comparing them would find two askings with a value in common to have
     * none.
     *
     * <p>What tells two candidates apart is {@link Candidate#writes}, which is what a row writes
     * for the value. Each asking composes its own value, so two answers to one asking are alike in
     * what a row would write and need not be alike in how they were made.
     *
     * @param values the values composed for each asking, of which there is at least one
     */
    private static List<Candidate> servingEveryAsking(
            Map<AnswersOfADependency, List<Candidate>> values) {
        Map<WhatARowWrites, Candidate> serving = null;
        for (List<Candidate> each : values.values()) {
            Map<WhatARowWrites, Candidate> here = new LinkedHashMap<>();
            each.forEach(candidate -> here.putIfAbsent(candidate.writes(), candidate));
            if (serving == null) {
                serving = here;
            } else {
                serving.keySet().retainAll(here.keySet());
                // What the one value was not composed against, over every asking it serves. The
                // row writes one line for all of them, so a demand of any asking that nothing was
                // composed against is a demand that line does not meet.
                serving.replaceAll((writes, candidate) -> candidate.and(here.get(writes)));
            }
        }
        return List.copyOf(serving.values());
    }

    /**
     * Every value of the dependency's answer meeting {@code demands}, each with what it was not
     * composed against, and what the composers wrote down beside them.
     *
     * <p>The first is the row's and the second is for a caller that has no row. A value composed
     * for one case of a union carries what that value was short of; a case that came to nothing is
     * not what the row carries and its answers are read only where no case gave one.
     */
    private Composing composed(RequiredDependencies.Required required,
                               List<AnswerDemand> demands,
                               Map<NumericTerm, ExactRatio> pinned,
                               LookingForARow looking) {
        Generator.CandidateCheck check = checking.apply(required.signature().out());
        if (!demands.isEmpty()) {
            return composing(required, demands, pinned, check, looking);
        }
        Composing had = askedNothing.get(required.dependency());
        if (had != null) {
            return had;
        }
        LookingForARow.Mark from = looking.from();
        Composing made = composing(required, demands, pinned, check, looking);
        if (from.leftAt().aBuildRanOut()) {
            return made;
        }
        Composing kept = askedNothing.putIfAbsent(required.dependency(), made);
        return kept == null ? made : kept;
    }

    /** {@link #composed}, worked out. */
    private Composing composing(RequiredDependencies.Required required,
                                List<AnswerDemand> demands,
                                Map<NumericTerm, ExactRatio> pinned,
                                Generator.CandidateCheck check,
                                LookingForARow looking) {
        Generator.CandidateCheck noting = check.noting(looking::aBuildRanOut);
        AnswerSubjects subjects = standing.get(required.dependency());
        List<AnswerSubjects.Feasible> over = subjects == null ? List.of()
                : subjects.against(demands);
        List<Candidate> out = new ArrayList<>();
        List<DemandGap> written = new ArrayList<>();
        for (AnswerSubjects.Feasible each : over) {
            AnAnswerComposed.Attempt attempt =
                    AnAnswerComposed.of(each.standing().subject(),
                            each.standing().statements(), pinned, each.demands(), noting);
            written.addAll(attempt.unaccounted());
            if (attempt.outcome() instanceof AnAnswerComposed.Outcome.Composed(var value)) {
                // This value's own evidence, and never the asking's: what another case could not
                // put under a value of its own is nothing about the value this is.
                out.add(new Candidate(each.caseOfTheAnswer(), value,
                        met(demands, attempt.unaccounted()), attempt.unaccounted()));
            }
        }
        return new Composing(out, written);
    }

    /**
     * What a composed value meets of the asking, which is what was asked less what the composing
     * says it could not put under the value.
     *
     * <p>Asked of the asking and not of what was handed to the composer. Choosing the case of a
     * union answers the demand that named it and that demand does not travel on
     * ({@link AnswerSubjects#against}), so a value read as meeting only what it was handed would
     * be read as short of the case it is a value of.
     */
    private static List<AnswerDemand> met(List<AnswerDemand> demands, List<DemandGap> unaccounted) {
        List<AnswerDemand> out = new ArrayList<>();
        for (AnswerDemand each : demands) {
            if (!named(unaccounted, each)) {
                out.add(each);
            }
        }
        return out;
    }

    /**
     * The values composed for one asking, and what nothing was composed against where none was.
     *
     * <p>Two things and not one list, because they answer to two readers. What a value was composed
     * without travels with that value ({@link Candidate}), since it is that row's; what is here is
     * for the case there is no row of this compiler's to carry it, where the account belongs to
     * whatever the row leans on instead.
     */
    private record Composing(List<Candidate> values, List<DemandGap> written) {

        private Composing {
            values = List.copyOf(values);
            written = List.copyOf(written);
        }
    }

    /**
     * One value a row could stand a dependency in with.
     *
     * <p>Two of these are one value where {@link #writes} says so, which is asked of the candidate
     * rather than left to what the two happen to be made of.
     *
     * @param caseOfTheAnswer which case of a union this is a value of, or null where the answer is
     *                        not a union
     */
    private record Candidate(TypeSymbol caseOfTheAnswer, FixtureTemplate value,
                             List<AnswerDemand> met, List<DemandGap> said) {

        private Candidate {
            met = List.copyOf(met);
            said = List.copyOf(said);
        }

        /** This value, with what it met and did not meet of another asking it serves too. */
        Candidate and(Candidate serving) {
            if (serving == null) {
                return this;
            }
            List<AnswerDemand> bothMet = new ArrayList<>(met);
            bothMet.addAll(serving.met);
            List<DemandGap> bothSaid = new ArrayList<>(said);
            bothSaid.addAll(serving.said);
            return new Candidate(caseOfTheAnswer, value, bothMet, bothSaid);
        }

        /**
         * What tells this candidate from another where the question is whether one value answers
         * every asking a row makes.
         *
         * <p>What a row writes, which is the answer {@link RowKey} gives to the same question about
         * a whole row. A {@code with} is a line of source and two askings are served by one value
         * when the row writes one line for both of them, so that is what is compared — the case
         * beside it, which is the fact a candidate carries that the line is of.
         *
         * <p><b>And not the value as it is made.</b> A {@link FixtureTemplate} holds the tree a
         * decoder builds as well as the text, and a name inside that tree carries which reference
         * of a declaration the run composed — a number minted to tell two occurrences apart
         * ({@link souther.compiler.types.FixtureReferenceOrigin}). Compared as it is made, two
         * askings answered by one value would be two the moment the value is a name, because each
         * asking composed its own occurrence of it.
         */
        WhatARowWrites writes() {
            return new WhatARowWrites(caseOfTheAnswer, value.text());
        }
    }

    /** One value as a row writes it, which is what two askings have in common or do not. */
    private record WhatARowWrites(TypeSymbol caseOfTheAnswer, String written) {}

    /** The askings of each dependency, in the order they were first asked about. */
    private static Map<ValueName.Behavior, Map<AnswersOfADependency, List<AnswerDemand>>> byDependency(
            Map<AnswersOfADependency, List<AnswerDemand>> byAnswers) {
        Map<ValueName.Behavior, Map<AnswersOfADependency, List<AnswerDemand>>> out =
                new LinkedHashMap<>();
        byAnswers.forEach((answers, demands) -> out
                .computeIfAbsent(answers.dependency(), _ -> new LinkedHashMap<>())
                .put(answers, demands));
        return out;
    }
}
