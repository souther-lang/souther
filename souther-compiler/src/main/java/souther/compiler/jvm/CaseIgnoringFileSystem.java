package souther.compiler.jvm;

import net.unit8.notation199x.CaseConversion;

/**
 * What a file system that ignores case holds a name as: two names with one answer here are one file
 * or one directory there.
 *
 * <p>A class is a file and a package is a directory wherever classes are written out — an output
 * directory, or a jar unpacked onto a disk — and the file systems macOS and Windows give by default
 * keep {@code Admit.class} and {@code admit.class} as one file. A jar holds both, and a class loader
 * reading from one tells them apart, so nothing fails until the classes are written to such a disk;
 * there the second written replaces the first, with nothing reported.
 *
 * <p>The answer is each character's simple uppercase mapping and then that one's simple lowercase
 * mapping, from the Unicode version the language fixes for case conversion (ADR-0119), so that
 * {@code σ}, {@code ς} and {@code Σ} have one answer, and so do {@code ß} and {@code ẞ}. No file
 * system is asked: each has a table of its own, and which names a module may declare cannot depend
 * on the machine it is compiled on. The answer is a key to compare by and never a name to write.
 */
public final class CaseIgnoringFileSystem {

    private CaseIgnoringFileSystem() {}

    /** The key {@code name} is compared by: two names with one key are one file or directory. */
    public static String keyOf(String name) {
        StringBuilder key = new StringBuilder(name.length());
        name.codePoints().forEach(c -> key.appendCodePoint(
                CaseConversion.simpleLowercase(CaseConversion.simpleUppercase(c))));
        return key.toString();
    }
}
