package souther.cli.backend;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Why something about a backend failed, as the command line says it: the one place here a
 * throwable becomes words.
 *
 * <p>What this compiler's code throws carries a sentence and is said as it. What anything else
 * throws does not: the message of a file that is not there is its path and nothing more, of a
 * connection that was refused it is often nothing at all, and what happened is in the name of its
 * class and in what caused it. Said by its message alone, a directory that cannot be listed is
 * said as its own path, and a host that does not resolve as {@code ConnectException}.
 *
 * <p>Whose a throwable is, is who threw it and not its type, so it is read off where it was thrown
 * from, and off the type only where it carries no trace.
 */
final class Why {

    private static final String OURS = "souther.";

    private Why() {}

    /** Why, for {@code thrown}. */
    static String of(Throwable thrown) {
        return (ours(thrown) && thrown.getMessage() != null)
                ? thrown.getMessage() : whole(thrown);
    }

    /**
     * What {@code thrown} is and what each thing that caused it is, each said once. A cause is
     * whatever someone's code set it to, itself or something that names it back among it, and
     * saying why has to end.
     */
    static String whole(Throwable thrown) {
        Set<Throwable> said = Collections.newSetFromMap(new IdentityHashMap<>());
        StringJoiner line = new StringJoiner(": ");
        for (Throwable each = thrown; each != null; each = each.getCause()) {
            if (!said.add(each)) {
                line.add("caused by what is already said");
                break;
            }
            line.add(each.toString());
        }
        return line.toString();
    }

    private static boolean ours(Throwable thrown) {
        StackTraceElement[] trace = thrown.getStackTrace();
        return trace.length == 0
                ? thrown.getClass().getName().startsWith(OURS)
                : trace[0].getClassName().startsWith(OURS);
    }
}
