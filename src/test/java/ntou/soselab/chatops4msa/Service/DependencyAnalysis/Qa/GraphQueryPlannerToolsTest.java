package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.NLPService.LLMService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The planner's tools mode ({@code dependency.qa.planner-mode=tools}, 2026-12-05): the
 * operator catalogue becomes tool definitions the API enforces, and the plan is read from
 * {@code tool_calls}. No network: the model's reply is a mocked message.
 */
public class GraphQueryPlannerToolsTest {

    private static DependencyGraph shop() {
        DependencyGraph g = new DependencyGraph("ns");
        g.addNode("frontend", DependencyGraph.KIND_SERVICE);
        g.addNode("cart", DependencyGraph.KIND_SERVICE);
        g.addNode("accounts-db", DependencyGraph.KIND_DB);
        return g;
    }

    @Test
    void theFlagSelectsTheModeAndDefaultsToPrompt() {
        assertEquals("prompt", new GraphQueryPlanner(null).mode());
        assertEquals("prompt", new GraphQueryPlanner(null, null).mode());
        assertEquals("prompt", new GraphQueryPlanner(null, "something-else").mode());
        assertEquals("tools", new GraphQueryPlanner(null, " Tools ").mode());
        assertTrue(new GraphQueryPlanner(null, "tools").usesTools());
    }

    @Test
    void onlyTheOutputRuleDiffersBetweenTheTwoPrompts() {
        String prompt = new GraphQueryPlanner(null).systemPrompt(shop());
        String tools = new GraphQueryPlanner(null, "tools").systemPrompt(shop());
        assertTrue(prompt.contains("- Output ONLY a JSON array, no prose, no Markdown fence:\n  [{\"op\": \"<operator>\", \"args\": [\"<node id>\", ...]}, ...]"));
        assertFalse(prompt.contains("<OUTPUT_RULE>"));
        assertTrue(tools.contains("Answer by CALLING TOOLS"));
        assertFalse(tools.contains("Output ONLY a JSON array"));
        assertFalse(tools.contains("<OUTPUT_RULE>"));
        // Everything else — catalogue, ids, hints, the rules — is the same text.
        String a = prompt.replace("- Output ONLY a JSON array, no prose, no Markdown fence:\n  [{\"op\": \"<operator>\", \"args\": [\"<node id>\", ...]}, ...]", "");
        String b = tools.replace("- Answer by CALLING TOOLS: one tool call per query, the operator's tool with its\n  arguments; write no text. Where a rule below says to output [], call no-query\n  and nothing else.", "");
        assertEquals(a, b);
    }

    @Test
    void toolDefinitionsCoverEveryOperatorWithTheIdsAsEnums() {
        JSONArray tools = GraphQueryPlanner.toolDefinitions(shop());
        assertEquals(GraphQuery.OPS.size() + 1, tools.length());
        assertEquals(GraphQueryPlanner.NO_QUERY, tools.getJSONObject(tools.length() - 1).getJSONObject("function").getString("name"));
        java.util.Map<String, JSONObject> byName = new java.util.HashMap<>();
        for (int i = 0; i < tools.length(); i++) {
            JSONObject t = tools.getJSONObject(i);
            assertEquals("function", t.getString("type"));
            JSONObject fn = t.getJSONObject("function");
            assertTrue(fn.getBoolean("strict"));
            JSONObject params = fn.getJSONObject("parameters");
            assertFalse(params.getBoolean("additionalProperties"));
            // strict mode: every property required
            assertEquals(params.getJSONObject("properties").keySet(), new java.util.HashSet<>(params.getJSONArray("required").toList()));
            byName.put(fn.getString("name"), fn);
        }
        for (String op : GraphQuery.OPS.keySet()) assertTrue(byName.containsKey(op), op);

        JSONObject node = byName.get("dependents-of").getJSONObject("parameters").getJSONObject("properties").getJSONObject("node");
        assertEquals(List.of("frontend", "cart", "accounts-db"), node.getJSONArray("enum").toList());
        JSONObject pathParams = byName.get("path").getJSONObject("parameters");
        JSONObject path = pathParams.getJSONObject("properties");
        assertTrue(path.has("source") && path.has("target"));
        // plain enums, no $defs/$ref: the API rejected the $ref schema (round two)
        assertFalse(pathParams.has("$defs"));
        assertFalse(path.getJSONObject("source").has("$ref"));
        assertEquals(List.of("frontend", "cart", "accounts-db"), path.getJSONObject("source").getJSONArray("enum").toList());
        assertEquals(List.of("frontend", "cart", "accounts-db"), path.getJSONObject("target").getJSONArray("enum").toList());
        assertFalse(tools.toString().contains("$ref"));
        assertEquals(0, byName.get(GraphQueryPlanner.NO_QUERY).getJSONObject("parameters").getJSONObject("properties").length());
        assertEquals(List.of("sync-http", "db", "async", "external"),
                byName.get("edges-of-type").getJSONObject("parameters").getJSONObject("properties").getJSONObject("type").getJSONArray("enum").toList());
        assertEquals(0, byName.get("uncovered").getJSONObject("parameters").getJSONObject("properties").length());
        JSONObject seeds = byName.get("subgraph").getJSONObject("parameters").getJSONObject("properties").getJSONObject("seeds");
        assertEquals("array", seeds.getString("type"));
        assertTrue(seeds.getJSONObject("items").has("enum"));
        // Edit operators take the user's spelling: no enum, the node may not exist yet.
        JSONObject addEdge = byName.get("add-edge").getJSONObject("parameters").getJSONObject("properties");
        assertFalse(addEdge.getJSONObject("caller").has("enum"));
        assertTrue(addEdge.has("callee"));
        assertTrue(byName.get("add-node").getJSONObject("parameters").getJSONObject("properties").has("name"));
    }

