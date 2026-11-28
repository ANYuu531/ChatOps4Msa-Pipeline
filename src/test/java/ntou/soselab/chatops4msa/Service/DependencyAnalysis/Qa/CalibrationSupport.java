package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Shared plumbing for the offline-by-default calibration experiments: the hold-out
 * file, the three projects' node sets, and an embedding cache.
 *
 * Not a test itself (the name matches no surefire pattern).
 */
final class CalibrationSupport {

    static final Path OUT_DIR = Path.of("target/qa-calibration");
    static final Path CACHE_FILE = OUT_DIR.resolve("embeddings-cache.json");
    static final String HOLDOUT_RESOURCE = "/qa/router-holdout.tsv";
    static final String LABELS_RESOURCE = "/qa/retrieval-labels.tsv";

    /** Expected-intent token for "the graph cannot answer this": correct iff the router is unsure. */
    static final String NONE = "none";

    /**
     * The node ids production would hold for each project. Masking and mention
     * detection depend on the ids, so a hold-out question is only realistic against the
     * graph it would actually be asked about. Bank of Anthos and sock-shop are the
     * deployed sets; train-ticket is every node of docs/train-ticket-greenfield-graph.mmd
     * except the extraction artifact "null" — including the noisy ones (ts-common, bin),
     * because production would hold them too.
     */
    static final Map<String, List<String>> PROJECT_NODES = new LinkedHashMap<>();

    static {
        PROJECT_NODES.put("bank-of-anthos", List.of(
                "frontend", "userservice", "contacts", "ledgerwriter", "balancereader",
                "transactionhistory", "accounts-db", "ledger-db", "istio-ingressgateway"));
        PROJECT_NODES.put("train-ticket", List.of(
                "ts-contacts-service", "ts-admin-user-service", "ts-notification-service", "ts-cancel-service",
                "ts-config-service", "ts-assurance-service", "ts-order-other-service", "ts-route-service",
                "ts-price-service", "ts-preserve-service", "ts-news-service", "ts-avatar-service",
                "ts-ui-dashboard", "ts-security-service", "ts-consign-service", "ts-train-service",
                "ts-order-service", "ts-ticket-office-service", "ts-verification-code-service", "ts-food-service",
                "ts-station-food-service", "ts-rebook-service", "ts-train-food-service", "ts-admin-basic-info-service",
                "ts-food-delivery-service", "ts-consign-price-service", "ts-wait-order-service", "ts-basic-service",
                "ts-preserve-other-service", "ts-common", "ts-station-service", "ts-auth-service",
                "ts-user-service", "ts-route-plan-service", "ts-gateway-service", "ts-payment-service",
                "ts-inside-payment-service", "ts-ui-test", "ms-monitoring-core", "bin", "json2shiviz",
                "ts-voucher-service", "ts-delivery-service", "ts-seat-service", "ts-execute-service",
                "ts-travel-plan-service", "ts-travel2-service", "ts-travel-service", "ts-admin-order-service",
                "ts-admin-travel-service", "ts-admin-route-service", "github.com", "rest-service-external"));
        PROJECT_NODES.put("sock-shop", List.of(
                "front-end", "orders", "payment", "shipping", "carts", "catalogue", "user", "queue-master",
                "rabbitmq", "carts-db", "orders-db", "catalogue-db", "user-db"));
    }

    private CalibrationSupport() {
    }

    // ---------- hold-out ----------

    static final class HoldoutRow {
        final String project;
        final String question;
        /** Expected intents as written, "none" and not-yet-existing intents included. */
        final Set<String> expected;
        final String note;

        HoldoutRow(String project, String question, Set<String> expected, String note) {
            this.project = project;
            this.question = question;
            this.expected = expected;
            this.note = note;
        }

        String lang() {
            return language(question);
        }
    }

    static List<HoldoutRow> loadHoldout() throws Exception {
        List<HoldoutRow> rows = new ArrayList<>();
        for (String[] cols : readTsv(HOLDOUT_RESOURCE, "project")) {
            if (cols.length < 3) throw new IllegalStateException("hold-out row needs >= 3 columns: " + String.join(" | ", cols));
            Set<String> expected = new LinkedHashSet<>();
            for (String e : cols[2].split("\\|")) if (!e.isBlank()) expected.add(e.trim());
            rows.add(new HoldoutRow(cols[0].trim(), cols[1].trim(), expected, cols.length > 3 ? cols[3].trim() : ""));
        }
        return rows;
    }

