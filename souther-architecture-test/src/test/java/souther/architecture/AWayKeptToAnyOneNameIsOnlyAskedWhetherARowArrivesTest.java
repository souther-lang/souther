package souther.architecture;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Who makes a way without saying which elements of a container its border reads.
 *
 * <p>What a composer is handed of a way has room for one element of each container, and of a way no
 * border was named for it is the first one the way met. A point, a class or a premise of one
 * element composed with such a way is composed with a region kept to another element's name, and
 * what comes of that is a point refuted for no reason. A way that something is composed against
 * says the elements the border reads, by whoever has the border.
 *
 * <p>So the methods that may make one without are held to a list, and a method added to it has to
 * say that it only asks whether a row arrives. By method and not by class, since a class that asks
 * whether a row arrives may also hold the reader a point is composed against. Read off the compiled
 * classes, and compared whole.
 */
class AWayKeptToAnyOneNameIsOnlyAskedWhetherARowArrivesTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    private static final String WAY = "souther/compiler/partition/WayToTheBorder";

    /** What making a way of its conditions alone takes. */
    private static final String OF_CONDITIONS_ALONE = "(Ljava/util/List;)V";

    /**
     * Where one is made, and what is asked of it.
     *
     * <p>{@code ReachingCuts#held} asks what a condition coming out one way takes of a row, and
     * {@code #neverTogether} whether two ways can hold together; {@code
     * ComparisonReadings#mayEvaluate} and {@code WayThroughAClause#mayReachTheNext} ask whether
     * the next statement may be reached; {@code DecisionNaming#noInputTakes} asks whether any input
     * takes a path; {@code StopsOfABody#wayToAStepMetOnce} is asked which ways to a step a row may
     * take; {@code AnAnswerComposed#composedAlong} narrows a region by one condition at a time, beside which
     * there is no other element to tell it from; {@code ReachingCuts#askedByAll} asks what every
     * copy of a part asks, which is read for whether a way beside it takes a row; and
     * {@code DecisionReading#states} and {@code #statesToACase} state the way a rule is reached
     * on, which is read for whether a row arrives and as a region a row for a case is looked for
     * in, wider than the rows that arrive and never narrower.
     */
    private static final List<String> MAKERS = List.of(
            "souther/compiler/partition/AnAnswerComposed#composedAlong",
            "souther/compiler/partition/ComparisonReadings#mayEvaluate",
            "souther/compiler/partition/DecisionNaming#noInputTakes",
            "souther/compiler/partition/DecisionReading#states",
            "souther/compiler/partition/DecisionReading#statesToACase",
            "souther/compiler/partition/ReachingCuts#askedByAll",
            "souther/compiler/partition/ReachingCuts#held",
            "souther/compiler/partition/ReachingCuts#neverTogether",
            "souther/compiler/partition/StopsOfABody#wayToAStepMetOnce",
            "souther/compiler/partition/WayThroughAClause#mayReachTheNext");

    /** The method a call is written in, by its class and name: a lambda or a nested class is
     *  taken as the method it is written inside. */
    private static String methodOf(ClassModel owner, MethodModel method) {
        String in = owner.thisClass().asInternalName();
        String name = method.methodName().stringValue();
        if (name.startsWith("lambda$")) {
            name = name.substring("lambda$".length(), name.lastIndexOf('$'));
        }
        return (in.contains("$") ? in.substring(0, in.indexOf('$')) : in) + "#" + name;
    }

    @Test
    void theseAreTheOnlyMethodsThatMakeOne() {
        TreeSet<String> making = new TreeSet<>();
        for (ClassModel owner : COMPILED.classesOf(COMPILED.module("souther-compiler"))) {
            for (MethodModel method : owner.methods()) {
                for (CodeModel code : method.code().stream().toList()) {
                    for (CodeElement element : code.elementList()) {
                        if (element instanceof InvokeInstruction invoke
                                && invoke.owner().asInternalName().equals(WAY)
                                && invoke.name().stringValue().equals("<init>")
                                && invoke.type().stringValue().equals(OF_CONDITIONS_ALONE)) {
                            making.add(methodOf(owner, method));
                        }
                    }
                }
            }
        }
        assertEquals(MAKERS, List.copyOf(making),
                "a way that names no border's elements says less of an element than the rows that"
                        + " arrive do; where a point, a class or a premise is composed against a"
                        + " way, say the elements the border reads, and where only arrival is asked"
                        + " add the method here");
    }
}
