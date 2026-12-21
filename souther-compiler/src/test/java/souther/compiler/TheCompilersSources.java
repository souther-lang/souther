package souther.compiler;

import souther.test.RepositoryLayout;

import java.nio.file.Path;

/**
 * What a check of this compiler's own sources calls one, and the package one is in.
 *
 * <p>A source of the compiler's packages, under {@code souther-compiler/src/main/java/souther/compiler},
 * is called by its path under them, {@code check/CaseSpace.java}, which is how a rule about it is
 * written; any other file of the repository by {@link RepositoryLayout#nameOf}. So no source of
 * another module, or of a package nested in another, is called what one of these is, as a
 * directory's name and a file's name together called a source of {@code x/check} what one of
 * {@code check} was.
 */
public final class TheCompilersSources {

    private static final RepositoryLayout REPOSITORY = RepositoryLayout.ofWorkingDirectory();

    private static final String THE_COMPILERS_PACKAGES = "souther-compiler/src/main/java/souther/compiler/";

    private TheCompilersSources() {
    }

    /** What a rule calls <file>: {@code check/CaseSpace.java}, or the repository's name for it. */
    public static String nameOf(Path file) {
        String name = REPOSITORY.nameOf(file);
        return name.startsWith(THE_COMPILERS_PACKAGES) ? name.substring(THE_COMPILERS_PACKAGES.length()) : name;
    }

    /** The package <source> is in, called as {@link #nameOf} calls it: {@code check}, {@code query}. */
    public static String packageOf(Path source) {
        return nameOf(source.getParent());
    }
}
