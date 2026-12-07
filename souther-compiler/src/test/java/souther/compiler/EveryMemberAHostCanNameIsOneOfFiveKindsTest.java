package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.DecoderKind;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.LinkageProjection;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;
import souther.compiler.query.Linkages;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import org.junit.jupiter.api.Test;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.attribute.PermittedSubclassesAttribute;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import javax.lang.model.SourceVersion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a host can name of what this compiler generates — every member that is not private — is
 * one of five kinds, and only five, each with what it does with what it is handed:
 *
 * <ul>
 *   <li>a typed ingress lets in what it is handed as a value of its type;</li>
 *   <li>an untyped ingress reads what it is handed through Raoh;</li>
 *   <li>an internal entry is one no host source can name: a {@code :inside} name, which neither
 *       Java nor Kotlin source can write, or an instance method of a class no host can get an
 *       instance of;</li>
 *   <li>an observation reads or writes out a value the domain holds, and takes no value it would
 *       keep or run the model over;</li>
 *   <li>infrastructure builds or hands out what holds nothing of the host's: a behavior, a codec,
 *       a unit's one value, the check a class makes before it runs.</li>
 * </ul>
 *
 * <p>Asked of one compilation of two modules that between them emit every kind of class there is,
 * so a member a generator gains is named here or this fails, and a kind of class a generator gains
 * is emitted here or this fails. Whether each typed ingress lets in what it is handed is asked by
 * {@link EveryDoorLetsInWhatItIsHandedAsTheRuntimeHoldsItTest}, of each door.
 */
class EveryMemberAHostCanNameIsOneOfFiveKindsTest {

    private static final String SHARED = """
            module shared exposing ( Money, rate )

            data Money = Decimal
                invariant value >= 0.0m

            let rate: Int = 3
            """;

    private static final String DEMO = """
            module demo exposing ( Range, Circle, Square, Empty, Shape, Chain, make, twice, fetch,
                                   use, choose, deep )

            import shared ( Money )

            data Range = { lo: Int, hi: Int, tags: List<String> }
                invariant lo <= hi
            data Circle = { r: Int }
            data Square = { side: Int }
            data Empty
            data Shape = Circle | Square | Empty

            behavior make : (lo: Int, hi: Int) -> Range | Money constructs Range, Money
            let make (lo, hi) =
                if lo <= hi then Range { lo = lo, hi = hi, tags = ["a"] } else Money(1.0m)

            behavior twice : (c: Circle) -> Circle
                constructs Circle
                ensures doubled = value.r == c.r * 2
            let twice (c) = Circle { r = c.r * 2 }

            behavior fetch : (c: Circle) -> Square | Empty
                constructs Square

            behavior use : (c: Circle) -> Square | Empty
                depends on fetch
            let use (c, fetch) = fetch(c)

            behavior choose : (c: Circle, up: Bool) -> Circle
                constructs Circle
            let choose (c, up) = {
                let f = if up then (x) -> x + c.r else (x) -> x + 1
                Circle { r = f(c.r) }
            }

            data Chain = { next: Chain? }

            let depth (c: Chain): Int =
                match c.next with
                    | Some n -> depth(n) + 1
                    | None -> 1

            behavior deep : (c: Chain) -> Circle
                constructs Circle
            let deep (c) = Circle { r = depth(c) }
            """;

    /** The two modules compiled, which the tests of what host source reaches compile against. */
    static final Map<String, ClassFileImage> CLASSES =
            Compiler.compileModules(List.of(SHARED, DEMO));

    /** What a member is, as far as its kind is asked. */
    private record Member(String owner, String name, String descriptor, Set<AccessFlag> flags,
                          boolean method) {

        boolean isStatic() {
            return flags.contains(AccessFlag.STATIC);
        }

        boolean takesNothing() {
            return method && descriptor.startsWith("()");
        }

        /** The member as a record of the compiler names it: its class, name and descriptor. */
        String key() {
            return owner + "." + name + descriptor;
        }

        @Override
        public String toString() {
            return owner + (method ? "." : "#") + name + descriptor + " " + flags;
        }
    }

    private enum Kind { TYPED_INGRESS, UNTYPED_INGRESS, INTERNAL, OBSERVATION, INFRASTRUCTURE }

