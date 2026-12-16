package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Routes a question to a graph-query intent by meaning rather than by keyword.
 *
 * Each intent carries a handful of example phrasings in both languages. The examples
 * are embedded once; a question is scored against every example by cosine and takes
 * the intent of its nearest one, provided the score clears a threshold and beats the
 * runner-up intent by a margin. The question's vector is the one the passage
 * retriever already computes, so routing costs no extra call.
 *
 * Why this replaced the keyword rules: the rules were an enumeration, and the first
 * real run produced two phrasings the enumeration had not thought of within four
 * questions. Examples generalise — a paraphrase lands near the examples it means —
 * and adding an intent is adding sentences, not regular expressions. What remains
 * rule-shaped is one negation check, because "edges that were observed" and "edges
 * that were NOT observed" sit close together in embedding space and mean opposite
 * things.
 *
 * When the router is not confident, the caller may first let {@link QuestionRefiner}
 * reword the question towards the nearest examples ({@link #shortlist}) and route the
 * rewording through this same decision; failing that, it falls back to the model
 * planner, which sees the node ids and handles what neither examples nor rules
 * anticipated.
 *
 * A request to change the graph ("add an edge from X to Y") is not an intent here: the
 * intents and their thresholds were calibrated on questions, and an edit request reads
 * like the path question "does X call Y?". So edit phrasings ({@link #EDIT_EXAMPLES}) are
 * scored apart, and only veto: a message nearer to them than to every question intent
 * is never answered by the router, and goes to the planner, which can open the edit.
 * Requests about the report text itself ({@link #OFF_TOPIC_EXAMPLES}: translate it, shorten
 * it) veto the same way — the 2026-12-07 hard hold-out routed "翻成英文" to about-report.
 */
public final class SemanticRouter {

    /** Anything that turns texts into vectors; {@code null} on failure. */
    public interface Embedder {
        List<double[]> embed(List<String> texts);
    }

    /** One routable meaning: the queries it expands to and the phrasings that mean it. */
    public static final class Intent {
        public final String name;
        /** Node arguments the ops take: 0, 1 (each named node, up to two) or 2 (a pair). */
        public final int arity;
        public final List<String> ops;
        public final List<String> examples;
        /** True for questions about the report itself: no query, and no planner call either. */
        public final boolean aboutReport;

        Intent(String name, int arity, List<String> ops, boolean aboutReport, String... examples) {
            this.name = name;
            this.arity = arity;
            this.ops = ops;
            this.aboutReport = aboutReport;
            this.examples = List.of(examples);
        }
    }

    public static final class Decision {
        public final String intent;
        public final double score;
        public final String runnerUp;
        public final double runnerUpScore;
        public final boolean confident;
        public final List<GraphQuery> queries;
        public final boolean skipLlm;
        /**
         * The message reads as a request — to change the graph, or about the report text — more than
         * as any question (score of the nearest edit or off-topic phrasing). Never answered by the router.
         */
        public final boolean editLike;
        public final double editScore;
        /**
         * The intent needs a node the question did not name ("what breaks if the login
         * service fails?"): not confident, and no rewording can supply the id — only the
         * planner, which sees the ids, can.
         */
        public final boolean missingNode;

        Decision(String intent, double score, String runnerUp, double runnerUpScore,
                 boolean confident, List<GraphQuery> queries, boolean skipLlm) {
            this(intent, score, runnerUp, runnerUpScore, confident, queries, skipLlm, false, Double.NEGATIVE_INFINITY, false);
        }

        Decision(String intent, double score, String runnerUp, double runnerUpScore,
                 boolean confident, List<GraphQuery> queries, boolean skipLlm, boolean editLike, double editScore,
                 boolean missingNode) {
            this.intent = intent;
            this.score = score;
            this.runnerUp = runnerUp;
            this.runnerUpScore = runnerUpScore;
            this.confident = confident;
            this.queries = queries;
            this.skipLlm = skipLlm;
            this.editLike = editLike;
            this.editScore = editScore;
            this.missingNode = missingNode;
        }

        /** The same decision with more queries to run (a follow-up's scope carried over). */
        Decision withQueries(List<GraphQuery> all) {
            return new Decision(intent, score, runnerUp, runnerUpScore, confident, all, skipLlm, editLike, editScore, missingNode);
        }

        /** The same decision, vetoed: not confident, no queries, the planner decides. */
        Decision asEdit(double edit) {
            return new Decision(intent, score, runnerUp, runnerUpScore, false, List.of(), false, true, edit, missingNode);
        }

        /**
         * Vetoed like {@link #asEdit}: the message is a command ({@link SpeechAct}: "restart everything that calls X"),
         * not a question. The router does not answer it and the refiner does not reword it; the planner is still
         * asked, because a command may be an edit of the graph, and only an edit plan is kept.
         */
        Decision asCommand() {
            return new Decision(intent, score, runnerUp, runnerUpScore, false, List.of(), false, true, Double.POSITIVE_INFINITY, missingNode);
        }

        /** True when {@link #asCommand} vetoed this decision. */
        public boolean command() {
            return editLike && Double.isInfinite(editScore) && editScore > 0;
        }

        @Override
        public String toString() {
            if (command()) return String.format(Locale.ROOT, "%s %.2f (next %s %.2f) command", intent, score, runnerUp, runnerUpScore);
            return String.format(Locale.ROOT, "%s %.2f (next %s %.2f)%s", intent, score, runnerUp, runnerUpScore,
                    confident ? "" : " unsure")
                    + (editLike ? String.format(Locale.ROOT, " edit-like %.2f", editScore) : "");
        }
    }

    public static final List<Intent> INTENTS = List.of(
            new Intent("dependencies-of", 1, List.of("dependencies-of"), false,
                    "X 依賴哪些服務？", "X 依賴誰？", "X 會呼叫誰？", "X 用到了什麼？", "X 的下游有哪些？", "X 需要連到哪些東西？", "X 靠哪些服務運作？",
                    "what does X depend on?", "what does X call?", "which services does X use?", "what is downstream of X?", "what services does X talk to?", "which services does X go to?"),
            new Intent("dependents-of", 1, List.of("dependents-of"), false,
                    "誰依賴 X？", "誰會呼叫 X？", "X 的上游是誰？", "哪些服務會用到 X？", "X 被誰呼叫？", "誰在用 X？",
                    "who depends on X?", "who calls X?", "which services use X?", "what is upstream of X?", "which components call X?", "what calls into X?"),
            new Intent("impact-of", 1, List.of("impact-of"), false,
                    "如果 X 掛了會影響誰？", "改了 X 會波及哪些服務？", "X 故障的影響範圍有多大？", "X 停掉之後哪些功能會壞？", "X 出問題誰會受影響？",
                    "what breaks if X goes down?", "who is affected if X fails?", "what is the blast radius of X?", "impact of changing X?", "if X is unavailable, what stops working?"),
            new Intent("startup-needs", 1, List.of("startup-needs"), false,
                    "X 要能運作，前面得先起哪些服務？", "X 啟動前需要哪些東西在跑？", "X 的前置依賴是什麼？", "要讓 X 正常，哪些服務必須先好？",
                    "what must be running before X works?", "what does X need to start?", "prerequisites for X?", "what has to be up for X?"),
            new Intent("path", 2, List.of("path"), false,
                    "X 怎麼連到 Y？", "X 到 Y 的路徑是什麼？", "X 會不會呼叫 Y？", "X 跟 Y 之間怎麼走？", "從 X 到 Y 要經過誰？",
                    "how does X reach Y?", "does X call Y?", "is there a path from X to Y?", "how are X and Y connected?", "can requests from X reach Y?", "which services sit between X and Y?"),
            new Intent("uncovered", 0, List.of("uncovered", "unobserved-edges"), false,
                    "哪些邊沒跑到？", "哪些邊沒有被流量覆蓋？", "哪些邊是宣告了但沒觀測到的？", "哪些邊是程式碼有宣告但流量沒跑到的？", "有宣告但沒有流量經過的呼叫有哪些？", "覆蓋率是多少？", "還有哪些呼叫沒被驅動到？", "流量沒經過哪些邊？",
                    "which edges were never observed at runtime?", "what was not exercised by traffic?", "what is the runtime coverage?", "which declared edges have no traffic?", "which declared calls never got traffic?"),
            new Intent("observed-edges", 0, List.of("observed-edges"), false,
                    "哪些邊有被觀測到？", "哪幾條是 runtime 觀測到的？", "實線的邊有哪些？", "Istio 真的看到哪些呼叫？", "有流量的邊是哪些？",
                    // 2026-12-08: three hard hold-out sentences asked for the observed calls while naming the
                    // declared ones to exclude them ("宣告的不算", "not the declared ones"); the word 宣告 pulled
                    // them to "uncovered" (0.61–0.71 against observed 0.48–0.56). Four contrast phrasings added,
                    // and EXCLUDES_DECLARED below keeps the negation rule from reading "not declared" as "not observed".
                    "真的有流量的呼叫有哪些？宣告的不算", "實際跑起來看到誰打了誰？只要真的發生過的",
                    "which edges did Istio actually observe?", "what was seen at runtime?", "which calls have runtime evidence?", "which calls have a runtime observation?", "list the observed edges", "which dependencies were confirmed by real traffic?",
                    "which calls actually carried traffic, not just the declared ones?", "what did the mesh really see during the run, declared edges aside?"),
            new Intent("db-users", 0, List.of("db-users"), false,
                    "哪些服務有用到資料庫？", "誰會連資料庫？", "資料庫的依賴有哪些？", "哪些服務會寫入 DB？", "資料層的邊有哪些？",
                    "which services use a database?", "who talks to the db?", "what are the datastore dependencies?", "which services persist data?"),
            new Intent("deploy-order", 0, List.of("deploy-order"), false,
                    "建議的部署順序是什麼？", "應該先部署哪個服務？", "啟動順序怎麼排？", "照這張圖要怎麼排上線順序？", "先起哪些、後起哪些？",
                    "what order should we deploy in?", "what is the start-up order?", "what should be brought up first?", "deployment sequence?"),
            new Intent("undeployed", 0, List.of("undeployed"), false,
                    "哪些服務沒部署？", "有引用但沒在跑的服務有哪些？", "叢集裡缺了哪些服務？", "哪些服務在叢集裡沒有對應的 Deployment？", "哪些 workload 沒有在跑？",
                    "which services are not deployed?", "what is referenced but missing from the cluster?", "which workloads are not running?"),
            new Intent("externals", 0, List.of("externals"), false,
                    "有哪些外部依賴？", "有沒有呼叫第三方服務？", "會連到 mesh 外面的有哪些？", "外部主機有哪些？",
                    // 2026-11-10: the hold-out's "這個系統會打到外面的 API 嗎" scored 0.541 against T=0.51 — the
                    // intent had no "打到" (the colloquial "call") and no "外面的 API"; two spellings added.
                    "有沒有打到叢集外面的服務？", "會不會呼叫外面的 API？",
                    "what are the external dependencies?", "does it call any third-party API?", "which external hosts are called?",
                    "does it reach anything outside the cluster?"),
            new Intent("async", 0, List.of("async"), false,
                    "有沒有訊息佇列？", "非同步的邊有哪些？", "有用 Kafka 或 RabbitMQ 嗎？", "誰在發事件、誰在收？", "有沒有透過 queue 溝通的服務？", "服務之間有用佇列傳訊息嗎？",
                    "is there a message broker?", "what asynchronous communication is there?", "any queues or events?", "who publishes and who consumes?"),
            new Intent("mentioned-only", 0, List.of("mentioned-only"), false,
                    "哪些邊只被文件提到？", "只有文件說、沒有程式證據的邊有哪些？", "點線的邊是哪些？", "哪些依賴沒有使用證據？", "哪些邊的信心等級最低？", "哪些邊只有文件出處？",
                    "which edges are mentioned only?", "which edges have no usage evidence?", "what is documented but not evidenced in code?", "which edges are low-confidence?", "which edges have no provenance beyond the docs?"),
            // Without a named node (a flow: "結帳流程") this is never confident, and the
            // model planner picks the seeds from the ids and the report's passages.
            new Intent("subgraph", GraphQuery.VARIADIC, List.of("subgraph"), false,
                    "畫出 X 相關的部分圖", "只畫 X 和 Y 那一塊的圖", "幫我畫 X 周邊的節點", "把 X 附近的依賴圖畫出來", "畫出結帳流程相關的服務", "某個流程會經過哪些服務？畫給我看", "登入流程牽涉到哪些節點？",
                    "draw the part of the graph around X", "show only X and Y in a picture", "draw the checkout flow", "which services are involved in the order flow? draw them", "show me a subgraph of X and its neighbours"),
            new Intent("about-report", 0, List.of(), true,
                    "這份報告有查過叢集嗎？", "這份報告的限制是什麼？", "報告是怎麼產生的？", "收集狀態如何？", "報告和圖有沒有矛盾？", "第 5 節是誰寫的？", "這是 greenfield 還是 runtime？",
                    "what are the limitations of this report?", "was the cluster queried?", "what is the collection status?", "how was this report produced?", "are there conflicts in the report?")
    );

    /**
     * Phrasings of a request to change the graph. Not an intent (see the class comment):
     * they only keep the router from answering such a message as a question.
     */
    public static final List<String> EDIT_EXAMPLES = List.of(
            "幫我新增一條 X 到 Y 的線", "圖上少了 X 連到 Y 的邊，請加上", "X 其實有呼叫 Y，把這條線補上去", "在圖上加一條 X → Y",
            "請新增一個節點 X", "圖上缺了 X 這個服務，幫我加進去", "把 X 加到圖上", "X 也會連 Y 的資料庫，幫我畫上去", "新增依賴：X 依賴 Y",
            "add an edge from X to Y", "the graph is missing X -> Y, please add it", "X also calls Y, add that edge",
            "add a node X to the graph", "add X as a new service", "draw a line from X to Y in the graph", "X depends on Y too, add the dependency",
            "把 X 到 Y 的線拿掉", "圖上 X → Y 那條線是錯的，刪掉", "X 其實沒有呼叫 Y，把那條線刪掉",
            "remove the edge from X to Y", "X does not call Y, delete that edge", "the line X -> Y is wrong, take it off the graph");

    /**
     * Requests about the report text that no graph query answers (translate it, shorten it, turn it
     * into an email). Not an intent either: like {@link #EDIT_EXAMPLES} they only veto, so the
     * message goes to the planner, which returns an empty plan for them. Added 2026-12-08 after the
     * hard hold-out's "這份報告幫我翻成英文丟給外國同事" routed to about-report at 0.55.
     */
    public static final List<String> OFF_TOPIC_EXAMPLES = List.of(
            "這份報告幫我翻成英文", "把報告翻譯成英文", "幫我把報告縮短成三行", "把這份報告整理成 email 寄給主管", "報告幫我改寫成白話一點",
            "translate the report into English", "shorten this report for me", "turn the report into an email", "rewrite the report in plain English", "summarize the report in three lines");

    /**
     * "沒觀測到" sits next to "觀測到"; the one word decides which intent is meant — but only
     * when the negation lands on the observation ("never saw traffic", "沒被打到"). Until
     * 2026-12-08 any negation word anywhere flipped the intent, which read "not the ones that
     * are just sitting in the code" as "not observed". Now the negation must be followed, within
     * a few characters or two words, by a word for observing or traffic.
     */
    static final Pattern NEGATED_OBSERVATION = Pattern.compile(
            "(沒|未|不曾|從未|無)[^，。？！;]{0,12}?(觀測|觀察|看到|看見|見到|錄到|打到|跑到|走到|走過|碰到|經過|驅動|觸發|流量|請求|呼叫過|發生|cover|traffic|hit)"
            + "|(never|not|without|no|n't)(\\s+\\w+){0,2}\\s+(observed?|seen|saw|see|traffic|exercised|hit|called|reached|runtime|requests?|evidence|confirmed|covered|driven|happened?|fired|invoked|touched)",
            Pattern.CASE_INSENSITIVE);
    /**
     * The negation lands on "declared", not on "observed": "宣告的不算", "not the declared ones".
     * Such a question asks for the observed calls and names the declared ones only to exclude them.
     */
    static final Pattern EXCLUDES_DECLARED = Pattern.compile(
            "(不要|不算|不是|不含|不包括|不計|扣掉|排除|跳過)\\s*(只是|只有|那些)?\\s*(宣告|寫在|設定檔)"
            + "|宣告(的|過的|了的)?\\s*(不算|不要|不用|除外|不計|跳過|先不管)"
            + "|not (just |only |merely )?(the |those )?declared"
            + "|declared (ones |edges |deps |dependencies |calls )?(do(es)?n'?t|do not) count"
            + "|(excluding|minus|ignore|ignoring|skip|without|aside from|rather than|instead of) (just |only )?(the |those )?declared"
            + "|declared (edges |ones )?aside", Pattern.CASE_INSENSITIVE);

    /** "who calls X", "誰依賴 X": the named node is the target. */
    private static final Pattern UPSTREAM = Pattern.compile(
            "^\\s*誰|哪些?(服務|人|元件)?(會)?(依賴|呼叫|用到|使用|靠)|被誰|上游|who (calls|depends|uses|talks|relies)|(calls|uses|depends on|relies on) [a-z0-9_.-]+\\s*\\?*$|upstream|callers of");
    /** "X depends on who", "X 依賴誰": the named node is the source. */
    private static final Pattern DOWNSTREAM = Pattern.compile(
            "依賴(哪|誰|什麼)|呼叫(哪|誰|什麼)|用到(哪|誰|什麼)|靠(哪|誰|什麼)|下游|depend(s)? on\\s*(what|which|who)?\\s*\\?*$|what does .* (call|use|depend|need)|downstream|dependencies of");

    // Selected 2026-09-14 by SemanticRouterThresholdSweepTest's coded rule (zero confident-
    // wrong, then maximum coverage) over 102 new hold-out questions from three projects.
    // The previous 0.58/0.04/0.85 was confidently wrong on 10 of them. Correct and wrong
    // top-1 scores overlap (medians 0.64 / 0.59), so the lead over the runner-up is what
    // separates them: a lower threshold with a wider margin. Coverage 46% → 30%; see
    // docs/threshold-design.md §3.6. Re-select on a fresh hold-out after changing examples.
    static final double DEFAULT_THRESHOLD = 0.51;
    static final double DEFAULT_MARGIN = 0.10;
    /** Above this the runner-up margin is not required: the match is unambiguous on its own. */
    static final double DEFAULT_HIGH = 0.80;

    private final Embedder embedder;
    private final double threshold;
    private final double margin;
    private final double high;

    private final List<Intent> exampleOwner = new ArrayList<>();
    private final List<String> exampleText = new ArrayList<>();
    private volatile List<double[]> exampleVectors;
    private volatile List<double[]> editVectors;

    public SemanticRouter(Embedder embedder) {
        this(embedder, DEFAULT_THRESHOLD, DEFAULT_MARGIN, DEFAULT_HIGH);
    }

    public SemanticRouter(Embedder embedder, double threshold, double margin, double high) {
        this.embedder = embedder;
        this.threshold = threshold;
        this.margin = margin;
        this.high = high;
        for (Intent intent : INTENTS) {
            for (String example : intent.examples) {
                exampleOwner.add(intent);
                exampleText.add(example);
            }
        }
    }

    /** Embeds the examples once; false when the embedder is unavailable (routing then never happens). */
    public synchronized boolean ensureIndexed() {
        if (exampleVectors != null) return true;
        List<String> texts = new ArrayList<>(exampleText);
        texts.addAll(EDIT_EXAMPLES);
        texts.addAll(OFF_TOPIC_EXAMPLES);
        List<double[]> vectors = embedder == null ? null : embedder.embed(texts);
        if (vectors == null || vectors.size() != texts.size()) return false;
        editVectors = new ArrayList<>(vectors.subList(exampleText.size(), texts.size()));
        exampleVectors = new ArrayList<>(vectors.subList(0, exampleText.size()));
        return true;
    }

    /** Per-intent score: the best cosine over that intent's examples. Insertion order of {@link #INTENTS}. */
    public Map<String, Double> scores(double[] questionVector) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (Intent intent : INTENTS) out.put(intent.name, Double.NEGATIVE_INFINITY);
        if (questionVector == null || !ensureIndexed()) return out;
        for (int i = 0; i < exampleVectors.size(); i++) {
            double s = ChunkRetriever.cosine(questionVector, exampleVectors.get(i));
            String name = exampleOwner.get(i).name;
            if (s > out.get(name)) out.put(name, s);
        }
        return out;
    }

    /**
     * Routes a question, masking the named nodes first so the vector is compared in
     * the same form as the examples ("frontend 依賴誰" → "X 依賴誰"). The raw vector
     * — the one retrieval computed — is reused when nothing needed masking.
     *
     * @param rawVector the embedding of the question as typed; may be null
     */
    public Decision routeQuestion(String question, double[] rawVector, List<DependencyGraph.Node> mentioned) {
        return route(routingVector(question, rawVector, mentioned), question, mentioned);
    }

    /**
     * The vector {@link #routeQuestion} scores: the masked form's when masking changed
     * the text (one embedding call), else the raw vector as given. Exposed so a caller
     * that also needs this vector — the refiner's example retrieval — embeds once.
     */
    public double[] routingVector(String question, double[] rawVector, List<DependencyGraph.Node> mentioned) {
        if (question != null && mentioned != null && !mentioned.isEmpty() && embedder != null) {
            String masked = GraphGrounding.maskMentions(question, mentioned);
            if (!masked.equals(question)) {
                List<double[]> v = embedder.embed(List.of(masked));
                if (v != null && v.size() == 1) return v.get(0);
            }
        }
        return rawVector;
    }

    /**
     * @param questionVector the question's embedding (null → not confident)
     * @param question       the question text, for the negation check
     * @param mentioned      the nodes the question names, for the arguments
     */
    public Decision route(double[] questionVector, String question, List<DependencyGraph.Node> mentioned) {
        Decision d = decide(scores(questionVector), question, mentioned, threshold, margin, high);
        if (d.command()) return d;
        double edit = editScore(questionVector);
        return edit > d.score ? d.asEdit(edit) : d;
    }

    /** One of the examples nearest to a question, with the intent it belongs to. */
    public static final class Candidate {
        public final Intent intent;
        public final String example;
        public final double score;

        Candidate(Intent intent, String example, double score) {
            this.intent = intent;
            this.example = example;
            this.score = score;
        }
    }

    /**
     * The examples nearest to a question, for the question refiner: the {@code intents}
     * best-scoring intents, and for each its {@code perIntent} nearest examples, best
     * first. This is the retrieval step of "retrieve examples, then reword" — the
     * question's own vector against the example vectors the router already holds, so
     * it costs no call. Empty when nothing is indexed.
     */
    public List<Candidate> shortlist(double[] questionVector, int intents, int perIntent) {
        return shortlist(questionVector, intents, perIntent, 0);
    }

    /**
     * As {@link #shortlist(double[], int, int)}, and the intents beyond the {@code intents}
     * nearest get {@code restPerIntent} examples each (0 = left out). With a positive
     * {@code restPerIntent} the model sees the whole menu — the 2026-11-19 runs showed
     * that when the right intent is missing from a short list, the model picks the
     * nearest wrong one and the re-routing cannot tell — while the nearest intents still
     * carry the most examples. Grouped by intent in score order, best intent first.
     */
    public List<Candidate> shortlist(double[] questionVector, int intents, int perIntent, int restPerIntent) {
        return shortlist(questionVector, intents, perIntent, restPerIntent, example -> true);
    }

    /** As above, over the examples {@code keep} lets through (2026-12-16: the examples in the question's own language). */
    public List<Candidate> shortlist(double[] questionVector, int intents, int perIntent, int restPerIntent,
                                     java.util.function.Predicate<String> keep) {
        List<Candidate> out = new ArrayList<>();
        if (questionVector == null || !ensureIndexed()) return out;
        List<Candidate> all = new ArrayList<>();
        for (int i = 0; i < exampleVectors.size(); i++) {
            if (!keep.test(exampleText.get(i))) continue;
            all.add(new Candidate(exampleOwner.get(i), exampleText.get(i), ChunkRetriever.cosine(questionVector, exampleVectors.get(i))));
        }
        all.sort((a, b) -> Double.compare(b.score, a.score));
        List<String> ranked = new ArrayList<>();
        for (Candidate c : all) {
            if (!ranked.contains(c.intent.name)) ranked.add(c.intent.name);
            int cap = ranked.indexOf(c.intent.name) < intents ? perIntent : restPerIntent;
            int have = 0;
            for (Candidate o : out) if (o.intent == c.intent) have++;
            if (have < cap) out.add(c);
        }
        out.sort((a, b) -> Integer.compare(ranked.indexOf(a.intent.name), ranked.indexOf(b.intent.name)));
        return out;
    }

    /** The best cosine to an edit or off-topic phrasing; negative infinity when nothing is indexed. */
    double editScore(double[] questionVector) {
        if (questionVector == null || !ensureIndexed()) return Double.NEGATIVE_INFINITY;
        double best = Double.NEGATIVE_INFINITY;
        for (double[] v : editVectors) best = Math.max(best, ChunkRetriever.cosine(questionVector, v));
        return best;
    }

    /**
     * Everything {@link #route} does once the per-intent scores exist: pick best and
     * runner-up, apply the two rules, test confidence, expand the queries. Static and
     * pure so the threshold sweep can replay one set of scores under many (T, M, H)
     * without re-embedding — and, being the very code production runs, cannot drift
     * from it.
     */
    static Decision decide(Map<String, Double> scores, String question, List<DependencyGraph.Node> mentioned,
                           double threshold, double margin, double high) {
        String best = null, second = null;
        double bestScore = Double.NEGATIVE_INFINITY, secondScore = Double.NEGATIVE_INFINITY;
        for (Map.Entry<String, Double> e : scores.entrySet()) {
            if (e.getValue() > bestScore) {
                second = best;
                secondScore = bestScore;
                best = e.getKey();
                bestScore = e.getValue();
            } else if (e.getValue() > secondScore) {
                second = e.getKey();
                secondScore = e.getValue();
            }
        }
        if (best == null || bestScore == Double.NEGATIVE_INFINITY) {
            return new Decision("none", 0, "none", 0, false, List.of(), false);
        }

        // Two rules for the function words embeddings underweight.
        // 1. A negated observation is "not observed" — the negation has to land on the observing
        //    or the traffic, not on what is excluded ("not the declared ones", "not the ones just
        //    sitting in the code"); and a question that excludes the declared edges asks for the
        //    observed ones even when the vector landed on "uncovered".
        //    English questions take the kind of negation from the dependency parse (ObservationPolarity,
        //    2026-12-15, no list of observation words); when the parse finds a negation, it decides. Chinese and mixed questions, and questions without a parse, keep the
        //    two patterns.
        if (question != null && ("observed-edges".equals(best) || "uncovered".equals(best))) {
            ObservationPolarity.Reading parsed = ObservationPolarity.read(question).reading();
            if (parsed == ObservationPolarity.Reading.UNKNOWN) {
                boolean excludesDeclared = EXCLUDES_DECLARED.matcher(question).find();
                if ("observed-edges".equals(best) && !excludesDeclared && NEGATED_OBSERVATION.matcher(question).find()) {
                    best = "uncovered";
                } else if ("uncovered".equals(best) && excludesDeclared) {
                    best = "observed-edges";
                }
            } else if (parsed == ObservationPolarity.Reading.UNOBSERVED) {
                best = "uncovered";
            } else if (parsed == ObservationPolarity.Reading.OBSERVED) {
                best = "observed-edges";
            }
        }
        // 2. Direction: "誰依賴 X" and "X 依賴誰" differ only in word order, and the
        //    vectors do not reliably tell them apart. The question form does.
        if (("dependencies-of".equals(best) || "dependents-of".equals(best)) && question != null) {
            String q = question.toLowerCase(Locale.ROOT);
            if (UPSTREAM.matcher(q).find()) best = "dependents-of";
            else if (DOWNSTREAM.matcher(q).find()) best = "dependencies-of";
        }
        // 3. Direction and scope read from the words (2026-12-08, after the capability tests): within
        //    the four one-service intents, each axis the question decides overrides the vector's choice
        //    ("X 被哪些服務直接依賴", "who is X calling", "直接間接依賴 X…一路往上"). Rule 2 stays as the
        //    fallback for the direction when the reading is silent on it.
        if (question != null && DirectionScope.FAMILY.contains(best)) {
            best = DirectionScope.orient(best, DirectionScope.read(question, mentioned));
        }

        boolean confident = bestScore >= high || (bestScore >= threshold && bestScore - secondScore >= margin);
        Intent intent = byName(best);
        List<DependencyGraph.Node> named = mentioned == null ? List.of() : mentioned;
        // Threshold-independent: the nearest intent wants a node the question never named.
        boolean missingNode = intent != null
                && ((intent.arity == 1 && named.isEmpty()) || (intent.arity == GraphQuery.VARIADIC && named.isEmpty())
                || (intent.arity == 2 && named.size() < 2));
        List<GraphQuery> queries = new ArrayList<>();
        if (confident && intent != null) {
            if (intent.arity == 0) {
                for (String op : intent.ops) queries.add(new GraphQuery(op, List.of()));
            } else if (intent.arity == 1) {
                for (int i = 0; i < named.size() && i < 2; i++) {
                    for (String op : intent.ops) queries.add(new GraphQuery(op, List.of(named.get(i).id)));
                }
                if (named.isEmpty()) confident = false; // the model planner can still resolve the node
            } else if (intent.arity == GraphQuery.VARIADIC) {
                List<String> ids = new ArrayList<>();
                for (int i = 0; i < named.size() && i < GraphQuery.MAX_SEEDS; i++) ids.add(named.get(i).id);
                if (ids.isEmpty()) confident = false;
                else for (String op : intent.ops) queries.add(new GraphQuery(op, ids));
            } else {
                if (named.size() >= 2) queries.add(new GraphQuery("path", List.of(named.get(0).id, named.get(1).id)));
                else confident = false;
            }
        }
        boolean skipLlm = confident && intent != null && intent.aboutReport;
        Decision decision = new Decision(best, bestScore, second == null ? "none" : second, secondScore == Double.NEGATIVE_INFINITY ? 0 : secondScore,
                confident, queries, skipLlm, false, Double.NEGATIVE_INFINITY, missingNode);
        // 4. A command is not a question (2026-12-15): "restart everything that calls X" names a service and a
        //    relation, and the vector lands on dependents-of. The form of the sentence says it asks for an action.
        return question != null && SpeechAct.isCommand(question, mentioned) ? decision.asCommand() : decision;
    }

    static Intent byName(String name) {
        for (Intent i : INTENTS) if (i.name.equals(name)) return i;
        return null;
    }
}
