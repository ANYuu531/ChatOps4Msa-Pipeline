package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.Routing;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.json.JSONObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What happens to the second message of a thread — "那 contacts 呢？" after "frontend 會呼叫哪些
 * 服務？". The hold-out sets hold first messages only, so nothing measured this.
 *
 * The router and the question refiner read the follow-up alone; the planner is also shown the
 * previous question and its queries. Two things follow, and this test counts both:
 * <ul>
 *   <li>a route or a rewording made without the previous turn can be confident and wrong — the
 *       pipeline answers a question nobody asked, and the planner that could have known is never
 *       consulted;</li>
 *   <li>when the refiner says "none of these", the planner is still asked. Skipping that call would
 *       save about 0.7 s; the last column is what it would cost on these sentences.</li>
 * </ul>
 * Scored on the plan, not the answer: a follow-up is right when a query it runs is the expected
 * operator on the expected nodes.
 *
 * Run: mvn -q test -Dqa.followups=true -Dqa.archives=a.json,b.json -Dtest=FollowUpQuestionTest
 */
public class FollowUpQuestionTest {

    static final String RESOURCE = "/qa/follow-ups.tsv";

    record FollowUp(String project, String first, GraphQuery firstQuery, String question, GraphQuery expected, String kind) {
        /** What {@link ReportQaService#previousTurn} hands the planner after the first question. */
        String previous() {
            return "question: " + first + "\nqueries: " + List.of(firstQuery);
        }
    }

    static List<FollowUp> load() throws Exception {
        List<FollowUp> out = new ArrayList<>();
        for (String[] c : CalibrationSupport.readTsv(RESOURCE, "project")) {
            if (c.length < 8) throw new IllegalStateException("follow-up row needs 8 columns: " + String.join(" | ", c));
            out.add(new FollowUp(c[0].trim(), c[1].trim(), new GraphQuery(c[2].trim(), List.of(c[3].trim().split("\\|"))),
                    c[4].trim(), new GraphQuery(c[5].trim(), List.of(c[6].trim().split("\\|"))), c[7].trim()));
        }
        return out;
    }

    /** "right" when a query is the expected operator on the expected nodes, "empty" for no query, else "wrong". */
    static String verdict(List<GraphQuery> plan, GraphQuery expected) {
        if (plan.isEmpty()) return "empty";
        for (GraphQuery q : plan) {
            if (q.op.equals(expected.op) && new HashSet<>(q.args).equals(new HashSet<>(expected.args))) return "right";
        }
        return "wrong";
    }

    /** The refiner declined outright — the case in which skipping the planner was proposed. */
    static boolean saidNone(Routing r) {
        return r.refined != null && !r.refined.accepted && r.refined.reason != null && r.refined.reason.startsWith("model: none");
    }

