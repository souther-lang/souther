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
 */
final class KnownAlike {

    /** One this was found alike to, null where this stands for its class. */
    private KnownAlike of;

    private KnownAlike standingForItsClass() {
        KnownAlike at = this;
        while (at.of != null) {
            if (at.of.of != null) {
                at.of = at.of.of;
            }
            at = at.of;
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
     * would leave neither with one standing for it. Asking takes no turn, and reads at worst that
     * nothing is known yet.
     */
    void foundTo(KnownAlike other) {
        synchronized (KnownAlike.class) {
            KnownAlike mine = standingForItsClass();
            KnownAlike theirs = other.standingForItsClass();
            if (mine != theirs) {
                mine.of = theirs;
            }
        }
    }
}
