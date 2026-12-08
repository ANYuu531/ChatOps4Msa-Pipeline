package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The router's decision logic, with a fake embedder so no network is needed: the
 * vector of a text is a bag of its tokens, so a question shares a direction with the
 * examples it shares words with. The real embedding is calibrated separately
 * ({@link SemanticRouterCalibrationTest}); these tests pin thresholds, margins,
 * arity handling and the negation rule.
 */
public class SemanticRouterTest {

    /** Bag-of-tokens vectors over a fixed vocabulary, so cosine is a word-overlap measure. */
    private static final List<String> VOCAB = new ArrayList<>();

    private static double[] vec(String text) {
        List<String> tokens = ChunkRetriever.tokenize(text);
        for (String t : tokens) if (!VOCAB.contains(t)) VOCAB.add(t);
        double[] v = new double[4096];
        for (String t : tokens) v[Math.floorMod(t.hashCode(), v.length)] += 1;
        return v;
    }

    private static final SemanticRouter.Embedder FAKE = texts -> {
        List<double[]> out = new ArrayList<>();
        for (String t : texts) out.add(vec(t));
        return out;
    };

    private static DependencyGraph graph() {
        DependencyGraph g = new DependencyGraph("ns");
        for (String s : List.of("frontend", "userservice", "ledgerwriter")) g.addNode(s, DependencyGraph.KIND_SERVICE);
        return g;
    }

    private static SemanticRouter.Decision route(SemanticRouter router, String question) {
        return router.route(vec(question), question, GraphGrounding.mentionedNodes(question, graph()));
    }

