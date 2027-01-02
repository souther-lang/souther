package souther.compiler.check;

import net.unit8.notation199x.pattern.CodePoints;
import souther.compiler.cst.CstLexer;
import souther.compiler.hash.SaysWhatStandsForIt;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.semantics.AnswerAspect;
import souther.compiler.semantics.CodePointClass;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.types.BinOp;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What the invariant-discharge check names a value by — the identity two writings of one value
 * share, and the whole of what a fact set knows about which value it is talking about.
 *
 * <p>A value, not a rendering of one. Two terms are the same term when they are built the same way
 * out of the same parts, and that is the only thing that makes them the same. This was a string
 * before, written by concatenating the parts' own strings, and the encoding was not injective: a
 * list of one string element {@code a", "b} and a list of two elements {@code ["a", "b"]} wrote one
 * key, so a guard about the first discharged a clause about the second. Nothing here can spell one
 * value the way another spells itself, because nothing here spells anything.
 *
 * <p>Equality is structural. {@link Terms} hands every term it builds through an interner, so two
 * writings of one value are usually one object and the comparison stops at the first line — but that
 * is an optimisation and not the contract. A term built without going through that interner, or
 * through another one, is equal to its twin all the same, which is what lets one reading be compared
 * against another.
 *
 * <p>The hash is computed once, when the term is built, out of the hashes its parts already carry.
 * A chain of terms is a graph and not a tree — a name read twice is one value read twice — so a hash
 * that walked the parts at every ask would cost what writing the parts out used to cost, which is
 * the thing that made the string form of this hold a name for each shape rather than the shape.
 *
 * <p>Equality of an {@code ==} between two values does not depend on which was written first, so
 * that shape holds its two parts as a pair with no order. Every other shape is ordered.
 */
final class Term {

    /** How a term is built. What a shape means is what {@link Terms} builds it for; this says only
     * which shapes are told apart, and what each carries beside its parts ({@link Payload}). */
    enum Shape {
        /** A place: a binding and the fields read from it. */
        AT(Payload.of(Location.class)),
        /** A parameter of a closure, named by where it is bound rather than by which binding it is. */
        BOUND(Payload.of(At.class)),
        /** Fields read off a term that is not a place. */
        ON(Payload.of(FieldPath.class)),
        INT(Payload.of(Long.class)),
        DECIMAL(Payload.of(BigDecimal.class)),
        STRING(Payload.of(String.class)),
        BOOL(Payload.of(Boolean.class)),
        UNIT(Payload.of(TypeSymbol.class)),
        /** Arithmetic negation. */
        NEG(Payload.none()),
        /**
         * The place a value takes in the order an enumeration declares its cases in, or the places
         * the elements of a container take.
         *
         * <p>A case may be listed by two enumerations that place it differently, and a value is the
         * value it is whichever of them it stands as. So what is above what, and what is the
         * greatest of some, is said of the places and not of the values: over the values, the two
         * enumerations' answers would be one term.
         */
        PLACED(Payload.of(TypeSymbol.class)),
        /** The denial of a condition. */
        NOT(Payload.none()),
        /** An {@code ==}, whose two parts are unordered. */
        EQ(Payload.none()),
        /** Any other operator, over its two operands in the order written. */
        OP(Payload.of(BinOp.class)),
        LIST(Payload.none()),
        /** A list written with no elements, at its type: two empty lists of two element types are
         *  two values, as two empty optionals are. */
        EMPTY_LIST(Payload.of(Type.class)),
        TUPLE(Payload.none()),
        /** One element of a tuple, by index. */
        PART(Payload.of(Integer.class)),
        /** A conditional, over its condition and its two branches. */
        CHOICE(Payload.none()),
        /** A closure, over the number of parameters it binds and its body. */
        CLOSURE(Payload.of(Integer.class)),
        /** A construction, over the values its fields are given in declaration order. */
        BUILT(Payload.of(Built.class)),
        /** A call, over its arguments. */
        CALLED(Payload.of(ValueName.class)),
        /**
         * One evaluation, told apart from every other by the { EvaluationId} it holds and not by
         * anything about its shape.
         *
         * <p>The one nominal atom. Everything else here is structural all the way down, which is what
         * makes two writings of one value one term; a value nothing may share needs a leaf that is
         * equal to nothing but itself, and it needs to be a leaf of this same algebra so that what is
         * built over it composes. { length(E)} written twice is one term because { CALLED}
         * interns over its children and the child is the one atom both times.
         */
        EVALUATION(Payload.of(EvaluationId.class)),
        /** A value given to an optional position. */
        SOME(Payload.none()),
        /**
         * What a present optional holds, read where an arm has opened one.
         *
         * <p>The one operation that takes a value apart here, and it is not a projection algebra: an
         * optional's carrier is the only case whose binding is a different value from the value it was
         * read out of, so this is that one case and nothing more general. Everything else a
         * {@code match} opens binds the value it was given.
         */
        HELD(Payload.none()),
        /** The empty optional, at the type of the position it fills. */
        NONE(Payload.of(souther.compiler.types.Type.class)),
        /**
         * The value one case of a union carries, over the value that union is.
         *
         * <p>For an operation answering its result as a case of a union rather than as a number:
         * the call is one value and the number its success carries is another, and naming the two
         * alike would file everything said about either under one key. {@link #HELD} is the same
         * shape for the one case the language builds itself, and this is the general one — held
         * apart because an optional's carrier is a case of a type this compiler declares and can
         * cancel against the {@code Some} that built it, and a union's case is neither.
         *
         * <p>Not every case result takes this. Where an operation's value case carries what some
         * arithmetic computes, the value is named by that arithmetic rather than by the case it
         * arrived at — the {@code Int} of {@code Int.truncatingDivide(a, b)} is the truncating
         * quotient of the two and is filed as one (spec §invariant-discharge-arithmetic).
         */
        OPENED(Payload.of(souther.compiler.types.Type.class)),
        /**
         * A value a walk hands its step, read where that walk is being proved about.
         *
         * <p>Named against the walk and by which parameter it arrives on, because that is what makes
         * it one value. The step's parameters are bindings, and two readings of one walk bind them
         * twice — a walk is keyed by what it is written over, with the step's binders normalised, so
         * the very same walk arrives with different bindings and is one atom. An accumulator named by
         * its binding was then two values under one name, which is what the check refuses to hold.
         *
         * <p>And by the walk, not only by the position: two walks in one body each hand their step an
         * accumulator, and they are two values.
         */
        HANDED(Payload.of(Integer.class)),
        /** A value opened, over the scrutinee and each arm's body. */
        MATCHED(Payload.listOf(Payload.listOf(Payload.of(TypeSymbol.class)))),
        /** An attempted construction, over what it builds and what each of its departures answers. */
        ATTEMPTED(Payload.listOf(Payload.of(String.class))),
        /**
         * How many elements of a container are one value, or how many of its keys, over the
         * container and the value.
         *
         * <p>A number and not the truth of a membership, because it is what two laws of the library
         * meet at: that a container holds a value is some element of it being the value, and how
         * many an insert answers is one more where none is. Named by what it counts, so the guard
         * asking whether a set holds a value and the insert of that value into it are about one
         * number.
         */
        HOW_MANY_ARE(Payload.of(AddsWhatItDoesNotHold.Of.class)),
        /**
         * How many elements of one container another holds — among its elements, or among its
         * keys — over the two: how many an intersection of them holds, and what adding to either
         * moves by no more than what was added.
         */
        HOW_MANY_ARE_IN(Payload.of(AddsWhatItDoesNotHold.Of.class)),
        /**
         * How many elements of a container come out on the holding side of an aspect — each
         * element itself, over the container alone, or what a closure answers of each, over the
         * container and the closure.
         *
         * <p>What some element meeting a statement is, read as a number: some element meets it
         * exactly where this is above nought. Named by what it counts, so {@code List.any(p, xs)}
         * and what {@code List.filter(p, xs)} holds are about one number.
         */
        HOW_MANY_MEET(Payload.of(AnswerAspect.class)),
        /**
         * How many different values the elements of a container come to — the elements or their
         * keys as the payload says, over the container alone, or what a closure answers of each,
         * over the container and the closure.
         */
        HOW_MANY_DIFFERENT(Payload.of(AddsWhatItDoesNotHold.Of.class)),
        /**
         * How many the elements of a container hold, added up over all of them — each element, over
         * the container alone, or what a closure answers of each, over the container and the
         * closure.
         */
        SUM_OF_SIZES(Payload.of(CountedBy.class)),
        /**
         * What the elements of a list come to when the accumulation the payload names is carried
         * over all of them, over the list.
         *
         * <p>Not the call. A library sum answers an {@code Int} where its total is one and ends the
         * run where it is not, so the call's value is a number of its type; this is the exact
         * number, which the call answers wherever it answers. Held apart, a sum of the elements of
         * two lists is the exact sums added whether or not either list's own sum is a number the
         * type holds.
         */
        EXACT_TOTAL(Payload.of(ValueName.class)),
        /** How many of the code points of a string are in a class, over the string. */
        CODE_POINTS(Payload.of(CodePointClass.class));

