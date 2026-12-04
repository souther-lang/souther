package souther.compiler.jvm;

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
}
