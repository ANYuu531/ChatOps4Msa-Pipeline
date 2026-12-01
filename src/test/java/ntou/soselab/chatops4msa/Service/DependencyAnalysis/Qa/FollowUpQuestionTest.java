package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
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

        /** What {@link ReportArchive#lastPlan} holds after the first question. */
        String lastPlan() {
            return List.of(firstQuery).toString();
        }

        boolean scoped() {
            return "scoped".equals(kind);
        }

        /**
         * Every query a right plan runs. A scoped follow-up ("那有連到叢集外面的嗎？" after "frontend 會呼叫哪些服務？")
         * needs the whole-system list <em>and</em> the first question's query: the first alone is the
         * whole system, which is not what was asked — until 2026-11-30 it was counted right, which made
         * the "router confident alone" rows for this kind right by construction.
         */
        List<GraphQuery> expectedAll() {
            return scoped() ? List.of(expected, firstQuery) : List.of(expected);
        }
    }

    static List<FollowUp> load() throws Exception {
        List<FollowUp> out = new ArrayList<>();
        for (String[] c : CalibrationSupport.readTsv(RESOURCE, "project")) {
            if (c.length < 8) throw new IllegalStateException("follow-up row needs 8 columns: " + String.join(" | ", c));
            out.add(new FollowUp(c[0].trim(), c[1].trim(), new GraphQuery(c[2].trim(), List.of(c[3].trim().split("\\|"))),
                    c[4].trim(), new GraphQuery(c[5].trim(), "-".equals(c[6].trim()) ? List.of() : List.of(c[6].trim().split("\\|"))), c[7].trim()));
        }
        return out;
    }

    /** "right" when a query is the expected operator on the expected nodes, "empty" for no query, else "wrong". */
    static String verdict(List<GraphQuery> plan, GraphQuery expected) {
        return verdict(plan, List.of(expected));
    }

    /**
     * "right" when every expected query was run (operator and node set), "empty" for no query,
     * "global only" when a scoped follow-up got its whole-system list but not the first question's
     * query it was meant to be read against, else "wrong".
     */
    static String verdict(List<GraphQuery> plan, List<GraphQuery> expected) {
        if (plan.isEmpty()) return "empty";
        int found = 0;
        for (GraphQuery e : expected) {
            for (GraphQuery q : plan) {
                if (q.op.equals(e.op) && new HashSet<>(q.args).equals(new HashSet<>(e.args))) {
                    found++;
                    break;
                }
            }
        }
        if (found == expected.size()) return "right";
        if (expected.size() == 2 && found == 1) {
            GraphQuery whole = expected.get(0);
            for (GraphQuery q : plan) if (q.op.equals(whole.op) && q.args.isEmpty()) return "global only";
        }
        return "wrong";
    }

    /** The refiner declined outright — the case in which skipping the planner was proposed. */
    static boolean saidNone(QuestionRouting r) {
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
        String qaPrompt = Files.readString(Path.of("src/main/resources/prompts/report_qa.txt"));
        int topK = Integer.parseInt(CalibrationSupport.setting(props, "dependency.qa.top-k", "16"));
        List<FollowUp> all = load();

        // Pipelines, in the order of the summary table.
        String[] pipelines = {"planner, shown the previous turn", "planner, not shown it", "before the refiner",
                "refiner applied to the follow-up (until 2026-11-29)", "now", "refiner applied, skipping the planner after \"none of these\""};
        Map<String, int[]> tally = new LinkedHashMap<>();      // right, wrong, empty, global only
        for (String p : pipelines) tally.put(p, new int[4]);
        int extras = 0;
        Map<String, int[]> byKind = new LinkedHashMap<>();     // per kind: follow-ups, router confident alone, right now, whole-system only now
        StringBuilder scopedReplies = new StringBuilder();     // the scoped follow-ups' replies under `now`, to be read
        int routedAlone = 0, routedAloneWrong = 0, rewordedBlind = 0, rewordedBlindWrong = 0, reworded = 0, rewordedWrong = 0, saidNone = 0, lostBySkipping = 0, n = 0;
        StringBuilder table = new StringBuilder("| project | first question | follow-up | expected | router alone | what the refiner does when applied | planner with the previous turn | planner without | before the refiner | refiner applied to the follow-up | now | refiner applied, skipping |\n|---|---|---|---|---|---|---|---|---|---|---|---|\n");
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
                QuestionRouting before = CalibrationSupport.routeLikeProduction(router, null, question, vector, mentioned);
                QuestionRouting blind = CalibrationSupport.routeLikeProduction(router, refiner, question, vector, mentioned);
                QuestionRouting now = CalibrationSupport.routeLikeProduction(router, refiner, question, vector, mentioned, f.first(), f.lastPlan(), graph);
                String hints = ReportQaService.plannerHints(archive, question, vector);
                List<GraphQuery> withPrevious = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, hints, f.previous()), question), graph);
                List<GraphQuery> without = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, hints, ""), question), graph);

                List<GraphQuery> planBefore = before.byRouter() ? before.decision.queries : withPrevious;
                List<GraphQuery> planBlind = blind.byRouter() ? blind.decision.queries : withPrevious;
                List<GraphQuery> planNow = now.byRouter() ? now.decision.queries : now.withScope(withPrevious, f.lastPlan(), graph);
                List<GraphQuery> carriedNow = now.byRouter() ? now.carried : planNow.subList(withPrevious.size(), planNow.size());
                List<GraphQuery> planSkipping = saidNone(blind) ? List.of() : planBlind;
                List<List<GraphQuery>> plans = List.of(withPrevious, without, planBefore, planBlind, planNow, planSkipping);
                List<String> verdicts = new ArrayList<>();
                for (int i = 0; i < pipelines.length; i++) {
                    String v = verdict(plans.get(i), f.expectedAll());
                    verdicts.add(v);
                    tally.get(pipelines[i])["right".equals(v) ? 0 : "wrong".equals(v) ? 1 : "empty".equals(v) ? 2 : 3]++;
                }
                if ("right".equals(verdicts.get(4)) && planNow.size() > f.expectedAll().size()) extras++;
                int[] k = byKind.computeIfAbsent(f.kind(), x -> new int[4]);
                k[0]++;
                if (before.byRouter()) k[1]++;
                if ("right".equals(verdicts.get(4))) k[2]++;
                if ("global only".equals(verdicts.get(4))) k[3]++;
                if (f.scoped()) {
                    // The plan can be right and the reply still list the whole system: read it.
                    // As the bot assembles it: the scope rule after the prompt's rules, the scope block first under GRAPH FACTS.
                    String reply = chat.ask(qaPrompt + ReportQaService.scopeRule(f.first(), carriedNow) + "\n\n# CONTEXT\n\n"
                            + RefinerAnswerRegressionTest.contextOf(archive, graph, question, vector, topK, planNow, f.first(), carriedNow), question);
                    scopedReplies.append("### ").append(f.project()).append(": \"").append(f.first()).append("\" → \"").append(question).append("\"\n\n")
                            .append("- plan now: `").append(planNow).append("` (").append(verdicts.get(4)).append(")\n")
                            .append("- the first question's answer, by the engine: `").append(GraphQueryEngine.execute(graph, f.firstQuery()).replace("\n", " ").trim()).append("`\n")
                            .append("- the scope block, by code: `").append(GraphQueryEngine.scopeBlock(graph, planNow, carriedNow, f.first()).replace("\n", " ").trim()).append("`\n\n")
                            .append(reply.strip().replaceAll("(?m)^", "> ")).append("\n\n");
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
                if (saidNone(blind)) {
                    saidNone++;
                    if ("right".equals(verdicts.get(0))) lostBySkipping++;
                }
                String routerAlone = before.router == null ? "(no vector)" : before.router + (before.byRouter() ? "" : " (unsure)");
                table.append("| ").append(f.project()).append(" | ").append(f.first()).append(" | ").append(question).append(" | ").append(f.expected())
                        .append(" | ").append(routerAlone).append(" | ").append(blind.describe());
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

        // The price of keeping the refiner off after the first question: a question that stands on its own,
        // typed second, is the planner's when the router is unsure — and the planner is then shown a previous
        // turn that has nothing to do with it. The hold-out sentences the router is unsure of, three ways.
        StringBuilder standalone = new StringBuilder();
        int unsure = 0, refersBack = 0;
        int[] first = new int[3], firstBefore = new int[3], second = new int[3], secondPlanner = new int[3];     // correct, wrong, empty
        StringBuilder worse = new StringBuilder();
        for (String archivePath : archivePaths.split(",")) {
            ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath.trim()))));
            DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
            FollowUp earlier = all.stream().filter(f -> archive.repoName.toLowerCase(Locale.ROOT).contains(f.project().toLowerCase(Locale.ROOT)))
                    .findFirst().orElse(null);
            if (earlier == null) continue;
            for (CalibrationSupport.HoldoutRow row : CalibrationSupport.loadHoldout()) {
                if (!archive.repoName.toLowerCase(Locale.ROOT).contains(row.project.toLowerCase(Locale.ROOT))) continue;
                List<double[]> raw = cache.embed(List.of(row.question));
                double[] vector = raw == null ? null : raw.get(0);
                List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(row.question, graph);
                QuestionRouting alone = CalibrationSupport.routeLikeProduction(router, null, row.question, vector, mentioned);
                if (alone.byRouter()) continue;         // confident: the same route whichever message of the thread it is
                unsure++;
                QuestionRouting asFirst = CalibrationSupport.routeLikeProduction(router, refiner, row.question, vector, mentioned);
                String hints = ReportQaService.plannerHints(archive, row.question, vector);
                List<GraphQuery> plannerAlone = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, hints, ""), row.question), graph);
                List<GraphQuery> plannerAfter = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, hints, earlier.previous()), row.question), graph);
                // Asked second, as the thread would take it: the refiner unless the words refer back, else the planner shown the previous turn.
                QuestionRouting asSecond = CalibrationSupport.routeLikeProduction(router, refiner, row.question, vector, mentioned, earlier.first(), earlier.lastPlan(), graph);
                List<GraphQuery> planSecond = asSecond.byRouter() ? asSecond.decision.queries : asSecond.withScope(plannerAfter, earlier.lastPlan(), graph);
                if (asSecond.followUp) refersBack++;
                String vFirst = RefinerAnswerRegressionTest.planVerdict(asFirst.byRouter() ? asFirst.decision.queries : plannerAlone, row.expected);
                String vFirstBefore = RefinerAnswerRegressionTest.planVerdict(plannerAlone, row.expected);
                String vSecond = RefinerAnswerRegressionTest.planVerdict(planSecond, row.expected);
                String vSecondPlanner = RefinerAnswerRegressionTest.planVerdict(plannerAfter, row.expected);
                secondPlanner["correct".equals(vSecondPlanner) ? 0 : "wrong".equals(vSecondPlanner) ? 1 : 2]++;
                first["correct".equals(vFirst) ? 0 : "wrong".equals(vFirst) ? 1 : 2]++;
                firstBefore["correct".equals(vFirstBefore) ? 0 : "wrong".equals(vFirstBefore) ? 1 : 2]++;
                second["correct".equals(vSecond) ? 0 : "wrong".equals(vSecond) ? 1 : 2]++;
                if ("correct".equals(vFirst) && !"correct".equals(vSecond)) {
                    worse.append("  - ").append(row.project).append(": \"").append(row.question).append("\" (expected ")
                            .append(String.join(" / ", row.expected)).append(") — as the first question ").append(asFirst.describe())
                            .append("; as the second, after \"").append(earlier.first()).append("\", ").append(asSecond.describe()).append(", ran ").append(planSecond).append('\n');
                }
            }
        }
        standalone.append("\n## A question that stands on its own, asked second\n\n").append(unsure)
                .append(" hold-out sentences the router is unsure of (the others take the same route wherever they are asked). ")
                .append("Asked second, each follows one unrelated first question of its project. \"Correct\" = a query in an expected intent; ")
                .append("for a sentence whose expected answer is \"none\", an empty plan.\n\n")
                .append("| asked as | who plans | correct | wrong intent | empty plan |\n|---|---|---|---|---|\n")
                .append("| the first question, before the refiner | planner | ").append(firstBefore[0]).append(" | ").append(firstBefore[1]).append(" | ").append(firstBefore[2]).append(" |\n")
                .append("| the first question, now | refiner, else planner | ").append(first[0]).append(" | ").append(first[1]).append(" | ").append(first[2]).append(" |\n")
                .append("| the second question, until 2026-11-30 | planner, shown the unrelated previous turn | ").append(secondPlanner[0]).append(" | ").append(secondPlanner[1]).append(" | ").append(secondPlanner[2]).append(" |\n")
                .append("| the second question, now | refiner unless the words refer back, else that planner | ").append(second[0]).append(" | ").append(second[1]).append(" | ").append(second[2]).append(" |\n\n")
                .append("Of the ").append(unsure).append(", ").append(refersBack).append(" refer back by their words (那些, them, …) and go to the planner when asked second.\n\n")
                .append("Correct as the first question but not as the second:\n").append(worse.length() == 0 ? "  - none\n" : worse).append('\n');

        StringBuilder md = new StringBuilder("# Follow-up questions\n\n");
        md.append("- ").append(n).append(" follow-ups (`src/test/resources/qa/follow-ups.tsv`), each the second message after a first question whose query is given\n");
        md.append("- model: `").append(chat.model()).append("`; routing T/M/H ")
                .append(CalibrationSupport.setting(props, "dependency.qa.router.threshold", "0.51")).append('/')
                .append(CalibrationSupport.setting(props, "dependency.qa.router.margin", "0.10")).append('/')
                .append(CalibrationSupport.setting(props, "dependency.qa.router.high", "0.80"))
                .append("; ").append(CalibrationSupport.refinerSettings(props)).append('\n');
        md.append("- right = every expected query was run (operator and nodes); scored on the plan, not on the answer. ")
                .append("A scoped follow-up expects the whole-system list **and** the first question's query; \"whole system only\" = it got the list alone, ")
                .append("which is what the router does when it is confident and the planner is not asked (counted right until 2026-11-30)\n\n");
        md.append("| pipeline | right | wrong query | no query | whole system only |\n|---|---|---|---|---|\n");
        for (Map.Entry<String, int[]> e : tally.entrySet()) {
            md.append("| ").append(e.getKey()).append(" | ").append(e.getValue()[0]).append(" | ").append(e.getValue()[1]).append(" | ").append(e.getValue()[2])
                    .append(" | ").append(e.getValue()[3]).append(" |\n");
        }
        md.append("\n- the router alone was confident on ").append(routedAlone).append(" follow-ups, and not right on **").append(routedAloneWrong)
                .append("** of them (it never sees the previous turn; the planner is not asked when it is confident)\n");
        md.append("- applied to the follow-up, the refiner's rewording was accepted on ").append(rewordedBlind)
                .append(", and not right on **").append(rewordedBlindWrong).append("** of them\n");
        md.append("- now (the refiner is not asked once the thread holds a question), a rewording was accepted on ").append(reworded).append(", and not right on **").append(rewordedWrong).append("** of them\n");
        md.append("- the refiner said \"none of these\" on ").append(saidNone).append("; the planner then got **").append(lostBySkipping)
                .append("** of those right — what skipping the planner after \"none of these\" would lose here\n");
        md.append("- of the plans counted right for `now`, ").append(extras).append(" ran a second query beside the expected one\n");
        for (Map.Entry<String, int[]> e : byKind.entrySet()) {
            md.append("- ").append(e.getKey()).append(": ").append(e.getValue()[0]).append(" follow-ups, router confident alone on ")
                    .append(e.getValue()[1]).append(", right now ").append(e.getValue()[2]);
            if ("scoped".equals(e.getKey())) md.append(", whole system only now ").append(e.getValue()[3]);
            md.append('\n');
        }
        md.append(standalone);
        md.append("- chat calls: ").append(chat.calls()).append('\n');
        if (scopedReplies.length() > 0) {
            md.append("\n## Scoped follow-ups: the reply under `now`\n\nA right plan runs both queries; whether the reply then answers about the first question's ")
                    .append("services, or still lists the whole system, is for a reader to judge.\n\n").append(scopedReplies);
        }
        md.append("\n## Every follow-up\n\nA cell without a mark is right.\n\n").append(table);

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
        assertTrue(all.size() >= 20, "the set shrank");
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
            if (!"scoped".equals(f.kind())) assertEquals(names ? "new-node" : "new-intent", f.kind(), f.question());
            else assertTrue(!names && f.expected().args.isEmpty(), f.question());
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
        // A scoped follow-up: the whole-system list alone is "global only", both queries are right.
        GraphQuery whole = new GraphQuery("externals", List.of()), first = new GraphQuery("dependencies-of", List.of("frontend"));
        assertEquals("global only", verdict(List.of(whole), List.of(whole, first)));
        assertEquals("right", verdict(List.of(whole, first), List.of(whole, first)));
        assertEquals("wrong", verdict(List.of(first), List.of(whole, first)), "the first question's query alone does not answer the follow-up");
        assertEquals("wrong", verdict(List.of(new GraphQuery("async", List.of())), List.of(whole, first)));
    }

    /** The thread's second message: a whole-system plan on a follow-up that refers back also runs the previous question's node query. */
    @Test
    void aWholeSystemPlanOnAFollowUpCarriesThePreviousQuery() {
        DependencyGraph g = new DependencyGraph("ns");
        for (String s : List.of("frontend", "userservice")) g.addNode(s, DependencyGraph.KIND_SERVICE);
        List<GraphQuery> externals = List.of(new GraphQuery("externals", List.of()));
        assertEquals("[dependencies-of(frontend)]", QuestionRouting.scopeOf(externals, "[dependencies-of(frontend)]", g).toString());
        // Not carried: a previous whole-system list, a picture, an edit, a node no longer on the graph, no previous plan, an empty plan, a node plan.
        assertTrue(QuestionRouting.scopeOf(externals, "[uncovered(), unobserved-edges()]", g).isEmpty());
        assertTrue(QuestionRouting.scopeOf(externals, "[subgraph(frontend, userservice)]", g).isEmpty());
        assertTrue(QuestionRouting.scopeOf(externals, "[add-edge(frontend, userservice)]", g).isEmpty());
        assertTrue(QuestionRouting.scopeOf(externals, "[dependencies-of(contacts)]", g).isEmpty());
        assertTrue(QuestionRouting.scopeOf(externals, "", g).isEmpty());
        assertTrue(QuestionRouting.scopeOf(externals, "[dependencies-of(frontend)]", null).isEmpty());
        assertTrue(QuestionRouting.scopeOf(List.of(), "[dependencies-of(frontend)]", g).isEmpty());
        assertTrue(QuestionRouting.scopeOf(List.of(new GraphQuery("dependents-of", List.of("userservice"))), "[dependencies-of(frontend)]", g).isEmpty());
        // The same rule on the planner's plan, through the routing: only on a follow-up that refers back.
        SemanticRouter.Decision unsure = new SemanticRouter.Decision("externals", 0.55, "async", 0.50, false, List.of(), false);
        QuestionRouting followUp = new QuestionRouting(unsure, unsure, null, false, true, List.of());
        assertEquals("[externals(), dependencies-of(frontend)]", followUp.withScope(externals, "[dependencies-of(frontend)]", g).toString());
        QuestionRouting first = new QuestionRouting(unsure, unsure, null, false, false, List.of());
        assertEquals("[externals()]", first.withScope(externals, "[dependencies-of(frontend)]", g).toString());
        // The stored form parses back, in either spelling of a list.
        assertEquals("[dependencies-of(frontend), externals()]", GraphQuery.parseStored("[dependencies-of(frontend), externals()]", g).toString());
        assertTrue(GraphQuery.parseStored("nothing here", g).isEmpty());
    }

    /** The intersection a scoped follow-up asks for is computed by code and written first, so the model only reads it. */
    @Test
    void theScopeBlockIntersectsTheWholeSystemListWithThePreviousAnswer() {
        DependencyGraph g = new DependencyGraph("ns");
        for (String s : List.of("frontend", "ledgerwriter", "balancereader", "userservice", "contacts")) g.addNode(s, DependencyGraph.KIND_SERVICE);
        g.addNode("ledger-db", DependencyGraph.KIND_DB);
        g.addNode("accounts-db", DependencyGraph.KIND_DB);
        g.addNode("github.com", DependencyGraph.KIND_EXTERNAL);
        for (String t : List.of("ledgerwriter", "balancereader", "userservice", "contacts")) g.addEdge("frontend", t, "sync-http", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "a");
        g.addEdge("ledgerwriter", "ledger-db", "db", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "a");
        g.addEdge("balancereader", "ledger-db", "db", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "a");
        g.addEdge("userservice", "accounts-db", "db", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "a");
        g.addEdge("contacts", "github.com", "sync-http", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "a");
        GraphQuery dbUsers = new GraphQuery("db-users", List.of());
        GraphQuery externals = new GraphQuery("externals", List.of());
        GraphQuery async = new GraphQuery("async", List.of());
        GraphQuery callees = new GraphQuery("dependencies-of", List.of("frontend"));
        GraphQuery callers = new GraphQuery("dependents-of", List.of("ledgerwriter"));

        // "frontend 會呼叫哪些服務？" → "那有用到資料庫的嗎？": the scope is frontend's four callees, not frontend.
        String block = GraphQueryEngine.scopeBlock(g, List.of(dbUsers, callees), List.of(callees), "frontend 會呼叫哪些服務？");
        assertTrue(block.startsWith("### Scope of this follow-up (computed by code)\n"), block);
        assertTrue(block.contains("4 node(s)") && block.contains("ledgerwriter, balancereader, userservice, contacts."), block);
        assertTrue(block.contains("db-users() lists 3 entries:"), block);
        assertTrue(block.contains("ledgerwriter -> ledger-db") && block.contains("balancereader -> ledger-db") && block.contains("userservice -> accounts-db"), block);
        assertTrue(block.contains("The rest of the system adds nothing"), block);
        // "Which services call ledgerwriter?" → "and which ones talk to a database?": the scope is frontend alone, and it does not.
        block = GraphQueryEngine.scopeBlock(g, List.of(dbUsers, callers), List.of(callers), "Which services call ledgerwriter?");
        assertTrue(block.contains("1 node(s)") && block.contains("lists: frontend."), block);
        assertTrue(block.contains("db-users() lists NOTHING: none of frontend is in that result."), block);
        assertTrue(block.contains("has 3 more entries"), block);
        assertFalse(block.contains("balancereader -> ledger-db"), "round seven's reply put balancereader in the scope; the block cannot");
        // Within the scope one of frontend's callees reaches outside; the whole-system list has nothing else.
        block = GraphQueryEngine.scopeBlock(g, List.of(externals, callees), List.of(callees), "frontend 會呼叫哪些服務？");
        assertTrue(block.contains("externals() lists 1 entry:") && block.contains("contacts -> github.com"), block);
        // An empty whole-system result: nothing in the scope either, and no remark counted as an entry.
        block = GraphQueryEngine.scopeBlock(g, List.of(async, callees), List.of(callees), "frontend 會呼叫哪些服務？");
        assertTrue(block.contains("async() lists NOTHING") && block.contains("adds nothing"), block);
        // Nothing carried, or a carried query that lists no node: no block, the context is what it was.
        assertEquals("", GraphQueryEngine.scopeBlock(g, List.of(dbUsers), List.of(), "x"));
        assertEquals("", GraphQueryEngine.scopeBlock(g, List.of(dbUsers, new GraphQuery("dependents-of", List.of("frontend"))), List.of(new GraphQuery("dependents-of", List.of("frontend"))), "x"));
        assertEquals(ReportQaService.queryResultsFor(g, List.of(dbUsers)), ReportQaService.queryResultsFor(g, List.of(dbUsers), "x", List.of()));
        // The block heads the query results the model reads, and the rule names it.
        String results = ReportQaService.queryResultsFor(g, List.of(dbUsers, callers), "Which services call ledgerwriter?", List.of(callers));
        assertTrue(results.startsWith("### Scope of this follow-up") && results.contains("### Query: db-users()"), results);
        assertTrue(ReportQaService.scopeRule("q", List.of(callers)).contains("Scope of this follow-up (computed by code)"));
        assertEquals("", ReportQaService.scopeRule("q", List.of()));
    }

    /** Every follow-up of the fixture refers back by its words; a sentence that stands on its own does not. */
    @Test
    void theFollowUpsReferBackAndStandaloneSentencesDoNot() throws Exception {
        for (FollowUp f : load()) {
            boolean namesNode = !f.expected().args.isEmpty() && f.question().contains(f.expected().args.get(0));
            assertTrue(QuestionRouting.refersBack(f.question(), namesNode), f.question());
        }
        for (String q : List.of("有哪些依賴關係目前還缺流量佐證？", "are any dependencies based on docs alone rather than code?",
                "which services open connections to accounts-db or ledger-db?", "if ledger-db went offline, which services would feel it?",
                "哪些微服務有自己的資料表？", "do any services talk through a queue instead of HTTP?", "which parts of this report were written by the LLM and which by code?")) {
            assertFalse(QuestionRouting.refersBack(q, q.contains("ledger-db")), q);
        }
        // A pronoun refers back only when no service is named.
        assertTrue(QuestionRouting.refersBack("what needs to be up before it starts?", false));
        assertFalse(QuestionRouting.refersBack("if ledger-db went offline, which services would feel it?", true));
        assertTrue(QuestionRouting.refersBack("那些用點線畫的依賴代表什麼、有幾條？", false), "a demonstrative counts even when it is not one: the cost is the planner, as before");
    }
}
