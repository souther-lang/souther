package souther.architecture;

import souther.architecture.ARosterWrittenByName.Told;
import souther.compiler.publish.DocumentArray;
import souther.compiler.query.BorderObligationPointAssessment;
import souther.compiler.report.Subject;

import tools.jackson.databind.node.ObjectNode;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.lang.classfile.MethodModel;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.FieldRefEntry;
import java.lang.classfile.constantpool.LoadableConstantEntry;
import java.lang.classfile.constantpool.MethodHandleEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Who may say what a rule handle reads as, and which fields of the document one is written into.
 *
 * <p>The document says how a reader is sent to a rule in five fields, and the schema says of each
 * that it carries such a handle. What holds those two lists together is a comparison between the
 * schema and {@code RuleHandleSurface} — and that comparison is worth what the surface is worth: if
 * a handle can reach a document field without going through one, the enum is a list of the places
 * somebody remembered, which is the thing this whole issue is about one layer up.
 *
 * <p>So it is read off the compiled classes rather than trusted. Two questions, and neither is
 * answerable by looking at the enum: who renders a handle at all, and which fields are written
 * through it. A renderer reached by a method reference renders as surely as one called here, which
 * is the other reason to read the classes rather than the source.
 *
 * <p>What the rows leave open is deliberate: a class may put whatever string it likes under whatever
 * key. What it cannot do is get a rule handle's words without appearing here.
 */
class WhoMaySayWhatARuleHandleReadsAsTest {

    private static final String PROSE = "souther/compiler/publish/RuleHandleProse";

    private static final String SURFACE = "souther/compiler/publish/RuleHandleSurface";

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    /** The two writers these rows are about, as a class file names them. */
    private static final String REPORT = "souther/compiler/report/AdequacyReport";

    private static final String ROWS = "souther/compiler/report/GeneratedRows";

    /**
     * The names several members of this writer wear, and which parameter says which.
     *
     * <p>This writer says a partition in the report a person reads and in the document a consumer
     * keys on, and both are called {@code partition}. What each of them is handed to write into is
     * what tells them apart, and it is what tells the lambdas written inside them apart as well —
     * prose goes into a {@code StringBuilder}, and the document into a node or an array of one.
     */
    private static final Told PARTITION_IN_PROSE =
            Told.takingA(REPORT, "partition", 0, StringBuilder.class);

    private static final Told PARTITION_IN_THE_DOCUMENT =
            Told.takingA(REPORT, "partition", 0, ObjectNode.class);

    private static final Told INSIDE_THE_PARTITION_IN_PROSE =
            Told.takingA(REPORT, "partition$lambda", 0, StringBuilder.class);

    private static final Told INSIDE_THE_PARTITION_IN_THE_DOCUMENT =
            Told.takingA(REPORT, "partition$lambda", 0, DocumentArray.class);

    private static final Told SAID_OF_A_SUBJECT = Told.takingA(REPORT, "said", 0, Subject.class);

    /**
     * The block's words for a point of a body's line, which a finding about the point and a row
     * handed for it both ask. The other {@code about} of the block says a finding and hands a
     * point to this one.
     */
    private static final Told SAID_OF_A_POINT =
            Told.takingA(ROWS, "about", 0, BorderObligationPointAssessment.class);

    private static final List<Told> TOLD_APART = List.of(PARTITION_IN_PROSE,
            PARTITION_IN_THE_DOCUMENT, INSIDE_THE_PARTITION_IN_PROSE,
            INSIDE_THE_PARTITION_IN_THE_DOCUMENT, SAID_OF_A_SUBJECT, SAID_OF_A_POINT);

    /**
     * Every class that asks what a handle reads as outside a document, and why it may.
     *
     * <p>Two, and both write the report a person reads. {@code AdequacyReport} says a rule in the
     * lines under a behavior; {@code GeneratedRows} says the same rule beside a row it composed, and
     * says it that way so that a reader meeting the finding in both places meets one sentence.
     *
     * <p>A row added here is a place that turns a handle into words with no field of the schema
     * behind it. That is what a document field written past the surface would look like from here,
     * and it is why this list is short on purpose.
     */
    private static final List<String> SAYING_IT_IN_PROSE = List.of(
            REPORT + "#cited",
            REPORT + "#declared",
            INSIDE_THE_PARTITION_IN_PROSE.spelt(),
            PARTITION_IN_PROSE.spelt(),
            SAID_OF_A_SUBJECT.spelt(),
            SAID_OF_A_POINT.spelt(),
            // And the same block saying which rule gave the offer no value, which is the same
            // reader meeting the same rule: told that a search was short of what the rules leave
            // and not told which rule, they have every rule of the position to look at.
            ROWS + "#gaveNothing",
            // And the rule a run of a row composed there stopped at, beside the same word: told
            // that no row was run to an answer and not which rule refused it, a reader has every
            // construction and ensures of the body to look at.
            ROWS + "#ruleHandleSaid");

