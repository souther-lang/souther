package souther.compiler.partition;

import souther.compiler.ast.Hir;
import souther.compiler.ast.WrittenName;
import souther.compiler.check.Carrier;
import souther.compiler.cst.CstLexer;
import souther.compiler.diag.Region;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Place;
import souther.compiler.diag.SourcePos;
import souther.compiler.inputs.TermPath;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.FixtureReferenceOrigin;
import souther.compiler.types.ReachName;
import souther.compiler.types.RuleOrigin;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.TypeReachName;
import souther.compiler.types.ValueName;
import souther.exact.ExactDecimals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.function.UnaryOperator;

/**
 * A value written the way a row writes it — {@code Amount(0)}, {@code None}, {@code Overseas} — held
 * both as the text a person reads and as the tree a decoder builds.
 *
 * <p>Two forms of one value, because the two questions asked of it are different. What goes into a
 * generated row is text, and only text: the row is printed for someone to complete, so nothing about
 * it is a built object. Whether it can be built at all is a different question, and the only honest way
 * to answer it is to build it, which needs the tree. Deriving one from the other would mean either a
 * parser for the text or a printer for what a decoder saw, and both would be a second spelling of the
 * same value with its own way of disagreeing.
 *
 * <p>The tree carries what its names denote, because that is what a fixture is read by. A construction
 * is reached by the type it names, not by the spelling — so the type is put there when the value is
 * made, where it is known, rather than looked up again from the text.
 *
 * <p>Every name a value here wears arrives as a {@link TypeReachName}, so that the two forms are
 * written from one answer. What the tree denotes and what the text spells are the two halves of one
 * reference, and nothing here decides either: a type declared as {@code Amount} is written
 * {@code up.Amount} by a module that reached it through an alias, and a generator that spelled the
 * declaration's own name offered a row nobody could paste while handing the reader a name it
 * resolved to something else (issue #696).
 *
 * <p>A third form for telling values apart: {@code meaning}, the text the value is written out as
 * when it is read back from a build ({@link SeedFixtures#written}). A value written by the name of a
 * {@code let} and the same value written out are two {@code text}s and one {@code meaning}, so a
 * question of whether two rows put in the same value is asked of {@code meaning}, and what a reader
 * is shown is {@code text}.
 *
 * <p>Set only where the generator writes one value in more than one way: the templates it composes
 * against a value the module states, which are written by the name, by a spread over it, and by
 * what a run read back ({@link WrittenOut}). Every other constructor here writes a value in the one
 * way it writes it, so {@code meaning} is the text; it is not the language's equality of values,
 * which asks the type of the position ({@code Set<Int>} holds {@code [1, 2]} and {@code [2, 1]}
 * as one value) and is {@code Comparisons.same}'s to say.
 *
 * @param spelled what a row prints
 * @param value   what a decoder builds
 * @param means   the value written out, which two spellings of one value share
 */
public record FixtureTemplate(FixtureText spelled, Hir.Expr value, FixtureText means) {

    /** Nothing generated is anywhere, and a fixture built here is never quoted back at a source. */
    private static final SourcePos NOWHERE = new SourcePos(0, 0);

    /** And nothing generated was written over anything: a row is text this builds, not text anyone
     *  typed, so there is no stretch of any file to underline. */
    private static final Region NO_SOURCE = null;

    /** The same value and spelling, meaning {@code written} out. */
    public FixtureTemplate meaningAs(String written) {
        return new FixtureTemplate(spelled, value, FixtureText.word(written));
    }

    /** A value whose spelling is all it is known by. */
    public FixtureTemplate(String text, Hir.Expr value) {
        this(FixtureText.word(text), value);
    }

    private FixtureTemplate(FixtureText spelled, Hir.Expr value) {
        this(spelled, value, spelled);
    }

    /** What a row prints. */
    public String text() {
        return spelled.written();
    }

    /** The value written out, which two spellings of one value share. */
    public String meaning() {
        return means.written();
    }