        private final Payload payload;

        Shape(Payload payload) {
            this.payload = payload;
        }

        /** What a term of this shape carries beside its parts. */
        Payload payload() {
            return payload;
        }
    }

    /**
     * What a shape carries beside its parts, said as something a walk can read.
     *
     * <p>Written here because {@link #of} is an {@code Object} and an {@code Object} states nothing:
     * a hash taken of one is taken of whatever that value's own class does, and the values a term is
     * made of have to be values for the hash to be one. So the shapes say what they carry, and
     * {@link #hashOf} says how each kind of thing is taken — the two together are what makes the
     * whole of a term's hash a function of the term.
     *
     * <p>A list says what its elements are rather than being one class, since a class does not carry
     * its element type and an element is where the walk would otherwise stop.
     */
    sealed interface Payload {

        /**
         * Whether {@code value} is what this says a shape carries.
         *
         * <p>Asked of every term as it is built, under assertions. What a shape carries is written
         * down so that a walk can prove nothing a term is hashed from is hashed by its identity, and
         * a walk over what was written proves that of the shapes as written — so if the writing and
         * the building come apart, what is proved is a set of types nothing builds. The building is
         * what settles it, and this is where the two meet.
         */
        boolean holds(Object value);

        /** A shape whose parts are the whole of it. */
        record Nothing() implements Payload {

            @Override
            public boolean holds(Object value) {
                return value == null;
            }
        }

        /** A value of {@code type}, or of one of the types {@code type} permits. */
        record OfType(Class<?> type) implements Payload {

            @Override
            public boolean holds(Object value) {
                return type.isInstance(value);
            }
        }

        /** A list of {@code element}. */
        record OfList(Payload element) implements Payload {

            @Override
            public boolean holds(Object value) {
                if (!(value instanceof List<?> values)) {
                    return false;
                }
                for (Object each : values) {
                    if (!element.holds(each)) {
                        return false;
                    }
                }
                return true;
            }
        }

        static Payload none() {
            return new Nothing();
        }

        static Payload of(Class<?> type) {
            return new OfType(type);
        }

        static Payload listOf(Payload element) {
            return new OfList(element);
        }
    }

    /** What a shape holds beside its parts: a location, a written value, an operator, the name of an
     * operation, the type and fields of a construction. Compared by its own equality. */
    private final Object of;
    private final Shape shape;
    private final List<Term> parts;
    private final int hash;

    /**
     * What stands for {@link #of} in the one order ({@link #textOf}), written the first time an
     * ordering compares this term by it and read from here after.
     *
     * <p>Held by the term because the term is what is compared again: a walk sorts its terms one pair
     * at a time, each pair in an ordering of its own, so one term is compared with many others and
     * what it carries would be written out again for every one of them. Written when first asked
     * rather than when the term is made, since most terms are never put in an order. Two threads
     * that both find it unwritten write the same text, so either one's is the term's.
     *
     * <p>Outside the term's identity, as an answer worked out later and kept beside it is: it is
     * written from {@link #of}, which the identity reads.
     */
    private volatile String carriedText;


    /**
     * How a term's hash is mixed with the hashes of its parts.
     *
     * <p>An odd number, and not a small one. A term that reads one part twice folds that part in
     * twice, so the multiplier decides what a chain of those does to the hash it carries up: with
     * {@code 31}, a part folded twice contributes {@code 32} times what the level under it did, and
     * thirty-two is two to the fifth — seven links of that shift every bit of the hash out, and from
     * there every link of the chain hashes alike. The chain is exactly what {@link Terms} builds when
     * a body names a value and reads it twice, so the terms that collided were the ones the sharing
     * is for.
     */
    private static final int MIX = 0x9E3779B1;

    /**
     * How the value under a payload is taken into a term's hash.
     *
     * <p>Asked of a class rather than written into one switch body, so that the walk which proves the
     * payload types are all taken by value reads the same answer the hash reads. A rule stated in a
     * place a test cannot ask is a rule a test can only copy.
     */
    enum Rule {
        /** Its own hash. The platform's own scalars and nothing else: every other class is taken
         *  apart, so that what a hash of it reads is walked rather than trusted. */
        ITS_OWN_HASH,
        /** Its name: an enum constant's own hash is its identity and is drawn afresh each run. */
        AN_ENUM_BY_NAME,
        /** Each of its record components, in the order they are declared. */
        ITS_COMPONENTS,
        /** Each of its elements, in order. */
        ITS_ELEMENTS,
        /** Each of its elements, in no order — what a set's own equality reads. */
        ITS_UNORDERED_ELEMENTS,
        /** The one element it holds, or that it holds none. */
        ITS_ELEMENT_IF_ANY,
        /** The value it says stands for it ({@link SaysWhatStandsForIt}). */
        THE_PARTS_IT_NAMES,
        /**
         * The number it keeps, which it worked out from the number of the chain before it and the
         * name read last ({@link FieldPath}). A chain is as long as a chain of declarations, so
         * walking it at each term made one name longer would make naming every name of it cost the
         * square of the chain; and what the kept number is taken from is a chain and a name, which
         * are values, so it is a function of the names and of nothing else, as a walked number is.
         */
        ITS_NAMES,
        /** Nothing here takes a value of this class. */
        NONE_HERE
    }

    /** A class the platform hashes by what the value is. */
    private static final java.util.Set<Class<?>> SCALARS = java.util.Set.of(
            String.class, Long.class, Integer.class, Boolean.class, BigDecimal.class,
            Short.class, Byte.class, Character.class, Double.class, Float.class);

    private static final ClassValue<Rule> RULES = new ClassValue<>() {

        @Override
        protected Rule computeValue(Class<?> type) {
            return ruleOf(type);
        }
    };

    /** How a value of {@code type} is taken. */
    static Rule ruleFor(Class<?> type) {
        return RULES.get(type);
    }

    private static Rule ruleOf(Class<?> type) {
        if (Enum.class.isAssignableFrom(type)) {
            return Rule.AN_ENUM_BY_NAME;
        }
        if (SCALARS.contains(type)) {
            return Rule.ITS_OWN_HASH;
        }
        if (List.class.isAssignableFrom(type)) {
            return Rule.ITS_ELEMENTS;
        }
        if (java.util.Set.class.isAssignableFrom(type)) {
            return Rule.ITS_UNORDERED_ELEMENTS;
        }
        if (type == Optional.class) {
            return Rule.ITS_ELEMENT_IF_ANY;
        }
        if (type == FieldPath.class) {
            return Rule.ITS_NAMES;
        }
        // Asked before the question about records, because a value that keeps the number it is
        // asked for is a class here and may hold its parts in a record all the same: what it says
        // stands for it is the answer either way, and its own components are the field it keeps
        // them in and the number it worked out.
        if (SaysWhatStandsForIt.class.isAssignableFrom(type)) {
            return Rule.THE_PARTS_IT_NAMES;
        }
        // A record given its equality holds it over everything it carries, so its components are
        // what it is. One stating an equality of its own holds it over some of what it carries, and
        // taking the rest in would give two equal values two hashes — so it says which parts stand
        // for it or nothing here takes it.
        if (type.isRecord() && !statesAHashOfItsOwn(type)) {
            return Rule.ITS_COMPONENTS;
        }
        // The library writes this hash by hand, over both of its ends, which are all it carries; so
        // it is what its components are, and taking them in gives equal runs one hash.
        if (type == CodePoints.Range.class) {
            return Rule.ITS_COMPONENTS;
        }
        return Rule.NONE_HERE;
    }

