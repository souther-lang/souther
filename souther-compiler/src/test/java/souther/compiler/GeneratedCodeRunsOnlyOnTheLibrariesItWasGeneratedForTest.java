package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.Library;
import souther.runtime.IncompatibleLibraryError;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MethodTypeEntry;
import java.lang.classfile.constantpool.NameAndTypeEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A generated class begins no computation on a library other than the one it was generated for,
 * nor on one whose version cannot be told or that is not there; and a library a class names no
 * class of is not one it asks for. Each pinned library of {@link Library} is asked the same: the
 * classes the compiler emitted are loaded in a loader of their own, over the class path this test
 * runs on with that library's artifact replaced by a copy whose version metadata says something
 * else, or nothing, or left out; and every class that names a class of that library is refused,
 * while every other initializes.
 *
 * <p>Which library a class is of is said by {@link Library}, and the first test holds that table to
 * what each class generated code names is: loaded where this test runs, every one is the JDK's, a
 * generated one, or one the artifact it was loaded from says is of the library the table says.
 */
class GeneratedCodeRunsOnlyOnTheLibrariesItWasGeneratedForTest {

    @TempDir
    Path temp;

    /** Every kind of class the compiler emits, and a value of every kind of type. */
    private static final Map<String, ClassFileImage> CLASSES = classes();

    private static Map<String, ClassFileImage> classes() {
        Map<String, ClassFileImage> out = new TreeMap<>(EveryMemberAHostCanNameIsOneOfFiveKindsTest.CLASSES);
        out.putAll(Compiler.compile(AValueOfEveryKindOfTypeIsLetInAsItsTypeTest.MODULE));
        return out;
    }

    /** Each class a generated class names, by the generated class. */
    private static final Map<String, Set<ClassDesc>> NAMED = named();

    private static Map<String, Set<ClassDesc>> named() {
        Map<String, Set<ClassDesc>> out = new TreeMap<>();
        CLASSES.forEach((name, image) -> {
            ClassModel model = ClassFile.of().parse(image.bytes());
            Set<ClassDesc> named = new TreeSet<>((a, b) -> a.descriptorString()
                    .compareTo(b.descriptorString()));
            for (PoolEntry entry : model.constantPool()) {
                switch (entry) {
                    case ClassEntry c -> named.add(c.asSymbol());
                    case NameAndTypeEntry n -> namedIn(n.type().stringValue(), named);
                    case MethodTypeEntry m -> namedIn(m.descriptor().stringValue(), named);
                    default -> { }
                }
            }
            for (MethodModel method : model.methods()) {
                namedIn(method.methodType().stringValue(), named);
            }
            for (FieldModel field : model.fields()) {
                namedIn(field.fieldType().stringValue(), named);
            }
            named.removeIf(each -> !each.isClassOrInterface());
            out.put(name, named);
        });
        return out;
    }

    private static void namedIn(String descriptor, Set<ClassDesc> named) {
        List<ClassDesc> types = new ArrayList<>();
        if (descriptor.startsWith("(")) {
            MethodTypeDesc type = MethodTypeDesc.ofDescriptor(descriptor);
            types.add(type.returnType());
            types.addAll(type.parameterList());
        } else {
            types.add(ClassDesc.ofDescriptor(descriptor));
        }
        for (ClassDesc each : types) {
            while (each.isArray()) {
                each = each.componentType();
            }
            named.add(each);
        }
    }

    private static String binaryName(ClassDesc cls) {
        String descriptor = cls.descriptorString();
        return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
    }

    private static boolean names(String generated, Library library) {
        return NAMED.get(generated).stream()
                .anyMatch(each -> Library.of(each).equals(Optional.of(library)));
    }

