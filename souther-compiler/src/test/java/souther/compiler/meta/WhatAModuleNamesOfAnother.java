package souther.compiler.meta;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.DeclarationClasses;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.LinkageRecord;
import souther.compiler.jvm.LinkageTarget;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.query.Compilation;
import souther.compiler.query.Output;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The classes of another module that each module of a compilation names in its constant pools, held
 * to the declarations the module records it was built against.
 *
 * <p>A named class is accounted for in one of two ways: it is one {@link DeclarationClasses} gives
 * for a recorded declaration, or a recorded fact names it. Which class went which way is kept, so a
 * fixture can say it took both. The module a class is of is the one its package is written for
 * ({@link SoutherJvmAbi#moduleIn}), which is not the package where a part of the module's name is a
 * word Java keeps.
 *
 * @param unrecorded         each class naming another module's class that nothing recorded
 *                           accounts for, as "{@code <class> names <class>}"
 * @param kindsNamed         the kinds of the classes named that a recorded declaration accounts for
 * @param namedThroughFacts  the classes named that a recorded fact accounts for, and no declaration
 * @param named              how many times a class named a class of another module
 */
record WhatAModuleNamesOfAnother(List<String> unrecorded,
                                 Set<Class<? extends GeneratedClass>> kindsNamed,
                                 Set<String> namedThroughFacts, int named) {

    private static final Pattern DESCRIPTOR = Pattern.compile("L([^;()\\[]+);");

    /** What the modules of {@code compilation} name of one another. */
    static WhatAModuleNamesOfAnother in(Compilation compilation) {
        Map<String, Map<String, ClassFileImage>> byModule = new LinkedHashMap<>();
        Map<String, ClassFileImage> all = new LinkedHashMap<>();
        for (String module : compilation.modules()) {
            Map<String, ClassFileImage> classes =
                    compilation.db().ask(new Output.Classes(module)).value();
            if (classes != null) {
                byModule.put(module, classes);
                all.putAll(classes);
            }
        }
        List<String> unrecorded = new ArrayList<>();
        Set<Class<? extends GeneratedClass>> kinds = new HashSet<>();
        Set<String> throughFacts = new HashSet<>();
        int named = 0;
        PublishedClasses published = ModulePath.of(all).declarations();
        for (Map.Entry<String, Map<String, ClassFileImage>> module : byModule.entrySet()) {
            Recorded recorded = recorded(module.getKey(), published);
            for (Map.Entry<String, ClassFileImage> clazz : module.getValue().entrySet()) {
                for (String each : classesNamed(clazz.getValue())) {
                    String owner = moduleOf(each, byModule.keySet());
                    if (owner == null || owner.equals(module.getKey())) {
                        continue;
                    }
                    named++;
                    GeneratedClass generated = recorded.generated().get(each);
                    if (generated != null) {
                        kinds.add(generated.getClass());
                    } else if (recorded.said().contains(each)) {
                        throughFacts.add(each);
                    } else {
                        unrecorded.add(clazz.getKey() + " names " + each);
                    }
                }
            }
        }
        return new WhatAModuleNamesOfAnother(List.copyOf(unrecorded), Set.copyOf(kinds),
                Set.copyOf(throughFacts), named);
    }

    /** The names declarations a module records reading account for. */
    private record Recorded(Map<String, GeneratedClass> generated, Set<String> said) {}

    private static Recorded recorded(String module, PublishedClasses published) {
        if (!(published.of(SoutherJvmAbi.nameOf(
                        new GeneratedClass.ModuleDeclarations(module)).binaryName())
                instanceof PublishedClasses.Carried.Declared(PublishedClasses.Declarations d))) {
            throw new AssertionError(module + " carries no module declarations");
        }
        Map<LinkageTarget, LinkageRecord> requires =
                PublishedLinkages.read(d.module().requiredLinkages());
        Map<String, GeneratedClass> generated = new LinkedHashMap<>();
        Set<String> said = new HashSet<>();
        requires.forEach((target, record) -> {
            for (GeneratedClass each : DeclarationClasses.of(target)) {
                generated.put(SoutherJvmAbi.nameOf(each).binaryName(), each);
            }
            for (String fact : record.facts().values()) {
                Matcher m = DESCRIPTOR.matcher(fact);
                while (m.find()) {
                    said.add(m.group(1).replace('/', '.'));
                }
            }
        });
        return new Recorded(generated, said);
    }

    /** Every class {@code image}'s constant pool names, by its binary name. */
    private static Set<String> classesNamed(ClassFileImage image) {
        ClassModel model = ClassFile.of().parse(image.bytes());
        Set<String> out = new LinkedHashSet<>();
        for (PoolEntry entry : model.constantPool()) {
            if (entry instanceof ClassEntry named) {
                String internal = named.asInternalName();
                Matcher element = DESCRIPTOR.matcher(internal);
                out.add(internal.startsWith("[") && element.find()
                        ? element.group(1).replace('/', '.') : internal.replace('/', '.'));
            }
        }
        return out;
    }

    /** The module among {@code modules} whose package {@code binaryName} is in, or null. */
    private static String moduleOf(String binaryName, Set<String> modules) {
        int dot = binaryName.lastIndexOf('.');
        String module = SoutherJvmAbi.moduleIn(dot < 0 ? "" : binaryName.substring(0, dot));
        return modules.contains(module) ? module : null;
    }
}