    /** One kind of member of one kind of class, and why it is that kind. */
    private record Row(Class<? extends GeneratedClass> of, Predicate<Member> matches, Kind kind,
                       String why) {}

    private static Predicate<Member> named(String name) {
        return m -> m.name().equals(name);
    }

    private static final Predicate<Member> INSIDE = m -> m.name().endsWith(":inside");

    private static final Predicate<Member> CLASS_INIT = named("<clinit>");

    private static final Predicate<Member> OBJECT_METHODS = m -> m.method()
            && Set.of("equals(Ljava/lang/Object;)Z", "hashCode()I", "toString()Ljava/lang/String;")
            .contains(m.name() + m.descriptor());

    /**
     * What this compiler records of the two modules' declarations: what another module's classes
     * call each member by, so a row names the members its record says there are and no member is
     * of a kind for its shape alone.
     */
    private record Recorded(Set<String> constructions, Set<String> fields, Set<String> ordered,
                            Set<String> units, Set<String> factories, Set<String> applies,
                            Set<String> implementations, Set<String> bridgeValues,
                            Set<String> published) {

        static Recorded of(List<String> sources, List<String> modules) {
            Compilation compiled = ACompiledModel.compiles(
                    Compilation.ofSources(sources, ModulePath.of(Map.of())));
            Recorded out = new Recorded(new TreeSet<>(), new TreeSet<>(), new TreeSet<>(),
                    new TreeSet<>(), new TreeSet<>(), new TreeSet<>(), new TreeSet<>(),
                    new TreeSet<>(), new TreeSet<>());
            for (String module : modules) {
                for (LinkageProjection each : compiled.db().ask(new Linkages.Provided(module))
                        .value().provides().values()) {
                    out.add(each);
                }
            }
            return out;
        }

        private void add(LinkageProjection projection) {
            switch (projection) {
                case LinkageProjection.Data data -> {
                    TypeSymbol type = TypeSymbols.declared(data.key());
                    String owner = SoutherJvmAbi.nameOf(new GeneratedClass.Value(type)).binaryName();
                    data.construction().ifPresent(entry -> constructions.add(key(entry)));
                    for (LinkageProjection.Field field : data.fields()) {
                        fields.add(owner + "." + SoutherJvmAbi.fieldName(field.name()) + "()");
                    }
                    data.order().ifPresent(_ -> ordered.add(owner));
                    if (data.form() == LinkageProjection.Form.UNIT) {
                        units.add(owner);
                    }
                    factories.add(SoutherJvmAbi.factoryOf(type));
                }
                case LinkageProjection.Behavior behavior -> {
                    applies.add(key(behavior.apply()));
                    behavior.construction().ifPresent(built -> {
                        String implementation = binary(built.implementationClass());
                        implementations.add(implementation + ".<init>" + built.constructor());
                        implementations.add(key(built.erasedApply()));
                        implementations.add(implementation + "." + behavior.apply().method()
                                + behavior.apply().descriptor());
                    });
                    for (LinkageProjection.Bridged bridged : behavior.answeredThrough()) {
                        bridgeValues.add(binary(bridged.bridgeClass()) + ".value"
                                + bridged.value());
                    }
                }
                case LinkageProjection.Value value -> published.add(key(value.entry()));
                default -> { }
            }
        }

        private static String key(LinkageProjection.Invocation entry) {
            return binary(entry.ownerClass()) + "." + entry.method() + entry.descriptor();
        }

        private static String binary(ClassDesc cls) {
            String descriptor = cls.descriptorString();
            return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
        }
    }

    private static final Recorded RECORDED = Recorded.of(List.of(SHARED, DEMO),
            List.of("shared", "demo"));

    private static final Set<String> CODEC_FACTORIES = Arrays.stream(
            SoutherJvmAbi.CodecFactory.values()).map(SoutherJvmAbi.CodecFactory::method)
            .collect(Collectors.toSet());

