package souther.compiler.partition;

import souther.compiler.diag.msg.Message;
import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.observe.Figure;
import souther.compiler.observe.RunSensitivity;


/**
 * A figure this compiler holds a piece of its own work to.
 *
 * <p>What reaching one does is the member's to say and not this sentence's — one of them changes
 * how the work is done and gives nothing up at all. So what they have in common is only that
 * somebody wrote a bound down and that raising it is a thing a person could decide to do.
 *
 * <p>One member per place that reaches a figure, and the figure is here rather than at the place.
 * What a reader wants to know is which of these was reached, and a name written beside a number
 * somewhere else is a second declaration of the same policy — the two part the first time one of
 * them is raised.
 *
 * <p><b>A cause and not an outcome.</b> Reaching one of these says what this compiler declined to
 * do and says nothing about the model: the value it did not build may be the easiest one in the
 * file to write by hand. What the reaching did is a separate question, and it is not one question:
 *
 * <ul>
 * <li>a search goes no further, and what it had reached is carried out with the figure;
 * <li>another thing a search runs against goes no further — a plan short of the value's positions
 *     leaves a search that ran to the end of less than the point had;
 * <li>nothing is given up at all, and the work carries on by a wider way that omits none of it.
 * </ul>
 *
 * <p>So a reader may not take a member for any of the three. The first two are carried and the
 * third is not, and which a member is is written where the member is — including, for the third,
 * why there is nothing to carry. A figure named here with no carrier and no such sentence is one
 * somebody has not finished.
 *
 * <p>Nor does the first divide once and for all. A search that had produced nothing when it stopped
 * leaves the point unestablished, and one that had produced something leaves an offer that is some
 * of what there was — so the same member appears on both sides and is neither of them.
 *
 * <p><b>Every figure is written down here, and none is the size of the walk it bounds.</b> A figure
 * set to how many pieces a walk has is reached on every run and on none: it says what this compiler
 * is made of rather than what one search declined, and a reader handed it is told to raise something
 * that stopped nothing. What such a number was saying belongs to
 * {@link CompositionRepertoire}, which is a population this compiler offers some of and is not a
 * number anybody raises.
 */
public enum CompositionBudget {

    /** How many elements a proposed collection is worth building. A row is offered for somebody to
     *  read and complete, and a minimum past this asks for one nobody would. */
    ELEMENTS_A_PROPOSAL_HOLDS(64),

    /** How many characters a proposed string is worth building. Its own figure, because a string of
     *  sixty-five is one literal where a collection of sixty-five is sixty-five values each built in
     *  turn — holding the two to one number bounds a string by something about collections. */
    CHARACTERS_A_PROPOSAL_HOLDS(4096),

    /** How many pairings of what a map's key and value propose are built at once. Every pair is
     *  built before any of them is tried, so this bounds what is allocated rather than what is
     *  walked. */
    PAIRINGS_BUILT_AT_ONCE(64),

    /** How many elements a container built to reach a total is worth carrying. Its own figure and
     *  not {@link #ELEMENTS_A_PROPOSAL_HOLDS}, though they agree: held as one, a change made for one
     *  of them would move the other for no reason anybody could state. */
    ELEMENTS_A_TOTAL_IS_SPREAD_OVER(64),

    /** How many containers are offered for one total. They are alike to the total, so what a fifth
     *  buys is another row reading like the last. */
    SHAPES_OF_A_TOTAL_OFFERED(4),

    /** How many elements a container composed for how many of them meet a statement is tried
     *  with. Walked from none up, so a count is met at the least size that holds it; a size past
     *  this is one where a smaller container would already have met any count a line is drawn
     *  near. */
    ELEMENTS_A_COUNT_IS_COMPOSED_WITH(16),

    /** How many containers are offered for one count. A second meets the count with other
     *  elements beside it, which is a different row where the first one does not stand. */
    CONTAINERS_A_COUNT_IS_OFFERED(4),

    /** How many ways of sharing a size out among the values a count's elements are drawn from
     *  are looked at, over every size tried. The ways grow with the size and with how many ways
     *  an element answers the statements, and each is checked against every count before any is
     *  built. */
    SHARES_A_COUNT_IS_TRIED_AT(4096),

    /** How many choices of counts are looked at in finding the fewest that hold a relation among
     *  the counts of one container's elements and how many it holds ({@link AggregateRelation}).
     *  Each count is one of as many numbers as a container is composed with elements, so the
     *  choices grow with every count a relation weighs, and a relation no whole number meets —
     *  one that sums even numbers to an odd — is walked to its end. A search that reaches this
     *  places no count, and says so: nothing is shown impossible by it. */
    TUPLES_OF_COUNTS_A_RELATION_IS_TRIED_AT(4096),

    /** How many values of each run a total is tried at, where what an element answers turns on
     *  the total of the container it is in and nothing asks the total to be any one number: the
     *  runs are those between where the statements turn over on the total, inside what the region
     *  leaves it, and the elements are moved to come to whichever is tried
     *  ({@link ContainerAsAWhole}). A count no total tried meets is not shown to have none.
     *
     *  <p>The most, and not how many. The places the statements turn at are tried besides, so one
     *  value of each run is every way a statement reading the total alone can answer; a statement
     *  reading an element at so many times the total puts an element of whole numbers on its line
     *  only at a total of one remainder by that many, so a run is tried at one total of each
     *  ({@link AStatementAtARow#remaindersOf}), up to this. */
    TOTALS_A_COUNT_IS_TRIED_AT(8),

    /** How many pairs of a bound below a number and a bound above it are put together to eliminate
     *  the number, where the numbers of the elements drawn for a count are chosen to come to a
     *  total ({@link ContainerAsAWhole}), for one start of each element and over every number
     *  chosen from it. Past it, the numbers the elimination did not reach are chosen where their
     *  own runs leave them, which may leave a later one none. */
    PAIRS_OF_BOUNDS_ON_A_COUNTS_ELEMENTS(4096),

    /** How many values an element drawn for a count is tried moved to, while the elements are
     *  moved to come to a total ({@link ContainerAsAWhole}): the values of its run nearest where it
     *  started that the region does not hold apart, and over all the elements of one container
     *  this many for each and one more. Past it the containers they would have made are not
     *  offered. */
    VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED(64),

    /** How many combinations of how often each of several keys occurs are tried for the lists of
     *  an outer list. They multiply with the keys, and each is a container composed whole, so a
     *  walk over them is held to this and not to the containers it offers, which count only the
     *  ones that were built. */
    COUNTS_OF_KEYS_TRIED(4096),

    /** How many values of an element of a type that has only so many are read for the counts its
     *  container is composed for, each read for every statement the counts are of. Past it the
     *  values left are not offered, and the container is composed of the ones read. The same
     *  values are what the most a count of a set's elements comes to is read off; past it that
     *  count keeps the most the set holds, and the points between are searched rather than
     *  refused. */
    VALUES_AN_ELEMENT_IS_CHOSEN_AMONG(256),

    /** How many elements a container inside an element is listed holding where no statement reads
     *  how many it holds: none up to this, which tell apart a statement over how many of its
     *  elements meet something — none, one, several. A statement turning on a size past it is
     *  read through the size it names, which is listed whatever this is. */
    ELEMENTS_AN_INNER_CONTAINER_IS_LISTED_WITH(3),

    /** How many ways down to the number a total is read from are tried. Its own figure and not
     *  {@link #SHAPES_OF_A_TOTAL_OFFERED}: a way that plans is not a container that was offered, and
     *  charging one to the other leaves a case never tried because an earlier one planned and built
     *  nothing. What multiplies here is the cases of every sum the way down crosses. */
    WAYS_DOWN_TO_A_TOTAL_TRIED(8),

