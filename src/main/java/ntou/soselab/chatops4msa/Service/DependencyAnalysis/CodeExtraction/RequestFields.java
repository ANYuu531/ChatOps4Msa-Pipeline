package ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a route's handler reads from the request, as rows the traffic generator can be
 * given (2026-12-17). A route that answers 400 does not say which field it wanted; its
 * source does.
 *
 * <p>The query packs write an {@code http-input} row in one of three shapes, because a
 * handler names its fields in one of three ways:
 * <ul>
 *   <li>{@code name}: the field is written at the read ({@code request.form['amount']},
 *       {@code @RequestParam("amount")}, {@code r.FormValue("amount")},
 *       {@code req.body.amount}, {@code $_POST['amount']}, {@code Request.Form["amount"]});</li>
 *   <li>{@code type}: the body is bound to a declared type
 *       ({@code @RequestBody Transaction t}, {@code [FromBody] Transaction t}); its fields
 *       are the type's fields;</li>
 *   <li>{@code bindvar}: the body is decoded into a variable ({@code c.BindJSON(&req)});
 *       the variable's declaration gives the type.</li>
 * </ul>
 * The lookup rows that resolve the last two ({@code in-type}, {@code in-var}) and the
 * ones that tie a field to a route whose handler is passed by name ({@code in-fn},
 * {@code in-handler}) are consumed here and removed, as rule 47's bindings are.
 *
 * <p>Limits: a type is found by its simple name within one language (the declaration
 * closest to the reader in the directory tree); inherited and nested fields are not followed.
 * A row whose type cannot be resolved is dropped rather than guessed.
 */
final class RequestFields {

    private RequestFields() {
    }

    static final String INPUT = "http-input";
    static final String FN = "in-fn";
    static final String TYPE = "in-type";
    static final String VAR = "in-var";
    static final String HANDLER = "in-handler";
    static final String PREFIX = "in-prefix";

    static boolean lookupRow(String section) {
        return FN.equals(section) || TYPE.equals(section) || VAR.equals(section) || HANDLER.equals(section)
                || PREFIX.equals(section);
    }

    /** {@code json:"amount,omitempty"} / {@code form:"amount"}: the wire name a Go struct tag gives a field. */
    private static final Pattern TAG = Pattern.compile("(?:json|form|query|schema)\\s*:\\s*\\\\?\"([^\",\\\\]+)");

    static void resolve(EdgeLedger ledger) {
        Map<String, TreeMap<Integer, String>> fnByFile = new LinkedHashMap<>();
        Map<String, Map<String, TreeMap<Integer, String>>> varByFile = new LinkedHashMap<>();
        Map<String, Map<String, Set<String>>> fieldsByType = new LinkedHashMap<>(); // type -> file -> wire names
        Map<String, String> handlerAt = new LinkedHashMap<>();
        Map<String, TreeMap<Integer, Map<String, String>>> prefixByFile = new LinkedHashMap<>();
        boolean any = false;

        for (EdgeLedger.Edge e : ledger.getEdges()) {
            Map<String, String> f = e.fields;
            switch (e.section) {
                case FN -> {
                    String name = clean(f.get("name"));
                    if (!name.isEmpty()) fnByFile.computeIfAbsent(e.file, k -> new TreeMap<>()).put(e.line, name);
                }
                case VAR -> {
                    String name = clean(f.get("name"));
                    String type = clean(f.get("type"));
                    if (!name.isEmpty() && !type.isEmpty()) {
                        varByFile.computeIfAbsent(e.file, k -> new LinkedHashMap<>())
                                .computeIfAbsent(name, k -> new TreeMap<>()).put(e.line, type);
                    }
                }
                case TYPE -> {
                    String type = clean(f.get("type"));
                    String name = wireName(f);
                    if (!type.isEmpty() && !name.isEmpty()) {
                        fieldsByType.computeIfAbsent(type, k -> new LinkedHashMap<>())
                                .computeIfAbsent(e.file, k -> new LinkedHashSet<>()).add(name);
                    }
                }
                case HANDLER -> {
                    String name = clean(f.get("name"));
                    if (!name.isEmpty()) handlerAt.put(e.file + "|" + e.line + "|" + clean(f.get("path")), name);
                }
                case PREFIX -> prefixByFile.computeIfAbsent(e.file, k -> new TreeMap<>()).put(e.line, f);
                case INPUT -> any = true;
                default -> {
                }
            }
        }

        // A route registered with a named handler (mux.HandleFunc("/cart", h.viewCart)):
        // the name is how its fields, read in another function or file, find it.
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (!"http-server".equals(e.section)) continue;
            String handler = handlerAt.get(e.file + "|" + e.line + "|" + clean(e.fields.get("path")));
            if (handler != null) e.fields.put("handler", handler);
        }

