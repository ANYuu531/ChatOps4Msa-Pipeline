package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.HoldoutRow;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * The planner's two output channels on the same questions, same model, same prompt
 * (2026-12-05): <b>prompt</b> — "output only a JSON array", cut out of the reply — against
 * <b>tools</b> — native tool calling, one tool per operator with the node ids as enums,
 * read from {@code tool_calls}. {@code dependency.qa.planner-mode} picks one in the bot;
 * this run says whether switching changes any plan, and in which direction.
 *
 * <p>The planner alone is measured, on every question, not only the ones the router hands
 * it: the channel is what differs, and a plan is a plan whichever question it came from.
 * Three question sets per archive: the labelled questions ({@code qa/answer-labels.tsv},
 * whose gold query is known), the 2026-09-14 hold-out and the 2026-11-29 fresh hold-out
 * (expected intents only). Follow-ups are not run: they need a thread.
 *
 * <p>Runs only with {@code -Dqa.planner-modes=true -Dqa.archives=a.json,b.json}: two chat
 * calls per question. Writes {@code -Dqa.planner-modes.out} (default
 * {@code target/qa-calibration/planner-modes.md}).
 */
public class PlannerModeComparisonTest {

    /** One question under both channels. */
    static final class Row {
        String set;
        String project;
        String question;
        /** The gold query (labelled set) or null. */
        GraphQuery gold;
        Set<String> expected;
        List<GraphQuery> prompt = List.of();
        List<GraphQuery> tools = List.of();
        /** How many tool calls the tools arm made, and whether it answered in text instead. */
        int toolCalls;
        boolean toolsAnsweredInText;
        boolean noQuery;
        double promptSeconds;
        double toolsSeconds;
        String promptError;
        String toolsError;

        String verdict(List<GraphQuery> plan) {
            if (gold != null) {
                if (plan.contains(gold)) return "exact";
                String v = RefinerAnswerRegressionTest.planVerdict(plan, expected);
                return "correct".equals(v) ? "intent" : v;
            }
            return RefinerAnswerRegressionTest.planVerdict(plan, expected);
        }

        boolean same() {
            return prompt.equals(tools);
        }
    }

