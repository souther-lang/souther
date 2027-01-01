package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.core.Core;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.semantics.TakenAs;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.values.Operand;
import souther.compiler.values.Value;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The invariants of the declarations the discharge check reads: each clause typed once, over the
 * fields it is written against, and read at a value by putting what each field is being given where
 * that field is read.
 *
 * <p>That reading is what lets the check hold one representation. A clause belongs to a declaration
 * and the values belong to a body, and a clause read over its own tree and a body read over another
 * would be two term grammars that have to be kept naming the same value the same way. A field is a
 * binding, so putting a value there is a substitution, and what comes out is an expression of the
 * body's own kind.
 *
 * <p>Everything here is remembered, because both the seeding and every construction ask the same
 * declaration the same questions.
 */
final class Clauses {

    private final RuleReadingSource source;
    private final Symbols symbols;
    private final ExpandedClauseLookup expandedClauses;
    private final ClauseLocations written;
    /** Where what a declaration says is answered from — the declaration's own reading of it, and
     *  not one this reader makes out of the tree it was handed. Which clauses it has, what each of
     *  them states, and what it spreads all come from here. */
    private final PublishedDeclarations published;
    private final Map<TypeSymbol.AtModule, Map<String, Type>> fields = new HashMap<>();
    private final Map<TypeSymbol.AtModule, Map<String, BindingId>> bindings =
            new HashMap<>();
    /** Remembered per declaration, not per clause: a clause an include brings in is one expression
     * reached under two names, and what it types to is read against the fields of the one asking. */
    private final Map<TypeSymbol, Map<Hir.Expr, TypedClause>> typed = new HashMap<>();
    /** What governs each declaration this reading has been asked about, and each one the walk
     * reached under it: a type spread by two of them is walked once. */
    private final Map<TypeSymbol.AtModule, PublishedRules> effective = new HashMap<>();
    /** Which of a declaration's own fields each typed clause reads — what a construction has to have
     * filled for the clause to be read at all, and which of them only for how many they hold. */
    private final Map<Core, FieldsRead> readsFields = new IdentityHashMap<>();

    /**
     * @param source where this reads: the scope its names mean something in, where a declaration's
     *        clauses are answered from in the representation the discharge rules are written at
     *        ({@link InliningPolicy#DISCHARGE}), where what one states is answered from, where one
     *        is written, and which source that is. Taken whole rather than in parts, so that what
     *        is read here and what a reading made here is filed under are the one source
     *        ({@link RuleReadingSource#origin}); handed the parts, a reader below could be given a
     *        scope from one and an origin from another.
     */
    Clauses(RuleReadingSource source) {
        this.source = source;
        this.symbols = source.symbols();
        this.expandedClauses = source.invariants();
        this.written = source.written();
        this.published = source.published();
    }


    /** Where this reads, for a reader that has to hand it on rather than ask for one of its own. */
    RuleReadingSource source() {
        return source;
    }

    /** Where a clause of a declaration is written, for the same reader — asked where a sentence
     *  points and read by nothing here. */
    ClauseLocations written() {
        return written;
    }

    /** Every rule that applies to {@code named}, as the declarations that wrote them publish them,
     * with whether every one of them was reached. */
    PublishedRules of(TypeSymbol.AtModule named) {
        return PublishedRules.governing(named, published, effective);
    }

    /**
     * The clauses {@code named} itself writes, in the representation an expansion left them in.
     *
     * <p>The one way a tree of a declaration is reached here, and it is the producing side's: what
     * a declaration states is worked out from the clauses its own module expanded, and published
     * so that every reader elsewhere takes it from {@link #of} instead. Its own and not the ones it
     * spreads in, because what this is for is a declaration answering for what it wrote.
     */
    List<TypeOps.Declared> declaredHere(TypeSymbol.AtModule named) {
        return TypeOps.writtenOn(named, expandedClauses);
    }

    /**
     * What each field {@code named} reaches holds — its own and the ones its spreads bring in.
     *
     * <p>Asked of the source rather than worked out from a declaration read here. What a value of
     * the type is made of is one answer about the declarations the spread reaches, and a reader
     * walking their trees again would be a second one — made afresh for every reader, and moving
     * whenever anything above any of those declarations is edited.
     */
    Map<String, Type> fieldsOf(TypeSymbol.AtModule named) {
        return fields.computeIfAbsent(named, name -> source().fieldTypes().of(name));
    }

    /**
     * Which binding each of {@code named}'s fields is — what a clause reads, and what a construction
     * fills.
     *
     * <p>Keyed by the name and not by the declaration, because that is what the binding is a function
     * of: two modules may declare one spelling, and a reader with both in sight would otherwise have
     * them answer alike.
     */
    Map<String, BindingId> bindingsOf(TypeSymbol.AtModule named) {
        return bindings.computeIfAbsent(named, name -> source().bindings().of(name));
    }

