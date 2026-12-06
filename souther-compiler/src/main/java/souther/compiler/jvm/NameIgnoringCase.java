package souther.compiler.jvm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
        /** By the name as it is spelled: who first held it. Two spellings are two names here. */
        private final Map<String, Held<H>> bySpelling = new HashMap<>();
        /** By the name ignoring case: its spellings, in the order they were first held. */
        private final Map<String, List<String>> spellingsOf = new HashMap<>();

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
         * @param other the first held of its other spellings
         * @param by    the first to hold it so
         */
        public record Apart<H>(String name, String other, H by) {}

        /** Holds {@code name} and every name it is under for {@code by}. Nothing is answered. */
        public void hold(String name, H by) {
            for (int at = name.indexOf(separator); at >= 0;
                    at = name.indexOf(separator, at + 1)) {
                if (at > 0) {
                    held(name.substring(0, at), by);
                }
            }
            held(name, by);
        }

        private void held(String name, H by) {
            if (!bySpelling.containsKey(name)) {
                String key = keyOf(name);
                bySpelling.put(name, new Held<>(by, key));
                spellingsOf.computeIfAbsent(key, _ -> new ArrayList<>(1)).add(name);
            }
        }

        /**
         * The outermost of {@code name} and the names it is under that is held in another
         * spelling too, or null where none is. {@code name} is one that is held.
         *
         * <p>A question of the names that are held and of nothing else: not of the order they
         * were held in, and not of what was asked before. Whichever of two spellings came
         * first, a name under either is answered for.
         */
        public Apart<H> apartOf(String name) {
            for (int at = name.indexOf(separator); at >= 0;
                    at = name.indexOf(separator, at + 1)) {
                Apart<H> apart = at == 0 ? null : apartAt(name.substring(0, at));
                if (apart != null) {
                    return apart;
                }
            }
            return apartAt(name);
        }

        private Apart<H> apartAt(String name) {
            for (String other : spellingsOf.get(bySpelling.get(name).key())) {
                if (!other.equals(name)) {
                    return new Apart<>(name, other, bySpelling.get(other).by());
                }
            }
            return null;
        }

        /**
         * What first held {@code name} as it is spelled here, itself or as a name another is
         * under, or null where nothing does. Case is told apart: this is asked for a rule
         * about one name, where {@link #apartOf} is asked for the rule about two.
         */
        public H holderOf(String name) {
            Held<H> held = bySpelling.get(name);
            return held == null ? null : held.by();
        }
    }
}
