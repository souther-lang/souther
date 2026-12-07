package souther.compiler.codegen;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassElement;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodTransform;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MethodTypeEntry;
import java.lang.classfile.constantpool.NameAndTypeEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.SequencedMap;
import java.util.TreeMap;

/**
 * Puts in front of everything a generated class does the check that the libraries it runs on are
 * the ones it was generated for ({@code [#generated-classes-run-on-their-compilers-runtime]}).
 *
 * <p>Which libraries those are is read off the class itself: every class it names, in its constant
 * pool and in the types its members take and answer, is a class of some library, and a library it
 * names no class of is one it does not run on. So a class that decodes JSON asks for raoh-json and
 * one that does not never does, and a library a later generator starts using is asked for by the
 * classes that use it without a list here to keep up. The class of each library the check is
 * handed is one the generated class names, so the version read is that of the artifact the class
 * it runs was loaded from.
 *
 * <p>The check is the first thing the class's static initializer does, and every class gets one.
 * Generated code runs in a method of a generated class: a static method or a constructor, which
 * initializes the class first, or an instance method of an object a constructor made. So no
 * generated code begins a computation before the class it is in has checked. Every class checks
 * the runtime, since each calls into it to check at all.
 */
final class WhatItRunsOn {

    private WhatItRunsOn() {}

    private record Library(String groupId, String artifactId) {

        String coordinate() {
            return groupId + ":" + artifactId;
        }
    }

    private static final Library RUNTIME = new Library("org.souther-lang", "souther-runtime");

    /**
     * Each package a generated class may name a class of, longest first, and the library it is of.
     * Empty where the library's version is not held: the JDK, which the class file's version
     * already pins, and a representation the host hands in — a JSON tree, a jOOQ record — whose
     * library is the host's to choose and is read only through Raoh, which is held. A package
     * outside this list is a Souther module's.
     */
    private static final List<Map.Entry<String, Optional<Library>>> BY_PACKAGE = List.of(
            Map.entry("java/", Optional.empty()),
            Map.entry("souther/runtime/", Optional.of(RUNTIME)),
            Map.entry("net/unit8/raoh/json/", Optional.of(new Library("net.unit8.raoh", "raoh-json"))),
            Map.entry("net/unit8/raoh/jooq/", Optional.of(new Library("net.unit8.raoh", "raoh-jooq"))),
            Map.entry("net/unit8/raoh/", Optional.of(new Library("net.unit8.raoh", "raoh"))),
            Map.entry("tools/jackson/", Optional.empty()),
            Map.entry("org/jooq/", Optional.empty()));

    /** The version of each library generated code is generated for, as the build wrote them. */
    private static final Properties VERSIONS = versions();

