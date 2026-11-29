package souther.cli.init;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where a command is found on the {@code PATH} a run was given.
 *
 * <p>The run's {@code PATH} and not this process's. A process started by name is looked for on the
 * {@code PATH} of the JVM that starts it, whatever the environment it is handed, so a command this
 * run starts is found here and started by the file found. A relative entry is read from the
 * directory the run is in, and {@code PATHEXT}, where the run has it, names the endings a command
 * is found under besides its own name.
 */
final class SearchPath {

    private SearchPath() {}

    /** The file {@code command} names on the {@code PATH} in {@code variables}, read from {@code here}. */
    static Optional<Path> find(String command, Map<String, String> variables, Path here) {
        String path = variables.get("PATH");
        if (path == null) {
            return Optional.empty();
        }
        List<String> names = new ArrayList<>();
        names.add(command);
        String endings = variables.get("PATHEXT");
        if (endings != null) {
            for (String ending : endings.split(File.pathSeparator)) {
                if (!ending.isBlank()) {
                    names.add(command + ending);
                }
            }
        }
        for (String entry : path.split(File.pathSeparator)) {
            if (entry.isBlank()) {
                continue;
            }
            for (String name : names) {
                Path file;
                try {
                    file = here.resolve(entry).resolve(name);
                } catch (InvalidPathException _) {
                    // An entry that names no directory holds no command.
                    break;
                }
                if (Files.isRegularFile(file) && Files.isExecutable(file)) {
                    return Optional.of(file);
                }
            }
        }
        return Optional.empty();
    }
}
