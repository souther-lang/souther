package souther.compiler.inputs;

import souther.compiler.check.Carrier;
import souther.compiler.check.DatePartsLeft;
import souther.compiler.check.DefaultBoundOperationFacts;
import souther.compiler.check.NumberAt;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.ConstraintState;
import souther.compiler.check.HeldClass;
import souther.compiler.check.Emptiness;
import souther.compiler.check.FieldDomains;
import souther.compiler.check.PartId;
import souther.compiler.check.RuleKey;
import souther.compiler.check.DateRules;
import souther.compiler.collect.RecentAnswers;
import souther.compiler.check.RuleRef;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.Spelling;
import souther.compiler.numeric.AffineConstraint;
import souther.compiler.numeric.CanonicalOrder;
import souther.compiler.numeric.ClosedStates;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.CountDomain;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactCut;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.NumberSpace;
import souther.compiler.numeric.LaterNumbersEliminated;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.regex.Language;
import souther.compiler.regex.StringsHeldAsWritten;
import souther.compiler.values.AdmissibleSet;
import souther.compiler.semantics.Accumulation;
import souther.compiler.semantics.Arithmetic;
import souther.compiler.semantics.TakenAs;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;
import souther.compiler.values.ValueSet;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.RandomAccess;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The one reading of a behavior's input, asked about a quantity over several of its positions.
 *
 * <p>What {@link Quantities} says, made. The declarations reaching this input are read under what a
 * question assumes stands ({@link StructuralContext}) — which values turned out to be which cases,
 * and which containers hold something — because a reading opened at a case says what it says of the
 * rows that are that case and of no others. A question with several positions in it, and the same
 * question with some of them settled, are answered from the same reading of the same context.
 *
 * <p>Read once per context and kept, which is a memo and not a second answer: what the rules leave
 * under a context is a function of this value and that context, so the table may be dropped without
 * changing anything this says.
 */
final class ReadQuantities implements Quantities {

    /** Every value whose rules reach this input, with the condition each reading holds under. */
    private final Map<TermPath, OpenedRules> byRoot;
    /** Every sum this input holds, and what became of each of its cases. What the choice between
     *  alternatives is folded over. */
    private final List<CasesRead> cases;
    /**
     * The world a declaration reached from here is read in: where the rules come from, how far one
     * is read, and what has already been made of it.
     *
     * <p>Held rather than asked for per question, and held as the three together. The reading of an
     * input is what a caller has; a question asked of the declarations afterwards under another
     * budget is a second reading of them, and one asked without what the reading of this input was
     * handed reads again what that reading already made ({@link RuleReadingContext}).
     */
    private final RuleReadingContext ruleReading;
    /** What the behavior takes, which is what a path of this input starts at. */
    private final Roots roots;
    /** Every position that was read, by where it sits. What one of them was read to hold is what
     *  its own term runs between, and the reading that relates positions has a name for some of
     *  those terms and not for others. */
    private final Map<TermPath, Position> byPath;
    /** The totals of this input's containers, as the input names them: what a total the rules
     *  speak of is called here ({@link #totalCalled}), and what a total of a form of each
     *  element's places comes to ({@link #withWhatItAddsUp}). */
    private final TotalsOfTheInput totals;
    /**
     * What stands where a path names, as the reading that made this has it.
     *
     * <p>Beside {@link #byPath} and not the same question. That one answers whether this reading
     * measured a position, which is what a term's own bounds are read off; this one answers what a
     * path stands at whether or not the reading stopped above it, which is what an order follows
     * from. Answered here off the positions alone, a rule naming a field every case of a sum
     * spreads would be told nothing stands where the language reads a value.
     *
     * <p>The resolution and not the walk. What is handed over is one question already answered, so
     * nothing here can reach the rest of the reading or ask it something else.
     */
    private final java.util.function.Function<TermPath, Type> typeAt;
    /**
     * What each term has been fixed at, as the least and the greatest of the values fixed there.
     *
     * <p>A pair and not a value, because what a caller settles has to accumulate the same way
     * whichever order it arrives in. Fixing one position twice is fixing it at nothing, and holding
     * the last value to arrive — or the first — would make which of the two a proof names depend on
     * the order the question was asked in. Where a term has been fixed once the two are the same.
     */
    private final Map<NumericTerm, Fixed> fixed;
    /**
     * What a caller has taken in about this input beyond what the declarations say.
     *
     * <p>Reached only through {@link SearchRegion}, which is what keeps a reading of the
     * declarations from acquiring one. Kept as what was said and not as what it came to: taking in
     * accumulates, and what the whole of it leaves is worked out where everything else is.
     */
    private final TakenIn assumed;
    /**
     * The forms among {@link #assumed} that are two positions on an order that counts nothing held
     * against each other, each as the two.
     *
     * <p>Read off a form where it is taken in and carried from then on. What it is read back for is
     * where one of the two stands, which a search asks at every value it tries, and every value it
     * tries is a fixing that makes a reading of its own — read off the list there, each candidate
     * would ask the orders of every form taken in again.
     */
    private final List<HeldAgainst> heldAgainst;
    /**
     * What the ones taken in on an order leave each term, worked out from {@link #assumed} the
     * first time anybody asks.
     *
     * <p>A projection of the list beside it and not a second place to put one. Where a term runs is
     * asked once per term of every form a search reads, and that question is not memoised — walked
     * over the whole list each time, every condition on the way is visited for the sake of the rare
     * one that is a bound on an order. Derived from the list, it cannot say anything the list does
     * not: nothing adds to it, and meeting the ends is the same answer in any order they are met.
     *
     * <p>On demand and not when the value is made, because a value is made far more often than this
     * is asked: every fixing a search does builds one. Worked out eagerly, the walk that chooses a
     * value paid for this list at every candidate it tried. A fixing is part of the answer only
     * where one of two positions held against each other stands at a place
     * ({@link #heldAgainst}), and each value holds its own fixings.
     *
     * <p>Whichever thread gets there first, and the rest read what it wrote. Two that raced would
     * work out the same map from the same list, so what is published is a value and never a
     * half-built one.
     */
    private volatile Map<NumericTerm, NumericDomain.Bounds> orderedBounds;
    /**
     * Why nothing is left, worked out the first time anybody asks; null until then.
     *
     * <p>A function of this value and of nothing else, which is why it can be kept here: what is
     * fixed and what is taken in do not change once the value is made, and a refinement is another
     * value with nothing kept. A search asks the region it is about to realise a level in and then
     * asks it again while choosing — the same question of the same value, and the walk over every
     * case and container is the expensive part of the answer. That nothing was proved is an answer
     * like any other and is kept the same way.
     *
     * <p>Whichever thread gets there first, as with {@link #orderedBounds}: two that raced work out
     * the same answer from the same value.
     */
    private volatile Optional<EmptyInput> emptiness;
    /**
     * Whether the readings {@link #emptiness} rests on all settled: the closures of the numbers
     * stopped moving and composed every bound, the pair of values and ranges decided what it was
     * asked, and no case was left unwalked. Worked out with it, and set before it, so that whoever
     * finds the one kept finds this.
     */
    private volatile boolean emptinessSettled;
    /**
     * Which cases what is fixed and taken in stands under, worked out the first time anybody asks;
     * null until then.
     *
     * <p>A function of this value alone, as {@link #emptiness} is, and asked by every question
     * about where a form runs: a search that narrows a region one relation at a time asks each
     * region it makes once for each number the relation names.
     */
    private volatile StructuralContext.Merge accumulated;
    /**
     * The terms {@link #accumulated} is worked out over, and what they were listed by
     * ({@link Listing}); null until anybody asks, where this reading was not handed them.
     *
     * <p>A reading made by fixing one more term or taking one more condition in lists what the one
     * it was made from lists and the terms it adds, so it is handed that listing with those added.
     * A search fixes one more term at each step of a path hundreds of terms long, and each step
     * putting all of them in order again compared every pair a sort compares.
     */
    private volatile Listing listing;
    /**
     * What the declarations leave under each context, before anything is fixed or taken in.
     *
     * <p>Shared with every reading made from this one by fixing or assuming something, because none
     * of that reaches it: which readings stand under a context and what they say together is a
     * question about the context and the declarations. A search makes a reading per candidate it
     * tries, and kept per reading this was worked out again for each of them.
     */
    private final Contexts contexts;
    /**
     * What has already been worked out, by the context it was worked out under: the declarations'
     * rules with what a caller took in said onto them.
     *
     * <p>A memo of {@link #constraints} and of nothing else. What the rules leave under a context is
     * a function of this value and that context — the same question asked twice has the same answer,
     * and nothing here is consulted to decide what the answer is. So this may be dropped without
     * changing what this reading says, and is here because a search asks the same context a great
     * many times: where a form runs, whether anything is left, and where the next form runs are
     * three questions under one context.
     *
     * <p>Kept by a reading with nothing fixed. A reading that fixes terms asks the one with what it
     * took in and nothing fixed ({@link #unfixed}), so that no candidate a search fixes can reach
     * what the others are answered from. The part no caller said anything to is {@link #contexts},
     * and is not kept twice.
     */
    private final Map<StructuralContext, ConstraintState<InputAtom>> answered =
            new ConcurrentHashMap<>();

    /**
     * This reading with what it took in and nothing fixed, once one was asked for; null until then,
     * and never asked of a reading that fixes nothing, which is that reading itself.
     *
     * <p>Handed on to every reading made from this one by fixing more terms, which took in the
     * same: what the conditions alone leave is worked out once for all of them, by a value holding
     * no fixing, whichever of them asked first. Two threads that raced make the same value.
     */
    private volatile ReadQuantities withNothingFixed;

    /** Made on the first narrowing asked of this reading as the base, and not for the readings
     *  made from it by a search, which are never one. */
    private volatile NarrowingsKept narrowingsKept;
    /** The same, of those rules with this value's fixings standing in them. Beside the one above
     *  and not in place of it: a form a caller takes in is spaced by what the declarations say,
     *  and not by what a fixing happened to settle. */
    private final Map<StructuralContext, ConstraintState<InputAtom>> withTheFixings =
            new ConcurrentHashMap<>();
    /** The run each term is shown to take whole here ({@link #wholeRunOf}), worked out once for
     *  the reading it is asked of: what it answers is this reading's alone, fixings included. */
    private final Map<NumericTerm, Optional<NumericDomain.Bounds>> wholeRuns =
            new ConcurrentHashMap<>();
    /** The same, of the runs shown whole but for the values held away from them
     *  ({@link #wholeRunBesidesItsHolesOf}). */
    private final Map<NumericTerm, Optional<NumericDomain.RunBesidesItsHoles>> runsBesidesHoles =
            new ConcurrentHashMap<>();
    /**
     * Where each form this reading has been asked about runs ({@link #projectionOf}), by the
     * question, worked out once for the reading it is asked of: fixings and what was taken in are
     * in the answer, so a refinement is another value with nothing kept.
     *
     * <p>Kept above the context the question is answered in and not under it. That context is a
     * function of this value and of the form's terms, so it adds nothing to the key, and a question
     * answered before is answered without working it out again — the region's face and the
     * declarations' ask the same forms of one reading over and over.
     *
     * <p>Not {@code computeIfAbsent}: working out a projection asks other questions of this
     * reading, which would update the map from inside its own update. Two threads that raced work
     * out the same answer from the same value.
     */
    private final Map<ProjectionAsked, NumericDomain.FormProjection> projections =
            new ConcurrentHashMap<>();

    /**
     * One question {@link #projectionOf} answers: everything its answer turns on besides this
     * value.
     *
     * <p>{@code alongside} as a set, because that is what the answer reads it as — each term is put
     * on the rules once, in the order the terms are written down, whatever order it arrived in.
     */
    private record ProjectionAsked(LinearForm<NumericTerm> form, boolean andTheDeclared,
                                   Set<NumericTerm> alongside) {}

    /**
     * The term this reading fixed one more of than the reading it was made from, with what that
     * one had worked out of its fixings — or null where it was not made that way.
     *
     * <p>Carried so that the rules with the fixings in them can be the ones that reading held with
     * the one term put on, rather than every fixing put on again ({@link #effectiveConstraints}).
     * What this reading answers is settled by what it was told and never by this.
     */
    private final OneMoreFixed oneMoreFixed;

    /**
     * The condition what this reading took in has one more of than another reading's, with the
     * rules that one had worked out — or null where what it took in was not made that way.
     *
     * <p>Carried through every fixing, since a fixing changes nothing taken in, so that the rules
     * this reading's conditions make can be the ones before with one condition put on
     * ({@link #constraints}). What this reading answers is settled by what it was told and never
     * by this.
     */
    private final OneMoreTaken oneMoreTaken;

    /**
     * {@code term} fixed at the end of the fixings of a reading that held {@code rulesBefore} and
     * {@code runsBefore} as its own {@link #withTheFixings} and {@link #whereEachTermRuns} — and not
     * that reading, which holds what it spends its answers out of and is no part of this one.
     */
    private record OneMoreFixed(
            NumericTerm term,
            Map<StructuralContext, ConstraintState<InputAtom>> rulesBefore,
            Map<NumericTerm, Optional<NumericDomain.Bounds>> runsBefore) {}

    /**
     * {@code taken} at the end of what a reading had taken in, which held {@code takenBefore} as its
     * own {@link #answered} — and not that reading.
     */
    private record OneMoreTaken(
            TakenIn.Taken taken,
            Map<StructuralContext, ConstraintState<InputAtom>> takenBefore) {}

    /**
     * Where each term this reading has been asked about runs, without what the declarations hold
     * it to besides ({@link #whereOneTermRuns}), and empty where nothing here bounds it.
     *
     * <p>Kept because a fixing is put on by where its term runs, and a reading made by fixing one
     * more term asks where each fixing of this one runs here — so every reading made from this one
     * asks the same of it.
     */
    private final Map<NumericTerm, Optional<NumericDomain.Bounds>> whereEachTermRuns =
            new ConcurrentHashMap<>();

    /**
     * One thing taken in about this input's values.
     *
     * <p>Two shapes, because the values a carrier holds are not always numbers. The arithmetic's is
     * a relation over a form of them; a position whose values do not count to numbers is ordered all
     * the same, and what a rule says about one of those is where on that order it lies. Held apart
     * here rather than converted, since a form is a sum and there is nothing to add.
     */
    private static final class TakenIn extends AbstractList<Assumed> implements RandomAccess {

        static final TakenIn NOTHING = new TakenIn(List.of(), Set.of());

        private final List<Taken> inOrder;
        private final Set<Member> members;

        private TakenIn(List<Taken> inOrder, Set<Member> members) {
            this.inOrder = inOrder;
            this.members = members;
        }

        /**
         * One thing taken in, with its terms in the one order ({@link NumericTerms.InOrder}): put
         * in order once where it is taken in, and not again each time the rules under a context
         * are made by taking everything in again ({@link #constraints}).
         */
        private record Taken(Assumed taken, NumericTerms.InOrder terms) {}

        /** An entry that says its hash, which is worked out once where it is taken in and never
         *  again as the set that holds it is copied for the next one. */
        private record Member(Assumed taken, int hash) {

            @Override
            public int hashCode() {
                return hash;
            }

            @Override
            public boolean equals(Object other) {
                return other instanceof Member member && member.hash == hash
                        && member.taken.equals(taken);
            }
        }

        /** These with {@code taking} last; the order is the order they were taken in. */
        TakenIn and(Assumed taking) {
            List<Taken> longer = new ArrayList<>(inOrder.size() + 1);
            longer.addAll(inOrder);
            longer.add(new Taken(taking, NumericTerms.ordered(taking.terms())));
            Set<Member> more = new HashSet<>(members);
            more.add(new Member(taking, taking.hashCode()));
            return new TakenIn(Collections.unmodifiableList(longer),
                    Collections.unmodifiableSet(more));
        }

        @Override
        public boolean contains(Object o) {
            return o instanceof Assumed taken && members.contains(new Member(taken, taken.hashCode()));
        }

        @Override
        public Assumed get(int at) {
            return inOrder.get(at).taken();
        }

        /** The {@code at}th taken in, with its terms in the one order. */
        Taken taken(int at) {
            return inOrder.get(at);
        }

        /** The last one taken in, with its terms in the one order. */
        Taken last() {
            return inOrder.getLast();
        }

        @Override
        public int size() {
            return inOrder.size();
        }
    }

    private sealed interface Assumed {

        /** Which of the input's numbers this is about. */
        Set<NumericTerm> terms();

        /** One thing taken in about a form of this input's terms: {@code form rel 0}. */
        record OverAForm(LinearForm<NumericTerm> form, Rel rel) implements Assumed {

            @Override
            public Set<NumericTerm> terms() {
                return form.coefs().keySet();
            }
        }

        /** One position held against a written place on the order it stands on. */
        record OnAnOrder(NumericTerm.FromOnePosition term, souther.compiler.numeric.Place at,
                         Rel rel) implements Assumed {

            @Override
            public Set<NumericTerm> terms() {
                return Set.of(term);
            }
        }

        /** One position held away from a place on that order, which is a hole and not an end. */
        record ApartFrom(NumericTerm.FromOnePosition term, souther.compiler.numeric.Place at)
                implements Assumed {

            @Override
            public Set<NumericTerm> terms() {
                return Set.of(term);
            }
        }

        /**
         * The date at one position held to the days whose year leaves one of {@code remainders}
         * by {@code divisor}: a class of the days and no run of them, which is why it is not a
         * form.
         */
        record YearLeaves(NumericTerm.ValueOf date, int divisor, Set<Integer> remainders)
                implements Assumed {

            /** The remainders held as a set nothing can change, once: the class of days read off
             *  this ({@code classFixedAt}) is made again each time a region is asked about the
             *  date, and takes them as they are rather than copying them each time. */
            public YearLeaves {
                remainders = Set.copyOf(remainders);
            }

            @Override
            public Set<NumericTerm> terms() {
                return Set.of(date);
            }
        }
    }

    /**
     * Two positions on an order that counts nothing, one held against the other:
     * {@code left rel right}.
     *
     * <p>What a form taken in over two strings is: {@code left - right rel 0}. The arithmetic
     * carries it as a relation of the two and that is all it can do with it, since a place on such
     * an order is no number — a position fixed at one is not among what the arithmetic solves. So
     * what the relation leaves the other position once one of them stands at a place is read off
     * this: a place on that order the other is held against ({@link #heldBy}).
     *
     * <p>The two in the order the terms are written down in, the relation turned to match, so one
     * statement said with its sides exchanged is the same one.
     */
    private record HeldAgainst(NumericTerm.FromOnePosition left, NumericTerm.FromOnePosition right,
                               Rel rel) {

        /**
         * {@code form rel 0} as two positions held against each other, where it weighs one by one
         * and another by minus one and adds nothing — or null where it is any other form.
         */
        static HeldAgainst of(LinearForm<NumericTerm> form, Rel rel) {
            if (form.constant().signum() != 0 || form.coefs().size() != 2) {
                return null;
            }
            List<NumericTerm> terms = NumericTerms.inOrder(form.coefs().keySet());
            if (!(terms.get(0) instanceof NumericTerm.FromOnePosition first)
                    || !(terms.get(1) instanceof NumericTerm.FromOnePosition second)
                    || !form.coefs().get(first).negated().equals(form.coefs().get(second))
                    || form.coefs().get(first).abs().compareTo(ExactRatio.ONE) != 0) {
                return null;
            }
            return form.coefs().get(first).signum() > 0
                    ? new HeldAgainst(first, second, rel)
                    : new HeldAgainst(first, second, rel.turned());
        }

        /** The two positions. */
        List<NumericTerm.FromOnePosition> both() {
            return List.of(left, right);
        }

        /**
         * The relation {@code term} stands in to the other position, said with {@code term} on the
         * left — or null where {@code term} is neither of the two.
         */
        Rel heldBy(NumericTerm term) {
            if (term.equals(left)) {
                return rel;
            }
            return term.equals(right) ? rel.turned() : null;
        }

        /** The position held against {@code term} here. */
        NumericTerm.FromOnePosition besides(NumericTerm term) {
            return term.equals(left) ? right : left;
        }
    }

    /** The values fixed at one term, kept as their least and greatest so that what was fixed does
     *  not depend on the order it arrived in. */
    private record Fixed(Place least, Place most) {

        Fixed and(Place also) {
            return new Fixed(least.compareTo(also) <= 0 ? least : also,
                    most.compareTo(also) >= 0 ? most : also);
        }

        boolean isOne() {
            return least.equals(most);
        }
    }

    private ReadQuantities(Map<TermPath, OpenedRules> byRoot, Roots roots,
                           Map<TermPath, Position> byPath,
                           TotalsOfTheInput totals,
                           List<CasesRead> cases,
                           java.util.function.Function<TermPath, Type> typeAt,
                           Map<NumericTerm, Fixed> fixed,
                           RuleReadingContext ruleReading, TakenIn assumed,
                           List<HeldAgainst> heldAgainst, Contexts contexts,
                           OneMoreFixed oneMoreFixed, OneMoreTaken oneMoreTaken,
                           ReadQuantities withNothingFixed) {
        this(byRoot, roots, byPath, totals, cases, typeAt, fixed, ruleReading, assumed,
                heldAgainst, contexts, oneMoreFixed, oneMoreTaken, withNothingFixed, null);
    }

