package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.HoldoutRow;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps the router hold-out set honest, offline: a hold-out sentence that is also an
 * example measures memory, not generalisation. The first calibration set lost 5 of its
 * 33 sentences that way (they were later added as examples), so this is checked by code
 * rather than by care.
 *
 * Duplicates are looked for in two forms — as typed, and as the router sees them after
 * node masking ("frontend 依賴誰" is the example "X 依賴誰") — and both exactly (after
 * normalising case, whitespace and punctuation) and nearly (character-bigram Jaccard).
 */
public class RouterHoldoutDatasetTest {

    /** Above this bigram overlap two sentences are "almost the same". */
    private static final double NEAR_DUPLICATE = 0.8;

    @Test
    void holdoutIsWellFormedAndBalanced() throws Exception {
        List<HoldoutRow> rows = CalibrationSupport.loadHoldout();
        assertTrue(rows.size() >= 90, "about 100 sentences expected, got " + rows.size());

        // "subgraph" is allowed whether or not the intent exists yet.
        Set<String> allowed = new HashSet<>(CalibrationSupport.intentNames());
        allowed.add(CalibrationSupport.NONE);
        allowed.add("subgraph");

        Map<String, Integer> perIntent = new LinkedHashMap<>();
        int zh = 0;
        for (HoldoutRow r : rows) {
            assertTrue(CalibrationSupport.PROJECT_NODES.containsKey(r.project), "unknown project: " + r.project);
            assertTrue(!r.expected.isEmpty(), "no expected intent: " + r.question);
            for (String e : r.expected) {
                assertTrue(allowed.contains(e), "unknown intent '" + e + "' in: " + r.question);
                perIntent.merge(e, 1, Integer::sum);
            }
            if (r.lang().equals("zh")) zh++;
        }
        for (String intent : CalibrationSupport.intentNames()) {
            assertTrue(perIntent.getOrDefault(intent, 0) >= 5, "fewer than 5 sentences for " + intent + ": " + perIntent);
        }
        assertTrue(perIntent.getOrDefault(CalibrationSupport.NONE, 0) >= 8, "too few no-intent sentences: " + perIntent);
        assertTrue(perIntent.getOrDefault("subgraph", 0) >= 8, "too few subgraph sentences: " + perIntent);
        int en = rows.size() - zh;
        assertTrue(Math.abs(zh - en) <= rows.size() / 10, "languages unbalanced: zh " + zh + ", en " + en);
        System.out.println("hold-out: " + rows.size() + " sentences, zh " + zh + " / en " + en + ", per intent " + perIntent);
    }

    @Test
    void nodeIntentsNameEnoughNodesToBeRoutable() throws Exception {
        // A node intent without its node is never confident: such a row would only ever
        // test the planner fallback, silently shrinking the routable sample.
        for (HoldoutRow r : CalibrationSupport.loadHoldout()) {
            if (r.expected.size() != 1) continue;
            SemanticRouter.Intent intent = SemanticRouter.byName(r.expected.iterator().next());
            if (intent == null) continue;
            int named = GraphGrounding.mentionedNodes(r.question, CalibrationSupport.projectGraph(r.project)).size();
            if (intent.arity == 1) assertTrue(named >= 1, "names no node: " + r.question);
            if (intent.arity == 2) assertTrue(named >= 2, "path needs two nodes: " + r.question);
        }
    }

    @Test
    void noHoldoutSentenceRepeatsAnExampleOrAnEarlierCalibrationSentence() throws Exception {
        List<String> examples = new ArrayList<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) examples.addAll(i.examples);

        DependencyGraph boa = CalibrationSupport.projectGraph("bank-of-anthos");
        List<String> earlier = new ArrayList<>();
        for (String q : earlierCalibrationSentences()) {
            earlier.add(q);
            earlier.add(GraphGrounding.maskMentions(q, GraphGrounding.mentionedNodes(q, boa)));
        }

