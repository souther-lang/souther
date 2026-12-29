package souther.compiler.types;

/**
 * How a decoder says that the entries it read do not make a {@code Map}, said once for every place
 * that builds one, as {@link TextRule} says it of text.
 *
 * <p>Two keys are one key once decoded, or there are more keys than a {@code Map} holds. At a
 * boundary the map being filled says which ({@code Maps.admission}). A map a fixture writes is as
 * long as its source, so only the first is asked of it.
 */
public final class MapRule {

    private MapRule() {}

    /** The code and the wording of a key that is one already read, reported at that key. */
    public static final String DUPLICATE_KEY = "duplicate_key";
    public static final String DUPLICATE_KEY_MESSAGE = "two keys are the same key once decoded";

    /** The code of entries with no place, reported at the map: the one text with no place is
     *  refused with, for the same reason. What arrived is an object, and it does not denote a
     *  {@code Map}. */
    public static final String REFUSED = TextRule.REFUSED;

    public static final String NO_PLACE = "has more keys than a Map holds";
}
