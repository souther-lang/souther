package souther.cli;

import souther.compiler.CompilationSources;
import souther.compiler.CompilationSources.SourceFile;
import souther.compiler.CompileTerms;
import souther.compiler.Compiler;
import souther.compiler.command.Environment;
import souther.compiler.command.Why;
import souther.compiler.evaluate.GeneratedCodeEnding;
import souther.compiler.generated.GeneratedBehavior;
import souther.compiler.generated.GeneratedLinkage;
import souther.compiler.generated.JsonBoundary;
import souther.compiler.CanonicalNames;
import souther.compiler.ast.Hir;
import souther.compiler.check.Prepared;
import souther.compiler.check.Sig;
import souther.compiler.check.BoundaryInput;
import souther.compiler.check.BoundaryOutput;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.diag.DiagnosticRenderer;
import souther.compiler.diag.Located;
import souther.compiler.diag.Messages;
import souther.compiler.check.BehaviorRequirement;
import souther.compiler.query.Bodies;
import souther.compiler.types.ValueName;
import souther.runtime.OutOfRoom;
import net.unit8.raoh.Issues;
import net.unit8.raoh.ResourceBundleMessageResolver;


import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamWriteConstraints;
import tools.jackson.core.TokenStreamContext;
import tools.jackson.core.exc.StreamConstraintsException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Drives a compiled behavior from the command line: {@code souther run <file.sou> [-cp <path>]
 * [--behavior <name>] [--input <json>]}. The runner is itself the Java boundary (spec §fn) —
 * it decodes the JSON input into the behavior's parameter types through their derived decoders,
 * applies the behavior, and encodes the returned domain value back to JSON through its derived
 * encoder. Souther keeps no I/O of its own; a header-less {@code .sou} is named after the file (see
 * {@link Parser}).
 *
 * <p>The runner drives one {@code .sou} file. Stdlib imports resolve, and an import of another user
 * module resolves against {@code -cp} — the same class path {@code compile} takes, read for the
 * imported module's declarations and holding the classes the behavior then runs against. A behavior
 * is runnable when it has a {@code let} and no
 * {@code depends on}, or when it is a {@code >->} pipeline whose stages are all themselves runnable
 * (each has a {@code let} and no {@code depends on}) — such a pipeline compiles to a no-arg {@code
 * $Impl} that chains the stages, so it runs like any other behavior. An injected behavior (no
 * implementation), one that needs injected dependencies, or a pipeline with such a stage has nothing
 * for {@code run} to supply; each is refused with a reason.
 *
 * <p>Being runnable is not the whole of it. The runner is another module's reader, reaching the
 * compiled behavior by reflection from {@code souther.compiler}, and what a module publishes is what
 * codegen marks public. So {@code run} drives a behavior the module exposes, and a runnable one kept
 * to the module is refused as that — before its input type is asked for a decoder, which is the same
 * refusal wearing another name.
 */
public final class Runner {

    private Runner() {}

    /**
     * A user-facing failure of {@code souther run}, carrying the process exit code to use.
     *
     * <p>It is written twice, as a compile error is (see {@code Diagnostic}): {@code getMessage()} is
     * the English form a Java caller sees, and {@code messageKey} plus {@code args} resolve against
     * the catalog for the locale the command line selected. The runner is a user surface, so its
     * failures are read in the same language as the compiler's diagnostics.
     */
    public static final class RunException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final int exitCode;
        private final String messageKey;
        private final transient Object[] args;
        /** The decoder's own issues, when this is a decode failure: their text is written by the
         * decoder's catalog, so it is resolved per locale rather than fixed at throw time. */
        private final transient Issues issues;

        RunException(String messageKey, int exitCode, Issues issues, Object... args) {
            super(DiagnosticRenderer.legacyText(messageKey, args) + (exitCode == 2
                    ? "\n" + DiagnosticRenderer.legacyText("run.usage.line") : ""));
            this.exitCode = exitCode;
            this.messageKey = messageKey;
            this.args = args;
            this.issues = issues;
        }

