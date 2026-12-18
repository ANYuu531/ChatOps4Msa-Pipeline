package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Properties;

/**
 * The chat call an experiment needs, without a Spring context: the same endpoint, model
 * and {@code temperature=0} as {@link ntou.soselab.chatops4msa.Service.NLPService.LLMService
 * #callAPIFromOutside}, read from {@code application.properties}.
 *
 * Not a test (the name matches no surefire pattern).
 */
public final class ChatCompletions {

    private final String url;
    private final String key;
    private final String model;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private int calls;
    private int promptTokens;
    private int completionTokens;

    private ChatCompletions(String url, String key, String model) {
        this.url = url;
        this.key = key;
        this.model = model;
    }

    /** null when there is no key: the caller says so and skips rather than failing. */
    public static ChatCompletions fromOrNull(Properties p) {
        String key = p.getProperty("openai.api.key", "");
        if (key.isBlank()) return null;
        return new ChatCompletions(p.getProperty("openai.api.url", "https://api.openai.com/v1/chat/completions"),
                key, System.getProperty("qa.chat-model", p.getProperty("openai.api.model", "gpt-3.5-turbo")));
    }

    public String model() {
        return model;
    }

    public int calls() {
        return calls;
    }

    public int promptTokens() {
        return promptTokens;
    }

    public int completionTokens() {
        return completionTokens;
    }

    public String ask(String system, String user) throws Exception {
        return ask(system, user, null);
    }

    /**
     * The same call with Structured Outputs: {@code response_format} of type {@code json_schema},
     * {@code strict: true}, so the reply is guaranteed to match {@code schema} (every property
     * required, {@code additionalProperties: false}, enums allowed). Not beta: in the API since
     * August 2024 for gpt-4o and later. Used by experiments to compare a schema-constrained
     * planner with the free-text one the bot runs.
     */
    public String askStructured(String system, String user, String schemaName, JSONObject schema) throws Exception {
        return ask(system, user, new JSONObject().put("type", "json_schema")
                .put("json_schema", new JSONObject().put("name", schemaName).put("strict", true).put("schema", schema)));
    }

    /**
     * The same call with native tool calling ({@code tools}, {@code tool_choice: required} (the planner's tool set has a no-query tool, so every reply is a call), parallel
     * calls), as {@link ntou.soselab.chatops4msa.Service.NLPService.LLMService#callAPIWithTools}
     * sends it. Returns the assistant message: {@code tool_calls} when the model called,
     * {@code content} otherwise.
     */
    public JSONObject askTools(String system, String user, JSONArray tools) throws Exception {
        JSONArray messages = new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", system))
                .put(new JSONObject().put("role", "user").put("content", user));
        JSONObject body = new JSONObject().put("model", model).put("temperature", 0).put("messages", messages)
                .put("tools", tools).put("tool_choice", "required").put("parallel_tool_calls", true);
        return send(body).getJSONArray("choices").getJSONObject(0).getJSONObject("message");
    }

    private String ask(String system, String user, JSONObject responseFormat) throws Exception {
        JSONArray messages = new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", system))
                .put(new JSONObject().put("role", "user").put("content", user));
        JSONObject body = new JSONObject().put("model", model).put("temperature", 0).put("messages", messages);
        if (responseFormat != null) body.put("response_format", responseFormat);
        return send(body).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
    }

    private boolean temperatureRefused;

    public boolean temperatureRefused() {
        return temperatureRefused;
    }

    private JSONObject send(JSONObject body) throws Exception {
        if (temperatureRefused) body.remove("temperature");
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .timeout(Duration.ofSeconds(180))
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        // A model that accepts only its default temperature: the same request without the parameter.
        if (response.statusCode() == 400 && body.has("temperature") && response.body().contains("temperature")) {
            temperatureRefused = true;
            body.remove("temperature");
            return send(body);
        }
        if (response.statusCode() / 100 != 2) throw new IllegalStateException("chat " + response.statusCode() + ": " + response.body());
        JSONObject json = new JSONObject(response.body());
        calls++;
        if (json.has("usage")) {
            promptTokens += json.getJSONObject("usage").optInt("prompt_tokens");
            completionTokens += json.getJSONObject("usage").optInt("completion_tokens");
        }
        return json;
    }
}
