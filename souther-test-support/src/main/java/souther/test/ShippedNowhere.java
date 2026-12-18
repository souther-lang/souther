package souther.test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * The modules of this repository no release carries, and the question that holds each artifact a
 * release does carry to it.
 *
 * <p>Written down rather than worked out from the poms: what a release carries is what its
 * artifacts hold, which plugins, profiles and the release workflow decide beside the poms, and a
 * reading of the build model would be a second build model to keep in step with the first. So
 * the list is the claim, and every jar a release ships with its dependencies inside it asks
 * {@link #carriedBy} of itself where that jar is built. Maven Central is held to the list through
 * {@code souther.publish.skip}: each module here sets it ({@code WhatShipsNowhereIsPublishedNowhereTest}),
 * and {@code bin/RequireCentralBundle.java} refuses a bundle with a file of such a module, a
 * published pom that needs one outside the tests, or a published module that shades.
 *
 * <p>A rule that lets a module of this list do what shipped code may not — start a process, say —
 * reads the list from here, so what it lets through is what the artifacts are held to.
 */
public final class ShippedNowhere {

    private ShippedNowhere() {}

    /** The modules, by the directory the root pom names them by. */
    public static final List<String> MODULES = List.of("souther-test-support");

    /**
     * The classes of {@link #MODULES} that {@code jar} carries, by entry; the claim is that there
     * are none. Read from what those modules compiled, so a class added to one is asked about
     * without a word changing here.
     */
    public static List<String> carriedBy(Path jar) throws IOException {
        RepositoryLayout repository = RepositoryLayout.ofWorkingDirectory();
        List<String> carried = new ArrayList<>();
        try (ZipFile archive = new ZipFile(jar.toFile())) {
            for (String module : MODULES) {
                CompiledClasses compiled = repository.compiledOutputOf(
                        repository.root().resolve(module), "main").orElseThrow(
                                () -> new IllegalStateException(module + " has compiled nothing"
                                        + " to hold " + jar + " to"));
                for (String name : compiled.names()) {
                    String entry = name.replace('.', '/') + ".class";
                    if (archive.getEntry(entry) != null) {
                        carried.add(entry);
                    }
                }
            }
        }
        return carried;
    }
}
