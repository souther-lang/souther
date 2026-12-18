package souther.lsp.analysis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.compiler.Compiler;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.JvmClassName;

import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassElement;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeModel;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.MethodModel;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import souther.lsp.protocol.LspDiagnostic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A class file in a workspace is never run.
 *
 * <p>A workspace is a repository somebody else may have written, and opening it in an editor is
 * not running it. A compile runs code — a constant it constructs, a row it checks — and a class
 * file is code, so the editor compiles the workspace's sources and nothing else. Here a class
 * output holds the module the source imports, as a build would have left it, with every class
 * made to leave a file behind when it is loaded.
 */
class AClassOutputInTheWorkspaceIsNeverRunTest {

    private static final String LIB = """
            module lib.q exposing ( double )

            behavior double : (n: Int) -> Int

            let double (n) = n + n
            """;

    private static final String APP = """
            module app
            import lib.q ( double )

            behavior quadruple : (n: Int) -> Int

            let quadruple (n) = double(double(n))

            example quadruple
              | "twice twice": (1) -> 4
            """;

    /**
     * The module's classes where a Maven build and where a Gradle build leave them. The editor runs
     * none of them, and says what it says of any import no source here declares: that the module
     * is unknown. Said, and not an internal error the analysis caught, so the file was analysed
     * and the silence about the classes is the analysis's own.
     */
    @Test
    void aClassOutputThatWouldRunSomethingWhenLoadedRunsNothing(@TempDir Path root) throws Exception {
        Path ran = root.resolve("ran");
        for (String output : List.of("lib-maven/target/classes", "lib-gradle/build/classes/java/main")) {
            for (Map.Entry<String, ClassFileImage> built
                    : Compiler.compileModules(List.of(LIB)).entrySet()) {
                Path file = root.resolve(output).resolve(JvmClassName.classFile(built.getKey()));
                Files.createDirectories(file.getParent());
                Files.write(file, announcingItsLoading(built.getValue().bytes(), ran));
            }
        }
        Path app = Files.createDirectories(root.resolve("app")).resolve("app.sou");
        Files.writeString(app, APP);

        Workspace workspace = new Workspace();
        workspace.setRoots(List.of(root.toUri().toString()));
        Map<String, List<LspDiagnostic>> said = new Analyzer().diagnostics(workspace.snapshot(Map.of()));

        assertFalse(Files.exists(ran), "a class the workspace holds was loaded and run");
        List<LspDiagnostic> onApp = said.get(app.toUri().toString());
        assertEquals(List.of(UNKNOWN_MODULE), onApp.stream().map(LspDiagnostic::code).toList(),
                () -> "what the importer was told: " + onApp);
    }

    /** What an import of a module no source declares is told. */
    private static final String UNKNOWN_MODULE = "E1504";

    /** {@code bytes} with a static initializer that writes {@code marker} before anything else. */
    private static byte[] announcingItsLoading(byte[] bytes, Path marker) {
        ClassFile files = ClassFile.of();
        ClassModel model = files.parse(bytes);
        boolean hasOne = model.methods().stream()
                .anyMatch(m -> m.methodName().equalsString(ConstantDescs.CLASS_INIT_NAME));
        ClassTransform marking = (ClassBuilder builder, ClassElement element) -> {
            if (element instanceof MethodModel method
                    && method.methodName().equalsString(ConstantDescs.CLASS_INIT_NAME)) {
                builder.transformMethod(method, (mb, me) -> {
                    if (me instanceof CodeModel code) {
                        mb.withCode(cb -> {
                            create(cb, marker);
                            code.forEach(cb::with);
                        });
                    } else {
                        mb.with(me);
                    }
                });
            } else {
                builder.with(element);
            }
        };
        return files.transformClass(model, marking.andThen(ClassTransform.endHandler(builder -> {
            if (!hasOne) {
                builder.withMethodBody(ConstantDescs.CLASS_INIT_NAME, ConstantDescs.MTD_void,
                        ClassFile.ACC_STATIC, cb -> {
                            create(cb, marker);
                            cb.return_();
                        });
            }
        })));
    }

    private static void create(CodeBuilder cb, Path marker) {
        ClassDesc path = ClassDesc.of("java.nio.file.Path");
        ClassDesc option = ClassDesc.of("java.nio.file.OpenOption");
        cb.ldc(marker.toString())
                .iconst_0()
                .anewarray(ConstantDescs.CD_String)
                .invokestatic(path, "of",
                        MethodTypeDesc.of(path, ConstantDescs.CD_String,
                                ConstantDescs.CD_String.arrayType()), true)
                .iconst_0()
                .newarray(TypeKind.BYTE)
                .iconst_0()
                .anewarray(option)
                .invokestatic(ClassDesc.of("java.nio.file.Files"), "write",
                        MethodTypeDesc.of(path, path, ConstantDescs.CD_byte.arrayType(),
                                option.arrayType()))
                .pop();
    }
}
