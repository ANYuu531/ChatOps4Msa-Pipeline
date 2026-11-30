package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;

import java.util.ArrayList;
import java.util.List;

/**
 * Who turns a question into graph queries: the semantic router, the router after the
 * question was reworded, or the model planner.
 *
 * This is the one place that decides it. {@link ReportQaService#respond} calls it, and so
 * do the experiments — until 2026-11-29 they replayed the decision from a copy in the test
 * code, and every change to the thread's behaviour had to be made twice.
 */
public final class QuestionRouting {

    /** The thresholds alone; {@code null} when the question has no vector. */
    public final SemanticRouter.Decision router;
    /** What answers when {@link #byRouter()}: the rerouted rewording when one was accepted, else {@link #router}. */
    public final SemanticRouter.Decision decision;
    /** The rewording tried on an unsure question; {@code null} when the step did not run. */
    public final QuestionRefiner.Result refined;
    /**
     * A confident subgraph route right after a partial graph: it may be an edit of that
     * graph ("加上 contacts" names one node and would draw contacts alone), and only the
     * planner, which is shown the previous seeds, can tell an edit from a new request.
     */
    public final boolean mayEditPartialGraph;
    /**
     * The previous question's queries, run again beside a confident whole-system route on a
     * follow-up ("那有連到叢集外面的嗎？" after "frontend 會呼叫哪些服務？"): the route alone lists
     * the whole system, the question meant the part the previous answer listed, and the
     * answer model can only narrow it down when it is handed both. Empty otherwise.
     */
    public final List<GraphQuery> carried;

    QuestionRouting(SemanticRouter.Decision router, SemanticRouter.Decision decision, QuestionRefiner.Result refined,
                    boolean mayEditPartialGraph) {
        this(router, decision, refined, mayEditPartialGraph, List.of());
    }

    QuestionRouting(SemanticRouter.Decision router, SemanticRouter.Decision decision, QuestionRefiner.Result refined,
                    boolean mayEditPartialGraph, List<GraphQuery> carried) {
        this.router = router;
        this.decision = decision;
        this.refined = refined;
        this.mayEditPartialGraph = mayEditPartialGraph;
        this.carried = carried;
    }

    /**
     * Whether the question refiner has a say: on the first question of a thread only.
     *
     * The refiner reads a question alone, and a follow-up read alone is a different
     * question: "那跟 accounts-db 呢？" after a question about a path was reworded to "誰會呼叫
     * accounts-db？", accepted, and answered (1 of 16 follow-ups on 11/28, and again on 11/29
     * with the same-meaning judge shown the previous question — it caught one such rewording
     * and passed this one). The planner is shown the previous turn and got all 16 right, so
     * from the second question on it decides whatever the router is not sure of, as before
     * the refiner existed.
     */
    public static boolean refinerTakes(String previousQuestion) {
        return previousQuestion == null || previousQuestion.isBlank();
    }

    /**
     * @param refiner          {@code null} when the refiner is off (or for the pipeline as it was before it)
     * @param routingVector    {@link SemanticRouter#routingVector}; {@code null} when embeddings are off
     * @param previousQuestion the thread's previous question; blank on the first one
     * @param lastPlan         the queries the previous question ran, as stored; blank when none
     * @param graph            the graph the thread is about, to re-validate {@code lastPlan}; {@code null} when there is no previous turn
     */
    public static QuestionRouting decide(SemanticRouter router, QuestionRefiner refiner, String question, double[] routingVector,
                                         List<DependencyGraph.Node> mentioned, String previousQuestion, String lastPlan, DependencyGraph graph) {
        SemanticRouter.Decision routed = routingVector == null ? null : router.route(routingVector, question, mentioned);
        boolean afterPartialGraph = lastPlan != null && lastPlan.contains("subgraph(");
        boolean mayEdit = routed != null && routed.confident && "subgraph".equals(routed.intent) && afterPartialGraph;
        if (!refinerTakes(previousQuestion)) {
            // A follow-up. A confident whole-system route ("那有連到叢集外面的嗎？") may mean the part
            // the previous answer listed; the previous question's node queries are run again
            // beside it, so the answer can be narrowed down. The refiner is not asked (see refinerTakes).
            List<GraphQuery> carried = scopeOf(routed, lastPlan, graph);
            SemanticRouter.Decision decision = routed;
            if (!carried.isEmpty()) {
                List<GraphQuery> all = new ArrayList<>(routed.queries);
                for (GraphQuery q : carried) if (!all.contains(q)) all.add(q);
                decision = routed.withQueries(all);
            }
            return new QuestionRouting(routed, decision, null, mayEdit, carried);
        }
        if (refiner == null) return new QuestionRouting(routed, routed, null, mayEdit);
        // Unsure: let the model reword the question towards the nearest examples and route the rewording.
        if (QuestionRefiner.applies(routed, routingVector)) {
            QuestionRefiner.Result refined = refiner.refine(question, routingVector, mentioned);
            return new QuestionRouting(routed, refined.accepted ? refined.rerouted : routed, refined, mayEdit);
        }
        return new QuestionRouting(routed, routed, null, mayEdit);
    }

    /**
     * The previous turn's queries worth running again beside a confident whole-system route on
     * a follow-up: the ones that name nodes (a previous whole-system list would only add a second
     * list) and are not a picture or an edit. Empty when the route is not that kind, or when the
     * previous plan is blank or no longer valid on the graph.
     *
     * Why: the router reads the follow-up alone. "那有連到叢集外面的嗎？" after "frontend 會呼叫哪些服務？"
     * routes to externals at 0.69 and the planner is never asked; the whole-system list is also
     * all the query language can express (4 such follow-ups on 11/29, all answered whole-system).
     * Running the previous node query again costs no call and hands the answer model both lists.
     */
    static List<GraphQuery> scopeOf(SemanticRouter.Decision routed, String lastPlan, DependencyGraph graph) {
        if (routed == null || !routed.confident || routed.skipLlm || routed.queries.isEmpty() || graph == null) return List.of();
        for (GraphQuery q : routed.queries) if (!q.args.isEmpty()) return List.of();   // not a whole-system list
        List<GraphQuery> out = new ArrayList<>();
        for (GraphQuery q : GraphQuery.parseStored(lastPlan, graph)) {
            if (!q.args.isEmpty() && !q.isEdit() && !"subgraph".equals(q.op) && !"edges-of-type".equals(q.op)) out.add(q);
        }
        return out;
    }

    /** The router's queries are run; otherwise the planner is asked. */
    public boolean byRouter() {
        return decision != null && decision.confident && !mayEditPartialGraph;
    }

    public boolean rewritten() {
        return refined != null && refined.accepted;
    }

    /** One line for a report: what the refiner did to this question. */
    public String describe() {
        if (rewritten()) return "rewritten: \"" + refined.rewrite + "\" → " + decision;
        if (refined != null) return "rewording rejected (" + refined.reason + ") → planner";
        if (!carried.isEmpty()) return "untouched (confident) + the previous question's " + carried;
        return byRouter() ? "untouched (confident)" : "untouched (the step does not apply) → planner";
    }
}
