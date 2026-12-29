package souther.lsp.analysis;

import souther.compiler.diag.SourceLayouts;
import souther.compiler.diag.PhysicalPos;
import souther.compiler.cst.SourceLayout;
import souther.compiler.source.SourceId;

import souther.compiler.CompilationSources;
import souther.compiler.Compiler;
import souther.compiler.meta.ModulePath;
import souther.compiler.check.BehaviorRequirement;
import souther.compiler.check.Desugared;
import souther.compiler.check.Prepared;
import souther.compiler.check.Requirements;
import souther.compiler.check.DeclaredSig;
import souther.compiler.check.Sig;
import souther.compiler.check.Resolve;
import souther.compiler.check.Scoping;
import souther.compiler.check.SpecImplementation;
import souther.compiler.examples.ExampleProvisioning;
import souther.compiler.CompileTerms;
import souther.compiler.execute.EvaluationPolicy;
import souther.compiler.observe.HelperRowOutcome;
import souther.compiler.query.Abandonment;
import souther.compiler.query.Adequacy;
import souther.compiler.query.ArmSummary;
import souther.compiler.query.RowObservation;
import souther.compiler.query.Measurement;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.Front;
import souther.compiler.query.HelperRows;
import souther.compiler.query.Names;
import souther.compiler.query.ObligationAssessment;
import souther.compiler.query.RowWork;
import souther.compiler.query.Shapes;
import souther.compiler.check.CapabilityResult;
import souther.compiler.check.ClauseDischarge;
import souther.compiler.check.FragmentReason;
import souther.compiler.check.RequiredPart;
import souther.compiler.check.StaticRoute;
import souther.compiler.check.ContractDischarge;
import souther.compiler.check.ContractDischarge.RuleDischarge;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;
import souther.compiler.CanonicalNames;
import souther.compiler.ast.Hir;
import souther.compiler.ast.WrittenName;
import souther.compiler.cst.CstError;
import souther.compiler.cst.CstLexer;
import souther.compiler.cst.CstParser;
import souther.compiler.cst.GreenToken;
import souther.compiler.cst.LineIndex;
import souther.compiler.diag.CompileException;
import souther.compiler.editor.EditorSymbols;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.DiagnosticRenderer;
import souther.compiler.diag.DiagnosticView;
import souther.compiler.diag.Messages;
import souther.compiler.diag.Located;
import souther.compiler.diag.Spot;
import souther.compiler.diag.Region;
import souther.compiler.diag.QuotedFrom;
import souther.compiler.diag.Repair;
import souther.compiler.diag.UnnamedRegion;
import souther.compiler.diag.ReportContext;
import souther.compiler.diag.SourceContext;
import souther.compiler.diag.Shown;
import souther.compiler.diag.SourcePos;
import souther.compiler.sites.DeclaredParameter;
import souther.compiler.sites.CalledBehavior;
import souther.compiler.sites.MemberReceiver;
import souther.compiler.sites.Published;
import souther.compiler.sites.SemanticSnapshot;
import souther.compiler.cst.SyntaxElement;
import souther.compiler.cst.SyntaxKind;
import souther.compiler.cst.SyntaxNode;
import souther.compiler.cst.SyntaxToken;
import souther.compiler.cst.TopLevelForm;
import souther.compiler.fmt.Formatter;
import souther.compiler.fmt.Skeleton;
import souther.compiler.frontend.AstBuilder;
import souther.lsp.protocol.CodeAction;
import souther.lsp.protocol.CodeLens;
import souther.lsp.protocol.CompletionItem;
import souther.lsp.protocol.DocumentHighlight;
import souther.lsp.protocol.DocumentSymbol;
import souther.lsp.protocol.Hover;
import souther.lsp.protocol.InlayHint;
import souther.lsp.protocol.Location;
import souther.lsp.protocol.LspDiagnostic;
import souther.lsp.protocol.Position;
import souther.lsp.protocol.Range;
import souther.lsp.protocol.SignatureHelp;
import souther.lsp.protocol.TextEdit;
import souther.lsp.protocol.WorkspaceSymbol;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * The language-analysis core, independent of the LSP transport: pure functions from source text to
 * the data an editor asks for. Diagnostics come from the recovering CST parser (all syntax errors)
 * and, when the syntax is clean, a best-effort compile that surfaces the first semantic error
 * (the type checker does not recover yet, ADR-deferred).
 */
public final class Analyzer {

    /**
     * The language an editor's markers are written in.
     *
     * <p>The server's policy, in the server, and English rather than resolved. A language server is
     * told which files the workspace holds and nothing about which language its user reads, so there
     * is no answer here to resolve from; reaching for {@code SOUTHER_LANG} would let whichever shell
     * happened to launch the editor decide what the editor shows. Named once, because a marker's
     * text and a linked location's label are the same answer.
     */
    private static final Locale EDITOR_LANGUAGE = Locale.ENGLISH;

    /**
     * The workspace's compile, kept between edits. An answer is recomputed only when something it
     * read has changed, so a keystroke costs what it reached rather than a whole workspace — and a
     * source that is edited back to what it said costs nothing at all.
     *
     * <p>Null until the first workspace-wide diagnose; a single-document analysis does not build
     * one, because it is a compile of one file with nothing else in sight.
     */
    private Compilation workspaceCompile;

    /** What each open document reaches from outside itself, as the last compile that could answer
     * said. Held across edits so completion has something to offer while the document being typed in
     * is held out of the compile for its syntax errors. */
    private final NamesFromElsewhere elsewhere = new NamesFromElsewhere();

    /** What the last compile that could answer said each document owes a declaration for. */
    private final LastAnswered<List<CompletionItem>> behaviorsOwed = new LastAnswered<>();

    /**
     * The compile of the document being typed in, finished off where the author has not finished it.
     *
     * <p>Its own store and not the workspace's, and what it keeps is answers about the source it was
     * last given rather than answers to fall back on. Every question is put to the buffer as it
     * stands; an answer from an earlier revision is never handed over because this one could not be
     * reached, which is what {@link LastAnswered} is for and what a receiver must not be read
     * through — the fields of the type that used to be there wear the shape of a right answer.
     */
    private final SemanticProbe probe;

    /**
     * How much of what the rows cover this editor was told to measure. Off by default.
     *
     * <p>Off because measuring costs what it costs and an editor recompiles on every keystroke:
     * `witness` reads what the compile already ran, and `all` generates a second set of classes and
     * runs every row again on every save. Whichever is asked for, it is decided before anything is
     * asked of a compile — the answers are memoised, so a compile cannot be told halfway through.
     */
    private Adequacy.Asked measure = Adequacy.Asked.NOTHING;

    /** Where the day rows are written on is read from. */
    private final Clock clock;

    /**
     * The day the request being answered writes rows on, read off {@link #clock} as the request
     * arrives ({@link #startAnswering}).
     *
     * <p>Handed to every compile this hands out, with the sources it is brought up to date with:
     * a compile is kept across requests, and one made before midnight writes the rows a request
     * after it asks for on the day of the request.
     */
    private LocalDate writtenOn;

    /**
     * What every row a compile of this analyzer evaluates is held to: the policy of the run that
     * started the server. Unlike the day, it does not change while the server runs.
     */
    private final EvaluationPolicy policy;

    /** An analyzer whose rows are written on the day where it runs. */
    public Analyzer() {
        this(Clock.system(ZoneId.systemDefault()));
    }

    /** An analyzer whose rows are written on the day {@code clock} says, as each request arrives. */
    public Analyzer(Clock clock) {
        this(clock, CompileTerms.ofThisProcess().evaluationPolicy());
    }

    /** The same, holding every row to {@code policy}. */
    public Analyzer(Clock clock, EvaluationPolicy policy) {
        this.clock = clock;
        this.writtenOn = LocalDate.now(clock);
        this.policy = policy;
        this.probe = new SemanticProbe(policy);
    }

    /** What a compile asked for by the request being answered is made on. */
    private CompileTerms terms() {
        return new CompileTerms(writtenOn, policy);
    }

    /**
     * Reads the day off the clock for the request about to be answered.
     *
     * <p>Once a request, so that every compile one request asks for writes on one day however long
     * it takes, and a request after midnight writes on the day after.
     */
    public void startAnswering() {
        writtenOn = LocalDate.now(clock);
    }

    /**
     * Whether the client will come back for an action's edit.
     *
     * <p>False until the handshake says otherwise, which is the protocol's default. What it decides
     * is when the rows are worked out and never whether they are offered: an offer that is worth
     * making is worth making to every client, and one that a client would never resolve has to
     * arrive with its edit or it does nothing.
     */
    private boolean resolvesActions;

    /**
     * What stops the work this analyzer is doing now, short of the answer.
     *
     * <p>Held rather than passed, because what makes the work stop is a property of the unit of work
     * the caller is carrying out and not of any one question inside it: the same value covers the
     * files this reads, the walk the compile makes, and the markers it lays out afterwards. One
     * caller sets it as it begins a unit of work, and every step of that unit asks the same value.
     */
    private Abandonment abandonment = Abandonment.NEVER;

    /**
     * What makes the work this analyzer does from now on stop short of its answer. Set as a unit of
     * work begins, and read by everything that unit reaches — the compile's walk included.
     *
     * <p>Asked at the turn of every walk over the workspace here, and not left to the store's own
     * asking. A question already answered at this revision comes back without the store getting as
     * far as asking, so a loop over every file that reads one each time would go the whole way
     * without being asked once — and a loop over every file that parses one is the work itself.
     */
    public void abandonWhen(Abandonment abandonment) {
        this.abandonment = abandonment;
    }

    /** Whether anything is being measured, which is what decides if an offer can exist where there
     * is no diagnostic to fix. */
    public boolean measuring() {
        return measure.level().readsRows();
    }

    /** What this editor measures from now on. A change starts the workspace compile again, because
     * what it already answered was answered under the old setting. */
    public void measure(Adequacy.Asked asked) {
        if (!this.measure.equals(asked)) {
            this.measure = asked;
            this.workspaceCompile = null;
            this.composingCompile = null;
        }
    }

    /** Whether this client comes back for an action's edit, which the handshake settles. Nothing is
     * recompiled for it: it changes when the rows are worked out, not what they are. */
    public void resolvesActions(boolean asked) {
        this.resolvesActions = asked;
    }

    /** All diagnostics for a document: every syntax error, or — when there are none — the first
     * semantic error a compile turns up, or the warnings a clean compile found. */
    public List<LspDiagnostic> diagnostics(String text) {
        Reading reading = readingOf(text);
        List<LspDiagnostic> out = new ArrayList<>(syntaxOf(reading, reading.lines()));
        if (!out.isEmpty()) {
            return out;   // don't chase semantics through a broken parse
        }
        SourceLayout lines = reading.laidOut();

        return Faults.answering(() -> {
            // The document compiles fully here, so its inline `example`s are evaluated every time its
            // diagnostics are asked, and a failing one (E1805) surfaces as an editor diagnostic. What
            // it imports is resolved like
            // any other import, against a path this document is given none of.
            List<Located> warnings = new ArrayList<>();
            Compiler.compiled(CompilationSources.text(text), ModulePath.EMPTY, warnings,
                    Adequacy.Asked.NOTHING, terms());
            for (Located w : warnings) {
                out.add(fromDiagnostic(text, lines, w.diagnostic()));
            }
            return out;
        }, e -> e instanceof CompileException said ? fromCompile(text, lines, said)
                : List.of(internalError(lines.lines(), e)));
    }

    /**
     * What the recovering parser found, as the editor reads it.
     *
     * <p>One reader for both routes. The single-file route and the workspace route asked the parser
     * the same question and built the answer twice, which is how one of them came to hand over the
     * code and the other a null: a reader in an editor met a syntax error with nothing to look up,
     * and only in a workspace. What is tested is one route, and what makes that cover the other is
     * that there is only one of these.
     *
     * <p>Read off a {@link Reading} and not off the text, so the parse it reports is the one the
     * document's module name and whether it joins a compile were read off: a document is parsed
     * once, and what is said about it comes from that.
     */
    private List<LspDiagnostic> syntaxOf(Reading reading, LineIndex lines) {
        if (reading.unfinished() != null) {
            return List.of(internalError(lines, reading.unfinished()));   // the parse did not finish
        }
        List<LspDiagnostic> found = new ArrayList<>();
        for (CstError<?> e : reading.errors()) {
            found.add(new LspDiagnostic(range(lines, e.offset(), e.offset() + e.width()),
                    LspDiagnostic.ERROR, e.code().name(),
                    Messages.render(e.said(), EDITOR_LANGUAGE)));
        }
        return Collections.unmodifiableList(found);
    }

    /**
     * A marker for the compiler answering with something that is not a diagnostic. Analysis must not
     * take the session with it, but staying silent is its own failure: the author is left looking at
     * a file the editor calls clean. What counts as one is {@link Faults}'.
     */
    private LspDiagnostic internalError(LineIndex lines, Throwable t) {
        return new LspDiagnostic(range(lines, 0, 1), LspDiagnostic.ERROR, null,
                "The compiler failed with an internal error ("
                        + t.getClass().getSimpleName() + ") while checking this file.");
    }

    /**
     * Diagnostics for every file in a workspace, resolved across imports the way the batch compiler
     * links a module set. Each file's syntax errors come from its own recovering parse; a file with a
     * syntax error stays out of the shared compile (it cannot join the graph). The remaining files are
     * compiled together, and each semantic diagnostic is published on the file of the module that owns
     * it — so an error in an imported module lands on that module's document, not on its importer.
     *
     * <p>An import is resolved against the sources in the graph and nothing else. One that names a
     * module no source here declares is reported as unknown, even where a build resolves it from
     * classes: a class file in a workspace is code somebody else may have put there, and this
     * server runs what it compiles.
     */
    public Map<String, List<LspDiagnostic>> diagnostics(ModuleGraph graph) {
        Map<String, List<LspDiagnostic>> out = new LinkedHashMap<>();
        Map<String, String> compileSet = new LinkedHashMap<>();   // uri -> text, syntactically clean only
        Set<String> brokenModules = new HashSet<>();   // names of files held out for their syntax errors

        for (String uri : graph.uris()) {
            abandonment.stopIfAsked();   // between two files, before this one is parsed
            String text = graph.text(uri);
            Reading reading = readingOf(graph, uri);
            out.put(uri, new ArrayList<>(syntaxOf(reading, reading.lines())));
            if (reading.parses()) {
                compileSet.put(uri, text);   // a syntactically broken file cannot join the compile
            } else {
                String name = reading.declares();
                if (name != null) {
                    brokenModules.add(name);   // present but unparseable; importers skip, not cascade
                }
            }
        }

        Map<SourceId, List<Located>> byUri = Faults.answering(
                () -> compileOf(graph, compileSet, brokenModules).diagnostics(), e -> {
                    // Which file broke the walk is not known here, so every file that entered the
                    // compile is marked. Silence would leave the whole workspace looking clean.
                    for (String uri : compileSet.keySet()) {
                        out.get(uri).add(internalError(readingOf(graph, uri).lines(), e));
                    }
                    return Map.of();
                });
        SourceLayouts texts = textsOf(graph);
        for (Map.Entry<SourceId, List<Located>> e : byUri.entrySet()) {
            abandonment.stopIfAsked();   // between two files' markers, before this one is laid out
            List<LspDiagnostic> list = out.get(e.getKey().value());
            if (list == null) {
                continue;
            }
            for (Located loc : e.getValue()) {
                // A workspace names its sources by document URI, so a source id is already the name
                // the editor opens.
                // The document this marker is going in is what this route is reading, and the
                // file the report is listed under is what the compile said. Both, because they
                // are two answers: a problem written in two files is listed under one of them
                // and read from each in turn.
                list.add(project(loc.diagnostic(),
                        ReportContext.of(loc.context().filedUnder().orElse(null),
                                new SourceId(e.getKey().value())),
                        texts, uri -> graph.text(uri) == null ? null : uri));
            }
        }
        return out;
    }

    /**
     * The workspace's compile, brought up to date with what the documents now say.
     *
     * <p>Where this analyzer is told which documents the workspace holds, and so where what it
     * remembers about a document it no longer holds is dropped. {@code sources} is not that set —
     * it is the documents that could join the compile — and a document held out for its syntax
     * errors is one this still has. The graph is, which is why it is taken rather than worked out
     * from the two maps.
     *
     * <p>A document is named by its URI and a URI can be used again, so what was remembered has to
     * be dropped while the document is gone rather than when the next one arrives — by then the two
     * are both "the document at this URI" and nothing tells them apart. Every request that arrives
     * with a workspace comes through here, and a file created or deleted on disk reaches it as a
     * diagnose, so the gap is observed wherever there is one.
     */
    private Compilation compileOf(ModuleGraph graph, Map<String, String> sources, Set<String> broken) {
        elsewhere.forgetAllBut(graph.uris());
        behaviorsOwed.forgetAllBut(graph.uris());
        readings.keySet().retainAll(graph.uris());
        if (workspaceCompile == null) {
            workspaceCompile = Compilation.ofDocuments(sources, broken, ModulePath.EMPTY, terms());
            workspaceCompile.measure(measure);
        } else {
            workspaceCompile.update(sources, broken, writtenOn);
        }
        // Told here rather than where the compile is made: what stops the walk is whichever unit of
        // work reached it, and a compile outlives every one of them.
        workspaceCompile.abandonWhen(abandonment);
        settledFor = graph;
        return workspaceCompile;
    }

    /**
     * The graph {@link #workspaceCompile} was last brought up to date with.
     *
     * <p>A graph is a snapshot and never changes, so a compile brought up to date with it stays up
     * to date with it. One request asks for the compile more than once — a rename asks through the
     * references and again for itself — and each time would sort every document of the workspace
     * again into what joins and what does not, for the answer it already has.
     */
    private ModuleGraph settledFor;

    /**
     * The same compile, for a request — navigation. A file that will not parse is left out of it,
     * as it is for diagnostics: it cannot join a module set.
     */
    private Compilation compileOf(ModuleGraph graph) {
        if (workspaceCompile != null && graph == settledFor) {
            workspaceCompile.abandonWhen(abandonment);
            // The documents are the ones it was brought up to date with; the day may not be.
            return workspaceCompile.writtenOn(writtenOn);
        }
        return compileOf(graph, sorted(graph));
    }

    /** The same, for a request that has already read which documents can join a compile. */
    private Compilation compileOf(ModuleGraph graph, Sorted sorted) {
        return compileOf(graph, sorted.joining(), sorted.broken());
    }

    /**
     * A compile of the same documents whose rows record where each of them went.
     *
     * <p>Its own and not the workspace's. What a run records is settled before a row runs and holds
     * for every reader of it, so asking the workspace compile for it would put the cost of the
     * instrumented classes on every keystroke — and asking this one for anything else would be a
     * second reading of the same documents where the workspace already has one.
     *
     * <p>Handed the documents rather than sorting them again: which of them can join a compile is
     * one answer per request, and the workspace compile beside this one was built from it.
     *
     * <p>Kept between two blocks and brought up to date with the documents before each, the way the
     * workspace compile is. An answer it holds is given again only while nothing it read has
     * changed, so a block is composed from the documents as they are now; what keeping it saves is
     * the compile of everything nobody edited, which a client that does not come back for an edit
     * would otherwise pay in full on every cursor move.
     */
    private Compilation composingRowsOf(Sorted sorted) {
        if (composingCompile == null) {
            composingCompile = Compilation.ofDocuments(sorted.joining(), sorted.broken(),
                    ModulePath.EMPTY, terms());
            composingCompile.observe(RowObservation.RECORD_ARMS);
            composingCompile.measure(measure);
        } else {
            composingCompile.update(sorted.joining(), sorted.broken(), writtenOn);
        }
        composingCompile.abandonWhen(abandonment);
        return composingCompile;
    }

    /** The compile {@link #composingRowsOf} keeps. Null until a block is first composed, and again
     *  once what is measured changes. */
    private Compilation composingCompile;

    /** The workspace as a compile takes it: what can join one, and the modules of what cannot. */
    private record Sorted(Map<String, String> joining, Set<String> broken) {}

    /**
     * Which documents can join a compile, sorted once.
     *
     * <p>Once because a document is one of the two and not the other, and a second reading of that
     * here would be a second answer free to differ from the one the compile was built from — the
     * probe compiles the same workspace with one document standing in for itself, and the rest of it
     * has to be the rest of it.
     */
    private Sorted sorted(ModuleGraph graph) {
        Map<String, String> joining = new LinkedHashMap<>();
        Set<String> broken = new HashSet<>();
        for (String uri : graph.uris()) {
            abandonment.stopIfAsked();
            String text = graph.text(uri);
            Reading reading = readingOf(graph, uri);
            if (reading.parses()) {
                joining.put(uri, text);
            } else if (reading.declares() != null) {
                broken.add(reading.declares());
            }
        }
        return new Sorted(joining, broken);
    }


