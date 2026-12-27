package souther.architecture;

import org.junit.jupiter.api.Test;

import souther.compiler.examples.InvocationFailure;

import java.lang.classfile.AccessFlags;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.FieldRefEntry;
import java.lang.classfile.constantpool.LoadableConstantEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.MethodHandleEntry;
import java.lang.classfile.instruction.ExceptionCatch;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LabelTarget;
import java.lang.reflect.AccessFlag;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Where the compiler calls a class it generated, what the call ends with is told apart.
 *
 * <p>Such a call can end with an abort of the language, with the run short of something, or with a
 * defect of the compiler's output, and a reader told the wrong one of those looks for the fault in
 * the wrong place. Two methods tell them apart, and each takes the call to make as an
 * {@link InvocationFailure.Call}: {@code InvocationFailure.calling} where the class is known to be
 * this compile's own, and {@code ValueOwnership.read} where that turns on the value read. So a call
 * is held to that by being made inside one.
 *
 * <p>Read off the compiled classes. What reaches generated code is a reflective call, a codec being
 * fetched or run, and nothing in a call says which class it will land in, so every such call outside
 * a {@code Call} is written down here with why it may stand there. A method whose only callers are
 * inside one is inside too. That is asked of static and private methods alone, whose callers are all
 * named in the bytecode.
 */
class GeneratedCodeIsCalledWhereWhatItEndsWithIsToldApartTest {

    private static final String CALL = "souther/compiler/examples/InvocationFailure$Call";

    private static final String COMPILER = "souther/compiler/";

    /** Fetches a codec from whichever classes it is given, so it is the caller that knows whose they
     *  are, and the fetching is counted as reaching generated code there. */
    private static final String CODEC = COMPILER + "jvm/GeneratedClasses#codec";

    /** The calls outside a {@code Call}, by the method each is written in. */
    private static final Set<String> OUTSIDE = Set.of(
            CODEC,
            // Classes another build made, whose failures are that build's: each says so itself.
            COMPILER + "examples/BoundImplementation#apply",
            COMPILER + "examples/Crossing#decoded",
            // A decoder made of the decoders of a map's parts, run where the whole one is.
            COMPILER + "examples/FixtureReader#mapDecoder",
            // The compiler's own forms, read by their own components.
            COMPILER + "diag/msg/MessageValues#read",
            COMPILER + "meta/CrossingProjection#answer",
            COMPILER + "meta/StructuralParts$Part#of",
            COMPILER + "partition/ReadingState#audit",
            COMPILER + "query/WhatIsBeingMeasured#behaviorOf",
            // The messages an editor sends, read by decoders written in the server.
            "souther/lsp/rpc/InboundDecoders#decode",
            // Measures what the generated code costs, and tells nobody what it ended with.
            "souther/bench/Generated#behavior");

    @Test
    void everyCallThatMayReachGeneratedCodeIsInsideOneOrWrittenDown() {
        assertEquals(new TreeSet<>(OUTSIDE), outside(PUBLISHED.stream()
                        .filter(each -> !each.in().startsWith("souther/runtime/")).toList()),
                "a call that may reach generated code belongs in InvocationFailure.calling, or in"
                        + " ValueOwnership.read where whose class it is turns on the value");
    }

    /** What is inside is inside because of who makes the call, so there are only those two. */
    @Test
    void aCallIsMadeOnlyByTheTwoThatTellItsEndApart() {
        Set<String> makers = new TreeSet<>();
        for (Read method : PUBLISHED) {
            if (method.uses().stream().anyMatch(use -> use.owner().equals(CALL))) {
                makers.add(method.in() + "#" + method.name());
            }
        }
        assertEquals(Set.of(COMPILER + "examples/InvocationFailure#calling",
                COMPILER + "examples/ValueOwnership#read"), makers);
    }

    /**
     * What generated code ends with reaches one of the two as it was thrown. A handler on the way
     * could hand them something else, and which of the ends it was would be gone before they are
     * asked. What is written down as standing outside a {@code Call} is not on the way to them, but
     * for the fetching of a codec.
     */
    @Test
    void nothingBetweenGeneratedCodeAndTheTwoHandlesWhatItEndsWith() {
        assertEquals(Set.of(), handling(PUBLISHED.stream()
                        .filter(each -> !each.in().startsWith("souther/runtime/"))
                        .filter(each -> each.written().equals(CODEC)
                                || !OUTSIDE.contains(each.written())).toList()),
                "let what generated code ends with go on to InvocationFailure.calling or"
                        + " ValueOwnership.read as it was thrown");
    }

