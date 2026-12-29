package souther.compiler.jvm;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import souther.compiler.types.LanguageCaseId;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeKey;

/**
 * The JVM backend's physical representation of a Souther identity: what a class is called, and what
 * a case is called where a generated class and souther-runtime pass one between them. The one place
 * that maps a Souther identity to a physical one, and the one place the suffixes and the
 * capitalization exist.
 *
 * <p>Two answers and not one. {@link #nameOf} says what a class is called; {@link #caseTokenOf} says
 * what a case is called on the wire between generated code and the runtime. They are different
 * questions and may give different answers for one identity — a declaration the runtime ships an
 * implementation for is a class in the package that ships it, while what it is a case *of* is the
 * declaration itself. Written as two methods so that neither can be reached for in place of the
 * other.
 *
 * <p>{@link #nameOf} is a switch expression over a sealed interface with no default, so a generated
 * class this ABI has no answer for is a compile error rather than a name assembled somewhere else.
 * Adding a kind of emitted class and forgetting to say what it is called is the shape that cannot
 * happen here.
 *
 * <p>A name this ABI makes up is one no declaration can have: every such name holds a {@code $},
 * which a Souther name never does, so what a module declares and what is generated beside it are
 * never one class. The mapping is still not injective, and is not meant to be: behaviors
 * {@code bill} and {@code Bill} both capitalize to {@code m.$Behavior$Bill}. That they collide is a
 * fact about this ABI and is refused where a module is checked ({@link JvmClassNames}), not hidden
 * here.
 */
public final class SoutherJvmAbi {

    private SoutherJvmAbi() {}

    /**
     * The language declarations souther-runtime ships an implementation for by hand.
     *
     * <p>Whose classification this is, said here rather than beside the declarations. That
     * {@code RoundingMode} is provided rather than generated is a fact about this backend: the
     * library declares it, and what represents it is the answer a backend gives — another one may
     * generate it and be no less right (ADR-0087, amended).
     *
     * <p>A language declaration missing from here is one nothing would emit classes for, which is a
     * fault in this compiler and is held by
     * {@code EveryLanguageDeclarationHasAJvmImplementationTest}.
     */
    private static final Map<TypeKey, JvmClassName> PROVIDED_BY_THE_RUNTIME = provided(
            "souther.decimal", "souther.runtime",
            "RoundingMode",
            "HALF_UP", "HALF_EVEN", "HALF_DOWN", "UP", "DOWN", "CEILING", "FLOOR");

    /**
     * And the classes the runtime ships for the language's own cases.
     *
     * <p>A separate table because they are a separate kind of declaration: no source declares
     * {@code DivisionByZero}, so there is no address for one and nothing to key it by but the case
     * itself. {@code Some} and {@code None} are absent and stay absent — an {@code Option} match
     * dispatches on the runtime's {@code Option} classes and never on the arm's own name, so there
     * is no class for either to be called.
     */
    private static final Map<LanguageCaseId, JvmClassName> SHIPPED_LANGUAGE_CASES = Map.of(
            LanguageCaseId.DIVISION_BY_ZERO, new JvmClassName("souther.runtime.DivisionByZero"),
            LanguageCaseId.NOT_A_NUMBER, new JvmClassName("souther.runtime.NotANumber"),
            LanguageCaseId.NOT_A_DATE, new JvmClassName("souther.runtime.NotADate"),
            LanguageCaseId.NOT_A_TIME, new JvmClassName("souther.runtime.NotATime"),
            LanguageCaseId.NOT_WHOLE, new JvmClassName("souther.runtime.NotWhole"),
            LanguageCaseId.NOT_A_FINITE_DECIMAL,
            new JvmClassName("souther.runtime.NotAFiniteDecimal"));

    /** The same tables read backwards, for a class name arriving from outside. */
    private static final Map<String, TypeKey> DECLARED_BY_THE_RUNTIME_CLASS = inverse();

