package souther.compiler;

import souther.compiler.generated.JsonBoundary;
import souther.compiler.jvm.ClassFileImage;
import souther.runtime.PersistentHashMap;
import souther.runtime.PersistentHashSet;
import souther.runtime.PersistentVector;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * What a decoder reads into a {@code List}, a {@code Set} or a {@code Map} is the runtime's own
 * collection, so it is handed on without being let in again and is read by the language's index
 * (spec {@code [#what-the-domain-built-is-not-let-in-again]}). Asked of each collection, as a data's
 * field and as a behavior's sole input, and of both decoders that read one: the one a data
 * generates and the one the JSON boundary composes for a collection with no class of its own.
 */
class WhatADecoderHandsOnIsTheRuntimesOwnCollectionTest {

    private static final String MODULE = """
            module demo
            data Bag = { xs: List<String>, ids: Set<String>, rates: Map<String, Int> }
            behavior takeBag : (b: Bag) -> Int
            let takeBag (b) = List.length(b.xs)
            behavior takeList : (xs: List<String>) -> Int
            let takeList (xs) = List.length(xs)
            behavior takeSet : (ids: Set<String>) -> Int
            let takeSet (ids) = Set.size(ids)
            behavior takeMap : (rates: Map<String, Int>) -> Int
            let takeMap (rates) = Map.size(rates)
            """;

    private static final String BAG = """
            {"xs": ["a"], "ids": ["b"], "rates": {"c": 1}}""";

    @Test
    void aDataGeneratedDecoderHoldsItsFieldsAsTheRuntimesCollections() throws Exception {
        Map<String, ClassFileImage> classes = Compiler.compile(MODULE);
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Object bag = Codecs.decoded(loader, "demo.Bag",
                Map.of("xs", List.of("a"), "ids", List.of("b"), "rates", Map.of("c", 1L)));

        assertTheRuntimesOwn(loader, bag);
    }

    @Test
    void aDataReadFromJsonHoldsItsFieldsAsTheRuntimesCollections() throws Exception {
        Object bag = valueOf(Crossing.reading(MODULE, "demo", "takeBag", BAG));
        assertTheRuntimesOwn(bag.getClass().getClassLoader(), bag);
    }

    @Test
    void aCollectionReadFromJsonAsAnInputIsTheRuntimesOwn() throws Exception {
        assertInstanceOf(PersistentVector.class,
                valueOf(Crossing.reading(MODULE, "demo", "takeList", "[\"a\"]")));
        assertInstanceOf(PersistentHashSet.class,
                valueOf(Crossing.reading(MODULE, "demo", "takeSet", "[\"b\"]")));
        assertInstanceOf(PersistentHashMap.class,
                valueOf(Crossing.reading(MODULE, "demo", "takeMap", "{\"c\": 1}")));
    }

    private static Object valueOf(JsonBoundary.Read read) {
        return assertInstanceOf(JsonBoundary.Read.Value.class, read).value();
    }

    private static void assertTheRuntimesOwn(ClassLoader loader, Object bag) throws Exception {
        Class<?> type = loader.loadClass("demo.Bag");
        assertInstanceOf(PersistentVector.class, type.getMethod("xs").invoke(bag));
        assertInstanceOf(PersistentHashSet.class, type.getMethod("ids").invoke(bag));
        assertInstanceOf(PersistentHashMap.class, type.getMethod("rates").invoke(bag));
    }
}