    /** Non-comment, non-header lines of a classpath TSV, split on tabs. */
    static List<String[]> readTsv(String resource, String headerFirstColumn) throws Exception {
        List<String[]> out = new ArrayList<>();
        try (InputStream in = CalibrationSupport.class.getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException("missing test resource " + resource);
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] cols = line.split("\t", -1);
                if (cols[0].trim().equals(headerFirstColumn)) continue;
                out.add(cols);
            }
        }
        return out;
    }

    static DependencyGraph projectGraph(String project) {
        List<String> ids = PROJECT_NODES.get(project);
        if (ids == null) throw new IllegalArgumentException("unknown project " + project);
        DependencyGraph graph = new DependencyGraph(project);
        for (String id : ids) graph.addNode(id, DependencyGraph.classifyKind(id));
        return graph;
    }

    /** The current intent names, read at run time so a newly added intent needs no change here. */
    static Set<String> intentNames() {
        Set<String> names = new LinkedHashSet<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) names.add(i.name);
        return names;
    }

    static String language(String text) {
        return text.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN) ? "zh" : "en";
    }

    /** Lower-cased, whitespace / punctuation / symbols removed: what "the same sentence" means for duplicates. */
    static String normalize(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    // ---------- key / client ----------

    static Properties applicationProperties() {
        Properties p = new Properties();
        Path props = Path.of("src/main/resources/application.properties");
        if (!Files.exists(props)) return p;
        try (FileInputStream in = new FileInputStream(props.toFile())) {
            p.load(in);
        } catch (Exception ignored) {
            // an unreadable file is the same as no key: the experiment will say so and skip
        }
        return p;
    }

    /**
     * A setting as the bot would run with it: {@code application.properties}, else the committed
     * template (a machine's own file can predate a setting — the refiner's band, say — and the
     * experiment must not silently run without it), else the default.
     */
    static String setting(Properties p, String key, String fallback) {
        String v = p.getProperty(key);
        if (v != null && !v.isBlank()) return v.trim();
        Properties template = new Properties();
        Path file = Path.of("src/main/resources/application-template.properties");
        if (Files.exists(file)) {
            try (FileInputStream in = new FileInputStream(file.toFile())) {
                template.load(in);
            } catch (Exception ignored) {
                // no template is the same as no setting
            }
        }
        v = template.getProperty(key);
        return v == null || v.isBlank() ? fallback : v.trim();
    }

    /** The refiner with the configured band, or {@code null} when {@code dependency.qa.question-refiner} is off. */
    static QuestionRefiner refinerOrNull(Properties p, SemanticRouter router, SemanticRouter.Embedder embedder, QuestionRefiner.Chat chat) {
        if (!Boolean.parseBoolean(setting(p, "dependency.qa.question-refiner", "true"))) return null;
        return new QuestionRefiner(router, embedder, chat,
                Double.parseDouble(setting(p, "dependency.qa.refiner.band.score", "0")),
                Double.parseDouble(setting(p, "dependency.qa.refiner.band.lead", "0")));
    }

    static String refinerSettings(Properties p) {
        return "question-refiner=" + setting(p, "dependency.qa.question-refiner", "true")
                + ", band " + setting(p, "dependency.qa.refiner.band.score", "0") + "/" + setting(p, "dependency.qa.refiner.band.lead", "0");
    }

    // ---------- production's routing step ----------

    /**
     * What {@link ReportQaService#respond} decides for the first message of a thread (no
     * partial graph before it, no edit open): the thresholds' route, then the rewording of
     * an unsure question or the second opinion on a marginal one.
     */
    static final class Routing {
        /** The thresholds alone. */
        final SemanticRouter.Decision router;
        /** What answers when {@link #byRouter()}: the rerouted rewording when one was accepted, else {@link #router}. */
        final SemanticRouter.Decision decision;
        /** The rewording tried on an unsure question; {@code null} when the step did not run. */
        final QuestionRefiner.Result refined;
        /** The second opinion on a marginal route; {@code null} when the route was not marginal. */
        final QuestionRefiner.Opinion opinion;

        Routing(SemanticRouter.Decision router, SemanticRouter.Decision decision, QuestionRefiner.Result refined, QuestionRefiner.Opinion opinion) {
            this.router = router;
            this.decision = decision;
            this.refined = refined;
            this.opinion = opinion;
        }

        boolean overruled() {
            return opinion != null && opinion.verdict == QuestionRefiner.Verdict.DISAGREE;
        }

        /** The router's queries are run; otherwise the planner is asked. */
        boolean byRouter() {
            return decision != null && decision.confident && !overruled();
        }

        boolean rewritten() {
            return refined != null && refined.accepted;
        }

        /** One line for a report: what the step did to this question. */
        String describe() {
            if (rewritten()) return "rewritten: \"" + refined.rewrite + "\" → " + decision;
            if (refined != null) return "rewording rejected (" + refined.reason + ") → planner";
            if (opinion != null) return "second opinion " + opinion.verdict + (overruled() ? " → planner" : " → route stands");
            return byRouter() ? "untouched (confident, outside the band)" : "untouched (the step does not apply) → planner";
        }
    }

    /** @param refiner {@code null} for the pipeline as it was before the refiner */
    static Routing routeLikeProduction(SemanticRouter router, QuestionRefiner refiner, String question, double[] rawVector,
                                       List<DependencyGraph.Node> mentioned) {
        return routeLikeProduction(router, refiner, question, rawVector, mentioned, "");
    }

    /** @param previousQuestion the thread's previous question, as {@code ReportQaService.respond} passes it; blank on the first message */
    static Routing routeLikeProduction(SemanticRouter router, QuestionRefiner refiner, String question, double[] rawVector,
                                       List<DependencyGraph.Node> mentioned, String previousQuestion) {
        double[] routingVector = rawVector == null ? null : router.routingVector(question, rawVector, mentioned);
        SemanticRouter.Decision routed = routingVector == null ? null : router.route(routingVector, question, mentioned);
        if (refiner != null && QuestionRefiner.applies(routed, routingVector)) {
            QuestionRefiner.Result refined = refiner.refine(question, routingVector, mentioned, previousQuestion);
            return new Routing(routed, refined.accepted ? refined.rerouted : routed, refined, null);
        }
        if (refiner != null && routed != null && refiner.marginal(routed)) {
            return new Routing(routed, routed, null, refiner.secondOpinion(question, routingVector, mentioned, routed, previousQuestion));
        }
        return new Routing(routed, routed, null, null);
    }

    static String embeddingModel(Properties p) {
        return p.getProperty("openai.api.embedding-model", "text-embedding-3-small");
    }

    /** A client when a key is configured, else {@code null} (the cache may still cover every text). */
    static EmbeddingClient clientOrNull(Properties p) {
        String key = p.getProperty("openai.api.key", "");
        if (key.isBlank()) return null;
        String url = p.getProperty("openai.api.embedding-url", "");
        if (url.isBlank()) url = EmbeddingClient.deriveUrl(p.getProperty("openai.api.url"));
        return new EmbeddingClient(url, key, embeddingModel(p));
    }

    // ---------- embedding cache ----------

    /**
     * Embeds each distinct text once per model, ever: vectors are kept in a JSON file
     * keyed by sha256(model + text), so re-running a sweep — or sweeping a different
     * grid — replays the stored vectors instead of paying for the API again. It also
     * pins the experiment: a re-run on the same cache computes the same numbers.
     *
     * Changing the embedding model changes the key, so a stale vector is never reused
     * for a different model.
     */
    static final class EmbeddingCache implements SemanticRouter.Embedder {
        private final Path file;
        private final String model;
        private final SemanticRouter.Embedder remote;
        private final Map<String, double[]> vectors = new LinkedHashMap<>();
        private final Map<String, String> texts = new LinkedHashMap<>();
        int hits;
        int misses;
        int remoteCalls;

        EmbeddingCache(Path file, String model, SemanticRouter.Embedder remote) throws Exception {
            this.file = file;
            this.model = model;
            this.remote = remote;
            if (Files.exists(file)) {
                JSONObject entries = new JSONObject(Files.readString(file)).optJSONObject("entries");
                if (entries != null) {
                    for (String key : entries.keySet()) {
                        JSONObject e = entries.getJSONObject(key);
                        JSONArray v = e.getJSONArray("vector");
                        double[] vec = new double[v.length()];
                        for (int i = 0; i < vec.length; i++) vec[i] = v.getDouble(i);
                        vectors.put(key, vec);
                        texts.put(key, e.optString("text"));
                    }
                }
            }
        }

        static String key(String model, String text) {
            try {
                MessageDigest sha = MessageDigest.getInstance("SHA-256");
                return HexFormat.of().formatHex(sha.digest((model + "\n" + text).getBytes(StandardCharsets.UTF_8)));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        boolean covers(List<String> wanted) {
            for (String t : wanted) if (!vectors.containsKey(key(model, t))) return false;
            return true;
        }

        /** In order; {@code null} when a text is missing and the remote call is unavailable or fails. */
        @Override
        public List<double[]> embed(List<String> wanted) {
            List<String> missing = new ArrayList<>();
            for (String t : wanted) {
                String k = key(model, t);
                if (vectors.containsKey(k)) hits++;
                else if (!missing.contains(t)) missing.add(t);
            }
            if (!missing.isEmpty()) {
                misses += missing.size();
                if (remote == null) return null;
                remoteCalls++;
                List<double[]> fresh = remote.embed(missing);
                if (fresh == null || fresh.size() != missing.size()) return null;
                for (int i = 0; i < missing.size(); i++) {
                    String k = key(model, missing.get(i));
                    vectors.put(k, fresh.get(i));
                    texts.put(k, missing.get(i));
                }
                save();
            }
            List<double[]> out = new ArrayList<>();
            for (String t : wanted) out.add(vectors.get(key(model, t)));
            return out;
        }

        private void save() {
            try {
                JSONObject entries = new JSONObject();
                for (Map.Entry<String, double[]> e : vectors.entrySet()) {
                    JSONArray v = new JSONArray();
                    for (double d : e.getValue()) v.put(d);
                    entries.put(e.getKey(), new JSONObject().put("model", model).put("text", texts.get(e.getKey())).put("vector", v));
                }
                Files.createDirectories(file.getParent());
                Files.writeString(file, new JSONObject().put("entries", entries).toString());
            } catch (Exception e) {
                System.out.println("[WARNING] embedding cache not saved: " + e.getMessage());
            }
        }
    }

    // ---------- chat cache ----------

    static final Path CHAT_CACHE_FILE = OUT_DIR.resolve("chat-cache.json");

    /**
     * The same idea for chat completions: one answer per (model, system, user) prompt,
     * kept in a JSON file, so a re-run of an experiment that asks the model replays the
     * stored answers (same numbers, no cost) and only new prompts are sent.
     * {@code temperature=0} is what makes a stored answer stand for the call.
     */
    static final class ChatCache implements QuestionRefiner.Chat {
        private final Path file;
        private final String model;
        private final ChatCompletions remote;
        private final Map<String, JSONObject> entries = new LinkedHashMap<>();
        int hits;
        int misses;

        ChatCache(Path file, String model, ChatCompletions remote) throws Exception {
            this.file = file;
            this.model = model;
            this.remote = remote;
            if (Files.exists(file)) {
                JSONObject all = new JSONObject(Files.readString(file)).optJSONObject("entries");
                if (all != null) for (String key : all.keySet()) entries.put(key, all.getJSONObject(key));
            }
        }

        String model() {
            return model;
        }

        boolean isEmpty() {
            return entries.isEmpty();
        }

        /** {@code null} when the prompt is new and no key is available, or the call fails. */
        @Override
        public String complete(String system, String user) {
            String key = EmbeddingCache.key(model, system + "\n\u0000\n" + user);
            JSONObject hit = entries.get(key);
            if (hit != null) {
                hits++;
                return hit.optString("answer", null);
            }
            misses++;
            if (remote == null) return null;
            try {
                String answer = remote.ask(system, user);
                entries.put(key, new JSONObject().put("model", model).put("system", system).put("user", user).put("answer", answer));
                save();
                return answer;
            } catch (Exception e) {
                System.out.println("[WARNING] chat call failed: " + e.getMessage());
                return null;
            }
        }

        private void save() {
            try {
                JSONObject all = new JSONObject();
                for (Map.Entry<String, JSONObject> e : entries.entrySet()) all.put(e.getKey(), e.getValue());
                Files.createDirectories(file.getParent());
                Files.writeString(file, new JSONObject().put("entries", all).toString());
            } catch (Exception e) {
                System.out.println("[WARNING] chat cache not saved: " + e.getMessage());
            }
        }
    }

    // ---------- small output helpers ----------

    static String csvRow(Object... cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            String s = cells[i] == null ? "" : cells[i] instanceof Double d ? fmt(d) : String.valueOf(cells[i]);
            if (s.contains(",") || s.contains("\"") || s.contains("\n")) s = "\"" + s.replace("\"", "\"\"") + "\"";
            sb.append(s);
        }
        return sb.append('\n').toString();
    }

    static String fmt(double d) {
        return Double.isNaN(d) || Double.isInfinite(d) ? "" : String.format(Locale.ROOT, "%.3f", d);
    }

    /** Nearest-rank quantile of an ascending list; NaN when empty. */
    static double quantile(List<Double> ascending, double p) {
        if (ascending.isEmpty()) return Double.NaN;
        int rank = (int) Math.ceil(p * ascending.size());
        return ascending.get(Math.min(ascending.size() - 1, Math.max(0, rank - 1)));
    }
}
