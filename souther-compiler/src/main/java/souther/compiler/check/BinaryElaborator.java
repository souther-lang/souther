package souther.compiler.check;

import souther.compiler.types.BinOp;
import souther.compiler.ast.Hir;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.DeclarationMessage;
import souther.compiler.diag.msg.TypeMessage;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Typing a binary operator, including the rules that let a single-value newtype compare with and
 * add to a bare literal of its base without losing its own identity (ADR-0047).
 */
public final class BinaryElaborator {

    private BinaryElaborator() {}

    /**
     * Reads one operand, and gives up on the definition where its type is one the compiler could not
     * work out.
     *
     * <p>An operator wants a particular shape of type — Int or Decimal to add, two lists or two
     * strings to append — and an operand the compiler could not work out has no shape. Absorbing is
     * for a comparison, which can answer "no disagreement"; there is no answer to give here, so the
     * definition is abandoned and the name that denoted nothing stands as what was wrong. Left alone,
     * the operand's type reaches the message as `?`, which names nothing the author could go looking
     * for.
     *
     * <p>{@code &&} and {@code ||} are the operators that ask something of an operand on its own,
     * and that is asked here, before the operand beside it is read: an operand is finished where it
     * stands. The rest ask about the pair and cannot answer until both have been read.
     *
     * <p>What this answers with is what the operator's rule then reads. Asking the question of a
     * reading of its own cost the expression twice its own subtree, and an operand of an operand
     * twice again, so a chain of operators nested one inside the last cost two to the power of its
     * length: twenty-six links took ten seconds and a hundred did not finish.
     */
    private static Core operand(Hir.Expr e, Hir.Binary bin, Scope env, CheckContext ctx,
                                Type expected) {
        Core read = Elaborator.elaborate(e, env, ctx, expected);
        if (read.type() instanceof Type.Erroneous) {
            throw new Unanswerable(bin.pos());
        }
        if (bin.op().joinsTwoConditions()) {
            return Elaborator.standing(e, read, Type.BOOL, ctx.kinds(), ctx.sums(),
                    "operand of logical operator");
        }
        return read;
    }

