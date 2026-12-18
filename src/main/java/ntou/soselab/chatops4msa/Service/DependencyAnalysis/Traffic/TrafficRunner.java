package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import com.jayway.jsonpath.JsonPath;
import org.springframework.stereotype.Component;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Executes a TrafficScenario (a Postman Collection v2.1) against the system under
 * analysis, so that Istio can observe the dependency edges those requests trigger.
 *
 * This is our own in-process executor over the JDK's HttpClient, NOT Newman. The
 * collection is a fully standard, Newman-runnable artefact; running it ourselves is
 * a deliberate engineering choice, for four reasons:
 *  - Pod portability: Newman is a Node app, needing either Node in the image or a
 *    sibling container (docker.sock) — the latter is impossible when ChatOps4Msa
 *    runs as a Kubernetes pod with no Docker daemon. This is the same wall that
 *    ruled out a k6 container. A pure JDK HttpClient adds zero runtime.
 *  - Safety: the collection is LLM-generated. Newman executes any embedded JS; we
 *    only interpret a declarative subset (requests + variables + JsonPath capture),
 *    so LLM-authored scripts cannot run arbitrary code against a real cluster.
 *  - This is traffic OBSERVATION, not test assertion: a 4xx/5xx is not a failure,
 *    it still proves the edge into that endpoint. We treat every response as
 *    an observation and emit a "step -> status -> intended edge" report that feeds the
 *    coverage-refinement loop; Newman's pass/fail model has no notion of edges.
 *  - We need full control of a small subset: retry, cookie jar, variable
 *    substitution, UNREACHABLE gap reporting, report truncation, timeouts.
 *
 * A cookie jar is kept across steps, because session-cookie logins (sock-shop) are
 * otherwise impossible to carry through a journey.
 *
 * Requests are NOT expected to all succeed. A 4xx/5xx still proves the edge into
 * the endpoint, and is reported rather than treated as a failure — but note it
 * only proves the FIRST hop: if a service rejects input before calling
 * downstream, the deeper edges still will not appear.
 */
@Component
public class TrafficRunner {

    /** Postman variable reference: {{name}}. */
    private static final Pattern VARIABLE = Pattern.compile("\\{\\{([^}]+)}}");
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final int MAX_STEPS = 60;
    private static final int MAX_BODY_SNIPPET = 400;
    /**
     * How long to wait after driving traffic before the caller queries Prometheus.
     * Istio's Prometheus scrapes on an interval (~15s) and Envoy flushes telemetry
     * with a small lag, so the just-driven requests — the LATEST ones, which are
     * usually the deepest edges — are not yet in istio_requests_total. Without this
     * settle the caller queries too early and those edges are silently dropped from
     * the graph (observed at runtime, but the snapshot missed them). Slightly longer
     * than the default 15s scrape interval so one scrape is guaranteed to have run.
     */
    private static final Duration TELEMETRY_SETTLE = Duration.ofSeconds(20);

    public static class StepResult {
        public String name;
        public String method;
        public String url;
        public int status;
        public String error;
        /** A short snippet of the response body for a 4xx/5xx, so the next round can
         *  read the actual validation error and fix the payload (whitespace-collapsed). */
        public String responseSnippet;
        /** Where the response actually came from when the request was redirected
         *  (path and query, decoded). A form-based app answers a rejected action with a
         *  redirect that carries the reason — /home?msg=Payment failed: … — and the
         *  followed redirect ends in a 200 that looks like success. */
        public String landedOn;
        /** An UNREACHABLE: item — a declared gap, deliberately not sent. */
        public boolean unreachable;
        /** Held back because a value asked of the user has not been answered yet. */
        public boolean awaitingValue;
        public final Map<String, String> captured = new LinkedHashMap<>();
        public String exercises = "";
    }

    public static class RunReport {
        public final List<StepResult> steps = new ArrayList<>();
        public int executed;
        public int transportErrors;
        /** Non-fatal parse problems (skipped items, unsupported captures) surfaced to the user. */
        public final List<String> warnings = new ArrayList<>();
        /** What was changed in the collection before it was sent ({@link ScenarioCheck}). */
        public final List<String> repairs = new ArrayList<>();
        /** Values still awaiting a human (Tier 3); the user is asked for these after the run. */
        public final List<AskItem> pendingAsks = new ArrayList<>();

