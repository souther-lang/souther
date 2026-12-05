package souther.compiler;

import souther.compiler.jvm.ClassFileImage;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.File;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Compiles a hand-written Java class against a module's generated classes — how a Java or Kotlin
 * implementation of an injection target reaches the generated base (spec §java-base-class). A test that needs one
 * gets the real thing: javac reads the same class files a consuming build would, so a base whose
 * {@code apply} changed shape fails here as it would there.
 */
public final class Subclasses {

    private static final JavaCompiler JAVAC = ToolProvider.getSystemJavaCompiler();
    /** One for every compile of this JVM: what it has read of the platform's classes and of the
     *  jars on the class path, it does not read again. */
    private static final StandardJavaFileManager FILES =
            JAVAC.getStandardFileManager(null, null, StandardCharsets.UTF_8);
    private static final List<Path> CLASS_PATH = new ArrayList<>();

    static {
        for (String each : System.getProperty("java.class.path").split(File.pathSeparator)) {
            CLASS_PATH.add(Path.of(each));
        }
    }

    private Subclasses() {}

    /** The class file of {@code className}, compiled from {@code source} with {@code generated} on
     * the classpath. */
    public static ClassFileImage compile(Map<String, ClassFileImage> generated,
                                         String className, String source) throws Exception {
        return ClassFileImage.of(Files.readAllBytes(beside(generated, className, source)
                .resolve(className.replace('.', '/') + ".class")));
    }

    /** A directory holding {@code generated} and, compiled against it from {@code source},
     * {@code className}: what a loader of its own is made over. */
    public static synchronized Path beside(Map<String, ClassFileImage> generated,
                                           String className, String source) throws Exception {
        Path classesDir = Files.createTempDirectory("souther-gen");
        for (Map.Entry<String, ClassFileImage> e : generated.entrySet()) {
            Path p = classesDir.resolve(e.getKey().replace('.', '/') + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue().bytes());
        }
        List<Path> classPath = new ArrayList<>();
        classPath.add(classesDir);
        classPath.addAll(CLASS_PATH);
        FILES.setLocationFromPaths(StandardLocation.CLASS_PATH, classPath);
        FILES.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(classesDir));
        JavaFileObject written = new SimpleJavaFileObject(
                URI.create("string:///" + className.replace('.', '/') + ".java"),
                JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        if (!JAVAC.getTask(null, FILES, null, List.of(), null, List.of(written)).call()) {
            throw new IllegalStateException("javac failed for " + className);
        }
        return classesDir;
    }
}
