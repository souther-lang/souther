package souther.compiler.jvm;

import java.util.HashMap;
import java.util.Map;
import net.unit8.notation199x.CaseConversion;

/**
 * The key two generated names are compared by where case is not to tell them apart: the rule a
 * module is held to so that what it compiles to does not depend on the disk it is written to.
 *
 * <p>A class is a file and a package is a directory wherever classes are written out, and the file
 * systems macOS and Windows give by default keep {@code Admit.class} and {@code admit.class} as one
 * file. A jar holds both, and a class loader reading from one tells them apart, so nothing fails
 * until the classes are written to such a disk; there the second written replaces the first, with
 * nothing reported.
 *
 * <p>The key is each character's simple uppercase mapping and then that one's simple lowercase
 * mapping, from the Unicode version the language fixes for case conversion (ADR-0119), so that
 * {@code σ}, {@code ς} and {@code Σ} have one key, and so do {@code ß} and {@code ẞ}. It is a rule
 * of the language's own and the table of no file system: each has its own, some fold what this does
 * not (how an accented letter is composed, for one), and which names a module may declare cannot
 * depend on the machine it is compiled on. Two names with one key are refused; two with different
 * keys are not thereby two files on every disk, and what one output directory in fact holds is
 * asked of that directory where it is written ({@link WrittenClasses}). The key is compared and
 * never written.
 */
public final class NameIgnoringCase {

    private NameIgnoringCase() {}

    /** The key {@code name} is compared by. */
    public static String keyOf(String name) {
        StringBuilder key = new StringBuilder(name.length());
        name.codePoints().forEach(c -> key.appendCodePoint(
                CaseConversion.simpleLowercase(CaseConversion.simpleUppercase(c))));
        return key.toString();
    }

    /**
     * How each name is spelled by what was held so far, and the one place the rule is asked of
     * names that have parts. A module's name and a class file's path are each a name in a name:
     * {@code shop.order} is {@code order} in {@code shop}, written out as a directory in a
     * directory, so the rule is asked of the name and of every name it is under.
     * {@code Shop.customer} is apart from {@code shop.order} only in the case of {@code Shop},
     * and a disk that takes the two for one directory holds what is under both in it.
     *
     * @param <H> what holds a name: what is named as the other of two that are apart only in case
     */
    public static final class Spellings<H> {

        private final char separator;
        private final Map<String, Held<H>> bySpelling = new HashMap<>();
        private final Map<String, String> firstOf = new HashMap<>();
        private final Map<String, String> otherOf = new HashMap<>();

        /** The first to hold a name under one spelling, and the key of that spelling. */
        private record Held<H>(H by, String key) {}

        /**
         * Spellings of names whose parts {@code separator} stands between.
         *
         * @param separator {@code .} for a module's name, {@code /} for a path
         */
        public Spellings(char separator) {
            this.separator = separator;
        }

        /**
         * A name, or a name one is under, with another spelling of it that is held.
         *
         * @param name  the name as it is spelled here
         * @param other the name as it is spelled there
         * @param by    the first to hold it so
         */
        public record Apart<H>(String name, String other, H by) {}

        /**
         * Holds {@code name} and every name it is under for {@code by}, and answers the outermost
         * of them that is held in another spelling, or null where none is.
         *
         * <p>The answer is of what is held when it is asked and not of the order it came in:
         * once two spellings of a name are held, a name under either is answered for, whichever
         * of the two was first and however many names under it were asked before. Nothing is
         * kept between two questions but what is held.
         */
        public Apart<H> hold(String name, H by) {
            Apart<H> first = null;
            for (int at = name.indexOf(separator); at >= 0;
                    at = name.indexOf(separator, at + 1)) {
                Apart<H> apart = at == 0 ? null : held(name.substring(0, at), by);
                first = first != null ? first : apart;
            }
            Apart<H> apart = held(name, by);
            return first != null ? first : apart;
        }

        /**
         * What first held {@code name} as it is spelled here, itself or as a name another is
         * under, or null where nothing does. A name held only in another spelling is another
         * name to this: that the two are apart only in case is what {@link #hold} answers.
         */
        public H holderOf(String name) {
            Held<H> held = bySpelling.get(name);
            return held == null ? null : held.by();
        }

        private Apart<H> held(String name, H by) {
            Held<H> held = bySpelling.get(name);
            if (held == null) {
                held = new Held<>(by, keyOf(name));
                bySpelling.put(name, held);
            }
            String first = firstOf.putIfAbsent(held.key(), name);
            if (first == null) {
                return null;
            }
            String other = first;
            if (first.equals(name)) {
                other = otherOf.get(held.key());
            } else {
                otherOf.putIfAbsent(held.key(), name);
            }
            return other == null ? null : new Apart<>(name, other, bySpelling.get(other).by());
        }
    }
}
