package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.conformance.ConformanceCorpus;
import souther.compiler.diag.SourceRendering;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.meta.ModulePath;
import souther.compiler.report.AdequacyReport;
import souther.compiler.report.GeneratedRows;
import souther.test.ClosedWorldContract;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every question this compiler declares is one a run over the corpus reaches, or one written down as
 * outside a run — for want of the input it takes, or for want of anything that reads its answer.
 *
 * <p>A question nobody asks is a question nothing checks. What is kept in an answer, whether two
 * compiles of one source answer alike, what a report says — every one of those is held against the
 * answers a run happens to produce, so a family of questions no run reaches is outside all of it and
 * says so nowhere. That is not something the checks themselves can notice: they compare what they
 * found with what is written down, and both are silent about a question that was never put.
 *
 * <p>So the vocabulary is closed from both ends. What the compiler declares is read off the compiled
 * classes rather than off a list somebody maintains — a list is a second truth, and the day a key is
 * added and not registered is the day it says the coverage is whole. What a run reaches is the union
 * of what this project's own operations ask for. Between them:
 *
 * <pre>declared = reached ⊎ what a batch run has no input for ⊎ what no batch result reads</pre>
 *
 * <p>and the union is disjoint, so a question written down as outside a run that a run turns out to
 * reach is a failure as much as one in neither.
 *
 * <p>Two ways of being outside a run and not one, because they are refuted by different things. The
 * first is refuted by a corpus: write a source that puts a cursor somewhere and the question becomes
 * askable. The second is refuted by a consumer: the input has been there all along, and what is
 * missing is anything in a batch result that depends on the answer. Held as one set, a question of
 * the second kind would be excused by a sentence written about the first, which is true of none of
 * them.
 *
 * <p><b>Operations and not questions.</b> What is run below is what this project does — analyse and
 * report, offer rows, ask what a module declares, build at the level a build measures at. Which
 * questions that reaches is the consequence. Written the other way round, with a fixture per key,
 * the suite would be a list of stimuli invented to reach a list, and a question added to one of these
 * operations would arrive uncovered while the arithmetic still added up.
 */
@ClosedWorldContract
class EveryQuestionThisCompilerDeclaresIsReachedOrOutsideABatchRunTest {

    /**
     * The questions a batch run has no input for.
     *
     * <p>Every one of them takes a place in a text that somebody's cursor is at, or is reached only
     * from one that does. A compilation of a set of sources has no such place, so these are not
     * questions the operations below could be made to reach by writing a better corpus — the input
     * they take does not exist in a batch run at all.
     *
     * <p>What this does not say is that they go unasked. {@code souther-lsp} asks them, and whether
     * that vocabulary is closed the way this one is closed is a question about the editor and is not
     * answered here.
     */
    private static final Set<String> NO_INPUT_IN_A_BATCH_RUN = Set.of(
            "souther.compiler.query.Bodies$ContractCapabilities",
            "souther.compiler.query.Names$DeclaredAt",
            "souther.compiler.query.Names$DenotedAt",
            "souther.compiler.query.Names$Reachable",
            "souther.compiler.query.Names$TypeAt",
            "souther.compiler.query.Names$UsesOf",
            "souther.compiler.query.Names$ValueAt",
            "souther.compiler.query.Names$ValueDenotedAt",
            "souther.compiler.query.Names$ValueUsesOf",
            "souther.compiler.query.Shapes$InvariantCapabilities");

