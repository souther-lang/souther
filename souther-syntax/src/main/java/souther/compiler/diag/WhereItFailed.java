package souther.compiler.diag;

/**
 * Where this compiler was when something it ran failed, carried beside the failure.
 *
 * <p>Beside it and not around it. A failure crossing a question is caught somewhere by its type —
 * a question nothing can answer, a walk told to stop — and wrapped it would be a type no catch
 * names. So the failure is thrown on as it was, and this goes with it as what it suppressed, which
 * is how a failure is said with what it carries ({@code Why}).
 *
 * <p>Filled in from the inside out, each part once: the body being read where it failed, said by
 * the work reading it, is nearer the fault than the module, said by the question it was asked
 * under, and each is kept as the first one to say it left it.
 *
 * <p>Put in lines and columns only when it is said. Most failures crossing a question are caught
 * on the way and never said, and reading a text while the question that failed is still being
 * left would be a read recorded against it.
 */
public final class WhereItFailed extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private transient SourcePos body;
    private String module;
    private transient SourceLayouts texts;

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

    /** That it failed reading the body written at {@code body}, unless one nearer said so. */
    public void inTheBodyAt(SourcePos body) {
        if (this.body == null) {
            this.body = body;
        }
    }

    /**
     * That it failed working out a question about {@code module}, whose places {@code texts} puts
     * in lines and columns, unless one nearer said so.
     */
    public void workingOut(String module, SourceLayouts texts) {
        if (this.module == null) {
            this.module = module;
        }
        if (this.texts == null) {
            this.texts = texts;
        }
    }

    @Override
    public String getMessage() {
        String writtenAt = bodyWrittenAt();
        if (writtenAt != null) {
            return "in the body written at " + writtenAt;
        }
        return module == null ? "in a question about the whole compilation"
                : "in module " + module;
    }

    private String bodyWrittenAt() {
        if (body == null || texts == null
                || !(body.quotedFrom() instanceof QuotedFrom.ASourceThisCompileHolds(var file))) {
            return null;
        }
        try {
            PhysicalPos at = texts.resolve(body);
            return at == null ? null : file.value() + ":" + at.line() + ":" + at.column();
        } catch (RuntimeException unresolved) {
            // Said beside a failure that is being reported, and a place that cannot be put in
            // lines must not take the failure's place.
            return null;
        }
    }
}
