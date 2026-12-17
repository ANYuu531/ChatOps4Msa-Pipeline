package ntou.soselab.chatops4msa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.DetectedStack;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.EdgeLedger;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.StackDetector;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction.TreeSitterExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 2026-12-17: the fields a route's handler reads, in every language a grammar reads.
 * The Bank of Anthos run stopped on POST /payment answering 400: the path was right and
 * the body was guessed. Each case below is the way that language's handlers name their
 * fields — at the read, through a declared body type, or through a decoded variable —
 * and what must come out is the same row in all of them: source + name.
 */
class RequestFieldsTest {

    private static void write(Path dir, String relative, String content) throws Exception {
        Path file = dir.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static EdgeLedger extract(Path dir, String language) {
        DetectedStack stack = new StackDetector().detect(dir).stream()
                .filter(s -> s.language.equals(language)).findFirst().orElse(null);
        assertNotNull(stack, language + " is detected");
        EdgeLedger ledger = new EdgeLedger();
        new TreeSitterExtractor().extract(dir, stack, ledger);
        assertTrue(ledger.getEdges().stream().noneMatch(e -> e.section.startsWith("in-")), "lookup rows are consumed");
        return ledger;
    }

    /** "source:name" of every request-field row, optionally only those read inside one function. */
    private static Set<String> inputs(EdgeLedger ledger, String fn) {
        Set<String> out = new TreeSet<>();
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (!e.section.equals("http-input")) continue;
            if (fn != null && !fn.equals(e.fields.get("fn"))) continue;
            out.add(e.fields.get("source") + ":" + e.fields.get("name"));
        }
        return out;
    }

