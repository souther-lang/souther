package souther.compiler.check;

import souther.compiler.identity.DecidedByTheRest;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.Position;
import souther.compiler.observe.ValueTypes;
import souther.compiler.observe.WhichValue;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.Map;
import java.util.Objects;

/**
 * What reading a module's declarations as a static analysis takes: the scope the names resolve in,
 * where the clauses in the representation it reads come from, and where a clause it reports about
 * is written.
 *
 * <p>Together because a reading takes them all, and for no reason beyond that. Most of what carries
 * this reads only the scope and hands the rest on; separated, those would thread several arguments
 * where they thread one, which is plumbing rather than a distinction anyone makes.
 *
 * <p><b>It states no relation between them.</b> Not that they are the same module's, not that one
 * answers for the other, not that a declaration reached through the scope is one the lookup has.
 * There is nothing of that kind to state: a scope belongs to the module being read, and a clause
 * belongs to the declaration that wrote it, wherever that was. This used to require that the scope
 * and the lookup named one module, which is exactly the claim that made an imported declaration's
 * clauses come back in whatever representation the reader happened to hold, so the requirement is
 * gone and nothing here or in a constructor puts it back.
 *
 * <p>Nothing else about the reading goes in here. What a reading may spend is a bound on the work
 * and not part of what is being read ({@link ReadingPolicy}), and it stays a separate argument:
 * joined, how much a declaration may cost and where its clauses come from would be one value, and a
 * caller changing either would be changing both.
 *
 * <p>{@link Origin} is not of that kind and is here for the opposite reason: it says nothing about
 * what is read and everything about which source this is. The pair itself cannot say — a scope and
 * a lookup are capabilities, so two of them built from one compilation for one module are two
 * objects that answer alike and compare unlike — and a reader that wanted to know whether two
 * readings were of the same source would be left comparing capabilities. So whoever makes one says
 * which it is, where it is made.
 *
 * @param symbols    the module's resolved scope
 * @param invariants where a declaration's clauses in the representation this reads are answered from
 * @param declarations what a check asks of a declaration it did not write ({@link DeclarationAccess}).
 *                   What a declaration says is answered there from the declaration itself: which
 *                   clauses it has, what each of them states and what it spreads are all read from
 *                   it, and that is what a reading of a declaration's rules is built on. Beside
 *                   {@code invariants} and not inside it: {@code invariants} is the tree a module
 *                   expanded its own clauses into, which is what a declaration answering for itself
 *                   reads and what nothing reading another module's declaration may
 * @param newtypes   which declarations were written as one value wearing a name. Not a further
 *                   form beside the ones {@code declarations} tells apart: a product written over
 *                   again as a sum changes form and is no more a newtype than it was, so a reader
 *                   asking only this keeps its answer through that edit. Nor is it what the
 *                   declaration wraps, which is answered at a different time: whether a
 *                   declaration wears one value was settled when the module was indexed, and what
 *                   it wraps is not settled until the names in it resolve
 * @param bindings   which binding each field a declaration reaches is, which is what a clause of
 *                   that declaration resolves its own names against. Beside {@code declarations}
 *                   and not inside it: what a field is called and which of them it is are settled
 *                   where the declaration's includes resolve, and what any of them holds is a
 *                   different answer that moves at different times — an edit that only retypes a
 *                   field moves that and leaves the bindings where they were
 * @param written    where a clause of a declaration is written, for the sentences this reading
 *                   produces that point at one. Beside {@code invariants} and not inside it: what a
 *                   clause states is what the reading is built on, and where it is written is what
 *                   one sentence puts a caret under. Answered together, an edit that moves a clause
 *                   and changes nothing it states is an edit that changes what the model says
 * @param origin     which source this is, for a reader telling two of them apart
 */
