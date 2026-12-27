package com.example.finalproject.listening;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The question windows are measured on the matching audio, in milliseconds. */
public final class ListeningMockWindow {
    // Pinned to the legacy mock media so these windows never match the YBM t02 documents.
    public static final List<ListeningMockWindow> SAMPLE = Collections.unmodifiableList(Arrays.asList(
            new ListeningMockWindow(1, "t02_001", 1, 24_738,
                    "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-01.mp3?_=1",
                    "https://detracnghiem.edu.vn/wp-content/uploads/2026/04/hinh-cau-1-anh-2026-1776054239-1.png",
                    Collections.emptyList(), 0),
            new ListeningMockWindow(2, "t02_007", 7, 19_122,
                    "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-07.mp3?_=7", "",
                    Collections.emptyList(), 0),
            new ListeningMockWindow(3, "t02_032", 32, 75_389,
                    "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-32-34.mp3?_=32", "",
                    Collections.emptyList(), 0, 51_180, 63_260),
            new ListeningMockWindow(4, "t02_092", 92, 78_341,
                    "https://dethitracnghiem.vn/wp-content/uploads/2026/04/E26-T01-92-94.mp3?_=52", "",
                    Collections.emptyList(), 0, 50_580, 63_860)
    ));

    public final int part, firstNumber;
    public final String documentId;
    private final int sourceDuration;
    private final int[] starts;
    private final String sourceUrl, sourceImage;
    private final List<ListeningSubQuestion> overrides;

    ListeningMockWindow(int part, String documentId, int firstNumber, int sourceDuration,
                        String sourceUrl, String sourceImage, List<ListeningSubQuestion> overrides,
                        int... starts) {
        this.part = part;
        this.documentId = documentId;
        this.firstNumber = firstNumber;
        this.sourceDuration = sourceDuration;
        this.sourceUrl = sourceUrl;
        this.sourceImage = sourceImage;
        this.starts = starts.clone();
        this.overrides = Collections.unmodifiableList(new ArrayList<>(overrides));
    }

    public int activeQuestion(int position, int duration) {
        if (position < 0 || position >= duration || !matchesDuration(duration)) return -1;
        for (int index = starts.length - 1; index >= 0; index--) {
            if (position >= starts[index]) return index;
        }
        return -1;
    }

    public boolean matchesDuration(int duration) {
        return Math.abs(duration - sourceDuration) <= 1_000 && duration > starts[starts.length - 1];
    }

    boolean matchesSession(ListeningSession session) {
        if (session == null || session.part != part || !documentId.equals(session.documentId)
                || session.questions.size() != starts.length || !session.isValid()) return false;
        for (int index = 0; index < starts.length; index++) {
            if (session.questions.get(index).questionNumber != firstNumber + index) return false;
        }
        return sourceUrl == null || (sourceUrl.equals(session.audioUrl)
                && sourceImage.equals(session.imageUrl == null ? "" : session.imageUrl));
    }

    ListeningSession forMock(ListeningSession source) {
        if (overrides.isEmpty()) return source;
        List<ListeningSubQuestion> questions = new ArrayList<>(source.questions);
        for (int i = 0; i < overrides.size(); i++) {
            ListeningSubQuestion override = overrides.get(i);
            if (override != null) questions.set(i, override);
        }
        return new ListeningSession(part, source.documentId, source.title,
                source.audioUrl, source.audioText, source.imageUrl, "", questions);
    }
}
