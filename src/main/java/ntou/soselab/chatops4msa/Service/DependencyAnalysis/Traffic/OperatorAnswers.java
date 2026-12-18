package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The operator's answers, written down once, for a series of runs nobody sits through.
 *
 * A repeated experiment asks the operator the same questions every run. With an experiment
 * directory configured ({@code DEPENDENCY_EXPERIMENT_DIR}, off by default), the file
 * {@code operator-answers.properties} in it stands for the operator: a value the tool asks
 * for is taken from the file when the file has that key, and is "there is no such value"
 * when it does not, which is what a blank in the form means. The tool still asks, and the
 * channel still shows what was asked and what was answered; only the typing is gone, and
 * with it the difference between one run's operator and the next.
 *
 * The file holds a password, so it lives on the machine that runs the bot and is never
 * committed (the directory is in .gitignore).
 */
public final class OperatorAnswers {

    public static final String DIR_ENV = "DEPENDENCY_EXPERIMENT_DIR";
    static final String FILE_NAME = "operator-answers.properties";
    static final String STATUS_NAME = "status.txt";

    private OperatorAnswers() {
    }

    /** The configured directory, or null when the option is off. */
    public static Path dirOrNull() {
        String dir = System.getenv(DIR_ENV);
        return dir == null || dir.isBlank() ? null : Path.of(dir.trim());
    }

    /** null when there is no answers file: the form is opened as usual. */
    public static Map<String, String> loadOrNull(Path dir) {
        if (dir == null) return null;
        Path file = dir.resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) return null;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (Exception e) {
            System.out.println("[WARNING] operator answers not read: " + e.getMessage());
            return null;
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (String key : p.stringPropertyNames()) out.put(key.trim(), p.getProperty(key).trim());
        return out;
    }

    /**
     * What the form would have carried had the operator typed it: every pending key, with
     * the file's value or a blank.
     */
    public static Map<String, String> answer(List<AskItem> pending, Map<String, String> file) {
        Map<String, String> typed = new LinkedHashMap<>();
        // ${time} in a value is the moment of answering: an operator asked for "a unique
        // transaction id" types a new one each run, and a fixed one would be a duplicate.
        String now = String.valueOf(System.currentTimeMillis());
        for (AskItem ask : pending) typed.put(ask.key, file.getOrDefault(ask.key, "").replace("${time}", now));
        return typed;
    }

    /** The last lines of the status file the experiment driver on the host keeps. */
    public static String status(Path dir, int lines) {
        if (dir == null) return "";
        Path file = dir.resolve(STATUS_NAME);
        if (!Files.isRegularFile(file)) return "";
        try {
            List<String> all = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            return String.join("\n", all.subList(Math.max(0, all.size() - lines), all.size()));
        } catch (Exception e) {
            return "";
        }
    }
}