public record RuleReadingSource(Symbols symbols, ExpandedClauseLookup invariants,
                                DeclarationAccess declarations, DeclarationNewtypes newtypes,
                                FieldBindings bindings, ClauseLocations written, Origin origin,
                                @DecidedByTheRest TypeViews views,
                                @DecidedByTheRest FoldedValue.Kept folds) {

    public RuleReadingSource {
        if (symbols == null || invariants == null || declarations == null || newtypes == null
                || bindings == null || written == null || origin == null || views == null
                || folds == null) {
            throw new IllegalArgumentException(
                    "reading a declaration's rules takes a scope, somewhere to read clauses from,"
                            + " somewhere to ask what a declaration says, somewhere to read where"
                            + " one is written, and which source that is");
        }
    }

    /** The same source whatever it has worked out of its types: that is decided by the rest. */
    @Override
    public boolean equals(Object other) {
        return other instanceof RuleReadingSource that && symbols.equals(that.symbols)
                && invariants.equals(that.invariants) && declarations.equals(that.declarations)
                && newtypes.equals(that.newtypes) && bindings.equals(that.bindings)
                && written.equals(that.written) && origin.equals(that.origin);
    }

    @Override
    public int hashCode() {
        return Objects.hash(symbols, invariants, declarations, newtypes, bindings, written,
                origin);
    }

    /** A source that has worked out nothing yet of what its types are. */
    public RuleReadingSource(Symbols symbols, ExpandedClauseLookup invariants,
                             DeclarationAccess declarations, DeclarationNewtypes newtypes,
                             FieldBindings bindings, ClauseLocations written, Origin origin) {
        this(symbols, invariants, declarations, newtypes, bindings, written, origin,
                new TypeViews(), new FoldedValue.Kept());
    }

    /**
     * A source whose reader has not been handed what the declarations wrap, which binding each of
     * their fields is, what any of those fields holds nor where it stands.
     *
     * <p>All four are read off {@code symbols} instead, which is what a reading built out of a
     * scope alone can answer from — each by the walk that owns the question. Every caller of this
     * is a reading that has not crossed the cut.
     */
    public RuleReadingSource(Symbols symbols, ExpandedClauseLookup invariants,
                             PublishedDeclarations published, DeclarationKinds kinds,
                             DeclarationNewtypes newtypes, ClauseLocations written) {
        this(symbols, invariants, DeclarationAccess.asWritten(symbols, published, kinds), newtypes,
                FieldBindings.asWritten(symbols), written);
    }

    /** A source made for a reading of its own, which nobody else can name. */
    public RuleReadingSource(Symbols symbols, ExpandedClauseLookup invariants,
                             DeclarationAccess declarations, DeclarationNewtypes newtypes,
                             FieldBindings bindings, ClauseLocations written) {
        this(symbols, invariants, declarations, newtypes, bindings, written,
                AReadingOfItsOwn.next());
    }

    /**
     * Which value {@code observed} is, standing where a value of {@code declared} does, without
     * the names that type wears — or null where some part of it was not read. As far as the
     * observation alone says where {@code declared} is null.
     */
    public WhichValue whichValue(ObservedValue observed, Type declared) {
        if (declared == null) {
            return WhichValue.of(observed);
        }
        TypeView view = viewOf(declared);
        return WhichValue.of(ObservedValue.inside(view.wrappers(), observed),
                Position.at(inners().terminal(declared)), ValueTypes.over(this::fieldsOf));
    }

    /** What each field of {@code owner} is declared as, {@code value} being the one of a name worn
     *  over one value. */
    private Map<String, Type> fieldsOf(TypeSymbol owner) {
        Type wraps = owner instanceof TypeSymbol.AtModule at ? inners().of(at.key()) : null;
        return wraps != null ? Map.of(NewtypeInners.THE_ONE_VALUE, wraps)
                : viewOf(Type.ref(owner)).shape() instanceof Shape.Product record
                        ? record.fields() : Map.of();
    }

    /** What a value of {@code type} is under these declarations, worked out once for each. */
    public TypeView viewOf(Type type) {
        return views.of(type, this::viewed);
    }

    private TypeView viewed(Type type) {
        return TypeView.of(type, inners(), symbols, kinds(), sums());
    }

    /** Whether what stands at a position of {@code stands}, read as one of {@code type}, is the
     *  number the position holds ({@link Carrier#countedAlike}). So is one at a position nothing
     *  says the type of, which is counted on no order. */
    public boolean countedAlike(Type type, Type stands) {
        return stands == null || Carrier.countedAlike(type, stands, declarations);
    }

    // Each question asked of the declarations, for a reader that asks one of them.

    public PublishedDeclarations published() {
        return declarations.published();
    }

    public DeclarationKinds kinds() {
        return declarations.kinds();
    }

    public NewtypeInners inners() {
        return declarations.inners();
    }

    public EffectiveFieldTypes fieldTypes() {
        return declarations.fieldTypes();
    }

    public FieldLayout layout() {
        return declarations.layout();
    }

    public SumCases sums() {
        return declarations.sums();
    }

    /**
     * Which source a reading was made from.
     *
     * <p>Two readings are of one source when their sources have one origin. That is what a lender of
     * readings asks, and it is asked of this rather than of the pair above for the reason the pair
     * cannot answer it.
     *
     * <p>What it may say is written where a source is made and nowhere else. A source built by
     * whoever is reading is one of its own, which nothing shares; the one a compilation reads a
     * module's rules under is made where its sources are ({@link TheCompilationsSources}), from
     * what the compilation answers rather than from anything a reader brings. Left as a name
     * anybody could write, a reader assembling a scope of its own could have said its source was
     * the compilation's, and been handed a reading of rules it was not reading.
     */
    public sealed interface Origin permits AModulesRules, AReadingOfItsOwn {}
}
