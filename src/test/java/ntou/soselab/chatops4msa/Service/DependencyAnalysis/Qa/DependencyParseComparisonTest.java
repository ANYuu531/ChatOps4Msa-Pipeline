package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 2026-12-15: the hand-written structure rules of {@link DirectionScope} against Stanford CoreNLP's dependency parse
 * ({@link DirectionParser}). English only. All arms share the dictionaries; they differ only in the structure step:
 * rules alone, the parser alone, the parser with the rules as backup (what English questions now use).
 *
 * <pre>mvn -o -q test -Dtest='DependencyParseComparisonTest#compare' -Dqa.depparse=parallel,direction,capability,calibration,fresh,hard,hard2,hard3</pre>
 * Writes target/qa-calibration/depparse-compare.tsv (one row per English sentence that expects one of the four);
 * score with docs/experiments/2026-12-10-language/depparse/score_depparse.py.
 */
class DependencyParseComparisonTest {

    private static final Pattern HAN = Pattern.compile("\\p{IsHan}");

    private static final Map<String, String> SETS = new LinkedHashMap<>();
    static {
        SETS.put("parallel", CalibrationSupport.PARALLEL_RESOURCE);
        SETS.put("direction", CalibrationSupport.DIRECTION_RESOURCE);
        SETS.put("capability", CalibrationSupport.CAPABILITY_RESOURCE);
        SETS.put("calibration", CalibrationSupport.HOLDOUT_RESOURCE);
        SETS.put("fresh", CalibrationSupport.FRESH_HOLDOUT_RESOURCE);
        SETS.put("hard", CalibrationSupport.HARD_HOLDOUT_RESOURCE);
        SETS.put("hard2", CalibrationSupport.HARD2_HOLDOUT_RESOURCE);
        SETS.put("hard3", CalibrationSupport.HARD3_HOLDOUT_RESOURCE);
    }

    /** Prints the parse of each sentence ("x" is the service): -Dqa.depparse.show='which services does x call?|…'. */
    @Test
    void show() {
        String q = System.getProperty("qa.depparse.show", "");
        assumeTrue(!q.isBlank(), "set -Dqa.depparse.show='sentence|sentence'");
        assumeTrue(DirectionParser.enabled(), "CoreNLP models not on the classpath");
        for (String sentence : q.split("\\|")) {
            String s = sentence.toLowerCase(Locale.ROOT).replace("x", "§");
            DirectionParser.Parse p = DirectionParser.parse(new DirectionScope.Clause(s, s, ""));
            System.out.println(sentence + "\n" + p.g.toList());
        }
    }

    @Test
    void compare() throws Exception {
        String which = System.getProperty("qa.depparse", "");
        assumeTrue(!which.isBlank(), "set -Dqa.depparse=parallel,direction,capability,calibration,fresh,hard,hard2,hard3");
        long load0 = System.nanoTime();
        assumeTrue(DirectionParser.enabled(), "CoreNLP models not on the classpath");
        System.out.printf("CoreNLP load: %.1f s%n", (System.nanoTime() - load0) / 1e9);
        long parseNanos = 0;
        int parsed = 0;
        StringBuilder sb = new StringBuilder("set\texpected\trules_dir\trules_why\tparse_dir\tparse_why\tboth_dir\tboth_why\tquestion\tnote\n");
        for (String name : which.split(",")) {
            String resource = SETS.get(name.trim());
            if (resource == null) throw new IllegalArgumentException("unknown set: " + name);
            int n = 0;
            for (CalibrationSupport.HoldoutRow r : CalibrationSupport.loadHoldout(resource)) {
                if (HAN.matcher(r.question).find()) continue;
                String exp = null;
                for (String e : r.expected) if (DirectionScope.FAMILY.contains(e)) exp = e;
                if (exp == null) continue;
                DependencyGraph g = CalibrationSupport.projectGraph(r.project);
                List<DependencyGraph.Node> m = GraphGrounding.mentionedNodes(r.question, g);
                Set<String> ids = new LinkedHashSet<>();
                for (DependencyGraph.Node node : m) ids.add(node.id);
                DirectionScope.Reading rules = DirectionScope.SILENT, parse = DirectionScope.SILENT, both = DirectionScope.SILENT;
                if (ids.size() == 1) {
                    String masked = GraphGrounding.maskMentions(r.question, m);
                    rules = DirectionScope.readMasked(masked, DirectionScope.RULES);
                    long t0 = System.nanoTime();
                    parse = DirectionScope.readMasked(masked, DirectionParser.PARSER);
                    parseNanos += System.nanoTime() - t0;
                    parsed++;
                    both = DirectionScope.readMasked(masked, DirectionParser.PARSER_THEN_RULES);
                }
                sb.append(String.join("\t", name.trim(), exp, rules.direction.name(), rules.why, parse.direction.name(), parse.why,
                        both.direction.name(), both.why, r.question, r.note)).append('\n');
                n++;
            }
            System.out.println(name + ": " + n + " English sentences");
        }
        System.out.printf("parse + read: %d questions, %.1f ms each%n", parsed, parseNanos / 1e6 / Math.max(1, parsed));
        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Path out = CalibrationSupport.OUT_DIR.resolve("depparse-compare.tsv");
        Files.writeString(out, sb.toString());
        System.out.println("wrote " + out);
    }
}
