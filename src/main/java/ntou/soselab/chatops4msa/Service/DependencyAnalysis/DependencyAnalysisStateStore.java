package ntou.soselab.chatops4msa.Service.DependencyAnalysis;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The checkpoint for a dependency analysis: the provenance collected so far, stage
 * by stage, so a paused analysis can be resumed instead of re-run.
 *
 * Why per stage rather than one blob: when the user pauses to drive more traffic,
 * only the TRAFFIC stage is stale. DeepWiki's five questions and the repository
 * clone — by far the slowest and most expensive parts — are still valid and are
 * reused verbatim on resume.
 *
 * State is written to disk (one JSON file per Discord user) so a restart of the
 * application does not throw the checkpoint away, and expires after a TTL.
 */
@Component
public class DependencyAnalysisStateStore {

    // Stage keys. DOCS+CODE are merged into MERGED_NOTES by an LLM step; the
    // report consumes MERGED_NOTES, K8S and TRAFFIC.
    public static final String STAGE_DOCS = "docs";
    public static final String STAGE_CODE = "code";
    /**
     * The code-extracted edges as structured JSON (EdgeLedger.toJson), kept
     * alongside the rendered STAGE_CODE text so the dependency-graph merge consumes
     * code edges as data instead of re-parsing markdown.
     */
    public static final String STAGE_CODE_EDGES = "code_edges";
    public static final String STAGE_MERGED_NOTES = "merged_notes";
    public static final String STAGE_K8S = "k8s";
    /**
     * The raw Kubernetes Deployment inventory (one workload per line: name,
     * creationTimestamp, ready, desired, image), kept verbatim so the dependency
     * graph can mark nodes deployed / not-deployed and show deployment metadata
     * deterministically, without re-reading the LLM's k8s prose (STAGE_K8S).
     */
    public static final String STAGE_K8S_RAW = "k8s_raw";
    public static final String STAGE_TRAFFIC = "traffic";
    /**
     * The raw Istio Prometheus JSON for the internal mesh-to-mesh query, kept
     * verbatim (unlike STAGE_TRAFFIC, which is the LLM's prose rendering of it).
     * It is the deterministic source the dependency-graph visualization parses,
     * so the graph never has to re-read LLM text.
     */
    public static final String STAGE_TRAFFIC_RAW = "traffic_raw";
    /**
     * Raw Prometheus JSON of the in-mesh TCP query
     * ({@code istio_tcp_connections_opened_total}, reporter=source), which is the ONLY
     * runtime observation for a non-HTTP dependency — in practice the database. Istio
     * parses HTTP/gRPC into {@link #STAGE_TRAFFIC_RAW}; a MySQL/PostgreSQL connection
     * is opaque TCP and appears nowhere else.
     */
    public static final String STAGE_TCP_RAW = "tcp_raw";
    public static final String STAGE_EGRESS = "egress";
    /**
     * Raw Prometheus JSON of the egress (external-dependency) query, kept alongside the
     * {@link #STAGE_EGRESS} LLM prose so the dependency graph can fold attributed
     * external edges (a ServiceEntry-named host like github.com) in deterministically.
     */
    public static final String STAGE_EGRESS_RAW = "egress_raw";
    public static final String STAGE_HEALTH = "health";
    /** The journey that was driven, and how it went — refined across resumes to close coverage gaps. */
    public static final String STAGE_TRAFFIC_SCENARIO = "traffic_scenario";
    public static final String STAGE_TRAFFIC_REPORT = "traffic_report";
    /** Kept so a resume can re-drive traffic without the user re-supplying them. */
    public static final String STAGE_ENTRY_URL = "entry_url";
    public static final String STAGE_AUTH_HINT = "auth_hint";
    /** JSON list of the external hosts found in the code; drives the ServiceEntry suggestions. */
    public static final String STAGE_EXTERNAL_HOSTS = "external_hosts";
    /**
     * The project's own example requests (load/e2e/API artefacts), harvested from the
     * clone so traffic generation can copy real write-path payloads. Stored so a
     * resume reuses them without cloning again.
     */
    public static final String STAGE_EXAMPLE_REQUESTS = "example_requests";
    /**
     * Tier 3 of the payload strategy: the values the traffic generator wants a HUMAN
     * to supply (JSON list of {@code AskItem}), and the answers it has been given
     * ({@code {key: value}}).
     *
     * These live in the checkpoint rather than in memory because asking is
     * asynchronous — the analysis posts the question and stops; the user may answer
     * minutes later, from a different thread, possibly after a restart. The answers
     * persist for the whole run so a value is asked for once and reused by every
     * later supplement round.
     */
    public static final String STAGE_PENDING_ASKS = "pending_asks";
    public static final String STAGE_USER_VALUES = "user_values";
    /**
     * The values the operator was asked for and left blank (JSON array of variable names).
     * A blank is an answer: the deployment has no such value, or the operator does not hold
     * it. It is not asked again and no request waits on it.
     */
    public static final String STAGE_DECLINED_ASKS = "declined_asks";
    /**
     * The same shape for NAMES: the service names in the docs/code that no alignment
     * rule could map onto the graph (JSON list of {@code AliasResolution.Question}),
     * and what the operator said each one is ({@code AliasResolution.Answers} JSON).
     * The answers are also kept per repository (see {@link #loadProjectAliases}) so a
     * later run of the same project applies them instead of asking again.
     */
    public static final String STAGE_PENDING_ALIASES = "pending_aliases";
    public static final String STAGE_ALIAS_ANSWERS = "alias_answers";
    /** The service ids an alias answer may name (JSON array), written when the questions are posted. */
    public static final String STAGE_ALIAS_VOCABULARY = "alias_vocabulary";
    /**
     * The edges and nodes the operator added in a report's thread ({@code GraphEdit} JSON
     * list), loaded from the repository's file at the start of a run and re-applied after
     * the merge, the way the alias answers are.
     */
    public static final String STAGE_GRAPH_EDITS = "graph_edits";