        /** A plain-text report; it is fed back to the LLM when refining coverage. */
        public String render(String baseUrl, int repeats) {
            StringBuilder sb = new StringBuilder();
            sb.append("# Traffic Execution Report\n\n");
            sb.append("Target: ").append(baseUrl).append('\n');
            sb.append("Steps executed: ").append(executed)
                    .append(" (each repeated ").append(repeats).append("x)\n");
            sb.append("Transport errors (never reached the service): ")
                    .append(transportErrors).append("\n\n");

            if (!warnings.isEmpty()) {
                sb.append("Collection warnings (parsed leniently):\n");
                for (String warning : warnings) sb.append("- ").append(warning).append('\n');
                sb.append('\n');
            }

            // Said before the steps: a field or an ask the generator wrote is gone, and the
            // next round must not put it back.
            if (!repairs.isEmpty()) {
                sb.append("Changed before sending (decided from the source and the operator's answers, "
                        + "not a guess; keep these changes):\n");
                for (String repair : repairs) sb.append("- ").append(repair).append('\n');
                sb.append('\n');
            }

            // Listed so the next generation round knows these are being asked for and
            // does not re-declare them (or fall back to guessing the same value).
            if (!pendingAsks.isEmpty()) {
                sb.append("Values requested from the user this round (do NOT ask again; "
                        + "reference them as {{key}}):\n");
                for (AskItem ask : pendingAsks) {
                    sb.append("- {{").append(ask.key).append("}} — ").append(ask.question).append('\n');
                }
                sb.append('\n');
            }

            for (StepResult step : steps) {
                String label = step.unreachable ? "GAP"
                        : step.awaitingValue ? "WAIT"
                        : step.error != null ? "ERROR" : String.valueOf(step.status);
                sb.append("- [").append(label).append("] ").append(step.method).append(' ').append(step.url);
                if (!step.name.isBlank()) sb.append("  (").append(step.name).append(')');
                sb.append('\n');
                if (!step.exercises.isBlank()) {
                    sb.append(step.unreachable ? "    gap: " : "    intended to exercise: ")
                            .append(step.exercises).append('\n');
                }
                if (step.error != null) {
                    sb.append("    error: ").append(step.error).append('\n');
                }
                if (step.landedOn != null && !step.landedOn.isBlank()) {
                    sb.append("    redirected to: ").append(step.landedOn).append('\n');
                }
                if (step.responseSnippet != null && !step.responseSnippet.isBlank()) {
                    sb.append("    response: ").append(step.responseSnippet).append('\n');
                }
                if (!step.captured.isEmpty()) {
                    sb.append("    captured: ").append(step.captured.keySet()).append('\n');
                }
            }

            sb.append("\n## How to read this\n");
            sb.append("- A 4xx/5xx still proves a request reached that endpoint, so the edge INTO it "
                    + "is observed. It does NOT prove the endpoint's downstream calls happened: a "
                    + "service that rejects the input before calling downstream produces no deeper edge.\n");
            sb.append("- A transport error means the request never arrived; that step produced no "
                    + "observation at all.\n");
            sb.append("- A `redirected to:` line is where the request ended up, as the server sent it. "
                    + "Its status is the status of THAT page, not of the action: read the path and query "
                    + "for the outcome the application reports (a message, an error, a return to the form).\n");
            sb.append("- A `response:` line is a snippet of a 4xx/5xx body — it usually names the "
                    + "missing/invalid field. Use it to CORRECT that request's payload next round, "
                    + "not to drop the step.\n");
            sb.append("- A 401/403 on a step that comes AFTER a login step is NOT a payload "
                    + "problem: the login did not actually succeed, so there is no session. Fix "
                    + "the LOGIN (usually the credentials are wrong or were guessed — ask for "
                    + "them), not the failing step. Every authenticated step stays 401 until "
                    + "login works, so correcting their bodies changes nothing. Note a login "
                    + "POST can return 200 and still have failed: a redirect to the login page "
                    + "is followed automatically and looks the same as success.\n");
            sb.append("- A 404 on a path taken from a BACKEND service's endpoint list means it "
                    + "was sent to the wrong service. Behind a server-side-rendered frontend "
                    + "those paths live on the backend, not at the ingress — drive the "
                    + "frontend's own pages instead and let it call them for you.\n");
            sb.append("- A [GAP] step is an UNREACHABLE: marker the generator emitted on purpose; it "
                    + "was not sent. The edge it names still needs whatever it says is missing.\n");
            sb.append("- A [WAIT] step needed a value that was asked of the user and is not answered "
                    + "yet; it was not sent. Once the answer arrives the same request is retried, so "
                    + "keep the step and do not replace its {{placeholder}} with a guess.\n");
            sb.append("- A step whose capture is missing means later steps depending on that variable "
                    + "were sent with an unresolved placeholder and probably failed.\n");
            return sb.toString();
        }
    }