    /**
     * Whether {@code type} says what a value of it hashes to, rather than leaving it to what the
     * value is made of or to which object it is.
     *
     * <p>Read off the modifier, since the hash a record is given is final and one written by hand is
     * not. What it decides is what is left of a record that has not said what stands for it: one
     * stating no hash is what it holds, and following its components is following its hash; one
     * stating a hash states it over some of what it holds, so following the rest would give two
     * equal values two hashes, and nothing here takes it.
     *
     * <p>Which is why a value that keeps the number it is asked for says what stands for it. A hash
     * is not walked into — what such a number is taken from would be the one thing nothing here
     * reads — and naming the value it is over puts that back inside the walk. Asked about the hash
     * and not about the equality: {@link EvaluationId} tells two apart by which object each is, and
     * it is the number a term is built from that this is about.
     */
    private static boolean statesAHashOfItsOwn(Class<?> type) {
        for (java.lang.reflect.Method method : type.getDeclaredMethods()) {
            if (method.getName().equals("hashCode") && method.getParameterCount() == 0) {
                return !java.lang.reflect.Modifier.isFinal(method.getModifiers());
            }
        }
        return false;
    }

    /** How each of a record's components is read, worked out once for the class. */
    private static final ClassValue<java.lang.invoke.MethodHandle[]> ACCESSORS = new ClassValue<>() {

        @Override
        protected java.lang.invoke.MethodHandle[] computeValue(Class<?> type) {
            List<java.lang.reflect.Method> read = readersOf(type);
            java.lang.invoke.MethodHandle[] accessors =
                    new java.lang.invoke.MethodHandle[read.size()];
            java.lang.invoke.MethodHandles.Lookup lookup = java.lang.invoke.MethodHandles.lookup();
            for (int i = 0; i < read.size(); i++) {
                java.lang.reflect.Method accessor = read.get(i);
                accessor.setAccessible(true);
                try {
                    accessors[i] = lookup.unreflect(accessor)
                            .asType(java.lang.invoke.MethodType.methodType(
                                    Object.class, Object.class));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("a " + type.getName() + " does not answer "
                            + accessor.getName(), e);
                }
            }
            return accessors;
        }
    };

    /**
     * How each of what stands for a value of {@code type} is read: the one value it says stands for
     * it, or its record components where it says nothing.
     *
     * <p>A value that names one is read through that one and not through what it holds beside it.
     * Which is what the naming is for: a value keeping the number it is asked for holds that number
     * too, and a number is the one thing a walk proving where numbers come from must not read.
     */
    static List<java.lang.reflect.Method> readersOf(Class<?> type) {
        List<java.lang.reflect.Method> read = new ArrayList<>();
        try {
            if (SaysWhatStandsForIt.class.isAssignableFrom(type)) {
                read.add(type.getMethod("standsFor"));
                return read;
            }
            for (java.lang.reflect.RecordComponent component : type.getRecordComponents()) {
                read.add(component.getAccessor());
            }
            return read;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(type.getName() + " does not answer what it says stands"
                    + " for it", e);
        }
    }

    /**
     * The hash of a value a shape carries, which is a function of that value and of nothing else.
     *
     * <p>The one place a term's hash meets something that is not a term. What is wanted of it is not
     * a good hash but a hash of the value: {@code Object.hashCode} tells an object from every other
     * and says nothing about what it holds, and on HotSpot the number it answers is drawn from a
     * sequence held per thread — so a term hashed through one is hashed by when its class was first
     * asked, which is a fact about the run and not about the program. An enum is that case wearing a
     * value's clothes, since {@code Enum.hashCode} is {@code Object}'s and cannot be replaced.
     *
     * <p>What is refused is refused here rather than left to answer wrongly. A payload nothing above
     * knows how to take is a shape carrying something this algebra was never extended to, and the
     * only thing it could do quietly is hash it by its identity.
     */
    static int hashOf(Object value) {
        if (value == null) {
            return 0;
        }
        Class<?> type = value.getClass();
        return switch (ruleFor(type)) {
            case ITS_OWN_HASH -> value.hashCode();
            case AN_ENUM_BY_NAME -> ((Enum<?>) value).name().hashCode();
            case ITS_COMPONENTS, THE_PARTS_IT_NAMES -> componentsOf(value, type);
            case ITS_ELEMENTS -> elementsOf((List<?>) value);
            case ITS_UNORDERED_ELEMENTS -> unorderedOf((java.util.Set<?>) value);
            case ITS_ELEMENT_IF_ANY -> optionalOf((Optional<?>) value);
            case ITS_NAMES -> value.hashCode();
            case NONE_HERE -> throw new IllegalStateException(
                    "nothing says what a term hashed from a " + type.getName() + " is hashed from");
        };
    }

    /**
     * The one order a walk of several terms takes them in.
     *
     * <p><b>The same walk the hash takes, compared instead of added up.</b> What a term is told
     * apart by is its shape, what that shape carries and its parts, and {@link #hashOf} already says
     * how each kind of carried thing is read without ever reaching which object it is. So the order
     * is read off the same places — the shape, then what it carries, then its parts one by one — and
     * two terms that are equal come out level here for the same reason they are hashed alike.
     *
     * <p><b>Compared, and never written out.</b> A term is a graph and not a tree: a value named
     * twice by the value before it, over a chain of them, is one part read twice at each link.
     * Written out, what stands for such a term doubles at each link; compared, each pair of parts is
     * compared once ({@link Ordering}) and the comparison is as long as the graph.
     *
     * <p><b>And not off {@link #rendered}.</b> That is for a person: it drops what the algebra tells
     * two apart by — an evaluation renders as what was written and where, and two evaluations of one
     * line in one place are two values. A walk put in an order by renderings would take such a pair
     * for one term and weigh one of them twice and the other never.
     *
     * <p><b>Weaker than equality, and said so.</b> What a value names as standing for it is only
     * ever something its equality agrees with ({@link SaysWhatStandsForIt}), so two terms written
     * alike here are not thereby one term. That is the whole of what an order may be built on, and
     * where the gap is reached it is refused rather than chosen through — see
     * {@link souther.compiler.numeric.CanonicalForm#entriesIn}.
     */
    static int inOneOrder(Term one, Term other) {
        return new Ordering().compare(one, other);
    }

    /**
     * One comparison of two terms, holding what each pair of their parts came to.
     *
     * <p>Held by identity, since a part read twice is one object read twice, and for one comparison
     * and not beyond it. Two terms built by two interners are equal and not the same object, and a
     * pair of them is compared once however many places the graph reaches it from.
     */
    private static final class Ordering {

        private final Map<Term, Map<Term, Integer>> compared = new IdentityHashMap<>();

        /** How many terms one term is compared with, as far as a table need be sized for: the
         *  default holds sixty-four places, and a term is mostly compared with one other. */
        private static final int AGAINST_ONE = 1;

        int compare(Term one, Term other) {
            if (one == other) {
                return 0;
            }
            // What two terms differ in at once is asked of them and not held: only a pair that
            // has to be told apart by its parts is reached again from other places.
            int by = one.shape.name().compareTo(other.shape.name());
            if (by != 0) {
                return by;
            }
            by = one.carriedText().compareTo(other.carriedText());
            if (by != 0) {
                return by;
            }
            Map<Term, Integer> against = compared.computeIfAbsent(one,
                    _ -> new IdentityHashMap<>(AGAINST_ONE));
            Integer known = against.get(other);
            if (known == null) {
                known = comparedByParts(one, other);
                against.put(other, known);
            }
            return known;
        }

        private int comparedByParts(Term one, Term other) {
            counted();
            List<Term> these = inOrder(one);
            List<Term> those = inOrder(other);
            for (int at = 0; at < Math.min(these.size(), those.size()); at++) {
                int by = compare(these.get(at), those.get(at));
                if (by != 0) {
                    return by;
                }
            }
            return Integer.compare(these.size(), those.size());
        }

        /** The parts in the order they are compared in. An equality is between two values and not
         *  from one to the other, so its two are taken in one order however they were built — the
         *  same thing the hash does by adding them. */
        private List<Term> inOrder(Term term) {
            if (term.shape != Shape.EQ) {
                return term.parts;
            }
            Term first = term.parts.get(0);
            Term second = term.parts.get(1);
            return compare(first, second) <= 0 ? term.parts : List.of(second, first);
        }
    }