    @Test
    void routeTheFollowUpsTheWayTheThreadWould() throws Exception {
        Assumptions.assumeTrue("true".equals(System.getProperty("qa.followups")), "pass -Dqa.followups=true: this one calls the chat API");
        String archivePaths = System.getProperty("qa.archives", "");
        Assumptions.assumeTrue(!archivePaths.isBlank(), "pass -Dqa.archives=<a.json>,<b.json>");
        Properties props = CalibrationSupport.applicationProperties();
        ChatCompletions chat = ChatCompletions.fromOrNull(props);
        Assumptions.assumeTrue(chat != null, "no openai.api.key in src/main/resources/application.properties");

        EmbeddingClient embeddings = CalibrationSupport.clientOrNull(props);
        EmbeddingCache cache = new EmbeddingCache(CalibrationSupport.CACHE_FILE, CalibrationSupport.embeddingModel(props),
                embeddings == null ? null : embeddings::embed);
        SemanticRouter router = new SemanticRouter(cache,
                Double.parseDouble(CalibrationSupport.setting(props, "dependency.qa.router.threshold", "0.51")),
                Double.parseDouble(CalibrationSupport.setting(props, "dependency.qa.router.margin", "0.10")),
                Double.parseDouble(CalibrationSupport.setting(props, "dependency.qa.router.high", "0.80")));
        assertTrue(router.ensureIndexed(), "could not index the examples");
        QuestionRefiner refiner = CalibrationSupport.refinerOrNull(props, router, cache, (system, user) -> {
            try {
                return chat.ask(system, user);
            } catch (Exception e) {
                System.out.println("[WARNING] refiner call failed: " + e.getMessage());
                return null;
            }
        });
        Assumptions.assumeTrue(refiner != null, "dependency.qa.question-refiner is off: nothing to measure");
        GraphQueryPlanner planner = new GraphQueryPlanner(null);     // only its prompt is used here
        List<FollowUp> all = load();

        // Pipelines, in the order of the summary table.
        String[] pipelines = {"planner, shown the previous turn", "planner, not shown it", "before the refiner",
                "refiner, judge not shown the previous question (until 2026-11-28)", "now", "now, skipping the planner after \"none of these\""};
        Map<String, int[]> tally = new LinkedHashMap<>();      // right, wrong, empty
        for (String p : pipelines) tally.put(p, new int[3]);
        int routedAlone = 0, routedAloneWrong = 0, rewordedBlind = 0, rewordedBlindWrong = 0, reworded = 0, rewordedWrong = 0, saidNone = 0, lostBySkipping = 0, n = 0;
        StringBuilder table = new StringBuilder("| project | first question | follow-up | expected | router alone | what the refiner did | planner with the previous turn | planner without | before the refiner | judge not shown the previous question | now | now, skipping |\n|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        StringBuilder csv = new StringBuilder(CalibrationSupport.csvRow("project", "kind", "first_question", "follow_up", "expected", "router_alone",
                "refiner", "refiner_judge_blind", "planner_with_previous", "planner_without", "before", "judge_blind", "now", "now_skipping",
                "verdict_planner_with_previous", "verdict_planner_without", "verdict_before", "verdict_judge_blind", "verdict_now", "verdict_now_skipping"));

