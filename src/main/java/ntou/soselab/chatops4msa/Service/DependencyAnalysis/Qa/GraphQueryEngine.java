package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.CoverageAnalyzer;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.GraphLayerAssigner;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.SubgraphExtractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Executes {@link GraphQuery} operations on a {@link DependencyGraph} and writes the
 * result as Markdown for the model to phrase.
 *
 * Every operator is a lookup or a traversal; none consults the model. Where a
 * deterministic answer already exists elsewhere in the tool it is reused rather than
 * re-derived: {@code uncovered} is the {@link CoverageAnalyzer}'s own list, so the
 * thread can never disagree with the coverage message posted beside the report, and
 * {@code deploy-order} comes from the same tiers {@code GraphLayerAssigner} drew.
 */
public final class GraphQueryEngine {

    private GraphQueryEngine() {
    }

    /** All queries, each under its own heading; empty string for no queries. */
    public static String execute(DependencyGraph graph, List<GraphQuery> queries) {
        if (graph == null || queries == null || queries.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (GraphQuery q : queries) {
            sb.append("### Query: ").append(q).append('\n');
            sb.append(execute(graph, q)).append('\n');
        }
        return sb.toString();
    }

    /**
     * A result with more entries than this is long. An entry is one "- " line, about a
     * hundred characters for an edge, and a chat message holds 1900: past fifteen the
     * list no longer fits one message, and in the 2026-11-27 re-run the model, asked to
     * be concise, named a quarter of a 66-edge result in one answer and nine tenths in
     * another. A long result is therefore delivered by the tool, whole, as a file — the
     * model is told so and only characterises it.
     */
    public static final int LONG_RESULT_ENTRIES = 15;
    public static final String ATTACHMENT_NAME = "query-results.md";

    static int entries(String result) {
        int n = 0;
        for (String line : result.split("\n")) if (line.startsWith("- ")) n++;
        return n;
    }

    /** The queries whose result is long. A subgraph is not one: it is delivered as a picture. */
    public static List<GraphQuery> longQueries(DependencyGraph graph, List<GraphQuery> queries) {
        List<GraphQuery> out = new ArrayList<>();
        if (graph == null || queries == null) return out;
        for (GraphQuery q : queries) {
            if (!"subgraph".equals(q.op) && entries(execute(graph, q)) > LONG_RESULT_ENTRIES) out.add(q);
        }
        return out;
    }

    /**
     * Up to this many entries the reply still spells every one (as {@code source -> target},
     * the evidence stays in the file): thirty short lines fit a message, and a reader should
     * not have to open a file for a list that does. Past it the reply characterises the
     * result and gives examples. The file is attached either way — on 2026-11-28 a 19-edge
     * result was listed whole in one reply and half in another, so completeness is never
     * left to the reply alone.
     */
    public static final int LIST_IN_REPLY_ENTRIES = 30;

    private static final java.util.regex.Pattern EDGE = java.util.regex.Pattern.compile("([\\w.:/-]+) -> ([\\w.:/-]+)");

    /** The edges a result lists, as "source -> target"; empty for a result that is not a list of edges. */
    static java.util.Set<String> edgesListed(String result) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (String line : result.split("\n")) {
            if (!line.startsWith("- ")) continue;
            java.util.regex.Matcher m = EDGE.matcher(line);
            if (m.find()) out.add(m.group(1) + " -> " + m.group(2));
        }
        return out;
    }

    /**
     * The long queries whose list is not already given by another one. "Which edges have
     * no traffic?" runs uncovered() and unobserved-edges(); on a static run the first lists
     * a part of what the second lists (17 of 19 on Bank of Anthos), and the file would hold
     * those edges twice. The smaller list is the one dropped, wherever it stands in the plan.
     */
    static List<GraphQuery> distinctLongQueries(DependencyGraph graph, List<GraphQuery> queries) {
        List<GraphQuery> longOnes = longQueries(graph, queries);
        List<java.util.Set<String>> listed = new ArrayList<>();
        for (GraphQuery q : longOnes) listed.add(edgesListed(execute(graph, q)));
        List<GraphQuery> out = new ArrayList<>();
        for (int i = 0; i < longOnes.size(); i++) {
            boolean repeated = false;
            for (int j = 0; j < longOnes.size() && !repeated; j++) {
                if (j == i || listed.get(i).isEmpty() || !listed.get(j).containsAll(listed.get(i))) continue;
                // covered by another list: a larger one wherever it stands, an equal one only when it comes first
                repeated = listed.get(j).size() > listed.get(i).size() || j < i;
            }
            if (!repeated) out.add(longOnes.get(i));
        }
        return out;
    }

