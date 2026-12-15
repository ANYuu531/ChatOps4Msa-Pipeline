package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The direction-and-scope reading ({@link DirectionScope}). The cases are the router's own examples
 * (which must never be turned away from their intent) and the 2026-12-08 capability-test failures,
 * the development set the rules were written on. The fresh templates written blind afterwards
 * (docs/experiments/2026-12-08-direction-scope) are the test, run on machine B — not here.
 */
public class DirectionScopeTest {

    private static String orientMasked(String intent, String masked) {
        return DirectionScope.orient(intent, DirectionScope.readMasked(masked));
    }

    /** No example of the four one-service intents reads as another of them. */
    @Test
    void theRoutersOwnExamplesKeepTheirIntent() {
        List<String> turned = new ArrayList<>();
        for (SemanticRouter.Intent intent : SemanticRouter.INTENTS) {
            if (!DirectionScope.FAMILY.contains(intent.name)) continue;
            for (String example : intent.examples) {
                String got = orientMasked(intent.name, example);
                if (!got.equals(intent.name)) turned.add(intent.name + " -> " + got + " | " + example + " | " + DirectionScope.readMasked(example));
            }
        }
        assertTrue(turned.isEmpty(), String.join("\n", turned));
    }

    private static void reads(String masked, String expected) {
        // From each wrong neighbour the reading must lead to the expected intent.
        for (String from : DirectionScope.FAMILY) {
            String got = orientMasked(from, masked);
            if (DirectionScope.scopeOf(from) == DirectionScope.scopeOf(expected) || DirectionScope.readMasked(masked).scope != DirectionScope.Scope.UNKNOWN)
                assertEquals(expected, got, from + " | " + masked + " | " + DirectionScope.readMasked(masked));
        }
    }

    @Test
    void directionFromWhereTheServiceStands() {
        reads("X 被哪些服務直接依賴", "dependents-of");
        reads("who is X calling", "dependencies-of");
        reads("who is calling X", "dependents-of");
        reads("直接依賴 X 的服務有哪些", "dependents-of");
        reads("X 平常是被誰呼叫的", "dependents-of");
        reads("which svcs is X being called by", "dependents-of");
        reads("欸 X 底下接了哪些 service", "dependencies-of");
        reads("哪些 service 會 call 到 X", "dependents-of");
        reads("X talks to which services directly", "dependencies-of");
        reads("哪些服務是直接靠 X 在跑的", "dependents-of");
        reads("X 直接會去打誰", "dependencies-of");
        reads("誰直接會來打 X", "dependents-of");
        reads("what does X reach out to", "dependencies-of");
        reads("what reaches out to X", "dependents-of");
        reads("X 的 downstream 有哪些 svc", "dependencies-of");
        reads("X 的 upstream 有哪些 svc", "dependents-of");
        reads("被 X 呼叫的服務有哪些", "dependencies-of");
    }

    @Test
    void theExcludedSideDoesNotCount() {
        reads("who does X call, not who calls X", "dependencies-of");
        reads("who calls X, not who X calls", "dependents-of");
        reads("X 直接依賴誰就好，不用展開整條啟動鏈", "dependencies-of");
        reads("who depends on X, direct callers only, skip the indirect chain", "dependents-of");
        reads("who depends on X across the whole chain, not just the direct callers", "impact-of");
        // Chat Chinese without punctuation: a space between Chinese characters ends a clause (hard3, 2026-12-08).
        reads("要改 X 的介面 想知道有哪些服務直接打它 它自己往外呼叫的那些不算", "dependents-of");
    }

    @Test
    void scopeOneHopOrTheWholeChain() {
        reads("直接間接依賴 X 的服務，一路往上全部列出來", "impact-of");
        reads("who transitively depends on X, all the way up", "impact-of");
        reads("X 直接連到的下一層服務", "dependencies-of");
        reads("X 一路往下、整條鏈要先起來的服務", "startup-needs");
        reads("what does X need running first, transitively, all the way down", "startup-needs");
        reads("X 掛掉的話第一層 caller 是誰", "dependents-of");
        reads("X 掛掉的話連鎖會拖垮哪些 service", "impact-of");
        reads("list X's one-hop deps", "dependencies-of");
        reads("list every dep X needs before it can boot, indirect ones too", "startup-needs");
        reads("只看一跳，誰依賴 X", "dependents-of");
        reads("整條鏈看下來，X 壞掉會波及誰", "impact-of");
        reads("X 的 direct deps 就好", "dependencies-of");
        reads("if i change X, which services call it directly", "dependents-of");
        reads("if i change X, what's the full blast radius including indirect callers", "impact-of");
    }

