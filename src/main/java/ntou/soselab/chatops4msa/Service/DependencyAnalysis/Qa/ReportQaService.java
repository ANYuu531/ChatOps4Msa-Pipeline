package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.RepoWorkspace;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.DependencyAnalysisStateStore;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.CodeGraphMerger;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DotEmitter;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.GraphEdit;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.GraphLayerAssigner;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.GraphvizRenderer;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.MermaidEmitter;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.SubgraphExtractor;
import ntou.soselab.chatops4msa.Service.DiscordService.JDAService;
import ntou.soselab.chatops4msa.Service.NLPService.LLMService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.FileCopyUtils;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * "Ask the report": a conversation, in a Discord thread under each report, grounded in
 * that report's provenance.
 *
 * The teacher's request was that a reader be able to ask about the details after the
 * report is posted, RAG being an acceptable means. This is retrieval-augmented in two
 * layers, following the project's standing rule — deterministic first, the language
 * model only for language:
 * <ol>
 *   <li><b>Graph grounding</b> ({@link GraphGrounding}): the nodes the question names
 *       are looked up in the dependency graph and their facts (edges, provenance,
 *       observed/declared, counts, transitive closure, tiers) are written out by code.
 *       This is where the answers to most dependency questions actually live, and it
 *       cannot hallucinate.</li>
 *   <li><b>Passage retrieval</b> ({@link ChunkRetriever}): the report and the provenance
 *       notes are chunked by heading at archive time; the passages relevant to the
 *       question are selected by BM25, fused with embedding similarity when vectors
 *       are available. This supplies the wording, roles, limitations and file:line
 *       references the graph does not carry.</li>
 * </ol>
 * The model receives both, the recent turns of the thread, and a prompt that binds it
 * to the context and to the confidence levels. Its output is one message in the thread.
 *
 * Why a thread rather than the existing mention-and-intent flow: the intent flow ends
 * in a Perform button per capability, which is right for an action and wrong for a
 * question. A thread needs no mention, keeps every question next to the report it is
 * about, and gives the conversation history a natural boundary.
 *
 * <p>The thread also takes changes: "add an edge from X to Y" opens a
 * {@link GraphEditDialogue}, which asks for what the request left open, searches the
 * repository for the pair ({@link EvidenceFinder}), and on confirmation adds the edge to
 * this report's graph and to the repository's remembered edits.
 */
@Service
public class ReportQaService {

    private static final String PROMPT_FILE = "prompts/report_qa.txt";
    /** Discord's message limit is 2000; leave room for a continuation marker. */
    private static final int DISCORD_CHUNK = 1900;
    /** Turns of history (user+assistant pairs) handed back to the model. */
    private static final int HISTORY_TURNS = 6;
    private static final int HISTORY_KEEP = 40;
    private static final int PASSAGE_BUDGET_CHARS = 24000;
    /** Passages shown to the planner: enough to find the one that describes a flow. */
    private static final int PLANNER_HINT_PASSAGES = 3;
    /** Pictures per answer; a plan holds at most three queries, and two pictures already compete. */
    private static final int MAX_PICTURES = 2;

    /** The provenance stages worth archiving, label → checkpoint key. Raw JSON stages are not: the graph already holds them. */
    private static final Map<String, String> PROVENANCE_STAGES = new java.util.LinkedHashMap<>();

    static {
        PROVENANCE_STAGES.put("docs+code notes", DependencyAnalysisStateStore.STAGE_MERGED_NOTES);
        PROVENANCE_STAGES.put("code extraction", DependencyAnalysisStateStore.STAGE_CODE);
        PROVENANCE_STAGES.put("kubernetes/istio notes", DependencyAnalysisStateStore.STAGE_K8S);
        PROVENANCE_STAGES.put("istio runtime edge ledger", DependencyAnalysisStateStore.STAGE_TRAFFIC);
        PROVENANCE_STAGES.put("istio egress ledger", DependencyAnalysisStateStore.STAGE_EGRESS);
        PROVENANCE_STAGES.put("traffic run report", DependencyAnalysisStateStore.STAGE_TRAFFIC_REPORT);
        PROVENANCE_STAGES.put("health check", DependencyAnalysisStateStore.STAGE_HEALTH);
    }

    private final ReportArchiveStore store;
    private final DependencyAnalysisStateStore stateStore;
    private final LLMService llmService;
    private final JDAService jdaService;
    private final GraphQueryPlanner planner;
    private final SemanticRouter router;
    private final QuestionRefiner refiner;
    private final boolean embeddingsEnabled;
    private final boolean plannerEnabled;
    private final boolean refinerEnabled;
    private final boolean injectionCheck;
    private final int topK;
    private final String promptTemplate;

