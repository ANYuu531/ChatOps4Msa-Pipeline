package ntou.soselab.chatops4msa.Service.DependencyAnalysis.CodeExtraction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which route's handler reaches which outbound address, read from the source (2026-12-18).
 *
 * The traffic generator is told which edges are still unobserved and which routes the
 * entry URL serves; the step between the two (which route makes the service call the
 * other one) was left to it, and it answered differently from run to run. The source
 * holds that step. An edge in the graph is drawn from a line of code (its provenance
 * reference, {@code frontend.py:663}); this pass follows that line to the routes whose
 * handlers use it:
 *
 * <ol>
 *   <li>the line itself sits in a function (a client call written in the handler); or the
 *       line gives the address a name ({@code app.config["TRANSACTIONS_URI"] = …},
 *       {@code @Value("…") String balancesApiUri}) and that name is used in a function;</li>
 *   <li>the functions of the same file that call that function, and their callers;</li>
 *   <li>every route whose handler is one of them.</li>
 * </ol>
 *
 * Each (route, line) pair becomes a {@code route-reach} row at the route's location with
 * {@code decl} = the line. {@code EntryRoutes} joins it to the graph's edges.
 *
 * <p>Limits, all on the side of saying nothing: one file at a time (a name declared in one
 * file and used in another is not followed); calls are matched by function name; a name is
 * followed only when the file assigns it in one place. "Reaches" means the handler's code
 * contains a path to the call, not that every request takes it.
 */
public final class RouteReach {

    private RouteReach() {
    }

    /** Lookup rows: a function's first and last line. Removed once the pass has run. */
    public static final String SPAN = "fn-span";
    /** The result rows: a route (file, line) and the line of an address its handler reaches. */
    public static final String REACH = "route-reach";

    /** Rows that are never the origin of an edge. */
    private static final Set<String> NOT_AN_ADDRESS = Set.of("http-server", "http-input", "import", SPAN, REACH,
            "parsed-dir", "name-constant", "name-ref", "jpa", "service-root");

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern DECLARED = Pattern.compile("\\b(?:val|var|let|const)\\s+([A-Za-z_][A-Za-z0-9_]*)");
    private static final Pattern BY_REFERENCE = Pattern.compile("&\\s*[A-Za-z_][A-Za-z0-9_.]*\\.([A-Za-z_][A-Za-z0-9_]*)");
    private static final Pattern TYPED_LAST = Pattern.compile("[A-Za-z_][A-Za-z0-9_<>\\[\\],.?]*\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*$");

    /** Names too common to stand for one address, or to stand for one function. */
    private static final Set<String> COMMON = Set.of("self", "this", "String", "string", "const", "final", "static",
            "private", "public", "protected", "return", "await", "async", "None", "null", "true", "false", "config",
            "value", "client", "http", "https", "host", "port", "addr", "name", "data", "result", "response", "request",
            "resp", "body", "get", "post", "put", "delete", "patch", "head", "options", "send", "fetch", "call", "run",
            "main", "init", "close", "open", "read", "write", "handle", "execute", "query", "exec", "new", "format");

    private record Fn(String name, int start, int end) {
        boolean holds(int line) {
            return line >= start && line <= end;
        }
    }

