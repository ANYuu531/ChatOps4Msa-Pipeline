package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.CodeGraphMerger;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Which routes the entry URL can actually reach, worked out without an LLM.
 *
 * The traffic generator sends every request to one place, the entry URL. Whether a
 * path exists there is a fact two sources already hold: the runtime observation says
 * which workload the ingress gateway reaches (the entry service), and the code
 * extraction says which service's source declares which route. Joining the two gives
 * the entry service's own routes, and for any other route, the service that owns it.
 *
 * It is used twice: as a section of the generation prompt, so the generator picks
 * among routes that exist at the entry instead of among every endpoint in the
 * repository; and to annotate a 404 in the execution report with the service that
 * does own the path and the entry service's routes it could have used.
 *
 * Nothing is blocked. An API gateway forwards paths its own source never declares, so
 * a path that is "not the entry service's" can still be right; the request is sent and
 * only a 404 that came back gets the note. Before the first round of traffic the entry
 * service is not observed yet and this says nothing.
 */
public final class EntryRoutes {

    private static final Set<String> HTTP_METHODS = Set.of("GET", "POST", "PUT", "DELETE", "PATCH");

    /** One declared route: the verb as the source wrote it (may be empty), the path and where it is. */
    public record Route(String verb, String path, String ref, String file, int line, String handler,
                        Map<String, Set<String>> inputs, Set<String> reaches) {
        /** The request fields its handler reads, by where it reads them: "form: a, b; args: c". */
        String showInputs() {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Set<String>> e : inputs.entrySet()) {
                parts.add(e.getKey() + ": " + String.join(", ", e.getValue()));
            }
            return String.join("; ", parts);
        }

