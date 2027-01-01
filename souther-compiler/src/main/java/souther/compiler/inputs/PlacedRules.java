package souther.compiler.inputs;

import souther.compiler.ast.Hir;
import souther.compiler.check.NumberAt;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.DeclarationReadings;
import souther.compiler.check.ElementGuarantee;
import souther.compiler.check.FieldDomains;
import souther.compiler.check.NarrowedBounds;
import souther.compiler.check.PartId;
import souther.compiler.check.RuleKey;
import souther.compiler.check.RuleRef;
import souther.compiler.check.Owed;
import souther.compiler.check.Requirement;
import souther.compiler.check.RuleAccounting;
import souther.compiler.check.RuleCitation;
import souther.compiler.check.ProjectionEvidence;
import souther.compiler.check.Rules;
import souther.compiler.check.Shape;
import souther.compiler.check.SumCases;
import souther.compiler.check.Symbols;
import souther.compiler.check.TypeView;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.values.AdmissibleSet;
import souther.compiler.values.StringMachineAnswers;
import souther.compiler.values.Value;
import souther.compiler.values.ValueSet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * The value a position is inside: what it is called, and what its rules leave each position of it
 * able to hold.
 *
 * <p>One reading per parameter, not one per record met on the way down. A clause on the outer
 * record relates positions at any depth it can name, and rebuilding the reading at each record is
 * how {@code interval.startsAt < cap} stopped reaching {@code interval.startsAt}.
 */