    /** How many ways of writing the containers a row's conditions hand values to are tried, where
     *  their names are spread by the cases of a sum. What multiplies here is the cases of every
     *  sum the names cross, and each way is a row composed whole; a search reaching this goes no
     *  further and is carried out with the figure. */
    WAYS_UNDER_THE_CASES_TRIED(8),

    /** How many cases a value is planned under where a rule of a value above names a field under
     *  a sum and nobody asked which case the value is. Each is a row composed whole, and what
     *  multiplies here is the cases of every such sum the parameter holds, counted across all of
     *  them; past it the cases left are not planned under, and the search is carried out with the
     *  figure. */
    CASES_A_RULE_ABOVE_IS_PLANNED_UNDER(8),

    /** How many ways a search looks along where conditions on the way to a border came out one of
     *  several ways, each a row is composed along whole. Every way of taking their open
     *  alternatives together where they are no more than this; past it, each open alternative
     *  once beside the others' first ({@link OneOfEach}), and the way looked along whole after
     *  them, which narrows by none of them and is said to have been. */
    WAYS_A_WAY_IS_LOOKED_ALONG(16),

    /**
     * How many walks a way looked along whole past {@link #WAYS_A_WAY_IS_LOOKED_ALONG} is read
     * again with, for one relation that reads it ({@link AWayReadForARelation}): each asks whether
     * a value meets what the way asks apart from the relation, with the choices read as less so
     * far, or whether no row takes a way of their alternatives.
     *
     * <p>Over the whole reading again and not a share per choice, because a choice is asked again
     * each time another is kept as it stands, and a share per question would be a bound that grows
     * with the choices on the way. Past it, the choices not yet shown to come to less are kept as
     * they stand, which reads them exactly; where the way read again is still past the ways looked
     * along, the relation is shown nothing of it and says this is one of the figures why.
     */
    WALKS_A_WAY_IS_READ_AGAIN_WITH(256),

    /**
     * How many pairs of a bound below a number and a bound above it are put together to eliminate
     * the number, reading a way again for one relation ({@link AWayReadForARelation}): what the
     * statements a way asks apart from the relation leave each number before it is given a value
     * ({@link WholeValuesMeeting}).
     *
     * <p>Over the whole reading again, for the reason {@link #WALKS_A_WAY_IS_READ_AGAIN_WITH} is.
     * Each pair is a bound, so the bounds may multiply with each number eliminated. Past it, the
     * numbers the elimination did not reach are given values where the region and the statements
     * of them alone put them, which may leave a later number no value; a choice whose way apart is
     * then not shown to be met is kept as it stands, and this is one of the figures why.
     */
    PAIRS_OF_BOUNDS_A_WAY_IS_READ_AGAIN_WITH(4096),

    /** How many alternatives of those conditions are taken in, one beside another, to find the
     *  ways that are open. The walking beside the looking: an alternative that closes against what
     *  was taken before it is looked at and is no way to compose along, and costs a putting
     *  together of what is asked and not a row. A walk this stopped proves nothing closed. */
    CHOICES_ON_A_WAY_LOOKED_AT(4096),

    /**
     * How many values of the numbers of the input a statement about an answer names are tried, each
     * with the answer composed for it.
     *
     * <p>A pair and not a number: what suits the way for one number need not suit the answer, so
     * each value is tried by composing the answer for it, and the first pair every part of which
     * composed is the one taken. A search that went through every pair and found none says the
     * statement was composed against nothing; one that was ended here says this was why, and that a
     * pair past it was not looked at.
     */
    PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED(8),

    /**
     * How many choices of a value for each of the input's numbers a statement names are looked at
     * to find the pairs above.
     *
     * <p>The looking beside the trying, held apart from
     * {@link #PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED} for the reason
     * {@link #PLACES_A_PAIR_IS_LOOKED_AT} is held apart from its own: a choice the way refuses a
     * value of is looked at and is no pair to compose an answer for, and costs a question of the
     * region and not a composing. Counted by what is looked at, whether or not it came to a pair,
     * so that the walk is bounded and not only what it finds.
     */
    CHOICES_OF_INPUT_NUMBERS_LOOKED_AT(256),

    /** How many places along a line a pair is tried at, which is places the walk offered and not
     *  places it went past. What it costs to step over a place the anchored position may not stand
     *  at is {@link #PLACES_A_PAIR_IS_LOOKED_AT}. */
    PLACES_A_PAIR_IS_TRIED_AT(64),

    /**
     * How many places of that line are looked at to find those.
     *
     * <p>The walking beside the trying, held apart from {@link #PLACES_A_PAIR_IS_TRIED_AT} for the
     * reason {@link #PLACES_A_POSITION_ON_THE_WAY_IS_LOOKED_AT} is held apart from its own: a place
     * the line holds that the declarations refuse the anchored position, or that a rule holds it
     * away from, is walked through and is no pair to try.
     */
    PLACES_A_PAIR_IS_LOOKED_AT(512),

    /** How many steps a walk over the positions of a form may take. A run without an end is not
     *  walked to the end at any length. */
    STEPS_A_SEARCH_MAY_TAKE(200_000),

    /** How many assignments of one parameter's positions a search reaches, and positions it finds
     *  nothing to choose at after the ones before them: each is an end of the walk, whether it is
     *  composed or already known ({@link DepthFirst}). A bound on the search and not on any one
     *  position. */
    ASSIGNMENTS_A_SEARCH_COMPOSES(256),

    /** How many values of a progression nothing bounds are tried. */
    VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED(16),

    /** How many levels past the one a side starts from are asked for. */
    LEVELS_A_SIDE_IS_ASKED_AT(8),

    /** How many numbers, from one up, are tried as a divisor of a level a product is asked at.
     *  The pairs of the divisors not tried are not asked, and the walk is carried out with the
     *  figure. */
    DIVISORS_OF_A_PRODUCT_TRIED(4096),

    /** How many values of the divisor are tried for a remainder an input's number leaves of
     *  another's, nearest nought first. The dividends of the divisors not tried are not asked, and
     *  the walk is carried out with the figure. */
    DIVISORS_OF_A_REMAINDER_TRIED(1024),

    /** How many remainders, from nought up, are tried as the part of a level that a remainder of a
     *  form takes beside the numbers added to it. The remainders not tried are not asked, and the
     *  walk is carried out with the figure. */
    REMAINDERS_A_SUM_IS_TRIED_AT(64),

    /**
     * How often a walk re-reads the rules with the positions it has fixed.
     *
     * <p><b>Reaching it omits no work, which is why nothing carries it.</b> Past this the walk goes
     * on against what the rules left before anything was fixed, which is a wider box and is sound:
     * it offers assignments the narrowing would have skipped and skips none the narrowing would
     * have kept. So a search that met this has still tried everything it would otherwise have
     * tried, and the last step is deliberately outside the figure.
     *
     * <p>Which makes an empty channel the right answer here and not a hole. Handed to an account,
     * it would say a point is open for a figure somebody could raise — of a search that gave up
     * nothing. The others are named beside their carriers; this is named beside the reason it has
     * none.
     */
    TIMES_THE_RULES_ARE_ASKED_AGAIN(2_000),

    /**
     * How many values of one position on the way to a border are tried. On the way its outcome is
     * not a composing that stopped: the row is composed, and what was not composed against is one
     * condition on the way ({@link ReachabilityGap}).
     *
     * <p>The same search places the numbers read beside the elements of a count, and there it is
     * a search for the count's level that came back short of the values it did not try, said as
     * any search cut short is ({@link Generator}).
     */
    VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT(8),

