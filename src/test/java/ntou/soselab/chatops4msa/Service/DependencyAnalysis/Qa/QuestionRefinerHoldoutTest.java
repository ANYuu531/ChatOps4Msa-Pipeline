package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.ChatCache;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.HoldoutRow;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the question refiner does to the hold-out, against the real model.
 *
 * Runs only with {@code -Dqa.calibrate=true} (machine B). Every question is routed
 * exactly as production routes it (cached embeddings, current thresholds); the model is
 * asked ONCE per question for a rewording and ONCE for a plan, both cached.
 *
 * <b>The rows the router is unsure about</b> (before the refiner: the planner's). Three arms:
 * <ol>
 *   <li><b>planner</b> (status quo): the planner prompt with the project's node ids; the
 *       plan's operators are mapped back to intents.</li>
 *   <li><b>rewrite</b> (the 2026-11-12 feedback, with the guards of {@link QuestionRefiner}):
 *       the rewording routed with the same thresholds, accepted only when confident and
 *       in agreement with the model's own label; rejected rows go to the planner, so the
 *       pipeline outcome is "rewrite if accepted, else planner".</li>
 *   <li><b>pick</b> (the alternative without a rewrite): the model's own label trusted as it
 *       is whenever it is on the shortlist. Same call, no re-routing — what the re-routing
 *       guard buys.</li>
 * </ol>
 *
 * Until 2026-11-30 a second part swept the band of a "second opinion" on confident routes
 * that only just cleared the thresholds. That step was removed (four rounds on machine B,
 * no wrong route caught, two correct ones overruled) and the sweep went with it; its
 * results are in docs/experiments/2026-11-12-question-refiner/.
 */
public class QuestionRefinerHoldoutTest {

    /** The planner's operators, as intents of the hold-out. */
    static String intentOfOp(String op) {
        if ("unobserved-edges".equals(op)) return "uncovered";
        if (GraphQuery.EDIT_OPS.contains(op)) return "edit";
        return op;
    }

    /** One hold-out row, scored once, with everything the model said about it. */
    static final class Row {
        final HoldoutRow row;
        final List<DependencyGraph.Node> mentioned;
        final boolean routable;
        Map<String, Double> scores;
        double editScore = Double.NEGATIVE_INFINITY;
        /** The refiner could run: no missing node, not edit-like (both threshold-independent). */
        boolean refinable;
        QuestionRefiner.Result refined;
        /** The rewording's scores and edit score, so its route replays under any thresholds. */
        Map<String, Double> rewriteScores;
        double rewriteEditScore = Double.NEGATIVE_INFINITY;
        List<GraphQuery> plan;
        /** The plan as the model wrote it, before {@link GraphQueryPlanner#orient}. */
        List<GraphQuery> rawPlan;
        String planError = "";

        Row(HoldoutRow row, List<DependencyGraph.Node> mentioned) {
            this.row = row;
            this.mentioned = mentioned;
            boolean r = false;
            for (String e : row.expected) if (CalibrationSupport.intentNames().contains(e)) r = true;
            this.routable = r;
        }

        boolean expectsNone() {
            return !routable;
        }

        boolean correct(String intent) {
            return routable && row.expected.contains(intent);
        }

        /** Production's route under the given thresholds (the rules, the confidence test, the edit veto). */
        SemanticRouter.Decision route(double t, double m, double h) {
            SemanticRouter.Decision d = SemanticRouter.decide(scores, row.question, mentioned, t, m, h);
            return editScore > d.score ? d.asEdit(editScore) : d;
        }

        /** The refiner's acceptance test on the rewording, under the given thresholds; null when there is no rewording to route. */
        SemanticRouter.Decision rewriteRoute(double t, double m, double h) {
            if (rewriteScores == null || refined == null) return null;
            SemanticRouter.Decision d = SemanticRouter.decide(rewriteScores, refined.rewrite, mentioned, t, m, h);
            return rewriteEditScore > d.score ? d.asEdit(rewriteEditScore) : d;
        }

        boolean accepted(double t, double m, double h) {
            SemanticRouter.Decision d = rewriteRoute(t, m, h);
            // The same gates as QuestionRefiner.refine, in the same order: language first (it never
            // depends on the thresholds), then a confident route to the intent the model named.
            return d != null && QuestionRefiner.sameLanguage(row.question, refined.rewrite)
                    && d.confident && d.intent.equals(refined.proposedIntent)
                    && !DirectionScope.contradicts(d.intent, DirectionScope.read(row.question, mentioned))
                    && (!judge() || Boolean.TRUE.equals(refined.same));
        }

        // ----- the planner arm -----

        /** correct / wrong / none (empty plan). On a no-intent row an empty plan is correct, a plan is wrong. */
        String plannerOutcome() {
            if (plan == null) return "no answer";
            if (plan.isEmpty()) return expectsNone() ? "correct" : "none";
            for (GraphQuery q : plan) if (correct(intentOfOp(q.op))) return "correct";
            return "wrong";
        }

        String rawPlannerIntents() {
            Set<String> s = new LinkedHashSet<>();
            if (rawPlan != null) for (GraphQuery q : rawPlan) s.add(intentOfOp(q.op));
            return String.join("|", s);
        }

        String plannerIntents() {
            Set<String> s = new LinkedHashSet<>();
            if (plan != null) for (GraphQuery q : plan) s.add(intentOfOp(q.op));
            return String.join("|", s);
        }

        // ----- the rewrite arm (deferred rows, current thresholds) -----

        /** accepted-correct / accepted-wrong / rejected / skipped. */
        String rewriteOutcome(double t, double m, double h) {
            if (!refinable || refined == null) return "skipped";
            if (!accepted(t, m, h)) return "rejected";
            return correct(rewriteRoute(t, m, h).intent) ? "accepted-correct" : "accepted-wrong";
        }

        /** The pipeline: the rewording when accepted, else the planner. */
        String pipelineOutcome(double t, double m, double h) {
            String r = rewriteOutcome(t, m, h);
            if (r.startsWith("accepted")) return r.substring("accepted-".length());
            return plannerOutcome();
        }

        // ----- the pick arm -----

        /** correct / wrong / none: the model's label trusted as it is (when on the shortlist). */
        String pickOutcome() {
            if (!refinable || refined == null) return "skipped";
            String p = refined.proposedIntent;
            if (QuestionRefiner.NONE.equals(p) || !refined.shortlist.contains(p)) return expectsNone() ? "correct" : "none";
            return correct(p) ? "correct" : "wrong";
        }
    }

    // ---------- the thresholds a row is replayed under ----------

    static final class Thresholds {
        final String name;
        final double t, m, h;

        Thresholds(String name, double t, double m, double h) {
            this.name = name;
            this.t = t;
            this.m = m;
            this.h = h;
        }

        String label() {
            return String.format(Locale.ROOT, "%s (T=%.2f M=%.2f H=%s)", name, t, m, h > 1 ? "off" : String.format(Locale.ROOT, "%.2f", h));
        }
    }

    // ---------- the experiment ----------

    @Test
    void refineTheHoldoutAgainstTheRealModel() throws Exception {
        Assumptions.assumeTrue("true".equals(System.getProperty("qa.calibrate")), "pass -Dqa.calibrate=true to run");
        Properties p = CalibrationSupport.applicationProperties();
        String embeddingModel = CalibrationSupport.embeddingModel(p);
        EmbeddingClient client = CalibrationSupport.clientOrNull(p);
        EmbeddingCache embeddings = new EmbeddingCache(CalibrationSupport.CACHE_FILE, embeddingModel, client == null ? null : client::embed);
        ChatCompletions remote = ChatCompletions.fromOrNull(p);
        ChatCache chat = new ChatCache(CalibrationSupport.CHAT_CACHE_FILE, remote == null ? p.getProperty("openai.api.model", "?") : remote.model(), remote);
        Assumptions.assumeTrue(remote != null || !chat.isEmpty(), "no openai.api.key and no chat cache");

        Thresholds current = new Thresholds("current",
                Double.parseDouble(p.getProperty("dependency.qa.router.threshold", String.valueOf(SemanticRouter.DEFAULT_THRESHOLD))),
                Double.parseDouble(p.getProperty("dependency.qa.router.margin", String.valueOf(SemanticRouter.DEFAULT_MARGIN))),
                Double.parseDouble(p.getProperty("dependency.qa.router.high", String.valueOf(SemanticRouter.DEFAULT_HIGH))));
        SemanticRouter router = new SemanticRouter(embeddings, current.t, current.m, current.h);
        assertTrue(router.ensureIndexed(), "could not index the examples");
        // -Dqa.refiner.shortlist=N: how many nearest intents carry 3 examples; -Dqa.refiner.menu=nearest: the model sees
        // those only (the 11/19 runs), menu=all: every other intent with one example (production since 11/19)
        // -Dqa.refiner.judge=off: skip the same-meaning check on would-be-accepted rewordings (production: on)
        QuestionRefiner refiner = new QuestionRefiner(router, embeddings, chat, shortlistWidth(), restExamples(), judge());
        GraphQueryPlanner plannerPrompt = new GraphQueryPlanner(null);

        List<Row> rows = new ArrayList<>();
        String translateTo = System.getProperty("qa.translate", "");
        for (HoldoutRow source : CalibrationSupport.loadHoldout()) {
            HoldoutRow r = translated(source, translateTo, chat);
            DependencyGraph graph = CalibrationSupport.projectGraph(r.project);
            Row row = new Row(r, GraphGrounding.mentionedNodes(r.question, graph));
            List<double[]> raw = embeddings.embed(List.of(r.question));
            assertNotNull(raw, "could not embed: " + r.question);
            double[] vector = router.routingVector(r.question, raw.get(0), row.mentioned);
            row.scores = router.scores(vector);
            row.editScore = router.editScore(vector);

            // The replay must BE production.
            SemanticRouter.Decision prod = router.routeQuestion(r.question, raw.get(0), row.mentioned);
            SemanticRouter.Decision replay = row.route(current.t, current.m, current.h);
            assertEquals(prod.intent + " " + prod.confident, replay.intent + " " + replay.confident, "diverged: " + r.question);

            row.refinable = !replay.missingNode && !replay.editLike;
            if (row.refinable) {
                row.refined = refiner.refine(r.question, vector, row.mentioned);
                if (!row.refined.rewrite.isBlank()) {
                    String masked = GraphGrounding.maskMentions(row.refined.rewrite, row.mentioned);
                    List<double[]> rv = embeddings.embed(List.of(masked));
                    assertNotNull(rv, "could not embed the rewording of: " + r.question);
                    row.rewriteScores = router.scores(rv.get(0));
                    row.rewriteEditScore = router.editScore(rv.get(0));
                    // The replay of the rewording must be what the refiner decided.
                    assertEquals(row.refined.accepted, row.accepted(current.t, current.m, current.h), "rewrite replay diverged: " + r.question);
                    if (row.refined.accepted) assertEquals(row.refined.rerouted.intent, row.rewriteRoute(current.t, current.m, current.h).intent);
                }
            }
            String answer = chat.complete(plannerPrompt.systemPrompt(graph), r.question);
            if (answer == null) row.planError = "no answer";
            else {
                try {
                    row.rawPlan = GraphQuery.parse(answer, graph);
                    // As production: GraphQueryPlanner.plan turns the plan to the question's direction and scope.
                    row.plan = GraphQueryPlanner.orient(row.rawPlan, graph, r.question);
                } catch (Exception e) {
                    row.plan = List.of();
                    row.rawPlan = List.of();
                    row.planError = "unparseable";
                }
            }
            rows.add(row);
        }

        Files.createDirectories(CalibrationSupport.OUT_DIR);
        writePerQuestion(rows, current);
        String summary = summary(rows, embeddingModel, chat, current);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("refine-summary.md"), summary);
        System.out.println(summary);
        System.out.printf(Locale.ROOT, "embedding cache: %d hits, %d misses; chat cache: %d hits, %d misses -> %s%n",
                embeddings.hits, embeddings.misses, chat.hits, chat.misses, CalibrationSupport.OUT_DIR);
    }

    // ---------- output ----------

    private static void writePerQuestion(List<Row> rows, Thresholds cur) throws Exception {
        StringBuilder sb = new StringBuilder(CalibrationSupport.csvRow("project", "lang", "has_node", "expected", "question",
                "router_intent", "router_score", "router_runner_up", "router_confident",
                "refinable", "shortlist", "model_intent", "rewrite", "rewrite_route", "judge", "rewrite_outcome", "pick_outcome",
                "planner_intents", "planner_outcome", "pipeline_outcome", "note", "planner_raw_intents", "direction_scope",
                "polarity", "router_scores", "planner_raw_plan", "speech_act"));
        for (Row r : rows) {
            SemanticRouter.Decision d = r.route(cur.t, cur.m, cur.h);
            boolean deferred = !d.confident;
            SemanticRouter.Decision rr = r.rewriteRoute(cur.t, cur.m, cur.h);
            sb.append(CalibrationSupport.csvRow(r.row.project, r.row.lang(), r.mentioned.isEmpty() ? "no" : "yes",
                    String.join("|", r.row.expected), r.row.question,
                    d.intent, d.score, d.runnerUp + " " + CalibrationSupport.fmt(d.runnerUpScore), d.confident,
                    r.refinable, r.refined == null ? "" : String.join("|", r.refined.shortlist),
                    r.refined == null ? "" : r.refined.proposedIntent, r.refined == null ? "" : r.refined.rewrite,
                    rr == null ? "" : rr.toString(),
                    r.refined == null || r.refined.same == null ? "" : (r.refined.same ? "same" : "drifts"),
                    deferred ? r.rewriteOutcome(cur.t, cur.m, cur.h) : "", deferred ? r.pickOutcome() : "",
                    r.plannerIntents(), r.plannerOutcome() + (r.planError.isEmpty() ? "" : " (" + r.planError + ")"),
                    deferred ? r.pipelineOutcome(cur.t, cur.m, cur.h) : "", r.row.note,
                    r.rawPlannerIntents(), DirectionScope.read(r.row.question, r.mentioned).toString(),
                    ObservationPolarity.read(r.row.question).toString(), allScores(r.scores),
                    r.rawPlan == null ? "" : r.rawPlan.toString(),
                    SpeechAct.read(r.row.question) + (SpeechAct.isCommand(r.row.question) && !SpeechAct.isCommand(r.row.question, r.mentioned) ? " [opens with a node name: not a command]" : "")));
        }
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("refine-per-question.csv"), sb.toString());
    }

    /** Every intent's raw cosine ("intent=0.612;…", before the router's rules), for conformal_router.py. */
    private static String allScores(Map<String, Double> scores) {
        if (scores == null) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> e : scores.entrySet()) {
            if (e.getValue() == null || e.getValue().isInfinite()) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(CalibrationSupport.fmt(e.getValue()));
        }
        return sb.toString();
    }

    private static Map<String, Predicate<Row>> groups() {
        Map<String, Predicate<Row>> g = new LinkedHashMap<>();
        g.put("all", r -> true);
        for (String project : CalibrationSupport.PROJECT_NODES.keySet()) g.put("project=" + project, r -> r.row.project.equals(project));
        g.put("lang=zh", r -> r.row.lang().equals("zh"));
        g.put("lang=en", r -> r.row.lang().equals("en"));
        g.put("has_node=yes", r -> !r.mentioned.isEmpty());
        g.put("has_node=no", r -> r.mentioned.isEmpty());
        return g;
    }

    /** -Dqa.refiner.shortlist: how many nearest intents carry the full examples (production: QuestionRefiner.INTENTS). */
    /**
     * -Dqa.translate=en|fr (2026-12-10): the question is first translated by the model (cached), then routed,
     * reworded, planned and read for direction and scope as usual — "ask in Chinese, let the system translate".
     * A question already in the target language is kept (en: one with no Chinese characters). The original goes
     * into the note as {@code orig=…}, so the per-question CSV pairs the two.
     */
    static HoldoutRow translated(HoldoutRow r, String to, QuestionRefiner.Chat chat) {
        if (to == null || to.isBlank()) return r;
        if ("en".equals(to) && "en".equals(CalibrationSupport.language(r.question))) return r;
        String answer = chat.complete(translationPrompt(to), r.question);
        assertNotNull(answer, "could not translate: " + r.question);
        String t = answer.strip().replaceAll("^[\"“「]|[\"”」]$", "").replaceAll("\\s*\\n\\s*", " ");
        return new HoldoutRow(r.project, t, r.expected, r.note + ";translate=" + to + ";orig=" + r.question.replace(';', ','));
    }

    static String translationPrompt(String to) {
        String language = "fr".equals(to) ? "French" : "English";
        return "Translate the user's message into " + language + ". The message is a question or a request to a chat bot "
                + "about a microservice dependency graph. Keep every service name, database name and other identifier exactly "
                + "as written (do not translate, reorder or re-spell them). Keep the meaning exactly: who calls or depends on "
                + "whom, whether only direct neighbours or the whole chain is meant, and every negation or exclusion. "
                + "Output only the translation, one line, nothing else.";
    }

    static int shortlistWidth() {
        return Integer.parseInt(System.getProperty("qa.refiner.shortlist", String.valueOf(QuestionRefiner.INTENTS)));
    }

    /** -Dqa.refiner.menu=nearest: the model sees the nearest intents only (the 11/19 runs); all (production): the rest with one example. */
    static int restExamples() {
        return "nearest".equalsIgnoreCase(System.getProperty("qa.refiner.menu", "all")) ? 0 : QuestionRefiner.REST_EXAMPLES;
    }

    /** -Dqa.refiner.judge=off: no same-meaning check (the 11/19 third run); on (production): one more small call per accepted rewording. */
    static boolean judge() {
        return !"off".equalsIgnoreCase(System.getProperty("qa.refiner.judge", "on"));
    }

    private static String summary(List<Row> rows, String embeddingModel, ChatCache chat, Thresholds cur) {
        double t = cur.t, m = cur.m, h = cur.h;
        StringBuilder sb = new StringBuilder();
        sb.append("# Question refiner on the hold-out\n\n");
        sb.append("- embedding model: `").append(embeddingModel).append("`; chat model: `").append(chat.model()).append("`\n");
        sb.append("- chat usage this run (cache hits ").append(chat.hits).append("): ").append(chat.usage()).append('\n');
        sb.append(String.format(Locale.ROOT, "- thresholds T=%.2f M=%.2f H=%.2f; menu: %d nearest intents × %d examples, %s; same-meaning judge %s%n",
                t, m, h, shortlistWidth(), QuestionRefiner.EXAMPLES_PER_INTENT,
                restExamples() > 0 ? "every other intent × " + restExamples() + " example" : "nothing else",
                judge() ? "on" : "off"));
        Predicate<Row> deferred = r -> !r.route(t, m, h).confident;
        long n = rows.size(), nDeferred = rows.stream().filter(deferred).count();
        long refinableDeferred = rows.stream().filter(r -> deferred.test(r) && r.refinable).count();
        sb.append("- hold-out: ").append(n).append(" questions; router confident on ").append(n - nDeferred)
                .append("; deferred ").append(nDeferred).append(" (refiner ran on ").append(refinableDeferred)
                .append(", skipped ").append(nDeferred - refinableDeferred).append(": missing node or edit-like)\n\n");

        sb.append("## coverage and confident-wrong: router alone vs router + accepted rewordings\n\n");
        sb.append("| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |\n");
        sb.append("|---|---|---|---|---|---|---|---|---|\n");
        for (Map.Entry<String, Predicate<Row>> g : groups().entrySet()) {
            List<Row> in = rows.stream().filter(g.getValue()).toList();
            long conf = in.stream().filter(r -> !deferred.test(r)).count();
            long confWrong = in.stream().filter(r -> !deferred.test(r) && !r.correct(r.route(t, m, h).intent)).count();
            long acc = in.stream().filter(r -> deferred.test(r) && r.rewriteOutcome(t, m, h).startsWith("accepted")).count();
            long accWrong = in.stream().filter(r -> deferred.test(r) && r.rewriteOutcome(t, m, h).equals("accepted-wrong")).count();
            sb.append("| ").append(g.getKey()).append(" | ").append(in.size()).append(" | ").append(conf).append(" | ").append(confWrong)
                    .append(" | ").append(acc).append(" | ").append(accWrong)
                    .append(" | ").append(pct(conf, in.size())).append(" | ").append(pct(conf + acc, in.size()))
                    .append(" | ").append(confWrong + accWrong).append(" |\n");
        }

        sb.append("\n## the deferred rows: what each arm made of them\n\n");
        sb.append("(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)\n\n");
        sb.append("| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |\n");
        sb.append("|---|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (Map.Entry<String, Predicate<Row>> g : groups().entrySet()) {
            List<Row> in = rows.stream().filter(r -> deferred.test(r) && g.getValue().test(r)).toList();
            sb.append("| ").append(g.getKey()).append(" | ").append(in.size())
                    .append(" | ").append(count(in, Row::plannerOutcome, "correct")).append(" | ").append(count(in, Row::plannerOutcome, "wrong"))
                    .append(" | ").append(count(in, Row::plannerOutcome, "none"))
                    .append(" | ").append(in.stream().filter(r -> r.rewriteOutcome(t, m, h).startsWith("accepted")).count())
                    .append(" | ").append(count(in, r -> r.rewriteOutcome(t, m, h), "accepted-wrong"))
                    .append(" | ").append(count(in, r -> r.pipelineOutcome(t, m, h), "correct")).append(" | ").append(count(in, r -> r.pipelineOutcome(t, m, h), "wrong"))
                    .append(" | ").append(count(in, r -> r.pipelineOutcome(t, m, h), "none"))
                    .append(" | ").append(count(in, Row::pickOutcome, "correct")).append(" | ").append(count(in, Row::pickOutcome, "wrong"))
                    .append(" | ").append(count(in, Row::pickOutcome, "none")).append(" |\n");
        }

        sb.append("\n### Why rewordings were rejected (deferred rows)\n\n");
        Map<String, Integer> reasons = new LinkedHashMap<>();
        for (Row r : rows) {
            if (deferred.test(r) && r.refinable && r.refined != null && !r.refined.accepted) reasons.merge(r.refined.reason, 1, Integer::sum);
        }
        if (reasons.isEmpty()) sb.append("(none rejected)\n");
        for (Map.Entry<String, Integer> e : reasons.entrySet()) sb.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');

        sb.append("\n### Accepted rewordings that were WRONG\n\n");
        boolean any = false;
        for (Row r : rows) {
            if (deferred.test(r) && r.rewriteOutcome(t, m, h).equals("accepted-wrong")) {
                sb.append("- `").append(r.row.question).append("` expected ").append(r.row.expected).append(" → \"")
                        .append(r.refined.rewrite).append("\" → ").append(r.rewriteRoute(t, m, h)).append('\n');
                any = true;
            }
        }
        if (!any) sb.append("(none)\n");

        sb.append("\n### Accepted rewordings (correct)\n\n");
        for (Row r : rows) {
            if (deferred.test(r) && r.rewriteOutcome(t, m, h).equals("accepted-correct")) {
                SemanticRouter.Decision rr = r.rewriteRoute(t, m, h);
                sb.append("- `").append(r.row.question).append("` → \"").append(r.refined.rewrite).append("\" → ")
                        .append(rr.intent).append(String.format(Locale.ROOT, " %.3f", rr.score)).append('\n');
            }
        }

        sb.append("\n### Rows where the pipeline and the planner differ\n\n");
        any = false;
        for (Row r : rows) {
            if (deferred.test(r) && !r.pipelineOutcome(t, m, h).equals(r.plannerOutcome())) {
                sb.append("- `").append(r.row.question).append("` expected ").append(r.row.expected)
                        .append(": planner ").append(r.plannerOutcome()).append(" [").append(r.plannerIntents()).append("]")
                        .append(", pipeline ").append(r.pipelineOutcome(t, m, h)).append(" (").append(r.rewriteOutcome(t, m, h)).append(")\n");
                any = true;
            }
        }
        if (!any) sb.append("(none)\n");

        return sb.toString();
    }

    private static long count(List<Row> in, java.util.function.Function<Row, String> f, String value) {
        return in.stream().filter(r -> f.apply(r).equals(value)).count();
    }

    private static String pct(long a, long b) {
        return b == 0 ? "–" : String.format(Locale.ROOT, "%.1f%%", 100.0 * a / b);
    }
}
