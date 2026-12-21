package souther.cli;

import java.util.ServiceConfigurationError;

/**
 * Which throwables the command line does not answer for: the ones that end the process.
 *
 * <p>The JVM out of memory or out of stack is not a fault of a command, of a source or of a jar,
 * and a process carrying on past it is running on whatever state it was left in. Everything else a
 * command throws is said by whoever catches it; this is asked first by each of them, so the line
 * is drawn in one place.
 */
public final class EndOfTheProcess {

    private EndOfTheProcess() {}

    /**
     * Throws what {@code thrown} is where it ends the process: thrown as it is, or wrapped by a
     * service lookup, which wraps whatever a provider's constructor throws.
     */
    public static void unlessItEndsTheProcess(Throwable thrown) {
        Throwable itsOwn = thrown instanceof ServiceConfigurationError && thrown.getCause() != null
                ? thrown.getCause() : thrown;
        if (itsOwn instanceof VirtualMachineError fatal) {
            throw fatal;
        }
    }
}
