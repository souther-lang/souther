package souther.compiler.calls;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.query.Calls;
import souther.compiler.query.Compilation;
import souther.compiler.types.Type;

/**
 * What a body calls is spelled with every call it makes, in the order a run makes them, under the
 * choices the body writes — and with nothing a run does not evaluate on the way to its answer taken
 * for one.
 *
 * <p>One behavior for each way a call can stand in a body, each small enough that the structure it
 * should come to is read off the source. What is asserted is the whole structure of each, written
 * out, so a call dropped, doubled or moved past another is a different string.
 */
class TheCallsOfABodyAreSpelledInTheOrderARunMakesThemTest {

    private static final String MODEL = """
            module probe.shapes

            data Item = { id: Int }
            data Stock = { value: Int }
            data Positive = { value: Int }
                invariant value > 0
            data Missing
            data Done
            data Skipped
            data Sum = { value: Int }

            behavior lookUp : (item: Item) -> Stock | Missing
            behavior check : (item: Item) -> Bool
            behavior audit : (item: Item) -> Bool

            behavior stockOf : (item: Item) -> Int
                depends on lookUp
            let stockOf (item, lookUp) =
                match lookUp(item) with
                    | Missing -> 0
                    | Stock as s -> s.value

            behavior viaImplemented : (item: Item) -> Done | Skipped
                depends on stockOf
            let viaImplemented (item, stockOf) =
                if stockOf(item) > 0 then Done else Skipped

            behavior both : (item: Item) -> Done | Skipped
                depends on check, audit
            let both (item, check, audit) =
                if check(item) && audit(item) then Done else Skipped

            behavior either : (item: Item) -> Done | Skipped
                depends on check, audit
            let either (item, check, audit) =
                if check(item) || audit(item) then Done else Skipped

            behavior twice : (item: Item) -> Done
                depends on check
            let twice (item, check) = {
                let first = check(item)
                let second = check(item)
                Done
            }

            behavior overAList : (items: List<Item>) -> Sum
                depends on stockOf
            let overAList (items, stockOf) =
                Sum { value = List.fold((acc, item) -> acc + stockOf(item), 0, items) }

            behavior pureOverAList : (items: List<Item>) -> Sum
            let pureOverAList (items) =
                Sum { value = List.fold((acc, item) -> acc + item.id, 0, items) }

            let ask (item: Item, asker: (Item) -> Bool) : Sum =
                if asker(item) then Sum { value = 1 } else Sum { value = 0 }

            behavior viaHelper : (item: Item) -> Sum
                depends on check
            let viaHelper (item, check) = ask(item, i -> check(i))

            partial let countDown (n: Int) : Int = if n <= 0 then 0 else countDown(n - 1)

            behavior recursive : (item: Item) -> Sum
            let recursive (item) = Sum { value = countDown(item.id) }

            let limit = 3

            behavior readsAValue : (item: Item) -> Sum
            let readsAValue (item) = Sum { value = item.id + limit }

            let pick (flag, item) = if flag then item else Item { id = 0 }

            behavior inArgument : (item: Item) -> Stock | Missing
                depends on check, lookUp
            let inArgument (item, check, lookUp) =
                lookUp(pick(check(item), item))

            behavior attempted : (item: Item) -> Done | Skipped
                depends on check, audit
            let attempted (item, check, audit) =
                if Positive { value = item.id } as positive
                    then (if check(item) then Done else Skipped)
                    else (if audit(item) then Done else Skipped)

            behavior appliesAName : (item: Item) -> Done | Skipped
                depends on check
            let appliesAName (item, check) = {
                let asked = i -> check(i)
                if asked(item) then Done else Skipped
            }

            behavior appliesOneOfTwo : (item: Item) -> Done | Skipped
                depends on check, audit
            let appliesOneOfTwo (item, check, audit) = {
                let asked = if item.id > 0 then (i -> check(i)) else (i -> audit(i))
                if asked(item) then Done else Skipped
            }

            behavior inAnArm : (item: Item) -> Done | Skipped
                depends on lookUp, check
            let inAnArm (item, lookUp, check) =
                match lookUp(item) with
                    | Missing -> Skipped
                    | Stock -> if check(item) then Done else Skipped

            partial let firstOf (n: Int, askers: List<(Item) -> Bool>, item: Item) : Bool =
                if n <= 0 then
                    match List.get(0, askers) with
                        | Some asker -> asker(item)
                        | None -> false
                else firstOf(n - 1, askers, item)

            behavior heldInAList : (item: Item) -> Done | Skipped
                depends on check
            let heldInAList (item, check) = {
                let askers: List<(Item) -> Bool> = [i -> check(i)]
                if firstOf(item.id, askers, item) then Done else Skipped
            }

            behavior pureHeldInAList : (item: Item) -> Done | Skipped
            let pureHeldInAList (item) = {
                let askers: List<(Item) -> Bool> = [i -> i.id > 0]
                if firstOf(item.id, askers, item) then Done else Skipped
            }

            partial let leftOf (n: Int, askers: ((Item) -> Bool, Int), item: Item) : Bool =
                if n <= 0 then {
                    let (asker, floor) = askers
                    asker(item)
                } else leftOf(n - 1, askers, item)

            behavior heldInATuple : (item: Item) -> Done | Skipped
                depends on check
            let heldInATuple (item, check) = {
                let askers: ((Item) -> Bool, Int) = (i -> check(i), 0)
                if leftOf(item.id, askers, item) then Done else Skipped
            }

            behavior pureHeldInATuple : (item: Item) -> Done | Skipped
            let pureHeldInATuple (item) = {
                let askers: ((Item) -> Bool, Int) = (i -> i.id > 0, 0)
                if leftOf(item.id, askers, item) then Done else Skipped
            }

            partial let made (n: Int, maker: (Int) -> (Item) -> Bool, item: Item) : Bool =
                if n <= 0 then maker(n)(item) else made(n - 1, maker, item)

            behavior madeByAFunction : (item: Item) -> Done | Skipped
                depends on check
            let madeByAFunction (item, check) =
                if made(item.id, k -> i -> check(i), item) then Done else Skipped

            behavior pureMadeByAFunction : (item: Item) -> Done | Skipped
            let pureMadeByAFunction (item) =
                if made(item.id, k -> i -> i.id > k, item) then Done else Skipped
            """;

