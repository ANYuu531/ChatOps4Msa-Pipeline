package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How often the same-meaning judge ({@code prompts/question_same.txt}) agrees with a person.
 *
 * The judge is the gate that decides whether a rewording is still the user's question, and
 * until 2026-11-30 nothing had measured the judge itself: its 83 answers in the refiner's
 * fifth run were only ever compared with whether the <em>route</em> came out right. The
 * sheet {@code docs/experiments/2026-11-12-question-refiner/judge-audit.tsv} lists those 83
 * pairs with the judge's answer; a person fills the {@code human} column (same / different,
 * same question as the judge's: would B's answer answer A?). This test then reports the
 * agreement and the two kinds of disagreement. It skips while the column is empty.
 */
public class JudgeAuditTest {

    static final Path SHEET = Path.of("docs/experiments/2026-11-12-question-refiner/judge-audit.tsv");

    @Test
    void theJudgeAgainstAPerson() throws Exception {
        List<String[]> rows = new ArrayList<>();
        String[] header = null;
        for (String line : Files.readAllLines(SHEET)) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] c = line.split("\t", -1);
            if (header == null) {
                header = c;
                continue;
            }
            rows.add(c);
        }
        assertTrue(header != null && rows.size() >= 80, "the audit sheet shrank");
        int judgeCol = indexOf(header, "judge"), humanCol = indexOf(header, "human");
        long labelled = rows.stream().filter(r -> r.length > humanCol && !r[humanCol].isBlank()).count();
        Assumptions.assumeTrue(labelled > 0, "the human column is empty: label judge-audit.tsv first");

        int agree = 0, judgeSaidSameHumanNot = 0, judgeSaidDifferentHumanSame = 0;
        StringBuilder detail = new StringBuilder();
        for (String[] r : rows) {
            if (r.length <= humanCol || r[humanCol].isBlank()) continue;
            boolean judgeSame = "same".equals(r[judgeCol].trim().toLowerCase(Locale.ROOT));
            String h = r[humanCol].trim().toLowerCase(Locale.ROOT);
            assertTrue(h.equals("same") || h.equals("different"), "human column must be same or different: " + h);
            boolean humanSame = h.equals("same");
            if (judgeSame == humanSame) agree++;
            else {
                if (judgeSame) judgeSaidSameHumanNot++;
                else judgeSaidDifferentHumanSame++;
                detail.append("  - ").append(judgeSame ? "judge: same, person: different" : "judge: different, person: same")
                        .append(" | A: ").append(r[indexOf(header, "question")]).append(" | B: ").append(r[indexOf(header, "rewrite")]).append('\n');
            }
        }
        System.out.printf(Locale.ROOT, "judge audit: %d labelled, agreement %d (%.1f%%); judge said same but person said different %d (a drift let through); "
                        + "judge said different but person said same %d (a good rewording blocked)%n%s",
                labelled, agree, 100.0 * agree / labelled, judgeSaidSameHumanNot, judgeSaidDifferentHumanSame, detail);
        assertEquals(labelled, agree + judgeSaidSameHumanNot + judgeSaidDifferentHumanSame);
    }

    private static int indexOf(String[] header, String name) {
        for (int i = 0; i < header.length; i++) if (header[i].trim().equals(name)) return i;
        throw new IllegalStateException("no column " + name);
    }
}
