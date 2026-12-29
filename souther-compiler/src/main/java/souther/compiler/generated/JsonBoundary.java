package souther.compiler.generated;

import souther.compiler.check.BoundaryInput;
import souther.compiler.check.CrossingMapKey;
import souther.compiler.check.BoundaryOutput;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.GeneratedClasses;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.LeafScalar;
import souther.compiler.types.MapKeyRepresentation;
import souther.compiler.types.MapRule;
import souther.compiler.types.TemporalRule;
import souther.compiler.types.TextRule;
import souther.compiler.types.TypeSymbol;
import souther.runtime.BoundaryScalars;
import souther.runtime.EntryAdmission;
import souther.runtime.Lists;
import souther.runtime.Maps;
import souther.runtime.Representations;
import souther.runtime.Sets;
import souther.runtime.Strings;
import souther.runtime.Temporals;
import souther.runtime.TextAdmission;

import net.unit8.raoh.Err;
import net.unit8.raoh.ErrorCodes;
import net.unit8.raoh.Issues;
import net.unit8.raoh.Ok;
import net.unit8.raoh.Path;
import net.unit8.raoh.Result;
import net.unit8.raoh.decode.Decoder;
import net.unit8.raoh.decode.ObjectDecoders;
import net.unit8.raoh.decode.builtin.StringDecoder;
import net.unit8.raoh.decode.builtin.TemporalDecoder;
import net.unit8.raoh.encode.Encoder;
import net.unit8.raoh.encode.ObjectEncoders;
import net.unit8.raoh.json.JsonDecoders;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A value crossing between JSON and the classes this compilation generated.
 *
 * <p>A boundary shape is not always a class. A data has a generated {@code jsonDecoder()} and
 * {@code encoder()} that read and write it whole; a primitive, a list, a set and a map have no class
 * of their own, so the decoder for one is composed here out of the ones that do. That composition is
 * the same question the generated codecs answer for a data's fields, and it is answered in one place
 * so the two cannot spell a value differently — {@code CodecGen} emits it as bytecode, and this is
 * the same rules in Java for the shapes no class was emitted for.
 *
 * <p>Nothing here says anything to a reader. What went wrong comes back as a {@link Read} or as the
 * failure it was, thrown as it was, and whoever asked decides how to say it: {@code souther run} makes a
 * message with a position in the argument vector, which is a thing only it knows about.
 */
public final class JsonBoundary {

    private JsonBoundary() {}

    /** What reading one value from JSON came to. */
    public sealed interface Read {

        /** It read, and this is the value. */
        record Value(Object value) implements Read {}

        /** The decoder refused it, and these are the issues it found, at their paths. */
        record Refused(Issues issues) implements Read {}
    }

    /**
     * {@code raw} read as {@code shape}.
     *
     * <p>Every input a decoder refuses comes back as issues, an array where an object belongs
     * among them. What a decoder throws is therefore not a refusal of the input, and is not turned
     * into one here: it reaches the caller as it was thrown, and so does what a generated codec's
     * factory throws as it is asked for one, wrapped by the reflection that asked. A caller of this
     * repository calls this and {@link #write} through
     * {@link souther.compiler.examples.InvocationFailure#calling}, which tells an abort and a run
     * short of room from a defect.
     */
    public static Read read(ClassLoader loader, BoundaryInput shape, JsonNode raw)
            throws ReflectiveOperationException {
        Decoder<JsonNode, ?> decoder = decoderFor(loader, shape);
        Result<?> result = decoder.decode(raw, net.unit8.raoh.Path.ROOT);
        return result instanceof Ok<?> ok
                ? new Read.Value(ok.value())
                : new Read.Refused(((Err<?>) result).issues());
    }

