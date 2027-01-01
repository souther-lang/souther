package souther.compiler.numeric;

import souther.compiler.collect.InTheOrderGiven;

import java.util.ArrayList;
import java.util.EnumSet;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * An affine form {@code const + Σ coef·atom} over whatever a caller names its atoms by.
 *
 * <p><b>What an expression came to, and nothing about what is left at it.</b> A range, a
 * granularity, what a rule entails — those are a domain's answers about the numbers a form is over,
 * and none of them is here. What is here is the form itself and the arithmetic that composes one:
 * two forms added, negated, subtracted, scaled. So a reader that only has to know what an
 * expression is can have one without holding anything that answers about it.
 *
 * <p>Which is why it is its own type and not {@link NumericDomain}'s. It was declared inside that
 * one, and a reader wanting the canonical form of a clause had to name the domain to get it — so a
 * classification asking what a rule states could not be told apart, by anything a check could read,
 * from one asking what the rules leave. The domain is a consumer of this like every other.
 *
 * <p><b>In exact ratios and not in written decimals.</b> What an expression comes to is the value
 * the arithmetic puts there, and the arithmetic that composes a form is not closed over the numbers
 * a model writes: a quotient by a constant is affine and a third is no decimal. Held as one, the
 * coefficient would be rounded where it is made and every reader downstream would reason about the
 * rounded number instead. A constant a model wrote is embedded exactly on the way in
 * ({@link ExactRatio#of}), and turning one back into a value on a carrier is done where the carrier
 * is known.
 *
 * @param constant what the form comes to where every atom is nought
 * @param coefs    what each atom is multiplied by, with nought coefficients left out so that two
 *                 writings of one form are one value
 */
public record LinearForm<A>(ExactRatio constant, Map<A, ExactRatio> coefs) {

    /** The coefficients held as a copy in the order given, which the arithmetic here keeps as the
     *  order each atom was first met in: a reader that tries the atoms one after another finds the
     *  same thing first in every run. A copy, since a form is held as long as what holds
     *  it, and the table the arithmetic filled holds a slot table and an entry per term on top.
     *  A nought coefficient is left out here, whoever made the table, so that no form is two
     *  values for having been put together by hand. */
    public LinearForm {
        for (ExactRatio weight : coefs.values()) {
            if (weight.isZero()) {
                Map<A, ExactRatio> weighing = new LinkedHashMap<>(coefs);
                weighing.values().removeIf(ExactRatio::isZero);
                coefs = weighing;
                break;
            }
        }
        coefs = InTheOrderGiven.map(coefs);
    }

    public static <A> LinearForm<A> constant(ExactRatio c) {
        return new LinearForm<>(c, Map.of());
    }

    public static <A> LinearForm<A> atom(A a) {
        return new LinearForm<>(ExactRatio.ZERO, Map.of(a, ExactRatio.ONE));
    }

    /**
     * {@code weight · a}, for a weight the caller has in hand.
     *
     * <p>Built and not multiplied: an atom is one of nothing else, so scaling it is naming the
     * weight, and there is no arithmetic in it for a number to have no representation in.
     */
    public static <A> LinearForm<A> weighing(A a, ExactRatio weight) {
        return weight.isZero() ? constant(ExactRatio.ZERO) : new LinearForm<>(ExactRatio.ZERO, Map.of(a, weight));
    }

    /**
     * {@code a - b}.
     *
     * <p>Built and not subtracted, for the reason {@link #weighing} gives: the weights are one and
     * minus one, and an atom against itself is nothing. No number is added to another, so this is
     * total where {@link #minus} answers.
     */
    public static <A> LinearForm<A> difference(A a, A b) {
        if (a.equals(b)) {
            return constant(ExactRatio.ZERO);
        }
        return new LinearForm<>(ExactRatio.ZERO, two(a, ExactRatio.ONE, b, ExactRatio.ONE.negated()));
    }

    /**
     * {@code a + b}, built like {@link #difference}. An atom with itself is twice it.
     */
    public static <A> LinearForm<A> sumOfAtoms(A a, A b) {
        if (a.equals(b)) {
            return weighing(a, ExactRatio.of(2));
        }
        return new LinearForm<>(ExactRatio.ZERO, two(a, ExactRatio.ONE, b, ExactRatio.ONE));
    }

    private static <A> Map<A, ExactRatio> two(A a, ExactRatio ofA, A b, ExactRatio ofB) {
        Map<A, ExactRatio> out = new LinkedHashMap<>();
        out.put(a, ofA);
        out.put(b, ofB);
        return out;
    }

    /**
     * {@code a - c}, for a constant the caller has in hand.
     *
     * <p>Built like {@link #weighing}: a form with nothing but an atom in it has nought for its
     * constant, and nought minus {@code c} is {@code c} negated, which no number is far enough
     * from.
     */
    public static <A> LinearForm<A> atomMinusConstant(A a, ExactRatio c) {
        return new LinearForm<>(c.negated(), Map.of(a, ExactRatio.ONE));
    }

    /**
     * The sum of {@code forms}, or which way the exact arithmetic could not hold it — the same
     * answer for the same forms in whatever order they are handed.
     *
     * <p>Every weight an atom has in any of them is added at once ({@link ExactRatio#sum}), and the
     * constants likewise. Added as a run of {@link #plus}, two weights of one atom far apart in
     * scale would fail where they met even where a third cancels one of them, so the answer would
     * turn on which form came first. Where the weights of several atoms cannot be held, more room
     * answers the sum only where it answers every one of them.
     */
    public static <A> ExactAnswer<LinearForm<A>> sum(List<LinearForm<A>> forms) {
        List<ExactRatio> constants = new ArrayList<>();
        Map<A, List<ExactRatio>> weights = new LinkedHashMap<>();
        for (LinearForm<A> each : forms) {
            constants.add(each.constant);
            each.coefs.forEach((atom, weight) ->
                    weights.computeIfAbsent(atom, _ -> new ArrayList<>()).add(weight));
        }
        Set<UnheldNumber> unheld = EnumSet.noneOf(UnheldNumber.class);
        ExactRatio constant = ExactRatio.ZERO;
        switch (ExactRatio.sum(constants)) {
            case ExactAnswer.Held<ExactRatio> held -> constant = held.value();
            case ExactAnswer.Unheld<ExactRatio> not -> unheld.add(not.why());
        }
        Map<A, ExactRatio> coefs = new LinkedHashMap<>();
        for (Map.Entry<A, List<ExactRatio>> each : weights.entrySet()) {
            switch (ExactRatio.sum(each.getValue())) {
                case ExactAnswer.Held<ExactRatio> held -> {
                    if (!held.value().isZero()) {
                        coefs.put(each.getKey(), held.value());
                    }
                }
                case ExactAnswer.Unheld<ExactRatio> not -> unheld.add(not.why());
            }
        }
        if (!unheld.isEmpty()) {
            return ExactAnswer.unheld(UnheldNumber.ofAll(unheld));
        }
        return ExactAnswer.held(new LinearForm<>(constant, coefs));
    }

    /**
     * This form with each atom read as the form {@code each} answers for it, weighed as the atom
     * was — or null where one of them reads as none, or the exact arithmetic cannot hold the sum.
     * The pieces are added at once ({@link #sum}), so the answer does not turn on which atom was
     * read first.
     */
    public <B> LinearForm<B> over(Function<A, LinearForm<B>> each) {
        List<LinearForm<B>> parts = new ArrayList<>();
        parts.add(constant(constant));
        for (Map.Entry<A, ExactRatio> one : coefs.entrySet()) {
            LinearForm<B> read = each.apply(one.getKey());
            LinearForm<B> weighed = read == null ? null : read.times(one.getValue()).orNull();
            if (weighed == null) {
                return null;
            }
            parts.add(weighed);
        }
        return sum(parts).orNull();
    }

    /**
     * The sum, or which way the exact arithmetic could not hold it.
     *
     * <p>A model's own decimals can put a constant or a coefficient of one side far enough apart in
     * scale from the other that the exact sum has no representation. That is an answer of this and
     * not an absence: a reader that has no word for it says so with {@link ExactAnswer#orNull}, which
     * reads as this being no form the reader can reason with, and a reader that has one (the
     * reading of a comparison) says which. Where every term named is a constant, that is this
     * compiler declining to fold one, and the model's own arithmetic aborts wherever it runs.
     */
    public ExactAnswer<LinearForm<A>> plus(LinearForm<A> o) {
        Map<A, ExactRatio> m = new LinkedHashMap<>(coefs);
        for (Map.Entry<A, ExactRatio> each : o.coefs.entrySet()) {
            ExactRatio mine = m.get(each.getKey());
            if (mine == null) {
                m.put(each.getKey(), each.getValue());
                continue;
            }
            switch (mine.plus(each.getValue())) {
                case ExactAnswer.Held<ExactRatio> held -> m.put(each.getKey(), held.value());
                case ExactAnswer.Unheld<ExactRatio> unheld -> {
                    return ExactAnswer.unheld(unheld.why());
                }
            }
        }
        return constant.plus(o.constant).flatMap(summed -> {
            m.values().removeIf(ExactRatio::isZero);
            return ExactAnswer.held(new LinearForm<>(summed, m));
        });
    }

    public LinearForm<A> negate() {
        Map<A, ExactRatio> m = new LinkedHashMap<>();
        coefs.forEach((k, v) -> m.put(k, v.negated()));
        return new LinearForm<>(constant.negated(), m);
    }

    /**
     * The number {@code other} scaled by is this, or null where no number is — or where the exact
     * arithmetic cannot hold the one that would be. A form of no atom is a multiple of nothing
     * here: every constant is a multiple of every other but nought, and that says nothing of where
     * either is nought.
     */
    public ExactRatio multipleOf(LinearForm<A> other) {
        if (coefs.isEmpty() || !coefs.keySet().equals(other.coefs.keySet())) {
            return null;
        }
        A some = coefs.keySet().iterator().next();
        ExactRatio k = coefs.get(some).dividedBy(other.coefs.get(some)).orNull();
        return k != null && equals(other.times(k).orNull()) ? k : null;
    }

    /** The difference, or which way the exact arithmetic could not hold it — see {@link #plus},
     *  which a difference is the sum of the negation of. */
    public ExactAnswer<LinearForm<A>> minus(LinearForm<A> o) {
        return plus(o.negate());
    }

    /**
     * The form with its numbers spelled the way a reader is shown them.
     *
     * <p>Written out rather than left to the record, because this reaches a document: a decision
     * table names a condition by the form it compares. An exact ratio says the plain shape of the
     * number and a report wants the decimal wherever one is the number exactly, which is what
     * {@link ExactRatio#spelled} answers — a coefficient of four fifths reads {@code 0.8} in a
     * document that has always said {@code 0.8}.
     *
     * <p>In one order whichever order the form was built in. What this holds is a mapping, so a
     * form written {@code 6b + 3a} and one written {@code 3a + 6b} are one form — and a reader
     * shown them as they happen to be held would be shown two things about one value. Sorted by
     * the name of the position, for the reason {@link CanonicalForm#toString} sorts.
     */
    @Override
    public String toString() {
        StringBuilder out = new StringBuilder();
        writtenAs(String::valueOf).forEach(out::append);
        return out.toString();
    }

    /**
     * The form as an author would write it: each number weighed, by the name it is written as, in
     * the order of the names, and the constant last where there is one or nothing else.
     */
    public String asAnAuthorWritesIt() {
        StringBuilder out = new StringBuilder();
        byName(String::valueOf).forEach(each -> {
            ExactRatio weight = each.getValue();
            boolean below = weight.signum() < 0;
            ExactRatio size = below ? weight.negated() : weight;
            out.append(out.isEmpty() ? (below ? "-" : "") : below ? " - " : " + ")
                    .append(size.equals(ExactRatio.ONE) ? "" : size.spelled() + " * ")
                    .append(each.getKey());
        });
        if (!constant.isZero() || out.isEmpty()) {
            boolean below = constant.signum() < 0;
            ExactRatio size = below ? constant.negated() : constant;
            out.append(out.isEmpty() ? (below ? "-" : "") : below ? " - " : " + ")
                    .append(size.spelled());
        }
        return out.toString();
    }

    /**
     * What {@link #toString} writes, as the pieces it is written from in order: the text around the
     * positions, and each position as {@code named} names it — one entry for each position, in the
     * order of the names. Named by {@link String#valueOf} the pieces write {@link #toString}; a
     * reader that holds a position's name some other way that is ordered as its text is (a spelling
     * held as pieces) is handed the same text without the names written out, and from the one
     * definition of how a form is written.
     */
    public <N extends Comparable<? super N>> List<Object> writtenAs(Function<? super A, N> named) {
        List<Map.Entry<N, ExactRatio>> byName = byName(named);
        List<Object> out = new ArrayList<>(3 * byName.size() + 2);
        out.add("LinearForm[constant=" + constant.spelled() + ", coefs={");
        boolean first = true;
        for (Map.Entry<N, ExactRatio> each : byName) {
            if (!first) {
                out.add(", ");
            }
            out.add(each.getKey());
            out.add("=" + each.getValue().spelled());
            first = false;
        }
        out.add("}]");
        return out;
    }

    /**
     * Each position this weighs, as {@code named} names it, with its weight, in the order of the
     * names: one entry for each position, two positions of one name each kept. A name says how a
     * position is written and not which it is, and a table keyed by it keeps one of any two written
     * alike; those two are each said, in the order the form holds them.
     */
    private <N extends Comparable<? super N>> List<Map.Entry<N, ExactRatio>> byName(
            Function<? super A, N> named) {
        List<Map.Entry<N, ExactRatio>> out = new ArrayList<>(coefs.size());
        coefs.forEach((atom, coef) -> out.add(Map.entry(named.apply(atom), coef)));
        out.sort(Map.Entry.comparingByKey());
        return out;
    }

    /**
     * This form scaled by a constant {@code k} (a scalar multiply), or which way a number scaled has
     * no representation — the same answer {@link #plus} gives, for the same reason.
     */
    public ExactAnswer<LinearForm<A>> times(ExactRatio k) {
        if (k.isZero()) {
            return ExactAnswer.held(constant(ExactRatio.ZERO));
        }
        return k.equals(ExactRatio.ONE) ? ExactAnswer.held(this)
                : scaledBy(coef -> coef.times(k), constant.times(k));
    }

    /**
     * This form times {@code other}, where one of the two is a constant and the product is the
     * other scaled by it ({@link #times}) — or null where both weigh an atom, since a product of two
     * unknowns is no form over them.
     *
     * <p>Two answers that are not one: null is that the product is no form, which nothing about the
     * numbers would change, and an unheld answer is that it is a form one of whose numbers the host
     * could not hold. A reader saying why there is no form says which.
     */
    public ExactAnswer<LinearForm<A>> productWith(LinearForm<A> other) {
        if (coefs.isEmpty()) {
            return other.times(constant);
        }
        return other.coefs.isEmpty() ? times(other.constant) : null;
    }

    /**
     * This form over a constant {@code k}, each number divided by it and not multiplied by its
     * reciprocal — the reciprocal of a number at the least exponent has none, and its quotient by
     * itself is one. Or which way a number divided has no representation.
     *
     * @throws ArithmeticException where {@code k} is zero
     */
    public ExactAnswer<LinearForm<A>> dividedBy(ExactRatio k) {
        return k.equals(ExactRatio.ONE) ? ExactAnswer.held(this)
                : scaledBy(coef -> coef.dividedBy(k), constant.dividedBy(k));
    }

    /**
     * {@code this rel 0} said again of this form divided by what it weighs {@code atom} by, so
     * that it weighs that atom by one — the relation turned round where the weight is below
     * nought. Or which way a number divided has no representation.
     *
     * <p>What a reader does that has to see {@code 2 * c >= 2 * n}, {@code -c <= -n} and
     * {@code n <= c} as one statement about {@code c}. The constant of the answer, negated, is
     * where {@code atom} stands to the rest.
     *
     * @throws IllegalArgumentException where this does not weigh {@code atom}, or weighs it by
     *         nought, which is weighing it by nothing: there is no statement about it to make
     */
    public ExactAnswer<Stated<A>> weighingOne(A atom, Rel rel) {
        ExactRatio weight = coefs.get(atom);
        if (weight == null || weight.isZero()) {
            throw new IllegalArgumentException(this + " does not weigh " + atom);
        }
        return dividedBy(weight).map(scaled ->
                new Stated<>(scaled, rel.scaledBySign(weight.signum())));
    }

    /**
     * {@code form rel 0}.
     *
     * @param form what is compared with nought
     * @param rel  how it stands to nought
     */
    public record Stated<A>(LinearForm<A> form, Rel rel) {}

    /** This form with every number of it a whole number the host writes, or null where one of
     *  them is no whole number or one whose digits the host holds no place for. */
    public WholeForm<A> overWholeNumbers() {
        BigInteger whole = constant.wholeOrNull();
        if (whole == null) {
            return null;
        }
        Map<A, BigInteger> weights = new LinkedHashMap<>();
        for (Map.Entry<A, ExactRatio> each : coefs.entrySet()) {
            BigInteger weight = each.getValue().wholeOrNull();
            if (weight == null) {
                return null;
            }
            weights.put(each.getKey(), weight);
        }
        return new WholeForm<>(whole, weights);
    }

    /** The one atom this weighs and what it weighs it by, or null where it weighs none or more
     *  than one. The constant is not asked about: {@code 2 * x + 3} weighs one atom. */
    public Map.Entry<A, ExactRatio> loneTerm() {
        return coefs.size() == 1 ? coefs.entrySet().iterator().next() : null;
    }

    /** The one atom this weighs, or null where it weighs none or more than one ({@link #loneTerm}
     *  without the weight). */
    public A loneAtom() {
        Map.Entry<A, ExactRatio> term = loneTerm();
        return term == null ? null : term.getKey();
    }

    private ExactAnswer<LinearForm<A>> scaledBy(
            Function<ExactRatio, ExactAnswer<ExactRatio>> scale, ExactAnswer<ExactRatio> constantScaled) {
        Map<A, ExactRatio> scaled = new LinkedHashMap<>();
        for (Map.Entry<A, ExactRatio> each : coefs.entrySet()) {
            switch (scale.apply(each.getValue())) {
                case ExactAnswer.Held<ExactRatio> held -> scaled.put(each.getKey(), held.value());
                case ExactAnswer.Unheld<ExactRatio> unheld -> {
                    return ExactAnswer.unheld(unheld.why());
                }
            }
        }
        return constantScaled.flatMap(held -> ExactAnswer.held(new LinearForm<>(held, scaled)));
    }
}