    static Core elaborateBinary(Hir.Binary bin, Scope env, CheckContext ctx, Type expected) {
        // Two lists joined are each of the type the joined one is taken as. What any other operator
        // answers states no type for what it is given.
        Type.ListOf joinedAs = bin.op() == BinOp.CONCAT && expected instanceof Type.ListOf list
                ? list : null;
        // Left to right, and the first operand that failed is the one reported: an operand that says
        // what is wrong with it has said it, and what stands beside it is not read at all where this
        // one left nothing to check against.
        Core left = operand(bin.left(), bin, env, ctx, joinedAs);
        Core right = operand(bin.right(), bin, env, ctx, joinedAs);
        return switch (bin.op()) {
            // both operands were asked for a Bool where they were read
            case AND, OR -> new Core.Binary(bin.op(), left, right, Core.BinaryReading.AS_THEY_STAND,
                    ctx.occurrenceOf(bin.origin()), Type.BOOL, bin.pos());
            case LT, LE, GT, GE -> {
                // The ordered primitives: Int numerically, String lexicographically, Decimal by
                // value, Date/DateTime in time. Unlike Elm (which orders only Int/Float/Char/String
                // because it rides JavaScript), Souther sits on the JVM where BigDecimal/LocalDate/
                // LocalDateTime are Comparable, so it orders them too. A single-value newtype over an
                // ordered type is ordered by that value; the operands stay the same newtype (nominal),
                // except that a bare literal takes the other side's newtype from context.
                Type lt = left.type();
                Type rt = right.type();
                OrderedReading ordered = orderedReading(lt, rt, bin.left(), bin.right(),
                        ctx.symbols(), ctx.declarations());
                if (ordered == null) {
                    throw CompileException.of(Diagnostic
                                    .at(bin.pos()).say(new TypeMessage.ComparisonNeedsOrderedValuesOfOneType(Type.show(lt), Type.show(rt))).build());
                }
                yield new Core.Binary(bin.op(), left, right, ordered.reading(),
                        Optional.of(ordered.basis()),
                        ctx.occurrenceOf(bin.origin()), Type.BOOL, bin.pos());
            }
            case ADD, SUB, MUL, DIV -> {
                // `+ - * /` work on two numbers of one type — Int, Decimal or Rational — and an
                // operation with a Rational on one side reads the other at its exact value, which
                // is the one way two of them meet (spec
                // §an-operator-takes-the-types-it-is-defined-for). Int aborts on overflow and `/` aborts on a
                // zero divisor; `/` answers the exact quotient over any of them and so leaves the
                // operand type (ADR-0116). Case handling for a zero divisor is
                // `Int.truncatingDivide`, `Int.truncatingRemainder` and `Decimal.divide`.
                Type lt = left.type();
                Type rt = right.type();
                // The rules live in ArithmeticCheck, which answers with the type the operator gives
                // back or with the rule that refused the operands. Nothing is decided a second time
                // here: a refusal already knows what it is, and this only points it at the source.
                ArithmeticCheck answer = ArithmeticCheck.of(bin.op(), lt, rt,
                        isLiteralExpr(bin.left()), isLiteralExpr(bin.right()), ctx.symbols());
                yield switch (answer) {
                    case ArithmeticCheck.Allowed allowed -> arithmetic(bin, left, right,
                            allowed, ctx);
                    // One type against another: the found-versus-expected block says it better
                    // than a sentence would, and requireType raises or absorbs it. Absorbed, the
                    // right side stands as the left's type, and the pair is read as it stands.
                    case ArithmeticCheck.DeferToPlainTypeCheck _ -> new Core.Binary(bin.op(), left,
                            Elaborator.standing(bin.right(), right, lt, ctx.kinds(), ctx.sums(),
                                    "operand of arithmetic"),
                            Core.BinaryReading.AS_THEY_STAND,
                            ctx.occurrenceOf(bin.origin()), lt, bin.pos());
                    case ArithmeticCheck.Refused no -> throw refused(bin, no.refusal(), lt, rt);
                };
            }
            case CONCAT -> {
                // `++` is Elm's appendable operator: two strings concatenate to a string, two lists to a list
                // (spec §an-operator-takes-the-types-it-is-defined-for). Strings are checked first, before
                // the empty-list absorption below.
                Type lraw = left.type();
                Type rraw = right.type();
                if (lraw == Type.STRING && rraw == Type.STRING) {
                    yield new Core.Binary(bin.op(), left, right, Core.BinaryReading.AS_THEY_STAND,
                            ctx.occurrenceOf(bin.origin()), Type.STRING, bin.pos());
                }
                // A bottom operand ({@code Nothing}) is a list read from an accumulator an empty
                // collection seed grows — the value at a key of a `Map.empty`-seeded fold, whose element
                // type is not fixed yet. At run time it is a list, so read it as the empty list and let
                // the other operand fix the element type, as `[] ++ xs` does.
                Type lt = BottomInfer.bottomAsEmptyList(lraw);
                Type rt = BottomInfer.bottomAsEmptyList(rraw);
                if (!(lt instanceof Type.ListOf lo) || !(rt instanceof Type.ListOf ro)) {
                    throw CompileException.of(Diagnostic
                                    .at(bin.pos(), 2)
                                    .secondary(bin.left().reportedAt(), new DeclarationMessage.ThisOperandIs(Type.show(lt, rt)))
                                    .secondary(bin.right().reportedAt(), new DeclarationMessage.ThisOperandIs(Type.show(rt, lt)))
                                    
                                    .say(new TypeMessage.JoinsTwoListsOrTwoStrings(Type.show(lt, rt), Type.show(rt, lt))).build());
                }
                OneTypeForAPosition one = OneTypeForAPosition.of(
                        joinedAs == null ? null : joinedAs.element(),
                        List.of(lo.element(), ro.element()), ctx.kinds(), ctx.sums());
                if (one.goTogether() < 2) {
                    // Both sides are written operands, one level in from what is compared: the
                    // element types have no source of their own, but the lists holding them do, so
                    // each is labelled where it is written and the message names neither.
                    throw CompileException.of(Diagnostic
                                    .at(bin.pos(), 2)
                                    .secondary(bin.left().reportedAt(), new TypeMessage.ThisListHoldsElementsOf(Type.show(lo.element(), ro.element())))
                                    .secondary(bin.right().reportedAt(), new TypeMessage.ThisListHoldsElementsOf(Type.show(ro.element(), lo.element())))
                                    .hint(new TypeMessage.MakeEveryElementTheSameType())
                                    .say(new TypeMessage.TheTwoListsHoldDifferentElements()).build());
                }
                // Each side stands as the list both of them join at.
                Type joined = Type.list(one.type());
                yield new Core.Binary(bin.op(), Core.standingAs(left, joined),
                        Core.standingAs(right, joined), Core.BinaryReading.AS_THEY_STAND,
                        ctx.occurrenceOf(bin.origin()), joined, bin.pos());
            }
            case EQ, NE -> {
                Type lt = left.type();
                Type rt = right.type();
                // `==` is value equality, and a function value has none: comparing two would fall
                // back to whether they are the same object, which is not a question the language asks
                if (!TypeOps.supportsEquality(lt)
                        || !TypeOps.supportsEquality(rt)) {
                    Type carrier = TypeOps.supportsEquality(lt) ? rt : lt;
                    throw CompileException.of(Diagnostic
                                    .at(bin.pos(), 2).say(new TypeMessage.AFunctionHasNoValueToCompare(Type.show(carrier))).build());
                }
                Core.BinaryReading reading = equalityReading(lt, rt, bin.left(), bin.right(), ctx);
                if (reading == null) {
                    throw CompileException.of(Diagnostic
                                    .at(bin.pos(), 2)
                                    .secondary(bin.left().reportedAt(), new DeclarationMessage.ThisOperandIs(Type.show(lt, rt)))
                                    .secondary(bin.right().reportedAt(), new DeclarationMessage.ThisOperandIs(Type.show(rt, lt)))

                                    .say(new TypeMessage.TheseTwoCannotBeCompared(Type.show(lt, rt), Type.show(rt, lt))).build());
                }
                yield new Core.Binary(bin.op(), left, right, reading,
                        ctx.occurrenceOf(bin.origin()), Type.BOOL, bin.pos());
            }
        };
    }