    /** Where a test in this package counts the pairs of parts an equality or an ordering compares,
     *  and null everywhere else. What a comparison answers does not say how many pairs it
     *  compared to answer. */
    static long[] COUNTING_PAIRS;

    private static void counted() {
        long[] counting = COUNTING_PAIRS;
        if (counting != null) {
            counting[0]++;
        }
    }

    /** {@link #carriedText}, written now if no ordering has asked for it before. */
    private String carriedText() {
        String text = carriedText;
        if (text == null) {
            text = textOf(of);
            carriedText = text;
        }
        return text;
    }

    /** What stands for a value a shape carries, taken the way {@link #hashOf} takes it. */
    private static String textOf(Object value) {
        if (value == null) {
            return "";
        }
        Class<?> type = value.getClass();
        return switch (ruleFor(type)) {
            case ITS_OWN_HASH -> value.toString();
            case AN_ENUM_BY_NAME -> ((Enum<?>) value).name();
            case ITS_COMPONENTS, THE_PARTS_IT_NAMES -> componentTextOf(value, type);
            case ITS_ELEMENTS -> elementTextOf((List<?>) value);
            case ITS_UNORDERED_ELEMENTS -> unorderedTextOf((java.util.Set<?>) value);
            case ITS_ELEMENT_IF_ANY -> optionalTextOf((Optional<?>) value);
            case ITS_NAMES -> elementTextOf(((FieldPath) value).names());
            case NONE_HERE -> throw new IllegalStateException(
                    "nothing says what a term carrying a " + type.getName() + " is walked by");
        };
    }

    private static String componentTextOf(Object value, Class<?> type) {
        StringBuilder sb = new StringBuilder(type.getName()).append('{');
        for (java.lang.invoke.MethodHandle accessor : ACCESSORS.get(type)) {
            try {
                sb.append(textOf((Object) accessor.invokeExact(value))).append(';');
            } catch (Throwable e) {
                throw new IllegalStateException("a " + type.getName() + " does not answer one of"
                        + " what it holds", e);
            }
        }
        return sb.append('}').toString();
    }

    private static String elementTextOf(List<?> values) {
        StringBuilder sb = new StringBuilder("[");
        for (Object value : values) {
            sb.append(textOf(value)).append(';');
        }
        return sb.append(']').toString();
    }

    /** What a set holds, written so that the answer does not depend on the order it hands them over
     *  in — which is what its own equality reads, the same reason {@link #unorderedOf} adds them. */
    private static String unorderedTextOf(java.util.Set<?> values) {
        List<String> each = new java.util.ArrayList<>();
        values.forEach(value -> each.add(textOf(value)));
        each.sort(null);
        return each.toString();
    }

    /** What a set holds, taken so that the answer does not depend on the order it hands them over
     *  in — which is what its own equality reads, and a hash that read more would give two equal
     *  sets two hashes. */
    private static int unorderedOf(java.util.Set<?> values) {
        int h = values.size();
        for (Object value : values) {
            int each = hashOf(value);
            h += each ^ (each >>> 16);
        }
        return h;
    }

    /** Which record it is and what it holds. The class is taken in because two records holding alike
     *  are two values, and a term carrying either is told apart by nothing else here. */
    private static int componentsOf(Object value, Class<?> type) {
        int h = type.getName().hashCode();
        for (java.lang.invoke.MethodHandle accessor : ACCESSORS.get(type)) {
            try {
                h = h * MIX + hashOf((Object) accessor.invokeExact(value));
            } catch (Throwable e) {
                throw new IllegalStateException("a " + type.getName() + " does not answer one of"
                        + " what it holds", e);
            }
        }
        return h;
    }

    /** What {@link #elementsOf} gives the list of the one element {@code value} holds, or of none,
     *  without making the list. */
    private static int optionalOf(Optional<?> value) {
        return value.isPresent() ? MIX + hashOf(value.get()) : 0;
    }

    /** What {@link #elementTextOf} gives the list of the one element {@code value} holds, or of
     *  none, without making the list. */
    private static String optionalTextOf(Optional<?> value) {
        return value.isPresent() ? "[" + textOf(value.get()) + ";]" : "[]";
    }

    private static int elementsOf(List<?> values) {
        int h = values.size();
        for (Object value : values) {
            h = h * MIX + hashOf(value);
        }
        return h;
    }

    private Term(Shape shape, Object of, List<Term> parts) {
        assert shape.payload().holds(of) : shape + " is written as carrying " + shape.payload()
                + " and was built with " + (of == null ? "nothing" : of.getClass().getName());
        this.shape = shape;
        this.of = of;
        this.parts = List.copyOf(parts);
        int h = hashOf(shape) * MIX + hashOf(of);
        h = h * MIX + this.parts.size();
        if (shape == Shape.EQ) {
            // an equality is between two values and not from one to the other
            h = h * MIX + (this.parts.get(0).hash + this.parts.get(1).hash);
        } else {
            for (Term part : this.parts) {
                h = h * MIX + part.hash;
            }
        }
        // A last mix, so that what a level carries up depends on its high bits as well as its low
        // ones: without it a hash the multiplier only ever shifts left says less the deeper it goes.
        this.hash = h ^ (h >>> 16);
    }

    Shape shape() {
        return shape;
    }

    /** The operation this term is a call of, or null where it is no call. */
    ValueName calledOperation() {
        return shape == Shape.CALLED ? (ValueName) of : null;
    }

