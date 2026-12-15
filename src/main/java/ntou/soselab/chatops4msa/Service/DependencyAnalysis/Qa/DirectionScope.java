package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the direction and the scope of a question about one service, from the words rather
 * than from the embedding.
 *
 * Four intents differ only in these two things: {@code dependencies-of} (the service calls
 * others, one hop), {@code dependents-of} (others call it, one hop), {@code startup-needs}
 * (it calls others, the whole chain) and {@code impact-of} (others call it, the whole chain).
 * A bi-encoder embedding barely sees word order, passive voice or "directly" — the 2026-12-08
 * capability tests had the router confidently wrong on "X 被哪些服務直接依賴", "who is X
 * calling", "直接依賴 X 的服務" and the rewording step turn "直接間接依賴 X…一路往上" into a
 * one-hop question. Those are not new phrasings to add one by one; they are two grammatical
 * facts the vector does not carry. So the question is read for them:
 * <ul>
 *   <li><b>direction</b> — where the service stands relative to the verb (before an active
 *       verb: it is the caller; after it, or before 被 / "is … by": it is the callee), plus
 *       words that name a side (上游, callers, downstream, deps) and words of failure (掛了,
 *       blast radius: the callers) or of start-up (啟動前, before it can boot: the callees);</li>
 *   <li><b>scope</b> — one hop (直接, 一跳, directly, first-level) or the whole chain (間接,
 *       一路, 整條鏈, transitively, all the way); "直接間接" and "direct and indirect" are the
 *       whole chain.</li>
 * </ul>
 * A cue inside a clause that is negated ("不是誰呼叫 X", "不用展開整條鏈", "skip the indirect
 * chain", "not who calls X") does not count for its side; a negated scope counts for the other
 * scope. When the cues disagree, or the question names no service or more than one, the reading
 * is {@link Direction#UNKNOWN} / {@link Scope#UNKNOWN} and nothing is overridden.
 *
 * <p>The words come from three dictionaries ({@link DirectionLexicon}: sentence structure, software-engineering
 * terms with a source, chat phrasings); the code keeps only the structure rules — where the service stands, the
 * copula with a role noun ("X 是…的客戶端" makes X the caller), a stranded "by", another subject before the verb,
 * and the longest term winning over the shorter one inside it (2026-12-11).
 *
 * <p>Who is subject, object or agent: for an English question the dependency parse decides ({@link DirectionParser},
 * Stanford CoreNLP), the hand-written structure rules ({@link #RULES}) only where the parse finds nothing; Chinese and
 * mixed questions use the rules (2026-12-15).
 *
 * <p>The reading only ever moves an intent <em>within</em> these four ({@link #orient}): the
 * embedding still decides that the question is about one service's neighbours, and how sure
 * the router is. It is applied in three places: the router's decision, a gate on the
 * rewording (a rewording that reads a different direction or scope from the question is
 * dropped), and the planner's plan.
 */
public final class DirectionScope {

    public enum Direction { DOWN, UP, UNKNOWN }

    public enum Scope { ONE_HOP, TRANSITIVE, UNKNOWN }

    /** What the question says about the two axes, and the cues that said it (for the log). */
    public static final class Reading {
        public final Direction direction;
        public final Scope scope;
        public final String why;

        Reading(Direction direction, Scope scope, String why) {
            this.direction = direction;
            this.scope = scope;
            this.why = why;
        }

        public boolean silent() {
            return direction == Direction.UNKNOWN && scope == Scope.UNKNOWN;
        }

        @Override
        public String toString() {
            return direction + "/" + scope + (why.isEmpty() ? "" : " (" + why + ")");
        }
    }

    static final Reading SILENT = new Reading(Direction.UNKNOWN, Scope.UNKNOWN, "");

    /** The four intents that differ only in direction and scope. */
    public static final Set<String> FAMILY = Set.of("dependencies-of", "dependents-of", "impact-of", "startup-needs");

    /** The service, once masked. A character that never occurs in a question. */
    private static final String SELF = "§";

    // ---- clauses and negation -------------------------------------------------------------

    /**
     * Punctuation, "but", and — since chat Chinese often has no punctuation — a space between two
     * Chinese characters ("想知道有哪些服務直接打它 它自己往外呼叫的那些不算"; found on hard3, 2026-12-08).
     * Not a space next to the masked service or a Latin word ("直接依賴 X 的服務").
     */
    private static final Pattern CLAUSE_BREAK = Pattern.compile("[，,。;；!！?？、\n]|\\s+but\\s+|但是|但|而是|(?<=\\p{IsHan})\\s+(?=\\p{IsHan})");
    /** "不只 / not just": not a negation — it widens the scope. Taken out before negations are looked for. */
    private static final Pattern NOT_ONLY = Pattern.compile(DirectionLexicon.alternation("not-only"));
    private static final Pattern NEGATION = Pattern.compile(DirectionLexicon.alternation("negation"));
    /** A clause that ends in a negation ("呼叫它的那些先不管", "宣告的不算", "the indirect ones aside") is negated as a whole. */
    private static final Pattern NEGATED_CLAUSE = Pattern.compile("(" + DirectionLexicon.alternation("negation-end") + ")\\s*$");
    /** "不要漏掉間接的", "don't miss the indirect ones": the negation lands on leaving out — the cue counts as asked for. */
    private static final Pattern DOUBLE_NEGATION = Pattern.compile("^\\s*(" + DirectionLexicon.alternation("double-negation") + ")");

    // ---- direction ------------------------------------------------------------------------

    /** Verbs of calling / depending. 連 not when it starts 連鎖 / 連帶 (a chain, not a connection). */
    private static final String VERB = "(" + DirectionLexicon.alternation("verb") + ")";
    private static final Pattern VERB_P = Pattern.compile(VERB);
    /** Right after a verb, the service is its object: "呼叫 §", "call 到 §", "depends on §", "reaches out to §". */
    private static final Pattern OBJECT_AFTER = Pattern.compile("^\\s*((" + DirectionLexicon.alternation("object-noun")
            + ")\\s*)?(到|了|進|來|過|給|向)?\\s*(into|to|on|upon|out to|up|in)?\\s*" + SELF);
    /** "what is § called by?", "who is § depended on by": a participle with a stranded "by" — the service is the one called (2026-12-11). */
    private static final Pattern STRANDED_BY = Pattern.compile("^\\s*(on|upon|to|in)?\\s*by\\b(?!\\s*" + SELF + ")");
    /** "before we take § offline we need…", "§ 下線前我要…": another subject between the service and the verb (2026-12-11). */
    private static final Pattern OTHER_SUBJECT = Pattern.compile(DirectionLexicon.alternation("other-subject"));
    /** "a call chain that ends at §": the service is where the calls arrive (2026-12-11). */
    private static final Pattern TERMINUS = Pattern.compile("(" + DirectionLexicon.alternation("terminus") + ")\\s*" + SELF);
    /** Between the service and a participle: an auxiliary or 被 makes the service the one acted on. */
    private static final Pattern PASSIVE_AUX = Pattern.compile(DirectionLexicon.alternation("passive-aux"));
    private static final Pattern PARTICIPLE = Pattern.compile("(ed|hit|sent)$");
    /** "by §" / "被 § 呼叫": the service is the agent — it does the calling. */
    private static final Pattern AGENT = Pattern.compile("\\bby\\s+" + SELF + "|被\\s*" + SELF);
    /** "往 § 連過來", "向 § 發請求": the service is where the call goes, whatever verb follows (fresh test, 2026-12-09). */
    private static final Pattern TOWARD = Pattern.compile("(" + DirectionLexicon.alternation("toward") + ")\\s*$");
    /** "把 § 當 deps", "把 § 當成依賴": others treat the service as their dependency (fresh test, 2026-12-09). */
    private static final Pattern TREATED_AS_DEPENDENCY = Pattern.compile("把\\s*" + SELF + "\\s*當(成|作)?\\s*(deps?\\b|dependenc(y|ies)|依賴|相依)");
    /** "對 § 的依賴", "dependencies on §": others' dependence on the service. */
    private static final Pattern DEPENDENCE_ON = Pattern.compile("對\\s*" + SELF + "\\s*的?\\s*(依賴|相依)|dependenc(y|ies|e)\\s+on\\s+" + SELF);

    /**
     * Role nouns (2026-12-11): a caller role (客戶端, 使用者, client, consumer) or a callee role (提供者, provider,
     * callee). Which side the question asks for depends on the sentence: "§ 的客戶端", "the clients of §" ask for the
     * service's callers; "§ 是哪些服務的客戶端", "§ is a client of which services" make the service the caller, so
     * they ask for what it calls. The second form is the copula, read first.
     */
    private static final String ROLE_CALLER = DirectionLexicon.alternation("role-caller");
    private static final String ROLE_CALLEE = DirectionLexicon.alternation("role-callee");
    private static final Pattern UP_WORDS = Pattern.compile(DirectionLexicon.alternation("up") + "|" + ROLE_CALLER);
    private static final Pattern DOWN_WORDS = Pattern.compile(DirectionLexicon.alternation("down") + "|" + ROLE_CALLEE);
    private static final Pattern COPULA_CALLER = copula(ROLE_CALLER);
    /** "§ 是哪些服務的依賴", "§ is a dependency of which services": the service is the one depended on. */
    private static final Pattern COPULA_CALLEE = copula(ROLE_CALLEE + "|" + DirectionLexicon.alternation("dependency-noun"));
    /** Both sides at once ("上下游", "in and out"): no single direction. */
    private static final Pattern BOTH_WORDS = Pattern.compile(DirectionLexicon.alternation("both"));
    /** "§ 的依賴" / "§'s dependencies": what the service depends on. */
    private static final Pattern OWN_DEPENDENCIES = Pattern.compile(SELF + "\\s*(的|'s)\\s*(直接|direct|全部|所有|all|full|whole|entire|complete)?\\s*(依賴|相依|dependencies|dependency|deps)");
    /** Failure or change of the service: the ones hurt are its callers. */
    private static final Pattern IMPACT = Pattern.compile(DirectionLexicon.alternation("impact"));
    /** Start-up of the service: what it needs is what it calls. */
    private static final Pattern STARTUP = Pattern.compile(DirectionLexicon.alternation("startup"));

    // ---- scope ----------------------------------------------------------------------------

    /** "直接" only as a scope word: followed by a verb of calling, 的, or a side ("直接告訴我" is not a scope). */
    private static final Pattern ONE_HOP = Pattern.compile(
            "直接(?!間接|或間接|跟間接|和間接|與間接|加間接)(的|地)?\\s*(會|有|在)?\\s*(來|去)?\\s*(依賴|依靠|呼叫|打|用|靠|連|相依|call|hit|use|上游|下游|caller|callee|dep|關係|鄰居|服務|service|svc|就好|那層|一層|$)"
            + "|" + DirectionLexicon.alternation("one-hop"));
    private static final Pattern TRANSITIVE = Pattern.compile(DirectionLexicon.alternation("transitive"));

    private DirectionScope() {
    }

    /** "§ 是[…的]ROLE", "§ is (a|the|one of the) ROLE", "is § a ROLE": the service is that role. */
    private static Pattern copula(String role) {
        String article = "(?:(?:a|an|the|one of the|one of|also an?)\\s+)?";
        return Pattern.compile(SELF + "\\s*(?:" + DirectionLexicon.alternation("copula-zh") + ")\\s*(?:[^§，,。?？]{0,14}?的\\s*)?(?:" + role + ")"
                + "|" + SELF + "\\s+(?:" + DirectionLexicon.alternation("copula-en") + ")\\s+" + article + "(?:" + role + ")"
                + "|\\b(?:is|are|was|were)\\s+" + SELF + "\\s+" + article + "(?:" + role + ")");
    }

    /** The reading of a question about the nodes it names; silent unless it names exactly one. */
    public static Reading read(String question, List<DependencyGraph.Node> mentioned) {
        if (question == null || mentioned == null) return SILENT;
        Set<String> ids = new LinkedHashSet<>();
        for (DependencyGraph.Node n : mentioned) ids.add(n.id);
        if (ids.size() != 1) return SILENT;
        String masked = GraphGrounding.maskMentions(question, mentioned);
        return readMasked(masked);
    }

    /**
     * The structure step of the direction reading: which part the one service (written {@code §}) plays in a
     * clause. {@link #RULES} is the hand-written one; a test swaps in a dependency parser to compare the two
     * with the same dictionaries (2026-12-15).
     */
    interface Structure {
        /** The service named as a role ("X is a client of …"); true settles the clause, side words included. */
        boolean role(Clause clause, Set<Direction> out, List<String> why);

        /** The service as subject, object or agent of the clause's relation verbs. */
        void verbs(Clause clause, Set<Direction> out, List<String> why);
    }

    /**
     * One clause (or its positive part), lower-cased, the service written {@code §}.
     *
     * @param text  as the rules read it: an "it" that stands for the service is {@code §} too
     * @param plain as a parser reads it: a pronoun stays a pronoun when the clause names the service itself
     *              ("expand what X depends on and list it all": that "it" is the list); only in a clause that
     *              names the service through "it" alone is the pronoun {@code §} (2026-12-15)
     * @param end   the break that closed the clause ("?", "，", "" at the end): a parser needs the "?"
     */
    record Clause(String text, String plain, String end) {
    }

    /** The hand-written structure rules. */
    static final Structure RULES = new Structure() {
        @Override
        public boolean role(Clause c, Set<Direction> out, List<String> why) {
            String clause = c.text();
            if (COPULA_CALLER.matcher(clause).find()) { out.add(Direction.DOWN); why.add("service is the caller role"); return true; }
            if (COPULA_CALLEE.matcher(clause).find()) { out.add(Direction.UP); why.add("service is the callee role"); return true; }
            return false;
        }

        @Override
        public void verbs(Clause c, Set<Direction> out, List<String> why) {
            String clause = c.text();
            if (AGENT.matcher(clause).find()) { out.add(Direction.DOWN); why.add("agent"); return; }
            if (TERMINUS.matcher(clause).find()) { out.add(Direction.UP); why.add("chain ends at the service"); }
            // Each verb: the service right after it is its object (the callee); a service before it, with
            // no 被 or passive participle between, is its subject (the caller).
            boolean subject = false, object = false;
            Matcher v = VERB_P.matcher(clause);
            while (v.find()) {
                String after = clause.substring(v.end(), Math.min(clause.length(), v.end() + 24));
                if (OBJECT_AFTER.matcher(after).find()) { object = true; continue; }
                int self = clause.lastIndexOf(SELF, v.start());
                if (self < 0) continue;
                if (TOWARD.matcher(clause.substring(0, self)).find()) { object = true; continue; }
                if (PARTICIPLE.matcher(v.group()).find() && STRANDED_BY.matcher(after).find()) { object = true; continue; }
                String between = clause.substring(self + 1, v.start());
                if (OTHER_SUBJECT.matcher(between).find()) continue;
                boolean passive = between.contains("被") || (PASSIVE_AUX.matcher(between).find() && PARTICIPLE.matcher(v.group()).find());
                if (passive) object = true; else subject = true;
            }
            if (object) { out.add(Direction.UP); why.add("service is the object"); }
            if (subject) { out.add(Direction.DOWN); why.add("service is the subject"); }
        }
    };

    /** The reading of a question whose one service is written X (as {@link GraphGrounding#maskMentions} leaves it). */
    static Reading readMasked(String masked) {
        return readMasked(masked, structureFor(masked));
    }

    private static final Pattern HAN = Pattern.compile("\\p{IsHan}");

    /**
     * English questions: the dependency parser, the rules where it finds nothing ({@link DirectionParser}, 2026-12-15).
     * Chinese and mixed questions, or no parser models: the rules.
     */
    static Structure structureFor(String masked) {
        if (masked == null || HAN.matcher(masked).find()) return RULES;
        return DirectionParser.enabled() ? DirectionParser.PARSER_THEN_RULES : RULES;
    }

    /** {@link #readMasked(String)} with another structure step; the dictionaries and the scope reading stay. */
    static Reading readMasked(String masked, Structure structure) {
        if (masked == null) return SILENT;
        String s = masked.replaceAll("(?<![A-Za-z])X(?![A-Za-z])", SELF).toLowerCase(Locale.ROOT);
        if (!s.contains(SELF)) return SILENT;
        // A misspelled name is sometimes masked only in part ("ts-§-serivce"): the whole token is the service.
        s = s.replaceAll("[a-z0-9_.-]*" + SELF + "[a-z0-9_.-]*", SELF);
        Set<Direction> dirs = new LinkedHashSet<>();
        Set<Scope> scopes = new LinkedHashSet<>();
        List<String> why = new ArrayList<>();

        boolean named = false;
        // The clauses with the break that closed each (same split as CLAUSE_BREAK.split; blanks are skipped).
        List<String[]> parts = new ArrayList<>();
        Matcher br = CLAUSE_BREAK.matcher(s);
        int start = 0;
        while (br.find()) { parts.add(new String[]{s.substring(start, br.start()), br.group()}); start = br.end(); }
        parts.add(new String[]{s.substring(start), ""});
        for (String[] part : parts) {
            String clause = part[0], end = part[1];
            if (clause.isBlank()) continue;
            String plain = clause.contains(SELF) ? clause : null;
            // "if I change X, which services call it" — an "it" after the service is the service.
            // Replaced per clause, after splitting: "直接打它 它自己往外呼叫的" splits between the two 它.
            int first = named ? -1 : clause.indexOf(SELF);
            if (named) clause = clause.replaceAll("\\bit\\b|它(?!們)", SELF);
            else if (first >= 0) clause = clause.substring(0, first + 1) + clause.substring(first + 1).replaceAll("\\bit\\b|它(?!們)", SELF);
            if (clause.contains(SELF)) named = true;
            if (plain == null) plain = clause;
            // "不只直接的", "not just the direct callers": the whole chain; what follows the marker is
            // the scope being exceeded, so it counts for direction only.
            Matcher only = NOT_ONLY.matcher(clause);
            if (only.find()) {
                scopes.add(Scope.TRANSITIVE);
                why.add("not-only");
                Matcher onlyPlain = NOT_ONLY.matcher(plain);
                String plainPart = onlyPlain.find() ? plain.substring(0, onlyPlain.start()) + " " + plain.substring(onlyPlain.end()) : null;
                String textPart = clause.substring(0, only.start()) + " " + clause.substring(only.end());
                direction(new Clause(textPart, plainPart == null ? textPart : plainPart, end), dirs, why, structure);
                scope(clause.substring(0, only.start()), scopes, why, false);
                continue;
            }
            String[] split = negation(clause);
            String positive = split[0], negated = split[1];
            direction(new Clause(positive, plain.equals(clause) ? positive : negation(plain)[0], end), dirs, why, structure);
            scope(positive, scopes, why, false);
            scope(negated, scopes, why, true);
        }

        Direction d = dirs.size() == 1 ? dirs.iterator().next() : Direction.UNKNOWN;
        Scope sc = scopes.size() == 1 ? scopes.iterator().next() : Scope.UNKNOWN;
        if (dirs.size() > 1) why.add("direction cues disagree");
        if (scopes.size() > 1) why.add("scope cues disagree");
        return new Reading(d, sc, String.join("; ", why));
    }

    /** {positive part, negated part}: before / after a negation (not a double one); all negated when it ends negated. */
    private static String[] negation(String clause) {
        if (NEGATED_CLAUSE.matcher(clause).find()) return new String[]{"", clause};
        Matcher neg = NEGATION.matcher(clause);
        if (neg.find()) {
            String rest = clause.substring(neg.end());
            if (!DOUBLE_NEGATION.matcher(rest).find()) return new String[]{clause.substring(0, neg.start()), rest};
        }
        return new String[]{clause, ""};
    }

    private static void direction(Clause c, Set<Direction> out, List<String> why, Structure structure) {
        String clause = c.text();
        if (clause.isBlank()) return;
        if (clause.contains(SELF) && structure.role(c, out, why)) return;
        if (BOTH_WORDS.matcher(clause).find()) { out.add(Direction.UP); out.add(Direction.DOWN); why.add("both sides"); return; }
        // Longest term wins (2026-12-11): "reverse dependencies" is an up term; the "dependencies" inside it is not a down word.
        List<int[]> up = spans(UP_WORDS, clause), down = spans(DOWN_WORDS, clause);
        boolean upWord = up.stream().anyMatch(a -> down.stream().noneMatch(b -> inside(a, b)));
        boolean downWord = down.stream().anyMatch(b -> up.stream().noneMatch(a -> inside(b, a)));
        if (upWord) { out.add(Direction.UP); why.add("up word"); }
        if (TREATED_AS_DEPENDENCY.matcher(clause).find()) { out.add(Direction.UP); why.add("treated as a dependency"); }
        else if (DEPENDENCE_ON.matcher(clause).find()) { out.add(Direction.UP); why.add("dependence on"); }
        else if (OWN_DEPENDENCIES.matcher(clause).find()) { out.add(Direction.DOWN); why.add("its dependencies"); }
        else if (downWord) { out.add(Direction.DOWN); why.add("down word"); }
        if (IMPACT.matcher(clause).find()) { out.add(Direction.UP); why.add("failure/change"); }
        if (STARTUP.matcher(clause).find()) { out.add(Direction.DOWN); why.add("start-up"); }

        if (!clause.contains(SELF)) return;
        structure.verbs(c, out, why);
    }

    private static List<int[]> spans(Pattern p, String clause) {
        List<int[]> out = new ArrayList<>();
        Matcher m = p.matcher(clause);
        while (m.find()) if (m.end() > m.start()) out.add(new int[]{m.start(), m.end()});
        return out;
    }

    /** True when span a lies inside span b and is shorter. */
    private static boolean inside(int[] a, int[] b) {
        return b[0] <= a[0] && a[1] <= b[1] && (b[1] - b[0]) > (a[1] - a[0]);
    }

    private static void scope(String clause, Set<Scope> out, List<String> why, boolean negated) {
        if (clause.isBlank()) return;
        boolean one = ONE_HOP.matcher(clause).find(), all = TRANSITIVE.matcher(clause).find();
        // "直接間接", "direct and indirect", "直接或間接": both, so the whole chain.
        if (one && all) one = false;
        if (one) { out.add(negated ? Scope.TRANSITIVE : Scope.ONE_HOP); why.add(negated ? "negated one-hop" : "one-hop"); }
        if (all) { out.add(negated ? Scope.ONE_HOP : Scope.TRANSITIVE); why.add(negated ? "negated chain" : "chain"); }
    }

    // ---- intents --------------------------------------------------------------------------

    static Direction directionOf(String intent) {
        if ("dependencies-of".equals(intent) || "startup-needs".equals(intent)) return Direction.DOWN;
        if ("dependents-of".equals(intent) || "impact-of".equals(intent)) return Direction.UP;
        return Direction.UNKNOWN;
    }

    static Scope scopeOf(String intent) {
        if ("dependencies-of".equals(intent) || "dependents-of".equals(intent)) return Scope.ONE_HOP;
        if ("impact-of".equals(intent) || "startup-needs".equals(intent)) return Scope.TRANSITIVE;
        return Scope.UNKNOWN;
    }

    static String intentFor(Direction d, Scope s) {
        if (d == Direction.DOWN) return s == Scope.TRANSITIVE ? "startup-needs" : "dependencies-of";
        return s == Scope.TRANSITIVE ? "impact-of" : "dependents-of";
    }

    /**
     * The family intent the reading points to, starting from {@code intent}: each axis the reading
     * decides is set, the other kept. An intent outside the family, or a silent reading, is returned as is.
     */
    public static String orient(String intent, Reading r) {
        if (intent == null || r == null || !FAMILY.contains(intent) || r.silent()) return intent;
        Direction d = r.direction != Direction.UNKNOWN ? r.direction : directionOf(intent);
        Scope s = r.scope != Scope.UNKNOWN ? r.scope : scopeOf(intent);
        return intentFor(d, s);
    }

    /** True when the reading decides an axis and {@code intent}, a family intent, says the other way. */
    public static boolean contradicts(String intent, Reading r) {
        return intent != null && FAMILY.contains(intent) && !orient(intent, r).equals(intent);
    }

    /**
     * A plan with each family query on the one named service turned to the reading; duplicates
     * dropped. Other queries are left alone.
     */
    public static List<GraphQuery> orient(List<GraphQuery> plan, Reading r, List<DependencyGraph.Node> mentioned) {
        if (plan == null || plan.isEmpty() || r == null || r.silent() || mentioned == null || mentioned.isEmpty()) return plan;
        String self = mentioned.get(0).id;
        List<GraphQuery> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (GraphQuery q : plan) {
            GraphQuery next = q;
            if (FAMILY.contains(q.op) && q.args.size() == 1 && q.args.get(0).equals(self)) {
                String op = orient(q.op, r);
                if (!op.equals(q.op)) next = new GraphQuery(op, q.args);
            }
            if (seen.add(next.toString())) out.add(next);
        }
        return out;
    }
}