    /** A source literal (Int/Decimal/String/Bool, or a negated literal) — the only thing allowed to
     * take a newtype from the other operand. A variable of the underlying type is not (write the
     * newtype construction, e.g. {@code 金額(x)}). */
    static boolean isLiteralExpr(Hir.Expr e) {
        return e instanceof Hir.IntLit || e instanceof Hir.DecimalLit
                || e instanceof Hir.StringLit || e instanceof Hir.BoolLit
                || (e instanceof Hir.Neg n && isLiteralExpr(n.operand()));
    }

    /**
     * What {@code <}/{@code <=}/{@code >}/{@code >=} reads the operands as, or null where it may not
     * compare them.
     *
     * <p>Every way is asked of the operands <em>as written</em>. That is the rule and not an
     * implementation detail: the nominal boundary is the type, so {@code data StageA = Stage} and
     * {@code data StageB = Stage} open to one order and are still not comparable (ADR-0047). A
     * reading that reduced both sides first and then asked what orders them would admit that pair.
     * The reading comes with what orders the pair, settled in the same step that admitted it: what
     * admits a pair is that it has an order, so the answer that says it has one is the one kept.
     * The order is not the reading — {@code w <= w} reads its operands as {@code w} and is ordered
     * by the enumeration listing {@code w}.
     */
    static OrderedReading orderedReading(Type lt, Type rt, Hir.Expr le, Hir.Expr re,
                                         Symbols symbols, DeclarationAccess declarations) {
        NewtypeInners inners = declarations.inners();
        // Two of the same type, where that type has an order: 金額 <= 金額, Stage <= Stage, and
        // StageN <= StageN, whose order is the enumeration it wraps (ADR-0047 over ADR-0069).
        if (lt.equals(rt)) {
            Ordering how = Ordering.of(lt, declarations);
            return how == null ? null
                    : new OrderedReading(Core.BinaryReading.AS_THEY_STAND, basisOf(how));
        }
        // Two values of one enumeration that are not one type: a case value is a value of its sum
        // (spec §sum-data), so `stage < Won` compares in the sum both sides belong to (issue #161).
        TypeSymbol enumeration = TypeOps.comparisonEnumeration(lt, rt, declarations.kinds(),
                declarations.sums(), declarations.enumerations());
        if (enumeration != null) {
            Type sum = Type.ref(enumeration);
            return new OrderedReading(new Core.BinaryReading.In(sum), new Core.OrderingBasis(sum));
        }
        if (exactlyComparable(lt, rt)) {
            return new OrderedReading(Core.BinaryReading.EXACT_NUMBERS,
                    new Core.OrderingBasis(Type.RATIONAL));
        }
        // A newtype and a source literal of what it wraps: 金額 <= 100, but not 金額 <= n for an
        // Int variable, and not 金額 <= 数量. Ordering asks in addition that the wrapped value be
        // ordered, which the equality rule this shares does not. The pair is ordered by what both
        // sides open to, which the two sharing a base makes the one the left is ordered by.
        Ordering how = Ordering.of(lt, declarations);
        return how != null && TypeOps.base(lt, inners).equals(TypeOps.base(rt, inners))
                && literalPairsNewtype(lt, rt, le, re, symbols)
                ? new OrderedReading(openedPair(lt, rt, inners, symbols), basisOf(how))
                : null;
    }

