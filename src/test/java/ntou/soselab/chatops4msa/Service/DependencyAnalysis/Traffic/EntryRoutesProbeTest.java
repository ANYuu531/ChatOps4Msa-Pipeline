package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.ConfigExtractor;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.DetectedStack;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.EdgeLedger;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.ServiceRootScanner;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.StackDetector;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.TreeSitterExtractor;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.RuntimeGraphBuilder;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

/**
 * Prints the entry-route section for a real checkout:
 * {@code -Dprobe.repo=/path/to/checkout -Dprobe.entry=frontend [-Dprobe.repo-name=owner/repo]}.
 * The runtime entry edge is stood in for by one ingress series to {@code probe.entry}.
 */
class EntryRoutesProbeTest {

    @Test
    void entryRoutesOnLocalRepo() {
        String repoPath = System.getProperty("probe.repo");
        String entry = System.getProperty("probe.entry");
        Assumptions.assumeTrue(repoPath != null && entry != null, "set -Dprobe.repo and -Dprobe.entry");
        Path root = Path.of(repoPath);
        EdgeLedger ledger = new EdgeLedger();
        ledger.setRepo(System.getProperty("probe.repo-name", repoPath));
        TreeSitterExtractor treeSitter = new TreeSitterExtractor();
        for (DetectedStack s : new StackDetector().detect(root)) {
            if (treeSitter.supports(s.language)) treeSitter.extract(root, s, ledger);
        }
        new ConfigExtractor().extract(root, ledger);
        new ServiceRootScanner().scan(root, ledger);

        String istio = "{\"status\":\"success\",\"data\":{\"result\":[{\"metric\":{\"source_workload\":"
                + "\"istio-ingressgateway\",\"destination_workload\":\"" + entry + "\"},\"value\":[0,\"1\"]}]}}";
        DependencyGraph runtime = RuntimeGraphBuilder.fromIstioRequests(istio, "probe");
        EntryRoutes routes = EntryRoutes.of(runtime, ledger.toJson().toString(),
                System.getProperty("probe.repo-name", repoPath));
        System.out.println("\n================ ENTRY ROUTES ================");
        System.out.println(routes.known() ? routes.render() : "(not known: entry service has no declared routes)");
        // Every code edge between services counts as missing here: nothing but the entry edge was "observed".
        DependencyGraph code = new DependencyGraph("probe");
        ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.CodeGraphMerger.merge(code,
                ledger.toJson().toString(), System.getProperty("probe.repo-name", repoPath));
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (DependencyGraph.Edge e : code.getEdges()) missing.add(e.source + " -> " + e.target);
        System.out.println("================ HOW EACH EDGE IS CAUSED (" + missing.size() + " code edges) ================");
        System.out.println(routes.causes(code, missing));
        for (String p : System.getProperty("probe.paths", "").split(",")) {
            if (!p.isBlank()) System.out.println(p + " -> wrong service: " + routes.wrongService(p.trim()));
        }
    }
}
