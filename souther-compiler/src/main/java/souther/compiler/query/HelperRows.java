package souther.compiler.query;

import souther.compiler.ast.Hir;
import souther.compiler.check.Prepared;
import souther.compiler.diag.SourcePos;
import souther.compiler.observe.HelperRowOutcome;
import souther.compiler.source.SourceId;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.SequencedSet;

/**
 * The rows written about one helper, in every source that writes them, and how each ended.
 *
 * <p>Beside {@link Output.RowsRead} and read by none of its readers. What a row about a behavior
 * came to is evidence a measure counts; what a row about a helper came to is whether the helper
 * answers what the row states, and that is all there is of it.
 *
 * @param helper the helper, as its module declares it
 * @param rows   every row written about it, in the order they are written. One nothing came back
 *               for is here as one nothing decided, since it is a row somebody wrote
 */
public record HelperRows(String helper, List<HelperRowOutcome> rows) {

    public HelperRows {
        rows = List.copyOf(rows);
    }

    /** The rows that ended {@code so}. */
    public List<HelperRowOutcome> ended(HelperRowOutcome.Ended so) {
        return rows.stream().filter(row -> row.ended() == so).toList();
    }

    /** Of every helper {@code module} writes rows about, in the order the first row of each is
     *  written. */
    public static List<HelperRows> of(Db db, String module) {
        SequencedSet<SourceId> sources = db.ask(new Front.ExampleSources(module)).value();
        Prepared prepared =
                db.ask(new Shapes.Prepared(module, ModuleReading.WITH_ITS_ROWS)).value();
        if (sources == null || prepared == null) {
            return List.of();
        }
        SequencedMap<String, List<HelperRowOutcome>> byHelper = new LinkedHashMap<>();
        for (SourceId source : sources) {
            Output.Examples.Of observed = db.ask(new Output.Examples(module, source)).value();
            SequencedMap<SourcePos, HelperRowOutcome> cameBack = new LinkedHashMap<>();
            if (observed != null) {
                observed.helperRows().forEach(row -> cameBack.put(row.at(), row));
            }
            for (Prepared.Example block : prepared.forExamplesWrittenIn(source).examples()) {
                if (!(block.subject() instanceof Hir.ExampleSubject.OfAHelper(var helper, var _))) {
                    continue;
                }
                List<HelperRowOutcome> its =
                        byHelper.computeIfAbsent(helper.name(), _ -> new ArrayList<>());
                for (Hir.ExampleRow row : block.read().rows()) {
                    HelperRowOutcome came = cameBack.get(row.pos());
                    its.add(came != null ? came : new HelperRowOutcome(row.pos(), helper.name(),
                            row.identity(), HelperRowOutcome.Ended.NOT_DECIDED));
                }
            }
        }
        List<HelperRows> out = new ArrayList<>();
        byHelper.forEach((helper, rows) -> out.add(new HelperRows(helper, rows)));
        return Collections.unmodifiableList(out);
    }
}