    private static Path artifactOf(Class<?> loaded) throws URISyntaxException {
        return Path.of(loaded.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    /** The artifact this test's own class path loads {@code library}'s classes from. */
    private static Path artifactOf(Library library) throws Exception {
        for (Set<ClassDesc> named : NAMED.values()) {
            for (ClassDesc each : named) {
                if (Library.of(each).equals(Optional.of(library))) {
                    return artifactOf(Class.forName(binaryName(each)));
                }
            }
        }
        throw new AssertionError("no generated class names a class of " + library);
    }

    private static String metadata(Library library) {
        return "META-INF/maven/" + library.groupId() + "/" + library.artifactId()
                + "/pom.properties";
    }

    /** Every entry {@code artifact} — a directory or a jar — holds, by its name in it. */
    private static Map<String, byte[]> entries(Path artifact) throws IOException {
        Map<String, byte[]> out = new HashMap<>();
        if (Files.isDirectory(artifact)) {
            try (Stream<Path> files = Files.walk(artifact)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    out.put(artifact.relativize(file).toString().replace('\\', '/'),
                            Files.readAllBytes(file));
                }
            }
        } else {
            try (ZipFile from = new ZipFile(artifact.toFile())) {
                Enumeration<? extends ZipEntry> each = from.entries();
                while (each.hasMoreElements()) {
                    ZipEntry entry = each.nextElement();
                    if (!entry.isDirectory()) {
                        try (InputStream in = from.getInputStream(entry)) {
                            out.put(entry.getName(), in.readAllBytes());
                        }
                    }
                }
            }
        }
        return out;
    }

    /** A jar holding {@code entries}. */
    private Path jar(Map<String, byte[]> entries) throws IOException {
        Path jar = Files.createTempFile(temp, "artifact", ".jar");
        try (OutputStream out = Files.newOutputStream(jar);
             ZipOutputStream archive = new ZipOutputStream(out)) {
            for (Map.Entry<String, byte[]> each : entries.entrySet()) {
                archive.putNextEntry(new ZipEntry(each.getKey()));
                archive.write(each.getValue());
                archive.closeEntry();
            }
        }
        return jar;
    }

    /**
     * A loader over the generated classes and the class path this test runs on, with each
     * artifact {@code instead} names swapped for the ones it maps to, in their order.
     */
    private URLClassLoader loader(Map<Path, List<Path>> instead) throws IOException {
        Path generated = Files.createTempDirectory(temp, "generated");
        for (Map.Entry<String, ClassFileImage> each : CLASSES.entrySet()) {
            Path file = generated.resolve(each.getKey().replace('.', '/') + ".class");
            Files.createDirectories(file.getParent());
            Files.write(file, each.getValue().bytes());
        }
        List<URL> urls = new ArrayList<>();
        urls.add(generated.toUri().toURL());
        int swapped = 0;
        for (String each : System.getProperty("java.class.path").split(File.pathSeparator)) {
            Path entry = Path.of(each).toAbsolutePath();
            List<Path> by = instead.get(entry);
            if (by == null) {
                urls.add(entry.toUri().toURL());
            } else {
                swapped++;
                for (Path one : by) {
                    urls.add(one.toUri().toURL());
                }
            }
        }
        assertEquals(instead.size(), swapped, "an artifact to replace is not on the class path");
        return new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getPlatformClassLoader());
    }

    /** The error initializing {@code className} in {@code loader} stops with: none where it
     *  initializes. */
    private static @Nullable Throwable initializing(URLClassLoader loader, String className) {
        try {
            Class.forName(className, true, loader);
            return null;
        } catch (Throwable e) {
            return e;
        }
    }

    /**
     * Every class that names a class of {@code library} is refused, with an error that starts as
     * {@code refusal} does where that is not null, in a loader where {@code library} is
     * {@code instead}; every other initializes.
     */
    private void eachClassNamingItIsRefused(Library library, @Nullable Path instead,
                                            @Nullable String refusal) throws Exception {
        Map<Path, List<Path>> swapped = Map.of(artifactOf(library),
                instead == null ? List.of() : List.of(instead));
        int refused = 0;
        try (URLClassLoader loader = loader(swapped)) {
            for (String each : CLASSES.keySet()) {
                Throwable e = initializing(loader, each);
                if (names(each, library)) {
                    refused++;
                    assertTrue(e != null, each + " began on another " + library);
                    if (refusal != null) {
                        assertEquals(IncompatibleLibraryError.class.getName(),
                                e.getClass().getName(), each + ": " + e);
                        assertTrue(String.valueOf(e.getMessage()).startsWith(refusal),
                                each + ": " + e.getMessage());
                    }
                } else if (e != null) {
                    throw new AssertionError(each + " names no class of " + library
                            + " and does not begin without it", e);
                }
            }
        }
        assertTrue(refused > 0, "no generated class names " + library);
    }

    private static String coordinate(Library library) {
        return library.groupId() + ":" + library.artifactId();
    }

    /**
     * Each class generated code names is the JDK's, generated, or of the library the table says
     * by the artifact it was loaded from; and the packages the table lists are the ones generated
     * code names a class in, no more. A package of a library's artifact that generated code is
     * not to reach, such as the runtime's own arithmetic, is no row, so a class that reached it
     * would fail here.
     */
    @Test
    void everyClassGeneratedCodeNamesIsOfTheLibraryTheTableSays() throws Exception {
        Map<Library, Set<String>> packages = new TreeMap<>();
        Map<Path, Map<String, byte[]>> held = new HashMap<>();
        for (Map.Entry<String, Set<ClassDesc>> generated : NAMED.entrySet()) {
            for (ClassDesc each : generated.getValue()) {
                if (CLASSES.containsKey(binaryName(each))) {
                    continue;
                }
                Class<?> loaded = Class.forName(binaryName(each), false, getClass().getClassLoader());
                ClassLoader by = loaded.getClassLoader();
                Optional<Library> said = Library.of(each);
                if (by == null || by == ClassLoader.getPlatformClassLoader()) {
                    assertEquals(Optional.empty(), said, each + " is the JDK's");
                    continue;
                }
                assertTrue(said.isPresent(), generated.getKey() + " names " + binaryName(each)
                        + ", whose package the table gives no library");
                Path artifact = artifactOf(loaded);
                if (!held.containsKey(artifact)) {
                    held.put(artifact, entries(artifact));
                }
                byte[] metadata = held.get(artifact).get(metadata(said.get()));
                assertTrue(metadata != null, binaryName(each) + " is loaded from " + artifact
                        + ", which says nothing of " + coordinate(said.get()));
                Properties pom = new Properties();
                pom.load(new ByteArrayInputStream(metadata));
                assertEquals(coordinate(said.get()),
                        pom.getProperty("groupId") + ":" + pom.getProperty("artifactId"));
                packages.computeIfAbsent(said.get(), _ -> new TreeSet<>()).add(each.packageName());
            }
        }
        for (Library library : Library.values()) {
            assertEquals(Set.copyOf(library.packages()), packages.getOrDefault(library, Set.of()),
                    "the packages generated code names a class of " + coordinate(library) + " in");
        }
    }