    private static Map<TypeKey, JvmClassName> provided(String declaredIn, String shippedIn,
                                                       String... names) {
        Map<TypeKey, JvmClassName> out = new LinkedHashMap<>();
        for (String name : names) {
            out.put(new TypeKey(declaredIn, name), new JvmClassName(shippedIn + "." + name));
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<String, TypeKey> inverse() {
        Map<String, TypeKey> out = new LinkedHashMap<>();
        for (Map.Entry<TypeKey, JvmClassName> e : PROVIDED_BY_THE_RUNTIME.entrySet()) {
            TypeKey already = out.put(e.getValue().binaryName(), e.getKey());
            if (already != null) {
                throw new IllegalStateException("two declarations are shipped as `"
                        + e.getValue().binaryName() + "`: " + already + " and " + e.getKey());
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /** Those, by the address the library declares each one under. */
    public static Set<TypeKey> providedByTheRuntime() {
        return PROVIDED_BY_THE_RUNTIME.keySet();
    }

    /**
     * What a declaration the language itself gives is called on the JVM.
     *
     * <p>The other half of {@link #nameOf}, for the declarations no module of a compilation makes
     * and no emission produces. The mapping happens to be the identity today — the namespace those
     * declarations are addressed under is the package souther-runtime ships them in — and that is a
     * coincidence of one backend and not a property of the name. Said here so that a second backend
     * answers the same question in its own ABI rather than reading a Souther identity as a class.
     *
     * @throws IllegalStateException where {@code name} is not one of the language's own
     */
    public static JvmClassName nameOfLanguageDeclaration(TypeSymbol name) {
        JvmClassName shipped = shippedClassOf(name);
        if (shipped == null) {
            throw new IllegalStateException(
                    "`" + name + "` is not a declaration this backend ships a class for");
        }
        return shipped;
    }

    /** Whether the runtime ships a class for {@code name} rather than anything generating one. */
    public static boolean providedByTheRuntime(TypeSymbol name) {
        return shippedClassOf(name) != null;
    }

    private static JvmClassName shippedClassOf(TypeSymbol name) {
        return switch (name) {
            case TypeSymbol.AtModule at -> PROVIDED_BY_THE_RUNTIME.get(at.key());
            case TypeSymbol.LanguageCase c -> SHIPPED_LANGUAGE_CASES.get(c.id());
            case TypeSymbol.Primitive _ -> null;
        };
    }

    /**
     * The address a class this backend ships stands for, or null where it ships none of that name.
     *
     * <p>The inverse of the table above and taken from it, so a name written out and read back
     * comes to the same declaration. What it answers is an address and not an identity: whether a
     * declaration is there is the declaration world's to say, the same as for any other class name.
     */
    public static TypeKey declarationShippedAs(String binaryName) {
        return DECLARED_BY_THE_RUNTIME_CLASS.get(binaryName);
    }

    /**
     * What {@code type} is called where a generated class and souther-runtime name a case to each
     * other: the constant an emitted comparison is written against, and the pair a
     * {@code DeclaredCase} is built from.
     *
     * <p>One answer for both, so that a comparison and the case it decides cannot come to disagree.
     * They used to be spelled at their own call sites — one from {@code qualified()} and one from
     * {@code module()} beside {@code name()} — which is two switches over the same question and two
     * places for a case added later to be handled differently.
     *
     * <p>The namespaces here are this backend's protocol and are what old jars were compiled
     * against. A case the language gives has no module, and the pair still has to say something: it
     * says what it has always said. That is a compatibility table and it lives here, which is why
     * the compiler's own model of an identity no longer carries either string.
     */
    public static RuntimeCaseToken caseTokenOf(TypeSymbol type) {
        return switch (type) {
            case TypeSymbol.AtModule at ->
                    new RuntimeCaseToken(at.key().module(), at.key().name());
            case TypeSymbol.Primitive p -> new RuntimeCaseToken("souther", p.name());
            case TypeSymbol.LanguageCase c -> switch (c.id()) {
                case SOME, NONE -> new RuntimeCaseToken("souther", c.name());
                case DIVISION_BY_ZERO, NOT_A_NUMBER, NOT_A_DATE, NOT_A_TIME, NOT_WHOLE,
                     NOT_A_FINITE_DECIMAL ->
                        new RuntimeCaseToken("souther.runtime", c.name());
            };
        };
    }

    /** What {@code generated} is called on the JVM. */
    public static JvmClassName nameOf(GeneratedClass generated) {
        return new JvmClassName(switch (generated) {
            // A declaration the runtime ships is called what it is called there, which is not
            // where the library declares it. Every other value class is its type's own address
            // as Java can write it, the module being the package.
            case GeneratedClass.Value v -> valueClassName(v.type());
            case GeneratedClass.Behaviors b -> packageOf(b.module()) + ".$Behavior";
            case GeneratedClass.BehaviorInterface b -> behaviorClassName(b.module(), b.behavior());
            case GeneratedClass.BehaviorImpl b -> behaviorClassName(b.module(), b.behavior()) + "$Impl";
            case GeneratedClass.BehaviorResult b ->
                    behaviorClassName(b.module(), b.behavior()) + "$Result";
            case GeneratedClass.BridgeCase c ->
                    packageOf(c.emittingModule()) + ".$Case$" + identityOf(c.member());
            case GeneratedClass.Encoder e -> nameOf(e.of()).binaryName() + "$Enc";
            case GeneratedClass.Decoder d -> nameOf(d.of()).binaryName() + switch (d.kind()) {
                case VALUE -> "$Dec";
                case JSON -> "$DecJson";
                case RECORD -> "$DecRecord";
            };
            // The `$` a member's name is written after, and then the member's own name, which
            // begins with one so that no declaration can have it.
            case GeneratedClass.Codec c -> nameOf(c.of()).binaryName() + "$" + CODEC;
            case GeneratedClass.Ctfe c -> nameOf(c.of()).binaryName() + "$Ctfe";
            case GeneratedClass.BehaviorStandIn f -> nameOf(f.of()).binaryName() + "$Fake";
            case GeneratedClass.Ensures e -> nameOf(e.of()).binaryName() + "$Ensures";
            case GeneratedClass.ModuleDeclarations m -> packageOf(m.module()) + ".$Module";
            case GeneratedClass.Helpers h -> packageOf(h.module()) + ".$Fns";
            case GeneratedClass.RowMethods r-> packageOf(r.module()) + ".$Rows";
            case GeneratedClass.Values v -> packageOf(v.module()) + ".$Values";
            case GeneratedClass.Lambda l -> packageOf(l.module()) + ".$Fn" + l.id();
        });
    }

    /** What the member type holding a class's codecs is called in that class. */
    private static final String CODEC = "$Codec";

    /**
     * The methods of a {@link GeneratedClass.Codec}, each answering one codec: what Java code
     * writes after {@code $Codec.}, and what generated code and this compiler's own reading of a
     * loaded class call it by.
     */
    public enum CodecFactory {
        /** The decoder of a value handed over as the language's own values. */
        DECODER("decoder"),
        /** The decoder of a value handed over as JSON. */
        JSON_DECODER("jsonDecoder"),
        /** The decoder of a value handed over as a row of a database. */
        RECORD_DECODER("recordDecoder"),
        /** The encoder. */
        ENCODER("encoder");

        private final String method;

        CodecFactory(String method) {
            this.method = method;
        }

        /** The method's name. */
        public String method() {
            return method;
        }
    }

    /**
     * The words Java source cannot write as a name of any kind: its reserved keywords, {@code _}
     * among them, and its three literals. A class file may hold any of them as a name and the JVM
     * links against it; Java source cannot refer to it, and an annotation processor's
     * {@code Filer} does not make a class whose name has one in it.
     *
     * <p>The words of JLS §3.9 and §3.10.8, and no word a later Java
     * reads as a keyword only where its grammar expects one: those stay names.
     */
    private static final Set<String> NOT_A_JAVA_NAME = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
            "const", "continue", "default", "do", "double", "else", "enum", "extends", "final",
            "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
            "interface", "long", "native", "new", "package", "private", "protected", "public",
            "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while", "_",
            "true", "false", "null");

    /**
     * The words that are a name to Java everywhere but where a type is named: a package and a
     * method may be called {@code record}, and a class may not (JLS §3.8,
     * {@code TypeIdentifier}).
     */
    private static final Set<String> NOT_A_JAVA_TYPE_NAME =
            Set.of("permits", "record", "sealed", "var", "yield");

    /**
     * The names Java keeps a record component off: the no-argument methods of {@code Object},
     * which an accessor of the same name would be a second declaration of, or an override of one
     * that is final (JLS §8.10.1).
     */
    private static final Set<String> NOT_A_RECORD_COMPONENT = Set.of(
            "clone", "finalize", "getClass", "hashCode", "notify", "notifyAll", "toString", "wait");

    /**
     * {@code name} as Java can write it: itself, or with {@code $} after it where {@code kept}
     * says Java keeps the place it stands in off that word.
     *
     * <p>Decided by the name and the place alone, never by what else is declared, so a name is
     * written one way in every compile and by every way of compiling. No name of a model has
     * {@code $} in it, so the name written is no other name's.
     */
    private static String writable(String name, boolean kept) {
        return kept ? name + "$" : name;
    }

    /**
     * What a field of a data is called on its class: the record component, the field behind it and
     * the accessor it is read by, on the class and on the interface of a sum every case of which
     * holds it.
     *
     * <p>The name the model gave it, but for the words Java cannot write as a name and the names
     * it keeps a record component off, which are written with {@code $} after them:
     * {@code hashCode} is read as {@code hashCode$()} and {@code class} as {@code class$()}. This
     * is the class's name for the field and nothing else's: what a model reads, what a codec
     * writes as a key and what a message quotes is the name the model gave.
     */
    public static String fieldName(String field) {
        return writable(field,
                NOT_A_JAVA_NAME.contains(field) || NOT_A_RECORD_COMPONENT.contains(field));
    }

    /**
     * What the class of a type a model calls {@code type} is called in its package. The name of
     * the class and of nothing done to it: an operation on the type is named for itself
     * ({@link #factoryOf}, {@link CodecFactory}).
     */
    public static String typeName(String type) {
        return writable(type,
                NOT_A_JAVA_NAME.contains(type) || NOT_A_JAVA_TYPE_NAME.contains(type));
    }

    /**
     * The package the classes of {@code module} are in: the module's name, each part of it written
     * as Java can write a part of a package's name.
     */
    public static String packageOf(String module) {
        return eachPart(module, part -> writable(part, NOT_A_JAVA_NAME.contains(part)));
    }

    /**
     * The module whose classes are in {@code packageName}, which is {@link #packageOf} read
     * backwards. It says nothing about whether there is such a module.
     */
    public static String moduleIn(String packageName) {
        return eachPart(packageName, part -> part.endsWith("$")
                && NOT_A_JAVA_NAME.contains(part.substring(0, part.length() - 1))
                ? part.substring(0, part.length() - 1) : part);
    }

    /**
     * {@code dotted} with each of its parts as {@code written} gives it, and {@code dotted} itself
     * where no part is given otherwise — which is every name but the few that hold a word Java
     * keeps, and a class is named far more often than a module is declared.
     */
    private static String eachPart(String dotted, UnaryOperator<String> written) {
        StringBuilder out = null;
        for (int start = 0; ; ) {
            int dot = dotted.indexOf('.', start);
            String part = dotted.substring(start, dot < 0 ? dotted.length() : dot);
            String as = written.apply(part);
            if (out == null && !as.equals(part)) {
                out = new StringBuilder(dotted.length() + 4).append(dotted, 0, start);
            }
            if (out != null) {
                out.append(as);
            }
            if (dot < 0) {
                return out == null ? dotted : out.toString();
            }
            if (out != null) {
                out.append('.');
            }
            start = dot + 1;
        }
    }

    /**
     * A generated class as a member type of another: the class it is a member of and the name it
     * has there, which is what Java code writes after that class's name.
     */
    public record Member(JvmClassName of, String name) {}

    /**
     * What {@code generated} is a member type of and under what name, or null where it is a class
     * of its package and no other's member. A behavior's class is a member of the module's
     * {@link GeneratedClass.Behaviors}, and the union it answers with a member of that class.
     *
     * <p>Only what Java code is to name is a member. Every other class beside a behavior's carries
     * that class's name before its own and is a class of the package all the same.
     */
    public static Member memberOf(GeneratedClass generated) {
        return switch (generated) {
            case GeneratedClass.BehaviorInterface b -> new Member(
                    nameOf(new GeneratedClass.Behaviors(b.module())), capitalized(b.behavior()));
            case GeneratedClass.BehaviorResult b -> new Member(
                    nameOf(new GeneratedClass.BehaviorInterface(b.module(), b.behavior())),
                    "Result");
            case GeneratedClass.Codec c -> new Member(nameOf(c.of()), CODEC);
            default -> null;
        };
    }

    /**
     * What the class a behavior is declared as is called: a member of the module's
     * {@link GeneratedClass.Behaviors}, under the behavior's name capitalized. So it is a name of
     * the module's package no declaration of the module can have, whatever the module declares, and
     * Java code writes it {@code Admit} once {@code m.$Behavior.Admit} is imported.
     */
    private static String behaviorClassName(String module, String behavior) {
        return packageOf(module) + ".$Behavior$" + capitalized(behavior);
    }

    /**
     * The whole identity of a type as one name: what kind of type it is, the module that declares
     * it where one does, and its name. Two types are two names and one type is one name, with
     * nothing counted and nothing hashed. A module's dots are written {@code $}, which no part of
     * a module's name and no type's name holds, so the last part is the type and the ones before
     * it the module.
     *
     * <p>Whatever is generated for a type and is no class of the type's own is named with this:
     * the bridge case a union reaches a member through, and the method a base builds a value by.
     * Each says what it is before it, and neither is spelled from the other.
     */
    private static String identityOf(TypeSymbol member) {
        return switch (member) {
            case TypeSymbol.Primitive p -> "Primitive$" + p.name();
            case TypeSymbol.LanguageCase c -> "Language$" + c.name();
            case TypeSymbol.AtModule at -> "Declared$" + at.key().module().replace('.', '$')
                    + "$" + at.key().name();
        };
    }

    /**
     * What the method that builds {@code type} is called on the base class of an injected
     * behavior ({@code $construct$Declared$demo$Order}).
     *
     * <p>The name of an operation on a type and not the type's name: it says what is done and
     * the whole identity of what it is done to ({@link #identityOf}). Which types a base has a
     * factory for is the emitter's to say and is not widened by there being a name for every
     * kind of type. The base's methods are one scope with {@code apply}, with
     * what every class has of {@code Object}, and with the factory of every other type the
     * behavior builds, and a type may be called {@code apply} or {@code hashCode}, or what a type
     * of another module is called. Under the type's own name those are two methods of one
     * descriptor, or two that differ only in what they return, which Java cannot call. This holds
     * a {@code $}, so it is no name of the source or of Java's, and two types are two names.
     */
    public static String factoryOf(TypeSymbol type) {
        return "$construct$" + identityOf(type);
    }

    /**
     * What a value of {@code type} is called.
     *
     * <p>A declaration the runtime ships is called what it is called there, which is not where the
     * library declares it. Every other value class is its type's own address, the module being the
     * package. A primitive is neither: a value of one is carried as its boxed class and never as a
     * class of this compiler's, so asking for one is a caller that took a scalar for a declaration.
     */
    private static String valueClassName(TypeSymbol type) {
        JvmClassName shipped = shippedClassOf(type);
        if (shipped != null) {
            return shipped.binaryName();
        }
        if (type instanceof TypeSymbol.AtModule at) {
            return declaredValueClass(at.key().module(), at.key().name());
        }
        throw new IllegalStateException("`" + type + "` is no value class of this backend");
    }

    /**
     * The binary name of the class the type {@code module} declares as {@code type} is emitted
     * as. For a reader that has the two names and no symbol: what a module on the class path says
     * it declares is found under this name before anything of it is read.
     */
    public static String declaredValueClass(String module, String type) {
        return packageOf(module) + "." + typeName(type);
    }

    /**
     * The address whose {@code Value} identity would have this binary name, or null where no type's
     * would. It says nothing about whether such a type is declared, or about what was really emitted
     * under the name.
     *
     * <p>The naming rule for a value class run backwards, and the only rule here that can be: a value
     * class is its type, so the two directions are one rule. Every other kind either adds something
     * to a name or stands for more than one declaration — {@code demo.$Behavior$Quote} is the
     * interface of a behavior {@code quote} and of a behavior {@code Quote} — so a name alone does
     * not say which, and asking is the only way.
     *
     * <p>Which is why it answers a {@link TypeKey} and not a {@link TypeSymbol}. An address is what a
     * class file carries and a query is asked with; it becomes an identity where a declaration world
     * says a declaration is there, which is what the caller does with this
     * ({@code symbols.declarations().identify(candidate)}). An ABI that answered an identity would be
     * claiming a declaration it has no way to see.
     */
    public static TypeKey valueTypeCandidate(String binaryName) {
        TypeKey shipped = declarationShippedAs(binaryName);
        if (shipped != null) {
            return shipped;
        }
        int dot = binaryName.lastIndexOf('.');
        if (dot <= 0 || dot == binaryName.length() - 1) {
            return null;
        }
        String simple = binaryName.substring(dot + 1);
        String declared = simple.endsWith("$") ? simple.substring(0, simple.length() - 1) : simple;
        return new TypeKey(moduleIn(binaryName.substring(0, dot)),
                typeName(declared).equals(simple) ? declared : simple);
    }

    /**
     * A behavior's name with its first character capitalized (spec §jvm-behavior): the simple
     * uppercase mapping of its first code point, against the Unicode version the language fixes
     * ({@link SimpleUppercase}). A Japanese leading character has no upper-case form, so a
     * Japanese-named behavior is emitted unchanged. The behavior's name stays lower-case wherever
     * it is an identity — an injected field name, a requirement-set entry, a signature-map key — and
     * only the emitted class name is capitalized.
     *
     * <p>The whole first character, so that one past the basic plane is mapped as the character it
     * is rather than left as the first half of its pair.
     */
    private static String capitalized(String behavior) {
        int first = behavior.codePointAt(0);
        return Character.toString(SimpleUppercase.of(first))
                + behavior.substring(Character.charCount(first));
    }
}
