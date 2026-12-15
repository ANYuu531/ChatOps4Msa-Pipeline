package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The words {@link DirectionScope} reads, kept out of the code in three dictionaries (2026-12-11):
 * <ul>
 *   <li>{@code grammar.tsv} — relation verbs, passive markers, negation, copulas: what the sentence
 *       structure is read with;</li>
 *   <li>{@code terms.tsv} — software-engineering terms with a source (caller/callee, fan-in, afferent,
 *       consumer/provider, transitive dependency, blast radius…);</li>
 *   <li>{@code colloquial.tsv} — how people say it in chat (掛了, 一路, in turn, don't count…), each with the
 *       sentence set it was first seen in.</li>
 * </ul>
 * Each row is {@code category, lang, pattern, source}; the pattern is a regex fragment matched on the
 * lower-cased question, {@code §} standing for the service. A category's patterns are joined in file
 * order (grammar, then terms, then colloquial), which matters only where a match's position is used.
 */
final class DirectionLexicon {

    static final String[] FILES = {"/qa/lexicon/grammar.tsv", "/qa/lexicon/terms.tsv", "/qa/lexicon/colloquial.tsv"};

    /** One dictionary row. */
    record Entry(String file, String category, String lang, String pattern, String source) {
    }

    private static final List<Entry> ENTRIES = load();
    private static final Map<String, List<String>> BY_CATEGORY = index(ENTRIES);

    private DirectionLexicon() {
    }

    static List<Entry> entries() {
        return Collections.unmodifiableList(ENTRIES);
    }

    /** The category's patterns as one alternation (no outer group); fails if the category is empty. */
    static String alternation(String category) {
        List<String> ps = BY_CATEGORY.get(category);
        if (ps == null || ps.isEmpty()) throw new IllegalStateException("direction lexicon has no '" + category + "' entries");
        return String.join("|", ps);
    }

    /** Like {@link #alternation} but empty when the category has no entries. */
    static String alternationOrEmpty(String category) {
        List<String> ps = BY_CATEGORY.get(category);
        return ps == null ? "" : String.join("|", ps);
    }

    private static List<Entry> load() {
        List<Entry> out = new ArrayList<>();
        for (String file : FILES) {
            try (InputStream in = DirectionLexicon.class.getResourceAsStream(file)) {
                if (in == null) throw new IllegalStateException("missing " + file);
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                boolean header = true;
                int no = 0;
                while ((line = r.readLine()) != null) {
                    no++;
                    if (line.isBlank() || line.startsWith("#")) continue;
                    if (header) { header = false; continue; }
                    String[] c = line.split("\t", -1);
                    if (c.length < 3 || c[2].isEmpty()) throw new IllegalStateException(file + ":" + no + " needs category, lang, pattern");
                    String pattern = c[2];
                    try {
                        Pattern.compile(pattern);
                    } catch (RuntimeException e) {
                        throw new IllegalStateException(file + ":" + no + " is not a regex: " + pattern, e);
                    }
                    out.add(new Entry(file, c[0].trim(), c[1].trim(), pattern, c.length > 3 ? c[3].trim() : ""));
                }
            } catch (IOException e) {
                throw new IllegalStateException("cannot read " + file, e);
            }
        }
        return out;
    }

    private static Map<String, List<String>> index(List<Entry> entries) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (Entry e : entries) m.computeIfAbsent(e.category(), k -> new ArrayList<>()).add(e.pattern());
        return m;
    }
}
