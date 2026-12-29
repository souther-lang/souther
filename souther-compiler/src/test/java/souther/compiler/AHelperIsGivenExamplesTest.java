package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Primary;
import souther.compiler.diag.TypeComparison;
import souther.compiler.diag.msg.ExampleMessage;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.meta.ModulePath;
import souther.compiler.observe.HelperRowOutcome;
import souther.compiler.query.Compilation;
import souther.compiler.query.Output;
import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A row about a helper is the helper applied to what the row writes, and what it answers is held to
 * what the row states. It is evidence about no behavior and no part of what the module ships.
 */
class AHelperIsGivenExamplesTest {

    private static final SourceId MODEL = new SourceId("model.sou");
    private static final SourceId ATTACHED = new SourceId("rows.sou");

    private static final String INC = """
            module demo

            let inc (x: Int) = x + 1
            """;

    private static Compilation read(String... sources) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put(MODEL.value(), sources[0]);
        if (sources.length > 1) {
            byId.put(ATTACHED.value(), sources[1]);
        }
        return Compilation.ofDocuments(byId, Set.of(), ModulePath.EMPTY).writtenOn(TestDay.DATE);
    }

    private static List<HelperRowOutcome.Ended> endedIn(Compilation c, SourceId source) {
        return c.db().ask(new Output.Examples("demo", source)).value().helperRows().stream()
                .map(HelperRowOutcome::ended).toList();
    }

    private static List<Diagnostic> refused(List<String> codes, Compilation c) {
        return ACompiledModel.diagnosticsOf(ACompiledModel.refusedWith(codes, c));
    }

    @Test
    void aRowThatHoldsIsRunAndHeld() {
        Compilation c = ACompiledModel.compiles(read(INC + """

                example inc
                    | "tiny" : (0) -> 1
                    | (41) -> 42
                """));
        assertEquals(List.of(HelperRowOutcome.Ended.HELD, HelperRowOutcome.Ended.HELD), endedIn(c, MODEL));
        assertEquals(List.of(), c.db().ask(new Output.Examples("demo", MODEL)).value().rows());
    }

    @Test
    void aRowThatDoesNotHoldSaysWhatTheHelperAnswered() {
        Compilation c = read(INC + """

                example inc
                    | "tiny" : (0) -> 2
                """);
        Diagnostic said = refused(List.of("E1905"), c).getFirst();
        assertInstanceOf(ExampleMessage.TheRowDoesNotHold.class, said.said());
        assertEquals(new TypeComparison("1", "2"), said.diff());
        assertEquals(List.of(HelperRowOutcome.Ended.FAILED), endedIn(c, MODEL));
    }

    /** Each row settles for itself what the helper takes and answers with, the row's expectation
     *  read at what that row's application answers. */
    @Test
    void eachRowOfAHelperThatTakesAnythingHasItsOwnTypes() {
        ACompiledModel.compiles(read("""
                module demo

                let applied (f: (Int) -> Int, x: Int) = f(x)
                let kept (xs) = List.filter(x -> true, xs)
                let count (xs) = List.length(xs)

                example count
                    | "numbers" : ([1, 2]) -> 2
                    | "texts" : (["a"]) -> 1
                    | "nothing in it" : ([]) -> 0

                example applied
                    | "a block" : (n -> n + 1, 1) -> 2

                example kept
                    | "numbers" : ([1, 2]) -> [1, 2]
                    | "texts" : (["a"]) -> ["a"]
                """));
    }

    private static final String ANSWERS_NO_BEHAVIOR_GIVES = """
            module demo

            data Red
            data Blue
            data Colour = Red | Blue

            let pair (x: Int) = (x, [x + 1])
            let half (x: Int) = x / 2
            let small (n: Int): Option<Int> = if n > 5 then None else Some(n)
            let nest (n: Int): Option<Option<Int>> = Some(None)
            let each (n: Int): List<Option<Int>> = [Some(n), None]
            let painted (n: Int): Option<Colour> = Some(Red)
            """;

    /** A helper's answer crosses no boundary, so it may be what no behavior answers with, and it is
     *  compared as the language compares it. */
    @Test
    void anAnswerNoBehaviorGivesIsComparedAsTheValueItIs() {
        ACompiledModel.compiles(read(ANSWERS_NO_BEHAVIOR_GIVES + """

                example pair
                    | (1) -> (1, [2])
                example half
                    | (1) -> 2 / 4
                example small
                    | (3) -> Some(3)
                    | (9) -> None
                example nest
                    | (3) -> Some(None)
                example each
                    | (1) -> [Some(1), None]
                example painted
                    | (1) -> Some(Red)
                """));
    }

    @Test
    void anAnswerNoBehaviorGivesIsShownAsARowWritesIt() {
        Compilation c = read(ANSWERS_NO_BEHAVIOR_GIVES + """

                example pair
                    | (1) -> (1, [3])
                example half
                    | (1) -> 1 / 3
                example small
                    | (3) -> 3
                    | (4) -> None
                example nest
                    | (3) -> None
                example each
                    | (1) -> [1, 2]
                """);
        assertEquals(List.of(
                        new TypeComparison("(1, [ 2 ])", "(1, [ 3 ])"),
                        new TypeComparison("1/2", "1/3"),
                        new TypeComparison("Some(3)", "3"),
                        new TypeComparison("Some(4)", "None"),
                        new TypeComparison("Some(None)", "None"),
                        new TypeComparison("[ Some(1), None ]", "[ 1, 2 ]")),
                refused(List.of("E1905", "E1905", "E1905", "E1905", "E1905", "E1905"), c).stream()
                        .map(Diagnostic::diff).toList());
    }

    /** Two values holding nothing look alike, so a row stating one is held to what it would have
     *  held as well. A bare one is of the type it is written at. */
    @Test
    void aValueHoldingNothingIsOfTheTypeItIsWrittenAt() {
        Compilation c = read("""
                module demo

                let some (n: Int): Option<Int> = if n > 0 then Some(n) else None
                let ints (n: Int): List<Int> = if n > 0 then [n] else []
                let both (n: Int) = (n, some(n))

                let text (n: Int): Option<String> = None
                let texts (n: Int): List<String> = []

                example some
                    | (0) -> text(0)
                    | (0) -> None
                    | (0) -> some(0)
                example ints
                    | (0) -> texts(0)
                    | (0) -> []
                example both
                    | (0) -> (0, text(0))
                    | (0) -> (0, None)
                """);
        assertEquals(List.of(
                        new ExampleMessage.TheTwoAreOfDifferentTypes("$", "String?", "Int?"),
                        new ExampleMessage.TheTwoAreOfDifferentTypes("$", "List<String>",
                                "List<Int>"),
                        new ExampleMessage.TheTwoAreOfDifferentTypes("$[1]", "String?", "Int?")),
                refused(List.of("E1905", "E1905", "E1905"), c).stream()
                        .map(said -> said.notes().getFirst().said()).toList());
    }

    /** Two types of one name are what a row may part over, so a report naming both writes each with
     *  its module: in the values, in the types beside them, and in the cases a row could name. */
    @Test
    void twoTypesOfOneNameAreWrittenWithTheirModules() {
        List<Diagnostic> said = refused(List.of("E1905", "E1905", "E1904", "E1905"), read("""
                module demo exposing ( B, C, Amount, Red, Blue, Colour )

                import sales ( none, one )

                data Amount = Int
                data Red
                data Blue
                data Colour = Red | Blue

                let noAmounts (n: Int): List<Amount> = []
                let amounts (n: Int): Set<Amount> = Set.fromList([Amount(n)])
                behavior B : (n: Int) -> Amount
                behavior C : (n: Int) -> Colour

                example noAmounts
                    | (0) -> none(0)
                example amounts
                    | (0) -> Set.fromList([one(0)])
                example C
                    | (0) -> sales.Red
                example B
                    | (0) -> one(0)
                """, """
                module sales exposing ( Amount, Red, none, one )

                data Amount = Int
                data Red

                let none (n: Int): List<Amount> = []
                let one (n: Int): Amount = Amount(n)
                """));
        assertEquals(new ExampleMessage.TheTwoAreOfDifferentTypes("$", "List<sales.Amount>",
                "List<demo.Amount>"), said.get(0).notes().getFirst().said());
        assertEquals(new TypeComparison("Set.fromList([ demo.Amount(0) ])",
                "Set.fromList([ sales.Amount(0) ])"), said.get(1).diff());
        assertEquals(new ExampleMessage.TheResultCasesAre("demo.Red, Blue"),
                said.get(2).notes().getFirst().said());
        assertEquals(new ExampleMessage.NoAnswerIsWhatTheRowStates("sales.Amount", "demo.Amount"),
                said.get(3).notes().getFirst().said());
    }

    /** What an optional holds may be of a case, and the optional is not. */
    @Test
    void anOptionalIsNoCaseARowCanName() {
        refused(List.of("E1904"), read(ANSWERS_NO_BEHAVIOR_GIVES + """

                example painted
                    | (1) -> Red
                """));
    }

    /** Said at the row, whether or not the helper writes what its function takes: the helper is
     *  one a body may apply. */
    @Test
    void aHelperThatAnswersWithAFunctionIsRefusedAtTheRow() {
        for (String helper : List.of("let adder (x: Int) = y -> x + y",
                "let adder (x: Int): (Int) -> Int = y -> x + y")) {
            String model = """
                    module demo

                    %s
                    let use (z: Int): Int = adder(1)(z)

                    example adder
                        | (1) -> <?>
                    """.formatted(helper);
            Diagnostic said = refused(List.of("E1943"), read(model)).getFirst();
            assertEquals(7, WhereItSits.in(model, ((Primary.InSource) said.primary()).place()
                    .region()).start().line());
        }
    }

    @Test
    void anAnswerHoldingAFunctionIsRefusedAsAFunctionIs() {
        refused(List.of("E1943", "E1943"), read("""
                module demo

                let paired (x: Int): (Int, (Int) -> Int) = (x, y -> x + y)
                let listed (x: Int): List<(Int) -> Int> = [y -> x + y]

                example paired
                    | (1) -> <?>
                example listed
                    | (1) -> <?>
                """));
    }

    @Test
    void aRowWrongInTwoWaysIsToldOfBoth() {
        refused(List.of("E1903", "E1942"), read("""
                module demo

                data A
                behavior needed : (n: Int) -> A

                let inc (x: Int) = x + 1

                example inc
                    | (1, 2) with needed = A -> 2
                """));
    }

    /** What a row expects never settles what the application answers with. */
    @Test
    void anExpectationOfAnotherTypeIsADisagreementAndNotATypeError() {
        Compilation c = read(INC + """

                example inc
                    | (0) -> "1"
                    | (2) -> Some(3)
                """);
        refused(List.of("E1905", "E1905"), c);
    }

    @Test
    void anInputOfAnotherTypeIsRefusedAsAnArgumentIs() {
        refused(List.of("E1317"), read(INC + """

                example inc
                    | ("0") -> 1
                """));
    }

    @Test
    void aRowNamesACaseOfASumTheHelperAnswersWith() {
        String model = """
                module demo

                data Small = { n: Int }
                data Large = { n: Int }
                data Size = Small | Large
                data None_ = { n: Int }

                let sizeOf (n: Int): Size = if n > 10 then Large { n = n } else Small { n = n }

                example sizeOf
                    | (1) -> Small
                    | (11) -> Large { n = 11 }
                """;
        ACompiledModel.compiles(read(model));
        refused(List.of("E1905", "E1904"), read(model + """
                    | (2) -> Large
                    | (3) -> None_
                """));
    }

    @Test
    void aRowOfAnotherNumberOfInputsIsRefusedAndTheRowsBesideItRun() {
        Compilation c = read(INC + """

                example inc
                    | (0, 1) -> 1
                    | (0) -> 1
                """);
        assertEquals(new ExampleMessage.TheRowHandsOverAnotherNumberOfInputs("inc", "1", "2"),
                refused(List.of("E1903"), c).getFirst().said());
        assertEquals(List.of(HelperRowOutcome.Ended.FAILED, HelperRowOutcome.Ended.HELD), endedIn(c, MODEL));
    }

    /** A `with` stands in for what a behavior depends on, and a helper depends on nothing: neither
     *  its name nor its value is read, and the rows beside it run. */
    @Test
    void aWithOnARowOfAHelperIsRefused() {
        Compilation c = read(INC + """

                example inc
                    | (0) with missing = absent -> 1
                    | (0) -> 2
                """);
        assertEquals(new ExampleMessage.AHelpersRowSuppliesAStandIn("inc"),
                refused(List.of("E1942", "E1905"), c).getFirst().said());
        assertEquals(List.of(HelperRowOutcome.Ended.FAILED, HelperRowOutcome.Ended.FAILED),
                endedIn(c, MODEL));
    }

    /** What is wrong is the target, whatever a row of it writes in a `with`. */
    @Test
    void aWithDoesNotHideThatTheTargetCannotBeExampled() {
        refused(List.of("E1902", "E1901"), read("""
                module demo

                let three: Int = 3

                example three
                    | () with missing = 4 -> 3
                example nothing
                    | () with missing = 4 -> 3
                """));
    }

    /** A row that is not run is refused for that. What it writes stands at no position, so nothing is
     *  said of a type it could not be given, and the rows that are run say what they came to. */
    @Test
    void aRowThatIsNotRunIsToldWhyAndNotOfTheTypesInIt() {
        refused(List.of("E1902", "E1901", "E1903", "E1905"), read("""
                module demo exposing ( B )

                behavior B : (n: Int) -> Int
                let B (n) = n
                let three: Int = 3

                example three
                    | () -> unreachable "no"
                example nothing
                    | (unreachable "no") -> 1
                example B
                    | (1, unreachable "no") -> 1
                    | (1) -> 2
                """));
    }

    /** The same of a table that stands in for a behavior: the row of another number of inputs is what
     *  is wrong with it. */
    @Test
    void aRowOfATableOfAnotherNumberOfInputsIsToldThatAndNotOfTheTypesInIt() {
        List<Diagnostic> said = ACompiledModel.diagnosticsOf(read("""
                module demo exposing ( B )

                behavior D : (n: Int) -> Int
                behavior B : (n: Int) -> Int
                    depends on D
                let B (n, D) = D(n)

                fake D
                    | (1, unreachable "no") -> 1

                example B
                    | (1) -> 1
                """));
        assertInstanceOf(ExampleMessage.TheFakeCouldNotBeBuilt.class, said.getFirst().said());
    }

    @Test
    void aRowWhoseAnswerIsOwedIsRunAndHeldToNothing() {
        Compilation c = ACompiledModel.compiles(read(INC + """

                example inc
                    | (0) -> <?>
                """));
        assertEquals(List.of(HelperRowOutcome.Ended.STATES_NO_ANSWER), endedIn(c, MODEL));
    }

    /** A row that spends its budget is undecided, and the row after it is decided on its own. */
    @Test
    void aPartialHelperIsHeldToTheBudgetOfEachRow() {
        CompileException e = assertThrows(CompileException.class, () -> DoesNotComeBack.compile("""
                module demo

                partial let spin (n: Int): Int = if n < 0 then 0 else spin(n + 1)

                example spin
                    | (1) -> 0
                    | (-1) -> 0
                    | (-2) -> 1
                """));
        assertEquals(List.of("E1910", "E1905"),
                e.diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void aRowThatReachesAnUnreachablePointSaysSo() {
        refused(List.of("E1911"), read("""
                module demo

                let half (n: Int): Int = if n > 0 then n else unreachable "never below one"

                example half
                    | (0) -> 0
                """));
    }

    /** A value an input makes at run time and may not is told as the application stopping. */
    @Test
    void anInputThatCannotBeMadeStopsTheRow() {
        refused(List.of("E1905"), read("""
                module demo

                data Age = Int
                    invariant value >= 0

                let less (n: Int): Int = n - 1
                let years (a: Age): Int = a.value

                example years
                    | (Age(less(0))) -> 0
                """));
    }

    @Test
    void anAttachedFileWritesRowsOfTheModulesHelpersAndOfItsOwn() {
        Compilation c = ACompiledModel.compiles(read(INC, """
                examples for demo

                partial let down (n: Int): Int = if n <= 0 then 0 else down(n - 1)

                example inc
                    | (0) -> 1

                example down
                    | (3) -> 0
                """));
        assertEquals(List.of(HelperRowOutcome.Ended.HELD, HelperRowOutcome.Ended.HELD), endedIn(c, ATTACHED));
    }

    /** Neither a name an import brings in nor one nothing declares is this module's to example. */
    @Test
    void aHelperOfAnotherModuleIsNoTarget() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compileModules(
                List.of("""
                        module other exposing ( up )

                        let up (n: Int): Int = n + 1
                        """, """
                        module demo

                        import other ( up )

                        let twice (n: Int): Int = up(up(n))

                        example up
                            | (0) -> 1
                        """)));
        assertEquals(new ExampleMessage.NothingOfThatNameToExample("up"), e.diagnostic().said());
    }

    /** The rows reach a recursion another module declares and one the attached file does, and the
     *  classes carry neither, nor a record of having copied anything. */
    @Test
    void theClassesAreTheSameWithTheRowsAndWithout() {
        String other = """
                module other exposing ( down, up )

                partial let down (n: Int): Int = if n <= 0 then 0 else down(n - 1)
                let up (n: Int): Int = n + 1
                """;
        String model = """
                module demo exposing ( echo )

                import other ( down, up )

                let through (n: Int): Int = up(n)

                behavior echo : (n: Int) -> Int
                let echo (n) = n
                """;
        Map<String, ClassFileImage> without = Compiler.compileModules(List.of(other, model));
        Map<String, ClassFileImage> with =Compiler.compileModules(List.of(other, model + """

                example through
                    | (down(3)) -> up(0)
                """));
        Map<String, ClassFileImage> attached =Compiler.compileModules(List.of(other, model, """
                examples for demo

                partial let spin (n: Int): Int = if n <= 0 then 0 else spin(n - 1)

                example spin
                    | (3) -> 0

                example through
                    | (spin(3)) -> 1
                """));
        assertEquals(without, with);
        assertEquals(without, attached);
    }

    /** Rows written above a definition move the lines it is written on, which a class records, and
     *  nothing else a class holds. */
    @Test
    void rowsAboveADefinitionMoveItsLinesAndNothingElse() {
        String header = "module demo exposing ( echo )\n";
        String rows = """

                example through
                    | (0) -> 0
                """;
        String definitions = """

                let through (n: Int): Int = n

                behavior echo : (n: Int) -> Int
                let echo (n) = through(n)
                """;
        Map<String, ClassFileImage> below = Compiler.compile(header + definitions + rows);
        Map<String, ClassFileImage> above = Compiler.compile(header + rows + definitions);
        assertNotEquals(below, above);
        assertEquals(withoutLines(below), withoutLines(above));
    }

    private static Map<String, ClassFileImage> withoutLines(Map<String, ClassFileImage> classes) {
        ClassFile reader = ClassFile.of(ClassFile.LineNumbersOption.DROP_LINE_NUMBERS,
                ClassFile.ConstantPoolSharingOption.NEW_POOL);
        Map<String, ClassFileImage> out = new LinkedHashMap<>();
        classes.forEach((name, image) -> out.put(name, ClassFileImage.of(reader.transformClass(
                reader.parse(image.bytes()), ClassTransform.ACCEPT_ALL))));
        return out;
    }
}