    /** The complete result of every long query, as the file the thread receives; empty when none is long. */
    public static String attachment(DependencyGraph graph, List<GraphQuery> queries) {
        List<GraphQuery> longOnes = longQueries(graph, queries);
        List<GraphQuery> distinct = distinctLongQueries(graph, queries);
        StringBuilder sb = new StringBuilder(execute(graph, distinct));
        for (GraphQuery q : longOnes) {
            if (!distinct.contains(q)) sb.append("### Query: ").append(q).append("\nThese edges are all in another list of this file; not repeated.\n\n");
        }
        return sb.toString();
    }

    /** What the model is told about the file, placed right under the query results; empty when none is long. */
    public static String attachmentNote(DependencyGraph graph, List<GraphQuery> queries) {
        List<GraphQuery> longOnes = distinctLongQueries(graph, queries);
        if (longOnes.isEmpty()) return "";
        List<String> listed = new ArrayList<>(), sampled = new ArrayList<>();
        for (GraphQuery q : longOnes) {
            int n = entries(execute(graph, q));
            (n <= LIST_IN_REPLY_ENTRIES ? listed : sampled).add(q + " (" + n + " entries)");
        }
        StringBuilder sb = new StringBuilder("### Delivery of long results\n");
        sb.append("The tool attaches the COMPLETE result of ").append(String.join(", ", listed.isEmpty() ? sampled : listed));
        if (!listed.isEmpty() && !sampled.isEmpty()) sb.append(" and of ").append(String.join(", ", sampled));
        sb.append(" to the thread as the file `").append(ATTACHMENT_NAME).append("`, right after your reply. ");
        if (!listed.isEmpty()) {
            sb.append("For ").append(String.join(", ", listed)).append(": state the exact count and list EVERY entry in your reply, one ")
                    .append("short line each (`source -> target`, with its type when the entries differ in type), leaving out none; do not ")
                    .append("copy the confidence, provenance or evidence text, and say that the attached file has those details. ");
        }
        if (!sampled.isEmpty()) {
            sb.append("For ").append(String.join(", ", sampled)).append(": do not try to list every entry: state the exact count, say ")
                    .append("what the entries have in common, show at most ten of them as examples spread over different services, and ")
                    .append("say that the complete list is in the attached file. Never present the examples as the whole result. ");
        }
        return sb.append("\n\n").toString();
    }

    static String execute(DependencyGraph graph, GraphQuery q) {
        switch (q.op) {
            case "dependencies-of": return edges(graph, e -> e.source.equals(q.args.get(0)), q.args.get(0) + " depends on nothing (no outgoing edge)");
            case "dependents-of": return edges(graph, e -> e.target.equals(q.args.get(0)), "nothing depends on " + q.args.get(0) + " (no incoming edge)");
            case "impact-of": return closure(graph, q.args.get(0), false);
            case "startup-needs": return closure(graph, q.args.get(0), true);
            case "path": return path(graph, q.args.get(0), q.args.get(1));
            case "edges-of-type": return edges(graph, e -> q.args.get(0).equals(e.type == null ? "sync-http" : e.type), "no edge of type " + q.args.get(0));
            case "db-users": return edges(graph, e -> isKind(graph, e.target, DependencyGraph.KIND_DB), "no service -> database edge in the graph");
            case "observed-edges": return edges(graph, e -> e.runtimeObserved, "no edge was observed at runtime (a greenfield run has none by design)");
            case "unobserved-edges": return edges(graph, e -> !e.runtimeObserved, "every edge was observed at runtime");
            case "uncovered": return uncovered(graph);
            case "mentioned-only": return edges(graph, e -> DependencyGraph.CONF_INFERRED.equals(e.confidence), "no edge is mentioned-only; every edge has a usage signal");
            case "undeployed": return undeployed(graph);
            case "deploy-order": return deployOrder(graph);
            case "externals": return edges(graph, e -> isKind(graph, e.target, DependencyGraph.KIND_EXTERNAL), "no external host in the graph");
            case "async": return edges(graph, e -> isKind(graph, e.target, DependencyGraph.KIND_QUEUE) || "async".equals(e.type), "no broker relationship in the graph");
            case "subgraph": return subgraph(graph, q.args);
            default: return "(unknown operator)\n";
        }
    }

