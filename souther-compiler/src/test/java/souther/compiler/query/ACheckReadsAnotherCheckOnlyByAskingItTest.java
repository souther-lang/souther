package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.conformance.ConformanceCorpus;
import souther.test.ClosedWorldContract;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the check of a module reads, short of the check of another module, reads no check, over
 * every model of the conformance corpora measured in full.
 *
 * <p>A check is what everything after it reads: the observable bodies, the rows, whether a run
 * gets past a call. So a check that reads any of those is waiting on something that is waiting on
 * a check. Within a module that is a check waiting on itself, which the store refuses; across
 * modules it is the check of a caller waiting on the analysis of the module it imports, which
 * answers, and is the same mistake. Asked as a property of what was read rather than as a list of
 * the stages after the check, so a stage added after it is one this already holds.
 */
@ClosedWorldContract
class ACheckReadsAnotherCheckOnlyByAskingItTest {

    @Test
    void nothingACheckReadsReadsACheck() {
        List<String> wrong = new ArrayList<>();
        int read = 0;
        for (ConformanceCorpus corpus : ConformanceCorpus.all()) {
            Db db = corpus.analyse().answered().db();
            Map<Key<?>, Key<?>> readBy = new HashMap<>();
            Deque<Key<?>> left = new ArrayDeque<>();
            for (Key<?> key : db.everyAnswer().keySet()) {
                if (key instanceof Bodies.Checked) {
                    readBy.put(key, key);
                    left.push(key);
                }
            }
            while (!left.isEmpty()) {
                Key<?> next = left.pop();
                for (Key<?> dependency : db.dependenciesOf(next)) {
                    if (dependency instanceof Bodies.Checked && !(next instanceof Bodies.Checked)) {
                        wrong.add(corpus.name() + ": " + dependency + " <- " + path(readBy, next));
                    } else if (readBy.putIfAbsent(dependency, next) == null) {
                        left.push(dependency);
                    }
                }
            }
            read += readBy.size();
        }
        assertEquals(List.of(), wrong);
        assertTrue(read > 0, "no check was answered, so nothing was asked");
    }

    /** What {@code key} was reached through, back to the check it was read for. */
    private static String path(Map<Key<?>, Key<?>> readBy, Key<?> key) {
        List<String> out = new ArrayList<>();
        for (Key<?> at = key; ; at = readBy.get(at)) {
            out.add(at.toString());
            if (readBy.get(at) == at) {
                return String.join(" <- ", out);
            }
        }
    }
}
