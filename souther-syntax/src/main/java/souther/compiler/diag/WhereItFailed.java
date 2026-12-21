package souther.compiler.diag;

import souther.compiler.source.SourceId;

/**
 * Where this compiler was when something it ran failed, carried beside the failure.
 *
 * <p>Beside it and not around it. A failure crossing a question is caught somewhere by its type,
 * and wrapped it would be a type no catch names. So the failure is thrown on as the same instance,
 * and this goes with it as what it suppressed, which is how a failure is said with what it carries
 * ({@code Why}).
 *
 * <p>One place, the innermost that knows one. A failure is told where it is by everything it is
 * thrown through, from the inside out: the body a piece of work was reading, the source or module
 * a question was about. The first of them is nearest the fault whichever kind it is, and what an
 * outer one knows is where the failing thing was asked from, not where it failed.
 *
 * <p>Holds no store. The place is put in lines once, by the outermost question it is thrown
 * through, on the thread and in the revision it failed in ({@link #putInLines}); after that it is
 * words. A place never put in lines is said by the text it is in.
 */
public final class WhereItFailed extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Where it failed: a body, a source or a module. */
    private sealed interface Place {}

    private record InTheBody(SourcePos at) implements Place {}

    private record InTheSource(SourceId source) implements Place {}

    private record InTheModule(String module) implements Place {}

    private transient Place place;

    /** The body's place in lines and columns, once the outermost question put it so. */
    private String inLines;

    private WhereItFailed() {
        super(null, null, false, false);
    }

    /**
     * What {@code failure} carries of where it failed, made and put beside it the first time it
     * is asked.
     */
    public static WhereItFailed of(Throwable failure) {
        for (Throwable each : failure.getSuppressed()) {
            if (each instanceof WhereItFailed known) {
                return known;
            }
        }
        WhereItFailed where = new WhereItFailed();
        failure.addSuppressed(where);
        return where;
    }

    /** That it failed reading the body written at {@code body}, unless a nearer place is known. */
    public void inTheBodyAt(SourcePos body) {
        placed(new InTheBody(body));
    }

    /** That it failed working out a question about {@code source}, unless a nearer place is known. */
    public void inTheSource(SourceId source) {
        placed(new InTheSource(source));
    }

    /** That it failed working out a question about {@code module}, unless a nearer place is known. */
    public void inTheModule(String module) {
        placed(new InTheModule(module));
    }

    private void placed(Place nearer) {
        if (place == null) {
            place = nearer;
        }
    }

    /**
     * Puts the body it failed in into lines and columns as {@code texts} lay them out now. Asked by
     * the outermost question only, while the texts are the ones it failed over; what reading them
     * throws is the caller's to keep from taking the failure's place.
     */
    public void putInLines(SourceLayouts texts) {
        if (inLines == null && place instanceof InTheBody(SourcePos at)
                && at.quotedFrom() instanceof QuotedFrom.ASourceThisCompileHolds(var file)
                && texts.resolve(at) instanceof PhysicalPos lines) {
            inLines = file.value() + ":" + lines.line() + ":" + lines.column();
        }
    }

    @Override
    public String getMessage() {
        return switch (place) {
            case null -> "in a question about the whole compilation";
            case InTheBody _ when inLines != null -> "in the body written at " + inLines;
            case InTheBody(SourcePos at) -> at.quotedFrom()
                    instanceof QuotedFrom.ASourceThisCompileHolds(var file)
                    ? "in a body written in " + file.value() : "in a body written in no file";
            case InTheSource(SourceId source) -> "in source " + source.value();
            case InTheModule(String module) -> "in module " + module;
        };
    }
}