        joinClassPrefixes(ledger, prefixByFile);

        List<EdgeLedger.Edge> expanded = new ArrayList<>();
        Map<String, EdgeLedger.Edge> byRead = new LinkedHashMap<>();
        if (any) {
            for (EdgeLedger.Edge e : ledger.getEdges()) {
                if (!INPUT.equals(e.section) || e.fields.containsKey("resolved")) continue;
                Map.Entry<Integer, String> fn = fnByFile.getOrDefault(e.file, new TreeMap<>()).floorEntry(e.line);
                String source = clean(e.fields.get("source"));
                String name = clean(e.fields.get("name"));
                Set<String> names = new LinkedHashSet<>();
                if (!name.isEmpty()) {
                    names.add(name);
                } else {
                    String type = clean(e.fields.get("type"));
                    if (type.isEmpty()) {
                        String var = clean(e.fields.get("bindvar"));
                        Map.Entry<Integer, String> declared = varByFile.getOrDefault(e.file, Map.of())
                                .getOrDefault(var, new TreeMap<>()).floorEntry(e.line);
                        if (declared != null) type = declared.getValue();
                    }
                    Map<String, Set<String>> declaredIn = fieldsByType.getOrDefault(type, Map.of());
                    names.addAll(closest(declaredIn, e.file));
                }
                // What the handler takes the field for: the variable its value goes to
                // (recipient = request.form['account_num']). Said only when it adds something.
                String as = clean(e.fields.get("as"));
                if (as.equalsIgnoreCase(name) || as.replace("_", "").equalsIgnoreCase(name.replace("_", "").replace("-", ""))) as = "";
                for (String n : names) {
                    String key = e.file + "|" + e.line + "|" + source + "|" + n;
                    EdgeLedger.Edge same = byRead.get(key);
                    if (same != null) {
                        // One read matched by two patterns (the read, and the read being assigned).
                        if (!as.isEmpty()) same.fields.putIfAbsent("as", as);
                        continue;
                    }
                    Map<String, String> fields = new LinkedHashMap<>();
                    fields.put("source", source.isEmpty() ? "request" : source);
                    fields.put("name", n);
                    if (fn != null) fields.put("fn", fn.getValue());
                    if (!as.isEmpty()) fields.put("as", as);
                    fields.put("resolved", "true");
                    EdgeLedger.Edge row = new EdgeLedger.Edge(INPUT, fields, e.file, e.line, e.confidence);
                    byRead.put(key, row);
                    expanded.add(row);
                }
            }
        }
        ledger.getEdges().removeIf(e -> lookupRow(e.section) || (INPUT.equals(e.section) && !e.fields.containsKey("resolved")));
        for (EdgeLedger.Edge e : expanded) ledger.add(e);
    }

    /**
     * A controller class puts a prefix before its methods' routes
     * ({@code @RequestMapping("/api/orders")} + {@code @GetMapping("/{id}")}); the route a
     * client can call is the two joined. The class's own row is the prefix, not a route,
     * once a method row has taken it. ASP.NET templates carry no leading slash and may name
     * the controller by token ({@code api/[controller]}); both are written out.
     */
    private static void joinClassPrefixes(EdgeLedger ledger, Map<String, TreeMap<Integer, Map<String, String>>> prefixByFile) {
        Set<EdgeLedger.Edge> prefixRows = new LinkedHashSet<>();
        Set<String> filesWithMethodRoutes = new LinkedHashSet<>();
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (!"http-server".equals(e.section)) continue;
            boolean csharp = e.file.endsWith(".cs");
            String path = clean(e.fields.get("path"));
            TreeMap<Integer, Map<String, String>> prefixes = prefixByFile.get(e.file);
            Map.Entry<Integer, Map<String, String>> prefix = prefixes == null ? null : prefixes.floorEntry(e.line);
            if (prefix == null) {
                if (path.isEmpty()) e.fields.put("path", "/");
                else if (csharp && !path.startsWith("/")) e.fields.put("path", "/" + path);
                continue;
            }
            String raw = clean(prefix.getValue().get("path"));
            if (prefix.getKey() == e.line && raw.equals(path)) {
                prefixRows.add(e); // the class's own annotation
                continue;
            }
            String cls = clean(prefix.getValue().get("class"));
            String head = raw.replace("[controller]", cls.endsWith("Controller") ? cls.substring(0, cls.length() - "Controller".length()) : cls);
            // An absolute method template ("/health" or "~/health") ignores the class route in ASP.NET.
            if (csharp && (path.startsWith("/") || path.startsWith("~/"))) {
                e.fields.put("path", path.startsWith("~") ? path.substring(1) : path);
            } else {
                e.fields.put("path", join(head, path));
            }
            filesWithMethodRoutes.add(e.file);
        }
        ledger.getEdges().removeIf(e -> prefixRows.contains(e) && filesWithMethodRoutes.contains(e.file));
        for (EdgeLedger.Edge e : prefixRows) {
            if (!filesWithMethodRoutes.contains(e.file) && e.file.endsWith(".cs") && !clean(e.fields.get("path")).startsWith("/")) {
                e.fields.put("path", "/" + clean(e.fields.get("path")));
            }
        }
    }

    private static String join(String prefix, String path) {
        String a = prefix.replaceAll("/+$", "");
        if (!a.isEmpty() && !a.startsWith("/")) a = "/" + a;
        String b = path.isEmpty() || path.startsWith("/") ? path : "/" + path;
        String joined = a + b;
        return joined.isEmpty() ? "/" : joined;
    }

    /**
     * A simple type name declared in several files (every service of a monorepo has its
     * own Order): the declaration sharing the longest directory prefix with the reader is
     * the reader's. Two equally close declarations with different fields are not chosen between.
     */
    private static Set<String> closest(Map<String, Set<String>> declaredIn, String reader) {
        int best = -1;
        Set<String> chosen = Set.of();
        boolean tie = false;
        for (Map.Entry<String, Set<String>> d : declaredIn.entrySet()) {
            int shared = d.getKey().equals(reader) ? Integer.MAX_VALUE : sharedDirs(d.getKey(), reader);
            if (shared > best) {
                best = shared;
                chosen = d.getValue();
                tie = false;
            } else if (shared == best && !d.getValue().equals(chosen)) {
                tie = true;
            }
        }
        return tie ? Set.of() : chosen;
    }

    private static int sharedDirs(String a, String b) {
        String[] x = a.split("/");
        String[] y = b.split("/");
        int n = 0;
        while (n < x.length - 1 && n < y.length - 1 && x[n].equals(y[n])) n++;
        return n;
    }

    private static String wireName(Map<String, String> f) {
        String tag = f.get("tag");
        if (tag != null) {
            Matcher m = TAG.matcher(tag);
            if (m.find()) return "-".equals(m.group(1)) ? "" : m.group(1);
        }
        return clean(f.get("name"));
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
