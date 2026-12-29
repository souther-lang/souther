package souther.compiler.partition;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import souther.compiler.ACompiledModel;
import souther.compiler.diag.SourceLayouts;
import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.report.AdequacyReport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code List.contains(v, xs)} says some element of {@code xs} is {@code v}, which is what
 * {@code List.any(own -> own == v, xs)} says: the two are one comparison of each element with
 * {@code v}, and what the partition says of the one it says of the other, whatever {@code v} is
 * and whichever of an element or a key of a container the law names.
 *
 * <p>What is held is what the report says: the places divided and how, what is left unanswered,
 * what is not read and why, and whether the divisions are whole. So a comparison that cannot be
 * read is said unread at the places it compares, as it is where it is written, and is never an
 * application that divides no place.
 */
class AMembershipIsReadAsTheComparisonOfEachElementTest {

    /** What a body here may name, and the type of each. */
    private static final Map<String, String> TYPES = new LinkedHashMap<>();

    static {
        TYPES.put("email", "String");
        TYPES.put("emails", "List<String>");
        TYPES.put("sset", "Set<String>");
        TYPES.put("n", "Int");
        TYPES.put("ns", "List<Int>");
        TYPES.put("ds", "Set<Int>");
        TYPES.put("mp", "Map<String, Int>");
        TYPES.put("ks", "List<String>");
        TYPES.put("rec", "Rec");
        TYPES.put("rs", "List<Rec>");
        TYPES.put("e", "E");
        TYPES.put("es", "List<E>");
        TYPES.put("d", "Date");
        TYPES.put("dates", "List<Date>");
        TYPES.put("ms", "List<Int>");
    }

    /** A behavior answering {@code body}, which takes what the body names and nothing else. */
    private static String modelOf(String body) {
        Set<String> written = new HashSet<>(Arrays.asList(body.split("[^A-Za-z]+")));
        List<String> named = TYPES.keySet().stream().filter(written::contains).toList();
        return """
                module m

                data E = String invariant String.length(value) <= 254
                data Rec = { tags: List<String>, label: String }

                behavior f : (%s) -> Bool
                let f (%s) =
                    %s
                """.formatted(named.stream().map(each -> each + ": " + TYPES.get(each))
                        .collect(Collectors.joining(", ")), String.join(", ", named), body);
    }

    private static final Map<String, String> REPORTS = new ConcurrentHashMap<>();

    /** What the report of {@code body} says of the partition, with what is not an answer — the
     *  rules' names and their order — left out.
     *
     *  <p>Made once for each body: it is a function of the body alone, and one body is the
     *  reference of several cases and the subject of an assertion beside them. */
    private static String reportOf(String body) {
        return REPORTS.computeIfAbsent(body,
                AMembershipIsReadAsTheComparisonOfEachElementTest::reportMadeOf);
    }

    private static String reportMadeOf(String body) {
        Compilation model = Compilation.ofSource(modelOf(body), "Main");
        model.measure(Adequacy.Asked.NOTHING);
        ACompiledModel.compiles(model);
        JsonNode report = new ObjectMapper().readTree(AdequacyReport.of(model)
                .json(SourceRendering.namedByIdentity(SourceLayouts.NONE)));
        JsonNode partition = report.path("modules").get(0).path("behaviors").get(0)
                .path("partition");
        List<String> axes = new ArrayList<>();
        for (JsonNode axis : partition.path("axes")) {
            axes.add(axis.path("path").asString() + "=" + axis.path("read").path("extent")
                    .asString() + axis.path("classes"));
        }
        List<String> unanswered = new ArrayList<>();
        for (JsonNode each : partition.path("unanswered")) {
            unanswered.add(each.path("at").asString() + ":" + each.path("question").asString()
                    + ":" + each.path("stopped").findValuesAsString("reason"));
        }
        List<String> notRead = new ArrayList<>();
        for (JsonNode each : partition.path("notRead")) {
            notRead.add(each.path("position").asString() + ":" + each.path("reason").asString());
        }
        List<String> notDerivable = new ArrayList<>();
        partition.path("notDerivable").forEach(each -> notDerivable.add(each.asString()));
        for (List<String> each : List.of(axes, unanswered, notRead, notDerivable)) {
            Collections.sort(each);
        }
        return partition.path("axesMeasure").path("status").asString() + " axes " + axes
                + " unanswered " + unanswered + " notRead " + notRead + " notDerivable "
                + notDerivable;
    }

    private static void sameAs(String membership, String comparison) {
        assertEquals(reportOf(comparison), reportOf(membership),
                membership + " beside " + comparison);
    }

