package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A helper's body reads its parameter at the type the parameter declares, whatever narrower thing a
 * call hands over: a case for its sum, an empty collection for one of the element declared, and
 * either of them inside a collection, an optional or a tuple.
 *
 * <p>Held by a {@code match} over what the parameter holds, which has every case of the declared
 * type to answer for and has none where the type handed over is read instead.
 */
class AHelpersBodyReadsItsParameterAtTheTypeItDeclaresTest {

    @Test
    void whateverTheCallHandsOver() throws Exception {
        Map<String, Long> comesTo = new LinkedHashMap<>();
        comesTo.put("one(Full)", 1L);
        comesTo.put("ofList([ Empty ])", 2L);
        comesTo.put("ofList([])", 9L);
        comesTo.put("ofLists([ [ Full ] ])", 1L);
        comesTo.put("ofLists([ [] ])", 9L);
        comesTo.put("ofLists([])", 9L);
        comesTo.put("ofMap(Map.insert(\"k\", Empty, Map.empty))", 2L);
        comesTo.put("ofMap(Map.empty)", 9L);
        comesTo.put("ofPair((Full, []))", 1L);

        for (Map.Entry<String, Long> each : comesTo.entrySet()) {
            assertEquals(each.getValue(), answerOf(each.getKey()), each.getKey());
        }
    }

    private static Object answerOf(String expression) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data Full
                data Empty
                data Level = Full | Empty

                let one (level: Level): Int = match level with
                    | Full -> 1
                    | Empty -> 2
                let ofList (levels: List<Level>): Int = match List.get(0, levels) with
                    | Some level -> match level with
                        | Full -> 1
                        | Empty -> 2
                    | None -> 9
                let ofLists (levels: List<List<Level>>): Int = match List.get(0, levels) with
                    | Some inner -> ofList(inner)
                    | None -> 9
                let ofMap (levels: Map<String, Level>): Int = match Map.get("k", levels) with
                    | Some level -> match level with
                        | Full -> 1
                        | Empty -> 2
                    | None -> 9
                let ofPair (pair: (Level, List<Level>)): Int = {
                    let (level, more) = pair
                    match level with
                        | Full -> 1
                        | Empty -> ofList(more)
                }

                behavior count : (n: Int) -> Int
                let count (n) =
                """ + "    " + expression + "\n"),
                AHelpersBodyReadsItsParameterAtTheTypeItDeclaresTest.class.getClassLoader());
        return Codecs.apply(
                Emitted.behavior(loader, "demo", "count").getConstructor().newInstance(), 2L);
    }
}
