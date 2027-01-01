package souther.compiler.inputs;

/**
 * Which values of one kind were found alike so far, each value holding one of these.
 *
 * <p>For values that hold one another, where a value reached along two ways is one value. Compared
 * part by part, two copies of such a value compare what is shared once for each way there is to it,
 * which doubles at each value that holds the one before it twice. What was found alike stays so —
 * nothing in these values changes — so a pair found alike once is not gone into again, along any
 * way, and a comparison that comes to an answer goes into no more pairs than there are values.
 *
 * <p>By classes and not by pairs: alike is an equivalence, so two values each found alike to a third
 * are alike without having met. A relation that is none is not to be kept here.
 *
 * <p>Asking changes nothing. What one of these stands under is said once, when two classes become
 * one, and never again, so whoever asks beside another asking or finding reads at worst that nothing
 * is known yet. The class standing lower goes under the other, which keeps the way up as short as
 * the number of times a class can double.
 */
final class KnownAlike {

    /** One this was found alike to, null as long as this stands for its class. */
    private volatile KnownAlike of;
    /** How long the longest way up to this is. Read and written only as two classes become one. */
    private int height;

    private KnownAlike standingForItsClass() {
        KnownAlike at = this;
        for (KnownAlike above = at.of; above != null; above = at.of) {
            at = above;
        }
        return at;
    }

    /** Whether the value holding this and the one holding {@code other} are known alike. */
    boolean to(KnownAlike other) {
        return standingForItsClass() == other.standingForItsClass();
    }

    /**
     * The value holding this and the one holding {@code other} were found alike.
     *
     * <p>One at a time over every class there is: two threads putting two classes under each other
     * would leave neither with one standing for it.
     */
    void foundTo(KnownAlike other) {
        synchronized (KnownAlike.class) {
            KnownAlike mine = standingForItsClass();
            KnownAlike theirs = other.standingForItsClass();
            if (mine == theirs) {
                return;
            }
            KnownAlike lower = mine.height < theirs.height ? mine : theirs;
            KnownAlike upper = lower == mine ? theirs : mine;
            upper.height = Math.max(upper.height, lower.height + 1);
            lower.of = upper;
        }
    }
}
