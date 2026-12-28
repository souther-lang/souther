package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.DeclarationMessage;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.diag.msg.Message;
import souther.compiler.diag.msg.Reported;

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

    /** Of {@code call}, applying a function with a body that takes {@code takes}. */
    static AnotherNumberOfArguments ofACall(Hir.Apply call, int takes, int given) {
        return of(call, takes, given, new HelperMessage.CalledWithAnotherNumberOfArguments(
                call.written(), String.valueOf(takes), String.valueOf(given)));
    }

    /** Of {@code call}, applying what a type or a signature has take {@code takes}. */
    static AnotherNumberOfArguments ofWhatIsDeclared(Hir.Apply call, int takes) {
        int given = call.args().size();
        return of(call, takes, given, new DeclarationMessage.AppliedToAnotherNumberOfArguments(
                call.written(), String.valueOf(takes), String.valueOf(given)));
    }

    /** {@code named}, which quotes the name {@code call} applies, or the same without one where its
     *  author applied none. */
    private static <M extends Message & Reported> AnotherNumberOfArguments of(
            Hir.Apply call, int takes, int given, M named) {
        Diagnostic.Builder at = Diagnostic.at(call.appliedAt());
        return new AnotherNumberOfArguments((HelperInliner.isAuthored(call.written())
                ? at.say(named) : at.say(ofNoName(takes, given))).build());
    }

    /** Of a function taking {@code takes} that no name an author wrote is of, applied {@code at}
     *  there. */
    static AnotherNumberOfArguments ofNoName(SourcePos at, int takes, int given) {
        return new AnotherNumberOfArguments(Diagnostic.at(at).say(ofNoName(takes, given)).build());
    }

    private static HelperMessage.TheFunctionIsAppliedWithAnotherNumberOfArguments ofNoName(
            int takes, int given) {
        return new HelperMessage.TheFunctionIsAppliedWithAnotherNumberOfArguments(
                String.valueOf(takes), String.valueOf(given));
    }
}