    @Test
    void aValueAtAPlaceAndAConvertedOneAreReadAsTheComparisonOfEachElementWithIt() {
        for (String value : List.of("email", "String.lowercase(email)", "\"lit\"",
                "rec.label")) {
            sameAs("List.contains(" + value + ", emails)",
                    "List.any(own -> own == " + value + ", emails)");
        }
    }

    @Test
    void aSetAndAKeyAreReadAsTheListIs() {
        for (String value : List.of("email", "String.lowercase(email)",
                "String.append(email, \"x\")")) {
            sameAs("Set.contains(" + value + ", sset)",
                    "List.any(own -> own == " + value + ", Set.toList(sset))");
            sameAs("Map.containsKey(" + value + ", mp)",
                    "List.any(own -> own == " + value + ", Map.keys(mp))");
        }
    }

    @Test
    void aNumberAndADateAreReadAsTheComparisonOfEachElementWithIt() {
        for (String value : List.of("n", "n + 1", "Int.floorMod(n, 7)", "List.length(ns)")) {
            sameAs("List.contains(" + value + ", ns)",
                    "List.any(own -> own == " + value + ", ns)");
        }
        sameAs("Set.contains(n, ds)", "List.any(own -> own == n, Set.toList(ds))");
        sameAs("List.contains(Date.addDays(1, d), dates)",
                "List.any(own -> own == Date.addDays(1, d), dates)");
        sameAs("List.contains(d, dates)", "List.any(own -> own == d, dates)");
    }

    /**
     * A value no reading of the comparison can take apart leaves the comparison unread, and the
     * places it compares are told so: the elements of the container, and the places the value
     * is made of.
     */
    @Test
    void aComparisonNoReadingTookToTheEndIsSaidUnreadAtThePlacesItComparesAndNeverComplete() {
        for (String container : List.of("emails", "rec.tags")) {
            String report = reportOf("List.contains(String.append(email, \"x\"), " + container
                    + ")");
            assertTrue(report.contains(container + "[*]:unsupported_syntax"), report);
            assertTrue(report.contains("email:rule_about_a_derived_value"), report);
            assertFalse(report.startsWith("complete"), report);
            sameAs("List.contains(String.append(email, \"x\"), " + container + ")",
                    "List.any(own -> own == String.append(email, \"x\"), " + container + ")");
        }
        sameAs("Set.contains(String.append(email, \"x\"), sset)",
                "List.any(own -> own == String.append(email, \"x\"), Set.toList(sset))");
    }

    /**
     * Some element of a list meeting a statement about another element of the same list is read
     * as the comparison of the two is, and said unread: two elements of one container are not
     * two places.
     */
    @Test
    void anElementHeldAgainstAnotherOfTheSameListIsSaidUnreadWhereTheComparisonIs() {
        String report = reportOf("List.any(k -> List.contains(k + 1, ns), ns)");
        assertTrue(report.contains("ns[*]:rule_relating_two_elements_of_one_container"), report);
        assertFalse(report.startsWith("complete"), report);
        sameAs("List.any(k -> List.contains(k + 1, ns), ns)",
                "List.any(k -> List.any(own -> own == k + 1, ns), ns)");
        sameAs("List.any(k -> List.contains(String.lowercase(k), emails), ks)",
                "List.any(k -> List.any(own -> own == String.lowercase(k), emails), ks)");
    }

    @Test
    void theOtherPolarityAndTheQuantifiersAroundAreReadAsTheComparisonsAre() {
        for (String value : List.of("email", "String.lowercase(email)", "\"lit\"")) {
            sameAs("Bool.not(List.contains(" + value + ", emails))",
                    "List.all(own -> own /= " + value + ", emails)");
        }
        sameAs("Bool.not(List.contains(n, ns))", "List.all(own -> own /= n, ns)");
        sameAs("List.contains(email, emails) && List.contains(rec.label, emails)",
                "List.any(own -> own == email, emails) && List.any(own -> own == rec.label, emails)");
        sameAs("List.any(r -> List.contains(r.label, emails), rs)",
                "List.any(r -> List.any(own -> own == r.label, emails), rs)");
        sameAs("n > 0 && List.contains(n, ns)", "n > 0 && List.any(own -> own == n, ns)");
        sameAs("List.contains(e, es)", "List.any(own -> own == e, es)");
    }

