package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One operation of the graph-query DSL: an operator from a fixed catalogue and its
 * validated arguments.
 *
 * This is the A2 design from the 8/14 report — NL → structured query → deterministic
 * execution → the model phrases the result. The model's only job on this side is to
 * pick operators and name nodes; everything it names is validated here against the
 * graph before anything runs, so a hallucinated service cannot produce a query, let
 * alone an answer.
 */
public final class GraphQuery {

    /** The catalogue: operator → number of arguments (node ids, except {@code edges-of-type}). */
    public static final Map<String, Integer> OPS = new java.util.LinkedHashMap<>();

    /** Arity marker for an operator taking 1..{@link #MAX_SEEDS} node ids. */
    public static final int VARIADIC = -1;
    /** Seeds of one partial graph: a flow is a handful of services, not the system. */
    public static final int MAX_SEEDS = 8;

    static {
        OPS.put("dependencies-of", 1);   // direct outgoing edges of X
        OPS.put("dependents-of", 1);     // direct incoming edges of X
        OPS.put("impact-of", 1);         // transitive dependents of X ("what breaks if X fails")
        OPS.put("startup-needs", 1);     // transitive dependencies of X ("what must run before X")
        OPS.put("path", 2);              // shortest directed path X -> Y (and Y -> X)
        OPS.put("edges-of-type", 1);     // sync-http | db | async | external
        OPS.put("db-users", 0);          // every service -> database edge, with the confidence level
        OPS.put("observed-edges", 0);    // edges Istio saw at runtime
        OPS.put("unobserved-edges", 0);  // edges declared (code/doc) but never observed
        OPS.put("uncovered", 0);         // the coverage analyser's uncovered business edges
        OPS.put("mentioned-only", 0);    // edges with no usage signal (dotted)
        OPS.put("undeployed", 0);        // nodes referenced but not running in the cluster
        OPS.put("deploy-order", 0);      // start-up order implied by the tiers
        OPS.put("externals", 0);         // external hosts and who calls them
        OPS.put("async", 0);             // broker relationships
        OPS.put("subgraph", VARIADIC);   // the part of the graph around 1..MAX_SEEDS nodes, drawn as a picture
        OPS.put("add-edge", 2);          // a request to ADD the edge source -> target (opens the edit dialogue)
        OPS.put("add-node", 1);          // a request to ADD a node (opens the edit dialogue)
        OPS.put("remove-edge", 2);       // a request to REMOVE the edge source -> target (opens the edit dialogue)
    }

    /**
     * The operators that change the graph rather than read it. They are not run by
     * {@link GraphQueryEngine}; they open {@link GraphEditDialogue}. Their arguments are
     * the operator's own spellings — a node being added is not on the graph yet, and a
     * name that is close to one is resolved by asking, not here.
     */
    public static final java.util.Set<String> EDIT_OPS = java.util.Set.of("add-edge", "add-node", "remove-edge");

    static final List<String> EDGE_TYPES = List.of("sync-http", "db", "async", "external");

    public final String op;
    public final List<String> args;

    GraphQuery(String op, List<String> args) {
        this.op = op;
        this.args = List.copyOf(args);
    }

    public boolean isEdit() {
        return EDIT_OPS.contains(op);
    }

    @Override
    public String toString() {
        return op + "(" + String.join(", ", args) + ")";
    }

    /**
     * Parses the model's plan — a JSON array of {@code {"op": ..., "args": [...]}} —
     * keeping only queries whose operator is in the catalogue and whose arguments
     * resolve to nodes of {@code graph} (or to an edge type, for {@code edges-of-type}).
     * Markdown fences and prose around the array are tolerated; anything unparseable
     * yields an empty list, never an exception.
     */
    /**
     * Parses queries as the thread stores them — {@code [dependencies-of(frontend), uncovered()]},
     * the {@link #toString} form of a list — validated against {@code graph} like a model's
     * plan. Anything that does not read as a query is skipped.
     */
    public static List<GraphQuery> parseStored(String stored, DependencyGraph graph) {
        if (stored == null || stored.isBlank() || graph == null) return new ArrayList<>();
        JSONArray array = new JSONArray();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([a-z][a-z-]*)\\(([^()]*)\\)").matcher(stored);
        while (m.find()) {
            JSONArray args = new JSONArray();
            for (String a : m.group(2).split(",")) if (!a.isBlank()) args.put(a.trim());
            array.put(new JSONObject().put("op", m.group(1)).put("args", args));
        }
        return parse(array.toString(), graph);
    }

