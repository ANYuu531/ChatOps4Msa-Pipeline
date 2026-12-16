package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.HoldoutRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline: how {@link ObservationPolarity} (negation scope from the parse) and the router's regular expression read
 * every English question of the question sets. Writes target/qa-calibration/polarity-readings.tsv; scored by
 * docs/experiments/2026-12-15-english-only/polarity/score_polarity.py against machine B's per-question files.
 * Run with -Dqa.polarity=true.
 */
@EnabledIfSystemProperty(named = "qa.polarity", matches = "true")
public class ObservationPolarityReplayTest {

    @Test
    void readings() throws Exception {
        Map<String, String> sets = new LinkedHashMap<>();
        sets.put("0914", CalibrationSupport.HOLDOUT_RESOURCE);
        sets.put("fresh", CalibrationSupport.FRESH_HOLDOUT_RESOURCE);
        sets.put("hard", CalibrationSupport.HARD_HOLDOUT_RESOURCE);
        sets.put("hard2", CalibrationSupport.HARD2_HOLDOUT_RESOURCE);
        sets.put("hard3", CalibrationSupport.HARD3_HOLDOUT_RESOURCE);
        sets.put("capability", CalibrationSupport.CAPABILITY_RESOURCE);
        sets.put("direction", CalibrationSupport.DIRECTION_RESOURCE);
        sets.put("parallel", CalibrationSupport.PARALLEL_RESOURCE);
        sets.put("calib-en", CalibrationSupport.CALIB_EN_RESOURCE);
        sets.put("en-dev", CalibrationSupport.EN_DEV_RESOURCE);
        String extra = System.getProperty("qa.polarity.sets", "");
        List<String> out = new ArrayList<>();
        out.add("set\tproject\texpected\tregex\tparse\tquestion");
        List<String> acts = new ArrayList<>();
        acts.add("set\texpected\tact\tquestion");
        for (Map.Entry<String, String> s : sets.entrySet()) {
            if (!extra.isBlank() && !List.of(extra.split(",")).contains(s.getKey())) continue;
            for (HoldoutRow r : CalibrationSupport.loadHoldout(s.getValue())) {
                if (!r.lang().equals("en")) continue;
                boolean excludes = SemanticRouter.EXCLUDES_DECLARED.matcher(r.question).find();
                boolean negated = SemanticRouter.NEGATED_OBSERVATION.matcher(r.question).find();
                String regex = excludes ? "OBSERVED" : negated ? "UNOBSERVED" : "UNKNOWN";
                out.add(String.join("\t", s.getKey(), r.project, String.join("|", r.expected), regex,
                        ObservationPolarity.read(r.question).toString(), r.question));
                // The reading the system uses: a guessed verb that is a node name is not one (2026-12-16).
                String act = SpeechAct.read(r.question).toString();
                if (SpeechAct.isCommand(r.question) && !SpeechAct.isCommand(r.question,
                        GraphGrounding.mentionedNodes(r.question, CalibrationSupport.projectGraph(r.project))))
                    act = "OTHER (opens with a node name; was " + act + ")";
                acts.add(String.join("\t", s.getKey(), String.join("|", r.expected), act, r.question));
            }
        }
        Path dir = Path.of("target/qa-calibration");
        Files.createDirectories(dir);
        Files.write(dir.resolve("polarity-readings.tsv"), out, StandardCharsets.UTF_8);
        Files.write(dir.resolve("speech-act-readings.tsv"), acts, StandardCharsets.UTF_8);
        System.out.println("polarity readings: " + (out.size() - 1) + " English questions");
    }
}