    /**
     * @param baseUrl the ingress entry point, e.g. http://192.168.101.4
     * @param repeats how many times to run the whole scenario (a couple of passes
     *                make the counters unambiguous; correctness does not need it)
     */
    public RunReport run(TrafficScenario scenario, String baseUrl, int repeats) {
        CookieManager cookies = new CookieManager();
        cookies.setCookiePolicy(CookiePolicy.ACCEPT_ALL);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;

        Map<String, String> variables = new LinkedHashMap<>(scenario.variables);
        // Expose the entry point as {{baseUrl}} so collections written with an
        // absolute {{baseUrl}}/path (the Postman convention) resolve here; relative
        // paths keep working too. The entry_url wins over any collection default.
        variables.put("baseUrl", base);

        RunReport report = new RunReport();
        report.warnings.addAll(scenario.warnings);
        report.repairs.addAll(scenario.repairs);
        report.pendingAsks.addAll(scenario.asks);

        // Variables still waiting on a human: a step that needs one is held back rather
        // than sent with an unresolved placeholder (which would only ever 4xx).
        Set<String> pending = scenario.askKeys();

        for (int pass = 0; pass < Math.max(1, repeats); pass++) {
            int stepCount = 0;
            for (TrafficScenario.Step step : scenario.steps) {
                if (stepCount++ >= MAX_STEPS) break;

                StepResult result = execute(client, step, base, variables, pending);
                // Only the first pass is reported; later passes just re-drive the traffic.
                if (pass == 0) {
                    report.steps.add(result);
                    if (result.unreachable || result.awaitingValue) continue;
                    report.executed++;
                    if (result.error != null) report.transportErrors++;
                }
            }
        }

        // Let Istio's telemetry catch up before the caller queries Prometheus, so the
        // last (deepest) edges just exercised are not missed by an early scrape. There
        // is nothing to wait for when nothing was sent — every step was a declared gap
        // or is held back waiting on a user-supplied value.
        if (report.executed > 0) {
            try {
                Thread.sleep(TELEMETRY_SETTLE.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return report;
    }

    private StepResult execute(HttpClient client, TrafficScenario.Step step,
                               String base, Map<String, String> variables,
                               Set<String> pendingAskKeys) {
        StepResult result = new StepResult();
        result.name = step.name;
        result.method = step.method;
        result.exercises = step.exercises;

        // An UNREACHABLE: marker is a declared gap, not a request. Record it so the
        // user sees the edge that still needs something, and send nothing.
        if (!step.send) {
            result.unreachable = true;
            result.url = "(not sent)";
            return result;
        }

        String path = substitute(step.path, variables);
        String url = path.startsWith("http://") || path.startsWith("https://")
                ? path
                : base + (path.startsWith("/") ? path : "/" + path);
        result.url = url;

        // An unresolved {{...}} means an earlier capture did not happen. Say so
        // plainly: this report is fed back to the next round of scenario
        // generation, and "Illegal character in path" would not tell it anything.
        Matcher unresolved = VARIABLE.matcher(url);
        if (unresolved.find()) {
            String name = unresolved.group(1);
            if (pendingAskKeys.contains(name)) {
                // Not a defect in the journey: the value was asked of the user and has
                // not come back yet. Distinguished from a failed capture so the next
                // round keeps this step instead of "fixing" it into a guess.
                result.awaitingValue = true;
                result.error = "not sent: waiting for the user to supply {{" + name + "}}";
            } else {
                result.error = "not sent: the variable {{" + name
                        + "}} was never captured by an earlier step";
            }
            return result;
        }

        try {
            String body = step.body == null ? null : substitute(step.body, variables);

            // Same rule for the body: a write path whose value is still pending must
            // not be sent half-filled — it would 4xx and stop before the deep edge.
            if (body != null) {
                Matcher bodyUnresolved = VARIABLE.matcher(body);
                while (bodyUnresolved.find()) {
                    if (pendingAskKeys.contains(bodyUnresolved.group(1))) {
                        result.awaitingValue = true;
                        result.error = "not sent: waiting for the user to supply {{"
                                + bodyUnresolved.group(1) + "}}";
                        return result;
                    }
                }
            }

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(TIMEOUT);

            for (Map.Entry<String, String> header : step.headers.entrySet()) {
                String value = substitute(header.getValue(), variables);
                // An unresolved {{...}} would be sent literally; skip rather than
                // send a bogus Authorization header.
                if (VARIABLE.matcher(value).find()) continue;
                builder.header(header.getKey(), value);
            }
            if (body != null && !step.headers.containsKey("Content-Type")) {
                builder.header("Content-Type", "application/json");
            }

            HttpRequest.BodyPublisher publisher = body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body);
            builder.method(step.method, publisher);

            HttpResponse<String> response =
                    client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            result.status = response.statusCode();
            result.landedOn = landedOn(url, response.uri());

            // A rejected request (4xx/5xx) usually explains WHY in its body ("amount is
            // required", "invalid account"). Keep a short snippet so the coverage-refinement
            // round can correct the payload instead of blindly retrying the same one.
            if (result.status >= 400) {
                result.responseSnippet = snippet(response.body());
            }

            for (Map.Entry<String, String> capture : step.capture.entrySet()) {
                try {
                    Object value = JsonPath.read(response.body(), capture.getValue());
                    if (value != null) {
                        variables.put(capture.getKey(), String.valueOf(value));
                        result.captured.put(capture.getKey(), truncate(String.valueOf(value)));
                    }
                } catch (Exception e) {
                    // The path was not in the response: later steps will notice.
                }
            }

        } catch (Exception e) {
            result.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return result;
    }

    /** Replaces {{name}} with a previously captured or predefined variable. */
    private String substitute(String template, Map<String, String> variables) {
        if (template == null || !template.contains("{{")) return template;

        Matcher matcher = VARIABLE.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value = variables.get(matcher.group(1));
            // Leave it unresolved when unknown, so the report shows what went wrong
            // rather than silently sending an empty value.
            matcher.appendReplacement(out,
                    Matcher.quoteReplacement(value == null ? matcher.group(0) : value));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private String truncate(String value) {
        return value.length() <= MAX_BODY_SNIPPET ? value : value.substring(0, MAX_BODY_SNIPPET) + "...";
    }

    /** A response body reduced to one compact, truncated line for the report; null if empty. */
    /** The final location of a redirected request, or null when the response is the requested URL's own. */
    public static String landedOn(String requested, URI finalUri) {
        if (finalUri == null) return null;
        URI asked;
        try {
            asked = URI.create(requested);
        } catch (Exception e) {
            return null;
        }
        String path = finalUri.getPath() == null || finalUri.getPath().isEmpty() ? "/" : finalUri.getPath();
        String askedPath = asked.getPath() == null || asked.getPath().isEmpty() ? "/" : asked.getPath();
        String query = finalUri.getQuery(); // decoded
        if (path.equals(askedPath) && java.util.Objects.equals(query, asked.getQuery())) return null;
        String text = path + (query == null || query.isBlank() ? "" : "?" + query.replace('+', ' '));
        return text.length() > 300 ? text.substring(0, 300) + "…" : text;
    }

    private String snippet(String body) {
        if (body == null || body.isBlank()) return null;
        return truncate(body.replaceAll("\\s+", " ").trim());
    }
}