    /**
     * The partial graph as text, for the model to describe the picture the thread
     * receives beside the answer. Why each node is in it is stated, because the seeds
     * are a selection made for this question and the rest follows from rules — the
     * reader should be able to tell the two apart and ask for a different selection.
     */
    private static String subgraph(DependencyGraph graph, List<String> seeds) {
        SubgraphExtractor.Result r = SubgraphExtractor.extract(graph, seeds);
        if (r.isEmpty()) return "- none of the requested nodes is in the graph\n";
        StringBuilder sb = new StringBuilder();
        sb.append("Partial graph of ").append(r.graph.getNodes().size()).append(" node(s) and ")
                .append(r.graph.getEdges().size()).append(" edge(s); the tool attaches it to the thread as a picture.\n");
        sb.append("- seeds, selected for this question (the graph stores no flow labels): ")
                .append(String.join(", ", r.seeds)).append('\n');
        if (!r.connectors.isEmpty()) {
            sb.append("- added because they lie on a path between seeds: ").append(String.join(", ", r.connectors)).append('\n');
        }
        if (!r.neighbours.isEmpty()) {
            sb.append("- added as one-hop neighbours of a seed: ").append(String.join(", ", r.neighbours)).append('\n');
        }
        if (!r.omitted.isEmpty()) {
            sb.append("- left out to keep the picture within ").append(SubgraphExtractor.MAX_NODES)
                    .append(" nodes: ").append(String.join(", ", r.omitted)).append('\n');
        }
        if (r.graph.getEdges().isEmpty()) {
            sb.append("- no edge: the seeds are connected neither to each other nor to any neighbour\n");
            return sb.toString();
        }
        sb.append("Edges in the partial graph:\n");
        for (DependencyGraph.Edge e : r.graph.getEdges()) sb.append("- ").append(GraphGrounding.edgeLine(r.graph, e)).append('\n');
        return sb.toString();
    }

    private interface EdgeFilter {
        boolean test(DependencyGraph.Edge e);
    }

