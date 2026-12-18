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
        Map<String, String> file = OperatorAnswers.loadOrNull(dir);
        assertEquals(Map.of("username", "testuser", "account_num", "1033623433"), file);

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
                List.of(new AskItem("uuid", "a unique transaction id", "")), Map.of("uuid", "tx-${time}"));
        assertTrue(typed.get("uuid").matches("tx-\\d{13}"), typed.get("uuid"));
    }

    @Test
    void statusIsTheLastLinesOfTheDriversFile(@TempDir Path dir) throws Exception {
        assertEquals("", OperatorAnswers.status(dir, 3));
        Files.writeString(dir.resolve(OperatorAnswers.STATUS_NAME), "one\ntwo\nthree\nfour\n");
        assertEquals("three\nfour", OperatorAnswers.status(dir, 2));
    }
}
