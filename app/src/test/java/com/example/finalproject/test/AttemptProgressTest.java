package com.example.finalproject.test;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class AttemptProgressTest {
    @Test public void flagsAreSortedByPartAndQuestionNumber() {
        Map<String,Object> draft = new HashMap<>();
        draft.put("flag:7:passage1/q1", 2);
        draft.put("flag:5:q110", 10);
        draft.put("flag:5:q102", 2);
        draft.put("position6", 7);
        draft.put("5:q103", "B");
        assertEquals("Part 5 · Câu 2, 10\nPart 7 · Câu 2", AttemptProgress.flagSummary(draft));
    }

    @Test public void removingFlagKeepsAnswerAndHidesEmptyPart() {
        Map<String,Object> draft = new HashMap<>();
        draft.put("6:q131", "C");
        draft.put("flag:6:q131", 1);
        assertEquals("Part 6 · Câu 1", AttemptProgress.flagSummary(draft));
        draft.remove("flag:6:q131");
        assertEquals("", AttemptProgress.flagSummary(draft));
        assertEquals("C", draft.get("6:q131"));
    }

    @Test public void progressUsesAnswerCountNotScore() {
        int[] totals = {6, 25, 39, 30, 30, 16, 54};
        for (int part = 1; part <= 7; part++) {
            assertEquals("Chưa làm", AttemptProgress.status(part, 0));
            assertEquals("Còn 1 câu\nchưa trả lời", AttemptProgress.status(part, totals[part - 1] - 1));
            assertEquals("Đã làm", AttemptProgress.status(part, totals[part - 1]));
        }
    }

    @Test public void onlyValidDraftChoicesCount() {
        assertTrue(AttemptProgress.answers(null).isEmpty());
        Map<String,Object> draft = new HashMap<>();
        draft.put("q101", "A");
        draft.put("q102", "");
        draft.put("q103", null);
        draft.put("q104", 5);
        assertEquals(1, AttemptProgress.answers(draft).size());
    }

    @Test public void supportsFlatAndNestedQuestionsOnlyFromSelectedTest() {
        assertTrue(AttemptProgress.validPath(1, 5, "mock_tests/test01/part05/q101"));
        assertTrue(AttemptProgress.validPath(1, 6, "mock_tests/test01/part06/Passage_1/questions_part6/q131"));
        String path = "mock_tests/test01/part07/Passage_01/question_part7/q147";
        assertTrue(AttemptProgress.validPath(1, 7, path));
        assertFalse(AttemptProgress.validPath(2, 7, path));
        assertFalse(AttemptProgress.validPath(1, 6, path));
        assertFalse(AttemptProgress.validPath(1, 7, "users/uid"));
    }

    @Test public void scoreUsesEditedChoiceAndIgnoresUnanswered() {
        Map<String,String> key = new HashMap<>();
        key.put("passage1/q1", "a ");
        key.put("passage2/q1", "C");
        key.put("passage2/q2", "B");
        Map<String,String> draft = new HashMap<>();
        draft.put("passage1/q1", "B");
        draft.put("passage2/q1", "C");
        assertEquals(1, AttemptProgress.score(draft, key));
        draft.put("passage1/q1", "A");
        assertEquals(2, AttemptProgress.score(draft, key));
    }

    @Test(expected = IllegalStateException.class)
    public void missingKeyDoesNotSilentlyCountAsWrong() {
        Map<String,String> draft = new HashMap<>();
        draft.put("q101", "D");
        AttemptProgress.score(draft, new HashMap<>());
    }
}