    private static final List<Row> ROWS = List.of(
            // Every class.
            new Row(GeneratedClass.class, CLASS_INIT, Kind.INFRASTRUCTURE,
                    "checks the libraries the class runs on, and makes a shared instance"),
            new Row(GeneratedClass.class, INSIDE, Kind.INTERNAL,
                    "a domain's entry, which no host source can name"),
            // A declared type and a bridge case.
            new Row(GeneratedClass.Value.class, m -> RECORDED.constructions().contains(m.key()),
                    Kind.TYPED_INGRESS, "lets in each field and runs the invariants"),
            new Row(GeneratedClass.Value.class, OBJECT_METHODS, Kind.OBSERVATION,
                    "compares or prints the value"),
            new Row(GeneratedClass.Value.class,
                    named("compareTo").and(m -> RECORDED.ordered().contains(m.owner())),
                    Kind.OBSERVATION, "orders the value as its type is ordered"),
            new Row(GeneratedClass.Value.class, m -> m.takesNothing() && !m.isStatic()
                    && RECORDED.fields().contains(m.owner() + "." + m.name() + "()"),
                    Kind.OBSERVATION, "reads a field"),
            new Row(GeneratedClass.Value.class,
                    named("INSTANCE").and(m -> RECORDED.units().contains(m.owner())),
                    Kind.INFRASTRUCTURE, "a unit's one value"),
            new Row(GeneratedClass.BridgeCase.class, named("<init>"), Kind.TYPED_INGRESS,
                    "lets in the member it holds"),
            new Row(GeneratedClass.BridgeCase.class,
                    OBJECT_METHODS.or(m -> RECORDED.bridgeValues().contains(m.key())),
                    Kind.OBSERVATION, "compares, prints or reads the member"),
            // A behavior.
            new Row(GeneratedClass.BehaviorInterface.class,
                    named("of").or(named("bind")).and(Member::isStatic), Kind.INFRASTRUCTURE,
                    "builds the implementation of the behaviors it is handed, whose answers are"
                            + " let in where they are called"),
            new Row(GeneratedClass.BehaviorInterface.class,
                    m -> RECORDED.applies().contains(m.key()), Kind.TYPED_INGRESS,
                    "an implementation lets in what it is handed; what Java answers an injected"
                            + " behavior with is let in where it is called"),
            new Row(GeneratedClass.BehaviorInterface.class, named("<init>"), Kind.INFRASTRUCTURE,
                    "the constructor a Java implementation of an injected behavior calls"),
            new Row(GeneratedClass.BehaviorInterface.class,
                    m -> RECORDED.factories().contains(m.name()) && !m.takesNothing(),
                    Kind.TYPED_INGRESS, "builds a declared output through its __construct"),
            new Row(GeneratedClass.BehaviorInterface.class,
                    m -> RECORDED.factories().contains(m.name()) && m.takesNothing(),
                    Kind.INFRASTRUCTURE, "hands out a unit's one value"),
            new Row(GeneratedClass.BehaviorImpl.class,
                    m -> m.name().equals("<init>") && RECORDED.implementations().contains(m.key()),
                    Kind.INFRASTRUCTURE, "takes the behaviors it depends on, whose answers are let"
                            + " in where they are called"),
            new Row(GeneratedClass.BehaviorImpl.class,
                    m -> m.name().equals("apply") && RECORDED.implementations().contains(m.key()),
                    Kind.TYPED_INGRESS, "lets in what it is handed"),
            // Codecs.
            new Row(GeneratedClass.Codec.class, m -> m.isStatic() && m.takesNothing()
                    && CODEC_FACTORIES.contains(m.name()), Kind.INFRASTRUCTURE,
                    "hands out a codec"),
            new Row(GeneratedClass.Decoder.class, named("decode"), Kind.UNTYPED_INGRESS,
                    "reads through Raoh"),
            new Row(GeneratedClass.Decoder.class, named("INSTANCE"), Kind.INFRASTRUCTURE,
                    "the decoder's one instance"),
            new Row(GeneratedClass.Encoder.class, named("encode"), Kind.OBSERVATION,
                    "writes out a value of a class no host can make"),
            new Row(GeneratedClass.Encoder.class, named("INSTANCE"), Kind.INFRASTRUCTURE,
                    "the encoder's one instance"),
            // What a module publishes.
            new Row(GeneratedClass.Values.class, m -> RECORDED.published().contains(m.key()),
                    Kind.OBSERVATION, "answers a published value"),
            // A lambda is applied by its own instance, which no host can get.
            new Row(GeneratedClass.Lambda.class, named("apply").and(m -> !m.isStatic()),
                    Kind.INTERNAL, "an instance method of a class with no constructor a host can"
                            + " call and no static member but its entry"));