    /** Answers run here: a question is an LLM call, seconds long, and must not hold the JDA event thread. */
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "report-qa");
        t.setDaemon(true);
        return t;
    });

    @Autowired
    public ReportQaService(ReportArchiveStore store,
                           DependencyAnalysisStateStore stateStore,
                           LLMService llmService,
                           @Lazy JDAService jdaService,
                           GraphQueryPlanner planner,
                           @Value("${dependency.qa.embeddings:true}") boolean embeddingsEnabled,
                           @Value("${dependency.qa.query-planner:true}") boolean plannerEnabled,
                           @Value("${dependency.qa.injection-check:true}") boolean injectionCheck,
                           @Value("${dependency.qa.top-k:16}") int topK,
                           @Value("${dependency.qa.router.threshold:0.51}") double routerThreshold,
                           @Value("${dependency.qa.router.margin:0.10}") double routerMargin,
                           @Value("${dependency.qa.router.high:0.80}") double routerHigh,
                           @Value("${dependency.qa.question-refiner:true}") boolean refinerEnabled) {
        this.store = store;
        this.stateStore = stateStore;
        this.llmService = llmService;
        this.jdaService = jdaService;
        this.planner = planner;
        this.router = new SemanticRouter(llmService::embed, routerThreshold, routerMargin, routerHigh);
        this.refiner = new QuestionRefiner(router, llmService::embed, (system, user) -> llmService.callAPIFromOutside(
                new JSONArray().put(new JSONObject().put("role", "system").put("content", system))
                        .put(new JSONObject().put("role", "user").put("content", user))));
        this.embeddingsEnabled = embeddingsEnabled;
        this.plannerEnabled = plannerEnabled;
        this.refinerEnabled = refinerEnabled;
        this.injectionCheck = injectionCheck;
        this.topK = topK;
        this.promptTemplate = loadPrompt();
        // The English parser of the direction reading takes ~1.5 s to load: do it now, off the startup thread.
        Thread warm = new Thread(DirectionParser::warmUp, "corenlp-warm-up");
        warm.setDaemon(true);
        warm.start();
    }

    // ---------- opening ----------

    /**
     * Archives a just-posted report and opens its Q&amp;A thread. Never throws: the report
     * has already been delivered, and a failure here must not be reported as a failure
     * of the report.
     */
    public void openQaThread(String userId, DependencyAnalysisStateStore.State state, String mode,
                             String report, DependencyGraph graph, String coverage) {
        try {
            ReportArchive archive = buildArchive(userId, state, mode, report, graph, coverage);
            store.save(archive);

            String intro = "💬 **Ask " + DependencyGraph.TOOL_NAME + " about this report** — `"
                    + archive.repoName + "`"
                    + (archive.namespace.isBlank() ? " (greenfield)" : " · namespace `" + archive.namespace + "`")
                    + "\nReply **in the thread below** — no need to mention the bot. Answers are grounded in the "
                    + "dependency graph and the report's provenance; when something is not in it, "
                    + "I will say so rather than guess.";
            String threadName = truncate("Ask " + DependencyGraph.TOOL_NAME + " · " + shortRepo(archive.repoName), 100);
            String threadId = jdaService.sendChatOpsChannelMessageAndOpenThread(intro, threadName);
            if (threadId == null) {
                System.out.println("[WARNING] report Q&A: could not open a thread; the archive is kept but unreachable.");
                return;
            }
            archive.threadId = threadId;
            store.save(archive);

            jdaService.sendThreadMessage(threadId, starterQuestions(graph, archive));
        } catch (Exception e) {
            System.out.println("[WARNING] report Q&A thread not opened: " + e.getMessage());
        }
    }

    ReportArchive buildArchive(String userId, DependencyAnalysisStateStore.State state, String mode,
                               String report, DependencyGraph graph, String coverage) {
        ReportArchive archive = new ReportArchive();
        archive.id = ReportArchiveStore.newId(userId);
        archive.userId = userId == null ? "" : userId;
        archive.repoName = state == null || state.repoName == null ? "" : state.repoName;
        archive.namespace = state == null || state.namespace == null ? "" : state.namespace;
        archive.mode = mode == null ? "" : mode;
        archive.report = report == null ? "" : report;
        archive.graphJson = graph == null ? new JSONObject() : graph.toJson();
        archive.coverage = coverage == null ? "" : coverage;
        if (state != null) {
            for (Map.Entry<String, String> e : PROVENANCE_STAGES.entrySet()) {
                String text = state.stage(e.getValue());
                if (text != null && !text.isBlank()) archive.provenance.put(e.getKey(), text);
            }
            String rows = state.stage(DependencyAnalysisStateStore.STAGE_CODE_EDGES);
            archive.codeEdges = rows == null ? "" : rows;
        }
        archive.chunks.addAll(chunk(archive));
        if (embeddingsEnabled) embed(archive.chunks);
        return archive;
    }

    /** The corpus: the report first (it is what the user read), then each provenance stage. */
    static List<TextChunk> chunk(ReportArchive archive) {
        List<TextChunk> chunks = new ArrayList<>(ReportChunker.chunk("report", archive.report));
        if (!archive.coverage.isBlank()) chunks.addAll(ReportChunker.chunk("runtime coverage", archive.coverage));
        for (Map.Entry<String, String> e : archive.provenance.entrySet()) {
            chunks.addAll(ReportChunker.chunk(e.getKey(), e.getValue()));
        }
        return chunks;
    }

    /** Best effort: on any failure the chunks simply stay lexical-only. */
    private void embed(List<TextChunk> chunks) {
        if (chunks.isEmpty()) return;
        List<String> texts = new ArrayList<>();
        for (TextChunk c : chunks) texts.add(c.indexedText());
        List<double[]> vectors = llmService.embed(texts);
        if (vectors == null || vectors.size() != chunks.size()) {
            System.out.println("[WARNING] report Q&A: embeddings unavailable; retrieval is lexical only.");
            return;
        }
        for (int i = 0; i < chunks.size(); i++) chunks.get(i).embedding = vectors.get(i);
    }

    /** A few questions the reader can copy, built from the graph so they name real nodes. */
    static String starterQuestions(DependencyGraph graph, ReportArchive archive) {
        String busiest = null;
        int best = -1;
        if (graph != null) {
            for (DependencyGraph.Node n : graph.getNodes()) {
                if (!DependencyGraph.KIND_SERVICE.equals(n.kind)) continue;
                int degree = 0;
                for (DependencyGraph.Edge e : graph.getEdges()) {
                    if (e.source.equals(n.id) || e.target.equals(n.id)) degree++;
                }
                if (degree > best) {
                    best = degree;
                    busiest = n.id;
                }
            }
        }
        String x = busiest == null ? "<service>" : busiest;
        StringBuilder sb = new StringBuilder("Some things you can ask here:\n");
        sb.append("- Who depends on `").append(x).append("`, and what does it depend on?\n");
        sb.append("- `").append(x).append("` 依賴哪些服務？改了它會影響誰？\n");
        if (!"greenfield".equals(archive.mode)) {
            sb.append("- Which edges were declared but never observed at runtime, and why might that be?\n");
        }
        sb.append("- 哪些服務有用到資料庫？證據是什麼？\n");
        sb.append("- 畫出結帳流程相關的服務 / draw the part of the graph around `").append(x).append("`\n");
        sb.append("- What start-up / deployment order does the graph imply?\n");
        sb.append("- What are the limitations of this report?\n");
        return sb.toString();
    }

    // ---------- answering ----------

    public boolean isQaThread(String channelId) {
        return store.isQaThread(channelId);
    }

    /** Answers asynchronously in the thread; the caller returns to the event loop at once. */
    public void ask(String threadId, String userId, String userName, String question) {
        if (question == null || question.isBlank()) return;
        executor.execute(() -> {
            try {
                ReportArchive archive = store.findByThread(threadId);
                if (archive == null) {
                    jdaService.sendThreadMessage(threadId,
                            "This report's archive has expired, so I can no longer answer from its provenance. "
                                    + "Please re-run the dependency analysis.");
                    return;
                }
                System.out.println("[DEBUG] report Q&A from " + userName + " on " + archive.repoName + ": " + question);

                // The same gate the main channel applies. A thread question cannot
                // trigger an action, but it can try to rewrite the answering rules;
                // the prompt refuses that too — this is the belt to that brace.
                if (injectionCheck && llmService.isPromptInjection(question)) {
                    jdaService.sendThreadMessage(threadId,
                            "That reads as an instruction rather than a question about the report, "
                                    + "so I will not act on it. Ask about a service, an edge, the coverage, "
                                    + "or the report's limitations.");
                    return;
                }
                // Two workers may serve two threads at once; two questions in the SAME
                // thread are answered one after the other so the shared history stays
                // a conversation and the archive file is not written by both at once.
                Answer answer;
                synchronized (archive) {
                    answer = respond(archive, question);
                    store.save(archive);
                }
                for (String piece : splitForDiscord(answer.text)) jdaService.sendThreadMessage(threadId, piece);
                postLongResults(threadId, answer);
                postPartialGraphs(threadId, archive, answer);
            } catch (Exception e) {
                e.printStackTrace();
                jdaService.sendThreadMessage(threadId, "```ml\n[ERROR] could not answer: " + e.getMessage() + "```");
            }
        });
    }

    /** The reply text, and what it was computed from — the plan decides whether a picture follows. */
    /** The reply to a command the system cannot carry out ({@link SpeechAct}); English, as only English commands are detected. */
    static final String COMMAND_REPLY = "I can't carry that out: this thread only answers questions about the dependency graph "
            + "and edits the graph itself (add or remove an edge or a node). "
            + "If it helps, ask me which services are involved, for example which services call or depend on the one you named.";

    static final class Answer {
        final String text;
        final DependencyGraph graph;
        final List<GraphQuery> queries;
        /** The complete result of the plan's long queries, posted as a file; empty when none is long. */
        final String attachment;

        Answer(String text, DependencyGraph graph, List<GraphQuery> queries) {
            this(text, graph, queries, "");
        }

        Answer(String text, DependencyGraph graph, List<GraphQuery> queries, String attachment) {
            this.text = text;
            this.graph = graph;
            this.queries = queries;
            this.attachment = attachment;
        }
    }

    /** One question against one archive: builds the grounded context, calls the model, records the turn. */
    String answer(ReportArchive archive, String question) {
        return respond(archive, question).text;
    }

    Answer respond(ReportArchive archive, String question) {
        DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);

        // An edit in progress takes the message as its answer — unless it is not one and
        // reads as a question, which is then answered with the edit kept open.
        String editReminder = "";
        if (archive.pendingEdit != null) {
            GraphEditDialogue.Pending pending = GraphEditDialogue.Pending.fromJson(archive.pendingEdit);
            GraphEditDialogue.Turn turn = GraphEditDialogue.answer(pending, question, editEnv(archive, graph));
            if (turn.understood || !looksLikeQuestion(question)) return editTurn(archive, graph, question, turn);
            editReminder = "\n\n_(" + pending.summary() + " is still open — answer its question, or reply \"cancel\".)_";
        }
        // "Undo" is a word, not a plan: no model decides whether the graph goes back.
        if (archive.pendingEdit == null && UNDO.matcher(question).matches()) return undoTurn(archive, question);

        // One vector serves both the passage retriever and the semantic router.
        double[] questionVector = null;
        if (embeddingsEnabled) {
            List<double[]> v = llmService.embed(List.of(question));
            if (v != null && v.size() == 1) questionVector = v.get(0);
        }

        // NL -> graph query -> deterministic execution: the structured answer for
        // questions that name no node ("which edges were never exercised?") or ask
        // for a traversal ("what breaks if X goes down?"). The semantic router decides
        // by meaning, at no extra call; the model planner takes over only when the
        // router is not confident, and not at all for questions about the report itself.
        List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(question, graph);
        // routeQuestion, in two steps: the masked vector is also what the refiner retrieves examples with.
        double[] routingVector = questionVector == null ? null : router.routingVector(question, questionVector, mentioned);
        // Who plans: the router, the router after the refiner reworded the question, or the planner.
        QuestionRouting routing = QuestionRouting.decide(router, refinerEnabled ? refiner : null, question, routingVector, mentioned,
                previousQuestion(archive), archive.lastPlan, graph);
        if (routing.refined != null) System.out.println("[DEBUG] question refined: " + routing.refined);
        if (!routing.carried.isEmpty()) System.out.println("[DEBUG] follow-up: the previous question's " + routing.carried + " run again beside the route");
        SemanticRouter.Decision routed = routing.decision;
        List<GraphQuery> queries = List.of();
        // On a follow-up that refers back: the previous question's node queries run again beside a whole-system plan.
        List<GraphQuery> carried = routing.carried;
        String planSource;
        if (routing.byRouter()) {
            queries = routed.queries;
            planSource = (routing.rewritten() ? "router after rewrite \"" + routing.refined.rewrite + "\" " : "router ")
                    + routed;
        } else if (plannerEnabled && !(routed != null && routed.skipLlm)) {
            List<GraphQuery> planned = planner.plan(graph, question, plannerHints(archive, question, questionVector), previousTurn(archive));
            queries = routing.withScope(planned, archive.lastPlan, graph);
            carried = queries.subList(planned.size(), queries.size());
            if (!carried.isEmpty()) System.out.println("[DEBUG] follow-up: the previous question's " + carried + " run again beside the plan");
            planSource = "llm" + (routed == null ? "" : ", router " + routed);
        } else {
            planSource = "none" + (routed == null ? "" : ", router " + routed);
        }
        System.out.println("[DEBUG] graph query plan (" + planSource + "): " + queries);
        for (GraphQuery q : queries) {
            if (q.isEdit() && archive.pendingEdit == null) {
                return editTurn(archive, graph, question, GraphEditDialogue.start(q.op, q.args, question, editEnv(archive, graph)));
            }
        }
        queries = queries.stream().filter(q -> !q.isEdit()).toList();
        if (queries.isEmpty() && SpeechAct.isCommand(question, mentioned)) {
            // "restart everything that calls frontend": say what this thread can do instead of answering the query it resembles.
            String reply = COMMAND_REPLY;
            archive.history.add(new JSONObject().put("role", "user").put("content", question));
            archive.history.add(new JSONObject().put("role", "assistant").put("content", reply));
            while (archive.history.size() > HISTORY_KEEP) archive.history.remove(0);
            return new Answer(reply, graph, List.of());
        }
        String queryResults = queryResultsFor(graph, queries, previousQuestion(archive), carried);

        // Nodes the plan named that the question did not spell (the model mapped
        // "the login service" to userservice): their fact sheets are wanted too.
        java.util.Set<String> planned = new java.util.LinkedHashSet<>();
        for (GraphQuery q : queries) {
            if (!"edges-of-type".equals(q.op)) planned.addAll(q.args);
        }
        String context = buildContext(archive, graph, question, questionVector, topK, queryResults, planned);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content",
                promptTemplate + scopeRule(previousQuestion(archive), carried) + "\n\n# CONTEXT\n\n" + context));
        int from = Math.max(0, archive.history.size() - HISTORY_TURNS * 2);
        for (int i = from; i < archive.history.size(); i++) messages.put(archive.history.get(i));
        messages.put(new JSONObject().put("role", "user").put("content", question));

        String reply = llmService.callAPIFromOutside(messages);
        if (reply == null || reply.isBlank()) reply = "(the model returned an empty answer)";
        reply += editReminder;

        archive.history.add(new JSONObject().put("role", "user").put("content", question));
        archive.history.add(new JSONObject().put("role", "assistant").put("content", reply));
        while (archive.history.size() > HISTORY_KEEP) archive.history.remove(0);
        archive.lastPlan = queries.toString();
        return new Answer(reply, graph, queries, GraphQueryEngine.attachment(graph, queries));
    }

    // ---------- graph edits ----------

    /** One dialogue turn: records it, applies a confirmed edit, and asks for its picture. */
    private Answer editTurn(ReportArchive archive, DependencyGraph graph, String question, GraphEditDialogue.Turn turn) {
        archive.pendingEdit = turn.next == null ? null : turn.next.toJson();
        List<GraphQuery> picture = List.of();
        if (turn.applied != null) {
            // The graph as it was, so "undo" can put it back without inverting the edit.
            archive.editHistory.add(new JSONObject().put("edit", turn.applied.toJson()).put("graphBefore", archive.graphJson));
            while (archive.editHistory.size() > EDIT_HISTORY_KEEP) archive.editHistory.remove(0);
            turn.applied.apply(graph);
            GraphLayerAssigner.assign(graph);
            archive.graphJson = graph.toJson();
            List<GraphEdit> remembered = GraphEdit.listFromJson(stateStore.loadProjectEdits(archive.repoName));
            remembered.add(turn.applied);
            stateStore.saveProjectEdits(archive.repoName, GraphEdit.listToJson(remembered));
            System.out.println("[DEBUG] graph edit applied on " + archive.repoName + ": " + turn.applied.describe());
            picture = pictureOf(graph, turn.applied);
        }
        if (turn.next == null) closeCheckout(archive.id);
        return record(archive, question, turn.reply, graph, picture);
    }

    /** "撤銷" / "undo": the last edit of this thread is taken back, in the graph and in the repository's remembered edits. */
    private Answer undoTurn(ReportArchive archive, String question) {
        boolean zh = GraphEditDialogue.hasCjk(question);
        if (archive.editHistory.isEmpty()) {
            return record(archive, question, zh ? "這個 thread 裡沒有可以撤銷的修改。" : "There is no edit in this thread to undo.",
                    DependencyGraph.fromJson(archive.graphJson), List.of());
        }
        JSONObject last = archive.editHistory.remove(archive.editHistory.size() - 1);
        GraphEdit edit = GraphEdit.fromJson(last.optJSONObject("edit") == null ? new JSONObject() : last.optJSONObject("edit"));
        JSONObject before = last.optJSONObject("graphBefore");
        if (before != null) archive.graphJson = before;
        DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
        // The repository forgets it too: the last remembered edit equal to this one.
        List<GraphEdit> remembered = GraphEdit.listFromJson(stateStore.loadProjectEdits(archive.repoName));
        for (int i = remembered.size() - 1; i >= 0; i--) {
            if (remembered.get(i).toJson().similar(edit.toJson())) {
                remembered.remove(i);
                break;
            }
        }
        stateStore.saveProjectEdits(archive.repoName, GraphEdit.listToJson(remembered));
        System.out.println("[DEBUG] graph edit undone on " + archive.repoName + ": " + edit.describe());
        String reply = zh ? "↩️ 已撤銷：" + edit.describe() + "。圖回到這筆修改之前；這個 repo 記住的人工修改也拿掉了這一筆。"
                + (archive.editHistory.isEmpty() ? "" : "（再回「撤銷」可以撤銷更前一筆。）")
                : "↩️ Undone: " + edit.describe() + ". The graph is back to before this edit, and the repository's remembered edits no longer carry it."
                + (archive.editHistory.isEmpty() ? "" : " (Reply \"undo\" again for the one before.)");
        return record(archive, question, reply, graph, pictureOf(graph, edit));
    }

    /** The part of the graph an edit touched, for the picture that follows it; nodes no longer on the graph are left out. */
    private static List<GraphQuery> pictureOf(DependencyGraph graph, GraphEdit edit) {
        List<String> seeds = new ArrayList<>();
        for (String id : List.of(edit.source, edit.target)) if (!id.isBlank() && graph.findNode(id) != null && !seeds.contains(id)) seeds.add(id);
        return seeds.isEmpty() ? List.of() : List.of(new GraphQuery("subgraph", seeds));
    }

    private static Answer record(ReportArchive archive, String question, String reply, DependencyGraph graph, List<GraphQuery> picture) {
        archive.history.add(new JSONObject().put("role", "user").put("content", question));
        archive.history.add(new JSONObject().put("role", "assistant").put("content", reply));
        while (archive.history.size() > HISTORY_KEEP) archive.history.remove(0);
        archive.lastPlan = "";
        return new Answer(reply, graph, picture);
    }

    /** Edits this thread can still take back; each keeps a copy of the graph. */
    private static final int EDIT_HISTORY_KEEP = 20;
    private static final java.util.regex.Pattern UNDO = java.util.regex.Pattern.compile(
            "(?i)^\\s*(撤銷|復原|還原|undo|revert)\\s*(上一筆|上一個|上一步|剛剛|剛才|那一?筆|那條|那個|the last|last|previous|that)?\\s*的?\\s*"
                    + "(修改|新增|刪除|編輯|edit|change|one|edge|removal|addition)?\\s*[。.!！]?\\s*$");

    /** A message that asks rather than answers: it ends in a question mark. */
    static boolean looksLikeQuestion(String text) {
        String t = text == null ? "" : text.trim();
        return t.endsWith("?") || t.endsWith("？");
    }

    /** The repository checkout an edit dialogue searches, cloned on its first search and kept until it ends. */
    private static final class Checkout {
        final RepoWorkspace workspace;
        final EvidenceFinder.Context context;
        final java.time.Instant at = java.time.Instant.now();

        Checkout(RepoWorkspace workspace, EvidenceFinder.Context context) {
            this.workspace = workspace;
            this.context = context;
        }
    }

    /** Long enough for a dialogue; an abandoned one does not keep a clone on disk for longer. */
    private static final java.time.Duration CHECKOUT_TTL = java.time.Duration.ofMinutes(30);
    private final Map<String, Checkout> checkouts = new java.util.concurrent.ConcurrentHashMap<>();

    private GraphEditDialogue.Env editEnv(ReportArchive archive, DependencyGraph graph) {
        return new GraphEditDialogue.Env() {
            @Override
            public DependencyGraph graph() {
                return graph;
            }

            @Override
            public List<EvidenceFinder.Evidence> search(String source, String target) {
                Checkout c = checkout(archive, graph);
                return c == null ? null : EvidenceFinder.find(c.workspace.getRoot(), c.context, source, target);
            }

            @Override
            public String readLine(String file, int line) {
                Checkout c = checkout(archive, graph);
                if (c == null) return null;
                java.nio.file.Path root = c.workspace.getRoot().normalize();
                java.nio.file.Path path = root.resolve(file).normalize();
                return path.startsWith(root) ? EvidenceFinder.lineOf(path, line) : null;
            }

            @Override
            public String user() {
                return archive.userId;
            }

            @Override
            public String now() {
                return java.time.LocalDate.now().toString();
            }
        };
    }

    private Checkout checkout(ReportArchive archive, DependencyGraph graph) {
        java.time.Instant now = java.time.Instant.now();
        checkouts.entrySet().removeIf(e -> {
            boolean old = java.time.Duration.between(e.getValue().at, now).compareTo(CHECKOUT_TTL) > 0;
            if (old) e.getValue().workspace.close();
            return old;
        });
        Checkout existing = checkouts.get(archive.id);
        if (existing != null) return existing;
        if (archive.repoName == null || archive.repoName.isBlank()) return null;
        RepoWorkspace workspace = RepoWorkspace.clone(archive.repoName);
        if (!workspace.isCloned()) {
            System.out.println("[WARNING] graph edit: cannot clone " + archive.repoName + ": " + workspace.getFailure());
            workspace.close();
            return null;
        }
        // Ownership is asked of the graph the merge started from: none, for a static run.
        DependencyGraph start = "greenfield".equals(archive.mode) || archive.namespace.isBlank() ? new DependencyGraph("") : graph;
        List<CodeGraphMerger.Unresolved> residue = CodeGraphMerger.merge(
                start.getNodes().isEmpty() ? new DependencyGraph("") : DependencyGraph.fromJson(start.toJson()),
                archive.codeEdges, archive.repoName);
        EvidenceFinder.Context context = new EvidenceFinder.Context(graph,
                CodeGraphMerger.fileOwners(start, archive.codeEdges, archive.repoName),
                EvidenceFinder.filesWithRows(archive.codeEdges), residue);
        Checkout c = new Checkout(workspace, context);
        checkouts.put(archive.id, c);
        return c;
    }

    private void closeCheckout(String archiveId) {
        Checkout c = checkouts.remove(archiveId);
        if (c != null) c.workspace.close();
    }

    /** The thread's previous question; empty on the first one. */
    static String previousQuestion(ReportArchive archive) {
        for (int i = archive.history.size() - 1; i >= 0; i--) {
            JSONObject m = archive.history.get(i);
            if ("user".equals(m.optString("role"))) return m.optString("content", "");
        }
        return "";
    }

    /** The previous question and the queries it ran, for the planner; empty on the first question. */
    static String previousTurn(ReportArchive archive) {
        String lastQuestion = previousQuestion(archive);
        if (lastQuestion.isBlank()) return "";
        return "question: " + lastQuestion + "\nqueries: " + (archive.lastPlan.isBlank() ? "[]" : archive.lastPlan);
    }

    /** The few passages most relevant to the question, for the planner to pick a flow's services from. */
    static String plannerHints(ReportArchive archive, String question, double[] questionVector) {
        StringBuilder sb = new StringBuilder();
        for (TextChunk hit : ChunkRetriever.retrieve(archive.chunks, question, questionVector, PLANNER_HINT_PASSAGES, GraphQueryPlanner.HINT_CHARS)) {
            sb.append(hit.render()).append("\n\n");
        }
        return sb.toString();
    }

    // ---------- long results ----------

    /**
     * The query results as the model reads them: every result, and — when one is too long
     * for a chat message — the note that the tool delivers it whole as a file.
     */
    static String queryResultsFor(DependencyGraph graph, List<GraphQuery> queries) {
        return GraphQueryEngine.execute(graph, queries) + GraphQueryEngine.attachmentNote(graph, queries);
    }

    /** The same, headed by the scope block when {@code carried} queries were run again beside a follow-up's whole-system list. */
    static String queryResultsFor(DependencyGraph graph, List<GraphQuery> queries, String previousQuestion, List<GraphQuery> carried) {
        return GraphQueryEngine.scopeBlock(graph, queries, carried, previousQuestion) + queryResultsFor(graph, queries);
    }

    /**
     * One more rule for the answer model when a follow-up refers back and the previous
     * question's node queries were run again beside a whole-system list. Told which result was
     * the scope, the model narrowed 1 of 3 replies (round five, 2026-11-30, note under the
     * results), 3 of 4 (round six, 12-01, same note) and 2 of 4 with one service wrongly placed
     * in the scope (round seven, 12-01, as a rule here). Since then the intersection is computed
     * by {@link GraphQueryEngine#scopeBlock} and written first under GRAPH FACTS; this rule only
     * says to lead with it. Round eight (12-01): 4 of 4 replies in scope, but told to use the
     * block's words the model copied its English heading into Chinese answers, so the rule now
     * asks for the question's language and no heading. Empty when nothing was carried.
     */
    static String scopeRule(String previousQuestion, List<GraphQuery> carried) {
        if (carried == null || carried.isEmpty()) return "";
        return "\n- THIS QUESTION IS SCOPED: it follows \"" + previousQuestion + "\" and refers back to it. GRAPH FACTS starts"
                + " with a block \"Scope of this follow-up (computed by code)\" that already names the scope's services and"
                + " which of them the whole-system result lists. Lead with what that block says — the scope's services and"
                + " what is or is not among them — then one line on what the rest of the system adds. Say it in your own"
                + " words and in the language of the question (the block is English; a Chinese question gets a Chinese"
                + " answer); do not repeat the block's heading. Never answer with the whole-system list alone, and never"
                + " place a service in the scope that the block does not name.\n";
    }

    /** Everything the thread receives for an answer, as text: the reply, then the attached list. */
    static String delivered(String reply, String attachment) {
        return attachment == null || attachment.isBlank() ? reply : reply + "\n\n" + attachment;
    }

    static String longResultsCaption(DependencyGraph graph, List<GraphQuery> queries) {
        List<GraphQuery> longOnes = GraphQueryEngine.longQueries(graph, queries);
        return "Complete result of " + longOnes + ", computed from the graph by code — the reply above shows examples only.";
    }

    /** Posts the complete result of the plan's long queries. Never throws: the text answer is already out. */
    private void postLongResults(String threadId, Answer answer) {
        if (answer.attachment == null || answer.attachment.isBlank()) return;
        try {
            jdaService.sendThreadFiles(threadId, longResultsCaption(answer.graph, answer.queries),
                    Map.of(GraphQueryEngine.ATTACHMENT_NAME, answer.attachment.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            System.out.println("[WARNING] long query result not posted: " + e.getMessage());
        }
    }

    // ---------- partial graphs ----------

    /** Posts a picture for each subgraph the plan ran. Never throws: the text answer is already out. */
    private void postPartialGraphs(String threadId, ReportArchive archive, Answer answer) {
        int posted = 0;
        for (GraphQuery q : answer.queries) {
            if (!"subgraph".equals(q.op) || posted == MAX_PICTURES) continue;
            try {
                SubgraphExtractor.Result slice = SubgraphExtractor.extract(answer.graph, q.args);
                if (slice.isEmpty()) continue;
                jdaService.sendThreadFiles(threadId, partialGraphCaption(slice), partialGraphFiles(slice, archive.repoName));
                posted++;
            } catch (Exception e) {
                System.out.println("[WARNING] partial graph not posted: " + e.getMessage());
            }
        }
    }

    /** PNG when Graphviz is available, and the Mermaid source either way — the same pair the full graph gets. */
    static Map<String, byte[]> partialGraphFiles(SubgraphExtractor.Result slice, String repoName) {
        String base = "partial-" + String.join("-", slice.seeds.subList(0, Math.min(3, slice.seeds.size())))
                .replaceAll("[^A-Za-z0-9._-]", "_");
        String title = partialGraphTitle(slice, repoName);
        Map<String, byte[]> files = new java.util.LinkedHashMap<>();
        byte[] png = GraphvizRenderer.toPng(DotEmitter.emit(slice.graph, title, new java.util.HashSet<>(slice.seeds)));
        if (png != null) files.put(base + ".png", png);
        files.put(base + ".mmd", MermaidEmitter.emit(slice.graph).getBytes(StandardCharsets.UTF_8));
        return files;
    }

    /**
     * The picture's own title. The truncation belongs here, not only in the message beside
     * it: the picture is what gets copied into a slide or a thesis, where the caption does
     * not follow it, and a reader who cannot see that a slice is cut reads it as the whole.
     */
    static String partialGraphTitle(SubgraphExtractor.Result slice, String repoName) {
        String title = DependencyGraph.TOOL_NAME + " — partial graph · " + truncate(shortRepo(repoName), 40);
        if (slice.omitted.isEmpty()) return title;
        int shown = slice.graph.getNodes().size();
        return title + " · " + shown + " of " + (shown + slice.omitted.size())
                + " nodes shown, limit " + SubgraphExtractor.MAX_NODES;
    }

    static String partialGraphCaption(SubgraphExtractor.Result slice) {
        StringBuilder sb = new StringBuilder("🧩 **Partial graph** — seeds (orange outline): ");
        for (int i = 0; i < slice.seeds.size(); i++) sb.append(i == 0 ? "" : ", ").append('`').append(slice.seeds.get(i)).append('`');
        sb.append("\n").append(slice.connectors.size()).append(" node(s) on paths between seeds, ")
                .append(slice.neighbours.size()).append(" one-hop neighbour(s); edges are the full graph's own. ")
                .append("Solid = observed at runtime · dashed = code/doc · dotted = declared only.");
        if (!slice.omitted.isEmpty()) {
            // Name what was cut, not just how much: a reader who can see which neighbours
            // are missing can ask for them; a bare count reads as "nothing important".
            int shown = slice.graph.getNodes().size();
            sb.append("\n_Cut to fit: ").append(shown).append(" of ").append(shown + slice.omitted.size())
                    .append(" nodes drawn (limit ").append(SubgraphExtractor.MAX_NODES).append("). Left out: ")
                    .append(String.join(", ", slice.omitted.subList(0, Math.min(5, slice.omitted.size()))))
                    .append(slice.omitted.size() > 5 ? ", …" : "").append("._");
        }
        return sb.toString();
    }

    /**
     * The context block, in authority order: metadata, graph facts, coverage, passages.
     * Pure function of its inputs, so tests can pin what the model is shown.
     */
    static String buildContext(ReportArchive archive, DependencyGraph graph, String question,
                               double[] questionVector, int topK) {
        return buildContext(archive, graph, question, questionVector, topK, "");
    }

    /**
     * @param queryResults the executed graph-query plan (Markdown), or empty when the
     *                     planner chose no query or is disabled
     */
    static String buildContext(ReportArchive archive, DependencyGraph graph, String question,
                               double[] questionVector, int topK, String queryResults) {
        return buildContext(archive, graph, question, questionVector, topK, queryResults, List.of());
    }

    /** @param extraNodeIds nodes named by the query plan but not spelled in the question */
    static String buildContext(ReportArchive archive, DependencyGraph graph, String question,
                               double[] questionVector, int topK, String queryResults,
                               java.util.Collection<String> extraNodeIds) {
        StringBuilder sb = new StringBuilder();
        sb.append("## Report\n");
        sb.append("- Tool: ").append(DependencyGraph.TOOL_NAME).append('\n');
        sb.append("- Repository: ").append(archive.repoName).append('\n');
        sb.append("- Namespace: ").append(archive.namespace.isBlank() ? "(none — greenfield, static analysis)" : archive.namespace).append('\n');
        sb.append("- Mode: ").append(archive.mode).append('\n');
        sb.append("- Generated: ").append(DateTimeFormatter.ISO_INSTANT.format(archive.createdAt)).append("\n\n");

        sb.append("# 1. GRAPH FACTS (computed from the dependency graph; authoritative)\n\n");
        if (queryResults != null && !queryResults.isBlank()) {
            sb.append("## Query results (graph queries selected for this question, executed by code)\n\n");
            sb.append(queryResults).append('\n');
        }
        sb.append(GraphGrounding.ground(graph, question, extraNodeIds)).append('\n');

        sb.append("# 2. RUNTIME COVERAGE (computed; authoritative)\n\n");
        if ("greenfield".equals(archive.mode) || archive.namespace.isBlank()) {
            // The channel's coverage message exists for a static run too (0 of N), but
            // handing the model "0%" invites it to report a measurement that never happened.
            sb.append("NOT MEASURED: greenfield (static) run — no cluster, no traffic driven, nothing observed. "
                    + "Every edge is declared-only. Do not present any coverage percentage as a result.\n\n");
        } else {
            sb.append(archive.coverage.isBlank()
                    ? "Not measured (no service-to-service edges to score).\n\n"
                    : archive.coverage + "\n\n");
        }

        sb.append("# 3. RETRIEVED PASSAGES (report + provenance notes, selected for this question)\n\n");
        List<TextChunk> hits = ChunkRetriever.retrieve(archive.chunks, question, questionVector, topK, PASSAGE_BUDGET_CHARS);
        if (hits.isEmpty()) {
            sb.append("No passage of the report matched the question's terms.\n");
        } else {
            for (TextChunk hit : hits) sb.append(hit.render()).append("\n\n");
        }
        return sb.toString();
    }

    // ---------- helpers ----------

    /** Splits on line boundaries so no piece exceeds Discord's message limit. */
    static List<String> splitForDiscord(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            out.add("(empty answer)");
            return out;
        }
        StringBuilder current = new StringBuilder();
        for (String line : text.split("\n")) {
            while (line.length() > DISCORD_CHUNK) {
                if (current.length() > 0) {
                    out.add(current.toString());
                    current.setLength(0);
                }
                out.add(line.substring(0, DISCORD_CHUNK));
                line = line.substring(DISCORD_CHUNK);
            }
            if (current.length() + line.length() + 1 > DISCORD_CHUNK) {
                out.add(current.toString());
                current.setLength(0);
            }
            if (current.length() > 0) current.append('\n');
            current.append(line);
        }
        if (current.length() > 0) out.add(current.toString());
        return out;
    }

    private static String shortRepo(String repo) {
        if (repo == null) return "";
        int slash = repo.lastIndexOf('/');
        return slash >= 0 && slash < repo.length() - 1 ? repo.substring(slash + 1) : repo;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private static String loadPrompt() {
        try {
            ClassPathResource resource = new ClassPathResource(PROMPT_FILE);
            return new String(FileCopyUtils.copyToByteArray(resource.getInputStream()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("[WARNING] report Q&A prompt missing (" + PROMPT_FILE + "); using a minimal one.");
            return "Answer questions about the dependency-analysis report using only the CONTEXT below. "
                    + "Never invent facts; say when the context does not contain the answer.";
        }
    }
}
