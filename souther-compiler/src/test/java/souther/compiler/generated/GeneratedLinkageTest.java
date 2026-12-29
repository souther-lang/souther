package souther.compiler.generated;

import org.junit.jupiter.api.Test;
import souther.compiler.diag.SourcePos;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.evaluate.RanShort;
import souther.compiler.examples.Deadline;
import souther.compiler.examples.ImplementationNotReached;
import souther.compiler.examples.InvocationFailure;
import souther.compiler.execute.jvm.JvmDeadlines;
import souther.compiler.observe.Shortage;
import souther.runtime.ConstraintViolation;
import souther.runtime.InvariantFailure;
import souther.runtime.OutOfRoom;

import java.lang.reflect.InvocationTargetException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A failure out of a generated class is the host having no runtime, the evaluated code failing, or
 * this compiler's output being wrong, and only the last is the compiler's to report. */
class GeneratedLinkageTest {

    @Test
    void aMissingRuntimeClassIsNotADefect() {
        assertTrue(GeneratedLinkage.runtimeAbsent(new NoClassDefFoundError("souther/runtime/Behavior")));
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(
                new NoClassDefFoundError("souther.runtime.Sets")));
    }

    @Test
    void aClassThatWillNotVerifyIsADefect() {
        VerifyError wrong = new VerifyError("Bad type on operand stack");
        assertFalse(GeneratedLinkage.runtimeAbsent(wrong));
        GeneratedLinkage.GeneratedClassDefect defect = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(wrong));
        assertSame(wrong, defect.getCause(), "what the JVM said is kept");
        assertFalse(((Throwable) defect) instanceof Exception,
                "an Error, so that no catch of an exception a row can throw takes it for an answer");
    }

    @Test
    void aMissingClassOfAnotherLibraryIsADefect() {
        assertThrows(GeneratedLinkage.GeneratedClassDefect.class, () -> GeneratedLinkage.rejectDefect(
                new NoClassDefFoundError("net/unit8/raoh/Result")));
        assertThrows(GeneratedLinkage.GeneratedClassDefect.class, () -> GeneratedLinkage.rejectDefect(
                new NoSuchMethodError("souther.runtime.Sets.repeated")));
    }

    /** A reflective call wraps whatever the callee threw, an {@code Error} included, so the link
     * failure arrives as the cause of the exception a caller catches. */
    @Test
    void aDefectInsideAReflectiveCallIsStillADefect() {
        VerifyError wrong = new VerifyError("Bad type on operand stack");
        GeneratedLinkage.GeneratedClassDefect defect = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(new InvocationTargetException(wrong)));
        assertSame(wrong, defect.getCause());
        assertThrows(GeneratedLinkage.GeneratedClassDefect.class, () -> GeneratedLinkage.rejectDefect(
                new ExecutionException(new InvocationTargetException(wrong))));
    }

    @Test
    void theRuntimeBeingAbsentInsideAReflectiveCallIsNotADefect() {
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(new InvocationTargetException(
                new NoClassDefFoundError("souther/runtime/Sets"))));
    }

    /** An initializer that failed is not the class failing to link, unless its cause is. */
    @Test
    void anInitializerThatThrewIsReadByItsCause() {
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(
                new ExceptionInInitializerError(new IllegalStateException("what it threw"))));
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(new InvocationTargetException(
                new ExceptionInInitializerError(new StackOverflowError()))));
        assertThrows(GeneratedLinkage.GeneratedClassDefect.class, () -> GeneratedLinkage.rejectDefect(
                new ExceptionInInitializerError(new VerifyError("Bad type on operand stack"))));
    }

    @Test
    void aClassWhoseInitializerAlreadyFailedIsNotADefectItself() {
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(
                new NoClassDefFoundError("Could not initialize class repro.Values")));
    }

    @Test
    void aDefectAlreadyClassifiedIsRaisedAsItself() {
        GeneratedLinkage.GeneratedClassDefect first = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(new VerifyError("x")));
        assertSame(first, assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(new IllegalStateException("a layer's own", first))));
    }

    /** A link failure does not say whose class it was, so whoever ran the code decides, and what is
     * carried out afterwards has been decided. The carrier itself decides nothing: the code it
     * carries out may be a supplied implementation's. */
    @Test
    void whatWasCarriedOutOfAppliedCodeIsNotJudgedAgain() {
        NoSuchMethodError theirs = new NoSuchMethodError("a driver the supplied query calls");
        InvocationFailure carried = new InvocationFailure(theirs);
        assertSame(theirs, carried.getCause());

        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(carried));
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(
                new ExecutionException(carried)), "nor under whatever carried it on");
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(
                new ImplementationNotReached("x", new VerifyError("the other build's decoder"))));
    }

    /** The generated code of this compile is the one thing the carrier is told is its own. */
    @Test
    void whatGeneratedCodeOfThisCompileEndedWithIsJudgedBeforeItIsCarried() {
        VerifyError wrong = new VerifyError("Bad type on operand stack");
        GeneratedLinkage.GeneratedClassDefect defect = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> InvocationFailure.ofGeneratedCode(wrong));
        assertSame(wrong, defect.getCause());

        ConstraintViolation abort = ConstraintViolation.notHeld(
                InvariantFailure.unnamed("demo", "Positive", "demo", "Positive", 0));
        assertSame(abort, InvocationFailure.ofGeneratedCode(abort).getCause());
    }

    /** What no reader of a carrier can make anything of is raised to whoever can, whichever way the
     *  code was called. */
    @Test
    void theHostNotBeingAbleToRunTheCodeIsNotSomethingItEndedWith() {
        for (Error each : List.of(new OutOfMemoryError(),
                new NoClassDefFoundError("souther/runtime/Sets"))) {
            assertSame(each, assertThrows(each.getClass(), () -> InvocationFailure.calling("x", () -> {
                throw each;
            })));
            assertSame(each, assertThrows(each.getClass(), () -> InvocationFailure.calling("x", () -> {
                throw new InvocationTargetException(each);
            })));
        }
        OutOfMemoryError memory = new OutOfMemoryError();
        assertSame(memory, assertThrows(OutOfMemoryError.class, () -> new InvocationFailure(memory)),
                "nor is it something a supplied implementation ended with");
    }

    /** A carrier found above a defect is not what hides it: the walk goes outward in. */
    @Test
    void aDefectAboveACarrierIsStillADefect() {
        InvocationFailure carried = new InvocationFailure(new NoSuchMethodError("theirs"));
        VerifyError ours = new VerifyError("Bad type on operand stack");
        ours.initCause(carried);
        assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(ours));
        assertSame(carried, assertThrows(InvocationFailure.class,
                () -> Deadline.Outcome.endedBy(carried)),
                "a supplied implementation's failure is raised as it was carried");
    }

    @Test
    void theRuntimeBeingAbsentIsReadThroughTheCausesLikeADefectIs() {
        assertTrue(GeneratedLinkage.runtimeAbsent(new InvocationTargetException(
                new NoClassDefFoundError("souther/runtime/Sets"))));
        assertFalse(GeneratedLinkage.runtimeAbsent(new InvocationTargetException(
                new VerifyError("Bad type on operand stack"))));
        assertFalse(GeneratedLinkage.runtimeAbsent(null));
    }

    /** Running short is the one way of ending by a throw that is an outcome of the work, and its
     * readers classify nothing: a link failure and this code being wrong are raised to them. */
    @Test
    void onlyRunningShortIsAnOutcomeOfWorkThatThrew() {
        VerifyError wrong = new VerifyError("Bad type on operand stack");
        SourcePos at = new SourcePos(1, 1);
        Deadline deadline = JvmDeadlines.of(Duration.ofSeconds(30));

        GeneratedLinkage.GeneratedClassDefect defect = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> deadline.given(new Deadline.Work.Table("t", at), () -> {
                    throw new InvocationTargetException(wrong);
                }));
        assertSame(wrong, defect.getCause());

        IllegalStateException ours = new IllegalStateException("this compiler's own");
        assertSame(ours, assertThrows(IllegalStateException.class,
                () -> deadline.given(new Deadline.Work.Table("t", at), () -> {
                    throw ours;
                })));

        Deadline.Outcome<Object> stopped = deadline.given(new Deadline.Work.Table("t", at), () -> {
            throw new InvocationTargetException(new OutOfRoom("a number"));
        });
        assertEquals(Shortage.ROOM,
                assertInstanceOf(Deadline.Outcome.CameShort.class, stopped).how().of());
    }

    /** What is about to be carried as something the code ended with is asked this first, and so is
     * neither a stop nor a defect already found. */
    @Test
    void aStopIsNotSomethingAnApplicationEndedWith() {
        assertEquals(Shortage.STACK, assertThrows(RanShort.class,
                () -> new InvocationFailure(new InvocationTargetException(new StackOverflowError())))
                .of());
        assertDoesNotThrow(() -> EvaluationContext.passOn(
                new IllegalStateException("what the applied code raised")));
        assertDoesNotThrow(() -> EvaluationContext.passOn(
                new NoClassDefFoundError("souther/runtime/Sets")));
    }

    /** Going on from a link failure by recording that nothing could be observed says the runtime was
     * not there, and that is all a return from this may be taken to mean. */
    @Test
    void onlyTheRuntimeBeingAbsentLetsACatchGoOn() {
        assertDoesNotThrow(() -> EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(
                new NoClassDefFoundError("souther/runtime/Sets")));

        ExceptionInInitializerError initializer = new ExceptionInInitializerError(
                new IllegalStateException("a static that did not hold"));
        assertSame(initializer, assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(initializer)).getCause(),
                "what the initializer threw is kept");
        assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(new VerifyError("x")));
        assertThrows(RanShort.class, () -> EvaluationContext.rethrowUnlessTheRuntimeIsAbsent(
                new ExceptionInInitializerError(new OutOfRoom("a number"))));
    }

    /** For the catch that cannot say whose a failure is: it finds a defect something below judged,
     * under whatever carried it, and judges nothing itself. */
    @Test
    void aDefectAlreadyFoundIsFoundUnderAnyWrapperAndNothingElseIsJudged() {
        GeneratedLinkage.GeneratedClassDefect found = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(new VerifyError("x")));

        assertSame(found, assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rethrowClassified(new InvocationTargetException(found))));
        assertDoesNotThrow(() -> GeneratedLinkage.rethrowClassified(new VerifyError("not yet judged")));
        assertDoesNotThrow(() -> GeneratedLinkage.rethrowClassified(null));
    }

    /** Applied code can call back into generated code of this compile, and a defect thrown there
     * reaches the carrier under whatever the reflective call wrapped it in. A defect is not
     * something an application ended with, so a carrier is not made of one. */
    @Test
    void aDefectFoundAlreadyIsNotSomethingAnApplicationEndedWith() {
        GeneratedLinkage.GeneratedClassDefect found = assertThrows(
                GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(new VerifyError("x")));

        assertSame(found, assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> new InvocationFailure(new InvocationTargetException(found))));
        assertSame(found, assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> new ImplementationNotReached("x", new InvocationTargetException(found))));
        assertSame(found, assertThrows(GeneratedLinkage.GeneratedClassDefect.class,
                () -> GeneratedLinkage.rejectDefect(new ExecutionException(found))),
                "and it is found under anything else that carries a cause");
    }

    @Test
    void aFailureThatIsNotALinkFailureIsLeftToItsReader() {
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(new IllegalStateException("x")));
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(new StackOverflowError()));
    }

    @Test
    void aCycleOfCausesEnds() {
        RuntimeException a = new RuntimeException("a");
        RuntimeException b = new RuntimeException("b", a);
        a.initCause(b);
        assertDoesNotThrow(() -> GeneratedLinkage.rejectDefect(a));
    }
}