    /** Why each kind of member a host hands a typed value to is one: the doors
     *  {@link EveryDoorLetsInWhatItIsHandedAsTheRuntimeHoldsItTest} walks. */
    static Set<String> typedIngress() {
        Set<String> out = new TreeSet<>();
        for (Row row : ROWS) {
            if (row.kind() == Kind.TYPED_INGRESS) {
                out.add(row.why());
            }
        }
        return out;
    }

    /** The kind of each class the two modules emit, by its binary name. */
    private static Map<String, Class<? extends GeneratedClass>> kinds() {
        List<GeneratedClass> possible = new ArrayList<>();
        for (String module : List.of("shared", "demo")) {
            possible.addAll(List.of(new GeneratedClass.Behaviors(module),
                    new GeneratedClass.Helpers(module), new GeneratedClass.Values(module),
                    new GeneratedClass.ModuleDeclarations(module)));
            for (int id = 0; id < 16; id++) {
                possible.add(new GeneratedClass.Lambda(module, id));
            }
        }
        for (TypeSymbol type : List.of(declared("shared", "Money"), declared("demo", "Range"),
                declared("demo", "Circle"), declared("demo", "Square"), declared("demo", "Empty"),
                declared("demo", "Shape"), declared("demo", "Chain"))) {
            GeneratedClass.Value value = new GeneratedClass.Value(type);
            possible.addAll(List.of(value, new GeneratedClass.Encoder(value),
                    new GeneratedClass.Codec(value), new GeneratedClass.Ctfe(value)));
            for (DecoderKind kind : DecoderKind.values()) {
                possible.add(new GeneratedClass.Decoder(value, kind));
            }
            possible.add(new GeneratedClass.BridgeCase("demo", type));
        }
        possible.add(new GeneratedClass.BridgeCase("demo", TypeSymbol.primitive("String")));
        for (String behavior : List.of("make", "twice", "fetch", "use", "choose", "deep")) {
            GeneratedClass.BehaviorInterface declared =
                    new GeneratedClass.BehaviorInterface("demo", behavior);
            GeneratedClass.BehaviorResult result = new GeneratedClass.BehaviorResult("demo", behavior);
            possible.addAll(List.of(declared, new GeneratedClass.BehaviorImpl("demo", behavior),
                    result, new GeneratedClass.Encoder(result), new GeneratedClass.Codec(result),
                    new GeneratedClass.Ensures(declared)));
        }
        Map<String, Class<? extends GeneratedClass>> out = new LinkedHashMap<>();
        for (GeneratedClass each : possible) {
            out.put(SoutherJvmAbi.nameOf(each).binaryName(), each.getClass());
        }
        return out;
    }

    private static TypeSymbol declared(String module, String type) {
        return TypeSymbols.declared(new TypeKey(module, type));
    }

    /**
     * Every kind of class there is, but the stand-in for an injected behavior: that is defined into
     * a run that answers for one, and is not emitted with a module.
     */
    @Test
    void theModulesEmitEveryKindOfClass() {
        Map<String, Class<? extends GeneratedClass>> kinds = kinds();
        Set<String> unaccounted = new TreeSet<>(CLASSES.keySet());
        unaccounted.removeAll(kinds.keySet());
        assertEquals(Set.of(), unaccounted, "classes emitted of no kind this test names");

        Set<Class<?>> emitted = CLASSES.keySet().stream().map(kinds::get).collect(Collectors.toSet());
        Set<Class<?>> every = new HashSet<>();
        for (Class<?> each : GeneratedClass.class.getPermittedSubclasses()) {
            every.addAll(each.isInterface() ? Arrays.asList(each.getPermittedSubclasses())
                    : List.of(each));
        }
        every.remove(GeneratedClass.BehaviorStandIn.class);
        Set<Class<?>> missing = new HashSet<>(every);
        missing.removeAll(emitted);
        assertEquals(Set.of(), missing, "kinds of class the fixture does not emit");
    }

