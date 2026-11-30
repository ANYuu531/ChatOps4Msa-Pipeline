package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.HoldoutRow;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.json.JSONObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Did the question refiner make the <em>answers</em> worse? The hold-out experiment
 * ({@link QuestionRefinerHoldoutTest}) scores the intent a question ends up with; this one
 * goes to the end of the path. Every hold-out question of a project with an archived
 * report is routed as the thread routes it, once without the refiner (the pipeline until
 * 2026-11-12: router, else planner) and once with it. Where the refiner had a say — the
 * router alone was unsure — both pipelines
 * answer, with the real model, and each answer is scored by code against the node set the
 * query engine returns for the question's expected intent
 * (the scoring of {@link PureLlmBaselineTest}). Where both ran the same queries the answer
 * is one call and the two scores are equal by construction.
 *
 * <p>Also recorded per question, for the step that turns a question into queries: how many
 * chat calls each pipeline made and how long they took. Nothing here is cached, so the
 * seconds are real ones; they are one machine's, on one day.
 *
 * <p><b>What it cannot say.</b> Gold is built from the nodes the question spells, so a
 * question that names its service by role ("the login service") has no gold and is listed,
 * not scored — as are the rows whose expected intent is "none" or about the report. The
 * score counts nodes named, which is recall of the right nodes, not the quality of the
 * prose. sock-shop has no archived report and is left out.
 *
 * <p>Runs only with {@code -Dqa.answers=true -Dqa.archives=<a.json>,<b.json>} (machine B:
 * {@code docs/experiments/2026-11-19-refiner-regression/run-round-two.sh}).
 */
public class RefinerAnswerRegressionTest {

