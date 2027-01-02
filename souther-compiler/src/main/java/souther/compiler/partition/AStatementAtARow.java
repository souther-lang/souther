package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.evaluate.BoundUnderEvaluation;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.ElementKey;
import souther.compiler.inputs.ElementProjection;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.NumericTerms;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.OnOneElement;
import souther.compiler.meaning.PartedString;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.meaning.ReadThroughNames;
import souther.compiler.meaning.Spelling;
import souther.compiler.meaning.StatementReading;
import souther.compiler.meaning.StringsLanguage;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.WhichValue;
import souther.compiler.regex.Recognizer;
import souther.compiler.types.ValueName;
import souther.compiler.values.Operand;
import souther.compiler.values.Value;
import souther.compiler.values.WrittenValues;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.SequencedSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * A statement over a row's own numbers, put to rows: each relation it is over, read as the quantity
 * a row is read at, and each statement about the elements of a container, read element by element.
 *
 * <p>Read the way a line over the same quantity reads a row ({@link LinearQuantity#valuesOf}), so
 * what a row holds at a position is one answer whether a line, the place it decides, or a count of
 * the elements meeting the statement asks for it.
 *
 * <p><b>The elements of a container are read each as one reading of the row.</b> Whether some
 * element meets something, and how many do, is asked of every element the row wrote, each with that
 * element chosen ({@link BorderQuantity.Observation#eachElementOf}) — so a statement about an
 * element inside a statement about another reads the inner container under each element of the
 * outer one, and nesting is the recursion and nothing besides.
 *
 * <p><b>And a position's own value, where a part asks it whether it is true or whether there is
 * one.</b> A row writes a truth at a position as it writes a number, so whether {@code c.open}
 * holds at a row is read off what the row put there.
 */
final class AStatementAtARow {

    /** Whether the statement holds at a row, or what kept that from being read. */
    sealed interface Answer {

        /** It holds. */
        record Holds() implements Answer {}

        /** It fails, or the row holds no value one of its relations is over. */
        record Fails() implements Answer {}

        /** A number the relations are over could not be read at the row, for these reasons. */
        record CouldNotTell(Set<ReadingGap> why) implements Answer {

            /** In the order the reasons were met, which is the order a reader is told them in. */
            public CouldNotTell {
                why = Collections.unmodifiableSet(new LinkedHashSet<>(why));
            }
        }

        Answer HOLDS = new Holds();

        Answer FAILS = new Fails();
    }

    private final Proposition stated;
    private final Map<Relation, OneRelation> relations;
    private final Map<Spelling,OverTheElements> elements;
    /** The positions a part asks of their own value: whether it is true, whether there is one. */
    private final Set<TermPath> positions;
    /** Those of them asked as a whole, everything inside included: whether one is the value
     *  another holds. */
    private final Set<TermPath> wholes;
    /**
     * Whether {@code stated} holds one value at each element's position, as a row does. One that
     * holds two at one is no statement of a row, which hands each position one value, and is not
     * known at any row ({@link ReadThroughNames#holdsOneValueAtEachElement}).
     */
    private final boolean ofARow;
    /** {@link #hashCode}, or {@code 0} before it is asked; the same whoever works it out. */
    private int hash;
    /** The parts numbered on the first row asked; the same whoever numbers them. */
    private volatile PartsOfTheStatement parts;

    private AStatementAtARow(Proposition stated, Map<Relation, OneRelation> relations,
                             Map<Spelling,OverTheElements> elements, Set<TermPath> positions,
                             Set<TermPath> wholes) {
        this.stated = stated;
        this.ofARow = ReadThroughNames.holdsOneValueAtEachElement(stated);
        // In the order the relations were met, which is the order their containers are found in
        // when a row is walked for them.
        this.relations = Collections.unmodifiableMap(new LinkedHashMap<>(relations));
        this.elements = Collections.unmodifiableMap(new LinkedHashMap<>(elements));
        this.positions = Collections.unmodifiableSet(new LinkedHashSet<>(positions));
        this.wholes = Collections.unmodifiableSet(new LinkedHashSet<>(wholes));
    }

    /**
     * Whether a row's own values say whether {@code stated} holds at it: relations over the
     * input's own numbers or over what two of them come to multiplied, whether a position of the
     * input is true, holds a value or is one of some cases of a sum, joined, statements about the
     * elements of a container the input holds — some element meeting something, or how many do,
     * against a number — or nothing asked at all.
     *
     * <p>Anything else is no statement a row can be asked about. Something nobody read, a truth of
     * what a dependency answered, or a count against another of the input's numbers is not settled
     * by the values a row writes, and a reader that took the statement without it would count rows
     * it says nothing about.
     */
    static boolean askable(Proposition stated) {
        return askable(stated, false, false);
    }

    /**
     * Whether a row can be asked {@code stated} where a case a line decides in is put to rows: at
     * some element, where it weighs the element of a list of every whole number between two
     * ({@link ACaseAskedAtSomeElement}), and so where it is a statement a row can be asked with the element
     * put at a value; as it stands otherwise.
     */
    static boolean askableAtSomeElement(Proposition stated) {
        Optional<Quantity.OfABinding> element = OnOneElement.theElementOf(stated);
        return element.isEmpty() ? askable(stated)
                : StatementReading.<Boolean>over((each, again) ->
                        askableAt(each, element.get(), again)).read(stated);
    }

    /**
     * Whether {@code stated}, with {@code element} put at a value, is a statement a row can be
     * asked: asked part by part, each relation with the element put in it alone, since a
     * relation's form is all the element is weighed in; and a part the statement shares, once
     * ({@code again}). The statement with the element put in it is never built. A part the
     * element would settle to a constant is asked as it is put, whatever it settles to, so a
     * statement whose other parts no row can be asked is not one either.
     */
    private static boolean askableAt(Proposition stated, Quantity.OfABinding element,
                                     StatementReading<Boolean> again) {
        return switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _, Proposition.Some _ ->
                    stated.everyPart(again);
            case Proposition.Compared compared -> OnOneElement.at(compared, element,
                    LinearForm.constant(ExactRatio.ZERO)) instanceof Proposition there
                    && askable(there);
            case Proposition.Always _, Proposition.Truth _, Proposition.Present _,
                 Proposition.InCases _, Proposition.InTheStrings _, Proposition.SameValue _,
                 Proposition.StringInside _,
                 Proposition.LastToHold _, Proposition.Unread _,
                 Proposition.Carried _, Proposition.OnAnApplication _,
                 Proposition.SomeReachable _ -> askable(stated);
        };
    }

    /**
     * The same of every part of {@code stated} that is no relation, its relations left to be asked
     * one at a time — for a line, or for what else each relates.
     */
    static boolean askableBesideItsRelations(Proposition stated) {
        return askable(stated, true, false);
    }

    /**
     * The same of every part of {@code stated} that is neither a relation nor a part nothing read:
     * for the lines of a statement read beside what it left unread, each of which is still asked
     * where it decides ({@link #askable}), so that one deciding on what was not read is no line.
     */
    static boolean askableBesideItsRelationsAndItsStops(Proposition stated) {
        return askable(stated, true, true);
    }

    /**
     * Whether what keeps a row from being asked {@code stated} is its parts nothing read and
     * nothing else: with those taken as asked, every part of it is.
     */
    static boolean turnsOnWhatWasNotRead(Proposition stated) {
        return !askable(stated, false, false) && askable(stated, false, true);
    }

    private static boolean askable(Proposition stated, boolean besideItsRelations,
                                   boolean besideItsStops) {
        return StatementReading.<Boolean>over((each, again) ->
                askableHere(each, besideItsRelations, besideItsStops, again)).read(stated);
    }

    private static boolean askableHere(Proposition stated, boolean besideItsRelations,
                                       boolean besideItsStops, StatementReading<Boolean> again) {
        return switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _, Proposition.Some _ ->
                    stated.everyPart(again);
            default -> askableAlone(stated, besideItsRelations, besideItsStops);
        };
    }

    /** {@link #askable} of a statement that is not asked as its parts are. */
    private static boolean askableAlone(Proposition stated, boolean besideItsRelations,
                                        boolean besideItsStops) {
        return switch (stated) {
            case Proposition.Unread _ when besideItsStops -> true;
            case Proposition.Always _ -> true;
            case Proposition.Truth(DecisionSubject.AnInput _, boolean _, Spelling _),
                 Proposition.Present(DecisionSubject.AnInput _, boolean _, Spelling _) -> true;
            // A row names the case it wrote at a position, and that answers only cases of a sum:
            // whether an optional holds a value is asked as whether it is present.
            case Proposition.InCases(DecisionSubject.AnInput _, CasesLeft cases, boolean _,
                                     Spelling _) ->
                    cases.atoms().stream().allMatch(Refinement.SumCase.class::isInstance);
            // A row writes the value at a position, and whether it is another's, or the one
            // written, is read off that value.
            case Proposition.SameValue same -> same.one() instanceof DecisionSubject.AnInput
                    && (same.otherSubject() == null
                            || same.otherSubject() instanceof DecisionSubject.AnInput);
            // A row writes the string at a position, and whether it is one of a language's is
            // read off that string. So is a piece of it, where the pieces held are the one piece
            // at an index: the row's string is parted and the piece there is read. Which of
            // several pieces a statement is about is the quantifier's and no row's.
            case Proposition.InTheStrings(Proposition.InTheStrings.Strings.AtAPosition _,
                                          StringsLanguage _, boolean _, Spelling _) -> true;
            case Proposition.InTheStrings(Proposition.InTheStrings.Strings.OfAPiece(
                    var _, Optional<PartedString> parted), StringsLanguage _, boolean _,
                    Spelling _) -> onePieceOf(parted) != null;
            case Proposition.LastToHold _ -> true;
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _, Proposition.Some _ ->
                    throw new IllegalArgumentException("a join is asked as its parts are");
            case Proposition.Compared compared -> besideItsRelations
                    || switch (compared.relation()) {
                case Relation.Affine affine ->
                        WhatTheDeclarationsLeave.ofTheInput(affine.form()) != null
                        || productIn(affine) != null
                        || pieceMembershipIn(affine) != null
                        || thePieceBeingAValueIn(affine) != null
                        || remainderByAnInputIn(affine) != null
                        || remainderOfADividendIn(affine) != null
                        || (countIn(affine) instanceof Quantity.HowMany count && askable(count));
                case Relation.Ordered(DecisionAtom.OfTheInput(NumericTerm term, var _), Place _,
                                      Rel _) ->
                        term.atOnePosition() != null;
                case Relation.Ordered _ -> false;
            };
            case Proposition.Truth _, Proposition.Present _, Proposition.InCases _,
                 Proposition.InTheStrings _, Proposition.StringInside _,
                 Proposition.Unread _, Proposition.OnAnApplication _,
                 Proposition.SomeReachable _ -> false;
            case Proposition.Carried carried -> throw carried.handedToAReader();
        };
    }

    /** What the one count {@code affine} weighs counts where it weighs one and nothing else, or
     *  null. */
    static Quantity.HowMany countIn(Relation.Affine affine) {
        return (affine.form().coefs().size() == 1
                && affine.form().coefs().keySet().iterator().next()
                        instanceof Quantity.HowMany count) ? count : null;
    }

    /**
     * Whether a row can be asked {@code count}: its elements and the values they are told apart by
     * are ones a row writes, and a row's own numbers answer the statement.
     */
    static boolean askable(Quantity.HowMany count) {
        return count.of().container() instanceof DecisionSubject.AnInput(TermPath at, var _)
                && count.differentAt().stream().allMatch(value -> value.where()
                        instanceof DecisionSubject.AnInput(TermPath where, var _)
                        && where.isAtOrUnder(at.element()))
                && askable(count.meeting());
    }

    /**
     * Every element the row wrote in the container at {@code container}, each read with it chosen
     * — or, where {@code across} names the container whose elements hold one each, every element
     * of every one of those ({@link WhatATermRead#everyElementAbove}). That container stands
     * inside no other, so those are every occurrence's.
     *
     * @return could not walk where the walk could not reach a container on the way
     */
    static WalkResult<List<BorderQuantity.Observation>> elementsIn(BorderQuantity.Observation row,
                                                                 TermPath container,
                                                                 Optional<TermPath> across) {
        return across.isEmpty() ? row.eachElementOf(container)
                : WhatATermRead.everyElementAbove(row, container.element());
    }

    /** Asks {@code row} for the containers {@link #elementsIn} reads, as the walk finding which
     *  containers a row chooses an element of asks. */
    static void lookAtTheElementsIn(BorderQuantity.Observation row, TermPath container,
                                    Optional<TermPath> across) {
        if (across.isEmpty()) {
            row.eachElementOf(container);
            return;
        }
        if (row.eachElementOf(across.get())
                instanceof WalkResult.Reached<List<BorderQuantity.Observation>>(var outer)) {
            outer.forEach(each -> each.eachElementOf(container));
        }
    }

    /** The one remainder by an input's number {@code affine} weighs where it weighs one and
     *  nothing else, or null. */
    static Quantity.RemainderByAnInput remainderByAnInputIn(Relation.Affine affine) {
        return affine.form().loneAtom() instanceof Quantity.RemainderByAnInput remainder
                ? remainder : null;
    }

    /**
     * The one remainder of a form of the input's numbers {@code affine} weighs where it weighs
     * one, and beside it only numbers of the input that are no number of the form — or null.
     *
     * <p>The one place that says which relations are over a remainder, so that the line a rule
     * draws on it and the row it is asked at are of the same relations.
     */
    static Quantity.RemainderOfADividend remainderOfADividendIn(Relation.Affine affine) {
        Quantity.RemainderOfADividend remainder = null;
        for (Quantity atom : affine.form().coefs().keySet()) {
            if (atom instanceof Quantity.RemainderOfADividend found && remainder == null) {
                remainder = found;
            } else if (!(atom instanceof DecisionAtom.OfTheInput)) {
                return null;
            }
        }
        if (remainder == null) {
            return null;
        }
        // A number beside the remainder is apart from the form it is the remainder of, and not
        // merely another number: one read off a place the form reads moves with it.
        for (NumericTerm term : otherNumbersWithTheRemainder(affine.form()).coefs().keySet()) {
            for (NumericTerm of : remainder.numbersOfTheInput().keySet()) {
                if (term.sharesAPlaceWith(of)) {
                    return null;
                }
            }
        }
        return remainder;
    }

    /** The numbers of the input {@code form} weighs beside its remainder, each with its weight
     *  and with no constant. */
    static LinearForm<NumericTerm> otherNumbersWithTheRemainder(LinearForm<Quantity> form) {
        Map<NumericTerm, ExactRatio> out = new LinkedHashMap<>();
        form.coefs().forEach((atom, weight) -> {
            if (atom instanceof DecisionAtom.OfTheInput(NumericTerm term, var _)) {
                out.put(term, weight);
            }
        });
        return new LinearForm<>(ExactRatio.ZERO, out);
    }

    /**
     * The one string being among the pieces of another that {@code affine} weighs where it weighs
     * one and nothing else, and both strings are a position's own or a case conversion of it —
     * or null.
     *
     * <p>The one place that says which relations are over a piece's membership, so that the row
     * it is asked at is of the relations a reader may ask.
     */
    static Quantity.IsAmongThePieces pieceMembershipIn(Relation.Affine affine) {
        return affine.form().loneAtom() instanceof Quantity.IsAmongThePieces among
                && OneRelation.OnPieceMembership.readsARow(among) ? among : null;
    }

    /**
     * A string of the input being the piece of another that stands at one index: what
     * {@code affine} weighs where it weighs those two as equal and nothing else; its denial is the
     * same relation not holding. Asked of a row as {@link OneRelation.OnTheOnePiece}.
     *
     * @param piece the piece, whose window of pieces is the one piece
     * @param value the string of the input it is held against
     */
    record PieceBeingAValue(Quantity.APieceOf piece, Quantity value) {

        /** The string the piece is of, and how it is parted, as a statement about it says them. */
        PartedString parted() {
            ConvertedText string = ConvertedText.of(piece.string());
            return new PartedString(string.place().position(), string.through(),
                    piece.separator().getAsInt(), piece.from(), OptionalLong.of(piece.among()));
        }

        /** The numbers the two strings are made of, in the order of the input. */
        List<NumericTerm> terms() {
            return NumericTerms.inOrder(List.of(ConvertedText.of(value).place(),
                    ConvertedText.of(piece.string()).place()));
        }
    }

    /** The one piece {@code affine} holds a string against as equal or not, or null. */
    static PieceBeingAValue thePieceBeingAValueIn(Relation.Affine affine) {
        Map<Quantity, ExactRatio> coefs = affine.form().coefs();
        if (coefs.size() != 2 || !affine.form().constant().isZero()
                || affine.proposition() != Rel.EQ) {
            return null;
        }
        Quantity.APieceOf piece = null;
        Quantity value = null;
        for (Quantity each : coefs.keySet()) {
            if (each instanceof Quantity.APieceOf found) {
                piece = found;
            } else {
                value = each;
            }
        }
        return piece != null && value != null
                && coefs.get(piece).negated().equals(coefs.get(value))
                && piece.among() == piece.from() + 1
                && piece.separator().isPresent()
                && ValueName.Stdlib.operation("String", "split").equals(piece.operation())
                && ConvertedText.of(piece.string()) != null && ConvertedText.of(value) != null
                ? new PieceBeingAValue(piece, value) : null;
    }

    /** The one product {@code affine} weighs where it weighs one and nothing else, or null. */
    static Quantity.ProductOfTwo productIn(Relation.Affine affine) {
        return affine.form().loneAtom() instanceof Quantity.ProductOfTwo product ? product : null;
    }

    /**
     * {@code stated}, ready to be asked of rows.
     *
     * <p>A part that is not {@link #askable} is put to no row and answered as not known wherever it
     * decides the answer: a row says nothing of what nobody read, or of what it does not write.
     * Which is what a reader of where a run got to wants — a way through an arm nothing here reads,
     * or past a closure over what a dependency answered, is a way nothing knows a row took, and not
     * a way it did not.
     *
     * @param quantities the reading of the input, which says which order each number is on
     */
    static AStatementAtARow of(Proposition stated, String behavior, Quantities quantities) {
        return readBy(stated, behavior, quantities, new HashMap<>());
    }

    /**
     * The same, with each relation looked for in {@code read} first and put there once read.
     *
     * <p>For a reader that puts many statements to the same rows. What a relation comes to put to
     * rows is the relation's and the quantities' of the input, and nothing the statement holding it
     * brings; so a relation met again in another statement is the one read before, and the
     * statements share it. Nothing put to a row changes one.
     *
     * @param read the relations read so far over {@code quantities}, and over nothing else
     */
    static AStatementAtARow readBy(Proposition stated, String behavior, Quantities quantities,
                                   Map<RelationRead, OneRelation> read) {
        Map<Relation, OneRelation> relations = new LinkedHashMap<>();
        Map<Spelling,OverTheElements> elements = new LinkedHashMap<>();
        Set<TermPath> positions = new LinkedHashSet<>();
        Set<TermPath> wholes = new LinkedHashSet<>();
        gather(stated, behavior, quantities, read, relations, elements, positions, wholes);
        return new AStatementAtARow(stated, relations, elements, positions, wholes);
    }

    /**
     * The positions {@code part} asks of their own value — whether one is true, holds a value, is
     * a case of a sum, is the value another holds, is a string of a language — or null where it
     * is no such part.
     *
     * <p>The one place that says which they are, so that a reader gathering what a statement
     * reads and a reader asking which container it is about cannot differ over a part.
     */
    static List<TermPath> positionsAskedBy(Proposition part) {
        return switch (part) {
            case Proposition.Truth(DecisionSubject.AnInput(TermPath at, var _), boolean _,
                                   Spelling _) ->
                    List.of(at);
            case Proposition.Present(DecisionSubject.AnInput(TermPath at, var _), boolean _,
                                     Spelling _) -> List.of(at);
            case Proposition.InCases(DecisionSubject.AnInput(TermPath at, var _), CasesLeft _,
                                     boolean _, Spelling _) -> List.of(at);
            case Proposition.InTheStrings(Proposition.InTheStrings.Strings.AtAPosition(
                    TermPath at, var _), StringsLanguage _, boolean _, Spelling _) -> List.of(at);
            case Proposition.InTheStrings(Proposition.InTheStrings.Strings.OfAPiece(
                    var _, Optional<PartedString> parted), StringsLanguage _, boolean _, Spelling _)
                    when onePieceOf(parted) != null -> List.of(parted.get().string());
            case Proposition.SameValue same when askable(same) -> same.otherSubject() == null
                    ? List.of(same.one().inputPosition())
                    : List.of(same.one().inputPosition(), same.otherSubject().inputPosition());
            default -> null;
        };
    }

    /** A relation as it is read to be put to rows: for which behavior's input. */
    record RelationRead(Relation relation, String behavior) {}

    /** {@code relation} put to rows, the one in {@code read} or read now and put there. */
    private static OneRelation relationRead(Relation relation, String behavior,
                                            Quantities quantities,
                                            Map<RelationRead, OneRelation> read) {
        RelationRead key = new RelationRead(relation, behavior);
        OneRelation had = read.get(key);
        if (had != null) {
            return had;
        }
        OneRelation made = OneRelation.of(relation, behavior, quantities);
        OneRelation raced = read.putIfAbsent(key, made);
        return raced == null ? made : raced;
    }

    private static void gather(Proposition stated, String behavior, Quantities quantities,
                               Map<RelationRead, OneRelation> reading,
                               Map<Relation, OneRelation> into,
                               Map<Spelling,OverTheElements> elements, Set<TermPath> positions,
                               Set<TermPath> wholes) {
        StatementReading.<Boolean>over((each, again) -> gatherAt(each, behavior, quantities,
                reading, into, elements, positions, wholes, again)).read(stated);
    }

    private static boolean gatherAt(Proposition stated, String behavior, Quantities quantities,
                                    Map<RelationRead, OneRelation> reading,
                                    Map<Relation, OneRelation> into,
                                    Map<Spelling,OverTheElements> elements,
                                    Set<TermPath> positions, Set<TermPath> wholes,
                                    StatementReading<Boolean> again) {
        List<TermPath> asked = positionsAskedBy(stated);
        if (asked != null) {
            positions.addAll(asked);
            if (stated instanceof Proposition.SameValue) {
                wholes.addAll(asked);
            }
            return true;
        }
        switch (stated) {
            case Proposition.Always _, Proposition.LastToHold _ -> { }
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _ -> stated.eachPart(again);
            case Proposition.Some some -> {
                Spelling key = keyOf(some);
                if (!elements.containsKey(key)) {
                    elements.put(key, new OverTheElements(some.container().inputPosition(),
                            readBy(some.ofTheElement(), behavior, quantities, reading),
                            Optional.empty(), Optional.empty()));
                }
            }
            case Proposition.Compared compared
                    when compared.relation() instanceof Relation.Affine affine
                    && countIn(affine) instanceof Quantity.HowMany count ->
                    elements.computeIfAbsent(count.spelling(), _ -> new OverTheElements(
                            count.container(),
                            readBy(count.meeting(), behavior, quantities, reading),
                            count.differentAt(), count.acrossAt()));
            case Proposition.Compared compared when askable(compared) -> {
                OneRelation made = into.computeIfAbsent(compared.relation(),
                        relation -> relationRead(relation, behavior, quantities, reading));
                if (made instanceof OneRelation.OnStrings strings) {
                    positions.addAll(strings.positions());
                }
            }
            // Put to no row: answered as not known where it is asked ({@link #notAsked}).
            case Proposition.Compared _, Proposition.Truth _, Proposition.Present _,
                 Proposition.InCases _, Proposition.InTheStrings _, Proposition.SameValue _,
                 Proposition.StringInside _, Proposition.Unread _, Proposition.OnAnApplication _,
                 Proposition.SomeReachable _ -> { }
            case Proposition.Carried carried -> throw carried.handedToAReader();
        }
        return true;
    }

    /**
     * Every number of the input {@code stated} reads, the numbers of the elements it reads among
     * them; for a statement {@link #askable} says a row can be asked.
     */
    static SequencedSet<NumericTerm> numbersOf(Proposition stated) {
        Set<NumericTerm> out = new LinkedHashSet<>();
        gatherNumbers(stated, out);
        return NumericTerms.setInOrder(out);
    }

    private static void gatherNumbers(Proposition stated, Set<NumericTerm> into) {
        StatementReading.<Boolean>over((each, again) -> gatherNumbersAt(each, into, again))
                .read(stated);
    }

    private static boolean gatherNumbersAt(Proposition stated, Set<NumericTerm> into,
                                           StatementReading<Boolean> again) {
        switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _, Proposition.Some _ ->
                    stated.eachPart(again);
            default -> gatherNumbersAlone(stated, into, again);
        }
        return true;
    }

    /** {@link #gatherNumbers} of a statement that is not read as its parts are. */
    private static void gatherNumbersAlone(Proposition stated, Set<NumericTerm> into,
                                           StatementReading<Boolean> again) {
        switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _, Proposition.Some _ ->
                    throw new IllegalArgumentException("a join is read as its parts are");
            case Proposition.Compared compared
                    when compared.relation() instanceof Relation.Affine affine
                    && countIn(affine) instanceof Quantity.HowMany count ->
                    again.read(count.meeting());
            case Proposition.Compared compared -> {
                switch (compared.relation()) {
                    case Relation.Affine affine -> {
                        LinearForm<NumericTerm> form =
                                WhatTheDeclarationsLeave.ofTheInput(affine.form());
                        if (form != null) {
                            into.addAll(form.coefs().keySet());
                        } else if (pieceMembershipIn(affine)
                                instanceof Quantity.IsAmongThePieces membership) {
                            into.addAll(membership.positionsItIsMadeOf());
                        } else if (thePieceBeingAValueIn(affine) instanceof PieceBeingAValue one) {
                            into.addAll(one.terms());
                        } else if (productIn(affine) instanceof Quantity.ProductOfTwo product) {
                            into.addAll(product.factors());
                        } else if (remainderByAnInputIn(affine)
                                instanceof Quantity.RemainderByAnInput remainder) {
                            into.addAll(remainder.operands());
                        } else if (remainderOfADividendIn(affine)
                                instanceof Quantity.RemainderOfADividend remainder) {
                            into.addAll(remainder.numbersOfTheInput().keySet());
                            into.addAll(
                                    otherNumbersWithTheRemainder(affine.form()).coefs().keySet());
                        }
                    }
                    case Relation.Ordered(DecisionAtom.OfTheInput(NumericTerm term, var _), Place _,
                                          Rel _) -> into.add(term);
                    case Relation.Ordered _ -> { }
                }
            }
            case Proposition.Always _, Proposition.Truth _, Proposition.InCases _,
                 Proposition.Present _, Proposition.InTheStrings _, Proposition.SameValue _,
                 Proposition.StringInside _,
                 Proposition.LastToHold _, Proposition.Carried _,
                 Proposition.SomeReachable _, Proposition.Unread _,
                 Proposition.OnAnApplication _ -> { }
        }
    }

    /** What some element of a container meeting a statement is read as, whichever way it holds. */
    private static Spelling keyOf(Proposition.Some some) {
        return Spelling.of(some.container() + " [", some.ofTheElement().spelling(), "]");
    }

    /**
     * Every number of a row the statement is read from, the numbers of each element it reads
     * among them.
     */
    List<NumericTerm> numbers() {
        Set<NumericTerm> out = new LinkedHashSet<>();
        relations.values().forEach(each -> out.addAll(each.terms()));
        elements.values().forEach(each -> out.addAll(each.ofTheElement().numbers()));
        return NumericTerms.inOrder(out);
    }

    /**
     * What one element's answer to a statement turns on, among the elements of a container held
     * as groups under one value at a place inside each — or each on its own where there is no such
     * place. Each takes in the ones before it.
     */
    enum TurnsOn {

        /** The element's own values, and values outside the container. */
        THE_ELEMENT,

        /** Which elements hold its value at the place, and what they come to: how often the
         *  value occurs, a total or an end gathered under it. */
        THOSE_UNDER_ITS_VALUE,

        /** Which of the elements holding its value was handed last, as a total from the last one
         *  put does. */
        THE_ORDER_OF_THOSE_UNDER_ITS_VALUE,

        /** Elements under other values: something of the container as a whole, a value gathered
         *  under one key whichever element is asked, or what elements are grouped by elsewhere. */
        OTHER_ELEMENTS;

        TurnsOn orMore(TurnsOn other) {
            return compareTo(other) >= 0 ? this : other;
        }
    }

    /**
     * What an element of {@code container} answers of this turns on, where the elements are held
     * as groups under one value at {@code under}, or each on its own where it is null: the most
     * any number it reads turns on ({@link #readOf}), and other
     * elements where it asks a position holding the container, or says something of the
     * container's elements itself.
     *
     * @param across the container whose elements each hold one at {@code container}, where the
     *               elements grouped are every element of all of those ({@link #elementsIn})
     */
    TurnsOn turnsOnAmong(TermPath container, Quantity.TheValue under, Optional<TermPath> across) {
        // Whether an element is the last of those holding a value is read off the elements beside
        // it, and is no number or position to gather.
        TurnsOn out = Proposition.saysTheLastToHold(stated) ? TurnsOn.OTHER_ELEMENTS
                : TurnsOn.THE_ELEMENT;
        for (NumericTerm each : numbers()) {
            out = out.orMore(readOf(each, container, under, across).turnsOn());
        }
        for (TermPath each : positions) {
            if (acrossTheElements(each, container)) {
                out = TurnsOn.OTHER_ELEMENTS;
            }
        }
        for (OverTheElements each : elements.values()) {
            out = out.orMore(among(List.of(each.container()), container) ? TurnsOn.OTHER_ELEMENTS
                    : each.ofTheElement().turnsOnAmong(container, under, across));
        }
        return out;
    }

    /** That some element of the container at {@code container} meets {@code meeting}. */
    record SomeInside(TermPath container, AStatementAtARow meeting) {}

    /** Which container this says holds some element meeting something, and what it meets — or null
     *  where this says anything else. */
    SomeInside someInside() {
        if (!(stated instanceof Proposition.Some some) || !some.holds()) {
            return null;
        }
        OverTheElements one = elements.values().iterator().next();
        return new SomeInside(one.container(), one.ofTheElement());
    }

    /** The value each number this reads is read among the elements holding, where it is read
     *  among those: how often an element's own value occurs, and what is gathered under it. */
    Stream<Quantity.TheValue> valuesReadUnder() {
        return numbers().stream().flatMap(each -> switch (each) {
            case NumericTerm.Multiplicity often -> Stream.of(theValueAt(often.place()));
            case NumericTerm.OccurrencesOfItsValue often ->
                    Stream.of(theValueAt(often.subjectPath()));
            case NumericTerm.ExtremeOfItsKey end -> Stream.of(theValueAt(end.key()));
            case NumericTerm.GatheredUnderItsKey gathered -> Stream.of(switch (gathered.key()) {
                case ElementKey.At(ElementProjection way) ->
                        theValueAt(way.from(gathered.elements()));
                case ElementKey.ByCase key ->
                        new Quantity.TheValue.ChosenByCase(gathered.elements(), key);
            });
            case NumericTerm.FromOnePosition _, NumericTerm.TakenOver _,
                 NumericTerm.OccurrencesOfAKey _, NumericTerm.GatheredUnderAKey _,
                 NumericTerm.ProductOf _ -> Stream.<Quantity.TheValue>empty();
        });
    }

    /** The value at {@code place} of every element. */
    static Quantity.TheValue theValueAt(TermPath place) {
        return new Quantity.TheValue.AtAPlace(new DecisionSubject.AnInput(place));
    }

    /**
     * Whether what an element of {@code container} answers of this is the same however the
     * elements of all the containers at {@code container}, inside the elements of {@code across},
     * are shared out over those containers: nothing it reads is a place of a container that holds
     * the element, or of the elements of {@code across} outside the container's own.
     *
     * <p>The elements of every one of the containers put end to end are chosen as one, and what
     * each answers is read of them there. It is the same answer wherever they are written only
     * for a statement that reads the element itself, what is read of every element of all the
     * containers, and what stands outside {@code across}.
     *
     * <p>Asked of the statement and not of what was gathered from it to put to a row
     * ({@link #gather}), which leaves out what a row needs no number for: the last of the elements
     * holding a value is no number and no position of its own, and is read off the order of the
     * elements in the container that holds them. A statement that reads something that is no
     * place of the input is not known to be the same wherever they are written.
     */
    boolean answersHoweverTheElementsAreSharedOut(TermPath container, TermPath across) {
        return PositionsAStatementReads
                .everyPlaceOf(stated, term -> placesToldApart(term, container, across))
                .map(places -> places.stream()
                        .noneMatch(place -> aroundTheElement(place, container, across)))
                .orElse(false);
    }

    /** Whether {@code term} is read off a place around an element of {@code container}, inside
     *  {@code across} ({@link #answersHoweverTheElementsAreSharedOut}). */
    static boolean readsAroundTheElement(NumericTerm term, TermPath container, TermPath across) {
        return placesToldApart(term, container, across).stream()
                .anyMatch(place -> aroundTheElement(place, container, across));
    }

    /**
     * The places {@code term} is read off that can tell one way of sharing the elements of the
     * containers at {@code container} out from another.
     *
     * <p>A number of every element of all of them that some statement keeps names the containers
     * as where its elements are, and is the same however they are shared out: what it reads of a
     * container is what the statement reads of it, and what it reads beside its elements
     * ({@link NumericTerm#placesReadBeside}).
     */
    private static List<TermPath> placesToldApart(NumericTerm term, TermPath container,
                                                  TermPath across) {
        KeptOccurrences kept = switch (term) {
            case NumericTerm.OccurrencesOfItsValue often -> often.selection();
            case NumericTerm.GatheredUnderItsKey gathered -> gathered.selection();
            case NumericTerm.FromOnePosition _, NumericTerm.TakenOver _,
                 NumericTerm.Multiplicity _, NumericTerm.ExtremeOfItsKey _,
                 NumericTerm.OccurrencesOfAKey _, NumericTerm.GatheredUnderAKey _,
                 NumericTerm.ProductOf _ -> null;
        };
        if (kept == null || !term.runsReadAcross().equals(
                List.of(over(container, Optional.of(across))))) {
            return term.placesReadOff();
        }
        return PositionsAStatementReads
                .everyPlaceOf(kept.meeting(), each -> placesToldApart(each, container, across))
                .map(read -> Stream.concat(read.stream(), term.placesReadBeside().stream()).toList())
                .orElse(term.placesReadOff());
    }

    /**
     * Whether {@code place} may be in {@code across} and not in an element of {@code container}:
     * the outer container, one of its elements, or the container inside one. False only where the
     * place is shown apart from {@code across} or inside an element of {@code container}
     * ({@link TermPath#toTheElementsOf}).
     */
    private static boolean aroundTheElement(TermPath place, TermPath container, TermPath across) {
        return place.toTheElementsOf(across) != TermPath.ToTheElements.APART
                && place.toTheElementsOf(container) != TermPath.ToTheElements.INSIDE_ONE;
    }

    /**
     * Whether what an element of {@code container} answers of this may turn on which value stands
     * at {@code at}, and not only on which elements hold one value there: some number it reads
     * reads that place ({@link WhatItReads#theValue}), or some position it asks of its own value
     * reads it along ({@link Quantity.TheValue#isReadAlong}) — or it reads other elements, of which
     * nothing is shown.
     *
     * @param across as {@link #turnsOnAmong} has it
     */
    boolean readsTheValueAt(TermPath container, Quantity.TheValue at,
                            Optional<TermPath> across) {
        if (Proposition.saysTheLastToHold(stated)) {
            return true;
        }
        for (NumericTerm each : numbers()) {
            WhatItReads read = readOf(each, container, at, across);
            if (read.turnsOn() == TurnsOn.OTHER_ELEMENTS || read.theValue()) {
                return true;
            }
        }
        for (TermPath each : positions) {
            if (at.isReadAlong(each)) {
                return true;
            }
        }
        return elements.values().stream()
                .anyMatch(each -> each.ofTheElement().readsTheValueAt(container, at, across));
    }

    /**
     * Whether what this answers may turn on which value stands at {@code at}: something it reads
     * stands there or inside it, or is a value holding it that is read as a whole.
     *
     * <p>What is read at a place and not as a whole is which truth, number or case stands there,
     * whether anything does, or how many it holds, and none of those is told by what stands
     * further in. So a statement asking whether an optional is there asks nothing of which value
     * it holds.
     */
    boolean turnsOnTheValueAt(TermPath at) {
        return Proposition.saysTheLastToHold(stated)
                || relations.values().stream().anyMatch(each -> each.terms().stream()
                        .anyMatch(term -> readAt(term.placesReadOff(), at)))
                || readAt(positions, at)
                || wholes.stream().anyMatch(at::standsAtOrUnder)
                || elements.values().stream().anyMatch(each -> each.turnsOnTheValueAt(at));
    }

    /** Whether some of {@code places} stands at {@code at} or inside it. */
    static boolean readAt(Collection<TermPath> places, TermPath at) {
        return places.stream().anyMatch(each -> each.standsAtOrUnder(at));
    }

    /**
     * What a number of an element reads, among the elements of a container held as groups under
     * one value at a place inside each.
     *
     * @param turnsOn  what the number turns on
     * @param theValue whether it reads the value at that place itself, and not only which
     *                 elements hold one value there
     */
    record WhatItReads(TurnsOn turnsOn, boolean theValue) {

        /** What the two read between them. */
        WhatItReads and(WhatItReads other) {
            return new WhatItReads(turnsOn.orMore(other.turnsOn), theValue || other.theValue);
        }
    }

    /**
     * What {@code term}, read of an element of {@code container}, reads where the elements are held
     * as groups under one value at {@code under}, or each on its own where it is null — of every
     * part it is made of: where it is read among, the key it is gathered under, the value it
     * gathers, and the statement keeping the elements it is of.
     *
     * <p>A number of one position is the element's, and reads the value where it is that place —
     * save one at a place holding the container, or not shown apart from it nor inside the
     * element, which turns on the other elements ({@link #acrossTheElements}). One
     * read among the elements of a container is the element's where that container is inside it
     * or elsewhere, and turns on other elements where it is this one or holds it — save how often
     * the value at {@code under} occurs and what is gathered under it, which turn on those holding
     * that value, and read the value where what they gather stands at it. What keeps the elements
     * such a number is of is asked of each of them, and the number reads what that reads.
     *
     * <p>Where the elements grouped are every element of the containers at {@code container}
     * inside the elements of the one at {@code across}, a number gathered over all of those is
     * read among them as one gathered over one container is among its elements; and a number
     * read among the elements of one of them turns on which one it is.
     */
    static WhatItReads readOf(NumericTerm term, TermPath container, Quantity.TheValue under,
                              Optional<TermPath> across) {
        return switch (term) {
            case NumericTerm.FromOnePosition one -> new WhatItReads(
                    acrossTheElements(one.position(), container) ? TurnsOn.OTHER_ELEMENTS
                            : TurnsOn.THE_ELEMENT, readsTheValue(one.position(), under));
            // One number of all the values it is read across, and of what it reads beside them.
            case NumericTerm.TakenOver _, NumericTerm.OccurrencesOfAKey _,
                 NumericTerm.GatheredUnderAKey _ ->
                    new WhatItReads(acrossOrOwn(term, container), false);
            case NumericTerm.Multiplicity often -> new WhatItReads(underItsValue(
                    term.runsReadAcross().getFirst(), container, across,
                    isAt(under, often.place()), TurnsOn.THOSE_UNDER_ITS_VALUE), false);
            case NumericTerm.ExtremeOfItsKey end -> new WhatItReads(underItsValue(
                    term.runsReadAcross().getFirst(), container, across, isAt(under, end.key()),
                    TurnsOn.THOSE_UNDER_ITS_VALUE), readsTheValue(end.value(), under));
            case NumericTerm.OccurrencesOfItsValue often -> {
                List<TermPath> ranged = term.runsReadAcross().getFirst();
                yield new WhatItReads(ranged.size() == 1 || ranged.equals(over(container, across))
                        ? underItsValue(ranged, container, across,
                                isAt(under, often.subjectPath()), TurnsOn.THOSE_UNDER_ITS_VALUE)
                        : acrossOrOwn(term, container), false)
                        .and(keeping(often.selection(), container, under, across));
            }
            case NumericTerm.GatheredUnderItsKey gathered -> {
                List<TermPath> ranged = term.runsReadAcross().getFirst();
                boolean readsIt = gathered.value().reads().stream()
                        .anyMatch(each -> readsTheValue(each.from(gathered.elements()), under));
                if (ranged.size() != 1 && !ranged.equals(over(container, across))) {
                    yield new WhatItReads(among(ranged, container) ? TurnsOn.OTHER_ELEMENTS
                            : TurnsOn.THE_ELEMENT, readsIt)
                            .and(keeping(gathered.selection(), container, under, across));
                }
                boolean underIt = under != null
                        && under.isWhereFiled(gathered.key(), gathered.elements());
                yield new WhatItReads(underItsValue(ranged, container, across, underIt,
                        switch (gathered.gathering()) {
                            case NumericTerm.GatheredUnderItsKey.Gathering.Total _,
                                 NumericTerm.GatheredUnderItsKey.Gathering.End _ ->
                                    TurnsOn.THOSE_UNDER_ITS_VALUE;
                            case NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut _ ->
                                    TurnsOn.THE_ORDER_OF_THOSE_UNDER_ITS_VALUE;
                        }), readsIt).and(keeping(gathered.selection(), container, under, across));
            }
            // Made of the numbers of its two forms, and reads what all of them read.
            case NumericTerm.ProductOf product -> {
                WhatItReads read = new WhatItReads(TurnsOn.THE_ELEMENT, false);
                for (LinearForm<NumericTerm> form : product.factors()) {
                    for (NumericTerm each : form.coefs().keySet()) {
                        read = read.and(readOf(each, container, under, across));
                    }
                }
                yield read;
            }
        };
    }

    /** What the statement keeping some elements, asked of each, reads among the elements of
     *  {@code container} grouped at {@code under} — nothing where every element is kept. */
    private static WhatItReads keeping(KeptOccurrences kept, TermPath container,
                                       Quantity.TheValue under, Optional<TermPath> across) {
        return kept == null ? new WhatItReads(TurnsOn.THE_ELEMENT, false)
                : new WhatItReads(kept.perElement().turnsOnAmong(container, under, across),
                        under != null
                                && kept.perElement().readsTheValueAt(container, under, across));
    }

    /** Whether what reads {@code path} reads the value the elements are grouped under
     *  ({@link Quantity.TheValue#isReadAlong}); never where they stand alone. */
    private static boolean readsTheValue(TermPath path, Quantity.TheValue under) {
        return under != null && under.isReadAlong(path);
    }

    /** Whether the elements are grouped under the value at {@code place} of every element. */
    private static boolean isAt(Quantity.TheValue under, TermPath place) {
        return under != null && under.isAt(place);
    }

    /** The containers the elements grouped stand inside, outermost first, as a number read over
     *  all of them names them: {@code container} and, where it is one of them, {@code across}. */
    private static List<TermPath> over(TermPath container, Optional<TermPath> across) {
        return across.map(outer -> List.of(outer, container)).orElse(List.of(container));
    }

    /**
     * What a number read among the elements of {@code counted}, the containers it is read over
     * outermost first, turns on: {@code grouped} where those are the containers the elements are
     * grouped over and the number is of the value they are grouped under.
     */
    private static TurnsOn underItsValue(List<TermPath> counted, TermPath container,
                                         Optional<TermPath> across, boolean ofTheValue,
                                         TurnsOn grouped) {
        if (counted.equals(over(container, across))) {
            return ofTheValue ? grouped : TurnsOn.OTHER_ELEMENTS;
        }
        return among(counted, container) ? TurnsOn.OTHER_ELEMENTS : TurnsOn.THE_ELEMENT;
    }

    /**
     * What a number of the values it is read across turns on: other elements where some run it
     * is read across ({@link NumericTerm#runsReadAcross}) reaches across the elements of
     * {@code container} — both maps of a join — or some place it reads beside them
     * ({@link NumericTerm#placesReadBeside}), the root of a tree among them, is not shown inside
     * one or apart; the element's own otherwise.
     */
    private static TurnsOn acrossOrOwn(NumericTerm term, TermPath container) {
        boolean acrossThem = term.runsReadAcross().stream()
                .anyMatch(run -> among(run, container))
                || term.placesReadBeside().stream()
                        .anyMatch(place -> acrossTheElements(place, container));
        return acrossThem ? TurnsOn.OTHER_ELEMENTS : TurnsOn.THE_ELEMENT;
    }

    /** Whether reading across the elements of any of {@code counted} reads across those of
     *  {@code container}: one of them is it, or holds it inside its elements. */
    private static boolean among(List<TermPath> counted, TermPath container) {
        return counted.stream().anyMatch(each -> acrossTheElements(each, container));
    }

    /**
     * Whether what is read at {@code read} may be read across the elements of {@code container}
     * rather than off one of them: it is shown neither inside one nor apart from them
     * ({@link TermPath#toTheElementsOf}). The container itself, a place holding it, and a place
     * narrowed to cases the container is not on every row all are.
     */
    private static boolean acrossTheElements(TermPath read, TermPath container) {
        return switch (read.toTheElementsOf(container)) {
            case INSIDE_ONE, APART -> false;
            case HOLDING_THEM, NOT_SHOWN -> true;
        };
    }

    /**
     * Reads {@code row} the way {@link #at} does and asks nothing of what it read, for the walk
     * that finds which containers a row has to choose an element of.
     *
     * <p>Not the containers a statement reads element by element, nor anything under them: their
     * elements are read together, and a walk that took one for a container to choose in would
     * read the statement under one element where it is about all of them.
     */
    void lookAt(BorderQuantity.Observation row) {
        lookAt(row, Set.of());
    }

    /** The same, beside the containers {@code taken} whose elements are read together. */
    void lookAt(BorderQuantity.Observation row, Set<TermPath> taken) {
        for (OneRelation each : relations.values()) {
            if (each instanceof OneRelation.OnAQuantity read && read.terms().stream()
                    .noneMatch(term -> readUnder(term, taken))) {
                read.over().lookAt(row);
            }
            if (each instanceof OneRelation.OnAProduct product && product.terms().stream()
                    .noneMatch(term -> readUnder(term, taken))) {
                product.factors().lookAt(row);
            }
            if (each instanceof OneRelation.OnARemainderByAnInput remainder
                    && remainder.terms().stream()
                    .noneMatch(term -> readUnder(term, taken))) {
                remainder.numbers().lookAt(row);
            }
            if (each instanceof OneRelation.OnARemainderOfAForm remainder
                    && remainder.terms().stream()
                    .noneMatch(term -> readUnder(term, taken))) {
                remainder.numbers().lookAt(row);
                if (remainder.addedNumbers() != null) {
                    remainder.addedNumbers().lookAt(row);
                }
            }
        }
        for (TermPath each : positions) {
            if (!under(each, taken)) {
                row.at(each);
            }
        }
        for (OverTheElements each : elements.values()) {
            if (!under(each.container(), taken)) {
                lookAtTheElementsIn(row, each.container(), each.across());
            }
            Set<TermPath> wider = new HashSet<>(taken);
            wider.add(each.container());
            each.across().ifPresent(wider::add);
            each.ofTheElement().lookAt(row, wider);
        }
    }

    /** Whether {@code path} may stand at or under one of {@code taken}: false only where it is
     *  shown not to, as the value is reached ({@link TermPath#standsAtOrUnder}). */
    private static boolean under(TermPath path, Set<TermPath> taken) {
        for (TermPath each : taken) {
            if (path.standsAtOrUnder(each)) {
                return true;
            }
        }
        return false;
    }

    /** Whether some place {@code term} is read off ({@link NumericTerm#placesReadOff}) may stand
     *  at or under one of {@code taken}: a total of a join read under it by either map is. With
     *  nothing taken there is nothing to stand under, and the places are not worked out. */
    private static boolean readUnder(NumericTerm term, Set<TermPath> taken) {
        if (taken.isEmpty()) {
            return false;
        }
        for (TermPath place : term.placesReadOff()) {
            if (under(place, taken)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the statement holds at {@code row}, read off its own numbers.
     *
     * <p>A relation over a position the row wrote nothing at holds of no value there, so the
     * statement fails there.
     *
     * <p>Each part once at the row, by its spelling: a statement where a line decides holds the
     * same quantifier and the same relation in many places, and each comes to one answer at one
     * row wherever it stands.
     */
    Answer at(BorderQuantity.Observation row) {
        if (!ofARow) {
            return new Answer.CouldNotTell(Set.of(new ReadingGap.ReachNotRead(
                    ReadingGap.ReachNotRead.Why.A_PART_NOT_READ)));
        }
        PartsOfTheStatement numbered = parts;
        if (numbered == null) {
            numbered = PartsOfTheStatement.of(stated, relations, elements);
            parts = numbered;
        }
        return at(numbered.root(), row, new Answer[numbered.size()], numbered);
    }

    /**
     * A part of the statement as a row reads it, with what a row would otherwise look up for it by
     * a key built of its spelling.
     *
     * @param parts the numbers of the parts it is made of, in the order they are asked
     * @param over for a quantifier, or a count of the elements meeting a statement, what it is
     *             read over
     * @param relation for a comparison, how it is read
     */
    private record APart(Proposition part, List<Integer> parts, OverTheElements over,
                         OneRelation relation) {

        APart {
            parts = Collections.unmodifiableList(new ArrayList<>(parts));
        }
    }

    /**
     * The statement's parts numbered once, so a row asks no spelling of anything.
     *
     * <p>A part is numbered by its spelling, so parts spelled alike are one part however many
     * objects stand for them, and the parts of one are numbered once. A part comes after the parts
     * it is made of, and a statement over the ways after what it is written out to, which is
     * written out here and not at each row. Every part a row asks is one of these, and each is
     * asked by number.
     *
     * <p>Worked out from the statement alone, so it is no part of what makes two statements equal.
     *
     * @param parts every part, each after the parts it is made of
     * @param root the number of the statement
     */
    private record PartsOfTheStatement(List<APart> parts, int root) {

        PartsOfTheStatement {
            parts = Collections.unmodifiableList(new ArrayList<>(parts));
        }

        static PartsOfTheStatement of(Proposition stated, Map<Relation,OneRelation> relations,
                                      Map<Spelling,OverTheElements> elements) {
            Numbering numbering = new Numbering(relations, elements);
            int root = numbering.number(stated);
            return new PartsOfTheStatement(numbering.parts, root);
        }

        int size() {
            return parts.size();
        }

        APart part(int number) {
            return parts.get(number);
        }
    }

    /** The numbering under way: what has been numbered, and what a part is read by. */
    private static final class Numbering {

        private final List<APart> parts = new ArrayList<>();
        private final Map<Spelling,Integer> bySpelling = new HashMap<>();
        private final Map<Relation,OneRelation> relations;
        private final Map<Spelling,OverTheElements> elements;

        Numbering(Map<Relation,OneRelation> relations, Map<Spelling,OverTheElements> elements) {
            this.relations = relations;
            this.elements = elements;
        }

        int number(Proposition part) {
            Integer had = bySpelling.get(part.spelling());
            if (had != null) {
                return had;
            }
            APart made = switch (part) {
                case Proposition.All all -> madeOf(part, all.parts());
                case Proposition.Any any -> madeOf(part, any.parts());
                case Proposition.WhereItAnswers where ->
                        madeOf(part, List.of(where.answers(), where.states()));
                case Proposition.SoManyHold counted -> madeOf(part, counted.statements());
                case Proposition.OfTheWays ways -> madeOf(part, List.of(ways.written()));
                case Proposition.Some some -> new APart(part, List.of(),
                        elements.get(keyOf(some)), null);
                case Proposition.Compared compared
                        when compared.relation() instanceof Relation.Affine affine
                        && countIn(affine) instanceof Quantity.HowMany count ->
                        new APart(part, List.of(), elements.get(count.spelling()), null);
                case Proposition.Compared compared -> new APart(part, List.of(), null,
                        relations.get(compared.relation()));
                default -> new APart(part, List.of(), null, null);
            };
            parts.add(made);
            bySpelling.put(part.spelling(), parts.size() - 1);
            return parts.size() - 1;
        }

        private APart madeOf(Proposition part, List<Proposition> made) {
            List<Integer> numbers = new ArrayList<>();
            for (Proposition each : made) {
                numbers.add(number(each));
            }
            return new APart(part, numbers, null, null);
        }
    }

    /**
     * How many of the elements of {@code container} the row wrote meet this statement: the least
     * it can be, and how many more it may be where an element could not be read.
     *
     * <p>Counted once for every reading of the row that chose alike where counting asked: the
     * elements counted are all of them whichever a reading chose, and a row read once per
     * element of another container would otherwise count them once per reading.
     *
     * @return null where the walk could not reach the container
     */
    HowManyAtARow howManyMeetIn(TermPath container, BorderQuantity.Observation row) {
        return howManyMeetIn(container, Optional.empty(), row);
    }

    /**
     * What the statement says of one element of a container, and the key the element is filed
     * under where the container is a map.
     *
     * @param answer what the statement says of the element
     * @param key    the key, or null where the container is not a map or it could not be read
     */
    record OfAnElement(Answer answer, ObservedValue key) {}

    /**
     * What the statement says of each element of the container at {@code container}, one by one, in
     * the order the row writes them — or null where the walk could not reach the container.
     *
     * <p>{@link #howManyMeetIn} counts them, and a count says nothing of which element met the
     * statement: asked of a map filled to the fewest it is held with, it cannot tell the entry that
     * is the question from the entries that were put beside it.
     */
    List<OfAnElement> eachIn(TermPath container, BorderQuantity.Observation row) {
        if (!(elementsIn(row, container, Optional.empty())
                instanceof WalkResult.Reached<List<BorderQuantity.Observation>> reached)) {
            return null;
        }
        List<OfAnElement> out = new ArrayList<>();
        for (BorderQuantity.Observation element : reached.value()) {
            // The one the element is read with chosen: a row holds as many keys as it wrote.
            ObservedValue key = element.at(container.key())
                    instanceof WalkResult.Reached<ObservationAtPoint>(
                            ObservationAtPoint.Value(ObservedValue value)) ? value : null;
            out.add(new OfAnElement(at(element), key));
        }
        return out;
    }

    /** The same, of every element of the containers at {@code container} inside the elements of
     *  the container at {@code across}, put end to end, where it names one. */
    private HowManyAtARow howManyMeetIn(TermPath container, Optional<TermPath> across,
                                        BorderQuantity.Observation row) {
        return row.keptOf(new MeetingIn(this, container, across));
    }

    /** How many elements of a container meet one statement, by the statement, the container and
     *  the container holding the containers, where every one of them is counted. */
    private record MeetingIn(AStatementAtARow statement, TermPath container,
                             Optional<TermPath> across)
            implements BorderQuantity.ReadAlike<HowManyAtARow> {

        @Override
        public HowManyAtARow readAt(BorderQuantity.Observation row) {
            if (!(elementsIn(row, container, across)
                    instanceof WalkResult.Reached<List<BorderQuantity.Observation>> reached)) {
                return null;
            }
            int meet = 0;
            int unread = 0;
            Set<ReadingGap> why = new LinkedHashSet<>();
            for (BorderQuantity.Observation element : reached.value()) {
                switch (statement.at(element)) {
                    case Answer.Holds _ -> meet++;
                    case Answer.Fails _ -> { }
                    case Answer.CouldNotTell(var stopped) -> {
                        unread++;
                        why.addAll(stopped);
                    }
                }
            }
            return new HowManyAtARow(meet, unread, why);
        }
    }

    /**
     * How many elements of {@code container} the row wrote meet this statement, as
     * {@link #howManyMeetIn} counts them — or, where {@code differentAt} names a place of each,
     * how many different values the elements meeting it hold there: the least it can be, and how
     * many more it may be where an element, or its value, could not be read.
     *
     * <p>A value one meeting element holds is counted once however many others hold it. An element
     * nothing could say of adds one more at most, and none where its value is one a meeting element
     * already holds. Where {@code across} names the container whose elements each hold one of
     * {@code container}, the values are those of every element of all of them.
     *
     * @return null where the walk could not reach the container
     */
    HowManyAtARow howManyIn(TermPath container, Optional<Quantity.TheValue> differentAt,
                            Optional<TermPath> across, BorderQuantity.Observation row) {
        return differentAt.isPresent()
                ? row.keptOf(new DifferentMeetingIn(this, container, differentAt.get(), across))
                : howManyMeetIn(container, across, row);
    }

    /**
     * Where {@code element}, a reading of the row with one element chosen, holds {@code at}: the
     * one place, or the place the case it holds chooses — or null where the case could not be
     * read, or none of the key's takes it.
     */
    static TermPath placeOf(BorderQuantity.Observation element, Quantity.TheValue at) {
        return switch (at) {
            case Quantity.TheValue.AtAPlace(DecisionSubject.AnInput(TermPath path, var _)) -> path;
            case Quantity.TheValue.AtAPlace _ -> null;
            case Quantity.TheValue.ChosenByCase(TermPath of, ElementKey.ByCase key) -> {
                if (!(element.at(key.subject().from(of)) instanceof WalkResult.Reached<
                        ObservationAtPoint>(ObservationAtPoint.Value(ObservedValue subject)))) {
                    yield null;
                }
                ElementProjection way = key.readAlong(cases -> cases.leaves(subject));
                yield way == null ? null : way.from(of);
            }
        };
    }

    /** The value {@code element} holds at {@code place}, or null where that is null or the value
     *  could not be read. */
    static ObservedValue valueAt(BorderQuantity.Observation element, TermPath place) {
        return place != null && element.at(place) instanceof WalkResult.Reached<
                ObservationAtPoint>(ObservationAtPoint.Value(ObservedValue value)) ? value : null;
    }

    /** How many different values the elements of a container meeting one statement hold, by the
     *  statement, the container, where the value stands and the container holding the
     *  containers, where every one of them is counted. */
    private record DifferentMeetingIn(AStatementAtARow statement, TermPath container,
                                      Quantity.TheValue at, Optional<TermPath> across)
            implements BorderQuantity.ReadAlike<HowManyAtARow> {

        @Override
        public HowManyAtARow readAt(BorderQuantity.Observation row) {
            if (!(elementsIn(row, container, across)
                    instanceof WalkResult.Reached<List<BorderQuantity.Observation>> reached)) {
                return null;
            }
            Set<WhichValue> meeting = new HashSet<>();
            Set<WhichValue> maybe = new HashSet<>();
            int unreadValues = 0;
            Set<ReadingGap> why = new LinkedHashSet<>();
            for (BorderQuantity.Observation element : reached.value()) {
                Answer answer = statement.at(element);
                if (answer instanceof Answer.Fails) {
                    continue;
                }
                if (answer instanceof Answer.CouldNotTell(var stopped)) {
                    why.addAll(stopped);
                }
                TermPath place = placeOf(element, at);
                ObservedValue value = valueAt(element, place);
                if (value == null) {
                    why.add(ReadingGap.COULD_NOT_WALK);
                    unreadValues++;
                    continue;
                }
                ReadingGap stopped = ReadingGap.ofAComparisonOf(value);
                if (stopped != null) {
                    why.add(stopped);
                    unreadValues++;
                    continue;
                }
                (answer instanceof Answer.Holds ? meeting : maybe)
                        .add(element.whichStandsAt(place, value));
            }
            // As many as differ whatever their types are, and as many more as differ where some
            // types make them, where the row does not say which their type is.
            int least = different(meeting, WhichValue::perhaps);
            int most = different(meeting, WhichValue::surely);
            if (most > least) {
                why.add(ReadingGap.SAMENESS_NOT_TOLD);
            }
            maybe.addAll(meeting);
            return new HowManyAtARow(least, different(maybe, WhichValue::surely) - least
                    + unreadValues, why);
        }

        private static int different(Set<WhichValue> values, Function<WhichValue, Object> by) {
            return (int) values.stream().map(by).distinct().count();
        }
    }

    /**
     * How many elements meet a statement at one row.
     *
     * <p>An element the statement could not be read at is neither counted nor left out: the count
     * is somewhere from {@code meet} to {@code meet + unread}, and an element nothing could say of
     * is never one that fails.
     */
    record HowManyAtARow(int meet, int unread, Set<ReadingGap> why) {

        /** The reasons in the order they were met, as {@link Answer.CouldNotTell} keeps them. */
        public HowManyAtARow {
            why = Collections.unmodifiableSet(new LinkedHashSet<>(why));
        }

        /**
         * Whether {@code holds} holds of every count it may be, of none, or of some and not others
         * — which could not be told, and neither can a count {@code holds} could not work out.
         */
        Answer whether(java.util.function.IntFunction<ExactAnswer<Boolean>> holds) {
            boolean some = false;
            boolean every = true;
            Set<ReadingGap> stopped = new LinkedHashSet<>(why);
            for (int count = meet; count <= meet + unread; count++) {
                switch (holds.apply(count)) {
                    case ExactAnswer.Held<Boolean>(Boolean here) -> {
                        some |= here;
                        every &= here;
                    }
                    case ExactAnswer.Unheld<Boolean> unheld -> {
                        stopped.add(ReadingGap.of(unheld.why()));
                        every = false;
                        some = true;
                    }
                }
            }
            if (every) {
                return Answer.HOLDS;
            }
            return !some ? Answer.FAILS : new Answer.CouldNotTell(stopped);
        }
    }

    private Answer at(int number, BorderQuantity.Observation row, Answer[] answered,
                      PartsOfTheStatement numbered) {
        Answer known = answered[number];
        if (known != null) {
            return known;
        }
        Answer answer = atOnce(numbered.part(number), row, answered, numbered);
        answered[number] = answer;
        return answer;
    }

    private Answer atOnce(APart node, BorderQuantity.Observation row, Answer[] answered,
                          PartsOfTheStatement numbered) {
        Proposition part = node.part();
        return switch (part) {
            case Proposition.Always(boolean holds) -> holds ? Answer.HOLDS : Answer.FAILS;
            // Of the element this row is read with chosen: the last of those holding the value it
            // holds at the position.
            case Proposition.LastToHold(DecisionSubject.AnInput(TermPath container, var _),
                                        DecisionSubject.AnInput(TermPath position, var _),
                                        boolean holds, Spelling _) -> heldAs(holds, switch (
                    row.lastToHold(container, position)) {
                case BorderQuantity.Lastness.Last _ -> Said.TRUE;
                case BorderQuantity.Lastness.NotLast _ -> Said.FALSE;
                case BorderQuantity.Lastness.CouldNotTell(ReadingGap why) ->
                        new Said.NotRead(Set.of(why));
            });
            case Proposition.Truth(DecisionSubject.AnInput(TermPath at, var _), boolean holds,
                                   Spelling _) -> heldAs(holds, ofItsValue(at, row,
                    value -> value instanceof ObservedValue.Bool(boolean truth) ? truth : null));
            case Proposition.Present(DecisionSubject.AnInput(TermPath at, var _), boolean holds,
                                     Spelling _) -> heldAs(holds, ofItsValue(at, row,
                    value -> !(value instanceof ObservedValue.Absent)));
            case Proposition.InCases(DecisionSubject.AnInput(TermPath at, var _), CasesLeft cases,
                                     boolean holds, Spelling _) when askable(part) ->
                    heldAs(holds, amongCases(at, cases, row));
            case Proposition.SameValue(DecisionSubject.AnInput(TermPath one, var _),
                                       Operand.At<DecisionSubject>(
                                               DecisionSubject.AnInput(TermPath other, var _)),
                                       boolean holds, Spelling _) ->
                    heldAs(holds, theSame(one, other, row));
            case Proposition.SameValue(DecisionSubject.AnInput(TermPath at, var _),
                                       Operand.Written<DecisionSubject>(Value written),
                                       boolean holds, Spelling _) ->
                    heldAs(holds, theSameAsWritten(at, written, row));
            case Proposition.InTheStrings(
                    Proposition.InTheStrings.Strings.AtAPosition(TermPath at, var _),
                    StringsLanguage language, boolean holds, Spelling _) ->
                    switch (textAt(at, row)) {
                        case TextAtARow.Written(String text) -> heldAs(holds, Recognizer
                                .recognizes(language, language.meaning(), text)
                                .<Said>map(Said.Is::new)
                                .orElseGet(() -> new Said.NotRead(Set.of(ReadingGap.NO_VALUE))));
                        case TextAtARow.Unsaid(Said said) -> heldAs(holds, said);
                    };
            case Proposition.InTheStrings(Proposition.InTheStrings.Strings.OfAPiece(
                    var _, Optional<PartedString> parted), StringsLanguage language,
                    boolean holds, Spelling _) when onePieceOf(parted) != null ->
                    heldAs(holds, theOnePieceIn(parted.get(), language, row));
            case Proposition.All _ -> joined(node.parts().stream()
                    .map(each -> at(each, row, answered, numbered)).toList(), true);
            case Proposition.Any _ -> joined(node.parts().stream()
                    .map(each -> at(each, row, answered, numbered)).toList(), false);
            // At a row it answered at, what it states; at one it did not, nothing holds — and its
            // denial is asked as its own proposition, so a row that stopped holds neither.
            case Proposition.WhereItAnswers _ -> joined(node.parts().stream()
                    .map(each -> at(each, row, answered, numbered)).toList(), true);
            case Proposition.SoManyHold counted -> howManyHold(counted, node.parts()
                    .stream().map(each -> at(each, row, answered, numbered)).toList());
            case Proposition.OfTheWays _ ->
                    at(node.parts().getFirst(), row, answered, numbered);
            case Proposition.Some some -> {
                OverTheElements over = node.over();
                HowManyAtARow counted = over.ofTheElement().howManyMeetIn(over.container(), row);
                if (counted == null) {
                    yield new Answer.CouldNotTell(Set.of(ReadingGap.COULD_NOT_WALK));
                }
                yield counted.whether(count -> ExactAnswer.held(some.holds() == count > 0));
            }
            case Proposition.Compared compared
                    when compared.relation() instanceof Relation.Affine affine
                    && countIn(affine) instanceof Quantity.HowMany _ -> {
                HowManyAtARow counted = node.over().howManyIn(row);
                if (counted == null) {
                    yield new Answer.CouldNotTell(Set.of(ReadingGap.COULD_NOT_WALK));
                }
                yield countedAgainst(compared, affine, counted);
            }
            case Proposition.Compared compared when askable(compared) ->
                    heldAs(compared.holds(), switch (node.relation()) {
                        case OneRelation.OnAQuantity read -> heldAt(read, row);
                        case OneRelation.OnAProduct product -> product.at(row);
                        case OneRelation.OnARemainderByAnInput remainder -> remainder.at(row);
                        case OneRelation.OnARemainderOfAForm remainder -> remainder.at(row);
                        case OneRelation.OnStrings strings -> strings.at(row);
                        case OneRelation.NoQuantity unread -> unread.at();
                    });
            case Proposition.Compared _, Proposition.Truth _, Proposition.Present _,
                 Proposition.InCases _, Proposition.InTheStrings _, Proposition.SameValue _,
                 Proposition.StringInside _, Proposition.Unread _,
                 Proposition.OnAnApplication _, Proposition.SomeReachable _,
                 Proposition.LastToHold _ -> notAsked(part);
            case Proposition.Carried carried -> throw carried.handedToAReader();
        };
    }

    /** A count of elements, held against the number {@code compared} holds it against. */
    private static Answer countedAgainst(Proposition.Compared compared, Relation.Affine affine,
                                         HowManyAtARow counted) {
        ExactRatio weight = affine.form().coefs().values().iterator().next();
        Rel rel = affine.proposition().whenHolding(compared.holds());
        return counted.whether(n -> weight.times(ExactRatio.of(n))
                .flatMap(weighed -> weighed.plus(affine.form().constant()))
                .map(sum -> rel.holds(sum.signum())));
    }

    /**
     * The one container {@code stated} reads nothing beside, or null where it reads anything else
     * or none: what some of its elements meet, how many do, and what the element a reading of a
     * row stands at holds — every position it reads inside that container.
     *
     * <p>Read off the statement as written, and not off the statement put to rows: which
     * container it is about is all that is asked, and putting it to rows is the walk of every
     * relation it holds.
     */
    static TermPath containerItIsAbout(Proposition stated) {
        Set<TermPath> about = new LinkedHashSet<>();
        Set<TermPath> read = new LinkedHashSet<>();
        if (!readsOf(stated, about, read)) {
            return null;
        }
        // Every place a number is read off: a container it is read across the elements of is
        // one it is about, and any other place one it reads — for a number of the elements a
        // statement keeps, what the statement reads.
        for (NumericTerm term : numbersOf(stated)) {
            List<List<TermPath>> runs = term.runsReadAcross();
            for (TermPath place : term.placesReadOff()) {
                if (!place.insideAContainer() && runs.stream().anyMatch(run -> run.contains(place))) {
                    about.add(place);
                } else {
                    read.add(place);
                }
            }
        }
        for (TermPath each : read) {
            if (!each.insideAContainer()) {
                return null;
            }
            about.add(each.outermostContainer());
        }
        return about.size() == 1 ? about.iterator().next() : null;
    }

    /**
     * Adds what {@code stated} reads of the input other than its numbers: the containers its
     * quantifiers and counts are over, to {@code about} where the container is a parameter's own
     * and to {@code read} where it is inside another, and every position it asks of its own value
     * to {@code read}. False where it reads something no position of the input is.
     */
    private static boolean readsOf(Proposition stated, Set<TermPath> about, Set<TermPath> read) {
        return StatementReading.<Boolean>over((each, again) -> readsOfAt(each, about, read, again))
                .read(stated);
    }

    private static boolean readsOfAt(Proposition stated, Set<TermPath> about, Set<TermPath> read,
                                     StatementReading<Boolean> again) {
        return switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _ -> stated.everyPart(again);
            default -> readsOfAlone(stated, about, read, again);
        };
    }

    /** {@link #readsOf} of a statement that is not read as its parts are. */
    private static boolean readsOfAlone(Proposition stated, Set<TermPath> about,
                                        Set<TermPath> read, StatementReading<Boolean> again) {
        List<TermPath> asked = positionsAskedBy(stated);
        if (asked != null) {
            read.addAll(asked);
            return true;
        }
        return switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.SoManyHold _, Proposition.OfTheWays _ ->
                    throw new IllegalArgumentException("a join is read as its parts are");
            case Proposition.Some some -> overElementsOf(some.container().inputPosition(), about,
                    read) && again.read(some.ofTheElement());
            case Proposition.Compared compared
                    when compared.relation() instanceof Relation.Affine affine
                    && countIn(affine) instanceof Quantity.HowMany count -> {
                read.addAll(count.valuePlaces());
                yield overElementsOf(count.container(), about, read)
                        && again.read(count.meeting());
            }
            case Proposition.Compared _, Proposition.Always _, Proposition.LastToHold _ -> true;
            case Proposition.Truth _, Proposition.Present _, Proposition.InCases _,
                 Proposition.InTheStrings _, Proposition.SameValue _,
                 Proposition.StringInside _,
                 Proposition.Unread _, Proposition.OnAnApplication _,
                 Proposition.SomeReachable _ -> false;
            case Proposition.Carried carried -> throw carried.handedToAReader();
        };
    }

    /** {@code container}, which a quantifier or a count is over, filed as {@link #readsOf}
     *  says. */
    private static boolean overElementsOf(TermPath container, Set<TermPath> about,
                                          Set<TermPath> read) {
        if (container == null) {
            return false;
        }
        if (container.insideAContainer()) {
            read.add(container);
        } else {
            about.add(container);
        }
        return true;
    }

    /**
     * What this says of each element of {@code container}, by what it is read as: what some element
     * meets, or what the elements a count counts meet.
     */
    Map<Spelling,AStatementAtARow> ofEachElementOf(TermPath container) {
        Map<Spelling,AStatementAtARow> out = new LinkedHashMap<>();
        elements.forEach((key, over) -> {
            if (over.container().equals(container)) {
                out.put(key, over.ofTheElement());
            }
        });
        return out;
    }

    /**
     * This statement read as what it comes to from how many elements of {@code container} meet
     * each of {@link #ofEachElementOf} — the {@code i}-th of them where {@code index} files it at
     * {@code i} — for containers of up to {@code most} elements.
     *
     * <p>For choosing elements before any row holds them, so it is read once and put to every
     * choice: a part about anything but how many elements meet something is not known, and a part
     * standing in many places is one part.
     */
    Counting counting(TermPath container, Map<Spelling,Integer> index, int most) {
        Counting.Built built = new Counting.Built(most);
        int root = built.node(stated, this, container, index);
        return built.done(root);
    }

    /**
     * A statement as what it comes to from how many elements meet each thing it says of one
     * element: holding, failing, or not known — the last where a part is about anything else, or
     * where the counts leave room for it to come out both ways.
     *
     * <p>Each part once, by its spelling, so a statement holding one quantifier in many places
     * reads it once per choice.
     */
    static final class Counting {

        /** It holds whatever else the elements meet. */
        static final byte HOLDS = 1;
        /** It fails whatever else the elements meet. */
        static final byte FAILS = 0;
        /** It may come out either way. */
        static final byte EITHER = 2;

        /** What a part is, as this reads it. */
        private enum Kind {
            /** Every one of its parts. */
            ALL,
            /** Some one of its parts. */
            ANY,
            /** Some element meeting a thing said of one, or none. */
            SOME,
            /** How many elements meet a thing said of one, held against a number. */
            COUNTED,
            /** Its answer, whatever the elements are. */
            SETTLED
        }

        private final Kind[] kind;
        private final int[][] parts;
        /** The thing said of an element a part counts, for a quantifier or a count. */
        private final int[] counts;
        /** For a quantifier, whether it is some element; for a settled part, its answer. */
        private final byte[] answer;
        /** For a count, what it comes to at each number of elements, {@link #EITHER} where that
         *  number could not be held against it. */
        private final byte[][] byNumber;
        private final int root;
        /** What each part came to in the asking under way, cleared before each: one of these is
         *  asked by one walk at a time, and asked at every step of it. */
        private final byte[] known;

        private Counting(Built built, int root) {
            int size = built.kind.size();
            this.kind = new Kind[size];
            this.parts = new int[size][];
            this.counts = new int[size];
            this.answer = new byte[size];
            this.byNumber = new byte[size][];
            for (int i = 0; i < size; i++) {
                kind[i] = built.kind.get(i);
                parts[i] = built.parts.get(i);
                counts[i] = built.counts.get(i);
                answer[i] = built.answer.get(i);
                byNumber[i] = built.byNumber.get(i);
            }
            this.root = root;
            this.known = new byte[size];
        }

        /**
         * What the statement comes to where {@code meeting} elements meet each thing it says of
         * one element and up to {@code more} besides.
         */
        byte at(int[] meeting, int[] more) {
            Arrays.fill(known, (byte) -1);
            return at(root, meeting, more, known);
        }

        private byte at(int node, int[] meeting, int[] more, byte[] known) {
            if (known[node] >= 0) {
                return known[node];
            }
            byte out = switch (kind[node]) {
                case ALL, ANY -> {
                    byte settling = kind[node] == Kind.ALL ? FAILS : HOLDS;
                    byte either = kind[node] == Kind.ALL ? HOLDS : FAILS;
                    for (int part : parts[node]) {
                        byte one = at(part, meeting, more, known);
                        if (one == settling) {
                            either = settling;
                            break;
                        }
                        if (one == EITHER) {
                            either = EITHER;
                        }
                    }
                    yield either;
                }
                case SOME -> {
                    int i = counts[node];
                    boolean held = answer[node] == HOLDS;
                    yield meeting[i] > 0 ? (held ? HOLDS : FAILS)
                            : more[i] == 0 ? (held ? FAILS : HOLDS) : EITHER;
                }
                case COUNTED -> {
                    int i = counts[node];
                    byte[] table = byNumber[node];
                    byte first = EITHER;
                    for (int n = meeting[i]; n <= meeting[i] + more[i]; n++) {
                        byte here = n < table.length ? table[n] : EITHER;
                        if (here == EITHER || (n > meeting[i] && here != first)) {
                            first = EITHER;
                            break;
                        }
                        first = here;
                    }
                    yield first;
                }
                case SETTLED -> answer[node];
            };
            known[node] = out;
            return out;
        }

        /** The parts as they are read, each once. */
        private static final class Built {

            private final int most;
            private final List<Kind> kind = new ArrayList<>();
            private final List<int[]> parts = new ArrayList<>();
            private final List<Integer> counts = new ArrayList<>();
            private final List<Byte> answer = new ArrayList<>();
            private final List<byte[]> byNumber = new ArrayList<>();
            private final Map<Spelling,Integer> read = new HashMap<>();

            Built(int most) {
                this.most = most;
            }

            Counting done(int root) {
                return new Counting(this, root);
            }

            int node(Proposition part, AStatementAtARow of, TermPath container,
                     Map<Spelling,Integer> index) {
                Integer had = read.get(part.spelling());
                if (had != null) {
                    return had;
                }
                int out = switch (part) {
                    case Proposition.Always(boolean holds) ->
                            add(Kind.SETTLED, null, 0, holds ? HOLDS : FAILS, null);
                    case Proposition.All all -> add(Kind.ALL, all.parts().stream()
                            .mapToInt(each -> node(each, of, container, index)).toArray(), 0,
                            EITHER, null);
                    case Proposition.Any any -> add(Kind.ANY, any.parts().stream()
                            .mapToInt(each -> node(each, of, container, index)).toArray(), 0,
                            EITHER, null);
                    case Proposition.WhereItAnswers where -> add(Kind.ALL, new int[] {
                            node(where.answers(), of, container, index),
                            node(where.states(), of, container, index)}, 0, EITHER, null);
                    case Proposition.OfTheWays ways -> node(ways.written(), of, container, index);
                    case Proposition.Some some
                            when of.elements.get(keyOf(some)) instanceof OverTheElements over
                            && over.container().equals(container)
                            && index.containsKey(keyOf(some)) ->
                            add(Kind.SOME, null, index.get(keyOf(some)),
                                    some.holds() ? HOLDS : FAILS, null);
                    case Proposition.Compared compared
                            when compared.relation() instanceof Relation.Affine affine
                            && countIn(affine) instanceof Quantity.HowMany count
                            && count.differentAt().isEmpty()
                            && count.of() instanceof Quantity.Elements.OfOne
                            && of.elements.get(count.spelling()) instanceof OverTheElements over
                            && over.container().equals(container)
                            && index.containsKey(count.spelling()) ->
                            add(Kind.COUNTED, null, index.get(count.spelling()), EITHER,
                                    byNumber(compared, affine));
                    // A count of statements comes to either here: that claims nothing of it.
                    case Proposition.Some _, Proposition.Compared _, Proposition.Truth _,
                         Proposition.InCases _, Proposition.Present _, Proposition.InTheStrings _,
                         Proposition.SameValue _,                         Proposition.StringInside _,
                         Proposition.LastToHold _, Proposition.Carried _,
                         Proposition.SomeReachable _, Proposition.Unread _,
                         Proposition.OnAnApplication _, Proposition.SoManyHold _ ->
                            add(Kind.SETTLED, null, 0, EITHER, null);
                };
                read.put(part.spelling(), out);
                return out;
            }

            /** What a count held against a number comes to at each number of elements. */
            private byte[] byNumber(Proposition.Compared compared, Relation.Affine affine) {
                byte[] out = new byte[most + 1];
                for (int n = 0; n <= most; n++) {
                    out[n] = switch (countedAgainst(compared, affine,
                            new HowManyAtARow(n, 0, Set.of()))) {
                        case Answer.Holds _ -> HOLDS;
                        case Answer.Fails _ -> FAILS;
                        case Answer.CouldNotTell _ -> EITHER;
                    };
                }
                return out;
            }

            private int add(Kind what, int[] of, int count, byte said, byte[] table) {
                kind.add(what);
                parts.add(of);
                counts.add(count);
                answer.add(said);
                byNumber.add(table);
                return kind.size() - 1;
            }
        }
    }

    /**
     * What a part no row can be asked about comes to at every row: not known, and why — a part
     * nothing read says what stopped it, and any other is something the row does not write.
     */
    private static Answer notAsked(Proposition part) {
        return new Answer.CouldNotTell(Set.of(ReadingGap.ReachNotRead.of(
                Proposition.firstStopIn(part))));
    }

    private static Said heldAt(OneRelation.OnAQuantity relation, BorderQuantity.Observation row) {
        LinearQuantity over = relation.over();
        return switch (over.valuesOf(over.read(row))) {
            case ValuesAtARow.Read(Map<NumericTerm, Place> values) ->
                    switch (relation.holdsAt(values)) {
                        case ExactAnswer.Held<Boolean>(Boolean holds) -> new Said.Is(holds);
                        case ExactAnswer.Unheld<Boolean> unheld ->
                                new Said.NotRead(Set.of(ReadingGap.of(unheld.why())));
                    };
            case ValuesAtARow.CouldNotTell(var why) -> new Said.NotRead(why);
            case ValuesAtARow.NoneHere _ -> Said.NOTHING_THERE;
        };
    }

    /** {@code parted} where it says the one piece at an index of a string, or null. */
    private static PartedString onePieceOf(Optional<PartedString> parted) {
        return parted.isPresent() && parted.get().isOnePiece() ? parted.get() : null;
    }

    /**
     * What {@code row} says of the one piece {@code parted} names being one of the strings of
     * {@code language}: its string worked out as the run time works it out
     * ({@link BoundUnderEvaluation#mapped}) and parted as the run time parts it
     * ({@link BoundUnderEvaluation#parted}). Nothing there where the string has fewer pieces, so
     * the piece is in no language and out of none.
     */
    private static Said theOnePieceIn(PartedString parted, StringsLanguage language,
                                      BorderQuantity.Observation row) {
        return switch (onePieceAt(parted, row)) {
            case TextAtARow.Unsaid(Said said) -> said;
            case TextAtARow.Written(String piece) -> Recognizer.recognizes(language,
                            language.meaning(), piece)
                    .<Said>map(Said.Is::new)
                    .orElseGet(() -> new Said.NotRead(Set.of(ReadingGap.NO_VALUE)));
        };
    }

    /**
     * The one piece {@code parted} names, of the string {@code row} puts at its position: worked
     * out as the run time works it out ({@link BoundUnderEvaluation#mapped}) and parted as the
     * run time parts it ({@link BoundUnderEvaluation#parted}). Nothing there where the string has
     * fewer pieces.
     *
     * <p>The one place a row's piece is read, for what is said of the piece and for what it is
     * held against.
     */
    private static TextAtARow onePieceAt(PartedString parted, BorderQuantity.Observation row) {
        TextAtARow text = textAt(parted.string(), row);
        if (!(text instanceof TextAtARow.Written(String whole))) {
            return text;
        }
        String converted = BoundUnderEvaluation.mapped(parted.conversion(), whole);
        if (converted == null) {
            return new TextAtARow.Unsaid(new Said.NotRead(Set.of(ReadingGap.NO_VALUE)));
        }
        List<String> pieces = BoundUnderEvaluation.parted(converted, parted.separator());
        return parted.from() >= pieces.size() ? new TextAtARow.Unsaid(Said.NOTHING_THERE)
                : new TextAtARow.Written(pieces.get(Math.toIntExact(parted.from())));
    }

    /** The string a row put at a position, or why a reader has none to read. */
    private sealed interface TextAtARow {

        /** The string the row wrote. */
        record Written(String text) implements TextAtARow { }

        /** Nothing to read: the row put nothing there, or the walk or the value did not say. */
        record Unsaid(Said said) implements TextAtARow { }
    }

    /**
     * The string {@code row} put at {@code at}, a position of the input a string stands at.
     *
     * <p>A newtype is no step of a path, so what stands at a position declared a newtype over
     * {@code String} is the construction, and the string is the one inside it
     * ({@link ObservedValue#scalarInside}), taken off the way a term of the position is read.
     */
    private static TextAtARow textAt(TermPath at, BorderQuantity.Observation row) {
        return switch (row.at(at)) {
            case WalkResult.CouldNotWalk<ObservationAtPoint> _ -> new TextAtARow.Unsaid(
                    new Said.NotRead(Set.of(ReadingGap.COULD_NOT_WALK)));
            case WalkResult.Reached(ObservationAtPoint standing) -> switch (standing) {
                case ObservationAtPoint.Value(ObservedValue value) -> {
                    ObservedValue inside = ObservedValue.scalarInside(value);
                    if (inside.cause() != null) {
                        yield new TextAtARow.Unsaid(
                                new Said.NotRead(Set.of(ReadingGap.of(inside.cause()))));
                    }
                    yield inside instanceof ObservedValue.Text(String text)
                            ? new TextAtARow.Written(text)
                            : new TextAtARow.Unsaid(new Said.NotRead(Set.of(ReadingGap.NO_VALUE)));
                }
                case ObservationAtPoint.WroteNothing _,
                     ObservationAtPoint.BelongsToAnotherReading _ ->
                        new TextAtARow.Unsaid(Said.NOTHING_THERE);
            };
        };
    }

    /** What is said where some string of a statement could not be read: what stopped the first
     *  that was stopped, and otherwise that the row put nothing there. */
    private static Said unsaid(TextAtARow... texts) {
        for (TextAtARow each : texts) {
            if (each instanceof TextAtARow.Unsaid(Said said) && said instanceof Said.NotRead) {
                return said;
            }
        }
        return Said.NOTHING_THERE;
    }

    /**
     * What a row put at {@code at}, asked {@code asked}: what it answers, nothing where the row put
     * nothing there, and not read where the walk did not get there or what stands there is no value
     * it answers of.
     */
    private static Said ofItsValue(TermPath at, BorderQuantity.Observation row,
                                   Function<ObservedValue, Boolean> asked) {
        return switch (row.at(at)) {
            case WalkResult.CouldNotWalk<ObservationAtPoint> _ ->
                    new Said.NotRead(Set.of(ReadingGap.COULD_NOT_WALK));
            case WalkResult.Reached(ObservationAtPoint standing) -> switch (standing) {
                case ObservationAtPoint.Value(ObservedValue value) -> {
                    Boolean answer = value.unread() != null ? null : asked.apply(value);
                    if (answer == null) {
                        yield new Said.NotRead(Set.of(ReadingGap.NO_VALUE));
                    }
                    yield new Said.Is(answer);
                }
                // The row put nothing here under this reading: another reading of the row is where
                // its values here are.
                case ObservationAtPoint.WroteNothing _,
                     ObservationAtPoint.BelongsToAnotherReading _ -> Said.NOTHING_THERE;
            };
        };
    }

    /**
     * Whether the value a row put at {@code at} is one of {@code cases}: whether the walk reaches it
     * at the position narrowed to them, as every narrowed position a reading names is reached.
     *
     * <p>Asked of the walk and not of the value. What a row wrote at a position arrives wearing the
     * names the position is declared under, and the walk is what takes them off before it asks
     * which case a value is ({@link ObservedValue#inside}): the value at a position declared
     * {@code Open = Flag} is in the case it wraps, and a record whose own field is called
     * {@code value} is the case it is. True where a value is there and the narrowed walk reaches
     * it, false where a value is there and it does not, nothing where the row put nothing there,
     * and not read where the walk did not get there.
     */
    private static Said amongCases(TermPath at, CasesLeft cases, BorderQuantity.Observation row) {
        Said there = ofItsValue(at, row, _ -> true);
        if (!Said.TRUE.equals(there)) {
            return there;
        }
        // The value this reading holds at the position is there, so nothing of it standing under
        // the cases is that value being another case — whether the row wrote nothing there at
        // all, or only the other elements of a container this reading did not choose did. A value
        // the position is narrowed to cases sharing none with these is none of them.
        if (!at.admits(cases)) {
            return Said.FALSE;
        }
        return switch (row.at(at.refine(cases))) {
            case WalkResult.CouldNotWalk<ObservationAtPoint> _ ->
                    new Said.NotRead(Set.of(ReadingGap.COULD_NOT_WALK));
            case WalkResult.Reached(ObservationAtPoint standing) -> switch (standing) {
                case ObservationAtPoint.Value _ -> Said.TRUE;
                case ObservationAtPoint.WroteNothing _,
                     ObservationAtPoint.BelongsToAnotherReading _ -> Said.FALSE;
            };
        };
    }

    /**
     * Whether a row put one value at both {@code at} and {@code otherAt}: true where it is the same
     * value, false where it is two, nothing where the row put nothing at one of them under this
     * reading, and not read where the walk did not get to one of them or what stands there is no
     * value to compare.
     */
    private static Said theSame(TermPath at, TermPath otherAt, BorderQuantity.Observation row) {
        if (!(row.at(at) instanceof WalkResult.Reached<ObservationAtPoint>(
                ObservationAtPoint first))
                || !(row.at(otherAt) instanceof WalkResult.Reached<ObservationAtPoint>(
                ObservationAtPoint second))) {
            return new Said.NotRead(Set.of(ReadingGap.COULD_NOT_WALK));
        }
        if (!(first instanceof ObservationAtPoint.Value(ObservedValue left))
                || !(second instanceof ObservationAtPoint.Value(ObservedValue right))) {
            return Said.NOTHING_THERE;
        }
        // A value any part of which could not be read is no value to be equal or unequal to
        // another, and two sequences holding the same in another order are one value or two by
        // what their type is, which the row says where it holds the declarations.
        for (ObservedValue each : List.of(left, right)) {
            ReadingGap stopped = ReadingGap.ofAComparisonOf(each);
            if (stopped != null) {
                return new Said.NotRead(Set.of(stopped));
            }
        }
        WhichValue one = row.whichStandsAt(at, left);
        WhichValue other = row.whichStandsAt(otherAt, right);
        if (one.surely().equals(other.surely())) {
            return Said.TRUE;
        }
        return one.perhaps().equals(other.perhaps())
                ? new Said.NotRead(Set.of(ReadingGap.SAMENESS_NOT_TOLD)) : Said.FALSE;
    }

    /** Whether the value a row writes at {@code at} is {@code written}, as the language
     *  compares values: a number by what it denotes, not by how many digits it was written with. */
    private static Said theSameAsWritten(TermPath at, Value written,
                                         BorderQuantity.Observation row) {
        if (!(row.at(at) instanceof WalkResult.Reached<ObservationAtPoint>(
                ObservationAtPoint point))) {
            return new Said.NotRead(Set.of(ReadingGap.COULD_NOT_WALK));
        }
        if (!(point instanceof ObservationAtPoint.Value(ObservedValue seen))) {
            return Said.NOTHING_THERE;
        }
        ReadingGap notRead = ReadingGap.ofAComparisonOf(seen);
        if (notRead != null) {
            return new Said.NotRead(Set.of(notRead));
        }
        Boolean same = WrittenValues.denotes(seen, written);
        return same == null ? new Said.NotRead(Set.of(ReadingGap.NO_VALUE))
                : new Said.Is(same);
    }

    /**
     * What a row says of one part, before which way round the part is stated is applied: the part
     * true or false there, nothing there for it to be either, or not read.
     *
     * <p>Apart from {@link Answer} because a denial is read off this and not off an answer. A row
     * holding no value a part is about is on neither side of it, so the part and its denial both
     * fail there — read off a failing answer, the denial would hold.
     */
    sealed interface Said {

        /** The part is {@code truth} at the row. */
        record Is(boolean truth) implements Said {}

        /** The row holds no value the part is about. */
        record NothingThere() implements Said {}

        /** What the part is about could not be read at the row, for these reasons. */
        record NotRead(Set<ReadingGap> why) implements Said {}

        Said TRUE = new Is(true);

        Said FALSE = new Is(false);

        Said NOTHING_THERE = new NothingThere();
    }

    /**
     * {@code said} as an answer where the part is held, and the other way round where it is denied
     * — failing both ways where there is nothing there.
     */
    private static Answer heldAs(boolean holds, Said said) {
        return switch (said) {
            case Said.Is(boolean truth) -> truth == holds ? Answer.HOLDS : Answer.FAILS;
            case Said.NothingThere _ -> Answer.FAILS;
            case Said.NotRead(Set<ReadingGap> why) -> new Answer.CouldNotTell(why);
        };
    }

    /**
     * Whether as many of {@code counted}'s statements hold as it admits, each answered at the row
     * as {@code each} says.
     *
     * <p>One that could not be told may hold or fail ({@link Proposition.SoManyHold#comesOut}),
     * and it is settled only where every way those come out says the same.
     */
    private static Answer howManyHold(Proposition.SoManyHold counted, List<Answer> each) {
        Set<ReadingGap> unread = new LinkedHashSet<>();
        List<Boolean> mayHold = new ArrayList<>();
        List<Boolean> mayFail = new ArrayList<>();
        for (Answer one : each) {
            if (one instanceof Answer.CouldNotTell(Set<ReadingGap> why)) {
                unread.addAll(why);
            }
            mayHold.add(!(one instanceof Answer.Fails));
            mayFail.add(!(one instanceof Answer.Holds));
        }
        return switch (counted.comesOut(mayHold, mayFail)) {
            case HOLDING -> Answer.HOLDS;
            case FAILING -> Answer.FAILS;
            case EITHER_WAY -> new Answer.CouldNotTell(unread);
        };
    }

    /**
     * Every one of {@code parts} holding where {@code every}, and some one of them where not:
     * settled by one part that settles it whatever the others are, and otherwise not read where a
     * part was not.
     */
    private static Answer joined(List<Answer> parts, boolean every) {
        Answer settling = every ? Answer.FAILS : Answer.HOLDS;
        Set<ReadingGap> unread = new LinkedHashSet<>();
        for (Answer part : parts) {
            if (part.equals(settling)) {
                return settling;
            }
            if (part instanceof Answer.CouldNotTell(Set<ReadingGap> why)) {
                unread.addAll(why);
            }
        }
        if (!unread.isEmpty()) {
            return new Answer.CouldNotTell(unread);
        }
        return every ? Answer.HOLDS : Answer.FAILS;
    }

    /**
     * How many totals in a row {@code total} is tried at for an element of whole numbers to stand
     * where a relation this reads puts it: where a relation weighs an element's number {@code w}
     * times the total, the element comes to the line only at a total of one remainder by
     * {@code w}, so as many totals in a row are one of each. One where no relation reads the total
     * beside an element's number at a whole multiple of it.
     */
    int remaindersOf(NumericTerm total) {
        int out = 1;
        for (OneRelation each : relations.values()) {
            if (!(each instanceof OneRelation.OfAForm(LinearQuantity _,
                    LinearForm<NumericTerm> form, Rel _))
                    || !(form.coefs().get(total) instanceof ExactRatio weight)) {
                continue;
            }
            for (Map.Entry<NumericTerm, ExactRatio> other : form.coefs().entrySet()) {
                if (other.getKey() instanceof NumericTerm.ValueOf value
                        && value.position().insideAContainer()
                        && other.getValue().dividedBy(weight).orNull() instanceof ExactRatio apart
                        && apart.isWhole()
                        && apart.floor().orNull() instanceof BigInteger whole
                        && whole.abs().bitLength() < Integer.SIZE - 1) {
                    out = Math.max(out, whole.abs().intValue());
                }
            }
        }
        return out;
    }

    /**
     * Where each relation this reads over {@code term} turns over, with every other number it reads
     * standing where {@code beside} says: the value of the term at which the relation's two sides
     * meet, and how the term stands to it where the relation holds.
     *
     * <p>Between two of these, and past the last of them, every relation reads any value of the
     * term the same way. So a value from each run between them and each of them itself are every
     * way a value of the term can answer the relations.
     *
     * <p>Statements about the elements of a container are no relation over the term and turn
     * nowhere here; whether a value meets one is read element by element where it is asked.
     *
     * @return null where a relation over the term reads a number {@code beside} does not hold, or
     *         turns at a number that could not be worked out: where it turns is not known, and a
     *         value chosen from a run could answer it either way
     */
    List<TurningPlace<ExactRatio>> turnsAt(NumericTerm term, Map<NumericTerm, Place> beside) {
        List<TurningPlace<ExactRatio>> out = new ArrayList<>();
        for (OneRelation each : relations.values()) {
            switch (each) {
                case OneRelation.OfAForm(LinearQuantity _, LinearForm<NumericTerm> form,
                                         Rel rel) -> {
                    ExactRatio weight = form.coefs().get(term);
                    if (weight == null) {
                        continue;
                    }
                    ExactAnswer<ExactRatio> rest = ExactAnswer.held(form.constant());
                    for (Map.Entry<NumericTerm, ExactRatio> other : form.coefs().entrySet()) {
                        if (other.getKey().equals(term)) {
                            continue;
                        }
                        Place at = beside.get(other.getKey());
                        if (at == null) {
                            return null;
                        }
                        ExactRatio by = other.getValue();
                        rest = rest.flatMap(sum -> by.times(Count.number(at).exactly())
                                .flatMap(sum::plus));
                    }
                    if (!(rest.flatMap(sum -> sum.negated().dividedBy(weight))
                            instanceof ExactAnswer.Held<ExactRatio>(ExactRatio at))) {
                        return null;
                    }
                    out.add(new TurningPlace<>(at, rel.scaledBySign(weight.signum())));
                }
                case OneRelation.OnAnOrder(LinearQuantity _, NumericTerm on, Place at, Rel rel) -> {
                    if (on.equals(term)) {
                        out.add(new TurningPlace<>(Count.number(at).exactly(), rel));
                    }
                }
                // Over one factor, a product is the other factor's multiple of it: it turns at the
                // level over what the other holds, and where the product passes an end of its type
                // and holds no value at all. Where the other holds nought it is nought, and turns
                // nowhere.
                case OneRelation.OnAProduct product -> {
                    int at = product.terms().indexOf(term);
                    if (at < 0) {
                        continue;
                    }
                    Place other = beside.get(product.terms().get(1 - at));
                    if (other == null) {
                        return null;
                    }
                    ExactRatio by = Count.number(other).exactly();
                    if (by.signum() == 0) {
                        continue;
                    }
                    if (!(product.weight().times(by)
                            instanceof ExactAnswer.Held<ExactRatio>(ExactRatio weighed))
                            || !(product.constant().negated().dividedBy(weighed)
                            instanceof ExactAnswer.Held<ExactRatio>(ExactRatio level))) {
                        return null;
                    }
                    out.add(new TurningPlace<>(level,
                            product.rel().scaledBySign(weighed.signum())));
                    for (TurningPlace<Endpoint> end : List.of(
                            new TurningPlace<>(Carrier.WHOLE.extent().low(), Rel.GE),
                            new TurningPlace<>(Carrier.WHOLE.extent().high(), Rel.LE))) {
                        if (!(end.at().at() instanceof Count count)
                                || !(count.exactly().dividedBy(by)
                                instanceof ExactAnswer.Held<ExactRatio>(ExactRatio past))) {
                            return null;
                        }
                        // Past it the product is no value, whatever the relation says of one.
                        out.add(new TurningPlace<>(past, end.holding().scaledBySign(by.signum())));
                    }
                }
                // What one number leaves of another turns at no place of either: the values it
                // holds of come round at a distance the other sets.
                case OneRelation.OnARemainderByAnInput remainder -> {
                    if (remainder.terms().contains(term)) {
                        return null;
                    }
                }
                // What a form leaves of a divisor comes round at every divisor along it.
                case OneRelation.OnARemainderOfAForm remainder -> {
                    if (remainder.terms().contains(term)) {
                        return null;
                    }
                }
                // What is said of strings turns on the strings and on no place of an order, which
                // is not known.
                case OneRelation.OnStrings strings -> {
                    if (strings.terms().contains(term)) {
                        return null;
                    }
                }
                // A relation no row is read at turns wherever it does, which is not known.
                case OneRelation.NoQuantity(LinearForm<NumericTerm> form) -> {
                    if (form.coefs().containsKey(term)) {
                        return null;
                    }
                }
            }
        }
        return out;
    }

    /**
     * Those of {@link #turnsAt} that tell some value of {@code run} from another: a clause that
     * says of every value of the run what it says of one parts it nowhere. What the rules leave a
     * number is often what a clause says of it, and then the end it stops at is such a place — but
     * not for being an end: a clause that only the end meets tells it from the rest.
     *
     * @return null where {@link #turnsAt} is
     */
    List<TurningPlace<ExactRatio>> turnsInside(NumericDomain.Bounds run, NumericTerm term,
                                               Map<NumericTerm, Place> beside) {
        return wherever(turnsAt(term, beside), turn -> turn.parts(run,
                place -> Count.number(place).exactly().compareTo(turn.at())));
    }

    /** The same of {@link #placesTurnedAt}. */
    List<TurningPlace<Place>> placesTurnedInside(NumericDomain.Bounds run, NumericTerm term,
                                                 Map<NumericTerm, Place> beside) {
        return wherever(placesTurnedAt(term, beside),
                turn -> turn.parts(run, place -> place.compareTo(turn.at())));
    }

    private static <T> List<TurningPlace<T>> wherever(List<TurningPlace<T>> turns,
                                                      Predicate<TurningPlace<T>> kept) {
        return turns == null ? null : turns.stream().filter(kept).toList();
    }

    /**
     * Where each relation this reads over {@code term} turns over, for a term whose values are
     * ordered and not counted, with every other position it reads standing where {@code beside}
     * says: the places the term is held against.
     *
     * <p>There is no number to weigh such a term by, so the one place a relation turns is the place
     * the term is compared with: written in the relation, or held at the other position the
     * quantity reads it against ({@link LinearQuantity#levelWith}). Between two of them, and past
     * the last, every relation reads any value of the term the same way.
     *
     * @return null where the quantity a relation reads the term on says no one place is level with
     *         it, which a value chosen from a run could answer either way
     */
    List<TurningPlace<Place>> placesTurnedAt(NumericTerm term, Map<NumericTerm, Place> beside) {
        List<TurningPlace<Place>> out = new ArrayList<>();
        for (OneRelation each : relations.values()) {
            switch (each) {
                case OneRelation.OfAForm(LinearQuantity over, LinearForm<NumericTerm> form,
                                         Rel rel) -> {
                    if (!form.coefs().containsKey(term)) {
                        continue;
                    }
                    Place level = over.levelWith(term, form.constant(), beside);
                    if (level == null) {
                        return null;
                    }
                    out.add(new TurningPlace<>(level,
                            rel.scaledBySign(form.coefs().get(term).signum())));
                }
                case OneRelation.OnAnOrder(LinearQuantity _, NumericTerm on, Place at, Rel rel) -> {
                    if (on.equals(term)) {
                        out.add(new TurningPlace<>(at, rel));
                    }
                }
                case OneRelation.OnAProduct product -> {
                    if (product.terms().contains(term)) {
                        return null;
                    }
                }
                case OneRelation.OnARemainderByAnInput remainder -> {
                    if (remainder.terms().contains(term)) {
                        return null;
                    }
                }
                case OneRelation.OnARemainderOfAForm remainder -> {
                    if (remainder.terms().contains(term)) {
                        return null;
                    }
                }
                case OneRelation.OnStrings strings -> {
                    if (strings.terms().contains(term)) {
                        return null;
                    }
                }
                case OneRelation.NoQuantity(LinearForm<NumericTerm> form) -> {
                    if (form.coefs().containsKey(term)) {
                        return null;
                    }
                }
            }
        }
        return out;
    }

    /**
     * A statement about the elements of a container: the container, what each is asked, and,
     * where how many different values those meeting it hold is what is counted, where the values
     * stand — and the container whose elements hold one each, where every one of them is counted.
     */
    private record OverTheElements(TermPath container, AStatementAtARow ofTheElement,
                                   Optional<Quantity.TheValue> differentAt,
                                   Optional<TermPath> across) {

        /** Whether it may turn on which value stands at {@code at}: the container, where the
         *  values counted stand, or what each element is asked. */
        boolean turnsOnTheValueAt(TermPath at) {
            return readAt(List.of(container), at)
                    || differentAt.filter(value -> readAt(value.places(), at)).isPresent()
                    || ofTheElement.turnsOnTheValueAt(at);
        }

        /** How many elements meet what each is asked at {@code row}, or how many different values
         *  they hold; null where the walk could not reach the container. */
        HowManyAtARow howManyIn(BorderQuantity.Observation row) {
            return ofTheElement.howManyIn(container, differentAt, across, row);
        }
    }

    /** One relation, as the quantity a row is read at and what its numbers have to come to. */
    sealed interface OneRelation {

        /** The numbers of a row the relation is about, whether or not a row can be read at them. */
        List<NumericTerm> terms();

        /** A relation read at a quantity of the row's numbers. */
        sealed interface OnAQuantity extends OneRelation {

            LinearQuantity over();

            /** Whether the relation holds at the numbers a row read at {@link #over}. */
            ExactAnswer<Boolean> holdsAt(Map<NumericTerm, Place> values);

            @Override
            default List<NumericTerm> terms() {
                return over().terms();
            }
        }

        /**
         * Whether a string is among the pieces of another parted at a code point, as the number
         * one where it is and nought where it is not, weighed and with a constant added, against
         * nought.
         *
         * <p>Each string is the string at a position, or what case conversions make of it, worked
         * out as the run time works it out ({@link BoundUnderEvaluation#mapped}) and parted as
         * the run time parts it ({@link BoundUnderEvaluation#parted}). No number of the row is
         * read, so it divides no order and a place a term turns at is not known.
         *
         * @param value    the string looked for
         * @param string   the string parted
         * @param weight   what the membership is weighed by
         * @param constant what is added to it
         */
        record OnPieceMembership(ConvertedText value, ConvertedText string, int separator,
                                 int from, int among, ExactRatio weight, ExactRatio constant,
                                 Rel rel, List<NumericTerm> terms) implements OnStrings {

            /** Whether the strings of {@code membership} are ones a row is read at. */
            static boolean readsARow(Quantity.IsAmongThePieces membership) {
                return ValueName.Stdlib.operation("String", "split").equals(membership.operation())
                        && membership.separator().isPresent()
                        && ConvertedText.of(membership.value()) != null
                        && ConvertedText.of(membership.string()) != null;
            }

            static OnPieceMembership of(Relation.Affine affine,
                                        Quantity.IsAmongThePieces membership) {
                return new OnPieceMembership(ConvertedText.of(membership.value()),
                        ConvertedText.of(membership.string()),
                        membership.separator().getAsInt(), membership.from(), membership.among(),
                        affine.form().coefs().get(membership), affine.form().constant(),
                        affine.proposition(),
                        NumericTerms.inOrder(membership.positionsItIsMadeOf()));
            }

            @Override
            public List<TermPath> positions() {
                return List.of(value.place().position(), string.place().position());
            }

            /**
             * What the relation is at {@code row}: nothing there where the row holds no string at
             * a position, and not read where a string could not be read.
             */
            @Override
            public Said at(BorderQuantity.Observation row) {
                TextAtARow looked = textAt(value.place().position(), row);
                TextAtARow parted = textAt(string.place().position(), row);
                if (!(looked instanceof TextAtARow.Written(String lookedFor))
                        || !(parted instanceof TextAtARow.Written(String whole))) {
                    return unsaid(looked, parted);
                }
                String needle = BoundUnderEvaluation.mapped(value.through(), lookedFor);
                String converted = BoundUnderEvaluation.mapped(string.through(), whole);
                if (needle == null || converted == null) {
                    return new Said.NotRead(Set.of(ReadingGap.NO_VALUE));
                }
                List<String> pieces = BoundUnderEvaluation.parted(converted, separator);
                int until = among > 0 ? Math.min(among, pieces.size()) : pieces.size();
                boolean found = from < until && pieces.subList(from, until).contains(needle);
                ExactAnswer<ExactRatio> sum =
                        found ? weight.plus(constant) : ExactAnswer.held(constant);
                return switch (sum) {
                    case ExactAnswer.Held<ExactRatio>(ExactRatio held) ->
                            new Said.Is(rel.holds(held.signum()));
                    case ExactAnswer.Unheld<ExactRatio> unheld ->
                            new Said.NotRead(Set.of(ReadingGap.of(unheld.why())));
                };
            }
        }

        /** A relation over strings a row writes, read off them as the run time reads them. */
        sealed interface OnStrings extends OneRelation {

            /** The positions whose strings a row is read at. */
            List<TermPath> positions();

            /** What the relation is at {@code row}: nothing there where the row holds no string at
             *  a position, and not read where a string could not be read. */
            Said at(BorderQuantity.Observation row);
        }

        /**
         * The one piece of a string at an index being the string at a position, as the row
         * writes them: nothing there where the row's string has no piece at the index, which is
         * neither the relation nor its denial.
         *
         * @param piece the string the piece is of, how it is parted and where the piece is
         * @param value the string it is held against
         */
        record OnTheOnePiece(PartedString piece, ConvertedText value, List<NumericTerm> terms)
                implements OnStrings {

            static OnTheOnePiece of(PieceBeingAValue one) {
                return new OnTheOnePiece(one.parted(), ConvertedText.of(one.value()), one.terms());
            }

            @Override
            public List<TermPath> positions() {
                return List.of(value.place().position(), piece.string());
            }

            @Override
            public Said at(BorderQuantity.Observation row) {
                TextAtARow looked = textAt(value.place().position(), row);
                return switch (onePieceAt(piece, row)) {
                    case TextAtARow.Unsaid pieceUnsaid -> unsaid(looked, pieceUnsaid);
                    case TextAtARow.Written(String text) -> {
                        if (!(looked instanceof TextAtARow.Written(String lookedFor))) {
                            yield unsaid(looked);
                        }
                        String needle = BoundUnderEvaluation.mapped(value.through(), lookedFor);
                        yield needle == null ? new Said.NotRead(Set.of(ReadingGap.NO_VALUE))
                                : new Said.Is(needle.equals(text));
                    }
                };
            }
        }

        /**
         * A form over positions some of which have no numbers under them, and which is not two of
         * them held against each other: no quantity reads a row at it.
         *
         * <p>Kept, and not dropped from the statement, because what it is about is still the row's:
         * every row answers it as not known, and where a value of one of its terms turns it over is
         * not known either.
         */
        record NoQuantity(LinearForm<NumericTerm> form) implements OneRelation {

            @Override
            public List<NumericTerm> terms() {
                return NumericTerms.inOrder(form.coefs().keySet());
            }

            /** What every row comes to: a sum of what has no number has none to come to. */
            Said at() {
                return new Said.NotRead(Set.of(
                        ReadingGap.of(UnheldNumber.NO_REPRESENTATION_EXISTS)));
            }
        }

        /** A form of the input's numbers against nought. */
        record OfAForm(LinearQuantity over, LinearForm<NumericTerm> form, Rel rel)
                implements OnAQuantity {

            @Override
            public ExactAnswer<Boolean> holdsAt(Map<NumericTerm, Place> values) {
                return over.signAt(values, form.constant()).map(rel::holds);
            }
        }

        /** One position against a place on the order it stands on. */
        record OnAnOrder(LinearQuantity over, NumericTerm term, Place at, Rel rel)
                implements OnAQuantity {

            @Override
            public ExactAnswer<Boolean> holdsAt(Map<NumericTerm, Place> values) {
                return ExactAnswer.held(rel.holds(values.get(term).compareTo(at)));
            }
        }

        /**
         * What one whole number of the input leaves of another divided by it, weighed and with a
         * constant added, against nought.
         *
         * <p>The two numbers are read as a form of them, each weighed by one, which is what reads a
         * row's numbers; the remainder is worked out of them the way a line on it reads a row
         * ({@link OrderedAffineBoundary#remainderByAnInputAt}).
         *
         * @param numbers  the two numbers, read at a row
         * @param weight   what the remainder is weighed by
         * @param constant what is added to it
         */
        record OnARemainderByAnInput(LinearQuantity numbers, NumericTerm dividend,
                                     NumericTerm divisor, ExactRatio weight, ExactRatio constant,
                                     Rel rel) implements OneRelation {

            @Override
            public List<NumericTerm> terms() {
                return numbers.terms();
            }

            /**
             * What the relation is at {@code row}: nothing there where the row holds no value at a
             * number, and where the divisor is nought — the run stops before it divides anything,
             * and the row is on neither side.
             */
            Said at(BorderQuantity.Observation row) {
                return switch (numbers.valuesOf(numbers.read(row))) {
                    case ValuesAtARow.Read(Map<NumericTerm, Place> values) ->
                            switch (OrderedAffineBoundary.remainderByAnInputAt(dividend, divisor,
                                    values)) {
                                case ExactAnswer.Held<Optional<ExactRatio>>(var left)
                                        when left.isEmpty() -> Said.NOTHING_THERE;
                                case ExactAnswer.Held<Optional<ExactRatio>>(var left) ->
                                        switch (weight.times(left.get())
                                                .flatMap(weighed -> weighed.plus(constant))) {
                                            case ExactAnswer.Held<ExactRatio>(ExactRatio sum) ->
                                                    new Said.Is(rel.holds(sum.signum()));
                                            case ExactAnswer.Unheld<ExactRatio> unheld ->
                                                    new Said.NotRead(Set.of(
                                                            ReadingGap.of(unheld.why())));
                                        };
                                case ExactAnswer.Unheld<Optional<ExactRatio>> unheld ->
                                        new Said.NotRead(Set.of(ReadingGap.of(unheld.why())));
                            };
                    case ValuesAtARow.CouldNotTell(var why) -> new Said.NotRead(why);
                    case ValuesAtARow.NoneHere _ -> Said.NOTHING_THERE;
                };
            }
        }

        /**
         * What a division by a written number leaves of a form of the input's numbers, weighed and
         * with a constant added, against nought.
         *
         * <p>The form is the one a line on the remainder is drawn on, so a row is read at the same
         * numbers and the remainder is worked out of them the way that line reads a row
         * ({@link OrderedAffineBoundary#remainderAt}).
         *
         * <p>With other numbers of the input in the relation, they are weighed and added to the
         * remainder, and read at the row beside the form's own.
         *
         * @param of       the form the division is of, and the number it is divided by
         * @param weight   what the remainder is weighed by
         * @param constant what is added to it
         * @param added    the other numbers of the relation, each with its weight
         * @param addedNumbers the other numbers, read at a row; null where there are none
         */
        record OnARemainderOfAForm(DividedForm of, ExactRatio weight, ExactRatio constant,
                                   LinearForm<NumericTerm> added, LinearQuantity addedNumbers,
                                   Rel rel) implements OneRelation {

            /** The form's numbers, read at a row. */
            LinearQuantity numbers() {
                return of.numbers();
            }

            @Override
            public List<NumericTerm> terms() {
                List<NumericTerm> out = new ArrayList<>(numbers().terms());
                if (addedNumbers != null) {
                    out.addAll(addedNumbers.terms());
                }
                return List.copyOf(out);
            }

            /**
             * What the relation is at {@code row}: nothing there where the row holds no value at a
             * number the form weighs, and where the form does not come to a whole number.
             */
            Said at(BorderQuantity.Observation row) {
                ValuesAtARow dividend = numbers().valuesOf(numbers().read(row));
                ValuesAtARow rest = addedNumbers == null ? null
                        : addedNumbers.valuesOf(addedNumbers.read(row));
                if (dividend instanceof ValuesAtARow.NoneHere
                        || rest instanceof ValuesAtARow.NoneHere) {
                    return Said.NOTHING_THERE;
                }
                // Whatever stopped either, since a row is not read for the stopping of any one of
                // them and a reader is told all that did.
                Set<ReadingGap> stopped = new LinkedHashSet<>();
                if (dividend instanceof ValuesAtARow.CouldNotTell(var why)) {
                    stopped.addAll(why);
                }
                if (rest instanceof ValuesAtARow.CouldNotTell(var why)) {
                    stopped.addAll(why);
                }
                if (!stopped.isEmpty()) {
                    return new Said.NotRead(stopped);
                }
                Map<NumericTerm, Place> values = new LinkedHashMap<>(
                        ((ValuesAtARow.Read) dividend).values());
                if (rest != null) {
                    values.putAll(((ValuesAtARow.Read) rest).values());
                }
                return switch (OrderedAffineBoundary.remainderAt(of.whole(), of.divisor(),
                        values)) {
                    case ExactAnswer.Held<Optional<ExactRatio>>(var left)
                            when left.isEmpty() -> Said.NOTHING_THERE;
                    case ExactAnswer.Held<Optional<ExactRatio>>(var left) ->
                            switch (weight.times(left.get())
                                    .flatMap(weighed -> weighed.plus(constant))
                                    .flatMap(weighed -> OrderedAffineBoundary.at(added, values)
                                            .flatMap(weighed::plus))) {
                                case ExactAnswer.Held<ExactRatio>(ExactRatio sum) ->
                                        new Said.Is(rel.holds(sum.signum()));
                                case ExactAnswer.Unheld<ExactRatio> unheld ->
                                        new Said.NotRead(Set.of(ReadingGap.of(unheld.why())));
                            };
                    case ExactAnswer.Unheld<Optional<ExactRatio>> unheld ->
                            new Said.NotRead(Set.of(ReadingGap.of(unheld.why())));
                };
            }
        }

        /**
         * What two whole numbers of the input come to multiplied, weighed and with a constant
         * added, against nought.
         *
         * <p>The factors are read as a form of the two, each weighed by one, which is what reads a
         * row's numbers; the product is worked out of them the way a line on it reads a row
         * ({@link OrderedAffineBoundary#productAt}).
         *
         * @param factors  the two factors, read at a row
         * @param weight   what the product is weighed by
         * @param constant what is added to it
         */
        record OnAProduct(LinearQuantity factors, ExactRatio weight, ExactRatio constant, Rel rel)
                implements OneRelation {

            @Override
            public List<NumericTerm> terms() {
                return factors.terms();
            }

            /**
             * What the relation is at {@code row}: nothing there where the row holds no value at a
             * factor, and where the product passes where the type stops — the run stops before it
             * compares anything, and the row is on neither side.
             */
            Said at(BorderQuantity.Observation row) {
                return switch (factors.valuesOf(factors.read(row))) {
                    case ValuesAtARow.Read(Map<NumericTerm, Place> values) ->
                            switch (OrderedAffineBoundary.productAt(terms(), values)) {
                                case ExactAnswer.Held<Optional<ExactRatio>>(var product)
                                        when product.isEmpty() -> Said.NOTHING_THERE;
                                case ExactAnswer.Held<Optional<ExactRatio>>(var product) ->
                                        switch (weight.times(product.get())
                                                .flatMap(weighed -> weighed.plus(constant))) {
                                            case ExactAnswer.Held<ExactRatio>(ExactRatio sum) ->
                                                    new Said.Is(rel.holds(sum.signum()));
                                            case ExactAnswer.Unheld<ExactRatio> unheld ->
                                                    new Said.NotRead(Set.of(
                                                            ReadingGap.of(unheld.why())));
                                        };
                                case ExactAnswer.Unheld<Optional<ExactRatio>> unheld ->
                                        new Said.NotRead(Set.of(ReadingGap.of(unheld.why())));
                            };
                    case ValuesAtARow.CouldNotTell(var why) -> new Said.NotRead(why);
                    case ValuesAtARow.NoneHere _ -> Said.NOTHING_THERE;
                };
            }
        }

        static OneRelation of(Relation relation, String behavior, Quantities quantities) {
            return switch (relation) {
                case Relation.Affine affine when productIn(affine) != null ->
                        ofAProduct(affine, productIn(affine), behavior, quantities);
                case Relation.Affine affine when pieceMembershipIn(affine) != null ->
                        OnPieceMembership.of(affine, pieceMembershipIn(affine));
                case Relation.Affine affine when thePieceBeingAValueIn(affine) != null ->
                        OnTheOnePiece.of(thePieceBeingAValueIn(affine));
                case Relation.Affine affine when remainderByAnInputIn(affine) != null ->
                        ofARemainderByAnInput(affine, remainderByAnInputIn(affine), behavior,
                                quantities);
                case Relation.Affine affine when remainderOfADividendIn(affine) != null ->
                        ofARemainderOfAForm(affine, remainderOfADividendIn(affine), behavior,
                                quantities);
                case Relation.Affine affine -> {
                    LinearForm<NumericTerm> form =
                            WhatTheDeclarationsLeave.ofTheInput(affine.form());
                    if (form == null) {
                        throw new IllegalStateException("a relation put to rows is over the"
                                + " input's own numbers: " + affine);
                    }
                    LinearQuantity over = Cutting.readAt(behavior, form, quantities);
                    yield over == null ? new NoQuantity(form)
                            : new OfAForm(over, form, affine.proposition());
                }
                case Relation.Ordered(DecisionAtom.OfTheInput(NumericTerm term, var _), Place at,
                                      Rel rel)
                        when term.atOnePosition() != null -> new OnAnOrder(
                                Cutting.readAt(behavior, term.atOnePosition(), quantities),
                                term, at, rel);
                case Relation.Ordered ordered -> throw new IllegalStateException("a relation put"
                        + " to rows is over the input's own numbers: " + ordered);
            };
        }

        /** A relation over {@code remainder}, read at the numbers of its form. */
        private static OneRelation ofARemainderOfAForm(Relation.Affine affine,
                Quantity.RemainderOfADividend remainder, String behavior, Quantities quantities) {
            DividedForm of = Cutting.remainderAtARow(behavior, remainder, quantities);
            LinearForm<NumericTerm> added = otherNumbersWithTheRemainder(affine.form());
            LinearQuantity addedNumbers = added.coefs().isEmpty() ? null
                    : Cutting.readAt(behavior, added, quantities);
            if (of == null || (addedNumbers == null && !added.coefs().isEmpty())) {
                Map<NumericTerm, ExactRatio> every = new LinkedHashMap<>(
                        remainder.numbersOfTheInput());
                every.putAll(added.coefs());
                return new NoQuantity(new LinearForm<>(ExactRatio.ZERO, every));
            }
            return new OnARemainderOfAForm(of, affine.form().coefs().get(remainder),
                    affine.form().constant(), added, addedNumbers, affine.proposition());
        }

        /** A relation over {@code remainder}, read at the two numbers. */
        private static OneRelation ofARemainderByAnInput(Relation.Affine affine,
                Quantity.RemainderByAnInput remainder, String behavior, Quantities quantities) {
            Map<NumericTerm, ExactRatio> each = new LinkedHashMap<>();
            remainder.operands().forEach(number -> each.put(number, ExactRatio.ONE));
            return new OnARemainderByAnInput(Cutting.readAt(behavior,
                    new LinearForm<>(ExactRatio.ZERO, each), quantities), remainder.dividend(),
                    remainder.divisor(), affine.form().coefs().get(remainder),
                    affine.form().constant(), affine.proposition());
        }

        /** A relation over {@code product}, read at the two factors. */
        private static OneRelation ofAProduct(Relation.Affine affine,
                                              Quantity.ProductOfTwo product, String behavior,
                                              Quantities quantities) {
            Map<NumericTerm, ExactRatio> each = new LinkedHashMap<>();
            product.factors().forEach(factor -> each.put(factor, ExactRatio.ONE));
            return new OnAProduct(Cutting.readAt(behavior, new LinearForm<>(ExactRatio.ZERO, each),
                    quantities), affine.form().coefs().get(product), affine.form().constant(),
                    affine.proposition());
        }
    }

    /**
     * One statement put to rows is another where both state the same and read the same quantities
     * for it: an answer holding one is compared by what it holds.
     */
    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof AStatementAtARow that
                && hashCode() == that.hashCode() && stated.equals(that.stated)
                && relations.equals(that.relations) && elements.equals(that.elements)
                && positions.equals(that.positions));
    }

    /** Worked out on the first ask: a row's memo is keyed by a reading that holds the statement,
     *  and asks it at every row. */
    @Override
    public int hashCode() {
        int known = hash;
        if (known == 0) {
            known = Objects.hash(stated, relations, elements, positions);
            hash = known;
        }
        return known;
    }
}
