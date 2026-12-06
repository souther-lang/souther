package souther.compiler.io;

import java.util.Set;
import net.unit8.notation199x.CaseConversion;

/**
 * Which names a file or a directory may be given wherever what is written is read: an entry of its
 * own in a directory, which Windows keeps a file of as it is spelt.
 *
 * <p>Not taken are the empty name, {@code .} and {@code ..}, which name the directory or the one
 * above it; one Windows may have given another file as its short name, a {@code ~} and digits
 * ending what comes before the first dot ({@code ORDERS~1.CLASS}); a device's name before the
 * first dot, spaces before the dot taken off, in any case ({@code CON}, {@code nul .class},
 * {@code CONIN$}, a port with its number in superscript); one holding a character Windows
 * reserves; and one ending in a dot or a space, which Windows takes off and so names another.
 *
 * <p>The rule is the one Microsoft's "Naming Files, Paths, and Namespaces" states, as CPython's
 * {@code ntpath} states it from that page, and the tests hold it to what CPython answers. It is
 * asked of a name here whatever disk this runs on, so a directory written on one machine is one
 * another can hold.
 */
public final class NameOnEveryDisk {

    private static final Set<String> DEVICES = Set.of("CON", "PRN", "AUX", "NUL", "CONIN$",
            "CONOUT$", "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "COM¹", "COM²", "COM³", "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6",
            "LPT7", "LPT8", "LPT9", "LPT¹", "LPT²", "LPT³");

    /** What Windows takes in no name of a file, beside the control characters. */
    private static final String RESERVED = "\"*/:<>?\\|";

    private NameOnEveryDisk() {}

    /** Whether {@code name} may be given to a file or a directory. */
    public static boolean takes(String name) {
        return !name.isEmpty() && !name.equals(".") && !name.equals("..") && !mayBeAShortName(name)
                && !namesNoWindowsFile(name);
    }

    /** Whether every part of {@code path}, a path of names apart by {@code /}, may be given. */
    public static boolean takesEachPartOf(String path) {
        for (String part : path.split("/", -1)) {
            if (!takes(part)) {
                return false;
            }
        }
        return true;
    }

    private static boolean mayBeAShortName(String name) {
        int dot = name.indexOf('.');
        String stem = dot < 0 ? name : name.substring(0, dot);
        int tilde = stem.lastIndexOf('~');
        return tilde >= 0 && tilde < stem.length() - 1
                && stem.substring(tilde + 1).chars().allMatch(it -> it >= '0' && it <= '9');
    }

    private static boolean namesNoWindowsFile(String name) {
        if (name.endsWith(".") || name.endsWith(" ")) {
            return !name.equals(".") && !name.equals("..");
        }
        if (name.chars().anyMatch(it -> it < 0x20 || RESERVED.indexOf(it) >= 0)) {
            return true;
        }
        int end = name.indexOf('.') < 0 ? name.length() : name.indexOf('.');
        while (end > 0 && name.charAt(end - 1) == ' ') {
            end--;
        }
        StringBuilder upper = new StringBuilder(end);
        name.substring(0, end).codePoints()
                .forEach(c -> upper.appendCodePoint(CaseConversion.simpleUppercase(c)));
        return DEVICES.contains(upper.toString());
    }
}