    /** The same, handed the terms it lists ({@link #listing}), or null. */
    private ReadQuantities(Map<TermPath, OpenedRules> byRoot, Roots roots,
                           Map<TermPath, Position> byPath, TotalsOfTheInput totals,
                           List<CasesRead> cases,
                           java.util.function.Function<TermPath, Type> typeAt,
                           Map<NumericTerm, Fixed> fixed,
                           RuleReadingContext ruleReading, TakenIn assumed,
                           List<HeldAgainst> heldAgainst, Contexts contexts,
                           OneMoreFixed oneMoreFixed, OneMoreTaken oneMoreTaken,
                           ReadQuantities withNothingFixed, Listing listing) {
        this.listing = listing;
        this.contexts = contexts;
        this.withNothingFixed = withNothingFixed;
        this.oneMoreFixed = oneMoreFixed;
        this.oneMoreTaken = oneMoreTaken;
        this.cases = List.copyOf(cases);
        this.ruleReading = ruleReading;
        this.typeAt = typeAt;
        this.assumed = assumed;
        this.heldAgainst = List.copyOf(heldAgainst);
        // In the order the behavior declares its parameters. A proof of emptiness names one of them
        // and a report is a document compared against the one written last time, so an order read
        // off a hash would move which parameter is named between runs.
        this.byRoot = Collections.unmodifiableMap(new LinkedHashMap<>(byRoot));
        this.roots = roots;
        this.byPath = Map.copyOf(byPath);
        this.totals = totals;
        // Kept in the order the fixings arrived, so that the order they are answered in is chosen
        // here rather than inherited. An immutable copy iterates in an order salted once per JVM
        // run, which is a fine order and not one anybody chose — read off it, which of two
        // contradictions a proof names would move between runs of the same compiler.
        this.fixed = Collections.unmodifiableMap(new LinkedHashMap<>(fixed));
    }

    /** The regions this reading, as a base, was narrowed to. */
    NarrowingsKept narrowingsKept() {
        NarrowingsKept had = narrowingsKept;
        if (had == null) {
            synchronized (this) {
                had = narrowingsKept;
                if (had == null) {
                    had = new NarrowingsKept();
                    narrowingsKept = had;
                }
            }
        }
        return had;
    }

    /** Before anything is fixed. */
    static ReadQuantities of(Map<TermPath, OpenedRules> byRoot, Set<TermPath> roots,
                             Map<TermPath, Position> byPath, List<CasesRead> cases,
                             java.util.function.Function<TermPath, Type> typeAt,
                             RuleReadingContext ruleReading,
                             TotalsOfTheInput totals) {
        return new ReadQuantities(byRoot, new Roots(roots), byPath, totals, cases, typeAt,
                Map.of(),
                ruleReading, TakenIn.NOTHING, List.of(), new Contexts(), null, null, null);
    }

    /**
     * This reading with nothing fixed and nothing taken in, which is the one {@link #contexts} is
     * worked out by.
     *
     * <p>Made rather than remembered, and only where a context is first asked about. What the shared
     * part is worked out from is then a value that holds no fixing and no condition, so nothing a
     * search said can reach it — whichever refinement happened to ask first.
     */
    private ReadQuantities unrefined() {
        return fixed.isEmpty() && assumed.isEmpty() ? this
                : new ReadQuantities(byRoot, roots, byPath, totals, cases, typeAt, Map.of(),
                        ruleReading, TakenIn.NOTHING, List.of(), contexts, null, null, null);
    }

    /**
     * This reading with what it took in and nothing fixed, which is the one {@link #answered} is
     * worked out by ({@link #withNothingFixed}).
     */
    private ReadQuantities unfixed() {
        if (fixed.isEmpty()) {
            return this;
        }
        ReadQuantities had = withNothingFixed;
        if (had == null) {
            had = new ReadQuantities(byRoot, roots, byPath, totals, cases, typeAt, Map.of(),
                    ruleReading, assumed, heldAgainst, contexts, null, oneMoreTaken, null);
            withNothingFixed = had;
        }
        return had;
    }

    /**
     * This reading without the relation the rules {@code parts} name hold between the places they
     * read, under the parameter they are listed under, and what a caller fixed or took in kept.
     *
     * <p>The rules are left out of what is read again, and what was worked out of each place by
     * itself ({@code byPath}) is kept as it was: the run a place is left with the rules in force
     * is the run it still has. That is the contract and not an accident of what is shared — the
     * proof that a row near a line is in the original region needs each place held to its own
     * ends and to nothing else the rule said, and a region read from declarations that never had
     * the rule would widen the ends it gave each place as well.
     *
     * <p>Per parameter, since a rule of a declaration is a rule of every value of it: left out of
     * one parameter it stays in another that holds a value of the same declaration.
     *
     * <p>A reading of its own, with nothing shared with this one that was worked out from the rules:
     * the contexts and what was answered under them are made again from the rules that are left.
     */
    ReadQuantities withoutTheRelationOf(Map<String, Set<PartId<RuleRef.Invariant>>> parts) {
        Map<TermPath, OpenedRules> rest = new LinkedHashMap<>();
        byRoot.forEach((root, opened) -> {
            Set<PartId<RuleRef.Invariant>> here = parts.get(root.head());
            rest.put(root, here == null ? opened : new OpenedRules(
                    PlacedRules.leavingOut(opened.rules(), here), opened.opening()));
        });
        return new ReadQuantities(rest, roots, byPath, totals, cases, typeAt, fixed,
                ruleReading, assumed, heldAgainst, new Contexts(), null, null, null);
    }

    /**
     * Both orders of {@code term}, from where the reading has its subject standing.
     *
     * <p>Carried into every refinement of this reading rather than answered against what is fixed:
     * what a term is measured on is a fact about where it sits, and fixing a position at a value
     * says nothing about the order that value is counted on.
     */
    @Override
    public TermOrders ordersOf(NumericTerm term) {
        // Refused for a term under nothing this behavior takes, the same as every other question
        // here. What an operation answers with follows from the operation alone where the type is
        // absent, so a term of another input comes back with an order on one end and nothing on the
        // other — an answer about no reading, wearing this one's name.
        held(term);
        return contexts.ordersOf(term, this);
    }

    @Override
    public boolean answersFor(NumericTerm term) {
        return rootOf(term.subjectPath()) != null;
    }

    /** {@link #ordersOf}, worked out from where {@code term} sits. */
    private TermOrders ordersWorkedOut(NumericTerm term) {
        if (term instanceof NumericTerm.ProductOf product) {
            // Counted on the order its factors' numbers are, each read on its own.
            return TermOrdering.ofAProduct(product, this::ordersOf);
        }
        if (term instanceof NumericTerm.TakenOver over
                && over.source() instanceof RunSource.ComputedOccurrences computed) {
            // What a computed value stands as is what the computation made, and no position of the
            // input holds it; the fields it reads are positions and are read on their own types.
            Map<ElementProjection, Type> fieldTypes = new LinkedHashMap<>();
            for (ElementProjection field : computed.computation().reads()) {
                fieldTypes.put(field, typeAt.apply(field.from(computed.elements())));
            }
            return TermOrdering.of(term, computed.each(), fieldTypes,
                    onTheWay(computed.computation().reads(), computed.elements()),
                    ruleReading.source().symbols(), ruleReading.source().declarations());
        }
        NumericTerm.GatheredUnderItsKey gathered = term instanceof NumericTerm.GatheredUnderAKey asked
                ? asked.gathered()
                : term instanceof NumericTerm.GatheredUnderItsKey own ? own : null;
        if (gathered != null) {
            // As a computed run is: what a key's numbers come to stands as what each of them
            // does, and the key and the fields each number reads are read on their own types.
            Map<ElementProjection, Type> fieldTypes = new LinkedHashMap<>();
            for (ElementProjection field : gathered.fieldsRead()) {
                fieldTypes.put(field, typeAt.apply(field.from(gathered.elements())));
            }
            // An element is put to the statement keeping some of them as it stands, so what is
            // written on the way to each place the statement reads is said there too.
            Set<ElementProjection> walked = new LinkedHashSet<>(gathered.fieldsRead());
            if (gathered.selection() != null) {
                for (TermPath read : PositionsAStatementReads.of(gathered.selection().meeting())
                        .orElse(List.of())) {
                    ElementProjection within = ElementProjection.below(gathered.elements(), read);
                    if (within != null) {
                        walked.add(within);
                    }
                }
            }
            return TermOrdering.of(term, gathered.each(), fieldTypes,
                    onTheWay(walked, gathered.elements()),
                    ruleReading.source().symbols(), ruleReading.source().declarations());
        }
        if (term instanceof NumericTerm.OfAnElementsNeighbours among) {
            Map<ElementProjection, Type> onTheWay =
                    onTheWay(among.fieldsRead(), among.container().element());
            // The values are read on their own place's order, and which elements are of one key on
            // the key's.
            Map<ElementProjection, Type> keyType = new LinkedHashMap<>();
            if (among instanceof NumericTerm.ExtremeOfItsKey extreme) {
                Type keyedOn = typeAt.apply(extreme.key());
                if (keyedOn != null) {
                    keyType.put(extreme.keyField(), keyedOn);
                }
            }
            return TermOrdering.of(term, typeAt.apply(term.subjectPath()), keyType, onTheWay,
                    ruleReading.source().symbols(), ruleReading.source().declarations());
        }
        return TermOrdering.of(term, typeAt.apply(term.subjectPath()),
                ruleReading.source().symbols(), ruleReading.source().declarations());
    }

    /**
     * What stands at every place on the way to each of {@code read}, from the element at
     * {@code element}: what a value there is written inside of is the declaration's to say there.
     */
    private Map<ElementProjection, Type> onTheWay(Collection<ElementProjection> read,
                                                  TermPath element) {
        Map<ElementProjection, Type> out = new LinkedHashMap<>();
        for (ElementProjection each : read) {
            for (ElementProjection place : each.onTheWay()) {
                if (!out.containsKey(place)) {
                    Type there = typeAt.apply(place.from(element));
                    if (there != null) {
                        out.put(place, there);
                    }
                }
            }
        }
        return out;
    }

    @Override
    public NumericTerm namedAt(NumericTerm.FromOnePosition term, TermPath at) {
        // Both ends refused where this input does not have them, for the reason every question
        // here is: what stands at a place of another input follows from no reading of this one.
        held(term);
        if (rootOf(at) == null) {
            throw new IllegalArgumentException(
                    "`" + at.discriminated() + "` is under no value whose rules this reading holds,"
                            + " so there is nothing here to name " + term + " at");
        }
        return term.movedTo(at, typeAt.apply(at), ruleReading.source().inners(),
                ruleReading.source().symbols());
    }

    @Override
    public int mostHeldAt(PositionId at) {
        Position position = byPath.get(at.at());
        // Refused where this reading has no such position, the way a term under nothing this
        // behavior takes is refused. A coordinate a value is built at is spelled the same way and is
        // not one of these, and answered with "no rule bounds it" the reading would be saying
        // something about a place it has never been.
        if (position == null) {
            throw new IllegalArgumentException(
                    "`" + at.at().discriminated() + "` is no position of this input, so there is"
                            + " nothing here to say how many it holds");
        }
        NumericTerm counted = howManyItHolds(at.at());
        if (counted == null) {
            return Integer.MAX_VALUE;
        }
        // Asked of the rules when the question arrives rather than solved for every container as
        // the reading is made: what they leave a count moves with whatever else has been settled.
        NumericDomain.Bounds runs = runsBetween(counted);
        return runs == null ? Integer.MAX_VALUE : CountDomain.mostFrom(runs.max());
    }

    /**
     * The number that is how many the value at {@code at} holds, or null where nothing takes one
     * there.
     *
     * <p>Asked of the rules of the value it sits in, which is what knows. Which number a position is
     * <em>measured</em> at is a reading's choice about that position, and it is not this question: a
     * clause can hold the length of a list against a field beside it while the position itself is
     * read by its own value, and a caller taking the measured number for the count is told there is
     * no count wherever that is so.
     *
     * <p>One owner, because it is asked twice — how many a container may hold, and whether it may
     * hold none — and the second reader written would be the one that answered from whichever of
     * the two facts was nearer to hand.
     *
     * <p>Counts of containers and nothing else. What this feeds bounds how many elements stand
     * somewhere, so an operation whose number is not how many the value holds has no business here:
     * {@code Time.hour(t)} is a number the rules take at a place and is not a count of it.
     */
    private NumericTerm howManyItHolds(TermPath at) {
        UnderARoot root = rootOf(at);
        if (root == null) {
            return null;
        }
        NumberAt<RuleKey> counted =
                byRoot.get(root.root()).rules().bounds().countedAt(root.named());
        if (counted == null
                || !(counted.of()
                        instanceof NumberAt.OfWhatNumber.OfWhatAnOperationAnswers taken)
                || !(taken.operation() instanceof ValueName.Stdlib operation)) {
            return null;
        }
        return NumericTerm.TakenOf.howManyHeldAt(operation, at, typeAt.apply(at),
                ruleReading.source().inners(), ruleReading.source().symbols());
    }

    /**
     * The value {@code path} is a position of and what that value's rules call it, or null where no
     * value this reading holds can name it.
     *
     * <p>The nearest, which is the one whose clauses can name it: a field of a case is under the
     * parameter as well, and what the parameter's own rules say stops at the narrowing. Read as the
     * outermost, a clause of the sum would be asked about a position inside one of its cases.
     *
     * <p><b>The name comes back with the root, because it is why that root was chosen.</b> Handed
     * back alone, every caller works the name out again and has to answer for a root it cannot
     * name — and the answers do not agree: one drops the term, one refuses. A root a caller is
     * given is one whose rules name the place, so there is no such case to answer for.
     */
    private UnderARoot rootOf(TermPath path) {
        return roots.nearestTo(path);
    }

    /** A value whose rules reach a place, and what those rules call it. Made only by
     *  {@link Roots#nearestTo}, so holding one is holding a root that can name what was asked
     *  about. */
    private record UnderARoot(TermPath root, RuleKey named, String rootName) {

        UnderARoot(TermPath root, RuleKey named) {
            this(root, named, root.toString());
        }
    }

    /**
     * What the behavior takes, and which of them is nearest to each place asked about.
     *
     * <p>The answer turns on the roots and the place and on nothing a reading fixes or assumes, so it
     * is kept here, with the roots, and every reading made from this one by fixing or assuming
     * something shares it. Kept on a reading instead, each of those would work it out again — and
     * they are made per question, so the same place was walked against every root once per atom of
     * every question asked.
     */
    private static final class Roots {

        private final Set<TermPath> all;
        private final Map<TermPath, Optional<UnderARoot>> nearest = new ConcurrentHashMap<>();
        private final Map<TermPath, Optional<UnderARoot>> reNamed = new ConcurrentHashMap<>();
        /** Every name of a number made under these roots, each held once: a name is made for
         *  every atom of every question asked, and the forms and bounds that hold it outlive the
         *  question. */
        private final Map<InputAtom.Named, InputAtom.Named> names = new ConcurrentHashMap<>();

        Roots(Set<TermPath> all) {
            this.all = Set.copyOf(all);
        }

        /** The name of the {@code kind} number at {@code path} of {@code root}, the one held for
         *  it wherever it was named before. */
        InputAtom.Named named(UnderARoot at, NumberAt.OfWhatNumber kind) {
            InputAtom.Named made = new InputAtom.Named(at.rootName(), at.named(), kind);
            InputAtom.Named held = names.putIfAbsent(made, made);
            return held == null ? made : held;
        }

        /**
         * The nearest root of the place that the root nearest to {@code subject} names it at,
         * which is where a subject stands when no narrowing moves it.
         */
        UnderARoot standingAt(TermPath subject) {
            return reNamed.computeIfAbsent(subject, s -> {
                UnderARoot first = nearestTo(s);
                return Optional.ofNullable(first == null ? null
                        : nearestTo(pathOf(first.root(), first.named())));
            }).orElse(null);
        }

        /** The nearest root whose rules can name {@code path}, or null where none can. */
        UnderARoot nearestTo(TermPath path) {
            return nearest.computeIfAbsent(path, this::walk).orElse(null);
        }

        private Optional<UnderARoot> walk(TermPath path) {
            UnderARoot found = null;
            for (TermPath root : all) {
                RuleKey named = path.ruleKeyUnder(root);
                if (named != null && (found == null || root.isAtOrUnder(found.root()))) {
                    found = new UnderARoot(root, named);
                }
            }
            return Optional.ofNullable(found);
        }
    }

    /**
     * What the declarations leave under each context a reading has been asked about, kept for that
     * reading and every reading made from it.
     *
     * <p>Keyed by the context alone, which is everything the answer turns on: what is fixed and what
     * is taken in are said onto it afterwards, by each reading for itself ({@link #constraints},
     * {@link #effectiveConstraints}). Worked out by a reading holding neither
     * ({@link #unrefined}), so that what is kept here cannot carry one refinement's fixing into
     * another's answer.
     *
     * <p>Whichever thread gets there first, and a second that raced it works out the same answer
     * from the same declarations.
     *
     * <p>And what the numbers of any of these readings leave, kept by the question they put
     * ({@link ClosedStates}). A reading asks the same question of its numbers many times over: under
     * contexts that differ in nothing the numbers hold, once per term it is asked about, and again
     * from every reading made from it by fixing or taking in what was already there. Those are all
     * readings of one input that share this, and they are released together.
     */
    private static final class Contexts {

        private final Map<StructuralContext, UnderAContext> read = new ConcurrentHashMap<>();

        private final ClosedStates closures = ClosedStates.kept();

        /**
         * The order every context's numbers are walked in, as one object. It is one order however
         * many times it is asked for; held once, what the closures kept of where it put a set of
         * positions is found again from whichever context asks.
         */
        private final CanonicalOrder<InputAtom> order = InputAtom.inOneOrder();

        /**
         * Where each number taken over a run runs ({@link RunReach}), and empty where nothing
         * bounds it.
         *
         * <p>Kept here and not on a reading, because it is no reading's: what the values a run
         * walks guarantee is the declarations', and fixing a position or taking a condition in
         * says nothing of it. Every refinement is a new reading and would walk the run again.
         */
        private final Map<NumericTerm.TakenOver, Optional<NumericDomain.Bounds>> runs =
                new ConcurrentHashMap<>();

        /**
         * Where the numbers a reading has fixed and taken in stand together, kept by what the terms
         * were listed by ({@link #standing}).
         *
         * <p>Kept here for the reason {@link #runs} is: what a reading's terms stand under is the
         * terms' and not the reading's, and a search makes a reading for every value it tries of
         * terms that are the same.
         *
         * <p>The last ones asked and not all of them. A search fixes one more term at each step, so
         * every step of every path it takes is a lineage of its own, and all of them kept grow with
         * the square of the path for as long as the behavior is read.
         */
        private final RecentAnswers<Lineage, StructuralContext.Merge> standings =
                new RecentAnswers<>(12);

        /** Where every lineage of this input's readings starts: nothing fixed, nothing taken in. */
        final Lineage nothingListed = new Lineage(null, List.of(), false);

        StructuralContext.Merge standing(Lineage terms,
                                         Supplier<StructuralContext.Merge> worked) {
            return standings.answer(terms, _ -> {
                STANDINGS_WORKED_OUT.incrementAndGet();
                return worked.get();
            });
        }

        /**
         * Both orders of each term a reading has been asked about ({@link #ordersOf}).
         *
         * <p>Kept here for the reason {@link #runs} is: what a term is measured on is a fact about
         * where it sits, the same for every refinement of the reading, and every quantity read at
         * a row asks it of each of its terms again.
         */
        private final Map<NumericTerm, TermOrders> orders = new ConcurrentHashMap<>();

        /** The orders of {@code term}, the ones worked out before or the ones {@code asking} works
         *  out. Put once worked out rather than worked out inside the table: the orders of a
         *  product are asked of its factors. */
        TermOrders ordersOf(NumericTerm term, ReadQuantities asking) {
            TermOrders had = orders.get(term);
            if (had != null) {
                return had;
            }
            TermOrders made = asking.ordersWorkedOut(term);
            TermOrders raced = orders.putIfAbsent(term, made);
            return raced == null ? made : raced;
        }

        NumericDomain.Bounds runOf(NumericTerm.TakenOver over, ReadQuantities asking) {
            Optional<NumericDomain.Bounds> had = runs.get(over);
            if (had != null) {
                return had.orElse(null);
            }
            NumericDomain.Bounds made = RunReach.of(over, asking.ordersOf(over), asking.typeAt,
                    asking.ruleReading);
            runs.put(over, Optional.ofNullable(made));
            return made;
        }

        UnderAContext under(StructuralContext context, ReadQuantities asking) {
            UnderAContext had = read.get(context);
            if (had != null) {
                return had;
            }
            UnderAContext made = asking.unrefined().readUnder(context);
            CONTEXTS_READ.incrementAndGet();
            read.put(context, made);
            return made;
        }
    }