    /**
     * {@code clause} as the checker types it: over {@code named}'s own fields, each a binding, in
     * the representation this check reads. Asked once per clause, because typing one walks it.
     *
     * <p>{@link TypedClause.Stopped} where typing it did not finish. This used to answer null for
     * that, saying it was the same answer as a clause naming something outside the fragment; it is
     * not, and it never was — the elaborator does not answer null of its own accord, so every one of
     * those was an exception caught here and dropped.
     */
    TypedClause typed(ClauseAsExpanded clause, TypeSymbol.AtModule named) {
        return typed.computeIfAbsent(named, _ -> new IdentityHashMap<>())
                .computeIfAbsent(clause.read(), _ -> SecondaryClauseReading.of(clause, over(named),
                        "typing a clause of " + named));
    }

    /** What a clause of {@code named} is read over, worked out inside the reading for the reason
     *  {@link SecondaryClauseReading.Over} gives. */
    private Supplier<SecondaryClauseReading.Over> over(TypeSymbol.AtModule named) {
        // No declaration in the context. What a clause of one is typed against is the fields it
        // reads, which the scope below holds; the node a context carries is read where a
        // declaration's own text is checked, and a clause reached from another module is not that.
        return () -> new SecondaryClauseReading.Over(
                DataChecker.fieldScope(named, fieldsOf(named), source().bindings()),
                CheckContext.of(symbols, source().declarations(), ReachedValueLocations.NOT_HELD)
                        .forDischarge());
    }

    /**
     * What {@code clause} states where each field is given what {@code given} says, or why it
     * states nothing this reading can read.
     *
     * <p>Taken from what the declaration that wrote the clause publishes, and not worked out from
     * the tree that declaration was written as. What a clause states is that declaration's answer,
     * and a reader typing the authored tree again is a second answer to it — one that is made
     * afresh for every reader and that moves whenever anything above the declaration is edited.
     *
     * <p>The term goes no further than this reading. What comes back to the caller is a clause read
     * at the fields it was given, which is this reading's own tree from here on; where the clause is
     * written is asked of {@link ClauseLocations} by whoever puts a caret under it.
     *
     * <p>A field nothing was given — one a construction leaves out — leaves the clause naming a value
     * that is not there, and the clause is left to the run-time check rather than read against
     * nothing.
     */
    private ClausesInOrder.OneClause readAt(ClauseMeaning clause, TypeSymbol.AtModule named,
                                            Map<BindingId, Core> given) {
        return switch (clause) {
            case ClauseMeaning.Stopped stopped -> new ClausesInOrder.OneClause.Unread(
                    stopped.ref(), ClausesInOrder.WhyAClauseIsUnread.NO_FORM);
            case ClauseMeaning.Stated it when !everyFieldRead(given, named, it.fieldsRead()) ->
                    new ClausesInOrder.OneClause.Unread(it.ref(),
                            ClausesInOrder.WhyAClauseIsUnread.A_FIELD_LEFT_OUT);
            case ClauseMeaning.Stated it -> statedOver(it, given);
        };
    }

    private ClausesInOrder.OneClause statedOver(ClauseMeaning.Stated clause,
                                                Map<BindingId, Core> given) {
        Core term = clause.states().termForClauseReading();
        return new ClausesInOrder.OneClause.Stated(clause.ref(), term, given, clause.parts(),
                ElementBindings.of(term, ElementProvenance.NONE, source.newtypes()));
    }

    /**
     * Every clause of {@code named} in the order a construction checks them, each over the fields
     * of a value that is there already and is handed nothing.
     */
    ClausesInOrder ofAValueOf(TypeSymbol.AtModule named) {
        PublishedRules rules = of(named);
        List<ClausesInOrder.OneClause> out = new ArrayList<>();
        for (ClauseMeaning clause : rules.reached()) {
            out.add(switch (clause) {
                case ClauseMeaning.Stopped stopped -> new ClausesInOrder.OneClause.Unread(
                        stopped.ref(), ClausesInOrder.WhyAClauseIsUnread.NO_FORM);
                case ClauseMeaning.Stated it -> statedOver(it, Map.of());
            });
        }
        return new ClausesInOrder(out, rules.everyRuleReached());
    }

    /**
     * Every clause of {@code named} in the order a construction checks them, each read where its
     * fields are given what {@code given} says or left unread with why ({@link ClausesInOrder}).
     */
    ClausesInOrder inOrder(TypeSymbol.AtModule named, Map<BindingId, Core> given) {
        PublishedRules rules = of(named);
        List<ClausesInOrder.OneClause> out = new ArrayList<>();
        for (ClauseMeaning clause : rules.reached()) {
            out.add(readAt(clause, named, given));
        }
        return new ClausesInOrder(out, rules.everyRuleReached());
    }