    /**
     * The failures of the frozen rules on the fresh blind templates (machine B, 2026-12-09). Fixed after
     * the test was scored, so these sentences are development from here on.
     */
    @Test
    void theFreshTestFailures() {
        reads("哪幾個服務往 X 連過來", "dependents-of");
        reads("有哪些 svc 把 X 當 deps", "dependents-of");
        reads("X 會呼叫的服務，連它們再呼叫的也要算", "startup-needs");
        reads("X 靠的是誰？它靠的服務再靠的也要算", "startup-needs");
        reads("list X's full dependency tree", "startup-needs");
        reads("what does X end up calling, directly or through other services?", "startup-needs");
        // Unchanged by the fix.
        reads("X 往外連到哪幾個服務", "dependencies-of");
        reads("X 的 deps 全展開，transitive 的也要", "startup-needs");
    }

    /**
     * 2026-12-11, the dictionaries and the role/copula/stranded-by rules. Paraphrases written for the rule, not the
     * parallel-set sentences that showed the gap (those are replayed in DirectionScopeReplayTest).
     */
    @Test
    void rolesDecideTheSideByTheSentence() {
        // A caller role: "X 的客戶端" asks for X's callers; "X 是…的客戶端" makes X the caller.
        reads("X 的消費者有哪些", "dependents-of");
        reads("X 是哪幾個服務的使用者", "dependencies-of");
        reads("which services is X a consumer of", "dependencies-of");
        reads("list the users of X", "dependents-of");
        // A callee role, or X as somebody's dependency.
        reads("X 是誰的依賴", "dependents-of");
        reads("X is a dependency of which services", "dependents-of");
        reads("X 是哪些服務的提供者", "dependents-of");
        // Not a copula: 被 after 是, or 為了.
        reads("X 是被哪些服務呼叫的", "dependents-of");
        reads("X 為了正常運作需要哪些服務", "dependencies-of");
    }

    @Test
    void passiveWithTheAgentLeftOpen() {
        reads("who is X used by", "dependents-of");
        reads("what is X depended on by", "dependents-of");
        reads("哪些服務會發請求到 X", "dependents-of");
        reads("X 會送出請求給誰", "dependencies-of");
        reads("which services route traffic to X", "dependents-of");
        // Another subject before the verb: the verb is not X's.
        reads("X 下線前我需要知道誰在呼叫它", "dependents-of");
        reads("every call chain that ends in X", "impact-of");
    }

    @Test
    void termsAndChatWords() {
        reads("X 的扇出有哪些", "dependencies-of");
        reads("X 的扇入有哪些", "dependents-of");
        reads("what is the afferent coupling of X", "dependents-of");
        reads("reverse dependencies of X", "dependents-of");
        reads("X 呼叫哪些服務？間接的之後再說", "dependencies-of");
        reads("what does X call, indirect ones can wait", "dependencies-of");
        reads("X 依賴的服務，還有它們的依賴", "startup-needs");
        reads("who calls X, and who calls those in turn", "impact-of");
        reads("X 往外只走一步會碰到誰", "dependencies-of");
    }

    @Test
    void silentWhenTheWordsDoNotDecide() {
        assertTrue(DirectionScope.readMasked("直接告訴我 X 的狀況").silent(), DirectionScope.readMasked("直接告訴我 X 的狀況").toString());
        assertEquals(DirectionScope.Direction.UNKNOWN, DirectionScope.readMasked("X 的上下游有哪些").direction);
        assertEquals(DirectionScope.Direction.UNKNOWN, DirectionScope.readMasked("誰呼叫 X、X 又呼叫誰").direction);
        // Two services named: not one service's neighbours.
        DependencyGraph g = new DependencyGraph("ns");
        g.addNode("frontend", DependencyGraph.KIND_SERVICE);
        g.addNode("userservice", DependencyGraph.KIND_SERVICE);
        String q = "frontend 會不會呼叫 userservice";
        assertTrue(DirectionScope.read(q, GraphGrounding.mentionedNodes(q, g)).silent());
        // Outside the four intents nothing moves.
        assertEquals("path", DirectionScope.orient("path", DirectionScope.readMasked("X 被誰呼叫")));
    }

    @Test
    void aPlanIsTurnedOnlyOnTheNamedService() {
        DependencyGraph g = new DependencyGraph("ns");
        g.addNode("frontend", DependencyGraph.KIND_SERVICE);
        g.addNode("userservice", DependencyGraph.KIND_SERVICE);
        String q = "who transitively depends on userservice, all the way up";
        List<GraphQuery> plan = List.of(new GraphQuery("dependents-of", List.of("userservice")), new GraphQuery("uncovered", List.of()));
        List<GraphQuery> out = GraphQueryPlanner.orient(plan, g, q);
        assertEquals("[impact-of(userservice), uncovered()]", out.toString());
    }
}
