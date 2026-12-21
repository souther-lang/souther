package souther.architecture;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.FieldRefEntry;
import java.lang.classfile.constantpool.LoadableConstantEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.MethodHandleEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Code that holds the terms a run asked for compiles on them, and never on the terms of the process
 * it runs in.
 *
 * <p>The process's terms are read where a method asks the process for the day or a setting and
 * answers with a run's terms or a part of them: {@code CompileTerms.ofThisProcess}, which every way
 * into a compile that is handed no terms goes through, and {@code Environment.ofThisProcess}, which
 * a command line starts from. That is right for a caller with nothing to say them from. It is wrong
 * for one holding a run's: a method handed a {@code CompileTerms}, a run's {@code Environment} or
 * an {@code EvaluationPolicy}, or a method of a class that keeps one, which reaches either compiles
 * on the JVM's day and settings and drops what it was handed. It need not name {@code System} to do
 * so, and it can do it for half the terms: a compile made on the process's terms and then told the
 * day it was handed still evaluates under the JVM's policy, and one handed a policy and made on the
 * process's day writes its rows on the JVM's.
 *
 * <p>So the places the terms are read are found, not named here, and the rule is asked of
 * everything that reaches one however many calls away. A walk of one call would let a helper with
 * no terms of its own carry the process's to a caller that has a run's. A call through a type of
 * this repository counts as a call of every implementation of it here, and a method reference or a
 * lambda counts as a call of what it names when it is made. A constructor is where an instance is
 * given what it keeps, so it holds what it is handed and not what its class keeps.
 *
 * <p>Read off the compiled main classes of every module of this repository.
 */
class WhatHoldsTheTermsOfARunCompilesOnThemTest {

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    /** What asks the process for the day or for a setting, by the class that answers. */
    private static final Map<String, Set<String>> ASKING_THE_PROCESS = Map.of(
            "java/lang/System", Set.of("getenv", "getProperty", "getProperties"),
            "java/lang/Integer", Set.of("getInteger"),
            "java/lang/Long", Set.of("getLong"),
            "java/lang/Boolean", Set.of("getBoolean"),
            "java/time/LocalDate", Set.of("now"),
            "java/time/LocalDateTime", Set.of("now"),
            "java/time/ZonedDateTime", Set.of("now"),
            "java/time/ZoneId", Set.of("systemDefault"),
            "java/time/Clock", Set.of("systemDefaultZone"),
            "java/util/TimeZone", Set.of("getDefault"));

    /** What a run's terms, or a part of them, are written as in a descriptor: the terms, the
     *  environment they are said from, and the policy. */
    private static final Set<String> A_RUNS_TERMS = Set.of(
            "Lsouther/compiler/CompileTerms;", "Lsouther/compiler/command/Environment;",
            "Lsouther/compiler/execute/EvaluationPolicy;");

    private static final Walk WALK = new Walk(everyClass());

    @Test
    void nothingHoldingARunsTermsReachesTheProcesss() {
        assertEquals(List.of(), WALK.holdersReachingTheProcesssTerms(),
                "hand the compile the terms in hand: CompileTerms to a way in that takes them, and"
                        + " Environment.compileTerms() where a run's environment is held");
    }

    /** The control: the places the process's terms are read are found, the one every way into a
     *  compile without terms goes through and the one a command line starts from among them. */
    @Test
    void theWalkFindsWhereTheProcesssTermsAreRead() {
        assertTrue(WALK.readingTheProcesssTerms().containsAll(List.of(
                        "souther/compiler/CompileTerms#ofThisProcess()Lsouther/compiler/CompileTerms;",
                        "souther/compiler/command/Environment#ofThisProcess()"
                                + "Lsouther/compiler/command/Environment;")),
                "both read the process and answer with a run's terms: " + WALK.readingTheProcesssTerms());
    }

    /**
     * The control: the walk follows a way into a compile to the process's terms, through calls
     * that never name them and through a lambda, so an empty answer above is about the calls.
     */
    @Test
    void theWalkFollowsAWayIntoACompileToTheProcesssTerms() {
        assertTrue(WALK.reaching().contains("souther/compiler/Compiler#compiled(Ljava/lang/String;"
                        + "Ljava/lang/String;)Lsouther/compiler/query/Compilation;"),
                "a compile of a string is handed no terms and takes the process's, several calls on");
        assertTrue(WALK.reaching().contains("souther/compiler/Compiler#compiled(Ljava/lang/String;"
                        + "Ljava/lang/String;Ljava/util/List;Lsouther/compiler/meta/ModulePath;)"
                        + "Lsouther/compiler/query/Compilation;"),
                "and this one compiles inside the lambda it hands over");
    }

