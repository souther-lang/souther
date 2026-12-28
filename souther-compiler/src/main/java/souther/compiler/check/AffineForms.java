package souther.compiler.check;

import souther.compiler.abort.AbortKind;
import souther.compiler.abort.AbortSet;
import souther.compiler.abort.GetsPast;
import souther.compiler.types.BinOp;
import souther.compiler.core.Core;
import souther.compiler.core.IntNegation;
import souther.compiler.meaning.WhyUnread;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.semantics.WhereAnOperatorAnswers;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Reading an expression as {@code const + Σ coef·atom}, over whatever a caller counts as an atom.
 *
 * <p>One walk over one grammar. The check reads a clause this way to discharge it, and the measure
 * reads a rule this way to find the line it draws; the two ask about different atoms — the check
 * names a subject of its own, the measure names a position of a behavior's input — and they are the
 * same arithmetic over the same tree. Written twice, the second copy read fewer shapes than the
 * first, and a rule the check enforced was one the measure reported as unread.
 *
 * <p><b>The grammar and the walk belong here.</b> Which nodes compose — a literal, a negation,
 * {@code +}, {@code -}, a scalar multiply, a quotient by a constant, a binding, a construction of a
 * newtype, and an elimination standing against the introduction that wrote what it reads — is a
 * fact about the language. A caller supplies only the answers that depend on its
 * environment: what an otherwise-uncomposed value is called, what environment lies inside a binding,
 * and which source value a name denotes transparently.
 *
 * <p><b>A caller answers with a {@link Core} and never with a {@link LinearForm}.</b> That is what
 * keeps the environment's answers from becoming a second account of the arithmetic. This walk once
 * took a leaf rule that could answer a binder's reads with the form its value had — an account of
 * arithmetic standing in for an account of meaning, weaker than the environment's by exactly the
 * values the arithmetic cannot read, and inside a reduction's step the only account there was
 * (ADR-0106). {@link ValueStanding.Names#readThrough} puts back a way to reach what a name was given, and its
 * answer is an expression: a caller can say which value a name denotes and cannot say what the
 * arithmetic of it comes to, so reading that expression is this walk's and no one else's
 * (ADR-0111).
 *
 * <p>Two things are the caller's throughout, and every reading and every walk below is written over
 * them: {@code A} is what the caller calls an atom, and {@code E} is what it carries as it goes
 * inside a binding. Neither is declared here — this class holds no state — so each of
 * {@link Reading} and the walks says them for itself.
 */
public final class AffineForms {

    /**
     * A list written in the source, and the environment its elements are read in.
     *
     * @param list the list
     * @param at   where the names its elements read stand, which is where the list was reached
     *             and not always where it was asked for
     */
    public record ListWrittenOut<E>(Core.ListLit list, E at) {

        public ListWrittenOut {
            Objects.requireNonNull(list, "a list written out is a list");
        }
    }

    /**
     * The answers this walk asks its caller for: what depends on the caller's environment, and
     * nothing else.
     *
     * <p>How far a value is followed before it is read is {@link ValueStanding}'s, over the answers
     * about names this gives; what the value it ends at comes to is this walk's.
     */
    public interface Reading<A, E> extends ValueStanding.Names<E, Reading<A, E>> {

        /** The symbols the expression being read was resolved against. A call folds to a number
         *  when it computes one, which is a fact about the library, so the walk asks the caller
         *  rather than reaching for a library of its own. */
        Symbols symbols();

        /** What is asked of the declarations the expression was written against. Asked beside the
         *  symbols because what a carrier is depends on which of them is a sum, what its cases are,
         *  which enumerations list a case and what a name wraps, and those are the declarations'
         *  own answers rather than the tree they were written in. */
        DeclarationAccess declarations();

        /** {@code e} as a form, where nothing here composes one: an atom, a value read through, or
         *  null where the caller can say nothing about it. */
        LinearForm<A> leafOf(Core e, E at);

        /**
         * The same, told where the reading of what {@code e} is made of stopped — null where it
         * did not — so a caller naming the value by its binding can say why its number is none of
         * its own without reading the value again.
         */
        default LinearForm<A> leafOf(Core e, E at, Outcome.StoppedAt<A, E> inside) {
            return leafOf(e, at);
        }

        /**
         * What {@link #leafOf} comes to, with the stop it comes to where the caller has a rule
         * for {@code e} and its reading stopped: the answer and the reason are one value, so a
         * reader that has the answer has the reason and asks nothing later of anything else.
         *
         * <p>A reading with a stop to give overrides this. The default knows only a form or none.
         */
        default Leaf<A, E> leaf(Core e, E at, Outcome.StoppedAt<A, E> inside) {
            LinearForm<A> form = leafOf(e, at, inside);
            return form == null ? new Leaf.None<>() : new Leaf.Form<>(form);
        }

        @Override
        default Reading<A, E> oneAtATime() {
            return new OneAtATime<>(this);
        }

        /**
         * The form of the values it was given the environment takes the call {@code node} as —
         * what the case of an operation's definition a reading is on answers — or null where it
         * takes it as none. The call is then that arithmetic over what it was given, as an
         * operation the library says answers a form of its arguments is.
         */
        default LinearForm<Core> takenAsAForm(Core node, E at) {
            return null;
        }

        /**
         * The product of two forms each with an atom in it, which the arithmetic composes none of,
         * where what the caller's atoms are makes it one — or null where they do not, and the
         * product is the operation no form says.
         *
         * <p>Asked only after the arithmetic's own rule has refused, of the two forms it read: a
         * product with a constant on either side is the arithmetic's, and a caller never says it
         * again. {@code operation} is the multiplication the forms are the factors of; where this
         * answers a form the walk tells it {@link #composed} like any other operation.
         */
        default LinearForm<A> productOf(Core.Binary operation, LinearForm<A> left,
                                        LinearForm<A> right) {
            return null;
        }

        /**
         * That the walk composed {@code operation} — a sum, a difference, a product or a negation
         * an operator writes — into {@code form}, for a caller that reads where each operator a
         * value is worked out through answers ({@link WhereAnOperatorAnswers}). What the walk
         * composes is not changed by it.
         *
         * <p>Told of each operator and not only of the whole: {@code (a + b) - b} comes to
         * {@code a}, and a run stops at {@code a + b} all the same.
         */
        default void composed(Core operation, LinearForm<A> form) {
        }

        /**
         * {@code read}, the walk reading {@code value}, the value {@code name} was given, in
         * {@code at}. A reader that tells of the operations composed ({@link #composed}) learns
         * from it which of them a run works out to give the name its value, and so what an
         * operation over the name is worked out after. A reader that has read that value in that
         * environment already, as this reading would, may answer with what it came to then.
         */
        default Outcome<A, E> readingTheValueOf(BindingId name, Core value, E at,
                                                Supplier<Outcome<A, E>> read) {
            return read.get();
        }

        /**
         * The same, with the forms of the operands the operation was composed from, in the order
         * they are written. A reader that wants only the operation is told through
         * {@link #composed(Core, LinearForm)}.
         */
        default void composed(Core operation, LinearForm<A> form, List<LinearForm<A>> operands) {
            composed(operation, form);
        }

        /**
         * That the walk composed {@code operation}, a product, into {@code form}, which this
         * reading made of it ({@link #productOf}) from the forms of the operands. Told in place of
         * {@link #composed} and not beside it, for the one operation the arithmetic composed none
         * of. A reader with nothing to say of that one apart from the others leaves it as it is.
         */
        default void composedAsAProduct(Core operation, LinearForm<A> form,
                                        List<LinearForm<A>> operands) {
            composed(operation, form, operands);
        }

        /**
         * That the walk read {@code node} as a form without telling of every operation a run
         * works out for it: a library call it took as arithmetic over its arguments, a
         * construction or a projection it read through, a quotient whose operands may not have
         * room for it, a value read through several members that agree on a form and not on the
         * operations that make it. A run may stop at such a node, and no {@link #composed} says
         * where.
         *
         * <p>A caller that asks whether the operations it was told of are all a run works out
         * asks it of this: no call, and they are. A call is not an operation that stops, and
         * says only that the walk does not know.
         */
        default void unobserved(Core node) {
        }

        /** The same, of {@code node} read in {@code at}, for a reader that asks the node's owner
         *  where working it out ends a run. */
        default void unobserved(Core node, E at) {
            unobserved(node);
        }

        /**
         * That the walk read {@code e} as the number it folds to, the same on every run, or a
         * carrier writes it as, and went no further into it. Either says what the number is
         * ({@link FoldedValue}, {@link Carrier#literalOf}), following a name to the value it
         * stands as; what working it out runs on the way there, a value bound and never read
         * included, neither tells. A reader that does not ask is told nothing.
         */
        default void folded(Core e, E at) {
        }

        /**
         * That the walk read {@code call}, an operation of the library, as {@code form}, the
         * arithmetic over its arguments the library says it answers, and that a run stops at it
         * where {@code where} says: it ends one only where its answer is past the ends of its
         * type, or the library says no more than that it may end one. A reader that does not ask
         * where is told it was {@link #unobserved} wherever it may end one.
         */
        default void answeredByTheLibrary(Core call, LinearForm<A> form,
                                          WhereAnOperatorAnswers where) {
            if (!(where instanceof WhereAnOperatorAnswers.Everywhere)) {
                unobserved(call);
            }
        }

        /**
         * That the walk read the body of {@code binding} without reading the name it binds on the
         * way it took, though a run works the bound value out first, and working it out may end a
         * run: on that way the value is read nowhere else. One the body read is read where the
         * name is, by whatever reads that.
         *
         * <p>Told as a node read without telling of every operation, unless the reading reads the
         * value and tells of what it works out.
         */
        default void bound(Core.LetIn binding, E at) {
            unobserved(binding);
        }

        /**
         * Whether this reading reads where a run may end beside the value it reads: at the value
         * bound before a body that did not read it ({@link #bound}), at the parts of a
         * construction worked out beside the field read off it ({@link #unobserved} of the
         * field), and at what reaching a list written out works out beside its elements
         * ({@link #listWrittenOutBy}). A reading that does not reads the value as a run that got
         * there has it, and those are nothing to it.
         *
         * <p>Only that: the operations the value is composed of are told to every reading
         * ({@link #composed}, {@link #constructed}, {@link #answeredByTheLibrary}), whatever this
         * says, since they are the value.
         *
         * <p>Whether a run gets past such a part is the analysis of the behaviors called under it
         * ({@link ARowsRun}), so the walk works it out for a reading that reads it and for no
         * other ({@link #mayEndARunBeside}). A reading of the value alone, the one a type is
         * checked with among them, is not to wait on that analysis for an answer it does nothing
         * with.
         */
        default boolean isToldOfTheRun() {
            return false;
        }

        /**
         * That the walk read {@code construct}, a newtype's construction, as {@code value}, the
         * form of the number it wraps. Making it checks the clauses of the type, which stops a run
         * where the number is not one they leave.
         *
         * <p>A reader that tells where each operation is worked out says here where the
         * construction is, when the clauses leave a run of numbers and nothing else; one that does
         * not know takes it as a node read without telling of every operation it works out.
         */
        default void constructed(Core.Construct construct, TypeView type, LinearForm<A> value,
                                 E at) {
            unobserved(construct, at);
        }

        /**
         * Whether a call that adds up the numbers of a list written out is read as the sum of
         * those numbers, and told as the one operation it is ({@link #totalled}). A reading that
         * does not tell where each operation of a form is worked out has no use for it, and
         * leaves such a call to be read as no form.
         */
        default boolean readsATotalOfWhatIsWrittenOut() {
            return false;
        }

        /**
         * The list written in the source that {@code container} stands at, with where its
         * elements are read, or empty where it stands at any other container.
         *
         * <p>A reader that follows names and the helpers whose body answers a list says so for a
         * list reached that way; one that does not takes only a list written at the place. Where
         * a value stands says nothing of what a run works out to get there, so this is asked
         * through {@link AffineForms#listWrittenOutBy}, which does.
         */
        default Optional<ListWrittenOut<E>> listItStandsAt(Core container, E at) {
            return Core.withoutStanding(container) instanceof Core.ListLit list
                    ? Optional.of(new ListWrittenOut<>(list, at)) : Optional.empty();
        }

        /**
         * That the walk read {@code call}, which adds up the numbers of a list written out, as
         * {@code total}, those numbers added, whose {@code elements} are worked out before it.
         *
         * <p>A run stops at such a call only where the total is no {@code Int}
         * ({@link GetsPast.WhereTheTotalFits}): the library adds the numbers up exactly and holds
         * only the last to the type, so no partial sum is an operation a run stops at, as it is
         * of the sum written out. Told as that one operation, a reader that asks where each
         * operation is worked out is told no more and no fewer than the call works out.
         */
        default void totalled(Core call, LinearForm<A> total, List<Core> elements) {
            unobserved(call);
        }

        /**
         * That the walk read {@code call}, the length of a list written out, as the number of its
         * elements, which the list's shape says whatever the elements are. The call works out
         * nothing of its own, but the list is built before it is counted, so the {@code elements}
         * are worked out and a reader that asks where each operation is worked out is told what
         * building them does.
         */
        default void counted(Core call, List<Core> elements, E at) {
            unobserved(call);
        }

        /**
         * Whether making {@code construct} ends no run: no clause is checked when it is made. A
         * reader that does not know says it may.
         */
        default boolean makingEndsNoRun(Core.Construct construct) {
            return false;
        }

        /**
         * Whether making {@code construct} ends no run, given {@code wrapped}, the value its one
         * field is given followed as far as it goes, or null where it has no one field. A clause
         * checked when it is made ends none where the value written satisfies it, which is a
         * property of the written value and of nothing a run does. A reader that does not know
         * says what {@link #makingEndsNoRun} does.
         */
        default boolean makingEndsNoRunOver(Core.Construct construct, Core wrapped) {
            return makingEndsNoRun(construct);
        }

        /**
         * Whether a field access is a newtype's value read off something that is not a place.
         *
         * <p>What it wraps is what it is, so such a read is the target itself. Whether the target is
         * a place is asked of what it denotes and not of how it is spelled: a name given a computed
         * value is no more a place than the call it was given, and asked by the spelling it came out
         * one — so a guard over the name settled nothing about a construction over the value.
         *
         * <p><b>The second proof a projection has, and asked second.</b> Where the value read from
         * was written down, this walk takes the field off the construction that gave it and never
         * asks here. What is left for this is a projection with no construction in sight — a name a
         * call was given — which is a different piece of evidence and not a weaker copy of the
         * first. Asked first, it would answer a projection the grammar reads, and the grammar's
         * rule could be taken away without anything saying so.
         */
        boolean readsThrough(Core.FieldAccess fa, E at);
    }

    /**
     * Whether two readings came to the same form.
     *
     * <p>On the numbers and not on the records' own equality. A form is a constant and a coefficient
     * apiece, and {@code 0.10} and {@code 0.1} are one number — two readings differing in nothing
     * but a scale are not two answers, and compared by {@code equals} they would be.
     *
     * <p><b>Equal and never near.</b> What this decides is whether several values state one thing,
     * which is either so or not: a rule that answered with whatever two forms have in common would
     * be reading a weaker rule than the model states and reporting it as the model's. So there is no
     * order here for a caller to relax into, and a form that is not this one is no answer at all.
     */
    public static <A> boolean sameForm(LinearForm<A> a, LinearForm<A> b) {
        if (a.constant().compareTo(b.constant()) != 0
                || !a.coefs().keySet().equals(b.coefs().keySet())) {
            return false;
        }
        return a.coefs().entrySet().stream()
                .allMatch(one -> one.getValue().compareTo(b.coefs().get(one.getKey())) == 0);
    }

    /**
     * {@code raw} as an affine form, or null where this composes none and the caller's leaf rule
     * names nothing either.
     *
     * <p>A node this has a rule for and cannot compose is read as a leaf as well. Reading the
     * structure of a value and naming the value are two questions: a variable product is outside the
     * fragment, and it is still one value, so what a rule states of it is still about the thing the
     * clause reads. Answering the first question with {@code null} and never asking the second is
     * what made {@code a * b} name nothing where it is written and something where it is bound —
     * which is a name changing what can be said of an expression.
     */
    public static <A, E> LinearForm<A> of(Core raw, E at, Reading<A, E> reading) {
        return outcome(raw, at, reading) instanceof Outcome.Composed<A, E> composed
                ? composed.form() : null;
    }

    /**
     * What reading {@code raw} as a form came to, which is a form or the node that stopped it.
     *
     * <p>The node, because this walk is the only thing that knows. It met the expression that has no
     * rule here and gave up there; a reader handed nothing back had to work out afterwards what the
     * difficulty had been, and the only material it had was the shape of the whole side — so a rule
     * over an operation this reads perfectly well was blamed for a form it could not read beside it.
     *
     * <p>The deepest one, and the first met where a form has two parts. What a reader is sent to fix
     * is the expression nothing composed, and naming the sum above it names an expression that would
     * compose the moment its part did.
     */
    public static <A, E> Outcome<A, E> outcome(Core raw, E at, Reading<A, E> reading) {
        return of(raw, at, reading, new Walk<>());
    }

    /**
     * The same, with what each name came to folded held in {@code folds}, which the caller keeps
     * for every walk of readings that fold the names alike: a reading that reads parts of what it
     * reads apart, each by a walk of its own, folds each name once and not once for each walk.
     */
    public static <A, E> Outcome<A, E> outcome(Core raw, E at, Reading<A, E> reading,
                                               FoldedValue.Kept folds) {
        return of(raw, at, reading, new Walk<>(new BindingWalk.Answers<>(), folds));
    }

    /**
     * What the reading of a number read, told to whoever asks what the number was made of.
     *
     * <p>Told by the evaluations that decide the number — this walk and the fold ({@link
     * FoldedValue}) — at the moment each reads a name or a place, and not worked out again from the
     * expression afterwards. What was read is the one account of what the number was made of: an
     * expression holds parts that nothing evaluated, and a reader walking it would count them, and
     * an evaluation that goes on from a name does so past the place it was read at.
     */
    public interface Consumed<E> {

        /**
         * A name or a place, a field of something, was read at {@code expression}, in {@code at},
         * and the evaluation went on from what it stands for: what that is made of is told as it is
         * read.
         */
        void read(Core expression, E at);

        /**
         * The reading ended in a value a carrier writes, found by following the names from
         * {@code expression}. Nothing was evaluated past it, so where it was written is for the
         * reader to follow.
         */
        void written(Core expression, E at);
    }

    /** {@link #outcome(Core, Object, Reading)}, telling {@code told} where each part of the number
     *  ended in a value. */
    public static <A, E> Outcome<A, E> outcome(Core raw, E at, Reading<A, E> reading,
                                               Consumed<E> told) {
        return of(raw, at, new Noticing<>(reading, told), new Walk<>(told));
    }

    /**
     * {@code of} telling {@code told} each name and field read through it: the one environment
     * every evaluation of the number — this walk and the fold — reads names with, so that what
     * either of them reads is told and nothing else is.
     */
    private record Noticing<A, E>(Reading<A, E> of, Consumed<E> told) implements Reading<A, E> {

        @Override
        public void noticed(Core place, E at) {
            told.read(place, at);
        }

        @Override
        public Reading<A, E> oneAtATime() {
            return new Noticing<>(of.oneAtATime(), told);
        }

        @Override
        public Symbols symbols() {
            return of.symbols();
        }

        @Override
        public DeclarationAccess declarations() {
            return of.declarations();
        }

        @Override
        public LinearForm<A> leafOf(Core e, E at) {
            return of.leafOf(e, at);
        }

        @Override
        public LinearForm<A> leafOf(Core e, E at, Outcome.StoppedAt<A, E> inside) {
            return of.leafOf(e, at, inside);
        }

        @Override
        public Leaf<A, E> leaf(Core e, E at, Outcome.StoppedAt<A, E> inside) {
            return of.leaf(e, at, inside);
        }

        @Override
        public E inside(Core.LetIn li, E at) {
            return of.inside(li, at);
        }

        @Override
        public ValueStanding.ReadThrough<E> readThrough(Core.Read read, E at) {
            return of.readThrough(read, at);
        }

        @Override
        public List<ValueStanding.ReadThrough<E>> alternativesOf(Core.Read read, E at) {
            return of.alternativesOf(read, at);
        }

        @Override
        public ValueStanding.ReadThrough<E> taken(Core node, E at) {
            return of.taken(node, at);
        }

        @Override
        public Object standingOf(Core.Read read, E at) {
            return of.standingOf(read, at);
        }

        @Override
        public LinearForm<Core> takenAsAForm(Core node, E at) {
            return of.takenAsAForm(node, at);
        }

        @Override
        public LinearForm<A> productOf(Core.Binary operation, LinearForm<A> left,
                                       LinearForm<A> right) {
            return of.productOf(operation, left, right);
        }

        @Override
        public void composed(Core operation, LinearForm<A> form) {
            of.composed(operation, form);
        }

        @Override
        public Outcome<A, E> readingTheValueOf(BindingId name, Core value, E at,
                                               Supplier<Outcome<A, E>> read) {
            return of.readingTheValueOf(name, value, at, read);
        }

        @Override
        public void composed(Core operation, LinearForm<A> form, List<LinearForm<A>> operands) {
            of.composed(operation, form, operands);
        }

        @Override
        public void composedAsAProduct(Core operation, LinearForm<A> form,
                                       List<LinearForm<A>> operands) {
            of.composedAsAProduct(operation, form, operands);
        }

        @Override
        public void unobserved(Core node) {
            of.unobserved(node);
        }

        @Override
        public void unobserved(Core node, E at) {
            of.unobserved(node, at);
        }

        @Override
        public void answeredByTheLibrary(Core call, LinearForm<A> form,
                                         WhereAnOperatorAnswers where) {
            of.answeredByTheLibrary(call, form, where);
        }

        @Override
        public void folded(Core e, E at) {
            of.folded(e, at);
        }

        @Override
        public void bound(Core.LetIn binding, E at) {
            of.bound(binding, at);
        }

        @Override
        public boolean isToldOfTheRun() {
            return of.isToldOfTheRun();
        }

        @Override
        public void constructed(Core.Construct construct, TypeView type, LinearForm<A> value,
                                E at) {
            of.constructed(construct, type, value, at);
        }

        @Override
        public boolean readsATotalOfWhatIsWrittenOut() {
            return of.readsATotalOfWhatIsWrittenOut();
        }

        @Override
        public void totalled(Core call, LinearForm<A> total, List<Core> elements) {
            of.totalled(call, total, elements);
        }

        @Override
        public void counted(Core call, List<Core> elements, E at) {
            of.counted(call, elements, at);
        }

        @Override
        public Optional<ListWrittenOut<E>> listItStandsAt(Core container, E at) {
            return of.listItStandsAt(container, at);
        }

        @Override
        public boolean readsThrough(Core.FieldAccess fa, E at) {
            return of.readsThrough(fa, at);
        }
    }

    /**
     * {@link #of(Core, Object, Reading)}, holding what each name came to in {@code answered}, which
     * the caller keeps for as long as it reads with {@code reading}.
     *
     * <p>For a reading that asks itself something while it reads — the fact an operation states of
     * its arguments, what a condition compares — so that a value it is part way through reading is
     * read once and not once per question. What is held is keyed by the value and the environment
     * it is read in ({@link BindingWalk}), so an answer is taken again only for the same question.
     */
    static <A, E> LinearForm<A> of(Core raw, E at, Reading<A, E> reading,
                                   BindingWalk.Answers<Outcome<A, E>> answered,
                                   FoldedValue.Kept folds) {
        return of(raw, at, reading, new Walk<>(answered, folds))
                instanceof Outcome.Composed<A, E> composed ? composed.form() : null;
    }

    /** One walk of one expression, reading each name it meets once ({@link BindingWalk}). */
    private static final class Walk<A, E> extends BindingWalk<Outcome<A, E>> {

        /** What each name the folds met came to, kept for as long as the walk reads, beside what
         *  each name the walk read came to: a fold at each part of the expression is one fold of
         *  the names under it, not one for each part. */
        private final FoldedValue.Kept folds;

        /** Who is told where the reading ended in a value, or null where nobody asked. */
        private final Consumed<E> told;

        /** How many times the walk has read each name, so that a binding can ask whether the
         *  body it binds for read it on the way the walk took. */
        private final Map<BindingId, Integer> namesRead = new HashMap<>();

        Walk() {
            this.folds = new FoldedValue.Kept();
            this.told = null;
        }

        Walk(Consumed<E> told) {
            this.folds = new FoldedValue.Kept();
            this.told = told;
        }

        Walk(BindingWalk.Answers<Outcome<A, E>> answered, FoldedValue.Kept folds) {
            super(answered);
            this.folds = folds;
            this.told = null;
        }

        void written(Core expression, E at) {
            if (told != null) {
                told.written(expression, at);
            }
        }

        /** That the walk read {@code name}. */
        void read(BindingId name) {
            namesRead.merge(name, 1, Integer::sum);
        }

        /** How many times the walk has read {@code name} so far. */
        int timesRead(BindingId name) {
            return namesRead.getOrDefault(name, 0);
        }

    }

    /**
     * A form, or where the reading of one stopped.
     *
     * <p>Two cases and not a form that may be missing. Whether an expression is arithmetic this
     * reads is an answer about the expression; handed back as an absence it became an answer about
     * this walk, which whoever asked then had to interpret.
     */
    public sealed interface Outcome<A, E> {

        /** The arithmetic, over whatever the caller calls an atom. */
        record Composed<A, E>(LinearForm<A> form) implements Outcome<A, E> {

            public Composed {
                java.util.Objects.requireNonNull(form, "a reading that composed one has a form");
            }
        }

        /**
         * The expression the reading stopped at, what it was being read in, and why it stopped
         * there.
         *
         * <p>The environment travels with the expression, for the reason {@link ValueStanding.ReadThrough} says:
         * a value stands for a name in the environment the binding was made in, which is not always
         * the one the name was read in. A caller handed the expression alone read it again in
         * whatever it happened to hold, which is that reading being done twice and the second one
         * free to disagree — and the day the two environments come apart, silently.
         *
         * <p>And why travels with it for the same kind of reason: this walk is what decided it. A
         * caller that names a reason told from the kind of expression stopped at would be a second
         * account of the arithmetic, and one that tells a product of two unknowns from a sum whose
         * number has no representation only by guessing.
         */
        record StoppedAt<A, E>(Core node, E at, Halt<A, E> why) implements Outcome<A, E> {

            public StoppedAt {
                java.util.Objects.requireNonNull(node, "a reading that stopped stopped somewhere");
                java.util.Objects.requireNonNull(at, "and was reading it in something");
                Objects.requireNonNull(why, "and stopped for a reason");
            }

            /**
             * The stop this one comes to, through however many calls the library states the form of
             * it was reached under: the expression the reading failed to take apart, and the one
             * {@link Halt#nonAffineOperation} and {@link Halt#declinedFigure} are the reason of.
             *
             * <p>This stop's own {@link #node} is the call the reader wrote around it, which is
             * where the stop is reported and is not what an author changes: the product inside
             * {@code Decimal.round(2, HALF_UP, a * b)} is the stop, and the call around it took
             * nothing of the reason.
             */
            public StoppedAt<A, E> firstStop() {
                StoppedAt<A, E> at = this;
                while (at.why() instanceof Halt.AnArgumentStopped<A, E>(var argument)) {
                    at = argument;
                }
                return at;
            }
        }
    }

    /**
     * What a caller says of an expression nothing here composes.
     *
     * <p>A stop is a third answer beside a form and none: the caller has a rule for the
     * expression and its reading stopped, which is not the same as having no rule. The stop is at
     * the expression asked about, so that it is reported where the author wrote it.
     */
    public sealed interface Leaf<A, E> {

        /** The expression is this form: an atom, or a value read through. */
        record Form<A, E>(LinearForm<A> form) implements Leaf<A, E> {

            public Form {
                Objects.requireNonNull(form, "a leaf that is a form has one");
            }
        }

        /** The caller can say nothing of the expression. */
        record None<A, E>() implements Leaf<A, E> {}

        /** The caller has a rule for the expression, and reading by it stopped. */
        record Stopped<A, E>(Outcome.StoppedAt<A, E> stop) implements Leaf<A, E> {

            public Stopped {
                Objects.requireNonNull(stop, "a leaf that stopped stopped somewhere");
            }
        }
    }

    /**
     * Why the walk stopped at an expression, from the closed set of ways it can.
     *
     * <p>Only the first is about the expression being one this walk has no words for. The rest are
     * expressions it has a rule for, under which the parts it read do not come to one form.
     */
    public sealed interface Halt<A, E> {

        /**
         * The arithmetic no form says that this stop comes to, through however many calls the
         * library states the form of it was reached under — or empty where it is another stop.
         *
         * <p>The one place a stop is asked this, so that a reader of a stop does not decide for
         * itself how far down to look.
         */
        default Optional<NonAffineOperation> nonAffineOperation() {
            Halt<A, E> at = this;
            while (at instanceof AnArgumentStopped<A, E>(var argument)) {
                at = argument.why();
            }
            return at instanceof NotLinear<A, E>(var operation, var _)
                    ? Optional.of(operation) : Optional.empty();
        }

        /**
         * The figure of this compiler's work this stop comes to, through however many calls the
         * library states the form of it was reached under — or empty where it is another stop.
         */
        default Optional<WhyUnread> declinedFigure() {
            Halt<A, E> at = this;
            while (at instanceof AnArgumentStopped<A, E>(var argument)) {
                at = argument.why();
            }
            return at instanceof DeclinedAtAFigure<A, E>(var why) ? Optional.of(why)
                    : Optional.empty();
        }

        /**
         * Whether this stop comes to one where a run aborts ({@link NoNumberOnARun}), through
         * however many calls the library states the form of it was reached under: every run that
         * works the expression out stops there, and none gets past it.
         */
        default boolean abortsEveryRun() {
            Halt<A, E> at = this;
            while (at instanceof AnArgumentStopped<A, E>(var argument)) {
                at = argument.why();
            }
            return at instanceof NoNumberOnARun<A, E>;
        }

        /** No rule here for the expression, and the caller named it nothing. */
        record NoRule<A, E>() implements Halt<A, E> {}

        /**
         * A rule here for the expression, which the reading declined to apply for the work it
         * comes to: the figure it stopped at is {@code why}'s.
         */
        record DeclinedAtAFigure<A, E>(WhyUnread why) implements Halt<A, E> {

            public DeclinedAtAFigure {
                Objects.requireNonNull(why, "a reading declined at a figure declined at one");
                if (why.figure().isEmpty()) {
                    throw new IllegalArgumentException(
                            why + " is not a figure of this compiler's work");
                }
            }
        }

        /**
         * A product of two values neither of which is a constant, or a quotient by one that is
         * not: arithmetic, and none a form over the atoms says.
         *
         * @param over the atoms each of which, were it a constant, would make it a form
         *             ({@link Terms.Operated.NotLinear}), or none where what it was made of was
         *             not composed
         */
        record NotLinear<A, E>(NonAffineOperation operation, Set<A> over) implements Halt<A, E> {

            public NotLinear {
                over = Set.copyOf(over);
            }
        }

        /** A quotient by nought or the least whole number negated, which no run has a number
         *  for: the run aborts there. */
        record NoNumberOnARun<A, E>() implements Halt<A, E> {}

        /** A number the arithmetic worked out exactly and could not hold. */
        record NotHeld<A, E>(UnheldNumber why) implements Halt<A, E> {

            public NotHeld {
                Objects.requireNonNull(why, "a number not held is not held for a reason");
            }
        }

        /** The values the expression can stand for, every one read, came to different forms. */
        record ValuesDisagree<A, E>() implements Halt<A, E> {}

        /**
         * A part of a call did not compose — an argument of a call the library says the form of, or
         * a part the caller reads a call through; reported at the call, which is what an author
         * wrote, and stopped for what stopped the part.
         */
        record AnArgumentStopped<A, E>(Outcome.StoppedAt<A, E> argument) implements Halt<A, E> {

            public AnArgumentStopped {
                Objects.requireNonNull(argument, "an argument stopped somewhere");
            }
        }
    }

    /**
     * The same, through the names already being read through on the way here.
     *
     * <p>Four stages, in this order. What the language composes is read first; then what the whole
     * expression comes to, where every part of it is written down; then what a name denotes, which
     * the environment answers and this reads; then what the caller calls the value. The third is
     * not composition — whether a name may be read through is the environment's answer and not a
     * rule of the grammar — and it is not a leaf either, since a leaf is what is left when nothing
     * can be read. Folded into either neighbour, the boundary between what the language says and
     * what a caller says stops being one a reader can see.
     *
     * <p>The second stands where it does because what an expression comes to is a question about
     * neither. It is not the grammar's, which reads arithmetic over positions and has no position
     * here to read; and it is not the caller's, since a number every part of which is written down
     * is that number whatever the caller would name. Asked before the grammar it would answer the
     * same and re-read every written sub-expression the arms compose without it; asked after the
     * environment it would be asked of expressions a name already answered for.
     */
    private static <A, E> Outcome<A, E> of(Core raw, E at, Reading<A, E> reading,
                                           Walk<A, E> following) {
        // A value the environment takes as another is that value, read where it is.
        ValueStanding.Standing<E, Reading<A, E>> taken = ValueStanding.taken(raw, at, reading);
        if (taken != null) {
            return of(taken.value(), taken.at(), reading, following);
        }
        // A value standing as one of another enumeration is counted by that one's declaration, and
        // the number it is where it was made is no part of a form over the other.
        if (raw instanceof Core.Widen(Core made, Type as)
                && !Carrier.countedAlike(as, made.type(), reading.declarations())) {
            return new Outcome.StoppedAt<>(made, at, new Halt.NoRule<>());
        }
        Core e = Terms.asOperator(raw);
        // Where the reading stopped inside what this walk does compose, kept while the questions
        // below are still asked. A name over an expression nothing reads is still a name the caller
        // may have an atom for, and taking the stop as the answer here would put the leaf question
        // out of reach — which is a rule about what a name may stand for, not about arithmetic.
        Stop<A, E> stopped = new Stop<>();
        LinearForm<A> composed = composed(e, Core.withoutStanding(raw), at, reading, following, stopped);
        if (composed != null) {
            return new Outcome.Composed<>(composed);
        }
        // An expression this composes nothing out of is still the number it folds to, where it
        // folds to one. `String.length("1A")` is 2, and a clause about it is decided rather than
        // owed — the run-time check is not what should answer a question the compiler has already
        // computed. What is asked here is a written decimal or a whole number, which is every
        // number a fold answers that the arms above do not: a fold comes to a fraction only through
        // the operators, and each of those is arithmetic this composes.
        BigDecimal folded = foldedNumber(e, at, reading, following);
        if (folded != null) {
            return new Outcome.Composed<>(
                    LinearForm.constant(ExactRatio.of(folded)));
        }
        Outcome<A, E> denoted = read(e, at, reading, following);
        if (denoted instanceof Outcome.Composed<A, E> composedName) {
            return composedName;
        }
        // A name whose value this could not read is still a name the caller may have an atom for,
        // so the leaf question is asked either way. Where it has none, what stopped the reading is
        // what was found inside the name rather than the name — that is the expression with no rule
        // here, and the one an author would have to change.
        Leaf<A, E> leaf = reading.leaf(e, at,
                denoted instanceof Outcome.StoppedAt<A, E> inside ? inside : stopped.at);
        if (leaf instanceof Leaf.Form<A, E>(var form)) {
            return new Outcome.Composed<>(form);
        }
        // Nothing named it, so this is a stop — reported at the most particular expression that has
        // no rule here. A sum whose left term nothing reads is not what an author would change.
        if (stopped.at != null) {
            return stopped.at;
        }
        // A rule the caller has for the expression, which stopped, is the expression's own reason
        // where no argument stopped on arithmetic no form says: that is what an author would
        // change, and a figure of this compiler's work is lifted by nothing they write.
        if (leaf instanceof Leaf.Stopped<A, E>(var stop)) {
            Outcome.StoppedAt<A, E> argument = stoppedOnArithmetic(e, at, reading, following);
            return argument != null ? argument : stop;
        }
        return denoted != null ? denoted : noRule(e, at, reading, following);
    }

    /**
     * The stop at a call this has no rule for. It stays at the call, which is what an author wrote,
     * and says why an argument of it stopped where an argument stopped on arithmetic no form says:
     * the product inside {@code Decimal.round(2, HALF_UP, a * b)} is still the product, and the call
     * around it is not what the reading failed to take apart.
     */
    private static <A, E> Outcome<A, E> noRule(Core e, E at, Reading<A, E> reading,
                                               Walk<A, E> following) {
        Outcome.StoppedAt<A, E> argument = stoppedOnArithmetic(e, at, reading, following);
        return argument != null ? argument
                : new Outcome.StoppedAt<>(e, at, new Halt.NoRule<>());
    }

    /**
     * The stop at the call {@code e}, for the first argument of it that stopped on arithmetic no
     * form says — or null where none did.
     */
    private static <A, E> Outcome.StoppedAt<A, E> stoppedOnArithmetic(
            Core e, E at, Reading<A, E> reading, Walk<A, E> following) {
        for (Core argument : Terms.argsOf(e)) {
            if (of(argument, at, reading, following) instanceof Outcome.StoppedAt<A, E> inside
                    && inside.why().nonAffineOperation().isPresent()) {
                return new Outcome.StoppedAt<>(e, at, new Halt.AnArgumentStopped<>(inside));
            }
        }
        return null;
    }

    /** The first stop met inside what this walk composes, kept while the questions after it are
     *  still asked. */
    private static final class Stop<A, E> {
        private Outcome.StoppedAt<A, E> at;
    }

    /** The form {@code e} came to, or null where the reading stopped inside it. For the parts of a
     *  composition, whose own stop is the whole one. */
    private static <A, E> LinearForm<A> formOf(Core e, E at, Reading<A, E> reading,
                                               Walk<A, E> following,
                                               Stop<A, E> stopped) {
        Outcome<A, E> read = of(e, at, reading, following);
        if (read instanceof Outcome.StoppedAt<A, E> here) {
            if (stopped.at == null) {
                stopped.at = here;
            }
            return null;
        }
        return ((Outcome.Composed<A, E>) read).form();
    }

    /**
     * The form of what a name denotes, or null where it denotes nothing this may read.
     *
     * <p>A name is read through once on the way to a form. A binding holds one value, so a chain of
     * them ends on its own where each was made inside the last; where a caller's environment reaches
     * further than that — over a whole body rather than down a path — nothing about a binding says
     * so, and this is what says the walk stops rather than a comment claiming it cannot go round.
     * Lifted again once the name is behind the walk, so a form adding one name to itself still reads
     * both of them.
     *
     * <p>And a name the reading names every value of is read as what those values agree on. The same
     * step as the one above with the count changed: one value is what the name comes to, and several
     * come to whatever all of them come to.
     *
     * <p>Where a member stopped, that is where the reading stopped — as it is for the one value a
     * name denotes, since a member of a written list is an expression an author wrote and is the one
     * they would have to change. Where every member was read and they came to different forms,
     * nothing stopped and this answers nothing, and the stop is reported at the name.
     */
    private static <A, E> Outcome<A, E> read(Core written, E at, Reading<A, E> reading,
                                             Walk<A, E> following) {
        Core e = Core.withoutStanding(written);
        if (!(e instanceof Core.Read r)) {
            return null;
        }
        ValueStanding.Named<E, Reading<A, E>> led = ValueStanding.named(r, at, reading);
        if (led == null || !following.enter(r.binding())) {
            return null;
        }
        following.read(r.binding());
        Outcome<A, E> read = switch (led) {
            // Asked once per question. What a name comes to is the value it was given read in the
            // environment it was given in, and a second occurrence of the name is that same
            // question — so the walk holds the answer rather than composing the value again.
            case ValueStanding.Named.One<E, Reading<A, E>>(
                    ValueStanding.Standing<E, Reading<A, E>> one) ->
                    ValueStanding.answered(one.names(), ValueStanding.NameQuestion.FORM,
                            one.value(), one.at(),
                            () -> reading.readingTheValueOf(r.binding(), one.value(), one.at(),
                                    () -> following.readingOf(r.binding(), one.value(),
                                    readAs(r, at, one.at(), reading), () -> {
                                        countANameRead();
                                        return of(one.value(), one.at(), one.names(), following);
                                    })));
            case ValueStanding.Named.OneOf<E, Reading<A, E>>(
                    List<ValueStanding.Standing<E, Reading<A, E>>> members) -> {
                // Several values the name may stand for, each read apart from the operations the
                // run works out to give it: which of them it is, is not said.
                reading.unobserved(e, at);
                Stop<A, E> stopped = new Stop<>();
                LinearForm<A> agreed = commonForm(members, e, at, following, stopped);
                yield agreed != null ? new Outcome.Composed<>(agreed) : stopped.at;
            }
        };
        following.leave(r.binding());
        return read;
    }

    /** Where a test counts the values of names this reads afresh rather than finds kept, and null
     *  everywhere else. What a chain of names costs is not something an answer says. */
    static long[] NAMES_READ;

    private static void countANameRead() {
        long[] counting = NAMES_READ;
        if (counting != null) {
            counting[0]++;
        }
    }

    /**
     * What tells the question about the name {@code r} apart from the same question asked
     * elsewhere: what the reading says the name stands for where it is read
     * ({@link ValueStanding.Names#standingOf}), and where it says nothing less than the
     * environment, the environment the value is read in.
     *
     * <p>The first, because an environment a reading makes afresh at each step is a new object
     * each time it is reached and the name in it is the same name: keyed on the object, a name
     * reached by two ways would be read twice, and a chain of names that each reach the one before
     * by two ways would read the bottom of it once for every way down.
     */
    private static <A, E> Object readAs(Core.Read r, E at, E readIn, Reading<A, E> reading) {
        Object stands = reading.standingOf(r, at);
        return stands == at ? readIn : stands;
    }

    /**
     * A call read as a number of its own, where it was applied.
     *
     * @param call what was called, its standing set aside
     * @param at   the environment it was applied in, where its arguments are read
     * @param <E>  the environment
     */
    public record ACall<E>(Core call, E at) {

        public ACall {
            Objects.requireNonNull(call, "a call");
            Objects.requireNonNull(at, "applied somewhere");
        }
    }

    /**
     * {@code reading} with each call {@code taken} names read as a number of its own
     * ({@link ACall}), and every other leaf as nothing: the arithmetic over those calls and the
     * numbers the same on every run, read by this one walk however it was written.
     *
     * <p>Every other leaf is nothing, and not what {@code reading} makes of it, because what is
     * asked is whether a side is a call moved and scaled by numbers: a leaf of the reading's own is
     * no such number, and working one out — a size counted over what a list holds — can cost more
     * than the comparison it stands in.
     */
    public static <A, E> Reading<ACall<E>, E> overTheCalls(Reading<A, E> reading,
                                                           Predicate<Core> taken) {
        return new OverTheCalls<>(reading, taken);
    }

    /** {@link #overTheCalls}. */
    private record OverTheCalls<A, E>(Reading<A, E> of, Predicate<Core> taken)
            implements Reading<ACall<E>, E> {

        @Override
        public Reading<ACall<E>, E> oneAtATime() {
            return new OverTheCalls<>(of.oneAtATime(), taken);
        }

        @Override
        public Symbols symbols() {
            return of.symbols();
        }

        @Override
        public DeclarationAccess declarations() {
            return of.declarations();
        }

        @Override
        public LinearForm<ACall<E>> leafOf(Core e, E at) {
            Core called = Core.withoutStanding(e);
            return taken.test(called) ? LinearForm.atom(new ACall<>(called, at)) : null;
        }

        @Override
        public E inside(Core.LetIn li, E at) {
            return of.inside(li, at);
        }

        @Override
        public ValueStanding.ReadThrough<E> readThrough(Core.Read read, E at) {
            return of.readThrough(read, at);
        }

        @Override
        public List<ValueStanding.ReadThrough<E>> alternativesOf(Core.Read read, E at) {
            return of.alternativesOf(read, at);
        }

        @Override
        public ValueStanding.ReadThrough<E> taken(Core node, E at) {
            return of.taken(node, at);
        }

        @Override
        public LinearForm<Core> takenAsAForm(Core node, E at) {
            return of.takenAsAForm(node, at);
        }

        @Override
        public boolean readsThrough(Core.FieldAccess fa, E at) {
            return of.readsThrough(fa, at);
        }
    }

    /**
     * A reading that says what a run works out as the walk composes a value: each operation, and
     * what is worked out without being read as a part of the value.
     *
     * <p>Every way the walk has of telling of an operation is abstract here. The defaults of
     * {@link Reading} take an operation to be told of by nobody, so a reading that wants every one
     * and answers some of the hooks compiles and drops the rest; one that is a {@code RunTelling}
     * is made to answer each, and to say, where it tells nothing, that it does and why.
     *
     * <p>What this holds is that each hook is answered, and not that every operation is told: a
     * reading that answers a hook by telling nothing still leaves what it works out untold, and
     * says so where it does.
     */
    public interface RunTelling<A, E> extends Reading<A, E> {

        /** A total over a list written out, which the reading reads as the sum of those numbers
         *  ({@link Reading#totalled}). */
        @Override
        void totalled(Core call, LinearForm<A> total, List<Core> elements);

        /** A count of a list written out, whose elements are worked out as the list is built
         *  ({@link Reading#counted}). */
        @Override
        void counted(Core call, List<Core> elements, E at);

        /** An operation composed, with the forms of its operands ({@link Reading#composed}). */
        @Override
        void composed(Core operation, LinearForm<A> form, List<LinearForm<A>> operands);

        /** A product composed into a number of its own ({@link Reading#composedAsAProduct}). */
        @Override
        void composedAsAProduct(Core operation, LinearForm<A> form, List<LinearForm<A>> operands);

        /** A call of the library read as arithmetic over its arguments
         *  ({@link Reading#answeredByTheLibrary}). */
        @Override
        void answeredByTheLibrary(Core call, LinearForm<A> form, WhereAnOperatorAnswers where);

        /** A value bound that the body read without reading the name: a run works it out first
         *  all the same ({@link Reading#bound}). */
        @Override
        void bound(Core.LetIn binding, E at);

        /** Whether this reads where a run may end beside the value ({@link Reading#isToldOfTheRun}):
         *  a reading that answers every hook may still ask only for the value on some walks. */
        @Override
        boolean isToldOfTheRun();

        /** A node read without telling of every operation it works out
         *  ({@link Reading#unobserved}). */
        @Override
        void unobserved(Core node);

        /** A call that folds to a number ({@link Reading#folded}). */
        @Override
        void folded(Core e, E at);

        /** A newtype's construction, whose clauses a run is held to ({@link Reading#constructed}). */
        @Override
        void constructed(Core.Construct construct, TypeView type, LinearForm<A> value, E at);
    }

    /** {@code of} with no plurality in it, which is what the members of one are read with. */
    private record OneAtATime<A, E>(Reading<A, E> of) implements Reading<A, E> {

        @Override
        public Reading<A, E> oneAtATime() {
            return this;
        }

        @Override
        public Symbols symbols() {
            return of.symbols();
        }

        @Override
        public DeclarationAccess declarations() {
            return of.declarations();
        }

        @Override
        public LinearForm<A> leafOf(Core e, E at) {
            return of.leafOf(e, at);
        }

        @Override
        public LinearForm<A> leafOf(Core e, E at, Outcome.StoppedAt<A, E> inside) {
            return of.leafOf(e, at, inside);
        }

        @Override
        public Leaf<A, E> leaf(Core e, E at, Outcome.StoppedAt<A, E> inside) {
            return of.leaf(e, at, inside);
        }

        @Override
        public E inside(Core.LetIn li, E at) {
            return of.inside(li, at);
        }


        @Override
        public ValueStanding.ReadThrough<E> readThrough(Core.Read read, E at) {
            return of.readThrough(read, at);
        }

        @Override
        public List<ValueStanding.ReadThrough<E>> alternativesOf(Core.Read read, E at) {
            return null;
        }

        @Override
        public ValueStanding.ReadThrough<E> taken(Core node, E at) {
            return of.taken(node, at);
        }

        @Override
        public LinearForm<Core> takenAsAForm(Core node, E at) {
            return of.takenAsAForm(node, at);
        }

        @Override
        public LinearForm<A> productOf(Core.Binary operation, LinearForm<A> left,
                                       LinearForm<A> right) {
            return of.productOf(operation, left, right);
        }

        @Override
        public boolean readsThrough(Core.FieldAccess fa, E at) {
            return of.readsThrough(fa, at);
        }
    }

    /**
     * The one form every one of {@code these} comes to, or null where they do not all come to one.
     *
     * <p>What a rule about a position several values can stand at is entitled to say. Every value is
     * read, and what comes back is the form they support between them — which is a form they all
     * have or nothing. A reading that answered with one of them would state a hundred thousand for a
     * model that says a hundred thousand or two hundred thousand, and one that answered with what
     * two forms have in common would state a rule weaker than the model's and report it as the
     * model's.
     *
     * <p>Not a meet. There is no order being descended here and no weaker answer to fall back on:
     * the values agree or this walk has nothing to say about the position — and says so at
     * {@code e}, the expression that stands for all of them.
     */
    private static <A, E> LinearForm<A> commonForm(
            List<ValueStanding.Standing<E, Reading<A, E>>> these, Core e, E at,
            Walk<A, E> following, Stop<A, E> stopped) {
        LinearForm<A> agreed = null;
        for (ValueStanding.Standing<E, Reading<A, E>> each : these) {
            LinearForm<A> here =
                    formOf(each.value(), each.at(), each.names(), following, stopped);
            if (here == null) {
                return null;
            }
            if (agreed == null) {
                agreed = here;
            } else if (!sameForm(agreed, here)) {
                return halted(e, at, new Halt.ValuesDisagree<>(), stopped);
            }
        }
        return agreed;
    }

    /**
     * What an operator over the forms of its two parts comes to under its rule: the form, or null
     * with why there is none recorded at {@code e}. Null where a part is no form, whose stop is the
     * whole one.
     */
    private static <A, E> LinearForm<A> operated(
            Core e, E at, LinearForm<A> left, LinearForm<A> right,
            BiFunction<LinearForm<A>, LinearForm<A>, Terms.Operated<A>> rule, Stop<A, E> stopped) {
        if (left == null || right == null) {
            return null;
        }
        return switch (rule.apply(left, right)) {
            case Terms.Operated.Form<A>(LinearForm<A> form) -> form;
            case Terms.Operated.NotLinear<A>(NonAffineOperation operation, Set<A> over) ->
                    halted(e, at, new Halt.NotLinear<>(operation, over), stopped);
            case Terms.Operated.NoNumberOnARun<A> _ ->
                    halted(e, at, new Halt.NoNumberOnARun<>(), stopped);
            case Terms.Operated.NotHeld<A>(UnheldNumber why) ->
                    halted(e, at, new Halt.NotHeld<>(why), stopped);
        };
    }

    /**
     * The product {@code b} writes, composed by the arithmetic's rule and, where that rule finds no
     * form, by what the caller's atoms say of it ({@link Reading#productOf}), and told of
     * {@code named} as the walk composed it ({@link #binaryTold}).
     *
     * <p>A product the caller's atoms made is told in its own way
     * ({@link Reading#composedAsAProduct}), here, where it is made: what a reading says of the
     * operation is then what it made of it, whichever way the operation was written.
     */
    private static <A, E> LinearForm<A> productTold(
            Core.Binary b, Core named, E at, Reading<A, E> reading, Walk<A, E> following,
            Stop<A, E> stopped) {
        LinearForm<A> left = formOf(b.left(), at, reading, following, stopped);
        LinearForm<A> right = formOf(b.right(), at, reading, following, stopped);
        if (left == null || right == null) {
            return null;
        }
        List<LinearForm<A>> operands = List.of(left, right);
        Terms.Operated<A> product = Terms.product(left, right);
        if (product instanceof Terms.Operated.NotLinear<A>) {
            LinearForm<A> made = reading.productOf(b, left, right);
            if (made != null) {
                reading.composedAsAProduct(named, made, operands);
                return made;
            }
        }
        return told(named, operated(b, at, left, right, (_, _) -> product, stopped), reading,
                operands);
    }

    /** Whether {@code call} is a floor remainder whose divisor is a form with a number of the
     *  input in it. */
    private static <A, E> boolean remainderByAValue(Core.PreservedCall call, E at,
                                                    Reading<A, E> reading, Walk<A, E> following) {
        OptionalInt divides =
                DefaultBoundOperationFacts.get().divisorOfAFloorRemainder(call.operation());
        return divides.isPresent() && call.args().size() > divides.getAsInt()
                && of(call.args().get(divides.getAsInt()), at, reading, following)
                        instanceof Outcome.Composed<A, E> composed
                && !composed.form().coefs().isEmpty();
    }

    /**
     * Where {@code operation}, an operator a walk composed and told a reading of
     * ({@link Reading#composed}), answers, as the operator's own account says
     * ({@link WhereAnOperatorAnswers}): a sum, a difference or a product as its operator and
     * types say — written as an operator or as the library call that is one — and a negation as
     * its type says. Every reading that asks where the operations
     * it is told of answer asks it here.
     */
    public static WhereAnOperatorAnswers whereItAnswers(Core operation) {
        return switch (Terms.asOperator(operation)) {
            case Core.Binary binary -> WhereAnOperatorAnswers.ofAnOperator(binary.op(),
                    binary.type());
            case Core.Neg neg -> WhereAnOperatorAnswers.ofANegation(neg.type());
            default -> throw new IllegalArgumentException(
                    "a walk composes an operator and nothing else: " + operation);
        };
    }

    /** {@code e} as the operator it is where it is a library call written as a function — the
     *  walk reads it as that, and tells the reading of the call — and {@code e} itself otherwise. */
    public static Core asOperator(Core e) {
        return Terms.asOperator(e);
    }

    /** {@code form}, with the reading told {@code operation} came to it ({@link Reading#composed})
     *  — where it came to one. */
    private static <A, E> LinearForm<A> told(Core operation, LinearForm<A> form,
                                             Reading<A, E> reading, List<LinearForm<A>> operands) {
        if (form != null) {
            reading.composed(operation, form, operands);
        }
        return form;
    }

    /** The sum, difference or product {@code b} writes, composed by {@code rule} and told of
     *  {@code named}: the node the walk was asked about, which is {@code b} itself unless a call
     *  is read as the operator it is. */
    private static <A, E> LinearForm<A> binaryTold(
            Core.Binary b, Core named, E at, Reading<A, E> reading, Walk<A, E> following,
            Stop<A, E> stopped,
            BiFunction<LinearForm<A>, LinearForm<A>, Terms.Operated<A>> rule) {
        LinearForm<A> left = formOf(b.left(), at, reading, following, stopped);
        LinearForm<A> right = formOf(b.right(), at, reading, following, stopped);
        LinearForm<A> form = operated(b, at, left, right, rule, stopped);
        return form == null ? null : told(named, form, reading, List.of(left, right));
    }

    /**
     * {@code form}, what {@code call} was read as over its arguments, with the reading told where a
     * run stops at the call ({@link Reading#answeredByTheLibrary}). A call that ends none is the
     * arithmetic and nothing else. One whose owners say it ends a run only where its answer has
     * no place stops where the form is past the ends of the type it answers; any other, where they
     * do not say.
     */
    private static <A, E> LinearForm<A> answeredByTheLibrary(Core call, LinearForm<A> form,
                                                             Reading<A, E> reading) {
        reading.answeredByTheLibrary(call, form, whereTheLibraryAnswers(call, reading));
        return form;
    }

    private static <A, E> WhereAnOperatorAnswers whereTheLibraryAnswers(Core call,
                                                                       Reading<A, E> reading) {
        return whereTheLibraryAnswers(call, reading.declarations());
    }

    /**
     * Where {@code call} answers, where it is an operation the library says answers a form of what
     * it is handed ({@link BoundOperationFacts#answersAFormOfItsArguments}), or computes what an
     * operator does ({@link BoundOperationFacts#operatorComputedBy}), and that ends a run only
     * where that answer has no place: between the ends of the type it answers. Null for any other
     * call, which says nothing here of the arguments it ends a run on.
     *
     * <p>The one account of such a call for every reading that holds a run to where its operators
     * answer, so that the place a run stops at is the same whichever reading asks.
     */
    public static WhereAnOperatorAnswers.WhereItsExactValueIsHeld whereAFormItIsHandedAnswers(
            Core call, DeclarationAccess declarations) {
        AnOperationApplied applied = AnOperationApplied.of(call);
        BoundOperationFacts facts = DefaultBoundOperationFacts.get();
        if (applied == null || (facts.answersAFormOfItsArguments(applied.operation()) == null
                && facts.operatorComputedBy(applied.operation()) == null)) {
            return null;
        }
        return whereTheLibraryAnswers(call, declarations)
                instanceof WhereAnOperatorAnswers.WhereItsExactValueIsHeld held ? held : null;
    }

    /**
     * Where {@code call}, an operation of the library, answers: everywhere where it ends no run,
     * between the ends of the type it answers where its owners say it ends one only where its
     * answer has no place, and otherwise not stated.
     */
    public static WhereAnOperatorAnswers whereTheLibraryAnswers(Core call,
                                                               DeclarationAccess declarations) {
        WhatARunMayEndFor.Endings own = WhatARunMayEndFor.itself(call);
        if (own.endsNone()) {
            return new WhereAnOperatorAnswers.Everywhere();
        }
        if (!(own instanceof WhatARunMayEndFor.Endings.Known(AbortSet kinds))
                || !kinds.kinds().stream()
                .allMatch(kind -> kind == AbortKind.REQUIRED_FORM_HAS_NO_PLACE)) {
            return new WhereAnOperatorAnswers.NotStated("its owners say more than its answer"
                    + " having no place ends a run");
        }
        Carrier answered = Carrier.ofValue(call.type(), declarations);
        OrderedInterval ends = answered == null ? null : answered.extent();
        BigInteger least = ends == null ? null : WholeUnitsBetween.wholeNumberOf(ends.low());
        BigInteger greatest = ends == null ? null : WholeUnitsBetween.wholeNumberOf(ends.high());
        return least == null || greatest == null
                ? new WhereAnOperatorAnswers.NotStated("its type has no whole ends")
                : new WhereAnOperatorAnswers.WhereItsExactValueIsHeld(least, greatest);
    }

    /**
     * The list {@code call} adds up, where it is a call that ends a run only where the total of
     * the numbers it adds up is no {@code Int} ({@link GetsPast.WhereTheTotalFits}) and the list
     * is written out; null otherwise.
     */
    private static <A, E> Optional<ListWrittenOut<E>> listAddedUpWrittenOut(
            Core.PreservedCall call, E at, Reading<A, E> reading) {
        if (!(WhatARunMayEndFor.completionApartFromTheClosuresWrittenAtIt(call)
                instanceof GetsPast.WhereTheTotalFits(int operand))
                || operand >= call.args().size()) {
            return Optional.empty();
        }
        return listWrittenOutBy(call.args().get(operand), at, reading);
    }

    /**
     * The list {@code container} is, where it is a list written out and reaching it works out
     * nothing that may end a run apart from its elements, which the reading of the list tells of
     * itself; empty otherwise.
     *
     * <p>Where a list stands is a question of values, and the standing of a {@code let} is the
     * value its body ends at, which leaves out the initializer: it is worked out all the same. So
     * the list is taken as written only where the container, as it is written, ends no run beyond
     * its elements — for a reading that reads where a run may end; one that reads the value alone
     * takes it as written wherever it is ({@link #mayEndARunBeside}). A name the container reads is not asked: what it is bound to is worked out
     * where it is bound, which the walk that reached the container has read.
     */
    public static <A, E> Optional<ListWrittenOut<E>> listWrittenOutBy(Core container, E at,
                                                                      Reading<A, E> reading) {
        Optional<ListWrittenOut<E>> written = reading.listItStandsAt(container, at);
        if (written.isEmpty()) {
            return written;
        }
        Set<Core> elements = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Core element : written.get().list().elements()) {
            elements.add(Core.withoutStanding(element));
        }
        return mayEndARunBeside(reading, () -> ARowsRun.getsPastBeneathApart(container, elements,
                reading.declarations().answers())) ? Optional.empty() : written;
    }

    /**
     * Whether a run may end at a part the walk works out beside the value, for {@code reading}:
     * false for a reading that does not read that ({@link Reading#isToldOfTheRun}), and otherwise
     * whether {@code getsPast} says no run of a row is shown to get past the part.
     *
     * <p>The one place the walk asks it. The question is the called behaviors' analysis, which a
     * check of a body is not to wait on, so it is worked out here and only for a reading that
     * reads the answer; a part of the walk asking it beside this would ask it of every reading.
     */
    private static boolean mayEndARunBeside(Reading<?, ?> reading, BooleanSupplier getsPast) {
        return reading.isToldOfTheRun() && !getsPast.getAsBoolean();
    }

    /** The list {@code call} counts, where it is {@code List.length} of a list written out; empty
     *  otherwise. */
    private static <A, E> Optional<ListWrittenOut<E>> listCountedWrittenOut(
            Core.PreservedCall call, E at, Reading<A, E> reading) {
        return call.args().size() == 1
                && call.operation() instanceof ValueName.Stdlib.Operation operation
                && NumericMeasures.counts(operation) == NumericMeasures.Counts.LIST
                ? listWrittenOutBy(call.args().get(0), at, reading) : Optional.empty();
    }

    /**
     * {@code call}, which adds up the numbers of {@code list}, read as the sum of the forms of its
     * elements and told as the one operation it is ({@link Reading#totalled}); null where an
     * element does not compose.
     */
    private static <A, E> LinearForm<A> totalOfWhatIsWrittenOut(Core call,
                                                                ListWrittenOut<E> written, E at,
                                                                Reading<A, E> reading,
                                                                Walk<A, E> following,
                                                                Stop<A, E> stopped) {
        Core.ListLit list = written.list();
        Stop<A, E> inside = new Stop<>();
        LinearForm<A> total = LinearForm.constant(ExactRatio.ZERO);
        for (Core element : list.elements()) {
            LinearForm<A> value = formOf(element, written.at(), reading, following, inside);
            if (value == null) {
                return halted(call, at, new Halt.AnArgumentStopped<>(inside.at), stopped);
            }
            switch (total.plus(value)) {
                case ExactAnswer.Held<LinearForm<A>>(LinearForm<A> held) -> total = held;
                case ExactAnswer.Unheld<LinearForm<A>>(UnheldNumber why) -> {
                    return halted(call, at, new Halt.NotHeld<>(why), stopped);
                }
            }
        }
        reading.totalled(call, total, list.elements());
        return total;
    }

    /**
     * {@code form}, the quotient {@code division} came to, with the reading told when a run may
     * still stop at it: the quotient is by a number that is not nought, which the form being one
     * says, and stops for no other reason only where it is not of a {@code Rational}
     * ({@link WhereAnOperatorAnswers}).
     */
    private static <A, E> LinearForm<A> quotientTold(Core.Binary division, LinearForm<A> form,
                                                     E at, Reading<A, E> reading) {
        if (form != null && !(WhereAnOperatorAnswers.ofAnOperator(division.op(), division.type())
                instanceof WhereAnOperatorAnswers.WhereTheDivisorIsNotNought)) {
            reading.unobserved(division, at);
        }
        return form;
    }

    /** No form, and {@code e} recorded as where the reading stopped and why — where nothing
     *  stopped it first. */
    private static <A, E> LinearForm<A> halted(Core e, E at, Halt<A, E> why, Stop<A, E> stopped) {
        if (stopped.at == null) {
            stopped.at = new Outcome.StoppedAt<>(e, at, why);
        }
        return null;
    }

    /** {@code e} read as arithmetic over what its parts answer, or null where this has no rule for
     *  it or the rule it has does not compose. */
    private static <A, E> LinearForm<A> composed(Core asPlaced, Core named, E at,
                                                 Reading<A, E> reading, Walk<A, E> following,
                                                 Stop<A, E> stopped) {
        Core e = Core.withoutStanding(asPlaced);
        LinearForm<A> written = literal(e, at, reading);
        if (written != null) {
            following.written(e, at);
            return written;
        }
        if (e instanceof Core.PreservedCall call && reading.readsATotalOfWhatIsWrittenOut()) {
            Optional<ListWrittenOut<E>> list = listAddedUpWrittenOut(call, at, reading);
            if (list.isPresent()) {
                return totalOfWhatIsWrittenOut(call, list.get(), at, reading, following, stopped);
            }
            Optional<ListWrittenOut<E>> counted = listCountedWrittenOut(call, at, reading);
            if (counted.isPresent()) {
                List<Core> elements = counted.get().list().elements();
                reading.counted(call, elements, counted.get().at());
                return LinearForm.constant(ExactRatio.of(elements.size()));
            }
        }
        return switch (e) {
            // No number: the smallest Int negated is the run time's abort, and reading it as the
            // form of the operand negated would put a number there that no run has.
            case Core.Neg n when IntNegation.isTheLeastInt(n.operand()) ->
                    halted(e, at, new Halt.NoNumberOnARun<>(), stopped);
            case Core.Neg n -> {
                LinearForm<A> operand = formOf(n.operand(), at, reading, following, stopped);
                yield told(n, Terms.negate(operand), reading, operand == null ? List.of()
                        : List.of(operand));
            }
            case Core.Binary b when b.op() == BinOp.ADD -> binaryTold(b, named, at, reading, following,
                    stopped, (left, right) -> Terms.sum(left, right, false));
            case Core.Binary b when b.op() == BinOp.SUB -> binaryTold(b, named, at, reading, following,
                    stopped, (left, right) -> Terms.sum(left, right, true));
            // A scalar multiply by a constant (`Amount * 2`) is linear and a variable factor is
            // not, so a product of two atoms comes back here as one value rather than as arithmetic
            // over two — unless the caller's atoms make it one (`Reading.productOf`).
            case Core.Binary b when b.op() == BinOp.MUL ->
                    productTold(b, named, at, reading, following, stopped);
            // And a quotient by a constant is that scalar multiply by the reciprocal. The quotient
            // is exact, so a third is what `x / 3` weighs its position by and not the nearest number
            // either operand's type writes — which is why this is arithmetic over a position at all
            // rather than a value whose fraction went somewhere the form could not say. Which
            // divisors are constant, and why `1 / x` is none of them, is `Terms.quotient`'s.
            case Core.Binary b when b.op() == BinOp.DIV -> quotientTold(b,
                    operated(e, at, formOf(b.left(), at, reading, following, stopped),
                            formOf(b.right(), at, reading, following, stopped), Terms::quotient,
                            stopped), at, reading);
            // An operation the library says answers arithmetic over what it was given is that
            // arithmetic here: `Decimal.fromInt(n)` is `n`, `Date.daysBetween(a, b)` is `b - a`,
            // and a rule about the arguments is a rule about the call. Composed here beside the
            // operators, because that is what such an operation is — read at either caller's leaf
            // instead, one of the two would have it and a statement the model makes would be
            // measured by one reader and not the other.
            // And a call the environment takes as what a case of its operation's definition
            // answers is that arithmetic over the values it was given, on the reading that is on
            // the case.
            // What a division by a number a row writes leaves is a remainder with no period: the
            // values it holds of come round at a distance the row chooses, so it is arithmetic and
            // no form over the atoms says it. Said where it is met, as a product of two unknowns
            // is, and only where nothing names the call as an atom of its own.
            case Core.PreservedCall call when remainderByAValue(call, at, reading, following) ->
                    halted(e, at, new Halt.NotLinear<>(
                            NonAffineOperation.REMAINDER_BY_NON_CONSTANT_VALUE, Set.of()), stopped);
            case Core.PreservedCall _ when reading.takenAsAForm(e, at) != null ->
                    overTheValues(e, reading.takenAsAForm(e, at), at, reading, following, stopped);
            case Core.PreservedCall _ when formSaidOf(e) != null ->
                    answered(e, formSaidOf(e), at, reading, following, stopped);
            case Core.Call _ when formSaidOf(e) != null ->
                    answered(e, formSaidOf(e), at, reading, following, stopped);
            // A newtype's construction is the value it wraps. Whether the name is one is asked of
            // the reading of the position, which says the names a value is written under: a
            // newtype puts one there and a data of one field does not — that one wraps its value
            // rather than being it, and its construction is a value of its own. Asked of the
            // declarations again instead, this would be a second answer to how far a name reaches.
            // A carrier takes the same names off to find a value written down, and answers above
            // for `Yen(100)` before this is reached. The two agree where they overlap and are not
            // one rule: that one asks what a written value counts as and stops where nothing is
            // written, and this one asks what the arithmetic under the name comes to.
            case Core.Construct nd -> {
                TypeView made = newtypeMadeBy(nd, reading);
                yield made == null ? null : construction(nd, made, at, reading, following, stopped);
            }
            // One arm, holding two proofs that this projection is the value it reads. The
            // structural one is asked first and is asked as whether it produced a successor rather
            // than as what kind of node was standing there: a construction without the field asked
            // for has proved nothing, and read as a node kind it would take the answer away from
            // the proof that can still be made. Second, and only where nothing was written to
            // eliminate, the reading's own evidence that the projection keeps what it reads —
            // which is how a name a call was given is read through with no construction in sight.
            case Core.FieldAccess fa -> {
                List<ValueStanding.Standing<E, Reading<A, E>>> eliminated =
                        ValueStanding.eliminated(fa, at, reading, following);
                if (eliminated != null) {
                    // A newtype's value is the target itself, so it is read as the target is: the
                    // construction it stands at is told as any construction is, and the names, the
                    // bindings and the constructions around it are read as the walk reads them
                    // anywhere. Taking the value off what the target stands at instead would skip
                    // whatever the walk does on the way there.
                    if (isANewtypesValue(fa, reading)) {
                        yield formOf(fa.target(), at, reading, following, stopped);
                    }
                    // Read off the construction that gave the value, whose other parts are worked
                    // out all the same: untold where one of them can end a run.
                    if (mayEndARunBeside(reading,
                            () -> ValueStanding.theConstructionAndItsRestEndNone(fa, at, reading,
                                    following, reading::makingEndsNoRunOver,
                                    reading.declarations().answers()))) {
                        reading.unobserved(e, at);
                    }
                    yield commonForm(eliminated, e, at, following, stopped);
                }
                yield reading.readsThrough(fa, at)
                        ? formOf(fa.target(), at, reading, following, stopped) : null;
            }
            case Core.FieldProjection p -> projected(p, at, reading, following, stopped);
            // The same elimination against the introduction beside it. A tuple's element is reached
            // this way and no other — the language writes no projection of one, so what comes here
            // is what a binding over a tuple was taken apart into — and there is no second proof to
            // fall back on, because nothing declares a tuple transparent the way a newtype's
            // declaration does.
            case Core.TupleGet get -> {
                List<ValueStanding.Standing<E, Reading<A, E>>> eliminated =
                        ValueStanding.eliminated(get, at, reading, following);
                if (eliminated != null) {
                    reading.unobserved(e, at);
                }
                yield eliminated == null ? null
                        : commonForm(eliminated, e, at, following, stopped);
            }
            // A binding an expansion introduced (`let $0_n = n.value in $0_n * 2`) is what a helper
            // becomes, so reading through it is reading what the author wrote at the call. Whether
            // what it holds is a number is not asked: a binding denotes what it was given whatever
            // kind of value that is, which is what makes the facts a walk recorded about the places
            // under it reach the step that reads them (#867).
            case Core.LetIn li -> {
                BindingId bound = li.binder() == null ? null : li.binder().binding();
                int readBefore = bound == null ? 0 : following.timesRead(bound);
                LinearForm<A> body = formOf(li.body(), reading.inside(li, at), reading, following,
                        stopped);
                // The value is worked out before the body, read or not, as the other parts of a
                // construction read through are. One the body read on the way the walk took is
                // read where its name is; one it did not — never read, or read only in an arm
                // not taken — is read nowhere else. Where the body composed nothing the walk
                // stopped in it, and what it stopped at is whoever reads that one's to answer for.
                if (body != null && (bound == null || following.timesRead(bound) == readBefore)
                        && mayEndARunBeside(reading, () -> ARowsRun.getsPastBeneath(li.value(),
                                reading.declarations().answers()))) {
                    reading.bound(li, at);
                }
                yield body;
            }
            default -> null;
        };
    }

    /**
     * The view of the type {@code nd} makes where that is a newtype, or null where it is a data
     * of one field or more, whose construction is a value of its own.
     */
    private static <A, E> TypeView newtypeMadeBy(Core.Construct nd, Reading<A, E> reading) {
        if (nd.values().isEmpty()) {
            return null;
        }
        TypeView made = TypeView.asWritten(Type.ref(nd.typeName()), reading.symbols(),
                reading.declarations().kinds(), reading.declarations().sums());
        return made.isWrapped() ? made : null;
    }

    /**
     * A newtype's construction read as the number it wraps, and told as the check it makes
     * ({@link Reading#constructed}) after the operations of that number.
     */
    private static <A, E> LinearForm<A> construction(Core.Construct nd, TypeView made, E at,
                                                     Reading<A, E> reading, Walk<A, E> following,
                                                     Stop<A, E> stopped) {
        LinearForm<A> wrapped = formOf(nd.values().get(0).value(), at, reading, following, stopped);
        if (wrapped == null) {
            reading.unobserved(nd, at);
        } else {
            reading.constructed(nd, made, wrapped, at);
        }
        return wrapped;
    }

    /**
     * Whether {@code fa} reads the number a newtype wraps off a value of the newtype. That is a
     * fact about the types alone, as {@link Location#isStep} has it: the value is the value the
     * target is, whatever the target stands at.
     */
    private static <A, E> boolean isANewtypesValue(Core.FieldAccess fa, Reading<A, E> reading) {
        return fa.field().equals("value")
                && TypeView.asWritten(fa.target().type(), reading.symbols(),
                        reading.declarations().kinds(), reading.declarations().sums())
                        .isWrapped();
    }

    /**
     * {@code p} read as arithmetic: the arm above for a field access, asked of each of its names in
     * turn from the last one down.
     *
     * <p>The same two proofs in the same order. Where the second one holds, what the projection
     * comes to is what its target comes to, and the target is the projection one name shorter — so
     * the reading goes down a name and asks again, and only where it stops does it come back up,
     * each name it passed answering with what the one below it came to or, where that was nothing,
     * with what the walk makes of the name itself ({@link #unread}). That is the order the arm and
     * {@link #formOf} take when the names are written out; it is kept here and not on the stack,
     * because how many names there are is as long as the declarations chain.
     */
    private static <A, E> LinearForm<A> projected(Core.FieldProjection p, E at,
                                                  Reading<A, E> reading, Walk<A, E> following,
                                                  Stop<A, E> stopped) {
        // The projections the reading went down through, below `p`, and the stop each one's own
        // arm records — the first being the caller's.
        List<Core.FieldProjection> through = new ArrayList<>();
        List<Stop<A, E>> stops = new ArrayList<>();
        stops.add(stopped);
        Core.FieldProjection here = p;
        LinearForm<A> form;
        while (true) {
            Stop<A, E> stop = stops.getLast();
            // What a carrier counts a written value as is asked ahead of the arms, as it is for
            // any expression ({@link #composed}).
            LinearForm<A> written = literal(here, at, reading);
            if (written != null) {
                following.written(here, at);
                form = written;
                break;
            }
            List<ValueStanding.Standing<E, Reading<A, E>>> eliminated =
                    ValueStanding.eliminated(here, at, reading, following);
            if (eliminated != null) {
                reading.unobserved(here, at);
                form = commonForm(eliminated, here, at, following, stop);
                break;
            }
            if (!reading.readsThrough(here.lastAccess(), at)) {
                form = null;
                break;
            }
            if (!(here.target() instanceof Core.FieldProjection shorter)) {
                form = formOf(here.target(), at, reading, following, stop);
                break;
            }
            through.add(shorter);
            stops.add(new Stop<>());
            here = shorter;
        }
        // Back up the names gone down through: each one is read as the walk reads any expression,
        // which is its arm's form where there is one and what is left of the walk where not.
        for (int i = through.size() - 1; i >= 0; i--) {
            Outcome<A, E> read = form != null ? new Outcome.Composed<>(form)
                    : unread(through.get(i), at, reading, following, stops.get(i + 1));
            if (read instanceof Outcome.StoppedAt<A, E> stop) {
                if (stops.get(i).at == null) {
                    stops.get(i).at = stop;
                }
                form = null;
            } else {
                form = ((Outcome.Composed<A, E>) read).form();
            }
        }
        return form;
    }

    /** The number {@code e} folds to read in {@code at} with the reading's own names
     *  ({@link FoldedValue}), or null where it folds to none — with what each name came to kept
     *  by the walk. */
    private static <A, E> BigDecimal foldedNumber(Core e, E at, Reading<A, E> reading,
                                                  Walk<A, E> following) {
        BigDecimal folded = FoldedValue.number(
                FoldedValue.of(e, at, reading, reading.symbols(), following.folds));
        if (folded != null) {
            reading.folded(e, at);
        }
        return folded;
    }

    /**
     * What the walk makes of a projection its arm composed nothing for: the stages after
     * composition, in their order ({@link #of}). A projection is not a name, so the stage that
     * reads one through has nothing to ask.
     */
    private static <A, E> Outcome<A, E> unread(Core.FieldProjection p, E at, Reading<A, E> reading,
                                               Walk<A, E> following, Stop<A, E> stopped) {
        BigDecimal folded = foldedNumber(p, at, reading, following);
        if (folded != null) {
            return new Outcome.Composed<>(LinearForm.constant(ExactRatio.of(folded)));
        }
        Leaf<A, E> leaf = reading.leaf(p, at, stopped.at);
        if (leaf instanceof Leaf.Form<A, E>(var form)) {
            return new Outcome.Composed<>(form);
        }
        if (stopped.at != null) {
            return stopped.at;
        }
        return leaf instanceof Leaf.Stopped<A, E>(var stop) ? stop
                : new Outcome.StoppedAt<>(p, at, new Halt.NoRule<>());
    }

    /**
     * {@code e} as the count it writes on a carrier that counts, or null where it writes none.
     *
     * <p><b>A literal on a counted carrier is a constant of this arithmetic.</b> Which counts a
     * value of a type stands on is the carrier's one answer, and a date written out stands on a day
     * as surely as a number written out stands on itself. Read as an arm per scalar, a name would
     * carry what the value that name stands for does not — so substituting a concrete value into a
     * proposition would take its proof away, which is an answer about how a model is spelled.
     *
     * <p><b>Nothing about any carrier is read here.</b> What a written value counts as is
     * {@link Carrier#literalOf}'s, which is where every reader of a written value asks it and where
     * a newtype's construction around one is taken off. Answered here instead, this walk would hold
     * a second account of what a date is written as.
     *
     * <p>A carrier that writes no constant has none to be: a string is ordered and stands no
     * measurable distance from another, and a case names which case a value is. Both are the
     * carrier's own answers ({@link Carrier#writesAConstant}) and not cases here.
     *
     * <p>Null where the carrier writes no literal at this expression, and the walk goes on to read
     * it as arithmetic or as a leaf. Treated as "not affine" instead, an expression a carrier does
     * not recognise would stop a reading the grammar below can still take apart.
     */
    private static <A, E> LinearForm<A> literal(Core e, E at, Reading<A, E> reading) {
        Carrier carrier =
                Carrier.ofValue(e.type(), reading.declarations());
        if (carrier == null || !carrier.writesAConstant()) {
            return null;
        }
        // The expression as this walk stands at it: a name in front of it is read by this walk,
        // once, and what the carrier takes apart is followed where the expression was written.
        Place place = carrier.literalOf(new ValueStanding.Standing<>(e, at, reading),
                reading.symbols());
        if (place == null) {
            return null;
        }
        // Taken by the value it stands as, as a fold is: what working it out runs is not run.
        reading.folded(e, at);
        return LinearForm.constant(Count.number(place).exactly());
    }

    /**
     * {@code call} read as {@code says}, a form of the values it was given — what the case of its
     * operation's definition a reading is on answers — or null where one of those values does not
     * compose. A stop is recorded at the call, for the reason {@link #answered} gives.
     */
    private static <A, E> LinearForm<A> overTheValues(Core call, LinearForm<Core> says, E at,
                                                      Reading<A, E> reading, Walk<A, E> following,
                                                      Stop<A, E> stopped) {
        Stop<A, E> inside = new Stop<>();
        LinearForm<A> form = LinearForm.constant(says.constant());
        for (Map.Entry<Core, ExactRatio> each : says.coefs().entrySet()) {
            LinearForm<A> value = formOf(each.getKey(), at, reading, following, inside);
            if (value == null) {
                return halted(call, at, new Halt.AnArgumentStopped<>(inside.at), stopped);
            }
            LinearForm<A> before = form;
            switch (value.times(each.getValue()).flatMap(before::plus)) {
                case ExactAnswer.Held<LinearForm<A>>(LinearForm<A> held) -> form = held;
                case ExactAnswer.Unheld<LinearForm<A>>(UnheldNumber why) -> {
                    return halted(call, at, new Halt.NotHeld<>(why), stopped);
                }
            }
        }
        return answeredByTheLibrary(call, form, reading);
    }

    /**
     * {@code call} read as {@code says}, the form of its arguments the library says it answers,
     * or null where one of the arguments it is written over does not compose.
     *
     * <p>Over what each argument is counted as, which is the form that argument itself reads as
     * here. So a shift of a position by a written number and a shift of one position by another are
     * one rule with two readings, and neither is a case anybody wrote.
     */
    private static <A, E> LinearForm<A> answered(Core call, LinearForm<DeclaredArgument> says,
                                                 E at, Reading<A, E> reading,
                                                 Walk<A, E> following,
                                                 Stop<A, E> stopped) {
        java.util.List<Core> args = Terms.argsOf(call);
        // The expansion's own stops, kept off the walk's. What is inside a declared form is not
        // what an author wrote: the arguments stand where they stand because the library says the
        // operation answers this much of them, and a reader that cannot carry one of them has not
        // met an expression an author would change — it has met this call.
        Stop<A, E> inside = new Stop<>();
        LinearForm<A> form = LinearForm.constant(says.constant());
        // Walked left to right over the call's arguments. A declared form holds which arguments the
        // operation answers over and says nothing about which of them was written first, and where
        // two of them cannot be carried it is the one the walk meets first that the stop is
        // recorded against — so the walk is taken off the call rather than off the form.
        for (Map.Entry<DeclaredArgument, ExactRatio> each : inArgumentOrder(says, call)) {
            // The call here may be the runnable tree's and not a kept one, so its argument count
            // is checked here rather than by a kept call's own constructor.
            int position = CallArguments.positionOf(each.getKey(), Terms.operationOf(call));
            if (position < 0 || position >= args.size()) {
                return halted(call, at, new Halt.NoRule<>(), stopped);
            }
            LinearForm<A> argument = formOf(args.get(position), at, reading, following, inside);
            // Recorded at the call and not at what was found inside it. A stop is reported at the
            // most particular expression with no rule here, which is what an author would change,
            // and inside a form the library declares there is no such expression: the author wrote
            // the call. Reported from within, a rule over what `Date.daysBetween` answers would be
            // a rule about the field the expansion reached, which the model does not state. Why it
            // stopped is the argument's.
            if (argument == null) {
                return halted(call, at, new Halt.AnArgumentStopped<>(inside.at), stopped);
            }
            LinearForm<A> before = form;
            switch (argument.times(each.getValue()).flatMap(before::plus)) {
                case ExactAnswer.Held<LinearForm<A>>(LinearForm<A> held) -> form = held;
                // A number of the declared form, worked out exactly, has no representation here.
                case ExactAnswer.Unheld<LinearForm<A>>(UnheldNumber why) -> {
                    return halted(call, at, new Halt.NotHeld<>(why), stopped);
                }
            }
        }
        return answeredByTheLibrary(call, form, reading);
    }

    /**
     * What a declared form weighs, in the order the call writes those arguments down.
     *
     * <p>An argument the operation does not declare sorts last, where the walk meets it and stops
     * at the call: what is not the operation's is not put in front of what is.
     */
    private static List<Map.Entry<DeclaredArgument, ExactRatio>> inArgumentOrder(
            LinearForm<DeclaredArgument> says, Core call) {
        ValueName operation = Terms.operationOf(call);
        return says.coefs().entrySet().stream()
                .sorted(Comparator.comparingInt(each -> {
                    int position = CallArguments.positionOf(each.getKey(), operation);
                    return position < 0 ? Integer.MAX_VALUE : position;
                }))
                .toList();
    }

    /**
     * What the library says {@code e} answers in what it was given, or null where it says nothing —
     * including where {@code e} is no call at all.
     *
     * <p>Asked of the operation the call resolved to and not of which of the two shapes of call node
     * it is. A body that runs holds a library call one way and the tree a declaration's rules are
     * read in holds it another, and the fact is about the operation either way; read off one shape,
     * the same statement would be composed in one representation and left a leaf in the other.
     */
    private static LinearForm<DeclaredArgument> formSaidOf(Core e) {
        souther.compiler.types.ValueName operation = Terms.operationOf(e);
        return operation == null ? null : DischargeRules.answersAFormOf(operation);
    }

    private AffineForms() {}
}