    private static String handlerOf(EdgeLedger ledger, String path) {
        return ledger.getEdges().stream()
                .filter(e -> e.section.equals("http-server") && path.equals(e.fields.get("path")))
                .map(e -> e.fields.get("handler")).filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    @Test
    void pythonFlaskReadsAndFastApiModels(@TempDir Path dir) throws Exception {
        write(dir, "requirements.txt", "flask\nfastapi\n");
        write(dir, "app.py", """
                from flask import Flask, request
                from fastapi import Form
                from pydantic import BaseModel
                app = Flask(__name__)

                class Payment(BaseModel):
                    account_num: str
                    amount: int

                @app.route('/payment', methods=['POST'])
                def payment():
                    recipient = request.form['account_num']
                    note = request.args.get('msg')
                    return 'ok'

                @app.post('/pay')
                def pay(req: Payment, memo: str = Form(...)):
                    return req
                """);
        Set<String> got = inputs(extract(dir, "python"), null);
        assertTrue(got.containsAll(Set.of("form:account_num", "args:msg", "Form:memo", "json:account_num", "json:amount")), got.toString());
    }

    @Test
    void javaAnnotationsServletAndBodyType(@TempDir Path dir) throws Exception {
        write(dir, "pom.xml", "<project><artifactId>ledger</artifactId><dependencies><dependency>"
                + "<groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency></dependencies></project>\n");
        write(dir, "src/main/java/a/Transaction.java", """
                package a;
                public class Transaction {
                    private static final long serialVersionUID = 1L;
                    private String fromAccountNum;
                    private Integer amount;
                }
                """);
        write(dir, "other/src/main/java/b/Transaction.java", "package b;\npublic class Transaction { private String unrelated; }\n");
        write(dir, "src/main/java/a/Money.java", "package a;\npublic record Money(String currency, long units) {}\n");
        write(dir, "src/main/java/a/LedgerController.java", """
                package a;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class LedgerController {
                    @PostMapping("/transactions")
                    public String add(@RequestHeader("Authorization") String bearer, @Valid @RequestBody Transaction tx) { return "ok"; }

                    @GetMapping("/search")
                    public String search(@RequestParam String q, @RequestParam(value = "page", required = false) Integer p) { return q; }

                    @PostMapping("/convert")
                    public String convert(@RequestBody Money money, jakarta.servlet.http.HttpServletRequest request) {
                        return request.getParameter("rate");
                    }
                }
                """);
        Set<String> got = inputs(extract(dir, "java"), null);
        assertTrue(got.containsAll(Set.of("RequestHeader:Authorization", "RequestBody:fromAccountNum", "RequestBody:amount",
                "RequestParam:q", "RequestParam:page", "RequestBody:currency", "RequestBody:units", "getParameter:rate")), got.toString());
        assertTrue(got.stream().noneMatch(s -> s.endsWith("serialVersionUID")), "a static member is not a field of the body");
        assertTrue(got.stream().noneMatch(s -> s.endsWith("unrelated")), "a same-named type of another module is not the reader's");
    }

    @Test
    void kotlinAnnotationsAndDataClass(@TempDir Path dir) throws Exception {
        write(dir, "build.gradle.kts", "plugins { kotlin(\"jvm\") }\n");
        write(dir, "src/main/kotlin/a/Api.kt", """
                package a
                data class Transfer(val toAccount: String, val amount: Int)
                @RestController
                class Api {
                    @PostMapping("/transfer")
                    fun transfer(@RequestBody tx: Transfer, @RequestHeader("X-Id") id: String): String = "ok"

                    @GetMapping("/find")
                    fun find(@RequestParam q: String): String = q
                }
                """);
        Set<String> got = inputs(extract(dir, "kotlin"), null);
        assertTrue(got.containsAll(Set.of("RequestBody:toAccount", "RequestBody:amount", "RequestHeader:X-Id", "RequestParam:q")), got.toString());
    }

    @Test
    void csharpAttributesImplicitBodyAndRequestReads(@TempDir Path dir) throws Exception {
        write(dir, "Api/Api.csproj", "<Project Sdk=\"Microsoft.NET.Sdk.Web\"></Project>\n");
        write(dir, "Api/Controllers/PayController.cs", """
                public class Transfer { public string ToAccount { get; set; } public int Amount { get; set; } }
                public record Note(string Text);
                [ApiController]
                public class PayController : ControllerBase {
                    [HttpPost("/transfer")]
                    public IActionResult Pay(Transfer tx) { return Ok(Request.Headers["X-Id"]); }

                    [HttpPost("/note")]
                    public IActionResult Add([FromBody] Note note, [FromQuery] string lang) { return Ok(); }

                    [HttpGet("/find")]
                    public IActionResult Find() { return Ok(Request.Query["q"]); }
                }
                """);
        Set<String> got = inputs(extract(dir, "csharp"), null);
        assertTrue(got.containsAll(Set.of("body:ToAccount", "body:Amount", "Headers:X-Id", "FromBody:Text", "FromQuery:lang", "Query:q")), got.toString());
    }

    @Test
    void goReadsDecodedStructsAndNamedHandlers(@TempDir Path dir) throws Exception {
        write(dir, "go.mod", "module example.com/shop\n");
        write(dir, "main.go", """
                package main
                import "net/http"
                func main() {
                	svc := &server{}
                	mux := http.NewServeMux()
                	mux.HandleFunc("/cart", svc.addToCart)
                	mux.HandleFunc(baseUrl+"/pay", payHandler)
                }
                """);
        write(dir, "handlers.go", """
                package main
                import ("encoding/json"; "net/http")
                type payRequest struct {
                	Amount  int    `json:"amount"`
                	Account string `json:"to_account,omitempty"`
                	secret  string `json:"-"`
                	Memo    string
                }
                func (s *server) addToCart(w http.ResponseWriter, r *http.Request) {
                	id := r.FormValue("product_id")
                	q := r.URL.Query().Get("quantity")
                	_ = r.Header.Get("X-Session")
                	_, _ = id, q
                }
                func payHandler(w http.ResponseWriter, r *http.Request) {
                	var req payRequest
                	if err := json.NewDecoder(r.Body).Decode(&req); err != nil { return }
                	resp, _ := http.Get("http://ledger/x")
                	var out payRequest
                	json.NewDecoder(resp.Body).Decode(&out)
                }
                """);
        EdgeLedger ledger = extract(dir, "go");
        assertEquals(Set.of("FormValue:product_id", "Query:quantity", "Header:X-Session"), inputs(ledger, "addToCart"));
        assertEquals(Set.of("json:amount", "json:to_account", "json:Memo"), inputs(ledger, "payHandler"),
                "the wire names of the tags; a client response decoded in the same function adds nothing new");
        assertEquals("addToCart", handlerOf(ledger, "/cart"));
        assertEquals("payHandler", handlerOf(ledger, "/pay"));
    }

    @Test
    void javascriptAndTypescriptReads(@TempDir Path dir) throws Exception {
        write(dir, "package.json", "{ \"name\": \"cart\" }\n");
        write(dir, "server.js", """
                const express = require('express');
                const app = express();
                const orders = require('./orders');
                app.post('/add', (req, res) => {
                    const { sku, qty: quantity } = req.body;
                    res.send(req.query.coupon + req.body['note']);
                });
                app.post('/orders', auth, orders.create);
                """);
        write(dir, "orders.js", """
                exports.create = async (req, res) => {
                    res.json({ id: req.body.customerId });
                };
                """);
        EdgeLedger ledger = extract(dir, "javascript");
        assertTrue(inputs(ledger, null).containsAll(Set.of("body:sku", "body:qty", "query:coupon", "body:note")), inputs(ledger, null).toString());
        assertEquals(Set.of("body:customerId"), inputs(ledger, "create"));
        assertEquals("create", handlerOf(ledger, "/orders"));

        Path ts = dir.resolve("ts");
        write(ts, "package.json", "{ \"name\": \"api\" }\n");
        write(ts, "tsconfig.json", "{}\n");
        write(ts, "src/api.ts", """
                import { Request, Response } from 'express';
                export function pay(req: Request, res: Response): void {
                    const { amount } = req.body;
                    res.send(req.headers.authorization);
                }
                router.post('/pay', pay);
                """);
        EdgeLedger tsLedger = extract(ts, "typescript");
        assertEquals(Set.of("body:amount", "headers:authorization"), inputs(tsLedger, "pay"));
        assertEquals("pay", handlerOf(tsLedger, "/pay"));
    }

    @Test
    void phpSuperglobalsLaravelAndSymfony(@TempDir Path dir) throws Exception {
        write(dir, "composer.json", "{ \"name\": \"a/shop\" }\n");
        write(dir, "routes/web.php", "<?php\nRoute::post('/orders', [OrderController::class, 'store']);\n");
        write(dir, "app/OrderController.php", """
                <?php
                class OrderController {
                    public function store(Request $request) {
                        $a = $request->input('amount');
                        $b = $request->query->get('coupon');
                        return $_POST['note'];
                    }
                }
                """);
        EdgeLedger ledger = extract(dir, "php");
        assertEquals(Set.of("input:amount", "query:coupon", "_POST:note"), inputs(ledger, "store"));
        assertEquals("store", handlerOf(ledger, "/orders"));
    }

    private static Set<String> routes(EdgeLedger ledger) {
        Set<String> out = new TreeSet<>();
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (e.section.equals("http-server")) out.add(e.fields.get("verb") + " " + e.fields.get("path"));
        }
        return out;
    }