    /**
     * What one parse of a document found: the syntax errors it met, or what stopped it before it
     * finished, and the module its header names. Whether the document can join a compile, what the
     * editor is told about its syntax and which module it is taken for are all read off this, so a
     * document is parsed once for all three. Where it cannot join, the name is what keeps an
     * importer from being told the module is unknown.
     *
     * <p>Kept with the text it was read from. Every request that arrives with the workspace sorts it
     * into what can be compiled and what cannot, and a request arrives for each keystroke while
     * completion is open; reading every file in the workspace again on each of them is work whose
     * answer cannot have changed, since one text parses one way. On the crm example — seven sources,
     * 3898 lines — it was 7.3 of the 9.3 milliseconds a completion took, and it grows with the
     * workspace rather than with the edit.
     *
     * <p>An open document keeps its tree as well, and what the tree is laid out as, because every
     * question the editor asks is about an open document and each asks one of them. A question that
     * worked them out for itself would pay for the whole document on every request, and inside a
     * loop once for every place it answers about — a hint for each parameter, a location for each
     * use. One text has one tree, so the questions about it share the one this read.
     *
     * <p>A document the editor does not have open keeps only the small facts about it — its syntax
     * errors, its module, its lines, its outline, the line each of its declarations is shown by,
     * what it imports — and lets the tree go. Every file
     * of the workspace has a reading, and a tree is many times the size of its text; nothing the
     * editor asks of a closed file needs one but matching a name by its spelling, which reads the
     * file again where it is asked, and where a closed file's places are wanted the workspace compile
     * already has them laid out.
     *
     * <p>A parse that did not finish keeps nothing to share. What its tree is asked for is asked of
     * the parser again, which fails the way it failed here, so a question that needs the tree meets
     * the failure the question met before it was kept.
     */
    private static final class Reading {

        private final String text;
        private final SourceId document;
        private final boolean keepsTheTree;
        private final SyntaxNode root;
        private final List<CstError<?>> errors;
        private final Throwable unfinished;
        private final String declares;
        private final LineIndex lines;
        private final List<DocumentSymbol> symbols;

        /**
         * Each declaration the text writes, by where its name starts.
         *
         * <p>Read off the tree while there is one to read it off. A reading that lets its tree go
         * reads it before it does; one that keeps its tree reads it the first time it is asked,
         * because an open document is parsed again for every edit and asked about far less often.
         */
        private Map<Integer, Declared> declared;

        /** What is told every time this reading parses its text. */
        private final Runnable parsing;

        /** Laid out the first time a place in the text is asked about, and kept with the tree. */
        private SourceLayout laidOut;

        /**
         * The module each name an import list writes is imported from, the first line naming it
         * winning.
         *
         * <p>Read off the tree, as {@link #declared} is and for the same reason, and so off a text
         * with a syntax error as well: a half-typed body leaves its import lines saying what they
         * say, and a file that went on naming a declaration while it was being typed is one a
         * rename has to reach.
         */
        private Map<String, String> imported;

        private Reading(String text, SourceId document, boolean keepsTheTree, SyntaxNode root,
                        List<CstError<?>> errors, Throwable unfinished, String declares,
                        LineIndex lines, List<DocumentSymbol> symbols,
                        Map<Integer, Declared> declared, Map<String, String> imported,
                        Runnable parsing) {
            this.text = text;
            this.document = document;
            this.keepsTheTree = keepsTheTree;
            this.root = keepsTheTree ? root : null;
            this.errors = errors;
            this.unfinished = unfinished;
            this.declares = declares;
            this.lines = lines;
            this.symbols = symbols;
            this.declared = declared;
            this.imported = imported;
            this.parsing = parsing;
        }

        /**
         * {@code text} parsed, once, as the source of {@code document} — or of no named file where
         * that is null — keeping the tree where {@code keepsTheTree} says to. {@code outline} reads
         * the document's symbols off the tree while there is one; {@code parsing} is told of every
         * parse this reading makes, this one included.
         */
        static Reading of(String text, SourceId document, boolean keepsTheTree,
                          BiFunction<SyntaxNode, LineIndex, List<DocumentSymbol>> outline,
                          Runnable parsing) {
            parsing.run();
            LineIndex lines = new LineIndex(text);
            return Faults.answering(() -> {
                CstParser.Result parsed = CstParser.parse(text);
                return new Reading(text, document, keepsTheTree, parsed.root(), parsed.errors(),
                        null, AstBuilder.headerModuleName(parsed.root()), lines,
                        List.copyOf(outline.apply(parsed.root(), lines)),
                        keepsTheTree ? null : declarationsOf(parsed.root(), text),
                        keepsTheTree ? null : importedBy(parsed.root()), parsing);
            }, e -> new Reading(text, document, keepsTheTree, null, List.of(), e, null, lines,
                    List.of(), Map.of(), Map.of(), parsing));
        }

        /** The same text, as a document the editor has closed: everything but the tree and what
         *  it is laid out as. Nothing is parsed for it. */
        Reading forgettingTheTree() {
            return new Reading(text, document, false, null, errors, unfinished, declares,
                    lines, symbols, declarations(), imports(), parsing);
        }

        /** The declaration whose name starts at {@code offset}, or null where none does. */
        Declared declaredAt(int offset) {
            return declarations().get(offset);
        }

        private Map<Integer, Declared> declarations() {
            if (declared == null) {
                declared = root == null ? Map.of() : declarationsOf(root, text);
            }
            return declared;
        }

        boolean keepsTheTree() {
            return keepsTheTree;
        }

        String text() {
            return text;
        }

        List<CstError<?>> errors() {
            return errors;
        }

        Throwable unfinished() {
            return unfinished;
        }

        String declares() {
            return declares;
        }

        /** Whether the parse finished and met nothing, which is what joining a compile asks. */
        boolean parses() {
            return unfinished == null && errors.isEmpty();
        }

        /** The tree the parser built: the one kept, or — for a document that keeps none — the text
         *  parsed again, here. */
        SyntaxNode root() {
            if (root != null) {
                return root;
            }
            parsing.run();
            return CstParser.parse(text).root();
        }

        /** Where each of the text's places is, by this reading's own count. Kept only with the tree
         *  it was counted from. */
        SourceLayout laidOut() {
            if (laidOut != null) {
                return laidOut;
            }
            SourceLayout counted = SourceLayout.of(root(), text, document);
            if (keepsTheTree) {
                laidOut = counted;
            }
            return counted;
        }

        /** Offsets into the text as lines and columns. Needs no tree, so a parse that did not
         *  finish still has them. */
        LineIndex lines() {
            return lines;
        }

        /** The document's outline, read off the tree when the text was parsed. */
        List<DocumentSymbol> symbols() {
            return symbols;
        }

        /** The module {@code name}, which is canonical, is imported from, or null where no import
         *  line of this text lists it. */
        String importing(String name) {
            return imports().get(name);
        }

        private Map<String, String> imports() {
            if (imported == null) {
                imported = root == null ? Map.of() : importedBy(root);
            }
            return imported;
        }

        /** Each name the import lines under {@code root} list, with the module its line names. */
        private static Map<String, String> importedBy(SyntaxNode root) {
            Map<String, String> out = new HashMap<>();
            for (SyntaxNode top : root.childNodes()) {
                if (top.kind() != SyntaxKind.IMPORT_DECL) {
                    continue;
                }
                SyntaxNode module = top.child(SyntaxKind.QUALIFIED_NAME).orElse(null);
                SyntaxNode list = top.child(SyntaxKind.NAME_LIST).orElse(null);
                if (module == null || list == null) {
                    continue;
                }
                for (SyntaxElement e : list.children()) {
                    if (e instanceof SyntaxToken tok && tok.kind() == SyntaxKind.IDENT) {
                        out.putIfAbsent(nameOf(tok), dottedName(module));
                    }
                }
            }
            return Map.copyOf(out);
        }
    }

    /** Documents this analyzer has already read, by URI. Dropped along with everything else it
     * remembers about a document the workspace no longer holds. */
    private final Map<String, Reading> readings = new HashMap<>();

    /** How many times a document of the workspace has been parsed: into a {@link Reading}, or
     *  again by one that keeps no tree. What a check of whether a question parsed a document reads. */
    private int parsesMade;

    /** The document at {@code uri} in {@code graph}, open or closed as the graph says it is. */
    private Reading readingOf(ModuleGraph graph, String uri) {
        return readingOf(uri, graph.text(uri), graph.isOpen(uri));
    }

    /**
     * The reading of {@code text} as the document at {@code uri}, which keeps its tree where
     * {@code open} says the editor has it open.
     *
     * <p>Which of the two a reading is follows the document and not the text: one text is open in
     * one request and closed in the next. Closing it lets the tree go without reading anything, and
     * opening it again parses the text again, because the tree it was read into is gone.
     */
    private Reading readingOf(String uri, String text, boolean open) {
        Reading had = readings.get(uri);
        if (had != null && had.text().equals(text)) {
            if (had.keepsTheTree() == open) {
                return had;
            }
            if (!open) {
                Reading closed = had.forgettingTheTree();
                readings.put(uri, closed);
                return closed;
            }
        }
        Reading now = Reading.of(text, new SourceId(uri), open, this::outlineOf,
                () -> parsesMade++);
        readings.put(uri, now);
        return now;
    }

    /** A text with no document to keep it under, asked about once. */
    private Reading readingOf(String text) {
        return Reading.of(text, null, true, this::outlineOf, () -> { });
    }

    /** How many times a document has been parsed so far. */
    int parsesMade() {
        return parsesMade;
    }

    /** Whether the reading of the document at {@code uri} is holding a tree. */
    boolean holdsATreeOf(String uri) {
        Reading held = readings.get(uri);
        return held != null && held.root != null;
    }

    /**
     * How the document at {@code uri} — null for a text with no document — is laid out: as the
     * workspace compile laid it out where the compile holds this same text, and by its own reading
     * where it does not — a document held out of the compile for its syntax errors, or one asked
     * about before the compile has read it.
     *
     * <p>The compile's first, because it has one for every document it holds, closed ones included,
     * and the same text laid out for the same document is the same layout either way.
     */
    private SourceLayout laidOut(String uri, Reading reading) {
        if (uri != null && workspaceCompile != null) {
            SourceId id = new SourceId(uri);
            if (reading.text().equals(workspaceCompile.db().ask(new Front.Text(id)).value())) {
                SourceLayout held = workspaceCompile.db().ask(new Front.LayoutOf(id)).value();
                if (held != null) {
                    return held;
                }
            }
        }
        return reading.laidOut();
    }

    /** A source of the compile as the editor names it. A workspace hands its documents over under
     *  their URIs, so the identity a compile files one under is the URI it opens. */
    private static String uriOf(SourceId id) {
        return id == null ? null : id.value();
    }

    /**
     * Where the cursor is, in the terms the compiler answers about: a place in a file, not a line
     * and a column that any file might have.
     *
     * <p>Read off the document. A line and a column are where the reader put the caret, and which
     * of the things written in that file they landed on is the file's to say — so the layout the
     * compilation made of it is asked, and a document this compilation is not holding has no place
     * to answer with.
     */
    private static SourcePos cursor(Compilation compilation, String uri, Position pos) {
        SourceId id = new SourceId(uri);
        SourceLayout laidOut = compilation.db().ask(new Front.LayoutOf(id)).value();
        if (laidOut == null) {
            return null;
        }
        return laidOut.placeAt(laidOut.lines().offsetOf(pos.line(), pos.character()));
    }

    /** What the cursor is on, as the compiler answers it: the type a name at {@code pos} denotes,
     * or the declaration whose own name is there. Null when the compiler cannot say — a file it
     * could not read, or a name in the value namespace. */
    private TypeSymbol typeUnderCursor(Compilation compilation, String uri, Position pos) {
        SourcePos at = cursor(compilation, uri, pos);
        return at == null ? null : compilation.db().ask(new Names.TypeAt(at)).value();
    }

    /**
     * The characters one written name occupies, counting only its last segment: renaming a type
     * rewrites the {@code Amount} of {@code up.Amount}, never the {@code up}.
     *
     * <p>Read off the tokens the name is written with, not measured in the name. The two differ by
     * however many combining marks the author typed, and by whatever the grammar lets stand between
     * a qualifier and the name it qualifies — a space, a comment, a line break — so an offset
     * counted in the name lands inside the qualifier at one end and short of the last character at
     * the other.
     */
    private Range writtenRange(SourceLayouts texts, WrittenName written) {
        Region segment = written.lastSegment();
        return new Range(editorPosition(texts, segment.start()),
                editorPosition(texts, segment.end()));
    }

    /** A compiler position as an editor counts, both of its numbers being one less. */
    private static Position editorPosition(SourceLayouts texts, SourcePos at) {
        PhysicalPos sits = texts == null ? null : texts.resolve(at);
        return sits == null ? new Position(0, 0)
                : new Position(sits.line() - 1, sits.column() - 1);
    }

    /**
     * The document a compiler answer is about: the file its position names, or — for a position
     * that names none — the file of the module it was asked of. Null when neither is a document
     * this editor has open.
     *
     * <p>Every answer that carries a position carries the file it was written in, and what a module
     * is made of is not all written in one file: its own source and every attached {@code examples
     * for} file beside it. Filing an answer under the module's own source is right exactly while a
     * module is one file, and nothing checks that it is.
     */
    private String documentOf(SourcePos written, String moduleUri, ModuleGraph graph) {
        String uri = written == null ? moduleUri : switch (written.quotedFrom()) {
            case souther.compiler.diag.QuotedFrom.ASourceThisCompileHolds(var source) ->
                    source.value();
            // A place with no file of its own is shown against the module's, which is the file this
            // answer was asked of. Right while a module is one file, and nothing checks that it is.
            case souther.compiler.diag.QuotedFrom.TextItCannotShow _,
                 souther.compiler.diag.QuotedFrom.TextItCannotName _ -> moduleUri;
        };
        return uri != null && graph.text(uri) != null ? uri : null;
    }

    /**
     * Where a name the compiler answered about is written, as a place an editor can open.
     *
     * <p>Which file, which characters and how many of them all come from the compiler's answer,
     * which carries the occurrence the name was read from. This used to take a name and a position
     * and look through the syntax tree for a token at or after it spelling that name, because the
     * position it was given was the start of a form rather than of a name. Two things went wrong
     * with that and both were invisible until someone wrote a decomposed name: the token was
     * compared to the name, so a declaration spelled one way was never found from a reference
     * spelled the other; and the range came out as wide as the name rather than as the spelling.
     */
    private Optional<Location> nameAt(WrittenName written, String moduleUri, ModuleGraph graph) {
        if (written == null || !written.authored()) {
            return Optional.empty();
        }
        String uri = documentOf(written.pos(), moduleUri, graph);
        return uri == null ? Optional.empty()
                : Optional.of(new Location(uri, writtenRange(textsOf(graph), written)));
    }

