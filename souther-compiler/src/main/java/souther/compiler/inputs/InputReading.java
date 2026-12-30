package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Symbols;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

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
    private final Map<InputWork<?>, Object> settled = new ConcurrentHashMap<>();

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
     * What {@code work} comes to over this reading, answered the first time it is asked and handed
     * to whoever asks after that ({@link InputWork}).
     *
     * <p>A question is a record, which is what makes two askings of it one question; anything that
     * compares by which object it is would be answered again at each asking.
     *
     * <p>Answered and then kept, and not computed in place: answering one asks others of this, and
     * several threads ask. Two threads that ask the same at once are handed the one answer that was
     * kept first.
     */
    public <A, W extends Record & InputWork<A>> A settled(W work) {
        // Holds because an entry is only ever put by answering its key, and a key that is an
        // InputWork<A> comes to an A.
        @SuppressWarnings("unchecked")
        A known = (A) settled.get(work);
        if (known != null) {
            return known;
        }
        A made = Objects.requireNonNull(work.workedOut(new Answering(this)),
                "a question comes to an answer, empty or not");
        @SuppressWarnings("unchecked")
        A before = (A) settled.putIfAbsent(work, made);
        return before == null ? made : before;
    }

    /** How many questions of {@code kind} this has answered. */
    public long settledOf(Class<?> kind) {
        return settled.keySet().stream().filter(kind::isInstance).count();
    }

    /**
     * That a question of {@link #read} is being answered, which is what the making of an analysis
     * asks for: made by {@link #settled} and by nothing else, so whoever holds one was asked a
     * question whose answer is kept.
     */
    public static final class Answering {

        private final InputReading read;

        private Answering(InputReading read) {
            this.read = read;
        }

        /** The reading the question is asked of. */
        public InputReading read() {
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
