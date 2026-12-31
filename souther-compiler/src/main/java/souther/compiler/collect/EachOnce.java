package souther.compiler.collect;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Objects in the order they are first put in, each once, by which object it is.
 *
 * <p>What a reading leaves behind is taken by every reader the reading is handed to, and kept again
 * in what that reader leaves. Kept in a list, it stands there once for every way down to the reading
 * it came from, which a chain of names each using the one before it twice makes two to the depth of.
 * It is one object to whoever reads it, and is held here once however many ways it comes.
 *
 * <p>Two objects that are equal and made apart are two here, since each may have been left by
 * something else.
 *
 * <p>Not thread-safe.
 */
public final class EachOnce<T> extends AbstractSet<T> {

    private final Set<T> held = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<T> inOrder = new ArrayList<>();

    /** {@code met} with each object of it once, in the order they were met. */
    public static <T> List<T> of(Collection<? extends T> met) {
        EachOnce<T> once = new EachOnce<>();
        once.addAll(met);
        return once.inOrder();
    }

    /** What is held now, in the order it was met. */
    public List<T> inOrder() {
        return List.copyOf(inOrder);
    }

    @Override
    public boolean add(T each) {
        return held.add(each) && inOrder.add(each);
    }

    @Override
    public boolean contains(Object each) {
        return held.contains(each);
    }

    @Override
    public void clear() {
        held.clear();
        inOrder.clear();
    }

    /** Each in order; none is taken out through it. */
    @Override
    public Iterator<T> iterator() {
        return Collections.unmodifiableList(inOrder).iterator();
    }

    @Override
    public int size() {
        return inOrder.size();
    }
}
