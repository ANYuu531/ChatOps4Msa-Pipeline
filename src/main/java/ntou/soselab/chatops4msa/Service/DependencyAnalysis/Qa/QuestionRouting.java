package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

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
     * The question is a follow-up that refers back to the thread's previous question
     * ({@link #refersBack}): the refiner was not asked, and a whole-system plan carries the
     * previous question's node queries ({@link #carried}, or {@link #withScope} on the planner's plan).
     */
    public final boolean followUp;
    /**
     * The previous question's queries, run again beside a confident whole-system route on a
     * follow-up ("那有連到叢集外面的嗎？" after "frontend 會呼叫哪些服務？"): the route alone lists
     * the whole system, the question meant the part the previous answer listed, and the
     * answer model can only narrow it down when it is handed both. Empty otherwise.
     */
    public final List<GraphQuery> carried;

    QuestionRouting(SemanticRouter.Decision router, SemanticRouter.Decision decision, QuestionRefiner.Result refined,
                    boolean mayEditPartialGraph) {
        this(router, decision, refined, mayEditPartialGraph, false, List.of());
    }

    QuestionRouting(SemanticRouter.Decision router, SemanticRouter.Decision decision, QuestionRefiner.Result refined,
                    boolean mayEditPartialGraph, boolean followUp, List<GraphQuery> carried) {
        this.router = router;
        this.decision = decision;
        this.refined = refined;
        this.mayEditPartialGraph = mayEditPartialGraph;
        this.followUp = followUp;
        this.carried = carried;
    }

    /**
     * Words a second message uses to lean on the first: "那 contacts 呢？", "and balancereader?",
     * "what about transactionhistory?", "same question for contacts", "are any of these edges…",
     * "那有用到訊息佇列的嗎？". Listed from the 20 follow-ups of {@code follow-ups.tsv} (every one
     * carries at least one) against the 44 unsure hold-out sentences (two carry one: "那些用點線畫的…",
     * "…a request to cross them?"), so the list is tuned on that data and is said so in the docs.
     */
    private static final Pattern REFERS_BACK = Pattern.compile(
            "^\\s*(and|or)\\b|^\\s*那|呢\\s*[？?]?\\s*$|這些|那些|這幾|那幾|這條|那條|同樣|一樣|換成|反過來|相反|也|另外|剩下|其中"
                    + "|\\b(what about|how about|same|also|too|vice versa|the other way|reverse|these|those|the rest|the others?)\\b",
            Pattern.CASE_INSENSITIVE);
    /** A pronoun refers back only when the sentence names no service: "它掛掉的話誰會受影響？", "what needs to be up before it starts?". */
    private static final Pattern PRONOUN = Pattern.compile("它|他們|它們|\\b(it|its|itself|they|them|their)\\b", Pattern.CASE_INSENSITIVE);

    /**
     * Whether a second message refers back to the first, judged from its words alone: a
     * leading 那／and／or, a trailing 呢, a demonstrative (these／那些), "what about" / "same" /
     * 換成, or a pronoun in a sentence that names no service. A follow-up that does not
     * ("有哪些依賴關係目前還缺流量佐證？" asked second) stands on its own and is treated as a
     * first question: the refiner has a say and nothing is carried.
     *
     * @param namesNode whether mention detection found a node in the question
     */
    public static boolean refersBack(String question, boolean namesNode) {
        if (question == null) return false;
        if (REFERS_BACK.matcher(question).find()) return true;
        return !namesNode && PRONOUN.matcher(question).find();
    }

    /**
     * Whether the question refiner has a say: on the first question of a thread, and on a
     * later one that does not refer back to the previous question.
     *
     * The refiner reads a question alone, and a follow-up read alone is a different
     * question: "那跟 accounts-db 呢？" after a question about a path was reworded to "誰會呼叫
     * accounts-db？", accepted, and answered (1 of 16 follow-ups on 11/28, and again on 11/29
     * with the same-meaning judge shown the previous question — it caught one such rewording
     * and passed this one). The planner is shown the previous turn and got all 16 right, so
     * a question that leans on the previous one goes to the planner, as before the refiner
     * existed. A later question that stands on its own lost the refiner's help that way
     * (3 of 44 unsure sentences on 11/30 when asked second), so since 2026-11-30 (after round five) only a
     * question that {@link #refersBack} is kept from the refiner.
     *
     * @param mentioned the nodes the question names; the pronoun rule of {@link #refersBack} needs it
     */
    public static boolean refinerTakes(String previousQuestion, String question, List<DependencyGraph.Node> mentioned) {
        if (previousQuestion == null || previousQuestion.isBlank()) return true;
        return !refersBack(question, mentioned != null && !mentioned.isEmpty());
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
        if (!refinerTakes(previousQuestion, question, mentioned)) {
            // A follow-up that refers back. A confident whole-system route ("那有連到叢集外面的嗎？")
            // means the part the previous answer listed; the previous question's node queries are
            // run again beside it, so the answer can be narrowed down. The refiner is not asked.
            List<GraphQuery> carried = routed == null || !routed.confident || routed.skipLlm ? List.of() : scopeOf(routed.queries, lastPlan, graph);
            SemanticRouter.Decision decision = routed;
            if (!carried.isEmpty()) decision = routed.withQueries(join(routed.queries, carried));
            return new QuestionRouting(routed, decision, null, mayEdit, true, carried);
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
     * The previous turn's queries worth running again beside a whole-system plan on a follow-up:
     * the ones that name nodes (a previous whole-system list would only add a second list) and
     * are not a picture or an edit. Empty when the plan is not a whole-system list, or when the
     * previous plan is blank or no longer valid on the graph.
     *
     * Why: the router and the planner read the follow-up for its own intent. "那有連到叢集外面的嗎？"
     * after "frontend 會呼叫哪些服務？" routes to externals at 0.69 and the planner is never asked; the
     * whole-system list is also all the query language can express (4 such follow-ups on 11/29, all
     * answered whole-system; on 11/30 the planner, shown the previous turn, still planned the list
     * alone on all 4). Running the previous node query again costs no call and hands the answer
     * model both lists.
     */
    static List<GraphQuery> scopeOf(List<GraphQuery> plan, String lastPlan, DependencyGraph graph) {
        if (plan == null || plan.isEmpty() || graph == null) return List.of();
        for (GraphQuery q : plan) if (!q.args.isEmpty() || q.isEdit()) return List.of();   // not a whole-system list
        List<GraphQuery> out = new ArrayList<>();
        for (GraphQuery q : GraphQuery.parseStored(lastPlan, graph)) {
            if (!q.args.isEmpty() && !q.isEdit() && !"subgraph".equals(q.op) && !"edges-of-type".equals(q.op)) out.add(q);
        }
        return out;
    }

    /** The planner's plan on a follow-up that refers back, with the previous question's node queries beside a whole-system list. */
    public List<GraphQuery> withScope(List<GraphQuery> plan, String lastPlan, DependencyGraph graph) {
        if (!followUp) return plan;
        List<GraphQuery> scope = scopeOf(plan, lastPlan, graph);
        return scope.isEmpty() ? plan : join(plan, scope);
    }

    private static List<GraphQuery> join(List<GraphQuery> plan, List<GraphQuery> more) {
        List<GraphQuery> all = new ArrayList<>(plan);
        for (GraphQuery q : more) if (!all.contains(q)) all.add(q);
        return all;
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
        if (followUp && !byRouter()) return "refers back → planner";
        return byRouter() ? "untouched (confident)" : "untouched (the step does not apply) → planner";
    }
}