    @Test
    void theReadingTellsAHandlerOnTheWayFromOneBesideIt() {
        String here = Handlers.class.getName().replace('.', '/');

        assertEquals(Set.of(here + "#handled", here + "#handledFurtherOut"),
                handling(methodsOf(List.of(CompiledOutputs.ofEverythingCompiledHere().read(here)))));
    }

    /** Handlers written each of the ways {@link #handling} has to tell apart. */
    static final class Handlers {

        private Handlers() {}

        static Object handled(Method method) {
            try {
                return method.invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static Object handledFurtherOut(Method method) {
            try {
                return plain(method);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static Object plain(Method method) throws ReflectiveOperationException {
            return method.invoke(null);
        }

        static Object cleanedUpAfter(Method method, List<Object> held)
                throws ReflectiveOperationException {
            try {
                return method.invoke(null);
            } finally {
                held.clear();
            }
        }

        static Object handledBeforeIt(Class<?> type) throws ReflectiveOperationException {
            Method method;
            try {
                method = type.getMethod("made");
            } catch (NoSuchMethodException e) {
                return null;
            }
            return method.invoke(null);
        }

        static Object handledPastTheTwo(Method method) {
            try {
                return InvocationFailure.calling("made", () -> method.invoke(null));
            } catch (InvocationFailure e) {
                return null;
            }
        }
    }

    @Test
    void theReadingTellsACallInsideFromOneOutside() {
        String here = Subjects.class.getName().replace('.', '/');

        assertEquals(Set.of(here + "#straight", here + "#handedElsewhere", here + "#fromBoth"),
                outside(methodsOf(List.of(CompiledOutputs.ofEverythingCompiledHere().read(here)))));
    }

    /** Calls written each of the ways {@link #outside} has to tell apart. */
    static final class Subjects {

        private Subjects() {}

        static Object straight(Method method) throws ReflectiveOperationException {
            return method.invoke(null);
        }

        static InvocationFailure.Call written(Method method) {
            return () -> method.invoke(null);
        }

        static InvocationFailure.Call throughAnother(Method method) {
            return () -> fromInside(method);
        }

        private static Object fromInside(Method method) throws ReflectiveOperationException {
            return method.invoke(null);
        }

        static java.util.concurrent.Callable<Object> handedElsewhere(Method method) {
            return () -> method.invoke(null);
        }

        static InvocationFailure.Call throughOneCalledFromBoth(Method method) {
            return () -> fromBoth(method);
        }

        static Object alsoCalls(Method method) throws ReflectiveOperationException {
            return fromBoth(method);
        }

        private static Object fromBoth(Method method) throws ReflectiveOperationException {
            return method.invoke(null);
        }
    }

    /** Whether calling {@code use} may run code this compiler generated. */
    private static boolean mayReach(Use use) {
        return switch (use.owner()) {
            case "java/lang/reflect/Method" -> use.name().equals("invoke");
            case "java/lang/reflect/Constructor" -> use.name().equals("newInstance");
            case "net/unit8/raoh/decode/Decoder" -> use.name().equals("decode");
            case "net/unit8/raoh/encode/Encoder" -> use.name().equals("encode");
            case COMPILER + "jvm/GeneratedClasses" -> use.name().equals("codec");
            default -> false;
        };
    }

    /**
     * A method called, or handed over to be called later.
     *
     * @param asACall whether it was handed over as an {@link InvocationFailure.Call}
     * @param handled whether it stands where the method handles something thrown. What is run
     *                however the method is left, as a {@code finally} is, handles nothing
     */
    private record Use(String owner, String name, String descriptor, boolean asACall,
                       boolean handled) {

        String key() {
            return AMethod.of(owner, name, descriptor);
        }
    }

    /** Where a method is called from, and whether as a {@code Call}. */
    private record From(String caller, boolean asACall) {}

    /**
     * One method as its bytecode has it.
     *
     * @param in            the class it is in
     * @param callersNamed  whether every caller of it is named in the bytecode, as those of a
     *                      static or a private method are
     */
    private record Read(String in, String name, String key, boolean callersNamed, List<Use> uses) {

        /** The method it is written in, which for a lambda is the one around it. */
        String written() {
            return in + "#" + (name.startsWith("lambda$")
                    ? name.substring("lambda$".length(), name.lastIndexOf('$')) : name);
        }
    }

    /** The methods this repository publishes, read once for the rules asked of them. */
    private static final List<Read> PUBLISHED =
            methodsOf(CompiledOutputs.ofWhatThisRepositoryPublishes().all());

    private static List<Read> methodsOf(List<ClassModel> models) {
        List<Read> read = new ArrayList<>();
        for (ClassModel model : models) {
            for (MethodModel method : model.methods()) {
                AccessFlags flags = method.flags();
                read.add(new Read(model.thisClass().asInternalName(),
                        method.methodName().stringValue(), AMethod.of(model, method),
                        flags.has(AccessFlag.STATIC) || flags.has(AccessFlag.PRIVATE),
                        usesIn(method)));
            }
        }
        return read;
    }

    /** The ones of {@code methods} that may reach generated code outside a {@code Call}, a lambda
     *  being the method it is written in. */
    private static Set<String> outside(List<Read> methods) {
        Map<String, List<From>> callers = new HashMap<>();
        Map<String, String> reaching = new HashMap<>();
        Set<String> inside = new HashSet<>();
        for (Read method : methods) {
            if (method.callersNamed()) {
                inside.add(method.key());
            }
            for (Use use : method.uses()) {
                callers.computeIfAbsent(use.key(), _ -> new ArrayList<>())
                        .add(new From(method.key(), use.asACall()));
                if (mayReach(use) && !use.asACall()) {
                    reaching.put(method.key(), method.written());
                }
            }
        }
        // Everything whose callers can all be named is taken as inside until one of them is not, and
        // each found outside may put what it calls outside too.
        inside.retainAll(callers.keySet());
        boolean moved = true;
        while (moved) {
            Set<String> found = Set.copyOf(inside);
            moved = inside.removeIf(each -> callers.get(each).stream()
                    .anyMatch(from -> !from.asACall() && !found.contains(from.caller())));
        }
        Set<String> outside = new TreeSet<>();
        reaching.forEach((key, written) -> {
            if (!inside.contains(key)) {
                outside.add(written);
            }
        });
        return outside;
    }

    /**
     * The ones of {@code methods} that handle something thrown where generated code may be reached
     * outside a {@code Call}, by the method itself or by what it calls.
     *
     * <p>What it calls is followed by the method the bytecode names, so what an interface's method
     * comes to is not, and neither is a call handed to a method that runs it inside a handler of its
     * own.
     */
    private static Set<String> handling(List<Read> methods) {
        // Followed backwards, from what reaches it itself to whoever calls that.
        Set<String> reaching = new HashSet<>();
        Map<String, List<String>> callers = new HashMap<>();
        for (Read method : methods) {
            for (Use use : method.uses()) {
                if (use.asACall()) {
                    continue;
                }
                callers.computeIfAbsent(use.key(), _ -> new ArrayList<>()).add(method.key());
                if (mayReach(use)) {
                    reaching.add(method.key());
                }
            }
        }
        Deque<String> next = new ArrayDeque<>(reaching);
        while (!next.isEmpty()) {
            for (String caller : callers.getOrDefault(next.poll(), List.of())) {
                if (reaching.add(caller)) {
                    next.add(caller);
                }
            }
        }
        Predicate<Use> reaches = use -> !use.asACall()
                && (mayReach(use) || reaching.contains(use.key()));
        Set<String> handling = new TreeSet<>();
        for (Read method : methods) {
            if (method.uses().stream().anyMatch(use -> use.handled() && reaches.test(use))) {
                handling.add(method.written());
            }
        }
        return handling;
    }

    private static List<Use> usesIn(MethodModel method) {
        List<Use> uses = new ArrayList<>();
        method.code().ifPresent(code -> {
            List<ExceptionCatch> handlers = code.exceptionHandlers().stream()
                    .filter(each -> each.catchType().isPresent()).toList();
            Set<ExceptionCatch> around = new HashSet<>();
            for (CodeElement element : code) {
                boolean handled = !around.isEmpty();
                switch (element) {
                    case LabelTarget at -> {
                        for (ExceptionCatch each : handlers) {
                            if (each.tryStart().equals(at.label())) {
                                around.add(each);
                            }
                            if (each.tryEnd().equals(at.label())) {
                                around.remove(each);
                            }
                        }
                    }
                    case InvokeInstruction call -> uses.add(use(call.method(), false, handled));
                    case InvokeDynamicInstruction handed -> {
                        boolean asACall = handed.typeSymbol().returnType().descriptorString()
                                .equals("L" + CALL + ";");
                        for (LoadableConstantEntry each
                                : handed.invokedynamic().bootstrap().arguments()) {
                            // A record's own methods are handed handles to its fields.
                            if (each instanceof MethodHandleEntry handle
                                    && !(handle.reference() instanceof FieldRefEntry)) {
                                uses.add(use(handle.reference(), asACall, handled));
                            }
                        }
                    }
                    default -> { }
                }
            }
        });
        return uses;
    }

    private static Use use(MemberRefEntry callee, boolean asACall, boolean handled) {
        return new Use(callee.owner().asInternalName(), callee.name().stringValue(),
                callee.type().stringValue(), asACall, handled);
    }
}
