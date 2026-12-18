package ntou.soselab.chatops4msa.Entity.ToolkitFunction;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.DependencyAnalysisStateStore;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic.AskItem;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic.TrafficRunner;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic.EntryRoutes;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic.ScenarioCheck;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.RuntimeGraphBuilder;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic.TrafficScenario;
import ntou.soselab.chatops4msa.Service.DiscordService.UserContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Drives traffic through the system so Istio can observe its dependency edges.
 *
 * Istio only records an edge once a real request has crossed it, so the quality
 * of the dependency graph is bounded by how much of the system the traffic
 * actually exercises. This runs a generated (or user-supplied) journey rather
 * than a single smoke request against the front page.
 */
@Component
public class TrafficToolkit extends ToolkitFunction {

    private final TrafficRunner trafficRunner;
    private final DependencyAnalysisStateStore stateStore;

    @Autowired
    public TrafficToolkit(TrafficRunner trafficRunner,
                          DependencyAnalysisStateStore stateStore) {
        this.trafficRunner = trafficRunner;
        this.stateStore = stateStore;
    }

    /**
     * @param scenario_json a Postman Collection v2.1 (LLM-generated or user-supplied);
     *                      prose and ```json fences around it are tolerated
     * @param entry_url     ingress entry point, or 'none' to skip
     * @param repeats       how many passes over the collection
     * @return an execution report, which is fed back into the next round of
     *         collection generation when coverage is still incomplete
     */
    public String toolkitTrafficRun(String scenario_json, String entry_url, String repeats) {
        if (entry_url == null || entry_url.isBlank() || "none".equalsIgnoreCase(entry_url.trim())
                || !(entry_url.startsWith("http://") || entry_url.startsWith("https://"))) {
            return "# Traffic Execution Report\n\n"
                    + "Traffic was NOT driven: no usable entry_url was provided (got: " + entry_url + ").\n"
                    + "Istio can only observe a dependency after a real request crosses it, so any edge "
                    + "not already exercised will be missing from the runtime observations.\n"
                    + "Drive traffic manually, then resume.";
        }

        TrafficScenario scenario;
        try {
            scenario = TrafficScenario.parse(scenario_json);
        } catch (Exception e) {
            return "# Traffic Execution Report\n\n"
                    + "Traffic was NOT driven: the Postman collection could not be parsed ("
                    + e.getMessage() + ").\n"
                    + "No requests were sent, so no new runtime observation was produced.";
        }

        int passes;
        try {
            passes = Math.max(1, Math.min(5, Integer.parseInt(repeats.trim())));
        } catch (Exception e) {
            passes = 2;
        }

        String userId = UserContextHolder.getUserId();
        boolean haveUser = userId != null && !userId.isBlank();

        // Tier 3: bind whatever the user has already answered in this run, so a value
        // is asked for once and every later round just uses it. What is still
        // unanswered stays an ask — the runner holds those requests back.
        if (haveUser) {
            scenario.applySuppliedValues(AskItem.valuesFromJson(
                    stateStore.getStage(userId, DependencyAnalysisStateStore.STAGE_USER_VALUES)));
        }

        // What the entry URL serves, when a round of traffic has already shown which
        // workload the ingress reaches. Used before sending (ScenarioCheck) and after
        // (the 404 / 400 notes).
        EntryRoutes entryRoutes = null;
        if (haveUser) {
            DependencyAnalysisStateStore.State state = stateStore.get(userId);
            if (state != null) {
                entryRoutes = EntryRoutes.of(
                        RuntimeGraphBuilder.fromIstioRequests(
                                state.stage(DependencyAnalysisStateStore.STAGE_TRAFFIC_RAW), state.namespace),
                        state.stage(DependencyAnalysisStateStore.STAGE_CODE_EDGES), state.repoName);
            }
            // Settled by facts rather than by the next generation round: a value the
            // operator said does not exist, and a value asked for a field the route's
            // handler does not read. Neither holds a request back any more.
            ScenarioCheck.apply(scenario, entryRoutes, entry_url.trim(), AskItem.declinedFromJson(
                    stateStore.getStage(userId, DependencyAnalysisStateStore.STAGE_DECLINED_ASKS)));
        }

        TrafficRunner.RunReport report = trafficRunner.run(scenario, entry_url.trim(), passes);
        String rendered = report.render(entry_url.trim(), passes);
        // A 404 on a path another service declares gets named as such, with the entry
        // service's own routes: the generic note above did not stop the generator
        // from sending the same backend path round after round.
        if (entryRoutes != null) rendered += entryRoutes.annotate(report, entry_url.trim());

        if (haveUser) {
            // Kept so a resume can show what was already tried and refine it,
            // instead of regenerating the same ineffective journey.
            stateStore.putStage(userId, DependencyAnalysisStateStore.STAGE_TRAFFIC_SCENARIO, scenario_json);
            stateStore.putStage(userId, DependencyAnalysisStateStore.STAGE_TRAFFIC_REPORT, rendered);
            // What the user is about to be asked for (empty when the generator needed
            // nothing), which is what the ask button renders.
            stateStore.putStage(userId, DependencyAnalysisStateStore.STAGE_PENDING_ASKS,
                    AskItem.toJson(scenario.asks));
        }
        return rendered;
    }

    /** The scenario used on the previous run, so it can be refined rather than reinvented. */
    public String toolkitTrafficLastScenario() {
        String userId = UserContextHolder.getUserId();
        if (userId == null || userId.isBlank()) return "";
        return stateStore.getStage(userId, DependencyAnalysisStateStore.STAGE_TRAFFIC_SCENARIO);
    }

    /** The result of the previous run, so the next scenario can react to what failed. */
    public String toolkitTrafficLastReport() {
        String userId = UserContextHolder.getUserId();
        if (userId == null || userId.isBlank()) return "";
        return stateStore.getStage(userId, DependencyAnalysisStateStore.STAGE_TRAFFIC_REPORT);
    }
}
