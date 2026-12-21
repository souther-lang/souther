package souther.lsp.protocol;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;

/**
 * The URI a file is one document under, whoever wrote it: the files this server reads from disk and
 * the URIs a client sends are both put through here, so the two meet as one key.
 *
 * <p>{@link Path#toUri} is where it starts, and it is not enough on its own. It writes a path as
 * the path is spelt, and a client spells the same file another way: vscode-uri writes
 * {@code ws%402} for {@code ws@2} and {@code c%3A} for {@code C:}. Reading a URI back into a path
 * and writing it again settles the escapes. A drive's letter it keeps in whichever case the path
 * had, and Windows takes {@code C:} and {@code c:} for one drive, so the letter is written in one
 * case here: lower, as vscode-uri writes it. Nothing else in the path is folded, since a directory
 * may tell case apart.
 */
public final class DocumentUri {

    private static final String FILE_URI_OF_A_DRIVE = "file:///";

    private DocumentUri() {
    }

    /** The URI of the document {@code path} is. */
    public static String of(Path path) {
        Path root = path.toAbsolutePath().getRoot();
        return written(path.toUri().toString(), root == null ? "" : root.toString());
    }

    /**
     * The URI of a document from {@code uri}, the one {@link Path#toUri} writes of its path, and
     * {@code root}, the path's root as the path writes it. Apart from the path, so that a drive
     * is answered for on a machine that has none.
     */
    static String written(String uri, String root) {
        int letter = FILE_URI_OF_A_DRIVE.length();
        if (isADrive(root) && uri.startsWith(FILE_URI_OF_A_DRIVE)
                && uri.length() > letter + 1 && uri.charAt(letter + 1) == ':') {
            return uri.substring(0, letter) + Character.toLowerCase(uri.charAt(letter))
                    + uri.substring(letter + 1);
        }
        return uri;
    }

    /**
     * {@code uri} as {@link #of} writes the file it names; a URI of anything but a file, or one
     * that names no path here, as it was written. Asked twice it answers what it answered once.
     */
    public static String canonical(String uri) {
        try {
            URI parsed = new URI(uri);
            return "file".equals(parsed.getScheme()) ? of(Path.of(parsed)) : uri;
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException notAPath) {
            return uri;
        }
    }

    /** Whether a root, as a path writes it, is a drive's: {@code C:\}. */
    private static boolean isADrive(String root) {
        return root.length() == 3 && Character.isLetter(root.charAt(0)) && root.charAt(1) == ':'
                && (root.charAt(2) == '\\' || root.charAt(2) == '/');
    }
}
