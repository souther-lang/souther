package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.diag.SourceLayouts;
import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.report.AdequacyReport;
import souther.compiler.report.AdequacyReport.AdequacyStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A condition about what a dependency answered is the decision table's, and the reading of the
 * input does not report it as a rule nobody read.
 *
 * <p>A row controls two things: what it writes at the input and what it stands a dependency in
 * with. The reading of the input draws lines on the first; the decision table names distinctions
 * over both. So a reading of the input that reads nothing of {@code known(name)} has met a subject
 * that is not its own, and saying it could not read it held a verdict open over a distinction the
 * table had named and seen both ways of.
 *
 * <p>Handed over, and not dropped: the condition is a column of the table, which owes rows for
 * each way through it ({@link ADecisionIsDrawnOnWhatARowControlsTest}).
 *
 * <p>And only what the table names. A call to a behavior nothing stands in, or an operation of the
 * language, is no subject a row controls. A condition over an operation is unread where it is
 * read; one over what a called behavior answers is that behavior's to state, and the table takes
 * neither up.
 */
class AConditionOnWhatADependencyAnsweredIsTheDecisionTablesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String WITHDRAW = """
            module probe.g2
            data Amount = Int
                invariant value >= 0
            data Req = { amount: Amount }
            behavior read : (n: Int) -> Amount | Missing
            behavior withdraw : (r: Req) -> Int
                depends on read
            let withdraw (r, read) =
                match read(1) with
                    | Missing -> 0
                    | Amount as current -> if CONDITION then HELD else DENIED
            example withdraw
                | "no account" : (Req { amount = Amount(3) }) with read = Missing -> 0
                | "enough" : (Req { amount = Amount(3) }) with read = Amount(5) -> 1
                | "exactly enough" : (Req { amount = Amount(5) }) with read = Amount(5) -> 1
                | "short" : (Req { amount = Amount(6) }) with read = Amount(5) -> 2
                | "zero asked" : (Req { amount = Amount(0) }) with read = Amount(0) -> 1
            example read
                | "one" : (1) -> Amount(5)
                | "none" : (2) -> Missing
            """;

    /** {@link #WITHDRAW} where it has enough when {@code condition} holds. */
    private static String withdrawingWhere(String condition) {
        return WITHDRAW.replace("CONDITION", condition).replace("HELD", "1")
                .replace("DENIED", "2");
    }

    /** A lookup of {@code KEY} and a comparison of what it selects, {@code CONDITION}. */
    private static final String LOOKED_UP = """
            module probe.f
            data Amount = Decimal
                invariant value >= 0.0m
            data Quota = Decimal
                invariant value > 0.0m
            data Forecast = { byPeriod: Map<String, Amount> }
            behavior quotaFor : (owner: Int, period: String) -> Quota
            behavior att : (owner: Int, forecast: Forecast, period: String) -> Int
                depends on quotaFor
            let att (owner, forecast, period, quotaFor) =
                match Map.get(KEY, forecast.byPeriod) with
                    | None -> 0
                    | Some got -> {
                        let quota = quotaFor(owner, period)
                        if CONDITION then 1 else 2
                    }
            """;

    private static final String GREET = """
            module probe.d
            behavior known : (name: String) -> Bool
            behavior greet : (name: String) -> Int
                depends on known
            let greet (name, known) = if CONDITION then 1 else 0
            example greet
                | "known" : ("a") with known = true -> HELD
                | "unknown" : ("b") with known = false -> DENIED
            """;

    /** A comparison of an answer with the input is no rule of the input's, and every row the
     *  table asks for is written. */
    @Test
    void aComparisonOfAnAnswerWithTheInputIsTheTables() {
        AdequacyReport report = measured(withdrawingWhere("current.value >= r.amount.value"));

        assertEquals(Set.of(), notReadAt(report));
        assertEquals(AdequacyStatus.SATISFIED, report.adequacy(),
                () -> "what keeps it open: " + report.whatKeepsTheVerdictOpen());
    }

    /**
     * The same comparison is the table's however it is spelled: through the order an operation of
     * the language answers, from either side, and denied. What the table takes up is what the
     * comparison states, which the spellings share.
     */
    @Test
    void aComparisonOfAnAnswerIsTheTablesHoweverItIsSpelled() {
        for (String spelled : new String[] {
                "Int.compare(current.value, r.amount.value) >= 0",
                "0 <= Int.compare(current.value, r.amount.value)",
                "Int.compare(r.amount.value, current.value) <= 0",
                "Bool.not(Int.compare(current.value, r.amount.value) < 0)"}) {
            AdequacyReport report = measured(withdrawingWhere(spelled));

            assertEquals(Set.of(), notReadAt(report), spelled);
            assertEquals(AdequacyStatus.SATISFIED, report.adequacy(),
                    () -> spelled + ": " + report.whatKeepsTheVerdictOpen());
        }
    }

    /**
     * And through the value a lookup selects: the comparison states the entry under the key as well
     * as the answer, and is the table's with both.
     */
    @Test
    void aComparisonOfAnAnswerWithTheEntryALookupSelectsIsTheTables() {
        for (String spelled : new String[] {"got.value >= quota.value",
                "Decimal.compare(got.value, quota.value) >= 0"}) {
            AdequacyReport report = measured(LOOKED_UP.replace("KEY", "period")
                    .replace("CONDITION", spelled));

            assertEquals(Set.of(), notReadAt(report), spelled);
        }
    }

    /**
     * Read to the end or not taken up: where the key a lookup is asked for is no value this reads,
     * which entry the comparison is about is a part nothing read, and the comparison is unread at
     * the entries of the map however much of it names an answer.
     */
    @Test
    void aComparisonOfAnAnswerWithAPartNothingReadIsUnread() {
        AdequacyReport report = measured(LOOKED_UP.replace("KEY", "String.lowercase(period)")
                .replace("CONDITION", "got.value >= quota.value"));

        Set<String> unread = notReadAt(report);
        assertTrue(unread.contains("forecast.byPeriod[*]"), unread::toString);
    }

    /** A truth of an answer is the table's however it is spelled, and through a name. */
    @Test
    void aTruthOfAnAnswerIsTheTables() {
        for (String spelled : new String[] {"known(name)", "known(name) == false",
                "Bool.not(known(name))", "Bool.not(known(name)) == true",
                "{ let k = known(name)\n    k }"}) {
            boolean denied = spelled.contains("false") || spelled.contains("not");
            AdequacyReport report = measured(GREET.replace("CONDITION", spelled)
                    .replace("HELD", denied ? "0" : "1").replace("DENIED", denied ? "1" : "0"));

            assertEquals(Set.of(), notReadAt(report), spelled);
            assertEquals(AdequacyStatus.SATISFIED, report.adequacy(),
                    () -> spelled + ": " + report.whatKeepsTheVerdictOpen());
        }
    }

    /**
     * And a dependency asked about what another one answered, through the name an arm gave it:
     * the question is the table's whatever it was asked about.
     */
    @Test
    void anAnswerAskedAboutAnotherAnswerIsTheTables() {
        AdequacyReport report = measured("""
                module probe.v
                data User = { hash: String }
                data Credentials = { name: String, password: String }
                behavior findUser : (name: String) -> User | NoUser
                behavior verifyPassword : (password: String, hash: String) -> Bool
                behavior login : (c: Credentials) -> Int
                    depends on findUser, verifyPassword
                let login (c, findUser, verifyPassword) =
                    match findUser(c.name) with
                        | NoUser -> 0
                        | User as found ->
                            if verifyPassword(c.password, found.hash) then 1 else 2
                example login
                    | "none" : (Credentials { name = "x", password = "p" })
                        with findUser = NoUser, verifyPassword = false -> 0
                    | "ok" : (Credentials { name = "x", password = "p" })
                        with findUser = User { hash = "h" }, verifyPassword = true -> 1
                    | "bad" : (Credentials { name = "x", password = "p" })
                        with findUser = User { hash = "h" }, verifyPassword = false -> 2
                """);

        assertEquals(Set.of(), notReadAt(report));
    }

    /** Taken part by part: beside an answer, an operation of the language is unread where it was. */
    @Test
    void anOperationBesideAnAnswerIsStillUnread() {
        AdequacyReport report = measured("""
                module probe.d
                behavior known : (name: String) -> Bool
                behavior greet : (name: String, xs: List<Int>) -> Int
                    depends on known
                let greet (name, xs, known) =
                    if known(name) && List.allDistinctBy(k -> Int.abs(k), xs) then 1 else 0
                example greet
                    | "both" : ("a", [1]) with known = true -> 1
                    | "unknown" : ("b", [1]) with known = false -> 0
                    | "repeated" : ("a", [2, 2]) with known = true -> 0
                """);

        assertEquals(Set.of("xs", "xs[*]"), notReadAt(report),
                "the containment is unread at the list, and the answer is filed nowhere");
    }

    /**
     * A behavior nothing stands in is not a dependency, and its answer is no subject a row
     * controls: the table does not take the fork on it up. The rule that decides the fork is
     * written in the behavior called, which states it in its own account, so the fork states no
     * rule of its own and leaves nothing unread at the position the call was handed.
     */
    @Test
    void aForkOnTheAnswerOfACallNoRowStandsInIsTheCalledBehaviorsToState() {
        AdequacyReport report = measured("""
                module probe.d
                behavior known : (flag: Bool) -> Bool
                let known (flag) = flag
                behavior greet : (flag: Bool) -> Int
                let greet (flag) = if known(flag) then 1 else 0
                example known
                    | "set" : (true) -> true
                    | "clear" : (false) -> false
                example greet
                    | "known" : (true) -> 1
                    | "unknown" : (false) -> 0
                """);

        assertEquals(Set.of(), notReadAt(report));
        assertEquals(AdequacyReport.AdequacyStatus.SATISFIED, report.adequacy());
    }

    /**
     * The name an arm gives a value the body built is not read through to that value.
     *
     * <p>What was built is every case it could be, and read without the arm {@code b.k} would be
     * the choice between them — a rule about {@code flag} the body never wrote. What the name is
     * read through to is an answer, which holds nothing a reader could look inside.
     */
    @Test
    void aNameForABuiltValueIsNotReadThroughToIt() {
        AdequacyReport report = measured("""
                module probe.c
                data A = { n: Int }
                data B = { k: Int }
                data S = A | B
                behavior use : (flag: Bool) -> Int
                let use (flag) =
                    match (if flag then A { n = 1 } else B { k = 2 }) with
                        | A as a -> if a.n > 0 then 1 else 2
                        | B as b -> if b.k > 0 then 3 else 4
                example use
                    | "a" : (true) -> 1
                    | "b" : (false) -> 3
                """);

        assertEquals(Set.of(), notReadAt(report));
    }

    private static AdequacyReport measured(String source) {
        Compilation compilation = ACompiledModel.measured(source, Adequacy.Asked.fullReport());
        return AdequacyReport.of(compilation);
    }

    /** The positions the report says a rule went unread about, over every behavior. */
    private static Set<String> notReadAt(AdequacyReport report) {
        JsonNode root = JSON.readTree(report.json(SourceRendering.namedByIdentity(
                SourceLayouts.NONE)));
        Set<String> out = new LinkedHashSet<>();
        for (JsonNode module : root.path("modules")) {
            for (JsonNode behavior : module.path("behaviors")) {
                for (JsonNode unread : behavior.path("partition").path("notRead")) {
                    out.add(unread.path("position").asString());
                }
            }
        }
        return out;
    }
}
