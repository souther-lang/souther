package souther.compiler.meta;

import souther.compiler.io.BoundedRead;
import souther.compiler.io.ConfinedTree;
import souther.compiler.io.ConfinementException;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.JvmClassName;

import javax.annotation.processing.Filer;
import javax.tools.StandardLocation;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Where already-compiled modules are found: the class files of the projects this one depends on.
 *
 * <p>One input serves both things a compile needs from a dependency. Its declarations are read out
 * of the same class files that {@link #loader} hands to the constant evaluation and the example
 * runs — so what an import resolves against and what an example actually calls cannot be two
 * different versions of the module.
 */
public interface ModulePath {

    /** Nothing is on the path: every module has to be among the sources being compiled. */
    ModulePath EMPTY = new Empty();

    /**
     * The path with nothing on it.
     *
     * <p>A record and not a lambda, because the bytes a path hands over are what compile-time code
     * runs, and this repository keeps every path it ships to the kinds declared here and the
     * classes that make them to a list its architecture tests hold. The interface itself does not
     * close them: a test may still implement it.
     */
    record Empty() implements ModulePath {
        @Override
        public byte[] bytes(String binaryName) {
            return null;
        }
    }

    /** The class file of {@code binaryName}, or null when this path has none. */
    byte[] bytes(String binaryName);

    /** The declarations published on these classes. */
    default PublishedClasses declarations() {
        return new ClassFileDeclarations(this::bytes);
    }

    /** A loader over these classes, under {@code parent}. The compile's own generated classes go on
     * top of this, and what makes a module being compiled win over one of the same name here is that
     * {@link souther.compiler.generated.MemoryClassLoader} looks in itself first for the names it holds — a
     * loader that delegated first would answer with these, whatever was put on top. */
    default ClassLoader loader(ClassLoader parent) {
        return new ClassLoader(parent) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                byte[] bytes = ModulePath.this.bytes(name);
                if (bytes == null) {
                    throw new ClassNotFoundException(name);
                }
                return defineClass(name, bytes, 0, bytes.length);
            }
        };
    }

    /** The classes on an ordinary class path: directories and jars, read in order. Nothing is held
     * open between reads, so a path can be built as often as a compile is run. */
    static ModulePath ofClassPath(List<Path> entries) {
        return new ClassPath(List.copyOf(entries));
    }

    /**
     * As {@link #ofClassPath(List)}, with a class read as absent from an entry where
     * {@code withheld} says so of the entry and the class file's path under it. The next entry is
     * still asked, so a class withheld from one entry is found in another that has it.
     *
     * <p>For a compile that writes into a directory on its own class path: what it is about to
     * replace there is not something it may depend on.
     */
    static ModulePath ofClassPath(List<Path> entries, BiPredicate<Path, String> withheld) {
        return new Withholding(List.copyOf(entries), withheld);
    }

    /**
     * The compile class path javac hands an annotation processor, read through its {@code filer}.
     * javac has already resolved it from the build, so nothing here is told where the jars are.
     */
    static ModulePath ofCompileClassPath(Filer filer) {
        return new CompileClassPath(filer);
    }

    /**
     * A compile class path, as an annotation processor reads it; see {@link #ofCompileClassPath}.
     *
     * <p>A class the class path does not have reads as absent, and so does one the filer cannot
     * hand over or one that is not the class it is found as, which is how an import of a module
     * that is not there stays an unknown-module error where it is written.
     */
    record CompileClassPath(Filer filer) implements ModulePath {
        @Override
        public byte[] bytes(String binaryName) {
            int lastDot = binaryName.lastIndexOf('.');
            String pkg = lastDot < 0 ? "" : binaryName.substring(0, lastDot);
            String simple = binaryName.substring(lastDot + 1) + ".class";
            try (InputStream in = filer.getResource(StandardLocation.CLASS_PATH, pkg, simple)
                    .openInputStream()) {
                byte[] bytes = BoundedRead.bytes(in, BoundedRead.CLASS_FILE_BYTES);
                return JvmClassName.declaredBy(bytes, binaryName) ? bytes : null;
            } catch (IOException | IllegalArgumentException | UnsupportedOperationException _) {
                return null;
            }
        }
    }

    /** A class path, with what {@code withheld} names read as absent; see {@link #ofClassPath(List, BiPredicate)}. */
    record Withholding(List<Path> entries, BiPredicate<Path, String> withheld) implements ModulePath {
        @Override
        public byte[] bytes(String binaryName) {
            return found(entries, binaryName, withheld);
        }
    }

    /**
     * The class file of {@code binaryName} from the first of {@code entries} that has it and does
     * not withhold it, or null when none does. The one walk of a class path, with or without
     * something withheld. What an entry holds where the class would be is the class only where it
     * says it is ({@link JvmClassName#declaredBy}); another class there is passed over for the
     * entries after it.
     */
    private static byte[] found(List<Path> entries, String binaryName,
                                BiPredicate<Path, String> withheld) {
        String resource = JvmClassName.classFile(binaryName);
        for (Path entry : entries) {
            if (withheld.test(entry, resource)) {
                continue;
            }
            byte[] bytes = read(entry, resource);
            if (bytes != null && JvmClassName.declaredBy(bytes, binaryName)) {
                return bytes;
            }
        }
        return null;
    }

    /**
     * A path over class files already in hand — what another compile came to, without writing them
     * anywhere.
     *
     * <p>Here rather than at each caller for the reason {@link ClassPath} is a record: two paths
     * over the same classes are the same path, and a caller writing the lookup itself hands over
     * something that is a new path every time it is built.
     */
    static ModulePath of(Map<String, ClassFileImage> classes) {
        return new Held(classes);
    }

    /** A path over class files in hand, by the binary name each is under. */
    record Held(Map<String, ClassFileImage> classes) implements ModulePath {

        public Held {
            classes = Map.copyOf(classes);
        }

        @Override
        public byte[] bytes(String binaryName) {
            ClassFileImage image = classes.get(binaryName);
            return image == null ? null : image.bytes();
        }
    }

    /**
     * A class path, by its entries. It is a value rather than a lambda so that two paths over the
     * same entries are the same path: a language server rebuilds one on every request, and a
     * compilation it wants to keep between edits has to be able to tell that the path did not move.
     *
     * <p>That the path did not move, and nothing more. The classes are read from the entries when
     * they are asked for, and a build writes new ones to the same entries, so two equal paths may
     * hold different modules. A caller keeping a compilation across builds needs a second question
     * answered, about the classes, and it is not one this value can answer.
     */
    record ClassPath(List<Path> entries) implements ModulePath {
        @Override
        public byte[] bytes(String binaryName) {
            return found(entries, binaryName, (_, _) -> false);
        }
    }

    /** One class path entry's copy of {@code resource}, or null when it has none. An entry that is
     * not there at all reads as having none, the same as one that is there without the class. */
    private static byte[] read(Path entry, String resource) {
        try {
            if (Files.isDirectory(entry)) {
                // The resource is a name a source file chose, and the directory may be a project's
                // class output that somebody else wrote; neither is allowed to reach past it.
                ConfinedTree classes = ConfinedTree.at(entry);
                // A disk that does not tell case apart hands over demo/Order.class for
                // demo/order.class. That file is passed over before it is read, so one larger than
                // a class may be is not read to find out it is another class's; what is read is
                // still held to what it says it is, by the walk that asked.
                Path file;
                try {
                    file = classes.resolve(resource).toRealPath();
                } catch (ConfinementException | NoSuchFileException _) {
                    return null;
                }
                if (!file.toString().replace(File.separatorChar, '/').endsWith("/" + resource)) {
                    return null;
                }
                return classes.readIfPresent(resource, BoundedRead.CLASS_FILE_BYTES).orElse(null);
            }
            if (!Files.isRegularFile(entry)) {
                return null;
            }
            try (ZipFile jar = new ZipFile(entry.toFile())) {
                ZipEntry found = jar.getEntry(resource);
                if (found == null) {
                    return null;
                }
                try (InputStream in = jar.getInputStream(found)) {
                    return BoundedRead.bytes(in, BoundedRead.CLASS_FILE_BYTES);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + resource + " from " + entry, e);
        }
    }}