    /**
     * What a pair is read as and what orders it, which the checker settles together and the tree
     * carries side by side.
     */
    record OrderedReading(Core.BinaryReading reading, Core.OrderingBasis basis) {}

    private static Core.OrderingBasis basisOf(Ordering how) {
        return new Core.OrderingBasis(how.basis());
    }

    /**
     * What {@code ==}/{@code /=} reads the operands as, or null where there is nothing to compare.
     *
     * <p>Two values of the same data compare by their fields (spec §equality); across different
     * types there is nothing to compare, save for the pairs below. What an operand holds may be the
     * bottom ({@code Nothing}): {@code None} and {@code []} hold nothing to say what they are of,
     * and an operand is the bottom itself where it reads an accumulator a {@code []} seed grows —
     * the {@code e} in {@code if any(e -> e == x, acc) …} over a {@code fold(…, [], xs)}
     * (ADR-0028). The operand beside it says what stands there, position by position, and the pair
     * is read in the type the two settle ({@link BottomInfer#sameButForBottoms}). What both state
     * has to be one type, so {@code [] == 5} and {@code ["a"] == xs} over a {@code List<Int>} stay
     * refused.
     *
     * <p>A sum may also be compared with one of its cases ({@code 役職 == 一般社員}): a case value is
     * a value of its sum (spec §sum-data), so this is a sum-vs-sum comparison by case (spec
     * §equality). The relation is asked of the top-level case sets directly, not through
     * {@code assignable} — that recurses into collections (covariance), which would wrongly let
     * {@code List<一般社員> == List<役職>} compare. Unrelated types ({@code 金額 == 数量}) have
     * disjoint case sets and still fail.
     */
    private static Core.BinaryReading equalityReading(Type lt, Type rt, Hir.Expr le, Hir.Expr re,
                                                      CheckContext ctx) {
        if (lt.equals(rt)) {
            return Core.BinaryReading.AS_THEY_STAND;
        }
        if (exactlyComparable(lt, rt)) {
            return Core.BinaryReading.EXACT_NUMBERS;
        }
        if (eqCoercible(lt, rt, le, re, ctx.inners(), ctx.symbols())) {
            return openedPair(lt, rt, ctx.inners(), ctx.symbols());
        }
        List<TypeSymbol> lCases = AtomSpace.subjectAtoms(lt, ctx.kinds(), ctx.sums());
        List<TypeSymbol> rCases = AtomSpace.subjectAtoms(rt, ctx.kinds(), ctx.sums());
        if (!lCases.isEmpty() && !rCases.isEmpty() && oneHoldsTheOther(lCases, rCases)) {
            // Read in the cases both sides range over, and not in either side's name: two sums
            // listing one set of cases are both that set, and a sum and the union of its cases are
            // one set spelled twice. Taken from a side, the reading would turn on which side was
            // written first and on how the set was spelled.
            Set<TypeSymbol> cases = new LinkedHashSet<>(lCases);
            cases.addAll(rCases);
            return new Core.BinaryReading.In(Type.union(cases));
        }
        Type settled = BottomInfer.sameButForBottoms(lt, rt);
        return settled == null ? null : new Core.BinaryReading.In(settled);
    }

