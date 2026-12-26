package souther.lsp.analysis;

import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * What this server goes on after: the compiler failing over what it was asked about.
 *
 * <p>One request, one document or one diagnose is what such a failure costs, and never the session.
 * A walk that ran out of stack and the compiler's own output not being as it was made are the
 * compiler failing as any fault of its is, and neither is a {@link RuntimeException}.
 *
 * <p>Any other {@link Error} is not answered for. The machine failing is not about the document, and
 * a compile told to stop says so in one of its own, to whoever told it.
 */
public final class Faults {

    private Faults() {}

    /** What {@code work} answers, or what {@code fault} makes of the compiler failing in it. */
    public static <T> T answering(Supplier<T> work, Function<Throwable, T> fault) {
        try {
            return work.get();
        } catch (RuntimeException | StackOverflowError | GeneratedClassDefect e) {
            return fault.apply(e);
        }
    }
}
