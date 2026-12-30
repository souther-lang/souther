package souther.compiler.query;

import souther.compiler.execute.jvm.JvmProgramImage;
import souther.compiler.execute.jvm.JvmProgramImages;
import souther.compiler.generated.EvaluationArtifact;
import souther.compiler.generated.MemoryClassLoader;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.observe.ArmObservation;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * How this compiler answers what the JVM implementation needs of it.
 *
 * <p>The one place that knows both. {@code ProgramExecution} is asked in the language's words and
 * the implementation behind it is the JVM's, so something has to turn "the classes of this module"
 * into the query that produces them — and if that something were the implementation, a second one
 * would begin by learning this compiler's query graph, which is the dependency this whole boundary
 * exists to turn around.
 *
 * <p>The same arrangement the checked-program boundary has: one adapter reads the compilation, and
 * nothing on the other side of it does.
 */
final class QueryJvmProgramImages implements JvmProgramImages {

    private final Db db;
    /**
     * The loader each module's classes stand in, one for every reading of it.
     *
     * <p>Every source that writes a row about a module reads its program, and a loader for each
     * would define the module's classes once for every one of them. One is held for as long as the
     * store keeps the answer it is over ({@link #dropWhatTheStoreDropped}).
     */
    private final Map<String, LoaderOverClasses<ClassLoader>> compileTime = new HashMap<>();
    private final Map<String, LoaderOverClasses<MemoryClassLoader>> evaluated = new HashMap<>();

    QueryJvmProgramImages(Db db) {
        this.db = db;
    }

    /** Lets go of every loader over an answer the store no longer keeps. */
    void dropWhatTheStoreDropped() {
        compileTime.keySet().removeIf(module -> !db.isComputed(new Output.Linked(module)));
        evaluated.keySet().removeIf(module -> !db.isComputed(evaluationOf(module)));
    }

    private Output.EvaluationLinked evaluationOf(String module) {
        return new Output.EvaluationLinked(module, Adequacy.armsAsked(db));
    }

    @Override
    public ClassLoader compileTimeLoader(String module) {
        Map<String, ClassFileImage> classes = db.ask(new Output.Linked(module)).value();
        return classes == null ? null
                : compileTime.computeIfAbsent(module, _ -> new LoaderOverClasses<>())
                        .of(classes, () -> Output.loader(db, classes));
    }

    /**
     * The one program, read off what this compilation measures. Recording the arms is the only way
     * the two programs differ, and the recording one may stand wherever the other would: a probe or
     * an arm rewrite does nothing unless a run is recording or rewriting, and measuring never makes
     * a module that compiles into one that does not ({@code Backend.generate} writes a method again
     * without what it could not hold).
     */
    @Override
    public JvmProgramImage evaluating(String module) {
        EvaluationArtifact program = db.ask(evaluationOf(module)).value();
        if (program == null) {
            return null;
        }
        MemoryClassLoader loader = evaluated.computeIfAbsent(module, _ -> new LoaderOverClasses<>())
                .of(program.classes(), () -> new MemoryClassLoader(program.classes(),
                        Output.evaluationLoader(db)));
        // Read when something has to be held to a declaration rather than now: a compile's own
        // answers are of the module being evaluated by being of this compile of it, and every
        // answer a run has today is one of those.
        return new JvmProgramImage(program, loader, () -> Output.declarationsRead(db));
    }

    @Override
    public RowsBeside besideTheRowsOf(String module, Set<String> declaring) {
        JvmProgramImage image = evaluating(module);
        if (image == null) {
            return null;
        }
        // Each as its own rows are evaluated, which is what holds everything they name: a module
        // only they reach is in no program but that one. Of each module whose rows are read the
        // classes that hold what they are run by have to stand, this one's among them, and of every
        // other the model, which is one answer in all of these.
        Map<String, ClassFileImage> classes = new LinkedHashMap<>();
        Map<String, ClassFileImage> withTheirRows = new LinkedHashMap<>();
        Set<String> of = new LinkedHashSet<>();
        for (String each : declaring) {
            EvaluationArtifact theirs =
                    db.ask(new Output.EvaluationLinked(each, ArmObservation.OMIT)).value();
            if (theirs != null) {
                classes.putAll(theirs.classes());
                withTheirRows.putAll(db.ask(
                        new Output.Evaluated(each, ArmObservation.OMIT,
                                ModuleReading.WITH_ITS_ROWS)).value().classes());
                of.add(each);
            }
        }
        if (of.isEmpty()) {
            return new RowsBeside(image.loader(), of);
        }
        classes.putAll(image.program().classes());
        classes.putAll(withTheirRows);
        return new RowsBeside(new MemoryClassLoader(Collections.unmodifiableMap(classes),
                Output.evaluationLoader(db)), of);
    }
}
