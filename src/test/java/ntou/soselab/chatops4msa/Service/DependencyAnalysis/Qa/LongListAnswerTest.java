package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.HoldoutRow;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.json.JSONObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Answers whose graph result is a long list. In the 2026-11-27 re-run two questions ran
 * the same correct queries over train-ticket's 66 undriven edges; one answer named nine
 * tenths of the nodes, the other a quarter. The list is the engine's, so whether the
 * reader gets all of it should not rest on how much the model felt like typing: past
 * {@link GraphQueryEngine#LONG_RESULT_ENTRIES} entries the tool attaches the complete
 * result as a file and the model is told to characterise it.
 *
 * <p>The experiment isolates the answering step. For every hold-out question whose
 * expected intent gives a long result on the archive, the labelled queries are run (no
 * routing, no planner) and the answer is written twice: over the context as it was (the
 * results, no note), and over the context as it is now. Scored: the old reply, the new
 * reply alone, and the new reply together with the attached file — what the thread
 * receives. Same model, same run.
 *
 * <p>Runs with {@code -Dqa.longlist=true -Dqa.archives=<a.json>,<b.json>}.
 */
public class LongListAnswerTest {

    @Test
    void longResultsAreDeliveredWholeWhateverTheModelWrites() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("qa.longlist"), "pass -Dqa.longlist=true: this one calls the chat API");
        String archivePaths = System.getProperty("qa.archives", "");
        Assumptions.assumeTrue(!archivePaths.isBlank(), "pass -Dqa.archives=<a.json>,<b.json>");
        Properties props = CalibrationSupport.applicationProperties();
        ChatCompletions chat = ChatCompletions.fromOrNull(props);
        Assumptions.assumeTrue(chat != null, "no openai.api.key in src/main/resources/application.properties");
        EmbeddingClient embeddings = CalibrationSupport.clientOrNull(props);
        EmbeddingCache cache = new EmbeddingCache(CalibrationSupport.CACHE_FILE, CalibrationSupport.embeddingModel(props),
                embeddings == null ? null : embeddings::embed);
        int topK = Integer.parseInt(CalibrationSupport.setting(props, "dependency.qa.top-k", "16"));
        String qaPrompt = Files.readString(Path.of("src/main/resources/prompts/report_qa.txt"));

        StringBuilder md = new StringBuilder("# Answers over a long graph result\n\n");
        md.append("- model: `").append(props.getProperty("openai.api.model", "?")).append("`; a result is long past ")
                .append(GraphQueryEngine.LONG_RESULT_ENTRIES).append(" entries\n");
        md.append("- `before` = the reply written over the results alone; `reply` = the reply written knowing the tool attaches the complete list; ")
                .append("`reply + file` = that reply with the attached `").append(GraphQueryEngine.ATTACHMENT_NAME).append("`, which is what the thread receives\n");
        StringBuilder table = new StringBuilder("| project | question | queries | entries | gold nodes | recall before | recall reply | recall reply + file | precision before → reply + file | chars before → reply |\n|---|---|---|---|---|---|---|---|---|---|\n");
        StringBuilder csv = new StringBuilder(CalibrationSupport.csvRow("project", "question", "queries", "entries", "gold_nodes",
                "recall_before", "recall_reply", "recall_delivered", "precision_before", "precision_reply", "precision_delivered",
                "f1_before", "f1_reply", "f1_delivered", "chars_before", "chars_reply", "reply_mentions_file"));
        StringBuilder detail = new StringBuilder("\n## Every reply\n\n");
        List<double[]> sums = new ArrayList<>();   // recall before, reply, delivered; f1 before, reply, delivered
        int mentionsFile = 0;

        for (String archivePath : archivePaths.split(",")) {
            ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath.trim()))));
            DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
            List<String> ids = graph.getNodes().stream().map(n -> n.id).toList();
            StringBuilder visible = new StringBuilder(archive.report);
            for (TextChunk c : archive.chunks) visible.append('\n').append(c.text);
            int here = 0;
            for (HoldoutRow row : CalibrationSupport.loadHoldout()) {
                if (!archive.repoName.toLowerCase(Locale.ROOT).contains(row.project.toLowerCase(Locale.ROOT))) continue;
                List<DependencyGraph.Node> mentioned = GraphGrounding.mentionedNodes(row.question, graph);
                List<GraphQuery> queries = null;
                for (String name : row.expected) {
                    List<GraphQuery> candidate = RefinerAnswerRegressionTest.goldQueries(SemanticRouter.byName(name), mentioned);
                    if (candidate != null && !GraphQueryEngine.longQueries(graph, candidate).isEmpty()) {
                        queries = candidate;
                        break;
                    }
                }
                if (queries == null) continue;
                Set<String> gold = RefinerAnswerRegressionTest.goldNodes(graph, queries, ids);
                if (gold.isEmpty()) continue;
                here++;
                List<double[]> raw = cache.embed(List.of(row.question));
                double[] vector = raw == null ? null : raw.get(0);
                Set<String> planned = new LinkedHashSet<>();
                for (GraphQuery q : queries) if (!"edges-of-type".equals(q.op)) planned.addAll(q.args);

                String results = GraphQueryEngine.execute(graph, queries);
                String before = chat.ask(qaPrompt + "\n\n# CONTEXT\n\n"
                        + ReportQaService.buildContext(archive, graph, row.question, vector, topK, results, planned), row.question);
                String reply = chat.ask(qaPrompt + "\n\n# CONTEXT\n\n"
                        + ReportQaService.buildContext(archive, graph, row.question, vector, topK, ReportQaService.queryResultsFor(graph, queries), planned), row.question);
                String delivered = ReportQaService.delivered(reply, GraphQueryEngine.attachment(graph, queries));

                PureLlmBaselineTest.Score b = PureLlmBaselineTest.score(before, gold, ids, row.question, visible.toString());
                PureLlmBaselineTest.Score r = PureLlmBaselineTest.score(reply, gold, ids, row.question, visible.toString());
                PureLlmBaselineTest.Score d = PureLlmBaselineTest.score(delivered, gold, ids, row.question, visible.toString());
                boolean says = saysWhereTheRestIs(reply);
                if (says) mentionsFile++;
                sums.add(new double[]{b.recall(), r.recall(), d.recall(), b.f1(), r.f1(), d.f1()});
                int entries = GraphQueryEngine.entries(GraphQueryEngine.attachment(graph, queries));
                table.append(String.format(Locale.ROOT, "| %s | %s | %s | %d | %d | %.2f | %.2f | %.2f | %.2f → %.2f | %d → %d |%n", row.project,
                        row.question, queries, entries, gold.size(), b.recall(), r.recall(), d.recall(), b.precision(), d.precision(), before.length(), reply.length()));
                csv.append(CalibrationSupport.csvRow(row.project, row.question, queries, entries, gold.size(), b.recall(), r.recall(), d.recall(),
                        b.precision(), r.precision(), d.precision(), b.f1(), r.f1(), d.f1(), before.length(), reply.length(), says));
                detail.append("### ").append(row.question).append("\n\n**before** (recall ").append(String.format(Locale.ROOT, "%.2f", b.recall()))
                        .append(")\n\n> ").append(before.replace("\n", "\n> ")).append("\n\n**reply** (recall ")
                        .append(String.format(Locale.ROOT, "%.2f", r.recall())).append(alone(says)).append(")\n\n> ").append(reply.replace("\n", "\n> ")).append("\n\n");
            }
            md.append("- archive: `").append(archivePath.trim()).append("` (").append(archive.repoName).append(", ").append(archive.mode).append(", ")
                    .append(graph.getEdges().size()).append(" edges) — ").append(here).append(" hold-out questions with a long result\n");
        }
        Assumptions.assumeTrue(!sums.isEmpty(), "no hold-out question has a long result on these archives");

        md.append("\n## Summary (").append(sums.size()).append(" questions)\n\n| | recall | F1 |\n|---|---|---|\n");
        String[] names = {"before", "reply alone", "reply + file"};
        for (int i = 0; i < 3; i++) {
            int col = i;
            md.append(String.format(Locale.ROOT, "| %s | %.3f | %.3f |%n", names[i],
                    sums.stream().mapToDouble(s -> s[col]).average().orElse(Double.NaN), sums.stream().mapToDouble(s -> s[col + 3]).average().orElse(Double.NaN)));
        }
        md.append(String.format(Locale.ROOT, "%nLowest recall — before %.2f, reply + file %.2f. The reply says the complete list is in the attached file in %d of %d.%n%n",
                sums.stream().mapToDouble(s -> s[0]).min().orElse(Double.NaN), sums.stream().mapToDouble(s -> s[2]).min().orElse(Double.NaN), mentionsFile, sums.size()));
        md.append("`reply + file` reaches the gold set by construction wherever the gold query is the one that was run — the file is the engine's own result. ")
                .append("What the run can show against the change: a reply that no longer says where the rest is, or one that presents its examples as the whole list.\n\n");
        md.append(table).append(detail);
        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("long-list-answers.md"), md.toString());
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("long-list-answers.csv"), csv.toString());
        System.out.println(md.substring(0, md.indexOf("\n## Every reply")));
    }

    private static String alone(boolean says) {
        return says ? "; says the rest is in the file" : "; **does not mention the file**";
    }

    /** Whether a reply points the reader at the attached file, in either language the hold-out uses. */
    static boolean saysWhereTheRestIs(String reply) {
        String r = reply == null ? "" : reply.toLowerCase(Locale.ROOT);
        return r.contains(GraphQueryEngine.ATTACHMENT_NAME) || r.contains("attach") || r.contains("附");
    }

    // ---------- offline ----------

    private static DependencyGraph star(int spokes) {
        DependencyGraph g = new DependencyGraph("demo");
        g.addNode("hub", DependencyGraph.KIND_SERVICE);
        for (int i = 0; i < spokes; i++) {
            g.addNode("svc-" + i, DependencyGraph.KIND_SERVICE);
            g.addEdge("hub", "svc-" + i, "sync-http", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "Hub.java:" + i);
        }
        return g;
    }

    @Test
    void aResultPastTheLimitIsAttachedWholeAndTheModelIsToldSo() {
        int n = GraphQueryEngine.LONG_RESULT_ENTRIES + 1;
        DependencyGraph g = star(n);
        List<GraphQuery> plan = List.of(new GraphQuery("dependencies-of", List.of("hub")), new GraphQuery("dependents-of", List.of("hub")));

        assertEquals(List.of(plan.get(0)), GraphQueryEngine.longQueries(g, plan), "only the long query is attached");
        String file = GraphQueryEngine.attachment(g, plan);
        for (int i = 0; i < n; i++) assertTrue(file.contains("svc-" + i), "the file is the complete result: svc-" + i);
        assertEquals(n, GraphQueryEngine.entries(file));

        String forModel = ReportQaService.queryResultsFor(g, plan);
        assertTrue(forModel.startsWith(GraphQueryEngine.execute(g, plan)), "the model still reads every result");
        assertTrue(forModel.contains(GraphQueryEngine.ATTACHMENT_NAME) && forModel.contains("(" + n + " entries)"), forModel);
        assertTrue(ReportQaService.longResultsCaption(g, plan).contains("dependencies-of(hub)"));
        assertTrue(ReportQaService.delivered("Sixteen calls, for example svc-0.", file).contains("svc-" + (n - 1)));
    }

    @Test
    void aResultThatFitsAMessageIsLeftToTheReply() {
        DependencyGraph g = star(GraphQueryEngine.LONG_RESULT_ENTRIES);
        List<GraphQuery> plan = List.of(new GraphQuery("dependencies-of", List.of("hub")));
        assertTrue(GraphQueryEngine.longQueries(g, plan).isEmpty(), "exactly the limit is not long");
        assertEquals("", GraphQueryEngine.attachment(g, plan));
        assertEquals(GraphQueryEngine.execute(g, plan), ReportQaService.queryResultsFor(g, plan), "no note, the context is what it was");
        assertEquals("reply", ReportQaService.delivered("reply", ""));
        assertEquals("", GraphQueryEngine.attachment(g, List.of()));

        // A partial graph is delivered as a picture, never as this file, however many edges it lists.
        DependencyGraph big = star(GraphQueryEngine.LONG_RESULT_ENTRIES + 5);
        assertTrue(GraphQueryEngine.longQueries(big, List.of(new GraphQuery("subgraph", List.of("hub")))).isEmpty());
        assertFalse(saysWhereTheRestIs("hub calls svc-0 and svc-1."));
        assertTrue(saysWhereTheRestIs("完整清單在附上的檔案裡。"));
    }

    /** 11/29: up to thirty entries the reply still lists every one; past it, examples. The file is attached either way. */
    @Test
    void aMediumListIsSpelledInTheReplyAndALongOneIsSampled() {
        List<GraphQuery> plan = List.of(new GraphQuery("unobserved-edges", List.of()));
        String medium = GraphQueryEngine.attachmentNote(star(GraphQueryEngine.LIST_IN_REPLY_ENTRIES), plan);
        assertTrue(medium.contains("list EVERY entry") && !medium.contains("at most ten"), medium);
        String large = GraphQueryEngine.attachmentNote(star(GraphQueryEngine.LIST_IN_REPLY_ENTRIES + 1), plan);
        assertTrue(large.contains("at most ten") && !large.contains("list EVERY entry"), large);
        assertFalse(GraphQueryEngine.attachment(star(GraphQueryEngine.LIST_IN_REPLY_ENTRIES), plan).isBlank(), "attached all the same");
    }

    /** 11/29: two queries that list the same edges are written to the file once. */
    @Test
    void theSameEdgesAreNotAttachedTwice() {
        int n = GraphQueryEngine.LONG_RESULT_ENTRIES + 4;
        DependencyGraph g = star(n);
        List<GraphQuery> plan = List.of(new GraphQuery("unobserved-edges", List.of()), new GraphQuery("edges-of-type", List.of("sync-http")));
        assertEquals(2, GraphQueryEngine.longQueries(g, plan).size());
        assertEquals(List.of(plan.get(0)), GraphQueryEngine.distinctLongQueries(g, plan));
        String file = GraphQueryEngine.attachment(g, plan);
        assertEquals(n, GraphQueryEngine.entries(file), file);
        assertTrue(file.contains("### Query: edges-of-type(sync-http)\nThese edges are all in another list of this file; not repeated."), file);
        String note = GraphQueryEngine.attachmentNote(g, plan);
        assertTrue(note.contains("unobserved-edges()") && !note.contains("edges-of-type"), note);
        // A result that lists other edges is kept, and one that lists no edge at all is never taken for a repeat.
        g.addNode("db", DependencyGraph.KIND_DB);
        for (int i = 0; i < n; i++) g.addEdge("svc-" + i, "db", "db", DependencyGraph.PROV_CODE, DependencyGraph.CONF_DOCUMENTED, false, 0, "Repo.java");
        List<GraphQuery> two = List.of(new GraphQuery("edges-of-type", List.of("sync-http")), new GraphQuery("edges-of-type", List.of("db")));
        assertEquals(two, GraphQueryEngine.distinctLongQueries(g, two));
        // Machine B, round four: the smaller list came first (uncovered() before unobserved-edges()) and both were written.
        try {
            DependencyGraph boa = DependencyGraph.fromJson(ReportArchive.fromJson(new JSONObject(Files.readString(
                    Path.of("docs/experiments/archives/824657585331372043-1790046661712.json")))).graphJson);
            List<GraphQuery> asked = List.of(new GraphQuery("uncovered", List.of()), new GraphQuery("unobserved-edges", List.of()));
            assertEquals(List.of(asked.get(1)), GraphQueryEngine.distinctLongQueries(boa, asked));
            assertEquals(19, GraphQueryEngine.entries(GraphQueryEngine.attachment(boa, asked)));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        assertEquals(java.util.Set.of("hub -> svc-0"), GraphQueryEngine.edgesListed("3 edge(s):\n- hub -> svc-0 [sync-http]; confidence=x\nnot an entry a -> b\n- no arrow here\n"));
    }
}