    @Test
    void aClassPrefixIsJoinedToItsMethodsRoutes(@TempDir Path dir) throws Exception {
        // ecommerce-microservice-backend-app: @RequestMapping("/api/orders") on the class,
        // @PostMapping with no path on save(). The body belongs to POST /api/orders, not
        // to the GET declared above it.
        write(dir, "pom.xml", "<project><artifactId>orders</artifactId><dependencies><dependency>"
                + "<groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency></dependencies></project>\n");
        write(dir, "src/main/java/a/OrderDto.java", "package a;\npublic class OrderDto { private Integer orderId; private String orderDesc; }\n");
        write(dir, "src/main/java/a/OrderResource.java", """
                package a;
                @RestController
                @RequestMapping("/api/orders")
                public class OrderResource {
                    @GetMapping("/{orderId}")
                    public OrderDto find(@PathVariable("orderId") String id) { return null; }

                    @PostMapping
                    public OrderDto save(@RequestBody final OrderDto orderDto) { return orderDto; }
                }
                """);
        EdgeLedger java = extract(dir, "java");
        assertEquals(Set.of("GetMapping /api/orders/{orderId}", "PostMapping /api/orders"), routes(java));

        Path cs = dir.resolve("cs");
        write(cs, "Api/Api.csproj", "<Project Sdk=\"Microsoft.NET.Sdk.Web\"></Project>\n");
        write(cs, "Api/OrdersController.cs", """
                [ApiController]
                [Route("api/[controller]")]
                public class OrdersController : ControllerBase {
                    [HttpGet("{id}")]
                    public IActionResult Find(string id) { return Ok(); }

                    [HttpPost]
                    public IActionResult Save([FromQuery] string coupon) { return Ok(); }

                    [HttpGet("/healthz")]
                    public IActionResult Health() { return Ok(); }
                }
                """);
        assertEquals(Set.of("HttpGet /api/Orders/{id}", "HttpPost /api/Orders", "HttpGet /healthz"), routes(extract(cs, "csharp")));

        Path kt = dir.resolve("kt");
        write(kt, "build.gradle.kts", "plugins { kotlin(\"jvm\") }\n");
        write(kt, "src/main/kotlin/a/Api.kt", """
                package a
                @RestController
                @RequestMapping("/api/carts")
                class Api {
                    @GetMapping("/{id}")
                    fun find(): String = "x"

                    @PostMapping
                    fun save(): String = "x"
                }
                """);
        assertEquals(Set.of("GetMapping /api/carts/{id}", "PostMapping /api/carts"), routes(extract(kt, "kotlin")));
    }

