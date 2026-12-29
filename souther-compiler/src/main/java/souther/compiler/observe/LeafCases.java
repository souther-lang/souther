package souther.compiler.observe;

import souther.compiler.types.TypeSymbol;

import java.util.List;

/**
 * Which cases a value under a name can be of.
 *
 * <p>Asked where two types are held against each other with no value between them to say which case
 * it is: a name may be a sum's, and whether a value could be under both of two names is whether the
 * two hold a case in common. As with {@link FieldTypes}, whoever holds the declarations answers.
 */
@FunctionalInterface
public interface LeafCases {

    /** The cases {@code name} holds that are not themselves sums, and {@code name} alone where it is
     *  no sum. */
    List<TypeSymbol> of(TypeSymbol name);
}
