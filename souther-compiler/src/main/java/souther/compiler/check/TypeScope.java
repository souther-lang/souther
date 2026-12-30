package souther.compiler.check;

import souther.compiler.ast.WrittenName;
import souther.compiler.types.Denotation;
import souther.compiler.types.TypeKey;
import souther.compiler.types.LanguageCaseId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeReachName;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a type name written in this module means here.
 *
 * <p>Everything about "here": what a bare spelling denotes, which module a qualifier names, what an
 * alias reaches, how a type is written back. A spelling means something in the module that wrote it,
 * so a spelling never reaches this from anywhere else, and nothing that takes an identity belongs on
 * it — {@link Declarations} answers what an identity is a declaration of, and does not need to know
 * which module is asking.
 *
 * <p>The two used to be one object holding both, and which of them a reader was asking was
 * something it worked out for itself: a spelling nothing here writes and a declaration that did not
 * come out are different absences, and reading one for the other is how a name came to be answered
 * against the wrong module.
 *
 * <p>Not {@link Scope}, which is what a body may name where an expression is being typed. That one
 * is about a position inside a definition; this one is about the module.
 *
 * <p>Reads {@link Registry} for what other modules expose and for which modules there are, which are
 * facts about them rather than about here. It does not read declarations: a qualified name is
 * answered against what this compilation declares, so that the language\'s own vocabulary —
 * reachable bare and under no qualifier — cannot be reached through one.
 */
public final class TypeScope {

    private final String module;
    /** What a name written here means: this module\'s own definitions plus the imported ones, and
     * what each {@code import ... as} alias reaches. Asked rather than held, for the reason
     * {@link Denoting} gives.
     *
     * <p>Not every qualifier is an alias. A module of the compilation is one under its own name,
     * which {@link #moduleOfQualifier} reads off the registry — listed here instead, a scope could
     * not be built without naming every module of the compilation up front. */
    private final Denoting names;
    private final Registry<?> registry;
    /** The bare names the language itself declares, reachable on the lowest rung of every module's
     *  scope. A value rather than a table this reaches for: what the language declares is settled
     *  before any module is resolved against it, and the one reader that resolves the library itself
     *  is resolving the very declarations this would otherwise be asking it for.
     *
     *  <p>Both callers hand over the set the library froze, so the copy below is the no-op
     *  {@code Set.copyOf} makes of an immutable set. One of them used to pass a map's key view
     *  instead, and copied it again for every module of every compilation. */
    private final Map<String, TypeSymbol> languageNames;

    TypeScope(String module, Denoting names, Registry<?> registry,
              Map<String, TypeSymbol> languageNames) {
        this.module = module;
        this.names = names;
        this.registry = registry;
        this.languageNames = Map.copyOf(languageNames);
    }

    /** The module being compiled. */
    public String module() {
        return module;
    }

    /**
     * What a written case name denotes. Beside the data cases a module declares or imports, an arm may
     * name a case of a primitive-headed union: the primitive itself ({@code Int} in {@code Int |
     * DivisionByZero}), or one of the error cases the runtime declares rather than any module. Null
     * when it is none of those.
     */
    Denotation resolveCase(WrittenName written) {
        // Both sets are read from the tables that close them rather than spelled again here. Written
        // out, each list was the set as it stood when somebody last looked: a primitive added to the
        // language resolved nowhere as an arm's name, and a case the runtime declares would be a name
        // this answered nothing for.
        String spelling = written.canonical();
        Type.Prim primitive = Type.Prim.named(spelling);
        if (primitive != null) {
            return new Denotation.Denotes(TypeSymbol.primitive(spelling));
        }
        LanguageCaseId given = LanguageCaseId.named(spelling);
        if (given != null && given.isNamedAsALanguageCase()) {
            return new Denotation.Denotes(new TypeSymbol.LanguageCase(given));
        }
        return resolve(written);
    }

    /** What the written name {@code written} denotes here. Accepts a bare name, a
     * module-qualified one ({@code probe.b.金額}) and an alias-qualified one ({@code B.金額}).
     * Visibility is enforced: a qualified name must be exposed by the module that declares it.
     *
     * <p>"Here" is the whole story: a name is resolved in the module that wrote it, by that module's
     * own {@link Resolve} pass, so this never has to answer for a spelling written somewhere else.
     */
    Denotation resolve(WrittenName written) {
        return resolveSpelling(written.canonical());
    }