    public static class State {
        public String repoName = "";
        public String namespace = "";
        public Instant updatedAt = Instant.now();
        public final Map<String, String> stages = new LinkedHashMap<>();

        public String stage(String key) {
            return stages.getOrDefault(key, "");
        }

        public boolean has(String key) {
            String value = stages.get(key);
            return value != null && !value.isBlank();
        }

        JSONObject toJson() {
            JSONObject stagesJson = new JSONObject();
            stages.forEach(stagesJson::put);
            return new JSONObject()
                    .put("repoName", repoName)
                    .put("namespace", namespace)
                    .put("updatedAt", updatedAt.toString())
                    .put("stages", stagesJson);
        }

        static State fromJson(JSONObject json) {
            State state = new State();
            state.repoName = json.optString("repoName", "");
            state.namespace = json.optString("namespace", "");
            try {
                state.updatedAt = Instant.parse(json.optString("updatedAt"));
            } catch (Exception e) {
                state.updatedAt = Instant.now();
            }
            JSONObject stagesJson = json.optJSONObject("stages");
            if (stagesJson != null) {
                for (String key : stagesJson.keySet()) {
                    state.stages.put(key, stagesJson.optString(key, ""));
                }
            }
            return state;
        }
    }

    private final ConcurrentMap<String, State> cache = new ConcurrentHashMap<>();
    private final Path directory;
    private final Duration ttl;

    public DependencyAnalysisStateStore(
            @Value("${dependency.state.dir:./dep-state}") String directory,
            @Value("${dependency.state.ttl-hours:24}") long ttlHours) {
        this.directory = Path.of(directory);
        this.ttl = Duration.ofHours(ttlHours);
    }

    /** Starts a fresh run, discarding any previous checkpoint for this user. */
    public State start(String userId, String repoName, String namespace) {
        State state = new State();
        state.repoName = repoName == null ? "" : repoName;
        state.namespace = namespace == null ? "" : namespace;
        // Names the operator resolved on an earlier run of this repository are
        // answers already; the new run applies them and only asks about new names.
        String remembered = loadProjectAliases(state.repoName);
        if (!remembered.isBlank()) state.stages.put(STAGE_ALIAS_ANSWERS, remembered);
        String edits = loadProjectEdits(state.repoName);
        if (!edits.isBlank()) state.stages.put(STAGE_GRAPH_EDITS, edits);
        save(userId, state);
        return state;
    }

