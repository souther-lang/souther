package souther.compiler.calls;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import souther.compiler.check.BehaviorBodies;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.diag.PhysicalPos;
import souther.compiler.diag.QuotedFrom;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.SourceRendering;
import souther.compiler.meta.ModuleMetadata;
import souther.compiler.query.Answer;
import souther.compiler.query.Bodies;
import souther.compiler.query.Calls;
import souther.compiler.query.Compilation;
import souther.compiler.report.DocumentSources;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The calls the behaviors of a compilation make, as the document a tool outside this compiler
 * reads (spec §query-calls).
 *
 * <p>One entry for each behavior asked about, in the order the sources declare them. An entry
 * says where the behavior's body comes from, and carries the {@link CallStructure} where the model
 * writes the body as a {@code let}. A behavior with no such body has no structure and is still an
 * entry, so a reader following a call to it learns that there is nothing to open rather than
 * finding it missing.
 *
 * @param behaviors what each behavior asked about calls
 */
public record CallsDocument(List<Entry> behaviors) {

    /**
     * The version of the document's schema, which is open until a release first ships it and
     * frozen from then on (spec §query-calls).
     */
    public static final int SCHEMA_VERSION = 1;

    /** The schema shipped beside this compiler, which is what a reader validates against. */
    public static final String SCHEMA_RESOURCE = "/souther/calls-schema-" + SCHEMA_VERSION + ".json";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public CallsDocument {
        behaviors = List.copyOf(behaviors);
    }

    /**
     * One behavior and what it calls.
     *
     * @param calls nothing where the model writes no {@code let} for the behavior
     */
    public record Entry(ValueName.Behavior behavior, BehaviorImplementation implementation,
                        Optional<CallStructure> calls) {}

    /**
     * The document for the behaviors {@code module} and {@code behavior} select, each null where
     * it selects all: every behavior of every module, every behavior of one module, or the
     * behaviors of that name.
     */
    public static CallsDocument of(Compilation compilation, String module, String behavior) {
        List<Entry> out = new ArrayList<>();
        for (String each : compilation.modules()) {
            if (module != null && !module.equals(each)) {
                continue;
            }
            Set<String> declared = compilation.declaredBehaviors(each);
            BehaviorBodies bodies = compilation.db().ask(new Bodies.Implementation(each)).value();
            Answer<Map<String, CallStructure>> read =
                    compilation.db().ask(new Calls.Structures(each));
            if (declared == null || bodies == null) {
                continue;
            }
            for (String name : declared) {
                if (behavior != null && !behavior.equals(name)) {
                    continue;
                }
                ValueName.Behavior subject = new ValueName.Behavior(each, name);
                out.add(new Entry(subject, bodies.of(subject), read.present()
                        ? Optional.ofNullable(read.value().get(name)) : Optional.empty()));
            }
        }
        return new CallsDocument(out);
    }

    /** The document as JSON, with every place in it resolved against {@code rendering}. */
    public String json(SourceRendering rendering) {
        DocumentSources sources = new DocumentSources(rendering);
        ObjectNode root = JSON.createObjectNode();
        root.put("schemaVersion", SCHEMA_VERSION);
        root.put("compilerVersion", ModuleMetadata.compilerVersion());
        ArrayNode entries = root.putArray("behaviors");
        for (Entry entry : behaviors) {
            ObjectNode out = entries.addObject();
            out.put("module", entry.behavior().module());
            out.put("behavior", entry.behavior().name());
            out.put("implementation", entry.implementation().written());
            entry.calls().ifPresent(calls -> structure(out.putObject("calls"), calls, sources));
        }
        // After everything that names a source, because the table is of the identities written.
        ObjectNode table = root.putObject("sources");
        sources.table().forEach(table::put);
        return root.toPrettyString();
    }

    private static void structure(ObjectNode into, CallStructure structure,
                                  DocumentSources sources) {
        switch (structure) {
            case CallStructure.InOrder(List<CallStructure> of) -> {
                into.put("kind", "sequence");
                ArrayNode parts = into.putArray("of");
                of.forEach(part -> structure(parts.addObject(), part, sources));
            }
            case CallStructure.OneOf(SourcePos at, List<CallStructure.Arm> arms) -> {
                into.put("kind", "choice");
                place(into, at, sources);
                ArrayNode out = into.putArray("arms");
                for (CallStructure.Arm arm : arms) {
                    ObjectNode one = out.addObject();
                    taken(one.putObject("when"), arm.when(), sources);
                    structure(one.putObject("then"), arm.then(), sources);
                }
            }
            case CallStructure.Called(ValueName.Behavior behavior, BehaviorImplementation how,
                                      SourcePos at) -> {
                into.put("kind", "call");
                into.put("module", behavior.module());
                into.put("behavior", behavior.name());
                into.put("implementation", how.written());
                place(into, at, sources);
            }
            case CallStructure.Answered(Optional<TypeSymbol> as) -> {
                into.put("kind", "answer");
                ObjectNode result = into.putObject("result");
                if (as.isPresent()) {
                    result.put("kind", "case");
                    type(result.putObject("case"), as.get());
                } else {
                    result.put("kind", "unknown");
                }
            }
            case CallStructure.NotRead(CallStructure.Why why, SourcePos at) -> {
                into.put("kind", "undetermined");
                into.put("reason", why.word());
                place(into, at, sources);
            }
        }
    }

    private static void taken(ObjectNode into, CallStructure.Taken taken,
                              DocumentSources sources) {
        switch (taken) {
            case CallStructure.Taken.ACondition(SourcePos condition, boolean held) -> {
                into.put("kind", "condition");
                place(into, condition, sources);
                into.put("held", held);
            }
            case CallStructure.Taken.ACase(List<TypeSymbol> cases) -> {
                into.put("kind", "case");
                ArrayNode out = into.putArray("cases");
                cases.forEach(each -> type(out.addObject(), each));
            }
            case CallStructure.Taken.ItWasBuilt(TypeSymbol type) -> {
                into.put("kind", "built");
                type(into.putObject("type"), type);
            }
            case CallStructure.Taken.ItDeparted(Optional<String> clause) -> {
                into.put("kind", "refused");
                clause.ifPresent(name -> into.put("clause", name));
            }
        }
    }

    /**
     * A type by the module that declares it and its name there, and by its name alone where the
     * language declares it. The two apart, because a name made by joining them is one a reader
     * would have to take apart again.
     */
    private static void type(ObjectNode into, TypeSymbol type) {
        if (type instanceof TypeSymbol.AtModule declared) {
            into.put("module", declared.module());
        }
        into.put("name", type.name());
    }

    /**
     * Where {@code at} is, under {@code at}: the source, and the line and column it stands at as
     * the source is laid out now. Left out for a place in a text this compilation holds no file
     * of, which is code of a module read off the class path.
     */
    private static void place(ObjectNode into, SourcePos at, DocumentSources sources) {
        if (!(at.quotedFrom() instanceof QuotedFrom.ASourceThisCompileHolds held)) {
            return;
        }
        PhysicalPos sits = sources.layouts().resolve(at);
        if (sits == null) {
            return;
        }
        ObjectNode out = into.putObject("at");
        out.put("sourceId", sources.written(held.source()));
        out.put("line", sits.line());
        out.put("column", sits.column());
    }
}