    private static Map<String, CallStructure> read;

    @BeforeAll
    static void compiled() {
        read = ACompiledModel.checks(Compilation.ofSource(MODEL, "Main")).db()
                .ask(new Calls.Structures("probe.shapes")).value();
    }

    @Test
    void aBodyThatCallsNothingAnswersAndThatIsAll() {
        assertEquals("=Sum", said("pureOverAList"));
    }

    @Test
    void aBehaviorWithNoLetHasNoStructure() {
        assertFalse(read.containsKey("lookUp"), () -> "what was read: " + read.keySet());
    }

    @Test
    void whatIsMatchedOnIsCalledBeforeAnyArm() {
        assertEquals("lookUp; (=? | =?)", said("stockOf"));
    }

    @Test
    void aCallInsideAnArmIsMadeOnlyDownThatArm() {
        assertEquals("lookUp; (=Skipped | check; (=Done | =Skipped))", said("inAnArm"));
    }

    @Test
    void aBehaviorTheModelImplementsIsACallAndIsNotOpened() {
        assertEquals("stockOf; (=Done | =Skipped)", said("viaImplemented"));
        CallStructure.InOrder whole = (CallStructure.InOrder) read.get("viaImplemented");
        CallStructure.Called called = (CallStructure.Called) whole.of().getFirst();
        assertEquals(BehaviorImplementation.IMPLEMENTED, called.how());
    }

    @Test
    void aBehaviorLeftToBeSuppliedIsSaidToBe() {
        CallStructure.InOrder whole = (CallStructure.InOrder) read.get("stockOf");
        CallStructure.Called called = (CallStructure.Called) whole.of().getFirst();
        assertEquals(BehaviorImplementation.INJECTION_TARGET, called.how());
    }

    @Test
    void theRightOfAnOperatorThatStopsEarlyIsCalledOnlyWhereTheLeftLeavesItTo() {
        assertEquals("check; (audit | -); (=Done | =Skipped)", said("both"));
        assertEquals("check; (audit | -); (=Done | =Skipped)", said("either"));
        assertEquals(List.of(true, false), heldOnTheArmsOfTheFirstChoice("both"));
        assertEquals(List.of(false, true), heldOnTheArmsOfTheFirstChoice("either"));
    }

    @Test
    void aCallBoundToANameIsMadeWhereItIsBoundAndTwoCallsOfOneBehaviorAreTwo() {
        assertEquals("check; check; =Done", said("twice"));
    }

    @Test
    void aCallInAnArgumentIsMadeBeforeTheCallItIsAnArgumentOf() {
        assertEquals("check; lookUp; =?", said("inArgument"));
    }