        List<String> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (HoldoutRow r : CalibrationSupport.loadHoldout()) {
            DependencyGraph g = CalibrationSupport.projectGraph(r.project);
            String masked = GraphGrounding.maskMentions(r.question, GraphGrounding.mentionedNodes(r.question, g));
            if (!seen.add(CalibrationSupport.normalize(r.question))) problems.add("repeated within the hold-out: " + r.question);
            for (String form : List.of(r.question, masked)) {
                for (String e : examples) check(problems, form, e, "example");
                for (String e : earlier) check(problems, form, e, "earlier calibration sentence");
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /**
     * The set written on 2026-12-07 to be hard on purpose (typos in service names, chat style, mixed languages).
     * A misspelled name is the point, so this does not require the sentence to name a node; it checks the file
     * is well formed, repeats nothing seen before, and that each row's category exists. 90 rows: 13 graph
     * intents x 3 x 2 projects + 6 "none" per project.
     */
    @Test
    void theHardHoldoutIsWellFormedAndRepeatsNothing() throws Exception {
        checkHardSet(CalibrationSupport.HARD_HOLDOUT_RESOURCE,
                List.of(CalibrationSupport.HOLDOUT_RESOURCE, CalibrationSupport.FRESH_HOLDOUT_RESOURCE));
    }

    /**
     * The second hard batch (2026-12-08), written by another agent under the same brief after the
     * router was fixed on the first batch's four confident-wrong routes; must also not repeat the first.
     */
    @Test
    void theSecondHardHoldoutIsWellFormedAndRepeatsNothing() throws Exception {
        checkHardSet(CalibrationSupport.HARD2_HOLDOUT_RESOURCE,
                List.of(CalibrationSupport.HOLDOUT_RESOURCE, CalibrationSupport.FRESH_HOLDOUT_RESOURCE, CalibrationSupport.HARD_HOLDOUT_RESOURCE));
    }

    /** The third hard batch (2026-12-08, evening), written blind after the negation rule was narrowed on the second. */
    @Test
    void theThirdHardHoldoutIsWellFormedAndRepeatsNothing() throws Exception {
        checkHardSet(CalibrationSupport.HARD3_HOLDOUT_RESOURCE,
                List.of(CalibrationSupport.HOLDOUT_RESOURCE, CalibrationSupport.FRESH_HOLDOUT_RESOURCE,
                        CalibrationSupport.HARD_HOLDOUT_RESOURCE, CalibrationSupport.HARD2_HOLDOUT_RESOURCE));
    }

    /**
     * The capability tests (2026-12-08): every row names a known project and intent, carries its capability and test
     * type, every INV group shares one expected intent and every DIR group has distinct ones, and no sentence nearly
     * repeats a router example or an earlier hold-out sentence (the generator already drops such group instances).
     */
    @Test
    void theCapabilityTestsAreWellFormed() throws Exception {
        checkTemplateSet(CalibrationSupport.CAPABILITY_RESOURCE);
    }

    /** The fresh direction / scope tests (2026-12-08): the same checks as the capability tests. */
    @Test
    void theFreshDirectionTestsAreWellFormed() throws Exception {
        checkTemplateSet(CalibrationSupport.DIRECTION_RESOURCE);
    }

    private static void checkTemplateSet(String resource) throws Exception {
        List<String> known = new ArrayList<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) known.addAll(i.examples);
        known.addAll(SemanticRouter.EDIT_EXAMPLES);
        known.addAll(SemanticRouter.OFF_TOPIC_EXAMPLES);
        List<HoldoutRow> rows = CalibrationSupport.loadHoldout(resource);
        assertTrue(rows.size() >= 400, "rows: " + rows.size());
        List<String> problems = new ArrayList<>();
        Map<String, Set<String>> groups = new TreeMap<>();
        Map<String, Integer> groupSize = new TreeMap<>();
        Map<String, String> groupTest = new TreeMap<>();
        for (HoldoutRow r : rows) {
            if (!CalibrationSupport.PROJECT_NODES.containsKey(r.project)) problems.add("unknown project " + r.project + ": " + r.question);
            assertEquals(1, r.expected.size(), r.question);
            String expected = r.expected.iterator().next();
            if (!CalibrationSupport.NONE.equals(expected) && SemanticRouter.byName(expected) == null) problems.add("unknown intent " + expected + ": " + r.question);
            if (r.note == null || !r.note.startsWith("cap=") || !r.note.contains(";test=")) { problems.add("no capability note: " + r.question); continue; }
            String test = r.note.replaceAll(".*;test=([A-Z]+);.*", "$1");
            String group = r.note.replaceAll(".*;group=([^;]+);.*", "$1");
            if (!"MFT".equals(test)) {
                groups.computeIfAbsent(group, g -> new HashSet<>()).add(expected);
                groupSize.merge(group, 1, Integer::sum);
                groupTest.put(group, test);
            }
            DependencyGraph g = CalibrationSupport.projectGraph(r.project);
            String masked = GraphGrounding.maskMentions(r.question, GraphGrounding.mentionedNodes(r.question, g));
            for (String e : known) check(problems, masked, e, "example");
        }
        for (Map.Entry<String, Set<String>> e : groups.entrySet()) {
            int size = groupSize.get(e.getKey());
            if (size < 2) problems.add("group of one: " + e.getKey());
            if ("INV".equals(groupTest.get(e.getKey())) && e.getValue().size() != 1) problems.add("INV group with different intents: " + e.getKey());
            if ("DIR".equals(groupTest.get(e.getKey())) && e.getValue().size() != size) problems.add("DIR group with a repeated intent: " + e.getKey());
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    private static void checkHardSet(String resource, List<String> earlierResources) throws Exception {
        List<String> known = new ArrayList<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) known.addAll(i.examples);
        known.addAll(SemanticRouter.EDIT_EXAMPLES);
        known.addAll(SemanticRouter.OFF_TOPIC_EXAMPLES);
        known.addAll(earlierCalibrationSentences());
        List<HoldoutRow> old = new ArrayList<>();
        for (String r : earlierResources) old.addAll(CalibrationSupport.loadHoldout(r));
        List<HoldoutRow> hard = CalibrationSupport.loadHoldout(resource);
        assertEquals(90, hard.size());
        List<String> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<String, Integer> perIntent = new TreeMap<>();
        for (HoldoutRow r : hard) {
            if (!CalibrationSupport.PROJECT_NODES.containsKey(r.project)) problems.add("unknown project " + r.project + ": " + r.question);
            if (!seen.add(CalibrationSupport.normalize(r.question))) problems.add("repeated: " + r.question);
            for (String e : known) check(problems, r.question, e, "example or calibration sentence");
            for (HoldoutRow o : old) check(problems, r.question, o.question, "earlier hold-out sentence");
            assertEquals(1, r.expected.size(), r.question);
            String expected = r.expected.iterator().next();
            perIntent.merge(expected, 1, Integer::sum);
            if (!CalibrationSupport.NONE.equals(expected) && SemanticRouter.byName(expected) == null) problems.add("unknown intent " + expected + ": " + r.question);
        }
        for (Map.Entry<String, Integer> e : perIntent.entrySet()) {
            int want = CalibrationSupport.NONE.equals(e.getKey()) ? 12 : 6;
            if (e.getValue() != want) problems.add(e.getKey() + ": " + e.getValue() + " rows, expected " + want);
        }
        if (perIntent.size() != 14) problems.add("expected 13 graph intents + none, found " + perIntent.keySet());
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /** The set written on 2026-11-29 by an agent that saw neither the examples nor the earlier hold-out. */
    @Test
    void theFreshHoldoutIsRoutableAndRepeatsNothing() throws Exception {
        List<String> known = new ArrayList<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) known.addAll(i.examples);
        known.addAll(earlierCalibrationSentences());
        List<HoldoutRow> old = CalibrationSupport.loadHoldout(CalibrationSupport.HOLDOUT_RESOURCE);
        List<HoldoutRow> fresh = CalibrationSupport.loadHoldout(CalibrationSupport.FRESH_HOLDOUT_RESOURCE);
        assertEquals(60, fresh.size());
        List<String> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (HoldoutRow r : fresh) {
            DependencyGraph g = CalibrationSupport.projectGraph(r.project);
            List<DependencyGraph.Node> named = GraphGrounding.mentionedNodes(r.question, g);
            String masked = GraphGrounding.maskMentions(r.question, named);
            if (!seen.add(CalibrationSupport.normalize(r.question))) problems.add("repeated: " + r.question);
            for (String form : List.of(r.question, masked)) {
                for (String e : known) check(problems, form, e, "example or calibration sentence");
                for (HoldoutRow o : old) {
                    check(problems, form, o.question, "2026-09-14 hold-out sentence");
                    check(problems, form, GraphGrounding.maskMentions(o.question, GraphGrounding.mentionedNodes(o.question, CalibrationSupport.projectGraph(o.project))), "2026-09-14 hold-out sentence");
                }
            }
            assertEquals(1, r.expected.size(), r.question);
            String expected = r.expected.iterator().next();
            if (CalibrationSupport.NONE.equals(expected)) continue;
            SemanticRouter.Intent intent = SemanticRouter.byName(expected);
            if (intent == null) problems.add("unknown intent " + expected + ": " + r.question);
            else if (intent.arity == 1 && named.isEmpty()) problems.add("names no node: " + r.question);
            else if (intent.arity == 2 && named.size() < 2) problems.add("path needs two nodes: " + r.question);
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /**
     * The English calibration set (2026-12-15), written blind like the 2026-11-29 set. English only, every node
     * intent names its node(s), and nothing repeats a router example or a sentence of any earlier set, as typed or
     * masked. Rows that collided were dropped unedited (the file's header lists them), so per-intent counts are
     * minimums, not exact.
     */
    @Test
    void theEnglishCalibrationSetIsEnglishRoutableAndRepeatsNothing() throws Exception {
        checkEnglishSet(CalibrationSupport.CALIB_EN_RESOURCE, List.of(), 120, 6, 12);
    }

    /** The two halves of the 2026-12-15 blind English set: the same checks, and neither repeats the other or the calibration set. */
    @Test
    void theEnglishDevelopmentAndTestHalvesAreEnglishRoutableAndRepeatNothing() throws Exception {
        checkEnglishSet(CalibrationSupport.EN_DEV_RESOURCE, List.of(CalibrationSupport.CALIB_EN_RESOURCE), 75, 3, 12);
        checkEnglishSet(CalibrationSupport.EN_TEST_RESOURCE, List.of(CalibrationSupport.CALIB_EN_RESOURCE, CalibrationSupport.EN_DEV_RESOURCE), 200, 6, 30);
    }

    private static void checkEnglishSet(String resource, List<String> alsoEarlier, int atLeast, int perIntentAtLeast, int noneAtLeast) throws Exception {
        List<String> known = new ArrayList<>();
        for (SemanticRouter.Intent i : SemanticRouter.INTENTS) known.addAll(i.examples);
        known.addAll(SemanticRouter.EDIT_EXAMPLES);
        known.addAll(SemanticRouter.OFF_TOPIC_EXAMPLES);
        known.addAll(earlierCalibrationSentences());
        List<String> old = new ArrayList<>();
        List<String> earlier = new ArrayList<>(List.of(CalibrationSupport.HOLDOUT_RESOURCE, CalibrationSupport.FRESH_HOLDOUT_RESOURCE,
                CalibrationSupport.HARD_HOLDOUT_RESOURCE, CalibrationSupport.HARD2_HOLDOUT_RESOURCE,
                CalibrationSupport.HARD3_HOLDOUT_RESOURCE, CalibrationSupport.CAPABILITY_RESOURCE,
                CalibrationSupport.DIRECTION_RESOURCE, CalibrationSupport.PARALLEL_RESOURCE));
        earlier.addAll(alsoEarlier);
        for (String res : earlier) {
            for (HoldoutRow o : CalibrationSupport.loadHoldout(res)) {
                old.add(o.question);
                old.add(GraphGrounding.maskMentions(o.question, GraphGrounding.mentionedNodes(o.question, CalibrationSupport.projectGraph(o.project))));
            }
        }
        List<HoldoutRow> rows = CalibrationSupport.loadHoldout(resource);
        assertTrue(rows.size() >= atLeast, resource + ": at least " + atLeast + " sentences expected, got " + rows.size());
        List<String> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<String, Integer> perIntent = new TreeMap<>();
        for (HoldoutRow r : rows) {
            if (!CalibrationSupport.PROJECT_NODES.containsKey(r.project)) { problems.add("unknown project " + r.project + ": " + r.question); continue; }
            if (!r.lang().equals("en")) problems.add("not English: " + r.question);
            DependencyGraph g = CalibrationSupport.projectGraph(r.project);
            List<DependencyGraph.Node> named = GraphGrounding.mentionedNodes(r.question, g);
            String masked = GraphGrounding.maskMentions(r.question, named);
            if (!seen.add(CalibrationSupport.normalize(r.question))) problems.add("repeated: " + r.question);
            for (String form : List.of(r.question, masked)) {
                for (String e : known) check(problems, form, e, "example or calibration sentence");
                for (String o : old) check(problems, form, o, "earlier hold-out sentence");
            }
            assertEquals(1, r.expected.size(), r.question);
            String expected = r.expected.iterator().next();
            perIntent.merge(expected, 1, Integer::sum);
            if (CalibrationSupport.NONE.equals(expected)) continue;
            SemanticRouter.Intent intent = SemanticRouter.byName(expected);
            if (intent == null) problems.add("unknown intent " + expected + ": " + r.question);
            else if (intent.arity == 1 && named.isEmpty()) problems.add("names no node: " + r.question);
            else if (intent.arity == 2 && named.size() < 2) problems.add("path needs two nodes: " + r.question);
        }
        for (String intent : List.of("dependencies-of", "dependents-of", "impact-of", "startup-needs", "path", "deploy-order",
                "db-users", "externals", "async", "observed-edges", "uncovered", "mentioned-only", "undeployed")) {
            if (perIntent.getOrDefault(intent, 0) < perIntentAtLeast) problems.add("fewer than " + perIntentAtLeast + " sentences for " + intent + ": " + perIntent);
        }
        if (perIntent.getOrDefault(CalibrationSupport.NONE, 0) < noneAtLeast) problems.add("fewer than " + noneAtLeast + " none sentences: " + perIntent);
        assertTrue(problems.isEmpty(), resource + "\n" + String.join("\n", problems));
        System.out.println(resource + ": " + rows.size() + " sentences, per intent " + perIntent);
    }

    @Test
    void nearDuplicateMeasureBehaves() {
        assertEquals(1.0, bigramJaccard("X 依賴誰？", "x依賴誰"), 1e-9);
        assertTrue(bigramJaccard("哪些邊沒跑到？", "覆蓋率算出來幾趴？") < 0.1);
    }

    private static void check(List<String> problems, String form, String other, String what) {
        if (CalibrationSupport.normalize(form).equals(CalibrationSupport.normalize(other))) {
            problems.add("same as " + what + " \"" + other + "\": " + form);
        } else if (bigramJaccard(form, other) >= NEAR_DUPLICATE) {
            problems.add("nearly the same as " + what + " \"" + other + "\": " + form);
        }
    }

    static double bigramJaccard(String a, String b) {
        Set<String> x = bigrams(CalibrationSupport.normalize(a));
        Set<String> y = bigrams(CalibrationSupport.normalize(b));
        if (x.isEmpty() && y.isEmpty()) return 1.0;
        Set<String> inter = new HashSet<>(x);
        inter.retainAll(y);
        Set<String> union = new HashSet<>(x);
        union.addAll(y);
        return (double) inter.size() / union.size();
    }

    private static Set<String> bigrams(String s) {
        Set<String> out = new HashSet<>();
        int[] cps = s.codePoints().toArray();
        if (cps.length == 1) out.add(s);
        for (int i = 0; i + 1 < cps.length; i++) out.add(new String(cps, i, 2));
        return out;
    }

    /** The 33 phrasings of the first calibration, read from that test so the two cannot diverge. */
    @SuppressWarnings("unchecked")
    private static Set<String> earlierCalibrationSentences() throws Exception {
        Field f = SemanticRouterCalibrationTest.class.getDeclaredField("HOLDOUT");
        f.setAccessible(true);
        return ((Map<String, String>) f.get(null)).keySet();
    }
}