    public static List<GraphQuery> parse(String response, DependencyGraph graph) {
        List<GraphQuery> out = new ArrayList<>();
        if (response == null || graph == null) return out;
        int start = response.indexOf('[');
        int end = response.lastIndexOf(']');
        if (start < 0 || end <= start) return out;
        JSONArray array;
        try {
            array = new JSONArray(response.substring(start, end + 1));
        } catch (Exception e) {
            return out;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) continue;
            GraphQuery query = validate(item.optString("op", ""), item.optJSONArray("args"), graph);
            if (query != null && !out.contains(query)) out.add(query);
        }
        return out;
    }

    private static GraphQuery validate(String rawOp, JSONArray rawArgs, DependencyGraph graph) {
        String op = rawOp == null ? "" : rawOp.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        Integer arity = OPS.get(op);
        if (arity == null) return null;
        List<String> args = new ArrayList<>();
        if (rawArgs != null) for (int i = 0; i < rawArgs.length(); i++) args.add(rawArgs.optString(i, "").trim());
        if (EDIT_OPS.contains(op)) return editRequest(op, args);
        args.removeIf(String::isBlank);
        if (arity == VARIADIC) return seeds(op, args, graph);
        if (args.size() != arity) return null;

        List<String> resolved = new ArrayList<>();
        for (String arg : args) {
            String value = "edges-of-type".equals(op) ? edgeType(arg) : resolveNode(arg, graph);
            if (value == null) return null;
            resolved.add(value);
        }
        if ("path".equals(op) && resolved.get(0).equals(resolved.get(1))) return null;
        return new GraphQuery(op, resolved);
    }

    /**
     * A seed list is validated per seed rather than all-or-nothing: the model naming
     * seven real services and one it made up still describes the flow, and the made-up
     * one is dropped here, before anything is drawn. No seed left means no query.
     */
    private static GraphQuery seeds(String op, List<String> args, DependencyGraph graph) {
        List<String> resolved = new ArrayList<>();
        for (String arg : args) {
            String id = resolveNode(arg, graph);
            if (id != null && !resolved.contains(id)) resolved.add(id);
            if (resolved.size() == MAX_SEEDS) break;
        }
        return resolved.isEmpty() ? null : new GraphQuery(op, resolved);
    }

    /**
     * An edit request keeps the names as written, cleaned of quoting. {@code add-edge} and
     * {@code remove-edge} may leave the source blank ("add a line to postgres"): the
     * dialogue asks for it.
     */
    private static GraphQuery editRequest(String op, List<String> raw) {
        List<String> args = new ArrayList<>();
        for (String a : raw) {
            String name = a.replaceAll("^[`'\"]+|[`'\"]+$", "").trim();
            if (name.length() > 80) return null;
            args.add(name);
        }
        if ("add-node".equals(op)) {
            args.removeIf(String::isBlank);
            return args.size() == 1 ? new GraphQuery(op, args) : null;
        }
        if (args.size() == 1) args.add(0, "");
        if (args.size() != 2 || args.get(1).isBlank()) return null;
        return new GraphQuery(op, args);
    }

    private static String edgeType(String arg) {
        String t = arg.toLowerCase(Locale.ROOT).replace('_', '-');
        if (t.equals("http") || t.equals("sync")) t = "sync-http";
        if (t.equals("database")) t = "db";
        if (t.equals("queue") || t.equals("broker")) t = "async";
        return EDGE_TYPES.contains(t) ? t : null;
    }

    /** The node id the argument names: exact, then case-insensitive, then a loose spelling. Null if none. */
    static String resolveNode(String arg, DependencyGraph graph) {
        for (DependencyGraph.Node n : graph.getNodes()) if (n.id.equals(arg)) return n.id;
        String lower = arg.toLowerCase(Locale.ROOT);
        for (DependencyGraph.Node n : graph.getNodes()) if (n.id.toLowerCase(Locale.ROOT).equals(lower)) return n.id;
        List<DependencyGraph.Node> named = GraphGrounding.mentionedNodes(arg, graph);
        return named.size() == 1 ? named.get(0).id : null;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof GraphQuery q && q.op.equals(op) && q.args.equals(args);
    }

    @Override
    public int hashCode() {
        return op.hashCode() * 31 + args.hashCode();
    }
}