    /**
     * How many places of the run such a position stands on are looked at to find those values.
     *
     * <p><b>Beside the one above and not the same figure.</b> That one bounds the values put to the
     * rest of the question; this one bounds the walking done to reach them. They were one number
     * while every place the run held was a value to try — and they are not, because what the
     * declarations leave the position and what a rule holds it away from take places out of the
     * middle of a run without ending it.
     *
     * <p>Raising them does different things. Raising the first tries more of what was found;
     * raising this one looks further for something to find. A reader told the first where this one
     * stopped the walk is sent to raise a number that changes nothing, which is what one figure
     * standing for both comes to.
     *
     * <p>Wider than the first for the same reason: a stretch every narrowing refuses is walked
     * through and costs this and not that. Needed at all because a run with no end whose values are
     * all refused is otherwise a walk nothing stops.
     */
    PLACES_A_POSITION_ON_THE_WAY_IS_LOOKED_AT(64),

    /**
     * How many assignments of the numbers the conditions on the way to one point name a row is
     * composed for, to learn whether one composes.
     *
     * <p>Its own figure and not either of the two above. Those bound the values of one position
     * the walk tries, and composing is asked of an assignment of every position at once — so how
     * many times it is asked grows as their product, and a value of each composes a location as
     * expensive as the containers the numbers are written into. Spent over every condition on the
     * way to the point, and not afresh for each: a condition placed with others and then on its own
     * asks of the same allowance, so splitting a search is no way past it.
     *
     * <p>Its outcome is the outcome of the two above: the row is composed, and what was not
     * composed against is one condition on the way ({@link ReachabilityGap}).
     */
    ASSIGNMENTS_ON_THE_WAY_COMPOSED_FOR(64),

    /**
     * How many values the positions of one such walk are tried at together, counted over every
     * position it fixes.
     *
     * <p>Its own figure for the reason the one above is: the values of one position are bounded,
     * and the walk tries each of them under every value of the positions before it, so how many it
     * tries grows as their product. Most of those never reach the composing the one above counts —
     * the region refuses what the values fixed above leave, or a congruence leaves the last
     * position no value inside its run — so a walk over many positions is held by neither of them.
     * Spent over every congruence the walk is asked under, which is one question asked several
     * ways.
     *
     * <p>The figure of one position ({@link #VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT}) to the
     * third: what the last of three positions is tried at where each of them is tried at that
     * figure under every value of the ones before it.
     *
     * <p>Its outcome is the outcome of the ones above: what was not tried is one condition on the
     * way ({@link ReachabilityGap}).
     */
    VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT(512),

    /**
     * How many values a point is tried with after a row composed for one of them does not stand
     * there.
     *
     * <p>Its own figure and not {@link #PLACES_A_PAIR_IS_TRIED_AT}. That one bounds how many places
     * along a pair's line are walked, which is the geometry of the item; this one bounds how many
     * values a position is asked for after the whole row was built and read back at the point, and
     * what it spends is one value apiece.
     *
     * <p>Nor {@link #VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT}, which is about getting past a
     * condition on the way to the border with the row already composed. The question here is the
     * point itself, asked after the one thing that answers it.
     *
     * <p>One per value and never one per row. A value may be built into several rows — one for each
     * way the dependencies are stood in — and all of them are put to the point before the value is
     * counted as tried. Were it charged per row, a point with more ways to stand its dependencies
     * in would be allowed fewer values than one with fewer.
     *
     * <p><b>So this stops no search either, and what it stops carries it.</b> Each search ran to
     * the end of what it was handed and said what it found; this says the values it was handed were
     * fewer than the point had, which is the answer being over less than the point
     * ({@code Attempt.Limited}). Held nowhere, the figure would be spent on a point whose report
     * says a search had everything and reached nothing.
     *
     * <p><b>And only where it took a value away.</b> Whether there was another value to try is the
     * realizer's answer and not the count's: a point with exactly as many values as this allows is
     * one where every value was tried and nothing was given up, and a figure named there is a
     * number an author raises to be told the same thing. So the asking ends by asking once more —
     * for a value and not for a row, which spends nothing — and what that answer was short of is
     * what the point is said to be short of, this figure or a population this compiler writes some
     * of ({@code Attempt.Unexhausted}).
     */
    VALUES_A_POINT_IS_TRIED_WITH(8),

    /**
     * How many candidates beside the rows a point's candidates ran are made and checked for that
     * point, and how many values are made of one type to put in a list: a list with another
     * element put in it, an element changed for one a row of the module ran, a whole number one
     * away ({@link Generator#rowsBeside}). A candidate the type's decoder refuses is counted and
     * is not run, so the runs a point costs are at most this. One count for the point, whichever
     * way it is looked along. A search that reaches it has stopped with candidates unmade, and is
     * carried out with the figure.
     */
    ROWS_BESIDE_A_RUN_ARE_MADE_FOR_A_POINT(1000),

    /** How many paths through one body a reading of its decision takes. What it had read is carried
     *  out with the figure ({@link DecisionReading.Enumeration.StoppedAtAFigure}), so the rules it
     *  did not reach are neither covered nor gaps. */
    PATHS_OF_A_DECISION_READ(4096),

    /**
     * How many conditions the reading of one body's decision takes into what the declarations
     * leave of the input, in all, asking whether some input takes its ways — every way joined,
     * every way the reading ends at, and every way a proof is said of fewer conditions in.
     *
     * <p>What it counts is the work. Each condition taken in is a region narrowed and asked whether
     * anything is left, which is what a proof costs; the ways asked are as many as the ways joined,
     * which double along a chain, and one way's walk looks at as many alternatives as
     * {@link #CHOICES_ON_A_WAY_LOOKED_AT} lets, each taking its conditions in again. A figure on
     * either of those alone leaves their product unbounded.
     *
     * <p>Over the whole reading and not each way, since what multiplies is how many ways are asked.
     *
     * <p><b>Reaching it proves nothing.</b> Past it no condition is taken in and no way is asked,
     * and a way not proved is a way kept: the rules past it are read as rules, and a rule no run
     * takes among them is what the reading of reach says of it, as it would be with no proof at
     * all. What it does stop is a proof being said of fewer constructions: a way no input gets past
     * whose proof without a construction was left unanswered is said as a way the proof did not
     * tell, with this figure ({@link DecisionReading.UndecidedAtAFigure}).
     */
    CONDITIONS_A_DECISION_TAKES_IN_TO_PROVE(4096),

    /**
     * How many readings of one condition the reading of what it means makes: one per application
     * of a closure handed one of the values a container was written with, and one per case of a
     * value chosen by cases that a comparison is split into.
     *
     * <p>Counted down the tree and not across it. Each reading is of one condition, read once for
     * every application of every closure it is in and for every case of each side it compares, so
     * what multiplies is the nesting and what is counted is the product along one way down — and
     * so what one condition comes to does not turn on how many others beside it were read first.
     * Choices asking one value one question are no nesting: they come to as many readings as there
     * are ways for them all to come out on one run.
     *
     * <p>What does not turn on an application is split once for all of them. A total over the
     * elements a filter keeps, where nothing the filter or the elements read was handed to the
     * closure, is the same total on every application, so the ways its elements are kept in are
     * counted against the readings the comparison is one of apart from the applications. What each
     * application adds is the comparison made in one of those ways, which splits nothing. A value
     * that does turn on an application is another value on each, and is counted with all of them.
     *
     * <p>Not an {@code if} a comparison is read through. Its arms are read only where a run takes
     * them, so the ways down a chain of them are the ways a run can go, and one of those may pass
     * as many of them as the chain is long while the ways beside it end at the next; the product
     * along it counts ways that are not there. What bounds those is the count in all
     * ({@link #TOTAL_READINGS_OF_ONE_CONDITION}).
     *
     * <p><b>Reaching it gives the part up and says so.</b> A part that would be read more times
     * than this is not read one by one at all, and is carried out as a part nothing read, naming
     * this as why ({@link souther.compiler.meaning.WhyUnread.MoreReadingsThanAreMade}): a reader is
     * told that the compiler declined the work, and never that the model states nothing there.
     *
     * <p>And the same count bounds what a quantifier asks of an element, taken apart into the ways
     * an element may meet it: the ways no element meets are proved closed and not counted, and
     * past this many open ones the quantifier is not taken into a row's words at all and says so
     * ({@link souther.compiler.meaning.WhyNotTaken.MoreWaysThanAreRead}) — the meaning was read
     * and a row has the words, so neither the reading nor the domain is named.
     */
    READINGS_OF_ONE_CONDITION(256),