    /** The control: the walk sees a run's terms where they are held, as a parameter and as a field
     *  of the class, so an empty answer above is about the holders. */
    @Test
    void theWalkSeesWhereARunsTermsAreHeld() {
        assertTrue(WALK.holds("souther/compiler/Compiler#compiled("
                        + "Lsouther/compiler/CompilationSources;Lsouther/compiler/meta/ModulePath;"
                        + "Ljava/util/List;Lsouther/compiler/query/Adequacy$Asked;"
                        + "Lsouther/compiler/CompileTerms;)Lsouther/compiler/query/Compilation;"),
                "a way into a compile that is handed the terms holds them");
        assertTrue(WALK.holds("souther/cli/Main#lspSubcommand([Ljava/lang/String;)I"),
                "a command of the command line holds the environment of its run");
    }

    private static List<ClassModel> everyClass() {
        List<ClassModel> out = new ArrayList<>();
        for (Path module : COMPILED.modules()) {
            out.addAll(COMPILED.classesOf(module));
        }
        return out;
    }

    /** The methods that reach the process's terms, and which of them hold a run's. */
    private static final class Walk {

        private final Map<String, ClassModel> byName = new HashMap<>();

        /** The classes whose constant pool names a method, by that method. */
        private final Map<String, Set<String>> naming = new HashMap<>();

        private final Map<String, Set<String>> supertypes = new HashMap<>();
        private final Map<String, Set<String>> subtypes = new HashMap<>();

        /** What each method of a class calls, by class, read when a class is first asked. */
        private final Map<String, Map<String, Set<String>>> calls = new HashMap<>();

        private final Set<String> reading;
        private final Set<String> reaching;

        Walk(List<ClassModel> classes) {
            Set<String> askingTheProcess = new HashSet<>();
            for (ClassModel each : classes) {
                String name = each.thisClass().asInternalName();
                byName.put(name, each);
                each.superclass().ifPresent(above -> related(name, above.asInternalName()));
                each.interfaces().forEach(above -> related(name, above.asInternalName()));
                for (PoolEntry entry : each.constantPool()) {
                    if (entry instanceof MemberRefEntry member && !(entry instanceof FieldRefEntry)) {
                        naming.computeIfAbsent(key(member), k -> new HashSet<>()).add(name);
                        if (ASKING_THE_PROCESS.getOrDefault(member.owner().asInternalName(), Set.of())
                                .contains(member.name().stringValue())) {
                            askingTheProcess.add(name);
                        }
                    }
                }
            }
            reading = readingTheProcesssTerms(askingTheProcess);
            reaching = new TreeSet<>();
            for (String each : reading) {
                reaching.addAll(reachingFrom(each));
            }
        }

        /** The methods that ask the process for the day or a setting and answer with a run's terms
         *  or a part of them, among the classes {@code asking} names. */
        private Set<String> readingTheProcesssTerms(Set<String> asking) {
            Set<String> out = new TreeSet<>();
            for (String owner : asking) {
                for (Map.Entry<String, Set<String>> method : callsOf(owner).entrySet()) {
                    String answers = method.getKey().substring(method.getKey().indexOf(')') + 1);
                    boolean asks = method.getValue().stream().anyMatch(called -> {
                        String calledOwner = called.substring(0, called.indexOf('#'));
                        String calledName = called.substring(called.indexOf('#') + 1,
                                called.indexOf('('));
                        return ASKING_THE_PROCESS.getOrDefault(calledOwner, Set.of())
                                .contains(calledName);
                    });
                    if (asks && A_RUNS_TERMS.contains(answers)) {
                        out.add(method.getKey());
                    }
                }
            }
            return out;
        }

        Set<String> readingTheProcesssTerms() {
            return reading;
        }

        Set<String> reaching() {
            return reaching;
        }

        /** The holders of a run's terms that reach where the process's are read, and those that
         *  read them themselves. */
        List<String> holdersReachingTheProcesssTerms() {
            Set<String> out = new TreeSet<>(reaching);
            out.addAll(reading);
            return out.stream().filter(this::holds).toList();
        }

