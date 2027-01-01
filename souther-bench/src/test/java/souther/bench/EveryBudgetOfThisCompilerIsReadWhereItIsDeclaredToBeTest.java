package souther.bench;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every figure this compiler stops a search at is read where a rule says it is read, and nowhere
 * else.
 *
 * <p>What a budget is for is being carried: a search that stopped at one says which, and an account
 * that reads it knows the point is open for a reason somebody could raise rather than because the
 * model refuses a row. That only works while every place a figure is reached is a place that hands
 * it over — a walk that consults one and comes back with a word alone is a stop that vanished, and
 * the word it comes back with is written wherever a walk stops for any reason at all, so nothing
 * downstream can tell that it happened.
 *
 * <p><b>So the places are counted rather than trusted.</b> Twice while this was written the list of
 * budgets was taken from the constants that looked like budgets, and twice it was short — once by a
 * figure spelled differently and once by a figure that is the size of a walk rather than a number
 * anybody wrote down. A name is not what makes a budget; being reached and stopping something is.
 *
 * <p>Each entry below says what that place does with the figure. A place added is a question, and
 * it has three answers rather than two: the place hands the budget over, or what it hands over is
 * carried somewhere else, or reaching the figure omits no work at all and there is nothing to carry.
 * The answer belongs beside the code that decides, which is why the list is here and not a count.
 *
 * <p><b>The third is an answer and not an excuse.</b> A figure whose channel is simply missing and
 * one that gives nothing up look alike from here — both are read and neither travels — and the
 * difference is the whole of whether a reader is owed something. So a place claiming it has to say
 * why nothing is lost, and the sentence has to be one somebody could find wrong.
 *
 * <p><b>One of two sheets.</b> A figure a class copies into a field of its own is reached once,
 * where the field is set, and the walk that then stops at the field is not a reader of the figure
 * here — so this holds the registered figures to being handed over, and
 * {@link EveryFigureTheComposingStageStopsAtIsABudgetOrIsSaidNotToBeTest} holds the classes to
 * registering a figure at all. Neither is enough alone: that one sees a number written down and
 * this one sees a figure that is the size of a walk.
 *
 * <p><b>And what neither sees is the predicate.</b> Each entry below says the place hands the
 * figure over; that the place reaches it only where there was more to do is not something either
 * sheet can read. What says that is the threshold tests, one either side of a figure and on it, and
 * they exist for the walks that can be put there.
 *
 * <p>Which is why a place that reaches a figure and a place that decides a walk was stopped are
 * worth keeping apart. A consumer here says it has no room for the piece in front of it and says
 * under which figure; that the walk was holding a piece at all is the walk's, and a walk that
 * records a figure without one is the reading these sheets cannot see going wrong.
 */
class EveryBudgetOfThisCompilerIsReadWhereItIsDeclaredToBeTest {

    private static final String BUDGET = "souther.compiler.partition.CompositionBudget";