    public static FixtureTemplate integer(long value) {
        // The smallest Int has no magnitude an Int holds, so it is one literal, as the source reads it.
        if (value == Long.MIN_VALUE) {
            return new FixtureTemplate(Long.toString(value), new Hir.IntLit(value, NOWHERE, NO_SOURCE));
        }
        Hir.Expr magnitude = new Hir.IntLit(Math.abs(value), NOWHERE, NO_SOURCE);
        return new FixtureTemplate(Long.toString(value),
                value < 0 ? new Hir.Neg(magnitude, NOWHERE, NO_SOURCE) : magnitude);
    }

    /**
     * A decimal, written at its own scale — or {@code null} where a model's own decimals put it far
     * enough from an ordinary one that plain notation would cost more than building it did.
     *
     * <p>Exponent notation is not the answer here the way it is in a report: this language's grammar
     * has none for a {@code Decimal} literal, so a row written that way would not be one a reader
     * could paste back. Refusing it is the sound answer with less — the same one a candidate the
     * rules admit nothing at already gets ({@link Generator.UnresolvedCombination.Reason#NOTHING_COMPOSES_ONE}) —
     * rather than the cost every other place that writes such a value is already held to answering
     * for.
     */
    public static FixtureTemplate decimal(BigDecimal value) {
        BigDecimal stripped = ExactDecimals.leastDigits(value);
        if (!ExactDecimals.fitsPlainNotation(stripped)) {
            return null;
        }
        String written = stripped.toPlainString();
        BigDecimal magnitude = value.abs();
        Hir.Expr literal = new Hir.DecimalLit(magnitude, NOWHERE, NO_SOURCE);
        return new FixtureTemplate(written + "m",
                value.signum() < 0 ? new Hir.Neg(literal, NOWHERE, NO_SOURCE) : literal);
    }

    /**
     * A string, written the way the language reads one back.
     *
     * <p>Every escape a string literal has, because a row is offered as text to paste into a model and
     * has to come back as the value it was made from. A tab or a newline written as itself would end
     * the line the row is on as well.
     */
    public static FixtureTemplate string(String value) {
        return new FixtureTemplate(CstLexer.literalOf(value),
                new Hir.StringLit(value, NOWHERE, NO_SOURCE));
    }

    public static FixtureTemplate bool(boolean value) {
        return new FixtureTemplate(Boolean.toString(value), new Hir.BoolLit(value, NOWHERE, NO_SOURCE));
    }

    /** A date, written the way a row writes one: the constructor applied to an ISO 8601 string. */
    public static FixtureTemplate date(String iso) {
        return temporal("Date", iso);
    }

    public static FixtureTemplate time(String iso) {
        return temporal("Time", iso);
    }

    public static FixtureTemplate dateTime(String iso) {
        return temporal("DateTime", iso);
    }

    public static FixtureTemplate instant(String iso) {
        return temporal("Instant", iso);
    }

    /**
     * Every temporal is written the same way — the type's name applied to its ISO 8601 text — so the
     * four share this rather than repeating it and letting one of them drift.
     *
     * <p>A temporal is the language's own vocabulary rather than any module's declaration, so the
     * name is the library namespace applied, which is what the same call written in a source reaches
     * ({@link ValueName.Stdlib#namespace}). No module renames it and none has to be asked how it
     * writes it.
     */
    private static FixtureTemplate temporal(String type, String iso) {
        // The namespace applied, which builds a primitive rather than reaching an operation — so
        // the reference says namespace, and no reader that emits calls can be handed it.
        ValueName.Stdlib.Namespace namespace = ValueName.Stdlib.namespace(type);
        return new FixtureTemplate(type + "(" + CstLexer.literalOf(iso) + ")",
                Hir.Apply.synthetic(type, new ReachName.TheNamespace(namespace), null,
                        new ApplicationOrigin.ComposedFixture(),
                        List.of(new Hir.StringLit(iso, NOWHERE, NO_SOURCE)), NOWHERE, NO_SOURCE));
    }