    /**
     * The questions no batch result reads, and why each of them does not.
     *
     * <p>A batch run can put these: they take a module name, which it has. What it has no use for is
     * the answer — nothing a compilation produces rests on one, because what does is outside the
     * compiler. Asking one from an operation here to make this arithmetic balance would file a
     * dependency in the graph that no reader of the result stands behind, and every question this
     * test exists to notice could be excused the same way.
     *
     * <p>One entry per question, each with its own reason. There is no rule of the form "everything a
     * tooling boundary asks belongs here": what a package a key was written in says about who reads
     * it is nothing, and a rule of that shape would admit the next key without anyone stating why it
     * is not read. A reason is written where the exemption is claimed, so a claim that stops being
     * true is a line that has to be edited.
     *
     * <p>And it is a claim that expires. {@link #andNothingReachedIsWrittenDownAsOutsideARun} fails
     * on an entry here that a run does reach, so the day a batch result comes to read one of these,
     * the line saying nothing does is the thing that has to go.
     */
    private static final Map<String, String> NO_BATCH_CONSUMER = Map.of(
            Sites.Authored.class.getName(),
            "where a module's source was written, occurrence by occurrence — a projection for a"
                    + " reader outside the compiler, and no answer of a batch compilation reads it",
            Names.Listings.class.getName(),
            "what each entry of a module's exposing clause and import lines names — the answer an"
                    + " editor goes to, shows and renames from at a list. What a batch compile"
                    + " checks a list against is the scope the lines settle, and nothing it produces"
                    + " rests on this",
            Names.HandedOver.class.getName(),
            "what an import entry written where no claim is made names — a line in a file the"
                    + " compile could not read, which an editor still answers about. A batch"
                    + " compile reads only what it can parse, and settles its lines as claims",
            Names.Injections.class.getName(),
            "which parameter of a module's lets injects which behavior, as the places an editor"
                    + " renames a behavior at. A batch compile checks an injection where it aligns"
                    + " the let with its behavior, and nothing it produces rests on this",
            Bodies.DeclaredParameters.class.getName(),
            "what a module's behaviors declare their parameters to be, worked out once per"
                    + " revision so that the answers an editor asks about one buffer share it. What"
                    + " a batch compile reads a parameter's type through is the reading of the body"
                    + " it is in, and nothing it produces rests on this list",
            Bodies.DeclaredParameterBindings.class.getName(),
            "the same facts under the binding each is for, which is the table the walk that says"
                    + " what an expression is declared to be looks a name up in. That walk is"
                    + " reached from the editor's snapshot, and no answer of a batch compilation"
                    + " reads it",
            Shapes.TypeAlternatives.class.getName(),
            "how a sum or a behavior's answer union travels at a boundary, read by"
                    + " program.CheckedProgramAssembler for the snapshot an output outside this"
                    + " compiler reads — CheckedProgram.of has no caller among this project's own"
                    + " operations, so nothing a batch run performs builds one",
            Output.SayingWhereRunsStop.class.getName(),
            "the classes generated to say where each step that may end a run is written, for a"
                    + " test that holds what a report says of a step to where the program stops."
                    + " Nothing a batch compilation produces runs them: what it emits, ships or"
                    + " evaluates is generated without saying");

    /** What the scan counted, worked out when a test first asks and kept for the rest: nothing it
     *  reads changes while the tests run, and each of them would otherwise scan again. */
    private static Set<String> declaredOnce;

    /** What the scan counted, whether or not it read everything it found. */
    private static synchronized Set<String> declared() throws Exception {
        if (declaredOnce == null) {
            Set<String> out = new TreeSet<>();
            DeclaredQuestions.found(scanned()).forEach(each -> out.add(each.getName()));
            declaredOnce = Collections.unmodifiableSet(out);
        }
        return declaredOnce;
    }

    /** The scan itself, made once: what it counted and whether it read all it found are two
     *  questions about one scan. */
    private static Covered<Class<?>> scannedOnce;

    private static synchronized Covered<Class<?>> scanned() throws Exception {
        if (scannedOnce == null) {
            scannedOnce = DeclaredQuestions.scan();
        }
        return scannedOnce;
    }

    /** Where the query vocabulary is kept. */
    private static final String WHERE_QUESTIONS_LIVE = "souther.compiler.query.";

    /**
     * And every question is declared where the vocabulary is kept.
     *
     * <p>Its own claim rather than something the scan assumes. What the scan counts is every key
     * this compiler has, wherever it was written; that they are all written in one place is a fact
     * about how the compiler is arranged, and a key put somewhere else moves the vocabulary rather
     * than escaping the count.
     */
    @Test
    void everyQuestionIsDeclaredWhereTheyBelong() throws Exception {
        Set<String> elsewhere = new TreeSet<>();
        declared().stream().filter(each -> !each.startsWith(WHERE_QUESTIONS_LIVE))
                .forEach(elsewhere::add);

        assertEquals(Set.of(), elsewhere,
                "a question declared outside " + WHERE_QUESTIONS_LIVE + ", which moves where this"
                        + " compiler keeps what it can be asked");
    }

