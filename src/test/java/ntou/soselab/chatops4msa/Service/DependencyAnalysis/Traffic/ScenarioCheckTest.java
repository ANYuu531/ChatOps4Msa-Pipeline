package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.RuntimeGraphBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The seventh Bank of Anthos run (2026-12-17): the generator asked for a {@code csrf_token}
 * the application does not have, held the transfer back for it, and asked again every round
 * after the operator left it blank.
 */
class ScenarioCheckTest {

    private static final String CODE = """
            {"repo":"GoogleCloudPlatform/bank-of-anthos","edges":[
              {"section":"service-root","fields":{"dir":"src/frontend","name":"frontend"},"file":"src/frontend/requirements.txt","line":-1,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/home"},"file":"src/frontend/frontend.py","line":96,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/payment"},"file":"src/frontend/frontend.py","line":203,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/logout"},"file":"src/frontend/frontend.py","line":603,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"account_num","as":"recipient"},"file":"src/frontend/frontend.py","line":220,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"amount"},"file":"src/frontend/frontend.py","line":231,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"uuid"},"file":"src/frontend/frontend.py","line":238,"confidence":"High"}
            ]}
            """;

    private static final String ISTIO = """
            {"status":"success","data":{"result":[
              {"metric":{"source_workload":"istio-ingressgateway","destination_workload":"frontend"},"value":[0,"16"]}
            ]}}
            """;

    private static EntryRoutes routes() {
        return EntryRoutes.of(RuntimeGraphBuilder.fromIstioRequests(ISTIO, "bank-of-anthos"), CODE,
                "GoogleCloudPlatform/bank-of-anthos");
    }

    private static String collection(String variables, String paymentFields) {
        return """
                { "info": {}, "variable": [%s],
                  "item": [
                    { "name": "home", "request": { "method": "GET", "url": { "raw": "{{baseUrl}}/home" } } },
                    { "name": "pay", "request": { "method": "POST", "url": { "raw": "{{baseUrl}}/payment" },
                        "body": { "mode": "urlencoded", "urlencoded": [%s] } } }
                  ] }
                """.formatted(variables, paymentFields);
    }

    private static final String ASK_CSRF =
            "{ \"key\": \"csrf_token\", \"value\": \"\", \"description\": \"ASK: CSRF token from the /home form\" }";
    private static final String ASK_UUID =
            "{ \"key\": \"uuid\", \"value\": \"\", \"description\": \"ASK: a transaction uuid\" }";
    private static final String PAYMENT = """
            { "key": "account_num", "value": "1033623433" },
            { "key": "amount", "value": "10" },
            { "key": "uuid", "value": "{{uuid}}" },
            { "key": "csrf_token", "value": "{{csrf_token}}" }
            """;

    @Test
    void aValueForAFieldTheHandlerDoesNotReadIsNotAsked() {
        TrafficScenario scenario = TrafficScenario.parse(collection(ASK_CSRF + "," + ASK_UUID, PAYMENT));
        ScenarioCheck.apply(scenario, routes(), "http://bank", Set.of());

        // uuid is a field /payment reads: still asked. csrf_token is not: gone, with its field.
        assertEquals(Set.of("uuid"), scenario.askKeys());
        assertEquals("account_num=1033623433&amount=10&uuid={{uuid}}", scenario.steps.get(1).body);
        assertEquals(1, scenario.repairs.size());
        assertTrue(scenario.repairs.get(0).contains("{{csrf_token}} is not asked"), scenario.repairs.get(0));
        assertTrue(scenario.repairs.get(0).contains("account_num, amount, uuid"), "the fields the handler does read are named");
        assertTrue(scenario.repairs.get(0).contains("src/frontend/frontend.py:203"));
    }

    @Test
    void theRequestIsSentOnceNothingIsPending() {
        TrafficScenario scenario = TrafficScenario.parse(collection(ASK_CSRF, PAYMENT.replace("{{uuid}}", "abc")));
        ScenarioCheck.apply(scenario, routes(), "http://bank", Set.of());

        TrafficRunner.RunReport report = new TrafficRunner().run(scenario, "http://127.0.0.1:1", 1);
        assertFalse(report.steps.get(1).awaitingValue, "the transfer no longer waits for a value nobody has");
        assertTrue(report.pendingAsks.isEmpty());
        assertTrue(report.render("http://127.0.0.1:1", 1).contains("Changed before sending"));
    }