    /** The absent optional, which the language names rather than any module. */
    public static FixtureTemplate none() {
        ValueName.Builtin none = ValueName.Builtin.NONE;
        return new FixtureTemplate("None",
                Hir.Var.denoting(WrittenName.synthetic("None", NOWHERE),
                        new ReachName.InScope(none)));
    }

    /** A case that carries nothing: naming it is constructing it. */
    public static FixtureTemplate unitCase(TypeReachName.Written type) {
        String written = type.rendered();
        ValueName.OfType named = new ValueName.OfType(written, type.denotes());
        return new FixtureTemplate(written,
                Hir.Var.denoting(WrittenName.synthetic(written, NOWHERE),
                        new ReachName.InScope(named)));
    }

    /**
     * A count written as the value it stands for, wrapped where the position wears a name.
     *
     * <p>The one place a count becomes something a row carries. Which literal a count is written as
     * is the carrier's answer and is taken from it — spelled out per caller instead, a date-time's
     * second count reached a row as an {@code Int}, and the decoder turned it down with nothing said
     * about why.
     *
     * <p>Null where the case at {@code at} is one this module cannot name — a case the module
     * declaring it does not expose, which a value can be of and no author can write down. Every
     * other carrier writes a literal, which needs no name from anyone.
     *
     * <p>Null too where no value of the order stands at {@code at}. A count is arithmetic and the
     * order it is a count on may stop: a time of day counts seconds from midnight and has 86400 of
     * them, so the count below its first is a count no time has. Asked of the order's own ends
     * ({@link Carrier#extent()}) rather than restated here, since a second statement of where an
     * order stops is a second thing to keep true. What such a point leaves is a point nothing
     * composes a value at, which is what the callers already read a null as.
     *
     * <p>Bare. Which names the value wears at the position it is going to is a different question
     * with its own answer ({@link WornNames#under}), taken from the reading of that position;
     * answered here as well, it was answered one layer deep, and a value of a newtype over a newtype
     * came back missing the name in the middle.
     */
    public static FixtureTemplate on(Carrier carrier, Place at, TypeReachName.Naming naming) {
        if (carrier.onTheGrid(at) == null) {
            return null;
        }
        return switch (carrier) {
            case Carrier.Whole _ -> integer(Count.number(at).at().longValueExact());
            case Carrier.Dense _ -> decimal(Count.number(at).at());
            // Written by the carrier, so the text on a row and the text in a report are the same
            // text. Spelled here as well, the two could differ at midnight and nowhere else.
            case Carrier.Days _ -> date(carrier.written(at));
            case Carrier.Seconds _ -> dateTime(carrier.written(at));
            case Carrier.SecondsOfDay _ -> time(carrier.written(at));
            case Carrier.Nanos _ -> instant(carrier.written(at));
            // Naming a case builds it, which is what a row writes at such a position — never the
            // place the case takes in its declaration.
            case Carrier.Ordinal ordinal ->
                    naming.of(ordinal.caseAt(at)) instanceof TypeReachName.Written written
                            ? unitCase(written) : null;
            // A string stands for itself, so what a row carries is the string, escaped the way the
            // language reads one back.
            case Carrier.Text _ -> string(at.spelled());
        };
    }

    /**
     * The value a bare scalar template stands for, which is what {@link #on} wrote — or null where
     * this is no such template: a value wearing a name, a case, a container.
     *
     * <p>The other direction of {@link #on} and the one place it is read back, so a value built as
     * a template and one read off a run are the same value. A temporal is told from a newtype
     * around a string by the type's own name, which is all {@link #temporal} writes.
     */
    public ObservedValue observed() {
        return switch (value) {
            case Hir.IntLit lit -> new ObservedValue.Integer(lit.value());
            case Hir.DecimalLit lit -> new ObservedValue.Decimal(lit.value());
            case Hir.StringLit lit -> new ObservedValue.Text(lit.value());
            case Hir.Neg(Hir.IntLit lit, _, _) -> new ObservedValue.Integer(-lit.value());
            case Hir.Neg(Hir.DecimalLit lit, _, _) ->
                    new ObservedValue.Decimal(lit.value().negate());
            case Hir.Apply apply when apply.args().size() == 1
                    && apply.args().getFirst() instanceof Hir.StringLit iso
                    && List.of("Date(", "Time(", "DateTime(", "Instant(")
                            .stream().anyMatch(text()::startsWith) ->
                    new ObservedValue.Temporal(iso.value());
            default -> null;
        };
    }