    /**
     * What a clause states as this reading's own tree, and the rules its author wrote it as.
     *
     * <p>The two together because they are one answer about one clause and a reader takes both: the
     * parts are found again in the very tree beside them, so a reader handed them apart can be
     * handed them from two lookups that need not have agreed.
     *
     * @param states what it states, with nothing put in for the fields
     * @param parts the rules its author wrote it as
     */
    record AsStated(Core states, ClauseMeaning.Parts parts) {

        AsStated {
            if (states == null || parts == null) {
                throw new IllegalArgumentException(
                        "a clause that states something states it as some rules");
            }
        }
    }

    /**
     * The parts of a stated clause, each as a subtree of the one reading of the whole.
     *
     * <p>The clause read into its shape, which is done here for every reader of a declaration's
     * rules. Which parts there are was settled where the clause was split and nothing here decides
     * it; what this adds is that they are subtrees of one reading, so what a reader says about an
     * occurrence is said in the numbering the whole clause hands out rather than in one that starts
     * wherever a part does.
     *
     * <p>One place, because reading a clause into its shape is answering what its author wrote. Two
     * readers doing it for themselves are two answers to that, arrived at under whatever polarity
     * each of them wrote down.
     */
    List<StatedPart> partsOf(AsStated stated) {
        return stated.parts().onto(ClauseExpr.of(stated.states(), true));
    }

    /**
     * What {@code clause} states, or {@code null} where its declaration has no form for it.
     *
     * <p>For the reader that seeds a declaration's own fields, where each field stands for itself
     * and there is nothing to substitute. The same statement the reading below puts a
     * construction's values into, taken the same way and from the same place.
     */
    AsStated stated(ClauseMeaning clause) {
        return clause instanceof ClauseMeaning.Stated it
                ? new AsStated(it.states().termForClauseReading(), it.parts()) : null;
    }