    private static String edges(DependencyGraph graph, EdgeFilter filter, String noneText) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (DependencyGraph.Edge e : graph.getEdges()) {
            if (!filter.test(e)) continue;
            sb.append("- ").append(GraphGrounding.edgeLine(graph, e)).append('\n');
            n++;
        }
        if (n == 0) return "- " + noneText + "\n";
        return n + " edge(s):\n" + sb;
    }

    private static String closure(DependencyGraph graph, String node, boolean forward) {
        Map<String, Integer> depth = GraphGrounding.closure(graph, node, forward);
        if (depth.isEmpty()) {
            return forward
                    ? "- " + node + " needs nothing else to start: it has no outgoing edge.\n"
                    : "- nothing transitively depends on " + node + ": it has no incoming edge.\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(depth.size()).append(" node(s), by distance from ").append(node)
                .append(forward ? " (what it needs, nearest first):\n" : " (what it impacts, nearest first):\n");
        TreeMap<Integer, List<String>> byDepth = new TreeMap<>();
        for (Map.Entry<String, Integer> e : depth.entrySet()) byDepth.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        for (Map.Entry<Integer, List<String>> e : byDepth.entrySet()) {
            sb.append("- depth ").append(e.getKey()).append(": ").append(String.join(", ", e.getValue())).append('\n');
        }
        return sb.toString();
    }

    private static String path(DependencyGraph graph, String a, String b) {
        List<String> ab = GraphGrounding.shortestPath(graph, a, b);
        List<String> ba = GraphGrounding.shortestPath(graph, b, a);
        if (ab == null && ba == null) return "- no directed path between " + a + " and " + b + " in either direction\n";
        StringBuilder sb = new StringBuilder();
        if (ab != null) sb.append("- ").append(String.join(" -> ", ab)).append(" (").append(ab.size() - 1).append(" hop(s))\n");
        else sb.append("- no directed path ").append(a).append(" -> ").append(b).append('\n');
        if (ba != null) sb.append("- ").append(String.join(" -> ", ba)).append(" (").append(ba.size() - 1).append(" hop(s))\n");
        else sb.append("- no directed path ").append(b).append(" -> ").append(a).append('\n');
        return sb.toString();
    }

    private static String uncovered(DependencyGraph graph) {
        CoverageAnalyzer.Report r = CoverageAnalyzer.analyze(graph);
        if (!r.hasEdges()) return "- coverage is not measurable: no scoreable service -> service edge (greenfield, or nothing extracted)\n";
        StringBuilder sb = new StringBuilder();
        if (isGreenfield(graph)) {
            // Nothing was driven and nothing was measured; "0%" would read as a result.
            sb.append("Coverage was NOT measured: this is a greenfield (static) run with no cluster and no traffic. ")
                    .append("Every edge below is declared in code/docs and unverified; they are the targets a runtime run would try to exercise:\n");
            for (String e : r.uncovered) sb.append("- declared, unverified: ").append(e).append('\n');
            if (r.hasDbEdges()) for (String e : r.dbUncovered) sb.append("- declared datastore edge, unverified: ").append(e).append('\n');
            if (r.mentionedOnly > 0) sb.append("- not counted: ").append(r.mentionedOnly).append(" mentioned-only edge(s)\n");
            return sb.toString();
        }
        sb.append("Business edges observed ").append(r.observed).append(" / ").append(r.total).append(" (").append(r.percent()).append("%).\n");
        if (r.uncovered.isEmpty()) sb.append("- every scoreable business edge was exercised\n");
        else for (String e : r.uncovered) sb.append("- uncovered: ").append(e).append('\n');
        if (r.hasDbEdges()) {
            sb.append("Data layer observed ").append(r.dbObserved).append(" / ").append(r.dbTotal).append(" (").append(r.dbPercent()).append("%, TCP connections).\n");
            for (String e : r.dbUncovered) sb.append("- no connection seen: ").append(e).append('\n');
        }
        if (r.mentionedOnly > 0) sb.append("- not scored: ").append(r.mentionedOnly).append(" mentioned-only edge(s)\n");
        return sb.toString();
    }

    private static String undeployed(DependencyGraph graph) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (DependencyGraph.Node node : graph.getNodes()) {
            if (!Boolean.FALSE.equals(node.deployed)) continue;
            sb.append("- ").append(node.id).append(" (").append(node.kind).append("): referenced in code/docs, not running in the cluster\n");
            n++;
        }
        if (n > 0) return n + " node(s):\n" + sb;
        boolean anyKnown = false;
        for (DependencyGraph.Node node : graph.getNodes()) if (node.deployed != null) anyKnown = true;
        if (isGreenfield(graph) || !anyKnown) {
            return "- deployment state is unknown for every node: greenfield (static) run, no cluster was queried\n";
        }
        return "- every referenced workload is deployed\n";
    }

    private static String deployOrder(DependencyGraph graph) {
        boolean layered = false;
        for (DependencyGraph.Node n : graph.getNodes()) if (n.layer != null) layered = true;
        if (!layered) GraphLayerAssigner.assign(graph);

        Map<String, Boolean> touched = new HashMap<>();
        for (DependencyGraph.Edge e : graph.getEdges()) {
            touched.put(e.source, true);
            touched.put(e.target, true);
        }
        TreeMap<Integer, List<String>> tiers = new TreeMap<>();
        List<String> externals = new ArrayList<>();
        for (DependencyGraph.Node n : graph.getNodes()) {
            if (n.layer == null || !touched.containsKey(n.id)) continue;
            // An external host (github.com) is not something this team deploys: it is
            // assumed reachable, not scheduled first.
            if (DependencyGraph.KIND_EXTERNAL.equals(n.kind)) {
                externals.add(n.id);
                continue;
            }
            tiers.computeIfAbsent(n.layer, k -> new ArrayList<>()).add(n.id);
        }
        if (tiers.isEmpty()) return "- no order can be derived: the graph has no edges\n";
        StringBuilder sb = new StringBuilder();
        sb.append("Start deepest tier first, so every service finds what it calls already running:\n");
        int step = 1;
        for (Map.Entry<Integer, List<String>> t : tiers.descendingMap().entrySet()) {
            sb.append("- step ").append(step++).append(" (tier ").append(t.getKey()).append("): ")
                    .append(String.join(", ", t.getValue())).append('\n');
        }
        if (!externals.isEmpty()) {
            sb.append("- external hosts are not deployed here and are assumed reachable: ")
                    .append(String.join(", ", externals)).append('\n');
        }
        sb.append("- derived from call depth in the graph; it is an ordering of hard dependencies, not a measured start-up time\n");
        return sb.toString();
    }

    /**
     * The intersection a follow-up that refers back asks for, computed here and written as a
     * fact: "frontend 會呼叫哪些服務？" → "那有連到叢集外面的嗎？" asks whether any of frontend's
     * callees connects outside, not for the whole system's external edges. The scope is the set
     * of nodes the carried query ({@code dependencies-of(frontend)}) lists, without the node it
     * was asked about; each whole-system result is then filtered to the lines that touch a node
     * of the scope. Rounds five to seven (2026-11-30 to 12-01) told the model which result was
     * the scope — under the results, then as a rule — and it narrowed 1, 3 and 2 of 4 replies,
     * once naming a service that was not in the scope. Code does not. Empty when nothing was
     * carried or the scope has no node.
     */
    public static String scopeBlock(DependencyGraph graph, List<GraphQuery> whole, List<GraphQuery> carried, String previousQuestion) {
        if (graph == null || carried == null || carried.isEmpty() || whole == null) return "";
        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        for (DependencyGraph.Node n : graph.getNodes()) ids.add(n.id);
        java.util.Set<String> scope = new java.util.LinkedHashSet<>();
        for (GraphQuery q : carried) {
            for (String id : nodesListed(execute(graph, q), ids)) if ("path".equals(q.op) || !q.args.contains(id)) scope.add(id);
        }
        if (scope.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("### Scope of this follow-up (computed by code)\n");
        sb.append("This question follows \"").append(previousQuestion == null ? "" : previousQuestion)
                .append("\" and refers back to it. Its scope is the ").append(scope.size()).append(" node(s) the previous question's ")
                .append(carried).append(" lists: ").append(String.join(", ", scope)).append(".\n");
        for (GraphQuery q : whole) {
            if (carried.contains(q) || !q.args.isEmpty() || q.isEdit()) continue;
            String result = execute(graph, q);
            List<String> in = new ArrayList<>();
            int all = 0;
            for (String line : result.split("\n")) {
                if (!line.startsWith("- ")) continue;
                if (nodesListed(line, ids).isEmpty()) continue;   // a "none" line, or a remark
                all++;
                if (!nodesListed(line, scope).isEmpty()) in.add(line);
            }
            if (in.isEmpty()) {
                sb.append("- Within the scope, ").append(q).append(" lists NOTHING: none of ").append(String.join(", ", scope))
                        .append(" is in that result.");
            } else {
                sb.append("- Within the scope, ").append(q).append(" lists ").append(in.size()).append(" entr").append(in.size() == 1 ? "y" : "ies").append(":\n");
                for (String line : in) sb.append("  ").append(line).append('\n');
                sb.setLength(sb.length() - 1);
            }
            int rest = all - in.size();
            sb.append(rest == 0 ? " The rest of the system adds nothing: the whole-system result has no other entry.\n"
                    : " Outside the scope, the whole-system result has " + rest + " more entr" + (rest == 1 ? "y" : "ies") + " (listed under its own heading below).\n");
        }
        return sb.toString();
    }

    /** The node ids of {@code ids} that {@code text} names as whole tokens, in order of appearance. */
    static java.util.Set<String> nodesListed(String text, java.util.Set<String> ids) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[\\w.:/-]+").matcher(text);
        while (m.find()) if (ids.contains(m.group())) out.add(m.group());
        return out;
    }

    /** No namespace = a static run: no cluster was queried, nothing was observed. */
    static boolean isGreenfield(DependencyGraph graph) {
        String ns = graph.getNamespace();
        return ns == null || ns.isBlank() || ns.equalsIgnoreCase("none") || ns.equalsIgnoreCase("greenfield");
    }

    private static boolean isKind(DependencyGraph graph, String id, String kind) {
        for (DependencyGraph.Node n : graph.getNodes()) if (n.id.equals(id)) return kind.equals(n.kind);
        return false;
    }
}