    /**
     * The alias answers remembered for a repository (JSON, {@code AliasResolution.Answers}),
     * or an empty string. Kept outside the per-user checkpoint and outside its TTL: a
     * name resolution is a fact about the project, not about one run.
     */
    public String loadProjectAliases(String repoName) {
        try {
            Path file = aliasFileOf(repoName);
            if (file == null || !Files.exists(file)) return "";
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** Remembers the alias answers for a repository; a failure to write only means the next run asks again. */
    public void saveProjectAliases(String repoName, String answersJson) {
        try {
            Path file = aliasFileOf(repoName);
            if (file == null) return;
            Files.createDirectories(file.getParent());
            Files.writeString(file, answersJson == null ? "" : answersJson, StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("[WARNING] cannot persist alias answers for " + repoName + ": " + e.getMessage());
        }
    }

    /**
     * Forgets the alias answers remembered for a repository, so the next analysis asks
     * again. The only way to take back a wrong answer: the form never re-asks a name
     * that has one (2026-10-06, "Zipkin Server" answered {@code new} instead of zipkin).
     *
     * @return whether there was anything to forget
     */
    public boolean removeProjectAliases(String repoName) {
        try {
            Path file = aliasFileOf(repoName);
            return file != null && Files.deleteIfExists(file);
        } catch (Exception e) {
            return false;
        }
    }

    private Path aliasFileOf(String repoName) {
        return projectFileOf("aliases", repoName);
    }

    /** The graph edits made in this repository's report threads (JSON list of {@code GraphEdit}), or "". */
    public String loadProjectEdits(String repoName) {
        try {
            Path file = projectFileOf("edits", repoName);
            if (file == null || !Files.exists(file)) return "";
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** Remembers the graph edits for a repository; a failure only means the next run does not re-apply them. */
    public void saveProjectEdits(String repoName, String editsJson) {
        try {
            Path file = projectFileOf("edits", repoName);
            if (file == null) return;
            Files.createDirectories(file.getParent());
            Files.writeString(file, editsJson == null ? "" : editsJson, StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("[WARNING] cannot persist graph edits for " + repoName + ": " + e.getMessage());
        }
    }

    private Path projectFileOf(String kind, String repoName) {
        if (repoName == null || repoName.isBlank()) return null;
        String safe = repoName.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]+", "_");
        return directory.resolve(kind).resolve(safe + ".json");
    }

    /** Null when there is no checkpoint, or it has expired. */
    public State get(String userId) {
        if (userId == null || userId.isBlank()) return null;

        State state = cache.get(userId);
        if (state == null) state = readFromDisk(userId);
        if (state == null) return null;

        if (Duration.between(state.updatedAt, Instant.now()).compareTo(ttl) > 0) {
            remove(userId);
            return null;
        }
        return state;
    }

    public void putStage(String userId, String stage, String value) {
        if (userId == null || stage == null) return;
        State state = get(userId);
        if (state == null) state = new State();
        state.stages.put(stage, value == null ? "" : value);
        save(userId, state);
    }

    public String getStage(String userId, String stage) {
        State state = get(userId);
        return state == null ? "" : state.stage(stage);
    }

    public void save(String userId, State state) {
        if (userId == null || userId.isBlank() || state == null) return;
        state.updatedAt = Instant.now();
        cache.put(userId, state);
        writeToDisk(userId, state);
    }

    public void remove(String userId) {
        if (userId == null) return;
        cache.remove(userId);
        try {
            Files.deleteIfExists(fileOf(userId));
        } catch (Exception ignored) {
            // a stale file will simply expire via the TTL
        }
    }

    // ---------- persistence ----------

    private Path fileOf(String userId) {
        // Discord ids are numeric, but sanitise anyway: this becomes a filename.
        String safe = userId.replaceAll("[^A-Za-z0-9_-]", "_");
        return directory.resolve(safe + ".json");
    }

    private void writeToDisk(String userId, State state) {
        try {
            Files.createDirectories(directory);
            Files.writeString(fileOf(userId), state.toJson().toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            // Persistence is an optimisation: an unwritable directory must not break
            // the analysis, it only means a restart loses the checkpoint.
            System.out.println("[WARNING] cannot persist dependency-analysis checkpoint: " + e.getMessage());
        }
    }

    private State readFromDisk(String userId) {
        try {
            Path file = fileOf(userId);
            if (!Files.exists(file)) return null;
            State state = State.fromJson(new JSONObject(Files.readString(file, StandardCharsets.UTF_8)));
            cache.put(userId, state);
            return state;
        } catch (Exception e) {
            return null;
        }
    }
}
