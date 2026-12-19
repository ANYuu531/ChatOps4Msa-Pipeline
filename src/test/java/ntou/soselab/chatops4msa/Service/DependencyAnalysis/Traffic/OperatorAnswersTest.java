package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Traffic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The answers file stands for the operator in a series of runs nobody sits through. */
class OperatorAnswersTest {

    @Test
    void noDirectoryOrNoFileMeansTheFormIsOpenedAsUsual(@TempDir Path dir) {
        assertNull(OperatorAnswers.loadOrNull(null));
        assertNull(OperatorAnswers.loadOrNull(dir));
    }

    @Test
    void aKeyOnFileIsAnsweredAndAKeyNotOnFileIsABlank(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve(OperatorAnswers.FILE_NAME), """
                # what the operator knows about this deployment
                username = testuser
                account_num=1033623433
                """);
        OperatorAnswers.Answers file = OperatorAnswers.loadOrNull(dir);
        assertEquals(Map.of("username", "testuser", "account_num", "1033623433"), file.byName());

        Map<String, String> typed = OperatorAnswers.answer(List.of(
                new AskItem("username", "a user that can log in", ""),
                new AskItem("csrf_token", "the CSRF token", ""),
                new AskItem("account_num", "the account to pay", "1111100001")), file);
        assertEquals(List.of("username", "csrf_token", "account_num"), List.copyOf(typed.keySet()));
        assertEquals("testuser", typed.get("username"));
        assertEquals("", typed.get("csrf_token"));
        assertEquals("1033623433", typed.get("account_num"));
    }

    @Test
    void timeInAValueIsTheMomentOfAnswering() {
        Map<String, String> typed = OperatorAnswers.answer(
                List.of(new AskItem("uuid", "a unique transaction id", "")),
                new OperatorAnswers.Answers(List.of(), Map.of("uuid", "tx-${time}")));
        assertTrue(typed.get("uuid").matches("tx-\\d{13}"), typed.get("uuid"));
    }

    /**
     * 2026-12-19, Bank of Anthos: the account to pay was asked as account_num,
     * recipient_account_num and contact_account_num in different runs, and one model used
     * account_num for the operator's own account. Answering by name left the others blank.
     */
    @Test
    void aPatternAnswersByWhatIsAskedNotByWhatTheVariableIsCalled(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve(OperatorAnswers.FILE_NAME), """
                username=testuser
                (?=.*account)(?=.*(own|logged-in|belonging to \\{\\{username)) => 1011226111
                (?=.*account)(?=.*(recipient|contact|another|different|receive|pay)) => 1033623433
                account_num=1033623433
                broken( => never
                """);
        OperatorAnswers.Answers file = OperatorAnswers.loadOrNull(dir);
        assertEquals(2, file.patterns().size(), "the line whose pattern does not compile is skipped");

        Map<String, String> typed = OperatorAnswers.answer(List.of(
                new AskItem("account_num", "an existing account number belonging to {{username}}", "1111100001"),
                new AskItem("recipient_account_num", "an account number belonging to ANOTHER user (not {{username}})", ""),
                new AskItem("contact_account_num", "an existing contact's account number to send payment to", ""),
                new AskItem("own_account_num", "an existing account number belonging to the logged-in user", ""),
                new AskItem("external_routing_num", "the routing number for the external account", "")), file);
        assertEquals("1011226111", typed.get("account_num"));
        assertEquals("1033623433", typed.get("recipient_account_num"));
        assertEquals("1033623433", typed.get("contact_account_num"));
        assertEquals("1011226111", typed.get("own_account_num"));
        assertEquals("", typed.get("external_routing_num"));

        // The same name asked with the other meaning gets the other answer.
        typed = OperatorAnswers.answer(List.of(
                new AskItem("account_num", "an existing account number to receive payment", "")), file);
        assertEquals("1033623433", typed.get("account_num"));
    }

    @Test
    void statusIsTheLastLinesOfTheDriversFile(@TempDir Path dir) throws Exception {
        assertEquals("", OperatorAnswers.status(dir, 3));
        Files.writeString(dir.resolve(OperatorAnswers.STATUS_NAME), "one\ntwo\nthree\nfour\n");
        assertEquals("three\nfour", OperatorAnswers.status(dir, 2));
    }
}
