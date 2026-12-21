package souther.compiler;

import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.Attributes;
import java.lang.classfile.attribute.InnerClassInfo;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A generated class file says, of every class it names that is a member of another, what that
 * class is a member of, under what name and with what modifiers — whoever generated the member:
 * this module, a module it imports, the runtime or the platform. The Java Virtual Machine
 * Specification asks it of every class file in its account of the {@code InnerClasses} attribute,
 * and a reader that has only the one file, a compiler or a tool, has nothing else to learn it from.
 *
 * <p>What a class is a member of is asked here of the class itself, loaded, which answers from its
 * own file; what is held to that is every other file that names it.
 */
class AClassFileSaysWhatEveryMemberTypeItNamesIsTest {

    /** A behavior answering a union of a data, a unit and a primitive, beside one Java supplies. */
    private static final String ONE_MODULE = """
            module demo

            data Admit = { n: Int }
            data Refused
            data Id = String

            behavior find : (id: Id) -> Admit

            behavior admit : (n: Int) -> Admit | Refused | String
                constructs Admit
            let admit (n) =
                if n > 1 then Admit { n = n } else if n > 0 then "one" else Refused

            behavior result : (id: Id) -> Admit | Refused depends on find
            let result (id, find) = {
                let found = find(id)
                if found.n > 0 then found else Refused
            }
            """;

    private static final String INVENTORY = """
            module inv exposing ( Sku, Allocated, Shortage, allocate )
            data Sku = String
            data Allocated = { sku: Sku }
            data Shortage = { sku: Sku }
            behavior allocate : (sku: Sku) -> Allocated | Shortage
                constructs Allocated, Shortage
            let allocate (sku) =
                if String.length(sku.value) > 0 then Allocated { sku = sku } else Shortage { sku = sku }
            """;

    private static final String SHIPPING = """
            module ship exposing ( Shipped, allocateAndShip : Shipped | Shortage )
            import inv ( Sku, Allocated, Shortage, allocate )
            data Shipped = { sku: Sku }
            behavior instruct : (a: Allocated) -> Shipped
                constructs Shipped
            let instruct (a) = Shipped { sku = a.sku }
            behavior allocateAndShip = allocate >-> instruct
            """;

    /** A behavior of two inputs that Java supplies and one Souther writes on it, each answering a
     *  union. */
    private static final String RATES = """
            module rates exposing ( Rate, NoRate, quoted, settled )
            data Rate = { n: Int }
            data NoRate
            behavior quoted : (a: Int, b: Int) -> Rate | NoRate
            behavior settled : (a: Int, b: Int) -> Rate | NoRate
                constructs Rate
                depends on quoted
            let settled (a, b, quoted) = if a > b then Rate { n = a } else quoted(a, b)
            """;

    /** Which holds both, the one as the base Java extends and the other as its interface, and
     *  matches on the union each answers. */
    private static final String DESK = """
            module desk exposing ( Priced, price )
            import rates ( Rate, NoRate, quoted, settled )
            data Priced = { n: Int }
            behavior price : (a: Int) -> Priced
                constructs Priced
                depends on quoted, settled
            let price (a, quoted, settled) = {
                let q = quoted(a, 1)
                let s = settled(a, 2)
                let first = match q with
                    | Rate as r -> r.n
                    | NoRate -> 0
                let second = match s with
                    | Rate as r -> r.n
                    | NoRate -> 0
                Priced { n = first + second }
            }
            """;

    @Test
    void andSoIsAMemberTypeAnotherModuleDeclares() throws Exception {
        Map<String, ClassFileImage> classes = Compiler.compileModules(List.of(RATES, DESK));
        assertEquals(List.of(), unsaid(classes));
        // The control: a class of `desk` does name member types `rates` declares, of both kinds.
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        List<String> named = new ArrayList<>();
        for (Map.Entry<String, ClassFileImage> file : classes.entrySet()) {
            if (file.getKey().startsWith("desk.")) {
                for (Class<?> each : namedBy(ClassFile.of().parse(file.getValue().bytes()), loader)) {
                    if (each.getDeclaringClass() != null && each.getName().startsWith("rates.")) {
                        named.add(Modifier.toString(each.getModifiers()
                                        & (Modifier.classModifiers() | Modifier.INTERFACE))
                                + " " + each.getCanonicalName());
                    }
                }
            }
        }
        // Each is held in a field as what Java may hand over for it. An answer is let in as soon as
        // it is handed back, and what is let in is held as an Object, so no class of desk names a
        // union either answers.
        assertEquals(Set.of(
                        "public abstract static rates.$Behavior.Quoted",
                        "public abstract static interface rates.$Behavior.Settled"),
                Set.copyOf(named));
    }

