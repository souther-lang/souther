package souther.compiler.codegen;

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
import java.util.EnumMap;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

import souther.compiler.jvm.Library;

/**
 * Puts in front of everything a generated class does the check that the libraries it runs on are
 * the ones it was generated for ({@code [#generated-classes-run-on-their-compilers-runtime]}).
 *
 * <p>What is checked is read off the class itself: every class it names, in its constant pool and
 * in the types its members take and answer, that is of a library {@link Library} pins to a
 * version, each class by its own name. So a class that decodes JSON asks for raoh-json and one
 * that does not never does, a library a later generator starts using is asked for by the classes
 * that use it without a list here to keep up, and no class a class runs on goes unasked because
 * another of its library was asked instead. The runtime is one of these libraries, and the
 * check's own class is one of its classes every class names.
 *
 * <p>The check is the first thing the class's static initializer does, and every class gets one.
 * Generated code runs in a method of a generated class: a static method or a constructor, which
 * initializes the class first, or an instance method of an object a constructor made. So no
 * generated code begins a computation before the class it is in has checked.
 */
final class WhatItRunsOn {

    private WhatItRunsOn() {}

    private static final ClassDesc CD_Contract = ClassDesc.of("souther.runtime.Contract");

    private static final MethodTypeDesc MTD_require = MethodTypeDesc.of(ConstantDescs.CD_void,
            ConstantDescs.CD_Class, ConstantDescs.CD_String, ConstantDescs.CD_String,
            ConstantDescs.CD_String, ConstantDescs.CD_String.arrayType());

    /** {@code bytes} with the check in front of its static initializer, which it gains if it has
     *  none. */
    static byte[] checkedBeforeItRuns(byte[] bytes) {
        ClassModel model = Descriptors.parse(bytes);
        Map<Library, NavigableSet<String>> named = named(model);
        ClassDesc self = model.thisClass().asSymbol();
        CodeTransform first = new CodeTransform() {
            @Override
            public void accept(CodeBuilder code, CodeElement element) {
                code.with(element);
            }

            @Override
            public void atStart(CodeBuilder code) {
                check(code, self, named);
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
                                check(code, self, named);
                                code.return_();
                            });
                }
            }
        };
        return Descriptors.transform(model, everyClass);
    }

    /** Each class of a pinned library {@code model} names, by library, the runtime first. */
    private static Map<Library, NavigableSet<String>> named(ClassModel model) {
        Map<Library, NavigableSet<String>> out = new EnumMap<>(Library.class);
        named(CD_Contract, out);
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

    private static void namedIn(String descriptor, Map<Library, NavigableSet<String>> out) {
        if (descriptor.startsWith("(")) {
            MethodTypeDesc type = MethodTypeDesc.ofDescriptor(descriptor);
            named(type.returnType(), out);
            type.parameterList().forEach(each -> named(each, out));
        } else {
            named(ClassDesc.ofDescriptor(descriptor), out);
        }
    }

    private static void named(ClassDesc named, Map<Library, NavigableSet<String>> out) {
        ClassDesc type = named;
        while (type.isArray()) {
            type = type.componentType();
        }
        if (type.isClassOrInterface()) {
            String binary = type.descriptorString()
                    .substring(1, type.descriptorString().length() - 1).replace('/', '.');
            Library.of(type).filter(Library::pinned)
                    .ifPresent(library -> out.computeIfAbsent(library, _ -> new TreeSet<>())
                            .add(binary));
        }
    }

    private static void check(CodeBuilder code, ClassDesc self,
                              Map<Library, NavigableSet<String>> named) {
        named.forEach((library, classes) -> {
            code.loadConstant(self);
            code.loadConstant(library.groupId());
            code.loadConstant(library.artifactId());
            code.loadConstant(library.version());
            code.loadConstant(classes.size());
            code.anewarray(ConstantDescs.CD_String);
            int at = 0;
            for (String each : classes) {
                code.dup();
                code.loadConstant(at++);
                code.loadConstant(each);
                code.aastore();
            }
            code.invokestatic(CD_Contract, "require", MTD_require);
        });
    }
}