    /**
     * How many readings the reading of what one condition means makes in all: every case, value
     * and application it is split into, along every way down and under every rule tried, counted
     * together. A part that reads the same standing alone — a side of a conjunction, what a name
     * stands for — is a condition of its own here, held to the figure by itself: it is read once
     * and handed to each condition it is a part of, so whether it is read to the end does not turn
     * on what stands beside it.
     *
     * <p>Beside {@link #READINGS_OF_ONE_CONDITION} and not in place of it. That one is the product
     * along one way down, so ways that each stay under it can come to more than it in all — a
     * value chosen by cases holds the conditions that chose it, and a helper called on what the
     * last call answered reads every condition before it again, once more on each way. This one
     * is what bounds that, and the only figure the arms of an {@code if} a comparison is read
     * through are held to: an arm no run takes is not read and not counted.
     *
     * <p><b>Reaching it gives the part up and says so</b>, as the other does: the part is carried
     * out as one nothing read, naming this as why
     * ({@link souther.compiler.meaning.WhyUnread.MoreTotalReadingsThanAreMade}). Counted before a
     * split is read, so a reading that stops here never built the readings it stopped short of.
     *
     * <p>Reaching it says what the reading could not do, and nothing of what the answer turns on:
     * the parts of a proposition that stopped here are the parts it got to, which move with the
     * length of a table the condition is read over. A reader that wants the parts an answer turns
     * on asks whether it was read to the end first ({@link WhatAForkTests.PartsRead}); a lookup
     * of a row against two averages runs out of this at every length of its table, and what is
     * said of it must not depend on which length.
     */
    TOTAL_READINGS_OF_ONE_CONDITION(512),

    /**
     * How many parts the statement one step of a reading concludes comes to, as it is held: every
     * part it holds counted as many times as it holds it, however many of them are one value.
     *
     * <p>Beside the readings and not in place of them. A reading stated more than once — a
     * condition where it holds and denied where it does not, the arms of a match each beside the
     * denial of every arm before it — makes a statement that grows with how deep such steps stand
     * inside one another, so a few readings can come to more parts than any figure.
     *
     * <p>What is held and not what a reader of it does. A reader walks a statement as it is held,
     * and so walks no more of it than this; except a count of statements, which is held as the
     * statements and the counts it admits, each statement once, and which a reader that takes it
     * apart into its choices walks as {@link #PARTS_THE_CHOICES_OF_A_COUNT_COME_TO} bounds.
     *
     * <p><b>Reaching it gives the step up and says so.</b> The step is concluded as a part nothing
     * read, naming this as why ({@link souther.compiler.meaning.WhyUnread.MorePartsThanAreConcluded}).
     * Counted at each step as it is concluded, so a step is made of parts each within the figure;
     * what the step itself builds before it is counted is not bounded by this.
     */
    PARTS_A_DERIVATION_CONCLUDES(4096),

    /**
     * How many ways of keeping the elements of a container are written out to find what a
     * statement over all of them comes to
     * ({@link souther.compiler.meaning.Proposition.OfTheWays}).
     *
     * <p>Beside {@link #PARTS_A_DERIVATION_CONCLUDES} and not in place of it. That one bounds what
     * the statement comes to, and ways that all state alike come to a few parts however many they
     * are, so how many ways there are says nothing of how many parts. This bounds the work of
     * writing them out, which is a way each: what is stated of the ways is held as it is read and
     * written out only where a reader asks for the cases, and then only up to this many.
     *
     * <p><b>Reaching it gives the cases up and says so.</b> The reader is handed a part nothing
     * read, naming this as why
     * ({@link souther.compiler.meaning.WhyUnread.MoreWaysThanAreWrittenOut}), and the reading
     * that held the statement over the ways is as it was.
     */
    WAYS_A_STATEMENT_IS_WRITTEN_OUT_OVER(1 << 14),

    /**
     * How many parts the choices of which of some statements hold come to written out, every count
     * one reader is handed together, for a reader that takes counts apart into those choices
     * ({@link souther.compiler.meaning.CountsWrittenOut}).
     *
     * <p>Beside {@link #PARTS_A_DERIVATION_CONCLUDES} and not in place of it. That one bounds what
     * a step states, and a count of statements is stated as the statements and the counts it
     * admits, each statement once. Written out as choices, every choice names every statement it
     * needs, so exactly one of {@code n} is {@code n} choices of {@code n} statements — and what a
     * reader that needs the choices walks grows with that and not with what is stated. This bounds
     * that walk: what every count one reader is handed comes to together, and not each count on
     * its own, so a statement holding several counts is held to it once.
     *
     * <p><b>Reaching it gives the choices up and says so.</b> The reader is handed none, and takes
     * the count as it takes a part it could not see into, naming this as why.
     */
    PARTS_THE_CHOICES_OF_A_COUNT_COME_TO(1 << 16),

    /**
     * How many parts of a disjunction one reading of a condition takes alone, to know which of them
     * a path leaves: every part, however deep inside another part it stands, counted against one
     * figure for the reading.
     *
     * <p>Counted across the nesting and not per disjunction. A disjunction of two parts never
     * reaches a figure of its own; what grows is how many times over the nesting takes it — a
     * value chosen by cases and read in a condition carries the condition that chose it, so each
     * helper called on what the last one answered puts every condition before it into the next.
     *
     * <p><b>Reaching it gives the disjunction up and says so.</b> A part not taken may be the one
     * that leaves nothing, so neither a part left alone nor none left is taken from the parts that
     * were, and the disjunction is carried out as one a path did not take in, naming this as why
     * ({@link souther.compiler.meaning.WhyNotTaken.MoreAlternativesThanAreTried}): an arm under it
     * is left unsettled, never shown unreached on a search that did not finish.
     */
    ALTERNATIVES_A_PATH_TRIES(1024),

    /**
     * How many steps a statement of several relations is read in, to say where each of its lines
     * decides.
     *
     * <p>A step is one statement built out of others: a quantifier said with a part about no
     * element of it outside, the statement as its parts come out one at a time
     * ({@link souther.compiler.meaning.WhereEachLineDecides}), which ways its parts can come out
     * together; and, for each line, the statement with the line held against it with the line
     * failing, and what that is left as at each part the cases are taken apart on. Counted once for
     * the statement and once for each line on its own, so what one line spent decides nothing about
     * another. What it bounds is a statement whose parts, every way they come out, leave it as a
     * different statement each time — which is as many as the ways, and doubles with each part.
     *
     * <p><b>Reaching it gives the cases up and says so.</b> The line is where the statement turns,
     * said for cases nobody took apart
     * ({@link souther.compiler.meaning.DecidingCase.Cases.NotTakenApart}), and where rows on both
     * sides of the line reach that, the line is not worked out
     * ({@link souther.compiler.inputs.BlockReason.WhereALineDecidesNotWorkedOut}) — never owed rows
     * where the statement may turn nothing, and never dropped for a proof nobody finished.
     */
    STEPS_A_STATEMENT_IS_READ_IN(1 << 17),

