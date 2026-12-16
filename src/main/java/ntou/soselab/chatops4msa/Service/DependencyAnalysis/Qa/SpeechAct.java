package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import edu.stanford.nlp.ling.IndexedWord;
import edu.stanford.nlp.semgraph.SemanticGraph;
import edu.stanford.nlp.semgraph.SemanticGraphEdge;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;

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
 * Whether an English message asks the system to do something it cannot do (2026-12-15).
 *
 * <p>Why: "restart everything that calls frontend", "write a NetworkPolicy so only A can reach B" name real services
 * and real relations, so the router and the planner both answered them as queries (17 of the 20 such requests of the
 * 2026-12-09 test set). What differs is not the topic but the speech act: a directive to act, not a request for
 * information (Searle 1975: direct and indirect directives).
 *
 * <p>Read in two steps from the dependency parse:
 * <ol>
 *   <li>The form: an imperative (root verb in base form, no subject, no auxiliary), or an indirect request ("can /
 *       could / would you …"). A message with an interrogative clause ("…: which services call it?") is a question
 *       whatever precedes it. Sentence-initial verbs the tagger reads as nouns ("scale X to 3 replicas") are caught by
 *       parsing the message again behind "please".</li>
 *   <li>What is requested: verbs of handing over information form a small closed class (tell, show, list, find, draw…;
 *       Levin 1993's communication, perception, give/get and image-creation classes) and those are queries. Verbs of
 *       acting on the world are open-ended (restart, scale, write, block, patch…) and are not listed: a directive whose
 *       verb is outside the closed class is a command — unless its object is the graph itself ("crop the graph",
 *       "add an edge"), which the system can draw and edit.</li>
 * </ol>
 * The words are in {@code /qa/lexicon/speech-act.tsv}. A command is not answered from the graph; a plan that edits
 * the graph still goes through ({@link QuestionRouting}).
 */
final class SpeechAct {

    enum Kind {
        /** A directive to do something other than hand over information or draw / edit the graph. */
        COMMAND,
        /** A directive to hand over information ("show me…", "can you list…"). */
        ASK,
        /** A question, a statement, a fragment. */
        OTHER,
        /** Not English, or no parser. */
        UNKNOWN
    }

    record Result(Kind kind, String verb, String why) {
        /** The verb was not tagged a verb in the message as written: found behind "please", or by its position. */
        boolean guessedVerb() {
            return why.contains("behind please") || why.contains("bare word");
        }

        @Override
        public String toString() {
            return kind + (verb.isEmpty() ? "" : " " + verb) + (why.isEmpty() ? "" : " (" + why + ")");
        }
    }

    private static final Result NONE = new Result(Kind.UNKNOWN, "", "");
    private static final Pattern HAN = Pattern.compile("\\p{IsHan}");
    private static final Set<String> MODAL = Set.of("can", "could", "would", "will", "ca", "wo");
    private static final Set<String> POLITE = Set.of("please", "pls", "plz", "kindly");
    /** wh-words that open a free relative ("restart whatever depends on X"), not a question. */
    private static final Set<String> FREE_RELATIVE = Set.of("whatever", "whichever", "whoever");
    private static final Map<String, Pattern> WORDS = load();
    private static final Map<String, Result> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Result> e) {
            return size() > 512;
        }
    };

    private SpeechAct() {
    }

    static boolean isCommand(String question) {
        return read(question).kind() == Kind.COMMAND;
    }

    /**
     * {@link #isCommand(String)}, with the graph's say on the first word (2026-12-16). "balancereader direct
     * dependencies" came out as a command: behind "please" the parser read the service name as a verb. When the verb
     * was only guessed (the tagger did not see one in the message as written) and the message opens with the name of
     * a node of the graph, that word is a name, not a verb.
     */
    static boolean isCommand(String question, List<DependencyGraph.Node> mentioned) {
        Result r = read(question);
        if (r.kind() != Kind.COMMAND) return false;
        return !(r.guessedVerb() && opensWithNode(question, mentioned));
    }

    private static boolean opensWithNode(String question, List<DependencyGraph.Node> mentioned) {
        if (mentioned == null || mentioned.isEmpty()) return false;
        int first = 0;
        while (first < question.length() && !Character.isLetterOrDigit(question.charAt(first))) first++;
        for (GraphGrounding.Span s : GraphGrounding.spans(question, mentioned)) if (s.start <= first) return true;
        return false;
    }

    /**
     * Whether an edit the planner drew from a command is one (2026-12-16). "Deploy ts-order-service to the staging
     * namespace" and "add a readiness probe to shipping" came back as edits: the planner's nearest thing to a command.
     * A command that edits the graph without saying "edge" or "line" states the edit in full:
     * <ul>
     *   <li>an edge: both ends given ("add orders -> ordersdb", "connect payment to stripe"), each a node of the
     *       graph or a bare name in the message. "the staging namespace", "a readiness probe" carry an article — a
     *       description of something, not the name of a component;</li>
     *   <li>a node: a bare name that is not on the graph yet ("add redis"); adding a node that is there is no edit.</li>
     * </ul>
     * "add a line to postgres" names the graph's own part and is not read as a command at all.
     */
    static boolean namesEnds(GraphQuery edit, String question, DependencyGraph graph) {
        if (!DirectionParser.enabled() || HAN.matcher(question).find()) return true;
        SemanticGraph g = DirectionParser.graph(question.strip());
        if ("add-node".equals(edit.op)) {
            String name = edit.args.isEmpty() ? "" : edit.args.get(0);
            return !name.isBlank() && (graph == null || GraphQuery.resolveNode(name, graph) == null) && bareName(g, name);
        }
        for (String arg : edit.args) {
            if (arg == null || arg.isBlank()) return false;
            if (graph != null && GraphQuery.resolveNode(arg, graph) != null) continue;
            if (!bareName(g, arg)) return false;
        }
        return !edit.args.isEmpty();
    }

    /** The argument stands in the message, and its last word (the head of the phrase) has no determiner. */
    private static boolean bareName(SemanticGraph g, String arg) {
        String[] want = arg.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        String last = want.length == 0 ? "" : want[want.length - 1];
        if (last.isEmpty()) return false;
        for (IndexedWord w : g.vertexListSorted()) {
            if (!w.word().toLowerCase(Locale.ROOT).equals(last)) continue;
            for (SemanticGraphEdge e : g.outgoingEdgeIterable(w)) {
                String rel = e.getRelation().toString();
                if (rel.startsWith("det") || rel.startsWith("nmod:poss") || rel.equals("nummod")) return false;
            }
            return true;
        }
        return false;
    }

    static Result read(String question) {
        if (question == null || question.isBlank() || HAN.matcher(question).find() || !DirectionParser.enabled()) return NONE;
        synchronized (CACHE) {
            Result r = CACHE.get(question);
            if (r != null) return r;
        }
        Result r = classify(question.strip());
        synchronized (CACHE) {
            CACHE.put(question, r);
        }
        return r;
    }

    private static Result classify(String text) {
        SemanticGraph g = DirectionParser.graph(text);
        if (g.getRoots().isEmpty()) return new Result(Kind.OTHER, "", "no parse");
        if (interrogative(g)) return new Result(Kind.OTHER, "", "has a question clause");
        IndexedWord root = g.getFirstRoot();
        String form = directive(g, root);
        if (form == null && !text.endsWith("?") && !hasPolite(g) && !startsWithTerm(text)) {
            // "scale X to 3 replicas": the tagger takes a sentence-initial verb for a noun; behind "please" it does not.
            SemanticGraph again = DirectionParser.graph("please " + Character.toLowerCase(text.charAt(0)) + text.substring(1));
            if (!again.getRoots().isEmpty()) {
                IndexedWord r2 = again.getFirstRoot();
                if (r2.index() == 2 && directive(again, r2) != null) { g = again; root = r2; form = "imperative (behind please)"; }
            }
        }
        if (form == null && bareVerb(g, root)) form = "imperative (bare word + noun phrase)";
        if (form == null) return new Result(Kind.OTHER, "", "not a directive");
        String verb = lemma(root);
        if (is("present", verb)) return new Result(Kind.ASK, verb, form);
        String artifact = artifact(g, root);
        if (artifact != null) return new Result(Kind.ASK, verb, form + ", on the " + artifact);
        return new Result(Kind.COMMAND, verb, form);
    }

    /** "imperative" / "can you", or null when the root is not a directive. */
    private static String directive(SemanticGraph g, IndexedWord root) {
        String tag = root.tag() == null ? "" : root.tag();
        if (!tag.startsWith("VB")) return null;
        boolean subject = false, you = false, modal = false, otherAux = false;
        for (SemanticGraphEdge e : g.outgoingEdgeIterable(root)) {
            String rel = e.getRelation().toString(), w = e.getDependent().word().toLowerCase(Locale.ROOT);
            if (rel.startsWith("nsubj")) { subject = true; you |= w.equals("you"); }
            else if (rel.startsWith("aux") || rel.equals("cop")) { if (MODAL.contains(w)) modal = true; else otherAux = true; }
        }
        if (you && modal) return "can you";
        if ((tag.equals("VB") || tag.equals("VBP")) && !subject && !modal && !otherAux) return "imperative";
        return null;
    }

    /**
     * "reboot every pod that talks to the cache": a verb the tagger does not know is tagged a noun even behind
     * "please". A singular noun that opens the message and governs a determined noun phrase right after it ("reboot
     * [every pod]", "drain [the nodes]") can only be a verb: a noun needs a preposition there ("callers of the
     * gateway"), and in "everything the gateway calls" the noun phrase belongs to the relative clause, not to the
     * first word.
     */
    private static boolean bareVerb(SemanticGraph g, IndexedWord root) {
        List<IndexedWord> words = g.vertexListSorted();
        int first = 0;
        while (first < words.size() && POLITE.contains(words.get(first).word().toLowerCase(Locale.ROOT))) first++;
        if (first + 1 >= words.size() || !words.get(first).equals(root) || !"NN".equals(root.tag())) return false;
        IndexedWord next = words.get(first + 1);
        String nt = next.tag() == null ? "" : next.tag();
        if (!(nt.equals("DT") || nt.equals("PDT") || nt.equals("PRP$") || nt.equals("CD"))) return false;
        for (SemanticGraphEdge e : g.outgoingEdgeIterable(root)) {
            String rel = e.getRelation().toString();
            if (!(rel.equals("dep") || rel.equals("obj"))) continue;
            for (SemanticGraphEdge d : g.outgoingEdgeIterable(e.getDependent()))
                if (d.getDependent().equals(next)) return true;
        }
        return false;
    }

    /**
     * A wh-word that asks. Not one: "that"; "whatever"; and a wh-word right after the noun it modifies ("everything
     * which calls X"). The parser's own relative-clause marking is not used: it reads "…for the run, which declared
     * edges never saw a request" as a relative clause.
     */
    private static boolean interrogative(SemanticGraph g) {
        List<IndexedWord> words = g.vertexListSorted();
        for (int i = 0; i < words.size(); i++) {
            IndexedWord w = words.get(i);
            String word = w.word().toLowerCase(Locale.ROOT);
            if (w.tag() == null || !w.tag().startsWith("W") || word.equals("that") || FREE_RELATIVE.contains(word)) continue;
            String before = i == 0 || words.get(i - 1).index() != w.index() - 1 ? "" : words.get(i - 1).tag();
            boolean afterNoun = before != null && (before.startsWith("NN") || before.startsWith("PRP") || before.equals("DT"));
            if (!afterNoun) return true;
        }
        return false;
    }

    /** "blast radius of X…", "fan-out of X": a software-engineering term of the direction dictionary opens the message, so its first word is not a verb. */
    private static boolean startsWithTerm(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (DirectionLexicon.Entry e : DirectionLexicon.entries())
            if (e.file().endsWith("terms.tsv") && "en".equals(e.lang()) && Pattern.compile("^(?:" + e.pattern() + ")").matcher(lower).find()) return true;
        return false;
    }

    private static boolean hasPolite(SemanticGraph g) {
        for (IndexedWord w : g.vertexSet()) if (POLITE.contains(w.word().toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    /** The graph noun among what the verb acts on (object, oblique, and their modifiers one level down), or null. */
    private static String artifact(SemanticGraph g, IndexedWord root) {
        for (SemanticGraphEdge e : g.outgoingEdgeIterable(root)) {
            String rel = e.getRelation().toString();
            if (!(rel.startsWith("obj") || rel.startsWith("obl") || rel.startsWith("iobj") || rel.startsWith("xcomp"))) continue;
            IndexedWord d = e.getDependent();
            if (is("artifact", d.word().toLowerCase(Locale.ROOT))) return d.word().toLowerCase(Locale.ROOT);
            for (SemanticGraphEdge k : g.outgoingEdgeIterable(d)) {
                String kr = k.getRelation().toString();
                if ((kr.startsWith("nmod") || kr.startsWith("compound") || kr.startsWith("obl"))
                        && is("artifact", k.getDependent().word().toLowerCase(Locale.ROOT))) return k.getDependent().word().toLowerCase(Locale.ROOT);
            }
        }
        return null;
    }

    private static String lemma(IndexedWord w) {
        return (w.lemma() == null ? w.word() : w.lemma()).toLowerCase(Locale.ROOT);
    }

    private static boolean is(String category, String word) {
        return WORDS.get(category).matcher(word).matches();
    }

    private static Map<String, Pattern> load() {
        Map<String, List<String>> by = new HashMap<>();
        String file = "/qa/lexicon/speech-act.tsv";
        try (InputStream in = SpeechAct.class.getResourceAsStream(file)) {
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
        for (String c : List.of("present", "artifact")) {
            if (!by.containsKey(c)) throw new IllegalStateException(file + " has no '" + c + "' entries");
            out.put(c, Pattern.compile(String.join("|", by.get(c))));
        }
        return out;
    }
}