record PlacedRules(TermPath root, TypeSymbol value, Rules rules, Reaching alsoReaching,
                   souther.compiler.values.Allowance<TermPath> sets,
                   DeclarationReadings machines) {

    /**
     * The value this case was narrowed out of, whose rules name some of the same positions.
     *
     * <p>The one way a rule of one value reaches a position of another, and it exists because the
     * language has one: a field every case of a sum spreads is readable on a value of the sum, so a
     * clause written up there is about the field a row writes down here. Nothing else crosses — what
     * a case declares of its own is not readable above it, and a clause of the sum has no name for
     * it.
     *
     * <p><b>Not a search up the roots.</b> What crosses is settled by the shared spread and by
     * nothing else, so a name that is not one of those is not looked for above and a value that is
     * not the one this was narrowed out of is never asked. Answered by walking outwards until
     * something has a rule of that name, a clause of a case would answer for the same field of every
     * other.
     *
     * @param outer    the rules of the value the narrowing was taken from
     * @param crossing the narrowing, and which of the value above's names reach across it. Held and
     *                 not spelled out again here: where a name written above stands is one fact,
     *                 and this reading is one of the two that ask it
     */
    record Reaching(PlacedRules outer, SharedNames crossing) {

        /** What the value above calls the position at {@code here}, or null where it calls it
         *  nothing. */
        TermPath outerPathOf(TermPath here) {
            return crossing.outerPathOf(here);
        }
    }

    /**
     * What the rules reaching a value of {@code type} leave and place, read under the name the
     * signature wrote.
     *
     * <p>The written name and not the record under it. A name wrapped round a record is a place the
     * same rule can be written — {@code data NonEmptyBag = Bag invariant List.length(value.xs) >= 1}
     * states what {@code Bag} could have stated about its own field — and reading the record alone
     * drops every clause of every name round it. What those clauses leave is read at the paths the
     * record's own positions have, since a name wrapped round a value is not a step of the path.
     *
     * <p>One reading and not two. A wrapper's clauses place ends, project ranges onto the record's
     * fields, and can be ones this could not read, and all three are answers about the same value:
     * lifted as ends alone, a wrapper relating two of the record's fields narrowed nothing and a
     * wrapper clause nothing could read left every edge under it looking certain.
     *
     * <p>Read in the world the walk carries, asking where it borrows from for what somebody has
     * already made of the value's string rules before building any of it.
     */
    static PlacedRules of(TermPath root, Type type, RuleReadingContext reading) {
        return of(root, type, reading, null);
    }

    /** The same, of a value narrowed out of another whose rules name some of the same positions. */
    static PlacedRules of(TermPath root, Type type, RuleReadingContext reading,
                          Reaching alsoReaching) {
        return of(root, type, reading, alsoReaching, List.of());
    }

    /**
     * The same, of a value that is one element of a container whose rules state something of every
     * element it holds.
     *
     * <p>What the container states is read as rules of the value, beside its own where it wears a
     * declaration. It is a reading of this element in this container: what the same declaration
     * holds elsewhere is not changed by it.
     */
    static PlacedRules of(TermPath root, Type type, RuleReadingContext reading,
                          Reaching alsoReaching, List<ElementGuarantee> inherited) {
        RuleReadingSource source = reading.source();
        TypeSymbol read = readAs(type, source.symbols(), source.kinds(), source.sums());
        // What this keeps of the world is the lender alone: the questions asked of these rules after
        // the walk borrow what the walk made.
        DeclarationReadings machines = reading.retainedReadings();
        // One composer for this reading, made where the reading is. What {@link #admits} builds is
        // the set a position of this value finally admits, met out of the rules here and the rules
        // of the value this was narrowed from — one answer, however many paths are asked about it.
        // Made per call instead, every ask would get its own allowance and the whole of what a
        // reading costs would be bounded by nothing.
        Rules rules = inherited.isEmpty()
                ? Rules.of(read, reading) : Rules.ofElement(read, type, inherited, reading);
        return new PlacedRules(root, read, rules, alsoReaching,
                reading.policy().allowanceForAdmittedValues(answersFor(read, machines).lending()),
                machines);
    }

    /**
     * These rules read again without the rules {@code parts} name, and the rules of the value above
     * likewise.
     *
     * <p>Everything else is the same reading: the value, where it stands, what it may admit.
     */
    static PlacedRules leavingOut(PlacedRules placed, Set<PartId<RuleRef.Invariant>> parts) {
        Reaching above = placed.alsoReaching;
        return new PlacedRules(placed.root, placed.value, placed.rules.leavingOut(parts),
                above == null ? null
                        : new Reaching(leavingOut(above.outer(), parts), above.crossing()),
                placed.sets, placed.machines);
    }

    /**
     * The answers about the string machines of the declaration {@code read} names, or none where it
     * names no declaration of a module.
     *
     * <p>What is lent to an allowance and to the questions {@link #answers()} serves, and not a
     * reading's own answers — a reading makes those where it is made, and this is asked again each
     * time because one of them is not a value and this is inside an answer. So the empty case is
     * {@link StringMachineAnswers#NONE} and not a reading's: there is nothing here for anything to
     * keep what it builds for.
     */
    private static StringMachineAnswers answersFor(TypeSymbol read, DeclarationReadings machines) {
        return read instanceof TypeSymbol.AtModule at
                ? machines.of(at.key()) : StringMachineAnswers.NONE;
    }

    /** The answers about the string machines of the value these rules are read of — the ones a
     *  question put to {@link #bounds()} is answered from, since that is the declaration whose
     *  reading made them. */
    StringMachineAnswers answers() {
        return answersFor(value, machines);
    }

    /**
     * The path the value above calls {@code path} by, or null where nothing above names it.
     *
     * <p>Every question below asks this before it asks itself, so a rule written above is read at
     * the position it is about wherever a reader of this one is asked about that position — and a
     * reader that forgot to ask would be the one place a clause of the value above went unread.
     */
    private TermPath alsoAt(TermPath path) {
        return alsoReaching == null ? null : alsoReaching.outerPathOf(path);
    }

    /**
     * What the clauses of this value call the position at {@code path}, or null where none of them
     * can name it.
     *
     * <p>The one translation between where a position is and what the rules of one value call it.
     * A {@code GlobalQuery} says {@code tag} and the position is {@code query@GlobalQuery.tag}: the
     * rules are read of a declaration, and which declaration that is is what {@link #root} says. Put
     * in the path instead, a location would have to know which value's rules were being read of it,
     * which is not a fact about where it is.
     *
     * <p>Null for a position under no root of this one as readily as for one no clause can name:
     * a reading of one value has nothing to say about a position in another, and answering with a
     * name would be this value's rules read at somebody else's position.
     */
    private RuleKey keyOf(TermPath path) {
        return path.ruleKeyUnder(root);
    }

    /** What the rules leave the numbers, ends and narrowings of this value. */
    FieldDomains bounds() {
        return rules.bounds();
    }

    /**
     * The runs of fields the rules of this value, and of what it was narrowed out of, keep the
     * elements of the container at {@code container} apart at
     * ({@link FieldDomains.Held#keptApart}).
     */
    List<List<String>> keptApartAt(TermPath container) {
        RuleKey where = keyOf(container);
        FieldDomains.Held held = where == null ? null : bounds().heldAt(where);
        List<List<String>> out = new ArrayList<>(held == null ? List.of() : held.keptApart());
        TermPath above = alsoAt(container);
        if (above != null) {
            out.addAll(alsoReaching.outer().keptApartAt(above));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * What the rules of this value state of every element of the container at {@code container},
     * with the part that states each.
     *
     * <p>What the value this was narrowed out of states of it as well, as every answer about a
     * position asks it. Nothing for a position these rules call by no name, which is one under
     * another value.
     */
    List<ElementGuarantee> guaranteedOfEveryElementAt(TermPath container) {
        RuleKey where = keyOf(container);
        List<ElementGuarantee> here = where == null ? List.of() : bounds().guaranteesAt(where);
        TermPath above = alsoAt(container);
        if (above == null) {
            return here;
        }
        List<ElementGuarantee> both = new ArrayList<>(here);
        both.addAll(alsoReaching.outer().guaranteedOfEveryElementAt(above));
        return both;
    }

    /**
     * Everything the rules of this value placed, each as an address in this value's own words.
     *
     * <p>This value's own and never what reaches it from above: a rule written in the value a
     * narrowing was taken from is placed under that value and counted there, and counting it here as
     * well would have one rule owing an answer twice.
     *
     * <p>What was placed and not what a position could be asked. A position no rule was written
     * about is not something anybody has to account for, and a reading that took every name it can
     * answer at would be counting this compiler's questions rather than the model's statements.
     */
    List<PlacementSeed> placed() {
        List<PlacementSeed> out = new ArrayList<>();
        // Rule by rule, and every question each of them raised. What a reading holds afterwards is
        // what the rules came to together — a field two clauses narrow is one narrowed field — so an
        // account taken from there is one either clause can go missing from with nothing to see.
        bounds().accounting().values().forEach(accounting ->
                accounting.answers().keySet().forEach(owed ->
                        out.add(PlacementSeed.of(root, owed, accounting.cited()))));
        return List.copyOf(out);
    }

    /**
     * Every place under this value that its rules name, whether or not a rule puts an end there.
     *
     * <p>The places a rule is read through, and not the places it owes an answer at: a rule
     * relating two positions puts no end at either, so {@link #placed} never names them, and a
     * reader that went only where an end was placed would stop short of the second. Read off what
     * the rules came to: the places an end was put at and the places a rule was filed at because it
     * drew no line there.
     */
    List<RuleKey> namedPlaces() {
        java.util.Set<RuleKey> out = new java.util.LinkedHashSet<>();
        for (PlacementSeed seed : placed()) {
            out.add(seed.address().key());
        }
        for (FieldDomains.NoLine each : bounds().noLines()) {
            out.add(each.path());
        }
        out.removeIf(RuleKey::isTheValueItself);
        return List.copyOf(out);
    }

    /**
     * What is left for the position at {@code path}, which is read from the value this is of.
     *
     * <p>Nothing at a position inside a container, and nothing at the value's own path. The clauses
     * read here relate the fields of a record ({@link TermPath#ruleKeyUnder}, since the value this
     * is of need not be the parameter), and neither of those is one of them.
     */
    NarrowedBounds at(TermPath path) {
        return at(path, FieldDomains::at);
    }

    /** The same, of the rules alone, which is what a line is drawn at
     *  ({@link FieldDomains#statedAt}). */
    NarrowedBounds statedAt(TermPath path) {
        return at(path, FieldDomains::statedAt);
    }

    private NarrowedBounds at(TermPath path,
                              BiFunction<FieldDomains, RuleKey, NarrowedBounds> asked) {
        RuleKey where = keyOf(path);
        NarrowedBounds here = where == null || where.isTheValueItself() ? NarrowedBounds.NOTHING
                : asked.apply(bounds(), where);
        TermPath above = alsoAt(path);
        if (above == null) {
            return here;
        }
        // Both values state something about the one position, so what is left is what both leave —
        // and which declarations are holding it follows the end that survived, which is why the two
        // meet as one value. Met apart, the reading whose end lies further out kept its names, and
        // an author was sent to a clause that moved this end nowhere.
        return here.meet(alsoReaching.outer().at(above, asked));
    }

    /**
     * Where the position at {@code path} stops once every rule reaching this value has been taken
     * in, which is not the same as what {@link #at} projects onto it.
     */
    NumericDomain.Bounds leftAt(TermPath path,
                                NumberAt.OfWhatNumber kind) {
        return leftAt(path, (rules, where) -> rules.leftAt(where, kind));
    }

    /** The same, of the rules alone, which is what a line is drawn at
     *  ({@link FieldDomains#statedLeftAt}). */
    NumericDomain.Bounds statedLeftAt(TermPath path, NumberAt.OfWhatNumber kind) {
        return leftAt(path, (rules, where) -> rules.statedLeftAt(where, kind));
    }

    private NumericDomain.Bounds leftAt(TermPath path,
                                        BiFunction<FieldDomains, RuleKey, NumericDomain.Bounds>
                                                asked) {
        RuleKey where = keyOf(path);
        NumericDomain.Bounds here = where == null ? null : asked.apply(bounds(), where);
        TermPath above = alsoAt(path);
        if (above == null) {
            return here;
        }
        NumericDomain.Bounds outer = alsoReaching.outer().leftAt(above, asked);
        return here == null ? outer : outer == null ? here : here.meet(outer);
    }

    /**
     * The values the position's number {@code kind} is left at {@code path}, as the runs they lie
     * in, or null where no word was read of them. What {@link #leftAt} says of the ends, for a
     * reader of values.
     */
    OrderedRuns runsLeftAt(TermPath path, NumberAt.OfWhatNumber kind) {
        // What one value's rules say of a number is the owner's to say whole
        // ({@link FieldDomains#runsLeftAt}), and what two values' say together is not: each system
        // is proved apart, and met they are not proved ({@link #proofAt}). The runs are handed on
        // only where the one system there is is the one they were proved of, so that the value
        // that says them is the only one that says anything and there is nothing to meet them
        // with: a value that states nothing has no runs to give.
        if (proofAt(path).stating() > 1) {
            return null;
        }
        RuleKey where = keyOf(path);
        OrderedRuns here = where == null ? null : bounds().runsLeftAt(where, kind);
        TermPath above = alsoAt(path);
        return here != null || above == null ? here : alsoReaching.outer().runsLeftAt(above, kind);
    }

    /**
     * What the order leaves the position at {@code path}, or null where no rule of it stops the
     * position: this value's own, met with what it leaves the value this was narrowed out of, as
     * {@link #admits} meets what each admits. Whatever shape the meet comes to — one run, runs
     * apart, or none — is the answer.
     */
    OrderedRuns orderedRegionAt(TermPath path) {
        OrderedRuns here = rules.orderedRegionAt(under(path));
        TermPath above = alsoAt(path);
        OrderedRuns outer = above == null ? null : alsoReaching.outer().orderedRegionAt(above);
        return here == null ? outer : outer == null ? here : here.meet(outer);
    }

    /**
     * Which values the position at {@code path} may hold, and how much of its rules was read.
     *
     * <p>Asked at every path, the value's own included: what a name wraps is at no path of its own
     * and is the position a reader of a newtype asks about, which is why this is not the empty
     * answer where {@link #at} is.
     *
     * @param valuesAt what stands at the position, through whatever names it is written under. What
     *                 a rule about a number taken of it leaves is a set of those values, so which
     *                 shape they are is what says whether there is such a set to be written
     */
    AdmissibleSet admits(TermPath path, souther.compiler.types.Type valuesAt) {
        AdmissibleSet here = narrowedByWhatItCounts(
                whereAValueStands(rules.admits(under(path)), path, valuesAt), path, valuesAt);
        TermPath above = alsoAt(path);
        if (above == null) {
            return here;
        }
        // What both leave, and short of what either was short of. A value the case admits and the
        // value above refuses stands nowhere, and a rule either of them could not read leaves the
        // set wider than the rules are however completely the other was read.
        AdmissibleSet outer = alsoReaching.outer().admits(above, valuesAt);
        // Spent from this reading's own allowance, which is what every position of it is met out
        // of. The two sides were read from two declarations and each was read in full where it was
        // written; what is being built here is a third set, the one this position finally admits.
        souther.compiler.values.Allowance.Composed made = sets.meet(
                souther.compiler.values.Sameness.Block.of(path),
                here.approximation(), outer.approximation());
        AdmissibleSet.Completeness read = bothRead(here.completeness(), outer.completeness());
        // And where it was not built, that is not a rule going unread. Both rules were read; what
        // was not worked out is what they leave between them, and a reader told a rule went unread
        // would go looking for one to change.
        return new AdmissibleSet(made.set(), made.gaveUp()
                ? alsoWidened(read, new AdmissibleSet.Widening.ExactValuesTooCostly())
                : read);
    }

    /**
     * {@code here} without the numbers no value stands at ({@link FieldDomains#apartAt}), where it
     * says which values are kept out and the position is a number: a value the program stops working
     * a rule out at is kept out as one a rule names is.
     */
    private AdmissibleSet whereAValueStands(AdmissibleSet here, TermPath path, Type valuesAt) {
        if (!(here.approximation() instanceof ValueSet.Cofinite(Set<Value> excluded))
                || (valuesAt != Type.Prim.INT && valuesAt != Type.Prim.DECIMAL)) {
            return here;
        }
        Set<Value> keptOut = new LinkedHashSet<>(excluded);
        for (Place each : rules.bounds().apartAt(under(path)).places()) {
            keptOut.add(Value.number(Count.number(each).at()));
        }
        return keptOut.size() == excluded.size() ? here
                : new AdmissibleSet(new ValueSet.Cofinite(keptOut), here.completeness());
    }

    /**
     * {@code here} with what the rules about a number taken of the position leave met into it.
     *
     * <p>Of this reading's own rules and not of what reaches it from above. The value this was
     * narrowed out of narrows its own set the same way, where its own allowance is spent, and the
     * two are put together below like everything else — done here for both, the rules of the value
     * above would be met in twice, and what a run of an automaton costs is not the same twice.
     *
     * <p>A run this cannot say the values of leaves them as they stood. Nothing is written down for
     * it: what the set is short of is what a rule leaves, and a run whose values have no spelling
     * here is one the reading never took in — which is what the set already says of itself.
     */
    private AdmissibleSet narrowedByWhatItCounts(AdmissibleSet here, TermPath path, Type valuesAt) {
        FieldDomains.CountLeft counted = rules.bounds().countLeftAt(under(path));
        if (counted == null) {
            return here;
        }
        souther.compiler.values.AdmittedPlan leaves =
                ProjectionPreimage.of(valuesAt, counted.by(), counted.left());
        if (leaves == null) {
            return here;
        }
        // Spent from this reading's allowance, which is what every position of it is met out of.
        souther.compiler.values.Allowance.Composed made = sets.meet(
                souther.compiler.values.Sameness.Block.of(path), here.approximation(), leaves);
        if (made.gaveUp()) {
            return new AdmissibleSet(made.set(), alsoWidened(here.completeness(),
                    new AdmissibleSet.Widening.ExactValuesTooCostly()));
        }
        return new AdmissibleSet(made.set(), isShortOnlyOfWhatTheCountHolds(here, path)
                ? AdmissibleSet.READ_IN_FULL : here.completeness());
    }

    /**
     * Whether {@code here} is short of the rules only by parts that the count the bounds leave
     * states, and the set and that count are the rules between them.
     *
     * <p>Every reason the set is short is a rule that went unread, and not that the reading could
     * not hold what the rules say together or could not build what they leave: a count does not
     * make up for either.
     */
    private boolean isShortOnlyOfWhatTheCountHolds(AdmissibleSet here, TermPath path) {
        return here.completeness() instanceof AdmissibleSet.Completeness.Wider wider
                && wider.why().stream().allMatch(
                        AdmissibleSet.Widening.RuleUnread.class::isInstance)
                && rules.valuesAndCountAreTheRulesAt(under(path));
    }

    /** The same completeness, and one more thing standing between the set and the rules. */
    private static AdmissibleSet.Completeness alsoWidened(AdmissibleSet.Completeness read,
                                                          AdmissibleSet.Widening also) {
        java.util.Set<AdmissibleSet.Widening> why = new java.util.LinkedHashSet<>();
        if (read instanceof AdmissibleSet.Completeness.Wider it) {
            why.addAll(it.why());
        }
        why.add(also);
        return new AdmissibleSet.Completeness.Wider(why);
    }

    /** What two readings of one position come to: read in full only where both were. */
    private static AdmissibleSet.Completeness bothRead(AdmissibleSet.Completeness here,
                                                       AdmissibleSet.Completeness outer) {
        if (here instanceof AdmissibleSet.Completeness.Complete
                && outer instanceof AdmissibleSet.Completeness.Complete) {
            return AdmissibleSet.READ_IN_FULL;
        }
        java.util.Set<AdmissibleSet.Widening> why = new java.util.LinkedHashSet<>();
        if (here instanceof AdmissibleSet.Completeness.Wider it) {
            why.addAll(it.why());
        }
        if (outer instanceof AdmissibleSet.Completeness.Wider it) {
            why.addAll(it.why());
        }
        return new AdmissibleSet.Completeness.Wider(why);
    }

    /**
     * Whether this reading ended at {@code path} with a declaration still to be read under it.
     *
     * <p>Not a shortfall. Nothing is declared at the position for these rules to state anything
     * about every value of — what stands there is a container, an optional, or a choice between
     * declarations — so what is written under it is written about a value one position down, and
     * this reading is done here rather than short here.
     *
     * <p>What a caller does with it is show that something took the rules over
     * ({@link RuleHandoffs}). Answered instead by asking whether the type graph has a rule
     * somewhere below, the position above was short of a rule no row could reach: the walk had gone
     * to it, one position down (#1072).
     */
    boolean handsTheRulesOnAt(TermPath path) {
        RuleKey where = keyOf(path);
        return where != null && bounds().handedOn().contains(where);
    }

    /**
     * The questions the rules reaching this value raise about the position at {@code path} that
     * nothing answered, each with the rule that raised it.
     *
     * <p>Asked of the questions and not of the readings. A reading being short of a position's
     * rules is a fact about that reading; whether a rule went unaccounted for is a fact about the
     * model, and the two come apart wherever one reading answers what another could not — which is
     * every bound on a number, since the reading that turns clauses into sets of values has no word
     * for a range.
     */
    List<RuleAccounting.Unanswered> unanswered(TermPath path) {
        RuleKey where = keyOf(path);
        if (where == null) {
            return List.of();
        }
        List<RuleAccounting.Unanswered> out = new ArrayList<>();
        bounds().accounting().values().forEach(accounting ->
                accounting.unansweredQuestions().stream()
                        .filter(each -> switch (each.owed()) {
                            case Owed.AdmittedValues it -> it.path().equals(where);
                            case Owed.Boundary it -> it.on().position().equals(where);
                        })
                        .forEach(out::add));
        TermPath above = alsoAt(path);
        if (above != null) {
            out.addAll(alsoReaching.outer().unanswered(above));
        }
        return List.copyOf(out);
    }

    /**
     * The rules reaching this value that nothing worked out what they raise at {@code path}, each
     * with the rule and what stopped there.
     *
     * <p>Beside the questions and not among them, for the reason they are told apart at all: a
     * question names what has to be answered and this names a place where nothing knows what the
     * question is. Both hold the measures open, and which of the two a reader is being told is
     * what says whether there is anything to go and answer.
     */
    List<RuleUnclassifiedAt> unclassified(TermPath path) {
        RuleKey where = keyOf(path);
        if (where == null) {
            return List.of();
        }
        List<RuleUnclassifiedAt> out = new ArrayList<>();
        bounds().accounting().values().forEach(accounting ->
                accounting.undetermined().stream()
                        .filter(each -> each.at().equals(where))
                        .forEach(each -> {
                            Map<BlockReason.RuleReadingStopped, Set<RuleSite>> sentTo =
                                    new LinkedHashMap<>();
                            each.why().forEach(why -> sentTo.put(why, bounds()
                                    .sentToWhereTheArithmeticStopped(accounting.cited().rule(),
                                            each.at(), why)));
                            out.add(new RuleUnclassifiedAt(accounting.cited(), each, sentTo));
                        }));
        TermPath above = alsoAt(path);
        if (above != null) {
            out.addAll(alsoReaching.outer().unclassified(above));
        }
        return List.copyOf(out);
    }

    /** How a reader finds the rule, which says which rule it is, and one place its classification
     *  did not come out. */
    record RuleUnclassifiedAt(RuleCitation cited, Requirement.BoundaryUndetermined at,
                              Map<BlockReason.RuleReadingStopped, Set<RuleSite>> sentTo) {

        /** Where a reader goes about {@code why}: each call the arithmetic stopped at for it, or
         *  the rule itself where it stopped at none. */
        Set<RuleSite> sentTo(BlockReason.RuleReadingStopped why) {
            Set<RuleSite> calls = sentTo.getOrDefault(why, Set.of());
            return calls.isEmpty() ? Set.of(RuleSite.theRuleItself()) : calls;
        }
    }

    /**
     * How much of what the rules say the bounds at {@code path} are able to state.
     *
     * <p>What it licenses is a whole value: a row at an edge is a value with that edge in it, so a
     * rule the bounds cannot express is a way that value can be refused however plainly the numbers
     * beside it were read. Unless the rule is shown to stand apart from this position — it names
     * only places no rule relates to this one, and leaves them some value — which is a question
     * about where the rule is and so is asked at the position
     * ({@link FieldDomains#projectionAt}). And a position can be of two
     * values.
     *
     * <p><b>A shared field belongs to the case and to the value the sum sits in.</b> A clause
     * written up there is about the field a row writes down here, so the rules reaching this
     * position are two systems. A certificate is a theorem about one of them — that its relations
     * carry nothing its box does not already describe — and two systems that each hold it separately
     * need not hold it together, since a relation from one can carry a bound of the other's further.
     * So neither certificate is one for the pair, and what comes back says so
     * ({@link ProjectionEvidence.Cause.TwoValuesStateRulesAboutIt}) rather than handing over
     * whichever was to hand.
     *
     * <p>Asked of the position and not of the value, because which values reach it is what differs
     * between one position and the next. Answered for the value alone, a field the rules above bound
     * came back proved exactly representable by a reading that never saw them.
     */
    ProjectionEvidence projection(TermPath path) {
        return proofAt(path).evidence();
    }

    /** Whether every value the range and the class of the number at {@code path} leave it is one
     *  the rules leave it: asked of the one value whose rules reach it, since what two say of one
     *  number neither of them states. */
    boolean everyValueLeftIsHeld(TermPath path) {
        Proof proof = proofAt(path);
        if (proof.evidence().isCertified()) {
            return true;
        }
        if (proof.stating() > 1) {
            return false;
        }
        if (rules.anythingWasWritten()) {
            RuleKey where = keyOf(path);
            return rules.rangeAndClassAreTheRulesAt(where == null ? RuleKey.THE_VALUE : where);
        }
        TermPath above = alsoAt(path);
        return above != null && alsoReaching.outer().everyValueLeftIsHeld(above);
    }

    /**
     * The evidence about {@code path}, and how many values actually stated rules that reach it.
     *
     * <p>The second is carried and not read off the first. Whether a value states anything and
     * whether what it states is exactly representable are two questions, and a value that states
     * nothing answers the second with a certificate — it has lost nothing, having nothing to lose.
     * Taken for the first, a shared field of a sum nobody wrote a clause about would be a position
     * two systems reach, and the case's own certificate would be given up to a pair that is really
     * one.
     *
     * <p>Nor is it read off the narrowing. That a name reaches here from the value above says the
     * value above can name it, which is not the same as its having said anything — and the two come
     * apart at the plainest model there is, a sum with no clause of its own.
     *
     * <p>Counted through the whole way up, because a sum that states nothing may sit in a value that
     * states plenty: what reaches this position is every value on the way that wrote rules, and
     * stopping at the first empty one would lose the ones above it.
     */
    private Proof proofAt(TermPath path) {
        RuleKey where = keyOf(path);
        ProjectionEvidence here =
                rules.projectionAt(where == null ? RuleKey.THE_VALUE : where);
        int mine = rules.anythingWasWritten() ? 1 : 0;
        TermPath above = alsoAt(path);
        if (above == null) {
            return new Proof(here, mine);
        }
        Proof outer = alsoReaching.outer().proofAt(above);
        int stating = mine + outer.stating();
        List<ProjectionEvidence.Cause> causes = new ArrayList<>();
        causesOf(here, causes);
        causesOf(outer.evidence(), causes);
        if (!causes.isEmpty()) {
            return new Proof(new ProjectionEvidence.NotCertified(causes), stating);
        }
        // At most one value said anything, so what reaches this position is that one system and the
        // certificate for it is a certificate for what is here.
        if (stating < 2) {
            return new Proof(mine == 1 ? here : outer.evidence(), stating);
        }
        return new Proof(new ProjectionEvidence.NotCertified(
                List.of(new ProjectionEvidence.Cause.TwoValuesStateRulesAboutIt())), stating);
    }

    /** What is known about a position, and how many values stated rules that reach it. */
    private record Proof(ProjectionEvidence evidence, int stating) {}

    /** The causes this evidence gives, and none where it certifies. */
    private static void causesOf(ProjectionEvidence evidence,
                                 List<ProjectionEvidence.Cause> into) {
        if (evidence instanceof ProjectionEvidence.NotCertified it) {
            it.causes().stream().filter(each -> !into.contains(each)).forEach(into::add);
        }
    }

    /**
     * Whether the gathering reached every rule written about the position at {@code path}.
     *
     * <p>Asked of the gathering, which is what knows. A position can carry both a rule that arrived
     * and could not be read and a subtree the walk never entered, and what a reading came back
     * short of has one slot to answer in — so reach read off {@link #admits} is lost wherever
     * another reason won it.
     */
    boolean everyRuleReachedAt(TermPath path) {
        TermPath above = alsoAt(path);
        return rules.everyRuleReachedAt(under(path))
                && (above == null || alsoReaching.outer().everyRuleReachedAt(above));
    }

    /**
     * What the rules of this value call {@code path}, for the questions every position answers.
     *
     * <p>Every position under this reading's root has a name here, the root's own included. What a
     * container holds is not one of them: an element is a value with a declaration of its own and a
     * reading is opened at it, so a path under this root never steps into one — and a position this
     * reading is not of is not a position it may be asked about.
     */
    private RuleKey under(TermPath path) {
        RuleKey where = keyOf(path);
        if (where == null) {
            throw new IllegalArgumentException(
                    path + " is not a position of the value read at " + root);
        }
        return where;
    }

    /** The ends the clauses reaching this value place on the coordinates at {@code path}, which is
     *  a different question from what {@link #at} leaves them. */
    List<FieldDomains.Placed> placedAt(TermPath path) {
        RuleKey where = keyOf(path);
        List<FieldDomains.Placed> here =
                where == null || where.isTheValueItself() ? List.of() : bounds().placedAt(where);
        TermPath above = alsoAt(path);
        if (above == null) {
            return here;
        }
        // Both, and kept apart. Each end carries the rule that drew it, so an author reading a
        // report of this position is sent to the clause that wrote the end and not to the value it
        // happened to be read through.
        List<FieldDomains.Placed> out = new ArrayList<>(here);
        out.addAll(alsoReaching.outer().placedAt(above));
        return List.copyOf(out);
    }

    /**
     * The ends a conjunct that placed none moved at the value this reading is opened at.
     *
     * <p>What {@link #placedAt} leaves out. The ends of a value's own coordinates are read off the
     * clauses as they are written, which is a reading that sees no end where no comparison places
     * one — so an end such a conjunct moved is invisible there, and is here.
     *
     * <p>Only the value's own. Everything under it is a position of its own and is answered at that
     * position, by {@link #placedAt}, which does not leave these out.
     */
    List<FieldDomains.Placed> movedAtTheValue() {
        return bounds().movedEnds().stream()
                .filter(each -> each.path().isTheValueItself())
                .toList();
    }

    /**
     * The ends the value's own conjuncts state on its own coordinates.
     *
     * <p>What {@link #placedAt} leaves out for the same reason it leaves the moved ones out: the
     * ends of a value's own coordinates are read off the clauses as they are written, and this is
     * the rest of them. A rule about the strings at a position leaves them running from one place
     * to another and states no comparison, so that reading sees nothing of it.
     *
     * <p>The comparisons are here too and are not left out. An end two readings both saw is one
     * end drawn by one conjunct of one rule, and putting the two together is what
     * {@link souther.compiler.check.DeclaredBounds.End#tighter} does with them — a second copy adds
     * no name and moves nothing.
     */
    List<FieldDomains.Placed> statedAtTheValue() {
        return bounds().stated().stream()
                .filter(each -> each.path().isTheValueItself())
                .toList();
    }

    /**
     * The same, and the moved ones beside them, for a reader asking about one position.
     *
     * <p><b>Whose ends these are is this reading's answer and not the asker's.</b> They are the
     * ends of the value the reading is opened at, so at any other position they are ends of another
     * value — and a reader that took them anyway would be holding the root's ends against the
     * numbers of whatever it happened to be reading. That was a silent nothing while the only thing
     * done with them was to keep the ones on the position's own number, and stops being one the
     * moment somebody asks what became of each of them.
     */
    List<FieldDomains.Placed> ownEndsAt(TermPath path) {
        RuleKey where = keyOf(path);
        if (where == null || !where.isTheValueItself()) {
            return List.of();
        }
        List<FieldDomains.Placed> out = new ArrayList<>(statedAtTheValue());
        out.addAll(movedAtTheValue());
        return List.copyOf(out);
    }

    /**
     * The rules saying where the coordinate at {@code path} stops that no end came out of.
     *
     * <p>At every path the value has, its own included — unlike {@link #placedAt}, whose empty
     * answer at the root is what the type's own reading already gives. A rule nothing could read is
     * not given twice by anybody, and a newtype's own clause is where the question started.
     */
    List<FieldDomains.NoLine> noLineAt(TermPath path) {
        RuleKey where = keyOf(path);
        List<FieldDomains.NoLine> here = where == null ? List.of() : bounds().noLineAt(where);
        TermPath above = alsoAt(path);
        if (above == null) {
            return here;
        }
        List<FieldDomains.NoLine> out = new ArrayList<>(here);
        out.addAll(alsoReaching.outer().noLineAt(above));
        return List.copyOf(out);
    }

    /**
     * The rules whose end at {@code path} a choice in them left open.
     *
     * <p>Asked of every reading that reaches the position, as the rules with no line are: a clause
     * of the value this position sits in and a clause of its own type are two ways of saying where
     * its values stop, and a choice in either of them leaves the same end open.
     */
    List<FieldDomains.EndLeftOpen> endsLeftOpenAt(TermPath path) {
        RuleKey where = keyOf(path);
        List<FieldDomains.EndLeftOpen> here =
                where == null ? List.of() : bounds().endsLeftOpenAt(where);
        TermPath above = alsoAt(path);
        if (above == null) {
            return here;
        }
        List<FieldDomains.EndLeftOpen> out = new ArrayList<>(here);
        out.addAll(alsoReaching.outer().endsLeftOpenAt(above));
        return List.copyOf(out);
    }

    /**
     * The clauses of this value's declarations that no end came out of, once each.
     *
     * <p>For the reading that draws lines rather than places ends. A rule relating two coordinates
     * places no end at either of them, and it is still a rule about where this behavior's values
     * part — so it is handed over as a clause, with the path the value it is written about stands
     * at, and read there in the vocabulary a line is drawn in.
     *
     * <p>One per comparison the reading arrived at, which is what it is handed. A conjunct read at
     * several places of one value is one conjunct and is handed on once; a conjunct stating several
     * comparisons — which is what a conjunction an author wrote as a denied choice is — states each
     * of them, and each is a rule this reading has something to do with. Both are settled where the
     * conjuncts are read and arrive that way, so there is nothing to work out again here: counted
     * by the rule alone, the second comparison of one conjunct was the first said again and never
     * reached the reading below.
     *
     * <p>Not what any of them came to. Which of these is a line is the drawing reading's answer,
     * and this reading's word for why it drew none is no part of the question — the two read the
     * same clause with different atoms, and a clause set aside here is one the other may read.
     * Only whether the arithmetic named an operation no form says goes with each
     * ({@link ClauseWithoutAnEnd#noFormSaysIt}): that is said to an author at every place the
     * comparison names, of the comparison and not of this reading's atoms.
     *
     * <p><b>What was handed on, and not what was reported.</b> Read off the findings, this carried
     * whatever the reading of ends owed an author a sentence about — so a rule that names a value,
     * which places no end and is nothing anyone has to lift, could not be passed along at all.
     */
    List<ClauseWithoutAnEnd> clausesWithoutAnEnd() {
        // A value no declaration stands under reads what a container states of its elements, and a
        // line is drawn by the declaration that wrote the rule — the container's, which is read at
        // the container. Nothing is handed on from here, and what this reading could not place an
        // end from is still said by what the position admits and by how much of it was read.
        if (bounds().named() == null) {
            return List.of();
        }
        return bounds().withoutAnEnd().stream()
                .map(each -> new ClauseWithoutAnEnd(each.statement(), each.states(), each.wrote(),
                        each.root(),
                        root,
                        bounds().named(), each.noFormSaysIt(), false))
                .toList();
    }

    /**
     * The declaration a value of {@code type} is read under: the name the signature wrote where it
     * names one, and the record beneath the names where it does not.
     *
     * <p>One name for both questions. Which declaration's rules reach the positions, and which
     * declaration is said to have taken an edge in, are answers about the same value — read apart,
     * an edge a wrapper narrowed was reported as narrowed by the record under it, which is a
     * declaration that may have no clause about the pair at all.
     */
    private static TypeSymbol readAs(Type type, Symbols symbols,
                                     DeclarationKinds kinds, SumCases sums) {
        TypeSymbol written = nameOf(type);
        return written != null
                && symbols.declaredNode(written) instanceof Hir.Data
                ? written : heldIn(type, symbols, kinds, sums);
    }

    /**
     * The declaration whose rules reach the position: the record under the names where there is
     * one, and the declaration as written where there is not.
     *
     * <p>A position that is not a record has no fields for a clause to relate, and its own rules
     * still say what a reading of them could not turn into a range — which is what keeps an edge it
     * refuses from being called writable. So the answer falls back to the name the signature wrote
     * rather than to nothing.
     */
    private static TypeSymbol heldIn(Type type, Symbols symbols,
                                     DeclarationKinds kinds, SumCases sums) {
        TypeSymbol record = recordIn(type, symbols, kinds, sums);
        return record != null ? record : nameOf(type);
    }

    /** The record a position holds, through the names it is written under: a value of
     *  {@code data SlotN = Slot} is a {@code Slot}, and the clauses relating its fields are
     *  {@code Slot}'s. */
    private static TypeSymbol recordIn(Type type, Symbols symbols,
                                       DeclarationKinds kinds, SumCases sums) {
        return TypeView.asWritten(type, symbols, kinds, sums).shape()
                instanceof Shape.Product product ? product.name() : null;
    }

    private static TypeSymbol nameOf(Type type) {
        return type instanceof Type.Ref ref ? ref.name() : null;
    }
}