    @Test
    void exactExampleRoutesToItsIntentWithItsArguments() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision d = route(router, "如果 userservice 掛了會影響誰？");
        assertTrue(d.confident, d.toString());
        assertEquals("impact-of", d.intent);
        assertEquals(List.of("impact-of(userservice)"), d.queries.stream().map(GraphQuery::toString).toList());
    }

    @Test
    void zeroArityIntentExpandsToItsQueries() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision d = route(router, "哪些邊沒跑到？");
        assertTrue(d.confident, d.toString());
        assertEquals(List.of("uncovered()", "unobserved-edges()"), d.queries.stream().map(GraphQuery::toString).toList());
    }

    @Test
    void negatedObservedBecomesUncovered() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        // Word overlap pulls this toward "observed-edges"; the negation flips it.
        SemanticRouter.Decision d = route(router, "哪些邊沒有被觀測到？實線的邊有哪些？");
        assertEquals("uncovered", d.intent, d.toString());
    }

    /** 2026-12-08: "not the declared ones" negates "declared", so the question still asks for the observed calls. */
    @Test
    void negationAimedAtDeclaredKeepsObserved() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        assertEquals("observed-edges", route(router, "which calls actually carried traffic, not the declared ones?").intent);
        assertEquals("observed-edges", route(router, "真的有流量的呼叫有哪些？宣告的不算").intent);
        // decide() alone: the embedding put "uncovered" first, the exclusion flips it back.
        Map<String, Double> scores = new LinkedHashMap<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) scores.put(i.name, 0.1);
        scores.put("uncovered", 0.67);
        scores.put("observed-edges", 0.56);
        for (String q : List.of("實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的", "實際流量裡誰真的打過誰 宣告的不算",
                "show me the edges istio actually saw during the run not the declared ones")) {
            SemanticRouter.Decision d = SemanticRouter.decide(scores, q, List.of(), 0.51, 0.10, 0.80);
            assertEquals("observed-edges", d.intent, q + " → " + d);
            assertTrue(d.confident, q);
        }
        // and a plain negation still means uncovered
        scores.put("observed-edges", 0.70);
        scores.put("uncovered", 0.50);
        assertEquals("uncovered", SemanticRouter.decide(scores, "which declared edges were not observed?", List.of(), 0.51, 0.10, 0.80).intent);
        // 2026-12-08, second fix: a negation that lands on something other than the observation does not flip.
        scores.put("observed-edges", 0.63);
        scores.put("uncovered", 0.49);
        SemanticRouter.Decision code = SemanticRouter.decide(scores,
                "show me the calls that realy happened at runtime, not the ones that are just sitting in the code", List.of(), 0.51, 0.10, 0.80);
        assertEquals("observed-edges", code.intent, code.toString());
        assertTrue(code.confident);
        // every negated phrasing of "uncovered" among the router's own examples and the hold-outs' shapes still flips
        for (String q : List.of("哪些邊沒跑到？", "哪些邊沒有被流量覆蓋？", "還有哪些呼叫沒被驅動到？", "流量沒經過哪些邊？", "有宣告但實際跑起來沒半次流量的依賴",
                "load test 跑完還有哪幾條線是沒 cover 到的", "config 寫了卻沒被 traffic 打到的", "宣告的依賴裡哪幾條執行期沒走過",
                "which edges were never observed at runtime?", "what was not exercised by traffic?", "which declared edges have no traffic?",
                "which declared calls never got traffic?", "which declared deps never saw a single request during the run",
                "Which dependencies were never confirmed by runtime traffic?")) {
            assertTrue(SemanticRouter.NEGATED_OBSERVATION.matcher(q).find(), q);
        }
        for (String q : List.of("not the ones that are just sitting in the code", "not the declared ones", "宣告的不算", "只要真的發生過的")) {
            assertFalse(SemanticRouter.NEGATED_OBSERVATION.matcher(q).find(), q);
        }
        assertTrue(SemanticRouter.EXCLUDES_DECLARED.matcher("declared deps don't count").find());
        assertFalse(SemanticRouter.EXCLUDES_DECLARED.matcher("哪些邊是宣告了但沒觀測到的？").find());
        assertFalse(SemanticRouter.EXCLUDES_DECLARED.matcher("which declared calls never got traffic?").find());
    }

    /** 2026-12-08: a request about the report text is vetoed like an edit request, never answered by the router. */
    @Test
    void requestsAboutTheReportTextAreVetoed() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision d = route(router, "這份報告幫我翻成英文");
        assertTrue(d.editLike, d.toString());
        assertFalse(d.confident);
        assertFalse(route(router, "這份報告的限制是什麼？").editLike);
    }

    @Test
    void directionWordsDecideBetweenDependenciesAndDependents() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        // Word overlap alone cannot tell these apart; the question form must.
        assertEquals("dependencies-of", route(router, "frontend 依賴誰？").intent);
        assertEquals("dependencies-of", route(router, "前端依賴誰？").intent);
        assertEquals("dependents-of", route(router, "誰依賴 frontend？").intent);
        assertEquals("dependents-of", route(router, "who calls frontend?").intent);
        assertEquals("dependencies-of", route(router, "what does frontend depend on?").intent);
        assertEquals("dependents-of", route(router, "哪些服務會呼叫 userservice？").intent);
    }

    @Test
    void namedNodesAreMaskedToThePlaceholdersTheExamplesUse() {
        DependencyGraph g = graph();
        g.addNode("accounts-db", DependencyGraph.KIND_DB);
        g.addNode("istio-ingressgateway", DependencyGraph.KIND_GATEWAY);
        List<DependencyGraph.Node> named = GraphGrounding.mentionedNodes("frontend 到 accounts-db 中間經過哪些服務", g);
        assertEquals("X 到 Y 中間經過哪些服務", GraphGrounding.maskMentions("frontend 到 accounts-db 中間經過哪些服務", named));
        assertEquals("X 依賴誰？", GraphGrounding.maskMentions("前端依賴誰？", GraphGrounding.mentionedNodes("前端依賴誰？", g)));
        assertEquals("who sits behind the X?", GraphGrounding.maskMentions("who sits behind the Gateway?",
                GraphGrounding.mentionedNodes("who sits behind the Gateway?", g)));
        assertEquals("plain", GraphGrounding.maskMentions("plain", List.of()));
    }

    @Test
    void routeQuestionEmbedsTheMaskedFormAndMatchesThePlaceholderExamples() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        DependencyGraph g = graph();
        String q = "frontend 依賴哪些服務？";
        List<DependencyGraph.Node> named = GraphGrounding.mentionedNodes(q, g);
        // The raw vector would be diluted by the id; the masked one is an exact example.
        SemanticRouter.Decision d = router.routeQuestion(q, vec(q), named);
        assertEquals("dependencies-of", d.intent);
        assertTrue(d.score > 0.99, d.toString());
        assertEquals(List.of("dependencies-of(frontend)"), d.queries.stream().map(GraphQuery::toString).toList());
    }

    @Test
    void nodeIntentWithoutANamedNodeIsNotConfident() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision d = route(router, "如果登入服務掛了會影響誰？");
        assertEquals("impact-of", d.intent);
        assertFalse(d.confident, "no node to put in impact-of(...); the model planner may resolve it");
        assertTrue(d.queries.isEmpty());
    }

    @Test
    void pathNeedsTwoNodes() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision two = route(router, "frontend 怎麼連到 ledgerwriter？");
        assertEquals(List.of("path(frontend, ledgerwriter)"), two.queries.stream().map(GraphQuery::toString).toList());
        SemanticRouter.Decision one = route(router, "frontend 怎麼連到 Y？");
        assertFalse(one.confident);
    }

    @Test
    void aboutReportSkipsThePlannerWithNoQueries() {
        SemanticRouter router = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision d = route(router, "這份報告有查過叢集嗎？");
        assertTrue(d.confident, d.toString());
        assertTrue(d.skipLlm);
        assertTrue(d.queries.isEmpty());
    }

    @Test
    void lowScoreOrThinMarginIsNotConfident() {
        // A threshold no cosine can reach: even an exact example is "unsure".
        SemanticRouter strict = new SemanticRouter(FAKE, 1.01, 0.5, 1.5);
        SemanticRouter.Decision d = route(strict, "哪些邊沒跑到？");
        assertFalse(d.confident);
        assertFalse(d.skipLlm);

        // Reachable threshold but an impossible margin: an exact match still fails on ambiguity.
        SemanticRouter thin = new SemanticRouter(FAKE, 0.3, 1.5, 1.5);
        assertFalse(route(thin, "哪些邊沒跑到？").confident);

        SemanticRouter none = new SemanticRouter(FAKE, 0.3, 0.0, 0.9);
        SemanticRouter.Decision unrelated = route(none, "zzzz qqqq");
        assertFalse(unrelated.confident);
    }

    @Test
    void unavailableEmbedderNeverRoutes() {
        SemanticRouter router = new SemanticRouter(texts -> null);
        assertFalse(router.ensureIndexed());
        SemanticRouter.Decision d = router.route(new double[]{1, 0}, "哪些邊沒跑到？", List.of());
        assertFalse(d.confident);
        assertEquals("none", d.intent);
    }
}
