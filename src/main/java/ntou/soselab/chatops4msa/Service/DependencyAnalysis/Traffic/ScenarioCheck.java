package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Checks a generated collection against what is already known, before anything is sent
 * (2026-12-18). The collection is written by an LLM and differs from run to run; two of
 * the ways it differs are settled by facts the program holds, so they are settled here
 * instead of being left to the next generation round:
 *
 * <ul>
 *   <li><b>A value the operator said they do not have.</b> A form submitted with an input
 *       left blank is an answer: there is no such value. The ask is not posted again, and
 *       the field that carried it is taken out of the request, which is then sent.</li>
 *   <li><b>A value asked for a field the route does not read.</b> When the source of the
 *       entry service lists what a route's handler reads from the request, a field outside
 *       that list changes nothing the handler does, so no one needs to supply it. The field
 *       is taken out and the ask is dropped. (The seventh Bank of Anthos run stopped here:
 *       the generator asked for a {@code csrf_token} the application does not have and held
 *       the transfer back for it, round after round.)</li>
 * </ul>
 *
 * Nothing else is changed: a path is never rewritten and a request is never dropped. Each
 * change is one line in {@link TrafficScenario#repairs}, which the execution report shows.
 *
 * <p>Limits: only a field written at the top level of a form or JSON body is recognised; a
 * placeholder in the URL or in a header is left as it is. The second check runs only for a
 * route whose handler's fields were read from the source, and trusts that list: a field the
 * handler reads through a helper the extraction does not follow would be taken out too, and
 * the request would then answer 400 with the fields named in the report.
 */
public final class ScenarioCheck {

    private ScenarioCheck() {
    }

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{([^}]+)}}");

    /**
     * @param routes   what the entry URL serves; may be null or unknown (then only declined values are handled)
     * @param declined variable names the operator left blank when asked
     */
    public static void apply(TrafficScenario scenario, EntryRoutes routes, String entryUrl,
                             Collection<String> declined) {
        if (scenario == null) return;
        Set<String> none = new LinkedHashSet<>(declined == null ? List.of() : declined);
        // A value supplied later wins over an earlier blank.
        none.removeIf(k -> scenario.variables.containsKey(k) && !scenario.variables.get(k).isBlank());

        for (String key : none) {
            boolean asked = scenario.asks.removeIf(a -> a.key.equals(key));
            List<String> where = new ArrayList<>();
            for (TrafficScenario.Step step : scenario.steps) {
                if (!removeFields(step, key).isEmpty()) where.add(label(step));
            }
            if (asked || !where.isEmpty()) {
                scenario.repairs.add("{{" + key + "}}: the operator was asked and has no such value. It is not asked again"
                        + (where.isEmpty() ? "." : "; the field carrying it was removed from " + String.join(", ", where)
                        + " and the request sent without it."));
            }
        }

        if (routes == null || !routes.known()) return;
        for (AskItem ask : new ArrayList<>(scenario.asks)) {
            // Every place the value would go must be a body field of a route whose handler's
            // fields are known and do not include it; one place that cannot be judged keeps the ask.
            boolean judged = false, needed = false;
            List<String> reasons = new ArrayList<>();
            for (TrafficScenario.Step step : scenario.steps) {
                if (!step.send) continue;
                if (references(step.path, ask.key) || step.headers.values().stream().anyMatch(v -> references(v, ask.key))) {
                    needed = true;
                    break;
                }
                if (!references(step.body, ask.key)) continue;
                List<String> fields = fieldsCarrying(step, ask.key);
                EntryRoutes.Route route = routeOf(routes, step, entryUrl);
                Set<String> read = route == null ? Set.of() : readBy(route);
                if (fields.isEmpty() || read.isEmpty()) {
                    needed = true;
                    break;
                }
                for (String field : fields) {
                    if (read.contains(field)) needed = true;
                }
                if (needed) break;
                judged = true;
                reasons.add(step.method + " " + route.path() + " reads " + String.join(", ", read)
                        + ", not " + String.join(", ", fields) + "  [" + route.ref() + "]");
            }
            if (needed || !judged) continue;
            scenario.asks.remove(ask);
            for (TrafficScenario.Step step : scenario.steps) removeFields(step, ask.key);
            scenario.repairs.add("{{" + ask.key + "}} is not asked of the user: " + String.join("; ", reasons)
                    + ". The field was removed and the request is sent without it. Do not add it back.");
        }
    }

    private static String label(TrafficScenario.Step step) {
        return step.method + " " + step.path.replace("{{baseUrl}}", "");
    }

    private static boolean references(String text, String key) {
        return text != null && text.contains("{{" + key + "}}");
    }

    /** The entry route this step is sent to, when its handler's fields are known. */
    private static EntryRoutes.Route routeOf(EntryRoutes routes, TrafficScenario.Step step, String entryUrl) {
        String path = step.path.replace("{{baseUrl}}", "");
        if (path.startsWith("http://") || path.startsWith("https://")) path = EntryRoutes.pathOf(path, entryUrl);
        if (path == null) return null;
        // A path parameter still written as {{id}} is one segment, like the declared {id}.
        path = VARIABLE.matcher(path).replaceAll("x");
        for (EntryRoutes.Route r : routes.entryRoutes()) {
            if (!r.inputs().isEmpty() && EntryRoutes.matches(r.path(), path)) return r;
        }
        return null;
    }

    /** The field names a handler reads, without the "(as x)" note. */
    static Set<String> readBy(EntryRoutes.Route route) {
        Set<String> names = new LinkedHashSet<>();
        for (Set<String> list : route.inputs().values()) {
            for (String n : list) {
                int note = n.indexOf(" (as ");
                names.add(note < 0 ? n : n.substring(0, note));
            }
        }
        return names;
    }

    /** The top-level body fields whose value contains {{key}}; empty when the body is not form or JSON. */
    static List<String> fieldsCarrying(TrafficScenario.Step step, String key) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : fields(step).entrySet()) {
            if (references(e.getValue(), key)) out.add(e.getKey());
        }
        return out;
    }

    private static Map<String, String> fields(TrafficScenario.Step step) {
        Map<String, String> out = new LinkedHashMap<>();
        if (step.body == null) return out;
        if (TrafficScenario.FORM.equals(step.bodyKind)) {
            for (String pair : step.body.split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0) out.put(pair.substring(0, eq), pair.substring(eq + 1));
            }
        } else if (TrafficScenario.JSON.equals(step.bodyKind)) {
            try {
                JSONObject json = new JSONObject(step.body);
                for (String name : json.keySet()) out.put(name, String.valueOf(json.get(name)));
            } catch (Exception e) {
                // An unquoted placeholder ("amount": {{amount}}) is not JSON until substituted.
            }
        }
        return out;
    }

    /** Takes the body fields and headers carrying {{key}} out of a step; returns their names. */
    static List<String> removeFields(TrafficScenario.Step step, String key) {
        List<String> removed = new ArrayList<>();
        if (references(step.body, key)) {
            if (TrafficScenario.FORM.equals(step.bodyKind)) {
                List<String> kept = new ArrayList<>();
                for (String pair : step.body.split("&")) {
                    if (references(pair, key)) removed.add(pair.contains("=") ? pair.substring(0, pair.indexOf('=')) : pair);
                    else kept.add(pair);
                }
                step.body = kept.isEmpty() ? null : String.join("&", kept);
            } else if (TrafficScenario.JSON.equals(step.bodyKind)) {
                try {
                    JSONObject json = new JSONObject(step.body);
                    for (String name : new ArrayList<>(json.keySet())) {
                        if (references(String.valueOf(json.get(name)), key)) {
                            json.remove(name);
                            removed.add(name);
                        }
                    }
                    if (!removed.isEmpty()) step.body = json.toString();
                } catch (Exception e) {
                    // Left as written; the runner reports the unresolved placeholder.
                }
            }
        }
        for (String header : new ArrayList<>(step.headers.keySet())) {
            if (references(step.headers.get(header), key)) {
                step.headers.remove(header);
                removed.add(header + " header");
            }
        }
        return removed;
    }
}