    private static Set<String> uses(EdgeLedger ledger) {
        Set<String> out = new TreeSet<>();
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (e.section.equals("http-input") && e.fields.containsKey("as")) {
                out.add(e.fields.get("name") + "=" + e.fields.get("as"));
            }
        }
        return out;
    }

    @Test
    void theVariableAFieldGoesToSaysWhatItIsUsedFor(@TempDir Path dir) throws Exception {
        // Fifth Bank of Anthos run: the recipient's account was supplied twice and the
        // transfer still went to the sender, because the generator put the sender's
        // account in account_num. The handler says what that field is: recipient.
        Path py = dir.resolve("py");
        write(py, "requirements.txt", "flask\n");
        write(py, "app.py", """
                from flask import Flask, request
                app = Flask(__name__)
                @app.route('/payment', methods=['POST'])
                def payment():
                    recipient = request.form['account_num']
                    amount = request.form['amount']
                    label = request.form.get('contact_label', None)
                    return 'ok'
                """);
        EdgeLedger ledger = extract(py, "python");
        assertEquals(Set.of("account_num=recipient", "contact_label=label"), uses(ledger), "a variable named like its field adds nothing");
        assertEquals(3, inputs(ledger, null).size(), "one row per read, not one per pattern");

        Path java = dir.resolve("java");
        write(java, "pom.xml", "<project><artifactId>a</artifactId></project>\n");
        write(java, "src/main/java/a/C.java", """
                package a;
                public class C {
                    public String pay(@RequestParam("account_num") String recipient, jakarta.servlet.http.HttpServletRequest request) {
                        String memo = request.getParameter("note");
                        return memo;
                    }
                }
                """);
        assertEquals(Set.of("account_num=recipient", "note=memo"), uses(extract(java, "java")));

        Path kt = dir.resolve("kt");
        write(kt, "build.gradle.kts", "plugins { kotlin(\"jvm\") }\n");
        write(kt, "src/main/kotlin/a/Api.kt", """
                package a
                class Api {
                    @PostMapping("/pay")
                    fun pay(@RequestParam("account_num") recipient: String): String = recipient
                }
                """);
        assertEquals(Set.of("account_num=recipient"), uses(extract(kt, "kotlin")));

        Path cs = dir.resolve("cs");
        write(cs, "Api/Api.csproj", "<Project Sdk=\"Microsoft.NET.Sdk.Web\"></Project>\n");
        write(cs, "Api/PayController.cs", """
                public class PayController : ControllerBase {
                    [HttpPost("/pay")]
                    public IActionResult Pay() { var recipient = Request.Form["account_num"]; return Ok(recipient); }
                }
                """);
        assertEquals(Set.of("account_num=recipient"), uses(extract(cs, "csharp")));

        Path go = dir.resolve("go");
        write(go, "go.mod", "module example.com/pay\n");
        write(go, "main.go", """
                package main
                import "net/http"
                func pay(w http.ResponseWriter, r *http.Request) {
                	recipient := r.FormValue("account_num")
                	_ = recipient
                }
                """);
        assertEquals(Set.of("account_num=recipient"), uses(extract(go, "go")));

        Path js = dir.resolve("js");
        write(js, "package.json", "{ \"name\": \"pay\" }\n");
        write(js, "server.js", """
                app.post('/pay', (req, res) => {
                    const recipient = req.body.account_num;
                    const { qty: quantity } = req.body;
                    res.send(recipient + quantity);
                });
                """);
        assertEquals(Set.of("account_num=recipient", "qty=quantity"), uses(extract(js, "javascript")));

        Path php = dir.resolve("php");
        write(php, "composer.json", "{ \"name\": \"a/pay\" }\n");
        write(php, "pay.php", """
                <?php
                function pay($request) {
                    $recipient = $_POST['account_num'];
                    $memo = $request->input('note');
                }
                """);
        assertEquals(Set.of("account_num=recipient", "note=memo"), uses(extract(php, "php")));
    }
}