    public static void apply(EdgeLedger ledger, Map<String, String> sources) {
        Map<String, List<Fn>> fnsByFile = new LinkedHashMap<>();
        Map<String, List<EdgeLedger.Edge>> routesByFile = new LinkedHashMap<>();
        Map<String, Map<Integer, Set<String>>> declsByFile = new LinkedHashMap<>();
        for (EdgeLedger.Edge e : ledger.getEdges()) {
            if (SPAN.equals(e.section)) {
                int end;
                try {
                    end = Integer.parseInt(e.fields.getOrDefault("end", ""));
                } catch (NumberFormatException x) {
                    continue;
                }
                fnsByFile.computeIfAbsent(e.file, k -> new ArrayList<>())
                        .add(new Fn(e.fields.getOrDefault("name", ""), e.line, end));
            } else if ("http-server".equals(e.section)) {
                if (e.line > 0) routesByFile.computeIfAbsent(e.file, k -> new ArrayList<>()).add(e);
            } else if (!NOT_AN_ADDRESS.contains(e.section) && !RequestFields.lookupRow(e.section) && e.line > 0) {
                declsByFile.computeIfAbsent(e.file, k -> new LinkedHashMap<>())
                        .computeIfAbsent(e.line, k -> new LinkedHashSet<>()).addAll(e.fields.values());
            }
        }

        List<EdgeLedger.Edge> found = new ArrayList<>();
        for (Map.Entry<String, List<EdgeLedger.Edge>> perFile : routesByFile.entrySet()) {
            String file = perFile.getKey();
            String text = sources.get(file);
            Map<Integer, Set<String>> decls = declsByFile.get(file);
            if (text == null || decls == null) continue;
            String[] lines = text.split("\n", -1);
            List<Fn> fns = new ArrayList<>(fnsByFile.getOrDefault(file, List.of()));

            // A route's handler: the function it names, the function declared right under
            // it (a decorator, an annotation), or the callback written inside the call.
            Map<EdgeLedger.Edge, Fn> handlerOf = new LinkedHashMap<>();
            for (EdgeLedger.Edge route : perFile.getValue()) {
                Fn handler = null;
                String named = route.fields.getOrDefault("handler", "");
                if (!named.isEmpty()) {
                    String simple = named.substring(named.lastIndexOf('.') + 1);
                    List<Fn> same = fns.stream().filter(f -> f.name().equals(simple)).toList();
                    if (same.size() == 1) handler = same.get(0);
                } else if (route.line <= lines.length && lines[route.line - 1].trim().matches("^(@|\\[|#\\[).*")) {
                    // Written above its function: @app.route(…), @PostMapping(…), [HttpPost(…)], #[Route(…)].
                    for (Fn f : fns) {
                        if (f.start() < route.line || f.start() > route.line + 8) continue;
                        if (handler == null || f.start() < handler.start()) handler = f;
                    }
                } else {
                    // Registered by a call whose argument is the handler: app.get('/x', (req, res) => {…}).
                    int end = callEnd(lines, route.line);
                    if (end > route.line) {
                        handler = new Fn("", route.line, end);
                        fns.add(handler);
                    }
                }
                if (handler != null) handlerOf.put(route, handler);
            }
            if (handlerOf.isEmpty()) continue;

            for (Map.Entry<Integer, Set<String>> decl : decls.entrySet()) {
                int line = decl.getKey();
                if (line > lines.length) continue;
                Set<Fn> reached = new LinkedHashSet<>();
                Fn at = innermost(fns, line);
                if (at != null) reached.add(at);

                int[] statement = statementAround(lines, line);
                Set<String> carriers = new LinkedHashSet<>();
                String carrier = carrierOf(join(lines, statement[0], statement[1]), decl.getValue());
                if (carrier != null && assignedOnce(lines, carrier, statement)) carriers.add(carrier);
                // A name handed on to a member (conn built from addr, kept on the server struct).
                for (int depth = 0; depth < 2; depth++) {
                    Set<String> next = new LinkedHashSet<>();
                    for (String c : carriers) {
                        Pattern token = token(c);
                        for (int i = 1; i <= lines.length; i++) {
                            if (i >= statement[0] && i <= statement[1]) continue;
                            String l = lines[i - 1];
                            if (!token.matcher(l).find()) continue;
                            String alias = memberTarget(l, c);
                            if (alias != null && !carriers.contains(alias)) next.add(alias);
                        }
                    }
                    if (!carriers.addAll(next)) break;
                }
                for (String c : carriers) {
                    Pattern token = token(c);
                    for (int i = 1; i <= lines.length; i++) {
                        if (i >= statement[0] && i <= statement[1]) continue;
                        if (!token.matcher(lines[i - 1]).find()) continue;
                        Fn user = innermost(fns, i);
                        if (user != null) reached.add(user);
                    }
                }
                if (reached.isEmpty()) continue;

                // The callers of a reached function, to a fixpoint, within the file.
                boolean grew = true;
                while (grew) {
                    grew = false;
                    for (Fn callee : new ArrayList<>(reached)) {
                        if (callee.name().length() < 3 || COMMON.contains(callee.name())) continue;
                        Pattern call = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(callee.name()) + "\\s*\\(");
                        for (int i = 1; i <= lines.length; i++) {
                            if (i == callee.start() || !call.matcher(lines[i - 1]).find()) continue;
                            if (isDeclarationOf(fns, callee.name(), i)) continue;
                            Fn caller = innermost(fns, i);
                            if (caller != null && reached.add(caller)) grew = true;
                        }
                    }
                }

                for (Map.Entry<EdgeLedger.Edge, Fn> h : handlerOf.entrySet()) {
                    if (!reached.contains(h.getValue())) continue;
                    Map<String, String> fields = new LinkedHashMap<>();
                    fields.put("decl", String.valueOf(line));
                    found.add(new EdgeLedger.Edge(REACH, fields, file, h.getKey().line, "Medium (same-file reading)"));
                }
            }
        }
        ledger.getEdges().removeIf(e -> SPAN.equals(e.section));
        for (EdgeLedger.Edge e : found) ledger.add(e);
    }

    /** The innermost function holding a line; null when the line is outside every function. */
    private static Fn innermost(List<Fn> fns, int line) {
        Fn best = null;
        for (Fn f : fns) {
            if (!f.holds(line)) continue;
            if (best == null || f.start() > best.start() || (f.start() == best.start() && f.end() < best.end())) best = f;
        }
        return best;
    }

    /** True when a line is where a function of this name starts: its header, not a call to it. */
    private static boolean isDeclarationOf(List<Fn> fns, String name, int line) {
        for (Fn f : fns) if (f.start() == line && f.name().equals(name)) return true;
        return false;
    }

    /** The last line of the call that starts on a line: where its brackets close. */
    private static int callEnd(String[] lines, int from) {
        int depth = 0;
        boolean opened = false;
        for (int i = from; i <= lines.length && i < from + 400; i++) {
            for (char c : lines[i - 1].toCharArray()) {
                if (c == '(' || c == '{') {
                    depth++;
                    opened = true;
                } else if (c == ')' || c == '}') {
                    depth--;
                }
            }
            if (opened && depth <= 0) return i;
        }
        return from;
    }

    /** The first and last line of the statement a line belongs to, by its brackets. */
    private static int[] statementAround(String[] lines, int line) {
        int first = line, last = line;
        int balance = balance(lines[line - 1]);
        while (balance < 0 && first > 1 && line - first < 6) {
            first--;
            balance += balance(lines[first - 1]);
        }
        while (balance > 0 && last < lines.length && last - line < 6) {
            last++;
            balance += balance(lines[last - 1]);
        }
        // An annotation alone on its line belongs to the declaration under it:
        //   @Value("http://${BALANCES_API_ADDR}/balances")
        //           String balancesApiUri,
        while (last < lines.length && last - line < 3
                && join(lines, first, last).matches("^(@[A-Za-z_][A-Za-z0-9_.]*(\\(.*\\))?\\s*)+$")) {
            last++;
        }
        return new int[]{first, last};
    }

    private static int balance(String line) {
        int b = 0;
        for (char c : line.toCharArray()) {
            if (c == '(' || c == '[') b++;
            else if (c == ')' || c == ']') b--;
        }
        return b;
    }

    private static String join(String[] lines, int first, int last) {
        StringBuilder sb = new StringBuilder();
        for (int i = first; i <= last; i++) sb.append(lines[i - 1].trim()).append(' ');
        return sb.toString().trim();
    }

    /**
     * The name a statement gives its address: the target of an assignment, a declared
     * variable, a member passed by reference, or the name a typed declaration ends with.
     * Null when the statement names nothing, or only something common.
     */
    static String carrierOf(String statement, Set<String> rowValues) {
        String name = null;
        int eq = assignmentAt(statement);
        if (eq > 0) {
            Matcher m = IDENT.matcher(statement.substring(0, eq));
            while (m.find()) name = m.group();
        }
        if (name == null) {
            Matcher m = DECLARED.matcher(statement);
            if (m.find()) name = m.group(1);
        }
        if (name == null) {
            Matcher m = BY_REFERENCE.matcher(statement);
            if (m.find()) name = m.group(1);
        }
        if (name == null) {
            Matcher m = TYPED_LAST.matcher(statement.replaceAll("[,;){\\s]+$", ""));
            if (m.find()) name = m.group(1);
        }
        if (name == null || name.length() < 4 || COMMON.contains(name)) return null;
        for (String v : rowValues) if (v != null && v.equals(name)) return null;
        return name;
    }

    /** The index of an assignment's "=" outside any bracket or quote; -1 when there is none. */
    private static int assignmentAt(String s) {
        int depth = 0;
        char quote = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote && s.charAt(i - 1) != '\\') quote = 0;
                continue;
            }
            if (c == '"' || c == '\'' || c == '`') {
                // A subscript key (config["X"]) is part of the target; a quote at depth 0 is a value.
                quote = c;
            } else if (c == '(' || c == '{') {
                depth++;
            } else if (c == ')' || c == '}') {
                depth--;
            } else if (c == '=' && depth == 0) {
                char before = i > 0 ? s.charAt(i - 1) : ' ';
                char after = i + 1 < s.length() ? s.charAt(i + 1) : ' ';
                if (after == '=' || after == '>' || before == '=' || before == '!' || before == '<' || before == '>') continue;
                return i;
            }
        }
        return -1;
    }

    /** The member a line assigns (or passes by reference) while using a carrier; null for a plain local. */
    private static String memberTarget(String line, String carrier) {
        String name = null;
        int eq = assignmentAt(line);
        if (eq > 0) {
            String target = line.substring(0, eq).trim();
            if (target.contains(".") || target.contains("[")) {
                Matcher m = IDENT.matcher(target);
                while (m.find()) name = m.group();
            }
        }
        if (name == null) {
            Matcher m = BY_REFERENCE.matcher(line);
            while (m.find()) if (!m.group(1).equals(carrier)) name = m.group(1);
        }
        if (name == null || name.equals(carrier) || name.length() < 4 || COMMON.contains(name)) return null;
        return name;
    }

    /** True when no other statement of the file assigns this name (a second one is another value). */
    private static boolean assignedOnce(String[] lines, String name, int[] statement) {
        Pattern assigned = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "[\"'\\]]*\\s*:?=(?![=>])");
        Pattern self = Pattern.compile("[.>]" + Pattern.quote(name) + "\\s*=\\s*" + Pattern.quote(name) + "\\s*;?\\s*$");
        int others = 0;
        for (int i = 1; i <= lines.length; i++) {
            if (i >= statement[0] && i <= statement[1]) continue;
            String l = lines[i - 1];
            if (assigned.matcher(l).find() && !self.matcher(l).find()) others++;
        }
        return others == 0;
    }

    private static Pattern token(String name) {
        return Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])");
    }
}
