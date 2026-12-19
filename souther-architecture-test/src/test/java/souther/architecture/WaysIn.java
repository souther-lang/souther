package souther.architecture;

import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.InvokeDynamicEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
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
 * being one; and the bytes a loader of this repository's own defines come from a module path or are
 * a class file image, so a class that is a module path is a way in too, and so is every call that
 * makes one or makes an image. Each of these is a relation between types, and is read as one: a
 * class is a loader when a loader is among its supertypes, not when it names one as its superclass,
 * and a call is a way in when its owner is a subtype of the type whose member it is.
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

    /** A call that is a way in: a member of {@code owner}, or of a subtype of it, named one of
     *  {@code names}. */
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
            new Call("java/net/URLClassLoader", Set.of("<init>", "newInstance"),
                    Kind.CLASS_LOADING),
            new Call("java/lang/ModuleLayer", Set.of("defineModules",
                    "defineModulesWithOneLoader", "defineModulesWithManyLoaders"),
                    Kind.CLASS_LOADING),
            new Call(MODULE_PATH, Set.of("ofClassPath", "ofCompileClassPath", "of"),
                    Kind.CLASS_LOADING),
            new Call("souther/compiler/jvm/ClassFileImage", Set.of("of"), Kind.CLASS_LOADING));

    /**
     * The types a class is a way in by being one of: a loader runs whatever bytes it is handed, and
     * a module path's bytes are what compile-time code runs. A lambda or a method reference that
     * makes one is a class of it too, so an {@code invokedynamic} call site producing one is read
     * the same way.
     */
    private static final Map<String, Kind> TYPES = Map.of(
            "java/lang/ClassLoader", Kind.CLASS_LOADING,
            MODULE_PATH, Kind.CLASS_LOADING);

    /** Every way in {@code classes} take, with types read through {@code supertypes}. */
    static Set<WayIn> in(List<ClassModel> classes, Supertypes supertypes) {
        Set<WayIn> out = new TreeSet<>(Comparator.comparing(WayIn::toString));
        for (ClassModel each : classes) {
            String from = each.thisClass().asInternalName();
            TYPES.forEach((type, kind) -> {
                if (!from.equals(type) && supertypes.isA(from, type)) {
                    out.add(new WayIn(from, "is a " + type, kind));
                }
            });
            for (PoolEntry entry : each.constantPool()) {
                if (entry instanceof MemberRefEntry member) {
                    called(from, member, supertypes, out);
                } else if (entry instanceof InvokeDynamicEntry site) {
                    made(from, site.typeSymbol().returnType(), supertypes, out);
                }
            }
        }
        return out;
    }

    /**
     * A constructor is its own class's, so {@code new} of a subtype is not a call of the type's
     * constructor. It makes one of the type, though, and making a loader or a path is a way in
     * wherever it is done — save where a class of the type calls its own supertype's constructor,
     * which is how it is made and not another one being made.
     */
    private static void called(String from, MemberRefEntry member, Supertypes supertypes,
                               Set<WayIn> out) {
        String owner = member.owner().asInternalName();
        String name = member.name().stringValue();
        if (name.equals("<init>") && !supertypes.isA(from, owner)) {
            TYPES.forEach((type, kind) -> {
                if (supertypes.isA(owner, type)) {
                    out.add(new WayIn(from, owner + "#<init>", kind));
                }
            });
        }
        for (Call call : CALLS) {
            if (call.names().contains(name) && (name.equals("<init>")
                    ? owner.equals(call.owner()) : supertypes.isA(owner, call.owner()))) {
                out.add(new WayIn(from, call.owner() + "#" + name, call.kind()));
            }
        }
    }

    private static void made(String from, ClassDesc produced, Supertypes supertypes,
                             Set<WayIn> out) {
        if (!produced.isClassOrInterface()) {
            return;
        }
        String made = produced.descriptorString();
        String internal = made.substring(1, made.length() - 1);
        TYPES.forEach((type, kind) -> {
            if (supertypes.isA(internal, type)) {
                out.add(new WayIn(from, "an invokedynamic call site producing a " + type, kind));
            }
        });
    }
}
