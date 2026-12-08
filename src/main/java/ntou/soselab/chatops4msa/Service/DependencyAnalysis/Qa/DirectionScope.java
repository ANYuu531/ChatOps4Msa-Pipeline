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
    private static final Pattern NOT_ONLY = Pattern.compile("不是只(有|看)?|不只有?是?|不僅|不單|不光是?|\\bnot (just|only|merely)\\b");
    private static final Pattern NEGATION = Pattern.compile(
            "除了|而不是|不是|並非|不要|不用|不需要|不必|不算|不含|不包括|不包含|別|排除|跳過|免了|略過"
            + "|\\bskip(ping)?\\b|\\bnot\\b|\\bnever mind\\b|\\brather than\\b|\\binstead of\\b|\\bexcluding\\b|\\bexcept\\b"
            + "|\\bignore\\b|\\bignoring\\b|\\bwithout\\b|\\bno need\\b|\\bdon'?t\\b|\\bdo not\\b|\\bleave out\\b");
    /** A clause that ends in a negation ("呼叫它的那些先不管", "宣告的不算", "the indirect ones aside") is negated as a whole. */
    private static final Pattern NEGATED_CLAUSE = Pattern.compile(
            "(先不管|不管|不算|除外|跳過|不用了?|不要了?|免了|排除|不計|不考慮|先不看|不看|不需要|就不用了?|\\baside\\b|\\bexcluded\\b|\\bnot needed\\b|\\bskipped\\b)\\s*$");
    /** "不要漏掉間接的", "don't miss the indirect ones": the negation lands on leaving out — the cue counts as asked for. */
    private static final Pattern DOUBLE_NEGATION = Pattern.compile("^\\s*(漏|遺漏|忘|少了|miss|forget|omit|leave out)");

    // ---- direction ------------------------------------------------------------------------

    /** Verbs of calling / depending. 連 not when it starts 連鎖 / 連帶 (a chain, not a connection). */
    private static final String VERB = "(依賴|依靠|仰賴|呼叫(?!者|端|方)|叫用|調用|打(?!包|算|開)|用到|使用|靠|(?<!牽)連(?!鎖|帶|同|續)|存取|讀取|寫入|需要"
            + "|\\bcall(s|ing|ed)?\\b|\\bhit(s|ting)?\\b|\\buse(s|d)?\\b|\\busing\\b|\\bdepend(s|ing|ed)?\\b|\\brel(y|ies|ying|ied)\\b"
            + "|\\breach(es|ing|ed)?\\b|\\btalk(s|ing|ed)?\\b|\\bconsum(e|es|ing|ed)\\b|\\binvok(e|es|ing|ed)\\b"
            + "|\\bneed(s|ed)?\\b|\\baccess(es|ing|ed)?\\b|\\bconnect(s|ing|ed)?\\b|\\bsend(s|ing)?\\b|\\bsent\\b)";
    private static final Pattern VERB_P = Pattern.compile(VERB);
    /** Right after a verb, the service is its object: "呼叫 §", "call 到 §", "depends on §", "reaches out to §". */
    private static final Pattern OBJECT_AFTER = Pattern.compile("^\\s*(到|了|進|來|過|給|向)?\\s*(into|to|on|upon|out to|up|in)?\\s*" + SELF);
    /** Between the service and a participle: an auxiliary or 被 makes the service the one acted on. */
    private static final Pattern PASSIVE_AUX = Pattern.compile("被|\\b(is|are|was|were|be|being|been|gets?|got)\\b");
    private static final Pattern PARTICIPLE = Pattern.compile("(ed|hit|sent)$");
    /** "by §" / "被 § 呼叫": the service is the agent — it does the calling. */
    private static final Pattern AGENT = Pattern.compile("\\bby\\s+" + SELF + "|被\\s*" + SELF);
    /** "往 § 連過來", "向 § 發請求": the service is where the call goes, whatever verb follows (fresh test, 2026-12-09). */
    private static final Pattern TOWARD = Pattern.compile("(往|向|朝)\\s*$");
    /** "把 § 當 deps", "把 § 當成依賴": others treat the service as their dependency (fresh test, 2026-12-09). */
    private static final Pattern TREATED_AS_DEPENDENCY = Pattern.compile("把\\s*" + SELF + "\\s*當(成|作)?\\s*(deps?\\b|dependenc(y|ies)|依賴|相依)");
    /** "對 § 的依賴", "dependencies on §": others' dependence on the service. */
    private static final Pattern DEPENDENCE_ON = Pattern.compile("對\\s*" + SELF + "\\s*的?\\s*(依賴|相依)|dependenc(y|ies|e)\\s+on\\s+" + SELF);

    private static final Pattern UP_WORDS = Pattern.compile(
            "上游|上一層|往上|呼叫端|呼叫者|呼叫方|來源端|誰在用|\\bupstream\\b|\\bcallers?\\b|\\bdependents\\b|\\bconsumers?\\b|\\bclients?\\b"
            + "|\\binbound\\b|\\bincoming\\b|fan[- ]?in|打進來|呼叫進來|進來");
    private static final Pattern DOWN_WORDS = Pattern.compile(
            "下游|下一層|往下|底下|被呼叫端|\\bdownstream\\b|\\bcallees?\\b|\\bdeps\\b|\\bdependenc(ies|y list)\\b|\\bdependanc(y|ies)\\b|\\boutbound\\b|\\boutgoing\\b"
            + "|fan[- ]?out|打出去|出去");
    /** Both sides at once ("上下游", "in and out"): no single direction. */
    private static final Pattern BOTH_WORDS = Pattern.compile(
            "上下游|上下層|上下兩?邊|進出|雙向|兩個方向|\\bup(stream)?\\s*(and|&|/)\\s*down(stream)?\\b|\\bin\\s*(and|&|/)\\s*out\\b|\\bboth (directions|ways|sides)\\b"
            + "|\\bcallers? and callees?\\b|\\bincoming and outgoing\\b|\\binbound and outbound\\b");
    /** "§ 的依賴" / "§'s dependencies": what the service depends on. */
    private static final Pattern OWN_DEPENDENCIES = Pattern.compile(SELF + "\\s*(的|'s)\\s*(直接|direct|全部|所有|all|full|whole|entire|complete)?\\s*(依賴|相依|dependencies|dependency|deps)");
    /** Failure or change of the service: the ones hurt are its callers. */
    private static final Pattern IMPACT = Pattern.compile(
            "掛了|掛掉|掛點|壞掉|壞了|倒了|倒掉|牽連|故障|出問題|出事|停掉|停機|當機|下線|改了|改動|修改|升級|波及|受影響|影響|拖垮|連鎖"
            + "|\\bgoes down\\b|\\bgo down\\b|\\bis down\\b|\\bdies\\b|\\bfail(s|ed|ure)?\\b|\\boutage\\b|\\bbreaks?\\b|blast radius"
            + "|\\baffected\\b|\\bimpact(ed)?\\b|\\bchange(s|d)?\\b|\\bupgrade\\b|\\bdeprecate");
    /** Start-up of the service: what it needs is what it calls. */
    private static final Pattern STARTUP = Pattern.compile(
            "(啟動|開機|起來|開起來|跑起來|拉起來|就緒|能動|能用|運作)(之)?前|啟動時|先起|先開|先跑|起得來|才能(跑|起|啟動|運作|動|用)|能運作|前置|開機"
            + "|(得|要|必須|需要|應該)先(有|把|起|開|跑|啟動|就緒|活著|準備好?|上線|部署|在跑|拉起)"
            + "|\\bprerequisites?\\b|\\bbefore (it|" + SELF + ") (can )?(start|boot|work|run|come)|\\bboot(s|ing)?\\b|\\bstart(s|ing)? up\\b"
            + "|\\bto start\\b|\\bbring(ing)? up\\b|\\bup first\\b|\\brunning first\\b|\\bmust be (up|running)\\b");

    // ---- scope ----------------------------------------------------------------------------

    /** "直接" only as a scope word: followed by a verb of calling, 的, or a side ("直接告訴我" is not a scope). */
    private static final Pattern ONE_HOP = Pattern.compile(
            "直接(?!間接|或間接|跟間接|和間接|與間接|加間接)(的|地)?\\s*(會|有|在)?\\s*(來|去)?\\s*(依賴|依靠|呼叫|打|用|靠|連|相依|call|hit|use|上游|下游|caller|callee|dep|關係|鄰居|服務|service|svc|就好|那層|一層|$)"
            + "|一跳|單跳|一層|第一層|下一層|上一層|相鄰|鄰居|只看直接|直接的"
            + "|\\bdirectly\\b|\\bdirect\\b(?!\\s+(and|or|\\+|&|/)\\s+indirect)|\\bimmediate(ly)?\\b|\\bone[- ]hop\\b|\\bsingle[- ]hop\\b|\\bfirst[- ](level|hop|layer|degree)\\b"
            + "|\\bnext hop\\b|\\badjacent\\b|\\bneighbou?rs?\\b|\\b1[- ]hop\\b");
    private static final Pattern TRANSITIVE = Pattern.compile(
            "間接|一路|整條|整串|整個鏈|整個依賴鏈|全部的?(上游|下游|依賴|相依)|所有的?(上游|下游|層)|連鎖|連帶|遞移|層層|遞迴|一層一層|所有層|完整的?(鏈|依賴)"
            + "|\\btransitive(ly)?\\b|\\bindirect(ly)?\\b|\\ball the way\\b|\\bwhole chain\\b|\\bentire chain\\b|\\bfull (chain|closure|tree|blast radius|set)\\b"
            + "|再(呼叫|叫|靠|依賴|用|打|連|call|hit)|\\bdependency tree\\b|\\bthrough (other|intermediate|another)\\b"
            + "|\\brecursive(ly)?\\b|\\bcascad|blast radius|\\bend[- ]to[- ]end\\b|\\bevery (layer|level|hop)\\b|\\ball (layers|levels|hops)\\b|拖垮|波及");

    private DirectionScope() {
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

    /** The reading of a question whose one service is written X (as {@link GraphGrounding#maskMentions} leaves it). */
    static Reading readMasked(String masked) {
        if (masked == null) return SILENT;
        String s = masked.replaceAll("(?<![A-Za-z])X(?![A-Za-z])", SELF).toLowerCase(Locale.ROOT);
        if (!s.contains(SELF)) return SILENT;
        // A misspelled name is sometimes masked only in part ("ts-§-serivce"): the whole token is the service.
        s = s.replaceAll("[a-z0-9_.-]*" + SELF + "[a-z0-9_.-]*", SELF);
        Set<Direction> dirs = new LinkedHashSet<>();
        Set<Scope> scopes = new LinkedHashSet<>();
        List<String> why = new ArrayList<>();

        boolean named = false;
        for (String clause : CLAUSE_BREAK.split(s)) {
            if (clause.isBlank()) continue;
            // "if I change X, which services call it" — an "it" after the service is the service.
            // Replaced per clause, after splitting: "直接打它 它自己往外呼叫的" splits between the two 它.
            int first = named ? -1 : clause.indexOf(SELF);
            if (named) clause = clause.replaceAll("\\bit\\b|它(?!們)", SELF);
            else if (first >= 0) clause = clause.substring(0, first + 1) + clause.substring(first + 1).replaceAll("\\bit\\b|它(?!們)", SELF);
            if (clause.contains(SELF)) named = true;
            // "不只直接的", "not just the direct callers": the whole chain; what follows the marker is
            // the scope being exceeded, so it counts for direction only.
            Matcher only = NOT_ONLY.matcher(clause);
            if (only.find()) {
                scopes.add(Scope.TRANSITIVE);
                why.add("not-only");
                direction(clause.substring(0, only.start()) + " " + clause.substring(only.end()), dirs, why);
                scope(clause.substring(0, only.start()), scopes, why, false);
                continue;
            }
            String positive = clause, negated = "";
            Matcher neg = NEGATION.matcher(clause);
            if (NEGATED_CLAUSE.matcher(clause).find()) {
                positive = "";
                negated = clause;
            } else if (neg.find()) {
                String rest = clause.substring(neg.end());
                if (!DOUBLE_NEGATION.matcher(rest).find()) {
                    positive = clause.substring(0, neg.start());
                    negated = rest;
                }
            }
            direction(positive, dirs, why);
            scope(positive, scopes, why, false);
            scope(negated, scopes, why, true);
        }

        Direction d = dirs.size() == 1 ? dirs.iterator().next() : Direction.UNKNOWN;
        Scope sc = scopes.size() == 1 ? scopes.iterator().next() : Scope.UNKNOWN;
        if (dirs.size() > 1) why.add("direction cues disagree");
        if (scopes.size() > 1) why.add("scope cues disagree");
        return new Reading(d, sc, String.join("; ", why));
    }

    private static void direction(String clause, Set<Direction> out, List<String> why) {
        if (clause.isBlank()) return;
        if (BOTH_WORDS.matcher(clause).find()) { out.add(Direction.UP); out.add(Direction.DOWN); why.add("both sides"); return; }
        if (UP_WORDS.matcher(clause).find()) { out.add(Direction.UP); why.add("up word"); }
        if (TREATED_AS_DEPENDENCY.matcher(clause).find()) { out.add(Direction.UP); why.add("treated as a dependency"); }
        else if (DEPENDENCE_ON.matcher(clause).find()) { out.add(Direction.UP); why.add("dependence on"); }
        else if (OWN_DEPENDENCIES.matcher(clause).find()) { out.add(Direction.DOWN); why.add("its dependencies"); }
        else if (DOWN_WORDS.matcher(clause).find()) { out.add(Direction.DOWN); why.add("down word"); }
        if (IMPACT.matcher(clause).find()) { out.add(Direction.UP); why.add("failure/change"); }
        if (STARTUP.matcher(clause).find()) { out.add(Direction.DOWN); why.add("start-up"); }

        if (!clause.contains(SELF)) return;
        if (AGENT.matcher(clause).find()) { out.add(Direction.DOWN); why.add("agent"); return; }
        // Each verb: the service right after it is its object (the callee); a service before it, with
        // no 被 or passive participle between, is its subject (the caller).
        boolean subject = false, object = false;
        Matcher v = VERB_P.matcher(clause);
        while (v.find()) {
            String after = clause.substring(v.end(), Math.min(clause.length(), v.end() + 14));
            if (OBJECT_AFTER.matcher(after).find()) { object = true; continue; }
            int self = clause.lastIndexOf(SELF, v.start());
            if (self < 0) continue;
            if (TOWARD.matcher(clause.substring(0, self)).find()) { object = true; continue; }
            String between = clause.substring(self + 1, v.start());
            boolean passive = between.contains("被") || (PASSIVE_AUX.matcher(between).find() && PARTICIPLE.matcher(v.group()).find());
            if (passive) object = true; else subject = true;
        }
        if (object) { out.add(Direction.UP); why.add("service is the object"); }
        if (subject) { out.add(Direction.DOWN); why.add("service is the subject"); }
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
