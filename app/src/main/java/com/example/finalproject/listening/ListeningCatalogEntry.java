package com.example.finalproject.listening;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Một dòng catalog Practice. Part 1–2 tự chứa một câu; Part 3–4 lưu metadata audio ở parent
 * và đọc ba câu từ collection con khi resolve.
 */
public final class ListeningCatalogEntry {
    private static final Pattern DOCUMENT_ID = Pattern.compile("(t(?:0[1-9]|[1-9][0-9]))_([0-9]{3})");
    public final String documentId;
    public final String testCode;
    public final String label;
    final int part;
    final int ybmNumber;
    private final String transcriptSource, transcriptVietnamese;
    final int firstNumber;
    private final String audioUrl, audioText, imageUrl;
    private final ListeningSession singleQuestion;

    private ListeningCatalogEntry(int part, String documentId, String testCode, int firstNumber,
                                  String audioUrl, String audioText, String imageUrl,
                                  ListeningSubQuestion flatQuestion, Map<String, Object> fields) {
        this.part = part;
        this.documentId = documentId;
        this.testCode = testCode;
        ybmNumber = ListeningYbm.number(documentId, fields.get("ybmTestNumber"));
        transcriptSource = string(fields, "transcriptSource");
        transcriptVietnamese = string(fields, "transcriptVietnamese");
        this.firstNumber = firstNumber;
        this.audioUrl = audioUrl;
        this.audioText = audioText;
        this.imageUrl = imageUrl;
        String test = ybmNumber > 0 ? ListeningYbm.label(ybmNumber) : "Đề " + testCode.substring(1);
        label = test + (part >= 3 ? " · Bộ từ câu " : " · Câu ") + firstNumber;
        singleQuestion = flatQuestion == null ? null : session(Collections.singletonList(flatQuestion));
    }

    static boolean hasCurrentId(String documentId) {
        return documentId != null && DOCUMENT_ID.matcher(documentId).matches();
    }

    static ListeningCatalogEntry read(int part, String id, Map<String, Object> fields) {
        // Kiểm tra ID và metadata cơ bản trước khi đưa entry vào danh sách chọn; dữ liệu câu
        // con chưa tải ở bước catalog này.
        if (part < 1 || part > 4 || id == null || fields == null) return null;
        Matcher match = DOCUMENT_ID.matcher(id);
        if (!match.matches() || integer(fields.get("part")) != part) return null;
        int number = Integer.parseInt(match.group(2));
        if (number == 0 || (part >= 3 && number > 997)) return null;
        String audio = string(fields, "audioUrl");
        String transcript = string(fields, "audioText");
        String image = part == 2 ? "" : string(fields, "imageUrl");
        if (!https(audio) || (fields.containsKey("audioText") && !(fields.get("audioText") instanceof String))
                || (part == 1 && !https(image)) || (part >= 3 && fields.containsKey("imageUrl")
                && (!(fields.get("imageUrl") instanceof String) || (!image.isEmpty() && !https(image))))) {
            return null;
        }
        if (part <= 2 && integer(fields.get("questionNumber")) != number) return null;

        ListeningSubQuestion question = part <= 2 ? readQuestion(id, number, fields, part) : null;
        ListeningCatalogEntry entry = new ListeningCatalogEntry(
                part, id, match.group(1), number, audio, transcript.trim().isEmpty() ? "" : transcript,
                image, question, fields);
        return part >= 3 || entry.singleQuestion.isValid() ? entry : null;
    }

    ListeningSession resolve(Map<String, Map<String, Object>> children) {
        // Ghép parent với câu con theo questionNumber để snapshot giữ nguyên nhóm audio và thứ tự.
        if (part <= 2) return singleQuestion;
        if (children.size() != 3) return null;
        List<ListeningSubQuestion> questions = new ArrayList<>(3);
        for (Map.Entry<String, Map<String, Object>> child : children.entrySet()) {
            int number = integer(child.getValue().get("questionNumber"));
            if (number < firstNumber || number > 999
                    || !child.getKey().equals(String.format(Locale.ROOT, "%03d", number))) return null;
            questions.add(readQuestion(child.getKey(), number, child.getValue(), part));
        }
        questions.sort(Comparator.comparingInt(question -> question.questionNumber));
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).questionNumber != firstNumber + i) return null;
        }
        ListeningSession resolved = session(questions);
        return resolved.isValid() ? resolved : null;
    }

    private ListeningSession session(List<ListeningSubQuestion> questions) {
        ListeningSession session = new ListeningSession(part, documentId, label, audioUrl, audioText,
                imageUrl, "", questions);
        session.ybmNumber = ybmNumber;
        session.transcriptSource = transcriptSource;
        session.transcriptVietnamese = transcriptVietnamese;
        return session;
    }

    private static ListeningSubQuestion readQuestion(String id, int number, Map<String, Object> fields,
                                                     int part) {
        ListeningSubQuestion question = new ListeningSubQuestion();
        question.id = id;
        question.questionNumber = number;
        question.question = string(fields, "question");
        question.correctAnswer = string(fields, "correctAnswer");
        question.optionA = string(fields, "optionA");
        question.optionB = string(fields, "optionB");
        question.optionC = string(fields, "optionC");
        if (part != 2) question.optionD = string(fields, "optionD");
        question.explanation = string(fields, "explanation");
        return question;
    }

    private static String string(Map<String, Object> fields, String key) {
        Object value = fields.get(key);
        return value instanceof String ? (String) value : "";
    }

    private static int integer(Object value) {
        if (!(value instanceof Long || value instanceof Integer)) return -1;
        long number = ((Number) value).longValue();
        return number > 0 && number <= Integer.MAX_VALUE ? (int) number : -1;
    }

    private static boolean https(String value) {
        try {
            URI uri = new URI(value);
            return "https".equals(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (URISyntaxException malformedUrl) {
            return false;
        }
    }
}
