package souther.compiler.jvm;

import souther.compiler.ast.Hir;
import souther.compiler.check.AtomSpace;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.SumCases;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.BehaviorMessage;
import souther.compiler.diag.msg.ModuleMessage;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Whether the classes a module is generated as keep to one class each: no two identities of the
 * module that the ABI spells as one JVM class.
 *
 * <p>Asked of the declarations and the signatures, before anything is written, so that a module
 * the JVM cannot hold is refused where the check says what is wrong with it and not only where the
 * classes are made. What collides is decided on the name {@link SoutherJvmAbi#nameOf} gives each
 * generated class, and what the report names is the Souther declarations that landed on it; the
 * mapping from an identity to a name is the ABI's and is not worked out again here.
 *
 * <p>Four ways to collide: a behavior's class with a data this module declares, with the class
 * another behavior capitalizes into (spec §jvm-behavior), a behavior's result union with either of
 * those, and a bridge case — the class a member of a union another module declared reaches the
 * union through — with any of them or with another bridge case.
 *
 * <p>Two names that differ only in case collide too, two data among them, and so do two modules of
 * one compilation: a class is a file and a package a directory wherever classes are written out, and
 * what a module compiles to is not to depend on whether that disk tells case apart
 * ({@link NameIgnoringCase}). So every name here is held by that rule's key, and a pair found under
 * one key is told apart by whether the two names are equal: an equal pair is the collision the ABI's
 * spelling makes, and an unequal one is the rule's.
 */
public final class JvmClassNames {

    private JvmClassNames() {}

    /** A behavior of the module and the class it is emitted as. */
    private record BehaviorClass(String behavior, JvmClassName cls) {}

    /**
     * Refuses {@code module} where two of the classes it is generated as are one.
     *
     * @param outputOf what the behavior of that name answers with, or null where it has no
     *                 signature
     * @throws CompileException naming the first pair that collide, in the order the module
     *                          declares them
     */
    public static void rejectCollisions(Hir.Module module, Function<String, Type> outputOf,
                                        DeclarationKinds kinds, SumCases sums) {
        Map<String, Hir.Def> localTypes = new LinkedHashMap<>();
        for (Hir.Def d : module.defs()) {
            Hir.Def same = localTypes.putIfAbsent(fileOf(classOf(d)), d);
            if (same != null) {
                throw differOnlyInCase(d.pos(), d.name(), classOf(d), classOf(same));
            }
        }
        Map<String, BehaviorClass> behaviorClasses = new LinkedHashMap<>();
        for (Hir.BehaviorDef bd : module.behaviors()) {
            JvmClassName cls = SoutherJvmAbi.nameOf(
                    new GeneratedClass.BehaviorInterface(module.name(), bd.name()));
            Hir.Def data = localTypes.get(fileOf(cls));
            // A behavior written as a data is named is one spelling in the source, which the scope
            // refuses where the behavior is declared and which keeps the module from being emitted.
            // Saying it again as two classes would be the same fact told twice.
            if (data != null && !data.name().equals(bd.name())) {
                if (!classOf(data).equals(cls)) {
                    throw differOnlyInCase(bd.pos(), bd.name(), cls, classOf(data));
                }
                throw CompileException.of(Diagnostic.at(bd.pos())
                        .say(new BehaviorMessage.ABehaviorCapitalizesOntoAData(bd.name(), data.name()))
                        .build());
            }
            BehaviorClass prev = behaviorClasses.putIfAbsent(fileOf(cls),
                    new BehaviorClass(bd.name(), cls));
            if (prev != null) {
                if (!prev.cls().equals(cls)) {
                    throw differOnlyInCase(bd.pos(), bd.name(), cls, prev.cls());
                }
                throw CompileException.of(Diagnostic.at(bd.pos()).say(
                        new BehaviorMessage.TwoBehaviorsCapitalizeToOneClass(prev.behavior(), bd.name(),
                                cls.classDesc().displayName())).build());
            }
        }
        Map<GeneratedClass.BehaviorResult, Type> results = new LinkedHashMap<>();
        for (Hir.BehaviorDef bd : module.behaviors()) {
            Type output = outputOf.apply(bd.name());
            if (output instanceof Type.Union) {
                results.put(new GeneratedClass.BehaviorResult(module.name(), bd.name()), output);
            }
        }
        rejectResultUnionCollisions(module, results.keySet(), localTypes, behaviorClasses);
        rejectBridgeCaseCollisions(module, results, kinds, sums, localTypes, behaviorClasses);
    }

    /**
     * A behavior with a union output is generated as a sealed interface named after it, so that
     * name is subject to the rule every other name this module emits is subject to. Two result
     * unions cannot collide with each other, their behaviors having already been refused for
     * capitalizing into one class.
     */
    private static void rejectResultUnionCollisions(
            Hir.Module module, Iterable<GeneratedClass.BehaviorResult> unions,
            Map<String, Hir.Def> localTypes, Map<String, BehaviorClass> behaviorClasses) {
        for (GeneratedClass.BehaviorResult union : unions) {
            JvmClassName cls = SoutherJvmAbi.nameOf(union);
            String resultName = cls.classDesc().displayName();
            Hir.BehaviorDef owner = behaviorNamed(module, union.behavior());
            Hir.Def data = localTypes.get(fileOf(cls));
            if (data != null) {
                if (!classOf(data).equals(cls)) {
                    throw differOnlyInCase(owner.pos(), owner.name(), cls, classOf(data));
                }
                throw CompileException.of(Diagnostic.at(owner.pos())
                        .hint(new BehaviorMessage.AUnionOutputReachesJavaThroughThatName(resultName))
                        .say(new BehaviorMessage.AUnionOutputsInterfaceCollidesWithAData(
                                owner.name(), resultName)).build());
            }
            BehaviorClass behavior = behaviorClasses.get(fileOf(cls));
            if (behavior != null) {
                if (!behavior.cls().equals(cls)) {
                    throw differOnlyInCase(owner.pos(), owner.name(), cls, behavior.cls());
                }
                throw CompileException.of(Diagnostic.at(owner.pos())
                        .hint(new BehaviorMessage.AUnionOutputReachesJavaThroughThatName(resultName))
                        .say(new BehaviorMessage.AUnionOutputsInterfaceCollidesWithABehavior(
                                owner.name(), resultName, behavior.behavior())).build());
            }
        }
    }

    /**
     * A member of a union that this module did not declare — a primitive, or a type another module
     * emitted — reaches the union through a bridge case this module emits (ADR-0057), a class
     * named after the member. Three ways to collide: with a data this module declares, with the
     * class a behavior capitalizes into, and with another bridge case, which is two members of one
     * spelling from two modules reaching here as members of two different unions of this module.
     */
    private static void rejectBridgeCaseCollisions(
            Hir.Module module, Map<GeneratedClass.BehaviorResult, Type> results,
            DeclarationKinds kinds, SumCases sums, Map<String, Hir.Def> localTypes,
            Map<String, BehaviorClass> behaviorClasses) {
        Map<TypeSymbol, List<GeneratedClass.BehaviorResult>> bridgeCases = new LinkedHashMap<>();
        results.forEach((union, output) -> {
            for (TypeSymbol member : bridgedMembers(module.name(), output, kinds, sums)) {
                bridgeCases.computeIfAbsent(member, k -> new ArrayList<>()).add(union);
            }
        });
        Map<String, TypeSymbol> byBridgeName = new LinkedHashMap<>();
        for (Map.Entry<TypeSymbol, List<GeneratedClass.BehaviorResult>> e : bridgeCases.entrySet()) {
            TypeSymbol member = e.getKey();
            JvmClassName cls = SoutherJvmAbi.nameOf(
                    new GeneratedClass.BridgeCase(module.name(), member));
            String bridge = cls.classDesc().displayName();
            Hir.BehaviorDef owner = behaviorNamed(module, e.getValue().get(0).behavior());
            SourcePos pos = owner.pos();
            TypeSymbol sameName = byBridgeName.putIfAbsent(fileOf(cls), member);
            if (sameName != null) {
                JvmClassName other = SoutherJvmAbi.nameOf(
                        new GeneratedClass.BridgeCase(module.name(), sameName));
                if (!other.equals(cls)) {
                    throw differOnlyInCase(pos, owner.name(), cls, other);
                }
                // Each written as the identity it is: a module's with its module, and a primitive
                // as itself, which is what tells the two members apart.
                throw CompileException.of(Diagnostic.say(
                        new ModuleMessage.TwoMembersJoinThroughOneCaseClass(
                                String.valueOf(sameName), String.valueOf(member), bridge))
                        .at(pos)
                        .hint(new ModuleMessage.AMemberGoesByItsOwnNameWithCaseAfterIt()).build());
            }
            Hir.Def aData = localTypes.get(fileOf(cls));
            BehaviorClass aBehavior = behaviorClasses.get(fileOf(cls));
            if (aData != null || aBehavior != null) {
                JvmClassName otherClass = aData != null ? classOf(aData) : aBehavior.cls();
                if (!otherClass.equals(cls)) {
                    throw differOnlyInCase(pos, owner.name(), cls, otherClass);
                }
                String other = aData != null ? aData.name() : aBehavior.behavior();
                throw CompileException.of(Diagnostic.at(pos)
                        .say(aData != null
                                ? new ModuleMessage.AMemberReachesTheUnionThroughAData(
                                        owner.name(), member.name(), bridge, other)
                                : new ModuleMessage.AMemberReachesTheUnionThroughABehavior(
                                        owner.name(), member.name(), bridge, other))
                        .hint(new ModuleMessage.RenameTheMemberOrTheTypeItCollidesWith(bridge))
                        .build());
            }
        }
    }

    /**
     * Whether {@code member} is a type the module named {@code module} declared: the union's JVM
     * form and its Souther form are then the same values, and no bridge case is made for it. The
     * one place that is decided, for the check that refuses a collision of bridge cases and the
     * backend that writes them.
     */
    public static boolean isLocalMember(String module, TypeSymbol member) {
        return !member.isDeclaredByLanguage()
                && member instanceof TypeSymbol.AtModule at && at.module().equals(module);
    }

    /**
     * The members of {@code out} that reach it through a bridge case {@code module} emits, in the
     * order the union lists them: every member but the ones {@code module} declared. Empty for an
     * output that is no union.
     *
     * <p>Which members a behavior's answer carries in a bridge case, said once. The classes that
     * emit a union, the projection another module's classes read it by and an example run that
     * converts a value either way all ask this, so what a union is answered as on the JVM is not
     * worked out again by any of them. What the union's members are is {@link AtomSpace}'s answer
     * and not this one's.
     */
    public static List<TypeSymbol> bridgedMembers(String module, Type out, DeclarationKinds kinds,
                                                  SumCases sums) {
        if (!(out instanceof Type.Union)) {
            return List.of();
        }
        List<TypeSymbol> bridged = new ArrayList<>();
        for (TypeSymbol member : AtomSpace.subjectAtoms(out, kinds, sums)) {
            if (!isLocalMember(module, member)) {
                bridged.add(member);
            }
        }
        return bridged;
    }

    /**
     * For each of {@code modules} whose name differs only in case from one before it, that earlier
     * module. A module's classes are written to a directory of its name, so the later of such a pair
     * is the one that cannot be held beside the other, as the later of two classes is.
     *
     * @param modules the modules of one compilation, in the order it holds them
     */
    public static Map<String, String> modulesApartOnlyInCase(Iterable<String> modules) {
        Map<String, String> first = new HashMap<>();
        Map<String, String> later = new LinkedHashMap<>();
        for (String module : modules) {
            String earlier = first.putIfAbsent(NameIgnoringCase.keyOf(module), module);
            if (earlier != null) {
                later.put(module, earlier);
            }
        }
        return later;
    }

    /**
     * Refuses {@code module} where {@code earlier}, a module of the same compilation, has a name
     * differing from its own only in case.
     *
     * @param earlier that module, or null where there is none
     * @throws CompileException at the module's declaration, naming both
     */
    public static void rejectAModuleApartOnlyInCase(Hir.Module module, String earlier) {
        if (earlier != null) {
            throw CompileException.of(Diagnostic.at(module.pos())
                    .say(new ModuleMessage.TwoModulesDifferOnlyInCase(module.name(), earlier))
                    .build());
        }
    }

    /** The class a data of the module is emitted as. */
    private static JvmClassName classOf(Hir.Def data) {
        return SoutherJvmAbi.nameOf(new GeneratedClass.Value(data.declares()));
    }

    /** The key the class file of {@code cls} is compared by where case is ignored. */
    private static String fileOf(JvmClassName cls) {
        return NameIgnoringCase.keyOf(cls.binaryName());
    }

    /** {@code declared} emits {@code cls}, the module already emits {@code other}, and the two names
     *  differ only in case. */
    private static CompileException differOnlyInCase(SourcePos pos, String declared,
                                                     JvmClassName cls, JvmClassName other) {
        return CompileException.of(Diagnostic.at(pos)
                .say(new ModuleMessage.TwoClassesDifferOnlyInCase(declared,
                        cls.classDesc().displayName(), other.classDesc().displayName()))
                .build());
    }

    /** The behavior of this module written under {@code name}. Every result union and every bridge
     *  case reaching here was built from one of these, so there is always one. */
    private static Hir.BehaviorDef behaviorNamed(Hir.Module module, String name) {
        for (Hir.BehaviorDef bd : module.behaviors()) {
            if (bd.name().equals(name)) {
                return bd;
            }
        }
        throw new IllegalStateException("no behavior named " + name + " in " + module.name());
    }
}
