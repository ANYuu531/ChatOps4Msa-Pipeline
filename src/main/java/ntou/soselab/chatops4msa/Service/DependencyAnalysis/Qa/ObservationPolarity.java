package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import edu.stanford.nlp.ling.IndexedWord;
import edu.stanford.nlp.semgraph.SemanticGraph;
import edu.stanford.nlp.semgraph.SemanticGraphEdge;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Which side of "observed / not observed" an English question asks for, read from the dependency parse (2026-12-15).
 *
 * <p>Why: "edges that saw traffic" and "edges that saw no traffic" sit next to each other for the router's
 * embeddings (bi-encoders are known not to read negation: NevIR, EACL 2024), so one check decides between the
 * observed-edges and uncovered intents. Until now that check was a regular expression: a negation word followed
 * within two words by a listed observation word. It missed "zero traffic" and "untested" (two confident wrong routes
 * of the 2026-12-15 English calibration set), and every miss would have meant one more word or pattern.
 *
 * <p>Here nothing about observing is listed. The router has already placed the question between the two intents;
 * what is left is the kind of negation, a closed class read from structure (negation cues as in the *SEM 2012 shared
 * task; constituent vs sentential negation as in Klima 1964): see {@link #structural}. The only content words kept
 * are a few for "declared" ({@code /qa/lexicon/polarity.tsv}), for "observed, not declared".
 *
 * <p>Readings: {@link Reading#UNOBSERVED} — the predicate is negated ("never saw traffic", "zero requests",
 * "untested"); {@link Reading#OBSERVED} — something is set aside and the rest affirmed ("not just declared",
 * "…, not the declared ones"); {@link Reading#UNKNOWN} — no negation, not English, or no parser: the caller keeps
 * its own rule. Only meaningful for a question the router placed in this pair.
 */
final class ObservationPolarity {

    enum Reading { UNOBSERVED, OBSERVED, UNKNOWN }

    record Result(Reading reading, String why) {
        @Override
        public String toString() {
            return reading + (why.isEmpty() ? "" : " (" + why + ")");
        }
    }

    private static final Result NONE = new Result(Reading.UNKNOWN, "");
    private static final Pattern HAN = Pattern.compile("\\p{IsHan}");
    private static final Map<String, Pattern> WORDS = load();
    private static final Map<String, Result> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Result> e) {
            return size() > 512;
        }
    };

    private ObservationPolarity() {
    }

    static Result read(String question) {
        if (question == null || question.isBlank() || HAN.matcher(question).find() || !DirectionParser.enabled()) return NONE;
        synchronized (CACHE) {
            Result r = CACHE.get(question);
            if (r != null) return r;
        }
        SemanticGraph g = DirectionParser.graph(question);
        Result r = structural(g);
        synchronized (CACHE) {
            CACHE.put(question, r);
        }
        return r;
    }

    private static final Set<String> QUANTIFIER = Set.of("no", "zero", "0", "none", "nothing", "without", "neither", "nor", "nowhere");
    private static final Set<String> ADVERB = Set.of("not", "n't", "never", "hardly", "barely", "rarely", "seldom");
    private static final Set<String> FOCUS = Set.of("just", "only", "merely", "simply", "solely", "purely");
    /** un- / non- on an adjective or participle; "uni…" (unique, unified) and "under…" are not the prefix. */
    private static final Pattern AFFIXAL = Pattern.compile("^(?!uni[^n])(?!under)(un|non-?)[a-z]{4,}$");

    /**
     * No list of observation words: the router has already placed the question between "observed" and "not
     * observed", so only the kind of negation matters, and that is read from the structure.
     * <ul>
     *   <li>predicate negation — an adverb cue on a verb, adjective or participle ("never saw", "weren't covered"),
     *       a quantifier cue on a noun ("no traffic", "zero requests", "without any hits"), a lexical cue ("lack",
     *       "failed to"), an affixal one ("untested"): the question asks for what did not happen;</li>
     *   <li>contrastive negation — an adverb cue on a noun phrase ("…, not the declared ones"), or with a focus
     *       particle ("not just declared"), or on a "declared" word: something is set aside and the rest is
     *       affirmed, so the question asks for what did happen.</li>
     * </ul>
     */
    private static Result structural(SemanticGraph g) {
        List<String> predicate = new ArrayList<>(), contrast = new ArrayList<>();
        for (IndexedWord w : g.vertexSet()) {
            String word = w.word().toLowerCase(Locale.ROOT), tag = w.tag() == null ? "" : w.tag();
            IndexedWord gov = null;
            for (SemanticGraphEdge in : g.incomingEdgeIterable(w)) { gov = in.getGovernor(); break; }
            String gw = gov == null ? "" : gov.word().toLowerCase(Locale.ROOT), gt = gov == null || gov.tag() == null ? "" : gov.tag();
            if (ADVERB.contains(word) && gov != null) {
                boolean focus = false, copula = false;
                for (SemanticGraphEdge sib : g.outgoingEdgeIterable(gov)) {
                    if (FOCUS.contains(sib.getDependent().word().toLowerCase(Locale.ROOT))) focus = true;
                    if ("cop".equals(base(sib))) copula = true;
                }
                boolean nominal = (gt.startsWith("NN") || gt.startsWith("PRP") || gt.equals("DT") || gt.equals("WP")) && !copula;
                if (AFFIXAL.matcher(gw).matches()) continue;   // "not untested": the two cancel
                if (focus || nominal || is("declared", gw)) contrast.add(word + " " + gw);
                else predicate.add(word + " " + gw);
            } else if (QUANTIFIER.contains(word) && gov != null) {
                if (is("declared", gw)) contrast.add(word + " " + gw);
                else predicate.add(word + " " + gw);
            } else if (is("cue-governor", word)) {
                predicate.add(word);
            } else if ((tag.startsWith("JJ") || tag.startsWith("VB")) && AFFIXAL.matcher(word).matches()) {
                boolean cancelled = false;
                for (SemanticGraphEdge out : g.outgoingEdgeIterable(w))
                    if (ADVERB.contains(out.getDependent().word().toLowerCase(Locale.ROOT))) cancelled = true;
                if (!cancelled && !is("declared", word.replaceFirst("^(un|non-?)", ""))) predicate.add("un- " + word);
            }
        }
        if (!predicate.isEmpty()) return new Result(Reading.UNOBSERVED, "parse: " + String.join("; ", predicate));
        if (!contrast.isEmpty()) return new Result(Reading.OBSERVED, "parse: set aside " + String.join("; ", contrast));
        return NONE;
    }

    private static boolean is(String category, String word) {
        return WORDS.get(category).matcher(word).matches();
    }

    private static String base(SemanticGraphEdge e) {
        String rel = e.getRelation().toString();
        int colon = rel.indexOf(':');
        return colon < 0 ? rel : rel.substring(0, colon);
    }

    private static Map<String, Pattern> load() {
        Map<String, List<String>> by = new HashMap<>();
        String file = "/qa/lexicon/polarity.tsv";
        try (InputStream in = ObservationPolarity.class.getResourceAsStream(file)) {
            if (in == null) throw new IllegalStateException("missing " + file);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            boolean header = true;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                if (header) { header = false; continue; }
                String[] c = line.split("\t", -1);
                if (c.length < 2) throw new IllegalStateException(file + " needs category, pattern: " + line);
                by.computeIfAbsent(c[0].trim(), k -> new ArrayList<>()).add(c[1].trim());
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + file, e);
        }
        Map<String, Pattern> out = new HashMap<>();
        for (String c : List.of("cue-governor", "declared")) {
            if (!by.containsKey(c)) throw new IllegalStateException(file + " has no '" + c + "' entries");
            out.put(c, Pattern.compile(String.join("|", by.get(c))));
        }
        return out;
    }
}