    /**
     * What each behavior in this document has been pinned down to, as a line above its declaration.
     *
     * <p>Where the author is working is where the numbers are worth reading. The same figures are in
     * {@code souther examples}, and a report in another window is a report nobody opens while writing
     * the behavior it is about.
     *
     * <p>Empty unless there is a workspace compile and this editor was asked to measure. One document
     * is not enough to answer from: a behavior's rows are written across its module's own source and
     * any number of attached files, and reading one file would report what another covers as
     * uncovered — which is worse than saying nothing, being wrong rather than absent.
     *
     * <p>And above each helper rows are written about, how many of them it holds.
     */
    public List<CodeLens> codeLenses(String uri, ModuleGraph graph) {
        if (!measure.level().readsRows()) {
            return List.of();
        }
        Compilation compilation = compileOf(graph);
        String module = moduleOf(compilation, graph, uri);
        if (module == null) {
            return List.of();
        }
        souther.compiler.check.Prepared written =
                compilation.db().ask(new Shapes.Prepared(module)).value();
        if (written == null) {
            return List.of();
        }
        Adequacy.Of adequacy = compilation.adequacy(module);
        List<CodeLens> out = new ArrayList<>();
        SourceLayouts texts = textsOf(graph);
        for (Hir.BehaviorDef behavior : written.behaviors()) {
            abandonment.stopIfAsked();
            // A module's declarations need not all be in this document, and a line number from
            // another file read against this one's index points somewhere arbitrary.
            if (!uri.equals(documentOf(behavior.pos(), null, graph))) {
                continue;
            }
            String title = lensTitle(compilation, module, behavior.name(), adequacy);
            if (title != null) {
                out.add(new CodeLens(lensAnchorRange(texts, behavior.pos()), title));
            }
        }
        Map<String, HelperRows> exampled = new LinkedHashMap<>();
        for (HelperRows helper : HelperRows.of(compilation.db(), module)) {
            exampled.put(helper.helper(), helper);
        }
        for (Desugared.Fn fn : written.fns()) {
            HelperRows rows = exampled.get(fn.name());
            if (rows != null && uri.equals(documentOf(fn.read().pos(), null, graph))) {
                out.add(new CodeLens(lensAnchorRange(texts, fn.read().pos()),
                        helperLensTitle(rows)));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** One helper's line: how many rows are written about it and how many it answers as they
     *  state. No measure beside them, a helper being owed no row. */
    private static String helperLensTitle(HelperRows helper) {
        int rows = helper.rows().size();
        return rows + (rows == 1 ? " row" : " rows") + " · holding "
                + helper.ended(HelperRowOutcome.Ended.HELD).size() + "/" + rows;
    }

    /**
     * The module this document is part of — the one it declares, or the one an attached
     * {@code examples for} file's rows are for.
     *
     * <p>The compile's answer, with the header read only for a file the compile does not have: one
     * held out for its syntax errors, which is the one case where there is nothing to ask. Reading
     * the header first is what left a cursor in an attached file belonging to no module and being
     * asked nothing.
     */
    private String moduleOf(Compilation compilation, ModuleGraph graph, String uri) {
        String known = compilation.moduleOf(new SourceId(uri));
        if (known != null) {
            return known;
        }
        String text = graph.text(uri);
        return text == null ? null : readingOf(graph, uri).declares();
    }

    /**
     * One behavior's line, or null where there is nothing to say about it.
     *
     * <p>A measure that could not be made is left out rather than printed as a zero. A behavior with
     * no rows has no numbers at all, and a lens reading {@code out 0/2} over one nobody has exampled
     * yet reports the model as failing something it was never asked.
     */
    private static String lensTitle(Compilation compilation, String module, String behavior,
                                    Adequacy.Of adequacy) {
        // Asked for rather than walked. This gathered the rows out of each source itself and read a
        // source that did not answer as one holding no rows, so a behavior whose file could not be
        // evaluated drew the same lens as one nobody has exampled — and drew none (issue #996).
        Map<String, Adequacy.RowReading> readings =
                compilation.db().ask(new Adequacy.RowReadings(module)).value();
        if (readings == null) {
            // The compile did not get as far as the shapes, so there is nothing to draw a lens
            // from. Not a reading that found no rows, which is what an editor would show as one.
            return null;
        }
        List<souther.compiler.observe.RowOutcome> read =
                Adequacy.RowReadings.readingFor(readings, behavior).measured().made()
                        .map(Adequacy.Observed::rows).orElse(null);
        if (read == null || read.isEmpty()) {
            // No numbers to show: either nobody has written a row here, or nothing read the ones
            // that are. A lens saying `0 rows` would be this deciding which of those it was.
            return null;
        }
        int rows = read.size();
        int pending = (int) read.stream()
                .filter(r -> r.disposition() == souther.compiler.observe.Disposition.PENDING)
                .count();
        List<String> parts = new ArrayList<>();
        parts.add(rows + (rows == 1 ? " row" : " rows"));
        if (pending > 0) {
            parts.add(pending + " pending");
        }
        Adequacy.SignatureEvidence signature =
                adequacy.signatures() == null ? null : adequacy.signatures().get(behavior);
        if (signature != null && !signature.output().declared().isEmpty()) {
            signature.output().cases().made().ifPresent(cases ->
                    parts.add("out " + cases.specified().size() + "/"
                            + signature.output().declared().size()));
        }
        souther.compiler.query.Measure<List<souther.compiler.query.BorderObligationPointAssessment>>
                account = adequacy.accounts() == null ? null : adequacy.accounts().get(behavior);
        if (account != null) {
            // What this behavior is owed a row for, and not every point of every line it met. A
            // line the declarations drew is answered once for the module by a row written for any
            // behavior carrying the type, so a lens over a behavior that counted those would be
            // telling this author about work that is not theirs.
            //
            // Over the points and not over the borders or the readings. A border owes a row at up
            // to four of them, and a line is owed once however many positions read it, so
            // counting either would call a line with one point met as covered as one that owes
            // only that point, or one guard over a sum as many rows as the sum has cases.
            List<ObligationAssessment> settled =
                    account.made().orElseGet(List::of).stream()
                            .map(souther.compiler.query.BorderObligationPointAssessment::item)
                            .filter(Analyzer::settled).toList();
            long met = settled.stream()
                    .filter(ObligationAssessment::hasRowWitness)
                    .count();
            if (!settled.isEmpty()) {
                parts.add("boundary " + met + "/" + settled.size());
            }
        }
        Adequacy.BranchEvidence branch =
                adequacy.branches() == null ? null : adequacy.branches().get(behavior);
        // The measure was made and made in full. A count shown beside a measurement made in part
        // reads as settled, which is the one thing an editor's one line has no room to qualify.
        //
        // This surface's own decision about what to publish, over the same counts the report reads.
        // The prose can print a partial measure's numbers because it can print the word that
        // qualifies them; one line in an editor cannot, so it holds to Complete. What both take from
        // the value is how the numbers are worked out (issue #997).
        if (branch != null
                && branch.measured() instanceof Measurement.Complete<ArmSummary> whole) {
            parts.add("branch " + whole.value().covered() + "/" + whole.value().counted());
        }
        return String.join(" · ", parts);
    }

    /**
     * Whether a line came to an answer against the rows.
     *
     * <p>Hit or missed, and nothing else. A point waiting on the arms has no answer to show beside a
     * declaration, and one whose value could not be read has no answer either — a lens counting it
     * would put a number in front of an author that says a row is missing at a value nothing was able
     * to look at. The report can afford to include such a point because it writes "undecided" beside
     * the count; one number on one line has nowhere to put that word.
     *
     * <p>Nor a point nobody is owed a row at. Nothing was measured there and nothing is missing, and
     * a lens that counted it would put the model's own answer into a ratio of what the rows reach.
     */
    private static boolean settled(ObligationAssessment owed) {
        // What the readings came to together, short of nothing, which is the whole of what this
        // asks. The two states it leaves out are a point left undecided and one nobody read.
        return owed.coverage().settled();
    }

    /**
     * Where a lens is drawn: the declaration's position, as a range of no width.
     *
     * <p>An editor reads the line a lens's range starts on and nothing else of it, so a point says
     * everything a lens needs. It says nothing about what a caret is in, which is a different
     * question and is answered from the declaration a caret is written inside of.
     */
    private static Range lensAnchorRange(SourceLayouts texts, SourcePos pos) {
        Position at = editorPosition(texts, pos);
        return new Range(at, at);
    }

    /**
     * The code actions overlapping {@code requested}: the compiler's repairs for what it found here,
     * and the rows the behavior under the cursor does not cover.
     *
     * <p>Both read one compilation, taken once. They are two questions about one document at one
     * moment, and asking them of two compiles is how an offer to fix a name and an offer to write
     * rows came to be about two different readings of the same text. It also settles what the two
     * cost together: the workspace's compile is the one a diagnose keeps up to date, so a request
     * arriving between edits pays for what has already been worked out.
     */
    public List<CodeAction> codeActions(String uri, String text, Range requested,
                                        ModuleGraph graph) {
        Reading reading = readingOf(uri, text, graph.isOpen(uri));
        if (!reading.parses()) {
            return List.of();   // a semantic answer needs a clean parse
        }
        return Faults.answering(() -> {
            List<CodeAction> out = new ArrayList<>();
            Compilation compilation = compileOf(graph);
            out.addAll(rowsToWrite(uri, text, reading, requested, graph, compilation));
            out.addAll(repairs(uri, requested, compilation));
            return Collections.unmodifiableList(out);
        }, _ -> List.of());   // nothing to offer, which is an answer; the diagnose says what broke
    }

    /**
     * The compiler's repairs for {@code uri}, as actions, for the ones the request's range reaches.
     *
     * <p>Reached is compared against where the problem is marked, and never against where the edit
     * writes. The two are the same stretch for a plain misspelled name and are not for a qualified
     * one: {@code up.Amuont} is marked over the whole name and repaired after the dot, and a caret
     * on the {@code up} is on the squiggle its author is asking about. Compared against the edit,
     * the offer is missing from most of what is underlined.
     *
     * <p>The edit goes to the file the repair's own characters are in, read off the place they are
     * at. That is this file for every repair the compiler makes today, and reading it rather than
     * assuming it is what makes the offer and the edit two answers.
     */
    private List<CodeAction> repairs(String uri, Range requested, Compilation compilation) {
        List<CodeAction> out = new ArrayList<>();
        for (Compilation.RepairOffer offer : compilation.repairs(new SourceId(uri))) {
            if (!overlaps(rangeOfRegion(compilation.texts(), offer.offeredAt()), requested)) {
                continue;
            }
            Repair.AnEdit edit = offer.repair();
            // A workspace names its sources by document URI, so a source id is already the name an
            // editor opens. A place in a text this workspace has no file for is nothing an editor
            // could apply an edit to, so there is no offer to make.
            if (!(edit.target().start().quotedFrom()
                    instanceof QuotedFrom.ASourceThisCompileHolds(SourceId written))) {
                continue;
            }
            out.add(new CodeAction.Applied("Replace with '" + edit.with() + "'",
                    new CodeAction.Edit(written.value(),
                            rangeOfRegion(compilation.texts(), edit.target()), edit.with())));
        }
        return out;
    }

    /**
     * An offer to write the rows nothing covers, on the behavior the cursor is in.
     *
     * <p>The same block {@code souther examples --generate} prints, put where it goes rather than on
     * a terminal for someone to copy. The rows arrive as rows, each written {@code <?>} where its
     * answer goes: the compiler does not know what the model owes, and a row it filled in would be
     * an assertion nobody made. What that buys here is that the rows are in the document — the
     * checker goes on saying which of them are owed an answer, {@code souther fmt} runs over them,
     * and renaming a field one of them names reaches it. A block written into a file and hidden from
     * everything that would keep it starts going stale where it lands.
     *
     * <p>Inserted at the end of the document. Where rows belong is the author's choice — this
     * module's own source or an attached file — and moving a block is easier than finding out why one
     * landed somewhere surprising.
     */
    private List<CodeAction> rowsToWrite(String uri, String text, Reading reading,
                                         Range requested, ModuleGraph graph,
                                         Compilation compilation) {
        if (!measure.level().readsRows()) {
            return List.of();
        }
        // Which declaration is being asked about, asked of the document the request arrived with.
        // Ahead of the compile because it is what the rest is about: everything below answers about
        // a behavior, and there is no behavior to answer about until this says so.
        SyntaxNode root = reading.root();
        SourceLayout lines = laidOut(uri, reading);
        // The first behavior it reaches, and not the first definition. A selection is drawn over as
        // many declarations as somebody drags it over, and a `data` above the behavior is not an
        // answer about the behavior. Over more than one behavior it is the one written first: an
        // offer writes the rows of one declaration, so one of them is what it can be about.
        SyntaxNode declaration = defsReaching(root,
                lines.lines().offsetOf(requested.start().line(), requested.start().character()),
                lines.lines().offsetOf(requested.end().line(), requested.end().character())).stream()
                .filter(def -> def.kind() == SyntaxKind.BEHAVIOR_DEF)
                .findFirst().orElse(null);
        if (declaration == null) {
            return List.of();
        }
        int declaredAt = writtenFrom(declaration);
        String module = moduleOf(compilation, graph, uri);
        if (module == null) {
            return List.of();
        }
        souther.compiler.check.Prepared written =
                compilation.db().ask(new Shapes.Prepared(module)).value();
        if (written == null) {
            return List.of();
        }
        for (Hir.BehaviorDef behavior : written.behaviors()) {
            if (!isWrittenIn(behavior, uri, graph) || !declaredBy(lines, behavior, declaredAt)) {
                continue;
            }
            // Whether a generation asked about this behavior would look for anything. Asked of
            // what it would be asked for and not of the generation itself: composing a value costs
            // a decoder run for each point it settles, and an editor asks what is available here
            // every time the cursor moves.
            if (!thereAreRowsToWrite(compilation, module, behavior.name())) {
                continue;
            }
            CodeAction.Deferred offer = new CodeAction.Deferred(
                    "Add the missing example rows for `" + behavior.name() + "`", uri, module,
                    behavior.name());
            // Where the client will not come back for it, the edit is worked out now. What the
            // handshake settles is when this costs what it costs, and never whether the offer is
            // made: an action a client would never resolve has to arrive with its edit or it does
            // nothing at all.
            if (resolvesActions) {
                return List.of(offer);
            }
            CodeAction.Edit eager = resolve(offer, text, graph);
            return eager == null ? List.of() : List.of(new CodeAction.Applied(offer.title(), eager));
        }
        return List.of();
    }

    /**
     * Whether this behavior is written in this document.
     *
     * <p>The cursor is in one document, so a declaration written in another is not what it is on,
     * however the lines happen to line up. Asked in one place because it is asked twice: an offer
     * names the document it was made about, and taking it later has to find the behavior in that
     * same document — a module can be renamed onto another source between the two, and a behavior
     * of that name found somewhere else is not the one somebody was offered.
     */
    private boolean isWrittenIn(Hir.BehaviorDef behavior, String uri, ModuleGraph graph) {
        return uri.equals(documentOf(behavior.pos(), null, graph));
    }

    /**
     * Whether {@code behavior} is what the declaration written at {@code declaredAt} declares.
     *
     * <p>The two are the same declaration read by the two halves of this server, and each says where
     * it begins: a syntax node's first code token is the {@code behavior} keyword, and so is a
     * {@link Hir.BehaviorDef}'s own position. So they are joined on that and not on the name — a name
     * is canonical on one side and as spelled on the other, and a declaration written in a
     * decomposed spelling would be joined to nothing.
     */
    private static boolean declaredBy(SourceLayout lines, Hir.BehaviorDef behavior, int declaredAt) {
        SourcePos pos = behavior.pos();
        return lines.offsetOf(pos) == declaredAt;
    }

    /**
     * Whether the generation behind this offer would look for anything.
     *
     * <p>Asked of the criterion a generation is made on ({@link Adequacy.RowsOwed}) and of nothing
     * else. The block behind this offer is composed against that same criterion, so an offer made
     * on it stands beside every declaration a person taking it has rows to be handed. Answered here
     * from the findings and the lines instead, the two were separate readings of one account: this
     * one read half of it, and a behavior whose only work was the classes of its position was
     * offered nothing and had a block written for it.
     *
     * <p>One direction, and it is the one worth having. A search asked for here may compose
     * nothing — which is news about the search, and what {@link #resolve} answers with none — so
     * what this promises is that nothing worth writing goes unoffered, not that everything offered
     * can be written.
     *
     * <p>Asked of what is owed and never of what a search has composed. Whether a value has been
     * built turns on how much the build was measuring, and an offer that read it would appear at
     * one level and not at another for work that is there either way. What it costs to look for
     * one is paid by whoever takes the offer.
     */
    private static boolean thereAreRowsToWrite(Compilation compilation, String module,
                                               String behavior) {
        RowWork work = compilation.db().ask(new Adequacy.RowsOwed(module, behavior)).value();
        return work != null && !work.isEmpty();
    }

    /**
     * The rows themselves, for somebody who has taken the offer.
     *
     * <p>Worked out here rather than where the offer was made. This is what costs: the values are
     * put through the module's own decoders, and an author taking the action is asking for that
     * once, rather than on every cursor move.
     *
     * <p>The behavior is looked up in what the workspace holds now. A document is edited between an
     * offer being shown and being taken, and rows built against the older text would be written into
     * source they were not composed for.
     *
     * <p>Null where there is nothing to write. An offer to write rows has to write rows: a block
     * holding only notes is not blank, so a caller reading the text for whether there is work would
     * put a comment into somebody's source. What there is to write is the generator's answer, and it
     * is the count that is asked.
     */
    public CodeAction.Edit resolve(CodeAction.Deferred offer, String text, ModuleGraph graph) {
        if (graph == null || text == null) {
            return null;
        }
        // Which documents can join a compile, read once for this request: the compile that says
        // whether the offer still stands and the compile that composes the rows are of the same
        // workspace, and two readings of that are free to differ.
        Sorted sorted = sorted(graph);
        Compilation compilation = compileOf(graph, sorted);
        // The whole of what the offer names, and not the part of it a module happens to answer. An
        // offer is about a behavior of a module written in a document, and a document can be given
        // another module's header while a behavior of that name goes on existing somewhere else —
        // so a check that asked only whether the module still has the behavior would compose rows
        // from one source and write them into another.
        if (!offer.module().equals(moduleOf(compilation, graph, offer.uri()))) {
            return null;
        }
        souther.compiler.check.Prepared written =
                compilation.db().ask(new Shapes.Prepared(offer.module())).value();
        if (written == null || written.behaviors().stream()
                .noneMatch(each -> each.name().equals(offer.behavior())
                        && isWrittenIn(each, offer.uri(), graph))) {
            return null;   // what the offer was made about is not there any more
        }
        // Composed against a compile of its own, whose rows record where each of them went. What a
        // row is offered for includes the meetings of a body that no row makes, and finding those
        // out takes the classes having recorded it — which the workspace compile does not do,
        // because every keystroke would pay for it.
        //
        // A second compile of the same documents and not a second run inside this one. The rows of
        // a compile run once and what they recorded is settled before they do, so a block built
        // half from each would hold this compile's readings beside that one's account of the arms.
        // Everything the block is made of comes from the compile below.
        //
        // An id stands for itself here: a workspace compilation is keyed on the document URIs this
        // server was given, so what identifies a source is already what this server calls it.
        Compilation composing = composingRowsOf(sorted);
        souther.compiler.report.GeneratedRows.Block block =
                souther.compiler.report.GeneratedRows.of(composing, offer.module(),
                        offer.behavior(),
                        souther.compiler.diag.SourceRendering.namedByIdentity(
                                composing.texts()));
        if (block.rowCount() == 0) {
            return null;
        }
        // Inserted at the end of the document. Where rows belong is the author's choice — this
        // module's own source or an attached file — and moving a block is easier than finding out
        // why one landed somewhere surprising.
        Position end = new Position((int) text.lines().count(), 0);
        return new CodeAction.Edit(offer.uri(), new Range(end, end),
                System.lineSeparator() + block.text(EDITOR_LANGUAGE));
    }

    private static boolean overlaps(Range a, Range b) {
        return !before(a.end(), b.start()) && !before(b.end(), a.start());
    }

    private static boolean before(Position p, Position q) {
        return p.line() < q.line() || (p.line() == q.line() && p.character() < q.character());
    }

    /** The document's canonical formatting (see {@link Formatter}), or empty when it has a syntax
     * error — the formatter re-derives layout from a clean parse, so a broken document is left as-is. */
    public Optional<String> format(String text) {
        // A document that cannot be walked is left alone. The reason it could not is already the
        // author's to see, as a diagnostic; a failed format on top of it says nothing more.
        return Faults.answering(() -> {
            Reading reading = readingOf(text);
            return reading.parses() ? Optional.of(Formatter.format(reading.root()))
                    : Optional.empty();
        }, _ -> Optional.empty());
    }

    /**
     * Go-to-definition across the workspace: where the declaration the name under the cursor names
     * is written.
     *
     * <p>Which declaration that is, is the compiler's answer wherever it read the document, and
     * that answer is final: a name it says denotes something with no source here — a library
     * operation, a value the language gives — is sent nowhere, and so is one it read and found to
     * name nothing, such as an {@code example} target that is another module's behavior. Neither
     * is sent to whatever this workspace spells alike. The spelling answers only for a document the
     * compile could not read ({@link #resolves}).
     */
    public Optional<Location> definition(String uri, Position pos, ModuleGraph graph) {
        String text = graph.text(uri);
        if (text == null) {
            return Optional.empty();
        }
        Compilation compilation = compileOf(graph);
        if (resolves(compilation, uri)) {
            TypeSymbol type = typeUnderCursor(compilation, uri, pos);
            if (type != null) {
                return declarationOf(compilation, type, graph);
            }
            ValueName value = valueUnderCursor(compilation, uri, pos);
            return value == null ? Optional.empty()
                    : valueDeclarationOf(compilation, value, uri, graph);
        }
        Reading reading = readingOf(graph, uri);
        SourceLayout lines = laidOut(uri, reading);
        SyntaxNode root = reading.root();
        SyntaxToken ident = identAt(meaningfulTokens(root), lines, lines.lines().offsetOf(pos.line(), pos.character()));
        if (ident == null) {
            return Optional.empty();
        }
        SyntaxNode local = declaringDef(root, nameOf(ident));
        if (local != null) {
            SyntaxToken name = nameToken(local);
            return name == null ? Optional.empty() : Optional.of(new Location(uri, tokenRange(lines.lines(), name)));
        }
        String targetModule = reading.importing(nameOf(ident));
        if (targetModule == null) {
            return Optional.empty();
        }
        String targetUri = uriOfModule(compilation, graph, targetModule);
        if (targetUri == null) {
            return Optional.empty();
        }
        Reading target = readingOf(graph, targetUri);
        SyntaxNode def = declaringDef(target.root(), nameOf(ident));
        if (def == null) {
            return Optional.empty();
        }
        SyntaxToken name = nameToken(def);
        return name == null ? Optional.empty()
                : Optional.of(new Location(targetUri, tokenRange(target.lines(), name)));
    }

    /**
     * Find-references across the workspace: every use of the name the cursor is on, in the module
     * that declares it and in every module that names it. Namespaces are respected — a type mention
     * and a value of the same spelling are different names — and so is scope: a local is the binding
     * it is, so the uses of one body's {@code x} are not another's. The declaration itself is
     * included only when {@code includeDeclaration} is set, and a behavior has two of them.
     *
     * <p>Which name the cursor is on, and where else it is written, is the compiler's answer wherever
     * it has one, as it is for {@link #definition}: a local is the binding it is, which no scan of
     * spellings can see. The spelling answers only where the compiler is silent.
     */
    public List<Location> references(String uri, Position pos, ModuleGraph graph, boolean includeDeclaration) {
        References found = referencesOf(uri, pos, graph);
        return includeDeclaration ? found.withDeclarations() : found.withoutDeclarations();
    }

    /**
     * The two answers {@link #references} gives, from one walk: with the declarations and without.
     *
     * <p>One walk because a highlight asks for both, and the uses are the same in each — what tells
     * them apart is only whether the lines that declare the name are among them.
     */
    private record References(List<Location> withDeclarations, List<Location> withoutDeclarations) {

        static References none() {
            return new References(List.of(), List.of());
        }

        /** The declarations followed by the uses, and the uses alone. */
        static References of(List<Location> declarations, List<Location> uses) {
            List<Location> both = new ArrayList<>(declarations);
            both.addAll(uses);
            return new References(both, uses);
        }

        /** These and then {@code more}, each answer beside its own kind. */
        References and(References more) {
            List<Location> both = new ArrayList<>(withDeclarations);
            both.addAll(more.withDeclarations());
            List<Location> uses = new ArrayList<>(withoutDeclarations);
            uses.addAll(more.withoutDeclarations());
            return new References(both, uses);
        }
    }

    /**
     * A module's declaration by where it is and what it is called: the module that declares it,
     * and the name it is declared under — what says whether a rename can reach it, and what a list
     * in a document the compile could not read names it by.
     */
    private record Spelled(String module, String name) {

        /** What the compiler identified, as such a list names it; null where the compiler
         *  identified nothing a module declares — a local is bound in a body the compile read, and
         *  what the library or the language gives is declared in no document. */
        static Spelled of(TypeSymbol type, ValueName value) {
            if (type instanceof TypeSymbol.AtModule at) {
                return new Spelled(at.module(), at.name());
            }
            return value instanceof ValueName.OfAModule declared
                    ? new Spelled(declared.module(), declared.name()) : null;
        }
    }

    /**
     * Where the name under the cursor is declared and used.
     *
     * <p>What the name is comes first and apart from where it is written ({@link #certainlyAt}).
     * Where it is told for certain, the places are the compiler's answer about that identity. Where
     * it is not — the cursor is in a document the compile could not read, on something no list
     * pins down — the spelling is matched, which is a guess an author can read through and nothing
     * here writes back to a source.
     */
    private References referencesOf(String uri, Position pos, ModuleGraph graph) {
        String text = graph.text(uri);
        if (text == null) {
            return References.none();
        }
        Compilation compilation = compileOf(graph);
        Identified named = certainlyAt(compilation, uri, pos, graph);
        if (named.type() != null) {
            List<Location> declarations = new ArrayList<>();
            declarationOf(compilation, named.type(), graph).ifPresent(declarations::add);
            return References.of(declarations, usesOf(compilation, named.type(), graph));
        }
        if (named.value() != null) {
            References answered = References.of(
                    valueDeclarationsOf(compilation, named.value(), uri, graph),
                    valueUsesOf(compilation, named.value(), graph));
            return named.value() instanceof ValueName.Behavior behavior
                    ? answered.and(injectionsOf(compilation, behavior, graph)) : answered;
        }
        return resolves(compilation, uri) ? References.none()
                : bySpelling(uri, text, pos, graph, compilation);
    }

    /** What the cursor is on, as the compiler answers it: a type, or a value, or neither. */
    private record Identified(TypeSymbol type, ValueName value) {

        static final Identified NOTHING = new Identified(null, null);
    }

    /**
     * What the name under the cursor is, where that can be told for certain.
     *
     * <p>In a document the compile read, it is the compiler's answer. In one it could not read, it
     * is told only on an import list entry, which writes both the module and the name: what that
     * module hands over under the name, by the rule a claim on a line the compile read is settled
     * by ({@link Names.HandedOver}) — so a name it declares and does not expose is nothing here as
     * well. Anywhere else in such a document a spelling could be a field, a binding or anything
     * else spelled alike, and nothing is told.
     */
    private Identified certainlyAt(Compilation compilation, String uri, Position pos,
                                   ModuleGraph graph) {
        if (resolves(compilation, uri)) {
            return identifiedAt(compilation, uri, pos);
        }
        Reading reading = readingOf(graph, uri);
        SourceLayout lines = laidOut(uri, reading);
        SyntaxToken ident = identAt(meaningfulTokens(reading.root()), lines,
                lines.lines().offsetOf(pos.line(), pos.character()));
        SyntaxNode list = ident == null ? null : ident.parent();
        SyntaxNode line = (list == null || list.kind() != SyntaxKind.NAME_LIST) ? null
                : list.parent();
        SyntaxNode module = (line == null || line.kind() != SyntaxKind.IMPORT_DECL) ? null
                : line.child(SyntaxKind.QUALIFIED_NAME).orElse(null);
        if (module == null) {
            return Identified.NOTHING;
        }
        Scoping.Brought brought = compilation.db()
                .ask(new Names.HandedOver(dottedName(module), nameOf(ident))).value();
        return switch (brought) {
            case null -> Identified.NOTHING;
            case Scoping.Brought.ADeclaration(TypeSymbol type) -> new Identified(type, null);
            case Scoping.Brought.ABehavior(ValueName.Behavior behavior) ->
                    new Identified(null, behavior);
            case Scoping.Brought.AHelper helper -> new Identified(null, helper.named());
            case Scoping.Brought.ALibraryOperation(ValueName.Stdlib operation) ->
                    new Identified(null, operation);
        };
    }

    /**
     * What the name under the cursor is, for a question about every place it is named.
     *
     * <p>A parameter through which a {@code let} takes a behavior it depends on is that behavior
     * here. It is spelled as the behavior is and must go on being so, so a rename from it is a
     * rename of the behavior, and a rename of the behavior rewrites it with the rest.
     */
    private Identified identifiedAt(Compilation compilation, String uri, Position pos) {
        TypeSymbol type = typeUnderCursor(compilation, uri, pos);
        if (type != null) {
            return new Identified(type, null);
        }
        ValueName value = valueUnderCursor(compilation, uri, pos);
        String module = compilation.moduleOf(new SourceId(uri));
        if (value instanceof ValueName.Local local && module != null) {
            Map<ValueName.Local, ValueName.Behavior> injections =
                    compilation.db().ask(new Names.Injections(module)).value();
            ValueName.Behavior injected = injections == null ? null : injections.get(local);
            if (injected != null) {
                return new Identified(null, injected);
            }
        }
        return new Identified(null, value);
    }

    /** Every parameter that injects {@code behavior}, where it is bound and where it is used. */
    private References injectionsOf(Compilation compilation, ValueName.Behavior behavior,
                                    ModuleGraph graph) {
        References found = References.none();
        for (String module : compilation.modules()) {
            abandonment.stopIfAsked();
            Map<ValueName.Local, ValueName.Behavior> injections =
                    compilation.db().ask(new Names.Injections(module)).value();
            if (injections == null) {
                continue;
            }
            String moduleUri = uriOf(compilation.sourceIdOf(module));
            for (Map.Entry<ValueName.Local, ValueName.Behavior> each : injections.entrySet()) {
                if (each.getValue().equals(behavior)) {
                    found = found.and(References.of(
                            valueDeclarationsOf(compilation, each.getKey(), moduleUri, graph),
                            valueUsesOf(compilation, each.getKey(), graph)));
                }
            }
        }
        return found;
    }

    /** Whether the module declaring {@code spelled} is one whose source this workspace holds. */
    private boolean declaredInTheWorkspace(Compilation compilation, ModuleGraph graph,
                                           Spelled spelled) {
        SourceId source = compilation.sourceIdOf(spelled.module());
        return source != null && graph.text(uriOf(source)) != null;
    }

    /** The documents the compile did not read, which only a spelling can answer about. */
    private List<String> unread(Compilation compilation, ModuleGraph graph) {
        List<String> out = new ArrayList<>();
        for (String u : graph.uris()) {
            if (!resolves(compilation, u)) {
                out.add(u);
            }
        }
        return out;
    }

    /** The name under the cursor matched by its spelling, in every file that declares or imports
     *  it — what answers where the compile has nothing to say. */
    private References bySpelling(String uri, String text, Position pos, ModuleGraph graph,
                                  Compilation compilation) {
        Reading reading = readingOf(uri, text, graph.isOpen(uri));
        SyntaxNode root = reading.root();
        SourceLayout lines = laidOut(uri, reading);
        SyntaxToken ident = identAt(meaningfulTokens(root), lines, lines.lines().offsetOf(pos.line(), pos.character()));
        if (ident == null) {
            return References.none();
        }
        String name = nameOf(ident);
        String definingModule = declaringDef(root, name) != null
                ? moduleOf(compilation, graph, uri) : reading.importing(name);
        if (definingModule == null) {
            return References.none();
        }
        String definingUri = uriOfModule(compilation, graph, definingModule);
        if (definingUri == null) {
            return References.none();
        }
        boolean isType = isTypeDef(declaringDef(readingOf(graph, definingUri).root(), name));

        List<Location> all = new ArrayList<>();
        List<Location> uses = new ArrayList<>();
        for (String u : graph.uris()) {
            abandonment.stopIfAsked();
            Reading other = readingOf(graph, u);
            boolean owns = definingModule.equals(moduleOf(compilation, graph, u));
            if (!owns && !definingModule.equals(other.importing(name))) {
                continue;   // this file neither defines nor imports the symbol
            }
            collectReferences(other.root(), name, isType, u, other.lines(), owns, all, uses);
        }
        return new References(all, uses);
    }

    /**
     * The edits for renaming the name under the cursor to {@code newName}, grouped by document uri:
     * every reference to it plus every line that declares it. Empty when the cursor is not on a
     * name.
     *
     * <p>A local is renameable, from its binding as much as from a use of it — the same reach
     * find-references has, for the same reason.
     *
     * <p>Each edit says what to write as well as where, because those differ. A record pattern's
     * {@code { right }} names the field it reads and binds the value under that same spelling, and
     * once the two are no longer spelled alike the field has to be named: what goes there is
     * {@code right = r}. Answering with places alone left the caller to write one name over all of
     * them, which is right everywhere else and silently produced a module reading a field that does
     * not exist here.
     */
    public Map<String, List<TextEdit>> renameEdits(String uri, Position pos, ModuleGraph graph,
                                                   String newName) {
        Map<String, List<TextEdit>> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<Range>> e : renameRanges(uri, pos, graph).entrySet()) {
            List<TextEdit> edits = new ArrayList<>();
            Reading reading = readingOf(graph, e.getKey());
            SourceLayout lines = laidOut(e.getKey(), reading);
            List<SyntaxToken> tokens = meaningfulTokens(reading.root());
            for (Range range : e.getValue()) {
                String field = fieldTakenAsName(tokens, lines,
                        lines.lines().offsetOf(range.start().line(), range.start().character()));
                edits.add(new TextEdit(range,
                        field == null ? newName : field + " = " + newName));
            }
            out.put(e.getKey(), edits);
        }
        return out;
    }

    /**
     * The field a binding takes its name from, or null where the binding is written as a name of
     * its own.
     *
     * <p>Which characters are there is the syntax tree's question, being what knows about
     * characters, and this is the one place where what a rename writes is not the name it was given.
     */
    private String fieldTakenAsName(List<SyntaxToken> tokens, SourceLayout lines, int offset) {
        SyntaxToken token = identAt(tokens, lines, offset);
        SyntaxNode parent = token == null ? null : token.parent();
        if (parent == null || token.start() != offset) {
            return null;
        }
        if (parent.kind() == SyntaxKind.PATTERN_FIELD) {
            // `{ f }` writes one name for both jobs; `{ f = x }` writes the binding's own
            return onlyIdent(parent) ? token.text() : null;
        }
        if (parent.kind() == SyntaxKind.MATCH_CASE) {
            // an arm's fields are the case's own tokens: `Flat { f }` against `Flat { f = x }`
            return standsAlone(parent, token) ? token.text() : null;
        }
        return null;
    }

    /** Whether {@code node} holds one identifier and no other. */
    private boolean onlyIdent(SyntaxNode node) {
        int found = 0;
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxToken t && t.kind() == SyntaxKind.IDENT) {
                found++;
            }
        }
        return found == 1;
    }

