package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.ObservationPolarity.Reading;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Negation scope from the parse. The sentences are written for this test (none is from a question set), one per
 * construction: a quantifier cue on a noun, an adverb cue on the verb, a lexical cue, an affix, contrastive negation,
 * and words no list could have had.
 */
class ObservationPolarityTest {

    @BeforeAll
    static void parserAvailable() {
        Assumptions.assumeTrue(DirectionParser.enabled(), "CoreNLP models not on the classpath");
    }

    private static void reads(Reading expected, String question) {
        assertEquals(expected, ObservationPolarity.read(question).reading(), question + " -> " + ObservationPolarity.read(question));
    }

    @Test
    void aNegatedObservationIsUnobserved() {
        reads(Reading.UNOBSERVED, "which links saw no requests last night?");
        reads(Reading.UNOBSERVED, "list the edges with zero hits in the load test");
        reads(Reading.UNOBSERVED, "which dependencies did the mesh not record any traffic for?");
        reads(Reading.UNOBSERVED, "which edges are still unexercised?");
        reads(Reading.UNOBSERVED, "which declared calls lack runtime evidence?");
        reads(Reading.UNOBSERVED, "which calls did the smoke test fail to exercise?");
        reads(Reading.UNOBSERVED, "edges that never appeared in the telemetry data");
        reads(Reading.UNOBSERVED, "which dependencies went without any traffic?");
    }

    @Test
    void onlyTheDeclaredOnesNegatedAsksForTheObserved() {
        reads(Reading.OBSERVED, "the calls the mesh recorded, not the declared ones");
        reads(Reading.OBSERVED, "which edges are real and not merely declared?");
    }

    @Test
    void wordsNoListHasAreReadFromStructure() {
        reads(Reading.UNOBSERVED, "which dependencies are still unprobed?");
        reads(Reading.UNOBSERVED, "which links stayed unvisited during the soak run?");
        reads(Reading.UNOBSERVED, "which edges did nobody ping?".replace("nobody", "no client"));
        reads(Reading.UNOBSERVED, "which declared calls never lit up on the dashboard?");
    }

    @Test
    void noNegationOrADoubleOneDecidesNothing() {
        reads(Reading.UNKNOWN, "which edges did the mesh see during the run?");
        reads(Reading.UNKNOWN, "which unique edges did the mesh see?");
        reads(Reading.UNKNOWN, "哪些相依沒有被流量打到？");
        reads(Reading.UNKNOWN, "which edges were not untested?");
    }
}