    /**
     * Whether every case of one side is a case of the other.
     *
     * <p>Each side lists a case once, so only the side with more cases can hold the other, and the
     * two are one set where they hold the same number. That side is read into a set once, so a case
     * of the other is found in one step and not by reading along every case of two large sums.
     */
    private static boolean oneHoldsTheOther(List<TypeSymbol> left, List<TypeSymbol> right) {
        List<TypeSymbol> wider = left.size() >= right.size() ? left : right;
        List<TypeSymbol> narrower = wider == left ? right : left;
        return new HashSet<>(wider).containsAll(narrower);
    }

    /**
     * A newtype-and-literal pair, read as what the newtype wraps under every name it wears: the
     * newtype's side is opened to that, and the literal already is it.
     */
    private static Core.BinaryReading.Opened openedPair(Type lt, Type rt, NewtypeInners inners,
                                                        Symbols symbols) {
        Type newtype = TypeOps.isSingleValueNewtype(lt, symbols) ? lt : rt;
        return new Core.BinaryReading.Opened(newtype, TypeOps.base(newtype, inners));
    }

    /**
     * Whether the two are compared by exact mathematical value, which one operand already being a
     * Rational makes them (ADR-0116).
     *
     * <p>Asked of the pair and of nothing else. It is not a conversion relation: an {@code Int} still
     * does not satisfy a Rational position, and neither operand opens a nominal type — {@code yen <
     * 1 / 2} stays refused, the quantisation of a domain value being the domain's to write. And
     * {@code 1 < 1m} is untouched, neither side of it being exact.
     *
     * <p>One rule for the order and for the equality, so {@code <} and {@code ==} cannot come to
     * answer the question differently (ADR-0066).
     */
    static boolean exactlyComparable(Type lt, Type rt) {
        return (lt == Type.RATIONAL || rt == Type.RATIONAL)
                && exactlyReadable(lt) && exactlyReadable(rt);
    }

    /** Whether a value of this type has an exact mathematical value an exact operator reads it at. */
    static boolean exactlyReadable(Type t) {
        return t == Type.RATIONAL || t == Type.INT || t == Type.DECIMAL;
    }

    /** Whether {@code ==}/{@code /=} may pair a newtype with a bare literal of its base type (the
     * same-type and bottom cases are handled by the caller). */
    static boolean eqCoercible(Type lt, Type rt, Hir.Expr le, Hir.Expr re,
                                       NewtypeInners inners, Symbols symbols) {
        return TypeOps.base(lt, inners).equals(TypeOps.base(rt, inners))
                && literalPairsNewtype(lt, rt, le, re, symbols);
    }

    /** The refusal, pointed at the source: at the operand it is about, or — where the rule is about
     * the pair — at the operator with each operand named beside it, as a comparison of two
     * unrelated types is. */
    private static CompileException refused(Hir.Binary bin, ArithmeticCheck.Refusal refusal,
                                            Type lt, Type rt) {
        Diagnostic.Builder d = refusal.saying();
        if (refusal.side() == ArithmeticCheck.Side.BOTH) {
            d = d.at(bin.pos())
                    .secondary(bin.left().reportedAt(), new DeclarationMessage.ThisOperandIs(Type.show(lt, rt)))
                    .secondary(bin.right().reportedAt(), new DeclarationMessage.ThisOperandIs(Type.show(rt, lt)));
        } else {
            Hir.Expr faulted = refusal.side() == ArithmeticCheck.Side.LEFT ? bin.left() : bin.right();
            d = d.at(faulted.reportedAt());
        }
        return CompileException.of(d.build());
    }

