package souther.architecture;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Whether one class is a subtype of another, read off class files.
 *
 * <p>What a rule about a type is about is every class a value of that type can be, and that is the
 * whole chain of superclasses and the interfaces each of them declares, with the interfaces those
 * extend. A class's file names its direct supertypes only, so a rule that read one file would
 * answer for the classes that spell the type and not for the ones that are it through another.
 *
 * <p>A class is looked for among the classes a rule reads first, then on the class path this runs
 * on, where the runtime's and the libraries' classes are. A supertype found in neither is not
 * guessed at: whether a class is of a type is then not known, and it is said as a failure naming
 * the class that could not be read.
 */
final class Supertypes {

    private final Function<String, Optional<ClassModel>> repository;
    private final Map<String, Set<String>> known = new HashMap<>();

    /** Over the classes {@code repository} finds by internal name, then the class path. */
    Supertypes(Function<String, Optional<ClassModel>> repository) {
        this.repository = repository;
    }

    /** Whether {@code type} is {@code supertype} or a subtype of it, both by internal name. */
    boolean isA(String type, String supertype) {
        if (type.equals(supertype)) {
            return true;
        }
        // An array is of none of the types a rule here names; its class has no file to read.
        return !type.startsWith("[") && of(type).contains(supertype);
    }

    /** {@code type} and every type it is a subtype of, by internal name. */
    private Set<String> of(String type) {
        Set<String> found = known.get(type);
        if (found != null) {
            return found;
        }
        ClassModel model = model(type);
        Set<String> all = new HashSet<>();
        all.add(type);
        model.superclass().ifPresent(s -> all.addAll(of(s.asInternalName())));
        for (ClassEntry each : model.interfaces()) {
            all.addAll(of(each.asInternalName()));
        }
        Set<String> kept = Set.copyOf(all);
        known.put(type, kept);
        return kept;
    }

    private ClassModel model(String type) {
        Optional<ClassModel> here = repository.apply(type);
        if (here.isPresent()) {
            return here.get();
        }
        try (InputStream in = ClassLoader.getSystemResourceAsStream(type + ".class")) {
            if (in == null) {
                throw new IllegalStateException("no class file for " + type
                        + " is here or on the class path, so which types it is of is not known");
            }
            return ClassFile.of().parse(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