    /**
     * How many cases where a line of a statement of several decides are taken apart, where they are
     * more than are said one by one.
     *
     * <p>Past how many cases are said one by one, the cases are said as one condition and kept
     * beside it ({@link souther.compiler.meaning.DecidingCase}), for a reader to ask whether the
     * line decides in any of them. What this bounds is the taking apart: each case is a way the
     * statement's other parts come out, and finding them walks every way the parts can come out
     * once for each case found. And how many of them are asked: cases kept as choices rather than
     * written out are as many as the ways of choosing one that no comparison chosen leaves a form
     * no value of, or of those, that no comparison of a remainder leaves its dividend none of,
     * counted before any is asked, and past this figure none is. Where those are not counted, they
     * are every way as the choices stand.
     *
     * <p>Enough for a lookup in a table of fifty rows of grades taken through seven ways of keeping
     * months, three hundred and fifty cases each a grade, and for the cases of two searches of
     * eleven days for a business day, about five hundred: cases that are each what an author's
     * statement means, and none of them a way no row takes.
     *
     * <p><b>Reaching it gives the cases up and says so.</b> The condition is kept, said for cases
     * nobody took apart ({@link souther.compiler.meaning.DecidingCase.Cases.NotTakenApart}).
     * Where rows on both sides of the line reach the condition, which is all that says where the
     * cases hold, the line is not worked out in them
     * ({@link souther.compiler.inputs.BlockReason.WhereALineDecidesNotWorkedOut}), and never
     * dropped for a proof nobody finished. Its points are still owed: the line is read under the
     * condition, and a row standing at a point there is not told to be where the line decides
     * ({@link ReadingGap.CasesNotWorkedOut}), since it may be in a case the statement turns
     * nothing in. An author writes the rows at them, and which case each is in is what is open.
     */
    CASES_A_LINE_IS_TAKEN_APART_INTO(512),

    /**
     * How many steps the cases one case of where a line of a statement of several decides was said
     * for are taken through, asking whether a row stands on each side of the line in them: each
     * alternative chosen and each part chosen.
     *
     * <p>Every step counted, and not the questions alone. A question is the way to the line with
     * what one case has chosen so far taken in, and a case chosen part by part is asked before
     * each choice it goes more than one way at, so that a part leaving no row on one side settles
     * every case chosen past it. Choosing among alternatives asks nothing of its own, and
     * alternatives below alternatives are as many as the product of them; counted by the
     * questions, a choosing that asks nothing — of cases nobody took apart, or past the last
     * question allowed — would run as far as that product. Counted for each case said as one on
     * its own, so what one of them spent decides nothing about another.
     *
     * <p><b>What the asking costs, and not how many cases there are.</b> How many cases are asked
     * is {@link #CASES_A_LINE_IS_TAKEN_APART_INTO}'s, counted before any is. Which of them the line
     * decides in is asked, and not whether some one does, so where every case divides rows every
     * case is chosen to the end, and what that costs is a step for each alternative and each part
     * on the way to each case. Cases that share what they begin with, as the cases of a statement's
     * parts do, take about four steps each; cases of a search each chosen through some thirty
     * parts, a candidate's comparisons and its membership one after another, take about eleven,
     * and a choice whose other alternatives the numbers refute is a step for each of them as well.
     * This lets sixteen be asked of each of as many cases as are taken apart. Cases each chosen
     * through more parts than that, sharing less, take more steps than that, and are where the
     * line can come out not worked out at this figure.
     *
     * <p><b>Reaching it gives that case up and says so.</b> Its cases are neither ones the line
     * turns in nor ones it turns nothing in, so they are where the line was not worked out
     * ({@link souther.compiler.inputs.BlockReason.WhereALineDecidesNotWorkedOut}), beside whatever
     * the line's other cases showed. The line's points are still owed there, as they are past
     * {@link #CASES_A_LINE_IS_TAKEN_APART_INTO}: it is read in the case as it was said, and a row
     * there is not told to be where the line decides ({@link ReadingGap.CasesNotWorkedOut}).
     */
    CASES_A_LINE_IS_ASKED_IN(8192),

    /**
     * How many questions the cases where the lines of one statement of several decide are asked
     * together: each the way to a line with what a case has chosen so far taken in, or what a case
     * taken apart to the end comes to — a relation read again over the rows that arrive there.
     *
     * <p><b>The questions, and not the steps or the cases.</b> A question walks the whole way to
     * the comparison, and is what asking costs; the steps between questions are counted for each
     * case on its own ({@link #CASES_A_LINE_IS_ASKED_IN}), and how many cases a line is taken
     * apart into before any is asked ({@link #CASES_A_LINE_IS_TAKEN_APART_INTO}). Neither bounds
     * a statement whose lines are many: each line keeps within its own figures, and a statement
     * read on each element a list starts with, for each arm of a search, is as many lines as
     * those multiply to.
     *
     * <p>Enough for a statement over the first week of a list of days, each day moved to the first
     * business day of three, for each rule a calendar may be due under: about six hundred and
     * forty questions, asked in about a second. A search of eleven days for a business day, read
     * so, asks past ten thousand, each walking the way the whole search builds.
     *
     * <p><b>Reaching it gives the statement up whole and says so.</b> What its lines were shown to
     * come to before it ran out is put aside, and every line of it is where its cases were not
     * worked out ({@link souther.compiler.inputs.BlockReason.WhereALineDecidesNotWorkedOut}), so
     * that what one line asked decides nothing about another's answer
     * ({@link souther.compiler.meaning.CasesOfALineAsked.QuestionsOfAStatement}). The lines'
     * points are still owed there, as they are past {@link #CASES_A_LINE_IS_TAKEN_APART_INTO}.
     */
    QUESTIONS_A_STATEMENT_IS_ASKED(4096),

    /**
     * How deep a construction plan descends.
     *
     * <p><b>Reaching it stops no search: what it shortens is the plan.</b> The composing runs
     * against a plan that has no positions below the figure, so the answer it comes to is its own —
     * every candidate refused, or nothing composed — and what this adds is that the answer is about
     * fewer positions than the value has. The two are carried side by side
     * ({@code Attempt.Limited}), because neither follows from the other.
     *
     * <p>So this has no word of its own. A search that stopped comes back saying so, and a reader
     * may read which budget from that; nothing stopped here, and asking these for a word is what
     * refuses to answer.
     *
     * <p>Where the plan is short of a position the caller asked something at, there is no search at
     * all: a row composed against such a plan is one the caller's own value is missing from, and
     * the plan says so instead of handing one back.
     */
    DEPTH_A_CONSTRUCTION_PLAN_DESCENDS(8),

    /**
     * How many of the numbers a set admits are tried before one of them is built for.
     *
     * <p>A set of numbers is what a class of a number asks a value to read as, and one number of it
     * failing says nothing about the rest: the second of February is a date nothing writes and the
     * thirtieth of a month is one that is written, and both are in the set a rule about months at
     * or after February leaves. So an account walks the numbers it can build for and stops at the
     * first that builds.
     *
     * <p><b>This is what it says when it ran out.</b> Raise it and the numbers past it get tried,
     * which is what makes the word one an author can act on — and what it must never become is the
     * sentence that nothing writes a value in the set, which is a claim about the model that a walk
     * stopped short of the set cannot make.
     *
     * <p>Not spent where the set was walked to its end. A set whose numbers were all tried is one
     * this compiler gave nothing up on, and a figure named there is a number an author raises to be
     * told the same thing.
     */
    NUMBERS_OF_A_SET_TRIED(8),

    /**
     * How many choices of one number for each of several totals are tried before one of them is
     * built for.
     *
     * <p>Several totals of one container are answered by one container, so what is tried is a
     * number for each of them at once, and the choices are the products of what each total's
     * numbers are: two totals with four numbers each are sixteen choices. That is another amount
     * of work than the numbers of one set, which {@link #NUMBERS_OF_A_SET_TRIED} bounds, and each
     * is bounded by its own figure so that raising one changes only the work it counts.
     *
     * <p>Spent only where a choice was left out. Choices that fit are every choice there is, and a
     * figure named there is a number an author raises to be told the same thing.
     */
    COMBINATIONS_OF_TOTALS_TRIED(8),