    /**
     * The scan read every class it found.
     *
     * <p>Asked before the arithmetic is. A class the scan cannot load drops out of the left-hand
     * side, and every equation below goes on balancing over a world one question smaller — which is
     * the failure this whole test exists to prevent, arriving through the thing that counts.
     */
    @Test
    void theScanReadEveryClassItFound() throws Exception {
        Set<String> fellShort = new TreeSet<>();
        if (scanned() instanceof Covered.Partly<Class<?>>(List<Class<?>> _, List<Gap> gaps)) {
            gaps.forEach(each -> fellShort.add(each.toString()));
        }

        assertEquals(Set.of(), fellShort,
                "a class the scan could not load, so the vocabulary it counted is smaller than the"
                        + " one that is there");
    }

    /** What the operations below reached, worked out when a test first asks and kept for the rest:
     *  three tests read it, and each would otherwise run every operation over every corpus. */
    private static Set<String> reachedOnce;

    private static synchronized Set<String> reached() {
        if (reachedOnce == null) {
            reachedOnce = Collections.unmodifiableSet(workedOutWhatIsReached());
        }
        return reachedOnce;
    }

    /** And every question this project's own operations put over the corpus. */
    private static Set<String> workedOutWhatIsReached() {
        Set<String> out = new TreeSet<>();
        for (ConformanceCorpus corpus : ConformanceCorpus.all()) {
            // Analysing a corpus and writing the report, which is `souther examples`; what that
            // command says before it measures; offering an author the rows nothing covers, which
            // is `souther examples --generate`; and asking a compilation what a module declares,
            // which is what the command line reads to narrow what it is about to do to one
            // behavior. One analysis asked all four: what is kept is every question any of them
            // put, and a question one of them put is in the store whichever of them came first.
            ConformanceCorpus.Analysed analysed = corpus.analyse();
            Compilation compilation = analysed.answered();
            ConditionsReadThroughTooManyChoices.toldOf(compilation);
            GeneratedRows.of(compilation, null, null,
                    new SourceRendering(corpus.names(), compilation.texts())).textInEnglish();
            compilation.modules().forEach(compilation::declaredBehaviors);
            into(compilation, out);

            // And a build, which measures what the rows already established and composes no values.
            // Its own operation and not a smaller `souther examples`: what it asks for at a line is a
            // different question from what a search of that line asks.
            into(ACompiledModel.refusedWith(refusalsOf(compilation),
                    Compiler.analyzedModules(corpus.sources(), ModulePath.EMPTY, new ArrayList<>(),
                            Adequacy.Asked.warningsAt(Adequacy.Level.WITNESS))), out);
        }
        // And the same operation over a model that reads a module this compile holds no source for,
        // which is the other world this compiler works in.
        into(readingWhatIsPublished(), out);
        // And over a model stating a rule this compiler cannot carry whole, which is the third.
        into(readingARuleThisCannotCarry(), out);
        // And over a model whose author is told what to change, which `souther examples` leaves
        // where measuring it runs into a figure.
        into(leavingWhatIsToBeChanged(), out);
        // And over a model with a mistake in it, which is what a compile reports on.
        into(readingAModelWithAMistakeInIt(), out);
        // And over one whose mistake is in what its author wrote and not in what that expands to.
        into(readingAFunctionUsedAtTwoTypes(), out);
        // And over one that writes a name nothing in it declares.
        into(readingANameNothingDeclares(), out);
        return out;
    }

    /** The codes {@code compilation} is refused with, which the same corpus is refused with at
     *  whichever level it is measured. */
    private static List<String> refusalsOf(Compilation compilation) {
        return compilation.errors().stream().map(each -> each.diagnostic().code()).toList();
    }