    private static Properties versions() {
        Properties out = new Properties();
        try (InputStream in = WhatItRunsOn.class.getResourceAsStream("libraries.properties")) {
            if (in == null) {
                throw new IllegalStateException("the compiler carries no libraries.properties;"
                        + " its build writes one beside this class");
            }
            out.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    private static String versionOf(Library library) {
        String version = VERSIONS.getProperty(library.coordinate());
        if (version == null || version.isEmpty() || version.startsWith("${")) {
            throw new IllegalStateException("the compiler was built saying no version of "
                    + library.coordinate());
        }
        return version;
    }

    private static final ClassDesc CD_Contract = ClassDesc.of("souther.runtime.Contract");

    private static final MethodTypeDesc MTD_requireRuntime =
            MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_String);

    private static final MethodTypeDesc MTD_requireLibrary = MethodTypeDesc.of(ConstantDescs.CD_void,
            ConstantDescs.CD_Class, ConstantDescs.CD_String, ConstantDescs.CD_String,
            ConstantDescs.CD_String);

    /** {@code bytes} with the check in front of its static initializer, which it gains if it has
     *  none. */
    static byte[] checkedBeforeItRuns(byte[] bytes) {
        ClassModel model = Descriptors.parse(bytes);
        SequencedMap<Library, ClassDesc> held = libraries(model);
        CodeTransform first = new CodeTransform() {
            @Override
            public void accept(CodeBuilder code, CodeElement element) {
                code.with(element);
            }

            @Override
            public void atStart(CodeBuilder code) {
                check(code, held);
            }
        };
        ClassTransform everyClass = new ClassTransform() {
            private boolean initializes;

            @Override
            public void accept(ClassBuilder cb, ClassElement element) {
                if (element instanceof MethodModel method
                        && method.methodName().equalsString(ConstantDescs.CLASS_INIT_NAME)) {
                    initializes = true;
                    cb.transformMethod(method, MethodTransform.transformingCode(first));
                } else {
                    cb.with(element);
                }
            }

            @Override
            public void atEnd(ClassBuilder cb) {
                if (!initializes) {
                    cb.withMethodBody(ConstantDescs.CLASS_INIT_NAME, Descriptors.MTD_void,
                            ClassFile.ACC_STATIC, code -> {
                                check(code, held);
                                code.return_();
                            });
                }
            }
        };
        return Descriptors.transform(model, everyClass);
    }

    /**
     * The libraries other than the runtime that {@code model} names a class of, each by its
     * coordinate and with the first such class by name, which the check reads the library's
     * version beside.
     */
    private static SequencedMap<Library, ClassDesc> libraries(ClassModel model) {
        SequencedMap<Library, ClassDesc> out = new TreeMap<>(Comparator.comparing(Library::coordinate));
        for (PoolEntry entry : model.constantPool()) {
            switch (entry) {
                case ClassEntry c -> named(c.asSymbol(), out);
                case NameAndTypeEntry n -> namedIn(n.type().stringValue(), out);
                case MethodTypeEntry m -> namedIn(m.descriptor().stringValue(), out);
                default -> { }
            }
        }
        for (MethodModel method : model.methods()) {
            namedIn(method.methodType().stringValue(), out);
        }
        for (FieldModel field : model.fields()) {
            namedIn(field.fieldType().stringValue(), out);
        }
        return out;
    }

    private static void namedIn(String descriptor, SequencedMap<Library, ClassDesc> out) {
        if (descriptor.startsWith("(")) {
            MethodTypeDesc type = MethodTypeDesc.ofDescriptor(descriptor);
            named(type.returnType(), out);
            type.parameterList().forEach(each -> named(each, out));
        } else {
            named(ClassDesc.ofDescriptor(descriptor), out);
        }
    }

    private static void named(ClassDesc named, SequencedMap<Library, ClassDesc> out) {
        ClassDesc type = named;
        while (type.isArray()) {
            type = type.componentType();
        }
        if (type.isPrimitive()) {
            return;
        }
        String internal = type.descriptorString().substring(1, type.descriptorString().length() - 1);
        for (Map.Entry<String, Optional<Library>> each : BY_PACKAGE) {
            if (internal.startsWith(each.getKey())) {
                ClassDesc of = type;
                each.getValue()
                        .filter(library -> !library.equals(RUNTIME))
                        .ifPresent(library -> out.merge(library, of,
                                (kept, other) -> kept.descriptorString()
                                        .compareTo(other.descriptorString()) <= 0 ? kept : other));
                return;
            }
        }
    }

    private static void check(CodeBuilder code, SequencedMap<Library, ClassDesc> held) {
        code.loadConstant(versionOf(RUNTIME));
        code.invokestatic(CD_Contract, "requireRuntime", MTD_requireRuntime);
        held.forEach((library, of) -> {
            code.loadConstant(of);
            code.loadConstant(library.groupId());
            code.loadConstant(library.artifactId());
            code.loadConstant(versionOf(library));
            code.invokestatic(CD_Contract, "requireLibrary", MTD_requireLibrary);
        });
    }
}