    /**
     * The most code points of a class a string is asked to hold up to which every way of writing a
     * string holding that many is tried.
     *
     * <p>A string is written by choosing how many code points of each kind it holds, and every
     * number asked of it is a sum of those. Up to this figure every choice is looked at, so a group
     * of counts none of them meets is a group no string answers and is said so. Past it the choices
     * looked at are the ones the numbers asked for and the differences between them suggest, and
     * what that finds nothing in is a string this compiler did not write.
     *
     * <p><b>This is what it says when a search past it found nothing.</b> Raise it and the whole of
     * the choices is looked at for larger counts, which is what makes the word one an author can act
     * on.
     */
    CODE_POINTS_A_STRING_IS_SEARCHED_IN_FULL(12),

    /**
     * How many code points past a count a string the type admits is looked for.
     *
     * <p>A string the rules admit of the position — one of a format, or of lengths the rules leave —
     * is offered before one written plainly, and the number of code points it is looked for at is
     * the count asked for and a few more, since a string holding that many of a class is as long
     * and may be longer by the whitespace and separators beside them. A string longer than that is
     * not looked for, and what was not found among those is what this stops.
     */
    CODE_POINTS_BEYOND_A_COUNT_A_STRING_IS_LOOKED_FOR(2),

    /**
     * How many runs one row's exchange for a row that gets further into the body may make.
     *
     * <p>Counted in runs: whether a row got further is what only the behavior says, so every row
     * the exchange looks at costs a run, while a candidate the model refuses costs only its
     * composing. The run of the row being exchanged counts too — it is work done to decide between
     * rows, and a row run once costs nothing the second time.
     *
     * <p>Over the whole exchange and not each guard or each way past one. What it bounds is what a
     * row costs beyond being found, and a share per guard would be a bound that grows with the
     * body.
     *
     * <p><b>It stops no search for the row, so it has no word.</b> The row the search found holds
     * every pin and goes out whatever this comes to. What reaching it stops is a search for a way
     * past the guard the row stops at, at the first row it would have to run, and that is carried
     * beside the row ({@link RepairShortfall.WayPast.CutShort}) — a way a run was refused on is said
     * as one nobody finished looking for, never as one that holds no row. Reaching it ends nothing
     * by itself: a row run already costs nothing to look at again, so a search with none left goes
     * on as far as rows run before take it.
     */
    RUNS_REPAIRING_A_ROW(16),

    /**
     * How many rows a walk composing a row for a point may hand the choice among the rows that
     * answer, each once: the ones that were run and answered, the ones that were run and did not,
     * and the ones that did not meet what they were composed for.
     *
     * <p>Counted in rows composed and not in runs, because a row that is composed again or does not
     * meet the requirement costs composing and no run, and a walk over every assignment of every
     * parameter multiplies. A walk's own figure: every row it hands is also a search of
     * {@link #SEARCHES_A_ROW_IS_COMPOSED_THROUGH}, which bounds them over the whole looking for the
     * row. It stops the walk before a row that answers was found, so the point is one this
     * compiler stopped looking for a row at, and never one no row answers at.
     */
    ROWS_A_WALK_HANDS_THE_CHOICE_OF_A_ROW(64),

    /**
     * How many searches looking for one row goes through: each attempt made for it, each time a
     * walk across the row's parameters goes on to the search for one of them under the values the
     * ones before it took, and each whole row it hands on. And looking for the rows of one plan,
     * the search of it under each way of standing the dependencies in.
     *
     * <p>Each of those is bounded ({@link #ASSIGNMENTS_A_SEARCH_COMPOSES} for a parameter's), and
     * their number is not. Each value a parameter's search hands on starts the next parameter's
     * afresh, so a walk whose last parameter comes to nothing under every value of the ones before
     * it goes through as many searches as their values multiply; and a row for a point is attempted
     * along each way, at each value, for each pair of the input's numbers and each way of standing
     * the dependencies in. Spent over all of them ({@link LookingForARow}), so splitting the
     * looking is no way past it. It stops the looking before a row was found, so the point is one
     * this compiler stopped looking for a row at, and never one no row answers at.
     */
    SEARCHES_A_ROW_IS_COMPOSED_THROUGH(4096),

    /**
     * How many pieces a string is put together of when a body parts it and builds a newtype of the
     * pieces: how many it is seen in that a piece of it is changed at, and how many it is made of
     * for the pieces to be ones the newtype admits.
     *
     * <p>The strings past it were never offered, so what a search came to is about the strings it
     * tried — a string seen in more pieces than this is changed at none of them. The runs those
     * strings are put to are counted where every candidate's are, and this stops only the making of
     * them: a string of many pieces is as long as it has pieces, and so are the strings made of it.
     */
    PIECES_A_STRING_IS_PUT_TOGETHER_OF(8),

    /**
     * How many of the strings a row holds in its other inputs, each a string the newtype a body
     * builds of the pieces of a string admits, a piece of that string is taken from.
     *
     * <p>Its own figure and not {@link #PIECES_A_STRING_IS_PUT_TOGETHER_OF}: that one counts the
     * places of a string and this one the values a place is given, and a string of two pieces in a
     * row of nine strings reaches this one and not that. The strings past it are never taken from,
     * so what a search came to is about the strings it tried.
     */
    STRINGS_OF_THE_ROW_A_PIECE_IS_TAKEN_FROM(8),

    /**
     * How many elements one side of a list that balances against another has for the amounts of
     * its elements to be searched among every number the amount's type admits.
     *
     * <p>Past it a side is made of one number repeated, which gives every total that number times
     * the count comes to and no other: a balance that needs two different numbers on a side of
     * more than this many is not found. Where it is the only number the type admits there is
     * nothing a search would add, and the figure is not met. Met, a search that found no list says
     * it was reduced to repeating a number, and not that the type admits none.
     */
    ELEMENTS_A_SIDE_IS_SEARCHED_OVER(8),

    /**
     * How many of the numbers the amount of a list's elements admits are offered to balance the
     * sides from, the ones nearest the ends of the numbers it admits first.
     *
     * <p>Its own figure and not {@link #ELEMENTS_A_SIDE_IS_SEARCHED_OVER}: that one counts the
     * elements a side is searched over and this one the numbers it is searched with, and a balance
     * can be out of reach of either alone. A type that names every number it admits, and no more
     * than this, is balanced from all of them and the figure is not met.
     */
    NUMBERS_A_SIDE_IS_BALANCED_FROM(12);

    private final int maximum;

    CompositionBudget(int maximum) {
        this.maximum = maximum;
    }

    /**
     * The figure itself, as the compilation reading it holds it ({@link Allowances}); for a
     * budget no compilation may hold to another figure, the one declared. What is done on
     * reaching it is the member's to say.
     */
    public int maximum() {
        return Allowances.SETTABLE.contains(this) ? Allowances.inForce(this) : maximum;
    }

    /** The figure written down here, which a compilation holds this to where it says nothing
     *  else. */
    public int declared() {
        return maximum;
    }

    /**
     * This budget as the figure it stands at where it is declared, whatever a compilation holds
     * it to. For what says which kind of stop it was and is no stop that was made, such as the
     * word for a reason; a stop that was made is {@link #reached}.
     */
    public Figure.Budget atDeclared() {
        return new Figure.Budget(this, maximum);
    }

    /**
     * This budget as the figure something stopped at, made where it stopped: the figure the
     * compilation stopping there held it to. What carries the stop carries this.
     */
    public Figure.Budget reached() {
        return reachedAShareOf(maximum());
    }

    /**
     * This budget as the figure one of the questions it is shared out among stopped at: the share
     * {@code share} that question was held to, which is the number it was compared against. Still
     * this budget, because the share is worked out of its figure and raising it raises the share.
     *
     * @throws IllegalArgumentException where {@code share} is more than the figure it is a share of
     */
    public Figure.Budget reachedAShareOf(int share) {
        if (share > maximum()) {
            throw new IllegalArgumentException(this + " stands at " + maximum()
                    + ", and a share of it at no more: " + share);
        }
        return new Figure.Budget(this, share);
    }

