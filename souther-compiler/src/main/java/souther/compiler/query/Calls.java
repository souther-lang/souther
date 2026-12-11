package souther.compiler.query;

import java.util.LinkedHashMap;
import java.util.Map;
import souther.compiler.calls.CallStructure;
import souther.compiler.calls.CallsOfABody;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.BehaviorBodies;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.types.ValueName;

/**
 * The calls each body of a module makes.
 *
 * <p>Read off the body alone, and of the tree an analysis reads: no row is run and no rule of the
 * body is read for it, so it is answered for a model with no {@code example} in it.
 */
public final class Calls {

    private Calls() {}

    /**
     * The {@link CallStructure} of every behavior of the module a {@code let} implements, by the
     * behavior's name.
     *
     * <p>A behavior with no body to read is absent: one the model leaves to be supplied, one not
     * written yet, and a composition, whose stages are routed and not written as a body.
     */
    public record Structures(String name) implements Key<Map<String, CallStructure>> {

        @Override
        public String module() {
            return name;
        }

        @Override
        public Answer<Map<String, CallStructure>> compute(Db db) {
            Answer<Bodies.Elaborated> checked = db.ask(new Bodies.Observable(name));
            if (!checked.present()) {
                return Answer.absent();
            }
            Map<String, CallStructure> out = new LinkedHashMap<>();
            for (Map.Entry<String, AnalysisBody> each
                    : checked.value().analysisBodies().entrySet()) {
                out.put(each.getKey(), CallsOfABody.of(each.getValue(),
                        behavior -> implementationOf(db, behavior)));
            }
            return Answer.of(Ordered.map(out));
        }

        /** Where the body of {@code behavior} comes from, asked of the module that declares it. */
        private static BehaviorImplementation implementationOf(Db db, ValueName.Behavior behavior) {
            BehaviorBodies bodies = db.ask(new Bodies.Implementation(behavior.module())).value();
            return bodies.of(behavior);
        }
    }
}