    /** As above, of the spelling itself. Private: a spelling reaches this only from a name of this
     *  module's own text, which is what a {@link WrittenName} is and a bare string is not. */
    private Denotation resolveSpelling(String written) {
        int dot = written.lastIndexOf('.');
        if (dot < 0) {
            Denotation name = names.of(written);
            if (!(name instanceof Denotation.NotInScope)) {
                return name;
            }
            // What the language declares is nameable everywhere, on the lowest rung: a module's own
            // declaration or import of the same name is what the name means there. Which
            // declaration a spelling reaches is the library's answer and not one worked out here.
            TypeSymbol language = languageNames.get(written);
            return language != null
                    ? new Denotation.Denotes(language) : Denotation.NOT_IN_SCOPE;
        }
        String target = moduleOfQualifier(written.substring(0, dot));
        if (target == null) {
            return Denotation.NOT_IN_SCOPE;
        }
        String bare = written.substring(dot + 1);
        // Asked rather than assembled: an address is not an identity until something declares one
        // there, and what comes back is that identity or nothing.
        TypeSymbol denoted = registry.identify(new TypeKey(target, bare));
        return denoted != null && exposes(target, bare)
                ? new Denotation.Denotes(denoted) : Denotation.NOT_IN_SCOPE;
    }

    /** Whether {@code name} is declared in another module (spec §modules). What the language gives
     *  is declared by no module of any compilation, so it is not this one's. */
    public boolean isForeign(TypeSymbol name) {
        return !(name instanceof TypeSymbol.AtModule at) || !at.module().equals(module);
    }

    /**
     * How this module writes {@code type} — the one thing a writer of surface text cannot work out
     * from the type itself.
     *
     * <p>A section of {@link #resolve} rather than its inverse. Several spellings reach one
     * declaration — {@code Amount}, {@code up.Amount} and {@code lib.Amount} may all be it — so
     * there is no inverse to have; this picks one of them, and what it picks resolves back to the
     * type it was asked about. That is the whole of the contract, and it is what a generated row
     * being writable means.
     *
     * <p>Read back by whichever reader reads the position the name is written at, which for the
     * language's own vocabulary is not this one: a primitive and the runtime's error cases are
     * {@link #resolveCase}'s to answer, and {@code resolve} says nothing about them. They are
     * written as themselves wherever they are written, so the section holds there through that
     * reader.
     *
     * <p>Bare only where the bare spelling means this very declaration. Asked as "is the name in
     * scope" instead, a module that declares an {@code Amount} of its own and reaches another
     * module's under an alias would write the imported one bare, and the reference would name the
     * declaration it is not — silently, since both spellings resolve.
     *
     * <p>An alias is chosen by name where a module has more than one, so that two runs of the same
     * compilation write one reference. Nothing here picks the alias for being better than the
     * others; it picks it for being the same one every time.
     *
     * <p>So a bare name is answered only where the bare name means this type <em>here</em>, and
     * that is one question for every kind of type. A primitive's spelling is reserved (E1502), so
     * nothing can be standing on it. The runtime namespace's own data is not reserved and is the
     * lowest rung of a module's scope — a module declaring a {@code RoundingMode} of its own takes
     * the spelling, and the language's one has no other, so it is unnameable there rather than bare
     * (ADR-0087).
     *
     * <p>A qualified name reaches only what its module exposes, so a type another module keeps to
     * itself has no name here at all, and neither has one whose module's name is an alias of
     * another module here. That happens without anything being wrong with the model: a
     * sum is reached through its module and its cases through the sum, so a case a module does not
     * expose is a value a reader takes and cannot write. It is answered as
     * {@link TypeReachName.Unnameable} rather than as the qualified spelling, which would resolve to
     * nothing wherever it was put.
     *
     * <p>As a row writes it in an expression, where a value of this module takes the names under
     * it: with a value {@code a}, {@code a.Id} is a field of that value and no type of a module
     * {@code a}. A type position names no value, and {@link #reachAsAType} answers for one.
     */
    public TypeReachName reach(TypeSymbol type) {
        return reach(type, qualifier -> names.isAValueToTheRows(rootOf(qualifier)));
    }

    /** The same where only a type may be written: in a signature, or before the braces of a
     *  record. */
    public TypeReachName reachAsAType(TypeSymbol type) {
        return reach(type, _ -> false);
    }

    private static String rootOf(String qualifier) {
        int dot = qualifier.indexOf('.');
        return dot < 0 ? qualifier : qualifier.substring(0, dot);
    }