    /** Whether {@code token} is a field written with nothing beside it — the previous and next
     * tokens that are not trivia open or separate the list rather than assign to it. */
    private boolean standsAlone(SyntaxNode node, SyntaxToken token) {
        SyntaxToken before = null;
        boolean past = false;
        for (SyntaxElement e : node.children()) {
            if (!(e instanceof SyntaxToken t) || t.isTrivia()) {
                continue;
            }
            if (past) {
                return (t.kind() == SyntaxKind.COMMA || t.kind() == SyntaxKind.RBRACE)
                        && before != null
                        && (before.kind() == SyntaxKind.LBRACE || before.kind() == SyntaxKind.COMMA);
            }
            if (t == token) {
                past = true;
                continue;
            }
            before = t;
        }
        return false;
    }

    /**
     * Where renaming touches, before what to write there is decided.
     *
     * <p>Only what a document of this workspace declares is renamed: a local, or a type, helper or
     * behavior of a module whose source the workspace holds. What is declared anywhere else — by
     * the library or by the language — is named here and declared where
     * no edit reaches, so rewriting where it is named would rename nothing and break every place
     * that named it. Which kind of name it is does not say this; where it is declared does.
     *
     * <p>A rename writes to sources, so it touches only places it can tell are the name: the
     * places the compiler answers for the identity {@link #certainlyAt} tells, and in a document
     * the compile could not read, the list entries that write the declaring module and the name.
     * A spelling elsewhere in such a document may be a field or a binding spelled alike, and
     * rewriting it would change what that program says. Where the name cannot be told for
     * certain, nothing is renamed.
     */
    private Map<String, List<Range>> renameRanges(String uri, Position pos, ModuleGraph graph) {
        Compilation compilation = compileOf(graph);
        Identified named = certainlyAt(compilation, uri, pos, graph);
        TypeSymbol type = named.type();
        ValueName value = named.value();
        Map<String, List<Range>> byUri = new LinkedHashMap<>();
        Spelled spelled = Spelled.of(type, value);
        if (!(value instanceof ValueName.Local)
                && (spelled == null || !declaredInTheWorkspace(compilation, graph, spelled))) {
            return byUri;
        }
        for (Location loc : references(uri, pos, graph, true)) {
            byUri.computeIfAbsent(loc.uri(), k -> new ArrayList<>()).add(loc.range());
        }
        // references() leaves out a name in an `exposing` or `import` list: a list names a
        // declaration without using it. Rename must still rewrite those, or the module stops
        // exposing — and importers stop importing — what was renamed.
        //
        // Where the compile read the document, which entries those are is its answer, asked of the
        // same identity the references were: a list entry is answered with the declaration it
        // names as a use is, so renaming from a qualified use, a list or the declaration reaches
        // one set. Where it could not, they are the entries of a list about the declaring module.
        if (spelled != null) {
            addExposingAndImportSites(compilation, spelled.name(), spelled.module(),
                    unread(compilation, graph), graph, byUri);
        }
        SourceLayouts texts = textsOf(graph);
        for (String module : compilation.modules()) {
            abandonment.stopIfAsked();
            String moduleUri = uriOf(compilation.sourceIdOf(module));
            Names.Listed listed = compilation.db().ask(new Names.Listings(module)).value();
            if (listed == null || !resolves(compilation, moduleUri)) {
                continue;   // its lists are among the unread ones above
            }
            List<WrittenName> naming = new ArrayList<>();
            for (Resolve.TypeUse each : listed.types()) {
                if (each.denotes().equals(type)) {
                    naming.add(each.written());
                }
            }
            for (Resolve.ValueUse each : listed.values()) {
                if (each.denotes().equals(value)) {
                    naming.add(each.written());
                }
            }
            for (WrittenName entry : naming) {
                String at = documentOf(entry.pos(), moduleUri, graph);
                if (at != null) {
                    byUri.computeIfAbsent(at, k -> new ArrayList<>())
                            .add(writtenRange(texts, entry));
                }
            }
        }
        return byUri;
    }

    /** What the cursor is on in the value namespace, as the compiler answers it, or null when
     * nothing there is a name in it. */
    private ValueName valueUnderCursor(Compilation compilation, String uri, Position pos) {
        SourcePos at = cursor(compilation, uri, pos);
        return at == null ? null : compilation.db().ask(new Names.ValueAt(at)).value();
    }

    /**
     * Where what a name denotes as a value is written, as the compiler answers it: the binding that
     * introduced a local, the {@code let} or {@code behavior} that declares it, or — for a type
     * written as a value — the type's declaration.
     *
     * <p>A local is in reach because resolution says which binding a use belongs to; one spelling
     * may be bound in several bodies, and the spelling cannot say.
     */
    private Optional<Location> valueDeclarationOf(Compilation compilation, ValueName target,
                                                  String uri, ModuleGraph graph) {
        if (target instanceof ValueName.OfType(String _, TypeSymbol type)) {
            return declarationOf(compilation, type, graph);
        }
        WrittenName at = compilation.db().ask(new Names.ValueDeclaredAt(target)).value();
        return nameAt(at, declaringFile(compilation, target, uri), graph);
    }

    /**
     * Every place the value's own name is written as a declaration.
     *
     * <p>More than one where a behavior is what it names: the {@code behavior} line and the
     * {@code let} line both write it. Renaming from a use has to reach both, or the module goes on
     * naming something that is no longer there — and matching the spelling, which is what answered
     * this before, saw both because it saw every line the name was on.
     */
    private List<Location> valueDeclarationsOf(Compilation compilation, ValueName target,
                                               String uri, ModuleGraph graph) {
        List<WrittenName> written =
                compilation.db().ask(new Names.ValueDeclarationsOf(target)).value();
        if (written == null) {
            return List.of();
        }
        List<Location> out = new ArrayList<>();
        for (WrittenName at : written) {
            nameAt(at, declaringFile(compilation, target, uri), graph).ifPresent(out::add);
        }
        return Collections.unmodifiableList(out);
    }

    /** The file a value's declaration is in where its position does not name one. */
    private String declaringFile(Compilation compilation, ValueName target, String uri) {
        return switch (target) {
            case ValueName.Local _ -> uri;   // bound in the body the cursor is in
            case ValueName.Helper h -> uriOf(compilation.sourceIdOf(h.module()));
            case ValueName.Behavior b -> uriOf(compilation.sourceIdOf(b.module()));
            case ValueName.Stdlib _, ValueName.OfType _, ValueName.Builtin _ -> null;
        };
    }

    /**
     * The name an identifier token spells.
     *
     * <p>The one door from a token to a name in the paths that read the tree of characters rather
     * than the compiler's answer — an import list entry, a file the compile could not read.
     * Canonically equivalent spellings are one name, and a token is characters, so every one of
     * those paths turns a token into a name exactly here.
     *
     * <p>Canonicalizing at the comparison instead — which is where it was — leaves whichever side
     * came from a cursor raw, so a cursor on a decomposed spelling found no declaration and a
     * cursor on a composed one found it. Which spelling the author's cursor happened to be on is
     * not a thing an editor may answer differently.
     */
    private static String nameOf(SyntaxToken token) {
        return token == null ? null : CanonicalNames.name(token.text());
    }

    /** Whether an identifier token spells {@code name}, which is canonical. */
    private static boolean spells(SyntaxToken token, String name) {
        return token != null && name.equals(nameOf(token));
    }

    /**
     * Whether the compile read this document and answered about the names in it.
     *
     * <p>Where it did, what it says a name denotes is the answer, and nothing a spelling matches is
     * put in its place. Where it could not — a file with a syntax error is held out of the module
     * set, and a module whose names would not resolve has no answers to give — matching the
     * spelling is all there is, and it goes on being what an author gets while a file is
     * half-typed.
     */
    private boolean resolves(Compilation compilation, String uri) {
        String module = compilation.moduleOf(new SourceId(uri));
        return module != null && compilation.db().ask(new Names.Facts(module)).present();
    }

    /** Where a type is declared, as the compiler answers it. */
    private Optional<Location> declarationOf(Compilation compilation, TypeSymbol target,
                                             ModuleGraph graph) {
        // Nothing the language gives is written in a source anyone can be sent to: there is no
        // `.sou` that declares `Int`, and the library's own are not this project's.
        if (!(target instanceof TypeSymbol.AtModule declared)) {
            return Optional.empty();
        }
        // Which module, which name and where it was written is the compiler's answer — the part a
        // spelling match gets wrong.
        WrittenName at = compilation.db().ask(new Names.DeclaredAt(declared)).value();
        return nameAt(at, uriOf(compilation.sourceIdOf(declared.module())), graph);
    }

    /**
     * Every place {@code target} is used, as the compiler answers it. A name resolves to one
     * declaration wherever it is written, so a module that declares its own type of the same
     * spelling is not swept up, and a qualified reference to another module's is.
     */
    private List<Location> usesOf(Compilation compilation, TypeSymbol target, ModuleGraph graph) {
        List<Location> out = new ArrayList<>();
        SourceLayouts texts = textsOf(graph);
        for (String module : compilation.modules()) {
            abandonment.stopIfAsked();
            String moduleUri = uriOf(compilation.sourceIdOf(module));
            for (Resolve.TypeUse use
                    : compilation.db().ask(new Names.UsesOf(module, target)).value()) {
                String at = documentOf(use.pos(), moduleUri, graph);
                if (at != null) {
                    out.add(new Location(at, writtenRange(texts, use.written())));
                }
            }
        }
        return out;
    }

    /**
     * Every place the value {@code target} is used, as the compiler answers it.
     *
     * <p>{@link #usesOf} for the value namespace, and the reason a local can be asked about at all:
     * a use denotes a binding, so the uses of one body's {@code x} are not another's. Matching the
     * spelling could only ever answer about top-level names, and answered about the wrong one where
     * two modules spelled a name alike.
     */
    private List<Location> valueUsesOf(Compilation compilation, ValueName target,
                                       ModuleGraph graph) {
        List<Location> out = new ArrayList<>();
        SourceLayouts texts = textsOf(graph);
        // A local is used in the body that binds it and nowhere else, so its own module is the only
        // one asked.
        Collection<String> modules = target instanceof ValueName.Local local
                ? List.of(local.id().owner().module()) : compilation.modules();
        for (String module : modules) {
            abandonment.stopIfAsked();
            String moduleUri = uriOf(compilation.sourceIdOf(module));
            for (Resolve.ValueUse use
                    : compilation.db().ask(new Names.ValueUsesOf(module, target)).value()) {
                String at = documentOf(use.pos(), moduleUri, graph);
                if (at != null) {
                    out.add(new Location(at, writtenRange(texts, use.written())));
                }
            }
        }
        return out;
    }

    /** Adds, among {@code uris}, the {@code exposing ( name )} occurrence in the module that defines
     * {@code name}, and each {@code import <definingModule> ( name )} occurrence in the modules that
     * import it — the binding sites find-references skips but rename must carry along — matched by
     * spelling. */
    private void addExposingAndImportSites(Compilation compilation, String name,
                                           String definingModule, Collection<String> uris,
                                           ModuleGraph graph, Map<String, List<Range>> byUri) {
        for (String u : uris) {
            abandonment.stopIfAsked();
            Reading reading = readingOf(graph, u);
            SyntaxNode root = reading.root();
            LineIndex lines = reading.lines();
            boolean owns = definingModule.equals(moduleOf(compilation, graph, u));
            for (SyntaxNode top : root.childNodes()) {
                if (top.kind() == SyntaxKind.MODULE_HEADER && owns) {
                    top.child(SyntaxKind.EXPOSING_CLAUSE).ifPresent(clause -> {
                        for (SyntaxNode entry : clause.childNodes()) {
                            if (entry.kind() != SyntaxKind.EXPOSED_ENTRY) {
                                continue;
                            }
                            entry.child(SyntaxKind.QUALIFIED_NAME).ifPresent(qn -> {
                                SyntaxToken tok = nameToken(qn);
                                if (spells(tok, name)) {
                                    byUri.computeIfAbsent(u, k -> new ArrayList<>()).add(tokenRange(lines, tok));
                                }
                            });
                        }
                    });
                } else if (top.kind() == SyntaxKind.IMPORT_DECL) {
                    SyntaxNode module = top.child(SyntaxKind.QUALIFIED_NAME).orElse(null);
                    if (module != null && definingModule.equals(dottedName(module))) {
                        top.child(SyntaxKind.NAME_LIST).ifPresent(list -> {
                            for (SyntaxElement e : list.children()) {
                                if (e instanceof SyntaxToken tok && tok.kind() == SyntaxKind.IDENT
                                        && spells(tok, name)) {
                                    byUri.computeIfAbsent(u, k -> new ArrayList<>()).add(tokenRange(lines, tok));
                                }
                            }
                        });
                    }
                }
            }
        }
    }

