package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;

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

    /** Of {@code call}, whose function takes {@code takes} and is written with a name. */
    static AnotherNumberOfArguments ofACall(Hir.Apply call, int takes, int given) {
        return new AnotherNumberOfArguments(Diagnostic.at(call.appliedAt())
                .say(new HelperMessage.CalledWithAnotherNumberOfArguments(call.written(),
                        String.valueOf(takes), String.valueOf(given)))
                .build());
    }

    /** Of a function taking {@code takes} that no name an author wrote is of, applied {@code at}
     *  there. */
    static AnotherNumberOfArguments ofALambda(SourcePos at, int takes, int given) {
        return new AnotherNumberOfArguments(Diagnostic.at(at)
                .say(new HelperMessage.TheLambdaIsAppliedWithAnotherNumberOfArguments(
                        String.valueOf(takes), String.valueOf(given)))
                .build());
    }
}
