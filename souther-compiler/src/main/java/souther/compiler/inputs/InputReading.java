package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Symbols;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One behavior's input as it was read: where its positions are, what its rules leave the numbers at
 * them, and the names both were read against.
 *
 * <p><b>One value because the three are one reading.</b> Which position a name stands at is the
 * first's to say and what a number there is measured on is the second's, and a reader that holds
 * both uses them together — a term made against one reading and measured on another passes every
 * question either of them asks about itself. Two behaviors can take a parameter spelled the same
 * way, so the term is under a root the second reading has, and what comes back is the order of a
 * position the reader is not asking about. Handed as three arguments, that pairing is the caller's
 * to keep; handed as this, there is nothing to keep.
 *
 * <p>The names are here for the same reason. What a name means is theirs to say, and the quantities
 * were made against one particular answer to that — so the same positions read under another
 * library, or another set of aliases, are a different reading of the same declarations.
 *
 * <p><b>Made by {@link InputDomain#reading} and by nothing else</b>, which is what makes the parts
 * agree. A constructor a caller could reach would be somewhere to put three values back together,
 * and there would be nothing to say they came from one reading — which is the state this exists to
 * remove rather than to check for.
 */
public final class InputReading {

    private final InputDomain domain;
    private final Quantities quantities;
    private final RuleReadingSource rules;
    private final Map<ReadingQuestion<?, ?>, Answers<?, ?>> settled = new IdentityHashMap<>();

    InputReading(InputDomain domain, Quantities quantities, RuleReadingSource rules) {
        if (domain == null || quantities == null) {
            throw new IllegalArgumentException(
                    "an input is read as its positions and what its rules leave them");
        }
        this.domain = domain;
        this.quantities = quantities;
        this.rules = rules;
    }

    /**
     * What {@code asked} comes to over this reading by {@code question}, answered the first time it
     * is asked and handed to whoever asks after that.
     *
     * <p><b>Confined to the thread the reading is made and asked on.</b> Nothing here is
     * synchronised, and neither is what an answer works out when it is first asked for it: a store
     * answers its questions on the one thread holding it, and a reading of an input is one of them
     * ({@link souther.compiler.revision.RevisionKnowledge}). So an answer is worked out once and
     * not once for each of those that ask together.
     *
     * @throws IllegalStateException where {@code asked} is being answered already: an answer that
     *                               waits for itself comes to nothing
     */
    public <K extends Record, A> A settled(ReadingQuestion<K, A> question, K asked) {
        // Kept under the question by this method alone, with the types the question has.
        @SuppressWarnings("unchecked")
        Answers<K, A> answers = (Answers<K, A>) settled.computeIfAbsent(question,
                _ -> new Answers<K, A>());
        A known = answers.known.get(asked);
        if (known != null) {
            return known;
        }
        if (!answers.underWay.add(asked)) {
            throw new IllegalStateException("asked while it is being answered: " + asked);
        }
        Answering by = new Answering(this);
        try {
            A made = Objects.requireNonNull(question.answered(asked, by),
                    "a question comes to an answer, empty or not");
            answers.known.put(asked, made);
            return made;
        } finally {
            by.over = true;
            answers.underWay.remove(asked);
        }
    }

    /** What one question has come to, for each thing it was asked. */
    private static final class Answers<K, A> {

        private final Map<K, A> known = new HashMap<>();
        private final Set<K> underWay = new HashSet<>();
    }

    /** How many things of {@code kind} this has been asked and has answered. */
    public long settledOf(Class<?> kind) {
        return settled.values().stream().flatMap(each -> each.known.keySet().stream())
                .filter(kind::isInstance).count();
    }

    /**
     * That a question of {@link #read} is being answered, which is what the making of an analysis
     * asks for: made by {@link #settled} and by nothing else, and good for as long as the question
     * is being answered and no longer. So an analysis is made in answering a question, and one
     * handed on out of the answer starts none.
     *
     * <p>It says that there is an answer kept, and not that no other question goes through the same
     * analysis: that is for the questions to share ({@link ReadingQuestion}).
     */
    public static final class Answering {

        private final InputReading read;
        private boolean over;

        private Answering(InputReading read) {
            this.read = read;
        }

        /**
         * The reading the question is asked of.
         *
         * @throws IllegalStateException where the question has been answered
         */
        public InputReading read() {
            if (over) {
                throw new IllegalStateException("the question has been answered");
            }
            return read;
        }
    }

    /** Where this input's positions are and what stands at each of them. */
    public InputDomain domain() {
        return domain;
    }

    /** What the rules reaching them leave the numbers there. */
    public Quantities quantities() {
        return quantities;
    }

    /** What the declarations put at a path of this input, read under the same source
     *  ({@link InputDomain#declared}). */
    public DeclaredInput declared() {
        return domain.declared(rules);
    }

    /** The scope and the clause representation the two were read against. */
    public RuleReadingSource rules() {
        return rules;
    }

    /**
     * The world the two were read in, for a reader going on to read the declarations they reach:
     * the same rules under the same budget, borrowing what this reading's own walk made of them.
     */
    public RuleReadingContext ruleReading() {
        return RuleReadingContext.of(rules, domain.policy(), domain.machines(), domain.today());
    }

    /** The names the two were read against. */
    public Symbols symbols() {
        return rules.symbols();
    }

    /** Which declarations wear one value, which is what says whether reading a field reaches
     *  somewhere else ({@link souther.compiler.check.Location#isStep}). */
    public DeclarationNewtypes newtypes() {
        return rules.newtypes();
    }
}