    /**
     * A newtype around one value, written in the call form a row writes it in (ADR-0032).
     *
     * <p>The application says where the construction came from and the name says what is applied,
     * which is how the same call reads when a source wrote it: applying a type is the newtype taking
     * what it wraps.
     */
    public static FixtureTemplate newtype(TypeReachName.Written type, FixtureTemplate inner) {
        String written = type.rendered();
        ValueName.OfType named = new ValueName.OfType(written, type.denotes());
        return new FixtureTemplate(
                FixtureText.around(written + "(", List.of(inner.spelled()), ")"),
                Hir.Apply.synthetic(written, new ReachName.InScope(named), null,
                        new ApplicationOrigin.ComposedFixture(), List.of(inner.value()), NOWHERE,
                        NO_SOURCE));
    }

    /** No elements. A list, a set and a map are all written this way in a fixture: what the position
     * is decides what the empty brackets become. */
    public static FixtureTemplate emptyCollection() {
        return collection(List.of());
    }

    /**
     * A collection of what it holds, in the order the elements were chosen.
     *
     * <p>The same brackets for all three, for the same reason the empty one has them: a fixture writes
     * a set as its elements and a map as its entry pairs, and which of them the brackets are is what
     * the position declares rather than anything spelled here.
     */
    public static FixtureTemplate collection(List<FixtureTemplate> elements) {
        List<Hir.Expr> values = new ArrayList<>();
        List<FixtureText> written = new ArrayList<>();
        for (FixtureTemplate each : elements) {
            values.add(each.value());
            written.add(each.spelled());
        }
        return new FixtureTemplate(FixtureText.around("[", written, "]"),
                new Hir.ListLit(List.copyOf(values), SourceConstructOrigin.unwritten(), NOWHERE,
                        NO_SOURCE));
    }

    /**
     * The elements of several collections written one after another as one collection — or null
     * where one of them is not a collection written bare, which a newtype around one is not.
     *
     * <p>The text of each is read as {@link #collection} wrote it, the elements between the
     * brackets, so that what is joined is spelled as it was and the tree is the elements of each in
     * order.
     */
    public static FixtureTemplate concatenated(List<FixtureTemplate> collections) {
        List<Hir.Expr> values = new ArrayList<>();
        List<String> written = new ArrayList<>();
        for (FixtureTemplate each : collections) {
            if (!(each.value() instanceof Hir.ListLit list) || !each.text().startsWith("[")
                    || !each.text().endsWith("]")) {
                return null;
            }
            values.addAll(list.elements());
            String elements = each.text().substring(1, each.text().length() - 1);
            if (!elements.isEmpty()) {
                written.add(elements);
            }
        }
        return new FixtureTemplate("[" + String.join(", ", written) + "]",
                new Hir.ListLit(List.copyOf(values), SourceConstructOrigin.unwritten(), NOWHERE,
                        NO_SOURCE));
    }

    /** One entry of a map: the pair a fixture writes a key and its value as. */
    public static FixtureTemplate entry(FixtureTemplate key, FixtureTemplate value) {
        return new FixtureTemplate(
                FixtureText.around("(", List.of(key.spelled(), value.spelled()), ")"),
                new Hir.Tuple(List.of(key.value(), value.value()), NOWHERE, NO_SOURCE));
    }