    @Test
    void everyMemberAHostCanNameIsOneOfFiveKinds() {
        Map<String, Class<? extends GeneratedClass>> kinds = kinds();
        List<String> unnamed = new ArrayList<>();
        List<String> twice = new ArrayList<>();
        CLASSES.forEach((name, image) -> {
            Class<? extends GeneratedClass> kind = kinds.get(name);
            for (Member member : membersAHostCanName(name, image)) {
                List<Row> rows = ROWS.stream()
                        .filter(r -> r.of() == GeneratedClass.class || r.of() == kind)
                        .filter(r -> r.matches().test(member))
                        .toList();
                if (rows.isEmpty()) {
                    unnamed.add(kind.getSimpleName() + " " + member);
                } else if (rows.size() > 1) {
                    twice.add(member + " " + rows.stream().map(Row::why).toList());
                }
            }
        });
        assertEquals(List.of(), unnamed, "members a host can name that are of none of the kinds");
        assertEquals(List.of(), twice, "members of more than one kind");
    }

    /** An entry named {@code :inside} is public, so the generated code of any module reaches it,
     *  synthetic, and a name no Java source writes. */
    @Test
    void aDomainsEntryIsSyntheticAndNoIdentifier() {
        CLASSES.forEach((name, image) -> {
            for (Member member : membersAHostCanName(name, image)) {
                if (INSIDE.test(member)) {
                    assertTrue(member.flags().contains(AccessFlag.SYNTHETIC), member::toString);
                    assertTrue(!SourceVersion.isIdentifier(member.name()), member::toString);
                }
            }
        });
    }

    /** A class whose instance methods are internal entries has no way for a host to get one: every
     *  constructor is private, and every static member but the class's check is a domain's entry. */
    @Test
    void noHostGetsAnInstanceOfALambda() {
        Map<String, Class<? extends GeneratedClass>> kinds = kinds();
        CLASSES.forEach((name, image) -> {
            if (kinds.get(name) != GeneratedClass.Lambda.class) {
                return;
            }
            for (Member member : membersAHostCanName(name, image)) {
                assertTrue(!member.name().equals("<init>"), member::toString);
                if (member.isStatic()) {
                    assertTrue(INSIDE.or(CLASS_INIT).test(member), member::toString);
                }
            }
        });
    }

    /**
     * A sealed class this compiler emits is closed all the way down: what it permits is final, or
     * sealed and closed in turn. That is what lets the runtime keep a value of a sealed carrier as
     * the host handed it: no host class can be one.
     */
    @Test
    void aSealedClassThisCompilerEmitsIsClosedAllTheWayDown() {
        Map<String, ClassModel> models = new LinkedHashMap<>();
        CLASSES.forEach((name, image) -> models.put(name, ClassFile.of().parse(image.bytes())));
        int sealed = 0;
        for (ClassModel model : models.values()) {
            for (ClassEntry permitted : model.findAttribute(Attributes.permittedSubclasses())
                    .map(PermittedSubclassesAttribute::permittedSubclasses).orElse(List.of())) {
                sealed++;
                ClassModel sub = models.get(permitted.asInternalName().replace('/', '.'));
                assertTrue(sub != null, permitted.asInternalName() + " is not among the classes");
                boolean isFinal = sub.flags().has(AccessFlag.FINAL);
                boolean isSealed = sub.findAttribute(Attributes.permittedSubclasses()).isPresent();
                assertTrue(isFinal || isSealed, sub.thisClass().asInternalName());
            }
        }
        assertTrue(sealed > 0, "the fixture emits no sealed class");
    }

    private static List<Member> membersAHostCanName(String owner, ClassFileImage image) {
        List<Member> out = new ArrayList<>();
        ClassModel model = ClassFile.of().parse(image.bytes());
        for (MethodModel m : model.methods()) {
            if (!m.flags().has(AccessFlag.PRIVATE)) {
                out.add(new Member(owner, m.methodName().stringValue(),
                        m.methodType().stringValue(), m.flags().flags(), true));
            }
        }
        for (FieldModel f : model.fields()) {
            if (!f.flags().has(AccessFlag.PRIVATE)) {
                out.add(new Member(owner, f.fieldName().stringValue(),
                        f.fieldType().stringValue(), f.flags().flags(), false));
            }
        }
        return out;
    }
}
