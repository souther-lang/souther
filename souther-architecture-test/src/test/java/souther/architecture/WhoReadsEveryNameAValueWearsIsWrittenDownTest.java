package souther.architecture;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.LoadableConstantEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.MethodHandleEntry;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which methods take every name off a value one at a time.
 *
 * <p>Three ways do it: the walk itself ({@code TypeOps#newtypeSpine}), the names it took off
 * ({@code TypeOps#newtypeChain}), and a position read whole ({@code TypeView#of}, or the same kept
 * for the declarations it is read under, {@code RuleReadingSource#viewOf}). Each asks what
 * every name wraps, so over a chain of names each costs the chain — and a reader that wanted only
 * what is under the names, or only whether one is worn, pays that for an answer the compilation
 * already holds ({@code NewtypeInners#terminal}) or a step that is one name long
 * ({@code TypeOps#outermost}).
 *
 * <p>So the readers that do walk are written down. What entitles one is that it uses the names
 * themselves — puts them back on, reads the rules written at each, reports one. Code generation is
 * not entitled by what it records: a class is built against the projection of the name it reads,
 * which says what that class links by, and not against the declarations under it. A reader that
 * wants the shape alone reads {@code TypeView#shapeOf}, and a reader that wants the base reads
 * {@code TypeOps#base}.
 *
 * <p>Read off the compiled classes, per method and per overload ({@link AMethod}), and a method
 * handed over to be called later is a caller. The rows are named rather than counted: a walk that
 * read no instructions comes back with nothing, which is not what this expects.
 */
class WhoReadsEveryNameAValueWearsIsWrittenDownTest {

    private static final String CHECK = "souther/compiler/check/";

    private static final String TYPE_OPS = CHECK + "TypeOps";

    private static final String TYPE_VIEW = CHECK + "TypeView";

    private static final String RULE_READING_SOURCE = CHECK + "RuleReadingSource";

    private static final CompiledOutputs COMPILED = CompiledOutputs.ofWhatThisRepositoryPublishes();

    private static final String INPUTS = "souther/compiler/inputs/";

    private static final String PARTITION = "souther/compiler/partition/";

    private static final String TYPE = "Lsouther/compiler/types/Type;";

    private static final String INNERS = "L" + CHECK + "NewtypeInners;";

    private static final String SYMBOLS = "L" + CHECK + "Symbols;";

    private static final String KINDS = "L" + CHECK + "DeclarationKinds;";

    private static final String SUMS = "L" + CHECK + "SumCases;";

    private static final String CONTEXT = "L" + CHECK + "RuleReadingContext;";

    private static final String SOURCE = "L" + CHECK + "RuleReadingSource;";

    private static final String CHOSEN = "L" + CHECK + "ChosenIn;";

    private static final String HELD = "L" + CHECK + "FieldDomains$Held;";

    private static final String LIMITS = "L" + CHECK + "FieldDomains$ConstructionLimits;";

    private static final String ADMITTED = "Lsouther/compiler/values/AdmissibleSet;";

    private static final String REALIZATION = "L" + PARTITION + "TermRealizations$Realization;";

    private static final String PROPOSALS = "L" + PARTITION + "Proposals;";

    private static final String THE_SPINE = TYPE_OPS + "#newtypeSpine";

    private static final String THE_NAMES = TYPE_OPS + "#newtypeChain";

    private static final String THE_POSITION = TYPE_VIEW + "#of";

    /**
     * Every method that walks, and the way it walks by.
     *
     * <p>The walk and what is made of it: the names it took off, a position read whole, the
     * position read off the declarations, and the terminal of a capability that does not hold it
     * whole — which is that capability walking, and is answered once per module where the
     * compilation answers it.
     *
     * <p>A reading of the rules on each name: a value is read at the path each name it wears is
     * worn under.
     *
     * <p>Readers of a position that put its names back on a value they build, read the rules
     * written at each name, or tell what a value is written under: every one of them reads
     * {@code TypeView#wrappers} whole, directly or through what it hands the position to.
     *
     * <p>The fields of a record, which is under no name: the position kept for the declarations is
     * the one worked out already.
     *
     * <p>How many values a type has that differ: a count is given only where the rules written at
     * each name it wears are shown to leave every value, so each name is asked.
     *
     * <p>The form a value is written into an issue in: a newtype is reported as what it wraps, and
     * the form names each name the value is opened through on the way there.
     *
     * <p>What arriving at a position by an arm says of the value there: a path does not say how
     * many of the names an arm's scrutinee took off, so the value is read under each name it wears
     * as well as under all of them.
     */
    private static final List<String> WALKING = List.of(
            row(CHECK + "BoundaryConstraints", "messageForm",
                    "(" + TYPE + "Ljava/util/Set;)Lsouther/compiler/core/MessageForm;", THE_SPINE),
            row(CHECK + "ElementsApart", "heldAt",
                    "(" + TYPE + "L" + CHECK + "RuleKey;Ljava/util/function/Function;" + SOURCE
                            + ")Ljava/util/List;",
                    THE_POSITION),
            row(CHECK + "ElementsApart", "keptAt",
                    "(Lsouther/compiler/types/TypeSymbol$AtModule;L" + CHECK + "RuleKey;" + TYPE
                            + "Ljava/util/function/Function;" + SOURCE + ")Ljava/util/List;",
                    THE_POSITION),
            row(CHECK + "EntryHeld", "admission",
                    "(" + TYPE + "Ljava/math/BigDecimal;"
                            + "Lsouther/compiler/types/TypeSymbol$AtModule;" + CONTEXT + ")L"
                            + CHECK + "EntryHeld$Admission;",
                    THE_POSITION),
            row(CHECK + "EntryHeld", "numberAmong",
                    "(" + TYPE + "Lsouther/compiler/numeric/OrderedRuns;"
                            + "Lsouther/compiler/types/TypeSymbol$AtModule;" + CONTEXT
                            + ")L" + CHECK + "EntryHeld$Among;",
                    THE_POSITION),
            row(CHECK + "EntryHeld", "typeAt",
                    "(" + TYPE + "Ljava/util/List;" + SOURCE + ")" + TYPE,
                    THE_POSITION),
            row(CHECK + "EntryHeld", "valueTypeOf",
                    "(L" + CHECK + "RuleKey;Lsouther/compiler/types/TypeSymbol$AtModule;"
                            + SOURCE + ")" + TYPE,
                    THE_POSITION),
            row(CHECK + "InvariantChecker", "name",
                    "(Lsouther/compiler/core/Core;L" + CHECK + "RuleKey;" + TYPE + "L" + CHECK
                            + "Denotations;" + SYMBOLS
                            + "ILjava/util/Map;Ljava/util/Map;Ljava/util/Map;Ljava/util/Map;)V",
                    THE_NAMES),
            row(CHECK + "NewtypeInners", "terminal", "(" + TYPE + ")" + TYPE, THE_SPINE),
            row(CHECK + "PlacesTheRulesRead", "readsOf",
                    "(" + TYPE + SOURCE + ")Ljava/util/List;", THE_POSITION),
            row(CHECK + "RuleReadingSource", "fieldsOf",
                    "(Lsouther/compiler/types/TypeSymbol;)Ljava/util/Map;", THE_POSITION),
            row(CHECK + "RuleReadingSource", "viewed", "(" + TYPE + ")L" + TYPE_VIEW + ";",
                    THE_POSITION),
            row(CHECK + "RuleReadingSource", "whichValue",
                    "(Lsouther/compiler/observe/ObservedValue;" + TYPE
                            + ")Lsouther/compiler/observe/WhichValue;",
                    THE_POSITION),
            row(CHECK + "SidesBalanced", "elementsStandAlone",
                    "(Lsouther/compiler/types/TypeSymbol$AtModule;L" + CHECK + "RuleKey;" + SOURCE
                            + ")Z",
                    THE_POSITION),
            row(CHECK + "TypeCardinality", "standingApart",
                    "(" + TYPE + TYPE + "Ljava/util/List;" + CONTEXT + ")Ljava/util/List;",
                    THE_POSITION),
            row(TYPE_OPS, "newtypeChain", "(" + TYPE + INNERS + ")Ljava/util/List;", THE_SPINE),
            row(TYPE_VIEW, "asWritten",
                    "(" + TYPE + SYMBOLS + KINDS + SUMS + ")L" + TYPE_VIEW + ";",
                    THE_POSITION),
            row(TYPE_VIEW, "of",
                    "(" + TYPE + INNERS + SYMBOLS + KINDS + SUMS + ")L" + TYPE_VIEW + ";",
                    THE_SPINE),
            row(CHECK + "ValuePlaces", "read", "()L" + CHECK + "ValuePlaces$Reading;",
                    THE_POSITION),
            row(CHECK + "ValueUniverse", "howManyDiffer", "(" + TYPE + CONTEXT + ")J",
                    THE_POSITION),
            row(INPUTS + "DeclaredInput", "readingsOf", "(" + TYPE + ")Ljava/util/List;",
                    THE_SPINE),
            row(INPUTS + "InputDomain", "walk",
                    "(L" + INPUTS + "TermPath;" + TYPE + "L" + INPUTS + "ExpansionTrace;" + CONTEXT
                            + "L" + CHECK + "TypeCardinality$Counts;"
                            + "L" + INPUTS + "PlacedRules;Ljava/util/List;Ljava/util/List;"
                            + "Ljava/util/Set;L" + INPUTS + "RuleHandoffs;L" + INPUTS
                            + "NameReach$Observed;L" + INPUTS + "InputDomain$Gathered;L" + INPUTS
                            + "InputDomain$Reach;)V",
                    THE_POSITION),
            row(INPUTS + "TermOrdering", "namesWorn", "(" + TYPE + INNERS + ")Ljava/util/List;",
                    THE_SPINE),
            row(PARTITION + "AValueOfTheInput", "heldList",
                    "(L" + TYPE_VIEW + ";L" + INPUTS + "TermPath;L" + PARTITION
                            + "AValueOfTheInput$Lists;L" + INPUTS + "InputReading;)L" + PARTITION
                            + "AValueOfTheInput$WholeRun;", THE_POSITION),
            row(PARTITION + "AValueOfTheInput", "walk",
                    "(L" + INPUTS + "TermPath;" + TYPE + "Ljava/util/Set;L" + PARTITION
                            + "AValueOfTheInput$Lists;L" + INPUTS
                            + "InputReading;Ljava/util/Map;Ljava/util/List;)I", THE_POSITION),
            row(PARTITION + "BehaviorInputs", "viewOf", "(" + TYPE + ")L" + TYPE_VIEW + ";",
                    THE_POSITION),
            row(PARTITION + "CardinalityComposer", "composeAcross",
                    "(Ljava/util/List;Ljava/util/List;Ljava/util/SequencedMap;L" + INPUTS
                            + "TermPath;L" + INPUTS + "TermPath;L" + PARTITION
                            + "ContainersAddingUp$HowManyIsAskedFor;" + TYPE
                            + "L" + PARTITION
                            + "ElementRules;Lsouther/compiler/meaning/Quantity$TheValue;L"
                            + INPUTS + "Quantities;L" + INPUTS + "SearchRegion;"
                            + CONTEXT + ")" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "CardinalityComposer", "composeAlike",
                    "(" + TYPE + "L" + PARTITION + "ElementRules;L" + PARTITION
                            + "RealizationTarget$OfANumber;L"
                            + PARTITION
                            + "RealizationTarget$OfANumber;Ljava/util/SequencedMap;L" + INPUTS
                            + "Quantities;L" + INPUTS + "SearchRegion;" + CONTEXT + ")"
                            + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "CardinalityComposer", "composeOneByOne",
                    "(Ljava/util/List;Ljava/util/List;Ljava/util/List;Ljava/util/List;L"
                            + PARTITION + "NumericSet;Ljava/util/List;Ljava/util/List;"
                            + "Ljava/util/SequencedMap;L" + INPUTS + "TermPath;" + TYPE
                            + "L" + PARTITION
                            + "ElementRules;Lsouther/compiler/meaning/Quantity$TheValue;L"
                            + INPUTS + "Quantities;L" + INPUTS + "SearchRegion;"
                            + CONTEXT + ")" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "CardinalityComposer$Standing$WhereItIsWritten", "written",
                    "(Ljava/util/List;IIL" + PARTITION + "Tries;Ljava/util/function/Predicate;)"
                            + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "ConstructionPlan", "applying",
                    "(L" + PARTITION + "ConstructionPlan$Settled;L" + INPUTS + "Refinement;" + INNERS
                            + SYMBOLS + KINDS + SUMS + ")L" + PARTITION
                            + "ConstructionPlan$Settled;",
                    THE_POSITION),
            row(PARTITION + "ConstructionPlan", "node",
                    "(" + TYPE + "L" + INPUTS + "TermPath;" + INNERS + SYMBOLS + KINDS + SUMS
                            + "ILjava/util/Set;L" + INPUTS + "Requirements;L" + PARTITION
                            + "ConstructionPlan$ContentsComposed;L" + PARTITION
                            + "ConstructionPlan$WhatItMayHold;L" + PARTITION
                            + "ConstructionPlan$RulesUnder;)L" + PARTITION
                            + "ConstructionPlan$NodeResult;",
                    THE_POSITION),
            row(PARTITION + "ContainersAddingUp", "composedThrough",
                    "(L" + PARTITION + "ContainersAddingUp$FieldSolved;"
                            + "Lsouther/compiler/numeric/Place;" + TYPE + "Ljava/util/List;L" + INPUTS
                            + "TermOrders;L" + INPUTS + "SearchRegion;" + CONTEXT + "L" + PARTITION
                            + "ContainersAddingUp$HowManyIsAskedFor;Ljava/util/List;L" + PARTITION
                            + "DemandsInside;" + REALIZATION + ")" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "CountWitnesses", "collectionsTold",
                    "(" + TYPE + "ZLjava/util/List;Ljava/util/List;"
                            + "Lsouther/compiler/check/DeclaredBounds$CountRange;" + CONTEXT
                            + "Ljava/util/Set;)Ljava/util/List;",
                    THE_POSITION),
            row(PARTITION + "ElementRules$Clauses", "ofTheValueAt",
                    "(L" + INPUTS + "TermPath;" + TYPE + ")V",
                    THE_POSITION),
            row(PARTITION + "ElementsKeptApart", "keysMayRepeat",
                    "(Lsouther/compiler/core/Core;Lsouther/compiler/core/Core$Block;" + CONTEXT
                            + ")Z",
                    THE_POSITION),
            row(PARTITION + "ElementsOfAType", "withOneElement",
                    "(" + TYPE + CONTEXT + ")" + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "InputsRowsRanWith", "takenAt",
                    "(" + TYPE + "Lsouther/compiler/observe/ObservedValue;L" + CHECK
                            + "RuleReadingSource;Ljava/util/List;)V",
                    THE_POSITION),
            row(PARTITION + "InputsRowsRanWith", "withoutTheNamesWorn",
                    "(" + TYPE + "Lsouther/compiler/observe/ObservedValue;L" + CHECK
                            + "RuleReadingSource;)Lsouther/compiler/observe/ObservedValue;",
                    THE_POSITION),
            row(PARTITION + "NearbyValues", "of",
                    "(Lsouther/compiler/observe/ObservedValue;" + TYPE + CONTEXT + "L" + INPUTS
                            + "TermPath;Ljava/util/List;L" + PARTITION
                            + "NearbyValues$Leaves;)Ljava/util/Iterator;",
                    THE_POSITION),
            row(PARTITION + "NestedContainersAddingUp", "levelsOf",
                    "(" + TYPE + "Ljava/util/List;L" + INPUTS + "SearchRegion;" + CONTEXT + "L"
                            + PARTITION + "ContainersAddingUp$HowManyIsAskedFor;L" + PARTITION
                            + "DemandsInside;L" + PARTITION + "ContainersAddingUp$WhatWasLeft;)L"
                            + PARTITION + "NestedContainersAddingUp$Levels;",
                    THE_POSITION),
            row(PARTITION + "NestedContainersAddingUp", "ofTheLeaves",
                    "(" + TYPE + "L" + INPUTS + "TermPath;" + CONTEXT + ")L" + TYPE_VIEW + ";",
                    THE_POSITION),
            row(PARTITION + "NestedContainersAddingUp", "typeAlong",
                    "(" + TYPE + "L" + INPUTS + "TermPath;L" + INPUTS + "TermPath;" + CONTEXT
                            + ")" + TYPE,
                    THE_POSITION),
            row(PARTITION + "ObservedFixtures", "of",
                    "(Lsouther/compiler/observe/ObservedValue;" + TYPE + CONTEXT + ")L" + PARTITION
                            + "ObservedFixtures$Writing;",
                    THE_POSITION),
            row(PARTITION + "PartitionClasses", "of",
                    "(" + TYPE + CONTEXT + "Ljava/util/Set;)Ljava/util/List;", THE_POSITION),
            row(PARTITION + "Partitions", "admittedStrings",
                    "(" + TYPE + CONTEXT + "I)Ljava/util/List;", THE_POSITION),
            row(PARTITION + "Partitions", "balancedSides",
                    "(" + TYPE + "L" + CHECK + "SidesBalanced$Requirement;" + LIMITS + CONTEXT + ")"
                            + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "Partitions", "displacedRepresentativesOf",
                    "(" + TYPE + CONTEXT + LIMITS + ")" + PROPOSALS, THE_POSITION),
            row(PARTITION + "Partitions", "holdingTheEntriesAskedFor",
                    "(" + TYPE + "Ljava/util/List;Ljava/util/Map;" + LIMITS + CONTEXT + ")"
                            + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "Partitions", "inReserve",
                    "(" + TYPE + CONTEXT + CHOSEN + "Ljava/util/List;)Ljava/util/List;",
                    THE_POSITION),
            row(PARTITION + "Partitions", "leftTheFieldsOfAnElement",
                    "(Lsouther/compiler/types/TypeSymbol$AtModule;L" + INPUTS + "TermPath;L"
                            + INPUTS + "SearchRegion;" + CONTEXT + ")Ljava/util/Map;",
                    THE_POSITION),
            row(PARTITION + "Partitions", "limitsAt",
                    "(" + TYPE + "Ljava/util/List;" + CONTEXT + ")" + LIMITS, THE_POSITION),
            row(PARTITION + "Partitions", "measureAt",
                    "(Ljava/util/List;L" + PARTITION + "PositionMeasurements;L" + PARTITION
                            + "Axis;L" + INPUTS + "NumericTerm$FromOnePosition;Ljava/util/List;"
                            + "Ljava/util/List;L" + INPUTS + "Quantities;" + CONTEXT
                            + "Lsouther/compiler/values/Allowance;L" + INPUTS + "RulesWithNoLine;L"
                            + INPUTS + "RulesWithNoLine$Gathered;L" + PARTITION
                            + "EvidenceAccount;)L" + PARTITION + "BodyCutInspection;",
                    THE_POSITION),
            row(PARTITION + "Partitions", "notOffered",
                    "(" + TYPE + CONTEXT + ")L" + PARTITION + "StringOfferShortfall;",
                    THE_POSITION),
            row(PARTITION + "Partitions", "patternsOfAPiece",
                    "(" + TYPE + CONTEXT + ")Ljava/util/List;", THE_POSITION),
            row(PARTITION + "Partitions", "representativesHolding",
                    "(" + TYPE + CONTEXT + LIMITS + "Ljava/util/Set;L" + PARTITION
                            + "Partitions$RulesAround;)" + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "Partitions", "representativesOf",
                    "(" + TYPE + CONTEXT + CHOSEN + "Ljava/util/Set;)" + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "Partitions", "valueHolding",
                    "(" + TYPE + "Ljava/util/Map;" + CONTEXT + ")L" + PARTITION
                            + "FixtureTemplate;",
                    THE_POSITION),
            row(PARTITION + "Partitions", "writtenNumberAt",
                    "(" + TYPE + "Ljava/math/BigDecimal;" + CONTEXT + ")L" + PARTITION
                            + "FixtureTemplate;",
                    THE_POSITION),
            row(PARTITION + "RowSearch", "addHoldingOne",
                    "(" + TYPE + CONTEXT + "Ljava/util/List;)V", THE_POSITION),
            row(PARTITION + "RowSearch", "holdingAt",
                    "(" + TYPE + "Ljava/util/List;" + CONTEXT + "Ljava/util/Set;)L" + PARTITION
                            + "FixtureTemplate;",
                    THE_POSITION),
            row(PARTITION + "TermRealizations", "aLineToTheValue",
                    "(Lsouther/compiler/inputs/NumericTerm$TakenOver;" + TYPE + "L" + PARTITION
                            + "AskedAt;Lsouther/compiler/inputs/Quantities;"
                            + "Lsouther/compiler/inputs/SearchRegion;" + CONTEXT + ")"
                            + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "TermRealizations", "atThoseParts",
                    "(Ljava/util/Map;" + TYPE + "L" + CHECK + "Carrier;" + SOURCE + ")"
                            + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "TermRealizations", "holdingExactly",
                    "(" + TYPE + "Ljava/util/List;Lsouther/compiler/numeric/Place;L" + PARTITION
                            + "TermRealizations$ElementsHeldTo;" + CONTEXT + ")" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "TermRealizations", "namesOf",
                    "(" + TYPE + SOURCE + ")L" + PARTITION + "WornNames;", THE_POSITION),
            row(PARTITION + "TermRealizations", "oneValue",
                    "(L" + PARTITION + "FixtureTemplate;" + TYPE + SOURCE + ")" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "TermRealizations", "stringsHoldingThatManyOf",
                    "(Lsouther/compiler/semantics/CodePointClass;"
                            + "Lsouther/compiler/semantics/CaseMapping;" + TYPE
                            + "Lsouther/compiler/numeric/Place;" + CONTEXT + ")" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "TermRealizations", "stringsHoldingTheirNumbers",
                    "(Ljava/util/Map;" + TYPE + "Ljava/util/SequencedMap;"
                            + "Lsouther/compiler/inputs/SearchRegion;" + CONTEXT + ")"
                            + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "TermRealizations$MovedDates", "get", "()" + REALIZATION,
                    THE_POSITION),
            row(PARTITION + "ValuesCarryingANumber", "at",
                    "(L" + PARTITION + "ConstructionPlan$Slot;)" + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "ValuesOfAnElement", "bareOf",
                    "(Lsouther/compiler/check/TypeView;L" + INPUTS + "TermPath;" + ADMITTED + CONTEXT
                            + "ILjava/util/function/BiFunction;L" + PARTITION
                            + "ValuesOfAnElement$Walk;)L" + PARTITION + "InParts;",
                    THE_POSITION),
            row(PARTITION + "ValuesOfAnElement", "valuesOf",
                    "(" + TYPE + "L" + INPUTS + "TermPath;" + ADMITTED + CONTEXT
                            + "ILjava/util/function/BiFunction;L" + PARTITION
                            + "ValuesOfAnElement$Walk;)L" + PARTITION + "InParts;",
                    THE_POSITION),
            row(PARTITION + "Witnesses", "differing",
                    "(" + TYPE + "I" + HELD + CONTEXT + "Ljava/util/Set;)" + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "Witnesses", "holdingAt",
                    "(" + TYPE + "Ljava/util/Map;" + CONTEXT + ")" + PROPOSALS,
                    THE_POSITION),
            row(PARTITION + "Witnesses", "holdingMany",
                    "(" + TYPE + "Ljava/math/BigInteger;" + CONTEXT + ")L" + PARTITION
                            + "FixtureTemplate;",
                    THE_POSITION),
            row(PARTITION + "Witnesses", "placed",
                    "(" + TYPE + ADMITTED + CONTEXT + "Ljava/util/Set;L" + PARTITION
                            + "Partitions$RulesAround;)L" + PARTITION + "Witnesses$Placed;",
                    THE_POSITION),
            row(PARTITION + "Witnesses", "varied",
                    "(" + TYPE + CHOSEN + CONTEXT + ")Ljava/util/function/IntFunction;",
                    THE_POSITION),
            row(PARTITION + "Witnesses", "writtenAs",
                    "(Ljava/lang/Object;" + TYPE + CONTEXT + ")L" + PARTITION
                            + "FixtureTemplate;",
                    THE_POSITION));

    private static String row(String owner, String name, String descriptor, String way) {
        return AMethod.of(owner, name, descriptor) + " -> " + way;
    }

    @Test
    void everyMethodThatTakesEveryNameOffIsWrittenDown() {
        Set<String> found = walking();
        assertEquals(WALKING, List.copyOf(found),
                () -> "the methods that take every name off a value are not the ones written"
                        + " down.\n  found:\n    " + String.join("\n    ", found)
                        + "\nTake the terminal (NewtypeInners#terminal), the shape"
                        + " (TypeView#shapeOf) or the outermost name (TypeOps#outermost), or say"
                        + " here why this method reads every name.");
    }

    private static Set<String> walking() {
        Set<String> found = new TreeSet<>();
        for (ClassModel model : COMPILED.all()) {
            for (MethodModel method : model.methods()) {
                for (Instruction instruction : instructionsOf(method)) {
                    walkedBy(instruction).ifPresent(way -> found.add(
                            AMethod.of(model, method) + " -> " + way));
                }
            }
        }
        return found;
    }

    /** The way an instruction walks, if it names one: by calling it, or by handing it over. */
    private static Optional<String> walkedBy(Instruction instruction) {
        return switch (instruction) {
            case InvokeInstruction call -> aWayToWalk(call.owner().name().stringValue(),
                    call.name().stringValue());
            case InvokeDynamicInstruction handed -> {
                for (LoadableConstantEntry each : handed.invokedynamic().bootstrap().arguments()) {
                    if (each instanceof MethodHandleEntry handle) {
                        MemberRefEntry member = handle.reference();
                        Optional<String> way = aWayToWalk(member.owner().name().stringValue(),
                                member.name().stringValue());
                        if (way.isPresent()) {
                            yield way;
                        }
                    }
                }
                yield Optional.empty();
            }
            default -> Optional.empty();
        };
    }

    private static Optional<String> aWayToWalk(String owner, String name) {
        boolean theWalk = TYPE_OPS.equals(owner)
                && (name.equals("newtypeSpine") || name.equals("newtypeChain"));
        boolean aPositionReadWhole = (TYPE_VIEW.equals(owner) && name.equals("of"))
                || (RULE_READING_SOURCE.equals(owner) && name.equals("viewOf"));
        return theWalk ? Optional.of(owner + "#" + name)
                : aPositionReadWhole ? Optional.of(THE_POSITION) : Optional.empty();
    }

    private static List<Instruction> instructionsOf(MethodModel method) {
        Optional<CodeModel> code = method.code();
        return code.map(each -> each.elementList().stream()
                .filter(Instruction.class::isInstance)
                .map(Instruction.class::cast)
                .toList()).orElse(List.of());
    }
}
