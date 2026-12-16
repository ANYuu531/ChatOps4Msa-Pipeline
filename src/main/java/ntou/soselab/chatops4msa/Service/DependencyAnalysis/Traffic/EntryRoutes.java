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
    public record Route(String verb, String path, String ref) {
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
            Route route = new Route(fields.optString("verb", ""), path, line > 0 ? file + ":" + line : file);
            List<Route> list = out.routesByService.computeIfAbsent(service, k -> new ArrayList<>());
            if (list.stream().noneMatch(r -> r.show().equals(route.show()))) list.add(route);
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

    /** The prompt section; empty when the entry service or its routes are not known. */
    public String render() {
        if (!known()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Entry service (the workload the ingress was observed reaching): ")
                .append(String.join(", ", entryServices)).append('\n');
        sb.append("Routes its own source declares. These exist at the entry URL:\n");
        for (Route r : entryRoutes()) sb.append("- ").append(r.show()).append("  [").append(r.ref()).append("]\n");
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
        if (lines.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("\n## Sent to the wrong service (computed, not a guess)\n");
        for (String line : lines) sb.append(line).append('\n');
        List<String> own = new ArrayList<>();
        for (Route r : entryRoutes()) own.add(r.show());
        sb.append("The entry URL only serves: ").append(String.join(", ", own)).append(".\n")
                .append("Replace each step above with the entry route whose handler makes that call.\n");
        return sb.toString();
    }
}
