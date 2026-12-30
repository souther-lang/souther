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
import souther.compiler.jvm.NameIgnoringCase.Spellings;
import souther.compiler.jvm.NameIgnoringCase.Spellings.Apart;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Whether the classes a module is generated as keep to one class each.
 *
 * <p>Asked of the declarations and the signatures, before anything is written, so that a module
 * the JVM cannot hold is refused where the check says what is wrong with it and not only where the
 * classes are made. Two questions, asked of every class Java code names whatever it is generated
 * for: whether two of them that stand for different things come to one name, and whether two names
 * are one where case is not told apart. The name of each is the one {@link SoutherJvmAbi#nameOf}
 * gives it; the mapping from an identity to a name is the ABI's and is not worked out again here.
 *
 * <p>A name the ABI makes up is one no declaration has, so the first question finds only what the
 * ABI's own spelling brings together: two behaviors whose names differ in their first letter's case
 * alone are one class (spec §jvm-behavior).
 *
 * <p>The second is the language's portability rule: a class is a file and a package a directory
 * wherever classes are written out, and what a module compiles to is not to depend on whether that
 * disk tells case apart ({@link NameIgnoringCase}). Two modules of one compilation are held to it
 * as two classes are.
 */
public final class JvmClassNames {

    private JvmClassNames() {}

    /**
     * A class the module is generated as.
     *
     * @param declared the declaration it is generated for, as a report names it
     * @param pos      where that declaration is
     */
    private record Named(GeneratedClass generated, JvmClassName cls, String declared,
                         SourcePos pos) {}

    /**
     * Refuses {@code module} where two of the classes it is generated as are one.
     *
     * @param outputOf what the behavior of that name answers with, or null where it has no
     *                 signature
     * @throws CompileException naming the first pair that collide, in the order the module
     *                          declares them, at the later of the two
     */
    public static void rejectCollisions(Hir.Module module, Function<String, Type> outputOf,
                                        DeclarationKinds kinds, SumCases sums) {
        Map<String, Named> held = new HashMap<>();
        for (Named each : named(module, outputOf, kinds, sums)) {
            Named before = held.putIfAbsent(NameIgnoringCase.keyOf(each.cls().binaryName()), each);
            // One thing named twice is one class. A declaration written twice is that, and is
            // refused as the second declaration of its name where declarations are read.
            if (before == null || before.generated().equals(each.generated())) {
                continue;
            }
            if (!before.cls().equals(each.cls())) {
                throw CompileException.of(Diagnostic.at(each.pos())
                        .say(new ModuleMessage.TwoClassesDifferOnlyInCase(each.declared(),
                                each.cls().classDesc().displayName(),
                                before.cls().classDesc().displayName()))
                        .build());
            }
            if (each.generated() instanceof GeneratedClass.BehaviorInterface
                    && before.generated() instanceof GeneratedClass.BehaviorInterface) {
                throw CompileException.of(Diagnostic.at(each.pos()).say(
                        new BehaviorMessage.TwoBehaviorsCapitalizeToOneClass(before.declared(),
                                each.declared(),
                                SoutherJvmAbi.memberOf(each.generated()).name())).build());
            }
            // Two behaviors of one class are the one pair of declarations that are one class, and
            // they are met above before anything generated from either is: every declaration is
            // walked before what is derived from one. Any other two things under one name are the
            // ABI naming them alike, which no model is the cause of.
            throw new IllegalStateException("the ABI names " + before.generated() + " and "
                    + each.generated() + " alike, as " + each.cls());
        }
    }

    /**
     * Every class of {@code module} Java code names, in the order the module declares what each is
     * generated for: its data, its behaviors, the union each behavior answers with, and each
     * member a union is reached through a bridge case for.
     */
    private static List<Named> named(Hir.Module module, Function<String, Type> outputOf,
                                     DeclarationKinds kinds, SumCases sums) {
        List<Named> all = new ArrayList<>();
        for (Hir.Def d : module.defs()) {
            all.add(named(new GeneratedClass.Value(d.declares()), d.name(), d.pos()));
        }
        for (Hir.BehaviorDef bd : module.behaviors()) {
            all.add(named(new GeneratedClass.BehaviorInterface(module.name(), bd.name()),
                    bd.name(), bd.pos()));
        }
        Map<TypeSymbol, Hir.BehaviorDef> bridged = new LinkedHashMap<>();
        for (Hir.BehaviorDef bd : module.behaviors()) {
            Type output = outputOf.apply(bd.name());
            if (output instanceof Type.Union) {
                all.add(named(new GeneratedClass.BehaviorResult(module.name(), bd.name()),
                        bd.name(), bd.pos()));
                for (TypeSymbol member : bridgedMembers(module.name(), output, kinds, sums)) {
                    bridged.putIfAbsent(member, bd);
                }
            }
        }
        bridged.forEach((member, bd) -> all.add(named(
                new GeneratedClass.BridgeCase(module.name(), member), bd.name(), bd.pos())));
        return all;
    }

    private static Named named(GeneratedClass generated, String declared, SourcePos pos) {
        return new Named(generated, SoutherJvmAbi.nameOf(generated), declared, pos);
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
        return Collections.unmodifiableList(bridged);
    }

    /**
     * Where a class of {@code module} is called what a package is called: the class of a type it
     * declares against the package of a module, or its own package against a class.
     *
     * <p>Java holds a class and a package of one name to be one name twice (JLS
     * §7.1), so Java code names neither {@code demo.Order} nor a class of
     * {@code demo.Order.shipping} once both are there, though the JVM holds the two and a disk
     * keeps them apart. A package under the one of that name is refused with it: there is a
     * package {@code demo.Order} wherever there is a package {@code demo.Order.shipping}.
     *
     * <p>Held of what this compile can name. A type is asked against {@code packages}, the
     * packages of the modules the compilation declares and of the ones it reads off the class
     * path. The class path itself answers for one class at a time and lists nothing, so it is
     * asked what costs a question for each part of the module's name and no more: whether it
     * holds a class called what a package this module's is in or under is called. Asking it of
     * each type in turn, for a module there that nothing reads, would be a question to every
     * entry of the path for every type. So a package of Java's on the class path, and a module
     * there this compilation reads nothing of, are not seen.
     *
     * @param packages  a package that makes a name one for the modules this compile knows of
     *                  ({@link #packagesOf}), the one checked among them or not, and null where
     *                  the name is no package
     * @param onThePath whether the class path holds a class of that binary name
     * @return the first class and package of one name, in the order the module declares its
     *         types and then from the outermost package in, or empty where there is none
     */
    public static Optional<NamedAsAPackage> aClassNamedAsAPackage(Hir.Module module,
                                                                  UnaryOperator<String> packages,
                                                                  Predicate<String> onThePath) {
        for (Hir.Def d : module.defs()) {
            String cls = SoutherJvmAbi.nameOf(new GeneratedClass.Value(d.declares())).binaryName();
            String named = packages.apply(cls);
            if (named != null) {
                return Optional.of(new NamedAsAPackage.AType(d.name(), cls,
                        SoutherJvmAbi.moduleIn(named)));
            }
        }
        String own = SoutherJvmAbi.packageOf(module.name());
        for (int dot = own.indexOf('.'); dot >= 0; dot = own.indexOf('.', dot + 1)) {
            if (onThePath.test(own.substring(0, dot))) {
                return Optional.of(new NamedAsAPackage.ThePackage(own.substring(0, dot)));
            }
        }
        return onThePath.test(own)
                ? Optional.of(new NamedAsAPackage.ThePackage(own)) : Optional.empty();
    }

    /**
     * A class and a package of one name, as what is found and not yet as what is said of it: the
     * names alone, so that two findings are the same finding where the names are.
     */
    public sealed interface NamedAsAPackage {

        /** The class {@code cls} of the type {@code type}, and the package of {@code module}. */
        record AType(String type, String cls, String module) implements NamedAsAPackage {}

        /** A package the module is in or under, and a class the class path holds of that name. */
        record ThePackage(String packageName) implements NamedAsAPackage {}
    }

    /**
     * Refuses {@code module} where its package is one a library its classes run on has
     * ({@link Library}). The JVM would load both; it is the check of what a generated class runs
     * on that tells a library's class by its package alone, and a module's class there would be
     * taken for the library's.
     *
     * @throws CompileException at the module's declaration
     */
    public static void rejectALibrarysPackage(Hir.Module module) {
        String own = SoutherJvmAbi.packageOf(module.name());
        Library.ofPackage(own).ifPresent(library -> {
            throw CompileException.of(Diagnostic.at(module.pos())
                    .say(new ModuleMessage.AModuleIsInALibrarysPackage(module.name(), own,
                            library.groupId() + ":" + library.artifactId()))
                    .build());
        });
    }

    /**
     * Refuses {@code module} for {@code found}, a finding of {@link #aClassNamedAsAPackage} about
     * it.
     *
     * @throws CompileException at the type, or at the module's declaration where it is the
     *                          module's own package that is called what a class is
     */
    public static void rejectAClassNamedAsAPackage(Hir.Module module, NamedAsAPackage found) {
        switch (found) {
            case NamedAsAPackage.AType t -> {
                SourcePos at = module.pos();
                for (Hir.Def d : module.defs()) {
                    if (d.name().equals(t.type())) {
                        at = d.pos();
                    }
                }
                throw CompileException.of(Diagnostic.at(at)
                        .say(new ModuleMessage.ATypeIsNamedAsAModulesPackage(t.type(), t.cls(),
                                t.module()))
                        .build());
            }
            case NamedAsAPackage.ThePackage p -> throw CompileException.of(
                    Diagnostic.at(module.pos())
                            .say(new ModuleMessage.AModulesPackageIsNamedAsAClass(module.name(),
                                    p.packageName()))
                            .build());
        }
    }

    /**
     * Every name that is a package where {@code modules} are compiled, with a package of a
     * module that makes it one: the package of each module and every package that one is under,
     * since there is a package {@code demo.Order} wherever there is a
     * {@code demo.Order.shipping}. The module's own package where the name is one, and else the
     * first in the order of the names.
     */
    public static Map<String, String> packagesOf(Iterable<String> modules) {
        TreeSet<String> packages = new TreeSet<>();
        for (String module : modules) {
            packages.add(SoutherJvmAbi.packageOf(module));
        }
        Map<String, String> madeBy = new HashMap<>();
        for (String made : packages) {
            for (int dot = made.indexOf('.'); dot >= 0; dot = made.indexOf('.', dot + 1)) {
                madeBy.putIfAbsent(made.substring(0, dot), made);
            }
            madeBy.put(made, made);
        }
        return Map.copyOf(madeBy);
    }

    /**
     * For each of {@code modules} that a module before it is apart from only in case, what the
     * two are apart in and that earlier module: its package, or a package that one is under
     * ({@link NameIgnoringCase.Spellings}). The rule is about the directories classes are
     * written to, so it is asked of the package the ABI writes a module's classes in and not of
     * the module's name: {@code shop.int} is written under {@code shop/int$} and stands beside
     * {@code shop.INT}. The later of such a pair is the one that cannot be held beside the
     * other, as the later of two classes is.
     *
     * @param modules the modules of one compilation, in the order it holds them
     */
    public static Map<String, Apart<String>> modulesApartOnlyInCase(Iterable<String> modules) {
        Spellings<String> spelled = new Spellings<>('.');
        Map<String, Apart<String>> later = new LinkedHashMap<>();
        for (String module : modules) {
            // Asked of the modules held so far, so of two it is the later that is answered for.
            String written = SoutherJvmAbi.packageOf(module);
            spelled.hold(written, module);
            Apart<String> apart = spelled.apartOf(written);
            if (apart != null) {
                later.put(module, apart);
            }
        }
        return later;
    }

    /**
     * Refuses {@code module} where a module of the same compilation declared before it has a
     * name, or is under one, differing only in case from its own or one its own is under.
     *
     * @param apart what the two are apart in, or null where there is no such module
     * @throws CompileException at the module's declaration, naming both
     */
    public static void rejectAModuleApartOnlyInCase(Hir.Module module, Apart<String> apart) {
        if (apart != null) {
            throw CompileException.of(Diagnostic.at(module.pos())
                    .say(new ModuleMessage.TwoModulesDifferOnlyInCase(module.name(),
                            apart.name(), apart.by(), apart.other()))
                    .build());
        }
    }
}
