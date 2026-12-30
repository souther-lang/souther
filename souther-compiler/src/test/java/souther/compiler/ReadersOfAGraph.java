package souther.compiler;

import souther.test.OnItsOwnStack;
import souther.test.Visits;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a reader of a graph of values costs on a chain of them, so that a reader that goes down the
 * graph as a tree is told by what it costs and not by being looked for.
 *
 * <p>A value used twice is one object held in two places, so the values made of it are a graph, and
 * the ways down a chain of values each holding the one before it twice are two to its length. A
 * reader of the values goes into each of them a few times; one that goes down every way goes into a
 * chain of {@link #LONG} two to that many times, which is what it is told by ({@link Visits}). What
 * it goes into is counted and time is not, so this does not turn on how fast a machine is, and a
 * reader that allocates nothing is told as one that does.
 *
 * <p>Asked of every method of the compiler that takes the value, by itself or in a list, and of the
 * methods the value (or what wraps it) has. A method of something else is asked where the test
 * says how that is made. The methods are found and not listed, so a reader written later is asked
 * as the rest are.
 *
 * <p>One that takes two of the values is asked again with a chain made alike in the second, and
 * so is whether two such chains are equal: a reader that goes down two graphs side by side is done
 * at the first value of a chain and something else, and goes down every way of two that are alike
 * ({@link Two}).
 *
 * <p>A chain of {@link #OF_THE_KIND} is asked first, and says whether the reader reads values of
 * this kind. One that refuses them there is said of apart ({@link Findings}): what it costs to say
 * so, a message naming the value, is not what a reader of the values costs. One that answers
 * there has a longer chain of the same kind to answer, so what it throws on that is a failure of the
 * test asking, named with the reader, and is never read as an answer.
 */
public final class ReadersOfAGraph {

    /** The shortest chain that has a value inside a value of its own kind. */
    private static final int OF_THE_KIND = 2;

    /** The shorter chain. */
    public static final int SHORT = 14;

    /** The longer chain. */
    public static final int LONG = 22;

    /** The longer chain of the two that tell a reader that goes into the values again for each value
     *  they are inside. */
    private static final int FOUR_TIMES_AS_LONG = 256;

    /** Two to {@code LONG - SHORT} is 256; a reader of the values is nowhere near this. */
    private static final long GROWTH_THAT_IS_THE_WAYS = 16;

    /** Under this a reader on the shorter chain goes into too few values for the ratio to say anything. */
    private static final long VISITS_TOO_FEW_TO_TELL = 64;

    /** Readers that go into the longer chain this often are the ones whose growth is asked: the
     *  ways down it are two to {@link #LONG}, four times this, and a reader that is not going down
     *  every way is nowhere near it, so that a group of them counted together stays under it. */
    private static final long VISITS_THAT_ARE_THE_WAYS = 1L << 20;

    /** How many readers are counted together, before the ones past the figure are told apart. */
    private static final int ASKED_TOGETHER = 256;

    /** What a piece of a reading takes: the reading it is a piece of. */
    private static final Set<String> IN_A_READING = Set.of("StatementReading", "EachOnce",
            "InContext");

    /** The place of the values where a reader is a method of them, beside its parameters' places. */
    private static final int RECEIVER = -1;

    /** Said after the label of a chain where a reader of two of the values has the one made alike
     *  as the second. */
    public static final String BESIDE_ONE_ALIKE = " beside one alike";

    private ReadersOfAGraph() {
    }

    /**
     * A chain of values to ask of, and what is asked of it.
     *
     * @param label  what the chain is, said beside a reader it is slow on
     * @param type   the type whose readers take the chain as an argument, by itself or in a list,
     *               and whose methods have it as the receiver
     * @param making how a chain of a length is made
     * @param made   what to give a parameter of a type that is not made here: a map, a list, a
     *               boolean and a number are
     */
    public record Chain(String label, Class<?> type, Making making,
                        Map<Class<?>, Supplier<Object>> made) {

        public Chain(String label, Class<?> type, Making making) {
            this(label, type, making, Map.of());
        }

        /** A chain of {@code length} that nothing has been asked of, under a name of its own. */
        Object anew(int length) {
            return making.of(UUID.randomUUID().toString(), length);
        }

        /** Two of them, under one name of their own. */
        Two twoAnew(int length) {
            String mine = UUID.randomUUID().toString();
            return new Two(making.of(mine, length), making.of(mine, length));
        }
    }

    /**
     * A chain, and one made alike and apart from it. A reader of two of the values at once goes down
     * them side by side for as long as they are alike, so of a chain and anything else it is asked
     * nothing: it is done at the first value.
     */
    record Two(Object one, Object alike) {}

    /** How a chain is made. */
    @FunctionalInterface
    public interface Making {

        /**
         * The chain of {@code length} values.
         *
         * @param mine a name no other chain is made with, for the values to carry where they carry
         *             one: the compiler keeps some values and what it worked out of them by what
         *             they are equal to, and a chain equal to one already asked of is answered from
         *             that without being gone down
         */
        Object of(String mine, int length);
    }

    /**
     * A method asked of a chain. Two methods of one name are two, so what one of them did is never
     * taken for what the other did.
     *
     * @param chain the label of the chain
     */
    public record Asked(Method method, String chain) {

        @Override
        public String toString() {
            return nameOf(method) + " on " + chain;
        }
    }

    /**
     * What was asked, and what came of it.
     *
     * @param answered a reader that answered, which is what it costs is told of
     * @param refused  a reader that refused a chain of {@link #OF_THE_KIND}, which a chain of this
     *                 kind may be one for: nothing is said of what it costs
     * @param notAsked a reader with a parameter that is not made, so that it was not asked, with
     *                 the type of the parameter
     * @param slow     a reader that goes down every way, or the making of a chain that does
     */
    public record Findings(Set<Asked> answered, Set<Asked> refused, Map<Asked, String> notAsked,
                           List<String> slow) {

        /** Those of {@code named} that did not answer, each named as {@link #theOneNamed} reads it
         *  and the chain after " on ". */
        public List<String> unanswered(Collection<String> named) {
            Set<Asked> every = new LinkedHashSet<>(answered);
            every.addAll(refused);
            every.addAll(notAsked.keySet());
            return ReadersOfAGraph.unanswered(named, answered, every);
        }
    }

    /**
     * What came of a chain as deep as is asked.
     *
     * @param answered a reader that answered on it
     * @param refused  a reader that refused a chain of {@link #OF_THE_KIND}, which was asked no more
     * @param ranOut   a reader that came to the end of the stack
     */
    public record Depths(Set<Asked> answered, Set<Asked> refused, Set<Asked> ranOut) {

        /** As {@link Findings#unanswered}. */
        public List<String> unanswered(Collection<String> named) {
            Set<Asked> every = new LinkedHashSet<>(answered);
            every.addAll(refused);
            every.addAll(ranOut);
            return ReadersOfAGraph.unanswered(named, answered, every);
        }
    }

    private static List<String> unanswered(Collection<String> named, Set<Asked> answered,
                                           Set<Asked> every) {
        List<String> out = new ArrayList<>();
        for (String each : named) {
            int on = each.indexOf(" on ");
            String chain = each.substring(on + " on ".length());
            Method method = theOneNamed(each.substring(0, on), every.stream()
                    .filter(asked -> asked.chain().equals(chain)).map(Asked::method).toList());
            if (!answered.contains(new Asked(method, chain))) {
                out.add(each);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** A method as it is told apart from every other: its class inside the compiler, its name and
     *  the types of its parameters. */
    private static String nameOf(Method method) {
        return method.getDeclaringClass().getName().replace("souther.compiler.", "") + "."
                + method.getName() + Stream.of(method.getParameterTypes())
                .map(Class::getSimpleName).collect(Collectors.joining(", ", "(", ")"));
    }

    /**
     * The one of {@code methods} that {@code named} names: by the class and the method, with the
     * package before them or the types of the parameters after them where that alone names several.
     *
     * <p>A name is what a test writes a reader down with and never what tells two of them apart, so
     * one that names no reader, or several, says nothing and is an error of the test's.
     */
    static Method theOneNamed(String named, Collection<Method> methods) {
        Set<Method> found = new LinkedHashSet<>();
        for (Method method : methods) {
            String name = nameOf(method);
            String compared = named.contains("(") ? name : name.substring(0, name.indexOf('('));
            if (compared.equals(named) || compared.endsWith("." + named)) {
                found.add(method);
            }
        }
        if (found.size() != 1) {
            throw new AssertionError(named + " is to name one reader and names "
                    + found.stream().map(ReadersOfAGraph::nameOf).toList());
        }
        return found.iterator().next();
    }

    /** What a reader did with the chain it was handed. */
    private sealed interface Outcome {

        /** It came back with {@code answer}, which may be null. */
        record Answered(Object answer) implements Outcome {}

        record Threw(Throwable why) implements Outcome {}
    }

    private static Object other(Class<?> type, Chain chain) {
        Supplier<Object> made = chain.made().get(type);
        if (made != null) {
            return made.get();
        }
        if (type == Map.class) {
            return new LinkedHashMap<>();
        }
        if (type == List.class || type == Collection.class) {
            return new ArrayList<>();
        }
        if (type == Set.class) {
            return new LinkedHashSet<>();
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }

    /**
     * The classes of the compiler that can take a value of {@code types}, and those nested in them.
     *
     * <p>A parameter's type is written where the parameter is, by its name or by the name of what it
     * is nested in, so a source without that name has no reader in it and its classes are not
     * loaded: loading every class of the compiler takes longer than asking the readers.
     */
    private static List<Class<?>> classesNaming(Collection<Class<?>> types) throws IOException {
        Path main = Path.of("src/main/java/souther/compiler");
        List<String> names = types.stream().map(type -> type.getNestHost().getSimpleName())
                .distinct().toList();
        List<Class<?>> out = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(main)) {
            for (Path source : (Iterable<Path>) sources
                    .filter(each -> each.toString().endsWith(".java"))::iterator) {
                // A name is written in ASCII, which this reads as it is and reads fastest.
                String written = Files.readString(source, StandardCharsets.ISO_8859_1);
                if (names.stream().noneMatch(written::contains)) {
                    continue;
                }
                String name = "souther.compiler." + main.relativize(source).toString()
                        .replace('/', '.').replaceAll("\\.java$", "");
                try {
                    addWithNested(Class.forName(name, false,
                            ReadersOfAGraph.class.getClassLoader()), out);
                } catch (ClassNotFoundException | LinkageError notAClass) {
                    // package-info and the like.
                }
            }
        }
        return out;
    }

    private static void addWithNested(Class<?> owner, List<Class<?>> into) {
        into.add(owner);
        for (Class<?> nested : owner.getDeclaredClasses()) {
            addWithNested(nested, into);
        }
    }

    /** Whether a parameter written as {@code parameter} takes the values of {@code chain}, one by
     *  itself or in a list. */
    private static boolean takes(Type parameter, Chain chain) {
        return parameter == chain.type() || (parameter instanceof ParameterizedType several
                && several.getRawType() == List.class
                && several.getActualTypeArguments()[0] == chain.type());
    }

    /** {@code value} as a parameter of type {@code parameter} takes it. The list is one that can be
     *  added to, as a reader that gathers into a list it is handed does. */
    private static Object handed(Class<?> parameter, Object value) {
        return parameter == List.class ? new ArrayList<>(List.of(value)) : value;
    }

    /**
     * What of {@code asks} goes into the values more than {@link #VISITS_THAT_ARE_THE_WAYS} times.
     *
     * <p>The asks are counted together and told apart only where the count says one of them is past
     * the figure, by halves, so that what is counted is the few readings it takes to name the slow
     * ones and not one for each reader.
     *
     * <p>Those counted together are asked of one chain of each kind, made for them. What one of them
     * leaves worked out the next does not work out again, and the count holds it for the one that
     * did; a chain made for each would be most of what is counted and most of the time.
     */
    private static List<String> past(Visits visits, List<Ask> asks) {
        if (asks.isEmpty()) {
            return List.of();
        }
        // Going into the shorter chain that often is going down more ways than two at each value,
        // and is not asked of the longer one, which it would not come back from.
        boolean onTheShorter = visitsOf(visits, asks, SHORT) > VISITS_THAT_ARE_THE_WAYS;
        long visited = onTheShorter ? 0 : visitsOf(visits, asks, LONG);
        if (!onTheShorter && visited <= VISITS_THAT_ARE_THE_WAYS) {
            return List.of();
        }
        if (asks.size() == 1) {
            return onTheShorter || goesDownEveryWay(visits, asks, visited)
                    ? List.of(asks.getFirst().told()) : List.of();
        }
        int half = asks.size() / 2;
        List<String> slow = new ArrayList<>(past(visits, asks.subList(0, half)));
        slow.addAll(past(visits, asks.subList(half, asks.size())));
        return Collections.unmodifiableList(slow);
    }

    /** How often {@code asks} go into chains of {@code length} made for them, the making in it. */
    private static long visitsOf(Visits visits, List<Ask> asks, int length) {
        return visits.count(() -> {
            Map<Chain, Two> made = new IdentityHashMap<>();
            List<Object> answers = new ArrayList<>();
            for (Ask ask : asks) {
                answers.add(ask.on(made.computeIfAbsent(ask.chain(),
                        chain -> chain.twoAnew(length)), length));
            }
            return answers;
        }).visits();
    }

    /**
     * Whether the one of {@code asks}, which goes into the longer chain {@code onLong} times, is
     * going down every way: it goes into the longer chain more than the ways down it is longer by as
     * often as into the shorter. A reader that goes into each value many times goes into twice the
     * values twice as often.
     */
    private static boolean goesDownEveryWay(Visits visits, List<Ask> asks, long onLong) {
        long onShort = visitsOf(visits, asks, SHORT);
        return onLong > GROWTH_THAT_IS_THE_WAYS * Math.max(onShort, VISITS_TOO_FEW_TO_TELL);
    }

    /** What is counted of a chain. */
    private sealed interface Ask {

        String told();

        Chain chain();

        /** What comes of asking it of {@code made}, chains of {@code length}. */
        Object on(Two made, int length);
    }

    /** What names the equality of the values of {@code type} among what is not asked. */
    public static String equalityOf(Class<?> type) {
        return "equality of " + type.getSimpleName();
    }

    /** Whether a chain is equal to the one made alike, which is asked wherever one is a key: the
     *  values of a graph may each compare as a value does, and no one of them is a reader of the
     *  graph by its parameters. */
    private record TheirEquality(Chain chain) implements Ask {

        @Override
        public String told() {
            return "equality of " + chain.label();
        }

        @Override
        public Object on(Two made, int length) {
            if (!made.one().equals(made.alike())) {
                throw new AssertionError(told() + ": two chains of " + length
                        + " made alike are not equal, so nothing is asked by comparing them");
            }
            return true;
        }
    }

    /** The making of a chain, with nothing asked of it. */
    private record MakingOf(Chain chain) implements Ask {

        @Override
        public String told() {
            return "making " + chain.label();
        }

        @Override
        public Object on(Two made, int length) {
            return made;
        }
    }

    /**
     * Every reader of {@code chains} that goes down every way, and what came of the rest.
     *
     * @param but readers that are not asked, each named as {@link #theOneNamed} reads it, with why:
     *            one whose work is the ways down, which is what it is for, or one that cannot be
     *            asked with the values alone; and {@link #equalityOf} a type nothing compares
     */
    public static Findings askEach(List<Chain> chains, Map<String, String> but)
            throws IOException {
        try (Visits visits = Visits.into(chains.stream().<Class<?>>map(Chain::type).toList())) {
            return askEach(visits, chains, but);
        }
    }

    private static Findings askEach(Visits visits, List<Chain> chains, Map<String, String> but)
            throws IOException {
        Set<Asked> refused = new LinkedHashSet<>();
        Map<Asked, String> notAsked = new LinkedHashMap<>();
        List<Reader> answering = answeringOf(readersOf(chains, but, notAsked), refused);
        // The making on its own first: a chain that is slow to make is slow under every reader.
        List<String> slow = new ArrayList<>(
                past(visits, chains.stream().<Ask>map(MakingOf::new).toList()));
        boolean made = slow.isEmpty();
        if (made) {
            slow.addAll(past(visits, chains.stream()
                    .filter(chain -> !but.containsKey(equalityOf(chain.type())))
                    .<Ask>map(TheirEquality::new).toList()));
        }
        for (int from = 0; made && from < answering.size(); from += ASKED_TOGETHER) {
            slow.addAll(past(visits, List.copyOf(answering.subList(from,
                    Math.min(answering.size(), from + ASKED_TOGETHER)))));
        }
        Set<Asked> answered = new LinkedHashSet<>();
        answering.forEach(reader -> answered.add(reader.asked()));
        return new Findings(answered, refused, notAsked, slow);
    }

    /**
     * The readers of {@code chain} that go into each value again for every value it is inside, which
     * is the square of the chain and not the ways down it. A reader that goes down every way does
     * not come back from a chain as long as these, so that is asked first ({@link #askEach}), or
     * this of a chain with one way down it.
     *
     * @param but readers that are not asked, each named as {@link #theOneNamed} reads it, with why
     */
    public static List<String> goingInAgain(Chain chain, Map<String, String> but)
            throws IOException {
        try (Visits visits = Visits.into(List.of(chain.type()))) {
            return goingInAgain(visits, List.copyOf(answeringOf(
                    readersOf(List.of(chain), but, new LinkedHashMap<>()),
                    new LinkedHashSet<>())));
        }
    }

    /**
     * What of {@code asks}, all of one chain, goes into what is inside a value again for each value
     * it is inside, told apart by halves as {@link #past} does.
     *
     * <p>A walk that asks each value once goes into {@link #FOUR_TIMES_AS_LONG} four times as often
     * as into the shorter chain, and one that gathers for each value from all that is inside it
     * sixteen times. Among others that ask once, one such is a part of the growth, so a group is
     * told apart from a lower figure on.
     */
    private static List<String> goingInAgain(Visits visits, List<Ask> asks) {
        if (asks.isEmpty()) {
            return List.of();
        }
        long shorter = visitsOf(visits, asks, FOUR_TIMES_AS_LONG / 4);
        long longer = visitsOf(visits, asks, FOUR_TIMES_AS_LONG);
        if (longer <= (asks.size() == 1 ? 8 : 5) * Math.max(shorter, VISITS_TOO_FEW_TO_TELL)) {
            return List.of();
        }
        if (asks.size() == 1) {
            return List.of(asks.getFirst().told());
        }
        int half = asks.size() / 2;
        List<String> again = new ArrayList<>(goingInAgain(visits, asks.subList(0, half)));
        again.addAll(goingInAgain(visits, asks.subList(half, asks.size())));
        return Collections.unmodifiableList(again);
    }

    /**
     * The {@code readers} that answer on a chain of {@link #OF_THE_KIND}, and into {@code refused}
     * those that say the values are not theirs to read, which the compiler says with an argument or
     * a state that is not allowed. Whatever else one throws says nothing of the values: it failed,
     * or was handed arguments it cannot be asked with, and that is said and not passed over.
     */
    private static List<Reader> answeringOf(List<Reader> readers, Set<Asked> refused) {
        List<Reader> answering = new ArrayList<>();
        Map<Chain, Two> made = new IdentityHashMap<>();
        for (Reader reader : readers) {
            switch (reader.of(made.computeIfAbsent(reader.chain(),
                    chain -> chain.twoAnew(OF_THE_KIND)))) {
                case Outcome.Answered _ -> answering.add(reader);
                case Outcome.Threw(IllegalArgumentException _) -> refused.add(reader.asked());
                case Outcome.Threw(IllegalStateException _) -> refused.add(reader.asked());
                case Outcome.Threw(Throwable why) -> throw new AssertionError(reader.told()
                        + " neither answered nor refused what it was handed", why);
            }
        }
        return Collections.unmodifiableList(answering);
    }

    /**
     * A method that reads the values, and the chain it is asked of.
     *
     * @param places where it is handed the values: the chain in the first, and in any after it the
     *               one made alike
     */
    private record Reader(Method method, List<Integer> places, Chain chain) implements Ask {

        Asked asked() {
            return new Asked(method, places.size() == 1 ? chain.label()
                    : chain.label() + BESIDE_ONE_ALIKE);
        }

        @Override
        public String told() {
            return asked().toString();
        }

        /** The arguments but the values, made for this asking, so that a reader that gathers into a
         *  collection it is handed is handed an empty one. */
        private Object[] besideTheValues() {
            Object[] out = new Object[method.getParameterCount()];
            for (int at = 0; at < out.length; at++) {
                if (!places.contains(at)) {
                    out[at] = other(method.getParameterTypes()[at], chain);
                }
            }
            return out;
        }

        /** The first parameter that is not made, by its type, or null where all are. */
        String missing() {
            Object[] made = besideTheValues();
            for (int at = 0; at < made.length; at++) {
                if (made[at] == null && !places.contains(at)) {
                    return method.getParameterTypes()[at].getSimpleName();
                }
            }
            return null;
        }

        /** What it does with {@code read}. */
        Outcome of(Two read) {
            Object[] args = besideTheValues();
            Object receiver = Modifier.isStatic(method.getModifiers()) ? null
                    : other(method.getDeclaringClass(), chain);
            for (int place : places) {
                Object value = place == places.getFirst() ? read.one() : read.alike();
                if (place == RECEIVER) {
                    receiver = value;
                } else {
                    args[place] = handed(method.getParameterTypes()[place], value);
                }
            }
            try {
                return new Outcome.Answered(method.invoke(receiver, args));
            } catch (InvocationTargetException threw) {
                return new Outcome.Threw(threw.getCause());
            } catch (IllegalAccessException notAllowed) {
                throw new IllegalStateException(method.toString(), notAllowed);
            }
        }

        /** What it answers, of a reader that answers on a chain of {@link #OF_THE_KIND}. */
        @Override
        public Object on(Two made, int length) {
            return switch (of(made)) {
                case Outcome.Answered(Object answer) -> answer;
                case Outcome.Threw(Throwable why) -> throw failedOn(length, why);
            };
        }

        AssertionError failedOn(int length, Throwable why) {
            return new AssertionError(told() + " answers on a chain of " + OF_THE_KIND
                    + " and threw on one of " + length, why);
        }
    }

    /**
     * What every reader of {@code chain} does with one of {@code length} on a stack of
     * {@code stackBytes}.
     *
     * @param but readers that are not asked, each named as {@link #theOneNamed} reads it, with why
     */
    public static Depths askDeep(Chain chain, int length, long stackBytes, Map<String, String> but)
            throws IOException {
        Set<Asked> answered = new LinkedHashSet<>();
        Set<Asked> refused = new LinkedHashSet<>();
        Set<Asked> ranOut = new LinkedHashSet<>();
        for (Reader reader : answeringOf(readersOf(List.of(chain), but, new LinkedHashMap<>()),
                refused)) {
            // Made on the stack of the test, which is not the one asked about.
            Two deep = reader.places().size() > 1 ? chain.twoAnew(length)
                    : new Two(chain.anew(length), null);
            switch (OnItsOwnStack.ask(reader.told(), stackBytes, () -> reader.of(deep))) {
                case Outcome.Answered _ -> answered.add(reader.asked());
                case Outcome.Threw(StackOverflowError _) -> ranOut.add(reader.asked());
                case Outcome.Threw(Throwable why) -> throw reader.failedOn(length, why);
            }
        }
        return new Depths(answered, refused, ranOut);
    }

    /** The readers of {@code chains} but those {@code but} names, and into {@code notAsked} those
     *  with a parameter that is not made. */
    private static List<Reader> readersOf(List<Chain> chains, Map<String, String> but,
                                          Map<Asked, String> notAsked) throws IOException {
        List<Reader> found = readersOf(chains);
        List<Method> methods = found.stream().map(Reader::method).toList();
        Set<Method> leftOut = new LinkedHashSet<>();
        Set<String> named = new LinkedHashSet<>(but.keySet());
        chains.forEach(chain -> named.remove(equalityOf(chain.type())));
        named.forEach(each -> leftOut.add(theOneNamed(each, methods)));
        List<Reader> readers = new ArrayList<>();
        for (Reader reader : found) {
            if (leftOut.contains(reader.method())) {
                continue;
            }
            String missing = reader.missing();
            if (missing == null) {
                reader.method().setAccessible(true);
                readers.add(reader);
            } else if (!IN_A_READING.contains(missing)) {
                // The pieces of a reading, which take the reading they are a piece of, are asked
                // through the reading that is made of them.
                notAsked.put(reader.asked(), missing);
            }
        }
        return Collections.unmodifiableList(readers);
    }

    /**
     * Where {@code method} takes the values of {@code chain}: the parameters that do, and before
     * them {@link #RECEIVER} where it is a method of the values. None where it is a method of
     * something else that {@code chain} makes none of, since then it cannot be asked.
     */
    private static List<Integer> placesOf(Method method, Chain chain) {
        List<Integer> places = new ArrayList<>();
        if (!Modifier.isStatic(method.getModifiers())) {
            if (method.getDeclaringClass() == chain.type()) {
                places.add(RECEIVER);
            } else if (!chain.made().containsKey(method.getDeclaringClass())) {
                return List.of();
            }
        }
        Type[] parameters = method.getGenericParameterTypes();
        for (int at = 0; at < parameters.length; at++) {
            if (takes(parameters[at], chain)) {
                places.add(at);
            }
        }
        return Collections.unmodifiableList(places);
    }

    /** Every reader of {@code chains} there is, whether or not it can be asked. */
    private static List<Reader> readersOf(List<Chain> chains) throws IOException {
        List<Reader> readers = new ArrayList<>();
        for (Class<?> owner : classesNaming(chains.stream().<Class<?>>map(Chain::type).toList())) {
            Method[] methods;
            try {
                methods = owner.getDeclaredMethods();
            } catch (LinkageError unloadable) {
                continue;
            }
            for (Method method : methods) {
                if (method.isSynthetic()) {
                    continue;
                }
                for (Chain chain : chains) {
                    List<Integer> places = placesOf(method, chain);
                    if (!places.isEmpty()) {
                        readers.add(new Reader(method, places.subList(0, 1), chain));
                    }
                    if (places.size() > 1) {
                        readers.add(new Reader(method, places, chain));
                    }
                }
            }
        }
        return Collections.unmodifiableList(readers);
    }
}