    /**
     * And every class that writes one into the document, which is one.
     *
     * <p>The document is written in one place, so a second row here is a second writer — and two
     * writers of one document are two vocabularies for a consumer to learn.
     */
    private static final List<String> WRITING_IT_INTO_THE_DOCUMENT = List.of(
            REPORT + "#about",
            // The rule a search of a decision rule was given no value by, written where that search
            // is. The same rule reaches a consumer under the position as well, and the two are one
            // piece of news only while both are handles.
            REPORT + "#causes",
            // The rule a line of which was not worked out for its many cases, or was read all the
            // same at a cost, beside what those cases were or the helper they choose among: the
            // same rule the partition's own entries name for why.
            REPORT + "#caseRowOf",
            REPORT + "#finding",
            REPORT + "#obligations",
            // The rule a run of a row stopped at, beside the combination no row was found for: the
            // same rule the human lines name through the rendering.
            REPORT + "#runsStopped",
            INSIDE_THE_PARTITION_IN_THE_DOCUMENT.spelt(),
            PARTITION_IN_THE_DOCUMENT.spelt());

    @Test
    void everyClassThatTurnsARuleHandleIntoWordsIsWrittenDown() {
        assertEquals(ARosterWrittenByName.asItHandsThemBack(SAYING_IT_IN_PROSE),
                naming(PROSE, "said"),
                "a class here turns a handle into words with nothing in the schema behind it, which"
                        + " is what a document field written past the surface looks like");
    }

    @Test
    void andEveryClassThatWritesOneIntoTheDocumentIsWrittenDown() {
        assertEquals(ARosterWrittenByName.asItHandsThemBack(WRITING_IT_INTO_THE_DOCUMENT),
                naming(SURFACE, "put"),
                "the document is written in one place, and a handle reaches a consumer through the"
                        + " fields that place names");
    }

    /**
     * And every field the surface declares is one the writer writes.
     *
     * <p>The other direction. A constant nobody names is a field the schema is held to carry a
     * handle in while nothing puts one there — the comparison against the schema would pass, and
     * what it would be comparing is two lists of intentions.
     */
    @Test
    void andEveryFieldTheSurfaceDeclaresIsOneSomethingWrites() {
        assertEquals(surfaceConstants(), used(SURFACE),
                "the fields the surface declares and the fields something writes through");
    }

    /**
     * Every method calling {@code member} on {@code owner}, as the class and the method.
     *
     * <p>The method and not the class, because the class is not the boundary. One class writes the
     * report a person reads and the document a consumer keys on, so a class allowed to say a handle
     * in prose is a class that may put those words under any field of the document and add no row
     * here. Which method it happened in is what tells those two apart.
     */
    private static List<String> naming(String owner, String member) {
        Walked all = walked();
        Set<String> found = new TreeSet<>();
        all.calling().forEach((method, called) -> {
            if (called.contains(owner + "#" + member)) {
                found.add(method);
            }
        });
        return new ARosterWrittenByName(all.methods(), TOLD_APART).namesOf(found);
    }

    /**
     * What one walk over the repository's modules finds.
     *
     * @param methods every method they compiled, which is the population a row's name is read
     *                against
     * @param calling which of the two members this is about each method calls, where it calls one
     */
    private record Walked(Set<String> methods, Map<String, Set<String>> calling) {
    }

    private static Walked walked;