    /**
     * The decoder for one input type, over the JSON source. {@code --input} is JSON, so the decoders
     * have to be the ones the boundary reads JSON with: a temporal arrives as an ISO string and is
     * parsed, not handed over as a {@code java.time} value. Reading JSON with the neutral-source
     * decoders is what made a {@code Date} input impossible — anywhere, as a parameter or inside a
     * data (issue #119).
     *
     * <p>A data delegates to its generated {@code jsonDecoder()}, so a nested shape, an invariant and
     * a sum's discriminator are all read exactly as they are at the boundary. What is composed here
     * is only what has no class of its own: the primitives and the collections.
     */
    private static Decoder<JsonNode, ?> decoderFor(ClassLoader loader, BoundaryInput shape)
            throws ReflectiveOperationException {
        return switch (shape) {
            case BoundaryInput.Scalar s -> leafDecoder(s.scalar());
            case BoundaryInput.Nominal n ->
                    codecOf(loader, n.name(), SoutherJvmAbi.CodecFactory.JSON_DECODER);
            case BoundaryInput.ListOf l -> JsonDecoders.list(decoderFor(loader, l.element()))
                    .map(elements -> Lists.held(new ArrayList<Object>(elements), EvaluationContext.checkpoint()));
            case BoundaryInput.SetOf s -> JsonDecoders.list(decoderFor(loader, s.element()))
                    .map(elements -> Sets.fromList(new ArrayList<Object>(elements), EvaluationContext.checkpoint()));
            case BoundaryInput.MapOf m -> {
                Decoder<Object, ?> key = keyDecoder(loader, m.key());
                yield JsonDecoders.map(decoderFor(loader, m.value()))
                        .flatMapWithPath((entries, path) -> rekey(key, entries, path));
            }
        };
    }

    /**
     * The decoder for a boundary map's key. A key reaches this already read out of the JSON object
     * that carried it, so what it decodes from is a string rather than a {@code JsonNode} — the
     * neutral source, whichever source the map itself came from. This is the decoder
     * {@code CodecGen.emitKeyDecoder} builds, in Java.
     *
     * <p>Which key types arrive here is not decided again, and is not asked again either: the witness
     * the map-key rule answers with travels in the shape. A named key runs its own decoder, and a
     * lexical one is the string leaf, parsed for a temporal.
     */
    private static Decoder<Object, ?> keyDecoder(ClassLoader loader, CrossingMapKey key)
            throws ReflectiveOperationException {
        return switch (key.representation()) {
            case MapKeyRepresentation.NamedKey n ->
                    codecOf(loader, n.name(), SoutherJvmAbi.CodecFactory.DECODER);
            case MapKeyRepresentation.Text _ -> text();
            // Through the same rules a field's text goes through, for the same reason.
            case MapKeyRepresentation.Lexical l -> temporal(text(), l.leaf());
        };
    }

    /** The string leaf a key is read through. */
    private static StringDecoder<Object> text() {
        return admitted(ObjectDecoders.string());
    }

    /**
     * Text as it arrives, let in: what the generated string leaf does, in Java.
     *
     * <p>{@link Strings#admission} decides it — Unicode 18.0.0's NFC, or why the text is not a
     * {@code String}: it holds half of a surrogate pair, or its canonical value is longer than a
     * {@code String} holds — and {@link #textOf} reports each refusal at the path, as the generated
     * leaf does ({@link TextRule}). Not {@code StringDecoder.normalize()}, which answers for whatever
     * Unicode version this JDK's own {@code java.text.Normalizer} carries.
     * {@link StringDecoder#from} keeps the result a {@link StringDecoder}, so {@link #temporal} can
     * still chain {@code .date()} etc. on it.
     */
    private static <I> StringDecoder<I> admitted(StringDecoder<I> text) {
        // The checkpoint is asked for each time a text is admitted, since the decoder may be kept.
        return StringDecoder.from(text.map(t -> Strings.admission(t, EvaluationContext.checkpoint()))
                .flatMapWithPath(JsonBoundary::textOf));
    }

    /** The text an admission let in, or the failure at {@code path} saying why it is not a
     *  {@code String}. */
    public static Result<String> textOf(TextAdmission admission, Path path) {
        return switch (admission) {
            case TextAdmission.Admitted a -> Result.ok(a.text());
            case TextAdmission.NotText _ ->
                    Result.failCustom(path, TextRule.REFUSED, TextRule.HALF_A_PAIR, Map.of());
            case TextAdmission.NoPlace _ ->
                    Result.failCustom(path, TextRule.REFUSED, TextRule.NO_PLACE, Map.of());
        };
    }

