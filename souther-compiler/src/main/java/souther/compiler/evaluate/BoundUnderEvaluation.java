package souther.compiler.evaluate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import souther.compiler.semantics.CaseMapping;
import souther.runtime.Admissions;
import souther.runtime.ConstraintViolation;
import souther.runtime.Lists;
import souther.runtime.Maps;
import souther.runtime.Representations;
import souther.runtime.Sets;
import souther.runtime.Strings;
import souther.runtime.TextAdmission;

/**
 * The runtime operations a class generated for evaluating binds as a function, each asking for the
 * evaluation's checkpoint when it is applied.
 *
 * <p>A decoder, an encoder and a crossing's canonicalization hand a runtime operation to something
 * that applies it later — Raoh's {@code map}, an element function a container is walked with — and
 * such a function may be made once and kept: a decoder held as a constant, an element encoder reused
 * for every member. A checkpoint captured when it was made would be the checkpoint of whichever
 * evaluation made it, and a later one applying it would spend that evaluation's budget. So the
 * function an evaluated class binds is one of these, which asks for the checkpoint each time it is
 * applied, as a counted point does, and hands it to the runtime's entry that takes one.
 *
 * <p>The compiler's and not the runtime's, for the reason {@link EvaluationContext} is: only a class
 * generated for evaluating names it, and a class that ships binds the runtime's own operation.
 */
public final class BoundUnderEvaluation {

    private BoundUnderEvaluation() {}

    public static TextAdmission admission(String text) {
        return Strings.admission(text, EvaluationContext.checkpoint());
    }

    /**
     * {@code text} as the language holds it, which is how text is let in everywhere, or null where
     * no {@code String} is that text: it is not a sequence of scalar values, or its canonical form
     * has no place.
     */
    public static String heldAs(String text) {
        return admission(text) instanceof TextAdmission.Admitted held ? held.text() : null;
    }

    /**
     * What {@code mapping} makes of {@code text}, as the run time answers it, or null where the
     * run time has no answer: the text would map to more code points than a string holds.
     */
    public static String mapped(CaseMapping mapping, String text) {
        try {
            return switch (mapping) {
                case CaseMapping.None _ -> text;
                case CaseMapping.Lowercase(CaseMapping of) -> {
                    String inner = mapped(of, text);
                    yield inner == null ? null
                            : Strings.lowercase(inner, EvaluationContext.checkpoint());
                }
                case CaseMapping.Uppercase(CaseMapping of) -> {
                    String inner = mapped(of, text);
                    yield inner == null ? null
                            : Strings.uppercase(inner, EvaluationContext.checkpoint());
                }
            };
        } catch (ConstraintViolation _) {
            return null;
        }
    }

    /**
     * The pieces {@code text} is parted into at the code point {@code separator}, as the run time
     * parts it: a literal separator, with the empty pieces kept.
     */
    public static List<String> parted(String text, int separator) {
        return Strings.split(text, new String(Character.toChars(separator)),
                EvaluationContext.checkpoint());
    }

    public static String admit(String text) {
        return Strings.admit(text, EvaluationContext.checkpoint());
    }

    public static <T> List<T> held(List<T> decoded) {
        return Lists.held(decoded, EvaluationContext.checkpoint());
    }

    public static <T> Set<T> fromList(List<T> xs) {
        return Sets.fromList(xs, EvaluationContext.checkpoint());
    }

    public static <T> List<T> toList(Set<T> s) {
        return Sets.toList(s, EvaluationContext.checkpoint());
    }

    public static <K, V> Map<String, V> mapKeysWith(Function<K, ?> keyFn, Map<K, V> m) {
        return Maps.mapKeysWith(keyFn, m, EvaluationContext.checkpoint());
    }

    public static Object text(Object value) {
        return Admissions.text(value, EvaluationContext.checkpoint());
    }

    public static Object list(Function<Object, Object> element, Object value) {
        return Admissions.list(element, value, EvaluationContext.checkpoint());
    }

    public static Object set(Function<Object, Object> element, Object value) {
        return Admissions.set(element, value, EvaluationContext.checkpoint());
    }

    public static Object map(Function<Object, Object> key, Function<Object, Object> value, Object map) {
        return Admissions.map(key, value, map, EvaluationContext.checkpoint());
    }

    public static Object sortedArray(Object encoded) {
        return Representations.sortedArray(encoded, EvaluationContext.checkpoint());
    }

    public static Object sortedObject(Object encoded) {
        return Representations.sortedObject(encoded, EvaluationContext.checkpoint());
    }

    public static BigDecimal canonicalNumber(BigDecimal amount) {
        return Representations.canonicalNumber(amount, EvaluationContext.checkpoint());
    }
}
