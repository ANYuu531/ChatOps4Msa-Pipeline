package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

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
}