    /**
     * A value the module already states, written the way a row writes it: by its name.
     *
     * <p>The name and what it denotes, which is what a fixture is read by. A row naming a
     * module-level {@code let} is a row an author writes today — the value is expanded where the
     * row is read — and this is that same row, composed.
     *
     * <p>{@code reachedAs} is taken whole and not rebuilt: it already carries what the value
     * denotes ({@link ReachName#denotes()}, what a fixture entry is keyed by) and how this module
     * writes it ({@link ReachName#rendered()}, what the row prints) — for an imported value the two
     * are not the same string, and reconstructing one from a spelling or a spelling from one is the
     * rediscovery {@link ReachName}'s own doc refuses.
     *
     * <p>{@code occurrence} is which reference of the value this is, and the run that composed it
     * says so; no source wrote it and no construct a source wrote is behind it, so nothing here
     * could work one out — which is why it is taken and not minted.
     *
     * @param reachedAs  the value, as this module reaches it
     * @param occurrence which reference this run composed, from {@link FixtureReferences}
     */
    public static FixtureTemplate named(ReachName.Declaration reachedAs,
                                        FixtureReferenceOrigin occurrence) {
        String written = reachedAs.rendered();
        return new FixtureTemplate(written,
                Hir.Var.respelled(written, reachedAs, occurrence, NOWHERE, NO_SOURCE));
    }

    /**
     * {@code T { ...base, field = value }} — a value the model already states, with one field
     * moved.
     *
     * <p>The one row a reader of a table recognises. Where the gap is a class at one position, the
     * row that says something about it is that class against values the model already puts beside
     * it — and a row that also moved the positions beside it says nothing about which of them the
     * answer turned on (issue #967).
     *
     * <p>The spread is the value and not a way of printing it. What a row is written as and what a
     * decoder builds it from are two forms of one value here, never derived from each other
     * ({@link FixtureTemplate}), so the tree carries the spread the text spells and both go through
     * the reading a written row goes through. Printed as a spread over a tree that had the record
     * written out, the two would be one value under two spellings with their own way of
     * disagreeing.
     *
     * <p>More than one field, because a row about one class can need another moved beside it to be
     * a value the model allows at all. Which of them the row is <em>for</em> is not here: that is
     * what it was composed for, and the rest are what it took to write one (issue #967).
     *
     * @param type  the record being built, written the way this module reaches it
     * @param base  the value being spread, which has to be one a row can name
     * @param moved the fields this writes over what the base holds, in the order they are written
     */
    public static FixtureTemplate spreading(TypeReachName.Written type, FixtureTemplate base,
                                            SequencedMap<String, FixtureTemplate> moved) {
        if (!(base.value() instanceof Hir.Var spread)) {
            throw new IllegalArgumentException("a spread names a value: " + base.text());
        }
        if (moved.isEmpty()) {
            throw new IllegalArgumentException("a spread that moves nothing is the value itself");
        }
        List<FixtureText> written = new ArrayList<>();
        List<Hir.FieldInit> inits = new ArrayList<>();
        written.add(base.spelled());
        for (Map.Entry<String, FixtureTemplate> field : moved.entrySet()) {
            written.add(fieldWritten(field));
            inits.add(new Hir.FieldInit(field.getKey(), field.getValue().value(), NOWHERE));
        }
        return new FixtureTemplate(
                FixtureText.around(type.rendered() + " { ...", written, " }"),
                Hir.NewData.syntheticWithEveryFieldWritten(Hir.Name.reached(type, NOWHERE), inits,
                        List.of(spread), NOWHERE, NO_SOURCE));
    }