    /** {@code taken} is whether a qualifier means something else where the name is written. */
    private TypeReachName reach(TypeSymbol type, Predicate<String> taken) {
        // A primitive's spelling, which nothing may take: `Int` is written `Int` everywhere. And
        // any type whose bare spelling means this very declaration here.
        if (type instanceof TypeSymbol.Primitive
                || type.equals(names.of(type.name()) instanceof Denotation.Denotes d
                        ? d.type() : null)) {
            return new TypeReachName.Bare(type);
        }
        // What the language and its library declare is written bare and only bare, and only while
        // nothing else here is: the module that writes one is not a qualifier a source names it by,
        // so a module declaring the spelling leaves it with no name at all. Asked of the library
        // rather than read off the identity's module — that a declaration is the library's is one
        // fact, and how a source may write it is another, and reading the second off the first is
        // what tied a naming rule to a spelling.
        //
        // One branch for both kinds. `Some` and `None` were answered a second time above, bare
        // whatever else was in scope, which is the same answer everywhere a module may not take
        // the spelling and the wrong one anywhere it may.
        if (type instanceof TypeSymbol.LanguageCase
                || type.equals(languageNames.get(type.name()))) {
            return inScope(type.name()) ? new TypeReachName.Unnameable(type)
                    : new TypeReachName.Bare(type);
        }
        // What is left is reached through the module that declares it, so what is left has one.
        if (!(type instanceof TypeSymbol.AtModule at) || !exposes(at.module(), at.name())) {
            return new TypeReachName.Unnameable(type);
        }
        String alias = null;
        for (String each : names.aliases()) {
            if (at.module().equals(names.moduleOfAlias(each))
                    && (alias == null || each.compareTo(alias) < 0) && !taken.test(each)) {
                alias = each;
            }
        }
        if (alias != null) {
            return new TypeReachName.ViaAlias(alias, at);
        }
        // Where this module calls another one that, the module's own name reaches the other one.
        return names.moduleOfAlias(at.module()) != null || taken.test(at.module())
                ? new TypeReachName.Unnameable(at) : new TypeReachName.ViaModule(at);
    }

    /**
     * The module of this compilation that exposes {@code name}, or null where that is not exactly
     * one module.
     *
     * <p>Asked where a bare name resolved to nothing, so that a name left off an import list is told
     * apart from a name nothing declares. This module is not among them: what it declares is already
     * in scope, so reaching here means it does not.
     *
     * <p>Exactly one, because the answer is written into a report as the module to reach for. Two
     * modules exposing the spelling makes naming either one a guess, and a guess in a hint is worse
     * than the silence it replaces — the reader is already being told the name is not in scope.
     */
    public String moduleExposing(String name) {
        String found = null;
        for (String other : new java.util.TreeSet<>(registry.moduleNames())) {
            if (other.equals(module) || !registry.exposedBy(other).contains(name)) {
                continue;
            }
            if (found != null) {
                return null;
            }
            found = other;
        }
        return found;
    }

    /** The module a qualifier names — a module of this compilation, or an import alias — or null
     * when it names none. Used to tell "unknown module" apart from "unknown type in a known
     * module". */
    public String moduleOfQualifier(String qualifier) {
        String alias = names.moduleOfAlias(qualifier);
        if (alias != null) {
            return alias;
        }
        return registry.hasModule(qualifier) ? qualifier : null;
    }

    /** Every qualifier a reference may carry here — what a "did you mean" may offer for one. */
    public Set<String> qualifiers() {
        Set<String> all = new LinkedHashSet<>(registry.moduleNames());
        all.addAll(names.aliases());
        return all;
    }

    /** Whether {@code name} is reachable here as a bare name. */
    public boolean inScope(String name) {
        return !(names.of(name) instanceof Denotation.NotInScope);
    }

    /** The bare names reachable here — what a "did you mean" suggestion may offer. */
    public Set<String> namesInScope() {
        return names.spellings();
    }

    /**
     * Every bare spelling that reaches a name here, and the name it reaches.
     *
     * <p>The pair, which is what resolving a name answers. A spelling in scope standing for nothing
     * is not here — it reaches no name — and it is still reachable, which {@link #namesInScope}
     * answers. Two absences, two questions: whether a spelling may be written is the second, and
     * what writing it would mean is this one.
     */
    public Map<String, TypeSymbol> denotedNames() {
        Map<String, TypeSymbol> named = new LinkedHashMap<>();
        for (String spelling : names.spellings()) {
            if (names.of(spelling) instanceof Denotation.Denotes d) {
                named.put(spelling, d.type());
            }
        }
        return named;
    }

    /** The names reachable here, canonical. A name in scope standing for nothing names no
     * declaration, so it is reachable and not among these. */
    public Collection<TypeSymbol> visibleNames() {
        return new LinkedHashSet<>(denotedNames().values());
    }

    /** Whether the module that declares {@code name} exposes it — its own names always count. */
    public boolean isExposed(TypeSymbol name) {
        // What the language and its library give is reachable from everywhere and kept from nobody,
        // which is the language's to say and not a clause's: a rule about what a module keeps to
        // itself is a rule about a module of the compilation, and `souther.decimal` is not one.
        if (!(name instanceof TypeSymbol.AtModule at)
                || name.equals(languageNames.get(name.name()))) {
            return true;
        }
        return exposes(at.module(), at.name());
    }

    /** Whether {@code moduleName} exposes {@code name} (dropping any {@code .decoder} member). */
    private boolean exposes(String moduleName, String name) {
        if (moduleName.equals(module)) {
            return true;   // a module reaches its own definitions whether it exposes them or not
        }
        return registry.exposedBy(moduleName).contains(name);
    }
}