    /** Whether {@code given} holds a value for every one of {@code fields}, which are named as the
     *  declaration writes them and are reached here through this reading's own bindings. */
    private boolean everyFieldRead(Map<BindingId, Core> given, TypeSymbol.AtModule named,
                                   Set<String> fields) {
        Map<String, BindingId> bindings = bindingsOf(named);
        for (String each : fields) {
            BindingId binding = bindings.get(each);
            if (binding == null || !given.containsKey(binding)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Every clause of {@code named}, each stated where its fields are given what {@code given} says,
     * and the ones that state nothing this check can read left out.
     *
     * <p>Both directions ask this. What a clause guarantees where the value already exists and what
     * it owes where one is being built are the same clauses read the same way, and they differ only
     * in what the fields are given — a read of each field, or the value each is being handed.
     */
    StatedClauses statedAt(TypeSymbol.AtModule named, Map<BindingId, Core> given) {
        List<Stated> stated = new ArrayList<>();
        List<RuleRef.Invariant> lost = new ArrayList<>();
        for (ClausesInOrder.OneClause one : inOrder(named, given).inOrder()) {
            switch (one) {
                // The clause as one reading, and the parts its author wrote as subtrees of that
                // very reading. Read apart instead, a conjunct would be read without the conjunct
                // beside it, and a branch one of them rules out would stand.
                case ClausesInOrder.OneClause.Stated it -> {
                    Core states = it.substituted();
                    stated.add(new Stated(it.clause(), states,
                            partsOf(new AsStated(states, it.parts()))));
                }
                case ClausesInOrder.OneClause.Unread it ->
                        lost.add(new RuleRef.Invariant(it.clause()));
            }
        }
        return new StatedClauses(List.copyOf(stated), List.copyOf(lost));
    }


    /**
     * The clauses of one declaration as they read here, and whether they are all of them.
     *
     * <p>The second because leaving one out is not visible in the first. A clause that states
     * nothing this can read is dropped, and a caller handed the rest has no way to tell a
     * declaration whose every clause was read from one whose clauses it is holding some of — the
     * two are the same list with different things missing from it. Said here, where the dropping
     * happens, rather than counted again by whoever needs to know.
     *
     * @param lost which clauses the declaration writes are not in {@code clauses}, named rather
     *             than counted. A caller told only that something was lost has to find out what it
     *             was about by reading the declaration again, and a reader that answers for the
     *             rules it was handed would otherwise answer for a rule it never saw
     */
    record StatedClauses(List<Stated> clauses, List<RuleRef.Invariant> lost) {

        public StatedClauses {
            clauses = List.copyOf(clauses);
            lost = List.copyOf(lost);
        }

        /** What a reading told to leave a declaration's clauses out gets: none of them, and nothing
         * lost. */
        static final StatedClauses NONE_ASKED_FOR = new StatedClauses(List.of(), List.of());

        /** Whether every clause the declaration writes is in {@link #clauses}. */
        boolean everyClauseStated() {
            return lost.isEmpty();
        }
    }

    /**
     * One clause as it reads at a construction, beside the clause it is a reading of, and the parts
     * its author wrote it in.
     *
     * <p>A check that judges the clauses one at a time has something to say about the one it could
     * not settle, and what it says it by is what {@link Clause.Ref} holds — which the clauses were
     * flattened out of before reaching here, leaving every unproven clause reported as "the
     * invariant". Where the clause is written is not among it and is looked up where a sentence
     * points ({@link ClauseLocations}).
     *
     * <p>The parts are two views of one reading and not two readings. What a clause states is read
     * as one thing — its conjuncts meet there, and a branch one of them rules out is ruled out
     * there — and what an author is answerable for is a part; each part is a subtree of
     * {@code expr} and not a tree read beside it.
     */
    record Stated(Clause.Ref clause, Core expr, List<StatedPart> parts) {

        public Stated {
            parts = List.copyOf(parts);
        }
    }

    /**
     * One part of a clause as it reads here, with what it is called as a part of the rule.
     *
     * <p>The identity comes from the split that wrote the parts down and is carried rather than
     * worked out here: which part of a clause a tree is is not something a reader of the tree can
     * answer, and a reader that counted them would be a second walk deciding which parts there are.
     *
     * <p>{@code statements} is the number each statement of the part is to have, where the part
     * was handed with them ({@link ClauseMeaning.Parts.One}); none where it is numbered as it is
     * read ({@link ConjunctStatements}).
     */
    record StatedPart(PartId<RuleRef.Invariant> id, ClauseExpr of,
                      List<StatementNumber> statements) {

        public StatedPart {
            if (id == null || of == null || statements == null) {
                throw new IllegalArgumentException("a part read here is some rule's part and a form");
            }
            statements = List.copyOf(statements);
        }

        /** A part whose statements are numbered as it is read. */
        StatedPart(PartId<RuleRef.Invariant> id, ClauseExpr of) {
            this(id, of, List.of());
        }

        /** The part as the tree holds it, which is the outermost node its shape was spelled as. */
        Core expr() {
            return of.written();
        }
    }

    /** Every clause of {@code named}, as the declaration that wrote it publishes it. */
    List<ClauseMeaning> declared(TypeSymbol.AtModule named) {
        return of(named).reached();
    }

    /**
     * Which of {@code named}'s fields {@code clause} reads, remembered: a clause is read at every
     * construction of its type, and what it reads does not change between them.
     *
     * <p>Every field a value of {@code named} has, which is the fields it writes together with the
     * ones its spreads bring in ({@link #bindingsOf}). What a construction has to have filled is
     * the question, and a field brought in is filled like any other.
     *
     * <p>By the name a field is reached under and not by the binding it is read through. A binding
     * is one reading's way of reaching a field, so two readings of one declaration name the same
     * fields through two bindings. Said as bindings, the answer could only be used by the reading
     * that produced it, which is the reading that already had the tree.
     */
    Set<String> fieldsRead(Core clause, TypeSymbol.AtModule named) {
        return fieldsReadBy(clause, named).all();
    }

    /**
     * The places {@code clause} reads in a value of {@code named}, and what it reads at each
     * ({@link ClauseRead}), remembered with {@link #fieldsRead}.
     *
     * <p>Named as the rules of the value name a place ({@link RuleKey}), for the reason
     * {@link #fieldsRead} names fields and not bindings: the places are the same in every reading.
     */
    Set<ClauseRead> reads(Core clause, TypeSymbol.AtModule named) {
        return fieldsReadBy(clause, named).reads();
    }

    /**
     * Whether {@code clause} states exactly comparisons of one sum of the places it reads
     * ({@link ClauseAffineMeaning}), named as the rules of the value name them.
     */
    ClauseAffineMeaning affineMeaning(Core clause, TypeSymbol.AtModule named) {
        Map<BindingId, String> declared = new HashMap<>();
        bindingsOf(named).forEach((name, binding) -> declared.put(binding, name));
        return new ReadsOfAClause(declared, source.newtypes().of(named.key()), source.newtypes(),
                symbols, new HashMap<>(), new ArrayList<>(), new ArrayList<>(), new HashSet<>(),
                new HashSet<>())
                .exactly(clause, symbols, source.declarations());
    }

    /** Both answers about what {@code clause} reads, from one walk of it. */
    private FieldsRead fieldsReadBy(Core clause, TypeSymbol.AtModule named) {
        return readsFields.computeIfAbsent(clause, read -> {
            Map<BindingId, String> declared = new HashMap<>();
            bindingsOf(named).forEach((name, binding) -> declared.put(binding, name));
            Set<BindingId> bindings = new HashSet<>();
            Set<ClauseRead> reads = new HashSet<>();
            new ReadsOfAClause(declared, source.newtypes().of(named.key()), source.newtypes(),
                    symbols, new HashMap<>(), new ArrayList<>(), new ArrayList<>(), bindings, reads)
                    .readsOf(read);
            Set<String> all = new HashSet<>();
            for (BindingId each : bindings) {
                String name = declared.get(each);
                if (name != null) {
                    all.add(name);
                }
            }
            return new FieldsRead(Set.copyOf(all), Set.copyOf(reads));
        });
    }

    /**
     * What a clause reads.
     *
     * @param all   every field it reads
     * @param reads every place of the value it reads, and what it reads there
     */
    private record FieldsRead(Set<String> all, Set<ClauseRead> reads) {}

    /**
     * One walk of a clause: every binding it reads, into {@code bindings}, and every place of the
     * value it reads, into {@code reads}.
     *
     * <p>A chain of fields down from one of the value's fields is one place, at its end. Anything
     * else is gone down, so a value read some other way is read at the longest chain it is made of
     * — whole, where it is a field handed to an operation. The one exception is the value a count
     * is taken of ({@link TakenAs.HowManyItHolds}) where it is a chain holding a list, a set or a
     * map: what is read there is how many it holds.
     *
     * @param fields which of the value's fields each binding is
     * @param wraps  whether the value is a newtype's, whose one field is the value itself; a
     *               record's fields are each a place of their own
     */
    private record ReadsOfAClause(Map<BindingId, String> fields, boolean wraps,
                                  DeclarationNewtypes newtypes, Symbols symbols,
                                  Map<BindingId, Location> aliases,
                                  List<Lookup> lookups, List<Apart> aparts,
                                  Set<BindingId> bindings, Set<ClauseRead> reads) {

        ReadsOfAClause {
            Objects.requireNonNull(fields, "a walk of a clause knows which binding each field is");
            Objects.requireNonNull(newtypes, "a walk of a clause knows which names wear one value");
            Objects.requireNonNull(aliases, "a walk of a clause knows what a name was given");
            Objects.requireNonNull(lookups, "a walk of a clause gathers its lookups somewhere");
            Objects.requireNonNull(aparts, "a walk of a clause gathers its apart calls somewhere");
            Objects.requireNonNull(bindings, "a walk of a clause gathers bindings somewhere");
            Objects.requireNonNull(reads, "a walk of a clause gathers places somewhere");
        }

        /** A lookup in a container that is a place of the value: the lookup, and the container. */
        private record Lookup(Core lookup, Location container) {}

        /** A call saying no two elements of a container that is a place of the value share what a
         *  run reads off one: the call, the container, and the run. */
        private record Apart(Core call, Location container, List<String> run) {}

        /**
         * Every place of {@code clause} it reads. The containers it looks members up in, and those
         * it says the elements of are apart, are read once the whole clause has been walked,
         * because whether a part is one the clause cannot be true without is a question about the
         * clause around it.
         */
        void readsOf(Core clause) {
            walk(clause);
            List<EntryHeld.Stated> entries = entriesStated(clause);
            for (Lookup each : lookups) {
                if (WhatAClauseNeeds.aMemberFound(clause, each.lookup())) {
                    bindings.add(each.container().root());
                    reads.add(new ClauseRead(keyOf(each.container()),
                            ClauseRead.Kind.A_MEMBER_THE_CLAUSE_NEEDS, RuleKey.THE_VALUE,
                            memberLookedUp(each.lookup(), entries)));
                } else {
                    read(each.container(), ClauseRead.Kind.A_LOOKED_UP_MEMBER, RuleKey.THE_VALUE);
                }
            }
            for (Apart each : aparts) {
                read(each.container(), WhatAClauseNeeds.elementsApart(clause, each.call())
                        ? ClauseRead.Kind.ELEMENTS_THE_CLAUSE_NEEDS_APART
                        : ClauseRead.Kind.EACH_ELEMENTS_RUN, new RuleKey(each.run()));
            }
        }

        /**
         * Each entry a statement of {@code clause} asks a map for, statement by statement as a
         * declaration's rules are read ({@link ConjunctStatements}): a conjunction asks one entry
         * per conjunct, and the bindings crossed are followed as every reader of a rule follows
         * them.
         */
        private List<EntryHeld.Stated> entriesStated(Core clause) {
            List<EntryHeld.Stated> out = new ArrayList<>();
            for (ConjunctStatements.Stated each
                    : ConjunctStatements.statedBy(ClauseExpr.of(clause, true))) {
                Map<BindingId, Core> given = new HashMap<>();
                each.crossed().forEach(crossed -> entering(given, crossed.binding()));
                EntryHeld.Stated entry = entryStated(each.said(), given, newtypes);
                if (entry != null) {
                    out.add(entry);
                }
            }
            return out;
        }

        private void walk(Core e) {
            if (Core.withoutStanding(e) instanceof Core.LetIn let && let.binder().binding() != null) {
                Location given = locationOf(let.value());
                if (given != null) {
                    aliases.put(let.binder().binding(), given);
                    walk(let.body());
                    return;
                }
            }
            Location at = locationOf(e);
            if (at != null) {
                read(at, ClauseRead.Kind.ITS_VALUES, RuleKey.THE_VALUE);
                return;
            }
            Core.PreservedCall call = e instanceof Core.PreservedCall preserved ? preserved : null;
            // As written: whether the clause wants it or its denial is the need's to say. And only
            // where it answers for every value: one that may stop works out more of each element
            // than the run, and whether it stops turns on that.
            ElementsApart.Stated apart = ElementsApart.stated(e, true, newtypes);
            Location container = apart == null || !apart.answersEverywhere() ? null
                    : locationOf(apart.container());
            if (container != null) {
                aparts.add(new Apart(e, container, apart.run()));
                return;
            }
            if (e instanceof Core.Read r) {
                bindings.add(r.binding());
            }
            Core counted = call == null ? null : countedArgument(call);
            Core looked = entryLookedUp(e);
            Core.forEachChild(e, child -> {
                if (child == counted) {
                    read(locationOf(child), ClauseRead.Kind.HOW_MANY_IT_HOLDS, RuleKey.THE_VALUE);
                } else if (child == looked) {
                    lookups.add(new Lookup(e, locationOf(child)));
                } else {
                    walk(child);
                }
            });
        }

        /** The container {@code e} looks a member up in or asks the membership of, where that is a
         *  place of the value; null otherwise. */
        private Core entryLookedUp(Core e) {
            AnOperationApplied applied = AnOperationApplied.of(e);
            AnOperationApplied.Searched searched = applied == null ? null : applied.searches();
            return searched != null && locationOf(searched.container()) != null
                    ? searched.container() : null;
        }

        private void read(Location at, ClauseRead.Kind kind, RuleKey run) {
            bindings.add(at.root());
            reads.add(new ClauseRead(keyOf(at), kind, run));
        }

        /**
         * The member {@code lookup} looks for, where what it looks for is a place of the value:
         * a key of a map for a lookup in one, an element otherwise, and for a key the numbers
         * the statements in {@code entries} say the value under it is to be one of where they
         * are of this lookup's key and container.
         */
        private Optional<ClauseRead.Member> memberLookedUp(Core lookup,
                                                           List<EntryHeld.Stated> entries) {
            AnOperationApplied applied = AnOperationApplied.of(lookup);
            AnOperationApplied.Searched searched = applied == null ? null : applied.searches();
            Operand<RuleKey> member = searched == null ? null : operandOf(searched.member());
            if (member == null) {
                return Optional.empty();
            }
            boolean asAKey = searched.aKey();
            ValueAsked valueIn = null;
            Location container = asAKey ? locationOf(searched.container()) : null;
            for (EntryHeld.Stated entry : entries) {
                if (container != null && entry.valueIn() != null
                        && member.equals(operandOf(entry.key()))
                        && container.equals(locationOf(entry.container()))) {
                    valueIn = valueIn == null ? entry.valueIn() : valueIn.meet(entry.valueIn());
                }
            }
            return Optional.of(new ClauseRead.Member(member, asAKey, Optional.ofNullable(valueIn)));
        }

        /**
         * What {@code e} is: the place of the value it stands at, or the value the source wrote —
         * or null where it is neither, which a rule cannot ask a container to hold.
         */
        private Operand<RuleKey> operandOf(Core e) {
            Location at = locationOf(e);
            if (at != null) {
                return new Operand.At<>(keyOf(at));
            }
            Value written = WrittenMember.of(e, symbols);
            return written == null ? null : new Operand.Written<>(written);
        }

        /** What the rules of the value call the place {@code at}. */
        private RuleKey keyOf(Location at) {
            List<String> steps = new ArrayList<>();
            if (!wraps) {
                steps.add(fields.get(at.root()));
            }
            steps.addAll(at.path());
            return new RuleKey(steps);
        }

        /**
         * The clause as the comparisons of one sum it comes to exactly, or {@link
         * ClauseAffineMeaning#UNREAD} where any part of it is something else.
         *
         * <p>Every part is accounted for: a conjunction of comparisons whose sides are whole numbers
         * read as arithmetic over places of the value. What a connective, a denial and a binding
         * make of the clause is {@link ClauseExpr}'s, what a comparison states is
         * {@link StatedComparison}'s and what a side comes to is {@link AffineForms}', so a shape
         * those learn to read is read here as well. A part that is a choice, a call nothing says
         * is arithmetic or a product of two places is no comparison of that kind, and the clause
         * holds back more than the others say.
         */
        ClauseAffineMeaning exactly(Core clause, Symbols symbols, DeclarationAccess declarations) {
            AffineForms.Reading<RuleKey, Map<BindingId, Core>> places =
                    placesOfTheValue(symbols, declarations);
            List<ClauseAffineMeaning.Comparison> conjuncts = new ArrayList<>();
            if (!conjunctsOf(ClauseExpr.of(clause, true), Map.of(), places, conjuncts)
                    || conjuncts.isEmpty()) {
                return ClauseAffineMeaning.UNREAD;
            }
            return ClauseAffineMeaning.ofComparisons(conjuncts);
        }

        /** Whether every part of {@code shape} that holds with it is a comparison, added to
         *  {@code out}; the parts of a choice hold with it only one at a time, so it is none. */
        private boolean conjunctsOf(ClauseExpr shape, Map<BindingId, Core> held,
                                    AffineForms.Reading<RuleKey, Map<BindingId, Core>> places,
                                    List<ClauseAffineMeaning.Comparison> out) {
            return switch (shape) {
                case ClauseExpr.Joined joined -> joined.how() == ConditionJoin.BOTH
                        && conjunctsOf(joined.left(), held, places, out)
                        && conjunctsOf(joined.right(), held, places, out);
                case ClauseExpr.Scoped scoped -> conjunctsOf(scoped.body(),
                        places.inside(scoped.binding(), held), places, out);
                case ClauseExpr.Leaf leaf -> comparison(leaf, held, places, out);
            };
        }

        private boolean comparison(ClauseExpr.Leaf leaf, Map<BindingId, Core> held,
                                   AffineForms.Reading<RuleKey, Map<BindingId, Core>> places,
                                   List<ClauseAffineMeaning.Comparison> out) {
            StatedComparison stated = StatedComparison.of(leaf);
            if (stated == null || Core.withoutStanding(stated.left()).type() != Type.INT
                    || Core.withoutStanding(stated.right()).type() != Type.INT) {
                return false;
            }
            LinearForm<RuleKey> left = AffineForms.of(stated.left(), held, places);
            LinearForm<RuleKey> right = AffineForms.of(stated.right(), held, places);
            LinearForm<RuleKey> between = left == null || right == null ? null
                    : left.minus(right).orNull();
            if (between == null || between.coefs().isEmpty() || !between.constant().isWhole()
                    || !between.coefs().values().stream().allMatch(ExactRatio::isWhole)) {
                return false;
            }
            ClauseAffineMeaning.Comparison said = canonical(between, stated.relationUnder(true));
            if (said == null) {
                return false;
            }
            out.add(said);
            return true;
        }

        /**
         * A whole number of the value is a place of it, and a name is the value it was given.
         *
         * <p>The answers {@link AffineForms} asks of its caller and nothing it can work out itself:
         * a place of the value is an atom, and a name that is no field of it stands for what a
         * binding of the clause gave it.
         */
        private AffineForms.Reading<RuleKey, Map<BindingId, Core>> placesOfTheValue(
                Symbols symbols, DeclarationAccess declarations) {
            return new AffineForms.Reading<>() {

                @Override
                public Symbols symbols() {
                    return symbols;
                }

                @Override
                public DeclarationAccess declarations() {
                    return declarations;
                }

                @Override
                public LinearForm<RuleKey> leafOf(Core e, Map<BindingId, Core> at) {
                    Core bare = Core.withoutStanding(e);
                    Location place = bare.type() == Type.INT ? locationOf(bare) : null;
                    return place == null ? null : LinearForm.atom(keyOf(place));
                }

                @Override
                public Map<BindingId, Core> inside(Core.LetIn li, Map<BindingId, Core> at) {
                    if (li.binder().binding() == null) {
                        return at;
                    }
                    Map<BindingId, Core> inner = new HashMap<>(at);
                    inner.put(li.binder().binding(), li.value());
                    return inner;
                }

                @Override
                public ValueStanding.ReadThrough<Map<BindingId, Core>> readThrough(
                        Core.Read read, Map<BindingId, Core> at) {
                    Core value = at.get(read.binding());
                    return value == null ? null : new ValueStanding.ReadThrough<>(value, at);
                }

                @Override
                public List<ValueStanding.ReadThrough<Map<BindingId, Core>>> alternativesOf(
                        Core.Read read, Map<BindingId, Core> at) {
                    return null;
                }

                @Override
                public boolean readsThrough(Core.FieldAccess fa, Map<BindingId, Core> at) {
                    return locationOf(fa.target()) == null
                            && !Location.isStep(fa.target().type(), fa.field(), newtypes);
                }
            };
        }

        /**
         * The comparison {@code form rel 0} with the first place by name weighing one, so that
         * {@code 100 <= a + b} and {@code 2 * a + 2 * b >= 200} are the one comparison
         * {@code a + b - 100 >= 0}. Null where the exact arithmetic cannot hold it.
         */
        private static ClauseAffineMeaning.Comparison canonical(LinearForm<RuleKey> form, Rel rel) {
            RuleKey first = form.coefs().keySet().stream()
                    .min(Comparator.comparing(key -> String.join(".", key.steps()))).orElseThrow();
            LinearForm.Stated<RuleKey> one = form.weighingOne(first, rel).orNull();
            return one == null ? null : new ClauseAffineMeaning.Comparison(one.form(), one.rel());
        }

        /** Where {@code e} is in the value, where it is one of its fields or a chain read off one. */
        private Location locationOf(Core e) {
            return Location.of(e, newtypes,
                    binding -> fields.containsKey(binding) ? Location.of(binding)
                            : aliases.get(binding),
                    this::stepsOf);
        }

        /** The names of {@code p} that are steps: a newtype's own {@code value} is none
         *  ({@link Location#isStep}). */
        private FieldPath stepsOf(Core.FieldProjection p) {
            return Location.stepsOf(p, newtypes);
        }

        /** The argument of {@code call} it counts the elements of, where that is a place of the
         *  value holding a list, a set or a map; null otherwise. */
        private Core countedArgument(Core.PreservedCall call) {
            BoundOperationFact.AnswersANumberTakenOfAValueItIsGiven taken =
                    DefaultBoundOperationFacts.get().numberTakenOf(call.declared().operation());
            if (taken == null || !(taken.how() instanceof TakenAs.HowManyItHolds)) {
                return null;
            }
            Core argument = call.args().get(taken.of().position());
            Type holds = Core.withoutStanding(argument).type();
            return (holds instanceof Type.ListOf || holds instanceof Type.SetOf
                    || holds instanceof Type.MapOf) && locationOf(argument) != null
                    ? argument : null;
        }
    }

    /**
     * What a binding crossed on the way to a statement gives its name: the value it binds, with
     * the names given before it already spent.
     */
    static void entering(Map<BindingId, Core> given, Core.LetIn binding) {
        given.put(binding.binder().binding(), substituted(binding.value(), given));
    }

    /**
     * The entry {@code said} asks a map for, in the places of the value, or null where it asks
     * nothing of the kind: the one way a statement is read as one, for the reader that files it
     * under its rule ({@link InvariantStatements}) and the one that publishes the member it
     * needs ({@link ClauseRead.Member}).
     *
     * @param given what the bindings crossed to reach the statement give their names
     */
    static EntryHeld.Stated entryStated(ClauseExpr.Part said, Map<BindingId, Core> given,
                                        DeclarationNewtypes newtypes) {
        return said.positive()
                ? EntryHeld.read(substituted(said.of(), given), core -> core, newtypes) : null;
    }

    /**
     * {@code e} with each binding {@code given} names replaced by the value it was given, except
     * where the name stands for that value narrowed. A name an arm gives the scrutinee narrowed to
     * one of its cases is of that case, and the scrutinee is of another named type, the whole
     * union: put in the name's place it would be an operand of another type than the one the
     * clause was written over, so the name is left standing, as one whose value is not known here.
     * A value whose type only says less of its elements, such as an empty list, is the value the
     * name has.
     */
    static Core substituted(Core e, Map<BindingId, Core> given) {
        if (e instanceof Core.Read r) {
            Core value = given.get(r.binding());
            return (value != null && !isNarrowedFrom(r.type(), value.type())) ? value : r;
        }
        return Core.mapAll(e, child -> substituted(child, given),
                // A name slot holds a binding and nothing else, so a value put there would be
                // something the reader of that slot cannot load. Only another name may stand there.
                // It identifies a binding and is no typed value position: a type the substituted
                // value stands as belongs to the value, and not to this slot.
                name -> Core.withoutStanding(substituted(name, given)) instanceof Core.Read r
                        ? r : name);
    }

    /** Whether a name of type {@code named} stands for a value of type {@code value} narrowed to
     *  one of its cases: the value of a union, or of one named type where the name is of
     *  another. */
    private static boolean isNarrowedFrom(Type named, Type value) {
        return !named.equals(value) && (value instanceof Type.Union
                || (value instanceof Type.Ref && named instanceof Type.Ref));
    }

}
