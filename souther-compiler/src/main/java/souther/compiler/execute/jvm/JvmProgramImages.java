package souther.compiler.execute.jvm;

import souther.compiler.generated.MemoryClassLoader;

import java.util.Set;

/**
 * Where the JVM implementation gets the classes of the compile it is running.
 *
 * <p>Only this implementation's, and deliberately so. What a compile emitted is not a fact about a
 * Souther program, so it does not cross {@code ProgramExecution} in either direction; but the
 * implementation that runs the JVM program cannot make those classes itself either, because making
 * them is the compiler answering its own questions. This is the one seam between the two, and it is
 * named in the machine's words because both of its sides are the machine.
 *
 * <p>What crosses it is a loader and not the emitted set. A caller handed the classes would have to
 * decide how they are defined and what stands behind them, and that decision is the reason a value
 * built here and one built by the parent are the same type rather than two under one name.
 */
public interface JvmProgramImages {

    /**
     * The loader compile-time code of {@code module} runs against: this compilation's classes over
     * the ones the projects it depends on already built.
     *
     * <p>Null where this compile has no class set for the module. Nothing was emitted to run, which
     * is not a fault of the program being asked about — the caller answers that the question was
     * not decided here, and the check that runs when the program does still applies.
     */
    ClassLoader compileTimeLoader(String module);

    /**
     * The program this compilation evaluates {@code module} as, recording the arms where the
     * compilation measures them.
     *
     * <p>One for each module evaluated, and every reading of the module is of it: its rows, its
     * tables, the values a search builds and the rows a search tries. Which one is not the caller's
     * to say. A reading that named the program recording nothing while the rows ran on the
     * recording one would have the module generated twice, and the two programs differ only in
     * calls that record and do nothing when no run is recording. A module it imports is linked in
     * as the program recording nothing, whatever this answers for the module itself: a recording is
     * the evaluated module's, and an import's probes would write the import's numbers into it.
     *
     * <p>Null where this compile could not make it. The rows are then not run, which is not a fault
     * of the model they are about — the caller says what that means for what it was asked.
     */
    JvmProgramImage evaluating(String module);

    /**
     * The loader of what {@link #evaluating} answers for {@code module}, with everything the rows
     * of each of {@code declaring} are run with defined in it as well.
     *
     * <p>A program holds the models of the modules it reaches and nothing of their rows, so reading
     * another module's rows beside this one's takes them asked for by name. One loader and not a
     * second over the first: a module's rows and its model are of one package, which is one package
     * only within a loader.
     *
     * <p>Null where this compile could not make the module's own program.
     */
    RowsBeside besideTheRowsOf(String module, Set<String> declaring);

    /**
     * A loader the rows of several modules are read on.
     *
     * @param of which of the modules asked for have their rows in it. One this compile could not
     *           make the program of is not among them, which is said where its own rows are run and
     *           is nothing about the others
     */
    record RowsBeside(MemoryClassLoader loader, Set<String> of) {
        public RowsBeside {
            of = Set.copyOf(of);
        }
    }
}