    @Test
    void thePlannerUnderPromptAndUnderTools() throws Exception {
        Assumptions.assumeTrue("true".equals(System.getProperty("qa.planner-modes")), "pass -Dqa.planner-modes=true: this one calls the chat API");
        String archivePaths = System.getProperty("qa.archives", "");
        Assumptions.assumeTrue(!archivePaths.isBlank(), "pass -Dqa.archives=<a.json>,<b.json>");
        Properties props = CalibrationSupport.applicationProperties();
        // Two clients, so each arm's calls and tokens are counted apart.
        ChatCompletions promptChat = ChatCompletions.fromOrNull(props);
        ChatCompletions toolsChat = ChatCompletions.fromOrNull(props);
        Assumptions.assumeTrue(promptChat != null && toolsChat != null, "no openai.api.key in src/main/resources/application.properties");

        EmbeddingClient embeddings = CalibrationSupport.clientOrNull(props);
        EmbeddingCache cache = new EmbeddingCache(CalibrationSupport.CACHE_FILE, CalibrationSupport.embeddingModel(props),
                embeddings == null ? null : embeddings::embed);
        GraphQueryPlanner promptPlanner = new GraphQueryPlanner(null, GraphQueryPlanner.MODE_PROMPT);
        GraphQueryPlanner toolsPlanner = new GraphQueryPlanner(null, GraphQueryPlanner.MODE_TOOLS);

        List<String[]> labelled = CalibrationSupport.readTsv("/qa/answer-labels.tsv", "project");
        List<HoldoutRow> holdout = CalibrationSupport.loadHoldout();
        // -Dqa.planner-modes.fresh=false leaves the 2026-11-29 set out (when -Dqa.holdout=hard already picks another set).
        List<HoldoutRow> fresh = "false".equals(System.getProperty("qa.planner-modes.fresh"))
                ? List.of() : CalibrationSupport.loadHoldout(CalibrationSupport.FRESH_HOLDOUT_RESOURCE);
        int repeats = Math.max(1, Integer.parseInt(System.getProperty("qa.planner-modes.repeats", "1")));

        List<Row> rows = new ArrayList<>();
        StringBuilder archivesNote = new StringBuilder();
        for (String archivePath : archivePaths.split(",")) {
            ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath.trim()))));
            DependencyGraph graph = DependencyGraph.fromJson(archive.graphJson);
            String repo = archive.repoName.toLowerCase(Locale.ROOT);
            JSONArray tools = GraphQueryPlanner.toolDefinitions(graph);
            archivesNote.append("- `").append(archivePath.trim()).append("`: ").append(archive.repoName)
                    .append(", ").append(graph.getNodes().size()).append(" nodes, ").append(graph.getEdges().size()).append(" edges, ")
                    .append(tools.length()).append(" tools (ids enumerated: ").append(graph.getNodes().size() <= GraphQueryPlanner.ENUM_LIMIT).append(")\n");

            List<Row> here = new ArrayList<>();
            for (String[] c : labelled) {
                if (c.length < 3 || !repo.contains(c[0].trim().toLowerCase(Locale.ROOT))) continue;
                Row r = new Row();
                r.set = "labelled";
                r.project = c[0].trim();
                r.question = c[1].trim();
                List<String> args = c.length > 3 && !c[3].isBlank() ? List.of(c[3].trim().split("\\|")) : List.of();
                List<GraphQuery> g = GraphQuery.parse(new JSONArray().put(new JSONObject().put("op", c[2].trim()).put("args", args)).toString(), graph);
                r.gold = g.isEmpty() ? null : g.get(0);
                r.expected = Set.of(QuestionRefinerHoldoutTest.intentOfOp(c[2].trim()));
                here.add(r);
            }
            String which = System.getProperty("qa.holdout", "");
            String holdoutSet = "hard3".equals(which) ? "holdout-hard3" : "hard2".equals(which) ? "holdout-hard2" : "hard".equals(which) ? "holdout-hard" : "fresh".equals(which) ? "holdout-fresh" : "holdout-0914";
            for (HoldoutRow h : holdout) if (repo.contains(h.project.toLowerCase(Locale.ROOT))) here.add(holdoutRow(holdoutSet, h));
            for (HoldoutRow h : fresh) if (repo.contains(h.project.toLowerCase(Locale.ROOT))) here.add(holdoutRow("holdout-fresh", h));
            // -Dqa.planner-modes.lang=en: the English questions only (2026-12-16: the paper reports English questions).
            if ("en".equals(System.getProperty("qa.planner-modes.lang")))
                here.removeIf(r -> r.question.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN));

            for (Row r : here) {
                List<double[]> raw = cache.embed(List.of(r.question));
                double[] vector = raw == null ? null : raw.get(0);
                String hints = ReportQaService.plannerHints(archive, r.question, vector);
                for (int k = 0; k < repeats; k++) {
                    long t = System.nanoTime();
                    try {
                        List<GraphQuery> plan = GraphQuery.parse(promptChat.ask(promptPlanner.systemPrompt(graph, hints, ""), r.question), graph);
                        r.prompt = cap(plan);
                    } catch (Exception e) {
                        r.promptError = e.getMessage();
                        System.out.println("[planner-modes] prompt call failed: " + e.getMessage());
                    }
                    r.promptSeconds += (System.nanoTime() - t) / 1e9 / repeats;

                    t = System.nanoTime();
                    try {
                        JSONObject message = toolsChat.askTools(toolsPlanner.systemPrompt(graph, hints, ""), r.question, tools);
                        JSONArray calls = message.optJSONArray("tool_calls");
                        r.toolCalls = calls == null ? 0 : calls.length();
                        r.toolsAnsweredInText = r.toolCalls == 0 && !message.optString("content", "").isBlank();
                        r.noQuery = calls != null && calls.toString().contains("\"" + GraphQueryPlanner.NO_QUERY + "\"");
                        r.tools = cap(GraphQueryPlanner.queriesFromToolCalls(message, graph));
                    } catch (Exception e) {
                        r.toolsError = e.getMessage();
                        System.out.println("[planner-modes] tools call failed: " + e.getMessage());
                    }
                    r.toolsSeconds += (System.nanoTime() - t) / 1e9 / repeats;
                }
                System.out.println("[planner-modes] " + r.set + " | " + r.question + " | prompt " + r.prompt + " (" + r.verdict(r.prompt) + ") | tools " + r.tools + " (" + r.verdict(r.tools) + ")");
            }
            rows.addAll(here);
        }
        Assumptions.assumeTrue(!rows.isEmpty(), "no questions for these archives");

        StringBuilder md = new StringBuilder();
        md.append("# The planner under prompt and under tools\n\n");
        md.append("Same model (`").append(promptChat.model()).append("`), same system prompt but for the output rule, same hints, temperature 0; ")
                .append(repeats).append(" run(s) per question per arm. ")
                .append("**prompt** = \"output only a JSON array\", cut out of the reply (every experiment up to 2026-12-01). ")
                .append("**tools** = native tool calling: one tool per operator plus no-query, node ids as enums, tool_choice required, read from `tool_calls`. ")
                .append("Both plans go through `GraphQuery.parse`, capped at ").append(GraphQueryPlanner.MAX_QUERIES).append(".\n\n");
        md.append("Archives:\n").append(archivesNote).append('\n');
        md.append("Verdicts: `exact` = the plan contains the labelled gold query; `intent` = an operator of the expected intent (labelled set), `correct` = same for the hold-outs; ")
                .append("`none` = empty plan where one was expected (or where `none` was expected: counted as correct); `wrong` = an operator of another intent.\n\n");

        md.append("## Summary\n\n| set | n | arm | exact/correct | intent | none | wrong | same plan as the other arm | mean s | failed calls |\n|---|---|---|---|---|---|---|---|---|---|\n");
        for (String set : List.of("labelled", "holdout-0914", "holdout-fresh", "holdout-hard", "holdout-hard2", "holdout-hard3", "all")) {
            List<Row> in = rows.stream().filter(r -> "all".equals(set) || set.equals(r.set)).toList();
            if (in.isEmpty()) continue;
            long same = in.stream().filter(Row::same).count();
            for (String arm : List.of("prompt", "tools")) {
                boolean p = "prompt".equals(arm);
                md.append(String.format(Locale.ROOT, "| %s | %d | %s | %d | %d | %d | %d | %d | %.2f | %d |%n", set, in.size(), arm,
                        count(in, p, "exact") + count(in, p, "correct"), count(in, p, "intent"), count(in, p, "none"), count(in, p, "wrong"),
                        same, in.stream().mapToDouble(r -> p ? r.promptSeconds : r.toolsSeconds).average().orElse(0),
                        in.stream().filter(r -> (p ? r.promptError : r.toolsError) != null).count()));
            }
        }
        md.append(String.format(Locale.ROOT, "%nTokens — prompt arm: %d calls, %d prompt + %d completion; tools arm: %d calls, %d prompt + %d completion.%n",
                promptChat.calls(), promptChat.promptTokens(), promptChat.completionTokens(), toolsChat.calls(), toolsChat.promptTokens(), toolsChat.completionTokens()));
        long inText = rows.stream().filter(r -> r.toolsAnsweredInText).count();
        long noQuery = rows.stream().filter(r -> r.noQuery).count();
        md.append(String.format(Locale.ROOT, "%nTools arm: %d question(s) answered with the no-query tool (tool_choice required; round two).%n", noQuery));
        long dropped = rows.stream().filter(r -> r.toolCalls > r.tools.size() && r.toolCalls <= GraphQueryPlanner.MAX_QUERIES).count();
        md.append(String.format(Locale.ROOT, "%nTools arm: %d question(s) answered in text instead of calling (read as prompt mode would); %d question(s) where a call named something validation dropped.%n%n", inText, dropped));

        java.util.Map<String, Integer> errors = new java.util.LinkedHashMap<>();
        for (Row r : rows) {
            if (r.promptError != null) errors.merge("prompt: " + r.promptError, 1, Integer::sum);
            if (r.toolsError != null) errors.merge("tools: " + r.toolsError, 1, Integer::sum);
        }
        if (!errors.isEmpty()) {
            md.append("## Failed calls\n\nA failed call counts as an empty plan above. Distinct errors, with how many questions each hit:\n\n");
            for (java.util.Map.Entry<String, Integer> en : errors.entrySet()) {
                String msg = en.getKey().length() > 600 ? en.getKey().substring(0, 600) + "…" : en.getKey();
                md.append("- ").append(en.getValue()).append(" × `").append(msg.replace("`", "'").replace("\n", " ")).append("`\n");
            }
            md.append('\n');
        }
        md.append("## Where the two arms differ\n\n| set | question | prompt | tools | prompt verdict | tools verdict |\n|---|---|---|---|---|---|\n");
        for (Row r : rows) {
            if (r.same()) continue;
            md.append("| ").append(r.set).append(" | ").append(cell(r.question)).append(" | ").append(cell(r.prompt.toString())).append(" | ")
                    .append(cell(r.tools.toString())).append(" | ").append(r.verdict(r.prompt)).append(" | ").append(r.verdict(r.tools)).append(" |\n");
        }
        md.append("\n## Every question\n\n| set | question | expected | prompt | tools | prompt verdict | tools verdict | s prompt | s tools |\n|---|---|---|---|---|---|---|---|---|\n");
        for (Row r : rows) {
            md.append("| ").append(r.set).append(" | ").append(cell(r.question)).append(" | ")
                    .append(r.gold != null ? cell(r.gold.toString()) : cell(String.join(" / ", r.expected))).append(" | ")
                    .append(cell(r.prompt.toString())).append(" | ").append(cell(r.tools.toString())).append(" | ")
                    .append(r.verdict(r.prompt)).append(" | ").append(r.verdict(r.tools)).append(" | ")
                    .append(String.format(Locale.ROOT, "%.2f | %.2f |%n", r.promptSeconds, r.toolsSeconds));
        }
        Path out = Path.of(System.getProperty("qa.planner-modes.out", "target/qa-calibration/planner-modes.md"));
        Files.createDirectories(out.getParent() == null ? Path.of(".") : out.getParent());
        Files.writeString(out, md.toString());
        System.out.println("[planner-modes] wrote " + out);
    }

    private static Row holdoutRow(String set, HoldoutRow h) {
        Row r = new Row();
        r.set = set;
        r.project = h.project;
        r.question = h.question;
        r.expected = h.expected;
        return r;
    }

    private static List<GraphQuery> cap(List<GraphQuery> plan) {
        return plan.size() > GraphQueryPlanner.MAX_QUERIES ? new ArrayList<>(plan.subList(0, GraphQueryPlanner.MAX_QUERIES)) : plan;
    }

    private static long count(List<Row> rows, boolean prompt, String verdict) {
        return rows.stream().filter(r -> verdict.equals(r.verdict(prompt ? r.prompt : r.tools))).count();
    }

    private static String cell(String s) {
        return s.replace("|", "\\|").replace("\n", " ");
    }
}