    /**
     * Measuring a model whose author is told of a helper to declare, as {@code souther examples}
     * does.
     *
     * <p><b>A world and not a stimulus.</b> What measuring a behavior runs into is asked only of
     * one a change is told for, and no source of the corpus is told of one.
     */
    private static Compilation leavingWhatIsToBeChanged() {
        Compilation compilation = Compilation.ofSource("""
                module told

                let fits (n: Int): Bool = n >= 3

                behavior asked : (a: Int, b: Int) -> Bool
                let asked (a, b) = List.any(n -> fits(n), [ a, b ])
                """, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        compilation.leaveWhatIsToBeChanged();
        ACompiledModel.compiles(compilation);
        AdequacyReport.of(compilation);
        return compilation;
    }

    /**
     * Compiling a model with a mistake in it, and reporting it.
     *
     * <p><b>A world and not a stimulus.</b> Every source of the corpus compiles, so what a report
     * reaches for when it has to tell an author what is wrong is outside every run above. The
     * mistake is an ordinary one: a parameter named like a helper above it, applied as if it were
     * the helper. Saying so points at the helper, and where the helper is written is asked only by
     * a report that points there.
     */
    private static Compilation readingAModelWithAMistakeInIt() {
        Compilation compilation = Compilation.ofSource("""
                module mistaken

                behavior run : (n: Int) -> Int
                partial let count (k: Int): Int = if k <= 0 then 0 else count(k - 1)
                let use (count: Int): Int = count(2)
                let run (n) = use(n)
                """, "Main");
        return ACompiledModel.refusedWith(List.of("E1803"), compilation);
    }

    /**
     * Compiling a model that writes a name nothing in it declares, and reporting it.
     *
     * <p><b>A world and not a stimulus.</b> Which modules there are is asked only by a report that
     * may send the author to one of them; whether there is one of a given name is asked by itself.
     */
    private static Compilation readingANameNothingDeclares() {
        return ACompiledModel.refusedWith(List.of("E1023"), Compilation.ofSource("""
                module mistaken

                let run = nowhere
                """, "Main"));
    }

    /**
     * Compiling a model that uses one function at two types, and reporting it.
     *
     * <p><b>A world and not a stimulus.</b> Each use is expanded with a copy of the function, and
     * every copy holds, so what the author is told is asked of the body as it was written.
     */
    private static Compilation readingAFunctionUsedAtTwoTypes() {
        return ACompiledModel.refusedWith(List.of("E1807"), Compilation.ofSource("""
                module mistaken

                behavior run : (n: Int) -> Int
                let run (n) = {
                    let g = x -> x
                    g(n) + String.length(g("a"))
                }
                """, "Main"));
    }

    /**
     * Analysing a model one of whose rules this compiler has no words for, and writing the report.
     *
     * <p><b>A world and not a stimulus.</b> Every source of the corpus is written so that what it
     * says is read, which leaves out everything a report does when a rule arrives and the reading
     * stops on it: where an author is sent is the part of the clause they wrote rather than the
     * rule, and a condition met on the way to a point is placed where it stands rather than where
     * the reading met it. Both are ordinary report paths over an ordinary model, and no corpus
     * source reaches either — so the model is written here, the way the published one is.
     *
     * <p>The rule is a conditional standing as one part of a clause. It is a shape this reading
     * has no words for, and it is not a comparison or a call, so what an author is sent to is the
     * part it stands in; the comparison beside it is one a search meets on the way to a border
     * point and declines, and that one the module that wrote it places.
     */
    private static Compilation readingARuleThisCannotCarry() {
        Compilation compilation = Compilation.ofSource("""
                module unreadable

                data Flagged = { on: Bool, n: Int }
                    invariant (if n > 0 then on else on) && n > 0

                data Res = { m: Int }

                behavior act : (f: Flagged) -> Res
                    constructs Res

                let act (f) = Res { m = f.n }

                example act
                    | "one" : (Flagged { on = true, n = 3 }) -> Res { m = 3 }
                """, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);
        AdequacyReport.of(compilation)
                .json(SourceRendering.namedByIdentity(compilation.texts()));
        return compilation;
    }

    /**
     * Analysing a model whose rules are partly in a module that was published rather than written
     * here, and writing the report.
     *
     * <p>An operation and not a question, like every other above: what is run is what this project
     * does over a source that imports a compiled module, and which questions that reaches is the
     * consequence. Asked question by question instead, this would be a stimulus invented to reach a
     * list, and the questions a published module brings in later would arrive uncovered while the
     * arithmetic still added up.
     *
     * <p><b>Its own operation and not another corpus.</b> A corpus is a set of sources handed over
     * together, so no {@code .sou} written beside the others makes one of them a module whose text
     * this compile cannot open — that is a fact about how the compile was started rather than about
     * what anybody wrote. So the model is built here, published, and read back.
     *
     * <p>The rule inside the published module is read at two calls, because that is what a reader
     * out here has to be able to be sent to: one rule, out of sight, met twice, and where a report
     * points for each is what the reading that met it says rather than what the rule does.
     *
     * <p>The published module's classes build a behavior of another published module, because a
     * module read off the path is held to how the modules it was built against build what it
     * builds, whatever the reader goes on to use of it.
     *
     * <p>The reader names one type of it by the module's name and no import line, in an expression,
     * where the chain could as well be a field read until it is asked which types the module has.
     * It takes a value of another, so a row composed for it writes that name, and is held to what a
     * value here is called.
     */
    private static Compilation readingWhatIsPublished() {
        Map<String, ClassFileImage> published = Compiler.compileModules(List.of("""
                module base exposing ( twice )

                behavior twice : (n: Int) -> Int
                let twice (n) = n + n
                """, """
                module lib exposing ( wide, doubled, Nothing, Id )
                import base ( twice )

                data Nothing
                data Id = Int

                let wide (n: Int): Bool = n > 10

                behavior doubled : (n: Int) -> Int
                let doubled (n) = twice(n)
                """));
        Compilation compilation = Compilation.ofSources(List.of("""
                module reader

                import lib ( wide )

                let nothing = lib.Nothing

                behavior late : (id: lib.Id) -> Bool
                let late (id) = id.value > 5

                data Low
                data High = { at: Int }

                behavior classify : (n: Int, m: Int) -> High | Low
                    constructs High

                let classify (n, m) = {
                    guard wide(n) else Low
                    guard wide(m) else Low
                    High { at = n }
                }
                """), ModulePath.of(published));
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);
        AdequacyReport.of(compilation);
        return compilation;
    }

