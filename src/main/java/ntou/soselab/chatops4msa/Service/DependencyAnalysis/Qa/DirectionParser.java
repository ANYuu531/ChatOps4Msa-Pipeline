package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import edu.stanford.nlp.ling.IndexedWord;
import edu.stanford.nlp.pipeline.CoreDocument;
import edu.stanford.nlp.pipeline.StanfordCoreNLP;
import edu.stanford.nlp.semgraph.SemanticGraph;
import edu.stanford.nlp.semgraph.SemanticGraphCoreAnnotations;
import edu.stanford.nlp.semgraph.SemanticGraphEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The structure step of {@link DirectionScope} for English questions, read off Stanford CoreNLP's dependency parse
 * (English UD model, enhanced++ relations) instead of the hand-written rules (2026-12-15).
 *
 * <p>Why: the rules placed the service by word order and had to be taught each construction ("what services is X
 * called by?", "X is a client of which services?"). The parser marks subject, object, passive subject and agent on
 * its own: on the 2026-12-10 parallel set it read those 8 sentences right untouched, and over 568 English sentences
 * of eight sets it read none wrong. It does not know which verbs are calls, nor role nouns, terms or chat phrasings:
 * those still come from the dictionaries ({@link DirectionLexicon}), shared with the rules.
 *
 * <p>The parser leads; where it finds nothing in a clause (chat fragments without a "?", where "calls" reads as a
 * noun) the hand-written rules answer, and where both read the clause but differ, the clause is left unread
 * ({@link #PARSER_THEN_RULES}). Chinese and mixed questions keep the rules.
 * The service is shown to the parser as "X"; it sees each clause with its own "?" and with pronouns kept
 * ({@link DirectionScope.Clause#plain}).
 *
 * <p>Only two model files are needed (POS tagger and English UD parser, ~27 MB); the build unpacks them from the
 * CoreNLP models jar. Without them, or with {@code -Dqa.direction.parser=rules}, English questions keep the rules.
 */
final class DirectionParser {

    private static final Logger log = LoggerFactory.getLogger(DirectionParser.class);

    private static final String SELF = "§";
    /** What the parser sees in place of the service. */
    private static final String PLACEHOLDER = "X";
    static final String POS_MODEL = "edu/stanford/nlp/models/pos-tagger/english-left3words-distsim.tagger";
    static final String DEP_MODEL = "edu/stanford/nlp/models/parser/nndep/english_UD.gz";

    private static final Pattern VERB = Pattern.compile(DirectionLexicon.alternation("verb"));
    private static final Pattern OBJECT_NOUN = Pattern.compile(DirectionLexicon.alternation("object-noun"));
    private static final Pattern TERMINUS = Pattern.compile(DirectionLexicon.alternation("terminus"));
    private static final Pattern ROLE_CALLER = Pattern.compile(DirectionLexicon.alternation("role-caller"));
    private static final Pattern ROLE_CALLEE = Pattern.compile(DirectionLexicon.alternation("role-callee") + "|" + DirectionLexicon.alternation("dependency-noun"));
    /** A word that only modifies the noun it hangs from: "the X service" — the service is the noun. */
    private static final Set<String> NOUN_PART = Set.of("compound", "flat", "appos", "amod", "nummod");
    private static final Set<String> TOWARD = Set.of("to", "on", "upon", "into", "onto", "at", "with");
    private static final Set<String> FROM = Set.of("by", "from");

    private static volatile StanfordCoreNLP nlp;
    private static volatile boolean unavailable;
    private static final int CACHE = 512;
    /** Parses by clause text; a reading asks for the same clause twice (role, verbs). */
    private static final Map<String, Parse> PARSES = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Parse> e) {
            return size() > CACHE;
        }
    };

    private DirectionParser() {
    }

    /** True when the parser should read English questions: not switched off, and its models load. */
    static boolean enabled() {
        if (unavailable || "rules".equalsIgnoreCase(System.getProperty("qa.direction.parser", "corenlp"))) return false;
        return nlp() != null;
    }

    /** Loads the models now rather than on the first English question (about 1.5 s). */
    static void warmUp() {
        enabled();
    }

    private static StanfordCoreNLP nlp() {
        if (nlp != null || unavailable) return nlp;
        synchronized (DirectionParser.class) {
            if (nlp != null || unavailable) return nlp;
            ClassLoader cl = DirectionParser.class.getClassLoader();
            if (cl.getResource(POS_MODEL) == null || cl.getResource(DEP_MODEL) == null) {
                unavailable = true;
                log.warn("CoreNLP models not on the classpath ({} , {}): English direction reading falls back to the rules", POS_MODEL, DEP_MODEL);
                return null;
            }
            try {
                Properties p = new Properties();
                p.setProperty("annotators", "tokenize,ssplit,pos,lemma,depparse");
                p.setProperty("ssplit.isOneSentence", "true");
                p.setProperty("pos.model", POS_MODEL);
                p.setProperty("depparse.model", DEP_MODEL);
                long t0 = System.nanoTime();
                nlp = new StanfordCoreNLP(p);
                log.info("CoreNLP English parser loaded in {} ms", (System.nanoTime() - t0) / 1_000_000);
            } catch (RuntimeException e) {
                unavailable = true;
                log.warn("CoreNLP failed to load: English direction reading falls back to the rules", e);
            }
            return nlp;
        }
    }

    /** The enhanced++ dependency graph of one English sentence as written (no service placeholder); needs {@link #enabled()}. */
    static SemanticGraph graph(String sentence) {
        CoreDocument doc = new CoreDocument(sentence);
        synchronized (DirectionParser.class) {
            nlp().annotate(doc);
        }
        return doc.sentences().isEmpty() ? new SemanticGraph()
                : doc.sentences().get(0).coreMap().get(SemanticGraphCoreAnnotations.EnhancedPlusPlusDependenciesAnnotation.class);
    }

    /** One clause, parsed, with the tokens each dictionary pattern covers. */
    static final class Parse {
        final SemanticGraph g;
        final List<IndexedWord> self = new ArrayList<>();
        /** "it" after the service: the service again ("reading X's code — which services does it call?") or not
         * ("expand what X depends on and list it all"); {@link #service} decides. */
        final List<IndexedWord> pronoun = new ArrayList<>();
        final Set<IndexedWord> verb = new HashSet<>(), objectNoun = new HashSet<>(), terminus = new HashSet<>(),
                caller = new HashSet<>(), callee = new HashSet<>();

        Parse(String clause) {
            String text = clause.replace(SELF, PLACEHOLDER);
            CoreDocument doc = new CoreDocument(text);
            synchronized (DirectionParser.class) {
                nlp.annotate(doc);
            }
            g = doc.sentences().isEmpty() ? new SemanticGraph()
                    : doc.sentences().get(0).coreMap().get(SemanticGraphCoreAnnotations.EnhancedPlusPlusDependenciesAnnotation.class);
            for (IndexedWord w : g.vertexSet()) if (PLACEHOLDER.equals(w.word())) self.add(w);
            int first = self.stream().mapToInt(IndexedWord::index).min().orElse(Integer.MAX_VALUE);
            for (IndexedWord w : g.vertexSet()) if ("it".equalsIgnoreCase(w.word()) && w.index() > first) pronoun.add(w);
            cover(text, VERB, verb);
            cover(text, OBJECT_NOUN, objectNoun);
            cover(text, TERMINUS, terminus);
            cover(text, ROLE_CALLER, caller);
            cover(text, ROLE_CALLEE, callee);
        }

        private void cover(String text, Pattern p, Set<IndexedWord> into) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                if (m.end() == m.start()) continue;
                for (IndexedWord w : g.vertexSet())
                    if (w.beginPosition() < m.end() && m.start() < w.endPosition()) into.add(w);
            }
        }

        /** The noun phrases these words head: climb out of "the X service". */
        List<IndexedWord> heads(List<IndexedWord> words) {
            List<IndexedWord> out = new ArrayList<>();
            for (IndexedWord x : words) {
                IndexedWord h = x;
                for (int guard = 0; guard < 4; guard++) {
                    IndexedWord up = null;
                    for (SemanticGraphEdge e : g.incomingEdgeIterable(h))
                        if (NOUN_PART.contains(base(e))) up = e.getGovernor();
                    if (up == null) break;
                    h = up;
                }
                out.add(h);
            }
            return out;
        }

        /** The preposition of an obl / nmod edge: the enhanced subtype, else the case child. */
        String prep(SemanticGraphEdge e) {
            String rel = e.getRelation().toString();
            int colon = rel.indexOf(':');
            if (colon >= 0) return rel.substring(colon + 1);
            for (SemanticGraphEdge c : g.outgoingEdgeIterable(e.getDependent()))
                if ("case".equals(base(c))) return c.getDependent().word().toLowerCase(Locale.ROOT);
            return "";
        }
    }

    private static String base(SemanticGraphEdge e) {
        String rel = e.getRelation().toString();
        int colon = rel.indexOf(':');
        return colon < 0 ? rel : rel.substring(0, colon);
    }

    /** The clause as the parser sees it: pronouns kept, with its own sentence-ending mark ("?" makes "does X call" a verb). */
    static Parse parse(DirectionScope.Clause c) {
        String mark = c.end().trim();
        String text = c.plain().strip() + (mark.matches("[?？]") ? "?" : mark.matches("[.。!！]") ? "." : "");
        synchronized (PARSES) {
            Parse p = PARSES.get(text);
            if (p != null) return p;
        }
        Parse p = new Parse(text);
        synchronized (PARSES) {
            PARSES.put(text, p);
        }
        return p;
    }

    /**
     * The words that stand for the service in a clause: the service as written; when it plays no part there (only a
     * possessive, "reading X's code — which services does it call?"), the "it" after it. A clause where the service
     * already has a part keeps its "it" a pronoun ("as it needs to be migrated").
     */
    private static List<IndexedWord> service(Parse p, List<String> why) {
        List<IndexedWord> named = p.heads(p.self);
        if (p.pronoun.isEmpty() || role(p, named, new HashSet<>(), new ArrayList<>()) || verbs(p, named, new HashSet<>(), new ArrayList<>()))
            return named;
        List<IndexedWord> both = new ArrayList<>(named);
        both.addAll(p.heads(p.pronoun));
        return both;
    }

    private static boolean role(Parse p, List<IndexedWord> heads, Set<DirectionScope.Direction> out, List<String> why) {
        boolean found = false;
        for (IndexedWord h : heads)
            for (SemanticGraphEdge e : p.g.incomingEdgeIterable(h)) {
                if (!"nsubj".equals(e.getRelation().toString())) continue;
                // "X is a client of …" (the role noun is the predicate); "X acts as a client" (obl:as, xcomp).
                List<IndexedWord> predicates = new ArrayList<>(List.of(e.getGovernor()));
                for (SemanticGraphEdge k : p.g.outgoingEdgeIterable(e.getGovernor()))
                    if ("xcomp".equals(base(k)) || ("obl".equals(base(k)) && "as".equals(p.prep(k)))) predicates.add(k.getDependent());
                for (IndexedWord pred : predicates) {
                    if (p.caller.contains(pred)) { out.add(DirectionScope.Direction.DOWN); why.add("parse: service is the caller role"); found = true; }
                    else if (p.callee.contains(pred)) { out.add(DirectionScope.Direction.UP); why.add("parse: service is the callee role"); found = true; }
                }
            }
        return found;
    }

    private static boolean verbs(Parse p, List<IndexedWord> heads, Set<DirectionScope.Direction> out, List<String> why) {
        int before = why.size();
        for (IndexedWord h : heads)
            for (SemanticGraphEdge e : p.g.incomingEdgeIterable(h)) {
                IndexedWord gov = e.getGovernor();
                String rel = e.getRelation().toString(), b = base(e);
                if (p.verb.contains(gov)) {
                    if ("nsubj:pass".equals(rel)) up(out, why, "passive subject");
                    else if ("nsubj".equals(b) && strandedBy(p, gov)) up(out, why, "passive subject (stranded by)");
                    else if ("nsubj".equals(b)) down(out, why, "subject");
                    else if ("obj".equals(b) || "iobj".equals(b)) up(out, why, "object");
                    else if ("obl".equals(b)) {
                        String prep = p.prep(e);
                        if ("agent".equals(prep) || FROM.contains(prep)) down(out, why, "agent (" + prep + ")");
                        else if (TOWARD.contains(prep)) up(out, why, "obl " + prep);
                    }
                } else if (p.objectNoun.contains(gov) && "nmod".equals(b)) {
                    // "calls to X", "requests from X"
                    String prep = p.prep(e);
                    if (TOWARD.contains(prep)) up(out, why, "nmod " + prep);
                    else if (FROM.contains(prep)) down(out, why, "nmod " + prep);
                } else if (p.terminus.contains(gov) && "obl".equals(b)) {
                    up(out, why, "chain ends at the service");
                }
            }
        return why.size() > before;
    }

    /** The structure step read off the dependency parse alone. */
    static final DirectionScope.Structure PARSER = new DirectionScope.Structure() {
        @Override
        public boolean role(DirectionScope.Clause c, Set<DirectionScope.Direction> out, List<String> why) {
            Parse p = parse(c);
            return DirectionParser.role(p, service(p, why), out, why);
        }

        @Override
        public void verbs(DirectionScope.Clause c, Set<DirectionScope.Direction> out, List<String> why) {
            Parse p = parse(c);
            DirectionParser.verbs(p, service(p, why), out, why);
        }
    };

    /**
     * "what is X depended on by": a past participle with a bare "by" after it is passive, though the parser makes
     * X its active subject (found by the unit paraphrases, 2026-12-15).
     */
    private static boolean strandedBy(Parse p, IndexedWord verb) {
        // VBD too: "depended", "called" are both forms, and the tagger picks VBD when it misses the passive.
        if (!"VBN".equals(verb.tag()) && !"VBD".equals(verb.tag())) return false;
        for (SemanticGraphEdge k : p.g.outgoingEdgeIterable(verb)) {
            IndexedWord d = k.getDependent();
            if ("by".equalsIgnoreCase(d.word()) && d.index() > verb.index() && !p.g.outgoingEdgeIterable(d).iterator().hasNext()) return true;
        }
        return false;
    }

    private static void up(Set<DirectionScope.Direction> out, List<String> why, String w) {
        out.add(DirectionScope.Direction.UP);
        why.add("parse: " + w);
    }

    private static void down(Set<DirectionScope.Direction> out, List<String> why, String w) {
        out.add(DirectionScope.Direction.DOWN);
        why.add("parse: " + w);
    }

    /**
     * The parser first; the hand-written rules where the parse found nothing in the clause. Where both read the
     * clause and differ, both sides are kept, so the reading is silent rather than trusting either: the parser can
     * misparse ("what is X depended on by" made X an active subject before the stranded-by check), the rules can
     * misread a pronoun ("as it needs to be migrated"). The router or the planner then decides.
     */
    static final DirectionScope.Structure PARSER_THEN_RULES = new DirectionScope.Structure() {
        @Override
        public boolean role(DirectionScope.Clause c, Set<DirectionScope.Direction> out, List<String> why) {
            Set<DirectionScope.Direction> parsed = new LinkedHashSet<>(), ruled = new LinkedHashSet<>();
            List<String> parsedWhy = new ArrayList<>(), ruledWhy = new ArrayList<>();
            boolean p = PARSER.role(c, parsed, parsedWhy), r = DirectionScope.RULES.role(c, ruled, ruledWhy);
            if (!p && !r) return false;
            merge(p ? parsed : Set.of(), parsedWhy, r ? ruled : Set.of(), ruledWhy, out, why);
            return true;
        }

        @Override
        public void verbs(DirectionScope.Clause c, Set<DirectionScope.Direction> out, List<String> why) {
            Set<DirectionScope.Direction> parsed = new LinkedHashSet<>(), ruled = new LinkedHashSet<>();
            List<String> parsedWhy = new ArrayList<>(), ruledWhy = new ArrayList<>();
            PARSER.verbs(c, parsed, parsedWhy);
            DirectionScope.RULES.verbs(c, ruled, ruledWhy);
            merge(parsed, parsedWhy, ruled, ruledWhy, out, why);
        }

        private void merge(Set<DirectionScope.Direction> parsed, List<String> parsedWhy, Set<DirectionScope.Direction> ruled,
                           List<String> ruledWhy, Set<DirectionScope.Direction> out, List<String> why) {
            if (parsed.isEmpty()) { out.addAll(ruled); why.addAll(ruledWhy); return; }
            out.addAll(parsed);
            why.addAll(parsedWhy);
            if (!ruled.isEmpty() && !ruled.equals(parsed)) {
                out.addAll(ruled);
                why.addAll(ruledWhy);
                why.add("parse and rules differ");
            }
        }
    };
}
