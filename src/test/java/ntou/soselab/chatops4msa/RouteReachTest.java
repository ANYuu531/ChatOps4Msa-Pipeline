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
 * 2026-12-18: which route's handler reaches which outbound address. The generator was told
 * "frontend -> ledgerwriter is missing" and a list of routes; which route makes that call
 * was its guess, and the guess changed between runs. Each case is a way a handler gets to
 * its call: directly, through a name the address was stored under, through a helper.
 */
class RouteReachTest {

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
        assertTrue(ledger.getEdges().stream().noneMatch(e -> e.section.equals("fn-span")), "extent rows are consumed");
        return ledger;
    }

    /** "route path <- line text" for every reach row: the route and the source line it reaches. */
    private static Set<String> reaches(EdgeLedger ledger, Path dir) throws Exception {
        Set<String> out = new TreeSet<>();
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (!e.section.equals("route-reach")) continue;
            String path = ledger.getEdges().stream()
                    .filter(r -> r.section.equals("http-server") && r.file.equals(e.file) && r.line == e.line)
                    .map(r -> r.fields.get("path")).findFirst().orElse("?");
            String line = Files.readAllLines(dir.resolve(e.file)).get(Integer.parseInt(e.fields.get("decl")) - 1).trim();
            out.add(path + " <- " + line);
        }
        return out;
    }

    /** Bank of Anthos's frontend: the address is stored in app.config at the bottom, used in a helper. */
    @Test
    void pythonAddressStoredUnderAConfigKeyAndUsedInAHelper(@TempDir Path dir) throws Exception {
        write(dir, "requirements.txt", "flask\nrequests\n");
        write(dir, "frontend.py", """
                import os
                import requests
                from flask import Flask, request

                def create_app():
                    app = Flask(__name__)

                    @app.route('/home')
                    def home():
                        return requests.get(url=app.config["BALANCES_URI"]).text

                    @app.route('/payment', methods=['POST'])
                    def payment():
                        recipient = request.form['account_num']
                        _submit_transaction({"to": recipient})
                        return 'ok'

                    @app.route('/logout', methods=['POST'])
                    def logout():
                        return 'bye'

                    def _submit_transaction(data):
                        return requests.post(url=app.config["TRANSACTIONS_URI"], json=data)

                    app.config["TRANSACTIONS_URI"] = 'http://{}/transactions'.format(
                        os.environ.get('TRANSACTIONS_API_ADDR'))
                    app.config["BALANCES_URI"] = 'http://{}/balances'.format(
                        os.environ.get('BALANCES_API_ADDR'))
                    return app
                """);
        Set<String> got = reaches(extract(dir, "python"), dir);
        assertTrue(got.contains("/payment <- os.environ.get('TRANSACTIONS_API_ADDR'))"), got.toString());
        assertTrue(got.contains("/home <- os.environ.get('BALANCES_API_ADDR'))"), got.toString());
        assertTrue(got.stream().noneMatch(r -> r.startsWith("/logout")), "a handler that calls nothing reaches nothing: " + got);
        assertTrue(got.stream().noneMatch(r -> r.startsWith("/home <- os.environ.get('TRANSACTIONS")),
                "/home does not submit a transaction: " + got);
    }

    /** Bank of Anthos's ledgerwriter: a constructor parameter annotated on the line above, used in a private method. */
    @Test
    void javaValueParameterUsedInAMethodTheHandlerCalls(@TempDir Path dir) throws Exception {
        write(dir, "pom.xml", "<project><dependencies><dependency><artifactId>spring-boot-starter-web</artifactId></dependency></dependencies></project>");
        write(dir, "src/main/java/demo/LedgerWriterController.java", """
                package demo;

                import org.springframework.beans.factory.annotation.Value;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.client.RestTemplate;

                @RestController
                public class LedgerWriterController {
                    private final String balancesApiUri;
                    private final RestTemplate rest = new RestTemplate();

                    public LedgerWriterController(
                            @Value("http://${BALANCES_API_ADDR}/balances")
                                    String balancesApiUri) {
                        this.balancesApiUri = balancesApiUri;
                    }

                    @GetMapping("/ready")
                    public String ready() {
                        return "ok";
                    }

                    @PostMapping("/transactions")
                    public String addTransaction(@RequestBody String body) {
                        int balance = getAvailableBalance("1");
                        return "ok" + balance;
                    }

                    private int getAvailableBalance(String account) {
                        String uri = balancesApiUri + "/" + account;
                        return rest.getForObject(uri, Integer.class);
                    }
                }
                """);
        Set<String> got = reaches(extract(dir, "java"), dir);
        assertEquals(Set.of("/transactions <- @Value(\"http://${BALANCES_API_ADDR}/balances\")"), got);
    }

    /** An Express route registered with an inline callback that goes through a helper. */
    @Test
    void javascriptInlineCallbackThroughAHelper(@TempDir Path dir) throws Exception {
        write(dir, "package.json", "{\"dependencies\":{\"express\":\"4\",\"request\":\"2\"}}");
        write(dir, "server.js", """
                const express = require('express');
                const request = require('request');
                const app = express();
                var catalogueHost = process.env.CATALOGUE_HOST || 'catalogue';

                app.get('/health', (req, res) => {
                    res.send('ok');
                });

                app.get('/add/:id/:sku', (req, res) => {
                    getProduct(req.params.sku).then((p) => res.json(p));
                });

                function getProduct(sku) {
                    return new Promise((resolve, reject) => {
                        request('http://' + catalogueHost + ':8080/product/' + sku, (err, r, body) => resolve(body));
                    });
                }
                """);
        Set<String> got = reaches(extract(dir, "javascript"), dir);
        assertTrue(got.contains("/add/:id/:sku <- var catalogueHost = process.env.CATALOGUE_HOST || 'catalogue';"), got.toString());
        assertTrue(got.stream().noneMatch(r -> r.startsWith("/health")), got.toString());
    }

    /** A name the file assigns in two places is two values: it is not followed. */
    @Test
    void aNameAssignedTwiceIsNotFollowed(@TempDir Path dir) throws Exception {
        write(dir, "requirements.txt", "flask\nrequests\n");
        write(dir, "app.py", """
                import os
                import requests
                from flask import Flask
                app = Flask(__name__)
                target = os.environ.get('ORDERS_ADDR')

                @app.route('/a')
                def a():
                    target = 'somewhere else'
                    return requests.get(target).text
                """);
        Set<String> got = reaches(extract(dir, "python"), dir);
        assertTrue(got.stream().noneMatch(r -> r.contains("ORDERS_ADDR")), got.toString());
    }
}