    private static void into(Compilation compilation, Set<String> reached) {
        compilation.db().everyAnswer().keySet()
                .forEach(key -> reached.add(key.getClass().getName()));
    }

    /** What is written down as outside a run, whichever of the two reasons it is outside for. */
    private static Set<String> outsideARun() {
        Set<String> out = new TreeSet<>(NO_INPUT_IN_A_BATCH_RUN);
        out.addAll(NO_BATCH_CONSUMER.keySet());
        return out;
    }

    @Test
    void whatIsDeclaredAndNotReachedIsExactlyWhatIsWrittenDownAsOutsideARun() throws Exception {
        Set<String> unreached = new TreeSet<>(declared());
        unreached.removeAll(reached());

        assertEquals(outsideARun(), unreached,
                "a question this compiler declares that no run of the corpus asks. Either an"
                        + " operation above is missing one, or the question takes an input a batch"
                        + " run does not have, or nothing a batch run produces reads its answer —"
                        + " and the last two are the two sets beside it");
    }

    /**
     * And nothing is in both.
     *
     * <p>The other half of the partition. A question written down as one a run does not put, and then
     * put by one, is a line nobody would ever be made to remove — the sets above would go on excusing
     * a question that no longer needs excusing, and the next one filed beside it would inherit the
     * excuse. It is what makes the second set an account of where the compiler stands today rather
     * than a list things are added to.
     */
    @Test
    void andNothingReachedIsWrittenDownAsOutsideARun() {
        Set<String> both = new TreeSet<>(reached());
        both.retainAll(outsideARun());

        assertEquals(Set.of(), both,
                "a question a run reaches and this says is outside one");
    }

    /**
     * And the two reasons for being outside a run are two.
     *
     * <p>A question in both would be excused twice and refuted by neither: removing the entry that
     * has stopped being true leaves the other one standing, and nothing says which of the two was the
     * reason.
     */
    @Test
    void andNoQuestionIsOutsideARunForBothReasons() {
        Set<String> both = new TreeSet<>(NO_INPUT_IN_A_BATCH_RUN);
        both.retainAll(NO_BATCH_CONSUMER.keySet());

        assertEquals(Set.of(), both,
                "a question written down as one a batch run cannot put and as one whose answer"
                        + " nothing reads");
    }

    /**
     * And every question a run reaches is one the scan found.
     *
     * <p>What holds the discovery to the vocabulary. A key declared outside the package this scans
     * would leave the arithmetic above adding up over a smaller world, and the question would be
     * unwatched for exactly the reason this test exists.
     */
    @Test
    void andEveryQuestionAskedIsOneTheScanFound() throws Exception {
        Set<String> unknown = new TreeSet<>(reached());
        unknown.removeAll(declared());

        assertEquals(Set.of(), unknown,
                "a question asked whose key the scan of the query package did not find");
    }
}
