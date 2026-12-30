package souther.compiler.query;

import souther.compiler.ast.Ast;
import souther.compiler.ast.Hir;
import souther.compiler.check.ARecursion;
import souther.compiler.check.BehaviorAnswers;
import souther.compiler.check.CallPassage;
import souther.compiler.check.ConstructionsShownToHold;
import souther.compiler.core.Core;
import souther.compiler.check.BehaviorBodies;
import souther.compiler.check.Boundary;
import souther.compiler.check.BoundaryConstraints;
import souther.compiler.check.Clause;
import souther.compiler.check.ClauseDischarge;
import souther.compiler.check.ClauseLocations;
import souther.compiler.check.DeclarationAccess;
import souther.compiler.check.DeclarationCitations;
import souther.compiler.check.DeclarationKind;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.DeclarationLocations;
import souther.compiler.check.DeclarationMeaning;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.DeclarationReadings;
import souther.compiler.check.DeclaredNames;
import souther.compiler.check.EnumerationListings;
import souther.compiler.check.NewtypeInners;
import souther.compiler.check.Normalized;
import souther.compiler.check.ProductSpreads;
import souther.compiler.check.ListedCases;
import souther.compiler.check.PublishedDeclarationResult;
import souther.compiler.check.PublishedDeclarations;
import souther.compiler.stdlib.Stdlib;
import souther.compiler.check.EffectiveFieldTypes;
import souther.compiler.check.FieldBindings;
import souther.compiler.check.FieldExpansion;
import souther.compiler.check.FieldLayout;
import souther.compiler.check.ExpandedClauseLookup;
import souther.compiler.check.ExpandedClauseResult;
import souther.compiler.check.ExpandedClauses;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.GoverningInvariant;
import souther.compiler.check.InvariantSettled;
import souther.compiler.check.InvariantStatements;
import souther.compiler.check.SettledInvariant;
import souther.compiler.check.SumCases;
import souther.compiler.check.TypeOps;
import souther.compiler.check.Cardinality;
import souther.compiler.check.CardinalityPremise;
import souther.compiler.check.TypeCardinality;
import souther.compiler.check.Unwrapping;
import souther.compiler.check.UninhabitableTypes;
import souther.compiler.check.ReachedValueLocations;
import souther.compiler.check.ClauseHelpers;
import souther.compiler.check.ClausesForDischarge;
import souther.compiler.check.ClosedImports;
import souther.compiler.check.ExecutableInvariants;
import souther.compiler.check.InliningPolicy;
import souther.compiler.check.Unanswerable;
import souther.compiler.check.InvariantChecker;
import souther.compiler.check.DerivedSymbols;
import souther.compiler.check.ResolvedSymbols;
import souther.compiler.check.Sig;
import souther.compiler.check.StandingSignature;
import souther.compiler.core.ValueShape;
import souther.compiler.diag.Citation;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.DiagnosticPlace;
import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.Region;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.MaterialisationSite;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * What each declaration becomes before anything is checked against it, one achievement to a rung:
 * the clauses it wrote expanded to the rules they state ({@link Settling}), the constructions in
 * those clauses written as constructions ({@link NormalizedDeclarations}), and a product's boundary
 * representation read off its declared shape ({@link DerivedDeclarations}).
 *
 * <p>Three rungs and not one, because the three have different preconditions and a reader wants
 * different ones. Normalizing is declaration-local and is answered for every declaration a module
 * writes; deriving a representation reads what the fields name, and a product one of whose fields
 * names no type has none. So a declaration is read as the normalized one whether or not a
 * representation came out — the answers a reader gets do not turn on a question it did not ask.
 *
 * <p>These used to be passes over a whole module in a fixed order, and getting that order wrong was
 * its own class of defect. Here the order is not written anywhere: each answer names what it reads,
 * and reading it is what makes it happen first.
 */
public final class Shapes {

    private Shapes() {}


    /**
     * A module with every invariant clause saying the rule it states — the form each declaration is
     * read from, before what one of them wrote is normalized.
     *
     * <p>Not what a later stage reads. This is what {@link NormalizedDeclarations} works its answers
     * out from, and a mistake reached here is a mistake in the module rather than in any one
     * declaration: the settling reads every declaration to answer about each.
     *
     * <p>Which clauses govern a declaration is a separate question and is not answered here:
     * a clause of a type this one spreads stays that type's, and
     * {@link souther.compiler.check.TypeOps#expandedInvariants} composes them where one is asked
     * for.
     *
     * <p>Settling substitutes what the modules this one imports publish to it, as lowering a body
     * does. The dependency runs the other way from the rest of this file — a shape reaching into
     * bodies — and it is the imported module's bodies it reaches, never this one's: what a module
     * imports is read off its resolved form, so nothing here is asked through itself.
     */
    record Settling(String name, ModuleReading reading) implements Key<InvariantSettled> {

        Settling(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<InvariantSettled> compute(Db db) {
            // The module to expand, which is the resolved one where its values are well founded.
            // Everything below here expands a body of it.
            Answer<souther.compiler.check.Expandable> expandable =
                    db.ask(new Expandable(name, reading));
            if (!expandable.present()) {
                return Answer.absent();
            }
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            if (!scope.present()) {
                return Answer.absent();
            }
            try {
                List<Report> reports = new ArrayList<>();
                InvariantSettled settled = InvariantSettled.settle(expandable.value(), scope.value(),
                        declarationKinds(db), Bodies.publishedTo(db, name),
                        refused -> reports.addAll(Report.of(refused)));
                return Answer.of(settled, reports);
            } catch (CompileException e) {
                return Answer.absent(e);
            }
        }
    }

    /** Whether settling the clauses of a module refused none of them. Apart from {@link Settling},
     *  so that what reads this and no more is not answered again whenever a clause is edited. */
    record NoClauseIsRefused(String name) implements Key<Boolean> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Boolean> compute(Db db) {
            return Answer.of(!db.ask(new Settling(name)).hasError());
        }
    }

    /**
     * The module, where a body of it may be expanded — which is where no value of it is defined in
     * terms of itself.
     *
     * <p>A value is substituted at each of its references (ADR-0072), so one that reaches itself is
     * substituted into itself and there is no body to reach the end of. Everything that expands a body
     * of this module needs that to be false, and needs to know before it expands anything: left until
     * the expansion runs out of stack, what comes back names a nesting the author did not write.
     *
     * <p>It hands over the module rather than answering whether. The rule used to be checked wherever
     * an expansion table was built, which is eleven places in a compile, so the refusal was raised by
     * whichever of them ran first — from inside whatever question that was, which passed it on as a
     * failure of its own. Answering whether moved the problem rather than removing it: three questions
     * read the module and expand it, each said the condition over again, and one of them said it and
     * two did not. A condition a reader has to remember is a condition a reader can forget.
     *
     * <p>So there is one thing to ask for and it is the thing they want. A question that expands a
     * body asks for a module to expand and gets one or gets nothing; there is no answer here that
     * hands over a module without having checked it, and nothing left to remember beside it.
     *
     * <p>What it answers with says so. The check is {@link souther.compiler.check.Expandable#check},
     * which is the only way to that state, so this question is where the check is asked for and not
     * where it is remembered.
     *
     * <p>Read off the resolved module, which is the earliest form that says what each name denotes —
     * and what a name denotes is what decides whether it is an edge at all.
     */
    public record Expandable(String name, ModuleReading reading)
            implements Key<souther.compiler.check.Expandable> {

        public Expandable(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<souther.compiler.check.Expandable> compute(Db db) {
            Answer<Hir.Module> resolved = db.ask(new Names.Resolved(name, reading));
            if (!resolved.present()) {
                return Answer.absent();
            }
            Answer<ClosedImports> imported =
                    db.ask(new Bodies.ImportedDefinitions(name, InliningPolicy.FULL));
            try {
                return Answer.of(souther.compiler.check.Expandable.check(resolved.value(),
                        imported.present()
                                ? imported.value() : ClosedImports.none(InliningPolicy.FULL),
                        db.ask(new Front.Library()).value()));
            } catch (CompileException e) {
                return Answer.absent(e);
            }
        }
    }

    /**
     * One declaration with the boundary representation derived for it.
     *
     * <p>Its own question, so its failure is the named declaration's and not the ones beside it: a
     * product whose field names no type costs itself this answer and costs the rest nothing. A
     * module still derives its declarations together, and this is read through that, so what it
     * depends on is still the module — what it is about is the one declaration.
     *
     * <p>What a later stage resolves a type to is {@link NormalizedDef}, which is answered for every
     * declaration. This is what a reader asking how a value of one crosses is answered from.
     */
    public record DerivedDef(TypeKey named) implements Key<souther.compiler.check.Derived.Def> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<souther.compiler.check.Derived.Def> compute(Db db) {
            Answer<Map<String, souther.compiler.check.Derived.Def>> defs =
                    db.ask(new DerivedDeclarations(named.module()));
            if (!defs.present()) {
                return Answer.absent();
            }
            souther.compiler.check.Derived.Def def = defs.value().get(named.name());
            return def == null ? Answer.absent() : Answer.of(def);
        }
    }

    /**
     * How the alternatives {@code type} names travel at a boundary: which cases the boundary
     * descends to, and whether the set of them is a bare tag or a discriminated object.
     * {@code type} is a named sum's own reference or a behavior's answer union — the two are one
     * question asked of two spellings (spec §sum-discrimination) and answered by one call either
     * way, {@link Boundary#of}.
     *
     * <p>Asked here rather than by whoever wants the answer, so that the call is made once for a
     * type however many readers ask about it — a program's assembler among them, which reads this
     * rather than calling {@link Boundary#of} itself.
     */
    public record TypeAlternatives(String moduleName, Type type) implements Key<Boundary.Alternatives> {
        @Override
        public String module() {
            return moduleName;
        }

        @Override
        public Answer<Boundary.Alternatives> compute(Db db) {
            return Answer.of(Boundary.of(type, declarationKinds(db), sumCases(db)));
        }
    }

    /**
     * A module's declarations by name, each with the constructions in its clauses written as
     * constructions.
     *
     * <p>This is where a newtype construction written {@code 金額(500)} becomes the construction it
     * is. A construction reaching an invariant through a helper is written in that helper's body,
     * which this module has not desugared yet, so normalizing here rather than with the bodies is
     * what leaves one spelling for every check over an invariant to read.
     *
     * <p><b>The one producer of the normalized form.</b> What reads a declaration and what derives a
     * representation for one are both answered from this, so a declaration is written one way
     * whichever of them is asking. Worked out again by either, the two would be two producers of one
     * form and a declaration could come back from them differently.
     *
     * <p>A declaration at a time, so what is wrong with one clause is wrong with the declaration
     * that wrote it. Every declaration is worked out whether or not the one before it came out —
     * stopping at the first would leave the declarations after it without an answer, and each of
     * them owns what it has to say.
     */
    public record NormalizedDeclarations(String name)
            implements Key<Map<String, souther.compiler.check.Normalized.Def>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.check.Normalized.Def>> compute(Db db) {
            Answer<InvariantSettled> settling = db.ask(new Settling(name));
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            if (!settling.present() || !scope.present()) {
                return Answer.absent();
            }
            Map<String, souther.compiler.check.Normalized.Def> out = new LinkedHashMap<>();
            for (InvariantSettled.Def def : settling.value().defs()) {
                out.put(def.name(),
                        souther.compiler.check.Normalized.Def.of(def, declarationNewtypes(db)));
            }
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * One normalized declaration, asked for by name.
     *
     * <p>What the registry a reader of declarations is answered from reads. Its own key so that a
     * reader wanting one declaration depends on that declaration, the way {@link DerivedDef} does.
     */
    public record NormalizedDef(TypeKey named)
            implements Key<souther.compiler.check.Normalized.Def> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<souther.compiler.check.Normalized.Def> compute(Db db) {
            Answer<Map<String, souther.compiler.check.Normalized.Def>> defs =
                    db.ask(new NormalizedDeclarations(named.module()));
            if (!defs.present()) {
                return Answer.absent();
            }
            souther.compiler.check.Normalized.Def def = defs.value().get(named.name());
            return def == null ? Answer.absent() : Answer.of(def);
        }
    }

