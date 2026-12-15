package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The three dictionaries {@link DirectionScope} reads (src/main/resources/qa/lexicon). */
public class DirectionLexiconTest {

    private static final Set<String> CATEGORIES = Set.of("verb", "passive-aux", "not-only", "negation", "negation-end", "double-negation",
            "toward", "copula-zh", "copula-en", "other-subject", "object-noun", "terminus", "up", "down", "both", "role-caller", "role-callee",
            "dependency-noun", "impact", "startup", "one-hop", "transitive");

    @Test
    void everyRowHasAKnownCategoryALanguageAndASource() {
        List<String> bad = new ArrayList<>();
        for (DirectionLexicon.Entry e : DirectionLexicon.entries()) {
            if (!CATEGORIES.contains(e.category())) bad.add("unknown category: " + e);
            if (!Set.of("zh", "en").contains(e.lang())) bad.add("lang must be zh or en: " + e);
            if (e.source().isBlank()) bad.add("no source: " + e);
            if (!e.pattern().equals(e.pattern().toLowerCase(java.util.Locale.ROOT)) && !e.pattern().matches(".*\\\\[a-zA-Z].*"))
                bad.add("questions are lower-cased, the pattern is not: " + e);
        }
        for (String c : CATEGORIES) if (DirectionLexicon.alternationOrEmpty(c).isEmpty()) bad.add("empty category: " + c);
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void termsHaveACitationNotJustAnOrigin() {
        // terms.tsv is the software-engineering dictionary: a row added after 00ecc97 must name where the term comes from.
        List<String> bad = new ArrayList<>();
        for (DirectionLexicon.Entry e : DirectionLexicon.entries())
            if (e.file().endsWith("terms.tsv") && !e.source().startsWith("≤00ecc97") && e.source().contains("平行集")) bad.add(e.toString());
        assertTrue(bad.isEmpty(), "a term needs a citation, not only the sentence set it was seen in:\n" + String.join("\n", bad));
    }
}
