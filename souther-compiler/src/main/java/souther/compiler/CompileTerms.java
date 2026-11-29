package souther.compiler;

import souther.compiler.execute.EvaluationPolicy;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * What the one asking for a compile tells it from outside the sources: the day its rows are written
 * on and the terms each row's evaluation is held to.
 *
 * <p>The two mean different things and are together only because the same party decides both. The
 * day is a preference — where a search for a date a rule leaves free looks first — and changes no
 * obligation of the model; the policy is a bound, and changing it can change whether a row comes
 * back. Neither is the compiler's to read off the process it happens to run in: a command line run
 * in an environment of its own, and a backend handed that environment, compile on that
 * environment's day and under its settings, and a compile made from these reads nothing else.
 *
 * <p>Not the whole of a request for a compile. Whoever asks also says what is compiled (the sources
 * and the module path they import from) and what is asked of it (what to measure, which behaviors
 * to choose), and none of that is here. These two are the circumstances the answer is given under:
 * the same question about the same sources, asked on another day or under another policy, can come
 * back otherwise. An input belongs here only if it is of that kind, and being decided by the one
 * asking is not enough.
 *
 * @param writtenOn the day the compile's rows are written on
 * @param evaluationPolicy what each row's evaluation is held to
 */
public record CompileTerms(LocalDate writtenOn, EvaluationPolicy evaluationPolicy) {

    public CompileTerms {
        if (writtenOn == null) {
            throw new IllegalArgumentException("a compile is told what day its rows are written on");
        }
        if (evaluationPolicy == null) {
            throw new IllegalArgumentException("a compile is told what its rows are held to");
        }
    }

    /**
     * The terms this process asks for, read now: the day where it runs, and the policy its system
     * properties ask for.
     *
     * <p>The one place a compile's terms are read off the process, for a caller that has no
     * environment of its own to say them from. Read each time rather than once, because a
     * long-lived JVM runs compiles on more than one day and under settings changed between them.
     */
    public static CompileTerms ofThisProcess() {
        return new CompileTerms(LocalDate.now(ZoneId.systemDefault()),
                EvaluationPolicy.fromSettings(System::getProperty));
    }
}