    /** The dotted spelling of a {@code QUALIFIED_NAME} node (its identifier tokens joined by {@code .}). */
    private static String dottedName(SyntaxNode qualifiedName) {
        StringBuilder sb = new StringBuilder();
        for (SyntaxElement e : qualifiedName.children()) {
            if (e instanceof SyntaxToken t && t.kind() == SyntaxKind.IDENT) {
                if (sb.length() > 0) {
                    sb.append('.');
                }
                sb.append(nameOf(t));
            }
        }
        return sb.toString();
    }

    /**
     * Completion candidates at the cursor, nearest scope first: the params and {@code let} bindings
     * of the definition the cursor sits in, the top-level names this document declares, the names
     * that reach it from elsewhere, and the language keywords. One item per label, the nearest
     * winning — which is what shadowing means, a binding in force being what its spelling denotes
     * however many imports also spell it.
     *
     * <p>The first two are read off this document's syntax tree every time, so a definition being
     * written now is offered before it compiles. The third is the compiler's answer about the module
     * this document belongs to, kept while the compiler cannot answer (see
     * {@link NamesFromElsewhere}) — a document that does not parse is held out of the compile, and
     * that is the document being typed in.
     *
     * <p>This is name completion. Every reachable name is offered wherever the cursor is, because
     * nothing here reads what the position denotes or what type is expected at it. One item per label
     * follows from that: which namespace a position is in is not being read, so two entities of one
     * spelling cannot be told apart by anything but the label, and the nearest is offered. That is a
     * limit of this list, not a property of the language.
     */
    public List<CompletionItem> completions(String uri, Position pos, ModuleGraph graph) {
        String text = graph.text(uri);
        if (text == null) {
            return List.of();
        }
        List<CompletionItem> members = membersAt(uri, text, pos, graph);
        if (members != null) {
            return members;
        }
        Reading reading = readingOf(graph, uri);
        SyntaxNode root = reading.root();
        Compilation compilation = compileOf(graph);
        String module = moduleOf(compilation, graph, uri);
        List<CompletionItem> declared = declaredIn(root, module);
        // Whether this document is an attached file, read off its own text rather than off the
        // compile: what is offered while a document will not parse is the point of keeping the last
        // answer, and a document held out of the compile still says which of the two it is on its
        // first line.
        boolean writesRows = root.child(SyntaxKind.EXAMPLES_FILE_HEADER).isPresent();
        List<CompletionItem> fromElsewhere =
                elsewhere.of(compilation, uri, module, labelsOf(declared), writesRows);

        LinkedHashMap<String, CompletionItem> byLabel = new LinkedHashMap<>();
        int cursor = reading.lines().offsetOf(pos.line(), pos.character());
        SyntaxNode enclosing = enclosingDef(root, cursor);
        if (enclosing != null) {
            collectLocalBindings(enclosing, cursor, byLabel);
        }
        for (CompletionItem item : declared) {
            byLabel.putIfAbsent(item.label(), item);
        }
        for (CompletionItem item : fromElsewhere) {
            byLabel.putIfAbsent(item.label(), item);
        }
        // Ahead of the keywords, so where a declaration may be written the offer is the declaration
        // rather than the word it starts with. Inside a definition none of these are offered and the
        // word stands, which is what a `let` binding in a block is written with.
        for (CompletionItem item : declarationsToWrite(uri, root, cursor, compilation, module)) {
            byLabel.putIfAbsent(item.label(), item);
        }
        for (String keyword : CstLexer.keywords()) {
            byLabel.putIfAbsent(keyword, new CompletionItem(keyword, CompletionItem.KEYWORD, null));
        }
        return Collections.unmodifiableList(new ArrayList<>(byLabel.values()));
    }

    /**
     * What the call the cursor is inside declares it takes, and which of those is being written.
     *
     * <p>Empty where the cursor is in no call, or in one whose callee is not a behavior — a helper
     * and a local holding a function have nothing declared on a {@code behavior} line to show.
     *
     * <p>The two halves come from different places on purpose. What the declaration says is read at
     * the callee's name, which is written before the brackets and so before anything a probe put in.
     * Which argument is being written is counted in the source the author left, so a bracket
     * supplied to make the line parse is not one of the commas.
     *
     * <p>Empty where the author is writing an argument the declaration has no parameter for. There
     * is no way to say "none of them" among parameters that exist: the protocol reads an active
     * parameter outside the list as none given and marks the first, so a fourth argument to a
     * behavior taking three would be answered by pointing at the first — which is not what a reader
     * is writing, and is a worse answer than not writing the signature out.
     *
     * <p>A behavior that takes nothing is not that case. It has nothing to mark and the protocol
     * asks for no mark, so its signature is written out like any other — and seeing that it takes
     * nothing is most of what a reader who has just opened its brackets wants.
     */
    public Optional<SignatureHelp> signatureHelp(String uri, Position pos, ModuleGraph graph) {
        String text = graph.text(uri);
        if (text == null) {
            return Optional.empty();
        }
        Reading buffer = readingOf(graph, uri);
        int cursor = buffer.lines().offsetOf(pos.line(), pos.character());
        Sorted sorted = sorted(graph);
        Map<String, String> rest = new LinkedHashMap<>(sorted.joining());
        rest.remove(uri);
        // The buffer as it stands where it parses, and finished off where it does not: a call is
        // asked about while its closing bracket is not typed, which is most of the time.
        SemanticProbe.Reading reading =
                probe.of(rest, sorted.broken(), uri, text, buffer.parses(),
                        cursor, writtenOn, abandonment);
        Compilation compilation = reading == null ? compileOf(graph) : reading.compilation();
        String module = moduleOf(compilation, graph, uri);
        if (module == null) {
            return Optional.empty();
        }
        SyntaxNode call = enclosingCall(reading == null ? buffer.root() : reading.root(), cursor);
        SyntaxNode applies = call == null ? null : calleeOf(call);
        SyntaxToken callee = applies == null ? null : firstIdent(applies);
        if (callee == null) {
            return Optional.empty();
        }
        // The reading's own layout where there is one, because that is what its answers are placed
        // against; the buffer's where the line parses and no probe was needed.
        SourceLayout lines = reading == null ? laidOut(uri, buffer) : reading.laidOut();
        Optional<SemanticSnapshot> snapshot = SemanticSnapshot.of(compilation.db(), module);
        int argument = argumentAt(call, cursor);
        return snapshot.flatMap(reads -> reads.calledAt(lines.at(callee)))
                .filter(called -> reading == null || reading.mayBeRead(called.writtenAt()))
                .filter(called -> called.takes().isEmpty() || argument < called.takes().size())
                .map(called -> shown(called, snapshot.orElseThrow(), argument));
    }

    /**
     * The declaration written out, as a reader reads a signature.
     *
     * <p>A parameter whose type this module has no name for is shown by its name alone. What is
     * being told is which parameter is being written, and the name says that; a spelling worked out
     * some other way would say something else as well, and be wrong.
     */
    private static SignatureHelp shown(CalledBehavior called, SemanticSnapshot snapshot,
                                       int argument) {
        List<String> parameters = new ArrayList<>();
        for (CalledBehavior.Takes takes : called.takes()) {
            parameters.add(snapshot.spellingOf(takes.type().type())
                    .map(spelling -> takes.name() + ": " + spelling)
                    .orElse(takes.name()));
        }
        return new SignatureHelp(called.name() + "(" + String.join(", ", parameters) + ")",
                parameters,
                parameters.isEmpty() ? java.util.OptionalInt.empty()
                        : java.util.OptionalInt.of(argument));
    }

    /**
     * The innermost application the cursor is inside, or null where it is in none.
     *
     * <p>See {@link #calleeOf} for what a call applies.
     *
     * <p>Inside its brackets and not up to the end of it: a cursor that has just closed a call is
     * past that call and writing what holds it, and showing the one it closed would answer about the
     * argument it has finished rather than the one it is on.
     */
    private static SyntaxNode enclosingCall(SyntaxNode root, int cursor) {
        SyntaxNode innermost = null;
        for (SyntaxNode node : callsIn(root)) {
            if (node.start() <= cursor && cursor < node.end()
                    && (innermost == null || node.start() >= innermost.start())) {
                innermost = node;
            }
        }
        return innermost;
    }

    /**
     * What {@code call} applies: whatever stands in front of the argument list.
     *
     * <p>A place in it is all that is taken from here. How far the name written there runs is the
     * census's to say — a behavior reached through a module is written {@code m.submit} and is one
     * occurrence over the whole run, and a syntax node runs over the trivia in front of it, so
     * neither end of this node is where anything was written.
     */
    private static SyntaxNode calleeOf(SyntaxNode call) {
        for (SyntaxElement each : call.children()) {
            if (each instanceof SyntaxNode node && node.kind() != SyntaxKind.ARG_LIST) {
                return node;
            }
        }
        return null;
    }

    private static List<SyntaxNode> callsIn(SyntaxNode node) {
        List<SyntaxNode> out = new ArrayList<>();
        if (node.kind() == SyntaxKind.APPLY_EXPR) {
            out.add(node);
        }
        for (SyntaxNode child : node.childNodes()) {
            out.addAll(callsIn(child));
        }
        return out;
    }

    /**
     * Which argument of {@code call} the cursor is writing.
     *
     * <p>The commas the argument list itself holds, and no others. The parser writes an argument
     * list as its brackets, its arguments and the commas between them, so a comma inside a nested
     * call, a tuple or a construction is that one's and is not a child here — counted in the
     * characters instead, it would have to be told from those by brackets, and a bracket in a string
     * literal would tell it wrong.
     */
    private static int argumentAt(SyntaxNode call, int cursor) {
        SyntaxNode arguments = call.child(SyntaxKind.ARG_LIST).orElse(null);
        if (arguments == null) {
            return 0;
        }
        int written = 0;
        for (SyntaxElement each : arguments.children()) {
            if (each instanceof SyntaxToken token && token.kind() == SyntaxKind.COMMA
                    && token.start() < cursor) {
                written++;
            }
        }
        return written;
    }

    /**
     * Every declaration in the workspace whose name holds {@code query}, wherever it is written.
     *
     * <p>The projection {@code documentSymbol} answers with, put to every document instead of one.
     * What a file declares is read off its own syntax, so a file that will not compile is searched
     * like any other — and the name an author is looking for is often in the file they are in the
     * middle of.
     *
     * <p>The fields inside a declaration are left out. What this is for is reaching a declaration,
     * and a field is reached by opening the one it belongs to; a workspace of records would answer
     * mostly with {@code name} and {@code id}.
     *
     * <p>An empty query names everything, which is what the protocol says it means: a client sending
     * one is asking for the workspace's declarations to choose from.
     */
    public List<WorkspaceSymbol> workspaceSymbols(String query, ModuleGraph graph) {
        List<WorkspaceSymbol> found = new ArrayList<>();
        for (String uri : graph.uris()) {
            abandonment.stopIfAsked();
            if (graph.text(uri) == null) {
                continue;
            }
            // The outline each reading kept, so a file the editor has closed is answered for
            // without being read again.
            for (DocumentSymbol symbol : readingOf(graph, uri).symbols()) {
                if (holds(symbol.name(), query)) {
                    found.add(new WorkspaceSymbol(symbol.name(), symbol.kind(),
                            new Location(uri, symbol.selectionRange())));
                }
            }
        }
        return List.copyOf(found);
    }

    /** Whether {@code name} is one {@code query} is looking for, ignoring case — an author typing a
     *  name to jump to types it the way it comes to hand. */
    private static boolean holds(String name, String query) {
        return query == null || query.isEmpty()
                || name.toLowerCase(java.util.Locale.ROOT)
                        .contains(query.toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Every place in this document that means what the cursor is on.
     *
     * <p>The references answer, kept to one document. It is asked the same way and answers about the
     * same thing — what a name resolves to, and not what spells the same. Two locals of one spelling
     * are two names and are highlighted apart, which is the whole of why this is not a search for
     * the characters.
     *
     * <p>Which of them binds the name is the difference between asking for the declaration and not,
     * so it is that difference: a place in both is where the name is bound, and a place only in the
     * wider answer is where it is read.
     */
    public List<DocumentHighlight> documentHighlights(String uri, Position pos, ModuleGraph graph) {
        References found = referencesOf(uri, pos, graph);
        List<Range> reads = here(uri, found.withoutDeclarations());
        List<DocumentHighlight> out = new ArrayList<>();
        for (Range at : here(uri, found.withDeclarations())) {
            out.add(new DocumentHighlight(at,
                    reads.contains(at) ? DocumentHighlight.READ : DocumentHighlight.WRITE));
        }
        return List.copyOf(out);
    }

    /** The ranges of {@code found} that are in {@code uri}. A reference in another file is a
     *  reference and is not something this document paints. */
    private static List<Range> here(String uri, List<Location> found) {
        List<Range> out = new ArrayList<>();
        for (Location each : found) {
            if (uri.equals(each.uri())) {
                out.add(each.range());
            }
        }
        return out;
    }

    /**
     * What a widening selection takes in, from what the cursor is on outwards.
     *
     * <p>Syntax and nothing else. What a reader means by widening a selection is the next thing they
     * wrote around it — an arm of a {@code guard}, a {@code { }} block, the declaration around that
     * — and the tree the parser built is exactly that nesting. Nothing here asks what a name means,
     * and a document that does not compile widens the same way, because the question was never about
     * meaning.
     *
     * <p>Innermost first, each containing the one before it, with a range repeated by a node that
     * covers exactly what its child does left out — widening that takes in nothing is a keystroke
     * that did nothing.
     */
    public List<Range> selectionRanges(String uri, Position pos, ModuleGraph graph) {
        String text = graph.text(uri);
        if (text == null) {
            return List.of();
        }
        Reading reading = readingOf(graph, uri);
        LineIndex lines = reading.lines();
        int at = lines.offsetOf(pos.line(), pos.character());
        List<Range> widening = new ArrayList<>();
        SyntaxToken on = tokenAt(reading.root(), at);
        if (on != null) {
            widening.add(tokenRange(lines, on));
        }
        for (SyntaxNode node = on == null ? null : on.parent(); node != null;
                node = node.parent()) {
            Range around = nodeRange(lines, node);
            if (widening.isEmpty() || !around.equals(widening.get(widening.size() - 1))) {
                widening.add(around);
            }
        }
        return List.copyOf(widening);
    }

    /** The token {@code at} falls in, taking the one that starts there over the one that ends there:
     *  a cursor between two tokens is on the one it is about to type into. */
    private SyntaxToken tokenAt(SyntaxNode root, int at) {
        SyntaxToken previous = null;
        for (SyntaxToken token : meaningfulTokens(root)) {
            if (token.start() <= at && at < token.end()) {
                return token;
            }
            if (token.end() == at) {
                previous = token;
            }
        }
        return previous;
    }

    /**
     * The types a {@code let}'s parameters arrive as, to be drawn where the names are written.
     *
     * <p>A signature is written once, on the {@code behavior} line, and the implementation repeats
     * none of it. What is shown here is that declaration carried to where the author is working, and
     * not inference shown to them — which is why it is answered from the signature and stands
     * whether or not the body checks.
     *
     * <p>Only where the type can be written the way this module writes it. A hint naming a type the
     * author has no name for would be showing them something they cannot type.
     *
     * <p>Read from the workspace's compile and not through a probe. A hint is drawn on a document
     * that is being read rather than one mid-keystroke, and what is wanted is what the file says.
     */
    public List<InlayHint> inlayHints(String uri, Range within, ModuleGraph graph) {
        Compilation compilation = compileOf(graph);
        String module = moduleOf(compilation, graph, uri);
        String text = graph.text(uri);
        if (module == null || text == null) {
            return List.of();
        }
        Optional<SemanticSnapshot> snapshot = SemanticSnapshot.of(compilation.db(), module);
        if (snapshot.isEmpty()) {
            return List.of();
        }
        List<InlayHint> hints = new ArrayList<>();
        SourceLayouts texts = textsOf(graph);
        for (DeclaredParameter parameter : snapshot.get().parametersIn(new SourceId(uri))) {
            abandonment.stopIfAsked();
            Position after = editorPosition(texts, parameter.writtenAt().end());
            if (!within(within, after)) {
                continue;
            }
            // The type in the label, and that it is held to a rule of its own in what a reader gets
            // by asking. A label is what is taken in without looking, and a second thing written
            // into one is read as part of the type's name.
            snapshot.get().spellingOf(parameter.type().type()).ifPresent(spelling ->
                    hints.add(new InlayHint(after, ": " + spelling,
                            parameter.heldToARule() ? spelling + " has an invariant" : null,
                            false)));
        }
        return List.copyOf(hints);
    }

    /** Whether {@code at} is in the range the client asked about, ends included — a hint drawn at
     *  the very end of what is on screen is on screen. */
    private static boolean within(Range range, Position at) {
        return range == null || (!before(at, range.start()) && !before(range.end(), at));
    }

    /**
     * The fields of what the cursor is taking something off, or null where it is taking nothing off
     * anything.
     *
     * <p>Null and not an empty list, because the two mean different things to the caller: nothing may
     * be written after a {@code .} on a value with no fields, and every reachable name may be
     * written where there is no {@code .} at all. A member list replaces the name list rather than
     * joining it — what a field read admits is a field of that value and not whatever else is in
     * scope.
     *
     * <p>Read from the source as it stands, through a probe: the line a field list is wanted on is
     * one the parser cannot finish, so the document is out of the workspace's compile at exactly the
     * moment this is asked. What the probe answers about is the buffer now, and what may be taken
     * from it stops where the probe put anything in — which the receiver clears and the access
     * around it does not.
     */
    private List<CompletionItem> membersAt(String uri, String text, Position pos, ModuleGraph graph) {
        Reading buffer = readingOf(uri, text, graph.isOpen(uri));
        int cursor = buffer.lines().offsetOf(pos.line(), pos.character());
        if (!takingSomethingOffSomething(text, cursor)) {
            return null;
        }
        Sorted sorted = sorted(graph);
        Map<String, String> rest = new LinkedHashMap<>(sorted.joining());
        rest.remove(uri);
        SemanticProbe.Reading reading =
                probe.of(rest, sorted.broken(), uri, text, buffer.parses(),
                        cursor, writtenOn, abandonment);
        if (reading == null) {
            return List.of();
        }
        String module = moduleOf(reading.compilation(), graph, uri);
        if (module == null) {
            return List.of();
        }
        Optional<SemanticSnapshot> snapshot =
                SemanticSnapshot.of(reading.compilation().db(), module);
        if (snapshot.isEmpty()) {
            return List.of();
        }
        // The reading's own layout, which is of the text it compiled and not of the buffer.
        SourcePos at = reading.placeAt(cursor);
        Optional<MemberReceiver> receiver = snapshot.get().memberReceiverAround(at);
        if (receiver.isEmpty() || !reading.mayBeRead(receiver.get().writtenAt())) {
            return List.of();
        }
        return switch (receiver.get()) {
            case MemberReceiver.Value held -> fields(snapshot.get(), held);
            case MemberReceiver.Namespace in -> published(snapshot.get(), in);
            // A value the declarations say nothing about is still a receiver: a field read is what
            // was written, and every name in scope is not what may be written after it.
            case MemberReceiver.UntypedValue _ -> List.of();
        };
    }

    /**
     * Whether the cursor is where a member is written: straight after a {@code .}.
     *
     * <p>Read off what is written and not off what could be answered, and that is the point.
     * Whether this reading can say what the members are varies — a source it cannot finish, a module
     * that will not resolve, a receiver no declaration speaks for — and none of that changes what
     * the author is writing. A member position that fell back to the names in scope when the answer
     * was not reached would offer the whole language after a {@code .} exactly when it knows least.
     *
     * <p>Which token, and not which character. Whether a {@code .} is a field's is a question the
     * language answers when it reads the text: {@code .5} is a number, a dot inside a string literal
     * is part of the string, and a rule of this reading's own about digits and quotes would be that
     * reading written a second time and free to differ from the one the parser goes on to use.
     */
    private static boolean takingSomethingOffSomething(String text, int cursor) {
        return SemanticProbe.aDotEndsAt(text, cursor);
    }

    /** What a namespace offers, painted as what the offering module declares it to be. */
    private static List<CompletionItem> published(SemanticSnapshot snapshot,
                                                  MemberReceiver.Namespace in) {
        List<CompletionItem> out = new ArrayList<>();
        for (Published offered : snapshot.namesIn(in)) {
            out.add(new CompletionItem(offered.name(), switch (offered) {
                case Published.AType _ -> CompletionItem.CLASS;
                case Published.ABehavior _ -> CompletionItem.INTERFACE;
                case Published.ADefinition _ -> CompletionItem.FUNCTION;
            }, null));
        }
        return List.copyOf(out);
    }

    /**
     * What a value's fields are, as an editor offers them: the name to write, and what it is.
     *
     * <p>The type only where this module has a name for it. A field may be declared as something the
     * module reading it neither declares nor imports, and an offer carrying a spelling worked out
     * some other way would show the author a name they cannot write. The field is still offered —
     * it is there to be read, and what it is is the part that cannot be said.
     */
    private static List<CompletionItem> fields(SemanticSnapshot snapshot,
                                               MemberReceiver.Value held) {
        List<CompletionItem> out = new ArrayList<>();
        snapshot.fieldsOf(held.type()).forEach((field, is) ->
                out.add(new CompletionItem(field, CompletionItem.FIELD,
                        snapshot.spellingOf(is).orElse(null))));
        return List.copyOf(out);
    }

    /**
     * The declarations that may be written at the cursor.
     *
     * <p>Nothing where the cursor is inside a definition: what may be written there is an
     * expression, and a declaration offered inside one is an offer to write a syntax error. At the
     * file level, the forms whose place in a file the cursor is still in — a header opens a file, an
     * import follows it, and a body item may be written wherever one may.
     *
     * <p>Where the compile can say what this module declares, a behavior with no implementation is
     * offered the {@code let} its signature describes, and every behavior is offered a row. Where it
     * cannot — which is every keystroke that leaves the document unparseable — the forms are still
     * offered, stating what they are and nothing that was not read.
     */
    private List<CompletionItem> declarationsToWrite(String uri, SyntaxNode root, int cursor,
                                                     Compilation compilation, String module) {
        if (enclosingDef(root, cursor) != null) {
            return List.of();
        }
        List<CompletionItem> out = new ArrayList<>();
        Set<TopLevelForm.Region> here = regionsAt(root, cursor);
        for (TopLevelForm form : TopLevelForm.values()) {
            if (here.contains(form.region())) {
                built(form.starter(), CompletionItem.SNIPPET, null,
                        DeclarationSkeletons.fixed(form)).ifPresent(out::add);
            }
        }
        // Through the same gate. A declaration written from a signature stands where a declaration
        // stands, and knowing which one it is does not make it writable anywhere else.
        if (here.contains(TopLevelForm.Region.BODY)) {
            out.addAll(behaviorsToWrite(uri, compilation, module));
        }
        return List.copyOf(out);
    }

    /**
     * What the behaviors of {@code module} are still owed, as declarations to write.
     *
     * <p>Two sets, not one. An implementation is owed by a behavior written as a signature with
     * nothing implementing it, which is what {@link Prepared#implementationOf} says has no body
     * here — the module's classification, which the emitter reads too. A row may be written for any
     * behavior at all: a
     * composition has no implementation to offer, since it is its own, and has rows like anything
     * else.
     */
    private List<CompletionItem> behaviorsToWrite(String uri, Compilation compilation,
                                                  String module) {
        List<CompletionItem> answered =
                behaviorsOwed.of(uri, module, () -> askBehaviorsToWrite(compilation, module));
        return answered == null ? List.of() : answered;
    }

    /**
     * The same, asked of the compile — null where it cannot say what this module declares.
     *
     * <p>Null for each of the three questions going unanswered, and not only for the first. A
     * module's requirements not being answered is not that module requiring nothing: a row written
     * from that would leave out the stand-in its target needs, which is E1908 the moment it is
     * completed. Answering nothing is what lets the last answer that was given stand.
     */
    private List<CompletionItem> askBehaviorsToWrite(Compilation compilation, String module) {
        if (module == null) {
            return null;
        }
        Prepared prepared = compilation.db().ask(new Shapes.Prepared(module)).value();
        Map<String, List<BehaviorRequirement>> requirements =
                compilation.db().ask(new Bodies.Requirements(module)).value();
        Map<String, Sig> signatures = compilation.db().ask(new Bodies.Signatures(module)).value();
        Map<String, DeclaredSig> declarations =
                compilation.db().ask(new Bodies.DeclaredSignatures(module)).value();
        if (prepared == null || requirements == null || signatures == null
                || declarations == null) {
            return null;
        }
        List<CompletionItem> out = new ArrayList<>();
        for (Hir.BehaviorDef declared : prepared.behaviors()) {
            implementationToWrite(prepared, declared, module).ifPresent(out::add);
            rowToWrite(prepared, declared, signatures, declarations, requirements, module)
                    .ifPresent(out::add);
        }
        return out;
    }

    /** The {@code let} a behavior is owed, where it is owed one. */
    private static Optional<CompletionItem> implementationToWrite(
            Prepared prepared, Hir.BehaviorDef declared, String module) {
        if (!(declared instanceof Hir.SpecBehavior behavior)
                || prepared.implementationOf(new ValueName.Behavior(module, behavior.name()))
                        .hasBody()) {
            return Optional.empty();
        }
        List<SpecImplementation.Parameter> parameters = SpecImplementation.parameters(behavior);
        if (parameters.contains(new SpecImplementation.Parameter.Unanswered())) {
            // A dependency naming nothing settles no parameter, and a skeleton stating one it did
            // not read would be this server inventing it.
            return Optional.empty();
        }
        return built(TopLevelForm.FN.starter() + " " + behavior.name(), CompletionItem.SNIPPET,
                module, DeclarationSkeletons.implementing(behavior.name(), parameters));
    }

    /**
     * A row for a behavior: as many arguments as it takes, and what nothing stands in for.
     *
     * <p>How many it takes is the signature's, which is what a row is held to whether the behavior
     * is written as one or composed out of others — a composition takes what its first stage takes,
     * and nothing here works that out a second time. What it depends on is the same:
     * {@link Bodies.Requirements} carries a composition's stages' requirements as its own, so a row
     * for one supplies what the stages want.
     *
     * <p>A behavior that is itself injected is there requiring nothing, like every other behavior
     * the module declares. A name that is not there is an answer that does not hold together, and
     * nothing is offered for it: a row written as though it required nothing would state no
     * stand-in for what it depends on.
     */
    private static Optional<CompletionItem> rowToWrite(
            Prepared prepared, Hir.BehaviorDef declared, Map<String, Sig> signatures,
            Map<String, DeclaredSig> declarations,
            Map<String, List<BehaviorRequirement>> requirements, String module) {
        Sig sig = signatures.get(declared.name());
        if (sig == null) {
            return Optional.empty();
        }
        // A behavior that takes dependencies as arguments is offered a row that supplies them,
        // whether or not its `let` has been written yet.
        List<BehaviorRequirement> required = requirements.get(declared.name());
        if (required == null) {
            return Optional.empty();
        }
        List<String> unsupplied = ExampleProvisioning.unsupplied(List.of(),
                        Requirements.names(required), prepared.forExamples().fakes()).stream()
                .map(dependency -> Requirements.writtenIn(prepared.name(), dependency)).toList();
        DeclaredSig written = declarations.get(declared.name());
        List<String> arguments = written == null
                ? unnamedArguments(sig.ins().size())
                : argumentsOf(written);
        return built(TopLevelForm.EXAMPLE.starter() + " " + declared.name(),
                CompletionItem.SNIPPET, module,
                DeclarationSkeletons.exampleFor(declared.name(), arguments, unsupplied));
    }

    /**
     * What to write in each of a row's argument places, where the behavior named its parameters.
     *
     * <p>A label and nothing more: what stands in an argument place is a value, not the parameter.
     * It reads as the declaration's own word for what goes there, which is what a name is for.
     */
    private static List<String> argumentsOf(DeclaredSig declared) {
        List<String> labels = new ArrayList<>();
        for (DeclaredSig.Input input : declared.inputs()) {
            labels.add(input.name());
        }
        return labels;
    }

    /**
     * The same for a behavior that named none.
     *
     * <p>A composition takes what its first stage takes and calls those nothing of its own, so a row
     * for one says what it takes without saying what that stage happened to call them.
     */
    private static List<String> unnamedArguments(int arity) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < arity; i++) {
            labels.add("arg");
        }
        return labels;
    }