    @Test
    void aRouteWhoseFieldsAreNotKnownKeepsItsAsk() {
        // /logout has no fields read from the source: nothing says the token is not needed.
        String json = """
                { "info": {}, "variable": [%s],
                  "item": [ { "name": "logout", "request": { "method": "POST", "url": { "raw": "{{baseUrl}}/logout" },
                      "body": { "mode": "urlencoded", "urlencoded": [ { "key": "csrf_token", "value": "{{csrf_token}}" } ] } } } ] }
                """.formatted(ASK_CSRF);
        TrafficScenario scenario = TrafficScenario.parse(json);
        ScenarioCheck.apply(scenario, routes(), "http://bank", Set.of());
        assertEquals(Set.of("csrf_token"), scenario.askKeys());
        assertTrue(scenario.repairs.isEmpty());
    }

    @Test
    void aValueInTheUrlOrAHeaderKeepsItsAsk() {
        String json = """
                { "info": {}, "variable": [%s],
                  "item": [ { "name": "pay", "request": { "method": "POST",
                      "header": [ { "key": "X-CSRFToken", "value": "{{csrf_token}}" } ],
                      "url": { "raw": "{{baseUrl}}/payment" },
                      "body": { "mode": "urlencoded", "urlencoded": [ { "key": "amount", "value": "10" } ] } } } ] }
                """.formatted(ASK_CSRF);
        TrafficScenario scenario = TrafficScenario.parse(json);
        ScenarioCheck.apply(scenario, routes(), "http://bank", Set.of());
        assertEquals(Set.of("csrf_token"), scenario.askKeys());
    }

    @Test
    void aValueTheOperatorLeftBlankIsNotAskedAgainAndDoesNotHoldTheRequest() {
        // No entry routes known (first round): the operator's blank alone settles it.
        TrafficScenario scenario = TrafficScenario.parse(collection(ASK_CSRF, PAYMENT.replace("{{uuid}}", "abc")));
        ScenarioCheck.apply(scenario, null, "http://bank", List.of("csrf_token"));

        assertTrue(scenario.asks.isEmpty());
        assertEquals("account_num=1033623433&amount=10&uuid=abc", scenario.steps.get(1).body);
        assertTrue(scenario.repairs.get(0).contains("has no such value"), scenario.repairs.get(0));
        assertTrue(scenario.repairs.get(0).contains("POST /payment"));
    }

    @Test
    void aBlankDoesNotOverrideAValueSuppliedLater() {
        TrafficScenario scenario = TrafficScenario.parse(collection(ASK_UUID, PAYMENT.replace("{{csrf_token}}", "x")));
        scenario.applySuppliedValues(java.util.Map.of("uuid", "abc"));
        ScenarioCheck.apply(scenario, routes(), "http://bank", List.of("uuid"));
        assertTrue(scenario.steps.get(1).body.contains("uuid={{uuid}}"), "the field stays; the value is bound");
        assertTrue(scenario.repairs.isEmpty());
    }

    @Test
    void aJsonFieldIsRemovedTheSameWay() {
        String json = """
                { "info": {}, "variable": [%s],
                  "item": [ { "name": "pay", "request": { "method": "POST", "url": { "raw": "{{baseUrl}}/payment" },
                      "body": { "mode": "raw", "raw": "{\\"amount\\":\\"10\\",\\"csrf_token\\":\\"{{csrf_token}}\\"}" } } } ] }
                """.formatted(ASK_CSRF);
        TrafficScenario scenario = TrafficScenario.parse(json);
        ScenarioCheck.apply(scenario, routes(), "http://bank", Set.of());
        assertTrue(scenario.asks.isEmpty());
        assertEquals("{\"amount\":\"10\"}", scenario.steps.get(0).body);
    }

    @Test
    void declinedKeysSurviveTheCheckpointRoundTrip() {
        assertEquals(Set.of("csrf_token", "otp"), AskItem.declinedFromJson(AskItem.declinedToJson(List.of("csrf_token", "otp"))));
        assertTrue(AskItem.declinedFromJson("not json").isEmpty());
        assertTrue(AskItem.declinedFromJson("").isEmpty());
    }
}