    /**
     * What a declaration that wears one value wraps, or nothing where it wears none.
     *
     * <p>Read off the declaration with its names resolved, which is the lowest rung that can answer:
     * what the one value is, is a written type denoting something, and denoting is what resolution
     * decides. Nothing above it is asked — what the declaration says is worked out further up and
     * takes its clauses with it, and a reader wanting what a name wraps does not mean any of that.
     *
     * <p><b>Whether it wears one is asked first, and is asked of the index.</b> A declaration that
     * wears none is answered without the resolved declaration being read at all, so the readers that
     * ask this of ordinary products — which is most of the asking — depend on nothing that moves
     * when a declaration does.
     *
     * <p>Its own {@code value} field and not the fields it reaches. A newtype is written as one type
     * under a name, so the one value is the field its own declaration carries; read through what a
     * spread brings in, this would answer for a product whose fields happened to include one called
     * {@code value}.
     */
    public record NewtypeInnerOf(TypeKey named) implements Key<Type> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<Type> compute(Db db) {
            Answer<Boolean> wearsOne = db.ask(new Names.DeclarationIsNewtype(named));
            if (!wearsOne.present() || !wearsOne.value()) {
                return Answer.absent();
            }
            Answer<Hir.Def> declared = db.ask(new Names.ResolvedDeclaration(named));
            if (!declared.present() || !(declared.value() instanceof Hir.Data data)) {
                return Answer.absent();
            }
            // Written as a newtype and with nothing to wrap: the name its one value was written as
            // denotes nothing. Reported where it is written, and answered here as no inner rather
            // than as a type nothing said.
            Type inner = NewtypeInners.innerOf(data);
            return inner == null ? Answer.absent() : Answer.of(inner);
        }
    }

    /**
     * What any declaration that wears one value wraps, for a reader working out how far a name goes.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on what the declarations it asks about wrap and on nothing else they
     * say — so a line moving above one, or a clause of one being rewritten, reaches no reader of
     * this.
     *
     * <p>What the language declares is not answered here and does not have to be: the library
     * declares sums and units and no product at all, which is what {@code DeclarationMeaning}
     * refuses to publish half of and what a test of this holds it to.
     */
    public static NewtypeInners newtypeInners(Db db) {
        return new NewtypeInners() {
            @Override
            public Type of(TypeKey declaration) {
                Answer<Type> inner = db.ask(new NewtypeInnerOf(declaration));
                return inner.present() ? inner.value() : null;
            }

            /**
             * The compilation's answer for the name {@code type} wears, where it wears one. A name
             * that wraps nothing is its own terminal, and is answered without asking what its
             * module's chains end in.
             */
            @Override
            public Type terminal(Type type) {
                if (!(type instanceof Type.Ref ref && ref.name() instanceof TypeSymbol.AtModule worn)
                        || of(worn.key()) == null) {
                    return type;
                }
                Answer<Type> terminal = db.ask(new NewtypeTerminalOf(worn.key()));
                // A name that wraps something has an answer whenever its module has declarations,
                // and the module has them because the name was found wrapping something there. The
                // walk is the same answer reached one name at a time.
                return terminal.present() ? terminal.value() : NewtypeInners.super.terminal(type);
            }
        };
    }

    /**
     * What every newtype a module declares is left as once the names are off: the terminal of the
     * spine each one starts.
     *
     * <p><b>One answer for the module, and one step out of it.</b> The chains inside a module are
     * followed here, each name once, so a module of {@code n} names stacked on each other costs
     * {@code n} steps rather than one walk per name. Where a chain leaves the module this asks
     * {@link NewtypeTerminalOf} of the name it reaches and stops: what lies past that name is the
     * other module's answer, and a module asks only the modules it names directly, as
     * {@link Linkages.Provided} does.
     *
     * <p>Answered as the walk answers it, a cycle included. The walk stops on the first name it
     * has already worn, so a name on a cycle is its own terminal and a name before one ends at the
     * name it enters the cycle by.
     */
    public record NewtypeTerminals(String name) implements Key<Map<TypeKey, Type>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeKey, Type>> compute(Db db) {
            Answer<DeclaredNames.Index<Ast.Def>> declared = db.ask(new Names.Declarations(name));
            if (!declared.present()) {
                return Answer.absent();
            }
            List<TypeKey> newtypes = new ArrayList<>();
            declared.value().declarations().forEach((named, def) -> {
                if (def instanceof Ast.Data data && data.newtype()) {
                    newtypes.add(new TypeKey(name, named));
                }
            });
            return Answer.of(Ordered.map(within(name, newtypes, newtypeInners(db), elsewhere -> {
                Answer<Type> terminal = db.ask(new NewtypeTerminalOf(elsewhere));
                return terminal.present() ? terminal.value() : null;
            })));
        }

        /**
         * The terminal of every name in {@code newtypes} that wraps something, reading what each
         * name of {@code module} wraps once.
         *
         * <p>{@code elsewhere} answers for a name of another module the way this answers for one of
         * this, or null where it wraps nothing.
         */
        static Map<TypeKey, Type> within(String module, List<TypeKey> newtypes, NewtypeInners inners,
                                         Function<TypeKey, Type> elsewhere) {
            Map<TypeKey, Type> terminals = new LinkedHashMap<>();
            for (TypeKey start : newtypes) {
                if (terminals.containsKey(start)) {
                    continue;
                }
                // The names this walk has taken off and not yet answered for, each with what it
                // wraps, and where on the walk each was taken off.
                List<TypeKey> taken = new ArrayList<>();
                List<Type> wraps = new ArrayList<>();
                Map<TypeKey, Integer> takenAt = new HashMap<>();
                TypeKey at = start;
                // The name at `at` as the name before it wrapped it; nothing before the start.
                Type reached = null;
                Type terminal;
                while (true) {
                    Type answered = terminals.get(at);
                    if (answered != null) {
                        terminal = answered;
                        break;
                    }
                    Integer worn = takenAt.get(at);
                    if (worn != null) {
                        // Back round to a name this walk wore. Each name on the cycle is its own
                        // terminal, written as the name before it on the cycle wraps it; the names
                        // before the cycle end where they entered it.
                        int last = taken.size() - 1;
                        for (int i = worn; i <= last; i++) {
                            terminals.put(taken.get(i), wraps.get(i == worn ? last : i - 1));
                        }
                        taken.subList(worn, taken.size()).clear();
                        terminal = reached;
                        break;
                    }
                    Type inner = inners.of(at);
                    if (inner == null) {
                        terminal = reached;
                        break;
                    }
                    takenAt.put(at, taken.size());
                    taken.add(at);
                    wraps.add(inner);
                    if (!(inner instanceof Type.Ref ref
                            && ref.name() instanceof TypeSymbol.AtModule next)) {
                        terminal = inner;
                        break;
                    }
                    if (!next.key().module().equals(module)) {
                        Type there = elsewhere.apply(next.key());
                        terminal = there != null ? there : inner;
                        break;
                    }
                    at = next.key();
                    reached = inner;
                }
                for (TypeKey name : taken) {
                    terminals.put(name, terminal);
                }
            }
            return terminals;
        }
    }

    /**
     * What one newtype is left as once the names are off, read off its module's
     * {@link NewtypeTerminals}. A reader depends on this one name's answer, so another chain of the
     * module moving reaches it only if this one moved too.
     */
    public record NewtypeTerminalOf(TypeKey named) implements Key<Type> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<Type> compute(Db db) {
            Answer<Map<TypeKey, Type>> terminals = db.ask(new NewtypeTerminals(named.module()));
            if (!terminals.present()) {
                return Answer.absent();
            }
            Type terminal = terminals.value().get(named);
            return terminal == null ? Answer.absent() : Answer.of(terminal);
        }
    }

    /**
     * What a value of a sum can be, for a reader ordering it, counting its places or writing how it
     * crosses — each answered once for the sum.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on the sums it asks about and on nothing else: each is answered by
     * {@link SumCasesOf}, and the cases under it are that answer's to read.
     */
    public static SumCases sumCases(Db db) {
        return sum -> {
            Answer<SumCases.Cases> cases = db.ask(new SumCasesOf(sum));
            return cases.present() ? cases.value() : null;
        };
    }

    /**
     * The leaf cases a value of one sum can be, and whether every one of them is a unit.
     *
     * <p>The descent is made inside this one answer and not out of the answers for the sums under
     * it. A sum may reach itself, which is refused where it is written and has to come back here;
     * asked as one answer of another, it would be a cycle of the compilation's answers instead.
     *
     * <p>Absent where the name is not a sum, which is the one thing it can be asked of.
     */
    public record SumCasesOf(TypeSymbol.AtModule sum) implements Key<SumCases.Cases> {
        @Override
        public String module() {
            return sum.module();
        }

        @Override
        public Answer<SumCases.Cases> compute(Db db) {
            SumCases.Cases cases = SumCases.asWritten(declarationKinds(db), listedCases(db))
                    .of(sum);
            return cases == null ? Answer.absent() : Answer.of(cases);
        }
    }

    /**
     * Which enumerations list a unit value among their cases, for a reader working out what orders
     * it — each answered once for the value's module.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on the values it asks about and on nothing else: each is answered
     * by {@link EnumerationsListing}.
     */
    public static EnumerationListings enumerationListings(Db db) {
        return value -> {
            Answer<Set<TypeSymbol>> listing = db.ask(new EnumerationsListing(value.key()));
            return listing.present() ? listing.value() : Set.of();
        };
    }

    /**
     * Every enumeration a module declares, by each value it lists.
     *
     * <p><b>One answer for the module, and one value read off it.</b> What lists a value is read
     * off every sum of the value's module, so working it out is one walk of the module whichever
     * value it is for. Walked here once, and a reader depends on {@link EnumerationsListing} of the
     * value it asks about — so a sum of the module moving reaches a reader only where what lists
     * that reader's value moved with it.
     */
    public record EnumerationsListingIn(String name)
            implements Key<Map<TypeKey, Set<TypeSymbol>>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeKey, Set<TypeSymbol>>> compute(Db db) {
            Answer<List<String>> declared = db.ask(new Names.NamesDeclaredIn(name));
            if (!declared.present()) {
                return Answer.absent();
            }
            return Answer.of(TypeOps.enumerationsListing(name, declared.value(),
                    declarationKinds(db), sumCases(db)));
        }
    }

    /**
     * Which enumerations list one value, read off its module's {@link EnumerationsListingIn}. A
     * value no enumeration lists is answered as none, which is an answer: absent is a module with
     * no declarations to read.
     */
    public record EnumerationsListing(TypeKey named) implements Key<Set<TypeSymbol>> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<Set<TypeSymbol>> compute(Db db) {
            Answer<Map<TypeKey, Set<TypeSymbol>>> listing =
                    db.ask(new EnumerationsListingIn(named.module()));
            if (!listing.present()) {
                return Answer.absent();
            }
            return Answer.of(listing.value().getOrDefault(named, Set.of()));
        }
    }

    /**
     * Whose canonical reading each newtype a module declares is read as
     * ({@link DeclarationReadings#ownerOf}): its own, or the reading of the name beneath it where
     * both write nothing.
     *
     * <p>One answer for the module and one step out of it, for the reason {@link NewtypeTerminals}
     * is: the chains inside a module are followed here, each name once, and where one leaves the
     * module this asks {@link ReadingOwnerOf} of the name it reaches and stops.
     *
     * <p>A name read as itself is answered as that and not as a name: the one it is read as is the
     * name its reader already holds, so nothing here makes an identity out of an address. A name
     * read as another is answered with the name a declaration was written wearing.
     *
     * <p>A walk that comes back round to a name it took leaves every name it took read as itself.
     * Nothing on a ring is beneath the others, and a reading entered at one name of it stops at a
     * different name from a reading entered at the next.
     */
    public record ReadingOwners(String name) implements Key<Map<TypeKey, ReadAs>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeKey, ReadAs>> compute(Db db) {
            Answer<DeclaredNames.Index<Ast.Def>> declared = db.ask(new Names.Declarations(name));
            if (!declared.present()) {
                return Answer.absent();
            }
            List<TypeKey> newtypes = new ArrayList<>();
            declared.value().declarations().forEach((named, def) -> {
                if (def instanceof Ast.Data data && data.newtype()) {
                    newtypes.add(new TypeKey(name, named));
                }
            });
            return Answer.of(Ordered.map(within(name, newtypes, worn -> wornOver(db, worn),
                    elsewhere -> {
                        Answer<ReadAs> owner = db.ask(new ReadingOwnerOf(elsewhere.key()));
                        return owner.present() && owner.value()
                                instanceof ReadAs.TheNameBeneath(TypeSymbol.AtModule beneath)
                                ? beneath : elsewhere;
                    })));
        }

        /**
         * What each name in {@code newtypes} is read as, reading what each name of {@code module} is
         * worn over once.
         *
         * <p>{@code wornOver} answers the newtype that writes nothing a name is worn over, where the
         * name writes nothing either, and null where that is not so. {@code elsewhere} answers for a
         * name of another module what it is read as, itself included.
         */
        static Map<TypeKey, ReadAs> within(
                String module, List<TypeKey> newtypes,
                Function<TypeKey, TypeSymbol.AtModule> wornOver,
                Function<TypeSymbol.AtModule, TypeSymbol.AtModule> elsewhere) {
            Map<TypeKey, ReadAs> readAs = new LinkedHashMap<>();
            // The names a walk left read as themselves because it went round a ring. A later walk
            // reaching one of those is in the same place, and taking the name for an owner would
            // share a reading with a ring depending on which walk came first.
            Set<TypeKey> unshared = new HashSet<>();
            for (TypeKey start : newtypes) {
                if (readAs.containsKey(start)) {
                    continue;
                }
                // The names this walk passed over, each read as the reading beneath it, and every
                // name it stood at.
                List<TypeKey> taken = new ArrayList<>();
                Set<TypeKey> walked = new HashSet<>();
                TypeKey at = start;
                // The name `at` was reached wearing, from the name worn over it; none at the start.
                TypeSymbol.AtModule reached = null;
                TypeSymbol.AtModule owner = null;
                boolean ring = false;
                while (true) {
                    if (unshared.contains(at) || !walked.add(at)) {
                        ring = true;
                        break;
                    }
                    ReadAs answered = readAs.get(at);
                    if (answered instanceof ReadAs.TheNameBeneath(TypeSymbol.AtModule lentFrom)) {
                        owner = lentFrom;
                        break;
                    }
                    if (answered != null) {
                        owner = reached;
                        break;
                    }
                    TypeSymbol.AtModule beneath = wornOver.apply(at);
                    if (beneath == null) {
                        readAs.put(at, new ReadAs.Itself());
                        owner = reached;
                        break;
                    }
                    taken.add(at);
                    if (!beneath.key().module().equals(module)) {
                        owner = elsewhere.apply(beneath);
                        break;
                    }
                    at = beneath.key();
                    reached = beneath;
                }
                if (ring) {
                    // Round a ring: no reading beneath is the same reading as any of these.
                    walked.forEach(each -> readAs.put(each, new ReadAs.Itself()));
                    unshared.addAll(walked);
                } else if (owner != null) {
                    for (TypeKey each : taken) {
                        readAs.put(each, new ReadAs.TheNameBeneath(owner));
                    }
                }
            }
            return readAs;
        }

        /** {@link DeclarationReadings#wornOverWritingNothing}, asked of the store. */
        private static TypeSymbol.AtModule wornOver(Db db, TypeKey named) {
            return DeclarationReadings.wornOverWritingNothing(named,
                    each -> db.ask(new MeaningOf(each)).value(),
                    each -> {
                        Answer<Type> inner = db.ask(new NewtypeInnerOf(each));
                        return inner.present() ? inner.value() : null;
                    });
        }
    }

    /** What a newtype's canonical reading is read as ({@link ReadingOwners}). */
    public sealed interface ReadAs {

        /** Its own reading. */
        record Itself() implements ReadAs {}

        /** The reading of {@code name}, a newtype beneath it, every name between them writing
         *  nothing. */
        record TheNameBeneath(TypeSymbol.AtModule name) implements ReadAs {}
    }

    /**
     * What one newtype is read as, read off its module's {@link ReadingOwners}. Absent for a
     * declaration that is no newtype, which is read as itself.
     */
    public record ReadingOwnerOf(TypeKey named) implements Key<ReadAs> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<ReadAs> compute(Db db) {
            Answer<Map<TypeKey, ReadAs>> owners = db.ask(new ReadingOwners(named.module()));
            if (!owners.present()) {
                return Answer.absent();
            }
            ReadAs owner = owners.value().get(named);
            return owner == null ? Answer.absent() : Answer.of(owner);
        }
    }

    /**
     * Which binding each field a declaration reaches is.
     *
     * <p>The closure a walk from one declaration makes: its own fields, then the fields its spreads
     * bring in, each keeping the binding of the declaration that wrote it. One answer and not one
     * per declaration reached, because which field a name means depends on what the walk reached
     * first — a name a spread repeats keeps the one already bound, and that is a fact about the walk
     * rather than about any declaration in it.
     *
     * <p><b>The walk recurses and the question does not.</b> Asked once per declaration it reaches,
     * the answer would be the union of several closures and the order between them would be nobody's
     * — so this reads the resolved declaration of every node it walks and puts the whole closure
     * together here.
     *
     * <p>Nothing of what a field holds. A binding is an owner and which field of that owner it is, so
     * an edit that changes a field's type leaves this answer alone.
     *
     * <p><b>A mapping, and the precedence it is built by is not an order it answers.</b> Which field
     * a name means is decided by reading a declaration's own fields before the ones its spreads
     * bring in — the nearer binding is the one kept — and that is a rule for settling a name rather
     * than a sequence anything may read off the answer. It is not the order a value lays its fields
     * out in and could not be: that one takes in what is spread before what is written, which is the
     * other way round. A reader of the layout asks {@link FieldLayoutOf}.
     *
     * <p>So an edit that moves a field among the ones its own declaration writes moves this, because
     * the field is numbered where it is written and the numbers are what this answers. One that
     * moves a whole spread does not.
     */
    public record FieldBindingsOf(TypeKey named) implements Key<Map<String, BindingId>> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<Map<String, BindingId>> compute(Db db) {
            return Answer.of(declaredAt(db, named) instanceof Hir.Data data
                    ? Collections.unmodifiableMap(
                            FieldExpansion.bindings(expansionOf(db, data)))
                    : Map.of());
        }
    }

    /**
     * What a declaration reaches, read off the store.
     *
     * <p>Every declaration the spreads reach is asked for on its own, so that an answer built from
     * this depends on the declarations it walked and on nothing else — and an edit to one of them
     * reaches exactly the answers that walked it. Null where nothing declares the name, or where
     * what it declares is not something fields are taken out of.
     *
     * <p>Asked under the identity the declaration carries rather than the address it was reached
     * by, which is what its own clauses resolve against.
     */
    private static FieldExpansion.Of expansionOf(Db db, Hir.Data data) {
        return FieldExpansion.of(data.declares(), data, at -> declaredAt(db, at.key()));
    }

    /** The declaration at {@code address} with its names resolved, or null where none is. */
    private static Hir.Def declaredAt(Db db, TypeKey address) {
        Answer<Hir.Def> declared = db.ask(new Names.ResolvedDeclaration(address));
        return declared.present() ? declared.value() : null;
    }

    /**
     * The order a value of a declaration lays its fields out in: what each spread brings in, spread
     * by spread as they are written, and then what the declaration writes itself.
     *
     * <p><b>A sequence, and it is what this answers.</b> Two of these holding the same names in
     * another order are two different answers, so a declaration whose spreads are written the other
     * way round reaches every reader of this — which is what a reader of an order needs and what a
     * mapping cannot give it. {@link EffectiveFieldTypesOf} answers what stands at each name and
     * says nothing about their order; this says the order and nothing about what is in them. The
     * two move at different times and a reader takes the one it means.
     *
     * <p>What is laid out here is what a constructor of the type takes, in the order it takes them,
     * and what a value written out is read back in.
     *
     * <p>An edit that changes only where the fields stand is a change to this and to neither of the
     * mappings — reordering two spreads that bring in different fields, say. Not every edit that
     * moves a field is one: a declaration's own fields moved among themselves are numbered the other
     * way round, so {@link FieldBindingsOf} moves too, because a binding is which field of its owner
     * it is. What this alone answers is where a field stands, not that a field moved.
     *
     * <p>Absent where nothing declares the name, and empty where what it declares reaches no field.
     */
    public record FieldLayoutOf(TypeKey named) implements Key<List<String>> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<List<String>> compute(Db db) {
            Hir.Def declared = declaredAt(db, named);
            if (declared == null) {
                return Answer.absent();
            }
            return Answer.of(declared instanceof Hir.Data data
                    ? FieldExpansion.layout(expansionOf(db, data), FieldExpansion.Refusing.NOTHING)
                    : List.of());
        }
    }

    /**
     * What each field a declaration reaches holds: the name of a field to the type it holds, its
     * spreads walked through.
     *
     * <p>A mapping and not a sequence. <b>The order this iterates in is the walk's and is no part
     * of the answer</b>, so nothing may read it as the order a value lays its fields out in or as
     * the order a declaration writes them. What decides that is not a matter of taste: two answers
     * of this that hold the same names for the same types are equal, so a declaration whose fields
     * are written in another order and changed in no other way leaves this answer equal and wakes
     * nothing that read it. A reader taking the order off it would be reading something the store
     * does not watch, and would go stale with nothing to say so.
     *
     * <p>A reader that needs the order asks {@link FieldLayoutOf}, which answers it and is moved by
     * an edit that only moves a field. Said here rather than left to whoever looks: the order is a
     * real question about a declaration, and the answer to it is somewhere.
     *
     * <p>Which is what keeps this answer as narrow as the question it is for. What type a field
     * holds and what order the fields come in move at different times: put together, every reader
     * that only wanted the first would be worked out again by an edit that only changed the second.
     *
     * <p>Nothing else about the declarations the walk passed through, either: no position, no
     * spelling, and no report about any of it. So a declaration moved and not otherwise touched
     * leaves this equal.
     *
     * <p>Absent where nothing declares the name, and empty where what it declares reaches no field
     * — a sum, a unit data, or a spread of something that is not a product. The difference between
     * the two is what {@link Names.DeclarationKindOf} answers, and a reader wanting it asks that.
     */
    public record EffectiveFieldTypesOf(TypeKey named) implements Key<Map<String, Type>> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<Map<String, Type>> compute(Db db) {
            Hir.Def declared = declaredAt(db, named);
            if (declared == null) {
                return Answer.absent();
            }
            // Kept in a map that iterates, because the projection fills one — and not because the
            // order it iterates in says anything. What this answers is which type stands at each
            // name; the order a value lays them out in is {@link FieldLayoutOf}.
            return Answer.of(declared instanceof Hir.Data data
                    ? Collections.unmodifiableMap(FieldExpansion.types(
                            expansionOf(db, data), FieldExpansion.Refusing.NOTHING))
                    : Map.of());
        }
    }

    /**
     * What each field of any declaration holds, for a reader of what its clauses state.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives.
     */
    public static EffectiveFieldTypes effectiveFieldTypes(Db db) {
        return declared -> {
            Answer<Map<String, Type>> types = db.ask(new EffectiveFieldTypesOf(declared.key()));
            return types.present() ? types.value() : Map.of();
        };
    }

    /**
     * The order any declaration lays its fields out in, for a reader that emits or lines up a value
     * of one.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on where the fields of the declarations it asks about stand and on
     * nothing else about them — not on what any of them holds, and not on where any of it is
     * written.
     */
    public static FieldLayout fieldLayout(Db db) {
        return declared -> {
            Answer<List<String>> layout = db.ask(new FieldLayoutOf(declared.key()));
            return layout.present() ? layout.value() : List.of();
        };
    }

    /**
     * Which binding each field of any declaration is, for a reader of what its clauses state.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on the fields the declarations it asks about reach and on nothing
     * else about them — not on what those fields hold, and not on where any of it is written.
     */
    public static FieldBindings fieldBindings(Db db) {
        return declared -> {
            Answer<Map<String, BindingId>> bindings = db.ask(new FieldBindingsOf(declared.key()));
            return bindings.present() ? bindings.value() : Map.of();
        };
    }

    /**
     * What one declaration says, for a reader in another module.
     *
     * <p>The cut the module boundary is made at. {@link NormalizedDef} is the declaration as the
     * passes below the settling walk it, positions and all, because those passes report from it;
     * this is what the declaration says, and a reader that means only that stops here. An edit that
     * moves a declaration without changing what it states remakes this and comes out equal, so
     * nothing that read it is looked at again.
     *
     * <p><b>Answered by the module that wrote the declaration.</b> The reading is made over that
     * module's scope rather than the asking module's, so two modules asking about one declaration
     * are asking one question — which is what an answer keyed by a declaration has to be, and what
     * {@code WhatADeclarationsClausesStateIsOneAnswerWhicheverModuleAsksTest} holds the reading to.
     *
     * <p>Answered either way where it says nothing, and saying which way it is
     * ({@link PublishedDeclarationResult}). A declaration the language declares is answered for like
     * any other: it is normal as it stands, having no construction in its clauses left to write out.
     */
    public record MeaningOf(TypeKey named) implements Key<PublishedDeclarationResult> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<PublishedDeclarationResult> compute(Db db) {
            // Which of the two answered decides how the meaning is read, and not only which
            // declaration came back. A module's own is read in that module's reading of its
            // declarations; what the language declares is written in no module a compilation holds,
            // so there is no such reading to make and nothing it would answer.
            Answer<Normalized.Def> mine = db.ask(new NormalizedDef(named));
            if (mine.present()) {
                return Answer.of(new PublishedDeclarationResult.Found(DeclarationMeaning.of(
                        mine.value().node(), db.ruleReadingFor(named.module()))));
            }
            Answer<Stdlib> library = db.ask(new Front.Library());
            Hir.Def declared =
                    library.present() ? library.value().languageDeclaration(named) : null;
            if (declared != null) {
                return Answer.of(new PublishedDeclarationResult.Found(
                        DeclarationMeaning.ofLanguage(declared)));
            }
            // Which of the two absences it is, asked of whether a module writes the declaration at
            // all. Asked of anything that resolves, this would answer that a declaration nobody
            // could read is one nobody wrote — and a value of it would be held to no rule, with
            // nothing saying so. The same question tells the two apart on the expanded side, so a
            // reader meeting either is told the same about which of them it is.
            return Front.somethingDeclares(db, named)
                    ? Answer.of(new PublishedDeclarationResult.Unavailable(named))
                    : Answer.of(new PublishedDeclarationResult.NotDeclared(named));
        }
    }

    /**
     * The same declarations with a boundary representation derived for each, and only the ones that
     * came out.
     *
     * <p>Read off the normalized declarations rather than worked out from the settled ones, so the
     * one thing this adds is the representation. A declaration missing here is missing for that
     * reason alone, and what reads a declaration is answered from the rung above whether or not this
     * could answer for it.
     */
    public record DerivedDeclarations(String name)
            implements Key<Map<String, souther.compiler.check.Derived.Def>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.check.Derived.Def>> compute(Db db) {
            Answer<Map<String, souther.compiler.check.Normalized.Def>> declarations =
                    db.ask(new NormalizedDeclarations(name));
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            if (!declarations.present() || !scope.present()) {
                return Answer.absent();
            }
            Map<String, souther.compiler.check.Derived.Def> out = new LinkedHashMap<>();
            declarations.value().forEach((declared, def) -> {
                // A product a field of which does not name a type has no representation to read off
                // its shape, and it is left out rather than entered as one with nothing in it. What
                // that costs is the readers that ask how a value of it crosses; what the declaration
                // says about itself is read from the normalized declarations and is there either
                // way.
                souther.compiler.check.Derived.Def derived =
                        souther.compiler.check.Derived.Def.derive(def, scope.value(),
                                declarationKinds(db), sumCases(db));
                if (derived != null) {
                    out.put(declared, derived);
                }
            });
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * The module every later stage reads, where every declaration in it came out.
     *
     * <p>An assembly and not a stage of its own: each declaration is answered on its own and says
     * what it has to say there, and this is the conjunction of those answers. One that did not come
     * out leaves no module to hand over — a module missing a declaration it writes would be read as
     * one that does not declare it, which is a different thing to say and not a true one — while the
     * declarations beside it keep the answers they have.
     */
    public record Derived(String name, ModuleReading reading)
            implements Key<souther.compiler.check.Derived.Module> {

        public Derived(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<souther.compiler.check.Derived.Module> compute(Db db) {
            Answer<InvariantSettled> settling = db.ask(new Settling(name, reading));
            Answer<Map<String, souther.compiler.check.Derived.Def>> declarations =
                    db.ask(new DerivedDeclarations(name));
            if (!settling.present() || !declarations.present()) {
                return Answer.absent();
            }
            souther.compiler.check.Derived.Module assembled =
                    souther.compiler.check.Derived.Module.assemble(settling.value(),
                            declarations.value());
            return assembled == null ? Answer.absent() : Answer.of(assembled);
        }
    }

    /**
     * A module with each newtype construction — {@code 金額(500)} — rewritten to a construction of
     * that type. Only the module's fns change; what it declares is what {@link Derived} left, which
     * is why every stage below reads its declarations from there and not from here.
     */
    public record Desugared(String name, ModuleReading reading)
            implements Key<souther.compiler.check.Desugared.Module> {

        public Desugared(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<souther.compiler.check.Desugared.Module> compute(Db db) {
            Answer<souther.compiler.check.Derived.Module> derived =
                    db.ask(new Derived(name, reading));
            Answer<Map<String, souther.compiler.check.Desugared.Fn>> fns =
                    db.ask(new DesugaredFns(name, reading));
            if (!derived.present() || !fns.present()) {
                return Answer.absent();
            }
            souther.compiler.check.Desugared.Module assembled =
                    souther.compiler.check.Desugared.Module.assemble(derived.value(), fns.value());
            return assembled == null ? Answer.absent() : Answer.of(assembled);
        }
    }

    /**
     * A module's definitions by name, each with the newtype constructions written in its body
     * rewritten to the constructions they are.
     *
     * <p>Every one of them. The rewrite writes what is a construction as one and leaves what is not
     * as it was, so there is no body it comes back with nothing for — and the module above is
     * assembled from all of them, so one that came back with nothing would take the reading away
     * from the definitions beside it.
     */
    public record DesugaredFns(String name, ModuleReading reading)
            implements Key<Map<String, souther.compiler.check.Desugared.Fn>> {

        public DesugaredFns(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, souther.compiler.check.Desugared.Fn>> compute(Db db) {
            Answer<InvariantSettled> settling = db.ask(new Settling(name, reading));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            if (!settling.present() || !scope.present()) {
                return Answer.absent();
            }
            Map<String, souther.compiler.check.Desugared.Fn> out = new LinkedHashMap<>();
            for (Hir.FnDef fn : settling.value().fns()) {
                out.put(fn.name(),
                        souther.compiler.check.Desugared.Fn.desugar(fn,
                                declarationNewtypes(db)));
            }
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * The module a best-effort reading runs over: the parts joined, and no claim that every
     * declaration came out.
     *
     * <p>What a diagnostic or a measurement is given. A module one of whose declarations has no
     * representation still has definitions of its own, and what is wrong with the one costs the
     * readers that name it and no others — so this is answered where {@link Prepared} is not, and
     * the reading goes on.
     *
     * <p>Its declarations are every one the module writes, as {@link NormalizedDeclarations}
     * answered for them, so a declaration no representation could be derived for is here in the same
     * spelling as the ones beside it.
     */
    public record CheckSurface(String name, ModuleReading reading)
            implements Key<souther.compiler.check.CheckSurface> {

        public CheckSurface(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<souther.compiler.check.CheckSurface> compute(Db db) {
            Answer<InvariantSettled> settling = db.ask(new Settling(name, reading));
            Answer<Map<String, souther.compiler.check.Normalized.Def>> normalized =
                    db.ask(new NormalizedDeclarations(name));
            Answer<ResolvedSymbols> resolved = Names.resolvedSymbols(db, name);
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<Map<String, souther.compiler.check.Desugared.Fn>> fns =
                    db.ask(new DesugaredFns(name, reading));
            Answer<souther.compiler.check.FakeTables> declared =
                    db.ask(new Names.FakeTables(name, reading));
            Answer<BehaviorBodies> bodies = db.ask(new Bodies.Implementation(name));
            if (!settling.present() || !normalized.present() || !resolved.present()
                    || !scope.present() || !fns.present() || !declared.present()
                    || !bodies.present()) {
                return Answer.absent();
            }
            if (reading == ModuleReading.THE_MODEL) {
                souther.compiler.check.CheckSurface model =
                        souther.compiler.check.CheckSurface.assembleTheModel(settling.value(),
                                normalized.value(), fns.value(), declarationNewtypes(db),
                                declared.value(), bodies.value());
                return model == null ? Answer.absent() : Answer.of(model);
            }
            Answer<Map<ValueName.Behavior, Sig>> signatures =
                    db.ask(new Bodies.Reachable(name, reading));
            // What TypedFixtureValues.of reads a candidate's declared type against beyond this
            // module's own definitions — not Bodies.ImportedDefinitions(name), whose published-body
            // closure needs ClausesTakenIn of this same module and cycles back into this same
            // CheckSurface, the same shape of cycle DeclaredTypeReading's checked-world FieldTypes
            // already refuses. publishedByQualifiedName reads each import directly off the module that
            // declares it instead, closed as deep as that module's own body reaches and never through
            // this assembly.
            ClosedImports importedForEvidence =
                    Bodies.publishedByQualifiedName(db, name, InliningPolicy.DISCHARGE);
            // What a candidate offered from the imported half may actually be: the leaves this
            // module's own import lines admit, never a further definition importedForEvidence
            // carries only so a call past one can be read (Bodies.importedLeaves's own doc).
            Set<ValueName.Helper> importedLeaves = Bodies.importedLeaves(db, name);
            Answer<Stdlib> stdlib = db.ask(new Front.Library());
            if (!stdlib.present()) {
                return Answer.absent();
            }
            try {
                souther.compiler.check.CheckSurface assembled =
                        souther.compiler.check.CheckSurface.assemble(
                                settling.value(), normalized.value(), fns.value(),
                                declarationNewtypes(db),
                                signatures.present() ? signatures.value() : Map.of(),
                                declared.value(), bodies.value(), importedForEvidence,
                                importedLeaves, stdlib.value(), scope.value(),
                                sumCases(db), declarationKinds(db), newtypeInners(db));
                // A definition that did not desugar is missing from what was handed in, and a
                // surface without it would be this module read as one that does not write it.
                return assembled == null ? Answer.absent() : Answer.of(assembled);
            } catch (CompileException e) {
                return Answer.absent(e);
            }
        }
    }

    /**
     * The module a codegen and everything that needs a whole one run over: the same assembly a
     * check reads, beside the witness that every declaration the module writes came out.
     *
     * <p>Absent where one did not. There is nothing to emit for a module holding a declaration with
     * no boundary representation, and an example run over it would be running against classes that
     * were never written — while the diagnostics and the measurements that read
     * {@link CheckSurface} go on saying what they can.
     */
    public record Prepared(String name, ModuleReading reading)
            implements Key<souther.compiler.check.Prepared> {

        public Prepared(String name) {
            this(name, ModuleReading.THE_MODEL);
        }

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<souther.compiler.check.Prepared> compute(Db db) {
            Answer<souther.compiler.check.Desugared.Module> desugared =
                    db.ask(new Desugared(name, reading));
            Answer<souther.compiler.check.CheckSurface> surface =
                    db.ask(new CheckSurface(name, reading));
            if (!desugared.present() || !surface.present()) {
                return Answer.absent();
            }
            return Answer.of(souther.compiler.check.Prepared.prepare(
                    desugared.value(), surface.value()));
        }
    }

    /**
     * How each clause of each invariant this module declares can be discharged at compile time (spec
     * §invariant-discharge-capability), in the order the clauses are written.
     *
     * <p>Only this module's own declarations. The classification is the clause's, and a clause is
     * written where its type is declared; a reader in another module asks that module.
     */
    public record InvariantCapabilities(String name)
            implements Key<Map<TypeSymbol, List<ClauseDischarge>>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeSymbol, List<ClauseDischarge>>> compute(Db db) {
            Answer<souther.compiler.check.Expandable> expandable = db.ask(new Expandable(name));
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            Answer<RuleReadingSource> reading =
                    ruleReading(db, name);
            if (!expandable.present() || !scope.present() || !reading.present()) {
                return Answer.absent();
            }
            // What the clause says is what the check reads, so an imported bound is substituted here
            // as it is where the invariant is settled. A clause left naming it would be classified as
            // a rule this analysis cannot read, and a construction the bound rejects would compile.
            try {
                // The one reader of a clause: it holds the expansion, and what it hands back is a
                // conjunct that knows where it was written and what it comes to. Nothing here places
                // an answer, so nothing here can place one wrongly.
                ClausesForDischarge declaring =
                        ClausesForDischarge.of(expandable.value(), scope.value(),
                                publishedDeclarations(db), declarationKinds(db),
                                Bodies.publishedTo(db, name));
                // One world for every conjunct below, since every one of them is read in it. Made
                // per conjunct, this asked the store what a reading may spend once for each.
                RuleReadingContext ruleReading = RuleReadingContext.of(reading.value(),
                        db.ask(new Front.Reading()).value(), db.readings(), Front.dayOf(db));
                Map<TypeSymbol, List<ClauseDischarge>> out = new LinkedHashMap<>();
                for (Hir.Data data : declaring.declarationsThatState()) {
                    List<ClauseDischarge> clauses = new ArrayList<>();
                    TypeSymbol.AtModule named = data.declares();
                    // A declared clause is one rule to depart by and may still be several conjuncts to
                    // discharge, so `a && b` under one name is classified twice under that name: what
                    // discharges each half is what an author needs, and the name is what a caller reads.
                    WrittenOwner.Declaration writer = new WrittenOwner.Declaration(named.key());
                    for (int ordinal = 0; ordinal < data.invariants().size(); ordinal++) {
                        Hir.InvariantClause declared = data.invariants().get(ordinal);
                        for (ClausesForDischarge.ClauseReading written
                                : declaring.conjunctsOf(declared.expr(), new BindingOwner.OfData(named),
                                        new MaterialisationSite.Invariant(writer, ordinal))) {
                            clauses.add(InvariantChecker.capabilityOf(written, named, ruleReading)
                                    .named(declared.name()));
                        }
                    }
                    out.put(named, List.copyOf(clauses));
                }
                return Answer.of(Map.copyOf(out));
            } catch (CompileException e) {
                return Answer.absent(e);
            }
        }
    }

    /**
     * What one declaration settles before a count of the types around it begins.
     *
     * <p>An answer of its own because it is where a count pays. Reading a declaration's rules is
     * the whole of what a count costs per declaration, and the counts a count has to tell apart
     * have to be in hand before it starts — so gathered while it walks, every count taken anywhere
     * in the module read every declaration of it, whatever the edit that led to the count.
     * Answered here, a declaration is read again when its own rules move and not otherwise.
     *
     * <p>Under the declaration's own module, which is what makes the reading it is made by the
     * declaration's canonical one: a count of a module that reaches a type of another is handed
     * what that module's own reading came to, rather than reading the type again under the scope of
     * whoever reached it.
     *
     * <p>What it says and not what it is for. Two counts over different sets of declarations ask
     * this the same way, and the answer is the same both times — which is what a set of counts and
     * a yes-or-no can be compared as, and what a reading could not.
     */
    public record CardinalityPremiseOf(TypeKey named) implements Key<CardinalityPremise> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<CardinalityPremise> compute(Db db) {
            Answer<RuleReadingSource> reading = ruleReading(db, named.module());
            Answer<souther.compiler.check.ReadingPolicy> policy = db.ask(new Front.Reading());
            if (!reading.present() || !policy.present()) {
                return Answer.absent();
            }
            Answer<Hir.Def> declared = db.ask(new Names.ResolvedDeclaration(named));
            return Answer.of(declared.present()
                    ? CardinalityPremise.of(declared.value().declares(), declared.value(),
                            RuleReadingContext.of(reading.value(), policy.value(), db.readings(), Front.dayOf(db)))
                    : CardinalityPremise.NOTHING);
        }
    }

    /**
     * Where a count gets those: from this store for every declaration it reads, and for itself for
     * a declaration of a module this compilation does not read.
     *
     * <p>The second is not a fallback to a lesser answer. A module this compilation has no scope
     * for has nothing to be edited either, so what is read there is read once and asked for
     * afterwards; what the store answers is every declaration an author is typing in.
     */
    public static TypeCardinality.Premises cardinalityPremises(Db db, RuleReadingContext reading) {
        TypeCardinality.Premises here = TypeCardinality.Premises.read(reading);
        return named -> {
            if (!(named instanceof TypeSymbol.AtModule at)) {
                return CardinalityPremise.NOTHING;
            }
            Answer<CardinalityPremise> answer = db.ask(new CardinalityPremiseOf(at.key()));
            return answer.present() ? answer.value() : here.of(named);
        };
    }

    /**
     * The declarations answered together with this one, which is one of them.
     *
     * <p>An answer of its own because it is what says where a count is cut, and because it is
     * settled by the shapes alone: what a declaration reads is written in its fields and in the
     * names those are written in terms of, so an author changing what a rule allows leaves this
     * where it was and every count built on it stands.
     */
    public record CardinalityComponentOf(TypeKey named) implements Key<List<TypeSymbol>> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<List<TypeSymbol>> compute(Db db) {
            Answer<RuleReadingSource> reading = ruleReading(db, named.module());
            if (!reading.present()) {
                return Answer.absent();
            }
            TypeSymbol self = TypeSymbols.declared(named);
            // Read off the module's, because which declarations are one answer is a fact about the
            // graph and not about any declaration in it: worked out here, every declaration of a
            // module would walk everything it reaches to be told what one walk tells all of them.
            Answer<TypeCardinality.Components> module =
                    db.ask(new CardinalityComponentsOf(named.module()));
            if (module.present() && module.value().of(self) != null) {
                return Answer.of(module.value().of(self));
            }
            // And worked out here for a declaration no module of this compilation indexes, which a
            // count reaches where it walks into a module nobody is editing.
            try {
                return Answer.of(TypeCardinality.componentOf(self, reading.value()));
            } catch (CompileException e) {
                return Answer.of(List.of(), Report.of(e));
            }
        }
    }

    /**
     * Which declarations have to be answered together, for every declaration this module writes and
     * everything they reach.
     *
     * <p>One walk for the module rather than one per declaration. What it answers is read off the
     * shapes, so an author changing what a rule allows leaves it where it was, and a declaration
     * written beside the others changes it without changing what it says about any of them — which
     * is what keeps the counts built on it where they are.
     *
     * <p>In the order the counts are taken in, which is the other half of what it answers: every
     * group after the groups it reads.
     */
    public record CardinalityComponentsOf(String name)
            implements Key<TypeCardinality.Components> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<TypeCardinality.Components> compute(Db db) {
            Answer<List<TypeSymbol.AtModule>> written = db.ask(new Front.DeclaredTypes(name));
            Answer<RuleReadingSource> reading = ruleReading(db, name);
            if (!written.present() || !reading.present()) {
                return Answer.absent();
            }
            try {
                return Answer.of(TypeCardinality.componentsOf(written.value(), reading.value()));
            } catch (CompileException e) {
                return Answer.of(TypeCardinality.componentsOf(List.of(), reading.value()),
                        Report.of(e));
            }
        }
    }

    /**
     * How many values every declaration this module writes, and everything they reach, has at most.
     *
     * <p>The one place a count of a group is asked for, and asked in the order the groups read each
     * other. A count of a group is handed what the groups it reads came to by asking for them, and
     * asked here every one of those has been answered already — so the asking is a lookup, however
     * long a chain of declarations each reading the next one is. Asked anywhere else, the first
     * count would wait on the one it reads, that one on the next, and a module would compile or not
     * by the stack of the thread compiling it.
     *
     * <p>What it answers is every count, and the counts are still kept one group at a time: an edit
     * to one declaration takes its group's count again and the counts that read it, and every other
     * group's answer stands.
     */
    public record CardinalitiesOf(String name) implements Key<Map<TypeSymbol, Cardinality>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeSymbol, Cardinality>> compute(Db db) {
            Answer<TypeCardinality.Components> components =
                    db.ask(new CardinalityComponentsOf(name));
            if (!components.present()) {
                return Answer.absent();
            }
            Map<TypeSymbol, Cardinality> every = new HashMap<>();
            for (List<TypeSymbol> component : components.value().inOrder()) {
                if (component.get(0) instanceof TypeSymbol.AtModule first) {
                    Answer<TypeCardinality.Counted> counted =
                            db.ask(new CardinalityOf(first.key()));
                    if (counted.present()) {
                        every.putAll(counted.value().counts());
                    }
                }
            }
            return Answer.of(Map.copyOf(every));
        }
    }

    /**
     * How many values every declaration answered together with this one has at most.
     *
     * <p>One answer per component and not per declaration, because a component is what a count
     * answers at once: declarations written in terms of each other are risen through together, and
     * an answer for one of them alone would be an answer resting on an assumption about the others.
     * A count of anything that reads this component is handed what this came to rather than reading
     * these declarations again, so an edit to a declaration reaches the counts that read it and
     * stops.
     *
     * <p>Under the declarations' own module. What a count of a component comes to is settled by the
     * component's rules and by what it reads, and asking it under the scope of whoever reached it
     * would make two readers of one component hold two answers.
     *
     * <p>Asked by {@link CardinalitiesOf} and by another count, and by nothing else. Whatever this
     * reads outside its own component comes before it in the order that one asks in, so the count
     * asking another one here is handed an answer already made.
     */
    record CardinalityOf(TypeKey named) implements Key<TypeCardinality.Counted> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<TypeCardinality.Counted> compute(Db db) {
            Answer<List<TypeSymbol>> component = db.ask(new CardinalityComponentOf(named));
            Answer<RuleReadingSource> reading = ruleReading(db, named.module());
            Answer<souther.compiler.check.ReadingPolicy> policy = db.ask(new Front.Reading());
            if (!component.present() || !reading.present() || !policy.present()) {
                return Answer.absent();
            }
            List<TypeSymbol> members = component.value();
            if (members.isEmpty()) {
                return Answer.of(new TypeCardinality.Counted(Map.of(), Map.of()));
            }
            // Asked where the component is named and not wherever a member of it was reached, so
            // that the declarations are risen through once however many of them a reader asks about.
            if (members.get(0) instanceof TypeSymbol.AtModule first
                    && !first.key().equals(named)) {
                return db.ask(new CardinalityOf(first.key()));
            }
            try {
                RuleReadingContext world =
                        RuleReadingContext.of(reading.value(), policy.value(), db.readings(), Front.dayOf(db));
                return Answer.of(TypeCardinality.ofComponent(members, world,
                        cardinalityPremises(db, world), new CountedElsewhere(db)));
            } catch (CompileException e) {
                return Answer.absent(Report.of(e));
            }
        }
    }

    /** What a count of one component is handed about a declaration outside it: the answer for the
     *  component that one is a member of, which is a reading of its own. And what a reading of a
     *  behavior's input asks how many values a declaration has, for the same reason. */
    static final class CountedElsewhere implements TypeCardinality.Counts {

        private final Db db;

        CountedElsewhere(Db db) {
            this.db = db;
        }

        @Override
        public Cardinality of(TypeSymbol name) {
            TypeCardinality.Counted counted = countedWith(name);
            return counted == null ? null : counted.counts().get(name);
        }

        @Override
        public Unwrapping unwrappingOf(TypeSymbol name) {
            TypeCardinality.Counted counted = countedWith(name);
            return counted == null ? null : counted.unwrapping().get(name);
        }

        private TypeCardinality.Counted countedWith(TypeSymbol name) {
            if (!(name instanceof TypeSymbol.AtModule at)) {
                return null;
            }
            Answer<TypeCardinality.Counted> counted = db.ask(new CardinalityOf(at.key()));
            return counted.present() ? counted.value() : null;
        }
    }

    /**
     * That no product this module declares reaches itself through its spreads, and no product those
     * reach does either.
     *
     * <p>Read from the declarations as resolution left them and from nothing else. What a value of a
     * product holds, what rules govern it and how many values it has are each worked out by walking
     * the spreads, and each of those walks is finite only over a graph with no ring in it — so the
     * question is settled here, once, and the walks are asked afterwards. Asked of every declaration
     * the spreads reach and not only of this module's, because a walk started here goes wherever the
     * spreads go.
     *
     * <p>Absent where a ring is found, which is what keeps the readers below from being started on a
     * graph they have no end in. What the report points at is the first spread of the ring, written
     * on the declaration the ring closes on — a {@code ...} the author can take out, and the one
     * their eye goes to when they are told which declaration is made of itself.
     *
     * <p><b>Found here, said where it is written.</b> The walk crosses into whatever the spreads
     * name, so a module that spreads a declaration of a ring finds that ring and has no reading to
     * give — and the ring is not its author's to take apart. Every declaration of a ring is written
     * in one module, since a spread crossing out and back would be two modules importing each other;
     * that module asks this of itself and says it there. Reported by whoever found it, one mistake
     * would be said once for every module downstream of it
     * ({@code ADataThatSpreadsItsWayBackToItselfIsRefusedTest}).
     */
    public record WellFoundedSpreads(String name) implements Key<ProductSpreads.WellFounded> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<ProductSpreads.WellFounded> compute(Db db) {
            Answer<List<TypeSymbol.AtModule>> declared = db.ask(new Front.DeclaredTypes(name));
            if (!declared.present()) {
                return Answer.absent();
            }
            ProductSpreads.Of found = ProductSpreads.of(declared.value(), named -> {
                Answer<Hir.Def> def = db.ask(new Names.ResolvedDeclaration(named.key()));
                return def.present() ? def.value() : null;
            });
            return switch (found) {
                case ProductSpreads.WellFounded wellFounded -> Answer.of(wellFounded);
                case ProductSpreads.ReachesItself ring -> ring.writtenIn(name)
                        ? Answer.absent(Report.of(Diagnostic
                                .at(ring.written().name().reportedAt())
                                .say(new DataMessage.ADataSpreadsItself(
                                        ring.declaration().name(), ring.through()))
                                .build()))
                        : Answer.absent();
            };
        }
    }

    /**
     * Which of this module's declarations no value satisfies, and what shows it.
     *
     * <p>An answer of its own so that what a body's check depends on is this and not the clauses it
     * was worked out from. A body is refused where a type it names has no value, so the fact is one
     * a body's check reads; the clauses of every declaration beside it are not, and a check that
     * reached for them would be re-run by a declaration that cannot change its answer.
     *
     * <p>What is answered is the groups and not the diagnostics they are rendered as. A group is
     * some names and what showed them empty, which two readings of the same module settle the same
     * way; a diagnostic carries a position and a sentence, and comparing those would make this
     * answer differ whenever the file moved.
     */
    public record TypesWithNoValue(String name) implements Key<UninhabitableTypes.WithNoValue> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<UninhabitableTypes.WithNoValue> compute(Db db) {
            Answer<List<TypeSymbol.AtModule>> written = db.ask(new Front.DeclaredTypes(name));
            Answer<RuleReadingSource> reading = ruleReading(db, name);
            Answer<souther.compiler.check.ReadingPolicy> policy = db.ask(new Front.Reading());
            // What a count walks is the spreads, and the walk ends because the graph does. Asked
            // before anything is counted rather than guarded inside the walk: a declaration that
            // reaches itself has no count to be given, and the refusal is one sentence about the
            // declaration rather than one per reader that met it.
            Answer<ProductSpreads.WellFounded> spreads = db.ask(new WellFoundedSpreads(name));
            if (!written.present() || !policy.present() || !spreads.present()) {
                return Answer.absent();
            }
            // Answered either way, because what a reader of this does about a count it has not been
            // given is that reader's: a module whose declarations could not be checked still has
            // everything else about it to report, and going absent here would take that with it.
            if (!reading.present()) {
                return Answer.of(new UninhabitableTypes.WithNoValue.NotCounted());
            }
            List<TypeSymbol.AtModule> declarations = written.value();
            Answer<Map<TypeSymbol, Cardinality>> every = db.ask(new CardinalitiesOf(name));
            Map<TypeSymbol, Cardinality> counts = every.present() ? every.value() : Map.of();
            try {
                // The counts are read from the answer each component has and not worked out here.
                // What is left to do is what a count is beside the counts: which declarations had to
                // be answered together, what each reads, and what their rules ask a collection to
                // hold, which is what the question about who is at fault for a lack is asked of.
                RuleReadingContext world =
                        RuleReadingContext.of(reading.value(), policy.value(), db.readings(), Front.dayOf(db));
                TypeCardinality.Cardinalities counted = TypeCardinality.assembled(
                        declarations, world, cardinalityPremises(db, world), counts::get);
                // Not counted where a rule the count read could not be read at all. What makes a
                // type have no value is what its rules leave, so a count short of one of them may
                // have missed the rule that empties a type — and would report it as inhabited.
                // Asked of what the count reached and not of the module it started in: the rule
                // that empties a type can be written on a declaration of any module it walks into.
                if (!counted.everyRuleReached()) {
                    return Answer.of(new UninhabitableTypes.WithNoValue.NotCounted());
                }
                return Answer.of(new UninhabitableTypes.WithNoValue.Counted(
                        UninhabitableTypes.withNoValueOfTheirOwn(declarations, counted)));
            } catch (CompileException e) {
                // Said here, as what this attempt found, and not handed on in the answer: a reader
                // of the answer is told there was no count and concludes nothing from it, which is
                // the whole of what it may do with a count that did not happen.
                return Answer.of(new UninhabitableTypes.WithNoValue.NotCounted(), Report.of(e));
            }
        }
    }

    /**
     * What reading this module's declarations as a static analysis takes: its scope, and its clauses
     * in the representation that analysis reads.
     *
     * <p>Where the two meet. The representation's own answer is computed from the scope, so a scope
     * that carried it would be a query depending on itself; asked separately, a reader that needs
     * both can be given one. What a reader below is handed is the pair or nothing.
     *
     * <p>Paired here and not memoised as an answer of its own. What a query answers has to say when
     * two of them are the same thing, and a scope does not: made an answer, this pair would compare
     * by identity, every recomputation would look like a change, and everything downstream of a
     * module's clauses would be re-checked on a blank line. The two halves are answers and settle
     * that between them; the pair is what a caller holds while it reads.
     */
    public static Answer<RuleReadingSource> ruleReading(Db db, String name) {
        Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
        return scope.present()
                ? Answer.of(db.ruleReadingFor(name))
                : Answer.absent();
    }

    /**
     * Where a reading of any module's rules gets a declaration's expanded clauses.
     *
     * <p>One of these for the whole compilation and not one per reader, because which declaration is
     * being asked about is the only input there is. A lookup made for a module would be a lookup
     * that could answer that module's way, which is the arrangement this replaces.
     */
    public static ExpandedClauseLookup expandedClauses(Db db) {
        return named -> db.ask(new ClausesExpandedFor(named)).value();
    }

    /**
     * The invariants this module declares, in the representation the invariant-discharge analysis
     * reads ({@link souther.compiler.check.InliningPolicy#DISCHARGE}) — beside the settled form that
     * every other stage sees on the declaration itself.
     *
     * <p>Only the clauses this module declares. What another module publishes arrives settled, which
     * is what makes an imported clause fall outside the statically dischargeable fragment: the
     * analysis reads what it is given, and there the operations have already become the folds they
     * are. A clause declared here that names an imported definition is this module's clause and stays
     * inside the fragment — the definition is substituted, as it is everywhere the invariant is read.
     *
     * <p><b>Not what a reader asks for.</b> Expanding is done a module at a time because that is
     * what the environment a clause is expanded in belongs to, and that is the whole of why this
     * key exists. What a reading is answered from is {@link ClausesExpandedFor}, one declaration at
     * a time: a reader able to name a module here is a reader that could ask for its own module's
     * answer about somebody else's declaration.
     */
    record ExpandedDeclarationClauses(String name)
            implements Key<Map<TypeKey, ExpandedClauses>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeKey, ExpandedClauses>> compute(Db db) {
            Answer<souther.compiler.check.Expandable> expandable = db.ask(new Expandable(name));
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            if (!expandable.present() || !scope.present()) {
                return Answer.absent();
            }
            try {
                return Answer.of(ClauseHelpers.expandedClausesOf(
                        expandable.value(), scope.value(), publishedDeclarations(db),
                        declarationKinds(db), declarationNewtypes(db),
                        Bodies.publishedTo(db, name)));
            } catch (CompileException e) {
                return Answer.absent(e);
            }
        }
    }

    /**
     * One declaration's clauses in the representation a reading of rules takes, answered by the
     * module that wrote it.
     *
     * <p>The key is the declaration and nothing else. Where the clauses are worked out follows from
     * the declaration's own address, so two modules asking about one declaration are asking one
     * question and get one answer — which is what
     * spec §invariant-discharge-representation requires and what reading them off whatever tree the
     * asker held did not give.
     *
     * <p><b>A present batch answers for every declaration its module wrote.</b> So a declaration
     * missing from one is this compiler having failed to hand its own reading over, and is refused
     * rather than read as a declaration stating nothing. A batch that is not there at all is the
     * other thing — a module that does not compile, or whose imports form a cycle — and is passed
     * on as the absence it is.
     */
    public record ClausesExpandedFor(TypeKey named) implements Key<ExpandedClauseResult> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<ExpandedClauseResult> compute(Db db) {
            // The kind first, and the module that would expand it second. Which kinds have an
            // `invariant` to write is the HIR's answer and holds whoever declared one, so a sum is
            // answered before there is any question of an environment to expand in — asked the other
            // way round, the language's own declarations, which are the only ones no compilation
            // module wrote, would come back as clauses nobody could work out.
            Hir.Def declared = declarationOf(db, named);
            if (declared == null) {
                // Whether there is such a declaration is not what resolution answers: a module cut
                // out of it writes what it writes, and read from resolution its declarations would
                // come back as declarations nobody wrote. So the clauses of one are unavailable,
                // which is what a reader turns into a rule about the position that went unreached.
                return Answer.of(Front.somethingDeclares(db, named)
                        ? new ExpandedClauseResult.Unavailable(named)
                        : new ExpandedClauseResult.NotDeclared(named));
            }
            if (!(declared instanceof Hir.Data)) {
                return Answer.of(new ExpandedClauseResult.Found(
                        ClauseHelpers.noClausesToExpand(named)));
            }
            Answer<Map<TypeKey, ExpandedClauses>> expanded =
                    db.ask(new ExpandedDeclarationClauses(named.module()));
            if (!expanded.present()) {
                // What the module was told about itself travels with the absence. Flattened to a
                // bare `absent`, the reports its expansion produced would be dropped here and the
                // reader would be short of the clauses and of the reason both.
                return Answer.of(new ExpandedClauseResult.Unavailable(named), expanded.reports());
            }
            ExpandedClauses clauses = expanded.value().get(named);
            if (clauses == null) {
                throw new NothingWasExpandedFor(named);
            }
            return Answer.of(new ExpandedClauseResult.Found(clauses), expanded.reports());
        }

        /** The declaration {@code named} is, whether a module of this compilation wrote it or the
         *  language declares it, or null where nothing does. */
        private static Hir.Def declarationOf(Db db, TypeKey named) {
            Answer<Hir.Def> mine = db.ask(new Names.ResolvedDeclaration(named));
            if (mine.present()) {
                return mine.value();
            }
            Answer<souther.compiler.stdlib.Stdlib> library = db.ask(new Front.Library());
            return library.present() ? library.value().languageDeclaration(named) : null;
        }
    }

    /**
     * Where one clause is written.
     *
     * <p>Beside {@link ClausesExpandedFor} and not inside it, because they are two facts about one
     * declaration and a reader uses one of them. What a clause states is what every reading of the
     * model is built on; where it is written is what one sentence puts a caret under. Answered
     * together, an edit that moves a clause and changes nothing it states is an edit that changes
     * what the model says, and every reading of every module that imports the declaration is worked
     * out again for it.
     *
     * <p><b>One clause and not a declaration's.</b> A report is sent to the clause it is about, and
     * that is the whole of what it reads here. Answered a declaration at a time, a reader that
     * points at the first clause would depend on where the third is: the list is one answer, an edit
     * moving any clause in it makes a new one, and what re-reads is everything that read the list.
     * The clause a reader means is the grain the reader means, so it is the grain of the question.
     *
     * <p>The ordinal is the one {@link souther.compiler.check.Clause.Id} counts by — which of the
     * declaration's own clauses this is, in written order. Every representation of a declaration
     * writes its clauses in that order, which is what lets a reader holding a judgment about clause
     * <i>n</i> ask here where clause <i>n</i> is written.
     *
     * <p>Absent where the declaration writes no such clause — nothing declares the name, its kind
     * has no {@code invariant} to write, or it writes fewer clauses than this. Those are one answer
     * because they are one fact for a reader: there is no such clause to be pointed at. Which of
     * them it was is a question about the declaration, and this is a question about a clause.
     */
    public record ClauseLocation(souther.compiler.check.Clause.Id clause)
            implements Key<DiagnosticPlace> {
        @Override
        public String module() {
            return clause.declaredOn().key().module();
        }

        @Override
        public Answer<DiagnosticPlace> compute(Db db) {
            Hir.Def declared =
                    ClausesExpandedFor.declarationOf(db, clause.declaredOn().key());
            if (!(declared instanceof Hir.Data data)
                    || clause.ordinal() < 0 || clause.ordinal() >= data.invariants().size()) {
                return Answer.absent();
            }
            return Answer.of(placeOf(data.invariants().get(clause.ordinal())));
        }

        /** Where {@code clause} is written, as the declaration knows it — with no reader's route in
         *  it, for the reason {@link souther.compiler.check.Clause} gives. */
        private static DiagnosticPlace placeOf(Hir.InvariantClause clause) {
            DiagnosticPlace at = DiagnosticPlace.of(clause.reportedAt());
            return at instanceof DiagnosticPlace.Unavailable out
                    ? new DiagnosticPlace.Unavailable(out.provenance().asDeclared()) : at;
        }
    }

    /**
     * Where each part of one clause is written, in the order the clause numbers them.
     *
     * <p>Beside {@link ClauseLocation} for the reason that one is beside {@link ClausesExpandedFor}:
     * what a clause states is what every reading of the model is built on, and where its parts are
     * written is what one sentence puts a caret under.
     *
     * <p><b>The clause and not one part of it.</b> Splitting a clause reads the whole of it however
     * few of the parts a caller wants, so a question per part splits the clause once per part and
     * throws the rest away. Nothing is bought by the finer grain either: both depend on the
     * declaration that wrote the clause, so what re-reads when an edit moves it is the same set
     * — the finer question only does the same work more often.
     *
     * <p>Split over the declaration as resolution left it, which is the tree its author wrote. A
     * tree an expansion has been over holds conjunctions no author wrote, so the parts of that one
     * are not the parts anybody is holding the name of.
     *
     * <p>Absent where the declaration writes no such clause — nothing declares the name, its kind
     * has no {@code invariant} to write, or it writes fewer clauses than this. Those are one answer
     * because they are one fact for a reader: there is no such clause to be pointed at.
     */
    public record PartLocations(souther.compiler.check.Clause.Id clause)
            implements Key<List<Citation>> {
        @Override
        public String module() {
            return clause.declaredOn().key().module();
        }

        @Override
        public Answer<List<Citation>> compute(Db db) {
            Hir.Def declared =
                    ClausesExpandedFor.declarationOf(db, clause.declaredOn().key());
            if (!(declared instanceof Hir.Data data)
                    || clause.ordinal() < 0 || clause.ordinal() >= data.invariants().size()) {
                return Answer.absent();
            }
            List<Citation> out = new ArrayList<>();
            ClauseHelpers.placesOfParts(data.invariants().get(clause.ordinal()).expr())
                    .forEach(at -> out.add(Citation.of(at)));
            return Answer.of(List.copyOf(out));
        }
    }

    /**
     * Where one declaration is written.
     *
     * <p>Beside {@link MeaningOf} and not inside it, the way {@link ClauseLocation} is beside the
     * clauses. What a declaration says is what every reading of a module that imports it is built
     * on; where it is written is what one sentence puts a caret under. Answered together, an edit
     * that moves a declaration and changes nothing it says is an edit that changes what the model
     * says, and every module that imports it is worked out again for it.
     *
     * <p>Read off the declaration as resolution left it, which is the answer that carries positions
     * and moves when they do. Asked of the normalized one instead, this would keep the place the
     * declaration used to be at for as long as what it says stayed the same — which is the stale
     * report the cut beside it would otherwise have caused.
     *
     * <p>The place and not the position: whether a reader can be sent here is settled once, here,
     * rather than by every reader that holds a position and works it out again.
     */
    public record DeclarationLocation(TypeKey named) implements Key<DiagnosticPlace> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<DiagnosticPlace> compute(Db db) {
            Hir.Def declared = ClausesExpandedFor.declarationOf(db, named);
            return declared == null ? Answer.absent()
                    : Answer.of(DiagnosticPlace.of(Region.point(declared.pos())));
        }
    }

    /**
     * Where one declaration's code is written, as a citation.
     *
     * <p>Beside {@link DeclarationLocation} rather than under it. That one says whether a report may
     * send a reader here; this says which of the ways a place comes to be this one is, and two of
     * those — a place nobody settled, and one settled in a text this compilation does not hold —
     * have no place to point at and so cannot be said there at all. A reader carrying a place into
     * an account means this one.
     *
     * <p>Read off the declaration as resolution left it, for the reason {@link DeclarationLocation}
     * gives: it is the answer that carries positions and moves when they do.
     */
    public record DeclarationCitation(TypeKey named) implements Key<Citation> {
        @Override
        public String module() {
            return named.module();
        }

        @Override
        public Answer<Citation> compute(Db db) {
            Hir.Def declared = ClausesExpandedFor.declarationOf(db, named);
            return declared == null ? Answer.absent() : Answer.of(Citation.of(declared.pos()));
        }
    }

    /**
     * Where any declaration's code is, for a reader carrying a place into an account.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives.
     */
    public static DeclarationCitations declarationCitations(Db db) {
        return declaration -> {
            Answer<Citation> cited = db.ask(new DeclarationCitation(declaration));
            if (!cited.present()) {
                throw new DeclarationCitations.NoSuchDeclarationIsCited(declaration);
            }
            return cited.value();
        };
    }

    /**
     * Where any declaration is written, for a reader that is about to point at one.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives:
     * which declaration is being asked about is the only input there is.
     */
    public static DeclarationLocations declarationLocations(Db db) {
        return declaration -> {
            Answer<DiagnosticPlace> written = db.ask(new DeclarationLocation(declaration));
            if (!written.present()) {
                throw new DeclarationLocations.NoSuchDeclarationIsWritten(declaration);
            }
            return written.value();
        };
    }

    /**
     * Where a report points at what any value name reaches, for a reader that is about to point at
     * one.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives.
     * Holding one asks nothing; a reader depends on where something is when a report it makes
     * points there.
     */
    public static ReachedValueLocations reachedValueLocations(Db db) {
        return new ReachedValueLocations.Held(reached -> {
            Answer<DiagnosticPlace> at = db.ask(new Names.ReachedValueLocation(reached));
            if (!at.present()) {
                throw new ReachedValueLocations.NothingIsReached(reached);
            }
            return at.value();
        });
    }

    /**
     * What any declaration says, for a reader in another module.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives:
     * which declaration is being asked about is the only input there is. What a reader that takes
     * one depends on is the declarations it asks about, so a reader asking about none depends on
     * nothing.
     *
     * <p>Answered for every name, the answer saying which of the three it is, so that a reader
     * needing to tell a name nothing declares from a declaration whose module could not be read has
     * it here and asks nobody else.
     */
    public static PublishedDeclarations publishedDeclarations(Db db) {
        return declaration -> db.ask(new MeaningOf(declaration)).value();
    }

    /**
     * Which form any declaration was written in, for a reader telling the forms apart.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives:
     * which declaration is being asked about is the only input there is. A reader taking one
     * depends on the form of the declarations it asks about and on nothing else those declarations
     * say, so a line moving above one, or a field of one changing, reaches no reader of this.
     */
    public static DeclarationKinds declarationKinds(Db db) {
        return declaration -> {
            Answer<DeclarationKind> kind = db.ask(new Names.DeclarationKindOf(declaration));
            return kind.present() ? kind.value() : null;
        };
    }

    /**
     * The cases any sum lists, for a reader that works out what a value of one can be or which case
     * an arm selects.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on the cases the sums it asks about list and on nothing else those
     * sums say, and on nothing any product says — which is what lets it be asked while a product's
     * clauses are being settled.
     */
    public static ListedCases listedCases(Db db) {
        return sum -> {
            Answer<List<TypeSymbol>> listed = db.ask(new Names.CasesListedBy(sum));
            return listed.present() ? listed.value() : null;
        };
    }

    /**
     * What a check asks of a declaration it did not write, each question answered by the
     * compilation.
     *
     * <p>Each is the one this class hands out for that question on its own, so a reader taking this
     * depends on the questions it asks and on nothing it does not.
     */
    public static DeclarationAccess declarationAccess(Db db) {
        return new DeclarationAccess(publishedDeclarations(db), declarationKinds(db),
                newtypeInners(db), effectiveFieldTypes(db), fieldLayout(db), sumCases(db),
                listedCases(db), enumerationListings(db), behaviorAnswers(db));
    }

    /**
     * The body of any recursive helper, for a reader of a call to one, and which constructions are
     * shown to hold where they are made.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on what it asks about and on nothing else.
     */
    public static BehaviorAnswers behaviorAnswers(Db db) {
        return new BehaviorAnswers() {

            @Override
            public Optional<ARecursion> recursionOf(ValueName.Helper recursion) {
                return Optional.ofNullable(db.ask(new Bodies.RecursionAtACall(recursion.module(),
                        recursion.name())).value());
            }

            @Override
            public CallPassage passageOf(ValueName.Behavior behavior) {
                return db.ask(new Adequacy.RowsRunsGetPast(behavior.module(), behavior.name()))
                        .value();
            }

            @Override
            public boolean builtWhereItsModuleIsBuilt(String module, SourcePos construction) {
                Answer<Set<SourcePos>> built = db.ask(new Output.BuiltValues(module));
                return built.present() && built.value().contains(construction);
            }

            @Override
            public boolean shownToHold(String module, Core.Construct made) {
                Answer<ConstructionsShownToHold> shown = db.ask(new Bodies.ShownToHold(module));
                return shown.present() && shown.value().holds(made);
            }
        };
    }

    /**
     * Which declarations are one value wearing a name, for a reader that only has to know that much.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives. A
     * reader taking one depends on how the declarations it asks about were written and on nothing
     * else — not on which form they are, and not on what they say.
     */
    public static DeclarationNewtypes declarationNewtypes(Db db) {
        return declaration -> {
            Answer<Boolean> newtype = db.ask(new Names.DeclarationIsNewtype(declaration));
            return newtype.present() && newtype.value();
        };
    }

    /**
     * Where any clause is written, for a reader that is about to point at one.
     *
     * <p>One of these for the whole compilation, for the reason {@link #expandedClauses} gives: which
     * clause is being asked about is the only input there is.
     */
    public static ClauseLocations clauseLocations(Db db) {
        return clause -> {
            Answer<DiagnosticPlace> written = db.ask(new ClauseLocation(clause));
            if (!written.present()) {
                throw new NoSuchClauseIsWritten(clause);
            }
            return written.value();
        };
    }

    /**
     * Raised where a report asks where a clause is and the declaration writes no such clause.
     *
     * <p>Two of this compiler's answers disagreeing. A judgment is about a clause a reading of the
     * declaration reached, and the declaration is the one that wrote it; a clause judged and not
     * written is a reading and a declaration that are not of one model. Answered with a place that
     * points nowhere, the report would send a reader to a clause nobody wrote.
     */
    public static final class NoSuchClauseIsWritten extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        NoSuchClauseIsWritten(souther.compiler.check.Clause.Id clause) {
            super("nothing at " + clause.declaredOn().name() + " writes a clause numbered "
                    + clause.ordinal());
        }
    }

    /**
     * Raised where a module's expansion came out and says nothing about a declaration it wrote.
     *
     * <p>The expansion of a module is what every reader of that module's clauses is answered from,
     * so an expansion that came out and says nothing about a declaration it wrote is two of this
     * compiler's answers disagreeing. Read as an ordinary answer it would say the declaration was
     * expanded and found to state little, which is what a declaration stating little says.
     */
    public static final class NothingWasExpandedFor extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        NothingWasExpandedFor(TypeKey named) {
            super("the expansion of " + named.module() + " says nothing about "
                    + named.qualified() + ", which it declares");
        }
    }

    /**
     * The settled clauses that govern each data this module declares, as this module reaches what
     * they name: the clauses of every declaration its spreads take in, first and in turn, and then
     * its own.
     *
     * <p>What runs here, and one answer for both of the things that need it. A construction of a
     * data checks these trees, and the calls the settling left standing in them are to helpers this
     * module emits as methods — a helper another module declared among them, where a spread brought
     * in a clause of that module's. The two are read off one value ({@link SettledInvariant}), so
     * the tree a check types and the calls the module emits come from the same expansion.
     *
     * <p>A clause another module wrote is the one {@link ClausesTakenIn} hands over, which is the
     * clause that module settled reaching what it names as this module does.
     *
     * <p>Each with which clause it is ({@link GoverningInvariant}). The list is the clauses of
     * several declarations run together, and which declaration asked for a clause is known here and
     * nowhere after.
     *
     * <p>Every data, whether or not a meaning was settled for it: what a module has to emit does not
     * turn on whether one of its declarations came out. Absent where a declaration a spread takes
     * in has no normalized form, which is a module whose settling failed and said so.
     */
    public record SettledInvariantsGoverning(String name)
            implements Key<Map<TypeSymbol.AtModule, List<GoverningInvariant>>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeSymbol.AtModule, List<GoverningInvariant>>> compute(Db db) {
            Answer<InvariantSettled> settling = db.ask(new Settling(name));
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            Answer<Map<TypeSymbol.AtModule, List<SettledInvariant>>> takenIn =
                    db.ask(new ClausesTakenIn(name));
            if (!settling.present() || !scope.present() || !takenIn.present()) {
                return Answer.absent();
            }
            Map<TypeSymbol.AtModule, List<GoverningInvariant>> out = new LinkedHashMap<>();
            // In the order the module writes its declarations, which is the order the table of
            // normalized ones does not keep.
            for (InvariantSettled.Def def : settling.value().defs()) {
                if (!(db.ask(new NormalizedDef(def.declaredKey())).value()
                        instanceof Normalized.Data data)) {
                    continue;
                }
                List<GoverningInvariant> governing = new ArrayList<>();
                for (TypeSymbol.AtModule declaration
                        : TypeOps.declarationsGoverning(data.node().declares(), scope.value())) {
                    List<SettledInvariant> clauses = declaration.module().equals(name)
                            ? ownClauses(db, declaration) : takenIn.value().get(declaration);
                    if (clauses == null) {
                        return Answer.absent();
                    }
                    // A declaration's clauses in the order it writes them, which is what a clause's
                    // ordinal counts.
                    for (int ordinal = 0; ordinal < clauses.size(); ordinal++) {
                        governing.add(new GoverningInvariant(
                                new Clause.Id(declaration, ordinal), clauses.get(ordinal)));
                    }
                }
                out.put(data.node().declares(), List.copyOf(governing));
            }
            return Answer.of(Ordered.map(out));
        }

        private static List<SettledInvariant> ownClauses(Db db, TypeSymbol.AtModule declaration) {
            return db.ask(new NormalizedDef(declaration.key())).value() instanceof Normalized.Data d
                    ? d.settledInvariants() : null;
        }
    }

    /**
     * The settled clauses of every declaration of another module that governs a data this module
     * declares, as this module reaches what they name.
     *
     * <p>A clause is the declaring module's, settled there, and it is read here. What it names it
     * names by the routes that module has, and a module's own helper is another module's once the
     * clause is read by a module that includes it. So each is handed over as this module reaches
     * what it names ({@link SettledInvariant#reachedFrom}); what it denotes, and what it says, is
     * what the declaring module settled.
     *
     * <p>Its own question, apart from {@link SettledInvariantsGoverning}, because it is asked from
     * below this module's settling. A helper the calls left standing is one this module emits, so its
     * body is among the definitions this module is handed ({@code Bodies.ImportedDefinitions}) — and
     * those are what this module's own clauses are settled against. Nothing here reads that
     * settling: the declarations are what a spread takes in, and their clauses are their own
     * modules'.
     *
     * <p>Absent where one of those declarations has no normalized form, which is a module whose
     * settling failed and said so.
     */
    public record ClausesTakenIn(String name)
            implements Key<Map<TypeSymbol.AtModule, List<SettledInvariant>>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeSymbol.AtModule, List<SettledInvariant>>> compute(Db db) {
            Answer<Hir.Module> resolved = db.ask(new Names.Resolved(name));
            Answer<ResolvedSymbols> scope = Names.resolvedSymbols(db, name);
            if (!resolved.present() || !scope.present()) {
                return Answer.absent();
            }
            Map<TypeSymbol.AtModule, List<SettledInvariant>> out = new LinkedHashMap<>();
            for (Hir.Def def : resolved.value().defs()) {
                if (!(def instanceof Hir.Data data)) {
                    continue;
                }
                for (TypeSymbol.AtModule declaration
                        : TypeOps.declarationsGoverning(data.declares(), scope.value())) {
                    if (declaration.module().equals(name) || out.containsKey(declaration)) {
                        continue;
                    }
                    if (!(db.ask(new NormalizedDef(declaration.key())).value()
                            instanceof Normalized.Data wrote)) {
                        return Answer.absent();
                    }
                    List<SettledInvariant> clauses = new ArrayList<>();
                    for (SettledInvariant clause : wrote.settledInvariants()) {
                        clauses.add(clause.reachedFrom(name));
                    }
                    out.put(declaration, List.copyOf(clauses));
                }
            }
            return Answer.of(Ordered.map(out));
        }
    }

    /**
     * What a value of each of this module's declared data is made of, and what must hold of one.
     *
     * <p>The reading that runs, made where the check is. A clause is elaborated once here and read
     * by the check that holds it to being a condition, by the emitter that refuses a construction
     * with it, and by a checked program — none of which elaborates one of its own (issue #1080).
     *
     * <p>Both halves together ({@link ValueShape}): the fields a clause reads and the clauses that
     * read them. Handed over apart, whoever ran a clause would work out where a field is read
     * through, and that walk and this one would have to be kept answering alike.
     *
     * <p>Each clause with how the boundary checks it ({@link BoundaryConstraints}): the other
     * question about a clause that every output asks, answered here so that no output answers it
     * from the condition a second time.
     *
     * <p>Only the declarations that have a meaning. What could not be settled is not here and
     * nothing here asks why — the same reading the module check makes of the same key, so a
     * declaration with no meaning is not reported twice.
     *
     * <p>Clause by clause and declaration by declaration: two data each carrying a clause that is
     * not a condition are two things for an author to fix.
     */
    public record ValueShapes(String name) implements Key<Map<TypeSymbol.AtModule, ValueShape>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<TypeSymbol.AtModule, ValueShape>> compute(Db db) {
            Answer<Hir.Module> settled = db.ask(new Bodies.Settled(name));
            Answer<DerivedSymbols> scope = Names.derivedSymbols(db, name);
            Answer<Map<String, StandingSignature>> helpers =
                    db.ask(new Bodies.RecursiveCallSigs(name, InliningPolicy.FULL));
            // Elaborating a clause reads the rules of everything a declaration spreads, which is a
            // walk of the spreads. Asked here for the same reason the count asks it: the graph is
            // held to having an end before anything is read over it.
            Answer<ProductSpreads.WellFounded> spreads = db.ask(new WellFoundedSpreads(name));
            if (!settled.present() || !scope.present() || !helpers.present()
                    || !spreads.present()) {
                return Answer.absent();
            }
            Answer<Map<TypeSymbol.AtModule, List<GoverningInvariant>>> governing =
                    db.ask(new SettledInvariantsGoverning(name));
            // What each part of a clause states, which is what says whether the boundary can state
            // it as a constraint.
            Answer<RuleReadingSource> reading = ruleReading(db, name);
            Answer<souther.compiler.check.ReadingPolicy> policy = db.ask(new Front.Reading());
            if (!governing.present() || !reading.present() || !policy.present()) {
                return Answer.absent();
            }
            InvariantStatements statements = InvariantStatements.of(
                    RuleReadingContext.of(reading.value(), policy.value(), db.readings(), Front.dayOf(db)));
            Map<TypeSymbol.AtModule, ValueShape> shapes = new LinkedHashMap<>();
            List<Report> reports = new ArrayList<>();
            for (Hir.Def def : settled.value().defs()) {
                if (!(def instanceof Hir.Data data)
                        || !db.ask(new Names.Definition(def.declaredKey())).present()) {
                    continue;
                }
                try {
                    shapes.put(data.declares(),
                            ExecutableInvariants.of(data, governing.value().get(data.declares()),
                                    scope.value(), declarationAccess(db),
                                    reachedValueLocations(db), helpers.value(),
                                    expandedClauses(db), statements));
                } catch (Unanswerable _) {
                    // Rests on something already reported where it went wrong.
                } catch (CompileException e) {
                    reports.addAll(Report.of(e));
                }
            }
            return Answer.of(Ordered.map(shapes), reports);
        }
    }
}