    /**
     * What {@code op} asks of one operand, given that the operand beside it is {@code other}.
     * {@code onTheRight} says which side the asked-about operand stands on, because the rule is not
     * symmetric.
     *
     * <p>The question a reader of an operand asks — what does standing here make me? — is the same
     * question {@link #elaborateBinary} asks, so it is put to the same rules rather than answered
     * again beside them: each type an operand could be is offered to {@link ArithmeticCheck}, and
     * the one the operator accepts is the answer. Where it accepts neither, nothing follows and the
     * answer is null.
     */
    static Type operandBeside(BinOp op, Type other, boolean onTheRight, Symbols symbols) {
        if (op.joinsTwoConditions()) {
            return Type.BOOL;
        }
        if (other == null) {
            return null;
        }
        Type base = TypeOps.directNumericNewtypeBase(other, symbols);
        if (base == null || !(op == BinOp.MUL || op == BinOp.DIV)) {
            return other;
        }
        for (Type candidate : List.of(other, base)) {
            Type lt = onTheRight ? other : candidate;
            Type rt = onTheRight ? candidate : other;
            if (ArithmeticCheck.of(op, lt, rt, false, false, symbols) instanceof ArithmeticCheck.Allowed) {
                return candidate;
            }
        }
        return null;
    }

    /** One side is a single-value newtype and the other is a bare literal (not itself a newtype). */
    static boolean literalPairsNewtype(Type lt, Type rt, Hir.Expr le, Hir.Expr re,
                                               Symbols symbols) {
        return (TypeOps.isSingleValueNewtype(lt, symbols) && !TypeOps.isSingleValueNewtype(rt, symbols) && isLiteralExpr(re))
                || (TypeOps.isSingleValueNewtype(rt, symbols) && !TypeOps.isSingleValueNewtype(lt, symbols) && isLiteralExpr(le));
    }

    /**
     * The arithmetic, as the value it answers with. Where the operator answers a newtype, that value
     * is built here: each operand is opened to the number it wraps, the operator works on those, and
     * the result is constructed again (spec §newtype-arithmetic). Written as the construction it is,
     * so the invariant is owed where every other invariant is owed, and no reader has to recognise an
     * expression as a construction to find it.
     */
    private static Core arithmetic(Hir.Binary bin, Core left, Core right,
                                   ArithmeticCheck.Allowed allowed, CheckContext ctx) {
        Type result = allowed.resultType();
        Core.BinaryReading reading = allowed.reading();
        Type base = TypeOps.directNumericNewtypeBase(result, ctx.symbols());
        // Where the operator answers an exact value, the newtype's name is what cancelled: one
        // quantity over another of the same kind is a number and not a quantity (ADR-0116), so the
        // operands are opened and nothing is constructed again. Opened here for the reason every
        // other newtype arithmetic is: what the tree carries is the arithmetic over the numbers, and
        // no reader below has to recognise a wrapper to find them.
        if (result == Type.RATIONAL) {
            return new Core.Binary(bin.op(), opened(left, ctx), opened(right, ctx), reading,
                    ctx.occurrenceOf(bin.origin()), result, bin.pos());
        }
        // A newtype is a declaration a module wrote, which is what having a base says of it; the
        // pattern is what used to be an unchecked cast below.
        if (base == null || !(result instanceof Type.Ref(TypeSymbol.AtModule wrapper))) {
            return new Core.Binary(bin.op(), left, right, reading, ctx.occurrenceOf(bin.origin()),
                    result, bin.pos());
        }
        Core computed = new Core.Binary(bin.op(), opened(left, ctx), opened(right, ctx), reading,
                ctx.occurrenceOf(bin.origin()),
                base, bin.pos());
        return new Core.Construct(wrapper,
                List.of(new Core.FieldValue(WRAPPED, computed, bin.pos())), result, ctx.lineage(),
                bin.pos());
    }

    /** The number an operand carries: a newtype is opened to what it wraps, and anything else is
     * already the number. Arithmetic admits one layer of newtype ({@link
     * TypeOps#directNumericNewtypeBase}), so one read reaches it. */
    private static Core opened(Core operand, CheckContext ctx) {
        Type base = TypeOps.directNumericNewtypeBase(operand.type(), ctx.symbols());
        return base == null ? operand
                : new Core.FieldAccess(operand, WRAPPED, base, operand.pos());
    }

    /** What a newtype calls the value it wraps (spec §newtype) — the name {@link TypeOps#wrapped}
     * reads it by, said here so both reach the same field. */
    private static final String WRAPPED = "value";
}
