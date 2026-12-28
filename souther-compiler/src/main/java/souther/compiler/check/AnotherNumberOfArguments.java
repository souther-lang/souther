package souther.compiler.check;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;

/**
 * A function applied to, or handed over to be applied to, another number of arguments than it takes.
 *
 * <p>Said by the type of the error, for a reading that goes on past it. How many a function takes is
 * said where it is written, whatever they are, so no type yet to be said has it be another, and that
 * is asked of what was found and not of how it is reported.
 */
final class AnotherNumberOfArguments extends CompileException {

    private static final long serialVersionUID = 1L;

    AnotherNumberOfArguments(Diagnostic said) {
        super(said);
    }
}