        /** This failure in {@code locale}. An exit code of 2 is a usage error, which ends with the
         * command's usage line. */
        String localized(java.util.Locale locale) {
            if (messageKey == null) {
                return getMessage();
            }
            Object[] resolved = args;
            if (issues != null) {
                // the issue text is the last argument of `run.decode.failed`, the one key that carries
                // issues; rewriting it here is what puts the decoder's own wording into the reader's
                // language
                resolved = args.clone();
                resolved[resolved.length - 1] = detail(issues.resolve(DECODE_MESSAGES, locale));
            }
            String text = Messages.get(messageKey, locale, resolved);
            return exitCode == 2 ? text + "\n" + Messages.get("run.usage.line", locale) : text;
        }
    }

    /**
     * The decoder's own message catalog, which its issues are written against. It answers per issue
     * rather than per code: an issue names the constraint that rejected the value, so a code covering
     * several of them — {@code out_of_range} states a lower bound, an upper bound, or both — is
     * described as the one it is. An entry whose placeholders the issue cannot fill is skipped rather
     * than half-filled, and where no entry applies the message the decoder already wrote stands.
     */
    private static final ResourceBundleMessageResolver DECODE_MESSAGES =
            new ResourceBundleMessageResolver("net.unit8.raoh.messages");

    /** A failure that names a catalog key, read in English by a Java caller and in the command
     * line's chosen language by the command line. */
    private static RunException fail(String key, Object... args) {
        return new RunException(key, 1, null, args);
    }

    /**
     * A {@code run} command line, read.
     *
     * @param file the source to run
     * @param behaviorName the behavior to drive, or null to take the only runnable one
     * @param inputJson the input, or null for a behavior that takes none
     * @param path what an import naming no module in the file resolves against
     */
    record Invocation(Path file, String behaviorName, String inputJson, ModulePath path) {

        /** The file, read — what the compile is handed and what a report about it quotes. */
        CompilationSources sources() {
            return sourcesOf(file);
        }
    }

    /** {@code file}, read as the one source a compile is handed. */
    private static CompilationSources sourcesOf(Path file) {
        return CompilationSources.files(List.of(new SourceFile(file.toString(), read(file))));
    }

    /** Parses the {@code run} subcommand's arguments (everything after {@code run}), reading a
     *  relative path from the directory {@code environment} is run in. */
    static Invocation parse(String[] args, Environment environment) {
        Path file = null;
        String behaviorName = null;
        String inputJson = null;
        List<Path> classPath = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--behavior" -> behaviorName = value(args, ++i, "--behavior");
                case "--input" -> inputJson = value(args, ++i, "--input");
                case "-cp", "--class-path" -> {
                    String option = args[i];
                    classPath.addAll(entriesOf(value(args, ++i, option), environment));
                }
                default -> {
                    if (file != null) {
                        throw usage("run.usage.singlefile");
                    }
                    file = environment.path(args[i]);
                }
            }
        }
        if (file == null) {
            throw usage("run.usage.nofile");
        }
        return new Invocation(file, behaviorName, inputJson, pathOf(classPath));
    }

    /** A class path as its entries, in the order they are searched, each read as
     *  {@code environment} reads a path it is given. */
    static List<Path> entriesOf(String written, Environment environment) {
        List<Path> entries = new ArrayList<>();
        for (String entry : written.split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                entries.add(environment.path(entry));
            }
        }
        return entries;
    }

    private static ModulePath pathOf(List<Path> entries) {
        return entries.isEmpty() ? ModulePath.EMPTY : ModulePath.ofClassPath(entries);
    }

    private static String value(String[] args, int i, String option) {
        if (i >= args.length) {
            throw usage("run.usage.optionvalue", option);
        }
        return args[i];
    }

    private static RunException usage(String key, Object... args) {
        return new RunException(key, 2, null, args);
    }

    /** Compiles {@code file}, drives {@code behaviorName} with {@code inputJson}, and returns the
     * encoded output as JSON text. {@code behaviorName} may be null when the module holds exactly
     * one runnable behavior; {@code inputJson} may be null for a zero-argument behavior. */
    public static String run(Path file, String behaviorName, String inputJson) {
        return run(file, behaviorName, inputJson, new ArrayList<>(), ModulePath.EMPTY);
    }

    /**
     * As {@link #run(Path, String, String)}, resolving an import naming no module in {@code file}
     * against {@code path} and running against its classes, and collecting the compile's warnings
     * into {@code warningsOut}.
     */
    static String run(Path file, String behaviorName, String inputJson, List<Located> warningsOut,
                      ModulePath path) {
        Invocation invocation = new Invocation(file, behaviorName, inputJson, path);
        return run(invocation, invocation.sources(), warningsOut, CompileTerms.ofThisProcess());
    }

    /**
     * Compiles {@code sources} — the invocation's file, as the caller read it — on {@code terms},
     * and drives the behavior it names.
     *
     * <p>Handed the sources rather than reading them, so a caller rendering what the compile said
     * quotes the text that was compiled and not a later reading of the file.
     */
    static String run(Invocation invocation, CompilationSources sources,
                      List<Located> warningsOut, CompileTerms terms) {
        return compile(sources, invocation.path(), warningsOut, terms)
                .run(invocation.behaviorName(), invocation.inputJson());
    }

    /** Compiles {@code file} once, for a caller that drives more than one behavior of it or one
     * behavior with more than one input, on the terms this process asks for. */
    public static Program compile(Path file) {
        return compile(sourcesOf(file), ModulePath.EMPTY, new ArrayList<>(),
                CompileTerms.ofThisProcess());
    }

    /** Compiles {@code sources} against {@code path} on {@code terms}, collecting the compile's
     * warnings into {@code warningsOut}. */
    static Program compile(CompilationSources sources, ModulePath path, List<Located> warningsOut,
                           CompileTerms terms) {
        // One compilation answers all of it. Re-reading the source here to find the behavior and
        // its signature would resolve every name a second time, against a tree this compile has
        // already produced.
        Compilation compilation = Compiler.compiled(sources, path, warningsOut,
                Adequacy.Asked.NOTHING, terms);
        // The module this file declares, and not one it reached: what the path holds is read for its
        // declarations and is no part of what this compilation declares.
        Prepared module = compilation.module(compilation.modules().get(0));
        return new Program(compilation, module, compilation.signatures(module.name()));
    }

    /**
     * One {@code .sou} file, compiled, whose behaviors are driven from it.
     *
     * <p>Every run reads the same compilation: which behavior a name picks, the signature it is
     * decoded and encoded by, and the classes it runs. A run builds a fresh instance of the behavior's
     * class, so one run leaves nothing behind that the next one reads.
     *
     * <p><b>One run at a time.</b> A run asks the compilation it holds, and a compilation's store is
     * not safe to ask from two threads at once; runs of one program are made one after another. A
     * caller that would run behaviors on several threads compiles a program for each.
     */
    public static final class Program {
        private final Compilation compilation;
        private final Prepared module;
        private final Map<String, Sig> sigs;

        private Program(Compilation compilation, Prepared module, Map<String, Sig> sigs) {
            this.compilation = compilation;
            this.module = module;
            this.sigs = sigs;
        }

        /** Drives {@code behaviorName} with {@code inputJson} and returns the encoded output as
         * JSON text, read as {@link Runner#run(Path, String, String)} reads them. */
        public String run(String behaviorName, String inputJson) {
            Hir.BehaviorDef spec = resolveBehavior(compilation, module, behaviorName);
            Sig sig = sigs.get(spec.name());

            // The compilation's own — its classes over the ones the path already built. Composing a
            // loader here instead would be a second statement of that order, which is the one thing
            // about loading this compiler settles in a single place.
            ClassLoader loader = compilation.loader();
            Object[] args = decodeInputs(loader, spec.name(), sig.ins(), inputJson);

            Object result = invoke(loader, module.name(), spec.name(), args);
            Object encoded = encodeOutput(loader, module.name(), spec.name(), sig.out(), result);
            return writeJson(encoded);
        }
    }

    // --- behavior selection ---------------------------------------------------------------------

    /** The names a behavior depends on, as a message lists them. */
    private static String dependencyNames(Hir.SpecBehavior spec) {
        List<String> names = new java.util.ArrayList<>();
        for (Hir.Var dep : spec.dependsOn()) {
            names.add(named(dep));
        }
        return String.join(", ", names);
    }

    /**
     * The name a declared dependency or a pipeline stage is reached by.
     *
     * <p>Everything below the compile above names something: {@code Compiler.compiled} raises on the
     * first error and a name that denotes nothing is one, so this reads a module that got past it.
     * One arriving here would be `run` working from a module the compile refused.
     */
    private static String named(Hir.Var name) {
        return switch (name) {
            case Hir.Var.Denoting d -> d.denotes().name();
            case Hir.Var.Unanswered u -> throw u.unexpectedHere();
        };
    }

    /**
     * Whether the module publishes {@code name}. This is the same question codegen asks before it
     * marks a generated class {@code ACC_PUBLIC} ({@code CodegenContext.pub}), and it is asked here
     * for that reason: the runner reaches the compiled behavior by reflection from another package,
     * which the JVM allows only for a class the module published. A module with no {@code exposing}
     * clause keeps nothing to itself, so a header-less file publishes everything in it.
     */
    private static boolean exposes(Prepared module, String name) {
        return module.published().contains(name);
    }

    /**
     * The behavior to drive.
     *
     * <p>Two questions are asked, and they are not the same one. Whether a behavior can run at all is
     * asked of the module's own workings — it has a {@code let} and needs nothing injected. Whether
     * {@code run} can reach it is asked at the module's edge, because {@code run} stands outside the
     * module and arrives the way any other reader does. A behavior can answer the first and not the
     * second, and one the module keeps to itself is exactly that.
     */
    private static Hir.BehaviorDef resolveBehavior(Compilation compilation, Prepared module,
                                                   String requestedSpelling) {
        // What `--behavior` was given is a name arriving from outside, and it is looked up
        // against names the source settled.
        String requested = CanonicalNames.name(requestedSpelling);
        Map<String, List<BehaviorRequirement>> requirements = requirementsOf(compilation, module);
        // The ones that can be run, in the order the module declares them. A reader is given this
        // list to pick from, so it is held as something that has an order rather than as a set of
        // names put in whatever a walk of them came to.
        java.util.SequencedMap<String, Hir.BehaviorDef> drivable = new java.util.LinkedHashMap<>();
        for (Hir.BehaviorDef b : module.behaviors()) {
            if (!exposes(module, b.name())) {
                continue;
            }
            // Two facts, and each is asked of whoever owns it. Whether there is a body here to run
            // is the module's classification; whether anything has to be handed to it is what the
            // declaration says it depends on.
            if (b instanceof Hir.SpecBehavior spec
                    && module.implementationOf(new ValueName.Behavior(module.name(), spec.name()))
                            .hasBody()
                    && spec.dependsOn().isEmpty()) {
                drivable.put(spec.name(), spec);
            } else if (b instanceof Hir.PipeBehavior pipe
                    && pipelineBlocker(pipe, requirements) == null) {
                drivable.put(pipe.name(), pipe);
            }
        }
        if (requested == null) {
            if (drivable.size() == 1) {
                return drivable.values().iterator().next();
            }
            if (drivable.isEmpty()) {
                throw fail("run.behavior.none");
            }
            throw usage("run.behavior.several", String.join(", ", drivable.sequencedKeySet()));
        }
        Hir.BehaviorDef found = drivable.get(requested);
        if (found != null) {
            return found;
        }
        throw whyNotRunnable(compilation, module, requested, drivable.sequencedKeySet());
    }

    /** A reason a behavior cannot be driven: the catalog key with its arguments, to which the list
     * of behaviors that can be driven is appended. */
    private record Blocker(String key, Object... args) {}

    /**
     * Why a {@code >->} pipeline cannot be driven by {@code run}, or null when every stage is
     * in-language. A pipeline whose flattened stages all have a {@code let} and no {@code depends on}
     * compiles to an {@code $Impl} with a public no-arg constructor, so it runs exactly like a simple
     * behavior. A stage with no implementation (injected from Java) or one that needs its own injected
     * dependencies would make that constructor take those behaviors, which {@code run} cannot supply.
     */
    private static Blocker pipelineBlocker(Hir.PipeBehavior pipe,
            Map<String, List<BehaviorRequirement>> requirements) {
        List<BehaviorRequirement> requires = requirements.get(pipe.name());
        if (requires == null) {
            // An entry for every behavior the module declares, so a missing one is not a pipeline
            // that needs nothing supplied.
            throw new IllegalStateException("`" + pipe.name() + "` is declared and has no"
                    + " requirement set");
        }
        if (requires.isEmpty()) {
            return null;
        }
        // What the composition would be handed, and who wanted it. A dependency the composition
        // itself asks for is a stage with no implementation; one another definition asks for came in
        // through a stage that declares it.
        BehaviorRequirement first = requires.get(0);
        if (first.requiredBy().contains(pipe.name())) {
            String stage = first.dependency().toString();
            return new Blocker("run.pipeline.noimpl", pipe.name(), stage);
        }
        String stage = first.requiredBy().get(0);
        List<String> wanted = new java.util.ArrayList<>();
        for (BehaviorRequirement each : requires) {
            if (each.requiredBy().contains(stage)) {
                wanted.add("`" + each.dependency().name() + "`");
            }
        }
        return new Blocker("run.pipeline.depends", pipe.name(), stage, String.join(", ", wanted));
    }

    /**
     * What each behavior of the module has to be handed to be built.
     *
     * <p>Asked of the compilation rather than worked out from the stages here. Which behavior a
     * stage names was answered when the module was resolved, and a name is not the answer: a stage
     * naming another module's behavior and one naming this module's own can be written the same, so
     * a walk that matched the spelling offered a composition nothing here can build as one `run`
     * could drive. This is the same answer the emitter reads when it decides whether the generated
     * class takes a constructor argument, which is the thing `run` needs to know.
     */
    private static Map<String, List<BehaviorRequirement>> requirementsOf(Compilation compilation,
                                                                        Prepared module) {
        Map<String, List<BehaviorRequirement>> answered =
                compilation.db().ask(new Bodies.Requirements(module.name())).value();
        if (answered == null) {
            // The module compiled, so this was answered. Read as no requirements at all, every
            // composition in it would be offered as one `run` can build.
            throw new IllegalStateException("`" + module.name() + "` compiled and what its"
                    + " behaviors require was not answered");
        }
        return answered;
    }

    /**
     * Why the behavior the caller named cannot be driven, with the ones that can.
     *
     * <p>A behavior the module keeps to itself is answered as that and nothing else, ahead of the
     * reasons that read its workings. Those reasons describe what is inside the module, which is not
     * what a reader standing outside it is owed, and following one of them would only bring the
     * author back to the same refusal.
     */
    private static RunException whyNotRunnable(Compilation compilation, Prepared module,
                                               String name,
                                               java.util.SequencedSet<String> drivable) {
        String available = drivable.isEmpty() ? "none" : String.join(", ", drivable);
        Map<String, List<BehaviorRequirement>> requirements = requirementsOf(compilation, module);
        for (Hir.BehaviorDef b : module.behaviors()) {
            if (!b.name().equals(name)) {
                continue;
            }
            if (!exposes(module, name)) {
                return fail("run.behavior.notexposed", name, available);
            }
            if (b instanceof Hir.PipeBehavior pipe) {
                Blocker blocker = pipelineBlocker(pipe, requirements);
                if (blocker == null) {
                    return fail("run.behavior.runnable", name, available);
                }
                Object[] args = new Object[blocker.args().length + 1];
                System.arraycopy(blocker.args(), 0, args, 0, blocker.args().length);
                args[args.length - 1] = available;
                return fail(blocker.key(), args);
            }
            if (b instanceof Hir.SpecBehavior spec) {
                // Two ways to have no body, and they send an author to different places: one is
                // supplied from Java and the other is a `let` this model has not written yet. Which
                // of them this is, is the module's answer and not a table read again here.
                switch (module.implementationOf(
                        new ValueName.Behavior(module.name(), spec.name()))) {
                    case IMPLEMENTED -> { }
                    case INJECTION_TARGET -> {
                        return fail("run.behavior.noimpl", name, available);
                    }
                    case UNIMPLEMENTED -> {
                        return fail("run.behavior.unwritten", name, available);
                    }
                }
                if (!spec.dependsOn().isEmpty()) {
                    return fail("run.behavior.depends", name, dependencyNames(spec), available);
                }
            }
        }
        return fail("run.behavior.unknown", name, available);
    }

    // --- input --------------------------------------------------------------------------------

    /**
     * The behavior's arguments, read from {@code --input}.
     *
     * <p>How the text is cut into arguments is not a question the syntax answers. From two inputs up
     * it is: the text is a JSON array of that length, positionally, and an array of another length or
     * no array at all is refused by arity alone. A single input is written as it stands, and there the
     * same text has two readings — for {@code (xs: List<Int>)}, {@code [1,2,3]} is the argument, and
     * {@code [[1,2,3]]} is the argument written inside the argument array the two-input form takes.
     * Arity cannot tell them apart; only decoding against the parameter type can. So the split and the
     * decode are one step, taken with the types in hand.
     */
    private static Object[] decodeInputs(ClassLoader loader, String name,
                                         List<BoundaryInput> ins, String inputJson) {
        int arity = ins.size();
        if (arity == 0) {
            return new Object[0];
        }
        if (inputJson == null) {
            throw usage("run.input.missing", name, arity);
        }
        JsonNode tree = parseJson(inputJson);
        if (arity == 1) {
            return new Object[] {decodeSoleInput(loader, ins.get(0), tree)};
        }
        if (!tree.isArray()) {
            throw fail("run.input.notarray", name, arity);
        }
        if (tree.size() != arity) {
            throw fail("run.input.count", name, arity, tree.size());
        }
        Object[] args = new Object[arity];
        for (int i = 0; i < arity; i++) {
            args[i] = decode(loader, ins.get(i), tree.get(i), i);
        }
        return args;
    }

    /**
     * The sole input, read as it stands — and only when that fails, read again as the value a
     * one-element array wraps.
     *
     * <p>The order is what makes the second reading safe: an input that is an array in its own right
     * decodes on the first attempt and never reaches it. Being an array is not the mistake; failing as
     * the value while succeeding as the array's sole element is. When the element fails too, the input
     * is wrong for some other reason and the decoder's own report is what says so.
     *
     * <p>Only a refusal asks for the second reading. A run with no room for what decoding computed
     * is not a refusal of the value, so it ends the read where it happened and nothing is decoded
     * again after it.
     */
    private static Object decodeSoleInput(ClassLoader loader, BoundaryInput shape,
                                          JsonNode tree) {
        return switch (read(loader, shape, tree, 0)) {
            case JsonBoundary.Read.Value v -> v.value();
            case JsonBoundary.Read.Refused r -> {
                if (tree.isArray() && tree.size() == 1 && decodes(loader, shape, tree.get(0))) {
                    throw fail("run.input.wrapped");
                }
                throw refusal(r, 0);
            }
        };
    }

    /** Whether {@code raw} decodes as {@code type}, asked without reporting anything. */
    private static boolean decodes(ClassLoader loader, BoundaryInput shape, JsonNode raw) {
        return read(loader, shape, raw, 0) instanceof JsonBoundary.Read.Value;
    }

    // --- decode / encode ----------------------------------------------------------------------

    /**
     * One input read at its position in the argument vector.
     *
     * <p>The reading is {@link JsonBoundary}'s; what is here is where it sat in {@code --input} and
     * how that is said. A position in an argument vector is a thing only a command line has, so the
     * boundary answers with what it found and this turns it into the message a reader gets.
     */
    private static Object decode(ClassLoader loader, BoundaryInput shape, JsonNode raw,
                                 int index) {
        return switch (read(loader, shape, raw, index)) {
            case JsonBoundary.Read.Value v -> v.value();
            case JsonBoundary.Read.Refused r -> throw refusal(r, index);
        };
    }

    /** A decoder's refusal of the input at {@code index}, as the message a reader gets. */
    private static RunException refusal(JsonBoundary.Read.Refused refused, int index) {
        return new RunException("run.decode.failed", 1, refused.issues(), index + 1,
                detail(refused.issues()));
    }

    /**
     * {@link JsonBoundary#read}, with the one thing a decoder throws that is not a defect said as
     * what it is: the run having no room for what the decoder computed, an invariant's arithmetic
     * past what a {@code BigDecimal} keeps. It is the platform failing and says nothing about the
     * input's shape, so it is neither a refusal of the value nor an input that is not shaped like its
     * type (spec §jvm-abort).
     */
    private static JsonBoundary.Read read(ClassLoader loader, BoundaryInput shape, JsonNode raw,
                                          int index) {
        try {
            return JsonBoundary.read(loader, shape, raw);
        } catch (OutOfRoom e) {
            throw fail("run.decode.outofroom", index + 1, e.getMessage());
        }
    }

    /** The decoder's issues as one line: each at its JSON pointer, in the order they were found. */
    private static String detail(Issues issues) {
        return issues.asList().stream()
                .map(i -> jsonPointer(i.path()) + ": " + i.message())
                .collect(Collectors.joining("; "));
    }


    /**
     * The whole output, encoded.
     *
     * <p>{@link JsonBoundary#write} descends the value by recursion, so a value that nests deeply
     * enough runs the stack out before the writer ever counts a level. A behavior can build a value
     * deeper than anything it was handed, so this is reached from input the boundary accepted. A
     * {@code StackOverflowError} is not a {@code RunException}, so left alone it reaches the caller
     * as a stack trace.
     */
    private static Object encodeOutput(ClassLoader loader, String pkg, String behavior,
                                       BoundaryOutput out, Object result) {
        try {
            return JsonBoundary.write(loader, pkg, behavior, out, result);
        } catch (StackOverflowError _) {
            throw fail("run.encode.toodeep");
        }
    }

    // --- reflection helpers -------------------------------------------------------------------

    /**
     * The behavior applied to its arguments, with the two ways that fails told apart.
     *
     * <p>The behavior itself throwing arrives as an {@code InvocationTargetException} and is the
     * behavior's failure, where it is something a program can end with; what no program ends with is
     * the compiler's output failing. Anything else — the class not there, no no-arg constructor, no
     * reachable {@code apply} — is the runner unable to start it, which after the exposed check is
     * codegen and the runner disagreeing rather than anything the module did. Reported as one, the
     * second reads as the behavior having run and failed, and sends the author looking through a
     * body that was never entered.
     */
    static Object invoke(ClassLoader loader, String pkg, String behavior, Object[] args) {
        try {
            return GeneratedBehavior.apply(loader, pkg, behavior, args);
        } catch (LinkageError e) {
            // Loading the compiled class is where the JVM verifies it, and that failure arrives
            // here as it is and not wrapped by a call. A class this compile generated that will not
            // link is the compiler failing; what is left is the class's own initializer or the
            // runtime, which is the behavior not running.
            GeneratedLinkage.rejectDefect(e);
            Throwable ended = whatTheInitializerThrew(e);
            throw fail("run.behavior.failed", behavior, String.valueOf(ended));
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable cause = e.getCause();
            GeneratedCodeEnding.rejectDefect(cause);
            Throwable ended = whatTheInitializerThrew(cause);
            throw fail("run.behavior.failed", behavior, String.valueOf(ended));
        } catch (ReflectiveOperationException e) {
            throw fail("run.behavior.unreachable", behavior,
                    GeneratedBehavior.implClass(pkg, behavior), e.toString());
        }
    }

    /** What {@code thrown} says of the behavior failing: an initializer's error says only that it
     *  failed, and what it threw is its cause. */
    private static Throwable whatTheInitializerThrew(Throwable thrown) {
        return thrown instanceof ExceptionInInitializerError initializer
                && initializer.getCause() != null ? initializer.getCause() : thrown;
    }

    // --- small utilities ----------------------------------------------------------------------

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw fail("run.read.failed", file.toString(), Why.of(e));
        }
    }

    private static String jsonPointer(net.unit8.raoh.Path path) {
        String p = path.toJsonPointer();
        return p.isEmpty() ? "(root)" : p;
    }

    /**
     * A fraction is kept as the decimal it was written. Left to the default, the mapper parses one as
     * a {@code double} before any decoder sees it, and a {@code Decimal} would be read from the
     * nearest binary value instead of the number that was written (spec
     * §a-boundary-scalar-is-read-not-converted); the decoder refuses that, so a program's input
     * could not be read at all.
     *
     * <p>An object that names a member twice is refused rather than read as the last of them: the
     * tree would keep one value and drop the other before any decoder saw either, and what a program
     * is run on would not be what was written.
     *
     * <p>What follows the first value is asked of the parser in {@link #parseJson}, not left to the
     * mapper. The mapper reports it as the same exception type it reports a repeated member with, and
     * a type that stands for two reasons cannot say which one happened.
     */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    /** How deep the mapper reads and writes before it refuses, counted in levels of JSON. */
    private static final int READ_DEPTH_LIMIT =
            StreamReadConstraints.defaults().getMaxNestingDepth();
    private static final int WRITE_DEPTH_LIMIT =
            StreamWriteConstraints.defaults().getMaxNestingDepth();

    /**
     * The depth a context stands at when its side has just refused a value for nesting. The two
     * sides count differently, measured: reading stands on the level it refused to enter, and
     * writing on the last level it accepted.
     */
    private static final int READ_REFUSAL_DEPTH = READ_DEPTH_LIMIT + 1;
    private static final int WRITE_REFUSAL_DEPTH = WRITE_DEPTH_LIMIT;

    /**
     * Parses {@code --input}.
     *
     * <p>The parser is made here rather than left to {@code readTree(String)} because the exception a
     * depth refusal throws carries neither a location nor the parser that raised it. Holding the
     * parser is what lets the refusal name the path it gave up at, the way every other thing the
     * boundary rejects is named.
     *
     * <p>Input with nothing in it reads as the missing node rather than as no node at all, so an
     * empty {@code --input} reaches the same refusal as input of the wrong shape.
     *
     * <p>What fails is told apart by the type the mapper throws and the type of its cause, never by
     * its text, and each is said as what it is. A number whose exponent no {@code BigDecimal} keeps in
     * its 32-bit scale is valid JSON and a {@code Decimal}, and is the run having no room to write it
     * (spec §jvm-abort). It is a {@code StreamReadException} as a syntax error is, and the
     * {@code NumberFormatException} that caused it is what a syntax error does not have: the reader
     * makes a number only of text it has already read as one.
     * The reader's own limits — a number, a name or a document too long — refuse text that is as much
     * JSON. A member named twice is valid JSON that the tree would read as the last of them, so it is
     * refused. A second value after the first is not JSON as a document, which is asked of the parser
     * directly so that the mapper's one exception type for a repeated member stands for that alone.
     * Only a {@code StreamReadException} that is none of these is a syntax error. Which type the
     * mapper uses for each is what was measured against the version this module builds with, and
     * {@code RunnerTest} pins it: an upgrade that wraps one of them fails there and not in a
     * diagnostic. A failure of any other type is not attributed to the input; it reaches the caller
     * as thrown.
     */
    private static JsonNode parseJson(String input) {
        JsonParser parser = JSON.createParser(input);
        try {
            JsonNode tree = JSON.readTree(parser);
            if (tree != null && parser.nextToken() != null) {
                throw fail("run.input.trailing");
            }
            return tree == null ? JSON.missingNode() : tree;
        } catch (RuntimeException e) {
            TokenStreamContext where = parser.streamReadContext();
            if (refusedForDepth(e, where, READ_REFUSAL_DEPTH)) {
                throw tooDeep("run.input.toodeep", where, READ_DEPTH_LIMIT);
            }
            if (e instanceof StreamReadException && e.getCause() instanceof NumberFormatException) {
                throw fail("run.input.outofroom", depthPath(where));
            }
            if (e instanceof MismatchedInputException) {
                throw fail("run.input.duplicate", depthPath(where));
            }
            if (e instanceof StreamConstraintsException) {
                throw fail("run.input.limit", depthPath(where), e.getMessage());
            }
            if (e instanceof StreamReadException) {
                throw fail("run.input.badjson", e.getMessage());
            }
            throw e;
        } finally {
            parser.close();
        }
    }

    /** Renders the encoded output. The generator is held for the same reason the parser is. */
    private static String writeJson(Object tree) {
        StringWriter out = new StringWriter();
        JsonGenerator generator = JSON.createGenerator(out);
        try {
            JSON.writeValue(generator, tree);
            return out.toString();
        } catch (Exception e) {
            // read before the close in `finally`, which resets the generator's context to the root
            TokenStreamContext where = generator.streamWriteContext();
            if (refusedForDepth(e, where, WRITE_REFUSAL_DEPTH)) {
                throw tooDeep("run.output.toodeep", where, WRITE_DEPTH_LIMIT);
            }
            throw fail("run.output.json", Why.of(e));
        } finally {
            generator.close();
        }
    }

    /**
     * Whether {@code failure} is the reader or writer refusing a value for its depth.
     *
     * <p>{@code StreamConstraintsException} is not the depth refusal alone: the reader raises the
     * same type for a number too long, a name too long, a string too long, a document too long and a
     * token count too high. Which limit it was is asked of the context's own depth rather than of
     * the exception's text, which is prose Jackson is free to rewrite.
     *
     * <p>Standing at {@code refusalDepth} is the depth refusal and can be nothing else. A value
     * refused for another reason stands shallower: the reader admits scalars at every level up to
     * the limit, so the deepest a long number can be refused at is one level short of where a
     * refusal for depth stands. Every other constraint is the reader's limit and not a depth.
     */
    private static boolean refusedForDepth(Exception failure, TokenStreamContext where,
                                           int refusalDepth) {
        return failure instanceof StreamConstraintsException
                && where.getNestingDepth() >= refusalDepth;
    }

    /**
     * A value that nests deeper than the boundary handles, reported where it stopped.
     *
     * <p>The limit is named rather than the value's own depth: reading and writing both stop at the
     * level that crosses the limit, so how much deeper the value goes was never counted. What is
     * counted is levels of JSON, which is not levels of the data — one level of a self-referential
     * data spends a level for its object and another for the list that carries the next one.
     */
    private static RunException tooDeep(String key, TokenStreamContext where, int limit) {
        return fail(key, depthPath(where), Integer.toString(limit));
    }

    /** How much of the path to the deepest level is worth reading. */
    private static final int DEPTH_PATH_SEGMENTS = 8;

    /**
     * The path the depth limit was reached at, cut short. Nesting that deep is nesting that repeats,
     * so the whole pointer runs to hundreds of segments of the same few names; the head is the part
     * that says which branch went deep.
     */
    private static String depthPath(TokenStreamContext where) {
        String pointer = where.pathAsPointer().toString();
        if (pointer.isEmpty()) {
            return "(root)";
        }
        int cut = 0;
        for (int i = 0; i < DEPTH_PATH_SEGMENTS; i++) {
            int next = pointer.indexOf('/', cut + 1);
            if (next < 0) {
                return pointer;
            }
            cut = next;
        }
        return pointer.substring(0, cut) + "/…";
    }
}
