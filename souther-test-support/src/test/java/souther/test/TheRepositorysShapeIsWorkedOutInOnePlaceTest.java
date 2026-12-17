package souther.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * That nobody works out the repository's shape a second time.
 *
 * <p>Before {@link RepositoryLayout} there were eleven answers to where the repository root is and
 * eight to which modules it has. None of them was wrong when it was written. What they cost was
 * that each was one more place to be one module behind, and a check whose scan is one module behind
 * reports a pass about the modules it read and says nothing about the rest — which is the shape
 * those checks exist to refuse.
 *
 * <p>Moving them here fixes the eleven that existed. This is what stops the twelfth: a tripwire on
 * the ways the answer has actually been worked out before, and not an analysis of every way it
 * could be. It names what it caught, so the reply to it is to ask {@link RepositoryLayout} rather
 * than to spell the same derivation differently.
 *
 * <p>A path that steps out of a check's own directory to name another module is not covered here
 * and is not allowed either. It is refused where it can be seen as one thing rather than as a
 * spelling — over what a compiled method says, by
 * {@code NoCheckReachesAModuleByWalkingOutOfWhereItStandsTest}.
 */
class TheRepositorysShapeIsWorkedOutInOnePlaceTest {

    private static final RepositoryLayout REPOSITORY = RepositoryLayout.ofWorkingDirectory();

    /** A way the shape has been worked out before, and what to ask instead. */
    private record Rederivation(String written, String instead) {}

    /** The two files that write these words because of what they are for. */
    private static final List<String> QUOTE_THEM = List.of(
            "souther-test-support/src/main/java/souther/test/RepositoryLayout.java",
            "souther-test-support/src/test/java/souther/test/TheRepositorysShapeIsWorkedOutInOnePlaceTest.java");

    private static final List<Rederivation> REDERIVATIONS = List.of(
            new Rederivation("Path.of(\"\").toAbsolutePath()",
                    "RepositoryLayout.ofWorkingDirectory().root()"),
            new Rederivation("Files.walk(Path.of(\"..\"))",
                    "RepositoryLayout.southerSources(), or the source trees it names"),
            new Rederivation("Files.list(Path.of(\"..\"))",
                    "RepositoryLayout.modules()"),
            new Rederivation("\"<module>",
                    "RepositoryLayout.modules()"));

    @Test
    void nobodyWorksOutWhereTheRepositoryIsForThemselves() {
        List<String> found = new ArrayList<>();
        for (Path source : sourcesThatCouldRederive()) {
            String text = read(source);
            for (Rederivation rederivation : REDERIVATIONS) {
                if (text.contains(rederivation.written())) {
                    found.add(REPOSITORY.root().relativize(source) + " writes "
                            + rederivation.written() + " — ask " + rederivation.instead());
                }
            }
        }
        assertEquals(List.of(), found,
                "the repository's shape is RepositoryLayout's answer, and a second answer is a"
                        + " second place to be one module behind");
    }

    /**
     * A check that reads the repository's sources names a file by {@link RepositoryLayout#nameOf},
     * and asks a file's own name only what kind of file it is: how it ends, how it starts, what
     * shape it has. The repository holds sources of one file name in different packages and
     * modules, and a check that named one by it exempted, chose or counted every one of that name.
     * What reads them is the layout's walks, the texts {@link RepositoryJavaSources} holds, and a
     * walk of a module's own {@code src/main/java}.
     */
    @Test
    void aCheckOfTheRepositorysSourcesNamesAFileByItsPath() {
        List<String> found = new ArrayList<>();
        List<FileName> asked = new ArrayList<>();
        for (Path source : REPOSITORY.filesUnderSourceTrees(".java")) {
            String text = read(source);
            if (!text.contains("getFileName()") || !READS_THE_SOURCES.matcher(text).find()) {
                continue;
            }
            String file = REPOSITORY.nameOf(source);
            if (file.equals(THIS)) {
                continue;
            }
            List<String> lines = text.lines().toList();
            for (int at = 0; at < lines.size(); at++) {
                String line = lines.get(at).strip();
                if (!line.contains("getFileName()")
                        || !ITS_KIND.matcher(line).replaceAll("").contains("getFileName()")) {
                    continue;
                }
                List<FileName> why = ITS_NAME_IS_ASKED.stream().filter(it -> it.is(file, line)).toList();
                if (why.isEmpty()) {
                    found.add(file + ":" + (at + 1) + ": " + line);
                }
                asked.addAll(why);
            }
        }
        assertEquals(List.of(), found,
                "a file of the repository named by its file name, which others share: ask"
                        + " RepositoryLayout.nameOf");
        assertEquals(Set.copyOf(ITS_NAME_IS_ASKED), Set.copyOf(asked),
                "a line said to ask a file's own name is no longer written so, and the leave stands for nothing");
    }