    /**
     * A decoded {@code Map<String, V>} rekeyed by the key type's own decoder, which is where a key's
     * invariant is enforced and a temporal key is parsed.
     *
     * <p>A bad key is reported at that key's own path, and the keys after it are read all the same, so
     * a map with two bad keys says so about both. A {@code String} key is rekeyed like
     * any other: the keys of a decoded object do not pass the string leaf, so leaving them alone is
     * the one place a boundary would hand over text it had not made canonical.
     *
     * <p>Two keys that decode to one key are refused rather than collapsed. Making a key canonical
     * is what lets an object arrive with the same key written twice, and a map holding one entry
     * where the input wrote two is a value the input never described — so the second is a failure at
     * its own key, not the winner of an overwrite. More keys than a {@code Map} holds are a failure
     * at the map, and the reading ends there, since no key after it could be put in either.
     */
    private static Result<Map<Object, Object>> rekey(Decoder<Object, ?> key, Map<String, ?> entries,
                                                     net.unit8.raoh.Path path) {
        // The runtime's builder, which decides whether two keys are one by the equality the map it
        // seals stores them by.
        Map<Object, Object> out = Maps.builder(EvaluationContext.checkpoint());
        Issues issues = Issues.EMPTY;
        for (Map.Entry<String, ?> entry : entries.entrySet()) {
            net.unit8.raoh.Path at = path.append(entry.getKey());
            Result<?> decoded = key.decode(entry.getKey(), at);
            if (decoded instanceof Err<?> err) {
                issues = issues.merge(err.issues());
                continue;
            }
            EntryAdmission admission = Maps.admission(out, ((Ok<?>) decoded).value(), entry.getValue());
            if (admission != EntryAdmission.ADMITTED) {
                issues = issues.merge(refusedEntry(admission, path, at));
                if (admission == EntryAdmission.NO_PLACE) {
                    break;
                }
            }
        }
        return issues.isEmpty() ? new Ok<>(Maps.sealed(out)) : new Err<>(issues);
    }

    /** What an entry of the map at {@code map} is refused with, as the generated decoder's own step
     *  says it ({@link MapRule}): at {@code key} where the key was already read, and at the map
     *  where it has no place for one more. */
    public static Issues refusedEntry(EntryAdmission admission, Path map, Path key) {
        return switch (admission) {
            case ADMITTED -> Issues.EMPTY;
            case SAME_KEY -> ((Err<?>) Result.fail(key, MapRule.DUPLICATE_KEY,
                    MapRule.DUPLICATE_KEY_MESSAGE)).issues();
            case NO_PLACE -> ((Err<?>) Result.failCustom(map, MapRule.REFUSED, MapRule.NO_PLACE,
                    Map.of())).issues();
        };
    }

    /**
     * A decoder of a declared type — {@code jsonDecoder} for a value read from JSON,
     * {@code decoder} for a map key, which is read from the string the object carried. Either
     * erases at the reflection boundary.
     *
     * <p>The name came out of the witness, so it is one a model declared and one this compilation
     * generated a class for, and the class its codecs are asked of answers both. What the asking
     * throws is generated code ending as much as it is a codec missing, so it goes to the caller,
     * which tells the two apart.
     */
    @SuppressWarnings("unchecked")
    private static <I> Decoder<I, ?> codecOf(ClassLoader loader, TypeSymbol type,
                                             SoutherJvmAbi.CodecFactory factory)
            throws ReflectiveOperationException {
        return (Decoder<I, ?>)
                GeneratedClasses.codec(loader, new GeneratedClass.Value(type), factory);
    }

    /** A scalar over the JSON source. Text is the string leaf let in, as the generated JSON decoder
     *  has it. {@code JsonDecoders} has no temporal factory — in JSON a temporal is a string that is
     *  then parsed — so a date reads as that leaf and then {@code .date()}, the same two steps the
     *  generated JSON decoder takes, and through the same rules. */
    private static Decoder<JsonNode, ?> leafDecoder(LeafScalar scalar) {
        return switch (scalar) {
            case STRING -> admitted(JsonDecoders.string());
            case INT -> JsonDecoders.long_();
            case BOOL -> JsonDecoders.bool();
            case DECIMAL -> exactDecimal();
            case DATE, TIME, DATETIME, INSTANT -> temporal(admitted(JsonDecoders.string()), scalar);
        };
    }

