package souther.compiler.check;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What a reading wrote over, so that a reading that comes to nothing can be taken back whole.
 *
 * <p>A part of a body is read to see whether it reads, and read again where what it was read at
 * turns out to be less than it is given. Neither the reading that failed nor the one that was at less
 * says anything of the program, so whoever holds what such a reading writes makes each write here,
 * and whoever drops the reading puts them back. What that costs is the writes the dropped reading
 * made, and not how much is held.
 */
final class WrittenOver {

    /** How to put back each thing written over, the latest last. */
    private final Deque<Runnable> before = new ArrayDeque<>();

    /** Has {@code in} hold {@code now} at {@code key}, or nothing there where that is null. A value
     *  held is replaced and never changed. */
    <K, V> void write(Map<K, V> in, K key, V now) {
        V held = now == null ? in.remove(key) : in.put(key, now);
        before.addLast(() -> {
            if (held == null) {
                in.remove(key);
            } else {
                in.put(key, held);
            }
        });
    }

    /** Says that {@code putBack} undoes what was just written elsewhere than in a map. */
    void wrote(Runnable putBack) {
        before.addLast(putBack);
    }

    /** What puts everything back as it is now. */
    Runnable mark() {
        int now = before.size();
        return () -> {
            while (before.size() > now) {
                before.removeLast().run();
            }
        };
    }

    /**
     * What {@code reading} answers, all it wrote being put back by {@code takenBack} whether it
     * answers or is refused.
     *
     * <p>Not where it is abandoned for an application in it to be read first. That one is read as it
     * was come to, which is with what was written here, and whoever reads it puts all of it back.
     */
    static <T> T tried(Runnable takenBack, Supplier<T> reading) {
        T answered;
        try {
            answered = reading.get();
        } catch (ReadBeforeWhatItStandsIn abandoned) {
            throw abandoned;
        } catch (RuntimeException refused) {
            takenBack.run();
            throw refused;
        }
        takenBack.run();
        return answered;
    }

    /** Leaves what was written so far as it is for good. */
    void keep() {
        before.clear();
    }
}