        for (String archivePath : archivePaths.split(",")) {
            ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath.trim()))));
            DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
            for (FollowUp f : all) {
                if (!archive.repoName.toLowerCase(Locale.ROOT).contains(f.project().toLowerCase(Locale.ROOT))) continue;
                n++;
                String question = f.question();
                List<double[]> raw = cache.embed(List.of(question));
                double[] vector = raw == null ? null : raw.get(0);
                List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(question, graph);
                Routing before = CalibrationSupport.routeLikeProduction(router, null, question, vector, mentioned);
                Routing blind = CalibrationSupport.routeLikeProduction(router, refiner, question, vector, mentioned);
                Routing now = CalibrationSupport.routeLikeProduction(router, refiner, question, vector, mentioned, f.first());
                String hints = ReportQaService.plannerHints(archive, question, vector);
                List<GraphQuery> withPrevious = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, hints, f.previous()), question), graph);
                List<GraphQuery> without = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, hints, ""), question), graph);

                List<GraphQuery> planBefore = before.byRouter() ? before.decision.queries : withPrevious;
                List<GraphQuery> planBlind = blind.byRouter() ? blind.decision.queries : withPrevious;
                List<GraphQuery> planNow = now.byRouter() ? now.decision.queries : withPrevious;
                List<GraphQuery> planSkipping = saidNone(now) ? List.of() : planNow;
                List<List<GraphQuery>> plans = List.of(withPrevious, without, planBefore, planBlind, planNow, planSkipping);
                List<String> verdicts = new ArrayList<>();
                for (int i = 0; i < pipelines.length; i++) {
                    String v = verdict(plans.get(i), f.expected());
                    verdicts.add(v);
                    tally.get(pipelines[i])["right".equals(v) ? 0 : "wrong".equals(v) ? 1 : 2]++;
                }
                if (before.byRouter()) {
                    routedAlone++;
                    if (!"right".equals(verdicts.get(2))) routedAloneWrong++;
                }
                if (blind.rewritten()) {
                    rewordedBlind++;
                    if (!"right".equals(verdicts.get(3))) rewordedBlindWrong++;
                }
                if (now.rewritten()) {
                    reworded++;
                    if (!"right".equals(verdicts.get(4))) rewordedWrong++;
                }
                if (saidNone(now)) {
                    saidNone++;
                    if ("right".equals(verdicts.get(4))) lostBySkipping++;
                }
                String routerAlone = before.router == null ? "(no vector)" : before.router + (before.byRouter() ? "" : " (unsure)");
                table.append("| ").append(f.project()).append(" | ").append(f.first()).append(" | ").append(question).append(" | ").append(f.expected())
                        .append(" | ").append(routerAlone).append(" | ").append(now.describe());
                for (int i = 0; i < pipelines.length; i++) {
                    table.append(" | ").append("right".equals(verdicts.get(i)) ? "" : "**" + verdicts.get(i) + "** ").append(plans.get(i));
                }
                table.append(" |\n");
                csv.append(CalibrationSupport.csvRow(f.project(), f.kind(), f.first(), question, f.expected(), routerAlone, now.describe(), blind.describe(),
                        withPrevious, without, planBefore, planBlind, planNow, planSkipping,
                        verdicts.get(0), verdicts.get(1), verdicts.get(2), verdicts.get(3), verdicts.get(4), verdicts.get(5)));
            }
        }
        Assumptions.assumeTrue(n > 0, "no follow-ups for these archives");

        // The other side of showing the judge the previous question: a question that stands on its own,
        // typed second in a thread, must still be reworded. The hold-out sentences the refiner takes,
        // each asked after an unrelated first question of the same project.
        StringBuilder control = new StringBuilder();
        int taken = 0, acceptedAlone = 0, acceptedAfter = 0, lost = 0, gained = 0, otherIntent = 0;
        StringBuilder lostRows = new StringBuilder();
        for (String archivePath : archivePaths.split(",")) {
            ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath.trim()))));
            DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
            String earlier = all.stream().filter(f -> archive.repoName.toLowerCase(Locale.ROOT).contains(f.project().toLowerCase(Locale.ROOT)))
                    .map(FollowUp::first).findFirst().orElse("");
            if (earlier.isBlank()) continue;
            for (CalibrationSupport.HoldoutRow row : CalibrationSupport.loadHoldout()) {
                if (!archive.repoName.toLowerCase(Locale.ROOT).contains(row.project.toLowerCase(Locale.ROOT))) continue;
                List<double[]> raw = cache.embed(List.of(row.question));
                double[] vector = raw == null ? null : raw.get(0);
                List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(row.question, graph);
                Routing alone = CalibrationSupport.routeLikeProduction(router, refiner, row.question, vector, mentioned);
                if (alone.refined == null) continue;        // confident, or not the refiner's: the judge is never asked
                Routing after = CalibrationSupport.routeLikeProduction(router, refiner, row.question, vector, mentioned, earlier);
                taken++;
                if (alone.rewritten()) acceptedAlone++;
                if (after.rewritten()) acceptedAfter++;
                if (alone.rewritten() && !after.rewritten()) {
                    lost++;
                    lostRows.append("  - ").append(row.project).append(": \"").append(row.question).append("\" after \"").append(earlier)
                            .append("\" — alone: ").append(alone.describe()).append("; after: ").append(after.describe()).append('\n');
                }
                if (!alone.rewritten() && after.rewritten()) gained++;
                if (alone.rewritten() && after.rewritten() && !alone.decision.intent.equals(after.decision.intent)) otherIntent++;
            }
        }
        control.append("- control — ").append(taken).append(" hold-out sentences the refiner takes, which stand on their own, each asked after an unrelated first ")
                .append("question: rewording accepted on ").append(acceptedAlone).append(" alone and ").append(acceptedAfter)
                .append(" after it; accepted alone but **not** after it ").append(lost).append(", the reverse ").append(gained)
                .append(", accepted both times with another intent ").append(otherIntent)
                .append(". The rewording call is not cached, so a difference of one or two is also what two runs of the same prompt give.\n").append(lostRows);

        StringBuilder md = new StringBuilder("# Follow-up questions\n\n");
        md.append("- ").append(n).append(" follow-ups (`src/test/resources/qa/follow-ups.tsv`), each the second message after a first question whose query is given\n");
        md.append("- model: `").append(chat.model()).append("`; routing T/M/H ")
                .append(CalibrationSupport.setting(props, "dependency.qa.router.threshold", "0.51")).append('/')
                .append(CalibrationSupport.setting(props, "dependency.qa.router.margin", "0.10")).append('/')
                .append(CalibrationSupport.setting(props, "dependency.qa.router.high", "0.80"))
                .append("; ").append(CalibrationSupport.refinerSettings(props)).append('\n');
        md.append("- right = a query that was run is the expected operator on the expected nodes; scored on the plan, not on the answer\n\n");
        md.append("| pipeline | right | wrong query | no query |\n|---|---|---|---|\n");
        for (Map.Entry<String, int[]> e : tally.entrySet()) {
            md.append("| ").append(e.getKey()).append(" | ").append(e.getValue()[0]).append(" | ").append(e.getValue()[1]).append(" | ").append(e.getValue()[2]).append(" |\n");
        }
        md.append("\n- the router alone was confident on ").append(routedAlone).append(" follow-ups, and not right on **").append(routedAloneWrong)
                .append("** of them (it never sees the previous turn; the planner is not asked when it is confident)\n");
        md.append("- with the judge not shown the previous question, the rewording was accepted on ").append(rewordedBlind)
                .append(", and not right on **").append(rewordedBlindWrong).append("** of them\n");
        md.append("- now (the judge is shown it), the rewording was accepted on ").append(reworded).append(", and not right on **").append(rewordedWrong).append("** of them\n");
        md.append("- the refiner said \"none of these\" on ").append(saidNone).append("; the planner then got **").append(lostBySkipping)
                .append("** of those right — what skipping the planner after \"none of these\" would lose here\n");
        md.append(control);
        md.append("- chat calls: ").append(chat.calls()).append("\n\n## Every follow-up\n\nA cell without a mark is right.\n\n").append(table);

        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("follow-ups.md"), md.toString());
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("follow-ups.csv"), csv.toString());
        System.out.println(md);
    }

    // ---------- offline ----------

    /** Every row names operators that exist and nodes that are in the archive it will be asked against. */
    @Test
    void theFollowUpsAreAnswerableOnTheArchives() throws Exception {
        Map<String, String> archives = Map.of(
                "bank-of-anthos", "docs/experiments/archives/824657585331372043-1790044430313.json",
                "train-ticket", "docs/experiments/archives/824657585331372043-1788873374309.json");
        List<FollowUp> all = load();
        assertTrue(all.size() >= 16, "the set shrank");
        java.util.Set<String> seen = new HashSet<>();
        for (FollowUp f : all) {
            assertTrue(seen.add(f.project() + "|" + f.first() + "|" + f.question()), "duplicate: " + f.question());
            String path = archives.get(f.project());
            assertNotNull(path, "no archive for " + f.project());
            DependencyGraph graph = DependencyGraph.fromJson(ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(path)))).graphJson);
            java.util.Set<String> nodeIds = new HashSet<>();
            for (DependencyGraph.Node node : graph.getNodes()) nodeIds.add(node.id);
            for (GraphQuery q : List.of(f.firstQuery(), f.expected())) {
                assertTrue(GraphQuery.OPS.containsKey(q.op), "unknown operator " + q.op);
                for (String id : q.args) assertTrue(nodeIds.contains(id), id + " is not in the " + f.project() + " archive");
                assertFalse(q.isEdit());
            }
            // A follow-up that names its service is "new-node"; one that says 它 / it is "new-intent".
            boolean names = !GraphGrounding.mentionedNodes(f.question(), graph).isEmpty();
            assertEquals(names ? "new-node" : "new-intent", f.kind(), f.question());
            // The planner is told what the first question ran, in the form production stores it.
            assertTrue(f.previous().endsWith("queries: [" + f.firstQuery() + "]"), f.previous());
        }
    }

    @Test
    void aPlanIsRightWhenItRunsTheExpectedQuery() {
        GraphQuery expected = new GraphQuery("path", List.of("a", "b"));
        assertEquals("right", verdict(List.of(new GraphQuery("path", List.of("b", "a"))), expected), "a path is asked in either order");
        assertEquals("right", verdict(List.of(new GraphQuery("dependencies-of", List.of("a")), expected), expected));
        assertEquals("wrong", verdict(List.of(new GraphQuery("path", List.of("a", "c"))), expected));
        assertEquals("empty", verdict(List.of(), expected));
    }
}
