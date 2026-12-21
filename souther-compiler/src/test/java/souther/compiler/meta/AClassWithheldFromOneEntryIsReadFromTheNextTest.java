package souther.compiler.meta;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** A class withheld from one class path entry is still found in the next entry that has it. */
class AClassWithheldFromOneEntryIsReadFromTheNextTest {

    @Test
    void theNextEntryIsAskedForAClassTheFirstWithholds(@TempDir Path dir) throws IOException {
        Path first = Files.createDirectories(dir.resolve("first/p"));
        Files.writeString(first.resolve("Foo.class"), "first");
        Path second = Files.createDirectories(dir.resolve("second/p"));
        Files.writeString(second.resolve("Foo.class"), "second");
        Path withheldFrom = dir.resolve("first");

        ModulePath path = ModulePath.ofClassPath(List.of(withheldFrom, dir.resolve("second")),
                (entry, resource) -> entry.equals(withheldFrom) && resource.equals("p/Foo.class"));

        assertArrayEquals("second".getBytes(StandardCharsets.UTF_8), path.bytes("p.Foo"));
    }
}