    @Test
    void theLibrariesThisTestRunsOnAreTheOnesTheClassesWereGeneratedFor() throws Exception {
        try (URLClassLoader loader = loader(Map.of())) {
            for (String each : CLASSES.keySet()) {
                Throwable e = initializing(loader, each);
                if (e != null) {
                    throw new AssertionError(each, e);
                }
            }
        }
    }

    @Test
    void noClassBeginsOnAnotherVersionOfALibraryItNames() throws Exception {
        for (Library library : Library.values()) {
            if (library.pinned()) {
                Map<String, byte[]> entries = entries(artifactOf(library));
                String said = new String(entries.get(metadata(library)), StandardCharsets.UTF_8);
                assertTrue(said.contains("\nversion="), said);
                entries.put(metadata(library), said.replaceAll("(?m)^version=.*$",
                        "version=" + library.version() + ".1").getBytes(StandardCharsets.UTF_8));
                eachClassNamingItIsRefused(library, jar(entries),
                        "Incompatible " + coordinate(library) + " version:");
            }
        }
    }

    @Test
    void noClassBeginsOnALibraryItNamesThatSaysNothingOfItsVersion() throws Exception {
        for (Library library : Library.values()) {
            if (library.pinned()) {
                Map<String, byte[]> entries = entries(artifactOf(library));
                assertFalse(entries.remove(metadata(library)) == null, library.toString());
                eachClassNamingItIsRefused(library, jar(entries),
                        "Cannot determine the version of the loaded " + coordinate(library));
            }
        }
    }

    /**
     * A library whose classes are loaded from two artifacts is asked of each class where it was
     * loaded: Raoh as it is, but for one class a copy of another version is loaded instead of.
     * Every class that names that one is refused, and one that names Raoh but not that class
     * initializes, so no class of the right version spoke for it.
     */
    @Test
    void aClassLoadedFromAnotherArtifactIsAskedThereAndNotOfItsLibrary() throws Exception {
        Library library = Library.RAOH;
        Map<ClassDesc, Integer> namedBy = new HashMap<>();
        NAMED.values().forEach(named -> named.stream()
                .filter(each -> Library.of(each).equals(Optional.of(library)))
                .forEach(each -> namedBy.merge(each, 1, Integer::sum)));
        ClassDesc split = namedBy.entrySet().stream().min(Map.Entry.comparingByValue())
                .orElseThrow().getKey();
        String file = binaryName(split).replace('.', '/') + ".class";

        Map<String, byte[]> rest = entries(artifactOf(library));
        byte[] alone = rest.remove(file);
        String said = new String(rest.get(metadata(library)), StandardCharsets.UTF_8);
        Path other = jar(Map.of(file, alone, metadata(library), said.replaceAll(
                "(?m)^version=.*$", "version=" + library.version() + ".1")
                .getBytes(StandardCharsets.UTF_8)));
        Path artifact = artifactOf(library);
        Path kept = jar(rest);
        Map<Path, List<Path>> instead = Map.of(artifact, List.of(kept, other));
        int refused = 0;
        int began = 0;
        try (URLClassLoader loader = loader(instead)) {
            for (String each : CLASSES.keySet()) {
                Throwable e = initializing(loader, each);
                if (NAMED.get(each).contains(split)) {
                    refused++;
                    assertTrue(e != null && e.getClass().getName()
                            .equals(IncompatibleLibraryError.class.getName()), each + ": " + e);
                } else if (e != null) {
                    throw new AssertionError(each + " does not name " + split, e);
                } else if (names(each, library)) {
                    began++;
                }
            }
        }
        assertTrue(refused > 0 && began > 0, refused + " refused, " + began + " began");
    }

    /**
     * A library that is not there stops only the classes that name it. What stops them is the JVM:
     * a class whose code the verifier cannot type without that library fails to link before its
     * initializer, and so before the check, can run. The runtime is named by every class, whose
     * check is a class of it.
     */
    @Test
    void aLibraryThatIsNotThereStopsOnlyTheClassesThatNameIt() throws Exception {
        for (Library library : Library.values()) {
            if (library.pinned() && library != Library.RUNTIME) {
                eachClassNamingItIsRefused(library, null, null);
            }
        }
    }
}