        String show() {
            // The verb as an HTTP method where the source's word says one (get, PostMapping);
            // a method-agnostic declaration (route, RequestMapping, Path) shows the path alone.
            String v = verb == null ? "" : verb.replaceFirst("(?i)mapping$", "").toUpperCase();
            return (HTTP_METHODS.contains(v) ? v + " " : "") + path;
        }
    }

    /** The workloads the ingress gateway was observed calling. */
    public final Set<String> entryServices = new LinkedHashSet<>();
    /** Declared routes by owning service, in extraction order. */
    public final Map<String, List<Route>> routesByService = new LinkedHashMap<>();

    private EntryRoutes() {
    }

    /**
     * @param runtimeGraph  the graph built from the Istio request series (entry edge included)
     * @param codeEdgesJson the extraction rows, {@code {edges:[{section,fields,file,line}]}}
     * @param repoName      the repository, for the file-ownership rules
     */
    public static EntryRoutes of(DependencyGraph runtimeGraph, String codeEdgesJson, String repoName) {
        EntryRoutes out = new EntryRoutes();
        if (runtimeGraph != null) {
            for (DependencyGraph.Edge e : runtimeGraph.getEdges()) {
                if (!e.runtimeObserved) continue;
                DependencyGraph.Node source = runtimeGraph.findNode(e.source);
                if (source != null && DependencyGraph.KIND_GATEWAY.equals(source.kind)) out.entryServices.add(e.target);
            }
        }
        JSONArray edges;
        try {
            edges = new JSONObject(codeEdgesJson == null || codeEdgesJson.isBlank() ? "{}" : codeEdgesJson)
                    .optJSONArray("edges");
        } catch (Exception e) {
            edges = null;
        }
        if (edges == null) return out;
        Function<String, String> owner = CodeGraphMerger.fileOwners(null, codeEdgesJson, repoName);
        for (int i = 0; i < edges.length(); i++) {
            JSONObject row = edges.optJSONObject(i);
            if (row == null || !"http-server".equals(row.optString("section"))) continue;
            JSONObject fields = row.optJSONObject("fields");
            String path = fields == null ? "" : fields.optString("path", "").trim();
            if (!path.startsWith("/")) continue;
            String file = row.optString("file", "");
            String service = owner.apply(file);
            if (service == null || service.isBlank()) continue;
            int line = row.optInt("line", -1);
            Route route = new Route(fields.optString("verb", ""), path, line > 0 ? file + ":" + line : file,
                    file, line, fields.optString("handler", "").trim(), new LinkedHashMap<>(), new LinkedHashSet<>());
            out.routesByService.computeIfAbsent(service, k -> new ArrayList<>()).add(route);
        }
        // Which route a request field belongs to. A route registered with a named handler
        // (mux.HandleFunc("/cart", svc.addToCart)) owns what that function reads, in any
        // file of the same service. Otherwise the handler's body follows its declaration
        // (a decorator, an annotation, an inline callback), so the field belongs to the
        // route declared closest above it in the same file.
        for (int i = 0; i < edges.length(); i++) {
            JSONObject row = edges.optJSONObject(i);
            if (row == null || !"http-input".equals(row.optString("section"))) continue;
            JSONObject fields = row.optJSONObject("fields");
            String name = fields == null ? "" : fields.optString("name", "").trim();
            if (name.isEmpty()) continue;
            String file = row.optString("file", "");
            int line = row.optInt("line", -1);
            String fn = fields.optString("fn", "").trim();
            String service = owner.apply(file);
            List<Route> owners = new ArrayList<>();
            if (!fn.isEmpty() && service != null) {
                for (Route r : out.routesByService.getOrDefault(service, List.of())) {
                    if (fn.equals(r.handler())) owners.add(r);
                }
            }
            if (owners.isEmpty()) {
                Route nearest = null;
                for (List<Route> list : out.routesByService.values()) {
                    for (Route r : list) {
                        if (!r.file().equals(file) || r.line() <= 0 || r.line() > line) continue;
                        if (nearest == null || r.line() > nearest.line()) nearest = r;
                    }
                }
                // A route that names its handler has no body below it: what follows it in
                // the file belongs to some other function.
                if (nearest != null && nearest.handler().isEmpty()) owners.add(nearest);
            }
            String as = fields.optString("as", "").trim();
            for (Route r : owners) {
                Set<String> names = r.inputs().computeIfAbsent(fields.optString("source", "request"), k -> new LinkedHashSet<>());
                // The plain name gives way to the name with its use; never both.
                if (as.isEmpty()) {
                    if (names.stream().noneMatch(n -> n.startsWith(name + " (as "))) names.add(name);
                } else {
                    names.remove(name);
                    names.add(name + " (as " + as + ")");
                }
            }
        }
        // Which outbound address a route's handler reaches, read from its source by
        // RouteReach: "file:line" of the row an edge of the graph was drawn from.
        for (int i = 0; i < edges.length(); i++) {
            JSONObject row = edges.optJSONObject(i);
            if (row == null || !"route-reach".equals(row.optString("section"))) continue;
            JSONObject fields = row.optJSONObject("fields");
            String decl = fields == null ? "" : fields.optString("decl", "");
            if (decl.isEmpty()) continue;
            String file = row.optString("file", "");
            int line = row.optInt("line", -1);
            for (List<Route> list : out.routesByService.values()) {
                for (Route r : list) {
                    if (r.file().equals(file) && r.line() == line) r.reaches().add(file + ":" + decl);
                }
            }
        }
        // One path declared twice (a GET page and its POST handler) is one line: same
        // text, the fields of both.
        for (List<Route> list : out.routesByService.values()) {
            Map<String, Route> byText = new LinkedHashMap<>();
            for (Route r : list) {
                Route first = byText.putIfAbsent(r.show(), r);
                if (first == null) continue;
                for (Map.Entry<String, Set<String>> e : r.inputs().entrySet()) {
                    first.inputs().computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>()).addAll(e.getValue());
                }
                first.reaches().addAll(r.reaches());
            }
            list.clear();
            list.addAll(byText.values());
        }
        return out;
    }

    /** True when both halves are known: an observed entry service and routes read from its source. */
    public boolean known() {
        return !entryRoutes().isEmpty();
    }

    /** The routes declared in the source of the entry service(s). */
    public List<Route> entryRoutes() {
        List<Route> out = new ArrayList<>();
        for (String s : entryServices) out.addAll(routesByService.getOrDefault(s, List.of()));
        return out;
    }

    /** The service that declares this path when no entry service does; null otherwise. */
    public String wrongService(String path) {
        if (!known() || path == null) return null;
        for (Route r : entryRoutes()) if (matches(r.path(), path)) return null;
        for (Map.Entry<String, List<Route>> e : routesByService.entrySet()) {
            if (entryServices.contains(e.getKey())) continue;
            for (Route r : e.getValue()) if (matches(r.path(), path)) return e.getKey();
        }
        return null;
    }

    /**
     * A declared path against a concrete one, segment by segment. A segment written as a
     * parameter in any framework's notation ({@code {id}}, {@code <id>}, {@code <int:id>},
     * {@code :id}) matches any one segment; a trailing {@code *} matches the rest.
     */
    static boolean matches(String declared, String actual) {
        String[] d = segments(declared), a = segments(actual);
        for (int i = 0; i < d.length; i++) {
            if (d[i].endsWith("*")) return true;
            if (i >= a.length) return false;
            boolean parameter = d[i].startsWith("{") || d[i].startsWith("<") || d[i].startsWith(":");
            if (!parameter && !d[i].equals(a[i])) return false;
        }
        return d.length == a.length;
    }

    private static String[] segments(String path) {
        String p = path == null ? "" : path;
        int q = p.indexOf('?');
        if (q >= 0) p = p.substring(0, q);
        p = p.replaceAll("^/+|/+$", "");
        return p.isEmpty() ? new String[0] : p.split("/+");
    }

    /** The path of a request URL as the runner sent it, relative to the entry URL's own path. */
    static String pathOf(String url, String entryUrl) {
        try {
            String path = URI.create(url).getPath();
            String base = URI.create(entryUrl).getPath();
            if (base != null && base.length() > 1 && path != null && path.startsWith(base)) {
                path = path.substring(base.replaceAll("/+$", "").length());
            }
            return path == null || path.isEmpty() ? "/" : path;
        } catch (Exception e) {
            return null;
        }
    }

    /** True when a route of the entry service reads form-encoded fields: a server-rendered application. */
    boolean readsForms() {
        for (Route r : entryRoutes()) if (r.inputs().containsKey("form")) return true;
        return false;
    }

    private static final java.util.regex.Pattern CODE_REF = java.util.regex.Pattern.compile("^(?:code:\\s*)?(.+):(\\d+)$");

    /** The routes of a service whose handlers reach a line one of these edges was drawn from. */
    private List<Route> routesCausing(String service, DependencyGraph.Edge edge) {
        List<Route> out = new ArrayList<>();
        if (edge == null) return out;
        Set<String> refs = new LinkedHashSet<>();
        for (String ref : edge.provenanceRefs) {
            java.util.regex.Matcher m = CODE_REF.matcher(ref == null ? "" : ref.trim());
            if (m.matches()) refs.add(m.group(1).trim() + ":" + m.group(2));
        }
        for (Route r : routesByService.getOrDefault(service, List.of())) {
            for (String reach : r.reaches()) {
                if (refs.contains(reach)) {
                    out.add(r);
                    break;
                }
            }
        }
        return out;
    }

    private static DependencyGraph.Edge edgeOf(DependencyGraph graph, String source, String target) {
        for (DependencyGraph.Edge e : graph.getEdges()) {
            if (e.source.equals(source) && e.target.equals(target)) return e;
        }
        return null;
    }

    private static String list(List<Route> routes) {
        List<String> shown = new ArrayList<>();
        for (Route r : routes) shown.add(r.show());
        return String.join(", ", shown);
    }

    /**
     * For each edge still unobserved, the request that makes it happen, as far as the
     * source says: the routes of the calling service whose handlers reach the call
     * ({@code RouteReach}), and when the caller is not the entry service, the entry routes
     * that call into it, hop by hop. Empty when nothing was found for any edge.
     *
     * @param merged    the graph with the code edges merged in (their provenance references
     *                  are the lines the reach rows point at)
     * @param uncovered the edges still without runtime traffic, as "source -> target"
     */
    public String causes(DependencyGraph merged, java.util.Collection<String> uncovered) {
        if (!known() || merged == null || uncovered == null) return "";
        List<String> lines = new ArrayList<>();
        for (String text : uncovered) {
            String[] ends = text.split("\\s*->\\s*");
            if (ends.length != 2) continue;
            String source = ends[0].trim(), target = ends[1].trim();
            List<Route> own = routesCausing(source, edgeOf(merged, source, target));
            if (entryServices.contains(source)) {
                if (own.isEmpty()) continue;
                lines.add("- " + text + ": " + source + " makes this call while handling " + list(own)
                        + ". Send " + (own.size() == 1 ? "that route" : "one of those routes") + ".");
                continue;
            }
            // The caller is behind the entry service: the entry routes that call into it.
            List<String> path = pathFromEntry(merged, source);
            List<String> hops = new ArrayList<>();
            boolean complete = path != null;
            if (path != null) {
                for (int i = 0; i + 1 < path.size(); i++) {
                    List<Route> via = routesCausing(path.get(i), edgeOf(merged, path.get(i), path.get(i + 1)));
                    if (via.isEmpty()) {
                        complete = false;
                        break;
                    }
                    hops.add(path.get(i) + " calls " + path.get(i + 1) + " while handling "
                            + list(via));
                }
            }
            if (own.isEmpty() && (!complete || hops.isEmpty())) continue;
            StringBuilder sb = new StringBuilder("- " + text + ": ");
            sb.append(own.isEmpty()
                    ? "which of " + source + "'s routes makes this call was not found in its source"
                    : source + " makes this call while handling its own " + list(own));
            sb.append(". ").append(source).append(" is not at the entry URL");
            if (complete && !hops.isEmpty()) {
                sb.append("; it is reached like this: ").append(String.join("; then ", hops))
                        .append(". So send that entry route, with values the whole chain accepts.");
            } else {
                sb.append("; which entry route calls into it was not found in the source.");
            }
            lines.add(sb.toString());
        }
        if (lines.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("How each missing edge is caused (read from the source: the handler of the route "
                + "contains the call, in the same file). The fields each entry route reads are listed "
                + "with the routes below:\n");
        for (String line : lines) sb.append(line).append('\n');
        sb.append("A listed route contains the call, but may make it only for some inputs (a check "
                + "before the call, a branch). If the route was already sent and the edge still did not "
                + "appear, the request was rejected or took the other branch: change its VALUES, using "
                + "what each field is read as, not its path. An edge not listed here was not found "
                + "this way and is left to you.\n");
        return sb.toString();
    }

    /** The services from an entry service to this one along the graph's edges, shortest first; null when unreachable. */
    private List<String> pathFromEntry(DependencyGraph graph, String to) {
        Map<String, String> cameFrom = new LinkedHashMap<>();
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        for (String entry : entryServices) {
            cameFrom.put(entry, null);
            queue.add(entry);
        }
        while (!queue.isEmpty()) {
            String at = queue.poll();
            if (at.equals(to)) {
                java.util.LinkedList<String> path = new java.util.LinkedList<>();
                for (String s2 = at; s2 != null; s2 = cameFrom.get(s2)) path.addFirst(s2);
                return path;
            }
            for (DependencyGraph.Edge e : graph.getEdges()) {
                if (e.source.equals(at) && !cameFrom.containsKey(e.target)) {
                    cameFrom.put(e.target, at);
                    queue.add(e.target);
                }
            }
        }
        return null;
    }

    /** The prompt section; empty when the entry service or its routes are not known. */
    public String render() {
        if (!known()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Entry service (the workload the ingress was observed reaching): ")
                .append(String.join(", ", entryServices)).append('\n');
        sb.append("Routes its own source declares. These exist at the entry URL:\n");
        for (Route r : entryRoutes()) {
            sb.append("- ").append(r.show()).append("  [").append(r.ref()).append("]");
            if (!r.inputs().isEmpty()) sb.append("  handler reads ").append(r.showInputs());
            sb.append('\n');
        }
        sb.append("Where a route lists what its handler reads, those are the field names its source "
                + "takes from the request (form = form-encoded body, args = query string, json = JSON "
                + "body). Send exactly those names; a missing one is answered with 400. "
                + "\"name (as x)\" means the handler stores that field in a variable called x: "
                + "x is what the value is used for, whatever the field is called. A field that is NOT "
                + "in a route's list is not read by it: do not send one and do not ask the user for one "
                + "(a token, a hidden form field). Such a field is removed before sending.\n");
        if (readsForms()) {
            sb.append("Routes above read form fields, so this entry service takes form posts like a web "
                    + "application: send its own routes, with a form-encoded body where a route reads "
                    + "form fields. A form post is normally answered with a redirect, and a login with a "
                    + "session cookie rather than a JSON body: do not capture a token from such a "
                    + "response; the cookie jar carries the session to the later steps.\n");
        }
        sb.append("Routes declared by OTHER services. They exist on that service, not at the entry URL, "
                + "unless the Istio routing forwards a prefix to it; to cross an edge into one of these "
                + "services, send the entry route whose handler calls it:\n");
        for (Map.Entry<String, List<Route>> e : routesByService.entrySet()) {
            if (entryServices.contains(e.getKey())) continue;
            List<String> shown = new ArrayList<>();
            for (Route r : e.getValue()) shown.add(r.show());
            sb.append("- ").append(e.getKey()).append(": ").append(String.join(", ", shown)).append('\n');
        }
        return sb.toString();
    }

    /**
     * The report section naming every 404 that was a path another service owns; empty
     * when there is none (or nothing is known).
     */
    public String annotate(TrafficRunner.RunReport report, String entryUrl) {
        if (!known() || report == null) return "";
        List<String> lines = new ArrayList<>();
        for (TrafficRunner.StepResult step : report.steps) {
            if (step.status != 404 || step.unreachable || step.awaitingValue) continue;
            String path = pathOf(step.url, entryUrl);
            String service = wrongService(path);
            if (service == null) continue;
            String line = "- " + step.method + " " + path + " is declared by " + service + ", not by "
                    + String.join("/", entryServices) + ". Do not send it again.";
            if (!lines.contains(line)) lines.add(line);
        }
        StringBuilder sb = new StringBuilder();
        if (!lines.isEmpty()) {
            sb.append("\n## Sent to the wrong service (computed, not a guess)\n");
            for (String line : lines) sb.append(line).append('\n');
            List<String> own = new ArrayList<>();
            for (Route r : entryRoutes()) own.add(r.show());
            sb.append("The entry URL only serves: ").append(String.join(", ", own)).append(".\n")
                    .append("Replace each step above with the entry route whose handler makes that call.\n");
        }
        // A 400 from an entry route whose handler's fields are known: say which fields.
        List<String> rejected = new ArrayList<>();
        for (TrafficRunner.StepResult step : report.steps) {
            if (step.status != 400 || step.unreachable || step.awaitingValue) continue;
            String path = pathOf(step.url, entryUrl);
            for (Route r : entryRoutes()) {
                if (path == null || !matches(r.path(), path) || r.inputs().isEmpty()) continue;
                String line = "- " + step.method + " " + path + " answered 400. Its handler reads "
                        + r.showInputs() + "  [" + r.ref() + "]";
                if (!rejected.contains(line)) rejected.add(line);
            }
        }
        if (!rejected.isEmpty()) {
            sb.append("\n## Rejected by the route (the fields its source reads)\n");
            for (String line : rejected) sb.append(line).append('\n');
            sb.append("Send every field the handler reads, under exactly these names and in the body "
                    + "kind shown (form = form-encoded). A field whose value you do not have is asked "
                    + "of the user (rule 10a), not left out.\n");
        }
        return sb.toString();
    }
}
