package souther.compiler.partition;

import souther.compiler.core.Core;
import souther.compiler.inputs.InputReading;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the answers a reading of the input keeps hold, gone through object by object: the fields of
 * each, what a deferred working out was made with among them, and what a collection holds.
 *
 * <p>Not gone into: the reading of the input itself, which every answer is of, and the nodes of the
 * body, which are the model's.
 */
public final class WhatAnswersHold {

    /** How many places hold a value of each class. */
    private final Map<Class<?>, Integer> held = new HashMap<>();

    private WhatAnswersHold(Object from) {
        Set<Object> met = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Object> open = new ArrayDeque<>();
        open.push(from);
        while (!open.isEmpty()) {
            Object at = open.pop();
            held.merge(at.getClass(), 1, Integer::sum);
            if (at instanceof InputReading || at instanceof Core || !met.add(at)) {
                continue;
            }
            switch (at) {
                case Map<?, ?> map -> map.forEach((key, value) -> {
                    hold(open, key);
                    hold(open, value);
                });
                // One of this compiler's is what its fields hold and not what it hands out.
                case Collection<?> several when !ofThisCompiler(at.getClass()) ->
                        several.forEach(each -> hold(open, each));
                case Optional<?> one -> one.ifPresent(each -> hold(open, each));
                default -> hold(open, at.getClass().isArray() ? elementsOf(at) : fieldsOf(at));
            }
        }
    }

    static WhatAnswersHold of(InputReading read) {
        return new WhatAnswersHold(fieldOf(InputReading.class, "settled", read));
    }

    /** The same, of any one thing and what it holds. */
    public static WhatAnswersHold heldBy(Object from) {
        return new WhatAnswersHold(from);
    }

    /** How many places hold a value of {@code kind}. */
    public long places(Class<?> kind) {
        return held.entrySet().stream().filter(each -> kind.isAssignableFrom(each.getKey()))
                .mapToLong(Map.Entry::getValue).sum();
    }

    private static void hold(Deque<Object> open, Object value) {
        if (value instanceof Object[] several) {
            Arrays.stream(several).forEach(each -> hold(open, each));
        } else if (value != null) {
            open.push(value);
        }
    }

    private static Object[] elementsOf(Object array) {
        Object[] out = new Object[array.getClass().getComponentType().isPrimitive() ? 0
                : Array.getLength(array)];
        Arrays.setAll(out, at -> Array.get(array, at));
        return out;
    }

    /** What the fields of {@code at} hold, where its class is one of this compiler's. */
    private static Object[] fieldsOf(Object at) {
        return fieldsIn(at.getClass()).stream()
                .map(field -> valueOf(field, at)).toArray();
    }

    private static boolean ofThisCompiler(Class<?> of) {
        return of.getName().startsWith("souther.");
    }

    private static Collection<Field> fieldsIn(Class<?> of) {
        return FIELDS.computeIfAbsent(of, each -> {
            Collection<Field> out = new ArrayDeque<>();
            for (Class<?> in = each; in != null && ofThisCompiler(in);
                    in = in.getSuperclass()) {
                for (Field field : in.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                            && !field.getType().isPrimitive()) {
                        field.setAccessible(true);
                        out.add(field);
                    }
                }
            }
            return out;
        });
    }

    private static final Map<Class<?>, Collection<Field>> FIELDS = new HashMap<>();

    private static Object fieldOf(Class<?> in, String name, Object of) {
        try {
            Field field = in.getDeclaredField(name);
            field.setAccessible(true);
            return valueOf(field, of);
        } catch (NoSuchFieldException missing) {
            throw new AssertionError(missing);
        }
    }

    private static Object valueOf(Field field, Object of) {
        try {
            return field.get(of);
        } catch (IllegalAccessException refused) {
            throw new AssertionError(refused);
        }
    }
}
