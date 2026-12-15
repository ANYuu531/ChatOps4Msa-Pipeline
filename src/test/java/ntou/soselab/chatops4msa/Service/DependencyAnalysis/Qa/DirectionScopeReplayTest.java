package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Offline, no API: what {@link DirectionScope} changes, replayed on results machine B already wrote.
 *
 * <ul>
 *   <li>{@code -Dqa.direction.diagnose=capability,hard,hard2} prints the reading of every sentence in
 *       those hold-outs whose expected intent is one of the four — the development view the rules
 *       were written against. Only development sets belong here: reading the calibration or test
 *       sets while writing rules would spoil them.</li>
 *   <li>{@code -Dqa.direction.replay=<csv>[,<csv>…]} replays QuestionRefinerHoldoutTest's
 *       per-question CSVs: the router's intent turned by the reading (confidence unchanged — the
 *       reading never changes a score), the rewording's route turned by its own reading and gated by
 *       the question's, the planner's intents turned. A rewording that now reaches the same-meaning
 *       judge without having been judged in the run is counted apart ("needs the judge"): only
 *       machine B can say.</li>
 * </ul>
 * Writes {@code target/qa-calibration/direction-scope-replay.md}.
 */
public class DirectionScopeReplayTest {

    /**
     * {@code -Dqa.direction.readings=parallel} (2026-12-10): the reading of every sentence of a hold-out, one TSV
     * row each, for scoring outside (docs/experiments/2026-12-10-language/score_readings.py). Reading only, no
     * rule changes: on a test set this is the measurement, run once the rules are frozen.
     */
    @Test
    void readings() throws Exception {
        String which = System.getProperty("qa.direction.readings", "");
        assumeTrue(!which.isBlank(), "set -Dqa.direction.readings=parallel");
        // Comma-separated: one file per set. Every hold-out can be dumped (2026-12-11: before and after a rule change,
        // to diff every reading that moved).
        for (String name : which.split(",")) dumpReadings(name.trim());
    }

    private static final Map<String, String> ALL_SETS = Map.of("parallel", CalibrationSupport.PARALLEL_RESOURCE,
            "direction", CalibrationSupport.DIRECTION_RESOURCE, "capability", CalibrationSupport.CAPABILITY_RESOURCE,
            "calibration", CalibrationSupport.HOLDOUT_RESOURCE, "fresh", CalibrationSupport.FRESH_HOLDOUT_RESOURCE,
            "hard", CalibrationSupport.HARD_HOLDOUT_RESOURCE, "hard2", CalibrationSupport.HARD2_HOLDOUT_RESOURCE,
            "hard3", CalibrationSupport.HARD3_HOLDOUT_RESOURCE);

    private static void dumpReadings(String which) throws Exception {
        String resource = ALL_SETS.get(which);
        if (resource == null) throw new IllegalArgumentException("unknown set: " + which);
        StringBuilder sb = new StringBuilder("project\texpected\tmentions\tdirection\tscope\twhy\tquestion\tnote\n");
        for (CalibrationSupport.HoldoutRow r : CalibrationSupport.loadHoldout(resource)) {
            DependencyGraph g = CalibrationSupport.projectGraph(r.project);
            List<DependencyGraph.Node> m = GraphGrounding.mentionedNodes(r.question, g);
            DirectionScope.Reading reading = DirectionScope.read(r.question, m);
            sb.append(String.join("\t", r.project, String.join("|", r.expected), String.valueOf(m.size()),
                    reading.direction.name(), reading.scope.name(), reading.why, r.question, r.note)).append('\n');
        }
        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Path out = CalibrationSupport.OUT_DIR.resolve("direction-readings-" + which.trim() + ".tsv");
        Files.writeString(out, sb.toString());
        System.out.println("wrote " + out);
    }