    @Test
    void aFunctionThatCallsHandedToAnOperationIsNotPlaced() {
        assertEquals("?functionHandedOver; =Sum", said("overAList"));
    }

    @Test
    void aFunctionBoundToANameStandsWhereItIsApplied() {
        assertEquals("check; (=Done | =Skipped)", said("appliesAName"));
    }

    @Test
    void aFunctionChosenBetweenTwoAndAppliedIsNotPlaced() {
        assertEquals("?functionApplied; (=Done | =Skipped)", said("appliesOneOfTwo"));
    }

    @Test
    void aHelperStandsAsItsBodyWithTheFunctionItWasHandedInPlace() {
        assertEquals("check; (=Sum | =Sum)", said("viaHelper"));
    }

    @Test
    void aHelperThatRecursAndAValueOfTheModuleCallNothing() {
        assertEquals("=Sum", said("recursive"));
        assertEquals("=Sum", said("readsAValue"));
    }

    @Test
    void anAttemptIsAChoiceBetweenTheValueBuiltAndEachDeparture() {
        assertEquals("(check; (=Done | =Skipped) | audit; (=Done | =Skipped))",
                said("attempted"));
    }

    @Test
    void aFunctionThatCallsHeldInWhatIsHandedOverIsNotPlaced() {
        assertEquals("?functionHandedOver; (=Done | =Skipped)", said("heldInAList"));
        assertEquals("?functionHandedOver; (=Done | =Skipped)", said("heldInATuple"));
    }

    @Test
    void aFunctionAnsweringAFunctionThatCallsIsNotPlaced() {
        assertEquals("?functionHandedOver; (=Done | =Skipped)", said("madeByAFunction"));
    }

    @Test
    void aFunctionAnsweringAFunctionThatCallsNothingLeavesNothingUnread() {
        assertEquals("(=Done | =Skipped)", said("pureMadeByAFunction"));
    }

    @Test
    void whatHoldsAFunctionIsNotGoneBackToForWhatItWasBuiltOf() {
        assertEquals("?functionHandedOver; (=Done | =Skipped)", said("pureHeldInAList"));
        assertEquals("?functionHandedOver; (=Done | =Skipped)", said("pureHeldInATuple"));
    }

    @Test
    void aFunctionMayBeReachedThroughWhatHoldsOneAtAnyDepth() {
        Type function = new Type.FnOf(List.of(Type.INT), Type.BOOL);
        assertTrue(CallsOfABody.reachesAFunction(function));
        assertTrue(CallsOfABody.reachesAFunction(new Type.ListOf(function)));
        assertTrue(CallsOfABody.reachesAFunction(new Type.OptionOf(new Type.ListOf(function))));
        assertTrue(CallsOfABody.reachesAFunction(new Type.MapOf(Type.STRING, function)));
        assertTrue(CallsOfABody.reachesAFunction(new Type.TupleOf(List.of(Type.INT, function))));
        assertTrue(CallsOfABody.reachesAFunction(new Type.Var("a", false)));
        assertFalse(CallsOfABody.reachesAFunction(new Type.ListOf(Type.INT)));
        assertFalse(CallsOfABody.reachesAFunction(new Type.TupleOf(List.of(Type.INT, Type.BOOL))));
    }

    private static List<Boolean> heldOnTheArmsOfTheFirstChoice(String behavior) {
        CallStructure.InOrder whole = (CallStructure.InOrder) read.get(behavior);
        CallStructure.OneOf first = (CallStructure.OneOf) whole.of().get(1);
        return first.arms().stream()
                .map(arm -> ((CallStructure.Taken.ACondition) arm.when()).held()).toList();
    }

    private static String said(String behavior) {
        return said(read.get(behavior));
    }

    /** A structure written out: calls by name, {@code =} an answer, {@code ?} what was not read. */
    private static String said(CallStructure structure) {
        return switch (structure) {
            case CallStructure.InOrder(List<CallStructure> of) -> of.isEmpty() ? "-"
                    : of.stream().map(each -> said(each)).collect(Collectors.joining("; "));
            case CallStructure.OneOf one -> one.arms().stream().map(arm -> said(arm.then()))
                    .collect(Collectors.joining(" | ", "(", ")"));
            case CallStructure.Called called -> called.behavior().name();
            case CallStructure.Answered answered ->
                    "=" + answered.as().map(type -> type.name()).orElse("?");
            case CallStructure.NotRead notRead -> "?" + notRead.why().word();
        };
    }
}