    /**
     * Where a figure is read, and what that place does with it.
     *
     * <p>By the method and not by the class. A helper beside one that reads a figure answers for
     * nothing, and counting per class would let a second reader hide behind the first.
     */
    private static final Map<String, String> READ_AT = new LinkedHashMap<>(Map.ofEntries(
            // The figures themselves. Every other place asks one of these for its number.
            Map.entry("souther.compiler.partition.CompositionBudget#<clinit>()V",
                    "the figures, which is where they are"),
            // The figures a compilation holds them to. Each reads a budget's declared figure to
            // say what a figure is where nothing else is said for it; none stops anything.
            Map.entry("souther.compiler.partition.Allowances#<clinit>()V",
                    "the budgets a compilation may hold to another figure, named"),
            Map.entry("souther.compiler.partition.Allowances#with("
                            + "Lsouther/compiler/partition/CompositionBudget;I)"
                            + "Lsouther/compiler/partition/Allowances;",
                    "a figure said for a budget, which keeps nothing where it is the one declared"),
            Map.entry("souther.compiler.partition.Allowances#of("
                            + "Lsouther/compiler/partition/CompositionBudget;)I",
                    "the figure a budget is held to under some allowances"),
            Map.entry("souther.compiler.partition.Allowances#inForce("
                            + "Lsouther/compiler/partition/CompositionBudget;)I",
                    "the figure a budget is held to where it is read, which every reader of a"
                            + " figure asks through it"),

            // The stops. Each reaches a figure and hands it over as itself.
            Map.entry("souther.compiler.partition.Witnesses#<clinit>()V",
                    "how many pairings a map is built from at once"),
            // Every value built at a count asks these, and they say which figure it is past.
            Map.entry("souther.compiler.partition.Witnesses#pastTheElements(I)"
                            + "Lsouther/compiler/partition/CompositionBudget;",
                    "stops at the elements a value is built with, and says which"),
            Map.entry("souther.compiler.partition.Witnesses#pastTheCharacters(I)"
                            + "Lsouther/compiler/partition/CompositionBudget;",
                    "stops at the characters a string is built with, and says which"),
            Map.entry("souther.compiler.partition.Witnesses#ofMapping("
                            + "Lsouther/compiler/check/Shape$Mapping;I"
                            + "Lsouther/compiler/check/RuleReadingContext;Ljava/util/Set;)"
                            + "Lsouther/compiler/partition/Witnesses$Built;",
                    "stops at the pairings a map is built from at once, and says which"),
            // The counts a list balanced between two cases of a field is walked over, and the
            // elements a proposal holds that cap them; the figure that ended the walk is handed
            // on with the nothing it ended in.
            Map.entry("souther.compiler.partition.Partitions#balancedSides("
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/check/SidesBalanced$Requirement;"
                            + "Lsouther/compiler/check/FieldDomains$ConstructionLimits;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/Proposals;",
                    "walks the counts a list is balanced at, and hands the figure the walk ended"
                            + " at on as the shortfall of the nothing it offers"),
            // The three places beneath it that ask the figures their numbers: which numbers a side
            // is balanced from, how long a side is searched over, and whether a count is. They
            // stop nothing themselves; balancedSides above says which of them a nothing met.
            Map.entry("souther.compiler.partition.Partitions#admittedNumbers("
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/check/FieldDomains$ConstructionLimits;"
                            + "Lsouther/compiler/check/RuleReadingContext;)Ljava/util/List;",
                    "offers as many numbers of a type as the figure allows, and balancedSides says"
                            + " the figure where a list was not found with them"),
            Map.entry("souther.compiler.partition.Partitions#balancedSplit("
                            + "Ljava/util/List;II)Lsouther/compiler/partition/Partitions$Walk;",
                    "tells a side past the figure from one within it, and hands that on in the"
                            + " walk it answers with"),
            Map.entry("souther.compiler.partition.Partitions#totals("
                            + "Ljava/util/List;I)Ljava/util/Map;",
                    "searches a side up to the figure and repeats one number past it, which"
                            + " balancedSplit has already told the walk"),
            // A total's two, one consumer each. The figure is asked for twice per consumer and for
            // two questions: whether there is room for the piece in front of it, and — where the
            // walk finds there was not — which figure to say so under. Held apart, a consumer could
            // report having run out of one figure while making room by another.
            //
            // Two and not three, because the ways a difference is spread are not held to a figure.
            // What is written of them is that this compiler writes some of them, which is no number
            // to raise and travels as a CompositionRepertoire rather than from here.
            Map.entry("souther.compiler.partition.ContainersAddingUp$HowManyElements#take("
                            + "Ljava/lang/Integer;)Lsouther/compiler/partition/Taking$Taken;",
                    "has no room for a count of more elements than a row carries"),
            Map.entry("souther.compiler.partition.ContainersAddingUp$HowManyElements#figure()"
                            + "Lsouther/compiler/partition/CompositionBudget;",
                    "says which figure that was, which is what the walk hands over"),
            // The same two for a total spread over the leaves of containers inside containers, where
            // the count is the leaves and not the elements of one.
            Map.entry("souther.compiler.partition.NestedContainersAddingUp$Walk#take("
                            + "Ljava/lang/Integer;)Lsouther/compiler/partition/Taking$Taken;",
                    "has no room for a count of more leaves than a row carries"),
            Map.entry("souther.compiler.partition.NestedContainersAddingUp$Walk#figure()"
                            + "Lsouther/compiler/partition/CompositionBudget;",
                    "says which figure that was, which is what the walk hands over"),
            Map.entry("souther.compiler.partition.ContainersAddingUp$WhatIsOffered#take("
                            + "Lsouther/compiler/partition/FixtureTemplate;)"
                            + "Lsouther/compiler/partition/Taking$Taken;",
                    "has no room for a container past as many as are offered"),
            Map.entry("souther.compiler.partition.ContainersAddingUp$WhatIsOffered#figure()"
                            + "Lsouther/compiler/partition/CompositionBudget;",
                    "says which figure that was, which is what the walk hands over"),
            Map.entry("souther.compiler.partition.ContainersAddingUp$Asking#next()"
                            + "Lsouther/compiler/partition/ConstructionPlan$Result;",
                    "stops asking about ways down to the number, which is the one place they are"
                            + " asked about, and hands the figure over with whatever the planning"
                            + " gave up at"),
            Map.entry("souther.compiler.partition.ContainersAddingUp$Asking#another()Z",
                    "stops building an element along a way with another choice of the values"
                            + " asked inside it, under the figure the ways down are counted by,"
                            + " and hands it over the same way"),
            // A count's two: the sizes a container is tried at and the containers offered for one
            // count, each said under its own figure in what the composing comes back with.
            Map.entry("souther.compiler.partition.CardinalityComposer#<clinit>()V",
                    "how many elements a container composed for a count holds, how many"
                            + " containers are offered for one, and how many ways of sharing its"
                            + " elements out are looked at"),
            // The values an element of a container is listed at, for the composer and for the most
            // a count of the elements comes to alike.
            Map.entry("souther.compiler.partition.ElementValues#<clinit>()V",
                    "how many values of an element are listed; the composer says the figure in"
                            + " what it comes back with, and a count whose values it stopped"
                            + " keeps the most its container holds, so the points between that"
                            + " and the values meeting its statement are searched and the search"
                            + " stops at this figure"),
            Map.entry("souther.compiler.partition.ACountHandedOn#<clinit>()V",
                    "how far a count handed on is looked for, which the composer says as that"
                            + " figure where none was found below it"),
            // The ways a value is looked for along to show a run stops at a step: past the
            // figure the ways left are untried, and the step is said not resolved.
            Map.entry("souther.compiler.partition.StopsOfABody#<clinit>()V",
                    "how many ways of the values a step and what comes before it are over a value"
                            + " is looked for by; past it the step is said not resolved"),
            // The numbers of a container as a whole a count is composed against: each figure is
            // handed over as the remainder of the numbers it is tried at, which the composing
            // says in what it comes back with.
            Map.entry("souther.compiler.partition.ContainerAsAWhole#<clinit>()V",
                    "how many values of each run a total is tried at, how many elements a"
                            + " container is composed with, how many runs of what its elements"
                            + " can come to are kept, and how many values an element is tried"
                            + " moved to"),
            Map.entry("souther.compiler.partition.ContainerAsAWhole#choices()"
                            + "Lsouther/compiler/partition/TermRealizations$Together;",
                    "puts the most elements a container is composed with in what the choices"
                            + " fell short of, where holding the container to it took a number"
                            + " of the whole away"),
            Map.entry("souther.compiler.partition.ContainerAsAWhole$Sized#spread("
                            + "Ljava/util/List;Ljava/util/List;ILjava/util/function/Function;"
                            + "Ljava/util/List;Ljava/util/List;Ljava/util/Set;Ljava/util/Set;)"
                            + "Ljava/util/List;",
                    "stops at the runs kept of what the elements can come to, or at the values"
                            + " an element is tried moved to, and puts that figure in the set it is"
                            + " handed"),
            Map.entry("souther.compiler.partition.NumbersAskedFor#ofTheClass("
                            + "Lsouther/compiler/partition/NumericSet$InTheNumbers;"
                            + "Lsouther/compiler/check/Carrier;)"
                            + "Lsouther/compiler/partition/NumbersAskedFor;",
                    "names every member of a class of few enough numbers, and answers null"
                            + " past the figure, which is a walk of some of something unsaid"
                            + " and so no claim about the class"),
            Map.entry("souther.compiler.partition.TermRealizations#membersOfTheNumbers("
                            + "Lsouther/compiler/partition/NumericSet$InTheNumbers;"
                            + "Lsouther/compiler/check/Carrier;Lsouther/compiler/numeric/Place;"
                            + "Lsouther/compiler/numeric/OrderedRuns;"
                            + "Lsouther/compiler/values/ValueSet;)"
                            + "Lsouther/compiler/partition/TermRealizations$Tried;",
                    "stops at the members of the progressions turned down for the next, and"
                            + " hands the figure over as what is left of them where none was"
                            + " offered"),
            Map.entry("souther.compiler.partition.ContainerAsAWhole#turningOn("
                            + "Lsouther/compiler/inputs/NumericTerm;Ljava/util/List;"
                            + "Ljava/util/Map;Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Tried;",
                    "stops at the values of each run tried and hands the figure over as what is"
                            + " left of them"),
            Map.entry("souther.compiler.partition.ContainerAsAWhole#sizes("
                            + "Lsouther/compiler/check/DeclaredBounds$CountRange;"
                            + "Lsouther/compiler/partition/NumericSet;)"
                            + "Lsouther/compiler/partition/TermRealizations$Tried;",
                    "stops at the most elements a container is composed with and hands the"
                            + " figure over as what is left of the sizes"),
            Map.entry("souther.compiler.partition.CardinalityComposer#amongItsValues("
                            + "Ljava/util/List;Ljava/util/List;Ljava/util/List;Ljava/util/List;"
                            + "Ljava/util/List;Ljava/util/SequencedMap;Lsouther/compiler/inputs/TermPath;"
                            + "Lsouther/compiler/partition/NumericSet;"
                            + "Lsouther/compiler/types/Type;Lsouther/compiler/check/TypeView;"
                            + "Lsouther/compiler/check/Shape$Sequence;"
                            + "Lsouther/compiler/partition/ElementRules;"
                            + "Lsouther/compiler/meaning/Quantity$TheValue;"
                            + "Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;"
                            + "Lsouther/compiler/partition/CardinalityComposer$Standing;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "stops at the values an element is chosen among, at a size, at the sharings"
                            + " looked at or at the containers offered, and hands the figure over"
                            + " in the shortfall it comes back with"),
            Map.entry("souther.compiler.partition.CardinalityComposer$UnderEachValue#of("
                            + "Lsouther/compiler/partition/CardinalityComposer$ListedByValue;"
                            + "Ljava/util/function/Function;"
                            + "Lsouther/compiler/inputs/TermPath;"
                            + "Lsouther/compiler/meaning/Quantity$TheValue;"
                            + "Ljava/util/List;ZZLjava/util/Set;)"
                            + "Lsouther/compiler/partition/CardinalityComposer$UnderEachValue;",
                    "stops listing the groups of elements under one value at the values an element"
                            + " is chosen among, and puts that figure in the set it is handed"),
            Map.entry("souther.compiler.partition.CardinalityComposer#alikeUnderOneValue("
                            + "Lsouther/compiler/types/Type;Lsouther/compiler/check/TypeView;"
                            + "Lsouther/compiler/check/Shape$Sequence;"
                            + "Lsouther/compiler/inputs/TermPath;Lsouther/compiler/inputs/TermPath;"
                            + "Lsouther/compiler/partition/KeptOccurrences;"
                            + "Lsouther/compiler/partition/NumericSet;"
                            + "Lsouther/compiler/partition/NumericSet;"
                            + "Lsouther/compiler/partition/ElementRules;"
                            + "Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "stops at the values an element is chosen among, at a size or at the"
                            + " containers offered, and hands the figure over in the shortfall it"
                            + " comes back with"),
            // The values a number inside an element is listed at: the sizes a container inside it
            // is listed holding, and the combinations of places the numbers taken of one value are
            // built for, each put in the set the caller hands over.
            Map.entry("souther.compiler.partition.CardinalityComposer#numbersAt("
                            + "Lsouther/compiler/inputs/TermPath;"
                            + "Lsouther/compiler/partition/CardinalityComposer$OfTheType;"
                            + "Ljava/util/List;Lsouther/compiler/partition/ElementRules;"
                            + "Lsouther/compiler/meaning/Quantity$TheValue;"
                            + "Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;Ljava/util/Map;I"
                            + "Ljava/util/Set;Ljava/util/Set;Ljava/util/Set;"
                            + "Lsouther/compiler/numeric/Today;Lsouther/compiler/check/TypeView;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/InParts;",
                    "lists the sizes of a container no statement reads the size of, and puts that"
                            + " figure in the set it is handed"),
            Map.entry("souther.compiler.partition.CardinalityComposer#valuesByWhatIsTaken("
                            + "Lsouther/compiler/inputs/TermPath;Lsouther/compiler/check/TypeView;"
                            + "Ljava/util/List;Ljava/util/List;Lsouther/compiler/check/Carrier;"
                            + "Ljava/util/List;ILsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;Ljava/util/Map;"
                            + "Ljava/util/Set;Ljava/util/Set;Ljava/util/Set;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/InParts;",
                    "stops at the combinations of parts the numbers taken of one value are built"
                            + " for, and puts the figure in the set it is handed, with what the"
                            + " realizations it asked came back short of"),
            Map.entry("souther.compiler.partition.ValuesOfAnElement#<clinit>()V",
                    "the most elements a container listed as a part of an element holds, which the"
                            + " listing says it stopped at, and the listing of the element is not"
                            + " every value where it left a size out"),
            // The ways a way is looked along where conditions on it came out one of several
            // things: the walk stops at either figure and says which, and each caller carries it
            // on with what was looked along.
            Map.entry("souther.compiler.partition.OneOfEach#walk("
                            + "Ljava/util/List;Lsouther/compiler/partition/OneOfEach$Vocabulary;"
                            + "Lsouther/compiler/partition/CompositionBudget;"
                            + "Lsouther/compiler/partition/CompositionBudget;)"
                            + "Lsouther/compiler/partition/OneOfEach$Walked;",
                    "stops at the choices looked at or at the ways looked along, and says which"
                            + " in what it comes back with"),
            Map.entry("souther.compiler.partition.OneOfEach$Group#from("
                            + "Ljava/util/Deque;Ljava/util/Map;Ljava/lang/Object;"
                            + "Lsouther/compiler/partition/OneOfEach$Step;)Z",
                    "stops a group's walk at the choices looked at or at the ways handed on, and"
                            + " records which, which the walk says in what it comes back with"),
            // A way past the figure read again for a relation: a choice whose alternatives, taken
            // together where they ask of a value apart, are more ways than are looked along is
            // kept as it stands, which reads it exactly, and so is every choice not yet shown to
            // come to less once the walks are spent. Each figure reached is handed back with what
            // the way was read again as, and where the relation is then shown nothing of the way
            // it says it stopped at them.
            Map.entry("souther.compiler.partition.AWayReadForARelation#heldTogether("
                            + "Ljava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/partition/AWayReadForARelation$FormsRead;)"
                            + "Ljava/util/List;",
                    "keeps a choice as it stands past the leaves looked at to find the ways that"
                            + " may hold together, and hands the figure to what the relation says"
                            + " it stopped at"),
            Map.entry("souther.compiler.partition.AWayReadForARelation$Part#met("
                            + "Ljava/util/List;"
                            + "Lsouther/compiler/partition/AWayReadForARelation$WaysFound;)Z",
                    "keeps a choice as it stands past the ways walked to show them met, and"
                            + " hands the figure to what the relation says it stopped at"),
            Map.entry("souther.compiler.partition.AWayReadForARelation$ChoiceRead#partedBy("
                            + "Lsouther/compiler/partition/OnTheWay;"
                            + "Lsouther/compiler/partition/AWayReadForARelation;)"
                            + "Lsouther/compiler/partition/AWayReadForARelation$ChoiceRead$Parted;",
                    "past the leaves a choice is opened into, asks of each alternative what its"
                            + " choices are to meet at once, and hands the figure back with the"
                            + " choice parted, so that what keeps it keeps the stop with it"),
            Map.entry("souther.compiler.partition.AWayReadForARelation#readAgain()"
                            + "Ljava/util/Optional;",
                    "takes the choices figure from each choice parted, where parting it was"
                            + " stopped there, and hands it to what the relation says it stopped"
                            + " at"),
            Map.entry("souther.compiler.partition.AWayReadForARelation#walked("
                            + "Ljava/util/List;)Lsouther/compiler/partition/Reachability;",
                    "stops walking a way read again at the walks it is read again with, and hands"
                            + " the figure to what the relation says it stopped at"),
            Map.entry("souther.compiler.partition.AWayReadForARelation#metBySomeValue("
                            + "Ljava/util/List;Lsouther/compiler/inputs/Requirements;"
                            + "Lsouther/compiler/inputs/SearchRegion;)Z",
                    "allows the elimination what is left of the pairs a way is read again with,"
                            + " and hands the figure to what the relation says it stopped at where"
                            + " the elimination stopped there and no value was shown"),
            Map.entry("souther.compiler.partition.UndividedByARelation#leftWhereRowsArrive("
                            + "Lsouther/compiler/inputs/InputReading;Ljava/util/List;"
                            + "Lsouther/compiler/partition/ComparisonWitnesses$AtAComparison;)"
                            + "Lsouther/compiler/partition/UndividedByARelation$WhatItLeaves;",
                    "says the figures a way it is shown nothing of was looked along whole past,"
                            + " or read again up to, as what the relation stopped at"),
            Map.entry("souther.compiler.partition.UndividedByARelation#leftByTheFormat("
                            + "Lsouther/compiler/inputs/InputReading;Ljava/util/List;"
                            + "Ljava/util/Set;)Ljava/util/Set;",
                    "shares the work out among the walks of a format's strings, and says the"
                            + " figure as what the relation stopped at where a divisor is past it"),
            Map.entry("souther.compiler.partition.UndividedByARelation#leavesEveryRemainder("
                            + "Lsouther/compiler/partition/UndividedByARelation$CodePointsOfTheForm;"
                            + "Ljava/lang/Integer;ILjava/util/Set;)Z",
                    "says the figure as what the relation stopped at where a walk of the strings"
                            + " would move more remainders than its share"),
            Map.entry("souther.compiler.partition.WayToTheBorder#walked("
                            + "Ljava/util/List;Lsouther/compiler/partition/OneOfEach$Vocabulary;)"
                            + "Lsouther/compiler/partition/OneOfEach$Walked;",
                    "hands both figures to the walk, whose answer says which it stopped at"),
            Map.entry("souther.compiler.partition.WayToTheBorder#takenByNoInput("
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/function/BooleanSupplier;)Ljava/util/Optional;",
                    "hands both figures to the walk, and a walk stopped at either is no proof:"
                            + " the way is kept"),
            Map.entry("souther.compiler.partition.WayToTheBorder$Assuming#leavesNone("
                            + "Ljava/util/List;)Z",
                    "swallows it: a walk of what more would leave that the figure stopped proves"
                            + " nothing closed, and answers that something is left"),
            Map.entry("souther.compiler.partition.ElementsWrittenAlike#of("
                            + "Lsouther/compiler/partition/Reachability$Reaching;)"
                            + "Lsouther/compiler/partition/ElementsWrittenAlike$Choices;",
                    "says the figure the walk stopped at beside the ways it looked along, which"
                            + " the way composed as it stands says of what it wrote alike"),
            Map.entry("souther.compiler.partition.CardinalityComposer#handingOn("
                            + "Ljava/util/List;Ljava/util/List;Ljava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/partition/NumericSet;"
                            + "Lsouther/compiler/check/TypeView;Ljava/util/List;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "stops at a size or at the containers offered, and hands the figure over in"
                            + " the shortfall it comes back with"),
            Map.entry("souther.compiler.partition.CardinalityComposer#composeAlike("
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/partition/ElementRules;"
                            + "Lsouther/compiler/partition/RealizationTarget$OfANumber;"
                            + "Lsouther/compiler/partition/RealizationTarget$OfANumber;"
                            + "Ljava/util/SequencedMap;Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "stops at the containers offered and at the most elements a container is"
                            + " composed with, and hands the figure over in the shortfall it"
                            + " comes back with"),
            Map.entry("souther.compiler.partition.CardinalityComposer#composeAcrossContainers("
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/partition/ElementRules;"
                            + "Lsouther/compiler/partition/RealizationTarget$OfANumber;"
                            + "Ljava/util/SequencedMap;Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "stops at the containers offered and at the most elements a container is"
                            + " composed with, and hands the figure over in the shortfall it"
                            + " comes back with"),
            Map.entry("souther.compiler.partition.CardinalityComposer"
                            + "#composeAcrossContainersEqualToAKey("
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/partition/ElementRules;"
                            + "Ljava/util/List;"
                            + "Ljava/util/SequencedMap;Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "stops at the containers offered and at the most elements a container is"
                            + " composed with, and hands the figure over in the shortfall it"
                            + " comes back with"),
            Map.entry("souther.compiler.partition.NestedContainersAddingUp#alike("
                            + "Lsouther/compiler/types/Type;Ljava/util/List;"
                            + "Ljava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/check/Carrier;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;I)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "has no room for a grouping of the leaves past as many elements as a row"
                            + " carries, nor for more rows than it is given room for, and hands"
                            + " the figures over in the shortfall it comes back with"),
            Map.entry("souther.compiler.partition.NestedContainersAddingUp#holdingThe("
                            + "Lsouther/compiler/types/Type;Ljava/util/List;"
                            + "Ljava/util/List;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;I)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "has no room for a grouping of the elements past as many elements as a row"
                            + " carries, nor for more rows than it is given room for, and hands"
                            + " the figures over in the shortfall it comes back with"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofACount("
                            + "Lsouther/compiler/partition/Standing$OfACount;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "says the counts were offered short where the source of them stopped, as a"
                            + " side's levels are"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofACountAndAForm("
                            + "Lsouther/compiler/partition/Standing$OfACountAndAForm;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "tries the counts from none up to as many as a container is composed with, and"
                            + " says that figure where it came to the end of them without a row"),
            Map.entry("souther.compiler.partition.Generator#inputsFrom("
                            + "Lsouther/compiler/partition/Generator$RowBeingComposed;I"
                            + "[Lsouther/compiler/partition/FixtureTemplate;"
                            + "Lsouther/compiler/partition/ValuesHandedOn;)"
                            + "Lsouther/compiler/partition/Generator$RowComposed;",
                    "says a baseline whose every written way was refused was written fewer ways"
                            + " than it had, under the figure the ways were cut at"),
            // The runs looking for a row that goes further than one already found: one counter
            // holds the figure, and the exchange says it beside the row for each way whose search
            // was refused a run. The row found goes out whatever this comes to.
            Map.entry("souther.compiler.partition.Generator$GoingOn$Runs#<init>()V",
                    "the runs one row's exchange may make, which is where the count starts"),
            Map.entry("souther.compiler.partition.Generator$GoingOn#past("
                            + "Lsouther/compiler/partition/MeasuredInput$MeasuredAxes;"
                            + "Lsouther/compiler/partition/Generator$Pins;Ljava/util/List;"
                            + "Lsouther/compiler/partition/Generator$Searched;"
                            + "Lsouther/compiler/partition/Generator$CandidateCheck;"
                            + "Lsouther/compiler/partition/FixtureReferences;Ljava/util/List;)"
                            + "Lsouther/compiler/partition/Generator$Composed;",
                    "says a way past a guard whose search was refused a run, or whose choices past"
                            + " the first were more than the ones the guard's ways share, was cut"
                            + " short under the figure, beside the row that goes out"),
            Map.entry("souther.compiler.partition.Generator$GoingOn#holdingTogether("
                            + "Ljava/util/List;Ljava/util/function/Predicate;"
                            + "Lsouther/compiler/inputs/SearchRegion;)"
                            + "Lsouther/compiler/partition/Generator$GoingOn$WayPastTheGuard;",
                    "holds the parts of a way, a way past a guard or the decisions of a"
                            + " combination, to no more of the ways they can be held along than"
                            + " the figure, and hands the figure on with the way, which says it was"
                            + " cut short there"),
            // The ways under the cases of a sum a container, or a requirement at a name the cases
            // share, is written: one walk hands them over, and says the figure where it stopped,
            // which both roads a row is composed on carry with what the ways tried came to — rows
            // passed over included.
            Map.entry("souther.compiler.partition.ContentsAsked$UnderTheCases#tryEach("
                            + "Ljava/util/function/Predicate;)"
                            + "Lsouther/compiler/partition/DepthFirst$Walked;",
                    "stops handing over ways under the cases with some left, and answers that it"
                            + " stopped at the figure rather than that every way was tried"),
            Map.entry("souther.compiler.partition.ContentsAsked$UnderTheCases#foundOut("
                            + "Lsouther/compiler/partition/DepthFirst$Walked;)"
                            + "Lsouther/compiler/partition/SearchShortfall;",
                    "hands the figure over in what the walk found out about the ways it did not"
                            + " try, where it stopped there"),
            Map.entry("souther.compiler.partition.LevelRealizer#<clinit>()V",
                    "the places a pair is tried at and the places of its line looked at to find"
                            + " them, the steps, the progression — and the re-reads,"
                            + " which travel nowhere because reaching that one gives nothing up:"
                            + " the walk carries on against the wider box, which offers every"
                            + " assignment the narrowing would have and skips none of them"),
            Map.entry("souther.compiler.partition.LevelRealizer$Steps#spentSaying("
                            + "Ljava/util/Set;)Z",
                    "says the steps into what the item stopped at where they are spent, in place"
                            + " of a walk that would stop at its first step and say them"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofTwo("
                            + "Lsouther/compiler/partition/Standing$OfTwoOnOneCarrier;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "stops walking a line at the places it tries and says which figure"),
            Map.entry("souther.compiler.partition.PointSearchGoal#askedAtMost()I",
                    "says how many values a point solved for is asked for, to the search that"
                            + " stops asking it for another value to stand a row on, along the"
                            + " whole way or one of the ways it is, and answers with what the"
                            + " values it did try came to"),
            // The pairs of a number of the input and the answer composed for it. The figure bounds
            // how many are offered, and what it hands over is whether some were left out, which the
            // search that composed for none of them answers with.
            // The ways a statement about an answer is looked along where it asks one of several
            // things. Past the figure they are not split, and what asked for them is said to be a
            // demand no value was composed against.
            Map.entry("souther.compiler.partition.AnAnswerComposed#of("
                            + "Lsouther/compiler/partition/MeasuredInput;"
                            + "Lsouther/compiler/partition/StatementsOfAnInput;"
                            + "Ljava/util/Map;Ljava/util/List;"
                            + "Lsouther/compiler/partition/Generator$CandidateCheck;)"
                            + "Lsouther/compiler/partition/AnAnswerComposed$Attempt;",
                    "past the figure does not look along the ways of a statement, and says that"
                            + " nothing was composed against it"),
            Map.entry("souther.compiler.partition.InputNumbersAnAnswerTurnsOn#solvedAtTheEnds("
                            + "Lsouther/compiler/numeric/ExactRatio;"
                            + "Lsouther/compiler/numeric/ExactRatio;"
                            + "Ljava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/inputs/SearchRegion;Ljava/util/Set;)"
                            + "Ljava/util/List;",
                    "stops the walk over the ends of an answer's places at the figure, says so to"
                            + " the caller, and offers what it had solved for — values to put a"
                            + " number at, which the pairs' own figure then bounds again"),
            Map.entry("souther.compiler.partition.InputNumbersAnAnswerTurnsOn#of("
                            + "Lsouther/compiler/partition/AnswersDemanded;"
                            + "Lsouther/compiler/partition/Reachability$Reaching;"
                            + "Lsouther/compiler/partition/InputNumbersAnAnswerTurnsOn$AnswerSubjectOf;"
                            + "Lsouther/compiler/partition/StatementsOfAnInput;)"
                            + "Lsouther/compiler/partition/InputNumbersAnAnswerTurnsOn$Pairs;",
                    "stops offering pairs at the figure and says whether some were left out"),
            // The candidates made beside the rows a point's candidates ran: one counter holds the
            // figure, and it is handed on as a shortfall (RowsBesideBudget#shortOf), which the
            // search for the point says in the answer it gives where the count was reached.
            Map.entry("souther.compiler.partition.Generator$RowsBesideBudget#<init>()V",
                    "the candidates made beside the rows run for one point, which is where the"
                            + " count starts"),
            Map.entry("souther.compiler.partition.Generator$RowsBesideBudget#<clinit>()V",
                    "the candidates made beside the rows run for one point, which is the figure"
                            + " the count starts from and is said when it is reached"),
            Map.entry("souther.compiler.partition.Generator#rowsBeside("
                            + "Lsouther/compiler/partition/Generator$GeneratedRow;"
                            + "Ljava/util/List;Lsouther/compiler/partition/RowWriting;"
                            + "Lsouther/compiler/partition/InputsRowsRanWith;"
                            + "Lsouther/compiler/partition/Generator$RowsBesideBudget;)"
                            + "Ljava/util/Iterator;",
                    "holds the values made of one type to the same figure, and says it was reached"
                            + " through the counter it is handed"),
            Map.entry("souther.compiler.query.Coverages$3#endedBy("
                            + "Lsouther/compiler/query/SearchOutcomes;"
                            + "Lsouther/compiler/partition/Realization;)"
                            + "Lsouther/compiler/query/SearchOutcomes;",
                    "hands that figure on with the answer where the realizer had a value left to"
                            + " give, which is what says the answer is about fewer values than the"
                            + " point had"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofAForm("
                            + "Lsouther/compiler/partition/Standing$OfAForm;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "collects what the level walks ran out of, and the levels it was offered"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofOne("
                            + "Lsouther/compiler/partition/Standing$OfOneCoordinate;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "counts the places a point was offered and hands the figure on with the answer"
                            + " where it offered as many as it may"),
            Map.entry("souther.compiler.partition.LevelRealizer#someMemberIn("
                            + "Lsouther/compiler/partition/Criterion$Within;"
                            + "Ljava/util/List;"
                            + "Lsouther/compiler/check/Carrier;"
                            + "Lsouther/compiler/values/ValueSet;"
                            + "Lsouther/compiler/check/HeldClass;"
                            + "Lsouther/compiler/numeric/PlacesApart;"
                            + "Ljava/util/Set;)"
                            + "Lsouther/compiler/numeric/Place;",
                    "puts the figure beside the answer where a run held more members of the class"
                            + " than were looked at"),
            Map.entry("souther.compiler.partition.TermRealizations#membersOnTheOrder("
                            + "Lsouther/compiler/partition/NumericSet$OfRuns;"
                            + "Lsouther/compiler/inputs/TermOrders;"
                            + "Lsouther/compiler/check/HeldClass;"
                            + "Ljava/util/List;Lsouther/compiler/values/ValueSet;"
                            + "Ljava/util/Set;Lsouther/compiler/numeric/UsualPlace;)"
                            + "Lsouther/compiler/partition/TermRealizations$Tried;",
                    "says in what it hands back that a run held more members than it offered, by"
                            + " the figure it was cut at"),
            Map.entry("souther.compiler.partition.TermRealizations$Together#of("
                            + "Ljava/util/List;)"
                            + "Lsouther/compiler/partition/TermRealizations$Together;",
                    "says in what it hands back that the numbers of several totals were cut at"
                            + " the figure that bounds the numbers of a set"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofARemainder("
                            + "Lsouther/compiler/partition/Standing$OfARemainder;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "collects what the level walks ran out of, the levels it was offered and the"
                            + " members of a class it left untried"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofARemainderAndAForm("
                            + "Lsouther/compiler/partition/Standing$OfARemainderAndAForm;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "collects the levels it was offered, the remainders and the placements of the"
                            + " added numbers it left untried, and the members of a class"),
            Map.entry("souther.compiler.partition.LevelRealizer#dividendBeside("
                            + "Lsouther/compiler/partition/Standing$OfARemainderAndAForm;"
                            + "Lsouther/compiler/numeric/LinearForm;"
                            + "Ljava/util/List;"
                            + "Lsouther/compiler/numeric/Congruences;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/ValuesTried;"
                            + "Ljava/util/Set;"
                            + "Ljava/util/Set;"
                            + "Lsouther/compiler/partition/LevelRealizer$Steps;)"
                            + "Lsouther/compiler/partition/LevelRealizer$LevelWalk;",
                    "collects what the walks of a class ran out of, and the members of the class"
                            + " it left untried, for the caller that tries the next placement"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofAProduct("
                            + "Lsouther/compiler/partition/Standing$OfAProduct;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "collects the levels it was offered and the divisors of a level it left"
                            + " untried, beside the item it leaves open"),
            Map.entry("souther.compiler.partition.LevelRealizer$PairsMultiplyingTo#of("
                            + "Ljava/math/BigInteger;)"
                            + "Lsouther/compiler/partition/LevelRealizer$PairsMultiplyingTo;",
                    "says in what it hands back that not every divisor of the level was tried,"
                            + " which its caller carries as the figure"),
            Map.entry("souther.compiler.partition.LevelRealizer#ofARemainderByAnInput("
                            + "Lsouther/compiler/partition/Standing$OfARemainderByAnInput;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/ValuesTried;)"
                            + "Lsouther/compiler/partition/Realization;",
                    "collects the levels it was offered and the divisors of a remainder it left"
                            + " untried, beside the item it leaves open"),
            Map.entry("souther.compiler.partition.LevelRealizer$DivisorsLeaving#next()"
                            + "Ljava/math/BigInteger;",
                    "stops handing out divisors at the figure, and leftSome says that some of the"
                            + " run's were not, which its caller carries as the figure"),
            Map.entry("souther.compiler.partition.LevelRealizer$Search#stepsLeft()Z",
                    "the steps a search may take, marked where there is no room for another"),
            Map.entry("souther.compiler.partition.LevelRealizer$Search#outward("
                            + "ILsouther/compiler/partition/CandidateDomain$Outward;"
                            + "Lsouther/compiler/numeric/ExactRatio;"
                            + "Lsouther/compiler/numeric/ExactRatio;"
                            + "Lsouther/compiler/inputs/SearchRegion;)"
                            + "Lsouther/compiler/partition/LevelRealizer$Reached;",
                    "walks a progression as far as this walks one, and says that is why"),
            Map.entry("souther.compiler.partition.LevelCandidateSource#<clinit>()V",
                    "how many levels a side is asked at"),
            Map.entry("souther.compiler.partition.StopAssessment#<clinit>()V",
                    "how many values of the input are put to the proof of a stop, which, spent,"
                            + " leaves it unresolved and says so as why, and how many ways a way"
                            + " of several alternatives to a step is read as, past which the"
                            + " step is said not resolved"),
            Map.entry("souther.compiler.partition.Attainments#<clinit>()V",
                    "how many ways a value a run works out is made a number, which a stop is"
                            + " looked for by no more than: the ways beyond it are not made, and"
                            + " the stop over the value is left unresolved and says so as why"),
            Map.entry("souther.compiler.partition.ConstructionStopAssessment#<clinit>()V",
                    "how many values of the input are put to the proof of a stop at a"
                            + " construction, which, spent, leaves what the construction asks"
                            + " said as not resolved"),
            Map.entry("souther.compiler.partition.NumericWitness#<clinit>()V",
                    "how many values a position on the way is tried at, and how many places of its"
                            + " run are looked at to find them"),
            Map.entry("souther.compiler.partition.NumericWitness#walkInside("
                            + "Lsouther/compiler/numeric/NumericDomain$Bounds;"
                            + "Lsouther/compiler/inputs/SearchRegion;Ljava/util/List;I"
                            + "Lsouther/compiler/check/Carrier;"
                            + "Ljava/util/function/Function;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/NumericWitness$Composing;"
                            + "Lsouther/compiler/partition/NumericWitness$Congruent;"
                            + "Ljava/util/SequencedMap;"
                            + "Lsouther/compiler/partition/NumericWitness$Met;)Z",
                    "stops trying values of a position on the way and says which figure"),
            Map.entry("souther.compiler.partition.NumericWitness#aQuestionsTries()"
                            + "Lsouther/compiler/partition/Tries;",
                    "how many values the positions of one question on the way are tried at"
                            + " together"),
            Map.entry("souther.compiler.partition.NumericWitness#tryingAt("
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/inputs/NumericTerm;"
                            + "Lsouther/compiler/numeric/Place;Ljava/util/List;I"
                            + "Ljava/util/function/Function;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/NumericWitness$Composing;"
                            + "Lsouther/compiler/partition/NumericWitness$Congruent;"
                            + "Ljava/util/SequencedMap;"
                            + "Lsouther/compiler/partition/NumericWitness$Met;)Z",
                    "stops trying values of the positions on the way once they come to the"
                            + " figure together, and says so"),
            Map.entry("souther.compiler.partition.NumericWitness#of("
                            + "Lsouther/compiler/inputs/SearchRegion;Ljava/util/List;"
                            + "Ljava/util/function/Function;"
                            + "Lsouther/compiler/partition/WitnessSearch;"
                            + "Lsouther/compiler/partition/NumericWitness$Composing;"
                            + "Ljava/util/List;)"
                            + "Lsouther/compiler/partition/NumericWitness$Standing;",
                    "leaves the congruences after the figure unwalked once the positions have"
                            + " come to it together, and says so"),
            Map.entry("souther.compiler.partition.Generator$WayComposer#composes("
                            + "Ljava/util/Map;Ljava/util/Set;Ljava/util/Map;"
                            + "Ljava/util/SequencedMap;Ljava/util/SequencedMap;Ljava/util/List;)"
                            + "Lsouther/compiler/partition/NumericWitness$Composed;",
                    "stops composing for the values of the numbers on the way and says which"
                            + " figure"),
            Map.entry("souther.compiler.partition.Generator$CutPlacing#placed("
                            + "Lsouther/compiler/inputs/Requirements;)"
                            + "Lsouther/compiler/partition/Generator$Placed;",
                    "stops placing a condition's numbers at the point's allowance and says it as"
                            + " the figure the walk for its positions was stopped by"),
            Map.entry("souther.compiler.partition.Generator#<clinit>()V",
                    "how many assignments a search composes"),
            // The rows a walk hands the choice among rows, for each preference a walk hands them
            // to. The budget is held here as the figure the walk is stopped at, and handed over
            // from here as what it left untried.
            Map.entry("souther.compiler.partition.Generator$RowsHanded#<clinit>()V",
                    "names the figure a walk is stopped at where it hands too many rows"),
            Map.entry("souther.compiler.partition.Generator$RowsHanded#<init>()V",
                    "how many rows a walk composing a row for a point hands the choice of a row,"
                            + " and the figure it names where it stopped there"),
            // What looking for one row may spend: made once by whoever starts looking for it,
            // handed to every attempt for it, and said where one of them stopped there.
            Map.entry("souther.compiler.partition.LookingForARow#<init>()V",
                    "how many searches looking for a row goes through, held for every attempt for"
                            + " it"),
            Map.entry("souther.compiler.partition.LookingForARow#<init>(I)V",
                    "how many rows a walk hands a preference and how many assignments on the way"
                            + " are composed for, held for every attempt for the row"),
            Map.entry("souther.compiler.partition.LookingForARow$Mark#leftAt()"
                            + "Lsouther/compiler/partition/LeftUndone;",
                    "hands over the figures the looking left something undone at since the mark,"
                            + " for whatever put the stretch together to say beside what it chose"),
            Map.entry("souther.compiler.partition.FillResult#noneComposedAt("
                            + "Lsouther/compiler/partition/CompositionShortfall;)"
                            + "Lsouther/compiler/partition/ReplacementDisposition;",
                    "says a figure the runs of a plan were left unmade at as a figure of the"
                            + " composing, at the figure it stood at"),
            Map.entry("souther.compiler.query.Coverages$3#lookedAlong("
                            + "Lsouther/compiler/partition/Criterion;Ljava/lang/String;"
                            + "Ljava/util/function/UnaryOperator;"
                            + "Lsouther/compiler/partition/StandingAtAPoint$AtALine;"
                            + "Lsouther/compiler/partition/Reachability$Reaching;"
                            + "Ljava/util/Optional;Lsouther/compiler/partition/LookingForARow;)"
                            + "Lsouther/compiler/query/Coverages$3$Looked;",
                    "says the figure as a stage of its own where a way had no search left for"
                            + " its first value"),
            // Where the looking for a row has no search left for what is in front of it: the ways
            // of standing in, the values of a point, the ways a plan is searched under. Each
            // stops making them there, and says the figure beside what was found.
            Map.entry("souther.compiler.partition.Generator#probeFixing("
                            + "Lsouther/compiler/partition/MeasuredInput;Ljava/lang/String;"
                            + "Ljava/util/Map;Lsouther/compiler/partition/NumbersAskedFor;"
                            + "Lsouther/compiler/partition/Reachability$Reaching;"
                            + "Lsouther/compiler/partition/Generator$CandidateCheck;"
                            + "Lsouther/compiler/partition/StandInAttempt;"
                            + "Lsouther/compiler/partition/Generator$Trial;Ljava/util/Optional;"
                            + "Lsouther/compiler/partition/LookingForARow;)"
                            + "Lsouther/compiler/partition/Generator$BoundaryAttempt;",
                    "says the figure as what stopped an attempt the looking had no search left"
                            + " for"),
            Map.entry("souther.compiler.partition.Generator#probeFixingAlong("
                            + "Lsouther/compiler/partition/MeasuredInput;Ljava/lang/String;"
                            + "Ljava/util/Map;Lsouther/compiler/partition/NumbersAskedFor;"
                            + "Lsouther/compiler/partition/Reachability$Reaching;"
                            + "Lsouther/compiler/partition/Generator$CandidateCheck;"
                            + "Lsouther/compiler/partition/StandInAttempt;"
                            + "Lsouther/compiler/partition/Generator$Trial;Z"
                            + "Lsouther/compiler/partition/CompositionBudget;Ljava/util/Optional;"
                            + "Lsouther/compiler/partition/LookingForARow;)"
                            + "Lsouther/compiler/partition/Generator$BoundaryAttempt;",
                    "says the figure as what the walk left untried where the searches across the"
                            + " parameters stopped it"),
            Map.entry("souther.compiler.partition.Generator#conditioned("
                            + "Lsouther/compiler/partition/ConstructionPlan;Ljava/util/Map;"
                            + "Ljava/util/Map;"
                            + "Lsouther/compiler/partition/Generator$Composing;"
                            + "Lsouther/compiler/partition/ConditionedCandidates;)"
                            + "Lsouther/compiler/partition/Generator$Outcome;",
                    "the assignments a descent composes, marked where the bound is reached"),
            Map.entry("souther.compiler.partition.Generator#over("
                            + "Ljava/util/List;Ljava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/partition/Generator$Composing;"
                            + "Lsouther/compiler/partition/Generator$ValueTaking;)"
                            + "Lsouther/compiler/partition/Generator$Outcome;",
                    "the same bound over one pass of the assignments"),
            Map.entry("souther.compiler.partition.Generator#valueAtOnce("
                            + "Lsouther/compiler/partition/MeasuredInput;I"
                            + "Ljava/util/Map;Ljava/util/Map;Ljava/util/Map;"
                            + "Lsouther/compiler/inputs/Requirements;"
                            + "Lsouther/compiler/partition/Generator$Handed;"
                            + "Lsouther/compiler/partition/Generator$CandidateCheck;"
                            + "Lsouther/compiler/partition/Generator$FoundOut;"
                            + "Lsouther/compiler/partition/Generator$ValueTaking;"
                            + "[Lsouther/compiler/partition/Generator$Composing;"
                            + "Lsouther/compiler/partition/Generator$CasesUnderARule;)"
                            + "Lsouther/compiler/partition/Generator$Outcome;",
                    "stops planning under the cases a rule above names a field of where the count"
                            + " runs out, and says so as the search stopped at that figure"),
            Map.entry("souther.compiler.partition.Generator$CasesUnderARule#<init>()V",
                    "begins the one count of the cases planned under for a rule above"),
            Map.entry("souther.compiler.partition.Partitions$RulesAround$Shared#<init>()V",
                    "begins the one count of the records composed under a rule above, for a value"
                            + " built whole"),
            Map.entry("souther.compiler.partition.Partitions#composed("
                            + "Lsouther/compiler/types/TypeSymbol$AtModule;"
                            + "Lsouther/compiler/types/TypeSymbol$AtModule;"
                            + "Lsouther/compiler/check/RuleReadingContext;"
                            + "Ljava/util/Set;"
                            + "Lsouther/compiler/partition/Partitions$RulesAround;)"
                            + "Lsouther/compiler/partition/Proposals;",
                    "stops composing a record a rule above reads under where the count runs out,"
                            + " and says so as the figure"),
            Map.entry("souther.compiler.partition.ConstructionPlan#node("
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/inputs/TermPath;"
                            + "Lsouther/compiler/check/NewtypeInners;"
                            + "Lsouther/compiler/check/Symbols;"
                            + "Lsouther/compiler/check/DeclarationKinds;"
                            + "Lsouther/compiler/check/SumCases;I"
                            + "Ljava/util/Set;"
                            + "Lsouther/compiler/inputs/Requirements;"
                            + "Lsouther/compiler/partition/ConstructionPlan$ContentsComposed;"
                            + "Lsouther/compiler/partition/ConstructionPlan$WhatItMayHold;"
                            + "Lsouther/compiler/partition/ConstructionPlan$RulesUnder;)"
                            + "Lsouther/compiler/partition/ConstructionPlan$NodeResult;",
                    "stops descending where a value is still made of positions, and says which"
                            + " figure — on the position where it stopped, or as the whole plan"
                            + " where the caller asked for something below it"),

            // The reading of what a body decides. The figure is what the reading of the ways will
            // hold apart, and where it will not, the rules are none of the body's rather than some
            // of them -- so what is carried out is the figure itself.
            // What a condition is told of for before anything reads it. Neither stops anything:
            // the reading stops at its own figure and says so.
            Map.entry("souther.compiler.query.ConditionsReadThroughTooManyChoices#most()I",
                    "how many readings a condition's choices may come to before it is told of"),
            Map.entry("souther.compiler.query.WhatToDeclare#left()Ljava/math/BigInteger;",
                    "how many a condition is left with by the helpers it is told to declare"),
            Map.entry("souther.compiler.partition.Pullback#readings()I",
                    "how many readings of one condition the reading of what it means makes"),
            Map.entry("souther.compiler.partition.AggregateRelation#fewestAt("
                            + "Ljava/lang/String;Ljava/util/Map;Ljava/util/Map;)"
                            + "Lsouther/compiler/partition/AggregateRelation$Placed;",
                    "stops at the most elements a container is composed with or at the choices"
                            + " of counts looked at, and hands the figure over as what the"
                            + " counts were not placed for"),
            Map.entry("souther.compiler.partition.AggregateRelation#fewestWithin("
                            + "ILjava/util/List;)"
                            + "Lsouther/compiler/partition/AggregateRelation$Fewest;",
                    "stops at the most elements a container is composed with or at the choices"
                            + " of counts looked at, and hands the figure over with no counts"),
            Map.entry("souther.compiler.partition.DemandReading#readings()I",
                    "how many ways an element may meet what a quantifier asks are read one by one"),
            // The readings every split makes, one way down and in all. Each place that splits — a
            // value gone into, a comparison of a choice, a law read of each value or application,
            // a sum over values written out — asks here before reading any of them, and past
            // either figure carries what it would have read out as a part nothing read, naming
            // the one it reached.
            // The arithmetic unrolls a walk or a total over a list written out only where each
            // element is a reading the split would make, one list and all of them together;
            // past either it reads none of it, and the comparison stops there.
            Map.entry("souther.compiler.partition.AffineReading$WhatWasTold"
                            + "#declinedAtCounting(I)Ljava/util/Optional;",
                    "past either figure the arithmetic stops at the walk or the total, and what"
                            + " the comparison's rows get past is not told: no row is shown"
                            + " computed. The figure it was is the answer, and the stop of the"
                            + " call names it"),
            Map.entry("souther.compiler.partition.Pullback#<init>("
                            + "Lsouther/compiler/inputs/InputReading$Answering;"
                            + "Lsouther/compiler/inputs/ElementsNamed;ZLjava/util/Set;)V",
                    "how many readings one reading of a condition makes in all, which every split"
                            + " takes its readings from and past which it says which figure"),
            // What a step of a reading concludes, written out. Past the figure the step is
            // concluded as a part nothing read, naming it.
            Map.entry("souther.compiler.meaning.Conclusion#<clinit>()V",
                    "how many parts a step of a reading is concluded with, and how many ways of"
                            + " keeping elements a statement over them is written out from"),
            Map.entry("souther.compiler.meaning.Conclusion#pastTheParts("
                            + "Lsouther/compiler/meaning/Proposition;)Z",
                    "past the figure the step is concluded as a part nothing read, naming it, and"
                            + " the cases of ways of keeping are given up whole as one"),
            // The ways a comparison over the elements a filter keeps is made in: counted where the
            // statement over them is concluded, and past the figure they are not written out.
            Map.entry("souther.compiler.meaning.Conclusion#overTheWays("
                            + "Lsouther/compiler/meaning/Derivation$WaysWrittenWhenAsked;)"
                            + "Lsouther/compiler/meaning/Proposition;",
                    "past the figure carries the statement out as a part nothing read, naming it"),
            Map.entry("souther.compiler.meaning.Conclusion#waysWrittenOut("
                            + "Lsouther/compiler/meaning/KeptWays;)J",
                    "hands the count of ways, one past the figure where there are more, to"
                            + " overTheWays and everyWayIsWrittenOut"),
            Map.entry("souther.compiler.meaning.Conclusion#everyWayIsWrittenOut("
                            + "Lsouther/compiler/meaning/KeptWays;)Z",
                    "past the figure answers that the ways are not written out, and what a run"
                            + " reaching them works out making the total over them is a stop"
                            + " left untold: the statement is a part nothing read, naming it,"
                            + " where overTheWays concludes it"),
            // Where one line of a statement of several decides: the statement read, its cases
            // taken apart, and each asked whether rows stand on both sides of the line. Past any
            // of the figures the line is one where it decides was not worked out, naming the
            // figure.
            Map.entry("souther.compiler.meaning.WhereEachLineDecides$Lifting#<init>()V",
                    "how many places quantifiers are said outside in, past which nothing of the"
                            + " statement is read and every line is said for cases nobody took"
                            + " apart"),
            Map.entry("souther.compiler.meaning.WhereEachLineDecides$Reading#<init>("
                            + "Lsouther/compiler/meaning/Proposition;Z)V",
                    "how many steps the statement is read in, past which its lines are said for"
                            + " cases nobody took apart"),
            Map.entry("souther.compiler.meaning.WhereEachLineDecides$Reading#takenApart("
                            + "Lsouther/compiler/meaning/Proposition;I)"
                            + "Lsouther/compiler/meaning/WhereEachLineDecides$TakenApart;",
                    "how many steps one line's cases are taken apart in, past which it says so"),
            Map.entry("souther.compiler.meaning.WhereEachLineDecides$Reading#turnsOn("
                            + "Lsouther/compiler/meaning/Proposition;)Ljava/util/List;",
                    "how many cases where a line decides are taken apart, past which the cases"
                            + " are kept as nobody taking them apart, naming the figure that"
                            + " stopped it"),
            Map.entry("souther.compiler.meaning.CasesOfALineAsked#<init>("
                            + "Ljava/util/function/Function;"
                            + "Lsouther/compiler/meaning/CasesOfALineAsked$QuestionsOfAStatement;)V",
                    "how many times the cases one case was said for are asked, which every"
                            + " question spends"),
            Map.entry("souther.compiler.meaning.CasesOfALineAsked$QuestionsOfAStatement#fresh()"
                            + "Lsouther/compiler/meaning/CasesOfALineAsked$QuestionsOfAStatement;",
                    "how many questions the lines of one statement are asked together, past which"
                            + " every line of it is said to be stopped at that figure"),
            Map.entry("souther.compiler.meaning.CasesOfALineAsked#asked("
                            + "Lsouther/compiler/meaning/DecidingCase;)"
                            + "Lsouther/compiler/meaning/CasesOfALineAsked$Found;",
                    "how many ways of choosing a case are asked, counted before any is: past the"
                            + " figure, more cases than are taken apart, and none is asked"),
            Map.entry("souther.compiler.meaning.CasesOfALineAsked#walkOf("
                            + "Lsouther/compiler/meaning/DecidingCase$Cases;)"
                            + "Lsouther/compiler/meaning/CasesOfALineAsked$Walk;",
                    "how many ways of choosing a case are walked, past which the walk is none and"
                            + " the asking names the figure with the ways counted"),
            Map.entry("souther.compiler.meaning.CasesOfALineAsked#pastTheSteps("
                            + "Ljava/util/List;)V",
                    "out of steps, naming them and the cases left nobody took apart"),
            Map.entry("souther.compiler.meaning.CasesOfALineAsked#moreWaysThanAreTakenApart("
                            + "Lsouther/compiler/meaning/DecidingCase;)V",
                    "more ways of choosing than are taken apart, naming the figure and the ones"
                            + " the cases were never taken apart at"),
            // The search for a row a witness is found on — of how many elements meet a statement,
            // or of a run getting to a comparison — and what it stopped at, one consumer each.
            Map.entry("souther.compiler.partition.RowSearch#<clinit>()V",
                    "how many values of each parameter, and rows of them, a witness is sought"
                            + " among"),
            Map.entry("souther.compiler.partition.RowSearch#upTo("
                            + "Ljava/util/List;Ljava/util/Set;)Ljava/util/List;",
                    "stops at the values of a parameter a witness is sought among, and adds the"
                            + " figure to what the search came to"),
            Map.entry("souther.compiler.partition.RowSearch#firstOf("
                            + "ILjava/util/List;Lsouther/compiler/partition/RowSearch$Building;"
                            + "[ILjava/util/Set;)Lsouther/compiler/partition/RowSearch$Built;",
                    "stops at the values built looking for the first one a parameter a run does"
                            + " not turn on is tried with, and adds the figure to what the search"
                            + " came to"),
            Map.entry("souther.compiler.partition.RowSearch#rowsAt("
                            + "Ljava/util/List;ILjava/util/List;Ljava/util/Set;)Z",
                    "stops at the rows a witness is sought among, nearest the firsts first, and"
                            + " adds the figure to what the search came to"),
            Map.entry("souther.compiler.partition.RowSearch#aimedAt("
                            + "Ljava/lang/String;Lsouther/compiler/types/Type;Ljava/util/List;"
                            + "Lsouther/compiler/check/RuleReadingContext;Ljava/util/Set;)"
                            + "Ljava/util/List;",
                    "stops at the values composed for a parameter's collections to hold the numbers"
                            + " a run to the comparison asks of them, each a try whether it comes"
                            + " to a value or not, and adds the figure to what the search came to"),
            Map.entry("souther.compiler.partition.RowSearch#holdingAt("
                            + "Lsouther/compiler/types/Type;Ljava/util/List;"
                            + "Lsouther/compiler/check/RuleReadingContext;Ljava/util/Set;)"
                            + "Lsouther/compiler/partition/FixtureTemplate;",
                    "adds the figure a value a collection was asked to hold a number in was"
                            + " composed past to what the search came to, since a value not built"
                            + " for one is not a value that cannot be built"),
            Map.entry("souther.compiler.partition.CountWitnesses#waysTheyCanBeTogether("
                            + "Ljava/util/Map;Ljava/util/Set;)Ljava/util/List;",
                    "stops at the ways the places a statement reads can be at the values it"
                            + " names, made one at a time, and adds the figure to what the search"
                            + " came to"),
            Map.entry("souther.compiler.partition.CountWitnesses#valuesMeeting("
                            + "Lsouther/compiler/partition/Proposals;Ljava/util/Set;)"
                            + "Ljava/util/List;",
                    "hands on every stop the values were made past, which the values alone do not"
                            + " say, by adding the figures to what the search came to"),
            Map.entry("souther.compiler.partition.CountWitnesses#keysToFillWith("
                            + "Lsouther/compiler/types/Type;ILsouther/compiler/check/"
                            + "RuleReadingContext;Ljava/util/Set;)Ljava/util/List;",
                    "stops at the keys a map is filled to the fewest it is held with under, and"
                            + " adds the figure to what the search came to"),
            Map.entry("souther.compiler.partition.CountWitnesses#entriesTried("
                            + "Ljava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/partition/CountWitnesses$Container;"
                            + "Ljava/util/Set;)Ljava/util/List;",
                    "stops at the entries of a map tried, each key with each value, nearest the"
                            + " firsts first, and adds the figure to what the search came to"),
            Map.entry("souther.compiler.partition.CountWitnesses#firstPairThat("
                            + "Ljava/util/List;Ljava/util/List;ZLjava/util/function/Predicate;"
                            + "Ljava/util/Set;)Ljava/util/List;",
                    "stops at the pairs of elements a count is told apart by that are asked of the"
                            + " container and of a run, and adds the figure to what the search came"
                            + " to"),
            Map.entry("souther.compiler.partition.CountWitnesses#collectionsTold("
                            + "Lsouther/compiler/types/Type;ZLjava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/check/DeclaredBounds$CountRange;"
                            + "Lsouther/compiler/check/RuleReadingContext;Ljava/util/Set;)"
                            + "Ljava/util/List;",
                    "asks the builder of a collection for each way of holding some of the values a"
                            + " statement names, and adds the figures that build met to what the"
                            + " search came to"),
            // What a path takes in of a condition: the parts of a disjunction taken alone, across
            // every disjunction inside another. Past the figure the disjunction is declined,
            // naming it.
            Map.entry("souther.compiler.check.MeaningAssumptions$Tries#reading()"
                            + "Lsouther/compiler/check/MeaningAssumptions$Tries;",
                    "how many parts of a disjunction one reading of a condition takes alone,"
                            + " past which the disjunction is declined naming that figure"),
            // A count of statements about values written out: written out as its choices where
            // they come to few enough parts, and otherwise held as the count, which omits nothing.
            // A reader that takes the count apart is handed its choices no further than its own
            // figure, and past it says so.
            Map.entry("souther.compiler.meaning.WhichOfThemHold#stated()"
                            + "Lsouther/compiler/meaning/Proposition;",
                    "omits no work a reader is owed: past either figure the count is held whole,"
                            + " every choice still what it states"),
            Map.entry("souther.compiler.meaning.Conclusion$Shared#<init>("
                            + "Ljava/util/Optional;Lsouther/compiler/partition/CompositionBudget;"
                            + "Lsouther/compiler/meaning/Conclusion$Shared;)V",
                    "how many parts a concluding counts a statement to and no further than one"
                            + " past, handed in by whoever asks"),
            Map.entry("souther.compiler.meaning.Proposition$SoManyHold#writtenOutForAReader()"
                            + "Lsouther/compiler/meaning/WhichOfThemHold$Written;",
                    "writes a count's choices out no further than either figure, and past one"
                            + " hands a reader none and says which, which the reader says as more"
                            + " choices than are written out, naming it"),
            Map.entry("souther.compiler.meaning.WhichOfThemHold#written("
                            + "Lsouther/compiler/partition/CompositionBudget;"
                            + "Lsouther/compiler/partition/CompositionBudget;)"
                            + "Lsouther/compiler/meaning/WhichOfThemHold$Written;",
                    "stops writing the choices out past either figure handed in, and says which"
                            + " it was past"),
            // Every count one reader is handed, written out together and held to one figure for
            // the parts; past it, or past how many choices one count is handed, the reader is told
            // which.
            Map.entry("souther.compiler.meaning.CountsWrittenOut#<clinit>()V",
                    "how many parts every count one reader is handed comes to together"),
            Map.entry("souther.compiler.meaning.CountsWrittenOut#<init>(ZLjava/util/Map;)V",
                    "starts a reader's writing out at the figure, which every count it is handed"
                            + " is charged to, and past which it is handed none and told the figure"),
            // The assignments of a count's statements that hold together with the rest of a way:
            // as many are looked for as a way is looked along, and past a figure the walk says
            // which it was and proves nothing.
            Map.entry("souther.compiler.partition.CountedWays$Search#run("
                            + "Ljava/lang/Object;I)Lsouther/compiler/partition/CountedWays$Found;",
                    "hands on the figure the search ran past, or the one that left assignments"
                            + " unhanded, so that no way is said to be every way past it"),
            Map.entry("souther.compiler.partition.CountedWays$Steps#<init>(I)V",
                    "starts the walks an assignment may be walked again in at as many as ways are"
                            + " looked along, and says when there are none left"),
            Map.entry("souther.compiler.partition.CountedWays$Steps#take()Z",
                    "keeps the steps as the figure that ran out, where they run out before the"
                            + " walks, which every reader of a search stopped says"),
            Map.entry("souther.compiler.partition.CountedWays$Steps#takeAWalk()Z",
                    "keeps the walks as the figure that ran out, where they run out before the"
                            + " steps, which every reader of a search stopped says"),
            Map.entry("souther.compiler.partition.CountedWays$Steps#ofAWay()"
                            + "Lsouther/compiler/partition/CountedWays$Steps;",
                    "the steps a whole way's counts take together, which the searches and the walks"
                            + " of their assignments all take from"),
            Map.entry("souther.compiler.partition.CountedWays$Steps#ofAProbe()"
                            + "Lsouther/compiler/partition/CountedWays$Steps;",
                    "the steps one probe of whether a count can hold takes: its share of a way's,"
                            + " past which the probe proves nothing"),
            Map.entry("souther.compiler.partition.CountedWays$Expansion#add("
                            + "Lsouther/compiler/partition/OneOfEach$Way;)V",
                    "says the figure a way left as it stands was left at, and keeps its count"),
            Map.entry("souther.compiler.partition.CountedWays$Expansion#result("
                            + "Ljava/util/List;)Lsouther/compiler/partition/OneOfEach$Walked;",
                    "hands on the figure the ways were stopped at, and proves no way closed"
                            + " without a reason"),
            Map.entry("souther.compiler.partition.CountedWays$Expansion#keep("
                            + "Lsouther/compiler/partition/OneOfEach$Way;)V",
                    "keeps a way until as many are kept as are looked along, and says that figure"
                            + " of the ones left out"),
            Map.entry("souther.compiler.partition.CountedWays$Expansion#expand("
                            + "Lsouther/compiler/partition/OneOfEach$Way;Ljava/util/List;"
                            + "Ljava/util/List;)V",
                    "looks for no more assignments than there is room for among the ways looked"
                            + " along, and says that figure when it leaves some"),
            Map.entry("souther.compiler.partition.Cutting#linesOnOneQuantityPastTheFigure("
                            + "Ljava/util/Set;)"
                            + "Lsouther/compiler/inputs/BlockReason$WhereALineDecidesNotWorkedOut;",
                    "counts the lines one quantity is cut by against the readings figure, and"
                            + " hands over that figure as the reason where a statement's lines are"
                            + " not worked out, for a comparison to be said stopped at it and for an"
                            + " application drawing them to be left to the comparisons inside it"),
            Map.entry("souther.compiler.partition.DecisionCondition$AStatement#of("
                            + "Lsouther/compiler/meaning/Proposition;Z)Ljava/util/Optional;",
                    "walks the denials of a statement as far as the readings figure to name the"
                            + " column it and its denial are, and hands back none past it, for the"
                            + " condition to be a column said not read at it"),
            Map.entry("souther.compiler.meaning.TheWholeNumbersAListStartsWith#planFor("
                            + "Lsouther/compiler/meaning/Proposition;)"
                            + "Lsouther/compiler/meaning/TheWholeNumbersAListStartsWith$Plan;",
                    "plans a comparison on no element of a list of whole numbers where its"
                            + " divisors come round in more elements than the readings figure, and"
                            + " the plan hands that over as what it reads, for the comparison to be"
                            + " said not read at it"),
            Map.entry("souther.compiler.partition.DecisionReading#<clinit>()V",
                    "how many paths through one body a decision is read for"),
            Map.entry("souther.compiler.partition.WaysNoInputTakes#<init>()V",
                    "holds the figure, which every asking it stops answers with: a way not proved"
                            + " is a way kept and its rules are read as rules, and a way no input"
                            + " gets past whose smaller proof it stopped is said with the figure"),
            Map.entry("souther.compiler.partition.DecisionReading#of("
                            + "Ljava/lang/String;Lsouther/compiler/check/AnalysisBody;"
                            + "Lsouther/compiler/inputs/InputReading;"
                            + "Lsouther/compiler/inputs/InputReads;"
                            + "Lsouther/compiler/partition/CaseCandidates;)"
                            + "Lsouther/compiler/partition/DecisionReading;",
                    "hands the figure to the reading of the ways, and says which it reached"),

            // The numbers of a set an account walks. Each of these is an account whose numbers are
            // whole and whose window is wider than the figure, so the figure bounds how many it
            // tries and what it hands over beside them is whether it ran out of numbers first.
            Map.entry("souther.compiler.partition.TermRealizations#holding("
                            + "Lsouther/compiler/types/Type;Ljava/util/List;"
                            + "Lsouther/compiler/partition/AskedAt;"
                            + "Lsouther/compiler/inputs/TermOrders;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "how many counts a container is asked to hold, and whether they were all the"
                            + " set admits"),
            Map.entry("souther.compiler.partition.TermRealizations#counting("
                            + "Lsouther/compiler/partition/AskedAt;"
                            + "Lsouther/compiler/types/Type;Ljava/util/List;"
                            + "Lsouther/compiler/inputs/TermOrders;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;"
                            + "Lsouther/compiler/partition/DemandsInside;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "how many counts of a run's values or of a tree's nodes are composed for,"
                            + " and whether they were all the set admits"),
            Map.entry("souther.compiler.partition.TermRealizations#aLineToTheValue("
                            + "Lsouther/compiler/inputs/NumericTerm$TakenOver;"
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/partition/AskedAt;"
                            + "Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "how many lengths of a line a tree is composed for, and whether they were all"
                            + " the set admits"),
            Map.entry("souther.compiler.partition.TermRealizations#holdingThatManyOfAClass("
                            + "Lsouther/compiler/semantics/CodePointClass;"
                            + "Lsouther/compiler/semantics/CaseMapping;"
                            + "Lsouther/compiler/types/Type;"
                            + "Lsouther/compiler/partition/AskedAt;"
                            + "Lsouther/compiler/inputs/TermOrders;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "how many counts a string is asked to hold of a class, and whether they were"
                            + " all the set admits"),
            Map.entry("souther.compiler.partition.TermRealizations#lengthsFrom(I)"
                            + "Ljava/util/List;",
                    "how far past a count a string the type admits is looked for; a plain string"
                            + " is offered whichever is found, so reaching it gives up no count"),
            Map.entry("souther.compiler.partition.TermRealizations#stringsHoldingTheirNumbers("
                            + "Ljava/util/Map;Lsouther/compiler/types/Type;"
                            + "Ljava/util/SequencedMap;"
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/check/RuleReadingContext;)"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "how many numbers of each demand are tried, up to which count every way of"
                            + " writing a string is looked at, how many code points a string"
                            + " written to come to a sum may hold, and how many steps the search"
                            + " may take: each is handed over as what stopped it where nothing was"
                            + " found"),
            Map.entry("souther.compiler.partition.Generator#standingOnARemainder("
                            + "Lsouther/compiler/inputs/SearchRegion;"
                            + "Lsouther/compiler/partition/RowDemand$OnARemainder;"
                            + "Ljava/util/function/Function;"
                            + "Lsouther/compiler/partition/WitnessSearch;)"
                            + "Lsouther/compiler/partition/NumericWitness$Standing;",
                    "how many values of a form are tried for the remainders a condition leaves,"
                            + " handed over as what stopped it where nothing was found"),
            Map.entry("souther.compiler.partition.TermRealizations#dateAnswering("
                            + "Ljava/util/List;Lsouther/compiler/check/Carrier;"
                            + "Lsouther/compiler/numeric/Today;)"
                            + "Lsouther/compiler/partition/TermRealizations$Search;",
                    "how many years the first year asked is walked over, and whether they were all"
                            + " of them; with no year asked, one cycle of the calendar is walked,"
                            + " which is every day there is"),
            Map.entry("souther.compiler.partition.TermRealizations#wholeNumbers("
                            + "Lsouther/compiler/numeric/NumericDomain$Bounds;"
                            + "Ljava/util/function/Predicate;"
                            + "Ljava/math/BigInteger;Ljava/math/BigInteger;I"
                            + "Lsouther/compiler/numeric/UsualPlace;)"
                            + "Lsouther/compiler/partition/TermRealizations$Tried;",
                    "names the figure as what left more of the set untried, where the walk filled"
                            + " what it was allowed before the window ran out"),
            // The number of a run that leaves the remainders asked for, solved for. A figure bounds
            // how many remainders of each demand and how many combinations of them are tried, and
            // what it hands over is the answer that says a figure stopped it.
            Map.entry("souther.compiler.partition.RemainderSolutions#solve("
                            + "Ljava/util/List;"
                            + "Lsouther/compiler/partition/RemainderSolutions$Value;"
                            + "Lsouther/compiler/check/Carrier;)"
                            + "Lsouther/compiler/partition/RemainderSolutions$Answer;",
                    "names the figure as what left remainders or combinations untried, as an"
                            + " answer apart from there being no number"),
            Map.entry("souther.compiler.partition.RemainderSolutions#choicesOf("
                            + "Lsouther/compiler/partition/RemainderSolutions$Demand;"
                            + "Ljava/math/BigInteger;Lsouther/compiler/check/Carrier;[II)"
                            + "Lsouther/compiler/partition/RemainderSolutions$Choices;",
                    "holds how many of a demand's remainders are tried, and says whether they were"
                            + " every one it admits, which is what the answer above says it stopped"
                            + " at"),
            // The numbers a place may be where several of its quotients are asked for. The run the
            // demands leave is walked as whole numbers, so the figure bounds how many of them are
            // tried — and what it hands over is that walk's own answer.
            Map.entry("souther.compiler.partition.TermRealizations#numbersInside("
                            + "Lsouther/compiler/numeric/NumericDomain$Bounds;"
                            + "Lsouther/compiler/check/Carrier;Ljava/util/function/Predicate;)"
                            + "Lsouther/compiler/partition/TermRealizations$Tried;",
                    "how many numbers of the run the demands leave are tried, and whether they"
                            + " were all of it"),
            Map.entry("souther.compiler.partition.TermRealizations$MovedDates#get()"
                            + "Lsouther/compiler/partition/TermRealizations$Realization;",
                    "names the figure where no date was found and the years were not all walked"),

            // The readings. Each takes a figure that was handed over and says what it comes to.
            Map.entry("souther.compiler.partition.Generator$UnresolvedCombination$Reason#wordFor("
                            + "Ljava/util/Collection;)"
                            + "Lsouther/compiler/partition/Generator$UnresolvedCombination$Reason;",
                    "the word a search stopped by these comes back with"),
            Map.entry("souther.compiler.report.Reasons#budgets("
                            + "Lsouther/compiler/publish/CanonicalSelection;)"
                            + "Lsouther/compiler/diag/msg/Message;",
                    "what a figure is called where a reader meets one"),
            // The order. It reaches every figure and hands none of them anywhere: what it decides
            // is which of them a reader is told about first, where two were reached.
            Map.entry("souther.compiler.publish.PublicationOrders#<clinit>()V",
                    "the order the figures are said in, where a search met more than one"),
            Map.entry("souther.compiler.query.EstablishmentGap$Composition#runSensitivity()"
                            + "Lsouther/compiler/observe/RunSensitivity;",
                    "asks each figure of a gap whether a wider run goes past it"),
            // A budget as the figure a reader is told stopped something: what it is called, what
            // it counts and what it stands at, read off the budget and handed on with it.
            Map.entry("souther.compiler.observe.Figure$Budget#name()Ljava/lang/String;",
                    "what a budget reached is called where a reader is told it stopped something"),
            Map.entry("souther.compiler.observe.Figure$Budget#countsSaid()"
                            + "Lsouther/compiler/diag/msg/Message;",
                    "what a budget reached counts, in a reader's words"),
            Map.entry("souther.compiler.partition.NearbyValues#shapesOf("
                            + "Ljava/lang/String;Lsouther/compiler/meaning/PieceDemand;"
                            + "Ljava/util/List;Ljava/util/function/Consumer;)Ljava/util/List;",
                    "hands the figure over to whoever asked for the strings, where a string is seen"
                            + " in more pieces than it puts one together of"),
            Map.entry("souther.compiler.partition.NearbyValues#heldBy("
                            + "Lsouther/compiler/meaning/PieceDemand;"
                            + "Lsouther/compiler/check/RuleReadingContext;Ljava/util/List;"
                            + "Ljava/util/function/Consumer;)Ljava/util/List;",
                    "hands the figure over to whoever asked for the strings, where the row holds more"
                            + " strings to take a piece from than it tries"),
            Map.entry("souther.compiler.partition.Generator$ReplacementWitness#asFigures("
                            + "Ljava/util/Collection;)Ljava/util/List;",
                    "hands the budgets a search for a rewrite's row met on as the figures it"
                            + " stopped at"),
            Map.entry("souther.compiler.query.EstablishmentGap$Composition#figures()"
                            + "Ljava/util/List;",
                    "names the budgets a gap was stopped at, where they are all that held it open"),
            Map.entry("souther.compiler.query.Weakening#figures()Ljava/util/List;",
                    "names the budget a decision's reading stopped at, for a reader told a wider"
                            + " run may read past it"),
            // Which figure each reason a part was not read or a condition not taken in stopped at,
            // said once for every reader that names the figure: a gap on the way, a rule that
            // drew no line, a composer of an answer.
            Map.entry("souther.compiler.meaning.WhyUnread#figure()Ljava/util/Optional;",
                    "the figure each reason a part was not read stopped at, which every reader"
                            + " naming the figure reads"),
            Map.entry("souther.compiler.meaning.WhyUnread#pastTheTotalReadings()"
                            + "Lsouther/compiler/meaning/WhyUnread;",
                    "the stop where the readings in all of one condition run out, which holds"
                            + " the figure the compilation held them to"),
            Map.entry("souther.compiler.meaning.WhyUnread#<clinit>()V",
                    "the kind of each reason that stops at a figure a compilation may set, at the"
                            + " figure declared: what a word for the reason says, and no stop that"
                            + " was made"),
            Map.entry("souther.compiler.meaning.WhyUnread#pastTheReadings()"
                            + "Lsouther/compiler/meaning/WhyUnread;",
                    "the stop where the readings of one condition along one way run out, which"
                            + " holds the figure the compilation held them to"),
            Map.entry("souther.compiler.meaning.WhyNotTaken#pastTheWaysRead()"
                            + "Lsouther/compiler/meaning/WhyNotTaken;",
                    "the stop where the ways an element may meet a condition run past the readings"
                            + " of one condition, which holds the figure they were held to"),
            Map.entry("souther.compiler.meaning.CountsWrittenOut#of("
                            + "Lsouther/compiler/meaning/Proposition;ZLjava/util/Map;)"
                            + "Lsouther/compiler/meaning/CountsWrittenOut$Handed;",
                    "the figure the readings of one condition are held to, which what is kept of"
                            + " a statement written out is kept for"),
            Map.entry("souther.compiler.meaning.CountsWrittenOut$Writing#read("
                            + "Lsouther/compiler/meaning/Proposition;)"
                            + "Lsouther/compiler/meaning/CountsWrittenOut$Handed;",
                    "the stop where what is written out comes to more parts than a reader is"
                            + " handed, which holds the figure it was held to"),
            Map.entry("souther.compiler.meaning.CountsWrittenOut#choicesOf("
                            + "Lsouther/compiler/meaning/Proposition$SoManyHold;)"
                            + "Lsouther/compiler/meaning/CountsWrittenOut$Handed;",
                    "the stop where the choices of a count come to more parts than a reader is"
                            + " handed, which holds the figure it was held to"),
            Map.entry("souther.compiler.meaning.CountsWrittenOut#casesOf("
                            + "Lsouther/compiler/meaning/Proposition$OfTheWays;)"
                            + "Lsouther/compiler/meaning/CountsWrittenOut$Handed;",
                    "the stop where what is written out comes to more parts than a reader is"
                            + " handed, which holds the figure it was held to"),
            Map.entry("souther.compiler.meaning.SharedPropositions#choices("
                            + "Lsouther/compiler/meaning/Proposition$SoManyHold;"
                            + "Ljava/util/function/Supplier;)"
                            + "Lsouther/compiler/meaning/WhichOfThemHold$Written;",
                    "the figure the readings of one condition are held to, which the choices"
                            + " kept for a count are kept for")));

    /**
     * The places that read a figure are the places that say they do.
     *
     * <p>Both ways round. A place missing from the list is one nobody has said what it does with
     * the figure it reached; a place in the list that reads none is a rule about code that has gone.
     */
    @Test
    void aFigureIsReachedOnlyWhereSomethingSaysWhatItDoesWithIt() throws Exception {
        Set<String> found = new LinkedHashSet<>();
        for (Compiled.Site site : Compiled.sites()) {
            if (site.owner().equals(BUDGET) && !site.member().equals("<init>")
                    && !site.from().equals(BUDGET)
                    && !javacsOwn(site.from(), site.method())) {
                found.add(site.at());
            }
        }
        // The figures' own class reads itself, which is what an enum is; counted as a reader, every
        // constant would be a place to explain.
        found.add(BUDGET + "#<clinit>()V");

        List<String> unsaid = new ArrayList<>(found);
        unsaid.removeAll(READ_AT.keySet());
        List<String> gone = new ArrayList<>(READ_AT.keySet());
        gone.removeAll(found);

        assertEquals(List.of(), unsaid,
                "a figure of this compiler's reached where nothing says what it does with it."
                        + " Either it hands the budget over, and the list says so, or it swallows"
                        + " it — and a swallowed budget is a stop nothing downstream can see");
        assertEquals(List.of(), gone,
                "a rule about a place that no longer reads a figure");
    }

    /**
     * A class javac wrote, which is not a place anybody decided anything.
     *
     * <p>A switch over the figures compiles to a table beside the class that switches, and the
     * table reads every constant to number them. Counted as readers, every exhaustive switch would
     * be a place to write a sentence about — and the sentence would be about the switch, which is
     * already named here by the method that holds it.
     *
     * <p>The table is built where a class is prepared, which is what tells it from a class somebody
     * wrote. An anonymous class is named the same way and its methods are code as much as any
     * other's, so a figure read in one is a figure read here — exempted by the name alone, the one
     * place the reading of a border spends this compiler's figures was a place nothing asked about.
     */
    private static boolean javacsOwn(String from, String method) {
        int nested = from.lastIndexOf('$');
        return nested >= 0 && from.length() > nested + 1
                && Character.isDigit(from.charAt(nested + 1))
                && method.equals("<clinit>");
    }
}
