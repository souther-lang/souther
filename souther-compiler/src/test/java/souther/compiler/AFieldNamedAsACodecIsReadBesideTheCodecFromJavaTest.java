package souther.compiler;

import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A data whose fields are called what the codecs are called is one class to Java, with every field
 * read under the name the model gave it. The codecs are asked of its member type {@code $Codec},
 * which no field can be called, so {@code value.encoder()} is the field and
 * {@code Type.$Codec.encoder()} the codec, in one file (spec §jvm-product).
 */
class AFieldNamedAsACodecIsReadBesideTheCodecFromJavaTest {

    private static final String MODULE = """
            module demo exposing ( Wire )

            data Wire = { encoder: Int, decoder: Int, jsonDecoder: Int, recordDecoder: Int }
            """;

    private static final String CALLER = """
            package caller;

            import demo.Wire;
            import java.util.Map;
            import net.unit8.raoh.Ok;
            import net.unit8.raoh.Path;

            public final class Caller {
                public static String read() {
                    Map<String, Object> written = Map.of(
                            "encoder", 1L, "decoder", 2L, "jsonDecoder", 3L, "recordDecoder", 4L);
                    Wire wire = ((Ok<Wire>) Wire.$Codec.decoder().decode(written, Path.ROOT)).value();
                    long fields = wire.encoder() * 1000 + wire.decoder() * 100
                            + wire.jsonDecoder() * 10 + wire.recordDecoder();
                    return fields + " " + written.equals(Wire.$Codec.encoder().encode(wire));
                }
            }
            """;

    @Test
    void javaReadsEachFieldAndAsksTheMemberTypeForTheCodecs() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(MODULE));
        classes.put("caller.Caller", Subclasses.compile(classes, "caller.Caller", CALLER));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());

        assertEquals("1234 true", loader.loadClass("caller.Caller").getMethod("read").invoke(null));
    }
}
