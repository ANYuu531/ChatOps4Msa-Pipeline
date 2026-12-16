package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Graph.DependencyGraph;
import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.SpeechAct.Kind;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Commands against requests for information. The sentences are written for this test (none is from a question set);
 * the command verbs are ones no list in the code has.
 */
class SpeechActTest {

    @BeforeAll
    static void parserAvailable() {
        Assumptions.assumeTrue(DirectionParser.enabled(), "CoreNLP models not on the classpath");
    }

    private static void reads(Kind expected, String message) {
        assertEquals(expected, SpeechAct.read(message).kind(), message + " -> " + SpeechAct.read(message));
    }

    @Test
    void aDirectiveToActIsACommand() {
        reads(Kind.COMMAND, "reboot every pod that talks to the cache");
        reads(Kind.COMMAND, "drain the nodes running the checkout service");
        reads(Kind.COMMAND, "could you roll back the services that depend on billing?");
        reads(Kind.COMMAND, "please throttle whatever calls the search service");
        reads(Kind.COMMAND, "patch the inventory service and its callers");
        reads(Kind.COMMAND, "quarantine the gateway until morning");
        reads(Kind.COMMAND, "provision two more replicas of the mailer");
    }

    @Test
    void aDirectiveToHandOverInformationIsNot() {
        reads(Kind.ASK, "show me what the checkout service calls");
        reads(Kind.ASK, "list everything that depends on billing");
        reads(Kind.ASK, "can you tell me who calls the cache?");
        reads(Kind.ASK, "give me the services with a database");
        reads(Kind.ASK, "sketch the neighbourhood of the gateway");
    }

    @Test
    void actingOnTheGraphItselfIsNotACommandTheSystemRefuses() {
        reads(Kind.ASK, "crop the graph to the payment services");
        reads(Kind.ASK, "add an edge from the mailer to the queue");
        reads(Kind.ASK, "remove the arrow between billing and the cache");
        reads(Kind.ASK, "zoom the diagram in on the gateway");
    }

    @Test
    void questionsAndFragmentsAreNeither() {
        reads(Kind.OTHER, "which services call the cache?");
        reads(Kind.OTHER, "about to restart billing, which services will notice?");
        reads(Kind.OTHER, "does the mailer call the queue?");
        reads(Kind.OTHER, "blast radius of the cache going down");
        reads(Kind.OTHER, "callers of the gateway, direct ones only");
        reads(Kind.OTHER, "how do I restart the mailer?");
        reads(Kind.UNKNOWN, "把呼叫 frontend 的服務都重啟");
    }

    private static DependencyGraph graph() {
        DependencyGraph g = new DependencyGraph("ns");
        for (String n : java.util.List.of("ledgerwriter", "mailer", "checkout", "billing")) g.addNode(n, DependencyGraph.KIND_SERVICE);
        return g;
    }

    /** 2026-12-16: a service name that opens a fragment is not a verb, whatever the parser makes of it behind "please". */
    @Test
    void aNodeNameThatOpensTheMessageIsNotAVerb() {
        DependencyGraph g = graph();
        for (String m : java.util.List.of("ledgerwriter direct dependencies", "mailer downstream services", "ledgerwriter immediate callers")) {
            org.junit.jupiter.api.Assertions.assertFalse(SpeechAct.isCommand(m, GraphGrounding.mentionedNodes(m, g)), m + " -> " + SpeechAct.read(m));
        }
        // A verb the tagger saw as written stays a command, node or not.
        String m = "Restart mailer and everything that calls it.";
        org.junit.jupiter.api.Assertions.assertTrue(SpeechAct.isCommand(m, GraphGrounding.mentionedNodes(m, g)), SpeechAct.read(m).toString());
        m = "reboot every pod that talks to mailer";
        org.junit.jupiter.api.Assertions.assertTrue(SpeechAct.isCommand(m, GraphGrounding.mentionedNodes(m, g)), SpeechAct.read(m).toString());
    }

    /** 2026-12-16: an edit drawn from a command is kept only between named ends. */
    @Test
    void anEditFromACommandNeedsNamedEnds() {
        DependencyGraph g = graph();
        java.util.function.BiFunction<String, java.util.List<String>, Boolean> kept =
                (msg, args) -> SpeechAct.namesEnds(new GraphQuery("add-edge", args), msg, g);
        // Described things, not components.
        org.junit.jupiter.api.Assertions.assertFalse(kept.apply("Roll out billing to the canary cluster.", java.util.List.of("billing", "canary cluster")));
        org.junit.jupiter.api.Assertions.assertFalse(kept.apply("Could you attach a liveness check to mailer?", java.util.List.of("liveness check", "mailer")));
        org.junit.jupiter.api.Assertions.assertFalse(kept.apply("Mount a config volume on checkout.", java.util.List.of("", "config volume")));
        // Both on the graph; and a new system given by name.
        org.junit.jupiter.api.Assertions.assertTrue(kept.apply("connect checkout to billing", java.util.List.of("checkout", "billing")));
        org.junit.jupiter.api.Assertions.assertTrue(kept.apply("wire mailer to sendgrid", java.util.List.of("mailer", "sendgrid")));
        org.junit.jupiter.api.Assertions.assertTrue(kept.apply("hook checkout up to Stripe", java.util.List.of("checkout", "Stripe")));
        // Whatever shape the planner gives the edit: one end left blank, or the service "added" as a node.
        org.junit.jupiter.api.Assertions.assertFalse(kept.apply("Could you attach a liveness check to mailer?", java.util.List.of("", "mailer")));
        org.junit.jupiter.api.Assertions.assertFalse(SpeechAct.namesEnds(new GraphQuery("add-node", java.util.List.of("billing")), "Roll out billing to the canary cluster.", g));
        org.junit.jupiter.api.Assertions.assertFalse(SpeechAct.namesEnds(new GraphQuery("add-node", java.util.List.of("liveness check")), "Could you attach a liveness check to mailer?", g));
        org.junit.jupiter.api.Assertions.assertTrue(SpeechAct.namesEnds(new GraphQuery("add-node", java.util.List.of("redis")), "add redis", g));
        // Naming the graph's own part is not a command, so the open-ended form still reaches the edit dialogue.
        reads(Kind.ASK, "add a line to postgres");
        reads(Kind.ASK, "draw a line from mailer to the queue");
    }
}