    /**
     * This budget as a figure, made wherever it is asked: the one declared, which is the figure
     * every compilation holds a budget to that none may hold to another.
     *
     * @throws IllegalStateException for a budget a compilation may hold to another figure
     *         ({@link Allowances#SETTABLE}): which figure it stopped at is known only where it
     *         stopped, and what stopped there carries it ({@link #reached})
     */
    public Figure figure() {
        if (Allowances.SETTABLE.contains(this)) {
            throw new IllegalStateException(this + " may be held to another figure than the one"
                    + " declared, and what stopped at it carries the figure it stopped at");
        }
        return reached();
    }

    /**
     * What each counts, in the words a reader meets it in.
     *
     * <p>Written per member rather than derived from the name: the names are written for whoever
     * maintains this list, and a reader of a report is owed a sentence they can act on — and a
     * budget added arrives here as a compile error rather than as a name nobody wrote a sentence
     * for.
     */
    public Message countsSaid() {
        return switch (this) {
            case ELEMENTS_A_PROPOSAL_HOLDS -> new SearchMessage.ElementsAProposalHolds();
            case CHARACTERS_A_PROPOSAL_HOLDS -> new SearchMessage.CharactersAProposalHolds();
            case PAIRINGS_BUILT_AT_ONCE -> new SearchMessage.PairingsBuiltAtOnce();
            case ELEMENTS_A_TOTAL_IS_SPREAD_OVER -> new SearchMessage.ElementsATotalIsSpreadOver();
            case SHAPES_OF_A_TOTAL_OFFERED -> new SearchMessage.ShapesOfATotalOffered();
            case ELEMENTS_A_COUNT_IS_COMPOSED_WITH ->
                    new SearchMessage.ElementsACountIsComposedWith();
            case CONTAINERS_A_COUNT_IS_OFFERED -> new SearchMessage.ContainersACountIsOffered();
            case SHARES_A_COUNT_IS_TRIED_AT -> new SearchMessage.SharesACountIsTriedAt();
            case TUPLES_OF_COUNTS_A_RELATION_IS_TRIED_AT ->
                    new SearchMessage.TuplesOfCountsARelationIsTriedAt();
            case TOTALS_A_COUNT_IS_TRIED_AT -> new SearchMessage.TotalsACountIsTriedAt();
            case PAIRS_OF_BOUNDS_ON_A_COUNTS_ELEMENTS ->
                    new SearchMessage.PairsOfBoundsOnACountsElements();
            case VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED ->
                    new SearchMessage.ValuesAnElementIsMovedToTried();
            case COUNTS_OF_KEYS_TRIED -> new SearchMessage.CountsOfKeysTried();
            case VALUES_AN_ELEMENT_IS_CHOSEN_AMONG ->
                    new SearchMessage.ValuesAnElementIsChosenAmong();
            case ELEMENTS_AN_INNER_CONTAINER_IS_LISTED_WITH ->
                    new SearchMessage.ElementsAnInnerContainerIsListedWith();
            case WAYS_DOWN_TO_A_TOTAL_TRIED -> new SearchMessage.WaysDownToATotalTried();
            case WAYS_UNDER_THE_CASES_TRIED -> new SearchMessage.WaysUnderTheCasesTried();
            case CASES_A_RULE_ABOVE_IS_PLANNED_UNDER ->
                    new SearchMessage.CasesARuleAboveIsPlannedUnder();
            case WAYS_A_WAY_IS_LOOKED_ALONG -> new SearchMessage.WaysAWayIsLookedAlong();
            case CHOICES_ON_A_WAY_LOOKED_AT -> new SearchMessage.ChoicesOnAWayLookedAt();
            case WALKS_A_WAY_IS_READ_AGAIN_WITH -> new SearchMessage.WalksAWayIsReadAgainWith();
            case PAIRS_OF_BOUNDS_A_WAY_IS_READ_AGAIN_WITH ->
                    new SearchMessage.PairsOfBoundsAWayIsReadAgainWith();
            case CHOICES_OF_INPUT_NUMBERS_LOOKED_AT ->
                    new SearchMessage.ChoicesOfInputNumbersLookedAt();
            case PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED ->
                    new SearchMessage.PairsOfInputNumbersAndAnAnswerTried();
            case PLACES_A_PAIR_IS_TRIED_AT -> new SearchMessage.PlacesAPairIsTriedAt();
            case PLACES_A_PAIR_IS_LOOKED_AT -> new SearchMessage.PlacesAPairIsLookedAt();
            case STEPS_A_SEARCH_MAY_TAKE -> new SearchMessage.StepsASearchMayTake();
            case ASSIGNMENTS_A_SEARCH_COMPOSES -> new SearchMessage.AssignmentsASearchComposes();
            case VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED ->
                    new SearchMessage.ValuesOfAnUnboundedProgressionTried();
            case LEVELS_A_SIDE_IS_ASKED_AT -> new SearchMessage.LevelsASideIsAskedAt();
            case DIVISORS_OF_A_PRODUCT_TRIED -> new SearchMessage.DivisorsOfAProductTried();
            case DIVISORS_OF_A_REMAINDER_TRIED -> new SearchMessage.DivisorsOfARemainderTried();
            case REMAINDERS_A_SUM_IS_TRIED_AT -> new SearchMessage.RemaindersASumIsTriedAt();
            case TIMES_THE_RULES_ARE_ASKED_AGAIN -> new SearchMessage.TimesTheRulesAreAskedAgain();
            case VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT ->
                    new SearchMessage.ValuesAPositionOnTheWayIsTriedAt();
            case PLACES_A_POSITION_ON_THE_WAY_IS_LOOKED_AT ->
                    new SearchMessage.PlacesAPositionOnTheWayIsLookedAt();
            case ASSIGNMENTS_ON_THE_WAY_COMPOSED_FOR ->
                    new SearchMessage.AssignmentsOnTheWayComposedFor();
            case VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT ->
                    new SearchMessage.ValuesThePositionsOnTheWayAreTriedAt();
            case VALUES_A_POINT_IS_TRIED_WITH -> new SearchMessage.ValuesAPointIsTriedWith();
            case ROWS_BESIDE_A_RUN_ARE_MADE_FOR_A_POINT ->
                    new SearchMessage.RowsBesideARunAreMadeForAPoint();
            case DEPTH_A_CONSTRUCTION_PLAN_DESCENDS ->
                    new SearchMessage.DepthAConstructionPlanDescends();
            case PATHS_OF_A_DECISION_READ -> new SearchMessage.PathsOfADecisionRead();
            case CONDITIONS_A_DECISION_TAKES_IN_TO_PROVE ->
                    new SearchMessage.ConditionsADecisionTakesInToProve();
            case READINGS_OF_ONE_CONDITION -> new SearchMessage.ReadingsOfOneCondition();
            case TOTAL_READINGS_OF_ONE_CONDITION -> new SearchMessage.TotalReadingsOfOneCondition();
            case PARTS_A_DERIVATION_CONCLUDES -> new SearchMessage.PartsADerivationConcludes();
            case WAYS_A_STATEMENT_IS_WRITTEN_OUT_OVER ->
                    new SearchMessage.WaysAStatementIsWrittenOutOver();
            case PARTS_THE_CHOICES_OF_A_COUNT_COME_TO ->
                    new SearchMessage.PartsTheChoicesOfACountComeTo();
            case ALTERNATIVES_A_PATH_TRIES -> new SearchMessage.AlternativesAPathTries();
            case STEPS_A_STATEMENT_IS_READ_IN -> new SearchMessage.StepsAStatementIsReadIn();
            case CASES_A_LINE_IS_TAKEN_APART_INTO -> new SearchMessage.CasesALineIsTakenApartInto();
            case CASES_A_LINE_IS_ASKED_IN -> new SearchMessage.CasesALineIsAskedIn();
            case QUESTIONS_A_STATEMENT_IS_ASKED -> new SearchMessage.QuestionsAStatementIsAsked();
            case NUMBERS_OF_A_SET_TRIED -> new SearchMessage.NumbersOfASetTried();
            case COMBINATIONS_OF_TOTALS_TRIED -> new SearchMessage.CombinationsOfTotalsTried();
            case CODE_POINTS_A_STRING_IS_SEARCHED_IN_FULL ->
                    new SearchMessage.CodePointsAStringIsSearchedInFull();
            case CODE_POINTS_BEYOND_A_COUNT_A_STRING_IS_LOOKED_FOR ->
                    new SearchMessage.CodePointsBeyondACountAStringIsLookedFor();
            case RUNS_REPAIRING_A_ROW -> new SearchMessage.RunsRepairingARow();
            case ROWS_A_WALK_HANDS_THE_CHOICE_OF_A_ROW ->
                    new SearchMessage.RowsAWalkHandsTheChoiceOfARow();
            case SEARCHES_A_ROW_IS_COMPOSED_THROUGH ->
                    new SearchMessage.SearchesARowIsComposedThrough();
            case PIECES_A_STRING_IS_PUT_TOGETHER_OF ->
                    new SearchMessage.PiecesAStringIsPutTogetherOf();
            case STRINGS_OF_THE_ROW_A_PIECE_IS_TAKEN_FROM ->
                    new SearchMessage.StringsOfTheRowAPieceIsTakenFrom();
            case ELEMENTS_A_SIDE_IS_SEARCHED_OVER ->
                    new SearchMessage.ElementsASideIsSearchedOver();
            case NUMBERS_A_SIDE_IS_BALANCED_FROM -> new SearchMessage.NumbersASideIsBalancedFrom();
        };
    }