    /**
     * An item writing {@code parts}, or nothing where they do not make a declaration.
     *
     * <p>Fail-open, deliberately. A skeleton is refused where the tokens do not parse or where the
     * formatter did not write back what it was given, and neither is about what an author typed:
     * every name in one comes from a declaration the compiler read, so both mean a defect in the
     * formatter or the grammar. What that costs here is one candidate fewer, which nothing says out
     * loud — this server has no channel to say it on, since its output is the protocol.
     *
     * <p>Taken over the alternative, which is to let it out and lose the whole list: an editor would
     * be left with no completion at all, for every request against that document, over a candidate
     * that was never the one being asked for. What guards against it going unnoticed is that every
     * form is built in a test, and a behavior's is built over each model those tests are written
     * against.
     */
    private static Optional<CompletionItem> built(String label, int kind, String detail,
                                                  List<Skeleton.Part> parts) {
        try {
            return Optional.of(new CompletionItem(label, kind, detail, Skeleton.of(parts)));
        } catch (Skeleton.Mismatch _) {
            return Optional.empty();
        }
    }

    /**
     * The places in a file the cursor is in.
     *
     * <p>A file is read as a header, then its imports, then its body, and a form may be written at
     * the cursor when writing it there leaves the file still in that order. So both sides of the
     * cursor are read: what stands before it says what it is past, and what stands after it says
     * what it may not be written in front of. An import offered above one already written is an
     * offer to write a file whose imports are not together, and a definition offered above one is an
     * offer to write a definition the imports come after.
     *
     * <p>A header is offered only to a file with none. There is one, it opens the file, and a second
     * is not something to write.
     */
    private static Set<TopLevelForm.Region> regionsAt(SyntaxNode root, int cursor) {
        int headerEnds = -1;
        boolean hasHeader = false;
        int lastImportEnds = -1;
        int firstDefinition = Integer.MAX_VALUE;
        boolean anythingBefore = false;
        for (SyntaxNode item : root.childNodes()) {
            // Where the item is written, not where its node begins: a node reaches back over the
            // blank line in front of it, and a cursor on that line is in front of the item.
            int written = writtenFrom(item);
            if (written < 0) {
                continue;
            }
            anythingBefore |= written < cursor;
            switch (item.kind()) {
                case MODULE_HEADER, EXAMPLES_FILE_HEADER -> {
                    hasHeader = true;
                    headerEnds = Math.max(headerEnds, item.end());
                }
                case IMPORT_DECL -> lastImportEnds = Math.max(lastImportEnds, item.end());
                default -> firstDefinition = Math.min(firstDefinition, written);
            }
        }
        Set<TopLevelForm.Region> here = new LinkedHashSet<>();
        if (!hasHeader && !anythingBefore) {
            here.add(TopLevelForm.Region.FILE_HEADER);
        }
        boolean pastTheHeader = cursor >= headerEnds;
        if (pastTheHeader && cursor <= firstDefinition) {
            here.add(TopLevelForm.Region.PRELUDE);
        }
        if (pastTheHeader && cursor >= lastImportEnds) {
            here.add(TopLevelForm.Region.BODY);
        }
        return here;
    }

    /**
     * The top-level names this document declares, read off its tree.
     *
     * <p>Off the tree and not off the compile, because the compile does not have a document that
     * will not parse and this is the one it is being asked about. A {@code data} written as a sum is
     * offered as one, so a declaration reads the same here as it does from another document, where
     * the compiler answers what it is.
     */
    private List<CompletionItem> declaredIn(SyntaxNode root, String module) {
        List<CompletionItem> declared = new ArrayList<>();
        for (SyntaxNode def : root.childNodes()) {
            SyntaxToken name = nameToken(def);
            if (name == null) {
                continue;
            }
            Integer kind = switch (def.kind()) {
                case DATA_DEF -> def.child(SyntaxKind.SUM_BODY).isPresent()
                        ? CompletionItem.ENUM : CompletionItem.CLASS;
                case BEHAVIOR_DEF -> CompletionItem.INTERFACE;
                case FN_DEF -> CompletionItem.FUNCTION;
                default -> null;   // header, imports, error nodes declare no completion name
            };
            if (kind != null) {
                declared.add(new CompletionItem(nameOf(name), kind, module));
            }
        }
        return declared;
    }

    private static Set<String> labelsOf(List<CompletionItem> items) {
        Set<String> labels = new HashSet<>();
        for (CompletionItem item : items) {
            labels.add(item.label());
        }
        return labels;
    }

    /** The top-level definitions, each of which is written as one thing and holds what it binds. */
    private static final Set<SyntaxKind> DEFINITIONS = Set.of(
            SyntaxKind.DATA_DEF, SyntaxKind.BEHAVIOR_DEF, SyntaxKind.FN_DEF,
            SyntaxKind.EXAMPLE_DEF, SyntaxKind.FAKE_DEF);

    /**
     * The top-level definition whose text contains {@code offset}, or {@code null} at the file level.
     *
     * <p>Its text, and not its span. A node reaches back over the blank lines and comments in front
     * of it — the tree covers every character, and they belong to something — so a cursor on the
     * empty line above a definition is inside its span while being nowhere near it. That line is
     * where the next declaration is written, and what is bound inside the definition below is bound
     * nowhere there.
     *
     * <p>The rows of an {@code example} and of a {@code fake} are definitions here as much as a
     * {@code let} is. What is written in one is an expression — a row's inputs, what it expects, what
     * a table answers with — so a declaration offered inside one would be offered inside an
     * expression, and a binding written in a row's block holds there and is in force at a cursor in
     * it.
     */
    private SyntaxNode enclosingDef(SyntaxNode root, int offset) {
        List<SyntaxNode> reached = defsReaching(root, offset, offset);
        return reached.isEmpty() ? null : reached.get(0);
    }

    /**
     * The top-level definitions the stretch from {@code from} to {@code to} reaches, in the order
     * they are written.
     *
     * <p>Every one of them, because a stretch reaches as many as it is drawn over and a caller has
     * to say which of those it wanted. A position is the case where there is at most one, and
     * {@link #enclosingDef} is that case — asked for one, a stretch would answer with whichever
     * definition is written first, which is an answer about the order of the file rather than about
     * what was asked for.
     *
     * <p>A position and a stretch are also bounded differently. A position at either end of a
     * definition is on it, which is what a caret at the end of a line is. A stretch meets a
     * definition where the two share a character — bounded as a position is, a selection of the
     * blank line above would reach the definition below by ending where its first character begins.
     */
    private List<SyntaxNode> defsReaching(SyntaxNode root, int from, int to) {
        List<SyntaxNode> reached = new ArrayList<>();
        for (SyntaxNode def : root.childNodes()) {
            if (!DEFINITIONS.contains(def.kind())) {
                continue;
            }
            int written = writtenFrom(def);
            if (written < 0) {
                continue;
            }
            boolean reaches = from == to
                    ? from >= written && from <= def.end()
                    : from < def.end() && written < to;
            if (reaches) {
                reached.add(def);
            }
        }
        return reached;
    }