    @Test
    void diagnose() throws Exception {
        String which = System.getProperty("qa.direction.diagnose", "");
        assumeTrue(!which.isBlank(), "set -Dqa.direction.diagnose=capability,hard,hard2");
        Map<String, String> res = Map.of("capability", CalibrationSupport.CAPABILITY_RESOURCE, "hard", CalibrationSupport.HARD_HOLDOUT_RESOURCE,
                "hard2", CalibrationSupport.HARD2_HOLDOUT_RESOURCE);
        StringBuilder sb = new StringBuilder();
        for (String name : which.split(",")) {
            String resource = res.get(name.trim());
            if (resource == null) throw new IllegalArgumentException("not a development set: " + name);
            int n = 0, right = 0, wrong = 0, silentDir = 0, silentScope = 0;
            List<String> bad = new ArrayList<>(), quiet = new ArrayList<>(), outside = new ArrayList<>();
            for (CalibrationSupport.HoldoutRow r : CalibrationSupport.loadHoldout(resource)) {
                DependencyGraph g = CalibrationSupport.projectGraph(r.project);
                List<DependencyGraph.Node> m = GraphGrounding.mentionedNodes(r.question, g);
                DirectionScope.Reading reading = DirectionScope.read(r.question, m);
                String exp = null;
                for (String e : r.expected) if (DirectionScope.FAMILY.contains(e)) exp = e;
                if (exp == null) {
                    if (!reading.silent()) outside.add(r.expected + " | " + r.question + " | " + reading);
                    continue;
                }
                n++;
                boolean dOk = reading.direction == DirectionScope.Direction.UNKNOWN || reading.direction == DirectionScope.directionOf(exp);
                boolean sOk = reading.scope == DirectionScope.Scope.UNKNOWN || reading.scope == DirectionScope.scopeOf(exp);
                if (reading.direction == DirectionScope.Direction.UNKNOWN) silentDir++;
                if (reading.scope == DirectionScope.Scope.UNKNOWN) silentScope++;
                if (dOk && sOk) right++; else { wrong++; bad.add(exp + " | " + r.question + " | " + reading + " | mentions " + m.size()); }
                if (reading.direction == DirectionScope.Direction.UNKNOWN) quiet.add(exp + " | " + r.question + " | " + reading + " | mentions " + m.size());
            }
            sb.append(String.format(Locale.ROOT, "## %s: %d sentences expect one of the four; reading consistent %d, contradicts %d; direction silent %d, scope silent %d%n",
                    name, n, right, wrong, silentDir, silentScope));
            sb.append("### contradicts\n");
            for (String b : bad) sb.append("- ").append(b).append('\n');
            sb.append("### direction silent\n");
            for (String q : quiet) sb.append("- ").append(q).append('\n');
            sb.append("### other intents with a non-silent reading (moved only if the router or planner picks one of the four)\n");
            for (String o : outside) sb.append("- ").append(o).append('\n');
            sb.append('\n');
        }
        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("direction-scope-diagnose.md"), sb.toString());
        System.out.println(sb);
    }

    @Test
    void replay() throws Exception {
        String which = System.getProperty("qa.direction.replay", "");
        assumeTrue(!which.isBlank(), "set -Dqa.direction.replay=<per-question csv>[,…]");
        StringBuilder out = new StringBuilder();
        for (String file : which.split(",")) out.append(replayOne(Path.of(file.trim())));
        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("direction-scope-replay.md"), out.toString());
        System.out.println(out);
    }

    private static final class Tally {
        int n, confident, routerWrongOld, routerWrongNew, deferred, acceptedOld, acceptedNew, acceptedWrongOld, acceptedWrongNew,
                needsJudge, plannerWrongOld, plannerWrongNew, finalWrongOld, finalWrongNew;
    }

    private static String replayOne(Path csv) throws Exception {
        List<Map<String, String>> rows = readCsv(csv);
        Map<String, Tally> tallies = new LinkedHashMap<>();
        List<String> changed = new ArrayList<>();
        for (Map<String, String> r : rows) {
            Set<String> expected = new LinkedHashSet<>(Arrays.asList(r.get("expected").split("\\|")));
            boolean routable = false;
            for (String e : expected) if (CalibrationSupport.intentNames().contains(e)) routable = true;
            String question = r.get("question");
            DependencyGraph g = CalibrationSupport.projectGraph(r.get("project"));
            List<DependencyGraph.Node> m = GraphGrounding.mentionedNodes(question, g);
            DirectionScope.Reading reading = DirectionScope.read(question, m);
            String cap = field(r.getOrDefault("note", ""), "cap");
            Tally all = tallies.computeIfAbsent("all", k -> new Tally());
            Tally byCap = cap == null ? null : tallies.computeIfAbsent(cap, k -> new Tally());

            boolean confident = "true".equals(r.get("router_confident"));
            String oldRouter = r.get("router_intent");
            String newRouter = DirectionScope.orient(oldRouter, reading);
            boolean oldOk, newOk;
            int[] d = new int[14];
            d[0] = 1;
            if (confident) {
                d[1] = 1;
                oldOk = routable && expected.contains(oldRouter);
                newOk = routable && expected.contains(newRouter);
                d[2] = oldOk ? 0 : 1;
                d[3] = newOk ? 0 : 1;
                if (!oldRouter.equals(newRouter)) changed.add("router " + oldRouter + " -> " + newRouter + (newOk ? " ✓" : " ✗") + " | " + question + " | " + reading);
            } else {
                d[4] = 1;
                // The rewording.
                String oldOutcome = r.getOrDefault("rewrite_outcome", "");
                boolean oldAccepted = oldOutcome.startsWith("accepted");
                String route = r.getOrDefault("rewrite_route", "");
                String rewrite = r.getOrDefault("rewrite", "");
                String model = r.getOrDefault("model_intent", "");
                boolean newAccepted = false, judgeMissing = false;
                String rrNew = null;
                if (!route.isBlank() && !route.contains(" unsure") && !route.contains("edit-like")
                        && QuestionRefiner.sameLanguage(question, rewrite)) {
                    String rrOld = route.split(" ")[0];
                    rrNew = DirectionScope.orient(rrOld, DirectionScope.read(rewrite, m));
                    if (rrNew.equals(model) && !DirectionScope.contradicts(rrNew, reading)) {
                        String judge = r.getOrDefault("judge", "");
                        if (judge.equals("same")) newAccepted = true;
                        else if (judge.isBlank()) judgeMissing = true;
                    }
                }
                boolean oldAccWrong = oldAccepted && oldOutcome.equals("accepted-wrong");
                boolean newAccWrong = newAccepted && !(routable && expected.contains(rrNew));
                d[5] = oldAccepted ? 1 : 0;
                d[6] = newAccepted ? 1 : 0;
                d[7] = oldAccWrong ? 1 : 0;
                d[8] = newAccWrong ? 1 : 0;
                d[9] = judgeMissing ? 1 : 0;
                if (oldAccepted != newAccepted || judgeMissing)
                    changed.add("rewrite " + (oldAccepted ? oldOutcome : "rejected") + " -> " + (newAccepted ? (newAccWrong ? "accepted-wrong" : "accepted-correct") : judgeMissing ? "needs the judge" : "rejected")
                            + " | " + question + " => " + rewrite + " | " + reading);
                // The planner.
                String oldPlan = r.getOrDefault("planner_intents", "");
                String oldPlanOutcome = r.getOrDefault("planner_outcome", "");
                boolean planOldOk = oldPlanOutcome.startsWith("correct");
                boolean planNewOk = planOldOk;
                // A run made with the reading already on recorded the planner's own plan as well: turn that one.
                String rawPlan = r.getOrDefault("planner_raw_intents", "");
                String basePlan = rawPlan.isBlank() ? oldPlan : rawPlan;
                if (!oldPlan.isBlank()) {
                    Set<String> turned = new LinkedHashSet<>();
                    for (String p : basePlan.split("\\|")) turned.add(m.isEmpty() ? p : DirectionScope.orient(p, reading));
                    planNewOk = false;
                    for (String p : turned) if (routable && expected.contains(p)) planNewOk = true;
                    if (!turned.equals(new LinkedHashSet<>(Arrays.asList(oldPlan.split("\\|")))))
                        changed.add("planner " + oldPlan + " -> " + String.join("|", turned) + (planNewOk ? " ✓" : " ✗") + " | " + question + " | " + reading);
                }
                d[10] = planOldOk ? 0 : 1;
                d[11] = planNewOk ? 0 : 1;
                oldOk = oldAccepted ? !oldAccWrong : planOldOk;
                newOk = newAccepted ? !newAccWrong : planNewOk;
            }
            d[12] = oldOk ? 0 : 1;
            d[13] = newOk ? 0 : 1;
            for (Tally t : byCap == null ? List.of(all) : List.of(all, byCap)) add(t, d);
            // 2026-12-11: the parallel set also by language (note lang=zh|en).
            String lang = field(r.getOrDefault("note", ""), "lang");
            if (lang != null) add(tallies.computeIfAbsent("lang " + lang, k -> new Tally()), d);
        }
        StringBuilder sb = new StringBuilder("## " + csv + "\n\n");
        sb.append("| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |\n");
        sb.append("|---|---|---|---|---|---|---|---|---|---|\n");
        for (Map.Entry<String, Tally> e : tallies.entrySet()) {
            Tally t = e.getValue();
            sb.append(String.format(Locale.ROOT, "| %s | %d | %d | %d → %d | %d | %d → %d | %d → %d | %d | %d → %d | %d → %d |%n", e.getKey(), t.n, t.confident,
                    t.routerWrongOld, t.routerWrongNew, t.deferred, t.acceptedOld, t.acceptedNew, t.acceptedWrongOld, t.acceptedWrongNew,
                    t.needsJudge, t.plannerWrongOld, t.plannerWrongNew, t.finalWrongOld, t.finalWrongNew));
        }
        sb.append("\nChanged rows:\n");
        for (String c : changed) sb.append("- ").append(c).append('\n');
        return sb.append('\n').toString();
    }

    private static void add(Tally t, int[] d) {
        t.n += d[0]; t.confident += d[1]; t.routerWrongOld += d[2]; t.routerWrongNew += d[3]; t.deferred += d[4];
        t.acceptedOld += d[5]; t.acceptedNew += d[6]; t.acceptedWrongOld += d[7]; t.acceptedWrongNew += d[8]; t.needsJudge += d[9];
        t.plannerWrongOld += d[10]; t.plannerWrongNew += d[11]; t.finalWrongOld += d[12]; t.finalWrongNew += d[13];
    }

    private static String field(String note, String key) {
        for (String kv : note.split(";")) if (kv.startsWith(key + "=")) return kv.substring(key.length() + 1);
        return null;
    }

    /** RFC 4180 CSV, header row first. */
    static List<Map<String, String>> readCsv(Path path) throws Exception {
        String text = Files.readString(path);
        List<List<String>> records = new ArrayList<>();
        List<String> rec = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') { cell.append('"'); i++; }
                else if (c == '"') quoted = false;
                else cell.append(c);
            } else if (c == '"') quoted = true;
            else if (c == ',') { rec.add(cell.toString()); cell.setLength(0); }
            else if (c == '\n') { rec.add(cell.toString()); cell.setLength(0); records.add(rec); rec = new ArrayList<>(); }
            else if (c != '\r') cell.append(c);
        }
        if (cell.length() > 0 || !rec.isEmpty()) { rec.add(cell.toString()); records.add(rec); }
        List<Map<String, String>> out = new ArrayList<>();
        List<String> header = records.get(0);
        for (int i = 1; i < records.size(); i++) {
            Map<String, String> row = new LinkedHashMap<>();
            for (int j = 0; j < header.size() && j < records.get(i).size(); j++) row.put(header.get(j), records.get(i).get(j));
            out.add(row);
        }
        return out;
    }
}