    /**
     * What the declarations leave under one context, and the readings it was said out of.
     *
     * <p>The two together because a proof of emptiness names a place out of the readings and shows
     * what it shows out of what they leave, and the place it names has to be one of the subjects
     * that showed it.
     *
     * @param carried     the rules of every value the context says stands, in this input's names
     * @param constraints those rules said together, with what the context itself says about the
     *                    values
     */
    private record UnderAContext(Map<TermPath, FieldDomains.Carried<InputAtom>> carried,
                                 ConstraintState<InputAtom> constraints) {}

    /**
     * How many contexts have had what the declarations leave under them worked out, for a test
     * holding the readings a search makes to sharing that work.
     *
     * <p>Counted rather than timed, for the reason {@link
     * souther.compiler.check.InvariantChecker#readingsMade} gives: what is held is that fixing a
     * position works nothing out again, which is a shape and not a speed.
     */
    static long contextsRead() {
        return CONTEXTS_READ.get();
    }

    /**
     * How many lists of terms have had the context they stand in together worked out, for a test
     * holding the readings a search makes to working it out once for terms fixed at other values.
     * Counted for the reason {@link #contextsRead} is.
     */
    static long standingsWorkedOut() {
        return STANDINGS_WORKED_OUT.get();
    }

    private static final AtomicLong STANDINGS_WORKED_OUT = new AtomicLong();

    private static final AtomicLong CONTEXTS_READ = new AtomicLong();

    /**
     * How many fixings and conditions have been put onto rules, for a test holding a reading
     * narrowed by one step to putting that one step on rather than every step again.
     *
     * <p>Counted for the reason {@link #contextsRead} is: the readings would answer the same either
     * way, and what is held is the work.
     */
    static long stepsPutOn() {
        return STEPS_PUT_ON.get();
    }

    private static final AtomicLong STEPS_PUT_ON = new AtomicLong();

    /**
     * How many times the numbers of this reading, and of every reading sharing its contexts, have
     * had what they leave worked out rather than lent — for a test holding those readings to
     * asking one question once.
     */
    long closuresWorkedOut() {
        return contexts.closures.workedOut();
    }

    /** {@link Contexts}, asked from this reading. */
    private UnderAContext underAContext(StructuralContext under) {
        return contexts.under(under, this);
    }

    /**
     * What the declarations leave under {@code under}, worked out.
     *
     * <p>The rules of every value this context says stands, said in this input's names and said
     * together, with what the context itself says about the values.
     *
     * <p>Under the context and not all of them. A reading opened at a case holds of the rows whose
     * value turned out to be that case, so putting one into a space asked about rows that are some
     * other case would be stating a rule of nobody's — and putting every case in at once is a sum
     * refusing an input between its alternatives.
     *
     * <p>Said together, which is what makes this a constraint space rather than a product of them.
     * Two parameters are related by nothing the declarations say, so meeting their rules leaves
     * every answer where it was; what it does is leave somewhere for a rule that relates them to be
     * said at all.
     *
     * <p>Nothing here is settled. A position a caller fixes is fixed over this whole space, once and
     * in this input's names ({@link #effectiveConstraints}), and not in each value's rules before
     * they are said together. Settled here, every candidate a search tries would be a context of
     * its own.
     */
    private UnderAContext readUnder(StructuralContext under) {
        Map<TermPath, FieldDomains.Carried<InputAtom>> carried = new LinkedHashMap<>();
        Set<NumericTerm> totalsSpokenOf = new LinkedHashSet<>();
        byRoot.forEach((root, opened) -> {
            if (under.holds(opened.opening())) {
                carried.put(root, opened.rules().bounds().constraintsOver(
                        at -> called(root, at, under),
                        total -> totalCalled(root, total, under, totalsSpokenOf),
                        subject -> new InputAtom.Anonymous(root.toString(), subject),
                        InputAtom.inOneOrder()));
            }
        });
        ConstraintState<InputAtom> made =
                ConstraintState.top(contexts.order, contexts.closures);
        // What the values of this space cost to work out. One for the space and not one per
        // parameter: what each parameter was read under is the allowance of its own declaration,
        // and the set a position finally admits here is met out of all of them — so this is the
        // answer being built and this is where building it is charged. Handed to each meet, since
        // that is where a set neither reading holds comes to be.
        souther.compiler.values.Allowance<InputAtom> sets =
                ruleReading.policy().allowanceForAdmittedValues();
        for (FieldDomains.Carried<InputAtom> each : carried.values()) {
            made = made.meet(each.constraints(), sets);
        }
        // And what the context itself says about the values, which is as much a part of what the
        // question is asked against as any clause. A row this question is about is one the
        // prerequisites hold of, so where the rules have a word for one of them it is said here
        // rather than left as a fact about whose rules to read.
        for (StructuralContext.Assumption each : under.assumptions()) {
            made = alsoStating(made, each, under);
        }
        // And what each total the rules speak of comes to as the totals of its places, so a rule
        // about one bounds what a body asks of the other.
        for (NumericTerm each : totalsSpokenOf) {
            made = withWhatItAddsUp(made, each, under);
            made = walkedOverNothing(made, each, under);
        }
        return new UnderAContext(Collections.unmodifiableMap(carried), made);
    }

    @Override
    public SearchRegion region() {
        return new ReadRegion(this);
    }

    /** The bounds the forms taken in state, each as it was said ({@link
     *  SearchRegion#boundsTakenIn}). */
    List<LaterNumbersEliminated.Bound<NumericTerm>> boundsTakenIn() {
        List<LaterNumbersEliminated.Bound<NumericTerm>> out = new ArrayList<>();
        for (Assumed each : assumed) {
            if (each instanceof Assumed.OverAForm(LinearForm<NumericTerm> form, Rel rel)) {
                out.addAll(LaterNumbersEliminated.Bound.stated(form, rel));
            }
        }
        return out;
    }

