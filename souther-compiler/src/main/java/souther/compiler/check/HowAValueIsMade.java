package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.types.BinOp;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.util.List;
import java.util.Optional;

/**
 * What an expression works its value out by, apart from the values it is worked out of.
 *
 * <p>Two expressions made the same way of the same values are one value, wherever each is written.
 * So everything the answer turns on that is no value it is made of is said here: what an empty list
 * is a list of, which enumeration's order a comparison is on, which fields a construction gives.
 * What is left out is told apart by nothing a reader of a value may ask after.
 *
 * <p>The one account of it. Who names a value a rule is about ({@link Terms}) and who tells which
 * choices are decided together each have names of their own to read the parts through, and neither
 * says for itself what makes two values two.
 */
public sealed interface HowAValueIsMade {

    /** A value written out: a number, a text or a truth. */
    record Written(Object value) implements HowAValueIsMade {}

    record ADate(Type.Prim kind, String text) implements HowAValueIsMade {}

    record AUnit(TypeSymbol data) implements HowAValueIsMade {}

    /** A list of no elements, at its type: what the library works out over none of them, a sum or
     *  a product, is a number of the element type, and two of them are two values. */
    record AnEmptyList(Type type) implements HowAValueIsMade {}

    record NoValue(Type type) implements HowAValueIsMade {}

    record Negated() implements HowAValueIsMade {}

    record AList() implements HowAValueIsMade {}

    record ATuple() implements HowAValueIsMade {}

    record PartOfATuple(int index) implements HowAValueIsMade {}

    record AnOptionHolding() implements HowAValueIsMade {}

    record Built(TypeSymbol type, List<String> fields) implements HowAValueIsMade {

        public Built {
            fields = List.copyOf(fields);
        }
    }

    record AField(String name) implements HowAValueIsMade {}

    /**
     * Two values compared.
     *
     * @param claim  what the comparison states, whichever way round it is written
     * @param order  the enumeration whose order it is on, or null
     * @param opened what a newtype beside what it wraps is opened to, or null where both sides are
     *               of one type
     */
    record Compared(ComparisonClaim claim, TypeSymbol order, Core.BinaryReading opened)
            implements HowAValueIsMade {}

    record Operated(BinOp op) implements HowAValueIsMade {}

    /** Two lists or two texts put end to end, which {@code operation} is as well. */
    record Joined(ValueName operation) implements HowAValueIsMade {}

    /** An operation applied; {@code order} is the enumeration it orders a list by, or null. */
    record Called(ValueName operation, TypeSymbol order) implements HowAValueIsMade {}

    /** An expression as what it works out of which. */
    record Of(HowAValueIsMade how, List<Core> parts) {

        public Of {
            parts = List.copyOf(parts);
        }
    }

    /**
     * {@code standing} as what it works out of which values; null where it is none of these: a
     * name, a choice, what runs under names of its own, and a call that may answer otherwise when
     * it is asked again.
     */
    static Of of(Core standing) {
        // A call standing for an operator is the operator, however the source wrote it.
        return switch (Terms.asOperator(standing)) {
            case Core.Int written -> written(written.value());
            case Core.Decimal written -> written(written.value());
            case Core.Str written -> written(written.value());
            case Core.Bool written -> written(written.value());
            case Core.Temporal written ->
                    new Of(new ADate(written.kind(), written.text()), List.of());
            case Core.UnitValue unit -> new Of(new AUnit(unit.data()), List.of());
            case Core.Neg neg -> new Of(new Negated(), List.of(neg.operand()));
            // Asked of what it stands as: a list written with no elements has none to say its type.
            case Core.ListLit list when list.elements().isEmpty() ->
                    new Of(new AnEmptyList(standing.type()), List.of());
            case Core.ListLit list -> new Of(new AList(), list.elements());
            case Core.Tuple tuple -> new Of(new ATuple(), tuple.elements());
            case Core.TupleGet get -> new Of(new PartOfATuple(get.index()), List.of(get.tuple()));
            case Core.OptionSome some -> new Of(new AnOptionHolding(), List.of(some.value()));
            case Core.OptionNone none -> new Of(new NoValue(none.type()), List.of());
            case Core.FieldAccess access ->
                    new Of(new AField(access.field()), List.of(access.target()));
            case Core.FieldProjection run -> of(run.lastAccess());
            case Core.Construct built -> new Of(new Built(built.typeName(),
                    built.values().stream().map(Core.FieldValue::field).toList()),
                    built.values().stream().map(Core.FieldValue::value).toList());
            case Core.Binary binary -> new Of(operatorOf(binary),
                    List.of(binary.left(), binary.right()));
            case Core.PreservedCall call -> {
                AnOperationApplied agreed = AnOperationApplied.asTheOperationItAgreesWith(call);
                yield agreed != null ? new Of(new Called(agreed.operation(), null), agreed.args())
                        : new Of(new Called(call.operation(), orderOf(call.settled())),
                                call.args());
            }
            case Core.Call call when call.fn() instanceof Core.Reached reached
                    && reached.denotes().answersAlikeWhereverAsked() ->
                    new Of(new Called(reached.denotes(), call.settlement()
                            instanceof Core.CallSettlement.AtKernel(var _, Core.KernelFact fact)
                            ? orderOf(fact) : null), call.args());
            case Core.Call _, Core.Read _, Core.MaterialisedValue _, Core.Widen _,
                 Core.If _, Core.Match _, Core.IfConstructed _, Core.LetIn _,
                 Core.Block _, Core.Apply _, Core.Unreachable _ -> null;
        };
    }

    private static Of written(Object value) {
        return new Of(new Written(value), List.of());
    }

    private static HowAValueIsMade operatorOf(Core.Binary binary) {
        Optional<Comparison> comparison = Comparison.of(binary);
        if (comparison.isEmpty()) {
            return (binary.op() == BinOp.CONCAT
                    && AnOperationApplied.of(binary) instanceof AnOperationApplied joined)
                    ? new Joined(joined.operation()) : new Operated(binary.op());
        }
        return new Compared(comparison.get().claim(), Ordering.enumerationOf(binary.ordering()),
                binary.reading() instanceof Core.BinaryReading.AsTheyStand ? null
                        : binary.reading());
    }

    private static TypeSymbol orderOf(Core.KernelFact settled) {
        return settled instanceof Core.KernelFact.OrderingSubject ordered
                ? Ordering.enumerationOf(ordered.ordering()) : null;
    }
}