    /**
     * {@code List.map(each -> edited, list)} — a list the model already states, with one edit made
     * to every element of it.
     *
     * <p>What a spread is for a record, for a list. A position under {@code [*]} is a position of
     * every element and of no element in particular ({@link TermPath.Step.Element}),
     * so moving it is moving it in each of them, and the elements stay as many as the list had and
     * everything else about them stays what the model put there.
     *
     * <p>The text is a row an author can paste, and is read as one: through the method the row's
     * operand is compiled to. The tree is read by {@code FixtureReader}, which applies {@code edited}
     * to each element of what it read {@code list} as, and evaluates nothing else — so {@code edited}
     * is a fixture over {@code each} and nothing more, and the application says it was composed here
     * ({@link ApplicationOrigin.ComposedFixture}), which is what that reader is asked about.
     *
     * <p>The element is called something no name the edit writes begins with. A name is read as the
     * binding it begins with wherever there is one, so an element called {@code a} would make a
     * field of itself out of a type written {@code a.Id}.
     *
     * <p>Null where {@code edit} is, which is an element this cannot be written for.
     *
     * @param list       the list being edited, which a row can name
     * @param name       what an element is called while it is edited, with as many underscores after
     *                   it as keep it apart from the names of the edit
     * @param edit       the edit, written over the element it is handed, and again over one called
     *                   something else where that name was taken
     * @param references the run's minter, which says which binding the element is and which
     *                   reference of {@code List.map} this is
     */
    public static FixtureTemplate elementWise(FixtureTemplate list, String name,
                                              UnaryOperator<FixtureTemplate> edit,
                                              FixtureReferences references) {
        Hir.Binder each = references.binder(name, NOWHERE);
        FixtureTemplate edited = edit.apply(
                new FixtureTemplate(each.name(), Hir.Var.local(each, NOWHERE)));
        if (edited == null) {
            return null;
        }
        if (takesANameOf(each.name(), edited.value())) {
            return elementWise(list, name + "_", edit, references);
        }
        ReachName.OfLibrary map =
                new ReachName.OfLibrary(ApplicationOrigin.ComposedFixture.ELEMENT_WISE);
        Hir.Block block = new Hir.Block(List.of(each), edited.value(), RuleOrigin.unwritten(),
                null, NOWHERE, NO_SOURCE);
        return new FixtureTemplate(
                FixtureText.around(map.rendered() + "(" + each.name() + " -> ",
                        List.of(edited.spelled(), list.spelled()), ")"),
                Hir.Apply.synthetic(map.rendered(), map, references.next(),
                        new ApplicationOrigin.ComposedFixture(), List.of(block, list.value()),
                        NOWHERE, NO_SOURCE));
    }

    /** Whether a binding called {@code name} round {@code e} would be what a name in it begins
     *  with, or is what another binding in it is called. A read of a binding is not such a name. */
    private static boolean takesANameOf(String name, Hir.Expr e) {
        if (e instanceof Hir.Var.Denoting(WrittenName written, ReachName reachedAs, _, _)
                && !(reachedAs.denotes() instanceof ValueName.Local)
                && (written.canonical() + ".").startsWith(name + ".")) {
            return true;
        }
        if (e instanceof Hir.Block block
                && block.params().stream().anyMatch(each -> each.name().equals(name))) {
            return true;
        }
        boolean[] taken = {false};
        Hir.forEachChild(e, child -> taken[0] |= takesANameOf(name, child));
        return taken[0];
    }

    /** A record, field by field, in the order the fields were declared — which the fields are handed
     *  over in, and which is why they are handed over as something that has one. */
    public static FixtureTemplate record(TypeReachName.Written type,
                                         SequencedMap<String, FixtureTemplate> fields) {
        List<FixtureText> written = new ArrayList<>();
        List<Hir.FieldInit> inits = new ArrayList<>();
        for (Map.Entry<String, FixtureTemplate> field : fields.entrySet()) {
            written.add(fieldWritten(field));
            inits.add(new Hir.FieldInit(field.getKey(), field.getValue().value(), NOWHERE));
        }
        return new FixtureTemplate(FixtureText.around(type.rendered() + " { ", written, " }"),
                Hir.NewData.syntheticWithEveryFieldWritten(Hir.Name.reached(type, NOWHERE), inits,
                        List.of(), NOWHERE, NO_SOURCE));
    }

    private static FixtureText fieldWritten(Map.Entry<String, FixtureTemplate> field) {
        return FixtureText.around(field.getKey() + " = ", List.of(field.getValue().spelled()), "");
    }
}