    /** The bounds the rules hold {@code terms} to together ({@link SearchRegion#boundsOver}). */
    List<LaterNumbersEliminated.Bound<NumericTerm>> boundsOver(Collection<NumericTerm> terms) {
        if (!(asking(terms) instanceof StructuralContext.Merge.Together(StructuralContext under))) {
            return List.of();
        }
        NumericDomain<InputAtom> numbers = effectiveConstraints(under).numbers();
        Map<InputAtom, NumericTerm> named = new LinkedHashMap<>();
        terms.forEach(each -> named.put(called(each, under), each));
        List<LaterNumbersEliminated.Bound<NumericTerm>> out = new ArrayList<>();
        for (AffineConstraint<InputAtom> rule : numbers.rulesWeighingAny(named.keySet())) {
            for (AffineConstraint.HalfSpace<InputAtom> half : rule.halfSpaces()) {
                LinearForm<NumericTerm> form = formOf(half, named, numbers);
                if (form != null && form.coefs().size() > 1) {
                    out.add(new LaterNumbersEliminated.Bound<>(form, !half.bound().inclusive()));
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** What {@code half} holds at or below nought, over the terms its atoms are {@code named} — or
     *  null where one of them is none and stands at no one value. */
    private static LinearForm<NumericTerm> formOf(AffineConstraint.HalfSpace<InputAtom> half,
                                                  Map<InputAtom, NumericTerm> named,
                                                  NumericDomain<InputAtom> numbers) {
        List<LinearForm<NumericTerm>> parts = new ArrayList<>();
        parts.add(LinearForm.constant(half.bound().at().negated()));
        for (Map.Entry<InputAtom, ExactRatio> each
                : half.form().entriesIn(InputAtom.inOneOrder())) {
            LinearForm<NumericTerm> number = numberOf(each.getKey(), named, numbers);
            LinearForm<NumericTerm> weighed = number == null ? null
                    : number.times(each.getValue()).orNull();
            if (weighed == null) {
                return null;
            }
            parts.add(weighed);
        }
        return LinearForm.sum(parts).orNull();
    }

    /** {@code atom} as the term it is named, or as the one value it stands at, or null where it is
     *  neither. */
    private static LinearForm<NumericTerm> numberOf(InputAtom atom,
                                                    Map<InputAtom, NumericTerm> named,
                                                    NumericDomain<InputAtom> numbers) {
        NumericTerm term = named.get(atom);
        if (term != null) {
            return LinearForm.atom(term);
        }
        NumericDomain.Bounds run = numbers.boundsOf(atom);
        return (run.min() != null && run.max() != null && run.min().inclusive()
                && run.max().inclusive() && run.min().at().sameAs(run.max().at())
                && run.min().at() instanceof Count at) ? LinearForm.constant(at.exactly()) : null;
    }

    /**
     * The same rules, with {@code form rel 0} taken in as well — or that this cannot carry it.
     *
     * <p>Reached only through {@link ReadRegion}, so what comes back is about a region and never a
     * reading of the declarations. What is kept is the assertion and not what it came to: two of
     * them said in either order are the same two, and one said twice is one.
     *
     * <p><b>Refused where the arithmetic cannot take the assertion in</b> — a form over a position
     * whose values it has no spacing for. Kept anyway, it would sit in the state as a rule about a
     * number nothing knows how to space, which {@link souther.compiler.numeric.NumericDomain#assume}
     * refuses outright; refused here, the region still holds everything that reaches the border,
     * which is the direction every reader of it depends on.
     *
     * <p>And said rather than shown by what comes back. Nothing about these rules tells a refusal
     * from a second taking of a constraint already in them — both leave the rules where they were —
     * so which of the two it was is the answer itself.
     */
    Taking assuming(LinearForm<NumericTerm> form, Rel rel) {
        // A form weighing no term states nothing, so there is no constraint here to take in or to
        // refuse. Answered either way it would be an entry about nothing — recorded as taken in, a
        // condition a reader is told the search was narrowed by; refused, a shortfall of this
        // compiler where no rule was written. Every caller has a comparison that named a position,
        // so it is the question that is wrong and it is said here.
        if (form == null || form.coefs().isEmpty()) {
            throw new IllegalArgumentException(
                    "a form weighing no term is no constraint to take in: " + form);
        }
        form.coefs().keySet().forEach(this::held);
        // Over positions no one value has together with what was taken in, it is a condition no
        // row meets, as two fixings under two cases are: taken in, the region holds nothing, and
        // that is said where it is asked ({@link #emptiness}). Nothing is spaced in a region that
        // holds nothing, so there is nothing to refuse.
        if (!(asking(form.coefs().keySet())
                instanceof StructuralContext.Merge.Together(StructuralContext under))) {
            return new Taking.Taken(alsoAssuming(new Assumed.OverAForm(form, rel)));
        }
        // Which term is named in a refusal is the answer here, and a form holds its terms without
        // holding an order they were written in: the first in the one order of those with no
        // spacing. The terms are put in order only where there is a refusal to name, since most
        // forms taken in have none, and then all of them, so that two of them written alike are
        // found here as they are where a form taken in is put in order (`TakenIn.and`).
        Set<NumericTerm> unspaced = new HashSet<>();
        for (NumericTerm term : form.coefs().keySet()) {
            if (spaceOf(constraints(under).numbers(), term, called(term, under)) == null) {
                unspaced.add(term);
            }
        }
        if (!unspaced.isEmpty()) {
            NumericTerm named = NumericTerms.inOrder(form.coefs().keySet()).stream()
                    .filter(unspaced::contains).findFirst().orElseThrow();
            return new Taking.Refused(new SearchRegion.Refusal.NoOrderUnderATerm(named));
        }
        return new Taking.Taken(alsoAssuming(new Assumed.OverAForm(form, rel)));
    }

    /**
     * What taking a form in came to, in the rules rather than in the region.
     *
     * <p>The region's own answer ({@link SearchRegion.Assumption}) with the reading in it, since
     * which face a caller is holding is {@link ReadRegion}'s to say and not this one's.
     */
    sealed interface Taking {

        /** The rules with it taken in, which are these rules again where it was already in them. */
        record Taken(ReadQuantities rules) implements Taking {}

        /** The rules cannot carry it, and are unchanged. */
        record Refused(SearchRegion.Refusal why) implements Taking {}
    }

    /**
     * The same rules, with {@code term rel at} taken in on the order that term stands on.
     *
     * <p>Reached only through {@link ReadRegion}, like the form above, and kept as the assertion for
     * the same reason. What is not asked here is the arithmetic's question: a place on an order that
     * counts nothing has no spacing to check and no number to be, and a bound on it is read back
     * where a term is asked as itself ({@link #whereOneTermRuns}) rather than solved with the
     * relations.
     *
     * <p>{@code rel} says where a run stops, which is what the vocabulary is, and a relation that
     * leaves a hole instead is refused where such a constraint is built. So nothing arrives here
     * that this would have to drop: a condition that went nowhere is one its own reader was told
     * about, rather than one this silently left out.
     */
    ReadQuantities assuming(NumericTerm.FromOnePosition term, souther.compiler.numeric.Place at,
                            Rel rel) {
        if (term == null || at == null) {
            return this;
        }
        held(term);
        return alsoAssuming(new Assumed.OnAnOrder(term, at, rel));
    }

    /**
     * The same rules, with the date {@code date} held to the days whose year leaves one of
     * {@code remainders} by {@code divisor}.
     *
     * <p>Read back as the class the value is held to ({@link #classAt}) and nowhere else: a
     * region holds a run and a class holds no run, so what this narrows is which days a search
     * offers for the date and never where the date runs.
     */
    ReadQuantities assumingTheYearLeaves(NumericTerm.ValueOf date, int divisor,
                                         Set<Integer> remainders) {
        held(date);
        return alsoAssuming(new Assumed.YearLeaves(date, divisor, remainders));
    }

    /**
     * The same rules, with {@code term} held away from {@code at}.
     *
     * <p>Kept beside the bounds rather than folded into them, because a range says where a run
     * stops and this says what the run does not hold.
     *
     * <p>Two things read it back and they are not one answer. The proof that nothing is left
     * ({@link #emptiness}) refuses a value already standing here; {@link #apartAt} is what a search
     * narrows by, so that it never offers one. Left to the first alone, a position whose order has
     * no step is offered the one place a run gives up and has nothing to offer once that place is
     * the hole.
     */
    ReadQuantities apartFrom(NumericTerm.FromOnePosition term, souther.compiler.numeric.Place at) {
        if (term == null || at == null) {
            return this;
        }
        held(term);
        return alsoAssuming(new Assumed.ApartFrom(term, at));
    }

    /**
     * Which places the rules hold {@code term} away from.
     *
     * <p>Read back by the proof that nothing is left and by whatever is choosing a value, which are
     * the two things a hole is for: one refuses a row already standing at the place, and the other
     * never offers it.
     */
    souther.compiler.numeric.PlacesApart apartAt(NumericTerm term) {
        List<souther.compiler.numeric.Place> out = new ArrayList<>();
        for (Assumed taken : assumed) {
            if (taken instanceof Assumed.ApartFrom each && each.term().equals(term)) {
                out.add(each.at());
            }
        }
        // And a position held unequal to another that stands at one place, which is a hole at
        // that place.
        for (HeldAgainst against : heldAgainst) {
            if (against.heldBy(term) == Rel.NE
                    && standingAt(against.besides(term)) instanceof Place other) {
                out.add(other);
            }
        }
        return souther.compiler.numeric.PlacesApart.of(out);
    }

    /** The one place {@code term} was fixed at, or null where it was fixed at none or at two. */
    private Place standingAt(NumericTerm term) {
        Fixed at = fixed.get(term);
        return at != null && at.isOne() ? at.least() : null;
    }

    /** {@code taken}, where it is a form over two positions on an order that counts nothing held
     *  against each other, as the two; null where it is anything else. */
    private HeldAgainst heldAgainst(Assumed taken) {
        return taken instanceof Assumed.OverAForm over
                && HeldAgainst.of(over.form(), over.rel()) instanceof HeldAgainst pair
                && !countsOn(pair.left()) && !countsOn(pair.right()) ? pair : null;
    }

    /** Whether the order {@code term} stands on counts to numbers, or is no order this knows. */
    private boolean countsOn(NumericTerm term) {
        Carrier order = ordersOf(term).answered();
        return order == null || order.counts();
    }

    /** The same rules with one more thing taken in, or this where it was already taken in. */
    private ReadQuantities alsoAssuming(Assumed taking) {
        if (assumed.contains(taking)) {
            return this;
        }
        TakenIn both = assumed.and(taking);
        List<HeldAgainst> pairs = heldAgainst;
        if (heldAgainst(taking) instanceof HeldAgainst pair) {
            pairs = new ArrayList<>(heldAgainst);
            pairs.add(pair);
        }
        // Carried on from only where this one had taken something in: otherwise the rules before it
        // are the declarations' own, and taking one condition in is all there is to do.
        OneMoreTaken oneMore = assumed.isEmpty() ? null
                : new OneMoreTaken(both.last(), unfixed().answered);
        return new ReadQuantities(byRoot, roots, byPath, totals, cases, typeAt, fixed,
                ruleReading, both, pairs, contexts, null, oneMore, null,
                listing().takingIn(List.copyOf(taking.terms())));
    }

    /**
     * The range {@code rel at} leaves.
     *
     * <p>An equality is both ends at one place, which is a range of one value and not a fixing: what
     * a caller fixed is where a row was told to stand, and what a rule said is what the values may
     * be. The two are read together at {@link #whereOneTermRuns} and are not one another.
     *
     * <p>{@link Rel#NE} leaves a hole rather than an end, and there is no range to answer with. It
     * is refused where a bound on an order is built, so it does not arrive; read as a range here,
     * the value the rule refuses would become an end and one whole side of the order would go with
     * it.
     */
    private static NumericDomain.Bounds boundsAt(souther.compiler.numeric.Place at, Rel rel) {
        return switch (rel) {
            case GE -> new NumericDomain.Bounds(Endpoint.inclusive(at), null);
            case GT -> new NumericDomain.Bounds(Endpoint.exclusive(at), null);
            case LE -> new NumericDomain.Bounds(null, Endpoint.inclusive(at));
            case LT -> new NumericDomain.Bounds(null, Endpoint.exclusive(at));
            case EQ -> new NumericDomain.Bounds(Endpoint.inclusive(at), Endpoint.inclusive(at));
            case NE -> throw new IllegalArgumentException(
                    "a hole is not a range, and a bound on an order is never built from " + rel);
        };
    }

    /**
     * The rules of every parameter, renamed into this input's vocabulary and said together, with
     * what a caller took in said onto them.
     *
     * <p>Renamed and not read again ({@link FieldDomains#constraintsOver}). What a rule says is a
     * relation between subjects, and it says the same thing whatever they are called — so what
     * reaches here is each parameter's reading, under names this input can spell, and a subject it
     * cannot spell under a name of its own so that the rules through it are not lost.
     *
     * <p>And what each number is on its own goes in here rather than being met on afterwards.
     * Projecting does not distribute over meeting: a rule holding two numbers at one apiece says
     * nothing about a form that also names a third the rules leave unbounded, and met afterwards
     * against a floor this reading did have, the rule is gone.
     */
    private ConstraintState<InputAtom> constraints(StructuralContext under) {
        ConstraintState<InputAtom> declared = underAContext(under).constraints();
        // Nothing taken in, which is every reading that answers about the declarations rather than
        // about a region a search narrowed. The shared answer, and not a copy of it kept here.
        if (assumed.isEmpty()) {
            return declared;
        }
        if (!fixed.isEmpty()) {
            return unfixed().constraints(under);
        }
        ConstraintState<InputAtom> had = answered.get(under);
        if (had != null) {
            return had;
        }
        // The rules the reading this one took one condition more than holds, with that condition
        // taken in: what taking one in puts on reads the rules said before it and nothing else
        // taken, so these are the rules taking every condition in again would say, in that order.
        OneMoreTaken one = oneMoreTaken;
        ConstraintState<InputAtom> before = one == null ? null : one.takenBefore().get(under);
        ConstraintState<InputAtom> made;
        if (before != null) {
            made = takingIn(before, one.taken(), under);
        } else {
            made = declared;
            for (int at = 0; at < assumed.size(); at++) {
                made = takingIn(made, assumed.taken(at), under);
            }
        }
        answered.put(under, made);
        return made;
    }

    /**
     * {@code made} with what the caller took in as {@code taken} put on, where it is a form this
     * input's arithmetic can carry under {@code under}.
     *
     * <p>Onto the same rules rather than met against the answer afterwards. A condition relating two
     * positions says nothing about either of them alone, so met afterwards it would be gone.
     *
     * <p>Read under this context like everything else. A condition is about the positions it names,
     * so one taken in about a case says nothing where the value is another — left in, it would be a
     * rule about a row that is not the row being asked about.
     *
     * <p>The arithmetic's alone. What was taken in on an order that counts nothing has no form to
     * solve with the relations and is read back where a term is asked as itself; brought in here, it
     * would be a rule over a number nothing can space.
     */
    private ConstraintState<InputAtom> takingIn(ConstraintState<InputAtom> made,
                                                TakenIn.Taken taken, StructuralContext under) {
        STEPS_PUT_ON.incrementAndGet();
        if (!(taken.taken() instanceof Assumed.OverAForm each)
                || !stands(each.form().coefs().keySet(), under)) {
            return made;
        }
        Map<InputAtom, NumberSpace> spaces = new LinkedHashMap<>();
        NumericTerms.InOrder inOrder = taken.terms();
        for (NumericTerm term : inOrder.terms()) {
            NumberSpace space = spaceOf(made.numbers(), term, called(term, under));
            if (space == null) {
                return made;
            }
            spaces.put(called(term, under), space);
        }
        // Where the caller's own form cannot be carried into this input's terms, this rule is one
        // the state is not narrowed by — an unheld sum is a step short, and the sound answer with
        // less is not to take a step at all.
        LinearForm<InputAtom> over = over(each.form(), under);
        return over == null ? made : insideItsOrder(made.taking(over, each.rel(), spaces),
                inOrder, under);
    }

    /**
     * The same rules, with what a caller has fixed standing in them.
     *
     * <p><b>Which is what fixing a position does.</b> {@code given} moves the space every question
     * after it is answered against, and is not extra information for whichever term a question
     * happens to name. A rule relating two positions is in neither of their ranges, so a form asked
     * about one of a pair runs where the other's value puts it and an assignment the pair's rule
     * refuses is refused nowhere else — read as a bound of the asked-about term alone, the first
     * question came back unbounded and the second came back with nothing shown.
     *
     * <p>Onto the rules and never met against the answer, which is {@link #holding}'s rule and the
     * reason it is a rule: what a relation leaves a position is not something a range met afterwards
     * can say.
     *
     * <p>Only what stands under this context, through the same gate the forms taken in go through
     * ({@link #stands}). A fixing at a position no value under this context has is a rule about a
     * row other than the one being asked about. Every context a question is asked in is built from
     * everything fixed ({@link #accumulated}), so a fixing this gate leaves out is one under a
     * context nobody asks.
     *
     * <p>Said here once, over every value's rules together, and not in each value's rules before
     * they were said together. A fixing is the range {@link #holding} puts on the number, which the
     * arithmetic reads as the two half-spaces an equality at that value is; nothing is worked out
     * until the rules are asked, so the same half-spaces leave the same answer on either side of the
     * meet.
     *
     * <p>And what this puts on is only what one value was fixed at. A term fixed at two is a
     * contradiction and is said as one where the fixings are read ({@link #emptiness}); carried
     * here as the range between them, it would be a second account of that, and one that reads as a
     * position with room to move. Which is not a promise about the rules a question is answered
     * against: a term the question itself names is put on by {@link #runsIn} whatever it was fixed
     * at, and that is the older reading of the same helper.
     */
    private ConstraintState<InputAtom> effectiveConstraints(StructuralContext under) {
        // Nothing fixed, which is every reading that answers about the declarations rather than
        // about a row being written. The same rules, and kept as the one answer rather than as a
        // second entry saying the same thing under a second key.
        if (fixed.isEmpty()) {
            return constraints(under);
        }
        ConstraintState<InputAtom> had = withTheFixings.get(under);
        if (had != null) {
            return had;
        }
        ConstraintState<InputAtom> made = carriedOn(under);
        if (made == null) {
            made = constraints(under);
            for (Map.Entry<NumericTerm, Fixed> each : fixed.entrySet()) {
                if (each.getValue().isOne() && stands(Set.of(each.getKey()), under)) {
                    made = holding(made, each.getKey(), under);
                }
            }
        }
        withTheFixings.put(under, made);
        return made;
    }

    /**
     * {@link #effectiveConstraints} as the reading with one term fewer fixed holds them, with that
     * term put on — or null where that reading has not worked them out under {@code under}, or where
     * putting the term on there would not say the same rules in the same order as putting every
     * fixing on here.
     *
     * <p>The same order is what it takes. The rules are said in the order the fixings are put on,
     * and the term is the last of them, so the reading before holds every rule here said before it,
     * in that order. What a fixing puts on is read off where the term runs, and that can turn on
     * another fixing — a remainder fixed beside the value it is a remainder of, one position held
     * against another that now stands somewhere — so each fixing the reading before put on is asked
     * again here, and where one of them runs anywhere else the rules are put on afresh. Where the
     * reading before it ran is read off what it put on, which is there wherever its rules are.
     *
     * <p>Not worked out in the reading before for the asking. A search asks a reading whether
     * anything is left before it fixes the next term in it, so what is there to carry on from is
     * already there.
     */
    private ConstraintState<InputAtom> carriedOn(StructuralContext under) {
        // A condition taken in moves the rules every fixing is put onto, so a reading made by
        // taking one in has no fixing to carry on from.
        if (oneMoreFixed == null) {
            return null;
        }
        ConstraintState<InputAtom> had = oneMoreFixed.rulesBefore().get(under);
        if (had == null) {
            return null;
        }
        NumericTerm term = oneMoreFixed.term();
        for (Map.Entry<NumericTerm, Fixed> each : fixed.entrySet()) {
            if (each.getKey().equals(term) || !each.getValue().isOne()
                    || !stands(Set.of(each.getKey()), under)) {
                continue;
            }
            Optional<NumericDomain.Bounds> ran = oneMoreFixed.runsBefore().get(each.getKey());
            if (ran == null
                    || !Objects.equals(whereOneTermRuns(each.getKey(), false), ran.orElse(null))) {
                return null;
            }
        }
        return fixed.get(term).isOne() && stands(Set.of(term), under)
                ? holding(had, term, under) : had;
    }

    /**
     * The same rules, with what one prerequisite of the context says about the values taken in.
     *
     * <p>Exhaustive over {@link StructuralContext.Assumption}, with no {@code default}, and this is
     * the one place a context is turned into what it means. A prerequisite of a kind added later
     * stops this compiling rather than joining the ones the rules were never told about — which is
     * how a container came to say whose rules were read without saying that it holds something.
     *
     * <p>That a value turned out to be a case says nothing here, and that is not it going unread:
     * the rules of that case are in this state and the names its value shares are spelled as the
     * numbers they stand at, which is the whole of what the narrowing means. There is no number in
     * it left over to state.
     *
     * <p>That a container holds something is a number, and one no clause writes: it is what the
     * question assumed by naming a position inside it. Said only where this reading measures the
     * container by how many it holds — where it does not, there is no subject to say it of, and what
     * the rules leave is wider rather than wrong.
     */
    private ConstraintState<InputAtom> alsoStating(ConstraintState<InputAtom> rules,
                                                   StructuralContext.Assumption said,
                                                   StructuralContext under) {
        return switch (said) {
            case StructuralContext.Assumption.TheCaseAt _ -> rules;
            case StructuralContext.Assumption.HoldingSomething it -> {
                NumericTerm counted = howManyItHolds(it.container());
                if (counted == null) {
                    yield rules;
                }
                InputAtom atom = called(counted, under);
                NumberSpace space = spaceOf(rules.numbers(), counted, atom);
                yield space == null ? rules : rules.taking(
                        LinearForm.<InputAtom>atomMinusConstant(atom, ExactRatio.ONE),
                        Rel.GE, Map.of(atom, space));
            }
            // And that it holds none is a number as well, said where the same count is.
            case StructuralContext.Assumption.HoldingNothing it -> {
                NumericTerm counted = howManyItHolds(it.container());
                yield counted == null ? rules : startedAt(rules, counted, Count.of(0), under);
            }
        };
    }

    /** {@code rules} with {@code term} standing at {@code at}, or as they were where nothing
     *  spaces it. */
    private ConstraintState<InputAtom> startedAt(ConstraintState<InputAtom> rules,
                                                 NumericTerm term, Place at,
                                                 StructuralContext under) {
        InputAtom atom = called(term, under);
        NumberSpace space = spaceOf(rules.numbers(), term, atom);
        return space == null ? rules : rules.taking(LinearForm.<InputAtom>atomMinusConstant(atom,
                Count.number(at).exactly()), Rel.EQ, Map.of(atom, space));
    }

    /**
     * {@code rules} with {@code term} at what its walk starts from, where it is a walk over a
     * container {@code under} holds none in ({@link NumericTerm#walkedOver}): what the elements of
     * the container of none come to.
     */
    private ConstraintState<InputAtom> walkedOverNothing(ConstraintState<InputAtom> rules,
                                                         NumericTerm term,
                                                         StructuralContext under) {
        TermPath walked = term.walkedOver();
        Place start = walked == null || !under.emptyContainers().contains(walked) ? null
                : whereTheWalkStarts(term);
        return start == null ? rules : startedAt(rules, term, start, under);
    }

    /**
     * What the walk {@code term} is starts from, as the operation states it
     * ({@link Accumulation#identity}): nought for a sum, and for how many of the values are one
     * value. Null where the walk starts from no number.
     */
    private static Place whereTheWalkStarts(NumericTerm term) {
        ValueName.Stdlib operation = switch (term) {
            case NumericTerm.TakenOver over -> over.takenAs() instanceof TakenAs.HowManyItHolds
                    ? null : over.operation();
            case NumericTerm.TakenOf taken -> taken.operation();
            default -> null;
        };
        if (operation == null) {
            return Count.of(0);
        }
        Accumulation walk = DefaultBoundOperationFacts.get().accumulation(operation);
        return walk == null ? null : switch (walk.identity()) {
            case ZERO -> Count.of(0);
            case ONE -> Count.of(1);
            case EMPTY -> null;
        };
    }

    /**
     * Whether every one of these terms stands in the values {@code under} describes.
     *
     * <p>Asked as whether the context already says what each of them needs, and not as whether it
     * could. A condition about a case holds of the rows that are that case; a context that has not
     * settled which case the value is is one such a condition says nothing in, and taking it in
     * there would state it of every row. The two questions agree wherever a context is built from
     * everything taken in — which is where these are asked from today, and not a reason to ask the
     * weaker one.
     *
     * <p>What a term needs is what the place it stands at needs ({@link NumericTerm#standsAt}): a
     * total needs its container to be there, and not to hold something.
     */
    private static boolean stands(Collection<NumericTerm> terms, StructuralContext under) {
        for (NumericTerm term : terms) {
            if (!under.covers(StructuralContext.of(term.standsAt()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * What this reading has been told stands, from everything taken in so far.
     *
     * <p>Assembled here and nowhere else, out of the three things that can say a value is a case:
     * where a fixing put a number, what a condition was taken in about, and — where a question is
     * being answered — what the question names. A reader working it out from the paths it happens to
     * hold would answer the same question two ways as soon as two of them were taken in.
     *
     * <p>In the order the terms are written down, which is a settled order and not the order they
     * arrived in. Two things said under two cases contradict whichever was said first, and a
     * disagreement carrying the order the questions were asked in would name the two narrowings one
     * way round for one caller and the other way round for the next.
     */
    private StructuralContext.Merge accumulated() {
        StructuralContext.Merge had = accumulated;
        if (had != null) {
            return had;
        }
        StructuralContext.Merge made = whereItStands();
        accumulated = made;
        return made;
    }

    /** {@link #accumulated}, worked out. */
    private StructuralContext.Merge whereItStands() {
        Listing terms = listing();
        return contexts.standing(terms.lineage(), () -> whereTheyStand(terms.listed()));
    }

    /**
     * The terms fixed and taken in: handed on by the reading this one was made from where it was
     * ({@link #listing}), and otherwise listed here, once.
     */
    private Listing listing() {
        Listing had = listing;
        if (had != null) {
            return had;
        }
        List<NumericTerm> taken = new ArrayList<>();
        assumed.forEach(each -> taken.addAll(each.terms()));
        had = new Listing(contexts.nothingListed, List.of()).fixing(List.copyOf(fixed.keySet()))
                .takingIn(List.copyOf(taken));
        listing = had;
        return had;
    }

    /**
     * The terms a reading has fixed and taken in, in the order {@link #accumulated} puts them in
     * ({@link Listed#ORDER}), and what they were listed by.
     *
     * <p>The list is the reading's, and goes when the reading does. It is a function of the
     * lineage, but a lineage is held by every one made from it, and by every standing kept by it
     * ({@link Contexts#standing}): a list held there would be held as long as anything listed after
     * it, and a path of readings one term apart would hold a list of each length.
     */
    private record Listing(Lineage lineage, List<Listed> listed) {

        /** These, with {@code terms} fixed after the ones fixed before and listed before what was
         *  taken in. */
        Listing fixing(List<NumericTerm> terms) {
            return terms.isEmpty() ? this : new Listing(lineage.then(terms, false),
                    Listed.with(listed, Listed.of(terms, false, lineage.fixedSoFar)));
        }

        /** These, with {@code terms} taken in after everything taken in before. */
        Listing takingIn(List<NumericTerm> terms) {
            return terms.isEmpty() ? this : new Listing(lineage.then(terms, true),
                    Listed.with(listed, Listed.of(terms, true, lineage.takenSoFar)));
        }
    }

    /**
     * What a reading's terms were listed by: the lineage of the reading it was made from, and the
     * terms it added, fixed or taken in, in the order they arrived. Two readings of one lineage list
     * the same terms in the same order ({@link Listing}), which settles where they stand together,
     * so it is what that is kept by ({@link Contexts#standing}).
     *
     * <p>Its hash is worked out once, of the one before and the terms added, and two lineages are
     * compared only up to where they are one lineage. A search makes a reading for each value it
     * tries of a term, and kept by every term they list, each would be hashed and compared over a
     * path hundreds of terms long.
     *
     * <p>Every lineage of one input starts at the one its contexts hold
     * ({@link Contexts#nothingListed}), and the same terms added to one lineage again are the
     * lineage made the first time, for as long as anything lists by it ({@link #then}). A search
     * takes the same conditions in again from one reading many times over — trying each condition
     * and keeping the ones that narrow, cutting a region on either side, folding a way's steps
     * again from where they were kept — and readings made so have the lineage the first had, and
     * are not compared term by term down to where each was made. One made where that one was
     * forgotten is equal all the same, compared further.
     *
     * <p>Two readings listing the same terms by another lineage are kept apart, which only works
     * where they stand out again.
     *
     * <p>It holds what it adds and how many were listed before, and nothing worked out of all
     * the terms: everything made from it, and every standing kept by it, holds it.
     */
    private static final class Lineage {

        private final Lineage before;
        private final List<NumericTerm> added;
        private final boolean takenIn;
        private final int hash;
        /** How many of the terms were fixed, and how many taken in. */
        private final int fixedSoFar;
        private final int takenSoFar;
        /**
         * The lineages {@link #then} made, held weakly: one a reading still lists by is found
         * again, and one nothing lists by any more is not kept for it. Null until {@link #then} is
         * first asked.
         *
         * <p>Each by itself, and as itself only weakly, so that what is held never reaches what it
         * is found by.
         */
        private Map<Lineage, WeakReference<Lineage>> made;

        Lineage(Lineage before, List<NumericTerm> added, boolean takenIn) {
            this.before = before;
            this.added = added;
            this.takenIn = takenIn;
            this.hash = 31 * (31 * (before == null ? 0 : before.hash) + added.hashCode())
                    + Boolean.hashCode(takenIn);
            int fixedBefore = before == null ? 0 : before.fixedSoFar;
            int takenBefore = before == null ? 0 : before.takenSoFar;
            this.fixedSoFar = takenIn ? fixedBefore : fixedBefore + added.size();
            this.takenSoFar = takenIn ? takenBefore + added.size() : takenBefore;
        }

        /** This, with {@code terms} added, fixed or taken in. */
        synchronized Lineage then(List<NumericTerm> terms, boolean taking) {
            Lineage one = new Lineage(this, terms, taking);
            if (made == null) {
                made = new WeakHashMap<>();
            } else if (made.get(one) instanceof WeakReference<Lineage> held
                    && held.get() instanceof Lineage had) {
                return had;
            }
            made.put(one, new WeakReference<>(one));
            return one;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Lineage given)) {
                return false;
            }
            Lineage one = this;
            Lineage other = given;
            while (one != other) {
                if (one == null || other == null || one.hash != other.hash
                        || one.takenIn != other.takenIn || !one.added.equals(other.added)) {
                    return false;
                }
                one = one.before;
                other = other.before;
            }
            return true;
        }
    }

    /**
     * A term where {@link #accumulated} lists it: its spelling, the place it stands at
     * ({@link NumericTerm#standsAt}), and where it was listed — among what was fixed or what was
     * taken in after it, and how far along.
     *
     * <p>{@link #ORDER} is the spelling's, and two terms spelled alike are in the order they were
     * listed: what was fixed first, then what was taken in, each in the order it arrived. That is a
     * whole order, so a list in it with more terms put where they go is the list those terms would
     * have been put in order with ({@link #with}).
     */
    private record Listed(Spelling spelling, TermPath place, boolean takenIn, int at) {

        static final Comparator<Listed> ORDER = (one, other) -> {
            int bySpelling = one.spelling.compareTo(other.spelling);
            if (bySpelling != 0) {
                return bySpelling;
            }
            if (one.takenIn != other.takenIn) {
                return one.takenIn ? 1 : -1;
            }
            return Integer.compare(one.at, other.at);
        };

        /** {@code terms} listed as fixed, or as taken in, from {@code at} on. */
        static List<Listed> of(List<NumericTerm> terms, boolean takenIn, int at) {
            List<Listed> out = new ArrayList<>(terms.size());
            for (NumericTerm term : terms) {
                out.add(new Listed(term.spelling(), term.standsAt(), takenIn, at++));
            }
            return out;
        }

        /** {@code before}, in order, with each of {@code more} put where it goes: the two lists
         *  in order merged, so that listing many terms at once costs one pass and one sort of
         *  them. */
        static List<Listed> with(List<Listed> before, List<Listed> more) {
            List<Listed> added = new ArrayList<>(more);
            added.sort(ORDER);
            List<Listed> out = new ArrayList<>(before.size() + added.size());
            int one = 0;
            int other = 0;
            while (one < before.size() || other < added.size()) {
                if (other == added.size() || (one < before.size()
                        && ORDER.compare(before.get(one), added.get(other)) <= 0)) {
                    out.add(before.get(one++));
                } else {
                    out.add(added.get(other++));
                }
            }
            return Collections.unmodifiableList(out);
        }
    }

    /**
     * Where the numbers of {@code listed} stand together, which is settled by the terms and the
     * order they are listed in and by nothing a reading holds: not the values fixed, not the rules.
     *
     * <p>Each place once: a place put together with itself is what it was.
     */
    private static StructuralContext.Merge whereTheyStand(List<Listed> listed) {
        Set<TermPath> places = new LinkedHashSet<>();
        listed.forEach(each -> places.add(each.place()));
        StructuralContext.Merge merged = new StructuralContext.Merge.Together(
                StructuralContext.NONE);
        for (TermPath place : places) {
            if (!(merged instanceof StructuralContext.Merge.Together it)) {
                return merged;
            }
            merged = it.context().merge(StructuralContext.of(place));
        }
        return merged;
    }

    /**
     * The context a question over {@code terms} is answered in, or the disagreement that says no
     * value is being asked about.
     *
     * <p>The question's own and what has already been taken in, together. Built from the question
     * alone, a region that has fixed a number under one case would answer about another as though
     * nothing had been said.
     *
     * <p>A disagreement is an answer and not a misuse. Numbers under two cases of one sum, asked of
     * together or taken in one after another, are numbers no row gives values to at once — which is
     * what a reader asking whether some element can meet two relations is asking — so a question
     * over them runs nowhere ({@link #projectionOf}), and a region they were taken into holds
     * nothing ({@link #emptiness}). Answered wide instead, "nothing bounds it" would be read as the
     * rules leaving them open.
     *
     * <p>Each term where it stands ({@link NumericTerm#standsAt}): a question about what a
     * container's elements come to is asked of the container of none as well.
     */
    private StructuralContext.Merge asking(Collection<NumericTerm> terms) {
        StructuralContext.Merge merged = accumulated();
        for (NumericTerm term : terms) {
            if (!(merged instanceof StructuralContext.Merge.Together it)) {
                return merged;
            }
            merged = it.context().merge(StructuralContext.of(term.standsAt()));
        }
        return merged;
    }

    /**
     * Where each position of this input sits, in the order they are declared.
     *
     * <p>What a proof of emptiness names a place out of, so the order is the model's and not a
     * traversal's: the parameters in the order the behavior takes them, and the positions of each in
     * the order its value declares them. Read off a map salted once per run, which position a
     * refusal names would move between runs of the same compiler.
     *
     * <p>The parameter and the declaration's own name joined, because the two spellings are the same
     * place or the report names one nobody wrote. A field of the record a clause was written on is
     * {@code x} there and {@code p.x} here, and this is where it becomes the second.
     *
     * <p>Everything here is somewhere in the input. The value a proof would call itself is the
     * behavior's whole input, which no reading names and no parameter is — so a parameter carrying
     * nothing of its own comes out as the parameter and not as the value the proof is about.
     */
    private java.util.SequencedMap<InputAtom, Emptiness.AtAField.Where>
            positions(StructuralContext under) {
        java.util.SequencedMap<InputAtom, Emptiness.AtAField.Where> made =
                new LinkedHashMap<>();
        underAContext(under).carried().forEach((root, carried) -> carried.named().forEach(
                // Off the subject and not off the reading it arrived from. A field the cases of a
                // sum share is one place named by the sum's rules and by the case's, and the two
                // arrive here as one subject — so the place is the one that subject stands at,
                // which is what the subject itself says.
                // What a newtype wraps is at no name of its own, so the place is the value.
                (atom, path) -> made.put(atom, placeOf(atom, root, path))));
        return Collections.unmodifiableSequencedMap(made);
    }

    /**
     * Where a subject of this input sits, for a proof that names a place.
     *
     * <p>Asked of the subject, which is the one thing that knows. A subject the reading it came from
     * has a name for arrives here under a name of this input's, and that name carries the place — so
     * the place a proof names and the place a report renders are one spelling and cannot part.
     *
     * <p>A subject with a name and no place is this reading disagreeing with itself: what the
     * reading handed over as sitting somewhere would have arrived as something to be equal to and
     * nothing more, and every rule about it would have stopped meeting the rules the value above
     * wrote about the same place.
     */
    private static Emptiness.AtAField.Where placeOf(InputAtom atom, TermPath root, String path) {
        if (!(atom instanceof InputAtom.Named named)) {
            throw new IllegalStateException(
                    "`" + root.discriminated() + "` names a subject at `" + path + "` that arrived"
                            + " here with no place, so nothing can say where a proof about it is");
        }
        return new Emptiness.AtAField.Where.In(named.place());
    }

    /**
     * What this input calls the number at one of a value's coordinates.
     *
     * <p>The name and not a place, because a name is what the coordinate is about: what the cases
     * of a sum share is named at the sum and stands at a position under each of them, so a subject
     * turned into one of those positions would be one of however many the name reaches, chosen by
     * nothing.
     */
    private InputAtom called(TermPath root, NumberAt<RuleKey> at, StructuralContext under) {
        return atomAt(standingUnder(pathOf(root, at.position()), under), at.of());
    }

    /** The same, of a term this input holds. One number under one name whichever side it arrives
     *  from — the reading of a declaration, or a form a caller wrote. */
    private InputAtom called(NumericTerm term, StructuralContext under) {
        // A number no place names is named by the term, under the value whose rules what it is
        // read from stands under ({@link NumericTerm#atItsPlace}).
        NumberAt.OfWhatNumber which = term.atItsPlace();
        if (which == null) {
            return new InputAtom.Computed(
                    rootOf(standingUnder(term.subjectPath(), under)).root().toString(), term);
        }
        TermPath subject = term.subjectPath();
        if (!anyNarrowingHeld(under)) {
            UnderARoot at = roots.standingAt(subject);
            return roots.named(at, which);
        }
        UnderARoot at = rootOf(subject);
        return atomAt(standingUnder(pathOf(at.root(), at.named()), under), which);
    }

    /**
     * What a total the rules of the value at {@code root} speak of is called here: the name of the
     * term a body reading the same total holds, so a rule bounding it or relating it to another
     * number reaches a search asking about that term — or null where no term is made for it, and
     * it stays a subject nothing here names. The term is put in {@code spokenOf}, for what it
     * comes to as the totals of its places to be said with the rules ({@link #withWhatItAddsUp}).
     */
    private InputAtom totalCalled(TermPath root, FieldDomains.TotalSpokenOf total,
                                  StructuralContext under, Set<NumericTerm> spokenOf) {
        if (!(total.operation() instanceof ValueName.Stdlib operation)) {
            return null;
        }
        TermPath container = standingUnder(pathOf(root, total.container()), under);
        NumericTerm term = totals.termOf(new TotalOfTheElements(operation,
                container.element(), new ElementValue.Affine(total.each().over(fields ->
                        LinearForm.atom(ElementProjection.ofFields(fields))))));
        if (term == null) {
            return null;
        }
        spokenOf.add(term);
        return called(term, under);
    }

    /**
     * {@code rules} with what {@code term} comes to as the totals of the places it adds up said
     * as well ({@link TotalsOfTheInput#whatItAddsUp}): the total of twice each amount is twice
     * the total of the amounts. Onto the rules and not met against an answer, since it relates
     * two numbers and says nothing of either alone. The rules as they were where it is no such
     * total, or where a number in it is spaced by nothing.
     *
     * <p>Of the numbers, and not of what a row works out. A total of one place no row works out
     * may be past where its order stops while the total asked is not — the numbers less one of
     * the greatest {@code Int} and two come to it, and the numbers come to two past it — so the
     * totals of the places are held to nothing here but this, and where their order stops is
     * said only where a question asks of them, as of every term.
     */
    private ConstraintState<InputAtom> withWhatItAddsUp(ConstraintState<InputAtom> rules,
                                                        NumericTerm term,
                                                        StructuralContext under) {
        LinearForm<NumericTerm> parts = totals.whatItAddsUp(term);
        LinearForm<NumericTerm> same = parts == null ? null
                : LinearForm.atom(term).minus(parts).orNull();
        if (same == null) {
            return rules;
        }
        Map<InputAtom, NumberSpace> spaces = new LinkedHashMap<>();
        for (NumericTerm each : same.coefs().keySet()) {
            InputAtom atom = called(each, under);
            NumberSpace space = spaceOf(rules.numbers(), each, atom);
            if (space == null) {
                return rules;
            }
            spaces.put(atom, space);
        }
        LinearForm<InputAtom> over = over(same, under);
        return over == null ? rules : insideItsOrder(rules.taking(over, Rel.EQ, spaces),
                NumericTerms.ordered(List.of(term)), under);
    }

    /** Whether any narrowing this context selects is one of the readings this input holds, which
     *  is what {@link #standingUnder} moves a place by. */
    private boolean anyNarrowingHeld(StructuralContext under) {
        for (OpenedRules opened : byRoot.values()) {
            if (opened.opening() instanceof RootOpening.Refined it && under.holds(it)) {
                return true;
            }
        }
        return false;
    }

    /** Where a value's own rules put a coordinate, as a place of this input. */
    private static TermPath pathOf(TermPath root, RuleKey named) {
        return root.then(named.steps());
    }

    /**
     * The subject at a place: the nearest value whose rules can name it, and what those rules call
     * it.
     *
     * <p>The nearest, so that a place reached from two readings is one subject. A field the cases of
     * a sum share is named by the sum's rules and by the case's, and named by the sum it would be a
     * number standing under however many cases there are — chosen by nothing.
     */
    private InputAtom.Named atomAt(TermPath place,
                                   NumberAt.OfWhatNumber kind) {
        UnderARoot at = rootOf(place);
        return roots.named(at, kind);
    }

    /**
     * Where a place stands once every narrowing this context selects has been taken.
     *
     * <p><b>All of them at once and not one crossing at a time.</b> What the rules of a value above
     * say about a name its cases share is what they say about the number standing under the case,
     * and a question can select narrowings under several sums — so a clause relating two of those
     * names is about two numbers under two cases. Renamed a crossing at a time, either copy of the
     * clause still spells the other name the way the value above wrote it, and the two copies
     * relate nothing when they are met.
     *
     * <p>Nothing moves under a narrowing this context has not selected. A shared name whose case is
     * undecided is one number all the same, standing at the sum's own name — and the rules about it
     * stay one relation until a context says which case the value turned out to be.
     *
     * <p>Run to a fixed point rather than swept once, because a name two narrowings down is moved by
     * the outer one before the inner one can see it. Today the readings are held in the order the
     * walk opened them, outermost first, so one sweep settles every name — which is a fact about a
     * map's order and not about what a name means.
     */
    private TermPath standingUnder(TermPath place, StructuralContext under) {
        boolean moved = true;
        while (moved) {
            moved = false;
            for (OpenedRules opened : byRoot.values()) {
                if (!(opened.opening() instanceof RootOpening.Refined it)
                        || !under.holds(it)) {
                    continue;
                }
                TermPath deeper = it.crossing().standingUnderTheCase(place);
                if (deeper != null) {
                    place = deeper;
                    moved = true;
                }
            }
        }
        return place;
    }

    /**
     * The rules with what one term is on its own taken in.
     *
     * <p>Three things, and none of them is a clause: a value the caller fixed it at, what the
     * position measured at it was read to hold, and what the term guarantees of itself. All three
     * are true whether or not any clause ever named the coordinate, and they are put onto the rules
     * rather than met against the answer so that they are solved together with the relations.
     *
     * <p>Ends that are not numbers are left out, because what is being added to is the arithmetic. A
     * position ordered by its own values has ends that are values — a string stops at {@code "A"} —
     * and that end survives where a form is one term taken as itself ({@link #runsBetween}), which
     * is the only shape such a position is ever asked in.
     */
    private ConstraintState<InputAtom> holding(ConstraintState<InputAtom> rules, NumericTerm term,
                                               StructuralContext under) {
        STEPS_PUT_ON.incrementAndGet();
        // And what a total of a form of each element's places comes to as the totals of those
        // places, which is as much what the term is as its own range: a rule bounding the totals
        // of the places bounds it.
        rules = withWhatItAddsUp(rules, term, under);
        // And what a walk over a container the question holds none in starts from.
        rules = walkedOverNothing(rules, term, under);
        NumericDomain.Bounds runs = whereOneTermRuns(term, false);
        if (runs == null || (asCut(runs.min()) == null && asCut(runs.max()) == null)) {
            return rules;
        }
        InputAtom atom = called(term, under);
        NumberSpace space = spaceOf(rules.numbers(), term, atom);
        if (space == null) {
            return rules;
        }
        return insideItsOrder(rules.taking(atom, numbersOf(runs), Map.of(atom, space)),
                NumericTerms.ordered(List.of(term)), under);
    }

    /** A range with only the ends the arithmetic has a number for. */
    private static NumericDomain.Bounds numbersOf(NumericDomain.Bounds runs) {
        return new NumericDomain.Bounds(
                asCut(runs.min()) == null ? null : runs.min(),
                asCut(runs.max()) == null ? null : runs.max());
    }

    /**
     * What is said of the values of one term: how they are spaced, and where their order stops.
     *
     * <p>What the rules already record about it where they record anything, and what its type says
     * where they do not. Asked of the rules first because that is where the two could disagree, and
     * one number spaced two ways is the naming and the typing disagreeing rather than something to
     * pick the safer of.
     *
     * <p>The type and not whether a rule happened to mention the number. What these rules hold
     * under a context is what the declarations said and nothing a caller fixed, so a number no
     * clause names is spaced here by its order — the order the reading of its value spaced it by,
     * whether or not anything is fixed.
     *
     * <p>Null where nothing says. A bound may not be taken in on a number whose spacing is guessed —
     * a strict bound is either wrongly sharpened on it or silently left blunt — so what is not
     * known is left out, and what the rules leave is then wider rather than wrong.
     */
    private NumberSpace spaceOf(NumericDomain<InputAtom> rules, NumericTerm term,
                                InputAtom atom) {
        NumberSpace had = rules.spaceOf(atom);
        if (had != null) {
            return had;
        }
        if (ruleReading == null) {
            return null;
        }
        // The order this reading measures the term on, which is the same answer every other reader
        // of it gets. Worked out here from the positions alone, a term whose subject the reading
        // stopped above — a field every case of a sum spreads is one — was spaced by nothing while
        // the order was there to be had, and a count under more steps than the enumeration goes
        // down would lose the floor every count has.
        Carrier carrier = ordersOf(term).answered();
        return carrier == null ? null : carrier.space();
    }

    @Override
    public NumericDomain.Bounds runsBetween(LinearForm<NumericTerm> form) {
        if (form.coefs().isEmpty()) {
            return null;
        }
        // What the declarations were read to prove. Where they admit no value there are no lines
        // owed, which a range cannot say, so a reader drawing lines asks
        // projectionOfTheDeclarations; a caller looking for somewhere to put a value asks the
        // region face. Both keep the difference ({@link #projectionOf}).
        return switch (projectionOf(form, false)) {
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds bounds) -> bounds;
            case NumericDomain.FormProjection.NothingIsLeft _ -> NumericDomain.Bounds.OPEN;
        };
    }

    @Override
    public NumericDomain.FormProjection projectionOfTheDeclarations(NumericTerm term) {
        return projectionOf(LinearForm.atom(term), false);
    }

    /**
     * The region's face of the same question, which keeps the answer a range cannot hold.
     *
     * <p>Null where the form weighs no term, which is a question about nothing rather than an answer
     * about a form.
     */
    public NumericDomain.FormProjection projectionOf(LinearForm<NumericTerm> form) {
        return projectionOf(form, true);
    }

    /**
     * Where {@code term} runs, with what each of {@code alongside} is on its own taken in as well.
     *
     * <p>A relation between two terms bounds one by the other's ends, and an end the other has only
     * by its type is on the rules only if that term is put on them. Asked of the term alone, the
     * range comes back as wide as its own type while the terms still to be chosen leave it far less.
     *
     * <p>Beside and not instead: {@code alongside} only adds what is known of {@code term}. Terms
     * that cannot stand under one context together, or with {@code term}, are terms no row has
     * together, and a row is what the answer is about — so it is the answer of {@code term} on its
     * own, and not the answer of whichever of them were met first. The set is taken whole or not at
     * all, which is what makes the answer the same whatever order {@code alongside} is in.
     */
    public NumericDomain.FormProjection projectionOf(NumericTerm term,
                                                     Collection<? extends NumericTerm> alongside) {
        LinearForm<NumericTerm> form = LinearForm.atom(term);
        // Nothing beside is the question the other face puts, and its answer is kept there: one
        // question is worked out in one place.
        if (alongside.isEmpty()) {
            return projectionOf(form, true);
        }
        ProjectionAsked question = new ProjectionAsked(form, true, Set.copyOf(alongside));
        NumericDomain.FormProjection had = projections.get(question);
        if (had != null) {
            return had;
        }
        held(term);
        alongside.forEach(this::held);
        List<NumericTerm> asked = new ArrayList<>(alongside.size() + 1);
        asked.add(term);
        asked.addAll(alongside);
        had = asking(asked) instanceof StructuralContext.Merge.Together(StructuralContext under)
                ? acrossTheGroups(under, form, true, List.copyOf(alongside))
                : projectionOf(form, true);
        projections.put(question, had);
        return had;
    }

    /** The same, where the class the declarations hold a value to is or is not what its ends are
     *  held to ({@link #classFixedAt}). */
    private NumericDomain.FormProjection projectionOf(LinearForm<NumericTerm> form,
                                                      boolean andTheDeclared) {
        if (form.coefs().isEmpty()) {
            return null;
        }
        ProjectionAsked question = new ProjectionAsked(form, andTheDeclared, Set.of());
        NumericDomain.FormProjection had = projections.get(question);
        if (had != null) {
            return had;
        }
        had = projectedOut(form, andTheDeclared);
        projections.put(question, had);
        return had;
    }

    /** {@link #projectionOf}, worked out. */
    private NumericDomain.FormProjection projectedOut(LinearForm<NumericTerm> form,
                                                      boolean andTheDeclared) {
        form.coefs().keySet().forEach(this::held);
        // Projected out of the rules, which is one question with one answer. The rules of every
        // parameter are said together and what each number is on its own is said onto them, so what
        // a form runs between is read off that space rather than assembled out of per-parameter
        // answers — assembling is what a rule spanning two parameters cannot survive.
        //
        // Under the context this question is asked in, which is what says which of those rules are
        // about the row being asked about at all. Where no one value has these numbers together
        // with what was taken in, no row gives the form a value, and it runs nowhere.
        return switch (asking(form.coefs().keySet())) {
            case StructuralContext.Merge.Together(StructuralContext under) ->
                    acrossTheGroups(under, form, andTheDeclared, List.of());
            case StructuralContext.Merge.Disagreeing _ ->
                    new NumericDomain.FormProjection.NothingIsLeft();
        };
    }

    /**
     * The contexts a question over {@code terms} is answered across: {@code under}, or — where one
     * of them, or a term this reading fixed or took in, is a walk over a container {@code under}
     * says nothing of ({@link NumericTerm#walkedOver}) — that container holding something and
     * holding none, each asked in turn, as the cases of a sum are.
     *
     * <p>Asked only of the container holding something, a question about what its elements add
     * up to would leave out every row where it holds none, where they add up to what the walk
     * starts from; asked of neither, it would leave that number free there.
     *
     * <p>Every way of {@link #MOST_CONTAINERS_ASKED_BOTH_WAYS} of them at most, the first the
     * terms name, since the ways are as many as two to the power of the containers. The rest are
     * asked as nothing says of them: what that answers is wider and never narrower, and
     * {@code settled} is set false where any was left so, since an emptiness the ways would have
     * shown may then not be.
     */
    private List<StructuralContext> eitherWay(StructuralContext under,
                                              Collection<NumericTerm> terms, boolean[] settled) {
        List<TermPath> open = openContainers(under, terms);
        if (open.size() > MOST_CONTAINERS_ASKED_BOTH_WAYS) {
            // Only the containers the question can turn on: what the rules leave a number is what
            // the part of them that weighs it leaves, so a container walked only by numbers of
            // other parts is no case of what is asked, however many there are.
            open = groupsOf(under, terms).groups().stream().filter(ContainerGroups.Group::reached)
                    .flatMap(each -> each.containers().stream()).toList();
        }
        if (open.size() > MOST_CONTAINERS_ASKED_BOTH_WAYS) {
            settled[0] = false;
        }
        return holdingEachWay(under,
                open.stream().limit(MOST_CONTAINERS_ASKED_BOTH_WAYS).toList());
    }

    /**
     * The groups the containers of a question over {@code terms} are kept in
     * ({@link ContainerGroups}): a number is in the group of the part of the rules that weighs it
     * ({@link NumericDomain#partOf}), and numbers walking one container are in one group, whether
     * or not what {@code under} says of the container settles how it holds.
     *
     * <p>What the rules leave the numbers of one part does not turn on the other parts, since no
     * rule relates them, so a container that only the numbers of other parts walk cannot change
     * it, and a contradiction is in one part. But rules are not the only relations: what a total
     * comes to as the totals of its places ({@link #withWhatItAddsUp}) is put on when a number is
     * asked of, and relates numbers of one container whatever the rules say, so a container
     * settled by {@code under} still keeps its numbers together.
     */
    private ContainerGroups groupsOf(StructuralContext under, Collection<NumericTerm> terms) {
        return groupsOf(under, terms, effectiveConstraints(under).numbers());
    }

    /** The same, with the parts of the rules {@code numbers} says. */
    private ContainerGroups groupsOf(StructuralContext under, Collection<NumericTerm> terms,
                                     NumericDomain<InputAtom> numbers) {
        List<NumericTerm> every = new ArrayList<>(terms);
        every.addAll(fixed.keySet());
        assumed.forEach(each -> every.addAll(each.terms()));
        Set<NumericTerm> asked = new HashSet<>(terms);
        ContainerGroups groups = new ContainerGroups();
        for (NumericTerm each : every) {
            Object part = null;
            if (stands(Set.of(each), under)) {
                int at = numbers.partOf(called(each, under));
                part = at < 0 ? each : (Object) at;
            }
            TermPath walked = each.walkedOver();
            groups.say(each, part, walked, walked != null && under.says(walked),
                    asked.contains(each));
        }
        return groups;
    }

    /**
     * What a form runs between, asked of each group its numbers are in by itself and added up.
     *
     * <p>The form is the sum of its pieces, one for each group, and what the rules leave a piece
     * does not turn on how any other group's containers hold: the part of the rules that weighs it
     * is not the others', and no number of it walks a container of another group. The pieces'
     * ranges therefore add to what the form runs between, where asked of every combination of how
     * the groups' containers hold they would be as many as two to the power of all of them. Each
     * group is asked of {@link #MOST_CONTAINERS_ASKED_BOTH_WAYS} of its containers each way at most.
     *
     * <p>Where nothing is left for one piece there is nothing left for the form. A sum of ranges
     * no number can be written for is left open on that side, which is wider and never narrower.
     */
    private NumericDomain.FormProjection acrossTheGroups(
            StructuralContext under, LinearForm<NumericTerm> form, boolean andTheDeclared,
            List<NumericTerm> alongside) {
        Set<NumericTerm> asked = new LinkedHashSet<>(form.coefs().keySet());
        asked.addAll(alongside);
        ContainerGroups groups = groupsOf(under, asked);
        Map<Object, Map<NumericTerm, ExactRatio>> pieces = new LinkedHashMap<>();
        for (NumericTerm term : NumericTerms.inOrder(form.coefs().keySet())) {
            pieces.computeIfAbsent(groups.keyOf(term), _ -> new LinkedHashMap<>())
                    .put(term, form.coefs().get(term));
        }
        NumericDomain.Bounds total = null;
        boolean first = true;
        for (Map.Entry<Object, Map<NumericTerm, ExactRatio>> piece : pieces.entrySet()) {
            LinearForm<NumericTerm> own = new LinearForm<>(
                    first ? form.constant() : ExactRatio.ZERO, piece.getValue());
            first = false;
            List<StructuralContext> ways = holdingEachWay(under, groups.containersOf(piece.getKey())
                    .stream().limit(MOST_CONTAINERS_ASKED_BOTH_WAYS).toList());
            if (!(across(ways, each -> runsIn(each, own, andTheDeclared, alongside))
                    instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds within))) {
                return new NumericDomain.FormProjection.NothingIsLeft();
            }
            if (total == null) {
                total = within;
            } else {
                NumericDomain.Bounds added = total.plus(within);
                total = added == null ? NumericDomain.Bounds.OPEN : added;
            }
        }
        return new NumericDomain.FormProjection.Within(
                total == null ? NumericDomain.Bounds.OPEN : total);
    }

    /** The containers a question over {@code terms} walks that {@code under} says nothing of,
     *  the terms' own first. */
    private List<TermPath> openContainers(StructuralContext under, Collection<NumericTerm> terms) {
        List<NumericTerm> every = new ArrayList<>(terms);
        every.addAll(fixed.keySet());
        assumed.forEach(each -> every.addAll(each.terms()));
        Set<TermPath> open = new LinkedHashSet<>();
        for (NumericTerm each : every) {
            TermPath walked = each.walkedOver();
            if (walked != null && !under.says(walked)) {
                open.add(walked);
            }
        }
        return List.copyOf(open);
    }

    /** {@code under} with each of {@code containers} holding something and holding none, in every
     *  combination. */
    private static List<StructuralContext> holdingEachWay(StructuralContext under,
                                                          List<TermPath> containers) {
        List<StructuralContext> out = new ArrayList<>(List.of(under));
        for (TermPath container : containers) {
            List<StructuralContext> both = new ArrayList<>(out.size() * 2);
            for (StructuralContext each : out) {
                both.add(each.holding(container));
                both.add(each.holdingNothing(container));
            }
            out = both;
        }
        return out;
    }

    /**
     * Which containers an emptiness is asked of each way of holding, one choice after another:
     * every choice of {@link #MOST_CONTAINERS_ASKED_BOTH_WAYS} of the {@code open} ones where there
     * are more than that and few enough to choose among, and none of them beyond that.
     *
     * <p>An emptiness shown with some containers asked each way and the rest as nothing says of
     * them is shown, since the rest are asked as wider, so a choice that shows it is enough. Which
     * containers come first is the order the fixed and the taken-in terms happen to be held in, and
     * a proof that was there for a container only when it came among the first would be a proof
     * the order decides; asked of every choice, it is the containers and not their order that does.
     */
    private static List<List<TermPath>> choicesOfContainers(List<TermPath> open) {
        if (open.size() <= MOST_CONTAINERS_ASKED_BOTH_WAYS) {
            return List.of(open);
        }
        if (open.size() > MOST_CONTAINERS_CHOSEN_AMONG) {
            return List.of(List.of());
        }
        List<List<TermPath>> out = new ArrayList<>();
        int[] at = new int[MOST_CONTAINERS_ASKED_BOTH_WAYS];
        for (int i = 0; i < at.length; i++) {
            at[i] = i;
        }
        while (true) {
            List<TermPath> chosen = new ArrayList<>();
            for (int each : at) {
                chosen.add(open.get(each));
            }
            out.add(chosen);
            int moved = at.length - 1;
            while (moved >= 0 && at[moved] == open.size() - at.length + moved) {
                moved--;
            }
            if (moved < 0) {
                return Collections.unmodifiableList(out);
            }
            at[moved]++;
            for (int i = moved + 1; i < at.length; i++) {
                at[i] = at[i - 1] + 1;
            }
        }
    }

    /** The same, for a question that does not ask whether its answer settled. */
    private List<StructuralContext> eitherWay(StructuralContext under,
                                              Collection<NumericTerm> terms) {
        return eitherWay(under, terms, new boolean[] {true});
    }

    /**
     * How many containers a question is asked of each way of holding something or none
     * ({@link #eitherWay}). Not a figure a search stops at: past it nothing is given up but how
     * narrow the answer is, and an emptiness so asked is said not to have looked to the end.
     */
    private static final int MOST_CONTAINERS_ASKED_BOTH_WAYS = 3;

    /** How many containers an emptiness is asked of every choice of a few among; more than that
     *  are asked of none each way, which is a choice no order of them can change. */
    private static final int MOST_CONTAINERS_CHOSEN_AMONG = 8;

    /** What {@code each} answers across {@code contexts} together: the range spanning every one
     *  a value is left in, and nothing left where none is. */
    private static NumericDomain.FormProjection across(
            List<StructuralContext> contexts,
            Function<StructuralContext, NumericDomain.FormProjection> each) {
        NumericDomain.Bounds spanned = null;
        for (StructuralContext one : contexts) {
            if (each.apply(one) instanceof NumericDomain.FormProjection.Within(
                    NumericDomain.Bounds within)) {
                spanned = spanned == null ? within : NumericDomain.Bounds.spanning(spanned, within);
            }
        }
        return spanned == null ? new NumericDomain.FormProjection.NothingIsLeft()
                : new NumericDomain.FormProjection.Within(spanned);
    }

    /**
     * A run of {@code term} every value of which, at the term's own spacing, the rules leave it —
     * or null where that is not shown ({@link NumericDomain#wholeRunOf}).
     *
     * <p>Not what {@link #projectionOf} answers, which is where the values lie and may be wider.
     *
     * <p>About the run and nothing else. A value taken out of it, or a class of whole numbers it is
     * held to, are asked of the region beside this. Where no one value has the term together with
     * what was taken in, no row gives it a value, so it runs nowhere and no run is shown whole.
     *
     * <p>A row is values the terms' orders hold, so the rows are asked for inside where the order
     * of every number the rules speak of stops: those the declarations' readings carry in with
     * their rules, and each term this reading puts on, the asked one among them
     * ({@link #insideItsOrder}).
     */
    NumericDomain.Bounds wholeRunOf(NumericTerm term) {
        Optional<NumericDomain.Bounds> had = wholeRuns.get(term);
        if (had == null) {
            had = Optional.ofNullable(runShownWhole(term));
            wholeRuns.put(term, had);
        }
        return had.orElse(null);
    }

    /**
     * A run of {@code term} and the values the rules hold it away from, every value of the run
     * but those being one the rules leave it — or null where that is not shown
     * ({@link NumericDomain#wholeRunBesidesItsHolesOf}).
     *
     * <p>Read as {@link #wholeRunOf} reads, but only where the containers it walks hold something
     * or none the one way: a run across several ways is one run only where each way's run is, and
     * a hole of one way is no hole of another.
     */
    NumericDomain.RunBesidesItsHoles wholeRunBesidesItsHolesOf(NumericTerm term) {
        Optional<NumericDomain.RunBesidesItsHoles> had = runsBesidesHoles.get(term);
        if (had == null) {
            had = Optional.ofNullable(runShownWholeBesidesItsHoles(term));
            runsBesidesHoles.put(term, had);
        }
        return had.orElse(null);
    }

    private NumericDomain.RunBesidesItsHoles runShownWholeBesidesItsHoles(NumericTerm term) {
        List<StructuralContext> ways = waysAsked(term);
        if (ways == null || ways.size() != 1) {
            return null;
        }
        return rulesAlong(term, ways.getFirst()).numbers()
                .wholeRunBesidesItsHolesOf(called(term, ways.getFirst()));
    }

    /**
     * Every way the containers {@code term} is read through hold something or none
     * ({@link #eitherWay}), or null where the question is not answered together.
     */
    private List<StructuralContext> waysAsked(NumericTerm term) {
        return asking(List.of(term))
                instanceof StructuralContext.Merge.Together(StructuralContext under)
                ? eitherWay(under, List.of(term)) : null;
    }

    /**
     * The rules of {@code way} that a run of {@code term} is read of: those it holds, inside where
     * the order of every number they speak of stops ({@link #insideItsOrder}), with what
     * {@code term} and every number taken in is on its own ({@link #holding}).
     *
     * <p>Every number taken in, and not only the one asked. A run is of values some row takes,
     * and a row holds each number where it can be: a condition tying the year of one date to the
     * year of another leaves the first a value only where the second has one, and the second's
     * own run — the years its date lies in — is no rule anybody took in. Asked of {@code term}
     * alone, the second is any number, and a year no row has is shown taken.
     */
    private ConstraintState<InputAtom> rulesAlong(NumericTerm term, StructuralContext way) {
        ConstraintState<InputAtom> rules = holding(effectiveConstraints(way), term, way);
        for (NumericTerm each : takenInBeside(term)) {
            if (stands(List.of(each), way)) {
                rules = holding(rules, each, way);
            }
        }
        return insideItsOrder(rules, NumericTerms.ordered(List.of(term)), way);
    }

    /** Every number a condition taken in names but {@code term}, each once, in the one order. */
    private List<NumericTerm> takenInBeside(NumericTerm term) {
        Set<NumericTerm> taken = new LinkedHashSet<>();
        assumed.forEach(each -> taken.addAll(each.terms()));
        taken.remove(term);
        return NumericTerms.inOrder(taken);
    }

    /**
     * Where {@code term} runs in a row: with every number taken in still to be chosen, the
     * numbers a run shown whole holds where they can be ({@link #rulesAlong}).
     */
    public NumericDomain.FormProjection projectionOfARow(NumericTerm term) {
        return projectionOf(term, takenInBeside(term));
    }

    private NumericDomain.Bounds runShownWhole(NumericTerm term) {
        // Across every way the containers it walks hold something or none ({@link #eitherWay}):
        // a run shown whole in each that leaves the term a value, where those are one run.
        List<StructuralContext> ways = waysAsked(term);
        if (ways == null) {
            return null;
        }
        TermOrders orders = ways.size() == 1 ? null : ordersOf(term);
        Granularity spacing = orders == null || orders.answered() == null ? null
                : orders.answered().spacing();
        if (ways.size() > 1 && spacing == null) {
            return null;
        }
        NumericDomain.Bounds out = null;
        for (StructuralContext each : ways) {
            if (ways.size() > 1 && runsIn(each, LinearForm.atom(term), true, List.of())
                    instanceof NumericDomain.FormProjection.NothingIsLeft) {
                continue;
            }
            NumericDomain.Bounds run = rulesAlong(term, each).numbers()
                    .wholeRunOf(called(term, each));
            if (run == null) {
                return null;
            }
            out = out == null ? run : oneRun(out, run, spacing);
            if (out == null) {
                return null;
            }
        }
        return out;
    }

    /** The run {@code one} and {@code other} are together on {@code spacing}, where they are one:
     *  they share a value, or one is a single value next to the other. Null where they are
     *  apart. */
    private static NumericDomain.Bounds oneRun(NumericDomain.Bounds one,
                                               NumericDomain.Bounds other, Granularity spacing) {
        for (NumericDomain.Bounds[] pair : List.of(new NumericDomain.Bounds[] {one, other},
                new NumericDomain.Bounds[] {other, one})) {
            NumericDomain.Bounds point = pair[1];
            if (point.min() != null && point.max() != null && point.min().inclusive()
                    && point.max().inclusive() && point.min().at().sameAs(point.max().at())
                    && point.min().at() instanceof Count at) {
                NumericDomain.Bounds joined = pair[0].joining(at, spacing);
                return joined.admits(at) ? joined : null;
            }
        }
        return one.meet(other).holdsAValue() ? NumericDomain.Bounds.spanning(one, other) : null;
    }

    /**
     * {@code rules} with where the order each of {@code terms} is counted on stops recorded, by
     * what this input calls it under {@code under} ({@link Carrier#whereItStops}).
     *
     * <p>Said where a term is put on the rules, as its spacing is, and not gathered where a
     * question is asked: what was put on by a reading made before this one is carried in its
     * rules, and a question that listed the terms again would know only the ones it was handed. A
     * term whose order is not known has none recorded, and a system it is in is not shown to leave
     * a row.
     *
     * @param terms in the one order, which is the order they are recorded in
     */
    private ConstraintState<InputAtom> insideItsOrder(ConstraintState<InputAtom> rules,
                                                      NumericTerms.InOrder terms,
                                                      StructuralContext under) {
        Map<InputAtom, NumberSpace> told = new LinkedHashMap<>();
        for (NumericTerm each : terms.terms()) {
            TermOrders orders = ordersOf(each);
            Carrier order = orders == null ? null : orders.answered();
            if (order != null) {
                InputAtom atom = called(each, under);
                // Spaced as the rules already have it, where they have it: the ends are what this
                // adds, and a position is spaced one way.
                Granularity spacing = rules.numbers().spacingOf(atom);
                told.put(atom, NumberSpace.stopping(
                        spacing == null ? order.spacing() : spacing, order.whereItStops()));
            }
        }
        return rules.told(told);
    }

    /**
     * The same, in a context a caller already holds.
     *
     * <p>For a reader that is walking contexts rather than answering a question in the one this
     * value accumulated — which is the fold that asks how many a container holds under a case, where
     * the context is the one the fold has reached and not the one anybody fixed.
     */
    private NumericDomain.FormProjection runsIn(StructuralContext under,
                                                LinearForm<NumericTerm> form,
                                                boolean andTheDeclared,
                                                List<NumericTerm> alongside) {
        return runsIn(under, form, andTheDeclared, alongside, new boolean[] {true});
    }

    /**
     * The same, and {@code settled} set false where the closure it read the range from stopped
     * short ({@link NumericDomain#isSettledAndComposed}). A reader that acts on a range it will not
     * be told is narrower than the rules leave has to ask.
     */
    private NumericDomain.FormProjection runsIn(StructuralContext under,
                                                LinearForm<NumericTerm> form,
                                                boolean andTheDeclared,
                                                List<NumericTerm> alongside,
                                                boolean[] settled) {
        ConstraintState<InputAtom> rules = effectiveConstraints(under);
        // Walked by the terms: what each one brings in is taken onto the state the one before it
        // left, and a form says which terms it weighs without saying which was written first.
        Set<NumericTerm> brought = new LinkedHashSet<>(form.coefs().keySet());
        brought.addAll(alongside);
        for (NumericTerm term : NumericTerms.inOrder(brought)) {
            rules = holding(rules, term, under);
        }
        // What the rules leave, carried as what it is. A reading that admits no assignment says so
        // here and goes on saying it: read back as a range with neither end, it would widen whoever
        // met it and the proof would leave with it — and every search downstream would spend what it
        // is allowed on a region these rules already refuse.
        // Where this input's own form cannot be carried — a caller's two spellings of one number
        // weighed by coefficients too far apart in scale for the exact arithmetic to add — nothing
        // here is refused: an open range is the sound answer with less, and never `NothingIsLeft`,
        // which this method's own callers already read as a proof.
        LinearForm<InputAtom> over = over(form, under);
        NumericDomain.Bounds projected;
        if (over == null) {
            projected = NumericDomain.Bounds.OPEN;
        } else if (rules.numbers().projectionOf(over)
                instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds within)) {
            projected = within;
            settled[0] &= rules.numbers().isSettledAndComposed();
        } else {
            return new NumericDomain.FormProjection.NothingIsLeft();
        }
        // One term taken as itself, which is the arithmetic being the identity rather than a second
        // answer to the same question. It is also the only shape a position the arithmetic cannot
        // count is ever asked in — a form adds its terms together and two strings have no sum — so
        // this is where a floor written as a value rather than as a number survives at all.
        NumericTerm only = onlyTermOf(form);
        if (only == null) {
            return new NumericDomain.FormProjection.Within(projected);
        }
        // And the ends of what is left held to the values the term may be. What the rules say of
        // the term is a range, and a bound a caller took in sits at a number that need not be one of
        // them — so the ends are cut inward to where one is, the same as the ends of the term's own
        // run are, and a search that names an end names a number the rules leave. Where what is left
        // holds none of them there is nothing left.
        NumericDomain.Bounds held = betweenValuesOf(only,
                meeting(projected, whereOneTermRuns(only, andTheDeclared)), andTheDeclared);
        return held.holdsAValue() ? new NumericDomain.FormProjection.Within(held)
                : new NumericDomain.FormProjection.NothingIsLeft();
    }

    /**
     * A form of this input's terms, as one over the numbers the rules are about.
     *
     * <p><b>Added and not overwritten, because this is a fold and not a renaming.</b> A term carries
     * which measure was written and a number does not, so two terms can be one number — and where a
     * form weighs both of them, what that number is weighed by is the two coefficients together.
     * Written as a renaming, {@code List.length(p.xs) + Set.size(p.xs)} would come back weighing
     * that count once, which is a form the caller did not write and a range that is not the one they
     * asked about.
     *
     * <p>The other way round from {@link souther.compiler.numeric.NumericDomain#over}, and the two
     * are not the same act. Carrying a rule across may not put two positions under one name — that
     * would say they are one number, which nobody said. Reading a caller's form may, because the
     * caller wrote two spellings of a number this input has one of.
     */
    private LinearForm<InputAtom> over(
            LinearForm<NumericTerm> form, StructuralContext under) {
        List<LinearForm<InputAtom>> terms = new ArrayList<>();
        terms.add(LinearForm.constant(form.constant()));
        form.coefs().forEach((term, coef) ->
                terms.add(LinearForm.weighing(called(term, under), coef)));
        // A caller's own spellings of one number can weigh it by coefficients a model's own
        // decimals put too far apart in scale for the exact arithmetic to add. Null, then, in the
        // one word every reader of a `LinearForm` already has for "not a form" — this is a fold and
        // not a renaming, so there is no single coefficient to fall back on that would not be a
        // second answer to a question the caller did not ask. Added as one sum, so whether they are
        // held does not turn on which spelling came first.
        return LinearForm.sum(terms).orNull();
    }

    @Override
    public Quantities given(Map<NumericTerm, Place> more) {
        return fixing(more);
    }

    /**
     * The same, answered as this reading rather than as one of the faces it wears.
     *
     * <p>What refining hands back is the state, and {@link Quantities} and {@link SearchRegion} are
     * two ways of asking it. Typed by either of them, the other has to put back what it knows —
     * which is a cast, and a cast is a check the compiler is not doing. The two faces stay apart
     * because they answer different questions; what they refine is one thing and is typed as one.
     */
    ReadQuantities fixing(Map<NumericTerm, Place> more) {
        if (more.isEmpty()) {
            return this;
        }
        Map<NumericTerm, Fixed> both = new LinkedHashMap<>(fixed);
        for (Map.Entry<NumericTerm, Place> each : more.entrySet()) {
            NumericTerm term = held(each.getKey());
            both.merge(term, new Fixed(each.getValue(), each.getValue()),
                    (had, one) -> had.and(one.least()));
        }
        // A fixing already made changes nothing, so it is this value and not a copy of it — the way
        // a condition already taken in is. A copy would answer every question this one has already
        // answered by working it out again.
        if (both.equals(fixed)) {
            return this;
        }
        // The terms fixed for the first time are listed after the ones fixed before, in the order
        // they arrive, and before what was taken in.
        List<NumericTerm> firstFixed = new ArrayList<>();
        for (NumericTerm term : both.keySet()) {
            if (!fixed.containsKey(term)) {
                firstFixed.add(term);
            }
        }
        return new ReadQuantities(byRoot, roots, byPath, totals, cases, typeAt, both,
                ruleReading, assumed, heldAgainst, contexts, oneMoreThan(both), oneMoreTaken,
                unfixed(), listing().fixing(List.copyOf(firstFixed)));
    }

    /**
     * {@code both} as these fixings with one term more, where it is that: every term fixed here
     * fixed there where it is here, and one other — which a map that keeps the order its entries
     * arrived in has at the end, the shape the rules with the fixings in them can be carried on
     * from. Null where it is anything else.
     */
    private OneMoreFixed oneMoreThan(Map<NumericTerm, Fixed> both) {
        if (both.size() != fixed.size() + 1) {
            return null;
        }
        NumericTerm added = null;
        for (Map.Entry<NumericTerm, Fixed> each : both.entrySet()) {
            Fixed had = fixed.get(each.getKey());
            if (had == null) {
                added = each.getKey();
            } else if (!had.equals(each.getValue())) {
                return null;
            }
        }
        return new OneMoreFixed(added, withTheFixings, whereEachTermRuns);
    }

    /**
     * Why nothing is left, or empty where nothing proved it.
     *
     * <p><b>Worked out from what is fixed, and not from how it came to be fixed.</b> Two positions
     * fixed at values neither can take are two contradictions, and which of them a caller hears
     * about is not something the model says — kept as the first one a fixing happened to meet, the
     * answer would carry the order the questions were asked in. So nothing is remembered along the
     * way: the same accumulation answers the same thing, whichever way round it was reached and
     * whether it arrived in one call or four.
     *
     * <p>Looked for in one order, which is a settled order and not a preference. A position fixed at
     * two values contradicts without anything being read; a value the term itself cannot take
     * contradicts against what the term guarantees; two things fixed under cases no value is both
     * of contradict against where they were fixed and against nothing else; and what the
     * declarations refuse is theirs to refuse. Everything a caller said comes before everything the
     * declarations say, because what a caller said is what the caller can go and change. The terms
     * are taken in the order they are written down, so two contradictions of one kind are told
     * apart by where they sit rather than by when they were found.
     */
    @Override
    public StringsOfOneLength stringsOfOneLength(TermPath at) {
        // Refused where no value this reading holds is around the place, the way a term under
        // nothing this behavior takes is refused: "no format holds it" would be said of a place
        // this reading has never been.
        if (rootOf(at) == null) {
            throw new IllegalArgumentException("`" + at + "` is under nothing this input takes,"
                    + " so there is nothing here to say what strings it holds");
        }
        Position position = byPath.get(at);
        Type string = typeAt.apply(at);
        NumericTerm.TakenOf length = position == null || string == null ? null
                : NumericTerm.TakenOf.howManyHeldAt(ValueName.Stdlib.operation("String", "length"),
                        at, string, ruleReading.source().inners(),
                        ruleReading.source().symbols());
        Integer held = length == null ? null : position.codePointsHeld(length);
        if (held == null
                || !(position.admitted().approximation() instanceof ValueSet.Matching(var format))) {
            return null;
        }
        // Each string of the format is one the rules leave only where the format is the whole of
        // what they say, and a value only where the format's sequence is one a String holds.
        StringsHeldAsWritten everyOneHeld = position.completeness()
                instanceof AdmissibleSet.Completeness.Complete ? format.heldAsWritten() : null;
        return new StringsOfOneLength(format, everyOneHeld, held);
    }

    @Override
    public Optional<EmptyInput> emptiness() {
        Optional<EmptyInput> had = emptiness;
        if (had != null) {
            return had;
        }
        boolean[] settled = {true};
        Optional<EmptyInput> made = whyNothingIsLeft(settled);
        emptinessSettled = settled[0];
        emptiness = made;
        return made;
    }

    /**
     * Whether {@link #emptiness} looked at every rule to the end, so that a value this one is made
     * from by saying fewer of its fixings and rules was shown empty wherever this one is not.
     *
     * <p>Saying more can only take values away, and a reading that kept every proof it made would
     * show a value empty wherever one it refines is. This one does where each closure it asked
     * settled and composed every bound and the readings beside them decided what they were asked.
     * Where one stopped short, it can show the coarser value empty and this one not.
     */
    boolean emptinessIsSettled() {
        return emptiness().isPresent() || emptinessSettled;
    }

    /**
     * Whether the rules and what was taken in leave {@code term} at {@code at} and nowhere else.
     *
     * <p>Asked of this reading with nothing fixed ({@link #unfixed}). A fixing only narrows what is
     * left, so a position pinned without the fixings is pinned with them, and what a fixing of
     * this very position meets is asked of the fixing itself; a reading that fixes more is then
     * refused wherever one fixing less is, as {@link #emptinessIsSettled} has it. A position only
     * the fixings of other positions pin is one a search does not offer the hole to
     * ({@link #apartAt}), so nothing is offered that a refusal here would have saved.
     */
    private boolean pinnedAt(NumericTerm term, Place at) {
        return unfixed().projectionOf(LinearForm.atom(term))
                instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds runs)
                && runs.min() != null && runs.max() != null
                && runs.min().inclusive() && runs.max().inclusive()
                && runs.min().at().sameAs(at) && runs.max().at().sameAs(at);
    }

    /**
     * Whether {@code at} is in a run the order leaves the value at {@code value} ({@link
     * #orderedRegionAt}) and of the class it is held to ({@link #classAt}). A place that is no whole
     * number is no member of a class and is not asked of one.
     */
    private boolean mayStandAt(NumericTerm.ValueOf value, Place at) {
        OrderedRuns apart = orderedRegionAt(value);
        return (apart == null || apart.admits(at))
                && (!(at instanceof Count count) || !count.exactly().isWhole()
                        || !(count.exactly().floor() instanceof ExactAnswer.Held<BigInteger> whole)
                        || classAt(value).holds(whole.value()));
    }

    /**
     * {@link #emptiness}, worked out.
     *
     * @param settled set false where a reading it rests on stopped short, which is only ever asked
     *                of the rules said together: the sentences before them are about the fixings and
     *                answer whatever the readings do
     */
    private Optional<EmptyInput> whyNothingIsLeft(boolean[] settled) {
        List<Map.Entry<NumericTerm, Fixed>> inOrder = inOrder();
        for (Map.Entry<NumericTerm, Fixed> each : inOrder) {
            if (!each.getValue().isOne()) {
                return Optional.of(new EmptyInput.TwoValuesAtOnePosition(each.getKey(),
                        each.getValue().least(), each.getValue().most()));
            }
        }
        for (Map.Entry<NumericTerm, Fixed> each : inOrder) {
            NumericDomain.Bounds own = each.getKey().intrinsicBounds();
            if (!own.admits(each.getValue().least())) {
                return Optional.of(new EmptyInput.OutsideWhereThePositionRuns(each.getKey(),
                        each.getValue().least()));
            }
        }
        // And a position standing where a rule holds it away from. Beside the two above and for
        // their reason: what contradicts is the value against what was taken in about it, and the
        // declarations were never asked. A hole is no part of the arithmetic, so nothing further
        // down would find this.
        for (Map.Entry<NumericTerm, Fixed> each : inOrder) {
            if (each.getValue().isOne()
                    && apartAt(each.getKey()).has(each.getValue().least())) {
                return Optional.of(new EmptyInput.WhereARuleHoldsThePositionApart(each.getKey(),
                        each.getValue().least()));
            }
        }
        // And a position the rules pin to a place it is held apart from. A hole is refused by
        // whatever puts the position at it, and an equation taken in puts it there as surely as a
        // fixing does: a line naming a value is asked as one, and the hole the way left at that
        // value has to answer it.
        for (Assumed taken : assumed) {
            if (taken instanceof Assumed.ApartFrom hole && pinnedAt(hole.term(), hole.at())) {
                return Optional.of(new EmptyInput.WhereARuleHoldsThePositionApart(hole.term(),
                        hole.at()));
            }
        }
        // And two positions held against each other, each fixed where the other is not on the
        // side the rule holds it to. No arithmetic carries the two, so this is where it is seen.
        for (HeldAgainst against : heldAgainst) {
            if (standingAt(against.left()) instanceof Place left
                    && standingAt(against.right()) instanceof Place right
                    && !against.rel().holds(Integer.signum(left.compareTo(right)))) {
                return Optional.of(new EmptyInput.HeldAgainstAnotherWhereItIsNot(against.left(),
                        left, against.right(), right));
            }
        }
        // Two things fixed under cases no one value is both of. Said here rather than by the rules,
        // for the reason a position fixed at two values is: what contradicts is the pair of
        // assignments, and the declarations were never asked.
        StructuralContext.Merge merged = accumulated();
        if (merged instanceof StructuralContext.Merge.Disagreeing it) {
            return Optional.of(new EmptyInput.TwoRefinementsAtOnePosition(
                    it.why().at(), it.why().one(), it.why().other()));
        }
        StructuralContext under = ((StructuralContext.Merge.Together) merged).context();
        // And a value fixed outside the class its position is held to, or between two runs the order
        // leaves it, which is a place a rule on the way holds it away from as a hole is. Both are
        // read beside the arithmetic and not in it — a remainder and a part of a date are numbers of
        // their own there, and nothing ties them back to the value, and a choice between two ranges
        // is there the range around them — so the rules said together below would leave the fifteenth
        // of a month to a value held to the first of each.
        for (Map.Entry<NumericTerm, Fixed> each : inOrder) {
            if (each.getKey() instanceof NumericTerm.ValueOf value && each.getValue().isOne()
                    && !mayStandAt(value, each.getValue().least())) {
                return Optional.of(new EmptyInput.WhereARuleHoldsThePositionApart(value,
                        each.getValue().least()));
            }
        }
        // And what the rules leave once they are all said together, which is the one thing that
        // answers it. Every parameter's reading is in here, renamed, so there is nothing a
        // per-parameter reading could add — and a contradiction between two parameters, or between a
        // declaration and something a caller took in, can be seen nowhere else.
        //
        // The fixings are in there too ({@link #effectiveConstraints}), and this is the only place
        // that can see what they contradict. The sentences above hold a fixing against the position
        // it is at; what a rule relating two positions refuses is a fact about the assignment, and
        // neither position's own range holds it.
        //
        // Asked of every way of holding something or none the containers walked by what was fixed
        // and taken in can be ({@link #eitherWay}), as a sum is asked of its cases: the input is
        // empty only where every one of them is, and the proof is the first one's.
        List<TermPath> open = openContainers(under, List.of());
        Set<List<TermPath>> choices = new LinkedHashSet<>();
        if (open.size() > MOST_CONTAINERS_ASKED_BOTH_WAYS) {
            settled[0] = false;
            // Each group of containers by itself: a contradiction is in one part of the rules, so
            // the containers of the others are no part of what shows it, and what is asked of one
            // group does not turn on how many containers stand beside it.
            for (ContainerGroups.Group each : groupsOf(under, List.of()).groups()) {
                choices.addAll(choicesOfContainers(each.containers()));
            }
        }
        choices.addAll(choicesOfContainers(open));
        for (List<TermPath> chosen : choices) {
            Optional<EmptyInput> proof = Optional.empty();
            boolean everyWayRefused = true;
            for (StructuralContext each : holdingEachWay(under, chosen)) {
                switch (viability(each, null, settled)) {
                    case Viability.ProvedImpossible it -> {
                        if (proof.isEmpty()) {
                            proof = Optional.of(new EmptyInput.ProvedByTheDeclarations(it.why()));
                        }
                    }
                    // Neither of these is a proof. One says nothing showed the input empty and
                    // the other says this reading did not look, and a caller that read either as
                    // "there is a value" would be reading the absence of a proof as one.
                    case Viability.MayStand _ -> everyWayRefused = false;
                    case Viability.NotRead _ -> {
                        settled[0] = false;
                        everyWayRefused = false;
                    }
                }
                if (!everyWayRefused) {
                    break;
                }
            }
            if (everyWayRefused && proof.isPresent()) {
                return proof;
            }
        }
        return Optional.empty();
    }

    /**
     * Whether anything stands under {@code under}, and what showed it where nothing does.
     *
     * <p><b>The alternatives a value has are quantified over, not met.</b> What the rules of the
     * values a context names leave is one part of the answer; the other is that the context has not
     * said which case every sum turned out to be, and a sum has a value wherever any of its cases
     * does. So a case its own rules refuse takes nothing with it while a sibling stands, and the
     * input is empty only where every alternative of some sum is impossible.
     *
     * <p>Depth first, and it stops at the first alternative that may stand: what is being asked is
     * whether any assignment of cases leaves anything, so one that does is the whole answer. Each
     * sum is walked where it stands and its alternatives are asked about what is under them, so
     * what this walks is the choices one structure offers and never the product of two — see
     * {@link #inside}, which says what that gives up.
     *
     * <p><b>The structures a value has at once are a conjunction, and the cases of one of them are a
     * choice.</b> So what is folded here is {@link Viability#with} and what is folded across the
     * cases of a sum is {@link Viability#oneOf}, and the difference is which of three answers wins.
     * A structure this reading never finished with may not hide what the structure beside it
     * proved — read as a choice, whichever of the two the fields happen to declare first would
     * settle whether the input is refused at all.
     */
    private Viability viability(StructuralContext under, TermPath below, boolean[] settled) {
        ConstraintState.Verdict here = effectiveConstraints(under).verdict(positions(under));
        if (here.proof().isPresent()) {
            return new Viability.ProvedImpossible(here.proof().get());
        }
        settled[0] &= here.settled();
        Viability standing = new Viability.MayStand();
        for (CasesRead sum : cases) {
            // A sum inside a case is a place to ask about only once the value is that case, and one
            // this context has already settled is not a choice any more.
            if (!under.covers(StructuralContext.of(sum.sum()))
                    || under.refinements().at(sum.sum()) != null
                    || !inside(sum.sum(), below)) {
                continue;
            }
            standing = standing.with(across(sum, under, settled));
            // Everything else it may say is already said. Kept going only for the one answer that
            // is not yet in hand, which is a proof — what a caller is told is the first the model
            // writes down, and the rest of the walk cannot change it.
            if (standing instanceof Viability.ProvedImpossible) {
                return standing;
            }
        }
        for (OpenedRules opened : byRoot.values()) {
            if (!(opened.opening() instanceof RootOpening.Inside it)
                    || under.nonEmptyContainers().contains(it.container())
                    || !under.covers(StructuralContext.of(it.container()))
                    || !inside(it.container(), below)) {
                continue;
            }
            standing = standing.with(holds(it.container(), under, settled));
            if (standing instanceof Viability.ProvedImpossible) {
                return standing;
            }
        }
        return standing;
    }

    /**
     * Whether a structure is one this step of the fold answers for.
     *
     * <p><b>Each structure is folded where it stands and nowhere else.</b> A sum beside the one
     * being walked is not part of what its alternatives come to: it has the same cases whichever way
     * that one turned out, so answering for it again under each alternative would refuse the
     * alternative for what stands beside it — and the place a proof names would be whichever of the
     * two the fields happen to declare first.
     *
     * <p>What that gives up is a pair: two structures the declarations relate can be impossible
     * together while each of them stands alone, and folded apart that is a proof nobody makes. It is
     * the direction this may be wrong in — no proof rather than a proof of the wrong thing — and it
     * is what keeps a walk of the alternatives from being the product of every choice in the input.
     */
    private static boolean inside(TermPath structure, TermPath below) {
        return below == null || structure.isAtOrUnder(below);
    }

    /**
     * What a container and the values it holds come to together.
     *
     * <p><b>An element nothing can build refuses the container only where the container cannot be
     * empty.</b> A container that may hold none is a value whatever is true of what it would hold,
     * so what its element's rules refuse is a row nobody has to write rather than an input nobody
     * can. The two are one question asked in the order the model settles it: how many the rules
     * leave it, and then — only where they leave it no way to be empty — whether anything can stand
     * inside it.
     *
     * <p>Where nothing says how many it holds, nothing is proved. A reading that took an unmeasured
     * container for one that must hold something would refuse a model for a rule nobody wrote.
     */
    private Viability holds(TermPath container, StructuralContext under, boolean[] settled) {
        NumericTerm counted = howManyItHolds(container);
        if (counted == null) {
            return new Viability.MayStand();
        }
        // A floor under how many it holds, where the rules leave one. Rules that admit no assignment
        // leave no floor to read, and what nothing stands under is answered where the rules are
        // asked whether they hold anything — said here, this would be a container proved non-empty
        // out of a reading that proves nothing at all.
        NumericDomain.Bounds many =
                runsIn(under, LinearForm.atom(counted), false, List.of(), settled)
                        instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds bounds)
                        ? bounds : null;
        if (many == null || CountDomain.leastFrom(many.min()) < 1) {
            return new Viability.MayStand();
        }
        Viability inside = viability(under.holding(container), container, settled);
        return inside instanceof Viability.ProvedImpossible it
                ? new Viability.ProvedImpossible(new Emptiness.AtAField(
                        new Emptiness.AtAField.Where.In(container.toString()),
                        new Emptiness.NonEmptyCollectionWithNoElement(it.why())))
                : inside;
    }

    /**
     * What the cases of one sum come to together.
     *
     * <p>All of them, because that is what makes the proof a proof: picking one to speak for the
     * rest would answer a question about which case is at fault that nothing asked. And a case this
     * walk never entered stops the proof rather than joining it — nothing was shown about it, which
     * is not the same as its having been shown to hold nothing.
     */
    private Viability across(CasesRead sum, StructuralContext under, boolean[] settled) {
        List<Viability> alternatives = new ArrayList<>();
        for (Map.Entry<Refinement, CaseOutcome> each : sum.outcomes().entrySet()) {
            alternatives.add(switch (each.getValue()) {
                // Naming the case builds it, so there is a value here whatever the rules do to the
                // others.
                case CaseOutcome.StandsAlone _ -> new Viability.MayStand();
                // Impossible because the rules leave the case nothing, which is what the reading of
                // the position settled when it said the case was owed no row
                // ({@link Position#obligationCases}) — a refusal that holds whether or not every
                // rule was read. Not because the walk did not go down it: how far a walk goes is
                // the other arm, and reading this one as that would be a proof made out of where
                // this compiler stopped.
                case CaseOutcome.RefusedByTheRules _ ->
                        new Viability.ProvedImpossible(new Emptiness.ConflictingRules());
                case CaseOutcome.NotWalked _ -> {
                    settled[0] = false;
                    yield new Viability.NotRead();
                }
                case CaseOutcome.Opened _ -> viability(under.and(sum.sum(), each.getKey()),
                        sum.sum().refine(each.getKey()), settled);
            });
        }
        // Where every case is refused, the sum is refused by all of them together and the place is
        // where it stands. Which of the three answers wins is the choice's to say and not this
        // caller's.
        return Viability.oneOf(alternatives, refused -> new Emptiness.AtAField(
                new Emptiness.AtAField.Where.In(sum.sum().toString()),
                new Emptiness.AcrossEveryCase(refused)));
    }

    /**
     * What is fixed, in the order the terms are written down.
     *
     * <p>Any order settled by the terms themselves would do; what may not decide it is the order the
     * fixings arrived in, which is the caller's business and not the model's.
     */
    private List<Map.Entry<NumericTerm, Fixed>> inOrder() {
        return NumericTerms.entriesInOrder(fixed);
    }

    /**
     * Whether some of {@code these} are in one group with some of {@code those} ({@link #groupsOf}):
     * weighed by one part of the rules, with what was taken in and what each of them adds up to
     * ({@link #withWhatItAddsUp}), which a question about it puts on ({@link #holding}), or
     * walking one container. What the rules leave the numbers of one group does not turn on
     * another's, which is what a form asked across the groups is split by. Said where they are
     * not asked together, or one of them is no number this reading answers for, since nothing
     * then shows they are apart.
     */
    boolean relates(Collection<NumericTerm> these, Collection<NumericTerm> those) {
        List<NumericTerm> all = new ArrayList<>(these);
        all.addAll(those);
        if (!all.stream().allMatch(this::answersFor)
                || !(asking(all) instanceof StructuralContext.Merge.Together(
                        StructuralContext under))) {
            return true;
        }
        ConstraintState<InputAtom> rules = effectiveConstraints(under);
        for (NumericTerm each : all) {
            rules = withWhatItAddsUp(rules, each, under);
        }
        ContainerGroups groups = groupsOf(under, all, rules.numbers());
        Set<Object> ofThese = new HashSet<>();
        these.forEach(each -> ofThese.add(groups.keyOf(each)));
        return those.stream().anyMatch(each -> ofThese.contains(groups.keyOf(each)));
    }

    /**
     * The term, where what it sits under is something this behavior takes.
     *
     * <p><b>Owned is not the same as known about.</b> The reading holds the positions the
     * enumeration found and the ones the measurement named, and nothing stops a rule from naming a
     * path outside both. A term at such a path is this input's and
     * is answered for — with whatever the term guarantees of itself and nothing the declarations
     * relate it to, because the reading has no position there for a relation to be about. Refused
     * instead, an ordinary rule naming a field of a field of a field stopped a measurement rather
     * than being measured.
     *
     * <p>What is refused is a term under something this behavior does not take, which no reading of
     * this input could ever have an answer for. Answered as an emptiness it would be a bug wearing
     * the words of a contradiction in the model; answered as unbounded it would be one wearing the
     * words of a model that says nothing.
     *
     * <p>Whether the path names a field the type actually has is settled where the term is made.
     * What arrives here is a term some reading of an expression produced, and this neither checks
     * nor could check it: a path is a location and the declarations are what say what is at one.
     */
    private NumericTerm held(NumericTerm term) {
        if (!answersFor(term)) {
            throw new IllegalArgumentException(
                    "`" + term.subjectPath().discriminated() + "` is under no value whose rules this"
                            + " reading holds and can name it by, so there is nothing here to answer"
                            + " about " + term);
        }
        return term;
    }

    /** The term a form is, where it is one term taken as itself, or null where it is arithmetic. */
    private static NumericTerm onlyTermOf(LinearForm<NumericTerm> form) {
        if (form.coefs().size() != 1 || form.constant().signum() != 0) {
            return null;
        }
        Map.Entry<NumericTerm, ExactRatio> one =
                form.coefs().entrySet().iterator().next();
        return one.getValue().equals(ExactRatio.ONE)
                ? one.getKey() : null;
    }

    /**
     * Where one term runs, as bounds rather than as something to add up.
     *
     * <p>Three things and they are not one thing. A value the caller fixed it at is where it stands
     * whether or not any clause ever named that coordinate; where the values it is answered from
     * leave it is where its values stop, on whatever order it is measured ({@link
     * #whereItsValuesAre}); and what the term guarantees of itself is true of every term of its
     * kind, which is how a count is never negative without a clause saying so.
     *
     * <p>What this does not do is turn them into numbers: a position ordered by its own values has
     * ends that are values — a string stops at {@code "A"} — and the arithmetic that adds terms
     * together has no word for one.
     */
    private NumericDomain.Bounds whereOneTermRuns(NumericTerm term, boolean andTheDeclared) {
        if (andTheDeclared) {
            return workedOutWhereOneTermRuns(term, true);
        }
        Optional<NumericDomain.Bounds> had = whereEachTermRuns.get(term);
        if (had != null) {
            return had.orElse(null);
        }
        NumericDomain.Bounds made = workedOutWhereOneTermRuns(term, false);
        whereEachTermRuns.put(term, Optional.ofNullable(made));
        return made;
    }

    /** {@link #whereOneTermRuns}, worked out. */
    private NumericDomain.Bounds workedOutWhereOneTermRuns(NumericTerm term,
                                                           boolean andTheDeclared) {
        NumericDomain.Bounds runs = meeting(whereItsValuesAre(term), term.intrinsicBounds());
        // And what was taken in about this position's own order. Here rather than with the
        // relations, because this is the one shape such a rule has: a bound on a carrier that counts
        // nothing is about one position, and the arithmetic that adds terms together has no word for
        // the place it names.
        runs = meeting(runs, boundsOnOrders().get(term));
        Fixed fixedAt = fixed.get(term);
        // Where two values were fixed there, between them: the rules leave nothing at all, which
        // {@link #emptiness} says, and a range that crossed itself is not something to hand a
        // caller that has not asked.
        return betweenValuesOf(term, fixedAt == null ? runs
                : meeting(runs, new NumericDomain.Bounds(Endpoint.inclusive(fixedAt.least()),
                        Endpoint.inclusive(fixedAt.most()))), andTheDeclared);
    }

    /**
     * {@code runs}, of a number of a position, with each end moved inward to where the number may
     * be: into a run the order leaves the position's value, and onto a member of the class the
     * number is held to.
     *
     * <p>A choice of ranges leaves the value runs apart, and an end a caller took in may fall
     * between two of them: past nought, a value held to nought or to a thousand and up starts at a
     * thousand.
     *
     * <p>A remainder fixed at a residue leaves the value the numbers of that class and no others,
     * which is no run — so what is said of the value is the run between the first of them and the
     * last the rules leave it ({@link HeldClass#hull}). A search that names a place at either end
     * names a member of the class, and one that named an end of the run itself would name a number
     * the remainder it was fixing refuses. A date held to the first of each month is the same.
     *
     * <p>The same holds of a remainder of the value by another divisor, which is the value's own
     * class by that divisor and so is held to the residue the two divisors can agree on: one number
     * leaves one remainder by each, and a remainder chosen without asking is one no value leaves
     * beside the first.
     *
     * <p>The runs apart are the declarations' as the declared class is, so {@code andTheDeclared}
     * says of both whether a line may still be drawn at the end that was written.
     */
    private NumericDomain.Bounds betweenValuesOf(NumericTerm term, NumericDomain.Bounds runs,
                                                 boolean andTheDeclared) {
        HeldClass held = classFixedAt(term, andTheDeclared);
        OrderedRuns apart = andTheDeclared && term instanceof NumericTerm.ValueOf value
                ? orderedRegionAt(value) : null;
        return apart == null ? held.hull(runs)
                : held.hull(runs == null ? apart : apart.meet(OrderedRuns.of(runs)));
    }

    /**
     * The class the value at {@code place} is held to: what the declarations hold it to, met with
     * the remainders fixed beside it.
     *
     * <p>What a search that chooses the value is held to besides the run it is chosen in: the
     * run's ends are of the class, and a number of the run is of it only where it is looked for in
     * it.
     */
    public HeldClass classAt(NumericTerm.ValueOf place) {
        return classFixedAt(place, true);
    }

    /** What the order the position {@code place} is the value of was read to leave it, or null
     *  where no rule of the order stops it or no position is there. */
    public OrderedRuns orderedRegionAt(NumericTerm.ValueOf place) {
        Position at = byPath.get(place.position());
        return at == null ? null : at.orderedRegion();
    }

    /**
     * The values the position {@code term} is read of was read to admit, or every value where no
     * position is there.
     *
     * <p>The position's own answer, as {@link #ownOf} is for where its numbers stop: what its rules
     * admit was worked out where the position was read, and read again here it would be a second
     * reading free to disagree with the first.
     */
    public ValueSet admittedAt(NumericTerm.FromOnePosition term) {
        Position at = byPath.get(term.position());
        return at == null ? ValueSet.ANY : at.admitted().approximation();
    }

    /**
     * The values the position's rules hold {@code term} to: the position's values for its own
     * value, and what each of them reads as through the term ({@link #readingsOfEach}) for a number
     * taken of it, on the orders this reading has the term standing on.
     */
    public ValueSet heldAt(NumericTerm.FromOnePosition term) {
        if (term instanceof NumericTerm.ValueOf) {
            return admittedAt(term);
        }
        Language.Ends sums = whereAFormatLeaves(term);
        if (sums != null) {
            return ValueSet.wholeNumbers(WholeNumberRuns.one(BigInteger.valueOf(sums.least()),
                    sums.most() == null ? null : BigInteger.valueOf(sums.most())));
        }
        if (!(admittedAt(term) instanceof ValueSet.Finite admitted)) {
            return ValueSet.ANY;
        }
        TermOrders orders = ordersOf(term);
        ReadingsOfEachValue read = ReadingsOfEachValue.of(admitted, List.of(orders));
        return read == null ? ValueSet.ANY : read.comeTo(orders);
    }

    /**
     * Every value the position {@code terms} are taken of was read to admit, each read through every
     * one of them on the orders this reading has it standing on.
     *
     * <p>The orders are worked out only where there are finitely many values to read. Most
     * positions admit no finite set, and working out a term's orders is a derivation each time it
     * is asked.
     */
    public ReadingsOfEachValue readingsOfEach(List<NumericTerm.FromOnePosition> terms) {
        if (terms.isEmpty()
                || !(admittedAt(terms.getFirst()) instanceof ValueSet.Finite admitted)) {
            return null;
        }
        List<TermOrders> orders = new ArrayList<>();
        for (NumericTerm.FromOnePosition each : terms) {
            orders.add(ordersOf(each));
        }
        return ReadingsOfEachValue.of(admitted, orders);
    }

    /**
     * What the remainders fixed at the position of {@code term} leave {@code term} in, which is the
     * class the number it is of is held to — and, where {@code andTheDeclared}, the class the
     * declarations hold it to besides.
     *
     * <p>Two faces and not one. Where a rule stops a value is an end the declarations wrote, and
     * that end need not be a member of the class they also hold the value to: {@code value >= 0}
     * beside a value that leaves seven by a thousand stops at nought and first holds seven. A line
     * is drawn at the end that was written, so the face lines are drawn from does not round it; the
     * face a value is chosen from does, since a value named at an end is a value the rules refuse
     * where it is outside the class.
     */
    private HeldClass classFixedAt(NumericTerm term, boolean andTheDeclared) {
        if (!(term instanceof NumericTerm.FromOnePosition here)) {
            return HeldClass.NONE;
        }
        // The divisor this term is a remainder by, or null where it is the value itself or any
        // other number of the place: the two are told apart because what each is held to is not the
        // same thing. The value is held to the class the fixed remainder says; a remainder by
        // another divisor is held to the class of that one the two divisors can agree on.
        BigInteger own = null;
        if (term instanceof NumericTerm.TakenOf taken) {
            own = divisorOfARemainder(taken);
            if (own == null) {
                return HeldClass.NONE;
            }
        } else if (!(term instanceof NumericTerm.ValueOf)) {
            return HeldClass.NONE;
        }
        // The class every fixed remainder leaves the value in together: narrowing by each in turn
        // would name an end of the run that is of one class and not of the other.
        HeldClass together = HeldClass.NONE;
        HeldClass declared = andTheDeclared ? classDeclaredAt(here) : HeldClass.NONE;
        if (own == null || declared instanceof HeldClass.NoValue) {
            together = declared;
        } else if (declared instanceof HeldClass.OfResidues(Congruences ofTheValue)) {
            // The declared class is of the value, so a remainder by `own` is held to the class of it
            // the two divisors share.
            BigInteger shared = own.gcd(ofTheValue.modulus());
            if (shared.compareTo(BigInteger.ONE) > 0) {
                together = new HeldClass.OfResidues(new Congruences(ofTheValue.residue(), shared));
            }
        }
        // The years the way leaves the date, a class of its days beside the parts fixed below.
        if (own == null && (together instanceof HeldClass.None || together instanceof HeldClass.OfDays)) {
            for (Assumed taken : assumed) {
                if (taken instanceof Assumed.YearLeaves years
                        && years.date().position().equals(here.position())) {
                    together = together.and(new HeldClass.OfDays(
                            DatePartsLeft.yearLeaving(years.divisor(), years.remainders())));
                }
            }
        }
        for (Map.Entry<NumericTerm.TakenOf, BigInteger> each : numbersPinned().entrySet()) {
            NumericTerm.TakenOf other = each.getKey();
            if (other.equals(term) || !other.position().equals(here.position())) {
                continue;
            }
            // A part of the date fixed beside the date holds it to the days that have the part, as
            // a remainder holds a value to the numbers that leave it. A part of the date moved by
            // days is a part of another date and holds this one to nothing.
            if (own == null && other.takenAs() instanceof TakenAs.PartOfDate part
                    && other.transformation().translation().offsetDays() == 0
                    && (together instanceof HeldClass.None || together instanceof HeldClass.OfDays)) {
                together = together.and(new HeldClass.OfDays(DatePartsLeft.leaving(part.part(),
                        WholeNumberRuns.of(List.of(each.getValue())))));
                continue;
            }
            BigInteger left = each.getValue();
            BigInteger size = divisorOfARemainder(other);
            if (size == null) {
                continue;
            }
            // x leaves `left` by `size`, and this remainder is x's by `own`, so it leaves what
            // `left` leaves by every divisor the two share: no more, and no less by the Chinese
            // remainder theorem. Two divisors with nothing in common say nothing of each other.
            BigInteger shared = own == null ? size : own.gcd(size);
            if (shared.compareTo(BigInteger.ONE) > 0) {
                // Remainders that no number leaves together leave the class no member, which is
                // what the class says: the hull of it holds nothing, and so does the region.
                together = together.and(new HeldClass.OfResidues(new Congruences(left, shared)));
            }
        }
        return together;
    }

    /**
     * The numbers taken of a value, a remainder or a part of a date, held at one whole number each,
     * by a value fixed there or by a comparison taken in that says no more than
     * {@code number == whole}.
     *
     * <p>Both are the same fact about the value the number is of, and a row reached through the
     * line of one number is as much held to it as a row for which it was fixed.
     */
    private Map<NumericTerm.TakenOf, BigInteger> numbersPinned() {
        Map<NumericTerm.TakenOf, BigInteger> pinned = new LinkedHashMap<>();
        for (Map.Entry<NumericTerm, Fixed> each : fixed.entrySet()) {
            if (each.getKey() instanceof NumericTerm.TakenOf of && each.getValue().isOne()
                    && each.getValue().least() instanceof Count residue
                    && residue.exactly().wholeOrNull() instanceof BigInteger whole) {
                pinned.put(of, whole);
            }
        }
        for (Assumed taken : assumed) {
            if (!(taken instanceof Assumed.OverAForm over) || over.rel() != Rel.EQ
                    || over.form().coefs().size() != 1) {
                continue;
            }
            Map.Entry<NumericTerm, ExactRatio> only =
                    over.form().coefs().entrySet().iterator().next();
            ExactRatio at = over.form().constant().negated();
            if (only.getKey() instanceof NumericTerm.TakenOf of
                    && only.getValue().equals(ExactRatio.ONE)
                    && at.wholeOrNull() instanceof BigInteger whole) {
                pinned.putIfAbsent(of, whole);
            }
        }
        return pinned;
    }

    /**
     * The class the declarations of the value at {@code here} hold it to ({@link FieldDomains#classAt})
     * — read under the context the term is asked in, so the clause that says it may be spelled any
     * way the rules read, and none where no declarations reach the place or the term is asked in a
     * context that does not hold where they were opened.
     *
     * <p>The declarations' answer first, which is kept under the place and is none for almost every
     * place there is: the context the term is asked in is put together only where there is a class
     * for it to hold or not.
     */
    private HeldClass classDeclaredAt(NumericTerm.FromOnePosition here) {
        UnderARoot at = rootOf(here.subjectPath());
        OpenedRules opened = at == null ? null : byRoot.get(at.root());
        HeldClass declared = opened == null ? HeldClass.NONE
                : opened.rules().bounds().classAt(at.named());
        return !(declared instanceof HeldClass.None)
                && asking(Set.of(here)) instanceof StructuralContext.Merge.Together(
                        StructuralContext under)
                && under.holds(opened.opening()) ? declared : HeldClass.NONE;
    }

    /**
     * What the declarations hold the date at {@code place} to ({@link FieldDomains#rulesOfTheDateAt}),
     * under the context the date is asked in. Refused where no value this reading holds is around
     * the place: an answer would be said of a place this reading has never been.
     *
     * <p>Whole only where the context the date is asked in is the one its declarations were opened
     * under. Not where the date stands under two cases no row is in at once, which is no value at
     * all ({@link #asking}), and not where the declarations were opened under another: whether
     * their rules are then no rules of the date or the date is no value here is not told apart,
     * and of a proof that a date exists the wide answer is the one never given for want of one.
     */
    @Override
    public DateRules rulesOfTheDateAt(TermPath place) {
        UnderARoot at = rootOf(place);
        if (at == null) {
            throw new IllegalArgumentException("`" + place + "` is under nothing this input takes,"
                    + " so there is nothing here to say what its rules hold its date to");
        }
        OpenedRules opened = byRoot.get(at.root());
        return (opened != null
                && asking(Set.of(new NumericTerm.ValueOf(place)))
                        instanceof StructuralContext.Merge.Together(StructuralContext under)
                && under.holds(opened.opening()))
                ? opened.rules().bounds().rulesOfTheDateAt(at.named()) : DateRules.NOT_WHOLE;
    }

    /** The magnitude of the divisor {@code taken} is a remainder by, or null where it is no
     *  remainder or no divisor reads. */
    private static BigInteger divisorOfARemainder(NumericTerm.TakenOf taken) {
        return taken.takenAs() instanceof TakenAs.TheFloorRemainder remainder
                && remainder.read(taken.arguments()) instanceof BigDecimal divisor
                ? Arithmetic.AFloorRemainder.magnitudeOf(divisor) : null;
    }

    /** What the bounds taken in on an order leave each term they are about, met together. Empty
     *  where none were taken in, which is every reading nothing said such a thing to. */
    private Map<NumericTerm, NumericDomain.Bounds> boundsOnOrders() {
        Map<NumericTerm, NumericDomain.Bounds> had = orderedBounds;
        if (had != null) {
            return had;
        }
        Map<NumericTerm, NumericDomain.Bounds> out = new LinkedHashMap<>();
        for (Assumed taken : assumed) {
            if (taken instanceof Assumed.OnAnOrder each) {
                out.merge(each.term(), boundsAt(each.at(), each.rel()), ReadQuantities::meeting);
            }
        }
        // A position held against another that stands at one place is held against that place,
        // which is a bound like the ones above — and a hole where it is held unequal, which
        // {@link #apartAt} says.
        for (HeldAgainst against : heldAgainst) {
            for (NumericTerm term : against.both()) {
                Rel rel = against.heldBy(term);
                Place other = standingAt(against.besides(term));
                if (other != null && rel != Rel.NE) {
                    out.merge(term, boundsAt(other, rel), ReadQuantities::meeting);
                }
            }
        }
        Map<NumericTerm, NumericDomain.Bounds> made = Map.copyOf(out);
        orderedBounds = made;
        return made;
    }

    /** The tighter end on each side, where an absent bound is no bound and never the tighter. */
    private static NumericDomain.Bounds meeting(NumericDomain.Bounds one,
                                                NumericDomain.Bounds other) {
        if (one == null) {
            return other;
        }
        if (other == null) {
            return one;
        }
        return new NumericDomain.Bounds(Endpoint.lower(one.min(), other.min()),
                Endpoint.upper(one.max(), other.max()));
    }

    /**
     * What the rules were read to leave this term, or null where no position has such a number.
     *
     * <p>Asked of the number and answered by the position that has it. A count taken of a place and
     * what stands at that place are different quantities, and the position holds an answer about
     * each — so a body measuring the length of a string is told where the length stops rather than
     * where the string does.
     */
    private NumericDomain.Bounds ownOf(NumericTerm.FromOnePosition term) {
        // The steps some value of the position's type falls in, and — where the rules hold the value
        // to a run — the steps that run falls in: a floor keeps the order, so a lower bound on the
        // seconds is a lower bound on the days.
        if (term instanceof NumericTerm.WholeUnitsOf steps) {
            Position of = byPath.get(steps.position());
            PositionBounds ofTheValue = of == null ? null
                    : of.boundsFor(new NumericTerm.ValueOf(steps.position()));
            NumericDomain.Bounds held = ofTheValue == null ? null
                    : steps.stepsFallenIntoBy(ofTheValue.admissible());
            return held == null ? steps.image()
                    : steps.image() == null ? held : steps.image().meet(held);
        }
        Position at = byPath.get(term.position());
        PositionBounds bounds = at == null ? null : at.boundsFor(term);
        // A number taken of the value lies where the operation takes it to of the values the
        // value lies at: the year of a date from 1900 on is from 1900 on, whether or not a rule
        // names the year.
        NumericDomain.Bounds ofTheValues = term instanceof NumericTerm.TakenOf taken
                ? takenOfWhereTheValueLies(taken) : null;
        if (bounds != null) {
            return meeting(bounds.admissible(), ofTheValues);
        }
        if (ofTheValues != null) {
            return ofTheValues;
        }
        Language.Ends sums = whereAFormatLeaves(term);
        return sums == null ? null : new NumericDomain.Bounds(
                Endpoint.inclusive(Count.of(sums.least())),
                sums.most() == null ? null : Endpoint.inclusive(Count.of(sums.most())));
    }

    /**
     * Where {@code taken} lies over the values its position was read to hold
     * ({@link TakenAs#reachedFrom}), or null where those say nothing of it: the position holds
     * every value, or what is taken of it is no number of where the value lies.
     */
    private NumericDomain.Bounds takenOfWhereTheValueLies(NumericTerm.TakenOf taken) {
        NumericDomain.Bounds values = ownOf(new NumericTerm.ValueOf(taken.position()));
        if (values == null || values.saysNothing()) {
            return null;
        }
        NumericDomain.Bounds lies = taken.takenAs().reachedFrom(taken.transformation(), values);
        return lies.saysNothing() ? null : lies;
    }

    /**
     * Where a number of the code points of a string of a format lies — what they come to, or the
     * one at an index — where {@code term} is such a number of a position whose values are a
     * format's strings; null for any other number.
     *
     * <p>Between the least and the greatest the format's strings come to, or hold there, which is
     * every such number and may be some more: a format of {@code a} and {@code c} holds no string
     * coming to 98. No clause states it, so no position's bounds hold it; it is what the strings
     * the rules admit are.
     */
    private Language.Ends whereAFormatLeaves(NumericTerm.FromOnePosition term) {
        if (!(admittedAt(term) instanceof ValueSet.Matching(var language))) {
            return null;
        }
        return switch (term) {
            case NumericTerm.CodePointValueSum _ -> language.sumsOfCodePoints();
            case NumericTerm.CodePointAt at -> language.codePointsAt(at.index());
            case NumericTerm.ValueOf _, NumericTerm.TakenOf _,
                 NumericTerm.CodePointClassCount _, NumericTerm.WholeUnitsOf _ -> null;
        };
    }

    /**
     * Where the values this term is answered from leave it, or null where nothing here bounds them.
     *
     * <p>Exhaustive over the terms there are, with no {@code default}. Where a number's values come
     * from is what says who bounds them, and the two answers are not one reader's: a number one
     * position answers is bounded by what that position was read to hold, and a number taken over a
     * run has no position and is bounded by what the values it walks guarantee. A kind of term added
     * stops here until somebody says which — answered by falling through instead, it would come back
     * unbounded, and a border on it would be owed a row at a value the model admits nothing at.
     */
    private NumericDomain.Bounds whereItsValuesAre(NumericTerm term) {
        return switch (term) {
            case NumericTerm.FromOnePosition one -> ownOf(one);
            case NumericTerm.TakenOver over -> contexts.runOf(over, this);
            // Nothing the rules of the elements say bounds how often one of them occurs besides
            // the term's own floor, which every term is read with.
            case NumericTerm.Multiplicity _, NumericTerm.OccurrencesOfItsValue _,
                 NumericTerm.OccurrencesOfAKey _ -> null;
            // The end of a key's values is one of the values the place holds, so it is wherever
            // what the place was read to hold is.
            case NumericTerm.ExtremeOfItsKey extreme ->
                    ownOf(extreme.valuesTakenFrom());
            // An end of the values of a place is one of them, and is where they are. A total, and
            // an end of what each element computed, is bounded by what the rules guarantee each
            // number, which nothing here adds up.
            case NumericTerm.GatheredUnderItsKey gathered ->
                    gathered.valuesTakenFrom() instanceof NumericTerm.ValueOf each
                            ? ownOf(each) : null;
            // Of the elements of one key, which are some of the run's: where they are bounded.
            case NumericTerm.GatheredUnderAKey asked ->
                    whereItsValuesAre(asked.gathered());
            // Made of the numbers of two forms, which bound it only together.
            case NumericTerm.ProductOf _ -> null;
        };
    }

    /** An end as a number the arithmetic can cut at, or null where it stops at a value there is no
     *  number for — a text position has a floor and nothing for the arithmetic to relate. */
    private static ExactCut asCut(Endpoint end) {
        return end == null || !(end.at() instanceof Count at) ? null
                : new ExactCut(ExactRatio.of(at.at()), end.inclusive());
    }

}
