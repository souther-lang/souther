package souther.compiler.query;

import souther.compiler.Reserved;
import souther.compiler.ast.Ast;
import souther.compiler.ast.Hir;
import souther.compiler.check.BehaviorBodies;
import souther.compiler.check.BehaviorRequirement;
import souther.compiler.check.CheckedEnsures;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.Derived;
import souther.compiler.check.EnumerationListings;
import souther.compiler.check.NamedModules;
import souther.compiler.check.NewtypeInners;
import souther.compiler.check.Ordering;
import souther.compiler.check.Preserved;
import souther.compiler.check.Requirements;
import souther.compiler.check.Sig;
import souther.compiler.check.ListedCases;
import souther.compiler.check.SumCases;
import souther.compiler.check.TypeOps;
import souther.compiler.check.ValueEntries;
import souther.compiler.check.DerivedSymbols;
import souther.compiler.codegen.LinkageProjections;
import souther.compiler.codegen.LinkageReader;
import souther.compiler.copied.CopyRecord;
import souther.compiler.copied.CopyTarget;
import souther.compiler.core.CompleteSignature;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.ModuleMessage;
import souther.compiler.jvm.LinkageProjection;
import souther.compiler.jvm.LinkageRecord;
import souther.compiler.jvm.LinkageTarget;
import souther.compiler.meta.CopyAgreement;
import souther.compiler.meta.LinkageAgreement;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * What each module's declarations offer another module's classes on the JVM, and whether a module
 * read off the path links against what the modules this compilation has offer.
 *
 * <p>A compiled module carries both halves of this: what its declarations provide, and what each
 * declaration of another module its classes read offered when they read it. A module read off the
 * path is held to the second half against the first half of the modules it names — theirs as they
 * are recorded, for a module off the path, and as they are about to be emitted, for one compiled
 * here. Nothing is worked out again for the module being held: what it provides is what its classes
 * offer, and what it would provide if built again is another module.
 */
public final class Linkages {

    private Linkages() {}

    /**
     * What a module's declarations offer, and what of other modules' declarations was read to
     * work that out.
     *
     * @param provides what each declaration offers, by the declaration
     * @param read     each declaration of another module read while those projections were made,
     *                 and what it offered — part of what the module is built against
     */
    public record Of(Map<LinkageTarget, LinkageProjection> provides,
                     Map<LinkageTarget, LinkageProjection> read) {
        public Of {
            provides = Collections.unmodifiableMap(new TreeMap<>(provides));
            read = Collections.unmodifiableMap(new TreeMap<>(read));
        }
    }