    /**
     * The element a law names is one element of one container at one call: two memberships of one
     * value in two lists name two elements, each divided at its own list, and two of one list at
     * two calls are two as well.
     */
    @Test
    void eachMembershipNamesTheElementOfItsOwnContainerAtItsOwnCall() {
        String both = reportOf("List.contains(email, emails) && List.contains(email, ks)");
        assertTrue(both.contains("emails[*]:"), both);
        assertTrue(both.contains("ks[*]:"), both);
        sameAs("List.contains(email, emails) && List.contains(email, ks)",
                "List.any(own -> own == email, emails) && List.any(own -> own == email, ks)");
        sameAs("List.contains(email, emails) && List.contains(String.lowercase(email), emails)",
                "List.any(own -> own == email, emails)"
                        + " && List.any(own -> own == String.lowercase(email), emails)");
        sameAs("Bool.not(List.contains(email, emails)) && List.contains(email, ks)",
                "List.all(own -> own /= email, emails) && List.any(own -> own == email, ks)");
        sameAs("List.contains(email, emails) && List.contains(n, ns)"
                        + " && Set.contains(email, sset)",
                "List.any(own -> own == email, emails) && List.any(own -> own == n, ns)"
                        + " && List.any(own -> own == email, Set.toList(sset))");
    }

    /**
     * A value a {@code find} over the container answers, where the predicate reads the container
     * again, is compared with each element as any other value is.
     */
    @Test
    void aValueAFindOverTheSameContainerAnswersIsReadAsTheComparisonOfEachElementWithIt() {
        String found = "ns |> List.find(x -> Bool.not(Set.contains(x, ds)))"
                + " |> Option.withDefault(n)";
        sameAs("Set.contains(" + found + ", ds)",
                "List.any(own -> own == (" + found + "), Set.toList(ds))");
        String foundInIt = "ns |> List.find(x -> Set.contains(x, ds)) |> Option.withDefault(n)";
        sameAs("Set.contains(" + foundInIt + ", ds)",
                "List.any(own -> own == (" + foundInIt + "), Set.toList(ds))");
        String inAList = "ns |> List.find(x -> Bool.not(List.contains(x, ns)))"
                + " |> Option.withDefault(n)";
        sameAs("List.contains(" + inAList + ", ns)",
                "List.any(own -> own == (" + inAList + "), ns)");
        String byAnother = "ns |> List.find(x -> Set.contains(x, ds)) |> Option.withDefault(n)";
        sameAs("List.contains(" + byAnother + ", ns)",
                "List.any(own -> own == (" + byAnother + "), ns)");
    }

    /**
     * The candidates and the container held against are two lists, and the predicate of the
     * {@code find} reads the second.
     */
    @Test
    void aValueAFindOverAnotherListAnswersIsReadAsTheComparisonOfEachElementWithIt() {
        String found = "ns |> List.find(x -> Bool.not(List.contains(x, ms)))"
                + " |> Option.withDefault(n)";
        sameAs("List.contains(" + found + ", ms)",
                "List.any(own -> own == (" + found + "), ms)");
        sameAs("Bool.not(List.contains(" + found + ", ms))",
                "List.all(own -> own /= (" + found + "), ms)");
        String foundDate = "dates |> List.find(x -> Bool.not(List.contains(x, dates)))"
                + " |> Option.withDefault(d)";
        sameAs("List.contains(" + foundDate + ", dates)",
                "List.any(own -> own == (" + foundDate + "), dates)");
        String foundKey = "ks |> List.find(x -> Bool.not(Map.containsKey(x, mp)))"
                + " |> Option.withDefault(email)";
        sameAs("Map.containsKey(" + foundKey + ", mp)",
                "List.any(own -> own == (" + foundKey + "), Map.keys(mp))");
    }

    /** What an application inside a closure is read under is the names of the application, so a
     *  membership of a value found over the same container, written inside one, is read as the
     *  comparison written in the same place is. */
    @Test
    void aMembershipOfAFoundValueInsideAClosureIsReadAsTheComparisonWrittenThereIs() {
        String found = "ns |> List.find(x -> Bool.not(List.contains(x, ms)))"
                + " |> Option.withDefault(k)";
        sameAs("List.any(k -> List.contains(" + found + ", ms), ns)",
                "List.any(k -> List.any(own -> own == (" + found + "), ms), ns)");
    }

    /** What an element is compared with is told of the places that stand in the comparison, so a
     *  comparison of the elements is never reported as dividing no place. */
    @Test
    void aMembershipTestOfAConvertedValueDividesTheElements() {
        String report = reportOf("List.contains(String.lowercase(email), emails)");
        assertTrue(report.contains("emails[*]=complete[\"emails[*]: x can be "
                + "String.lowercase(email)\",\"emails[*]: x is never String.lowercase(email)\"]"),
                report);
    }
}
