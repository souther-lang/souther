package souther.compiler.partition;

import souther.compiler.check.ComparisonClaim;
import souther.compiler.diag.Localizable;
import souther.compiler.diag.Messages;
import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.check.NarrowedBounds;
import souther.compiler.meaning.AuthoredPointMapping;
import souther.compiler.meaning.Derivation.AComparisonRead.Facing;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.EndSide;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Towards;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.publish.PublishedRuleHandle;
import souther.compiler.publish.PublishedSentence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One line a rule drew, and what a row is owed at each of the points it has.
 *
 * <p>The unit the technique keys on. Domain testing asks for an {@code ON}, an {@code OFF}, an
 * {@code IN} and an {@code OUT} point per border, and the same value can be one role for one border
 * and another role for the next — so what owes them is a border, and nothing else can be asked. The
 * other measure this compiler makes counts how many of a position's classes some row is in, which is
 * a different unit and has no word at all for a row on the far side of a line.
 *
 * <p><b>One reading, whatever the rule cut.</b> Where a border's points are is a question about the
 * order the quantity's own values sit on, and about nothing else — so a bound on a position, a rule
 * relating two positions and a rule over an arithmetic form are read here by one procedure. Written
 * as a procedure per shape of line, the two that existed answered the same question by different
 * reasoning and a third would have been a third reasoning.
 *
 * <p><b>Two totalities and not one.</b> Which points a line has is its rule's ({@link #pointsOf}),
 * and this answers at every one of them: the answer where no row is asked for is a reason
 * ({@link Demand.NotOwed}) rather than an entry left out, so a point that goes missing stops the
 * build where the border is made. Which of the four each point is is the second question
 * ({@link #inEachRole}), and it is answered for all four words — a role can have two points and a
 * role can have none, so a reader walking the points alone is told nothing about the second kind.
 * Held as one map keyed on the role, the two were one answer and a line with two points in a role
 * had nowhere to put the second.
 *
 * <p>Which rule drew it and which line of that rule is {@link #origin}'s, which reading of that line
 * this is is the origin's too, and which of those readings are one line is {@link BoundaryLine}'s.
 * This is not another identity: a border is a line together with what it owes, and two readings of
 * one line owe the same things.
 *
 * @param cut     where the line is: what is cut, and where on it
 * @param origin  the rule that drew it, as this reading met it
 * @param answers one entry per point the line has, and no other
 * @param leftNothing the sides of the line no value stands on, where the rule orders the values
 *                    and a side is where it comes out one way. Neither where none is shown to be,
 *                    which is not a side shown to hold something — see
 *                    {@link #noValueStandsWhereItComesOut}
 * @param threshold which threshold of a computation cut at several places this line is, where it
 *                  cuts one ({@link DerivedValues}). Its ON and OFF points are owed once for each
 *                  threshold and not once for the comparison, because a row at the points of one
 *                  threshold says nothing about where another is
 */
public record Border(BoundaryTarget cut, LineOrigin origin, Map<DomainPoint, PointAnswer> answers,
                     Sides leftNothing, Optional<ThresholdOfADerivedValue> threshold) {

    /** A line that is no place of a computation cut at several places. */
    public Border(BoundaryTarget cut, LineOrigin origin, Map<DomainPoint, PointAnswer> answers,
                  Sides leftNothing) {
        this(cut, origin, answers, leftNothing, Optional.empty());
    }

    /** This line as the threshold {@code place} names. */
    Border atThreshold(ThresholdOfADerivedValue place) {
        return new Border(cut, origin, answers, leftNothing, Optional.of(place));
    }

    /**
     * Which of the two sides of a line something holds of.
     *
     * <p>Two answers and not a set of sides: there are two, and each is asked by name.
     */
    public record Sides(boolean below, boolean above) {

        /** Neither side. */
        public static final Sides NEITHER = new Sides(false, false);

        /** Whether it holds of {@code side}. */
        public boolean of(Towards side) {
            return side == Towards.ABOVE ? above : below;
        }
    }

    public Border {
        if (leftNothing == null || threshold == null) {
            throw new IllegalArgumentException("a border says which sides it knows hold nothing,"
                    + " neither among them, and which place it is of a computation, if any");
        }
        if (answers == null || !answersEveryPoint(answers, pointsOf(origin))) {
            throw new IllegalArgumentException("a border that does not answer at every point its"
                    + " line has: "
                    + (answers == null ? null : DomainPoint.inOneOrder(answers.keySet()))
                    + ", where its rule has " + pointsOf(origin));
        }
        // And an answer at every one of them. A key with nothing under it is the same silence the
        // point set was made total to stop, wearing the shape that was supposed to have refused it.
        if (answers.containsValue(null)) {
            throw new IllegalArgumentException(
                    "a border with a point it names and does not answer: "
                            + DomainPoint.inOneOrder(answers.keySet()));
        }
        // And an answer of the kind the place is. Whether a point names a value or a run of them is
        // the place's own answer, and a border that came back with a region where a value belongs
        // would have every reader of it deciding what it was holding from the shape it happened to
        // have.
        // Walked by the places, because which of them a refusal names is the answer here and a
        // mapping keyed by a place says nothing about the order it was filled in.
        for (DomainPoint point : DomainPoint.inOneOrder(answers.keySet())) {
            PointAnswer answer = answers.get(point);
            boolean atTheLine = answer instanceof PointAnswer.AtLine;
            boolean inARegion = answer instanceof PointAnswer.InRegion;
            if ((atTheLine && !point.againstTheLine())
                    || (inARegion && point.againstTheLine())) {
                throw new IllegalArgumentException("the " + point + " of a border,"
                        + " answered as " + answer);
            }
        }
        // Walked the one way, whatever order the branch that built them filled them in. Everything
        // that shows a border's points in turn reads this, so the order they are shown in is the
        // line's and not a caller's.
        Map<DomainPoint, PointAnswer> ordered = new LinkedHashMap<>();
        for (DomainPoint point : pointsOf(origin)) {
            ordered.put(point, answers.get(point));
        }
        answers = Collections.unmodifiableMap(ordered);
    }

    /**
     * Whether a border answers at each of the points its line has and at no other.
     *
     * <p>Asked of what the points are and not of the order they come in. Which points a line has is
     * one question and which order they are walked in is another, and the check that a border is
     * total is the first of them: a border whose entries were built in some other order answers at
     * the same places. Written as an equality between the keys and the points, it read whichever
     * of the two the collection on the right happened to have.
     */
    private static boolean answersEveryPoint(Map<DomainPoint, PointAnswer> answers,
                                             List<DomainPoint> points) {
        return answers.size() == points.size() && answers.keySet().containsAll(points);
    }

    /**
     * Every point this line has, which is what its rule says and not what a reading found.
     *
     * <p>One derivation, asked where a border is built and again where one is assessed, so that a
     * point cannot go missing between the two. A rule that orders the values has the value it wrote
     * and the value beside it on the side whose class differs; a rule that names a value has that
     * value and the value beside it on each side, both of which are in the class it keeps out. Both
     * have a run either way — which one of them is inside the partition the border bounds is the
     * rule's answer and no part of which point it is.
     */
    public static List<DomainPoint> pointsOf(LineOrigin origin) {
        return pointsOf(origin.lineFacts());
    }

    /** The same, of a line that claims {@code facts}. */
    static List<DomainPoint> pointsOf(LineFacts facts) {
        List<DomainPoint> points = new ArrayList<>();
        points.add(new DomainPoint.AtTheLine());
        switch (facts.claim()) {
            case ComparisonClaim.Cut order -> points.add(new DomainPoint.BesideTheLine(
                    order.valueBelongs().opposite()));
            case ComparisonClaim.Singled _ -> {
                points.add(new DomainPoint.BesideTheLine(Towards.BELOW));
                points.add(new DomainPoint.BesideTheLine(Towards.ABOVE));
            }
        }
        points.add(new DomainPoint.InTheRegion(Towards.BELOW));
        points.add(new DomainPoint.InTheRegion(Towards.ABOVE));
        // Walked in the order the technique names them, and the two sides of a role in the order
        // the values are in. A report that showed a line's points in the order a switch happened
        // to fill them in would move them about as the shapes of line changed, so the order is
        // part of what this answers — and the answer is a sequence, whose own equality sees it.
        // Answered as a set, two orders of these points were one value and nothing downstream
        // could have disagreed with a walk that had them the other way round.
        points.sort(Comparator
                .comparing((DomainPoint point) -> PointRole.of(point, facts.holdsAt(point)))
                .thenComparingInt(point -> point.side() == Towards.BELOW ? 0 : 1));
        return List.copyOf(points);
    }

    /** What this border asks of the rows at one of its points. */
    public Demand demand(DomainPoint point) {
        return answers.get(point).demand();
    }

    /** What this border asks of the rows at one point, and what such a row would be owed for. */
    public PointAnswer answer(DomainPoint point) {
        return answers.get(point);
    }

    /** Which of the four a point of this border is, from where it is and whether the rule holds
     *  there. */
    public PointRole roleOf(DomainPoint point) {
        return PointRole.of(point, holdsAt(point, origin));
    }

    /**
     * Whether no value stands on the side of this line where its rule comes out {@code holding},
     * so that the comparison never comes out that way — whether a rule or the type alone ends the
     * values short of it.
     *
     * <p>A proof read off where the values leave off, and not off the points. Every point on a side
     * can be refused while values lie further out: the run beside the line can be one the order
     * holds nothing in, and the point against it can be outside the class of numbers the values
     * are held to. The range the rules leave has no hole in its middle, so a side starting past
     * its end holds nothing at all.
     *
     * <p>False wherever that was not shown, which is not a side shown to hold something.
     */
    public boolean noValueStandsWhereItComesOut(boolean holding) {
        for (Towards side : Towards.values()) {
            DomainPoint region = new DomainPoint.InTheRegion(side);
            if (answers.containsKey(region) && roleOf(region).inside() == holding) {
                return leftNothing.of(side);
            }
        }
        return false;
    }

    /**
     * What this border has in each of the four roles, every one of them answered.
     *
     * <p>The points classified, with the empty classes said rather than left out. A border's points
     * are places and the roles are what the rule makes of them, so a role can have two points and a
     * role can have none — and a reader walking the points alone is told nothing at all about the
     * second kind. This is the technique's four words answered for, which is a different question
     * from what a row is owed at a place ({@link Demand}) and is not folded into it.
     *
     * <p>Derived here from the points and never kept beside them. A second table would be the same
     * facts written twice, free to disagree the moment either moved.
     */
    public java.util.SequencedMap<PointRole, RoleAnswer> inEachRole() {
        java.util.SequencedMap<PointRole, RoleAnswer> byRole = new LinkedHashMap<>();
        for (PointRole role : PointRole.values()) {
            List<DomainPoint> playing = answers.keySet().stream()
                    .filter(point -> roleOf(point) == role).toList();
            byRole.put(role, playing.isEmpty() ? noPointIs(role) : new RoleAnswer.Played(playing));
        }
        return byRole;
    }

    /**
     * Why no point of this border is one of the four, where the rule accounts for it.
     *
     * <p>Proved from the rule and never read off the emptiness. A role goes unplayed exactly where
     * the class it would be in is the line's own value, which is what a rule that names one leaves:
     * an equality has no {@code IN} point and a disequality no {@code OUT} one, and an order has a
     * point in every role. So an empty role the rule does not account for is not an absence to
     * explain — it is a point that went missing between the rule and the border, wearing the shape
     * of one that never existed.
     *
     * @throws IllegalStateException where the rule accounts for no such absence
     */
    private RoleAnswer noPointIs(PointRole role) {
        boolean holdsHere = holdsAtTheValue(origin);
        if (origin.lineFacts().claim() instanceof ComparisonClaim.Singled
                && role == (holdsHere ? PointRole.IN : PointRole.OUT)) {
            return new RoleAnswer.NoPoint(RoleAnswer.Reason.THE_CLASS_AT_THE_LINE_HOLDS_ONE_VALUE);
        }
        throw new IllegalStateException("no point of " + label() + " is its " + role
                + " point, and its rule accounts for no such absence: " + answers.keySet());
    }


    /**
     * One of this border's points as its role and which side of the line it is on, in the catalog's
     * base language.
     *
     * <p>Which of the four it is, and which side of the line where this border has two of them in
     * that role. A rule that names a value owes a row outside it on each side, and the two are
     * different work — so a name that wrote the role alone would name two points alike.
     */
    public String named(DomainPoint point) {
        return roleOf(point) + Messages.render(sideOf(point), Messages.BASE_LANGUAGE);
    }

    /**
     * Which side of the line this point is on, where saying the role alone would not tell it from
     * another point of this border, and nothing where it would.
     *
     * <p>Written where a sentence needs the words apart from the role — a report says "the OFF
     * point below the line", with the role and the word for a point together. Read off the point
     * alone instead, every border would say a side and an order's one point outside it would be
     * given a side nobody was choosing between.
     */
    public SearchMessage sideOf(DomainPoint at) {
        PointRole role = roleOf(at);
        return sideSaid(at, answers.keySet().stream()
                .anyMatch(each -> !each.equals(at) && roleOf(each) == role));
    }

    /**
     * The same, of {@code point} of a line that claims {@code facts}: which side of it the point is
     * on, where another point of that line plays the same role.
     */
    public static SearchMessage sideOf(LineFacts facts, DomainPoint point) {
        PointRole role = PointRole.of(point, facts.holdsAt(point));
        return sideSaid(point, pointsOf(facts).stream().anyMatch(each -> !each.equals(point)
                && PointRole.of(each, facts.holdsAt(each)) == role));
    }

    private static SearchMessage sideSaid(DomainPoint point, boolean andAnother) {
        if (!andAnother) {
            return new SearchMessage.NothingSaid();
        }
        return point.side() == Towards.BELOW ? new SearchMessage.BelowTheLine()
                : new SearchMessage.AboveTheLine();
    }

    /** What this border asks of the rows at the one point playing {@code role}. */
    public Demand demand(PointRole role) {
        return demand(theOne(role));
    }

    /** The same, with what such a row would be owed for. */
    public PointAnswer answer(PointRole role) {
        return answer(theOne(role));
    }

    /** What a row at the one point playing {@code role} would be owed for. */
    public List<OwedPoint> owes(PointRole role) {
        return owes(theOne(role));
    }

    /** How that point relates a row's value to what it is against, or null where none is owed. */
    public String operator(PointRole role) {
        return operator(theOne(role));
    }

    /** What it is against, or null where none is owed. */
    public String against(PointRole role) {
        return against(theOne(role));
    }

    /** How a row there describes itself, or null where none is owed. */
    public String label(PointRole role) {
        return label(theOne(role));
    }

    /**
     * The one point of this border playing {@code role}, for a caller holding a classification
     * rather than a place.
     *
     * <p>A question and never a key. Where a line has one point in a role the two say the same
     * thing, and a caller that has established which shape of line it is holding may ask this way;
     * where it has two — a rule that names a value has a point outside it on each side — the
     * question has two answers and this refuses rather than picking. Answered by picking, everything
     * downstream would go on reading one point per role and the second would be the one nobody
     * reported.
     *
     * @throws IllegalArgumentException where this border has no point in that role, or more than one
     */
    public DomainPoint theOne(PointRole role) {
        List<DomainPoint> playing = answers.keySet().stream()
                .filter(point -> roleOf(point) == role).toList();
        if (playing.size() != 1) {
            throw new IllegalArgumentException("the " + role + " point of " + label() + ", which"
                    + " has " + playing.size() + " of them: " + playing);
        }
        return playing.getFirst();
    }

    /** Whether the rule that drew a line is satisfied by a row at one of its points, which is the
     *  rule's own answer ({@link LineFacts#holdsAt}). */
    private static boolean holdsAt(DomainPoint point, LineOrigin origin) {
        return origin.lineFacts().holdsAt(point);
    }

    /**
     * What a row in one role of this reading would be owed for, which is none where none is asked
     * for and more than one where more than one thing stopped the region.
     *
     * <p>Made here, from the answer that settled both halves at once. Everything that accounts for
     * rows asks this rather than building a point out of the parts it happened to know — which is
     * how a debt came to carry the reading it was met at.
     *
     * <p>Whose account each point falls in is read here as well, and here only. Everything that
     * settled the point has arrived by this line: its own rule, and whatever stops the region
     * beside it. A caller handed the contributors would be deciding it again, and a caller that
     * forgot to decide would measure a body against a line no row written for it is owed.
     */
    public List<OwedPoint> owes(DomainPoint point) {
        return owes(point, placement());
    }

    private List<OwedPoint> owes(DomainPoint point, AuthoredPlacement placement) {
        BorderObligationId line = obligation();
        // The line's own rule is behind every point of it, whatever else settled the region beside
        // it: it is the line a row here stands at or beside, and an author moving it moves the
        // point.
        PointContributions own = PointContributions.by(origin.authoredLine());
        if (line.at().isEmpty()) {
            return ofTheAuthorsLine(point, line, own, placement);
        }
        ReadingSeat here = new ReadingSeat.At(point);
        return switch (answer(point)) {
            case PointAnswer.NotOwed _, PointAnswer.NotWorkedOut _ -> List.of();
            case PointAnswer.AtLine _ -> List.of(
                    new OwedPoint(new BorderObligationPoint.AtLine(line, point),
                            PointAttribution.of(own), here));
            case PointAnswer.InRegion in -> in.claims().stream()
                    .map(claim -> new OwedPoint(new BorderObligationPoint.InRegion(line, point,
                            Optional.of(claim.basis())),
                            PointAttribution.of(own.and(claim.contributions())), here))
                    .toList();
        };
    }

    /**
     * What a comparison a body wrote owes at {@code point} of this reading: the points of its
     * author's line this point is, as {@code authored} says the reading stands to that line.
     *
     * <p>The author's points, because the debt is the author's: two calls put one line on two
     * quantities, and the row owed beside it is owed once. Where on its own quantity each reading
     * stands for one of those points is the reading's ({@link ReadingSeat}), and so is what stopped
     * the run beside it — every claim that settled the region here is this reading's account of it,
     * and none is part of the point.
     *
     * <p>A reading shown to stand at the line stands at the matching point of the author's. One
     * shown to be of the line without being able to tell its sides apart holds what it found about
     * every point of the line of the same kind as this one without settling any of them. One not
     * shown to be a place of the line owes nothing for it, whether it is shown to be no place of it
     * or not shown either way; what the second holds about the line is {@link #holdsOpen}.
     */
    private List<OwedPoint> ofTheAuthorsLine(DomainPoint point, BorderObligationId line,
                                             PointContributions own,
                                             AuthoredPlacement placement) {
        PointContributions settled = settledAt(point, own);
        if (settled == null || !(placement instanceof AuthoredPlacement.Placed placed)) {
            return List.of();
        }
        Optional<DomainPoint> tied = placed.of(point);
        if (tied.isPresent()) {
            return List.of(owedAt(line, tied.get(), settled, new ReadingSeat.At(point),
                    threshold));
        }
        List<OwedPoint> out = new ArrayList<>();
        for (DomainPoint each : pointsOf(line.line().facts())) {
            if (sameKind(each, point)) {
                out.add(owedAt(line, each, settled, new ReadingSeat.Untied(point), threshold));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * How this reading's points stand to the points of the line its author wrote
     * ({@link AuthoredPlacement}), worked out from how the reading stands to that line.
     *
     * <p>Every point of the reading's own line, whether or not a row is owed at it here: which of
     * the author's points a place on the input is, is the same question wherever the values run,
     * and two readings that agree about it are one reading however differently their runs stop.
     */
    public AuthoredPlacement placement() {
        if (obligation().at().isPresent()
                || !(origin instanceof LineOrigin.ComparisonOrigin comparison)) {
            return new AuthoredPlacement.ItsOwn();
        }
        return switch (comparison.authored()) {
            case AuthoredPointMapping.Proven proven -> {
                List<DomainPoint> ofTheLine = pointsOf(obligation().line().facts());
                Map<DomainPoint, Optional<DomainPoint>> points = new LinkedHashMap<>();
                for (DomainPoint each : pointsOf(origin)) {
                    points.put(each, theAuthorsPoint(each, proven).filter(ofTheLine::contains));
                }
                yield new AuthoredPlacement.Placed(points);
            }
            case AuthoredPointMapping.NotAnAuthoredBoundary _,
                 AuthoredPointMapping.SelectsACase _ -> new AuthoredPlacement.NoPlaceOfTheLine();
            case AuthoredPointMapping.Undetermined _ -> new AuthoredPlacement.NotShown();
        };
    }

    /** What settled {@code point} of this reading, from the line's own rule on, or null where no
     *  row is owed there. */
    private PointContributions settledAt(DomainPoint point, PointContributions own) {
        return switch (answer(point)) {
            case PointAnswer.NotOwed _, PointAnswer.NotWorkedOut _ -> null;
            case PointAnswer.AtLine _ -> own;
            case PointAnswer.InRegion in -> {
                PointContributions all = own;
                for (RegionClaim claim : in.claims()) {
                    all = all.and(claim.contributions());
                }
                yield all;
            }
        };
    }

    /** Whether {@code one} and {@code other} are the same one of the four, either side. */
    private static boolean sameKind(DomainPoint one, DomainPoint other) {
        return switch (one) {
            case DomainPoint.AtTheLine _ -> other instanceof DomainPoint.AtTheLine;
            case DomainPoint.BesideTheLine _ -> other instanceof DomainPoint.BesideTheLine;
            case DomainPoint.InTheRegion _ -> other instanceof DomainPoint.InTheRegion;
        };
    }

    private static OwedPoint owedAt(BorderObligationId line, DomainPoint point,
                                    PointContributions settled, ReadingSeat seat,
                                    Optional<ThresholdOfADerivedValue> threshold) {
        return new OwedPoint(point.againstTheLine()
                ? new BorderObligationPoint.AtLine(line, point, threshold)
                : new BorderObligationPoint.InRegion(line, point, Optional.empty()),
                PointAttribution.of(settled), seat);
    }

    /**
     * Which point of the author's line {@code point} of this reading is, as {@code proven} says the
     * reading faces it — or nothing where the facing does not say.
     *
     * <p>Where the reading faces its sides a known way that is {@link #faced}. Otherwise a side is
     * told by what the line claims: an order's satisfied side is its satisfied side on any quantity
     * it is drawn on, so a side of this reading is the author's satisfied side exactly where the
     * comparison holds there, and the value the line is at is the author's. Where this reading drew the relation the comparison denies — a
     * statement of several holds each relation one way round, and the comparison may hold where it
     * fails — the relation's satisfied side is the comparison's other one, and what holds at the
     * value is what does not. A value singled out holds on neither side, and which side of it is
     * which is the facing's to say, and nothing's where the facing is not known.
     */
    private Optional<DomainPoint> theAuthorsPoint(DomainPoint point,
                                                  AuthoredPointMapping.Proven proven) {
        // Where the line is the comparison's own relation and this reading's quantity faces the
        // sides it wrote a known way, a side is a side of the left against the right, whatever the
        // reading drew it as: the rules can leave one value at an order's end, and the line is
        // then a value singled out where the author wrote an order. A line something else in the
        // definition draws has no two sides of the comparison's written for it, and its claim is
        // what the comparison comes to across it.
        if (proven.itsOwn() && proven.facing() != Facing.NOTHING_WRITTEN) {
            return Optional.of(faced(point, proven.facing() == Facing.TURNED, proven));
        }
        if (point.side() == null) {
            return Optional.of(point);
        }
        Optional<Towards> side = switch (proven.claims()) {
            case ComparisonClaim.Cut authoredCut
                    when origin.lineFacts().claim() instanceof ComparisonClaim.Cut drawn -> {
                Towards holds = drawn.holdsAtTheValue() ? drawn.valueBelongs()
                        : drawn.valueBelongs().opposite();
                Towards authorsHolds = authoredCut.holdsAtTheValue() ? authoredCut.valueBelongs()
                        : authoredCut.valueBelongs().opposite();
                boolean denied = drawn.holdsAtTheValue() != authoredCut.holdsAtTheValue();
                Towards comparisonHolds = denied ? holds.opposite() : holds;
                yield Optional.of(point.side() == comparisonHolds ? authorsHolds
                        : authorsHolds.opposite());
            }
            // A line naming a value fails alike on its two sides, so each side is the author's
            // side of that name.
            case ComparisonClaim.Singled _
                    when origin.lineFacts().claim() instanceof ComparisonClaim.Singled ->
                    Optional.of(point.side());
            default -> Optional.empty();
        };
        return side.map(towards -> sideOf(point, towards));
    }

    /**
     * {@code point} as a point of the author's line, for a reading that faces its sides the way
     * {@code turned} says.
     *
     * <p>Two orders cut the same values into the same two classes, and each names the number it is
     * at as one of them. A relation and its denial name different ends of one cut — {@code x <= 1}
     * and {@code x >= 2} are the cut between 1 and 2, named at 1 and at 2 — so the number the
     * reading is at is not always the number the author's line is at. Where it falls in the other
     * class once the sides are faced, the number the reading is at is the value beside the author's
     * line, and the value beside the reading's line is the author's number. Anywhere else the
     * numbers are one and a point is the same kind of point on the side the facing gives it.
     */
    private DomainPoint faced(DomainPoint point, boolean turned,
                              AuthoredPointMapping.Proven proven) {
        if (proven.claims() instanceof ComparisonClaim.Cut authored
                && origin.lineFacts().claim() instanceof ComparisonClaim.Cut drawn
                && (turned ? drawn.valueBelongs().opposite() : drawn.valueBelongs())
                        != authored.valueBelongs()
                && !(point instanceof DomainPoint.InTheRegion)) {
            return point instanceof DomainPoint.AtTheLine
                    ? new DomainPoint.BesideTheLine(authored.valueBelongs().opposite())
                    : new DomainPoint.AtTheLine();
        }
        return point.side() == null ? point
                : sideOf(point, turned ? point.side().opposite() : point.side());
    }

    /** {@code point}, on side {@code towards} of the line. */
    private static DomainPoint sideOf(DomainPoint point, Towards towards) {
        return switch (point) {
            case DomainPoint.BesideTheLine _ -> new DomainPoint.BesideTheLine(towards);
            case DomainPoint.InTheRegion _ -> new DomainPoint.InTheRegion(towards);
            case DomainPoint.AtTheLine at -> at;
        };
    }

    /**
     * Whether this and {@code other} are one reading of one line.
     *
     * <p>What the records' own equality was being used for at the two places that ask it: finding
     * the reading a debt was made from in a later assessment, and keeping one reading's lines from
     * holding one line twice. Neither is asking whether everything about the two values matches —
     * they are asking whether it is the same border, met in the same place, owing the same things.
     *
     * <p><b>The demands and the points they are told apart by, and not what is written beside
     * them.</b> Two readings can ask a row for the same values and owe them to different things —
     * the run below a line the rules already stop the quantity at is owed to the line as well as to
     * that end — so the demands alone would call two borders one; and two can owe no row at one
     * place for one reason and be settled in different places, which are two points no row is owed
     * at ({@link NotOwedPoint}). What settles where a run stops, on the other
     * hand, is settled by the model, while who can move it is a fact about the reading's
     * surroundings and is no part of which border this is.
     *
     * <p>Where it was drawn is asked of the target, which says which place it is
     * ({@link BoundaryTarget#equals}) — the quantity as the value it is and the place on it as a
     * place, so two readings that spelled one level {@code 0} and {@code 0.00} are at one place.
     * Taken apart here instead, this would be a second answer to which place a line is at. What a
     * rule wrote a form's coefficients as is the rule's own text and is the same at every reading of
     * it, so nothing here folds two spellings of one form.
     */
    public boolean sameReadingAs(Border other) {
        if (other == null || !drawnAt().equals(other.drawnAt())) {
            return false;
        }
        if (!answers.keySet().equals(other.answers.keySet())) {
            return false;
        }
        for (DomainPoint point : answers.keySet()) {
            if (!answer(point).demand().sameAs(other.answer(point).demand())) {
                return false;
            }
        }
        // And the points it is told apart by, as this border issues them: what a row is owed for
        // and what no row is owed at, each the value the accounts are made of. Asked of the points
        // rather than worked out again from the answers' parts, so the identity is written once —
        // a second statement of it here is what a point added to the identity there is missing
        // from. As sets, because which of them a reading met first is the order its arrangement
        // was walked in; and without whose each is, which is a fact about the reading's
        // surroundings and no part of which border this is.
        return Set.copyOf(pointsOwed()).equals(Set.copyOf(other.pointsOwed()))
                && Set.copyOf(pointsLeftOut()).equals(Set.copyOf(other.pointsLeftOut()));
    }

    /** Where this line was drawn and what drew it, which two lines are one reading only where they
     *  share ({@link #sameReadingAs}): what a reader filing lines to find one again files them
     *  by. */
    public DrawnAt drawnAt() {
        return new DrawnAt(cut, origin);
    }

    /** Where a line was drawn and what drew it ({@link #drawnAt}). */
    public record DrawnAt(BoundaryTarget cut, LineOrigin origin) {}

    /** The points a row is owed at, without whose each is. */
    private List<BorderObligationPoint> pointsOwed() {
        return owes().stream().map(OwedPoint::point).toList();
    }

    /** The points no row is owed at, without whose each is. */
    private List<NotOwedPoint> pointsLeftOut() {
        return leavesOut().stream().map(LeftOutPoint::point).toList();
    }

    /**
     * Every point of this reading no row is owed at, with whose fact each is, in the order the
     * points are in.
     *
     * <p>The other half of {@link #owes}, read the same way and here for the same reason: what
     * settled a point is the line's own rule and what else the answer names, and whose account the
     * point falls in is concluded from all of it at once. A point a row is owed at and a point none
     * is are then filed by one rule, and a report saying the second under somebody is saying it
     * under whoever the model says it is.
     */
    public List<LeftOutPoint> leavesOut() {
        BorderObligationId line = obligation();
        PointContributions own = PointContributions.by(origin.authoredLine());
        List<LeftOutPoint> out = new ArrayList<>();
        answers.forEach((point, answer) -> {
            if (answer instanceof PointAnswer.NotOwed not) {
                PointContributions settled = own;
                for (RegionClaim claim : not.settledBy()) {
                    settled = settled.and(claim.contributions());
                }
                out.add(new LeftOutPoint(new NotOwedPoint(line, point, not.reason(),
                        not.settledBy().stream().map(RegionClaim::basis).toList()),
                        PointAttribution.of(settled)));
            }
        });
        return List.copyOf(out);
    }

    /** The one point at {@code point} no row is owed at, where no row is owed there
     *  ({@link #leavesOut}). */
    public Optional<LeftOutPoint> leftOutAt(DomainPoint point) {
        return leavesOut().stream().filter(each -> each.point().point().equals(point)).findFirst();
    }

    /** The same over every point this line has, in the order the points are in. */
    public List<OwedPoint> owes() {
        AuthoredPlacement placement = placement();
        return answers.keySet().stream().flatMap(point -> owes(point, placement).stream())
                .toList();
    }

    /**
     * The points of its author's line this reading holds something about without being shown to
     * be a place of the line ({@link AuthoredPointMapping.Undetermined}): every point of the kind
     * of each of its own, held as {@link ReadingSeat.Unresolved}.
     *
     * <p>Not points this border owes. Something outside the comparison decides it here, so this
     * reading is no evidence that the author's line is owed a row at all; what it found holds a
     * point open only where another reading owes it, which is for whoever gathers the readings of
     * the line to say.
     */
    public List<OwedPoint> holdsOpen() {
        AuthoredPlacement placement = placement();
        return answers.keySet().stream()
                .flatMap(point -> holdsOpen(point, placement).stream()).toList();
    }

    /** The same, of what this reading holds at {@code point} of its own. */
    public List<OwedPoint> holdsOpen(DomainPoint point) {
        return holdsOpen(point, placement());
    }

    private List<OwedPoint> holdsOpen(DomainPoint point, AuthoredPlacement placement) {
        if (!(placement instanceof AuthoredPlacement.NotShown)) {
            return List.of();
        }
        BorderObligationId line = obligation();
        PointContributions settled = settledAt(point, PointContributions.by(origin.authoredLine()));
        if (settled == null) {
            return List.of();
        }
        List<OwedPoint> out = new ArrayList<>();
        for (DomainPoint each : pointsOf(line.line().facts())) {
            if (sameKind(each, point)) {
                out.add(owedAt(line, each, settled, new ReadingSeat.Unresolved(point),
                        threshold));
            }
        }
        return List.copyOf(out);
    }

    /**
     * Every point of the author's line a row at {@code point} of this reading would say something
     * about: the ones it owes there, and the ones it holds open there.
     *
     * <p>Something about, and not something that settles. Each comes with where this reading stands
     * to it ({@link OwedPoint#seat}): a row here settles the point only through a reading standing
     * at it ({@link ReadingSeat.At}), and through one that cannot tie its place to the point
     * ({@link ReadingSeat.Untied}) or is not shown to be a place of the line
     * ({@link ReadingSeat.Unresolved}) it is what the reading tried, said against the point and
     * counted neither for it nor against it.
     *
     * <p>Empty for a reading shown to be no place of the line, which owes nothing and holds nothing
     * open. What a row there shows is about no point anybody is owed.
     */
    public List<OwedPoint> about(DomainPoint point) {
        AuthoredPlacement placement = placement();
        List<OwedPoint> out = new ArrayList<>(owes(point, placement));
        out.addAll(holdsOpen(point, placement));
        return List.copyOf(out);
    }

    /**
     * What a row here is owed for, which several readings of this line share.
     *
     * <p>The line the author wrote, without the position it was read at. What folds readings
     * together keys on {@link BoundaryLine}, which is this line and where it was read; this is what
     * such a fold may not cross, and {@code Coverages} holds itself to that where it merges.
     * Everything that says where a row would go reads {@link #cut}.
     *
     * <p>Both are here rather than one being worked out from the other by whoever needs it: a caller
     * deriving a key from the parts it happened to know asks for one clause's row once per position
     * of every behavior carrying the type.
     */
    public BorderObligationId obligation() {
        AuthoredLine line = origin.authoredLine();
        return new BorderObligationId(line, BorderObligationId.atNoLevel(line.which())
                ? Optional.empty() : Optional.of(cut.at()));
    }

    /** Where the line is, as a report names it. Not what any one of its points asks for: that is
     *  {@link #label(PointRole)}, and the two differ at three of the four. */
    public String label() {
        return cut.label();
    }

    /**
     * The left of the line, qualified by the behavior it is an input of, as a report indexes by.
     *
     * <p>Asked of the shape of the line rather than of a field every shape was assumed to have,
     * because what a line is drawn on is not always a position: a line between two positions is on
     * neither of them and a line over a form is on none of them, and each shape says how it is
     * named.
     *
     * <p><b>Not what tells one line from another.</b> A quantity over more than one position is
     * named after the left of it, so every line from one position to a field of a sum has this same
     * word — a heading a reader groups under, and half of a line where there are two. What says
     * which line it is, is the whole of what it was drawn at ({@link #cut}); what a report writes to
     * be read is {@link #label}, and what a document publishes beside this is the other end.
     */
    public String axis() {
        return cut.named();
    }

    /** How one point relates a row's value to what it is against, or null where none is owed. */
    public String operator(DomainPoint point) {
        Criterion criterion = demand(point).criterion();
        return criterion == null ? null : criterion.operator();
    }

    /** How one point relates a row's value to what it is against, as the catalog's phrase, or null
     *  where none is owed. */
    public Localizable asked(DomainPoint point) {
        Criterion criterion = demand(point).criterion();
        return criterion == null ? null
                : Localizable.of(criterion.askedAs(), criterion.written(cut.of()));
    }

    /** What that point is against, or null where none is owed. */
    public String against(DomainPoint point) {
        Criterion criterion = demand(point).criterion();
        // Asked of the criterion, which is what knows whether it is written against a level or
        // against a run of them. Two of the four points name a level and two name a run, and a
        // reader that took a level from every shape wrote a value inside a run as though it were
        // the run.
        return criterion == null ? null : criterion.written(cut.of());
    }

    /** The rule that drew this line, as what a report writes about it, with {@code places} asked
     *  where the rule is one found by where it is written. */
    public PublishedSentence describe(PublishedRuleHandle.WhereARuleIs places) {
        return origin.describe(places);
    }

    /**
     * The class a row at one point of this line falls in, as one line of a class list is written.
     *
     * <p>One place, because more than one reader names it: the document a consumer joins a finding
     * to its item by, the class a generated row is offered against, and a block that shows the line
     * whosever the row at each point is. Written once per reader, the spellings agreed for a point
     * on the line and had nothing to say to each other away from it.
     *
     * <p>A point on the line is the value it is at. A point away from it carries the relation as
     * well, because what it is against alone names the border there rather than the side of it a row
     * is owed in.
     */
    public String said(DomainPoint point) {
        return point.againstTheLine() ? axis() + " = " + against(point)
                : axis() + " " + operator(point) + " " + against(point);
    }

    /**
     * How a row at one point of this border describes itself.
     *
     * <p>What the generator writes on the row it offers, so that a row and the note about the point
     * it stands for name it the same way. Null where nothing is owed in this role — there is no row
     * to label.
     */
    public String label(DomainPoint point) {
        Criterion criterion = demand(point).criterion();
        return criterion == null ? null : label(criterion);
    }

    /** The same of a criterion this border owes, for a caller that is holding one rather than a
     *  role. One spelling, so that what a search reports and what a report prints agree. */
    public String label(Criterion criterion) {
        // A run names the quantity itself, because that is how a range of it reads — `10 < n <= 20`
        // and not `n in 10 < n <= 20`. The two shapes that name a level do not, so the quantity is
        // written in front of them here.
        return criterion instanceof Criterion.Within
                ? criterion.written(cut.of())
                : cut.left() + " " + criterion.asked(cut.of());
    }

    /**
     * The border a rule drew.
     *
     * <p>Total, and never null. Whether the quantity reaches the line is settled before this and by
     * two different things: a comparison is asked through {@link #reaches} where its rule is read,
     * and comes here only where the answer was yes ({@code ComparisonAssessment.OutsideTheDomain});
     * a bound is not asked at all, because its line is an end of what it leaves and so is never
     * outside it. The check below holds the second of those, which is an invariant of this compiler
     * rather than anything a model states.
     *
     * <p>It used to be a third reading of the same question, answered with a null the two callers
     * dropped without a word: a rule of the model went unmeasured, nothing recorded that it had, and
     * the measure came back saying the behavior's rules draw no line anywhere (issue #1079).
     *
     * <p><b>Where the rule stops is not where a row is written.</b> The two are one value on a
     * carrier that steps, because a strict end is moved onto the value it leaves before it ever gets
     * here — {@code value > 5} on an {@code Int} arrives as an inclusive 6. A carrier with no step
     * has no such move, so {@code value > 5.0m} arrives as an exclusive 5, and the point against
     * that line is a value the order cannot name. Both are lines. Which value each of the four
     * points stands at is asked of the order below, and never read off the cut.
     *
     * @param within what the rules leave the quantity, on the quantity's own order. Null where they
     *               leave it everything
     */
    public static Border at(BoundaryTarget target, LineOrigin origin, NumericDomain.Bounds within) {
        return at(target, origin, within, List.of());
    }

    /**
     * The same, told where else the rules part this quantity's values.
     *
     * <p>Which is what the two points away from the line are read off. An {@code IN} point is inside
     * the partition this border bounds; read as everything past the line, it runs to the end of the
     * order, and a row past the next line along answers for it while the partition between them has
     * nothing in it (issue #880). The two are the same only where the quantity has one line through
     * it, which is why nothing noticed for as long as a border was built one rule at a time.
     *
     * @param parted every place the rules part this quantity's values, this border's own among them
     *               or not
     */
    public static Border at(BoundaryTarget target, LineOrigin origin, NumericDomain.Bounds within,
                            List<Parting> parted) {
        return at(target, origin, within, parted, NarrowedBounds.NOTHING);
    }

    /**
     * The same, told what the value the position sits in leaves it and which declarations hold each
     * end of that.
     *
     * <p>Which is what a run stopping at one of those ends is owed to besides the line it lies
     * against. Carried from the reading that placed the end, because nothing downstream can work it
     * out: an end is where every rule about the position leaves off, and the number it leaves off at
     * says nothing about who moved it.
     *
     * <p><b>The reading and not the names it came to.</b> What {@code within} leaves this quantity
     * is a second reading — the behavior's own rules are in it, and the record's reading knows
     * nothing of them — so the two can stop the position in different places, and a name worked out
     * against one of them says nothing about the other. Which is why what arrives here is something
     * that can be asked about an end, rather than an answer already given about somebody else's.
     */
    public static Border at(BoundaryTarget target, LineOrigin origin, NumericDomain.Bounds within,
                            List<Parting> parted, NarrowedBounds narrowed) {
        return at(target, origin, within, ExactAnswer.held(parted), narrowed);
    }

    /**
     * The same, where the places the other rules part this quantity may include one that was not
     * worked out.
     *
     * <p>A place that was not worked out is not a place with nothing at it: the runs of the
     * arrangement lie between the places, so with one missing none of them is known to be the run
     * it looks like. Every point a comparison reads off the arrangement is then answered as not
     * worked out, and the points at the line, which the order alone answers, are asked as they
     * always are. A bound reads nothing off it: its run is what the rules leave, which no other
     * rule's place moves.
     *
     * @param parted every place the rules part this quantity's values, or the way one of them was
     *               not worked out
     */
    public static Border at(BoundaryTarget target, LineOrigin origin, NumericDomain.Bounds within,
                            ExactAnswer<List<Parting>> parted, NarrowedBounds narrowed) {
        return at(target, origin, within, HeldValues.NONE, parted, narrowed);
    }

    /**
     * The same, told what the declarations hold the quantity's value to besides where it runs.
     *
     * <p>The ends of a range say nothing of the values between them, so a point inside the range the
     * declarations refuse is refused all the same — and so is a run they leave nothing in.
     * {@code "a"} and {@code "b"} have {@code "aa"} between them on the order of the strings, and none
     * of a position holding one of the two.
     */
    static Border at(BoundaryTarget target, LineOrigin origin, NumericDomain.Bounds within,
                     HeldValues heldTo, ExactAnswer<List<Parting>> parted,
                     NarrowedBounds narrowed) {
        NumericDomain.Bounds reach = within == null ? new NumericDomain.Bounds(null, null) : within;
        HeldByTheLanguage language = target.of().heldByTheLanguage();
        Admissible admissible = new Admissible(reach, heldTo, language);
        LevelSpace space = target.levels();
        Level cut = target.at();
        if (!reaches(cut, () -> seamOf(space, cut, origin), origin.lineFacts().claim(),
                drawnByAnInvariant(origin), Values.within(within))) {
            // Asked and answered by whoever holds the rule. Reaching here is that reader and this
            // one disagreeing about one line, which is not a state a model can put them in.
            throw new IllegalStateException(
                    "a border built on a line the quantity does not reach: " + target.left()
                            + " at " + target.right());
        }
        DomainEnds ends = DomainEnds.leaving(space, cut, reach, narrowed);
        Map<DomainPoint, PointAnswer> demands = new LinkedHashMap<>();
        if (drawnByAnInvariant(origin)) {
            // Not told where the other rules part the values. What a bound asks a row for is a
            // question about what the rules leave, and a body's comparison divides that without
            // moving it. Read against the arrangement, the run a bound leaves would stop at
            // whichever line a body drew next to it, and one clause would owe a different region
            // to each behavior carrying it.
            aBound(demands, origin, target.of(), cut, space, admissible,
                    QuantityArrangement.of(space, List.of(), ends), ends);
            return new Border(target, origin, demands, Sides.NEITHER);
        }
        // Handed over as candidates rather than told apart here. Whether this line is one the
        // others already hold is a question about where the values part, and the arrangement is
        // what answers it — asked here as well, this reading would keep whichever of two lines at
        // one place it met first and the other would go unsaid.
        ExactAnswer<Arranged> arranged = onTheOrderOf(space, parted).flatMap(others ->
                partedBy(target, origin).map(mine -> {
                    List<Parting> all = new ArrayList<>(others);
                    all.addAll(mine);
                    return new Arranged(QuantityArrangement.of(space, all, ends), mine);
                }));
        againstTheLine(demands, origin, cut, space, admissible, ends);
        // Each side runs from the point against the line on that side, where there is one, and from
        // the line itself where there is not: the values one step away are not there to be left out,
        // and everything past the line is then as far from the border as anything gets.
        // The partition this border bounds and the one it keeps out, each without the value against
        // the line — which is that side's own point against the line and is not this one. A side the
        // rules leave nothing in is not a run of the arrangement at all, and that is the answer here
        // too. Each of the two is told which line it is named for: this border's own, which the run
        // it asks for lies one way of. Worked out from the run instead, the two points that share a
        // run — this border's run above and the next border's run below — both started at the same
        // end of it.
        for (Towards side : Towards.values()) {
            demands.put(new DomainPoint.InTheRegion(side), switch (arranged) {
                // Not the run the rules leave nothing in: one of the places the values part was not
                // worked out, so no run beside this line is known to be the one it looks like.
                case ExactAnswer.Unheld<Arranged> unheld ->
                        new PointAnswer.NotWorkedOut(unheld.why());
                case ExactAnswer.Held<Arranged> held ->
                        runOf(space, runBeside(held.value().arrangement(), held.value().mine(), side),
                                held.value().arrangement().emptyBeside(held.value().mine(), side),
                                levelAgainstTheLineOn(demands, origin, side), side, admissible);
            });
        }
        return new Border(target, origin, demands, leftNothing(space, cut, origin, ends));
    }

    /** The arrangement of every place the rules part a quantity, and the places this line's own
     *  rule parts it at. */
    private record Arranged(QuantityArrangement arrangement, List<Parting> mine) {}

    /**
     * The point at the line, and the nearest value on each side of it whose class differs.
     *
     * <p>One law for both shapes of line a body writes. A row is owed at the value the rule wrote,
     * and at the nearest value on a side exactly where the values there fall in another class than
     * that value does — which is one side of a rule that orders the values and both sides of one
     * that names a value. Written as a procedure per shape of line, the second has no way to hold
     * two points of one role, and what it can say instead is that neither neighbour is the nearer.
     *
     * <p>Which of the four each of them is is nobody's choice here: it follows from where the point
     * is and whether the rule holds there ({@link PointRole#of}).
     */
    private static void againstTheLine(Map<DomainPoint, PointAnswer> demands, LineOrigin origin,
                                       Level cut, LevelSpace space, Admissible reach,
                                       DomainEnds ends) {
        switch (origin.lineFacts().claim()) {
            case ComparisonClaim.Cut order -> {
                // The same `at` is the point inside the line of `<= 3000` and the point outside the
                // line of `< 3000`, and neither is the threshold at all where the quantity does not
                // take it: which way to look for the value the rule wrote is the side that value
                // belongs to.
                Towards belongs = order.valueBelongs();
                demands.put(new DomainPoint.AtTheLine(),
                        pointAt(space, cut, belongs, true, reach, ends));
                demands.put(new DomainPoint.BesideTheLine(belongs.opposite()),
                        pointAt(space, cut, belongs.opposite(), false, reach, ends));
            }
            case ComparisonClaim.Singled _ -> {
                // The value itself, and never a value the order names near it: what such a rule
                // names is that value, and a row at the value beside it is a row the rule is not
                // about. Asked of what the rules leave as every other point is, and refused where
                // they refuse the value rather than moved to one they do not.
                demands.put(new DomainPoint.AtTheLine(), admitted(reach, cut)
                        ? new PointAnswer.AtLine(new Criterion.AtTheLevel(cut))
                        : new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                                refusing(ends, cut)));
                for (Towards side : Towards.values()) {
                    demands.put(new DomainPoint.BesideTheLine(side),
                            pointAt(space, cut, side, false, reach, ends));
                }
            }
        }
    }

    /**
     * The run the arrangement leaves on one side of this line.
     *
     * <p>Asked of the places this rule parts the values, and of the side. A rule that orders them
     * parts them at one place and each side of that place is a run of the arrangement; a rule that
     * names a value parts them at two, and the run on a side is the one past the place on that side.
     * Told the line instead of the place, a rule with two of them would have both its runs looked up
     * from whichever place was recorded first.
     */
    private static QuantityArrangement.Run runBeside(QuantityArrangement arrangement,
                                                     List<Parting> mine, Towards side) {
        return arrangement.beside(mine, side);
    }

    /** The value against the line on one side of it, which the run there is asked for without. Null
     *  where the order names no value there, and then the whole run is what is asked for. */
    private static Level levelAgainstTheLineOn(Map<DomainPoint, PointAnswer> demands,
                                               LineOrigin origin, Towards side) {
        boolean atTheLine = origin.lineFacts().claim() instanceof ComparisonClaim.Cut order
                && order.valueBelongs() == side;
        PointAnswer point = demands.get(atTheLine ? new DomainPoint.AtTheLine()
                : new DomainPoint.BesideTheLine(side));
        return point == null ? null : against(point);
    }

    /**
     * Whether the quantity reaches the line at all, which is the one thing about a border that does
     * not depend on the lines beside it.
     *
     * <p>Asked before the lines of one quantity are collected, because a rule that draws nothing has
     * to be reported as drawing nothing rather than joining the arrangement: three times a length is
     * never negative, and a rule comparing one against a negative draws no line for anything to be
     * beside.
     *
     * <p><b>Asked of the side the rule keeps, and of where it parts the values there.</b> A rule
     * draws somewhere exactly when the values it keeps are values the rules leave — so what is asked
     * is one place and not the whole line, and it is the place the rule leaves rather than the
     * number it wrote. Asked at the number, a rule refusing its own threshold on a carrier that
     * counts parts the values one step inside the range and reads as one cutting outside it; asked
     * of both sides, a line beyond the range has the side it refuses pulled back inside and reads as
     * one cutting within.
     *
     * <p>Which keeps a carrier with no step drawing. Such a rule names no value beside its line —
     * the quantity comes arbitrarily close and never arrives — and what it keeps is the line itself,
     * so the question is asked there and answered. Asked as whether the rules leave the line's own
     * value, every strict bound on a {@code Decimal} was read as drawing no line, and a model whose
     * every rule was one came back adequate on the strength of no measure at all.
     *
     * <p><b>And a rule that names a value is asked about that value.</b> What such a rule parts is
     * the one value from every other one, so it divides what the rules leave exactly when they
     * leave the value it names — which is a question about the value and about neither side of it.
     * Put the ordering rule's question, such a rule is asked about the value one step along, and at
     * the top of a range there is none: {@code value /= 100} under {@code value <= 100} would draw
     * no line at all, and a rule of the model would go unmeasured.
     *
     * @param parts where the rule parts the values, of a rule that ordered them. Asked only of
     *              such a rule: one that names a value parts them at no one place
     * @param claim what the rule placed on the values, which is what says which question this is
     * @param values the values the line is asked about
     */
    public static boolean reaches(Level cut, Supplier<ExactAnswer<Seam>> parts,
                                  ComparisonClaim claim,
                                  boolean drawnByAnInvariant, Values values) {
        return switch (claim) {
            case ComparisonClaim.Singled _ -> values.holdAt(cut);
            case ComparisonClaim.Cut order -> {
                Towards kept = order.satisfyingSide();
                ExactAnswer<Seam> seam = parts.get();
                yield standsAt(values::extendTo, cut, seam, kept)
                        // A line with two sides owes a point against the line on each of them, so
                        // the value beside it on the other side is enough for it to be one somebody
                        // can write a row against: the side a rule is satisfied on may hold nothing
                        // while a row at the line settles which way the behavior went. Asked of the
                        // satisfying side alone, a guard the declarations can never satisfy took
                        // its whole line with it, and the row showing the behavior going the other
                        // way was never asked for.
                        //
                        // Where the other side leaves off, and not the number the rule wrote. The
                        // number is on one side or the other depending on how the rule was spelled:
                        // `n >= 1` and `n > 0` draw one line, and the first wrote the value beside
                        // it on the kept side — asked at that, a row at nought arriving went
                        // unasked under one spelling and not the other.
                        //
                        // The line and not the whole of the other side. Every value a length takes
                        // is above a line drawn below zero, and the rule divides them into nothing
                        // — asked of that side, a rule that puts everything in one class came back
                        // as one with two.
                        //
                        // Nothing outside a bound can be constructed, so a bound has no second side
                        // for a value beside the line to settle anything about.
                        || (!drawnByAnInvariant
                                && standsAt(values::extendTo, cut, seam, kept.opposite()));
            }
        };
    }

    /**
     * What {@link #reaches} asks of the values a line is drawn through.
     *
     * <p><b>Two questions, because the two kinds of rule ask different ones.</b> A rule that orders
     * the values around its line divides them wherever they run either side of it, so a value taken
     * out at the line leaves it dividing: under {@code x /= 10}, {@code x >= 10} still parts nine
     * from eleven. That is a question about extent. A rule that names a value parts that value from
     * the rest, so it draws a line exactly where a value stands there — and not where the values
     * merely run past it, which they do around a hole, nor where they come arbitrarily near it on an
     * order that fills. That is a question about one value, whatever order it is on.
     */
    interface Values {

        /** Whether the values run as far as {@code level}: its own value, or arbitrarily near it
         *  from either side of a strict end. */
        boolean extendTo(Level level);

        /** Whether a value stands at {@code level} — that one value, and nothing near it. */
        boolean holdAt(Level level);

        /**
         * Whether a value stands anywhere on the {@code side} of {@code level}: from the level on,
         * where {@code including} it, and strictly past it where not.
         *
         * <p>What is asked of one side of a line, which is every value on that side and not the
         * nearest of them. The nearest may be one the rules leave out — a position held away from
         * five still has four below a line at five — and a decimal has no nearest value at all.
         */
        boolean holdOnSide(Level level, Towards side, boolean including);

        /**
         * The values a range of the quantity leaves, as far as a range can say: how far it runs.
         *
         * <p>Whether a value stands at a level is more than a range holds, so it is answered as
         * though every value inside one stood — which over-states it, the direction that drops no
         * line. For a reader holding a range and nothing it was read from; a region answers both
         * questions ({@link Cutting#reachedIn}). A null range is one nothing bounds, and runs as far
         * as every level.
         */
        static Values within(NumericDomain.Bounds range) {
            return new Values() {
                @Override
                public boolean extendTo(Level level) {
                    return range == null || admits(range, level);
                }

                @Override
                public boolean holdAt(Level level) {
                    return extendTo(level);
                }

                // Over-stated the way {@link #holdAt} is: a range that runs as far as the level is
                // taken to hold values on either side of it.
                @Override
                public boolean holdOnSide(Level level, Towards side, boolean including) {
                    return extendTo(level);
                }
            };
        }
    }

    /**
     * Whether a row stands anywhere on the {@code side} of the line, and not at the line.
     *
     * <p>Every value on that side, and not the nearest one: the nearest may be one the rules leave
     * out, and the side is still there past it. Said in the two ways the order allows. Where it
     * names a value beside the line, the side is that value and everything past it — the values a
     * row can hold there, with nothing between the value and the line for a search to find. Where
     * it names none, as a decimal does, the side is everything strictly past the line, and the line
     * itself is on neither side of itself. Asked of the seam's own answer and not of what the seam
     * leaves, which on such an order is the line.
     *
     * <p>A seam that was not worked out is no proof that nothing stands there.
     */
    static boolean standsBeside(Level cut, ExactAnswer<Seam> parts, Towards side,
                                Values values) {
        if (!(parts instanceof ExactAnswer.Held<Seam>(Seam seam))) {
            return true;
        }
        Level beside = side == Towards.BELOW ? seam.below() : seam.above();
        if (beside == null) {
            return values.holdOnSide(cut, side, false);
        }
        return switch (seam.at().asWritten(beside)) {
            case ExactAnswer.Unheld<Level> _ -> true;
            case ExactAnswer.Held<Level>(Level written) -> values.holdOnSide(written, side, true);
        };
    }

    /**
     * Whether the rules leave a value where this line parts them on one side.
     *
     * <p>The line itself where the seam has nothing to name there in the quantity's own units, which
     * is a rule that wrote a multiple of the quantity and refuses its threshold. The line is where
     * the values part to within one step of the quantity either way, and a caller with no place to
     * ask about has nothing better to ask about than that.
     */
    private static boolean standsAt(Predicate<Level> extendTo, Level cut,
                                    ExactAnswer<Seam> parts, Towards side) {
        return switch (parts) {
            // A line is dropped for a proof that the quantity does not reach it, and a place that
            // was not worked out is no such proof: the line stays, and the border on it says which
            // of its points were not worked out.
            case ExactAnswer.Unheld<Seam> _ -> true;
            case ExactAnswer.Held<Seam> held -> {
                Level leaves = held.value().leaving(side);
                if (leaves == null) {
                    yield extendTo.test(cut);
                }
                // On the order the threshold is on, which is the order the values are asked on.
                yield switch (held.value().at().asWritten(leaves)) {
                    case ExactAnswer.Unheld<Level> _ -> true;
                    case ExactAnswer.Held<Level>(Level written) -> extendTo.test(written);
                };
            }
        };
    }

    /**
     * Whether the extent of {@code within} reaches the place {@code level} is at.
     *
     * <p><b>Not {@link NumericDomain.Bounds#admits}, and the difference is the ends' strictness.</b>
     * That one asks whether a row may hold the value, so an end it stops short of refuses it. This
     * asks whether a line is inside the range at all, and a strict end is at the place its own rule
     * drew — so a rule refusing its own threshold on an order that names no value beside it would
     * be read as drawing nothing, which is what the account above says this exists not to do. Two
     * questions, and a reading shared between them answers one of them wrongly.
     *
     * <p>Compared as numbers wherever the level is one. What the rules leave is written as places,
     * because it is read off the declarations, and a level of a quantity stepping by a third is a
     * number no place is — so the range comes up to the level rather than the level going down to
     * the range ({@link Level#asANumber}). Both are on the quantity's own order by construction: the
     * bounds handed in are the bounds of the thing being cut.
     *
     * <p>And as places where it is not a number, which is an order whose only level is where two
     * positions meet. Nothing there has a number for an end to be lifted to.
     */
    static boolean admits(NumericDomain.Bounds within, Level level) {
        ExactRatio number = level.asANumber();
        if (number == null) {
            Place at = level.asAPlace();
            return (within.min() == null || at.compareTo(within.min().at()) >= 0)
                    && (within.max() == null || at.compareTo(within.max().at()) <= 0);
        }
        return (within.min() == null || reaching(within.min()).compareTo(number) <= 0)
                && (within.max() == null || reaching(within.max()).compareTo(number) >= 0);
    }

    /** One end of a range as the number it stops at. Lifted and never lowered: every count is a
     *  ratio, and a level of a quantity whose own step is no decimal is a number no count is. */
    private static ExactRatio reaching(Endpoint end) {
        return Count.number(end.at()).exactly();
    }

    /**
     * Every border the lines of one behavior draw, each told about the others on its own quantity.
     *
     * <p>One place, so that a quantity is arranged once however many rules cut it. Grouped by what
     * the rule cuts and not by how it was written: a form and any positive multiple of it order the
     * rows the same way, so they are one quantity and their lines are one arrangement.
     */
    public static List<Border> allOf(List<LineDrawn> drawn) {
        return allOf(drawn, Map.of(), new LinesRead(), (one, other) -> false,
                _ -> HeldValues.NONE);
    }

    /**
     * The same, told where else the rules of this behavior part the quantities these lines are on.
     *
     * <p>Because a quantity is arranged once and not once per producer. A line that divides a
     * position leaves its border on the position and its division on the axis; a line that divides
     * one and has no value there leaves its border here. Read apart, the second knew only its own
     * line — a rule cutting at a third beside a rule cutting at a fifth asked for a row anywhere at
     * all, twice — and the first knew both only because the axis happened to carry them.
     *
     * @param alsoParted where the rules part each quantity, in the quantity's own units, by the
     *                   quantity ({@link BorderQuantity#identity})
     * @param apart      whether no row meets two lines at once ({@link ReachingCuts#neverTogether})
     * @param heldTo     what the declarations hold each quantity to besides where it runs
     *                   ({@link BorderQuantity#heldIn})
     */
    public static List<Border> allOf(List<LineDrawn> drawn,
                                     Map<QuantityKey, List<Parting>> alsoParted,
                                     LinesRead read, BiPredicate<LineOrigin, LineOrigin> apart,
                                     Function<BorderQuantity, HeldValues> heldTo) {
        // Collected in the quantity's own units, because that is the only order the lines of one
        // quantity are all on. Two rules can write one quantity at two scales — `3a + 6b > 48` and
        // `a + 2b > 20` run the same way — and the numbers they carry are not comparable until both
        // are read as what they are a multiple of.
        Map<Object, List<Parting>> byQuantity = new LinkedHashMap<>();
        // A quantity one of whose lines has a place that was not worked out. Kept as the way it
        // was not, so that every border on the quantity can say so.
        Map<Object, UnheldNumber> notWorkedOut = new LinkedHashMap<>();
        alsoParted.forEach((key, parted) ->
                byQuantity.computeIfAbsent(key, _ -> new ArrayList<>()).addAll(parted));
        for (LineDrawn each : drawn) {
            // Every line as it was read. Two of them at one place are one place with two lines
            // against it, which the arrangement says and this does not: told apart here, whichever
            // was read first stood for the other and the second line was not written down anywhere.
            Object quantity = each.cuts().quantity();
            switch (partedBy(each)) {
                case ExactAnswer.Held<List<Parting>> held -> byQuantity
                        .computeIfAbsent(quantity, _ -> new ArrayList<>())
                        .addAll(held.value());
                case ExactAnswer.Unheld<List<Parting>> unheld ->
                        notWorkedOut.putIfAbsent(quantity, unheld.why());
            }
        }
        List<Border> out = new ArrayList<>();
        for (LineDrawn each : drawn) {
            // A line that only selects a case of a library's definition has parted the values
            // above and owes no row at its points.
            if (each.by().onlySelectsACase()) {
                continue;
            }
            // And read back into the units this rule wrote, which is what its own quantity measures
            // a row in. A border reads rows through the form it was written as, so a run handed to
            // it in another scale would be held against numbers of a different size.
            ExactRatio per = each.cuts().per();
            // A line beside this one whose place in this rule's units was not worked out leaves the
            // arrangement unknown, and not wider than it was: the run between two lines is read to
            // the next one this can place only if it is known that no line lies between, and here
            // that is the one thing not known.
            ExactAnswer<List<Parting>> beside = inTheUnitsOf(per,
                    besideThe(each.by(),
                            byQuantity.getOrDefault(each.cuts().quantity(), List.of()), apart),
                    notWorkedOut.get(each.cuts().quantity()));
            // One line drawn, one border. Which lines there are was settled by whoever read the
            // rules — a comparison whose line the quantity does not reach is no line, and says so
            // there ({@code ComparisonAssessment.OutsideTheDomain}) — so nothing here decides it
            // again and nothing is dropped for having come back empty.
            //
            // Written down as it is met and again where it lands. One line met twice by this
            // reading is one line, which is why the second of two equal borders is not a border
            // this reading lost — the account is asked of the lines and not of how many times the
            // loop went round.
            read.found(each.cuts().target(), each.by());
            Border made = at(each.cuts().target(), each.by(), each.cuts().within(),
                    heldTo.apply(each.cuts().target().of()), beside, NarrowedBounds.NOTHING);
            if (out.stream().noneMatch(had -> had.sameReadingAs(made))) {
                out.add(read.drew(made));
            }
        }
        return List.copyOf(out);
    }

    /**
     * The places that bound the runs beside the line {@code drawn} drew: every place the quantity
     * is parted at, put there by the readings a row at this line can meet as well.
     *
     * <p>A run beside a line holds the rows that meet it, and a reading none of them meets parts
     * none of them. Bounded there, a run would ask for a row between two places of which only one
     * is any edge of what the rows at this line are, and a row past the other would count for
     * nothing. Asked of the readings and not of the lines they are of: one line the author wrote
     * can be put at two places by two calls, and a row meeting the one meets the other or not by
     * which call it went through.
     */
    static List<Parting> besideThe(LineOrigin drawn, List<Parting> parted,
                                   BiPredicate<LineOrigin, LineOrigin> apart) {
        List<Parting> out = new ArrayList<>();
        for (Parting each : parted) {
            each.putBy(reading -> reading.equals(drawn) || !apart.test(drawn, reading))
                    .ifPresent(out::add);
        }
        return out;
    }

    /**
     * {@code parted} as places of {@code space}, or the way one of them was not worked out there.
     * A quantity parted at a decimal and at a number no decimal writes has the second on an order
     * that counts, and the places of the first are said as counts to stand among them
     * ({@link LevelSpace#countsLevels}).
     */
    private static ExactAnswer<List<Parting>> onTheOrderOf(LevelSpace space,
                                                          ExactAnswer<List<Parting>> parted) {
        if (!space.countsLevels()) {
            return parted;
        }
        return parted.flatMap(places -> {
            List<Parting> counted = new ArrayList<>();
            for (Parting each : places) {
                switch (each.counted()) {
                    case ExactAnswer.Held<Parting> held -> counted.add(held.value());
                    case ExactAnswer.Unheld<Parting> unheld -> {
                        return ExactAnswer.unheld(unheld.why());
                    }
                }
            }
            return ExactAnswer.held(List.copyOf(counted));
        });
    }

    /**
     * {@code parted} said in units {@code per} times smaller, or the way one of the places was not
     * worked out there.
     *
     * @param notWorkedOut the way a place of this quantity was not worked out before it was read in
     *                     any units, or null where none was
     */
    private static ExactAnswer<List<Parting>> inTheUnitsOf(ExactRatio per, List<Parting> parted,
                                                          UnheldNumber notWorkedOut) {
        if (notWorkedOut != null) {
            return ExactAnswer.unheld(notWorkedOut);
        }
        List<Parting> scaled = new ArrayList<>();
        for (Parting each : parted) {
            switch (each.scaledBy(per)) {
                case ExactAnswer.Held<Parting> held -> scaled.add(held.value());
                case ExactAnswer.Unheld<Parting> unheld -> {
                    return ExactAnswer.unheld(unheld.why());
                }
            }
        }
        return ExactAnswer.held(List.copyOf(scaled));
    }

    /**
     * Where the rule this reading met parts the quantity's values, and the line it wrote there.
     *
     * <p>For a caller collecting every place one quantity is parted before any border is built. A
     * border's two points away from the line are runs of the arrangement those places make, so a
     * border built without them knows only its own line and reads each side to the end of the order.
     *
     * <p>The line travels with the place because what a run beside it is owed to is the line and not
     * the place: two rules can part the values at one number, and each of them is one an author
     * could move without touching the other.
     */
    public static ExactAnswer<List<Parting>> partedBy(BoundaryTarget target, LineOrigin origin) {
        return partedBy(origin, side -> Seam.of(target.levels(), target.at(), side));
    }

    /**
     * The same, of a line drawn, in its quantity's own units rather than the units its rule wrote.
     *
     * <p>For collecting the places every rule on one quantity parts it at, which is the only order
     * the lines of one quantity are all on.
     */
    static ExactAnswer<List<Parting>> partedBy(LineDrawn line) {
        return partedBy(line.by(), line.cuts()::seamTowards);
    }

    /**
     * Where a rule parts the values, each place found by {@code seamOn} on the side asked for.
     *
     * <p>One answer for every reader that arranges a quantity: a bound parts nothing, and a rule
     * parts the values where its claim does ({@link Seam#eachOf}) — a rule naming a value at the
     * place under it and the place over it, with the value between them. Which of the two bounds
     * which side is the arrangement's answer and not this one's: a run is on a side of the line by
     * what stops it, and that is a fact about the runs.
     */
    private static ExactAnswer<List<Parting>> partedBy(
            LineOrigin origin, Function<Towards, ExactAnswer<Seam>> seamOn) {
        if (drawnByAnInvariant(origin)) {
            // A bound is where the quantity stops rather than a place its values part: nothing
            // outside one can be constructed, so there is no run on the far side.
            return ExactAnswer.held(List.of());
        }
        return Seam.eachOf(origin.lineFacts().claim(), seamOn).map(seams -> seams.stream()
                .map(seam -> Parting.by(seam, origin)).toList());
    }

    /**
     * A row anywhere in one run but at the value against the line, or the reason the rules leave no
     * run there.
     *
     * <p>Whether anything is left is the order's answer about the item's own values, and not a
     * reading of where the run starts and stops: the rules may leave a side one value wide and that
     * value be the border's own point, and they may leave a run between two lines that the quantity
     * takes no value in at all. Told apart by comparing the two ends instead, the second was owed a
     * row nobody can write and the report said the search stopped looking for it.
     *
     * <p>And where no row is owed, what besides the line settled it: whatever stops the run on its
     * far side, which is the same thing a row in it would be owed to. A run the rules leave nothing
     * in is not among the runs ({@code emptyRun} is it); where there is not even that, nothing but
     * the line is there to have settled it.
     *
     * <p>The order is asked after the values the rules name. A run the order has values in can hold
     * none the position takes, and that is the rules refusing it as they refuse a point.
     *
     * @param run      the run on this side the rules leave something in, or null
     * @param emptyRun the run on this side the rules leave nothing in, or null
     */
    private static PointAnswer runOf(LevelSpace space, QuantityArrangement.Run run,
                                     QuantityArrangement.Run emptyRun, Level except, Towards away,
                                     Admissible reach) {
        if (run == null) {
            return new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                    emptyRun == null ? List.of() : emptyRun.endsAt(away));
        }
        Criterion.Within inside = new Criterion.Within(run.values(), except, away);
        List<LevelInterval> parts = inside.region().parts();
        if (parts.stream().allMatch(reach::admitsNothingIn)) {
            return new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                    run.endsAt(away));
        }
        // What the run is owed to, from the same reading that said what it asks: the line this point
        // is named for is the border's own, and the far side is where the run stops — which is the
        // end lying the way the run does.
        //
        // Walked rather than asked with anyMatch, since a part the exact arithmetic could not read
        // is not a part with nothing in it: a region every part of which answered so has not been
        // shown to hold nothing, and only a part this did find something in settles that a row is
        // owed here without waiting for the rest.
        UnheldNumber notWorkedOut = null;
        for (LevelInterval part : parts) {
            switch (space.inspect(part)) {
                case Occupancy.Inhabited _ -> {
                    return new PointAnswer.InRegion(inside, run.endsAt(away));
                }
                case Occupancy.NotWorkedOut not -> notWorkedOut = not.why();
                case Occupancy.Empty _ -> { }
            }
        }
        return notWorkedOut != null
                ? new PointAnswer.NotWorkedOut(notWorkedOut)
                : new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                        run.endsAt(away));
    }

    /**
     * The ends the rules leave the position at that refuse {@code level}, each as where and by
     * whom, the way a run stopping there claims it.
     *
     * <p>Only the ends that refuse it. A record's clause holding a field under ten refuses a value
     * above ten and says nothing about one below zero, so naming every end would put a declaration
     * among the owners of a point it has no part in, and a place among what tells the point apart
     * that has nothing to do with it.
     */
    private static List<RegionClaim> refusing(DomainEnds ends, Level level) {
        List<RegionClaim> out = new ArrayList<>();
        DomainEnd lower = ends.at(EndSide.LOWER);
        if (lower != null && !lower.bound().admitsFromBelow(level)) {
            out.add(new RegionClaim(new FarEnd.AtTheDomain(lower.bound()),
                    PointContributions.byNarrowing(lower)));
        }
        DomainEnd upper = ends.at(EndSide.UPPER);
        if (upper != null && !upper.bound().admitsFromAbove(level)) {
            out.add(new RegionClaim(new FarEnd.AtTheDomain(upper.bound()),
                    PointContributions.byNarrowing(upper)));
        }
        // One claim per place, as a run's ends are: a position holding one value stops there both
        // ways, and the two ends are then one place with what each named joined.
        return RegionClaim.byBasis(out);
    }

    /** The level a point against the line stands at, or null where no row is owed there. */
    private static Level against(PointAnswer point) {
        return point.criterion() instanceof Criterion.AtTheLevel at ? at.at() : null;
    }

    /**
     * One of the two points of a line the rule orders the values around, or why no row is owed there.
     *
     * <p>Three reasons and one row, and the three used to be one silence. Whether the threshold is a
     * level the quantity takes says whether either point is at the threshold itself; the order says
     * whether it names a value the way this point lies; and what the rules leave says whether that
     * level is one a row can be written at — {@code value >= 10} under {@code x < 10} would otherwise
     * be owed a 9 the record refuses.
     *
     * <p><b>The point beside a line is the carrier's neighbour of it, and what the rules leave is
     * asked of that neighbour and does not move it.</b> With {@code value} held to the multiples of
     * a thousand, the number beside {@code 1950000} is {@code 1950001}: no value of the type, so no
     * row is owed there ({@link NotOwedReason#NO_VALUE_CAN_STAND_THERE}). The nearest value the type does
     * hold, {@code 1951000}, is a row of the run that side of the line owes and is chosen there, from
     * the members of the class. Taken the other way and the neighbour read off what the rules leave,
     * the border's points and the runs between its lines would be two readings of one order — a run
     * ending at the number before a point that is no number of it.
     *
     * <p>A value the range refuses is refused by the ends the rules leave there, and those are what
     * settled it besides the line ({@link #refusing}). A carrier naming no value beside the line is
     * nobody's rule.
     *
     * @param isTheThreshold whether this point is the threshold itself, where the quantity takes it
     */
    private static PointAnswer pointAt(LevelSpace space, Level cut, Towards towards,
                                       boolean isTheThreshold, Admissible reach, DomainEnds ends) {
        if (isTheThreshold) {
            switch (space.attainable(cut)) {
                case ExactAnswer.Unheld<Boolean> unheld -> {
                    return new PointAnswer.NotWorkedOut(unheld.why());
                }
                case ExactAnswer.Held<Boolean> held -> {
                    // Asked of the range like every other point. A line is kept where the side it
                    // is satisfied on holds a value ({@link #reaches}), and that says nothing of the
                    // number the rule wrote: `> 10` over values from eleven up parts them where
                    // `>= 11` does, at the end of the range, and wrote a number the range refuses.
                    if (held.value()) {
                        return admitted(reach, cut)
                                ? new PointAnswer.AtLine(new Criterion.AtTheLevel(cut))
                                : new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                                        refusing(ends, cut));
                    }
                }
            }
        }
        ExactAnswer<Optional<Level>> beyondAnswer = beyond(space, cut, towards);
        if (beyondAnswer instanceof ExactAnswer.Unheld<Optional<Level>> unheld) {
            return new PointAnswer.NotWorkedOut(unheld.why());
        }
        Optional<Level> at = ((ExactAnswer.Held<Optional<Level>>) beyondAnswer).value();
        if (at.isEmpty()) {
            return new PointAnswer.NotOwed(NotOwedReason.THE_CARRIER_NAMES_NO_NEIGHBOUR,
                    List.of());
        }
        return admitted(reach, at.get())
                ? new PointAnswer.AtLine(new Criterion.AtTheLevel(at.get()))
                : new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                        refusing(ends, at.get()));
    }

    /**
     * Whether a row may be written at {@code level}, which is the range's own reading and takes its
     * ends as they are written — unlike whether the line is inside the range at all
     * ({@link #admits}). Asked of the number the level is: a quantity stepping by a third stands at
     * one and no place is it, and what the range says about a number does not depend on which
     * arithmetic it is asked in.
     */
    private static boolean admitted(Admissible reach, Level level) {
        return reach.admits(level);
    }

    /**
     * What the rules leave a quantity's value, as far as they were read: the range it runs in, and
     * what the declarations hold it to inside that ({@link HeldValues}).
     *
     * <p>Both are consequences of the declarations, so a value outside either is one the rules
     * refuse. A value inside both is not shown to be a value the rules leave — another rule may
     * refuse it — which is why this is asked only for the refusal ({@link #admits},
     * {@link #admitsNothingIn}) and never read as the presence of a row.
     *
     * @param bounds the range the value runs in
     * @param held   what the declarations hold the value to besides where it runs
     * @param language what the language holds of it, which no rule wrote and no class is drawn to
     */
    private record Admissible(NumericDomain.Bounds bounds, HeldValues held,
                              HeldByTheLanguage language) {

        /** Whether a row may be written at {@code level} as far as these say. */
        boolean admits(Level level) {
            if (held.refuses(level) || !language.admits(level)) {
                return false;
            }
            ExactRatio number = level.asANumber();
            return number == null ? bounds.admits(level.asAPlace()) : bounds.admits(number);
        }

        /** Whether the rules leave nothing in {@code part}: of the range, what the declarations hold
         *  the value to ({@link HeldValues}). */
        boolean admitsNothingIn(LevelInterval part) {
            return language.admitsNothingIn(part) || held.leaveNothingIn(part, bounds);
        }
    }

    /**
     * The nearest level the quantity takes on one side of the threshold, or which way the exact
     * arithmetic could not tell.
     *
     * <p>The value beside the threshold where the quantity takes the threshold, and the first value
     * it does take otherwise. Two questions the order answers apart: {@code 2 * a <= 9} has no
     * neighbour of 9 to ask for, because 9 is not a level it stands at, and the level it stands at
     * below 9 is not one step from anything.
     */
    static ExactAnswer<Optional<Level>> beyond(LevelSpace space, Level cut, Towards towards) {
        return switch (space.attainable(cut)) {
            case ExactAnswer.Unheld<Boolean> unheld -> ExactAnswer.unheld(unheld.why());
            case ExactAnswer.Held<Boolean> held -> held.value()
                    ? space.neighbour(cut, towards)
                    : space.nearestAtOrBeyond(cut, towards);
        };
    }

    /**
     * A line nothing can stand outside of, which is what a clause of a value's declarations draws.
     *
     * <p>The one shape whose points are not read off the order alone. Everything past such a line is
     * refused at construction, so the point beside it out there and the run out there are values no
     * row can hold — which is a fact about the construct the rule is written in, and is why this is
     * answered here rather than by asking the arrangement for a run it would rightly hand over.
     *
     * <p>Which side the values are kept on is what the reading that placed the end recorded, and the
     * point against the line is the value a row inside stands at: the line's own where the bound
     * admits it, and the nearest value it does leave where the bound refuses it.
     *
     * <p>The region away from the line is everything the rules leave, and no body's comparison
     * parts it. A behavior that compares the value draws its own line inside that region and is owed
     * rows either side of it on that line's account; the bound's region is the same whichever
     * behavior is reading it, so one row anywhere in it settles it.
     *
     * @param leaves what the rules leave the quantity, as one run that nothing parts
     */
    private static void aBound(Map<DomainPoint, PointAnswer> demands, LineOrigin origin,
                               BorderQuantity of, Level cut, LevelSpace space,
                               Admissible admissible, QuantityArrangement leaves,
                               DomainEnds ends) {
        Towards kept = satisfyingSide(origin);
        boolean holdsHere = holdsAtTheValue(origin);
        // Asked of a bound on a position and of nothing else. A position's range ends where its own
        // bound is, so the two readings are answers to one question and are held against each other.
        // What a rule relating positions cuts runs between whatever their ranges leave it, and its
        // line falls inside that — so the range is no account of where this rule stops, and
        // requiring the two to agree would refuse every relation a model states.
        if (of.aBoundOnItEndsItsRange()) {
            requireItIsTheEndItKeeps(admissible.bounds(), space, cut, kept, origin);
        }
        // The value the rule wrote is a value a row can hold exactly where the bound admits it. A
        // bound refusing its own threshold keeps the values from one step in, and that step is the
        // row a person writes.
        DomainPoint inside = holdsHere ? new DomainPoint.AtTheLine()
                : new DomainPoint.BesideTheLine(kept);
        DomainPoint outside = holdsHere ? new DomainPoint.BesideTheLine(kept.opposite())
                : new DomainPoint.AtTheLine();
        PointAnswer on = againstABound(space, cut, kept, holdsHere, admissible, ends);
        demands.put(inside, on);
        // Outside the bound nothing of the type stands, at any position carrying it: the bound's
        // own line settles the two points that side and nothing else does.
        demands.put(outside, new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE,
                List.of()));
        // The partition the bound bounds, without the value against the line.
        //
        // Found by the point and not by the cut, and short of a point by the cut. The two are one
        // level wherever the position holds the line's own value, and where it does not the run
        // starts past the cut: looked up by the cut, the run a bound leaves was no run of the
        // arrangement at all and the row away from its line came back refused.
        Level against = against(on) != null ? against(on) : cut;
        demands.put(new DomainPoint.InTheRegion(kept),
                runOf(space, leaves.endmost(kept), leaves.emptyEndmost(kept), against, kept,
                        admissible));
        demands.put(new DomainPoint.InTheRegion(kept.opposite()),
                new PointAnswer.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE, List.of()));
    }

    /**
     * The point against a bound's line: the value a row inside it is written at, or why there is
     * none.
     *
     * <p>Asked of the order and never read off the cut. Where the position holds the line's own
     * value that value is the point, and where it does not the point is the nearest value the rules
     * leave — which on a carrier with no step is no value at all, and then the technique's point
     * cannot be written down.
     *
     * <p><b>And a bound that stops short of its own line where the order does name a value beside
     * it is refused, not repaired.</b> Such an end is not canonical: a strict bound is moved onto
     * the value it leaves where the carrier steps, by {@code InvariantBound} where a statement
     * places an end and by the solver for what a record leaves, so {@code value > 5} on an
     * {@code Int} reaches
     * here as an inclusive 6 and never as an exclusive 5. Answered by stepping to the 6 here, this
     * would be a third place that normalizes ends — and the day either of the two above stopped
     * doing it, the border would come out right and nothing would say the reading had been repaired
     * on its way through.
     *
     * <p>No carrier is asked. What tells the two apart is whether the order names a value on the
     * side the bound keeps, which is the question the point is about anyway.
     */
    private static PointAnswer againstABound(LevelSpace space, Level cut, Towards kept,
                                             boolean holdsHere, Admissible within,
                                             DomainEnds ends) {
        if (holdsHere) {
            return pointAt(space, cut, kept, true, within, ends);
        }
        // And where it refuses its own threshold, the value beside it on the side it keeps — which
        // is what every other role of every other line is offered. A rule refusing its threshold
        // keeps the values from one count in, and that count is the row a person writes.
        return pointAt(space, cut, kept, false, within, ends);
    }

    /**
     * That a bound's line stands where what the rules leave stops on the side the bound keeps.
     *
     * <p>Two readings of one rule held against each other. Which way the bound runs comes from the
     * reading that placed the end and the range comes from the reading of everything the position
     * is left with, and a bound's line is by construction the end of that range on the side it
     * keeps. Where the two disagree, one of them is about a rule the other did not read — which is
     * not a state a model can put them in, and a line inside the range is not one this rule drew.
     *
     * <p>The side and not either end. A rule leaving one value puts both ends at the line, and each
     * of its two bounds answers for the end it placed rather than for whichever end matches.
     */
    private static void requireItIsTheEndItKeeps(NumericDomain.Bounds within, LevelSpace space,
                                                 Level cut, Towards kept, LineOrigin origin) {
        Endpoint end = within == null ? null
                : kept == Towards.ABOVE ? within.min() : within.max();
        // Where the rule leaves off, which is not always the number it wrote. A carrier that counts
        // has a next value, so a rule refusing its own threshold keeps the values from one count in
        // — and the range this is held against stops there too. Held against the number instead,
        // the two agree wherever a rule admits its threshold and are one count apart wherever it
        // does not, which is half the operators an author can write.
        // Held against what the seam leaves, which is a comparison only a seam that was worked out
        // can make: there is nothing to hold the end against where it was not.
        if (!(Seam.of(space, cut, valueBelongs(origin)) instanceof ExactAnswer.Held<Seam> parted)) {
            return;
        }
        Level leaves = parted.value().leaving(kept);
        if (end == null || !end.at().sameAs(leaves.asAPlace())) {
            throw new IllegalStateException(
                    "a bound whose line is not where what it leaves stops: "
                            + origin.saidWithoutAPlace());
        }
    }

    /**
     * Which way from the threshold the rule is satisfied.
     *
     * <p>Derived here from the two things a rule says about its own threshold, rather than asked of
     * each producer. Which side the threshold's own value belongs to and whether the rule holds there
     * are what every rule records ({@link LineOrigin}); which way the rule is satisfied follows from
     * the pair and is what a border is read off. Recorded a third time it would be free to disagree
     * with them, and a line whose sides were the wrong way round asks for two rows that prove
     * nothing.
     */
    private static Towards satisfyingSide(LineOrigin origin) {
        return ordering(origin).satisfyingSide();
    }

    /**
     * The order this rule placed on the values either side of its line.
     *
     * <p>Asked only of a rule that placed one. Which side of its value a rule that names one is
     * satisfied on is not a question that rule answers — what it parts is that value from every
     * other one, and both sides of it are the same class — so a caller here is holding a line whose
     * two sides it has already established.
     */
    private static ComparisonClaim.Cut ordering(LineOrigin origin) {
        if (origin.lineFacts().claim()
                instanceof ComparisonClaim.Cut order) {
            return order;
        }
        throw new IllegalStateException("which way a rule is satisfied from its line, asked of one"
                + " that names a value and orders nothing: " + origin.saidWithoutAPlace());
    }

    /**
     * Whether a clause of a value's own declarations drew this line.
     *
     * <p>Nothing outside such a rule can be constructed, which is a fact about the construct the
     * rule is written in and not about what its comparison placed. Read off the claim instead, a
     * bound and a {@code guard} written with the same operator would have to differ there — and
     * they do not: both order the values either side of the number, and only one of the two has a
     * far side anything can stand on.
     */
    static boolean drawnByAnInvariant(LineOrigin origin) {
        return switch (origin) {
            case LineOrigin.InvariantOrigin _ -> true;
            case LineOrigin.NarrowedOrigin n -> drawnByAnInvariant(n.bound());
            case LineOrigin.ComparisonOrigin _, LineOrigin.EnsuresOrigin _ -> false;
        };
    }

    /**
     * The sides of an ordering line the rules leave no value on, out of where they leave off.
     *
     * <p>Only a line that orders the values. A rule naming one leaves the value between two places
     * and the rest on either side of them, so which values make it come out a way is not one side
     * of anything, and nothing is claimed of it. A place that was not worked out claims nothing
     * either: no side is known to be the one it looks like.
     */
    private static Sides leftNothing(LevelSpace space, Level cut, LineOrigin origin,
                                     DomainEnds ends) {
        if (!(origin.lineFacts().claim() instanceof ComparisonClaim.Cut)
                || !(seamOf(space, cut, origin) instanceof ExactAnswer.Held<Seam>(Seam seam))) {
            return Sides.NEITHER;
        }
        return new Sides(QuantityArrangement.nothingLeftBeyond(seam, Towards.BELOW, ends),
                QuantityArrangement.nothingLeftBeyond(seam, Towards.ABOVE, ends));
    }

    /**
     * Where this rule parts the quantity's values, of a rule that orders them.
     *
     * <p>A seam is an order's: the last value on one side and the first on the other. A rule that
     * names a value has the values beside it on both sides of what it distinguishes, so there is no
     * one place to put a seam at — and whoever asks about such a line asks about the value itself.
     */
    private static ExactAnswer<Seam> seamOf(LevelSpace space, Level cut, LineOrigin origin) {
        if (!(origin.lineFacts().claim()
                instanceof ComparisonClaim.Cut order)) {
            throw new IllegalStateException(
                    "where a rule parts the values, asked of one that names a value: "
                            + origin.saidWithoutAPlace());
        }
        return Seam.of(space, cut, order.valueBelongs());
    }

    /** Whether the threshold's own value satisfies the rule that drew the line. */
    private static boolean holdsAtTheValue(LineOrigin origin) {
        return origin.lineFacts().holdsAtTheValue();
    }

    /** Which side of the line the threshold's own value belongs to, of a rule that ordered them. */
    private static Towards valueBelongs(LineOrigin origin) {
        return ordering(origin).valueBelongs();
    }
}