    /**
     * The modules one module depends on: what its model imports or writes as a qualifier, and, for
     * a module off the path, what it carries beside its text as reaching.
     *
     * <p>Its own question so a module's text is walked for these once, whichever module asks, and
     * so that what asks is behind which modules those are and not behind the text: they are the
     * same after almost every edit.
     */
    public record Named(String name) implements Key<List<String>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<String>> compute(Db db) {
            Front.FromPath.OnThePath onThePath = Front.onThePath(db, name);
            if (onThePath != null) {
                return Answer.of(onThePath.reaches());
            }
            Ast.Module written = db.ask(new Front.Available(name)).value();
            return Answer.of(written == null ? List.of()
                    : modulesOf(db, name, NamedModules.byTheModel(written)));
        }
    }

    /**
     * The modules the rows of one module name. No part of what the module depends on: a module is
     * the same module with its rows and without (spec §example-placement), so this is read where
     * its rows are run and by nothing asking about it from another module.
     */
    public record NamedByTheRows(String name) implements Key<List<String>> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<List<String>> compute(Db db) {
            Ast.Module written = db.ask(new Front.Available(name)).value();
            return Answer.of(written == null ? List.of()
                    : modulesOf(db, name, NamedModules.byTheRows(written)));
        }
    }

    private static List<String> modulesOf(Db db, String name,
                                          List<NamedModules.Reference> written) {
        return Front.namingAModule(db, written).stream()
                .map(NamedModules.Reference::module)
                .filter(module -> !module.equals(name)).distinct().toList();
    }

    /**
     * Whether every module {@code name} may be built against, other than itself, has something to
     * offer here — which a module that did not come out, or one off the path held to another version
     * of what it was built against, does not.
     *
     * <p>The modules it may be built against are the ones it names ({@link Named}) and, from each, the
     * ones that one may be built against. A behavior a composition builds may be declared in a module
     * the composition's own module never imports — the stage's module does — so this is not bounded
     * by the import lines of the one module. The language's own modules are not among them: what they
     * declare is the same on every side of every artifact.
     *
     * <p>Only the modules it names are asked. A module offers only once every module it may be built
     * against does ({@link Provided}), so a named module that offers has answered this for everything
     * beyond it; and a module this compilation does not have names nothing. Asking each module's
     * whole reach instead would ask, down a chain of modules, every link of the chain once per link.
     *
     * <p>Asked of whether each offers anything and not of what it offers, so a module is told when
     * one of those stops or starts coming out and not whenever one of them declares something.
     * What each declaration offers is asked one declaration at a time where it is read
     * ({@link #reading}).
     */
    static boolean everyModuleInSightOffers(Db db, String name) {
        return everyOneOffers(db, name, db.ask(new Named(name)).value());
    }

    /** The same of the modules its rows name, which what runs them is built against as well. */
    static boolean everyModuleTheRowsNameOffers(Db db, String name) {
        return everyOneOffers(db, name, db.ask(new NamedByTheRows(name)).value());
    }

    private static boolean everyOneOffers(Db db, String name, List<String> modules) {
        for (String module : modules) {
            if (!module.equals(name) && !Reserved.isNamespace(module) && held(db, module)
                    && !db.ask(new Offers(module)).present()) {
                return false;
            }
        }
        return true;
    }

    /**
     * What another module's declaration offers, asked of this compilation one declaration at a time
     * — or null where nothing here provides it.
     */
    static Function<LinkageTarget, LinkageProjection> reading(Db db) {
        return target -> db.ask(new Projection(target)).value();
    }

    /** That a module has something to offer here ({@link Provided}), and nothing about what. */
    public record Offers(String name) implements Key<Boolean> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Boolean> compute(Db db) {
            return db.ask(new Provided(name)).present() ? Answer.of(Boolean.TRUE) : Answer.absent();
        }
    }

    /**
     * What one declaration offers another module's classes, as the module that declares it provides
     * it here.
     *
     * <p>Its own question so that a class built against a declaration is built against that one: a
     * module's classes read the declarations they read, and what else the module declares, or
     * comes to declare, is not theirs to be told about.
     */
    public record Projection(LinkageTarget target) implements Key<LinkageProjection> {
        @Override
        public String module() {
            return target.module();
        }

        @Override
        public Answer<LinkageProjection> compute(Db db) {
            if (!held(db, target.module())) {
                return Answer.absent();
            }
            Answer<Of> provided = db.ask(new Provided(target.module()));
            if (!provided.present()) {
                return Answer.absent();
            }
            LinkageProjection found = provided.value().provides().get(target);
            return found == null ? Answer.absent() : Answer.of(found);
        }
    }

    /** Whether this compilation has {@code module}, compiled here or on the path. */
    private static boolean held(Db db, String module) {
        return Front.onThePath(db, module) != null || Front.declaredHere(db, module);
    }

    /**
     * What a module's declarations offer another module's classes ({@link LinkageProjections}).
     *
     * <p>For a module compiled here, what its classes are about to offer: made out of what its
     * declarations settled, reading what the modules it is built against offer for what rests on
     * them.
     *
     * <p>For a module read off the path, made the same way out of what it published — and asked
     * only once the module has been held to what it was built against ({@link Held}), since its
     * classes are what the module offers and a module whose classes were built against something
     * else offers what they offer, not what this would work out. Held, the two are the same, and
     * that is checked: a difference is this compiler making a projection two ways.
     */
    public record Provided(String name) implements Key<Of> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Of> compute(Db db) {
            Front.FromPath.OnThePath onThePath = Front.onThePath(db, name);
            if (onThePath != null && !db.ask(new Held(name)).present()) {
                return Answer.absent();
            }
            if (!everyModuleInSightOffers(db, name)) {
                return Answer.absent();
            }
            LinkageReader reader = new LinkageReader(name, reading(db));
            Ast.Module written = db.ask(new Front.Available(name)).value();
            Answer<Map<String, Sig>> signatures = db.ask(new Bodies.Signatures(name));
            Answer<BehaviorBodies> implementations = db.ask(new Bodies.Implementation(name));
            Answer<Map<String, List<BehaviorRequirement>>> requirements =
                    db.ask(new Bodies.Requirements(name));
            Answer<DerivedSymbols> symbols = Names.derivedSymbols(db, name, reader);
            Map<String, Type> values = publishedValues(db, name, onThePath);
            // What each behavior declares of its answer, which says where a caller elsewhere
            // checks it: an answer Java supplies is checked by every class taking it back.
            Answer<Map<String, CheckedEnsures>> contracts = db.ask(new Bodies.Contracts(name));
            if (written == null || !signatures.present() || !implementations.present()
                    || !requirements.present() || !symbols.present() || values == null
                    || !contracts.present()) {
                return Answer.absent();
            }
            List<TypeKey> declarations = new ArrayList<>();
            for (Ast.Def def : written.defs()) {
                TypeKey declaration = def.declaredKey();
                // A product whose boundary representation did not come out is said where it is
                // written; how it is decoded is part of what it offers, so there is nothing to offer.
                if (symbols.value().declaredNode(declaration) instanceof Hir.Data
                        && !(symbols.value().declarations().declaration(declaration)
                                instanceof Derived.Data)) {
                    return Answer.absent();
                }
                declarations.add(declaration);
            }
            Map<TypeKey, Optional<LinkageProjection.HeldOrder>> orders =
                    orders(db, name, declarations);
            if (orders == null) {
                return Answer.absent();
            }
            Map<String, List<ValueName.Behavior>> required = new LinkedHashMap<>();
            requirements.value().forEach((behavior, each) ->
                    required.put(behavior, Requirements.names(each)));
            // Read through the reader, so what the projection reads of the declarations is what it
            // records it rests on: the compilation's own answer for what a sum's cases are would be
            // read past it. What each sum lists is read off the symbols, which read through it too.
            DeclarationKinds kinds = reader.readingKinds(Shapes.declarationKinds(db));
            SumCases sums =
                    SumCases.asWrittenOnceEach(kinds, ListedCases.asWritten(symbols.value()));
            SortedMap<LinkageTarget, LinkageProjection> provides = LinkageProjections.of(
                    new LinkageProjections.Settled(name, written.published(), declarations,
                            orders, signatures.value(), implementations.value().states(), required,
                            values, symbols.value(), kinds, sums,
                            CheckedEnsures.executable(contracts.value())),
                    reader);
            if (onThePath != null) {
                itOffersWhatItsClassesOffer(name, provides, onThePath.provides());
            }
            return Answer.of(new Of(provides, reader.read()));
        }
    }

    /**
     * How a value of each of {@code declarations} is compared as the JVM holds it, by the
     * declaration — or null where what the module declares has no answer.
     *
     * <p>Worked out from what the declarations mean, through doors that record nothing. A class
     * elsewhere that compares one of these is built against the projection saying how, and that
     * projection moves wherever this answer does; the declarations read on the way to the answer —
     * every name under a newtype, every sum of the module a case could be listed by — are not ones
     * that class links by.
     *
     * <p>A declaration compared at all is compared as a newtype held as its own {@code Comparable}
     * or as a value an enumeration places, since every other order belongs to a type no module
     * declares.
     */
    private static Map<TypeKey, Optional<LinkageProjection.HeldOrder>> orders(
            Db db, String name, List<TypeKey> declarations) {
        Answer<DerivedSymbols> symbols = Names.derivedSymbols(db, name);
        if (!symbols.present()) {
            return null;
        }
        NewtypeInners inners = Shapes.newtypeInners(db);
        DeclarationKinds kinds = Shapes.declarationKinds(db);
        SumCases sums = Shapes.sumCases(db);
        // Which enumerations list a value, worked out once for each module asked of: asked again
        // for every unit, it would read every sum of the module once per unit it declares.
        Map<String, Map<TypeKey, Set<TypeSymbol>>> listings = new HashMap<>();
        EnumerationListings listing = value -> listings
                .computeIfAbsent(value.module(), module -> TypeOps.enumerationsListing(module,
                        symbols.value().declaredNamesIn(module), kinds, sums))
                .getOrDefault(value.key(), Set.of());
        Map<TypeKey, Optional<LinkageProjection.HeldOrder>> out = new HashMap<>();
        for (TypeKey declaration : declarations) {
            Hir.Def def = symbols.value().declaredNode(declaration);
            Ordering how = def == null ? null : Ordering.of(Type.ref(def.declares()), inners,
                    kinds, sums, listing);
            LinkageProjection.HeldOrder held = switch (how) {
                case null -> null;
                case Ordering.Wrapped _ -> new LinkageProjection.HeldOrder.Natural();
                case Ordering.Places places ->
                        new LinkageProjection.HeldOrder.Places(places.enumeration());
                case Ordering.Longs _, Ordering.Natural _, Ordering.Strings _ ->
                        throw new IllegalStateException("`" + declaration + "` is ordered as "
                                + how + ", which is the order of a type no module declares");
            };
            out.put(declaration, Optional.ofNullable(held));
        }
        return out;
    }

    /**
     * What each value {@code name} publishes answers, by the value, as the module's own check
     * settled it — or null where that check has no answer.
     *
     * <p>A module off the path records exactly the values it publishes; one compiled here settles
     * every value it declares, and what it publishes is asked of its declarations.
     */
    private static Map<String, Type> publishedValues(Db db, String name,
                                                     Front.FromPath.OnThePath onThePath) {
        Map<String, Type> out = new LinkedHashMap<>();
        if (onThePath != null) {
            onThePath.valueAnswers().signatures().forEach((value, signature) -> {
                if (value instanceof ValueName.Helper helper && helper.module().equals(name)) {
                    out.put(helper.name(), signature.result());
                }
            });
            return out;
        }
        Answer<Bodies.ModuleCheck.Of> checked = db.ask(new Bodies.ModuleCheck(name));
        Answer<Hir.Module> settled = db.ask(new Bodies.Settled(name));
        if (!checked.present() || !settled.present()) {
            return null;
        }
        Preserved.SettledValues answered = checked.value().settledValues();
        for (String value : ValueEntries.publishedValues(settled.value())) {
            CompleteSignature signature =
                    answered.signatures().get(new ValueName.Helper(name, value));
            if (signature == null) {
                if (!checked.value().sound()) {
                    return null;   // refused, or not come to, and that is reported
                }
                throw new IllegalStateException("`" + name + "." + value + "` is published and"
                        + " was settled as nothing");
            }
            out.put(value, signature.result());
        }
        return out;
    }

    /**
     * That what this compiler works out a module off the path provides is what its classes record
     * they offer.
     *
     * <p>Asked of a module already held to what it was built against, and so one whose own
     * declarations and whatever of other modules they rest on are what they were when it was built.
     * Worked out from those by the rules its classes were emitted by, a projection is what it was;
     * one that is not is two ways of making a projection in this compiler, and not a fact about the
     * artifact.
     */
    private static void itOffersWhatItsClassesOffer(
            String name, Map<LinkageTarget, LinkageProjection> workedOut,
            Map<LinkageTarget, LinkageRecord> recorded) {
        Map<LinkageTarget, LinkageRecord> asRecorded = new TreeMap<>();
        workedOut.forEach((target, projection) ->
                asRecorded.put(target, LinkageRecord.of(projection)));
        if (!asRecorded.equals(recorded)) {
            List<String> differing = new ArrayList<>();
            Set<LinkageTarget> targets = new LinkedHashSet<>(recorded.keySet());
            targets.addAll(asRecorded.keySet());
            for (LinkageTarget target : targets) {
                LinkageRecord was = recorded.get(target);
                LinkageRecord now = asRecorded.get(target);
                if (was == null || now == null) {
                    differing.add(target.shown() + (was == null ? " is not recorded"
                            : " is recorded and not worked out"));
                } else if (!was.equals(now)) {
                    differing.add(target.shown() + ": " + was.movedIn(now));
                }
            }
            throw new IllegalStateException("what " + name + " provides was worked out otherwise"
                    + " than its classes record it: " + differing);
        }
    }

    /**
     * Whether a module read off the path links against what this compilation has: each declaration
     * of another module its classes were built against, held to what that declaration's module
     * offers here (spec {@code [#a-published-module-agrees-with-what-it-was-built-against]}).
     *
     * <p>Held only to modules on the path, as their classes record what they offer. A module off the
     * path reaching one compiled here is said as that ({@link Front.NeedsThisCompilation}): its
     * classes do not find it whatever it offers, and telling the author to rebuild against it would
     * fix nothing. A declaration a module off the path offers differently from what a module built
     * against it assumed is said about the module that assumed it — the one whose classes stop when
     * they reach it — and not about any module built on that one: a module that did not read the
     * declaration is not held to it.
     *
     * <p>Asked of every module read off the path, where the compilation's problems are gathered, and
     * not by whoever goes on to use some of the module.
     *
     * <p>A module compiled here is built against what it is compiled with, and agrees.
     */
    public record Held(String name) implements Key<Boolean> {
        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Boolean> compute(Db db) {
            Front.FromPath.OnThePath onThePath = Front.onThePath(db, name);
            if (onThePath == null) {
                return Answer.of(Boolean.TRUE);
            }
            // A module whose own declarations name what is no longer there is said where its names
            // are read, and a declaration its classes link against being gone is that same thing
            // said again; it is not held here until its names are.
            if (!Boolean.TRUE.equals(db.ask(new Names.Sound(name)).value())) {
                return Answer.absent();
            }
            // What each module offers, worked out once for all the declarations of it required.
            Map<String, Map<LinkageTarget, LinkageRecord>> offeredBy = new HashMap<>();
            LinkageAgreement.Held held = LinkageAgreement.of(onThePath.requires(),
                    module -> offeredBy.computeIfAbsent(module, m -> offered(db, m)));
            // A behavior the module was built requiring injected that its module no longer declares
            // is said as that (Bodies.BuiltAgainst); its classes linking against it is the
            // same missing behavior, and one problem is said once.
            Set<LinkageTarget> requiredInjected = new LinkedHashSet<>();
            for (List<ValueName.Behavior> each : onThePath.behaviorRequirements().values()) {
                for (ValueName.Behavior dependency : each) {
                    requiredInjected.add(new LinkageTarget.Behavior(dependency));
                }
            }
            List<Report> reports = new ArrayList<>();
            boolean saidElsewhere = false;
            for (LinkageAgreement.Disagreement disagreement : held.disagreements()) {
                LinkageTarget target = disagreement.target();
                if (disagreement instanceof LinkageAgreement.Disagreement.NotProvided
                        && requiredInjected.contains(target)) {
                    saidElsewhere = true;
                    continue;
                }
                Diagnostic said = switch (disagreement) {
                    case LinkageAgreement.Disagreement.NotProvided _ ->
                            Bodies.BuiltAgainst.builtAgainstAnother(
                                    new ModuleMessage.ItLinksAgainstWhatTheModuleDoesNotProvide(
                                            name, target.kind(), target.name(), target.module()),
                                    name, target.module());
                    case LinkageAgreement.Disagreement.Moved moved -> {
                        LinkageRecord.Moved first = moved.moved().getFirst();
                        yield Bodies.BuiltAgainst.builtAgainstAnother(
                                new ModuleMessage.ItWasBuiltAgainstAnotherLinkage(name,
                                        target.kind(), target.name(), target.module(),
                                        first.label(), shown(first.was()), shown(first.now())),
                                name, target.module());
                    }
                };
                reports.add(Report.raised(said));
            }
            // What its classes copied is the other half of what they were built against, held the
            // same way (spec [#a-published-module-agrees-with-what-it-copied]).
            Map<String, Map<CopyTarget, CopyRecord>> copiesOfferedBy = new HashMap<>();
            CopyAgreement.Held copies = CopyAgreement.of(onThePath.requiredCopies(),
                    module -> copiesOfferedBy.computeIfAbsent(module,
                            m -> Copies.offeredOnThePath(db, m)));
            for (CopyAgreement.Disagreement disagreement : copies.disagreements()) {
                CopyTarget target = disagreement.target();
                Diagnostic said = switch (disagreement) {
                    case CopyAgreement.Disagreement.NotProvided _ ->
                            Bodies.BuiltAgainst.builtAgainstAnother(
                                    new ModuleMessage.ItCopiedWhatTheModuleDoesNotProvide(name,
                                            target.kind(), target.name(), target.module()),
                                    name, target.module());
                    case CopyAgreement.Disagreement.AnotherConstant moved ->
                            Bodies.BuiltAgainst.builtAgainstAnother(
                                    new ModuleMessage.ItCopiedAnotherConstant(name,
                                            target.name(), target.module(), moved.was(),
                                            moved.now()),
                                    name, target.module());
                    case CopyAgreement.Disagreement.Moved moved ->
                            Bodies.BuiltAgainst.builtAgainstAnother(
                                    new ModuleMessage.ItCopiedAnotherVersion(name,
                                            target.kind(), target.name(), target.module(),
                                            moved.was().form().written()),
                                    name, target.module());
                };
                reports.add(Report.raised(said));
            }
            if (!reports.isEmpty()) {
                return Answer.absent(reports);
            }
            // A module not in this compilation, or one that did not come out, a module compiled here
            // (Front.NeedsThisCompilation), or a behavior said missing as a requirement: said where it
            // is found, and not held here.
            return held.complete() && copies.complete() && !saidElsewhere
                    ? Answer.of(Boolean.TRUE) : Answer.absent();
        }
    }

    /**
     * What {@code module} offers as a class built against it reads it, as its classes record it —
     * or null where the path does not carry it. A module compiled here is not one a module on the
     * path can link against at all ({@link Front.NeedsThisCompilation}), so what it would offer is
     * not asked.
     */
    private static Map<LinkageTarget, LinkageRecord> offered(Db db, String module) {
        Front.FromPath.OnThePath onThePath = Front.onThePath(db, module);
        return onThePath == null ? null : onThePath.provides();
    }
    /** One side of a fact that moved, as a report shows it; a dash where that side says nothing. */
    private static String shown(String fact) {
        return fact == null ? "—" : fact;
    }
}
