package souther.runtime;

/**
 * What putting an entry from outside into a map being filled came to ({@link Maps#admission}).
 *
 * <p>Two refusals and not one, and neither is thrown, as with text ({@link TextAdmission}): the map
 * knows that it holds the key or that it is full, and what a door makes of that is the door's. A
 * decoder reports a failure at a path, and a crossing from a host ends the call.
 */
public enum EntryAdmission {

    /** The entry is in the map. */
    ADMITTED,

    /** The map holds a key the language calls the same, and keeps what it held at it. */
    SAME_KEY,

    /** The key is a new one, and the map holds as many as a {@code Map} does (spec
     *  §what-a-collection-holds). */
    NO_PLACE
}
