package souther.compiler.meaning;

import souther.compiler.check.HowAValueIsMade;
import souther.compiler.hash.ValueHash;
import souther.compiler.identity.MadeOfParts;
import souther.compiler.inputs.ApplicationsOn;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.types.BindingId;
import souther.compiler.types.CaseSelector;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.Type;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a dependency was asked about, as what tells two askings apart.
 *
 * <p>Beside {@link DecisionSubject} and not the same question. A subject is what a row controls —
 * what it writes a value at, or stands a dependency in for — and that is what makes a distinction
 * one an author can write a row against. An argument does not have to be controlled to be known: a
 * body asking one dependency about a number it wrote asks one question, however many times it
 * writes it, and the answer is the same answer.
 *
 * <p>Held as one type, a call about anything a row does not control had no identity at all, so two
 * askings about one written number were two columns of a table that tells them apart nowhere — the
 * occurrence doing identity's work, which is what a decision column exists to stop.
 *
 * <p>And an argument that is neither a subject nor a form of numbers is a value the model works
 * out, which is the value it is by what works it out of which values ({@link WorkedOut}).
 *
 * <p>Which value it is, is what tells one from another. How it is {@link #spelled} is for a report
 * to name it by, and two values may be spelled alike.
 */
public sealed interface DecisionArgument {

    /** What a report names this by. */
    String spelled();

    /** Something a row controls: a position it writes at, or an answer it stands in for. */
    record OfASubject(DecisionSubject subject) implements DecisionArgument {

        public OfASubject {
            if (subject == null) {
                throw new IllegalArgumentException("an argument of a subject is some subject");
            }
        }

        @Override
        public String spelled() {
            return subject.spelled();
        }

        @Override
        public String toString() {
            return spelled();
        }
    }

    /**
     * A number the model settles whoever runs it, or works out of the numbers a row writes.
     *
     * <p>The value and not what was written: {@code 42} and an expression this compiler folds to
     * {@code 42} ask one question, and a column apiece for them would be the spelling telling them
     * apart.
     */
    record OfNumbers(LinearForm<NumericTerm> form) implements DecisionArgument {

        public OfNumbers {
            if (form == null) {
                throw new IllegalArgumentException("a number argument is some number");
            }
        }

        /** The number {@code value}. */
        public static OfNumbers of(ExactRatio value) {
            return new OfNumbers(LinearForm.constant(value));
        }

        @Override
        public String spelled() {
            return form.asAnAuthorWritesIt();
        }

        @Override
        public String toString() {
            return spelled();
        }
    }

    /**
     * What works a value out, apart from the values it is worked out of: two that are equal work
     * out one value of the same values.
     */
    sealed interface WhatWorksItOut {

        /** As any reader of a value tells it ({@link HowAValueIsMade}). */
        record AnyValue(HowAValueIsMade how) implements WhatWorksItOut {}

        /** A value of the newtype {@code type}, where what holds it may hold one of another that
         *  wraps the same. */
        record StandingAs(Type type) implements WhatWorksItOut {}

        /** A choice by a truth. */
        record ByATruth() implements WhatWorksItOut {}

        /** A choice by which case a value is, as the cases each arm answers for, in the order of
         *  the arms; empty for one that answers for the rest. */
        record ByItsCase(List<Optional<List<CaseSelector>>> arms) implements WhatWorksItOut {

            public ByItsCase {
                arms = List.copyOf(arms);
            }
        }

        /** A choice by whether a value is built, as the rule each arm of a refusal answers for;
         *  empty for one that answers for the rest. */
        record ByWhatRefusesIt(List<Optional<String>> arms) implements WhatWorksItOut {

            public ByWhatRefusesIt {
                arms = List.copyOf(arms);
            }
        }

        /** A function of values of {@code given}. */
        record AFunctionOf(List<Type> given) implements WhatWorksItOut {

            public AFunctionOf {
                given = List.copyOf(given);
            }
        }

        /** What is bound inside the value itself, as the {@code nth} name there is. */
        record BoundInside(int nth) implements WhatWorksItOut {}

        /** A name for one of the values this is made of, or of what each of them holds: which one
         *  is told by the name. */
        record OneOfThem(BindingId name) implements WhatWorksItOut {}

        /** What may come out otherwise when it is asked again, as the evaluation it is: of the
         *  construct {@code of}, on the applications {@code on}. Empty for what the model writes
         *  as none. */
        record OneEvaluation(Optional<ModelOccurrence> of, ApplicationsOn on)
                implements WhatWorksItOut {}
    }

    /**
     * A value the model works out of others: what works it out, and the values it is worked out of,
     * each as an argument is — a position or an answer as the subject it is, a value handed or
     * given as that value.
     *
     * <p>A row stands the dependency in whatever it was asked, and which evaluation it is tells the
     * answer from every other ({@link InjectedAnswer}); so what this has to do is say the question
     * and not tell evaluations apart. Two askings in one evaluation that are two questions — a
     * closure handed each of the values a list was written with — differ in a value this is made of.
     *
     * <p>The values are a graph, one read twice being one value, so two of these are held against
     * each other as such ({@link MadeOfParts}) and one is spelled with each value it is made of
     * written out once.
     */
    final class WorkedOut implements DecisionArgument {

        private static final MadeOfParts<DecisionArgument> BY_PARTS = new MadeOfParts<>() {

            @Override
            public List<DecisionArgument> parts(DecisionArgument of) {
                return of instanceof WorkedOut made ? made.parts : List.of();
            }

            @Override
            public boolean isAPair(DecisionArgument of) {
                return false;
            }

            @Override
            public boolean alikeButForTheirParts(DecisionArgument one, DecisionArgument other) {
                return one instanceof WorkedOut mine
                        ? other instanceof WorkedOut theirs && mine.hash == theirs.hash
                                && mine.isMadeAs(theirs)
                        : one.equals(other);
            }
        };

        private final String word;
        private final WhatWorksItOut how;
        private final List<DecisionArgument> parts;
        private final int hash;

        /**
         * The value {@code how} works out of {@code parts}.
         *
         * @param word what a report calls {@code how}, which tells no two values apart
         * @param how   what works the value out
         * @param parts the values it is worked out of
         */
        public WorkedOut(String word, WhatWorksItOut how, List<DecisionArgument> parts) {
            this.word = Objects.requireNonNull(word, "what works a value out is called something");
            this.how = Objects.requireNonNull(how, "a value worked out is worked out some way");
            this.parts = List.copyOf(parts);
            this.hash = ValueHash.ofItsParts(WorkedOut.class, how.hashCode(),
                    this.parts.hashCode());
        }

        /** The values this is worked out of. */
        public List<DecisionArgument> parts() {
            return parts;
        }

        /** Whether this is worked out as {@code other} is, whatever each is worked out of. */
        public boolean isMadeAs(WorkedOut other) {
            return how.equals(other.how) && parts.size() == other.parts.size();
        }

        @Override
        public String spelled() {
            return spelled(Collections.newSetFromMap(new IdentityHashMap<>()));
        }

        private String spelled(Set<WorkedOut> written) {
            if (parts.isEmpty()) {
                return word;
            }
            return word + (written.add(this) ? parts.stream()
                    .map(each -> each instanceof WorkedOut made ? made.spelled(written)
                            : each.spelled())
                    .collect(Collectors.joining(", ", "[", "]")) : "[..]");
        }

        @Override
        public boolean equals(Object other) {
            return this == other
                    || (other instanceof WorkedOut that && BY_PARTS.alike(this, that));
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public String toString() {
            return spelled();
        }
    }
}