    /**
     * Whether a wider run could go past it: always, since every member is a figure this compiler
     * compared something against and stopped on, which is what a wider run widens.
     */
    public RunSensitivity runSensitivity() {
        return RunSensitivity.MAY_CHANGE;
    }

    /**
     * The figure this one was split off, or null where it was not split off any.
     *
     * <p><b>Because a split figure does not get a word of its own.</b> What a stopped walk says is
     * the walk's answer and the figures are what stopped it, so two figures bounding two halves of
     * one walk come back saying the same thing — one walk cannot say two things depending on which
     * of its own numbers ran out first, and an answer carrying both could not be assembled at all.
     *
     * <p>Said here as data rather than remembered at the place the words are chosen. A figure is
     * split because two things that were one number stopped being one, and the moment after that is
     * exactly when nobody is thinking about which word the new one inherits.
     *
     * <p>Every member answers, so a figure added has to say whether it is one half of another. Read
     * off a default instead, the answer for a new figure would be the one nobody chose.
     */
    public CompositionBudget splitFrom() {
        return switch (this) {
            // The walking beside the trying. Both halves of one walk over a line, and of one walk
            // over the run a position on the way stands on, and of the one over what the input's
            // numbers may be put at.
            case CHOICES_OF_INPUT_NUMBERS_LOOKED_AT -> PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED;
            case PLACES_A_PAIR_IS_LOOKED_AT -> PLACES_A_PAIR_IS_TRIED_AT;
            case PLACES_A_POSITION_ON_THE_WAY_IS_LOOKED_AT ->
                    VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT;
            // And the composing of what that walk tries, which bounds the same walk from the other
            // end: the values it reaches, each composed for.
            case ASSIGNMENTS_ON_THE_WAY_COMPOSED_FOR -> VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT;
            // And the product of the values each position is tried at, which bounds it across
            // the positions.
            case VALUES_THE_POSITIONS_ON_THE_WAY_ARE_TRIED_AT ->
                    VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT;
            case CHOICES_ON_A_WAY_LOOKED_AT -> WAYS_A_WAY_IS_LOOKED_ALONG;
            case ELEMENTS_A_PROPOSAL_HOLDS, CHARACTERS_A_PROPOSAL_HOLDS, PAIRINGS_BUILT_AT_ONCE,
                 ELEMENTS_A_TOTAL_IS_SPREAD_OVER, SHAPES_OF_A_TOTAL_OFFERED,
                 ELEMENTS_A_COUNT_IS_COMPOSED_WITH, CONTAINERS_A_COUNT_IS_OFFERED,
                 SHARES_A_COUNT_IS_TRIED_AT, TUPLES_OF_COUNTS_A_RELATION_IS_TRIED_AT,
                 TOTALS_A_COUNT_IS_TRIED_AT,
                 PAIRS_OF_BOUNDS_ON_A_COUNTS_ELEMENTS, VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED,
                 COUNTS_OF_KEYS_TRIED,
                 VALUES_AN_ELEMENT_IS_CHOSEN_AMONG, ELEMENTS_AN_INNER_CONTAINER_IS_LISTED_WITH,
                 WAYS_DOWN_TO_A_TOTAL_TRIED, WAYS_UNDER_THE_CASES_TRIED,
                 CASES_A_RULE_ABOVE_IS_PLANNED_UNDER,
                 PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED,
                 PLACES_A_PAIR_IS_TRIED_AT, STEPS_A_SEARCH_MAY_TAKE,
                 ASSIGNMENTS_A_SEARCH_COMPOSES, VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED,
                 LEVELS_A_SIDE_IS_ASKED_AT, DIVISORS_OF_A_PRODUCT_TRIED,
                 DIVISORS_OF_A_REMAINDER_TRIED, REMAINDERS_A_SUM_IS_TRIED_AT,
                 TIMES_THE_RULES_ARE_ASKED_AGAIN,
                 VALUES_A_POSITION_ON_THE_WAY_IS_TRIED_AT, VALUES_A_POINT_IS_TRIED_WITH,
                 ROWS_BESIDE_A_RUN_ARE_MADE_FOR_A_POINT,
                 PATHS_OF_A_DECISION_READ, CONDITIONS_A_DECISION_TAKES_IN_TO_PROVE,
                 READINGS_OF_ONE_CONDITION,
                 TOTAL_READINGS_OF_ONE_CONDITION, PARTS_A_DERIVATION_CONCLUDES,
                 WAYS_A_STATEMENT_IS_WRITTEN_OUT_OVER, PARTS_THE_CHOICES_OF_A_COUNT_COME_TO,
                 ALTERNATIVES_A_PATH_TRIES, STEPS_A_STATEMENT_IS_READ_IN,
                 CASES_A_LINE_IS_TAKEN_APART_INTO, CASES_A_LINE_IS_ASKED_IN,
                 QUESTIONS_A_STATEMENT_IS_ASKED, WAYS_A_WAY_IS_LOOKED_ALONG, WALKS_A_WAY_IS_READ_AGAIN_WITH,
                 PAIRS_OF_BOUNDS_A_WAY_IS_READ_AGAIN_WITH, DEPTH_A_CONSTRUCTION_PLAN_DESCENDS, NUMBERS_OF_A_SET_TRIED,
                 COMBINATIONS_OF_TOTALS_TRIED,
                 CODE_POINTS_A_STRING_IS_SEARCHED_IN_FULL,
                 CODE_POINTS_BEYOND_A_COUNT_A_STRING_IS_LOOKED_FOR,
                 RUNS_REPAIRING_A_ROW, ROWS_A_WALK_HANDS_THE_CHOICE_OF_A_ROW,
                 SEARCHES_A_ROW_IS_COMPOSED_THROUGH,
                 PIECES_A_STRING_IS_PUT_TOGETHER_OF,
                 STRINGS_OF_THE_ROW_A_PIECE_IS_TAKEN_FROM,
                 ELEMENTS_A_SIDE_IS_SEARCHED_OVER,
                 NUMBERS_A_SIDE_IS_BALANCED_FROM -> null;
        };
    }
}
