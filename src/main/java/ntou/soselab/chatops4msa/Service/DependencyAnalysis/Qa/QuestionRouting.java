package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;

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
    /** The second opinion on a marginal route; {@code null} when the route was not marginal or the band is zero. */
    public final QuestionRefiner.Opinion opinion;
    /**
     * A confident subgraph route right after a partial graph: it may be an edit of that
     * graph ("加上 contacts" names one node and would draw contacts alone), and only the
     * planner, which is shown the previous seeds, can tell an edit from a new request.
     */
    public final boolean mayEditPartialGraph;

    QuestionRouting(SemanticRouter.Decision router, SemanticRouter.Decision decision, QuestionRefiner.Result refined,
                    QuestionRefiner.Opinion opinion, boolean mayEditPartialGraph) {
        this.router = router;
        this.decision = decision;
        this.refined = refined;
        this.opinion = opinion;
        this.mayEditPartialGraph = mayEditPartialGraph;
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
     */
    public static QuestionRouting decide(SemanticRouter router, QuestionRefiner refiner, String question, double[] routingVector,
                                         List<DependencyGraph.Node> mentioned, String previousQuestion, String lastPlan) {
        SemanticRouter.Decision routed = routingVector == null ? null : router.route(routingVector, question, mentioned);
        boolean afterPartialGraph = lastPlan != null && lastPlan.contains("subgraph(");
        boolean mayEdit = routed != null && routed.confident && "subgraph".equals(routed.intent) && afterPartialGraph;
        if (refiner == null || !refinerTakes(previousQuestion)) return new QuestionRouting(routed, routed, null, null, mayEdit);
        // Unsure: let the model reword the question towards the nearest examples and route the rewording.
        if (QuestionRefiner.applies(routed, routingVector)) {
            QuestionRefiner.Result refined = refiner.refine(question, routingVector, mentioned);
            return new QuestionRouting(routed, refined.accepted ? refined.rerouted : routed, refined, null, mayEdit);
        }
        // Confident but only just: the same rewording as a second reading (off while the band is zero).
        if (routed != null && refiner.marginal(routed)) {
            return new QuestionRouting(routed, routed, null, refiner.secondOpinion(question, routingVector, mentioned, routed), mayEdit);
        }
        return new QuestionRouting(routed, routed, null, null, mayEdit);
    }

    /** A disagreeing second opinion: two readings differ, the planner decides. */
    public boolean overruled() {
        return opinion != null && opinion.verdict == QuestionRefiner.Verdict.DISAGREE;
    }

    /** The router's queries are run; otherwise the planner is asked. */
    public boolean byRouter() {
        return decision != null && decision.confident && !mayEditPartialGraph && !overruled();
    }

    public boolean rewritten() {
        return refined != null && refined.accepted;
    }

    /** One line for a report: what the refiner did to this question. */
    public String describe() {
        if (rewritten()) return "rewritten: \"" + refined.rewrite + "\" → " + decision;
        if (refined != null) return "rewording rejected (" + refined.reason + ") → planner";
        if (opinion != null) return "second opinion " + opinion.verdict + (overruled() ? " → planner" : " → route stands");
        return byRouter() ? "untouched (confident, outside the band)" : "untouched (the step does not apply) → planner";
    }
}