    /** The walk, made once for the two rosters read from it. */
    private static synchronized Walked walked() {
        if (walked == null) {
            Set<String> methods = new TreeSet<>();
            Map<String, Set<String>> calling = new TreeMap<>();
            for (Path module : COMPILED.modules()) {
                for (ClassModel each : COMPILED.classesOf(module)) {
                    for (MethodModel method : each.methods()) {
                        String said = said(each, method);
                        methods.add(said);
                        Set<String> called = calledBy(method);
                        if (!called.isEmpty()) {
                            calling.computeIfAbsent(said, _ -> new TreeSet<>()).addAll(called);
                        }
                    }
                }
            }
            walked = new Walked(methods, calling);
        }
        return walked;
    }

    /** Given back when the class is done: a fork keeps its JVM for the classes after this one. */
    @AfterAll
    static void released() {
        walked = null;
    }

    /**
     * The method somebody wrote, as the owner, what it is called and what it takes.
     *
     * <p>A lambda is compiled to a method of its own, named after the one it was written in and
     * numbered within the class. The number moves when a lambda is added anywhere above it, so it
     * is dropped: what a lambda is called here is the method it was written in, and the lambdas of
     * one method are several members of that name for the roster to tell apart the way it tells
     * any others apart.
     */
    private static String said(ClassModel owner, MethodModel method) {
        String compiled = method.methodName().stringValue();
        String called = compiled.startsWith("lambda$")
                ? compiled.substring("lambda$".length(), compiled.lastIndexOf('$')) + "$lambda"
                : compiled;
        return owner.thisClass().asInternalName() + "#" + called
                + method.methodType().stringValue();
    }

    /**
     * Which of {@code RuleHandleProse}'s {@code said} and {@code RuleHandleSurface}'s {@code put}
     * {@code method}'s own code names.
     *
     * <p>Called, or handed to something that will call it. A method reference compiles to an
     * {@code invokedynamic} whose bootstrap carries the target as a method handle, and nothing in
     * the method's instructions names the target at all — so a walk over calls alone answers no for
     * {@code RuleHandleProse::said}, which renders a handle as surely as calling it. The claim to
     * read both is what makes this a walk over compiled classes rather than over the source.
     */
    private static Set<String> calledBy(MethodModel method) {
        Set<String> found = new TreeSet<>();
        method.code().ifPresent(code -> code.forEach(element -> {
            if (element instanceof InvokeInstruction called) {
                addIfAsked(found, called.owner().name().stringValue(), called.name().stringValue());
            } else if (element instanceof InvokeDynamicInstruction dynamic) {
                for (LoadableConstantEntry argument
                        : dynamic.invokedynamic().bootstrap().arguments()) {
                    if (argument instanceof MethodHandleEntry handle) {
                        addIfAsked(found, handle.reference().owner().name().stringValue(),
                                handle.reference().name().stringValue());
                    }
                }
            }
        }));
        return found;
    }

    private static void addIfAsked(Set<String> found, String owner, String member) {
        if ((owner.equals(PROSE) && member.equals("said"))
                || (owner.equals(SURFACE) && member.equals("put"))) {
            found.add(owner + "#" + member);
        }
    }

    /**
     * Every constant of {@code owner} that some other class reads.
     *
     * <p>The owner itself is passed over. An enum's own class file names every constant it declares,
     * because that is where they are made — counted, this would answer that every field the surface
     * declares is written and go on answering it with nothing writing any of them.
     */
    private static Set<String> used(String owner) {
        Set<String> found = new TreeSet<>();
        for (Path module : COMPILED.modules()) {
            for (ClassModel each : COMPILED.classesOf(module)) {
                if (each.thisClass().asInternalName().equals(owner)) {
                    continue;
                }
                for (PoolEntry entry : each.constantPool()) {
                    if (entry instanceof FieldRefEntry read
                            && owner.equals(read.owner().name().stringValue())
                            && surfaceConstants().contains(read.name().stringValue())) {
                        found.add(read.name().stringValue());
                    }
                }
            }
        }
        return found;
    }

    /**
     * The fields the surface declares, read off the enum rather than written here.
     *
     * <p>Loaded by name, because this module compiles against the compiler and a list of constants
     * copied into a test is one more list to keep — which is the shape being checked.
     */
    private static Set<String> surfaceConstants() {
        Set<String> out = new TreeSet<>();
        try {
            for (Object each : Class.forName(SURFACE.replace('/', '.')).getEnumConstants()) {
                out.add(((Enum<?>) each).name());
            }
        } catch (ClassNotFoundException e) {
            throw new AssertionError("the surface this is about is on the classpath", e);
        }
        return out;
    }












}