    @Test
    void aGraphLargerThanTheEnumLimitListsNoEnumButIsStillValidatedAfterTheCall() {
        DependencyGraph big = new DependencyGraph("ns");
        for (int i = 0; i < GraphQueryPlanner.ENUM_LIMIT + 1; i++) big.addNode("svc-" + i, DependencyGraph.KIND_SERVICE);
        JSONArray tools = GraphQueryPlanner.toolDefinitions(big);
        JSONObject node = tools.getJSONObject(0).getJSONObject("function").getJSONObject("parameters").getJSONObject("properties").getJSONObject("node");
        assertFalse(node.has("enum"));
        assertFalse(tools.getJSONObject(4).getJSONObject("function").getJSONObject("parameters").getJSONObject("properties").getJSONObject("source").has("enum"));
        JSONObject message = new JSONObject().put("tool_calls", new JSONArray().put(call("dependencies-of", new JSONObject().put("node", "svc-7")))
                .put(call("dependencies-of", new JSONObject().put("node", "made-up"))));
        assertEquals("[dependencies-of(svc-7)]", GraphQueryPlanner.queriesFromToolCalls(message, big).toString());
    }

    private static JSONObject call(String name, JSONObject arguments) {
        return new JSONObject().put("id", "call_" + name).put("type", "function")
                .put("function", new JSONObject().put("name", name).put("arguments", arguments.toString()));
    }

    @Test
    void toolCallsBecomeValidatedQueriesInTheOrderCalled() {
        JSONObject message = new JSONObject().put("content", JSONObject.NULL).put("tool_calls", new JSONArray()
                .put(call("dependents-of", new JSONObject().put("node", "cart")))
                .put(call("path", new JSONObject().put("source", "frontend").put("target", "accounts-db")))
                .put(call("edges-of-type", new JSONObject().put("type", "db")))
                .put(call("subgraph", new JSONObject().put("seeds", new JSONArray().put("frontend").put("cart").put("ghost"))))
                .put(call("add-edge", new JSONObject().put("caller", "").put("callee", "ledger")))
                .put(call("add_node", new JSONObject().put("name", "`newsvc`")))
                .put(call("dependents-of", new JSONObject().put("node", "nowhere")))     // not a node: dropped
                .put(call("teleport", new JSONObject().put("node", "cart"))));           // not an operator: dropped
        List<GraphQuery> plan = GraphQueryPlanner.queriesFromToolCalls(message, shop());
        assertEquals("[dependents-of(cart), path(frontend, accounts-db), edges-of-type(db), subgraph(frontend, cart), add-edge(, ledger), add-node(newsvc)]",
                plan.toString());
    }