    /**
     * A {@code Decimal} read from a JSON number, asking the one question every reading of a bare
     * number asks ({@link BoundaryScalars#decimalRefusal}), as the generated decoder's
     * {@code __decimalNode} does: a {@code double} the reader parsed a fraction into is refused,
     * since it is already the nearest binary value and the decimal that prints may not be the
     * number that was written. Whether a reader keeps the fraction as the decimal it was written is
     * the reader's to be told (Jackson's {@code USE_BIG_DECIMAL_FOR_FLOATS}), and the runner's is.
     * A node that is not a number, and what a {@code NaN} or an infinity carries, are Raoh's: this
     * only extracts the carrier a JSON number holds and asks whether it is exact.
     */
    private static Decoder<JsonNode, BigDecimal> exactDecimal() {
        Decoder<JsonNode, BigDecimal> raoh = JsonDecoders.decimal();
        return (node, path) -> {
            String refusal = node != null && node.isNumber()
                    ? BoundaryScalars.decimalRefusal(node.numberValue()) : null;
            return refusal != null
                    ? Result.failCustom(path, ErrorCodes.TYPE_MISMATCH, refusal,
                            Map.of("expected", "exact number",
                                    "actual", node.numberValue().getClass().getSimpleName()))
                    : raoh.decode(node, path);
        };
    }

    /**
     * A temporal read from text, under the rules the type has wherever it arrives
     * ({@link TemporalRule}).
     *
     * <p>These were {@code string().time()} and its siblings, spelled out beside the generated
     * decoder's own — so a top-level {@code Time} argument took {@code 09:00:00.5} and a top-level
     * {@code Instant} took a leap second, both of which the same types refuse at a data's field. A
     * rule that changes with the way in is not the type's rule, so the text is put to the same
     * question the generated decoder puts ({@link #temporalText}), before Raoh's parse builds the
     * value.
     */
    private static <I> Decoder<I, ?> temporal(StringDecoder<I> text, LeafScalar scalar) {
        TemporalRule rule = TemporalRule.of(scalar);
        StringDecoder<I> guarded = StringDecoder.from(
                text.flatMapWithPath((s, path) -> temporalText(scalar, s, path)));
        TemporalDecoder<I, ?> parsed = switch (scalar) {
            case DATE -> guarded.date();
            case TIME -> guarded.time();
            case DATETIME -> guarded.dateTime();
            case INSTANT -> guarded.iso8601();
            case STRING, INT, BOOL, DECIMAL ->
                    throw new IllegalStateException(scalar + " is not a temporal");
        };
        return rule.guardsValue()
                ? parsed.refine(Temporals::toTheSecond, TemporalRule.REFUSED, TemporalRule.SUB_SECOND)
                : parsed;
    }

    /** The text, or the failure at {@code path} saying why it is not the temporal: what the generated
     *  decoder's own {@code __dateText} and its siblings say. */
    private static Result<String> temporalText(LeafScalar scalar, String text, Path path) {
        String refusal = switch (scalar) {
            case DATE -> Temporals.dateRefusal(text, EvaluationContext.checkpoint());
            case TIME -> Temporals.timeRefusal(text, EvaluationContext.checkpoint());
            case DATETIME -> Temporals.dateTimeRefusal(text, EvaluationContext.checkpoint());
            case INSTANT -> Temporals.instantRefusal(text, EvaluationContext.checkpoint());
            case STRING, INT, BOOL, DECIMAL ->
                    throw new IllegalStateException(scalar + " is not a temporal");
        };
        return refusal == null
                ? Result.ok(text)
                : Result.failCustom(path, TemporalRule.REFUSED, refusal, Map.of());
    }