        /** Whether the method {@code key} has a run's terms in hand: among its parameters, or in a
         *  field of the instance it runs on. */
        boolean holds(String key) {
            String owner = key.substring(0, key.indexOf('#'));
            String descriptor = key.substring(key.indexOf('('));
            String handed = descriptor.substring(0, descriptor.indexOf(')') + 1);
            if (A_RUNS_TERMS.stream().anyMatch(handed::contains)) {
                return true;
            }
            ClassModel model = byName.get(owner);
            String name = key.substring(key.indexOf('#') + 1, key.indexOf('('));
            if (name.equals("<init>")) {
                return false;
            }
            boolean onAnInstance = model.methods().stream().anyMatch(method ->
                    method.methodName().stringValue().equals(name)
                            && method.methodType().stringValue().equals(descriptor)
                            && (method.flags().flagsMask() & ClassFile.ACC_STATIC) == 0);
            return onAnInstance && model.fields().stream().anyMatch(this::keepsARunsTerms);
        }

        private boolean keepsARunsTerms(FieldModel field) {
            return (field.flags().flagsMask() & ClassFile.ACC_STATIC) == 0
                    && A_RUNS_TERMS.contains(field.fieldType().stringValue());
        }

        private void related(String below, String above) {
            supertypes.computeIfAbsent(below, k -> new HashSet<>()).add(above);
            subtypes.computeIfAbsent(above, k -> new HashSet<>()).add(below);
        }

        /** Every method that calls {@code start}, and every method that calls one of those, until
         *  nothing new arrives. */
        private Set<String> reachingFrom(String start) {
            Set<String> reached = new TreeSet<>();
            Set<String> asked = new HashSet<>();
            Deque<String> work = new ArrayDeque<>(List.of(start));
            while (!work.isEmpty()) {
                for (String called : dispatchedAs(work.pop())) {
                    if (!asked.add(called)) {
                        continue;
                    }
                    for (String owner : naming.getOrDefault(called, Set.of())) {
                        for (Map.Entry<String, Set<String>> method : callsOf(owner).entrySet()) {
                            if (method.getValue().contains(called) && reached.add(method.getKey())) {
                                work.push(method.getKey());
                            }
                        }
                    }
                }
            }
            return reached;
        }

        /**
         * The names a call of {@code key} can be written under: its own, the same method of a type
         * of this repository above its class, which a call can dispatch to it from, and of one below
         * that does not declare its own, which a call can name it by.
         */
        private Set<String> dispatchedAs(String key) {
            String owner = key.substring(0, key.indexOf('#'));
            String member = key.substring(key.indexOf('#'));
            Set<String> out = new LinkedHashSet<>(List.of(key));
            for (String above : closure(owner, supertypes)) {
                out.add(above + member);
            }
            for (String below : closure(owner, subtypes)) {
                if (!declares(below, member)) {
                    out.add(below + member);
                }
            }
            return out;
        }

        private Set<String> closure(String from, Map<String, Set<String>> step) {
            Set<String> out = new HashSet<>();
            Deque<String> work = new ArrayDeque<>(step.getOrDefault(from, Set.of()));
            while (!work.isEmpty()) {
                String next = work.pop();
                if (byName.containsKey(next) && out.add(next)) {
                    work.addAll(step.getOrDefault(next, Set.of()));
                }
            }
            return out;
        }

        private boolean declares(String owner, String member) {
            return callsOf(owner).containsKey(owner + member);
        }

        private Map<String, Set<String>> callsOf(String owner) {
            return calls.computeIfAbsent(owner, name -> {
                Map<String, Set<String>> out = new HashMap<>();
                for (MethodModel method : byName.get(name).methods()) {
                    Set<String> called = new HashSet<>();
                    method.code().ifPresent(code -> code.forEach(element ->
                            calledBy(element).forEach(each -> called.add(key(each)))));
                    out.put(name + "#" + method.methodName().stringValue()
                            + method.methodType().stringValue(), called);
                }
                return out;
            });
        }
    }

    private static String key(MemberRefEntry member) {
        return member.owner().asInternalName() + "#" + member.name().stringValue()
                + member.type().stringValue();
    }

    /** What {@code element} calls: the method an invocation names, or one a method reference or a
     *  lambda hands to its bootstrap. */
    private static List<MemberRefEntry> calledBy(CodeElement element) {
        List<MemberRefEntry> out = new ArrayList<>();
        if (element instanceof InvokeInstruction invoke) {
            out.add(invoke.method());
        } else if (element instanceof InvokeDynamicInstruction dynamic) {
            for (LoadableConstantEntry argument : dynamic.invokedynamic().bootstrap().arguments()) {
                // A handle to a field, as a record's own methods hand over, calls nothing.
                if (argument instanceof MethodHandleEntry handle
                        && !(handle.reference() instanceof FieldRefEntry)) {
                    out.add(handle.reference());
                }
            }
        }
        return out;
    }
}
