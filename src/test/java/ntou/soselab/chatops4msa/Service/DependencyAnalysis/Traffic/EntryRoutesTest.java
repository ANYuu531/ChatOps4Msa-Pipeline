package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.RuntimeGraphBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The 2026-12-17 Bank of Anthos run: with every value supplied, the generator sent the
 * transfer to POST /transactions (ledgerwriter's route) at the frontend, got 404, and
 * repeated it for two more rounds. These rows are that system's layout.
 */
class EntryRoutesTest {

    private static final String CODE = """
            {"repo":"GoogleCloudPlatform/bank-of-anthos","edges":[
              {"section":"service-root","fields":{"dir":"src/frontend","name":"frontend"},"file":"src/frontend/requirements.txt","line":-1,"confidence":"High"},
              {"section":"service-root","fields":{"dir":"src/ledger/ledgerwriter","name":"ledgerwriter"},"file":"src/ledger/ledgerwriter/pom.xml","line":-1,"confidence":"High"},
              {"section":"service-root","fields":{"dir":"src/ledger/balancereader","name":"balancereader"},"file":"src/ledger/balancereader/pom.xml","line":-1,"confidence":"High"},
              {"section":"service-root","fields":{"dir":"src/accounts/contacts","name":"contacts"},"file":"src/accounts/contacts/requirements.txt","line":-1,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/home"},"file":"src/frontend/frontend.py","line":96,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/payment"},"file":"src/frontend/frontend.py","line":203,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/login"},"file":"src/frontend/frontend.py","line":431,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/login"},"file":"src/frontend/frontend.py","line":373,"confidence":"High"},
              {"section":"http-input","fields":{"source":"args","name":"msg"},"file":"src/frontend/frontend.py","line":380,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"account_num"},"file":"src/frontend/frontend.py","line":220,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"amount"},"file":"src/frontend/frontend.py","line":231,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"uuid"},"file":"src/frontend/frontend.py","line":238,"confidence":"High"},
              {"section":"http-input","fields":{"source":"form","name":"username"},"file":"src/frontend/frontend.py","line":438,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"PostMapping","path":"/transactions"},"file":"src/ledger/ledgerwriter/src/main/java/anthos/LedgerWriterController.java","line":132,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"GetMapping","path":"/balances/{accountId}"},"file":"src/ledger/balancereader/src/main/java/anthos/BalanceReaderController.java","line":120,"confidence":"High"},
              {"section":"http-server","fields":{"verb":"route","path":"/contacts/<username>"},"file":"src/accounts/contacts/contacts.py","line":80,"confidence":"High"}
            ]}
            """;

    private static final String ISTIO = """
            {"status":"success","data":{"result":[
              {"metric":{"source_workload":"istio-ingressgateway","destination_workload":"frontend"},"value":[0,"16"]},
              {"metric":{"source_workload":"frontend","destination_workload":"contacts"},"value":[0,"4"]}
            ]}}
            """;

    private static EntryRoutes routes(String istio) {
        DependencyGraph runtime = RuntimeGraphBuilder.fromIstioRequests(istio, "bank-of-anthos");
        return EntryRoutes.of(runtime, CODE, "GoogleCloudPlatform/bank-of-anthos");
    }

    @Test
    void entryServiceIsTheOneTheIngressReaches() {
        EntryRoutes r = routes(ISTIO);
        assertEquals(java.util.Set.of("frontend"), r.entryServices);
        assertTrue(r.known());
        assertEquals(3, r.entryRoutes().size(), "/home, /payment, /login (declared twice, listed once)");
    }

    @Test
    void backendPathIsNamedWithItsOwner() {
        EntryRoutes r = routes(ISTIO);
        assertEquals("ledgerwriter", r.wrongService("/transactions"));
        assertEquals("balancereader", r.wrongService("/balances/1011226111"));
        assertEquals("contacts", r.wrongService("/contacts/testuser"));
        assertNull(r.wrongService("/payment"), "the entry service's own route");
        assertNull(r.wrongService("/api/customer/owners"), "a path no service declares may be a gateway route");
    }

    @Test
    void a404OnABackendPathIsAnnotatedOnce() {
        EntryRoutes r = routes(ISTIO);
        TrafficRunner.RunReport report = new TrafficRunner.RunReport();
        report.steps.add(step("POST", "http://bankofanthos.local:31403/transactions", 404));
        report.steps.add(step("POST", "http://bankofanthos.local:31403/transactions", 404));
        report.steps.add(step("POST", "http://bankofanthos.local:31403/login", 200));
        report.steps.add(step("GET", "http://bankofanthos.local:31403/nowhere", 404));
        String note = r.annotate(report, "http://bankofanthos.local:31403/");
        assertEquals(1, note.split("is declared by ledgerwriter", -1).length - 1);
        assertTrue(note.contains("/payment"));
        assertFalse(note.contains("/nowhere"));
    }

    @Test
    void handlerFieldsGoToTheRouteDeclaredAboveThem() {
        EntryRoutes r = routes(ISTIO);
        String section = r.render();
        assertTrue(section.contains("- /payment  [src/frontend/frontend.py:203]  handler reads form: account_num, amount, uuid"), section);
        // /login is declared twice (page and form handler): one line, both handlers' fields
        assertEquals(1, section.split("- /login ", -1).length - 1);
        assertTrue(section.contains("args: msg") && section.contains("form: username"), section);
        assertFalse(section.contains("- /home  [src/frontend/frontend.py:96]  handler"), "no fields read there");
    }

    @Test
    void a400NamesTheFieldsTheHandlerReads() {
        EntryRoutes r = routes(ISTIO);
        TrafficRunner.RunReport report = new TrafficRunner.RunReport();
        report.steps.add(step("POST", "http://bankofanthos.local:31403/payment", 400));
        String note = r.annotate(report, "http://bankofanthos.local:31403/");
        assertTrue(note.contains("POST /payment answered 400. Its handler reads form: account_num, amount, uuid"), note);
        assertFalse(note.contains("wrong service"));
    }

    @Test
    void nothingIsSaidBeforeTheEntryEdgeIsObserved() {
        EntryRoutes r = routes("");
        assertFalse(r.known());
        assertEquals("", r.render());
        assertNull(r.wrongService("/transactions"));
    }

    @Test
    void sectionListsOwnAndOtherRoutes() {
        String section = routes(ISTIO).render();
        assertTrue(section.contains("Entry service"));
        assertTrue(section.contains("- /payment"));
        assertTrue(section.contains("- ledgerwriter: POST /transactions"));
    }

    @Test
    void pathParametersInAnyNotation() {
        assertTrue(EntryRoutes.matches("/owners/{id}/pets", "/owners/7/pets"));
        assertTrue(EntryRoutes.matches("/contacts/<username>", "/contacts/alice"));
        assertTrue(EntryRoutes.matches("/items/:id", "/items/3?x=1"));
        assertTrue(EntryRoutes.matches("/catalogue*", "/catalogue/size"));
        assertFalse(EntryRoutes.matches("/balances/{id}", "/balances"));
        assertFalse(EntryRoutes.matches("/home", "/homepage"));
    }

    private static TrafficRunner.StepResult step(String method, String url, int status) {
        TrafficRunner.StepResult s = new TrafficRunner.StepResult();
        s.name = "";
        s.method = method;
        s.url = url;
        s.status = status;
        return s;
    }

    @Test
    void fieldsReachARouteThroughItsNamedHandler() {
        // Go / Express / Laravel: the route is registered in one file and names its
        // handler; the handler reads the request in another. The fields follow the name,
        // and what merely sits below a named-handler route in its own file is not its.
        String code = """
                {"repo":"o/shop","edges":[
                  {"section":"service-root","fields":{"dir":"src/frontend","name":"frontend"},"file":"src/frontend/go.mod","line":-1,"confidence":"High"},
                  {"section":"http-server","fields":{"verb":"HandleFunc","path":"/cart","handler":"addToCart"},"file":"src/frontend/main.go","line":10,"confidence":"High"},
                  {"section":"http-server","fields":{"verb":"HandleFunc","path":"/pay","handler":"payHandler"},"file":"src/frontend/main.go","line":11,"confidence":"High"},
                  {"section":"http-input","fields":{"source":"FormValue","name":"product_id","fn":"addToCart"},"file":"src/frontend/handlers.go","line":40,"confidence":"High"},
                  {"section":"http-input","fields":{"source":"json","name":"amount","fn":"payHandler"},"file":"src/frontend/handlers.go","line":60,"confidence":"High"},
                  {"section":"http-input","fields":{"source":"FormValue","name":"debug","fn":"main"},"file":"src/frontend/main.go","line":30,"confidence":"High"}
                ]}
                """;
        String istio = """
                {"status":"success","data":{"result":[
                  {"metric":{"source_workload":"istio-ingressgateway","destination_workload":"frontend"},"value":[0,"3"]}
                ]}}
                """;
        EntryRoutes r = EntryRoutes.of(RuntimeGraphBuilder.fromIstioRequests(istio, "shop"), code, "o/shop");
        String text = r.render();
        assertTrue(text.contains("/cart") && text.contains("FormValue: product_id"), text);
        assertTrue(text.contains("json: amount"), text);
        assertFalse(text.contains("debug"), text);
    }

    // ---- 2026-12-18: the step from "this edge is missing" to "send this route" ----

    private static final String REACH = CODE.replace("\n]}", """
            ,
              {"section":"route-reach","fields":{"decl":"663"},"file":"src/frontend/frontend.py","line":203,"confidence":"Medium"},
              {"section":"route-reach","fields":{"decl":"667"},"file":"src/frontend/frontend.py","line":96,"confidence":"Medium"},
              {"section":"route-reach","fields":{"decl":"86"},"file":"src/ledger/ledgerwriter/src/main/java/anthos/LedgerWriterController.java","line":132,"confidence":"Medium"}
            ]}""");

    private static DependencyGraph merged() {
        DependencyGraph g = new DependencyGraph("bank-of-anthos");
        g.addEdge("frontend", "ledgerwriter", null, DependencyGraph.PROV_CODE, null, false, 0, "code: src/frontend/frontend.py:663");
        g.addEdge("frontend", "balancereader", null, DependencyGraph.PROV_CODE, null, false, 0, "code: src/frontend/frontend.py:667");
        g.addEdge("ledgerwriter", "balancereader", null, DependencyGraph.PROV_CODE, null, false, 0, "code: src/ledger/ledgerwriter/src/main/java/anthos/LedgerWriterController.java:86");
        g.addEdge("frontend", "contacts", null, DependencyGraph.PROV_CODE, null, false, 0, "code: src/frontend/frontend.py:673");
        return g;
    }

    @Test
    void aMissingEdgeIsTiedToTheEntryRouteThatCausesIt() {
        EntryRoutes r = EntryRoutes.of(RuntimeGraphBuilder.fromIstioRequests(ISTIO, "bank-of-anthos"), REACH,
                "GoogleCloudPlatform/bank-of-anthos");
        String text = r.causes(merged(), java.util.List.of(
                "frontend -> ledgerwriter", "ledgerwriter -> balancereader", "frontend -> contacts"));

        assertTrue(text.contains("- frontend -> ledgerwriter: frontend makes this call while handling /payment."), text);
        // The second hop: ledgerwriter's own route, and the entry route that calls ledgerwriter.
        assertTrue(text.contains("- ledgerwriter -> balancereader: ledgerwriter makes this call while handling its own POST /transactions."), text);
        assertTrue(text.contains("frontend calls ledgerwriter while handling /payment"), text);
        // No reach row for the contacts address: the edge is not mentioned rather than guessed.
        assertFalse(text.contains("frontend -> contacts"), text);
    }

    @Test
    void nothingIsSaidWhenTheSourceTiesNoRouteToAnyMissingEdge() {
        EntryRoutes r = routes(ISTIO); // no reach rows at all
        assertEquals("", r.causes(merged(), java.util.List.of("frontend -> ledgerwriter")));
    }
}
