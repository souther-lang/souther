package souther.compiler.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Why something failed, as a command says it: the one place a throwable becomes words, for the
 * command line, the build driver and every {@link TargetCommand} alike, so that what one of them
 * says of a failure is what each of them says.
 *
 * <p>What Souther's code throws, a backend's among it, carries a sentence and is said as it. What anything else
 * throws does not: the message of a file that is not there is its path and nothing more, of a
 * connection that was refused it is often nothing at all, of text that is not UTF-8 it is
 * {@code Input length = 1}, and what happened is in the name of its class and in what caused it.
 * Said by its message alone, a directory that cannot be listed is said as its own path, and a host
 * that does not resolve as {@code ConnectException}.
 *
 * <p>Whose a throwable is, is who threw it and not its type, so it is read off where it was thrown
 * from, and off the type only where it carries no trace.
 */
public final class Why {

    private static final String OURS = "souther.";

    private Why() {}

    /**
     * Why, for {@code thrown}, and then what it carries beside it: what was suppressed in its
     * favour, a file a failed write could not remove among them, is what went wrong besides, and
     * is said after it rather than in its place.
     */
    public static String of(Throwable thrown) {
        return of(thrown, newSaid());
    }

    /**
     * What {@code thrown} is and what each thing that caused it is, each said once, and then what
     * each of them carries beside it. A cause is whatever someone's code set it to, itself or
     * something that names it back among it, and saying why has to end.
     */
    public static String whole(Throwable thrown) {
        return whole(thrown, newSaid());
    }

    private static Set<Throwable> newSaid() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    private static String of(Throwable thrown, Set<Throwable> said) {
        if (ours(thrown) && thrown.getMessage() != null) {
            said.add(thrown);
            return thrown.getMessage() + besides(List.of(thrown), said);
        }
        return whole(thrown, said);
    }

    private static String whole(Throwable thrown, Set<Throwable> said) {
        StringJoiner line = new StringJoiner(": ");
        List<Throwable> chain = new ArrayList<>();
        for (Throwable each = thrown; each != null; each = each.getCause()) {
            if (!said.add(each)) {
                line.add("caused by what is already said");
                break;
            }
            line.add(each.toString());
            chain.add(each);
        }
        return line + besides(chain, said);
    }

    /** What each of {@code chain} carries as suppressed, each said once, after {@code ; }. */
    private static String besides(List<Throwable> chain, Set<Throwable> said) {
        StringBuilder besides = new StringBuilder();
        for (Throwable each : chain) {
            for (Throwable suppressed : each.getSuppressed()) {
                if (!said.contains(suppressed)) {
                    besides.append("; ").append(of(suppressed, said));
                }
            }
        }
        return besides.toString();
    }

    private static boolean ours(Throwable thrown) {
        StackTraceElement[] trace = thrown.getStackTrace();
        return trace.length == 0
                ? thrown.getClass().getName().startsWith(OURS)
                : trace[0].getClassName().startsWith(OURS);
    }
}
