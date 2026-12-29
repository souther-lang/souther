package souther.compiler.observe;

import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.UnionMember;

import java.util.List;

/**
 * What a declaration says stands at one place inside a value.
 *
 * <p>The whole of what comparing two values needs of the declarations. A comparison reads a value
 * against another and descends where both have parts, and the one thing it cannot read off either
 * of them is what the enclosing type declares a field to be — which is what says whether a sequence
 * there is ordered, and what a value at that place is a value of.
 *
 * <p>One reading and not one per reader. What a field holds is {@link FieldTypes}' answer, and this
 * is that answer as a place: whoever holds the declarations answers the question once, and this
 * compile and a snapshot of it read the same answer through the same step. Written the other way —
 * each side turning its own declarations into places — the two would agree only for as long as
 * neither walk forgot a rule, and the day one did, a row would hold where it was compiled and fail
 * where it was published.
 */
public final class ValueTypes {

    private final FieldTypes fields;
    private final LeafCases cases;

    private ValueTypes(FieldTypes fields, LeafCases cases) {
        if (fields == null || cases == null) {
            throw new IllegalArgumentException(
                    "a place inside a value is read from what a declaration says its fields hold,"
                            + " and from which cases a name holds");
        }
        this.fields = fields;
        this.cases = cases;
    }

    /** The places {@code fields} describes, a name there holding what {@code cases} answers. */
    public static ValueTypes over(FieldTypes fields, LeafCases cases) {
        return new ValueTypes(fields, cases);
    }

    /**
     * Whether one value could stand at both places, as far as their types say.
     *
     * <p>For a value that says nothing of its own type: an optional holding nothing, a collection
     * with nothing in it. Every other value is of its type whatever place it stands at, and is
     * compared as that.
     *
     * <p>Read by position. Two collections are of one type where what they hold is, and two names
     * where some case is under both, which is what makes a list of a case a list of its sum. A
     * place nothing reads, and a type that states nothing, rule nothing out.
     */
    boolean shareAValue(Position one, Position other) {
        return !(one instanceof Position.At(Type left))
                || !(other instanceof Position.At(Type right))
                || shareAValue(left, right);
    }

    private boolean shareAValue(Type one, Type other) {
        if (one.equals(other) || statesNothing(one) || statesNothing(other)) {
            return true;
        }
        if (one instanceof Type.Compound) {
            return Type.everyPaired(one, other, this::shareAValue);
        }
        List<TypeSymbol> left = casesOf(one);
        return casesOf(other).stream().anyMatch(left::contains);
    }

    private static boolean statesNothing(Type type) {
        return type instanceof Type.Nothing || type instanceof Type.Never
                || type instanceof Type.Erroneous || type instanceof Type.Open;
    }

    private List<TypeSymbol> casesOf(Type type) {
        if (type instanceof Type.Union(var members)) {
            return members.stream().flatMap(each -> cases.of(each).stream()).toList();
        }
        return UnionMember.of(type) instanceof UnionMember.Named(TypeSymbol name)
                ? cases.of(name) : List.of();
    }

    /**
     * Where {@code owner} declares {@code field} to be read, or {@link Position#UNREAD} where it
     * declares no such field.
     *
     * <p>A newtype's single {@code value} is answered the same way, since that is the field it is
     * written with.
     */
    public Position field(TypeSymbol owner, String field) {
        Type declared = fields.of(owner).get(field);
        return declared == null ? Position.UNREAD : Position.at(declared);
    }
}