    @Test
    void aNoQueryCallMeansAnEmptyPlanEvenBesideOtherCalls() {
        assertTrue(GraphQueryPlanner.queriesFromToolCalls(new JSONObject().put("tool_calls", new JSONArray()
                .put(call("no-query", new JSONObject()))), shop()).isEmpty());
        assertTrue(GraphQueryPlanner.queriesFromToolCalls(new JSONObject().put("tool_calls", new JSONArray()
                .put(call("dependents-of", new JSONObject().put("node", "cart")))
                .put(call("no_query", new JSONObject()))), shop()).isEmpty());
    }

    @Test
    void renamedPropertiesStillGiveThePositionalArguments() {
        JSONObject message = new JSONObject().put("tool_calls", new JSONArray()
                .put(call("impact-of", new JSONObject().put("service", "accounts-db"))));
        assertEquals("[impact-of(accounts-db)]", GraphQueryPlanner.queriesFromToolCalls(message, shop()).toString());
    }

    @Test
    void noToolCallsFallsBackToTheTextAndNoTextMeansNoPlan() {
        assertEquals("[uncovered()]", GraphQueryPlanner.queriesFromToolCalls(
                new JSONObject().put("content", "[{\"op\":\"uncovered\",\"args\":[]}]"), shop()).toString());
        assertTrue(GraphQueryPlanner.queriesFromToolCalls(new JSONObject().put("content", "I cannot help with that."), shop()).isEmpty());
        assertTrue(GraphQueryPlanner.queriesFromToolCalls(new JSONObject().put("content", JSONObject.NULL), shop()).isEmpty());
        assertTrue(GraphQueryPlanner.queriesFromToolCalls(null, shop()).isEmpty());
    }

    @Test
    void inToolsModeThePlannerCallsWithToolsAndCapsThePlan() {
        LLMService llm = Mockito.mock(LLMService.class);
        Mockito.when(llm.callAPIWithTools(Mockito.any(JSONArray.class), Mockito.any(JSONArray.class))).thenAnswer(inv -> {
            JSONArray messages = inv.getArgument(0);
            JSONArray tools = inv.getArgument(1);
            assertEquals(GraphQuery.OPS.size() + 1, tools.length());
            assertTrue(messages.getJSONObject(0).getString("content").contains("Answer by CALLING TOOLS"));
            assertEquals("who touches cart?", messages.getJSONObject(1).getString("content"));
            return new JSONObject().put("tool_calls", new JSONArray()
                    .put(call("dependents-of", new JSONObject().put("node", "cart")))
                    .put(call("dependencies-of", new JSONObject().put("node", "cart")))
                    .put(call("impact-of", new JSONObject().put("node", "cart")))
                    .put(call("startup-needs", new JSONObject().put("node", "cart"))));
        });
        GraphQueryPlanner planner = new GraphQueryPlanner(llm, "tools");
        List<GraphQuery> plan = planner.plan(shop(), "who touches cart?");
        assertEquals(GraphQueryPlanner.MAX_QUERIES, plan.size());
        assertEquals("dependents-of(cart)", plan.get(0).toString());
        Mockito.verify(llm, Mockito.never()).callAPIFromOutside(Mockito.any());
    }

    @Test
    void inPromptModeThePlannerStillCutsTheArrayOutOfTheReply() {
        LLMService llm = Mockito.mock(LLMService.class);
        Mockito.when(llm.callAPIFromOutside(Mockito.any(JSONArray.class)))
                .thenReturn("Sure:\n```json\n[{\"op\":\"dependents-of\",\"args\":[\"cart\"]}]\n```");
        List<GraphQuery> plan = new GraphQueryPlanner(llm, "prompt").plan(shop(), "who calls cart?");
        assertEquals("[dependents-of(cart)]", plan.toString());
        Mockito.verify(llm, Mockito.never()).callAPIWithTools(Mockito.any(), Mockito.any());
    }

    @Test
    void aFailedCallPlansNothing() {
        LLMService llm = Mockito.mock(LLMService.class);
        Mockito.when(llm.callAPIWithTools(Mockito.any(), Mockito.any())).thenThrow(new RuntimeException("502"));
        assertTrue(new GraphQueryPlanner(llm, "tools").plan(shop(), "who calls cart?").isEmpty());
    }
}