    /** Whether {@code part} is this term or stands anywhere within it. A term is a graph, so each
     *  is asked once; terms are interned, so a part is the very instance it is looked for as. */
    boolean holds(Term part) {
        return holds(part, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private boolean holds(Term part, Set<Term> asked) {
        if (this == part) {
            return true;
        }
        if (!asked.add(this)) {
            return false;
        }
        for (Term each : parts) {
            if (each.holds(part, asked)) {
                return true;
            }
        }
        return false;
    }

    /** The answer of a closure of one parameter, or null where this is no such closure: the
     *  parameter count is what the payload of a closure says, and a body is the one part of it
     *  however many parameters it has. */
    Term answerOfAClosureOfOneParameter() {
        return shape == Shape.CLOSURE && Integer.valueOf(1).equals(of) ? parts.getFirst() : null;
    }

    /**
     * Whether this is a closure of one parameter that answers what it is handed as it is. Counting
     * what such a closure answers of each element is counting the elements, so a count that names
     * it names the same number as one that names none.
     */
    boolean answersWhatItIsHanded() {
        return shape == Shape.CLOSURE && Integer.valueOf(1).equals(of)
                && parts.getFirst().shape == Shape.BOUND
                && new At(0, 0).equals(parts.getFirst().of);
    }

    /**
     * What a statement over whole numbers is about, and the numbers it holds of: {@code subject}
     * is the value the statement compares, which is the parameter of the closure or how many it
     * holds.
     */
    record StatementOverWholeNumbers(Term subject, WholeNumberRuns runs) {}

    /**
     * What a closure of one parameter answers true of, where it compares one thing about its
     * parameter to whole numbers written out, joined and denied as it likes — or null where it is
     * anything else.
     */
    StatementOverWholeNumbers statementOverWholeNumbers() {
        if (shape != Shape.CLOSURE || !Integer.valueOf(1).equals(of)) {
            return null;
        }
        Term[] subject = new Term[1];
        WholeNumberRuns runs = parts.getFirst().runsOfAStatement(subject);
        return runs == null || subject[0] == null ? null
                : new StatementOverWholeNumbers(subject[0], runs);
    }

    /** The parameter of a closure, or how many it holds. */
    private boolean canBeComparedToWholeNumbers() {
        return (shape == Shape.BOUND && new At(0, 0).equals(of))
                || (shape == Shape.CALLED && parts.size() == 1 && parts.getFirst().isTheParameter()
                && DefaultBoundOperationFacts.get().answersHowManyItHolds(calledOperation()));
    }

    private boolean isTheParameter() {
        return shape == Shape.BOUND && new At(0, 0).equals(of);
    }

    private Long writtenWholeNumber() {
        return shape == Shape.INT ? (Long) of : null;
    }

    /** Whether {@code side} is what a statement compares, the first comparison deciding it: every
     *  comparison after is of that one, or the statement is about two things. */
    private static boolean isTheSubject(Term[] subject, Term side) {
        if (subject[0] == null && side.canBeComparedToWholeNumbers()) {
            subject[0] = side;
        }
        return side.equals(subject[0]);
    }

    /**
     * The whole numbers this statement holds of, reading only through what joins and denies
     * statements — a closure inside one has a parameter of its own, which is not the parameter of
     * this one — and recording in {@code subject} the one thing it compares.
     */
    private WholeNumberRuns runsOfAStatement(Term[] subject) {
        return switch (shape) {
            case BOOL -> (Boolean) of ? WholeNumberRuns.EVERY : WholeNumberRuns.NONE;
            case NOT -> {
                WholeNumberRuns denied = parts.getFirst().runsOfAStatement(subject);
                yield denied == null ? null : denied.others();
            }
            case EQ -> {
                boolean numberFirst = parts.get(0).writtenWholeNumber() != null;
                Long number = parts.get(numberFirst ? 0 : 1).writtenWholeNumber();
                yield number == null || !isTheSubject(subject, parts.get(numberFirst ? 1 : 0))
                        ? null : WholeNumberRuns.standing(Rel.EQ, ExactRatio.of(number));
            }
            case CHOICE -> {
                WholeNumberRuns when = parts.get(0).runsOfAStatement(subject);
                WholeNumberRuns then = parts.get(1).runsOfAStatement(subject);
                WholeNumberRuns otherwise = parts.get(2).runsOfAStatement(subject);
                yield when == null || then == null || otherwise == null ? null
                        : when.and(then).or(when.others().and(otherwise));
            }
            case OP -> {
                if (of == BinOp.LT) {
                    Term left = parts.get(0);
                    Term right = parts.get(1);
                    if (right.writtenWholeNumber() != null && isTheSubject(subject, left)) {
                        yield WholeNumberRuns.standing(Rel.LT,
                                ExactRatio.of(right.writtenWholeNumber()));
                    }
                    yield left.writtenWholeNumber() != null && isTheSubject(subject, right)
                            ? WholeNumberRuns.standing(Rel.GT,
                                    ExactRatio.of(left.writtenWholeNumber())) : null;
                }
                ConditionJoin join = ConditionJoin.of((BinOp) of).orElse(null);
                WholeNumberRuns left = join == null ? null : parts.get(0).runsOfAStatement(subject);
                WholeNumberRuns right = join == null ? null : parts.get(1).runsOfAStatement(subject);
                yield left == null || right == null ? null
                        : join == ConditionJoin.BOTH ? left.and(right) : left.or(right);
            }
            default -> null;
        };
    }

    /**
     * What a closure of one parameter answers of what it is handed, as a form of the fields it
     * reads off it — the value itself where the fields are none — or null where this is no such
     * closure, or what it answers is no such form.
     *
     * <p>Read off how the closure was built: its parameter is the one bound nearest it, and the
     * fields read off a bound value are one chain ({@link Interner#on}), so {@code .a.b} and
     * {@code x -> x.a.b} come back as the same two fields.
     */
    LinearForm<List<String>> formAClosureOfOneAnswers() {
        if (shape != Shape.CLOSURE || !Integer.valueOf(1).equals(of)) {
            return null;
        }
        return parts.getFirst().formOfWhatIsHanded();
    }

    /** {@link #formAClosureOfOneAnswers} of the body of the closure. */
    private LinearForm<List<String>> formOfWhatIsHanded() {
        return switch (shape) {
            case BOUND -> new At(0, 0).equals(of) ? LinearForm.atom(List.of()) : null;
            case ON -> parts.getFirst().shape == Shape.BOUND
                    && new At(0, 0).equals(parts.getFirst().of)
                    ? LinearForm.atom(fields().names()) : null;
            case INT -> LinearForm.constant(ExactRatio.of((Long) of));
            case DECIMAL -> LinearForm.constant(ExactRatio.of((BigDecimal) of));
            case NEG -> {
                LinearForm<List<String>> operand = parts.getFirst().formOfWhatIsHanded();
                yield operand == null ? null : operand.negate();
            }
            case OP -> {
                LinearForm<List<String>> left = parts.get(0).formOfWhatIsHanded();
                LinearForm<List<String>> right = parts.get(1).formOfWhatIsHanded();
                if (left == null || right == null) {
                    yield null;
                }
                ExactAnswer<LinearForm<List<String>>> out = switch ((BinOp) of) {
                    case ADD -> left.plus(right);
                    case SUB -> left.minus(right);
                    case MUL -> left.productWith(right);
                    default -> null;
                };
                yield out instanceof ExactAnswer.Held<LinearForm<List<String>>>(var held)
                        ? held : null;
            }
            default -> null;
        };
    }

    /** The text this term is written as, or null where it is no written text. */
    String writtenText() {
        return shape == Shape.STRING ? (String) of : null;
    }

    /** What this construction gave {@code field}, or null where it is no construction or gave no
     *  field of that name. */
    Term givenTo(String field) {
        if (shape != Shape.BUILT) {
            return null;
        }
        int at = ((Built) of).fields().indexOf(field);
        return at < 0 ? null : parts.get(at);
    }

    /**
     * The whole number this term comes to where it is written whole numbers added, subtracted,
     * multiplied or negated — or null where it is anything else, or the number is out of what an
     * {@code Int} holds.
     *
     * <p>What it comes to and not how it is spelled: {@code 1000} and {@code 100 * 10} are one
     * number, and a reader asking which divisor a remainder is by is asking the first. Read off the
     * term and never built into it, since a term that was made one thing when it was written and
     * another when it was read would be two derivations of one value.
     */
    Long foldedWholeNumber() {
        BigInteger folded = foldedWhole();
        return folded == null || folded.bitLength() >= Long.SIZE ? null : folded.longValueExact();
    }

    /** The same, in a number wide enough to hold every step, which is out of range only at the
     *  end. */
    private BigInteger foldedWhole() {
        return switch (shape) {
            case INT -> BigInteger.valueOf((Long) of);
            case NEG -> {
                BigInteger operand = parts.getFirst().foldedWhole();
                yield operand == null ? null : operand.negate();
            }
            case OP -> {
                BigInteger left = parts.get(0).foldedWhole();
                BigInteger right = parts.get(1).foldedWhole();
                if (left == null || right == null) {
                    yield null;
                }
                yield switch ((BinOp) of) {
                    case ADD -> left.add(right);
                    case SUB -> left.subtract(right);
                    case MUL -> left.multiply(right);
                    default -> null;
                };
            }
            default -> null;
        };
    }

    @Override
    public int hashCode() {
        return hash;
    }

    /**
     * Structural, as the type says. Two terms built by two interners are two graphs, and a part read
     * twice in one is read twice in the other, so each pair of parts is compared once for the whole
     * question and a pair found equal is not asked again.
     */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Term term)) {
            return false;
        }
        // Answered before the table of pairs is made: most questions end at the same term or at a
        // difference the term carries on its face, and a table made for each of them is most of
        // what this costs.
        if (term == this) {
            return true;
        }
        if (differsOnItsFace(this, term)) {
            return false;
        }
        // Terms one interner made out of the same parts hold those parts as the same instances, so
        // there is nothing for a table of pairs to remember. A term with no parts is the commonest.
        return hasTheSamePartsAs(term) || same(this, term, new IdentityHashMap<>());
    }

    /** Whether each part of this is the very instance at its place in {@code other}. */
    private boolean hasTheSamePartsAs(Term other) {
        for (int at = 0; at < parts.size(); at++) {
            if (parts.get(at) != other.parts.get(at)) {
                return false;
            }
        }
        return true;
    }

    /** Whether two terms are told apart by what each carries, without looking at their parts. */
    private static boolean differsOnItsFace(Term one, Term other) {
        return other.hash != one.hash || other.shape != one.shape
                || !Objects.equals(other.of, one.of)
                || other.parts.size() != one.parts.size();
    }

    private static boolean same(Term one, Term other, Map<Term, Map<Term, Boolean>> met) {
        if (one == other) {
            return true;
        }
        if (differsOnItsFace(one, other)) {
            return false;
        }
        Map<Term, Boolean> against = met.computeIfAbsent(one, _ -> new IdentityHashMap<>());
        Boolean known = against.get(other);
        if (known != null) {
            return known;
        }
        counted();
        boolean answer;
        if (one.shape == Shape.EQ) {
            List<Term> a = one.parts;
            List<Term> b = other.parts;
            answer = (same(a.get(0), b.get(0), met) && same(a.get(1), b.get(1), met))
                    || (same(a.get(0), b.get(1), met) && same(a.get(1), b.get(0), met));
        } else {
            answer = true;
            for (int at = 0; at < one.parts.size() && answer; at++) {
                answer = same(one.parts.get(at), other.parts.get(at), met);
            }
        }
        against.put(other, answer);
        return answer;
    }

    /**
     * Whether this stands on one evaluation and nothing else this check can read — the atom itself,
     * or a field read off one.
     *
     * <p>Such a term names a value, which is what lets a guard or a declaration speak about it; it
     * says nothing at all on its own. The two used to be one answer, because a value with no
     * structure to read had no name either, and a reader could take having a name as evidence that
     * something was readable. Now it is not evidence, and the readers that used it that way ask this.
     */
    boolean standsOnAnEvaluation() {
        return switch (shape) {
            case EVALUATION -> true;
            case ON, HELD, HANDED -> parts.get(0).standsOnAnEvaluation();
            default -> false;
        };
    }

    String rendered() {
        StringBuilder sb = new StringBuilder();
        switch (shape) {
            case AT, BOUND -> sb.append(of);
            case EVALUATION -> sb.append(of);
            case ON -> sb.append(parts.get(0).rendered()).append(path());
            case INT, DECIMAL, BOOL -> sb.append(of);
            case STRING -> sb.append(CstLexer.literalOf((String) of));
            case UNIT -> sb.append(of);
            case NEG -> sb.append('-').append(parts.get(0).rendered());
            case PLACED -> sb.append("placed(").append(parts.get(0).rendered()).append(", ")
                    .append(of).append(')');
            case NOT -> sb.append('!').append(parts.get(0).rendered());
            case EQ -> sb.append('(').append(parts.get(0).rendered()).append(" == ")
                    .append(parts.get(1).rendered()).append(')');
            case OP -> sb.append('(').append(parts.get(0).rendered()).append(' ').append(of)
                    .append(' ').append(parts.get(1).rendered()).append(')');
            case LIST -> joined(sb.append('['), ", ").append(']');
            case EMPTY_LIST -> sb.append("[]");
            case TUPLE -> joined(sb.append('('), ", ").append(')');
            case PART -> sb.append(parts.get(0).rendered()).append('.').append(of);
            case CHOICE -> joined(sb.append("if("), ", ").append(')');
            case CLOSURE -> joined(sb.append("\\").append(of).append('('), ", ").append(')');
            case BUILT -> {
                Built built = (Built) of;
                sb.append(built.type()).append('{');
                for (int i = 0; i < parts.size(); i++) {
                    sb.append(i == 0 ? "" : ", ").append(built.fields().get(i)).append('=')
                            .append(parts.get(i).rendered());
                }
                sb.append('}');
            }
            case CALLED -> joined(sb.append(((ValueName) of).name()).append('('), ", ").append(')');
            case SOME -> sb.append("Some(").append(parts.get(0).rendered()).append(')');
            case HELD -> sb.append("held(").append(parts.get(0).rendered()).append(')');
            case HANDED -> sb.append("handed(").append(parts.get(0).rendered()).append(", ")
                    .append(of).append(')');
            case NONE -> sb.append("None:").append(of);
            case OPENED -> sb.append("opened(").append(parts.get(0).rendered()).append(", ")
                    .append(souther.compiler.types.Type.show((souther.compiler.types.Type) of))
                    .append(')');
            case MATCHED -> joined(sb.append("match("), ", ").append(')');
            case ATTEMPTED -> joined(sb.append("attempt("), ", ").append(')');
            case HOW_MANY_ARE -> sb.append("howManyAre(").append(parts.get(1).rendered())
                    .append(", ").append(parts.get(0).rendered()).append(", ").append(of)
                    .append(')');
            case HOW_MANY_ARE_IN -> sb.append("howManyAreIn(").append(parts.get(0).rendered())
                    .append(", ").append(parts.get(1).rendered()).append(", ").append(of)
                    .append(')');
            case HOW_MANY_MEET -> joined(sb.append("howManyMeet(").append(of).append(", "), ", ")
                    .append(')');
            case HOW_MANY_DIFFERENT ->
                    joined(sb.append("howManyDifferent(").append(of).append(", "), ", ")
                            .append(')');
            case SUM_OF_SIZES -> joined(sb.append("sumOfSizes(").append(of).append(", "), ", ")
                    .append(')');
            case EXACT_TOTAL -> sb.append("exact ").append(((ValueName) of).name()).append('(')
                    .append(parts.get(0).rendered()).append(')');
            case CODE_POINTS -> sb.append("codePoints(").append(parts.get(0).rendered())
                    .append(", ").append(of).append(')');
        }
        return sb.toString();
    }

    private StringBuilder joined(StringBuilder sb, String between) {
        for (int i = 0; i < parts.size(); i++) {
            sb.append(i == 0 ? "" : between).append(parts.get(i).rendered());
        }
        return sb;
    }

    private String path() {
        StringBuilder sb = new StringBuilder();
        for (String field : fields().names()) {
            sb.append('.').append(field);
        }
        return sb.toString();
    }

    /**
     * How this reads where a person is shown one — a report, a log, this compiler's own tests.
     *
     * <p>What it renders as says nothing about what it is. Two terms rendering alike are not thereby
     * one term, and nothing here reads a rendering back: that is what the string form of this was,
     * and it is why an escaping bug in it could make one value out of two.
     */
    @Override
    public String toString() {
        return rendered();
    }

    /** The type a construction builds and the fields it gives values to, in the order the parts hold
     * those values. */
    record Built(TypeSymbol type, List<String> fields) {

        Built {
            fields = List.copyOf(fields);
        }
    }

    /**
     * What counts a container and what counts each of its elements or each answer of a closure
     * over them, either null where nothing counts it. What a sum of sizes carries is a function of
     * these as much as of the terms it is over, so they are part of which sum it is.
     */
    record CountedBy(ValueName whole, ValueName each) {

        @Override
        public String toString() {
            return whole + "/" + each;
        }
    }

    /** Where a closure's parameter is bound: which closure down from here, and which parameter. */
    record At(int depth, int index) {

        @Override
        public String toString() {
            return "#" + depth + "." + index;
        }
    }

    private FieldPath fields() {
        return (FieldPath) of;
    }

    // --- how terms are built -------------------------------------------------------------------

    /**
     * Terms this analysis has built, each under the one instance of it that stands for it.
     *
     * <p>Sharing, not identity. Two writings of one value are equal terms whether or not they were
     * built here; going through this makes the comparison stop at the first line and makes the hash
     * a term already carries the one its parts are hashed from. One of these lives as long as the
     * reading that fills it.
     */
    static final class Interner {

        private final Map<Term, Term> shared = new HashMap<>();

        /**
         * The term {@link #shared} holds for a shape, what it carries and parts that are these very
         * instances, so that a question asked again in the same words is answered without making
         * the term to look it up by.
         *
         * <p>Only an accelerator. A question it does not know — parts that are equal and not the
         * same, an equality with its sides the other way round — is answered by {@link #shared},
         * which is where the term stands for its value, and then remembered here.
         */
        private final Map<AsAsked, Term> asked = new HashMap<>();

        private Term of(Shape shape, Object of, List<Term> parts) {
            AsAsked question = new AsAsked(shape, of, parts);
            Term known = asked.get(question);
            if (known != null) {
                return known;
            }
            Term made = new Term(shape, of, parts);
            Term had = shared.putIfAbsent(made, made);
            Term answer = had != null ? had : made;
            asked.put(new AsAsked(shape, of, made.parts), answer);
            return answer;
        }

        /**
         * A shape, what it carries and its parts, told apart from another by the very instances the
         * parts are.
         *
         * <p>The hash is taken from the hashes the parts already carry, and from the carried value's
         * own, which agrees with the equality that is read of it. It is not the hash of a term and
         * nothing is ordered by it: it places a question in a table that is looked into and never
         * walked.
         */
        private static final class AsAsked {

            private final Shape shape;

            private final Object of;

            private final List<Term> parts;

            private final int hash;

            AsAsked(Shape shape, Object of, List<Term> parts) {
                this.shape = shape;
                this.of = of;
                this.parts = parts;
                int h = shape.name().hashCode() * MIX + Objects.hashCode(of);
                for (int at = 0; at < parts.size(); at++) {
                    h = h * MIX + parts.get(at).hash;
                }
                this.hash = h;
            }

            @Override
            public int hashCode() {
                return hash;
            }

            @Override
            public boolean equals(Object other) {
                if (!(other instanceof AsAsked question)) {
                    return false;
                }
                if (question.hash != hash || question.shape != shape
                        || !Objects.equals(question.of, of)
                        || question.parts.size() != parts.size()) {
                    return false;
                }
                for (int at = 0; at < parts.size(); at++) {
                    if (question.parts.get(at) != parts.get(at)) {
                        return false;
                    }
                }
                return true;
            }
        }

        /** The place {@code where} is. */
        Term at(Location where) {
            return of(Shape.AT, where, List.of());
        }

        /** A closure's parameter, by where it is bound. */
        Term bound(int depth, int index) {
            return of(Shape.BOUND, new At(depth, index), List.of());
        }

        /**
         * {@code base} with {@code fields} read off it, or {@code base} where none are.
         *
         * <p>One chain and not a chain of chains: fields read off something that already has fields
         * read off it are the one path, so a value reached a field at a time and the same value
         * reached all at once are one term.
         *
         * <p>Which holds of a place too. A place is a root and the fields read from it ({@link
         * Shape#AT}), so reading one more field off it is that same root with a longer path, and not
         * a path over a term that happens to be a place. Reading a value's fields does not decide
         * which value it is, so the two spellings of {@code x.a} — the whole chain asked at once, and
         * {@code a} read off what {@code x} is — are one term. Without it a reader that builds a
         * chain from the root's own identity and a reader that builds it from the location answer
         * differently about one value, which is the identity question given two authorities.
         */
        Term on(Term base, FieldPath fields) {
            if (fields.isEmpty()) {
                return base;
            }
            if (base.shape == Shape.AT) {
                Location where = (Location) base.of;
                return at(new Location(where.root(), where.fields().then(fields)));
            }
            if (base.shape == Shape.ON) {
                return of(Shape.ON, base.fields().then(fields), base.parts);
            }
            return of(Shape.ON, fields, List.of(base));
        }

        /** {@link #on(Term, FieldPath)}, the fields written out. */
        Term on(Term base, List<String> fields) {
            return on(base, FieldPath.of(fields));
        }

        Term written(long value) {
            return of(Shape.INT, value, List.of());
        }

        Term written(BigDecimal value) {
            return of(Shape.DECIMAL, value, List.of());
        }

        Term written(String value) {
            return of(Shape.STRING, value, List.of());
        }

        Term written(boolean value) {
            return of(Shape.BOOL, value, List.of());
        }

        Term unit(TypeSymbol data) {
            return of(Shape.UNIT, data, List.of());
        }

        Term negated(Term operand) {
            return of(Shape.NEG, null, List.of(operand));
        }

        /** The place {@code value} takes in the order {@code enumeration} declares its cases in. */
        Term placed(TypeSymbol enumeration, Term value) {
            return of(Shape.PLACED, enumeration, List.of(value));
        }

        /** The denial of {@code condition}, and of a denial the condition itself. */
        Term not(Term condition) {
            return condition.shape == Shape.NOT ? condition.parts.get(0)
                    : of(Shape.NOT, null, List.of(condition));
        }

        /**
         * The operator over its two operands, in the order written.
         *
         * <p>Knows nothing about comparisons and refuses one. What a comparison of two values comes
         * to is decided from what it placed and reaches here as a statement
         * ({@link #comparison}); an operator arriving here is what is left, which is arithmetic,
         * a join of two conditions, or a concatenation. Answered here as well, the six ways to
         * compare two values would be read a second time out of the operator, below the point where
         * what they state was already settled.
         */
        Term operator(BinOp op, Term left, Term right) {
            if (op.compares()) {
                throw new IllegalArgumentException(
                        "what a comparison names is decided from what it placed: " + op);
            }
            return of(Shape.OP, op, List.of(left, right));
        }

        /**
         * The term {@code canonical} names.
         *
         * <p>Two clauses comparing the same two terms are one term however the author reached for
         * the comparison, which matters wherever the comparison is not the whole condition — only
         * there can the denial not be carried by the polarity instead. What each spelling states is
         * the claim's answer, and this says which term states it.
         */
        Term comparison(CanonicalComparison<Term> canonical) {
            return canonical.expressedAs(asTerms);
        }

        private final AsTerms asTerms = new AsTerms();

        /** Which term a canonical statement is written as. */
        private final class AsTerms implements CanonicalComparison.Expression<Term, Term> {

            /** Whose two parts are unordered, because which side of an equality a value was written
             *  on says nothing about it ({@link Shape#EQ}). */
            @Override
            public Term theSameValue(Term left, Term right) {
                return of(Shape.EQ, null, List.of(left, right));
            }

            /** The one order the terms are written in, so a comparison written the other way round
             *  is the same term with its two operands exchanged. */
            @Override
            public Term below(Term left, Term right) {
                return of(Shape.OP, BinOp.LT, List.of(left, right));
            }

            @Override
            public Term denied(Term statement) {
                return not(statement);
            }
        }

        Term list(List<Term> elements) {
            return elements.isEmpty() ? emptyList(Type.EMPTY_LIST)
                    : of(Shape.LIST, null, elements);
        }

        /** A list written with no elements, held at its type as {@link #none} is: an empty list
         *  of whole numbers and one of decimals are two values, and what is worked out over them —
         *  the sum of none of them — is a whole number for one and a decimal for the other. */
        Term emptyList(Type type) {
            return of(Shape.EMPTY_LIST, type, List.of());
        }

        Term tuple(List<Term> elements) {
            return of(Shape.TUPLE, null, elements);
        }

        Term part(Term tuple, int index) {
            return of(Shape.PART, index, List.of(tuple));
        }

        Term choice(Term condition, Term then, Term els) {
            return of(Shape.CHOICE, null, List.of(condition, then, els));
        }

        Term closure(int params, Term body) {
            return of(Shape.CLOSURE, params, List.of(body));
        }

        /** A construction, over what each field is given in declaration order. */
        Term built(TypeSymbol type, List<String> fields, List<Term> values) {
            return of(Shape.BUILT, new Built(type, fields), values);
        }

        /** A call to {@code operation} over its arguments — which is what a size taken of a container
         * is, so a guard's size and a clause's size meet as one value rather than as two spellings
         * that have to keep agreeing. */
        Term called(ValueName operation, List<Term> args) {
            return of(Shape.CALLED, operation, args);
        }

        /** The value one evaluation answered. Equal to itself and to nothing else, because an
         * { EvaluationId} is. */
        Term evaluated(EvaluationId where) {
            return of(Shape.EVALUATION, where, List.of());
        }

        /**
         * The call {@code operation} over {@code args} where this has built one before, and null
         * where it has not.
         *
         * <p>Recognised and not made. A reader asking what was said about a size wants the term a
         * clause already named it by; answering with a fresh one would put a term nothing has spoken
         * about where an answer was expected.
         */
        Term calledIfBuilt(ValueName operation, List<Term> args) {
            Term known = asked.get(new AsAsked(Shape.CALLED, operation, args));
            if (known != null) {
                return known;
            }
            return shared.get(new Term(Shape.CALLED, operation, args));
        }

        /** A value given to an optional position. */
        Term some(Term value) {
            return of(Shape.SOME, null, List.of(value));
        }

        /**
         * What the present optional {@code optional} holds.
         *
         * <p>What a value was built out of is what taking it apart answers: an optional written as
         * {@code Some(v)} holds {@code v}, so opening it names {@code v} and not a value of its own.
         * Stated here beside the building of it, because a constructor and what undoes it are one
         * fact and holding them apart is holding it twice.
         */
        Term held(Term optional) {
            if (optional.shape == Shape.SOME) {
                return optional.parts.get(0);
            }
            return of(Shape.HELD, null, List.of(optional));
        }

        /** What the walk {@code walk} hands its step on parameter {@code param}. */
        Term handed(Term walk, int param) {
            return of(Shape.HANDED, param, List.of(walk));
        }

        /** The empty optional. Held at the type of the position, since the absent value of one
         * optional is not the absent value of another. */
        Term none(souther.compiler.types.Type type) {
            return of(Shape.NONE, type, List.of());
        }

        /** The value the case carrying {@code carries} opens out of {@code value}. Held at the type
         * the case carries, since two cases of one union are two values. */
        Term opened(Term value, souther.compiler.types.Type carries) {
            return of(Shape.OPENED, carries, List.of(value));
        }

        /** A value opened: the scrutinee, and what each arm answers, under the cases that arm takes.
         * An arm's binding is a parameter of the arm, keyed by where it is bound as a closure's is. */
        Term matched(Term scrutinee, List<List<TypeSymbol>> cases, List<Term> arms) {
            List<Term> parts = new ArrayList<>();
            parts.add(scrutinee);
            parts.addAll(arms);
            return of(Shape.MATCHED, List.copyOf(cases), parts);
        }

        /** An attempted construction: what it builds, what its success answers, and what each of its
         * departures answers, under the clauses those departures name. */
        Term attempted(Term built, List<String> clauses, List<Term> answers) {
            List<Term> parts = new ArrayList<>();
            parts.add(built);
            parts.addAll(answers);
            return of(Shape.ATTEMPTED, List.copyOf(clauses), parts);
        }

        /** How many elements of {@code container}, or keys where {@code of} says, are
         *  {@code value}. */
        Term howManyAre(Term container, Term value, AddsWhatItDoesNotHold.Of of) {
            return of(Shape.HOW_MANY_ARE, of, List.of(container, value));
        }

        /** How many elements of {@code counted} {@code holder} holds, among its elements or among
         *  its keys as {@code of} says. */
        Term howManyAreIn(Term counted, Term holder, AddsWhatItDoesNotHold.Of of) {
            return of(Shape.HOW_MANY_ARE_IN, of, List.of(counted, holder));
        }

        /** How many elements of {@code container} come out on the holding side of {@code aspect}:
         *  each element itself where {@code closure} is null, and otherwise what it answers of
         *  each. */
        Term howManyMeet(Term container, Term closure, AnswerAspect aspect) {
            return of(Shape.HOW_MANY_MEET, aspect, ofEach(container, closure));
        }

        /** How many different values the elements of {@code container} come to: the elements or
         *  their keys as {@code of} says where {@code closure} is null, and otherwise what it
         *  answers of each. */
        Term howManyDifferent(Term container, Term closure, AddsWhatItDoesNotHold.Of of) {
            return of(Shape.HOW_MANY_DIFFERENT, of, ofEach(container, closure));
        }

        /** How many the elements of {@code container} hold, added up: each element where
         *  {@code closure} is null, and otherwise what it answers of each. */
        Term sumOfSizes(Term container, Term closure, CountedBy countedBy) {
            return of(Shape.SUM_OF_SIZES, countedBy, ofEach(container, closure));
        }

        /** What {@code operation}, a sum or a product, comes to over all of the elements of
         *  {@code list}, as the exact number and not as the answer of a call. */
        Term exactTotal(ValueName operation, Term list) {
            return of(Shape.EXACT_TOTAL, operation, List.of(list));
        }

        /** How many of the code points of {@code string} are in {@code counted}. */
        Term codePoints(Term string, CodePointClass counted) {
            return of(Shape.CODE_POINTS, counted, List.of(string));
        }

        /** What a count over each element is over: the container, and the closure whose answer is
         *  counted unless that answer is the element itself, which the count of no closure is. */
        private static List<Term> ofEach(Term container, Term closure) {
            return closure == null || closure.answersWhatItIsHanded()
                    ? List.of(container) : List.of(container, closure);
        }

        /** The closure of one parameter — an element — or of two — a key and its value — that
         *  answers true where both of two closures of the same do, or null where either is any
         *  other. Each parameter is the same one in both, so the two bodies are about the same
         *  element, or the same entry. */
        Term closureAnsweringBoth(Term one, Term other) {
            return one != null && other != null && one.shape == Shape.CLOSURE
                    && other.shape == Shape.CLOSURE && one.of instanceof Integer params
                    && (params == 1 || params == 2) && params.equals(other.of)
                    ? closure(params, operator(ConditionJoin.BOTH.operator(),
                            one.parts.getFirst(), other.parts.getFirst())) : null;
        }

        /**
         * The closure of one parameter that answers true of exactly {@code runs}, written the one
         * way: the runs one after another as a choice, each as the parameter being its one number,
         * or not below its first and below the number after its last. {@code n > 2},
         * {@code n >= 3} and {@code n > 2 && n > 1} are one term. Null where a number of the runs
         * is past what a number written in a program is.
         */
        Term closureAnswering(Term subject, WholeNumberRuns runs) {
            Term parameter = subject;
            Term body = null;
            for (WholeNumberRuns.Run run : runs.runs()) {
                Term in = written(true);
                if (run.isOneNumber()) {
                    if (run.from().bitLength() > Long.SIZE - 1) {
                        return null;
                    }
                    in = of(Shape.EQ, null, List.of(parameter, written(run.from().longValue())));
                } else {
                    if (run.from() != null) {
                        if (run.from().bitLength() > Long.SIZE - 1) {
                            return null;
                        }
                        in = not(of(Shape.OP, BinOp.LT,
                                List.of(parameter, written(run.from().longValue()))));
                    }
                    if (run.to() != null) {
                        if (run.to().bitLength() > Long.SIZE - 2) {
                            return null;
                        }
                        Term below = of(Shape.OP, BinOp.LT,
                                List.of(parameter, written(run.to().longValue() + 1)));
                        in = run.from() == null ? below : choice(in, below, written(false));
                    }
                }
                body = body == null ? in : choice(body, written(true), in);
            }
            return closure(1, body == null ? written(false) : body);
        }

        /**
         * The closure of one parameter that answers true where {@code closure} answers false, or
         * null where it is no such closure. The denial of a denial is the statement itself
         * ({@link #not}), and a comparison is held as the statement it makes or the denial of one
         * ({@link #comparison}).
         */
        Term closureDenying(Term closure) {
            return closure.shape == Shape.CLOSURE && Integer.valueOf(1).equals(closure.of)
                    ? closure(1, not(closure.parts.getFirst())) : null;
        }

        /**
         * {@code closure} written the one way where it states something of whole numbers, so that
         * two statements of one set are one term, and as it is where it does not — or null where
         * there is none.
         */
        Term normalClosure(Term closure) {
            Term.StatementOverWholeNumbers statement = closure == null ? null
                    : closure.statementOverWholeNumbers();
            Term written = statement == null ? null
                    : closureAnswering(statement.subject(), statement.runs());
            return written == null ? closure : written;
        }

        /** How many distinct terms this has been asked for — what a test measuring the sharing
         * reads. */
        int size() {
            return shared.size();
        }
    }

    /**
     * Terms a reading names its positions by, asked which of the chains of names read off a value
     * is one of them ({@link Terms#longestHeld}).
     *
     * <p>Told apart by which table it is, and not by what it holds: what {@link Terms} keeps of the
     * answers it gave about one of these is kept for this one, so two tables holding alike are two
     * tables to it.
     */
    static final class Chains {

        private final Set<Term> held = new HashSet<>();

        Chains(Collection<Term> terms) {
            held.addAll(terms);
        }

        /** Whether {@code term} is one held here. */
        boolean holds(Term term) {
            return held.contains(term);
        }
    }

    /** The parts, for a reader that walks one. */
    List<Term> parts() {
        return parts;
    }

    /** What this term carries beside its parts: an operator, a written number, a case's data. */
    Object carried() {
        return of;
    }

    /**
     * How many distinct terms this one is made of, itself among them — what the representation of it
     * costs.
     *
     * <p>Counted rather than written out. A term is a graph and not a tree: a name read twice is one
     * value read twice, so writing out what a term holds writes a part once per path to it, and a
     * chain of them doubles per link. Held once and read from two places, a link costs a link.
     */
    int distinct() {
        java.util.Set<Term> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.Deque<Term> left = new java.util.ArrayDeque<>(List.of(this));
        while (!left.isEmpty()) {
            Term term = left.pop();
            if (seen.add(term)) {
                left.addAll(term.parts);
            }
        }
        return seen.size();
    }
}