    @Test
    void everyMemberTypeAModulesClassesNameIsSaidInTheFileThatNamesIt() throws Exception {
        assertEquals(List.of(), unsaid(Compiler.compile(ONE_MODULE)));
    }

    @Test
    void andSoIsOneAnotherModuleDeclares() throws Exception {
        assertEquals(List.of(), unsaid(Compiler.compileModules(List.of(INVENTORY, SHIPPING))));
    }

    /** The control: these models do name member types, of this compiler's and of the platform's. */
    @Test
    void andTheModelsNameMemberTypesOfEveryOrigin() throws Exception {
        Map<String, Class<?>> named = new LinkedHashMap<>();
        Map<String, ClassFileImage> classes = Compiler.compileModules(List.of(INVENTORY, SHIPPING));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        for (ClassFileImage image : classes.values()) {
            for (Class<?> each : namedBy(ClassFile.of().parse(image.bytes()), loader)) {
                if (each.getDeclaringClass() != null) {
                    named.put(each.getName(), each);
                }
            }
        }
        assertTrue(named.keySet().stream().anyMatch(n -> n.startsWith("inv.")), named.keySet().toString());
        assertTrue(named.keySet().stream().anyMatch(n -> n.startsWith("souther.runtime.")),
                named.keySet().toString());
    }

    /** Each member type a class of {@code classes} names and does not say all of, as a line. */
    private List<String> unsaid(Map<String, ClassFileImage> classes) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        List<String> unsaid = new ArrayList<>();
        for (Map.Entry<String, ClassFileImage> file : classes.entrySet()) {
            ClassModel model = ClassFile.of().parse(file.getValue().bytes());
            Map<String, String> said = new LinkedHashMap<>();
            model.findAttribute(Attributes.innerClasses()).ifPresent(attribute -> {
                for (InnerClassInfo info : attribute.classes()) {
                    said.put(info.innerClass().asInternalName().replace('/', '.'), written(
                            info.outerClass().map(c -> c.asInternalName().replace('/', '.')),
                            info.innerName().map(n -> n.stringValue()), info.flagsMask()));
                }
            });
            for (Class<?> named : namedBy(model, loader)) {
                for (Class<?> each = named; each != null && each.getEnclosingClass() != null;
                     each = each.getDeclaringClass()) {
                    String expected = written(
                            Optional.ofNullable(each.getDeclaringClass()).map(Class::getName),
                            each.isAnonymousClass() ? Optional.empty()
                                    : Optional.of(each.getSimpleName()),
                            each.getModifiers());
                    if (!expected.equals(said.get(each.getName()))) {
                        unsaid.add(file.getKey() + " names " + each.getName() + ", which is "
                                + expected + ", and says " + said.get(each.getName()));
                    }
                }
            }
        }
        return unsaid;
    }

    private static String written(Optional<String> outer, Optional<String> name, int flags) {
        return name.orElse("a class with no name") + " of " + outer.orElse("no class")
                + " with modifiers " + Integer.toHexString(flags);
    }

    /** Every class {@code model}'s constant pool names, loaded and not initialized. */
    private static List<Class<?>> namedBy(ClassModel model, ClassLoader loader)
            throws ClassNotFoundException {
        List<Class<?>> named = new ArrayList<>();
        for (PoolEntry entry : model.constantPool()) {
            if (entry instanceof ClassEntry c) {
                ClassDesc desc = c.asSymbol();
                while (desc.isArray()) {
                    desc = desc.componentType();
                }
                if (!desc.isPrimitive()) {
                    String name = desc.packageName().isEmpty() ? desc.displayName()
                            : desc.descriptorString().substring(1,
                                    desc.descriptorString().length() - 1).replace('/', '.');
                    named.add(Class.forName(name, false, loader));
                }
            }
        }
        return named;
    }
}
