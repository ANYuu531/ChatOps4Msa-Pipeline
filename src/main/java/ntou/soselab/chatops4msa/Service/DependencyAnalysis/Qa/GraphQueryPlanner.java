package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.NLPService.LLMService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.FileCopyUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns a question into {@link GraphQuery} operations — the one place in the Q&amp;A
 * where the model is asked to reason about the question rather than to phrase an
 * answer.
 *
 * The model sees the operator catalogue and the node ids, and returns a plan. That is
 * all it returns: the plan is validated by {@link GraphQuery#parse} and run by
 * {@link GraphQueryEngine}, so the worst a bad plan can do is select the wrong
 * lookup, never state a wrong fact. On any failure (no key, network, junk output) the
 * plan is empty and the answer falls back to the mention-based grounding, which
 * already covers the questions that name a node.
 *
 * <p>Two ways of getting the plan out of the model, chosen by
 * {@code dependency.qa.planner-mode} (2026-12-05):
 * <ul>
 *   <li>{@link #MODE_PROMPT} — the prompt says "output only a JSON array" and the array
 *       is cut out of the reply. Every experiment up to 2026-12-01 ran this way.</li>
 *   <li>{@link #MODE_TOOLS} — native tool calling: one tool per operator, its arguments
 *       a JSON Schema with the node ids as enums, read back from {@code tool_calls}. The
 *       operator catalogue and the ids are enforced by the API instead of by the prompt;
 *       the prompt, the hints and the validation are the same.</li>
 * </ul>
 * Both go through {@link GraphQuery#parse}, so a plan is a plan whichever way it arrived.
 */
@Component
public class GraphQueryPlanner {

    public static final String MODE_PROMPT = "prompt";
    public static final String MODE_TOOLS = "tools";

    private static final String PROMPT_FILE = "prompts/graph_query_plan.txt";
    /** More than this and the context is queries about everything, not about the question. */
    static final int MAX_QUERIES = 3;
    /**
     * Above this many node ids the tool schemas stop enumerating them (strict schemas cap
     * the enum values) and the ids are only in the prompt, validated after the call as in
     * prompt mode. The largest graph so far is train-ticket at 99.
     */
    static final int ENUM_LIMIT = 200;

    private static final String OUTPUT_RULE_PROMPT =
            "- Output ONLY a JSON array, no prose, no Markdown fence:\n"
            + "  [{\"op\": \"<operator>\", \"args\": [\"<node id>\", ...]}, ...]";
    private static final String OUTPUT_RULE_TOOLS =
            "- Answer by CALLING TOOLS: one tool call per query, the operator's tool with its\n"
            + "  arguments; write no text. Where a rule below says to output [], call no-query\n"
            + "  and nothing else.";

    /**
     * The tool that means "no query": the graph cannot answer this. Round one (2026-12-05,
     * machine B) had no such tool and {@code tool_choice: auto}; on 8 off-topic questions
     * (weather, p99 latency, who wrote a service) the model called an unrelated tool rather
     * than none. With this tool and {@code tool_choice: required}, every reply is a call,
     * and "nothing applies" has a call of its own.
     */
    public static final String NO_QUERY = "no-query";

    private final LLMService llmService;
    private final String mode;
    private final String template;

    /** Prompt mode, as the planner always was; what the tests and experiments construct. */
    public GraphQueryPlanner(LLMService llmService) {
        this(llmService, MODE_PROMPT);
    }

    @Autowired
    public GraphQueryPlanner(LLMService llmService, @Value("${dependency.qa.planner-mode:prompt}") String mode) {
        this.llmService = llmService;
        this.mode = MODE_TOOLS.equalsIgnoreCase(mode == null ? "" : mode.trim()) ? MODE_TOOLS : MODE_PROMPT;
        this.template = loadTemplate();
    }

    public String mode() {
        return mode;
    }

    public boolean usesTools() {
        return MODE_TOOLS.equals(mode);
    }

    /** The validated plan for the question; empty when none applies or the call fails. */
    public List<GraphQuery> plan(DependencyGraph graph, String question) {
        return plan(graph, question, "");
    }

    /**
     * @param hints report passages retrieved for the question. A business flow
     *              ("checkout") is not in the graph, but the documentation notes often
     *              say which services a flow goes through; with them the seeds of a
     *              {@code subgraph} rest on the report's provenance rather than on how
     *              the service names sound.
     */
    public List<GraphQuery> plan(DependencyGraph graph, String question, String hints) {
        return plan(graph, question, hints, "");
    }

    /**
     * @param previous the thread's previous question and the queries it ran, or empty.
     *                 The planner does not see the conversation, and "add contacts too"
     *                 is meaningless without the seeds it adds to: the first real run
     *                 re-guessed the seeds instead, and added a service nobody asked for.
     */
    public List<GraphQuery> plan(DependencyGraph graph, String question, String hints, String previous) {
        if (graph == null || graph.getNodes().isEmpty() || question == null || question.isBlank()) return List.of();
        try {
            JSONArray messages = new JSONArray();
            messages.put(new JSONObject().put("role", "system").put("content", systemPrompt(graph, hints, previous)));
            messages.put(new JSONObject().put("role", "user").put("content", question));
            List<GraphQuery> queries;
            if (usesTools()) {
                JSONObject message = llmService.callAPIWithTools(messages, toolDefinitions(graph));
                queries = queriesFromToolCalls(message, graph);
                System.out.println("[DEBUG] planner (tools): " + toolCallNames(message) + " -> " + queries);
            } else {
                queries = GraphQuery.parse(llmService.callAPIFromOutside(messages), graph);
            }
            if (queries.size() > MAX_QUERIES) queries = new ArrayList<>(queries.subList(0, MAX_QUERIES));
            queries = orient(queries, graph, question);
            return queries; // the caller logs the plan together with its source (rules|llm)
        } catch (Exception e) {
            System.out.println("[WARNING] graph query planning skipped: " + e.getMessage());
            return List.of();
        }
    }

    /**
     * The plan as it is run: a command keeps only its edits (see below), and the one-service queries are turned to
     * the direction and scope the question's words
     * give ({@link DirectionScope}, 2026-12-08: the planner chose dependents-of for "who transitively
     * depends on X, all the way up" and for "X 直接連到的下一層服務").
     */
    public static List<GraphQuery> orient(List<GraphQuery> queries, DependencyGraph graph, String question) {
        List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(question, graph);
        List<GraphQuery> out = DirectionScope.orient(queries, DirectionScope.read(question, mentioned), mentioned);
        if (!out.equals(queries)) System.out.println("[DEBUG] planner plan oriented: " + queries + " -> " + out);
        // A command (SpeechAct, 2026-12-15: "scale up everything that depends on X") is not answered as the query it
        // resembles; the one thing the system can do on command is edit the graph, so only an edit plan is kept.
        // Of those, only an edit between named ends (2026-12-16: "deploy X to the staging namespace" came back as add-edge).
        if (SpeechAct.isCommand(question, mentioned)) {
            List<GraphQuery> edits = out.stream().filter(q -> q.isEdit() && SpeechAct.namesEnds(q, question, graph)).toList();
            if (!edits.equals(out)) System.out.println("[DEBUG] command, not a question (" + SpeechAct.read(question) + "): dropped " + out);
            return edits;
        }
        return out;
    }

    /** The template with the catalogue and this graph's node ids filled in. */
    String systemPrompt(DependencyGraph graph) {
        return systemPrompt(graph, "");
    }

    String systemPrompt(DependencyGraph graph, String hints) {
        return systemPrompt(graph, hints, "");
    }

    String systemPrompt(DependencyGraph graph, String hints, String previous) {
        StringBuilder ops = new StringBuilder();
        for (Map.Entry<String, Integer> op : GraphQuery.OPS.entrySet()) {
            int arity = op.getValue();
            ops.append("- ").append(op.getKey()).append(" — ").append(describe(op.getKey()))
                    .append(arity == GraphQuery.VARIADIC ? " (1 to " + GraphQuery.MAX_SEEDS + " args)"
                            : arity == 0 ? " (no args)" : " (" + arity + " arg" + (arity > 1 ? "s" : "") + ")")
                    .append('\n');
        }
        List<String> ids = new ArrayList<>();
        for (DependencyGraph.Node n : graph.getNodes()) ids.add(n.id + " [" + n.kind + "]");
        String excerpt = hints == null || hints.isBlank() ? "(none retrieved)" : truncate(hints, HINT_CHARS);
        return template
                .replace("<OUTPUT_RULE>", usesTools() ? OUTPUT_RULE_TOOLS : OUTPUT_RULE_PROMPT)
                .replace("<OPERATORS>", ops.toString())
                .replace("<NODES>", String.join(", ", ids))
                .replace("<MAX>", String.valueOf(MAX_QUERIES))
                .replace("<HINTS>", excerpt)
                .replace("<PREVIOUS>", previous == null || previous.isBlank() ? "(none: this is the first question)" : truncate(previous, HINT_CHARS));
    }

    // ---- tools mode -------------------------------------------------------------------

    /**
     * One tool per operator, in catalogue order, then {@link #NO_QUERY}, as the Chat
     * Completions {@code tools} array: {@code {"type": "function", "function": {name,
     * description, parameters, strict: true}}}. Node arguments are enums of this graph's ids (when there are at
     * most {@link #ENUM_LIMIT}); {@code edges-of-type} takes the edge types; the edit
     * operators take the user's spellings, since the node being added is not on the
     * graph yet. Strict mode needs every property required and no extras.
     */
    public static JSONArray toolDefinitions(DependencyGraph graph) {
        List<String> ids = new ArrayList<>();
        for (DependencyGraph.Node n : graph.getNodes()) ids.add(n.id);
        boolean enumerate = !ids.isEmpty() && ids.size() <= ENUM_LIMIT;
        JSONArray tools = new JSONArray();
        for (Map.Entry<String, Integer> op : GraphQuery.OPS.entrySet()) {
            String name = op.getKey();
            int arity = op.getValue();
            JSONObject props = new JSONObject();
            List<String> required = new ArrayList<>();
            if (GraphQuery.EDIT_OPS.contains(name)) {
                if ("add-node".equals(name)) {
                    props.put("name", new JSONObject().put("type", "string").put("description", "the node's name as the user wrote it"));
                    required.add("name");
                } else {
                    props.put("caller", new JSONObject().put("type", "string")
                            .put("description", "the calling service as the user wrote it; \"\" if the user did not name it"));
                    props.put("callee", new JSONObject().put("type", "string").put("description", "the called service as the user wrote it"));
                    required.add("caller");
                    required.add("callee");
                }
            } else if ("edges-of-type".equals(name)) {
                props.put("type", new JSONObject().put("type", "string").put("enum", GraphQuery.EDGE_TYPES));
                required.add("type");
            } else if (arity == GraphQuery.VARIADIC) {
                JSONObject item = new JSONObject().put("type", "string");
                if (enumerate) item.put("enum", ids);
                props.put("seeds", new JSONObject().put("type", "array").put("items", item)
                        .put("description", "1 to " + GraphQuery.MAX_SEEDS + " node ids of the services in the flow, feature or group"));
                required.add("seeds");
            } else {
                for (int i = 0; i < arity; i++) {
                    String param = arity == 1 ? "node" : i == 0 ? "source" : "target";
                    JSONObject p = new JSONObject().put("type", "string").put("description", "a node id from the graph");
                    if (enumerate) p.put("enum", ids);
                    props.put(param, p);
                    required.add(param);
                }
            }
            tools.put(tool(name, describe(name), props, required));
        }
        tools.put(tool(NO_QUERY, "the question cannot be answered from the graph structure: small talk, the report's own text or "
                + "how it was made, performance numbers, source code, licences, configuration values, ownership, general knowledge. "
                + "Call this alone when none of the other tools applies; never alongside another tool.", new JSONObject(), List.of()));
        return tools;
    }

    /**
     * Plain schemas only: no {@code $defs}/{@code $ref}. Round two (2026-12-06) shared the
     * node enum between {@code path}'s two arguments through {@code $ref} with a sibling
     * {@code description}; the API rejected every request (148 of 148 failed), and the
     * saving was one enum copy. Two copies it is.
     */
    private static JSONObject tool(String name, String description, JSONObject props, List<String> required) {
        JSONObject parameters = new JSONObject()
                .put("type", "object")
                .put("properties", props)
                .put("required", required)
                .put("additionalProperties", false);
        return new JSONObject().put("type", "function").put("function", new JSONObject()
                .put("name", name)
                .put("description", description)
                .put("parameters", parameters)
                .put("strict", true));
    }

    /**
     * The plan in the assistant message's {@code tool_calls}, each call turned into the
     * {@code {"op", "args"}} item {@link GraphQuery#parse} validates, so a call naming a
     * node the graph does not have is dropped exactly as in prompt mode. A message with
     * no calls but a JSON array in its text (a model that answered in prose anyway) is
     * read as prompt mode would read it. A {@link #NO_QUERY} call means an empty plan, even
     * beside other calls: the model said the graph cannot answer, and not answering is the
     * safe side.
     */
    public static List<GraphQuery> queriesFromToolCalls(JSONObject message, DependencyGraph graph) {
        if (message == null || graph == null) return List.of();
        JSONArray calls = message.optJSONArray("tool_calls");
        JSONArray plan = new JSONArray();
        if (calls != null) {
            for (int i = 0; i < calls.length(); i++) {
                JSONObject call = calls.optJSONObject(i);
                JSONObject fn = call == null ? null : call.optJSONObject("function");
                if (fn == null) continue;
                String op = fn.optString("name", "").trim().toLowerCase(Locale.ROOT).replace('_', '-');
                if (NO_QUERY.equals(op)) return List.of();
                JSONObject arguments;
                try {
                    Object raw = fn.opt("arguments");
                    arguments = raw instanceof JSONObject o ? o : new JSONObject(String.valueOf(raw == null ? "{}" : raw));
                } catch (Exception e) {
                    arguments = new JSONObject();
                }
                plan.put(new JSONObject().put("op", op).put("args", argsInOrder(op, arguments)));
            }
        }
        if (plan.isEmpty()) return GraphQuery.parse(message.optString("content", ""), graph);
        return GraphQuery.parse(plan.toString(), graph);
    }

    /** The call's named arguments in the positional order the operator takes them. */
    static JSONArray argsInOrder(String op, JSONObject arguments) {
        JSONArray args = new JSONArray();
        Integer arity = GraphQuery.OPS.get(op);
        if (arity == null || arguments == null) return args;
        if ("add-node".equals(op)) {
            args.put(arguments.optString("name", ""));
        } else if (GraphQuery.EDIT_OPS.contains(op)) {
            args.put(arguments.optString("caller", ""));
            args.put(arguments.optString("callee", ""));
        } else if ("edges-of-type".equals(op)) {
            args.put(arguments.optString("type", ""));
        } else if (arity == GraphQuery.VARIADIC) {
            JSONArray seeds = arguments.optJSONArray("seeds");
            if (seeds != null) for (int i = 0; i < seeds.length(); i++) args.put(seeds.optString(i, ""));
        } else if (arity == 1) {
            args.put(arguments.optString("node", ""));
        } else if (arity == 2) {
            args.put(arguments.optString("source", ""));
            args.put(arguments.optString("target", ""));
        }
        // A model that renamed the properties: fall back to whatever strings it sent, in key order.
        boolean allBlank = true;
        for (int i = 0; i < args.length(); i++) if (!args.optString(i, "").isBlank()) allBlank = false;
        if (allBlank && arity != 0) {
            args = new JSONArray();
            List<String> keys = new ArrayList<>(arguments.keySet());
            java.util.Collections.sort(keys);
            for (String k : keys) {
                Object v = arguments.opt(k);
                if (v instanceof String s && !s.isBlank()) args.put(s);
                else if (v instanceof JSONArray a) for (int i = 0; i < a.length(); i++) args.put(a.optString(i, ""));
            }
        }
        return args;
    }

    private static List<String> toolCallNames(JSONObject message) {
        List<String> names = new ArrayList<>();
        JSONArray calls = message == null ? null : message.optJSONArray("tool_calls");
        if (calls == null) return names;
        for (int i = 0; i < calls.length(); i++) {
            JSONObject fn = calls.optJSONObject(i) == null ? null : calls.optJSONObject(i).optJSONObject("function");
            if (fn != null) names.add(fn.optString("name", "?") + fn.optString("arguments", ""));
        }
        return names;
    }

    /** Enough for the passages that name a flow's services; the planner call stays small. */
    static final int HINT_CHARS = 4000;

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "\n…";
    }

    private static String describe(String op) {
        switch (op) {
            case "dependencies-of": return "what a node directly calls / uses";
            case "dependents-of": return "who directly calls a node";
            case "impact-of": return "everything transitively affected if a node fails or changes";
            case "startup-needs": return "everything that must be running before a node works";
            case "path": return "shortest call path between two nodes";
            case "edges-of-type": return "all edges of one type: sync-http, db, async, external";
            case "db-users": return "which services use which database, with confidence level";
            case "observed-edges": return "edges Istio actually observed at runtime";
            case "unobserved-edges": return "edges declared in code/docs but never observed";
            case "uncovered": return "the coverage figure and the business edges traffic never exercised";
            case "mentioned-only": return "edges with no usage signal (only mentioned in docs)";
            case "undeployed": return "workloads referenced but not running in the cluster";
            case "deploy-order": return "start-up / deployment order implied by the graph";
            case "externals": return "external hosts and who calls them";
            case "async": return "message-broker relationships";
            case "subgraph": return "draw the part of the graph around the given nodes (a flow, a feature, a named group); code adds the paths between them and their one-hop neighbours";
            case "add-edge": return "the user asks to ADD an edge to the graph: [caller, callee] in call direction, names as the user wrote them (\"\" for a caller the user did not name)";
            case "add-node": return "the user asks to ADD a node to the graph: [name as the user wrote it]";
            case "remove-edge": return "the user asks to REMOVE an edge that is on the graph and wrong: [caller, callee] in call direction, names as the user wrote them";
            default: return "";
        }
    }

    private static String loadTemplate() {
        try {
            return new String(FileCopyUtils.copyToByteArray(new ClassPathResource(PROMPT_FILE).getInputStream()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("[WARNING] graph query prompt missing (" + PROMPT_FILE + ")");
            return "Choose up to <MAX> graph queries answering the question. Operators:\n<OPERATORS>\nNodes: <NODES>\n<OUTPUT_RULE>";
        }
    }
}
