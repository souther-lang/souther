package souther.architecture;

import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.InvokeDynamicEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The ways code from outside the compiler can come to run, read off compiled classes.
 *
 * <p>Code runs where a process is started, where a native library is loaded, and where a class is
 * defined from bytes. A class is defined by a class loader, so a class that is one is a way in by
 * being one; and the bytes a loader of this repository's own defines come from a module path or
 * are a class file image, so a class that is a module path is a way in too, and so is a reference
 * to what makes one or makes an image.
 *
 * <p>What is read is a class: the types it is, and the references its constant pool holds. A
 * reference says that the class reaches a member, not what an instruction does with it, so a
 * constructor of a loader named by a loader's own constructor is a row as much as one named by
 * {@code new} elsewhere. Whether a class is of a type is the relation between the types, read
 * through {@link Supertypes}. A member looked up by name at run time, through reflection, is not a
 * reference in the pool and is not read here.
 */
final class WaysIn {

    private WaysIn() {
    }

    /** What a way in lets run. */
    enum Kind {
        /** A program started beside this one. */
        PROCESS,
        /** Classes defined in this JVM from bytes, or what hands bytes to one that defines them. */
        CLASS_LOADING,
        /** A native library loaded into this JVM. */
        NATIVE_LOADING
    }

    /** {@code from} takes a way in of {@code kind}, by {@code through}. */
    record WayIn(String from, String through, Kind kind) {
        @Override
        public String toString() {
            return from + " -> " + through + " (" + kind + ")";
        }
    }

    /** A way in, with the rule that read it as one. */
    private record Found(WayIn way, String rule) {}

    /** A reference that is a way in: to a member of {@code owner}, or of a subtype of it, named one
     *  of {@code names}. */
    private record Call(String owner, Set<String> names, Kind kind) {}

    /** What a module path is, by its internal name. */
    static final String MODULE_PATH = "souther/compiler/meta/ModulePath";

    private static final List<Call> CALLS = List.of(
            new Call("java/lang/ProcessBuilder", Set.of("<init>", "start", "startPipeline"),
                    Kind.PROCESS),
            new Call("java/lang/Runtime", Set.of("exec"), Kind.PROCESS),
            new Call("java/lang/Runtime", Set.of("load", "loadLibrary"), Kind.NATIVE_LOADING),
            new Call("java/lang/System", Set.of("load", "loadLibrary"), Kind.NATIVE_LOADING),
            new Call("java/lang/foreign/SymbolLookup", Set.of("libraryLookup"),
                    Kind.NATIVE_LOADING),
            new Call("java/lang/invoke/MethodHandles$Lookup",
                    Set.of("defineClass", "defineHiddenClass", "defineHiddenClassWithClassData"),
                    Kind.CLASS_LOADING),
            new Call("java/net/URLClassLoader", Set.of("newInstance"), Kind.CLASS_LOADING),
            new Call("java/lang/ModuleLayer", Set.of("defineModules",
                    "defineModulesWithOneLoader", "defineModulesWithManyLoaders"),
                    Kind.CLASS_LOADING),
            new Call(MODULE_PATH, Set.of("ofClassPath", "ofCompileClassPath", "of"),
                    Kind.CLASS_LOADING),
            new Call("souther/compiler/jvm/ClassFileImage", Set.of("of"), Kind.CLASS_LOADING));

    /**
     * The types a class is a way in by being one of: a loader runs whatever bytes it is handed, and
     * a module path's bytes are what compile-time code runs. For each, a class that is one, an
     * {@code invokedynamic} call site producing one, and a reference to a constructor of one are
     * read.
     */
    private static final Map<String, Kind> TYPES = Map.of(
            "java/lang/ClassLoader", Kind.CLASS_LOADING,
            MODULE_PATH, Kind.CLASS_LOADING);

    /** Every way in {@code classes} take, with types read through {@code supertypes}. */
    static Set<WayIn> in(List<ClassModel> classes, Supertypes supertypes) {
        Set<WayIn> out = new TreeSet<>(Comparator.comparing(WayIn::toString));
        for (Found each : found(classes, supertypes)) {
            out.add(each.way());
        }
        return out;
    }

    /** Every rule there is to read a way in by. */
    static Set<String> rules() {
        Set<String> out = new TreeSet<>();
        for (Call call : CALLS) {
            for (String name : call.names()) {
                out.add(call.owner() + "#" + name);
            }
        }
        for (String type : TYPES.keySet()) {
            out.add(isA(type));
            out.add(producing(type));
            out.add(constructing(type));
        }
        return out;
    }

    /** The rules a way in {@code classes} take was read by. */
    static Set<String> rulesMet(List<ClassModel> classes, Supertypes supertypes) {
        Set<String> out = new TreeSet<>();
        for (Found each : found(classes, supertypes)) {
            out.add(each.rule());
        }
        return out;
    }

    private static List<Found> found(List<ClassModel> classes, Supertypes supertypes) {
        List<Found> out = new ArrayList<>();
        for (ClassModel each : classes) {
            String from = each.thisClass().asInternalName();
            TYPES.forEach((type, kind) -> {
                if (!from.equals(type) && supertypes.isA(from, type)) {
                    out.add(new Found(new WayIn(from, isA(type), kind), isA(type)));
                }
            });
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof MemberRefEntry member) {
                    referenced(from, member, supertypes, out);
                } else if (entry instanceof InvokeDynamicEntry site) {
                    produced(from, site.typeSymbol().returnType(), supertypes, out);
                }
            }
        }
        return out;
    }

    /**
     * A constructor is its own class's, so a constructor of a subtype is not one of the type's
     * members; it makes one of the type, though, and is read by that.
     */
    private static void referenced(String from, MemberRefEntry member, Supertypes supertypes,
                                   List<Found> out) {
        String owner = member.owner().asInternalName();
        String name = member.name().stringValue();
        if (name.equals("<init>")) {
            TYPES.forEach((type, kind) -> {
                if (supertypes.isA(owner, type)) {
                    out.add(new Found(new WayIn(from, owner + "#<init>", kind), constructing(type)));
                }
            });
        }
        for (Call call : CALLS) {
            if (call.names().contains(name) && (name.equals("<init>")
                    ? owner.equals(call.owner()) : supertypes.isA(owner, call.owner()))) {
                String rule = call.owner() + "#" + name;
                out.add(new Found(new WayIn(from, rule, call.kind()), rule));
            }
        }
    }

    private static void produced(String from, ClassDesc result, Supertypes supertypes,
                                 List<Found> out) {
        if (!result.isClassOrInterface()) {
            return;
        }
        String descriptor = result.descriptorString();
        String internal = descriptor.substring(1, descriptor.length() - 1);
        TYPES.forEach((type, kind) -> {
            if (supertypes.isA(internal, type)) {
                out.add(new Found(new WayIn(from, producing(type), kind), producing(type)));
            }
        });
    }

    private static String isA(String type) {
        return "is a " + type;
    }

    private static String producing(String type) {
        return "an invokedynamic call site producing a " + type;
    }

    private static String constructing(String type) {
        return "a constructor of a " + type;
    }
}