    /** What reads the repository's sources: the layout's walks, the texts held of them, a module's own. */
    private static final Pattern READS_THE_SOURCES = Pattern.compile(
            "mainJavaSources\\(\\)|filesUnderSourceTrees\\(|southerSources\\(\\)|preludeSources\\(\\)"
                    + "|RepositoryJavaSources|Path\\.of\\(\"src/main/java");

    /** A file's own name asked what kind of file it is, which is all it can answer. */
    private static final Pattern ITS_KIND = Pattern.compile(
            "getFileName\\(\\)\\.toString\\(\\)\\.(?:endsWith|startsWith|matches)\\(");

    /**
     * A line, of a file as the repository names it, written as it is, that asks a file's own name
     * because what it asks is that name and not which file it is, and why.
     */
    private record FileName(String file, String line, String why) {

        boolean is(String file, String line) {
            return this.file.equals(file) && this.line.equals(line);
        }
    }

    /**
     * Where a file's own name is the question. Each is one line as written, so a change to the line
     * is asked again.
     */
    private static final List<FileName> ITS_NAME_IS_ASKED = List.of(
            new FileName("souther-compiler/src/test/java/souther/compiler/diag/EveryShippedMessageCatalogIsCompleteAndValidTest.java",
                    "return path.getFileName().toString();",
                    "ResourceBundle looks a catalog up by its file name"),
            new FileName("souther-compiler/src/test/java/souther/compiler/diag/EveryShippedMessageCatalogIsCompleteAndValidTest.java",
                    "String name = file.getFileName().toString();",
                    "a catalog's locale is read off its file name, as ResourceBundle reads it"),
            new FileName("souther-test-support/src/main/java/souther/test/RepositoryLayout.java",
                    ".filter(each -> each.getFileName().toString().equals(module + \".sou\")).toList();",
                    "a module of the default library is the file named for it, and two of one name are refused there"),
            new FileName("souther-test-support/src/test/java/souther/test/TheRepositoryIsReadTheWayTheReactorReadsItTest.java",
                    "String name = source.getFileName().toString();",
                    "a module of the default library is asked for by its file name"),
            new FileName("souther-test-support/src/main/java/souther/test/RepositoryLayout.java",
                    "if (module.getFileName().toString().equals(step)) {",
                    "a step of a path is a directory's own name"),
            new FileName("souther-architecture-test/src/test/java/souther/architecture/ATestClassAnotherModuleReadsShipsInItsTestJarTest.java",
                    "|| !Files.isRegularFile(mainPackage.resolve(named.getFileName())))) {",
                    "the file of one name in the main package's directory is what Java reads as the same class"));

    /** This, which writes what it refuses. */
    private static final String THIS =
            "souther-test-support/src/test/java/souther/test/TheRepositorysShapeIsWorkedOutInOnePlaceTest.java";

    /**
     * And the scan reaches the files that would say so.
     *
     * <p>An empty scan satisfies the check above, and the way it would come to be empty is a source
     * tree this stopped reaching — the very thing the check is about.
     */
    @Test
    void andTheScanReachesTheSourcesToSayItOf() {
        List<Path> scanned = sourcesThatCouldRederive();
        assertTrue(scanned.size() > 500, "only " + scanned.size() + " sources scanned");
        assertTrue(scanned.stream().anyMatch(each -> each.toString().contains("souther-bench")),
                "including the module whose checks are about the repository");
    }

    /**
     * Every Java source but the two that have to write these words.
     *
     * <p>{@link RepositoryLayout} works the shape out because that is what it is for, and this
     * class quotes the derivations in order to refuse them. Named one file at a time rather than by
     * leaving out the module they are in: the rest of this module is held to the rule like
     * everything else.
     */
    private static List<Path> sourcesThatCouldRederive() {
        return REPOSITORY.filesUnderSourceTrees(".java").stream()
                .filter(each -> !QUOTE_THEM.contains(REPOSITORY.nameOf(each)))
                .toList();
    }

    /** Each source's text, read once for every check here that asks it. */
    private static final Map<Path, String> TEXTS = new ConcurrentHashMap<>();

    private static String read(Path source) {
        return TEXTS.computeIfAbsent(source, TheRepositorysShapeIsWorkedOutInOnePlaceTest::readFile);
    }

    private static String readFile(Path source) {
        try {
            return Files.readString(source);
        } catch (MalformedInputException notText) {
            return "";
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }
}
