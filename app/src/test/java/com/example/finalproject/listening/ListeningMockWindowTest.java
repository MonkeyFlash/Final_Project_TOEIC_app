package com.example.finalproject.listening;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ListeningMockWindowTest {
    @Test public void sampleRejectsCanonicalYbmDocuments() {
        // The renamed YBM t02 documents must never satisfy the legacy mock sample.
        for (int index = 0; index < ListeningMockWindow.SAMPLE.size(); index++) {
            ListeningMockWindow window = ListeningMockWindow.SAMPLE.get(index);
            ListeningSession ybm = session(window, "https://ybm.invalid/audio/" + window.documentId
                    + ".mp3", window.part == 1
                    ? "https://ybm.invalid/image.png" : "");
            assertFalse(window.documentId, window.matchesSession(ybm));
        }
    }

    @Test public void sampleAcceptsOnlySessionsPinnedToLegacyMockMedia() {
        for (ListeningMockWindow window : ListeningMockWindow.SAMPLE) {
            ListeningSession legacy = session(window, legacyAudio(window), legacyImage(window));
            assertTrue(window.documentId, window.matchesSession(legacy));
            ListeningSession otherAudio = session(window, legacyAudio(window) + "&x=1",
                    legacyImage(window));
            assertFalse(window.documentId, window.matchesSession(otherAudio));
        }
    }

    private static String legacyAudio(ListeningMockWindow window) {
        switch (window.documentId) {
            case "t02_001": return "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-01.mp3?_=1";
            case "t02_007": return "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-07.mp3?_=7";
            case "t02_032": return "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-32-34.mp3?_=32";
            default: return "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-92-94.mp3?_=52";
        }
    }

    private static String legacyImage(ListeningMockWindow window) {
        return window.part == 1
                ? "https://detracnghiem.edu.vn/wp-content/uploads/2026/04/hinh-cau-1-anh-2026-1776054239-1.png"
                : "";
    }

    private static ListeningSession session(ListeningMockWindow window, String audioUrl,
                                             String imageUrl) {
        List<ListeningSubQuestion> questions = new ArrayList<>();
        int count = window.part <= 2 ? 1 : 3;
        for (int i = 0; i < count; i++) {
            ListeningSubQuestion question = new ListeningSubQuestion();
            question.id = String.format(java.util.Locale.ROOT, "%03d", window.firstNumber + i);
            question.questionNumber = window.firstNumber + i;
            question.question = "Fixture?";
            question.correctAnswer = "A";
            question.optionA = "A";
            question.optionB = "B";
            question.optionC = "C";
            question.optionD = "D";
            questions.add(question);
        }
        return new ListeningSession(window.part, window.documentId, "Fixture", audioUrl, "",
                imageUrl, "", questions);
    }
}
