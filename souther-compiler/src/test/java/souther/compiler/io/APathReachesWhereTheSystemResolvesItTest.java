package souther.compiler.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** A path reaches the place the system resolves it to, which is not what its text normalizes to. */
class APathReachesWhereTheSystemResolvesItTest {

    private static void link(Path link, Path target) throws IOException {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
    }

    /** A {@code ..} after a link steps out of where the link leads, not out of the link's name. */
    @Test
    void aStepUpAfterALinkIsTakenFromWhereTheLinkLeads(@TempDir Path root) throws IOException {
        Path work = Files.createDirectory(root.resolve("work"));
        Path other = Files.createDirectories(root.resolve("other/x"));
        link(work.resolve("link"), other);
        Path named = work.resolve("link/../result.o");

        Path reached = Place.reachedBy(named);

        assertEquals(other.getParent().toRealPath().resolve("result.o"), reached);
        assertNotEquals(Place.reachedBy(named.normalize()), reached);
    }

    /** A link to nothing is followed to where it leads, which is where a write through it lands. */
    @Test
    void aLinkToNothingIsFollowedToWhereItLeads(@TempDir Path root) throws IOException {
        Path work = Files.createDirectory(root.resolve("work"));
        Files.createDirectory(root.resolve("other"));
        link(work.resolve("dangling"), Path.of("../other/missing.o"));

        assertEquals(root.toRealPath().resolve("other/missing.o"),
                Place.reachedBy(work.resolve("dangling")));
    }

    /** A {@code ..} out of a directory that is not there is refused, as the system refuses it. */
    @Test
    void aStepUpOutOfWhatIsNotThereIsRefused(@TempDir Path root) {
        assertThrows(NoSuchFileException.class,
                () -> Place.reachedBy(root.resolve("missing/../result.o")));
    }

    /** The root is a place, and not a file in a directory to write. */
    @Test
    void theRootIsNoFileToWrite(@TempDir Path root) throws IOException {
        Path top = root.getRoot();

        assertEquals(top, Place.reachedBy(top.resolve("..")));
        assertThrows(FileSystemException.class, () -> Place.fileReachedBy(top));
    }
}