    /** The queries an intent expands to for the nodes a question names — what the router builds when it is confident; null when the nodes are missing or the intent runs no query. */
    static List<GraphQuery> goldQueries(SemanticRouter.Intent intent, List<DependencyGraph.Node> named) {
        if (intent == null || intent.ops.isEmpty()) return null;
        List<GraphQuery> out = new ArrayList<>();
        if (intent.arity == 0) {
            for (String op : intent.ops) out.add(new GraphQuery(op, List.of()));
        } else if (intent.arity == 1) {
            for (int i = 0; i < named.size() && i < 2; i++) for (String op : intent.ops) out.add(new GraphQuery(op, List.of(named.get(i).id)));
        } else if (intent.arity == GraphQuery.VARIADIC) {
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < named.size() && i < GraphQuery.MAX_SEEDS; i++) ids.add(named.get(i).id);
            if (!ids.isEmpty()) for (String op : intent.ops) out.add(new GraphQuery(op, ids));
        } else if (named.size() >= 2) {
            out.add(new GraphQuery("path", List.of(named.get(0).id, named.get(1).id)));
        }
        return out.isEmpty() ? null : out;
    }

    /** The nodes the engine answers with for these queries, absences dropped. */
    static Set<String> goldNodes(DependencyGraph graph, List<GraphQuery> queries, List<String> ids) {
        Set<String> gold = new LinkedHashSet<>();
        for (GraphQuery q : queries) gold.addAll(PureLlmBaselineTest.goldFrom(GraphQueryEngine.execute(graph, q), ids));
        return gold;
    }

    /** "correct" when a query's operator is an expected intent, "none" for an empty plan (correct iff none is expected), else "wrong". */
    static String planVerdict(List<GraphQuery> plan, Set<String> expected) {
        if (plan.isEmpty()) return expected.contains(CalibrationSupport.NONE) ? "correct" : "none";
        for (GraphQuery q : plan) if (expected.contains(QuestionRefinerHoldoutTest.intentOfOp(q.op))) return "correct";
        return "wrong";
    }

    /**
     * A confident route's verdict. An about-report route runs no graph query (the report text
     * answers), so its plan is empty and {@link #planVerdict} would call it "none": until round
     * five two about-report sentences of the 68 were reported as "confident and wrong" that way.
     */
    static String routeVerdict(SemanticRouter.Decision decision, Set<String> expected) {
        if (decision.queries.isEmpty() && decision.intent != null) return expected.contains(decision.intent) ? "correct" : "wrong";
        return planVerdict(decision.queries, expected);
    }

    /** One question the refiner had a say on, answered by both pipelines. */
    private static final class Outcome {
        String project, question, expected, did, verdictBefore, verdictNow;
        List<GraphQuery> queriesBefore, queriesNow;
        boolean samePlan;
        /** NaN when the row has no gold. Means over the repeats when the answer was asked for more than once. */
        double f1Before = Double.NaN, f1Now = Double.NaN, recallBefore = Double.NaN, recallNow = Double.NaN,
                precisionBefore = Double.NaN, precisionNow = Double.NaN;
        /** The F1 of each repeat, best expected intent each time; one entry when asked once. */
        List<Double> f1sBefore = new ArrayList<>(), f1sNow = new ArrayList<>();
        int callsBefore, callsNow;
        double secondsBefore, secondsNow;
        /** The third arm: the planner alone, answering under a strict JSON schema (no router, no refiner). Null when not run. */
        List<GraphQuery> queriesStrict;
        String verdictStrict;
        List<Double> f1sStrict = new ArrayList<>();
        double f1Strict = Double.NaN, precisionStrict = Double.NaN, recallStrict = Double.NaN, secondsStrict;

        boolean scored() {
            return !Double.isNaN(f1Now);
        }

        /**
         * Lower now, beyond the noise: asked once, any drop; asked several times, only when every
         * `now` answer scored below every `before` answer (the ranges do not overlap). One answer
         * call of the same plan drifted 0.89 ↔ 1.00 between runs on 11/29, so a single-run drop
         * cannot be read as the refiner's doing.
         */
        boolean lowerNow() {
            if (!scored()) return false;
            if (f1sNow.size() <= 1 && f1sBefore.size() <= 1) return f1Now < f1Before - 1e-9;
            return f1sNow.stream().mapToDouble(d -> d).max().orElse(Double.NaN) < f1sBefore.stream().mapToDouble(d -> d).min().orElse(Double.NaN) - 1e-9;
        }

        boolean higherNow() {
            if (!scored()) return false;
            if (f1sNow.size() <= 1 && f1sBefore.size() <= 1) return f1Now > f1Before + 1e-9;
            return f1sNow.stream().mapToDouble(d -> d).min().orElse(Double.NaN) > f1sBefore.stream().mapToDouble(d -> d).max().orElse(Double.NaN) + 1e-9;
        }

        String range(List<Double> f1s) {
            if (f1s.size() <= 1) return "";
            return String.format(Locale.ROOT, " [%.2f–%.2f]", f1s.stream().mapToDouble(d -> d).min().orElse(0), f1s.stream().mapToDouble(d -> d).max().orElse(0));
        }
    }

    /** A question the refiner did not touch: the router answered it alone, or the step did not apply. */
    private static final class Untouched {
        String project, question, expected, route, verdict;
        /** The strict-schema planner's verdict on a sentence the router answered alone; null when not run. */
        String strictVerdict;
    }

    @Test
    void answerTheUnsureQuestionsWithAndWithoutTheRefiner() throws Exception {
        Assumptions.assumeTrue("true".equals(System.getProperty("qa.answers")), "pass -Dqa.answers=true: this one calls the chat API");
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
        // The refiner's calls, counted and timed: [0] calls, [1] nanoseconds.
        long[] refinerCost = new long[2];
        QuestionRefiner refiner = CalibrationSupport.refinerOrNull(props, router, cache, (system, user) -> {
            long t = System.nanoTime();
            try {
                return chat.ask(system, user);
            } catch (Exception e) {
                System.out.println("[WARNING] refiner call failed: " + e.getMessage());
                return null;
            } finally {
                refinerCost[0]++;
                refinerCost[1] += System.nanoTime() - t;
            }
        });
        Assumptions.assumeTrue(refiner != null, "dependency.qa.question-refiner is off: nothing to compare");
        int topK = Integer.parseInt(CalibrationSupport.setting(props, "dependency.qa.top-k", "16"));
        GraphQueryPlanner planner = new GraphQueryPlanner(null);     // only its prompt is used here
        String qaPrompt = Files.readString(Path.of("src/main/resources/prompts/report_qa.txt"));
        List<HoldoutRow> holdout = CalibrationSupport.loadHoldout();

        List<Outcome> outcomes = new ArrayList<>();
        List<Untouched> untouchedRows = new ArrayList<>();
        // -Dqa.answer.repeats=N: where the plans differ, each arm answers N times, so a one-off drift of the
        // answer model does not read as a change (default 1: one answer each, as before).
        int repeats = Math.max(1, Integer.parseInt(System.getProperty("qa.answer.repeats", "1")));
        // -Dqa.strict=false turns off the third arm: the planner alone under a strict JSON schema (Structured
        // Outputs), on every question — what the thread would do with no router and no refiner at all.
        boolean strict = !"false".equals(System.getProperty("qa.strict", "true"));
        StringBuilder archivesNote = new StringBuilder();
        int rows = 0, untouched = 0;
        for (String archivePath : archivePaths.split(",")) {
            ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath.trim()))));
            DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
            List<String> ids = graph.getNodes().stream().map(n -> n.id).toList();
            StringBuilder visible = new StringBuilder(archive.report);
            for (TextChunk c : archive.chunks) visible.append('\n').append(c.text);
            int here = 0;
            for (HoldoutRow row : holdout) {
                if (!archive.repoName.toLowerCase(Locale.ROOT).contains(row.project.toLowerCase(Locale.ROOT))) continue;
                here++;
                rows++;
                String question = row.question;
                List<double[]> raw = cache.embed(List.of(question));
                double[] vector = raw == null ? null : raw.get(0);
                List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(question, graph);
                QuestionRouting before = CalibrationSupport.routeLikeProduction(router, null, question, vector, mentioned);
                refinerCost[0] = 0;
                refinerCost[1] = 0;
                QuestionRouting now = CalibrationSupport.routeLikeProduction(router, refiner, question, vector, mentioned);
                // Confident, or a question the step does not take (no node named, reads
                // as an edit): the two pipelines are the same code path, there is nothing to compare.
                if (now.refined == null) {
                    untouched++;
                    // Still worth a line: a confident route is the thresholds' claim ("confident and wrong = 0"),
                    // and on a fresh set nothing else checks it.
                    Untouched u = new Untouched();
                    u.project = row.project;
                    u.question = question;
                    u.expected = String.join("|", row.expected);
                    if (now.byRouter()) {
                        u.route = String.valueOf(now.decision);
                        u.verdict = routeVerdict(now.decision, row.expected);
                        // The third arm on the same sentence: does the schema-constrained planner agree with the router?
                        if (strict) u.strictVerdict = planVerdict(strictPlan(chat, planner, graph, ReportQaService.plannerHints(archive, question, vector), question), row.expected);
                    } else {
                        u.route = now.router == null ? "(no vector)" : now.router + (now.router.missingNode ? ", names no node" : now.router.editLike ? ", reads as an edit" : "");
                        u.verdict = "planner";
                    }
                    untouchedRows.add(u);
                    continue;
                }

                Outcome o = new Outcome();
                o.project = row.project;
                o.question = question;
                o.expected = String.join("|", row.expected);
                o.did = now.describe();
                List<GraphQuery> planned = List.of();
                long plannerNanos = 0;
                if (!before.byRouter() || !now.byRouter()) {
                    long t = System.nanoTime();
                    planned = GraphQuery.parse(chat.ask(planner.systemPrompt(graph, ReportQaService.plannerHints(archive, question, vector), ""), question), graph);
                    plannerNanos = System.nanoTime() - t;
                }
                o.queriesBefore = before.byRouter() ? before.decision.queries : planned;
                o.queriesNow = now.byRouter() ? now.decision.queries : planned;
                o.samePlan = o.queriesBefore.toString().equals(o.queriesNow.toString());
                o.verdictBefore = before.byRouter() ? routeVerdict(before.decision, row.expected) : planVerdict(o.queriesBefore, row.expected);
                o.verdictNow = now.byRouter() ? routeVerdict(now.decision, row.expected) : planVerdict(o.queriesNow, row.expected);
                o.callsBefore = before.byRouter() ? 0 : 1;
                o.secondsBefore = before.byRouter() ? 0 : plannerNanos / 1e9;
                o.callsNow = (int) refinerCost[0] + (now.byRouter() ? 0 : 1);
                o.secondsNow = (refinerCost[1] + (now.byRouter() ? 0 : plannerNanos)) / 1e9;
                if (strict) {
                    long t = System.nanoTime();
                    o.queriesStrict = strictPlan(chat, planner, graph, ReportQaService.plannerHints(archive, question, vector), question);
                    o.secondsStrict = (System.nanoTime() - t) / 1e9;
                    o.verdictStrict = planVerdict(o.queriesStrict, row.expected);
                }

                // Gold: the engine's answer for an expected intent; with several expected, each answer is
                // scored against the one it matches best.
                List<Set<String>> golds = new ArrayList<>();
                for (String name : row.expected) {
                    List<GraphQuery> goldQueries = goldQueries(SemanticRouter.byName(name), mentioned);
                    if (goldQueries == null) continue;
                    Set<String> gold = goldNodes(graph, goldQueries, ids);
                    if (!gold.isEmpty()) golds.add(gold);       // the graph's answer "nothing" is not scorable by counting names
                }
                // Same plan: one answer, both arms. Different plans: each arm answers `repeats` times.
                int times = o.samePlan ? 1 : repeats;
                for (int r = 0; r < times; r++) {
                    String answerNow = chat.ask(qaPrompt + "\n\n# CONTEXT\n\n" + contextOf(archive, graph, question, vector, topK, o.queriesNow), question);
                    String answerBefore = o.samePlan ? answerNow
                            : chat.ask(qaPrompt + "\n\n# CONTEXT\n\n" + contextOf(archive, graph, question, vector, topK, o.queriesBefore), question);
                    // Scored is what the thread receives: the reply, and the complete list the tool attaches for a long result.
                    answerNow = ReportQaService.delivered(answerNow, GraphQueryEngine.attachment(graph, o.queriesNow));
                    answerBefore = ReportQaService.delivered(answerBefore, GraphQueryEngine.attachment(graph, o.queriesBefore));
                    PureLlmBaselineTest.Score b = null, n = null;
                    for (Set<String> gold : golds) {
                        PureLlmBaselineTest.Score sb = PureLlmBaselineTest.score(answerBefore, gold, ids, question, visible.toString());
                        PureLlmBaselineTest.Score sn = PureLlmBaselineTest.score(answerNow, gold, ids, question, visible.toString());
                        if (b == null || sb.f1() > b.f1()) b = sb;
                        if (n == null || sn.f1() > n.f1()) n = sn;
                    }
                    if (b == null) break;
                    o.f1sBefore.add(b.f1());
                    o.f1sNow.add(n.f1());
                    o.f1Before = meanOf(o.f1sBefore);
                    o.f1Now = meanOf(o.f1sNow);
                    o.precisionBefore = running(o.precisionBefore, b.precision(), r);
                    o.recallBefore = running(o.recallBefore, b.recall(), r);
                    o.precisionNow = running(o.precisionNow, n.precision(), r);
                    o.recallNow = running(o.recallNow, n.recall(), r);
                }
                // The strict arm's answer: the same as `now` or `before` when its queries are, else its own.
                if (o.queriesStrict != null && !golds.isEmpty()) {
                    if (o.queriesStrict.toString().equals(o.queriesNow.toString())) {
                        o.f1sStrict.addAll(o.f1sNow);
                        o.f1Strict = o.f1Now;
                        o.precisionStrict = o.precisionNow;
                        o.recallStrict = o.recallNow;
                    } else if (o.queriesStrict.toString().equals(o.queriesBefore.toString())) {
                        o.f1sStrict.addAll(o.f1sBefore);
                        o.f1Strict = o.f1Before;
                        o.precisionStrict = o.precisionBefore;
                        o.recallStrict = o.recallBefore;
                    } else {
                        for (int r = 0; r < repeats; r++) {
                            String answer = ReportQaService.delivered(
                                    chat.ask(qaPrompt + "\n\n# CONTEXT\n\n" + contextOf(archive, graph, question, vector, topK, o.queriesStrict), question),
                                    GraphQueryEngine.attachment(graph, o.queriesStrict));
                            PureLlmBaselineTest.Score s = null;
                            for (Set<String> gold : golds) {
                                PureLlmBaselineTest.Score c = PureLlmBaselineTest.score(answer, gold, ids, question, visible.toString());
                                if (s == null || c.f1() > s.f1()) s = c;
                            }
                            o.f1sStrict.add(s.f1());
                            o.f1Strict = meanOf(o.f1sStrict);
                            o.precisionStrict = running(o.precisionStrict, s.precision(), r);
                            o.recallStrict = running(o.recallStrict, s.recall(), r);
                        }
                    }
                }
                outcomes.add(o);
            }
            archivesNote.append("- archive: `").append(archivePath.trim()).append("` (").append(archive.repoName).append(", ").append(archive.mode)
                    .append(", ").append(ids.size()).append(" nodes) — ").append(here).append(" hold-out questions from `").append(CalibrationSupport.holdoutResource()).append("`\n");
        }

        List<Outcome> scored = outcomes.stream().filter(Outcome::scored).toList();
        List<Outcome> changed = outcomes.stream().filter(o -> !o.samePlan).toList();
        long better = changed.stream().filter(Outcome::higherNow).count();
        long worse = changed.stream().filter(Outcome::lowerNow).count();
        long equal = changed.stream().filter(o -> o.scored() && !o.higherNow() && !o.lowerNow()).count();
        List<Untouched> confident = untouchedRows.stream().filter(u -> !"planner".equals(u.verdict)).toList();
        List<Untouched> confidentWrong = confident.stream().filter(u -> !"correct".equals(u.verdict)).toList();

        StringBuilder md = new StringBuilder("# Answers with and without the question refiner\n\n");
        md.append(archivesNote);
        md.append("- model: `").append(chat.model()).append("`, temperature 0; routing T/M/H ")
                .append(CalibrationSupport.setting(props, "dependency.qa.router.threshold", "0.51")).append('/')
                .append(CalibrationSupport.setting(props, "dependency.qa.router.margin", "0.10")).append('/')
                .append(CalibrationSupport.setting(props, "dependency.qa.router.high", "0.80")).append("; ")
                .append(CalibrationSupport.refinerSettings(props)).append('\n');
        md.append("- ").append(rows).append(" questions; ").append(untouched).append(" not touched by the refiner (same code path before and after); **")
                .append(outcomes.size()).append(" where it had a say**, of which ").append(scored.size()).append(" have a gold node set and are scored\n");
        md.append("- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.\n\n");

        md.append("## Answer quality on the scored questions\n\n| pipeline | n | precision | recall | F1 |\n|---|---|---|---|---|\n");
        md.append(String.format(Locale.ROOT, "| before | %d | %.3f | %.3f | %.3f |%n", scored.size(),
                mean(scored, o -> o.precisionBefore), mean(scored, o -> o.recallBefore), mean(scored, o -> o.f1Before)));
        md.append(String.format(Locale.ROOT, "| now | %d | %.3f | %.3f | %.3f |%n", scored.size(),
                mean(scored, o -> o.precisionNow), mean(scored, o -> o.recallNow), mean(scored, o -> o.f1Now)));
        md.append("\nThe queries differ on **").append(changed.size()).append("** of ").append(outcomes.size())
                .append(" questions. Of those with gold: F1 higher now ").append(better).append(", equal ").append(equal)
                .append(", **lower now ").append(worse).append("**.\n");
        if (repeats > 1) {
            md.append("Where the queries differ each arm answered ").append(repeats).append(" times; the F1 shown is the mean, and \"lower\" / \"higher\" ")
                    .append("mean the two arms' ranges do not overlap (every `now` answer below every `before` answer). ")
                    .append("Within the overlap is the answer model's own drift, not the refiner's doing.\n\n");
        } else {
            md.append("Each arm answered once; a difference of a few hundredths is within the answer model's run-to-run drift ")
                    .append("(the same plan scored 0.89 and 1.00 on two runs on 11/29). Pass -Dqa.answer.repeats=3 to answer each arm three times.\n\n");
        }

        md.append("## The questions the refiner did not touch\n\n").append(untouchedRows.size()).append(" questions took the same route with or without the refiner: ")
                .append(confident.size()).append(" the router answered alone (confident), ").append(untouchedRows.size() - confident.size())
                .append(" the step does not take (no node named, or reads as an edit) and the planner answered. ")
                .append("Of the confident ones, the route is in an expected intent on ").append(confident.size() - confidentWrong.size())
                .append(" and **not on ").append(confidentWrong.size()).append("** — the thresholds' \"confident and wrong\" count on this set.\n\n");
        if (!confidentWrong.isEmpty()) {
            md.append("| project | question | expected | route |\n|---|---|---|---|\n");
            for (Untouched u : confidentWrong) {
                md.append("| ").append(u.project).append(" | ").append(u.question).append(" | ").append(u.expected.replace("|", " / ")).append(" | ")
                        .append(u.route.replace("|", "/")).append(" |\n");
            }
            md.append('\n');
        }

        md.append("## Plans (all ").append(outcomes.size()).append(" questions, scored or not)\n\n| pipeline | plan in an expected intent | wrong intent | empty plan |\n|---|---|---|---|\n");
        md.append(String.format("| before | %d | %d | %d |%n", count(outcomes, o -> o.verdictBefore, "correct"), count(outcomes, o -> o.verdictBefore, "wrong"), count(outcomes, o -> o.verdictBefore, "none")));
        md.append(String.format("| now | %d | %d | %d |%n", count(outcomes, o -> o.verdictNow, "correct"), count(outcomes, o -> o.verdictNow, "wrong"), count(outcomes, o -> o.verdictNow, "none")));
        List<Outcome> strictRows = outcomes.stream().filter(o -> o.queriesStrict != null).toList();
        if (!strictRows.isEmpty()) {
            md.append(String.format("| planner alone, strict schema | %d | %d | %d |%n", count(strictRows, o -> o.verdictStrict, "correct"),
                    count(strictRows, o -> o.verdictStrict, "wrong"), count(strictRows, o -> o.verdictStrict, "none")));
            List<Outcome> strictScored = strictRows.stream().filter(o -> !Double.isNaN(o.f1Strict)).toList();
            long strictDiffers = strictRows.stream().filter(o -> !o.queriesStrict.toString().equals(o.queriesNow.toString())).count();
            md.append("\n### The third arm: the planner alone under a strict JSON schema\n\n")
                    .append("No router, no refiner: one Structured-Outputs call whose schema only allows the catalogue's operators and this graph's node ids. ")
                    .append("Run on the same questions as `before` / `now`. Its queries differ from `now` on **").append(strictDiffers).append("** of ")
                    .append(strictRows.size()).append(" questions. ")
                    .append(String.format(Locale.ROOT, "Scored questions %d: precision %.3f, recall %.3f, F1 %.3f (now %.3f). ", strictScored.size(),
                            mean(strictScored, o -> o.precisionStrict), mean(strictScored, o -> o.recallStrict), mean(strictScored, o -> o.f1Strict), mean(strictScored, o -> o.f1Now)))
                    .append(String.format(Locale.ROOT, "Cost: 1 call, mean %.2f s (now %.2f calls, %.2f s).%n", mean(strictRows, o -> o.secondsStrict),
                            mean(outcomes, o -> o.callsNow), mean(outcomes, o -> o.secondsNow)));
            List<Untouched> strictOnConfident = confident.stream().filter(u -> u.strictVerdict != null).toList();
            if (!strictOnConfident.isEmpty()) {
                md.append("On the ").append(strictOnConfident.size()).append(" questions the router answered alone, the strict planner's plan is in an expected intent on ")
                        .append(strictOnConfident.stream().filter(u -> "correct".equals(u.strictVerdict)).count()).append(" (router: ")
                        .append(confident.size() - confidentWrong.size()).append(" of ").append(confident.size()).append(").\n");
            }
            md.append('\n');
        }

        md.append("\n## Cost of turning the question into queries\n\n| pipeline | chat calls / question | mean seconds | median seconds | slowest |\n|---|---|---|---|---|\n");
        md.append(String.format(Locale.ROOT, "| before | %.2f | %.2f | %.2f | %.2f |%n", mean(outcomes, o -> o.callsBefore),
                mean(outcomes, o -> o.secondsBefore), median(outcomes, o -> o.secondsBefore), outcomes.stream().mapToDouble(o -> o.secondsBefore).max().orElse(0)));
        md.append(String.format(Locale.ROOT, "| now | %.2f | %.2f | %.2f | %.2f |%n", mean(outcomes, o -> o.callsNow),
                mean(outcomes, o -> o.secondsNow), median(outcomes, o -> o.secondsNow), outcomes.stream().mapToDouble(o -> o.secondsNow).max().orElse(0)));
        md.append("\nThe answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.\n");

        md.append("\n## Questions whose queries changed\n\n| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |\n|---|---|---|---|---|---|---|\n");
        for (Outcome o : changed) {
            md.append("| ").append(o.project).append(" | ").append(o.question).append(" | ").append(o.expected.replace("|", " / ")).append(" | ")
                    .append(o.did.replace("|", "/")).append(" | ").append(o.queriesBefore).append(" (").append(o.verdictBefore).append(") | ")
                    .append(o.queriesNow).append(" (").append(o.verdictNow).append(") | ")
                    .append(o.scored() ? String.format(Locale.ROOT, "%.2f%s → %.2f%s%s", o.f1Before, o.range(o.f1sBefore), o.f1Now, o.range(o.f1sNow), o.lowerNow() ? " **worse**" : "") : "no gold")
                    .append(" |\n");
        }

        StringBuilder csv = new StringBuilder(CalibrationSupport.csvRow("project", "question", "expected", "refiner", "same_plan",
                "queries_before", "queries_now", "plan_before", "plan_now", "f1_before", "f1_now", "recall_before", "recall_now",
                "calls_before", "calls_now", "seconds_before", "seconds_now", "queries_strict", "plan_strict", "f1_strict", "seconds_strict"));
        for (Outcome o : outcomes) {
            csv.append(CalibrationSupport.csvRow(o.project, o.question, o.expected, o.did, o.samePlan, o.queriesBefore, o.queriesNow,
                    o.verdictBefore, o.verdictNow, o.f1Before, o.f1Now, o.recallBefore, o.recallNow, o.callsBefore, o.callsNow,
                    String.format(Locale.ROOT, "%.2f", o.secondsBefore), String.format(Locale.ROOT, "%.2f", o.secondsNow),
                    o.queriesStrict == null ? "" : o.queriesStrict, o.verdictStrict == null ? "" : o.verdictStrict, o.f1Strict,
                    String.format(Locale.ROOT, "%.2f", o.secondsStrict)));
        }
        md.append("\n- chat calls in this run: ").append(chat.calls()).append(" (").append(chat.promptTokens()).append(" prompt + ")
                .append(chat.completionTokens()).append(" completion tokens)\n");
        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("refiner-answers.md"), md.toString());
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("refiner-answers.csv"), csv.toString());
        System.out.println(md);
    }

    static String contextOf(ReportArchive archive, DependencyGraph graph, String question, double[] vector, int topK, List<GraphQuery> queries) {
        return contextOf(archive, graph, question, vector, topK, queries, "", List.of());
    }

    /** With the scope note the thread adds when {@code carried} queries were run again beside a follow-up's plan. */
    static String contextOf(ReportArchive archive, DependencyGraph graph, String question, double[] vector, int topK, List<GraphQuery> queries,
                            String previousQuestion, List<GraphQuery> carried) {
        String queryResults = ReportQaService.queryResultsFor(graph, queries) + ReportQaService.scopeNote(previousQuestion, carried);
        Set<String> plannedNodes = new LinkedHashSet<>();
        for (GraphQuery q : queries) if (!"edges-of-type".equals(q.op)) plannedNodes.addAll(q.args);
        return ReportQaService.buildContext(archive, graph, question, vector, topK, queryResults, plannedNodes);
    }

    /**
     * The planner's own prompt, answered under a strict JSON schema: the operator is one of the
     * catalogue's non-edit operators, every argument is one of this graph's node ids (or an edge
     * type), so the reply cannot name a node that does not exist or an operator that does not.
     * The bot does not run this; it is the "one layer instead of four" arm of the comparison
     * (industry does the question → query step with one schema-constrained call).
     */
    static List<GraphQuery> strictPlan(ChatCompletions chat, GraphQueryPlanner planner, DependencyGraph graph, String hints, String question) {
        String system = planner.systemPrompt(graph, hints, "")
                + "\n\nFor this call, output a JSON object {\"queries\": [...]} whose items are the same {\"op\", \"args\"} objects; "
                + "the schema you are given enforces the operator names and node ids. An empty \"queries\" list means no query.";
        try {
            String response = chat.askStructured(system, question, "graph_queries", planSchema(graph));
            // parse() takes the first "[" … last "]": the queries array, inside the object.
            return GraphQuery.parse(response, graph);
        } catch (Exception e) {
            System.out.println("[WARNING] strict planner call failed: " + e.getMessage());
            return List.of();
        }
    }

    /** Structured-Outputs schema for a plan on this graph: strict mode needs every property required and no extras. */
    static JSONObject planSchema(DependencyGraph graph) {
        List<String> ops = new ArrayList<>();
        for (String op : GraphQuery.OPS.keySet()) if (!GraphQuery.EDIT_OPS.contains(op)) ops.add(op);
        List<String> args = new ArrayList<>();
        for (DependencyGraph.Node n : graph.getNodes()) args.add(n.id);
        args.addAll(GraphQuery.EDGE_TYPES);
        JSONObject item = new JSONObject()
                .put("type", "object")
                .put("properties", new JSONObject()
                        .put("op", new JSONObject().put("type", "string").put("enum", ops))
                        .put("args", new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "string").put("enum", args))))
                .put("required", List.of("op", "args"))
                .put("additionalProperties", false);
        return new JSONObject()
                .put("type", "object")
                .put("properties", new JSONObject().put("queries", new JSONObject().put("type", "array").put("items", item)))
                .put("required", List.of("queries"))
                .put("additionalProperties", false);
    }

    private static double meanOf(List<Double> values) {
        return values.stream().mapToDouble(d -> d).average().orElse(Double.NaN);
    }

    /** The running mean after the {@code r}-th (0-based) value. */
    private static double running(double mean, double value, int r) {
        return r == 0 || Double.isNaN(mean) ? value : (mean * r + value) / (r + 1);
    }

    private static double mean(List<Outcome> rows, java.util.function.ToDoubleFunction<Outcome> field) {
        return rows.stream().mapToDouble(field).filter(d -> !Double.isNaN(d)).average().orElse(Double.NaN);
    }

    private static double median(List<Outcome> rows, java.util.function.ToDoubleFunction<Outcome> field) {
        double[] v = rows.stream().mapToDouble(field).sorted().toArray();
        return v.length == 0 ? Double.NaN : v.length % 2 == 1 ? v[v.length / 2] : (v[v.length / 2 - 1] + v[v.length / 2]) / 2;
    }

    private static long count(List<Outcome> rows, java.util.function.Function<Outcome, String> field, String value) {
        return rows.stream().filter(o -> value.equals(field.apply(o))).count();
    }

    // ---------- offline: gold and plan verdicts ----------

    @Test
    void goldQueriesAreWhatTheRouterBuildsForTheNamedNodes() {
        DependencyGraph g = new DependencyGraph("ns");
        for (String s : List.of("frontend", "userservice")) g.addNode(s, DependencyGraph.KIND_SERVICE);
        List<DependencyGraph.Node> both = GraphGrounding.mentionedNodes("frontend userservice", g);
        List<DependencyGraph.Node> one = GraphGrounding.mentionedNodes("frontend", g);
        assertEquals("[dependencies-of(frontend)]", goldQueries(SemanticRouter.byName("dependencies-of"), one).toString());
        assertEquals("[uncovered(), unobserved-edges()]", goldQueries(SemanticRouter.byName("uncovered"), List.of()).toString());
        assertEquals(1, goldQueries(SemanticRouter.byName("path"), both).size());
        // No node named, one node for a pair, an intent that runs no query, an unknown intent: no gold.
        assertNull(goldQueries(SemanticRouter.byName("dependencies-of"), List.of()));
        assertNull(goldQueries(SemanticRouter.byName("path"), one));
        assertNull(goldQueries(SemanticRouter.byName("about-report"), List.of()));
        assertNull(goldQueries(SemanticRouter.byName("none"), one));
    }

    @Test
    void theStrictSchemaAllowsOnlyTheCatalogueAndThisGraph() {
        DependencyGraph g = new DependencyGraph("ns");
        for (String s : List.of("frontend", "userservice")) g.addNode(s, DependencyGraph.KIND_SERVICE);
        JSONObject schema = planSchema(g);
        // Strict mode: every property required, no extras, at every level.
        assertEquals(false, schema.getBoolean("additionalProperties"));
        assertEquals(List.of("queries"), schema.getJSONArray("required").toList());
        JSONObject item = schema.getJSONObject("properties").getJSONObject("queries").getJSONObject("items");
        assertEquals(false, item.getBoolean("additionalProperties"));
        assertEquals(List.of("op", "args"), item.getJSONArray("required").toList());
        List<Object> ops = item.getJSONObject("properties").getJSONObject("op").getJSONArray("enum").toList();
        assertTrue(ops.contains("dependencies-of") && ops.contains("path") && ops.contains("subgraph"));
        assertTrue(!ops.contains("add-edge") && !ops.contains("remove-edge"), "edits are not part of the comparison");
        List<Object> args = item.getJSONObject("properties").getJSONObject("args").getJSONObject("items").getJSONArray("enum").toList();
        assertTrue(args.containsAll(List.of("frontend", "userservice", "sync-http", "db", "async", "external")));
        assertEquals(6, args.size(), "node ids and edge types only");
        // The object reply parses with the array parser: first "[" … last "]".
        assertEquals("[dependencies-of(frontend)]",
                GraphQuery.parse("{\"queries\": [{\"op\": \"dependencies-of\", \"args\": [\"frontend\"]}]}", g).toString());
        assertTrue(GraphQuery.parse("{\"queries\": []}", g).isEmpty());
    }

    @Test
    void aPlanIsJudgedByItsOperatorsAndAnEmptyOneOnlySuitsNone() {
        List<GraphQuery> unobserved = List.of(new GraphQuery("unobserved-edges", List.of()));
        assertEquals("correct", planVerdict(unobserved, Set.of("uncovered")));
        assertEquals("wrong", planVerdict(unobserved, Set.of("observed-edges")));
        assertEquals("correct", planVerdict(List.of(), Set.of("none")));
        assertEquals("none", planVerdict(List.of(), Set.of("uncovered")));
    }
}
