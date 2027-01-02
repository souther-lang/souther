package souther.compiler.partition;

import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which value each {@code Bool} position inside an element is asked to hold, and which case each
 * value inside one is asked to be — what a way asks of the elements of its containers that no
 * region places.
 *
 * <p>Apart from what the way asks of the row ({@link TruthsAsked}, {@link Requirements}), because
 * the two say different things where they cannot hold together. Two values asked of one position
 * of the row are a way no row takes. Two values asked of a position inside an element are two
 * elements, and a row whose elements differ meets both — so where these cannot be written
 * together, or beside what the row is asked, it is the composer, which writes the elements of a
 * container alike, that wrote no row, and never the model that has none.
 *
 * <p>Read off the demands and nowhere else: what some element meets ({@link RowDemand.Exists})
 * and what every element meets ({@link RowDemand.ForAll}), each a truth or a case of a position
 * inside the element.
 *
 * @param truths what each position is asked to hold, in the order the way asked them
 * @param cases  each case asked, in the order the way asked them
 */
record ElementWrites(List<RowDemand.ATruth> truths, List<RowDemand.InCases> cases) {

    ElementWrites {
        truths = List.copyOf(truths);
        cases = List.copyOf(cases);
    }

    /** Nothing asked of any element. */
    static final ElementWrites NONE = new ElementWrites(List.of(), List.of());

    /**
     * What {@code asked}, the demands of a way as the row is composed for them, asks the elements
     * of its containers to be written as. A quantifier composed for as a count is a count among
     * them, and its container is written with elements chosen to meet it: it is asked of them
     * there and not here as well. What every element meets is asked of none where {@code region},
     * what the way leaves, leaves the container none.
     */
    static ElementWrites of(List<OnTheWay.TakenIn> asked, SearchRegion region) {
        List<RowDemand.ATruth> truths = new ArrayList<>();
        List<RowDemand.InCases> cases = new ArrayList<>();
        for (OnTheWay.TakenIn each : asked) {
            // One an element meets several ways is written once one of them is chosen, and
            // until then asks nothing of an element written alike.
            if (!RowDemand.writtenAlikeAsItStands(each.demand())) {
                continue;
            }
            List<RowDemand.OfAnElement> ofAnElement = switch (each.demand()) {
                case RowDemand.Exists exists -> exists.ofAnElement().theWay();
                case RowDemand.ForAll every -> holdsNone(every, region) ? List.of()
                        : every.ofEachElement().theWay();
                case RowDemand.Relational _, RowDemand.ATruth _, RowDemand.SoMany _,
                     RowDemand.OnARemainder _, RowDemand.OneValueAtBoth _,
                     RowDemand.ForTheRun _ -> List.of();
            };
            for (RowDemand.OfAnElement one : ofAnElement) {
                switch (one) {
                    case RowDemand.ATruth truth -> truths.add(truth);
                    case RowDemand.InCases inCases -> cases.add(inCases);
                    case RowDemand.Relational _, RowDemand.SameAs _, RowDemand.DifferentFrom _,
                         RowDemand.KeyedAs _, RowDemand.NotKeyedAs _, RowDemand.WithinIt _ -> { }
                }
            }
        }
        return new ElementWrites(truths, cases);
    }

    /** Whether the container {@code every} is over holds none wherever {@code region} says. */
    private static boolean holdsNone(RowDemand.ForAll every, SearchRegion region) {
        return every.holdingNone().constraint() instanceof TakenConstraint.Affine none
                && TakenConstraint.holdsOverTheRunsOf(none.form(), none.rel(), region);
    }

    /**
     * {@code asked} with every case asked here as well, or the position the two ask for two
     * cases: a value inside an element asked to be what another value there is not.
     */
    Requirements.Merge requiredBeside(Requirements asked) {
        Requirements out = asked;
        for (RowDemand.InCases each : cases) {
            Requirements.Merge both = out.merge(each.requirements());
            if (!(both instanceof Requirements.Merge.Merged(Requirements merged))) {
                return both;
            }
            out = merged;
        }
        return new Requirements.Merge.Merged(out);
    }

    /**
     * {@code asked} with every truth asked here as well, each at the position {@code standing}
     * says its name stands at — or the position asked for both values.
     */
    TruthsAsked.Merge truthsBeside(TruthsAsked asked, Map<TermPath, TermPath> standing) {
        List<RowDemand.ATruth> all = new ArrayList<>();
        asked.at().forEach((at, held) -> all.add(new RowDemand.ATruth(at, held)));
        for (RowDemand.ATruth each : truths) {
            all.add(new RowDemand.ATruth(standing.getOrDefault(each.at(), each.at()),
                    each.held()));
        }
        return TruthsAsked.of(all);
    }

    /** Every position a truth is asked at here, which a row writes a value at. */
    Set<TermPath> truthsAt() {
        Set<TermPath> out = new LinkedHashSet<>();
        truths.forEach(each -> out.add(each.at()));
        return out;
    }

    /** The position named where these could not be written beside what the row is asked, as a
     *  sentence an author reads. */
    static SearchMessage writtenAlike(TermPath at) {
        return new SearchMessage.ElementsWrittenAlikeAreAskedTwoValues(String.valueOf(at));
    }
}