    /**
     * The output as its declared type writes it. Which encoder that is follows the type the behavior
     * declared, never the class the answer happens to have arrived in: a case of a sum carries no
     * discriminator on its own encoder — only the sum's writes one — so taking the encoder off the
     * runtime value would answer a form the same sum's decoder then refuses.
     *
     * <p>Encoding descends the value by recursion, so a value that nests deeply enough runs the stack
     * out before the writer ever counts a level. A behavior can build a value deeper than anything it
     * was handed, so running out of stack is reachable from input the boundary accepted, and it is
     * the caller's to say.
     */
    public static Object write(ClassLoader loader, String pkg, String behavior,
                               BoundaryOutput out, Object result)
            throws ReflectiveOperationException {
        return switch (out) {
            case BoundaryOutput.Scalar s -> encodeLeaf(s.scalar(), result);
            // A collection output is encoded element by element: the runtime value is a plain
            // Collection/Map, so it carries no encoder() of its own — its elements do.
            case BoundaryOutput.ListOf l ->
                    encodeElements(loader, pkg, behavior, l.element(), (Collection<?>) result);
            // A Set and a Map are put in the order their encoded members give ([#collections]), which
            // is done here as well as in the generated codecs because this is where the shape is still
            // known: encoded, a Set and a List are both a java.util.List, and only one is reordered.
            case BoundaryOutput.SetOf s -> Representations.sortedArray(
                    encodeElements(loader, pkg, behavior, s.element(), (Collection<?>) result),
                    EvaluationContext.checkpoint());
            case BoundaryOutput.MapOf m -> {
                Map<String, Object> encoded = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) result).entrySet()) {
                    encoded.put(encodeKey(loader, m.key(), entry.getKey()),
                            write(loader, pkg, behavior, m.value(), entry.getValue()));
                }
                yield Representations.sortedObject(encoded, EvaluationContext.checkpoint());
            }
            case BoundaryOutput.Nominal n ->
                    encodeThrough(loader, new GeneratedClass.Value(n.name()), result);
            // A union nobody named is generated as the behavior's result type, which is where its
            // encoder is (spec §jvm-anonymous-union). It is the only output with no name in the source, so it is the
            // behavior that says which class to reach for.
            case BoundaryOutput.Cases _ -> encodeThrough(loader,
                    new GeneratedClass.BehaviorResult(pkg, behavior), result);
        };
    }

    /**
     * A map's key, written as the text it crosses as: the leaf's own form for a primitive, and the
     * type's derived encoder for a named key, whatever that name wraps. The same two the bytecode
     * encoder writes ({@code CodecGen.pushKeyRenderer}), which is what keeps the two paths from
     * spelling a key differently.
     */
    private static String encodeKey(ClassLoader loader, CrossingMapKey key, Object value)
            throws ReflectiveOperationException {
        return (String) switch (key.representation()) {
            case MapKeyRepresentation.Lexical l -> encodeLeaf(l.leaf(), value);
            case MapKeyRepresentation.NamedKey n ->
                    encodeThrough(loader, new GeneratedClass.Value(n.name()), value);
        };
    }

    /** {@code result} through the derived {@code encoder()} of the named generated class. Every type
     *  a witness names has one, and so does the class a behavior's anonymous answer is generated as,
     *  so this reads what was emitted rather than asking whether it was. */
    private static Object encodeThrough(ClassLoader loader, GeneratedClass.Encodable of,
                                        Object result) throws ReflectiveOperationException {
        @SuppressWarnings("unchecked")   // the generated class's encoder() erases at the reflection boundary
        Encoder<Object, ?> encoder = (Encoder<Object, ?>)
                GeneratedClasses.codec(loader, of, SoutherJvmAbi.CodecFactory.ENCODER);
        return encoder.encode(result);
    }

    private static List<Object> encodeElements(ClassLoader loader, String pkg, String behavior,
                                               BoundaryOutput element, Collection<?> values)
            throws ReflectiveOperationException {
        List<Object> encoded = new ArrayList<>(values.size());
        for (Object v : values) {
            encoded.add(write(loader, pkg, behavior, element, v));
        }
        return encoded;
    }

    private static Object encodeLeaf(LeafScalar scalar, Object value) {
        return switch (scalar) {
            case STRING -> ObjectEncoders.string().encode((String) value);
            case INT -> ObjectEncoders.long_().encode((Long) value);
            case BOOL -> ObjectEncoders.bool().encode((Boolean) value);
            case DECIMAL -> ObjectEncoders.decimal()
                    .encode(Representations.canonicalNumber((java.math.BigDecimal) value,
                            EvaluationContext.checkpoint()));
            case DATE -> ObjectEncoders.date().encode((java.time.LocalDate) value);
            case TIME -> ObjectEncoders.time().encode((java.time.LocalTime) value);
            case DATETIME -> ObjectEncoders.dateTime().encode((java.time.LocalDateTime) value);
            case INSTANT -> ObjectEncoders.iso8601().encode((java.time.Instant) value);
        };
    }
}