    /** Where {@code node}'s own text begins: its first code token, past the trivia in front of it. */
    private static int writtenFrom(SyntaxNode node) {
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxToken token) {
                if (!token.kind().isTrivia()) {
                    return token.start();
                }
            } else if (e instanceof SyntaxNode child) {
                int written = writtenFrom(child);
                if (written >= 0) {
                    return written;
                }
            }
        }
        return -1;
    }

    /**
     * Adds the params and {@code let} names in force at {@code offset} as variable candidates.
     *
     * <p>In force, and not every name bound anywhere in the definition. A binding is what its
     * spelling denotes where it holds, which is what lets a candidate offered from here stand ahead
     * of one an import brought in — so the two have to be the same set. A name bound in an arm of a
     * {@code match} the cursor is not in denotes nothing where the cursor is, and offering it there
     * both says something untrue and takes the place of the name that spelling does denote.
     *
     * <p>A construct that confines what it binds is walked into only when the cursor is inside it,
     * and what it binds is offered only then. Everything else is walked through: a pattern is not a
     * scope of its own, and the names it binds hold over the arm that holds the cursor.
     *
     * <p>A binding written after the cursor is not in force yet either. That is read off where it
     * starts, so the {@code let} on the line below is not offered as though it had already been
     * written.
     */
    private void collectLocalBindings(SyntaxNode node, int offset,
                                      Map<String, CompletionItem> out) {
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxNode child) {
                boolean holds = !BINDING_SCOPES.contains(child.kind())
                        || (offset >= child.start() && offset <= child.end());
                if (!holds) {
                    continue;
                }
                if (VALUE_BINDINGS.contains(child.kind()) && child.start() <= offset) {
                    SyntaxToken bound = firstIdent(child);
                    if (bound != null) {
                        // A binding comes from nowhere else, so it has no origin to show.
                        out.putIfAbsent(nameOf(bound),
                                new CompletionItem(nameOf(bound), CompletionItem.VARIABLE, null));
                    }
                }
                collectLocalBindings(child, offset, out);
            }
        }
    }

    /** Node kinds that confine what they bind: a name bound in one holds inside it and nowhere else.
     * A pattern is not among them — it binds over the arm that holds it, not over itself. */
    private static final java.util.Set<SyntaxKind> BINDING_SCOPES = java.util.Set.of(
            SyntaxKind.BLOCK_EXPR, SyntaxKind.MATCH_CASE, SyntaxKind.LAMBDA_EXPR);

    /** Whether {@code name} is a legal rename target: a single identifier token, not a keyword. The
     * lexer decides, so a non-ASCII name (Souther identifiers may be Japanese) is judged correctly. */
    public boolean isValidName(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        CstLexer.Result lexed = CstLexer.lex(name);
        if (!lexed.errors().isEmpty()) {
            return false;
        }
        GreenToken sole = null;
        for (GreenToken t : lexed.tokens()) {
            if (t.kind().isTrivia() || t.kind() == SyntaxKind.EOF) {
                continue;
            }
            if (sole != null) {
                return false;   // more than one token: not a bare identifier
            }
            sole = t;
        }
        return sole != null && sole.kind() == SyntaxKind.IDENT;
    }

    private boolean isTypeDef(SyntaxNode def) {
        return def != null && def.kind() == SyntaxKind.DATA_DEF;
    }

    /** Node kinds where an identifier names a type. */
    private static final java.util.Set<SyntaxKind> TYPE_POSITIONS = java.util.Set.of(
            SyntaxKind.TYPE_REF, SyntaxKind.TYPE_ARGS, SyntaxKind.SUM_BODY, SyntaxKind.NEWTYPE_BODY,
            SyntaxKind.CONSTRUCTS_CLAUSE, SyntaxKind.NEW_DATA_EXPR,
            SyntaxKind.PATTERN_CTOR);

    /** Node kinds where an identifier binds a value name (a param or a {@code let}). A pattern puts
     * each name it binds in its own node, so a tuple's second name is a binder like its first. */
    private static final java.util.Set<SyntaxKind> VALUE_BINDINGS = java.util.Set.of(
            SyntaxKind.PARAM, SyntaxKind.FN_PARAM, SyntaxKind.LAMBDA_EXPR, SyntaxKind.LET_STMT,
            SyntaxKind.PATTERN_NAME, SyntaxKind.PATTERN_FIELD);

    /** Appends every occurrence of {@code name} in {@code root} that refers to the target symbol to
     * {@code all}, and those that are not its declaration to {@code uses} as well. A value use inside
     * a top-level definition that binds {@code name} locally is shadowed and skipped. The declaration
     * is counted only where {@code declares} says this file is the one that declares it. */
    private void collectReferences(SyntaxNode root, String name, boolean isType, String uri,
                                   LineIndex lines, boolean declares, List<Location> all,
                                   List<Location> uses) {
        for (SyntaxNode def : root.childNodes()) {
            if (def.kind() == SyntaxKind.MODULE_HEADER || def.kind() == SyntaxKind.IMPORT_DECL) {
                continue;   // names in the header's exposing list or an import list are not uses
            }
            boolean shadows = !isType && defBindsName(def, name);
            collectInNode(def, name, isType, uri, lines, declares, shadows, all, uses);
        }
    }

    private void collectInNode(SyntaxNode node, String name, boolean isType, String uri, LineIndex lines,
                               boolean declares, boolean shadowed, List<Location> all,
                               List<Location> uses) {
        SyntaxKind parent = node.kind();
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxNode child) {
                collectInNode(child, name, isType, uri, lines, declares, shadowed, all, uses);
            } else {
                SyntaxToken t = (SyntaxToken) e;
                if (t.kind() != SyntaxKind.IDENT || !spells(t, name)) {
                    continue;
                }
                if (isDeclarationName(node, t)) {
                    if (declares) {
                        all.add(new Location(uri, tokenRange(lines, t)));
                    }
                } else if (isType ? TYPE_POSITIONS.contains(parent)
                        : !VALUE_BINDINGS.contains(parent) && !TYPE_POSITIONS.contains(parent)
                                && !shadowed) {
                    Location use = new Location(uri, tokenRange(lines, t));
                    all.add(use);
                    uses.add(use);
                }
            }
        }
    }

    /** Whether {@code t} is the name token of the top-level definition {@code node}. */
    private boolean isDeclarationName(SyntaxNode node, SyntaxToken t) {
        return (node.kind() == SyntaxKind.DATA_DEF || node.kind() == SyntaxKind.BEHAVIOR_DEF
                || node.kind() == SyntaxKind.FN_DEF) && t == nameToken(node);
    }

    /** Whether a top-level definition binds {@code name} as a param or a {@code let} anywhere inside it. */
    private boolean defBindsName(SyntaxNode def, String name) {
        for (SyntaxElement e : def.children()) {
            if (e instanceof SyntaxNode child) {
                if (VALUE_BINDINGS.contains(child.kind())) {
                    // `{ qty = n }` binds `n`; the first name is the field it reads
                    SyntaxToken bound = child.kind() == SyntaxKind.PATTERN_FIELD
                            ? lastIdent(child)
                            : firstIdent(child);
                    if (spells(bound, name)) {
                        return true;
                    }
                }
                if (defBindsName(child, name)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The last identifier directly under {@code node} — the bound name of a {@code f = x} field
     * pattern, where the first is the field it reads. */
    private SyntaxToken lastIdent(SyntaxNode node) {
        SyntaxToken last = null;
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxToken t && t.kind() == SyntaxKind.IDENT) {
                last = t;
            }
        }
        return last;
    }

    private SyntaxToken firstIdent(SyntaxNode node) {
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxToken t && t.kind() == SyntaxKind.IDENT) {
                return t;
            }
            if (e instanceof SyntaxNode child) {
                SyntaxToken inner = firstIdent(child);
                if (inner != null) {
                    return inner;
                }
            }
        }
        return null;
    }

    /** The document the module {@code moduleName} is declared in, or {@code null} if none — the
     * compile's answer, with the headers read only for a module whose file the compile could not
     * read. */
    private String uriOfModule(Compilation compilation, ModuleGraph graph, String moduleName) {
        String declared = uriOf(compilation.sourceIdOf(moduleName));
        if (declared != null && graph.text(declared) != null) {
            return declared;
        }
        for (String uri : graph.uris()) {
            abandonment.stopIfAsked();
            if (graph.text(uri) != null && moduleName.equals(readingOf(graph, uri).declares())) {
                return uri;
            }
        }
        return null;
    }

    /**
     * Hover: on a clause of an invariant or of an {@code ensures}, what the check reads of it;
     * anywhere else, the declaration the name under the cursor names.
     *
     * <p>Which declaration that is, is {@link #definition}'s answer, so the two cannot disagree
     * about what a name is: what a hover shows is the line a definition goes to, wherever the name
     * is written — a call, an {@code example} header, a stand-in, another module, another file. A
     * name that has no declaration to go to stands for itself, and the token under the cursor is
     * then what is shown — as the declaration it is where it declares something, a field or a
     * parameter, and as the characters otherwise.
     *
     * <p>The range is the cursor's name and not the declaration's. That is what the reader is
     * pointing at.
     */
    public Optional<Hover> hover(String uri, String text, Position pos, ModuleGraph graph) {
        Reading reading = readingOf(uri, text, graph.isOpen(uri));
        Optional<Hover> clause = invariantClauseHover(uri, reading, pos, graph);
        if (clause.isPresent()) {
            return clause;
        }
        Optional<Hover> rule = ensuresClauseHover(uri, reading, pos, graph);
        if (rule.isPresent()) {
            return rule;
        }
        SourceLayout lines = laidOut(uri, reading);
        SyntaxToken ident = identAt(meaningfulTokens(reading.root()), lines,
                lines.lines().offsetOf(pos.line(), pos.character()));
        if (ident == null) {
            return Optional.empty();
        }
        Range here = tokenRange(lines.lines(), ident);
        Location declared = definition(uri, pos, graph).orElse(new Location(uri, here));
        boolean itself = declared.uri().equals(uri);
        Reading in = itself ? reading : readingOf(graph, declared.uri());
        int at = in.lines().offsetOf(declared.range().start().line(),
                declared.range().start().character());
        Declared declaring = in.declaredAt(at);
        if (declaring == null) {
            return Optional.of(new Hover(shownAsSource(ident.text()), here));
        }
        Hover shown = new Hover(shownAsSource(declaring.line()), here);
        return Optional.of(declaring.kind() == SyntaxKind.BEHAVIOR_DEF && itself
                && at == ident.start()
                ? withWhatIsNotStated(shown, uri, graph, declaring.name()) : shown);
    }

    /**
     * One declaration a text writes: what kind it is, the name it declares, and the line it is
     * shown by.
     *
     * <p>Kept by a {@link Reading} beside its outline, so a hover on a name another file declares
     * is answered from a closed file without reading it again.
     */
    private record Declared(SyntaxKind kind, String name, String line) {}

    /** The kinds of node that declare the name they open with, each shown by its first line. */
    private static final Set<SyntaxKind> DECLARING = EnumSet.of(SyntaxKind.DATA_DEF,
            SyntaxKind.BEHAVIOR_DEF, SyntaxKind.FN_DEF, SyntaxKind.FIELD, SyntaxKind.PARAM,
            SyntaxKind.FN_PARAM, SyntaxKind.LET_STMT);

    /** Every declaration under {@code node}, by where its name starts in {@code text}. */
    private static Map<Integer, Declared> declarationsOf(SyntaxNode node, String text) {
        Map<Integer, Declared> out = new HashMap<>();
        declarationsOf(node, text, out);
        return Map.copyOf(out);
    }

    private static void declarationsOf(SyntaxNode node, String text, Map<Integer, Declared> out) {
        SyntaxToken name = DECLARING.contains(node.kind()) ? nameToken(node) : null;
        if (name != null) {
            out.put(name.start(),
                    new Declared(node.kind(), nameOf(name), signatureLine(text, node)));
        }
        for (SyntaxNode child : node.childNodes()) {
            declarationsOf(child, text, out);
        }
    }

    /** {@code line} as a hover shows source: a fenced block of this language. */
    private static String shownAsSource(String line) {
        return "```souther\n" + line + "\n```";
    }

    /**
     * The same hover, and on a behavior that states something, which of its cases nothing is said
     * about.
     *
     * <p>There is no wildcard arm, so a case no rule names is one the behavior promises nothing of.
     * That is the declaration speaking and not a mistake in it, which is why a reader is shown it
     * where they are reading the declaration — the cursor on the name the {@code behavior} line
     * declares, as the hover resolved it — rather than told about it as a problem. Only there:
     * what is read to say it is every rule of the module, which nothing else asks for.
     */
    private Hover withWhatIsNotStated(Hover shown, String declaringUri, ModuleGraph graph,
                                      String behavior) {
        ContractDischarge discharge = contractOf(declaringUri, graph, behavior);
        if (discharge == null || discharge.casesNothingIsSaidAbout().isEmpty()) {
            return shown;
        }
        List<String> unstated = new ArrayList<>();
        for (TypeSymbol each : discharge.casesNothingIsSaidAbout()) {
            unstated.add("`" + each.name() + "`");
        }
        return new Hover(shown.contents() + "\n\nNo `ensures` rule applies when `" + behavior
                + "` returns " + oneOf(unstated) + ".", shown.range());
    }

    /** {@code a}, {@code a or b}, {@code a, b or c}. */
    private static String oneOf(List<String> each) {
        if (each.size() == 1) {
            return each.getFirst();
        }
        return String.join(", ", each.subList(0, each.size() - 1)) + " or " + each.getLast();
    }

    /**
     * What the check reads of the {@code ensures} clause the cursor is in, rule by rule, or empty
     * when it is not in one.
     *
     * <p>Rule by rule and not clause by clause. One arrow may be written over several cases, and what
     * {@code value} is differs between them, so the same words can be read to different depths — a
     * single answer on the clause would be one of those readings shown as if it were the clause's.
     */
    private Optional<Hover> ensuresClauseHover(String uri, Reading reading, Position pos,
                                               ModuleGraph graph) {
        SourceLayout lines = laidOut(uri, reading);
        SyntaxNode root = reading.root();
        int offset = lines.lines().offsetOf(pos.line(), pos.character());
        SyntaxNode clause = enclosing(root, offset, SyntaxKind.ENSURES_CLAUSE);
        SyntaxNode behavior = enclosing(root, offset, SyntaxKind.BEHAVIOR_DEF);
        SyntaxToken name = behavior == null ? null : nameToken(behavior);
        if (clause == null || name == null) {
            return Optional.empty();
        }
        ContractDischarge discharge = contractOf(uri, graph, nameOf(name));
        if (discharge == null) {
            return Optional.empty();
        }
        // The rules of this clause are the ones written inside it. A behavior may carry several
        // clauses, and each of them is classified on its own.
        List<RuleDischarge> here = new ArrayList<>();
        for (RuleDischarge rule : discharge.rules()) {
            SourcePos written = rule.capability().owed().clause();
            int at = lines.offsetOf(written);
            if (at >= clause.start() && at < clause.end()) {
                here.add(rule);
            }
        }
        return here.isEmpty() ? Optional.empty()
                : Optional.of(new Hover(ruleContents(here), nodeRange(lines.lines(), clause)));
    }

    /**
     * What the compiler says about the behavior named {@code behavior} in the document at
     * {@code uri}, or null where the document belongs to no module this compile has, or the
     * behavior states nothing.
     *
     * <p>The name is canonical, as the compiler files its answer under it: a token turned into one
     * by {@link #nameOf}, so canonically equivalent spellings are one name and which of them an
     * author's cursor happens to be on is not a thing an editor may answer differently.
     */
    private ContractDischarge contractOf(String uri, ModuleGraph graph, String behavior) {
        Compilation compilation = compileOf(graph);
        String module = moduleOf(compilation, graph, uri);
        if (module == null || behavior == null) {
            return null;
        }
        Map<String, ContractDischarge> byName =
                compilation.db().ask(new Bodies.ContractCapabilities(module)).value();
        return byName == null ? null : byName.get(behavior);
    }

    /**
     * What the check reads of each rule, in the terms an author acts on.
     *
     * <p>What the check reads is not what the run-time check holds, and says nothing of where that
     * runs ({@code EnsuresEnforcement}); what this says is how much of the relation is written in a
     * form the check can carry.
     */
    private String ruleContents(List<RuleDischarge> rules) {
        StringBuilder out = new StringBuilder(
                "**What the compiler can use where this behavior is called**\n\nThis shows how"
                        + " much of each rule the compiler can use to prove things about the code"
                        + " that calls the behavior. It does not say where a rule is checked at run"
                        + " time, which depends on where the behavior is implemented and called.\n");
        for (RuleDischarge rule : rules) {
            String about = rule.rule().selector() == null ? ""
                    : "`" + rule.rule().selector().name() + "`: ";
            out.append("\n- ").append(about).append(readOfARule(rule.capability())).append(".");
        }
        return out.toString();
    }

    /** What came of reading one rule, said as the readings it got — or as this analysis not having
     *  finished, which says nothing about the rule. */
    private String readOfARule(ClauseDischarge capability) {
        return switch (capability.capability()) {
            case CapabilityResult.AnalysisStopped _ -> "**not determined** — the compiler stopped"
                    + " before it finished analyzing this rule, so it is not known how much of it"
                    + " the compiler can use where the behavior is called";
            case CapabilityResult.Decided it -> it.holds()
                    ? "**always holds** — it is true whatever the behavior returns, so it gives"
                            + " the compiler nothing to use about the result"
                    : "**never holds** — it is false whatever the behavior returns, so no result"
                            + " can satisfy it";
            // Joined by "and", which is what the parts are: every one of them has to be established
            // for the rule to be, and a reader given them as alternatives would take either as
            // enough.
            case CapabilityResult.Analyzed got -> got.parts().stream()
                    .map(this::rulePart).collect(java.util.stream.Collectors.joining("; and "));
        };
    }

    /** One part of a rule, in the terms an author acts on. */
    private String rulePart(RequiredPart part) {
        return switch (part) {
            case RequiredPart.Routed it -> ruleRoute(weakest(it));
            case RequiredPart.OutsideTheFragment it -> "**runtime only** — the compiler cannot use"
                    + " it to prove anything about the code that calls the behavior, because "
                    + saidOf(it.why());
        };
    }

    /** One way a guard could discharge a part. */
    private String ruleRoute(StaticRoute route) {
        return switch (route) {
            case StaticRoute.AsABound _ -> "**derivable** — it is a comparison the compiler"
                    + " can reason about, so at a call it can use the rule and anything that"
                    + " follows from it";
            case StaticRoute.AsATerm _ -> "**exact match** — the compiler can compare it only as"
                    + " written, so at a call it can use the rule only where the same condition"
                    + " over the same values is required";
        };
    }

    /** What a finished reading could not read, in the terms an author acts on. The words are this
     *  document's; what the reading records is a value, and the two do not have to be one. */
    private String saidOf(FragmentReason why) {
        return switch (why) {
            case FragmentReason.ItCallsAnOperation it -> "it calls `" + it.operation()
                    + "`, and the compiler can read its result only as a value, not as a term it"
                    + " can compare or reason about";
            case FragmentReason.ItsShapeIsNotRead _ ->
                    "the compiler does not analyze a condition written in this form";
        };
    }

    /** The discharge classification of the invariant clause the cursor is in, or empty when it is not
     * in one. */
    private Optional<Hover> invariantClauseHover(String uri, Reading reading, Position pos,
                                                 ModuleGraph graph) {
        SourceLayout lines = laidOut(uri, reading);
        SyntaxNode root = reading.root();
        int offset = lines.lines().offsetOf(pos.line(), pos.character());
        SyntaxNode clause = enclosing(root, offset, SyntaxKind.INVARIANT_CLAUSE);
        if (clause == null) {
            return Optional.empty();
        }
        SyntaxNode data = enclosing(root, offset, SyntaxKind.DATA_DEF);
        SyntaxToken name = data == null ? null : nameToken(data);
        Compilation compilation = compileOf(graph);
        String module = moduleOf(compilation, graph, uri);
        if (name == null || module == null) {
            return Optional.empty();
        }
        // Asked of the compiler, which is what resolved the declaration this clause is written in.
        // Put together here from the module and the spelling instead, it would be an identity for
        // whatever that address names — including nothing.
        TypeSymbol declared = typeUnderCursor(compilation, uri,
                new Position(lines.lines().lspLine(name.start()), lines.lines().lspColumn(name.start())));
        Map<TypeSymbol, List<ClauseDischarge>> byType =
                compilation.db().ask(new Shapes.InvariantCapabilities(module)).value();
        List<ClauseDischarge> clauses = byType == null || declared == null
                ? null : byType.get(declared);
        if (clauses == null || clauses.isEmpty()) {
            return Optional.empty();
        }
        // The clauses are in the order they are written, so the one the cursor is in is the last that
        // starts at or before it.
        SourcePos found = null;
        for (ClauseDischarge c : clauses) {
            SourcePos at = c.owed().clause();
            if (lines.offsetOf(at) <= offset) {
                found = at;
            }
        }
        if (found == null) {
            return Optional.empty();
        }
        // Every reading of that clause, which may be more than one: what is written once can be read
        // as a bound and as a term besides, and showing whichever came last would describe half of it.
        List<String> said = new ArrayList<>();
        for (ClauseDischarge c : clauses) {
            if (c.owed().clause().equals(found)) {
                said.add(dischargeContents(c));
            }
        }
        return Optional.of(new Hover(String.join("\n\n", said), nodeRange(lines.lines(), clause)));
    }

    /** What a clause's classification says, in the terms an author acts on. */
    private String dischargeContents(ClauseDischarge clause) {
        String body = switch (clause.capability()) {
            // Nothing about the clause. What is said is that this compiler did not finish, because
            // whether a guard discharges it is exactly what was not established.
            case CapabilityResult.AnalysisStopped _ -> "**Static discharge: not determined**\n\n"
                    + "The compiler stopped before it finished analyzing this clause, so it is "
                    + "not known whether a `guard` lets the compiler prove it. The clause is still "
                    + "checked "
                    + "whenever a value of this type is constructed.";
            case CapabilityResult.Decided it -> it.holds()
                    ? "**Static discharge: always holds**\n\nThis clause is true for every value, "
                            + "so constructing a value of this type needs no `guard` for it."
                    : "**Static discharge: never holds**\n\nThis clause is false for every value, "
                            + "so no value of this type can be constructed. No `guard` can make it "
                            + "true.";
            case CapabilityResult.Analyzed got -> got.parts().stream().map(this::clausePart)
                    .collect(java.util.stream.Collectors.joining("\n\n"));
        };
        // What the clause is called is what an attempted construction's arm and a boundary issue read,
        // so it belongs beside how the clause discharges.
        return clause.owed().name()
                .map(n -> body + "\n\nIn the `else` of a `guard ... as`, the arm for this clause is"
                        + " `| " + n + " -> ...`.")
                .orElse(body);
    }

    /** One part of an invariant clause an author has to establish. Every part of them: a clause is
     *  discharged only where all of them are. */
    private String clausePart(RequiredPart part) {
        return switch (part) {
            case RequiredPart.Routed it -> "**Static discharge: " + routeName(weakest(it))
                    + "**\n\n" + clauseRoute(weakest(it));
            case RequiredPart.OutsideTheFragment it -> "**Static discharge: runtime only**\n\n"
                    + "No `guard` lets the compiler prove this part of the clause. It is still "
                    + "checked at run time, whenever a value of this type is constructed. The "
                    + "compiler cannot analyze it because " + saidOf(it.why()) + ".";
        };
    }

    /**
     * The least a guard has to do to discharge a part.
     *
     * <p>The routes are alternatives and any of them discharges it, so what an author is owed is the
     * easiest of them rather than a list. A bound takes any guard that implies it and a term takes
     * one stating the same thing, so where both are there the bound is the weaker ask and naming the
     * other beside it offers a harder way to do something already done.
     *
     * <p>A projection, made here. Which routes there are is the check's answer and stays whole in
     * {@link RequiredPart.Routed}; what a document says of them is the document's.
     */
    private StaticRoute weakest(RequiredPart.Routed part) {
        return part.routes().stream().anyMatch(r -> r instanceof StaticRoute.AsABound)
                ? new StaticRoute.AsABound() : new StaticRoute.AsATerm();
    }

    /** What one route is called. */
    private String routeName(StaticRoute route) {
        return switch (route) {
            case StaticRoute.AsABound _ -> "derivable";
            case StaticRoute.AsATerm _ -> "exact match";
        };
    }

    /** What one route takes from a guard. */
    private String clauseRoute(StaticRoute route) {
        return switch (route) {
            case StaticRoute.AsABound _ -> "This is a comparison the compiler can reason about. "
                    + "Where a value of this type is constructed from something the compiler can "
                    + "name, such as a parameter or one of its fields, any `guard` whose condition "
                    + "implies this clause lets the compiler prove it.";
            case StaticRoute.AsATerm _ -> "The compiler can compare this clause only as written. "
                    + "Only a `guard` stating the same condition over the same values lets it "
                    + "prove the clause. A related condition, such as the same check over a "
                    + "different field, does not.";
        };
    }

    /** The innermost node of {@code kind} whose span contains {@code offset}, or null. */
    private SyntaxNode enclosing(SyntaxNode node, int offset, SyntaxKind kind) {
        SyntaxNode found = node.kind() == kind ? node : null;
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxNode child && offset >= child.start() && offset < child.end()) {
                SyntaxNode inner = enclosing(child, offset, kind);
                if (inner != null) {
                    found = inner;
                }
            }
        }
        return found;
    }

    /** The definition's first source line, from its first real token (leading comments dropped). */
    private static String signatureLine(String text, SyntaxNode def) {
        SyntaxToken first = firstMeaningfulToken(def);
        if (first == null) {
            return def.text().strip();
        }
        int start = first.start();
        int newline = text.indexOf('\n', start);
        int end = newline < 0 ? def.end() : Math.min(newline, def.end());
        return text.substring(start, end).strip();
    }

    private SyntaxNode declaringDef(SyntaxNode file, String name) {
        for (SyntaxNode def : file.childNodes()) {
            if (def.kind() == SyntaxKind.DATA_DEF || def.kind() == SyntaxKind.BEHAVIOR_DEF
                    || def.kind() == SyntaxKind.FN_DEF) {
                SyntaxToken n = nameToken(def);
                if (spells(n, name)) {
                    return def;
                }
            }
        }
        return null;
    }

    /**
     * The identifier a cursor at {@code offset} is on.
     *
     * <p>Read as the name it spells and asked of that name. The dotted run of identifiers around the
     * cursor is one written name, and {@link WrittenName#partAt} says which of its parts a cursor is
     * on — including where it stops being on one, which is a rule about ends that belongs in one
     * place. This path had a rule of its own twice and it disagreed with the compiler's both times:
     * once by stopping a character early at the end of a name, once by counting the character after
     * a qualifier.
     *
     * <p>What it cannot do is tell {@code up.Amount} from {@code x.field}: one is a name and the
     * other is a field taken off a value, and which it is has to be resolved, which is the thing
     * that is missing whenever this runs. So a dotted run is read as a name, and the boundary inside
     * one is a separator. Said rather than left to be found: this is an approximation the syntax
     * forces, not a second opinion about where a name ends.
     */
    private SyntaxToken identAt(List<SyntaxToken> tokens, SourceLayout lines, int offset) {
        DottedRun run = dottedRun(tokens, offset);
        if (run.parts().isEmpty()) {
            return null;
        }
        WrittenName name = spelledBy(run.parts().get(0), lines);
        for (int i = 1; i < run.parts().size(); i++) {
            name = name.then(spelledBy(run.parts().get(i), lines));
        }
        SourcePos at = lines.placeAt(offset);
        // A run a dot continues is a name the author is still writing, and the end of what is
        // written of it is not the end of the name — the member is what comes next, and a caret
        // waiting for it means neither the qualifier nor the name.
        int part = run.unfinished() ? name.partWithin(at) : name.partAt(at);
        return part < 0 ? null : run.parts().get(part);
    }

    /** The identifiers of one dotted name, and whether a dot carries it past the last of them —
     *  which is what a name being typed looks like and what a written one never does. */
    private record DottedRun(List<SyntaxToken> parts, boolean unfinished) {

        static DottedRun none() {
            return new DottedRun(List.of(), false);
        }
    }

    /** One token's name, where it is written. */
    private static WrittenName spelledBy(SyntaxToken token, SourceLayout lines) {
        return WrittenName.of(token.text(), lines.at(token));
    }

    /**
     * The identifiers of the dotted run the cursor is at, in order, or none where it is at no
     * identifier at all.
     *
     * <p>Generous about the ends, because what a cursor at a boundary means is the name's to say
     * and not this walk's. Two identifiers cannot touch — the grammar puts something between them —
     * so at most one answers.
     */
    private DottedRun dottedRun(List<SyntaxToken> tokens, int offset) {
        int at = -1;
        for (int i = 0; i < tokens.size() && at < 0; i++) {
            SyntaxToken t = tokens.get(i);
            if (t.kind() == SyntaxKind.IDENT && offset >= t.start() && offset <= t.end()) {
                at = i;
            }
        }
        if (at < 0) {
            return DottedRun.none();
        }
        int first = at;
        while (first >= 2 && tokens.get(first - 1).kind() == SyntaxKind.DOT
                && tokens.get(first - 2).kind() == SyntaxKind.IDENT) {
            first -= 2;
        }
        int last = at;
        while (last + 2 < tokens.size() && tokens.get(last + 1).kind() == SyntaxKind.DOT
                && tokens.get(last + 2).kind() == SyntaxKind.IDENT) {
            last += 2;
        }
        List<SyntaxToken> parts = new ArrayList<>();
        for (int i = first; i <= last; i += 2) {
            parts.add(tokens.get(i));
        }
        boolean unfinished = last + 1 < tokens.size()
                && tokens.get(last + 1).kind() == SyntaxKind.DOT;
        return new DottedRun(parts, unfinished);
    }

    /** Every token of {@code root} that is not trivia, in the order they are written — read once
     *  per parse and asked many times, since a rename asks about every place it touches. */
    private List<SyntaxToken> meaningfulTokens(SyntaxNode root) {
        List<SyntaxToken> out = new ArrayList<>();
        meaningfulTokens(root, out);
        return out;
    }

    private void meaningfulTokens(SyntaxNode node, List<SyntaxToken> out) {
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxNode child) {
                meaningfulTokens(child, out);
            } else if (e instanceof SyntaxToken t && !t.isTrivia()) {
                out.add(t);
            }
        }
    }

    private static SyntaxToken firstMeaningfulToken(SyntaxNode node) {
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxToken t && !t.isTrivia()) {
                return t;
            }
            if (e instanceof SyntaxNode child) {
                SyntaxToken inner = firstMeaningfulToken(child);
                if (inner != null) {
                    return inner;
                }
            }
        }
        return null;
    }

    /** The semantic-token legend, in index order. Declared to the client in the server capabilities
     * and referenced by the numbers in {@link #semanticTokens}. */
    public static final List<String> TOKEN_TYPES = List.of(
            "namespace", "type", "typeParameter", "parameter", "variable", "property",
            "function", "keyword", "string", "number", "comment", "operator");

    private static final int T_NAMESPACE = 0;
    private static final int T_TYPE = 1;
    private static final int T_TYPEPARAM = 2;
    private static final int T_PARAMETER = 3;
    private static final int T_VARIABLE = 4;
    private static final int T_PROPERTY = 5;
    private static final int T_FUNCTION = 6;
    private static final int T_KEYWORD = 7;
    private static final int T_STRING = 8;
    private static final int T_NUMBER = 9;
    private static final int T_COMMENT = 10;
    private static final int T_OPERATOR = 11;

    /**
     * The document's semantic tokens as the LSP delta-encoded {@code data} array (five integers per
     * token: {@code deltaLine, deltaStartChar, length, tokenType, tokenModifiers}). Classification
     * reads the CST — an identifier's role (a type, a parameter, a call target) comes from its parent
     * node — which a regex grammar cannot see, so this is where highlighting gains precision over the
     * TextMate grammar. Multi-line tokens (a string literal spanning lines) are dropped, since a
     * semantic token may not cross a line.
     */
    public int[] semanticTokens(String text) {
        return semanticTokens(readingOf(text));
    }

    /** The same, for the document the editor has open at {@code uri}, read once for every
     *  question about it. */
    public int[] semanticTokens(String uri, String text) {
        return semanticTokens(readingOf(uri, text, true));
    }

    private int[] semanticTokens(Reading reading) {
        LineIndex lines = reading.lines();
        SyntaxNode root = reading.root();
        List<int[]> tokens = new ArrayList<>();
        collectTokens(root, lines, tokens);

        int[] data = new int[tokens.size() * 5];
        int prevLine = 0;
        int prevChar = 0;
        int i = 0;
        for (int[] t : tokens) {
            int deltaLine = t[0] - prevLine;
            int deltaChar = deltaLine == 0 ? t[1] - prevChar : t[1];
            data[i++] = deltaLine;
            data[i++] = deltaChar;
            data[i++] = t[2];
            data[i++] = t[3];
            data[i++] = 0;   // no modifiers
            prevLine = t[0];
            prevChar = t[1];
        }
        return data;
    }

    /** Pre-order walk, appending {@code {line, startChar, length, tokenType}} for each classifiable
     * token in source order. */
    private void collectTokens(SyntaxNode node, LineIndex lines, List<int[]> out) {
        collectTokens(node, lines, out, node.kind(), false);
    }

    /**
     * {@code enclosing} is the nearest ancestor that is not a pattern. A pattern says what a value is
     * made of, not what its names are for: the same {@code (a, b)} binds parameters in a lambda's
     * head and locals in a {@code let}, so classification has to see past it.
     *
     * <p>{@code callee} says this node is what an application applies. It cannot be worked out from
     * the parent alone: a qualified callee is a field read, and only its last name is the function —
     * {@code Map.mapValues(f, m)} names a namespace and then a function in it. So it is carried down, to
     * the field a read takes and not to what the read is taken off.
     */
    private void collectTokens(SyntaxNode node, LineIndex lines, List<int[]> out,
                               SyntaxKind enclosing, boolean callee) {
        SyntaxKind outer = isPatternNode(node.kind()) ? enclosing : node.kind();
        boolean seenIdent = false;
        boolean seenChildNode = false;
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxNode child) {
                boolean applied = node.kind() == SyntaxKind.APPLY_EXPR ? !seenChildNode
                        : callee && node.kind() == SyntaxKind.PAREN_EXPR;
                seenChildNode = true;
                collectTokens(child, lines, out, outer, applied);
            } else {
                SyntaxToken token = (SyntaxToken) e;
                int type = classify(token, node.kind(), outer, seenIdent, callee);
                if (token.kind() == SyntaxKind.IDENT) {
                    seenIdent = true;
                }
                if (type < 0) {
                    continue;
                }
                int line = lines.lspLine(token.start());
                if (line != lines.lspLine(token.end())) {
                    continue;   // a semantic token may not span lines
                }
                out.add(new int[]{line, lines.lspColumn(token.start()),
                        token.end() - token.start(), type});
            }
        }
    }

    private static boolean isPatternNode(SyntaxKind k) {
        return k == SyntaxKind.PATTERN_NAME || k == SyntaxKind.PATTERN_TUPLE
                || k == SyntaxKind.PATTERN_CTOR || k == SyntaxKind.PATTERN_RECORD
                || k == SyntaxKind.PATTERN_FIELD;
    }

    /** The token type index for a leaf, or {@code -1} to emit nothing (punctuation, whitespace). */
    private int classify(SyntaxToken token, SyntaxKind parent, SyntaxKind enclosing,
                         boolean afterFirstIdent, boolean callee) {
        SyntaxKind k = token.kind();
        if (k == SyntaxKind.LINE_COMMENT) {
            return T_COMMENT;
        }
        if (k == SyntaxKind.STRING_LIT) {
            return T_STRING;
        }
        if (k == SyntaxKind.INT_LIT || k == SyntaxKind.DECIMAL_LIT) {
            return T_NUMBER;
        }
        if (k == SyntaxKind.TYPEVAR) {
            return T_TYPEPARAM;
        }
        if (isKeyword(k)) {
            return T_KEYWORD;
        }
        if (EditorSymbols.isOperator(k)) {
            return T_OPERATOR;
        }
        if (k == SyntaxKind.IDENT) {
            return classifyIdent(parent, enclosing, afterFirstIdent, callee);
        }
        return -1;   // the punctuation an editor leaves alone, and whitespace
    }

    private int classifyIdent(SyntaxKind parent, SyntaxKind enclosing, boolean afterFirstIdent,
                              boolean callee) {
        // what an application applies: the bare name, or the last name of a qualified one. The
        // qualifier in front of it is not the function and is classified as what it is written as.
        if (callee && (parent == SyntaxKind.VAR_EXPR || parent == SyntaxKind.FIELD_ACCESS)) {
            return T_FUNCTION;
        }
        // a name a pattern binds is a parameter where the pattern is one, and a local otherwise
        if (parent == SyntaxKind.PATTERN_NAME) {
            return enclosing == SyntaxKind.LAMBDA_EXPR || enclosing == SyntaxKind.FN_PARAM
                    || enclosing == SyntaxKind.PARAM ? T_PARAMETER : T_VARIABLE;
        }
        // `{ a }` and `{ a = n }`: the first name is the field read, the second the name it binds
        if (parent == SyntaxKind.PATTERN_FIELD) {
            return afterFirstIdent ? T_VARIABLE : T_PROPERTY;
        }
        return switch (parent) {
            case TYPE_REF, TYPE_ARGS, SUM_BODY, NEWTYPE_BODY, CONSTRUCTS_CLAUSE,
                 ENSURES_ARM,
                 DATA_DEF, NEW_DATA_EXPR, PATTERN_CTOR -> T_TYPE;
            // a `depends on` clause names behaviors, as a composition's stages do
            case BEHAVIOR_DEF, FN_DEF, STAGE, DEPENDS_CLAUSE -> T_FUNCTION;
            case PARAM, FN_PARAM, LAMBDA_EXPR -> T_PARAMETER;
            case FIELD, FIELD_INIT, FIELD_ACCESS, FIELD_GETTER -> T_PROPERTY;
            case MODULE_HEADER, QUALIFIED_NAME, IMPORT_DECL -> T_NAMESPACE;
            default -> T_VARIABLE;
        };
    }

    /** A reserved word, or a contextual one the parse read as a keyword where it stands. */
    private static boolean isKeyword(SyntaxKind k) {
        return k == SyntaxKind.CONTEXTUAL_KW || CstLexer.keywordKinds().contains(k);
    }


    /** The document outline: one symbol per top-level definition, a data type's fields as children. */
    public List<DocumentSymbol> documentSymbols(String text) {
        return readingOf(text).symbols();
    }

    /** The same, for the document the editor has open at {@code uri}, read once for every
     *  question about it. */
    public List<DocumentSymbol> documentSymbols(String uri, String text) {
        return readingOf(uri, text, true).symbols();
    }

    /** The outline of a parsed text, which a {@link Reading} keeps whether or not it keeps the
     *  tree it was read off. */
    private List<DocumentSymbol> outlineOf(SyntaxNode file, LineIndex lines) {
        List<DocumentSymbol> out = new ArrayList<>();
        for (SyntaxNode def : file.childNodes()) {
            switch (def.kind()) {
                case DATA_DEF -> out.add(dataSymbol(lines, def));
                case BEHAVIOR_DEF -> symbol(lines, def, DocumentSymbol.INTERFACE).ifPresent(out::add);
                case FN_DEF -> symbol(lines, def, DocumentSymbol.FUNCTION).ifPresent(out::add);
                default -> { /* module header, imports, error nodes */ }
            }
        }
        return out;
    }

    private DocumentSymbol dataSymbol(LineIndex lines, SyntaxNode def) {
        SyntaxToken name = nameToken(def);
        List<DocumentSymbol> fields = new ArrayList<>();
        def.child(SyntaxKind.PRODUCT_BODY).ifPresent(body -> {
            for (SyntaxNode member : body.childNodes()) {
                if (member.kind() == SyntaxKind.FIELD) {
                    SyntaxToken fieldName = nameToken(member);
                    if (fieldName != null) {
                        fields.add(new DocumentSymbol(fieldName.text(), DocumentSymbol.FIELD,
                                nodeRange(lines, member), tokenRange(lines, fieldName), List.of()));
                    }
                }
            }
        });
        String label = name != null ? name.text() : "?";
        Range selection = name != null ? tokenRange(lines, name) : nodeRange(lines, def);
        return new DocumentSymbol(label, DocumentSymbol.CLASS, nodeRange(lines, def), selection, fields);
    }

    private Optional<DocumentSymbol> symbol(LineIndex lines, SyntaxNode def, int kind) {
        SyntaxToken name = nameToken(def);
        if (name == null) {
            return Optional.empty();
        }
        return Optional.of(new DocumentSymbol(name.text(), kind,
                nodeRange(lines, def), tokenRange(lines, name), List.of()));
    }

    private static SyntaxToken nameToken(SyntaxNode node) {
        for (SyntaxElement e : node.children()) {
            if (e instanceof SyntaxToken t && t.kind() == SyntaxKind.IDENT) {
                return t;
            }
        }
        return null;
    }

    private Range nodeRange(LineIndex lines, SyntaxNode node) {
        return range(lines, node.start(), node.end());
    }

    private Range tokenRange(LineIndex lines, SyntaxToken token) {
        return range(lines, token.start(), token.end());
    }

    /** Every diagnostic the compile error carries, each as its own editor marker — a compile stops at
     * the first error, but a pass that finds several at once (each failing {@code example} row) is
     * squiggled row by row rather than collapsed onto the first. */
    private List<LspDiagnostic> fromCompile(String text, SourceLayout laidOut, CompileException e) {
        if (e.diagnostic() != null) {
            List<LspDiagnostic> out = new ArrayList<>();
            for (Diagnostic d : e.diagnostics()) {
                out.add(fromDiagnostic(text, laidOut, d));
            }
            return Collections.unmodifiableList(out);
        }
        return List.of(new LspDiagnostic(theHeadOfTheDocument(), LspDiagnostic.ERROR, null,
                cleanMessage(e.getMessage())));
    }

    /**
     * An LSP diagnostic from a structured {@link Diagnostic} for a document read on its own:
     * everything it points at is in that document, so it is its own published source.
     *
     * <p>No linked locations. A link is a URI, and a document compiled from its text alone has none
     * to give — the workspace path is where a marker can point somewhere the editor can open.
     */
    private LspDiagnostic fromDiagnostic(String text, SourceLayout laidOut, Diagnostic d) {
        // The document itself is what this route is reading, and it is the only thing that knows:
        // the compile behind it read this text without a name for it, so a report from that parse
        // has real numbers and no file. Left unsaid, the marker fell to the head of the document.
        return project(d, ReportContext.ofTheTextItself(
                        new SourceContext(null, text, laidOut)),
                _ -> laidOut, id -> null);
    }

    /**
     * One diagnostic as the file {@code publishedUri} reads it: the range is the place it points at
     * in that file, and every other place it points at becomes a linked location.
     *
     * <p>Which region is the range depends on which file is asking. A problem written in two of them
     * is published in both, and on the second the primary region is the one that is elsewhere — so
     * the two change places rather than the second file getting a marker on a line that has nothing
     * to do with it.
     *
     * @param context what the editor answers for this report: the file it lists it under, and the
     *        document it is reading — which is the one thing that knows which text a report parsed
     *        out of an unsaved buffer is in
     * @param texts how the documents this is reading are laid out, for turning the places in them
     *        into ranges — asked of each place, because a report written in two files points at two
     *        of them and a place read against the other file's layout is a place in nothing
     * @param uriOf the editor's name for a source, null when it has none to link to
     */
    private LspDiagnostic project(Diagnostic d, ReportContext context, SourceLayouts texts,
                                  java.util.function.Function<String, String> uriOf) {
        String message = DiagnosticRenderer.body(d, EDITOR_LANGUAGE);
        if (d.diff() != null) {
            message = message + " (expected " + d.diff().expectedType()
                    + ", but was " + d.diff().actualType() + ")";
        }
        int severity = d.severity() == souther.compiler.diag.Severity.WARNING
                ? LspDiagnostic.WARNING : LspDiagnostic.ERROR;
        DiagnosticView view = DiagnosticView.of(d, context);
        List<LspDiagnostic.Related> related = new ArrayList<>();
        // A label with nothing to point at joins the message. An editor's related information is a
        // location, and there is no location — the clause is in a module this workspace has no file
        // for. It used to be given `publishedUri` and the numbers it was read at, which made a link
        // the author could follow into an unrelated line of their own file.
        //
        // What an unlabelled related entry says stays the message as it was. Those sentences are
        // about code somewhere else, and an entry that borrowed them would show them as the note on
        // a location they say nothing about.
        String aboutTheDiagnostic = message;
        for (DiagnosticView.Unquotable said : view.unquotable()) {
            message = message + " " + DiagnosticRenderer.saidAbout(said, EDITOR_LANGUAGE);
        }
        for (Shown other : view.others()) {
            SourceId source = sourceOf(other.spot());
            String uri = source == null ? null : uriOf.apply(source.value());
            if (uri == null || texts.of(other.spot().region().start()) == null) {
                continue;   // nothing the editor could open, so nothing to link to
            }
            related.add(new LspDiagnostic.Related(uri, rangeOfRegion(texts, other.spot().region()),
                    other instanceof Shown.ALabel(Spot _, souther.compiler.diag.msg.Message said)
                            ? DiagnosticRenderer.qualified(
                                    Messages.render(said, EDITOR_LANGUAGE),
                                    other.spot().region().start(), EDITOR_LANGUAGE)
                            : aboutTheDiagnostic));
        }
        Range range = view.anchor()
                .map(shown -> rangeOfRegion(texts, shown.spot().region()))
                .orElseGet(Analyzer::theHeadOfTheDocument);
        return new LspDiagnostic(range, severity, d.code(), message, tagsOf(d), related);
    }

    /** What an editor should do with a diagnostic's range beyond marking it. An unused import names
     * text that is there and does nothing, so the name is faded rather than only listed. */
    private static List<Integer> tagsOf(Diagnostic d) {
        return "E1922".equals(d.code()) ? List.of(LspDiagnostic.UNNECESSARY) : List.of();
    }

    /** The document a spot is in, or none where it is in a text this workspace cannot name. */
    private static SourceId sourceOf(Spot spot) {
        return switch (spot) {
            case Spot.InSource in -> in.place().source();
            case Spot.InTextBeingRead(souther.compiler.diag.TextBeingRead text, UnnamedRegion _) ->
                    text.identity().orElse(null);
        };
    }

    private Range rangeOfRegion(SourceLayouts texts, Region r) {
        return new Range(position(texts, r.start()), position(texts, r.end()));
    }

    /** Where an editor puts a marker for something with no place of its own: the head of the
     *  document, which is where a reader looks when nothing points anywhere. */
    private static Range theHeadOfTheDocument() {
        Position origin = new Position(0, 0);
        return new Range(origin, origin);
    }

    /** Where a place sits in the text it is in, as a 0-based LSP position. */
    private Position position(SourceLayouts texts, SourcePos p) {
        PhysicalPos sits = texts == null ? null : texts.resolve(p);
        if (sits == null) {
            return new Position(0, 0);
        }
        return new Position(Math.max(0, sits.line() - 1), Math.max(0, sits.column() - 1));
    }

    /**
     * The documents this server is holding, laid out — what turns a place in an answer into
     * somewhere an editor can put a marker.
     *
     * <p>Read off the graph as it now stands. Which document a place is in is the place's own to
     * say, so this is asked of that rather than of a file name the caller worked out; a place in a
     * text this server has no document for is nowhere it could scroll to. What a document is laid
     * out as is asked once for each document a request reaches ({@link #laidOut}), so a hundred
     * places in a closed file the compile does not hold lay it out once and not a hundred times.
     */
    private SourceLayouts textsOf(ModuleGraph graph) {
        Map<String, SourceLayout> asked = new HashMap<>();
        return place -> {
            if (!(place.quotedFrom()
                    instanceof QuotedFrom.ASourceThisCompileHolds(SourceId document))) {
                return null;
            }
            return asked.computeIfAbsent(document.value(), uri -> graph.text(uri) == null ? null
                    : laidOut(uri, readingOf(graph, uri)));
        };
    }

    private Range range(LineIndex lines, int startOffset, int endOffset) {
        return new Range(
                new Position(lines.lspLine(startOffset), lines.lspColumn(startOffset)),
                new Position(lines.lspLine(endOffset), lines.lspColumn(endOffset)));
    }

    /** Strips the {@code line:col} and {@code Ennnn:} prefixes the compiler's message carries, since
     * the LSP conveys the position through the range and the code through its own field. */
    private static String cleanMessage(String message) {
        String m = message.replaceFirst("^\\d+:\\d+ ", "");
        m = m.replaceFirst("^[A-Z]\\d+: ", "");
        return m;
    }
}
