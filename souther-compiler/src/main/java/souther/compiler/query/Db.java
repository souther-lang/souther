package souther.compiler.query;

import souther.compiler.check.DeclarationReadings;
import souther.compiler.check.LentReadings;
import souther.compiler.check.ResolvedSymbols;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Symbols;
import souther.compiler.check.TheCompilationsSources;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.partition.Allowances;
import souther.compiler.revision.StoreWork;
import souther.compiler.source.SourceId;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.values.StringFacts;
import souther.compiler.values.StringMachineAnswers;

import java.util.ArrayDeque;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.DiagnosticPlace;
import souther.compiler.diag.Primary;
import souther.compiler.diag.WhereItFailed;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The store a compilation's questions are asked of: it answers a {@link Key} by running it once,
 * keeps the answer, and hands the same answer to everyone who asks again.
 *
 * <p>It also watches. While a key is being answered, every key it asks is recorded against it, so
 * afterwards the graph knows what each answer was built from. That is what makes a question
 * depending on itself visible at the moment it happens rather than as a stack overflow, and it is
 * what lets an edit be absorbed: change a source, and the only answers recomputed are the ones that
 * read something that changed.
 *
 * <p>Recomputing is not the same as changing. An answer that comes out equal to the one it replaces
 * leaves everything that read it alone — which is what keeps an edit local. Retyping a helper's body
 * changes that module's classes; it does not change what the module declares, so nothing that
 * imports it is looked at again.
 *
 * <p>That rests on the answers being values, and two of them carry it. {@link Front.Layout} is what
 * stops an edit to any source from reaching the whole workspace: every parse feeds it, and it comes
 * out the same. {@link Names.Declarations} is what stops an edit at the module boundary: an importer
 * builds against what a module declares, not against its bodies. Both are maps of records, and
 * {@code IncrementalCompilationTest} pins both.
 *
 * <p>A module's classes carry it too. Each is a {@link souther.compiler.jvm.ClassFileImage}, which
 * is what its bytes say, so a module regenerated to what it already was leaves the examples that
 * load it alone. What that does not reach is an example of one module and an edit to another it
 * merely imports: the classes it is run against are the ones its module reaches, so they change
 * when any of those does. Narrowing that to the classes an example actually loads is per-definition
 * work and is not here.
 *
 * <p>Two rules run through the rest of them, and an answer can break either one.
 *
 * <p>A computed node is a value. What {@code equals} says is what stops work, so such an answer says
 * what it means and not where it came from; one that never equals the answer it replaces leaves
 * nothing downstream of it ever kept, while every test of what the compiler says stays green. That
 * rules out a kind of thing and not a missing method: an object that reads this store when it is
 * asked — a registry, a scope over one, a loader — is the same as another when the store is, which
 * is where it came from. Those are built inside a {@code compute} and used there, which is also what
 * makes their reads land on the question being answered. {@link Names#derivedSymbols} is one, handed
 * out and not kept.
 *
 * <p>A supplied node is whatever was supplied. An {@link Input} is not computed and its answer is
 * what somebody handed in, so what its equality decides is not whether a compile came to the same
 * thing — it is whether the outside changed. A way of running something may be handed in that way
 * and there is no compute to build it inside; what it costs is that a new one reads as a change,
 * which is a conservative answer about the outside rather than a wrong answer about a compile.
 *
 * <p>{@code EverythingAnAnswerHoldsMeansSomethingTest} is what says which answers still break the
 * first rule, and {@code EveryAnswerThisCompilerDeclaresIsSettledTest} what says which of the two a
 * question is read under.
 *
 * <p>An edge is what its consumer means. A collection gathered per module is an index, and a
 * question asked per definition depends on the entries it reaches rather than on the index. Read
 * whole, an index hands the finer question the coarser one's identity: an edit anywhere in the
 * module — or in a module it imports — arrives as an edit to every definition in it, and nothing a
 * test of what the compiler answers reads is any different. Keeping the index is fine, and so is
 * reading one to answer a question about a single entry — {@link Bodies.Stated} does exactly that.
 * What a per-definition question may not do is take the index as its own dependency.
 *
 * <p>{@code EveryIndexAQuestionAboutOneDefinitionReadsIsCutTest} is what says which edges are here
 * and what each of them is. It reads them off this graph rather than off the sources that built it,
 * and holds each to being one of the two things a sound one is: a projection of the index, or an
 * answer the index leaves alone when a definition it says nothing about is edited.
 *
 * <p>Which does not mean every producer has to be split. What the consumer reads has to stop where
 * its meaning stops, and a key between the two is where that happens: the broad answer is
 * recomputed as often as its own inputs move, and the cut is what the consumer depends on.
 * {@link Names.Meanings} is what a module's names mean, cut from the whole assembly they are read
 * off — so declaring a behavior, which adds a value name, stops there. {@link Bodies.CalleeSigsForBody}
 * is the signatures one body names, cut from its module's index of everything callable in it.
 * {@link Bodies.ContractsForBody} is a body's contracts asked entry by entry.
 *
 * <p>A cut is one way to stop an index short of a reader. The other is to hand the reader the
 * questions rather than the table, so that the index is asked for when it is read and not when it
 * is built — which is what {@link souther.compiler.check.Registry} does for a module's declarations
 * and {@link souther.compiler.check.Denoting} for what its names mean. It answers what a cut cannot
 * here: which of a module's meanings a body needs is a question about what a body's scope is, and
 * nothing has to decide it, because a body that reads none of them depends on none of them and the
 * one report that reads every name in sight depends on every name in sight. That is issue #835,
 * and {@code IncrementalCompilationTest} holds both halves.
 *
 * <p>Not everything a store holds is an answer. What runs its programs is one such thing, and so is
 * what a reading of a declaration borrows from ({@link #readings()}): the reading of a declaration
 * that one question made is handed to the next question that would have made it, for as long as the
 * revision it was made under is the current one. Neither is compared and neither decides what is
 * recomputed — that is settled by the memos, before either is asked anything.
 *
 * <p>One store is one workspace over time, not one compile. It is not thread-safe and does not need
 * to be: the work inside a compile is a graph walk, not a set of independent jobs.
 */
public final class Db implements StoreWork {

    /**
     * What asking a key came to: its answer, and the revision the answer last came out different
     * at, which is what checking a kept answer that read the key compares.
     *
     * <p>Two things and not one, because what is kept and what was answered once are different
     * facts. A {@link Memo} is kept and is what the next asker gets; an {@link Unkept} answer is
     * this ask's alone.
     */
    private sealed interface Known permits Memo, Unkept {

        Answer<?> answer();

        long changedAt();
    }

    /**
     * What is kept about one key.
     *
     * @param filed the key as the store filed it, which is the instance a read of it is recorded as
     *              and a memo replacing this one keeps. A table compares an instance it holds by
     *              identity and a new one field by field, and asking builds a new one each time.
     *              Equality still decides: the instance only spares a second comparison
     * @param answer the answer as of {@code verifiedAt}
     * @param verifiedAt the revision this answer was last known to be current at
     * @param changedAt the revision the answer last came out different at
     * @param reads what answering it read, in the order it read them
     */
    private record Memo(Filed filed, Answer<?> answer, long verifiedAt, long changedAt,
                        Set<Filed> reads) implements Known {

        Memo verifiedAt(long revision) {
            return new Memo(filed, answer, revision, changedAt, reads);
        }
    }

    /**
     * An answer this store does not keep — one reached through a cycle — which changed now.
     *
     * <p>Now and not when what is kept for the key last changed. What is kept is an answer from
     * before this one was worked out, and a kept answer that read the key, checked against that,
     * would be found to still hold and be handed out though the key no longer answers what it read.
     */
    private record Unkept(Answer<?> answer, long changedAt) implements Known {}

    /**
     * A key as this store holds it: the key, and a hash that tells apart the questions asked about
     * one thing.
     *
     * <p>A key's own hash is its record's, which is made of its components and not of which
     * question it is. Every question asked about one declaration carries the same address and
     * nothing else, so all of them hash alike, and a table holding a few dozen of them for each
     * declaration puts each declaration's questions in one bucket and compares them one by one.
     * The name of the question goes into the hash here. A name and not the class itself, whose
     * hash would change from run to run and take the order these tables are walked in with it.
     */
    record Filed(Key<?> key, int hash) {

        static Filed of(Key<?> key) {
            return new Filed(key, 31 * key.getClass().getName().hashCode() + key.hashCode());
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Filed filed && hash == filed.hash && key.equals(filed.key);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    /** Bumped by every input that is given a value it did not already have. */
    private long revision;

    /**
     * Which world the answers in hand are of. What it counts is not how much has been asked but
     * how often the outside changed, so two questions answered at one revision were answered of
     * one world — which is what {@link #readings()} lends work across and nothing else here needs.
     */
    long revision() {
        return revision;
    }

    /**
     * What a reading of a declaration borrows from, for this store.
     *
     * <p>Beside the memos, as what runs the programs is, and for the same reason: it is not a value
     * and this store never compares it. What it holds is work that has been done — the reading of a
     * declaration that a question of this store already made — and handing that to the next reader
     * is not an answer being kept. Which questions are recomputed is settled by the memos and by
     * them alone, before this is asked anything.
     *
     * <p>One per store, made when it is first asked for, because sharing among readers is the whole
     * of what it does and two of them would share nothing.
     */
    public DeclarationReadings readings() {
        if (readings == null) {
            readings = new LentReadings(new DeclarationReadings() {

                @Override
                public StringMachineAnswers of(TypeKey declaration) {
                    return machinesOf(declaration);
                }

                @Override
                public TypeSymbol.AtModule ownerOf(TypeSymbol.AtModule declaration) {
                    Answer<Shapes.ReadAs> owner = ask(new Shapes.ReadingOwnerOf(declaration.key()));
                    return owner.present() && owner.value()
                            instanceof Shapes.ReadAs.TheNameBeneath(TypeSymbol.AtModule beneath)
                            ? beneath : declaration;
                }
            }, this::revision, this);
        }
        return readings;
    }

    private DeclarationReadings readings;

    /**
     * Where this store's modules' rules are read from.
     *
     * <p>Kept here because it is this compilation's, and made from what this compilation answers:
     * a module's scope is read off the store when it is asked for, and the clauses are read from
     * the one place a declaration's are answered. Nothing about a source is taken from whoever asks
     * for one, so no reader can bring parts of its own and have them read as the compilation's.
     */
    RuleReadingSource ruleReadingFor(String module) {
        if (sources == null) {
            sources = new TheCompilationsSources(this::scopeOf,
                    named -> ask(new Shapes.ClausesExpandedFor(named)).value(),
                    Shapes.declarationAccess(this),
                    Shapes.declarationNewtypes(this),
                    Shapes.fieldBindings(this),
                    Shapes.clauseLocations(this));
        }
        return sources.of(module);
    }

    private TheCompilationsSources sources;

    /** The scope {@code module}'s names resolve in, or null where this compilation resolves no such
     *  module. Asked once: what it answers is assembled where it is asked for. */
    private Symbols scopeOf(String module) {
        Answer<ResolvedSymbols> scope = Names.resolvedSymbols(this, module);
        return scope.present() ? scope.value() : null;
    }


    /** What this store answers about {@code declaration}'s string machines, for a reading to
     *  borrow — nothing to borrow, where it has no answer for the declaration at all. Either way
     *  the reading keeps what it builds: that is what its own counterfactual is handed. */
    private StringMachineAnswers machinesOf(TypeKey declaration) {
        Answer<StringFacts> facts = ask(new Machines.OfDeclaration(declaration));
        return facts.present()
                ? StringMachineAnswers.borrowing(facts.value(), readings().revision())
                : StringMachineAnswers.unborrowed(readings().revision());
    }

    private final Map<Filed, Memo> memos = new HashMap<>();
    /** How much {@link #dropWhatNothingAsks} last left, and the revision this had grown by half of
     *  it at, or nought where it has not. */
    private int keptWhenDropped;
    private long halfGrownAt;
    /**
     * Whether whoever set this walk going has since stopped wanting the answer. Asked where a
     * question is about to be answered and nowhere else, so a walk stops between two questions and
     * never inside one.
     *
     * <p>Being asked to stop is not an input changing. The answers already reached are answers of
     * this revision and stay: nothing can move an input while a walk is running, because the walk is
     * what the one thread holding this store is doing. Only the key that never returned a value is
     * left without a memo, which is what {@link #ask} does with a throw either way.
     */
    private Abandonment abandonment = Abandonment.NEVER;
    /** Who is told which question is being worked out. */
    private Answering told = Answering.UNTOLD;
    /** The keys being answered right now, outermost first — the chain a cycle is found on. */
    private final Set<Key<?>> inProgress = new LinkedHashSet<>();
    /** The reads of each in-progress key, innermost frame last. */
    private final Deque<Set<Filed>> frames = new ArrayDeque<>();
    /**
     * Keys whose current answer was reached through a cycle. A cyclic answer depends on where the
     * cycle was entered, so keeping it would make one caller's answer depend on whether another
     * asked first; the whole chain in flight is discarded, not only the part inside the cycle,
     * because an answer built from a cyclic one is as entry-dependent as the cyclic one.
     *
     * <p>That is more than the cycle, and it costs: while one exists, every key that reached it is
     * recomputed on every ask. It is affordable because nothing in a compile is supposed to get
     * here — modules that name each other are found by {@link Names.Cycles} and stopped before any
     * question is asked that would answer itself.
     */
    private final Set<Key<?>> throughCycle = new HashSet<>();
    /** Every key that has ever reported something, in the order it first did — the order reports
     * are read back in. */
    private final List<Key<?>> spoke = new ArrayList<>();
    private final Set<Key<?>> hasSpoken = new LinkedHashSet<>();

    /**
     * What runs this compilation's programs, for the questions the language can only answer by
     * running one.
     *
     * <p>Beside the memos and not in them. An answer is a value — this store stops work by
     * comparing one with the one it replaces, and everything under an answer has to mean something
     * by {@code equals} for that to hold. What runs a program is not a value and has no business
     * being compared: it is a term of the compilation, set where the compilation is set up, and it
     * is the same one for as long as the store lives.
     */
    private souther.compiler.execute.ProgramExecution execution;

    /**
     * Names what runs this compilation's programs, and it may be named once.
     *
     * <p>Set once because nothing here would notice it changing. What a key read to run a program
     * is not a read this store recorded — the runner is beside the memos, not in them — so an
     * answer worked out under one runner is not invalidated by a second being named, and the store
     * would go on handing out the first one's answers for as long as they stood. What is held here
     * is that there is never a second one; naming it before anything is asked is the caller's to
     * get right, and a compilation does it where it is set up.
     *
     * @throws IllegalStateException where one has already been named
     */
    public Db running(souther.compiler.execute.ProgramExecution execution) {
        if (execution == null) {
            throw new IllegalArgumentException("a compilation runs its programs with something");
        }
        if (this.execution != null) {
            throw new IllegalStateException("this store already has something that runs its"
                    + " programs, and answers have been worked out with it");
        }
        this.execution = execution;
        return this;
    }

    /**
     * What runs this compilation's programs.
     *
     * <p>Raises where nothing was named. A store built by hand and asked a question that has to run
     * the program is a caller that set up half a compilation; saying so here names what is missing,
     * where the alternative is a null reference thrown from inside whatever was about to run.
     */
    public souther.compiler.execute.ProgramExecution execution() {
        if (execution == null) {
            throw new IllegalStateException("nothing was named to run this compilation's programs");
        }
        return execution;
    }

    /**
     * The figures this compilation's budgets are held to, in force for every question it answers.
     *
     * <p>Beside the memos and not in them, as {@link #execution} is: no answer records reading a
     * figure, so a figure changed would leave every answer worked out under the old one standing.
     * So they are said before anything is asked, and are the same for as long as the store lives.
     */
    private Allowances allowances = Allowances.DECLARED;

    /** Whether some question has been asked of this store, after which its figures are what its
     *  answers were worked out under. */
    private boolean asked;

    /**
     * Holds this compilation's budgets to {@code allowances}, before anything is asked of it.
     *
     * @throws IllegalStateException where something has been asked already
     */
    public Db allowing(Allowances allowances) {
        if (allowances == null) {
            throw new IllegalArgumentException("a compilation holds its budgets to some figures");
        }
        if (asked && !allowances.equals(this.allowances)) {
            throw new IllegalStateException("this store has answered questions under "
                    + this.allowances + ", and would keep those answers under " + allowances);
        }
        this.allowances = allowances;
        return this;
    }

    /** The figures this compilation's budgets are held to. */
    public Allowances allowances() {
        return allowances;
    }

    /**
     * Gives an input its value. An input set to what it already held changes nothing, so a caller
     * may hand over a whole workspace on every keystroke. Returns this store, so a compilation can
     * be set up in one expression.
     */
    public <T> Db set(Input<T> key, T value) {
        Answer<T> now = Answer.of(value);
        Filed given = Filed.of(key);
        Memo known = memos.get(given);
        if (known != null && known.answer().equals(now)) {
            return this;
        }
        revision++;
        Filed filed = known != null ? known.filed() : given;
        memos.put(filed, new Memo(filed, now, revision, revision, Set.of()));
        return this;
    }

    /**
     * Drops everything kept about sources and modules that are no longer part of this compilation.
     *
     * <p>A store lives as long as the workspace does, so what it keeps about a module it will never
     * be asked about again is held for nothing. Dropping an answer is always safe: the next question
     * that wants it computes it.
     *
     * <p>Two sets, because neither says the other. A source that stays may stop declaring the module
     * it did, and a module may stay when a source that declared it goes, another declaring it too.
     */
    public void forget(Set<SourceId> sources, Set<String> modules) {
        if (sources.isEmpty() && modules.isEmpty()) {
            return;   // most edits: nothing to look through the store for
        }
        sources.forEach(gone -> set(new Front.Text(gone), null));
        drop(filed -> (filed.key().sourceId() != null && sources.contains(filed.key().sourceId()))
                || (filed.key().module() != null && modules.contains(filed.key().module())));
    }

    /**
     * Drops the answers nothing asks for any more, once this store has grown to twice what it held
     * when it last did.
     *
     * <p>A question names what it is about — a behavior, a value, an import — and an edit that
     * renames that leaves the old question with nobody to ask it. Nothing says so when it happens,
     * and an answer the last walk did not reach may be one the next walk wants, the last having been
     * stopped part way. So what is dropped is what no walk has reached over the second half of that
     * growth, however many edits it took.
     *
     * <p>The second half and not all of it. What an edit in that stretch left behind is kept until
     * the next time, and is counted in what the next growth is measured from: over all of it that
     * would be as much as was held before, and each time would start from more than the last. Over
     * half, what is held stays within four times what is being asked.
     */
    public void dropWhatNothingAsks() {
        int holds = memos.size();
        if (keptWhenDropped == 0) {
            keptWhenDropped = holds;
        } else if (halfGrownAt == 0) {
            halfGrownAt = holds > keptWhenDropped + keptWhenDropped / 2 ? revision : 0;
        } else if (holds > 2 * keptWhenDropped) {
            long since = halfGrownAt;
            drop(filed -> !(filed.key() instanceof Input) && memos.get(filed).verifiedAt() < since);
            keptWhenDropped = memos.size();
            halfGrownAt = 0;
        }
    }

    private void drop(Predicate<Filed> gone) {
        if (memos.keySet().removeIf(gone)) {
            hasSpoken.removeIf(key -> !isComputed(key));
            spoke.removeIf(key -> !isComputed(key));
        }
    }

    /**
     * Says what makes a walk of this store stop short: while {@code asked} answers true, the next
     * question that has to be answered raises {@link Abandoned} instead.
     *
     * <p>What is left behind is what was answered. A key whose computation was cut through leaves no
     * memo — it never returned a value — while every key that answered inside it keeps one, because
     * an answer of this revision is an answer of this revision however the walk that wanted it
     * ended. The next walk pays for what this one did not finish and for nothing else.
     */
    public void abandonWhen(Abandonment abandonment) {
        this.abandonment = abandonment;
    }

    /** Says who is told which question this store is working out ({@link Answering}). */
    public void tell(Answering told) {
        this.told = told;
    }

    /**
     * Does the part of the question in flight that is about {@code behavior} of {@code module},
     * and tells whoever listens that it is that part being worked out.
     *
     * <p>For a question about a module that goes through its behaviors in turn: the working out
     * is the module's question's, and which behavior it is on is what someone waiting is told.
     * Nothing is kept or recorded for it — what the work reads is read by the question in flight.
     */
    public <T> T onOneBehavior(String module, String behavior, Supplier<T> work) {
        told.startedOn(module, behavior);
        try {
            return work.get();
        } finally {
            told.finishedOn(module, behavior);
        }
    }

    /** Answers {@code key}, computing it if nothing kept from before still holds. */
    @SuppressWarnings("unchecked")
    public <T> Answer<T> ask(Key<T> key) {
        asked = true;
        Filed filed = Filed.of(key);
        return (Answer<T>) (allowances.inForce() ? answer(filed)
                : allowances.over(() -> answer(filed))).answer();
    }

    /**
     * What is known about {@code asked} now, its answer worked out where nothing kept still holds,
     * and the read recorded for the question in flight. All of it and not only the answer, because
     * checking a kept answer reads when each dependency last changed.
     */
    private Known answer(Filed asked) {
        Key<?> key = asked.key();
        Memo memo = memos.get(asked);
        Filed filed = memo != null ? memo.filed() : asked;
        recordRead(filed);
        if (memo != null && memo.verifiedAt() == revision) {
            return memo;
        }
        if (inProgress.contains(key)) {
            // Everything in flight has now seen an answer that depends on where it was entered.
            throughCycle.addAll(inProgress);
            return new Unkept(key.onCycle(List.copyOf(inProgress)), revision);
        }
        // Before either of the two things that cost anything, and after the one that does not. An
        // answer already verified at this revision is a lookup and a return; checking what is left
        // is a walk of everything the answer read, and working one out is a walk of whatever it
        // reaches. A store told to stop while it is re-verifying a graph nothing moved is a store
        // being asked its cheapest question over and over, and that is the question an edit asks.
        abandonment.stopIfAsked();
        if (memo != null && stillHolds(memo)) {
            Memo verified = memo.verifiedAt(revision);
            memos.put(filed, verified);
            return verified;
        }
        inProgress.add(key);
        frames.push(new LinkedHashSet<>());
        Answer<?> answer;
        Set<Filed> read;
        // This key leaves nothing of itself behind, whether it answered or threw: not its frame, not
        // its place in the chain, not a cycle mark. A compile error is a value, so a throw is an
        // internal fault, and a store kept across edits would otherwise never keep this key again.
        //
        // What a dependency answered before the throw is kept, and should be: a query is a function
        // of its inputs, so an answer that was reached is as good as any other. Only the key that
        // failed is unfinished.
        boolean reachedThroughCycle = false;
        told.started(key);
        try {
            answer = key.compute(this);
        } catch (RuntimeException failed) {
            throw thrownThrough(failed, key);
        } catch (GeneratedClassDefect failed) {
            throw thrownThrough(failed, key);
        } finally {
            told.finished(key);
            // In the order they were read, so a caller walking the graph for reports meets them in
            // the order the work happened. An unordered copy here makes the first error a module
            // reports depend on hash order.
            read = Ordered.set(frames.pop());
            inProgress.remove(key);
            reachedThroughCycle = throughCycle.remove(key);
        }
        Known known;
        if (reachedThroughCycle) {
            known = new Unkept(answer, revision);
        } else {
            long changedAt = memo != null && memo.answer().equals(answer)
                    ? memo.changedAt() : revision;
            Memo kept = new Memo(filed, answer, revision, changedAt, read);
            memos.put(filed, kept);
            known = kept;
        }
        if (!answer.reports().isEmpty() && hasSpoken.add(key)) {
            spoke.add(key);
        }
        return known;
    }

    /**
     * Whether {@code memo}'s answer can be kept: everything it read still answers what it did when
     * this answer was made. Asking each of them is what settles that, and each of those may settle
     * the same way without running anything.
     *
     * <p>Told to stop, it stops where it has got to. What it walks is a graph and what it does at
     * each step may be nothing at all — a dependency another question has already verified is a
     * lookup — so the step is this loop's, and asking is left to this loop rather than to what it
     * calls.
     */
    private boolean stillHolds(Memo memo) {
        // Verification is not a read: a key being checked is not a dependency of whoever happened to
        // ask at the moment it was checked.
        frames.push(new LinkedHashSet<>());
        try {
            for (Filed read : memo.reads()) {
                // Here, and not left to the ask below. A dependency already verified at this
                // revision is answered before that one gets as far as asking, so a walk over a graph
                // that another question has already been through would go the whole way without
                // being asked once — which is the walk this is, most of the time.
                abandonment.stopIfAsked();
                if (answer(read).changedAt() > memo.verifiedAt()) {
                    return false;
                }
            }
        } finally {
            frames.pop();
        }
        return true;
    }

    /**
     * Everything this compilation now has to report, in the order the keys first reported it.
     *
     * <p>Only questions asked since the last input changed are read. A question that was asked and
     * recomputed contributes what it says now, so a problem that was fixed is not still listed —
     * and a question that stopped being asked contributes nothing, because there is no longer
     * anything that wants to know. Deleting the last row of an {@code examples for} file is the
     * second case: nothing asks whether that file's rows hold any more, so nothing recomputes the
     * answer, and reading it would put a failure on a line that is not there.
     *
     * <p>Being asked is what {@code verifiedAt} records. Answering a key sets it, and so does finding
     * that a kept answer still holds, so every key reached since the last input change carries this
     * revision and every key that was not reached carries an older one.
     *
     * <p>"Since the last input change" is not "in the last round of asking", and the two come apart
     * if a caller asks for less than it did before without changing anything: what the wider round
     * reached still counts as reached. Every caller here asks for the whole compilation, so it does
     * not arise — but a caller that asked only about the file in front of the author would need a
     * generation of its own, separate from the input revision.
     */
    public List<Found> allReports() {
        Map<Told, Found> found = new LinkedHashMap<>();
        for (Key<?> key : spoke) {
            abandonment.stopIfAsked();
            Memo memo = memos.get(Filed.of(key));
            if (memo == null || memo.verifiedAt() != revision) {
                continue;
            }
            for (Report report : memo.answer().reports()) {
                // One problem is one diagnostic, whichever questions found it. Two of them can, and
                // legitimately: a helper is checked on its own and again in each body it is expanded
                // into, and both are looking at the same line. The first to say it is the one that
                // says it, so the order is the order the work happened in.
                Found one = new Found(key.module(), key.sourceId(), report);
                found.putIfAbsent(Told.of(one, one.claimedSourceId()), one);
            }
        }
        return new ArrayList<>(found.values());
    }

    /**
     * One thing the author is told, wherever it was found: a problem, on a file.
     *
     * <p>{@code module} is the one asked about where the problem is at no place in a source, and
     * null where it is at one. A definition is read again in each module that takes it in, and what
     * is wrong at its own line is one problem whichever of them met it.
     */
    record Told(String module, SourceId sourceId, Diagnostic.Identity problem) {

        /** What {@code found} tells, filed under {@code source}. */
        static Told of(Found found, SourceId source) {
            boolean placed = found.report().diagnostic().primary() instanceof Primary.InSource;
            return new Told(placed ? null : found.module(), source, found.report().problem());
        }
    }

    /** What {@code key} read while it was answered, empty if it has not been asked. */
    public Set<Key<?>> dependenciesOf(Key<?> key) {
        Memo memo = memos.get(Filed.of(key));
        if (memo == null) {
            return Set.of();
        }
        Set<Key<?>> read = new LinkedHashSet<>();
        memo.reads().forEach(filed -> read.add(filed.key()));
        return Collections.unmodifiableSet(read);
    }

    /** Whether {@code key}'s answer is being kept — it has been asked, and was not reached through
     * a cycle. */
    public boolean isComputed(Key<?> key) {
        return memos.containsKey(Filed.of(key));
    }

    /**
     * Every answer being kept, by the question it answers.
     *
     * <p>For the one reader that is about the store rather than about a compile: whether the answers
     * it keeps are values is a question about all of them at once, and there is no question to ask
     * that would enumerate them. Nothing in a compile reads this — a pass wanting an answer asks for
     * the one it wants.
     */
    Map<Key<?>, Answer<?>> everyAnswer() {
        Map<Key<?>, Answer<?>> out = new LinkedHashMap<>();
        memos.forEach((filed, memo) -> out.put(filed.key(), memo.answer()));
        return out;
    }

    /**
     * A report, the module it is about, and the source the key that found it names — either of which
     * may be null.
     *
     * <p>Which source the report is anchored in is read off this rather than stored beside it, so
     * there is one answer and not two that can come apart. A module named but no source is the last
     * fallback, and only a caller holding the module layout can apply it —
     * {@link Compilation#sourceIdOf} is where that answer is finished.
     *
     * <p>Where the report is said is a further question and not this one. A problem written in more
     * than one file is said in each, which the check that found it states about the regions it
     * points at ({@link souther.compiler.diag.msg.FindingRegion}) and nothing here knows;
     * {@link Compilation#publishSourceIdsOf(Found)} is what reads the two together.
     */
    public record Found(String module, SourceId sourceId, Report report) {

        /**
         * The source this report claims, before a compile decides whether it has it: the one the
         * report's primary position was read from, else the one the key asked about. Null when
         * neither says, which leaves the module's own source as the last word — a fallback only a
         * caller that knows the module layout can apply.
         *
         * <p>The position comes before the key, and that ordering is the whole of what a reader
         * needs. A key says which input was asked about; a position says where the caret sits, and
         * the line under the caret is quoted out of the file this names. Where the two disagree,
         * answering with the key's shows a reader a line they did not write — which is what a
         * question asked about a module whose rows were written in an attached {@code examples for}
         * file did.
         *
         * <p>Nothing a report carries beside its position is read here. A report used to be able to
         * name its own file, and the two sites that did read that name off a value holding it beside
         * the place — so the answer was the position's, spelled somewhere else, with nothing keeping
         * the two the same.
         *
         * <p>Anchored, not owned. What this settles is the file the report is filed under and quoted
         * from; whether the problem is also written in some other file is a question about the
         * regions it points at, and is asked of them.
         */
        public SourceId claimedSourceId() {
            return switch (report.diagnostic().primary()) {
                case Primary.InSource(DiagnosticPlace.InSource place) -> place.source();
                // Everything else is filed under the source this answer was being read for. Which is
                // a choice this makes and not something the report said: a place in a text nobody
                // named, a report about code out of sight and one about no stretch of text at all
                // have no file of their own, and a report has to be filed somewhere for anybody to
                // be shown it.
                case Primary.InAnUnnamedText _, Primary.Unavailable _, Primary.Nowhere _ -> sourceId;
            };
        }
    }

    /**
     * Does work whose result another question may be handed, and answers with what this store was
     * asked while it was done.
     *
     * <p>The reads are recorded for the question being answered, as they would be had it done the
     * work itself — it did, this once — and they are handed back so that the next question to be
     * given the result can be recorded as having read them too. Without that, work shared between
     * two questions would leave the second kept over an edit to what doing it read.
     */
    @Override
    public <T> Made<T> watching(Supplier<T> work) {
        frames.push(new LinkedHashSet<>());
        Set<Filed> read;
        T made;
        try {
            made = work.get();
        } finally {
            // The frame as it was filled and not a copy of it: nothing adds to a frame once it is
            // off the stack, and a copy would hash every read again for each question handed the
            // work — and walk them in an order of its own rather than the order they were read.
            read = Collections.unmodifiableSet(frames.pop());
        }
        read.forEach(this::recordRead);
        return new Made<>(made, () -> read.forEach(this::recordRead));
    }

    private void recordRead(Filed filed) {
        Set<Filed> frame = frames.peek();
        if (frame != null) {
            frame.add(filed);
        }
    }

    /**
     * {@code failed}, said to have been thrown through {@code key}. A compile error is an answer
     * about the source and says where itself; anything else is a fault, and the source or module
     * {@code key} is about is where it failed, unless something nearer the fault said so first.
     *
     * <p>The outermost question puts the place in lines: here the texts are the ones the walk
     * failed over, on its thread, and what reading them reads is filed under the question that
     * failed, which keeps nothing. A reading that fails, or a walk told to stop meanwhile, is not
     * dropped and does not take the fault's place: it goes beside the fault, which is thrown from
     * there as it was, its place said without lines.
     *
     * <p>Out of the walk that answers, which every question goes through: what only a failure needs
     * is kept from the size of what every answer runs.
     */
    private <F extends Throwable> F thrownThrough(F failed, Key<?> key) throws F {
        if (failed instanceof CompileException) {
            return failed;
        }
        WhereItFailed where = WhereItFailed.of(failed);
        if (key.sourceId() instanceof SourceId source) {
            where.inTheSource(source);
        } else if (key.module() instanceof String module) {
            where.inTheModule(module);
        }
        if (inProgress.size() == 1) {
            try {
                where.putInLines(new TheTextsThisCompileHolds(this));
            } catch (RuntimeException | Abandoned notPut) {
                failed.addSuppressed(notPut);
                throw failed;
            }
        }
        return failed;
    }
}
